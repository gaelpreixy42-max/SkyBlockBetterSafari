package dev.sbbs.client.items;

import dev.sbbs.client.BazaarPrices;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the item list and the recipe screen draw alike. */
final class Panels {

	static final int CELL = 20;
	private static final Identifier SLOT = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/slot.png");

	private Panels() {
	}

	/** A solid card: the list must stay readable whatever the theme, even one without panels. */
	static void backing(GuiGraphicsExtractor g, int x, int y, int w, int h, float opacity) {
		Theme theme = Shade.theme();
		if (theme.panels() && !Shade.light()) {
			Draw.card(g, x, y, w, h, opacity);
			return;
		}
		Draw.round(g, x - 1, y - 1, w + 2, h + 2, 5, Draw.alpha(theme.border(), opacity));
		Draw.round(g, x, y, w, h, 4, Draw.alpha(Shade.pick(0x101010, 0xB4B7C0), opacity));
	}

	/** One item in its tinted square. */
	static void cell(GuiGraphicsExtractor g, ItemRepo.Entry e, int x, int y, boolean over) {
		int tint = Shade.theme().surface();
		// A tinted picture, as NotEnoughUpdates does: one shape a square however round. Drawing
		// the corners as rows of rectangles is what made a page of hundreds lag.
		g.blit(RenderPipelines.GUI_TEXTURED, SLOT, x + 1, y + 1, 0f, 0f, CELL - 2, CELL - 2, 72, 72, 72, 72,
			Draw.alpha(Shade.ink(tint), Shade.light() ? over ? 0.65f : 0.34f : over ? 0.55f : 0.18f));
		if (e != null) {
			RarityCircle.off = !ConfigManager.get().itemList.rarityColours;
			g.fakeItem(e.listIcon(), x + 2, y + 2);
			RarityCircle.off = false;
		}
	}

	static int tierColour(String tier) {
		return switch (tier) {
			case "UNCOMMON" -> 0xFF55FF55;
			case "RARE" -> 0xFF5555FF;
			case "EPIC" -> 0xFFAA00AA;
			case "LEGENDARY" -> 0xFFFFAA00;
			case "MYTHIC" -> 0xFFFF55FF;
			case "DIVINE" -> 0xFF55FFFF;
			case "SPECIAL", "VERY_SPECIAL" -> 0xFFFF5555;
			case "SUPREME", "ULTIMATE", "ADMIN" -> 0xFFAA0000;
			default -> 0xFFB8C0CC;
		};
	}

	static String number(double value) {
		return String.format(Locale.ENGLISH, value == Math.rint(value) ? "%,.0f" : "%,.2f", value);
	}

	/** Minecraft's own item tooltip, so it reads as on SkyBlock and resource packs can restyle it. */
	static void tooltip(GuiGraphicsExtractor g, Font font, ItemRepo.Entry e, int mouseX, int mouseY) {
		ItemStack stack = e.icon();
		if (ConfigManager.get().itemList.priceLine) {
			BazaarPrices.refreshIfStale();
			double price = BazaarPrices.price(e.id);
			if (price > 0) {
				stack = stack.copy();
				List<Component> lines = new ArrayList<>(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
				lines.add(ItemRepo.formatted("§7Bazaar §6" + number(Math.round(price * 10) / 10.0)));
				stack.set(DataComponents.LORE, new ItemLore(lines));
			}
		}
		g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
	}
}
