# Fiche Modrinth

Tout ce qu'il faut copier dans les formulaires de https://modrinth.com (bouton **Create a project**).

## Avant d'envoyer : la règle sur l'IA

Les règles de Modrinth (section 6, lues le 7 décembre 2026) :

- coche **Contains AI-generated content** : le code et le texte de la page sont concernés ;
- un projet « principalement ou entièrement » produit par une IA ne peut pas être publié ;
- aucune image créée ou dérivée d'une IA, **icône comprise** : n'utilise pas `logo-400.png`,
  dessine ton icône toi-même (ou laisse celle par défaut).

En 2.0.0, environ 45 % des lignes de code de SBBS se retrouvent dans Critter Mod ; le reste, donc
la majorité, a été écrit avec Claude. Au vu de la règle ci-dessus, Modrinth peut refuser le projet.
Les images `textures/gui/slot.png` et `more.png` ont aussi été générées par des scripts écrits par
Claude : redessine-les toi-même avant d'envoyer.

## Réglages du projet

| Champ | Valeur |
| --- | --- |
| Name | `SkyBlock Better Stats (SBBS) for Hypixel SkyBlock` |
| URL (slug) | `skyblock-better-safari` |
| Summary | `Item list with recipes, smooth teleports and a Critter Safari companion for Hypixel SkyBlock.` |
| Environment | Client uniquement |
| Categories | Utility, Social, Economy |
| License | MIT |
| Source code | `https://github.com/gaelpreixy42-max/.SkyBlock-Better-Safari` |
| Issue tracker | `https://github.com/gaelpreixy42-max/.SkyBlock-Better-Safari/issues` |

## Galerie (images dans `screenshots/curseforge`)

| Fichier | Titre | Description |
| --- | --- | --- |
| `2-armor-and-tag.jpg` (mise en avant) | `Show my armor` | `Your own armor drawn in the Safari, next to the SBBS tag.` |
| `3-navigation-targets.jpg` | `Routes and targets` | `A route to a critter in sight and the targets of your biome.` |
| `1-hud-editor.jpg` | `Movable HUD` | `Drag any panel and scroll to resize it.` |
| `4-missing-players-warning.jpg` | `Missing players warning` | `A warning when the Safari starts with fewer than four players.` |
| `5-options-profit.jpg` | `Options and profit` | `Bazaar prices and profit settings in the options screen.` |

## Versions (une par fichier, dans le dossier `jars`)

Loader **Fabric**, canal **Release**. Dépendances : **Fabric API** et **Fabric Language Kotlin**
en *required*, **Mod Menu** en *optional*.

| Fichier | Version number | Game version |
| --- | --- | --- |
| `sbbs-2.0.0+mc26.3.jar` | `2.0.0+mc26.3` | 26.3 |
| `sbbs-2.0.0+mc26.2.jar` | `2.0.0+mc26.2` | 26.2 |

Changelog, le même pour les deux :

```markdown
## 2.0.0

### Added
- Item list with search bar, calculator, recipes and uses, favourites, sorting and filters.
- Smooth teleports for the Aspect of the End, of the Void, of the Leech and Wither blades (on by default).
- Settings in two tabs, with a search field and a Reset button per section.

### Changed
- The mod is now called SkyBlock Better Stats (SBBS) for Hypixel SkyBlock.
- With the item list on, the panel of Roughly Enough Items is hidden in inventories.
```

## Description

Tout ce qui suit la ligne ci-dessous.

---

A client-side Fabric mod for Hypixel SkyBlock: an item list with recipes and search, smooth teleports, and a full companion for the **Critter Safari** (guided routes, a clean HUD, profit tracking and run statistics).

**Built on Critter Mod:** SBBS includes the features of [Critter Mod](https://github.com/MrCloudy2/critterMod), reworked and improved, and adds many of its own. Its commands are found under `/sbbs`.

*Not affiliated with or endorsed by Hypixel, Mojang or Microsoft. Use it at your own risk and check Hypixel's rules on modifications.*

## Features

**Item list (new in 2.0.0)**
- The list of every SkyBlock item on the right of any inventory or chest, in SkyBlock. New items appear by themselves: the data is NEU-REPO's, checked every 30 minutes.
- A search bar with the syntax NotEnoughUpdates players know (`aotv`, `ench po`, `|`, `&`, `!`, `title:`, `desc:`, `id:`), a calculator (`64*1.5k`), and a double click to dim the slots of your inventory that do not match.
- Left click on an item opens its recipes, right click what it is used in, with a button to the wiki. **R**, **U** and **F** do recipes, uses and star for whatever the mouse is on.
- Favourites, sorting by name, rarity or Bazaar price, filters, rarity colours and resource pack support.
- While it is on, it replaces the panel of Roughly Enough Items in inventories.

**Teleports (new in 2.0.0, on by default)**
- The camera glides to where the Aspect of the End, of the Void or of the Leech, etherwarp or a Wither blade with Shadow Warp takes you. Only the picture moves: your position is the one the server sends. Each can be turned off.

**Settings (new in 2.0.0)**
- Two tabs, SkyBlock and Safari, a search field over every option, and a Reset button in each section.

**Navigation**
- Press **H** to get the shortest walking route along the Safari's paths to Hideyho's hiding places, the bells, floor drops, each biome, the Birdfeeder, the ritual or the gem podiums. **J** skips a spot.
- A **Safari map** (**M**): the Safari's paths seen from above, with where you are. Click a spot to be led there with a route; right-click stops it.
- A Hideyho finder that starts by itself when Hideyho tells you not to peek.
- A tracker for the closest critter **you have seen**. Critters are picked up by sight only, never behind walls.
- Hideonwall perch waypoints. These are fixed positions and are drawn through walls.
- Biome names visible from the middle of the Safari.

**HUD and statistics**
- A field guide panel with one square per species, and a list of targets for your current biome.
- A run screen (**K**) with a log, species totals, personal bests and CSV export.
- Five themes, a movable HUD and its own options screen. Choose which panels are shown, from the options or the position editor. The HUD is hidden at the Safari Entrance and shown at the centre.

**Objectives**
- Optional (off by default): in each biome, one species to catch at a time, like `Foxtrot 2/7`, then the next one, with a route to it. `J` skips it.

**Profit**
- A profit panel: shards, Safari Essence and Rainbow Feathers at bazaar prices, with coins per hour, for the session and for all your runs together (kept across restarts).
- The timer runs from the moment the Safari Manager takes your ticket to the reward summary.
- The profit is paused on the alpha server, so it never mixes with your real runs.
- `/sbbs profit` and `/sbbs profit reset [all]`.

**Party**
- Encounter stages, milestones, sparkling critters, trades and more can be shared with your group. **Several of these are posted to party chat by default**, prefixed with `[SBBS]`. Each one can be set to Nobody, Party chat or All chat in the options.
- A **missing players warning**: a full-screen alert, and a line in party chat (`[SBBS] Warning! 1/4 players!`), when you arrive in the Safari with fewer than four players.
- A **party finder** (on by default, `/sbbs pf`, a button on the pause menu and the run screen): at the Safari entrance in Torrhus Canyon, Safari adverts from your lobby's chat ("saf 2/4") appear as a banner with a **[JOIN]** button that sends `/p <name>`. If you joined the SBBS chat, the party finder is shared between the mod's players:
  - the adverts that players of the mod see are shown to the others, as parties marked "No mod". **Request** sends them a party invite, which they accept themselves; the advert is then taken off the list, and it goes by itself after 2 minutes;
  - when you advertise at the entrance ("Safari", "1/4", "FC", "unique"...), your party is listed for you, and you can also list it by hand with a goal (anything, full clear, unique, learning);
  - the seats left follow your real party. A full party is hidden, comes back when someone leaves, and is dissolved when you leave it;
  - a player of the mod who clicks **Ask** on your party is invited by you automatically (option "Invite automatically", on by default, can be turned off) and accepts for themselves. Only a player who clicked can trigger it.
- Other people running the mod get a small `[SBBS]` after their name, inside and outside the Safari (an option limits it to the Safari). In a party, the mod sends one short line to party chat on arrival in the Safari to say it is running. Can be turned off.

**Chat**
- A chat for everyone who uses the mod, apart from Hypixel's own. Open it with **Y**, or with the **Chat** button on the run screen, in the options (Chat tab) or on the pause menu, next to a button for the mod's options. The first time you are on Hypixel, a message asks once whether to join (a click on **[Join the chat]**); the chat card says what joining shares. Nothing is sent before you join.
- Lines read `[USER] Name: text`, with the name in the tag's colour. Tags are given by the server: `USER` for everyone, `OWNER` (animated red and black, with an animated pink and blue name) for the creator. A pop-up and a short beep tell you about new messages while the chat is closed (both can be turned off).
- Commands you type there, such as `/p` or `/msg`, are sent to the game like in its own chat and shown in the mod's chat for you only. They are never sent to the others.
- `/sbbs chat mute <name>` and `unmute` hide a player for you. The creator reads the chat to moderate it, and can delete lines and ban players.

**Cosmetic**
- **Show my armor** (off by default): draws the armor you were wearing on your own character inside the Safari, where the server takes it off. It is only a picture: nothing is equipped, nothing goes to Hypixel, and nobody else sees it unless you share it. Dyes, animated dyes, skins, custom helmets and resource packs that retexture armor are supported.
- **Share armor with party** (off by default): party members who run the mod with this on see each other's armor in the Safari. Resource pack textures show if the viewer has the same pack.

**Updates**
- A message in chat with a download button when a newer version is released.

## Keys and commands

| Key | Action |
| --- | --- |
| K | Run screen |
| H | Navigation menu |
| J | Skip the current spot |
| N | Show or hide marks |
| Y | SBBS chat |
| M | Safari map |
| R / U / F | Recipes, uses, star (on an item, in an inventory) |

`/sbbs help` lists all commands.

## Requirements

| Minecraft | Fabric Loader |
| --- | --- |
| 26.2 | 0.20.0 or newer |
| 26.3 | 0.20.0 or newer |

- **Required:** Fabric API, Fabric Language Kotlin
- **Optional:** Mod Menu
- **Critter Mod:** you do not need it, SBBS includes its features. If both are installed, SBBS switches Critter Mod off and says so in chat; remove Critter Mod when you can. Your Critter Mod run history is imported on first launch.
- If you also use SkyHanni, turn off one of the two Hideyho finders.

## Good to know

- The mod requests bazaar prices from Hypixel's public API (`api.hypixel.net`), and checks the latest release on GitHub (`api.github.com`) once per launch. Nothing about you is sent beyond what any request carries. The update check can be turned off in the options.
- **Item list:** when it is shown, the mod asks GitHub (`api.github.com`) at most every 30 minutes whether NEU-REPO has changed, and downloads it from `github.com` when it has. Item head textures are loaded from Mojang by the game. Nothing about you is added.
- **Online counter:** while on Hypixel, the mod sends its own server (`sbbs-online.gaelpreixy.workers.dev`, source in the `server` folder on GitHub) a random number made once and kept in `config/sbbs-id.txt`, every two minutes and when you open the options screen (and says when you leave), to count the players online, with the mod's version, so the creator can see which versions are in use. No name or account is sent. Turn it off with *Online counter* in the Display tab.
- **Share armor with party** (only if you turn it on): in the Safari, with a party member who runs the mod, it sends the same server your account identifier (UUID) and what your armor looks like (item type, dye, head skin, trim, glint, SkyBlock item type and skin id; no names, enchantments or identifiers of your pieces). It checks it is really you with the certificate Mojang gives your game for chat signing; the private key and your account token never leave your computer. Armor is forgotten after 15 minutes. Anyone using this option could ask for it by your UUID, though the mod only asks about your party.
- **SBBS chat** (only if you join it): it sends the same server your account identifier (UUID, proven with the same Mojang certificate), your Minecraft name and the lines you write, which every player in the chat can read. The last 200 lines, for at most 6 hours, are kept so that newcomers can catch up; names seen are kept 30 days so that the creator can give a tag or ban a player. Commands you type there are never sent. The creator reads the chat to moderate it. Leave from the chat screen or the options.
- **Party finder, shared part** (only if you joined the chat and the option is on): it sends the adverts your game sees in your lobby's chat at the entrance (the advertiser's name, the seats and the goal only), and the party you list (goal, a note, seats left). Adverts are kept 2 minutes, a listed party until you remove it, leave or stop updating it.
- Full details of what is sent, why and for how long: [privacy page](https://github.com/gaelpreixy42-max/.SkyBlock-Better-Safari/blob/v2/PRIVACY.md).
- The creator, GaelPreixy, has a small animated `[SBBS]` badge and coloured name in the tab list, in chat and above their head. Only players with the mod see it.

## Credits

- SBBS is a fork of **Critter Mod** by MrCloudy2 (MIT licence): https://github.com/MrCloudy2/critterMod. SBBS keeps the original's features, changes and improves them, and adds route navigation, the Hideyho finder, the critter tracker, profit tracking, a new HUD, new screens and themes.
- Route data from [SkyHanni-REPO](https://github.com/hannibal002/SkyHanni-REPO) by hannibal2 (MIT licence). The Hideyho finder follows the idea of SkyHanni's.
- Item and recipe data from [NEU-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) by Moulberry and contributors (MIT licence). The item list, search bar and teleport smoothing follow how [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates) behaves; the code was written for SBBS.
- Includes [MoulConfig](https://github.com/NotEnoughUpdates/MoulConfig) by the NotEnoughUpdates contributors (LGPL 3.0 or later), with [LibNinePatch](https://github.com/juuxel/LibNinePatch) by Juuz (MPL 2.0).

SBBS's changes to Critter Mod, its new features and the text of this page were written with an AI assistant (Claude).

**Licence:** MIT
