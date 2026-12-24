package dev.sbbs.mixin;

import dev.sbbs.client.NetherModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.renderer.entity.MushroomCowRenderer;
import net.minecraft.client.renderer.entity.state.MushroomCowRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the Mushroom Bull its hide; other mooshrooms keep theirs. */
@Mixin(MushroomCowRenderer.class)
public class MushroomCowRendererMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/MushroomCowRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(MushroomCowRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (state instanceof VoidlingFlag flag && !state.isBaby && flag.sbbs$voidling() == VoidlingFlag.MUSHROOM_BULL) {
			ci.setReturnValue(NetherModel.skin(flag.sbbs$voidling()));
		}
	}
}
