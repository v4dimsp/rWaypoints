/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
 * Copyright © 2026 ruski
 *
 * This file is part of rWaypoints.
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

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tessellator;
import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloFactions;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Window;
import net.minecraft.util.math.Vec3d;

/**
 * Lunar Client style rendering:
 * <ul>
 *     <li>world pass: beacon-like beams for waypoints, Apollo beams, block highlights and claim borders</li>
 *     <li>HUD pass: a compact "name  123m" label per waypoint that keeps the same size on screen, and the team
 *     markers ({@link TeamMarkerRenderer})</li>
 * </ul>
 * Everything is a few untextured quads per object, so the cost stays negligible even with many waypoints.
 * Nothing is drawn while a menu is open (the chat does not count).
 */
public class WaypointRenderer {
	private static final double BEAM_BOTTOM = 0, BEAM_TOP = 256;
	private static final int LABEL_BG = 0x90000000;
	private static final int DISTANCE_COLOR = 0xFFAAAAAA;
	/** labels float this far above the waypoint, so the beam stays visible below them */
	private static final double LABEL_OFFSET = 1.2;

	private final Minecraft minecraft = Minecraft.getInstance();
	private final Projection projection = new Projection();
	private final TeamMarkerRenderer teamMarkers = new TeamMarkerRenderer();
	/** label widths and the distance text rarely change, so they are not measured every frame */
	private final Map<Waypoint, LabelCache> labelCache = new WeakHashMap<>();

	private static final class LabelCache {
		final int nameWidth;
		long distance = Long.MIN_VALUE;
		String distanceText;
		int distanceWidth;

		LabelCache(int nameWidth) {
			this.nameWidth = nameWidth;
		}
	}

	/** forget the camera when leaving a world */
	public void reset() {
		projection.reset();
	}

	private boolean hidden() {
		var screen = minecraft.screen;
		return minecraft.world == null || !WaypointsConfig.renderWaypoints || screen != null && !(screen instanceof ChatScreen);
	}

	// ------------------------------------------------------------------ world pass

	/** called while the world is rendered: camera transform active, origin at the camera entity's feet */
	public void renderWorld(float tickDelta) {
		if (hidden()) return;
		var camera = minecraft.getCamera();
		if (camera == null) return;
		projection.capture(camera, tickDelta);
		var waypoints = RWaypoints.WAYPOINTS.visible();
		boolean labels = WaypointsConfig.renderWaypointsInWorld && !waypoints.isEmpty();
		boolean apollo = WaypointsConfig.apolloWaypoints
			&& (!ApolloFactions.beams().isEmpty() || WaypointsConfig.serverBorders && !ApolloFactions.borders().isEmpty());
		// nothing to draw in the world: leave the GL state alone entirely
		if (!labels && !apollo) return;

		minecraft.profiler.swap("waypoints");
		double ox = projection.originX(), oy = projection.originY(), oz = projection.originZ();
		double maxDist = Math.max(32, minecraft.options.viewDistance * 16 * 0.85);
		GlStateManager.disableTexture();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.depthMask(false);
		GlStateManager.disableAlphaTest();
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buf = tessellator.getBuilder();

		if (WaypointsConfig.renderWaypointsInWorld) {
			// beams: additive, like vanilla beacons
			GlStateManager.blendFuncSeparate(770, 1, 1, 0);
			buf.begin(7, DefaultVertexFormat.POSITION_COLOR);
			for (Waypoint waypoint : waypoints) {
				var style = ApolloWaypoints.styleOf(waypoint);
				if (style == null ? WaypointsConfig.waypointBeams : style.beam()) {
					beam(buf, waypoint.x() - ox, waypoint.z() - oz, -oy, waypoint.color(), maxDist);
				}
			}
			if (WaypointsConfig.apolloWaypoints) {
				for (var beam : ApolloFactions.beams()) {
					if (!beam.location().inCurrentWorld()) continue;
					beam(buf, beam.location().x() + 0.5 - ox, beam.location().z() + 0.5 - oz, -oy, beam.color(), maxDist);
				}
			}
			tessellator.end();
		}

		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		if (WaypointsConfig.apolloWaypoints && WaypointsConfig.serverBorders) {
			buf.begin(7, DefaultVertexFormat.POSITION_COLOR);
			for (var border : ApolloFactions.borders()) {
				if (border.corner().inCurrentWorld()) borderWalls(buf, border, ox, oy, oz);
			}
			tessellator.end();
		}

		if (WaypointsConfig.renderWaypointsInWorld) {
			for (Waypoint waypoint : waypoints) {
				var style = ApolloWaypoints.styleOf(waypoint);
				if (style != null && style.highlightBlock()) {
					highlightBlock(tessellator, waypoint.blockX() - ox, waypoint.blockY() - oy, waypoint.blockZ() - oz,
						waypoint.color(), style.lineWidth() > 0 ? style.lineWidth() : 2);
				}
			}
		}

		GlStateManager.enableAlphaTest();
		GlStateManager.depthMask(true);
		GlStateManager.enableCull();
		GlStateManager.enableTexture();
		GlStateManager.disableBlend();
		// fog is left alone: vanilla already disabled it before the "hand" section, enabling it here would fog the HUD
		GlStateManager.color4f(1, 1, 1, 1);
	}

	/**
	 * A two layer square column like a beacon beam. Beams further away than the render distance are moved
	 * closer (and scaled down accordingly) so they are not cut by the far plane, like on Lunar.
	 */
	private void beam(BufferBuilder buf, double dx, double dz, double yOffset, int color, double maxDist) {
		double dist = Math.sqrt(dx * dx + dz * dz);
		double inner = Math.max(0.12, dist * 0.0025);
		double outer = inner * 1.8;
		if (dist > maxDist) {
			double f = maxDist / dist;
			dx *= f;
			dz *= f;
			inner *= f;
			outer *= f;
		}
		int r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF;
		double y0 = BEAM_BOTTOM + yOffset, y1 = BEAM_TOP + yOffset;
		column(buf, dx, dz, inner, y0, y1, r, g, b, 0x99);
		column(buf, dx, dz, outer, y0, y1, r, g, b, 0x33);
	}

	private static void column(BufferBuilder buf, double cx, double cz, double rad, double y0, double y1, int r, int g, int b, int a) {
		double x0 = cx - rad, x1 = cx + rad, z0 = cz - rad, z1 = cz + rad;
		quad(buf, x0, z0, x1, z0, y0, y1, r, g, b, a);
		quad(buf, x1, z0, x1, z1, y0, y1, r, g, b, a);
		quad(buf, x1, z1, x0, z1, y0, y1, r, g, b, a);
		quad(buf, x0, z1, x0, z0, y0, y1, r, g, b, a);
	}

	/** vertical quad between (xa,za) and (xb,zb) */
	private static void quad(BufferBuilder buf, double xa, double za, double xb, double zb, double y0, double y1, int r, int g, int b, int a) {
		buf.vertex(xa, y0, za).color(r, g, b, a).nextVertex();
		buf.vertex(xb, y0, zb).color(r, g, b, a).nextVertex();
		buf.vertex(xb, y1, zb).color(r, g, b, a).nextVertex();
		buf.vertex(xa, y1, za).color(r, g, b, a).nextVertex();
	}

	/**
	 * Claim / spawn borders: translucent walls, only the part near the player is drawn (like the vanilla world border).
	 */
	private void borderWalls(BufferBuilder buf, ApolloFactions.Border border, double ox, double oy, double oz) {
		// walls within this horizontal distance are drawn, so a claim is visible from inside it too
		final double range = Math.max(64, minecraft.options.viewDistance * 16);
		int color = border.color();
		int r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF;
		double y0 = Math.max(0, oy - 48) - oy, y1 = Math.min(256, oy + 64) - oy;
		// walls along X at z = minZ / maxZ
		for (double z : new double[]{border.minZ(), border.maxZ()}) {
			if (Math.abs(z - oz) > range) continue;
			double a = Math.max(border.minX(), ox - range), c = Math.min(border.maxX(), ox + range);
			if (a < c) quad(buf, a - ox, z - oz, c - ox, z - oz, y0, y1, r, g, b, 0x50);
		}
		// walls along Z at x = minX / maxX
		for (double x : new double[]{border.minX(), border.maxX()}) {
			if (Math.abs(x - ox) > range) continue;
			double a = Math.max(border.minZ(), oz - range), c = Math.min(border.maxZ(), oz + range);
			if (a < c) quad(buf, x - ox, a - oz, x - ox, c - oz, y0, y1, r, g, b, 0x50);
		}
	}

	private void highlightBlock(Tessellator tessellator, double x, double y, double z, int color, float lineWidth) {
		BufferBuilder buf = tessellator.getBuilder();
		int r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF;
		double e = 0.002;
		double x0 = x - e, y0 = y - e, z0 = z - e, x1 = x + 1 + e, y1 = y + 1 + e, z1 = z + 1 + e;
		// GL line width is not exposed here, so edges are drawn as thin bars (two crossed quads each)
		double t = Math.max(0.01, lineWidth * 0.008);
		buf.begin(7, DefaultVertexFormat.POSITION_COLOR);
		double[][] edges = {
			{x0, y0, z0, x1, y0, z0}, {x1, y0, z0, x1, y0, z1}, {x1, y0, z1, x0, y0, z1}, {x0, y0, z1, x0, y0, z0},
			{x0, y1, z0, x1, y1, z0}, {x1, y1, z0, x1, y1, z1}, {x1, y1, z1, x0, y1, z1}, {x0, y1, z1, x0, y1, z0},
			{x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x1, y0, z1, x1, y1, z1}, {x0, y0, z1, x0, y1, z1}};
		for (double[] l : edges) {
			boolean alongY = l[1] != l[4];
			if (alongY) {
				bar(buf, l, t, 0, 0, t, r, g, b);
				bar(buf, l, 0, 0, t, t, r, g, b);
			} else {
				bar(buf, l, 0, t, 0, t, r, g, b);
				bar(buf, l, l[0] != l[3] ? 0 : t, 0, l[0] != l[3] ? t : 0, t, r, g, b);
			}
		}
		tessellator.end();
	}

	/** quad spanning the edge l, offset by +-(ox,oy,oz) */
	private static void bar(BufferBuilder buf, double[] l, double ox, double oy, double oz, double t, int r, int g, int b) {
		buf.vertex(l[0] - ox, l[1] - oy, l[2] - oz).color(r, g, b, 0xFF).nextVertex();
		buf.vertex(l[3] - ox, l[4] - oy, l[5] - oz).color(r, g, b, 0xFF).nextVertex();
		buf.vertex(l[3] + ox, l[4] + oy, l[5] + oz).color(r, g, b, 0xFF).nextVertex();
		buf.vertex(l[0] + ox, l[1] + oy, l[2] + oz).color(r, g, b, 0xFF).nextVertex();
	}

	// ------------------------------------------------------------------ HUD pass

	/** called while the HUD is rendered (GUI scaled coordinates) */
	public void renderHud() {
		if (hidden() || !projection.isCaptured()) return;
		var waypoints = RWaypoints.WAYPOINTS.visible();
		boolean labels = WaypointsConfig.renderWaypointsInWorld && !waypoints.isEmpty();
		boolean team = teamMarkers.hasWork();
		if (!labels && !team) return;

		minecraft.profiler.push("waypoints");
		var window = new Window(minecraft);
		int guiWidth = window.getWidth(), guiHeight = window.getHeight();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		if (team) {
			teamMarkers.render(projection, guiWidth, guiHeight);
		}
		if (labels) {
			// furthest first, so the closest label ends up on top
			for (int i = waypoints.size() - 1; i >= 0; i--) {
				renderLabel(waypoints.get(i), projection.cameraPos(), guiWidth, guiHeight);
			}
		}
		GlStateManager.color4f(1, 1, 1, 1);
		minecraft.profiler.pop();
	}

	private void renderLabel(Waypoint waypoint, Vec3d camPos, int guiWidth, int guiHeight) {
		var font = minecraft.textRenderer;
		float scale = WaypointsConfig.waypointTitleScale;
		LabelCache cache = labelCache.computeIfAbsent(waypoint, w -> new LabelCache(font.getWidth(w.name())));
		long distance = Math.round(waypoint.distTo(camPos.x, camPos.y, camPos.z));
		if (distance != cache.distance || cache.distanceText == null) {
			cache.distance = distance;
			cache.distanceText = distance + "m";
			cache.distanceWidth = font.getWidth(cache.distanceText);
		}
		int iconIndex = WaypointIcons.indexOf(waypoint.display());
		int icon = iconIndex >= 0 ? font.fontHeight + 1 : 5;
		int w = icon + 4 + cache.nameWidth + 4 + cache.distanceWidth + 6, h = font.fontHeight + 4;
		float[] p = projection.toScreen(waypoint.x(), waypoint.y() + LABEL_OFFSET, waypoint.z(), w * scale, h * scale, guiWidth, guiHeight);
		if (p == null) return;

		GlStateManager.pushMatrix();
		GlStateManager.translatef(p[0], p[1], 0);
		GlStateManager.scalef(scale, scale, 1);
		int left = -w / 2, top = -h / 2;
		GuiElement.fill(left, top, left + w, top + h, LABEL_BG);
		int color = waypoint.opaqueColor();
		int ix = left + 3, iy = top + (h - icon) / 2;
		if (iconIndex >= 0) {
			WaypointIcons.bind();
			WaypointIcons.draw(iconIndex, ix - 1, top + 1.5f, h - 3, color);
		} else {
			// small diamond in the waypoint colour
			GuiElement.fill(ix + 1, iy, ix + icon - 1, iy + icon, color);
			GuiElement.fill(ix, iy + 1, ix + icon, iy + icon - 1, color);
		}
		font.draw(waypoint.name(), ix + icon + 4, top + 2.5f, 0xFFFFFFFF, true);
		font.draw(cache.distanceText, ix + icon + 4 + cache.nameWidth + 4, top + 2.5f, DISTANCE_COLOR, true);
		GlStateManager.popMatrix();
	}
}
