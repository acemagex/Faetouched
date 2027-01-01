---
title: "Qualia Client Looks: File Format & Tint Modes"
summary: "Schema-validated resource-pack format for Qualia look files and cached texture tint modes (multiply, colourise, hue_shift)."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/qualia/schemas/look.schema.json
  - suite/qualia/src/main/java/dev/acemagex/qualia/client/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# How a quale looks

For a pack maker. Since 0.6.0 a quale can change how the mobs that carry it look, on each player's client: a tint of the mob's own texture, overlay textures drawn over it, a sheep's fleece, a coloured outline, particles and a name tag. Items look by value through their models. All of it is client-side: nothing is saved on the mob, nothing crosses the network, and a player who removes the pack's resource pack sees the mobs plain.

**Coming from 0.6:** in 0.7.0 the tint key `by` is gone (a look file that still has it is refused, with a hint), `tint` in the client config is simply on or off (`true` or `false`), and there is no wash: Qualia tints a copy of the mob's texture where it can, and the colour passed to the model where it cannot.

## The look file

A **look file** sits in a **resource pack**, not a data pack: `assets/<namespace>/qualia/look/<path>.json` (for example under `kubejs/assets/`, which KubeJS loads as a resource pack on every client). It says how one quale looks on the mobs it names:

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
| `on` | `{"entities": [...]}`: entity types and `#tags`. Nothing else: an item's look is [its model](look-overlays-and-items.md#items-a-model-by-value). **An entity type that is not registered refuses the whole file**, the other mobs in it too: give each optional mod's mobs a look file of their own |
| `tint`, `overlays`, `glow`, `particles`, `name`, `fleece` | Optional lists, at least one. Tints are described below, the others under [overlays, fleece, glow and items](look-overlays-and-items.md) |

- **`when`** is the effect files' test: one of `at_least`, `at_most`, `exactly`, `has` or `lacks`, read by the quale's shape ([What a quale does](effects-attributes.md)). With no `when`, an entry applies whenever the mob **stores** a value of the quale, so a mob nobody gave a value stays plain.
- **Colours** are written `"#RRGGBB"`. A particle's own options keep vanilla's form (`"color": [r, g, b]`).
- **Several files may name one mob or one quale.** Each list is gathered across files in file ID order, then entry order: every overlay that holds is drawn, in that order; tints multiply channel by channel (a silver tint and a pale one give a paler silver); the first glow, the first name and the first fleece that hold win.
- An unknown key is refused, and so is a file in the `minecraft` or `qualia` namespace. Every refusal names the file, in the log and in `/qualia look refused`; the other files load.

**When it loads.** At every resource reload (start-up, F3+T) each file is read for its form. When a world's definitions arrive (joining, or a server's `/reload`), each file is checked against them: its quale, its `when` tests and its particles. A file that fails is left out with one log line until the next change. Before any definitions arrive no look file applies. Entity tags are the server's, synced to the client.

## Tint

| Key | Meaning |
|---|---|
| `when` | Optional |
| `mode` | `multiply` (the default), `colourise` or `hue_shift`: [which mode do I want](#which-mode-do-i-want) |
| `colour` | `"#RRGGBB"`. With `multiply` the mob's texture is multiplied by it: white leaves it as it is, `#C8CCD8` greys and cools it, and nothing gets lighter. With `colourise` the texture is dressed in it. Required for both; optional for `hue_shift`, where it is only the stand-in (below) |
| `degrees` | For `hue_shift` only, and required there: a whole number from -360 to 360, read modulo 360 (-170 is 190) |

The American `color` and `"colorize"` are read as `colour` and `"colourise"` (since 0.9.2); a file that gives both spellings of one key is refused.

A tint is drawn on the mob's **base model**, by one small client mixin, with two wraps on the calls that draw it. It does not reach the mob's layers: a sheep's wool (it has [an entry of its own](look-overlays-and-items.md#fleece)), a saddle, armour, a spider's eyes, a mooshroom's mushrooms and a villager's clothes keep their own colours.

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
