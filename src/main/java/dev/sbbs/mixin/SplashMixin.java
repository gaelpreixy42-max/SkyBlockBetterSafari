package dev.sbbs.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.resources.SplashManager;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The yellow line beside the logo on the title screen. The whole method is wrapped rather than
 * injected into: other mods return their own splash from its start, which an injection at the
 * end would never see. Left alone where the game shows none.
 */
@Mixin(SplashManager.class)
public class SplashMixin {

	@WrapMethod(method = "getSplash")
	private SplashRenderer sbbs$splash(Operation<SplashRenderer> original) {
		SplashRenderer splash = original.call();
		if (splash == null) return null;
		return new SplashRenderer(Component.literal("Zaneku: best SkyBlock player?").withColor(0xFFFF00));
	}
}
