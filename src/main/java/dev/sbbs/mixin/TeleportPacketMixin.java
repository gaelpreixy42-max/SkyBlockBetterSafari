package dev.sbbs.mixin;

import dev.sbbs.client.SmoothTeleport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes where the player was and where the server put them. Changes nothing of the packet. */
@Mixin(ClientPacketListener.class)
public abstract class TeleportPacketMixin {

	@Inject(method = "handleMovePlayer", at = @At("HEAD"))
	private void sbbs$before(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		// The handler is first entered on the network thread, which only passes it on.
		if (Minecraft.getInstance().isSameThread()) SmoothTeleport.beforeServerMove();
	}

	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void sbbs$after(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		SmoothTeleport.afterServerMove();
	}
}
