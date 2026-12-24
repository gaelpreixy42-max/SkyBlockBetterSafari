package dev.sbbs.mixin;

import dev.sbbs.client.CrimsonModels;
import dev.sbbs.client.RedstonePiglinModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.monster.piglin.ZombifiedPiglinModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.ZombifiedPiglinRenderer;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Magma Cube's rider and the Redstone Piglin their pieces; other piglins are left alone. */
@Mixin(ZombifiedPiglinRenderer.class)
public class PiglinRiderRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new CrimsonModels.Rider(
			(RenderLayerParent<ZombifiedPiglinRenderState, ZombifiedPiglinModel>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new RedstonePiglinModel(
			(RenderLayerParent<ZombifiedPiglinRenderState, ZombifiedPiglinModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/ZombifiedPiglinRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(ZombifiedPiglinRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof VoidlingFlag flag && flag.sbbs$voidling() == VoidlingFlag.KADA_KNIGHT) {
			ci.setReturnValue(dev.sbbs.client.NetherModel.skin(flag.sbbs$voidling()));
		}
		if (state instanceof VoidlingFlag flag && flag.sbbs$voidling() == VoidlingFlag.REDSTONE) {
			ci.setReturnValue(RedstonePiglinModel.SKIN);
		}
	}
}
