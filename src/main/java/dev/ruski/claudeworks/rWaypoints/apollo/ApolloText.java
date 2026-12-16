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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the text of Apollo's two text formats: protobuf {@code Component}s and Adventure JSON strings. */
final class ApolloText {
	private static final Pattern JSON_TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

	private ApolloText() {
	}

	// Component { string content = 1; Color color = 2; repeated enum decorators = 3; repeated Component children = 4; }
	static String component(ProtoReader r) {
		StringBuilder sb = new StringBuilder();
		while (r.next()) {
			switch (r.field()) {
				case 1 -> sb.append(r.readString());
				case 4 -> sb.append(component(r.readMessage()));
				default -> r.skip();
			}
		}
		return sb.toString();
	}

	/** plain legacy text ("§eName"), a JSON string or a JSON text component: concatenates every "text" value */
	static String fromJson(String line) {
		if (line == null) return "";
		String t = line.trim();
		if (!t.startsWith("{") && !t.startsWith("[")) {
			return t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"") ? t.substring(1, t.length() - 1) : line;
		}
		StringBuilder sb = new StringBuilder();
		Matcher m = JSON_TEXT.matcher(t);
		while (m.find()) {
			sb.append(m.group(1).replace("\\\"", "\"").replace("\\\\", "\\"));
		}
		return sb.toString();
	}
}
