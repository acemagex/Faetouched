---
title: "Heddle Services: Zone Watches, Worn Equipment & Unused Right-Click"
summary: "Non-chunk-loading ZoneWatches with DisturbanceCause, Worn equipment (Curios hook), and UnusedUseEvent fresh-press reporting."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/zone/**
  - suite/heddle/src/main/java/dev/acemagex/heddle/worn/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Heddle Services: Zone Watches, Worn Equipment & Unused Right-Click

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
- **Not saved:** a watch ends with the server, or when its level is unloaded; watch again after a restart and compare what you expect yourself on resume.
- **Refusing placement** in a zone is not part of a watch: a holder that wants it registers a touch guard for `PLACE`.

## What an entity wears

Since 0.11.0. `HeddleApi.worn().of(entity)` lists the non-empty stacks a living entity wears: its armour slots (`head`, `chest`, `legs`, `feet`, `body`), then, with Curios installed, its Curios slots (cosmetic ones left out). Each is a `WornStack(WornSlot(group, id, index), stack)`: group `armor` or `curios`, the slot's name or Curios slot type, its index. `worn().curios()` says whether Curios is there. Either side: a client answers from what it was sent (Curios syncs a player's curios to the players tracking them).

```java
for (WornStack w : HeddleApi.worn().of(player)) if (isTrinket(w.stack())) bonuses.add(w);
NeoForge.EVENT_BUS.addListener(WornChangeEvent.class, e -> cachedLoadouts.remove(e.getEntity().getUUID()));
```

`WornChangeEvent` (a `LivingEvent`, server only, not cancellable) is posted when a worn stack changes: from the game's equipment change for armour (in the entity's tick, also when it joins a level or is cloned; the hands are not worn) and from Curios' own change event. No suite mod names Curios: Heddle reads it through a class loaded only when Curios is present, named in `META-INF/heddle/common-hooks.properties` (`suite/README.md`, rule 4).

## The unused right-click

`UnusedUseEvent` tells the server that a player's fresh right-click found nothing to do: the game ran its own right-click on the player's client, tried the main hand and then the offhand on the thing looked at and on the item itself, and nothing was used and nothing refused. Knack activates a knack on it, and Stint marks a vein on it. Heddle's client notices it at the end of the game's own right-click (a mixin on `Minecraft.startUseItem`), reports it, and the server posts the event after its own checks.

```java
NeoForge.EVENT_BUS.addListener((UnusedUseEvent e) -> {
    if (e.isHandled()) return;                       // another mod acted on this click
    if (!(e.getHit() instanceof BlockHitResult b)) return;
    e.setHandled();
    // act for e.getPlayer(), with e.getMainHand(), at b.getBlockPos()
});
```

- **A fresh press only.** The use key's own press sets a flag, and the first right-click after it takes it, used or not. A held button's repeats (the game repeats every 4 ticks) are never reported, even after a first click a lever took and the aim swept to stone.
- **Redstone ore uses up a tool's right-click** (it lights up), so nothing is reported there unless the player sneaks: a knack or a vein mark on it needs sneaking.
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
