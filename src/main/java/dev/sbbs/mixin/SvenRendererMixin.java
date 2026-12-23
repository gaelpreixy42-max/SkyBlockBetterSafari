package dev.sbbs.mixin;

import dev.sbbs.client.SvenModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Sven Packmaster its extra pieces and skin; other wolves are left alone. */
@Mixin(WolfRenderer.class)
public class SvenRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new SvenModel(
			(RenderLayerParent<WolfRenderState, WolfModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/WolfRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(WolfRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag) || state.isBaby) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.SVEN + 1;
		if (tier >= 1 && tier <= SvenModel.TIERS) ci.setReturnValue(SvenModel.skin(tier));
	}
}
