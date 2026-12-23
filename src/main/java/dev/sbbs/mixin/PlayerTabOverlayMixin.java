package dev.sbbs.mixin;

import dev.sbbs.client.CookieWarning;
import dev.sbbs.client.CreatorBadge;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The tab list: what to write on a row, and the text the server puts under it. */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {

	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void sbbs$creatorBadge(PlayerInfo info, CallbackInfoReturnable<Component> result) {
		result.setReturnValue(CreatorBadge.decorate(result.getReturnValue()));
	}

	@Inject(method = "setFooter", at = @At("HEAD"))
	private void sbbs$footer(Component footer, CallbackInfo ci) {
		CookieWarning.onFooter(footer);
	}
}
