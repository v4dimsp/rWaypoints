/*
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

package dev.ruski.claudeworks.rWaypoints.apollo;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Texts;

/**
 * Nametags sent through Apollo's nametag module; only the first line (the player's name with its colours) is kept.
 * While the "Apollo nametags" option is off the messages are dropped unread and nothing is stored.
 */
public final class ApolloNametags {
	private static final String OVERRIDE = "lunarclient.apollo.nametag.v1.OverrideNametagMessage";
	private static final String RESET = "lunarclient.apollo.nametag.v1.ResetNametagMessage";
	private static final String RESET_ALL = "lunarclient.apollo.nametag.v1.ResetNametagsMessage";

	private static final Map<UUID, String> names = new HashMap<>();

	private ApolloNametags() {
	}

	/** @return the formatted name the server sent for the player, or null (always null while the option is off) */
	public static String nameOf(UUID uuid) {
		return WaypointsConfig.apolloNametags ? names.get(uuid) : null;
	}

	static void clear() {
		names.clear();
	}

	static boolean handle(String type, byte[] value) {
		if (!WaypointsConfig.apolloNametags) {
			clear();
			return false;
		}
		switch (type) {
			case OVERRIDE -> readOverride(new ProtoReader(value));
			case RESET -> {
				ProtoReader r = new ProtoReader(value);
				while (r.next()) {
					if (r.field() == 1 && r.wireType() == ProtoReader.LENGTH_DELIMITED) names.remove(r.readUuid());
					else r.skip();
				}
			}
			case RESET_ALL -> names.clear();
			default -> {
				return false;
			}
		}
		return true;
	}

	// OverrideNametagMessage { Uuid player_uuid = 1; repeated Component lines = 2; repeated string adventure_json_lines = 3; }
	private static void readOverride(ProtoReader r) {
		UUID uuid = null;
		String first = null;
		while (r.next()) {
			switch (r.field()) {
				case 1 -> uuid = r.readUuid();
				case 2 -> {
					String line = ApolloText.component(r.readMessage());
					if (first == null) first = line;
				}
				case 3 -> {
					String line = ApolloText.fromJson(r.readString());
					if (first == null) first = line;
				}
				default -> r.skip();
			}
		}
		if (uuid == null) return;
		if (first == null || Texts.strip(first).isBlank()) {
			names.remove(uuid);
		} else {
			names.put(uuid, first);
		}
	}
}
