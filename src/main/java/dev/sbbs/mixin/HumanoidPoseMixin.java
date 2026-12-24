package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Also poses the armour, which is a humanoid model of its own. */
@Mixin(HumanoidModel.class)
public class HumanoidPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(HumanoidRenderState state, CallbackInfo ci) {
		MobGait.humanoid((HumanoidModel<?>) (Object) this, state);
	}
}
