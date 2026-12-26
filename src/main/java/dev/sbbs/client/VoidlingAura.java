package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import static dev.sbbs.client.WitherCloak.easeOut;

/**
 * Finds the mobs SBBS dresses up, by their names, and keeps the aura of the Voidling Extremists of
 * the End ({@link AuraLayer#extremist}).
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
	/** Its followers are named "Ashfang Follower" and the like: only its own name has its health next. */
	private static final java.util.regex.Pattern ASHFANG = java.util.regex.Pattern.compile("\\bAshfang [0-9]");
	private static final java.util.regex.Pattern BLADESOUL = java.util.regex.Pattern.compile("\\bBladesoul [0-9]");
	/** With a level before it: flares that players set down go by other names, and no level. */
	private static final java.util.regex.Pattern FLARE = java.util.regex.Pattern.compile("\\[Lv[0-9]+\\].*\\bFlare [0-9]");
	private static final java.util.regex.Pattern MAGMA_BOSS = java.util.regex.Pattern.compile("\\[Lv[0-9]+\\].*Magma Boss");
	private static final double RANGE = 32;
	/** Further than the aura: the model is only the mob's own look. */
	private static final double FIND_RANGE = 64;
	private static final long APPEAR_MILLIS = 600;
	private static final long IMPLODE_MILLIS = 700;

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
			|| ConfigManager.get().mobs.fanaticModel || ConfigManager.get().mobs.radicalModel || ConfigManager.get().mobs.maniacModel || ConfigManager.get().mobs.slayerMinibossModels || ConfigManager.get().mobs.rareMobModels || ConfigManager.get().mobs.seraphModels
			|| ConfigManager.get().mobs.revenantModels || ConfigManager.get().mobs.tarantulaModels
			|| ConfigManager.get().mobs.demonlordModels || ConfigManager.get().mobs.svenModels
			|| ConfigManager.get().mobs.bloodfiendModels || ConfigManager.get().mobs.ghoulModels
			|| ConfigManager.get().mobs.zealotModels
			|| ConfigManager.get().mobs.crimsonModels
			|| ConfigManager.get().mobs.lapisModels
			|| ConfigManager.get().mobs.redstoneModels
			|| ConfigManager.get().mobs.emeraldModels
			|| ConfigManager.get().mobs.minerModels
			|| ConfigManager.get().mobs.endModels
			|| ConfigManager.get().mobs.wolfModels
			|| ConfigManager.get().mobs.minibossModels
			|| ConfigManager.get().mobs.netherModels)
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
			if (several(stand, kind)) continue;
			LivingEntity under = under(stand, kind);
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

	/** In the order of their numbers from {@link VoidlingFlag#MINI}. */
	private static final String[] MINIBOSSES = {"Revenant Sycophant", "Revenant Champion", "Deformed Revenant",
		"Atoned Champion", "Atoned Revenant", "Tarantula Vermin", "Tarantula Beast", "Mutant Tarantula",
		"Primordial Jockey", "Primordial Viscount", "Pack Enforcer", "Sven Follower", "Sven Alpha",
		"Voidling Devotee", "Flare Demon", "Kindleheart Demon", "Burningsoul Demon"};

	/**
	 * The rare mobs and bosses, in the order of their numbers from {@link VoidlingFlag#BEAST}. Common
	 * words are only taken after a level, as a mob's name has it.
	 */
	private static final java.util.regex.Pattern[] BEASTS = java.util.stream.Stream.of("\\[Lv[0-9]+\\].*\\bArachne [0-9]",
		"Arachne's Brood", "Broodmother", "Endstone Protector", "\\[Lv[0-9]+\\].*\\bVanquisher\\b", "Headless Horseman",
		"Minos Inquisitor", "Minos Champion", "\\bMinotaur [0-9]", "Gaia Construct", "Siamese Lynx",
		"\\[Lv[0-9]+\\].*\\bThunder [0-9]", "Lord Jawbus", "\\[Lv[0-9]+\\].*\\bAutomaton\\b", "\\[Lv[0-9]+\\].*\\bBal [0-9]",
		"\\[Lv[0-9]+\\].*\\bYog [0-9]", "\\[Lv[0-9]+\\].*\\bSludge [0-9]", "\\[Lv[0-9]+\\].*\\bKuudra\\b")
		.map(java.util.regex.Pattern::compile).toArray(java.util.regex.Pattern[]::new);

	private static int kindOf(String name) {
		for (int i = 0; i < BEASTS.length; i++) {
			if (BEASTS[i].matcher(name).find()) return VoidlingFlag.BEAST + i;
		}
		for (int i = 0; i < MINIBOSSES.length; i++) {
			if (name.contains(MINIBOSSES[i])) return VoidlingFlag.MINI + i;
		}
		if (name.contains(NAME)) return VoidlingFlag.EXTREMIST;
		if (name.contains(FANATIC)) return VoidlingFlag.FANATIC;
		if (name.contains("Voidcrazed Maniac")) return VoidlingFlag.MANIAC;
		if (name.contains("Voidling Radical")) return VoidlingFlag.RADICAL;
		var numbers = java.util.List.of("I", "II", "III", "IV", "V");
		var seraph = SERAPH.matcher(name);
		if (seraph.find()) return VoidlingFlag.SERAPH + numbers.indexOf(seraph.group(1));
		if (name.contains(ATONED)) return VoidlingFlag.REVENANT + 4;
		// Other names the fifth tier goes by, one for each half of its fight.
		if (name.contains("Primordial Broodfather") || name.contains("Conjoined Brood")) return VoidlingFlag.TARANTULA + 4;
		if (name.contains(SOUL)) return VoidlingFlag.SVEN + 4;
		var sven = SVEN.matcher(name);
		if (sven.find()) return VoidlingFlag.SVEN + numbers.indexOf(sven.group(1));
		if (BLADESOUL.matcher(name).find()) return VoidlingFlag.BLADESOUL;
		if (name.contains("Wither Spectre")) return VoidlingFlag.SPECTRE;
		if (name.contains("Mushroom Bull")) return VoidlingFlag.MUSHROOM_BULL;
		if (name.contains("Kada Knight")) return VoidlingFlag.KADA_KNIGHT;
		if (name.contains("Pack Magma Cube")) return VoidlingFlag.PACK_CUBE;
		if (MAGMA_BOSS.matcher(name).find()) return VoidlingFlag.MAGMA_BOSS;
		if (FLARE.matcher(name).find()) return VoidlingFlag.FLARE;
		if (name.contains("Mage Outlaw")) return VoidlingFlag.MAGE_OUTLAW;
		if (name.contains("Barbarian Duke")) return VoidlingFlag.BARBARIAN_DUKE;
		if (ASHFANG.matcher(name).find()) return VoidlingFlag.ASHFANG;
		if (name.contains("Old Wolf")) return VoidlingFlag.OLD_WOLF;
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

	private static LivingEntity under(ArmorStand stand, int kind) {
		boolean bloodfiend = kind >= VoidlingFlag.BLOODFIEND && kind < VoidlingFlag.GHOUL;
		boolean character = bloodfiend || kind == VoidlingFlag.MAGE_OUTLAW || kind == VoidlingFlag.BARBARIAN_DUKE
			|| kind >= VoidlingFlag.BEAST + 6 && kind <= VoidlingFlag.BEAST + 8;
		LivingEntity best = null;
		double closest = 1.5 * 1.5;
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || mob instanceof ArmorStand || !mob.isAlive()) continue;
			if (character ? !(bloodfiend ? isBloodfiend(mob) : isCharacter(mob, kind))
					: mob instanceof Player player && (kind != VoidlingFlag.SPECTRE || player.getUUID().version() == 4)) continue;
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

	/** The names that stand over several mobs, or over one of a known type: true if this was one. */
	private static boolean several(ArmorStand stand, int kind) {
		int beast = kind - VoidlingFlag.BEAST;
		// The three of them shaped as players are found as the other characters are.
		if (beast >= 0 && beast < VoidlingFlag.BEASTS && (beast < 6 || beast > 8)) {
			column(stand, beast == 17 ? 9 : 2, beast == 17 ? 30 : beast == 4 ? 9 : 6, shapes(beast, kind));
			return true;
		}
		switch (kind) {
			case VoidlingFlag.ASHFANG -> crown(column(stand, 0.8, 8, Map.of("blaze", kind)), VoidlingFlag.ASHFANG_CROWN);
			case VoidlingFlag.FLARE -> crown(column(stand, 0.8, 8, Map.of("blaze", kind)), VoidlingFlag.FLARE_CROWN);
			case VoidlingFlag.BLADESOUL -> column(stand, 0.8, 8,
				Map.of("wither_skeleton", kind, "blaze", VoidlingFlag.BLADESOUL_FLAME));
			case VoidlingFlag.KADA_KNIGHT -> column(stand, 1.5, 5,
				Map.of("zombified_piglin", kind, "chicken", VoidlingFlag.KADA_STEED));
			case VoidlingFlag.MUSHROOM_BULL -> column(stand, 1.5, 5, Map.of("mooshroom", kind));
			case VoidlingFlag.PACK_CUBE -> column(stand, 1.5, 6, Map.of("magma_cube", kind));
			// Far bigger than the others, and its name far higher.
			case VoidlingFlag.MAGMA_BOSS -> column(stand, 5, 20, Map.of("magma_cube", kind));
			default -> {
				return false;
			}
		}
		return true;
	}

	/** The types of entity each of the rare mobs may be made of. */
	private static Map<String, Integer> shapes(int beast, int kind) {
		return switch (beast) {
			case 0, 1, 2 -> Map.of("spider", kind, "cave_spider", kind);
			case 3, 9, 12, 13 -> Map.of("iron_golem", kind);
			case 4 -> Map.of("wither", kind);
			case 5 -> Map.of("horse", kind, "skeleton_horse", kind, "zombie_horse", kind);
			case 10 -> Map.of("ocelot", kind);
			case 11 -> Map.of("guardian", kind, "elder_guardian", kind);
			case 16 -> Map.of("slime", kind);
			default -> Map.of("magma_cube", kind);
		};
	}

	private static void crown(LivingEntity highest, int kind) {
		if (highest != null) mobs.get(highest).kind = kind;
	}

	/** Gives every mob of these types under the name its look, and tells which stands highest. */
	private static LivingEntity column(ArmorStand stand, double radius, double reach, Map<String, Integer> looks) {
		LivingEntity highest = null;
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || !mob.isAlive()) continue;
			Integer look = looks.get(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
			if (look == null) continue;
			double x = mob.getX() - stand.getX();
			double z = mob.getZ() - stand.getZ();
			double up = stand.getY() - mob.getY();
			// Narrow, so that a follower passing by is not taken for a part of it.
			if (up < 0 || up > reach || x * x + z * z >= radius * radius) continue;
			mobs.computeIfAbsent(mob, m -> new Seen()).kind = look;
			if (highest == null || mob.getY() > highest.getY()) highest = mob;
		}
		return highest;
	}

	/**
	 * The Mage Outlaw and the Duke are characters of the server's, shaped as players: their ids are
	 * not of the version real players' are, and each has its own name. The test world stands
	 * mannequins in for them.
	 */
	private static boolean isCharacter(LivingEntity mob, int kind) {
		if (mob instanceof net.minecraft.world.entity.decoration.Mannequin) return true;
		if (!(mob instanceof Player player) || player.getUUID().version() == 4) return false;
		String called = kind == VoidlingFlag.MAGE_OUTLAW ? "Mage Outlaw" : kind == VoidlingFlag.BARBARIAN_DUKE ? "DukeBarb"
			: kind == VoidlingFlag.BEAST + 6 ? "Minos Inquisitor" : kind == VoidlingFlag.BEAST + 7 ? "Minos Champion" : "Minotaur";
		return player.getGameProfile().name().startsWith(called);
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
			case VoidlingFlag.RADICAL -> settings.radicalModel;
			case VoidlingFlag.MANIAC -> settings.maniacModel;
			default -> seen.kind >= VoidlingFlag.BEAST ? settings.rareMobModels
				: seen.kind >= VoidlingFlag.MINI ? settings.slayerMinibossModels
				: seen.kind >= VoidlingFlag.BLADESOUL ? settings.netherModels
				: seen.kind >= VoidlingFlag.MAGE_OUTLAW ? settings.minibossModels
				: seen.kind >= VoidlingFlag.OLD_WOLF ? settings.wolfModels
				: seen.kind >= VoidlingFlag.DEFENDER ? settings.endModels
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
		LevelRenderEvents.COLLECT_SUBMITS.register(VoidlingAura::render);
	}

	private static void render(LevelRenderContext context) {
		if (mobs.isEmpty() || !ConfigManager.get().mobs.voidlingAura) return;
		Minecraft client = Minecraft.getInstance();
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		long now = System.currentTimeMillis();
		Vec3 camera = context.levelState().cameraRenderState.pos;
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
				}
				continue;
			}
			if (!seen.visible || seen.first == 0 || mob.isInvisible()) continue;
			Vec3 feet = mob.getPosition(partial).subtract(camera);
			AuraBrush brush = new AuraBrush(context.submitNodeCollector(), (float) feet.x, (float) feet.y, (float) feet.z);
			brush.fade = (float) easeOut(Math.min(1, (now - seen.first) / (double) APPEAR_MILLIS));
			// Its own clock, set apart from its neighbours'.
			AuraLayer.extremist(brush, (now % 1_000_000) / 50f + mob.getId() * 37 % 100);
			brush.flush();
		}
	}
}
