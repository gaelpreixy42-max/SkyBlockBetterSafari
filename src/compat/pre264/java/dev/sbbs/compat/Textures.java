package dev.sbbs.compat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Pictures made while playing. */
public final class Textures {

	private Textures() {
	}

	/** Makes the image available to draw under this name; the game owns it from then on. */
	public static void register(Identifier id, NativeImage image, boolean blur) {
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "SBBS " + id, image));
	}

	public static void release(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
	}
}
