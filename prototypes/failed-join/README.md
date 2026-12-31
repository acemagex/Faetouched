# A Join That Fails

A small hidden, muted client makes a flat world, and then its join is made to fail: the test mod throws as the player logs in. The player must see the page that says so. It proves the fix [`building_expanded_unloaded_settings`](../../fixes/docs/start-races.md), and in the whole pack it shows whether any other mod asks for a server setting once the server has stopped.

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, judges. Its head says how to call it |
| `mod/` | The scene. It needs no other mod to compile |

**The moment, made certain:** once the connection is lost, the game ticks once more in that world, and in that tick it leaves for the page. The server stops meanwhile on its own thread, and NeoForge unloads the server settings last. If the game was busy for all that time, as when it enters a world of the whole pack, its last tick finds no settings. The test mod makes that tick wait for it, so whatever asks in a tick is met for certain, where it is luck in play.

**What it plays:**

- A failed join: one tick without settings, and then the page.
- An ordinary leave, as "Save and Quit to Title" does it. The game doesn't tick while it waits for the server, but it draws, here for a second without settings.
- In both, the mod's setting is asked once on the server's thread, where the error must stay.

**The page's words** are the game's own. It closes the connection right after it has sent the reason ("Invalid player data"), and if the closing is faster the page says only "Disconnected". The reason is always in the log.

**How it judges:** with the fix switched off the game must crash at the mod's setting. With the fix, and in the pack, there may be no crash and no line in the log that names an unloaded setting, whichever mod caught it. A mod that catches the error and says nothing is not seen.

**Found** (2026-12-31): with Effortless Building Expanded alone, a crash without the fix and none with it. In the whole pack (287 mods) with the fix, the page comes and no other mod is seen asking.

It takes a turn of the whole computer and stops when the author opens a game. The pack's copy has the castle switched off, so no terms are asked for. Results land in `local/temp/failed-join` of the checkout, never in git; remove that folder when done.
