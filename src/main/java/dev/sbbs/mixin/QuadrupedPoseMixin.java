package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The posture of the Mushroom Bull; every other four-legged beast is left as it is. */
@Mixin(QuadrupedModel.class)
public class QuadrupedPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(LivingEntityRenderState state, CallbackInfo ci) {
		MobGait.bull(((Model<?>) (Object) this).root(), state);
	}
}
