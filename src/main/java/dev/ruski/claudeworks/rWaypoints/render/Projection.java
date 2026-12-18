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

package dev.ruski.claudeworks.rWaypoints.render;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * The camera of the last rendered world frame. HUD elements are projected with exactly the matrices the world was
 * drawn with (view bobbing, hurt cam, FOV changes, third person, ...), so they stay glued to the world while moving.
 * Screens that draw the HUD themselves (OneClient's HUD editor, ...) pass another partial tick to the HUD; reusing
 * the world's camera keeps labels from shaking there too.
 */
final class Projection {
	private static final int GL_MODELVIEW_MATRIX = 2982, GL_PROJECTION_MATRIX = 2983;

	private final Matrix4f viewProjection = new Matrix4f();
	private final Matrix4f modelView = new Matrix4f();
	private final FloatBuffer buffer = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
	private final Vector4f tmp = new Vector4f();
	private final float[] screen = new float[2];

	private boolean captured;
	private float tickDelta;
	private Vec3d cameraPos;
	/** world origin of the captured matrices: interpolated feet position of the camera entity */
	private double originX, originY, originZ;

	/** called during the world pass, while the camera transform is active */
	void capture(Entity camera, float tickDelta) {
		this.tickDelta = tickDelta;
		cameraPos = Camera.getPos(camera, tickDelta);
		originX = camera.prevTickX + (camera.x - camera.prevTickX) * tickDelta;
		originY = camera.prevTickY + (camera.y - camera.prevTickY) * tickDelta;
		originZ = camera.prevTickZ + (camera.z - camera.prevTickZ) * tickDelta;
		buffer.clear();
		GlStateManager.getFloat(GL_MODELVIEW_MATRIX, buffer);
		modelView.set(buffer);
		buffer.clear();
		GlStateManager.getFloat(GL_PROJECTION_MATRIX, buffer);
		viewProjection.set(buffer).mul(modelView);
		captured = true;
	}

	void reset() {
		captured = false;
	}

	boolean isCaptured() {
		return captured;
	}

	float tickDelta() {
		return tickDelta;
	}

	Vec3d cameraPos() {
		return cameraPos;
	}

	double originX() {
		return originX;
	}

	double originY() {
		return originY;
	}

	double originZ() {
		return originZ;
	}

	/**
	 * @param width  width of what is drawn there (keeps it fully on screen near the edges), GUI units
	 * @param height its height
	 * @return the GUI position of the world point (an array reused by the next call), or null when it is not on screen
	 */
	float[] toScreen(double x, double y, double z, float width, float height, int guiWidth, int guiHeight) {
		tmp.set((float) (x - originX), (float) (y - originY), (float) (z - originZ), 1).mul(viewProjection);
		if (tmp.w <= 0) return null;
		float px = tmp.x / tmp.w, py = tmp.y / tmp.w;
		if (px < -1.1f || px > 1.1f || py < -1.1f || py > 1.1f) return null;
		screen[0] = 0.5f * (guiWidth * (px + 1) - width * px);
		screen[1] = guiHeight * (0.5f - py / 2) + (height * py) / 2f;
		return screen;
	}
}
