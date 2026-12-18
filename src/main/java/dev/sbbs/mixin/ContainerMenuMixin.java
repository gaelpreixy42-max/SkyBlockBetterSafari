package dev.sbbs.mixin;

import dev.sbbs.client.items.EnchantView;
import dev.sbbs.client.items.HexView;
import dev.sbbs.client.items.SbMenus;
import dev.sbbs.client.items.SkyView;
import dev.sbbs.client.items.StorageView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In a redrawn menu: no background panes, nothing on pointing at them, readable titles. */
@Mixin(AbstractContainerScreen.class)
public class ContainerMenuMixin {

	@Shadow
	protected Slot hoveredSlot;

	@Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
	private void sbbs$hide(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (SbMenus.leftOut(this, slot) || SbMenus.active(this) && SbMenus.hidden(slot.getItem())) ci.cancel();
	}

	/** The storage view and the enchantment table write their own headings. */
	@Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
	private void sbbs$noLabels(CallbackInfo ci) {
		if (StorageView.showing(this) || EnchantView.showing(this)
			|| HexView.showing(this) || SkyView.showing(this)) ci.cancel();
	}

	/** A redrawn menu lights its own tiles. */
	@Inject(method = {"extractSlotHighlightBack", "extractSlotHighlightFront"}, at = @At("HEAD"), cancellable = true)
	private void sbbs$noHighlight(CallbackInfo ci) {
		if (SbMenus.active(this)) ci.cancel();
	}

	@Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
	private void sbbs$noPaneTooltip(CallbackInfo ci) {
		if (SbMenus.active(this) && hoveredSlot != null && SbMenus.blank(hoveredSlot.getItem())) ci.cancel();
	}

	@ModifyArg(method = "extractLabels", index = 4, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
		ordinal = 0))
	private int sbbs$titleColour(int colour) {
		return SbMenus.active(this) ? SbMenus.textColour() : colour;
	}

	/** The word "Inventory", which goes with the inventory: a clear colour is not drawn. */
	@ModifyArg(method = "extractLabels", index = 4, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
		ordinal = 1))
	private int sbbs$inventoryColour(int colour) {
		if (SbMenus.inventoryLeftOut(this)) return 0;
		return SbMenus.active(this) ? SbMenus.textColour() : colour;
	}

	/** A slot that is not drawn cannot be pointed at, so that nothing unseen gets clicked. */
	@Inject(method = "getHoveredSlot", at = @At("RETURN"), cancellable = true)
	private void sbbs$unseen(CallbackInfoReturnable<Slot> cir) {
		Slot slot = cir.getReturnValue();
		if (slot != null && SbMenus.leftOut(this, slot)) cir.setReturnValue(null);
	}
}
