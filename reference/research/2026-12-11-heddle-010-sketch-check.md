# Heddle 0.10.0's signatures sketch, checked against Stint's contract, Heddle 0.9.0 and the game

What was checked: `suite/heddle/docs/api-sketch-0.10.md` in the B-141 task folder as committed in `874af7bb` (2026-12-11), against Stint's contract (`knowledge/apis/suite-stint.md`: the author's choices C20 to C22, "What Heddle gains", "2. Heddle 0.10.0, the client half", "Props", "How every watching player sees the same stint", "Carving and tracing, on paper", "The tiered vein", "The numbers"), Heddle 0.9.0 as built (`suite/heddle/src/` and its pages), the build's rules (`suite/README.md`, `tools/suite.js`), the drawing trial (`prototypes/stint/trial-0.md` and `suite/spike/src/.../client/`), NeoForge 21.1.265's patched sources jar, and the installed GeckoLib 4.9.4 and Photon 2.2.12 jars. Nothing was run in the game. By claude-code/claude-opus-5-5 (a `model-router:analyst`, at the session's request; its reply saved word for word below, the indentation of the hand-back removed). The commit's review (`model-router:reviewer`, FAIL, seven findings) is recorded in the review queue; the sketch's second version answers both.

---

**Conclusion.** The sketch covers every bullet of segment 2: H5, H6 and H7, the four interface points, the client test command's prop, decal, ribbon, effect and traced stroke, the bare-server and hook-absent tests, and the two-player round. It also keeps rules 1 and 4 on paper. No common type names a client class, Photon and GeckoLib are named only under `compat/*/client`, and the api names nothing internal. Its claims about 0.9.0 hold, apart from one stated reason (21).

Even so, the build would hit real faults:
- input repeats (1)
- occlusion beyond the game's ray (2)
- entity-anchored picking (3, 7)
- the hit-to-anchor conversion (4)
- stroke ends (5)
- Photon's block executor (8)
- GeckoLib's built-in offset (9)
- every size figure (14)

All can be fixed on paper before the build. Items marked **[author]** involve a choice a pack maker would read; every other item is not the author's to decide.

1. **§8, repeats read as presses.** `handleKeybinds` runs `continueAttack` in the same tick when `startAttack`'s event was cancelled, because `flag2` stays false (Minecraft.java:2018-2035). It then posts `InteractionKeyMappingTriggered` on every tick the key is held over a block (1626-1637). `startUseItem` also posts every 4 ticks (1702, 2032). The sketch treats each event as a PRESS, so a held click on a CLICK volume reports about 20 presses a second (attack) or 5 (use). Swinging on cancelled repeats also sprays the hit particles of the block behind (1632-1634). TimedClient already solves this with a fresh-press flag (TimedClient.java:119-141).
   - Fix: a PRESS only for the first event after a fresh key press, and repeats cancelled with `setSwingHand(false)`.
   - Whether a held USE places on each newly hovered face, as vanilla block placing does, is **[author]**. I recommend one per press.

2. **§8, reach and occlusion.** `GameRenderer.pick` casts `max(block, entity range)` and turns a farther hit into a MISS at that hit's location (GameRenderer.java:807-839). "No farther than `mc.hitResult`" therefore cannot see walls beyond 4.5 blocks.
   - If a MISS counts as finite, `Reach` is useless.
   - If it counts as infinite, as the trial did (Trial.java:437), picks pass through walls.
   - Fix: when a `Reach` applies, Heddle runs its own `level.clip` (OUTLINE, fluids NONE) along its ray. Also re-pick inside the input handler: the tick re-picks at partial 1.0 just before keybinds (Minecraft.java:1801), so the last frame's hover can be stale.

3. **§8, entity-anchored volumes lose to their own entity.** A volume riding an entity (a branch on a felled log) usually lies inside that entity's AABB, which the game hits first, so it never wins.
   - Fix: ignore the game's entity hit when that entity is the volume's anchor entity or the line's backing entity.
   - `PropLine.entity` is a type (sketch line 56), so the client cannot tell which entity backs the line. Carry the entity's UUID, which Stint assigns when it makes the entity.

4. **§3/§8, converting a hit to an anchor.**
   - (a) `Anchor.Face` throws outside 0 to 1 (Anchor.java:43). Generous boxes overhang edges, so clamp u and v.
   - (b) `ShapeHit.face` is dropped. Carving needs to know which side was hit, so add `Direction face` to `PickSample`.
   - (c) `ZonePoint.normal` is a `Direction` (Anchor.java:69), so snap the turned normal to one.
   - (d) A zone point on a scene whose target is not a zone has no position (TargetsImpl.java:118-119). Refuse it at `put`.
   - (e) The server drops a sample whose `Targets.position` is empty, or whose `EntityPoint` UUID is not the entity target's.

5. **§3/§4, stroke ends with a frozen `PickPhase`.** The client sends RELEASE also when a volume or scene goes or a screen opens. The server drops reports whole, and strokes end silently at logout, death, travel or a new PRESS. A handler cannot tell a finished trace from an aborted one, and the enum is frozen (line 134).
   - Fix: add `CANCEL` now. Heddle sends it to the handler for every stroke ended without a release, and the client sends it for an abort.
   - Also bound `millis` per stroke: non-decreasing, and at most the server's time since PRESS plus slack. The contract wants tracing "bounded on the server" (suite-stint.md:564-565), and §4's checks list has no such bound.

6. **§4, reach slack (open point 7).** Vanilla's slack is 1.0, measured to the block's AABB, or to the entity's AABB at entity range (ServerGamePacketListenerImpl.java:1112, 1558; Player.java:2224-2231). An entity-local sample is placed on the server's entity, which leads the client's interpolated one by about 3 ticks plus half the round trip:
   - a log dragged at 0.2 blocks a tick: about 1 block
   - a minecart at 0.4 blocks a tick: 1.5 to 2.5 blocks
   - Fix: keep 1 for faces and zones; for entity anchors use 1 + 6 × the entity's displacement per tick. 40 reports a second is ample once 1 is fixed.

7. **§5/§7, the entity frame on the client.**
   - `TargetsImpl` uses `yBodyRot` for living entities and the part's own position, and ignores `part` for `AnchorFrame` entities (TargetsImpl.java:125-137). The client must interpolate the same values (`yBodyRotO`, `xRotO`, the part's `xo`). Fix: route `TargetsImpl` through the new `api.AnchorFrames`.
   - `ClientLevel` has no public UUID lookup: `getEntities()` is protected (ClientLevel.java:937), and only `getEntity(int)` is public (362). Keep a map from `EntityJoinLevelEvent` and `EntityLeaveLevelEvent`.
   - Ribbons riding an entity must be cached in the anchor frame and transformed every frame. "Rebuilt only when points change" (§7) fails for these.
   - For axis-aligned entity normals, use `Direction.getRotation()`. `rotationTo` leaves the twist about the normal arbitrary.
   - I checked that `getRotation`'s local x is the face's u and local z its v on all six faces (Direction.java:119-127 against `Face.local()`). State this, so `Meter.along` is defined.
   - Also state the sign of the turn's yaw.

8. **§9/§6, effects.**
   - `BlockEffectExecutor` destroys its runtime when the Block at its position changes or unloads (Photon 2.2.12 jar, `updateFXObjectTick`, bytecode 19-90). The vein's split, played at a vein face as the harvest breaks members, is cut short. Fix: run face and zone effects from the open block in front of the face, offset back to the point.
   - `ClientEffects.play` plays "before the server's word", and `heddle:effect` then reaches the same player again, doubling it. Fix: add an `except` player to `Effects.play`.

9. **§7/§9, GeckoLib's offset.** In the 4.9.4 jar, `GeoObjectRenderer.preRender` ends with `translate(0.5, 0.51, 0.5)` (bytecode 41-48). A geo prop in the posed frame would float 0.51 blocks off the face.
   - Fix: the hook subclasses the renderer and overrides `preRender` without that translate. Define a geo model's floor centre as its pivot.

10. **§7, the ghost render type.** Mapping every type to `RenderType.translucent()` (a chunk type on the block atlas) draws a GeckoLib prop with the wrong texture and doubles glint types.
    - Fix: `renderSingleBlock` takes a render type (BlockRenderDispatcher.java:133-147). Pass `Sheets.translucentCullBlockSheet()`; map only block-atlas types for items and drop glint; the GeckoLib hook uses `entityTranslucent(its texture)`.

11. **§3/§7, layers.**
    - The 0.002 spacing was seen only close up. With a 24-bit depth buffer and near plane 0.05 (GameRenderer.java:93), resolution is about 0.0012 blocks at 32 blocks and 0.0049 at 64, and scenes draw to render distance. Fix: a draw distance for decals, ribbons and meters, or a lift scaled with distance. The distance itself (the look) is **[author]**.
    - `Layer` is frozen with its lift by ordinal, which blocks 0.11.0's layers. Make it not frozen, with the lift as a field.
    - Decals overhang their face. The trial clamped them (Trial.java:542-545); clamp or clip.

12. **§3, ribbon corners.**
    - Compare "same world position" with a tolerance: float u and v from two faces differ in the last bits.
    - State the rule: concave when the next normal points against the incoming direction, convex when along it (Ribbon.java:53-69).
    - Bends on one face (a traced stroke) need clamped miter joins, or the overlapping translucent quads blend twice.
    - Marks need their own trim at corners.

13. **§3/§10, FacePath's single predicate.** With `solid = veinMember` (line 326), stone beside the vein counts as open. `between` then walks buried faces (the ribbon lies inside stone) and finds convex corners at every member-to-stone border.
    - Fix: two predicates, `solid` (the world, for corner geometry) and `allowed` (faces that may carry the path).
    - `between` must emit both corner points at every edge, and straighten staircase paths.
    - The doc comment promises a point at a distance, but no method gives one.

14. **§3/§10, sizes, recomputed.** Assumptions:
    - strings: a length VarInt plus UTF-8
    - face anchor: 19 bytes
    - `Vec3`: 24 bytes (`writeVec3`); `Vector3f`: 12
    - `AABB`: 48 bytes
    - an item stack: 6 bytes (the item registry holds 13,625 items, so a 2-byte id)

    Per part (the sketch's figure in brackets):
    - prop: 164 bytes, 238 with a move (70; the sketch's own parts sum to 110 and 162)
    - ribbon of 32 points with 3 marks: 662 (610)
    - crack decal: 87 (60; the vanilla texture path alone is 45)
    - face volume: 143 (60)
    - meter: 72

    Tier 2 as the sketch summed it comes to **6.33 KiB**, or 5.49 KiB with `Vec3` and `AABB` sent as floats, not 4.3 KiB (§10) or 3.5 KiB (§3). Stint's members add about 0.5 KiB. Each exposed face beyond 12 adds 95 to 143 bytes, so a vein with about 20 exposed faces overflows 8 KiB. The caps allow 128 ribbons of 256 points: about 710 KiB with face points, about 2.2 MiB with entity points, not "roughly 40 KiB".
    - Fix: state each sent encoding (floats for `Vec3` and `AABB`) and add an exact total byte cap. `encodedSizeHint` is also missing from `Scene`'s listing; make it exact.
    - Strip item components to those that change the model.
    - Stint should pick spike faces by the game's block hit on members it already sends, not by per-face volumes.

15. **§6, `put` wipes client state (open point 1).** Each summary, for example a crack stamped on every hit, resets appended points, lit marks and meter overrides. Lit notches would go dark until the next beat.
    - Fix: `put` keeps a drawing's client state when its key and stored form are unchanged.
    - Add `SceneHandle.putDrawing` and `removeDrawing` for local stamps. No network patch is needed, since Heddle sends no scenes.

16. **§6, IDs and hover.**
    - The namespace check reads `ModLoadingContext`, which is set only during mod-bus events (HeddleClient.java:120-125), so it cannot work at `put` time. Fix: register scene IDs in `RegisterHeddleClientEvent`.
    - A scene that fails to draw must also stop picking, as the trial cleared its hover (Trial.java:511).
    - `Picks.hovered()` should return `ClientHover`.
    - `ClientHover.sample` must be optional on leaving.
    - Add a MOVE phase, so C21's chip preview can follow the cursor.

17. **§10, picks against the beat, and box sizes.**
    - The spikes take ATTACK while the beat uses attack. A HIGH-priority cancel starves `TimedClient`, which listens at NORMAL and does not receive cancelled events (HeddleClient.java:58). Fix: picks yield to an engaged timed input that applies to the block behind.
    - The spike's box (0.35 to 0.65, scaled 0.55) is 0.165 blocks wide. That is under the contract's quarter to a third of a block (suite-stint.md:304) and the 0.3 the author passed in the trial.
    - The face volume `AABB(-0.5,0,-0.5,0.5,0.01,0.5)`, posed by `IDENTITY` with its pivot (0.5, 0, 0.5), lands half a block off. Use `(0,0,0)` to `(1,0.01,1)`, and rename `IDENTITY`.

18. **§11, carving at block resolution.**
    - One volume per block hits `MAX_PICKS` 64 and the 8 KiB cap. Real blocks already give the game's block hit, block and face.
    - Ghost blocks drawn where real opaque blocks stand fail the depth test. This is the contract's "guide inside a solid" problem, already at block size. Use decals on exposed faces, or slightly enlarged ghosts.
    - Vanilla scrolls the hotbar while sneaking, so C21's tool must cancel `MouseScrollingEvent`. Say whose job that is.

19. **§12, tests.**
    - `/heddlescene` has no entity round and no hold round, so the reach slack and the stroke checks never meet real latency. Add `entity` and `trace` to it.
    - Testing "without Photon" or "without GeckoLib" in game needs a switch under the flag that forces the fallback. Many pack mods require GeckoLib, so removing it is not practical.

20. **Rule 4, the hooks (open point 8).** The resource passes only because `tools/suite.js` skips resources before rule 4 (line 419). The README forbids working around a check (README.md:58).
    - Fix: write the rule into rule 4, and have the check confirm that each key is in the mod's optional list and its class sits under `compat/<key>/client/` in the same jar. Add a mutant for each.
    - LDLib2 goes in `compileAgainst` only.

21. **Claims about 0.9.0.**
    - §8 says the unused right-click "listens at NORMAL". It is a mixin at `startUseItem`'s HEAD and TAIL (MinecraftUseMixin.java:18-26). A cancelled use returns before TAIL, so the outcome holds; only the reason is wrong.
    - The rules paragraph omits 0.9.0's "one primitive or string" allowance (api-sketch-0.9.md:13). `FacePath.Solid(BlockPos)` follows `BlobFill.Probe`'s precedent, which is fine.
    - `Anchor`'s doc still promises a line anchor in 0.10.0 (Anchor.java:27-28).
    - Route the `heddle:effect` and `heddle:test_scene` client handlers through a bridge, as `TimedClientBridge` does.

**Open points**
- 1: see finding 15.
- 2: keep the folder convention. I confirmed that `ModelBakery`'s constructor fires `RegisterAdditional` in `thenCombineAsync` (ModelBakery.java:120-124, ModelManager.java:108-110), and that `<ns>:heddle_prop/<path>` matches the game's model lister. List the files with `FileToIdConverter.json("models/heddle_prop")`.
- 3: agree.
- 4: see finding 13.
- 5: agree, with the UUID from finding 3.
- 6: **[author]**. A colour per call is possible only with particles; colours per ore mean one Photon file each.
- 7: see finding 6.
- 8: see finding 20.
- 9: confirmed public (EntityRenderDispatcher.java:79).
- 10: agree.

**To verify in game:**
- a held click on a CLICK volume reports once
- a pick across a plot with `Reach` stops at a wall
- a branch prop on a moving minecart picks, with the server's reach check passing
- decals at 16, 32 and 64 blocks, shaders on and off
- a geo prop sits on the face
- the vein's split effect survives the harvest
- lit notches survive a crack's summary
- `/heddlescene trace` with a second player

**Process notes:** two of my commands were blocked by the project's command checks: a `cd` into `.tasks/B-141` (my error, against the brief) and a Bash heredoc. I redid both with absolute paths and an inline `node -e`. Existing checks already cover both, so no new lesson is needed. My scratch files are in `C:/Users/Ace/AppData/Local/Temp/claude/s/599339531920/scratchpad/analyst1/` (extracted game sources and class dumps).
