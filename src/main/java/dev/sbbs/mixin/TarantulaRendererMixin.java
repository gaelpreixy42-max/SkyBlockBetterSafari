package dev.sbbs.mixin;

import dev.sbbs.client.CrimsonModels;
import dev.sbbs.client.TarantulaModel;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the Tarantula Broodfather and the Flaming Spider their pieces; other spiders are left alone. */
@Mixin(SpiderRenderer.class)
public class TarantulaRendererMixin {

	// The one constructor the other ends in, so that the layer is added once.
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Lnet/minecraft/client/model/geom/ModelLayerLocation;)V",
		at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new TarantulaModel(
			(RenderLayerParent<LivingEntityRenderState, SpiderModel>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new CrimsonModels.Spider(
			(RenderLayerParent<LivingEntityRenderState, SpiderModel>) (Object) this));
	}
}
