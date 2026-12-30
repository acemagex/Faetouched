---
title: "Heddle Target Kinds & Anchors"
summary: "Pluggable target kinds (block, block_blob, zone, entity), non-chunk-loading flood fills, anchors, and target_number quantities."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/target/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Kinds of target and anchors (0.9.0)

A **target** is what a sequence of physical actions works on: a blob of blocks (a vein), a zone (a plot), or an entity (a felled log). Heddle owns the **kinds of target**, so a mod such as the Dynamic Trees compatibility mod can add a tree or a log kind without naming the mod that runs stints on it.

## Reading a target file

A mod keeps its own target files (Stint's are `data/<namespace>/stint/target/<path>.json`). It hands each object to Heddle, naming its own keys so the kind sees only its own:

```java
DataResult<TargetSpec> spec = HeddleApi.targets().read(json, Set.of("format", "numbers", "sequence"), HeddleApi.rules(registries));
```

`"kind"` names the kind (a bare name is Heddle's own). The kind refuses any key it does not know.

**Keys a kind must not take** (0.11.0): a calling mod's own keys sit beside the kind's in the same object, so a kind never uses a name a mod reserves. Stint reserves `format`, `sequence`, `floor`, `numbers`, `shown`, `watch`, `reveal`, `session` and (since Stint 0.21.0) `placed_from` and `pattern` on its target files (`Readers.TARGET_KEYS` in Stint), beside `kind`, which is the kind's selector in every file. A kind added later checks its keys against these.

<!-- schema: none: a target file is the calling mod's format; its kind's settings are below -->
```json
{ "format": 1, "kind": "block_blob", "blocks": "#mypack:veins/tin", "max_size": 64, "unbreakable": true,
  "numbers": { "richness": { "type": "random", "min": 0, "max": 100, "whole": true } }, "sequence": "mypack:vein/tier1" }
```

## What a spec does

| Call | What it does |
|---|---|
| `find(new FindContext(level, player, touched))` | What a touch makes of this spec: `Found(target)`, `Refused(reason)` ("too large", "move closer") or `NotThis` (not this spec's at all, so the caller tries another). `touched` is a block face (`Touched.Block`), an entity (`Touched.OfEntity`) or a staked box (`Touched.Box`) |
| `stillThere(new TargetQuery(server, target))` | `THERE`, `GONE` or `UNKNOWN` (what it needs to look at is not loaded: ask again when it is). Never loads a chunk |
| `numbers(query)` | Numbers the kind works out live: a blob's `size`, a zone's `area` and `volume` |
| `anchors(query)` | Points props and drawings may use, worked out now: a blob's exposed faces |
| `harvest(new HarvestContext(player, target, cause))` | Takes the target: breaks, gives or hands off new targets. Refused whole when the player is not in the target's dimension |

**Drawn numbers** (a vein's Richness, drawn once) are not the kind's: the calling mod evaluates its own quantities with the context's `target` set (`RuleContext.Builder.target`), so a drawn number may read `{ "type": "target_number", "name": "size" }` ([rules](rules-writing.md)).

## Heddle's kinds

| Kind | Settings | Finds | Identity | Numbers | Harvest |
|---|---|---|---|---|---|
| `heddle:block_blob` | `blocks` (an ID, `#tag` or list), `max_size` (1 to 4,096, default 64), `reach` (`faces`, `edges`, `corners`; default `faces`), `unbreakable` (default false) | the blob a touched block belongs to, by a flood fill that never loads a chunk; refused when larger than `max_size` or when part of it is not loaded | its lowest member (by y, then x, then z) | `size` | breaks every block that is still a member, with no tool, at any distance, drops collected; a member of destroy speed -1 only with `unbreakable: true`. Blocks harvested so must not set `requiresCorrectToolForDrops`, or they drop nothing ([acting as a player](actions-and-guards.md)) |
| `heddle:block` (0.21.0) | `blocks`, `unbreakable`, as above | the touched block alone, whatever stands beside it: two anvils side by side are two targets, where a `block_blob` with `max_size` 1 refuses both. For a station or a lone workpiece | its position | `size` (1) | as `block_blob` |
| `heddle:zone` | `max_size` (`[x, y, z]`, each 1 to 64, default `[16, 8, 16]`), `ground` (an optional condition, asked at every position of the bottom layer) | a staked box within the size whose ground holds | its corner and size | `area`, `volume` | nothing (giving items and lifting a guard are the calling mod's) |
| `heddle:entity` | `entities` (an ID, `#tag` or list of entity types) | a touched entity of those types, never a player | its UUID, with no dimension | none | nothing |

An entity's removal for good (killed, discarded) is the calling mod's to see, from `EntityLeaveLevelEvent` and its removal reason: `stillThere` cannot tell a removed entity from an unloaded one, so it answers `UNKNOWN`, never `GONE`.

## Stored and sent forms

Every type below has a `CODEC` (saved files) and a `STREAM_CODEC` (messages).

| Type | Stored form |
|---|---|
| `TargetIdentity` | `{ "kind", "dimension"?, "id" }`; an entity's has no `dimension` (a UUID is unique across dimensions, so an entity target that changes dimension keeps one identity) |
| `TargetId` | `{ "type": "block", "pos": <packed long> }`, `{ "type": "zone", "corner": [x, y, z], "size": [x, y, z] }`, `{ "type": "entity", "uuid": <int array> }` |
| `Target` | `{ "identity", "members"?: [<packed long>...], "data"? }`: members lowest first, the first the identity's position, at most 4,096; `data` the kind's own, at most 1,024 bytes as NBT |
| `Anchor` | `{ "type": "face", "format": 1, "pos", "face", "u", "v" }`, `{ "type": "zone", "format": 1, "offset", "normal" }`, `{ "type": "entity", "format": 1, "uuid", "part", "local", "normal" }`; a missing format reads as 1, a higher one is refused |

**Changing one of these forms reaches old worlds.** Stint saves a `Target` in every record, and `Target` has no format number of its own: a changed codec needs a migration of Stint's record file, or worlds lose their running stints.

`TargetIdentity.asKey()` is a string of at most 256 characters, used as an activity's key.

## Anchors

- **A face point** (`Anchor.Face`): `u` and `v` from 0 to 1 run as a texture on that face appears from outside, upright: u left to right, v top to bottom, (0, 0) the top left. `local()` gives the block-local point: north `(1 - u, 1 - v, 0)`, south `(u, 1 - v, 1)`, west `(0, 1 - v, u)`, east `(1, 1 - v, 1 - u)`, up `(u, 1, v)`, down `(u, 0, 1 - v)`.
- **A zone point** (`Anchor.ZonePoint`): an offset in blocks from the zone's corner, and the way the surface faces.
- **An entity point** (`Anchor.EntityPoint`): a point in the entity's own frame (`part` -1 for the entity itself). An entity class may give its frame itself by implementing `AnchorFrame` (an origin and a rotation, exact where vanilla's synced rotations are not: vanilla sends yaw and pitch in 1/256 of a turn); otherwise the frame is its yaw (a living entity's body yaw) about y, then its pitch about the turned x, yaw 0 facing +z, so local +z is the entity's forward.
- `HeddleApi.targets().position(server, identity, anchor)` places any anchor in the world, against its target; empty when that is not loaded.
- **Not frozen:** a line or edge anchor may come later, so a switch over `Anchor` needs a default branch.

## The flood fill

`BlobFill.fill(start, probe, member, maxSize, reach)` is the fill the blob kind uses, for any mod: breadth first from `start` through every neighbour the predicate accepts, stopping at the first unloaded position (`Unloaded`) and as soon as it holds more than `maxSize` members (`TooLarge`). `BlobFill.probe(level)` reads a level without loading a chunk. The members come back lowest first, so two fills from any two members of one blob are equal lists. Since 0.11.1 the blob kind answers a fill that stops at the touched block itself (unloaded) with `NotThis`, not a refusal: that block is no known member. A fill that stops at an unloaded neighbour still refuses, "move closer".

## A session that follows its target

`ActivityAnchor.following(entity)` and `ActivityAnchor.around(dimension, box)` ([activities](activities.md)) give a session on an entity target or on a long blob or wide zone a distance rule that fits it.

## Registering a kind

```java
modBus.addListener(RegisterHeddleEvent.class, e -> e.targetKind(ResourceLocation.fromNamespaceAndPath("mymod", "tree"), TreeKind::parse));
```

`TargetKind.parse(TargetSettings)` returns a `TargetSpec`; both are mod-implemented interfaces that only ever gain default methods. Every spec method is called on the server thread and must never load a chunk.
