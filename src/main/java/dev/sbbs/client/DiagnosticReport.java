package dev.sbbs.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.sbbs.SBBS;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * A text to paste when asking for help: versions, what has been changed from the defaults, the
 * update log and the other mods. It holds nothing about the account: the player's name and the
 * home folder are taken out of every line, the chat settings are left out, and no launch arguments
 * are read at all.
 */
public final class DiagnosticReport {

	private static final Gson GSON = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();
	/** Sections, then single fields, that are never listed. */
	private static final Set<String> LEFT_OUT = Set.of("chat", "itemList.favourites", "itemList.ascending");

	private DiagnosticReport() {
	}

	/** Builds the report and puts it on the clipboard. */
	public static void copy() {
		String text = build();
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
		Chat.say("§aReport copied§7 (" + text.lines().count() + " lines). Paste it where you ask for help. "
			+ "It has no account details; read it first if you like.");
	}

	static String build() {
		FabricLoader loader = FabricLoader.getInstance();
		StringBuilder out = new StringBuilder("SBBS report\n");
		out.append("SBBS: ").append(version(loader, SBBS.MOD_ID)).append('\n');
		out.append("Minecraft: ").append(version(loader, "minecraft")).append('\n');
		out.append("Fabric Loader: ").append(version(loader, "fabricloader")).append('\n');
		out.append("Java: ").append(System.getProperty("java.version")).append(" (")
			.append(System.getProperty("java.vendor", "?")).append(")\n");
		out.append("System: ").append(System.getProperty("os.name")).append(' ')
			.append(System.getProperty("os.version")).append(' ').append(System.getProperty("os.arch")).append('\n');
		out.append("Memory limit: ").append(Runtime.getRuntime().maxMemory() >> 20).append(" MB\n");
		out.append("Launcher: ").append(System.getProperty("minecraft.launcher.brand", "unknown")).append(" via ")
			.append(mainClass()).append('\n');
		Minecraft client = Minecraft.getInstance();
		if (client.options != null) {
			out.append("GUI scale: ").append(client.options.guiScale().get()).append(", language ")
				.append(client.options.languageCode).append('\n');
		}

		out.append("\nSettings changed from the defaults:\n");
		List<String> changes = new ArrayList<>();
		diff(GSON.toJsonTree(new SbbsConfig()), GSON.toJsonTree(ConfigManager.get()), "", changes);
		if (changes.isEmpty()) out.append("  none\n");
		for (String change : changes) out.append("  ").append(change).append('\n');

		out.append("\nUpdate log:\n");
		Path log = loader.getGameDir().resolve("sbbs-update.log");
		try {
			if (Files.isRegularFile(log)) {
				for (String line : Files.readAllLines(log, StandardCharsets.UTF_8)) out.append("  ").append(line).append('\n');
			} else {
				out.append("  no log\n");
			}
		} catch (Exception unreadable) {
			out.append("  unreadable\n");
		}

		Set<String> mods = new TreeSet<>();
		for (ModContainer mod : loader.getAllMods()) {
			String id = mod.getMetadata().getId();
			if (id.startsWith("fabric-") && !id.equals("fabric-api") || id.startsWith("java") || id.equals("mixinextras")) continue;
			mods.add(id + " " + mod.getMetadata().getVersion().getFriendlyString());
		}
		out.append("\nMods (").append(mods.size()).append("):\n");
		for (String mod : mods) out.append("  ").append(mod).append('\n');
		return clean(out.toString());
	}

	private static String version(FabricLoader loader, String id) {
		return loader.getModContainer(id).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
	}

	/** The class that starts the game, which tells launchers apart; never the arguments after it. */
	private static String mainClass() {
		String start = System.getProperty("sun.java.command", "").trim();
		return start.contains(" ") ? start.substring(0, start.indexOf(' ')) : start.isEmpty() ? "unknown" : start;
	}

	private static void diff(JsonElement base, JsonElement now, String path, List<String> out) {
		if (LEFT_OUT.contains(path)) return;
		if (base.isJsonObject() && now.isJsonObject()) {
			JsonObject a = base.getAsJsonObject();
			JsonObject b = now.getAsJsonObject();
			for (String key : b.keySet()) {
				if (a.has(key)) diff(a.get(key), b.get(key), path.isEmpty() ? key : path + "." + key, out);
			}
			return;
		}
		if (!base.equals(now)) {
			String value = now.toString();
			out.add(path + " = " + (value.length() > 80 ? value.substring(0, 80) + "…" : value));
		}
	}

	/** Takes the home folder and the player's name out of the text. */
	static String clean(String text) {
		String home = System.getProperty("user.home", "");
		if (!home.isEmpty()) {
			text = text.replace(home, "~").replace(home.replace('\\', '/'), "~");
		}
		Minecraft client = Minecraft.getInstance();
		String name = client != null && client.getUser() != null ? client.getUser().getName() : "";
		if (name != null && name.length() >= 3) {
			text = text.replaceAll("(?i)" + java.util.regex.Pattern.quote(name), "<player>");
		}
		return text.replace("\r", "");
	}

	static String lower(String s) {
		return s.toLowerCase(Locale.ROOT);
	}
}
