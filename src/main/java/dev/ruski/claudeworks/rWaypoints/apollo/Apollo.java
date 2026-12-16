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

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;

/**
 * Connection to Lunar Client's Apollo server API (<a href="https://lunarclient.dev/apollo">lunarclient.dev/apollo</a>).
 * <p>
 * A server treats a player as "running Apollo" once the client registers the {@value #CHANNEL} plugin channel;
 * it then sends {@code google.protobuf.Any} encoded messages on it ({@value #JSON_CHANNEL} carries the same
 * messages as JSON). Messages are passed to the module that understands them: {@link ApolloWaypoints},
 * {@link ApolloFactions} (team, borders, beams) and {@link ApolloNametags}. Everything else is ignored.
 */
@Slf4j
public final class Apollo {
	public static final String CHANNEL = "lunar:apollo";
	public static final String JSON_CHANNEL = "apollo:json";
	private static final String UPDATE_WORLD = "lunarclient.apollo.player.v1.UpdatePlayerWorldMessage";

	private static boolean connected;
	/** world name the server says the player is in (Apollo positions are keyed by world name) */
	private static String currentWorld;
	private static final Set<String> loggedTypes = new HashSet<>();

	private Apollo() {
	}

	/** tells the server the client understands Apollo, through the "REGISTER" channel Apollo listens to */
	public static void register(ClientPlayNetworkHandler handler) {
		byte[] channels = (CHANNEL + "\0" + JSON_CHANNEL).getBytes(StandardCharsets.UTF_8);
		handler.sendPacket(new CustomPayloadC2SPacket("REGISTER", new PacketByteBuf(Unpooled.wrappedBuffer(channels))));
		log.info("Apollo: registered {}", CHANNEL);
	}

	public static boolean isChannel(String channel) {
		return CHANNEL.equals(channel) || JSON_CHANNEL.equals(channel);
	}

	/** true once the server sent something over Apollo since joining */
	public static boolean isConnected() {
		return connected;
	}

	/** Apollo knows worlds by name; when either side is unknown the world is assumed to match */
	public static boolean isCurrentWorld(String world) {
		return currentWorld == null || world == null || world.isEmpty() || world.equals(currentWorld);
	}

	/** forgets everything the server sent (joining / leaving a server) */
	public static void reset() {
		connected = false;
		currentWorld = null;
		loggedTypes.clear();
		ApolloWaypoints.clear();
		ApolloFactions.clear();
		ApolloNametags.clear();
	}

	public static void handle(String channel, byte[] data) {
		connected = true;
		try {
			if (CHANNEL.equals(channel)) {
				handleAny(data);
			} else {
				handleJson(data);
			}
		} catch (RuntimeException e) {
			// a malformed or unknown packet must never kick or crash the player
			log.debug("Failed to read Apollo packet on {}", channel, e);
		}
	}

	// Any { string type_url = 1; bytes value = 2; }
	private static void handleAny(byte[] data) {
		String typeUrl = null;
		byte[] value = new byte[0];
		ProtoReader any = new ProtoReader(data);
		while (any.next()) {
			switch (any.field()) {
				case 1 -> typeUrl = any.readString();
				case 2 -> value = any.readBytes();
				default -> any.skip();
			}
		}
		if (typeUrl == null) return;
		String type = typeName(typeUrl);
		boolean used;
		if (UPDATE_WORLD.equals(type)) {
			setWorld(new ProtoReader(value).readFirstString());
			used = true;
		} else {
			used = ApolloWaypoints.handle(type, value) || ApolloFactions.handle(type, value) || ApolloNametags.handle(type, value);
		}
		logType(type, used);
	}

	private static void handleJson(byte[] data) {
		JsonElement element = new JsonParser().parse(new String(data, StandardCharsets.UTF_8));
		if (!element.isJsonObject() || !element.getAsJsonObject().has("@type")) return;
		JsonObject json = element.getAsJsonObject();
		String type = typeName(json.get("@type").getAsString());
		boolean used;
		if (UPDATE_WORLD.equals(type)) {
			setWorld(string(json, "world"));
			used = true;
		} else {
			used = ApolloWaypoints.handleJson(type, json);
		}
		logType(type + " (json)", used);
	}

	private static String typeName(String typeUrl) {
		return typeUrl.substring(typeUrl.lastIndexOf('/') + 1);
	}

	private static void setWorld(String world) {
		currentWorld = world == null || world.isEmpty() ? null : world;
		ApolloWaypoints.markChanged();
	}

	/** logs every message type once per session, so it is visible what a server sends */
	private static void logType(String type, boolean used) {
		if (loggedTypes.add(type)) {
			log.info("Apollo: {} {}", used ? "using" : "ignoring", type);
		}
	}

	// ---- JSON helpers (apollo:json) ----

	static String string(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsString() : "";
	}

	static boolean bool(JsonObject o, String key) {
		return o.has(key) && o.get(key).getAsBoolean();
	}

	static int integer(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsInt() : 0;
	}
}
