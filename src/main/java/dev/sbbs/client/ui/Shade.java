package dev.sbbs.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sbbs.client.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Light or dark, for what the mod draws around an inventory.
 *
 * <p>Left to itself it follows the resource pack: the picture of the game's chest screen is
 * looked at, and a pale one means light.
 */
public final class Shade {

	private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");

	private static boolean packLight;
	private static Object packSeen;
	private static long checkedAt;

	private Shade() {
	}

	public static boolean light() {
		return switch (ConfigManager.get().menus.appearance) {
			case 1 -> false;
			case 2 -> true;
			default -> packLight();
		};
	}

	private static boolean packLight() {
		long now = System.currentTimeMillis();
		if (now - checkedAt < 1000) return packLight;
		checkedAt = now;
		Resource resource = Minecraft.getInstance().getResourceManager().getResource(CHEST).orElse(null);
		// A reload of the packs makes new resources, so the picture is only read again then.
		if (resource == null || resource.source() == packSeen) return packLight;
		packSeen = resource.source();
		try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
			long sum = 0;
			long count = 0;
			// The part of the picture a double chest uses.
			for (int x = 0; x < image.getWidth() * 176 / 256; x++) {
				for (int y = 0; y < image.getHeight() * 222 / 256; y++) {
					int pixel = image.getPixel(x, y);
					if (pixel >>> 24 < 128) continue;
					sum += ((pixel >> 16 & 255) * 3 + (pixel >> 8 & 255) * 6 + (pixel & 255)) / 10;
					count++;
				}
			}
			// A see-through screen says nothing about the pack; dark suits it.
			packLight = count > 0 && sum / count > 128;
		} catch (IOException | RuntimeException unreadable) {
			packLight = false;
		}
		return packLight;
	}

	public static int pick(int dark, int light) {
		return light() ? light : dark;
	}

	/** What a see-through layer is made of to stand out from the background. */
	public static int base() {
		return pick(0xFFFFFF, 0x000000);
	}

	/** A name's colour, deepened where a pale background would swallow it. */
	public static int ink(int colour) {
		return light() ? Draw.mix(colour, 0xFF000000, 0.45f) : colour;
	}

	/** How solid a see-through layer is: black on grey needs more than white on dark to be seen. */
	public static float layer(float alpha) {
		return light() ? Math.min(1f, alpha * 1.8f) : alpha;
	}

	/** An accent darkened until it reads on grey, a white one included. */
	private static int deep(int colour) {
		return Draw.mix(colour, 0xFF1C1F2A, 0.68f);
	}

	/** The chosen theme, or its grey counterpart with the same accents. */
	public static Theme theme() {
		if (Fancy.on()) return Fancy.theme();
		Theme theme = Theme.current();
		if (!light()) return theme;
		return new Theme(0xB9BCC5, 0xA9ADB8, 0x8F94A3, 0x50566A, deep(theme.accent()), deep(theme.accent2()),
			0xFF0F1118, 0xFF2A2E3C, true);
	}

	/** Dark letters go without the shadow, which only muddies them. */
	public static void text(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int colour) {
		g.text(font, text, x, y, colour, !light());
	}

	public static void centred(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int colour) {
		text(g, font, text, x - font.width(text) / 2, y, colour);
	}
}
