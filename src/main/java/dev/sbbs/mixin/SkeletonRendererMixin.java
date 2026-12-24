package dev.sbbs.mixin;

import dev.sbbs.client.EndGuardModel;
import dev.sbbs.client.MinerModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Miner Skeleton and the Seer their pieces and skins; other skeletons are left alone. */
@Mixin(SkeletonRenderer.class)
public class SkeletonRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new MinerModel<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>(
			(RenderLayerParent<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>) (Object) this, true));
		((LayerAdderAccessor) this).sbbs$addLayer(new EndGuardModel<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>(
			(RenderLayerParent<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(SkeletonRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof VoidlingFlag flag && flag.sbbs$voidling() == VoidlingFlag.MINER) {
			ci.setReturnValue(MinerModel.SKELETON_SKIN);
		}
		int kind = EndGuardModel.kind(state);
		if (kind != 0) ci.setReturnValue(EndGuardModel.skin(kind));
	}
}
