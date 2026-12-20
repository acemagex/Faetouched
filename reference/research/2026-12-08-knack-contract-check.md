# The Knack contract's check: what the game really does (2026-12-08)

A research note kept by the plan's session (Claude Code a0e04d03), backlog item B-122. An analyst (Opus 5.5, xhigh, read-only) checked the first draft of `knowledge/apis/suite-knack.md` against the gameplan, Heddle's code and the game. This note keeps the facts it read, so the contract and the builders can cite them. Its review comments on the draft are folded into the contract and are not repeated here.

**Source of the facts:** NeoForge 21.1.265's patched sources jar, `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar` (decompiled, with NeoForge's patches applied), read on 2026-12-08. Nothing here was run in the game. Lines marked (memory) were not read.

## A right-click

- **Order.** `Minecraft.startUseItem` tries the main hand, then the offhand. For each hand: looking at an entity, `interactAt` then `interact`; looking at a block, `useItemOn` (the RightClickBlock event, `onItemUseFirst`, the block's `useItemOn`, `useWithoutItem` for the main hand only, then the item's `useOn`); then `useItem` if the stack is not empty (the RightClickItem event).
- **Results.** A consuming result returns at once. A FAIL on a block also returns at once: no `useItem`, no offhand. PASS, and FAIL from an entity or from `useItem`, go on to the next step.
- **So the main hand and the block are always tried before the offhand.**
- **While mining.** `startUseItem` does nothing while `gameMode.isDestroying()`: the game ignores a right-click while the mining button is breaking a block.
- **Held.** It runs again every 4 ticks while the button is held (`rightClickDelay = 4`; `handleKeybinds`), so it fires on more than fresh presses.
- **Sneaking.** With an item in hand, sneaking skips the block's use (`performUseItemOn`); a pickaxe does not bypass that.
- **Spectator.** Looking at a block returns SUCCESS. Looking at air or an entity, every step passes.
- **Adventure.** `ItemStack.onItemUse` returns PASS for a placement that is not allowed.
- **A placement that cannot attach** (a torch aimed at a face it cannot hold to): `BlockItem.place` returns FAIL, which ends the click.
- **Hooks.** No NeoForge event fires after both hands. RightClickBlock, RightClickItem and EntityInteract fire before each step's result; RightClickEmpty fires on the client only, for an empty hand aimed at air; `InputEvent.InteractionKeyMappingTriggered` fires before each hand. The server gets one packet per step and hand (`handleUseItemOn`, `handleUseItem`) and nothing that marks where a click ends. The one reliable point for "the click ended with nothing done" is on the client, at the end of `startUseItem`.
- **No method says whether a block would be used without using it.**

## Mining

- **Progress per tick** = tool speed / hardness / 30 for the right tool. After a break the client waits 5 ticks (`destroyDelay = 5`) and spends one start tick with no progress, so **ticks per block = ceil(1 / progress) + 6**. At a progress of 1 or more the break is instant and the pause disappears.
- **Both sides compute break speed** (`Player.getDigSpeed`). The attribute `minecraft:player.block_break_speed` (`Attributes`) multiplies it and is marked syncable, so the server sends each change to the player (`ServerEntity.sendDirtyEntityData`). NeoForge's BreakSpeed event changes the final value. Whether the client applies the attribute packet as expected is the spike's A1 (memory until then).
- **The server accepts a finished block at 0.7 of its own progress** and otherwise finishes it late (`handleBlockBreakAction`, `tick`). So a boost only the client knows, above about 1.43 times, makes blocks flicker back.
- **What stops or resets mining.** Aiming at air aborts it (`continueAttack` to `stopDestroyBlock`). Moving to another block restarts at 0 (`sameDestroyTarget`). Releasing during the pause sends the server nothing. Any change to a component of the held stack except damage resets progress (`shouldCauseBlockBreakReset`).
- **`ServerPlayerGameMode.destroyBlock`** fires the BreakEvent, checks adventure, spectator and game-master blocks, wears the tool through `Item.mineBlock`, harvests and drops. It does not check reach, `mayInteract`, a hardness of -1 or the right tool. The player who broke the block gets no particles and no sound from it (`ServerLevel.levelEvent` leaves that player out).
- **Durability.** `hurtAndBreak` skips creative players, and Unbreaking makes a cost random.
- **A stack's pickaxe question.** `ItemAbilities.PICKAXE_DIG` ("pickaxe_dig"), asked by `stack.canPerformAction`, exists in NeoForge 21.1.265.
- **A deployer's fake player** fires BreakSpeed and BreakEvent (memory).

## Ticks per block, from the formula

Iron pickaxe speed 6, diamond 8; stone hardness 1.5, deepslate 3.0. Deepslate with no boost might take one tick more, depending on rounding.

| | plain | 2.5 times | 3 times | 8 times |
|---|---|---|---|---|
| stone, iron | 14 | 9 | 9 | instant |
| stone, diamond | 12 | 9 | 8 | instant |
| deepslate, iron | 21 | 12 | 11 | 8 |
| deepslate, diamond | 18 | 11 | 10 | 8 |

The fixed 6 ticks dominate, which is why 2.5 and 3 times tie on stone. The first draft's burst (3 times for 6 seconds in every 46) came to 7 to 10% more blocks than plain mining, and its strike on a 10-tick beat lost to speed that builds on stone even with every beat hit. The 8 times column is the plan's session's, computed with the same formula for the revised numbers.

## Heddle

- `SyncChannel` sends a whole value to every player, on joining and on `/reload`. Heddle 0.6.0 has no channel to one player.
- Heddle's contract records the author's call of 2026-12-04 for a service by which the server evaluates a rule for a watching client, "redesigned with Knack (phase 2a)".
- A rule type answers on a client only when it says so; the default is server-only, and `predicate` never answers there.

## To see in the game

Ticks per block for iron and diamond on stone and deepslate; a sneaking right-click on a chest with a pickaxe; a torch held to a ceiling's underside; a held right-click repeating every 4 ticks; mining across a step forward; whether the striker hears a block broken by `destroyBlock`.
