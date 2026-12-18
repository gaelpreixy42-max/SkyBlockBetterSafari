package dev.sbbs.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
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

	@Accessor("imageHeight")
	int sbbs$imageHeight();

	@Accessor("leftPos")
	void sbbs$setLeft(int left);

	@Accessor("topPos")
	void sbbs$setTop(int top);

	@Mutable
	@Accessor("imageWidth")
	void sbbs$setImageWidth(int width);

	@Mutable
	@Accessor("imageHeight")
	void sbbs$setImageHeight(int height);
}
