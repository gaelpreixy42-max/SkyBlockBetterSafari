package dev.sbbs.compat;

import dev.sbbs.mixin.ContainerScreenAccessor;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Since 26.4 each slot has a widget that keeps its own place: this moves them to where the slots now are. */
public final class Slots {

	private Slots() {
	}

	public static void sync(AbstractContainerScreen<?> screen) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) screen;
		int left = at.sbbs$left();
		int top = at.sbbs$top();
		for (SlotGroup group : at.sbbs$groups()) {
			for (SlotWidget widget : group.children()) {
				widget.setPosition(widget.slot().x + left - 1, widget.slot().y + top - 1);
			}
			group.updateX(left);
		}
	}
}
