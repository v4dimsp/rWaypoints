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

package dev.ruski.claudeworks.rWaypoints.apollo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.ruski.claudeworks.rWaypoints.util.Texts;

/**
 * State of the Apollo modules factions / HCF servers use besides waypoints:
 * <ul>
 *     <li><b>team</b> – teammates with a marker colour and position (marked above their heads)</li>
 *     <li><b>border</b> – claim / spawn borders drawn as coloured walls</li>
 *     <li><b>beam</b> – beacon beams (rally, focus, ...)</li>
 * </ul>
 * Everything is reset when leaving the server.
 */
public final class ApolloFactions {

	public record TeamMember(UUID uuid, String name, ApolloLocation location, int color) {
	}

	public record Border(String id, ApolloLocation corner, double minX, double minZ, double maxX, double maxZ, int color) {
	}

	public record Beam(String id, ApolloLocation location, int color) {
	}

	private static List<TeamMember> team = List.of();

	/** compares a (possibly formatted / prefixed) team member name with a player name */
	public static boolean sameName(String memberName, String playerName) {
		return memberName != null && playerName != null && Texts.lastWord(memberName).equalsIgnoreCase(playerName);
	}

	private static final Map<String, Border> borders = new LinkedHashMap<>();
	private static final Map<String, Beam> beams = new LinkedHashMap<>();

	private ApolloFactions() {
	}

	public static List<TeamMember> team() {
		return team;
	}

	public static Collection<Border> borders() {
		return Collections.unmodifiableCollection(borders.values());
	}

	public static Collection<Beam> beams() {
		return Collections.unmodifiableCollection(beams.values());
	}

	static void clear() {
		team = List.of();
		borders.clear();
		beams.clear();
	}

	/**
	 * @return true if the message type belonged to one of these modules
	 */
	static boolean handle(String type, byte[] value) {
		switch (type) {
			case "lunarclient.apollo.team.v1.UpdateTeamMembersMessage" -> readTeam(new ProtoReader(value));
			case "lunarclient.apollo.team.v1.ResetTeamMembersMessage" -> team = List.of();
			case "lunarclient.apollo.border.v1.DisplayBorderMessage" -> readBorder(new ProtoReader(value));
			case "lunarclient.apollo.border.v1.RemoveBorderMessage" -> borders.remove(new ProtoReader(value).readFirstString());
			case "lunarclient.apollo.border.v1.ResetBordersMessage" -> borders.clear();
			case "lunarclient.apollo.beam.v1.DisplayBeaconBeamMessage" -> readBeam(new ProtoReader(value));
			case "lunarclient.apollo.beam.v1.RemoveBeaconBeamMessage" -> beams.remove(new ProtoReader(value).readFirstString());
			case "lunarclient.apollo.beam.v1.ResetBeaconBeamsMessage" -> beams.clear();
			default -> {
				return false;
			}
		}
		return true;
	}

	// UpdateTeamMembersMessage { repeated TeamMember members = 1; } – always the complete team
	private static void readTeam(ProtoReader r) {
		List<TeamMember> members = new ArrayList<>();
		while (r.next()) {
			if (r.field() == 1 && r.wireType() == ProtoReader.LENGTH_DELIMITED) {
				members.add(readMember(r.readMessage()));
			} else {
				r.skip();
			}
		}
		team = List.copyOf(members);
	}

	// TeamMember { Uuid player_uuid = 1; Component player_display_name = 2; Location location = 3;
	//              Color marker_color = 4; string adventure_json_player_name = 5; }
	private static TeamMember readMember(ProtoReader r) {
		UUID uuid = new UUID(0, 0);
		String name = "";
		ApolloLocation location = null;
		int color = 0xFF55FF55;
		while (r.next()) {
			switch (r.field()) {
				case 1 -> uuid = r.readUuid();
				case 2 -> {
					String component = ApolloText.component(r.readMessage());
					if (name.isEmpty()) name = component;
				}
				case 3 -> location = r.readLocation();
				case 4 -> color = r.readColor();
				case 5 -> name = ApolloText.fromJson(r.readString());
				default -> r.skip();
			}
		}
		return new TeamMember(uuid, name, location, color);
	}

	// DisplayBorderMessage { string id = 1; string world = 2; ... Color color = 6; Cuboid2D bounds = 7; }
	private static void readBorder(ProtoReader r) {
		String id = "", world = "";
		int color = 0xFFFF5555;
		double minX = 0, minZ = 0, maxX = 0, maxZ = 0;
		while (r.next()) {
			switch (r.field()) {
				case 1 -> id = r.readString();
				case 2 -> world = r.readString();
				case 6 -> color = r.readColor();
				case 7 -> {
					// Cuboid2D { double min_x = 1; double min_z = 2; double max_x = 3; double max_z = 4; }
					ProtoReader b = r.readMessage();
					while (b.next()) {
						switch (b.field()) {
							case 1 -> minX = b.readDouble();
							case 2 -> minZ = b.readDouble();
							case 3 -> maxX = b.readDouble();
							case 4 -> maxZ = b.readDouble();
							default -> b.skip();
						}
					}
				}
				default -> r.skip();
			}
		}
		if (id.isEmpty()) return;
		borders.put(id, new Border(id, new ApolloLocation(world, minX, 0, minZ),
			Math.min(minX, maxX), Math.min(minZ, maxZ), Math.max(minX, maxX), Math.max(minZ, maxZ), color));
	}

	// DisplayBeaconBeamMessage { string id = 1; Color color = 2; BlockLocation location = 3; }
	private static void readBeam(ProtoReader r) {
		String id = "";
		int color = 0xFFFFFFFF;
		ApolloLocation location = null;
		while (r.next()) {
			switch (r.field()) {
				case 1 -> id = r.readString();
				case 2 -> color = r.readColor();
				case 3 -> location = r.readBlockLocation();
				default -> r.skip();
			}
		}
		if (id.isEmpty() || location == null) return;
		beams.put(id, new Beam(id, location, color));
	}
}
