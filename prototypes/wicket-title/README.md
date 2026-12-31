# Wicket on the title

Tries [Wicket](../../suite/wicket/docs/index.md) in a hidden, muted test client: what stands on the title, the page with Minecraft's terms, the way into the castle and back. And it measures what the castle's own Java settings save.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Scene` plays the trial and takes the pictures, `Lent` hands Wicket a server that is already allowed to run, `WicketLook` tells the runner about that server. |
| `author.js` | Tells the author's game, which stops a run, from the castle: both are `javaw.exe`. `node author.js` tries it. |
| `run.js` | Compiles the mod, starts the client and the server, measures their memory, judges. |

## Steps

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket: the castle's Java settings" -- node tools/headless-test.js whole --what "Wicket: the castle's Java settings" --minutes 20 -- node prototypes/wicket-title/run.js server`
3. The same with `--minutes 10` and `run.js`, or `--minutes 20` and `run.js pack` for a copy of the whole pack.

Results and pictures go to `~/faetouched-wicket-title/`, or the folder given with `--work`.

## The terms

Wicket starts its castle only after a player has accepted Minecraft's terms on its page.

**Without a switch nobody says yes here.** The trial looks at the page and leaves it with Escape. It never presses "accept", presses no other key there, and writes no `eula.txt`; its last check looks for one. `Lent` gives Wicket a server of `tools/headless-test.js` in place of its own, with the castle's room and Java settings.

**With `--press-accept` the test game presses "I accept the terms".** The author allowed that on 2026-12-30, for a hidden test game on their own PC and in its own test folder, and for nothing else. The button is pressed as a player would; no file is written by hand. `run.js` refuses the switch in the launcher's folder and in any instance. Don't use it unless the author has told you yourself that you may: a yes that somebody passes on is none. No player is answered for: the page stays, and nothing that ships holds an `eula.txt`.

## The parts of the scene

- **Switch off:** nothing on the title, no folder, no process.
- **Too little memory:** more is asked for than any computer has. The title comes, with a reason.
- **The terms:** the page comes before any start, fits into the smallest window too, and Escape leads to the ordinary title.
- **In and back:** the button is dark while the castle starts and lit when it stands. No pause menu without the window's focus. No hearts, notice, line of chat or bag: each is sent or opened once and must not show. Escape leads back.
- **A world:** opening one ends the castle. The same four things must show there, and Escape opens the usual menu. Left out in the whole pack.
- **A killed castle:** its process is ended by force while the player is in it. The title comes, with a reason.
- **With `--press-accept`:** the castle is the one that Wicket starts by itself. "Try again" starts another after a killed one, and switching off ends it while it starts. At the end the game itself is killed while its castle stands, and nothing of the castle may be left.
