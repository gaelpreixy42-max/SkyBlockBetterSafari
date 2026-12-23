package dev.sbbs.mixin;

import dev.sbbs.client.WitherLordFlag;
import dev.sbbs.client.WitherLords;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(WitherRenderState.class)
public class WitherLordStateMixin implements WitherLordFlag {

	@Unique
	private WitherLords.Lord sbbs$lord;

	@Override
	public WitherLords.Lord sbbs$lord() {
		return sbbs$lord;
	}

	@Override
	public void sbbs$lord(WitherLords.Lord lord) {
		sbbs$lord = lord;
	}
}
