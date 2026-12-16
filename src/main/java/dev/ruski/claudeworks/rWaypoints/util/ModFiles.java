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

package dev.ruski.claudeworks.rWaypoints.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import lombok.extern.slf4j.Slf4j;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resource.Identifier;

/** Mod id, resource ids and where the mod keeps its files. */
@Slf4j
public final class ModFiles {
	public static final String MOD_ID = "rwaypoints";
	/** {@code .minecraft/.rwaypoints}: one folder per server / singleplayer world */
	public static final Path STORAGE_DIR = FabricLoader.getInstance().getGameDir().resolve("." + MOD_ID);
	private static final Path LEGACY_STORAGE_DIR = FabricLoader.getInstance().getGameDir().resolve(".axolotlclient_waypoints");

	private ModFiles() {
	}

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	/** storage folder of the server (by address) or singleplayer world (by save name) currently played */
	public static Path currentWorldDir() {
		var mc = Minecraft.getInstance();
		String key;
		if (mc.getServer() != null) {
			key = mc.getServer().getWorldSaveName();
		} else {
			var entry = mc.getCurrentServerEntry();
			key = entry == null ? "unknown" : entry.address;
		}
		return STORAGE_DIR.resolve(base64(key));
	}

	public static String base64(String s) {
		return Base64.getUrlEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
	}

	/** copies the waypoints of the original AxolotlClient-waypoints mod once; the old folder is left untouched */
	public static void migrateLegacyStorage() {
		if (!Files.isDirectory(LEGACY_STORAGE_DIR) || Files.exists(STORAGE_DIR)) return;
		try (var paths = Files.walk(LEGACY_STORAGE_DIR)) {
			for (Path source : (Iterable<Path>) paths::iterator) {
				Path target = STORAGE_DIR.resolve(LEGACY_STORAGE_DIR.relativize(source).toString());
				if (Files.isDirectory(source)) {
					Files.createDirectories(target);
				} else {
					Files.copy(source, target);
				}
			}
		} catch (IOException e) {
			log.warn("Could not copy waypoints from AxolotlClient-waypoints", e);
		}
	}
}
