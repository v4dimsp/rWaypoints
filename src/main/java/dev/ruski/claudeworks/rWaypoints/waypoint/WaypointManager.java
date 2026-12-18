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

package dev.ruski.claudeworks.rWaypoints.waypoint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons;
import net.minecraft.client.Minecraft;

/** The waypoints the player sees: their own ones plus the ones the server sends, and the "last death" waypoint. */
public final class WaypointManager {
	public static final String DEATH_WAYPOINT_NAME = "\u00a7cLast death";
	private static final int DEATH_COLOR = 0xFFFF5555;
	private static final int DEATH_ICON = 13; // skull

	private final WaypointStorage storage;
	private long ticks;
	private boolean wasDead;

	private List<Waypoint> visible = List.of();
	private long visibleTick = -1;
	private int visibleStorageVersion = -1, visibleApolloVersion = -1;
	private Object visibleWorld;

	public WaypointManager(WaypointStorage storage) {
		this.storage = storage;
	}

	public WaypointStorage storage() {
		return storage;
	}

	/** @return the dimension name the player is in (key of their waypoints) */
	public static String currentDimension() {
		return String.valueOf(Minecraft.getInstance().world.dimension.getName());
	}

	public void tick(Minecraft mc) {
		ticks++;
		updateDeathWaypoint(mc);
	}

	/**
	 * Waypoints of the current dimension plus the visible server ones, nearest first. Asked several times per
	 * frame, so it is computed at most once per tick and whenever the waypoints change.
	 */
	public List<Waypoint> visible() {
		var mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) return List.of();
		if (visibleTick == ticks && visibleWorld == mc.world
			&& visibleStorageVersion == storage.version() && visibleApolloVersion == ApolloWaypoints.version()) {
			return visible;
		}
		List<Waypoint> list = new ArrayList<>(storage.inDimension(currentDimension()).toList());
		if (WaypointsConfig.apolloWaypoints) list.addAll(ApolloWaypoints.visibleWaypoints());
		list.sort(byDistance(mc));
		visible = List.copyOf(list);
		visibleTick = ticks;
		visibleWorld = mc.world;
		visibleStorageVersion = storage.version();
		visibleApolloVersion = ApolloWaypoints.version();
		return visible;
	}

	/** the player's own waypoints of every dimension, nearest first */
	public List<Waypoint> own() {
		var mc = Minecraft.getInstance();
		if (mc.player == null) return storage.all();
		return storage.all().stream().sorted(byDistance(mc)).toList();
	}

	/** adds a waypoint in the dimension the player is in */
	public void create(int x, int y, int z, int color, String name, String display) {
		storage.add(Waypoint.atBlock(currentDimension(), x, y, z, color, name, display));
	}

	private static Comparator<Waypoint> byDistance(Minecraft mc) {
		var p = mc.player;
		return Comparator.comparingDouble(w -> w.squaredDistTo(p.x, p.y, p.z));
	}

	/** creates / moves the "last death" waypoint the moment the player dies */
	private void updateDeathWaypoint(Minecraft mc) {
		var player = mc.player;
		if (player == null || mc.world == null) {
			wasDead = false;
			return;
		}
		boolean dead = player.getHealth() <= 0;
		if (dead && !wasDead && WaypointsConfig.deathWaypoint) {
			storage.removeIf(w -> DEATH_WAYPOINT_NAME.equals(w.name()));
			create((int) Math.floor(player.x), (int) Math.floor(player.y), (int) Math.floor(player.z),
				DEATH_COLOR, DEATH_WAYPOINT_NAME, WaypointIcons.display(DEATH_ICON));
		}
		wasDead = dead;
	}
}
