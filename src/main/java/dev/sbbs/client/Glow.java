package dev.sbbs.client;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.util.IdentityHashMap;
import java.util.Map;

/** The glowing layers of the mobs, which move: each has its frames beside it, played on the clock. */
final class Glow {

	private static final int FRAMES = 16;
	private static final long FRAME_MILLIS = 120;

	private static final Map<RenderType, RenderType[]> moving = new IdentityHashMap<>();

	private Glow() {
	}

	/** The glowing layer of this texture, its frames noted. */
	static RenderType eyes(Identifier texture) {
		RenderType still = RenderTypes.eyes(texture);
		moving.computeIfAbsent(still, k -> {
			String path = texture.getPath().replace("textures/entity/", "textures/entity/anim/").replace(".png", "_");
			RenderType[] frames = new RenderType[FRAMES];
			for (int i = 0; i < FRAMES; i++) {
				frames[i] = RenderTypes.eyes(Identifier.fromNamespaceAndPath(texture.getNamespace(), path + i + ".png"));
			}
			return frames;
		});
		return still;
	}

	/** What to draw now in place of a layer: its frame of the moment if it glows, itself if not. */
	static RenderType now(RenderType type) {
		RenderType[] frames = moving.get(type);
		if (frames == null || !ConfigManager.get().mobs.animatedTextures) return type;
		return frames[(int) (System.currentTimeMillis() / FRAME_MILLIS % FRAMES)];
	}
}
