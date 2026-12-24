package dev.sbbs.mixin;

import dev.sbbs.client.EndermanPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The endermen with a look of their own stand and walk their own way; other endermen are left alone. */
@Mixin(EndermanModel.class)
public class VoidlingPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(EndermanRenderState state, CallbackInfo ci) {
		EndermanPose.apply((HumanoidModel<?>) (Object) this, state);
	}
}
