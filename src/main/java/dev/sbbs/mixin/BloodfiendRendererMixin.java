package dev.sbbs.mixin;

import dev.sbbs.client.BloodfiendModel;
import dev.sbbs.client.OutlawModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the server's characters their pieces and skins: the Bloodfiend, the Mage Outlaw and the Duke. */
@Mixin(AvatarRenderer.class)
public class BloodfiendRendererMixin {

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void sbbs$layer(CallbackInfo ci) {
		((LayerAdderAccessor) this).sbbs$addLayer(new BloodfiendModel(
			(RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this));
		((LayerAdderAccessor) this).sbbs$addLayer(new OutlawModel(
			(RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(AvatarRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag)) return;
		int kind = flag.sbbs$voidling();
		if (kind == VoidlingFlag.MAGE_OUTLAW || kind == VoidlingFlag.BARBARIAN_DUKE) ci.setReturnValue(OutlawModel.skin(kind));
		int tier = kind - VoidlingFlag.BLOODFIEND + 1;
		if (tier >= 1 && tier <= BloodfiendModel.TIERS) ci.setReturnValue(BloodfiendModel.skin(tier));
	}
}
