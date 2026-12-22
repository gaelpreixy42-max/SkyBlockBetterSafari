// SkyBlock Better Stats: the mod's own small server.
//
// /ping       how many players are online. The mod posts a random identifier, made
//             once per installation, and its version, every two minutes.
// /leave      the same identifier, when its player leaves: no longer counted.
// /online     (GET) how many are online, nothing else: for the mod's web page.
// /admin      how many are online on each version, for the creator of the mod.
// /auth       proves who a player is without asking anyone: Mojang gives every game a
//             signed key for chat, and the mod signs a line with it. Checked here against
//             Mojang's public keys. Neither the private key nor the account's token ever
//             comes here. (Asking Mojang directly is refused to servers like this one.)
// /armor      what a proven player wears, for the cosmetic they chose to share.
// /armor/get  what some players share, for a proven player.
// /chat       the mod's own chat, over a WebSocket, for proven players who joined it. What
//             is said is kept for a few hours so that whoever arrives can catch up. The
//             creator can give out tags and ban; nobody else can.
//             The same connection carries the party finder, for players who asked for it:
//             parties their leaders list, requests to join them, and the Safari adverts
//             that players of the mod have seen in the chat of their own lobby.
//
// Everything is forgotten after a while: nothing is kept for longer than it is of use.

import { DurableObject } from "cloudflare:workers";

const MINUTE = 60 * 1000;
/**
 * Who leaves says so. This is for who could not (a crash, a lost connection): a beat may
 * be missed before they are no longer counted.
 */
const FORGET_PING = 5 * MINUTE;
/** 1.2.1 sends no version, beats every five minutes and says nothing on leaving. */
const OLD_BEAT_EXTRA = 6 * MINUTE;
/** The mod posts its armor again every five minutes. */
const FORGET_ARMOR = 15 * MINUTE;
const SESSION = 6 * 60 * MINUTE;
/** Ceilings, so made-up requests cannot fill the storage. */
const MOST_PINGS = 50000;
const MOST_ARMOR = 20000;
/** Largest body accepted on each path. */
const LIMITS = { "/admin": 10, "/ping": 200, "/leave": 36, "/auth": 3000, "/armor": 300000, "/armor/get": 600 };

const ID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
/** A player's identifier without its dashes. */
const PLAYER = /^[0-9a-f]{32}$/;
const VERSION = /^[\w.+-]{1,40}$/;
/** The one player /admin answers to: GaelPreixy. A sign-in proves it, not a name. */
const CREATOR = "c2f28a5fe8ea45f2840374606644d190";
/** How far the clock of someone signing in may be off. */
const CLOCK = 5 * MINUTE;

const DAY = 24 * 60 * MINUTE;
/** How often the number online is noted, and for how long: for the dashboard's average and minimum. */
const SAMPLE = 5 * MINUTE;
const SAMPLES_KEPT = 3 * DAY;
/** The hourly totals behind the dashboard's graph are kept from the first day: a few thousand small rows a year. */
/** Ceiling on the installations remembered, so made-up identifiers cannot fill the storage. */
const MOST_UNIQUE = 500000;
const HOUR = 60 * MINUTE;

/** A short fingerprint of an installation's random number: the number itself is not kept for this. */
async function fingerprint(id) {
	const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("sbbs-unique:" + id));
	return Array.from(new Uint8Array(hash).slice(0, 12), (b) => b.toString(16).padStart(2, "0")).join("");
}
/** What is said in the chat is forgotten after this, and only the latest few are kept. */
const FORGET_CHAT = 6 * 60 * MINUTE;
const CHAT_ROWS = 200;
/** What a newcomer is shown of what was said before. */
const CHAT_HISTORY = 40;
const CHAT_LENGTH = 200;
/** Least time between two lines from one player. */
const CHAT_GAP = 1000;
const MOST_CHAT = 800;
/** A Minecraft name, and a tag. */
const NAME = /^\w{3,16}$/;
const TAG = /^[A-Z]{2,8}$/;
/** Names are remembered this long, to give a ban or a tag a player to land on. */
const FORGET_NAMES = 30 * DAY;
/** Nobody else may be called this, whatever their game says. */
const CREATOR_NAME = "gaelpreixy";

/**
 * The creator's pinned line, shown until they change or remove it. Used when none has been
 * set, so it is up from the first deploy without anyone having to be in the game.
 */
const DEFAULT_PIN = "NEW WEBSITE : https://gaelpreixy42-max.github.io/SkyBlockBetterSafari/ (v2 available)";
/** Control characters, the section sign that makes colours, and text direction marks. */
const UNWANTED = /[\u0000-\u001f\u007f-\u009f§​-‏‪-‮⁦-⁩]/g;

/** What a party is for. */
const GOALS = ["any", "full", "macaw", "learn"];
const PARTY_NOTE = 60;
/** A party is forgotten when its leader has not said it is still there for this long. */
const FORGET_PARTY = 10 * MINUTE;
const FORGET_ADVERT = 2 * MINUTE;
const MOST_PARTIES = 300;
const MOST_ADVERTS = 300;
/** Least time between a player's listings of their party, and between their requests. */
const PARTY_GAP = 2000;
const ASK_GAP = 8000;
/** Asking the same leader again. */
const ASK_AGAIN = MINUTE;
/** How many adverts a player may report a minute. */
const REPORTS = 6;
/** What is sent of a list at once. */
const LIST_LIMIT = 100;

/** Text with nothing in it that could colour, move or hide anything. */
const clean = (value, most) => typeof value === "string" ? value.replace(UNWANTED, "").trim().slice(0, most) : "";
const seats = (value) => Number.isInteger(value) && value >= 1 && value <= 3 ? value : null;
/**
 * Mojang's keys for player certificates, as published at
 * https://api.minecraftservices.com/publickeys (playerCertificateKeys). Should Mojang
 * change them, sign-ins fail until these are replaced.
 */
const MOJANG_KEYS = [
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAylB4B6m5lz7jwrcFz6Fd/fnfUhcvlxsTSn5kIK/2aGG1C3kMy4VjhwlxF6BFUSnfxhNswPjh3ZitkBxEAFY25uzkJFRwHwVA9mdwjashXILtR6OqdLXXFVyUPIURLOSWqGNBtb08EN5fMnG8iFLgEJIBMxs9BvF3s3/FhuHyPKiVTZmXY0WY4ZyYqvoKR+XjaTRPPvBsDa4WI2u1zxXMeHlodT3lnCzVvyOYBLXL6CJgByuOxccJ8hnXfF9yY4F0aeL080Jz/3+EBNG8RO4ByhtBf4Ny8NQ6stWsjfeUIvH7bU/4zCYcYOq4WrInXHqS8qruDmIl7P5XXGcabuzQstPf/h2CRAUpP/PlHXcMlvewjmGU6MfDK+lifScNYwjPxRo4nKTGFZf/0aqHCh/EAsQyLKrOIYRE0lDG3bzBh8ogIMLAugsAfBb6M3mqCqKaTMAf/VAjh5FFJnjS+7bE+bZEV0qwax1CEoPPJL1fIQjOS8zj086gjpGRCtSy9+bTPTfTR/SJ+VUB5G2IeCItkNHpJX2ygojFZ9n5Fnj7R9ZnOM+L8nyIjPu3aePvtcrXlyLhH/hvOfIOjPxOlqW+O5QwSFP4OEcyLAUgDdUgyW36Z5mB285uKW/ighzZsOTevVUG2QwDItObIV6i8RCxFbN2oDHyPaO5j1tTaBNyVt8CAwEAAQ==",
	"MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAt4t9NPuu7cktclnaH7eZj0omkLcJHeLz5MKsyJEntHZ0INtuBjSSul3Pp3pBeJN8k3ADdcdBLUN90bcAi7WsQqTx3Ft363q3W7TbM8j2iTEdp/0uVspoRt/DP1tkaWFs/w2WwUv9jbVoBUzfUc4pSTIxRwdjmqjZQfvjwKNDbOx3IhP2H0WXodbISejPi1wBZqNW4m1rnZAXp/EpUguxA8mobCa4vUCBkyFDyXdl69/wUSJHyCPmgcMJ364OlAhIqtwVPShBZObvrK/f0BYk6ShJD3N7TFDatSYsIIdcTKRknaIm91s+EsMrdB9U4Yw+ZJ/pyCB4S3vk8zfDCnb0DWIxYH3/EMzaxl77djmTmMzi/JDITup5z3jfWtRZmrAhU2/+W5IO5hEpo3/bCS9PXIY5xb41Lmp2ZO8dXKtyD66Chchy0W129n8vPl2GIruOdrxsjZAHnneyAb9jm0uaGaphwnEnuecX/qgHY6ZMtayvLLsPst8PO6R1vufMy8WqjK+j7LnC1krL7CPDg0NEhyQTmw5l+NCNjSlvB1juM9V4PARg0bYCOkGXm7ydRCjSSH8CJXZpwnd5cBB5WKAX3KPzutRgMi/LFwNSMZzFuUyXaYOZPpD259yqph1LmGqegEdDriACVU+dVEONFMm8eIuBofe7ljmsAFKW9BINwK0CAwEAAQ==",
];

const text = (body, status) => new Response(body, { status });

const bytes = (base64) => Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));

async function signed(key, hash, signature, data) {
	const algorithm = { name: "RSASSA-PKCS1-v1_5", hash };
	const imported = await crypto.subtle.importKey("spki", bytes(key), algorithm, false, ["verify"]);
	return crypto.subtle.verify(algorithm, imported, bytes(signature), data);
}

/** What Mojang signs: the player, when the key stops being valid, and the key. */
function certificate(player, expiresAt, key) {
	const encoded = bytes(key);
	const data = new Uint8Array(24 + encoded.length);
	const view = new DataView(data.buffer);
	view.setBigUint64(0, BigInt("0x" + player.slice(0, 16)));
	view.setBigUint64(8, BigInt("0x" + player.slice(16)));
	view.setBigUint64(16, BigInt(expiresAt));
	data.set(encoded, 24);
	return data;
}

async function proven({ player, expiresAt, key, keySignature, time, proof }, now) {
	if (!PLAYER.test(player) || !Number.isSafeInteger(expiresAt) || expiresAt < now
		|| !Number.isSafeInteger(time) || Math.abs(now - time) > CLOCK) return false;
	// The line is signed first: it is cheap to refuse, and shows the key is held.
	const line = new TextEncoder().encode(`SBBS sign-in\n${player}\n${time}`);
	if (!await signed(key, "SHA-256", proof, line)) return false;
	const data = certificate(player, expiresAt, key);
	for (const mojang of MOJANG_KEYS) {
		if (await signed(mojang, "SHA-1", keySignature, data)) return true;
	}
	return false;
}

function parse(body) {
	try {
		return JSON.parse(body);
	} catch {
		return null;
	}
}

/** Whether {@code value} is a string and fits. {@code RegExp.test} would take undefined for text. */
const fits = (pattern, value) => typeof value === "string" && pattern.test(value);

export class Counter extends DurableObject {
	// Kept in the object's own database: its memory is dropped whenever nobody has
	// asked anything for a minute or two, which would lose everyone between two beats.
	constructor(ctx, env) {
		super(ctx, env);
		this.sql = ctx.storage.sql;
		this.sql.exec("DROP TABLE IF EXISTS pings");
		this.sql.exec("CREATE TABLE IF NOT EXISTS presence (id TEXT PRIMARY KEY, version TEXT, seen INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS logins (token TEXT PRIMARY KEY, uuid TEXT, expires INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS outfits (uuid TEXT PRIMARY KEY, data TEXT, seen INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS chat (id INTEGER PRIMARY KEY, uuid TEXT, name TEXT, tag TEXT, text TEXT, time INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS names (uuid TEXT PRIMARY KEY, name TEXT, at INTEGER, ok INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS tags (uuid TEXT PRIMARY KEY, tag TEXT)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS bans (uuid TEXT PRIMARY KEY, name TEXT)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS parties (uuid TEXT PRIMARY KEY, name TEXT, goal TEXT, note TEXT, open INTEGER, seen INTEGER)");
		this.sql.exec("CREATE TABLE IF NOT EXISTS adverts (name TEXT PRIMARY KEY, shown TEXT, open INTEGER, seen INTEGER)");
		// One row, k = 1, once the creator has pinned or unpinned something. An empty text is "unpinned".
		this.sql.exec("CREATE TABLE IF NOT EXISTS pin (k INTEGER PRIMARY KEY, text TEXT, time INTEGER)");
		// Only numbers: how many were online every few minutes (kept three days), and the most there ever were at once.
		this.sql.exec("CREATE TABLE IF NOT EXISTS online_log (at INTEGER PRIMARY KEY, n INTEGER)");
		// Per hour: the sum and number of the counts noted, and the highest. Numbers only.
		this.sql.exec("CREATE TABLE IF NOT EXISTS online_hours (at INTEGER PRIMARY KEY, total INTEGER, notes INTEGER, top INTEGER)");
		if (this.rows("SELECT COUNT(*) AS n FROM online_hours")[0].n === 0) {
			// The three days already noted are carried over, so the graph does not start empty.
			this.sql.exec("INSERT INTO online_hours SELECT at - at % 3600000, SUM(n), COUNT(*), MAX(n) FROM online_log GROUP BY at - at % 3600000");
		}
		this.sql.exec("CREATE TABLE IF NOT EXISTS record (k INTEGER PRIMARY KEY, n INTEGER, at INTEGER)");
		// Each installation that has been seen, as a fingerprint and when: for counting how many different ones there are.
		this.sql.exec("CREATE TABLE IF NOT EXISTS uniques (h TEXT PRIMARY KEY, first INTEGER, last INTEGER)");
		this.uniqueCount = this.rows("SELECT COUNT(*) AS n FROM uniques")[0].n;
		const [best] = this.rows("SELECT n, at FROM record WHERE k = 1");
		this.peak = best?.n ?? 0;
		this.peakAt = best?.at ?? 0;
		/** Who asked whom to join, lately. Lost when the object sleeps, which only lets someone ask again. */
		this.asks = new Map();
		this.sweptAt = 0;
		// A "ping" from a connection is answered without waking this object, which keeps
		// an idle connection open for nothing.
		ctx.setWebSocketAutoResponse?.(new WebSocketRequestResponsePair("ping", "pong"));
	}

	rows(query, ...values) {
		return this.sql.exec(query, ...values).toArray();
	}

	sweep(now) {
		if (now - this.sweptAt < MINUTE) return;
		this.sweptAt = now;
		this.sql.exec("DELETE FROM presence WHERE seen < ?", now - FORGET_PING);
		this.sql.exec("DELETE FROM outfits WHERE seen < ?", now - FORGET_ARMOR);
		this.sql.exec("DELETE FROM logins WHERE expires < ?", now);
		this.sql.exec("DELETE FROM chat WHERE time < ?", now - FORGET_CHAT);
		this.sql.exec("DELETE FROM names WHERE at < ?", now - FORGET_NAMES);
		this.sql.exec("DELETE FROM parties WHERE seen < ?", now - FORGET_PARTY);
		this.sql.exec("DELETE FROM adverts WHERE seen < ?", now - FORGET_ADVERT);
		if (this.asks.size > 2000) this.asks.clear();
		this.note(now, this.rows("SELECT COUNT(*) AS n FROM presence WHERE seen >= ?", now - FORGET_PING)[0].n);
	}

	/** Writes down how many are online now, and the all-time most at once. */
	note(now, count) {
		if (count > this.peak) {
			this.peak = count;
			this.peakAt = now;
			this.sql.exec("INSERT OR REPLACE INTO record (k, n, at) VALUES (1, ?, ?)", count, now);
		}
		const slot = Math.floor(now / SAMPLE) * SAMPLE;
		this.tally(slot, count);
		const [last] = this.rows("SELECT MAX(at) AS at FROM online_log");
		// Nobody asks while nobody is online, so a long silence between two notes was a time with no one.
		if (last?.at != null && slot - last.at > 2 * SAMPLE) {
			this.sql.exec("INSERT OR REPLACE INTO online_log (at, n) VALUES (?, 0)", last.at + SAMPLE);
			this.tally(last.at + SAMPLE, 0);
			if (slot - SAMPLE > last.at + SAMPLE) {
				this.sql.exec("INSERT OR REPLACE INTO online_log (at, n) VALUES (?, 0)", slot - SAMPLE);
				this.tally(slot - SAMPLE, 0);
			}
		}
		this.sql.exec("INSERT OR REPLACE INTO online_log (at, n) VALUES (?, ?)", slot, count);
		this.sql.exec("DELETE FROM online_log WHERE at < ?", now - SAMPLES_KEPT);
	}

	tally(at, count) {
		this.sql.exec("INSERT INTO online_hours (at, total, notes, top) VALUES (?, ?, 1, ?) "
			+ "ON CONFLICT(at) DO UPDATE SET total = total + ?, notes = notes + 1, top = MAX(top, ?)",
			at - at % HOUR, count, count, count, count);
	}

	async fetch(request) {
		const path = new URL(request.url).pathname;
		if (path === "/chat") return this.join(request, Date.now());
		if (path === "/online") {
			const now = Date.now();
			this.sweep(now);
			return Response.json({ online: this.rows("SELECT COUNT(*) AS n FROM presence WHERE seen >= ?", now - FORGET_PING)[0].n });
		}
		if (path === "/dashboard") {
			if (request.method !== "POST") return this.dashboard(Date.now());
			return this.moderate(parse((await request.text()).slice(0, 300)));
		}
		const body = (await request.text()).trim();
		if (body.length > LIMITS[path]) return text("Too long", 413);
		const now = Date.now();
		this.sweep(now);

		// Counting is open to all, and says nothing of who is counted.
		if (path === "/ping") return this.ping(body, now);
		if (path === "/leave") return this.leave(body);
		if (path === "/auth") return this.auth(parse(body), now);

		const token = (request.headers.get("authorization") ?? "").replace(/^Bearer /, "");
		const [session] = this.rows("SELECT uuid FROM logins WHERE token = ? AND expires >= ?", token, now);
		if (!session) return text("Not signed in", 401);
		if (path === "/admin") return this.admin(session, now);
		return path === "/armor" ? this.wear(session, body, now) : this.look(parse(body), now);
	}

	/** The body is the identifier alone (1.2.1), or it and the mod's version. */
	async ping(body, now) {
		const said = body.startsWith("{") ? parse(body) : { id: body };
		const id = said?.id;
		if (!ID.test(id)) return text("Bad request", 400);
		const version = VERSION.test(said.version) ? said.version : null;
		const since = now - FORGET_PING;
		const count = () => this.rows("SELECT COUNT(*) AS n FROM presence WHERE seen >= ?", since)[0].n;
		const known = this.rows("SELECT id FROM presence WHERE id = ?", id).length > 0;
		if (known || count() < MOST_PINGS) {
			this.sql.exec("INSERT OR REPLACE INTO presence (id, version, seen) VALUES (?, ?, ?)",
				id, version, version ? now : now + OLD_BEAT_EXTRA);
		}
		const online = count();
		if (online > this.peak) this.note(now, online);
		await this.remember(id, now);
		return Response.json({ online });
	}

	/** Counts an installation once, however often it comes back. */
	async remember(id, now) {
		const h = await fingerprint(id);
		const [row] = this.rows("SELECT last FROM uniques WHERE h = ?", h);
		if (row) {
			if (now - row.last > HOUR) this.sql.exec("UPDATE uniques SET last = ? WHERE h = ?", now, h);
		} else if (this.uniqueCount < MOST_UNIQUE) {
			this.sql.exec("INSERT OR IGNORE INTO uniques (h, first, last) VALUES (?, ?, ?)", h, now, now);
			this.uniqueCount++;
		}
	}

	/** Only whoever holds an identifier can remove it: they are never given out. */
	leave(id) {
		if (!ID.test(id)) return text("Bad request", 400);
		this.sql.exec("DELETE FROM presence WHERE id = ?", id);
		return Response.json({});
	}

	/** The creator's moderation from the dashboard: ban or let back in by name, delete a line. */
	moderate(said) {
		if (said?.act === "delete") {
			if (!Number.isSafeInteger(said.id)) return text("Bad request", 400);
			this.sql.exec("DELETE FROM chat WHERE id = ?", said.id);
			return Response.json({ ok: true });
		}
		if (said?.act !== "ban" && said?.act !== "unban") return text("Bad request", 400);
		const [who] = this.rows("SELECT uuid, name FROM names WHERE lower(name) = lower(?) ORDER BY at DESC LIMIT 1",
			fits(NAME, said.name) ? said.name : "");
		if (!who || who.uuid === CREATOR) return text("No such player", 404);
		if (said.act === "ban") {
			this.sql.exec("INSERT OR REPLACE INTO bans (uuid, name) VALUES (?, ?)", who.uuid, who.name);
			for (const other of this.open()) {
				if (other.deserializeAttachment()?.uuid === who.uuid) other.close(4003, "Banned");
			}
		} else {
			this.sql.exec("DELETE FROM bans WHERE uuid = ?", who.uuid);
		}
		return Response.json({ ok: true });
	}

	/** What the creator's dashboard shows. The Worker has checked the key before asking. */
	dashboard(now) {
		const online = this.rows("SELECT COUNT(*) AS n FROM presence WHERE seen >= ?", now - FORGET_PING)[0].n;
		const versions = this.rows(
			"SELECT version, COUNT(*) AS count FROM presence WHERE seen >= ? GROUP BY version ORDER BY version DESC LIMIT 100",
			now - FORGET_PING);
		const inChat = this.open().map((socket) => {
			const me = socket.deserializeAttachment();
			return me ? { name: me.name, tag: this.tagOf(me.uuid), finder: me.pf === true } : null;
		}).filter(Boolean);
		const chat = this.rows("SELECT id, name, tag, text, time FROM chat ORDER BY id DESC LIMIT 200").reverse();
		const parties = this.rows("SELECT name, goal, note, open AS seats, seen FROM parties WHERE seen >= ? ORDER BY seen DESC",
			now - FORGET_PARTY);
		const adverts = this.rows("SELECT name, open AS seats, seen FROM adverts WHERE seen >= ? ORDER BY seen DESC",
			now - FORGET_ADVERT);
		const tags = this.rows("SELECT names.name AS name, tags.tag AS tag FROM tags LEFT JOIN names ON names.uuid = tags.uuid");
		const bans = this.rows("SELECT name FROM bans");
		const [spread] = this.rows("SELECT AVG(n) AS avg, MIN(n) AS min, COUNT(*) AS samples FROM online_log WHERE at >= ?", now - SAMPLES_KEPT);
		const stats = {
			peak: Math.max(this.peak, online), peakAt: this.peakAt,
			avg3d: spread.samples ? Math.round(spread.avg * 10) / 10 : null,
			min3d: spread.samples ? Math.min(spread.min, online) : null,
			samples: spread.samples,
		};
		const [seen] = this.rows("SELECT COUNT(*) AS total, COALESCE(SUM(last >= ?), 0) AS recent, COALESCE(SUM(first >= ?), 0) AS fresh, COALESCE(MIN(first), 0) AS since FROM uniques",
			now - SAMPLES_KEPT, now - SAMPLES_KEPT);
		stats.unique = seen.total;
		stats.unique3d = seen.recent;
		stats.new3d = seen.fresh;
		stats.uniqueSince = seen.since;
		// One point per day: the most online at once, and the average.
		const history = this.rows("SELECT at - at % ? AS at, MAX(top) AS peak, ROUND(1.0 * SUM(total) / SUM(notes), 1) AS avg "
			+ "FROM online_hours GROUP BY at - at % ? ORDER BY at", DAY, DAY);
		return Response.json({ now, online, stats, history, versions, inChat, chat, parties, adverts, tags, bans });
	}

	admin(session, now) {
		if (session.uuid !== CREATOR) return text("Not for you", 403);
		const versions = this.rows(
			"SELECT version, COUNT(*) AS count FROM presence WHERE seen >= ? GROUP BY version ORDER BY version DESC LIMIT 100",
			now - FORGET_PING);
		return Response.json({ versions });
	}

	async auth(asked, now) {
		let ok = false;
		try {
			ok = await proven(asked ?? {}, now);
		} catch {
			// Not base64, or not a key.
		}
		if (!ok) return text("Not proven", 403);

		const token = crypto.randomUUID();
		this.sql.exec("DELETE FROM logins WHERE uuid = ?", asked.player);
		this.sql.exec("INSERT INTO logins (token, uuid, expires) VALUES (?, ?, ?)",
			token, asked.player, now + SESSION);
		return Response.json({ token });
	}

	/** An empty body takes the armor back. */
	wear(session, body, now) {
		if (body === "") {
			this.sql.exec("DELETE FROM outfits WHERE uuid = ?", session.uuid);
			return Response.json({});
		}
		const armor = parse(body);
		if (!Array.isArray(armor?.slots) || armor.slots.length !== 4) return text("Bad request", 400);
		const [{ n }] = this.rows("SELECT COUNT(*) AS n FROM outfits WHERE uuid != ?", session.uuid);
		if (n >= MOST_ARMOR) return text("Full", 503);
		this.sql.exec("INSERT OR REPLACE INTO outfits (uuid, data, seen) VALUES (?, ?, ?)",
			session.uuid, body, now);
		return Response.json({});
	}

	look(asked, now) {
		const wanted = asked?.players;
		if (!Array.isArray(wanted) || wanted.length > 8 || !wanted.every((player) => PLAYER.test(player))) {
			return text("Bad request", 400);
		}
		const players = wanted.flatMap((player) =>
			this.rows("SELECT uuid, data FROM outfits WHERE uuid = ? AND seen >= ?", player, now - FORGET_ARMOR)
				.map((row) => ({ uuid: row.uuid, armor: JSON.parse(row.data) })));
		return Response.json({ players });
	}

	// --- The chat ---------------------------------------------------------------------

	/** Connections that are open. */
	open() {
		return this.ctx.getWebSockets().filter((socket) => socket.readyState === 1);
	}

	tell(sockets, message) {
		const data = JSON.stringify(message);
		for (const socket of sockets) {
			try {
				socket.send(data);
			} catch {
				// Gone already: its close is handled when it arrives.
			}
		}
	}

	tagOf(uuid) {
		if (uuid === CREATOR) return "OWNER";
		return this.rows("SELECT tag FROM tags WHERE uuid = ?", uuid)[0]?.tag ?? "USER";
	}

	/** The pinned line, or an empty string when there is none. */
	pinned() {
		const [row] = this.rows("SELECT text FROM pin WHERE k = 1");
		return row ? row.text : DEFAULT_PIN;
	}

	/**
	 * The pinned line as a chat line of the creator's, flagged {@code pin}.
	 *
	 * <p>Versions that know nothing of pins show it as an ordinary line from the owner, which is
	 * how they see it at all; newer ones take the flag and keep it at the top instead.
	 */
	pinLine(now) {
		const text = this.pinned();
		if (!text) return null;
		const [{ latest }] = this.rows("SELECT COALESCE(MAX(id), 0) AS latest FROM chat");
		return { id: Math.max(now, latest + 1), uuid: CREATOR, name: "GaelPreixy", tag: "OWNER", text, time: now, pin: true };
	}

	/** The creator pins a line, or takes it down. Everyone in the chat is told. */
	setPin(socket, said, now) {
		const text = said.t === "pin" ? clean(said.text, CHAT_LENGTH) : "";
		if (said.t === "pin" && !text) return this.tell([socket], { t: "notice", text: "Say what to pin: /sbbs pin <text>." });
		this.sql.exec("INSERT OR REPLACE INTO pin (k, text, time) VALUES (1, ?, ?)", text, now);
		const line = this.pinLine(now);
		this.tell(this.open(), line ? { t: "msg", ...line } : { t: "pin", text: "" });
		this.tell([socket], { t: "notice", text: text ? "Pinned." : "Unpinned." });
	}

	/** Says how many are in the chat to everyone in it. */
	headcount() {
		const sockets = this.open();
		this.tell(sockets, { t: "online", n: sockets.length });
	}

	/**
	 * What to call a player: what Mojang says, and failing that what their game says, unless
	 * that is a name someone else has been seen under or the creator's.
	 */
	async nameOf(uuid, reported, now) {
		const [known] = this.rows("SELECT name, at, ok FROM names WHERE uuid = ?", uuid);
		if (known && now - known.at < (known.ok ? DAY : 5 * MINUTE)) return known.name;

		let found = null;
		try {
			const answer = await fetch(`https://api.minecraftservices.com/minecraft/profile/lookup/${uuid}`,
				{ signal: AbortSignal.timeout(3000) });
			const said = answer.ok ? (await answer.json()).name : null;
			if (fits(NAME, said)) found = said;
		} catch {
			// Mojang is not answering us: the name given is all there is.
		}
		const name = found ?? (known?.ok ? known.name : null) ?? (fits(NAME, reported) ? reported : null);
		if (!name) return null;
		if (uuid !== CREATOR && name.toLowerCase() === CREATOR_NAME) return null;
		if (!found && this.rows("SELECT uuid FROM names WHERE lower(name) = lower(?) AND uuid != ? AND ok = 1",
			name, uuid).length > 0) return null;
		this.sql.exec("INSERT OR REPLACE INTO names (uuid, name, at, ok) VALUES (?, ?, ?, ?)",
			uuid, name, now, found ? 1 : 0);
		return name;
	}

	/** A proven player asks to be let into the chat. */
	async join(request, now) {
		if (request.method !== "GET" || request.headers.get("upgrade") !== "websocket") {
			return text("Expected a WebSocket", 426);
		}
		this.sweep(now);
		const token = (request.headers.get("authorization") ?? "").replace(/^Bearer /, "");
		const [session] = this.rows("SELECT uuid FROM logins WHERE token = ? AND expires >= ?", token, now);
		if (!session) return text("Not signed in", 401);
		if (this.rows("SELECT uuid FROM bans WHERE uuid = ?", session.uuid).length > 0) return text("Banned", 403);
		const name = await this.nameOf(session.uuid, request.headers.get("x-sbbs-name"), now);
		if (!name) return text("Name not accepted", 403);

		const sockets = this.open();
		if (sockets.length >= MOST_CHAT) return text("Full", 503);
		// One connection each: a second one replaces the first.
		for (const old of sockets) {
			if (old.deserializeAttachment()?.uuid === session.uuid) old.close(4000, "Opened elsewhere");
		}

		const { 0: client, 1: server } = new WebSocketPair();
		this.ctx.acceptWebSocket(server);
		server.serializeAttachment({ uuid: session.uuid, name, last: 0 });
		const history = this.rows("SELECT id, uuid, name, tag, text, time FROM chat ORDER BY id DESC LIMIT ?",
			CHAT_HISTORY).reverse();
		// Last, so that it is the newest line of the history: what a version without pins shows.
		const pin = this.pinLine(now);
		if (pin) history.push(pin);
		server.send(JSON.stringify({ t: "hello", uuid: session.uuid, name, tag: this.tagOf(session.uuid), history }));
		this.headcount();
		return new Response(null, { status: 101, webSocket: client });
	}

	async webSocketMessage(socket, message) {
		if (typeof message !== "string" || message.length > 600) return;
		const said = parse(message);
		const me = socket.deserializeAttachment();
		if (!said || !me) return;
		const now = Date.now();
		this.sweep(now);

		if (this.rows("SELECT uuid FROM bans WHERE uuid = ?", me.uuid).length > 0) {
			socket.close(4003, "Banned");
			return;
		}
		if (said.t === "msg") this.say(socket, me, said.text, now);
		else if (me.uuid === CREATOR && ["tag", "ban", "unban"].includes(said.t)) this.rule(socket, said);
		else if (me.uuid === CREATOR && ["pin", "unpin"].includes(said.t)) this.setPin(socket, said, now);
		else if (["pf", "pget", "plist", "punlist", "ask", "advert", "claim"].includes(said.t)) this.finder(socket, me, said, now);
	}

	// --- The party finder ---------------------------------------------------------------

	/** What the finder shows: listed parties and recent adverts, newest first. */
	lists(now) {
		const parties = this.rows(
			"SELECT uuid, name, goal, note, open AS seats, seen FROM parties WHERE seen >= ? ORDER BY seen DESC LIMIT ?",
			now - FORGET_PARTY, LIST_LIMIT).map((row) => ({ ...row, age: now - row.seen, seen: undefined }));
		const adverts = this.rows(
			"SELECT name, shown AS goal, open AS seats, seen FROM adverts WHERE seen >= ? ORDER BY seen DESC LIMIT ?",
			now - FORGET_ADVERT, LIST_LIMIT).map((row) => ({ ...row, age: now - row.seen, seen: undefined }));
		return { t: "parties", parties, adverts };
	}

	finder(socket, me, said, now) {
		const notice = (words) => this.tell([socket], { t: "notice", text: words });

		if (said.t === "pf" || said.t === "pget") {
			if (said.t === "pf") {
				me.pf = said.on === true;
				socket.serializeAttachment(me);
				if (!me.pf) return;
			}
			if (now - (me.lastGet ?? 0) < 1000) return;
			me.lastGet = now;
			socket.serializeAttachment(me);
			this.tell([socket], this.lists(now));
			return;
		}

		if (said.t === "plist") {
			const seatsFree = seats(said.seats);
			if (seatsFree === null) return;
			if (now - (me.lastParty ?? 0) < PARTY_GAP) return;
			me.lastParty = now;
			socket.serializeAttachment(me);
			const goal = GOALS.includes(said.goal) ? said.goal : "any";
			const note = clean(said.note, PARTY_NOTE);
			const [{ n }] = this.rows("SELECT COUNT(*) AS n FROM parties");
			if (n >= MOST_PARTIES && this.rows("SELECT uuid FROM parties WHERE uuid = ?", me.uuid).length === 0) {
				return notice("The party list is full for now.");
			}
			this.sql.exec("INSERT OR REPLACE INTO parties (uuid, name, goal, note, open, seen) VALUES (?, ?, ?, ?, ?, ?)",
				me.uuid, me.name, goal, note, seatsFree, now);
			this.tell(this.open().filter((s) => s.deserializeAttachment()?.pf), this.lists(now));
			return;
		}

		if (said.t === "punlist") {
			this.sql.exec("DELETE FROM parties WHERE uuid = ?", me.uuid);
			this.tell(this.open().filter((s) => s.deserializeAttachment()?.pf), this.lists(now));
			return;
		}

		if (said.t === "ask") {
			if (typeof said.uuid !== "string" || !/^[0-9a-f]{32}$/.test(said.uuid) || said.uuid === me.uuid) return;
			if (now - (me.lastAsk ?? 0) < ASK_GAP) return notice("Wait a few seconds before asking again.");
			const key = me.uuid + said.uuid;
			if (now - (this.asks.get(key) ?? 0) < ASK_AGAIN) return notice("You asked them a moment ago.");
			const [party] = this.rows("SELECT uuid FROM parties WHERE uuid = ? AND seen >= ?", said.uuid, now - FORGET_PARTY);
			if (!party) return notice("That party is gone.");
			const leader = this.open().find((s) => s.deserializeAttachment()?.uuid === said.uuid);
			if (!leader) return notice("Its leader is not online.");
			me.lastAsk = now;
			socket.serializeAttachment(me);
			this.asks.set(key, now);
			this.tell([leader], { t: "asked", name: me.name });
			notice("Asked. If they want you, they invite you in the game.");
			return;
		}

		if (said.t === "claim") {
			// Someone is on it: the advert is taken off the list for everybody.
			const name = typeof said.name === "string" && fits(NAME, said.name) ? said.name : null;
			if (!name || now - (me.lastClaim ?? 0) < 1000) return;
			me.lastClaim = now;
			socket.serializeAttachment(me);
			this.sql.exec("DELETE FROM adverts WHERE name = ? COLLATE NOCASE", name);
			this.tell(this.open().filter((s) => s.deserializeAttachment()?.pf), this.lists(now));
			return;
		}

		if (said.t === "advert") {
			const name = typeof said.name === "string" && fits(/^\w{3,16}$/, said.name) ? said.name : null;
			const seatsFree = seats(said.seats);
			if (!name || seatsFree === null) return;
			me.reports = (me.reports ?? []).filter((at) => now - at < MINUTE);
			if (me.reports.length >= REPORTS) return;
			me.reports.push(now);
			socket.serializeAttachment(me);
			const [old] = this.rows("SELECT open, seen FROM adverts WHERE name = ? COLLATE NOCASE", name);
			if (old && old.open === seatsFree && now - old.seen < 60_000) return;
			const [{ n }] = this.rows("SELECT COUNT(*) AS n FROM adverts");
			if (n >= MOST_ADVERTS && !old) return;
			this.sql.exec("DELETE FROM adverts WHERE name = ? COLLATE NOCASE", name);
			const goal = GOALS.includes(said.goal) ? said.goal : "any";
			this.sql.exec("INSERT INTO adverts (name, shown, open, seen) VALUES (?, ?, ?, ?)", name, goal, seatsFree, now);
			this.tell(this.open().filter((s) => {
				const other = s.deserializeAttachment();
				return other?.pf && other.uuid !== me.uuid;
			}), { t: "advert", name, seats: seatsFree, goal });
		}
	}

	say(socket, me, line, now) {
		const text = typeof line === "string" ? line.replace(UNWANTED, "").trim().slice(0, CHAT_LENGTH) : "";
		if (!text) return;
		if (now - me.last < CHAT_GAP) {
			this.tell([socket], { t: "slow" });
			return;
		}
		me.last = now;
		socket.serializeAttachment(me);

		const tag = this.tagOf(me.uuid);
		// Time-like and always rising, so that a newcomer's history never repeats what they have.
		const [{ latest }] = this.rows("SELECT COALESCE(MAX(id), 0) AS latest FROM chat");
		const id = Math.max(now, latest + 1);
		this.sql.exec("INSERT INTO chat (id, uuid, name, tag, text, time) VALUES (?, ?, ?, ?, ?, ?)",
			id, me.uuid, me.name, tag, text, now);
		this.sql.exec("DELETE FROM chat WHERE id NOT IN (SELECT id FROM chat ORDER BY id DESC LIMIT ?)", CHAT_ROWS);
		this.tell(this.open(), { t: "msg", id, uuid: me.uuid, name: me.name, tag, text, time: now });
	}

	/** The creator's own commands: tags, bans. They name a player as the chat knows them. */
	rule(socket, said) {
		const notice = (words) => this.tell([socket], { t: "notice", text: words });
		const wanted = fits(NAME, said.name) ? said.name : "";
		const [who] = this.rows("SELECT uuid, name FROM names WHERE lower(name) = lower(?) ORDER BY at DESC LIMIT 1", wanted);
		if (!who) return notice("No player of that name has been in the chat.");
		if (who.uuid === CREATOR) return notice("That is you.");

		if (said.t === "tag") {
			if (said.tag === "USER") {
				this.sql.exec("DELETE FROM tags WHERE uuid = ?", who.uuid);
			} else if (fits(TAG, said.tag) && said.tag !== "OWNER") {
				this.sql.exec("INSERT OR REPLACE INTO tags (uuid, tag) VALUES (?, ?)", who.uuid, said.tag);
			} else {
				return notice("A tag is two to eight capital letters, and not OWNER.");
			}
			return notice(`${who.name} is now ${said.tag}.`);
		}
		if (said.t === "ban") {
			this.sql.exec("INSERT OR REPLACE INTO bans (uuid, name) VALUES (?, ?)", who.uuid, who.name);
			for (const other of this.open()) {
				if (other.deserializeAttachment()?.uuid === who.uuid) other.close(4003, "Banned");
			}
			return notice(`${who.name} is banned from the chat.`);
		}
		this.sql.exec("DELETE FROM bans WHERE uuid = ?", who.uuid);
		return notice(`${who.name} is let back in.`);
	}

	webSocketClose(socket, code) {
		try {
			// 1005 and 1006 are for reading, not for sending.
			socket.close(code >= 1000 && code <= 4999 && code !== 1005 && code !== 1006 ? code : 1000, "Bye");
		} catch {
			// Closed already.
		}
		this.unlist(socket);
		this.headcount();
	}

	webSocketError(socket) {
		this.unlist(socket);
		this.headcount();
	}

	/** A party goes when its leader's connection does, unless they have another open. */
	unlist(socket) {
		const uuid = socket.deserializeAttachment()?.uuid;
		if (!uuid) return;
		if (this.open().some((other) => other !== socket && other.deserializeAttachment()?.uuid === uuid)) return;
		this.sql.exec("DELETE FROM parties WHERE uuid = ?", uuid);
	}
}

/** Compares two strings without stopping at the first difference. */
async function same(a, b) {
	const digest = async (value) => new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value)));
	const [x, y] = [await digest(a), await digest(b)];
	let diff = 0;
	for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
	return diff === 0;
}

const ALLOW = {
	"access-control-allow-origin": "*",
	"access-control-allow-headers": "authorization",
	"access-control-allow-methods": "GET, POST, OPTIONS",
	"cache-control": "no-store",
};

export default {
	async fetch(request, env) {
		const path = new URL(request.url).pathname;
		if (path === "/dashboard") {
			// For the creator's own page: a secret set with `wrangler secret put DASHBOARD_KEY`.
			// Without that secret there is no dashboard at all.
			if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: ALLOW });
			const key = (request.headers.get("authorization") ?? "").replace(/^Bearer /, "");
			if (!["GET", "POST"].includes(request.method) || typeof env.DASHBOARD_KEY !== "string" || env.DASHBOARD_KEY.length < 24
				|| !(await same(key, env.DASHBOARD_KEY))) {
				return new Response("Not found", { status: 404, headers: ALLOW });
			}
			if (request.method === "POST" && Number(request.headers.get("content-length") ?? 0) > 300) {
				return new Response("Too long", { status: 413, headers: ALLOW });
			}
			const answer = await env.COUNTER.get(env.COUNTER.idFromName("all")).fetch(request);
			return new Response(answer.body, { status: answer.status, headers: { ...ALLOW, "content-type": "application/json" } });
		}
		if (path === "/chat") return env.COUNTER.get(env.COUNTER.idFromName("all")).fetch(request);
		if (path === "/online") {
			// Only a number, readable from any page; a few seconds old at most.
			if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: ALLOW });
			if (request.method !== "GET") return text("Not found", 404);
			const answer = await env.COUNTER.get(env.COUNTER.idFromName("all")).fetch(request);
			return new Response(answer.body, { status: answer.status, headers: { ...ALLOW, "cache-control": "public, max-age=15", "content-type": "application/json" } });
		}
		if (request.method !== "POST" || !Object.hasOwn(LIMITS, path)) return text("Not found", 404);
		const length = Number(request.headers.get("content-length") ?? 0);
		if (length > LIMITS[path]) return text("Too long", 413);
		return env.COUNTER.get(env.COUNTER.idFromName("all")).fetch(request);
	},
};
