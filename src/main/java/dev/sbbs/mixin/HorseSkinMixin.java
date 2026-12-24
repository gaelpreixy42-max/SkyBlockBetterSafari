package dev.sbbs.mixin;

import net.minecraft.client.renderer.entity.UndeadHorseRenderer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Headless Horseman's steed its coat; every other horse keeps its own. */
@Mixin(UndeadHorseRenderer.class)
public class HorseSkinMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/EquineRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$beast(EquineRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof dev.sbbs.client.VoidlingFlag flag) {
			Identifier beast = dev.sbbs.client.BeastModel.skin(flag.sbbs$voidling());
			if (beast != null) ci.setReturnValue(beast);
		}
	}
}
