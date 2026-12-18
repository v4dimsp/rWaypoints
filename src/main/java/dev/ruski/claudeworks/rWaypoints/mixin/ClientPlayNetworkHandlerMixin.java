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

package dev.ruski.claudeworks.rWaypoints.mixin;

import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.Apollo;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.network.packet.s2c.play.LoginS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loads the waypoints of the joined server and connects to its Apollo API. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

	@Inject(method = "handleLogin", at = @At("TAIL"))
	private void rwaypoints$onLogin(LoginS2CPacket packet, CallbackInfo ci) {
		RWaypoints.WAYPOINTS.storage().load();
		Apollo.reset();
		if (WaypointsConfig.apolloWaypoints) {
			Apollo.register((ClientPlayNetworkHandler) (Object) this);
		}
	}

	// after the packet was moved to the main thread: runs exactly once, on the client thread
	@Inject(method = "handleCustomPayload", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V", shift = At.Shift.AFTER), cancellable = true)
	private void rwaypoints$onCustomPayload(CustomPayloadS2CPacket packet, CallbackInfo ci) {
		String channel = packet.getChannel();
		if (!Apollo.isChannel(channel)) return;
		ci.cancel();
		if (!WaypointsConfig.apolloWaypoints) return;
		PacketByteBuf buf = packet.getData();
		try {
			byte[] data = new byte[buf.readableBytes()];
			buf.getBytes(buf.readerIndex(), data);
			Apollo.handle(channel, data);
		} finally {
			buf.release();
		}
	}
}
