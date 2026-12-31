# Wicket on the title

Tries [Wicket](../../suite/wicket/docs/index.md) in a hidden, muted test client: what stands on the title, the page with Minecraft's terms, the way into the castle and back. And it measures what the castle's own Java settings save.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Scene` plays the trial and takes the pictures, `Lent` hands Wicket a server that is already allowed to run, `WicketLook` tells the runner about that server. |
| `run.js` | Compiles the mod, starts the client and the server, measures their memory, judges. |

## Steps

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket: the castle's Java settings" -- node tools/headless-test.js whole --what "Wicket: the castle's Java settings" --minutes 20 -- node prototypes/wicket-title/run.js server`
3. The same with `--minutes 10` and `run.js`, or `--minutes 20` and `run.js pack` for a copy of the whole pack.

Results and pictures go to `~/faetouched-wicket-title/`, or the folder given with `--work`.

## Nobody says yes here

Wicket starts its castle only after a player has accepted Minecraft's terms on its page. This trial looks at that page and leaves it with Escape. It never presses "accept", presses no other key there, and writes no `eula.txt`; its last check looks for one.

So the castle that Wicket starts by itself isn't tried here. `Lent` gives Wicket a server of `tools/headless-test.js` in its place, with the castle's room and Java settings. The real start, and a game that is killed while its castle stands, need a player.

## The parts of the scene

- **Switch off:** nothing on the title, no folder, no process.
- **Too little memory:** more is asked for than any computer has. The title comes, with a reason.
- **The terms:** the page comes before any start, fits at two sizes of letters, and Escape leads to the ordinary title.
- **In and back:** the button is dark while the castle starts and lit when it stands. No pause menu without the window's focus. Escape leads back.
- **A world:** opening one ends the castle, and Escape there opens the usual menu. Left out in the whole pack.
- **A killed castle:** its process is ended by force while the player is in it. The title comes, with a reason.
