package dev.sbbs.mixin;

import dev.sbbs.client.GhoulModel;
import dev.sbbs.client.LapisModel;
import dev.sbbs.client.MinerModel;
import dev.sbbs.client.RevenantModel;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.renderer.entity.AbstractZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Revenant Horror's, a ghoul's, the Lapis or the Miner Zombie's skin, in place of the zombie's. */
@Mixin(AbstractZombieRenderer.class)
public class RevenantSkinMixin {

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)Lnet/minecraft/resources/Identifier;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$skin(ZombieRenderState state, CallbackInfoReturnable<Identifier> ci) {
		if (!(state instanceof VoidlingFlag flag)) return;
		net.minecraft.resources.Identifier mini = dev.sbbs.client.MinibossModel.skin(flag.sbbs$voidling());
		if (mini != null) {
			ci.setReturnValue(mini);
			return;
		}
		int tier = flag.sbbs$voidling() - VoidlingFlag.REVENANT + 1;
		if (tier >= 1 && tier <= RevenantModel.TIERS) ci.setReturnValue(RevenantModel.skin(tier));
		int ghoul = flag.sbbs$voidling() - VoidlingFlag.GHOUL + 1;
		if (ghoul >= 1 && ghoul <= GhoulModel.KINDS) ci.setReturnValue(GhoulModel.skin(ghoul));
		if (flag.sbbs$voidling() == VoidlingFlag.LAPIS) ci.setReturnValue(LapisModel.SKIN);
		if (flag.sbbs$voidling() == VoidlingFlag.MINER) ci.setReturnValue(MinerModel.ZOMBIE_SKIN);
	}
}
