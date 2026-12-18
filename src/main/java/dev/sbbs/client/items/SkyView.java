package dev.sbbs.client.items;

import dev.sbbs.compat.Portrait;
import dev.sbbs.compat.Slots;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.SBBS;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.SbbsConfig;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.mixin.ContainerScreenAccessor;
import dev.sbbs.mixin.SlotAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The SkyBlock Menu laid out anew: you on the left with your armour, the menu's entries as named
 * cards, your SkyBlock level and the small buttons along the bottom. Your Skills too: a card for
 * each skill, with its level and how far the next one is; and a skill's own page, its levels along the same winding path as the game's.
 *
 * <p>Nothing is done for the player: each card stands for one slot of the game's menu, and one
 * click on it is one click on that slot.
 */
public final class SkyView {

	private static final Identifier FIRST = Identifier.fromNamespaceAndPath("sbbs", "first");
	static final int WIDTH = 344;
	private static final int ASIDE = 118;
	private static final int CARD = 103;
	private static final int CARD_HEIGHT = 22;
	private static final int STEP = 24;
	private static final int SMALL = 22;
	private static final int AWAY = -10000;
	private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
		EquipmentSlot.FEET};

	private static final Pattern SKILL = Pattern.compile(
		"(Combat|Farming|Fishing|Mining|Foraging|Enchanting|Alchemy|Carpentry|Runecrafting|Social|Taming|Hunting|Dungeoneering)( (\\d+|[IVXL]+))?");
	private static final Pattern PERCENT = Pattern.compile("Progress to [^:]*: ?([\\d.]+)%");
	private static final int SKILL_CARD = 162;
	private static final int SKILL_STEP = 28;
	/** The width of a page's arrow in the top corners. */
	private static final int ARROW = 66;
	private static final Pattern RANGE = Pattern.compile("(\\d+|[IVXL]+) ?- ?(\\d+|[IVXL]+)");
	private static final Pattern STEP_NAME = Pattern.compile(".+ Level (\\d+|[IVXL]+)");
	private static final Pattern REACHED = Pattern.compile("Progress[^:]*: ?([\\d.]+)%");
	/** A level's tile, and the distance from one place of the path to the next. */
	private static final int TILE_SIDE = 30;
	private static final int TILE_STEP = 36;

	private static final Pattern LEVEL = Pattern.compile("Level: \\[(\\d+)]");
	private static final Pattern PROGRESS = Pattern.compile("(\\d+)/100 ?XP|Progress[^0-9]*(\\d+)/100");

	/** A place on the panel that stands for one slot of the game's menu. */
	private record Button(int slot, ItemStack stack, int x, int y, int w, int h, SkyLayouts.Entry extra) {
		Button(int slot, ItemStack stack, int x, int y, int w, int h) {
			this(slot, stack, x, y, w, h, null);
		}

		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private static final List<Button> CARDS = new ArrayList<>();
	private static final List<Button> SMALLS = new ArrayList<>();
	/** The buttons the player added in the layout editor. */
	private static final List<Button> EXTRAS = new ArrayList<>();
	private static final Map<Slot, int[]> HOMES = new HashMap<>();

	private static Screen shown;
	private static Screen classic;
	private static Screen arranged;
	private static int imageWidth;
	private static int imageHeight;
	private static Button profile;
	private static Button level;
	/** The arrows to the other pages of levels, when there are any. */
	private static Button previous;
	private static Button next;
	private static long clickedAt;
	private static int left, top, height, body;
	/** Where the player's panel stands, and whether it was put away. */
	private static int px, py, pw, ph;
	private static boolean noPlayer;
	/** Whether the menu on screen is Your Skills rather than the SkyBlock Menu. */
	private static boolean skills;
	/** Whether it is one skill's page of levels. */
	private static boolean levels;

	private SkyView() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen chest)) return;
			ScreenMouseEvents.allowMouseClick(screen).addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
			ScreenMouseEvents.allowMouseClick(screen).register(FIRST, (s, event) ->
				!showing(s) || !click(chest, event.x(), event.y(), event.button()));
		});
	}

	public static boolean showing(Object screen) {
		return shown == screen;
	}

	private static boolean isMenu(ContainerScreen screen) {
		String title = screen.getTitle().getString().replaceAll("§.", "").trim();
		boolean list = title.equals("Your Skills");
		boolean page = !list && title.endsWith(" Skill");
		if (!list && !page && !title.equals("SkyBlock Menu")) return false;
		var menu = screen.getMenu();
		if (menu.getRowCount() != 6) return false;
		// Until the contents arrive there is nothing to lay out.
		for (int i = 0; i < 54; i++) {
			String name = plain(menu.getSlot(i).getItem());
			if (list ? SKILL.matcher(name).matches() : page ? STEP_NAME.matcher(name).matches() : name.contains("SkyBlock")) {
				skills = list;
				levels = page;
				return true;
			}
		}
		return false;
	}

	/** Whether this screen is laid out here; asked each frame before anything of it is drawn. */
	public static boolean takes(ContainerScreen screen) {
		SbbsConfig.LayoutsConfig layouts = ConfigManager.get().layouts;
		boolean wanted = layouts.all && classic != screen && isMenu(screen)
			&& (skills || levels ? layouts.skills : layouts.skyblockMenu)
			&& (arranged == screen || SafariLocation.inSkyBlock());
		if (wanted) {
			shown = screen;
			return true;
		}
		shown = null;
		if (arranged == screen) restore(screen);
		return false;
	}

	static String plain(ItemStack stack) {
		return stack.isEmpty() ? "" : stack.getHoverName().getString().replaceAll("§.", "").trim();
	}

	// ---- Layout -----------------------------------------------------------------------

	private static void layout(ContainerScreen screen) {
		EXTRAS.clear();
		noPlayer = false;
		previous = null;
		next = null;
		if (skills) {
			layoutSkills(screen);
			return;
		}
		if (levels) {
			layoutLevels(screen);
			return;
		}
		var menu = screen.getMenu();
		List<Integer> entries = new ArrayList<>();
		List<Integer> small = new ArrayList<>();
		int profileSlot = -1;
		int levelSlot = -1;
		for (int i = 0; i < 54; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty() || SbMenus.blank(stack) || plain(stack).isEmpty()) continue;
			String name = plain(stack);
			if (name.contains("SkyBlock Profile")) profileSlot = i;
			else if (name.contains("SkyBlock Leveling")) levelSlot = i;
			else if (i >= 45) small.add(i);
			else entries.add(i);
		}
		body = Math.max(6, (entries.size() + 1) / 2) * STEP - 2;
		height = 28 + body + 6 + SMALL + 8;
		left = (screen.width - WIDTH) / 2;
		top = (screen.height - height) / 2;

		CARDS.clear();
		for (int i = 0; i < entries.size(); i++) {
			int index = entries.get(i);
			CARDS.add(new Button(index, menu.getSlot(index).getItem(), left + ASIDE + 14 + i % 2 * (CARD + 4),
				top + 28 + i / 2 * STEP, CARD, CARD_HEIGHT));
		}
		int bottom = top + 28 + body + 6;
		SMALLS.clear();
		int from = left + WIDTH - 8 - small.size() * (SMALL + 2) + 2;
		for (int i = 0; i < small.size(); i++) {
			int index = small.get(i);
			SMALLS.add(new Button(index, menu.getSlot(index).getItem(), from + i * (SMALL + 2), bottom, SMALL, SMALL));
		}
		profile = profileSlot < 0 ? null
			: new Button(profileSlot, menu.getSlot(profileSlot).getItem(), left + 8, top + 28, ASIDE, body - 26);
		level = levelSlot < 0 ? null
			: new Button(levelSlot, menu.getSlot(levelSlot).getItem(), left + 8, bottom, from - left - 14, SMALL);
		customise(screen);
	}

	/** Applies what the player arranged in the layout editor, and notes the automatic places for it. */
	private static void customise(ContainerScreen screen) {
		var menu = screen.getMenu();
		px = left + 8;
		py = top + 28;
		pw = ASIDE;
		ph = body - 26;
		SkyLayouts.Menu saved = SkyLayouts.menu(skills ? "skills" : "skyblock");
		boolean changed = saved.height != height;
		saved.height = height;
		for (Button b : CARDS) changed |= note(saved, b, "card");
		for (Button b : SMALLS) changed |= note(saved, b, "small");
		if (profile != null) changed |= note(saved, profile, "profile");
		if (level != null) changed |= note(saved, level, "level");
		if (changed) SkyLayouts.save();
		if (saved.entries.isEmpty()) return;

		CARDS.replaceAll(b -> arranged(saved, b));
		CARDS.removeIf(b -> b == null);
		SMALLS.replaceAll(b -> arranged(saved, b));
		SMALLS.removeIf(b -> b == null);
		boolean hadProfile = profile != null;
		profile = profile == null ? null : arranged(saved, profile);
		if (hadProfile && profile == null) noPlayer = true;
		if (profile != null) {
			px = profile.x;
			py = profile.y;
			pw = profile.w;
			ph = profile.h;
		}
		level = level == null ? null : arranged(saved, level);

		for (var entry : saved.entries.entrySet()) {
			SkyLayouts.Entry e = entry.getValue();
			if (!e.custom) continue;
			int slot = -1;
			ItemStack stack = ItemStack.EMPTY;
			if ("slot".equals(e.action) && e.target != null && !e.target.isEmpty()) {
				for (int i = 0; i < 54; i++) {
					ItemStack candidate = menu.getSlot(i).getItem();
					if (!candidate.isEmpty() && SkyLayouts.nameKey(plain(candidate)).equals(e.target)) {
						slot = i;
						stack = candidate;
						break;
					}
				}
			}
			EXTRAS.add(new Button(slot, stack, left + e.x, top + e.y, e.w, e.h, e));
		}
	}

	private static String keyOf(Button b) {
		String name = SkyLayouts.nameKey(plain(b.stack));
		return name.isEmpty() ? "slot " + b.slot : name;
	}

	/** Notes a button's automatic place; returns whether that differs from what was noted before. */
	private static boolean note(SkyLayouts.Menu saved, Button b, String kind) {
		SkyLayouts.Seen seen = new SkyLayouts.Seen();
		seen.name = plain(b.stack);
		seen.kind = kind;
		seen.icon = BuiltInRegistries.ITEM.getKey(b.stack.getItem()).toString();
		seen.x = b.x - left;
		seen.y = b.y - top;
		seen.w = b.w;
		seen.h = b.h;
		return !seen.same(saved.seen.put(keyOf(b), seen));
	}

	/** The button in the place the player gave it, or nothing if it was put away. */
	private static Button arranged(SkyLayouts.Menu saved, Button b) {
		SkyLayouts.Entry e = saved.entries.get(keyOf(b));
		if (e == null) return b;
		if (e.hidden) return null;
		return new Button(b.slot, b.stack, left + e.x, top + e.y, e.w, e.h);
	}

	/** A tile with an icon and, if there is room, a name; the layout editor draws with it too. */
	static void face(GuiGraphicsExtractor g, Font font, Theme theme, int x, int y, int w, int h, ItemStack icon,
					 String label, boolean over, int colour) {
		tile(g, x, y, w, h, over, colour);
		boolean wide = w >= 50 && !label.isEmpty();
		if (!icon.isEmpty()) g.item(icon, wide ? x + 4 : x + (w - 16) / 2, y + (h - 16) / 2);
		if (!wide) return;
		int from = icon.isEmpty() ? 6 : 25;
		Shade.text(g, font, Component.literal(shortened(font, label, w - from - 5)), x + from, y + (h - 8) / 2, theme.text());
	}

	/** A button the player added. */
	private static void extra(GuiGraphicsExtractor g, Font font, Theme theme, Button button, boolean over) {
		SkyLayouts.Entry e = button.extra();
		ItemStack icon = SkyLayouts.icon(e.icon);
		if (icon.isEmpty()) icon = button.stack;
		int name = button.stack.isEmpty() ? 0 : SbMenus.nameColour(button.stack);
		String label = e.label == null ? "" : e.label;
		face(g, font, theme, button.x, button.y, button.w, button.h, icon, label, over,
			name == 0 ? theme.accent() : Shade.ink(name));
	}

	/** The skills as cards, two by two; whatever else the menu holds goes along the bottom. */
	private static void layoutSkills(ContainerScreen screen) {
		var menu = screen.getMenu();
		List<Integer> entries = new ArrayList<>();
		List<Integer> small = new ArrayList<>();
		for (int i = 0; i < 54; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty() || SbMenus.blank(stack) || plain(stack).isEmpty()) continue;
			if (SKILL.matcher(plain(stack)).matches()) entries.add(i);
			else small.add(i);
		}
		body = (entries.size() + 1) / 2 * SKILL_STEP - 2;
		height = 28 + body + 6 + SMALL + 8;
		left = (screen.width - WIDTH) / 2;
		top = (screen.height - height) / 2;
		profile = null;
		level = null;

		CARDS.clear();
		for (int i = 0; i < entries.size(); i++) {
			int index = entries.get(i);
			CARDS.add(new Button(index, menu.getSlot(index).getItem(), left + 8 + i % 2 * (SKILL_CARD + 4),
				top + 28 + i / 2 * SKILL_STEP, SKILL_CARD, SKILL_STEP - 2));
		}
		SMALLS.clear();
		int from = left + (WIDTH - small.size() * (SMALL + 2) + 2) / 2;
		for (int i = 0; i < small.size(); i++) {
			int index = small.get(i);
			SMALLS.add(new Button(index, menu.getSlot(index).getItem(), from + i * (SMALL + 2), top + 28 + body + 6,
				SMALL, SMALL));
		}
		customise(screen);
	}

	/** A skill's name and level, how far the next level is, and a bar that shows it. */
	private static void skill(GuiGraphicsExtractor g, Font font, Theme theme, Button card, boolean over) {
		boolean max = false;
		float percent = -1;
		for (Component line : card.stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			String text = line.getString().replaceAll("§.", "");
			if (text.contains("Max Skill level")) max = true;
			Matcher matcher = PERCENT.matcher(text);
			if (matcher.find()) percent = Float.parseFloat(matcher.group(1));
		}
		int gold = Shade.ink(0xFFFFCC33);
		int colour = max ? gold : theme.accent();
		tile(g, card.x, card.y, card.w, card.h, over, colour);
		g.item(card.stack.copyWithCount(1), card.x + 5, card.y + 5);
		Shade.text(g, font, Component.literal(plain(card.stack)), card.x + 27, card.y + 5, theme.text());
		String side = max ? "MAX" : percent < 0 ? "" : Math.round(percent * 10) / 10f + "%";
		Shade.text(g, font, Component.literal(side), card.x + card.w - 8 - font.width(side), card.y + 5,
			max ? gold : theme.muted());
		int wide = card.w - 35;
		Draw.round(g, card.x + 27, card.y + 17, wide, 4, 2, Draw.alpha(Shade.base(), Shade.layer(0.18f)));
		int full = max ? wide : Math.round(wide * Math.clamp(percent, 0f, 100f) / 100f);
		if (full >= 4) Draw.round(g, card.x + 27, card.y + 17, full, 4, 2, colour);
	}

	/**
	 * A skill's page: each level stays at its place in the game's menu, so the path winds as it
	 * does there, with the skill itself at its start. The buttons go underneath.
	 */
	private static void layoutLevels(ContainerScreen screen) {
		var menu = screen.getMenu();
		TreeMap<Integer, Integer> steps = new TreeMap<>();
		List<Integer> small = new ArrayList<>();
		int about = -1;
		String skill = screen.getTitle().getString().replaceAll("§.", "").trim().replaceFirst(" Skill$", "");
		for (int i = 0; i < 54; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty() || SbMenus.blank(stack) || plain(stack).isEmpty()) continue;
			String name = plain(stack);
			if (STEP_NAME.matcher(name).matches()) steps.put(number(name), i);
			else if (about < 0 && i < 45 && name.startsWith(skill)) about = i;
			else if (!isArrow(stack)) small.add(i);
		}
		List<Integer> path = new ArrayList<>(steps.values());
		if (about >= 0) path.addFirst(about);
		int first = 5;
		int last = 0;
		for (int index : path) {
			first = Math.min(first, index / 9);
			last = Math.max(last, index / 9);
		}
		body = Math.max(1, last - first + 1) * TILE_STEP - (TILE_STEP - TILE_SIDE);
		height = 30 + body + 8 + SMALL + 8;
		left = (screen.width - WIDTH) / 2;
		top = (screen.height - height) / 2;
		level = null;
		profile = null;

		CARDS.clear();
		int origin = left + (WIDTH - 9 * TILE_STEP + TILE_STEP - TILE_SIDE) / 2;
		for (int index : path) {
			Button tile = new Button(index, menu.getSlot(index).getItem(), origin + index % 9 * TILE_STEP,
				top + 30 + (index / 9 - first) * TILE_STEP, TILE_SIDE, TILE_SIDE);
			// The first of the path is the skill itself.
			if (index == about) profile = tile;
			else CARDS.add(tile);
		}
		SMALLS.clear();
		int from = left + (WIDTH - small.size() * (SMALL + 2) + 2) / 2;
		for (int i = 0; i < small.size(); i++) {
			int index = small.get(i);
			SMALLS.add(new Button(index, menu.getSlot(index).getItem(), from + i * (SMALL + 2), top + 30 + body + 8,
				SMALL, SMALL));
		}
		int lowest = steps.isEmpty() ? 1 : steps.firstKey();
		for (int i = 0; i < 54; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (!isArrow(stack)) continue;
			// Back if it says so, leads to lower levels, or sits on the left when it says neither.
			Matcher range = RANGE.matcher(plain(stack));
			boolean back = plain(stack).contains("Previous")
				|| (range.find() ? number(range.group(1)) < lowest : !plain(stack).contains("Next") && i % 9 < 4);
			if (back) previous = new Button(i, stack, left + 7, top + 5, ARROW, 18);
			else next = new Button(i, stack, left + WIDTH - 7 - ARROW, top + 5, ARROW, 18);
		}
	}

	/** An arrow to another page; the one that leaves the menu is a button like the others. */
	private static boolean isArrow(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() == Items.ARROW && !plain(stack).equals("Go Back");
	}

	/** Classic sits in the top right corner, or the bottom one when an arrow is up there. */
	private static int classicTop() {
		return next == null ? top + 7 : top + height - 26;
	}

	/** A page's arrow: filled in the accent and softly beating, so that it is not missed. */
	private static void arrow(GuiGraphicsExtractor g, Font font, Theme theme, Button button, boolean back,
		int mouseX, int mouseY) {
		boolean over = button.has(mouseX, mouseY);
		int accent = theme.accent();
		float beat = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() % 1600 / 1600.0 * Math.PI * 2));
		SbMenus.quad(g, SbMenus.GLOW, button.x - 6, button.y - 6, button.w + 12, button.h + 12, 112, 112,
			Draw.alpha(accent, over ? 0.75f : 0.25f + 0.25f * beat));
		Draw.round(g, button.x, button.y, button.w, button.h, 9, over ? theme.accent2() : accent);
		Matcher range = RANGE.matcher(plain(button.stack));
		String pages = range.find() ? number(range.group(1)) + "-" + number(range.group(2)) : back ? "Previous" : "Next";
		String label = back ? "◀ " + pages : pages + " ▶";
		g.text(font, Component.literal(label), button.x + (button.w - font.width(label)) / 2, button.y + 5,
			Shade.pick(0xFF02101C, 0xFFFFFFFF), false);
	}

	/** The number at the end of a level's name, written in digits or in Roman numerals. */
	private static int number(String name) {
		String last = name.substring(name.lastIndexOf(' ') + 1);
		if (Character.isDigit(last.charAt(0))) return Integer.parseInt(last);
		int total = 0;
		int before = 0;
		for (int i = last.length() - 1; i >= 0; i--) {
			int value = last.charAt(i) == 'I' ? 1 : last.charAt(i) == 'V' ? 5 : last.charAt(i) == 'X' ? 10 : 50;
			total += value < before ? -value : value;
			before = Math.max(before, value);
		}
		return total;
	}

	private static float reached(ItemStack stack) {
		for (Component line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			Matcher matcher = REACHED.matcher(line.getString().replaceAll("§.", ""));
			if (matcher.find()) return Float.parseFloat(matcher.group(1));
		}
		return -1;
	}

	private static boolean done(ItemStack stack) {
		int name = SbMenus.nameColour(stack) & 0xFFFFFF;
		return name == 0x55FF55 || name == 0x00AA00;
	}

	private static boolean current(ItemStack stack) {
		int name = SbMenus.nameColour(stack) & 0xFFFFFF;
		return name == 0xFFFF55 || name == 0xFFAA00;
	}

	/** The game says where a level stands by the colour of its name. */
	private static int stateColour(Theme theme, ItemStack stack) {
		return done(stack) ? Shade.ink(0xFF55E08A) : current(stack) ? Shade.ink(0xFFFFCC33) : theme.accent();
	}

	/** The path: a bridge from each place to the next one, in the colour of where it leads. */
	private static void path(GuiGraphicsExtractor g, Theme theme) {
		Button before = profile;
		for (Button next : CARDS) {
			if (before != null) {
				int across = next.x - before.x;
				int down = next.y - before.y;
				boolean reached = done(next.stack) || current(next.stack);
				int colour = Draw.alpha(stateColour(theme, next.stack), reached ? 0.8f : 0.3f);
				if (down == 0 && Math.abs(across) == TILE_STEP) {
					int x = Math.min(before.x, next.x) + TILE_SIDE;
					g.fill(x, next.y + 11, x + TILE_STEP - TILE_SIDE, next.y + 19, colour);
				} else if (across == 0 && Math.abs(down) == TILE_STEP) {
					int y = Math.min(before.y, next.y) + TILE_SIDE;
					g.fill(next.x + 11, y, next.x + 19, y + TILE_STEP - TILE_SIDE, colour);
				}
			}
			before = next;
		}
	}

	/** One level of the path: green once reached, yellow with its progress while worked on, dim before. */
	private static void step(GuiGraphicsExtractor g, Font font, Theme theme, Button card, boolean over) {
		boolean done = done(card.stack);
		boolean now = current(card.stack);
		int colour = stateColour(theme, card.stack);
		tile(g, card.x, card.y, card.w, card.h, over, colour);
		if (done || now) {
			SbMenus.quad(g, SbMenus.TILE, card.x, card.y, card.w, card.h, 72, 72, Draw.alpha(colour, 0.22f));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, card.x, card.y, card.w, card.h, 8, 96, Draw.alpha(colour, over ? 1f : 0.75f));
		}
		String label = String.valueOf(number(plain(card.stack)));
		int text = done || now ? theme.text() : theme.muted();
		float percent = now ? reached(card.stack) : -1;
		// A level that brings something of its own has a picture, with its number under it.
		if (!card.stack.getItem().getDescriptionId().endsWith("glass_pane")) {
			g.item(card.stack.copyWithCount(1), card.x + 7, card.y + 2);
			Shade.centred(g, font, Component.literal(label), card.x + card.w / 2, card.y + 19, text);
		} else {
			Shade.centred(g, font, Component.literal(label), card.x + card.w / 2, card.y + 11, text);
		}
		if (percent < 0) return;
		Draw.round(g, card.x + 4, card.y + card.h - 3, card.w - 8, 3, 1, Draw.alpha(Shade.base(), Shade.layer(0.25f)));
		int full = Math.round((card.w - 8) * Math.clamp(percent, 0f, 100f) / 100f);
		if (full >= 2) Draw.round(g, card.x + 4, card.y + card.h - 3, full, 3, 1, colour);
	}

	/** Every slot of the game's is put away: the panel draws its own places for them. */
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
		for (Slot slot : screen.getMenu().slots) move(slot, AWAY, AWAY);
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

	static String shortened(Font font, String text, int room) {
		if (font.width(text) <= room) return text;
		while (!text.isEmpty() && font.width(text + "…") > room) text = text.substring(0, text.length() - 1);
		return text + "…";
	}

	static boolean within(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** A card or a tile, lit in the given colour under the mouse. */
	static void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean over, int colour) {
		if (over) SbMenus.quad(g, SbMenus.GLOW, x - 4, y - 4, w + 8, h + 8, 112, 112, Draw.alpha(colour, 0.35f));
		SbMenus.nine(g, SbMenus.PANEL, x, y, w, h, 8, 96,
			over ? Shade.pick(0xFF2B3454, 0xFF8B91A3) : Shade.pick(0xFF1E2436, 0xFFA3A8B7));
		SbMenus.nine(g, SbMenus.PANEL_EDGE, x, y, w, h, 8, 96, Draw.alpha(colour, over ? 0.85f : 0.16f));
	}

	/** Draws the menu in place of the chest's picture. */
	public static void background(ContainerScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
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

		// The title, in a plate of its own in the middle.
		String title = levels ? screen.getTitle().getString().replaceAll("§.", "").trim()
			: skills ? "Your Skills" : "SkyBlock Menu";
		int plate = font.width(title) + 36;
		int middle = left + WIDTH / 2;
		tile(g, middle - plate / 2, top + 5, plate, 18, false, accent);
		Shade.centred(g, font, Component.literal(title), middle, top + 10, theme.text());
		int ruleFrom = previous == null ? left + 14 : left + 13 + ARROW;
		int ruleTo = next == null ? left + WIDTH - 60 : left + WIDTH - 13 - ARROW;
		if (middle - plate / 2 - 6 > ruleFrom) g.fill(ruleFrom, top + 14, middle - plate / 2 - 6, top + 15, Draw.alpha(accent, 0.35f));
		if (ruleTo > middle + plate / 2 + 6) g.fill(middle + plate / 2 + 6, top + 14, ruleTo, top + 15, Draw.alpha(accent, 0.35f));
		if (previous != null) arrow(g, font, theme, previous, true, mouseX, mouseY);
		if (next != null) arrow(g, font, theme, next, false, mouseX, mouseY);
		boolean overClassic = within(mouseX, mouseY, left + WIDTH - 54, classicTop(), 46, 14);
		Draw.round(g, left + WIDTH - 54, classicTop(), 46, 14, 7,
			overClassic ? Fancy.surface(0xFF3A4260, 0xFF848A9C) : Fancy.surface(0xFF262C40, 0xFF9CA1B0));
		Shade.centred(g, font, Component.literal("Classic"), left + WIDTH - 31, classicTop() + 3, theme.text());

		if (!skills && !levels && !noPlayer) player(g, font, theme, mouseX, mouseY);
		if (levels) {
			path(g, theme);
			if (profile != null) {
				tile(g, profile.x, profile.y, profile.w, profile.h, profile.has(mouseX, mouseY), accent);
				g.item(profile.stack.copyWithCount(1), profile.x + 7, profile.y + 7);
			}
		}

		for (Button card : CARDS) {
			boolean over = card.has(mouseX, mouseY);
			if (skills) {
				skill(g, font, theme, card, over);
				continue;
			}
			if (levels) {
				step(g, font, theme, card, over);
				continue;
			}
			int name = SbMenus.nameColour(card.stack);
			tile(g, card.x, card.y, card.w, card.h, over, name == 0 ? accent : Shade.ink(name));
			g.item(card.stack, card.x + 4, card.y + (card.h - 16) / 2);
			Shade.text(g, font, Component.literal(shortened(font, plain(card.stack).replaceFirst("^(Your|SkyBlock|Open) ", ""),
				card.w - 30)), card.x + 25, card.y + (card.h - 8) / 2, theme.text());
		}
		if (level != null) level(g, font, theme, mouseX, mouseY);
		for (Button button : SMALLS) {
			tile(g, button.x, button.y, button.w, button.h, button.has(mouseX, mouseY), accent);
			g.item(button.stack, button.x + (button.w - 16) / 2, button.y + (button.h - 16) / 2);
		}
		for (Button button : EXTRAS) extra(g, font, theme, button, button.has(mouseX, mouseY));
	}

	/** The player, turning to the mouse, and the armour worn underneath. */
	private static void player(GuiGraphicsExtractor g, Font font, Theme theme, int mouseX, int mouseY) {
		LocalPlayer player = Minecraft.getInstance().player;
		int x = px;
		int y = py;
		int tall = ph;
		boolean over = profile != null && profile.has(mouseX, mouseY);
		tile(g, x, y, pw, tall, over, theme.accent());
		if (player == null) return;
		Shade.centred(g, font, Component.literal(shortened(font, player.getName().getString(), pw - 10)),
			x + pw / 2, y + 6, theme.text());
		int size = Math.min(42, (tall - 26) / 2);
		Portrait.draw(g, x + 6, y + 18, x + pw - 6, y + tall - 6, size,
			0.0625f, mouseX, mouseY, player);
		for (int i = 0; i < 4; i++) {
			int sx = armourLeft(i);
			int sy = y + tall + 4;
			ItemStack worn = player.getItemBySlot(ARMOUR[i]);
			int colour = worn.isEmpty() || SbMenus.nameColour(worn) == 0 ? theme.accent() : Shade.ink(SbMenus.nameColour(worn));
			tile(g, sx, sy, SMALL, SMALL, within(mouseX, mouseY, sx, sy, SMALL, SMALL), colour);
			if (!worn.isEmpty()) g.item(worn, sx + 3, sy + 3);
		}
	}

	private static int armourLeft(int i) {
		return px + (pw - 4 * SMALL - 6) / 2 + i * (SMALL + 2);
	}

	/** The SkyBlock level and how far the next one is. */
	private static void level(GuiGraphicsExtractor g, Font font, Theme theme, int mouseX, int mouseY) {
		int number = level.stack.getCount();
		int progress = -1;
		for (Component line : level.stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			String text = line.getString().replaceAll("§.", "").replace(",", "");
			Matcher matcher = LEVEL.matcher(text);
			if (matcher.find()) number = Integer.parseInt(matcher.group(1));
			matcher = PROGRESS.matcher(text);
			if (progress < 0 && matcher.find()) {
				progress = Integer.parseInt(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
			}
		}
		boolean over = level.has(mouseX, mouseY);
		tile(g, level.x, level.y, level.w, level.h, over, theme.accent());
		g.item(level.stack.copyWithCount(1), level.x + 4, level.y + 3);
		String label = "Level " + number;
		Shade.text(g, font, Component.literal(label), level.x + 25, level.y + 7, theme.text());
		if (progress < 0) return;
		int from = level.x + 31 + font.width(label);
		int wide = level.x + level.w - 6 - from;
		if (wide < 20) return;
		Draw.round(g, from, level.y + 8, wide, 6, 3, Draw.alpha(Shade.base(), Shade.layer(0.18f)));
		int full = wide * Math.min(100, progress) / 100;
		if (full >= 6) Draw.round(g, from, level.y + 8, full, 6, 3, theme.accent());
	}

	/** The description of what is under the mouse, over everything else. */
	public static void over(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!showing(screen) || !(screen instanceof ContainerScreen chest)) return;
		if (!chest.getMenu().getCarried().isEmpty()) return;
		ItemStack pointed = ItemStack.EMPTY;
		Button under = null;
		for (Button button : buttons()) {
			if (button.has(mouseX, mouseY)) {
				pointed = button.stack;
				under = button;
			}
		}
		if (under != null && under.extra() != null && pointed.isEmpty()) {
			SkyLayouts.Entry e = under.extra();
			String text = "command".equals(e.action) ? "Runs /" + SkyLayouts.command(e.target) : e.label == null ? "" : e.label;
			if (!text.isEmpty()) {
				g.nextStratum();
				g.setTooltipForNextFrame(Minecraft.getInstance().font, Component.literal(text), mouseX, mouseY);
			}
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		for (int i = 0; i < 4 && player != null && !skills && !levels; i++) {
			if (within(mouseX, mouseY, armourLeft(i), py + ph + 4, SMALL, SMALL)) {
				pointed = player.getItemBySlot(ARMOUR[i]);
			}
		}
		if (pointed.isEmpty()) return;
		g.nextStratum();
		g.setTooltipForNextFrame(Minecraft.getInstance().font, pointed, mouseX, mouseY);
	}

	// ---- Input ------------------------------------------------------------------------

	private static List<Button> buttons() {
		List<Button> all = new ArrayList<>(CARDS);
		all.addAll(SMALLS);
		all.addAll(EXTRAS);
		if (profile != null) all.add(profile);
		if (level != null) all.add(level);
		if (previous != null) all.add(previous);
		if (next != null) all.add(next);
		return all;
	}

	/** Returns whether the click was ours rather than the chest's. */
	private static boolean click(ContainerScreen screen, double mx, double my, int button) {
		if (within(mx, my, left + WIDTH - 54, classicTop(), 46, 14)) {
			classic = screen;
			return true;
		}
		boolean right = button == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!right && button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (Button target : buttons()) {
			if (!target.has(mx, my)) continue;
			Minecraft client = Minecraft.getInstance();
			long now = System.currentTimeMillis();
			var connection = client.getConnection();
			var menu = screen.getMenu();
			SkyLayouts.Entry added = target.extra();
			if (added != null && (!"slot".equals(added.action) || target.slot < 0)) {
				String text = "command".equals(added.action) ? SkyLayouts.command(added.target) : "";
				if (connection != null && now - clickedAt >= 200 && !text.isEmpty()) {
					clickedAt = now;
					connection.sendCommand(text);
				}
				return true;
			}
			// The menu may have changed since the panel was drawn.
			if (connection == null || now - clickedAt < 200 || !menu.getCarried().isEmpty()
				|| !ItemStack.matches(menu.getSlot(target.slot).getItem(), target.stack)) return true;
			clickedAt = now;
			// SkyHanni adds this one on the player's side only: the server knows nothing of its slot.
			if (plain(target.stack).equals("Open Chocolate Factory")) {
				connection.sendCommand("cf");
				return true;
			}
			SBBS.LOGGER.info("Menu layout: click on slot {}", target.slot);
			connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) target.slot,
				(byte) (right ? 1 : 0), ContainerInput.PICKUP, Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
			return true;
		}
		return false;
	}
}
