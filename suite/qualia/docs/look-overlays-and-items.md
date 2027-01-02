---
title: "Qualia Client Looks: Overlays, Fleece, Glow, Items & Config"
summary: "Entity overlays, a sheep's fleece, client glow colour, particles, name tags, item model overrides, EntityJS texture helpers, and qualia-client.toml."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/qualia/schemas/look.schema.json
  - suite/qualia/src/main/java/dev/acemagex/qualia/client/**
depends_on:
  - suite/qualia/docs/look-tints.md
---
# Qualia Client Looks: Overlays, Fleece, Glow, Items & Config

## Overlays

| Key | Meaning |
|---|---|
| `when` | Optional |
| `texture` | The full path of a texture drawn over the model, `mypack:textures/entity/cow_moonlit.png`, laid out like the mob's own texture (the same UV map and size), transparent where nothing should show. It is not checked to exist: a missing one draws the game's magenta and black check |
| `render` | `cutout` (the default; hard edges, as a sheep's wool), `translucent` (soft, partly see-through) or `emissive` (full-bright, as a spider's eyes: shines in the dark) |

An overlay is drawn by one layer Qualia adds to every living renderer, so it reaches what a layer reaches: vanilla's mobs, the player, Alex's Mobs and most mods' mobs; not GeckoLib mobs or EntityJS creatures. **A texture fits one model's UV map:** a cow's overlay fits a cow and a mooshroom, not a pig, so put mobs that share a model in one file, each model with its own texture.

## Fleece

A sheep's wool is a second, fatter model around its body. Tints don't reach it, and an overlay lies under it, so it has an entry of its own (since 0.13.0):

<!-- schema: look -->
```json
{ "format": 1, "quale": "mypack:fineness", "on": { "entities": ["minecraft:sheep"] },
  "fleece": [
    { "when": { "exactly": "poor" }, "colourise": { "paler": 8 } },
    { "when": { "exactly": "fine" }, "colourise": { "paler": -6 }, "thicker": 1 } ] }
```

| Key | Meaning |
|---|---|
| `when` | Optional |
| `colourise` | Optional (since 0.13.1; `colorize` is read too): shifts the one colour that the game multiplies the wool by, so the fleece changes as a whole ([below](#the-wools-colour)) |
| `texture` | Optional: the full path of a texture laid out like the game's `sheep_fur.png` (64 by 32, or a multiple). One that doesn't exist leaves its entry out, with a warning in the log; the rest of the file stays |
| `thicker` | Optional (since 0.13.1): how many pixels further than the game's the wool stands out, above 0 and at most 2. Each part grows about its own middle. The wool around the head grows by 0.7 at most, so the face stays free, and that of the legs by 0.4. What the sheep can be hit by stays |

- **An entry has at least one** of `colourise`, `texture` and `thicker`.
- **The first entry that holds wins,** across files too. With none, the sheep has the game's own wool.
- **The dye stays:** the game multiplies the texture by the wool's colour, also for a sheep named `jeb_`. So draw a texture in light greys: nothing gets brighter than that colour. A texture's own light and dark make the wool look patchy on a white sheep and hardly show on a black one; for a grade, `colourise` is the better means.
- **Holes have hard edges:** a pixel under a tenth opaque is left out, and the body shows through.
- **A shorn sheep** has no wool to draw, and no colour either. The outline of an invisible glowing sheep follows the texture and the thickness.
- **It reaches** every mob whose renderer uses the game's wool layer (`SheepFurLayer`), if the file names it: Twilight Forest's `twilightforest:bighorn_sheep` has that layer too (read in its source, not tried). On others the entry does nothing.
- **It costs** three short lookups for each woolly sheep drawn. The one for the colour takes longest, 236 ns with its sum. Nothing more is drawn: a thicker wool takes the place of the game's, and its model is made once. With the one lookup of 0.13.0, fifty sheep in view with a third of each grade took 0.016 ms a frame more than fifty without any (one run on a desktop, 2027-01-01, `prototypes/fleece-look`).

### The wool's colour

`colourise` holds one or more of four numbers, each from -100 to 100. 0, or none, changes nothing. For a grade `paler` alone does.

| Key | Meaning |
|---|---|
| `paler` | Towards a dull, light grey, as worn wool of every dye fades; white turns cream. Below 0: away from it, so that the dye grows deeper and fuller, and white cleaner. Done before the others |
| `lighter` | Hundredths of the way from black to white. Below 0: darker |
| `richer` | By how many hundredths the colour grows more colourful. -100 is grey. White, grey and black wool have next to no colour to change |
| `warmer` | Towards yellow and orange, as old wool turns. Below 0: towards blue. The darker the wool, the less it does, so black stays black |

- **It starts from the sheep's own colour:** its dye, or what the rainbow of a sheep named `jeb_` shows at this moment.
- **The same number looks like the same step on every dye.** The sums are done in a colour space made for that (OKLab). Yellow is the exception below 0: its wool is nearly as full already as a screen can show, so `paler` deepens it about half as much. A colour that a screen cannot show so full is less full, never of another hue. White wool has room for 7 more `lighter`; past that it is pure white.
- **`lighter` is no grade:** better wool would be paler on every dye but white, and a worn white sheep grey.

## Glow

| Key | Meaning |
|---|---|
| `when` | Optional |
| `colour` | Optional `"#RRGGBB"`. With none the outline keeps the game's colour: the scoreboard team's, white with no team |

The client glow draws the game's outline around the mob, seen through walls. It reaches every mob whose renderer asks whether a mob glows, GeckoLib mobs and EntityJS creatures included. It follows a value change one tick late.

**Beside the server's glowing effect** (an effect file giving `minecraft:glowing`, [What a quale does](effects-attributes.md)): the outline is drawn when either says so; the client glow never hides the server's. Its colour is the look file's `colour` whenever a glow entry with a colour holds, even when the server's glow holds too; otherwise the game's.

| | The server's glow (an effect file) | The client glow (a look file) |
|---|---|---|
| Who sees it | every player | every client with the resource pack |
| What it is | a mob effect: saved with the mob, seen by server scripts and mods, removed by `/effect clear` until the next reconcile | nothing in the game: no effect, nothing saved, nothing a server sees |
| Colour | the team's, white with none | the entry's `colour`, or the team's |

Use the look file for look ("a strong cow shines gold"); the effect file only when the glow must be part of the game.

## Particles

A particle entry is an effect file's particle entry without `on_gain` (a client sees values, not the writes that set them): `particle` (as data writes one; a bare ID is read as `{"type": id}`), `when`, `every` (ticks, at least 1), `count`, `spread` and `speed`. Each client spawns them itself for mobs within `particle_distance` blocks of its camera, bursts spread over ticks by the mob's id, at most one pass per game tick (none while the game is paused or its tick rate frozen); nothing crosses the network. The player's Particles setting may drop some: flavour, never a signal. They reach every mob, whatever its renderer.

## Name

| Key | Meaning |
|---|---|
| `when` | Optional |
| `text` | A Minecraft JSON text component, such as `{"translate": "mypack.look.silver_cow"}` or `{"text": "Silver Cow"}`. Unlike a quale file's `name` (where a bare string is a translation key), a bare string here is literal text |
| `show` | `looked_at` (the default: while the mob is under the crosshair, as a named mob's tag) or `always` (whenever the tag would be drawn) |

The tag shows only where the game itself would show a named mob's tag, because Qualia copies the game's own checks, case for case: in range, visible to the player, and allowed by the team's name-tag rule. For a mob on a team, the team's rule decides, as it does in the game; the checks for the HUD being hidden (F1), the camera entity and a mob carrying a rider apply only to a mob on no team (and to the player's own tag). **A mob a player has named keeps its name.**

## Items: a model by value

An item has no look file. Qualia registers one **item property** per item quale, named by the quale's ID, which an item model's `overrides` read like any vanilla property:

| Property | Reads |
|---|---|
| `<quale id>`, for every quale that lists `item` | the stack's value as the shape reads it: a percentage 0 to 100, a level's position from 1 (a stored 2 reads 2), a number's value, a label set's size; the default's reading when none is stored |
| `<quale id>/<label>`, for each label of a labels quale | 1 when the stack has that label, 0 when not |

This is `assets/minecraft/models/item/iron_ingot.json`: vanilla's own model, with an override added.

<!-- schema: none: vanilla item model with overrides (not a Qualia data file) -->
```json
{ "parent": "minecraft:item/generated", "textures": { "layer0": "minecraft:item/iron_ingot" },
  "overrides": [ { "predicate": { "mypack:purity": 90 }, "model": "mypack:item/fine_iron_ingot" } ] }
```

An override matches when the property is at or above its number, and the last matching override wins. For an undeclared quale, before the definitions arrive, or with `look = false`, every property reads negative infinity, so no override matches and the plain model shows. Properties are registered when the definitions arrive and stay for the session. There is no tint by value for items.

## EntityJS creatures: the script reads the value

EntityJS creatures are drawn by GeckoLib's renderer, which no look file's tint or overlay reaches. Their startup scripts already choose a texture, layer or model per entity each frame; since 0.6.0 they can read the quale there through the read-only `Qualia` object in startup and client scripts ([Qualia in scripts](scripts.md)):

```js
// startup_scripts: EntityJS's registry event
builder.textureResource(entity => (typeof Qualia !== 'undefined' && Qualia.test(entity, "mypack:coat", "has", "silver"))
    ? "mypack:textures/entity/moth_silver.png" : "mypack:textures/entity/moth.png")
```

A look file's glow, particles and name reach such a creature as any other mob.

## The client config

`config/qualia-client.toml`, on each player's machine; a saved edit applies within a second, with no restart, except `mixins`:

| Key | Default | What it turns off |
|---|---|---|
| `look` | `true` | Every look mechanism at once; item models fall back to their plain model. The tooltip fix for zero bonuses ([What a quale does](effects-attributes.md)) is not look and stays |
| `tint` | `true` | `false`: no tint of any mode, no recoloured texture, no stand-in. 0.6's `"model"`, `"wash"` and `"off"` are corrected to `true` at the first load, the old file kept in a `.bak` (set `false` again if you had `"off"`) |
| `recolour` | `true` | The texture route, for every mode: `false` sends every `multiply` by the colour route (so the models that drop the colour and the tiger go untinted) and draws `colourise` and `hue_shift` as their stand-ins |
| `glow`, `particles`, `overlays`, `names`, `fleece` | `true` | Each one |
| `particle_distance` | `32` | Blocks from the camera beyond which look-file particles spawn nothing (0 to 512) |
| `recipe_viewer` | `true` | The EMI plugin: the mark on recipes that demand or keep a quale, and the info pages for graded items. `false` registers nothing at EMI's next reload. The item tooltip's demand lines stay. `/qualia look status` does not report this setting |
| `mixins` | `true` | The hard switch, for a crash in Qualia's client mixins: `false` stops all four from being applied at all, from the next start. No tint, no client glow and no other fleece are then drawn; overlays, particles and names still are |

**Editing the file while the game runs.** The game watches the file and reads it again whenever it changes on disk. If it reads it while it is only half edited (an editor that saves as you type, or a value saved half typed, such as `recolour = f`), the file does not parse, and NeoForge does not keep your edit: it copies the broken file to `qualia-client-1.toml.bak` (the newest backup is always `-1`, older ones move up to `-5`), writes the file again with every default, and the game goes on with the defaults. Nothing crashes; your change is simply gone, and it is in the newest `.bak` if you want it. So finish the whole edit, then save once; if a setting snaps back, open the file, make the edit again and save. The `.bak` files are NeoForge's backups and can be deleted.

## `/qualia look`

A client command, run with no server permission and in multiplayer; each form returns a number.

| Command | Says |
|---|---|
| `/qualia look list` | the look files bound to this world's definitions, with their quale and mobs |
| `/qualia look refused` | each refused file with its reason |
| `/qualia look status` | one fact per line, each with a plain label, under six headings: the settings; the mixins (on or off at game start and why, which applied, which handlers have run); the recoloured textures ("recoloured textures held now", "recoloured pixels held now", "recoloured textures made since the game started", "recoloured textures released since the game started", "recolours deferred by the budget since the game started", the slowest recolour, any that failed with the reason); what has drawn since the last resource reload; anything switched off after an error; and the look files bound and refused |
| `/qualia look at` | for the mob under the crosshair: the files that name it, what holds now, its fleece, its texture mode and whether its texture was recoloured (with the location, or why not, and its stand-in), how its tint was drawn in the last frame (not needed: the texture was recoloured; by the colour route; the wrap did not run; no tint wanted) or why it was not reached |
| `/qualia look recipe <id>` | since 0.8.1, for a recipe ID: whether this client holds the recipe (its type and serializer), and, from the EMI plugin's last reload, its demands in the index (each with its item or fluid), whether it gets a mark, whether the marks could read the recipes' slot bounds, and every EMI recipe backed by it with its EMI ID (search EMI for that) and category ([Qualia in recipes](recipes.md)); 1 if the client holds it |

## When something fails

Every piece fails to "drawn as vanilla draws it", logs once, and says so in `/qualia look status`: a tint, recolour, glow or fleece error switches that mechanism off for the session (a texture that cannot be recoloured is named once in the log and gets the stand-in); a layer error stops Qualia's layer for that mob type; a particle error stops that file's particles; an item property that cannot answer reads negative infinity. A broken file is refused, named, and the others load.
