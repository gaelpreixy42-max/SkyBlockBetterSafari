package dev.sbbs.client.items;

import dev.sbbs.compat.Portrait;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Fancy;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Where a custom menu's buttons are arranged: the menu is shown as it is laid out, and each button
 * can be dragged, resized, put away or brought back; new ones can be added, with an icon of the
 * player's choice that opens an entry of the game's menu or runs a command.
 */
public final class SkyLayoutScreen extends Screen {

	private int W = SkyView.WIDTH;
	private static final int POPUP_WIDTH = 250;
	private static final int POPUP_HEIGHT = 178;
	private static final int COLUMNS = 12;
	private static final String[] STARTERS = {"compass", "clock", "chest", "ender_chest", "barrel", "diamond_sword",
		"iron_pickaxe", "fishing_rod", "enchanting_table", "anvil", "brewing_stand", "book", "emerald", "gold_ingot",
		"nether_star", "bone", "ender_pearl", "map", "name_tag", "painting", "golden_apple", "experience_bottle",
		"lead", "saddle"};

	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	/** A button as it stands now, wherever its place comes from. */
	private record El(String key, boolean custom, String kind, String name, String icon, String label,
					  int x, int y, int w, int h) {
		boolean has(int left, int top, double mx, double my) {
			return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h;
		}
	}

	private final Screen parent;
	private final String key;
	private final String title;
	private final SkyLayouts.Menu data;
	private final List<Hit> hits = new ArrayList<>();
	private List<El> shown = List.of();
	private int wl, wt, wh;
	private String selected;
	/** 1 while dragging a button, 2 while resizing it. */
	private int mode;
	private int grabX, grabY;
	private boolean dirty;
	private long sureUntil;

	private boolean editing;
	private SkyLayouts.Entry edited;
	private int px, py;
	private EditBox label, command, search;
	private List<Identifier> results = List.of();

	public SkyLayoutScreen(Screen parent, String key, String title) {
		super(Component.literal("Arrange " + title));
		this.parent = parent;
		this.key = key;
		this.title = title;
		this.data = SkyLayouts.menu(key);
	}

	// ---- Set up -----------------------------------------------------------------------

	@Override
	protected void init() {
		W = data.width > 0 ? data.width : SkyView.WIDTH;
		wh = Math.clamp(data.height > 0 ? data.height : 200, 120, Math.max(120, height - 70));
		wl = (width - W) / 2;
		wt = Math.max(28, (height - wh) / 2 - 6);
		px = (width - POPUP_WIDTH) / 2;
		py = (height - POPUP_HEIGHT) / 2;
		label = box(px + 64, py + 22, POPUP_WIDTH - 74, "Text on the button", 40);
		label.setResponder(text -> {
			if (edited != null) edited.label = text;
			dirty = true;
		});
		search = box(px + 64, py + 44, 100, "Search items", 30);
		search.setResponder(text -> results = find(text));
		command = box(px + 10, py + 136, POPUP_WIDTH - 20, "/command, like /warp hub", 100);
		command.setResponder(text -> {
			if (edited != null && "command".equals(edited.action)) edited.target = text;
			dirty = true;
		});
		results = find("");
		sync();
	}

	private EditBox box(int x, int y, int w, String hint, int max) {
		EditBox box = new EditBox(font, x, y, w, 14, Component.literal(hint));
		box.setHint(Component.literal(hint));
		box.setMaxLength(max);
		return box;
	}

	private List<EditBox> boxes() {
		return List.of(label, search, command);
	}

	/** Fills the boxes of the window from the button being edited, and shows the ones that apply. */
	private void sync() {
		boolean on = editing && edited != null;
		label.setVisible(on);
		search.setVisible(on);
		command.setVisible(on && "command".equals(edited.action));
		for (EditBox box : boxes()) box.setFocused(false);
		if (!on) return;
		SkyLayouts.Entry entry = edited;
		edited = null;
		label.setValue(entry.label == null ? "" : entry.label);
		command.setValue("command".equals(entry.action) ? entry.target : "");
		search.setValue("");
		edited = entry;
	}

	private static List<Identifier> find(String query) {
		List<Identifier> out = new ArrayList<>();
		String needle = query.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
		if (needle.isEmpty()) {
			for (String name : STARTERS) out.add(Identifier.withDefaultNamespace(name));
			return out;
		}
		for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
			if (id.getPath().contains(needle)) out.add(id);
		}
		out.sort(Comparator.comparingInt((Identifier id) -> id.getPath().length()).thenComparing(Identifier::getPath));
		return out.size() > COLUMNS * 2 ? new ArrayList<>(out.subList(0, COLUMNS * 2)) : out;
	}

	// ---- Elements ---------------------------------------------------------------------

	private List<El> elements() {
		List<El> list = new ArrayList<>();
		for (var seen : data.seen.entrySet()) {
			SkyLayouts.Entry entry = data.entries.get(seen.getKey());
			if (entry != null && entry.hidden) continue;
			SkyLayouts.Seen s = seen.getValue();
			list.add(entry == null
				? new El(seen.getKey(), false, s.kind, s.name, s.icon, null, s.x, s.y, s.w, s.h)
				: new El(seen.getKey(), false, s.kind, s.name, s.icon, null, entry.x, entry.y, entry.w, entry.h));
		}
		for (var own : data.entries.entrySet()) {
			SkyLayouts.Entry e = own.getValue();
			if (e.custom) list.add(new El(own.getKey(), true, "custom", "", e.icon, e.label, e.x, e.y, e.w, e.h));
		}
		return list;
	}

	private El element(String name) {
		for (El el : shown) if (el.key().equals(name)) return el;
		return null;
	}

	/** The saved place of a button; an original one gets its own when first moved. */
	private SkyLayouts.Entry entry(El el) {
		return data.entries.computeIfAbsent(el.key(), k -> {
			SkyLayouts.Entry entry = new SkyLayouts.Entry();
			entry.x = el.x();
			entry.y = el.y();
			entry.w = el.w();
			entry.h = el.h();
			return entry;
		});
	}

	private int hiddenCount() {
		int count = 0;
		for (SkyLayouts.Entry e : data.entries.values()) if (e.hidden && !e.custom) count++;
		return count;
	}

	// ---- Drawing ----------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		hits.clear();
		shown = elements();
		Theme theme = Shade.theme();
		int accent = theme.accent();

		if (Fancy.on()) {
			Fancy.window(g, wl, wt, W, wh);
		} else {
			SbMenus.nine(g, SbMenus.SHADOW, wl - 11, wt - 11, W + 22, wh + 22, 16, 192, Shade.pick(0xC0000000, 0x70000000));
			SbMenus.nine(g, SbMenus.PANEL, wl, wt, W, wh, 8, 96, Shade.pick(0xF7111520, 0xF7B4B7C0));
			SbMenus.nine(g, SbMenus.PANEL_EDGE, wl, wt, W, wh, 8, 96, Draw.alpha(accent, 0.3f));
		}
		int plate = font.width(title) + 36;
		SkyView.tile(g, wl + (W - plate) / 2, wt + 5, plate, 18, false, accent);
		Shade.centred(g, font, Component.literal(title), wl + W / 2, wt + 10, theme.text());

		if (!sky()) {
			preview(g, theme);
			Shade.centred(g, font, Component.literal("Preview: the menu itself stays as it is"), wl + W / 2, wt + 27, theme.muted());
		} else if (data.seen.isEmpty()) {
			Shade.centred(g, font, Component.literal("Open this menu once in SkyBlock, and its buttons show up here."),
				wl + W / 2, wt + wh / 2 - 4, theme.muted());
		}
		LocalPlayer player = Minecraft.getInstance().player;
		for (El el : shown) {
			boolean chosen = el.key().equals(selected);
			boolean over = el.has(wl, wt, mouseX, mouseY);
			int x = wl + el.x();
			int y = wt + el.y();
			if (el.kind().equals("profile") && player != null && el.h() >= 40) {
				SkyView.tile(g, x, y, el.w(), el.h(), over || chosen, accent);
				Shade.centred(g, font, Component.literal(player.getName().getString()), x + el.w() / 2, y + 6, theme.text());
				Portrait.draw(g, x + 6, y + 18, x + el.w() - 6, y + el.h() - 6,
					Math.min(42, (el.h() - 26) / 2), 0.0625f, mouseX, mouseY, player);
			} else {
				ItemStack icon = SkyLayouts.icon(el.icon());
				String text = el.custom() ? el.label() == null ? "" : el.label()
					: el.name().replaceFirst("^(Your|SkyBlock|Open) ", "");
				SkyView.face(g, font, theme, x, y, el.w(), el.h(), icon, text, over || chosen, accent);
			}
			if (chosen) {
				int edge = theme.accent2();
				g.fill(x - 1, y - 1, x + el.w() + 1, y, edge);
				g.fill(x - 1, y + el.h(), x + el.w() + 1, y + el.h() + 1, edge);
				g.fill(x - 1, y, x, y + el.h(), edge);
				g.fill(x + el.w(), y, x + el.w() + 1, y + el.h(), edge);
				g.fill(x + el.w() - 5, y + el.h() - 5, x + el.w() + 2, y + el.h() + 2, edge);
			}
		}

		// Above the window: what is selected, and what can be done to it.
		El chosen = selected == null ? null : element(selected);
		int barY = wt - 20;
		if (chosen != null) {
			String name = chosen.custom() ? "Your button" : chosen.name();
			g.text(font, Component.literal(name + "  " + chosen.x() + ", " + chosen.y() + "  " + chosen.w() + "×" + chosen.h()),
				wl + 4, barY + 4, theme.text());
			int bx = wl + W;
			if (chosen.custom()) {
				bx -= 54;
				button(g, theme, bx, barY, 54, "Delete", true, mouseX, mouseY, this::removeSelected);
				bx -= 50;
				button(g, theme, bx, barY, 46, "Edit", true, mouseX, mouseY, () -> open(data.entries.get(selected)));
			} else {
				bx -= 50;
				button(g, theme, bx, barY, 50, "Reset", data.entries.containsKey(chosen.key()), mouseX, mouseY, () -> {
					data.entries.remove(selected);
					SkyLayouts.save();
				});
				bx -= 46;
				button(g, theme, bx, barY, 42, "Hide", true, mouseX, mouseY, this::removeSelected);
			}
		} else {
			g.text(font, Component.literal("Drag a button to move it; its corner resizes it."), wl + 4, barY + 4, theme.muted());
		}

		// Below it: the tools.
		int toolY = wt + wh + 8;
		boolean sure = System.currentTimeMillis() < sureUntil;
		int total = 74 + 6 + 98 + 6 + 80 + 6 + 50;
		int tx = (width - total) / 2;
		button(g, theme, tx, toolY, 74, "Add button", true, mouseX, mouseY, this::add);
		tx += 80;
		button(g, theme, tx, toolY, 98, hiddenCount() > 0 ? "Restore hidden (" + hiddenCount() + ")" : "Restore hidden",
			hiddenCount() > 0, mouseX, mouseY, () -> {
				data.entries.values().removeIf(e -> e.hidden && !e.custom);
				SkyLayouts.save();
			});
		tx += 104;
		button(g, theme, tx, toolY, 80, sure ? "Sure?" : "Reset layout", !data.entries.isEmpty(), mouseX, mouseY, () -> {
			if (System.currentTimeMillis() < sureUntil) {
				data.entries.clear();
				selected = null;
				sureUntil = 0;
				SkyLayouts.save();
			} else {
				sureUntil = System.currentTimeMillis() + 3000;
			}
		});
		tx += 86;
		button(g, theme, tx, toolY, 50, "Done", true, mouseX, mouseY, this::onClose);
		if (toolY + 30 < height) {
			Shade.centred(g, font, Component.literal("Right-click a button you added to choose its icon and what it does."),
				width / 2, toolY + 24, theme.muted());
		}

		ItemStack tip = ItemStack.EMPTY;
		if (editing && edited != null) tip = popup(g, theme, mouseX, mouseY);
		if (!tip.isEmpty()) {
			g.nextStratum();
			g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
		}
	}

	private void button(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, String text, boolean on,
						int mouseX, int mouseY, Runnable action) {
		boolean over = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
		Draw.round(g, x, y, w, 15, 7, !on ? Draw.alpha(theme.surface(), 0.4f)
			: over ? theme.accent2() : Draw.alpha(theme.surface(), 0.95f));
		g.centeredText(font, Component.literal(text), x + w / 2, y + 4, !on ? theme.muted() : over ? 0xFF101018 : theme.text());
		if (on) hits.add(new Hit(x, y, w, 15, action));
	}

	/** The window for a button the player added; returns the item to describe, if one is pointed at. */
	private ItemStack popup(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY) {
		g.nextStratum();
		hits.add(new Hit(0, 0, width, height, this::closePopup));
		hits.add(new Hit(px, py, POPUP_WIDTH, POPUP_HEIGHT, () -> { }));
		g.fill(0, 0, width, height, 0x90000000);
		Draw.round(g, px - 1, py - 1, POPUP_WIDTH + 2, POPUP_HEIGHT + 2, 8, Draw.alpha(theme.accent(), 0.6f));
		Draw.round(g, px, py, POPUP_WIDTH, POPUP_HEIGHT, 7, 0xFF14161C);
		g.text(font, Component.literal("Your button"), px + 10, py + 7, theme.text());
		g.text(font, Component.literal("Text"), px + 10, py + 25, theme.muted());
		g.text(font, Component.literal("Icon"), px + 10, py + 47, theme.muted());
		for (EditBox box : boxes()) {
			if (box.visible) box.extractRenderState(g, mouseX, mouseY, 0);
		}
		ItemStack current = SkyLayouts.icon(edited.icon);
		button(g, theme, px + POPUP_WIDTH - 80, py + 43, 70, current.isEmpty() ? "Automatic" : "Clear icon",
			!current.isEmpty(), mouseX, mouseY, () -> {
				edited.icon = null;
				SkyLayouts.save();
			});

		ItemStack tip = ItemStack.EMPTY;
		for (int i = 0; i < results.size(); i++) {
			int cx = px + 10 + i % COLUMNS * 19;
			int cy = py + 64 + i / COLUMNS * 19;
			Identifier id = results.get(i);
			ItemStack stack = SkyLayouts.icon(id.toString());
			boolean over = mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18;
			boolean chosen = id.toString().equals(edited.icon);
			Draw.round(g, cx, cy, 18, 18, 4, chosen ? theme.accent() : over ? Draw.alpha(theme.accent(), 0.5f) : 0xFF1E2436);
			if (!stack.isEmpty()) g.item(stack, cx + 1, cy + 1);
			if (over && !stack.isEmpty()) tip = stack;
			hits.add(new Hit(cx, cy, 18, 18, () -> {
				edited.icon = id.toString();
				SkyLayouts.save();
			}));
		}

		g.text(font, Component.literal("When clicked"), px + 10, py + 106, theme.muted());
		String[] actions = sky() ? new String[] {"slot", "command", "none"} : new String[] {"command", "none"};
		String[] names = sky() ? new String[] {"Open an entry", "Run a command", "Nothing"} : new String[] {"Run a command", "Nothing"};
		for (int i = 0; i < actions.length; i++) {
			String action = actions[i];
			int sx = px + 10 + i * 76;
			boolean on = action.equals(edited.action);
			boolean over = mouseX >= sx && mouseX < sx + 72 && mouseY >= py + 117 && mouseY < py + 132;
			Draw.round(g, sx, py + 117, 72, 15, 7, on ? theme.accent() : over ? Draw.alpha(theme.accent(), 0.5f) : 0xFF1E2436);
			g.centeredText(font, Component.literal(names[i]), sx + 36, py + 121, on ? 0xFF101018 : theme.text());
			hits.add(new Hit(sx, py + 117, 72, 15, () -> setAction(action)));
		}
		if ("slot".equals(edited.action)) {
			List<String> choices = choices();
			int at = choices.indexOf(edited.target);
			String shownName = choices.isEmpty() ? "Open the menu once in SkyBlock first" : edited.target.isEmpty() ? "Choose an entry" : edited.target;
			Draw.round(g, px + 10, py + 137, POPUP_WIDTH - 20, 15, 7, 0xFF1E2436);
			g.centeredText(font, Component.literal(shownName), px + POPUP_WIDTH / 2, py + 141, theme.text());
			if (!choices.isEmpty()) {
				g.text(font, Component.literal("◀"), px + 15, py + 141, theme.accent());
				g.text(font, Component.literal("▶"), px + POPUP_WIDTH - 21, py + 141, theme.accent());
				hits.add(new Hit(px + 10, py + 137, 30, 15, () -> pick(choices, at - 1)));
				hits.add(new Hit(px + POPUP_WIDTH - 40, py + 137, 30, 15, () -> pick(choices, at + 1)));
				hits.add(new Hit(px + 40, py + 137, POPUP_WIDTH - 80, 15, () -> pick(choices, at + 1)));
			}
		}
		button(g, theme, px + 10, py + POPUP_HEIGHT - 22, 60, "Delete", true, mouseX, mouseY, () -> {
			removeSelected();
			closePopup();
		});
		button(g, theme, px + POPUP_WIDTH - 70, py + POPUP_HEIGHT - 22, 60, "Done", true, mouseX, mouseY, this::closePopup);
		return tip;
	}

	/** A rough picture of a menu whose own parts cannot be moved, so buttons can be placed around them. */
	private void preview(GuiGraphicsExtractor g, Theme theme) {
		int ghost = Draw.alpha(theme.surface(), 0.55f);
		int line = Draw.alpha(theme.accent(), 0.25f);
		int slots = Draw.alpha(theme.muted(), 0.25f);
		int invX = wl + (W - 162) / 2;
		int invY = wt + wh - 8 - 76;
		for (int i = 0; i < 36; i++) {
			Draw.round(g, invX + i % 9 * 18, invY + i / 9 * 18 + (i >= 27 ? 4 : 0), 16, 16, 3, slots);
		}
		int top = wt + 40;
		int bottom = invY - 8;
		if (key.equals("storage")) {
			Draw.round(g, wl + W - 120, wt + 6, 80, 14, 7, ghost);
			int cols = 5;
			int cw = (W - 16 - (cols - 1) * 4) / cols;
			for (int i = 0; i < cols * 3; i++) {
				int x = wl + 8 + i % cols * (cw + 4);
				int y = top + i / cols * 38;
				if (y + 34 > bottom) break;
				Draw.round(g, x, y, cw, 34, 6, ghost);
				Draw.round(g, x, y, cw, 34, 6, line);
				Draw.round(g, x + 1, y + 1, cw - 2, 32, 6, ghost);
			}
			return;
		}
		int aside = key.equals("hex") ? 96 : 84;
		Draw.round(g, wl + 8, top, aside, bottom - top, 7, line);
		Draw.round(g, wl + 9, top + 1, aside - 2, bottom - top - 2, 7, ghost);
		Draw.round(g, wl + 8 + (aside - 20) / 2, top + 14, 20, 20, 4, slots);
		int cw = (W - aside - 32) / 2;
		for (int i = 0; i < 12; i++) {
			int x = wl + 8 + aside + 8 + i % 2 * (cw + 4);
			int y = top + i / 2 * 26;
			if (y + 22 > bottom) break;
			Draw.round(g, x, y, cw, 22, 6, line);
			Draw.round(g, x + 1, y + 1, cw - 2, 20, 6, ghost);
		}
	}

	private boolean sky() {
		return key.equals("skyblock") || key.equals("skills");
	}

	/** The entries of the game's menu a button can open. */
	private List<String> choices() {
		List<String> list = new ArrayList<>();
		for (SkyLayouts.Seen seen : data.seen.values()) {
			String name = SkyLayouts.nameKey(seen.name);
			if (!name.isEmpty() && !list.contains(name)) list.add(name);
		}
		return list;
	}

	private void pick(List<String> choices, int index) {
		edited.target = choices.get(Math.floorMod(index, choices.size()));
		SkyLayouts.save();
	}

	private void setAction(String action) {
		if (action.equals(edited.action)) return;
		edited.action = action;
		edited.target = "slot".equals(action) && !choices().isEmpty() ? choices().get(0) : "";
		sync();
		SkyLayouts.save();
	}

	private void open(SkyLayouts.Entry entry) {
		if (entry == null) return;
		editing = true;
		edited = entry;
		sync();
	}

	private void closePopup() {
		editing = false;
		edited = null;
		sync();
		SkyLayouts.save();
	}

	private void add() {
		int n = 1;
		while (data.entries.containsKey("+" + n)) n++;
		SkyLayouts.Entry entry = new SkyLayouts.Entry();
		entry.custom = true;
		entry.w = 80;
		entry.h = 22;
		entry.x = (W - entry.w) / 2;
		entry.y = Math.max(30, (wh - entry.h) / 2);
		entry.label = "New button";
		data.entries.put("+" + n, entry);
		selected = "+" + n;
		SkyLayouts.save();
		open(entry);
	}

	/** Deletes a button the player added, or puts an original one away. */
	private void removeSelected() {
		El el = selected == null ? null : element(selected);
		if (el == null) return;
		if (el.custom()) data.entries.remove(el.key());
		else entry(el).hidden = true;
		selected = null;
		SkyLayouts.save();
	}

	// ---- Input ------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x();
		double my = event.y();
		if (editing) {
			boolean any = false;
			for (EditBox box : boxes()) {
				if (!box.visible) continue;
				boolean in = box.isMouseOver(mx, my);
				box.setFocused(in);
				if (in) {
					box.mouseClicked(event, doubled);
					any = true;
				}
			}
			if (any) return true;
		}
		for (Hit hit : hits.reversed()) {
			if (hit.contains(mx, my)) {
				hit.action().run();
				return true;
			}
		}
		if (editing) return true;
		boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!right && event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (El el : shown.reversed()) {
			if (!el.has(wl, wt, mx, my)) continue;
			boolean already = el.key().equals(selected);
			selected = el.key();
			if (right) {
				if (el.custom()) open(data.entries.get(el.key()));
				return true;
			}
			boolean corner = already && mx >= wl + el.x() + el.w() - 7 && my >= wt + el.y() + el.h() - 7;
			mode = corner ? 2 : 1;
			grabX = (int) mx - wl - el.x();
			grabY = (int) my - wt - el.y();
			return true;
		}
		selected = null;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		El el = mode == 0 || selected == null ? null : element(selected);
		if (el == null) return super.mouseDragged(event, dx, dy);
		SkyLayouts.Entry entry = entry(el);
		int mx = (int) event.x() - wl;
		int my = (int) event.y() - wt;
		if (mode == 1) {
			List<int[]> across = new ArrayList<>();
			List<int[]> down = new ArrayList<>();
			for (El other : shown) {
				if (other.key().equals(el.key())) continue;
				across.add(new int[] {other.x(), other.w()});
				down.add(new int[] {other.y(), other.h()});
			}
			entry.x = Math.clamp(snap(mx - grabX, el.w(), W, across), 4, Math.max(4, W - 4 - el.w()));
			entry.y = Math.clamp(snap(my - grabY, el.h(), wh, down), 4, Math.max(4, wh - 4 - el.h()));
		} else {
			entry.w = Math.clamp(grid(mx - entry.x), 20, W - 4 - entry.x);
			entry.h = Math.clamp(grid(my - entry.y), 20, wh - 4 - entry.y);
		}
		dirty = true;
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (mode != 0 && dirty) SkyLayouts.save();
		mode = 0;
		dirty = false;
		return super.mouseReleased(event);
	}

	private static int grid(int value) {
		return Math.round(value / 2f) * 2;
	}

	/** A position that lines up with the edges and the middle of what is around, or with the grid. */
	private static int snap(int value, int size, int span, List<int[]> others) {
		List<Integer> candidates = new ArrayList<>(List.of(8, span - 8 - size, (span - size) / 2));
		for (int[] other : others) {
			candidates.add(other[0]);
			candidates.add(other[0] + other[1] - size);
			candidates.add(other[0] + other[1] + 2);
			candidates.add(other[0] - size - 2);
		}
		int best = grid(value);
		int distance = 4;
		for (int candidate : candidates) {
			if (Math.abs(candidate - value) < distance) {
				best = candidate;
				distance = Math.abs(candidate - value);
			}
		}
		return best;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			if (editing) closePopup();
			else onClose();
			return true;
		}
		if (editing) {
			for (EditBox box : boxes()) {
				if (box.visible && box.isFocused() && box.keyPressed(event)) return true;
			}
			return true;
		}
		El el = selected == null ? null : element(selected);
		if (el == null) return super.keyPressed(event);
		int key = event.key();
		if (key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE) {
			removeSelected();
			return true;
		}
		int dx = key == InputConstants.KEY_LEFT ? -1 : key == InputConstants.KEY_RIGHT ? 1 : 0;
		int dy = key == InputConstants.KEY_UP ? -1 : key == InputConstants.KEY_DOWN ? 1 : 0;
		if (dx == 0 && dy == 0) return super.keyPressed(event);
		SkyLayouts.Entry entry = entry(el);
		entry.x = Math.clamp(entry.x + dx, 0, W - entry.w);
		entry.y = Math.clamp(entry.y + dy, 0, wh - entry.h);
		SkyLayouts.save();
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (editing) {
			for (EditBox box : boxes()) {
				if (box.visible && box.isFocused() && box.charTyped(event)) return true;
			}
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public void onClose() {
		SkyLayouts.save();
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
