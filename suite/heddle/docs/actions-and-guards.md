---
title: "Heddle World Actions: Block Breaking, Touch Guards & Tool Costs"
summary: "Acting on the world as a player via PlayerActions, TouchGuard event checks, unbreakable breaks, and non-breaking tool costs."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/action/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Acting on the world as a player (0.7.0)

For mod authors. `HeddleApi.actions()` breaks blocks and takes costs on a player's behalf so that other mods see what they expect: the real tool stack, the game's own break with every event it fires, and the tool's ordinary damage method. Every block a knack breaks and every block a stint harvests goes through it. The design record is `api-sketch-0.7.md`, section 3. Server thread only: every method throws from another thread.

## Breaking a block

```java
BreakResult r = HeddleApi.actions().breakBlock(player, pos, BreakRequest.of(MY_CAUSE).maxHardness(5));
if (r instanceof BreakResult.Broken b) { /* b.was() is the state it had */ }
else if (r instanceof BreakResult.Refused no) player.displayClientMessage(no.reason(), true);
```

The tool is the stack in the player's main hand (the game's own break reads only that hand). In order, a break is refused for:

1. a position that is not loaded, air, or an unbreakable block (hardness -1), unless the request allows it (`allowUnbreakable`, since 0.9.0);
2. a block harder than the request's `maxHardness`, when it has one (not applied to an unbreakable block the request allows);
3. a block out of the player's reach (`ServerPlayer.canInteractWithBlock(pos, 1.0)`, the one-block slack the game gives a player's own mining), unless `anyDistance()`;
4. a block the tool is not the right tool for (`ToolRules.correctFor`, the stack's own rule: dirt under a pickaxe is refused), unless `anyTool()` or `noTool()`;
5. spawn protection or the world border (`ServerLevel.mayInteract`), adventure mode (`Player.blockActionRestricted`), or any registered touch guard (below);
6. anything that cancels the game's own `BlockEvent.BreakEvent`: a protection mod, the game's own rules for game master blocks.

Otherwise the game's `ServerPlayerGameMode.destroyBlock` does the break, exactly as for the player's own mining: `BreakEvent`, `playerWillDestroy` (the `BLOCK_DESTROY` game event, piglins), the tool's own `mineBlock` wear, the drops with the real tool through `BlockDropsEvent`, and `PlayerDestroyItemEvent` if the tool breaks. In creative the block is removed with no drops, as the game does.

**The breaker sees and hears it.** The game sends a break's sound and particles to every player but the breaker, since the breaker's client predicted its own break; a break the server starts was never predicted, so Heddle sends them to the breaker too.

**Collecting the drops.** With `collectDrops()`, the result's `drops()` and `experience()` hold the block's loot drops and experience (what passes through NeoForge's `BlockDropsEvent`), taken after every loot-changing mod has had its say, and those do not fall into the world. A container's contents, and items a block spawns itself, still fall as they always do. A stint's harvest gives the collected drops out itself.

| `BreakRequest` | Default | Switch |
|---|---|---|
| The right tool | required | `anyTool()` |
| In reach | required | `anyDistance()` |
| A hardness limit | none | `maxHardness(float)` |
| Drops | into the world | `collectDrops()` |
| The tool in the main hand | used | `noTool()` (0.9.0) |
| An unbreakable block (destroy speed -1) | refused | `allowUnbreakable(test)` (0.9.0): only blocks the test accepts |

**Breaking with no tool** (0.9.0, `noTool()`): the main hand is empty for the call, so the loot rolls with no tool (no enchantment applies), the tool takes no wear, and the right-tool check is skipped. **A block that sets `requiresCorrectToolForDrops` then drops nothing** (the game's harvest check fails with an empty hand: stone gives nothing, dirt gives dirt), so a block made to be harvested this way must not set it. The stack goes back after the break whatever happens: into its slot if that is still empty, else into the inventory or around the player's feet, so nothing a listener put in the slot is overwritten; around the player's feet if they died inside the call and keepInventory is off. Adventure mode refuses an empty hand, so a no-tool break always fails there.

**An unbreakable block** (0.9.0, `allowUnbreakable(test)`): a block of destroy speed -1 that the test accepts is broken through the same game path (which reads no destroy speed: the test world's H20 breaks bedrock this way). Give it only the blocks your mod protects, such as a stint's vein blocks; the `BreakEvent` still fires and every other check stays.

## The touch point: "may this action touch this block?"

```java
Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), level, pos, TouchKind.BREAK, MY_CAUSE);
```

Every `breakBlock` asks it; a mod may ask it before an action of its own. It runs the game's checks for the kind (the position loaded; for `BREAK` and, since 0.9.0, `PLACE` the world border and spawn protection, and adventure mode for a player, which refuses a suite placement there as it refuses a break with the wrong item), then every registered **touch guard** in registration order. The first refusal wins.

A guard is registered once, in `RegisterHeddleEvent`:

```java
modBus.addListener(RegisterHeddleEvent.class, e -> e.touchGuard(MY_GUARD, q ->
        lockedByAnother(q.level(), q.pos(), q.player()) ? Verdict.no(Component.translatable("mymod.locked")) : Verdict.yes()));
```

- A guard receives one `TouchQuery`: the actor (`TouchActor.Player`, `TouchActor.Block` for a block with no player, or `TouchActor.None`), the level, the position, the `TouchKind` (`BREAK`, `EXTRACT`, `INSERT`, `INTERACT`, and since 0.9.0 `PLACE`), the asker (the asking mod's cause, so a guard can let its own mod's harvest through and refuse another's strike), the origin, and since 0.9.0 `placing`: for a `PLACE` question what would be there (the block a player places, the block a fluid makes), empty otherwise and for a placement by anything but a player.
- **Since 0.9.0 guards are also asked from the game's own events** (origin `GAME`; the asker names which, `GameCauses`):

| Event | Question | On a refusal |
|---|---|---|
| a player's break (`BlockEvent.BreakEvent`, a machine's stand-in's included: Create's deployer posts it), not Heddle's own `breakBlock` (already asked as `SUITE`) | `BREAK`, `heddle:game/break` | cancelled; the reason in the player's action bar |
| an explosion (`ExplosionEvent.Detonate`) | `BREAK`, `heddle:game/explosion`, the actor the player who caused it if any | the position is spared |
| a block placed by an entity (`EntityPlaceEvent`, `EntityMultiPlaceEvent`) | `PLACE`, `heddle:game/place` | cancelled whole |
| a fluid making a block (`FluidPlaceBlockEvent`: lava and water) | `PLACE`, `heddle:game/fluid` | the block is not made (the game ignores this event's cancel, so its state is set back) |

  A fluid spreading into a position is not asked: no event exists for it, and the author ruled out a server-side mixin (2026-12-11): a held zone that is disturbed fails its stint instead, which its holder learns from a zone watch (below). Not asked either: a dispenser or a mod placing through `BlockItem.place`, a bucket emptied, a piston, a mod calling `Level.setBlock`. A guard that should only judge suite actions checks the origin.
- A guard must be cheap (a map lookup, no allocation in the common case) and must not act. A refusal's reason is shown to the player. A guard that throws refuses, and its failure is logged once.
- `TouchKind` is open to new members (`PLACE` joined in 0.9.0): a guard that switches over it needs a default branch.


## A cost from a tool

```java
Charge c = HeddleApi.actions().charge(player, InteractionHand.MAIN_HAND, cost, pos, true);   // before the break: would it break?
if (c instanceof Charge.WouldBreak) { /* tell the player; do not act */ }
```

`charge` takes a cost through the stack's own `hurtAndBreak`, so Unbreaking and any mod's `damageItem` apply, and nothing but the damage changes (a held stack whose other data changes resets the block being mined). **It never breaks the tool:** it takes nothing, and answers `WouldBreak`, unless the cost plus the wear still to come stays below the points left.

- **`breakingNext`:** the block a break is about to take, so the game's own wear for that break is counted: the tool's `damagePerBlock` (1 for vanilla tools), nothing for a block that breaks instantly at hardness 0. For an item that overrides `mineBlock` with its own wear (shears: 1 from any block), Heddle counts `max(1, damagePerBlock)`; an item class whose methods cannot be read (one names a class missing at run time) counts the same. The wear is counted for the main hand only, since the game's break wears nothing else. Pass `null` once the break has happened, or when no break follows.
- **In a `BreakEvent` listener** the cost comes before the game's own wear, so pass the block, and listen at `EventPriority.LOWEST` without cancelled events, so nothing cancels the break after the cost is paid.
- **Around a `breakBlock`:** simulate with the block before, break, then charge with `null` after.
- `Charge.Free` means the stack takes no damage (unbreakable, not damageable, or a creative player): act at no cost.
- **The limit:** a mod item whose `damageItem` raises the amount, or whose own `mineBlock` takes more than Heddle counts, can still break.
