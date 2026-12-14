package dev.sbbs.mixin;

import dev.sbbs.client.items.ItemListOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides Roughly Enough Items while our item list is in use, so the two do not sit on top of
 * each other. Its own setting is left alone, and without it this does nothing.
 */
@Pseudo
@Mixin(targets = "me.shedaniel.rei.impl.client.config.ConfigObjectImpl", remap = false)
public class ReiOverlayMixin {

	@Inject(method = "isOverlayVisible", at = @At("HEAD"), cancellable = true, require = 0)
	private void sbbs$takeOver(CallbackInfoReturnable<Boolean> cir) {
		if (ItemListOverlay.takesOver()) cir.setReturnValue(false);
	}
}
