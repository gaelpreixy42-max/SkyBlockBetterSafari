package dev.sbbs.mixin;

import dev.sbbs.client.EndGuardModel;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Obsidian Defender and the Seer their pieces and skins; other wither skeletons are left alone. */
@Mixin(WitherSkeletonRenderer.class)
public class WitherSkeletonRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new EndGuardModel<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>(
			(RenderLayerParent<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(SkeletonRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof dev.sbbs.client.VoidlingFlag flag && flag.sbbs$voidling() == dev.sbbs.client.VoidlingFlag.BLADESOUL) {
			ci.setReturnValue(dev.sbbs.client.NetherModel.skin(flag.sbbs$voidling()));
		}
		int kind = EndGuardModel.kind(state);
		if (kind != 0) ci.setReturnValue(EndGuardModel.skin(kind));
	}
}
