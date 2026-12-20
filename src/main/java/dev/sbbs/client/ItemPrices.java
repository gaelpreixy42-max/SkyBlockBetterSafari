package dev.sbbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import dev.sbbs.SBBS;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * What a SkyBlock item is worth, for the tables that add up a haul.
 *
 * <p>Three sources, asked in this order: the Bazaar (Hypixel's own API) for what it sells, then the
 * lowest-BIN list NotEnoughUpdates uses, and for anything neither knows, the lowest buy-it-now
 * offer of that one item on Coflnet. Only item ids go out, never anything about the player. Nothing
 * is asked until a table that needs a price is open, and each answer is kept for a while.
 */
public final class ItemPrices {

	private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
	private static final URI LOWEST_BIN = URI.create("https://moulberry.codes/lowestbin.json");
	private static final String OFFERS = "https://sky.coflnet.com/api/auctions/tag/";
	private static final long LIST_MILLIS = 300_000;
	private static final long ITEM_MILLIS = 900_000;
	private static final long RETRY_MILLIS = 120_000;
	private static final int MAX_PENDING = 12;
	private static final Pattern ID = Pattern.compile("[A-Z0-9_]{2,64}");

	private record Offer(double price, long at) {
	}

	private static final ExecutorService WORKER = Executors.newFixedThreadPool(2, task -> {
		Thread thread = new Thread(task, "sbbs-item-prices");
		thread.setDaemon(true);
		return thread;
	});
	private static final AtomicBoolean fetching = new AtomicBoolean();
	private static final Map<String, Offer> OFFER_CACHE = new ConcurrentHashMap<>();
	private static final Map<String, Boolean> PENDING = new ConcurrentHashMap<>();

	private static volatile Map<String, Double> bazaar = Map.of();
	private static volatile Map<String, Double> bins = Map.of();
	private static volatile long bazaarAt;
	private static volatile long binsAt;
	private static volatile long retryAt;
	private static HttpClient http;

	private ItemPrices() {
	}

	/** Asks for the two lists again when they have gone stale; cheap to call every frame. */
	public static void ensure() {
		long now = System.currentTimeMillis();
		boolean stale = now - bazaarAt > LIST_MILLIS || now - binsAt > LIST_MILLIS;
		if (!stale || now < retryAt || !fetching.compareAndSet(false, true)) return;
		WORKER.execute(ItemPrices::refresh);
	}

	/** Whether the Bazaar list has arrived, so a table can say "loading" rather than "unknown". */
	public static boolean ready() {
		return bazaarAt > 0;
	}

	/** Coins for one of this item, or 0 when it is not known (yet). */
	public static double price(String id) {
		if (id == null || !ID.matcher(id).matches()) return 0;
		Double sold = bazaar.get(id);
		if (sold != null && sold > 0) return sold;
		Double bin = bins.get(id);
		if (bin != null && bin > 0) return bin;
		Offer cached = OFFER_CACHE.get(id);
		long now = System.currentTimeMillis();
		if (cached != null && now - cached.at < ITEM_MILLIS) return cached.price;
		// Only once the lists are in is an unknown id really unknown; then one request for it.
		if (bazaarAt > 0 && PENDING.size() < MAX_PENDING && PENDING.putIfAbsent(id, true) == null) {
			WORKER.execute(() -> offer(id));
		}
		return cached == null ? 0 : cached.price;
	}

	private static HttpClient client() {
		if (http == null) {
			http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6))
				.followRedirects(HttpClient.Redirect.NORMAL).build();
		}
		return http;
	}

	private static void refresh() {
		boolean failed = false;
		try {
			try (InputStream body = open(BAZAAR, 20)) {
				bazaar = Map.copyOf(parseBazaar(body));
				bazaarAt = System.currentTimeMillis();
			}
		} catch (Exception unavailable) {
			failed = true;
			SBBS.LOGGER.debug("Bazaar list unavailable: {}", unavailable.toString());
		}
		try {
			try (InputStream body = open(LOWEST_BIN, 30)) {
				bins = Map.copyOf(parseFlat(body));
			}
		} catch (Exception unavailable) {
			// The list is not essential: single offers fill the gaps.
			SBBS.LOGGER.debug("Lowest BIN list unavailable: {}", unavailable.toString());
		}
		// Counted as fetched either way, so a list that is down is asked again after a pause.
		binsAt = System.currentTimeMillis();
		if (failed) {
			bazaarAt = Math.max(bazaarAt, 0);
			retryAt = System.currentTimeMillis() + RETRY_MILLIS;
		}
		fetching.set(false);
	}

	private static InputStream open(URI uri, int seconds) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(seconds))
			.header("User-Agent", SBBS.MOD_ID).GET().build();
		HttpResponse<InputStream> response = client().send(request, HttpResponse.BodyHandlers.ofInputStream());
		if (response.statusCode() != 200) {
			response.body().close();
			throw new java.io.IOException("HTTP " + response.statusCode());
		}
		return response.body();
	}

	/** What each Bazaar product can be sold for at once (the highest buy order). */
	private static Map<String, Double> parseBazaar(InputStream body) throws Exception {
		Map<String, Double> found = new HashMap<>();
		try (JsonReader reader = new JsonReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
			reader.beginObject();
			while (reader.hasNext()) {
				if (!reader.nextName().equals("products")) {
					reader.skipValue();
					continue;
				}
				reader.beginObject();
				while (reader.hasNext()) {
					String id = reader.nextName();
					double sell = 0;
					reader.beginObject();
					while (reader.hasNext()) {
						if (!reader.nextName().equals("quick_status")) {
							reader.skipValue();
							continue;
						}
						reader.beginObject();
						while (reader.hasNext()) {
							if (reader.nextName().equals("sellPrice")) sell = reader.nextDouble();
							else reader.skipValue();
						}
						reader.endObject();
					}
					reader.endObject();
					if (sell > 0) found.put(id, sell);
				}
				reader.endObject();
			}
			reader.endObject();
		}
		return found;
	}

	/** A flat object of id to price. */
	private static Map<String, Double> parseFlat(InputStream body) throws Exception {
		Map<String, Double> found = new HashMap<>();
		try (JsonReader reader = new JsonReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
			reader.beginObject();
			while (reader.hasNext()) {
				String id = reader.nextName();
				double price = reader.nextDouble();
				if (price > 0) found.put(id, price);
			}
			reader.endObject();
		}
		return found;
	}

	/** The lowest buy-it-now offer for one item. */
	private static void offer(String id) {
		double best = 0;
		try (InputStream body = open(URI.create(OFFERS + id + "/active/bin"), 8)) {
			JsonArray list = JsonParser.parseReader(new InputStreamReader(body, StandardCharsets.UTF_8)).getAsJsonArray();
			for (JsonElement element : list) {
				var auction = element.getAsJsonObject();
				long count = Math.max(1, auction.get("count").getAsLong());
				double each = auction.get("startingBid").getAsDouble() / count;
				if (each > 0 && (best == 0 || each < best)) best = each;
			}
		} catch (Exception unavailable) {
			SBBS.LOGGER.debug("No offer for {}: {}", id, unavailable.toString());
		} finally {
			OFFER_CACHE.put(id, new Offer(best, System.currentTimeMillis()));
			PENDING.remove(id);
		}
	}
}
