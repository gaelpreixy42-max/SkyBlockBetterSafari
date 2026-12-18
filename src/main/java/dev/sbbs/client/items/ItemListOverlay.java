package dev.sbbs.client.items;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.SBBS;
import dev.sbbs.client.BazaarPrices;
import dev.sbbs.client.Colours;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.SbbsConfig;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.SettingsScreen;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import dev.sbbs.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The item list on the right of an inventory and the search bar under it, behaving as they do
 * in NotEnoughUpdates, but for the right click: left click shows the recipe, right click the uses, middle click picks
 * the item; R, U and F do recipe, uses and star for whatever the mouse is on, inventory
 * included.
 */
public final class ItemListOverlay {

	private static final int CELL = Panels.CELL;
	private static final Identifier MORE = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/more.png");
	/** The list gets one column for this much of the screen's width: 13 on a 959 wide one. */
	private static final float WIDTH_PER_COLUMN = 74f;
	private static final String[] ORDERS = {"Name", "Rarity", "Price"};
	private static final String[] FILTERS = {"All", "Mobs", "Pets", "Tools", "Armour", "Talismans"};
	private static final List<String> ARMOUR_ORDER = List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");

	/** Kept between screens, so the list is as it was left. */
	private static String query = "";
	private static int page;
	private static boolean open;
	/** The arrow only opens the list again once the mouse has left it. */
	private static boolean armed = true;
	private static boolean typing;
	/** Whether the query also dims the slots that do not match it. */
	private static boolean highlighting;
	private static long searchClickedAt;
	private static int lastX;
	private static int lastY;
	/** The item whose group is showing, and where in the grid it sits. */
	private static ItemRepo.Entry group;
	private static int groupCell;

	private static List<ItemRepo.Entry> shown = List.of();
	private static String shownFor = "";

	private ItemListOverlay() {
	}

	private record Bounds(int x, int y, int w, int h) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	/** The order and filter chips at the foot of the list. */
	private record Foot(List<Bounds> orders, List<Bounds> filters) {
		int top() {
			return orders.getFirst().y();
		}
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			setTyping(false);
			group = null;
			if (!list().keepOpen) open = false;
			ScreenEvents.remove(screen).register(s -> setTyping(false));
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !click(s, event));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !covers(s, event.x(), event.y()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
				if (!covers(s, mx, my)) return true;
				page -= (int) Math.signum(sy);
				group = null;
				return false;
			});
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !key(s, event));
			ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> {
				if (!typing || !enabled() || ownScreen(s)) return true;
				if (query.length() < 64) query += new String(Character.toChars(event.codepoint()));
				searched();
				return false;
			});
		});
	}

	/** Whether one of the mod's own views stands in for the chest. */
	private static boolean ownScreen(Object screen) {
		return StorageView.showing(screen) || EnchantView.showing(screen) || HexView.showing(screen) || SkyView.showing(screen);
	}

	/** Who asks Minecraft for typed text. */
	private static final Object TEXT_OWNER = new Object();

	/**
	 * Typed characters only arrive while something has asked for text, and the search bar is
	 * not a text field of the game's, so it has to ask.
	 */
	private static void setTyping(boolean on) {
		if (on == typing) return;
		typing = on;
		textInput(on);
	}

	static void textInput(boolean on) {
		Object manager = Minecraft.getInstance().textInputManager();
		String name = on ? "startTextInput" : "stopTextInput";
		try {
			try {
				// 26.3 wants to know who asks; 26.2 does not.
				manager.getClass().getMethod(name, Object.class).invoke(manager, TEXT_OWNER);
			} catch (NoSuchMethodException older) {
				manager.getClass().getMethod(name).invoke(manager);
			}
		} catch (ReflectiveOperationException e) {
			SBBS.LOGGER.warn("No text input for the search bar", e);
		}
	}

	/** Whether this list stands in for another one on the screen that is open. */
	public static boolean takesOver() {
		return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>
			&& enabled() && list().enabled;
	}

	private static SbbsConfig.ItemListConfig list() {
		return ConfigManager.get().itemList;
	}

	private static SbbsConfig.SearchConfig search() {
		return ConfigManager.get().search;
	}

	private static boolean enabled() {
		return (list().enabled || search().enabled) && (!list().onlySkyBlock || SafariLocation.inSkyBlock());
	}

	// ---- Where things are -------------------------------------------------------------

	private static int panelWidth(Screen screen) {
		// The inventory moves aside for the recipe book, so ask where it is.
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		int room = screen.width - at.sbbs$left() - at.sbbs$imageWidth() - 14;
		int columns = Math.max(4, Math.round(screen.width / WIDTH_PER_COLUMN * list().widthScale));
		return Math.min(room, columns * CELL + 8);
	}

	private static boolean paneShown(Screen screen) {
		return list().enabled && open && panelWidth(screen) >= 80;
	}

	private static Bounds panel(Screen screen) {
		int w = panelWidth(screen);
		return new Bounds(screen.width - w - 4, 4, w, screen.height - 8);
	}

	/** The arrow that opens the list, at the edge of the screen or of the list. */
	private static Bounds handle(Screen screen) {
		int x = paneShown(screen) ? panel(screen).x() - 9 : screen.width - 10;
		return new Bounds(x, screen.height / 2 - 24, 9, 48);
	}

	private static Bounds bar(Screen screen) {
		int w = Math.min(Math.round(search().width), screen.width - 40);
		return new Bounds((screen.width - w) / 2, screen.height - 20, w, 16);
	}

	/** The button beside the search bar that opens the options. */
	private static Bounds options(Screen screen) {
		Bounds bar = bar(screen);
		return new Bounds(bar.x() + bar.w() + 3, bar.y(), 16, 16);
	}

	/** Chips wrap onto as many rows as the panel needs. */
	private static List<Bounds> chips(Bounds panel, int y, String[] names, Font font) {
		List<Bounds> out = new ArrayList<>();
		int x = panel.x() + 6;
		for (String name : names) {
			int w = font.width(name) + 9;
			if (x + w > panel.x() + panel.w() - 5) {
				x = panel.x() + 6;
				y += 13;
			}
			out.add(new Bounds(x, y, w, 12));
			x += w + 2;
		}
		return out;
	}

	private static String[] orderNames() {
		String[] names = ORDERS.clone();
		int order = Math.clamp(list().order, 0, 2);
		names[order] += list().ascending.get(order) ? " ▲" : " ▼";
		return names;
	}

	private static int rows(List<Bounds> chips) {
		return (chips.getLast().y() - chips.getFirst().y()) / 13 + 1;
	}

	private static Foot foot(Bounds panel, Font font) {
		// Laid out once to find the height, then again where it belongs.
		int filterRows = rows(chips(panel, 0, FILTERS, font));
		int orderRows = rows(chips(panel, 0, orderNames(), font));
		int top = panel.y() + panel.h() - 4 - (filterRows + orderRows) * 13;
		return new Foot(chips(panel, top, orderNames(), font), chips(panel, top + orderRows * 13, FILTERS, font));
	}

	private static Bounds grid(Bounds panel, Font font) {
		int top = panel.y() + 19;
		int columns = Math.max(1, (panel.w() - 8) / CELL);
		int rows = Math.max(1, (foot(panel, font).top() - 3 - top) / CELL);
		return new Bounds(panel.x() + (panel.w() - columns * CELL) / 2, top, columns * CELL, rows * CELL);
	}

	/** The box of a group's members, under the item it unfolds from. */
	private static Bounds groupBox(Screen screen, int count) {
		Bounds grid = grid(panel(screen), Minecraft.getInstance().font);
		int columns = grid.w() / CELL;
		int x = grid.x() + groupCell % columns * CELL;
		int y = grid.y() + groupCell / columns * CELL;
		int across = (int) Math.ceil(Math.sqrt(count));
		int w = across * CELL + 6;
		int h = (count + across - 1) / across * CELL + 6;
		return new Bounds(Math.max(2, Math.min(screen.width - w - 2, x + CELL - w)),
			y + CELL + h > screen.height - 2 ? Math.max(2, y - h) : y + CELL, w, h);
	}

	private static List<ItemRepo.Entry> members(ItemRepo.Entry parent) {
		List<ItemRepo.Entry> out = new ArrayList<>();
		out.add(parent);
		for (String id : ItemRepo.groupOf(parent.id)) {
			ItemRepo.Entry child = ItemRepo.get(id);
			if (child != null) out.add(child);
		}
		return out;
	}

	private static boolean covers(Screen screen, double mx, double my) {
		if (!enabled() || ownScreen(screen)) return false;
		if (search().enabled && (bar(screen).has(mx, my) || options(screen).has(mx, my))) return true;
		if (!list().enabled) return false;
		if (list().handle && handle(screen).has(mx, my)) return true;
		if (!paneShown(screen)) return false;
		return panel(screen).has(mx, my) || group != null && groupBox(screen, members(group).size()).has(mx, my);
	}

	// ---- What is listed ---------------------------------------------------------------

	/** The result of the sum in the search bar, or {@code null} when it is a search. */
	private static Double sum() {
		return search().enabled && search().calculator ? Calculator.evaluate(query) : null;
	}

	private static int rank(String tier) {
		return switch (tier) {
			case "COMMON" -> 1;
			case "UNCOMMON" -> 2;
			case "RARE" -> 3;
			case "EPIC" -> 4;
			case "LEGENDARY" -> 5;
			case "MYTHIC" -> 6;
			case "DIVINE" -> 7;
			case "SPECIAL" -> 8;
			case "VERY_SPECIAL" -> 9;
			case "SUPREME", "ULTIMATE", "ADMIN" -> 10;
			default -> 0;
		};
	}

	private static boolean inFilter(ItemRepo.Entry e, int filter) {
		return switch (filter) {
			case 1 -> e.mob;
			case 2 -> !e.mob && e.id.matches(".*;[0-5]$") && e.name.startsWith("[");
			case 3 -> switch (e.category) {
				case "SWORD", "BOW", "AXE", "PICKAXE", "FISHING_ROD", "WAND", "SHOVEL", "HOE", "DRILL", "GAUNTLET",
					"LONGSWORD", "DEPLOYABLE" -> true;
				default -> false;
			};
			case 4 -> switch (e.category) {
				case "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "BELT", "GLOVES", "CLOAK", "NECKLACE", "BRACELET",
					"CARNIVAL_MASK" -> true;
				default -> false;
			};
			case 5 -> e.category.equals("ACCESSORY") || e.category.equals("HATCESSORY");
			default -> list().monsters || !e.mob;
		};
	}

	/** An armour piece's name without the piece, so that a set stays together. */
	private static String setName(ItemRepo.Entry e) {
		if (!ARMOUR_ORDER.contains(e.category)) return e.name;
		int last = e.name.lastIndexOf(' ');
		return last < 0 ? e.name : e.name.substring(0, last);
	}

	/** Starred first, then the chosen order; names keep the pieces of a set together, head to foot. */
	private static Comparator<ItemRepo.Entry> order() {
		Map<String, Double> prices = new HashMap<>();
		SbbsConfig.ItemListConfig c = list();
		int mode = Math.clamp(c.order, 0, 2);
		int way = c.ascending.get(mode) ? 1 : -1;
		// Each item is ordered by a key of its own. Comparing two armour pieces differently from
		// any other two items contradicts itself, and the sort then throws.
		Comparator<ItemRepo.Entry> byName = Comparator.<ItemRepo.Entry, String>comparing(ItemListOverlay::setName)
			.thenComparingInt(e -> ARMOUR_ORDER.indexOf(e.category))
			.thenComparing(e -> e.name)
			.thenComparing(e -> e.id);
		Comparator<ItemRepo.Entry> chosen = switch (mode) {
			case 1 -> Comparator.<ItemRepo.Entry>comparingInt(e -> way * rank(e.tier)).thenComparing(byName);
			case 2 -> Comparator.<ItemRepo.Entry>comparingDouble(e -> way * prices.computeIfAbsent(e.id, BazaarPrices::price)).thenComparing(byName);
			default -> way > 0 ? byName : byName.reversed();
		};
		return Comparator.<ItemRepo.Entry>comparingInt(e -> c.favourites.contains(e.id) ? 0 : 1).thenComparing(chosen);
	}

	/** The items to show, worked out again only when something they depend on changes. */
	private static List<ItemRepo.Entry> filtered() {
		SbbsConfig.ItemListConfig c = list();
		String words = sum() == null ? query.trim() : "";
		String wanted = words + "|" + c.filter + "|" + c.order + "|" + c.ascending + "|" + c.vanillaItems + "|"
			+ c.monsters + "|" + c.favourites.hashCode() + "|" + System.identityHashCode(ItemRepo.items());
		if (wanted.equals(shownFor)) return shown;
		List<ItemRepo.Entry> out = new ArrayList<>();
		Set<String> found = new HashSet<>();
		for (ItemRepo.Entry e : ItemRepo.items()) {
			if (!c.vanillaItems && e.vanilla || !inFilter(e, c.filter)) continue;
			if (!words.isEmpty() && !Search.matches(words, e.titleWords, e.loreWords, e.id)) continue;
			out.add(e);
			found.add(e.id);
		}
		// Members of a group wait behind their parent, when the parent is listed too.
		Set<String> folded = new HashSet<>();
		for (String id : found) folded.addAll(ItemRepo.groupOf(id));
		out.removeIf(e -> folded.contains(e.id));
		out.sort(order());
		shownFor = wanted;
		shown = out;
		return out;
	}

	private static void searched() {
		page = 0;
		group = null;
		if (list().openWhenSearching && !query.isEmpty() && sum() == null) open = true;
	}

	// ---- Drawing ----------------------------------------------------------------------

	public static void draw(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		lastX = mouseX;
		lastY = mouseY;
		// The mod's own views have the whole screen, and their own search.
		if (!enabled() || ownScreen(screen)) return;
		ItemRepo.ensure();
		Theme theme = Shade.theme();
		Font font = Minecraft.getInstance().font;
		// Above everything the inventory drew.
		g.nextStratum();
		if (search().enabled && search().inventory && highlighting && !query.isEmpty() && sum() == null) {
			dim(screen, g);
		}

		ItemRepo.Entry hover = null;
		if (list().enabled) {
			if (list().handle) {
				boolean over = handle(screen).has(mouseX, mouseY);
				if (!over) armed = true;
				else if (armed && !open) {
					open = true;
					armed = false;
				}
				Bounds handle = handle(screen);
				Draw.round(g, handle.x(), handle.y(), handle.w(), handle.h(), 3,
					Draw.alpha(theme.surface(), over ? 1f : 0.8f));
				Shade.text(g, font, Component.literal(paneShown(screen) ? ">" : "<"), handle.x() + 2, handle.y() + 20,
					theme.accent());
			}
			if (paneShown(screen)) hover = drawPane(screen, g, font, theme, mouseX, mouseY);
		}
		if (search().enabled) drawBar(screen, g, font, theme, mouseX, mouseY);
		if (hover != null) {
			Panels.tooltip(g, font, hover, mouseX, mouseY);
		}
	}

	private static ItemRepo.Entry drawPane(Screen screen, GuiGraphicsExtractor g, Font font, Theme theme,
										   int mouseX, int mouseY) {
		SbbsConfig.ItemListConfig c = list();
		Bounds panel = panel(screen);
		Panels.backing(g, panel.x(), panel.y(), panel.w(), panel.h(), c.opacity / 100f);
		List<ItemRepo.Entry> items = filtered();
		Bounds grid = grid(panel, font);
		int columns = grid.w() / CELL;
		int perPage = columns * (grid.h() / CELL);
		int pages = Math.max(1, (items.size() + perPage - 1) / perPage);
		page = Math.clamp(page, 0, pages - 1);
		Shade.centred(g, font, Component.literal("<   " + (page + 1) + " / " + pages + "   >"),
			panel.x() + panel.w() / 2, panel.y() + 7, theme.accentAt(0));

		Bounds box = group == null ? null : groupBox(screen, members(group).size());
		ItemRepo.Entry hover = null;
		for (int i = 0; i < perPage && page * perPage + i < items.size(); i++) {
			ItemRepo.Entry e = items.get(page * perPage + i);
			int x = grid.x() + i % columns * CELL;
			int y = grid.y() + i / columns * CELL;
			boolean over = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL
				&& (box == null || !box.has(mouseX, mouseY));
			cell(g, e, x, y, over);
			// Others are folded behind this one: hovering it unfolds them.
			if (!ItemRepo.groupOf(e.id).isEmpty()) {
				g.blit(RenderPipelines.GUI_TEXTURED, MORE, x + CELL - 10, y + CELL - 7, 0f, 0f, 9, 6, 9, 6,
					theme.accent() | 0xFF000000);
			}
			if (over) {
				hover = e;
				group = ItemRepo.groupOf(e.id).isEmpty() ? null : e;
				groupCell = i;
			}
		}
		if (items.isEmpty()) {
			String text = ItemRepo.problem() != null ? ItemRepo.problem()
				: ItemRepo.items().isEmpty() ? "Loading…" : "Nothing found";
			Shade.centred(g, font, Component.literal(text), panel.x() + panel.w() / 2, grid.y() + 8, theme.muted());
		}

		Foot foot = foot(panel, font);
		drawChips(g, font, theme, foot.orders(), orderNames(), Math.clamp(c.order, 0, 2), mouseX, mouseY);
		drawChips(g, font, theme, foot.filters(), FILTERS, c.filter, mouseX, mouseY);

		if (group != null) {
			List<ItemRepo.Entry> members = members(group);
			box = groupBox(screen, members.size());
			Bounds origin = new Bounds(grid.x() + groupCell % columns * CELL, grid.y() + groupCell / columns * CELL,
				CELL, CELL);
			if (!box.has(mouseX, mouseY) && !origin.has(mouseX, mouseY)) {
				group = null;
			} else {
				g.nextStratum();
				Panels.backing(g, box.x(), box.y(), box.w(), box.h(), 1f);
				int across = (box.w() - 6) / CELL;
				for (int i = 0; i < members.size(); i++) {
					int x = box.x() + 3 + i % across * CELL;
					int y = box.y() + 3 + i / across * CELL;
					boolean over = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL;
					cell(g, members.get(i), x, y, over);
					if (over) hover = members.get(i);
				}
			}
		}
		return hover;
	}

	private static void cell(GuiGraphicsExtractor g, ItemRepo.Entry e, int x, int y, boolean over) {
		Panels.cell(g, e, x, y, over);
		if (list().favourites.contains(e.id)) {
			g.fill(x + CELL - 5, y + 2, x + CELL - 2, y + 5, Colours.argb(list().starColour, 0xFFFFCC22));
		}
	}

	private static void drawChips(GuiGraphicsExtractor g, Font font, Theme theme, List<Bounds> at, String[] names,
								  int chosen, int mouseX, int mouseY) {
		for (int i = 0; i < names.length; i++) {
			Bounds b = at.get(i);
			boolean active = i == chosen;
			Draw.round(g, b.x(), b.y(), b.w(), b.h(), 6, active ? theme.accent()
				: Draw.alpha(theme.surface(), b.has(mouseX, mouseY) ? 1f : 0.55f));
			g.text(font, Component.literal(names[i]), b.x() + 5, b.y() + 2, active ? Shade.pick(0xFF101018, 0xFFFFFFFF) : theme.text(),
				!active && !Shade.light());
		}
	}

	private static void drawBar(Screen screen, GuiGraphicsExtractor g, Font font, Theme theme,
								int mouseX, int mouseY) {
		Bounds bar = bar(screen);
		Draw.round(g, bar.x(), bar.y(), bar.w(), bar.h(), 8, highlighting && search().inventory ? 0xFFFFCC22
			: typing ? theme.accent() : Draw.alpha(theme.surface(), 1f));
		Draw.round(g, bar.x() + 1, bar.y() + 1, bar.w() - 2, bar.h() - 2, 7, Shade.pick(0xFF0E1116, 0xFFC6C9D1));
		String text = query;
		while (font.width(text) > bar.w() - 20) text = text.substring(1);
		if (typing && System.currentTimeMillis() / 500 % 2 == 0) text += "_";
		boolean placeholder = query.isEmpty() && !typing;
		Shade.text(g, font, Component.literal(placeholder ? "Search…" : text), bar.x() + 8, bar.y() + 4,
			placeholder ? theme.muted() : theme.text());

		Bounds options = options(screen);
		Draw.round(g, options.x(), options.y(), options.w(), options.h(), 8,
			Draw.alpha(theme.surface(), options.has(mouseX, mouseY) ? 1f : 0.8f));
		Shade.centred(g, font, Component.literal("⚙"), options.x() + 8, options.y() + 4, theme.accent());

		Double result = sum();
		if (result != null) {
			String answer = "= " + Panels.number(result);
			int w = font.width(answer) + 12;
			Panels.backing(g, bar.x() + bar.w() - w, bar.y() - 18, w, 15, 1f);
			Shade.text(g, font, Component.literal(answer), bar.x() + bar.w() - w + 6, bar.y() - 14, theme.accent());
		}
	}

	/** Darkens every slot whose item does not answer the search. */
	private static void dim(Screen screen, GuiGraphicsExtractor g) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		for (Slot slot : ((AbstractContainerScreen<?>) screen).getMenu().slots) {
			if (!slot.isActive() || SbMenus.leftOut(screen, slot) || matches(slot.getItem())) continue;
			int x = at.sbbs$left() + slot.x;
			int y = at.sbbs$top() + slot.y;
			g.fill(x, y, x + 16, y + 16, Shade.pick(0xC0101014, 0xC0B4B7C0));
		}
	}

	private static boolean matches(ItemStack stack) {
		if (stack.isEmpty()) return false;
		StringBuilder lore = new StringBuilder();
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			lore.append(' ').append(line.getString());
		}
		return Search.matches(query, Search.words(stack.getHoverName().getString().replaceAll("§.", "")),
			Search.words(lore.toString().replaceAll("§.", "")), skyBlockId(stack));
	}

	/** The id the list knows an item in the inventory by; empty when it is not a SkyBlock item. */
	private static String skyBlockId(ItemStack stack) {
		CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		String id = data.getString("id").orElse("");
		// Pets and enchanted books share an id; the list names them by kind and level.
		if (id.equals("PET")) {
			try {
				JsonObject pet = JsonParser.parseString(data.getString("petInfo").orElse("{}")).getAsJsonObject();
				int tier = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC")
					.indexOf(pet.get("tier").getAsString());
				return pet.get("type").getAsString() + ";" + tier;
			} catch (RuntimeException odd) {
				return id;
			}
		}
		if (id.equals("ENCHANTED_BOOK")) {
			CompoundTag enchantments = data.getCompound("enchantments").orElse(null);
			if (enchantments != null && enchantments.size() == 1) {
				String name = enchantments.keySet().iterator().next();
				return name.toUpperCase(Locale.ROOT) + ";" + enchantments.getInt(name).orElse(0);
			}
		}
		return id;
	}

	// ---- Input ------------------------------------------------------------------------

	/** What the mouse is on: an item of the list, or one in the inventory. */
	private static ItemRepo.Entry pointed(Screen screen) {
		if (paneShown(screen)) {
			if (group != null) {
				List<ItemRepo.Entry> members = members(group);
				Bounds box = groupBox(screen, members.size());
				if (box.has(lastX, lastY)) {
					int across = (box.w() - 6) / CELL;
					int column = (lastX - box.x() - 3) / CELL;
					int index = (lastY - box.y() - 3) / CELL * across + column;
					return column < across && index >= 0 && index < members.size() ? members.get(index) : null;
				}
			}
			Bounds panel = panel(screen);
			Bounds grid = grid(panel, Minecraft.getInstance().font);
			if (grid.has(lastX, lastY)) {
				int columns = grid.w() / CELL;
				int index = page * columns * (grid.h() / CELL)
					+ (lastY - grid.y()) / CELL * columns + (lastX - grid.x()) / CELL;
				List<ItemRepo.Entry> items = filtered();
				return index >= 0 && index < items.size() ? items.get(index) : null;
			}
			if (panel.has(lastX, lastY)) return null;
		}
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		for (Slot slot : ((AbstractContainerScreen<?>) screen).getMenu().slots) {
			int x = at.sbbs$left() + slot.x;
			int y = at.sbbs$top() + slot.y;
			if (slot.isActive() && !SbMenus.leftOut(screen, slot) && lastX >= x - 1 && lastX < x + 17 && lastY >= y - 1 && lastY < y + 17) {
				return ItemRepo.get(skyBlockId(slot.getItem()));
			}
		}
		return null;
	}

	private static void star(ItemRepo.Entry e) {
		if (!list().favourites.remove(e.id)) list().favourites.add(e.id);
		ConfigManager.save();
	}

	private static void pick(ItemRepo.Entry e) {
		query = "id:" + e.id;
		highlighting = search().inventory;
		searched();
	}

	static void wiki(Screen screen, ItemRepo.Entry e) {
		String page = e.wiki() != null ? e.wiki()
			: "https://wiki.hypixel.net/index.php?search=" + URLEncoder.encode(e.name, StandardCharsets.UTF_8);
		try {
			ConfirmLinkScreen.confirmLinkNow(screen, URI.create(page.replace(" ", "%20")));
		} catch (IllegalArgumentException badLink) {
			// A link the repository wrote wrongly is not worth a crash.
		}
	}

	/** Returns whether the click was ours. */
	private static boolean click(Screen screen, MouseButtonEvent event) {
		lastX = (int) event.x();
		lastY = (int) event.y();
		if (!covers(screen, event.x(), event.y())) {
			setTyping(false);
			return false;
		}
		if (search().enabled && options(screen).has(event.x(), event.y())) {
			Mc.setScreen(new SettingsScreen(screen));
			return true;
		}
		setTyping(search().enabled && bar(screen).has(event.x(), event.y()));
		if (typing) {
			if (list().enabled) {
				open = true;
				armed = false;
			}
			long now = System.currentTimeMillis();
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
				query = "";
				searched();
			} else if (search().inventory && now - searchClickedAt < 300) {
				highlighting = !highlighting;
				if (highlighting && !list().openWhenSearching) open = false;
				now = 0;
			}
			searchClickedAt = now;
			return true;
		}
		if (list().handle && handle(screen).has(event.x(), event.y())) {
			open = !paneShown(screen);
			armed = false;
			return true;
		}
		if (!paneShown(screen)) return true;
		ItemRepo.Entry e = pointed(screen);
		if (e != null) {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) RecipeScreen.open(screen, e.id, event.button() == InputConstants.MOUSE_BUTTON_RIGHT);
			else pick(e);
			return true;
		}
		Bounds panel = panel(screen);
		if (event.y() < panel.y() + 19) {
			page += event.x() < panel.x() + panel.w() / 2.0 ? -1 : 1;
			group = null;
			return true;
		}
		Foot foot = foot(panel, Minecraft.getInstance().font);
		SbbsConfig.ItemListConfig c = list();
		for (int i = 0; i < ORDERS.length; i++) {
			if (!foot.orders().get(i).has(event.x(), event.y())) continue;
			// Right click turns an order upside down.
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) c.ascending.set(i, !c.ascending.get(i));
			else c.order = i;
			if (c.order == 2) BazaarPrices.refreshIfStale();
			page = 0;
			ConfigManager.save();
			return true;
		}
		for (int i = 0; i < FILTERS.length; i++) {
			if (!foot.filters().get(i).has(event.x(), event.y())) continue;
			c.filter = i;
			page = 0;
			ConfigManager.save();
			return true;
		}
		return true;
	}

	/** Returns whether the key was ours: while typing, the inventory must not act on it. */
	private static boolean key(Screen screen, KeyEvent event) {
		if (!enabled() || ownScreen(screen)) return false;
		boolean control = event.hasControlDown();
		if (search().enabled && search().ctrlF && control && event.key() == InputConstants.KEY_F) {
			setTyping(!typing);
			if (typing && list().enabled) open = true;
			return true;
		}
		if (typing) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				setTyping(false);
			} else if (event.key() == InputConstants.KEY_RETURN) {
				Double result = sum();
				if (result != null) {
					query = Panels.number(result).replace(",", "");
					if (search().copyResult) Minecraft.getInstance().keyboardHandler.setClipboard(query);
				}
			} else if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
				query = control ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
				searched();
			} else if (control && event.key() == InputConstants.KEY_V) {
				String pasted = query
					+ Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("\\p{Cntrl}", "");
				query = pasted.substring(0, Math.min(64, pasted.length()));
				searched();
			}
			return true;
		}
		int key = event.key();
		if (!list().enabled || control
			|| key != InputConstants.KEY_R && key != InputConstants.KEY_U && key != InputConstants.KEY_F) {
			return false;
		}
		ItemRepo.Entry e = pointed(screen);
		if (e == null) return false;
		if (key == InputConstants.KEY_F) star(e);
		else RecipeScreen.open(screen, e.id, key == InputConstants.KEY_U);
		return true;
	}
}
