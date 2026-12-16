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
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tessellator;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.texture.AbstractTexture;
import net.minecraft.resource.Identifier;

/**
 * Waypoint icons: one 128x128 atlas of white shapes (4x4 cells of 32px) tinted with the waypoint colour.
 * A waypoint uses an icon when its {@code display} text is {@code "@<id>"}.
 */
public final class WaypointIcons {
	public static final String[] IDS = {
		"diamond", "circle", "square", "triangle", "star", "heart", "home", "flag",
		"shield", "sword", "crown", "cross", "arrow", "skull", "pickaxe", "bolt"
	};
	public static final String PREFIX = "@";
	private static final Identifier ATLAS = ModFiles.id("textures/gui/waypoint_icons.png");
	private static boolean filterSet;

	private WaypointIcons() {
	}

	public static String display(int index) {
		return PREFIX + IDS[Math.floorMod(index, IDS.length)];
	}

	/** @return icon index of a waypoint display string, or -1 when it is plain text */
	public static int indexOf(String display) {
		if (display == null || !display.startsWith(PREFIX)) return -1;
		String id = display.substring(1);
		for (int i = 0; i < IDS.length; i++) {
			if (IDS[i].equals(id)) return i;
		}
		return -1;
	}

	/** binds the atlas (smooth filtering, the icons are drawn smaller than they are stored) */
	public static void bind() {
		var textures = Minecraft.getInstance().getTextureManager();
		textures.bind(ATLAS);
		if (!filterSet && textures.get(ATLAS) instanceof AbstractTexture texture) {
			texture.setFilter(true, false);
			filterSet = true;
		}
	}

	/**
	 * Draws icon {@code index} at x,y (top left) with the given size, tinted with argb.
	 * The atlas must be bound ({@link #bind()}) and texturing enabled.
	 */
	public static void draw(int index, float x, float y, float size, int argb) {
		int i = Math.floorMod(index, IDS.length);
		float u0 = (i % 4) / 4f, v0 = (i / 4) / 4f, u1 = u0 + 0.25f, v1 = v0 + 0.25f;
		GlStateManager.color4f((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) == 0 ? 1f : (argb >>> 24) / 255f);
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buf = tessellator.getBuilder();
		buf.begin(7, DefaultVertexFormat.POSITION_TEX);
		buf.vertex(x, y + size, 0).texture(u0, v1).nextVertex();
		buf.vertex(x + size, y + size, 0).texture(u1, v1).nextVertex();
		buf.vertex(x + size, y, 0).texture(u1, v0).nextVertex();
		buf.vertex(x, y, 0).texture(u0, v0).nextVertex();
		tessellator.end();
		GlStateManager.color4f(1, 1, 1, 1);
	}
}
