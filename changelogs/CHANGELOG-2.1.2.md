## 2.1.2

Part of this update comes from a player's feedback on the Safari features. Thank you!

### Added
- **Hideyho spots** are now marked all the time in the Haunted biome, with "Hideyho Spot" above each of the 20 known hiding places, so you no longer have to talk to him first. A new setting turns it off and its colour can be changed. The route that leads you round them is unchanged.
- **Chat links**: web addresses in the chat are blue and underlined, and a click opens them in the browser. `http://` (not encrypted) addresses are red. The creator's own sites open straight away; a link someone else wrote first asks before opening.
- **Pinned line**: the owner can pin a line at the top of the chat. Versions without this update show it as a normal line from the owner each time they join the chat.

### Changed
- The Hideonwall perches are now labelled "Hideonwall Spot", and the Hideyho spots use another colour so the two are easy to tell apart.
- **Party finder**: "Invite automatically" is now off by default. Nothing is sent to the game without a click from the player; an [Invite] button appears in the chat instead. Players who already saved this option keep their choice.

### Fixed
- A partymate's name no longer changes how a loot-share line is read: `Foxtrot42` catching a Macaw is a Macaw, and a name containing SPARKLING or something like `2x` no longer marks a catch sparkling or changes its shard count.
- The run history is saved through a temporary file and swapped in whole, so a crash cannot corrupt it. A history file that cannot be read is kept aside (`...unreadable-<time>`) instead of being overwritten.
- Importing logs that cross midnight now dates the lines after midnight to the next day.
