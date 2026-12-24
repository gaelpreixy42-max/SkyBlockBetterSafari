package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import static dev.sbbs.client.WitherCloak.argb;
import static dev.sbbs.client.WitherCloak.around;
import static dev.sbbs.client.WitherCloak.easeOut;
import static dev.sbbs.client.WitherCloak.mix;
import static dev.sbbs.client.WitherCloak.noise;

/**
 * A short burst where a mob dies: a flash, sparks flung out and falling, a ring on the ground
 * and a wisp rising. Mobs with a look of their own die their own way ({@link CustomDeaths}).
 *
 * <p>Decoration only: for mobs the player can see, nearby, and only once they are already dying.
 */
public final class DeathBurst {

	private static final double RANGE = 32;
	/** Bosses are large, and fought from further off. */
	private static final double BOSS_RANGE = 64;
	/** Enough for a pile killed at once without filling the screen. */
	private static final int MOST = 16;
	private static final double TURN = Math.PI * 2;

	private record Burst(Vec3 feet, double height, double width, long at, int seed, CustomDeaths.Style style,
			int tier) {
	}

	private static final List<Burst> bursts = new ArrayList<>();
	private static final Set<Entity> done = Collections.newSetFromMap(new WeakHashMap<>());
	private static ClientLevel level;

	private DeathBurst() {
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.level != level) {
			level = client.level;
			bursts.clear();
			done.clear();
		}
		var mobSettings = ConfigManager.get().mobs;
		if (client.player == null || level == null || !(mobSettings.deathBurst || mobSettings.mobSounds)
			|| !SafariLocation.inSkyBlock()) return;
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || mob instanceof ArmorStand
				// Of the players, only the Bloodfiend, which the server dresses up as one.
				|| mob instanceof Player && VoidlingAura.modelOf(mob) < VoidlingFlag.BLOODFIEND
				|| !mob.isDeadOrDying() || !done.add(mob)) continue;
			if (mob.isInvisible()) continue;
			var lord = WitherLords.of(mob);
			if (mob.distanceTo(client.player) > (lord != null ? BOSS_RANGE : RANGE)
				|| !client.player.hasLineOfSight(mob)) continue;
			MobSounds.death(mob, VoidlingAura.modelOf(mob), lord != null);
			// The Extremist's aura has its death already.
			if (VoidlingAura.owns(mob) || !mobSettings.deathBurst || bursts.size() >= MOST) continue;
			CustomDeaths.Style style = CustomDeaths.Style.BASIC;
			int tier = 0;
			int model = VoidlingAura.modelOf(mob);
			if (lord != null) {
				style = CustomDeaths.Style.valueOf(lord.name());
			} else if (model == VoidlingFlag.EXTREMIST) {
				style = CustomDeaths.Style.EXTREMIST;
			} else if (model == VoidlingFlag.FANATIC) {
				style = CustomDeaths.Style.FANATIC;
			} else if (model >= VoidlingFlag.DEFENDER) {
				style = CustomDeaths.Style.LAPIS;
				tier = 5 + model - VoidlingFlag.DEFENDER;
			} else if (model >= VoidlingFlag.MINER) {
				style = CustomDeaths.Style.LAPIS;
				tier = 4;
			} else if (model >= VoidlingFlag.EMERALD) {
				style = CustomDeaths.Style.LAPIS;
				tier = 3;
			} else if (model >= VoidlingFlag.REDSTONE) {
				style = CustomDeaths.Style.LAPIS;
				tier = 2;
			} else if (model >= VoidlingFlag.LAPIS) {
				style = CustomDeaths.Style.LAPIS;
			} else if (model >= VoidlingFlag.FLAMING_SPIDER) {
				style = CustomDeaths.Style.CRIMSON;
				tier = model - VoidlingFlag.FLAMING_SPIDER + 1;
			} else if (model >= VoidlingFlag.ZEALOT) {
				style = CustomDeaths.Style.ZEALOT;
				tier = model - VoidlingFlag.ZEALOT + 1;
			} else if (model >= VoidlingFlag.GHOUL) {
				style = CustomDeaths.Style.GHOUL;
				tier = model - VoidlingFlag.GHOUL + 1;
			} else if (model >= VoidlingFlag.BLOODFIEND) {
				style = CustomDeaths.Style.BLOODFIEND;
				tier = model - VoidlingFlag.BLOODFIEND + 1;
			} else if (model >= VoidlingFlag.SVEN) {
				style = CustomDeaths.Style.SVEN;
				tier = model - VoidlingFlag.SVEN + 1;
			} else if (model >= VoidlingFlag.DEMONLORD) {
				style = CustomDeaths.Style.DEMONLORD;
				tier = model - VoidlingFlag.DEMONLORD + 1;
			} else if (model >= VoidlingFlag.TARANTULA) {
				style = CustomDeaths.Style.TARANTULA;
				tier = model - VoidlingFlag.TARANTULA + 1;
			} else if (model >= VoidlingFlag.REVENANT) {
				style = CustomDeaths.Style.REVENANT;
				tier = model - VoidlingFlag.REVENANT + 1;
			} else if (model >= VoidlingFlag.SERAPH) {
				style = CustomDeaths.Style.SERAPH;
				tier = model - VoidlingFlag.SERAPH + 1;
			}
			bursts.add(new Burst(mob.position(), Math.max(0.5, Math.min(4, mob.getBbHeight())),
				Math.max(0.4, Math.min(3, mob.getBbWidth())), System.currentTimeMillis(), mob.getId(), style, tier));
		}
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(DeathBurst::render);
	}

	private static void render(LevelRenderContext context) {
		if (bursts.isEmpty()) return;
		var menus = ConfigManager.get().menus;
		int first = menus.fancyAccent == 0 ? 0xFF3B4E : menus.fancyAccent & 0xFFFFFF;
		int second = menus.fancyAccent2 == 0 ? 0xFFFFFF : menus.fancyAccent2 & 0xFFFFFF;
		long now = System.currentTimeMillis();
		for (Iterator<Burst> all = bursts.iterator(); all.hasNext(); ) {
			Burst burst = all.next();
			double t = (now - burst.at) / (double) burst.style.millis;
			if (t >= 1) {
				all.remove();
				continue;
			}
			if (burst.style == CustomDeaths.Style.BASIC) draw(burst, t, first, second);
			else CustomDeaths.draw(burst.style, burst.tier, burst.feet, burst.height, t, burst.seed);
		}
	}

	private static void draw(Burst burst, double t, int first, int second) {
		double out = easeOut(t);
		double fade = 1 - t;
		Vec3 heart = burst.feet.add(0, burst.height * 0.5, 0);

		// The flash: a star that shrinks away at once.
		if (t < 0.25) {
			double reach = burst.width * (0.4 + t * 2.4);
			int colour = argb(1 - t * 4, mix(first, 0xFFFFFF, 0.8));
			Gizmos.line(heart.add(-reach, 0, 0), heart.add(reach, 0, 0), colour, 4f);
			Gizmos.line(heart.add(0, -reach, 0), heart.add(0, reach, 0), colour, 4f);
			Gizmos.line(heart.add(0, 0, -reach), heart.add(0, 0, reach), colour, 4f);
		}

		// Sparks flung every way, slowing and falling.
		for (int i = 0; i < 18; i++) {
			double up = noise(i, burst.seed, 1);
			double flat = Math.sqrt(Math.max(0, 1 - up * up));
			double angle = i * 2.4 + burst.seed;
			double speed = (0.7 + 0.45 * Math.abs(noise(i, burst.seed, 2))) * (0.6 + burst.height * 0.5);
			Vec3 head = spark(heart, angle, flat, up, speed, t);
			Vec3 tail = spark(heart, angle, flat, up, speed, Math.max(0, t - 0.09));
			Gizmos.line(tail, head, argb(fade, i % 3 == 0 ? second : first), (float) (1 + 3 * fade));
		}

		// A ring running out along the ground.
		double radius = burst.width * 0.4 + out * (0.7 + burst.width);
		for (int i = 0; i < 32; i++) {
			Gizmos.line(around(burst.feet, i * TURN / 32, radius, 0.05), around(burst.feet, (i + 1) * TURN / 32, radius, 0.05),
				argb(fade, mix(first, second, 0.5 + 0.5 * Math.sin(i * TURN / 16))), (float) (1 + 4 * fade));
		}

		// What leaves the body: a wisp winding upwards.
		Vec3 last = null;
		for (int i = 0; i <= 14; i++) {
			double s = out - i * 0.045;
			if (s < 0) break;
			Vec3 at = around(burst.feet, s * TURN * 1.6 + burst.seed, 0.22 * (1 - s) + 0.04, burst.height * 0.4 + s * (burst.height + 0.6));
			if (last != null) Gizmos.line(last, at, argb(fade * (1 - i / 15.0), mix(second, 0xFFFFFF, 0.4)), 3f);
			last = at;
		}
	}

	private static Vec3 spark(Vec3 from, double angle, double flat, double up, double speed, double t) {
		double far = easeOut(t) * speed;
		return from.add(Math.cos(angle) * flat * far, up * far - 0.9 * t * t, Math.sin(angle) * flat * far);
	}
}
