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

package dev.ruski.claudeworks.rWaypoints.waypoint;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import lombok.extern.slf4j.Slf4j;

/**
 * The player's own waypoints of the current server / world, saved as {@code waypoints.json} in its storage folder.
 * Every change is saved right away.
 */
@Slf4j
public class WaypointStorage {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
		.registerTypeAdapter(Waypoint.class, new WaypointAdapter()).create();

	private final List<Waypoint> waypoints = new ArrayList<>();
	private final List<Waypoint> view = Collections.unmodifiableList(waypoints);
	private Path file;
	/** incremented on every change, so callers can cache derived data */
	private int version;

	public List<Waypoint> all() {
		return view;
	}

	public Stream<Waypoint> inDimension(String dimension) {
		return waypoints.stream().filter(w -> w.dimension().equals(dimension));
	}

	public int version() {
		return version;
	}

	/** loads the waypoints of the server / world just joined */
	public void load() {
		file = ModFiles.currentWorldDir().resolve("waypoints.json");
		waypoints.clear();
		version++;
		if (!Files.exists(file)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			List<Waypoint> loaded = GSON.fromJson(reader, new TypeToken<List<Waypoint>>() {
			}.getType());
			if (loaded != null) waypoints.addAll(loaded);
			log.info("Loaded {} waypoints", waypoints.size());
		} catch (IOException | RuntimeException e) {
			log.warn("Failed to load waypoints from {}", file, e);
		}
	}

	public void add(Waypoint waypoint) {
		waypoints.add(waypoint);
		changed();
	}

	public void replace(Waypoint old, Waypoint replacement) {
		int index = waypoints.indexOf(old);
		if (index < 0) return;
		waypoints.set(index, replacement);
		changed();
	}

	public void remove(Waypoint waypoint) {
		if (waypoints.remove(waypoint)) changed();
	}

	public void removeIf(Predicate<Waypoint> filter) {
		if (waypoints.removeIf(filter)) changed();
	}

	private void changed() {
		version++;
		save();
	}

	private void save() {
		if (file == null) return;
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(waypoints, writer);
			}
		} catch (IOException e) {
			log.warn("Failed to save waypoints to {}", file, e);
		}
	}

	/** JSON format of the original mod; colours are written as {@code #AARRGGBB} */
	private static final class WaypointAdapter extends TypeAdapter<Waypoint> {
		@Override
		public void write(JsonWriter out, Waypoint value) throws IOException {
			if (value == null) {
				out.nullValue();
				return;
			}
			out.beginObject();
			out.name("dimension").value(value.dimension());
			out.name("x").value(value.x());
			out.name("y").value(value.y());
			out.name("z").value(value.z());
			out.name("color").value(String.format(Locale.ROOT, "#%08X", value.color()));
			out.name("name").value(value.name());
			out.name("display").value(value.display());
			out.endObject();
		}

		@Override
		public Waypoint read(JsonReader in) throws IOException {
			double x = 0, y = 0, z = 0;
			int color = 0xFFFFFFFF;
			String dimension = "", name = "", display = "";
			in.beginObject();
			while (in.peek() != JsonToken.END_OBJECT) {
				switch (in.nextName()) {
					case "dimension" -> dimension = in.nextString();
					case "x" -> x = in.nextDouble();
					case "y" -> y = in.nextDouble();
					case "z" -> z = in.nextDouble();
					case "color" -> color = parseColor(in.nextString());
					case "name" -> name = in.nextString();
					case "display" -> display = in.nextString();
					default -> in.skipValue();
				}
			}
			in.endObject();
			return new Waypoint(dimension, x, y, z, color, name, display);
		}

		/** "#AARRGGBB", "#RRGGBB" (opaque) or a decimal int; older files append ";chroma;speed" */
		private static int parseColor(String value) {
			String s = value.trim();
			int semicolon = s.indexOf(';');
			if (semicolon >= 0) s = s.substring(0, semicolon);
			try {
				if (s.startsWith("#") || s.startsWith("0x")) {
					s = s.substring(s.startsWith("#") ? 1 : 2);
					return s.length() == 6 ? 0xFF000000 | Integer.parseInt(s, 16) : Integer.parseUnsignedInt(s, 16);
				}
				return Integer.parseInt(s);
			} catch (NumberFormatException e) {
				return 0xFFFFFFFF;
			}
		}
	}
}
