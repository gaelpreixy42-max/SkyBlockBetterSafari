package dev.sbbs.client;

import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

import static dev.sbbs.client.WitherCloak.argb;
import static dev.sbbs.client.WitherCloak.around;
import static dev.sbbs.client.WitherCloak.easeOut;
import static dev.sbbs.client.WitherCloak.mix;
import static dev.sbbs.client.WitherCloak.noise;

/** The deaths of the mobs that have a look of their own: one each, in its colours. */
final class CustomDeaths {

	enum Style {
		/** Not one of ours: the plain burst. */
		BASIC(750),
		EXTREMIST(700),
		FANATIC(1600),
		MAXOR(1500),
		STORM(1400),
		GOLDOR(1700),
		NECRON(2000),
		SERAPH(1800),
		REVENANT(1900),
		TARANTULA(1800),
		DEMONLORD(1900);

		final long millis;

		Style(long millis) {
			this.millis = millis;
		}
	}

	private static final double TURN = Math.PI * 2;
	private static final int[] TIER_COLOURS = {0x8F5CFF, 0x3FB0FF, 0xE03CF0, 0xFF2F5E};

	private CustomDeaths() {
	}

	/** @param t how far through, from 0 to 1 */
	static void draw(Style style, int tier, Vec3 feet, double height, double t, int seed) {
		switch (style) {
			case EXTREMIST -> VoidlingAura.implode(feet, t);
			case FANATIC -> ritual(feet, height, t);
			case MAXOR -> shatter(feet, height, t, seed);
			case STORM -> thunder(feet, height, t, seed);
			case GOLDOR -> swords(feet, t);
			case NECRON -> supernova(feet, height, t, seed);
			case SERAPH -> ascension(feet, tier, t, seed);
			case REVENANT -> grave(feet, tier, t, seed);
			case TARANTULA -> web(feet, tier, t, seed);
			case DEMONLORD -> hellgate(feet, tier, t, seed);
			case BASIC -> {
			}
		}
	}

	/** The Fanatic: a last ritual. A rune circle, a column of red light, its stones spiralling away. */
	private static void ritual(Vec3 feet, double height, double t) {
		int red = 0xFF488C;
		double fade = t < 0.75 ? 1 : (1 - t) / 0.25;
		double grow = easeOut(t * 3);
		circle(feet, 2.0 * grow, 0.05, argb(fade, red), 4f);
		circle(feet, 1.4 * grow, 0.05, argb(fade, 0xBE185D), 2f);
		for (int i = 0; i < 5; i++) {
			// A five-pointed star, drawn point to every other point.
			double from = t * 2 + i * TURN / 5;
			Gizmos.line(around(feet, from, 1.4 * grow, 0.06), around(feet, from + 2 * TURN / 5, 1.4 * grow, 0.06),
				argb(fade, red), 2.5f);
		}
		for (int i = 0; i < 10; i++) {
			double a = i * TURN / 10 - t * 3;
			double tall = easeOut(t * 1.6) * (5 + (i % 3));
			Gizmos.line(around(feet, a, 0.55 * fade, 0), around(feet, a, 0.15, tall), argb(fade * 0.7, red), 3f);
		}
		for (int i = 0; i < 8; i++) {
			double a = i * TURN / 8 + t * 9;
			Vec3 at = around(feet, a, 1.3 * (1 - t), height * 0.5 + t * 4);
			diamond(at, a, 0.3 * fade, red, fade);
		}
	}

	/** Maxor: the energy crystals break apart and rain down, inside a cage that bursts open. */
	private static void shatter(Vec3 feet, double height, double t, int seed) {
		int violet = 0xC04BFF;
		Vec3 heart = feet.add(0, height * 0.55, 0);
		double fade = 1 - t;
		double size = 0.6 + easeOut(t) * 4;
		Vec3[] sides = new Vec3[4];
		for (int k = 0; k < 4; k++) {
			sides[k] = around(heart, t * 4 + k * TURN / 4, size, 0);
		}
		Vec3 top = heart.add(0, size, 0);
		Vec3 bottom = heart.add(0, -size, 0);
		for (int k = 0; k < 4; k++) {
			Gizmos.line(top, sides[k], argb(fade, violet), 3f);
			Gizmos.line(bottom, sides[k], argb(fade, violet), 3f);
			Gizmos.line(sides[k], sides[(k + 1) % 4], argb(fade, 0xF3D6FF), 2f);
		}
		for (int i = 0; i < 22; i++) {
			double up = noise(i, seed, 1);
			double flat = Math.sqrt(Math.max(0, 1 - up * up));
			double a = i * 2.4;
			double far = easeOut(t) * (2.5 + 2 * Math.abs(noise(i, seed, 2)));
			Vec3 at = heart.add(Math.cos(a) * flat * far, up * far - 3.5 * t * t, Math.sin(a) * flat * far);
			if (at.y < feet.y) at = new Vec3(at.x, feet.y + 0.05, at.z);
			diamond(at, a + t * 12, 0.28 * fade + 0.06, mix(violet, 0xFFFFFF, i % 3 * 0.25), fade);
		}
	}

	/** Storm: its own lightning comes down on it, and runs out along the ground. */
	private static void thunder(Vec3 feet, double height, double t, int seed) {
		int blue = 0x57C8FF;
		int gold = 0xFFF27A;
		double fade = t < 0.6 ? 1 : (1 - t) / 0.4;
		long beat = (long) (t * 22);
		// Three strikes, one after another.
		for (int strike = 0; strike < 3; strike++) {
			double since = t - strike * 0.22;
			if (since < 0 || since > 0.2) continue;
			Vec3 to = around(feet, strike * 2.3 + seed, strike * 0.7, 0);
			bolt(to.add(noise(strike, seed, 3), 12, noise(strike, seed, 4)), to, 10, 0.55, strike, beat,
				argb(1 - since * 3, strike == 1 ? gold : blue), 7f);
		}
		for (int i = 0; i < 9; i++) {
			double a = i * TURN / 9 + noise(i, seed, 5);
			double reach = easeOut(t) * (3 + Math.abs(noise(i, seed, 6)) * 2);
			bolt(feet.add(0, 0.1, 0), around(feet, a, reach, 0.1), 6, 0.3, i + 7, beat,
				argb(fade, i % 3 == 0 ? gold : blue), 2.5f);
		}
		for (int i = 0; i < 6; i++) {
			Vec3 from = feet.add(noise(i, beat, 8) * 1.2, height * 0.5 + noise(i, beat, 9) * 1.5, noise(i, beat, 10) * 1.2);
			bolt(from, from.add(noise(i, beat, 11), noise(i, beat, 12), noise(i, beat, 13)), 4, 0.2, i, beat,
				argb(fade, 0xFFFFFF), 2f);
		}
		circle(feet, 0.4 + easeOut(t) * 4.5, 0.08, argb(1 - t, blue), (float) (1 + 6 * (1 - t)));
	}

	/** Goldor: golden swords drop from above and plant themselves round it, then a wave goes out. */
	private static void swords(Vec3 feet, double t) {
		int gold = 0xFFC928;
		double fade = t < 0.8 ? 1 : (1 - t) / 0.2;
		for (int i = 0; i < 6; i++) {
			double a = i * TURN / 6;
			double fall = Math.max(0, Math.min(1, (t - i * 0.05) / 0.25));
			double y = 7 * (1 - fall * fall);
			Vec3 tip = around(feet, a, 2.2, y);
			Vec3 guard = tip.add(0, 1.7, 0);
			Vec3 pommel = tip.add(0, 2.3, 0);
			Vec3 side = new Vec3(-Math.sin(a) * 0.45, 0, Math.cos(a) * 0.45);
			Gizmos.rect(tip, guard.add(side.scale(0.35)), guard, guard.subtract(side.scale(0.35)),
				GizmoStyle.fill(argb(fade * 0.75, gold)));
			Gizmos.line(tip, guard, argb(fade, 0xFFF4C0), 3f);
			Gizmos.line(guard.add(side), guard.subtract(side), argb(fade, gold), 5f);
			Gizmos.line(guard, pommel, argb(fade, 0x8A6414), 4f);
			if (fall >= 1) {
				double hit = Math.min(1, (t - i * 0.05 - 0.25) / 0.3);
				circle(around(feet, a, 2.2, 0), 0.2 + hit, 0.05, argb((1 - hit) * fade, gold), 3f);
			}
		}
		if (t > 0.55) {
			double out = easeOut((t - 0.55) / 0.45);
			circle(feet, 2.2 + out * 3.5, 0.1, argb(1 - out, gold), (float) (1 + 8 * (1 - out)));
			circle(feet, 2.2 * (1 - out), 0.1 + out * 3, argb(1 - out, 0xFFF4C0), 4f);
			for (int i = 0; i < 18; i++) {
				Vec3 at = around(feet, i * TURN / 18, 0.4 + (i % 4) * 0.35, out * (2 + i % 5));
				Gizmos.line(at, at.add(0, 0.35, 0), argb(1 - out, gold), 3f);
			}
		}
	}

	/** Necron: everything is drawn into a red star that then blows apart. */
	private static void supernova(Vec3 feet, double height, double t, int seed) {
		int red = 0xFF2A2A;
		int ember = 0xFFC0A0;
		Vec3 heart = feet.add(0, height * 0.55, 0);
		if (t < 0.4) {
			double in = t / 0.4;
			double radius = 3.2 * (1 - in * in) + 0.15;
			sphere(heart, radius, t * 9, argb(0.4 + in * 0.6, red), 2.5f);
			for (int i = 0; i < 30; i++) {
				double y = noise(i, seed, 1);
				double flat = Math.sqrt(Math.max(0, 1 - y * y));
				Vec3 way = new Vec3(Math.cos(i * 2.4) * flat, y, Math.sin(i * 2.4) * flat);
				double far = 4.5 * (1 - in);
				Gizmos.line(heart.add(way.scale(far + 0.6)), heart.add(way.scale(far)), argb(in, ember), 3f);
			}
			return;
		}
		double out = easeOut((t - 0.4) / 0.6);
		double fade = 1 - (t - 0.4) / 0.6;
		sphere(heart, 0.3 + out * 5, t * 3, argb(fade, mix(ember, red, out)), (float) (1 + 6 * fade));
		circle(feet, 0.3 + out * 6, 0.08, argb(fade, red), (float) (1 + 9 * fade));
		for (int i = 0; i < 8; i++) {
			double a = i * TURN / 8 + t * 2;
			Gizmos.line(around(feet, a, 0.6 * fade, 0), around(feet, a + 0.6, 0.25 * fade, 7 * out), argb(fade, red), 5f);
		}
		for (int i = 0; i < 26; i++) {
			double a = i * 2.4 + seed;
			double far = out * (1 + 3 * Math.abs(noise(i, seed, 2)));
			Vec3 at = heart.add(Math.cos(a) * far, noise(i, seed, 3) * 2 * out - 2.5 * out * out, Math.sin(a) * far);
			Gizmos.line(at, at.add(0, 0.22, 0), argb(fade, i % 3 == 0 ? ember : red), 4f);
		}
	}

	/** The Seraph: its wings open as light and rise with its halo, leaving feathers behind. */
	private static void ascension(Vec3 feet, int tier, double t, int seed) {
		int colour = TIER_COLOURS[Math.max(1, Math.min(4, tier)) - 1];
		int light = mix(colour, 0xFFFFFF, 0.65);
		double fade = t < 0.6 ? 1 : (1 - t) / 0.4;
		double open = easeOut(t * 2.5);
		double rise = t * t * 4;
		Vec3 root = feet.add(0, 2 + rise, 0);
		for (int wing = 0; wing < Math.max(1, tier - 1); wing++) {
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 7; i++) {
					double lift = 0.9 - wing * 0.65 - i * 0.2 + Math.sin(t * 14 - wing) * 0.15;
					double length = (2.4 - i * 0.22) * (0.7 + tier * 0.12) * open;
					Vec3 end = root.add(side * Math.cos(lift) * length, Math.sin(lift) * length, 0);
					Gizmos.line(root, end, argb(fade * 0.9, i % 2 == 0 ? light : colour), 4f);
				}
			}
		}
		circle(root, 0.5, 1.3 + rise * 0.3, argb(fade, light), 5f);
		if (tier >= 4) circle(root, 0.85, 1.55 + rise * 0.45, argb(fade, colour), 3f);
		for (int i = 0; i < 8 + tier * 5; i++) {
			// Feathers drifting down, swaying as they go.
			double start = feet.y + 1.2 + Math.abs(noise(i, seed, 1)) * 2.5;
			double y = Math.max(feet.y + 0.06, start - t * (1.5 + Math.abs(noise(i, seed, 2)) * 2));
			double a = i * 2.4 + Math.sin(t * 6 + i) * 0.3;
			double r = 0.4 + Math.abs(noise(i, seed, 3)) * 2 * easeOut(t);
			Vec3 at = new Vec3(feet.x + Math.cos(a) * r, y, feet.z + Math.sin(a) * r);
			Gizmos.line(at, at.add(Math.sin(t * 9 + i) * 0.18, 0.1, Math.cos(t * 9 + i) * 0.18),
				argb(1 - t, i % 3 == 0 ? light : colour), 3f);
		}
		circle(feet, 0.3 + easeOut(t) * (1.5 + tier * 0.6), 0.06, argb(1 - t, colour), 4f);
		if (tier >= 4) {
			Gizmos.line(feet, feet.add(0, 12 * open, 0), argb(fade * 0.8, light), (float) (10 * fade));
		}
	}

	/** The Revenant: the grave takes it back. Hands of bone come up, a stone rises, its soul leaves. */
	private static void grave(Vec3 feet, int tier, double t, int seed) {
		int[] colours = {0x7CFC5A, 0xC8FF3C, 0xFFB020, 0xFF3030, 0xFF6A00};
		int colour = colours[Math.max(1, Math.min(5, tier)) - 1];
		int bone = 0xD2CBAC;
		double fade = t < 0.7 ? 1 : (1 - t) / 0.3;
		// The ground splits.
		for (int i = 0; i < 7; i++) {
			double a = i * TURN / 7 + noise(i, seed, 1) * 0.4;
			bolt(feet.add(0, 0.05, 0), around(feet, a, easeOut(t * 3) * (1.6 + tier * 0.25), 0.05), 5, 0.18, i, seed,
				argb(fade, colour), 4f);
		}
		// Hands of bone reach up, and go back down with it.
		double reach = Math.sin(Math.min(1, t * 1.15) * Math.PI);
		for (int hand = 0; hand < 3 + tier; hand++) {
			double a = hand * TURN / (3 + tier) + seed;
			Vec3 base = around(feet, a, 1.1, 0);
			Vec3 wrist = around(feet, a, 0.75, reach * 1.1);
			Gizmos.line(base, wrist, argb(fade, bone), 6f);
			for (int finger = -1; finger <= 1; finger++) {
				Vec3 knuckle = around(feet, a + finger * 0.2, 0.55, reach * 1.45);
				Gizmos.line(wrist, knuckle, argb(fade, bone), 3f);
				Gizmos.line(knuckle, around(feet, a + finger * 0.2, 0.3, reach * 1.3), argb(fade, bone), 2f);
			}
		}
		// A gravestone rises behind.
		double up = easeOut(Math.max(0, t - 0.2) * 2.5) * 1.9;
		if (up > 0.05) {
			Vec3 a = feet.add(-0.65, 0, 0.9);
			Vec3 b = feet.add(0.65, 0, 0.9);
			Vec3 c = feet.add(0.65, up, 0.9);
			Vec3 d = feet.add(-0.65, up, 0.9);
			Gizmos.rect(a, b, c, d, GizmoStyle.fill(argb(fade * 0.85, 0x44403C)));
			Vec3 peak = feet.add(0, up + 0.35, 0.9);
			Gizmos.line(a, d, argb(fade, bone), 3f);
			Gizmos.line(d, peak, argb(fade, bone), 3f);
			Gizmos.line(peak, c, argb(fade, bone), 3f);
			Gizmos.line(c, b, argb(fade, bone), 3f);
			Gizmos.line(feet.add(0, up * 0.3, 0.88), feet.add(0, up * 0.85, 0.88), argb(fade, colour), 5f);
			Gizmos.line(feet.add(-0.3, up * 0.68, 0.88), feet.add(0.3, up * 0.68, 0.88), argb(fade, colour), 5f);
		}
		// The soul leaves, winding upwards.
		for (int strand = 0; strand < 3; strand++) {
			Vec3 last = null;
			for (int i = 0; i <= 16; i++) {
				double s = easeOut(t) - i * 0.035;
				if (s < 0) break;
				Vec3 at = around(feet, s * 9 + strand * TURN / 3, 0.45 * (1 - s) + 0.06, 0.8 + s * (3 + tier * 0.4));
				if (last != null) Gizmos.line(last, at, argb(fade * (1 - i / 17.0), mix(colour, 0xFFFFFF, 0.4)), 4f);
				last = at;
			}
		}
		// The Atoned Horror goes with a blast of its own fire.
		if (tier >= 5 && t > 0.5) {
			double out = easeOut((t - 0.5) / 0.5);
			sphere(feet.add(0, 1, 0), 0.3 + out * 4, t * 4, argb(1 - out, colour), (float) (1 + 6 * (1 - out)));
			circle(feet, out * 6, 0.1, argb(1 - out, 0xFFF0A0), (float) (1 + 8 * (1 - out)));
		}
	}

	/** The Tarantula: a web snaps open under it, its brood scatters, and threads pull it skywards. */
	private static void web(Vec3 feet, int tier, double t, int seed) {
		int[] colours = {0xFF3B3B, 0xD05CFF, 0x7CFF3C, 0xFF7A1A, 0x3CFFD0};
		int colour = colours[Math.max(1, Math.min(5, tier)) - 1];
		int silk = 0xF2F2F2;
		double fade = t < 0.65 ? 1 : (1 - t) / 0.35;
		double open = easeOut(t * 2.4);
		double reach = (2.2 + tier * 0.35) * open;
		int threads = 10;
		for (int i = 0; i < threads; i++) {
			double a = i * TURN / threads + seed;
			Gizmos.line(feet.add(0, 0.06, 0), around(feet, a, reach, 0.06), argb(fade, silk), 2f);
			for (int ring = 1; ring <= 4; ring++) {
				double r = reach * ring / 4.0;
				Gizmos.line(around(feet, a, r, 0.06), around(feet, a + TURN / threads, r * 0.94, 0.06),
					argb(fade * 0.85, ring == 4 ? colour : silk), ring == 4 ? 3f : 1.5f);
			}
		}
		// The brood runs off in all directions.
		for (int i = 0; i < 4 + tier * 3; i++) {
			double a = i * 2.4 + seed;
			double far = easeOut(t) * (2.5 + Math.abs(noise(i, seed, 1)) * 3);
			double hop = Math.abs(Math.sin(t * 16 + i)) * 0.25;
			Vec3 at = around(feet, a + Math.sin(t * 9 + i) * 0.2, far, 0.15 + hop);
			Gizmos.line(at.add(-0.09, 0, 0), at.add(0.09, 0, 0), argb(1 - t, colour), 7f);
			for (int side = -1; side <= 1; side += 2) {
				Gizmos.line(at, at.add(Math.cos(a + side * 1.6) * 0.3, -0.12, Math.sin(a + side * 1.6) * 0.3),
					argb(1 - t, silk), 1.5f);
			}
		}
		// Threads drawn up from the web into one point.
		double up = easeOut(Math.max(0, t - 0.25) / 0.75);
		Vec3 knot = feet.add(0, 0.8 + up * (3.5 + tier * 0.4), 0);
		for (int i = 0; i < 6; i++) {
			Gizmos.line(around(feet, i * TURN / 6 + t * 3, reach * 0.6 * (1 - up), 0.1), knot, argb(fade * 0.8, silk), 1.5f);
		}
		sphere(knot, 0.15 + 0.5 * Math.sin(up * Math.PI), t * 8, argb(fade, colour), 2.5f);
		if (tier >= 5 && t > 0.55) {
			double out = easeOut((t - 0.55) / 0.45);
			sphere(feet.add(0, 0.8, 0), 0.3 + out * 4.5, t * 4, argb(1 - out, colour), (float) (1 + 6 * (1 - out)));
			circle(feet, out * 6.5, 0.1, argb(1 - out, 0xE8FFF6), (float) (1 + 8 * (1 - out)));
		}
	}

	/** The Demonlord: a gate opens in the ground, fire climbs round it, and its rods are flung out. */
	private static void hellgate(Vec3 feet, int tier, double t, int seed) {
		int[] colours = {0xFF8A1E, 0xFFC61E, 0xFF2A14, 0x38D4FF};
		int colour = colours[Math.max(1, Math.min(4, tier)) - 1];
		double fade = t < 0.7 ? 1 : (1 - t) / 0.3;
		double open = easeOut(t * 2.5);
		double reach = (1.6 + tier * 0.35) * open;
		// The sigil: two rings and a five-pointed star, turning.
		circle(feet, reach, 0.06, argb(fade, colour), 4f);
		circle(feet, reach * 0.72, 0.06, argb(fade, mix(colour, 0xFFFFFF, 0.5)), 2f);
		for (int i = 0; i < 5; i++) {
			double a = i * TURN / 5 + t * 2 + seed;
			Gizmos.line(around(feet, a, reach, 0.06), around(feet, a + 2 * TURN / 5, reach, 0.06), argb(fade, colour), 2.5f);
		}
		// Tongues of fire spiral up from it.
		double climb = easeOut(Math.max(0, t - 0.1) * 1.4);
		for (int strand = 0; strand < 3 + tier; strand++) {
			Vec3 last = null;
			for (int i = 0; i <= 12; i++) {
				double s = i / 12.0 * climb;
				Vec3 at = around(feet, strand * TURN / (3 + tier) + s * 5 + t * 6, reach * (1 - s * 0.75),
					s * (3 + tier * 0.6));
				if (last != null) {
					Gizmos.line(last, at, argb(fade * (1 - i / 15.0), mix(colour, 0xFFF4C0, 1 - i / 12.0)), 7f - i * 0.4f);
				}
				last = at;
			}
		}
		// The rods fly apart and fall.
		for (int i = 0; i < 12; i++) {
			double a = i * TURN / 12 + seed;
			double far = easeOut(t) * (2 + Math.abs(noise(i, seed, 1)) * 2);
			double y = Math.max(0.1, 1.2 + t * 4 * (0.6 + Math.abs(noise(i, seed, 2)) * 0.4) - t * t * 5);
			Vec3 mid = around(feet, a, far, y);
			double spin = t * 14 + i;
			Vec3 half = new Vec3(Math.cos(spin) * 0.25, Math.sin(spin) * 0.25, 0);
			Gizmos.line(mid.subtract(half), mid.add(half), argb(1 - t * t, colour), 6f);
		}
		if (tier >= 4 && t > 0.55) {
			double out = easeOut((t - 0.55) / 0.45);
			sphere(feet.add(0, 1.2, 0), 0.3 + out * 5, t * 4, argb(1 - out, colour), (float) (1 + 6 * (1 - out)));
			circle(feet, out * 7, 0.1, argb(1 - out, 0xEAFFFF), (float) (1 + 8 * (1 - out)));
		}
	}

	private static void bolt(Vec3 from, Vec3 to, int steps, double jag, int which, long beat, int colour, float width) {
		Vec3 last = from;
		for (int i = 1; i <= steps; i++) {
			Vec3 next = from.lerp(to, i / (double) steps);
			if (i < steps) {
				next = next.add(noise(which, beat, i) * jag, noise(which, beat, i + 20) * jag * 0.4,
					noise(which, beat, i + 40) * jag);
			}
			Gizmos.line(last, next, colour, width);
			last = next;
		}
	}

	private static void diamond(Vec3 heart, double turn, double size, int colour, double fade) {
		Vec3 top = heart.add(0, size, 0);
		Vec3 bottom = heart.add(0, -size, 0);
		Vec3 left = heart.add(Math.cos(turn) * size * 0.5, 0, Math.sin(turn) * size * 0.5);
		Vec3 right = heart.add(-Math.cos(turn) * size * 0.5, 0, -Math.sin(turn) * size * 0.5);
		Gizmos.rect(top, left, bottom, right, GizmoStyle.fill(argb(fade * 0.7, colour)));
		int edge = argb(fade, mix(colour, 0xFFFFFF, 0.5));
		Gizmos.line(top, left, edge, 1.5f);
		Gizmos.line(left, bottom, edge, 1.5f);
		Gizmos.line(bottom, right, edge, 1.5f);
		Gizmos.line(right, top, edge, 1.5f);
	}

	private static void sphere(Vec3 heart, double radius, double turn, int colour, float width) {
		circle(heart, radius, 0, colour, width);
		for (int ring = 0; ring < 3; ring++) {
			double facing = turn * 0.3 + ring * Math.PI / 3;
			Vec3 last = null;
			for (int i = 0; i <= 24; i++) {
				double a = i * TURN / 24;
				Vec3 at = heart.add(Math.cos(a) * Math.cos(facing) * radius, Math.sin(a) * radius,
					Math.cos(a) * Math.sin(facing) * radius);
				if (last != null) Gizmos.line(last, at, colour, width);
				last = at;
			}
		}
	}

	private static void circle(Vec3 centre, double radius, double height, int colour, float width) {
		for (int i = 0; i < 40; i++) {
			Gizmos.line(around(centre, i * TURN / 40, radius, height), around(centre, (i + 1) * TURN / 40, radius, height),
				colour, width);
		}
	}
}
