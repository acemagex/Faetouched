# Tendon

Fits a creature to the ground it walks on (`tendon`, package `dev.acemagex.tendon`, version 0.3.1). After a creature's animation has played, the body sinks until the lower foot reaches, each knee bends so its foot stands on what is under it, a planted foot is held where it landed, the hop up a block is eased, and an arm folds out of the way when its hand would go into the ground or a step. In a run on all fours the hands stand on the ground as feet do, and the body leans with the slope. Only what is drawn changes: hits, damage and paths stay as they are. The design is [the plan](../../knowledge/proposals/ik-mod.md) (B-214); this is its stage 1.

**Standalone:** it requires NeoForge and Minecraft and names no other suite mod, Heddle included (`standalone` in `tools/suite.js`). GeckoLib is optional; without it there is nothing to fit. It does its work on the player's computer, registers nothing and sends nothing, so a server may have it or not.

| What it holds | Where |
|---|---|
| A creature's file, `assets/<namespace>/tendon/<name>.json`, with a JSON Schema | [Data files](docs/data-formats.md) |
| The limb solver, the smoothing, the walker and the fit of a file to a model: plain Java that names no game class | `core/` |
| The creatures in view, the ground read from block shapes, the timer, the debug drawing, the commands, `config/tendon-client.toml` | `client/` |
| The GeckoLib hook | `compat/geckolib/client/` |
| The public surface, empty so far | `api/` |

## Commands

All on the player's own computer, for anyone.

| Command | What it does |
|---|---|
| `/tendon on`, `/tendon off` | Fits creatures, or leaves them as they are animated, until the game is restarted: to compare the two |
| `/tendon show on`, `/tendon show off` | Draws each leg's bones and the ground each foot was fitted to: green planted, yellow in the swing, red where the leg is too short, blue where an arm gives way; a hand that carries weight is drawn as a foot |
| `/tendon record start`, `/tendon record stop` | Counts how the fitted creatures' feet stand, then writes it to `tendon-records/` in the game's folder: how often a planted foot hangs or sinks, how far it slides, the fastest moves, and the time a frame takes. A walk can be judged from it without watching. Compare one record with another, not with the tests' tables: it takes the mod's own word for which foot is planted |
| `/tendon cost` | The time Tendon takes in a frame |

## How a drawing goes

1. GeckoLib plays the animation into the model's bones, draws the top bone and calls each render layer for it. Tendon's layer is one of them, added through GeckoLib's `CompileRenderLayers` event.
2. `Creatures.fit` reads the bones, works out where the model stands (`Frames`), and asks the creature's `Walker`.
3. The walker changes the pose and the bones are written back, before any bone under the top one is drawn.
4. The glow and other whole-model layers draw the same bones afterwards, so they follow.

A creature is drawn more than once a frame with shaders, so the walker answers each moment of the game's clock once and gives the same answer again.

**Four traps, each with a test:**

- GeckoLib shares one model's bones among all its creatures, and leaves a bone alone next time while it is marked as changed: the mark is cleared after every write.
- JOML 1.10.5, which the game ships, gets the X turn wrong in `Quaterniond.getEulerAnglesZYX`. `Pose.angles` does it instead.
- The same JOML's `Quaterniond.rotationX` puts its numbers in the wrong places, and turned about it a body comes out mirrored. `Slope.lean` writes the quaternion itself.
- `VoxelShape.max(Axis.Y, a, b)` takes Z first, then X.

## Tests

Plain tests, run by every build: random limbs against the solver; a giant with the Leshy's legs and walk, in GeckoLib's own bone classes, walked over eight grounds and measured where GeckoLib draws its feet; the same moment drawn several times; sizes; frame rates; block shapes; and every fault a file can have. `WalkTest` prints how often a planted foot hangs on each ground, with Tendon and without.

The later model, which jogs and runs on all fours (`beast.json`, from the clips made for the game), has its own: `RunTest` moves it at its clips' speeds over the same kinds of ground (the run at 60, 144 and 240 frames a second), off cliffs, and from one gait into another at every eighth of a stride, and prints how often hands and feet are off the ground.

They do not cover what needs a running game: the layer being called, the debug drawing, real blocks and chunks, shaders, and the cost in a frame.
