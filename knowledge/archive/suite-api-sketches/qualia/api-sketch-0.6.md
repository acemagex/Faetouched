# Qualia 0.6.0: how a quale looks (segment 8b, look), on paper

Backlog B-102 (phase 1, segment 8, second half). The sketch the brief asks for before any implementation, for the look half of the author's cut: a client-safe read for scripts (L1), an overlay layer on vanilla-style mobs (L2), particles from the client (L4), name tag text (L5), a glow outline by value on the client (L7), a true tint of the base model (L8) and an item's model by value (L9), with the colour wash (L3) kept only as L8's fallback; and the two things segment 8a left: a `number` entry's bonus in an item's tooltip on a client, and the gold base line under Apothic Attributes. **Status:** agreed by the plan's session with changes (2026-12-03), which are folded in (section 17); the build follows this text.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-qualia-effects-look-brief.md`); the research note's Look half and its menu (`reference/research/2026-12-02-phase1-quale-effects-and-look.md`); the author's cut and calls as relayed by the plan's session (the look half is L1, L2, L4, L5, L7, L8, L9; invasive code lives in Qualia; the cow's coat is 8b's) and its seven points for this sketch (2026-12-03); 8a's sketch and its section 12 ([api-sketch-0.5.md](api-sketch-0.5.md)) and 8a's report; [Qualia's contract](../../../knowledge/apis/suite-qualia.md) ("As built in 0.5.0"); this folder's pages; Heddle 0.5.0 as built. Classes read for this sketch (a researcher, 2026-12-03, `javap` from Prism's JDK on `neoforge-21.1.265-client.jar`, `-universal.jar` and `client-1.21.1-20240808.144430-srg.jar`; mod jars with `tools/jar.js`; source clones in `reference/source/` for Alex's Mobs 1.22.9, Citadel and EntityJS, with the signatures relied on checked in the installed jars): `LivingEntityRenderer.render`, `EntityRenderer.render`, `Minecraft.shouldEntityAppearGlowing`, `Entity.isCurrentlyGlowing` and `getTeamColor`, `LevelRenderer.renderLevel`, `ItemOverrides`, `ItemProperties`, `ItemColors` (patched), `AttributeUtil`, `GatherSkippedAttributeTooltipsEvent`, `RenderNameTagEvent`, `EntityRenderersEvent.AddLayers`, `LivingEntity.tick` and `detectEquipmentUpdates`; every installed mixin naming `LivingEntityRenderer` or the glow path (a `jar.js grep --all` over 300 jars); Citadel's `BasicEntityModel`, `AdvancedModelBox` and its `LevelRendererMixin`; Alex's Mobs' renderers and models; GeckoLib's `GeoEntityRenderer`; EntityJS's `KubeJSEntityRenderer` and render contexts; Sodium's `CubeMixin`; EntityCulling's `EntityCullingModBase` and `CullTask`; Apothic Attributes' main class; the texture sizes of vanilla's cow and Alex's Mobs' bison and tiger.

**Installed versions** (`reference/modlist.csv`): NeoForge 21.1.265, KubeJS 2101.7.2-build.381, EntityJS 1.5.2, GeckoLib 4.9.4, Alex's Mobs 1.22.10 with Citadel 2.7.1, Mowzie's Mobs 1.8.2, Sodium 0.8.14-beta.3, Iris 1.8.14-beta.1, EntityCulling 1.12.2, Apothic Attributes 2.11.0; Heddle 0.5.0, Qualia 0.5.0 (main).

**Marks**, as in 8a's sketch. **(choice)** is a decision this sketch makes that the brief, the cut or the contract left open; each is listed again under "Choices". **(check)** is a fact the build confirms first (`javap` or a first run) before relying on it. **(author)** is a point for the plan's session to take to the author. **[bc]** was read in bytecode or a jar for this sketch; **[note]** is cited from the research note.

## The shape in one paragraph

Qualia gains its first client code, all in one package, `dev.acemagex.qualia.client`, and its first invasive code, three small client-only mixins inside it: a wrap on the call that draws a living mob's base model, multiplying its colour (L8, the true tint), and a wrap on the game's one question "does this entity glow?" (L7), with a third on the outline's colour. Everything else uses NeoForge's events. A new kind of file in a **resource pack**, a **look file** (`assets/<namespace>/qualia/look/<path>.json`), says how one quale looks on the mobs it names: a tint, overlay textures, a glow, client particles and a name tag, each with 8a's `when` test. The overlay and, only when the true tint cannot run, the colour wash (L3) are drawn by one layer Qualia adds to every `LivingEntityRenderer`. Items look by value through the game's own item properties: one property per item quale, named by the quale's ID, which a pack's item model overrides read (L9); no tint. EntityJS creatures, which none of this reaches but the glow, the particles and the name, read their qualia in their own startup scripts through a read-only `Qualia` object bound in startup and client scripts (L1). And the two things 8a left: a client now computes an item's `number` formula for the tooltip with its own level, and skips any of its item modifiers at exactly 0 (today only a `number` entry gives one) from the tooltip so Apothic's merged base line stays green. Every piece fails to "drawn as vanilla draws it", logs once, and can be switched off in `config/qualia-client.toml`; one line there stops the mixins being applied at all. A dedicated server loads none of it. Nothing crosses the network, so the network version stays "3", and nothing changes in Heddle.

## 1. Where the client code and the invasive code live, how each piece fails soft, and the switch

### One client package, and the mixins inside it

- **All client code lives in `dev.acemagex.qualia.client`** (the author's call: invasive code lives in Qualia, not in a compatibility mod). It is reached only through a client entry point, `@Mod(value = "qualia", dist = Dist.CLIENT)` (NeoForge's second entry class, constructed only on a physical client), which registers the client's mod-bus listeners (layers, reload listener, client config, item properties, client commands), and `@EventBusSubscriber(value = Dist.CLIENT)` classes for game-bus events. So `server --bare` loads Qualia exactly as before: no class under `client` is ever loaded on a dedicated server.
- **The invasive code is three small mixin classes for two mechanisms, and nothing else:** `dev.acemagex.qualia.client.mixin`, holding the tint (on `LivingEntityRenderer`, L8, section 4) and the glow (on `Minecraft` for whether, on `LevelRenderer` for the colour, L7, section 6). Their config, `qualia.mixins.json`, lists them **only under `client`** (Mixin's per-side list), and `neoforge.mods.toml` names the config (`[[mixins]] config = "qualia.mixins.json"`). A dedicated server applies neither. Everything else in 8b uses NeoForge's own events: `EntityRenderersEvent.AddLayers` (L2 and the wash), `ClientTickEvent.Post` (L4), `RenderNameTagEvent` (L5), `ItemProperties` (L9), `ItemTooltipEvent` and the attribute tooltip events (section 9).
- **Common code still names no client class** (rule 4). Where common code needs something only a client has (the tooltip's formula needs the client's level, section 9), the client entry point hands it over through a holder common code defines (a `Supplier<Optional<Level>>` given to `Effects` at client setup), as the `api` receives its implementation.
- **The pure parts are common:** the look file's reader, the planning (which entries hold, the colours, the wash decision) and the item property's value live in `dev.acemagex.qualia.look`, with no client class, so plain JUnit tests them (section 13). The client package only draws.
- **The build's rule grows to cover the mixins** (a change to `tools/suite.js`, with its reason in the comment, as `suite/README.md` asks; **(author)**, since it changes the build's rules): rule 4 also fails a class that names Mixin's annotations (`org.spongepowered.asm.mixin.Mixin`, the injection package) or MixinExtras outside a `client` package, and a mixin config that lists a class outside its `client` list; each with a mutant. The one exception is the config's plugin (below): Mixin creates a config's plugin on both sides (`MixinConfig.onSelect()`; only `prepare()` depends on the side) [bc, sponge-mixin 0.16.4, the sketch's review], so it must not sit in a `client` package, and it names `org.spongepowered.asm.mixin.extensibility` and, through `IMixinConfigPlugin.preApply` and `postApply`, `org.objectweb.asm.tree.ClassNode` [bc, the fix's review], both of which the extended rule allows in common code (`org/objectweb/asm/` is already on `ALLOWED_PREFIXES`). MixinExtras' package goes on `ALLOWED_PREFIXES`: it ships inside NeoForge (version 0.5.5, jar-in-jar in `neoforge-21.1.265-universal.jar`, `META-INF/jarjar/mixinextras-neoforge-0.5.5.jar`, and live in the pack: ModernFix, Citadel and Supplementaries use its wraps) [bc], so it is no new dependency.

### How each piece fails soft

No look mechanism may crash a frame, stop another mod's drawing, or leave the game unplayable. Each fails to "drawn as vanilla draws it", logs once, and says so in `/qualialook status`:

| Piece | When it fails | What happens |
|---|---|---|
| A mixin's target is gone or taken | another mod's `@Redirect` replaced the same call, or a renderer's code changed | Every injector is written with `require = 0` (the config's `"injectors": { "defaultRequire": 0 }`), so Mixin skips it at load instead of stopping the game. **Mixin says nothing when it does** (its "expected" message prints only with `DEBUG_INJECTORS` on: `InjectionInfo.postInject`) [bc, the sketch's review], so Qualia tells: each handler sets a flag the first time it runs, `/qualialook status` reports which handlers have run, and the first wash drawn because the tint's handler never ran logs one warning. The tint then falls back to the wash (section 4); the glow is simply not drawn by value |
| A mixin's handler throws | a bad file, an entity in an odd state, a bug | The try block covers **only Qualia's own decision**: which entries hold, the colour, building the wrapped consumer. The first throw there logs with the entity type, and that mechanism switches itself off for the session (a volatile flag read first in the handler). **`original.call` runs exactly once on every path, outside the try**: with Qualia's arguments when the decision succeeded, with the original arguments when it threw or decided nothing. So a throw that comes out of the model's own drawing passes through untouched, as it would without Qualia: it does not switch Qualia off, and nothing is drawn twice. `TintingConsumer` is arithmetic and delegation only (it multiplies the colour it is given by colours fixed when it was built, and passes every call on to the consumer it wraps; no lookup, no map, no allocation per vertex), so it has nothing of its own to throw in the middle of a buffer |
| The layer throws (overlay, wash) | a missing texture is not a throw (vanilla draws its missing-texture pattern); anything else | Logged once per entity type, and Qualia's layer stops drawing for that type for the session |
| The particle loop throws | a particle option a client cannot build | That file's particle entries switch off for the session, logged once with the file named |
| A name entry's text | a broken component | Read at reload: the file is refused, named |
| The item property | an undeclared quale, no definitions, `look = false` | The property reads negative infinity, which is what the game reads for a property nobody registered, so no override matches and the plain model shows; never a throw (an item model resolves every frame) |
| A look file | bad form, a `when` its shape refuses, an unknown quale | Refused at reload or at the late check, named, one line; the others load |
| The tooltip's formula | a quantity that throws | Heddle's guard already answers 0 with one log line; the line shows the base |

And the cost: every look hook checks first whether any look file applies to the entity's type (one map lookup, cached per type), and returns at once when none does, so a pack with no look files pays a map lookup per drawn mob.

**Every hook's lookup is safe from any thread** (the glow's hook is called off the render thread: section 6). The look files, once bound, form one **immutable snapshot** (`LookIndex`: the files by entity type, their entries, the tag matches), published through one volatile field and **swapped whole** at a rebind; it is immutable apart from its thread-safe lazy cache: the per-type cache that tag matching fills lazily lives inside the snapshot, as a `ConcurrentHashMap`, so a new snapshot starts with an empty cache and no cache outlives the files it was built from. No hook keeps an unsynchronised cache of its own.

### The switch

`config/qualia-client.toml`, a NeoForge client config (`ModConfig.Type.CLIENT`, so it lives on each player's machine and is reloaded when the file is saved, with no restart) **(check: NeoForge 21.1 reloads a client config on a file change)**:

| Key | Default | What it turns off |
|---|---|---|
| `look` | `true` | Every look mechanism at once: every hook returns at its first line. The mixins stay applied but do nothing. Item models fall back to their plain model (section 8). The tooltip fix (section 9) is not look and stays |
| `tint` | `"model"` | `"model"`: L8, with the wash as its fallback; `"wash"`: the wash only, never the mixin's tint; `"off"`: no tint at all |
| `glow` | `true` | L7, the client glow (the server's glowing effect is the game's, and stays) |
| `particles`, `overlays`, `names` | `true` | L4, L2, L5 each |
| `particle_distance` | `32` | Blocks from the camera beyond which L4 spawns nothing |

**And the hard switch, for a crash in a mixin itself:** `mixins = false` in the same file stops all three mixins from being applied at all, read when Mixin asks (an `IMixinConfigPlugin.shouldApplyMixin`), before NeoForge's config system has loaded, by reading that one line of the file as text; it takes effect at the next start. The plugin is `dev.acemagex.qualia.mixin.QualiaMixinPlugin`, in common code, since Mixin loads it on a dedicated server too (above): it names no client class and, on a server, finds no client mixin to decide about, so `server --bare`'s "no client class loaded" still holds **(choice: one file for every switch, so a player told "set mixins to false" finds it beside the others; check: FML has set the config folder's path (`FMLPaths.CONFIGDIR`) when Mixin calls the plugin)**. With the mixins off, tint falls back to the wash and the client glow is not drawn; everything else works.

## 2. L1: a client-safe read for scripts

**What it is for.** An EntityJS creature is drawn by GeckoLib's renderer, which no vanilla layer, no `RenderLivingEvent` and none of this sketch's mixins reach [note]. But EntityJS already hands the script every look, per entity, per frame: `textureResource`, `modelResource`, `animationResource`, `newGeoLayer`, `newGlowingGeoLayer`, `renderType`, `scaleModelForRender`, `render` [note]. Those functions live in a **startup** script and run on the client. All they lack is a way to read the quale there: Qualia's `Qualia` object is bound in server scripts only, and its reads build a `RuleContext` (in the entity's own level for an entity, in the server's overworld through `ServerLifecycleHooks` for a stack: `QualiaScript.java`, line 308), more than a per-frame read on a client should do.

**What 0.6.0 adds.** A second, read-only object, bound as `Qualia` in **startup and client scripts**, holding the four reads the server object already has (`QualiaScript.java`, lines 51 to 88); server scripts keep the full object, unchanged:

| Method | Returns |
|---|---|
| `Qualia.read(carrier, quale)` | the value as a number (the shape's reading); the default when none is stored |
| `Qualia.written(carrier, quale)` | the value as data writes it (`"silver"`, `"70"`; labels as a list) |
| `Qualia.isStored(carrier, quale)` | whether the carrier stores a value |
| `Qualia.test(carrier, quale, test, value)` | a test the shape offers (`at_least`, `at_most`, `exactly`, `has`), the value written as data writes it: `Qualia.test(entity, "mypack:coat", "has", "silver")` |

The names and arguments are the server object's own **(choice: one vocabulary; a script moved between server and startup code reads the same)**. A carrier is an entity or an item stack. The object writes nothing and runs no rule.

**How it reads, on either side.**
- The side is the carrier's: an entity's `level().isClientSide()`, and for a stack the calling thread, as 8a's item listener tells it (`QualiaCore.threadIsClient`). On a client it reads the entity's synced values attachment (segment 7: synced to every tracker) and the client's definitions (`qualia:definitions`); on a server, the server's.
- **The core is looked up at each call, not when the binding is made** **(choice)**: KubeJS runs startup scripts inside its own constructor (`KubeJS.<init>`, offset 310), and Qualia declares KubeJS with `ordering="NONE"`, so the binding may be built before Qualia exists, when `Qualia.core()` still throws (`Qualia.java`, lines 124 to 127) [bc, the sketch's review]. The object holds a supplier; by the time a creature is drawn, Qualia is built. (Ordering Qualia `BEFORE` KubeJS would also do, but changes load order for every script.)
- **No rule context and no level are built.** A value is read from the attachment or the stack's component, and the test is the shape's own (`Shape.test(test, json)`, as `qualia:quale_is` and the server's `test` use).
- **Cheap per frame:** a parsed test is cached by quale, test and written value (a small map, cleared when the definitions object changes), so `test` called each frame for each creature parses once. The cache holds at most 256 entries and is cleared when full **(choice)**. The definitions lookup is a map get. Rhino's own call cost stays: a script calling it for hundreds of creatures a frame should cache in its own variables.
- **Before the definitions arrive** (the title screen, a client still joining), or for an undeclared quale: `read` gives 0, `written` an empty string, `isStored` and `test` false, and one log line per quale per session, never a throw **(choice: a startup script's render function that throws would spam the log every frame and may stop EntityJS's draw; the server object keeps throwing, as 0.5.0 documents)**.
- **Startup scripts on a dedicated server** get the same object; it reads the server's values there, which a pack rarely needs.

**What a pack maker writes** (an EntityJS creature whose coat follows its quale; the art is the pack's):

```js
// startup_scripts: EntityJS's registry event
builder.textureResource(entity => Qualia.test(entity, "mypack:coat", "has", "silver")
    ? "mypack:textures/entity/moth_silver.png" : "mypack:textures/entity/moth.png")
builder.newGlowingGeoLayer(layer => layer.textureResource(entity =>
    Qualia.read(entity, "mypack:vigour") >= 95 ? "mypack:textures/entity/moth_glow.png" : "mypack:textures/entity/blank.png"))
```

**What it cannot give a creature:** a tint. EntityJS has no colour setter, and its renderer is GeckoLib's, which section 4's tint does not reach; a creature's look by value is a texture, a layer or a model per value.

**Where it lives:** in `compat/kubejs/` (the plugin's `registerBindings` adds it for `ScriptType.STARTUP` and `ScriptType.CLIENT`), so no class outside that package names KubeJS (rule 4). It names no client class: what it reads is common (attachments, components, the client's definitions held by common code since 0.2.0).

## 3. The look file

Every look mechanism for vanilla-style mobs is written in one new kind of file, a **look file**, in a resource pack: `assets/<namespace>/qualia/look/<path>.json`. Look belongs to the client: a server never loads these files, a dedicated server needs none of their textures, and a player can turn a pack's look off by removing its resource pack. A pack ships them where it ships its other client resources (Faetouched: `minecraft/kubejs/assets/`, which KubeJS loads as a resource pack on every client) **(choice: assets, not data, as the research note recommends; so nothing crosses the network and the network version stays "3")**.

```json
{
  "format": 1,
  "quale": "mypack:coat",
  "on": { "entities": ["minecraft:cow", "minecraft:mooshroom"] },
  "tint":      [ { "when": { "has": "silver" }, "colour": "#C8CCD8" } ],
  "overlays":  [ { "when": { "has": "moonlit" }, "texture": "mypack:textures/entity/cow_moonlit.png", "render": "translucent" } ],
  "glow":      [ { "when": { "has": "moonlit" }, "colour": "#A0B8FF" } ],
  "particles": [ { "when": { "has": "moonlit" }, "particle": { "type": "minecraft:dust", "color": [0.7, 0.8, 1.0], "scale": 0.6 }, "every": 10, "count": 1 } ],
  "name":      [ { "when": { "has": "silver" }, "text": { "translate": "mypack.look.silver_cow" } } ]
}
```

| Key | Meaning |
|---|---|
| `format` | 1 (`DataFormat` `qualia:look`), with the loader's usual rule |
| `quale` | The quale whose value every entry's `when` tests; checked against the client's definitions late (below). Must list `entity` among its carriers |
| `on` | `entities`: entity types and `#tags`, as effect files name them. Item looks have no look file (section 8) |
| `tint` | Optional. Tint entries (section 4): `when`, `colour`, and `by`: `colour` (the default) or `vertex` |
| `overlays` | Optional. Overlay entries (section 5): `when`, `texture`, `render` |
| `glow` | Optional. Glow entries (section 6): `when`, optional `colour` |
| `particles` | Optional. Particle entries (section 7): `when`, `particle`, `every`, `count`, `spread`, `speed`, as 8a's server entries without `on_gain` |
| `name` | Optional. Name entries (section 7): `when`, `text`, `show` |

At least one list. An unknown key is refused, every refusal names the file, and only the namespaces `minecraft` and `qualia` are refused for the file's own ID, as for every Qualia file.

**`when`** is 8a's: one of `at_least`, `at_most`, `exactly`, `has`, read by the quale's shape, refused in the same cases. With no `when`, an entry applies whenever the entity **stores** a value of the quale (8a's rule for effects and particles) **(choice: a look nobody gave a value for stays plain)**.

**Colours** are written `"#RRGGBB"` **(choice: one form; the particle's own options keep vanilla's `color` arrays, since they are vanilla's codec)**.

**How it loads.**
- **Read at a resource reload** (`RegisterClientReloadListenersEvent`, a `SimpleJsonResourceReloadListener` on `qualia/look`), for its form: keys, colours, render types; particle options are kept as JSON here (no level or server registries exist at the first reload). A texture is a `ResourceLocation` and is not checked to exist (vanilla draws its missing texture, which the play stop shows plainly) **(choice)**.
- **Bound late to the client's definitions**, as 8a's client item files are (`Effects.clientFiles`): when the definitions channel's value changes (joining a world, a server's `/reload`), each file's quale and `when` are checked against it, and its particle options are read with the connection's registries (section 7). A file that fails is left out with one log line naming it, until the next change. Before any definitions arrive, no look file applies.
- **Entity tags** are the client's synced tags, matched lazily per entity type and cleared on the client's `TagsUpdatedEvent`, as 8a's item map is.
- **Several files may name one entity type or one quale.** Each list is gathered across files in file ID order, then entry order **(choice)**: every matching overlay is drawn, in that order; tints multiply, channel by channel (a silver tint and a pale one together give a paler silver); the first matching glow and the first matching name win.
- `/qualialook` (a client command, section 11) lists the files accepted and refused.

## 4. L8: a true tint of the base model, and L3, the wash, as its fallback

**Amended by 0.7.0** ([api-sketch-0.7.md](api-sketch-0.7.md)): the wash, `by` and `TintingConsumer` are gone, and the multiply is made into a copy of the texture first, the colour route only as its stand-in. This section stays as the design record of 0.6.

**A tint entry:**

| Key | Meaning |
|---|---|
| `when` | Optional, as in section 3 |
| `colour` | `"#RRGGBB"`: the mob's texture is multiplied by it (white leaves it as it is; `#C8CCD8` greys and cools it; a tint can only darken or shift a colour, never brighten it) |
| `by` | `colour` (the default): L8 multiplies the colour the game passes to the model. `vertex`: L8 multiplies every vertex the model writes, for a mob whose model drops the colour it is passed (below). Either way the wash stands in when L8 cannot run |

**Two more modes, `colourise` and `hue_shift`, are proposed in section 18** (the addendum of 2026-12-03, not built): a `mode` key on this entry, the multiply staying its default.

### L8, how it works

The game draws a living mob's base model in one call, in `LivingEntityRenderer.render`: `EntityModel.renderToBuffer(PoseStack, VertexConsumer, int light, int overlay, int colour)` at offset 621, with the colour `-1` (white), or `0x26FFFFFF` when the mob is invisible but shown see-through to this player [bc]. NeoForge's patch to that method adds only the `RenderLivingEvent` posts, and no event or hook changes the colour [bc]. So a true tint needs a mixin: **a MixinExtras `@WrapOperation` on that `renderToBuffer` call**, which, when a tint entry holds, calls the original with the tint applied one of two ways:

- **`by: colour`** (the default): the colour argument multiplied by the matching tints, keeping the see-through alpha. The model writes that colour into every vertex, Sodium's fast path included (below). Cheap, and right for every model that passes its colour on.
- **`by: vertex`**: the original colour, but the `VertexConsumer` argument wrapped in Qualia's `TintingConsumer`, which multiplies the colour of every vertex written through it (it overrides `setColor`; the game's bulk `addVertex(x, y, z, colour, u, v, overlay, light, nx, ny, nz)` is a default method that calls `setColor` on the receiver, so a model that writes a constant white is tinted all the same). The bulk method calls `this.setColor(int)` at offset 13, and Citadel's `AdvancedModelBox` calls exactly it (offset 248) [bc, the fix's review]. **Under Sodium** it works, more slowly: Sodium's `CubeMixin.onCompile` asks `VertexBufferWriter.tryOf`, which answers null for a consumer not its own, and then lets vanilla's `Cube.compile` run, logging one warning per consumer class ("does not support optimized vertex writing code paths") [bc, the fix's review]. So expect one such line naming `TintingConsumer` the first time `by: vertex` or the wash draws, and vanilla's speed for those mobs only. How Iris treats it is unread **(check, by the play stop with shaders on)**.

A wrap chains with any other mod's wrap on the same call; only a `@Redirect` on it would stop it, and none of the pack's 300 jars has any injector on that call (Citadel, Easy NPC, iChunUtil, Critters and Companions, ModernFix, PlayerAnimator, Supplementaries and Variants and Ventures inject elsewhere in `render`; Sodium and Iris have no mixin naming `LivingEntityRenderer`) [bc, a `jar.js grep --all` and each mixin's annotations]. The entity being drawn is the method's first argument, captured with MixinExtras' `@Local(argsOnly = true)` **(check)**.

### What L8 reaches, and what it cannot, read from the classes

| Mob | Reached? | Why |
|---|---|---|
| Vanilla mobs and the player | **Yes**, the base model | `LivingEntityRenderer.render` [bc] |
| **Not their layers** | No | A sheep's wool, a saddle, armour, a spider's eyes, a mooshroom's mushrooms and a villager's clothes are layers, each drawn with its own colour in its own call. A tinted sheep is a tinted sheep's skin under untinted wool [bc for the base call; inferred for each layer from vanilla's layer classes passing their own colour] |
| **Alex's Mobs** | **Most, not all** | Every living mob's renderer extends `MobRenderer` or `LivingEntityRenderer` [bc]. The colour then reaches the vertices only if the model passes it on: Citadel's `BasicEntityModel.renderToBuffer` passes it to `BasicModelPart.render`, and `AdvancedModelBox.render` writes it to every vertex (offset 248) [bc, Citadel 2.7.1]. Of 122 Alex's Mobs models (1.22.9 source, signatures checked in the 1.22.10 jar for three), about 71 inherit that and take the tint; about **49 override `renderToBuffer` and pass a constant `-1`**, so `by: colour` is dropped and these need `by: vertex`: the tiger and crocodile (confirmed in the installed jar: `iconst_m1`), and by the source the moose, seal, kangaroo, capuchin and warped toad among others. The raccoon overrides it but passes the colour on (jar: `iload 5`); the bison does not override it (jar). **Ten living renderers override `render` itself** (by the 1.22.9 source, read for this revision with a script over every `Render*.java` that extends `MobRenderer` or `LivingEntityRenderer`; the sketch's first count, "about 6", was short). The **tiger's** (`RenderTiger.render`) rewrites the whole method without `super.render`, calling `ModelTiger.renderToBuffer` itself (offset 643), running `this.layers` and posting `RenderNameTagEvent` itself [bc, the sketch's review], so the wrap never runs on a tiger, Qualia's layer does, and the tiger gets the wash (below). **The other nine are unread in the installed jar**; their 1.22.9 source says: `RenderLaviathan`, `RenderMimicOctopus`, `RenderMungus`, `RenderMurmurBody`, `RenderMurmurHead` and `RenderSunbird` call `super.render` (so the wrap should run); `RenderFarseer` and `RenderUnderminer` do not, and run their layers (so the wash, as the tiger); `RenderNothing` draws nothing. `/qualialook at` (section 11) tells a pack maker, on the mob, which of these it was. Alex's Mobs' layers pass `-1` themselves, as vanilla's do |
| **GeckoLib mobs** (Mowzie's Mobs) | No | `GeoEntityRenderer extends EntityRenderer`, not `LivingEntityRenderer`; its colour comes from its own `getRenderColor(T, float, int)` (white by default) [bc, GeckoLib 4.9.4]. A tint there is a mixin naming GeckoLib: compatibility code, out (the research note's L6) |
| **EntityJS creatures** | No | `KubeJSEntityRenderer extends GeoEntityRenderer` and does not override `getRenderColor`; EntityJS's `render(ctx => ...)` context has no colour, and `renderFinal`'s `colour` is read-only [bc, EntityJS 1.5.2]. **A script cannot tint a creature either:** its look by value is a texture per value (L1, section 2) |
| A `LivingEntityRenderer` that overrides `render` without calling `super.render` | No, the wash instead if it runs its layers | The wrapped call never runs. If the renderer still runs `this.layers`, as the tiger's does, Qualia's layer runs and draws the wash; if it does not, nothing is drawn |

**Under the render mods:** Sodium draws model cuboids itself, and passes the colour through `EntityRenderer.renderCuboid(..., colour)` to every vertex [bc, Sodium 0.8.14's inner jar], so `by: colour` survives it. Iris converts those vertices keeping the colour attribute [inferred]; whether a given shader pack multiplies the texture by the vertex colour is up to the pack [not read], so **a tint may look different, or vanish, under some shader packs**: the play stop looks with and without shaders.

### L3, the wash, only as L8's fallback

The wash draws the mob's own texture (`renderer.getTextureLocation(entity)`) once more over its model, in `entityTranslucent`, through the same `TintingConsumer`, which multiplies every vertex by the tint and sets its alpha to 50%: a coloured film, not a true tint, and a second translucent pass over the same geometry, which may show seams on some models and some shader packs [note]. Going through the consumer rather than the model's colour argument, it colours a model that drops its colour too (the tiger: passing the tint as the colour argument would redraw it white and opaque [bc, the sketch's review]). It is Qualia's layer (section 5) doing the drawing, so it reaches exactly what an overlay reaches. **It is taken, for one entity in one `render` call, in exactly one case: a tint entry holds and the wrap did not tint that entity in that call.** Qualia's layer knows, because the wrap marks the entity it tinted, and the layer, which runs after the base model in the same `render` call [bc], takes the mark.

**How the mark survives nesting.** A single field would break when a layer of a tinted mob draws another entity through the dispatcher (a mob carried on another, drawn as a layer, as some mods do): the inner draw would overwrite the outer mark, and the outer mob would get the wash on top of its true tint. So the mark is a **small stack** (`TintMarks`, in common `dev.acemagex.qualia.look`, pure and generic over the entity, so plain JUnit tests it): the wrap pushes the entity it tinted; Qualia's layer for an entity looks from the top for that same entity (by identity), and takes it and everything above it. An inner draw pushes and takes its own mark above the outer one, so the outer mark is still there when the outer mob's layer runs, whichever of the two layers runs first. Marks left by a `render` call whose layers did not run (a spectator, a layer before Qualia's that threw) are taken with the next match below them, or thrown away when the stack is cleared at the start of each frame; the stack is capped at 16 marks and cleared if it reaches the cap. **Iris's shadow pass** draws each entity's `render` once more per frame, a whole call each time, so wrap and layer pair inside each call: the shadow call's mark is pushed and taken before the main call pushes its own. The stack is touched only on the render thread (the layer and the wrap run nowhere else); a call from another thread finds no mark and decides as "not tinted". `LookPlanTest` gains the rows: one mob; a nested inner mob whose layer runs first and last; an unpaired push below a match; the shadow pass's two calls; the cap.

That covers:

- the mixin not applied (another mod's `@Redirect` took the call in a later pack, so `require = 0` skipped it; or the hard switch `mixins = false`);
- the tint switched off for the session after a throw;
- `tint = "wash"` in the client config (the wrap then tints nothing);
- a renderer that draws the base model itself but runs its layers (the tiger's).

Never otherwise: when the wrap tinted the mob, the wash is not drawn as well. **What a pack maker does when a `by: colour` tint does not show on a modded mob:** its model drops the colour it is passed; write `by: vertex` in that entry (the pack makers' page, `look.md`, says so, and `/qualialook at` shows whether the wrap ran). With `tint = "off"` neither is drawn. On a GeckoLib or EntityJS mob, neither (no layer runs there). On an invisible mob, no wash (section 5); a mob shown see-through to this player still has its base model drawn, at `0x26FFFFFF`, and the wrap tints it, keeping that alpha. Since a skipped injector says nothing in the log (below, section 1), Qualia logs one warning the first time its layer draws a wash because the wrap never ran in the session.

## 5. L2: an overlay layer

**An overlay entry:**

| Key | Meaning |
|---|---|
| `when` | Optional, as in section 3 |
| `texture` | The texture drawn over the model: a full path, `mypack:textures/entity/cow_moonlit.png`, laid out like the mob's own texture (the same UV map, the same size), with transparency where nothing should show |
| `render` | `cutout` (the default; hard edges, as a sheep's wool), `translucent` (soft, partly see-through) or `emissive` (full-bright, as a spider's eyes: shines in the dark) |

**How it draws.** Qualia adds one layer, `QualiaLayer`, to every `LivingEntityRenderer` in `EntityRenderersEvent.AddLayers`: each entity type's renderer (`getEntityTypes()` and `getRenderer(type)`, kept only when it is a `LivingEntityRenderer`) and each player skin's (`getSkins()`, `getSkin(model)`). The event is posted from `EntityRenderDispatcher.onResourceManagerReload` right after the renderers are built, so at every resource reload, on the new renderers [bc]. The layer draws the parent model again with the entry's texture, in `entityCutoutNoCull`, `entityTranslucent` or `eyes`, as vanilla's `SheepFurLayer` and `EyesLayer` do [note]. It is added unconditionally and looks up the look files at draw time, so files loaded after the renderers were built (a resource reload) apply with no rebuild.

**An invisible mob gets nothing from it.** When a mob is invisible and not shown see-through to this player, `LivingEntityRenderer.render` skips the base model (`getRenderType` answers null: offset 572 jumps past the call to 624) but still runs every layer, spectators aside (632 to 687) [bc, the sketch's review]. So the layer returns at once for a mob that `isInvisible()`, as vanilla's `SheepFurLayer` does, and draws neither overlays nor the wash, whether the mob is wholly hidden or shown see-through to a teammate **(choice: drawing overlays at the see-through alpha would need every overlay's alpha scaled; an invisible mob showing nothing of its quale is simpler and matches vanilla's own layers)**.

**What it reaches:** what a layer reaches: every mob drawn by a `LivingEntityRenderer`, so vanilla's mobs, the player, Alex's Mobs (section 4's reading) and most mods' mobs. Under Iris the three render types are ones Iris shades as it shades the mob [note]; Sodium keeps colour, overlay and light [note]. **Not reached:** GeckoLib mobs (Mowzie's Mobs) and EntityJS creatures (not `LivingEntityRenderer`s; EntityJS's own `newGeoLayer` with L1 does it for creatures), and a mob whose model is not one `EntityModel` over the whole body.

**The texture is drawn for one mob's UV map.** A cow's overlay fits a cow and a mooshroom (same model), not a pig. So an overlay goes in a file whose `on` names only mobs that share a model: one file per model, each with its own texture.

## 6. L7: a glow by value on the client, beside the server's glowing effect

**A glow entry:** `when` (optional, as in section 3) and `colour` (optional, `"#RRGGBB"`; with none, the outline keeps the colour the game gives it: the scoreboard team's, white with no team).

### How the game decides a glow, and where the client glow goes in

- **Whether an entity's outline is drawn** is asked in one place: `Minecraft.shouldEntityAppearGlowing(Entity)`, which answers `entity.isCurrentlyGlowing()` (on a client, the synced shared flag 6, which the server's glowing effect or tag sets) or a spectator's outline key on a player [bc]. Every drawer asks it: `LevelRenderer.renderLevel` (which draws the outline pass, Sodium or not), `LivingEntityRenderer.render` (which picks the outline render type, offset 552), Sodium's culling check (`SodiumWorldRenderer.isEntityVisible`, so a glowing mob is not culled by Sodium either), and Alex's Mobs', GeckoLib's and Twilight Forest's renderers [bc; for the mods' renderers, by the string in their classes; Sodium's call site from the sketch's review]. **EntityCulling asks it too** and never culls an entity it answers yes for (`EntityCullingModBase` stores it per entity; `CullTask` unculls) [bc, EntityCulling 1.12.2], so a glowing mob behind a wall keeps its outline.
- **So the client glow is a MixinExtras `@ModifyReturnValue` on `shouldEntityAppearGlowing`:** it answers yes as well when a look file's glow entry holds for the entity. It chains with Easy NPC's `@Inject` there (which answers yes for highlighted NPCs) [bc]. It reaches every mob whose renderer asks, so **unlike the tint it reaches GeckoLib mobs and EntityJS creatures** (both draw through `GeoEntityRenderer`, which asks) **(check: GeckoLib's call, by the play stop)**.
- **Which threads ask it** [EntityCulling 1.12.2's source, `reference/source/entityculling`, its `prefetchEntityData` checked present in the installed jar; Sodium's source]: `LevelRenderer`, `LivingEntityRenderer` and Sodium's `isEntityVisible` ask on the **render thread**, while the level is drawn. **EntityCulling asks from either of two threads**, by its `safeMode` setting: `EntityCullingModBase.prefetchEntityData` calls `shouldEntityAppearGlowing` for every entity, from `extractEntityData`, which runs on its own **`CullThread`** (`CullTask.run`) when `safeMode` is off, and on the client tick (the render thread) when it is on. Faetouched's `config/entityculling.json` has `"safeMode": true` today, but a player may turn it off, so the handler is written for any thread.
- **So the handler answers from a snapshot, never from the entity's values directly.** Each client tick (the same walk over `entitiesForRendering()` as L4's particles, section 7, but **without L4's `particle_distance` skip**: the outline pass and EntityCulling ask about mobs at any distance, so the glow is worked out for every entity a look file names), on the render thread, Qualia works out which entities a glow entry holds for, and with which colour, and publishes the answer as one immutable map (entity id to colour, or to "no colour") through a volatile field, swapped whole; cleared when the level changes. The `@ModifyReturnValue` handler does only the type check against the immutable `LookIndex` (section 1) and one get on that map: no attachment read, no `when` test, no allocation, nothing that is unsafe from `CullThread`. The cost is that a client glow follows a value change one tick late **(choice)**. The colour hook (below) reads the same map.
- **The colour** is read in `LevelRenderer.renderLevel` from `entity.getTeamColor()` (offsets 1070 to 1131), and Citadel already wraps that call with a `@WrapOperation` that posts its own `EventGetOutlineColor` [bc]. Qualia's colour is a second `@WrapOperation` on the same call, which chains with Citadel's: when a look file's glow entry with a `colour` holds, it answers that colour. Which of two wraps runs outside is Mixin's order, not ours; Citadel's event is used by Citadel's own mods for their own mobs, so the two meet only if a look file names such a mob **(check: the order; acceptable either way, since both answer only for their own mobs)**.

### Beside the server's glowing effect (8a), and which wins

| | The server's glow (8a's effect file) | The client glow (L7, a look file) |
|---|---|---|
| What the pack maker writes | `data/<ns>/qualia/effect/<path>.json`, an effect entry: `{ "effect": "minecraft:glowing", "when": { "at_least": 95 }, "particles": false, "icon": false }` | `assets/<ns>/qualia/look/<path>.json`, a glow entry: `{ "when": { "at_least": 95 }, "colour": "#FFD040" }` |
| Who sees it | every player, whatever their resource packs | every client with the look file (in a pack, everyone; a player who removes the resource pack does not) |
| What it is in the game | a mob effect: saved with the mob, shown to mods that read `isCurrentlyGlowing` on the server, removed by `/effect clear` until the next reconcile, kept from milk unless the file lists it | nothing in the game at all: no effect, nothing saved, nothing a server or another mod sees |
| Colour | the scoreboard team's (white with none) | the entry's `colour`, or the team's |
| Cost | the effect's sync, and a reconcile at each change | one check per drawn mob per frame |

**Which wins:** the outline is drawn when either says so (the client glow only adds a yes; it never hides the server's) **(choice)**. Its **colour** is the client glow's `colour` whenever a client glow entry with a colour holds for that mob, even when the server's glow also holds; otherwise the game's (team, or white) **(choice: the look file is the more particular statement; a pack that wants team colours kept writes no `colour`)**.

**Which to use:** the look file for look ("a strong cow shines gold"): it leaves nothing behind and takes a colour by value. The effect file only when the glow is part of the game, for example so a server-side script or another mod can tell the mob glows.

## 7. L4 and L5: particles from the client, and the name tag

### L4, particles from the client

**A particle entry** is 8a's server entry without `on_gain` (a client sees no writes, only their results): `particle` (as the game writes one in data; a bare ID wrapped as `{type: id}`, as 8a's build does), `when`, `every`, `count`, `spread`, `speed`.

**How it runs:** each client tick (`ClientTickEvent.Post`), walk `ClientLevel.entitiesForRendering()` [bc], skip any entity farther than `particle_distance` from the camera, any type no look file names, and, for each particle entry that holds, spawn its burst with `ClientLevel.addParticle` when `(game time + entity id) % every == 0`, so bursts spread over ticks as 8a's do. The loop runs even for mobs EntityCulling stops ticking (it cancels the culled entity's own tick, not the client's tick event) [note]. The particle options are kept as JSON at the resource reload (the first reload runs at start-up, with no level and no server's registries) and read when the look files are bound to the client's definitions (section 3), with `RegistryOps` over the connection's registries; an entry whose options do not read is left out then, with its file named **(check: a particle type whose options name a registry entry, an item's or a block's, reads with those registries)**. It costs nothing on the network. The client's Particles setting (Minimal) may drop some [note]: flavour, never a signal. It reaches every entity, whatever its renderer.

### L5, the name tag

**A name entry:** `when` (optional) and `text` (a text component, as a quale file's `name` is written: `{"translate": "mypack.look.silver_cow"}` or `{"text": "..."}`), and `show`: `"looked_at"` (the default) or `"always"`.

**How it works:** `RenderNameTagEvent`, which `EntityRenderer.render` posts with the entity's display name, and which draws the tag when `canRender()` is true, or is left default and the renderer's `shouldShowName` says so [bc]. An unnamed mob's `shouldShowName` says no, so Qualia sets the content (`setContent`) and also `setCanRender(TriState.TRUE)` [bc]. Forcing it skips every check in `LivingEntityRenderer.shouldShowName`: invisibility to the player, the team's name-tag rule, the hidden HUD (F1, `Minecraft.renderNames()`), the camera entity, a vehicle's rider [bc, the sketch's review]. So Qualia forces it only when those same checks pass, apart from "has a custom name": it runs them itself, read from `shouldShowName` when built **(check: each condition's code)**. Then, with `"looked_at"`, only while the mob is the one under the player's crosshair (as a named mob's tag shows); with `"always"`, whenever it is drawn. Otherwise the event is left as it came, content included. **A mob a player has named keeps its name** (`entity.hasCustomName()`): the entry's text is not put on it **(choice: a name tag on a pet is the player's)**. A renderer that overrides `render` without `super.render` posts the event only if it posts it itself (the tiger's does [bc]). GeckoLib's renderer calls `super.render` **(check)**.

## 8. L9: an item's model by value

### The route: a model by value, through the game's item properties

**How the game picks an item's model by a property:** an item model's `overrides` name properties in their `predicate`s; at bake time `ItemOverrides` keeps the property names, and at **every** resolve it looks each one up with `ItemProperties.getProperty(stack, id)` and calls it; a property nobody registered reads negative infinity, so it matches no threshold [bc]. `ItemProperties.registerGeneric(ResourceLocation, ItemPropertyFunction)` is public, takes an **unclamped** function (the clamped overloads, 0 to 1, are private) and puts into a plain `HashMap` [bc].

**So Qualia registers one generic property per item quale**, named by the quale's own ID, on the render thread whenever the client's definitions change **(check: Heddle hands the definitions channel's update to the client thread)**:

| Property | Reads |
|---|---|
| `<quale id>`, for every quale that lists `item` among its carriers | the stack's value as the shape reads it (a percentage 0 to 100, a level's position from 0, a number's value, a label set's size), the default's reading when none is stored |
| `<quale id>/<label>`, for each label a labels quale declares | 1 when the stack has that label, 0 when not |

**The names are always valid IDs:** a quale's ID is one, and a label may hold only `a-z`, `0-9` and `_` (`LabelsShape`'s `LABEL` pattern, `[a-z0-9_]+`; a quale file with any other label is refused when it loads: "label ... may hold only a-z, 0-9 and _"), all of which, and `/`, a `ResourceLocation`'s path allows. So `<quale id>/<label>` cannot be invalid; the registration still builds it with `ResourceLocation.tryBuild` and skips, with one log line, any that fails, so a later change to the label rule cannot crash the client.

An undeclared quale (a property left from an earlier server), `look = false`, or no definitions yet: negative infinity, the plain model. A property registered once stays registered for the session (the map has no remove), harmlessly reading negative infinity when its quale goes **(choice)**.

**What a pack maker writes:** the item's model with overrides, and the models and textures they point at; nothing in a look file (an item has no look file) **(choice: the property's name is the quale's, so the model needs nothing else)**:

```json
// assets/minecraft/models/item/iron_ingot.json (vanilla's own model, with overrides added)
{ "parent": "minecraft:item/generated", "textures": { "layer0": "minecraft:item/iron_ingot" },
  "overrides": [ { "predicate": { "mypack:purity": 90 }, "model": "mypack:item/fine_iron_ingot" } ] }
```

An override matches when the property is at or above its number, and the last matching override wins, as for every vanilla property. A pack overriding a vanilla item's model replaces vanilla's file for every pack loaded below it, as any resource pack does.

**Why a property named by the quale, not a fixed set:** the game reads properties by name at every resolve, so names learned after start-up work as well as ones registered at setup; a fixed set (`qualia:value_0` to `_9`) would make the pack maker map numbers to qualia by hand.

### Why not a tint by value

- **A tint replaces the item's own colour handler:** NeoForge 21.1's `ItemColors` keeps one handler per item in a `HashMap`, and `register` replaces what was there; there is no public way to read the handler already registered, so wrapping it needs reflection, an access transformer or a third mixin [bc].
- **And a tint shows only on a model layer that asks for one** (`tintindex`): vanilla's ingots, blades and most items have none, so the pack would write a model anyway, and with a model written, a texture per grade does what the tint would.
- So the tint is left out of 8b **(choice; (author): if the author wants tints by value later, the route is a mixin on `ItemColors.getColor`, wrapping its answer, in the same client mixin package)**.

## 9. What 8a left: a `number` entry's bonus in a client's tooltip, and the gold base line

### A `number` entry's bonus in a client's tooltip

**In 0.5.0** a client reads an item file's `number` as a stand-in (`EffectReader.NOT_ON_CLIENT`) and leaves the entry out of the stack's modifiers, so its line is missing from the tooltip (8a's sketch, section 1; agreed for 8a only).

**In 0.6.0:**
- **The client reads the formula** with Heddle's own reader over the client's registries (`HeddleApi.rules(HolderLookup.Provider)`, public in Heddle 0.5.0's `api`, which returns a `RuleReader`), when it first reads the synced item files (`Effects.clientFiles`, lazily, so a level exists by then). Nothing new in Heddle.
- **And computes it with the client's level:** `RuleContext.of(level).item(stack)`, the level handed to common code by the client entry point (section 1). So `qualia:quale` reads the stack's own values, as on the server.
- **What can differ from the server's amount, stated in the docs:** the server asks with the overworld, the client with the level the player stands in (`time_of_day` in the Nether); and the Heddle types that need a server level answer as Heddle's table says on a client (`loot_number` 0, `predicate` no) [`suite/heddle/docs/rules.md`]. A formula over the stack's qualia, sums, products and curves matches exactly; one reading a score shows 0 in the tooltip while the server applies the score. A type a server script registered is unknown on the client and answers as Heddle's stand-in **(check: whether Heddle's script-registered types exist on a client)**.
- **The client still never applies item modifiers:** the game's equipment check that puts them on and takes them off (`LivingEntity.detectEquipmentUpdates`, from `tick`) runs only inside `if (!level.isClientSide)`; the client's other readers of a stack's modifiers are the tooltip and read-only ones [bc]. So a client modifier that differs from the server's is only ever a tooltip line.

### The gold base line under Apothic Attributes

**Why it turns gold** [bc]: Apothic Attributes switches on NeoForge's merged attribute tooltips (`NeoForgeMod.enableMergedAttributeTooltips()`), and draws no item attribute lines of its own. In NeoForge's `AttributeUtil.applyTextFor`, the modifier whose id is the attribute's base id (`BASE_ATTACK_DAMAGE_ID`, `BASE_ATTACK_SPEED_ID`, `BASE_ENTITY_REACH_ID`) is the base line, and every other modifier on that attribute is a child merged into it; the merged line is **gold whenever it has any child**, whatever the child's amount. So 8a's rule, that an item's `number` entry is given whenever it applies, even at 0 (8a's choice 21: the server must name the same modifiers whatever the time), would turn a sword's damage line gold for a bonus of nothing.

**The fix, on the client's tooltip only:** NeoForge's `GatherSkippedAttributeTooltipsEvent`, posted by `AttributeUtil.applyModifierTooltips` before it draws, takes `skipId(ResourceLocation)`, and a skipped modifier is removed before `applyTextFor`, so it is neither drawn nor counted as a child [bc]. Qualia listens on the client (the listener sits in `dev.acemagex.qualia.client`, so rule 4 holds whichever package the event class is in) and skips the id of every one of its own item modifiers on that stack whose amount is exactly 0. **Only a `number` entry can give one today:** 8a names an item modifier for a `through` entry, or a plain reading, only when its amount is not 0 (`EffectPlan.itemNames`: "a curve's or a reading's only when the amount is not 0, since it reads only the stack"), while a `number` entry is named always, even at 0. The skip is written for every Qualia item modifier at exactly 0 (any id `EffectPlan.isOurs` accepts on the stack), not for `number` entries alone, so a later change to `itemNames` cannot bring the gold line back. The sword's line stays green with no bonus, turns gold with a real one, and the server still gives and takes off the zero modifier as 8a requires **(choice: the skip event, not leaving the zero modifier out of the client's `ItemAttributeModifierEvent`, so nothing but the tooltip changes)**. It is not look, so `look = false` does not turn it off.

## 10. Worked examples

### A cow by its coat (the brief's look example)

`mypack:coat`, a labels quale on entities (as segment 7's `h8_coat`: `silver`, `moonlit`, `dusk`), set by a breeding rule. One look file for cows and mooshrooms, which share a model:

```json
{ "format": 1, "quale": "mypack:coat", "on": { "entities": ["minecraft:cow", "minecraft:mooshroom"] },
  "tint":     [ { "when": { "has": "silver" }, "colour": "#C8CCD8" } ],
  "overlays": [ { "when": { "has": "moonlit" }, "texture": "mypack:textures/entity/cow_moonlit.png", "render": "emissive" } ],
  "name":     [ { "when": { "has": "silver" }, "text": { "translate": "mypack.look.silver_cow" } } ] }
```

A silver calf is drawn grey-blue, its own texture multiplied by `#C8CCD8` (L8), and shows "Silver Cow" above it while the crosshair is on it; a moonlit calf has the author's moonlit pattern drawn over it, shining in the dark (L2, `emissive`); one with both has both. A mooshroom's mushrooms, being a layer, stay red. If a later mod took the model call away, the silver cow would be drawn with the wash instead, slightly filmy, with no change to the file. The texture `cow_moonlit.png` is 64 by 32, laid out like `minecraft:textures/entity/cow/cow.png` [bc], transparent except for the pattern: the author's art.

### The same coat on an Alex's Mobs mob

```json
{ "format": 1, "quale": "mypack:coat", "on": { "entities": ["alexsmobs:bison"] },
  "tint": [ { "when": { "has": "silver" }, "colour": "#C8CCD8" } ] }
{ "format": 1, "quale": "mypack:coat", "on": { "entities": ["alexsmobs:kangaroo", "alexsmobs:tiger"] },
  "tint": [ { "when": { "has": "silver" }, "colour": "#C8CCD8", "by": "vertex" } ] }
```

The bison takes the true tint through its colour argument (its model passes the colour on). The kangaroo's model drops it (installed jar), so its file asks for `by: vertex`, which tints what the model writes (two files, since `by` belongs to the entry and `on` to the file). The tiger is in that file too, but its renderer never makes the call the wrap sits on, so it gets the wash instead, with no change to the file.

### An EntityJS creature by its coat

Section 2's script: a texture per coat and a glow layer by vigour, through the read-only `Qualia` in the startup script. No look file reaches its model; a look file's glow, particles and name do (sections 6, 7).

### A strong cow that shines, on the client, beside 8a's server glow

```json
{ "format": 1, "quale": "mypack:vigour", "on": { "entities": ["minecraft:cow"] },
  "glow":      [ { "when": { "at_least": 95 }, "colour": "#FFD040" } ],
  "particles": [ { "when": { "at_least": 80 }, "particle": "minecraft:happy_villager", "every": 40, "count": 2 } ] }
```

8a's worked example gave the same cow `minecraft:glowing` from an effect file, white for every player, and server particles; this gives a gold outline and a shimmer from each client, with nothing saved on the cow. A pack picks one per mob (section 6).

### A finer ingot

`mypack:purity`, a percentage on items, and section 8's override on `iron_ingot.json`: an ingot of purity 90 or more shows the author's fine ingot; below, vanilla's. In a crafting grid, a chest or a hand, wherever the item model is drawn.

### A sword's bonus from a formula, in its tooltip

8a's H10 golden sword, whose damage `number` reads two of the stack's qualia: its tooltip now shows "When in Main Hand: N Attack Damage" with the bonus, in gold (merged, a real bonus). With both qualia at 0 the bonus is 0, and the line stays the plain green "4 Attack Damage" (skipped, section 9), while the server still names the zero modifier.

## 11. Scripts, commands and the public surface

- **Scripts:** the read-only `Qualia` object in startup and client scripts (section 2). Server scripts' `Qualia` is unchanged.
- **Java:** nothing new in `dev.acemagex.qualia.api` **(choice: a Java mod that wants a look reads values through `QualiaApi.value` with a context, as today; the look file is the public surface for look)**. Every 0.5.0 signature stays.
- **A client command, `/qualialook`,** registered through `RegisterClientCommandsEvent` (so it runs with no server permission and in multiplayer), each form returning a number as Qualia's commands do: `/qualialook list` (look files accepted), `/qualialook refused` (each named with its reason), `/qualialook status` (the switch's settings, whether each mixin applied, and which mechanisms have drawn since the last reload: the play stop reads it), `/qualialook at` (the files and entries that apply to the entity under the crosshair, and **how its tint was drawn in the last frame**: by the wrap, `by: colour` or `by: vertex`; by the wash; no tint wanted; or **not reached**, with why: its renderer is not a `LivingEntityRenderer` (naming the renderer's class, GeckoLib's for Mowzie's Mobs and EntityJS), or it is one that neither made the wrapped call nor ran its layers. Qualia records this for the crosshair's entity only, one small record written on the render thread as the frame draws it and read by the command on the same thread. It is the pack maker's tool for other mods' mobs: a `by: colour` tint that does not show, with "by the wrap, `by: colour`" here, means the model drops the colour: write `by: vertex`). **A root of its own (choice):** a client command whose root literal matches is run on the client, so a client `/qualia` root could swallow the server's `/qualia effects` **(check: `ClientCommandHandler`'s rule for a root both sides hold)**.
- **The client config,** `config/qualia-client.toml` (section 1).
- **A pack makers' page, `suite/qualia/docs/look.md`,** as `effects.md` is for 8a: the look file and every key, the reach table (section 4) with what to write when a tint does not show (`by: vertex`), the two-glows table (section 6), items by model (section 8), the read-only script object (section 2), the client config and `/qualialook`.
- **New internal packages:** `dev.acemagex.qualia.look` (the look file's reader and the pure planning code, common, no client class, so plain JUnit can test it) and `dev.acemagex.qualia.client` with `dev.acemagex.qualia.client.mixin` (section 1).

## 12. Nothing in 0.5.0 changes

Every 0.5.0 file (quale, carry, breeding, spawn and effect files) loads and means the same; the look file is a new kind in a new folder, and in `assets`, so a server never sees it. Every 0.5.0 public signature stays; nothing is added to the `api` package. Values, their saved form, their sync and the two server attachments are untouched. **The network version stays "3"**: nothing new crosses the network (look files are client resources, and the tooltip's formula reads the item files 8a already sends) **(choice)**, so a 0.5.0 server and a 0.6.0 client, or the reverse, connect and behave as 0.5.0 on the server's side. A dedicated server loads no client class and applies no mixin (section 1); `server --bare` proves it as before. The one behaviour that changes for 0.5.0's data is on a client and was promised by 8a: a `number` entry's line now shows in the tooltip (section 9). It depends on Heddle 0.5 and adds no dependency; MixinExtras ships inside NeoForge (section 1).

## 13. Tests

### Plain Java (no game)

The planning code is common and pure, so it is tested without a client:

- **`LookReaderTest`:** each part of the look file read (every list, every optional key's default); every refusal, each naming the file: the format, `on` missing or naming items, no list at all, an unknown key, a colour not `#RRGGBB`, a `render`, `by` or `show` no one has, `every` below 1, a `when` the shape refuses (late, against definitions given to the test).
- **`LookPlanTest`:** for an entity type and a set of values, which entries hold (with and without `when`; "stores a value" when there is none); overlays gathered in file then entry order; tints multiplied channel by channel, with the invisible-to-player alpha kept; the first glow and the first name win; the wash decision (section 4) as a pure function of "a tint is wanted", "the wrap tinted this entity in this render call", "the entity is invisible" and the `tint` setting; the name entry's show decision from the visibility checks, the crosshair and `show`. `TintingConsumer`'s colour arithmetic (multiplying, the wash's alpha) is tested on a recording consumer.
- **`ItemPropertyTest`:** the value an item property gives for each shape (section 8), the default, and an undeclared quale.
- **`ClientReadTest`:** the read-only script object's reads and tests on a stack, the test cache's reuse and its clearing when definitions change, and the quiet answers before definitions arrive.
- **`EffectPlanTest` gains** the tooltip rows of section 9: which Qualia item modifiers a client leaves out of the tooltip (a `number` entry at 0 skipped; one at 2 kept; another mod's modifier at 0 kept).
- **`MixinSwitchTest`:** the hard switch's text read (section 1), kept in a class of its own with no Mixin import (`dev.acemagex.qualia.mixin.MixinSwitch`, which the plugin calls), so plain JUnit runs it: no file (on), a file with no `mixins` key (on), `mixins = false` (off), odd spacing (`mixins=false`, `  mixins   =   false  `: off), a trailing comment (`mixins = false # crash in 0.6.0`: off), `mixins = true` (on), and a `mixins = false` line commented out (`# mixins = false`: on). Anything it cannot read leaves the mixins on, with one log line.
- **`TintMarks`' rows** in `LookPlanTest` (section 4): one mob, nesting both ways, an unpaired push, the shadow pass, the cap.
- **The glow snapshot:** `LookPlanTest` checks the map built for a set of entities and values (which glow, with which colour, the first glow entry winning across files).

### In the game, headless

No look can be seen on a headless server, which has no client. What a server can still show:
- **`server --bare` and `server`:** Qualia loads with its client code and its mixin config, on a dedicated server with nothing but NeoForge and Heddle, and beside the pack's mods; the log shows no mixin applied and no client class loaded (Mixin logs each config it applies: the check reads that `qualia.mixins.json` applied none) **(check: what Mixin logs for a config with only `client` entries on a dedicated server)**.
- **`node tools/suite.js check` and `mutants`:** rule 4 as extended in section 1, with a mutant for each new breach (a mixin outside a `client` package; a mixin listed outside the config's `client` list).
- **H10 keeps passing,** with one row added: an item `number` entry is still applied on the server (unchanged), and the item files a client is sent still hold it (read through the channel, as H3's sync row does in single player only).
- H1 to H9 keep passing.

### In the game, by eye: H11

Everything a person must see goes to one play stop (section 14). The client script `client_scripts/test_world/h11_look.js` also writes to the client log, where a session reads it afterwards, that the read-only `Qualia` object exists in client scripts and what it read for H11's cow: L1's binding is checked from the log, not by the author's eye.

**Test files to take out before a release:** the `h11_` quales, effect and look files, the item model and its override, the placeholder textures (section 15), H11 and its client script.

## 14. The play stop, H11: what the author does and sees

`tests/h11_qualia_look.js`, module H, as H9 is: it builds everything, the author builds nothing, and it ends asking for the author's judgment; nothing in it is a pass or a fail. Run with `/test watch start H11`, in single player, in a test world, with Qualia 0.6.0 installed. On its plot it places mobs that never move, despawn or take damage (no AI, persistent, invulnerable), each standing apart with a sign naming what to look for, and gives the player the items.

**Since the play stop (2026-12-03):** the coat's `silver` entries tint in magenta, `#E040C0`, where the rows below say grey-blue: the author found `#C8CCD8` too subtle to judge by (`suite/qualia/docs/testing.md` has the rows as they are).

| # | On the plot | Carries | Expected, by eye |
|---|---|---|---|
| 1 | a cow | coat `silver` | **L8:** grey-blue all over, its own pattern showing through, no film. "Silver Cow" above it while the crosshair is on it, gone when it is not (**L5**) |
| 2 | a cow | coat `moonlit` | **L2:** the placeholder's pale stripes drawn over its body, following its legs and head as it is drawn, shining at night (`emissive`) |
| 3 | a cow | vigour 96 | **L7:** a gold outline, seen through the plot's wall too. **L4:** green sparkles every two seconds |
| 4 | a cow | shine 96 (8a's server glow, an effect file) | a white outline (the server's glowing effect, no team) |
| 5 | a cow | shine 96 and vigour 96 | a **gold** outline: the look file's colour wins over the server's white (section 6) |
| 6 | `alexsmobs:bison` | coat `silver` and `moonlit` | **L8 and L2 on Alex's Mobs:** tinted like cow 1, with the bison placeholder's stripes over it |
| 7 | `alexsmobs:kangaroo` | coat `silver`, under a file with `by: vertex` | **L8 on a model that drops the colour:** tinted like cow 1 (section 4). If it stays its own colour, `by: vertex` does not work under the render mods |
| 7b | `alexsmobs:tiger` | coat `silver`, under the same file | **L3, the fallback:** its renderer draws the model itself, so the wrap never runs and the wash is drawn: a grey-blue film, perhaps with faint seams. Is the wash good enough to keep as the fallback? |
| 8 | `mowziesmobs:sculptor` (GeckoLib) | coat `silver`, vigour 96 | **Reach:** no tint (GeckoLib is not reached), but the gold outline and sparkles (glow and particles reach every renderer); its green boss bar shows while it is in sight (Mowzie's own). **Corrected twice while writing H11:** this row first named `mowziesmobs:lantern`, but Mowzie's Mobs 1.8.2 draws the lantern with `RenderLantern extends MobRenderer` (installed jar), so the tint would reach it; then the bluff (`RenderBluff extends MowzieGeoEntityRenderer extends GeoEntityRenderer`), which H11's review found leaves in Peaceful (`EntityBluff.tick()` discards it). The sculptor is drawn by `RenderSculptor`, also a `MowzieGeoEntityRenderer`, and stays. Not every Mowzie's mob is a GeckoLib mob: the bluff, the umvuthana, the sculptor and Umvuthi are; the lantern, the foliaath and the wroughtnaut are not |
| 9 | `kubejs:smoke_flyer` (EntityJS, the pack's smoke mob, drawn by EntityJS's GeckoLib renderer) | coat `silver`, vigour 96 | **L1, seen:** its texture is chosen in its startup script by `Qualia.test(entity, "faetouched:h11_coat", "has", "silver")`: with silver, vanilla's iron block texture (`minecraft:textures/block/iron_block.png`) over its model; without, its own. **And the reach of the glow and particles on an EntityJS creature:** the gold outline and sparkles, as row 8 |

`alexsmobs:bison`, `alexsmobs:kangaroo`, `alexsmobs:tiger` and `mowziesmobs:sculptor` are in `reference/dumps/entity_type.txt` [bc]. The bison's model passes the colour (installed jar), and the tiger's renderer skips `super.render` (installed jar, the sketch's review) [bc]. The kangaroo's model drops the colour (`ModelKangaroo` passes `iconst_m1`), and `RenderKangaroo` does not override `render` (installed jar, the fix's review) [bc]. Whether the tiger, the kangaroo and row 8 stay in Peaceful (H9 used a golem for that reason): none of the three Alex's Mobs is a `Monster` (the tiger and the bison extend `Animal`, the kangaroo `TamableAnimal`, and no Peaceful reference was found in them; installed jar). Not being a `Monster` was not enough for Mowzie's Mobs, as H11's review found: Mowzie's Mobs 1.8.2's GeckoLib mobs mostly leave in Peaceful, the test world's difficulty: `EntityBluff.tick()` discards the bluff, `EntityUmvuthana` and `EntityUmvuthi` check for Peaceful too, and `EntityElokosa` answers `shouldDespawnInPeaceful` true; `EntitySculptor` (a `MowzieGeckoEntity`, so a `PathfinderMob`) has no Peaceful check, no discard and no such override (installed jar, read with `tools/jar.js class`). Each mod's mobs get their own look files, since a look file naming an unregistered entity type is refused whole.

**Row 9's mob.** The pack has two EntityJS smoke mobs (`minecraft/kubejs/startup_scripts/smoke_entities.js`, B-046 and B-073): `kubejs:smoke_flyer`, an `entityjs:mob` drawn by EntityJS's `KubeJSEntityRenderer` (GeckoLib), and `kubejs:raccoon_copy`, drawn by Alex's Mobs' own `RenderRaccoon`, a `MobRenderer`. Only the flyer serves: the raccoon copy is a vanilla-style mob, which look files reach without L1. H11 adds one `textureResource` call to the flyer's builder (EntityJS 1.5.2's `BaseLivingEntityBuilder.textureResource(Function)`), choosing between two textures that already exist: the flyer's own placeholder (`kubejs:textures/entity/smoke_flyer.png`, 64 x 64, as its geo file's `texture_width` and `texture_height` say) and vanilla's iron block. GeckoLib maps UVs by the geo file's size, so the 16 x 16 block texture is stretched over the model: plainly different, which is all the row needs, and no new art. The call is guarded (`typeof Qualia !== 'undefined'`), so the flyer looks as before without Qualia 0.6.0, and it is marked as H11's in a comment, to come out with H11 (section 13). The flyer flies under goals from `server_scripts/smoke_goals.js`; H11 sets `NoAI` on it like every plot mob **(check: `NoAI` holds an EntityJS mob still)**.

**The steps:**

1. Walk the plot by day and at night (`/time set night`): every row as the table says. With a shader pack (Iris, if one is installed: its toggle key), look again at every row: do the tints (1, 6, 7), the overlays (2, 6), the wash (7b), the outlines (3, 4, 5, 8, 9) and row 9's texture survive the shaders?
2. `/qualialook status`: it lists all three mixins as applied and every mechanism as drawn. Look at cow 1, the kangaroo, the tiger and the sculptor in turn and run `/qualialook at` on each: "by the wrap, `by: colour`", "by the wrap, `by: vertex`", "by the wash", "not reached: not a `LivingEntityRenderer`".
2b. **The wash beside the true tint (row 7b's fair comparison):** open `config/qualia-client.toml`, set `tint = "wash"`, save, and look at cow 1 again: the same cow just seen truly tinted, now with the wash. Then set `tint = "model"` and save.
3. Open `config/qualia-client.toml`, set `look = false`, save: within a second every look-file mob loses its tint, overlay, glow, particles and name; the outlines of cow 3, the sculptor (8) and the flyer (9) go; cow 4 keeps its white outline (the server's), and cow 5 keeps an outline that turns from gold to white (the server's, its look colour gone); the fine ingot (step 4) turns plain. The flyer keeps its iron-block texture: L1 is its own startup script's read, which `look` does not cover (section 1). Set it back to `true`.
4. **Items:** the player holds two iron ingots carrying purity 95 and 10: the 95 shows the placeholder fine ingot, the 10 vanilla's (**L9**). Two golden swords under H10's formula item file: one with both qualia set shows "When in Main Hand: N Attack Damage" in gold with the bonus; one with both at 0 shows the plain green line with no bonus (section 9). An iron sword with edge 100 under H10's `through` file shows its bonus line (8a's play-stop step).
5. **A player's respawn at full health** (8a's report): H11 writes on the player a `keep` quale, `h11_life`, at 100, which an effect file turns into +10 maximum health and regeneration with no milk cure. Expected: five more hearts, filled; a regeneration icon with no timer. Drink milk: regeneration stays. `/kill` and respawn: about a tick later, every heart full at the raised maximum, regeneration back, and a chat line from H11 giving the maximum health and the kept value. Optionally the `clear` case: `h11_life_clear`, `on_death: clear`: after the respawn, base maximum, full, no effect.
6. Say, for each row and step: does it read right, and does anything look wrong (seams, flicker, a mob drawn oddly, a frame-rate drop near the plot)?

**What the author is not asked:** whether L1's script object exists in client scripts (H11's client script logs it, and the session reads the log), and anything the headless runs show. **Which questions are the author's alone:** whether the tint, the wash and the overlay look good enough; whether the gold-over-white colour rule feels right; whether the wash is worth keeping as the fallback at all **(author)**.

## 15. Placeholder textures and other test files

The mod defines no texture, model or other art. The play stop's test data needs three **placeholder textures**, each made by a script (no image generator), recorded as placeholders for the author to replace or delete:

| Path | Size | What it is, and how it is made |
|---|---|---|
| `minecraft/kubejs/assets/faetouched/textures/entity/h11_cow_moonlit.png` | 64 x 32 (the cow's own texture size [bc]) | A transparent sheet with pale blue diagonal stripes, drawn by a script; no pixel copied from vanilla's cow. Any UV layout shows stripes, which is all the test needs |
| `minecraft/kubejs/assets/faetouched/textures/entity/h11_bison_moonlit.png` | 128 x 128 (Alex's Mobs' `bison.png` [bc]) | The same stripes at the bison's size |
| `minecraft/kubejs/assets/faetouched/textures/item/h11_fine_iron_ingot.png` | 16 x 16 | `tools/placeholder-art.mjs`'s `ingot` template, recoloured pale gold through a `faetouched:item/h11_fine_iron_ingot` entry in its config (the entry's path is the path under `textures/`: `placeholder-art.mjs`, lines 183 to 184 [the sketch's review]), so the tool's lock and list record it as a placeholder |

**Answered by the author, 2026-12-03: "Yes, script them"** (for these two test textures; `AGENTS.md`'s rule is not reworded): `prototypes/test-world/placeholders.js` draws them, with its lock. **Before that answer (the plan's session, 2026-12-03): the two stripe sheets and `placeholders.js` were not to be written until the author answered** whether a script-drawn sheet may be a placeholder; the plan's session relays the answer. H11 and the look files are written against the two paths above all the same. Until the sheets exist, rows 2 and 6 draw vanilla's missing texture (the magenta and black check) as the overlay, over the whole mob: it shows the overlay is drawn, where and when, but not how a patterned sheet fits the model. The ingot goes ahead through `placeholder-art.mjs`.

**The two stripe sheets are neither kind of placeholder `AGENTS.md` names** (a recoloured template, or flat colours painted in Blockbench for a model's box UV) **(author; answered 2026-12-03: "Yes, script them", for these two test textures, the rule not reworded)**. `placeholder-art.mjs`'s templates are 16 x 16 items and blocks, and an overlay is not a model to paint in Blockbench. The sketch proposes a small script in the test world's folder, `prototypes/test-world/placeholders.js` (written with H11): plain stripes, generated, nothing copied from any texture, writing only these two files. Like `placeholder-art.mjs` it keeps a lock of the hashes it wrote and refuses to overwrite a file whose hash differs or that it did not write, so an author's replacement survives (`.claude/rules/node-tools.md`, the rule for tools that write into shared folders). The other way, within the letter of the rule: paint the two sheets as flat translucent fills in Blockbench, which shows less (a flat fill over a mob looks like a wash, so the overlay's fit to the model cannot be judged).

**Model JSON** (not art; agents may write it): `minecraft/kubejs/assets/faetouched/models/item/h11_fine_iron_ingot.json` (an `item/generated` model on the placeholder) and `minecraft/kubejs/assets/minecraft/models/item/iron_ingot.json` (vanilla's model with one override, `faetouched:h11_purity` at 90; it replaces vanilla's file while it exists, harmlessly, since without the quale the plain model shows).

**Other test files:** `minecraft/kubejs/data/faetouched/qualia/quale/h11_coat.json`, `h11_vigour.json`, `h11_shine.json`, `h11_purity.json`, `h11_life.json`, `h11_life_clear.json`; `minecraft/kubejs/data/faetouched/qualia/effect/h11_shine.json` (the server glow on cows), `h11_life.json`, `h11_life_clear.json` (one quale per effect file, 8a's choice 2); `minecraft/kubejs/assets/faetouched/qualia/look/h11_cow_coat.json` (tint, overlay and name on cows), `h11_vigour.json` (glow and particles on cows), `h11_vigour_sculptor.json` and `h11_vigour_flyer.json` (the same on the sculptor and the smoke flyer, a file per mod), `h11_bison.json`, `h11_vertex.json` (`by: vertex`, the kangaroo and the tiger), `h11_sculptor.json` (the tint that does not reach; first planned as `h11_lantern.json`, then `h11_bluff.json`, row 8); `minecraft/kubejs/server_scripts/test_world/tests/h11_qualia_look.js` and `minecraft/kubejs/client_scripts/test_world/h11_look.js`; and H11's one `textureResource` call in `minecraft/kubejs/startup_scripts/smoke_entities.js` (row 9). H10's golden and iron sword files are reused. Every one goes before a release (section 13).

## 16. Choices

1. All client code in `dev.acemagex.qualia.client`, reached through a `Dist.CLIENT` entry class; the pure planning in common `dev.acemagex.qualia.look`; common code receives the client's level through a holder.
2. The invasive code is three mixin classes for two mechanisms (the tint; the glow and its colour), listed only under the mixin config's `client`, every injector `require = 0`, MixinExtras wraps rather than redirects.
3. `tools/suite.js` rule 4 extended to mixins, with mutants; MixinExtras on the allowed list **(author)**.
4. Each piece fails to vanilla's drawing, logs once, switches itself off for the session after a throw.
5. One client config, `qualia-client.toml`, with a switch per mechanism, `tint` as `model`, `wash` or `off`, and `mixins = false` read as text before the mixins apply.
6. L1: a read-only `Qualia` in startup and client scripts with the server object's read names; quiet answers (0, empty, false) where the server object throws; a test cache of 256.
7. Look files in `assets`, not `data`: nothing crosses the network.
8. With no `when`, a look entry applies when the entity stores a value.
9. Colours as `#RRGGBB` only (particle options keep vanilla's form).
10. Across files: overlays all drawn in file then entry order; tints multiply; the first glow and the first name win.
11. Textures in look files are not checked to exist.
12. A tint by the colour argument by default, or by every vertex (`by: vertex`, through `TintingConsumer`) for models that drop the colour. The wash only when a tint is wanted and the wrap did not tint that entity in that frame; through the same consumer, at 50% alpha; never on an invisible mob, and neither are overlays.
13. The client glow only adds a yes; its colour wins over the team's whenever a client glow entry with a colour holds.
14. A name entry shows while the crosshair is on the mob by default, or always (within choice 25's checks); a mob a player named keeps its name.
15. Client particles drop `on_gain`, and spawn nothing past `particle_distance` (32).
16. L9: one generic item property per item quale, named by the quale's ID, plus one per declared label; registered when the client's definitions change, never removed; no look file for items.
17. No tint by value for items in 8b.
18. A client computes an item's `number` formula with its own level, for the tooltip only.
19. A zero Qualia item modifier (today only a `number` entry gives one; choice 28) is skipped from the client's tooltip with `GatherSkippedAttributeTooltipsEvent`, not left out of the client's modifiers.
20. A client command with its own root, `/qualialook`.
21. Nothing new in the `api` package; the network version stays "3".
22. The stripe placeholders made by a test-world script with a lock (not one of the two kinds the rules name; **the author's call, 2026-12-03: "Yes, script them"**, section 15); the ingot through `placeholder-art.mjs`.
23. The script object looks up Qualia's core at each call, not when KubeJS builds the binding.
24. The mixin config's plugin (the hard switch) lives in common code, `dev.acemagex.qualia.mixin`, since Mixin loads it on both sides.
25. A forced name tag only where vanilla's own checks (visibility, team, HUD, camera, rider) pass.
26. The client glow answers from a snapshot built each client tick on the render thread (entity id to colour), swapped whole, so its hook is safe on EntityCulling's `CullThread`; a glow follows a value one tick late.
27. The wash's mark is a small stack on the render thread (`TintMarks`), matched by entity, cleared each frame and capped at 16, so nested draws and Iris's shadow pass pair wrap and layer.
28. The tooltip skips every Qualia item modifier at exactly 0, not `number` entries alone.
29. Look files are bound into one immutable `LookIndex`, swapped whole; its lazy tag cache lives inside it.
30. `/qualialook at` records how the crosshair's entity was tinted in the last frame.

## 17. For the plan's session

- **Your seven points, where they are answered:** where the invasive code lives, how each piece fails soft and the switch (section 1); L8's reach, read from the classes, with EntityJS, GeckoLib and Alex's Mobs (section 4, the table: Alex's Mobs is reached through `LivingEntityRenderer`; about 49 of its 122 models drop the colour, which `by: vertex` reaches, and the tiger's renderer skips the call, which the wash covers); L7 beside the server's glow, which wins and what each needs (section 6); L9's route (section 8: a model through properties; no tint); L3 only as L8's fallback and when it is taken (section 4); the two things 8a left (section 9); the play stop's script with the Alex's Mobs bison and tiger and 8a's respawn step (section 14), and every placeholder texture with its path (section 15).
- **For the author:**
  1. The build's rule 4 grows to cover mixins (section 1). It changes `tools/suite.js`, which earlier segments changed only for new optional dependencies.
  2. An item tint by value is left out (section 8); a later mixin on `ItemColors.getColor` would add it.
  3. The wash's worth as a fallback is the author's eye at the play stop (row 7b).
  4. The glow's colour rule: the look file's colour over the team's (section 6).
  5. The stripe placeholders, made by a script that is neither kind the rules name (section 15). **Answered 2026-12-03: "Yes, script them"** (for these two test textures; `AGENTS.md`'s rule is not reworded).
- **The sketch's review** (FAIL on `85351072`, sixteen findings) is answered in the next commit: the wash and `by: vertex` colour every vertex through `TintingConsumer`, so they reach models that drop the colour; nothing is drawn on invisible mobs; the wash and overlays are skipped on invisible mobs; the hard switch's plugin moved to common code; the binding looks Qualia up late; the tiger is read as it is drawn; forced name tags keep vanilla's checks; and the smaller corrections.
- **The plan's session's answer (2026-12-03), folded in:** a wrap's try covers only Qualia's decision, and `original.call` runs once on every path (section 1); the wash's mark is a stack that survives nesting and Iris's shadow pass (section 4); the glow's hook answers from a snapshot, safe on EntityCulling's `CullThread` (section 6), and every lookup reads one immutable index (section 1); `/qualialook at` says how the tint was drawn, and the nine unread Alex's Mobs renderers are named (sections 4, 11); 8a never gives a `through` entry at 0, and the skip covers every Qualia item modifier at 0 (section 9); H11 row 9, an EntityJS smoke mob by L1, and step 2b, the wash on cow 1 (section 14); `MixinSwitchTest` (section 13); label IDs (section 8); the pack makers' page `look.md` (section 11). Its answers to the author's points, which the author may overrule: rule 4 extended to mixins, go (each new allowance as narrow as section 1 says, each with a mutant, the reason in `tools/suite.js`'s comment); no item tint, build without it, recorded as open with the author; the wash's worth, at the play stop; the glow's colour rule, go; the stripe sheets, wait (section 15).
- **Folded into 8b's first build commit,** as agreed: `suite/qualia/gradle.properties`'s `mod_description`, which still says "carried by items and fluids" (entities since 0.4.0).
- **Nothing is needed from Heddle:** the client reads formulas with Heddle's public `HeddleApi.rules(HolderLookup.Provider)` and `RuleContext.of(Level)`.
- **The tint modes addendum (section 18, 2026-12-03)** answers your seven points a to g on `colourise` and `hue_shift`; no code for them before your answer, and no "ready to merge" for 0.6.0 until their slice is in.
- **Not reached, by design, and why:** GeckoLib mobs' tint and overlay (a mixin naming GeckoLib is compatibility code: the research note's L6, out); a tint on an EntityJS creature (EntityJS has no colour setter; textures per value through L1 instead).

## 18. Addendum (2026-12-03): three tint modes, multiply, colourise and hue shift

**Amended by 0.7.0** ([api-sketch-0.7.md](api-sketch-0.7.md)): the stand-ins go by the colour route only (no `by: vertex`, no wash), a `multiply` is recoloured into the texture too, and `tint` is a boolean. This section stays as the design record of 0.6.

**Why.** The author asked whether a tint works like colourising, where the texture is first made grey so that the tint becomes the whole palette, or like a hue shift, and would like to pick any of the three. The plan's session agreed four points: the built multiply stays the first mode (sections 4 and 16, choice 12, unchanged), this addendum describes the other two, they are built as a slice of their own once the plan's session agrees it, and the tint entry's format ships once, with all three, in 0.6.0 (so "ready to merge" waits for that slice). Its expected route, which this addendum follows: recolour the texture itself on the client, register the result as a dynamic texture, cache it by source texture, mode and colour; no custom core shader. **Built** in `cb517352` and its review fixes, once the plan's session agreed it (2026-12-03); the notes marked "settled in the build" were read for it. Sources: a researcher's read of the classes for this addendum (`LivingEntityRenderer`, `SimpleTexture`, `DynamicTexture`, `HttpTexture`, `TextureManager`, `NativeImage` in the game's jars; Iris 1.8.14 and Sodium 0.8.14 grepped through their inner jars; Alex's Mobs 1.22.10's tiger, kangaroo and bison renderers; EntityJS 1.5.2's `KubeJSEntityRenderer` and GeckoLib 4.9.4's `GeoRenderer`), marked [bc] where it was read; and a prototype of the arithmetic below, `prototypes/qualia-tint-modes/recolour.js`, run over every 8-bit colour where it says so [proto].

### a. The tint entry's new key, and the arithmetic

| Key | Meaning |
|---|---|
| `mode` | Optional. `multiply` (the default: exactly as section 4), `colourise` or `hue_shift` |
| `colour` | `"#RRGGBB"`. Required for `multiply` and `colourise`. Optional for `hue_shift`, where it is used only as the stand-in (c, below) |
| `degrees` | A whole number from -360 to 360. Required for `hue_shift`, refused for the other two. Read modulo 360 into 0..359 (-170 is 190), so 0 and 360 draw the texture as it is |
| `by` | `colour` or `vertex`, for `multiply` only (section 4). The reader refuses it on the other two modes: they recolour the texture, not the vertices |

`"mode": "colorize"` is refused with "did you mean `colourise`?", since every other word in a look file is spelt the British way (`colour`) **(author: the spelling)**. Like every look-file error, a refused entry refuses its file, logged with the reason.

All three keep each pixel's alpha. `colourise` and `hue_shift` leave a pixel with alpha 0 exactly as it is. Channels are 0 to 255; the two new modes work in doubles and round once at the end, `round(v) = floor(v * 255 + 0.5)` clamped to 0..255. HSL below is the usual one (`L = (max + min) / 2`; `S = d / (max + min)` when `L <= 0.5`, else `d / (2 - max - min)`; the hue from whichever channel is largest, in degrees), with the usual inverse.

- **`multiply`** (built): each channel `(p * c + 127) / 255` in integers (`LookPlan.multiplyChannel`), done on the vertex colour as section 4 says; the GPU then multiplies the texture by it. White leaves the texture as it is; nothing gets lighter.
- **`colourise`**: the pixel's own colour is thrown away and only its brightness kept, then dressed in the entry's hue and saturation. Step by step:
  1. the pixel's brightness, as Rec. 709 luma on the stored values: `Y = (2126 r + 7152 g + 722 b) / 10000 / 255` (0 to 1; the weights sum to 10000, so a grey `(v, v, v)` has `Y = v / 255` exactly);
  2. the entry colour's `Hc`, `Sc`, `Lc` in HSL;
  3. the new lightness, on a line through three points, black to black, the middle grey `m = 128 / 255` to `Lc`, white to white: `L' = Y / m * Lc` when `Y <= m`, else `Lc + (Y - m) / (1 - m) * (1 - Lc)`;
  4. the pixel becomes `HSL(Hc, Sc, L')`, rounded.

  So: **the pixel `(128, 128, 128)` becomes exactly the entry's colour** (no channel off by even 1, over every third 8-bit colour [proto]); black stays black and white stays white; darker pixels give darker shades of the colour and lighter ones lighter, so the texture's shading survives and its own colours do not. A grey entry colour (`Sc = 0`) gives a grey texture. GIMP's "Colorize" was the model, but its lightness rule (`L' = Y + (1 - Y) * l` for `l = 2 * Lc - 1 >= 0`, `Y * (1 + l)` below) lifts black: tried first, it turned a black pixel `(6, 14, 26)` under `#3A7BD5`, which would grey a texture's dark outlines, so the three-point line replaced it [proto: the prototype prints that rule's result beside the chosen one].
- **`hue_shift`**: each pixel's HSL hue turned by `degrees`, its saturation and lightness kept: `HSL((H + degrees) mod 360, S, L)`. Greys, black and white have no hue and never change (none of the 256 greys moved under five shifts [proto]); pure red turns to pure green at +120 and to pure blue at +240 or -120 [proto]; 0 degrees gives back every one of the 16,777,216 colours exactly, and 360 every one tested (each 16th) [proto]. A hue shift keeps a muted colour muted: a brown cow turned to blue is a greyish blue, not the blue a `colourise` gives. HSL hues are not equally bright (yellow is lighter than blue at the same L), so a large shift can make a texture look lighter or darker; that is the usual image-editor behaviour.

**What the three do to a cow, with `#3A7BD5` (HSL 214.8°, 0.65, 0.53) and 190 degrees** [proto; the pixels are illustrative browns and a near-white, not read from `cow.png`]:

| Pixel | `multiply` | `colourise` | `hue_shift` 190 |
|---|---|---|---|
| dark brown `(76, 58, 44)` | `(17, 28, 37)`, near black | `(23, 58, 106)`, dark blue | `(44, 57, 76)`, dark grey-blue |
| brown `(110, 85, 62)` | `(25, 41, 52)` | `(33, 84, 155)`, the colour's blue | `(62, 79, 110)`, grey-blue |
| white patch `(230, 230, 230)` | `(52, 111, 192)`, mid blue | `(216, 229, 247)`, pale blue | `(230, 230, 230)`, still white |

**Across entries** (choice 10 extended): every `multiply` entry that holds still multiplies with the others (built). Of the `colourise` and `hue_shift` entries that hold, **the first one wins**, in file ID then entry order, as the glow and the name already do; the texture is recoloured once, never twice. A winning texture mode and holding multiplies both apply: the recoloured texture is drawn and the vertex colour multiplies it, as on any texture.

**Plain JUnit:** a pure `Recolour` class in common `dev.acemagex.qualia.look` (beside `LookPlan`) maps an `int[]` of ARGB pixels to a new one for a mode and its argument. `RecolourTest` checks the properties above on small arrays: grey 128 to the exact colour for a spread of colours; black and white kept; a grey colour giving greys; alpha kept and alpha-0 pixels untouched; hue 0 and 360 the identity over a sample; greys fixed under any shift; red +120 green, +240 and -120 blue; and the table above, pixel for pixel. `LookReaderTest` gains: each mode's required and refused keys, `by` refused outside `multiply`, `degrees` bounds and modulo, `colorize` refused with its hint. `LookPlanTest` gains: the first texture mode wins, multiplies still combine beside it; `TintMarks.has` (b) finds a mark without taking it, and a `take` after it still finds it. `RecolourCacheTest` covers the cache's bookkeeping (e).

### b. Where the texture is chosen, and the injection

`LivingEntityRenderer.getRenderType(LivingEntity, boolean, boolean, boolean)` (protected) calls `getTextureLocation(Entity)` **once**, at offset 2, keeps the result in a local, and uses that one location for all three of its answers: `itemEntityTranslucentCull(location)` for a mob invisible but shown see-through to this player, `model.renderType(location)` for the body, `RenderType.outline(location)` for a glowing mob [bc]. NeoForge's patch to the method changes only its tail; the call is still at offset 2 [bc]. `render` asks `getRenderType` once, before the model's `renderToBuffer` call that section 4 wraps [bc].

**The injection:** a second MixinExtras **`@WrapOperation` on that `getTextureLocation` call inside `getRenderType`**, which returns the recoloured texture's location when a texture mode holds, and otherwise the original's. **It stays in `LivingEntityRendererMixin`**: same target class, a second handler beside the tint wrap, `require = 0` like every Qualia injector (the mixin config's `defaultRequire` is 0), listed under `client` only. The entity is the call's own argument, so no `@Local` is needed. What it reaches:

- the body, in every case, including the see-through one;
- the glow outline: it is drawn with the same location, and since the alpha is kept, the outline's silhouette is unchanged;
- **not layers**: a layer draws through its own render type and never asks `getRenderType`. Most choose their own texture (wool, armour, eyes, Qualia's own overlays); a few draw the parent's, through `RenderLayer.getTextureLocation`, which asks the renderer directly and is not reached either (vanilla's slime outer layer [bc, the addendum's review]; d). Qualia's wash layer asks `getTextureLocation` itself, unswapped. With a texture mode it draws only where the tint's wrap does not run (the tiger), and only when a multiply is wanted: when the swap did not run, over the original location (the stand-in's fallback, c, and any real `multiply` entry, a `hue_shift` with no colour included); when the swap did run, for a real `multiply` entry beside the winning texture mode, over the recoloured location (below).

**How it fails soft**, as section 1's pieces do:

- the handler's own decision runs inside a try (`RuntimeException | LinkageError`), and the original call is made exactly once on every path, outside it;
- after a throw, texture modes switch themselves off for the session and log once; the mob gets the stand-in (c);
- a texture that cannot be read or recoloured logs once per source texture (`qualia: cannot recolour minecraft:textures/entity/... (<reason>); drawing it with the colour multiplied instead`), and is remembered as failed for the session, so it is not retried each frame;
- if the injector does not apply, nothing is logged by Mixin (section 1); Qualia logs once the first time a texture mode holds and the handler never ran in the session, and draws the stand-in;
- a new switch in `qualia-client.toml`, `recolour = true`, turns texture modes off without a restart (the stand-in then draws); `look = false` and `mixins = false` turn them off with everything else;
- the existing `tint` switch (section 1) covers all three modes: `tint = "off"` draws no tint at all, so no recolour and no stand-in either; `tint = "wash"` leaves the tint's wrap idle, so texture modes still recolour (the swap is not the wrap), and where they cannot, the stand-in is drawn by the wash; `tint = "model"` (the default) is as described here.

**Knowing whether it ran.** The stand-in must be drawn exactly when a texture mode holds and the texture was *not* swapped for that entity in that `render` call. The swap runs in `getRenderType`, before the base model's draw and before Qualia's layer, in the same `render` call [bc]. So the swap pushes a mark, as the tint's wrap does, on a second `TintMarks` stack (same class, same rules: matched by entity, taken with everything above it, cleared each frame, capped at 16). **Only Qualia's layer takes it**, since it runs last. The tint's wrap, which runs between the two, only reads it, through a new `TintMarks.has(entity)` that looks from the top for the entity by identity and removes nothing. So:

- the wrap: if the mark is there, the texture is recoloured, and it applies only the holding multiplies; if not, it adds the stand-in (`by: vertex`), and pushes its own tint mark as built;
- the layer: takes the recolour mark (to know whether the swap ran) and the tint mark (as built), and draws the wash only when a multiply, real or stand-in, is wanted and the tint mark is missing (the tiger). It washes over the location the body was drawn with: the recoloured one when the recolour mark was there (named by its key, e, so the layer derives it without storing it), the original otherwise.

Unpaired marks behave as section 4 says for the tint's marks: taken with the next match below them, or cleared at the next frame.

### c. Which textures can be read back, and what a mob gets otherwise

A texture's pixels are not kept on the CPU after upload: `SimpleTexture` reads the image, uploads it and frees it (`NativeImage.upload(..., autoClose = true)`) [bc]. Reading them back from the GPU (`NativeImage.downloadTexture`) works only on the render thread and stalls it [bc]; it is not used. Instead **the recolour reads the source again from the resource manager**: `ResourceManager.getResource(location)`, then `NativeImage.read(stream)`, a plain decoder with no GL calls, which the game itself runs on loader threads [bc]. So the rule is simple: **a texture is readable when a resource stands behind its location.**

| Texture | Readable? | Why |
|---|---|---|
| Vanilla and modded mob textures, in a jar or a resource pack | Yes | Plain resources, loaded by `SimpleTexture` [bc] |
| A KubeJS asset (`kubejs:textures/...`), an EntityJS creature's texture | Yes | Plain resources |
| A resource pack's replacement of any of these | Yes, the replacement | The resource manager answers with the top pack's file; a resource reload drops the cache (e) |
| A player's downloaded skin | **No** | `HttpTexture`: downloaded to the skins cache folder, uploaded, freed, and its location (`skins/<hash>`) has no resource [bc]. The default skins (Steve, Alex and the rest) are resources and are readable |
| Another mod's dynamic texture | **No** | Registered at run time with no resource behind it; its pixels may change every frame |
| An animated mob texture | Depends | Vanilla has none: of the 524 PNGs under `textures/entity/` in the 1.21.1 client jar, with 16 `.mcmeta` files beside them (14 of them villager hat settings), the only animated ones are the conduit's wind and wind_vertical, a block entity's [bc]. A mod that animates by changing the location each frame gets each frame recoloured and cached separately (bounded by e); one that animates by drawing into a dynamic texture is not readable |
| A texture whose `.mcmeta` asks for `blur` or `clamp` | **Treated as unreadable** | A `DynamicTexture` uploads without them [bc]. **Settled in the build** (a scan of every `assets/*/textures/entity/` PNG and `.png.mcmeta` in the mods folder's 280 `.jar` files at the time (279 enabled now: Unium, which the author added on 2026-12-03, was most likely still enabled then and is disabled while we test; a performance mod with no entity textures), nested jars opened: 2,568 entity textures, 16 `.mcmeta` files): one sets either, Fairy Lights' `connections.png` (`clamp`), which is not a living mob's texture, so no mob in the pack is affected |
| An atlas location | No | Stitched on the GPU; no single resource |

**What a mob gets when its texture cannot be recoloured, and in every other case the swap did not run** (not readable, failed, deferred by the per-frame budget (e), the cache full of textures in use (e), texture modes switched off, the injector not applied, a renderer that does not ask `getRenderType` (d)): **the stand-in, a `multiply` by the entry's `colour`**, through the built path: the tint's wrap, always **`by: vertex`**, so it reaches the models that drop the colour too (slower under Sodium, section 4, but drawn only when a recolour cannot be), and the wash where the wrap does not run. A `hue_shift` entry with no `colour` has no stand-in, and the texture is drawn as it is. `/qualialook at` says which, on the mob:

- `texture: colourise #3A7BD5, recoloured (qualia:recoloured/colourise/3a7bd5/minecraft/textures/entity/cow/cow.png)`
- `texture: colourise #3A7BD5, not recoloured: no resource behind skins/1a2b... (a downloaded skin); multiplied by #3A7BD5 instead, by the wrap, by: vertex`
- `texture: hue_shift 190, not recoloured: its renderer did not ask getRenderType; no stand-in (the entry has no colour)`

`/qualialook status` gains a line: textures held, of the cap; pixels held, of the cap; two counts since the game started, textures made and textures released (each release, by eviction or by `releaseAll`, counts once); textures that failed this session, by name; misses deferred by the budget.

### d. What it reaches that the multiply did not, and what it still does not

**Newly reached:**

- **Models that drop the colour** (Alex's Mobs: about 49 of 122, the kangaroo, moose and seal among them, section 4): a recoloured texture does not depend on the vertex colour, so no `by: vertex` is needed, as long as the renderer asks `LivingEntityRenderer.getRenderType`. The kangaroo's and the bison's renderers override neither `render` nor `getRenderType` [bc], so they are reached. Of the other 47, whether each renderer overrides `getRenderType` is unread; `/qualialook at` tells on the mob.
- **The tiger, mostly:** `RenderTiger.render` skips `super.render`, so the tint's wrap never runs on it (it gets the wash), but it still asks `getRenderType`, and its override calls `super.getRenderType` (the swap is reached) except while the tiger is stealthed, when it builds `itemEntityTranslucentCull(getTextureLocation(...))` itself [bc]. So a tiger is recoloured, and while stealthed gets the stand-in, which for a tiger is the wash (section 4).
- **An EntityJS creature, through the read-only `Qualia`** (section 2): a new read, `Qualia.recoloured(texture, mode, colourOrDegrees)`, returns the location of the recoloured copy as a string (or `texture` itself when it cannot recolour, never throwing), which a creature's `textureResource` function returns: EntityJS parses a string result as a location, and its renderer builds an ordinary render type from it and binds it through the texture manager [bc for both; the bind inferred from the render-type factories, not run]. For example `entity => Qualia.test(entity, 'faetouched:h11_mode', 'has', 'colourise') ? Qualia.recoloured('kubejs:textures/entity/smoke_flyer.png', 'colourise', '#3A7BD5') : 'kubejs:textures/entity/smoke_flyer.png'`. **Where it lives:** the read-only object is common code (`compat/kubejs`, section 2), which names no client class (rule 4), so it reaches the recolour cache through a holder in common `dev.acemagex.qualia.look`, a small interface (texture, mode, argument, answering a location) whose default answers `texture` unchanged, and which the client entry point sets to the cache, as section 1 does for the tooltip's level; on a server the default stays. It is a read on the script object, not EntityJS code: it works for any script that is asked for a texture on the render thread. Called off the render thread (a server, a startup script's load), or with `look = false`, `tint = "off"`, `recolour = false` or texture modes switched off after a throw, it returns `texture` unchanged (logging once off the thread): unlike the value reads, which `look` does not cover (section 1), it makes a look, so the look switches cover it. A creature has no multiply, so it has no stand-in: it is drawn with its plain texture. Since a script can pass any colour, its keys count against a separate bound (e).

**Still not reached:**

- **Layers** (a sheep's wool, armour, a spider's eyes, a villager's clothes): each draws its own texture, as for the multiply.
- **Layers that draw the parent's texture** through `RenderLayer.getTextureLocation`, which asks the renderer's `getTextureLocation` directly (vanilla's `SlimeOuterLayer` [bc, the addendum's review]): a recoloured slime keeps an unrecoloured outer shell over a recoloured core. Reaching them is a third wrap, on `RenderLayer.getTextureLocation`, not proposed: it would also catch layers that ask for the parent's texture for other reasons. **(author: leave the slime's shell as it is?)**
- **GeckoLib mobs with no script** (Mowzie's Mobs' sculptor, bluff and the rest): `GeoEntityRenderer` is not a `LivingEntityRenderer`; reaching it is a mixin naming GeckoLib (`GeoRenderer.getTextureLocation`, or the call at offset 63 of `defaultRender` [bc]), compatibility code, out. **(author: GeckoLib stays out?)**
- **A renderer that never asks `getRenderType`**, or overrides it without calling `super` (the tiger's stealth branch): the stand-in. Of Alex's Mobs' ten renderers that override `render` (section 4), whether each asks `getRenderType` is unread except the tiger's.
- **Unreadable textures** (c): the stand-in.

### e. Cost and bounds

- **Which thread:** the render thread, where `getRenderType` runs. A recolour on the first sight of a source, mode and argument reads the PNG and recolours it there, synchronously, and registers it with `TextureManager.register`, which has no thread check but keeps a plain map, so it must be called on the render thread [bc; "plain map, so render thread only" inferred]. That is what the game itself does the first time it draws any entity texture (`TextureManager.getTexture` loads an unregistered `SimpleTexture` on the spot). A `DynamicTexture` built on the render thread uploads at once; it keeps its `NativeImage` for later re-uploads [bc].
- **A budget per frame:** at most 4 new recolours **or 262,144 pixels** a frame, whichever comes first, one texture always allowed however big (the plan's session, 2026-12-03: synchronous on the render thread, so bounded by work). A texture's size is read from its PNG header before it is made, so one that would pass the pixel budget waits (unless it is the frame's first) and none is decoded for nothing. A miss past the budget draws the stand-in that frame and is recoloured in a following one. **Measured** (built `Recolour.apply` on the textures' real pixels in a fresh JVM, Java 21, 16 processors; the game's PNG decode and upload not included): vanilla's cow, 64 x 32, 0.84 ms for the first `colourise` and 0.39 ms for the first `hue_shift`, 0.02 to 0.04 ms warm; the largest living mob texture among the pack's mods, Alex's Caves' tremorzilla at 512 x 512 (exactly the pixel budget), 1.15 ms and 5.42 ms first, 0.84 ms and 2.49 ms warm (the one bigger entity texture, 1024 x 1024, is EntityJS's sample `kubejs:textures/entity/wyrm.png`, which no entity type uses). `/qualialook status` gives the slowest whole recolour (read, decode, recolour, register) of the run, measured in the game at the play stop.
- **The cache:** keyed by source location, mode and argument (the colour, or the degrees modulo 360). Each entry holds a `NativeImage` (width x height x 4 bytes) and a GPU texture of the same size: a 64 x 64 entry is about 32 KB in all, a 128 x 128 one about 128 KB. **Capped at 256 entries and at 4,194,304 pixels** (16 MB on each side), whichever comes first, and emptied least recently used first. **An entry used in this frame or the last is never dropped**: a render type made from its location may still be waiting in a buffer to be drawn, and drawing a released location would fall back to loading it as a plain texture, which finds no resource and draws the missing-texture checker. Drops happen at the start of a frame, before anything is drawn (`RenderFrameEvent.Pre`, where `ClientLook.frame()` already runs); a dropped key asked for again before then is taken back, never made anew, since its key-named location is the waiting texture's own (found in the build). When every entry is in use, a new recolour is not made and the stand-in draws.
- **Locations are named by their key**, `qualia:recoloured/<mode>/<rrggbb or degrees>/<source namespace>/<source path>`, so a texture dropped and made again gets the same location. That matters because the game remembers every render type it has made for a location for the rest of its run, worlds included. **Settled in the build** [bc, `RenderType` and `Util` in the 1.21.1 client jar]: `ENTITY_CUTOUT_NO_CULL`, `ITEM_ENTITY_TRANSLUCENT_CULL` and their kin are made by `Util.memoize`, whose `Util$10` and `Util$11` keep a `ConcurrentHashMap` filled through `computeIfAbsent` and never emptied. Named by key, the remembered set grows only with the distinct keys, and those come from look files, whose colours are fixed: a value only picks between entries. Script keys (`Qualia.recoloured`) can be any colour, so they are **bounded at 1,024 distinct keys for the game's run** (kept across a resource reload or a new world, as the render types they bound are); past it the read returns `texture` unchanged and logs once.
- **Released** (`TextureManager.release`, which frees the GPU texture and the `NativeImage` [bc]): every entry, and the failed list, on a resource reload (in `LookLoader`'s apply, through `ClientLook.setResources`, on the render thread; the game's own reload re-registers a `DynamicTexture` without re-reading its pixels [bc], so the copies would go stale otherwise) and on leaving a world (`ClientLook.loggedOut()`, which already resets the look state); single entries on eviction.
- **What checks it:** the bookkeeping is a pure class, `RecolourCache` in common `dev.acemagex.qualia.look`, generic over a texture handle and handed a release callback, so plain JUnit (`RecolourCacheTest`) checks it with fake handles: the two caps, least recently used out, nothing used in this or the last frame dropped, a full cache of in-use entries refusing a new one, the budget of 4, the 1,024 script keys, keys named as above, and every handle released exactly once on `releaseAll` (the reload and the logout call it). **Not checked by any test:** that the client really calls `releaseAll` on a resource reload, and what `TextureManager` does with the calls; a headless server loads no client code, and F3 + T is not used (it runs the heap out in this pack). The logout path is seen at the play stop (g), through the status line's "released" count; the reload path is listed as unchecked.
- **Iris and Sodium:** Sodium has no hand in entity textures; it reads `AbstractTexture` only for its chunk shaders [bc]. Iris tracks texture ids generically and runs its own `DynamicTexture`s, so a recoloured texture is bound and drawn like any other [bc for both facts; how it looks under a shader pack inferred, not run]. **One loss under Iris:** its PBR loaders exist only for `SimpleTexture` and atlases, so a recoloured texture gets no `_n`/`_s` companions, and a shader pack with a PBR resource pack draws that mob with default normals and specular, flat [bc]. No custom shader, so nothing Iris does to the core shaders can break it. The play stop looks with a shader pack (g).

### f. `by: vertex` and the wash, beside the new modes

**Recommendation: keep both, and the multiply, exactly as built**, unless the author says otherwise. They still earn their keep:

- the multiply costs no memory and no first-sight work, and reaches what a recolour cannot: downloaded skins and other unreadable textures (c);
- the multiply is the stand-in for both new modes, so `by: vertex` and the wash are how the stand-in reaches the models that drop the colour and the tiger;
- `by: vertex` stays the cheap fix for a `multiply` on a colour-dropping model, when a pack maker does not want a recolour; a `colourise` with the same colour is the other fix, at the cost of a cache entry.

Not proposed, for later if wanted: a `multiply` done on the texture rather than the vertices (a fourth `by`), which would make `by: vertex` and the wash unnecessary wherever the texture is readable.

### g. H11: the three modes side by side

New test data: a quale `faetouched:h11_mode` (labels `multiply`, `colourise`, `hue_shift`, on entities) and a look file `h11_modes.json` on `minecraft:cow`, three entries keyed by the labels: `multiply` `#3A7BD5`; `colourise` `#3A7BD5`; `hue_shift` 190 degrees with `colour` `#3A7BD5` as its stand-in (190 turns the cow's brown, near 27°, to near 217°, the colour's hue). One more look file, `h11_modes_am.json`, gives the kangaroo and the tiger `colourise` on the same label (a file of its own, so a missing Alex's Mobs refuses only it). A third row of the plot, between the two built ones:

| Row | Mob | Value | What the author should see |
|---|---|---|---|
| 10 | cow | mode `multiply` | the cow darkened and blued: its white patches mid blue, its browns near black |
| 11 | cow | mode `colourise` | a blue cow with its shading kept: dark blue where it was dark brown, pale blue where it was white |
| 12 | cow | mode `hue_shift` | a grey-blue cow whose white patches stay white |
| 13 | `alexsmobs:kangaroo` | mode `colourise` | blue, though its model drops the colour (no `by: vertex`) |
| 14 | `alexsmobs:tiger` | mode `colourise` | blue, though the tint's wrap never runs on a tiger (its stealth branch, which would get the wash, is not shown: H11's mobs have no AI) |
| 15 | `kubejs:smoke_flyer` | mode `colourise` (no coat) | its own texture colourised in `#3A7BD5`, by its script's `Qualia.recoloured`; row 9 (coat silver) keeps the iron block |

Row 15 needs the flyer's `textureResource` function in `startup_scripts/smoke_entities.js` to test `h11_mode has colourise` first (the example in d), then row 9's `h11_coat has silver`, then its own texture; H11 summons row 15 with `h11_mode` `colourise` only. Rows 13 to 15 are placed only when their mods are loaded, as rows 6 to 9 are.

Steps, added to section 14's: `/qualialook at` on rows 10 to 14 (10 "multiply, by the wrap"; 11 and 12 "recoloured" with their locations; 13 "recoloured"; 14 "recoloured"); `/qualialook status` (the cache line: a handful of textures, none failed); with a shader pack, rows 10 to 14 again; `recolour = false` in `qualia-client.toml`: within a second rows 11 to 14 fall back to the multiply in `#3A7BD5` (row 12 through its stand-in colour; the kangaroo too, the stand-in being `by: vertex`; the tiger by the wash), row 15 to its plain texture, row 10 unchanged; set it back; then run `/qualialook status` and note "held" and "released", leave the world and come back to it, and run it again: "released" has grown by at least the "held" noted (the logout release; "held" alone cannot show it, since the rows refill the cache within a frame or two of coming back). The resource reload's release is not checked by eye (F3 + T is not used: it runs the heap out in this pack) and stays unchecked (e).

### h. Choices this addendum adds, and what it asks the author

31. Texture modes recolour a copy of the source texture on the client, registered as a dynamic texture and cached by source, mode and argument; no shader.
32. `colourise` keeps Rec. 709 luma and maps it through black, middle grey to the colour, and white; `hue_shift` turns the HSL hue; both keep alpha and leave alpha-0 pixels alone.
33. The first holding texture mode wins; multiplies still combine beside it.
34. The swap is a second wrap in `LivingEntityRendererMixin`, on `getTextureLocation` inside `getRenderType`, with its own mark stack, which only Qualia's layer takes and the tint's wrap reads with `TintMarks.has`.
35. A texture is readable when a resource stands behind its location; anything else gets the stand-in, a multiply by the entry's `colour`, `by: vertex` (none for a `hue_shift` without one).
36. Render thread only, 4 new recolours or 262,144 pixels a frame (one always allowed), 256 entries and 4,194,304 pixels, least recently used out but never one used in this or the last frame; all released on a resource reload and on leaving a world; locations named by key.
37. `Qualia.recoloured` on the read-only script object, through a holder the client entry point sets, bounded at 1,024 script keys for the game's run; `look = false`, `tint = "off"` and `recolour = false` make it answer its texture unchanged.
38. `recolour = true` in the client config; `tint = "off"` turns all three modes off, `Qualia.recoloured` included; `tint = "wash"` leaves texture modes on with the wash as their stand-in.
39. The cache's bookkeeping is the pure `RecolourCache`, tested in plain JUnit; the client's calls into `TextureManager` are not.

**For the author:** the three modes and the arithmetic above (does `colourise`'s "middle grey becomes the colour" match what was meant by colourising?); the spelling `colourise` rather than `colorize`; GeckoLib mobs stay out (d); the slime's outer shell left unrecoloured (d); the PBR loss under shader packs (e); keeping `by: vertex` and the wash (f).

**The plan's session's answer (2026-12-03), folded in:** the addendum agreed as of `599256e9`, the slice built at once, with four changes: the budget counts pixels too (e, with both measurements); the pack makers' page has a "which mode do I want" table, with "a player's own skin is never recoloured, it gets the multiply" and "a layer keeps its own colours" (`look.md`); the two **(check)** items settled in the build (c and e); a further wording finding goes into the next commit on the sketch, with no review round of its own. Its answers to the author's points, which the author may overrule: GeckoLib stays out (already the author's call, "A compatibility mod feels like the more proper solution in the end"); the slime's outer shell stays unrecoloured, no third wrap; the PBR loss accepted, one sentence on the pack makers' page; `by: vertex` and the wash kept as built, the "multiply on the texture" idea to the review round, not this slice; `colourise`'s arithmetic judged by the author on rows 10 to 12; `colourise` as written, with the hint for `colorize` (whether every file kind should accept American spellings too is a question it puts to the author, not this slice's).
