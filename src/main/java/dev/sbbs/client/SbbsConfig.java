package dev.sbbs.client;

import com.google.gson.annotations.Expose;
import io.github.notenoughupdates.moulconfig.ChromaColour;
import io.github.notenoughupdates.moulconfig.Config;
import io.github.notenoughupdates.moulconfig.annotations.Category;
import io.github.notenoughupdates.moulconfig.annotations.ConfigAccordionId;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorAccordion;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorColour;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorButton;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorDropdown;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;
import io.github.notenoughupdates.moulconfig.common.text.StructuredText;

/**
 * Settings, laid out for MoulConfig — the same config GUI SkyHanni uses.
 *
 * <p>Fields are public and annotated; MoulConfig builds the screen from them and maps
 * them to {@code config/sbbs.json}. See {@link ConfigManager} for the instance
 * and for when the file gets written.
 *
 * <p><strong>Every field that should survive a restart needs {@code @Expose.}</strong>
 * MoulConfig serialises with Gson's {@code excludeFieldsWithoutExposeAnnotation}, so an
 * unannotated field is silently never written and never read — which is what SkyHanni's
 * {@code @Expose} on every config field is for. Values are keyed by field name, so
 * renaming a field resets it unless something migrates the old key across.
 */
public class SbbsConfig extends Config {

	/** Where an announcement goes. */
	public enum Broadcast {
		/** Kept to yourself. */
		NONE,
		/** {@code /pc} — the party. */
		PARTY,
		/** {@code /ac} — everyone on the island. */
		ALL;

		/** The Hypixel command, without the slash, or null when nothing is sent. */
		public String command() {
			return switch (this) {
				case PARTY -> "pc";
				case ALL -> "ac";
				case NONE -> null;
			};
		}
	}

	/** Where the panels and the in-world marks are shown. */
	public enum Scope {
		/** Inside the Safari only — nothing at the entrance over in Torrhus Canyon. */
		SAFARI,
		/** Inside and at the entrance, which is where a run is about to start. */
		SAFARI_AND_ENTRANCE,
		/** Wherever you are, Safari or not. */
		EVERYWHERE;

		/** Whether this scope covers the place the player is standing. */
		public boolean covers(SafariLocation.Where where) {
			return switch (this) {
				case EVERYWHERE -> true;
				case SAFARI_AND_ENTRANCE -> where != SafariLocation.Where.ELSEWHERE;
				case SAFARI -> where == SafariLocation.Where.INSIDE;
			};
		}
	}

	/** Which side of the bazaar spread a shard is valued at. */
	public enum PriceSource {
		/** The best standing buy order — what selling to the bazaar pays right now. */
		INSTANT_SELL,
		/** The cheapest standing sell offer — what you would list at, and wait for. */
		SELL_OFFER
	}

	/**
	 * How a set of positions is drawn, for the settings that offer the choice.
	 *
	 * <p>There was a third, through-the-terrain option. It is gone: the settings that use
	 * this mark things found by scanning the world rather than preset positions, and
	 * drawing one of those through a wall shows what could not otherwise be known.
	 */
	public enum MarkStyle {
		/** Not drawn at all. */
		OFF,
		/** A box where it is, visible only when you could see the thing anyway. */
		HIGHLIGHT
	}

	@Override
	public StructuredText getTitle() {
		return StructuredText.of("SkyBlock Better Stats");
	}

	@Override
	public boolean shouldAutoFocusSearchbar() {
		return false;
	}

	/** Runnable id for the "Edit positions" button in the Display category. */
	private static final int EDIT_POSITIONS = 1;
	/** Runnable id for the "Open the chat" button in the Chat category. */
	private static final int OPEN_CHAT = 2;
	/** Runnable ids for the report and preset buttons in the Advanced category. */
	private static final int COPY_REPORT = 3;
	private static final int COPY_PRESET = 4;
	private static final int PASTE_PRESET = 5;

	@Override
	public void executeRunnable(int runnableId) {
		if (runnableId == EDIT_POSITIONS) {
			HudEditorScreen.open();
			return;
		}
		if (runnableId == OPEN_CHAT) {
			ChatScreen.open();
			return;
		}
		if (runnableId == COPY_REPORT) {
			DiagnosticReport.copy();
			return;
		}
		if (runnableId == COPY_PRESET) {
			Presets.copy();
			return;
		}
		if (runnableId == PASTE_PRESET) {
			Presets.paste();
			return;
		}
		super.executeRunnable(runnableId);
	}

	@Override
	public boolean isValidRunnable(int runnableId) {
		return runnableId == EDIT_POSITIONS || runnableId == OPEN_CHAT || runnableId == COPY_REPORT
			|| runnableId == COPY_PRESET || runnableId == PASTE_PRESET || super.isValidRunnable(runnableId);
	}

	@Expose
	@Category(name = "Navigation", desc = "Routes round the Safari")
	public NavigationConfig navigation = new NavigationConfig();

	@Category(name = "Waypoints", desc = "How the marks in the world look and guide you")
	@Expose
	public GuideConfig guide = new GuideConfig();

	@Category(name = "Look", desc = "Theme of the on-screen panels")
	@Expose
	public LookConfig look = new LookConfig();

	@Category(name = "Display", desc = "The on-screen panels")
	@Expose
	public DisplayConfig display = new DisplayConfig();

	@Category(name = "Mob effects", desc = "Animations on the mobs you see")
	@Expose
	public MobEffectsConfig mobs = new MobEffectsConfig();

	@Category(name = "Warnings", desc = "Things about to run out")
	@Expose
	public WarningConfig warnings = new WarningConfig();

	@Category(name = "Alerts", desc = "Encounter and completion alerts")
	@Expose
	public AlertConfig alerts = new AlertConfig();

	@Category(name = "Party", desc = "What gets announced to your team")
	@Expose
	public PartyConfig party = new PartyConfig();

	@Category(name = "Objectives", desc = "One thing to do at a time in each biome")
	@Expose
	public ObjectiveConfig objectives = new ObjectiveConfig();

	@Category(name = "Cosmetic", desc = "Looks only: nothing here changes the game")
	@Expose
	public CosmeticConfig cosmetic = new CosmeticConfig();

	@Category(name = "Item list", desc = "Every SkyBlock item beside your inventory")
	@Expose
	public ItemListConfig itemList = new ItemListConfig();

	@Category(name = "Search bar", desc = "Find items, search your inventory, do sums")
	@Expose
	public SearchConfig search = new SearchConfig();

	@Category(name = "SkyBlock menus", desc = "A cleaner look for SkyBlock's chest menus")
	@Expose
	public MenusConfig menus = new MenusConfig();

	@Category(name = "Special menus", desc = "The menus laid out anew, one switch each")
	@Expose
	public LayoutsConfig layouts = new LayoutsConfig();

	@Category(name = "Item effects", desc = "How SkyBlock items look and feel")
	@Expose
	public ItemsConfig items = new ItemsConfig();

	@Category(name = "Chat", desc = "Talk with the other players who use this mod")
	@Expose
	public ChatConfig chat = new ChatConfig();

	@Category(name = "Profit", desc = "What the shards are worth")
	@Expose
	public ProfitConfig profit = new ProfitConfig();

	@Category(name = "Advanced", desc = "Diagnostics and unfinished work")
	@Expose
	public AdvancedConfig advanced = new AdvancedConfig();

	public static class DisplayConfig {

		@ConfigOption(name = "All HUD panels", desc = "The main switch: off, no panel is shown at all.")
		@ConfigEditorBoolean
		@Expose
		public boolean hudEnabled = true;

		@ConfigOption(name = "Progress HUD", desc = "Top-left panel: where you are, a square for every species, and your route.")
		@ConfigEditorBoolean
		@Expose
		public boolean showProgress = true;

		@ConfigOption(
			name = "Show where",
			desc = "Where the panels and the in-world marks appear.\n" +
				"§7The entrance is a separate area over in Torrhus Canyon, and its name also\n" +
				"§7carries \"Safari\" — so it is its own choice rather than something you get\n" +
				"§7whether you wanted it or not.")
		@ConfigEditorDropdown(values = {"Only in the Safari", "Safari and entrance", "Everywhere"})
		@Expose
		public int panelScope = 0;

		/** The chosen scope, guarded against a config file holding something out of range. */
		public Scope scope() {
			return panelScope >= 0 && panelScope < Scope.values().length
				? Scope.values()[panelScope] : Scope.SAFARI;
		}

		/** Whether the display should be up where the player is standing right now. */
		public boolean showsHere() {
			return scope().covers(SafariLocation.where());
		}

		@ConfigOption(
			name = "Count unique only",
			desc = "Treat a species as done at the first catch.\n" +
				"§7Off by default: species that spawn a fixed number of times per run stay\n" +
				"§7listed until every one is caught, so a run is only finished when it has\n" +
				"§7given up every shard it can.\n" +
				"§7Quotas: §fGemzie 3 · Troodon 3 · Gazer 2 · Billygoat 1 · Hideyho 1 ·\n" +
				"§fWumpa 1 · Doomspiral 1")
		@ConfigEditorBoolean
		@Expose
		public boolean uniqueOnly = true;

		@ConfigOption(
			name = "Show nearby spawns",
			desc = "Mark a missing species with how many are in sight around you right now.\n" +
				"§7Read off their name tags, refreshed twice a second, and counted only\n" +
				"§7where there is a clear line to them — one behind a wall is not counted,\n" +
				"§7though one behind you is, so the number does not empty when you turn.\n" +
				"§7It is not a total — the client never sees the far side of the map, and a\n" +
				"§7partymate catching something out of range is never observed.")
		@ConfigEditorBoolean
		@Expose
		public boolean countSpawns = false;

		@ConfigOption(
			name = "Hotspot line",
			desc = "Show which biome is your Hunting Hotspot on the progress panel.\n" +
				"§7Hypixel names one a few seconds into the run, and everyone in the party\n" +
				"§7is given a different one.")
		@ConfigEditorBoolean
		@Expose
		public boolean showHotspot = true;

		@ConfigOption(name = "Per-player lines", desc = "Show who is covering which biome, under the squares.")
		@ConfigEditorBoolean
		@Expose
		public boolean showPerPlayer = true;

		@ConfigOption(name = "Targets panel", desc = "Top-right list of what to catch in the biome you are standing in.")
		@ConfigEditorBoolean
		@Expose
		public boolean showMissing = true;

		@ConfigOption(name = "Highlight Snooper walls", desc = "Mark unbroken Snooper walls, while you are in the Cavern.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightSnooperWalls = true;

		@ConfigOption(name = "Highlight Troodon walls", desc = "Mark unbroken Troodon walls, while you are in the Icy biome.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightTroodonWalls = true;

		@ConfigOption(
			name = "Highlight bee nests",
			desc = "Mark the eleven places a bee block sits, while you are in the Forest.\n" +
				"§7Preset spots, all marked from the start, because the positions are fixed\n" +
				"§7and give nothing away. What is at one does — so you have to look at it, and\n" +
				"§7what you see settles the mark: a §lbee nest§r§7 recolours it, a beehive or an\n" +
				"§7empty spot clears it. Nothing is read through a wall.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightBeeNests = true;

		@ConfigOption(name = "Highlight shard trades", desc = "Mark where a Hunter offered a trade.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightTrades = true;

		@ConfigOption(
			name = "Highlight Hideonwall perches",
			desc = "Mark the eight places a Hideonwall turns up, while you are in the Haunted biome.\n" +
				"§7Fixed spots, not sightings: an empty perch looks exactly like an occupied\n" +
				"§7one, so the mark means check here rather than one is here.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightHideonwalls = true;

		@ConfigOption(
			name = "Highlight Hideyho spots",
			desc = "Always mark the places Hideyho hides in the Haunted biome, without talking to him first.\n" +
				"§7Known hiding places, not a sighting: he is in one of them, or none yet.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightHideyhoSpots = true;

		@ConfigOption(name = "Hideonwall from anywhere", desc = "Show the perch waypoints through walls from the whole Safari, not only the Haunted biome.")
		@ConfigEditorBoolean
		@Expose
		public boolean hideonwallEverywhere = true;

		@ConfigOption(
			name = "Highlight mounds",
			desc = "Mark Rockmite mounds you have seen, while you are in the Cavern.\n" +
				"§7Matched on interaction hitbox size, which is weaker evidence than the\n" +
				"§7walls' fixed positions — check the marks land on real mounds.\n" +
				"§7Taken up only with a clear line to it, so nothing is marked through a\n" +
				"§7wall. Once found it stays marked until you see it has gone, so you can\n" +
				"§7walk a lap and then come back to them.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightMounds = true;

		@ConfigOption(
			name = "Recatch helper",
			desc = "Pin where a critter was when you threw a capsule at it.\n" +
				"§7A throw takes it out of the world and puts the CAPTURING ball off to one\n" +
				"§7side; if the capture fails it comes back to the spot it left from and\n" +
				"§7starts running again. The box marks that spot, at the size the critter\n" +
				"§7was, so the next capsule can be in the air before it is.\n" +
				"§7Cleared by catching it, by it running off, or after 40s.")
		@ConfigEditorBoolean
		@Expose
		public boolean recatchHelper = true;

		@ConfigOption(
			name = "Floor drops",
			desc = "Box the drops lying on the floor of the biome you are in.\n" +
				"§7Hypixel makes one out of three string item displays in a single block,\n" +
				"§7which is what this looks for — the same test Skyblocker uses.\n" +
				"§7Drawn where it is and depth-tested, so it marks a drop you could see\n" +
				"§7anyway. There is no through-the-terrain option: a drop lands wherever the\n" +
				"§7run put it, so pointing at one through a wall would be telling you\n" +
				"§7something you had no way of knowing.")
		@ConfigEditorDropdown(values = {"Nothing", "Highlight"})
		@Expose
		public int floorDrops = 1;

		/**
		 * The chosen style, guarded against a config file holding something out of range.
		 *
		 * <p>The dropdown used to offer a third, through-the-terrain option, and settings
		 * files still hold a 2 for it. That is read as a highlight rather than falling
		 * through to off, so anyone who had drops marked keeps having them marked.
		 */
		public MarkStyle floorDropStyle() {
			if (floorDrops <= 0) return MarkStyle.OFF;
			return MarkStyle.HIGHLIGHT;
		}

		@ConfigOption(
			name = "Highlight hard-to-find critters",
			desc = "Box the mobs of species that are awkward to spot, Bloodbats especially.\n" +
				"§7Drawn where it stands and depth-tested, so it marks one you could see\n" +
				"§7anyway rather than showing you what is behind a wall.")
		@ConfigEditorBoolean
		@Expose
		public boolean highlightHardToFind = true;

		@ConfigOption(
			name = "Remove the darkness effect",
			desc = "Drop the Warden darkness while you are at the Safari.\n" +
				"§7Taken off the client's own copy of your effects, so both the dimming and\n" +
				"§7the fog go — vanilla's Darkness Pulsing accessibility slider only scales\n" +
				"§7the dimming. Nothing is sent to the server.")
		@ConfigEditorBoolean
		@Expose
		public boolean removeDarkness = false;

		@ConfigOption(
			name = "Rockmite mounds",
			desc = "Count the mounds still standing near you, under the Cavern missing list.\n" +
				"§7Mounds are found by their hitbox within scanning range, so this is how many\n" +
				"§7are around you rather than how many are left in the Cavern — it is left off\n" +
				"§7entirely when none are in range, rather than shown as a misleading zero.")
		@ConfigEditorBoolean
		@Expose
		public boolean showMoundCount = true;

		@ConfigOption(
			name = "Snooper walls",
			desc = "List the breakable Cavern walls still standing, under the missing list.\n" +
				"§7They want breaking every run to check behind them.\n" +
				"§7Read from the blocks themselves, so it is exact — but a wall in an unloaded\n" +
				"§7chunk is marked \"?\" rather than guessed at, since air and out-of-range look\n" +
				"§7identical from here.")
		@ConfigEditorBoolean
		@Expose
		public boolean showSnooperWalls = true;

		@ConfigOption(
			name = "Troodon walls",
			desc = "List the breakable Icy walls still standing, under the missing list.\n" +
				"§7Same three fixed positions every run, read the same way as the Snooper walls.")
		@ConfigEditorBoolean
		@Expose
		public boolean showTroodonWalls = true;

		@ConfigOption(
			name = "Hunter trade tracker",
			desc = "Box listing the Hunter NPC offers found this run, nearest first.\n" +
				"§7The chat report scrolls away; this keeps them to hand.")
		@ConfigEditorBoolean
		@Expose
		public boolean showTrades = true;

		@ConfigOption(
			name = "Online counter",
			desc = "Show in this screen how many players are online with the mod. " +
				"§7While on Hypixel, sends the mod's server a random number kept on your computer and the mod's version, " +
				"every two minutes and when this screen opens: no name, no account.")
		@ConfigEditorBoolean
		@Expose
		public boolean onlineCount = true;

		@ConfigOption(name = "Edit positions", desc = "Drag the boxes that are on screen to move them, and scroll over one to resize it.")
		@ConfigEditorButton(runnableId = 1, buttonText = "Edit")
		@Expose
		public boolean editPositions = false;

		@ConfigOption(name = "Progress HUD scale", desc = "Size of the top-left panel.")
		@ConfigEditorSlider(minValue = 0.5f, maxValue = 3.0f, minStep = 0.05f)
		@Expose
		public float progressScale = HudBox.DEFAULT_SCALE;

		@ConfigOption(name = "Missing panel scale", desc = "Size of the missing-species list.")
		@ConfigEditorSlider(minValue = 0.5f, maxValue = 3.0f, minStep = 0.05f)
		@Expose
		public float missingScale = HudBox.DEFAULT_SCALE;

		@ConfigOption(name = "Trade tracker scale", desc = "Size of the Hunter trade box.")
		@ConfigEditorSlider(minValue = 0.5f, maxValue = 3.0f, minStep = 0.05f)
		@Expose
		public float tradesScale = HudBox.DEFAULT_SCALE;

		// --- colours -------------------------------------------------------------

		/** Accordion id for the colour pickers, kept together so they fold away. */
		private static final int COLOURS = 2;

		@ConfigOption(name = "Waypoint colours", desc = "The colour of each kind of mark.")
		@ConfigEditorAccordion(id = COLOURS)
		public boolean coloursAccordion = false;

		@ConfigOption(name = "Snooper walls", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String snooperWallColour = colour(0xFF, 0xAA, 0x00);

		@ConfigOption(name = "Troodon walls", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String troodonWallColour = colour(0x55, 0xAA, 0xFF);

		@ConfigOption(name = "Bee spots, unchecked", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String beeSpotColour = colour(0x55, 0xFF, 0x55);

		@ConfigOption(name = "Bee nest found", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String beeNestColour = colour(0xFF, 0xCC, 0x22);

		@ConfigOption(name = "Hunter trades", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String tradeColour = colour(0x55, 0xFF, 0xFF);

		@ConfigOption(name = "Rockmite mounds", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String moundColour = colour(0xCC, 0x77, 0x44);

		@ConfigOption(name = "Hard-to-find critters", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String hardToFindColour = colour(0xFF, 0x55, 0x55);

		@ConfigOption(name = "Hideonwall perches", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String hideonwallColour = colour(0xAA, 0x55, 0xFF);

		@ConfigOption(name = "Hideyho spots", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String hideyhoSpotColour = colour(0xFF, 0x77, 0x33);

		@ConfigOption(name = "Hideonwall found", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String hideonwallFoundColour = colour(0x55, 0xFF, 0x55);

		@ConfigOption(name = "Recatch spot", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String recatchColour = colour(0xFF, 0xFF, 0x55);

		@ConfigOption(name = "Floor drops", desc = "")
		@ConfigEditorColour
		@ConfigAccordionId(id = COLOURS)
		@Expose
		public String floorDropColour = colour(0x55, 0xFF, 0xAA);

		/**
		 * An opaque, non-chroma colour in MoulConfig's own format.
		 *
		 * <p>{@code speed:alpha:r:g:b} — speed 0 meaning it does not cycle. Stored as that
		 * string rather than as an int so the picker can offer alpha and chroma at all.
		 */
		private static String colour(int red, int green, int blue) {
			return ChromaColour.Companion.special(0, 255, red, green, blue);
		}

		// Positions are fractions of the screen, so a box stays put across resolution
		// and GUI-scale changes. Set by dragging in the editor, not by hand.
		@Expose
		public float progressX = 0.0021f;
		@Expose
		public float progressY = 0.2779f;
		@Expose
		public float missingX = 0.8655f;
		@Expose
		public float missingY = 0.0945f;
		@Expose
		public float tradesX = 0f;
		@Expose
		public float tradesY = 0.7013f;

		@Expose
		public float profitX = 0.8832f;
		@Expose
		public float profitY = 0.5898f;

		@Expose
		public float objectiveX = 0.8832f;

		@Expose
		public float objectiveY = 0.7732f;

		@Expose
		public float objectiveScale = HudBox.DEFAULT_SCALE;
		@Expose
		public float profitScale = HudBox.DEFAULT_SCALE;
	}

	public static class GuideConfig {

		@ConfigOption(name = "Show marks", desc = "Master switch for every waypoint and highlight.\n§7Also on a key: see Controls.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(name = "Tracer lines", desc = "The shortest walking route to a waypoint.\n§7A chosen destination or a tracked critter takes its place.")
		@ConfigEditorDropdown(values = {"Off", "Nearest only", "All waypoints"})
		@Expose
		public int tracers = 1;

		@ConfigOption(name = "Box fill", desc = "How solid the inside of a waypoint box is. 0 draws the outline only.")
		@ConfigEditorSlider(minValue = 0f, maxValue = 0.6f, minStep = 0.05f)
		@Expose
		public float fillOpacity = 0.2f;

		@ConfigOption(name = "Line width", desc = "Thickness of the outlines and tracers.")
		@ConfigEditorSlider(minValue = 1f, maxValue = 8f, minStep = 0.5f)
		@Expose
		public float lineWidth = 3f;

		@ConfigOption(name = "Max distance", desc = "Marks farther than this many blocks are hidden.")
		@ConfigEditorSlider(minValue = 25f, maxValue = 300f, minStep = 5f)
		@Expose
		public float maxDistance = 200f;

		@ConfigOption(name = "Label size", desc = "Size of the name and distance above a waypoint.\n§7Far labels are scaled up so they stay readable.")
		@ConfigEditorSlider(minValue = 0.5f, maxValue = 2.5f, minStep = 0.1f)
		@Expose
		public float labelSize = 1f;

		@ConfigOption(name = "Nearest target on HUD", desc = "A line on the progress panel with an arrow towards the nearest waypoint.")
		@ConfigEditorBoolean
		@Expose
		public boolean nearestOnHud = true;
	}

	public static class NavigationConfig {

		@ConfigOption(name = "Hideyho finder", desc = "When Hideyho hides, lead the way round his hiding places.")
		@ConfigEditorBoolean
		@Expose
		public boolean hideyhoFinder = true;

		@ConfigOption(name = "Path line", desc = "Draw the route to where you are going.")
		@ConfigEditorBoolean
		@Expose
		public boolean pathLine = true;

		@ConfigOption(name = "Route width", desc = "Thickness of the route and the tracker.")
		@ConfigEditorSlider(minValue = 2f, maxValue = 20f, minStep = 1f)
		@Expose
		public float routeWidth = 10f;

		@ConfigOption(name = "Biome signs", desc = "Name the four biomes while you stand in the middle of the Safari.")
		@ConfigEditorBoolean
		@Expose
		public boolean biomeSigns = true;

			@ConfigOption(name = "Mob tracker", desc = "Point at the closest critter you have seen. Once out of sight, the mark stays where it was for a few seconds.")
		@ConfigEditorBoolean
		@Expose
		public boolean mobTracker = true;

		@ConfigOption(name = "Tracker line", desc = "The shortest walking route to the tracked critter.")
		@ConfigEditorBoolean
		@Expose
		public boolean trackerLine = true;

		@ConfigOption(name = "Track only needed", desc = "Ignore species the run is already done with.")
		@ConfigEditorBoolean
		@Expose
		public boolean trackOnlyNeeded = true;

	}

	public static class LookConfig {

		@ConfigOption(name = "Theme", desc = "Colours of the panels, alerts and screens.")
		@ConfigEditorDropdown(values = {"Aurora", "Safari", "Neon", "Glass", "Minimal", "Crimson"})
		@Expose
		public int theme = 5;

		@ConfigOption(name = "Background opacity", desc = "How solid the panels are.")
		@ConfigEditorSlider(minValue = 0.2f, maxValue = 1f, minStep = 0.05f)
		@Expose
		public float opacity = 0.85f;

		@ConfigOption(name = "Corner rounding", desc = "0 gives square panels.")
		@ConfigEditorSlider(minValue = 0f, maxValue = 8f, minStep = 1f)
		@Expose
		public float corners = 5f;

		@ConfigOption(name = "Shadows", desc = "A soft shadow under each panel.")
		@ConfigEditorBoolean
		@Expose
		public boolean shadows = true;

		@ConfigOption(name = "Animations", desc = "Bars that glide and shimmer, pulses, sliding alerts.")
		@ConfigEditorBoolean
		@Expose
		public boolean animations = true;

		@ConfigOption(name = "Flowing accent", desc = "The accent colour drifts along the panel edges.")
		@ConfigEditorBoolean
		@Expose
		public boolean flowingAccent = true;

		@ConfigOption(name = "Custom accent", desc = "Use your own accent instead of the theme's.")
		@ConfigEditorBoolean
		@Expose
		public boolean customAccent = false;

		@ConfigOption(name = "Accent colour", desc = "")
		@ConfigEditorColour
		@Expose
		public String accent = ChromaColour.Companion.special(0, 255, 255, 255, 255);

	}

	public static class ProfitConfig {

		@ConfigOption(
			name = "Track shard value",
			desc = "Price the shards a run gives, from the bazaar.\n" +
				"§7Shards are read out of the same catch messages the tracker already sees —\n" +
				"§7a catch gives a random number of them, so what a run is worth cannot be\n" +
				"§7worked out from the catch counts.\n" +
				"§7§lThis fetches prices from api.hypixel.net§r§7 while you are at the Safari or\n" +
				"§7have the run screen open, at most once every two minutes. It is a public\n" +
				"§7endpoint: no key, no account, and nothing about you in the request.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(
			name = "Price",
			desc = "Which side of the spread a shard is counted at.\n" +
				"§7§lInstant sell§r§7 is the best standing buy order — what selling to the bazaar\n" +
				"§7pays you this second. §lSell offer§r§7 is the cheapest standing sell offer, what\n" +
				"§7you would list at and wait for. The second is the bigger number and the\n" +
				"§7slower money.\n" +
				"§7Both are read off the top of the order book rather than Hypixel's average,\n" +
				"§7which one junk order priced at a coin can drag to nothing.")
		@ConfigEditorDropdown(values = {"Instant sell", "Sell offer"})
		@Expose
		public int priceSource = 0;

		/** The chosen side, guarded against a config file holding something out of range. */
		public PriceSource priceSource() {
			return priceSource >= 0 && priceSource < PriceSource.values().length
				? PriceSource.values()[priceSource] : PriceSource.INSTANT_SELL;
		}

		@ConfigOption(
			name = "Show both prices",
			desc = "Put the other side of the spread next to the run's value.\n" +
				"§7\"§f1.2M coins  ·  2.4M as sell offers§7\" — the same shards, sold two ways.\n" +
				"§7They are nowhere near each other, and which one you are looking at decides\n" +
				"§7whether a run was worth doing at the price you would actually take.")
		@ConfigEditorBoolean
		@Expose
		public boolean showBothPrices = false;

		@ConfigOption(
			name = "Value on the progress HUD",
			desc = "Show what this run has earned, under the squares on the top-left panel.\n" +
				"§7On while a run has given you a shard and the prices have loaded; the panel\n" +
				"§7says nothing about money before that rather than showing a zero.")
		@ConfigEditorBoolean
		@Expose
		public boolean showOnHud = true;

		@ConfigOption(
			name = "Session profit panel",
			desc = "A movable panel with what this session has earned and the rate per hour:\n" +
				"§7shards, Safari Essence and Rainbow Feathers at bazaar prices. The time is\n" +
				"§7your runs, from your ticket to the summary. §f/sbbs profit reset§7 starts over.")
		@ConfigEditorBoolean
		@Expose
		public boolean showPanel = true;

		@ConfigOption(
			name = "All-runs total",
			desc = "Add the profit of all your runs together, and the average per hour of each run, to the panel.\n" +
				"§7Kept across restarts. §f/sbbs profit reset all§7 starts it over.")
		@ConfigEditorBoolean
		@Expose
		public boolean showTotal = true;

		/**
		 * Whether the logs have been read for old runs' shards yet. Not a setting — no
		 * {@code @ConfigOption}, so it never shows in the GUI, the same way the HUD
		 * positions are kept.
		 *
		 * <p>It exists so the "run /sbbs import" prompt is shown once and then stops.
		 * After an import, a run that is still unpriced is one whose log has rotated away,
		 * and no amount of importing will ever bring it back — it is simply unpriced, and
		 * being told to fix it forever would be a lie.
		 */
		@Expose
		public boolean importedOnce = false;

		@ConfigOption(
			name = "Subtract bazaar tax",
			desc = "Take the 1.25% bazaar tax off, since both prices are a sell.\n" +
				"§7On by default: it is money you never see. Turn it off if you have Bazaar\n" +
				"§7Flipper, which pays less than this assumes.")
		@ConfigEditorBoolean
		@Expose
		public boolean subtractTax = true;
	}

	public static class AdvancedConfig {

		@ConfigOption(
			name = "Diagnostic commands",
			desc = "Register /sbbs debug, block and entities.\n" +
				"§7Tools for working out how the Safari represents things; of no use in a\n" +
				"§7normal run. §lDebug§r§7 reports this mod's own state, §lblock§r§7 what your\n" +
				"§7crosshair is on, and §lentities§r§7 watches ten seconds for anything that\n" +
				"§7appears — throw a capsule during it to find out what one is made of.\n" +
				"§7None of them says where anything is.\n" +
				"§7Takes effect on the next world join, since commands are registered as\n" +
				"§7you connect.")
		@ConfigEditorBoolean
		@Expose
		public boolean debugCommands = false;

		@ConfigOption(
			name = "Rockmite mounds",
			desc = "Count the mounds broken this run and how many held a Rockmite.\n" +
				"§7Off by default: only the outcome is known, from chat. How many mounds are\n" +
				"§7left nearby needs whatever a mound is to the client, which is still open.")
		@ConfigEditorBoolean
		@Expose
		public boolean showMounds = false;

		@ConfigOption(
			name = "Update on launch",
			desc = "When the game starts, look on GitHub for a newer release of this mod and install it.\n" +
				"§7Only the mod's own releases are asked for, over HTTPS, and nothing about you is\n" +
				"§7sent. The jar must match the release's size and checksum and name itself as this\n" +
				"§7mod before it replaces the old one. The game then closes once; start it again.\n" +
				"§7Read when the game starts, so a change here applies from the next launch.")
		@ConfigEditorBoolean
		@Expose
		public boolean autoUpdate = true;

		@ConfigOption(
			name = "Copy a report",
			desc = "Put a text on the clipboard to paste when asking for help: versions, settings that differ\n" +
				"§7from the defaults, the update log and the other mods. No account details: your\n" +
				"§7name and your user folder are taken out.")
		@ConfigEditorButton(runnableId = 3, buttonText = "Copy")
		@Expose
		public boolean copyReport = false;

		@ConfigOption(
			name = "Copy a preset code",
			desc = "One line of text that holds the look of the mod: theme, menus, HUD layout, item list.\n" +
				"§7Send it to someone, who pastes it with the button below. Chat, party and sharing\n" +
				"§7settings and your own lists never travel in a code.")
		@ConfigEditorButton(runnableId = 4, buttonText = "Copy")
		@Expose
		public boolean copyPreset = false;

		@ConfigOption(
			name = "Use a preset code",
			desc = "Take the look from a code on the clipboard. Only settings of the look are read, and\n" +
				"§7only ones that make sense; the rest of the code is ignored.")
		@ConfigEditorButton(runnableId = 5, buttonText = "Paste")
		@Expose
		public boolean pastePreset = false;
	}

	public static class MobEffectsConfig {
		@ConfigOption(name = "Custom 3D models", desc = "The switch for all of SBBS's mob models at once. Off, every mob keeps its normal look, whatever the settings below say.")
		@ConfigEditorBoolean
		@Expose
		public boolean customModels = true;

		@ConfigOption(name = "Mob sounds", desc = "Voices of their own for the mobs SBBS gives a look to, while they live and as they die. Only near and in sight; the game's sounds are left as they are.")
		@ConfigEditorBoolean
		@Expose
		public boolean mobSounds = true;

		@ConfigOption(name = "Mob sound volume", desc = "How loud SBBS's mob sounds are. The game's Hostile Creatures slider lowers them too.")
		@ConfigEditorSlider(minValue = 0.1f, maxValue = 1.0f, minStep = 0.05f)
		@Expose
		public float mobSoundVolume = 0.6f;

		@ConfigOption(name = "Mob animations", desc = "A posture and a walk of their own for the mobs SBBS gives a look to: endermen, zombies, skeletons, piglins, spiders, wolves and the Bloodfiend. Only how they are drawn: hitboxes stay where they are.")
		@ConfigEditorBoolean
		@Expose
		public boolean mobAnimations = true;

		@ConfigOption(name = "Animated textures", desc = "The glow on the mobs SBBS gives a look to moves: energy in the void kinds, embers on the fiery ones, lightning on Storm, glints on the gem ones, heartbeats and breathing light on the rest.")
		@ConfigEditorBoolean
		@Expose
		public boolean animatedTextures = true;

		@ConfigOption(name = "Voidling Extremist aura", desc = "An animated void aura around the Voidling Extremists you can see in the End: rune circle, winding strands, shards, halo, and an implosion when one dies. Never through walls.")
		@ConfigEditorBoolean
		@Expose
		public boolean voidlingAura = true;

		@ConfigOption(name = "Boss auras", desc = "An aura around the strongest mobs: a sigil turning on the ground, flames, souls or shards rising, ribbons of light and lightning. Hidden by walls like the mob itself.")
		@ConfigEditorBoolean
		@Expose
		public boolean auras = true;

		@ConfigOption(name = "Voidling Extremist model", desc = "Its own look for the Voidling Extremist: a void skin, horns, crystals, a beating core and a wheel of shards. Other endermen are unchanged.")
		@ConfigEditorBoolean
		@Expose
		public boolean voidlingModel = true;

		@ConfigOption(name = "Voidling Fanatic model", desc = "Its own look for the Voidling Fanatic, a cultist of the void: hood, crown of stones, swaying robe, sigil and two circling blades.")
		@ConfigEditorBoolean
		@Expose
		public boolean fanaticModel = true;

		@ConfigOption(name = "Voidling Radical model", desc = "Its own look for the Voidling Radical: a crest of black crystal, broken chains, circling daggers and sparks of the void.")
		@ConfigEditorBoolean
		@Expose
		public boolean radicalModel = true;

		@ConfigOption(name = "Voidcrazed Maniac model", desc = "Its own look for the Voidcrazed Maniac: crooked horns, a chattering jaw, blades for fingers and juggled knives.")
		@ConfigEditorBoolean
		@Expose
		public boolean maniacModel = true;

		@ConfigOption(name = "Slayer miniboss models", desc = "Their own looks for the minibosses of the slayer quests, from the Revenant Sycophant to the Burningsoul Demon.")
		@ConfigEditorBoolean
		@Expose
		public boolean slayerMinibossModels = true;

		@ConfigOption(name = "Rare mob and boss models", desc = "Their own looks for Arachne, the golems, the mythological creatures, the great sea creatures, the Crystal Hollows' dwellers, Kuudra and others.")
		@ConfigEditorBoolean
		@Expose
		public boolean rareMobModels = true;

		@ConfigOption(name = "Voidgloom Seraph models", desc = "Their own looks for Voidgloom Seraph I to IV: wings, horns, halos and a crown, growing with the tier.")
		@ConfigEditorBoolean
		@Expose
		public boolean seraphModels = true;

		@ConfigOption(name = "Revenant Horror models", desc = "Their own looks for Revenant Horror I to V: bone breaking out, chains, skulls, and horns and fire for tier V.")
		@ConfigEditorBoolean
		@Expose
		public boolean revenantModels = true;

		@ConfigOption(name = "Tarantula Broodfather models", desc = "Their own looks for Tarantula Broodfather I to V: fangs, bristles, egg sacs, a circling brood, and an ancient carapace for tier V.")
		@ConfigEditorBoolean
		@Expose
		public boolean tarantulaModels = true;

		@ConfigOption(name = "Inferno Demonlord models", desc = "Their own looks for Inferno Demonlord I to IV: horns, a burning heart, wings of blades, and a ring of daggers for tier IV.")
		@ConfigEditorBoolean
		@Expose
		public boolean demonlordModels = true;

		@ConfigOption(name = "Sven Packmaster models", desc = "Their own looks for Sven Packmaster I to V: fangs, hackles, a spiked collar, a moon, claws, and the spirits of the pack for the Packmaster Soul.")
		@ConfigEditorBoolean
		@Expose
		public boolean svenModels = true;

		@ConfigOption(name = "Riftstalker Bloodfiend models", desc = "Their own looks for Riftstalker Bloodfiend I to V: a vampire's collar and cape, drops of blood, bat wings, horns, and a blood halo and bats for tier V.")
		@ConfigEditorBoolean
		@Expose
		public boolean bloodfiendModels = true;

		@ConfigOption(name = "Ghoul models", desc = "Their own looks for Crypt Ghouls (a candle, bound bones, loose wrappings) and Golden Ghouls (a broken crown, a hoard and coins).")
		@ConfigEditorBoolean
		@Expose
		public boolean ghoulModels = true;

		@ConfigOption(name = "Zealot models", desc = "Their own looks for Zealots, Zealot Bruisers and Special Zealots: end stone horns and eyes of ender, a heavier red one, and a gilded crowned one. The block one carries is left as it is.")
		@ConfigEditorBoolean
		@Expose
		public boolean zealotModels = true;

		@ConfigOption(name = "Crimson Isle mob models", desc = "Their own looks for Flaming Spiders and Magma Cube Riders, mount and rider both.")
		@ConfigEditorBoolean
		@Expose
		public boolean crimsonModels = true;

		@ConfigOption(name = "Lapis Zombie models", desc = "Their own look for the Lapis Zombies of the Deep Caverns: lapis crystals grown out of them.")
		@ConfigEditorBoolean
		@Expose
		public boolean lapisModels = true;

		@ConfigOption(name = "Redstone Piglin models", desc = "Their own look for the Redstone Piglins of the Deep Caverns: scorched, wired with redstone, a torch on their back.")
		@ConfigEditorBoolean
		@Expose
		public boolean redstoneModels = true;

		@ConfigOption(name = "Emerald Slime models", desc = "Their own look for Emerald Slimes: a cut stone for a heart, emeralds grown through the jelly and a gold crown.")
		@ConfigEditorBoolean
		@Expose
		public boolean emeraldModels = true;

		@ConfigOption(name = "Miner mob models", desc = "Their own look for Miner Zombies and Miner Skeletons: a lamp on the head, a pick across the back and a lantern.")
		@ConfigEditorBoolean
		@Expose
		public boolean minerModels = true;

		@ConfigOption(name = "Defender and Seer models", desc = "Their own looks for Obsidian Defenders, with shields of obsidian turning about them, and for Seers, horned and watched over by two eyes.")
		@ConfigEditorBoolean
		@Expose
		public boolean endModels = true;

		@ConfigOption(name = "Old Wolf models", desc = "Their own look for the Old Wolves of the Ruins: a white muzzle and beard, a ragged ruff, a rusted shackle and an old arrow.")
		@ConfigEditorBoolean
		@Expose
		public boolean wolfModels = true;

		@ConfigOption(name = "Crimson miniboss models", desc = "Their own looks for the Mage Outlaw, with a hat and a floating grimoire, Barbarian Duke X, horned with a great axe, and Ashfang, crowned and fanged.")
		@ConfigEditorBoolean
		@Expose
		public boolean minibossModels = true;

		@ConfigOption(name = "Crimson Isle mob models", desc = "Their own looks for Bladesoul, Wither Spectres, Kada Knights and their birds, Pack Magma Cubes, the Magma Boss, Flares and Mushroom Bulls.")
		@ConfigEditorBoolean
		@Expose
		public boolean netherModels = true;

		@ConfigOption(name = "Wither lord models", desc = "Their own looks for Maxor, Storm, Goldor and Necron in the Catacombs: energy crystals, lightning, gold plate and swords, horns, cloak and skulls.")
		@ConfigEditorBoolean
		@Expose
		public boolean witherLordModels = true;

		@ConfigOption(name = "Mob death animation", desc = "Light effects where a mob you can see dies: a flash, a sigil, a wave and sparks in your accent colours. Mobs with a look of their own die their own way.")
		@ConfigEditorBoolean
		@Expose
		public boolean deathBurst = true;
	}

	public static class WarningConfig {

		@ConfigOption(
			name = "Booster Cookie warning",
			desc = "A banner and a chat line when your Booster Cookie is about to run out, and when it does.\n" +
				"§7Read from the text under the tab list. Nothing is said if you have had no cookie\n" +
				"§7since the game started.")
		@ConfigEditorBoolean
		@Expose
		public boolean cookieWarning = true;

		@ConfigOption(name = "Cookie warning time", desc = "How many hours before the end of the cookie to warn.")
		@ConfigEditorSlider(minValue = 1, maxValue = 168, minStep = 1)
		@Expose
		public int cookieHours = 24;
	}

	public static class AlertConfig {

		@ConfigOption(
			name = "Play a sound",
			desc = "Play a note alongside every banner this mod shows.\n" +
				"§7Off by default: the banner is already in the middle of the screen, and a\n" +
				"§7run fires plenty of them. Covers the encounters, the completions and the\n" +
				"§7Macaw call — the pitch still varies by what happened.")
		@ConfigEditorBoolean
		@Expose
		public boolean alertSound = true;

		@ConfigOption(
			name = "Only in that biome",
			desc = "Keep each encounter's ready and done calls to whoever is in its biome.\n" +
				"§7Gemzie is the Cavern's, Wumpa the Icy biome's, Doomspiral the Haunted's.\n" +
				"§7In a party split a biome each, only one person is standing in it — without\n" +
				"§7this, everyone is interrupted and party chat gets four copies of the same\n" +
				"§7line.\n" +
				"§7When the biome cannot be worked out at all, the call still fires.")
		@ConfigEditorBoolean
		@Expose
		public boolean encountersInBiomeOnly = true;

		@ConfigOption(
			name = "Gemzie alerts",
			desc = "Banner and sound as the Gemzie encounter progresses.\n" +
				"§7Chamber opens, then the three catches that close it.")
		@ConfigEditorBoolean
		@Expose
		public boolean gemzieAlert = true;

		@ConfigOption(
			name = "Wumpa alerts",
			desc = "Banner and sound as the Wumpa encounter progresses.\n" +
				"§7Footsteps ~30s out, awoken, then the cave reopening.")
		@ConfigEditorBoolean
		@Expose
		public boolean wumpaAlert = true;

		@ConfigOption(
			name = "Doomspiral alerts",
			desc = "Banner and sound as the Doomspiral encounter progresses.\n" +
				"§7Candle ritual, summoned, then it retreating.")
		@ConfigEditorBoolean
		@Expose
		public boolean doomspiralAlert = true;

		@ConfigOption(name = "Biome complete", desc = "Announce \"<Biome> cleared\" once every species there has been caught by someone.")
		@ConfigEditorBoolean
		@Expose
		public boolean biomeDoneNotify = true;

		@ConfigOption(
			name = "All but Macaw",
			desc = "Announce \"Everything except Macaw done!\" when the only species left is the Macaw.\n" +
				"§7The Macaw is RNG and not guaranteed to appear in a run at all, so this is\n" +
				"§7usually the real finish line.")
		@ConfigEditorBoolean
		@Expose
		public boolean allButMacawNotify = true;

		@ConfigOption(name = "Everything done", desc = "Announce \"Safari complete\" once all 37 species have been caught by someone.")
		@ConfigEditorBoolean
		@Expose
		public boolean allDoneNotify = true;

		@ConfigOption(
			name = "New version",
			desc = "Say in chat when a newer version of the mod has been released, with a\n" +
				"§7button to the download page. Asks GitHub once per launch.")
		@ConfigEditorBoolean
		@Expose
		public boolean updateNotice = true;

		@ConfigOption(
			name = "Missing players",
			desc = "A full-screen warning when you arrive in the Safari and the tab list\n" +
				"§7shows fewer than four players.")
		@ConfigEditorBoolean
		@Expose
		public boolean playerCountWarning = true;

		@ConfigOption(
			name = "Sparkling critters",
			desc = "A full-screen call when a sparkling critter is loaded near you.\n" +
				"§7Rare, worth crossing the map for, and easy to walk past. Chat only says\n" +
				"§7when someone has already caught one, which is too late to help.\n" +
				"§7Read off the name tag, so it depends on Hypixel naming them for it.")
		@ConfigEditorBoolean
		@Expose
		public boolean sparklingAlert = true;

		@ConfigOption(
			name = "Every bird at the Birdfeeder",
			desc = "Call the Bluebird and the Parakeet too, not just the Macaw.\n" +
				"§7Off by default: those two come often enough to be wallpaper, where the\n" +
				"§7Macaw is the one a run may never give. Each is shown in its own rarity's\n" +
				"§7colour, so one is not mistaken for the other.")
		@ConfigEditorBoolean
		@Expose
		public boolean birdfeederAlert = false;

		@ConfigOption(
			name = "Hotspot",
			desc = "Report your Hunting Hotspot in chat when the run names it.")
		@ConfigEditorBoolean
		@Expose
		public boolean hotspotAlert = true;

		@ConfigOption(
			name = "Macaw spawned",
			desc = "Full-screen call and a chat line the moment a Macaw turns up.\n" +
				"§7The one species a run is not guaranteed to give at all, so a spawn is\n" +
				"§7news. Noticed from the Birdfeeder's own announcement, which arrives\n" +
				"§7wherever you are, and from one appearing in the world, which comes with\n" +
				"§7coordinates.")
		@ConfigEditorBoolean
		@Expose
		public boolean macawAlert = true;

		@ConfigOption(
			name = "Hunter trades",
			desc = "Report the roaming Hunter NPCs' shard-for-item offers, with the biome they are in.\n" +
				"§7Their dialog is only shown to whoever clicked them, so an offer can go unused\n" +
				"§7while someone else is carrying exactly the item it wants.")
		@ConfigEditorBoolean
		@Expose
		public boolean traderAlerts = true;
	}

	public static class ChatConfig {

		@ConfigOption(
			name = "Join the chat",
			desc = "A chat for everyone who uses this mod, apart from Hypixel's.\n" +
				"§7Joining sends the mod's server your Minecraft name and identifier, proven by your Mojang\n" +
				"§7certificate, and what you write, which every player in the chat can read. The last hours\n" +
				"§7are kept so that newcomers can catch up. Turn it off to leave.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = false;

		@ConfigOption(name = "Open the chat", desc = "Also on the pause menu, the run screen and the chat key (Controls).")
		@ConfigEditorButton(runnableId = 2, buttonText = "Open")
		@Expose
		public boolean open = false;

		@ConfigOption(name = "Message pop-up", desc = "A small notice at the top right when someone writes in the chat and it is not open.")
		@ConfigEditorBoolean
		@Expose
		public boolean notify = true;

		@ConfigOption(name = "Message sound", desc = "A short beep with each new message while the chat is not open.")
		@ConfigEditorBoolean
		@Expose
		public boolean sound = true;

		/** The one-time invitation to join has been shown. */
		@Expose
		public boolean asked = false;

		/** Names, in lower case, whose lines are not shown. Edited with /sbbs chat mute. */
		@Expose
		public java.util.List<String> muted = new java.util.ArrayList<>();
	}

	public static class ObjectiveConfig {

		@ConfigOption(
			name = "Objectives",
			desc = "In each biome, show one species to catch at a time, like Foxtrot 2/7, then the next. " +
				"§7Where no fixed number spawns, the target is what your runs usually give. J skips one.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(
			name = "Route to the objective",
			desc = "A line to one you have in sight, or to a place where you have seen the species before.")
		@ConfigEditorBoolean
		@Expose
		public boolean route = true;

		@ConfigOption(name = "Objective panel", desc = "The box with the current objective.")
		@ConfigEditorBoolean
		@Expose
		public boolean panel = true;
	}

	public static class ItemListConfig {

		@ConfigOption(name = "General", desc = "")
		@ConfigEditorAccordion(id = 1)
		public boolean heading1 = false;

		@ConfigOption(name = "Item list", desc = "The list of every SkyBlock item, on the right of any inventory or chest.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(name = "Only on SkyBlock", desc = "Show it only while you are in SkyBlock. Off, it is there anywhere.")
		@ConfigEditorBoolean
		@Expose
		public boolean onlySkyBlock = true;

		@ConfigOption(name = "Auction price check", desc = "In the auction table, say for each of your listings how far its price is from the lowest buy-it-now of the same item.\n§7Only for items the price lists know by name; pets and enchanted books are not checked.")
		@ConfigEditorBoolean
		@Expose
		public boolean auctionCompare = true;

		@ConfigOption(name = "Auction table", desc = "Beside Manage Auctions: what each of your listings is on sale for, the total, and the coins waiting to be collected.\n§7Only adds up what the menu already shows.")
		@ConfigEditorBoolean
		@Expose
		public boolean auctionTable = true;

		@ConfigOption(name = "Dungeon chest table", desc = "Beside a Dungeons reward chest: what each item is worth, what it all adds up to, what opening costs, and so what you win or lose.\n§7Prices come from the Bazaar and from lowest buy-it-now offers; only item ids are asked for.")
		@ConfigEditorBoolean
		@Expose
		public boolean chestTable = true;

		@ConfigOption(name = "Open arrow", desc = "Pointing at the arrow on the right edge opens the list. Clicking it closes the list.")
		@ConfigEditorBoolean
		@Expose
		public boolean handle = true;

		@ConfigOption(name = "Keep open", desc = "Leave the list open after the inventory is closed.")
		@ConfigEditorBoolean
		@Expose
		public boolean keepOpen = false;

		@ConfigOption(name = "Open when searching", desc = "Open the list when you type in the search bar.")
		@ConfigEditorBoolean
		@Expose
		public boolean openWhenSearching = true;

		@ConfigOption(name = "Look", desc = "")
		@ConfigEditorAccordion(id = 2)
		public boolean heading2 = false;

		@ConfigOption(name = "List width", desc = "How wide the list is. The number of columns follows the size of your screen.")
		@ConfigEditorSlider(minValue = 0.5f, maxValue = 1.5f, minStep = 0.05f)
		@Expose
		public float widthScale = 1f;

		@ConfigOption(name = "Panel opacity", desc = "How solid the panel behind the items is, in percent.")
		@ConfigEditorSlider(minValue = 20f, maxValue = 100f, minStep = 5f)
		@Expose
		public float opacity = 100f;

		@ConfigOption(name = "Rarity colours", desc = "A circle behind each item of the list, in the colour of its rarity. Needs the menus' \"Rarity circles\".")
		@ConfigEditorBoolean
		@Expose
		public boolean rarityColours = true;

		@ConfigOption(name = "Star colour", desc = "The mark on your starred items.")
		@ConfigEditorColour
		@Expose
		public String starColour = ChromaColour.Companion.special(0, 255, 0xFF, 0xCC, 0x22);

		@ConfigOption(name = "Contents", desc = "")
		@ConfigEditorAccordion(id = 3)
		public boolean heading3 = false;

		@ConfigOption(name = "Vanilla items", desc = "Also list plain Minecraft items.")
		@ConfigEditorBoolean
		@Expose
		public boolean vanillaItems = true;

		@ConfigOption(name = "Always show monsters", desc = "List monsters and people among the items, not only under Mobs.")
		@ConfigEditorBoolean
		@Expose
		public boolean monsters = false;

		@ConfigOption(name = "Bazaar price", desc = "Add the Bazaar price under an item's description.")
		@ConfigEditorBoolean
		@Expose
		public boolean priceLine = false;

		/** SkyBlock ids of the starred items. */
		@Expose
		public java.util.List<String> favourites = new java.util.ArrayList<>();

		/** The order and the filter last picked at the foot of the list. */
		@Expose
		public int order = 0;
		@Expose
		public int filter = 0;
		@Expose
		public java.util.List<Boolean> ascending = new java.util.ArrayList<>(java.util.List.of(true, true, true));
	}

	public static class SearchConfig {

		@ConfigOption(name = "Search bar", desc = "A search field at the foot of the screen. Right click on it empties it.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(name = "Width", desc = "How wide the search bar is.")
		@ConfigEditorSlider(minValue = 100f, maxValue = 300f, minStep = 10f)
		@Expose
		public float width = 200f;

		@ConfigOption(name = "Ctrl+F searches", desc = "Ctrl+F in an inventory starts typing in the search bar.")
		@ConfigEditorBoolean
		@Expose
		public boolean ctrlF = true;

		@ConfigOption(name = "Search my inventory", desc = "Double click the search bar to dim every slot that does not match.")
		@ConfigEditorBoolean
		@Expose
		public boolean inventory = true;

		@ConfigOption(name = "Calculator", desc = "Type a sum such as 64*1.5k; Enter puts the result in the bar.")
		@ConfigEditorBoolean
		@Expose
		public boolean calculator = true;

		@ConfigOption(name = "Copy the result", desc = "Enter also copies the result of a sum to the clipboard.")
		@ConfigEditorBoolean
		@Expose
		public boolean copyResult = true;

	}

	public static class LayoutsConfig {

		@ConfigOption(name = "Custom layouts", desc = "Lay SkyBlock menus out in the mod's own way. Off, every menu below keeps the game's arrangement, whatever its switch says.")
		@ConfigEditorBoolean
		@Expose
		public boolean all = false;

		@ConfigOption(name = "SkyBlock Menu", desc = "You and your armour on the left, the entries as named cards, your SkyBlock level and the small buttons underneath.")
		@ConfigEditorBoolean
		@Expose
		public boolean skyblockMenu = false;

		@ConfigOption(name = "Your Skills", desc = "A card for each skill, with its level and how far the next one is, and each skill's page with its levels along a winding path.")
		@ConfigEditorBoolean
		@Expose
		public boolean skills = false;

		@ConfigOption(name = "Storage", desc = "Every ender chest page and backpack on one screen, with a search. Click a page to open it. Pages show what they held when last opened.")
		@ConfigEditorBoolean
		@Expose
		public boolean storage = false;

		@ConfigOption(name = "Enchantment table", desc = "Your item and its enchantments, a card for each one on offer, and a search. One click on a card is one click in the game's menu.")
		@ConfigEditorBoolean
		@Expose
		public boolean enchantTable = false;

		@ConfigOption(name = "The Hex", desc = "Your item and its upgrades, a card with its price for each thing on offer, and a search. A purchase of a million coins or more has to be clicked twice.")
		@ConfigEditorBoolean
		@Expose
		public boolean hex = false;
	}

	public static class MenusConfig {

		@ConfigOption(name = "Redrawn menus", desc = "Hide the background panes of SkyBlock menus and draw their buttons, items and on/off switches in the mod's look.")
		@ConfigEditorBoolean
		@Expose
		public boolean enabled = true;

		@ConfigOption(name = "Hide useless inventory", desc = "Leave your inventory out of menus where it cannot be used, such as the SkyBlock Menu, skills and collections. Backpacks, bags and shops keep it. Needs redrawn menus.")
		@ConfigEditorBoolean
		@Expose
		public boolean hideInventory = false;

		@ConfigOption(name = "Fancy menus", desc = "Make the redrawn menus, the storage view, the enchantment table and the Hex see-through windows with a moving picture and frosted glass: gold in light, blue in dark.")
		@ConfigEditorBoolean
		@Expose
		public boolean fancy = true;

		@ConfigOption(name = "See-through wallpaper", desc = "With fancy menus: let the game show a little through the wallpaper.")
		@ConfigEditorBoolean
		@Expose
		public boolean fancyTransparent = true;

		/** How see-through the wallpaper is when "See-through wallpaper" is on, in percent. */
		@Expose
		public int wallpaperTransparency = 50;

		/** How see-through the rarity circles are, in percent. */
		@Expose
		public int circleTransparency = 65;

		/** A second accent colour as 0xFFRRGGBB that the first one fades into, or 0 for none. */
		@Expose
		public int fancyAccent2 = 0;

		/** The accent of the fancy look as 0xFFRRGGBB, or 0 for the one that goes with the picture. */
		@Expose
		public int fancyAccent = 0;

		/** The wallpaper of the fancy look: 0 is the stock one, 1 the red-and-black SkyBlock picture. */
		@Expose
		public int fancyWallpaper = 1;

		@ConfigOption(name = "Light or dark", desc = "For the redrawn menus, the storage view and the item list. Automatic is light or dark like your resource pack's chest screen.")
		@ConfigEditorDropdown(values = {"Automatic", "Dark", "Light"})
		@Expose
		public int appearance = 1;

		@ConfigOption(name = "Rarity letters", desc = "A small letter in the corner of each rarity circle (C, U, R, E, L, M, D, S, V, X), for telling rarities apart without the colour.")
		@ConfigEditorBoolean
		@Expose
		public boolean rarityLetters = false;

		@ConfigOption(name = "Rarity circles", desc = "A circle behind every item whose description states a rarity, in that rarity's colour:\n" +
			"§7in chests, the inventory, the hotbar and the item list.")
		@ConfigEditorBoolean
		@Expose
		public boolean rarityColours = true;
	}

	public static class ItemsConfig {

		@ConfigOption(name = "Smooth AOTE", desc = "Glide to your destination with the Aspect of the End, of the Void or of the Leech, etherwarp included.")
		@ConfigEditorBoolean
		@Expose
		public boolean smoothTeleport = true;

		@ConfigOption(name = "Smooth Hyperion", desc = "Glide with a Hyperion or other Wither blade that carries Shadow Warp.")
		@ConfigEditorBoolean
		@Expose
		public boolean smoothWither = true;

		@ConfigOption(name = "Teleport glide time", desc = "How long a teleport takes to glide, in milliseconds. 0 turns it off.")
		@ConfigEditorSlider(minValue = 0f, maxValue = 500f, minStep = 25f)
		@Expose
		public int smoothTeleportMillis = 125;

		@ConfigOption(name = "Etherwarp glide time", desc = "The same for an etherwarp.")
		@ConfigEditorSlider(minValue = 0f, maxValue = 500f, minStep = 25f)
		@Expose
		public int etherwarpMillis = 50;

		@ConfigOption(name = "SBBS Wither Cloak", desc = "Draw the Wither Cloak Sword's veil as six turning shards, ribbons of light and a seal whose ring shows the time left, in your accent colours, instead of the creepers.")
		@ConfigEditorBoolean
		@Expose
		public boolean customWitherCloak = true;
	}

	public static class CosmeticConfig {

		@ConfigOption(
			name = "Show my armor",
			desc = "Draw the armor you were wearing on your own character inside the Safari, " +
				"where the server takes it off.\n" +
				"§7Only a picture, only for you: nothing is equipped, and no one else sees it " +
				"unless you share it below. Dyes, animated dyes and skins are kept. It is the armor seen before " +
				"arriving, so it is not shown if the game was started inside the Safari.")
		@ConfigEditorBoolean
		@Expose
		public boolean showArmor = true;

		@ConfigOption(
			name = "Share armor with party",
			desc = "In the Safari, see the armor of party members who run the mod with this on, " +
				"and let them see yours.\n" +
				"§7Sends the mod's server your account's identifier, proven by your Mojang certificate, and what your " +
				"armor looks like; it is forgotten after 15 minutes. Needs Mod user tags (Party tab).")
		@ConfigEditorBoolean
		@Expose
		public boolean shareArmor = false;
	}

	public static class PartyConfig {

		@ConfigOption(
			name = "Party finder",
			desc = "Show Safari adverts (\"saf 2/4\") with a button to join, only in Torrhus Canyon, and open the " +
				"party finder (/sbbs pf). §7If you joined the chat, adverts seen by other players of the mod are " +
				"shown too, and yours are shared (a name and a number). Nothing invites anyone until you click.")
		@ConfigEditorBoolean
		@Expose
		public boolean partyFinder = true;

		@ConfigOption(
			name = "List my party when I advertise",
			desc = "At the Safari entrance in Torrhus Canyon, when you say \"Safari\", \"1/4\", \"FC\", \"unique\"... in " +
				"the chat, your party is listed in the party finder for you. §7Needs the chat joined and the party " +
				"finder on. Only the listing is shared, never what you said.")
		@ConfigEditorBoolean
		@Expose
		public boolean autoList = true;

		@ConfigOption(
			name = "Invite automatically",
			desc = "While your party is listed in the party finder, invite (/p) a player who asks to join it, " +
				"as long as there is a free seat. §7Only players who clicked your party in the finder can trigger it, " +
				"once a minute each. Off: you get an [Invite] button instead.")
		@ConfigEditorBoolean
		@Expose
		public boolean autoInvite = false;

		// Each announcement chooses its own audience: a party wants the encounter
		// stages, while a Macaw or a spare trade is worth the whole island hearing.
		// Lines are spaced 1.2s apart whatever the channel; Hypixel drops faster bursts.

		@ConfigOption(name = "Gemzie stages", desc = "Where the Gemzie encounter stages are posted.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int gemzieBroadcast = 1;

		@ConfigOption(name = "Wumpa stages", desc = "Where the Wumpa encounter stages are posted.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int wumpaBroadcast = 1;

		@ConfigOption(name = "Doomspiral stages", desc = "Where the Doomspiral encounter stages are posted.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int doomspiralBroadcast = 1;

		@ConfigOption(
			name = "Completions",
			desc = "Where \"<Biome> cleared\" and the whole-run milestones are posted.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int milestoneBroadcast = 1;

		@ConfigOption(
			name = "Macaw spawns",
			desc = "Where a Macaw spawn is posted, with its position if the client can see it.\n" +
				"§7Whoever is working another biome wants to know there is something to come\n" +
				"§7back for.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int macawBroadcast = 1;

		@ConfigOption(
			name = "Sparkling critters",
			desc = "Where a sparkling critter is posted, with its biome and coordinates.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int sparklingBroadcast = 1;

		@ConfigOption(
			name = "Your hotspot",
			desc = "Where your Hunting Hotspot is posted.\n" +
				"§7Everyone is given a different one and only their own client is told, so\n" +
				"§7saying it is how a party finds out who should take which biome.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int hotspotBroadcast = 1;

		@ConfigOption(
			name = "Hunter trades",
			desc = "Where the roaming Hunter NPCs' offers are posted, and where it is posted\n" +
				"§7when one is taken.\n" +
				"§7One audience for both: an offer and that same offer going away are two\n" +
				"§7halves of the same thing, and nobody wants one in party chat and the\n" +
				"§7other in all chat.")
		@ConfigEditorDropdown(values = {"Nobody", "Party chat", "All chat"})
		@Expose
		public int traderBroadcast = 1;

		@ConfigOption(
			name = "Tag other mod users",
			desc = "Show the SBBS icon after the name of anyone else running this mod.\n" +
				"§7Needs them to say so: on arriving in the Safari, in a party, the mod sends\n" +
				"§7one short line to party chat. Off, it sends nothing and shows nobody.")
		@ConfigEditorBoolean
		@Expose
		public boolean tagModUsers = true;

		@ConfigOption(
			name = "Tag outside the Safari",
			desc = "Keep the tag on other mod users away from the Safari too: in lobbies, on\n" +
				"§7islands, anywhere you see their name. Off, it shows only inside the Safari.")
		@ConfigEditorBoolean
		@Expose
		public boolean tagOutsideSafari = true;

		@ConfigOption(
			name = "Take partymates' trades",
			desc = "Read trades announced by other people running this mod, off party chat.\n" +
				"§7A Hunter's dialog is only shown to whoever clicked it, so their client is\n" +
				"§7the only one that knows the offer — this puts it in your tracker and on a\n" +
				"§7waypoint just as if you had found it.")
		@ConfigEditorBoolean
		@Expose
		public boolean acceptSharedTrades = true;

		@ConfigOption(name = "Post /sbbs share to", desc = "Where the missing list goes when you share it by hand.")
		@ConfigEditorDropdown(values = {"Party chat", "All chat", "Normal chat"})
		@Expose
		public int shareChannel = 0;

		/** The Hypixel command for the manual share channel, without the slash. */
		public String shareCommand() {
			return switch (shareChannel) {
				case 1 -> "ac";
				case 2 -> "";
				default -> "pc";
			};
		}

		public Broadcast gemzie() {
			return broadcast(gemzieBroadcast);
		}

		public Broadcast wumpa() {
			return broadcast(wumpaBroadcast);
		}

		public Broadcast doomspiral() {
			return broadcast(doomspiralBroadcast);
		}

		public Broadcast milestones() {
			return broadcast(milestoneBroadcast);
		}

		public Broadcast macaw() {
			return broadcast(macawBroadcast);
		}

		public Broadcast sparkling() {
			return broadcast(sparklingBroadcast);
		}

		public Broadcast hotspot() {
			return broadcast(hotspotBroadcast);
		}

		public Broadcast trades() {
			return broadcast(traderBroadcast);
		}


		/** Guards against a config file holding an index that is no longer a choice. */
		private static Broadcast broadcast(int index) {
			return index >= 0 && index < Broadcast.values().length
				? Broadcast.values()[index] : Broadcast.NONE;
		}
	}
}
