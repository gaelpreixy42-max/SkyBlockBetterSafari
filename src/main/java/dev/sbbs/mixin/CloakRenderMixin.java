package dev.sbbs.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.sbbs.client.WitherCloak;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves the Creeper Veil's creepers undrawn while SBBS draws the veil itself. */
@Mixin(EntityRenderDispatcher.class)
public class CloakRenderMixin {

	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean sbbs$cloak(boolean shown, @Local(argsOnly = true) Entity entity) {
		return shown && !WitherCloak.hides(entity);
	}
}
