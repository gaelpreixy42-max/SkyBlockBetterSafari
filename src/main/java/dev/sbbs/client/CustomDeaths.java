package dev.sbbs.client;

import static dev.sbbs.client.WitherCloak.easeOut;
import static dev.sbbs.client.WitherCloak.mix;
import static dev.sbbs.client.WitherCloak.noise;

/**
 * The deaths, drawn like the auras: a flash, a sigil opening under the mob, a wave along the ground,
 * and then something of its own for each family, in its colours.
 */
final class CustomDeaths {

	enum Style {
		/** Not one of ours: the plain burst. */
		BASIC(850),
		EXTREMIST(1100),
		FANATIC(1600),
		MAXOR(1600),
		STORM(1600),
		GOLDOR(1800),
		NECRON(2500),
		SERAPH(1900),
		REVENANT(1900),
		TARANTULA(1800),
		DEMONLORD(1900),
		SVEN(1900),
		BLOODFIEND(1900),
		/** Short: ghouls die by the dozen. */
		GHOUL(900),
		ZEALOT(1000),
		CRIMSON(1100),
		LAPIS(1000),
		OLD_WOLF(1200),
		MINIBOSS(1700),
		NETHER(1500),
		RADICAL(1300),
		MANIAC(1300),
		SLAYER(1400),
		BEAST(1700);

		final long millis;

		Style(long millis) {
			this.millis = millis;
		}
	}

	private static final float TAU = (float) (Math.PI * 2);
	private static final int[] TIER_COLOURS = {0x8F5CFF, 0x3FB0FF, 0xE03CF0, 0xFF2F5E};

	/** One death at one moment: the brush, how far through it is, and how large the mob was. */
	private record Fx(AuraBrush b, float t, float age, int seed, float height, float wide) {

		float out(float from, float length) {
			return (float) easeOut(Math.max(0, Math.min(1, (t - from) / length)));
		}

		float rand(int i, int which) {
			return (float) Math.abs(noise(i, seed, which));
		}

		/** The blinding instant the mob gives way. */
		void flash(int colour, float size) {
			if (t >= 0.3f) return;
			float left = 1 - t / 0.3f;
			float y = height * 0.55f;
			b.card("glow", 0, y, 0, size * (0.6f + t * 4), colour, left);
			b.card("glow", 0, y, 0, size * (0.3f + t * 2), 0xFFFFFF, left);
			b.card("spark", 0, y, 0, size * (0.8f + t * 5), size * (0.8f + t * 5), 0.4f, 0, 1, 0xFFFFFF, left);
		}

		/** A figure opening on the ground, turning, and a smaller one inside turning back. */
		void sigil(String texture, float radius, int colour, int hot) {
			float open = out(0, 0.3f);
			float left = t < 0.65f ? 1 : (1 - t) / 0.35f;
			b.flat("glow", 0.025f, radius * 1.3f * open, 0, colour, 0.55f * left);
			b.flat(texture, 0.035f, radius * open, age * 0.04f + seed, colour, left);
			b.flat(texture, 0.045f, radius * 0.55f * open, -age * 0.09f, hot, 0.8f * left);
		}

		/** A wave running out along the ground. */
		void wave(float from, float radius, int colour) {
			float s = (t - from) / 0.5f;
			if (s <= 0 || s >= 1) return;
			b.flat("ring", 0.06f + from * 0.02f, 0.2f + (float) easeOut(s) * radius, 0, colour, 1 - s);
		}

		/** Things flung every way from the body, falling back. */
		void burst(String texture, int count, int colour, int hot, float reach, float lift, float size, float spin) {
			for (int i = 0; i < count; i++) {
				float a = i * 2.4f + seed;
				float far = out(0, 1) * reach * (0.45f + 0.75f * rand(i, 1));
				float y = height * (0.2f + 0.7f * rand(i, 2)) + lift * (float) Math.sin(t * 2.6f) * (0.4f + rand(i, 3)) - lift * t * t;
				float half = size * (0.7f + 0.6f * rand(i, 4));
				b.card(texture, (float) Math.cos(a) * far, Math.max(0.08f, y), (float) Math.sin(a) * far, half, half,
					spin == 0 ? 0 : age * spin * (i % 2 == 0 ? 1 : -1) + i, 0, 1, i % 3 == 0 ? hot : colour, Math.min(1, (1 - t) * 1.6f));
			}
		}

		/** Things leaving the ground and climbing. */
		void rise(String texture, int count, int colour, int hot, float radius, float high, float halfWide, float halfTall) {
			for (int i = 0; i < count; i++) {
				float s = (t * 1.5f - rand(i, 5) * 0.5f);
				if (s <= 0 || s >= 1) continue;
				float a = i * 2.4f + seed + s * 2;
				float far = radius * (0.25f + 0.75f * rand(i, 6));
				b.card(texture, (float) Math.cos(a) * far, 0.1f + s * high, (float) Math.sin(a) * far, halfWide, halfTall, 0, 0, 1,
					i % 3 == 0 ? hot : colour, (float) Math.sin(s * Math.PI));
			}
		}

		/** Bands of light winding up out of the ground. */
		void helix(int strands, int colour, int hot, float radius, float high, float thick) {
			float head = out(0.05f, 0.85f);
			float left = t < 0.7f ? 1 : (1 - t) / 0.3f;
			for (int strand = 0; strand < strands; strand++) {
				float[] before = null;
				float x = 0, y = 0, z = 0;
				for (int i = 0; i <= 18; i++) {
					float s = head - i * 0.03f;
					if (s < 0) break;
					float a = strand * TAU / strands + s * 9 + seed;
					float r = radius * (1 - s * 0.7f);
					float[] here = {(float) Math.cos(a) * r, 0.1f + s * high, (float) Math.sin(a) * r,
						thick * (1 - i / 19f), left * (1 - i / 19f)};
					if (before != null) b.strip(before, here, colour, hot, 1);
					else {
						x = here[0];
						y = here[1];
						z = here[2];
					}
					before = here;
				}
				b.card("glow", x, y, z, thick * 2.2f, colour, left);
				b.card("spark", x, y, z, thick * 1.8f, thick * 1.8f, age * 0.2f, 0, 1, hot, left);
			}
		}

		/** A column of light standing where it fell. */
		void pillar(int colour, int hot, float halfWide, float high) {
			float up = out(0, 0.25f);
			float left = t < 0.5f ? 1 : (1 - t) / 0.5f;
			float wide = halfWide * (1 - t * 0.6f);
			float half = high * up / 2;
			b.card("pillar", 0, half, 0, wide, half, 0, 0, 1, colour, left);
			b.card("pillar", 0, half, 0, wide * 0.4f, half, 0, 0, 1, hot, left);
		}

		/** A globe of light swelling from the body and thinning away. */
		void nova(float from, float height, float radius, int colour, int hot) {
			float s = (t - from) / (1 - from);
			if (s <= 0 || s >= 1) return;
			float grown = 0.2f + (float) easeOut(s) * radius;
			b.card("glow", 0, height, 0, grown * 1.25f, colour, (1 - s) * 0.9f);
			b.card("ring", 0, height, 0, grown, colour, 1 - s);
			b.card("ring", 0, height, 0, grown * 0.7f, hot, (1 - s) * 0.8f);
			for (int i = 0; i < 20; i++) {
				float a = i * 2.4f + seed;
				float up = (float) noise(i, seed, 7);
				float flat = (float) Math.sqrt(Math.max(0, 1 - up * up));
				float dx = (float) Math.cos(a) * flat, dz = (float) Math.sin(a) * flat;
				b.streak(dx * grown * 0.6f, height + up * grown * 0.6f, dz * grown * 0.6f, dx * grown * 1.15f,
					height + up * grown * 1.15f, dz * grown * 1.15f, 0.01f, 0.09f * (1 - s), colour, hot, 0, 1 - s);
			}
		}

		/** A forked line of lightning between two points. */
		void bolt(float ax, float ay, float az, float bx, float by, float bz, float jag, int which, int colour, int hot,
				float thick, float alpha) {
			int beat = (int) (age / 2);
			float px = ax, py = ay, pz = az;
			for (int i = 1; i <= 8; i++) {
				float s = i / 8f;
				float shake = i < 8 ? jag : 0;
				float x = ax + (bx - ax) * s + (float) noise(which, beat, i) * shake;
				float y = ay + (by - ay) * s + (float) noise(which, beat, i + 20) * shake * 0.4f;
				float z = az + (bz - az) * s + (float) noise(which, beat, i + 40) * shake;
				b.streak(px, py, pz, x, y, z, thick, thick, colour, hot, alpha, alpha);
				px = x;
				py = y;
				pz = z;
			}
			b.card("glow", bx, by, bz, thick * 4, colour, alpha);
		}

		/** A cut through the air. */
		void slash(float from, float x, float y, float z, float length, float roll, int colour) {
			float s = (t - from) / 0.28f;
			if (s <= 0 || s >= 1) return;
			float grown = (float) easeOut(Math.min(1, s * 3));
			b.card("claw", x, y, z, length * 0.28f * (1 - s * 0.5f), length * grown, roll, 0, 1, colour, 1 - s);
			b.card("claw", x, y, z, length * 0.1f, length * grown, roll, 0, 1, 0xFFFFFF, 1 - s);
		}
	}

	private CustomDeaths() {
	}

	/** The death of a mob with no look of its own, in the player's two accent colours. */
	static void plain(AuraBrush brush, float height, float width, float t, int seed, int first, int second) {
		Fx f = new Fx(brush, t, t * Style.BASIC.millis / 50f, seed, height, width);
		f.flash(mix(first, 0xFFFFFF, 0.3), 0.3f + width * 0.3f);
		f.sigil("runes", 0.45f + width * 0.6f, first, second);
		f.wave(0.05f, 1 + width, second);
		f.burst("spark", 14, first, second, 1.1f + height * 0.3f, 0.9f, 0.13f, 0.1f);
		f.rise("wisp", 3, second, first, width * 0.3f, height + 0.8f, 0.14f, 0.34f);
	}

	/** @param t how far through, from 0 to 1 */
	static void draw(Style style, int tier, AuraBrush brush, float height, float width, float t, int seed) {
		Fx f = new Fx(brush, t, t * style.millis / 50f, seed, height, width);
		switch (style) {
			case EXTREMIST -> implosion(f);
			case FANATIC -> ritual(f);
			case MAXOR -> crystals(f);
			case STORM -> thunder(f);
			case GOLDOR -> swords(f);
			case NECRON -> supernova(f);
			case SERAPH -> ascension(f, tier);
			case REVENANT -> grave(f, tier);
			case TARANTULA -> web(f, tier);
			case DEMONLORD -> hellgate(f, tier);
			case SVEN -> howl(f, tier);
			case BLOODFIEND -> bats(f, tier);
			case GHOUL -> ghoul(f, tier);
			case ZEALOT -> portal(f, tier);
			case CRIMSON -> eruption(f, tier);
			case LAPIS -> splinters(f, tier);
			case OLD_WOLF -> lastHowl(f);
			case MINIBOSS -> fallen(f, tier);
			case NETHER -> nether(f, tier);
			case RADICAL -> discharge(f);
			case MANIAC -> frenzy(f);
			case SLAYER -> slain(f, tier);
			case BEAST -> felled(f, tier);
			case BASIC -> {
			}
		}
	}

	/** The Extremist: the void draws everything back into one point, then lets it go. */
	private static void implosion(Fx f) {
		int violet = 0x9B30FF, pale = 0xF0C8FF;
		f.sigil("star", 1.8f, violet, pale);
		float y = 1.6f;
		if (f.t < 0.45f) {
			float in = f.t / 0.45f;
			for (int i = 0; i < 26; i++) {
				float a = i * 2.4f, up = (float) noise(i, f.seed, 1);
				float flat = (float) Math.sqrt(Math.max(0, 1 - up * up));
				float far = 3 * (1 - in * in) + 0.1f;
				float dx = (float) Math.cos(a) * flat, dz = (float) Math.sin(a) * flat;
				f.b.streak(dx * far, y + up * far, dz * far, dx * (far + 0.7f), y + up * (far + 0.7f), dz * (far + 0.7f),
					0.07f, 0.01f, violet, pale, in, 0);
			}
			f.b.card("glow", 0, y, 0, 0.3f + in * 0.9f, violet, in);
			f.b.card("swirl", 0, y, 0, 1.6f * (1 - in) + 0.3f, 1.6f * (1 - in) + 0.3f, f.age * 0.5f, 0, 1, pale, in);
		}
		f.nova(0.45f, y, 3.2f, violet, pale);
		f.wave(0.45f, 4, violet);
		if (f.t > 0.45f) f.burst("shard", 20, violet, pale, 2.8f, 1.4f, 0.16f, 0.15f);
	}

	/** The Fanatic: a last ritual. A rune circle, a column of red light, its stones spiralling away. */
	private static void ritual(Fx f) {
		int red = 0xFF2870, pale = 0xFFB0D0;
		f.flash(red, 1);
		f.sigil("star", 2.2f, red, pale);
		f.wave(0.05f, 3.5f, red);
		f.pillar(red, pale, 0.8f, 7);
		f.helix(4, red, pale, 1.5f, 4.5f, 0.11f);
		f.burst("shard", 10, red, pale, 2.2f, 2.5f, 0.2f, 0.2f);
		f.rise("spark", 18, red, pale, 1.8f, 4, 0.12f, 0.12f);
	}

	/** Maxor: its energy crystals break apart and rain down, inside a cage that bursts open. */
	private static void crystals(Fx f) {
		int violet = 0xB040FF, pale = 0xF3D6FF;
		f.flash(violet, 2);
		f.sigil("star", 3.6f, violet, pale);
		f.wave(0, 6, violet);
		f.wave(0.18f, 4.5f, pale);
		float y = f.height * 0.55f, size = 0.6f + f.out(0, 0.8f) * 3.5f;
		float left = 1 - f.t;
		for (int k = 0; k < 4; k++) {
			float a = f.age * 0.12f + k * TAU / 4, next = a + TAU / 4;
			float x = (float) Math.cos(a) * size, z = (float) Math.sin(a) * size;
			f.b.streak(x, y, z, 0, y + size, 0, 0.09f, 0.03f, violet, pale, left, left);
			f.b.streak(x, y, z, 0, y - size, 0, 0.09f, 0.03f, violet, pale, left, left);
			f.b.streak(x, y, z, (float) Math.cos(next) * size, y, (float) Math.sin(next) * size, 0.06f, 0.06f, violet, pale, left, left);
			f.b.card("shard", x, y, z, 0.22f, 0.45f, 0, 0, 1, pale, left);
		}
		f.burst("shard", 34, violet, pale, 4, 2.6f, 0.24f, 0.18f);
		f.nova(0.1f, y, 3, violet, pale);
		f.rise("spark", 20, violet, pale, 2.6f, 5, 0.14f, 0.14f);
	}

	/** Storm: its own lightning comes down on it, and runs out along the ground. */
	private static void thunder(Fx f) {
		int blue = 0x28B4FF, white = 0xF0FCFF, gold = 0xFFE860;
		f.flash(blue, 2);
		f.sigil("swirl", 4, blue, white);
		f.wave(0, 6, blue);
		for (int strike = 0; strike < 4; strike++) {
			float since = f.t - strike * 0.18f;
			if (since < 0 || since > 0.22f) continue;
			float a = strike * 2.3f + f.seed, far = strike * 0.8f;
			float x = (float) Math.cos(a) * far, z = (float) Math.sin(a) * far;
			float alpha = 1 - since / 0.22f;
			f.bolt(x + (float) noise(strike, f.seed, 3), 12, z + (float) noise(strike, f.seed, 4), x, 0.05f, z, 0.6f, strike,
				strike % 2 == 1 ? gold : blue, white, 0.14f, alpha);
			f.b.flat("glow", x, 0.07f, z, 1.6f, 0, white, alpha);
		}
		float left = f.t < 0.55f ? 1 : (1 - f.t) / 0.45f;
		for (int i = 0; i < 9; i++) {
			float a = i * TAU / 9 + (float) noise(i, f.seed, 5);
			float reach = f.out(0, 0.6f) * (3 + 2 * f.rand(i, 6));
			f.bolt(0, 0.1f, 0, (float) Math.cos(a) * reach, 0.1f, (float) Math.sin(a) * reach, 0.35f, i + 7,
				i % 3 == 0 ? gold : blue, white, 0.04f, left);
		}
		f.burst("spark", 26, blue, white, 3.2f, 2, 0.17f, 0.3f);
		f.nova(0.5f, f.height * 0.5f, 3, blue, white);
	}

	/** Goldor: golden swords drop from above and plant themselves round it, then a wave goes out. */
	private static void swords(Fx f) {
		int gold = 0xFFB818, pale = 0xFFF4B8;
		f.sigil("sun", 3.4f, gold, pale);
		float left = f.t < 0.8f ? 1 : (1 - f.t) / 0.2f;
		for (int i = 0; i < 6; i++) {
			float a = i * TAU / 6;
			float fall = Math.max(0, Math.min(1, (f.t - i * 0.05f) / 0.25f));
			float y = 7 * (1 - fall * fall) + 1.05f;
			float x = (float) Math.cos(a) * 2.2f, z = (float) Math.sin(a) * 2.2f;
			f.b.card("glow", x, y, z, 0.55f, 1.4f, 0, 0, 1, gold, 0.55f * left);
			f.b.card("sword", x, y, z, 0.42f, 1.15f, 0, 0, 1, gold, left);
			f.b.card("sword", x, y, z, 0.3f, 1.05f, 0, 0, 1, pale, 0.6f * left);
			if (fall < 1) f.b.streak(x, y + 1, z, x, y + 3, z, 0.12f, 0.01f, gold, pale, left, 0);
			else {
				float hit = Math.min(1, (f.t - i * 0.05f - 0.25f) / 0.3f);
				f.b.flat("ring", x, 0.07f, z, 0.2f + hit * 1.3f, 0, pale, (1 - hit) * left);
			}
		}
		f.wave(0.55f, 6.5f, gold);
		if (f.t > 0.5f) {
			f.pillar(gold, pale, 0.9f, 7);
			f.burst("spark", 30, gold, pale, 3.5f, 2.5f, 0.17f, 0);
		}
		f.helix(2, gold, pale, 2, 4, 0.12f);
	}

	/**
	 * Necron: everything is drawn into a red star, lightning feeding it, which blows apart twice,
	 * throws out his three skulls and leaves a column to the sky.
	 */
	private static void supernova(Fx f) {
		int red = 0xE01C10, fire = 0xFFA040, white = 0xFFF0C0;
		float y = f.height * 0.55f;
		float left = f.t < 0.75f ? 1 : (1 - f.t) / 0.25f;
		f.sigil("cracks", 4.8f, red, fire);
		f.b.flat("sun", 0.03f, 5.5f * f.out(0, 0.35f), -f.age * 0.03f, red, left * 0.8f);
		if (f.t < 0.38f) {
			float in = f.t / 0.38f, radius = 3.4f * (1 - in * in) + 0.3f;
			f.b.card("glow", 0, y, 0, 0.6f + in, red, in);
			f.b.card("ring", 0, y, 0, radius, red, 0.4f + 0.6f * in);
			f.b.card("swirl", 0, y, 0, radius, radius, f.age * 0.6f, 0, 1, fire, in);
			for (int i = 0; i < 30; i++) {
				float a = i * 2.4f, up = (float) noise(i, f.seed, 1);
				float flat = (float) Math.sqrt(Math.max(0, 1 - up * up));
				float far = 4.5f * (1 - in);
				float dx = (float) Math.cos(a) * flat, dz = (float) Math.sin(a) * flat;
				f.b.streak(dx * far, y + up * far, dz * far, dx * (far + 0.9f), y + up * (far + 0.9f), dz * (far + 0.9f),
					0.07f, 0.01f, red, fire, in, 0);
			}
			for (int i = 0; i < 3; i++) {
				float a = i * TAU / 3 + f.seed;
				f.bolt((float) Math.cos(a) * 3, 8, (float) Math.sin(a) * 3, 0, y, 0, 0.5f, i, red, white, 0.07f, in);
			}
			return;
		}
		f.nova(0.38f, y, 5.5f, red, fire);
		f.nova(0.55f, y, 4.5f, fire, white);
		f.wave(0.38f, 7.5f, red);
		f.wave(0.52f, 5.5f, fire);
		f.pillar(red, white, 1.3f, 12);
		f.burst("glow", 34, red, fire, 5, 2.8f, 0.16f, 0);
		f.burst("smoke", 10, 0x301018, 0x501820, 3, 1.5f, 0.45f, 0.05f);
		float out = f.out(0.38f, 0.6f);
		for (int i = 0; i < 3; i++) {
			float a = i * TAU / 3 + f.seed, far = out * 3.5f;
			float x = (float) Math.cos(a) * far, z = (float) Math.sin(a) * far, high = y + out * 2;
			f.b.streak(x * 0.4f, y, z * 0.4f, x, high, z, 0.02f, 0.2f, red, fire, 0, left);
			f.b.card("glow", x, high, z, 0.6f, red, left);
			f.b.card("skull", x, high, z, 0.4f, white, left);
		}
	}

	/** The Seraph: its wings open as light and rise with its halo, leaving feathers behind. */
	private static void ascension(Fx f, int tier) {
		int colour = TIER_COLOURS[Math.max(1, Math.min(4, tier)) - 1];
		int light = mix(colour, 0xFFFFFF, 0.65);
		f.flash(colour, 1.4f);
		f.sigil("star", 1.6f + tier * 0.4f, colour, light);
		f.wave(0.05f, 2 + tier * 0.6f, colour);
		float left = f.t < 0.6f ? 1 : (1 - f.t) / 0.4f;
		float open = f.out(0, 0.4f), rise = f.t * f.t * 4;
		float y = 2 + rise;
		float beat = (float) Math.sin(f.age * 0.5f) * 0.12f;
		for (int wing = 0; wing < Math.max(1, tier - 1); wing++) {
			float size = (1 + tier * 0.14f - wing * 0.2f) * open;
			for (int side = -1; side <= 1; side += 2) {
				float roll = side * (beat - wing * 0.55f);
				float x = side * f.b.rx * size * 1.05f, z = side * f.b.rz * size * 1.05f;
				f.b.card("wing", x, y - wing * 0.35f, z, side * size, size, roll, 0, 1, colour, left);
				f.b.card("wing", x, y - wing * 0.35f, z, side * size * 0.8f, size * 0.8f, roll, 0, 1, light, left * 0.55f);
			}
		}
		f.b.card("glow", 0, y, 0, 0.9f, colour, left);
		f.b.flat("ring", y + 1.1f, 0.55f + rise * 0.05f, 0, light, left);
		if (tier >= 4) f.b.flat("runes", y + 1.4f, 0.9f, f.age * 0.1f, colour, left);
		for (int i = 0; i < 8 + tier * 6; i++) {
			// Feathers drifting down, swaying as they go.
			float start = 1.2f + 2.5f * f.rand(i, 1);
			float high = Math.max(0.1f, start - f.t * (1.5f + 2 * f.rand(i, 2)));
			float a = i * 2.4f + (float) Math.sin(f.age * 0.2f + i) * 0.3f;
			float r = 0.4f + 2.2f * f.rand(i, 3) * f.out(0, 1);
			f.b.card("feather", (float) Math.cos(a) * r, high, (float) Math.sin(a) * r, 0.1f, 0.2f,
				(float) Math.sin(f.age * 0.3f + i) * 0.9f, 0, 1, i % 3 == 0 ? light : colour, (1 - f.t) * 1.5f);
		}
		if (tier >= 4) f.pillar(colour, light, 0.9f, 13);
		f.helix(2, colour, light, 1.4f, 4 + tier * 0.5f, 0.1f);
	}

	/** The Revenant: the grave takes it back. Hands of bone come up, a stone rises, its soul leaves. */
	private static void grave(Fx f, int tier) {
		int[] colours = {0x58E838, 0xA8F020, 0xFFA010, 0xFF2020, 0xFF6000};
		int colour = colours[Math.max(1, Math.min(5, tier)) - 1];
		int bone = 0xE0D8B8, pale = mix(colour, 0xFFFFFF, 0.55);
		f.flash(colour, 1.2f);
		f.sigil("cracks", 1.9f + tier * 0.3f, colour, pale);
		float left = f.t < 0.7f ? 1 : (1 - f.t) / 0.3f;
		float reach = (float) Math.sin(Math.min(1, f.t * 1.15f) * Math.PI);
		for (int hand = 0; hand < 3 + tier; hand++) {
			float a = hand * TAU / (3 + tier) + f.seed;
			float x = (float) Math.cos(a) * 1.15f, z = (float) Math.sin(a) * 1.15f;
			float high = 0.65f * reach;
			if (high < 0.04f) continue;
			f.b.card("hand", x, high, z, hand % 2 == 0 ? 0.32f : -0.32f, high, (float) Math.sin(f.age * 0.4f + hand) * 0.15f, 0, 1,
				bone, left);
			f.b.flat("glow", x, 0.06f, z, 0.55f, 0, colour, left * reach);
		}
		float up = f.out(0.2f, 0.4f) * 0.95f;
		if (up > 0.04f) {
			f.b.card("glow", 0, up, 1, 1.3f, colour, left * 0.6f);
			f.b.card("grave", 0, up, 1, 0.95f, up, 0, 0, 1, pale, left);
		}
		f.helix(3, colour, pale, 0.9f, 3 + tier * 0.4f, 0.11f);
		f.rise("skull", 2 + tier, pale, colour, 1.6f, 3.2f, 0.22f, 0.22f);
		f.burst("bone", 8 + tier * 2, bone, colour, 2, 1.4f, 0.16f, 0.2f);
		if (tier >= 5) {
			f.nova(0.5f, 1, 4, colour, pale);
			f.wave(0.5f, 6, colour);
		}
	}

	/** The Tarantula: a web snaps open under it, its brood scatters, and threads pull it skywards. */
	private static void web(Fx f, int tier) {
		int[] colours = {0xFF2838, 0xC848FF, 0x6CF028, 0xFF7010, 0x28F0C8};
		int colour = colours[Math.max(1, Math.min(5, tier)) - 1];
		int silk = 0xF0F0F8;
		f.flash(colour, 1);
		float left = f.t < 0.65f ? 1 : (1 - f.t) / 0.35f;
		float open = f.out(0, 0.35f), reach = (2.3f + tier * 0.35f) * open;
		f.b.flat("glow", 0.02f, reach, 0, colour, 0.45f * left);
		f.b.flat("web", 0.035f, reach * 1.05f, f.seed, silk, left);
		f.b.flat("web", 0.05f, reach * 0.62f, f.seed + 0.26f, colour, left);
		f.wave(0.05f, 2 + tier * 0.5f, colour);
		// The brood runs off in all directions.
		for (int i = 0; i < 5 + tier * 3; i++) {
			float a = i * 2.4f + f.seed + (float) Math.sin(f.age * 0.3f + i) * 0.2f;
			float far = f.out(0, 1) * (2.5f + 3 * f.rand(i, 1));
			float hop = (float) Math.abs(Math.sin(f.age * 0.7f + i)) * 0.25f;
			float x = (float) Math.cos(a) * far, z = (float) Math.sin(a) * far;
			f.b.card("glow", x, 0.18f + hop, z, 0.26f, colour, (1 - f.t) * 0.7f);
			f.b.card("spider", x, 0.18f + hop, z, 0.19f, 0.19f, (float) Math.sin(f.age + i) * 0.25f, 0, 1, silk, (1 - f.t) * 1.5f);
		}
		// Threads drawn up from the web into one point.
		float up = f.out(0.25f, 0.75f), high = 0.8f + up * (3.5f + tier * 0.4f);
		for (int i = 0; i < 8; i++) {
			float a = i * TAU / 8 + f.age * 0.1f;
			f.b.streak((float) Math.cos(a) * reach * 0.6f * (1 - up), 0.1f, (float) Math.sin(a) * reach * 0.6f * (1 - up), 0, high, 0,
				0.012f, 0.035f, silk, 0xFFFFFF, left * 0.5f, left);
		}
		f.b.card("glow", 0, high, 0, 0.7f, colour, left);
		f.b.card("web", 0, high, 0, 0.5f + up * 0.3f, 0.5f + up * 0.3f, f.age * 0.15f, 0, 1, silk, left);
		f.burst("drop", 10 + tier * 2, colour, silk, 1.8f, 1.8f, 0.12f, 0);
		if (tier >= 5) {
			f.nova(0.55f, 0.8f, 4.5f, colour, silk);
			f.wave(0.55f, 6.5f, colour);
		}
	}

	/** The Demonlord: a gate opens in the ground, fire climbs round it, and its rods are flung out. */
	private static void hellgate(Fx f, int tier) {
		int[] colours = {0xFF6A08, 0xFFB010, 0xF01808, 0x18B8FF};
		int colour = colours[Math.max(1, Math.min(4, tier)) - 1];
		int hot = tier == 4 ? 0xD8F8FF : 0xFFE878;
		f.flash(colour, 1.4f);
		float open = f.out(0, 0.35f), reach = (1.7f + tier * 0.35f) * open;
		f.sigil("star", 1.7f + tier * 0.35f, colour, hot);
		f.wave(0, 3 + tier * 0.6f, colour);
		float left = f.t < 0.6f ? 1 : (1 - f.t) / 0.4f;
		int tongues = 12 + tier * 3;
		for (int i = 0; i < tongues; i++) {
			float a = i * TAU / tongues;
			float high = (0.5f + 0.16f * tier) * open * left * (0.75f + 0.25f * (float) Math.sin(f.age * 0.5f + i * 2.4f));
			int frame = ((int) (f.age / 2) + i) % 4;
			float x = (float) Math.cos(a) * reach, z = (float) Math.sin(a) * reach;
			f.b.card("flame", x, high, z, high * 0.42f, high, 0, frame / 4f, (frame + 1) / 4f, colour, left);
			f.b.card("flame", x, high * 0.55f, z, high * 0.2f, high * 0.55f, 0, frame / 4f, (frame + 1) / 4f, hot, left);
		}
		f.pillar(colour, hot, 0.6f + tier * 0.15f, 5 + tier);
		f.helix(3 + tier / 2, colour, hot, reach, 3 + tier * 0.6f, 0.15f);
		f.burst("flame", 14 + tier * 3, colour, hot, 2.6f, 2.6f, 0.17f, 0.12f);
		f.rise("glow", 24, colour, hot, reach, 4.5f, 0.08f, 0.08f);
		if (tier >= 4) {
			f.nova(0.55f, 1.2f, 5, colour, hot);
			f.wave(0.55f, 7, hot);
		}
	}

	/** The Sven Packmaster: claws rake it, it howls in rings under a rising moon, and its pack flees. */
	private static void howl(Fx f, int tier) {
		int[] colours = {0xFF2830, 0xFF9810, 0x28A8FF, 0xF00820, 0x7848FF};
		int colour = colours[Math.max(1, Math.min(5, tier)) - 1];
		int pale = mix(colour, 0xFFFFFF, 0.6);
		float y = f.height * 0.55f;
		for (int k = -1; k <= 1; k++) f.slash(0.03f * (k + 1), k * 0.42f * f.b.rx, y + 0.3f, k * 0.42f * f.b.rz, 1.3f, 0.65f, colour);
		f.sigil("swirl", 1.6f + tier * 0.3f, colour, pale);
		for (int i = 0; i < 3 + tier / 2; i++) {
			float s = (f.t - 0.1f - i * 0.1f) / 0.5f;
			if (s <= 0 || s >= 1) continue;
			f.b.flat("ring", 0.8f + s * (2 + i * 0.3f), 0.3f + (float) easeOut(s) * (1.3f + tier * 0.3f), 0, colour, 1 - s);
		}
		float left = f.t < 0.7f ? 1 : (1 - f.t) / 0.3f;
		float high = 1.4f + f.out(0, 0.65f) * 2.4f, size = 0.55f + tier * 0.08f;
		f.b.card("glow", 0, high, 0, size * 2.4f, colour, left * 0.8f);
		f.b.card("moon", 0, high, 0, size, pale, left);
		for (int i = 0; i < 3 + tier; i++) {
			float a = i * 2.4f + f.seed;
			float far = f.out(0, 1) * (2.5f + 2.5f * f.rand(i, 1));
			float low = 0.35f + (float) Math.abs(Math.sin(f.age * 0.55f + i)) * 0.3f;
			float dx = (float) Math.cos(a), dz = (float) Math.sin(a);
			f.b.streak(dx * far * 0.55f, low, dz * far * 0.55f, dx * far, low, dz * far, 0.01f, 0.2f, colour, pale, 0, 1 - f.t);
			f.b.card("spark", dx * far, low + 0.08f, dz * far, 0.14f, 0xFFFFFF, 1 - f.t);
		}
		f.burst("shard", 10 + tier * 2, colour, pale, 2, 1.6f, 0.14f, 0.2f);
		f.helix(2, colour, pale, 1.2f, 3.5f, 0.09f);
		if (tier >= 5) {
			f.nova(0.55f, 0.8f, 4.5f, colour, pale);
			f.wave(0.55f, 6.5f, colour);
		}
	}

	/** The Bloodfiend: it bursts into bats over a spreading pool, and its blood rains back. */
	private static void bats(Fx f, int tier) {
		int red = 0xE00820, pale = 0xFF7080;
		f.flash(red, 1.2f);
		f.sigil("swirl", 1.2f + tier * 0.3f, red, pale);
		f.wave(0, 2 + tier * 0.4f, red);
		f.pillar(red, pale, 0.5f, 4);
		float left = f.t < 0.7f ? 1 : (1 - f.t) / 0.3f;
		for (int i = 0; i < 8 + tier * 3; i++) {
			float a = i * 2.4f + f.seed + f.t * 2;
			float far = f.out(0, 1) * (1.5f + 3 * f.rand(i, 1));
			float y = 1 + f.t * (2 + 3 * f.rand(i, 2));
			float x = (float) Math.cos(a) * far, z = (float) Math.sin(a) * far;
			boolean down = ((int) (f.age / 1.5f) + i) % 2 == 0;
			f.b.card("glow", x, y, z, 0.3f, red, left * 0.5f);
			f.b.card("bat", x, y, z, 0.36f, 0.18f, (float) Math.sin(f.age * 0.3f + i) * 0.3f, down ? 0.5f : 0, down ? 1 : 0.5f,
				i % 3 == 0 ? pale : red, left);
		}
		f.burst("drop", 20 + tier * 3, red, pale, 2.2f, 2.8f, 0.13f, 0);
		if (tier >= 5) {
			f.nova(0.55f, 1, 4.5f, red, pale);
			f.wave(0.55f, 6.5f, pale);
		}
	}

	/** A ghoul: the crypt's gives up its soul over falling bones, the golden one bursts into coins. */
	private static void ghoul(Fx f, int kind) {
		boolean golden = kind == 2;
		int colour = golden ? 0xFFB810 : 0x18D8C0, pale = golden ? 0xFFF4B0 : 0xD8FFF4;
		f.flash(colour, 0.7f);
		f.sigil(golden ? "sun" : "runes", 1.2f, colour, pale);
		f.wave(0, 1.6f, colour);
		if (golden) {
			f.burst("coin", 16, colour, pale, 1.7f, 2, 0.14f, 0.25f);
			f.rise("spark", 12, colour, pale, 0.8f, 2.6f, 0.13f, 0.13f);
		} else {
			f.burst("bone", 9, 0xE0D8B8, colour, 1.5f, 1.4f, 0.15f, 0.3f);
			float s = f.out(0.05f, 0.9f);
			f.b.card("glow", 0, 0.8f + s * 2.2f, 0, 0.5f, colour, 1 - f.t);
			f.b.card("skull", 0, 0.8f + s * 2.2f, 0, 0.26f, pale, (1 - f.t) * 1.4f);
			f.helix(2, colour, pale, 0.6f, 2.4f, 0.07f);
		}
	}

	/** A Zealot: a portal opens under it and draws it in as sparks. */
	private static void portal(Fx f, int kind) {
		int colour = kind == 2 ? 0xFF3818 : kind == 3 ? 0x40E8FF : 0x28E888;
		int pale = mix(colour, 0xFFFFFF, 0.65);
		f.flash(colour, 0.8f);
		f.sigil("swirl", 1.5f, colour, 0x9838F0);
		f.b.flat("runes", 0.055f, 1.5f * f.out(0, 0.3f), -f.age * 0.05f, pale, 1 - f.t);
		for (int i = 0; i < 22; i++) {
			float s = Math.min(1, f.t * (1.1f + (i % 3) * 0.25f));
			float a = i * 2.4f + f.seed + s * 6;
			float r = 1.3f * (1 - s), y = 2.4f * (1 - s) * (0.5f + 0.5f * f.rand(i, 1)) + 0.1f;
			f.b.card(i % 2 == 0 ? "spark" : "glow", (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 0.11f, i % 3 == 0 ? pale : colour,
				1 - s * s);
		}
		f.helix(3, colour, pale, 0.9f, 2.4f, 0.07f);
		if (kind == 3) {
			// The Special one leaves in a burst of gold besides.
			f.nova(0.1f, 1.4f, 2.6f, 0xF6C030, 0xFFF4B8);
			f.burst("coin", 14, 0xF6C030, 0xFFF4B8, 2, 2, 0.13f, 0.2f);
		}
	}

	/** Fire of the Crimson Isle: the ground cracks, a spout goes up, and embers rain. The cube's is wider. */
	private static void eruption(Fx f, int kind) {
		float wide = kind == 2 ? 1.6f : 1;
		int fire = 0xFF5A08, hot = 0xFFE070;
		f.flash(fire, 0.9f * wide);
		f.sigil("cracks", 1.6f * wide, fire, hot);
		f.wave(0, 2 * wide, fire);
		f.pillar(fire, hot, 0.5f * wide, 3.5f * wide);
		f.burst("glow", 22, fire, hot, 2 * wide, 2.6f, 0.11f, 0);
		f.burst("flame", 10, fire, hot, 1.2f * wide, 1.2f, 0.18f * wide, 0.1f);
		f.burst("smoke", 6, 0x281018, 0x401818, wide, 1.6f, 0.35f, 0.05f);
	}

	/** A Lapis Zombie, in red a Redstone Piglin, in green an Emerald Slime, in diamond the miners, in violet and sea green those of the End: it breaks into splinters that fly out and fall. */
	private static void splinters(Fx f, int kind) {
		int light = kind == 6 ? 0x30F0B0 : kind == 5 ? 0xA838FF : kind == 4 ? 0x40E0FF : kind == 3 ? 0x28F070 : kind == 2 ? 0xF81808 : 0x2878FF;
		int fleck = kind == 6 ? 0xE0FFF4 : kind == 5 ? 0xECD0FF : kind == 4 ? 0xFFC040 : kind == 3 ? 0xE0FFE8 : kind == 2 ? 0xFFB090 : 0xF0CC50;
		f.flash(light, 0.7f);
		f.sigil("runes", 1.3f, light, fleck);
		f.wave(0, 1.8f, light);
		f.burst("shard", 22, light, fleck, 1.8f, 1.6f, 0.15f, 0.22f);
		f.rise("spark", 10, fleck, light, 0.8f, 2.4f, 0.12f, 0.12f);
	}

	/** The Old Wolf: one last howl going up, and the dust of the Ruins settling. */
	private static void lastHowl(Fx f) {
		int amber = 0xFFA820, pale = 0xFFF0C8;
		f.flash(amber, 0.8f);
		f.sigil("swirl", 1.4f, amber, pale);
		f.wave(0, 1.8f, 0xC8B898);
		for (int i = 0; i < 3; i++) {
			float s = (f.t - i * 0.16f) / 0.55f;
			if (s > 0 && s < 1) f.b.flat("ring", 0.7f + s * 1.8f, 0.2f + (float) easeOut(s) * 0.9f, 0, amber, 1 - s);
		}
		f.b.card("moon", 0, 1.6f + f.out(0, 0.8f) * 1.2f, 0, 0.4f, pale, 1 - f.t);
		f.burst("smoke", 10, 0x908470, 0xB8AC98, 1.5f, 0.7f, 0.25f, 0.04f);
		f.rise("spark", 14, amber, pale, 1, 2.6f, 0.11f, 0.11f);
	}

	/** A miniboss of the Crimson Isle falling: 1 the Mage Outlaw, 2 the Duke, 3 Ashfang; 0 a lesser part of it. */
	private static void fallen(Fx f, int tier) {
		int colour = tier == 1 ? 0xB030FF : tier == 2 ? 0xF82810 : 0xFF7808;
		int pale = mix(colour, 0xFFFFFF, 0.6);
		if (tier == 0) {
			f.flash(colour, 0.5f);
			f.burst("glow", 12, colour, pale, 1.2f, 1.2f, 0.1f, 0);
			return;
		}
		f.flash(colour, 1.6f);
		f.sigil(tier == 1 ? "star" : "cracks", 2.8f, colour, pale);
		for (int i = 0; i < 3; i++) f.wave(i * 0.13f, 3 + i * 0.7f, colour);
		f.burst("shard", 22, colour, pale, 2.8f, 1.8f, 0.2f, 0.18f);
		f.helix(3, colour, pale, 1.6f, 4, 0.13f);
		if (tier == 1) {
			// The spell coming undone: rings of runes rising, smaller and smaller.
			for (int i = 0; i < 4; i++) f.b.flat("runes", 0.5f + i * 0.6f + f.t * 2, (1.5f - i * 0.28f) * (1 - f.t), f.age * (i % 2 == 0 ? 0.1f : -0.1f), pale, 1 - f.t);
		} else if (tier == 2) {
			// The axe's two great strokes, crossed.
			f.slash(0, 0, 1.4f, 0, 2, 0.75f, colour);
			f.slash(0.1f, 0, 1.4f, 0, 2, -0.75f, colour);
			f.pillar(colour, pale, 0.7f, 6);
		} else {
			f.nova(0.1f, 1, 3.8f, colour, 0xFFE070);
			f.rise("flame", 22, colour, 0xFFE070, 2, 4, 0.18f, 0.36f);
		}
	}

	/**
	 * 1 Bladesoul, 2 the Wither Spectre, 3 the Kada Knight, 4 the Pack Magma Cube, 5 the Magma
	 * Boss, 6 Flare, 7 the Mushroom Bull; 0 a lesser part of one.
	 */
	private static void nether(Fx f, int tier) {
		int[] colours = {0xFF7808, 0x28A8FF, 0xC030C8, 0xFFC020, 0xFF6000, 0xF82800, 0xFF3878, 0xE0201C};
		int colour = colours[tier];
		int pale = mix(colour, 0xFFFFFF, 0.6);
		if (tier == 0) {
			f.flash(colour, 0.5f);
			f.burst("glow", 12, colour, pale, 1.2f, 1.2f, 0.1f, 0);
			return;
		}
		float wide = tier == 5 ? 2.6f : 1;
		f.flash(colour, 1.2f * wide);
		f.sigil(tier == 2 ? "swirl" : tier == 7 ? "runes" : "cracks", 2 * wide, colour, pale);
		for (int i = 0; i < (tier == 5 ? 4 : 2); i++) f.wave(i * 0.13f, (2.2f + i * 0.6f) * wide, colour);
		f.burst("shard", tier == 5 ? 36 : 18, colour, pale, 2.2f * wide, 1.6f * wide, 0.16f, 0.18f);
		if (tier == 1) {
			// Its swords fall point first into the ground around it.
			for (int i = 0; i < 6; i++) {
				float a = i * TAU / 6 + f.seed;
				float drop = Math.min(1, f.t / 0.35f);
				float y = 3.6f - 2.8f * drop * drop;
				float x = (float) Math.cos(a) * 1.5f, z = (float) Math.sin(a) * 1.5f;
				f.b.card("glow", x, y, z, 0.4f, 0.9f, 0, 0, 1, colour, (1 - f.t * f.t) * 0.6f);
				f.b.card("sword", x, y, z, 0.3f, 0.8f, 0, 0, 1, pale, 1 - f.t * f.t);
			}
		} else if (tier == 2) {
			// The souls it held, rising and winding.
			f.helix(4, colour, pale, 1.3f, 3.5f, 0.12f);
			f.rise("skull", 6, pale, colour, 1.4f, 3, 0.22f, 0.22f);
		} else if (tier == 7) {
			f.rise("drop", 18, colour, 0xF0E0C0, 1.6f, 2.4f, 0.14f, 0.14f);
			f.burst("smoke", 10, 0xA03028, 0xC86848, 1.8f, 1.2f, 0.35f, 0.05f);
		} else if (tier >= 4) {
			f.nova(0.1f, 0.8f * wide, 2.2f * wide, colour, pale);
			f.burst("glow", 20, colour, 0xFFE070, 2 * wide, 2.2f, 0.13f, 0);
		} else {
			f.helix(3, colour, pale, 1.3f, 3.5f, 0.11f);
		}
	}

	/**
	 * A slayer miniboss, by its number: the undead are taken back by spikes of bone, the spiders
	 * leave a web, the wolves a howl going up, the Devotee a column, the demons fire.
	 */
	private static void slain(Fx f, int which) {
		int[] colours = {0xA0E820, 0x18D0C8, 0xFF7810, 0xFFC018, 0x9848FF, 0x90E010, 0xFF3808, 0x18F0B0, 0xF030A8,
			0xFF2030, 0xFF7018, 0x30B0FF, 0xF00810, 0xB040FF, 0xFF6808, 0xF81850, 0x1878FF};
		int colour = colours[Math.clamp(which, 0, colours.length - 1)];
		int pale = mix(colour, 0xFFFFFF, 0.6);
		// The greater of each family make more of it.
		int rank = which < 5 ? which : which < 10 ? which - 5 : which < 13 ? which - 9 : which == 13 ? 2 : which - 12;
		f.flash(colour, 0.9f + rank * 0.12f);
		f.wave(0, 1.9f + rank * 0.25f, colour);
		float left = f.t < 0.65f ? 1 : (1 - f.t) / 0.35f;
		if (which < 5) {
			f.sigil("cracks", 1.5f + rank * 0.15f, colour, pale);
			float grown = f.out(0, 0.35f);
			int count = 6 + rank * 2;
			for (int i = 0; i < count; i++) {
				float a = i * TAU / count + f.seed;
				float x = (float) Math.cos(a), z = (float) Math.sin(a);
				f.b.streak(x * 1.4f, 0, z * 1.4f, x * 0.8f, grown * (1.1f + rank * 0.2f), z * 0.8f, 0.14f, 0.01f, 0xE0D8B8, colour, left, left);
			}
			f.burst("bone", 8 + rank * 2, 0xE0D8B8, colour, 1.8f, 1.6f, 0.15f, 0.25f);
			f.rise("skull", 1 + rank, pale, colour, 1.2f, 2.8f, 0.2f, 0.2f);
		} else if (which < 10) {
			float reach = (1.5f + rank * 0.25f) * f.out(0, 0.35f);
			f.b.flat("web", 0.035f, reach * 1.15f, f.seed, 0xF0F0F8, left);
			f.b.flat("web", 0.05f, reach * 0.65f, f.seed + 0.26f, colour, left);
			f.b.flat("glow", 0.02f, reach, 0, colour, left * 0.5f);
			f.burst("spider", 6 + rank * 2, pale, colour, 2.4f, 0.8f, 0.17f, 0.06f);
			f.burst("drop", 10, colour, pale, 1.4f, 1.6f, 0.11f, 0);
		} else if (which < 13) {
			f.sigil("swirl", 1.5f + rank * 0.2f, colour, pale);
			for (int i = 0; i < 2 + rank; i++) {
				float s = (f.t - i * 0.14f) / 0.55f;
				if (s > 0 && s < 1) f.b.flat("ring", 0.3f + s * 2.6f, 0.4f + s, 0, colour, 1 - s);
			}
			f.slash(0, 0.3f * f.b.rx, 1.2f, 0.3f * f.b.rz, 1.1f, 0.7f, colour);
			f.slash(0.06f, -0.3f * f.b.rx, 1.2f, -0.3f * f.b.rz, 1.1f, 0.7f, colour);
			f.b.card("moon", 0, 1.6f + f.out(0, 0.7f) * 1.6f, 0, 0.45f, pale, left);
			f.burst("shard", 8 + rank * 2, colour, pale, 1.8f, 1.6f, 0.13f, 0.2f);
		} else if (which == 13) {
			f.sigil("star", 2, colour, pale);
			f.pillar(colour, pale, 0.8f, 6);
			f.helix(3, colour, pale, 1.3f, 3.5f, 0.11f);
			f.burst("shard", 14, colour, pale, 2, 1.8f, 0.15f, 0.2f);
		} else {
			f.sigil("cracks", 1.6f + rank * 0.2f, colour, pale);
			f.pillar(colour, pale, 0.5f + rank * 0.1f, 4 + rank);
			f.burst("flame", 14 + rank * 3, colour, pale, 2, 2.2f, 0.17f, 0.1f);
			f.rise("flame", 12, colour, pale, 1.3f, 3, 0.16f, 0.32f);
		}
	}

	/** A rare mob or a boss: the ground shakes in waves, it blows apart and what it was made of flies up. */
	private static void felled(Fx f, int which) {
		int[] colours = {0xE81838, 0xA8A8FF, 0xFF8008, 0x9848FF, 0xF83008, 0xFF7810, 0xFFB818, 0xFF8030, 0xF82810,
			0x58D820, 0x30B0FF, 0x28B4FF, 0xFF6008, 0x20D8C8, 0xFF5008, 0x9838F8, 0x68D820, 0xF82800};
		int beast = Math.clamp(which, 0, colours.length - 1);
		int colour = colours[beast];
		int pale = mix(colour, 0xFFFFFF, 0.6);
		float size = beast == 17 ? 2.6f : beast == 1 ? 0.6f : beast == 10 ? 0.8f : 1.3f;
		String figure = beast <= 2 ? "web" : beast == 6 || beast == 7 ? "sun" : beast == 9 || beast == 16 ? "runes"
			: beast == 11 || beast == 10 ? "swirl" : beast == 3 || beast == 15 || beast == 13 ? "star" : "cracks";
		f.flash(colour, size);
		f.sigil(figure, size * 2, colour, pale);
		for (int i = 0; i < 3; i++) f.wave(i * 0.16f, size * 2.8f, colour);
		f.nova(0.08f, f.height * 0.5f, size * 2, colour, pale);
		f.burst(beast == 9 ? "leaf" : beast == 16 ? "drop" : "shard", (int) (14 + size * 8), colour, pale, size * 2.2f, size * 1.5f,
			0.1f + size * 0.07f, 0.18f);
		f.helix(3, colour, pale, size * 1.1f, 2.5f + size * 1.3f, 0.09f * size);
		if (beast == 11) {
			// Thunder ends in bolts from the sky.
			for (int i = 0; i < 5; i++) {
				float since = f.t - i * 0.13f;
				if (since < 0 || since > 0.2f) continue;
				float a = i * 2.3f + f.seed, x = (float) Math.cos(a) * i * 0.5f, z = (float) Math.sin(a) * i * 0.5f;
				f.bolt(x, 11, z, x, 0.05f, z, 0.6f, i, colour, 0xF0FCFF, 0.13f, 1 - since * 5);
			}
		} else if (beast == 4 || beast == 12 || beast == 14 || beast == 17) {
			f.pillar(colour, 0xFFE070, size * 0.6f, 3 + size * 3);
			f.rise("flame", 20, colour, 0xFFE070, size * 1.5f, 2 + size * 1.6f, 0.13f * size, 0.27f * size);
		} else if (beast == 3 || beast == 6 || beast == 9) {
			f.pillar(colour, pale, size * 0.6f, 3 + size * 3);
		}
	}

	/** The Maniac: a last whirl, its knives spiralling out and up, then slashes in the air. */
	private static void frenzy(Fx f) {
		int pink = 0xF81878, pale = 0xFFC8E8;
		f.flash(pink, 1);
		f.sigil("star", 1.8f, pink, pale);
		f.wave(0, 2.6f, pink);
		for (int i = 0; i < 10; i++) {
			float a = i * TAU / 10 + f.seed + f.t * 7;
			float far = 0.3f + f.out(0, 1) * 2.2f, y = 0.4f + f.t * 1.8f + (i % 2) * 0.35f;
			float x = (float) Math.cos(a) * far, z = (float) Math.sin(a) * far;
			f.b.streak((float) Math.cos(a - 0.9f) * far * 0.8f, y - 0.15f, (float) Math.sin(a - 0.9f) * far * 0.8f, x, y, z, 0.01f, 0.09f,
				pink, pale, 0, 1 - f.t * f.t);
			f.b.card("sword", x, y, z, 0.1f, 0.3f, f.age * 0.8f + i, 0, 1, pale, 1 - f.t * f.t);
		}
		for (int i = 0; i < 4; i++) f.slash(0.15f + i * 0.14f, 0, 1.3f, 0, 1.5f, i % 2 == 0 ? 0.8f : -0.8f, pink);
		f.burst("spark", 14, pink, pale, 2, 1.5f, 0.13f, 0.3f);
	}

	/** The Radical: everything it held goes off at once, in bolts, and the ground takes them. */
	private static void discharge(Fx f) {
		int sea = 0x18E0B8, pale = 0xD8FFF4;
		f.flash(sea, 1.3f);
		f.sigil("swirl", 2.4f, sea, pale);
		f.wave(0, 3, sea);
		f.wave(0.2f, 2.4f, pale);
		float left = 1 - f.t;
		for (int i = 0; i < 7; i++) {
			float a = i * TAU / 7 + f.seed, far = 0.6f + f.out(0, 0.7f) * 1.8f;
			f.bolt(0, 1.6f, 0, (float) Math.cos(a) * far, 0.08f, (float) Math.sin(a) * far, 0.3f, i, sea, pale, 0.05f, left);
		}
		f.nova(0.1f, 1.6f, 2.4f, sea, pale);
		f.burst("spark", 20, sea, pale, 2.4f, 1.8f, 0.15f, 0.3f);
	}
}
