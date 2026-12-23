package dev.sbbs.mixin;

import dev.sbbs.client.FanaticModel;
import dev.sbbs.client.SeraphModel;
import dev.sbbs.client.VoidlingFlag;
import dev.sbbs.client.VoidlingModel;
import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Voidlings their skins and its extra pieces; other endermen are left alone. */
@Mixin(EndermanRenderer.class)
public class VoidlingRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new VoidlingModel(
			(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new SeraphModel(
			(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new FanaticModel(
			(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(EndermanRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag)) return;
		if (flag.sbbs$voidling() == VoidlingFlag.EXTREMIST) ci.setReturnValue(VoidlingModel.SKIN);
		else if (flag.sbbs$voidling() == VoidlingFlag.FANATIC) ci.setReturnValue(FanaticModel.SKIN);
		else if (flag.sbbs$voidling() >= VoidlingFlag.SERAPH && flag.sbbs$voidling() < VoidlingFlag.REVENANT) {
			ci.setReturnValue(SeraphModel.skin(flag.sbbs$voidling() - VoidlingFlag.SERAPH + 1));
		}
	}
}
