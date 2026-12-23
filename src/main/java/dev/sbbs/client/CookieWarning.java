package dev.sbbs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Warns when the Booster Cookie is about to run out, or has just done so.
 *
 * <p>Read from what SkyBlock writes under the tab list, which the player can see by holding the
 * key. Nothing is asked of the server and nothing is done for the player. Someone who has had no
 * cookie since the game started is never told so.
 */
public final class CookieWarning {

	private static final Pattern PART = Pattern.compile("(\\d+)\\s*([ydhms])(?![a-z])");
	private static final long HOUR = 3600;
	private static final int RED = 0xFFFF5555;

	/** Seconds left, 0 when not active, -1 when the text says nothing about it. */
	private static long left = -1;
	private static boolean wasActive;
	private static boolean warnedSoon;
	private static int ticks;

	private CookieWarning() {
	}

	/** The server has written new text under the tab list. */
	public static void onFooter(Component footer) {
		left = footer == null ? -1 : parse(footer.getString());
	}

	static long parse(String footer) {
		String[] lines = footer.replaceAll("§.", "").split("\n");
		for (int i = 0; i < lines.length - 1; i++) {
			if (!lines[i].trim().equalsIgnoreCase("Cookie Buff")) continue;
			String value = lines[i + 1].trim();
			if (value.startsWith("Not active")) return 0;
			long seconds = 0;
			Matcher part = PART.matcher(value);
			while (part.find()) {
				if (part.group(1).length() > 6) return -1;
				long n = Long.parseLong(part.group(1));
				seconds += n * switch (part.group(2)) {
					case "y" -> 365 * 24 * HOUR;
					case "d" -> 24 * HOUR;
					case "h" -> HOUR;
					case "m" -> 60;
					default -> 1;
				};
			}
			return seconds > 0 ? seconds : -1;
		}
		return -1;
	}

	public static void tick() {
		if (++ticks % 20 != 0 || left < 0) return;
		if (Minecraft.getInstance().player == null || !SafariLocation.inSkyBlock()) return;
		var alerts = ConfigManager.get().warnings;
		if (left == 0) {
			if (wasActive && alerts.cookieWarning) warn("Your Booster Cookie has run out", "Booster Cookie expired.");
			wasActive = false;
			return;
		}
		wasActive = true;
		if (left > alerts.cookieHours * HOUR) {
			// Topped up: warned again when it next runs low.
			warnedSoon = false;
		} else if (!warnedSoon && alerts.cookieWarning) {
			warnedSoon = true;
			warn("Booster Cookie: " + time(left) + " left", "Booster Cookie runs out in " + time(left) + ".");
		}
	}

	static String time(long seconds) {
		long days = seconds / (24 * HOUR);
		long hours = seconds % (24 * HOUR) / HOUR;
		long minutes = seconds % HOUR / 60;
		if (days > 0) return days + "d " + hours + "h";
		if (hours > 0) return hours + "h " + minutes + "m";
		return Math.max(1, minutes) + "m";
	}

	private static void warn(String line, String chat) {
		FullScreenAlert.show("COOKIE", line, "", RED);
		Chat.say("§c" + chat);
	}
}
