# Wicket's waking screen and menu

Looks at [the two screens](../../suite/wicket/docs/screens.md) in a hidden, muted test client. It opens them itself with a progress of its own, so it needs no castle and no answer to anybody's terms.

| File | What it does |
|---|---|
| `mod/` | The test mod: plays the sections, takes the pictures, measures |
| `run.js` | Compiles it, starts the client, judges |

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket's waking screen" -- node tools/headless-test.js whole --what "Wicket's waking screen" --minutes 6 -- node prototypes/wicket-waking/run.js`
3. The same with `run.js mods`: beside FancyMenu, Drippy, Smooth Loading Screen, ImmediatelyFast, Sodium and Iris, with the pack's settings of theirs.

Results and pictures go to `~/faetouched-wicket-waking/`, or the folder given with `--work`.

## The sections

- **Pictures:** told 0, 30, 70 and 100 percent, and the menu, at 1280x720 and at 640x480 with large letters. No other mod has put anything on them.
- **Steady:** ten seconds without news, with a look at every picture that was drawn: it goes on in each second. Then news that leaps and goes back. Escape is heard once.
- **Cost:** one picture's time for the processor and for the graphics card, and what it makes anew in memory, by turns with the game's own title.
- **Room:** the menu over a room, and Escape back into it.
- **Rows:** in that room, each chosen by key after the mouse chose another, and back with Escape.

"Quit" is not pressed.
