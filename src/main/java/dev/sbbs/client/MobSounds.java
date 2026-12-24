package dev.sbbs.client;

import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/**
 * The voices of the mobs SBBS gives a look to: one now and then while they live, one as they die.
 * Made for SBBS, synthesized, and played from the mod's own files.
 *
 * <p>Nothing here tells more than the eyes do: a mob is heard only near and in sight, and the
 * Special Zealot sounds like any other. The game's own sounds are left as they are.
 */
public final class MobSounds {

	/** How far a living mob is heard, the range of a sound of the game. */
	private static final double HEARD = 14;
	/** Between two voices of one mob, and between those of any two, so that a crowd stays quiet. */
	private static final long OWN_PAUSE_MILLIS = 9_000;
	private static final long SHARED_PAUSE_MILLIS = 1_400;
	/** Deaths closer together than this are heard as one. */
	private static final long DEATH_PAUSE_MILLIS = 300;

	private static final Map<String, byte[]> files = new HashMap<>();
	private static final Map<LivingEntity, Long> next = new WeakHashMap<>();
	private static long quietUntil;
	private static long lastDeath;

	private MobSounds() {
	}

	private static boolean on() {
		return ConfigManager.get().mobs.mobSounds;
	}

	/** Called for each mob that wears a look, a few times a second. */
	static void near(LivingEntity mob, int kind) {
		if (!on()) return;
		var player = Minecraft.getInstance().player;
		String family = family(kind);
		if (player == null || family == null || !mob.isAlive() || mob.distanceTo(player) > HEARD) return;
		long now = System.currentTimeMillis();
		RandomSource random = mob.getRandom();
		long due = next.computeIfAbsent(mob, m -> now + random.nextInt((int) OWN_PAUSE_MILLIS));
		if (now < due || now < quietUntil || !player.hasLineOfSight(mob)) return;
		next.put(mob, now + OWN_PAUSE_MILLIS + random.nextInt((int) OWN_PAUSE_MILLIS));
		quietUntil = now + SHARED_PAUSE_MILLIS;
		play(family + "_idle", mob.position(), 0.5f, pitch(kind) * (0.93f + random.nextFloat() * 0.14f));
	}

	/** A mob dying: the caller has already seen to it that it is near and in sight. */
	static void death(LivingEntity mob, int kind, boolean lord) {
		if (!on()) return;
		String family = lord ? "wither" : family(kind);
		long now = System.currentTimeMillis();
		if (family == null || now - lastDeath < DEATH_PAUSE_MILLIS) return;
		lastDeath = now;
		play(family + "_death", mob.position(), 1, lord ? 1 : pitch(kind) * (0.95f + mob.getRandom().nextFloat() * 0.1f));
	}

	private static String family(int kind) {
		if (kind == VoidlingFlag.NONE) return null;
		// The rare mobs take the voice closest to theirs.
		if (kind >= VoidlingFlag.BEAST) {
			return new String[] {"tarantula", "tarantula", "tarantula", "defender", "spectre", "revenant", "duke",
				"duke", "bull", "defender", "oldwolf", "seer", "magmaboss", "defender", "magmaboss", "cube",
				"emerald", "magmaboss"}[Math.min(kind - VoidlingFlag.BEAST, VoidlingFlag.BEASTS - 1)];
		}
		// A miniboss speaks as its boss does, only higher.
		if (kind == VoidlingFlag.DEVOTEE) return "seraph";
		kind = VoidlingFlag.base(kind);
		if (kind == VoidlingFlag.RADICAL) return "radical";
		if (kind == VoidlingFlag.MANIAC) return "maniac";
		if (kind >= VoidlingFlag.MUSHROOM_BULL) return "bull";
		if (kind >= VoidlingFlag.FLARE) return "flare";
		if (kind == VoidlingFlag.MAGMA_BOSS) return "magmaboss";
		if (kind == VoidlingFlag.PACK_CUBE) return "cube";
		if (kind >= VoidlingFlag.KADA_KNIGHT) return "kada";
		if (kind == VoidlingFlag.SPECTRE) return "spectre";
		if (kind >= VoidlingFlag.BLADESOUL) return "bladesoul";
		if (kind >= VoidlingFlag.ASHFANG) return "ashfang";
		if (kind == VoidlingFlag.BARBARIAN_DUKE) return "duke";
		if (kind == VoidlingFlag.MAGE_OUTLAW) return "outlaw";
		if (kind == VoidlingFlag.OLD_WOLF) return "oldwolf";
		if (kind >= VoidlingFlag.SEER) return "seer";
		if (kind >= VoidlingFlag.DEFENDER) return "defender";
		if (kind >= VoidlingFlag.MINER) return "miner";
		if (kind >= VoidlingFlag.EMERALD) return "emerald";
		if (kind >= VoidlingFlag.REDSTONE) return "redstone";
		if (kind >= VoidlingFlag.LAPIS) return "lapis";
		if (kind >= VoidlingFlag.MAGMA_RIDER) return "magma";
		if (kind >= VoidlingFlag.FLAMING_SPIDER) return "flaming";
		if (kind >= VoidlingFlag.ZEALOT) return "zealot";
		if (kind >= VoidlingFlag.GHOUL) return "ghoul";
		if (kind >= VoidlingFlag.BLOODFIEND) return "bloodfiend";
		if (kind >= VoidlingFlag.SVEN) return "sven";
		if (kind >= VoidlingFlag.DEMONLORD) return "demonlord";
		if (kind >= VoidlingFlag.TARANTULA) return "tarantula";
		if (kind >= VoidlingFlag.REVENANT) return "revenant";
		if (kind >= VoidlingFlag.SERAPH) return "seraph";
		return "voidling";
	}

	/** The higher the tier of a boss, the deeper its voice. */
	private static float pitch(int kind) {
		if (kind >= VoidlingFlag.BEAST) return kind == VoidlingFlag.BEAST + 1 ? 1.4f : 0.8f;
		if (kind >= VoidlingFlag.MINI) return 1.25f;
		int[] firsts = {VoidlingFlag.SERAPH, VoidlingFlag.REVENANT, VoidlingFlag.TARANTULA, VoidlingFlag.DEMONLORD,
			VoidlingFlag.SVEN, VoidlingFlag.BLOODFIEND, VoidlingFlag.GHOUL};
		for (int i = 0; i < firsts.length - 1; i++) {
			if (kind >= firsts[i] && kind < firsts[i + 1]) return 1.1f - (kind - firsts[i]) * 0.07f;
		}
		// The Bruiser is the Zealot's bigger fellow.
		return kind == VoidlingFlag.ZEALOT_BRUISER ? 0.8f : 1;
	}

	/** Public for the development preview, which cannot hear and asks what the game made of it. */
	public static Object play(String name, Vec3 at, float volume, float pitch) {
		byte[] data = files.computeIfAbsent(name, MobSounds::load);
		if (data.length == 0) return null;
		float loud = volume * ConfigManager.get().mobs.mobSoundVolume;
		return Minecraft.getInstance().getSoundManager().play(new Voice(data, at, loud, pitch));
	}

	/** The samples of one of our files, past its header of 44 bytes. */
	private static byte[] load(String name) {
		try (InputStream in = MobSounds.class.getResourceAsStream("/assets/sbbs/sounds/" + name + ".wav")) {
			if (in == null) return new byte[0];
			in.skipNBytes(44);
			return in.readAllBytes();
		} catch (IOException e) {
			return new byte[0];
		}
	}

	private static final class Voice extends AbstractSoundInstance implements FabricSoundInstance {

		private final byte[] data;

		Voice(byte[] data, Vec3 at, float volume, float pitch) {
			super(Identifier.fromNamespaceAndPath("sbbs", "mob"), SoundSource.HOSTILE, RandomSource.create());
			this.data = data;
			this.x = at.x;
			this.y = at.y + 1;
			this.z = at.z;
			this.volume = volume;
			this.pitch = pitch;
		}

		@Override
		public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean loop) {
			return CompletableFuture.completedFuture(new Samples(data));
		}
	}

	private static final class Samples implements AudioStream {

		private static final AudioFormat FORMAT = new AudioFormat(22050, 16, 1, true, false);
		private final byte[] data;
		private int at;

		Samples(byte[] data) {
			this.data = data;
		}

		@Override
		public AudioFormat getFormat() {
			return FORMAT;
		}

		@Override
		public ByteBuffer read(int size) {
			int length = Math.min(size, data.length - at);
			ByteBuffer buffer = ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder());
			buffer.put(data, at, length).flip();
			at += length;
			return buffer;
		}

		@Override
		public void close() {
		}
	}
}
