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

package dev.ruski.claudeworks.rWaypoints.nametag;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dev.ruski.claudeworks.rWaypoints.apollo.Apollo;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloNametags;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Texts;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.scoreboard.team.Team;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;

/**
 * Some servers (e.g. Arcane HCF) rename players once they see an Apollo client. The skin data still holds the name
 * of the account, so the "Real player names" option shows that one whenever the server's name differs from it.
 * <p>
 * With "Real player names" and "Apollo nametags" off, names are never touched.
 */
public final class PlayerNames {
	private static final Pattern VALID_NAME = Pattern.compile("\\w{1,16}");

	/** account name per player; empty when the skin data has none */
	private static final Map<UUID, String> accountNames = new HashMap<>();

	private PlayerNames() {
	}

	public static void clear() {
		accountNames.clear();
	}

	/** @return the name to show for the player, or null to leave it exactly as it is */
	public static Text displayName(PlayerEntity player) {
		if (!WaypointsConfig.apolloWaypoints || !Apollo.isConnected()) return null;
		if (WaypointsConfig.apolloNametags) {
			String sent = ApolloNametags.nameOf(player.getUuid());
			String name = Texts.lastWord(sent);
			if (!name.isEmpty()) return withTeam(player, name, sent);
		}
		if (WaypointsConfig.realNames) {
			GameProfile profile = player.getGameProfile();
			String account = accountName(profile, player.getUuid());
			if (!account.isEmpty() && !account.equals(profile.getName())) {
				return withTeam(player, account, account);
			}
		}
		return null;
	}

	/** vanilla look: prefix and colour of the player's scoreboard team, if there is one */
	private static Text withTeam(PlayerEntity player, String name, String withoutTeam) {
		var team = player.getScoreboard().getTeamOfMember(name);
		return new LiteralText(team != null ? Team.getMemberDisplayName(team, name) : withoutTeam);
	}

	/**
	 * The "profileName" Mojang puts in the skin data. Empty when there is none (NPCs, offline accounts) or when the
	 * skin belongs to another account than the player's UUID.
	 */
	private static String accountName(GameProfile profile, UUID uuid) {
		String known = accountNames.get(uuid);
		if (known != null) return known;
		String name = "";
		try {
			for (var property : profile.getProperties().get("textures")) {
				String json = new String(Base64.getDecoder().decode(property.getValue()), StandardCharsets.UTF_8);
				var data = new JsonParser().parse(json).getAsJsonObject();
				if (!data.has("profileId") || !data.has("profileName")) continue;
				String id = data.get("profileId").getAsString().replace("-", "");
				String value = data.get("profileName").getAsString();
				if (id.equalsIgnoreCase(uuid.toString().replace("-", "")) && VALID_NAME.matcher(value).matches()) name = value;
			}
		} catch (RuntimeException e) {
			name = ""; // custom skin data of an NPC
		}
		accountNames.put(uuid, name);
		return name;
	}
}
