package dev.sbbs.client;

import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Web addresses in the mod's chat: shown blue and underlined, and opened in the browser
 * when clicked.
 *
 * <p>Only {@code http} and {@code https} addresses count, and nothing with a login in front
 * of the host ({@code https://safe.site@evil.site}). What a stranger wrote is not opened
 * without asking, as in the game's own chat: a window shows the address and offers to open it.
 * The creator's own sites open straight away.
 */
public final class ChatLinks {

	private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
	private static final int LINK = 0x55AAFF;
	/** An {@code http} address, which is not encrypted. */
	private static final int INSECURE = 0xFF5555;
	private static final int MOST = 300;

	private ChatLinks() {
	}

	/** {@code text} with each address in it made a link, the rest in {@code colour}. */
	static MutableComponent linkify(String text, int colour) {
		MutableComponent out = Component.empty();
		Matcher matcher = URL.matcher(text);
		int from = 0;
		while (matcher.find()) {
			String found = matcher.group();
			// A full stop or a bracket that ends the sentence is not part of the address.
			String address = found.replaceAll("[.,;:!?)\\]}'\"]+$", "");
			URI uri = parse(address);
			if (uri == null) continue;
			int end = matcher.start() + address.length();
			out.append(plain(text.substring(from, matcher.start()), colour));
			// Red when the address is not encrypted, so that it stands out from the blue ones.
			int shade = "http".equalsIgnoreCase(uri.getScheme()) ? INSECURE : LINK;
			out.append(Component.literal(address).withStyle(Style.EMPTY.withColor(shade).withBold(false).withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(uri))));
			from = end;
		}
		out.append(plain(text.substring(from), colour));
		return out;
	}

	private static MutableComponent plain(String text, int colour) {
		return Component.literal(text).withStyle(Style.EMPTY.withColor(colour).withBold(false));
	}

	private static URI parse(String address) {
		if (address.length() > MOST) return null;
		try {
			URI uri = URI.create(address);
			String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
			if (!scheme.equals("http") && !scheme.equals("https")) return null;
			if (uri.getHost() == null || uri.getUserInfo() != null) return null;
			return uri;
		} catch (IllegalArgumentException notAnAddress) {
			return null;
		}
	}

	/** Opens the address a click landed on: straight away for the creator's own, after asking otherwise. */
	public static void open(Screen from, URI uri) {
		if (trusted(uri)) {
			browse(uri);
		} else {
			ConfirmLinkScreen.confirmLinkNow(from, uri);
		}
	}

	private static boolean trusted(URI uri) {
		if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
		String host = uri.getHost().toLowerCase(Locale.ROOT);
		String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
		return host.equals("gaelpreixy42-max.github.io")
			|| host.equals("github.com") && path.startsWith("/gaelpreixy42-max/");
	}

	/**
	 * Hands the address to the system's browser.
	 *
	 * <p>The call moved between game versions, from the platform object to the window
	 * library, so it is looked for rather than named. Failing both, the game's own window
	 * that asks first is used, which opens it by itself.
	 */
	private static void browse(URI uri) {
		try {
			Class.forName("com.mojang.blaze3d.Blaze3D").getMethod("openUri", URI.class).invoke(null, uri);
			return;
		} catch (ReflectiveOperationException | RuntimeException notThere) {
			// An older game: its platform object does it.
		}
		try {
			Object platform = net.minecraft.util.Util.class.getMethod("getPlatform").invoke(null);
			platform.getClass().getMethod("openUri", String.class).invoke(platform, uri.toString());
			return;
		} catch (ReflectiveOperationException | RuntimeException notThere) {
			// Neither: fall through to the window that asks.
		}
		ConfirmLinkScreen.confirmLinkNow(dev.sbbs.compat.Mc.screen(), uri);
	}
}
