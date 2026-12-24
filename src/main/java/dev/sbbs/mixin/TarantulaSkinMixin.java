package dev.sbbs.mixin;

import dev.sbbs.client.CrimsonModels;
import dev.sbbs.client.TarantulaModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.renderer.entity.CaveSpiderRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Tarantula Broodfather's or the Flaming Spider's skin, in place of the spider's or the cave spider's. */
@Mixin({SpiderRenderer.class, CaveSpiderRenderer.class})
public class TarantulaSkinMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(LivingEntityRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag)) return;
		net.minecraft.resources.Identifier mini = dev.sbbs.client.MinibossModel.skin(flag.sbbs$voidling());
		if (mini != null) {
			ci.setReturnValue(mini);
			return;
		}
		net.minecraft.resources.Identifier beast = dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling());
		if (beast != null) {
			ci.setReturnValue(beast);
			return;
		}
		int tier = flag.sbbs$voidling() - VoidlingFlag.TARANTULA + 1;
		if (tier >= 1 && tier <= TarantulaModel.TIERS) ci.setReturnValue(TarantulaModel.skin(tier));
		if (flag.sbbs$voidling() == VoidlingFlag.FLAMING_SPIDER) ci.setReturnValue(CrimsonModels.SPIDER_SKIN);
	}
}
