package dev.sbbs.mixin;

import dev.sbbs.client.items.EnchantView;
import dev.sbbs.client.items.HexView;
import dev.sbbs.client.items.ItemListOverlay;
import dev.sbbs.client.items.SkyView;
import dev.sbbs.client.items.StorageView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws what the mod lays over an inventory just before the game draws its tooltips, so that an
 * item's description is always on top. A screen event would come after them.
 */
@Mixin(Screen.class)
public class ScreenMixin {

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V"))
	private void sbbs$overlays(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (!((Object) this instanceof AbstractContainerScreen<?> screen)) return;
		if (screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen chest) {
			dev.sbbs.client.items.AuctionPanel.over(chest, g);
			dev.sbbs.client.items.DungeonChestPanel.over(chest, g);
		}
		StorageView.over(screen, g, mouseX, mouseY, delta);
		EnchantView.over(screen, g, mouseX, mouseY, delta);
		HexView.over(screen, g, mouseX, mouseY, delta);
		SkyView.over(screen, g, mouseX, mouseY, delta);
		ItemListOverlay.draw(screen, g, mouseX, mouseY, delta);
	}
}
