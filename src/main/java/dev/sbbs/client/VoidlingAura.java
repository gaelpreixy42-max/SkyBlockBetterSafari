package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import static dev.sbbs.client.WitherCloak.argb;
import static dev.sbbs.client.WitherCloak.around;
import static dev.sbbs.client.WitherCloak.easeOut;
import static dev.sbbs.client.WitherCloak.mix;
import static dev.sbbs.client.WitherCloak.noise;

/**
 * A void aura around the Voidling Extremists of the End: a rune circle under them, two strands
 * winding up the body, shards in orbit, a torn halo over the head, and an implosion when one dies.
 *
 * <p>It is decoration, not a finder. It is drawn only around a mob the player can see (the game's
 * own line of sight), never through walls, only nearby, and it moves nothing and says nothing.
 */
public final class VoidlingAura {

	private static final String NAME = "Voidling Extremist";
	/** Only gets a model of its own, no aura. */
	private static final String FANATIC = "Voidling Fanatic";
	/** The Voidgloom Seraph, and its tier. They only get models of their own. */
	private static final java.util.regex.Pattern SEER = java.util.regex.Pattern.compile("\\bSeer\\b");
	private static final java.util.regex.Pattern SERAPH =
		java.util.regex.Pattern.compile("Voidgloom Seraph (IV|III|II|I)\\b");
	private static final java.util.regex.Pattern REVENANT =
		java.util.regex.Pattern.compile("Revenant Horror (IV|V|III|II|I)\\b");
	/** Another name the Revenant Horror's fifth tier goes by. */
	private static final String ATONED = "Atoned Horror";
	private static final java.util.regex.Pattern TARANTULA =
		java.util.regex.Pattern.compile("Tarantula Broodfather (IV|V|III|II|I)\\b");
	private static final java.util.regex.Pattern DEMONLORD =
		java.util.regex.Pattern.compile("Inferno Demonlord (IV|III|II|I)\\b");
	private static final java.util.regex.Pattern SVEN =
		java.util.regex.Pattern.compile("Sven Packmaster (IV|V|III|II|I)\\b");
	/** What the Sven Packmaster's fifth tier is called. */
	private static final String SOUL = "Packmaster Soul";
	private static final java.util.regex.Pattern BLOODFIEND =
		java.util.regex.Pattern.compile("Bloodfiend (IV|V|III|II|I)\\b");
	private static final double RANGE = 32;
	/** Further than the aura: the model is only the mob's own look. */
	private static final double FIND_RANGE = 64;
	private static final long APPEAR_MILLIS = 600;
	private static final long IMPLODE_MILLIS = 700;
	private static final double TURN = Math.PI * 2;
	private static final int VOID = 0x8A2BE2;
	private static final int GLOW = 0xE879F9;
	private static final int DEEP = 0x2A0A4A;

	private static final class Seen {
		long first;
		long died;
		/** As {@link VoidlingFlag} has it. */
		int kind;
		Vec3 at;
		boolean visible;
	}

	private static final Map<LivingEntity, Seen> mobs = new HashMap<>();
	private static ClientLevel level;
	private static int ticks;

	private VoidlingAura() {
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.level != level) {
			level = client.level;
			mobs.clear();
		}
		if (++ticks % 5 != 0) return;
		if (client.player == null || level == null || !(ConfigManager.get().mobs.voidlingAura || ConfigManager.get().mobs.voidlingModel
			|| ConfigManager.get().mobs.fanaticModel || ConfigManager.get().mobs.seraphModels
			|| ConfigManager.get().mobs.revenantModels || ConfigManager.get().mobs.tarantulaModels
			|| ConfigManager.get().mobs.demonlordModels || ConfigManager.get().mobs.svenModels
			|| ConfigManager.get().mobs.bloodfiendModels || ConfigManager.get().mobs.ghoulModels
			|| ConfigManager.get().mobs.zealotModels
			|| ConfigManager.get().mobs.crimsonModels
			|| ConfigManager.get().mobs.lapisModels
			|| ConfigManager.get().mobs.redstoneModels
			|| ConfigManager.get().mobs.emeraldModels
			|| ConfigManager.get().mobs.minerModels
			|| ConfigManager.get().mobs.endModels)
			|| !SafariLocation.inSkyBlock()) {
			mobs.clear();
			return;
		}
		// The name stands above the mob on an invisible armor stand of its own.
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || stand.distanceTo(client.player) > FIND_RANGE) continue;
			Component name = stand.getCustomName();
			if (name == null) continue;
			String plain = name.getString().replaceAll("§.", "");
			int kind = kindOf(plain);
			if (kind == VoidlingFlag.NONE) continue;
			if (kind == VoidlingFlag.MAGMA_RIDER) {
				mountAndRider(stand);
				continue;
			}
			LivingEntity under = under(stand, kind >= VoidlingFlag.BLOODFIEND && kind < VoidlingFlag.GHOUL);
			if (under == null) continue;
			// The Special Zealot goes by its fellows' name, and is told by what it carries.
			if ((kind == VoidlingFlag.ZEALOT || kind == VoidlingFlag.ZEALOT_BRUISER) && carriesFrame(under)) {
				kind = VoidlingFlag.ZEALOT_SPECIAL;
			}
			mobs.computeIfAbsent(under, m -> new Seen()).kind = kind;
		}
		long now = System.currentTimeMillis();
		mobs.entrySet().removeIf(e -> e.getKey().isRemoved()
			&& (e.getValue().died == 0 || now - e.getValue().died >= IMPLODE_MILLIS
				|| !ConfigManager.get().mobs.voidlingAura));
		for (LivingEntity mob : mobs.keySet()) MobSounds.near(mob, modelOf(mob));
		for (var entry : mobs.entrySet()) {
			LivingEntity mob = entry.getKey();
			Seen seen = entry.getValue();
			seen.visible = client.player.hasLineOfSight(mob) && mob.distanceTo(client.player) <= RANGE;
			if (seen.first == 0 && seen.visible) seen.first = now;
		}
	}

	private static int kindOf(String name) {
		if (name.contains(NAME)) return VoidlingFlag.EXTREMIST;
		if (name.contains(FANATIC)) return VoidlingFlag.FANATIC;
		var numbers = java.util.List.of("I", "II", "III", "IV", "V");
		var seraph = SERAPH.matcher(name);
		if (seraph.find()) return VoidlingFlag.SERAPH + numbers.indexOf(seraph.group(1));
		if (name.contains(ATONED)) return VoidlingFlag.REVENANT + 4;
		// Other names the fifth tier goes by, one for each half of its fight.
		if (name.contains("Primordial Broodfather") || name.contains("Conjoined Brood")) return VoidlingFlag.TARANTULA + 4;
		if (name.contains(SOUL)) return VoidlingFlag.SVEN + 4;
		var sven = SVEN.matcher(name);
		if (sven.find()) return VoidlingFlag.SVEN + numbers.indexOf(sven.group(1));
		if (name.contains("Crypt Ghoul")) return VoidlingFlag.GHOUL;
		if (name.contains("Golden Ghoul")) return VoidlingFlag.GHOUL + 1;
		if (name.contains("Redstone Piglin") || name.contains("Redstone Pigman")) return VoidlingFlag.REDSTONE;
		if (name.contains("Emerald Slime")) return VoidlingFlag.EMERALD;
		if (name.contains("Miner Zombie") || name.contains("Miner Skeleton")) return VoidlingFlag.MINER;
		if (name.contains("Obsidian Defender")) return VoidlingFlag.DEFENDER;
		if (SEER.matcher(name).find()) return VoidlingFlag.SEER;
		if (name.contains("Lapis Zombie")) return VoidlingFlag.LAPIS;
		if (name.contains("Flaming Spider")) return VoidlingFlag.FLAMING_SPIDER;
		if (name.contains("Magma Cube Rider")) return VoidlingFlag.MAGMA_RIDER;
		if (name.contains("Zealot Bruiser")) return VoidlingFlag.ZEALOT_BRUISER;
		if (name.contains("Zealot")) return VoidlingFlag.ZEALOT;
		var bloodfiend = BLOODFIEND.matcher(name);
		if (bloodfiend.find()) return VoidlingFlag.BLOODFIEND + numbers.indexOf(bloodfiend.group(1));
		var demonlord = DEMONLORD.matcher(name);
		if (demonlord.find()) return VoidlingFlag.DEMONLORD + numbers.indexOf(demonlord.group(1));
		var tarantula = TARANTULA.matcher(name);
		if (tarantula.find()) return VoidlingFlag.TARANTULA + numbers.indexOf(tarantula.group(1));
		var revenant = REVENANT.matcher(name);
		return revenant.find() ? VoidlingFlag.REVENANT + numbers.indexOf(revenant.group(1)) : VoidlingFlag.NONE;
	}

	private static LivingEntity under(ArmorStand stand, boolean character) {
		LivingEntity best = null;
		double closest = 1.5 * 1.5;
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || mob instanceof ArmorStand || !mob.isAlive()) continue;
			if (character ? !isBloodfiend(mob) : mob instanceof Player) continue;
			double x = mob.getX() - stand.getX();
			double z = mob.getZ() - stand.getZ();
			double up = stand.getY() - mob.getY();
			if (up < 0 || up > 4.5 || x * x + z * z >= closest) continue;
			closest = x * x + z * z;
			best = mob;
		}
		return best;
	}

	/**
	 * One name for two mobs, standing higher than usual since it is over both: every magma cube and
	 * zombified piglin in the column under it is taken.
	 */
	private static void mountAndRider(ArmorStand stand) {
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || !mob.isAlive()) continue;
			String type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
			if (!type.equals("magma_cube") && !type.equals("zombified_piglin")) continue;
			double x = mob.getX() - stand.getX();
			double z = mob.getZ() - stand.getZ();
			double up = stand.getY() - mob.getY();
			if (up < 0 || up > 7 || x * x + z * z >= 1.5 * 1.5) continue;
			mobs.computeIfAbsent(mob, m -> new Seen()).kind = VoidlingFlag.MAGMA_RIDER;
		}
	}

	/** Asked by name: the enderman's class is not spelt the same from one game version to the next. */
	private static boolean carriesFrame(LivingEntity mob) {
		try {
			Object block = mob.getClass().getMethod("getCarriedBlock").invoke(mob);
			return block instanceof net.minecraft.world.level.block.state.BlockState state
				&& state.getBlock() == net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME;
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	/**
	 * The Bloodfiend is a character the server makes look like a player, named with a space after
	 * it, which no real player's name can have. The test world stands a mannequin in for it.
	 */
	private static boolean isBloodfiend(LivingEntity mob) {
		return mob instanceof net.minecraft.world.entity.decoration.Mannequin
			|| mob instanceof Player player && player.getGameProfile().name().startsWith("Bloodfiend ");
	}

	/** Whether this mob has the aura's own death. */
	static boolean owns(Entity entity) {
		Seen seen = mobs.get(entity);
		return ConfigManager.get().mobs.voidlingAura && seen != null && seen.kind == VoidlingFlag.EXTREMIST;
	}

	/** Which of the Voidlings' own models this mob is drawn with, as {@link VoidlingFlag} has it. */
	public static int modelOf(Entity entity) {
		Seen seen = mobs.get(entity);
		if (seen == null) return VoidlingFlag.NONE;
		var settings = ConfigManager.get().mobs;
		if (!settings.customModels) return VoidlingFlag.NONE;
		boolean wanted = switch (seen.kind) {
			case VoidlingFlag.EXTREMIST -> settings.voidlingModel;
			case VoidlingFlag.FANATIC -> settings.fanaticModel;
			default -> seen.kind >= VoidlingFlag.DEFENDER ? settings.endModels
				: seen.kind >= VoidlingFlag.MINER ? settings.minerModels
				: seen.kind >= VoidlingFlag.EMERALD ? settings.emeraldModels
				: seen.kind >= VoidlingFlag.REDSTONE ? settings.redstoneModels
				: seen.kind >= VoidlingFlag.LAPIS ? settings.lapisModels
				: seen.kind >= VoidlingFlag.FLAMING_SPIDER ? settings.crimsonModels
				: seen.kind >= VoidlingFlag.ZEALOT ? settings.zealotModels
				: seen.kind >= VoidlingFlag.GHOUL ? settings.ghoulModels
				: seen.kind >= VoidlingFlag.BLOODFIEND ? settings.bloodfiendModels
				: seen.kind >= VoidlingFlag.SVEN ? settings.svenModels
				: seen.kind >= VoidlingFlag.DEMONLORD ? settings.demonlordModels
				: seen.kind >= VoidlingFlag.TARANTULA ? settings.tarantulaModels
				: seen.kind >= VoidlingFlag.REVENANT ? settings.revenantModels : settings.seraphModels;
		};
		return wanted ? seen.kind : VoidlingFlag.NONE;
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(VoidlingAura::render);
	}

	private static void render(LevelRenderContext context) {
		if (mobs.isEmpty() || !ConfigManager.get().mobs.voidlingAura) return;
		Minecraft client = Minecraft.getInstance();
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		long now = System.currentTimeMillis();
		for (Iterator<Map.Entry<LivingEntity, Seen>> all = mobs.entrySet().iterator(); all.hasNext(); ) {
			var entry = all.next();
			LivingEntity mob = entry.getKey();
			Seen seen = entry.getValue();
			if (seen.died == 0) {
				if (mob.isDeadOrDying()) {
					seen.died = now;
					seen.at = mob.getPosition(partial);
				} else if (mob.isRemoved()) {
					all.remove();
					continue;
				}
			}
			if (seen.kind != VoidlingFlag.EXTREMIST) continue;
			if (seen.died != 0) {
				if (now - seen.died >= IMPLODE_MILLIS) {
					if (mob.isRemoved()) all.remove();
				} else if (seen.visible) {
					implode(seen.at, (now - seen.died) / (double) IMPLODE_MILLIS);
				}
				continue;
			}
			if (!seen.visible || seen.first == 0) continue;
			aura(mob.getPosition(partial), now - seen.first, mob.getId());
		}
	}

	private static void aura(Vec3 feet, long age, int id) {
		double open = easeOut(age / (double) APPEAR_MILLIS);
		double time = (age + id * 137L % 5000) / 1000.0;
		double pulse = 0.5 + 0.5 * Math.sin(time * 4);
		runes(feet, time, 1.15 * open, open);

		// Two strands winding up the body, bright at their head and fading behind.
		for (int strand = 0; strand < 2; strand++) {
			double head = (time * 0.55 + strand * 0.5) % 1.0;
			Vec3 last = null;
			for (int i = 0; i <= 26; i++) {
				double t = head - i * 0.022;
				if (t < 0) break;
				double angle = t * TURN * 2.2 + time * 1.4 + strand * Math.PI;
				Vec3 at = around(feet, angle, (0.75 - 0.25 * Math.sin(t * Math.PI)) * open, t * 3.1);
				if (last != null) {
					double tail = 1 - i / 27.0;
					Gizmos.line(last, at, argb(open * tail, mix(VOID, GLOW, tail)), (float) (1 + 3.5 * tail));
				}
				last = at;
			}
		}

		// Shards in orbit, tilted as they go.
		for (int i = 0; i < 4; i++) {
			double angle = -time * 1.6 + i * TURN / 4;
			Vec3 heart = around(feet, angle, 1.0 * open, 1.5 + 0.35 * Math.sin(time * 2.1 + i * 1.9));
			shard(heart, angle + time * 3, 0.22 * open, open);
		}

		// A torn halo over the head.
		double radius = 0.45 * open + 0.04 * pulse;
		for (int i = 0; i < 20; i++) {
			double from = time * 2.4 + i * TURN / 20;
			if (i % 5 == 4) continue;
			double a = 3.35 + 0.07 * noise(i, (long) (time * 8), id);
			double b = 3.35 + 0.07 * noise(i + 1, (long) (time * 8), id);
			Gizmos.line(around(feet, from, radius, a), around(feet, from + TURN / 20, radius, b),
				argb(open, mix(GLOW, 0xFFFFFF, pulse * 0.5)), 3f);
		}

		// Motes pulled up out of the ground.
		for (int i = 0; i < 14; i++) {
			double t = (time * (0.35 + (i % 5) * 0.06) + i * 0.173) % 1.0;
			double angle = i * 2.4 + time * 0.5;
			Vec3 at = around(feet, angle, 1.1 * (1 - t * 0.5), t * 2.8);
			Gizmos.line(at, at.add(0, 0.05 + 0.16 * (1 - t), 0), argb(open * (1 - t), i % 3 == 0 ? GLOW : VOID), 3f);
		}
	}

	/** Two turning rings and a six-pointed star between them, drawn just above the ground. */
	private static void runes(Vec3 feet, double time, double radius, double strength) {
		circle(feet, radius, 0.05, argb(strength, VOID), 3f);
		circle(feet, radius * 0.72, 0.05, argb(strength * 0.8, GLOW), 1.5f);
		for (int triangle = 0; triangle < 2; triangle++) {
			double turn = (triangle == 0 ? time * 0.9 : -time * 0.9) + triangle * Math.PI / 3;
			for (int k = 0; k < 3; k++) {
				Gizmos.line(around(feet, turn + k * TURN / 3, radius * 0.72, 0.05),
					around(feet, turn + (k + 1) * TURN / 3, radius * 0.72, 0.05), argb(strength * 0.85, triangle == 0 ? GLOW : VOID), 2f);
			}
		}
		for (int i = 0; i < 16; i++) {
			double angle = time * 0.35 + i * TURN / 16;
			double out = i % 2 == 0 ? 1.18 : 1.09;
			Gizmos.line(around(feet, angle, radius, 0.05), around(feet, angle, radius * out, 0.05), argb(strength, GLOW), 2f);
		}
	}

	private static void shard(Vec3 heart, double turn, double size, double strength) {
		if (size <= 0.02) return;
		Vec3 top = heart.add(0, size, 0);
		Vec3 bottom = heart.add(0, -size, 0);
		Vec3 left = heart.add(Math.cos(turn) * size * 0.45, 0, Math.sin(turn) * size * 0.45);
		Vec3 right = heart.add(-Math.cos(turn) * size * 0.45, 0, -Math.sin(turn) * size * 0.45);
		Gizmos.rect(top, left, bottom, right, GizmoStyle.fill(argb(strength * 0.55, DEEP)));
		int edge = argb(strength, GLOW);
		Gizmos.line(top, left, edge, 1.8f);
		Gizmos.line(left, bottom, edge, 1.8f);
		Gizmos.line(bottom, right, edge, 1.8f);
		Gizmos.line(right, top, edge, 1.8f);
	}

	/** Everything falls into the middle of the body, then a ring goes out. */
	static void implode(Vec3 feet, double done) {
		Vec3 heart = feet.add(0, 1.5, 0);
		if (done < 0.55) {
			double in = done / 0.55;
			for (int i = 0; i < 24; i++) {
				double y = noise(i, 3, 1);
				double flat = Math.sqrt(Math.max(0, 1 - y * y));
				double angle = i * 2.4;
				Vec3 way = new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat);
				double far = 1.9 * (1 - in * in);
				Gizmos.line(heart.add(way.scale(far)), heart.add(way.scale(far * 0.65)),
					argb(1, mix(VOID, GLOW, in)), 3f);
			}
		} else {
			double out = easeOut((done - 0.55) / 0.45);
			circle(feet, 0.2 + out * 2.6, 1.5, argb(1 - out, GLOW), (float) (1 + 6 * (1 - out)));
			circle(feet, 0.2 + out * 1.8, 0.06, argb(1 - out, VOID), (float) (1 + 5 * (1 - out)));
		}
	}

	private static void circle(Vec3 centre, double radius, double height, int colour, float width) {
		for (int i = 0; i < 40; i++) {
			Gizmos.line(around(centre, i * TURN / 40, radius, height), around(centre, (i + 1) * TURN / 40, radius, height), colour, width);
		}
	}
}
