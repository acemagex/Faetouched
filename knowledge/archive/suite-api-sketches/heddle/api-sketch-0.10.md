# Heddle 0.10.0: the signatures sketch (phase 2b, segment 2)

On paper first: what backlog item B-141 builds Heddle 0.10.0 from, the client half of what Stint needs from Heddle ([Stint's contract](../../../knowledge/apis/suite-stint.md), "What Heddle gains", the table for 0.10.0: H5 props and picking, H6 face drawing, H7 the effect slot; "2. Heddle 0.10.0, the client half"; "Props"; "How every watching player sees the same stint"; "Carving and tracing, on paper" with "What they need of Heddle's client half that the vein did not"; "The tiered vein"). The server half is 0.9.0, built and installed ([api-sketch-0.9.md](api-sketch-0.9.md), [targets.md](targets.md)). Not here: a body meshed from cells, a guide drawn inside a solid, a cell-grid pick shape (segment 13's trial and Heddle 0.11.0); anything of Stint's; H10.

**Third version** (2026-12-11), the one the build follows (the second, `aed305dd`, reworked for its own review in `5f18cfd8` and the round after it). The first (`874af7bb`) was reviewed (FAIL, seven findings) and checked by an analyst against Stint's contract, Heddle 0.9.0 and the game (`reference/research/2026-12-11-heddle-010-sketch-check.md`, twenty-one findings); this version applies them, except two parts it puts off and says so: straightening `FacePath.between`'s paths (the analyst's 13; open point 4) and stripping an item prop's components to those that change its model (the analyst's 14; open point 8). Its review (FAIL, four findings) is answered in the third version's bundled commit. Three points touch a choice a pack maker reads and are put to the author through the plan's session (section 14, A1 to A3); the author has decided A1 and A2 (section 14), both as recommended (the analyst's for A1, this session's for A2); A3 stays open, and the build follows this session's recommendation for it meanwhile. The common forms (section 3) were drafted beside this version and already follow it.

**Authorities, in order:** the author's answers at the head of Stint's contract and at the head of its "The author's choices" (C20 to C22, 2026-12-11), which win where the body differs; Stint's contract; the trial's verdict ([trial-0.md](../../../prototypes/stint/trial-0.md), "The author's look": every piece drew on the defaults, the `shared` path and the `after_block_entities` stage, shaders off and on, at night and under water); Heddle's contract and Heddle 0.9.0 as built (this folder's pages and `src/`); the build's rules in `suite/README.md`. The trial's code (`suite/spike/src/main/java/net/faetouched/spike/client/`) is read as a source of what works under Iris, never as an api.

**Claims about the game** cite the trial (seen in the game) or a class read from the sources jar of NeoForge 21.1.265's patched game (the main folder's `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`); claims about GeckoLib 4.9.4 and Photon 2.2.12 cite the installed jars. They come from a researcher's read and the analyst's (2026-12-11) and the reviewer's spot checks. Nothing here was run in the game.

**The rules kept from 0.7.0 and 0.9.0:** an interface a mod implements gains only `default` methods, one only Heddle implements may gain abstract ones, and each new type says which it is; every method of an interface a mod implements takes one record (or nothing, or one primitive or string, as `TargetView.number(String)` and `BlobFill.Probe` do); the cases of a sealed type or enum marked **frozen** change only with a major version; one not marked frozen needs a default branch.

## 1. The shape in one paragraph

A mod describes what to draw at a target as a **scene** (`Scene`, in Heddle's common `api`, with a stored and a sent form): the target's identity, its **prop lines** (a posed model at an anchor, with a state, an optional move from an earlier pose over a start tick and a length, an optional GeckoLib model, an optional pick volume, an optional backing entity), its **drawings** (decals, ribbons, meters, each at anchors in a depth layer) and its bare **pick volumes** (surfaces to pick that carry no model), with an optional **reach** for picking across a plot. Heddle never sends a scene: the mod sends its own record (Stint's summary embeds Heddle's forms through their stream codecs) and its client half hands the scene to `HeddleClientApi.scenes()` under an ID the mod registered, which draws it every frame in the cue's stage and buffer path, resolving each anchor against the client's world (a face at once, a zone point from the scene's zone, an entity point from the entity, interpolated by the partial tick, so drawings ride a moving entity). **Picking** is Heddle's: each frame and again at each input, the crosshair's ray is tested against every pick volume and against the world's blocks along it; the nearest volume hit wins over the block or entity behind it, is outlined, consumes the game's own attack or use (one press per fresh key press), and reports **press, samples while held, release, or cancel** with the hit point in the target's own frame (an `Anchor`: a face's u, v, a zone offset, an entity-local point) and the face of the shape hit; Heddle sends each report to the server in its own message (`heddle:pick`), where the mod's **pick handler** (registered under the scene's ID) decides what it means after Heddle has checked reach, order, timing and rate. A pick **shape** is a sealed interface (boxes now; a grid of cells joins in 0.11.0 as a new case). A **ribbon** can be fed while it draws (`RibbonHandle.append`). The **effect slot** (H7) plays an effect ID at an anchor with a colour and a scale, sent by Heddle's own message (`heddle:effect`) to every player tracking the place, or played on one client at once; a client effect file names a Photon effect, played through Photon when it is installed, and vanilla particles, played otherwise. **Hooks** for Photon and GeckoLib are classes under `compat/photon/client/` and `compat/geckolib/client/`, loaded only when that mod is present, through a rule 4 widened in `tools/suite.js` and checked there.

## 2. What the trial and the game show

- **Drawing at `AFTER_BLOCK_ENTITIES` on the `shared` path works**, shaders off and on, at night and under water, for a posed block model (`BlockRenderDispatcher.renderSingleBlock`, lit by `LevelRenderer.getLightColor` at the block in front of the face), a textured decal (`RenderType.entityTranslucent` with a vanilla destroy-stage texture), flat translucent quads (a `POSITION_COLOR` type made as the cue's is: no cull, depth tested, not written) for a ribbon and a meter, and Heddle's cue beside them (trial, the author's look). Layers 0.002 apart did not flicker, seen close up. The `own` path, the other stages and distances beyond a few blocks were not reported.
- **A ribbon over faces turns convex and concave corners cleanly** when each strip is shortened (concave) or lengthened (convex) at the corner by its lift (trial, `Ribbon.lifted`, seen).
- **A pick by a box of its own takes the crosshair from the block behind**; cancelling `RenderHighlightEvent.Block` removes the block's outline, and cancelling `InputEvent.InteractionKeyMappingTriggered` takes the click from the block (trial, seen). The trial compared with `mc.hitResult` only; that hit is cast to the longer of the block and entity ranges and is a miss beyond them (`GameRenderer.pick`, 807-839), so a pick reaching farther needs its own test against the blocks (section 8).
- **A prop animates between poses** from a start in game time over a length, eased (trial, seen).
- **Photon plays from code** at a block with an offset and a rotation (`BlockEffectExecutor`, `FXHelper.getFX`, trial, seen).
- **The game's input events** (`Minecraft.java`, `ClientHooks.onClickInput` 684-688): every attack or use the player makes posts `InputEvent.InteractionKeyMappingTriggered`. `startAttack` posts on the click; when its event is cancelled, `handleKeybinds` still runs `continueAttack` in the same tick (its `flag2` stays false, 2018-2035), which posts again on every tick the key is held at a block and returns before `continueDestroyBlock` when cancelled (mining does not advance; its progress is kept). `startUseItem` posts on the click and about every 4 ticks while use is held (`rightClickDelay = 4`, 1702, 2032), returning before `useItemOn` or `useItem` when cancelled. `setSwingHand(false)` skips the swing and the hit particles. The client tick re-picks `hitResult` at partial 1 just before the key bindings run (1801).
- **Models and renderers:** `ModelEvent.RegisterAdditional.register(ModelResourceLocation)` takes `ModelResourceLocation.standalone(id)` for `assets/<ns>/models/<path>.json`, fired from `ModelBakery`'s constructor in `ModelManager.reload`'s `thenCombineAsync` (a worker thread), after the reload's packs are in `Minecraft.getResourceManager()`; the baked model is `ModelManager.getModel(ModelResourceLocation)`. `BlockRenderDispatcher.renderSingleBlock(BlockState, PoseStack, MultiBufferSource, int light, int overlay, ModelData, RenderType)` takes a render type to draw every quad with (133-147). `ItemRenderer.renderStatic(ItemStack, ItemDisplayContext, int light, int overlay, PoseStack, MultiBufferSource, Level, int seed)`. `RenderHighlightEvent.Block` is cancellable, `.Entity` is not. `ParticleTypes.CODEC` dispatches vanilla's particle options on `"type"`; `DustParticleOptions(Vector3f, float)`. `EntityRenderDispatcher.getPackedLightCoords(Entity, float)` is public. `ClientLevel` has no public lookup by UUID (`getEntities()` is protected).
- **GeckoLib 4.9.4:** `GeoObjectRenderer<T extends GeoAnimatable>(GeoModel<T>)` draws any object, `render(PoseStack, T, MultiBufferSource, RenderType, VertexConsumer, int light, float partialTick)`; its `preRender` ends with `translate(0.5, 0.51, 0.5)`, so a hook subclass overrides it. Instance ID is the animatable's `hashCode`; a plain object keeps state of its own with `GeckoLibUtil.createInstanceCache(this, false)`; `AnimationController` with a handler setting a `RawAnimation` (`begin().thenLoop(name)`). Files under `assets/<ns>/geo/` and `assets/<ns>/animations/`: any `.json` there loads (the `.geo.json` and `.animation.json` suffixes are conventional; a file with the other kind's suffix is refused). Mod ID `geckolib`, classes under `software/bernie/geckolib/`.
- **Photon 2.2.12:** executors take `setOffset`, `setRotation` and `setScale`, and no colour; but a running effect's particle emitter (`FXRuntime.findObject`, then `ParticleEmitter.runtime()`) holds its start colour, and its colour over lifetime, as run-time override slots (`RuntimeValue`, with `set` and `clear`), as the library survey read in Photon's docs and B-135 found on `BeamRuntime` (a reread of the jar, 2026-12-11; when such a slot must be set relative to the first emission was not read, and nothing was run); `BlockEffectExecutor` ends its effect when the block at its position changes or unloads; `EntityEffectExecutor(FX, Level, Entity, AutoRotate)` follows the entity from its eye position and ends when it dies; `FXHelper.getFX` reads `assets/<ns>/fx/<path>.fx`; a client-played effect needs nothing on the server. Mod ID `photon`, classes under `com/lowdragmc/photon/`; the calls Heddle makes name no LDLib2 type.

## 3. The forms (`dev.acemagex.heddle.api`, common)

Every type here is a record, a sealed interface or an enum with a `CODEC` (stored, JSON or NBT) and a `STREAM_CODEC` (sent; `PickSample` is sent inside `PickReport`), names no client class, and loads on a dedicated server. What a constructor refuses (a cap, a duplicate key, a box too far out) a `CODEC` refuses as an error, never a throw, as 0.9.0's forms do; a stored scene always writes its `format`. They are what a mod stores in its own record and sends in its own messages. Caps are constants on the types, checked by the constructors and both codecs: a decode past a cap fails, so a scene past its caps in a mod's message ends that client's connection as any malformed message does. **Sent encodings:** points (`Vec3`) and boxes (`AABB`) inside a frame are sent as floats (12 and 24 bytes), a `Reach`'s world box as doubles; strings as a length and UTF-8; anchors in 0.9.0's sent form (a face point 19 bytes, a zone point 27, an entity point 67).

### Scene

```java
public record Scene(TargetIdentity target, List<PropLine> props, List<Drawing> drawings, List<PickVolume> picks, Optional<Reach> reach) {
    public static final int FORMAT = 1;
    public static final int MAX_PROPS = 64, MAX_DRAWINGS = 64, MAX_PICKS = 64, MAX_RIBBON_POINTS = 512;   // ribbon points in all
    public static final int MAX_BYTES = 65536;                         // the sent form, measured when written and read
    public static Scene of(TargetIdentity target);                     // empty
    public Scene withProps(List<PropLine>), withDrawings(...), withPicks(...), withReach(...);
    public Optional<PropLine> prop(String key); Optional<Drawing> drawing(String key); Optional<PickVolume> pick(String key);
    public static int encodedSize(Scene scene, RegistryAccess registries);   // exact, by encoding it
    public static final Codec<Scene> CODEC;                            // { "format": 1, "target", "props"?, "drawings"?, "picks"?, "reach"? }
    public static final StreamCodec<RegistryFriendlyByteBuf, Scene> STREAM_CODEC;
}
public record Reach(float blocks, AABB within) { }   // 1 to 64 blocks, while the eye is inside `within` (a world box)
```

- **Keys:** every prop, drawing and pick volume has a `key` (1 to 32 characters, `[a-z0-9_./-]`), unique within its list: how the mod names a thing in a pick report, and how a client keeps a prop's animation, a ribbon's appended points and a meter's override across a replaced scene.
- **Size:** `MAX_BYTES` is Heddle's 64 KiB guidance for one message; a mod with a smaller cap of its own (Stint's summary, 8 KiB) measures with `encodedSize`. The vein's tier-2 scene is about 4.4 KiB (section 10), measured exactly by a JUnit test.

### PropLine

```java
public record PropLine(String key, PropModel model, Optional<GeoRef> geo, Anchor at, PropPose pose, Optional<PropMove> move,
                       String state, float alpha, Optional<PickSpec> pick, Optional<PropBacking> entity) {
    public static PropLine of(String key, PropModel model, Anchor at, PropPose pose, String state);
    public PropLine withMove(PropMove), withPick(PickSpec), withGeo(GeoRef), withAlpha(float), withEntity(PropBacking);
    public PropLine changeTo(String state, PropPose pose, long gameTime, int ticks, Ease ease);   // a move from where it is now
}
/** Not frozen. */
public sealed interface PropModel {
    record Block(BlockState state) implements PropModel { }      // { "block": { "Name": "<block>", "Properties"?: {...} } }, vanilla's block state form
    record Item(ItemStack stack) implements PropModel { }       // { "item": <one item> }, never air; drawn as ItemDisplayContext.NONE
    record Model(ResourceLocation id) implements PropModel { }  // { "model": "<ns>:heddle_prop/<path>" }: assets/<ns>/models/heddle_prop/<path>.json
}
public record GeoRef(ResourceLocation model, ResourceLocation texture, Optional<ResourceLocation> animations) { }  // full file paths
public record PropBacking(ResourceLocation type, UUID uuid) { }   // the real entity behind a line: its type and the UUID the mod gave it
public record PropPose(Vec3 offset, Vector3f turn, float scale, Vec3 pivot) {
    public static final PropPose DEFAULT;   // offset 0, turn 0, scale 1, pivot (0.5, 0, 0.5): the model's floor centre on the anchor
    public Quaternionf rotation();          // the turn: yaw about y, then pitch about x, then roll about z
    public PropPose withOffset(Vec3 o), withTurn(Vector3f t), withScale(float s);
    public static Between lerp(PropPose from, PropPose to, double share);
    public record Between(Vec3 offset, Quaternionf rotation, float scale, Vec3 pivot) { }
}
public record PropMove(PropPose from, long startTick, int lengthTicks, Ease ease) {   // to the line's pose; at most 1,200 ticks
    public double share(double gameTime); public boolean moving(double gameTime); public PropPose.Between at(PropPose to, double gameTime);
}
public enum Ease { LINEAR, OUT_CUBIC, IN_CUBIC, IN_OUT_CUBIC }   // not frozen
public record PickSpec(PickShape shape, PickInput input) { }      // the prop's own pick volume, in its posed frame
```

- `state` (0 to 32 characters) is the mod's word for the prop's state (`set`, `driven`); the GeckoLib hook loops the animation of that name, and client listeners see it.
- `alpha` 0 to 1: below 1 the model is drawn as a ghost (translucent, section 7); 0 is not drawn but still picked.
- `entity` (Stint's contract, "Props": "Backed by a real entity where it must be one"): the client draws nothing for the line (the entity's renderer does) and still picks it, and the picker ignores the game's hit on that entity (section 8). Heddle neither makes nor removes the entity: the mod makes it from the line, with the UUID it wrote there, and never saves it.
- **Angles:** `turn` is in degrees, applied as yaw about the frame's y, then pitch about x, then roll about z (`Quaternionf.rotateYXZ`); a positive yaw turns counter-clockwise seen from the tip of the frame's y (the anchor's normal), by the right-hand rule. Stored `[x, y, z]`.

### Drawings

```java
/** Not frozen: a body of cells and an inner guide may join in 0.11.0. */
public sealed interface Drawing {
    String key(); Layer layer();
    record Decal(String key, Anchor at, ResourceLocation texture, float size, float spin, int argb, Layer layer) implements Drawing { }
    record Ribbon(String key, List<RibbonPoint> points, float width, int argb, List<Mark> marks, Layer layer) implements Drawing { }  // 256 points, 64 marks
    record Meter(String key, Anchor at, float width, float height, Vector2f along, MeterFill fill, int back, int front, Layer layer) implements Drawing { }
    record Mark(float at, float length, int argb) { }   // a stretch of a ribbon, from `at` blocks along it
    sealed interface MeterFill { float at(double gameTime);
        record Fixed(float value) implements MeterFill { }
        record Timed(long startTick, int lengthTicks, float from, float to) implements MeterFill { } }
}
/** Not frozen: 0.11.0's layers may join. Each layer's lift above its surface is a field, not its place in the list. */
public enum Layer { DECAL(0.004), RIBBON(0.006), MARK(0.008), METER(0.010), FILL(0.012); public double lift(); }
public record RibbonPoint(Anchor at) { }
```

- **A decal** is a textured square `size` blocks wide, flat in its anchor frame's x and z (on a face: along u and v, so the texture stands upright as a face texture does), turned `spin` degrees about the normal, tinted by `argb`, lit at its place. On a face point it is clipped to its face (the trial clamped its centre instead).
- **A ribbon** is a strip of quads `width` blocks wide through its points, each lying on the surface its anchor names (a face point's face, a zone point's normal, an entity point's normal). **Corners:** two consecutive points within 0.001 block of each other with different normals; the strip into the corner is shortened by the lift when the next normal points against the incoming direction (concave) and lengthened when along it (convex), and the strip out of it the opposite way (the trial's rule). **Bends on one surface** (a traced stroke) are mitred, the mitre clamped to twice the width, so translucent quads never overlap. **Marks** are drawn one layer up over their stretch, trimmed at corners as the ribbon is.
- **A meter** is a bar `width` by `height` blocks centred on its anchor in the anchor frame's x and z, its long side along `along` (`(1, 0)` is the frame's x: on a face, u), filled from `fill` in `front` over `back` (the fill one layer up).
- **The anchor frame on a face** (section 5): x along u, y the normal, z along v, on all six faces; so `along` and a decal's orientation are defined on every face.

### Pick volumes, shapes and input

```java
public record PickVolume(String key, Anchor at, PropPose pose, PickShape shape, PickInput input) { }

/** Not frozen: a grid of cells joins in 0.11.0 as a new case. Implemented by Heddle only. */
public sealed interface PickShape {
    Optional<ShapeHit> clip(Vec3 from, Vec3 to);   // in the shape's frame; a segment starting inside hits at once
    List<AABB> outline();
    record Box(AABB box) implements PickShape { }
    record Boxes(List<AABB> boxes) implements PickShape { }   // 1 to 16; the nearest wins and its index is the part
}
public record ShapeHit(Vec3 point, Direction face, int part, double fraction) { }
public record PickInput(Set<PickButton> buttons, PickMode mode) { public static PickInput click(PickButton...); hold(PickButton...); }
public enum PickButton { ATTACK, USE }   // frozen
public enum PickMode { CLICK, HOLD }     // not frozen
```

A shape's boxes are in the posed frame's model units (section 5), within 64 blocks of its origin. With `PropPose.DEFAULT` the model's unit cube runs 0 to 1 with its floor centre on the anchor, so a surface covering a whole face is `AABB(0, 0, 0, 1, 1/64, 1)`.

### What a pick reports (sent form, `heddle:pick`)

```java
/** Not frozen; new phases join at the end (it is sent by its place). CLICK: a click volume's one report, opening no stroke.
 *  CANCEL: a stroke ended without a release (an aborted stroke on the client; or the server's own, below). */
public enum PickPhase { PRESS, SAMPLES, RELEASE, CANCEL, CLICK }
public record PickSample(Optional<Anchor> at, Direction face, int part, int millis) { public boolean on(); }
public record PickReport(ResourceLocation scene, TargetIdentity target, String volume, PickButton button, PickPhase phase,
                         int stroke, List<PickSample> samples) {   // 1 to 16 samples; a CLICK, PRESS, RELEASE or CANCEL carries one
    public static final Codec<PickReport> CODEC;   // stored, for a mod that keeps a stroke in its record; PickSample has one too
}
```

- **The hit point in the target's own frame** (interface point 1): `at` is an anchor of the same type as the volume's anchor (empty while a held ray misses the volume): on a face anchor, a `Face` on that block and face, u and v from the hit projected onto the face and **clamped to 0 to 1**; on a zone anchor, a `ZonePoint` offset from the zone's corner, its normal the hit face's turned into the world and **snapped to the nearest direction**; on an entity anchor, an `EntityPoint` in the entity's own frame. `face` is the shape's box face hit, turned into the world and snapped (on a block face's volume: the side of the cell hit, for carving); `part` the box's index; `millis` the time since the stroke's press by the client's clock.
- **Sent quantised:** each sample is a flags byte, the face, the part and the time as var-ints, then its anchor, writing the block (or entity) only when it differs from the sample before; a face point's u and v as 1/65535, a zone point's offset as 1/512 of a block from 0 to 127.998 (unsigned: twice `heddle:zone`'s largest size, so its far side at 64.0 fits; a kind's larger zone has its farther points refused), an entity point's as 1/512 within 63.998 of its entity (signed); a point outside its range (a volume reaching past it, or an offset past 127.998 in a zone some kind makes larger than `heddle:zone`'s 64) is refused when the sample is made, and Heddle's picker sends that hit as a miss, a normal at 1/127 a component. About 9 bytes a sample on one face, so 20 samples a second of tracing cost about 200 bytes a second ("a few bytes each", the contract).
- `stroke` numbers a press-to-release run per player.

### Effects (sent form, `heddle:effect`)

```java
public record EffectCall(ResourceLocation effect, TargetIdentity target, Anchor at, int argb, float scale) { }  // argb 0: its own colours; scale 0.05 to 16
```

### FacePath: ribbons over block faces, with no client

```java
/** Implemented by Heddle only. Pure geometry over a question about blocks, so it runs in JUnit with no world. */
public final class FacePath {
    public interface Surface { boolean opaque(BlockPos pos); default boolean carries(BlockPos pos) { return opaque(pos); } }
    public static List<RibbonPoint> walk(Surface surface, Anchor.Face start, Direction heading, double length);
    public static Optional<List<RibbonPoint>> between(Surface surface, Anchor.Face from, Anchor.Face to, double maxLength);
    public static double length(List<RibbonPoint> points);
}
```

- **Two questions** (finding 13): `opaque` is the world (a full opaque block hides the face beside it, and decides the corners), `carries` the blocks the path may run on (a vein's members). A face cell is open to the path when its block carries it and the block beside it across the face is not opaque, so a path never runs over a buried face nor wraps a member-to-stone border.
- **The turn at an edge** is the trial's: a block diagonally in front (beside the next cell, out from the face) that is opaque is a concave corner (the path climbs it, if it carries); an opaque block straight ahead continues; neither is a convex corner. At every corner both points are given, one on each face, at one world position.
- **`between`** is a breadth-first search over face cells (at most 4,096) from one face point to another, running through the middle of each edge it crosses; its path is not straightened (open point 4).

## 4. The server's api (`dev.acemagex.heddle.api`)

```java
// HeddleApi gains:
public static Effects effects();

/** Implemented by Heddle only. Server thread. */
public interface Effects {
    void play(ServerLevel level, EffectCall call);                        // to every player tracking the anchor's place
    void play(ServerLevel level, EffectCall call, ServerPlayer except);   // the same but one, who played it on their client already
    void play(ServerPlayer player, EffectCall call);                      // to one player
}

// RegisterHeddleEvent gains:
public void pickHandler(ResourceLocation id, PickHandler handler);   // in the registering mod's namespace; the ID its scenes are put under

/** Implemented by a mod. Only default methods are ever added. Server thread. */
public interface PickHandler {
    void picked(PickEvent event);
    default double reach(ReachQuery query) { return query.player().blockInteractionRange(); }
}
public record PickEvent(ServerPlayer player, PickReport report) { }
public record ReachQuery(ServerPlayer player, ResourceLocation scene, TargetIdentity target) { }
```

**What Heddle checks before `picked`** (a pure class, `scene.PickGate`, one per player, tested in JUnit): at most 40 reports a second; the handler is registered; the player is alive and not a spectator; the target is in the player's level (an entity target: the entity is loaded in the player's level); the stroke's order (`PRESS` opens a stroke; `SAMPLES`, `RELEASE` and `CANCEL` only for the stroke open, with its own number, scene, target, volume and button; a `CLICK` opens none); the times (`millis` never decreasing within a stroke, and at most the server's time since the stroke's press plus 500 ms); and every sample's place: placed by `Targets.position`, present (an entity point's UUID must be the entity target's, when the target is an entity), and within the handler's reach plus a slack of the eye: 1 block for a face or zone point, 1 plus 6 times the entity's movement in its last tick for an entity point (finding 6). A report that fails is dropped whole and logged once per player and kind of failure (forgotten at logout). **Heddle cancels for the client:** a stroke still open when its player logs out, dies, changes dimension (leaving the End through the credits too) or presses again (a new `PRESS`) is ended by Heddle with a `CANCEL` report to the handler, built from the stroke's last sample, so a handler always hears every stroke end.

**The network version** moves to "4": `heddle:pick` (to the server), `heddle:effect` and `heddle:test_scene` (to the client; the last registered in every build, acted on only under `-Dheddle.test=true`). Both client-bound payloads reach the client half through a bridge (`scene.SceneClientBridge`), as timed input's do, so common code names no client class.

## 5. Frames: where a drawing sits

- **The face frame:** on a block face, x along u, y along the normal, z along v (right-handed on all six faces; `AnchorFrames.faceTurn`, tested against `Anchor.Face.local()`).

  ```java
  public final class AnchorFrames {   // implemented by Heddle only; pure
      public static Vec3 uAxis(Direction face); public static Vec3 vAxis(Direction face); public static Quaternionf faceTurn(Direction face);
      public static Quaternionf normalTurn(Vec3 normal);
      public static AnchorFrame.Frame vanillaFrame(Vec3 position, float yaw, float pitch);
      public static AnchorFrame.Frame of(Anchor.Face f); of(Anchor.ZonePoint z, BlockPos corner); of(Anchor.EntityPoint p, AnchorFrame.Frame entity);
      public static Vec3 toWorld(AnchorFrame.Frame f, Vec3 local); toLocal(...); directionToWorld(...);
      public static AnchorFrame.Frame posed(AnchorFrame.Frame anchor, Vec3 offset, Quaternionf turn);
      public static Vec3 modelToWorld(AnchorFrame.Frame posed, float scale, Vec3 pivot, Vec3 model); worldToModel(...);
      public static Anchor toAnchor(Anchor like, BlockPos zoneCorner, AnchorFrame.Frame entity, Vec3 world, Vec3 normal);   // interface point 1
      public static Anchor.Face faceAnchor(BlockPos pos, Direction face, Vec3 world);   // u and v clamped
  }
  ```

A zone point's normal is a direction and takes the same frame.
- **The anchor's frame:** its origin is the anchor's world point; its rotation is the face frame for a face or zone point, and for an entity point the entity's frame turned so +y lies along the anchor's normal: by the face frame of the normal's direction when the normal is within 0.001 of an axis, else by the shortest turn (`rotationTo`).
- **An entity's frame,** on both sides from one class (`api.AnchorFrames`; the server's `TargetsImpl.position` is routed through it): the entity's own `AnchorFrame` when its class gives one (its part ignored, as 0.9.0 does), else its position (a part's, for a part) and its yaw (a living entity's body yaw) and pitch (`AnchorFrames.vanillaFrame`). On the client both are interpolated by the partial tick: `getPosition(partial)`, `Mth.rotLerp` from `yBodyRotO` or `yRotO`, `Mth.lerp` from `xRotO`, and `AnchorFrame.FrameQuery(partial)`. The client finds entities by UUID from a map it keeps from `EntityJoinLevelEvent` and `EntityLeaveLevelEvent` (`ClientLevel` has no public lookup).
- **A prop's posed frame:** the anchor's frame, then `translate(offset)`, `rotateYXZ(turn)`, `scale(scale)`, `translate(-pivot)`. The model is drawn in that frame; its pick shape is in it too, so a box around the model follows its scale.
- **A drawing's plane:** through its anchor, in its frame's x and z, lifted along the normal by its layer. A drawing on an entity point is worked out in its anchor's frame once and turned into the world every frame.
- **Pure and tested:** `AnchorFrames` takes values (a position, angles, a `Frame`); JUnit covers each anchor type to a world point and back, an entity at a yaw and pitch, a frame an entity gives, and a point between two ticks (the contract's first test row).

## 6. The client's api (`dev.acemagex.heddle.api.client`)

```java
// HeddleClientApi gains:
public static Scenes scenes();
public static ClientEffects effects();
public static Picks picks();

// RegisterHeddleClientEvent gains:
public void scene(ResourceLocation id, SceneListener listener);   // registers a scene ID (the caller's namespace) and what hears its picks

/** Implemented by Heddle only. Client thread. */
public interface Scenes {
    /** Shows a scene under a registered ID, replacing what that ID showed at that target; keeps each drawing's client state when its key and form are unchanged. */
    SceneHandle put(ResourceLocation id, Scene scene);
    void remove(ResourceLocation id, TargetIdentity target);
    void removeAll(ResourceLocation id);
    Optional<SceneHandle> get(ResourceLocation id, TargetIdentity target);
}
/** Implemented by Heddle only. Lasts until its scene is removed or the level changes; then `shown()` is false and every call does nothing. */
public interface SceneHandle {
    Scene scene(); boolean shown();
    Optional<RibbonHandle> ribbon(String key);           // interface point 4
    void meterFill(String key, Drawing.MeterFill fill);   // a meter's fill overridden on this client
    void putDrawing(Drawing drawing);                     // a local stamp (a crack under the player's own hit), until the next put drops it
    void removeDrawing(String key);
}
public interface RibbonHandle { void append(List<RibbonPoint> points); void marks(List<Drawing.Mark> marks); List<RibbonPoint> points(); }  // past 256 points the oldest go
public interface ClientEffects { void play(EffectCall call); }   // on this client only, at once
public interface Picks { Optional<ClientHover> hovered(); }

/** Implemented by a mod. Only default methods are ever added. */
public interface SceneListener {
    default void hover(ClientHover hover) { }   // ENTER, MOVE (each frame the point moves), LEAVE
    default void picked(ClientPick pick) { }    // each report as it is sent
}
public enum HoverPhase { ENTER, MOVE, LEAVE }   // not frozen
public record ClientHover(ResourceLocation scene, TargetIdentity target, String volume, HoverPhase phase, Optional<PickSample> sample, Optional<Vec3> local) { }
public record ClientPick(ResourceLocation scene, TargetIdentity target, String volume, PickButton button, PickPhase phase,
                         int stroke, List<PickSample> samples, List<Vec3> locals) { }   // locals: each sample in the stroke's own volume's frame (a crossed sample too), or the last point while off
```

- `put` refuses an ID not registered (the namespace is checked at registration, during the mod-bus event, where it can be), and a scene with a zone point whose target is not a zone.
- A scene that fails to draw stops drawing and picking for the session (logged once), so a stuck hover never swallows the player's clicks.

## 7. Drawing (H5's props, H6's drawings)

- **Where and how:** every shown scene is drawn once a frame in `AFTER_BLOCK_ENTITIES`, the cue's stage, through the cue's buffer path (`cue_draw`, `shared` by default, `own` as the fallback), so one player setting governs all of Heddle's drawing. Order: props, decals, ribbons, marks, meters, then the hover outline. A failure while drawing a scene is logged once and that scene stops drawing and picking for the session, never the frame.
- **Distance (A2):** props draw to the client's render distance; decals, ribbons and meters only within `drawing_distance` blocks of the camera (a new client setting, default 32), since the depth buffer's step (24-bit, near plane 0.05: z squared over 0.05 times 2 to the 24th, about 0.0012 blocks at 32 and 0.0049 at 64) reaches the layers' 0.002 spacing at about 41 blocks.
- **Lighting:** a prop or decal on a face is lit at the block in front of the face (the trial's rule); on a zone point at the block holding the point lifted half a block along its normal; on an entity point by `EntityRenderDispatcher.getPackedLightCoords(entity, partial)`. Ribbons and meters are unlit flat colour, as the cue is.
- **Props:** `PropModel.Block` through `renderSingleBlock` (the trial's way; with a render type only for a ghost); `PropModel.Item` through `renderStatic` with `ItemDisplayContext.NONE`, moved by half a block so its centre sits where a block's would; `PropModel.Model` through `ModelManager.getModel(ModelResourceLocation.standalone(id))`, registered in `ModelEvent.RegisterAdditional` for every file `FileToIdConverter.json("models/heddle_prop")` lists from the reload's resource manager, drawn with `Sheets.cutoutBlockSheet()`. A GeckoLib model when GeckoLib is present, `geo` is set and the hook is on (section 9).
- **Ghosts** (`alpha < 1`): a block or model through `Sheets.translucentCullBlockSheet()`; an item with block-atlas types mapped to `Sheets.translucentItemSheet()` and glint dropped; a GeckoLib prop through `RenderType.entityTranslucent(its texture)`; each vertex's alpha scaled by a consumer wrapper.
- **Animation:** a prop with a `move` is drawn at `PropMove.at(pose, gameTime + partial)`, so a player who arrives mid-way sees the moment it has reached, and one who arrives after sees the pose.
- **Riding an entity:** an entity anchor whose entity the client has not loaded draws nothing and picks nothing; once loaded, its frame is read every frame.
- **Ribbons:** quads through consecutive points, lifted by their layer, with section 3's corners, mitres and marks. On faces and zones a ribbon's quads are rebuilt only when its points or marks change; on an entity point they are kept in the anchor frame and turned each frame.
- **What the bare server never loads:** everything in this section is in `dev.acemagex.heddle.client` (the drawing, the picker, the effects player, the test command) or `dev.acemagex.heddle.compat.{photon,geckolib}.client`, reached from Heddle's entry only behind its dist check, as 0.7.0's cue is.

## 8. Picking (H5) and the four interface points

- **The ray,** each frame at `AFTER_SKY` and again inside the input handler (the tick re-picks the game's hit just before key bindings run, so a frame's hover can be stale): from the eye along the view, as long as the longest reach any scene allows (the game's block interaction range, or a scene's `Reach.blocks` while the eye is inside its `within`). Heddle tests it against **the blocks** itself (`level.clip`, `ClipContext.Block.OUTLINE`, fluids not counted, as the game's own pick), against **the game's entity hit** within its own range, ignoring an entity that is a volume's anchor entity or a line's backing entity (finding 3), and against **every pick volume** (each shape clipped in its posed frame, within its scene's reach). The nearest volume hit wins if it is no farther than the nearest block or counted entity, plus 0.001.
- **The hovered volume** is outlined (its shape's `outline()` boxes as lines, the trial's yellow), the block's own outline is cancelled, and the scene's listener hears `ENTER`, `MOVE` and `LEAVE`.
- **Consuming the game's input** (interface point 3), at `InteractionKeyMappingTriggered`, `HIGH` priority: a **fresh press** (the first event after the key went down, as `TimedClient` already tells them apart) on a hovered volume that takes that button is cancelled (a swing for an attack, none for a use) and reports a `CLICK` on a click volume or opens a stroke (`PRESS`) on a hold volume; **every repeat** of that key while it stays down is cancelled with no swing, wherever the crosshair is, and the game's mining of the block behind is stopped (`stopDestroyBlock`, as timed input does). A held key on a click volume therefore reports one `CLICK` per key press (A1, as the author chose). A volume that does not take that button lets the event through. **The beat comes first:** when Heddle's timed input is engaged on the block behind the volume and applies to it (its run claims that block), a pick yields and the attack goes to the beat; and while a `/heddlecalibrate` round runs (0.9.1), the attack key only taps: the calibration cancels it first, at the highest priority, so no pick sees it. **The unused right-click:** its report at `startUseItem`'s head (which comes before any event while the player mines a block with `input.while_mining` on) is held back while a volume that takes use is hovered.
- **A `CLICK` volume** sends one report, `CLICK`, with one sample; it opens no stroke on the server, so nothing cancels it later. **A `HOLD`**: `PRESS` with the first sample; while the key is down, a sample each frame against the pressed volume, or when the ray leaves it against the scene's other hold volumes taking the same button, so a trace crosses from one face's volume onto the next (`at` empty when the ray misses them all), the latest kept at most every 50 ms, sent as `SAMPLES` reports of up to 16 at most every 100 ms; `RELEASE` with the last sample when the key comes up; `CANCEL` when the volume or its scene goes, a screen opens, or the level changes.
- **The hit point** (interface point 1) and **the shape** (interface point 2) as section 3 says: the picker calls only `PickShape.clip` and `outline`, so a cell grid added in 0.11.0 is one new case with its own clip.
- **Zone-scoped reach:** a scene's `Reach` lets its picks reach farther while the eye is inside `within`; the server asks the handler's `reach` for the same scene, so the two agree.
- **Local first, then the server:** the scene's listener hears each report as it is sent (a ghost moves, a stroke grows); what the server decides comes back through the mod's own record.

## 9. The effect slot (H7) and the two hooks

- **Effect files are client assets:** `assets/<ns>/heddle_effects/<path>.json` names effect `<ns>:<path>`, read by a client reload listener (`RegisterClientReloadListenersEvent`):

  <!-- schema: heddle_effect -->
  ```json
  { "format": 1, "photon": "mymod:split",
    "particles": [ { "particle": { "type": "minecraft:block", "block_state": "minecraft:deepslate" }, "count": 24, "spread": 0.3, "speed": 0.15 },
                   { "particle": { "type": "minecraft:dust", "color": [1.0, 1.0, 1.0], "scale": 1.0 }, "count": 8, "spread": 0.1, "speed": 0.0, "tint": true } ] }
  ```
  `photon` (optional) is a Photon effect file's ID (`assets/<ns>/fx/<path>.fx`); `particles` (1 to 8 entries) are vanilla particle options read by `ParticleTypes.CODEC`, each with a count (1 to 64), a spread (blocks, 0 to 4) and a speed. `tint: true` on a `minecraft:dust` entry takes the call's colour; the call's scale multiplies spread and dust size. An unknown effect, or a file that fails to read, is logged once and plays nothing.
- **Which runs:** with Photon present, the hook on and a `photon` key, the Photon effect: for a face or zone point from the open block in front of the face (so breaking the face's own block does not end it, finding 8), offset back to the point, turned so its up is the anchor's normal (the trial's way), scaled by the call's scale; for an entity point through `EntityEffectExecutor` (`AutoRotate.NONE`), offset from the eye to the point as it stands when played (it follows the entity's movement, not its later turning). Heddle passes no colour to Photon in 0.10.0, so a Photon effect plays in its own colours (A3, open). Otherwise the particles. Photon present but its effect unknown: the particles, logged once.
- **No doubling:** a client that plays an effect at once (`ClientEffects.play`) has the server send it with `Effects.play(level, call, except)` naming that player.
- **The hooks:** `dev.acemagex.heddle.compat.photon.client.PhotonEffects` and `dev.acemagex.heddle.compat.geckolib.client.GeoProps`, each implementing an internal Heddle interface (`client.EffectHook`, `client.GeoHook`). Heddle's client names neither: it reads `META-INF/heddle/hooks.properties` from its own jar (`photon=dev.acemagex.heddle.compat.photon.client.PhotonEffects`, `geckolib=...GeoProps`) and loads a class by name only when `ModList.isLoaded(<mod id>)`; with the mod absent, or the test switch off (section 12), the fallback runs (particles; the prop's `model`). **Rule 4 is widened for it, in `tools/suite.js` and `suite/README.md`, with its reason** (finding 20): a mod may name a compat class in `META-INF/<mod id>/hooks.properties`, and the check reads that file and refuses a key not in the mod's optional list, a class not under `compat/<key>/client/`, or a class not in the jar; a mutant for each. `photon` and `geckolib` join Heddle's optional mods with their class prefixes, compiled against their installed jars (LDLib2's on the compile path only, for Photon's supertypes; no Heddle class names it), and `neoforge.mods.toml` declares both optional, client side.
- **GeckoLib:** one `GeoAnimatable` per shown prop with a `geo`, keyed by scene ID, target and prop key, its own instance cache kept while the prop is shown; drawn by a subclass of `GeoObjectRenderer` whose `preRender` leaves out GeckoLib's `translate(0.5, 0.51, 0.5)`, so a geo model's floor centre sits on the pivot as a block model's does; its one controller loops the animation named by the prop's `state`, switching when the state changes; a prop with no `animations` is drawn posed and still.

## 10. Stint's calls for the tiered vein, written out

Stint's record keeps its props as its own lines (Stint's contract, "The record": `props?: [ { id, model, anchor, state, pose, entity? } ]`). Its summary embeds Heddle's forms; its client turns the summary into one `Scene` per target.

```java
// Client and common, once: the scene ID and its listener
modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(STINT_RECORD, new VeinListener()));       // client
modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(STINT_RECORD, new VeinPicks()));          // common

// Server, stint:set_props: a spike set where the player right-clicked a member's face (Heddle's UnusedUseEvent gives
// the block, face and point hit; no pick volume per face, finding 14), with its entry move:
BlockHitResult hit = (BlockHitResult) event.getHit();   // Heddle 0.9.0's UnusedUseEvent
Anchor.Face at = AnchorFrames.faceAnchor(hit.getBlockPos(), hit.getDirection(), hit.getLocation());
PropPose rest = new PropPose(Vec3.ZERO, new Vector3f(), 0.55f, new Vec3(0.5, 5 / 16.0, 0.5));
PropLine spike = PropLine.of("spike/" + i, new PropModel.Item(new ItemStack(spikeItem)), at, rest, "set")
        .withMove(new PropMove(rest.withOffset(new Vec3(0, 0.6, 0)), level.getGameTime(), 8, Ease.OUT_CUBIC))
        .withPick(new PickSpec(new PickShape.Box(new AABB(0.2, 0, 0.2, 0.8, 1.4, 0.8)), PickInput.click(PickButton.ATTACK)));   // 0.33 blocks wide at 0.55

// Server, the web: one ribbon spike to spike over exposed member faces
FacePath.Surface veinSurface = new FacePath.Surface() {
    public boolean opaque(BlockPos p) { return level.getBlockState(p).isSolidRender(level, p); }
    public boolean carries(BlockPos p) { return members.contains(p); } };
List<RibbonPoint> leg = FacePath.between(veinSurface, spikeA, spikeB, 24).orElseThrow();
new Drawing.Ribbon("web/" + i, leg, 0.12f, 0xD8FF5AC8, notches(leg, 3), Layer.RIBBON);

// Client, Stint's summary handler, and each beat (from Heddle's timed input):
HeddleClientApi.scenes().put(STINT_RECORD, new Scene(identity, props, drawings, List.of(), Optional.empty()));
HeddleClientApi.scenes().get(STINT_RECORD, identity).flatMap(h -> h.ribbon("web/0")).ifPresent(r -> r.marks(litUpTo(beat)));
// a crack under the player's own hit, at once, until the summary brings the record's
handle.putDrawing(new Drawing.Decal("crack/" + n, hitFace, CRACK, 0.5f, spin, 0xFFFFFFFF, Layer.DECAL));

// Client, the ghost preview: from the game's own block hit on a member (Stint's client tick), a spike at alpha 0.45
// Server, VeinPicks (registered as stint:record):
public void picked(PickEvent e) {
    PickReport r = e.report();
    if (r.phase() == PickPhase.CLICK && r.volume().startsWith("spike/")) strike(e.player(), r.target(), r.volume());   // a click volume reports CLICK
}
// Server, stint:drive: each spike from "set" to "driven" (PropLine.changeTo, staggered), then the split, no doubling:
HeddleApi.effects().play(level, new EffectCall(ResourceLocation.parse("<pack>:vein_split"), identity, centreFace, 0, 1f));
```

**The scene's size for tier 2,** by the sent encodings of section 3, with item props: a prop about 163 bytes with its move (key 8, item 7, anchor 19, pose 40, move 51, state 4, alpha 4, pick 28, options 2); a ribbon of 32 points with 3 marks about 663; a crack decal about 88 (its texture path is 46 of them); a meter about 76; the target and header about 40. Four spikes, four ribbons of 32 points, 12 cracks and a meter: about 4.4 KiB, and with Stint's members (about 0.5 KiB) about 4.9 KiB, under its 8 KiB. JUnit builds this scene (with model props in place of items, which a plain test cannot encode) and measures it exactly.

## 11. Carving and tracing against the four interface points

- **`stint:carve` at block resolution** (C22: a placed workpiece first): the workpiece is real blocks, so the game's own block hit gives the block and face chipped (no pick volume per block: 64 volumes and the 8 KiB cap would not hold a workpiece, finding 18). The guide is decals on the guide blocks' exposed faces, or ghost props enlarged by 1/64 so they are not lost inside the real blocks they stand in. The chip size (C21: 1x1, 2x2 or 3x3, shift and scroll) is the carving tool's: its client half cancels `InputEvent.MouseScrollingEvent` while the player sneaks with it, or vanilla scrolls the hotbar; Stint's work, not Heddle's.
- **At 1/16** (0.11.0): one pick volume on the workpiece with a `PickShape` cells case; the report's `part` is the cell's index and `face` its side. No other change.
- **`stint:trace`:** the guide is a `Drawing.Ribbon` per path; the surface is a `PickVolume` taking `ATTACK` (or `USE`) as `HOLD`; the scene's listener appends each sample's point to a stroke ribbon (`RibbonHandle.append`) as the player traces; the server's handler scores the `SAMPLES` reports (coverage of the path, deviation, timing by `millis`, which Heddle has bounded) and hears `RELEASE` or `CANCEL` at the end.

| Interface point | Where in 0.10.0 |
|---|---|
| 1. A pick's hit point in the target's own frame | `PickSample.at` (an `Anchor` of the volume's anchor type), `face`, `part` (for a sample a held stroke took from another hold volume, that volume's box); on the client also `ClientPick.locals`, always in the stroke's own volume's frame |
| 2. A pick's shape is an interface | `PickShape`, sealed and not frozen, the picker calling only `clip` and `outline` |
| 3. Press, hold with samples, release; the game's attack or use consumed | `PickMode.HOLD`, `PickPhase`, the cancelled `InteractionKeyMappingTriggered` |
| 4. A ribbon fed while it draws | `RibbonHandle.append` |

## 12. The test command, the tests and the author's page

**`/heddledraw`** (client, registered only under `-Dheddle.test=true`; its root is not `heddle`, as `/heddlecue`'s is not):

| Command | What it shows |
|---|---|
| `/heddledraw here` | At the face looked at, a test scene: a prop (a pointed dripstone tip, vanilla's) sliding in; its pick (left-click drives it a step, right-click pulls it out); a crack decal; a ribbon walked 5 blocks over the faces (`FacePath.walk`); a meter filling every 3 s; the test effect (`heddle:test_burst`: Photon's when Photon is installed and a test `.fx` is found, crit and dust particles otherwise) |
| `/heddledraw entity` | The same prop, decal, ribbon and meter on the entity looked at (a minecart or a mob), riding it |
| `/heddledraw trace` | At the face looked at, a guide ribbon along a test path (an L of 3 blocks over the face and its neighbour) and a surface to hold the attack key on; the stroke grows as you trace; on release, chat says how many samples were on the path and the furthest from it |
| `/heddledraw geo` | A GeckoLib prop from Heddle's test model (`assets/heddle/geo/test_prop.geo.json`, a placeholder made by script), or the block model when GeckoLib is absent or the hook is off |
| `/heddledraw hooks on` / `off` | Turns both hooks on or off on this client, so the fallbacks (particles; the block model) are seen without removing Photon or GeckoLib, which many of the pack's mods require |
| `/heddledraw pick` | Chat reports each press, sample count, release and cancel, with the hit's anchor |
| `/heddledraw clear` | Removes all of it |

**The watched round:** `/heddlescene here`, `/heddlescene entity` and `/heddlescene trace` (a server command under the same flag) send the same test scenes through `heddle:test_scene` to every player tracking the place; picks on them reach the server's test handler `heddle:test_scene`, which tells the picking player and the watchers in chat what was picked, by whom, where (so the reach slack on a moving entity and the stroke checks meet real latency); `/heddlescene effect` plays the test effect through `HeddleApi.effects()`, the real `heddle:effect` path.

**JUnit** (no client): every form's codecs round trip and their caps refused; `Scene.encodedSize` and the tier-2 figure; `AnchorFrames` for each anchor type and back, the face frame on all six faces, an entity frame at a yaw and pitch, a frame given by `AnchorFrame`, and a point between two ticks; `FacePath.walk` over a flat run, a concave and a convex corner and off an edge, and `between` around a blob without a buried face; the ribbon's corners, mitres and marks (the geometry class the client draws from, common and pure); `PickShape.Box` and `Boxes` clip (nearest, inside, a miss); a hit turned into each anchor type (u and v on all six faces, clamped; a zone normal snapped); a pick report's quantised samples; `PickGate`'s checks (order, the server's cancel, times, rate, reach and its slack, a wrong level) on reports built with the mod's own codec; the effect file's reading; the hooks' loading with the mod absent or switched off; and `TargetsImpl.position` through `AnchorFrames` unchanged for 0.9.0's cases.

**Mutants and the bare server:** `node tools/suite.js mutants` (with the hooks file's three new mutants); `server --bare` with Heddle alone, with Qualia and with Knack, which loads no class under `client` or `compat/*/client`.

**The author's page** (`docs/testing.md`, a section for 0.10.0): how to turn the flag on, each command, and the checklist: shaders off and on; a prop on a block face and on a moving entity; the pick with both buttons, a held click reporting once, and a hold; a pick with a reach stopping at a wall; a ribbon over corners and one growing; a decal and a meter, near and at 16, 24 and 32 blocks; the effect with Photon and with the hooks off; the GeckoLib prop sitting on its face; frame rate before and after; once on the joinable server with a second player watching, an entity round and a trace among it.

## 13. What changes from 0.9.0

- **Nothing removed or changed** in 0.9.0's public signatures or formats: new types only, `HeddleApi.effects()`, two registrar methods and three client services, each on a type only Heddle implements. `Anchor` is unchanged; its page no longer promises a line anchor for 0.10.0 (a ribbon is a list of points). `TargetsImpl.position` is routed through `AnchorFrames`, with the same results.
- **The network version moves to "4"** (new payloads). A 0.9 side fails a 0.10 one at login on the missing channels, as before.
- **The client config** gains `drawing_distance`; `cue_draw` now also governs scenes (its page says so).
- **`tools/suite.js` and `suite/README.md`:** rule 4's hooks file (section 9), Heddle's two new optional mods, and three mutants.
- **Knack and Qualia** need no change.

## 14. Open points

**For the author** (through the plan's session):

- **A1. A held use on a click volume: decided by the author, "A1 - a" (2026-12-11):** one action per press; a held right-click sets one spike (the other way was one on each newly hovered volume, as vanilla places blocks while use is held). Built so.
- **A2. How far decals, ribbons and meters draw: decided by the author, "A2 - a" (2026-12-11):** a distance of 32 blocks, a client setting (`drawing_distance`; the depth step reaches their spacing at about 41). Built so. The other way was no limit, with each layer's lift growing with the square of the distance (about 0.005 a layer at 64 blocks, so a meter's fill sits about a fortieth of a block off its face there, seen at grazing angles, and the cue's own lift would have to grow with it).
- **A3. Colour per call with Photon (open):** Photon's executors take no colour, but a running particle emitter's start colour is a run-time override slot (section 2), so a per-call tint is probably possible by setting it through the hook; unread in its timing and unrun. 0.10.0 as built leaves a Photon effect in its own colours (only the particle fallback takes the call's colour); this session recommends trying the override in segment 13's throwaway trial before Heddle relies on it, the other way being an untested extra in 0.10.0's hook now.

**For the build:**

1. Settled (finding 15): a scene is the client's whole picture of a target; `put` keeps each drawing's client state when its key and form are unchanged, and `SceneHandle` takes local stamps.
2. Standalone prop models listed with `FileToIdConverter.json("models/heddle_prop")` inside `RegisterAdditional` (read by the analyst, not run): if it fails in the game, a client registrar method listing model IDs replaces it.
3. One draw setting (`cue_draw`) for cues and scenes.
4. `FacePath.between` runs through edge middles and is not straightened; a straightened path (fewer points, shorter) can follow behind the same signature.
5. Who removes a backing entity: the mod (Stint), as the contract has it; Heddle only declines to draw the line and ignores its hit.
6. The 500 ms slack on a stroke's times, and an entity point's reach slack of 1 plus 6 ticks of movement, are proposals tuned in the joinable-server round.
7. `heddle:test_scene` registered in every build so a test client and a plain server agree on the channel list; acted on only under the flag.
8. An item prop sends its whole stack's components (the analyst's 14 proposed keeping only those that change its model): put off, since which components change a model is the item's own (a model predicate can read any); the mod puts in the line the stack it wants drawn, and `Scene.encodedSize` shows the cost.
