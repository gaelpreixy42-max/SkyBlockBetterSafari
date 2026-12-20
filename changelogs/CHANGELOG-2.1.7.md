## 2.1.7

### Fixed
- **Update on launch** could stay stuck on "Checking the download..." on a game with many mods: the update was downloaded but never installed. The hand-over to the helper that swaps the jar is now short and safe, and gives up after a few seconds instead of leaving the game stuck.
- **Restart after an update**: the game is only restarted by itself with a launcher that starts it directly (the official launcher, a plain Fabric start). Modrinth, Prism and CurseForge cannot take a game started from outside, so there the game now closes and asks to be started again, instead of trying and failing. This corrects the restart announced in 2.1.5.
- The download is faster and the progress window no longer slows it down.

### Changed
- `sbbs-update.log` now also records what the helper does after the game closes, and why a restart is not possible.
