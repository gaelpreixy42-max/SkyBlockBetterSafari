# SkyBlock Better Stats (SBBS) for Hypixel SkyBlock

A client-side Fabric mod for Hypixel SkyBlock, for Minecraft **26.4**, **26.3** and **26.2**: an item list
with recipes and search, smooth teleports, and a full companion for the **Critter Safari**.

Built on [Critter Mod](https://github.com/MrCloudy2/critterMod): it includes that mod's features, reworked and
improved, and adds many of its own.

Not affiliated with or endorsed by Hypixel, Mojang or Microsoft. Use it at your own risk and check
Hypixel's rules on modifications.

What the mod sends, and why: [PRIVACY.md](PRIVACY.md). MIT licence (see [LICENSE](LICENSE)).

## Screenshots

![Movable HUD](screenshots/curseforge/1-hud-editor.jpg)
*Movable HUD: drag any panel and scroll to resize it.*

![Show my armor and the SBBS tag](screenshots/curseforge/2-armor-and-tag.jpg)
*Show my armor, next to the SBBS icon.*

![Routes and targets](screenshots/curseforge/3-navigation-targets.jpg)
*Routes and targets in the cavern.*

![Missing players warning](screenshots/curseforge/4-missing-players-warning.jpg)
*Missing players warning on arrival.*

![Options and profit](screenshots/curseforge/5-options-profit.jpg)
*The options screen, here the Profit page.*

## What it does

- **Custom mob models** (slayers, wither lords, rare mobs, End, Crimson Isle and Deep Caverns mobs) with their own animations, glowing textures, sounds, boss auras and death effects, a custom Wither Cloak and a Booster Cookie warning; every effect can be turned off
- **Item list** on the right of any inventory, with a search bar and calculator; left click shows recipes, right click uses (**R**, **U**, **F** on any item)
- **Smooth teleports** (on by default, each can be turned off): Aspect of the End, of the Void, of the Leech, etherwarp and Wither blades
- Settings in two tabs (SkyBlock, Safari), with search and a Reset button per section
- **Navigation** (**H**): routes along the Safari's paths to Hideyho's hiding places, the bells,
  floor drops, each biome, the Birdfeeder, the ritual and the gem podiums. **J** skips a spot
- **Safari map** (**M**): the paths seen from above with your position; click a spot to be led there
- **Hideyho finder**: starts by itself when Hideyho says not to peek
- A tracker for the closest critter you have seen (sight only, never through walls)
- Hideonwall perch waypoints visible through walls from the whole Safari
- Biome names shown from the middle of the Safari
- A field guide HUD with one square per species, and a targets panel for your biome
- Six themes, its own options screen, run screen (**K**), log, species totals, bests, CSV
- Every guide line follows the shortest walking route; tours visit places in a short order
- **N** shows or hides the marks
- Party finder (on by default, `/sbbs pf` opens it): Safari adverts at the entrance in Torrhus Canyon, as a banner with a join button. With the chat joined, adverts seen by other players of the mod are shared, and players can list their own party and ask to join others. A player who clicks Ask is invited by the leader automatically (option "Invite automatically", on by default) and accepts for themselves; only a click triggers it. Adverts of players without the mod can be requested, and are removed after a request or 2 minutes
- Full-screen warning when you arrive in the Safari with fewer than four players in the tab list
- Other people running the mod get the SBBS icon after their name (it says so in party chat on arrival; options "Tag other mod users" and "Tag outside the Safari")
- Update notice in chat with a download button (option "New version")
- Cosmetic option "Show my armor": draws the armor you were wearing on your own character inside the Safari, custom helmets included (picture only, for you only; dyes, animated dyes and skins kept)
- Optional objectives per biome, with a route (off by default; `J` skips one)
- A HUDs tab to choose which panels are shown
- Online counter in the options screen (sends a random number kept on your computer and the mod version; can be turned off)
- Optional sharing of your cosmetic armor with party members who run the mod (off by default)
- **SBBS chat**, a chat for everyone who uses the mod (you join it first; `Y` or the Chat button on the run screen, the options and the pause menu). Lines read `[USER] Name: text`; the creator is `[OWNER]`. Commands typed there (`/p ...`) go to the game as usual and are never sent to the others. `/sbbs chat mute <name>` hides a player. See [PRIVACY.md](PRIVACY.md)
- **SBBS Options** and **SBBS Chat** buttons on the pause menu
- Profit is paused on the alpha server
- SBBS icon and animated name for the creator
- Session profit panel: shards, Safari Essence and Rainbow Feathers at bazaar prices, with coins per
  hour, for the session and for all runs together (`/sbbs profit`, `/sbbs profit reset [all]`)
- Creator badge in the tab list, in chat and above the head for GaelPreixy, seen by players who have SBBS
- Imports a Critter Mod run history on first launch

You do not need Critter Mod: SBBS includes its features. If both are installed, SBBS switches Critter Mod off. With SkyHanni installed, turn off one of the two
Hideyho finders.

## Credits

Full notices in [CREDITS.md](CREDITS.md).

- Tracking code from [Critter Mod](https://github.com/MrCloudy2/critterMod) by MrCloudy2 (MIT)
- Item and recipe data from [NEU-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT, Moulberry
  and contributors), downloaded from GitHub while you play; the item list and teleport smoothing follow how
  NotEnoughUpdates behaves, written afresh
- MoulConfig by the NotEnoughUpdates contributors (LGPL 3.0 or later, texts in [licenses](licenses)), included in
  the jar with LibNinePatch by Juuz (MPL 2.0)
- Route data from [SkyHanni-REPO](https://github.com/hannibal002/SkyHanni-REPO) (MIT, hannibal2),
  licence in `assets/sbbs/skyhanni-repo-LICENSE.txt`
- The Hideyho finder follows the idea of SkyHanni's, written afresh

## Installing

Fabric Loader 0.20+, Fabric API, fabric-language-kotlin, and optionally Mod Menu.

## Commands

`/sbbs` run screen · `/sbbs nav` · `/sbbs hideyho` · `/sbbs stop` · `/sbbs help` lists the rest.

## Building

JDK 25. Set `org.gradle.java.home` in `gradle.properties` to yours.

```
./gradlew build             # 26.3, jar in build/libs
./gradlew build -Pmc=26.2   # 26.2, jar in build/26.2/libs
./gradlew build -Pmc=26.4   # 26.4, jar in build/26.4/libs
```
