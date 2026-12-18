package dev.sbbs.client.items;

import dev.sbbs.client.ui.Shade;
import dev.sbbs.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The buttons the player added to a custom menu with the layout editor, for the menus that are not laid out button by button. */
final class SkyExtras {

	private static long clickedAt;

	private SkyExtras() {
	}

	/** Draws them over the window; also notes the window's size for the editor. */
	static void draw(String key, GuiGraphicsExtractor g, int left, int top, int width, int height, int mouseX, int mouseY) {
		SkyLayouts.Menu data = SkyLayouts.menu(key);
		if (data.width != width || data.height != height) {
			data.width = width;
			data.height = height;
			SkyLayouts.save();
		}
		Theme theme = Shade.theme();
		for (SkyLayouts.Entry e : data.entries.values()) {
			if (!e.custom) continue;
			SkyView.face(g, Minecraft.getInstance().font, theme, left + e.x, top + e.y, e.w, e.h, SkyLayouts.icon(e.icon),
				e.label == null ? "" : e.label, SkyView.within(mouseX, mouseY, left + e.x, top + e.y, e.w, e.h), theme.accent());
		}
	}

	/** Runs the command of the button under the mouse, if any; returns whether the click was on one. */
	static boolean click(String key, int left, int top, double mx, double my) {
		for (SkyLayouts.Entry e : SkyLayouts.menu(key).entries.values()) {
			if (!e.custom || !SkyView.within(mx, my, left + e.x, top + e.y, e.w, e.h)) continue;
			String text = "command".equals(e.action) ? SkyLayouts.command(e.target) : "";
			var connection = Minecraft.getInstance().getConnection();
			long now = System.currentTimeMillis();
			if (connection != null && !text.isEmpty() && now - clickedAt >= 200) {
				clickedAt = now;
				connection.sendCommand(text);
			}
			return true;
		}
		return false;
	}

	static void tooltip(String key, GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY) {
		for (SkyLayouts.Entry e : SkyLayouts.menu(key).entries.values()) {
			if (!e.custom || !SkyView.within(mouseX, mouseY, left + e.x, top + e.y, e.w, e.h)) continue;
			String text = "command".equals(e.action) ? "Runs /" + SkyLayouts.command(e.target) : e.label == null ? "" : e.label;
			if (text.isEmpty()) return;
			g.nextStratum();
			g.setTooltipForNextFrame(Minecraft.getInstance().font, Component.literal(text), mouseX, mouseY);
			return;
		}
	}
}
