package dev.sbbs.mixin;

import dev.sbbs.client.DemonlordModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.monster.blaze.BlazeModel;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Inferno Demonlord its extra pieces and skin; other blazes are left alone. */
@Mixin(BlazeRenderer.class)
public class DemonlordRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new DemonlordModel(
			(RenderLayerParent<LivingEntityRenderState, BlazeModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(LivingEntityRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag)) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.DEMONLORD + 1;
		if (tier >= 1 && tier <= DemonlordModel.TIERS) ci.setReturnValue(DemonlordModel.skin(tier));
	}
}
