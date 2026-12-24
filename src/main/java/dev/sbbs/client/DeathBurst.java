package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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

/**
 * What is drawn where a mob dies: a flash, a sigil, a wave and more. Mobs with a look of their
 * own die their own way ({@link CustomDeaths}).
 *
 * <p>Decoration only: for mobs the player can see, nearby, and only once they are already dying.
 */
public final class DeathBurst {

	private static final double RANGE = 32;
	/** Bosses are large, and fought from further off. */
	private static final double BOSS_RANGE = 64;
	/** Enough for a pile killed at once without filling the screen. */
	private static final int MOST = 16;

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
		if (client.player == null || level == null
			|| !(mobSettings.deathBurst || mobSettings.mobSounds || mobSettings.voidlingAura)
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
			// The Extremist's death goes with its aura, whether or not the others are wanted.
			if (!(mobSettings.deathBurst || VoidlingAura.owns(mob)) || bursts.size() >= MOST) continue;
			CustomDeaths.Style style = CustomDeaths.Style.BASIC;
			int tier = 0;
			int model = VoidlingAura.modelOf(mob);
			if (lord != null) {
				style = CustomDeaths.Style.valueOf(lord.name());
			} else if (model == VoidlingFlag.EXTREMIST) {
				style = CustomDeaths.Style.EXTREMIST;
			} else if (model == VoidlingFlag.FANATIC) {
				style = CustomDeaths.Style.FANATIC;
			} else if (model == VoidlingFlag.MANIAC) {
				style = CustomDeaths.Style.MANIAC;
			} else if (model == VoidlingFlag.RADICAL) {
				style = CustomDeaths.Style.RADICAL;
			} else if (model >= VoidlingFlag.BEAST) {
				style = CustomDeaths.Style.BEAST;
				tier = model - VoidlingFlag.BEAST;
			} else if (model >= VoidlingFlag.MINI) {
				style = CustomDeaths.Style.SLAYER;
				tier = model - VoidlingFlag.MINI;
			} else if (model >= VoidlingFlag.BLADESOUL) {
				style = CustomDeaths.Style.NETHER;
				// The lesser parts of a mob (its fire, its bird, its lower blazes) only shed embers.
				tier = model == VoidlingFlag.BLADESOUL ? 1 : model == VoidlingFlag.SPECTRE ? 2
					: model == VoidlingFlag.KADA_KNIGHT ? 3 : model == VoidlingFlag.PACK_CUBE ? 4
					: model == VoidlingFlag.MAGMA_BOSS ? 5 : model == VoidlingFlag.FLARE_CROWN ? 6
					: model == VoidlingFlag.MUSHROOM_BULL ? 7 : 0;
			} else if (model >= VoidlingFlag.MAGE_OUTLAW) {
				style = CustomDeaths.Style.MINIBOSS;
				// The lower blazes of Ashfang only shed embers: the crowned one has the whole death.
				tier = model == VoidlingFlag.ASHFANG ? 0 : model == VoidlingFlag.ASHFANG_CROWN ? 3 : model - VoidlingFlag.MAGE_OUTLAW + 1;
			} else if (model >= VoidlingFlag.OLD_WOLF) {
				style = CustomDeaths.Style.OLD_WOLF;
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
		LevelRenderEvents.COLLECT_SUBMITS.register(DeathBurst::render);
	}

	private static void render(LevelRenderContext context) {
		if (bursts.isEmpty()) return;
		var menus = ConfigManager.get().menus;
		int first = menus.fancyAccent == 0 ? 0xFF3B4E : menus.fancyAccent & 0xFFFFFF;
		int second = menus.fancyAccent2 == 0 ? 0xFFFFFF : menus.fancyAccent2 & 0xFFFFFF;
		long now = System.currentTimeMillis();
		Vec3 camera = context.levelState().cameraRenderState.pos;
		for (Iterator<Burst> all = bursts.iterator(); all.hasNext(); ) {
			Burst burst = all.next();
			float t = (now - burst.at) / (float) burst.style.millis;
			if (t >= 1) {
				all.remove();
				continue;
			}
			AuraBrush brush = new AuraBrush(context.submitNodeCollector(), (float) (burst.feet.x - camera.x),
				(float) (burst.feet.y - camera.y), (float) (burst.feet.z - camera.z));
			if (burst.style == CustomDeaths.Style.BASIC) {
				CustomDeaths.plain(brush, (float) burst.height, (float) burst.width, t, burst.seed, first, second);
			} else {
				CustomDeaths.draw(burst.style, burst.tier, brush, (float) burst.height, (float) burst.width, t, burst.seed);
			}
			brush.flush();
		}
	}
}
