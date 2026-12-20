# Heddle 0.7.0: the signatures sketch (phase 2a, segment 1)

On paper first: it is what stage 2 of backlog item B-123 builds Heddle 0.7.0 from. It adds the shared services the [Knack contract](../../../knowledge/apis/suite-knack.md) ("What Heddle gains first") needs and Heddle's contract places in phase 2a ([Heddle's contract](../../../knowledge/apis/suite-heddle.md), "Shared services" and the open question "Is a rule ever evaluated on the client?"): acting on the world as a player with the point that asks "may this action touch this block?", timed input, one arbiter of what a player is doing, a tool's rules asked of the stack, a piece on the HUD and a cue on a block face, and state sent to one player with the service by which the server answers a rule for a watching client. It is written against Knack's needs in phase 2a and Stint's in phase 2b ([Stint's contract](../../../knowledge/apis/suite-stint.md), [the first vein stint](../../../knowledge/apis/suite-first-vein-stint.md)).

**Third version** (2026-12-08), the one the build follows. The first (`ab4ca535`) was rewritten as the second (`fad32581`) against the Knack contract as revised on `main` (`5084297c`, from the analyst's check `reference/research/2026-12-08-knack-contract-check.md`) and the author's answers (`4883e076`); two rounds of review fixes followed (`387f56cd`, `686f2e29`). This version applies the analyst's fit check of the second (`reference/research/2026-12-08-heddle-07-sketch-check.md`) and the plan's session's rulings on it: timed input gains a client lifecycle and is kept and re-sent with its owner, and the server ends counted inputs and builds their results (section 7); every mod-implemented call takes one record (sections 3, 7, 8, 9); the touch point's actor is optional and the question carries its origin, guards seeing suite actions only in 0.7.0 (section 3); the clock is an offset over the game's time (section 5); activities can end by themselves (`EXPIRED`); `UsableBlocks` is left out (section 6); rule watches are built last, on the plan's word (section 9).

**Authorities, in order:** the author's calls in the Knack contract and the gameplan; Heddle's contract; Stint's two pages; the build's rules in `suite/README.md`. Where this page proposes, it says so; every choice the contracts left open is numbered in section 14.

**Every claim about the game** cites a class and method read on 2026-12-08 from the sources jar of NeoForge 21.1.265's patched game (the main folder's `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`, Mojang names) and, for Sodium, Iris and Highlight, from their installed jars with `node tools/jar.js`. The runtime client jar (`libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-client.jar`) carries the same Mojang method names (`startUseItem` in `Minecraft.class`, `useWithoutItem` in `BlockBehaviour.class`), so reflection by those names works in a released game.

**The rule on interfaces** (since 0.5.1): an interface a mod implements gains only `default` methods; one only Heddle implements may gain abstract ones. Each new type below says which it is. **Every method of an interface a mod implements takes one record** (or nothing, or one primitive), so a field can be added later without changing every implementation; default methods only ever let a method be added, never a parameter (the Knack contract's "one context object", applied to Heddle's own callbacks).

**Sealed types and `EndReason` are frozen:** the cases of `Begun`, `BreakResult`, `Charge`, `CueFaces`, `BeatResult.Kind`, `EndReason`, `TouchActor` and `TouchOrigin` change only with a new major version, said in the README's change list, so a caller may switch over them without a default. The rule watches' sealed types (section 9) are not frozen until they are built, since their first caller designs more targets.

## 1. The shape in one paragraph

Heddle 0.7.0 gives every suite mod one way to **act on the world as a player** (`PlayerActions`: break a block with the real tool in the main hand through the game's own `ServerPlayerGameMode.destroyBlock`, adding by default the checks the game leaves to the caller and the sound and particles it withholds from the breaker; take a cost from a tool through its ordinary damage method, refusing one that would break it; and ask the one point "may this action touch this block?", which mods answer with a `TouchGuard`, seeing in 0.7.0 the suite's own actions only); **a tool's rules asked of the stack** (`ToolRules` and the condition `heddle:tool_can`, over NeoForge's `ItemAbility` question and the tool's own "correct for this block", answering on a client); **one arbiter** (`Activities`): a mod registers kinds of activity with their rules (what they claim, who outranks whom, what death, logout, travel, leaving survival and a reload do, an idle time-out and a distance for a session), begins activities for a real player with an optional end time, and is told when the arbiter pauses, resumes or ends one; the arbiter keeps the running set on the player and keeps **the player's own clock**, an offset over the game's time that stands still while the player is away, so a cooldown or a duration written as a time on that clock counts down only while the player is there; **the unused right-click** (`UnusedUseEvent`): Heddle's client notices a fresh right-click for which the game found nothing to do, with switches for the points still open with the author and room for mods' own notes, and the server posts it as an event after its own checks; **timed input** (`TimedInputs`): a beat with an owner, a start and an end, judged on the client from the press's own time, kept and re-sent with its owner, ended and scored by the server, ordinary mining suppressed on both sides only on the blocks the owner says it applies to, hits bounded by a loose bucket over real time; **state sent to one player** (`PlayerData`: a saved, versioned value on the player with its migrations, replaced whole, sent to that player only, with listeners on the client) and, built last, **rule watches** (`RuleWatches`); and, on the client only (`dev.acemagex.heddle.api.client`), **pieces on the HUD** laid out together near the crosshair and **cues on any face of a block** the caller names, with a ready-made beat cue that Knack's timed strike and Stint's vein beat share. Heddle owns the wire and the saved forms of all of it; each owning mod keeps its own state (Knack's cooldowns and charges, Stint's records and locks) in its own `PlayerData` or chunk attachment.

## 2. What the game does, read from its classes

These facts decide the signatures below. Each section of the design points back here by number.

### G1. The right-click, on the client (`Minecraft.startUseItem`, `Minecraft.handleKeybinds`)

- A fresh press is `options.keyUse.consumeClick()` in `handleKeybinds`, which calls `startUseItem`; then, in the same tick, `handleKeybinds` calls `startUseItem` again whenever the key is down and `rightClickDelay` is 0. `startUseItem` sets `rightClickDelay = 4` only when it gets past its first guard (not destroying), so a held button repeats every 4 ticks, and **while mining, a press reaches `startUseItem` twice in its first tick** (once from `consumeClick`, once from `isDown && rightClickDelay == 0`). Nothing in the call says which is which.
- `startUseItem` does nothing while `gameMode.isDestroying()` (a right-click during mining is ignored) or while `player.isHandsBusy()`.
- It loops over `InteractionHand.values()`: **the main hand first, then the offhand.** For each hand: NeoForge posts `InputEvent.InteractionKeyMappingTriggered` (`ClientHooks.onClickInput`); a cancelled one returns at once. A stack not enabled for the level returns. Then by the hit result:
  - **an entity:** `gameMode.interactAt`, then `gameMode.interact`; a consumed result returns; any other result, FAIL included, goes on to the item's own use below;
  - **a block:** `gameMode.useItemOn`; a consumed result returns; **`InteractionResult.FAIL` returns** (no `useItem`, no offhand: a refused use on a block ends the click); a PASS goes on.
  - With an empty hand and a miss, `CommonHooks.onEmptyClick` posts `PlayerInteractEvent.RightClickEmpty` (client only).
  - With a stack in the hand, `gameMode.useItem`; a consumed result returns; a FAIL goes on to the next hand.
- So the main hand and the block are always tried before the offhand. An offhand torch that places, or a shield that raises, blocks activation, as the author wants ("the offhand takes precendence"); a main-hand use (an axe that strips) wins before the offhand is asked.
- **There is no NeoForge event after the loop.** "Nothing was done" is learnt reliably only at the end of `startUseItem` when the loop falls through: every `return` inside the loop is a separate `RETURN` instruction, and the fall-through reaches the method's last one (a mixin's `@At("TAIL")`). The guards at the top jump to that same last instruction, so Heddle reads them at `@At("HEAD")` and remembers how far the press got.

### G2. The block's use, and what sneaking skips (`MultiPlayerGameMode.performUseItemOn`, `ServerPlayerGameMode.useItemOn`)

- Both sides post `PlayerInteractEvent.RightClickBlock` first (`CommonHooks.onRightClickBlock`), then call `itemstack.onItemUseFirst`, then the block's use, then the item's `useOn`.
- The block's use is `blockstate.useItemOn(...)`, and when that answers `PASS_TO_DEFAULT_BLOCK_INTERACTION` **and the hand is the main hand**, `blockstate.useWithoutItem(...)`.
- **Sneaking skips the block's use** when `player.isSecondaryUseActive()` and a held item does not bypass it (`IItemStackExtension.doesSneakBypassUse`, true for an empty stack). The client skips when sneaking and either hand does not bypass (`!main.bypass || !off.bypass`); the server when sneaking, a hand is not empty, and not both bypass. With a pickaxe in hand both skip.
- While the game skips it, nothing in the game says whether the block *would* have been used: the only way to know is to call `useItemOn`/`useWithoutItem`, which act.
- **Redstone ore uses a pickaxe's right-click** (`RedStoneOreBlock.useItemOn` lights the ore and answers `SUCCESS` for anything but a placeable block item), on the client too, so without sneaking the click ends there.
- Every `useItemOn` and `useItem` on the client is sent to the server whatever it answered (`MultiPlayerGameMode.useItemOn` and `useItem` send `ServerboundUseItemOnPacket` and `ServerboundUseItemPacket` inside `startPrediction`), and the server runs the same steps (`ServerGamePacketListenerImpl.handleUseItemOn`, `handleUseItem`). The server never learns that the client's loop ended with nothing done.

### G3. Mining, on the client (`Minecraft.startAttack`, `continueAttack`; `MultiPlayerGameMode.startDestroyBlock`, `continueDestroyBlock`, `stopDestroyBlock`, `sameDestroyTarget`)

- A fresh press of the attack button is `keyAttack.consumeClick()` in `handleKeybinds`, which calls `startAttack`; `startAttack` returns early while `missTime > 0`. Holding the button calls `continueAttack(true)` every tick; releasing it calls `continueAttack(false)`, which calls `stopDestroyBlock` (an `ABORT_DESTROY_BLOCK` packet, progress to 0) if a block was being broken.
- Both `startAttack` and `continueAttack` post `InputEvent.InteractionKeyMappingTriggered` for the attack key before acting; a cancelled one acts on nothing, and in `continueAttack` it returns before `continueDestroyBlock` **without calling `stopDestroyBlock`**, so a mine already under way stays frozen with `isDestroying` true. `setSwingHand(false)` stops the swing either way.
- **Progress is summed per tick on the client:** `destroyProgress += blockstate.getDestroyProgress(...)` in `continueDestroyBlock`.
- **The pause after a broken block:** `destroyDelay = 5`, counted down one per tick in `continueDestroyBlock` before any progress; the next block's first tick adds none either (the check's "ceil(1 / progress) + 6 ticks per block").
- **What resets progress:** another block, or a held stack for which `shouldCauseBlockBreakReset` answers true (`sameDestroyTarget`), restarts at 0 through `startDestroyBlock`, which sends `ABORT_DESTROY_BLOCK` for the old block. `IItemExtension.shouldCauseBlockBreakReset` answers true for another item and, for a damageable item, for any component change other than damage (the fix for MC-176559). **So nothing may write a component on a held stack while it mines** except its damage: running state lives on the player (section 9), and `PlayerActions.charge` changes damage only.

### G4. Mining, on the server (`ServerPlayerGameMode.handleBlockBreakAction`, `tick`, `incrementDestroyProgress`)

- `handleBlockBreakAction` posts `PlayerInteractEvent.LeftClickBlock` first, for every action (`START`, `STOP`, `ABORT`: `LeftClickBlock.Action.convert`); **a cancelled one returns before anything else,** sending nothing back. Cancelling an `ABORT` leaves `isDestroyingBlock` set, so other players keep seeing the crack.
- Then: reach (`player.canInteractWithBlock(pos, 1.0)`), height, `level.mayInteract` (spawn protection and the world border: `ServerLevel.mayInteract`), creative (destroy at once), `player.blockActionRestricted` (adventure mode).
- **The server does not sum progress:** `incrementDestroyProgress` computes `getDestroyProgress × (ticks since start + 1)` with the speed of *now*. It accepts the client's `STOP_DESTROY_BLOCK` at 0.7 of that figure; below it, it keeps a delayed destroy and breaks the block on its own tick at 1. A speed that rises while mining is accepted early; one that falls breaks a little late. A boost only the client knows, above about 1/0.7 times, makes blocks flicker back.

### G5. Break speed (`Player.getDigSpeed`, `BlockBehaviour.getDestroyProgress`, `EventHooks.getBreakSpeed`, `Attributes`)

- `getDestroyProgress = getDigSpeed / hardness / (30 if harvestable else 100)`, with `0` for hardness `-1`.
- `getDigSpeed`: the tool's speed, plus `MINING_EFFICIENCY` if above 1, times haste and fatigue, **times the attribute `BLOCK_BREAK_SPEED`** (`player.block_break_speed`, default 1, range 0 to 1024, `setSyncable(true)`), times `SUBMERGED_MINING_SPEED` under water, divided by 5 off the ground, and **last, NeoForge's `PlayerEvent.BreakSpeed`** (`EventHooks.getBreakSpeed`), which may set a new speed or be cancelled (speed -1). Both sides call it.
- **A speed of 0 is not a clean way to stop mining:** a block of hardness 0 then gives `0 / 0`, which never reaches 1 but poisons the client's summed progress.

### G6. Breaking as a player (`ServerPlayerGameMode.destroyBlock`, `removeBlock`; `CommonHooks.fireBlockBreak`; `Block.playerWillDestroy`; `BlockDropsEvent`)

`destroyBlock(pos)` is the whole of an ordinary player's break, in order:

1. `CommonHooks.fireBlockBreak` posts `BlockEvent.BreakEvent`, already cancelled when the main-hand item cannot attack the block (`Item.canAttackBlock`), the game mode restricts it, or it is a game master block; if cancelled it sends the block back and `destroyBlock` returns false. Protection mods cancel here.
2. A game master block or a restricted game mode returns false.
3. `block.playerWillDestroy` (break particles and sound as level event 2001, piglin anger, the `BLOCK_DESTROY` game event).
4. Creative: the block is removed with no drops.
5. Otherwise: **the main-hand stack** is read, a copy kept; `canHarvestBlock` decides drops; `itemstack.mineBlock` (the tool's own wear); `removeBlock`; if harvestable, `block.playerDestroy` with the copy, whose drops go through `BlockDropsEvent` (`CommonHooks.handleBlockDrops`, with the tool, before the items enter the world); `PlayerDestroyItemEvent` if the tool broke.

**Not checked inside `destroyBlock`:** reach, spawn protection and the world border, a hardness of -1, the right tool (it only decides drops), and air: on an air block it still answers true. **The break effect skips the breaker:** `Block.spawnDestroyParticles` calls `level.levelEvent(player, 2001, ...)`, and `ServerLevel.levelEvent` broadcasts to every player but that one (`PlayerList.broadcast`). A break the server starts on its own must send level event 2001 to the acting player too.

### G7. A tool's cost (`ItemStack.hurtAndBreak`, `Item.mineBlock`, `ShearsItem.mineBlock`)

- `hurtAndBreak(amount, level, entity, onBreak)` does nothing unless `isDamageableItem()`; passes the amount through NeoForge's `IItemExtension.damageItem`; for an entity that `hasInfiniteMaterials()` (creative) does nothing more; otherwise passes it through `EnchantmentHelper.processDurabilityChange` (Unbreaking can lower it to 0 by chance), sets the damage, and at the maximum shrinks the stack and calls `onBreak`.
- So "the knack does not act when the cost would take the last of the durability" can be decided before the call: the tool is safe when `amount < getMaxDamage() - getDamageValue()`, since enchantments only lower the amount.
- **The game's own wear for a break** is `Item.mineBlock`: the stack's `DataComponents.TOOL` component's `damagePerBlock()`, only when the block's destroy speed is not 0. It runs inside `destroyBlock`, after `BreakEvent` (G6), so a cost taken in a `BreakEvent` listener comes *before* that wear. An item may override it: `ShearsItem.mineBlock` takes 1 from any block not in `BlockTags.FIRE`, hardness 0 included (the only vanilla override); a mod's tool may take anything.

### G8. "Can this stack dig as a pickaxe?", and "is it the right tool for this block?" (`IItemStackExtension.canPerformAction`, `ItemAbilities`, `ItemStack.isCorrectToolForDrops`, `Player.hasCorrectToolForDrops`)

- `ItemStack.canPerformAction(ItemAbility)` asks `Item.canPerformAction(stack, ability)` (default false). `PickaxeItem.canPerformAction` answers `ItemAbilities.DEFAULT_PICKAXE_ACTIONS.contains(ability)`, which is `PICKAXE_DIG` (`ItemAbility.get("pickaxe_dig")`). Abilities are made when first named by `ItemAbility.get`, and `ItemAbility.getActions()` holds those made so far.
- `ItemStack.isCorrectToolForDrops(state)` asks the item (for a tool, its `Tool` component's `isCorrectForDrops`), so it is false for dirt under a pickaxe. `Player.hasCorrectToolForDrops(state, level, pos)` is `!state.requiresCorrectToolForDrops() || ...` through `EventHooks.doPlayerHarvestCheck`, so it is true for dirt, gravel, glass and torches with any tool: not "the right tool".
- Both read only the stack and the block, so they answer the same on a client.

### G9. A HUD layer (`RegisterGuiLayersEvent`, `VanillaGuiLayers`)

- On the mod bus, `RegisterGuiLayersEvent` takes `registerAbove(other, id, layer)` and siblings. A layer is vanilla's `LayeredDraw.Layer` (`render(GuiGraphics, DeltaTracker)`). The crosshair is `VanillaGuiLayers.CROSSHAIR`.

### G10. Drawing on a block in the world (`RenderLevelStageEvent`, `LevelRenderer.renderLevel`; Sodium, Iris, Highlight)

- `RenderLevelStageEvent` fires at stages (`AFTER_SKY` through `AFTER_LEVEL`) with the pose stack, the matrices, the camera, the partial tick and the frustum.
- `AFTER_PARTICLES` is dispatched by `LevelRenderer.renderLevel` itself on both of its paths (with and without the transparency chain); the block-layer stages are dispatched where chunk layers are drawn.
- **Sodium 0.8.14** replaces chunk drawing and calls `dispatchRenderStage` from its own `NeoForgeLevelRenderHooks` (found by `jar.js grep`, not read further), so the block-layer stages are Sodium's while `AFTER_PARTICLES` is still vanilla's.
- **Iris 1.8.14** names `RenderLevelStageEvent` in `MixinShadowRenderer` only; what a shader pack does to translucent quads drawn at `AFTER_PARTICLES` cannot be read from the classes.
- (Added 2026-12-09, Heddle 0.7.1, read from NeoForge 21.1.265's client jar with `javap` and from the Sodium and Iris clones in `reference/source/`.) **`AFTER_ENTITIES` and `AFTER_BLOCK_ENTITIES` are also dispatched by `renderLevel` itself,** once, before the branch on the transparency chain, with the main target bound, the same pose stack and the same model-view matrix as `AFTER_PARTICLES`; the breaking overlay and the hit outline follow `AFTER_BLOCK_ENTITIES`, and the translucent layer comes after them on both paths. The translucent layer writes depth (no write mask in `RenderType.translucentState`), the likely reason a cue at `AFTER_PARTICLES` under water was not seen from above it; with Fabulous's chain the water is drawn into its own target. Sodium's `LevelRendererMixin` overwrites `renderSectionLayer` (drawing through the vanilla render type's own state, then firing the layer stage) and injects its block entities before `globalBlockEntities`; it cancels neither stage. **Iris buffers the shared source** (found by 0.7.1's review): from `renderLevel`'s head to its end, Iris's `MixinRenderBuffers` makes `renderBuffers().bufferSource()` return its `FullyBufferedMultiBufferSource`, whose `endBatch(RenderType)` does nothing, so quads written there wait for Iris's next full flush (Iris's own at the `translucent` mark, the first on either graphics path, which with a pack's `separateEntityDraws` draws only the opaque types there and the rest after the translucent layer; corrected 2026-12-10, Heddle 0.7.2: 0.7.1's line also named vanilla's full `endBatch()` as coming just before the translucent layer, which holds only on Fabulous's path). Where that put 0.7.0's quads, written after the frame's last flush, was not worked out, so the cause above stays the likely one. Entities and block entities wait in that buffer too (the second review of 0.7.1), so a buffer source of Heddle's own (`MultiBufferSource.immediate`, drawn when the handler ends its batch; Iris only adjusts a plain source's vertex format while a level renders) draws a cue before the water but also before them, and they cover it in their cube; the shared source draws it in Iris's flush, after them and before the water. Neither could be chosen from the classes, so 0.7.1 keeps both behind a temporary client switch, `/heddlecue draw own|shared` (default `own`), for the author to compare in one launch; the path not chosen goes with the switch (the plan session's ruling, 2026-12-09). (Corrected 2026-12-10, Heddle 0.7.2. "They cover it in their cube" was wrong both ways: the cue writes no depth, so on the own path anything held back covers it wherever it shows through the cue, from behind the cued block too; and things meshed as block models, such as Amendments' pixel-consistent signs in this pack, are terrain and lie under the cue on both paths (the sign report, read from the installed jars, 2026-12-09). The author compared the paths with shaders off and chose: `shared` the default, `own` kept as the client setting `cue_draw`, the switch gone (2026-12-10, "Yes, with fallback"); [client.md](client.md) has the table of what ends over and under the cue on each path.) Iris shades a `POSITION_COLOR` quad with the pack's `gbuffers_basic` at either stage (its phase is `NONE` there); with a shader pack on, a quad drawn at `AFTER_BLOCK_ENTITIES` is drawn before the pack's translucent pass, and how a pack treats it there cannot be read from the classes.
- **Highlight 3.0.0** replaces the selection outline's shape for some blocks from `resourcefullib/highlights/*.json`; it draws the outline, not a fill.

### G11. Data kept on a player, and the game's time (`AttachmentType`, `AttachmentHolder`, `AttachmentSync`, `PlayerList`, `ServerPlayer.changeDimension`, `MinecraftServer.synchronizeTime`)

- `AttachmentType.builder(...)` with `serialize(codec)` (saved), `copyOnDeath()` (`AttachmentInternals.onPlayerClone` copies every serializable attachment on a return from the End and only `copyOnDeath` ones after a death), and `sync(BiPredicate<IAttachmentHolder, ServerPlayer> sendToPlayer, StreamCodec)`. `setData`, `removeData`, and a `getData` that creates a default all send (`AttachmentHolder`); `syncData(type)` sends a value changed in place. On the client the sync handler's `read` is called with the new value before NeoForge stores it; there is no other listener.
- The whole set is sent on login (`PlayerList.placeNewPlayer`), after a respawn (`PlayerList.respawn`) and after a change of dimension (`ServerPlayer.changeDimension`). Travel keeps the same `ServerPlayer`; a respawn makes a new one.
- **The game's time:** every dimension's `getGameTime` is the overworld's (`DerivedLevelData.getGameTime` delegates), and the server sends it to the players in each dimension every 20 ticks (`MinecraftServer.tickChildren` calls `synchronizeTime`), as NeoForge's `ClientboundCustomSetTimePayload` to a NeoForge client, which NeoForge's `ClientPayloadHandler` applies; vanilla's `ClientboundSetTimePacket` (`ClientPacketListener.handleSetTime`) reaches a NeoForge client only from `PlayerList.sendLevelInfo`, on login, respawn and travel. The client counts on between sends.
- Heddle 0.6.0's own `SyncChannel` sends one whole value to every player; it has no channel to one player.
- **A crash skips logout:** `PlayerLoggedOutEvent` is posted from `PlayerList.remove`, which a crash never reaches, so data comes back from the last save.

### G12. Game modes, stand-in players and a reload (`ServerPlayer.setGameMode`, `CommonHooks.onChangeGameType`, `GameType.isSurvival`, `FakePlayer`, `PlayerList.reloadResources`)

- `ServerPlayer.setGameMode` asks `CommonHooks.onChangeGameType`, which posts `PlayerEvent.PlayerChangeGameModeEvent` (cancellable). `GameType.isSurvival()` is true for `SURVIVAL` and `ADVENTURE`, so "survival only" is tested as `== GameType.SURVIVAL`. A machine's stand-in player is a `FakePlayer`, a `ServerPlayer` with no connection. `OnDatapackSyncEvent` is posted by `PlayerList.placeNewPlayer` for the joining player and by `PlayerList.reloadResources` for everyone (its player null) after `/reload`.

## 3. Acting on the world as a player

**Why it is Heddle's:** every block a knack breaks and every harvest a stint makes must look to other mods like a player's own break, and the gameplan wants one place that does it. The point that asks "may this action touch this block?" arrives here, a phase before the rest of reservations.

### Types (`dev.acemagex.heddle.api`)

```java
/** The four kinds of touch reservations are asked by. 0.7 asks BREAK; the others are named now. Since 0.7.0. */
public enum TouchKind { BREAK, EXTRACT, INSERT, INTERACT }

/** Who acts: a player, or a block that has none (a hopper, a funnel, a machine). Since 0.7.0. */
public sealed interface TouchActor {
    record Player(ServerPlayer player) implements TouchActor { }
    record Block(ServerLevel level, BlockPos pos) implements TouchActor { }
    record None() implements TouchActor { }
}

/** Where the question comes from. 0.7.0 asks only SUITE; GAME is named now so phase 2b's reservations can ask the same
 *  guards from the game's own events (a player's ordinary break) without a signature change. Since 0.7.0. */
public enum TouchOrigin { SUITE, GAME }

/** One question to the touch point: who acts, where, how, who asks (a mod's cause: a knack's behaviour, a stint's
 *  harvest), and from where. A record, so later fields reach every guard. Since 0.7.0. */
public record TouchQuery(TouchActor actor, ServerLevel level, BlockPos pos, TouchKind kind, ResourceLocation asker,
                         TouchOrigin origin) {
    public Optional<ServerPlayer> player();      // the actor when it is a player
}

/** Implemented by mods: answers "may this action touch this block?". Registered in RegisterHeddleEvent. Server thread
 *  only. In 0.7.0 it is asked for the suite's own actions only (PlayerActions.breakBlock and explicit mayTouch calls),
 *  never for a player's ordinary mining. Must be cheap and must not act. A refusal's reason is shown to the player. */
@FunctionalInterface
public interface TouchGuard {
    Verdict mayTouch(TouchQuery query);
}

/** What a break asks for. Every check is on unless switched off. Immutable. Since 0.7.0. */
public final class BreakRequest {
    public static BreakRequest of(ResourceLocation cause);    // who breaks: also the TouchQuery's asker
    public BreakRequest anyTool();                             // do not refuse a block this is not the right tool for
    public BreakRequest anyDistance();                         // do not refuse a block out of the player's reach
    public BreakRequest maxHardness(float hardness);           // refuse a block harder than this (a strike's limit)
    public BreakRequest collectDrops();                        // hand the drops to the caller instead of the world
    public ResourceLocation cause();
    public boolean correctToolOnly();                          // default true
    public boolean reachChecked();                             // default true
    public OptionalDouble hardnessLimit();                     // default none
    public boolean dropsCollected();                           // default false
}

/** The answer to a break. Since 0.7.0. */
public sealed interface BreakResult {
    record Broken(BlockState was, List<ItemStack> drops, int experience) implements BreakResult { }
    record Refused(Component reason) implements BreakResult { }
}

/** The answer to a cost. Since 0.7.0. */
public sealed interface Charge {
    record Taken(int amount) implements Charge { }
    /** Not taken because it would break the tool. wear: the points counted for the game's own wear of a coming break. */
    record WouldBreak(int amount, int wear, int remaining) implements Charge { }
    /** The stack takes no damage (unbreakable, not damageable, or a creative player): a cost of zero. */
    record Free() implements Charge { }
}

/** Implemented by Heddle only. Reached through HeddleApi.actions(). Server thread only. Since 0.7.0. */
public interface PlayerActions {
    /** The one asking point, for a suite action: the game's own checks for the kind (the level loaded; for BREAK the
     *  world border and spawn protection by ServerLevel.mayInteract and, for a player, Player.blockActionRestricted),
     *  then every TouchGuard in registration order (origin SUITE); the first refusal wins. */
    Verdict mayTouch(TouchActor actor, ServerLevel level, BlockPos pos, TouchKind kind, ResourceLocation asker);

    /** Breaks a block as the player, with the tool in the main hand. In order: air, an unbreakable block (hardness -1)
     *  and one above the request's hardness limit are refused; reach (ServerPlayer.canInteractWithBlock(pos, 1.0)) unless
     *  anyDistance; the right tool (ItemStack.isCorrectToolForDrops, G8) unless anyTool; mayTouch(BREAK, the cause); then
     *  the game's ServerPlayerGameMode.destroyBlock (G6). Sends the break's level event 2001 to the player too (G6). */
    BreakResult breakBlock(ServerPlayer player, BlockPos pos, BreakRequest request);

    /** Takes a cost from the stack in the hand through ItemStack.hurtAndBreak (G7), changing nothing but its damage.
     *  Never breaks it: nothing is taken and WouldBreak comes back unless amount + wear is below
     *  getMaxDamage() - getDamageValue(), where wear is what the game's mineBlock will take for breaking the block at
     *  breakingNext (by the default Item.mineBlock: the Tool component's damagePerBlock, 0 for a block of destroy speed 0
     *  or no Tool component; for an item whose class overrides mineBlock, found by reflection once per class,
     *  max(1, damagePerBlock), ShearsItem's own figure), and 0 when breakingNext is null. simulate: answer only. */
    Charge charge(ServerPlayer player, InteractionHand hand, int amount, @Nullable BlockPos breakingNext, boolean simulate);
}
```

`HeddleApi` gains `actions()`; `RegisterHeddleEvent` gains `touchGuard(ResourceLocation id, TouchGuard guard)` (a second guard under one ID is refused).

### How it runs

- All on the server thread. Nothing is sent or saved beyond what the game's own break sends and the effect Heddle adds for the breaker.
- **The tool is the main hand's stack** in 0.7.0, because `destroyBlock`, `fireBlockBreak` and `mineBlock` all read `getMainHandItem` (G6). A detached tool (phase 5) is a later overload.
- **Collecting drops:** while a collecting break runs, Heddle's listener on `BlockDropsEvent` (lowest priority) for that position and breaker takes the item entities' stacks into the result and empties the list; the experience likewise.
- **"A knack never breaks its own tool"** is `charge(..., breakingNext: the block, simulate: true)` before a strike's break, which counts the game's own wear, and `charge(..., null, false)` after it. A cost taken in a `BreakEvent` listener comes before the game's wear (G7), so it passes the block as `breakingNext` and listens at `EventPriority.LOWEST` without cancelled events (example 1). A mod item whose `damageItem` raises the amount, or whose own `mineBlock` takes more than Heddle counts for an override, can still break: the author's rule holds exactly for items with the default wear and for shears, and the Javadoc and the mod author's page say so.
- **Guards see suite actions only** in 0.7.0 (the plan's ruling): a player mining a block by hand never asks them. Phase 2b's reservations ask the same guards from the game's own events with `TouchOrigin.GAME`, which every guard already receives.

**Breaks:** none (new types; `HeddleApi.Services` and `RegisterHeddleEvent.Registrar` are Heddle's own and gain abstract methods).

## 4. A tool's rules, asked of the stack

**Why:** the gameplan's "never an item tag", and it must answer on a client, since the client decides activation and draws the cue (the Knack contract, "Tool types").

```java
/** Implemented by Heddle only. Reached through HeddleApi.tools(). Either side. Since 0.7.0. */
public interface ToolRules {
    /** Whether the stack can perform the ability (ItemStack.canPerformAction). False for an empty stack. */
    boolean can(ItemStack stack, ItemAbility ability);
    /** Whether the stack is the right tool for the block (ItemStack.isCorrectToolForDrops, G8): false for dirt under a
     *  pickaxe, unlike the player's harvest test. */
    boolean correctFor(ItemStack stack, BlockState state);
    /** The ability by its name ("pickaxe_dig"), if a mod has made it. */
    Optional<ItemAbility> ability(String name);
}
```

And a condition type for data, registered by Heddle:

```json
{ "type": "heddle:tool_can", "ability": "pickaxe_dig" }
```

- It tests the context's item stack (or its subject's); with no stack it answers no with a reason.
- **It answers on a client** (`answersOnClient` true: it reads only the stack).
- `ability` is a string because NeoForge makes an ability from any name. Heddle keeps the name and looks it up in `ItemAbility.getActions()` each time the condition is tested, since a mod may make its ability late (G8). While no mod has made it, the condition answers no with the reason "no tool can do <name>" and logs once per rule, instead of minting an ability nobody performs.
- Knack's tool type names its stacks with this condition, and its strike breaks only what `correctFor` allows (the Knack contract: "pickaxes only, on anything a pickaxe mines"; dirt under a pickaxe mines as it always does).

## 5. One arbiter of what a player is doing

**Why:** Heddle's contract: "A running knack, a stint, a detached tool: which exclude each other and which pause; what ends on logout, death, travel; a lock that times out when its holder is idle or far away."

### What the arbiter owns, and what stays with the owning mod

| The arbiter (Heddle) owns | The owning mod keeps |
|---|---|
| Which activities a player is running: kind, key, paused or not, when begun, when it ends, an anchor, the timed input it holds | Everything the activity means: a knack's charge, its cooldowns; a stint's record, its scores, its target's lock |
| Conflicts: what each kind claims, who outranks whom, refusal, pause and resume | The decision to begin and to end early, and what to do when told |
| What death, logout, a change of dimension, leaving survival, a reload and the end time do to each kind | Saving its own state (its own `PlayerData`, or Stint's chunk attachment) |
| A session's time-outs: idle for too long, too far from its anchor | Saying it is still active (`touch()`) |
| Real players only: never an activity for a machine's stand-in player | Whether its own feature runs at all (Knack: survival only) |
| The player's own clock, saved and sent to that player | Writing its times on that clock |

**The player's own clock** makes the author's "they count down only while the player is in the world" free: Knack writes "this cooldown ends at clock 13,100" and nothing writes the player's data every tick. It is stored as an **offset over the game's time**: `clock = offset + overworld game time`. Whenever the player's data is saved (an autosave, logout, the server stopping) the attachment's serializer writes the clock's value at that moment; at login Heddle sets `offset = saved − game time`, so after a crash the clock resumes from the last autosave rather than the last logout, so the clock stands still while the player is away and runs with the game while they are there; travel and death keep it. The offset is sent on login, respawn and travel only (G11); the client reads `offset + ClientLevel.getGameTime()`, which the game corrects every second (G11). **The client's clock is for display only** (a HUD timer); nothing that both sides must agree on, such as break speed, may be computed from it on the client.

### Types (`dev.acemagex.heddle.api`)

```java
/** Names of what an activity may claim. Two running activities that claim the same name conflict. Since 0.7.0. */
public final class Claims {
    /** The attack button on the blocks the claimant applies to: ordinary mining there is the claimant's. */
    public static final ResourceLocation ATTACK = ResourceLocation.fromNamespaceAndPath("heddle", "attack");
    /** The player's one beat: two beats at once cannot be played. */
    public static final ResourceLocation BEAT = ResourceLocation.fromNamespaceAndPath("heddle", "beat");
    private Claims() { }
}

/** What happens to a running activity at a moment in the player's life. */
public enum Keep { END, KEEP }

/** What an outranked activity does. */
public enum WhenOutranked { PAUSE, END }

/** Why an activity ended: a fixed list. OWNER is the owner's own end (Knack: activated again); EXPIRED its end time
 *  (Knack: ran out). Since 0.7.0. */
public enum EndReason { OWNER, EXPIRED, OUTRANKED, DEATH, LOGOUT, CHANGE_DIMENSION, GAME_MODE, RELOAD, IDLE, TOO_FAR, KIND_GONE }

/** A place an activity is about: a session's target. */
public record ActivityAnchor(ResourceKey<Level> dimension, BlockPos pos) { }

/** A kind's rules, fixed at registration. Made with builder(); immutable. Since 0.7.0. */
public final class ActivityRules {
    public static Builder builder();
    public int priority();                       // higher outranks lower on a shared claim; default 0 (bands below)
    public Set<ResourceLocation> claims();        // default none
    public WhenOutranked whenOutranked();         // default PAUSE
    public Keep onDeath();                        // default END
    public Keep onLogout();                       // default END
    public Keep onChangeDimension();              // default END
    public Keep onReload();                       // default KEEP
    public boolean survivalOnly();                // refused unless the mode is exactly GameType.SURVIVAL (G12), ended on leaving it
    public OptionalInt idleTicks();               // end when not touched for this many ticks of the player's clock
    public OptionalDouble maxDistance();          // end when farther than this from the anchor (or in another dimension)
    public boolean oneAtATime();                  // one activity of this kind per player, whatever its key
    public static final class Builder { /* one setter per field (a flag's setter takes no argument), then build() */ }
}

/** How an activity is begun. Immutable. Since 0.7.0. */
public record BeginRequest(ResourceLocation kind, String key, Optional<ActivityAnchor> anchor, OptionalLong endsAt) {
    public static BeginRequest of(ResourceLocation kind, String key);
    public BeginRequest anchor(ActivityAnchor anchor);
    public BeginRequest endsAt(long clockTime);   // ends by itself, EXPIRED, when the player's clock reaches it
}

/** One thing the arbiter tells an owner. A record, so later fields reach every listener. */
public record ActivityChange(ServerPlayer player, Activity activity, Optional<Activity> by, Optional<EndReason> reason) { }

/** Implemented by mods: told what the arbiter did. Server thread. Empty defaults. Since 0.7.0. */
public interface ActivityListener {
    default void paused(ActivityChange change) { }
    default void resumed(ActivityChange change) { }
    default void ended(ActivityChange change) { }
    /** At login, for each activity of this kind kept through logout, before the player's first tick. */
    default void restored(ActivityChange change) { }
}

/** A running activity. Heddle implements it; a handle stays valid until ended. Since 0.7.0. */
public interface Activity {
    ResourceLocation kind();
    String key();
    boolean paused();
    long begunAt();                               // on the player's clock
    OptionalLong endsAt();
    Optional<ActivityAnchor> anchor();
    boolean running();
    void touch();                                 // "still active": resets the idle time-out
    void end();                                   // by the owner: EndReason.OWNER
}

/** What a client sees of the running set (from the synced attachment), and what a command lists. */
public record ActivityView(ResourceLocation kind, String key, boolean paused, long begunAt, OptionalLong endsAt,
                           Optional<ActivityAnchor> anchor) { }

/** The answer to begin. */
public sealed interface Begun {
    record Started(Activity activity, List<Activity> paused, List<Activity> ended) implements Begun { }
    record AlreadyRunning(Activity activity) implements Begun { }
    record Refused(Component reason, Optional<ActivityView> by) implements Begun { }
}

/** Implemented by Heddle only. Reached through HeddleApi.activities(). Since 0.7.0. */
public interface Activities {
    /** Server: begins an activity. Always refused for a FakePlayer, and for a survivalOnly kind outside survival. */
    Begun begin(ServerPlayer player, BeginRequest request);
    Optional<Activity> get(ServerPlayer player, ResourceLocation kind, String key);
    /** Either side: the running set, from the server's state or the client's synced copy. */
    List<ActivityView> list(Player player);
    /** Either side: the player's own clock (on a client, for display only). */
    long clock(Player player);
}
```

`RegisterHeddleEvent` gains `activityKind(ResourceLocation id, ActivityRules rules, ActivityListener listener)`, at startup only.

**Priority bands, a rule every suite mod follows:** 0 to 9 for activities that claim nothing; 10 to 19 for a knack's mode (Knack's strike mode is 10); 20 to 29 for a stint's session (20). A mod outside these bands says why on its page.

### Conflicts

1. A `FakePlayer`, an unregistered kind, or a `survivalOnly` kind outside survival: refused. The same kind and key running: `AlreadyRunning`. A `oneAtATime` kind with another key running: refused.
2. Every running activity that shares a claim with the newcomer is compared by priority. **Higher wins:** each lower one is paused or ended by its own `whenOutranked`, its listener told. **Equal or lower:** the newcomer is refused, naming what holds the claim. With no shared claim, any number run together.
3. When an activity ends, paused ones resume, highest priority first and then in the order paused: each only when nothing running shares a claim with it and no paused one before it in that order, still paused, shares a claim with it (a paused higher activity holds its claims, as at begin, rule 2 of this list being checked against paused activities too). A resumed activity counts as touched then.
4. A paused activity stays in the set and is saved; it does not count against the time-outs, and its end time still comes (a burst paused by a stint still runs out).

### Life events and time

- **The end time:** each server tick, an activity whose `endsAt` the player's clock has reached ends with `EXPIRED`.
- **Death** (`LivingDeathEvent` on a `ServerPlayer`, at `EventPriority.LOWEST` and not for a cancelled event, since `ServerPlayer.die` returns when `CommonHooks.onLivingDeath` is cancelled): `onDeath(END)` kinds end with `DEATH`; the rest are copied (`copyOnDeath`).
- **Logout** (`PlayerLoggedOutEvent`): `END` kinds end with `LOGOUT`; `KEEP` ones stay saved and come back at login with `restored`. **After a crash** (G11) the saved set may hold `onLogout(END)` kinds: at login Heddle ends them with `LOGOUT` before anything else.
- **A change of dimension** (`PlayerChangedDimensionEvent`): `END` kinds end with `CHANGE_DIMENSION`; an anchored activity with a `maxDistance` in another dimension ends with `TOO_FAR` at the next check.
- **Leaving survival** (`PlayerChangeGameModeEvent`, not cancelled): `survivalOnly` kinds end with `GAME_MODE`.
- **A reload** (`OnDatapackSyncEvent` with no player): `onReload(END)` kinds end with `RELOAD`.
- **Time-outs,** once a second: `IDLE` and `TOO_FAR`; paused activities skipped.
- **A kind no longer registered** at login: dropped with one log line (`KIND_GONE`).

### The author's calls, against this design

| The call (the Knack contract, "Running state and what a player is doing") | Where it lands |
|---|---|
| A running knack belongs to the player and keeps running when its tool leaves the hand | The activity is on the player, keyed by the knack's ID; Heddle never looks at the hand |
| Cooldown and remaining duration kept on the player, by knack, saved; shared by a second tool | Knack's `PlayerData` (cooldowns, `copyOnDeath`) and the burst's `endsAt`, times on the player's clock |
| They count down only while the player is in the world; sent as times to count from | The clock stands still at logout; the client counts from the times it holds |
| "A knack only affects the tool that carries it" | Knack's own check where it acts; not the arbiter's |
| More than one may run at once | Running knacks claim nothing |
| "Death ends a running knack with cooldowns kept"; logout and travel keep it | Knack's kinds: `onDeath(END)`, `onLogout(KEEP)`, `onChangeDimension(KEEP)` |
| A reload ends running knacks with cooldowns kept | `onReload(END)` |
| Survival only; never a machine's stand-in player | `survivalOnly()`; no activity ever for a `FakePlayer` |
| A knack ends for a stated reason from a fixed list (activated again, ran out, death, reload) | `OWNER`, `EXPIRED`, `DEATH`, `RELOAD`; the arbiter adds `GAME_MODE` (survival only) and, in 2b, `OUTRANKED` (choice 24) |
| "A grace window feels appropriate" (the ramp) | Knack's: the ramp is not an activity |

### Saved and sent

- `heddle:activities`, a `PlayerData` (section 9), format 1: `{ "entries": [ { "kind": "<id>", "key": "<text>", "paused": <bool>, "begun": <long>, "ends": <long>, "anchor": { "dimension": "<id>", "pos": [x, y, z] }, "timed": { "kind": "<id>", "period": <double>, "window": <double>, "beats_left": <int, absent for an input with no count>, "suppress": <bool>, "data": <tag> } } ] }`, `ends`, `anchor` and `timed` optional; `copyOnDeath`. Replaced whole on every change.
- `heddle:player_clock`, a plain attachment (not a `PlayerData`, which would send on every write): `{ "format": 1, "saved": <long> }`, saved and `copyOnDeath`; `saved` is the clock's value at the moment of each save (its serializer computes it), and the offset is rebuilt from it at login; synced to the player only, by NeoForge on login, respawn and travel.
- Never sent to other players.

### What 2b adds, and why the door is open

- Stint's session is a kind `stint:session` with an anchor, `idleTicks`, `maxDistance`, `survivalOnly()`, ending on logout, death and travel, claiming `ATTACK` and `BEAT` at priority 20. When it ends, Stint's listener releases its lock and fails the beats not played.
- The lock against a second player mining by hand needs guards asked from the game's own events (`TouchOrigin.GAME`), which phase 2b's reservations add; no signature here changes for it.
- **A stint's mark against a knack on one right-click** (both take the unused right-click: touching a vein, activating a knack) is phase 2b's question; the event's order (section 6) is where its answer goes.

## 6. The unused right-click

### Where it is detected: in Heddle (choice 1)

- Stint is likely to want it (an open step begins by touching the target), and two mods with mixins at the same `TAIL` would race.
- Its open points are rules every mod must share.
- The Knack contract says the server learns of activation "from Knack's own message", which "names the slot". Here the message is Heddle's, and what Knack's own message would carry rides in it as Knack's client note (the knack slot it would activate); the server's event is Knack's to act on.

### The rules for every suite mod

- **A mod that gives a right-click a meaning uses it up on the client too:** it answers the game's events or methods with a consuming result on both sides, so the client's loop ends consumed and Heddle never reports that click.
- **Mods that share the unused click** take it through `UnusedUseEvent`; the first that acts calls `setHandled()`, and a listener that finds it handled steps aside. Which goes first when two could act on one press (a stint's mark and a knack, phase 2b) is phase 2b's question (section 5); 0.7.0 fixes only the handled flag.

### The switches (open with the author: the Knack contract's open questions 1 and 2)

Server settings in Heddle's server config, sent to every client through a `SyncChannel` (the client decides), shared by every mod (added 2026-12-09, Heddle 0.7.1: the file is `config/heddle-server.toml`, since NeoForge 21.1 reads a server config from the instance's `config` folder and a world's `serverconfig` folder only overrides it with a copy; 0.7.0's other pages said `serverconfig/`, and the author found no file there):

- **`input.while_mining`** (default true, the contract's pick): the game ignores a right-click while a block is being broken (G1). When true, Heddle reports a fresh press made while mining as unused, so a burst can start mid-swing; when false, it is dropped as the game drops it. With it on, **neither an offhand torch nor the block being mined blocks activation** during a swing, since the game never tries them (A8).
- **`input.sneaking_at_usable`**: `allow` (the contract's pick (a): while sneaking with a tool the game does nothing with the click, so it is unused) or `never` ((b): no unused click is reported while sneaking). A third value is reserved for (c), a block tag: it is not built in 0.7.0 (the plan's ruling), and a config naming it is refused with a message.

### The flow

1. **Client** (a mixin on `Minecraft.startUseItem`, in the mixin config's `client` list): at `HEAD`, note the guards (G1). If `isDestroying()` and `input.while_mining` is on and the press is fresh (step 3), report it now (step 4) and stop. At `TAIL`, a press that passed the guards fell through with nothing done (a block's FAIL returned earlier; an entity's or an item's FAIL falls through, as the game does, G1).
2. If the player is sneaking with a hand that does not bypass sneaking (G2) and `input.sneaking_at_usable` is `never`, stop.
3. **A fresh press only:** Heddle sets a "fresh" flag when the use key goes down (the use key's own input event, `InputEvent.MouseButton.Pre` or `InputEvent.Key`, as the key's binding is a button or a key), and the first call of `startUseItem` after it takes the flag, whether that call was used, refused or unused. Only a call that took the flag can be reported. So a held button's 4-tick repeats are never reported, even after a first click that a lever or redstone ore took (sweeping from it to stone does not activate), and the second call in a mining press's first tick (G1) finds no flag.
4. Send `heddle:unused_use`: the hit (a block position and face, an entity ID, or a miss), the selected hotbar slot, whether it came while mining, and each registered mod's client note (`UnusedUseClientHandler`, at most 256 bytes each; as built the 256 is measured by `CompoundTag.sizeInBytes()`, an estimate of memory, not bytes, which B-129 found the hard way; 0.8.0 puts it in the api as `UnusedUseNotes`).
5. **Server:** refuse for a `FakePlayer`, a dead player, a spectator, an open menu, an item in use, a slot that no longer matches, or more than `input.unused_use_per_second` (default 10); a block out of reach (`canInteractWithBlock(pos, 1.0)`); then post `UnusedUseEvent` on `NeoForge.EVENT_BUS`.

```java
/** Posted on the server thread when a real player's fresh right-click found nothing to do (section 6). Not
 *  cancellable: a notice; the first listener that acts calls setHandled(). Since 0.7.0. */
public final class UnusedUseEvent extends PlayerEvent {
    public ServerPlayer getPlayer();
    public HitResult getHit();
    public ItemStack getMainHand();
    public ItemStack getOffhand();
    public boolean whileMining();
    public Optional<CompoundTag> note(ResourceLocation id);   // a mod's client note
    public boolean isHandled();
    public void setHandled();
}
```

- **What the server cannot check:** that the client's loop really found nothing (G2). A modified client can claim one; it gains an activation it could have had by looking away. Accepted for this pack.
- Knack's own checks (survival, the cooldown, the cost, the held stack) are Knack's, on its event.

## 7. Timed input

### What it is

A **timed input** is a beat with an owner (the activity that holds it), a start and an end, and a window around each beat. The client judges every fresh press of the attack button **at a block the owner says it applies to**: inside a window the beat has not spent is a **hit**, sent at once with its offset; outside is **mistimed** and spends the beat it was aimed at (the Knack contract: "A miss spends the beat it was aimed at"); anywhere else (open air, a block it does not apply to) is not a strike and spends nothing. The server keeps the result of every beat (hit and by how much, mistimed, not played) and hands them to the owner. While engaged, ordinary mining is suppressed on both sides, on the blocks it applies to only. It is Heddle's because Stint's first vein stint reuses the beat and the cue and counts its beats.

### Types (server, `dev.acemagex.heddle.api`)

```java
/** A beat: one every periodTicks, a window of windowTicks either side. Period at least 2; window below half the period. */
public record Beat(double periodTicks, double windowTicks) { }

/** How a timed input is begun. Immutable. Since 0.7.0. */
public final class TimedInputSpec {
    public static TimedInputSpec of(Beat beat);
    public TimedInputSpec beats(int count);                   // ends by itself after this many beats; default: until stopped
    public TimedInputSpec suppressMining();                   // ordinary mining stopped where it applies, while engaged
    public TimedInputSpec data(CompoundTag data);             // the owner's own small settings, sent to its client handler
}

/** One beat's result. offsetTicks: how far from the beat (negative: early); empty when not played. */
public record BeatResult(long beat, BeatResult.Kind kind, OptionalDouble offsetTicks) {
    public enum Kind { HIT, MISTIMED, NOT_PLAYED }
}

/** The records handed to a TimedInputHandler. */
public record TimedState(ServerPlayer player, TimedInput input) { }
public record TimedTarget(ServerPlayer player, TimedInput input, BlockPos pos, BlockState state, Direction face) { }
public record TimedHit(ServerPlayer player, TimedInput input, long beat, double offsetTicks, BlockPos pos, Direction face) { }
public record TimedResults(ServerPlayer player, TimedInput input, List<BeatResult> results) { }
public record TimedEnd(ServerPlayer player, TimedInput input, TimedEnd.Why why) {
    public enum Why { STOPPED, COUNTED_OUT, OWNER_ENDED, LOGOUT }
}

/** Implemented by mods, on the server. Registered in RegisterHeddleEvent. Since 0.7.0. */
public interface TimedInputHandler {
    /** Whether it acts now (Knack: the held stack carries this knack). Asked each tick and at each hit. */
    default boolean engaged(TimedState state) { return true; }
    /** Whether it applies to this block (Knack: what the strike may break; Stint: the target's members). */
    default boolean applies(TimedTarget target) { return true; }
    /** A hit, after Heddle's bound. The owner decides what it does. */
    void hit(TimedHit hit);
    /** Results, in beat order, batched by the server (at most 20 beats a call, and all that remain before ended). */
    default void results(TimedResults results) { }
    default void ended(TimedEnd end) { }
}

/** A running timed input. Heddle implements it. */
public interface TimedInput {
    ResourceLocation kind();
    Activity owner();
    TimedInputSpec spec();
    long startedAt();                             // on the player's clock
    boolean running();
    void stop();
}

/** Implemented by Heddle only. Reached through HeddleApi.timedInputs(). Server thread. Since 0.7.0. */
public interface TimedInputs {
    /** Starts a timed input owned by a running activity, which must claim Claims.BEAT (and Claims.ATTACK to suppress)
     *  and hold none already; refused otherwise. One unpaused timed input per player at a time follows from the claim
     *  (a paused one, held by an outranked activity, may wait beside it). */
    Optional<TimedInput> start(ServerPlayer player, ResourceLocation kind, Activity owner, TimedInputSpec spec);
    Optional<TimedInput> running(ServerPlayer player);       // the unpaused one
    List<TimedInput> all(ServerPlayer player);               // paused ones too, in the order begun
}
```

### Client half (`dev.acemagex.heddle.api.client`)

```java
/** The records handed to a TimedInputClientHandler. */
public record ClientTimedState(LocalPlayer player, ClientTimedInput input) { }
public record ClientTimedTarget(LocalPlayer player, ClientTimedInput input, BlockPos pos, BlockState state) { }
public record ClientBeat(LocalPlayer player, ClientTimedInput input, long beat) { }
public record ClientJudged(LocalPlayer player, ClientTimedInput input, BeatResult result, BlockHitResult target) { }

/** Implemented by mods, on the client. Registered under the same ID as the server half. Empty defaults. */
public interface TimedInputClientHandler {
    default boolean engaged(ClientTimedState state) { return true; }
    default boolean applies(ClientTimedTarget target) { return true; }
    default void started(ClientTimedState state) { }        // begun, or re-sent after a respawn, travel or login
    default void stopped(ClientTimedState state) { }        // ended for any reason
    default void paused(ClientTimedState state) { }
    default void resumed(ClientTimedState state) { }
    default void tick(ClientTimedState state) { }           // each client tick while running and not paused
    default void beat(ClientBeat beat) { }                  // each beat as it passes (the quiet beat sound)
    default void judged(ClientJudged judged) { }            // each judged press
}

/** What the client knows of its running timed input. Heddle implements it. */
public interface ClientTimedInput {
    ResourceLocation kind();
    String ownerKey();                            // the owning activity's key (Knack: the knack's ID)
    Beat beat();
    CompoundTag data();
    boolean paused();
    double phase(float partialTick);              // the beat number plus the fraction towards the next
}
```

`HeddleClientApi.timedInput()` answers the running `ClientTimedInput`, if any.

### How it runs

- **Begun on the server, sent at once:** `heddle:timed_start` (kind, a wire handle number, the first beat's number, owner key, period, window, beats left, the flags, the owner's data) and `heddle:timed_stop`; pause and resume follow the activity. The start is a time to count from: the client starts its beat when the message arrives.
- **Kept and re-sent with its owner:** the spec lives in the owner's entry of `heddle:activities` (section 5). When the activity comes back at login (`restored`), Heddle starts the timed input again with the beats it had left; after a respawn or travel, Heddle restarts the beat on both sides under the **same `TimedInput` handle**, so an owner that keys its records by it keeps track and `ended` is not called: the beats of the old run not yet resolved go to `results` as `NOT_PLAYED`; the new run starts with the beats it had left, fresh timing on the server (`startedAt()` on the kept handle becomes the new run's start, and a counted input ends at that start plus the beats left times the period, plus the window and the grace) and its beat numbers continuing from the old run's count (`timed_start` carries the first beat's number, so the client numbers from there and "above the last accepted one" still holds); its `timed_start` goes to the new client player under a **new wire handle number**, and any `timed_hit` or `timed_mistimed` still arriving under the old number is dropped, so a beat the restart resolved as `NOT_PLAYED` can never get a second result. On the client every cue is cleared on `ClientPlayerNetworkEvent.Clone` (a respawn or travel makes a new `LocalPlayer`) and on logout, and the handler's `started` comes again. The beat's phase starts afresh each time.
- **The beat lives on the client,** in the client's own time; the press time comes from the input event with part ticks (`InputEvent.MouseButton.Pre`, or `InputEvent.Key` for a keyboard binding, timed with `System.nanoTime()`), not from the tick at which `handleKeybinds` sees the click (G3), which would blur it by 50 ms against a window of ±100 ms.
- **Judging:** only a fresh press at a block for which `applies` holds, while `engaged`. The beat aimed at is `n = round(t / period)`; a hit when `|t − n·period| ≤ window` and beat `n` is not spent; every judged press spends beat `n`.
- **Sent:** a hit at once (`heddle:timed_hit`: handle, beat, offset, block, face); mistimed presses in batches (`heddle:timed_mistimed`: beat numbers and offsets, at most every 5 ticks), so each reaches the server well inside its beat's grace.
- **The server's bound, a bucket over real time:** each timed input holds up to `timed_input.burst` hits (default 3), refilled at one per `period × 50 ms × (1 − timed_input.slack)` of real time (`slack` default 0.5), so a lagging server still takes honest hits. A hit is accepted when the input runs, its activity is not paused, `engaged` and `applies` hold on the server, its beat number is above the last accepted one and not more than one beat ahead of the server's own count, and the bucket has a hit.
- **The server keeps the results:** beat `n`'s result is `HIT` only for a hit it accepted, `MISTIMED` from the client's batches (for a beat not hit), and `NOT_PLAYED` for every other beat once its window and a grace have passed on the server's count (`timed_input.result_grace_ticks`, default 20). They reach `results` in beat order. The client never writes the score.
- **The server ends a counted input** (`beats(n)`) itself, at `startedAt + n·period + window + grace` on the player's clock, with `n` the beats left when the run started (all of them, or after a restart those it had left), whether or not the client's last message came. On any end, every beat not yet resolved goes to `results` as `NOT_PLAYED` before `ended`.
- **At logout** a timed input ends with `LOGOUT` (nothing is sent); if its activity is kept, it comes back as above.
- **Suppressing ordinary mining:** while a timed input that suppresses is engaged, the client cancels `InputEvent.InteractionKeyMappingTriggered` for the attack key when the hit is a block for which `applies` holds, with `setSwingHand(false)`, so no `START_DESTROY_BLOCK` is sent and nothing is predicted (G3). **When it cancels while still destroying** (the mode switched on mid-swing, or the aim moving onto such a block), it first calls `MultiPlayerGameMode.stopDestroyBlock()`, which sends the `ABORT` and clears `isDestroying` (G3: otherwise the mine stays frozen and right-clicks are ignored). On the server, a guard cancels `PlayerInteractEvent.LeftClickBlock` for that player on the same test **for `Action.START` only**; `ABORT` and `STOP` always pass, so a mine is always closed and its crack cleared for other players (G4). Everything else mines as always: dirt under a pickaxe, every block when another tool is held, and entities. Rejected: a break speed of 0 or a cancelled `BreakSpeed` (G5), and `LeftClickBlock`'s `useItem` false on the client.
- **Holding another item** stops the suppression and the cue but not the beat (the author's "the beat keeps its time"); its beats count as `NOT_PLAYED`.

### Phase 2b: what is designed and what is not

- **Designed:** the same beat, window, judging, hit, results and cue for the first vein stint; `beats(n)` from the vein's size; server-kept results, so Stint scores the share hit and counts a beat not played as missed (`count_as_missed`).
- **Not designable yet:** how Stint turns results into a score, and whether a time-gated step's clock runs only while a player works it (the Stint contract's first open question). Results carry beat numbers and offsets, and Stint can use the player's clock or the world's time.

## 8. A piece on the HUD and a cue on a block face (client only)

Both live in `dev.acemagex.heddle.api.client` (the build's rule 4: `tools/suite.js` treats `api/client/` as part of the api, by its prefix, and as client code, by its `client` segment, so no rule changes). Heddle's client entry (`client/HeddleClient.init`, called by `Heddle`'s constructor only when `FMLEnvironment.dist == Dist.CLIENT`) installs them. The unused right-click's mixin (section 6) brings Heddle's first mixin config (`heddle.mixins.json`, its classes under `client`, in the config's `client` list, named in `neoforge.mods.toml`).

### Registration on the client

```java
/** Posted on the mod bus on the physical client only, once, during client setup. Since 0.7.0. */
public class RegisterHeddleClientEvent extends Event implements IModBusEvent {
    public void hudPiece(ResourceLocation id, HudPiece piece);
    public void timedInput(ResourceLocation id, TimedInputClientHandler handler);
    public void unusedUse(ResourceLocation id, UnusedUseClientHandler handler);
}

/** Implemented by mods, on the client: a small note sent with an unused right-click (section 6). */
public record UnusedUseClick(LocalPlayer player, HitResult hit) { }
@FunctionalInterface
public interface UnusedUseClientHandler {
    Optional<CompoundTag> note(UnusedUseClick click);
}

/** The client services. Reached only from client code. Since 0.7.0. */
public final class HeddleClientApi {
    public static BlockCues cues();
    public static Optional<ClientTimedInput> timedInput();
    public static PlayerDataClient playerData();
    public static ClientRuleWatches watches();     // section 9, built last
}
```

### The HUD piece

```java
public record HudQuery(LocalPlayer player) { }
public record HudFrame(LocalPlayer player, GuiGraphics graphics, DeltaTracker delta, int x, int y) { }

/** Implemented by mods: one small element near the crosshair. Since 0.7.0. */
public interface HudPiece {
    boolean visible(HudQuery query);              // asked every frame; must be cheap
    int width(HudQuery query);                    // GUI pixels, while visible
    int height(HudQuery query);
    void render(HudFrame frame);                  // top-left corner at frame.x(), frame.y()
}
```

- **Heddle owns one GUI layer**, `heddle:pieces`, registered above `VanillaGuiLayers.CROSSHAIR` (G9), laying the visible pieces out in a row below the crosshair, centred, in registration order, so Knack's meter and Stint's ring never overlap.
- Client settings (`heddle-client.toml`): the row's offset (default 12 GUI pixels; corrected 2026-12-09, Heddle 0.7.1: -12, the row above the crosshair, see A5), a scale, a switch to hide every piece (and since 0.7.2 the cue's draw path, `cue_draw`, section 8). The layer draws nothing while the GUI is hidden (`options.hideGui`) or the debug screen is open, as it checks itself (whether a mod layer hides with F1 on its own is not confirmed).

### The cue on a block face

```java
/** A colour that may change over time: ARGB at a frame. Implemented by mods (or Heddle's BeatCue). */
@FunctionalInterface
public interface CueColour {
    int argb(float partialTick);
}

/** Which faces a cue covers: any the caller names, or the one looked at. */
public sealed interface CueFaces {
    record Fixed(Set<Direction> faces) implements CueFaces { }
    record LookedAt() implements CueFaces { }
}

public record BlockCue(BlockPos pos, CueFaces faces, CueColour colour) { }

public interface CueHandle {                      // Heddle implements it
    void move(BlockPos pos, CueFaces faces);
    void remove();
    boolean shown();
}

public interface BlockCues {                      // Heddle implements it
    CueHandle show(BlockCue cue);                 // in the client's current level
}
```

- **Drawn at `RenderLevelStageEvent.Stage.AFTER_PARTICLES`** (G10). (Corrected 2026-12-09, Heddle 0.7.1: drawn at `AFTER_BLOCK_ENTITIES`, through Heddle's own buffer source or the game's shared one by a temporary switch, since Iris buffers the shared one and neither path could be chosen from the classes (G10's added line); since 0.7.2 the shared source by default, Heddle's own as the client setting `cue_draw`, the author's call of 2026-12-10). The author saw no cue on a block under water from above the water; the likely cause is that the translucent terrain layer is drawn before `AFTER_PARTICLES` and writes depth, vanilla's `RenderType.translucent()` naming no write mask, so the water's surface hid the cue. `AFTER_BLOCK_ENTITIES` comes before that layer, where vanilla draws its breaking overlay and outline, so water should now tint a cue, which the author's next look settles; G10's added line has what was read.) Each face is a quad lifted 0.002 of a block off the face, translucent, depth-tested and not written to depth, in a render type of Heddle's own. A cue belongs to the level it was shown in: every cue is cleared on `ClientPlayerNetworkEvent.Clone` (respawn, travel) and on logout, its handle then reading `shown()` false.
- The client setting `cue_opacity` (0 to 1, default 1) scales every cue's alpha.

### The beat cue, shared by the timed strike and the vein stint

```java
/** The author's Tempo striking cue (the Knack contract: "fades in from transparent to opaque blue, then turns gold during
 *  the window"; a miss "flash[es] the block red"). Colours from the owner's data. */
public record BeatCueColours(int fadeTo, int window, int miss, double missTicks) { }   // missTicks with fractions, as built

public final class BeatCue implements CueColour {
    public BeatCue(ClientTimedInput input, BeatCueColours colours);
    public BeatCue(DoubleUnaryOperator phase, Beat beat, BeatCueColours colours);   // any clock: partial tick -> beat count (built)
    public void miss();                           // the miss colour for missTicks
    @Override public int argb(float partialTick);
}
```

**What a person must check, early:** (corrected 2026-12-09, Heddle 0.7.1: `/heddlecue test` now draws on the face looked at, as the author expected, and `/heddlecue test all [<AARRGGBB>]` on every face) the client command `/heddlecue test [<AARRGGBB>]` shows a beat cue on every face of the looked-at block, with an 8-tick beat and the window gold, `/heddlecue miss` flashes it red and `/heddlecue clear` removes it (as built: a root of its own, since a client root `heddle` would meet the server's `/heddle`, as Qualia's `/qualialook` does). It is the first piece built (section 13).

## 9. State sent to one player, and rule watches

**Why:** the Knack contract's seventh row: running state "sent to that player only", and the author's call of 2026-12-04, "option 1 plus the service" (Heddle's contract places it with Knack). Heddle 0.6.0's `SyncChannel` sends a whole value to everyone (G11).

### State sent to one player: `PlayerData`

```java
/** A value kept on each player: saved with a format number and its migrations, optionally kept through death, sent to
 *  that player only, replaced whole. A mod builds one and registers it in its own DeferredRegister for
 *  NeoForgeRegistries.ATTACHMENT_TYPES, which also names it. Since 0.7.0. */
public final class PlayerData<T> {
    public static <T> Builder<T> builder(Codec<T> saved, StreamCodec<? super RegistryFriendlyByteBuf, T> sent, Supplier<T> empty);
    public static final class Builder<T> {
        public Builder<T> format(int format);                                   // default 1
        public Builder<T> migrate(int from, UnaryOperator<Dynamic<?>> toNext);  // reads format `from`, writes from + 1
        public Builder<T> keepOnDeath();
        public PlayerData<T> register(DeferredRegister<AttachmentType<?>> register, String name);
    }
    public ResourceLocation id();
    public T get(Player player);                            // either side: the client's copy on a client
    public void set(ServerPlayer player, T value);          // server: replace whole, send to the player
    public void update(ServerPlayer player, UnaryOperator<T> change);   // sent only if the value differs (equals)
}
```

- **Saved form:** `{ "format": <n>, "value": <the codec's form> }` as NBT. A value of a newer format is refused with a log line and starts empty; an older one is lifted step by step through the `migrate` functions over a `Dynamic` (format `from` to `from + 1`), then read; one with no path is refused the same way. It is saved again in the current format.
- **Sent:** through NeoForge's attachment sync to the player only, on every `set` and on login, respawn and travel (G11).
- **On the client:** `PlayerDataClient` (`api.client`): `onUpdate(PlayerData<T>, Consumer<T>)` and `onCleared(PlayerData<T>, Runnable)`. Heddle's common sync handler reaches them through a hook the client side installs, passing the new value it read (the handler runs before NeoForge stores the value, G11).
- **Times, not ticks:** a value that changes with time is written as times on the player's clock and counted from on the client.
- Heddle's `heddle:activities` is a `PlayerData`; Knack's running state and cooldowns are one.

### Rule watches: `RuleWatches` (built last, on the plan's word)

Kept in the sketch so its shape is agreed; **not built until the plan's session passes on the author's answer** to whether it waits for its first caller (Qualia's tooltip). `WatchTarget` cannot yet name a stack in a chest or in EMI; its first caller should design that.

| Needed (the 0.6 sketch, H9) | Here |
|---|---|
| A request that starts from the client | The client opens a watch naming a registered source and a target: itself, an inventory slot, a hand, a block |
| A first answer at once | The server answers in the same tick |
| "This changed, look again" | `RuleWatches.invalidate(player, source)` |
| A handle that ends a client's listener | `ClientWatch.close()` |
| Respawn and travel | Kept across travel; on respawn the client sends its open watches again |
| Answer types that do not shadow `Verdict` and `Number` | `WatchAnswer.Truth`, `WatchAnswer.Amount` |

```java
public sealed interface WatchTarget {
    record Self() implements WatchTarget { }
    record Slot(int inventorySlot) implements WatchTarget { }
    record Hand(InteractionHand hand) implements WatchTarget { }
    record Block(BlockPos pos) implements WatchTarget { }           // loaded, within 16 blocks
}
public sealed interface WatchAnswer {
    record Truth(boolean passed, Optional<Component> reason) implements WatchAnswer { }
    record Amount(double value) implements WatchAnswer { }
    record Unavailable(Component reason) implements WatchAnswer { }
}
public record WatchRequest(ServerPlayer player, WatchTarget target, RuleContext.Builder context) { }
/** Implemented by mods, on the server. Registered in RegisterHeddleEvent.watchSource. */
public interface WatchSource {
    Optional<WatchedRule> rule(WatchRequest request);
}
public sealed interface WatchedRule {
    record OfCondition(Condition condition, RuleContext context) implements WatchedRule { }
    record OfQuantity(Quantity quantity, RuleContext context) implements WatchedRule { }
}
public interface RuleWatches { void invalidate(ServerPlayer player, ResourceLocation source); }   // Heddle only
// api.client, Heddle only
public interface ClientRuleWatches { ClientWatch watch(ResourceLocation source, WatchTarget target); }
public interface ClientWatch { Optional<WatchAnswer> answer(); void onAnswer(Consumer<WatchAnswer> l); void close(); }
```

Running: answered on opening; evaluated every `watch.interval_ticks` (default 10) and on `invalidate`, sent only on change; at most `watch.max_per_player` (default 64); dropped on logout; one empty map read per tick with nothing watched. Payloads `heddle:watch_open`, `heddle:watch_answer`, `heddle:watch_close`.

**Breaks:** Heddle's payload version moves from "1" to "2" for the new payloads (`SyncService` registers "1" today): a 0.6 client cannot join a 0.7 server.

## 10. Worked examples, written as the real calls

All of this is Knack's (or Stint's) code, naming only `dev.acemagex.heddle.api`. Names such as `KnackState`, `inSurvival`, `carriesRamp` and `knack.cost()` are Knack's own and stand for what its segment 2 builds.

### Registration (Knack's mod constructor)

```java
public static final PlayerData<KnackState> STATE = PlayerData.builder(KnackState.CODEC, KnackState.STREAM_CODEC, KnackState::empty)
        .format(1).keepOnDeath()                                                    // cooldowns kept through death
        .register(ATTACHMENTS, "state");                                            // Knack's own DeferredRegister

modBus.addListener(RegisterHeddleEvent.class, e -> {
    e.activityKind(BURST, knackRules().build(), new ActivityListener() { });
    e.activityKind(STRIKE_MODE, knackRules().claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(10)
            .whenOutranked(WhenOutranked.PAUSE).oneAtATime().build(), new ActivityListener() { });
    e.timedInput(STRIKE_MODE, new StrikeHandler());
});
static ActivityRules.Builder knackRules() {
    return ActivityRules.builder().onLogout(Keep.KEEP).onChangeDimension(Keep.KEEP)   // the player's, so kept
            .onDeath(Keep.END).onReload(Keep.END).survivalOnly();                     // the author's calls; the check's
}
```

### Example 1: the ramp (speed that builds)

The ramp needs no activity and no break of Heddle's. Its speed must be the same number on both sides (G4), so the server decides it in steps and both sides read the stored step, never a clock estimate.

```java
// server: Knack follows mining from the game's own messages. LeftClickBlock fires on the server for START, STOP and
// ABORT (ServerPlayerGameMode.handleBlockBreakAction posts it first), so "mining" means the server's own mining ticks,
// between a START and its STOP or ABORT, and the charge builds while a block is being mined, not only when one breaks
// (deepslate with an iron pickaxe takes 21 ticks, longer than the 20-tick grace window). A block the client breaks at
// once sends a START and never a STOP or ABORT (MultiPlayerGameMode.startDestroyBlock breaks it without setting
// isDestroying, and stopDestroyBlock sends ABORT only while isDestroying), common under the ramp itself (netherrack with
// an iron pickaxe from a step of 2). So a break ends "mining" too, and every START, STOP, ABORT and break moves
// lastMined: held down, the next block's START comes on the next tick (survival sets no destroyDelay after an instant
// break: only creative and a timed block's end set it, MultiPlayerGameMode) or after the 6-tick pause, inside the grace
// window either way; let go, no START follows and the window lapses. The bookkeeping is server-only (Knack.MINING, a
// plain attachment that is neither synced nor saved): only the step, in Knack.STATE, reaches the client.
NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
    if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !inSurvival(p)) return;
    boolean mining = e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START;
    long now = HeddleApi.activities().clock(p);
    p.getData(Knack.MINING).mining(mining, now);              // on the player, never on the stack (G3); not sent
});
NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {   // an instant break: no STOP will come
    if (!(e.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
    long now = HeddleApi.activities().clock(p);
    p.getData(Knack.MINING).mining(false, now);
});

// server, each tick: while mining with a tool that carries the ramp the charge rises; the grace window runs from the
// last moment of mining; the multiplier is kept in steps (0.25), so it changes, and is sent, a few times a ramp
NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
    if (!(e.getEntity() instanceof ServerPlayer p)) return;
    long now = HeddleApi.activities().clock(p);
    double step = p.getData(Knack.MINING).rampTick(now, carriesRamp(p.getMainHandItem()));   // server-only bookkeeping
    Knack.STATE.update(p, s -> s.withStep(step));             // sent only when the step moves
});

// both sides: the speed reads the stored step
NeoForge.EVENT_BUS.addListener((PlayerEvent.BreakSpeed e) -> {
    Player p = e.getEntity();
    if (p instanceof FakePlayer || !inSurvival(p) || !carriesRamp(p.getMainHandItem())) return;
    e.setNewSpeed(e.getNewSpeed() * Knack.STATE.get(p).ramp().step());
});

// server only: the cost, per block broken above 2 times, never the last point; last, and never for a cancelled break
NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, e -> {
    if (!(e.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer || !inSurvival(p) || !carriesRamp(p.getMainHandItem())) return;
    if (Knack.STATE.get(p).ramp().step() <= 2.0) return;
    if (HeddleApi.actions().charge(p, InteractionHand.MAIN_HAND, 1, e.getPos(), false) instanceof Charge.WouldBreak) {
        Knack.STATE.update(p, KnackState::withRampReset);
        p.displayClientMessage(Component.translatable("knack.cost.would_break"), true);
    }
});
```

A step that rises reaches the client a moment after the server, so the server is briefly ahead and accepts early (G4); a step that falls drops on the server first, so for one network trip the client is the faster side and a block it finishes then is put back (corrected 2026-12-09 by the fit check of Knack's sketch, `reference/research/2026-12-09-knack-01-sketch-check.md`, finding 3: this line first said "the block breaks a little late, without flicker"); a fall is therefore applied on the server a margin after it is sent, or a step at a time. After the spike's A1 the step could instead be an attribute modifier on the player, with the same shape. All of this is Knack's segment 3.

### Example 2: the burst

```java
NeoForge.EVENT_BUS.addListener((UnusedUseEvent e) -> {
    if (e.isHandled()) return;
    ServerPlayer p = e.getPlayer();
    KnackOnStack k = activeKnack(e.getMainHand(), e.note(KNACK_NOTE));      // the slot Knack's client named
    if (k == null || !k.behaviour().equals(BURST_TYPE) || p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return;
    e.setHandled();
    long now = HeddleApi.activities().clock(p);
    if (Knack.STATE.get(p).coolingUntil(k.id()) > now) { showCooldown(p, k); return; }
    if (HeddleApi.actions().charge(p, InteractionHand.MAIN_HAND, k.cost(), null, true) instanceof Charge.WouldBreak) {
        p.displayClientMessage(Component.translatable("knack.cost.would_break"), true); return;
    }
    Begun b = HeddleApi.activities().begin(p, BeginRequest.of(BURST, k.id().toString()).endsAt(now + k.durationTicks()));
    if (b instanceof Begun.Started) {
        HeddleApi.actions().charge(p, InteractionHand.MAIN_HAND, k.cost(), null, false);
        Knack.STATE.update(p, s -> s.withCooldown(k.id(), now + k.durationTicks() + k.cooldownTicks()));
    } else if (b instanceof Begun.Refused r) p.displayClientMessage(r.reason(), true);
    // AlreadyRunning: a second press while it runs does nothing
});
```

The burst ends by itself (`EXPIRED`) when the clock reaches `endsAt`; no polling. Its speed is example 1's hook with a flat multiplier while a `BURST` activity runs for a knack the held stack carries. The HUD piece reads `endsAt` and the cooldown and counts down from them.

### Example 3: the timed strike, with its miss

```java
// The toggle, on the unused right-click
NeoForge.EVENT_BUS.addListener((UnusedUseEvent e) -> {
    if (e.isHandled()) return;
    KnackOnStack k = activeKnack(e.getMainHand(), e.note(KNACK_NOTE));
    if (k == null || !k.behaviour().equals(STRIKE_TYPE)) return;
    e.setHandled();
    ServerPlayer p = e.getPlayer();
    Optional<Activity> on = HeddleApi.activities().get(p, STRIKE_MODE, k.id().toString());
    if (on.isPresent()) { on.get().end(); return; }            // activated again: off (OWNER)
    if (HeddleApi.activities().begin(p, BeginRequest.of(STRIKE_MODE, k.id().toString())) instanceof Begun.Started st) {
        HeddleApi.timedInputs().start(p, STRIKE_MODE, st.activity(),
                TimedInputSpec.of(new Beat(k.periodTicks(), k.windowTicks())).suppressMining().data(k.clientData()));
    }   // Heddle keeps the spec with the activity, and starts it again after a logout, respawn or travel
});

// Server: the handler
final class StrikeHandler implements TimedInputHandler {
    @Override public boolean engaged(TimedState s) { return carries(s.player().getMainHandItem(), s.input().owner().key()); }
    @Override public boolean applies(TimedTarget t) {                       // the right tool, under the hardness limit
        KnackOnStack k = knackOn(t.player().getMainHandItem(), t.input().owner().key());
        return HeddleApi.tools().correctFor(t.player().getMainHandItem(), t.state()) && hardness(t) <= k.hardnessLimit();
    }
    @Override public void hit(TimedHit hit) {
        ServerPlayer p = hit.player();
        KnackOnStack k = knackOn(p.getMainHandItem(), hit.input().owner().key());
        if (HeddleApi.actions().charge(p, InteractionHand.MAIN_HAND, k.cost(), hit.pos(), true) instanceof Charge.WouldBreak) {
            p.displayClientMessage(Component.translatable("knack.cost.would_break"), true); return;
        }
        if (HeddleApi.actions().breakBlock(p, hit.pos(), BreakRequest.of(STRIKE_TYPE).maxHardness(k.hardnessLimit()))
                instanceof BreakResult.Broken) {
            HeddleApi.actions().charge(p, InteractionHand.MAIN_HAND, k.cost(), null, false);   // the wear was counted
        }
    }
}

// Client: the cue and the miss
final class StrikeClient implements TimedInputClientHandler {
    private CueHandle cue; private BeatCue colour;
    @Override public boolean engaged(ClientTimedState s) { return carries(s.player().getMainHandItem(), s.input().ownerKey()); }
    @Override public boolean applies(ClientTimedTarget t) { return strikeMayBreak(t.player(), t.state(), t.input()); }
    @Override public void beat(ClientBeat b) {
        if (engaged(new ClientTimedState(b.player(), b.input()))) b.player().playSound(beatSound(b.input().data()), 0.3F, 1.0F);
    }
    @Override public void judged(ClientJudged j) {
        if (j.result().kind() == BeatResult.Kind.MISTIMED && colour != null) colour.miss();   // the red flash; nothing else
    }
    @Override public void tick(ClientTimedState s) {          // the cue follows the looked-at block while it applies
        if (engaged(s) && Minecraft.getInstance().hitResult instanceof BlockHitResult b
                && applies(new ClientTimedTarget(s.player(), s.input(), b.getBlockPos(), s.player().level().getBlockState(b.getBlockPos())))) {
            if (cue == null || !cue.shown()) {
                colour = new BeatCue(s.input(), coloursFrom(s.input().data()));
                cue = HeddleClientApi.cues().show(new BlockCue(b.getBlockPos(), new CueFaces.LookedAt(), colour));
            } else cue.move(b.getBlockPos(), new CueFaces.LookedAt());
        } else hide();
    }
    @Override public void stopped(ClientTimedState s) { hide(); }
    @Override public void paused(ClientTimedState s) { hide(); }
    private void hide() { if (cue != null) { cue.remove(); cue = null; colour = null; } }
}
```

A miss costs nothing and spends only beat `n`; the server records it as `MISTIMED`, which Knack ignores; the mode stays on. A press at open air or at dirt is not judged: dirt mines as usual.

### Example 4: a knack's cost as durability, never breaking its own tool

Shown in examples 1 to 3: `charge(..., breakingNext, simulate true)` before acting, `charge(...)` after. `breakingNext` names the block a break is about to take, so Heddle counts the game's own wear for it (G7); `null` once the break has happened or when none follows. `Charge.Free` (an unbreakable tool, creative) lets the knack act at no cost.

### Example 5: the tool type "pickaxe"

```json
{ "format": 1, "stacks": { "type": "heddle:tool_can", "ability": "pickaxe_dig" }, "slots": [ { "id": "active", "kind": "active", "sources": ["conferred"] } ] }
```

The surrounding format is Knack's; the condition is Heddle's and answers on Knack's client. In Java: `HeddleApi.tools().can(stack, ItemAbilities.PICKAXE_DIG)`.

### Example 6 (phase 2b): the vein stint's beat, reusing the cue

```java
e.activityKind(SESSION, ActivityRules.builder()
        .claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(20).whenOutranked(WhenOutranked.END).oneAtATime()
        .idleTicks(200).maxDistance(8.0).survivalOnly()
        .onLogout(Keep.END).onDeath(Keep.END).onChangeDimension(Keep.END)
        .build(), new SessionListener());                    // ended: release the lock
e.timedInput(VEIN_BEAT, new VeinBeatHandler());

Begun b = HeddleApi.activities().begin(p, BeginRequest.of(SESSION, target.identity())
        .anchor(new ActivityAnchor(p.level().dimension(), target.anchor())));
if (b instanceof Begun.Started st) {                         // a running strike mode is paused (20 over 10)
    HeddleApi.timedInputs().start(p, VEIN_BEAT, st.activity(),
            TimedInputSpec.of(new Beat(10, 2)).beats(beatsFor(target.size())).suppressMining().data(cueData));
}

// server
@Override public boolean applies(TimedTarget t) { return target(t.input()).members().contains(t.pos()); }
@Override public void hit(TimedHit hit) { hit.input().owner().touch(); }
@Override public void results(TimedResults r) { record(r.input()).score(r.results()); }   // NOT_PLAYED counts as missed
@Override public void ended(TimedEnd end) { finishStep(end.player(), end.input()); }

// client: shown in started(), removed in stopped(); cleared by Heddle on respawn and travel
@Override public void started(ClientTimedState s) {
    for (BlockPos pos : exposedMembers(s.input())) cues.add(HeddleClientApi.cues().show(new BlockCue(pos, new CueFaces.Fixed(exposedFaces(pos)), shared(s))));
}
```

### Example 7 (phase 2b): the harvest, as the player

```java
List<ItemStack> yield = new ArrayList<>();
for (BlockPos pos : target.members()) {
    if (HeddleApi.actions().breakBlock(p, pos, BreakRequest.of(VEIN_HARVEST).anyDistance().collectDrops())
            instanceof BreakResult.Broken br) yield.addAll(br.drops());
}
// then the made notice with yield (Heddle's contract), and the stacks given to the player
```

Each member wears the tool by its own `mineBlock` and fires `BreakEvent`, so a protection mod that refuses one block refuses that block alone. Wear per block or once is Stint's design in 2b; a no-wear form would be additive.

### Example 8: a rule watch from a tooltip (Qualia, later; built last)

```java
e.watchSource(EFFECT_NUMBER, r -> r.target() instanceof WatchTarget.Slot s
        ? effectRule(r.player().getInventory().getItem(s.inventorySlot()))
              .map(q -> new WatchedRule.OfQuantity(q, r.context().item(r.player().getInventory().getItem(s.inventorySlot())).build()))
        : Optional.empty());

ClientWatch w = HeddleClientApi.watches().watch(EFFECT_NUMBER, new WatchTarget.Slot(slot));
w.answer().ifPresent(a -> { if (a instanceof WatchAnswer.Amount n) lines.add(bonusLine(n.value())); });
```

## 11. What scripts see

Following Heddle's existing plugin (`suite/heddle/docs/scripts.md`). A behaviour is Java only (scripts are "never drawing or timing"), so nothing here lets a script draw or time. Built after B-120 has merged (section 13).

| Service | From KubeJS in 0.7.0 | Why |
|---|---|---|
| `heddle:tool_can` | In any rule in data, and `Heddle.test(...)` | A condition like any other |
| `UnusedUseEvent` | `NativeEvents.onEvent('dev.acemagex.heddle.api.UnusedUseEvent', e => ...)`, read-only plus `setHandled()` | A pack's own right-click meaning needs no Java |
| `PlayerActions` | `Heddle.actions.mayTouch(player, pos, 'break', asker)`, `Heddle.actions.breakBlock(player, pos, cause, { anyTool, anyDistance, maxHardness })`, `Heddle.actions.charge(player, hand, amount, breakingNext, simulate)` | A pack script that breaks a block as a player does it the same way |
| `Activities` | Read only: `Heddle.activities.list(player)`, `Heddle.activities.clock(player)` | A kind is startup code with a listener |
| `PlayerData` | Read only, by ID: `Heddle.playerData(player, id)` as plain values | Defining one registers an attachment type |
| Timed input, HUD pieces, cues, client watches | Not reachable | Client code |
| `TouchGuard`, `WatchSource` | Not reachable in 0.7.0 | Asked often; a script that throws would block actions |

## 12. Tests

### Plain tests (no game; `src/test/java`)

- `ActivityRulesTest`; `ArbiterTest` (over Heddle's internal arbiter with a fake player key and clock: priority, pause and resume order, `oneAtATime`, time-outs skipping paused ones, `endsAt` ending with `EXPIRED` even while paused, each life event ending exactly its kinds, a crash's `onLogout(END)` entries ended at login).
- `ClockTest`: the offset over a fake game time; standing still across a logout; kept across death and travel; after a crash, resuming from the last autosave's value.
- `PlayerDataCodecTest`: round trip; a newer format refused; migrations from format 1 to 3 through two steps; a format with no path refused.
- `BeatTest`: judging (nearest beat, window edges inclusive, a spent beat refuses a second hit, a mistimed press spends it, a press where it does not apply spends nothing); `Beat` validation; offsets.
- `TimedServerTest`: the bucket over real time (three bunched hits after a stall, then refusal; refill at slack 0, 0.5, 1); beat numbers rise and are never more than one ahead of the server's count; results built by the server (HIT for accepted, MISTIMED from batches, NOT_PLAYED after the grace); a counted input ended by the server with the remaining beats NOT_PLAYED before `ended`.
- `FreshPressTest`: a call that takes the fresh flag counts and a second call in the same press does not (the second call in a mining press's first tick); a held button's 4-tick repeats never count, even after a first click a lever took and the aim swept to stone; a new press after the key went up counts again.
- `ChargeTest`: `amount + wear < max − damage` at the edges, with a wear of 0, 1, 2 and an override's `max(1, damagePerBlock)`.

### The test world's rows (module H, `test_world/tests/`, a headless server)

New files from `h14_heddle_actions.js` on (H13 is the last module there on 2026-12-08). Rows that need activities on the fake player use a debug switch, `heddle-server.toml`'s `debug.allow_fake_players`, off by default. (As built: the headless runs set it with the JVM property `-Dheddle.test=true`, which also registers the test kinds, the test timed input and the test touch guard; `docs/testing.md` lists where each row below landed, and which moved to the person-only checks.)

- **Acting:** stone with a pickaxe drops cobblestone and wears the pickaxe by 1; dirt with a pickaxe refused unless `anyTool`; obsidian with a wooden pickaxe refused; air and bedrock refused; out of reach refused unless `anyDistance`; `maxHardness(5)` refuses obsidian; a cancelled `BreakEvent` refuses; `collectDrops` returns the drops and leaves no item entity; a `TouchGuard` refusing one position for one asker is obeyed for that asker only; spawn protection refuses.
- **Charge:** refuses the last point; with `breakingNext` a pickaxe at 2 points left refuses a cost of 1 and at 3 takes it; shears count 1 on grass; free on an unbreakable stack.
- **Tool rules:** `heddle:tool_can` for an iron pickaxe, an axe, a stick, an empty hand; `correctFor` false for dirt and true for stone with a pickaxe; an unknown ability answers no and logs once; `answersOnClient()` true.
- **Arbiter:** (NeoForge's `FakePlayer.tick()` and `die()` do nothing, so these rows drive the fake player's tick themselves through `ServerPlayer.doTick`, and test death with a real `LivingDeathEvent` posted for it, or leave death to the person-only checks) begin, conflict, pause, resume; `endsAt`; refused for a fake player without the debug switch; death, creative and `/reload` ending their kinds; the clock standing still while the fake player is away (removed and re-added). (As built: the rows call `ActivitiesImpl.onTick` rather than `doTick`, whose full tick reached another mod's network code and threw; `/reload` and the clock standing still are person-only checks, since `onReload` walks the player list and a stand-in cannot log out.)
- **Unused right-click (server half), timed input (server half), PlayerData:** the payloads' checks from a test hook; the bucket; `LeftClickBlock` `START` cancelled where it applies, `ABORT` never; a counted input ended by the server; a timed input restarted after a respawn under the same handle, its beat numbers still rising.

### What only a person at the game can see

Each is a row in the play stop's checklist (`docs/testing.md`, "For the eye"):

1. **The cue under the pack's renderers:** `/heddlecue test` under Sodium; under Iris with shaders off and with a shader pack on; beside Highlight's outline on a sign and on stone; at night, under water, in rain.
2. **The unused right-click:** a pickaxe at stone activates; at a chest it opens it and does not; an offhand torch facing a wall is placed, held to a face it cannot attach to is refused and does not activate, facing the sky activates; a shield raises; redstone ore never activates without sneaking; holding the button activates once; a press while mining activates once, with the switch on, and not with it off; both sneaking settings at a chest.
3. **The beat:** a hit inside the window, a red flash outside; pressing fast never lands in every window; a press at open air spends nothing; the beat keeps its time across blocks and a tool switch.
4. **Suppression:** switching strike mode on while holding the mining button (no frozen crack, the mode stays on); no crack or flicker on stone and deepslate; dirt mines as usual; obsidian above the limit mines plainly; a mob can still be hit.
5. **The striker hears and sees the break.**
6. **On a real connection** (B-121's server): hits land as judged; a stall's bunched hits land.
7. **The HUD row:** two pieces side by side, hidden with F1 and the debug screen; a burst's timer counts down smoothly; the last half-second of a burst (no block flickering back).
8. **Logout, death, travel, game mode, `/reload`:** strike mode on, log out and back in (the beat returns); a burst keeps its time across a logout and a portal and ends on death, creative and `/reload`; the cooldown survives all of them; a vein's cues after a portal (2b).

## 13. The order of building, in commits

Each commit with its tests and pages, on `task/B-123`, each reviewed and passing `node tools/suite.js check`:

1. **The client cue first** (built, `15286368`), with `/heddlecue test`, `miss` and `clear`, and the client config; `docs/client.md`. (`RegisterHeddleClientEvent` comes with its first registration, commit 6.)
2. **Tool rules** (built, `492b7cf4`): `ToolRules`, `heddle:tool_can`; `docs/rules.md`, the rule schema.
3. **`PlayerData`** and `PlayerDataClient` (built, `f2070ca8`); `docs/player-data.md`.
4. **Acting as a player:** `PlayerActions`, the touch types, `BreakRequest`, `BreakResult`, `Charge`, the drops listener, the breaker's effect; `docs/actions.md`.
5. **The arbiter and the player's clock;** Heddle's first server config (`heddle-server.toml`); `docs/activities.md`, which is the home of the priority bands.

Then the plan's session merges these with `--keep`, so Knack's core can start, and the author looks at the cue. Then:

6. **The unused right-click:** the mixin config and mixin, the switches and their channel, the payload, `UnusedUseEvent`, client notes, `RegisterHeddleClientEvent`; `docs/actions.md` (the right-click) and `suite/README.md`, whose rules for a suite mod gain section 6's two rules and the priority bands.
7. **Timed input;** `docs/timed-input.md`.
8. **The HUD layer;** `docs/client.md`.
9. **Scripts** (the plugin, `typings/heddle.d.ts`, `docs/scripts.md`, `docs/typings.md`), after B-120 has merged into `main` and `main` is brought into `task/B-123`.
10. **The version:** 0.7.0, payload version "2", the README's change list, `schemas/` for the saved forms, `check`, `mutants`, both headless servers.
11. **Rule watches,** only on the plan's word. Built after 0.7.0 is out, they come in a later version with their own step of the payload version.

Commits 6 to 8 land before Knack's segments 3 and 4. Shared lines in `HeddleApi`, `RegisterHeddleEvent`, `RegisterHeddleClientEvent` and `en_us.json` stay with this session. No commit touches `tools/headless-test.js` (B-121's).

## 14. Choices

### The author's to make

- **A1. Redstone ore takes the click, for the author's information.** Without sneaking the game uses a pickaxe's right-click on redstone ore, on the client too, and the click ends there (G2), before Heddle's point; nothing short of a mixin into the ore's own use changes that, and this sketch offers none. While sneaking the game skips the ore's use, so with the contract's pick (`allow`) the knack activates. So a knack starts at redstone ore only while sneaking. (In phase 2b this also means a right-click "mark" on a redstone vein needs sneaking or another gesture.)
- **A2. A modified client can claim an unused right-click.** Accepted (five friends, no anti-cheat).
- **A3. The server's bound is loose:** a bucket of 3 hits refilled over real time at half a beat's slack (`timed_input.burst` 3, `slack` 0.5). Alternative: 1 and 0.2, stricter.
- **A4. In strike mode a pickaxe still hits mobs:** suppression applies to blocks only (the author's "or fight, it shouldn't stop the knack").
- **A5. The HUD row sits below the crosshair,** centred, 12 GUI pixels down; a client setting moves it.
  - (Corrected 2026-12-09, Heddle 0.7.1: the author found the row over the attack indicator, "The row can draw at -12 instead for now, above the crosshair", so `hud_offset`'s default is -12; the line above is kept as the 0.7.0 choice.)
- **A6. A player can soften every cue** (`cue_opacity`).
- **A7. A stint pauses strike mode and gives it back** (Knack's `whenOutranked(PAUSE)`).
- **A8. The activation switches** keep the contract's picks as defaults (`input.while_mining` on, `input.sneaking_at_usable` `allow`); the author's answers are each a one-word change. With `while_mining` on, **while the mining button is held neither an offhand torch nor the block being mined blocks activation**, since the game tries neither during a swing.

### For the plan's session

1. **The unused right-click is detected in Heddle,** with Heddle's message carrying mods' client notes.
2. **`UsableBlocks` is not built** in 0.7.0 (the plan's ruling); the switch reserves a third value.
3. **Mining is suppressed at the client's input event where the owner's `applies` holds,** the client closing a running mine first, the server cancelling `START` only.
4. **The cue is drawn at `AFTER_PARTICLES`.** (Corrected 2026-12-09, Heddle 0.7.1: at `AFTER_BLOCK_ENTITIES` instead, before the translucent terrain; see section 8.)
5. **The cue's test command is built first.**
6. **The server's bound is a bucket over real time.**
7. **The beat lives on the client; the server bounds hits, keeps the results and ends counted inputs.**
8. **The press time comes from the input event, with part ticks.**
9. **Mistimed presses travel in batches; hits at once; not-played beats are the server's.**
10. **The arbiter is a referee over claims and priorities,** with mods' own state in their own `PlayerData`.
11. **The arbiter saves its running set,** with each activity's timed input, and restores both at login.
12. **The player's clock is an offset over the game's time,** for display only on the client.
13. **Life rules per kind are code only.**
14. **Timed input requires an activity holding `BEAT` (and `ATTACK` to suppress), one per activity.**
15. **`PlayerData` is a builder over NeoForge's attachments** that registers its own attachment type, with migrations over `Dynamic`.
16. **Rule watches are opened by the client against a source the server registers;** built last, on the plan's word.
17. **An unknown ability name answers no and logs,** looked up at each test.
18. **A harvest wears the tool per block,** as the game's break does.
19. **A debug switch lets the test world's fake player begin activities.**
20. **`UnusedUseEvent` is not cancellable** but carries `setHandled`; the order between mods that share it is phase 2b's question.
21. **Heddle's payload version moves to "2".**
22. **Activity kinds, timed inputs, guards and watch sources are Java only** in 0.7.0.
23. **"The right tool" is the stack's own rule** (`ItemStack.isCorrectToolForDrops`), not the player's harvest test.
24. **`EndReason` is one fixed list:** the Knack contract's (activated again, ran out, death, reload) maps to `OWNER`, `EXPIRED`, `DEATH`, `RELOAD`; the arbiter also ends a knack for `GAME_MODE` and, in 2b, `OUTRANKED`, which Knack's list does not name: whether Knack's list gains them.
25. **Every mod-implemented call takes one record.**
26. **Guards see suite actions only in 0.7.0;** `TouchOrigin.GAME` is named for phase 2b.
27. **Priority bands:** 0 to 9 claim nothing, 10 to 19 a knack's mode, 20 to 29 a stint's session.

### What this sketch fixes now, and what it leaves loose

Fixed now, because later is harder: the saved and synced forms (`heddle:activities` with its timed input, `heddle:player_clock`, `PlayerData`'s envelope and migrations); the payloads and their version; every mod-implemented call takes a record; the frozen sealed types and `EndReason`; `TouchQuery`'s optional actor and its origin; the rule that every knack and stint break goes through `breakBlock`; the rules for every mod on the right-click and the priority bands. Left loose, because each is additive: a break with a stack not in the hand; guards asked from the game's events (2b); script-registered kinds, guards and sources; `UsableBlocks`; more watch targets.

## 15. Left out on purpose

- **Better Combat's switch:** moved by the author to the first knack on a tool Better Combat touches; when built, optional code in `compat/bettercombat/` keyed on an activity claiming `Claims.ATTACK`.
- **Reservations beyond the single asking point,** and a station's hold (phase 4).
- **`UsableBlocks`** (unless the author picks option (c)).
- **Anything for phases 3 and later:** keeping a place live, the two clocks, curves both sides compute, named stacks.
