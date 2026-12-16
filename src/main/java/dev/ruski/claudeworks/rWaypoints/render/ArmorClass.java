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

package dev.ruski.claudeworks.rWaypoints.render;

import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import org.polyfrost.compose.render.PolyColor;

/** HCF class of a player, from a full set of one armor material. */
enum ArmorClass {
	DIAMOND, BARD, ARCHER, ROGUE, MINER,
	/** mixed or no armor */
	NONE,
	/** player not loaded (too far away to see the armor) */
	UNKNOWN;

	static ArmorClass of(PlayerEntity player) {
		if (player == null) return UNKNOWN;
		ArmorItem.Material material = null;
		for (int i = 0; i < 4; i++) {
			var stack = player.inventory.getArmor(i);
			if (stack == null || !(stack.getItem() instanceof ArmorItem armor)) return NONE;
			if (material == null) material = armor.getMaterial();
			else if (material != armor.getMaterial()) return NONE;
		}
		if (material == null) return NONE;
		return switch (material) {
			case DIAMOND -> DIAMOND;
			case GOLD -> BARD;
			case CLOTH -> ARCHER;
			case CHAIN -> ROGUE;
			case IRON -> MINER;
		};
	}

	/** "Show classes" options */
	boolean isShown() {
		return switch (this) {
			case DIAMOND -> WaypointsConfig.showDiamond;
			case BARD -> WaypointsConfig.showBard;
			case ARCHER -> WaypointsConfig.showArcher;
			case ROGUE -> WaypointsConfig.showRogue;
			case MINER -> WaypointsConfig.showMiner;
			case NONE -> WaypointsConfig.showNoClass;
			case UNKNOWN -> WaypointsConfig.showOutOfRange;
		};
	}

	/** "Class colors" options; players without a class use the "No class" colour or else {@code fallback} */
	int color(int fallback) {
		return switch (this) {
			case DIAMOND -> argb(WaypointsConfig.diamondColor, 0xFF55FFFF);
			case BARD -> argb(WaypointsConfig.bardColor, 0xFFFFAA00);
			case ARCHER -> argb(WaypointsConfig.archerColor, 0xFFAA5500);
			case ROGUE -> argb(WaypointsConfig.rogueColor, 0xFFAAAAAA);
			case MINER -> argb(WaypointsConfig.minerColor, 0xFFFFFFFF);
			case NONE, UNKNOWN -> argb(WaypointsConfig.noClassColor, fallback);
		};
	}

	static int argb(PolyColor color, int fallback) {
		return color == null ? fallback : color.getArgb();
	}
}
