package dev.sbbs.mixin;

import dev.sbbs.client.MobGait;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The stalk of the Tarantulas and the Flaming Spider. */
@Mixin(SpiderModel.class)
public class SpiderPoseMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
	private void sbbs$pose(LivingEntityRenderState state, CallbackInfo ci) {
		MobGait.spider(((Model<?>) (Object) this).root(), state);
	}
}
