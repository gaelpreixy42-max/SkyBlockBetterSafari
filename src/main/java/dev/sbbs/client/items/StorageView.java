package dev.sbbs.client.items;

import dev.sbbs.compat.Slots;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.sbbs.SBBS;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import dev.sbbs.mixin.SlotAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every ender chest page and backpack on one screen.
 *
 * <p>The page that is open is the game's own chest, its slots moved into its card, so that every
 * click stays an ordinary one. The others are pictures of what they held when last opened, and
 * clicking one types the command that opens it: one click, one command.
 */
public final class StorageView {

	private static final Identifier FIRST = Identifier.fromNamespaceAndPath("sbbs", "first");
	private static final int ENDER_PAGES = 9;
	private static final int BACKPACKS = 18;
	private static final int CARD = 170;
	private static final int GAP = 5;
	private static final int HEADER = 14;
	/** What is above the cards, and what is below them: the inventory and its margins. */
	private static final int HEAD = 24;
	private static final int FOOT = 90;
	private static final int AWAY = -10000;

	private static final Pattern ENDER = Pattern.compile("Ender Chest(?: \\((\\d+)/(\\d+)\\))?");
	private static final Pattern BACKPACK = Pattern.compile(".+ Backpack (?:✦ )?\\(Slot #(\\d+)\\)");

	/** A page as last seen; no rows means it is known to exist and was never opened. */
	private static final class Page {
		int rows;
		List<ItemStack> items = new ArrayList<>();
	}

	private record Card(int index, int x, int y, int height) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + CARD && my >= y && my < y + height;
		}
	}

	private static final Map<String, TreeMap<Integer, Page>> PROFILES = new HashMap<>();
	private static final List<Card> CARDS = new ArrayList<>();
	/** Where the game had put each slot, to give the chest back as it was. */
	private static final Map<Slot, int[]> HOMES = new HashMap<>();
	private static boolean loaded;
	private static boolean dirty;
	private static String profile = "default";

	private static Screen shown;
	private static Screen classic;
	private static Screen arranged;
	private static Screen revealed;
	private static int imageWidth;
	private static int imageHeight;

	private static String query = "";
	private static boolean typing;
	private static int scroll;
	private static int contentHeight;
	private static int maxScroll;
	/** Whether the scroll bar is held. */
	private static boolean dragging;
	private static long commandAt;

	/** The panel, the part of it the cards scroll in, and the player's inventory. */
	private static int left, top, width, height, viewTop, viewBottom, inventoryX, inventoryY;

	private StorageView() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen chest)) return;
			setTyping(false);
			ScreenEvents.afterTick(screen).register(s -> read(chest));
			ScreenEvents.remove(screen).register(s -> {
				setTyping(false);
				save();
			});
			ScreenMouseEvents.allowMouseClick(screen).addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
			ScreenMouseEvents.allowMouseClick(screen).register(FIRST, (s, event) ->
				!showing(s) || !click(chest, event.x(), event.y(), event.button()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
				if (!showing(s)) return true;
				scroll = Math.clamp(scroll - (int) Math.signum(sy) * 36, 0, maxScroll);
				return false;
			});
			ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> {
				dragging = false;
				return true;
			});
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (!showing(s)) return true;
				if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
					int step = viewBottom - viewTop - 18;
					scroll = Math.clamp(scroll + (event.key() == InputConstants.KEY_PAGEUP ? -step : step), 0, maxScroll);
					return false;
				}
				if (!typing) return true;
				if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
					setTyping(false);
				} else if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
					query = event.hasControlDown() ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
					scroll = 0;
				}
				return false;
			});
			ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> {
				if (!showing(s) || !typing) return true;
				if (query.length() < 40) query += new String(Character.toChars(event.codepoint()));
				scroll = 0;
				return false;
			});
		});
	}

	public static boolean showing(Object screen) {
		return shown == screen;
	}

	private static String title(ContainerScreen screen) {
		return screen.getTitle().getString().replaceAll("§.", "").trim();
	}

	/** The page a chest is: 0 to 8 ender chest, 9 onwards backpacks, -1 the Storage menu, -2 neither. */
	private static int pageOf(ContainerScreen screen) {
		String title = title(screen);
		if (title.equals("Storage")) return -1;
		Matcher ender = ENDER.matcher(title);
		if (ender.matches()) {
			int page = ender.group(1) == null ? 1 : Integer.parseInt(ender.group(1));
			return page >= 1 && page <= ENDER_PAGES ? page - 1 : -2;
		}
		Matcher backpack = BACKPACK.matcher(title);
		if (backpack.matches()) {
			int slot = Integer.parseInt(backpack.group(1));
			return slot >= 1 && slot <= BACKPACKS ? ENDER_PAGES + slot - 1 : -2;
		}
		return -2;
	}

	/** Whether this screen is shown as storage; asked each frame before anything of it is drawn. */
	public static boolean takes(ContainerScreen screen) {
		boolean wanted = ConfigManager.get().layouts.all && ConfigManager.get().layouts.storage && classic != screen && pageOf(screen) != -2
			&& (arranged == screen || SafariLocation.inSkyBlock());
		if (wanted) {
			shown = screen;
			return true;
		}
		shown = null;
		if (arranged == screen) restore(screen);
		return false;
	}

	// ---- What is known ----------------------------------------------------------------

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("sbbs-storage.json");
	}

	private static TreeMap<Integer, Page> pages() {
		for (String line : SafariLocation.tabListEntries()) {
			if (!line.startsWith("Profile: ")) continue;
			String name = line.substring(9).trim().split(" ")[0];
			if (!name.isEmpty()) profile = name.toLowerCase(Locale.ROOT);
		}
		load();
		return PROFILES.computeIfAbsent(profile, p -> new TreeMap<>());
	}

	private static DynamicOps<JsonElement> ops() {
		Minecraft client = Minecraft.getInstance();
		return client.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
	}

	private static void load() {
		if (loaded || Minecraft.getInstance().level == null) return;
		loaded = true;
		if (!Files.exists(file())) return;
		try {
			JsonObject root = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
			DynamicOps<JsonElement> ops = ops();
			for (var saved : root.entrySet()) {
				TreeMap<Integer, Page> pages = PROFILES.computeIfAbsent(saved.getKey(), p -> new TreeMap<>());
				for (var entry : saved.getValue().getAsJsonObject().entrySet()) {
					JsonObject json = entry.getValue().getAsJsonObject();
					Page page = new Page();
					page.rows = json.get("rows").getAsInt();
					for (JsonElement item : json.getAsJsonArray("items")) {
						page.items.add(item.isJsonNull() ? ItemStack.EMPTY
							: ItemStack.CODEC.parse(ops, item).result().orElse(ItemStack.EMPTY));
					}
					pages.put(Integer.parseInt(entry.getKey()), page);
				}
			}
		} catch (IOException | RuntimeException broken) {
			SBBS.LOGGER.warn("Could not read the saved storage", broken);
		}
	}

	private static void save() {
		if (!dirty || Minecraft.getInstance().level == null) return;
		dirty = false;
		try {
			DynamicOps<JsonElement> ops = ops();
			JsonObject root = new JsonObject();
			PROFILES.forEach((name, pages) -> {
				JsonObject all = new JsonObject();
				pages.forEach((index, page) -> {
					JsonObject json = new JsonObject();
					json.addProperty("rows", page.rows);
					JsonArray items = new JsonArray();
					for (ItemStack item : page.items) {
						items.add(item.isEmpty() ? JsonNull.INSTANCE
							: ItemStack.CODEC.encodeStart(ops, item).result().orElse(JsonNull.INSTANCE));
					}
					json.add("items", items);
					all.add(String.valueOf(index), json);
				});
				root.add(name, all);
			});
			Files.writeString(file(), new Gson().toJson(root), StandardCharsets.UTF_8);
		} catch (IOException | RuntimeException broken) {
			SBBS.LOGGER.warn("Could not save the storage", broken);
		}
	}

	/** Remembers what the open chest shows. */
	private static void read(ContainerScreen screen) {
		if (!(ConfigManager.get().layouts.all && ConfigManager.get().layouts.storage) || !SafariLocation.inSkyBlock()) return;
		int index = pageOf(screen);
		if (index == -2) return;
		var menu = screen.getMenu();
		int chest = menu.getRowCount() * 9;
		// Nothing at all means the contents have not arrived yet, not that the page is empty.
		boolean arrived = false;
		for (int i = 0; i < chest && !arrived; i++) arrived = !menu.getSlot(i).getItem().isEmpty();
		if (!arrived) return;
		TreeMap<Integer, Page> pages = pages();
		if (index == -1) {
			for (int i = 9; i < Math.min(18, chest); i++) {
				present(pages, i - 9, menu.getSlot(i).getItem(), "red_stained_glass_pane");
			}
			for (int i = 27; i < Math.min(45, chest); i++) {
				present(pages, ENDER_PAGES + i - 27, menu.getSlot(i).getItem(), "stained_glass_pane");
			}
			return;
		}
		Matcher ender = ENDER.matcher(title(screen));
		if (ender.matches() && ender.group(2) != null) {
			for (int i = 0; i < Math.min(ENDER_PAGES, Integer.parseInt(ender.group(2))); i++) {
				if (!pages.containsKey(i)) {
					pages.put(i, new Page());
					dirty = true;
				}
			}
		}
		Page page = pages.computeIfAbsent(index, i -> new Page());
		// The first row is the buttons for turning pages.
		int size = chest - 9;
		boolean same = page.rows == menu.getRowCount() - 1 && page.items.size() == size;
		for (int i = 0; i < size && same; i++) same = ItemStack.matches(page.items.get(i), menu.getSlot(i + 9).getItem());
		if (same) return;
		page.rows = menu.getRowCount() - 1;
		page.items = new ArrayList<>(size);
		for (int i = 0; i < size; i++) page.items.add(menu.getSlot(i + 9).getItem().copy());
		dirty = true;
	}

	/** What the Storage menu says of a slot: there is a page there, or there is not. */
	private static void present(TreeMap<Integer, Page> pages, int index, ItemStack stack, String locked) {
		if (stack.isEmpty()) return;
		String item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (item.endsWith(locked) || item.equals("gray_dye")) {
			dirty |= pages.remove(index) != null;
		} else if (!pages.containsKey(index)) {
			pages.put(index, new Page());
			dirty = true;
		}
	}

	// ---- Layout -----------------------------------------------------------------------

	private static String name(int index) {
		return index < ENDER_PAGES ? "Ender Chest " + (index + 1) : "Backpack " + (index - ENDER_PAGES + 1);
	}

	private static boolean matches(ItemStack stack) {
		if (stack.isEmpty()) return false;
		StringBuilder text = new StringBuilder(stack.getHoverName().getString());
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			text.append(' ').append(line.getString());
		}
		return text.toString().replaceAll("§.", "").toLowerCase(Locale.ROOT)
			.contains(query.toLowerCase(Locale.ROOT).trim());
	}

	private static boolean seen(int y, int h) {
		return y >= viewTop && y + h <= viewBottom;
	}

	private static void layout(ContainerScreen screen) {
		int current = pageOf(screen);
		TreeMap<Integer, Page> pages = pages();
		List<Integer> list = new ArrayList<>();
		for (var entry : pages.entrySet()) {
			if (entry.getKey() == current || query.isBlank()
				|| entry.getValue().items.stream().anyMatch(StorageView::matches)) list.add(entry.getKey());
		}
		if (current >= 0 && !list.contains(current)) list.add(current);
		list.sort(null);

		int columns = Math.clamp((screen.width - 30) / (CARD + GAP), 1, 3);
		width = columns * (CARD + GAP) + GAP + 10;
		left = (screen.width - width) / 2;

		List<Card> cards = new ArrayList<>();
		int y = 0;
		int rowHeight = 0;
		int wanted = -1;
		for (int i = 0; i < list.size(); i++) {
			if (i % columns == 0 && i > 0) {
				y += rowHeight + GAP;
				rowHeight = 0;
			}
			int index = list.get(i);
			Page page = pages.get(index);
			int rows = index == current ? screen.getMenu().getRowCount() - 1 : page.rows;
			int h = HEADER + Math.max(1, rows) * 18 + 4;
			rowHeight = Math.max(rowHeight, h);
			if (index == current) wanted = y;
			cards.add(new Card(index, left + GAP + 2 + i % columns * (CARD + GAP), y, h));
		}
		contentHeight = y + rowHeight;
		height = Math.min(screen.height - 8, HEAD + Math.max(HEADER + 22, contentHeight) + FOOT);
		top = (screen.height - height) / 2;
		viewTop = top + HEAD;
		inventoryX = left + (width - 162) / 2;
		inventoryY = top + height - 84;
		viewBottom = inventoryY - 6;
		maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		// A page just opened is brought into view, once.
		if (revealed != screen && wanted >= 0) {
			revealed = screen;
			if (wanted < scroll || wanted > scroll + 18) scroll = wanted;
		}
		scroll = Math.clamp(scroll, 0, maxScroll);
		CARDS.clear();
		for (Card card : cards) {
			CARDS.add(new Card(card.index, card.x, viewTop + card.y - scroll, card.height));
		}
	}

	/** Moves the chest's own slots to where they are drawn. */
	private static void arrange(ContainerScreen screen) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		if (arranged != screen) {
			arranged = screen;
			HOMES.clear();
			imageWidth = at.sbbs$imageWidth();
			imageHeight = at.sbbs$imageHeight();
			for (Slot slot : screen.getMenu().slots) HOMES.put(slot, new int[] {slot.x, slot.y});
		}
		at.sbbs$setLeft(left);
		at.sbbs$setTop(top);
		at.sbbs$setImageWidth(width);
		at.sbbs$setImageHeight(height);

		int current = pageOf(screen);
		Card open = null;
		for (Card card : CARDS) {
			if (card.index == current) open = card;
		}
		int chest = screen.getMenu().getRowCount() * 9;
		for (Slot slot : screen.getMenu().slots) {
			int x = AWAY;
			int y = AWAY;
			if (slot.index >= chest) {
				int own = slot.index - chest;
				x = inventoryX + own % 9 * 18 + 1;
				y = inventoryY + own / 9 * 18 + (own >= 27 ? 4 : 0) + 1;
			} else if (slot.index >= 9 && open != null) {
				int i = slot.index - 9;
				int sy = open.y + HEADER + i / 9 * 18;
				if (seen(sy, 18)) {
					x = open.x + 4 + i % 9 * 18 + 1;
					y = sy + 1;
				}
			}
			move(slot, x == AWAY ? AWAY : x - left, y == AWAY ? AWAY : y - top);
		}
		Slots.sync(screen);
	}

	private static void move(Slot slot, int x, int y) {
		((SlotAccessor) slot).sbbs$setX(x);
		((SlotAccessor) slot).sbbs$setY(y);
	}

	private static void restore(ContainerScreen screen) {
		arranged = null;
		for (Slot slot : screen.getMenu().slots) {
			int[] home = HOMES.get(slot);
			if (home != null) move(slot, home[0], home[1]);
		}
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		at.sbbs$setImageWidth(imageWidth);
		at.sbbs$setImageHeight(imageHeight);
		at.sbbs$setLeft((screen.width - imageWidth) / 2);
		at.sbbs$setTop((screen.height - imageHeight) / 2);
		Slots.sync(screen);
	}

	// ---- Drawing ----------------------------------------------------------------------

	private static int searchLeft() {
		return left + width - 162;
	}

	private static int classicLeft() {
		return left + width - 54;
	}

	private static int barLeft() {
		return left + width - 9;
	}

	private static int thumbHeight() {
		int view = viewBottom - viewTop;
		return Math.max(16, view * view / Math.max(view, contentHeight));
	}

	/** One square: tinted and ringed by the colour of what is in it. */
	private static void tile(GuiGraphicsExtractor g, ItemStack stack, int x, int y, boolean over, int accent) {
		if (stack.isEmpty()) {
			SbMenus.quad(g, SbMenus.TILE, x, y, 18, 18, 72, 72,
				Draw.alpha(Shade.base(), Shade.layer(over ? 0.16f : 0.05f)));
			return;
		}
		int name = SbMenus.nameColour(stack);
		int colour = name == 0 ? Shade.base() : Shade.ink(name);
		if (over) SbMenus.quad(g, SbMenus.GLOW, x - 5, y - 5, 28, 28, 112, 112, Draw.alpha(name == 0 ? accent : colour, 0.5f));
		SbMenus.quad(g, SbMenus.TILE, x, y, 18, 18, 72, 72, Draw.alpha(colour, Shade.layer(over ? 0.34f : 0.17f)));
		SbMenus.quad(g, SbMenus.EDGE, x, y, 18, 18, 72, 72,
			Draw.alpha(colour, over ? 1f : name == 0 ? Shade.layer(0.18f) : 0.6f));
	}

	private static boolean over(int x, int y, int mouseX, int mouseY) {
		return mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18;
	}

	/** Draws the storage in place of the chest's picture. */
	public static void background(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		paint(screen, g, mouseX, mouseY);
		SkyExtras.draw("storage", g, left, top, width, height, mouseX, mouseY);
	}

	private static void paint(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (dragging && maxScroll > 0) {
			int travel = viewBottom - viewTop - thumbHeight();
			scroll = Math.clamp((long) (mouseY - viewTop - thumbHeight() / 2) * maxScroll / Math.max(1, travel), 0, maxScroll);
		}
		layout(screen);
		arrange(screen);
		Theme theme = Shade.theme();
		Font font = Minecraft.getInstance().font;
		int accent = theme.accent();
		int current = pageOf(screen);
		TreeMap<Integer, Page> pages = pages();

		if (Fancy.on()) {
			Fancy.window(g, left, top, width, height);
		} else {
			SbMenus.nine(g, SbMenus.SHADOW, left - 11, top - 11, width + 22, height + 22, 16, 192,
				Shade.pick(0xC0000000, 0x70000000));
			SbMenus.nine(g, SbMenus.PANEL, left, top, width, height, 8, 96, Shade.pick(0xF7111520, 0xF7B4B7C0));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, left, top, width, height, 8, 96, Draw.alpha(accent, 0.3f));
		}
		Shade.text(g, font, Component.literal("Storage"), left + 10, top + 8, theme.text());
		int count = pages.size();
		Shade.text(g, font, Component.literal(count + (count == 1 ? " page" : " pages")),
			left + 16 + font.width("Storage"), top + 8, theme.muted());
		g.fill(left + 9, top + 20, left + width - 9, top + 21, Draw.alpha(accent, 0.14f));
		g.fill(left + 9, top + 20, left + 9 + font.width("Storage") + 2, top + 21, Draw.alpha(accent, 0.7f));

		Draw.round(g, searchLeft(), top + 4, 102, 14, 7, typing ? accent : Fancy.surface(0xFF2C3247, 0xFF71778A));
		Draw.round(g, searchLeft() + 1, top + 5, 100, 12, 6, Fancy.surface(0xFF0E1116, 0xFFC6C9D1));
		String text = query;
		while (font.width(text) > 88) text = text.substring(1);
		if (typing && System.currentTimeMillis() / 500 % 2 == 0) text += "_";
		boolean empty = query.isEmpty() && !typing;
		Shade.text(g, font, Component.literal(empty ? "Search…" : text), searchLeft() + 6, top + 7,
			empty ? theme.muted() : theme.text());
		boolean overClassic = mouseX >= classicLeft() && mouseX < classicLeft() + 46 && mouseY >= top + 4 && mouseY < top + 18;
		Draw.round(g, classicLeft(), top + 4, 46, 14, 7,
			overClassic ? Fancy.surface(0xFF3A4260, 0xFF848A9C) : Fancy.surface(0xFF262C40, 0xFF9CA1B0));
		Shade.centred(g, font, Component.literal("Classic"), classicLeft() + 23, top + 7, theme.text());

		g.enableScissor(left, viewTop, left + width, viewBottom);
		for (Card card : CARDS) {
			if (card.y + card.height <= viewTop || card.y >= viewBottom) continue;
			boolean open = card.index == current;
			boolean hovered = card.has(mouseX, mouseY) && mouseY >= viewTop && mouseY < viewBottom;
			SbMenus.nine(g, SbMenus.PANEL, card.x, card.y, CARD, card.height, 8, 96,
				open ? Shade.pick(0xFF252D46, 0xFF9AA0B2) : hovered ? Shade.pick(0xFF20273C, 0xFFA0A5B4)
					: Shade.pick(0xFF1A1F30, 0xFFA8ACB9));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, card.x, card.y, CARD, card.height, 8, 96,
				Draw.alpha(accent, open ? 0.95f : hovered ? 0.55f : 0.12f));
		}
		for (Card card : CARDS) {
			boolean open = card.index == current;
			Page page = pages.get(card.index);
			int rows = open ? screen.getMenu().getRowCount() - 1 : page.rows;
			if (seen(card.y, HEADER)) {
				Draw.round(g, card.x + 5, card.y + 4, 2, 8, 1, Draw.alpha(accent, open ? 1f : 0.45f));
				Shade.text(g, font, Component.literal(name(card.index)), card.x + 11, card.y + 4, theme.text());
				// How full it is.
				int used = 0;
				if (open) {
					for (int i = 9; i < 9 + rows * 9; i++) {
						if (!screen.getMenu().getSlot(i).getItem().isEmpty()) used++;
					}
				} else {
					for (ItemStack stack : page.items) {
						if (!stack.isEmpty()) used++;
					}
				}
				if (rows > 0) {
					String full = used + "/" + rows * 9;
					Shade.text(g, font, Component.literal(full), card.x + CARD - 6 - font.width(full), card.y + 4,
						theme.muted());
				}
			}
			if (rows == 0) {
				if (seen(card.y + HEADER, 18)) {
					Shade.text(g, font, Component.literal("Click to open it once"), card.x + 11, card.y + HEADER + 5,
						theme.muted());
				}
				continue;
			}
			for (int i = 0; i < rows * 9; i++) {
				int x = card.x + 4 + i % 9 * 18;
				int y = card.y + HEADER + i / 9 * 18;
				if (!seen(y, 18)) continue;
				ItemStack stack = open ? screen.getMenu().getSlot(i + 9).getItem()
					: i < page.items.size() ? page.items.get(i) : ItemStack.EMPTY;
				tile(g, stack, x, y, over(x, y, mouseX, mouseY), accent);
				if (open || stack.isEmpty()) continue;
				g.item(stack, x + 1, y + 1);
				g.itemDecorations(font, stack, x + 1, y + 1);
			}
		}
		g.disableScissor();
		if (CARDS.isEmpty()) {
			Shade.centred(g, font, Component.literal(query.isBlank() ? "Open your pages once to see them here" : "Nothing found"),
				left + width / 2, viewTop + 12, theme.muted());
		}
		if (maxScroll > 0) {
			int view = viewBottom - viewTop;
			int thumb = thumbHeight();
			int at = viewTop + (view - thumb) * scroll / maxScroll;
			Draw.round(g, barLeft(), viewTop, 4, view, 2, Draw.alpha(Shade.base(), Shade.layer(0.08f)));
			Draw.round(g, barLeft(), at, 4, thumb, 2, Draw.alpha(accent, dragging ? 1f : 0.7f));
		}

		SbMenus.nine(g, SbMenus.PANEL, inventoryX - 5, inventoryY - 4, 172, 84, 8, 96, Shade.pick(0x60000000, 0x24000000));
		int chest = screen.getMenu().getRowCount() * 9;
		for (int i = 0; i < 36; i++) {
			int x = inventoryX + i % 9 * 18;
			int y = inventoryY + i / 9 * 18 + (i >= 27 ? 4 : 0);
			tile(g, screen.getMenu().getSlot(chest + i).getItem(), x, y, over(x, y, mouseX, mouseY), accent);
		}
	}

	/** Drawn over the items: what the search rules out, and the tooltip of a remembered item. */
	public static void over(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (showing(screen)) SkyExtras.tooltip("storage", g, left, top, mouseX, mouseY);
		pointed(screen, g, mouseX, mouseY, delta);
	}

	private static void pointed(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!showing(screen) || !(screen instanceof ContainerScreen chest)) return;
		Font font = Minecraft.getInstance().font;
		int current = pageOf(chest);
		TreeMap<Integer, Page> pages = pages();
		ItemStack hover = ItemStack.EMPTY;
		g.nextStratum();
		for (Card card : CARDS) {
			if (card.index == current) continue;
			Page page = pages.get(card.index);
			if (page == null) continue;
			for (int i = 0; i < Math.min(page.rows * 9, page.items.size()); i++) {
				int x = card.x + 4 + i % 9 * 18;
				int y = card.y + HEADER + i / 9 * 18;
				ItemStack stack = page.items.get(i);
				if (!seen(y, 18) || stack.isEmpty()) continue;
				if (!query.isBlank() && !matches(stack)) g.fill(x + 1, y + 1, x + 17, y + 17, Shade.pick(0xC0101014, 0xC0B4B7C0));
				if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) hover = stack;
			}
		}
		if (!query.isBlank()) {
			for (Slot slot : chest.getMenu().slots) {
				if (slot.x == AWAY || !slot.hasItem() || matches(slot.getItem())) continue;
				g.fill(left + slot.x, top + slot.y, left + slot.x + 16, top + slot.y + 16, Shade.pick(0xC0101014, 0xC0B4B7C0));
			}
		}
		if (!hover.isEmpty() && chest.getMenu().getCarried().isEmpty()) {
			g.setTooltipForNextFrame(font, hover, mouseX, mouseY);
		}
	}

	// ---- Input ------------------------------------------------------------------------

	private static void setTyping(boolean on) {
		if (on == typing) return;
		typing = on;
		ItemListOverlay.textInput(on);
	}

	/** Returns whether the click was ours rather than the chest's. */
	private static boolean click(ContainerScreen screen, double mx, double my, int button) {
		if (SkyExtras.click("storage", left, top, mx, my)) return true;
		boolean header = my >= top + 4 && my < top + 18;
		if (button == InputConstants.MOUSE_BUTTON_LEFT && maxScroll > 0 && mx >= barLeft() - 2 && mx < barLeft() + 6 && my >= viewTop && my < viewBottom) {
			dragging = true;
			return true;
		}
		boolean search = header && mx >= searchLeft() && mx < searchLeft() + 102;
		setTyping(search);
		if (search) {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) query = "";
			return true;
		}
		if (header && mx >= classicLeft() && mx < classicLeft() + 46) {
			classic = screen;
			return true;
		}
		if (my < viewTop || my >= viewBottom) return false;
		for (Card card : CARDS) {
			if (card.index == pageOf(screen) || !card.has(mx, my)) continue;
			// With something on the cursor, a click must not leave the page.
			if (!screen.getMenu().getCarried().isEmpty()) return true;
			open(card.index);
			return true;
		}
		return false;
	}

	private static void open(int index) {
		Minecraft client = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (client.player == null || now - commandAt < 300) return;
		commandAt = now;
		client.player.connection.sendCommand(index < ENDER_PAGES
			? "enderchest " + (index + 1) : "backpack " + (index - ENDER_PAGES + 1));
	}
}
