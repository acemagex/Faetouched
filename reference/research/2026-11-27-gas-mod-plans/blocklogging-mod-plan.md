# Block-in-block logging mod: plan (draft 1, 2026-11-26)

A plan only. Nothing is built, and nothing in the pack changed. Working name in this document: **the logging mod** (name is an open question, section 8).

Marks used below: **[checked]** = read in an installed jar or upstream source during this session; **[survey]** = from the prior-art researcher's report, with its source links; **[unverified]** = my belief, to be confirmed before or during the build.

## 0. Summary

- **What it is.** A NeoForge 1.21.1 mod in which a *host* block (by ID or tag) can hold one *logged* thing in its own block position: a block state (by block ID or tag) or a fluid (by ID or tag). The host's block state never changes. `Level.getBlockState` always returns the host.
- **Recommended storage.** A sparse second layer per chunk, kept as a NeoForge **chunk data attachment** for saving, with the mod's own small packets for sync, and a cached field on the chunk for fast reads. No change to chunk sections, palettes or the chunk save code.
- **Why.** Every pack mod that matters patches the classes the other designs need. Lithium, Sodium, ModernFix and FerriteCore all mix into `PalettedContainer`; Lithium into `LevelChunkSection` and `FlowingFluid`; C2ME and ScalableLux into `ChunkSerializer` **[checked]**. The attachment route touches none of these.
- **Mixins.** The MVP needs **two**, both on `LevelChunk`, both guarded by one boolean. Everything else in the MVP uses NeoForge events. Deeper behaviours (flowing logged fluids, light, vanilla ticking) each need one more hook, are separate later milestones, and can each be switched off.
- **What a logged block is.** By default it is *passive content*: it is stored, saved, synced, rendered, and readable through the API. Behaviours (entity contact, ticks, light, drops order) are opt-in per rule. Some things can't work generally and the plan says so (section 2).
- **The gas system's need is met by the MVP**: a cloud block state (`faetouched:<gas>_cloud[layers=n]`) can sit inside a fence or crop stick, render there, and be read and moved by the gas script.

## 1. Storage design

### 1.1 The options compared

| | A. Second palette in `LevelChunkSection` | B. Block-state property | C. Wrapper block + block entity | D. Chunk attachment, sparse map (**recommended**) | E. Level saved data |
|---|---|---|---|---|---|
| Example | Fluidlogged-Refilled (a `Short2ObjectMap` per section, by mixin) [survey] | vanilla `waterlogged`, AgriCraft 4.0.30 | Snow! Real Magic, FramedBlocks [survey] | NNP Fluidlogging stores this way [survey] | - |
| Host stays the same block | yes | yes, but only for blocks you own | **no**: host is swapped for a wrapper | yes | yes |
| Works on any mod's block | yes | **no** | only with a wrapper per host shape | yes | yes |
| Read cost | O(1) | free | block entity lookup | flag check, then a small hash lookup | global map |
| Memory | per section, sparse | state count multiplies (816 x (N+1) for AgriCraft) | a block entity per cell | about 20 to 30 bytes per logged cell, nothing for empty chunks | everything loaded at once |
| Save | mixin in `ChunkSerializer` | free | free | NeoForge saves it in the chunk's NBT | own file |
| Sync | mixins in chunk packets; a vanilla client can't join [survey] | free | block entity packets | own packets on NeoForge events | own |
| Mixins into hot shared classes | `LevelChunkSection`, `ChunkSerializer`, `ChunkHolder`, Sodium's `ClonedChunkSection`/`LevelSlice` | none | `BlockStateBase`, `LevelChunk`, many more (Snow! Real Magic) | `LevelChunk` only | `LevelChunk` |
| Mod removed from world | unknown NBT in sections | n/a | **wrapper blocks vanish: holes in the world** | hosts untouched; logged things are dropped | hosts untouched |

- **A is rejected.** It needs mixins in exactly the classes the pack's performance mods rewrite: `PalettedContainer` (Lithium x5 mixins, Sodium, ModernFix x2, FerriteCore), `LevelChunkSection` (Lithium `no_locking`, `block_tracking`), `ChunkSerializer` (C2ME `async_serialization`, ScalableLux `SerializableChunkDataMixin`) **[checked: jar greps]**. Refilled needs a Lithium compat mixin and five Sodium ones, written against old Sodium class names [survey].
- **B is rejected** for the general case: you can't add a property to another mod's block, and states multiply.
- **C is rejected** for the general case: swapping the host for a wrapper changes its ID, so tags, recipes, `instanceof` checks and other mods' logic stop seeing a fence as a fence. It has the fewest reported incompatibilities of all [survey], but only because it is a different feature (a fixed list of hand-made combined blocks).
- **E is rejected**: not tied to chunk loading or saving.
- **D is recommended.** NeoForge 21.1.265 saves chunk attachments itself and offers a holder API (`IAttachmentHolder.getData/setData`) **[checked: `neoforge-21.1.265-universal.jar`, `attachment/` classes]**.

### 1.2 The data structure

- Per chunk: `LoggingChunkData`, absent for chunks with nothing logged. Inside: one entry per section that has content.
- Per section: a small palette of `LoggedContent` (a sealed type: `BlockContent(BlockState)` or `FluidContent(FluidState)`) and a `Short2ShortOpenHashMap` from packed local position (12 bits) to palette index. Counters per section and per chunk: total, fluids, entries with each opt-in behaviour (random tick, entity contact, light).
- **One slot per position** in version 1. A second slot (a fluid *and* a block) is left out on purpose: it doubles every rule about order and conflict. The format carries a version number so it can grow.
- **Fast reads**: the mixin on `LevelChunk` adds a nullable field holding the same `LoggingChunkData` object the attachment holds, plus `boolean hasLogged` and `boolean hasLoggedFluid`. `getData()` on an attachment holder is a map lookup, too slow for `getFluidState`, which entities call constantly. NNP's own source comments call its version of this hook "a significant source of lag" because it loses vanilla's skip for empty sections [survey]; the boolean keeps that skip.
- **Threads**: only the main thread of each side writes. Other threads never read the live maps: the save code, the mesher and (later) the light engine get an immutable snapshot per section, rebuilt lazily after a change (a version counter says when). This matters because C2ME has an `async_serialization` mixin on `ChunkSerializer` **[checked: class exists; whether the attachment codec then runs off-thread is unverified]**, and meshing runs on workers.

### 1.3 How reads see the logged thing

- `Level.getBlockState(pos)`: always the host. Never changed. This is the main compatibility promise.
- **Logged blocks**: only through the mod's API (section 5). Vanilla and other mods don't know they exist, which is the point: nothing else can be confused by them.
- **Logged fluids**: also through `Level.getFluidState(pos)` when the rule says `expose_fluid: true` (the default for fluids), by a return-value hook on `LevelChunk.getFluidState(int,int,int)`. Code that asks the level then sees it: swimming and `isInWater`, the camera's fog, pathfinding (`PathNavigationRegion` asks the chunk), `ServerLevel.tickFluid` **[unverified line by line, from memory of 1.21.1]**.
- **What still won't see a logged fluid**: code that asks the *block state* (`state.getFluidState()`), which has no position. That includes `FlowingFluid.getNewLiquid` (so neighbours don't treat a logged source as a source: section 4.3), Sodium's mesher (`ChunkBuilderMeshingTask` line 121 and `LevelSlice.getFluidState` both read the block state [survey]), and Create's open pipe end [unverified].

### 1.4 Save format

- NeoForge writes the attachment into the chunk's NBT under its own key. The mod's codec writes: `version`, then per section `y`, `palette` (each entry `{block: {Name, Properties}}` or `{fluid: {Name, Properties}}`, the vanilla state codecs) and `cells` (an int array of `pos << 16 | paletteIndex`).
- A palette entry whose block or fluid no longer exists is dropped on load and counted in one log line per chunk (open question: keep it as raw NBT instead, so a mod that comes back gets its content back).
- Chunk upgrades (DataFixerUpper) don't touch attachment NBT; the `version` field is the mod's own upgrade path.
- **Mod removed**: host blocks are ordinary blocks in ordinary sections, so the world loads as if nothing was ever logged. The attachment NBT is ignored and lost at the next save of that chunk [unverified: check how NeoForge treats an unknown attachment key].

### 1.5 Sync

- **Not NeoForge's attachment sync.** It exists in 21.1.265 (`AttachmentType.Builder.sync`, `AttachmentSync.syncChunkUpdate`) **[checked]**, but it resends the whole chunk's value on each change, and NNP's tracker has "Received synced attachments from unknown chunk" spam and lag from it (issues 19 and 25) [survey].
- Instead two payloads of the mod's own: a **full chunk payload** sent on `ChunkWatchEvent.Sent` (only for chunks that have content), and a **delta payload** per chunk per tick listing `(section, pos, state id or empty)`, built from the positions that changed, like vanilla's section update packet. State IDs are vanilla's synced `Block.BLOCK_STATE_REGISTRY` IDs.
- The client applies deltas and marks the block dirty for remeshing (`LevelRenderer.setBlocksDirty`, public).
- Payloads are registered as **optional**, so a client without the mod can join and simply sees hosts only (the opposite of Refilled, where a vanilla client can't join [survey]). Rules are synced at login and on reload (section 3).

## 2. What a logged block does

The principle: **a logged block is content, not a second block in the world.** Vanilla hands every block callback a level and a position, and a block's own code assumes `level.getBlockState(pos)` is itself and that `level.setBlock(pos, ...)` replaces itself. Inside a host both are false. So nothing runs unless the rule turns it on, and the default is the set that is safe for every block.

| Behaviour | Default | How it works | Limits, stated plainly |
|---|---|---|---|
| Stored, saved, synced | on | section 1 | - |
| **Rendering** | on (`render: model`) | NeoForge `AddSectionGeometryEvent`: the mod adds a renderer per section that has content, which draws each logged block's baked model (`BlockRenderDispatcher.renderBatched`) or the fluid (`LiquidBlockRenderer.tesselate`) through a level view that answers with the logged state at that one position. Sodium 0.8 honours the event (`NeoForgeLevelRenderHooks`) **[checked in the jar, and in source by the survey]** | Under Sodium the extra geometry goes through its fallback vertex consumer, slower than its own path: fine for sparse content, to be measured for big clouds. Faces are culled against neighbouring cells, never against the host, so a logged model whose faces lie in the same plane as the host's will z-fight: `render_inset` shrinks it slightly; `render: none` turns it off. Iris shaders with fallback-path geometry: [unverified], a test item. Block entity renderers: no |
| **Outline and picking** | host only | - | The crosshair can't target the logged block. No general fix without a mixin in the hottest shape code |
| **Collision** | host only | - | A logged block adds **no collision**. `getCollisionShape` is per block state, with no general hook for other mods' hosts. Refused, not deferred |
| **Entity contact** | off (`entity_contact`) | The mod checks entities in chunks that have flagged entries (`EntityTickEvent.Post`, one boolean test for all other chunks) and calls the logged block's `entityInside` with the logged state | Works for blocks whose `entityInside` only acts on the entity (cobweb slow-down, berry bush damage, powder snow freezing is partly elsewhere). A logged **fluid** needs none of this: with `expose_fluid`, vanilla's own fluid checks see it |
| **Light emission** | off (`emit_light`), milestone 3 | One mixin where a state's position-aware light emission is read, guarded by the chunk flag, reading the snapshot (the light engine is off-thread) | Deep. NNP had two bugs here (all light suppressed; lanterns at 0) [survey]. Needs testing with ScalableLux. Until then: no light from logged blocks |
| **Light occlusion** | host only | - | Refused: the host decides what blocks light |
| **Random ticks** | off (`random_ticks`) | The mod keeps a list of loaded chunks with flagged entries, and each tick picks random positions per section the way vanilla does | See "ticking" below |
| **Scheduled ticks** | off | The mod's own tick list (`LoggingAPI.scheduleTick`) | Vanilla's `level.scheduleTick(pos, block, n)` from a logged block is dropped by vanilla itself: when it fires, the block at `pos` is the host. Only the API's list works |
| **Block entities** | **refused** | - | A block with a block entity can't be logged (the rule loader rejects it with a message). A second block entity per position can't be done without rebuilding chunk storage |
| **Neighbour updates, `canSurvive`** | off (`survival_check`) | On a neighbour change at a position with flagged content (NeoForge `NeighborNotifyEvent`), the mod calls the logged state's `canSurvive` and releases it if false | `updateShape` is not called (it returns a replacement state for the *world* cell). Logged blocks don't send neighbour updates of their own |
| **Redstone** | none | - | A logged block neither emits nor reads signals. Refused: signal lookups are per block state |
| **Drops** | on | When released with nowhere to go, the logged block's loot table drops (fluids drop nothing) | - |
| **States such as `layers`** | on | Any block state can be stored. A rule may restrict states (`states: {layers: "1-8"}`) | - |

**Ticking, the hard case.** A vanilla block's `randomTick` usually ends in `level.setBlock(pos, nextState)`, which inside a host would replace the host. Three tiers, chosen per rule:

1. `ticks: none` (default). Nothing runs.
2. `ticks: aware`. The mod calls a **logging-aware** handler: a Java interface a mod's block can implement (`LoggedBehaviour.randomTick(level, pos, hostState, loggedState, access)`), or a KubeJS handler registered for the block. The handler changes the logged content through `access`. This is the reliable tier, and the one the gas script uses (in fact the gas script needs no ticks from the mod at all: it runs its own queue).
3. `ticks: vanilla` (milestone 3, marked experimental). The mod calls the block's own `randomTick`/`tick` inside a *scope*: while it runs, a `setBlock` at that same position is redirected to the logged layer (same block: update the logged state; air: remove it; anything else: by the rule, refuse or release). This needs one guarded hook at the head of `Level.setBlock`. It makes simple growers work (crops, sugar cane age, snow melting). It can't fix blocks that read themselves back from the level or act on neighbours as if they were a full cell. Each block wanted here gets a test.

**Breaking order and interaction** (through NeoForge's `PlayerInteractEvent` and `BlockEvent.BreakEvent`; no mixin):

- `break_order: host_first` (default, like water in a fence): breaking the host leaves the logged thing behind as a real block or fluid source in that cell. `logged_first`: the first break removes and drops the logged block and the host stays. Sneaking while breaking inverts the rule's order, so the player can always choose.
- Right-click goes to the host as usual. The mod acts first only when the held item is one that inserts or extracts under a rule (a bucket, a matching block item, or the rule's `extract_tool` tag).

## 3. Configuration

**Three levels, simplest first.** All are datapack data, so KubeJS can write them from a server script.

1. **Tags, for the common case.** Put hosts in the block tag `#<modid>:hosts` and loggable things in the block tag `#<modid>:loggable` or the fluid tag `#<modid>:loggable`. Anything in the second can go in anything in the first, with default flags. One line each: this is "tag it x-loggable".
2. **Named groups.** `#<modid>:hosts/<group>` pairs with `#<modid>:loggable/<group>` (block and fluid tags of the same group name), so a pack can say "gas clouds go in permeable blocks" without opening every fence to every carpet. Example for the pack: `hosts/gas` = `#faetouched:gas_permeable` plus `agricraft:crop`; `loggable/gas` = the cloud blocks.
3. **Rule files**, `data/<namespace>/<modid>/rules/<name>.json`, for flags per pair:

```json
{
  "hosts": ["#minecraft:fences", "agricraft:crop"],
  "logged_blocks": [{ "block": "#faetouched:gas_clouds", "states": { "layers": "1-8" } }],
  "logged_fluids": [],
  "render": "model",
  "render_inset": 0.0,
  "entity_contact": true,
  "ticks": "none",
  "break_order": "host_first",
  "player_insert": false,
  "player_extract": false,
  "on_host_gone": "release",
  "priority": 0
}
```

The IDs in that example are illustrative; `#faetouched:gas_clouds` doesn't exist yet.

- **Reloadable** with `/reload`, because pack development is the stated use and a restart per rule change is the cost AgriCraft's config list has. Rules are compiled at reload into a table keyed by host block state, then by logged block or fluid, so a lookup at run time is two map reads. Tags are resolved at that moment (they are bound by then).
- **After a reload**, existing content that no rule allows any more **stays** (it is checked again when its host changes or something touches it), and `/logging validate` sweeps loaded chunks on request. A reload must never silently delete world content.
- **Defaults**: no rule and no tag means nothing can be logged anywhere. The mod ships empty apart from an optional built-in datapack of examples.
- **Conflicts**: when several rules match a pair, the highest `priority` wins, then the rule naming an ID over one naming a tag; the loser is logged once at reload.
- **Hosts that already have `waterlogged`**: the two are exclusive. A host with `waterlogged=true` (or any non-empty fluid state of its own) accepts nothing; a host holding content that then becomes waterlogged releases its content (caught by the host-change hook). Water in a waterloggable block **stays vanilla**: the mod never takes over the `waterlogged` property, so every mod's waterlogging code keeps working. A rule may list water for a host that isn't waterloggable.
- **Invalid hosts**, rejected at reload with a message: air, blocks with their own fluid state, and (as logged) blocks with block entities.
- **Client and server**: the server's compiled rules are sent to clients at login and after a reload. The client uses them only to predict placement. A mismatch can't desync content, since the server owns it.

## 4. Behaviour case by case

### 4.1 The one rule behind most cases

Every change to the host goes through `LevelChunk.setBlockState`, whoever causes it: a player, a piston, an explosion, `/setblock`, `/fill`, `/clone`, WorldEdit-style tools, Create assembling a contraption. A hook there (only when the chunk has content) queues the position, and at the end of the same tick the mod revalidates it:

- the new host still accepts the content under a rule: **keep**;
- the cell is now air or replaceable: **release**: the logged block state is placed as a real block, a logged fluid as its source block. This is what water does when a fence is broken;
- otherwise (`on_host_gone`): drop the block's loot, or discard; a fluid with no block is discarded. An event fires in every case, so a script can do something else (the gas script would `gasAdd` the layers nearby).

Revalidation is queued, never done inside `setBlockState`, so the mod never sets a block during another block change.

### 4.2 Putting in and taking out

| Case | Behaviour |
|---|---|
| Player holds a loggable block item, clicks a host (`player_insert`) | The state the item would place is logged; the item is used up; the host's own right-click wins unless the player sneaks |
| Player places a host where a loggable block or fluid already is | `BlockEvent.EntityPlaceEvent` gives the replaced state; if a rule allows it, it becomes the content (a fence placed into water-like fluid or into a cloud keeps it) |
| Filled bucket on a host | If a rule allows the fluid: logged, bucket emptied. Otherwise vanilla behaviour |
| Empty bucket on a host with a logged fluid | Removed and bucketed if the fluid has a bucket; otherwise nothing happens |
| Fluid with no bucket or block (the gas fluids) | Only the API and commands can put it in or take it out |
| Dispensers | Milestone 2, by registering dispense behaviour wrappers [unverified which hook is cleanest] |
| Commands | `/logging get|set|remove <pos>`, `/logging fill <from> <to> <content>`, `/logging validate` |

### 4.3 Logged fluids: contained by default

- **`flow: contained` (default, and the only mode in the MVP).** A logged fluid is a still source that never spreads. The mod never schedules a fluid tick for it, so `FlowingFluid.spread` never runs. That removes the "flowing gas places air and erases neighbours" hazard from the AgriCraft notes by construction: a fluid with no block **can't** be given any other mode (rejected at reload).
- **`flow: spreads` (milestone 3).** A logged source feeds its neighbours like water in a fence. This can't be done with events: `FlowingFluid.getNewLiquid` reads the neighbour's fluid from its *block state*, so flowing fluid beside a logged source decides it has no source and dries up. It needs redirects inside `FlowingFluid`, which Lithium also rewrites (`block/fluid/flow/FlowingFluidMixin`) **[checked: the mixin exists]**, and NNP's Lithium crash came from this area [survey]. So: its own milestone, its own config switch, tested with Lithium, and possibly never built if the author doesn't need it.
- Fluids flowing *into* a host from outside are refused by the host itself as today.

### 4.4 World edits and machines

| Case | Behaviour | When |
|---|---|---|
| Explosion destroys the host | Released into the now-empty cell (4.1); the explosion doesn't destroy it in the same blast | MVP |
| `/setblock`, `/fill` over a host | Revalidated (4.1) | MVP |
| `/clone`, structure blocks, structure templates, jigsaw | Content is **not** copied in the MVP (templates store block states and block entities only). Milestone 2 adds capture and placement, which needs a hook in `StructureTemplate` (NNP has one [survey]) | M2 |
| Pistons | MVP: the host moves, the content is released or dropped (4.1). Milestone 2: content rides with the host, using NeoForge's `PistonEvent.Pre/Post` to carry entries, no mixin | M2 |
| Create contraptions | MVP: assembly removes the host, so the content is released and stays behind in the world. Carrying content on a contraption would need Create-side support: not planned | - |
| Create open pipe ends | They read the block state, so they neither fill nor drain logged fluids [unverified]. A small optional compat mixin (AgriCraft ships one for its sticks) is a milestone 2 item, only if wanted | M2 |
| World generation | Features can't place content in the MVP. Whether attachments on a proto-chunk carry into the finished chunk is [unverified]; with templates in M2 | M2 |
| Save, load, chunk upgrade | Section 1.4 | MVP |
| Multiplayer | Section 1.5; the server owns everything, clients only display | MVP |
| Another mod changes the host | Section 4.1 covers it. Another mod can't change the *content* except through the API | MVP |

## 5. API

**Java** (a small `api` package, stable from 1.0):

```java
LoggedContent get(LevelReader level, BlockPos pos);            // null when empty
boolean       canLog(Level level, BlockPos pos, LoggedContent content);   // rule check only
boolean       set(Level level, BlockPos pos, LoggedContent content, int flags);
LoggedContent remove(Level level, BlockPos pos, int flags);    // returns what was there
boolean       release(Level level, BlockPos pos);              // as if the host had gone
void          scheduleTick(ServerLevel level, BlockPos pos, int delay);
```

- `LoggedContent.block(state)`, `.fluid(fluidState)`, `isBlock()`, `blockState()`, `fluidState()`.
- Flags: `UPDATE_CLIENTS`, `FORCE` (skip the rule check, for scripts and commands), `NO_EVENT`.
- `set` and `remove` return whether they applied, so a caller can write "target first, then source" exactly as the gas script does today.
- **Events** on the NeoForge bus: `LoggingEvent.Changing` (cancellable; old and new content, cause), `Changed`, `Released` (cancellable, with where it went), `HostChanged`.
- **Interface for aware blocks**: `LoggedBehaviour` (random tick, scheduled tick, entity inside, on release), found on the block or registered for a block ID.

**KubeJS 2101.7** (an optional plugin inside the mod, loaded only when KubeJS is present):

- A binding `Logging` with the same calls taking KubeJS's level and position types and state strings: `Logging.getBlock(level, pos)` returns a block state or null, `Logging.setBlock(level, pos, state)`, `Logging.getFluid`, `Logging.setFluid`, `Logging.remove`, `Logging.canLog`.
- Events `LoggingEvents.changed`, `released`, `hostChanged`, and `LoggingEvents.behaviour(blockId, handler)` for the aware tier.
- **For the gas script**: a permeable host with no content is "room for 8 layers"; `Logging.getBlock` gives the cloud state and its `layers`; a move writes the target with `setBlock` and then the source, as now. The script's cell read and write helpers would gain one branch each ("is this cell a host?"), which is far less than the two-store design gases.md priced. Whether pass-through stays, or gas now settles in hosts, is the author's design call, outside this plan.

## 6. Mixins

**MVP: two, in one mixin class on `LevelChunk`.**

| # | Target | Kind | Why no event will do | Guard | Risk |
|---|---|---|---|---|---|
| 1 | `LevelChunk.setBlockState` | inject at return | NeoForge has no "any block changed" event; break and place events miss pistons, explosions, commands and other mods | `hasLogged` boolean | Low. Lithium and ScalableLux also inject here; an inject at return doesn't conflict with theirs. It only queues a position |
| 2 | `LevelChunk.getFluidState(int,int,int)` | modify return value | The only way `Level.getFluidState` can show a logged fluid | `hasLoggedFluid` boolean | Medium. Lithium **overwrites** this method (`world/inline_block_access/LevelChunkMixin`) **[checked]**. A return-value hook applied after the overwrite should work, and NNP's crash was with a whole-method wrap [survey]; this is the first thing to test. Can be switched off in the mod's config (fluids then exist only through the API and the renderer) |

The same class adds the cached data field. Both hooks cost one boolean read on chunks with nothing logged.

**Later, each optional and each with its own config switch:**

| # | Milestone | Target | For | Risk |
|---|---|---|---|---|
| 3 | M3 | head of `Level.setBlock`, active only inside the mod's own tick scope | `ticks: vanilla` | Medium: hot method, but one static field read when idle |
| 4 | M3 | where position-aware light emission is read (`IBlockStateExtension`/`BlockStateBase`) | `emit_light` | High: off-thread, ScalableLux replaces the light engine; two bugs in NNP [survey] |
| 5 | M3 | redirects in `FlowingFluid` | `flow: spreads` | High: Lithium rewrites the same code |
| 6 | M2 | `StructureTemplate` fill and place | templates, `/clone` | Medium |
| 7 | M2 | Create's open pipe end (only when Create is loaded) | pipes fill and drain | Low to medium, tied to Create's version |

**Deliberately no mixins** in: `LevelChunkSection`, `PalettedContainer`, `ChunkSerializer`, chunk packets, `BlockStateBase` shape methods, the vanilla section compiler, or any Sodium class. NNP has about 30 mixins including four into Sodium; Refilled has five into Sodium and one into Lithium [survey]. Rendering through `AddSectionGeometryEvent` is what makes that possible here.

## 7. Scope, milestones, tests

**M0, a spike (about 1 session).** A throwaway mod with the two mixins and one hard-coded entry, run in the full pack: does the Lithium overwrite coexist with hook 2; does the event renderer draw under Sodium 0.8 beta and with an Iris shader pack; does a chunk with an attachment save and load under C2ME. These three answers decide whether the plan stands, so they come before anything else.

**M1, the MVP.** Storage, save, sync; rules from tags and rule files with reload; rendering of block models and still fluids; contained fluids with `expose_fluid`; host-change revalidation and release; buckets and block-item insert; breaking order; entity contact; the Java API, commands, and the KubeJS plugin. No ticking beyond the API's scheduled ticks, no light, no templates. Rough size: 3,500 to 5,000 lines of Java and 2 mixins, perhaps 6 to 10 working sessions with review.

**M2.** Pistons carry content; structure templates and `/clone`; dispensers; `ticks: aware` with random ticks; optional Create pipe compat; Jade or WTHIT line showing the content.

**M3, each item only if wanted.** `ticks: vanilla`; light emission; spreading fluids.

**Tests.**
- **GameTests** (NeoForge's framework, run headless): set, get, remove; save and reload a chunk; break host in each order; explosion; `/setblock` over a host; piston; bucket in and out; rule reload with content in place; unknown ID on load; the "no block" fluid never spreads; revalidation never recurses.
- **A test world** in the pack's light test instance: a wall of every host shape with every content type, for the eye (z-fighting, culling, translucent sorting).
- **Compatibility runs in the full pack**, each a short checklist: C2ME (fly fast, restart, compare a content count before and after), ScalableLux (light unchanged around hosts), Sodium and Iris (rendering, a shader pack), Lithium (hook 2, entity-in-fluid checks), FerriteCore and ModernFix (start-up, memory), Create (contraption over hosts, pipe ends), AgriCraft crop sticks as hosts.
- **Performance**: spark profiles of `getFluidState` and the mesher with zero content (the cost must be unmeasurable) and with a few thousand cloud cells changing.

## 8. Risks and open questions

**Risks, most serious first.**

1. **Hook 2 against Lithium's overwrite.** If they can't coexist, logged fluids fall back to API-only visibility (no swimming, no fog), or need a Lithium-specific compat mixin. Found out in M0.
2. **Rendering under Sodium's fallback path and Iris.** If shader packs mis-render it, the fallback is a per-cell block-entity-style renderer, which is slower.
3. **Expectations.** "Log anything in anything" is true for storing, showing and scripting. It isn't true for full behaviour: no collision, no redstone, no block entities, and vanilla ticking only as an experimental tier. The plan's value depends on the author accepting that line.
4. **Gas volume.** Thousands of cloud cells changing per second through hosts means many deltas and remeshes. Bounded by the gas script's 64 updates per tick, but to be measured.
5. **C2ME's off-thread save** reading the data while the server thread writes: handled by snapshots, to be proven by a stress test.
6. **Maintenance**: a real Java mod with a build, a repository, and updates when NeoForge or Sodium change. Two mixins keep that small, but it isn't zero.

**Questions for the author.**

1. **Name and mod ID.** Candidates: Inlay, Nestle, Lodged, Within, Cohabit. Or yours.
2. **Repository**: where should it live (it must be outside the pack's repository), public or private? Nothing has been created.
3. **Licence**: yours to choose (for example MIT, LGPL-3.0, or all rights reserved). It matters before any code is published, and before reading other mods' code closely: NNP's and Refilled's licences weren't checked, and this plan borrows no code from them.
4. **Is the behaviour line acceptable?** Passive content by default; behaviours opt-in; no collision, redstone or block entities; vanilla ticking experimental.
5. **Which M3 items do you actually want**: light from logged blocks, spreading logged fluids, vanilla ticking? Each is a deep hook. If none, the mod stays at two mixins.
6. **One slot per position**, or do you foresee a block *and* a fluid in the same host?
7. **Should the mod take over water** in non-waterloggable hosts only (planned), leaving vanilla `waterlogged` alone everywhere else?
8. **Content whose block was removed from the pack**: drop it with a log line (planned), or keep it as raw data in case the block returns?
9. **Clients without the mod**: allowed to join and see hosts only (planned), or required?
10. **For the gases**: once this exists, should gas *settle* in permeable hosts, keep passing through, or both by host group? That is a gas-system decision this mod only makes possible.
11. **Where to record this plan**: as a Proposal concept in `knowledge/proposals/`, or as the new mod's design document in its own repository (or both: a short proposal linking to the design)?

## 9. Notes for other sessions

- **A correction to carry back**: `knowledge/mods/agricraft.md` (and the AgriCraft notes file) say both fluidlogging mods "rewrite chunk fluid storage". The survey found that **NNP Fluidlogging stores fluids in a NeoForge chunk attachment**, not in chunk sections; its risk is its roughly 30 mixins (including `FlowingFluid`, `StructureTemplate`, the vanilla section compiler and four Sodium classes), not its storage. Refilled does add a map to `LevelChunkSection`. Not edited here: this session writes nothing in the repository.
- **Checked in jars this session**: NeoForge 21.1.265 `attachment/AttachmentType$Builder` (`serialize`, `sync`), `AttachmentSync` (`syncChunkUpdate`, `onChunkSent`), `client/event/AddSectionGeometryEvent` and its `SectionRenderingContext` (`getOrCreateChunkBuffer`, `getQuadLighter`, `getPoseStack`, `getRegion`), `event/level/` (`ChunkWatchEvent.Sent`, `PistonEvent`, `BlockEvent.NeighborNotifyEvent`, `FluidPlaceBlockEvent`, `BlockDropsEvent`, `ChunkDataEvent`); Sodium 0.8.14-beta.2 `neoforge/level/NeoForgeLevelRenderHooks` names `AddSectionGeometryEvent`; the mixin greps of Lithium 0.15.4, C2ME 0.4.0-alpha.0.124, Sodium, ScalableLux 0.3.0-alpha.0.8, ModernFix 5.27.27 and FerriteCore 7.0.3 for `LevelChunk`, `LevelChunkSection`, `PalettedContainer`, `ChunkSerializer` and `FlowingFluid`.
- **Not read**: vanilla 1.21.1 method bodies (claims about `tickFluid`, `getNewLiquid`, the camera and pathfinding are from memory); Create's open pipe class; Iris; how NeoForge handles an unknown attachment key; CB Multipart and other multipart APIs for 1.21.1 (the survey found none but didn't search deeply).
- **Survey sources** (the researcher's links): NNP Fluidlogging, branch `1.21.1-Long-Term-Support` (`src/Readme.md`, `nnp_fluidlogging.mixins.json`, issues 13, 15, 16, 19, 25, 28); NightEpiphany/Fluidlogged-Refilled, branch `v2-1.21-refilled` (`common/.../mixin/classes/storing_and_access/LevelChunkSectionMixin.java`, issues 2, 8, 11); Snownee/SnowRealMagic, branch `1.21-neoforge` (`block/entity/SnowCoveredBlockEntity.java`); XFactHD/FramedBlocks, branch `1.21`; CaffeineMC/sodium, branch `1.21.1/stable` (`neoforge/.../NeoForgeLevelRenderHooks.java`, `ChunkBuilderMeshingTask.java` lines 106, 121, 153, `LevelSlice.java` lines 269 to 271).
