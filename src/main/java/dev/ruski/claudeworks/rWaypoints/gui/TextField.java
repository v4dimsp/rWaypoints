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
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.TextRenderer;

/** Minimal OneClient-looking single line text field. */
final class TextField {
	private static final int KEY_BACKSPACE = 14, KEY_ENTER = 28, KEY_NUMPAD_ENTER = 156;

	private final int maxLength;
	String text = "";
	boolean focused;
	private int x, y, w, h;

	TextField(int maxLength) {
		this.maxLength = maxLength;
	}

	void setBounds(int x, int y, int w, int h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}

	boolean contains(int mx, int my) {
		return Ui.inside(mx, my, x, y, w, h);
	}

	void render(TextRenderer font, int mouseX, int mouseY, String placeholder) {
		Ui.round(x, y, x + w, y + h, focused ? Ui.ACCENT : contains(mouseX, mouseY) ? Ui.BORDER_HOVER : Ui.BORDER);
		Ui.round(x + 1, y + 1, x + w - 1, y + h - 1, Ui.FIELD);
		int ty = y + (h - 8) / 2;
		if (text.isEmpty() && !focused) {
			Ui.text(font, placeholder, x + 5, ty, Ui.PLACEHOLDER);
			return;
		}
		String visible = font.trim(text, w - 12, true);
		Ui.text(font, visible, x + 5, ty, Ui.TEXT);
		if (focused && System.currentTimeMillis() / 500 % 2 == 0) {
			int cx = x + 5 + font.getWidth(visible);
			GuiElement.fill(cx, ty - 1, cx + 1, ty + 9, Ui.TEXT);
		}
	}

	void type(char chr, int key) {
		if (key == KEY_BACKSPACE) {
			if (!text.isEmpty()) text = text.substring(0, text.length() - 1);
		} else if (key == KEY_ENTER || key == KEY_NUMPAD_ENTER) {
			focused = false;
		} else if (Screen.isPaste(key)) {
			append(Screen.getClipboard());
		} else {
			append(String.valueOf(chr));
		}
	}

	private void append(String s) {
		if (s == null) return;
		StringBuilder sb = new StringBuilder(text);
		for (char c : s.toCharArray()) {
			if (c < ' ' || c == 127 || c == '\u00a7' || sb.length() >= maxLength) continue;
			sb.append(c);
		}
		text = sb.toString();
	}
}
