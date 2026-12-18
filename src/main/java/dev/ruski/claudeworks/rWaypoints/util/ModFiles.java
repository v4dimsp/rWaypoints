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

package dev.ruski.claudeworks.rWaypoints.util;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resource.Identifier;

/** Mod id, resource ids and where the mod keeps its files. */
public final class ModFiles {
	public static final String MOD_ID = "rwaypoints";
	/** {@code .minecraft/.rwaypoints}: one folder per server / singleplayer world */
	public static final Path STORAGE_DIR = FabricLoader.getInstance().getGameDir().resolve("." + MOD_ID);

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
}
