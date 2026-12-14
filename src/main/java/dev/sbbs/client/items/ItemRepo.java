package dev.sbbs.client.items;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.sbbs.SBBS;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Every SkyBlock item and recipe, from the same place NotEnoughUpdates takes them: the
 * community's <a href="https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO">NEU-REPO</a>
 * (MIT, Moulberry and contributors). The repository is downloaded when the game first needs
 * it, and again whenever its latest commit changes, so new items arrive without a mod update.
 */
public final class ItemRepo {

	private static final String LATEST =
		"https://api.github.com/repos/NotEnoughUpdates/NotEnoughUpdates-REPO/commits/master";
	private static final String ZIP = "https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/";
	private static final long CHECK_MILLIS = 30 * 60_000L;
	private static final long RETRY_MILLIS = 60_000L;

	private static final Pattern RARITY = Pattern.compile(
		"(VERY SPECIAL|ULTIMATE|SUPREME|MYTHIC|LEGENDARY|DIVINE|EPIC|UNCOMMON|COMMON|RARE|SPECIAL|ADMIN)"
			+ "(?: DUNGEON)?((?: [A-Z]{3,})*)(?: . )?$");
	/** The repository also describes creatures and people. */
	private static final Pattern MOB = Pattern.compile(".*_(NPC|MONSTER|MINIBOSS|BOSS|SC|ANIMAL)$");

	/** One item. Its stack is built the first time it is drawn, on the render thread. */
	public static final class Entry {
		public final String id;
		/** The name without its colour codes. */
		public final String name;
		public final String tier;
		public final String category;
		public final boolean vanilla;
		/** A creature or a person rather than an item. */
		public final boolean mob;
		/** The words of the name and of the description, as the search reads them. */
		final String[] titleWords;
		final String[] loreWords;
		private final JsonObject json;
		private final List<String> lore;
		private ItemStack stack;
		private int builtFor;

		private Entry(JsonObject json, JsonObject petNumbers) {
			this.json = json;
			id = text(json, "internalname", "");
			lore = new ArrayList<>();
			if (json.has("lore")) {
				for (JsonElement line : json.getAsJsonArray("lore")) lore.add(filled(line.getAsString(), petNumbers));
			}
			name = plain(filled(text(json, "displayname", id), petNumbers));
			String found = "";
			String kind = "";
			for (int i = lore.size() - 1; i >= 0 && found.isEmpty(); i--) {
				Matcher m = RARITY.matcher(plain(lore.get(i)).trim());
				if (!m.find()) continue;
				found = m.group(1).replace(' ', '_');
				kind = m.group(2) == null ? "" : m.group(2).trim().replace(' ', '_');
			}
			tier = found;
			category = kind;
			vanilla = json.has("vanilla") && json.get("vanilla").getAsBoolean();
			mob = MOB.matcher(id).matches();
			titleWords = Search.words(name);
			loreWords = Search.words(plain(String.join(" ", lore)));
		}

		/** The item as SkyBlock would hand it over: name, description, data, head and model. */
		/**
		 * The icon as drawn in the grid: without the enchantment shimmer. A shimmering item is
		 * drawn afresh every frame, and a page holds dozens of them.
		 */
		ItemStack listIcon() {
			ItemStack full = icon();
			if (stillOf != full) {
				stillOf = full;
				still = full;
				if (full.hasFoil()) {
					still = full.copy();
					still.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
				}
			}
			return still;
		}

		private ItemStack stillOf;
		private ItemStack still;

		public ItemStack icon() {
			if (stack == null || builtFor != packs) {
				builtFor = packs;
				try {
					stack = build(json, name, lore);
				} catch (RuntimeException odd) {
					// One badly formed item must not take the screen down.
					stack = new ItemStack(Items.BARRIER);
					stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
				}
			}
			return stack;
		}

		/** The wiki page the repository gives for it, or {@code null}. */
		public String wiki() {
			if (!json.has("info") || !"WIKI_URL".equals(text(json, "infoType", ""))) return null;
			String first = null;
			for (JsonElement link : json.getAsJsonArray("info")) {
				String url = link.getAsString();
				if (!url.startsWith("https://")) continue;
				if (url.startsWith("https://wiki.hypixel.net/")) return url;
				if (first == null) first = url;
			}
			return first;
		}

		/** A pet's name and description leave gaps for its level and stats: show both ends. */
		private String filled(String line, JsonObject numbers) {
			int split = id.indexOf(';');
			if (line.indexOf('{') < 0 || split < 0 || numbers == null) return line;
			String[] tiers = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};
			int tierAt = id.charAt(id.length() - 1) - '0';
			JsonObject pet = numbers.getAsJsonObject(id.substring(0, split));
			if (pet == null || tierAt < 0 || tierAt >= tiers.length) return line;
			JsonObject levels = pet.getAsJsonObject(tiers[tierAt]);
			if (levels == null) return line;
			int low = Integer.MAX_VALUE;
			int high = Integer.MIN_VALUE;
			for (String level : levels.keySet()) {
				if (!level.matches("\\d+")) continue;
				low = Math.min(low, Integer.parseInt(level));
				high = Math.max(high, Integer.parseInt(level));
			}
			if (low > high) return line;
			JsonObject first = levels.getAsJsonObject(String.valueOf(low));
			JsonObject last = levels.getAsJsonObject(String.valueOf(high));
			String out = line.replace("{LVL}", low + "➡" + high);
			JsonObject stats = first.getAsJsonObject("statNums");
			if (stats != null) {
				for (String stat : stats.keySet()) {
					out = out.replace("{" + stat + "}", Panels.number(stats.get(stat).getAsDouble()) + "➡"
						+ Panels.number(last.getAsJsonObject("statNums").get(stat).getAsDouble()));
				}
			}
			JsonArray others = first.getAsJsonArray("otherNums");
			if (others != null) {
				for (int i = 0; i < others.size(); i++) {
					out = out.replace("{" + i + "}", Panels.number(others.get(i).getAsDouble()) + "➡"
						+ Panels.number(last.getAsJsonArray("otherNums").get(i).getAsDouble()));
				}
			}
			return out;
		}
	}

	/** So much of one thing, as a recipe names it. */
	public record Part(String id, double count) {
		static Part of(String text) {
			int colon = text.lastIndexOf(':');
			if (colon < 0) return new Part(text, 1);
			try {
				return new Part(text.substring(0, colon), Double.parseDouble(text.substring(colon + 1)));
			} catch (NumberFormatException odd) {
				return new Part(text, 1);
			}
		}
	}

	/** One way of getting something. A crafting recipe has nine inputs, empty slots being {@code null}. */
	public record Recipe(String type, List<Part> inputs, Part output, String note) {
	}

	private static volatile List<Entry> items = List.of();
	private static volatile Map<String, Entry> byId = Map.of();
	private static volatile Map<String, List<Recipe>> recipes = Map.of();
	private static volatile Map<String, List<Recipe>> usages = Map.of();
	private static volatile Map<String, List<String>> groups = Map.of();
	private static volatile boolean loading;
	private static volatile String problem;
	private static long checkedAt;
	/** Changes with the resource packs, so that models are looked for again. */
	private static int packs;

	private ItemRepo() {
	}

	public static List<Entry> items() {
		return items;
	}

	public static Entry get(String id) {
		return byId.get(id);
	}

	public static List<Recipe> recipesFor(String id) {
		return recipes.getOrDefault(id, List.of());
	}

	public static List<Recipe> usagesOf(String id) {
		return usages.getOrDefault(id, List.of());
	}

	/** The items the list folds under this one, such as the levels of an enchantment. */
	public static List<String> groupOf(String id) {
		return groups.getOrDefault(id, List.of());
	}

	/** Why the list is empty, or {@code null}. */
	public static String problem() {
		return problem;
	}

	/** Loads the list, and now and then looks for a newer one. Cheap to call every frame. */
	public static void ensure() {
		packs = Minecraft.getInstance().getResourcePackRepository().getSelectedIds().hashCode();
		long now = System.currentTimeMillis();
		if (loading || now - checkedAt < (items.isEmpty() ? RETRY_MILLIS : CHECK_MILLIS)) return;
		checkedAt = now;
		loading = true;
		Thread thread = new Thread(ItemRepo::load, "sbbs-items");
		thread.setDaemon(true);
		thread.start();
	}

	private static Path file(String name) {
		return FabricLoader.getInstance().getConfigDir().resolve(name);
	}

	private static void load() {
		Path zip = file("sbbs-neu-repo.zip");
		Path commit = file("sbbs-neu-repo.commit");
		try {
			// What is already here is shown straight away, before asking GitHub anything.
			if (items.isEmpty() && Files.exists(zip)) read(zip);
			String have = Files.exists(zip) && Files.exists(commit) ? Files.readString(commit).trim() : "";
			try {
				String latest = latestCommit();
				if (!latest.equals(have)) {
					download(latest, zip);
					Files.writeString(commit, latest);
					read(zip);
				}
			} catch (IOException e) {
				if (items.isEmpty()) throw e;
				SBBS.LOGGER.debug("Could not check for new items: {}", e.toString());
			}
			problem = null;
		} catch (IOException | RuntimeException e) {
			SBBS.LOGGER.warn("Could not load the SkyBlock item list", e);
			problem = "Could not load the items";
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			loading = false;
		}
	}

	private static HttpClient client() {
		return HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(Duration.ofSeconds(10))
			.build();
	}

	private static HttpRequest request(String url, int seconds) {
		return HttpRequest.newBuilder(URI.create(url))
			.timeout(Duration.ofSeconds(seconds))
			.header("User-Agent", SBBS.MOD_ID)
			.GET().build();
	}

	private static String latestCommit() throws IOException, InterruptedException {
		HttpResponse<String> response = client().send(request(LATEST, 15), HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() != 200) throw new IOException("status " + response.statusCode());
		String sha = JsonParser.parseString(response.body()).getAsJsonObject().get("sha").getAsString();
		if (!sha.matches("[0-9a-f]{40}")) throw new IOException("not a commit");
		return sha;
	}

	private static void download(String commit, Path zip) throws IOException, InterruptedException {
		Path part = zip.resolveSibling(zip.getFileName() + ".part");
		HttpResponse<Path> response = client().send(request(ZIP + commit + ".zip", 180),
			HttpResponse.BodyHandlers.ofFile(part));
		if (response.statusCode() != 200) throw new IOException("status " + response.statusCode());
		Files.move(part, zip, StandardCopyOption.REPLACE_EXISTING);
	}

	/** Reads the items straight out of the archive; nothing is unpacked onto the disk. */
	private static void read(Path path) throws IOException {
		List<Entry> read = new ArrayList<>();
		Map<String, List<String>> children = new HashMap<>();
		try (ZipFile zip = new ZipFile(path.toFile())) {
			JsonObject petNumbers = null;
			JsonObject parents = null;
			List<ZipEntry> found = new ArrayList<>();
			Enumeration<? extends ZipEntry> all = zip.entries();
			while (all.hasMoreElements()) {
				ZipEntry entry = all.nextElement();
				String name = entry.getName().substring(entry.getName().indexOf('/') + 1);
				if (name.equals("constants/petnums.json")) petNumbers = json(zip, entry);
				else if (name.equals("constants/parents.json")) parents = json(zip, entry);
				else if (name.startsWith("items/") && name.endsWith(".json")) found.add(entry);
			}
			for (ZipEntry entry : found) {
				try {
					Entry item = new Entry(json(zip, entry), petNumbers);
					if (!item.id.isEmpty()) read.add(item);
				} catch (RuntimeException odd) {
					SBBS.LOGGER.debug("Skipped {}: {}", entry.getName(), odd.toString());
				}
			}
			if (parents != null) {
				for (Map.Entry<String, JsonElement> group : parents.entrySet()) {
					List<String> ids = new ArrayList<>();
					for (JsonElement child : group.getValue().getAsJsonArray()) ids.add(child.getAsString());
					children.put(group.getKey(), ids);
				}
			}
		}
		index(read);
		groups = children;
		items = List.copyOf(read);
	}

	/** Files every recipe under what it makes and under everything it takes. */
	private static void index(List<Entry> read) {
		Map<String, Entry> ids = new HashMap<>();
		Map<String, List<Recipe>> made = new HashMap<>();
		Map<String, List<Recipe>> used = new HashMap<>();
		for (Entry e : read) ids.put(e.id, e);
		for (Entry e : read) {
			List<Recipe> own = new ArrayList<>();
			try {
				if (e.json.has("recipe")) own.add(crafting(e.id, e.json.getAsJsonObject("recipe")));
				if (e.json.has("recipes")) {
					for (JsonElement element : e.json.getAsJsonArray("recipes")) {
						parse(e, element.getAsJsonObject(), own);
					}
				}
			} catch (RuntimeException odd) {
				SBBS.LOGGER.debug("Recipe of {} skipped: {}", e.id, odd.toString());
			}
			for (Recipe recipe : own) {
				made.computeIfAbsent(recipe.output().id(), k -> new ArrayList<>()).add(recipe);
				recipe.inputs().stream().filter(Objects::nonNull).map(Part::id).distinct()
					.forEach(in -> used.computeIfAbsent(in, k -> new ArrayList<>()).add(recipe));
			}
		}
		byId = ids;
		recipes = made;
		usages = used;
	}

	private static Recipe crafting(String id, JsonObject grid) {
		List<Part> inputs = new ArrayList<>();
		for (String row : new String[] {"A", "B", "C"}) {
			for (int column = 1; column <= 3; column++) {
				String slot = text(grid, row + column, "");
				inputs.add(slot.isEmpty() ? null : Part.of(slot));
			}
		}
		int count = grid.has("count") ? grid.get("count").getAsInt() : 1;
		return new Recipe("crafting", inputs, new Part(text(grid, "overrideOutputId", id), count), "");
	}

	private static void parse(Entry owner, JsonObject json, List<Recipe> into) {
		String type = text(json, "type", "crafting");
		List<Part> inputs = new ArrayList<>();
		switch (type) {
			case "crafting" -> into.add(crafting(owner.id, json));
			case "forge" -> {
				for (JsonElement in : json.getAsJsonArray("inputs")) inputs.add(Part.of(in.getAsString()));
				int seconds = json.has("duration") ? json.get("duration").getAsInt() : 0;
				double count = json.has("count") ? json.get("count").getAsDouble() : 1;
				into.add(new Recipe(type, inputs, new Part(text(json, "overrideOutputId", owner.id), count),
					seconds == 0 ? "" : duration(seconds)));
			}
			case "npc_shop", "trade" -> {
				JsonElement cost = json.get("cost");
				if (cost.isJsonArray()) {
					for (JsonElement in : cost.getAsJsonArray()) inputs.add(Part.of(in.getAsString()));
				} else {
					inputs.add(Part.of(cost.getAsString()));
				}
				into.add(new Recipe(type, inputs, Part.of(text(json, "result", owner.id)),
					type.equals("npc_shop") ? owner.name : ""));
			}
			case "katgrade" -> {
				inputs.add(Part.of(text(json, "input", "")));
				if (json.has("items")) {
					for (JsonElement in : json.getAsJsonArray("items")) inputs.add(Part.of(in.getAsString()));
				}
				if (json.has("coins")) inputs.add(new Part("SKYBLOCK_COIN", json.get("coins").getAsDouble()));
				into.add(new Recipe(type, inputs, Part.of(text(json, "output", owner.id)),
					json.has("time") ? duration(json.get("time").getAsInt()) : ""));
			}
			case "drops" -> {
				for (JsonElement element : json.getAsJsonArray("drops")) {
					JsonObject drop = element.getAsJsonObject();
					into.add(new Recipe(type, List.of(new Part(owner.id, 1)), Part.of(text(drop, "id", "")),
						text(drop, "chance", "")));
				}
			}
			default -> {
			}
		}
	}

	private static String duration(int seconds) {
		if (seconds >= 86400) return seconds / 86400 + "d " + seconds % 86400 / 3600 + "h";
		if (seconds >= 3600) return seconds / 3600 + "h " + seconds % 3600 / 60 + "m";
		return seconds / 60 + "m " + seconds % 60 + "s";
	}

	private static JsonObject json(ZipFile zip, ZipEntry entry) throws IOException {
		try (InputStream in = zip.getInputStream(entry);
			 Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	private static String text(JsonObject json, String key, String otherwise) {
		return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : otherwise;
	}

	private static String plain(String formatted) {
		return formatted.replaceAll("§.", "");
	}

	// ---- The stack ----------------------------------------------------------------------

	/** A line written with § codes, upright as the server sends it rather than in lore italics. */
	static Component formatted(String line) {
		MutableComponent out = Component.empty();
		Style upright = Style.EMPTY.withItalic(false);
		Style style = upright;
		int from = 0;
		for (int i = 0; i < line.length() - 1; i++) {
			if (line.charAt(i) != '§') continue;
			if (i > from) out.append(Component.literal(line.substring(from, i)).setStyle(style));
			ChatFormatting code = ChatFormatting.getByCode(line.charAt(i + 1));
			if (code != null) {
				// A colour, like a reset, ends the bold and the rest before it.
				if (code == ChatFormatting.RESET) style = upright;
				else if ("0123456789abcdefABCDEF".indexOf(line.charAt(i + 1)) >= 0) style = upright.applyFormat(code);
				else style = style.applyFormat(code);
			}
			from = i + 2;
			i++;
		}
		if (from < line.length()) out.append(Component.literal(line.substring(from)).setStyle(style));
		return out;
	}

	private static ItemStack build(JsonObject json, String name, List<String> lore) {
		CompoundTag tag = new CompoundTag();
		try {
			tag = TagParser.parseCompoundFully(LegacyNbt.modernise(text(json, "nbttag", "{}")));
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException badData) {
			SBBS.LOGGER.debug("Unreadable data on {}: {}", text(json, "internalname", "?"), badData.getMessage());
		}
		Identifier model = Identifier.tryParse(tag.getString("ItemModel").orElse(""));
		int damage = json.has("damage") ? json.get("damage").getAsInt() : 0;

		// A vanilla model names the item itself; otherwise the 1.8 name says what it is.
		Item item = null;
		if (model != null && model.getNamespace().equals("minecraft")) {
			item = BuiltInRegistries.ITEM.getOptional(model).orElse(null);
		}
		if (item == null) {
			Identifier legacy = Identifier.tryParse(
				"minecraft:" + LegacyIds.modern(text(json, "itemid", "minecraft:barrier"), damage));
			item = legacy == null ? Items.BARRIER : BuiltInRegistries.ITEM.getOptional(legacy).orElse(Items.BARRIER);
		}
		ItemStack stack = new ItemStack(item);

		String title = text(json, "displayname", name);
		stack.set(DataComponents.CUSTOM_NAME, formatted(title.indexOf('{') < 0 ? title : name));
		stack.set(DataComponents.LORE, new ItemLore(lore.stream().map(ItemRepo::formatted).toList()));
		// What SkyBlock puts in an item's data, which resource packs tell items apart by.
		tag.getCompound("ExtraAttributes")
			.ifPresent(extra -> stack.set(DataComponents.CUSTOM_DATA, CustomData.of(extra)));
		if (model != null && !model.getNamespace().equals("minecraft") && hasModel(model)) {
			stack.set(DataComponents.ITEM_MODEL, model);
		}
		tag.getCompound("SkullOwner").ifPresent(owner -> skin(stack, owner));
		tag.getCompound("display").flatMap(display -> display.getInt("color"))
			.ifPresent(colour -> stack.set(DataComponents.DYED_COLOR, new DyedItemColor(colour)));
		if (tag.getList("ench").map(list -> !list.isEmpty()).orElse(false)) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}

		// Hypixel's description is the whole of it: hide the lines Minecraft would add.
		LinkedHashSet<DataComponentType<?>> hidden = new LinkedHashSet<>(List.of(
			DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.UNBREAKABLE, DataComponents.ENCHANTMENTS,
			DataComponents.STORED_ENCHANTMENTS, DataComponents.DYED_COLOR, DataComponents.POTION_CONTENTS,
			DataComponents.BANNER_PATTERNS, DataComponents.JUKEBOX_PLAYABLE, DataComponents.FIREWORKS,
			DataComponents.FIREWORK_EXPLOSION, DataComponents.MAP_ID));
		stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(false, hidden));
		return stack;
	}

	/** Whether a loaded resource pack has the model; without it the item would be a purple block. */
	private static boolean hasModel(Identifier model) {
		return Minecraft.getInstance().getResourceManager().getResource(
			Identifier.fromNamespaceAndPath(model.getNamespace(), "items/" + model.getPath() + ".json")).isPresent();
	}

	private static void skin(ItemStack stack, CompoundTag owner) {
		ListTag textures = owner.getCompound("Properties").flatMap(p -> p.getList("textures")).orElse(null);
		if (textures == null || textures.isEmpty()) return;
		CompoundTag texture = textures.getCompound(0).orElse(null);
		if (texture == null) return;
		String value = texture.getString("Value").orElse("");
		if (value.isEmpty()) return;
		UUID id;
		try {
			id = UUID.fromString(owner.getString("Id").orElse(""));
		} catch (IllegalArgumentException none) {
			id = UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
		}
		Property property = texture.getString("Signature")
			.map(signature -> new Property("textures", value, signature))
			.orElseGet(() -> new Property("textures", value));
		GameProfile profile = new GameProfile(id, "", new PropertyMap(ImmutableMultimap.of("textures", property)));
		stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
	}
}
