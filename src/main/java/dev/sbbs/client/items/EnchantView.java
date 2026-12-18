package dev.sbbs.client.items;

import dev.sbbs.compat.Slots;
import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SkyBlock's enchantment table as one panel: the item and what it already has on the left, the
 * enchantments on offer as cards, the inventory underneath.
 *
 * <p>Nothing is done for the player: a card stands for one slot of the game's menu, and clicking
 * it clicks that slot once.
 */
public final class EnchantView {

	private static final Identifier FIRST = Identifier.fromNamespaceAndPath("sbbs", "first");
	private static final int WIDTH = 336;
	private static final int ASIDE = 100;
	private static final int CARD = 110;
	private static final int ROW = 17;
	private static final int AWAY = -10000;

	private static final int ITEM = 19;
	private static final int STATE = 23;
	private static final int FIRST_BOOK = 12;
	private static final int PAGE_UP = 17;
	private static final int PAGE_DOWN = 35;
	private static final int BACK = 45;
	private static final int BOTTLE = 50;

	private static final Pattern COST = Pattern.compile("(\\d+) Exp Levels?");

	private enum State { EMPTY, INVALID, LIST, LEVELS, LOADING }

	private record Card(int slot, ItemStack book, int x, int y) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + CARD && my >= y && my < y + ROW - 1;
		}
	}

	private static final List<Card> CARDS = new ArrayList<>();
	private static final Map<Slot, int[]> HOMES = new HashMap<>();

	private static Screen shown;
	private static Screen classic;
	private static Screen arranged;
	private static int imageWidth;
	private static int imageHeight;
	private static State state = State.LOADING;
	/** The item being enchanted, kept while the levels of one enchantment are on screen. */
	private static ItemStack item = ItemStack.EMPTY;
	private static long lastMillis;
	private static long clickedAt;
	private static String query = "";
	private static boolean typing;
	private static int left, top, height, inventoryX, inventoryY;

	private EnchantView() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen chest)) return;
			setTyping(false);
			ScreenEvents.remove(screen).register(s -> setTyping(false));
			ScreenMouseEvents.allowMouseClick(screen).addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
			ScreenMouseEvents.allowMouseClick(screen).register(FIRST, (s, event) ->
				!showing(s) || !click(chest, event.x(), event.y(), event.button()));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (!showing(s) || !typing) return true;
				if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
					setTyping(false);
				} else if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
					query = event.hasControlDown() ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
				}
				return false;
			});
			ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> {
				if (!showing(s) || !typing) return true;
				if (query.length() < 24) query += new String(Character.toChars(event.codepoint()));
				return false;
			});
		});
	}

	public static boolean showing(Object screen) {
		return shown == screen;
	}

	private static boolean isTable(ContainerScreen screen) {
		if (!screen.getTitle().getString().replaceAll("§.", "").trim().startsWith("Enchant Item")) return false;
		var menu = screen.getMenu();
		if (menu.getRowCount() != 6) return false;
		// Until the contents arrive there is no telling this table from the Hex's page of the same name.
		boolean arrived = false;
		for (int i = 45; i < 54 && !arrived; i++) arrived = !menu.getSlot(i).getItem().isEmpty();
		return arrived && !menu.getSlot(BOTTLE).getItem().is(Items.EXPERIENCE_BOTTLE);
	}

	/** Whether this screen is shown as the table; asked each frame before anything of it is drawn. */
	public static boolean takes(ContainerScreen screen) {
		boolean wanted = ConfigManager.get().layouts.all && ConfigManager.get().layouts.enchantTable && classic != screen && isTable(screen)
			&& (arranged == screen || SafariLocation.inSkyBlock());
		if (wanted) {
			shown = screen;
			return true;
		}
		shown = null;
		if (arranged == screen) restore(screen);
		return false;
	}

	// ---- Reading the menu -------------------------------------------------------------

	private static String itemId(ItemStack stack) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	private static ItemStack slot(ContainerScreen screen, int index) {
		return screen.getMenu().getSlot(index).getItem();
	}

	private static State read(ContainerScreen screen) {
		// Picking a level opens a new window, which keeps the item; a table opened anew does not.
		long now = System.currentTimeMillis();
		if (now - lastMillis > 500) {
			item = ItemStack.EMPTY;
			query = "";
		}
		lastMillis = now;
		if (slot(screen, BACK).is(Items.ARROW) && !item.isEmpty()) return State.LEVELS;
		ItemStack mark = slot(screen, STATE);
		ItemStack placed = slot(screen, ITEM);
		if (!mark.isEmpty() && itemId(mark).equals("red_dye")) return State.INVALID;
		if (!mark.isEmpty() && itemId(mark).equals("gray_dye") || placed.isEmpty()) {
			item = ItemStack.EMPTY;
			return State.EMPTY;
		}
		ItemStack first = slot(screen, FIRST_BOOK);
		if (mark.isEmpty() || !first.isEmpty() && !first.is(Items.ENCHANTED_BOOK)) return State.LOADING;
		item = placed.copy();
		return State.LIST;
	}

	private static boolean isPane(ItemStack stack) {
		return stack.isEmpty() || itemId(stack).endsWith("glass_pane");
	}

	private static String plain(ItemStack stack) {
		return stack.getHoverName().getString().replaceAll("§.", "").trim();
	}

	private static String letters(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
	}

	/** The enchantments on the item, by id. */
	private static Map<String, Integer> applied() {
		Map<String, Integer> out = new TreeMap<>();
		CompoundTag data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		CompoundTag enchantments = data.getCompound("enchantments").orElse(null);
		if (enchantments == null) return out;
		for (String id : enchantments.keySet()) out.put(id, enchantments.getInt(id).orElse(0));
		return out;
	}

	/** The level of this enchantment on the item, or 0. */
	private static int levelOf(Map<String, Integer> applied, String name) {
		String wanted = letters(name.replaceAll(" [IVXL]+$", ""));
		for (var entry : applied.entrySet()) {
			String id = letters(entry.getKey());
			if (id.equals(wanted) || id.equals("ultimate" + wanted)) return entry.getValue();
		}
		return 0;
	}

	private static int roman(String name) {
		String numeral = name.substring(name.lastIndexOf(' ') + 1);
		int total = 0;
		int last = 0;
		for (int i = numeral.length() - 1; i >= 0; i--) {
			int value = switch (numeral.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				default -> 0;
			};
			if (value == 0) return 0;
			total += value < last ? -value : value;
			last = Math.max(last, value);
		}
		return total;
	}

	private static int cost(ItemStack book) {
		for (Component line : book.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			Matcher matcher = COST.matcher(line.getString().replaceAll("§.", ""));
			if (matcher.find()) return Integer.parseInt(matcher.group(1));
		}
		return -1;
	}

	// ---- Layout -----------------------------------------------------------------------

	private static void layout(ContainerScreen screen) {
		state = read(screen);
		height = Math.min(screen.height - 8, 262);
		left = (screen.width - WIDTH) / 2;
		top = (screen.height - height) / 2;
		inventoryX = left + ASIDE + 8 + (WIDTH - ASIDE - 8 - 162) / 2;
		inventoryY = top + height - 84;

		CARDS.clear();
		if (state != State.LIST && state != State.LEVELS) return;
		int from = state == State.LIST ? 0 : 9;
		List<Integer> slots = new ArrayList<>();
		if (state == State.LIST) {
			String wanted = query.toLowerCase(Locale.ROOT).trim();
			for (int i = 0; i < 15; i++) {
				int index = FIRST_BOOK + i % 5 + i / 5 * 9;
				ItemStack book = slot(screen, index);
				if (isPane(book) || !wanted.isEmpty() && !plain(book).toLowerCase(Locale.ROOT).contains(wanted)) continue;
				slots.add(index);
			}
		} else {
			for (int index = from; index < 36; index++) {
				if (slot(screen, index).is(Items.ENCHANTED_BOOK)) slots.add(index);
			}
		}
		for (int i = 0; i < slots.size() && i < 16; i++) {
			CARDS.add(new Card(slots.get(i), slot(screen, slots.get(i)),
				left + ASIDE + 8 + i % 2 * (CARD + 4), top + 26 + i / 2 * ROW));
		}
	}

	/** The item and the inventory keep the game's own slots; every other slot is put away. */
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
		at.sbbs$setImageWidth(WIDTH);
		at.sbbs$setImageHeight(height);

		int chest = screen.getMenu().getRowCount() * 9;
		for (Slot slot : screen.getMenu().slots) {
			int x = AWAY;
			int y = AWAY;
			if (slot.index >= chest) {
				int own = slot.index - chest;
				x = inventoryX + own % 9 * 18 + 1;
				y = inventoryY + own / 9 * 18 + (own >= 27 ? 4 : 0) + 1;
			} else if (slot.index == ITEM && state != State.LEVELS) {
				x = left + ASIDE / 2 - 8 + 3;
				y = top + 32;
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
		return left + ASIDE + 8;
	}

	private static int classicLeft() {
		return left + WIDTH - 52;
	}

	private static int pagesLeft() {
		return left + ASIDE + 114;
	}

	private static boolean within(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static void button(GuiGraphicsExtractor g, Font font, String label, int x, int y, int w, boolean over) {
		Theme theme = Shade.theme();
		Draw.round(g, x, y, w, 14, 7,
			over ? Fancy.surface(0xFF3A4260, 0xFF848A9C) : Fancy.surface(0xFF262C40, 0xFF9CA1B0));
		Shade.centred(g, font, Component.literal(label), x + w / 2, y + 3, theme.text());
	}

	private static String shortened(Font font, String text, int room) {
		if (font.width(text) <= room) return text;
		while (!text.isEmpty() && font.width(text + "…") > room) text = text.substring(0, text.length() - 1);
		return text + "…";
	}

	/** Draws the table in place of the chest's picture. */
	public static void background(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		paint(screen, g, mouseX, mouseY);
		SkyExtras.draw("enchant", g, left, top, WIDTH, height, mouseX, mouseY);
	}

	private static void paint(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		layout(screen);
		arrange(screen);
		Theme theme = Shade.theme();
		Font font = Minecraft.getInstance().font;
		int accent = theme.accent();

		if (Fancy.on()) {
			Fancy.window(g, left, top, WIDTH, height);
		} else {
			SbMenus.nine(g, SbMenus.SHADOW, left - 11, top - 11, WIDTH + 22, height + 22, 16, 192,
				Shade.pick(0xC0000000, 0x70000000));
			SbMenus.nine(g, SbMenus.PANEL, left, top, WIDTH, height, 8, 96, Shade.pick(0xF7111520, 0xF7B4B7C0));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, left, top, WIDTH, height, 8, 96, Draw.alpha(accent, 0.3f));
		}

		// The item and what is on it.
		SbMenus.nine(g, SbMenus.PANEL, left + 5, top + 5, ASIDE - 4, height - 10, 8, 96,
			Shade.pick(0xFF1A1F30, 0xFFA8ACB9));
		Shade.centred(g, font, Component.literal("Enchanting"), left + ASIDE / 2 + 3, top + 12, theme.text());
		int frameX = left + ASIDE / 2 - 13 + 3;
		SbMenus.quad(g, SbMenus.GLOW, frameX - 9, top + 18, 44, 44, 112, 112, Draw.alpha(accent, item.isEmpty() ? 0.15f : 0.4f));
		SbMenus.quad(g, SbMenus.TILE, frameX, top + 27, 26, 26, 72, 72, Draw.alpha(Shade.base(), Shade.layer(0.08f)));
		SbMenus.quad(g, SbMenus.EDGE, frameX, top + 27, 26, 26, 72, 72, Draw.alpha(accent, 0.8f));
		if (state == State.LEVELS) {
			g.item(item, left + ASIDE / 2 - 5, top + 32);
		}
		if (!item.isEmpty()) {
			int colour = SbMenus.nameColour(item);
			Shade.centred(g, font, Component.literal(shortened(font, plain(item), ASIDE - 12)), left + ASIDE / 2 + 3,
				top + 60, colour == 0 ? theme.text() : Shade.ink(colour));
			Map<String, Integer> applied = applied();
			Shade.text(g, font, Component.literal(applied.isEmpty() ? "No enchantments" : "On it (" + applied.size() + ")"),
				left + 11, top + 74, theme.muted());
			int fits = (height - 100) / 10;
			int row = 0;
			for (var entry : applied.entrySet()) {
				int y = top + 85 + row * 10;
				if (row == fits - 1 && applied.size() > fits) {
					Shade.text(g, font, Component.literal("+" + (applied.size() - row) + " more"), left + 11, y, theme.muted());
					break;
				}
				String name = title(entry.getKey());
				String level = String.valueOf(entry.getValue());
				Shade.text(g, font, Component.literal(shortened(font, name, ASIDE - 22 - font.width(level))), left + 11, y,
					theme.text());
				Shade.text(g, font, Component.literal(level), left + ASIDE - 5 - font.width(level), y, accent);
				row++;
			}
		}

		// The line above the cards.
		if (state == State.LIST) {
			Draw.round(g, searchLeft(), top + 7, 100, 14, 7, typing ? accent : Fancy.surface(0xFF2C3247, 0xFF71778A));
			Draw.round(g, searchLeft() + 1, top + 8, 98, 12, 6, Fancy.surface(0xFF0E1116, 0xFFC6C9D1));
			String text = query;
			while (font.width(text) > 86) text = text.substring(1);
			if (typing && System.currentTimeMillis() / 500 % 2 == 0) text += "_";
			boolean empty = query.isEmpty() && !typing;
			Shade.text(g, font, Component.literal(empty ? "Search…" : text), searchLeft() + 6, top + 10,
				empty ? theme.muted() : theme.text());
			if (!isPane(slot(screen, PAGE_UP))) {
				button(g, font, "<", pagesLeft(), top + 7, 18, within(mouseX, mouseY, pagesLeft(), top + 7, 18, 14));
			}
			if (!isPane(slot(screen, PAGE_DOWN))) {
				button(g, font, ">", pagesLeft() + 22, top + 7, 18, within(mouseX, mouseY, pagesLeft() + 22, top + 7, 18, 14));
			}
		} else if (state == State.LEVELS) {
			button(g, font, "Back", searchLeft(), top + 7, 40, within(mouseX, mouseY, searchLeft(), top + 7, 40, 14));
			Shade.text(g, font, Component.literal("Pick a level"), searchLeft() + 48, top + 10, theme.muted());
		}
		button(g, font, "Classic", classicLeft(), top + 7, 46, within(mouseX, mouseY, classicLeft(), top + 7, 46, 14));

		Map<String, Integer> applied = applied();
		int xp = Minecraft.getInstance().player == null ? 0 : Minecraft.getInstance().player.experienceLevel;
		for (Card card : CARDS) {
			boolean over = card.has(mouseX, mouseY);
			String name = plain(card.book);
			int has = levelOf(applied, name);
			boolean mine = state == State.LIST ? has > 0 : has > 0 && roman(name) == has;
			SbMenus.nine(g, SbMenus.PANEL, card.x, card.y, CARD, ROW - 1, 8, 96,
				over ? Shade.pick(0xFF2B3454, 0xFF8B91A3) : Shade.pick(0xFF1E2436, 0xFFA3A8B7));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, card.x, card.y, CARD, ROW - 1, 8, 96,
				Draw.alpha(mine ? Shade.ink(0xFF55E08A) : accent, mine ? 0.9f : over ? 0.6f : 0.1f));
			g.item(card.book, card.x + 2, card.y);
			String side = "";
			int sideColour = theme.muted();
			if (state == State.LEVELS) {
				int cost = cost(card.book);
				if (cost >= 0) {
					side = cost + " L";
					sideColour = Shade.ink(cost > xp ? 0xFFFF6666 : 0xFF66E07A);
				}
			} else if (has > 0) {
				side = String.valueOf(has);
				sideColour = Shade.ink(0xFF66E07A);
			}
			Shade.text(g, font, Component.literal(shortened(font, name, CARD - 26 - font.width(side))), card.x + 20,
				card.y + 4, theme.text());
			Shade.text(g, font, Component.literal(side), card.x + CARD - 4 - font.width(side), card.y + 4, sideColour);
		}
		String message = switch (state) {
			case EMPTY -> "Put an item in the slot";
			case INVALID -> "This item can't be enchanted";
			case LOADING -> "Loading…";
			default -> CARDS.isEmpty() ? "Nothing found on this page" : "";
		};
		if (!message.isEmpty()) {
			Shade.centred(g, font, Component.literal(message), left + ASIDE + (WIDTH - ASIDE) / 2, top + 72,
				state == State.INVALID ? Shade.ink(0xFFFF6666) : theme.muted());
		}
		if (state == State.LEVELS || state == State.LIST) {
			Shade.text(g, font, Component.literal("Your level: " + xp), left + 11, top + height - 17, theme.muted());
		}

		SbMenus.nine(g, SbMenus.PANEL, inventoryX - 5, inventoryY - 4, 172, 84, 8, 96, Shade.pick(0x60000000, 0x24000000));
		for (int i = 0; i < 36; i++) {
			int x = inventoryX + i % 9 * 18;
			int y = inventoryY + i / 9 * 18 + (i >= 27 ? 4 : 0);
			SbMenus.quad(g, SbMenus.TILE, x, y, 18, 18, 72, 72, Draw.alpha(Shade.base(), Shade.layer(0.07f)));
		}
	}

	/** "critical_strike" as it is written. */
	private static String title(String id) {
		StringBuilder out = new StringBuilder();
		for (String word : id.replaceFirst("^ultimate_(?=.)", "").split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return out.toString();
	}

	/** The description of the card under the mouse, over everything else. */
	public static void over(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (showing(screen)) SkyExtras.tooltip("enchant", g, left, top, mouseX, mouseY);
		pointed(screen, g, mouseX, mouseY, delta);
	}

	private static void pointed(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!showing(screen) || !(screen instanceof ContainerScreen chest)) return;
		if (!chest.getMenu().getCarried().isEmpty()) return;
		for (Card card : CARDS) {
			if (!card.has(mouseX, mouseY)) continue;
			g.nextStratum();
			g.setTooltipForNextFrame(Minecraft.getInstance().font, card.book, mouseX, mouseY);
		}
	}

	// ---- Input ------------------------------------------------------------------------

	private static void setTyping(boolean on) {
		if (on == typing) return;
		typing = on;
		ItemListOverlay.textInput(on);
	}

	/**
	 * One click of the player's on one slot of the game's menu. It is sent without the client
	 * guessing its outcome, as NotEnoughUpdates does: a button must not end up on the cursor.
	 */
	private static void press(ContainerScreen screen, int index) {
		Minecraft client = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		var connection = client.getConnection();
		if (connection == null || now - clickedAt < 200) return;
		var menu = screen.getMenu();
		if (!menu.getCarried().isEmpty()) return;
		clickedAt = now;
		SBBS.LOGGER.info("Enchantment table: click on slot {}", index);
		connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) index, (byte) 0,
			ContainerInput.PICKUP, Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
	}

	/** Returns whether the click was ours rather than the chest's. */
	private static boolean click(ContainerScreen screen, double mx, double my, int button) {
		if (SkyExtras.click("enchant", left, top, mx, my)) return true;
		boolean search = state == State.LIST && within(mx, my, searchLeft(), top + 7, 100, 14);
		setTyping(search);
		if (search) {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) query = "";
			return true;
		}
		if (within(mx, my, classicLeft(), top + 7, 46, 14)) {
			classic = screen;
			return true;
		}
		if (state == State.LIST) {
			if (within(mx, my, pagesLeft(), top + 7, 18, 14) && !isPane(slot(screen, PAGE_UP))) {
				press(screen, PAGE_UP);
				return true;
			}
			if (within(mx, my, pagesLeft() + 22, top + 7, 18, 14) && !isPane(slot(screen, PAGE_DOWN))) {
				press(screen, PAGE_DOWN);
				return true;
			}
		} else if (state == State.LEVELS && within(mx, my, searchLeft(), top + 7, 40, 14)) {
			press(screen, BACK);
			return true;
		}
		for (Card card : CARDS) {
			if (!card.has(mx, my)) continue;
			// The menu may have changed since the card was drawn.
			if (button == InputConstants.MOUSE_BUTTON_LEFT && ItemStack.matches(slot(screen, card.slot), card.book)) press(screen, card.slot);
			return true;
		}
		return false;
	}
}
