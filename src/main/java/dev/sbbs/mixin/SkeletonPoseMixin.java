package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the skeleton's own arms. */
@Mixin(SkeletonModel.class)
public class SkeletonPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(SkeletonRenderState state, CallbackInfo ci) {
		MobGait.humanoid((HumanoidModel<?>) (Object) this, state);
	}
}
