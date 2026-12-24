package dev.sbbs.mixin;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives a rare mob or a boss its skin; every other keeps its own. */
@Mixin(AvatarRenderer.class)
public class CharacterSkinMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$beast(AvatarRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof dev.sbbs.client.VoidlingFlag flag) {
			Identifier beast = dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling());
			if (beast != null) ci.setReturnValue(beast);
		}
	}
}
