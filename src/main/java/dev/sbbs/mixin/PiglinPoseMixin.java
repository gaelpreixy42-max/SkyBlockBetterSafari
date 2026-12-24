package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.monster.piglin.AbstractPiglinModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the piglin's own arms and ears. */
@Mixin(AbstractPiglinModel.class)
public class PiglinPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(HumanoidRenderState state, CallbackInfo ci) {
		MobGait.humanoid((HumanoidModel<?>) (Object) this, state);
	}
}
