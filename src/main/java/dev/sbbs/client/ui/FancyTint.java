package dev.sbbs.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sbbs.compat.Textures;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;

/**
 * The fancy wallpapers in another colour: every pixel's hue is turned by as much as the accent
 * differs from the picture's own, and its saturation follows the accent's. With a second accent the
 * picture goes from one colour on the left to the other on the right, a little slanted. The
 * pictures are made once for a choice of colours and kept until it changes.
 */
final class FancyTint {

	private static final Identifier SHARP = Identifier.fromNamespaceAndPath("sbbs", "fancy/tinted");
	private static final Identifier FROSTED = Identifier.fromNamespaceAndPath("sbbs", "fancy/tinted_blur");

	private static String made = "";
	private static boolean hasSharp;
	private static boolean hasFrosted;

	private FancyTint() {
	}

	/** The picture for this colour: the game's own while the accent is the default one. */
	static Identifier picture(Identifier stock, Identifier stockFrosted, boolean light, int accent, int second,
		boolean frost, boolean skyblock) {
		if (accent == 0) return frost ? stockFrosted : stock;
		String key = light + " " + skyblock + " " + accent + " " + second;
		if (!key.equals(made)) {
			made = key;
			release();
			NativeImage sharp = make(stock, light, accent, second, skyblock);
			NativeImage frosted = make(stockFrosted, light, accent, second, skyblock);
			if (sharp != null) Textures.register(SHARP, sharp, true);
			if (frosted != null) Textures.register(FROSTED, frosted, true);
			hasSharp = sharp != null;
			hasFrosted = frosted != null;
		}
		boolean own = frost ? hasFrosted : hasSharp;
		return !own ? (frost ? stockFrosted : stock) : frost ? FROSTED : SHARP;
	}

	private static void release() {
		if (hasSharp) Textures.release(SHARP);
		if (hasFrosted) Textures.release(FROSTED);
		hasSharp = false;
		hasFrosted = false;
	}

	private static NativeImage make(Identifier stock, boolean light, int accent, int second, boolean skyblock) {
		var resource = Minecraft.getInstance().getResourceManager().getResource(stock).orElse(null);
		if (resource == null) return null;
		try (InputStream in = resource.open()) {
			NativeImage image = NativeImage.read(in);
			float[] target = java.awt.Color.RGBtoHSB(accent >> 16 & 255, accent >> 8 & 255, accent & 255, null);
			// The hue and the saturation the pictures have, which is what the accent replaces.
			float ownHue = skyblock ? (light ? 355 / 360f : 349 / 360f) : light ? 43 / 360f : 205 / 360f;
			float ownSaturation = skyblock ? (light ? 0.55f : 0.9f) : light ? 0.75f : 0.8f;
			float[] other = second == 0 ? target
				: java.awt.Color.RGBtoHSB(second >> 16 & 255, second >> 8 & 255, second & 255, null);
			float shift = target[0] - ownHue;
			float scale = Math.min(1.4f, target[1] / ownSaturation);
			// The shortest way round the colour wheel from the first hue to the second.
			float turn = other[0] - target[0];
			turn -= Math.round(turn);
			float otherScale = Math.min(1.4f, other[1] / ownSaturation);
			float[] hsb = new float[3];
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					int pixel = image.getPixel(x, y);
					java.awt.Color.RGBtoHSB(pixel >> 16 & 255, pixel >> 8 & 255, pixel & 255, hsb);
					float along = x / (float) image.getWidth() * 0.8f + y / (float) image.getHeight() * 0.2f;
					// Flat near both ends, so that each colour is seen as it was picked.
					float part = Math.clamp((along - 0.2f) / 0.6f, 0f, 1f);
					part = part * part * (3 - 2 * part);
					float hue = hsb[0] + shift + turn * part;
					hue -= (float) Math.floor(hue);
					float saturation = Math.min(1f, hsb[1] * (scale + (otherScale - scale) * part));
					image.setPixel(x, y, 0xFF000000 | java.awt.Color.HSBtoRGB(hue, saturation, hsb[2]) & 0xFFFFFF);
				}
			}
			return image;
		} catch (IOException | RuntimeException unreadable) {
			return null;
		}
	}
}
