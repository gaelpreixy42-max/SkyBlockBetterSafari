package dev.sbbs.client.items;

import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.SbbsConfig;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.ui.SbShapes;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * SkyBlock's chest menus redrawn in the mod's own look: the glass panes that only fill the
 * background disappear, buttons and items get their own tiles, and on/off entries become
 * switches. Only the picture changes: every slot is where it was and clicks go to the game
 * as before.
 */
public final class SbMenus {

	static final Identifier TILE = texture("tile");
	static final Identifier EDGE = texture("edge");
	static final Identifier GLOW = texture("glow");
	private static final Identifier JOIN = texture("join");
	private static final Identifier JOIN_EDGE = texture("join_edge");
	static final Identifier PANEL = texture("panel");
	static final Identifier PANEL_EDGE = texture("panel_edge");
	static final Identifier SHADOW = texture("shadow");
	private static final Identifier PILL = texture("pill");
	private static final Identifier KNOB = texture("knob");
	/** A menu is emptied and filled again when it changes page: keep the look across the gap. */
	private static final long GAP_MILLIS = 250;

	/**
	 * Menus that are only browsed: nothing in the player's inventory can be used in them. A menu
	 * that is not named here keeps it, as a backpack, a bag or a shop must.
	 */
	private static final Set<String> BROWSING = Set.of("skyblock menu", "your skills", "collections", "recipe book",
		"quest log", "calendar and events", "settings", "comms", "fast travel", "skyblock leveling", "bestiary",
		"your skyblock profile", "profile management", "heart of the mountain", "heart of the forest", "game menu",
		"main lobby selector", "skyblock hub selector");

	private enum Kind { BLANK, ON, OFF, BUTTON, ITEM }

	/** What a stack is and the colour of its name, worked out once for each stack. */
	private record Seen(Kind kind, int colour) {
	}

	private static final Map<ItemStack, Seen> SEEN = new WeakHashMap<>();
	/** The screen being redrawn, or {@code null} when the game draws it. */
	private static Object active;
	private static Object lastActive;
	private static long lastMillis;
	/** Whether the screen being redrawn leaves the player's inventory out. */
	private static boolean bare;

	private SbMenus() {
	}

	private static Identifier texture(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/gui/menu/" + name + ".png");
	}

	public static boolean active(Object screen) {
		return active == screen;
	}

	/** Whether this slot is part of an inventory left out: not drawn, and not to be clicked. */
	public static boolean leftOut(Object screen, Slot slot) {
		return active == screen && bare && screen instanceof ContainerScreen chest
			&& slot.index >= chest.getMenu().getRowCount() * 9;
	}

	public static boolean inventoryLeftOut(Object screen) {
		return active == screen && bare;
	}

	private static boolean browsing(ContainerScreen screen) {
		// "(1/3) Farming Collection" is a page of "farming collection".
		String title = screen.getTitle().getString().replaceAll("§.", "").toLowerCase(Locale.ROOT).trim()
			.replaceFirst("^\\(\\d+/\\d+\\)\\s*", "");
		return BROWSING.contains(title) || title.endsWith(" skill") || title.endsWith(" collection")
			|| title.endsWith(" collections") || title.endsWith(" recipe") || title.endsWith(" recipes")
			|| title.startsWith("fast travel") || title.startsWith("bestiary");
	}

	/** Whether this screen is redrawn; asked each frame before anything of it is drawn. */
	public static boolean takes(ContainerScreen screen) {
		active = null;
		SbbsConfig.MenusConfig config = ConfigManager.get().menus;
		if (!config.enabled || !SafariLocation.inSkyBlock() || !isMenu(screen)) return false;
		active = screen;
		bare = config.hideInventory && browsing(screen);
		return true;
	}

	/** Whether this slot's content is part of the picture rather than an item to draw. */
	public static boolean hidden(ItemStack stack) {
		if (stack.isEmpty()) return false;
		Kind kind = seen(stack).kind;
		return kind == Kind.BLANK || kind == Kind.ON || kind == Kind.OFF;
	}

	public static boolean blank(ItemStack stack) {
		return !stack.isEmpty() && seen(stack).kind == Kind.BLANK;
	}

	/** The colour of an item's name, which is its rarity's, or 0. */
	static int nameColour(ItemStack stack) {
		return seen(stack).colour;
	}

	public static int textColour() {
		return Shade.theme().text() | 0xFF000000;
	}

	/** Draws the menu in place of the chest's picture. */
	public static void background(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		SbbsConfig.MenusConfig config = ConfigManager.get().menus;
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		int left = at.sbbs$left();
		int top = at.sbbs$top();
		int width = at.sbbs$imageWidth();
		// Without the inventory the panel ends under the menu's last row.
		int height = bare ? 22 + screen.getMenu().getRowCount() * 18 : at.sbbs$imageHeight();
		int accent = Shade.theme().accent();
		panel(g, left, top, width, height, accent, !bare);

		int chest = screen.getMenu().getRowCount() * 9;
		// The shape under the menu's own things first: what sits next to another joins it.
		boolean[][] taken = new boolean[9][chest / 9];
		for (int i = 0; i < chest; i++) {
			ItemStack stack = screen.getMenu().getSlot(i).getItem();
			taken[i % 9][i / 9] = !stack.isEmpty() && seen(stack).kind != Kind.BLANK;
		}
		if (Fancy.on()) {
			for (int[] group : groups(taken)) {
				Fancy.card(g, left + 7 + group[0] * 18 - 2, top + 17 + group[1] * 18 - 2,
					(group[2] - group[0] + 1) * 18 + 4, (group[3] - group[1] + 1) * 18 + 4,
					Shade.pick(0xD0071426, 0xD0FFFFFF));
			}
		}
		for (Slot slot : screen.getMenu().slots) {
			if (slot.index < chest && taken[slot.index % 9][slot.index / 9]) {
				joined(g, taken, slot.index % 9, slot.index / 9, left + slot.x - 1, top + slot.y - 1, accent);
			}
		}
		for (Slot slot : screen.getMenu().slots) {
			if (bare && slot.index >= chest) continue;
			int x = left + slot.x - 1;
			int y = top + slot.y - 1;
			boolean over = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18;
			slot(g, slot.getItem(), x, y, slot.index >= chest, over, accent, config.rarityColours);
		}
	}

	private static void panel(GuiGraphicsExtractor g, int left, int top, int width, int height, int accent,
		boolean inventory) {
		if (Fancy.on()) {
			Fancy.window(g, left - 2, top - 2, width + 4, height + 3);
		} else {
			nine(g, SHADOW, left - 11, top - 11, width + 22, height + 22, 16, 192, Shade.pick(0xC0000000, 0x70000000));
			nine(g, PANEL, left - 2, top - 2, width + 4, height + 3, 8, 96, Shade.pick(0xF7141824, 0xF7B4B7C0));
			nine(g, PANEL_EDGE, left - 2, top - 2, width + 4, height + 3, 8, 96, Draw.alpha(accent, 0.22f));
		}
		// A line under the title, brighter where the title begins.
		g.fill(left + 7, top + 15, left + width - 7, top + 16, Draw.alpha(accent, 0.12f));
		g.fill(left + 7, top + 15, left + 31, top + 16, Draw.alpha(accent, 0.6f));
		// The player's own things sit in a darker well.
		if (inventory) nine(g, PANEL, left + 4, top + height - 96, width - 8, 93, 8, 96, Shade.pick(0x47000000, 0x24000000));
	}

	private static void slot(GuiGraphicsExtractor g, ItemStack stack, int x, int y, boolean own, boolean over,
		int accent, boolean rarity) {
		Seen seen = stack.isEmpty() ? null : seen(stack);
		if (seen == null) {
			quad(g, TILE, x, y, 18, 18, 72, 72, Draw.alpha(Shade.base(), Shade.layer(over ? 0.16f : 0.055f)));
		} else if (!own && seen.kind != Kind.BLANK && Fancy.on()) {
			button(g, seen, x, y, over, accent, rarity);
		} else if (!own && seen.kind != Kind.BLANK) {
			// On the joined shape: the one under the mouse lights up in the colour of its name.
			int colour = seen.colour == 0 ? accent : Shade.ink(seen.colour);
			if (over) {
				quad(g, GLOW, x - 5, y - 5, 28, 28, 112, 112, Draw.alpha(colour, 0.5f));
				quad(g, TILE, x, y, 18, 18, 72, 72, Draw.alpha(colour, 0.25f));
				quad(g, EDGE, x, y, 18, 18, 72, 72, Draw.alpha(colour, 1f));
			} else if (rarity && seen.kind == Kind.ITEM && seen.colour != 0) {
				quad(g, TILE, x, y, 18, 18, 72, 72, Draw.alpha(colour, 0.2f));
			}
			if (seen.kind == Kind.ON || seen.kind == Kind.OFF) {
				boolean on = seen.kind == Kind.ON;
				quad(g, PILL, x + 1, y + 5, 16, 8, 64, 32, on ? 0xFF2FBF6C : Shade.pick(0xFF4A5168, 0xFF70768A));
				quad(g, KNOB, x + (on ? 10 : 2), y + 6, 6, 6, 24, 24, 0xFFFFFFFF);
			}
		} else if (seen.kind != Kind.BLANK || own) {
			boolean tinted = rarity && seen.colour != 0;
			int colour = tinted ? Shade.ink(seen.colour) : Shade.base();
			quad(g, TILE, x, y, 18, 18, 72, 72, Draw.alpha(colour, tinted ? Shade.layer(over ? 0.36f : 0.2f) : Shade.layer(over ? 0.22f : 0.1f)));
			quad(g, EDGE, x, y, 18, 18, 72, 72, Draw.alpha(colour, over ? 1f : tinted ? 0.85f : Shade.layer(0.25f)));
		}
	}

	/** A button of the fancy look, on the joined shape: it lights up smoothly under the mouse. */
	private static void button(GuiGraphicsExtractor g, Seen seen, int x, int y, boolean over, int accent, boolean rarity) {
		boolean tinted = rarity && seen.kind == Kind.ITEM && seen.colour != 0;
		int colour = seen.colour == 0 ? accent : Shade.ink(seen.colour);
		float lit = Fancy.hover(x * 4096 + y, over);
		if (lit > 0) quad(g, GLOW, x - 5, y - 5, 28, 28, 112, 112, Draw.alpha(colour, 0.45f * lit));
		g.pose().pushMatrix();
		g.pose().translate(0.5f, 0.5f);
		if (tinted) quad(g, TILE, x, y, 17, 17, 72, 72, Draw.alpha(colour, 0.2f));
		quad(g, TILE, x, y, 17, 17, 72, 72, Draw.alpha(colour, 0.3f * lit));
		quad(g, EDGE, x, y, 17, 17, 72, 72, Draw.alpha(colour, lit));
		g.pose().popMatrix();
		if (seen.kind == Kind.ON || seen.kind == Kind.OFF) {
			boolean on = seen.kind == Kind.ON;
			quad(g, PILL, x + 1, y + 5, 16, 8, 64, 32, on ? 0xFF2FBF6C : Shade.pick(0xFF4A5168, 0xFF70768A));
			quad(g, KNOB, x + (on ? 10 : 2), y + 6, 6, 6, 24, 24, 0xFFFFFFFF);
		}
	}

	/** The rectangles that hold the buttons standing together, as first and last column and row. */
	private static List<int[]> groups(boolean[][] taken) {
		List<int[]> groups = new ArrayList<>();
		for (int column = 0; column < taken.length; column++) {
			for (int row = 0; row < taken[column].length; row++) {
				if (!taken[column][row]) continue;
				int[] box = {column, row, column, row};
				// Whatever touches the new box, even by a corner, joins it, and then it is looked at again.
				for (int i = 0; i < groups.size(); i++) {
					int[] other = groups.get(i);
					if (other[0] > box[2] + 1 || box[0] > other[2] + 1 || other[1] > box[3] + 1 || box[1] > other[3] + 1) continue;
					box = new int[] {Math.min(box[0], other[0]), Math.min(box[1], other[1]),
						Math.max(box[2], other[2]), Math.max(box[3], other[3])};
					groups.remove(i);
					i = -1;
				}
				groups.add(box);
			}
		}
		return groups;
	}

	/** A SkyBlock menu is a chest with unnamed black panes for a background. */
	private static boolean isMenu(ContainerScreen screen) {
		String title = screen.getTitle().getString().toLowerCase(Locale.ROOT).trim();
		// The maze is played on the panes themselves.
		if (title.startsWith("navigate the maze")) return false;
		int chest = screen.getMenu().getRowCount() * 9;
		boolean any = false;
		for (int i = 0; i < chest; i++) {
			ItemStack stack = screen.getMenu().getSlot(i).getItem();
			if (stack.isEmpty()) continue;
			any = true;
			if (seen(stack).kind == Kind.BLANK) {
				lastActive = screen;
				lastMillis = System.currentTimeMillis();
				return true;
			}
		}
		return !any && lastActive != null && System.currentTimeMillis() - lastMillis < GAP_MILLIS;
	}

	/** A slot of the joined shape, a quarter at a time, by what stands beside that quarter. */
	private static void joined(GuiGraphicsExtractor g, boolean[][] taken, int column, int row, int x, int y, int accent) {
		for (int quarter = 0; quarter < 4; quarter++) {
			int dx = (quarter & 1) == 0 ? -1 : 1;
			int dy = (quarter & 2) == 0 ? -1 : 1;
			boolean across = at(taken, column + dx, row);
			boolean along = at(taken, column, row + dy);
			// The order of the pictures: alone, sideways, up or down, round a gap, filled.
			int shape = across && along ? at(taken, column + dx, row + dy) ? 4 : 3 : across ? 1 : along ? 2 : 0;
			int px = x + (quarter & 1) * 9;
			int py = y + (quarter >> 1) * 9;
			// The fancy look is glass: the window's picture shows through the shape.
			boolean fancy = Fancy.on();
			piece(g, JOIN, px, py, shape, quarter, fancy ? Shade.pick(Draw.mix(0xFF081A30, Fancy.base(), Fancy.chosen() == 0 ? 0f : 0.2f) & 0xFFFFFF | 0xB0000000, 0x98FFFFFF) : Shade.pick(0xFF262C40, 0xFF9CA1B0));
			piece(g, JOIN_EDGE, px, py, shape, quarter, fancy ? Draw.alpha(Shade.light() ? Fancy.base() : Draw.mix(Fancy.base(), 0xFFFFFFFF, 0.3f), Shade.light() ? 0.38f : 0.26f) : Draw.alpha(accent, 0.3f));
		}
	}

	private static boolean at(boolean[][] taken, int column, int row) {
		return column >= 0 && column < taken.length && row >= 0 && row < taken[column].length && taken[column][row];
	}

	private static void piece(GuiGraphicsExtractor g, Identifier texture, int x, int y, int shape, int quarter,
		int colour) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, shape * 36, quarter * 36, 9, 9, 36, 36, 180, 144, colour);
	}

	/** One textured quad, tinted: shapes made of rectangles are jagged, and slow on a full page. */
	static void quad(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h,
		int textureWidth, int textureHeight, int colour) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, textureWidth, textureHeight,
			textureWidth, textureHeight, colour);
	}

	/** A rounded shape of any size: the corners keep their size, the rest stretches. */
	static void nine(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int corner,
		int size, int colour) {
		if (texture == PANEL && Fancy.on()) {
			Fancy.card(g, x, y, w, h, colour);
			return;
		}
		SbShapes.nine(g, texture, x, y, w, h, corner, size, colour);
	}

	private static Seen seen(ItemStack stack) {
		Seen seen = SEEN.get(stack);
		if (seen == null) {
			seen = new Seen(kind(stack), colour(stack));
			SEEN.put(stack, seen);
		}
		return seen;
	}

	private static Kind kind(ItemStack stack) {
		String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (item.equals("black_stained_glass_pane") && stack.getHoverName().getString().replaceAll("§.", "").isBlank()) {
			return Kind.BLANK;
		}
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null && lore.lines().size() == 1) {
			String line = lore.lines().getFirst().getString().replaceAll("§.", "").trim();
			if (line.equalsIgnoreCase("click to disable!")) return Kind.ON;
			if (line.equalsIgnoreCase("click to enable!")) return Kind.OFF;
		}
		if (item.endsWith("stained_glass_pane")) return Kind.ITEM;
		// What has a SkyBlock id is a thing; the rest of a menu is what gets clicked.
		boolean real = !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
			.getString("id").orElse("").isEmpty();
		return real ? Kind.ITEM : Kind.BUTTON;
	}

	/** The colour of the name, which is the rarity's, or 0. */
	private static int colour(ItemStack stack) {
		return stack.getHoverName().visit((style, text) -> text.isBlank() || style.getColor() == null
			? Optional.<Integer>empty()
			: Optional.of(style.getColor().getValue() | 0xFF000000), Style.EMPTY).orElse(0);
	}
}
