package dev.sbbs.client.items;

import dev.sbbs.client.ConfigManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A circle behind an item, in the colour of the rarity its description states. Only the words of
 * the description count, never the colour of the name.
 */
public final class RarityCircle {

	private static final Identifier CIRCLE = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/menu/knob.png");

	/**
	 * The line that states the rarity: {@code LEGENDARY DUNGEON SWORD}, {@code a SHINY MYTHIC BOOTS a}
	 * (the lone letters are the scrambled ones of a recombobulated item). The whole line, so that a
	 * sentence that only mentions a rarity does not count.
	 */
	private static final Pattern LINE = Pattern.compile(
		"^(?:\\S )?(?:SHINY )?(VERY SPECIAL|SPECIAL|ULTIMATE|SUPREME|DIVINE|MYTHIC|LEGENDARY|EPIC|RARE|UNCOMMON|COMMON)"
			+ "(?: [A-Z]{2,})*(?: \\S)?$");

	/** Set by whoever draws items that must go without a circle. */
	static boolean off;

	private record Known(ItemLore lore, int colour) {
	}

	/** By stack, so that a description is read once and not at every frame. */
	private static final Map<ItemStack, Known> KNOWN = new WeakHashMap<>();

	private RarityCircle() {
	}

	/** Drawn just before the item itself, so that it lies behind it. */
	public static void behind(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (off || stack == null || stack.isEmpty() || !ConfigManager.get().menus.rarityColours) return;
		int colour = colour(stack);
		if (colour == 0) return;
		g.blit(RenderPipelines.GUI_TEXTURED, CIRCLE, x, y, 0f, 0f, 16, 16, 24, 24, 24, 24, colour & 0xFFFFFF | alpha());
	}

	/** The alpha the player's transparency leaves, in the top byte of a colour. */
	private static int alpha() {
		int transparency = Math.clamp(ConfigManager.get().menus.circleTransparency, 0, 90);
		return Math.round(255 * (100 - transparency) / 100f) << 24;
	}

	/** The letter for the colour-blind mode: drawn over the item, in the corner of the circle. */
	public static void letter(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		var menus = ConfigManager.get().menus;
		if (off || !menus.rarityLetters || !menus.rarityColours || stack == null || stack.isEmpty()) return;
		int colour = colour(stack);
		if (colour == 0) return;
		String letter = switch (colour) {
			case 0xFFFFFFFF -> "C";
			case 0xFF55FF55 -> "U";
			case 0xFF5555FF -> "R";
			case 0xFFAA00AA -> "E";
			case 0xFFFFAA00 -> "L";
			case 0xFFFF55FF -> "M";
			case 0xFF55FFFF -> "D";
			case 0xFFFF5555 -> special(stack) ? "V" : "S";
			default -> "X";
		};
		var font = net.minecraft.client.Minecraft.getInstance().font;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(0.7f, 0.7f);
		g.text(font, Component.literal(letter), 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
	}

	/** Whether the description says VERY SPECIAL rather than SPECIAL. */
	private static boolean special(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return false;
		for (Component line : lore.lines()) {
			if (line.getString().replaceAll("§.", "").contains("VERY SPECIAL")) return true;
		}
		return false;
	}

	private static int colour(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return 0;
		Known known = KNOWN.get(stack);
		if (known == null || known.lore() != lore) {
			known = new Known(lore, read(lore.lines()));
			KNOWN.put(stack, known);
		}
		return known.colour();
	}

	/** From the bottom up: an auction listing has its price lines under the rarity. */
	private static int read(List<Component> lines) {
		for (int i = lines.size() - 1; i >= 0; i--) {
			int colour = of(lines.get(i).getString());
			if (colour != 0) return colour;
		}
		return 0;
	}

	/** The colour of the rarity this line states, or 0. */
	static int of(String line) {
		Matcher found = LINE.matcher(line.replaceAll("§.", "").trim());
		if (!found.matches()) return 0;
		return switch (found.group(1)) {
			case "COMMON" -> 0xFFFFFFFF;
			case "UNCOMMON" -> 0xFF55FF55;
			case "RARE" -> 0xFF5555FF;
			case "EPIC" -> 0xFFAA00AA;
			case "LEGENDARY" -> 0xFFFFAA00;
			case "MYTHIC" -> 0xFFFF55FF;
			case "DIVINE" -> 0xFF55FFFF;
			case "SPECIAL", "VERY SPECIAL" -> 0xFFFF5555;
			default -> 0xFFAA0000;
		};
	}
}
