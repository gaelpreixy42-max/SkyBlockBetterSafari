package dev.sbbs.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sbbs.SBBS;
import dev.sbbs.compat.Textures;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The project's website drawn inside the game: its text, buttons and small pictures, laid out in
 * a narrow column. It is a preview, not a browser: no scripts, no styles, only what the page says.
 *
 * <p>Only this project's own site is ever asked, over HTTPS, with no redirects; the page is cut up
 * into headings, paragraphs, list items, buttons and pictures. Pictures come as small PNG copies
 * (the game cannot read the site's WebP ones) and are fetched when they come into view.
 */
final class SitePage {

	static final String BASE = "https://gaelpreixy42-max.github.io/SkyBlockBetterSafari/";
	private static final long MAX_PAGE = 500_000;
	private static final long MAX_PICTURE = 1_500_000;
	private static final long KEEP_MILLIS = 600_000;

	enum Kind { KICKER, H1, H2, H3, TEXT, ITEM, CAPTION, BUTTON, PICTURE, NONE }

	/** One piece of the page: its text (or a picture's name) and where a button goes. */
	record Block(Kind kind, String text, String link, boolean primary) {
	}

	/** A callback for something clickable. */
	interface Sink {
		void add(int x, int y, int w, int h, Runnable action);
	}

	private static final ExecutorService WORKER = Executors.newFixedThreadPool(2, task -> {
		Thread thread = new Thread(task, "sbbs-site-page");
		thread.setDaemon(true);
		return thread;
	});
	private static final AtomicBoolean fetching = new AtomicBoolean();
	private static volatile List<Block> blocks;
	private static volatile long fetchedAt;
	private static volatile boolean failed;
	private static HttpClient http;

	/** A picture: its bytes once fetched, then its texture once the render thread has made it. */
	private static final class Picture {
		volatile byte[] bytes;
		volatile boolean asked;
		volatile boolean broken;
		Identifier id;
		int width;
		int height;
	}

	private static final Map<String, Picture> PICTURES = new HashMap<>();
	private static final AtomicBoolean pictureFetching = new AtomicBoolean();

	private SitePage() {
	}

	// ---- Fetching -----------------------------------------------------------------

	static boolean ready() {
		return blocks != null;
	}

	static boolean failed() {
		return failed && blocks == null;
	}

	/** Asks for the page if it has not been read lately; cheap to call every frame. */
	static void ensure() {
		boolean stale = blocks == null || System.currentTimeMillis() - fetchedAt > KEEP_MILLIS;
		if (!stale || !fetching.compareAndSet(false, true)) return;
		WORKER.execute(() -> {
			try {
				byte[] body = get(URI.create(BASE + "index.html"), MAX_PAGE);
				blocks = parse(new String(body, StandardCharsets.UTF_8));
				fetchedAt = System.currentTimeMillis();
				failed = false;
			} catch (Exception unavailable) {
				failed = true;
				fetchedAt = System.currentTimeMillis() - KEEP_MILLIS + 60_000;
				SBBS.LOGGER.debug("Site page unavailable: {}", unavailable.toString());
			} finally {
				fetching.set(false);
			}
		});
	}

	/** The page's bytes; only this site's own address is accepted, and nothing is followed elsewhere. */
	private static byte[] get(URI uri, long limit) throws Exception {
		if (!"https".equals(uri.getScheme()) || !"gaelpreixy42-max.github.io".equals(uri.getHost())
			|| !uri.getPath().startsWith("/SkyBlockBetterSafari/")) {
			throw new java.io.IOException("not this project's site");
		}
		if (http == null) {
			http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
		}
		HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
			.header("User-Agent", SBBS.MOD_ID).GET().build();
		HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
		if (response.statusCode() != 200) {
			response.body().close();
			throw new java.io.IOException("HTTP " + response.statusCode());
		}
		try (InputStream in = response.body()) {
			byte[] data = in.readNBytes((int) limit + 1);
			if (data.length > limit) throw new java.io.IOException("too large");
			return data;
		}
	}

	// ---- Reading the HTML ---------------------------------------------------------

	private static final Pattern TOKEN = Pattern.compile(
		"<!--.*?-->|<![^>]*>|<(/?)([a-zA-Z][a-zA-Z0-9]*)((?:\"[^\"]*\"|'[^']*'|[^>\"'])*)>|([^<]+)", Pattern.DOTALL);
	private static final java.util.Set<String> VOID = java.util.Set.of("img", "br", "hr", "meta", "link", "input", "source");
	private static final java.util.Set<String> SKIPPED = java.util.Set.of("head", "script", "style", "svg", "nav", "noscript");
	private static final String[] SKIPPED_CLASSES = {"ico", "stats", "chips", "lightbox", "topbar"};

	static List<Block> parse(String html) {
		List<Block> out = new ArrayList<>();
		StringBuilder text = new StringBuilder();
		Kind kind = Kind.TEXT;
		String link = null;
		boolean primary = false;
		boolean footer = false;
		boolean button = false;
		String skip = null;
		int depth = 0;
		Matcher matcher = TOKEN.matcher(html);
		while (matcher.find()) {
			String name = matcher.group(2);
			if (name == null && matcher.group(4) == null) continue;
			if (name == null) {
				if (skip == null) text.append(decode(matcher.group(4)));
				continue;
			}
			name = name.toLowerCase(Locale.ROOT);
			boolean closing = !matcher.group(1).isEmpty();
			String attributes = matcher.group(3);
			if (skip != null) {
				if (name.equals(skip) && !VOID.contains(name)) {
					depth += closing ? -1 : 1;
					if (depth == 0) skip = null;
				}
				continue;
			}
			if (!closing && !VOID.contains(name) && (SKIPPED.contains(name) || hasClass(attributes, SKIPPED_CLASSES))) {
				skip = name;
				depth = 1;
				flush(out, text, kind, link, primary);
				continue;
			}
			if (name.equals("img")) {
				flush(out, text, kind, link, primary);
				String source = attribute(attributes, "src");
				if (source != null) out.add(new Block(Kind.PICTURE, previewName(source), null, false));
				continue;
			}
			if (name.equals("br")) {
				text.append(' ');
				continue;
			}
			// A link inside a line of text stays part of that line; only the buttons are blocks of their own.
			if (name.equals("a") && (closing ? !button : !hasClass(attributes, "btn", "cta"))) continue;
			if (!isBlock(name)) continue;

			flush(out, text, kind, link, primary);
			link = null;
			primary = false;
			if (closing) {
				if (name.equals("a")) button = false;
				if (name.equals("footer")) footer = false;
				kind = footer ? Kind.CAPTION : Kind.TEXT;
				continue;
			}
			if (name.equals("footer")) footer = true;
			kind = switch (name) {
				case "h1" -> Kind.H1;
				case "h2" -> Kind.H2;
				case "h3", "h4" -> Kind.H3;
				case "li" -> Kind.ITEM;
				case "figcaption" -> Kind.CAPTION;
				case "a" -> {
					if (hasClass(attributes, "btn", "cta")) {
						button = true;
						link = resolve(attribute(attributes, "href"));
						primary = hasClass(attributes, "primary");
						// A button that only scrolls the real page has nowhere to go here.
						yield link == null ? Kind.NONE : Kind.BUTTON;
					}
					yield footer ? Kind.CAPTION : Kind.TEXT;
				}
				default -> hasClass(attributes, "kicker") ? Kind.KICKER : footer ? Kind.CAPTION : Kind.TEXT;
			};
		}
		flush(out, text, kind, link, primary);
		return out;
	}

	private static boolean isBlock(String name) {
		return switch (name) {
			case "div", "section", "main", "header", "footer", "ul", "ol", "li", "p", "h1", "h2", "h3", "h4", "figure",
				"figcaption", "article", "a" -> true;
			default -> false;
		};
	}

	/** Text that is only an inline link inside a paragraph is not a button: only the btn and cta ones are. */
	private static void flush(List<Block> out, StringBuilder text, Kind kind, String link, boolean primary) {
		String line = text.toString().replaceAll("\\s+", " ").trim();
		text.setLength(0);
		if (line.isEmpty() || line.equals("–") || kind == Kind.NONE) return;
		out.add(new Block(kind, line, kind == Kind.BUTTON ? link : null, primary));
	}

	private static boolean hasClass(String attributes, String... names) {
		String classes = attribute(attributes, "class");
		if (classes == null) return false;
		for (String have : classes.split("\\s+")) {
			for (String name : names) if (have.equals(name)) return true;
		}
		return false;
	}

	private static String attribute(String attributes, String name) {
		Matcher m = Pattern.compile("(?:^|\\s)" + name + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(attributes);
		if (!m.find()) return null;
		return m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
	}

	/** An address on this site, or null for anything else, including in-page anchors. */
	private static String resolve(String href) {
		if (href == null || href.isEmpty() || href.startsWith("#") || href.startsWith("javascript:")) return null;
		try {
			URI resolved = URI.create(BASE).resolve(href);
			return "https".equals(resolved.getScheme()) ? resolved.toString() : null;
		} catch (IllegalArgumentException invalid) {
			return null;
		}
	}

	/** {@code img/hud-editor.webp?v=2} becomes {@code hud-editor}: the name of its small PNG copy. */
	private static String previewName(String source) {
		String name = source.substring(source.lastIndexOf('/') + 1);
		int cut = name.indexOf('?');
		if (cut >= 0) name = name.substring(0, cut);
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}

	private static String decode(String text) {
		return text.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
			.replace("&quot;", "\"").replace("&#39;", "'").replace("&middot;", "·").replace("&ndash;", "–");
	}

	// ---- Drawing ------------------------------------------------------------------

	/** Draws the page from y and returns where it ends. */
	static int draw(GuiGraphicsExtractor g, Font font, Theme theme, int x, int w, int y, int viewTop, int viewBottom,
		int mouseX, int mouseY, Sink sink) {
		List<Block> page = blocks;
		if (page == null) {
			String note = failed ? "The website could not be loaded. The buttons below still open it."
				: "Loading the website...";
			for (var part : font.split(Component.literal(note), w)) {
				g.text(font, part, x, y, theme.muted());
				y += 10;
			}
			return y;
		}
		boolean first = true;
		for (Block block : page) {
			switch (block.kind) {
				case KICKER -> {
					if (!first) y += 4;
					g.text(font, Component.literal(block.text.toUpperCase(Locale.ROOT)), x, y, theme.accent2());
					y += 12;
				}
				case H1, H2 -> {
					if (block.kind == Kind.H2 && !first) y += 2;
					for (var part : font.split(Component.literal("§l" + block.text), w)) {
						g.text(font, part, x, y, theme.accent());
						y += 11;
					}
					y += 3;
				}
				case H3 -> {
					for (var part : font.split(Component.literal("§l" + block.text), w)) {
						g.text(font, part, x, y, theme.text());
						y += 10;
					}
					y += 1;
				}
				case TEXT -> {
					for (var part : font.split(Component.literal(block.text), w)) {
						g.text(font, part, x, y, theme.muted());
						y += 10;
					}
					y += 4;
				}
				case ITEM -> {
					g.text(font, Component.literal("•"), x + 2, y, theme.accent());
					for (var part : font.split(Component.literal(block.text), w - 12)) {
						g.text(font, part, x + 10, y, theme.text());
						y += 10;
					}
					y += 2;
				}
				case CAPTION -> {
					for (var part : font.split(Component.literal(block.text), w)) {
						g.text(font, part, x, y, theme.muted());
						y += 10;
					}
					y += 4;
				}
				case BUTTON -> {
					boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15
						&& mouseY >= viewTop && mouseY < viewBottom;
					int fill = block.primary ? theme.accent() : Draw.alpha(theme.surface(), over ? 1f : 0.8f);
					if (block.primary && over) fill = theme.accent2();
					Draw.round(g, x, y, w, 15, 7, fill);
					g.centeredText(font, Component.literal(block.text), x + w / 2, y + 4,
						block.primary ? 0xFF101018 : theme.text());
					sink.add(x, y, w, 15, () -> open(block.link));
					y += 19;
				}
				case NONE -> {
				}
				case PICTURE -> y = picture(g, theme, block.text, x, w, y, viewTop, viewBottom);
			}
			first = false;
		}
		return y;
	}

	private static java.util.function.Consumer<String> go = address -> {
	};

	static void onOpen(java.util.function.Consumer<String> handler) {
		go = handler;
	}

	private static void open(String address) {
		go.accept(address);
	}

	private static int picture(GuiGraphicsExtractor g, Theme theme, String name, int x, int w, int y, int viewTop,
		int viewBottom) {
		boolean logo = name.equals("logo");
		Picture picture = PICTURES.computeIfAbsent(name, k -> new Picture());
		int drawWidth = logo ? 48 : w;
		int drawX = logo ? x + (w - drawWidth) / 2 : x;
		int placeholder = logo ? 48 : drawWidth * 9 / 16;
		boolean near = y + placeholder >= viewTop - 80 && y <= viewBottom + 160;
		if (near && !picture.asked && !picture.broken) request(name, picture);

		if (picture.id == null && picture.bytes != null && !picture.broken) texture(name, picture);
		if (picture.id == null) {
			Draw.round(g, drawX, y, drawWidth, placeholder, 4, Draw.alpha(theme.surface(), 0.5f));
			return y + placeholder + 6;
		}
		int height = Math.max(1, Math.round(drawWidth * (picture.height / (float) picture.width)));
		Draw.round(g, drawX - 1, y - 1, drawWidth + 2, height + 2, 3, Draw.alpha(theme.border(), 0.8f));
		g.blit(RenderPipelines.GUI_TEXTURED, picture.id, drawX, y, 0f, 0f, drawWidth, height,
			picture.width, picture.height, picture.width, picture.height);
		return y + height + 7;
	}

	private static void request(String name, Picture picture) {
		if (!pictureFetching.compareAndSet(false, true)) return;
		picture.asked = true;
		WORKER.execute(() -> {
			try {
				picture.bytes = get(URI.create(BASE + "img/preview/" + name + ".png"), MAX_PICTURE);
			} catch (Exception unavailable) {
				picture.broken = true;
			} finally {
				pictureFetching.set(false);
			}
		});
	}

	/** Makes the texture, on the render thread, from the bytes that came in. */
	private static void texture(String name, Picture picture) {
		try (var in = new java.io.ByteArrayInputStream(picture.bytes)) {
			NativeImage image = NativeImage.read(in);
			picture.width = image.getWidth();
			picture.height = image.getHeight();
			Identifier id = Identifier.fromNamespaceAndPath("sbbs", "site/" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"));
			Textures.register(id, image, true);
			picture.id = id;
		} catch (Exception unreadable) {
			picture.broken = true;
		}
		picture.bytes = null;
	}

	/** Gives the pictures' textures back when the screen closes. */
	static void release() {
		for (Picture picture : PICTURES.values()) {
			if (picture.id != null) Textures.release(picture.id);
			picture.id = null;
			picture.bytes = null;
			picture.asked = false;
			picture.broken = false;
		}
	}
}
