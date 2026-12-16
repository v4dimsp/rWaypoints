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

package dev.ruski.claudeworks.rWaypoints.gui;

import static dev.ruski.claudeworks.rWaypoints.gui.Ui.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.ServerWaypointOverrides;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons;
import dev.ruski.claudeworks.rWaypoints.util.Texts;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;

/**
 * Waypoint list and editor in OneClient's style: dark rounded panels, blue accent, no vanilla widgets.
 * Lists the player's own waypoints and the ones the server sends (Apollo); both can be edited.
 */
public class WaypointManagerScreen extends Screen {
	private static final int[] PALETTE = {
		0xFFFFFFFF, 0xFFFF5555, 0xFFFFAA00, 0xFFFFFF55, 0xFF55FF55, 0xFF00AA00,
		0xFF55FFFF, 0xFF00AAAA, 0xFF2C6BED, 0xFF5555FF, 0xFFAA00AA, 0xFFFF55FF
	};
	private static final String TITLE = "rWaypoints", TAB_MINE = "Mis waypoints", TAB_SERVER = "Servidor";
	private static final int KEY_ESCAPE = 1;
	private static final int ROW_H = 20, HEADER_BUTTON_H = 16;
	private static final int ICON_CELL = 16, SWATCH = 11;
	private static final int FLASH_MILLIS = 1800;

	private enum Tab {MINE, SERVER}

	/** one list row: one of the player's waypoints or a server one */
	private record Row(Waypoint waypoint, String serverName, boolean hiddenLocally) {
		boolean server() {
			return serverName != null;
		}
	}

	private final Screen parent;
	private Tab tab = Tab.MINE;
	private final List<Row> rows = new ArrayList<>();
	private float scroll;
	private Row selected;

	private final TextField search = new TextField(40);
	private final TextField nameField = new TextField(64);
	private final TextField hexField = new TextField(7);
	private final TextField xField = new TextField(10), yField = new TextField(6), zField = new TextField(10);
	private final TextField[] fields = {search, nameField, hexField, xField, yField, zField};
	private int editColor;
	private int editIcon;
	private boolean editHidden;

	private String status;
	private long statusUntil;

	// layout, computed in init()
	private int px, py, pw, ph;
	private int listX, listY, listW, listH;
	private int edX, edW, formX, formW;
	private int tabMineX, tabMineW, tabServerX, tabServerW, newButtonX, closeX;
	private int iconY, iconsPerRow, colorY, swatchesPerRow, positionY, buttonY, buttonW;

	public WaypointManagerScreen(Screen parent) {
		this.parent = parent;
	}

	/** opens the list (keybind / config button); only in a world */
	public static void open() {
		var mc = Minecraft.getInstance();
		if (mc.world != null) mc.openScreen(new WaypointManagerScreen(null));
	}

	@Override
	public void init() {
		pw = Math.min(width - 20, 470);
		ph = Math.min(height - 20, 290);
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		tabMineX = px + 27 + textRenderer.getWidth(TITLE) + 14;
		tabMineW = textRenderer.getWidth(TAB_MINE) + 14;
		tabServerX = tabMineX + tabMineW + 4;
		tabServerW = textRenderer.getWidth(TAB_SERVER) + 14;
		closeX = px + pw - 24;
		newButtonX = closeX - 6 - 64;

		listX = px + 10;
		listW = (int) ((pw - 30) * 0.46f);
		listY = py + 58;
		listH = py + ph - 10 - listY;
		search.setBounds(listX, py + 36, listW, 16);

		edX = listX + listW + 10;
		edW = px + pw - 10 - edX;
		formX = edX + 10;
		formW = edW - 20;
		int y = py + 44 + 13; // section title, then "Nombre"
		nameField.setBounds(formX, y + 10, formW, 16);
		iconY = y + 32 + 11;
		iconsPerRow = Math.max(1, (formW + 2) / (ICON_CELL + 2));
		colorY = iconY + rowsOf(WaypointIcons.IDS.length, iconsPerRow) * (ICON_CELL + 2) + 5 + 11;
		swatchesPerRow = Math.max(1, (formW - 64) / (SWATCH + 3));
		hexField.setBounds(formX + formW - 58, colorY - 1, 58, 14);
		positionY = colorY + rowsOf(PALETTE.length, swatchesPerRow) * (SWATCH + 3) + 5 + 11;
		int fw = (formW - 8) / 3;
		xField.setBounds(formX, positionY, fw, 16);
		yField.setBounds(formX + fw + 4, positionY, fw, 16);
		zField.setBounds(formX + 2 * (fw + 4), positionY, fw, 16);
		buttonY = py + ph - 10 - 8 - 16;
		buttonW = (formW - 6) / 2;

		reload();
	}

	private static int rowsOf(int count, int perRow) {
		return (count + perRow - 1) / perRow;
	}

	private void reload() {
		rows.clear();
		String query = search.text.trim().toLowerCase(Locale.ROOT);
		if (tab == Tab.MINE) {
			for (Waypoint w : RWaypoints.WAYPOINTS.own()) {
				if (matches(w, query)) rows.add(new Row(w, null, false));
			}
		} else {
			for (ApolloWaypoints.Entry e : ApolloWaypoints.entries()) {
				if (matches(e.shown(), query)) rows.add(new Row(e.shown(), e.serverName(), e.hiddenLocally()));
			}
		}
		if (selected != null) {
			Row match = null;
			for (Row r : rows) {
				if (selected.server() ? selected.serverName.equals(r.serverName) : r.waypoint == selected.waypoint) match = r;
			}
			select(match);
		}
		clampScroll();
	}

	private static boolean matches(Waypoint w, String query) {
		return query.isEmpty() || Texts.strip(w.name()).toLowerCase(Locale.ROOT).contains(query);
	}

	private void select(Row row) {
		selected = row;
		for (TextField f : fields) f.focused = false;
		if (row == null) return;
		Waypoint w = row.waypoint;
		nameField.text = w.name();
		editColor = w.opaqueColor();
		hexField.text = hex(editColor);
		editIcon = WaypointIcons.indexOf(w.display());
		editHidden = row.hiddenLocally;
		xField.text = String.valueOf(w.blockX());
		yField.text = String.valueOf(w.blockY());
		zField.text = String.valueOf(w.blockZ());
	}

	// ------------------------------------------------------------------ rendering

	@Override
	public void render(int mouseX, int mouseY, float delta) {
		GuiElement.fill(0, 0, width, height, OVERLAY);
		round(px, py, px + pw, py + ph, PANEL);
		GlStateManager.enableBlend();

		// header
		WaypointIcons.bind();
		WaypointIcons.draw(0, px + 10, py + 9, 12, ACCENT);
		text(TITLE, px + 27, py + 11, TEXT);
		renderTab(mouseX, mouseY, tabMineX, tabMineW, TAB_MINE, Tab.MINE);
		renderTab(mouseX, mouseY, tabServerX, tabServerW, TAB_SERVER, Tab.SERVER);
		button(mouseX, mouseY, newButtonX, py + 7, 64, HEADER_BUTTON_H, "+ Nuevo", ACCENT, ACCENT_HOVER);
		text("\u2715", closeX + 3, py + 11, inside(mouseX, mouseY, closeX, py + 7, 14, HEADER_BUTTON_H) ? TEXT : MUTED);
		GuiElement.fill(px + 10, py + 29, px + pw - 10, py + 30, BORDER);

		// list
		search.render(textRenderer, mouseX, mouseY, "Buscar...");
		round(listX, listY, listX + listW, listY + listH, SURFACE);
		renderList(mouseX, mouseY);

		// editor
		round(edX, py + 36, edX + edW, py + ph - 10, SURFACE);
		if (selected == null) {
			String hint = !rows.isEmpty() ? "Selecciona un waypoint"
				: tab == Tab.MINE ? "Aun no tienes waypoints" : "El servidor no ha enviado waypoints";
			centered(hint, edX + edW / 2, py + ph / 2, MUTED);
		} else {
			renderEditor(mouseX, mouseY);
		}

		if (status != null && System.currentTimeMillis() < statusUntil) {
			centered(status, px + pw / 2, py + ph + 4, TEXT);
		}
		GlStateManager.color4f(1, 1, 1, 1);
	}

	private void renderList(int mouseX, int mouseY) {
		if (rows.isEmpty()) {
			centered(tab == Tab.MINE ? "Sin waypoints" : "Sin waypoints del servidor", listX + listW / 2, listY + listH / 2 - 4, MUTED);
			return;
		}
		var player = minecraft.player;
		int first = (int) (scroll / ROW_H);
		int last = Math.min(rows.size(), first + listH / ROW_H + 2);
		for (int i = first; i < last; i++) {
			Row row = rows.get(i);
			int y = listY + 3 + i * ROW_H - (int) scroll;
			if (y + ROW_H - 2 <= listY || y >= listY + listH - 2) continue;
			boolean hover = inside(mouseX, mouseY, listX, Math.max(y, listY), listW, ROW_H - 2) && mouseY < listY + listH;
			int y0 = Math.max(y, listY + 2), y1 = Math.min(y + ROW_H - 2, listY + listH - 2);
			if (row == selected) {
				GuiElement.fill(listX + 3, y0, listX + listW - 3, y1, SURFACE_ACTIVE);
				GuiElement.fill(listX + 3, y0, listX + 5, y1, ACCENT);
			} else if (hover) {
				GuiElement.fill(listX + 3, y0, listX + listW - 3, y1, SURFACE_HOVER);
			}
			if (y < listY + 2 || y + ROW_H - 2 > listY + listH - 2) continue; // partially visible: background only

			Waypoint w = row.waypoint;
			drawIcon(w, listX + 9, y + 3, 12, w.opaqueColor());
			String dist = player == null ? "" : Math.round(w.distTo(player.x, player.y, player.z)) + "m";
			int distW = textRenderer.getWidth(dist);
			String name = textRenderer.trim(w.name(), listW - 30 - distW - 8);
			text(name, listX + 26, y + 5, row.hiddenLocally ? MUTED : TEXT);
			text(dist, listX + listW - 8 - distW, y + 5, MUTED);
		}
		// scrollbar
		int content = rows.size() * ROW_H + 4;
		if (content > listH) {
			int barH = Math.max(14, listH * listH / content);
			int barY = listY + (int) ((listH - barH) * (scroll / (content - listH)));
			GuiElement.fill(listX + listW - 3, barY + 2, listX + listW - 1, barY + barH - 2, BORDER);
		}
	}

	private void renderEditor(int mouseX, int mouseY) {
		boolean server = selected.server();
		int x = formX, w = formW;
		text(server ? "WAYPOINT DEL SERVIDOR" : "TU WAYPOINT", x, py + 44, MUTED);
		label("Nombre", x, py + 57);
		nameField.render(textRenderer, mouseX, mouseY, "Nombre");

		label("Icono", x, iconY - 11);
		WaypointIcons.bind();
		for (int i = 0; i < WaypointIcons.IDS.length; i++) {
			int cx = iconCellX(i), cy = iconCellY(i);
			boolean on = i == editIcon, hover = inside(mouseX, mouseY, cx, cy, ICON_CELL, ICON_CELL);
			if (on || hover) {
				GuiElement.fill(cx, cy, cx + ICON_CELL, cy + ICON_CELL, on ? SURFACE_ACTIVE : SURFACE_HOVER);
				if (on) outline(cx, cy, cx + ICON_CELL, cy + ICON_CELL, ACCENT);
				WaypointIcons.bind();
			}
			WaypointIcons.draw(i, cx + 2, cy + 2, ICON_CELL - 4, on ? editColor : ICON_IDLE);
		}

		label("Color", x, colorY - 11);
		for (int i = 0; i < PALETTE.length; i++) {
			int cx = swatchX(i), cy = swatchY(i);
			if ((PALETTE[i] & 0xFFFFFF) == (editColor & 0xFFFFFF)) outline(cx - 1, cy - 1, cx + SWATCH + 1, cy + SWATCH + 1, TEXT);
			GuiElement.fill(cx, cy, cx + SWATCH, cy + SWATCH, PALETTE[i]);
		}
		hexField.render(textRenderer, mouseX, mouseY, "#RRGGBB");

		label("Posicion", x, positionY - 11);
		if (server) {
			Waypoint wp = selected.waypoint;
			text("X " + wp.blockX() + "   Y " + wp.blockY() + "   Z " + wp.blockZ(), x, positionY + 3, TEXT);
			toggle(mouseX, mouseY, x, positionY + 18, "Ocultar este waypoint", editHidden);
		} else {
			xField.render(textRenderer, mouseX, mouseY, "X");
			yField.render(textRenderer, mouseX, mouseY, "Y");
			zField.render(textRenderer, mouseX, mouseY, "Z");
		}

		button(mouseX, mouseY, x, buttonY, buttonW, 16, "Guardar", ACCENT, ACCENT_HOVER);
		button(mouseX, mouseY, x + buttonW + 6, buttonY, buttonW, 16, server ? "Restablecer" : "Eliminar", DANGER, DANGER_HOVER);
	}

	private int iconCellX(int i) {
		return formX + (i % iconsPerRow) * (ICON_CELL + 2);
	}

	private int iconCellY(int i) {
		return iconY + (i / iconsPerRow) * (ICON_CELL + 2);
	}

	private int swatchX(int i) {
		return formX + (i % swatchesPerRow) * (SWATCH + 3);
	}

	private int swatchY(int i) {
		return colorY + (i / swatchesPerRow) * (SWATCH + 3);
	}

	// ------------------------------------------------------------------ input

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		for (TextField f : fields) f.focused = false;
		if (button != 0) return;

		// header
		if (inside(mouseX, mouseY, tabMineX, py + 7, tabMineW, HEADER_BUTTON_H)) {
			switchTab(Tab.MINE);
		} else if (inside(mouseX, mouseY, tabServerX, py + 7, tabServerW, HEADER_BUTTON_H)) {
			switchTab(Tab.SERVER);
		} else if (inside(mouseX, mouseY, newButtonX, py + 7, 64, HEADER_BUTTON_H)) {
			WaypointsConfig.openNewWaypointPage();
		} else if (inside(mouseX, mouseY, closeX, py + 7, 14, HEADER_BUTTON_H)) {
			close();
		} else if (search.contains(mouseX, mouseY)) {
			search.focused = true;
		} else if (inside(mouseX, mouseY, listX, listY, listW, listH)) {
			int index = (int) ((mouseY - listY - 3 + scroll) / ROW_H);
			if (index >= 0 && index < rows.size()) select(rows.get(index));
		} else if (selected != null) {
			editorClicked(mouseX, mouseY);
		}
	}

	private void editorClicked(int mouseX, int mouseY) {
		boolean server = selected.server();
		for (TextField f : new TextField[]{nameField, hexField, xField, yField, zField}) {
			if ((f == nameField || f == hexField || !server) && f.contains(mouseX, mouseY)) {
				f.focused = true;
				return;
			}
		}
		for (int i = 0; i < WaypointIcons.IDS.length; i++) {
			if (inside(mouseX, mouseY, iconCellX(i), iconCellY(i), ICON_CELL, ICON_CELL)) {
				editIcon = i;
				return;
			}
		}
		for (int i = 0; i < PALETTE.length; i++) {
			if (inside(mouseX, mouseY, swatchX(i), swatchY(i), SWATCH, SWATCH)) {
				editColor = PALETTE[i];
				hexField.text = hex(editColor);
				return;
			}
		}
		if (server && inside(mouseX, mouseY, formX, positionY + 18, formW, 12)) {
			editHidden = !editHidden;
		} else if (inside(mouseX, mouseY, formX, buttonY, buttonW, 16)) {
			save();
		} else if (inside(mouseX, mouseY, formX + buttonW + 6, buttonY, buttonW, 16)) {
			deleteOrReset();
		}
	}

	@Override
	public void handleMouse() {
		super.handleMouse();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0) return;
		int mouseX = Mouse.getEventX() * width / minecraft.width;
		int mouseY = height - Mouse.getEventY() * height / minecraft.height - 1;
		if (inside(mouseX, mouseY, listX, listY, listW, listH)) {
			scroll -= Integer.signum(wheel) * ROW_H * 2;
			clampScroll();
		}
	}

	@Override
	protected void keyPressed(char chr, int key) {
		if (key == KEY_ESCAPE) {
			close();
			return;
		}
		for (TextField f : fields) {
			if (!f.focused) continue;
			f.type(chr, key);
			if (f == search) {
				reload();
			} else if (f == hexField) {
				Integer parsed = parseHex(hexField.text);
				if (parsed != null) editColor = parsed;
			}
			return;
		}
	}

	private void switchTab(Tab tab) {
		if (this.tab == tab) return;
		this.tab = tab;
		selected = null;
		scroll = 0;
		reload();
	}

	private void clampScroll() {
		int max = Math.max(0, rows.size() * ROW_H + 4 - listH);
		scroll = Math.max(0, Math.min(scroll, max));
	}

	// ------------------------------------------------------------------ actions

	private void save() {
		String name = nameField.text.trim();
		if (name.isEmpty()) {
			flash("El nombre no puede estar vacio");
			return;
		}
		Waypoint w = selected.waypoint;
		String display = editIcon >= 0 ? WaypointIcons.display(editIcon) : w.display();
		if (selected.server()) {
			saveServerWaypoint(selected.serverName, w, name, display);
		} else {
			Integer x = parseInt(xField.text), y = parseInt(yField.text), z = parseInt(zField.text);
			if (x == null || y == null || z == null) {
				flash("Coordenadas no validas");
				return;
			}
			Waypoint updated = Waypoint.atBlock(w.dimension(), x, y, z, editColor, name, display);
			RWaypoints.WAYPOINTS.storage().replace(w, updated);
			selected = new Row(updated, null, false);
		}
		flash("Guardado");
		reload();
	}

	/** stores only what differs from what the server sent */
	private void saveServerWaypoint(String serverName, Waypoint shown, String name, String display) {
		ServerWaypointOverrides.set(serverName, null); // entries() now show the server's original
		Waypoint original = ApolloWaypoints.entries().stream()
			.filter(e -> e.serverName().equals(serverName)).map(ApolloWaypoints.Entry::shown)
			.findFirst().orElse(shown);
		ServerWaypointOverrides.set(serverName, new ServerWaypointOverrides.Override(
			name.equals(original.name()) ? null : name,
			editColor == original.opaqueColor() ? null : editColor,
			display.equals(original.display()) ? null : display,
			editHidden));
	}

	private void deleteOrReset() {
		if (selected.server()) {
			ServerWaypointOverrides.set(selected.serverName, null);
			flash("Restablecido al original del servidor");
		} else {
			RWaypoints.WAYPOINTS.storage().remove(selected.waypoint);
			selected = null;
			flash("Eliminado");
		}
		reload();
	}

	private void close() {
		minecraft.openScreen(parent);
	}

	@Override
	public boolean shouldPauseGame() {
		return false;
	}

	private void flash(String message) {
		status = message;
		statusUntil = System.currentTimeMillis() + FLASH_MILLIS;
	}

	// ------------------------------------------------------------------ drawing helpers

	private void renderTab(int mouseX, int mouseY, int x, int w, String label, Tab tab) {
		boolean active = this.tab == tab, hover = inside(mouseX, mouseY, x, py + 7, w, HEADER_BUTTON_H);
		if (active || hover) round(x, py + 7, x + w, py + 23, active ? SURFACE_ACTIVE : SURFACE_HOVER);
		text(label, x + 7, py + 11, active ? TEXT : MUTED);
		if (active) GuiElement.fill(x + 5, py + 22, x + w - 5, py + 23, ACCENT);
	}

	private void button(int mouseX, int mouseY, int x, int y, int w, int h, String label, int color, int hoverColor) {
		round(x, y, x + w, y + h, inside(mouseX, mouseY, x, y, w, h) ? hoverColor : color);
		centered(label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
	}

	private void toggle(int mouseX, int mouseY, int x, int y, String label, boolean on) {
		round(x, y + 1, x + 20, y + 11, on ? ACCENT : BORDER);
		int knob = on ? x + 11 : x + 2;
		round(knob, y + 2, knob + 7, y + 10, 0xFFFFFFFF);
		text(label, x + 26, y + 2, inside(mouseX, mouseY, x, y, 200, 12) ? TEXT : MUTED);
	}

	private void label(String label, int x, int y) {
		text(label, x, y, MUTED);
	}

	private void drawIcon(Waypoint w, int x, int y, int size, int color) {
		int index = WaypointIcons.indexOf(w.display());
		if (index >= 0) {
			WaypointIcons.bind();
			WaypointIcons.draw(index, x, y, size, color);
		} else {
			String d = w.display() == null || w.display().isEmpty() ? "?" : w.display();
			round(x, y, x + size, y + size, color);
			centered(textRenderer.trim(d, size), x + size / 2, y + (size - 8) / 2, 0xFF000000);
		}
	}

	private void text(String s, int x, int y, int color) {
		Ui.text(textRenderer, s, x, y, color);
	}

	private void centered(String s, int cx, int y, int color) {
		Ui.centered(textRenderer, s, cx, y, color);
	}

	private static String hex(int argb) {
		return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
	}

	private static Integer parseHex(String s) {
		String t = s.trim();
		if (t.startsWith("#")) t = t.substring(1);
		if (t.length() != 6) return null;
		try {
			return 0xFF000000 | Integer.parseInt(t, 16);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer parseInt(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
