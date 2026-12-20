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

## Watching a held zone

Since 0.9.0. A held zone is watched, not defended (the author's rule, 2026-12-11: a held zone that is disturbed fails its stint). Heddle tells the holder of every watched block that stops being what the holder expects, with the cause where it knows it; the holder decides what counts.

```java
ZoneWatch watch = HeddleApi.zoneWatches().watch(new WatchRequest(MY_ID, level, plotBox, d ->
        failStint(d.pos(), d.found(), d.cause(), d.by())));
watch.place(pos, Blocks.FARMLAND.defaultBlockState()); // the holder's own change: never a disturbance
watch.setExpected(pos, grownState);                    // before the holder's block changes by some other path
watch.stop();                                          // when the stint ends
```

- **Expected** is the watched box as it was when the watch started, changed only through `setExpected` and `place`. The position changed through them is never a disturbance; a watched neighbour that changes shape because of a `place` (a wall connecting, grass turning snowy) is reported as `UNKNOWN`, so set those too if your blocks react to their neighbours. The holder chooses what to watch: the board's layer, or the layer and the air above it. At most 64 x 16 x 64 positions a watch.
- **Seen** at once when a block changes with neighbour updates (`BlockEvent.NeighborNotifyEvent`: most changes, a fluid flowing in included); at the end of the tick where an event named the position (a sheep grazing, a piston's blocks); otherwise by a slow check of the watched loaded positions (one budget of 1,024 positions a server tick, shared by all watches in turn: each watch is checked through once a round) or by `check()` when the holder acts. So the notice can come **a moment later** than the change. No check loads a chunk, and since 0.18.1 none keeps one loaded: a watched zone unloads once nothing else holds it. A watch goes on over an unloaded chunk, keeps what it expects there, and tells of a change made meanwhile once the chunk loads again.
- **The cause** (`DisturbanceCause`): `PLAYER`, `EXPLOSION` (`by` is whoever caused it, empty for TNT nobody lit), `FLUID` (a fluid came in; a fluid's level changing or draining is `UNKNOWN`), `PISTON`, `MOB` (a sheep grazing, an enderman placing a block; an enderman taking one is `UNKNOWN`; and since the game asks about griefing every tick or two for many mobs, such as villagers, foxes, snow golems and endermen, a change at such a mob's feet while it stands there is put on it; since 0.11.0 the server setting `mob_guess_yields` in `heddle-server.toml` (`[zone_watch]`, **off by default**, the author's call of 2026-12-12) makes that guess yield to any other cause noted there and to a plant growing near it that tick), `UNKNOWN` (grass spreading, a mod's own `setBlock` it noted no cause for), and since 0.11.0 `OTHER` (a cause a mod noted, below). Open to new members: a switch over it needs a default branch. `by` names the entity where one is known. Since 0.11.0 still and flowing water count as one fluid: a source forming in water, or water flowing within it, is `UNKNOWN`, not `FLUID`.
- **A mod's own cause** (0.11.0): `HeddleApi.zoneWatches().noteCause(level, pos, key, by, ticks)` notes a cause under the mod's own key (a gas mod's `effluvia:gas`), and a change found there while the note lives is reported as `OTHER`, its key in `d.key()` (empty for every other cause). Note it **before** you change the block, in the same tick: a change made with neighbour updates is compared at once, so a note made after it is too late. The note lives through the tick it is made in and `ticks` more (1 to 20); it covers a change made in that tick (compared at once, or at the tick's end), and a later change only if it is seen while the note lives (at once with neighbour updates; a change with none may be found by the slow check after the note has gone). A later note at the position replaces it, a mob's griefing guess included unless `mob_guess_yields` is on.
- **One change, one notice:** after a notice the found state is what is expected there.
- **Entities are no intrusion:** an entity walking through or standing in the zone is never a notice.
- **Not saved:** a watch ends with the server; watch again after a restart and compare what you expect yourself on resume.
- **Refusing placement** in a zone is not part of a watch: a holder that wants it registers a touch guard for `PLACE`.

## What an entity wears

Since 0.11.0. `HeddleApi.worn().of(entity)` lists the non-empty stacks a living entity wears: its armour slots (`head`, `chest`, `legs`, `feet`, `body`), then, with Curios installed, its Curios slots (cosmetic ones left out). Each is a `WornStack(WornSlot(group, id, index), stack)`: group `armor` or `curios`, the slot's name or Curios slot type, its index. `worn().curios()` says whether Curios is there. Either side: a client answers from what it was sent (Curios syncs a player's curios to the players tracking them).

```java
for (WornStack w : HeddleApi.worn().of(player)) if (isTrinket(w.stack())) bonuses.add(w);
NeoForge.EVENT_BUS.addListener(WornChangeEvent.class, e -> cachedLoadouts.remove(e.getEntity().getUUID()));
```

`WornChangeEvent` (a `LivingEvent`, server only, not cancellable) is posted when a worn stack changes: from the game's equipment change for armour (in the entity's tick, also when it joins a level or is cloned; the hands are not worn) and from Curios' own change event. No suite mod names Curios: Heddle reads it through a class loaded only when Curios is present, named in `META-INF/heddle/common-hooks.properties` (`suite/README.md`, rule 4).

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

## The unused right-click

`UnusedUseEvent` tells the server that a player's fresh right-click found nothing to do: the game ran its own right-click on the player's client, tried the main hand and then the offhand on the thing looked at and on the item itself, and nothing was used and nothing refused. Knack activates a knack on it; Stint will mark a vein on it. Heddle's client notices it at the end of the game's own right-click (a mixin on `Minecraft.startUseItem`), reports it, and the server posts the event after its own checks.

```java
NeoForge.EVENT_BUS.addListener((UnusedUseEvent e) -> {
    if (e.isHandled()) return;                       // another mod acted on this click
    if (!(e.getHit() instanceof BlockHitResult b)) return;
    e.setHandled();
    // act for e.getPlayer(), with e.getMainHand(), at b.getBlockPos()
});
```

- **A fresh press only.** The use key's own press sets a flag, and the first right-click after it takes it, used or not. A held button's repeats (the game repeats every 4 ticks) are never reported, even after a first click a lever took and the aim swept to stone.
- **What the server checks:** the player is alive, not a spectator, has no menu open, is not using an item, still has the same hotbar slot, is in reach of the block or entity, has sent no more than `input.unused_use_per_second` (default 10) this second, and the sneaking setting. What it cannot check is that the click really found nothing on the client: a modified client can claim one.
- **Notes from the client.** A mod's client may attach a note to every report through `RegisterHeddleClientEvent.unusedUse(id, handler)`: since 0.9.0 **one `long` per mod** (`OptionalLong`; before, a `CompoundTag` under a size limit, which 0.8.0's `UnusedUseNotes` measured). A long holds a hash the server checks against what it works out itself, or a hash and a small index in its two halves; it cannot hold a message, so there is no limit to keep. `e.note(id)` reads it on the server as an `OptionalLong`. A report carries at most 16 notes (the 17th mod's and later are left out, logged once); a handler that throws sends nothing, logged once. Knack sends a hash of the knack slot it would activate this way.
- **Not cancellable:** the event is a notice. Mods that share it take turns by listener priority, and the first that acts calls `setHandled()`. **The order, for every suite mod** (Stint's contract, fixed in 0.9.0): a stint's mark listens at `EventPriority.HIGH`, a knack at `NORMAL` (Knack's own), so at a block a stint claims the mark goes first; a mod that is neither picks a priority outside those two and says why on its page.

| Server setting (`config/heddle-server.toml`, `[input]`) | Default | What it does |
|---|---|---|
| `while_mining` | `true` | The game ignores a right-click while a block is being mined; with this on, Heddle reports such a press as unused (marked `whileMining()`), so a burst can start mid-swing. While the mining button is held, neither an offhand torch nor the block being mined blocks it, since the game tries neither |
| `sneaking_at_usable` | `allow` | `allow`: a sneaking right-click is reported like any other (with a tool in hand the game does nothing with it, so no chest loses its click). `never`: nothing is reported while the player sneaks. A third value is reserved for a block tag and not built |
| `unused_use_per_second` | 10 | Reports beyond this in one second are dropped |

The file is in the instance's `config` folder, beside the other mods' server configs: NeoForge 21.1 reads a server config from there, and a world's `serverconfig` folder holds only its readme unless a copy put there overrides the file for that world (read from NeoForge 21.1.265's `ServerLifecycleHooks` and FML's `ConfigTracker`; the 0.7.0 pages said `serverconfig/`). A saved edit applies while the server runs, and Heddle sends the switches to every client again at once. The first two are sent to every client, which decides. They are the Knack contract's picks for its open questions 1 and 2: an answer from the author is a change of a default here.

**A rule for every suite mod:** a mod that gives a right-click a meaning of its own through the game's events uses it up on the client too (a consuming result on both sides), so the click ends there and is never reported as unused.
