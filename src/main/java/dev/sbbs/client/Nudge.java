package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Two faces lying in the very same plane flicker, each winning in turn. Every piece is therefore
 * drawn a hair larger than and aside from the one before it: too little to be seen, enough for one
 * face to stay in front.
 */
final class Nudge {

	private static int count;

	private Nudge() {
	}

	/** Called as a layer starts, so that a piece is nudged the same way from one frame to the next. */
	static void start() {
		count = 0;
	}

	/** To be called inside the piece's own push and pop, once it is in its place. */
	static void apart(PoseStack pose) {
		int step = count++ % 13;
		float aside = 0.00004f * (step + 1);
		pose.translate(aside, aside * 0.8f, aside * 0.6f);
		float grown = 1.003f + 0.0015f * step;
		pose.scale(grown, grown, grown);
	}
}
