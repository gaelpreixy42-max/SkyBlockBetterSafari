package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * The Wither Cloak Sword's Creeper Veil, drawn our own way, in place of the charged creepers:
 * six crystals turning on themselves around the player, arcs of energy jumping between them,
 * motes with tails, and two rings at the feet, one of which empties as the veil runs out. It
 * opens with a shock wave and breaks apart when it ends.
 *
 * <p>Only a picture, and only around the player themselves: the creepers are still there for the
 * server and for hits, they are just not drawn. The veil is known from the two lines the game
 * says in chat, and forgotten after its longest duration if the second one is missed.
 */
public final class WitherCloak {

	private static final long LASTS_MILLIS = 10_000;
	/** How long past its time it is still believed in, for a slow server. */
	private static final long GRACE_MILLIS = 600;
	private static final long OPEN_MILLIS = 450;
	private static final long BREAK_MILLIS = 550;
	/** The end is announced by a faster pulse over this long. */
	private static final long ENDING_MILLIS = 2500;
	private static final double RADIUS = 1.25;
	/** How far from the player a creeper of the veil may first be seen. */
	private static final double SEEK = 8;
	/** A creeper's own health: a mob with more than this is one to fight. */
	private static final float MOST_HEALTH = 20;
	private static final int SHARDS = 6;
	private static final int MOTES = 9;
	private static final int RING = 48;
	private static final double TURN = Math.PI * 2;

	/** When the veil went up, or 0. */
	private static long since;
	/** When it went down, while it is still breaking apart, or 0. */
	private static long broke;
	private static long ageAtBreak;
	/** The creepers already known to be the veil's: they stay so however far behind they fall. */
	private static final Set<Integer> veil = new HashSet<>();

	private WitherCloak() {
	}

	/** A line of chat from the game, cleaned of colours. */
	public static void onChatMessage(String line) {
		if (line.equals("Creeper Veil Activated!")) {
			since = System.currentTimeMillis();
			broke = 0;
			veil.clear();
		} else if (line.startsWith("Creeper Veil De-activated")
			|| line.startsWith("Not enough mana! Creeper Veil De-activated")) {
			end(System.currentTimeMillis());
		}
	}

	private static void end(long now) {
		if (since == 0) return;
		ageAtBreak = now - since;
		broke = now;
		since = 0;
	}

	private static boolean active() {
		return since != 0 && ConfigManager.get().items.customWitherCloak
			&& System.currentTimeMillis() - since < LASTS_MILLIS + GRACE_MILLIS;
	}

	/**
	 * Whether this is one of the veil's own creepers, which ours stands in for.
	 *
	 * <p>The server moves them after the player, so on the run they trail several blocks behind:
	 * a new one is looked for well beyond the veil, and a known one is hidden wherever it is. The
	 * Ghosts of the Mist are charged, unseen creepers too, told apart by their far greater health.
	 */
	public static boolean hides(Entity entity) {
		if (!(entity instanceof Creeper creeper) || !ConfigManager.get().items.customWitherCloak) return false;
		boolean up = active();
		// They leave a moment after the veil does.
		boolean leaving = since == 0 && broke != 0;
		if (!up && !leaving) return false;
		if (!creeper.isPowered() || !creeper.isInvisible() || creeper.getHealth() > MOST_HEALTH) return false;
		if (veil.contains(creeper.getId())) return true;
		var player = Minecraft.getInstance().player;
		if (!up || player == null) return false;
		double x = creeper.getX() - player.getX();
		double z = creeper.getZ() - player.getZ();
		if (x * x + z * z >= SEEK * SEEK || Math.abs(creeper.getY() - player.getY()) >= SEEK) return false;
		veil.add(creeper.getId());
		return true;
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(WitherCloak::render);
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !ConfigManager.get().items.customWitherCloak) return;
		long now = System.currentTimeMillis();
		if (since != 0 && now - since >= LASTS_MILLIS + GRACE_MILLIS) end(now);
		if (broke != 0 && now - broke >= BREAK_MILLIS) broke = 0;
		if ((since == 0 && broke == 0)) return;

		var menus = ConfigManager.get().menus;
		int first = menus.fancyAccent == 0 ? 0xFF3B4E : menus.fancyAccent & 0xFFFFFF;
		int second = menus.fancyAccent2 == 0 ? 0xFFFFFF : menus.fancyAccent2 & 0xFFFFFF;

		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 feet = client.player.getPosition(partial);
		long age = since != 0 ? now - since : ageAtBreak + (now - broke);
		// 0 while the veil holds, up to 1 as it breaks apart.
		double burst = since != 0 ? 0 : (now - broke) / (double) BREAK_MILLIS;
		double open = easeOut(Math.min(1, age / (double) OPEN_MILLIS));
		double fade = 1 - burst;
		double left = Math.max(0, 1 - age / (double) LASTS_MILLIS);

		double spin = age / 1000.0 * 1.9;
		boolean ending = since != 0 && LASTS_MILLIS - age < ENDING_MILLIS;
		double pulse = 0.5 + 0.5 * Math.sin(age / (ending ? 60.0 : 320.0));
		double radius = RADIUS * (0.25 + 0.75 * open) * (1 + burst * 1.1);

		Vec3[] hearts = new Vec3[SHARDS];
		for (int i = 0; i < SHARDS; i++) {
			double angle = spin + i * TURN / SHARDS;
			double lift = Math.sin(age / 300.0 + i * TURN / SHARDS * 2) * 0.13;
			// They rise out of the ground one after another.
			double risen = easeOut(Math.max(0, Math.min(1, (age - i * 45) / (double) OPEN_MILLIS)));
			hearts[i] = around(feet, angle, radius, 0.1 + 0.75 * risen + lift - burst * burst * 0.5);
			double size = risen * fade * (ending ? 0.85 + 0.25 * pulse : 1);
			crystal(hearts[i], angle, age / 420.0 + i, size, i % 2 == 0 ? first : second, i % 2 == 0 ? second : first, fade);
		}

		if (burst == 0 && open >= 1) arcs(hearts, age, first, second);
		motes(feet, age, radius, fade, first, second);

		// The rings at the feet: the outer one empties with the time, the inner one turns the other way.
		int pieces = (int) Math.ceil(RING * left);
		for (int i = 0; i < pieces; i++) {
			double from = -spin / 2 + i * TURN / RING;
			int colour = mix(first, second, 0.5 + 0.5 * Math.sin(i * TURN / RING * 2 - age / 250.0));
			Gizmos.line(around(feet, from, radius, 0.05), around(feet, from + TURN / RING, radius, 0.05),
				argb(fade, colour), ending ? 3f + (float) pulse * 3 : 3.5f);
		}
		for (int i = 0; i < 12; i++) {
			double from = spin * 0.8 + i * TURN / 12;
			Gizmos.line(around(feet, from, radius * 0.68, 0.04), around(feet, from + 0.3, radius * 0.68, 0.04),
				argb(fade * (0.45 + 0.4 * pulse), second), 2f);
			Gizmos.line(around(feet, from, radius * 0.68, 0.04), around(feet, from, radius * 0.84, 0.04),
				argb(fade * 0.5, first), 1.5f);
		}

		// Shock waves: one as it opens, one as it breaks.
		if (age < 600 && burst == 0) wave(feet, 0.3 + easeOut(age / 600.0) * 2.4, 1 - age / 600.0, first);
		if (burst > 0) {
			wave(feet, RADIUS + easeOut(burst) * 2.0, fade, second);
			wave(feet, RADIUS * 0.7 + easeOut(burst) * 1.3, fade, first);
		}
	}

	/** An eight-faced crystal turning on itself, its faces catching the light in turn. */
	private static void crystal(Vec3 heart, double orbit, double turn, double size, int colour, int edge, double fade) {
		if (size <= 0.02) return;
		Vec3 top = heart.add(0, 0.5 * size, 0);
		Vec3 bottom = heart.add(0, -0.5 * size, 0);
		Vec3[] sides = new Vec3[4];
		for (int k = 0; k < 4; k++) {
			double a = orbit + turn + k * TURN / 4;
			sides[k] = heart.add(Math.cos(a) * 0.17 * size, 0, Math.sin(a) * 0.17 * size);
		}
		for (int k = 0; k < 4; k++) {
			Vec3 from = sides[k];
			Vec3 to = sides[(k + 1) % 4];
			double light = 0.5 + 0.5 * Math.cos(turn + (k + 0.5) * TURN / 4);
			int upper = mix(colour, 0xFFFFFF, light * 0.55);
			int lower = mix(colour, 0x000000, 0.35 - light * 0.3);
			Gizmos.rect(top, from, to, to, GizmoStyle.fill(argb(fade * (0.25 + 0.3 * light), upper)));
			Gizmos.rect(bottom, to, from, from, GizmoStyle.fill(argb(fade * (0.25 + 0.3 * light), lower)));
			int line = argb(fade, mix(colour, 0xFFFFFF, light * 0.6));
			Gizmos.line(top, from, line, 1.8f);
			Gizmos.line(bottom, from, line, 1.8f);
			Gizmos.line(from, to, argb(fade * 0.8, edge), 1.2f);
		}
		// The bright core.
		double core = 0.12 * size;
		Gizmos.line(heart.add(0, -core, 0), heart.add(0, core, 0), argb(fade, mix(colour, 0xFFFFFF, 0.8)), 4f);
	}

	/** Jagged arcs between neighbouring crystals, a few at a time, redrawn many times a second. */
	private static void arcs(Vec3[] hearts, long age, int first, int second) {
		long beat = age / 70;
		for (int i = 0; i < SHARDS; i++) {
			// Which pairs spark changes a few times a second.
			if (noise(i, age / 210, 0) < 0.15) continue;
			Vec3 from = hearts[i];
			Vec3 to = hearts[(i + 1) % SHARDS];
			Vec3 last = from;
			for (int step = 1; step <= 6; step++) {
				Vec3 next = from.lerp(to, step / 6.0);
				if (step < 6) {
					next = next.add(noise(i, beat, step) * 0.09, noise(i, beat, step + 7) * 0.2, noise(i, beat, step + 13) * 0.09);
				}
				Gizmos.line(last, next, argb(0.85, mix(i % 2 == 0 ? first : second, 0xFFFFFF, 0.45)), 1.6f);
				last = next;
			}
		}
	}

	/** Sparks circling up and down the veil, each dragging a tail that fades. */
	private static void motes(Vec3 feet, long age, double radius, double fade, int first, int second) {
		for (int m = 0; m < MOTES; m++) {
			Vec3 last = null;
			for (int tail = 0; tail < 7; tail++) {
				double t = (age - tail * 28) / 1000.0;
				double angle = -t * (2.6 + (m % 3) * 0.5) + m * TURN / MOTES;
				double height = 0.9 + 0.72 * Math.sin(t * (1.3 + (m % 4) * 0.22) + m * 1.7);
				Vec3 at = around(feet, angle, radius * (0.82 + 0.1 * (m % 3)), height);
				if (last != null) {
					Gizmos.line(last, at, argb(fade * (1 - tail / 7.0), m % 2 == 0 ? first : second), 3.2f - tail * 0.4f);
				}
				last = at;
			}
		}
	}

	private static void wave(Vec3 feet, double radius, double strength, int colour) {
		for (int i = 0; i < RING; i++) {
			Gizmos.line(around(feet, i * TURN / RING, radius, 0.06), around(feet, (i + 1) * TURN / RING, radius, 0.06),
				argb(strength, colour), (float) (1 + 5 * strength));
		}
	}

	/** A steady jumble between -1 and 1: the same for the same three numbers. */
	static double noise(int a, long b, int c) {
		double n = Math.sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453;
		return (n - Math.floor(n)) * 2 - 1;
	}

	static double easeOut(double t) {
		double back = 1 - Math.max(0, Math.min(1, t));
		return 1 - back * back * back;
	}

	static int argb(double alpha, int rgb) {
		// Never 0: a colour with no alpha at all may be read as solid.
		int a = (int) Math.round(Math.max(0.02, Math.min(1, alpha)) * 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	static int mix(int a, int b, double t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return (r << 16) | (g << 8) | bl;
	}

	static Vec3 around(Vec3 centre, double angle, double radius, double height) {
		return new Vec3(centre.x + Math.cos(angle) * radius, centre.y + height, centre.z + Math.sin(angle) * radius);
	}
}
