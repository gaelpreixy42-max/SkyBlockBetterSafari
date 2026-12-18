package dev.sbbs.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.world.entity.LivingEntity;

/** A character turning to the mouse, as the inventory draws it. */
public final class Portrait {

	private Portrait() {
	}

	public static void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, float offset,
							int mouseX, int mouseY, LivingEntity entity) {
		EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, offset, entity);
	}
}
