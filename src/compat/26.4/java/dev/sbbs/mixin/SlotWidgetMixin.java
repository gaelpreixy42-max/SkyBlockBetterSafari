package dev.sbbs.mixin;

import dev.sbbs.client.items.SbMenus;
import dev.sbbs.compat.Mc;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In a redrawn menu: no background panes, nothing on pointing at them. The 26.4 version. */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void sbbs$hide(GuiGraphicsExtractor g, CallbackInfo ci) {
		Screen screen = Mc.screen();
		var slot = ((SlotWidget) (Object) this).slot();
		if (screen != null && (SbMenus.leftOut(screen, slot) || SbMenus.active(screen) && SbMenus.hidden(slot.getItem()))) {
			ci.cancel();
		}
	}

	/** A redrawn menu lights its own tiles. */
	@Inject(method = "extractSlotHighlight", at = @At("HEAD"), cancellable = true)
	private void sbbs$noHighlight(GuiGraphicsExtractor g, Identifier sprite, CallbackInfo ci) {
		if (SbMenus.active(Mc.screen())) ci.cancel();
	}

	@Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
	private void sbbs$noPaneTooltip(GuiGraphicsExtractor g, CallbackInfo ci) {
		Screen screen = Mc.screen();
		var slot = ((SlotWidget) (Object) this).slot();
		if (SbMenus.active(screen) && SbMenus.blank(slot.getItem())) ci.cancel();
	}
}
