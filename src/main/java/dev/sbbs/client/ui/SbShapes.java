package dev.sbbs.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Rounded shapes of any size from one small picture. */
public final class SbShapes {

	private SbShapes() {
	}

	/** The corners keep their size, the rest stretches. */
	public static void nine(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int corner,
		int size, int colour) {
		int part = size / 3;
		int[] xs = {x, x + corner, x + w - corner};
		int[] ws = {corner, w - 2 * corner, corner};
		int[] ys = {y, y + corner, y + h - corner};
		int[] hs = {corner, h - 2 * corner, corner};
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				g.blit(RenderPipelines.GUI_TEXTURED, texture, xs[i], ys[j], i * part, j * part, ws[i], hs[j],
					part, part, size, size, colour);
			}
		}
	}
}
