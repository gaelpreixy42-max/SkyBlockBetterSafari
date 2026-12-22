package dev.sbbs.mixin;

import dev.sbbs.client.items.RarityCircle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every item drawn on screen goes through here: chests, hotbar, the mod's own views. */
@Mixin(GuiGraphicsExtractor.class)
public class ItemDrawMixin {

	@Inject(method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
		at = @At("HEAD"))
	private void sbbs$rarity(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
		RarityCircle.behind((GuiGraphicsExtractor) (Object) this, stack, x, y);
	}

	/** After the item, so that the letter lies over it. */
	@Inject(method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
		at = @At("TAIL"))
	private void sbbs$letter(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
		RarityCircle.letter((GuiGraphicsExtractor) (Object) this, stack, x, y);
	}
}
