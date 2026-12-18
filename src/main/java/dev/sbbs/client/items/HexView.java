package dev.sbbs.client.items;

import dev.sbbs.compat.Slots;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.SBBS;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import dev.sbbs.mixin.SlotAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Hex as one panel: the item and how far it has been upgraded on the left, what the open
 * menu offers as cards with their price, the inventory underneath.
 *
 * <p>Whatever the menu holds that is not a pane becomes a card, so no page of the Hex needs its
 * slots written down here. A card stands for one slot, and clicking it clicks that slot once; a
 * costly one asks to be clicked twice.
 */
public final class HexView {

	private static final Identifier FIRST = Identifier.fromNamespaceAndPath("sbbs", "first");
	private static final int WIDTH = 368;
	private static final int ASIDE = 116;
	private static final int CARD = 122;
	private static final int ROW = 17;
	private static final int AWAY = -10000;
	/** From this many coins a purchase has to be clicked twice. */
	private static final double COSTLY = 1_000_000;

	private static final Pattern COINS = Pattern.compile("([0-9][0-9,.]*)\\s*Coins");
	private static final Pattern LEVELS = Pattern.compile("(\\d+) Exp Levels?");

	private record Card(int slot, ItemStack stack, int x, int y) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + CARD && my >= y && my < y + ROW - 1;
		}
	}

	/** A button that turns or leaves the menu, drawn in the header. */
	private record Nav(int slot, String label) {
	}

	private static final List<Card> CARDS = new ArrayList<>();
	private static final List<Nav> NAVS = new ArrayList<>();
	private static final Map<Slot, int[]> HOMES = new HashMap<>();

	private static Screen shown;
	private static Screen classic;
	private static Screen arranged;
	private static int imageWidth;
	private static int imageHeight;
	private static ItemStack item = ItemStack.EMPTY;
	private static int itemSlot = -1;
	private static long lastMillis;
	private static long clickedAt;
	private static int armedSlot = -1;
	private static long armedAt;
	private static String query = "";
	private static boolean typing;
	private static int scroll;
	private static int maxScroll;
	private static int left, top, height, inventoryX, inventoryY, viewBottom;

	private HexView() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen chest)) return;
			setTyping(false);
			scroll = 0;
			armedSlot = -1;
			ScreenEvents.remove(screen).register(s -> setTyping(false));
			ScreenMouseEvents.allowMouseClick(screen).addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
			ScreenMouseEvents.allowMouseClick(screen).register(FIRST, (s, event) ->
				!showing(s) || !click(chest, event.x(), event.y(), event.button()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
				if (!showing(s)) return true;
				scroll = Math.clamp(scroll - (int) Math.signum(sy), 0, maxScroll);
				return false;
			});
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (!showing(s) || !typing) return true;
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
				if (query.length() < 24) query += new String(Character.toChars(event.codepoint()));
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

	private static String id(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	private static String plain(ItemStack stack) {
		return stack.getHoverName().getString().replaceAll("§.", "").trim();
	}

	private static ItemStack slot(ContainerScreen screen, int index) {
		return screen.getMenu().getSlot(index).getItem();
	}

	private static boolean isHex(ContainerScreen screen) {
		String title = title(screen);
		var menu = screen.getMenu();
		if (menu.getRowCount() != 6) return false;
		if (title.startsWith("The Hex") || title.startsWith("Bottles of Enchanting")) return true;
		// The Hex's own enchanting page has the title of the table's, and bottles at its foot.
		return title.startsWith("Enchant Item") && menu.getSlot(50).getItem().is(Items.EXPERIENCE_BOTTLE);
	}

	/** Whether this screen is shown as the Hex; asked each frame before anything of it is drawn. */
	public static boolean takes(ContainerScreen screen) {
		boolean wanted = ConfigManager.get().layouts.all && ConfigManager.get().layouts.hex && classic != screen
			&& (arranged == screen || isHex(screen) && SafariLocation.inSkyBlock());
		if (wanted) {
			shown = screen;
			return true;
		}
		shown = null;
		if (arranged == screen) restore(screen);
		return false;
	}

	// ---- Reading the menu -------------------------------------------------------------

	private static String navLabel(ItemStack stack) {
		String name = plain(stack).toLowerCase(Locale.ROOT);
		if (name.startsWith("go back") || name.equals("back")) return "Back";
		if (name.equals("close")) return "Close";
		if (name.startsWith("previous page")) return "<";
		if (name.startsWith("next page")) return ">";
		return null;
	}

	private static void read(ContainerScreen screen) {
		// Turning a page opens a new window, which keeps the item; a Hex opened anew does not.
		long now = System.currentTimeMillis();
		if (now - lastMillis > 500) {
			item = ItemStack.EMPTY;
			query = "";
		}
		lastMillis = now;

		int at = title(screen).equals("The Hex") ? 22 : 19;
		ItemStack placed = slot(screen, at);
		itemSlot = !placed.isEmpty() && (id(placed).endsWith("glass_pane") || navLabel(placed) != null) ? -1 : at;
		if (itemSlot >= 0) {
			boolean thing = !placed.isEmpty() && !placed.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
				.copyTag().getString("id").orElse("").isEmpty();
			if (thing) item = placed.copy();
			else if (at == 22) item = ItemStack.EMPTY;
			// A button where the item would be is a button.
			if (!placed.isEmpty() && !thing) itemSlot = -1;
		}
	}

	private static String lore(ItemStack stack) {
		StringBuilder out = new StringBuilder();
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			out.append(line.getString().replaceAll("§.", "")).append('\n');
		}
		return out.toString();
	}

	/** The coins a click would cost, as far as the description says, or 0. */
	private static double coins(ItemStack stack) {
		String lore = lore(stack);
		int from = Math.max(lore.indexOf("Price"), lore.indexOf("Cost"));
		if (from < 0) return 0;
		Matcher matcher = COINS.matcher(lore).region(from, lore.length());
		if (!matcher.find()) return 0;
		try {
			return Double.parseDouble(matcher.group(1).replace(",", ""));
		} catch (NumberFormatException odd) {
			return 0;
		}
	}

	private static String shortNumber(double value) {
		if (value >= 1_000_000_000) return String.format(Locale.ROOT, "%.1fB", value / 1_000_000_000);
		if (value >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", value / 1_000_000);
		if (value >= 1_000) return String.format(Locale.ROOT, "%.0fk", value / 1_000);
		return String.format(Locale.ROOT, "%.0f", value);
	}

	/** What has been done to the item, from what it carries. */
	private static List<String[]> upgrades() {
		List<String[]> out = new ArrayList<>();
		CompoundTag data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		String reforge = data.getString("modifier").orElse("");
		out.add(new String[] {"Reforge", reforge.isEmpty() ? "-" : words(reforge)});
		out.add(new String[] {"Stars", String.valueOf(data.getInt("upgrade_level").orElse(0))});
		out.add(new String[] {"Potato books", data.getInt("hot_potato_count").orElse(0) + "/15"});
		out.add(new String[] {"Recomb", data.getInt("rarity_upgrades").orElse(0) > 0 ? "yes" : "-"});
		CompoundTag enchantments = data.getCompound("enchantments").orElse(null);
		out.add(new String[] {"Enchants", String.valueOf(enchantments == null ? 0 : enchantments.size())});
		if (data.getInt("art_of_war_count").orElse(0) > 0) out.add(new String[] {"Art of War", "yes"});
		return out;
	}

	private static String words(String id) {
		StringBuilder out = new StringBuilder();
		for (String word : id.split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase(Locale.ROOT));
		}
		return out.toString();
	}

	// ---- Layout -----------------------------------------------------------------------

	private static void layout(ContainerScreen screen) {
		read(screen);
		height = Math.min(screen.height - 8, 262);
		left = (screen.width - WIDTH) / 2;
		top = (screen.height - height) / 2;
		inventoryX = left + ASIDE + (WIDTH - ASIDE - 162) / 2;
		inventoryY = top + height - 84;
		viewBottom = inventoryY - 6;

		List<Integer> offered = new ArrayList<>();
		NAVS.clear();
		String wanted = query.toLowerCase(Locale.ROOT).trim();
		int chest = screen.getMenu().getRowCount() * 9;
		for (int i = 0; i < chest; i++) {
			if (i == itemSlot) continue;
			ItemStack stack = slot(screen, i);
			if (stack.isEmpty() || id(stack).endsWith("glass_pane") || plain(stack).isEmpty()) continue;
			String nav = navLabel(stack);
			if (nav != null) NAVS.add(new Nav(i, nav));
			else if (wanted.isEmpty() || plain(stack).toLowerCase(Locale.ROOT).contains(wanted)) offered.add(i);
		}
		int rows = Math.max(1, (viewBottom - top - 26) / ROW);
		maxScroll = Math.max(0, (offered.size() + 1) / 2 - rows);
		scroll = Math.clamp(scroll, 0, maxScroll);
		CARDS.clear();
		for (int i = scroll * 2; i < offered.size() && i < (scroll + rows) * 2; i++) {
			int place = i - scroll * 2;
			CARDS.add(new Card(offered.get(i), slot(screen, offered.get(i)),
				left + ASIDE + 2 + place % 2 * (CARD + 3), top + 26 + place / 2 * ROW));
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
			} else if (slot.index == itemSlot) {
				x = left + ASIDE / 2 - 8;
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
		return left + ASIDE + 2;
	}

	private static int classicLeft() {
		return left + WIDTH - 52;
	}

	private static int navLeft(int number) {
		int x = searchLeft() + 94;
		for (int i = 0; i < number; i++) x += navWidth(i) + 3;
		return x;
	}

	private static int navWidth(int number) {
		return NAVS.get(number).label.length() > 1 ? 34 : 16;
	}

	private static boolean within(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static void button(GuiGraphicsExtractor g, Font font, String label, int x, int y, int w, boolean over) {
		Draw.round(g, x, y, w, 14, 7,
			over ? Fancy.surface(0xFF3A4260, 0xFF848A9C) : Fancy.surface(0xFF262C40, 0xFF9CA1B0));
		Shade.centred(g, font, Component.literal(label), x + w / 2, y + 3, Shade.theme().text());
	}

	private static String shortened(Font font, String text, int room) {
		if (font.width(text) <= room) return text;
		while (!text.isEmpty() && font.width(text + "…") > room) text = text.substring(0, text.length() - 1);
		return text + "…";
	}

	/** Draws the Hex in place of the chest's picture. */
	public static void background(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		paint(screen, g, mouseX, mouseY);
		SkyExtras.draw("hex", g, left, top, WIDTH, height, mouseX, mouseY);
	}

	private static void paint(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		layout(screen);
		arrange(screen);
		Theme theme = Shade.theme();
		Font font = Minecraft.getInstance().font;
		int accent = theme.accent();
		// The Hex is purple.
		int magic = Shade.ink(0xFFB77BFF);

		if (Fancy.on()) {
			Fancy.window(g, left, top, WIDTH, height);
		} else {
			SbMenus.nine(g, SbMenus.SHADOW, left - 11, top - 11, WIDTH + 22, height + 22, 16, 192,
				Shade.pick(0xC0000000, 0x70000000));
			SbMenus.nine(g, SbMenus.PANEL, left, top, WIDTH, height, 8, 96, Shade.pick(0xF7111520, 0xF7B4B7C0));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, left, top, WIDTH, height, 8, 96, Draw.alpha(magic, 0.45f));
		}

		SbMenus.nine(g, SbMenus.PANEL, left + 5, top + 5, ASIDE - 9, height - 10, 8, 96,
			Shade.pick(0xFF1A1F30, 0xFFA8ACB9));
		int middle = left + ASIDE / 2;
		Shade.centred(g, font, Component.literal("The Hex"), middle, top + 12, magic);
		SbMenus.quad(g, SbMenus.GLOW, middle - 22, top + 18, 44, 44, 112, 112, Draw.alpha(magic, item.isEmpty() ? 0.2f : 0.5f));
		SbMenus.quad(g, SbMenus.TILE, middle - 13, top + 27, 26, 26, 72, 72, Draw.alpha(Shade.base(), Shade.layer(0.08f)));
		SbMenus.quad(g, SbMenus.EDGE, middle - 13, top + 27, 26, 26, 72, 72, Draw.alpha(magic, 0.9f));
		// Where the menu no longer holds the item, a picture of it.
		if (itemSlot < 0 && !item.isEmpty()) g.item(item, middle - 8, top + 32);
		if (item.isEmpty()) {
			Shade.centred(g, font, Component.literal("Shift-click an"), middle, top + 64, theme.muted());
			Shade.centred(g, font, Component.literal("item to begin"), middle, top + 75, theme.muted());
		} else {
			int colour = SbMenus.nameColour(item);
			Shade.centred(g, font, Component.literal(shortened(font, plain(item), ASIDE - 18)), middle, top + 60,
				colour == 0 ? theme.text() : Shade.ink(colour));
			int y = top + 76;
			for (String[] line : upgrades()) {
				Shade.text(g, font, Component.literal(line[0]), left + 11, y, theme.muted());
				String value = shortened(font, line[1], ASIDE - 24 - font.width(line[0]));
				Shade.text(g, font, Component.literal(value), left + ASIDE - 9 - font.width(value), y,
					value.equals("-") || value.startsWith("0") ? theme.muted() : theme.text());
				y += 11;
			}
		}
		Shade.text(g, font, Component.literal("Your level: "
			+ (Minecraft.getInstance().player == null ? 0 : Minecraft.getInstance().player.experienceLevel)),
			left + 11, top + height - 17, theme.muted());

		// The header: search, the menu's own buttons, and the way back to the game's look.
		Draw.round(g, searchLeft(), top + 7, 90, 14, 7, typing ? accent : Fancy.surface(0xFF2C3247, 0xFF71778A));
		Draw.round(g, searchLeft() + 1, top + 8, 88, 12, 6, Fancy.surface(0xFF0E1116, 0xFFC6C9D1));
		String text = query;
		while (font.width(text) > 76) text = text.substring(1);
		if (typing && System.currentTimeMillis() / 500 % 2 == 0) text += "_";
		boolean empty = query.isEmpty() && !typing;
		Shade.text(g, font, Component.literal(empty ? "Search…" : text), searchLeft() + 6, top + 10,
			empty ? theme.muted() : theme.text());
		for (int i = 0; i < NAVS.size(); i++) {
			button(g, font, NAVS.get(i).label, navLeft(i), top + 7, navWidth(i),
				within(mouseX, mouseY, navLeft(i), top + 7, navWidth(i), 14));
		}
		button(g, font, "Classic", classicLeft(), top + 7, 46, within(mouseX, mouseY, classicLeft(), top + 7, 46, 14));

		for (Card card : CARDS) {
			boolean over = card.has(mouseX, mouseY);
			boolean armed = card.slot == armedSlot && System.currentTimeMillis() - armedAt < 5000;
			SbMenus.nine(g, SbMenus.PANEL, card.x, card.y, CARD, ROW - 1, 8, 96,
				over ? Shade.pick(0xFF2B3454, 0xFF8B91A3) : Shade.pick(0xFF1E2436, 0xFFA3A8B7));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, card.x, card.y, CARD, ROW - 1, 8, 96,
				Draw.alpha(armed ? Shade.ink(0xFFFFAA33) : magic, armed ? 1f : over ? 0.7f : 0.14f));
			g.item(card.stack, card.x + 2, card.y);
			String side = "";
			int sideColour = theme.muted();
			double coins = coins(card.stack);
			Matcher levels = LEVELS.matcher(lore(card.stack));
			if (coins > 0) {
				side = shortNumber(coins);
				sideColour = Shade.ink(coins >= COSTLY ? 0xFFFFAA33 : 0xFFFFDD66);
			} else if (levels.find()) {
				side = levels.group(1) + " L";
				sideColour = Shade.ink(0xFF66E07A);
			}
			int name = SbMenus.nameColour(card.stack);
			Shade.text(g, font, Component.literal(armed ? "Click again"
					: shortened(font, plain(card.stack), CARD - 26 - font.width(side))), card.x + 20, card.y + 4,
				armed ? Shade.ink(0xFFFFAA33) : name == 0 ? theme.text() : Shade.ink(name));
			Shade.text(g, font, Component.literal(side), card.x + CARD - 4 - font.width(side), card.y + 4, sideColour);
		}
		if (CARDS.isEmpty()) {
			Shade.centred(g, font, Component.literal(query.isBlank() ? "Loading…" : "Nothing found"),
				left + ASIDE + (WIDTH - ASIDE) / 2, top + 72, theme.muted());
		}
		if (maxScroll > 0) {
			Shade.centred(g, font, Component.literal((scroll > 0 ? "▲ " : "") + "scroll" + (scroll < maxScroll ? " ▼" : "")),
				left + WIDTH - 40, inventoryY + 4, theme.muted());
		}

		SbMenus.nine(g, SbMenus.PANEL, inventoryX - 5, inventoryY - 4, 172, 84, 8, 96, Shade.pick(0x60000000, 0x24000000));
		for (int i = 0; i < 36; i++) {
			int x = inventoryX + i % 9 * 18;
			int y = inventoryY + i / 9 * 18 + (i >= 27 ? 4 : 0);
			SbMenus.quad(g, SbMenus.TILE, x, y, 18, 18, 72, 72, Draw.alpha(Shade.base(), Shade.layer(0.07f)));
		}
	}

	/** The description of the card under the mouse, over everything else. */
	public static void over(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (showing(screen)) SkyExtras.tooltip("hex", g, left, top, mouseX, mouseY);
		pointed(screen, g, mouseX, mouseY, delta);
	}

	private static void pointed(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!showing(screen) || !(screen instanceof ContainerScreen chest)) return;
		if (!chest.getMenu().getCarried().isEmpty()) return;
		for (Card card : CARDS) {
			if (!card.has(mouseX, mouseY)) continue;
			g.nextStratum();
			g.setTooltipForNextFrame(Minecraft.getInstance().font, card.stack, mouseX, mouseY);
		}
	}

	// ---- Input ------------------------------------------------------------------------

	private static void setTyping(boolean on) {
		if (on == typing) return;
		typing = on;
		ItemListOverlay.textInput(on);
	}

	/**
	 * One click of the player's on one slot of the game's menu, sent without the client guessing
	 * its outcome: a button must not end up on the cursor.
	 */
	private static void press(ContainerScreen screen, int index) {
		Minecraft client = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		var connection = client.getConnection();
		if (connection == null || now - clickedAt < 200) return;
		var menu = screen.getMenu();
		if (!menu.getCarried().isEmpty()) return;
		clickedAt = now;
		SBBS.LOGGER.info("Hex: click on slot {}", index);
		connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) index, (byte) 0,
			ContainerInput.PICKUP, Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
	}

	/** Returns whether the click was ours rather than the chest's. */
	private static boolean click(ContainerScreen screen, double mx, double my, int button) {
		if (SkyExtras.click("hex", left, top, mx, my)) return true;
		boolean search = within(mx, my, searchLeft(), top + 7, 90, 14);
		setTyping(search);
		if (search) {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) query = "";
			return true;
		}
		if (within(mx, my, classicLeft(), top + 7, 46, 14)) {
			classic = screen;
			return true;
		}
		for (int i = 0; i < NAVS.size(); i++) {
			if (!within(mx, my, navLeft(i), top + 7, navWidth(i), 14)) continue;
			press(screen, NAVS.get(i).slot);
			return true;
		}
		for (Card card : CARDS) {
			if (!card.has(mx, my)) continue;
			// The menu may have changed since the card was drawn.
			if (button != InputConstants.MOUSE_BUTTON_LEFT || !ItemStack.matches(slot(screen, card.slot), card.stack)) {
				return true;
			}
			long now = System.currentTimeMillis();
			if (coins(card.stack) >= COSTLY) {
				boolean again = armedSlot == card.slot && now - armedAt < 5000 && now - armedAt > 300;
				if (!again) {
					armedSlot = card.slot;
					armedAt = now;
					return true;
				}
			}
			armedSlot = -1;
			press(screen, card.slot);
			return true;
		}
		return false;
	}
}
