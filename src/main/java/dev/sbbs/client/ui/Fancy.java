package dev.sbbs.client.ui;

import com.mojang.blaze3d.platform.Window;
import dev.sbbs.client.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * The "fancy" look of the menus: each window is a see-through picture that drifts, with cards of
 * frosted glass on it, gold in light and blue in dark.
 *
 * <p>The frost is not worked out while playing: a blurred copy of each picture is kept, and a card
 * shows the part of it that lies behind.
 */
public final class Fancy {

	private static final int WIDTH = 960;
	private static final int HEIGHT = 540;
	/** The radius of the window's corners, in interface pixels. */
	private static final int ROUND = 8;
	private static final int FADE_MILLIS = 450;
	/** Longer than this without a window and the next one fades in again. */
	private static final long GAP_MILLIS = 300;

	private static final Identifier LIGHT = texture("light");
	private static final Identifier LIGHT_BLUR = texture("light_blur");
	private static final Identifier DARK = texture("dark");
	private static final Identifier DARK_BLUR = texture("dark_blur");
	private static final Identifier SKY = texture("skyblock");
	private static final Identifier SKY_BLUR = texture("skyblock_blur");
	private static final Identifier SKY_LIGHT = texture("skyblock_light");
	private static final Identifier SKY_LIGHT_BLUR = texture("skyblock_light_blur");
	private static final Identifier EDGE = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/menu/panel_edge.png");
	private static final Identifier SHADOW = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/menu/shadow.png");

	private static long shownAt;
	private static long drawnAt;
	/** Where the window's picture lies, in the screen's own pixels; the cards frost the same one. */
	private static int pictureX;
	private static int pictureY;
	private static int pictureWidth = 1;
	private static int pictureHeight = 1;
	private static float fade = 1f;
	private static final Map<Integer, float[]> HOVER = new HashMap<>();

	private Fancy() {
	}

	private static Identifier texture(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/gui/fancy/" + name + ".png");
	}

	public static boolean on() {
		return ConfigManager.get().menus.fancy;
	}

	/** The red the menus wear until another accent is picked (the stored value is 0 then). */
	private static final int DEFAULT_ACCENT = 0xFFFF4D5E;

	/** The accent in use: the one the player chose, or the default red. */
	public static int chosen() {
		int stored = ConfigManager.get().menus.fancyAccent;
		return stored == 0 ? DEFAULT_ACCENT : stored;
	}

	/** The second colour of a gradient, or 0 when there is one colour only. */
	public static int second() {
		int stored = ConfigManager.get().menus.fancyAccent2;
		return stored == 0 ? 0 : stored | 0xFF000000;
	}

	/**
	 * How much of what lies behind the menu's contents is left: 1 unless see-through is on. The
	 * wallpaper, its shadow, its tints and the dimming of the game all follow it.
	 */
	public static float opacity() {
		var menus = ConfigManager.get().menus;
		return menus.fancy && menus.fancyTransparent
			? 1f - Math.clamp(menus.wallpaperTransparency, 0, 90) / 100f : 1f;
	}

	/** Whether the game's own dimming behind a menu gives way to a lighter one of ours. */
	public static boolean seeThrough() {
		return on() && ConfigManager.get().menus.fancyTransparent;
	}

	/** Whether the red-and-black SkyBlock wallpaper is the one in use. */
	public static boolean skyblock() {
		return ConfigManager.get().menus.fancyWallpaper == 1;
	}

	/** The accent as it is drawn on a panel, chosen or not. */
	public static int base() {
		int chosen = chosen();
		if (chosen != 0) return chosen | 0xFF000000;
		return Shade.light() ? 0xFFB8860B : 0xFF34C3E8;
	}

	/** The line round a window and its cards. */
	private static int edge() {
		return Shade.light() ? 0xFFFFFFFF : Draw.mix(base(), 0xFFFFFFFF, 0.3f);
	}

	/** What the window is tinted with: nearly black or white, with a trace of the accent. */
	private static int deep() {
		return Shade.light() ? Draw.mix(0xFFFFFDF8, base(), 0.06f) : Draw.mix(0xFF020A16, base(), 0.1f);
	}

	public static Theme theme() {
		int base = base();
		if (Shade.light()) {
			// A chosen colour is darkened until it reads on pale glass.
			int accent = chosen() == 0 ? 0xFF8A5D00 : Draw.mix(base, 0xFF241D12, 0.45f);
			int accent2 = chosen() == 0 ? 0xFFD8AA3E : Draw.mix(base, 0xFFFFFFFF, 0.25f);
			if (second() != 0) accent2 = Draw.mix(second(), 0xFF241D12, 0.45f);
			return new Theme(0xFFFDF8, 0xF4EFE3, 0xF3EAD8, 0xDED2B8, accent, accent2, 0xFF241D12, 0xFF524934, true);
		}
		int accent2 = chosen() == 0 ? 0xFFC4F0FB : Draw.mix(base, 0xFFFFFFFF, 0.75f);
		if (second() != 0) accent2 = second();
		return new Theme(0x061221, 0x02060C, 0x0A1A30, 0x15426B, base, accent2, 0xFFF2FAFF, 0xFFBCD8EE, true);
	}

	private static Identifier picture(boolean light, boolean frost) {
		if (skyblock()) {
			return FancyTint.picture(light ? SKY_LIGHT : SKY, light ? SKY_LIGHT_BLUR : SKY_BLUR, light, chosen(), second(), frost, true);
		}
		return FancyTint.picture(light ? LIGHT : DARK, light ? LIGHT_BLUR : DARK_BLUR, light, chosen(), second(), frost, false);
	}

	/** A button or a box, in the fancy look or not. */
	public static int surface(int dark, int light) {
		int colour = Shade.pick(dark, light);
		if (!on()) return colour;
		return Shade.light()
			? Draw.mix(colour, 0xFFFFFDF8, 0.8f) & 0xFFFFFF | 0xD0000000
			: Draw.mix(colour, Draw.mix(0xFF040E1C, base(), 0.25f), 0.5f) & 0xFFFFFF | 0xB0000000;
	}

	/** How far a button has lit up, from 0 to 1: it follows the mouse smoothly. */
	public static float hover(int key, boolean over) {
		long now = System.currentTimeMillis();
		float[] state = HOVER.computeIfAbsent(key, k -> new float[2]);
		// The time is kept as what has passed since the window came up, which a float holds exactly.
		float step = state[1] == 0 ? 0f : Math.min(1f, (now - shownAt - state[1]) / 130f);
		state[0] = Math.clamp(state[0] + (over ? step : -step), 0f, 1f);
		state[1] = now - shownAt;
		return state[0];
	}

	/** The window: the game stays visible through it. */
	public static void window(GuiGraphicsExtractor g, int left, int top, int width, int height) {
		long now = System.currentTimeMillis();
		if (now - drawnAt > GAP_MILLIS) {
			shownAt = now;
			HOVER.clear();
		}
		drawnAt = now;
		float since = Math.min(1f, (now - shownAt) / (float) FADE_MILLIS);
		fade = 1f - (1f - since) * (1f - since) * (1f - since);
		boolean light = Shade.light();

		Window window = Minecraft.getInstance().getWindow();
		float scale = (float) window.getGuiScale();
		int px = Math.round(left * scale);
		int py = Math.round(top * scale);
		int w = Math.round(width * scale);
		int h = Math.round(height * scale);
		// A little larger than the window, so that it can drift and follow the mouse.
		float cover = Math.max(w / (float) WIDTH, h / (float) HEIGHT) * 1.2f;
		pictureWidth = Math.round(WIDTH * cover);
		pictureHeight = Math.round(HEIGHT * cover);
		double turn = (now % 30_000) / 30_000.0 * Math.PI * 2;
		double mouseX = window.getScreenWidth() == 0 ? 0 : Minecraft.getInstance().mouseHandler.xpos() / window.getScreenWidth() - 0.5;
		double mouseY = window.getScreenHeight() == 0 ? 0 : Minecraft.getInstance().mouseHandler.ypos() / window.getScreenHeight() - 0.5;
		pictureX = px + (int) Math.round((w - pictureWidth) * (0.5 + 0.3 * Math.sin(turn) + 0.3 * Math.clamp(mouseX, -0.5, 0.5)));
		pictureY = py + (int) Math.round((h - pictureHeight) * (0.5 + 0.3 * Math.cos(turn) + 0.3 * Math.clamp(mouseY, -0.5, 0.5)));

		SbShapes.nine(g, SHADOW, left - 11, top - 11, width + 22, height + 22, 16, 192,
			Draw.alpha(0xFF000000, (light ? 0.4f : 0.7f) * opacity() * fade));
		rounded(g, picture(light, false), left, top, width, height,
			Draw.alpha(0xFFFFFFFF, (light ? 0.86f : 0.84f) * opacity() * fade),
			Draw.alpha(deep(), (light ? 0.3f : 0.25f) * opacity() * fade));
		SbShapes.nine(g, EDGE, left, top, width, height, 8, 96,
			Draw.alpha(edge(), (light ? 0.9f : 0.35f) * fade));
		sheen(g, now, left, top, width, Draw.alpha(theme().accent2(), 0.8f * fade));
	}

	/** A card of frosted glass on the window; the colour says how it is tinted and how much. */
	public static void card(GuiGraphicsExtractor g, int left, int top, int width, int height, int colour) {
		boolean light = Shade.light();
		float strength = (colour >>> 24) / 255f;
		int tint = light
			? Draw.alpha(Draw.mix(colour | 0xFF000000, 0xFFFFFFFF, 0.8f), (0.25f + 0.33f * strength) * opacity() * fade)
			: Draw.alpha(Draw.mix(colour | 0xFF000000, base(), 0.1f), (0.2f + 0.4f * strength) * opacity() * fade);
		rounded(g, picture(light, true), left, top, width, height, Draw.alpha(0xFFFFFFFF, 0.9f * opacity() * fade), tint);
		SbShapes.nine(g, EDGE, left, top, width, height, 8, 96,
			Draw.alpha(edge(), (light ? 0.75f : 0.18f) * fade));
	}

	/** A rounded piece of a picture with a tint over it, drawn in the screen's own pixels. */
	private static void rounded(GuiGraphicsExtractor g, Identifier picture, int left, int top, int width, int height,
		int solid, int tint) {
		float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		int px = Math.round(left * scale);
		int py = Math.round(top * scale);
		int w = Math.round(width * scale);
		int h = Math.round(height * scale);
		int radius = Math.min(Math.round(ROUND * scale), h / 2);
		g.pose().pushMatrix();
		g.pose().scale(1f / scale, 1f / scale);
		// The rounded ends a line at a time, the middle in one piece.
		for (int line = 0; line < radius; line++) {
			double up = radius - line - 0.5;
			int in = (int) Math.round(radius - Math.sqrt(radius * radius - up * up));
			strip(g, picture, px + in, py + line, w - 2 * in, 1, solid, tint);
			strip(g, picture, px + in, py + h - 1 - line, w - 2 * in, 1, solid, tint);
		}
		strip(g, picture, px, py + radius, w, h - 2 * radius, solid, tint);
		g.pose().popMatrix();
	}

	private static void strip(GuiGraphicsExtractor g, Identifier picture, int px, int py, int w, int h, int solid, int tint) {
		if (w <= 0 || h <= 0) return;
		g.blit(RenderPipelines.GUI_TEXTURED, picture, px, py, px - pictureX, py - pictureY, w, h,
			pictureWidth, pictureHeight, solid);
		g.fill(px, py, px + w, py + h, tint);
	}

	/** A short gleam that runs along the top of the window. */
	private static void sheen(GuiGraphicsExtractor g, long now, int left, int top, int width, int colour) {
		int length = 70;
		int from = left - length + (int) ((now % 7000) / 7000f * (width + length));
		float strength = (colour >>> 24) / 255f;
		for (int i = 0; i < length; i += 2) {
			int x = from + i;
			if (x < left + ROUND || x + 2 > left + width - ROUND) continue;
			g.fill(x, top, x + 2, top + 1, Draw.alpha(colour, strength * (float) Math.sin(Math.PI * i / length)));
		}
	}
}
