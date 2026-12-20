package dev.sbbs.client.items;

import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.ItemPrices;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A table beside a Dungeons reward chest: what each item in it is worth, what all of it adds up
 * to, what opening it costs, and so what you would win or lose by opening it.
 *
 * <p>It reads the chest's own slots and the cost in the "Open Reward Chest" button; the prices
 * come from {@link ItemPrices}. Nothing is clicked and nothing is sent to the server.
 */
public final class DungeonChestPanel {

	private static final int ROW = 11;
	private static final int WIDTH = 200;
	private static final Pattern COINS = Pattern.compile("([0-9][0-9,]*)\\s*coins", Pattern.CASE_INSENSITIVE);
	private static final Pattern ESSENCE = Pattern.compile("([A-Za-z]+) Essence x(\\d+)");

	/** One item of the chest and what it is worth in all (0 when no price is known). */
	record Reward(Component name, int count, double value, boolean known) {
	}

	/** What opening costs: the coins, and whether a chest key is part of it. */
	record Cost(long coins, boolean key) {
	}

	private DungeonChestPanel() {
	}

	public static void over(ContainerScreen screen, GuiGraphicsExtractor g) {
		if (!ConfigManager.get().itemList.chestTable || !SafariLocation.inSkyBlock()) return;
		var menu = screen.getMenu();
		int slots = menu.getRowCount() * 9;
		ItemStack button = ItemStack.EMPTY;
		for (int i = 0; i < slots; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (!stack.isEmpty() && plain(stack.getHoverName().getString()).equals("Open Reward Chest")) button = stack;
		}
		if (button.isEmpty()) return;

		ItemPrices.ensure();
		List<Reward> rewards = new ArrayList<>();
		for (int i = 0; i < slots; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty() || isFrame(stack)) continue;
			rewards.add(reward(stack));
		}
		Cost cost = cost(lore(button));
		double keyPrice = cost.key ? ItemPrices.price("DUNGEON_CHEST_KEY") : 0;

		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		int width = Math.min(WIDTH, at.sbbs$left() - 8);
		if (width < 130) return;

		double worth = 0;
		int unknown = 0;
		for (Reward r : rewards) {
			if (r.known) worth += r.value;
			else unknown++;
		}
		double spent = cost.coins + keyPrice;
		double profit = worth - spent;

		Font font = Minecraft.getInstance().font;
		Theme theme = Shade.theme();
		int rows = Math.min(rewards.size(), Math.max(1, (screen.height - 8 - 16 - 5 * ROW - 22) / ROW));
		int height = 16 + rows * ROW + (rewards.size() > rows ? ROW : 0) + 8 + 4 * ROW + 6;
		int x = 4;
		int y = Math.max(4, (screen.height - height) / 2);
		g.nextStratum();
		Panels.backing(g, x, y, width, height, 0.92f);
		g.text(font, Component.literal("Chest profit"), x + 6, y + 5, theme.accent());

		int right = x + width - 6;
		int ty = y + 16;
		for (int i = 0; i < rows; i++, ty += ROW) {
			Reward r = rewards.get(i);
			String price = r.known ? commas(r.value) : (ItemPrices.ready() ? "?" : "...");
			g.text(font, Component.literal(price), right - font.width(price), ty, r.known ? 0xFFFFAA00 : 0xFF8A8A8A);
			String label = (r.count > 1 ? r.count + "x " : "") + plain(r.name.getString());
			g.text(font, Component.literal(fit(font, label, width - 12 - font.width(price) - 6)), x + 6, ty,
				nameColour(r.name, theme.text()));
		}
		if (rewards.size() > rows) {
			g.text(font, Component.literal("+" + (rewards.size() - rows) + " more"), x + 6, ty, theme.muted());
			ty += ROW;
		}

		ty += 4;
		g.fill(x + 6, ty - 2, x + width - 6, ty - 1, theme.border());
		ty += 2;
		total(g, font, x + 6, right, ty, "Rewards" + (unknown > 0 ? " (+" + unknown + " unpriced)" : ""), "+" + commas(worth), 0xFFFFAA00, theme.muted());
		String costText = "-" + commas(spent);
		total(g, font, x + 6, right, ty + ROW, "Cost" + (cost.key ? " (key)" : ""), costText, 0xFFFF5555, theme.muted());
		int tone = profit >= 0 ? 0xFF55FF55 : 0xFFFF5555;
		total(g, font, x + 6, right, ty + 2 * ROW, profit >= 0 ? "You win" : "You lose",
			(profit >= 0 ? "+" : "-") + commas(Math.abs(profit)), tone, theme.muted());
		if (cost.key && keyPrice <= 0) {
			g.text(font, Component.literal("Key price unknown"), x + 6, ty + 3 * ROW, theme.muted());
		}
	}

	private static void total(GuiGraphicsExtractor g, Font font, int left, int right, int y, String label, String value,
		int colour, int muted) {
		g.text(font, Component.literal(label), left, y, muted);
		g.text(font, Component.literal(value), right - font.width(value), y, colour);
	}

	private static String commas(double coins) {
		return String.format(Locale.ENGLISH, "%,d", Math.round(coins));
	}

	private static String fit(Font font, String text, int room) {
		if (font.width(text) <= room) return text;
		String shown = text;
		while (shown.length() > 1 && font.width(shown + "…") > room) shown = shown.substring(0, shown.length() - 1);
		return shown + "…";
	}

	private static String plain(String text) {
		return text.replaceAll("§.", "").trim();
	}

	private static int nameColour(Component name, int fallback) {
		if (name.getStyle().getColor() != null) return 0xFF000000 | name.getStyle().getColor().getValue();
		for (Component part : name.getSiblings()) {
			if (!part.getString().isBlank() && part.getStyle().getColor() != null) {
				return 0xFF000000 | part.getStyle().getColor().getValue();
			}
		}
		return fallback;
	}

	private static List<String> lore(ItemStack stack) {
		List<String> lines = new ArrayList<>();
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			lines.add(plain(line.getString()));
		}
		return lines;
	}

	/** Filler panes, the arrow and the button itself are not part of the haul. */
	private static boolean isFrame(ItemStack stack) {
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		String name = plain(stack.getHoverName().getString());
		return path.endsWith("glass_pane") || path.equals("barrier") || path.equals("arrow") || name.isEmpty()
			|| name.equals("Open Reward Chest") || name.equals("Go Back") || name.equals("Close");
	}

	private static Reward reward(ItemStack stack) {
		String name = plain(stack.getHoverName().getString());
		int count = Math.max(1, stack.getCount());
		Matcher essence = ESSENCE.matcher(name);
		if (essence.find()) {
			int amount = Integer.parseInt(essence.group(2));
			double each = ItemPrices.price("ESSENCE_" + essence.group(1).toUpperCase(Locale.ROOT));
			return new Reward(stack.getHoverName(), amount, each * amount, each > 0);
		}
		double each = ItemPrices.price(idOf(stack));
		return new Reward(stack.getHoverName(), count, each * count, each > 0);
	}

	/** The SkyBlock id of an item; an enchanted book is its enchantment's Bazaar product. */
	static String idOf(ItemStack stack) {
		CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		String id = data.getString("id").orElse("");
		if (id.equals("ENCHANTED_BOOK")) {
			CompoundTag enchantments = data.getCompound("enchantments").orElse(null);
			if (enchantments == null || enchantments.size() != 1) return "";
			String key = enchantments.keySet().iterator().next();
			return "ENCHANTMENT_" + key.toUpperCase(Locale.ROOT) + "_" + enchantments.getInt(key).orElse(0);
		}
		return id;
	}

	/** The cost lines of the open button: coins, and the chest key where one is listed. */
	static Cost cost(List<String> lines) {
		long coins = 0;
		boolean key = false;
		boolean in = false;
		for (String line : lines) {
			if (line.equals("Cost")) {
				in = true;
				continue;
			}
			if (!in) continue;
			if (line.isEmpty()) break;
			if (line.toLowerCase(Locale.ROOT).contains("chest key")) key = true;
			Matcher matcher = COINS.matcher(line);
			if (matcher.find()) coins += Long.parseLong(matcher.group(1).replace(",", ""));
		}
		return new Cost(coins, key);
	}
}
