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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ruski.claudeworks.rWaypoints.util.Texts;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;

/**
 * Waypoints sent by the server through Apollo's waypoint module (KoTH, objectives, ...), with the player's local
 * changes to them ({@link ServerWaypointOverrides}) applied on top.
 */
public final class ApolloWaypoints {
	private static final String PACKAGE = "lunarclient.apollo.waypoint.v1.";
	private static final String DISPLAY = PACKAGE + "DisplayWaypointMessage";
	private static final String REMOVE = PACKAGE + "RemoveWaypointMessage";
	private static final String RESET = PACKAGE + "ResetWaypointsMessage";
	private static final String SHOW = PACKAGE + "ShowWaypointMessage";
	private static final String HIDE = PACKAGE + "HideWaypointMessage";

	/** how the server wants a waypoint drawn: Lunar style beam and optional block outline */
	public record Style(boolean beam, boolean highlightBlock, float lineWidth) {
	}

	/** a server waypoint as the player sees it (local changes applied) */
	public record Entry(String serverName, Waypoint shown, boolean hiddenLocally) {
	}

	private record ServerWaypoint(String name, String world, Waypoint waypoint, boolean hidden, Style style) {
		ServerWaypoint withHidden(boolean hidden) {
			return new ServerWaypoint(name, world, waypoint, hidden, style);
		}
	}

	private static final Map<String, ServerWaypoint> waypoints = new LinkedHashMap<>();
	/** waypoints as sent -> style (identity: two server waypoints may look the same) */
	private static final Map<Waypoint, Style> styles = new IdentityHashMap<>();
	private static final Set<Waypoint> sent = Collections.newSetFromMap(new IdentityHashMap<>());
	/** waypoints shown with local changes -> server name; rebuilt with the entry cache */
	private static final Map<Waypoint, String> changedByPlayer = new IdentityHashMap<>();
	private static int version;

	private static List<Entry> entryCache = List.of();
	/** also invalidated by a world change: {@link Apollo} bumps the version then */
	private static int entryCacheVersion = Integer.MIN_VALUE;

	private ApolloWaypoints() {
	}

	/** changes whenever the server waypoints or the player's changes to them change */
	public static int version() {
		return version * 31 + ServerWaypointOverrides.version();
	}

	static void markChanged() {
		version++;
	}

	static void clear() {
		reset();
	}

	public static boolean isServerWaypoint(Waypoint waypoint) {
		return sent.contains(waypoint) || changedByPlayer.containsKey(waypoint);
	}

	/** @return the server provided style, or null for the player's own waypoints */
	public static Style styleOf(Waypoint waypoint) {
		Style style = styles.get(waypoint);
		if (style == null && !changedByPlayer.isEmpty()) {
			String name = changedByPlayer.get(waypoint);
			ServerWaypoint server = name == null ? null : waypoints.get(name);
			if (server != null) style = server.style();
		}
		return style;
	}

	/** @return every server waypoint of the current world, also the ones hidden by the player (not by the server) */
	public static List<Entry> entries() {
		if (entryCacheVersion == version()) return entryCache;
		changedByPlayer.clear();
		List<Entry> list = new ArrayList<>(waypoints.size());
		for (ServerWaypoint w : waypoints.values()) {
			if (w.hidden() || !Apollo.isCurrentWorld(w.world())) continue;
			ServerWaypointOverrides.Override o = ServerWaypointOverrides.get(w.name());
			Waypoint shown = w.waypoint();
			if (o != null && (o.name != null || o.color != null || o.display != null)) {
				shown = shown.withLook(o.color != null ? o.color | 0xFF000000 : shown.color(),
					o.name != null && !o.name.isBlank() ? o.name : shown.name(),
					o.display != null ? o.display : shown.display());
				changedByPlayer.put(shown, w.name());
			}
			list.add(new Entry(w.name(), shown, o != null && o.hidden));
		}
		entryCache = List.copyOf(list);
		entryCacheVersion = version();
		return entryCache;
	}

	/** @return the server waypoints shown in the current world */
	public static List<Waypoint> visibleWaypoints() {
		if (waypoints.isEmpty()) return List.of();
		List<Waypoint> list = new ArrayList<>();
		for (Entry e : entries()) {
			if (!e.hiddenLocally()) list.add(e.shown());
		}
		return list;
	}

	// ---- messages ----

	static boolean handle(String type, byte[] value) {
		switch (type) {
			case DISPLAY -> readDisplay(new ProtoReader(value));
			case REMOVE -> remove(new ProtoReader(value).readFirstString());
			case RESET -> reset();
			case SHOW -> setHidden(new ProtoReader(value).readFirstString(), false);
			case HIDE -> setHidden(new ProtoReader(value).readFirstString(), true);
			default -> {
				return false;
			}
		}
		return true;
	}

	static boolean handleJson(String type, JsonObject json) {
		switch (type) {
			case DISPLAY -> {
				JsonObject loc = json.has("location") ? json.getAsJsonObject("location") : new JsonObject();
				int color = 0xFFFFFFFF;
				if (json.has("color")) {
					JsonElement c = json.get("color");
					color = c.isJsonObject() ? c.getAsJsonObject().get("color").getAsInt() : c.getAsInt();
				}
				display(Apollo.string(json, "name"), Apollo.string(loc, "world"),
					Apollo.integer(loc, "x"), Apollo.integer(loc, "y"), Apollo.integer(loc, "z"), color, Apollo.bool(json, "hidden"),
					new Style(Apollo.bool(json, "show_beam"), Apollo.bool(json, "highlight_block"),
						json.has("highlight_block_line_width") ? json.get("highlight_block_line_width").getAsFloat() : 0));
			}
			case REMOVE -> remove(Apollo.string(json, "name"));
			case RESET -> reset();
			case SHOW -> setHidden(Apollo.string(json, "name"), false);
			case HIDE -> setHidden(Apollo.string(json, "name"), true);
			default -> {
				return false;
			}
		}
		return true;
	}

	// DisplayWaypointMessage { string name = 1; BlockLocation location = 2; Color color = 3; bool prevent_removal = 4;
	//                          bool hidden = 5; bool show_beam = 6; bool highlight_block = 7; float line_width = 8; }
	private static void readDisplay(ProtoReader r) {
		String name = "";
		ApolloLocation loc = new ApolloLocation("", 0, 0, 0);
		int color = 0xFFFFFFFF;
		boolean hidden = false, beam = false, highlight = false;
		float lineWidth = 0;
		while (r.next()) {
			switch (r.field()) {
				case 1 -> name = r.readString();
				case 2 -> loc = r.readBlockLocation();
				case 3 -> color = r.readColor();
				case 5 -> hidden = r.readBool();
				case 6 -> beam = r.readBool();
				case 7 -> highlight = r.readBool();
				case 8 -> lineWidth = r.readFloat();
				default -> r.skip();
			}
		}
		display(name, loc.world(), (int) loc.x(), (int) loc.y(), (int) loc.z(), color, hidden, new Style(beam, highlight, lineWidth));
	}

	private static void display(String name, String world, int x, int y, int z, int argb, boolean hidden, Style style) {
		if (name.isEmpty()) return;
		if ((argb >>> 24) == 0) argb |= 0xFF000000;
		String plain = Texts.strip(name).trim();
		String display = plain.isEmpty() ? "?" : plain.substring(0, plain.offsetByCodePoints(0, 1)).toUpperCase();
		// the dimension of server waypoints is not used: Apollo's world name decides where they are shown
		Waypoint waypoint = Waypoint.atBlock("apollo", x, y, z, argb, name, display);
		forget(waypoints.put(name, new ServerWaypoint(name, world, waypoint, hidden, style)));
		sent.add(waypoint);
		styles.put(waypoint, style);
		version++;
	}

	private static void remove(String name) {
		ServerWaypoint old = waypoints.remove(name);
		if (old != null) {
			forget(old);
			version++;
		}
	}

	private static void forget(ServerWaypoint old) {
		if (old == null) return;
		sent.remove(old.waypoint());
		styles.remove(old.waypoint());
	}

	private static void reset() {
		waypoints.clear();
		sent.clear();
		styles.clear();
		version++;
	}

	private static void setHidden(String name, boolean hidden) {
		ServerWaypoint w = waypoints.get(name);
		if (w != null && w.hidden() != hidden) {
			waypoints.put(name, w.withHidden(hidden));
			version++;
		}
	}
}
