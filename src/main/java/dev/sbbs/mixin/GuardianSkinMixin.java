package dev.sbbs.mixin;

import net.minecraft.client.renderer.entity.GuardianRenderer;
import net.minecraft.client.renderer.entity.ElderGuardianRenderer;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives a rare mob or a boss its skin; every other keeps its own. */
@Mixin({GuardianRenderer.class, ElderGuardianRenderer.class})
public class GuardianSkinMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/GuardianRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$beast(GuardianRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof dev.sbbs.client.VoidlingFlag flag) {
			Identifier beast = dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling());
			if (beast != null) ci.setReturnValue(beast);
		}
	}
}
