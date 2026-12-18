package dev.sbbs.client.items;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.sbbs.SBBS;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the player arranged in the layout editor, one menu at a time, kept in
 * {@code config/sbbs-layouts.json}. Places are counted from the menu window's top left corner.
 */
public final class SkyLayouts {

	/** One button's own place and, for a button the player added, what it shows and does. */
	public static final class Entry {
		public int x, y, w, h;
		/** An original button the player put away. */
		public boolean hidden;
		/** Added by the player rather than found in the game's menu. */
		public boolean custom;
		public String label;
		/** An item's id such as {@code minecraft:compass}; none takes the clicked entry's own. */
		public String icon;
		/** {@code slot}: opens an entry of the game's menu; {@code command}; or {@code none}. */
		public String action = "command";
		/** The entry's name, or the command. */
		public String target = "";
	}

	/** A button of the game's menu as the mod would place it by itself, noted for the editor. */
	public static final class Seen {
		public String name = "";
		public String kind = "";
		public String icon = "";
		public int x, y, w, h;

		boolean same(Seen other) {
			return other != null && name.equals(other.name) && kind.equals(other.kind) && icon.equals(other.icon)
				&& x == other.x && y == other.y && w == other.w && h == other.h;
		}
	}

	public static final class Menu {
		/** The height of the menu's window. */
		public int height;
		/** The width of the menu's window, where it is not the same for every menu. */
		public int width;
		public Map<String, Seen> seen = new LinkedHashMap<>();
		public Map<String, Entry> entries = new LinkedHashMap<>();
	}

	private static Map<String, Menu> all;

	private SkyLayouts() {
	}

	public static Menu menu(String key) {
		load();
		return all.computeIfAbsent(key, k -> new Menu());
	}

	/** Forgets every arrangement of every menu. */
	public static void clearAll() {
		load();
		for (Menu menu : all.values()) menu.entries.clear();
		save();
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("sbbs-layouts.json");
	}

	private static void load() {
		if (all != null) return;
		all = new LinkedHashMap<>();
		if (!Files.exists(file())) return;
		try {
			Map<String, Menu> read = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8),
				new TypeToken<LinkedHashMap<String, Menu>>() { }.getType());
			if (read != null) all.putAll(read);
		} catch (IOException | RuntimeException unreadable) {
			SBBS.LOGGER.warn("Could not read the saved menu layouts: {}", unreadable.toString());
		}
	}

	public static void save() {
		if (all == null) return;
		try {
			Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(all), StandardCharsets.UTF_8);
		} catch (IOException failed) {
			SBBS.LOGGER.warn("Could not save the menu layouts: {}", failed.toString());
		}
	}

	/** The item an id names, or nothing. */
	public static ItemStack icon(String id) {
		if (id == null || id.isBlank()) return ItemStack.EMPTY;
		Identifier key = Identifier.tryParse(id);
		if (key == null) return ItemStack.EMPTY;
		return BuiltInRegistries.ITEM.getOptional(key).map(item -> new ItemStack(item)).orElse(ItemStack.EMPTY);
	}

	/** A command without the slashes in front of it. */
	public static String command(String text) {
		String command = text == null ? "" : text.trim();
		while (command.startsWith("/")) command = command.substring(1).trim();
		return command;
	}

	/** A name without the level a skill's entry ends with, so that it stays the same as the level grows. */
	public static String nameKey(String name) {
		return name.replaceFirst(" (\\d+|[IVXL]+)$", "");
	}
}
