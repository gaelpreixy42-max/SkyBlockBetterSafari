package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;

/**
 * The auras of the strongest mobs: a sigil turning on the ground, things rising from it, ribbons
 * circling and, for some, lightning. Only ornament, around mobs that are already in plain sight: it
 * is hidden by walls like anything else.
 */
public class AuraLayer extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {

	private static final float TAU = (float) (Math.PI * 2);

	/** What rises from the sigil. */
	private enum Rise {
		SHARDS, WISPS, FLAMES, SPARKS, DROPS, LEAVES, GLINTS, EMBERS
	}

	/**
	 * @param sigil the figure on the ground
	 * @param main its colour, and that of most of what moves
	 * @param hot the brighter colour at the heart of it
	 * @param ribbons how many ribbons circle the mob
	 * @param bolts whether lightning strikes about it
	 */
	private record Aura(String sigil, int main, int hot, Rise rise, int ribbons, boolean bolts, float reach) {
		Aura wide(float by) {
			return new Aura(sigil, main, hot, rise, ribbons, bolts, reach * by);
		}
	}

	private static final Aura VOID = new Aura("star", 0x9B30FF, 0xF0C8FF, Rise.SHARDS, 2, false, 1);
	private static final Aura SOUL = new Aura("runes", 0x18D8C8, 0xD8FFF8, Rise.WISPS, 2, false, 1);
	private static final Aura BLUE_FIRE = new Aura("runes", 0x1888FF, 0xD0F4FF, Rise.FLAMES, 1, false, 1);
	private static final Aura INFERNO = new Aura("cracks", 0xFF5A08, 0xFFE070, Rise.FLAMES, 0, false, 1);
	private static final Aura WITHER = new Aura("cracks", 0xD8260C, 0xFFA040, Rise.EMBERS, 2, false, 1);
	private static final Aura STORM = new Aura("swirl", 0x28B4FF, 0xF0FCFF, Rise.SPARKS, 1, true, 1);
	private static final Aura BLOOD = new Aura("swirl", 0xD80C24, 0xFF8890, Rise.DROPS, 2, false, 1);
	private static final Aura SILK = new Aura("web", 0xE81838, 0xFFE0E4, Rise.GLINTS, 0, false, 1.25f);
	private static final Aura VENOM = new Aura("web", 0x78D810, 0xE8FF90, Rise.DROPS, 0, false, 1.15f);
	private static final Aura GOLD = new Aura("sun", 0xFFB818, 0xFFF4B8, Rise.GLINTS, 2, false, 1);
	private static final Aura NATURE = new Aura("runes", 0x58B828, 0xD0FF80, Rise.LEAVES, 1, false, 1);


	public AuraLayer(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
		super(parent);
	}

	/** The aura of this kind of mob, or null if it has none. */
	private static Aura of(int kind) {
		int beast = kind - VoidlingFlag.BEAST;
		if (beast >= 0 && beast < VoidlingFlag.BEASTS) {
			return switch (beast) {
				case 0 -> SILK;
				case 3 -> VOID;
				case 4 -> WITHER.wide(1.2f);
				case 6 -> GOLD;
				case 9 -> NATURE;
				case 11 -> STORM;
				case 12 -> INFERNO;
				case 14 -> INFERNO.wide(1.5f);
				case 17 -> INFERNO.wide(1.35f);
				default -> null;
			};
		}
		if (kind == VoidlingFlag.SERAPH + 2 || kind == VoidlingFlag.SERAPH + 3) return VOID;
		if (kind == VoidlingFlag.REVENANT + 3 || kind == VoidlingFlag.REVENANT + 4 || kind == VoidlingFlag.MINI + 4) return SOUL;
		if (kind == VoidlingFlag.TARANTULA + 3) return VENOM;
		if (kind == VoidlingFlag.TARANTULA + 4) return SILK;
		if (kind == VoidlingFlag.DEMONLORD + 2 || kind == VoidlingFlag.DEMONLORD + 3) return INFERNO;
		if (kind == VoidlingFlag.MINI + 16) return BLUE_FIRE;
		if (kind == VoidlingFlag.SVEN + 3 || kind == VoidlingFlag.SVEN + 4 || kind == VoidlingFlag.MINI + 12
				|| kind == VoidlingFlag.BLOODFIEND + 3 || kind == VoidlingFlag.BLOODFIEND + 4) return BLOOD;
		if (kind == VoidlingFlag.MAGMA_BOSS) return INFERNO.wide(1.1f);
		if (kind == VoidlingFlag.ASHFANG || kind == VoidlingFlag.BARBARIAN_DUKE || kind == VoidlingFlag.BLADESOUL) return INFERNO;
		if (kind == VoidlingFlag.MAGE_OUTLAW) return VOID;
		return null;
	}

	private static Aura of(WitherLords.Lord lord) {
		return switch (lord) {
			case MAXOR -> VOID;
			case STORM -> STORM;
			case GOLDOR -> GOLD;
			case NECRON -> WITHER;
		};
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		if (state.isInvisible || !ConfigManager.get().mobs.auras) return;
		Aura aura = null;
		if (state instanceof WitherLordFlag lord && lord.sbbs$lord() != null) aura = of(lord.sbbs$lord());
		else if (state instanceof VoidlingFlag flag) aura = of(flag.sbbs$voidling());
		if (aura == null) return;
		float fade = state.deathTime > 0 ? 1 - state.deathTime / 14f : 1;
		if (fade <= 0) return;

		// The mob's feet, seen from the camera; drawn from there with the world's own axes, so that the
		// aura neither grows with the model nor turns with it.
		Vector3f feet = pose.last().pose().transformPosition(new Vector3f(0, 1.501f, 0));
		if (state instanceof WitherLordFlag lord && lord.sbbs$lord() == WitherLords.Lord.NECRON) {
			AuraBrush brush = new AuraBrush(nodes, feet.x, feet.y, feet.z);
			brush.fade = fade;
			necron(brush, state.ageInTicks);
			brush.flush();
			return;
		}

		float wide = Math.max(0.55f, Math.min(5, state.boundingBoxWidth * 0.95f)) * aura.reach;
		float tall = Math.max(1, Math.min(6, state.boundingBoxHeight)) * (aura.reach > 1.3f ? 1.2f : 1);
		float age = state.ageInTicks;
		// Small mobs get small things.
		float grain = 0.55f + 0.2f * Math.min(3, wide);
		AuraBrush brush = new AuraBrush(nodes, feet.x, feet.y, feet.z);
		brush.fade = fade;

		ground(brush, aura, wide, age);
		rising(brush, aura, wide, tall, grain, age);
		for (int i = 0; i < aura.ribbons; i++) ribbon(brush, aura, i, wide, tall, grain, age);
		if (aura.bolts) bolts(brush, aura, wide, tall, age);
		brush.flush();
	}

	/**
	 * The Voidling Extremist's own, drawn by {@link VoidlingAura}: the void's aura, and with it two
	 * strands winding up the body, great shards in orbit and a halo of runes over the head.
	 */
	static void extremist(AuraBrush brush, float age) {
		float wide = 0.9f;
		float tall = 2.9f;
		ground(brush, VOID, wide, age);
		// Fainter than on others: the great shards are there too, and the body must stay readable.
		float open = brush.fade;
		brush.fade = open * 0.55f;
		rising(brush, VOID, wide, tall, 1, age);
		brush.fade = open;
		ribbon(brush, VOID, 0, wide, tall, 1, age);
		ribbon(brush, VOID, 1, wide, tall, 1, age);

		for (int strand = 0; strand < 2; strand++) {
			float head = (age * 0.022f + strand * 0.5f) % 1;
			float[] before = null;
			for (int i = 0; i <= 22; i++) {
				float t = head - i * 0.022f;
				if (t < 0) break;
				float a = t * TAU * 2.2f + age * 0.07f + strand * TAU / 2;
				float r = 0.75f - 0.25f * (float) Math.sin(t * Math.PI);
				float left = 1 - i / 23f;
				float[] here = {(float) Math.cos(a) * r, t * 3.1f, (float) Math.sin(a) * r, 0.11f * left, left};
				if (before != null) brush.strip(before, here, VOID.main, VOID.hot, 1);
				else brush.card("glow", here[0], here[1], here[2], 0.22f, VOID.main, 0.9f);
				before = here;
			}
		}

		for (int i = 0; i < 4; i++) {
			float a = -age * 0.08f + i * TAU / 4;
			float x = (float) Math.cos(a) * 1.15f;
			float z = (float) Math.sin(a) * 1.15f;
			float y = 1.5f + 0.35f * (float) Math.sin(age * 0.105f + i * 1.9f);
			float tip = (float) Math.sin(age * 0.06f + i) * 0.3f;
			brush.card("glow", x, y, z, 0.36f, VOID.main, 0.7f);
			brush.card("shard", x, y, z, 0.17f, 0.36f, tip, 0, 1, VOID.main, 1);
			brush.card("shard", x, y, z, 0.08f, 0.2f, tip, 0, 1, VOID.hot, 1);
		}

		float beat = 0.5f + 0.5f * (float) Math.sin(age * 0.2f);
		brush.flat("ring", 3.35f, 0.55f + 0.04f * beat, 0, VOID.main, 1);
		brush.flat("runes", 3.36f, 0.62f, age * 0.09f, VOID.hot, 0.8f + 0.2f * beat);
		brush.card("glow", 0, 3.35f, 0, 0.45f, 0.2f, 0, 0, 1, VOID.main, 0.5f + 0.3f * beat);
	}

	/**
	 * Necron's own, the greatest of the four: a wider seal with a second one turning over it, three
	 * skulls circling as his three heads, red lightning, three ribbons and a burning crown. Kept
	 * open in the middle, so that he stays easy to see.
	 */
	private static void necron(AuraBrush brush, float age) {
		float wide = 1.45f;
		float tall = 3.6f;
		float beat = 0.5f + 0.5f * (float) Math.sin(age * 0.16f);
		int red = WITHER.main;
		int fire = WITHER.hot;

		brush.flat("sun", 0.03f, wide * 1.9f, -age * 0.008f, red, 0.6f);
		ground(brush, new Aura("cracks", red, fire, Rise.EMBERS, 0, false, 1), wide, age);
		brush.flat("runes", 0.06f, wide * 1.65f, age * 0.022f, fire, 0.45f + 0.25f * beat);

		rising(brush, WITHER, wide, tall, 1.1f, age);
		for (int i = 0; i < 3; i++) ribbon(brush, WITHER, i, wide, tall * 0.8f, 1.2f, age + i * 11);
		bolts(brush, WITHER, wide * 1.1f, tall, age);

		// Three skulls circle him, as many as his heads.
		for (int i = 0; i < 3; i++) {
			float a = age * 0.05f + i * TAU / 3;
			float x = (float) Math.cos(a) * wide * 1.35f;
			float z = (float) Math.sin(a) * wide * 1.35f;
			float y = 2.2f + 0.25f * (float) Math.sin(age * 0.1f + i * 2);
			int frame = ((int) (age / 2) + i) % 4;
			brush.card("glow", x, y, z, 0.42f, red, 0.7f);
			brush.card("flame", x, y + 0.24f, z, 0.17f, 0.36f, 0, frame / 4f, (frame + 1) / 4f, fire, 0.85f);
			brush.card("skull", x, y, z, 0.24f, 0xFFF0C0, 0.95f);
		}
		// His crown.
		brush.flat("ring", 4.45f, 0.8f + 0.05f * beat, 0, red, 0.9f);
		brush.flat("sun", 4.46f, 0.85f, age * 0.05f, fire, 0.65f + 0.2f * beat);
	}

	private static void ground(AuraBrush brush, Aura aura, float wide, float age) {
		float beat = 0.5f + 0.5f * (float) Math.sin(age * 0.11f);
		brush.flat("glow", 0.025f, wide * 1.55f, 0, aura.main, 0.35f + 0.15f * beat);
		brush.flat(aura.sigil, 0.035f, wide * 1.45f, age * 0.012f, aura.main, 0.75f + 0.2f * beat);
		// A smaller copy turning the other way, in the brighter colour.
		brush.flat(aura.sigil, 0.045f, wide * 0.8f, -age * 0.03f, aura.hot, 0.4f + 0.3f * beat);
		// A wave going out from the middle every few seconds.
		float wave = age * 0.018f % 1;
		brush.flat("runes", 0.055f, wide * (0.5f + 1.3f * wave), 0, aura.hot, 0.45f * (1 - wave) * (1 - wave));
		// Flames stand all round a fire.
		if (aura.rise == Rise.FLAMES) {
			int tongues = 14;
			for (int i = 0; i < tongues; i++) {
				float a = i * TAU / tongues + age * 0.004f;
				float high = wide * (0.3f + 0.12f * (float) Math.sin(age * 0.23f + i * 2.4f));
				int frame = ((int) (age / 2) + i) % 4;
				float x = (float) Math.cos(a) * wide * 1.2f;
				float z = (float) Math.sin(a) * wide * 1.2f;
				brush.card("flame", x, high, z, high * 0.42f, high, 0, frame / 4f, (frame + 1) / 4f, aura.main, 0.8f);
				brush.card("flame", x, high * 0.55f, z, high * 0.2f, high * 0.55f, 0, frame / 4f, (frame + 1) / 4f, aura.hot, 0.85f);
			}
		}
	}

	private static float chance(int of, int which) {
		double s = Math.sin(of * 127.1 + which * 311.7) * 43758.5453;
		return (float) (s - Math.floor(s));
	}

	private static void rising(AuraBrush brush, Aura aura, float wide, float tall, float grain, float age) {
		int count = aura.rise == Rise.SPARKS || aura.rise == Rise.GLINTS ? 26 : aura.rise == Rise.EMBERS ? 30 : 20;
		for (int i = 0; i < count; i++) {
			float speed = 0.009f + 0.008f * chance(i, 1);
			float t = (age * speed + chance(i, 2)) % 1;
			float shown = (float) Math.sin(Math.PI * t);
			float a = chance(i, 3) * TAU + age * (aura.rise == Rise.LEAVES ? 0.045f : 0.012f);
			float out = wide * (0.65f + 0.55f * chance(i, 4));
			float x = (float) Math.cos(a) * out;
			float z = (float) Math.sin(a) * out;
			float y = 0.1f + t * tall * 1.15f;
			float size = grain * (0.16f + 0.09f * chance(i, 5));
			int colour = i % 3 == 0 ? aura.hot : aura.main;
			switch (aura.rise) {
				case SHARDS -> brush.card("shard", x, y, z, size * 0.8f, size * 1.4f, (float) Math.sin(age * 0.05f + i) * 0.5f, 0, 1, colour, shown);
				case WISPS -> {
					brush.card("wisp", x, y, z, size * 1.1f, size * 2.6f, 0, 0, 1, aura.main, shown);
					brush.card("glow", x, y + size * 1.2f, z, size * 0.9f, size * 0.9f, 0, 0, 1, aura.hot, shown * 0.8f);
				}
				case FLAMES -> {
					int frame = ((int) (age / 2) + i) % 4;
					brush.card("flame", x * 0.9f, y, z * 0.9f, size * 0.9f * (1 - t * 0.5f), size * 1.7f * (1 - t * 0.5f), 0, frame / 4f, (frame + 1) / 4f, colour, shown);
				}
				case SPARKS -> brush.card("spark", x, y, z, size * 1.3f, size * 1.3f, age * 0.1f + i, 0, 1, colour,
					shown * ((int) (age / 2 + i * 3) % 4 == 0 ? 0.3f : 1));
				case DROPS -> brush.card("drop", x, 0.1f + (1 - t) * tall, z, size * 0.75f, size * 1.2f, 0, 0, 1, colour, shown);
				case LEAVES -> brush.card("leaf", x, y, z, size, size, age * 0.12f + i, 0, 1, colour, shown);
				case GLINTS -> {
					float twinkle = Math.max(0, (float) Math.sin(age * 0.25f + i * 2.1f));
					brush.card("spark", x, y, z, size * (0.6f + twinkle), size * (0.6f + twinkle), 0, 0, 1, colour, shown * (0.35f + 0.65f * twinkle));
				}
				case EMBERS -> {
					brush.card("glow", x, y, z, size * 0.6f, size * 0.6f, 0, 0, 1, colour, shown);
					if (i % 3 == 0) brush.card("smoke", x * 1.05f, y + size, z * 1.05f, size * 2.2f, size * 2.2f, t * 3, 0, 1, 0x241018, shown * 0.55f);
				}
			}
		}
	}

	/** A band of light going round, thick and bright at its head, thinning to nothing behind. */
	private static void ribbon(AuraBrush brush, Aura aura, int which, float wide, float tall, float grain, float age) {
		int steps = 24;
		float head = age * (0.085f + 0.02f * which) * (which % 2 == 0 ? 1 : -1) + which * 2.6f;
		float back = which % 2 == 0 ? -1 : 1;
		float[] before = null;
		for (int i = 0; i <= steps; i++) {
			float t = i / (float) steps;
			float a = head + back * t * 3.6f;
			float x = (float) Math.cos(a) * wide * 1.08f;
			float z = (float) Math.sin(a) * wide * 1.08f;
			float y = tall * (0.3f + 0.34f * which) + (float) Math.sin(a * 1.0f + which * 1.7f) * tall * 0.17f;
			float thick = grain * 0.2f * (1 - t * 0.85f);
			float[] here = {x, y, z, thick, (1 - t) * (1 - t * 0.4f)};
			if (before != null) brush.strip(before, here, aura.main, aura.hot, 1 - t);
			before = here;
		}
		float x = (float) Math.cos(head) * wide * 1.08f;
		float z = (float) Math.sin(head) * wide * 1.08f;
		float y = tall * (0.3f + 0.34f * which) + (float) Math.sin(head + which * 1.7f) * tall * 0.17f;
		brush.card("glow", x, y, z, grain * 0.42f, grain * 0.42f, 0, 0, 1, aura.main, 0.9f);
		brush.card("spark", x, y, z, grain * 0.32f, grain * 0.32f, age * 0.15f, 0, 1, aura.hot, 1);
	}

	private static void bolts(AuraBrush brush, Aura aura, float wide, float tall, float age) {
		for (int b = 0; b < 3; b++) {
			// Each strikes for a few ticks, then waits, somewhere else the next time.
			float clock = age + b * 5.7f;
			int turn = (int) (clock / 14);
			float since = clock - turn * 14;
			if (since > 5) continue;
			float a = chance(turn, b + 11) * TAU;
			float shown = since < 1 ? 1 : (5 - since) / 4;
			int jag = turn * 31 + b * 7 + (int) (since / 2);
			float[] before = null;
			for (int i = 0; i <= 7; i++) {
				float t = i / 7f;
				float out = wide * (0.75f + 0.5f * t) + (chance(jag + i, 2) - 0.5f) * wide * 0.35f;
				float turned = a + (chance(jag + i, 4) - 0.5f) * 0.45f;
				float[] here = {(float) Math.cos(turned) * out, tall * 1.15f * (1 - t) + 0.03f, (float) Math.sin(turned) * out,
					0.07f + 0.04f * (1 - t), shown};
				if (before != null) {
					brush.strip(before, here, aura.main, aura.hot, 1);
				}
				before = here;
			}
			brush.card("glow", before[0], 0.12f, before[2], 0.3f, 0.3f, 0, 0, 1, aura.hot, shown);
		}
	}
}
