package dev.sbbs.client.items;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The menu of one item: how it is made on one tab, what it is used in on the other, and a way
 * to its wiki page. Left click an ingredient for its recipe and right click for its uses (or R
 * and U); {@code [} and {@code ]} turn the pages.
 */
public final class RecipeScreen extends Screen {

	private static final int WIDTH = 230;
	private static final int HEIGHT = 162;
	private static final int CELL = Panels.CELL;

	private record Spot(int x, int y, ItemRepo.Entry entry) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + CELL && my >= y && my < y + CELL;
		}
	}

	private record Chip(int x, int y, int w) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + 13;
		}
	}

	private final Screen parent;
	private final ItemRepo.Entry subject;
	private final List<ItemRepo.Recipe> made;
	private final List<ItemRepo.Recipe> used;
	private final List<Spot> spots = new ArrayList<>();
	private boolean uses;
	private int page;
	private int left;
	private int top;
	private int mouseX;
	private int mouseY;
	private Chip recipeTab;
	private Chip usesTab;
	private Chip wikiButton;

	private RecipeScreen(Screen parent, ItemRepo.Entry subject, boolean uses) {
		super(Component.literal(subject.name));
		this.parent = parent;
		this.subject = subject;
		this.uses = uses;
		this.made = ItemRepo.recipesFor(subject.id);
		this.used = ItemRepo.usagesOf(subject.id);
	}

	/** Opens the item's menu on its recipe or its uses; does nothing for an item unknown to the list. */
	static void open(Screen from, String id, boolean uses) {
		ItemRepo.Entry subject = ItemRepo.get(id);
		if (subject != null) Mc.setScreen(new RecipeScreen(from, subject, uses));
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		recipeTab = new Chip(left + 10, top + 30, font.width("Recipe (" + made.size() + ")") + 12);
		usesTab = new Chip(recipeTab.x() + recipeTab.w() + 4, top + 30, font.width("Uses (" + used.size() + ")") + 12);
		int wiki = font.width("Wiki") + 12;
		wikiButton = new Chip(left + WIDTH - 10 - wiki, top + 30, wiki);
	}

	private List<ItemRepo.Recipe> recipes() {
		return uses ? used : made;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		mouseX = mx;
		mouseY = my;
		spots.clear();
		Theme theme = Shade.theme();
		Panels.backing(g, left, top, WIDTH, HEIGHT, 1f);

		part(g, new ItemRepo.Part(subject.id, 1), left + 8, top + 6);
		Shade.text(g, font, Component.literal(subject.name), left + 34, top + 12, Shade.ink(Panels.tierColour(subject.tier)));

		chip(g, recipeTab, "Recipe (" + made.size() + ")", !uses);
		chip(g, usesTab, "Uses (" + used.size() + ")", uses);
		chip(g, wikiButton, "Wiki", false);

		if (recipes().isEmpty()) {
			Shade.centred(g, font, Component.literal(uses ? "Not used in any recipe" : "No known recipe"),
				left + WIDTH / 2, top + 84, theme.muted());
		} else {
			recipe(g, theme, recipes().get(page));
			String turn = "<  " + (page + 1) + " / " + recipes().size() + "  >";
			Shade.centred(g, font, Component.literal(turn), left + WIDTH / 2, top + HEIGHT - 14, theme.text());
		}
		Shade.text(g, font, Component.literal("Back"), left + 10, top + HEIGHT - 14, theme.accent());

		for (Spot spot : spots) {
			if (spot.has(mx, my)) Panels.tooltip(g, font, spot.entry(), mx, my);
		}
	}

	private void chip(GuiGraphicsExtractor g, Chip chip, String label, boolean active) {
		Theme theme = Shade.theme();
		Draw.round(g, chip.x(), chip.y(), chip.w(), 13, 6, active ? theme.accent()
			: Draw.alpha(theme.surface(), chip.has(mouseX, mouseY) ? 1f : 0.55f));
		g.text(font, Component.literal(label), chip.x() + 6, chip.y() + 3, active ? Shade.pick(0xFF101018, 0xFFFFFFFF) : theme.text(),
			!active && !Shade.light());
	}

	private void recipe(GuiGraphicsExtractor g, Theme theme, ItemRepo.Recipe recipe) {
		String kind = switch (recipe.type()) {
			case "crafting" -> "Crafting";
			case "forge" -> "Forge";
			case "npc_shop" -> "Sold by " + recipe.note();
			case "trade" -> "Trade";
			case "katgrade" -> "Kat upgrade";
			case "drops" -> "Dropped";
			default -> recipe.type();
		};
		if (!recipe.note().isEmpty() && !recipe.type().equals("npc_shop")) kind += " · " + recipe.note();
		Shade.centred(g, font, Component.literal(kind.replaceAll("§.", "")), left + WIDTH / 2, top + 49, theme.muted());

		// The ingredients in a grid of three, centred on their rows.
		List<ItemRepo.Part> inputs = recipe.inputs();
		int slots = recipe.type().equals("crafting") ? 9 : inputs.size();
		int columns = Math.min(3, Math.max(1, slots));
		int rows = Math.max(1, (slots + 2) / 3);
		int gridX = left + 40 + (3 - columns) * CELL / 2;
		int gridY = top + 64 + Math.max(0, 3 - rows) * CELL / 2;
		for (int i = 0; i < slots; i++) {
			part(g, i < inputs.size() ? inputs.get(i) : null, gridX + i % 3 * CELL, gridY + i / 3 * CELL);
		}
		Shade.centred(g, font, Component.literal("➡"), left + 126, top + 90, theme.accent());
		part(g, recipe.output(), left + 150, top + 84);
	}

	private void part(GuiGraphicsExtractor g, ItemRepo.Part part, int x, int y) {
		ItemRepo.Entry entry = part == null ? null : ItemRepo.get(part.id());
		boolean over = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL;
		Panels.cell(g, entry, x, y, over && entry != null);
		if (part == null) return;
		if (entry != null) spots.add(new Spot(x, y, entry));
		else Shade.centred(g, font, Component.literal("?"), x + CELL / 2, y + 6, Shade.theme().muted());
		if (part.count() != 1) {
			double n = part.count();
			String shown = n >= 1_000_000 ? Panels.number(Math.round(n / 100_000) / 10.0) + "m"
				: n >= 10_000 ? Panels.number(Math.round(n / 100) / 10.0) + "k" : Panels.number(n);
			g.nextStratum();
			g.text(font, Component.literal(shown), x + CELL - 1 - font.width(shown), y + CELL - 9, 0xFFFFFFFF);
		}
	}

	private void show(boolean usage) {
		uses = usage;
		page = 0;
	}

	private void turn(int by) {
		if (!recipes().isEmpty()) page = Math.floorMod(page + by, recipes().size());
	}

	private ItemRepo.Entry pointed() {
		for (Spot spot : spots) {
			if (spot.has(mouseX, mouseY)) return spot.entry();
		}
		return null;
	}

	/** This item changes tab; another one gets its own menu, which comes back to this one. */
	private void follow(ItemRepo.Entry entry, boolean usage) {
		if (entry.id.equals(subject.id)) show(usage);
		else open(this, entry.id, usage);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		ItemRepo.Entry entry = pointed();
		if (entry != null) {
			follow(entry, event.button() == InputConstants.MOUSE_BUTTON_RIGHT);
			return true;
		}
		if (recipeTab.has(event.x(), event.y())) show(false);
		else if (usesTab.has(event.x(), event.y())) show(true);
		else if (wikiButton.has(event.x(), event.y())) ItemListOverlay.wiki(this, subject);
		else if (event.y() >= top + HEIGHT - 18 && event.y() < top + HEIGHT) {
			if (event.x() >= left && event.x() < left + 45) onClose();
			else turn(event.x() < left + WIDTH / 2.0 ? -1 : 1);
		} else {
			return super.mouseClicked(event, doubled);
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		turn(scrollY > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		ItemRepo.Entry entry = pointed();
		if (event.key() == InputConstants.KEY_ESCAPE) onClose();
		else if (event.key() == InputConstants.KEY_LBRACKET) turn(-1);
		else if (event.key() == InputConstants.KEY_RBRACKET) turn(1);
		else if (event.key() == InputConstants.KEY_R && entry != null) follow(entry, false);
		else if (event.key() == InputConstants.KEY_U && entry != null) follow(entry, true);
		else return super.keyPressed(event);
		return true;
	}

	@Override
	public void onClose() {
		// The server may have closed the chest while we were reading.
		if (parent instanceof AbstractContainerScreen<?> container) {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.player.containerMenu != container.getMenu()) {
				Mc.setScreen(null);
				return;
			}
		}
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
