package dev.sbbs.compat;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Before 26.4 a slot's place is read from the slot itself, so there is nothing to bring up to date. */
public final class Slots {

	private Slots() {
	}

	public static void sync(AbstractContainerScreen<?> screen) {
	}
}
