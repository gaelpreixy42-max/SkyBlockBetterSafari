package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * The Wither Cloak Sword's Creeper Veil, drawn our own way, in place of the charged creepers:
 * six crystals turning round the player, arcs of energy jumping between them, two ribbons of
 * light, and at the feet a seal inside a ring that empties as the veil runs out. It opens with a
 * shock wave and breaks apart when it ends.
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
	private static final float RADIUS = 1.25f;
	/** How far from the player a creeper of the veil may first be seen. */
	private static final double SEEK = 8;
	/** A creeper's own health: a mob with more than this is one to fight. */
	private static final float MOST_HEALTH = 20;
	private static final int SHARDS = 6;
	private static final int RING = 48;
	private static final float TURN = (float) (Math.PI * 2);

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
		LevelRenderEvents.COLLECT_SUBMITS.register(WitherCloak::render);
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
		Vec3 feet = client.player.getPosition(partial).subtract(context.levelState().cameraRenderState.pos);
		long age = since != 0 ? now - since : ageAtBreak + (now - broke);
		// 0 while the veil holds, up to 1 as it breaks apart.
		float burst = since != 0 ? 0 : (now - broke) / (float) BREAK_MILLIS;
		float open = (float) easeOut(Math.min(1, age / (double) OPEN_MILLIS));
		float left = Math.max(0, 1 - age / (float) LASTS_MILLIS);
		boolean ending = since != 0 && LASTS_MILLIS - age < ENDING_MILLIS;
		float pulse = 0.5f + 0.5f * (float) Math.sin(age / (ending ? 60.0 : 320.0));

		AuraBrush brush = new AuraBrush(context.submitNodeCollector(), (float) feet.x, (float) feet.y, (float) feet.z);
		brush.fade = 1 - burst;
		float spin = age / 1000f * 1.9f;
		float radius = RADIUS * (0.25f + 0.75f * open) * (1 + burst * 1.1f);

		seal(brush, spin, radius, open, pulse, first, second);
		countdown(brush, spin, radius * 1.12f, left, ending ? pulse : 0, first, second);

		float[][] hearts = new float[SHARDS][];
		for (int i = 0; i < SHARDS; i++) {
			float angle = spin + i * TURN / SHARDS;
			float lift = (float) Math.sin(age / 300.0 + i * TURN / SHARDS * 2) * 0.13f;
			// They rise out of the ground one after another.
			float risen = (float) easeOut(Math.max(0, Math.min(1, (age - i * 45) / (double) OPEN_MILLIS)));
			float x = (float) Math.cos(angle) * radius;
			float y = 0.1f + 0.75f * risen + lift - burst * burst * 0.5f;
			float z = (float) Math.sin(angle) * radius;
			hearts[i] = new float[] {x, y, z};
			float size = risen * (ending ? 0.85f + 0.25f * pulse : 1);
			if (size <= 0.02f) continue;
			int colour = i % 2 == 0 ? first : second;
			float tip = (float) Math.sin(age / 420.0 + i) * 0.25f;
			brush.card("glow", x, y, z, 0.27f * size, colour, 0.6f);
			brush.card("shard", x, y, z, 0.13f * size, 0.3f * size, tip, 0, 1, colour, 1);
			brush.card("shard", x, y, z, 0.06f * size, 0.17f * size, tip, 0, 1, mix(colour, 0xFFFFFF, 0.75), 1);
			brush.card("spark", x, y + 0.02f, z, 0.11f * size, 0.11f * size, age / 500f + i, 0, 1, 0xFFFFFF,
				Math.max(0, (float) Math.sin(age / 210.0 + i * 2.1)) * 0.8f);
		}

		if (burst == 0 && open >= 1) arcs(brush, hearts, age, first, second);
		if (open >= 1 || burst > 0) {
			ribbon(brush, age, radius * 0.96f, 0.45f, 1, first, second);
			ribbon(brush, age, radius * 1.04f, 1.15f, -1, second, first);
		}

		// A few motes rising off the seal.
		for (int i = 0; i < 12; i++) {
			float t = (age / 1500f + i * 0.173f) % 1;
			float a = i * 2.4f + age / 1400f;
			float r = radius * (0.75f + 0.4f * (float) Math.abs(noise(i, 0, 1)));
			brush.card("spark", (float) Math.cos(a) * r, 0.1f + t * 1.5f, (float) Math.sin(a) * r, 0.06f,
				i % 2 == 0 ? first : second, (float) Math.sin(t * Math.PI) * open);
		}

		// Shock waves: one as it opens, one as it breaks.
		if (age < 600 && burst == 0) {
			brush.flat("ring", 0.07f, 0.3f + (float) easeOut(age / 600.0) * 2.4f, 0, first, 1 - age / 600f);
		}
		if (burst > 0) {
			float out = (float) easeOut(burst);
			brush.flat("ring", 0.07f, RADIUS + out * 2, 0, second, 1);
			brush.flat("ring", 0.08f, RADIUS * 0.7f + out * 1.3f, 0, first, 1);
			for (int i = 0; i < 20; i++) {
				float a = i * 2.4f;
				float far = RADIUS + out * 1.6f;
				brush.card("shard", (float) Math.cos(a) * far, 0.2f + (i % 5) * 0.25f + out * 0.6f - burst * burst,
					(float) Math.sin(a) * far, 0.05f, 0.11f, burst * 6 + i, 0, 1, i % 2 == 0 ? first : second, 1);
			}
		}
		brush.flush();
	}

	/** The seal under the player, faint enough to see the ground through. */
	private static void seal(AuraBrush brush, float spin, float radius, float open, float pulse, int first, int second) {
		brush.flat("glow", 0.025f, radius * 1.4f, 0, first, 0.3f * open);
		brush.flat("star", 0.035f, radius * 1.05f, spin * 0.35f, first, (0.55f + 0.2f * pulse) * open);
		brush.flat("runes", 0.045f, radius * 0.72f, -spin * 0.6f, second, (0.4f + 0.3f * pulse) * open);
	}

	/** The ring round the seal, which empties as the veil runs out, a light at its end. */
	private static void countdown(AuraBrush brush, float spin, float radius, float left, float hurry, int first, int second) {
		int pieces = (int) Math.ceil(RING * left);
		float thick = 0.04f + 0.025f * hurry;
		float x = 0, z = 0;
		for (int i = 0; i < pieces; i++) {
			float from = -spin / 2 + i * TURN / RING;
			float to = from + TURN / RING;
			int colour = mix(first, second, 0.5 + 0.5 * Math.sin(i * TURN / RING * 2 - spin * 2));
			x = (float) Math.cos(to) * radius;
			z = (float) Math.sin(to) * radius;
			brush.streak((float) Math.cos(from) * radius, 0.06f, (float) Math.sin(from) * radius, x, 0.06f, z, thick, thick,
				colour, mix(colour, 0xFFFFFF, 0.6), 1, 1);
		}
		if (pieces > 0 && pieces < RING) {
			brush.card("glow", x, 0.08f, z, 0.22f, second, 1);
			brush.card("spark", x, 0.08f, z, 0.17f, 0xFFFFFF, 1);
		}
	}

	/** A band of light going round, bright at its head and thinning behind. */
	private static void ribbon(AuraBrush brush, long age, float radius, float height, int way, int colour, int heart) {
		float head = age / 1000f * 2.7f * way + height * 3;
		float[] before = null;
		for (int i = 0; i <= 20; i++) {
			float t = i / 20f;
			float a = head - way * t * 2.8f;
			float[] here = {(float) Math.cos(a) * radius, height + (float) Math.sin(a) * 0.22f, (float) Math.sin(a) * radius,
				0.07f * (1 - t * 0.85f), 1 - t};
			if (before != null) brush.strip(before, here, colour, mix(heart, 0xFFFFFF, 0.5), 0.85f);
			before = here;
		}
	}

	/** Jagged arcs between neighbouring crystals, a few at a time, redrawn many times a second. */
	private static void arcs(AuraBrush brush, float[][] hearts, long age, int first, int second) {
		long beat = age / 70;
		for (int i = 0; i < SHARDS; i++) {
			// Which pairs spark changes a few times a second.
			if (noise(i, age / 210, 0) < 0.25) continue;
			float[] from = hearts[i];
			float[] to = hearts[(i + 1) % SHARDS];
			float x = from[0], y = from[1], z = from[2];
			for (int step = 1; step <= 6; step++) {
				float s = step / 6f;
				float shake = step < 6 ? 1 : 0;
				float nx = from[0] + (to[0] - from[0]) * s + (float) noise(i, beat, step) * 0.09f * shake;
				float ny = from[1] + (to[1] - from[1]) * s + (float) noise(i, beat, step + 7) * 0.18f * shake;
				float nz = from[2] + (to[2] - from[2]) * s + (float) noise(i, beat, step + 13) * 0.09f * shake;
				int colour = i % 2 == 0 ? first : second;
				brush.streak(x, y, z, nx, ny, nz, 0.022f, 0.022f, colour, mix(colour, 0xFFFFFF, 0.6), 0.9f, 0.9f);
				x = nx;
				y = ny;
				z = nz;
			}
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

	static int mix(int a, int b, double t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return (r << 16) | (g << 8) | bl;
	}
}
