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

package dev.ruski.claudeworks.rWaypoints;

import dev.ruski.claudeworks.rWaypoints.apollo.Apollo;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.nametag.PlayerNames;
import dev.ruski.claudeworks.rWaypoints.render.WaypointRenderer;
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointManager;
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointStorage;
import net.fabricmc.api.ClientModInitializer;
import net.ornithemc.osl.lifecycle.api.client.MinecraftClientEvents;
import net.ornithemc.osl.networking.api.client.ClientConnectionEvents;

/**
 * rWaypoints: Lunar-style waypoints for OneClient 1.8.9, with the server features of Lunar's Apollo API
 * (server waypoints, team markers, claim borders, beams). Options live in the OneConfig menu.
 */
public class RWaypoints implements ClientModInitializer {
	public static final WaypointManager WAYPOINTS = new WaypointManager(new WaypointStorage());
	public static final WaypointRenderer RENDERER = new WaypointRenderer();

	@Override
	public void onInitializeClient() {
		WaypointsConfig.INSTANCE.preload();

		MinecraftClientEvents.TICK_END.register(mc -> {
			WaypointsConfig.runPendingAction();
			WAYPOINTS.tick(mc);
		});
		ClientConnectionEvents.DISCONNECT.register(client -> {
			Apollo.reset();
			PlayerNames.clear();
			RENDERER.reset();
		});
	}
}
