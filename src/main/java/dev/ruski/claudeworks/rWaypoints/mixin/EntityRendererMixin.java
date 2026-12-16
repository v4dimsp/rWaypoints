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

package dev.ruski.claudeworks.rWaypoints.mixin;

import dev.ruski.claudeworks.rWaypoints.apollo.ApolloNametags;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The same as {@link LivingEntityRendererMixin} for every vanilla nametag draw method: nametag mods (PolyNametag,
 * Cera, Sarcio, ...) skip the "should render" check but still end up here. {@code require = 0}: a method another
 * mod replaced is skipped.
 */
@Mixin(value = EntityRenderer.class, priority = 500)
public abstract class EntityRendererMixin {

	@Inject(method = "renderNameTag(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void rwaypoints$renderLabel(Entity entity, String text, double x, double y, double z, int maxDistance, CallbackInfo ci) {
		if (ApolloNametags.hidesNametag(entity)) ci.cancel();
	}

	@Inject(method = "renderNameTag(Lnet/minecraft/entity/Entity;DDDLjava/lang/String;FD)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void rwaypoints$renderScaledLabel(Entity entity, double x, double y, double z, String text, float scale, double distance, CallbackInfo ci) {
		if (ApolloNametags.hidesNametag(entity)) ci.cancel();
	}

	@Inject(method = "renderNameTag(Lnet/minecraft/entity/Entity;DDD)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void rwaypoints$renderNameTag(Entity entity, double x, double y, double z, CallbackInfo ci) {
		if (ApolloNametags.hidesNametag(entity)) ci.cancel();
	}
}
