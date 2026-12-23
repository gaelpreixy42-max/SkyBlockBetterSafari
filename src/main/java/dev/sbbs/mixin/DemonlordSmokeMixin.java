package dev.sbbs.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.sbbs.client.VoidlingAura;
import dev.sbbs.client.VoidlingFlag;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The blaze's smoke would bury the Inferno Demonlord's own model, so he goes without it. */
@Mixin(Blaze.class)
public class DemonlordSmokeMixin {

	@WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean sbbs$smoke(Level level, ParticleOptions particle, double x, double y, double z,
			double dx, double dy, double dz) {
		return VoidlingAura.modelOf((Blaze) (Object) this) < VoidlingFlag.DEMONLORD;
	}
}
