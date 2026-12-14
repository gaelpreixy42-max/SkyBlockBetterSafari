package dev.sbbs.mixin;

import dev.sbbs.client.SmoothTeleport;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holds the view back for a moment after a teleport. See {@link SmoothTeleport}. */
@Mixin(Camera.class)
public abstract class CameraMixin {

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	public abstract Vec3 position();

	@Shadow
	public abstract boolean isDetached();

	@Inject(method = "update", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
	private void sbbs$glide(DeltaTracker delta, CallbackInfo ci) {
		if (isDetached()) return;
		Vec3 behind = SmoothTeleport.remaining(System.currentTimeMillis());
		if (behind != Vec3.ZERO) setPosition(position().add(behind));
	}
}
