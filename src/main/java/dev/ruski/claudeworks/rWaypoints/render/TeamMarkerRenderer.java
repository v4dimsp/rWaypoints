/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
 *
 * This file is part of AxolotlClient (Waypoints Mod).
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package dev.ruski.claudeworks.rWaypoints.render;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloFactions;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloLocation;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.entity.living.player.PlayerEntity;

/**
 * Team markers: an arrow (or icon) above each teammate the server sends through Apollo, customisable in the
 * "Team arrow" options. Teammates out of render distance are marked at the position the server sends.
 */
final class TeamMarkerRenderer {
	private static final int COLOR_TEAM = 0, COLOR_CUSTOM = 1, COLOR_CLASS = 2;
	/** height of a player, for teammates only known by their feet position */
	private static final double PLAYER_HEIGHT = 1.85;

	private final Minecraft minecraft = Minecraft.getInstance();

	boolean hasWork() {
		return WaypointsConfig.apolloWaypoints && WaypointsConfig.teamMarkers && !ApolloFactions.team().isEmpty();
	}

	void render(Projection projection, int guiWidth, int guiHeight) {
		var self = minecraft.player;
		if (self == null) return;
		float tick = projection.tickDelta();
		var font = minecraft.textRenderer;
		float size = WaypointsConfig.arrowSize;
		int alpha = Math.round(Math.max(0.1f, Math.min(1f, WaypointsConfig.arrowOpacity)) * 255) << 24;
		int shape = WaypointsConfig.arrowShape;
		for (ApolloFactions.TeamMember member : ApolloFactions.team()) {
			if (member.uuid().equals(self.getUuid()) || ApolloFactions.sameName(member.name(), self.getName())) continue;
			var entity = findPlayer(member);
			if (entity == self) continue;
			ArmorClass armorClass = ArmorClass.of(entity);
			if (!armorClass.isShown()) continue;
			double x, y, z;
			if (entity != null) {
				x = entity.prevTickX + (entity.x - entity.prevTickX) * tick;
				y = entity.prevTickY + (entity.y - entity.prevTickY) * tick + entity.height + WaypointsConfig.arrowHeight;
				z = entity.prevTickZ + (entity.z - entity.prevTickZ) * tick;
			} else {
				ApolloLocation loc = member.location();
				if (loc == null || !loc.inCurrentWorld()) continue;
				// never mark our own position (the server may know us under another UUID)
				if (sq(loc.x() - self.x) + sq(loc.z() - self.z) < 1.0 && Math.abs(loc.y() - self.y) < 2) continue;
				x = loc.x();
				y = loc.y() + PLAYER_HEIGHT + WaypointsConfig.arrowHeight;
				z = loc.z();
			}
			float[] p = projection.toScreen(x, y, z, 0, 0, guiWidth, guiHeight);
			if (p == null) continue;
			int color = color(member, armorClass) & 0xFFFFFF | alpha;
			GlStateManager.pushMatrix();
			GlStateManager.translatef(p[0], p[1], 0);
			GlStateManager.scalef(size, size, 1);
			if (shape <= 0) {
				for (int row = 0; row < 5; row++) {
					if (WaypointsConfig.arrowOutline) GuiElement.fill(-5 + row, -7 + row, 5 - row, -6 + row, alpha);
					GuiElement.fill(-4 + row, -7 + row, 4 - row, -6 + row, color);
				}
			} else {
				WaypointIcons.bind();
				WaypointIcons.draw(shape - 1, -5, -10, 10, color);
			}
			String label = label(member, Math.round(Math.sqrt(sq(x - self.x) + sq(y - self.y) + sq(z - self.z))));
			if (!label.isEmpty()) {
				GlStateManager.enableTexture();
				font.draw(label, -font.getWidth(label) / 2f, -10 - font.fontHeight, 0xFFFFFF | alpha, true);
			}
			GlStateManager.popMatrix();
		}
	}

	private static String label(ApolloFactions.TeamMember member, long distance) {
		String text = WaypointsConfig.arrowShowName ? member.name() : "";
		if (WaypointsConfig.arrowShowDistance) {
			text = text.isEmpty() ? distance + "m" : text + " \u00a77" + distance + "m";
		}
		return text;
	}

	private static int color(ApolloFactions.TeamMember member, ArmorClass armorClass) {
		return switch (WaypointsConfig.arrowColorMode) {
			case COLOR_CUSTOM -> ArmorClass.argb(WaypointsConfig.arrowColor, 0xFF55FF55);
			case COLOR_CLASS -> armorClass.color(member.color());
			default -> member.color();
		};
	}

	private PlayerEntity findPlayer(ApolloFactions.TeamMember member) {
		var entity = minecraft.world.getPlayer(member.uuid());
		if (entity != null || member.name().isEmpty()) return entity;
		for (var player : minecraft.world.players) {
			if (ApolloFactions.sameName(member.name(), player.getName())) return player;
		}
		return null;
	}

	private static double sq(double d) {
		return d * d;
	}
}
