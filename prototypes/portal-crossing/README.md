# Crossing a portal, seen from other mods

A hidden client walks, rides and throws things through a portal of Immersive Portals, with our fix `immersive_portals_crossing_events` on and off. It counts the two events NeoForge posts for a change of dimension, and compares where the server and the client have the player. What the fix does is in [its page](../../fixes/docs/immersive-portals.md).

| File | What it does |
|---|---|
| `mod/` | The test mod: `PortalCross` plays the scene and writes one line for each part of it, `StintScene` crosses beside a running stint, `PhotonScene` photographs Photon's effects. |
| `run.js` | Compiles the mod, makes a small game folder of its own, plays the scenes in two or three clients one after another, calls the judge. |
| `check.js` | The judge. `--self-test` plants each kind of fault in good results and wants it found, alone. |
| `check-photon.js` | The judge of Photon's scene, with a `--self-test` of its own. |

## Steps

1. Build the jars under test: `node tools/fixes.js gradle jar` and `node tools/suite.js gradle :heddle:jar :stint:jar`.
2. Try the judge and the compiler: `node prototypes/portal-crossing/check.js --self-test`, `node prototypes/portal-crossing/run.js build`.
3. Queue the clients, about two minutes each: `node tools/line.js add --what "portal crossing" -- node tools/headless-test.js client --gb 6 --what "portal crossing" --minutes 20 -- node prototypes/portal-crossing/run.js`.

`--scenes stint` plays only the crossing beside a stint. `--stint-before <jar>` adds a third client with a Stint from before pull request 356, which must show the fault mended there. `--add <jar>` plays with that jar in place of the pack's own of the same mod, e.g. a newer Photon. `--scenes photon` plays only [Photon's scene](#photons-effects-beside-portals), and needs only the jar of the fixes built. Results go to `~/faetouched-portal-crossing/runs/`, or the folder given with `--work`.

## What it needs and what it leaves alone

- 7.5 GB of free memory (a heap of 2 GB), Prism's libraries, and the pack's jars of Immersive Portals, Sodium and Cloth Config. It reads them from the instance and writes nothing there.
- The client is silent, [hidden](../../knowledge/guides/testing/hidden-clients.md) and offline, under a test name. It ends at once when the author starts their game.
- Only these few mods are loaded. The pack's other listeners are not tried here.

## The parts of the scene

- **Controls:** a command posts both events once, fix on or off. A listener that posts the event a second time is seen as a fault.
- **Crossings:** on foot there and back, on a horse, an item, the player's own ender pearl, and another mod's call into Immersive Portals' teleport.
- **Refusals,** by a listener that cancels the event: a player on foot, a rider, an item, and the thrower of a pearl. The player must be at the same place on both sides afterwards, and a rider must still be able to steer away.
- **Beside a stint,** one on blocks and one on an entity: after each move the server's list of holders and the client's records must agree, a change made while somebody else holds the record must arrive, and so must its end.

## Photon's effects beside portals

`node prototypes/portal-crossing/run.js --scenes photon`, two clients of about 90 seconds and a heap of 3 GB, for the fix `immersive_portals_photon`. The effect is one still green spot, photographed with it and just after it has ended; only the difference counts. The pictures are kept in the run's `shots/`. Each part fails when:

- **The fault** (fix off): a spot before the player or beyond a portal is seen, so there was nothing to mend.
- **Seen, and through a portal** (fix on): the same spots are not seen.
- **Wall:** the spot shines through a stone wall, so Photon tests against no depth.
- **Light:** one of Photon's lights doesn't make the hall lighter.
- **One on each side:** the spot beyond the portal is much brighter than alone, so it was laid down twice.
- **Behind the portal:** a spot in the player's own world shines through the portal's surface.
- **Crossed:** the player walks through, and the same effect is gone or not seen.
- **A world that ends:** the client is told the nether is gone, and the engine still holds its effects, or has lost the player's own.

It also counts what OpenGL refuses, and says it for the run without the fix.

**With the pack's shaders** (Iris and the shader pack chosen in the pack) the same is asked: before the player without a portal, behind a wall, beside a portal, through it, behind it. A spot in front of a portal is only looked at: Immersive Portals then lays the portal over the finished picture, and hides it.

The judge also names each kind of error that only the log with the fix holds. Run last on 2026-12-28 with Fixes 1.30.0: all 19 rows held.

Not tried: two other worlds near a portal at once, another graphics card.
