package dev.sbbs.mixin;

import dev.sbbs.client.NetherModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the layer of the Crimson Isle's pieces on every living renderer: it draws on its own mobs only. */
@Mixin(LivingEntityRenderer.class)
public class NetherLayerMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$nether(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new dev.sbbs.client.MinibossModel(
			(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new dev.sbbs.client.BeastModel(
			(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new dev.sbbs.client.SculptModel(
			(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new dev.sbbs.client.AuraLayer(
			(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new NetherModel(
			(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (Object) this));
	}
}
