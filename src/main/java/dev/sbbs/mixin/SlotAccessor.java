package dev.sbbs.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the storage view put a chest's slots where it draws them. */
@Mixin(Slot.class)
public interface SlotAccessor {

	@Mutable
	@Accessor("x")
	void sbbs$setX(int x);

	@Mutable
	@Accessor("y")
	void sbbs$setY(int y);
}
