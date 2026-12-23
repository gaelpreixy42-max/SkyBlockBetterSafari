package dev.sbbs.mixin;

import dev.sbbs.client.VoidlingAura;
import dev.sbbs.client.VoidlingFlag;
import dev.sbbs.client.WitherLordFlag;
import dev.sbbs.client.WitherLords;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the render states of the mobs that have a look of their own. */
@Mixin(LivingEntityRenderer.class)
public class VoidlingExtractMixin {

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
		at = @At("TAIL"))
	private void sbbs$voidling(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
		// Set every time: states are used again for other mobs.
		if (state instanceof VoidlingFlag flag) flag.sbbs$voidling(VoidlingAura.modelOf(entity));
		if (state instanceof WitherLordFlag lord) lord.sbbs$lord(WitherLords.of(entity));
	}
}
