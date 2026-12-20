# How a quale looks

For a pack maker. Since 0.6.0 a quale can change how the mobs that carry it look, on each player's client: a tint of the mob's own texture, overlay textures drawn over it, a coloured outline, particles and a name tag. Items look by value through their models. All of it is client-side: nothing is saved on the mob, nothing crosses the network, and a player who removes the pack's resource pack sees the mobs plain. The design record, with the reasons behind each choice, is [api-sketch-0.6.md](api-sketch-0.6.md), and for 0.7.0's tint [api-sketch-0.7.md](api-sketch-0.7.md).

**Coming from 0.6:** in 0.7.0 the tint key `by` is gone (a look file that still has it is refused, with a hint), `tint` in the client config is simply on or off (`true` or `false`), and there is no wash: Qualia tints a copy of the mob's texture where it can, and the colour passed to the model where it cannot.

## The look file

A **look file** sits in a **resource pack**, not a data pack: `assets/<namespace>/qualia/look/<path>.json` (in Faetouched, `minecraft/kubejs/assets/`, which KubeJS loads as a resource pack on every client). It says how one quale looks on the mobs it names:

<!-- schema: look -->
```json
{
  "format": 1,
  "quale": "mypack:coat",
  "on": { "entities": ["minecraft:cow", "minecraft:mooshroom"] },
  "tint":      [ { "when": { "has": "silver" }, "colour": "#C8CCD8" } ],
  "overlays":  [ { "when": { "has": "moonlit" }, "texture": "mypack:textures/entity/cow_moonlit.png", "render": "emissive" } ],
  "glow":      [ { "when": { "has": "moonlit" }, "colour": "#A0B8FF" } ],
  "particles": [ { "when": { "has": "moonlit" }, "particle": { "type": "minecraft:dust", "color": [0.7, 0.8, 1.0], "scale": 0.6 }, "every": 10, "count": 1 } ],
  "name":      [ { "when": { "has": "silver" }, "text": { "translate": "mypack.look.silver_cow" } } ]
}
```

| Key | Meaning |
|---|---|
| `format` | 1 |
| `quale` | The quale every entry's `when` tests. It must list `entity` among its carriers |
| `on` | `{"entities": [...]}`: entity types and `#tags`. Nothing else: an item's look is its model (below) |
| `tint`, `overlays`, `glow`, `particles`, `name` | Optional lists, at least one. Each entry is described below |

- **`when`** is the effect files' test: one of `at_least`, `at_most`, `exactly`, `has` or `lacks`, read by the quale's shape ([What a quale does](effects.md)). With no `when`, an entry applies whenever the mob **stores** a value of the quale, so a mob nobody gave a value stays plain.
- **Colours** are written `"#RRGGBB"`. A particle's own options keep vanilla's form (`"color": [r, g, b]`).
- **Several files may name one mob or one quale.** Each list is gathered across files in file ID order, then entry order: every overlay that holds is drawn, in that order; tints multiply channel by channel (a silver tint and a pale one give a paler silver); the first glow and the first name that hold win.
- An unknown key is refused, and so is a file in the `minecraft` or `qualia` namespace. Every refusal names the file, in the log and in `/qualia look refused`; the other files load.

**When it loads.** At every resource reload (start-up, F3+T) each file is read for its form. When a world's definitions arrive (joining, or a server's `/reload`), each file is checked against them: its quale, its `when` tests and its particles. A file that fails is left out with one log line until the next change. Before any definitions arrive no look file applies. Entity tags are the server's, synced to the client.

## Tint

| Key | Meaning |
|---|---|
| `when` | Optional |
| `mode` | `multiply` (the default), `colourise` or `hue_shift`: [which mode do I want](#which-mode-do-i-want) |
| `colour` | `"#RRGGBB"`. With `multiply` the mob's texture is multiplied by it: white leaves it as it is, `#C8CCD8` greys and cools it, and nothing gets lighter. With `colourise` the texture is dressed in it. Required for both; optional for `hue_shift`, where it is only the stand-in (below) |
| `degrees` | For `hue_shift` only, and required there: a whole number from -360 to 360, read modulo 360 (-170 is 190) |

`"colorize"` is refused with a hint: every word in a look file is spelt the British way, as `colour` is.

A tint is drawn on the mob's **base model**, by two small client mixins on the calls that draw it. It does not reach the mob's layers: a sheep's wool, a saddle, armour, a spider's eyes, a mooshroom's mushrooms and a villager's clothes keep their own colours.

**How a tint is drawn.** Qualia picks the route itself:

- **The texture route, first.** When the renderer asks the game's living renderer for the mob's render type, Qualia hands it a copy of the mob's texture already multiplied by the tint (and recoloured by a winning `colourise` or `hue_shift`, in the same copy). The model then draws an ordinary texture once, so the tint shows whatever the model does with its colour: vanilla's mobs, the player, the models that ignore the colour they are passed (about 49 of Alex's Mobs' 122, among them the kangaroo, the crocodile, the moose and the seal), and Alex's Mobs' tiger, whose renderer always skips the game's usual draw call (the texture route reaches it except while it is stealthed, when its renderer stops asking for its render type).
- **The colour route, its stand-in.** Where no copy is made, Qualia multiplies the colour the game passes to the model instead. That reaches every model that passes its colour on; not one that ignores it, and not a renderer that skips the call.
- **Never both:** a mob whose texture was recoloured gets no colour multiply on top.

A copy is made in the frame the mob is first drawn with that texture and colour, when the frame's budget has room (4 textures or 262,144 pixels a frame); past the budget it waits a frame or two, and the colour route stands in meanwhile, so a mob whose model ignores its colour, or whose renderer skips the call, is drawn plain for those frames. No copy is made, and the colour route stands in for as long as that lasts, for a downloaded skin (no resource behind it to read), another mod's live texture, a texture whose `.mcmeta` asks for `blur` or `clamp`, one over 4,194,304 pixels, a cache full of textures in use, a renderer that never asks for its render type, or with `recolour = false`. Made copies are kept (up to 256 textures and 4,194,304 pixels) and released when you leave a world or reload resources.

| Mob | Tint |
|---|---|
| Vanilla mobs and the player | By the texture; a player's downloaded skin by the colour route (players' models pass their colour on) |
| Most Alex's Mobs | By the texture, the models that ignore their colour and the tiger included. No tint for a renderer that asks for neither (by their 1.22.9 source the farseer and the underminer skip the usual call; whether they ask for their render type is unread) or for the tiger while stealthed |
| GeckoLib mobs and EntityJS creatures. In Mowzie's Mobs 1.8.2 the bluff, the umvuthana and their kin, the sculptor and Umvuthi are GeckoLib mobs; its other mobs (the lantern, the foliaath, the wroughtnaut and more) are drawn by the game's living renderer and reached like any modded mob | None: their renderers are not the game's living renderer. Glow, particles and names still reach them; an EntityJS creature's own script can choose its texture by value (below) |
| An invisible mob | Nothing from overlays. One shown see-through to a teammate keeps its tint, at the see-through opacity |

**When a tint does not show:** look at the mob and run `/qualia look at`. Its texture line says whether the texture was recoloured and, if not, why: fix that reason where you can. Its tint line then says how the tint was drawn: "not needed: the texture was recoloured" is the texture route; "by the colour route" with no visible tint means the model ignores its colour and its texture could not be recoloured (Qualia cannot see that a model ignores the colour, so it cannot warn); "the wrap did not run: its renderer skips the wrapped call" means only the texture route reaches that mob (the same line names the other two causes: the wrap off after a failure, which `/qualia look status` shows as "off: the tint", or its injector not applied, which it shows as "tint handler has run: no"); "not reached" says why and names the renderer's class. A renderer that draws extra models of its own beside the base model may leave those parts untinted: by its source, Alex's Mobs' murmur draws its head and neck that way (white under 0.6's colour route; under the texture route unchecked).

**Under shader packs** a tint by the texture route is an ordinary texture and shows whatever the pack does; one by the colour route may look different or vanish, since whether a shader pack multiplies the texture by the vertex colour is up to the pack. A recoloured texture of any mode has no normal or specular maps of its own, so a shader pack with a PBR resource pack draws every mob tinted by its texture flat (0.6's colour route kept their maps for a `multiply`).

### Which mode do I want

The same cow with `#3A7BD5` (a mid blue) and 190 degrees:

| | `multiply` | `colourise` | `hue_shift` |
|---|---|---|---|
| What it does | Multiplies each pixel by the colour: the texture darkened toward it | Throws away the texture's colours and keeps its shading, dressed in the colour: a middle-grey pixel becomes exactly the colour, black stays black, white stays white | Turns every pixel's hue by `degrees`, keeping its saturation and lightness: greys, black and white never change |
| The cow's dark brown | near black | dark blue | dark grey-blue |
| Its white patches | mid blue | pale blue | still white |
| Reaches | The base model of every mob whose renderer asks the game's living renderer for its render type (the models that drop the colour and the tiger included); the colour route where the texture cannot be recoloured | The same mobs; where the texture cannot be recoloured, its stand-in by the colour route | As `colourise` |
| Costs | A multiplied copy of the texture per colour, as `colourise` | A recoloured copy of the texture per colour: read and made in the frame the mob is first drawn when the budget has room (4 textures or 262,144 pixels a frame; past that the colour route stands in for a frame or two), then kept, up to 256 textures and 4,194,304 pixels | As `colourise`, per number of degrees |

- **A player's own skin is never recoloured, it gets the colour route.** A downloaded skin has no resource behind it to read again; players' models pass their colour on, so a `multiply` still shows on it, and a `colourise` or `hue_shift` shows its stand-in. The default skins (Steve, Alex and the rest) are resources and are recoloured.
- **A layer keeps its own colours** (wool, armour, a slime's shell), whatever the mode.
- **The stand-in.** Wherever a texture cannot be recoloured (the cases under [Tint](#tint)), a `colourise` or `hue_shift` entry's `colour` is drawn by the colour route instead, multiplied with the multiplies that hold: it reaches the models that pass their colour on, not those that drop it, nor the tiger. A `hue_shift` with no `colour` has no stand-in: the texture is drawn as it is. `/qualia look at` says which happened, and why.
- **Several entries:** every `multiply` that holds multiplies with the others; of the `colourise` and `hue_shift` entries that hold, the first wins (in file then entry order), and the multiplies are made into the same copy of the texture.

## Overlays

| Key | Meaning |
|---|---|
| `when` | Optional |
| `texture` | The full path of a texture drawn over the model, `mypack:textures/entity/cow_moonlit.png`, laid out like the mob's own texture (the same UV map and size), transparent where nothing should show. It is not checked to exist: a missing one draws the game's magenta and black check |
| `render` | `cutout` (the default; hard edges, as a sheep's wool), `translucent` (soft, partly see-through) or `emissive` (full-bright, as a spider's eyes: shines in the dark) |

An overlay is drawn by one layer Qualia adds to every living renderer, so it reaches what a layer reaches: vanilla's mobs, the player, Alex's Mobs and most mods' mobs; not GeckoLib mobs or EntityJS creatures. **A texture fits one model's UV map:** a cow's overlay fits a cow and a mooshroom, not a pig, so put mobs that share a model in one file, each model with its own texture.

## Glow

| Key | Meaning |
|---|---|
| `when` | Optional |
| `colour` | Optional `"#RRGGBB"`. With none the outline keeps the game's colour: the scoreboard team's, white with no team |

The client glow draws the game's outline around the mob, seen through walls. It reaches every mob whose renderer asks whether a mob glows, GeckoLib mobs and EntityJS creatures included. It follows a value change one tick late.

**Beside the server's glowing effect** (an effect file giving `minecraft:glowing`, [What a quale does](effects.md)): the outline is drawn when either says so; the client glow never hides the server's. Its colour is the look file's `colour` whenever a glow entry with a colour holds, even when the server's glow holds too; otherwise the game's.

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
| `look` | `true` | Every look mechanism at once; item models fall back to their plain model. The tooltip fix for zero bonuses ([What a quale does](effects.md)) is not look and stays |
| `tint` | `true` | `false`: no tint of any mode, no recoloured texture, no stand-in. 0.6's `"model"`, `"wash"` and `"off"` are corrected to `true` at the first load, the old file kept in a `.bak` (set `false` again if you had `"off"`) |
| `recolour` | `true` | The texture route, for every mode: `false` sends every `multiply` by the colour route (so the models that drop the colour and the tiger go untinted) and draws `colourise` and `hue_shift` as their stand-ins |
| `glow`, `particles`, `overlays`, `names` | `true` | Each one |
| `particle_distance` | `32` | Blocks from the camera beyond which look-file particles spawn nothing (0 to 512) |
| `recipe_viewer` | `true` | The EMI plugin: the mark on recipes that demand or keep a quale, and the info pages for graded items. `false` registers nothing at EMI's next reload. The item tooltip's demand lines stay. `/qualia look status` does not report this setting |
| `mixins` | `true` | The hard switch, for a crash in Qualia's client mixins: `false` stops all three from being applied at all, from the next start. No tint and no client glow are then drawn; overlays, particles and names still are |

**Editing the file while the game runs.** The game watches the file and reads it again whenever it changes on disk. If it reads it while it is only half edited (an editor that saves as you type, or a value saved half typed, such as `recolour = f`), the file does not parse, and NeoForge does not keep your edit: it copies the broken file to `qualia-client-1.toml.bak` (the newest backup is always `-1`, older ones move up to `-5`), writes the file again with every default, and the game goes on with the defaults. Nothing crashes; your change is simply gone, and it is in the newest `.bak` if you want it. So finish the whole edit, then save once; if a setting snaps back, open the file, make the edit again and save. The `.bak` files are NeoForge's backups and can be deleted.

## `/qualia look`

A client command, run with no server permission and in multiplayer; each form returns a number.

| Command | Says |
|---|---|
| `/qualia look list` | the look files bound to this world's definitions, with their quale and mobs |
| `/qualia look refused` | each refused file with its reason |
| `/qualia look status` | one fact per line, each with a plain label, under six headings: the settings; the mixins (on or off at game start and why, which applied, which handlers have run); the recoloured textures ("recoloured textures held now", "recoloured pixels held now", "recoloured textures made since the game started", "recoloured textures released since the game started", "recolours deferred by the budget since the game started", the slowest recolour, any that failed with the reason); what has drawn since the last resource reload; anything switched off after an error; and the look files bound and refused |
| `/qualia look at` | for the mob under the crosshair: the files that name it, what holds now, its texture mode and whether its texture was recoloured (with the location, or why not, and its stand-in), how its tint was drawn in the last frame (not needed: the texture was recoloured; by the colour route; the wrap did not run; no tint wanted) or why it was not reached |
| `/qualia look recipe <id>` | since 0.8.1, for a recipe ID: whether this client holds the recipe (its type and serializer), and, from the EMI plugin's last reload, its demands in the index (each with its item or fluid), whether it gets a mark, whether the marks could read the recipes' slot bounds, and every EMI recipe backed by it with its EMI ID (search EMI for that) and category ([Qualia in recipes](recipes.md)); 1 if the client holds it |

## When something fails

Every piece fails to "drawn as vanilla draws it", logs once, and says so in `/qualia look status`: a tint, recolour or glow error switches that mechanism off for the session (a texture that cannot be recoloured is named once in the log and gets the stand-in); a layer error stops Qualia's layer for that mob type; a particle error stops that file's particles; an item property that cannot answer reads negative infinity. A broken file is refused, named, and the others load.
