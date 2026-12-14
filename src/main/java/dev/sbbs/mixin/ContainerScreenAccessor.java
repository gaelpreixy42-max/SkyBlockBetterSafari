package dev.sbbs.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where an open inventory sits on screen, for the item list and its search. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {

	@Accessor("leftPos")
	int sbbs$left();

	@Accessor("topPos")
	int sbbs$top();

	@Accessor("imageWidth")
	int sbbs$imageWidth();
}
