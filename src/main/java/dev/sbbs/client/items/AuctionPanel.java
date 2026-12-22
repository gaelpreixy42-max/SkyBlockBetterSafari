package dev.sbbs.client.items;

import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import dev.sbbs.client.ItemPrices;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A small table beside the Auction House's "Manage Auctions" menu: what each of your listings is
 * on sale for, what all of them add up to, and how many coins are already waiting to be
 * collected from the ones that sold.
 *
 * <p>It only adds up what the menu's own item descriptions already say; nothing is asked of the
 * server and nothing is clicked.
 */
public final class AuctionPanel {

	private static final int ROW = 11;
	private static final int WIDTH = 196;
	private static final Pattern COINS = Pattern.compile("([0-9][0-9,]*)\\s*coins", Pattern.CASE_INSENSITIVE);

	enum Kind { ACTIVE, SOLD, EXPIRED }

	/** One listing as its description says it. */
	record Listing(Component name, int count, long price, Kind kind, String id) {
		Listing(Component name, int count, long price, Kind kind) {
			this(name, count, price, kind, "");
		}
	}

	private AuctionPanel() {
	}

	public static void over(ContainerScreen screen, GuiGraphicsExtractor g) {
		var config = ConfigManager.get().itemList;
		if (!config.auctionTable || !SafariLocation.inSkyBlock()) return;
		if (!screen.getTitle().getString().replaceAll("§.", "").trim().equals("Manage Auctions")) return;

		var menu = screen.getMenu();
		List<Listing> listings = new ArrayList<>();
		for (int i = 0; i < menu.getRowCount() * 9; i++) {
			Listing listing = read(menu.getSlot(i).getItem());
			if (listing != null) listings.add(listing);
		}
		if (listings.isEmpty()) return;

		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		int room = at.sbbs$left() - 8;
		int width = Math.min(WIDTH, room);
		if (width < 130) return;

		Font font = Minecraft.getInstance().font;
		Theme theme = Shade.theme();
		long listed = 0;
		long ready = 0;
		int onSale = 0;
		int sold = 0;
		for (Listing l : listings) {
			if (l.kind == Kind.ACTIVE) {
				listed += l.price;
				onSale++;
			} else if (l.kind == Kind.SOLD) {
				ready += l.price;
				sold++;
			}
		}

		boolean compare = config.auctionCompare;
		if (compare) ItemPrices.ensure();
		// How far each listing is from the lowest buy-it-now of the same item; null where unknown.
		Integer[] gaps = new Integer[listings.size()];
		int above = 0;
		boolean anyGap = false;
		for (int i = 0; compare && i < listings.size(); i++) {
			gaps[i] = gap(listings.get(i));
			if (gaps[i] != null) {
				anyGap = true;
				if (gaps[i] >= 1) above++;
			}
		}
		int lines = anyGap ? 4 : 3;
		int rows = Math.min(listings.size(), Math.max(1, (screen.height - 8 - 16 - lines * ROW - 14) / ROW));
		int height = 16 + rows * ROW + (listings.size() > rows ? ROW : 0) + 6 + lines * ROW + 6;
		int x = 4;
		int y = Math.max(4, (screen.height - height) / 2);
		g.nextStratum();
		Panels.backing(g, x, y, width, height, 0.92f);
		g.text(font, Component.literal("Your auctions"), x + 6, y + 5, theme.accent());

		int priceRight = x + width - 6;
		int ty = y + 16;
		for (int i = 0; i < rows; i++, ty += ROW) {
			Listing l = listings.get(i);
			String price = String.format(Locale.ENGLISH, "%,d", l.price);
			int colour = l.kind == Kind.SOLD ? 0xFF55FF55 : l.kind == Kind.EXPIRED ? 0xFF8A8A8A : 0xFFFFAA00;
			g.text(font, Component.literal(price), priceRight - font.width(price), ty, colour);
			int tagWidth = 0;
			if (gaps[i] != null && l.kind == Kind.ACTIVE) {
				String tag = gaps[i] >= 1 ? "+" + gaps[i] + "%" : gaps[i] <= -1 ? gaps[i] + "%" : "=";
				int tagColour = gaps[i] >= 1 ? 0xFFFF5555 : gaps[i] <= -1 ? 0xFF55FF55 : 0xFFAAAAAA;
				tagWidth = font.width(tag) + 4;
				g.text(font, Component.literal(tag), priceRight - font.width(price) - tagWidth + 4, ty, tagColour);
			}
			String label = (l.count > 1 ? l.count + "x " : "") + l.name.getString().replaceAll("§.", "");
			int room2 = width - 12 - font.width(price) - tagWidth - 6;
			String shown = label;
			while (shown.length() > 1 && font.width(shown) > room2) shown = shown.substring(0, shown.length() - 1);
			if (!shown.equals(label)) shown = shown.substring(0, Math.max(0, shown.length() - 1)) + "…";
			Integer own = nameColour(l.name);
			g.text(font, Component.literal(shown), x + 6, ty,
				l.kind == Kind.EXPIRED ? 0xFF8A8A8A : own != null ? 0xFF000000 | own : theme.text());
		}
		if (listings.size() > rows) {
			g.text(font, Component.literal("+" + (listings.size() - rows) + " more"), x + 6, ty, theme.muted());
			ty += ROW;
		}

		ty += 4;
		g.fill(x + 6, ty - 2, x + width - 6, ty - 1, theme.border());
		ty += 2;
		line(g, font, x + 6, priceRight, ty, "On sale (" + onSale + ")", listed, 0xFFFFAA00, theme.muted());
		line(g, font, x + 6, priceRight, ty + ROW, "To collect (" + sold + ")", ready, 0xFF55FF55, theme.muted());
		line(g, font, x + 6, priceRight, ty + 2 * ROW, "Total", listed + ready, 0xFFFFFFFF, theme.muted());
		if (anyGap) {
			String text = above == 0 ? "none" : String.valueOf(above);
			g.text(font, Component.literal("Above the lowest BIN"), x + 6, ty + 3 * ROW, theme.muted());
			g.text(font, Component.literal(text), priceRight - font.width(text), ty + 3 * ROW,
				above == 0 ? 0xFF55FF55 : 0xFFFF5555);
		}
	}

	/**
	 * How many percent a listing's price per item is above (+) or below (-) the lowest buy-it-now
	 * of the same item, or null when that is not known: not for sale yet, not a plain item id, or
	 * the price list has not answered.
	 */
	private static Integer gap(Listing listing) {
		if (listing.kind != Kind.ACTIVE || listing.id.isEmpty()) return null;
		double market = ItemPrices.price(listing.id);
		return percent(listing.price, listing.count, market);
	}

	static Integer percent(long price, int count, double market) {
		if (market <= 0 || price <= 0) return null;
		double each = price / (double) Math.max(1, count);
		return (int) Math.round((each - market) / market * 100);
	}

	private static void line(GuiGraphicsExtractor g, Font font, int left, int right, int y, String label, long coins,
		int colour, int muted) {
		g.text(font, Component.literal(label), left, y, muted);
		String text = String.format(Locale.ENGLISH, "%,d", coins);
		g.text(font, Component.literal(text), right - font.width(text), y, colour);
	}

	/** The colour a name starts in: its own, or that of the first part that has one. */
	private static Integer nameColour(Component name) {
		if (name.getStyle().getColor() != null) return name.getStyle().getColor().getValue();
		for (Component part : name.getSiblings()) {
			Integer found = nameColour(part);
			if (found != null) return found;
		}
		return null;
	}

	private static Listing read(ItemStack stack) {
		if (stack.isEmpty()) return null;
		List<String> lines = new ArrayList<>();
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			lines.add(line.getString().replaceAll("§.", "").trim());
		}
		Listing listing = parse(stack.getHoverName(), stack.getCount(), lines);
		if (listing == null) return null;
		String id = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("id").orElse("");
		return new Listing(listing.name, listing.count, listing.price, listing.kind, id);
	}

	/** A listing from the lines of its description, or null when the item is not one. */
	static Listing parse(Component name, int count, List<String> lines) {
		long buyNow = 0;
		long starting = 0;
		long top = 0;
		long soldFor = 0;
		String status = "";
		boolean auction = false;
		for (String line : lines) {
			String lower = line.toLowerCase(Locale.ROOT);
			if (lower.startsWith("status:")) {
				status = lower.substring(7).trim();
				auction = true;
			} else if (lower.startsWith("buy it now:")) {
				buyNow = coins(line);
				auction = true;
			} else if (lower.startsWith("starting bid:")) {
				starting = coins(line);
				auction = true;
			} else if (lower.startsWith("top bid:")) {
				top = coins(line);
				auction = true;
			} else if (lower.startsWith("sold for:")) {
				soldFor = coins(line);
				auction = true;
			}
		}
		if (!auction) return null;
		long listed = buyNow > 0 ? buyNow : top > 0 ? top : starting;
		boolean sold = soldFor > 0 || status.contains("sold") || status.contains("ended") && top > 0;
		boolean expired = status.contains("expired") || status.contains("ended");
		if (sold) return new Listing(name, count, soldFor > 0 ? soldFor : listed, Kind.SOLD);
		if (expired) return new Listing(name, count, listed, Kind.EXPIRED);
		return listed > 0 ? new Listing(name, count, listed, Kind.ACTIVE) : null;
	}

	private static long coins(String line) {
		Matcher matcher = COINS.matcher(line);
		if (!matcher.find()) return 0;
		try {
			return Long.parseLong(matcher.group(1).replace(",", ""));
		} catch (NumberFormatException tooLong) {
			return 0;
		}
	}
}
