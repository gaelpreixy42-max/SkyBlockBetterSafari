package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The prowl of the Sven wolves. */
@Mixin(WolfModel.class)
public class WolfPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/WolfRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(WolfRenderState state, CallbackInfo ci) {
		MobGait.wolf(((Model<?>) (Object) this).root(), state);
	}
}
