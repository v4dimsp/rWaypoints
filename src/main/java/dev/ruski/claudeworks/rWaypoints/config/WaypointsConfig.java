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

package dev.ruski.claudeworks.rWaypoints.config;

import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.gui.WaypointManagerScreen;
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.compose.render.PolyColor;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.config.v1.annotations.Button;
import org.polyfrost.oneconfig.api.config.v1.annotations.Color;
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown;
import org.polyfrost.oneconfig.api.config.v1.annotations.Number;
import org.polyfrost.oneconfig.api.config.v1.annotations.Text;
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper;
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind;
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI;
import org.polyfrost.oneconfig.api.ui.v1.page.ModConfigTarget;
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigDestination;

/**
 * All options of the mod, shown in OneClient's OneConfig menu (Right Shift / mod menu).
 * Values are plain static fields so reading them while rendering costs nothing.
 */
public class WaypointsConfig extends Config {
	// GLFW key codes (OneConfig keybinds)
	private static final int KEY_K = 75;
	private static final int KEY_N = 78;

	private static final String CONFIG_ID = "rwaypoints.json";
	private static final String NEW_WAYPOINT_CATEGORY = "New waypoint";

	/** set by keybinds / buttons, handled on the next client tick (main thread, outside the menu) */
	private static volatile Runnable pendingAction;

	// ---------------------------------------------------------------- general

	@Switch(title = "Show waypoints", description = "Master switch for everything this mod draws.", category = "General")
	public static boolean renderWaypoints = true;

	@Switch(title = "Waypoint labels", description = "Name and distance label of every waypoint.", category = "General")
	public static boolean renderWaypointsInWorld = true;

	@Switch(title = "Waypoint beams", description = "Beacon-like beam at your own waypoints.", category = "General")
	public static boolean waypointBeams = true;


	@Slider(title = "Label size", min = 0.5f, max = 2f, step = 0.05f, category = "General")
	public static float waypointTitleScale = 1f;

	@Switch(title = "Last death waypoint", description = "Creates a waypoint where you last died (replaces the previous one).", category = "General")
	public static boolean deathWaypoint = true;

	@Button(title = "Your waypoints", text = "Open", description = "List, edit and remove the waypoints you created.", category = "General")
	public static void openWaypoints() {
		pendingAction = WaypointManagerScreen::open;
	}


	// ---------------------------------------------------------------- new waypoint (opened directly by the keybind)

	@Text(title = "Name", placeholder = "Waypoint", category = NEW_WAYPOINT_CATEGORY)
	public static String newName = "Waypoint";

	@Dropdown(title = "Icon", options = {"Diamond", "Circle", "Square", "Triangle", "Star", "Heart", "Home", "Flag",
		"Shield", "Sword", "Crown", "Cross", "Arrow", "Skull", "Pickaxe", "Bolt"}, category = NEW_WAYPOINT_CATEGORY)
	public static int newIcon = 0;

	@Color(title = "Color", category = NEW_WAYPOINT_CATEGORY)
	public static PolyColor newColor = new PolyColor(0xFF55FF55, false, 0f);

	@Number(title = "X", min = -30000000, max = 30000000, category = NEW_WAYPOINT_CATEGORY, subcategory = "Position")
	public static int newX = 0;

	@Number(title = "Y", min = -64, max = 512, category = NEW_WAYPOINT_CATEGORY, subcategory = "Position")
	public static int newY = 64;

	@Number(title = "Z", min = -30000000, max = 30000000, category = NEW_WAYPOINT_CATEGORY, subcategory = "Position")
	public static int newZ = 0;

	@Button(title = "Use my position", text = "Here", description = "Fill X, Y and Z with where you are standing.", category = NEW_WAYPOINT_CATEGORY, subcategory = "Position")
	public static void useMyPosition() {
		fillPlayerPosition();
	}

	@Button(title = "Create waypoint", text = "Create", description = "Saves the waypoint in your current world and dimension.", category = NEW_WAYPOINT_CATEGORY, subcategory = "Position")
	public static void createWaypoint() {
		pendingAction = WaypointsConfig::createFromFields;
	}

	// ---------------------------------------------------------------- server (Apollo)

	@Switch(title = "Apollo (Lunar) support", description = "On: server waypoints, team arrow, claims and beams from Apollo; the server then treats you as Lunar Client and may rename players (see Real player names). Off: the server sees a normal client, nametags are 100% vanilla. Rejoin the server after changing.", category = "Server")
	public static boolean apolloWaypoints = true;

	@Switch(title = "Apollo nametags", description = "Off: the nametags the server sends through Apollo are ignored completely. On: their first line (name and colors) is used. Rejoin the server after turning it on.", category = "Server")
	public static boolean apolloNametags = false;
	@Switch(title = "Real player names", description = "Only with Apollo support on. When the name the server sends is not the one of the player's account, shows the account name (nicked players too). Does not use Apollo nametags. Off: names are left as the server sends them.", category = "Server")
	public static boolean realNames = true;

	@Switch(title = "Claim borders", description = "Claim and spawn borders sent by the server.", category = "Server")
	public static boolean serverBorders = true;

	// ---------------------------------------------------------------- team arrow

	private static final String ARROW = "Team arrow";

	@Switch(title = "Team arrow", description = "Marker above your teammates (Apollo team).", category = ARROW)
	public static boolean teamMarkers = true;

	@Slider(title = "Size", min = 0.5f, max = 3f, step = 0.1f, category = ARROW, subcategory = "Look")
	public static float arrowSize = 1f;

	@Slider(title = "Height above head", min = 0f, max = 3f, step = 0.05f, category = ARROW, subcategory = "Look")
	public static float arrowHeight = 0.75f;

	@Dropdown(title = "Shape", options = {"Arrow", "Diamond", "Circle", "Square", "Triangle", "Star", "Heart", "Home", "Flag",
		"Shield", "Sword", "Crown", "Cross", "Arrow (icon)", "Skull", "Pickaxe", "Bolt"}, category = ARROW, subcategory = "Look")
	public static int arrowShape = 0;

	@Switch(title = "Black outline", description = "Outline around the classic arrow.", category = ARROW, subcategory = "Look")
	public static boolean arrowOutline = true;

	@Slider(title = "Opacity", min = 0.1f, max = 1f, step = 0.05f, category = ARROW, subcategory = "Look")
	public static float arrowOpacity = 1f;

	@Switch(title = "Show name", description = "Teammate name above the arrow.", category = ARROW, subcategory = "Look")
	public static boolean arrowShowName = false;

	@Switch(title = "Show distance", description = "Distance to the teammate next to the arrow.", category = ARROW, subcategory = "Look")
	public static boolean arrowShowDistance = false;

	@Dropdown(title = "Color", options = {"Team color (server)", "Custom color", "Class color"}, category = ARROW, subcategory = "Color")
	public static int arrowColorMode = 0;

	@Color(title = "Custom color", category = ARROW, subcategory = "Color")
	public static PolyColor arrowColor = new PolyColor(0xFF55FF55, false, 0f);

	@Color(title = "Diamond", category = ARROW, subcategory = "Class colors")
	public static PolyColor diamondColor = new PolyColor(0xFF55FFFF, false, 0f);

	@Color(title = "Bard", category = ARROW, subcategory = "Class colors")
	public static PolyColor bardColor = new PolyColor(0xFFFFAA00, false, 0f);

	@Color(title = "Archer", category = ARROW, subcategory = "Class colors")
	public static PolyColor archerColor = new PolyColor(0xFFAA5500, false, 0f);

	@Color(title = "Rogue", category = ARROW, subcategory = "Class colors")
	public static PolyColor rogueColor = new PolyColor(0xFFAAAAAA, false, 0f);

	@Color(title = "Miner", category = ARROW, subcategory = "Class colors")
	public static PolyColor minerColor = new PolyColor(0xFFFFFFFF, false, 0f);

	@Color(title = "No class", category = ARROW, subcategory = "Class colors")
	public static PolyColor noClassColor = new PolyColor(0xFF55FF55, false, 0f);

	@Switch(title = "Diamond", description = "Full diamond armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showDiamond = true;

	@Switch(title = "Bard", description = "Full gold armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showBard = true;

	@Switch(title = "Archer", description = "Full leather armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showArcher = true;

	@Switch(title = "Rogue", description = "Full chainmail armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showRogue = true;

	@Switch(title = "Miner", description = "Full iron armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showMiner = true;

	@Switch(title = "No class", description = "Mixed or no armor.", category = ARROW, subcategory = "Show classes")
	public static boolean showNoClass = true;

	@Switch(title = "Out of render distance", description = "Teammates too far away to see their armor (class unknown).", category = ARROW, subcategory = "Show classes")
	public static boolean showOutOfRange = true;

	// ---------------------------------------------------------------- keybinds

	@Keybind(title = "Open waypoint list", category = "Keybinds")
	public static OneConfigKeybind waypointsMenuKey = KeybindHelper.builder().key(KEY_K)
		.action(() -> pendingAction = WaypointManagerScreen::open).register();

	@Keybind(title = "Create waypoint", category = "Keybinds")
	public static OneConfigKeybind createWaypointKey = KeybindHelper.builder().key(KEY_N)
		.action(() -> pendingAction = WaypointsConfig::openNewWaypointPage).register();

	@Keybind(title = "Toggle waypoints", category = "Keybinds")
	public static OneConfigKeybind toggleWaypointsKey = KeybindHelper.builder()
		.action(() -> pendingAction = () -> {
			renderWaypoints = !renderWaypoints;
			WaypointsConfig.INSTANCE.save();
		}).register();

	// declared last: the static option values above are initialised first
	public static final WaypointsConfig INSTANCE = new WaypointsConfig();

	private WaypointsConfig() {
		super(CONFIG_ID, "/assets/rwaypoints/icon.png", "rWaypoints", Category.UTILITY);
	}

	/** opens the OneConfig menu directly on the "New waypoint" section, pre-filled with the player position */
	public static void openNewWaypointPage() {
		var mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) return;
		set("newName", "Waypoint");
		fillPlayerPosition();
		OneConfigUI.open(new OneConfigDestination.ModConfig(new ModConfigTarget(CONFIG_ID, NEW_WAYPOINT_CATEGORY)));
	}

	/** runs what a keybind / button asked for; called every client tick (main thread, outside the menu) */
	public static void runPendingAction() {
		Runnable action = pendingAction;
		if (action != null) {
			pendingAction = null;
			action.run();
		}
	}

	private static void fillPlayerPosition() {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		set("newX", (int) Math.floor(player.x));
		set("newY", (int) Math.floor(player.y));
		set("newZ", (int) Math.floor(player.z));
	}

	/** "Create" button of the "New waypoint" section */
	private static void createFromFields() {
		var mc = Minecraft.getInstance();
		if (mc.world == null) return;
		String name = newName == null || newName.isBlank() ? "Waypoint" : newName.trim();
		int color = newColor == null ? 0xFF55FF55 : newColor.getArgb() | 0xFF000000;
		RWaypoints.WAYPOINTS.create(newX, newY, newZ, color, name, WaypointIcons.display(newIcon));
		mc.openScreen(null);
	}

	/** changes an option through OneConfig, so an open menu shows the new value */
	@SuppressWarnings("unchecked")
	private static void set(String id, Object value) {
		Property<Object> property = INSTANCE.tree == null ? null : (Property<Object>) INSTANCE.getProperty(id);
		if (property != null) {
			property.set(value);
			return;
		}
		switch (id) {
			case "newName" -> newName = (String) value;
			case "newX" -> newX = (Integer) value;
			case "newY" -> newY = (Integer) value;
			case "newZ" -> newZ = (Integer) value;
			default -> throw new IllegalArgumentException(id);
		}
	}
}
