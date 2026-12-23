package dev.sbbs.client.ui;

import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.RenderPipelines;
import dev.sbbs.compat.Mc;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.client.Colours;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.OnlineCount;
import dev.sbbs.client.items.SkyLayoutScreen;
import dev.sbbs.client.SbbsConfig;
import io.github.notenoughupdates.moulconfig.ChromaColour;
import io.github.notenoughupdates.moulconfig.annotations.Category;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorAccordion;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorButton;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorColour;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorDropdown;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleConsumer;

/**
 * The options, in two tabs: SkyBlock as boxed categories and option rows, the Safari as
 * cards beside a sidebar.
 *
 * <p>Typing in the box at the top lists the matching options of both tabs together.
 *
 * <p>Built from the annotations on {@link SbbsConfig}, so adding a setting there is
 * enough for it to appear here. MoulConfig still reads and writes the file.
 */
public final class SettingsScreen extends Screen {

	private static final int SIDEBAR = 88;
	private static final int HEADER = 26;
	private static final int[] SWATCHES = {
		0xFF5555, 0xFF8A3D, 0xFFCC22, 0x55FF55, 0x40E0A0, 0x55FFFF, 0x55AAFF, 0xAA55FF, 0xFF4FD8, 0xFFFFFF,
	};

	/** One thing under the cursor that reacts to a click. */
	private record Hit(int x, int y, int w, int h, DoubleConsumer action, boolean drag) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record Section(String name, String description, List<Entry> entries) {
	}

	/** One setting, and the object it lives in. */
	private record Entry(Object holder, Field field) {
	}

	/** The categories of the SkyBlock tab, by their field in the config; the rest are the Safari's. */
	private static final Set<String> SKYBLOCK = Set.of("itemList", "search", "menus", "layouts", "items", "mobs", "warnings");
	private static final String[] TABS = {"SkyBlock", "Safari"};

	private static int tab;
	private static final int SEARCH_WIDTH = 118;
	private static final int[] CHOSEN = new int[2];

	private final Screen parent;
	private final List<Section> skyblock = new ArrayList<>();
	private final List<Section> safari = new ArrayList<>();
	private final List<Hit> hits = new ArrayList<>();
	private Hit dragging;
	private double scroll;
	private int maxScroll;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private int listTop;
	private int listBottom;
	/** The section whose reset has been clicked once, and until when a second click counts. */
	private String resetAsked = "";
	private long resetUntil;
	private EditBox search;
	private String query = "";

	public SettingsScreen(Screen parent) {
		super(Component.literal("SkyBlock Better Stats"));
		this.parent = parent;
		OnlineCount.refresh();
		SbbsConfig config = ConfigManager.get();
		for (Field field : SbbsConfig.class.getFields()) {
			Category category = field.getAnnotation(Category.class);
			if (category == null) continue;
			Object holder = read(field, config);
			List<Entry> entries = new ArrayList<>();
			for (Field setting : holder.getClass().getFields()) {
				if (setting.getAnnotation(ConfigOption.class) != null) entries.add(new Entry(holder, setting));
			}
			(SKYBLOCK.contains(field.getName()) ? skyblock : safari).add(new Section(category.name(), category.desc(), entries));
		}
		gatherHuds(config);
	}

	/**
	 * Moves every panel's switch into one tab. The settings stay where they are saved; only
	 * where they are listed changes.
	 */
	private void gatherHuds(SbbsConfig config) {
		List<Entry> huds = new ArrayList<>();
		add(huds, config.display, "hudEnabled");
		add(huds, config.display, "showProgress");
		add(huds, config.display, "showMissing");
		add(huds, config.display, "showTrades");
		add(huds, config.profit, "showPanel");
		add(huds, config.profit, "showTotal");
		add(huds, config.objectives, "panel");
		add(huds, config.display, "editPositions");
		for (Section section : safari) {
			section.entries().removeIf(entry -> huds.stream().anyMatch(
				hud -> hud.holder() == entry.holder() && hud.field().equals(entry.field())));
		}
		safari.add(0, new Section("HUDs", "Which panels are on screen", huds));
	}

	private static void add(List<Entry> into, Object holder, String name) {
		try {
			into.add(new Entry(holder, holder.getClass().getField(name)));
		} catch (NoSuchFieldException renamed) {
			throw new IllegalStateException(renamed);
		}
	}

	@Override
	protected void init() {
		panelWidth = Math.min(460, width - 16);
		panelHeight = Math.min(300, height - 16);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		int from = Math.max(left + panelWidth / 2 + 80, left + panelWidth - 8 - SEARCH_WIDTH);
		search = new EditBox(font, from, top + 5, left + panelWidth - 8 - from, 16,
			Component.literal("Search settings"));
		search.setHint(Component.literal("Search…"));
		search.setMaxLength(40);
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			scroll = 0;
		});
		// Not drawn with the other widgets: the card would cover it.
		addWidget(search);
		setInitialFocus(search);
	}

	/** Whether the window that chooses the fancy menus' colour is open. */
	private boolean picking;
	private static final Identifier CIRCLE = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/menu/knob.png");

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		drawPanel(g, mouseX, mouseY, partialTick);
		drawNewsWindow(g, mouseX, mouseY);
		if (picking) picker(g, mouseX, mouseY);
		if (level != null) levelWindow(g);
	}

	/** Which transparency the small window is setting, or null when it is closed. */
	private Level level;

	private enum Level {
		WALLPAPER("Wallpaper transparency"), CIRCLES("Circle transparency");

		private final String title;

		Level(String title) {
			this.title = title;
		}
	}

	/** The gear beside a setting that has a transparency to choose, or null for the others. */
	private Runnable levelGear(Object holder, Field field) {
		if (holder != ConfigManager.get().menus) return null;
		if (field.getName().equals("fancyTransparent")) return () -> level = Level.WALLPAPER;
		if (field.getName().equals("rarityColours")) return () -> level = Level.CIRCLES;
		return null;
	}

	/** One slider, from fully solid to nearly gone. */
	private void levelWindow(GuiGraphicsExtractor g) {
		Theme theme = Theme.current();
		var menus = ConfigManager.get().menus;
		boolean circles = level == Level.CIRCLES;
		int w = 170;
		int h = circles ? 94 : 70;
		int x = left + (panelWidth - w) / 2;
		int y = top + (panelHeight - h) / 2;
		// A click anywhere else closes it; what is added after this one is in front of it.
		hits.add(new Hit(0, 0, width, height, mx -> closeLevel(), false));
		hits.add(new Hit(x, y, w, h, mx -> { }, false));
		g.fill(0, 0, width, height, 0x80000000);
		Draw.round(g, x - 1, y - 1, w + 2, h + 2, 8, Draw.alpha(theme.accent(), 0.6f));
		Draw.round(g, x, y, w, h, 7, 0xFF14161C);
		g.text(font, Component.literal(level.title), x + 10, y + 8, theme.text());

		int value = Math.clamp(circles ? menus.circleTransparency : menus.wallpaperTransparency, 0, 90);
		String shown = value + "%";
		g.text(font, Component.literal(shown), x + w - 10 - font.width(shown), y + 22, theme.muted());
		int barX = x + 10;
		int barW = w - 20;
		int barY = y + 35;
		Draw.round(g, barX, barY, barW, 4, 2, 0xFF2A2E38);
		Draw.round(g, barX, barY, Math.round(barW * value / 90f), 4, 2, theme.accent());
		Draw.round(g, barX + Math.round((barW - 7) * value / 90f), barY - 2, 7, 8, 3, 0xFFFFFFFF);
		boolean wallpaper = !circles;
		hits.add(new Hit(barX - 4, barY - 6, barW + 8, 16, mx -> {
			int next = (int) Math.round(Math.clamp((mx - barX) / barW, 0, 1) * 18) * 5;
			if (wallpaper) menus.wallpaperTransparency = next;
			else menus.circleTransparency = next;
		}, true));

		// A few circles as they will look behind an item.
		if (circles) {
			int[] colours = {0x55FF55, 0x5555FF, 0xAA00AA, 0xFFAA00, 0xFF55FF};
			int alpha = Math.round(255 * (100 - value) / 100f) << 24;
			for (int i = 0; i < colours.length; i++) {
				g.blit(RenderPipelines.GUI_TEXTURED, CIRCLE, x + 29 + i * 24, y + 46, 0f, 0f, 16, 16, 24, 24, 24, 24,
					colours[i] | alpha);
			}
		}

		boolean over = lastMouseX >= x + w - 70 && lastMouseX < x + w - 10 && lastMouseY >= y + h - 22 && lastMouseY < y + h - 7;
		Draw.round(g, x + w - 70, y + h - 22, 60, 15, 7, over ? theme.accent2() : theme.accent());
		g.centeredText(font, Component.literal("Done"), x + w - 40, y + h - 18, 0xFF101018);
		hits.add(new Hit(x + w - 70, y + h - 22, 60, 15, mx -> closeLevel(), false));
		if (wallpaper && !menus.fancyTransparent) {
			g.text(font, Component.literal("§7Option is off"), x + 10, y + h - 18, theme.muted());
		}
	}

	private void closeLevel() {
		level = null;
		ConfigManager.save();
	}

	private void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		hits.clear();
		Theme theme = Theme.current();
		Draw.card(g, left, top, panelWidth, panelHeight, 0.96f);
		if (!theme.panels()) Draw.round(g, left, top, panelWidth, panelHeight, 4, 0xFA101010);

		g.text(font, Component.literal("§lSBBS §rOptions"), left + 10, top + 9, theme.accentAt(0));
		int tabX = left + panelWidth / 2 - 72;
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int x = tabX + i * 74;
			boolean active = i == tab && query.isBlank();
			boolean over = mouseX >= x && mouseX < x + 70 && mouseY >= top + 5 && mouseY < top + 21;
			Draw.round(g, x, top + 5, 70, 16, 8, active ? theme.accent()
				: Draw.alpha(theme.surface(), over ? 1f : 0.55f));
			g.centeredText(font, Component.literal(TABS[i]), x + 35, top + 9, active ? 0xFF101018 : theme.text());
			hits.add(new Hit(x, top + 5, 70, 16, mx -> {
				tab = index;
				scroll = 0;
				search.setValue("");
			}, false));
		}
		int online = OnlineCount.online();
		if (online > 0) {
			String text = "§a● §r" + online + " online";
			g.text(font, Component.literal(text), left + 80, top + 9, theme.text());
		}
		search.extractRenderState(g, mouseX, mouseY, partialTick);
		Draw.line(g, left + 8, top + HEADER - 2, panelWidth - 16, 1);
		if (!query.isBlank()) {
			results(g, mouseX, mouseY);
			return;
		}

		List<Section> sections = tab == 0 ? skyblock : safari;
		int chosen = Math.min(CHOSEN[tab], sections.size() - 1);
		Section section = sections.get(chosen);
		if (tab == 0) {
			// Two boxes side by side, each with its own title.
			box(g, "Categories", left + 6, top + HEADER + 2, SIDEBAR, panelHeight - HEADER - 8);
			box(g, section.description(), left + SIDEBAR + 10, top + HEADER + 2,
				panelWidth - SIDEBAR - 16, panelHeight - HEADER - 8);
			listTop = top + HEADER + 20;
		} else {
			g.text(font, Component.literal(section.description()), left + SIDEBAR + 8, top + HEADER + 3, theme.muted());
			listTop = top + HEADER + 15;
		}
		sidebar(g, sections, chosen, mouseX, mouseY);

		int listLeft = left + SIDEBAR + (tab == 0 ? 14 : 6);
		int listWidth = panelWidth - SIDEBAR - (tab == 0 ? 28 : 14);
		listBottom = top + panelHeight - 27;
		g.enableScissor(listLeft, listTop, listLeft + listWidth, listBottom);
		int rowY = listTop + 2 - (int) scroll;
		for (Entry entry : section.entries()) {
			ConfigOption option = entry.field().getAnnotation(ConfigOption.class);
			rowY = tab == 0
				? row(g, entry.holder(), entry.field(), option, listLeft, rowY, listWidth, mouseX, mouseY)
				: option(g, entry.holder(), entry.field(), option, listLeft, rowY, listWidth, mouseX, mouseY);
		}
		g.disableScissor();
		scrollBar(g, rowY, listLeft, listWidth);
		resetButton(g, section, mouseX, mouseY);
	}

	/** Bottom right: puts this section's options back as they came, on a second click. */
	private void resetButton(GuiGraphicsExtractor g, Section section, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		String key = tab + " " + section.name();
		boolean asked = key.equals(resetAsked) && System.currentTimeMillis() < resetUntil;
		String label = asked ? "Confirm reset?" : "Reset";
		int w = font.width(label) + 16;
		int x = left + panelWidth - (tab == 0 ? 14 : 8) - w;
		int y = top + panelHeight - 24;
		boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
		Draw.round(g, x, y, w, 15, 7, asked ? 0xFFFF5555 : Draw.alpha(theme.surface(), over ? 1f : 0.7f));
		g.text(font, Component.literal(label), x + 8, y + 4, asked ? 0xFF101018 : theme.text());
		hits.add(new Hit(x, y, w, 15, mx -> {
			if (asked) reset(section);
			resetAsked = asked ? "" : key;
			resetUntil = System.currentTimeMillis() + 3000;
		}, false));
	}

	private static void reset(Section section) {
		SbbsConfig fresh = new SbbsConfig();
		for (Entry entry : section.entries()) {
			// A button does something rather than holding a value.
			if (entry.field().getAnnotation(ConfigEditorButton.class) != null
				|| entry.field().getAnnotation(ConfigEditorAccordion.class) != null) continue;
			for (Field category : SbbsConfig.class.getFields()) {
				if (category.getType() != entry.holder().getClass()) continue;
				write(entry.field(), entry.holder(), read(entry.field(), read(category, fresh)));
			}
		}
		if (section.name().equals("Special menus")) dev.sbbs.client.items.SkyLayouts.clearAll();
		ConfigManager.save();
	}

	/** Every option whose name, description or category holds all the words typed. */
	private void results(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
		listTop = top + HEADER + 3;
		int listLeft = left + 8;
		int listWidth = panelWidth - 22;
		listBottom = top + panelHeight - 9;
		g.enableScissor(listLeft, listTop, listLeft + listWidth, listBottom);
		int rowY = listTop + 2 - (int) scroll;
		boolean found = false;
		for (int t = 0; t < TABS.length; t++) {
			for (Section section : t == 0 ? skyblock : safari) {
				boolean titled = false;
				for (Entry entry : section.entries()) {
					ConfigOption option = entry.field().getAnnotation(ConfigOption.class);
					if (entry.field().getAnnotation(ConfigEditorAccordion.class) != null
						|| !matches(words, section.name() + " " + option.name() + " " + option.desc())) continue;
					if (!titled) {
						g.text(font, Component.literal(TABS[t] + " · " + section.name()), listLeft + 2, rowY + 4,
							theme.accent());
						rowY += 16;
						titled = true;
						found = true;
					}
					rowY = option(g, entry.holder(), entry.field(), option, listLeft, rowY, listWidth, mouseX, mouseY);
				}
			}
		}
		if (!found) {
			g.centeredText(font, Component.literal("No setting matches"), left + panelWidth / 2, listTop + 20,
				theme.muted());
		}
		g.disableScissor();
		scrollBar(g, rowY, listLeft, listWidth);
	}

	private static boolean matches(String[] words, String text) {
		String lower = text.toLowerCase(Locale.ROOT);
		for (String word : words) {
			if (!lower.contains(word)) return false;
		}
		return true;
	}

	// ---- The patch notes window, to the right of the options ----------------------------

	/** One line of the patch notes: kind (h version, s section, b bullet, p text) and its text. */
	private static List<String[]> newsLines;
	private double newsScroll;
	private int newsMax;
	private int newsX, newsY, newsW, newsH;

	private static List<String[]> news() {
		if (newsLines != null) return newsLines;
		List<String[]> out = new ArrayList<>();
		try (var in = SettingsScreen.class.getResourceAsStream("/assets/sbbs/news.md")) {
			if (in != null) {
				for (String raw : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
					String text = raw.strip().replace("`", "");
					if (text.isEmpty()) continue;
					if (text.startsWith("## ")) out.add(new String[] {"h", text.substring(3)});
					else if (text.startsWith("### ")) out.add(new String[] {"s", text.substring(4)});
					else if (text.startsWith("- ")) out.add(new String[] {"b", text.substring(2)});
					else out.add(new String[] {"p", text});
				}
			}
		} catch (java.io.IOException unreadable) {
			// An empty window is the answer.
		}
		if (out.isEmpty()) out.add(new String[] {"p", "No patch notes in this build."});
		newsLines = out;
		return out;
	}

	/** A line with its **bold** parts picked out in the accent colour. */
	private static Component styled(String text, boolean bullet, Theme theme) {
		net.minecraft.network.chat.MutableComponent out = Component.empty();
		if (bullet) out.append(Component.literal("• ").withStyle(style -> style.withColor(theme.accent() & 0xFFFFFF)));
		String[] parts = text.split("\\*\\*", -1);
		for (int i = 0; i < parts.length; i++) {
			if (parts[i].isEmpty()) continue;
			boolean bold = i % 2 == 1;
			out.append(Component.literal(parts[i]).withStyle(style -> bold
				? style.withBold(true).withColor(theme.accent2() & 0xFFFFFF)
				: style.withColor(theme.text() & 0xFFFFFF)));
		}
		return out;
	}

	private static int sectionColour(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "added", "new" -> 0xFF55E58A;
			case "changed" -> 0xFFFFC24D;
			case "fixed" -> 0xFF5AB4FF;
			default -> 0xFFC09BFF;
		};
	}

	private static final String SITE = "https://gaelpreixy42-max.github.io/SkyBlockBetterSafari/";
	private static final String REPO = "https://github.com/gaelpreixy42-max/SkyBlockBetterSafari";
	/** 0 the patch notes, 1 the website's page. */
	private int newsPage;
	/** The bullets, by their place in the notes, that have been opened to their full length. */
	private final java.util.Set<Integer> opened = new java.util.HashSet<>();

	private boolean overNews(double mx, double my) {
		return newsW > 0 && mx >= newsX && mx < newsX + newsW && my >= newsY && my < newsY + newsH;
	}

	private void go(String address) {
		dev.sbbs.client.ChatLinks.open(this, java.net.URI.create(address));
	}

	private void pill(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, String text, boolean active, int mouseX,
		int mouseY, Runnable action) {
		boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
		Draw.round(g, x, y, w, 15, 7, active ? theme.accent() : Draw.alpha(theme.surface(), over ? 1f : 0.55f));
		g.centeredText(font, Component.literal(text), x + w / 2, y + 4, active ? 0xFF101018 : theme.text());
		hits.add(new Hit(x, y, w, 15, mx -> action.run(), false));
	}

	/** A window of its own in the space beside the options; left out when the screen is too narrow for it. */
	private void drawNewsWindow(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		newsX = left + panelWidth + 24;
		newsW = Math.min(214, width - newsX - 8);
		newsH = panelHeight - 44;
		newsY = top + 22;
		if (newsW < 150) {
			newsW = 0;
			return;
		}
		Theme theme = Theme.current();
		Draw.card(g, newsX, newsY, newsW, newsH, 0.96f);
		if (!theme.panels()) Draw.round(g, newsX, newsY, newsW, newsH, 4, 0xFA101010);

		pill(g, theme, newsX + 8, newsY + 5, 48, "News", newsPage == 0, mouseX, mouseY, () -> {
			newsPage = 0;
			newsScroll = 0;
		});
		pill(g, theme, newsX + 60, newsY + 5, 58, "Website", newsPage == 1, mouseX, mouseY, () -> {
			newsPage = 1;
			newsScroll = 0;
		});
		Draw.line(g, newsX + 8, newsY + HEADER - 2, newsW - 16, 1);

		int inner = newsX + 10;
		int innerWidth = newsW - 26;
		int viewTop = newsY + HEADER + 3;
		int viewBottom = newsY + newsH - 8;
		if (newsPage == 1) {
			// A thin strip to go back, kept above the page.
			boolean over = mouseX >= newsX + 8 && mouseX < newsX + newsW - 8 && mouseY >= viewTop && mouseY < viewTop + 12;
			g.text(font, Component.literal("‹ Back to the news"), inner, viewTop + 2, over ? theme.accent() : theme.muted());
			hits.add(new Hit(newsX + 8, viewTop, newsW - 16, 12, mx -> {
				newsPage = 0;
				newsScroll = 0;
			}, false));
			viewTop += 15;
			viewBottom -= 52;
		}

		String installed = FabricLoader.getInstance().getModContainer("sbbs")
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
		int plus = installed.indexOf('+');
		if (plus >= 0) installed = installed.substring(0, plus);

		g.enableScissor(newsX + 4, viewTop, newsX + newsW - 4, viewBottom);
		int y = viewTop + 2 - (int) newsScroll;
		if (newsPage == 1) y = websitePage(g, theme, inner, innerWidth, y, viewTop, viewBottom, mouseX, mouseY);
		else y = notes(g, theme, inner, innerWidth, y, viewTop, viewBottom, installed, mouseX, mouseY);
		g.disableScissor();

		if (newsPage == 1) {
			int by = newsY + newsH - 56;
			int bw = newsW - 20;
			Draw.round(g, inner - 2, by, bw, 15, 7, theme.accent());
			g.centeredText(font, Component.literal("Open the website"), inner - 2 + bw / 2, by + 4, 0xFF101018);
			hits.add(new Hit(inner - 2, by, bw, 15, mx -> go(SITE), false));
			int half = (bw - 4) / 2;
			Draw.round(g, inner - 2, by + 19, half, 15, 7, Draw.alpha(theme.surface(), 0.9f));
			g.centeredText(font, Component.literal("Download"), inner - 2 + half / 2, by + 23, theme.text());
			hits.add(new Hit(inner - 2, by + 19, half, 15, mx -> go(SITE + "download.html"), false));
			Draw.round(g, inner + 2 + half, by + 19, half, 15, 7, Draw.alpha(theme.surface(), 0.9f));
			g.centeredText(font, Component.literal("GitHub"), inner + 2 + half + half / 2, by + 23, theme.text());
			hits.add(new Hit(inner + 2 + half, by + 19, half, 15, mx -> go(REPO), false));
		}

		newsMax = Math.max(0, y + (int) newsScroll - viewBottom);
		newsScroll = Math.min(newsScroll, newsMax);
		if (newsMax > 0) {
			int track = viewBottom - viewTop;
			int thumb = Math.max(16, track * track / (track + newsMax));
			int at = viewTop + (int) ((track - thumb) * (newsScroll / newsMax));
			Draw.round(g, newsX + newsW - 8, viewTop, 3, track, 1, Draw.alpha(theme.surface(), 0.8f));
			Draw.round(g, newsX + newsW - 8, at, 3, thumb, 1, theme.accent());
		}
	}

	private int notes(GuiGraphicsExtractor g, Theme theme, int inner, int innerWidth, int y, int viewTop, int viewBottom,
		String installed, int mouseX, int mouseY) {
		boolean first = true;
		String version = "";
		int index = -1;
		for (String[] entry : news()) {
			index++;
			switch (entry[0]) {
				case "h" -> {
					version = entry[1];
					if (!first) {
						y += 6;
						Draw.line(g, inner, y, innerWidth, 1);
						y += 8;
					}
					first = false;
					int badge = font.width(entry[1]) + 12;
					Draw.round(g, inner, y, badge, 14, 7, Draw.alpha(theme.surface(), 0.95f));
					g.text(font, Component.literal(entry[1]), inner + 6, y + 3, theme.text());
					int after = inner + badge + 5;
					if (entry[1].equals(installed)) {
						String tag = "installed";
						int tw = font.width(tag) + 10;
						Draw.round(g, after, y + 1, tw, 12, 6, Draw.alpha(0xFF55E58A, 0.25f));
						g.text(font, Component.literal(tag), after + 5, y + 3, 0xFF55E58A);
					}
					String link = "GitHub ↗";
					int lw = font.width(link);
					int lx = inner + innerWidth - lw;
					boolean over = mouseX >= lx - 2 && mouseX < lx + lw + 2 && mouseY >= y && mouseY < y + 14;
					g.text(font, Component.literal(link), lx, y + 3, over ? theme.accent() : theme.muted());
					String address = REPO + "/releases/tag/v" + entry[1];
					addHit(lx - 2, y, lw + 4, 14, viewTop, viewBottom, () -> go(address));
					y += 20;
				}
				case "s" -> {
					int colour = sectionColour(entry[1]);
					Draw.round(g, inner, y + 1, 3, 9, 1, colour);
					g.text(font, Component.literal(entry[1].toUpperCase(Locale.ROOT)), inner + 8, y + 1, colour);
					y += 14;
				}
				default -> {
					boolean bullet = entry[0].equals("b");
					Component text = styled(entry[1], bullet, theme);
					int dots = font.width("…") + 2;
					boolean open = opened.contains(index);
					var full = font.split(text, innerWidth - 6);
					boolean long_ = full.size() > 1;
					var shown = open || !long_ ? full : font.split(text, innerWidth - 6 - dots);
					int lines = open || !long_ ? shown.size() : 1;
					int height = lines * 10;
					if (long_) {
						boolean over = mouseX >= inner && mouseX < inner + innerWidth && mouseY >= y - 1 && mouseY < y + height
							&& mouseY >= viewTop && mouseY < viewBottom;
						if (over) Draw.round(g, inner, y - 1, innerWidth, height + 1, 3, Draw.alpha(theme.surface(), 0.45f));
						int key = index;
						addHit(inner, y - 1, innerWidth, height + 1, viewTop, viewBottom, () -> {
							if (!opened.remove(key)) opened.add(key);
						});
					}
					for (int i = 0; i < lines; i++) {
						g.text(font, shown.get(i), inner + 4, y + i * 10, theme.text());
					}
					if (long_ && !open) {
						g.text(font, Component.literal("…"), inner + 4 + font.width(shown.get(0)) + 1, y, theme.muted());
					}
					y += height + 3;
				}
			}
		}
		return y;
	}

	/** Something to click in the notes, limited to what shows in the window. */
	private void addHit(int x, int y, int w, int h, int top, int bottom, Runnable action) {
		int from = Math.max(y, top);
		int to = Math.min(y + h, bottom);
		if (to > from) hits.add(new Hit(x, from, w, to - from, mx -> action.run(), false));
	}

	private int websitePage(GuiGraphicsExtractor g, Theme theme, int inner, int innerWidth, int y, int viewTop,
		int viewBottom, int mouseX, int mouseY) {
		SitePage.onOpen(this::go);
		SitePage.ensure();
		if (!SitePage.failed()) {
			return SitePage.draw(g, font, theme, inner, innerWidth, y, viewTop, viewBottom, mouseX, mouseY,
				(hx, hy, hw, hh, action) -> addHit(hx, hy, hw, hh, viewTop, viewBottom, action));
		}
		return fallbackPage(g, theme, inner, innerWidth, y);
	}

	/** What the Website page shows when the site cannot be reached. */
	private int fallbackPage(GuiGraphicsExtractor g, Theme theme, int inner, int innerWidth, int y) {
		g.text(font, Component.literal("§lSkyBlock Better Stats"), inner, y, theme.accent());
		y += 13;
		for (var part : font.split(Component.literal("An item list with recipes, redrawn menus you can rearrange, "
			+ "smooth teleports and a full companion for the Critter Safari."), innerWidth)) {
			g.text(font, part, inner, y, theme.muted());
			y += 10;
		}
		y += 6;
		String[][] features = {
			{"Item list", "Searchable, with recipes and uses."},
			{"Custom menus", "Redrawn menus with a layout editor."},
			{"Fancy look", "Wallpaper and accent colour."},
			{"Smooth teleports", "Aspects, etherwarp, Wither blades."},
			{"Critter Safari", "Routes, map and field guide."},
			{"Party finder chat", "Adverts with a join button."},
			{"Profit tracking", "Shards and essence, coins per hour."},
			{"Movable HUD", "Drag, resize, choose panels."},
		};
		for (String[] feature : features) {
			Component line = Component.empty()
				.append(Component.literal("• ").withStyle(style -> style.withColor(theme.accent() & 0xFFFFFF)))
				.append(Component.literal(feature[0] + " ").withStyle(style -> style.withBold(true).withColor(theme.accent2() & 0xFFFFFF)))
				.append(Component.literal(feature[1]).withStyle(style -> style.withColor(theme.text() & 0xFFFFFF)));
			for (var part : font.split(line, innerWidth - 6)) {
				g.text(font, part, inner + 4, y, theme.text());
				y += 10;
			}
			y += 3;
		}
		return y;
	}

	private void scrollBar(GuiGraphicsExtractor g, int rowY, int listLeft, int listWidth) {
		Theme theme = Theme.current();
		maxScroll = Math.max(0, rowY + (int) scroll - listBottom);
		scroll = Math.min(scroll, maxScroll);
		if (maxScroll > 0) {
			int track = listBottom - listTop;
			int thumb = Math.max(16, track * track / (track + maxScroll));
			int at = listTop + (int) ((track - thumb) * (scroll / maxScroll));
			Draw.round(g, listLeft + listWidth + 2, at, 3, thumb, 1, theme.accent());
		}
	}

	private void box(GuiGraphicsExtractor g, String title, int x, int y, int w, int h) {
		Theme theme = Theme.current();
		Draw.round(g, x, y, w, h, 6, Draw.alpha(theme.bottom(), 0.6f));
		Draw.round(g, x + 2, y + 2, w - 4, 13, 4, Draw.alpha(theme.surface(), 0.9f));
		g.enableScissor(x + 4, y + 2, x + w - 4, y + 15);
		g.centeredText(font, Component.literal(title), x + w / 2, y + 5, theme.accent());
		g.disableScissor();
	}

	private void sidebar(GuiGraphicsExtractor g, List<Section> sections, int chosen, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		boolean boxed = tab == 0;
		int x = left + (boxed ? 9 : 6);
		int w = SIDEBAR - 6;
		int y = boxed ? top + HEADER + 21 : top + HEADER + 4;
		for (int i = 0; i < sections.size(); i++) {
			int index = i;
			boolean active = i == chosen;
			boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 18;
			if (active || over) {
				Draw.round(g, x, y, w, 18, 4, Draw.alpha(theme.surface(), active ? 1f : 0.5f));
			}
			Component name = Component.literal(sections.get(i).name());
			int colour = active ? theme.text() : theme.muted();
			if (boxed) {
				g.centeredText(font, name, x + w / 2, y + 5, active ? theme.accent() : colour);
			} else {
				if (active) Draw.round(g, x + 2, y + 4, 2, 10, 1, theme.accent());
				g.text(font, name, x + 8, y + 5, colour);
			}
			hits.add(new Hit(x, y, w, 18, mx -> {
				CHOSEN[tab] = index;
				scroll = 0;
			}, false));
			y += 20;
		}
	}

	/** A SkyBlock option: its name over its control on the left, what it does on the right. */
	private int row(GuiGraphicsExtractor g, Object holder, Field field, ConfigOption option,
					int x, int y, int w, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		if (field.getAnnotation(ConfigEditorAccordion.class) != null) {
			int text = font.width(option.name());
			int middle = x + w / 2;
			Draw.line(g, x + 4, y + 9, w / 2 - text / 2 - 10, 1);
			Draw.line(g, middle + text / 2 + 6, y + 9, w / 2 - text / 2 - 10, 1);
			g.centeredText(font, Component.literal(option.name()), middle, y + 6, theme.accent());
			return y + 20;
		}
		boolean colour = field.getAnnotation(ConfigEditorColour.class) != null;
		int column = 112;
		List<FormattedCharSequence> lines = font.split(Component.literal(option.desc().replace("\n", " ")),
			w - column - 14);
		int body = Math.max(38, 12 + lines.size() * 9);
		int height = body + (colour ? 18 : 0);
		boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + height;
		Draw.round(g, x, y, w, height, 5, Draw.alpha(theme.surface(), over ? 0.75f : 0.45f));
		Draw.round(g, x + column, y + 5, 1, body - 10, 0, Draw.alpha(theme.accent(), 0.5f));
		g.centeredText(font, Component.literal(option.name()), x + column / 2, y + (colour ? body / 2 - 4 : 6),
			theme.text());
		int textY = y + (body - lines.size() * 9) / 2 + 1;
		for (int i = 0; i < lines.size(); i++) {
			g.text(font, lines.get(i), x + column + 8, textY + i * 9, theme.muted());
		}
		if (colour) {
			swatches(g, holder, field, x + (w - (SWATCHES.length * 15 + 10)) / 2, y + height - 15);
		} else {
			int width = field.getAnnotation(ConfigEditorBoolean.class) != null ? 24
				: field.getAnnotation(ConfigEditorButton.class) != null ? 60 : 96;
			control(g, holder, field, x + (column + width) / 2, y + body - 12, x, y, w, height);
		}
		Runnable gear = field.getName().equals("fancy") ? () -> picking = true
			: field.getName().equals("skyblockMenu") ? () -> Mc.setScreen(new SkyLayoutScreen(this, "skyblock", "SkyBlock Menu"))
			: field.getName().equals("skills") ? () -> Mc.setScreen(new SkyLayoutScreen(this, "skills", "Your Skills"))
			: field.getName().equals("storage") ? () -> Mc.setScreen(new SkyLayoutScreen(this, "storage", "Storage"))
			: field.getName().equals("enchantTable") ? () -> Mc.setScreen(new SkyLayoutScreen(this, "enchant", "Enchantment table"))
			: field.getName().equals("hex") ? () -> Mc.setScreen(new SkyLayoutScreen(this, "hex", "The Hex"))
			: levelGear(holder, field);
		if (gear != null) gear(g, x + column / 2 + font.width(option.name()) / 2 + 4, y + (colour ? body / 2 - 4 : 6) - 2, gear);
		return y + height + 4;
	}

	/** Draws one Safari setting's card and returns where the next one starts. */
	private int option(GuiGraphicsExtractor g, Object holder, Field field, ConfigOption option,
					   int x, int y, int w, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		if (field.getAnnotation(ConfigEditorAccordion.class) != null) {
			g.text(font, Component.literal(option.name()), x + 2, y + 5, theme.accent());
			return y + 19;
		}

		boolean toggle = field.getAnnotation(ConfigEditorBoolean.class) != null;
		boolean colour = field.getAnnotation(ConfigEditorColour.class) != null;
		int control = toggle ? 24 : colour ? 0 : 100;
		List<FormattedCharSequence> lines = option.desc().isEmpty() ? List.of()
			: font.split(Component.literal(option.desc().replace("\n", " ")), w - 20 - control);
		int height = Math.max(22, 21 + lines.size() * 9) + (colour ? 16 : 0);

		boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + height;
		Draw.round(g, x, y, w, height, 4, Draw.alpha(theme.surface(), over ? 0.75f : 0.45f));
		g.text(font, Component.literal(option.name()), x + 8, y + 6, theme.text());
		for (int i = 0; i < lines.size(); i++) {
			g.text(font, lines.get(i), x + 8, y + 17 + i * 9, theme.muted());
		}
		if (colour) {
			swatches(g, holder, field, x + 8, y + height - 16);
		} else {
			control(g, holder, field, x + w - 8, y + height / 2, x, y, w, height);
		}
		Runnable gear = field.getName().equals("fancy") ? () -> picking = true : levelGear(holder, field);
		if (gear != null) gear(g, x + 8 + font.width(option.name()) + 4, y + 4, gear);
		return y + height + 4;
	}

	/**
	 * Draws the switch, list, slider or button ending at {@code right}, centred on {@code middle}.
	 * A switch is flipped by a click anywhere on its card.
	 */
	private void control(GuiGraphicsExtractor g, Object holder, Field field, int right, int middle,
						 int x, int y, int w, int height) {
		Theme theme = Theme.current();
		ConfigEditorDropdown dropdown = field.getAnnotation(ConfigEditorDropdown.class);
		ConfigEditorSlider slider = field.getAnnotation(ConfigEditorSlider.class);
		ConfigEditorButton button = field.getAnnotation(ConfigEditorButton.class);
		if (field.getAnnotation(ConfigEditorBoolean.class) != null) {
			boolean on = (Boolean) read(field, holder);
			Draw.toggle(g, holder.getClass().getSimpleName() + field.getName(), right - 24, middle - 6, on);
			hit(x, y, w, height, mx -> write(field, holder, !on), false);
		} else if (dropdown != null) {
			String[] values = dropdown.values();
			int index = Math.clamp((Integer) read(field, holder), 0, values.length - 1);
			int by = middle - 7;
			Draw.round(g, right - 96, by, 96, 14, 7, Draw.alpha(theme.bottom(), 0.95f));
			g.text(font, Component.literal("<"), right - 91, by + 3, theme.accent());
			g.text(font, Component.literal(">"), right - 10, by + 3, theme.accent());
			g.enableScissor(right - 84, by, right - 12, by + 14);
			g.centeredText(font, Component.literal(values[index]), right - 48, by + 3, theme.text());
			g.disableScissor();
			// The left half steps back, the right half forwards.
			hit(right - 96, by, 96, 14, mx -> write(field, holder,
				Math.floorMod(index + (mx < right - 48 ? -1 : 1), values.length)), false);
		} else if (slider != null) {
			float value = ((Number) read(field, holder)).floatValue();
			float min = slider.minValue();
			float max = slider.maxValue();
			float t = Math.clamp((value - min) / (max - min), 0f, 1f);
			int by = middle + 2;
			String shown = value == Math.rint(value) ? String.valueOf((int) value)
				: String.format(Locale.ENGLISH, "%.2f", value);
			g.text(font, Component.literal(shown), right - font.width(shown), by - 12, theme.text());
			Draw.round(g, right - 96, by, 96, 4, 2, Draw.alpha(theme.bottom(), 0.95f));
			Draw.round(g, right - 96, by, Math.round(96 * t), 4, 2, theme.accent());
			Draw.round(g, right - 99 + Math.round(96 * t), by - 2, 7, 8, 3, 0xFFFFFFFF);
			hit(right - 100, by - 6, 104, 16, mx -> {
				float at = (float) Math.clamp((mx - (right - 96)) / 96.0, 0, 1);
				float step = slider.minStep();
				float next = Math.clamp(min + Math.round(at * (max - min) / step) * step, min, max);
				// Some settings are whole numbers rather than floats.
				write(field, holder, field.getType() == int.class ? (Object) Math.round(next) : (Object) next);
			}, true);
		} else if (button != null) {
			int by = middle - 8;
			Draw.round(g, right - 60, by, 60, 16, 8, theme.accent());
			g.centeredText(font, Component.literal(button.buttonText()), right - 30, by + 4, 0xFF101018);
			hit(right - 60, by, 60, 16, mx -> ConfigManager.get().executeRunnable(button.runnableId()), false);
		}
	}

	/** A small gear that opens the window for the fancy menus' colour. */
	private void gear(GuiGraphicsExtractor g, int x, int y, Runnable action) {
		Theme theme = Theme.current();
		boolean over = lastMouseX >= x && lastMouseX < x + 12 && lastMouseY >= y && lastMouseY < y + 12;
		Draw.round(g, x, y, 12, 12, 6, over ? theme.accent() : Draw.alpha(theme.bottom(), 0.9f));
		g.centeredText(font, Component.literal("⚙"), x + 6, y + 2, over ? 0xFF101018 : theme.accent());
		hit(x, y, 12, 12, mx -> action.run(), false);
	}

	/** Where the mouse was when the panel was drawn. */
	private int lastMouseX;
	private int lastMouseY;

	/** The window: preset colours, a bar for the hue, one for the saturation, and the default. */
	private void picker(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		int w = 160;
		int h = 140;
		int x = left + (panelWidth - w) / 2;
		int y = top + (panelHeight - h) / 2;
		// A click anywhere else closes it; what is added after this one is in front of it.
		hits.add(new Hit(0, 0, width, height, mx -> picking = false, false));
		hits.add(new Hit(x, y, w, h, mx -> { }, false));
		g.fill(0, 0, width, height, 0x80000000);
		Draw.round(g, x - 1, y - 1, w + 2, h + 2, 8, Draw.alpha(theme.accent(), 0.6f));
		Draw.round(g, x, y, w, h, 7, 0xFF14161C);
		g.text(font, Component.literal("Accent colour"), x + 10, y + 8, theme.text());

		// The first colour, and a second one it can fade into.
		for (int i = 0; i < 2; i++) {
			int bx = x + 10 + i * 72;
			boolean second = i == 1;
			boolean editing = editingSecond == second;
			boolean over = mouseX >= bx && mouseX < bx + 68 && mouseY >= y + 19 && mouseY < y + 33;
			Draw.round(g, bx, y + 19, 68, 14, 7, editing ? theme.accent() : over ? theme.accent2() : Draw.alpha(theme.surface(), 0.9f));
			String label = !second ? "Colour 1" : Fancy.second() == 0 ? "Colour 2: off" : "Colour 2";
			g.centeredText(font, Component.literal(label), bx + 34, y + 22, editing || over ? 0xFF101018 : theme.text());
			hits.add(new Hit(bx, y + 19, 68, 14, mx -> editingSecond = second, false));
		}
		int top2 = y + 16;

		int stored = editingSecond ? ConfigManager.get().menus.fancyAccent2 : ConfigManager.get().menus.fancyAccent;
		int current = (stored != 0 ? stored : Fancy.base()) & 0xFFFFFF;
		float[] hsb = java.awt.Color.RGBtoHSB(current >> 16 & 255, current >> 8 & 255, current & 255, null);
		for (int i = 0; i < SWATCHES.length; i++) {
			int sx = x + 10 + i * 14;
			int rgb = SWATCHES[i];
			if (stored != 0 && (stored & 0xFFFFFF) == rgb) Draw.round(g, sx - 2, top2 + 20, 14, 14, 4, 0xFFFFFFFF);
			Draw.round(g, sx, top2 + 22, 10, 10, 3, 0xFF000000 | rgb);
			hits.add(new Hit(sx - 2, top2 + 20, 14, 14, mx -> setColour(0xFF000000 | rgb), false));
		}

		int barX = x + 10;
		int barW = w - 20;
		for (int i = 0; i < barW; i += 2) {
			g.fill(barX + i, top2 + 40, barX + i + 2, top2 + 49,
				0xFF000000 | java.awt.Color.HSBtoRGB(i / (float) barW, Math.max(0.5f, hsb[1]), 1f) & 0xFFFFFF);
		}
		Draw.round(g, barX + Math.round(hsb[0] * (barW - 2)) - 1, top2 + 38, 4, 13, 2, 0xFFFFFFFF);
		hits.add(new Hit(barX, top2 + 38, barW, 13, mx -> setAccent(
			(float) Math.clamp((mx - barX) / (double) barW, 0, 1), Math.max(0.5f, hsb[1])), true));
		for (int i = 0; i < barW; i += 2) {
			g.fill(barX + i, top2 + 56, barX + i + 2, top2 + 65,
				0xFF000000 | java.awt.Color.HSBtoRGB(hsb[0], 0.15f + 0.85f * i / barW, 1f) & 0xFFFFFF);
		}
		Draw.round(g, barX + Math.round((hsb[1] - 0.15f) / 0.85f * (barW - 2)) - 1, top2 + 54, 4, 13, 2, 0xFFFFFFFF);
		hits.add(new Hit(barX, top2 + 54, barW, 13, mx -> setAccent(hsb[0],
			0.15f + 0.85f * (float) Math.clamp((mx - barX) / (double) barW, 0, 1)), true));

		g.text(font, Component.literal("Wallpaper"), x + 10, top2 + 71, theme.text());
		for (int i = 0; i < 2; i++) {
			int bx = x + 10 + i * 72;
			int choice = i;
			boolean picked = ConfigManager.get().menus.fancyWallpaper == choice;
			boolean over = mouseX >= bx && mouseX < bx + 68 && mouseY >= top2 + 80 && mouseY < top2 + 95;
			Draw.round(g, bx, top2 + 80, 68, 15, 7, picked ? theme.accent() : over ? theme.accent2() : Draw.alpha(theme.surface(), 0.9f));
			g.centeredText(font, Component.literal(i == 0 ? "Default" : "SkyBlock"), bx + 34, top2 + 84,
				picked || over ? 0xFF101018 : theme.text());
			hits.add(new Hit(bx, top2 + 80, 68, 15, mx -> ConfigManager.get().menus.fancyWallpaper = choice, false));
		}

		int by = top2 + 101;
		boolean overDefault = mouseX >= x + 10 && mouseX < x + 80 && mouseY >= by && mouseY < by + 15;
		Draw.round(g, x + 10, by, 70, 15, 7, overDefault ? theme.accent2() : Draw.alpha(theme.surface(), 0.9f));
		g.centeredText(font, Component.literal(editingSecond ? "No 2nd colour" : "Reset colour"), x + 45, by + 4,
			overDefault ? 0xFF101018 : theme.text());
		hits.add(new Hit(x + 10, by, 70, 15, mx -> setColour(0), false));
		boolean overDone = mouseX >= x + w - 70 && mouseX < x + w - 10 && mouseY >= by && mouseY < by + 15;
		Draw.round(g, x + w - 70, by, 60, 15, 7, overDone ? theme.accent2() : theme.accent());
		g.centeredText(font, Component.literal("Done"), x + w - 40, by + 4, 0xFF101018);
		hits.add(new Hit(x + w - 70, by, 60, 15, mx -> {
			picking = false;
			ConfigManager.save();
		}, false));
	}

	/** Which of the two colours the picker is changing. */
	private boolean editingSecond;

	private void setColour(int colour) {
		if (editingSecond) ConfigManager.get().menus.fancyAccent2 = colour;
		else ConfigManager.get().menus.fancyAccent = colour;
	}

	private void setAccent(float hue, float saturation) {
		setColour(0xFF000000 | java.awt.Color.HSBtoRGB(hue, saturation, 1f) & 0xFFFFFF);
	}

	/** A row of preset colours, and a last one that cycles. */
	private void swatches(GuiGraphicsExtractor g, Object holder, Field field, int x, int y) {
		String stored = (String) read(field, holder);
		int current = Colours.argb(stored, 0xFFFFFFFF) & 0xFFFFFF;
		boolean chroma = !stored.startsWith("0:");
		for (int i = 0; i <= SWATCHES.length; i++) {
			boolean cycling = i == SWATCHES.length;
			int rgb = cycling
				? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.8f, 1f) & 0xFFFFFF
				: SWATCHES[i];
			int sx = x + i * 15;
			if (cycling ? chroma : !chroma && current == rgb) Draw.round(g, sx - 2, y - 2, 14, 14, 4, 0xFFFFFFFF);
			Draw.round(g, sx, y, 10, 10, 3, 0xFF000000 | rgb);
			hit(sx - 2, y - 2, 14, 14, mx -> write(field, holder, ChromaColour.Companion.special(
				cycling ? 8 : 0, 255, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF)), false);
		}
	}

	/** Registers something clickable inside the scrolling list, clipped to what shows. */
	private void hit(int x, int y, int w, int h, DoubleConsumer action, boolean drag) {
		int from = Math.max(y, listTop);
		int to = Math.min(y + h, listBottom);
		if (to > from) hits.add(new Hit(x, from, w, to - from, action, drag));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		// Later entries are drawn over earlier ones.
		for (Hit hit : hits.reversed()) {
			if (!hit.contains(event.x(), event.y())) continue;
			if (hit.drag()) dragging = hit;
			hit.action().accept(event.x());
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(event, dx, dy);
		dragging.action().accept(event.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (overNews(mouseX, mouseY)) {
			newsScroll = Math.clamp(newsScroll - scrollY * 24, 0, newsMax);
			return true;
		}
		scroll = Math.clamp(scroll - scrollY * 24, 0, maxScroll);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE && level != null) {
			closeLevel();
			return true;
		}
		if (event.key() == InputConstants.KEY_ESCAPE && picking) {
			picking = false;
			ConfigManager.save();
			return true;
		}
		if (event.key() == InputConstants.KEY_ESCAPE) {
			// The first press empties the search, the next one leaves.
			if (query.isEmpty()) onClose();
			else search.setValue("");
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Mc.setScreen(parent);
	}

	/** Also runs when another screen replaces this one, such as the HUD editor. */
	@Override
	public void removed() {
		SitePage.release();
		ConfigManager.save();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static Object read(Field field, Object holder) {
		try {
			return field.get(holder);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void write(Field field, Object holder, Object value) {
		try {
			field.set(holder, value);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}
}
