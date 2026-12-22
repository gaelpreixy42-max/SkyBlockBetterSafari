package dev.sbbs.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.Expose;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorDropdown;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The look of the mod as one line of text: copy it, send it to someone, and they paste it to get
 * the same theme, menus and HUD layout.
 *
 * <p>Only looks travel. Whatever sends something out or acts for the player (the chat, the party
 * settings, sharing the armour, joining parties on its own), and the player's own lists, stay out
 * of a code and are never changed by one. A pasted code is checked field by field: only a setting
 * that exists, has the right type and sits inside its slider or list is taken.
 */
public final class Presets {

	private static final String PREFIX = "SBBS1:";
	private static final int MAX_CODE = 24_000;
	private static final int MAX_JSON = 200_000;
	/** The sections a code may hold. */
	private static final List<String> SECTIONS = List.of("look", "display", "menus", "itemList", "alerts", "layouts", "search");
	private static final Set<String> LEFT_OUT = Set.of("favourites", "ascending", "order", "filter", "editPositions", "open");
	private static final Pattern COLOUR = Pattern.compile("[0-9a-zA-Z:.#_ -]{0,48}");
	private static final Gson GSON = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();

	private Presets() {
	}

	public static void copy() {
		String code = export();
		Minecraft.getInstance().keyboardHandler.setClipboard(code);
		Chat.say("§aPreset code copied§7 (" + code.length() + " characters): theme, menus, HUD layout and item list look.");
	}

	public static void paste() {
		String text = Minecraft.getInstance().keyboardHandler.getClipboard();
		int applied;
		try {
			applied = apply(text == null ? "" : text.trim());
		} catch (IllegalArgumentException refused) {
			Chat.say("§cNo preset applied: " + refused.getMessage());
			return;
		}
		ConfigManager.save();
		Chat.say("§aPreset applied§7: " + applied + " settings changed.");
	}

	static String export() {
		return export(ConfigManager.get());
	}

	static String export(SbbsConfig config) {
		JsonObject all = GSON.toJsonTree(config).getAsJsonObject();
		JsonObject out = new JsonObject();
		for (String section : SECTIONS) {
			if (!all.has(section)) continue;
			JsonObject copy = all.getAsJsonObject(section).deepCopy();
			for (String left : LEFT_OUT) copy.remove(left);
			out.add(section, copy);
		}
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
				zip.write(out.toString().getBytes(StandardCharsets.UTF_8));
			}
			return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		} catch (java.io.IOException impossible) {
			throw new IllegalStateException(impossible);
		}
	}

	/** Applies a code; returns how many settings it changed. */
	static int apply(String code) {
		return apply(code, ConfigManager.get());
	}

	static int apply(String code, SbbsConfig config) {
		if (!code.startsWith(PREFIX)) throw new IllegalArgumentException("the clipboard does not hold a preset code");
		if (code.length() > MAX_CODE) throw new IllegalArgumentException("that code is too long");
		JsonObject root;
		try {
			byte[] packed;
			try {
				packed = Base64.getUrlDecoder().decode(code.substring(PREFIX.length()).trim());
			} catch (IllegalArgumentException notBase64) {
				throw new IllegalArgumentException("that code is damaged");
			}
			try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
				byte[] json = zip.readNBytes(MAX_JSON + 1);
				if (json.length > MAX_JSON) throw new IllegalArgumentException("that code is too large");
				root = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
			}
		} catch (IllegalArgumentException refused) {
			throw refused;
		} catch (Exception unreadable) {
			throw new IllegalArgumentException("that code is damaged");
		}
		int changed = 0;
		for (String section : SECTIONS) {
			if (!root.has(section) || !root.get(section).isJsonObject()) continue;
			try {
				Field holder = SbbsConfig.class.getField(section);
				changed += merge(holder.get(config), root.getAsJsonObject(section));
			} catch (ReflectiveOperationException missing) {
				// A section this version does not have: left alone.
			}
		}
		return changed;
	}

	private static int merge(Object target, JsonObject values) throws IllegalAccessException {
		int changed = 0;
		for (Field field : target.getClass().getDeclaredFields()) {
			if (Modifier.isStatic(field.getModifiers()) || field.getAnnotation(Expose.class) == null
				|| LEFT_OUT.contains(field.getName()) || !values.has(field.getName())) continue;
			Object value = accepted(field, values.get(field.getName()));
			if (value == null) continue;
			field.setAccessible(true);
			if (!value.equals(field.get(target))) {
				field.set(target, value);
				changed++;
			}
		}
		return changed;
	}

	/** The value if it is a sound one for this field, else null. */
	private static Object accepted(Field field, JsonElement element) {
		try {
			Class<?> type = field.getType();
			if (!element.isJsonPrimitive()) return null;
			if (type == boolean.class) return element.getAsJsonPrimitive().isBoolean() ? element.getAsBoolean() : null;
			if (type == String.class) {
				String text = element.getAsString();
				return element.getAsJsonPrimitive().isString() && COLOUR.matcher(text).matches() ? text : null;
			}
			if (!element.getAsJsonPrimitive().isNumber()) return null;
			double number = element.getAsDouble();
			if (Double.isNaN(number) || Double.isInfinite(number)) return null;
			ConfigEditorSlider slider = field.getAnnotation(ConfigEditorSlider.class);
			ConfigEditorDropdown dropdown = field.getAnnotation(ConfigEditorDropdown.class);
			if (slider != null && (number < slider.minValue() || number > slider.maxValue())) return null;
			if (dropdown != null && (number < 0 || number >= dropdown.values().length)) return null;
			if (slider == null && dropdown == null && Math.abs(number) > 4_000_000_000L) return null;
			if (type == int.class) {
				return number == Math.rint(number) && Math.abs(number) <= Integer.MAX_VALUE ? (Object) (int) number : null;
			}
			if (type == float.class) return (float) number;
			if (type == double.class) return number;
			return null;
		} catch (RuntimeException invalid) {
			return null;
		}
	}
}
