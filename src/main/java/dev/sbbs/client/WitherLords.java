package dev.sbbs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.HashMap;
import java.util.Map;

/**
 * Which wither is Maxor, Storm, Goldor or Necron, so that each can be drawn with its own look.
 * Only the look changes: nothing is shown that the game does not already show.
 *
 * <p>The name over the wither says it. Failing that, it is the lord who last spoke in chat.
 */
public final class WitherLords {

	public enum Lord {
		MAXOR("Maxor"), STORM("Storm"), GOLDOR("Goldor"), NECRON("Necron");

		public final String name;
		public final String file;

		Lord(String name) {
			this.name = name;
			this.file = name.toLowerCase(java.util.Locale.ROOT);
		}
	}

	private static final Map<Entity, Lord> named = new HashMap<>();
	private static Lord speaking;
	private static ClientLevel level;
	private static int ticks;

	private WitherLords() {
	}

	/** A line of chat from the game, cleaned of colours. */
	public static void onChatMessage(String line) {
		if (!line.startsWith("[BOSS] ")) return;
		for (Lord lord : Lord.values()) {
			if (line.startsWith("[BOSS] " + lord.name + ":")) speaking = lord;
		}
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.level != level) {
			level = client.level;
			named.clear();
			speaking = null;
		}
		if (++ticks % 5 != 0) return;
		if (level == null || !ConfigManager.get().mobs.witherLordModels || !SafariLocation.inSkyBlock()) {
			named.clear();
			return;
		}
		named.keySet().removeIf(Entity::isRemoved);
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof WitherBoss wither) || named.containsKey(wither)) continue;
			Lord lord = read(wither.getCustomName());
			if (lord == null) lord = above(wither);
			if (lord != null) named.put(wither, lord);
		}
	}

	private static Lord above(WitherBoss wither) {
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand)) continue;
			double x = stand.getX() - wither.getX();
			double z = stand.getZ() - wither.getZ();
			if (x * x + z * z > 4 || Math.abs(stand.getY() - wither.getY()) > 6) continue;
			Lord lord = read(stand.getCustomName());
			if (lord != null) return lord;
		}
		return null;
	}

	private static Lord read(Component name) {
		if (name == null) return null;
		String plain = name.getString().replaceAll("§.", "");
		for (Lord lord : Lord.values()) {
			if (plain.contains(lord.name)) return lord;
		}
		return null;
	}

	/** The lord this entity is, or null. */
	public static Lord of(Entity entity) {
		var settings = ConfigManager.get().mobs;
		if (!(entity instanceof WitherBoss) || !settings.customModels || !settings.witherLordModels) return null;
		Lord lord = named.get(entity);
		if (lord != null) return lord;
		return speaking != null && !entity.isInvisible() && SafariLocation.inSkyBlock() ? speaking : null;
	}
}
