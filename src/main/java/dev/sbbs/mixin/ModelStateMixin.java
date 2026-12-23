package dev.sbbs.mixin;

import dev.sbbs.client.VoidlingFlag;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Room on every living mob's render state for which of SBBS's looks it is to have. */
@Mixin(LivingEntityRenderState.class)
public class ModelStateMixin implements VoidlingFlag {

	@Unique
	private int sbbs$model;

	@Override
	public int sbbs$voidling() {
		return sbbs$model;
	}

	@Override
	public void sbbs$voidling(int kind) {
		sbbs$model = kind;
	}
}
