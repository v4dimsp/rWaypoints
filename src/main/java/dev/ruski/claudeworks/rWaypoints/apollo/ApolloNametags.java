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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Texts;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.scoreboard.team.Team;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;

/**
 * Real player names on servers that hide them from Apollo clients.
 * <p>
 * Some servers (e.g. Arcane HCF) give every player the same placeholder name once they see an Apollo client and
 * send the real one through Apollo's nametag module instead. Only the player's name is taken from there; the look
 * comes from the server's vanilla scoreboard team, exactly like without the mod. Entities that only ever have the
 * placeholder name (anticheat bots) get no nametag at all, like on Lunar.
 */
public final class ApolloNametags {
	private static final String OVERRIDE = "lunarclient.apollo.nametag.v1.OverrideNametagMessage";
	private static final String RESET = "lunarclient.apollo.nametag.v1.ResetNametagMessage";
	private static final String RESET_ALL = "lunarclient.apollo.nametag.v1.ResetNametagsMessage";

	/** first line of the current Apollo nametag per player */
	private static final Map<UUID, String> names = new HashMap<>();
	/** last real name seen per player; kept when the server resets the nametag (combat, teleport, ...) */
	private static final Map<UUID, String> realNames = new HashMap<>();
	/** entities the server sent an empty nametag for and never a real name */
	private static final Set<UUID> hidden = new HashSet<>();
	/** vanilla names the server gives everyone; seeded with the one Arcane uses */
	private static final Set<String> placeholders = new HashSet<>(Set.of("kAmbassatorAC"));
	/** vanilla name -> players whose real name differs from it */
	private static final Map<String, Set<UUID>> mismatches = new HashMap<>();

	private ApolloNametags() {
	}

	private static boolean enabled() {
		return WaypointsConfig.apolloWaypoints && WaypointsConfig.apolloNametags;
	}

	/** @return the name to show for the player, or null to keep the vanilla one */
	public static Text displayName(PlayerEntity player) {
		if (!enabled()) return null;
		UUID uuid = player.getUuid();
		String vanillaName = player.getGameProfile().getName();
		String apolloName = nameOf(uuid);
		if (apolloName == null) {
			// placeholder-only entity: an empty name, so no nametag mod can draw the placeholder
			return isHidden(uuid, vanillaName) ? new LiteralText("") : null;
		}
		String real = Texts.lastWord(apolloName);
		if (real.isEmpty()) return null;
		if (vanillaName != null && !vanillaName.equalsIgnoreCase(real)) addMismatch(vanillaName, uuid);
		var team = player.getScoreboard().getTeamOfMember(real);
		return new LiteralText(team != null ? Team.getMemberDisplayName(team, real) : apolloName);
	}

	/** @return true if no nametag at all should be drawn for this entity */
	public static boolean hidesNametag(Entity entity) {
		return enabled() && entity instanceof PlayerEntity player
			&& isHidden(player.getUuid(), player.getGameProfile().getName());
	}

	private static boolean isHidden(UUID uuid, String vanillaName) {
		if (!Apollo.isConnected()) return false;
		return hidden.contains(uuid) || placeholders.contains(vanillaName) && nameOf(uuid) == null;
	}

	private static String nameOf(UUID uuid) {
		String name = names.get(uuid);
		return name != null ? name : realNames.get(uuid);
	}

	/** a vanilla name only counts as placeholder once two different players have it (one can just be a nick) */
	private static void addMismatch(String vanillaName, UUID uuid) {
		if (placeholders.contains(vanillaName)) return;
		var uuids = mismatches.computeIfAbsent(vanillaName, k -> new HashSet<>());
		if (uuids.add(uuid) && uuids.size() >= 2) placeholders.add(vanillaName);
	}

	static void clear() {
		names.clear();
		realNames.clear();
		hidden.clear();
		mismatches.clear();
	}

	static boolean handle(String type, byte[] value) {
		if (!WaypointsConfig.apolloNametags) {
			names.clear();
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
			if (!realNames.containsKey(uuid)) hidden.add(uuid);
		} else {
			hidden.remove(uuid);
			names.put(uuid, first);
			realNames.put(uuid, first);
		}
	}
}
