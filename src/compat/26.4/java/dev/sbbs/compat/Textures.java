package dev.sbbs.compat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashMap;
import java.util.Map;

/** Pictures made while playing. */
public final class Textures {

	private static final Map<Identifier, NativeImage> KEPT = new HashMap<>();

	private Textures() {
	}

	/** Makes the image available to draw under this name. */
	public static void register(Identifier id, NativeImage image, boolean blur) {
		release(id);
		KEPT.put(id, image);
		TextureMetadataSection meta = new TextureMetadataSection(blur, true, MipmapStrategy.AUTO, 0.0F);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new TextureProvider2d() {
			@Override
			public TextureContents prepareState(ResourceManager resources, Identifier identifier) {
				// The game closes what it is handed once it has made the texture.
				NativeImage copy = new NativeImage(image.getWidth(), image.getHeight(), false);
				copy.copyFrom(image);
				return new TextureContents(copy, meta);
			}
		});
	}

	public static void release(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
		NativeImage old = KEPT.remove(id);
		if (old != null) old.close();
	}
}
