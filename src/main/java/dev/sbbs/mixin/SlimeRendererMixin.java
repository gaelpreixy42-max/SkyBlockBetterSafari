package dev.sbbs.mixin;

import dev.sbbs.client.EmeraldSlimeModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.monster.slime.SlimeModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Emerald Slime its pieces and heart; other slimes are left alone. */
@Mixin(SlimeRenderer.class)
public class SlimeRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new EmeraldSlimeModel(
			(RenderLayerParent<SlimeRenderState, SlimeModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/SlimeRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(SlimeRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof VoidlingFlag flag && flag.sbbs$voidling() == VoidlingFlag.EMERALD) {
			ci.setReturnValue(EmeraldSlimeModel.SKIN);
		}
	}
}
