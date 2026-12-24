package dev.sbbs.mixin;

import dev.sbbs.client.WitherLordFlag;
import dev.sbbs.client.WitherLordModel;
import net.minecraft.client.model.monster.wither.WitherBossModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.WitherBossRenderer;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the four wither lords their skins and extra pieces; other withers are left alone. */
@Mixin(WitherBossRenderer.class)
public class WitherLordRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new WitherLordModel(
			(RenderLayerParent<WitherRenderState, WitherBossModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/WitherRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(WitherRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof dev.sbbs.client.VoidlingFlag beast && dev.sbbs.client.BeastModel.skin(beast.sbbs$voidling()) != null) {
			ci.setReturnValue(dev.sbbs.client.BeastModel.skin(beast.sbbs$voidling()));
			return;
		}
		if (state instanceof WitherLordFlag flag && flag.sbbs$lord() != null) {
			ci.setReturnValue(WitherLordModel.skin(flag.sbbs$lord()));
		}
	}
}
