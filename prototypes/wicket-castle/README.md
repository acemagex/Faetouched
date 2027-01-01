# Wicket's castle: the first draft

A script that builds the castle of Wicket's loading picture out of Minecraft's blocks, from the numbers of the picture itself (`suite/wicket/.../picture/Painting.java`), and writes it as ready-made, ready-lit chunks. It also draws the result without the game, so the look can be judged beside the painting at once.

**The file counts, not the script.** Once somebody has changed the castle in the game and saved it (`/wicket castle save`), running this again would only bring the draft back.

```bash
node prototypes/wicket-castle/build.js --zip suite/wicket/src/main/resources/wicket/castle.zip
```

| File | What it does |
|---|---|
| `eye.js` | The place from which the real castle looks like the painted one, and the way from a painted pixel to a place in the world |
| `castle.js`, `hall.js` | The land, the castle and the moon; the hall behind the gate |
| `flight.js` | `castle.json`: the gate, and the way of the eye from the picture to the player. It stops the build if a block stands in that way |
| `light.js`, `anvil.js` | The light by the game's rules, and the region files in one ZIP |
| `draw.js` | A ray drawer that uses the game's own models and textures |

## Pictures

They need the game's `assets/minecraft` (blockstates, models, textures) unpacked in a folder outside git, `local/temp/mc/assets/minecraft` unless `--assets` names another. They are drawn into `local/temp/castle`, or where `--to` says.

```bash
node prototypes/wicket-castle/build.js --look far --painting <a picture of the waking screen, 1280x720>
node prototypes/wicket-castle/build.js --look way4,way6.8,short0 --open --size 800x450
```

Views: `far` (the eye of the painting; with `--painting` also `both.png` and `mixed.png`, the one over the other), `near`, `gate`, `side`, `back`, `arrive`, `hall`, `nave`, and `way<second>` or `short<second>` for a moment of the flight. The light that Wicket draws around the moon is not in them. `--open` opens the gate, as it stands in the castle, `--fine` draws four rays to a pixel.

The drawer knows sky light, block light and fog, but no soft corners, no clouds and no reflections: the game looks richer.

## Checks

- Every block's name is looked up in `reference/dumps/block.txt`; an unknown one stops the build. All are Minecraft's own, since Wicket also runs without the pack.
- The way of the eye is walked in steps of a hundredth of a second with 0.6 blocks to every side.
- Nothing stands where the gate's leaves turn.
