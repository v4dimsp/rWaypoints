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

import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.render.TextRenderer;

/** OneClient's look: palette and the few drawing primitives the waypoint screen is made of. */
final class Ui {
	static final int OVERLAY = 0xA0000000;
	static final int PANEL = 0xF2101317;
	static final int SURFACE = 0xFF181C22;
	static final int SURFACE_HOVER = 0xFF20252D;
	static final int SURFACE_ACTIVE = 0xFF232A35;
	static final int BORDER = 0xFF262C35;
	static final int BORDER_HOVER = 0xFF3A414C;
	static final int FIELD = 0xFF0D1014;
	static final int ACCENT = 0xFF2C6BED;
	static final int ACCENT_HOVER = 0xFF4A82F2;
	static final int DANGER = 0xFFD9434B;
	static final int DANGER_HOVER = 0xFFE5636A;
	static final int TEXT = 0xFFE8EBF0;
	static final int MUTED = 0xFF8C93A0;
	static final int PLACEHOLDER = 0xFF5D6470;
	static final int ICON_IDLE = 0xFFB8BEC8;

	private Ui() {
	}

	/** rectangle with 2px rounded corners */
	static void round(int x0, int y0, int x1, int y1, int color) {
		GuiElement.fill(x0 + 2, y0, x1 - 2, y0 + 1, color);
		GuiElement.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, color);
		GuiElement.fill(x0, y0 + 2, x1, y1 - 2, color);
		GuiElement.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, color);
		GuiElement.fill(x0 + 2, y1 - 1, x1 - 2, y1, color);
	}

	static void outline(int x0, int y0, int x1, int y1, int color) {
		GuiElement.fill(x0, y0, x1, y0 + 1, color);
		GuiElement.fill(x0, y1 - 1, x1, y1, color);
		GuiElement.fill(x0, y0, x0 + 1, y1, color);
		GuiElement.fill(x1 - 1, y0, x1, y1, color);
	}

	static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	static void text(TextRenderer font, String s, int x, int y, int color) {
		font.draw(s, x, y, color, false);
	}

	static void centered(TextRenderer font, String s, int cx, int y, int color) {
		font.draw(s, cx - font.getWidth(s) / 2f, y, color, false);
	}
}
