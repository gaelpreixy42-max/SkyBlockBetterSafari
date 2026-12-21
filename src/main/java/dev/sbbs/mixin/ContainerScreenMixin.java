package dev.sbbs.mixin;

import dev.sbbs.client.items.EnchantView;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.items.HexView;
import dev.sbbs.client.items.SbMenus;
import dev.sbbs.client.items.SkyView;
import dev.sbbs.client.items.StorageView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws a SkyBlock menu in the mod's look instead of the chest's picture. */
@Mixin(ContainerScreen.class)
public abstract class ContainerScreenMixin extends AbstractContainerScreen<ChestMenu> {

	private ContainerScreenMixin(ChestMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	/**
	 * What lies behind a menu. The game's own dimming and blur are nearly black, which nothing
	 * see-through can be seen through: with see-through on, a light dimming takes their place.
	 */
	@Unique
	private void sbbs$behind(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (Fancy.seeThrough()) g.fill(0, 0, width, height, Draw.alpha(0xFF101010, 0.6f * Fancy.opacity()));
		else super.extractBackground(g, mouseX, mouseY, partialTick);
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void sbbs$menu(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		ContainerScreen screen = (ContainerScreen) (Object) this;
		if (StorageView.takes(screen)) {
			sbbs$behind(g, mouseX, mouseY, partialTick);
			StorageView.background(screen, g, mouseX, mouseY);
			ci.cancel();
			return;
		}
		if (SkyView.takes(screen)) {
			sbbs$behind(g, mouseX, mouseY, partialTick);
			SkyView.background(screen, g, mouseX, mouseY);
			ci.cancel();
			return;
		}
		if (HexView.takes(screen)) {
			sbbs$behind(g, mouseX, mouseY, partialTick);
			HexView.background(screen, g, mouseX, mouseY);
			ci.cancel();
			return;
		}
		if (EnchantView.takes(screen)) {
			sbbs$behind(g, mouseX, mouseY, partialTick);
			EnchantView.background(screen, g, mouseX, mouseY);
			ci.cancel();
			return;
		}
		if (!SbMenus.takes(screen)) return;
		// The dimming behind every screen, then the menu.
		sbbs$behind(g, mouseX, mouseY, partialTick);
		SbMenus.background(screen, g, mouseX, mouseY);
		ci.cancel();
	}
}
