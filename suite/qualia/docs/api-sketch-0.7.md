# Qualia 0.7.0: the wash replaced by a multiplied texture, on paper

Backlog B-102, after segment 8b's play stop. The author, 2026-12-03, on replacing the colour wash with a multiplied copy of the texture: "Replacing wash sounds correct. Run with that." This sketch says what changes before any code; it builds on 0.6.1 as merged (`9a6f06ea`) and on `api-sketch-0.6.md` (sections 4 and 18, which it amends). **Built as written in 0.7.0** (agreed by the plan's session as of `d0aa1b68`, 2026-12-03).

**Why** (the wash's diagnosis, sent to the plan's session on 2026-12-03 and recorded in Qualia's contract): the wash is a second, see-through copy of the mob's texture drawn over the same geometry in `entity_translucent` (no backface culling, depth written). On vanilla models the body goes through Sodium's fast cube path and the wash through vanilla's, so their depths differ in the last bits and the film z-fights (cows 1 and 10). Beside an overlay it is one more coplanar pass whose order with the overlay the buffer source decides (the bison). It is half strength by design (the bison and the kangaroo seemed untinted with a subtle colour). Recolouring the texture, which 0.6.0's `colourise` and `hue_shift` already do, has none of these problems: the body is drawn once, with a texture already multiplied.

**Words used here:** *the texture route* is the swap of 0.6.0 (section 18 b of the 0.6 sketch) giving the body a multiplied copy of its texture; *the colour route* is the wrap on `renderToBuffer` multiplying the colour the model is passed (0.6.0's `by: colour`). 0.6.0's `by: vertex`, which multiplied every vertex the model wrote, is removed.

## 1. What a pack maker writes

A tint entry with `mode: multiply` (the default) takes a `colour` and nothing else: **Qualia chooses the route** (section 2). The `by` key is gone.

| Written | 0.7.0 does | Why |
|---|---|---|
| `"by": "vertex"` or `"by": "colour"` in a tint entry | **Refused, with a hint**: `"by" is gone in 0.7.0: Qualia picks the route itself; remove it`. The file is refused whole, as for any unknown key, and named in `/qualialook refused` | The reader refuses unknown keys everywhere; reading and ignoring one key would be the only exception. The only 0.6.x look files are H11's (the author's test files), which this change updates |
| `tint = "wash"` (or `"model"`, `"off"`) in `config/qualia-client.toml` | **Corrected by NeoForge at the first load**: `tint` becomes a boolean (`true`, the default, or `false`), like `glow` and `particles`. A string fails the spec's check (NeoForge 21.1.265's boolean validator takes only a boolean or the strings `"true"`/`"false"`), so NeoForge logs one line ("Configuration file ... is not correct. Correcting"), backs the file up (`qualia-client-1.toml.bak`) and writes `tint = true`; every other value is kept. A player who had `"off"` gets the tint back on and sets `tint = false` | `model` named the vanilla-path tint as against the wash; with one route chooser there is nothing to choose between, only on or off. The correction is NeoForge's own (read in FML 4.0.45's `ConfigTracker.loadConfig`) and needs no code; 0.6.x configs exist only on the author's machine |

## 2. The route, exactly

**The rule: the texture first, the colour route as its stand-in.** For an entity whose holding tint entries give a combined multiply colour `m` (section 4):

1. **At `getTextureLocation` inside `getRenderType`** (the swap), Qualia asks the recolour cache for the source texture multiplied by `m` (combined with a winning `colourise` or `hue_shift`, section 4). If it is made or held, the body is drawn with it and the swap pushes its mark, exactly as for `colourise` today.
2. **At `renderToBuffer`** (the wrap), Qualia takes that mark. **If the texture was recoloured, the wrap does nothing**: the colour is already in the texture. **If it was not**, the wrap multiplies the colour the model is passed by `m` (the colour route).

So the multiplied texture is used wherever it can be: every mob whose renderer asks `LivingEntityRenderer.getRenderType`, whose texture is readable, within the budget and the caps, with `recolour = true`. The colour route is used only where it cannot. **A mob is never tinted twice:** the wrap tints only when no mark says the texture was recoloured in this render call, and the mark is pushed only when it was, in the same render call, just before the wrapped call.

**No per-type learning is needed.** My cost note proposed the opposite order (the colour route first, a per-entity-type note moving a type to the texture once its renderer was seen skipping the wrap). A note can catch a renderer that skips the wrap, but never a model that drops the colour it is passed (about 49 of Alex's Mobs' 122, section 4 of the 0.6 sketch): the wrap runs, multiplies a colour the model ignores, and Qualia cannot tell. With `by: vertex` gone, colour first would leave those models plain without a warning. The texture first reaches them, and the tiger (its renderer skips the wrap but asks `getRenderType` when not stealthed), with no note to learn.

**What the texture first costs:** a cache entry per source texture and combined colour for every multiply tint, where 0.6.0's colour route cost nothing (section 4 bounds them); and, under Iris with a PBR resource pack, a recoloured texture has no `_n`/`_s` companions (0.6 sketch, section 18 e), so every multiply-tinted mob with a readable texture is drawn flat under such a pack, where the colour route kept its maps (section 6).

**Before a texture exists** (the frames the per-frame budget defers it after a mob first comes into sight): the colour route, so a mob whose model passes its colour is tinted at once; one that drops it (the kangaroo) or whose renderer skips the wrap (the tiger) is drawn plain for those frames. At 4 textures or 262,144 pixels a frame, H11 in 0.7.0, with 10 distinct keys in sight at once (the multiply `#E040C0` on the cow, the bison, the kangaroo and the tiger; the multiply `#3A7BD5` on the cow; `colourise` on the cow, the kangaroo and the tiger; `hue_shift` on the cow; the flyer's script key), is fully recoloured within three frames.

**`recolour = false`** turns the texture route off: every multiply goes the colour route, and `colourise` and `hue_shift` draw their stand-ins by the colour route too (in 0.6.0 their stand-in was `by: vertex`, and the wash where the wrap never ran, so it reached the kangaroo and the tiger; in 0.7.0 neither gets it). **`tint = false`** draws no tint of any mode. **`look = false`** draws no look at all.

## 3. The arithmetic

The texture route multiplies each pixel by the built `LookPlan.multiplyChannel`, `(p · c + 127) / 255` in integers, alpha kept and alpha-0 pixels untouched (as `colourise` and `hue_shift`). For 8-bit integers that is exactly `round(p · c / 255)`, round half up (it never lands on a half: the closest any pair comes is 1/510), checked over all 65,536 pairs. `RecolourTest` checks the texture route against `multiplyChannel` on pixel arrays and the identity over every pair.

**Against the colour route:** vanilla's entity shader folds the directional light into the vertex colour (`minecraft_mix_light` in `rendertype_entity_cutout_no_cull.vsh`) and multiplies in floating point up to the framebuffer write. The texture route rounds the multiplied texture to 8 bits first and is then lit; the colour route multiplies texture, colour and light in floats and rounds once. So the two routes give the same pixels at full light, and differ by at most one step per channel otherwise.

## 4. Beside the other modes

- **Several `multiply` entries** that hold multiply into one colour, as in 0.6.0 (`multiplyRgb`, file then entry order).
- **A `multiply` beside a winning `colourise` or `hue_shift`:** one texture, recoloured by the texture mode, then multiplied by `m`, made in one pass (0.6.0 drew the colour multiply over the recoloured texture, which would miss models that drop the colour). Its stand-in when no texture is made: the colour route by `m` times the texture mode's stand-in colour (0.6.0's rule, without `by: vertex`).
- **The cache key** becomes (source texture, texture mode or none, its argument, `m` or none), and the location names all of them: `qualia:recoloured/multiply/<rrggbb>/<ns>/<path>` for a multiply alone, `qualia:recoloured/colourise/<rrggbb>/m<rrggbb>/<ns>/<path>` and its `hue_shift` twin when both apply.
- **What bounds the combined colours:** they come from look files, never from values. A value only decides which entries hold, so the combined colours for a type are products of subsets of its files' fixed `multiply` entries: a finite set the pack writes (H11's cows: one each). The render types the game remembers by location (0.6 sketch, section 18 e) therefore stay bounded, and the cache's caps (256 textures, 4,194,304 pixels) bound memory whatever the files hold. `Qualia.recoloured` gains `'multiply'` as a mode, counted against the 1,024 script keys as before.

## 5. What is removed, and what stays

**Removed:** the wash branch of Qualia's layer, `LookPlan.wash` and `washAlpha`, `ClientLook.drewWash`, the `wash-no-wrap` warning and the "wash" line of `/qualialook status`; `TintingConsumer` and `TintingConsumerTest`, and with them Sodium's slow-path warning; the tint marks (`ClientLook.MARKS`, which told the layer the wrap had tinted); the `by` key, `LookFile.By`, `Plan.vertex` and `LookPlan.Multiply.vertex`; the `tint` setting's three values (`LookPlan.TintMode`, its `of`, and `wrapTints`), replaced by a boolean; the `(by: vertex)`/`(by: colour)` and "stand-in ..., by: vertex" texts of `/qualialook at`; the wash in `ClientConfig`'s comments for `tint` and `mixins` (and `recolour`'s comment rewritten to cover `multiply`: `false` sends every tint by the colour route).

**Stays:** the wrap on `renderToBuffer` (the colour route, now only the stand-in), the swap on `getTextureLocation`, the recolour cache and its budget and caps, the recolour mark stack (`TintMarks`, now pushed by the swap and taken by the wrap; Qualia's layer no longer reads it), `colourise` and `hue_shift`, overlays, glow, particles, names, items, the read-only `Qualia`, the guards and the first-load test.

**`/qualialook at`'s route:** with the layer no longer reading marks, the wrap records how it drew the crosshair's entity (as the swap records `textureRoute`): "by the colour route", or "not needed: the texture was recoloured". When the swap recorded the entity but the wrap did not (a renderer that skips the wrapped call, the unstealthed tiger), `/qualialook at` says "the wrap did not run: its renderer skips the wrapped call"; when neither hook recorded anything in the last frames, it says the renderer reached neither.

## 6. What is lost, and what `/qualialook at` says

Every loss below is a mob that the wash or `by: vertex` reached and the texture route cannot, falling to the colour route, which reaches it only if its model passes its colour and its renderer makes the wrapped call.

| Case | 0.6.x | 0.7.0 | `/qualialook at` |
|---|---|---|---|
| A renderer that skips both the wrap and `LivingEntityRenderer.getRenderType` but runs its layers (by Alex's Mobs' 1.22.9 source the farseer and the underminer skip `super.render`; whether they ask `getRenderType` is unread) | the wash | **no tint** | `texture: multiply #RRGGBB, not recoloured: its renderer did not ask LivingEntityRenderer.getRenderType`, and the route line `the renderer made neither hook's call` |
| The tiger while stealthed (its `getRenderType` builds its own see-through render type from `getTextureLocation`, without `super`) | the wash | **no tint** (it is drawn see-through) | the same two lines |
| **A model that drops its colour, or a renderer that skips the wrap, whenever its texture is not recoloured**: an unreadable texture (a downloaded skin, another mod's live texture), a `.mcmeta` with `blur` or `clamp`, a texture over 4,194,304 pixels, a cache full of textures in use, `recolour = false`, recolouring switched off after a throw, a renderer that overrides `getRenderType` without `super` (so the swap never runs) while still making the wrapped call, and (for a frame or three) a texture the budget deferred | `by: vertex` or the wash | **no tint** while the texture is not recoloured | `texture: multiply #RRGGBB, not recoloured: <the reason>`; then `by the colour route` where the wrap ran (Qualia cannot see that the model ignores the colour; `look.md` says so), or `the wrap did not run: its renderer skips the wrapped call` where it did not (the tiger). Players' models pass their colour, so a player's own downloaded skin is still tinted |
| The same mobs' **texture-mode stand-ins** (`colourise` and `hue_shift` when their texture is not recoloured) | `by: vertex` or the wash | **no stand-in** | as the row above |
| `mixins = false` | the wash, on every mob whose renderer ran its layers | **no tint at all** (neither hook applies) | `/qualialook status`'s mixin lines; `at` says the renderer reached neither hook |
| The swap's injector not applied (another mod's redirect on the `getTextureLocation` call), the wrap applied | multiplies by the wrap as written, texture-mode stand-ins `by: vertex`, the wash only where the wrap did not run | **the colour route alone**: a model that drops its colour, or a renderer that skips the wrap, gets no tint and no stand-in | `status`'s mixin lines; `at` says the texture was not recoloured and which route ran |
| The tint switched off after a throw in the wrap, or the wrap's injector not applied (another mod's redirect on `renderToBuffer`), the swap applied | the wash, on every mob whose renderer ran its layers | recoloured textures still tint (the swap is separate); anything not recoloured (a downloaded skin, a deferred frame, `recolour = false`) gets **no tint** | `status`'s "off after a failure" or mixin lines |
| **Under Iris with a PBR resource pack**, any mob tinted by the texture route | the colour route kept its normal and specular maps | **drawn flat**: a recoloured texture has no `_n`/`_s` companions (as `colourise` and `hue_shift` already are) | none (not visible to Qualia) |
| GeckoLib mobs | none | none (unchanged) | `not reached: its renderer is not a LivingEntityRenderer` |

**Gained:** the tiger (when not stealthed), the kangaroo and every model that drops its colour get the true tint whenever their texture is readable; no z-fighting; an overlay is drawn over a body whose texture is already tinted, so it reads as stripes over a tinted body; and under a shader pack a texture-route tint shows whatever the pack does with the vertex colour (0.6 sketch, section 4: a multiply by the vertex colour may look different or vanish under some packs, which now holds only for the colour route).

## 7. H11 after the change

- **Row 6** (the bison, coat silver and moonlit): a magenta body with the pale stripes over it, the stripes untinted: the overlay over a tinted body. Its label says so.
- **Row 7** (the kangaroo, coat silver): magenta by the texture, no `by` (`h11_vertex.json` becomes `h11_am_coat.json`, its `by` removed).
- **Row 7b** (the tiger, coat silver): magenta by the texture, a true tint instead of the film.
- **Step 3** (`tint = "wash"`) is removed. **Step 2** reads `/qualialook at` on cow 1, the kangaroo and the tiger: each "recoloured (`qualia:recoloured/multiply/e040c0/...`)", the route "not needed: the texture was recoloured". **The `recolour = false` step** shows the routes: cow 1 and the bison stay magenta (the colour route), the kangaroo and the tiger go plain (the model drops the colour; the renderer skips the wrap); rows 11 and 12 fall back to their stand-ins by the colour route, rows 13 and 14 (the kangaroo and the tiger, `colourise`) go plain for the same reasons, and row 15 goes back to its own texture.
- The row 10 cow (mode `multiply`, `#3A7BD5`) is now recoloured too; it reads the same.

## 8. The docs

- `look.md`: the tint table loses `by`; "Which mode do I want" loses the wash and `by: vertex`, its Reaches row for `multiply` becomes "the base model of every mob whose renderer asks for its render type (models that drop the colour and the tiger included); the colour route where the texture cannot be recoloured", its Costs row "a texture per source and colour, as `colourise`", and the PBR sentence covers `multiply` too; the shader-pack sentence ("a `multiply` tint may look different or vanish") is narrowed to the colour route; the client config table shows `tint` as `true`/`false`, and its `recolour` row says it covers `multiply` too ("false: every tint by the colour route"); the "When a tint does not show" paragraph is rewritten around section 6's cases.
- `testing.md`: H11's rows and steps (section 7), the removed tests, the new arithmetic test.
- The README: a 0.7.0 line with its compatibility note (`by` refused; `tint` corrected).
- `knowledge/mods/qualia.md` (its 0.6.0 paragraph and Config, which name the wash and the `tint` values): brought to 0.7.0 on the branch with the install, as before. `knowledge/apis/suite-qualia.md`'s "As built in 0.6.0" stays as written (history); an "As built in 0.7.0" is the plan's session's.
- `api-sketch-0.6.md` keeps its text as the design record, with a one-line pointer at sections 4 and 18 to this sketch.

## Choices

1. The texture route first, the colour route as its stand-in; no per-type learning (section 2, against my cost note's order).
2. `by` refused with a hint, not ignored.
3. `tint` a boolean; a 0.6 string corrected by NeoForge itself.
4. A multiply beside a texture mode made into the same texture, in one pass.
5. The wrap records its own route for `/qualialook at`.
6. Version 0.7.0: a key is removed and a setting changes type.

**For the author:** whether a mob drawn plain for its first frames (a model that drops its colour or a renderer that skips the wrap, before its texture is made) is acceptable; the losses in section 6 (above all: a model that drops its colour gets no tint whenever its texture cannot be recoloured, `recolour = false` included, where `by: vertex` reached it; and the PBR loss for every multiply-tinted mob under a PBR pack).

**Answered** (the plan's session's answer for the author, 2026-12-03, with the request to build): a plain first frame is acceptable, and the losses in section 6 are accepted; the plan's session tells the author about the PBR loss.
