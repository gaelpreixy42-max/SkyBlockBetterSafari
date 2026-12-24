package dev.sbbs.mixin;

import dev.sbbs.client.EndGuardModel;
import dev.sbbs.client.GhoulModel;
import dev.sbbs.client.LapisModel;
import dev.sbbs.client.MinerModel;
import dev.sbbs.client.RevenantModel;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the Revenant Horror, the ghouls, the Lapis and Miner Zombies their extra pieces; other zombies are left alone. */
@Mixin(ZombieRenderer.class)
public class RevenantRendererMixin {

	// The one constructor the other ends in, so that the layer is added once.
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Lnet/minecraft/client/model/geom/ModelLayerLocation;Lnet/minecraft/client/model/geom/ModelLayerLocation;Lnet/minecraft/client/renderer/entity/ArmorModelSet;Lnet/minecraft/client/renderer/entity/ArmorModelSet;)V",
		at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new RevenantModel(
			(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new MinerModel<ZombieRenderState, ZombieModel<ZombieRenderState>>(
			(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>>) (Object) this, false));
		((LayerAdderAccessor) this).sbbs$addLayer(new EndGuardModel<ZombieRenderState, ZombieModel<ZombieRenderState>>(
			(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new LapisModel(
			(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new GhoulModel(
			(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>>) (Object) this));
	}
}
