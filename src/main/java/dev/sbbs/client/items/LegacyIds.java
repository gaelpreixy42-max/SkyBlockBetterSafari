package dev.sbbs.client.items;

import java.util.HashMap;
import java.util.Map;

/** Minecraft 1.8 item names and damage values, as today's item names. */
final class LegacyIds {

	private static final String[] COLOURS = {
		"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
		"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black",
	};
	private static final String[] DYES = {
		"ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye",
		"gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal",
	};

	/** Names told apart by the damage value, in its order. */
	private static final Map<String, String[]> BY_DAMAGE = new HashMap<>();
	/** Names that only changed. */
	private static final Map<String, String> RENAMED = new HashMap<>();

	static {
		variants("skull", "skeleton_skull wither_skeleton_skull zombie_head player_head creeper_head dragon_head");
		variants("red_flower", "poppy blue_orchid allium azure_bluet red_tulip orange_tulip white_tulip pink_tulip oxeye_daisy");
		variants("double_plant", "sunflower lilac tall_grass large_fern rose_bush peony");
		variants("fish", "cod salmon tropical_fish pufferfish");
		variants("cooked_fish", "cooked_cod cooked_salmon");
		variants("coal", "coal charcoal");
		variants("log", "oak_log spruce_log birch_log jungle_log");
		variants("log2", "acacia_log dark_oak_log");
		variants("leaves", "oak_leaves spruce_leaves birch_leaves jungle_leaves");
		variants("leaves2", "acacia_leaves dark_oak_leaves");
		variants("planks", "oak_planks spruce_planks birch_planks jungle_planks acacia_planks dark_oak_planks");
		variants("sapling", "oak_sapling spruce_sapling birch_sapling jungle_sapling acacia_sapling dark_oak_sapling");
		variants("wooden_slab", "oak_slab spruce_slab birch_slab jungle_slab acacia_slab dark_oak_slab");
		variants("stone_slab", "smooth_stone_slab sandstone_slab petrified_oak_slab cobblestone_slab brick_slab stone_brick_slab nether_brick_slab quartz_slab");
		variants("stone_slab2", "red_sandstone_slab");
		variants("sand", "sand red_sand");
		variants("dirt", "dirt coarse_dirt podzol");
		variants("stone", "stone granite polished_granite diorite polished_diorite andesite polished_andesite");
		variants("stonebrick", "stone_bricks mossy_stone_bricks cracked_stone_bricks chiseled_stone_bricks");
		variants("sandstone", "sandstone chiseled_sandstone cut_sandstone");
		variants("red_sandstone", "red_sandstone chiseled_red_sandstone cut_red_sandstone");
		variants("quartz_block", "quartz_block chiseled_quartz_block quartz_pillar");
		variants("prismarine", "prismarine prismarine_bricks dark_prismarine");
		variants("sponge", "sponge wet_sponge");
		variants("cobblestone_wall", "cobblestone_wall mossy_cobblestone_wall");
		variants("tallgrass", "dead_bush short_grass fern");
		variants("golden_apple", "golden_apple enchanted_golden_apple");
		variants("monster_egg", "infested_stone infested_cobblestone infested_stone_bricks");

		String pairs = """
			fireworks firework_rocket, firework_charge firework_star, yellow_flower dandelion, map map, deadbush dead_bush, reeds sugar_cane,
			brick_block bricks, stone_stairs cobblestone_stairs, mob_spawner spawner, noteblock note_block,
			web cobweb, waterlily lily_pad, fence oak_fence, fence_gate oak_fence_gate, trapdoor oak_trapdoor,
			wooden_door oak_door, wooden_button oak_button, wooden_pressure_plate oak_pressure_plate,
			boat oak_boat, sign oak_sign, bed red_bed, golden_rail powered_rail, snow_layer snow, snow snow_block,
			melon melon_slice, melon_block melon, grass grass_block, lit_pumpkin jack_o_lantern,
			hardened_clay terracotta, netherbrick nether_brick, nether_brick nether_bricks,
			quartz_ore nether_quartz_ore, speckled_melon glistering_melon_slice, slime slime_block,
			record_13 music_disc_13, record_cat music_disc_cat, record_blocks music_disc_blocks,
			record_chirp music_disc_chirp, record_far music_disc_far, record_mall music_disc_mall,
			record_mellohi music_disc_mellohi, record_stal music_disc_stal, record_strad music_disc_strad,
			record_ward music_disc_ward, record_11 music_disc_11, record_wait music_disc_wait,
			spawn_egg bat_spawn_egg""";
		for (String pair : pairs.split(",")) {
			String[] both = pair.trim().split("\\s+");
			RENAMED.put(both[0], both[1]);
		}
	}

	private LegacyIds() {
	}

	private static void variants(String name, String modern) {
		BY_DAMAGE.put(name, modern.split(" "));
	}

	static String modern(String id, int damage) {
		String name = id.startsWith("minecraft:") ? id.substring(10) : id;
		int colour = Math.floorMod(damage, 16);
		switch (name) {
			case "dye": return DYES[colour];
			// Banners count their colours from black to white.
			case "banner": return COLOURS[15 - colour] + "_banner";
			case "wool", "carpet", "stained_glass", "stained_glass_pane": return COLOURS[colour] + "_" + name;
			case "stained_hardened_clay": return COLOURS[colour] + "_terracotta";
			case "potion": return name;
			default:
		}
		String[] variants = BY_DAMAGE.get(name);
		if (variants != null) return variants[damage >= 0 && damage < variants.length ? damage : 0];
		return RENAMED.getOrDefault(name, name);
	}
}
