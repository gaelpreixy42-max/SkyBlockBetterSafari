package dev.sbbs.mixin;

import dev.sbbs.client.CrimsonModels;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.monster.slime.MagmaCubeModel;
import net.minecraft.client.renderer.entity.MagmaCubeRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Magma Cube Rider's mount its pieces and skin; other cubes are left alone. */
@Mixin(MagmaCubeRenderer.class)
public class MagmaCubeRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new CrimsonModels.Cube(
			(RenderLayerParent<SlimeRenderState, MagmaCubeModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/SlimeRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(SlimeRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof VoidlingFlag flag && (flag.sbbs$voidling() == VoidlingFlag.PACK_CUBE
				|| flag.sbbs$voidling() == VoidlingFlag.MAGMA_BOSS)) {
			ci.setReturnValue(dev.sbbs.client.NetherModel.skin(flag.sbbs$voidling()));
		}
		if (state instanceof VoidlingFlag flag && dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling()) != null) {
			ci.setReturnValue(dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling()));
		}
		if (state instanceof VoidlingFlag flag && flag.sbbs$voidling() == VoidlingFlag.MAGMA_RIDER) {
			ci.setReturnValue(CrimsonModels.CUBE_SKIN);
		}
	}
}
