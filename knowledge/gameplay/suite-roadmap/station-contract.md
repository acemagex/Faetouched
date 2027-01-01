---
title: Station Contract
summary: "Proposed contract for a stint played at a station block: reserved and attended, who owns what, hopper rules, leaving, lifting off, breaking and crashes."
kind: proposal
status: draft
date: 2026-12-22
updated: 2027-01-01
relates_to:
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - suite/heddle/docs/targets.md
  - suite/stint/docs/architecture.md
---

# Station Contract

One design for a stint played at a station block: [Hand and Hearth](hand-and-hearth.md)'s hosts, Stint's [tracing table](../../../suite/stint/docs/tracing-table.md), and the smithing, bow and golem designs (issues 53, 54, 55). A proposal: the hold is not built. The tracing table keeps its piece in one slot no pipe reaches, and needs none. Station hold is built in Heddle together with the first real station.

## Words

- **Station:** a block of ours with named slots and its own block entity. Its target kind is `heddle:block` (Heddle 0.21), so two side by side are two stations.
- **Process:** what the station does with nobody there (cooling, drying). The station owns it.
- **Stint:** what a player does at it. Stint owns the record.
- **Reserved:** a stint is open on this station. Lasts from the first act until the record ends.
- **Attended:** somebody is playing it now. Lasts as long as their session.

Reserved and attended are two facts, because a player may leave with the work half done.

## Who owns what

| Thing | Owner | Where it is kept |
|---|---|---|
| Slots, contents, process state | the station | its block entity |
| The reservation: which service holds it, under which key | Heddle's hold, kept by the station | the same block entity |
| Steps, scores, inputs used | Stint | `stint_records.dat`, as for any target |
| Who is playing | Heddle activity `stint:session` | the player |

## Rules

1. **Reserving is all or nothing.** The first act asks the station for the slots its sequence names. If another hold has any of them, or the station says no (too cold, empty), the stint does not begin and the player is told why.
2. **A hold belongs to the work, not the player.** It names a service (`stint:record`) and a key (the target's identity). Anyone may take up work nobody attends, as with every Stint record today.
3. **While reserved, held slots are shut** to hands, hoppers and pipes, both ways. A station may declare a slot `open` during work; shut is the default. **Fuel is always open:** hoppers and other machines may feed a forge or hearth at any time, also while somebody works there. The workpiece never is.
4. **A hopper sees a full, stuck slot.** For a shut slot the item handler gives back the whole stack on insert and nothing on extract; `getStackInSlot` still shows the contents, so comparators and Jade read true. Nothing is voided.
5. **The station asks; Heddle does not intercept.** No game event exists for a hopper and suite mods may not mixin the server, so the station's own item handler and its own click ask the hold before acting (`TouchKind.INSERT`, `EXTRACT`, `INTERACT`). A block that is not ours cannot be reserved.
6. **The process keeps running while reserved.** Iron cools while it is worked. A sequence that needs it to stand still says so (`process: "paused"`), and the station resumes from the moment of release.
7. **The player leaves** (distance, idle, death, logout, dimension): attended ends, reserved stays, slots stay shut, the process goes on. Coming back resumes.
8. **The work ends** (completed or failed): in one server tick Stint runs its outcomes, the station takes the results into its slots, the hold is released. What does not fit goes to the player, then to the ground.
9. **The station is broken:** the record ends as `TARGET_GONE`; the station drops its slots as they stand, a half-worked piece with its work on it. Other inputs a step already used are not given back, as today.
10. **After a crash** the two files may disagree. On load, or at the next touch, the station asks the holding service whether its key is still live, and releases the hold if not. A record whose station has no hold reserves again at its next act. Neither side repairs the other's file.
11. **A half-worked piece is lifted off by hand:** sneak and right click the station with an empty main hand.
    - **It comes off still half worked.** The item carries its work with it, and put back on a station it goes on from there, its mistakes included.
    - **Every station answers this gesture, and may offer an easier one too.** Where lifting the piece off is part of the normal work (iron going back to the fire), a plain click may also do it, with a tool in the hand.
    - **The whole station is the target, not the piece on it.** Sneaking lowers the eye, so a small part slips out of the crosshair. A piece that stands as a block of its own shows its full block as its outline to a player who sneaks with an empty main hand.
    - **The off hand does not matter.** The game skips a block's own click when a sneaking player holds anything in either hand, so the station answers `PlayerInteractEvent.RightClickBlock` for the main hand, not only its block's `useWithoutItem`.
    - **The server decides, from its own state:** the player is alive, no spectator, in reach and allowed to build there; they are sneaking and their main hand is empty; the piece is there.
    - **Somebody else is working on it: refused,** and the player is told why. The player at work may lift their own piece, which ends their session. With nobody at work, anyone may.
    - **One server tick, in this order:** the piece leaves its slot, the record ends (`TARGET_GONE`), the hold is released, the player gets the item. A second click finds nothing, so it is never given twice.
    - **It goes into the empty hand.** That hand is a free slot, so a full inventory does not stop it; if something has filled the hand meanwhile, it goes to the inventory, then to the ground at their feet.
    - **Breaking the station drops the same item in the same state.** In creative too, as a chest drops what lies in it. Only a piece that is itself the block (Stint's workpiece) drops nothing in creative. Its block entity is `Clearable`: `/clone ... move` saves a block, empties it and then breaks it, so one that can't be emptied hands everything over twice.

## How a sequence reads and writes

- **Reads:** `heddle:target_number` for the station's numbers (heat, stage), worked out from elapsed time when asked; the item in a slot as a named subject, so `item_is`, `tool_can` and Qualia's conditions work on it as they are (`"subject": "workpiece"`).
- **Writes:** outcomes only, on the same named subjects, never a slot index. The station applies them itself, so its own rules hold.
- **Seen by a client:** a number that changes with time is sent as a curve (Heddle 0.23), not per tick, so the metal's colour and the step's window agree.

## Shape of the service (names not settled)

```java
/** Implemented by the station's block entity. */
interface Station {
    Set<String> slots();
    Verdict mayReserve(Hold hold);          // the station's own reasons
    Optional<Hold> hold();
    void reserve(Hold hold);
    void release(Hold hold);
    OptionalDouble number(String name);     // answers target_number
    ItemStack slot(String name);
    void apply(StationResult result);       // all of it, in one tick
}

/** service: who answers for it; key: its own name for the work; slots: what is shut. */
record Hold(ResourceLocation service, String key, Set<String> slots) { }

/** Registered once per service; asked on load. */
interface HoldOwner { boolean stillHeld(ServerLevel level, BlockPos at, String key); }
```

- `Hold` never names a `ServerPlayer`: a golem repeating a recorded stint (issue 54) is another service, or the same one with another worker.
- Stint needs no new target kind and no new record field beyond the reserved slots. A station without the interface is an ordinary `heddle:block` target with nothing reserved.

## By lane

| Lane | Builds against this |
|---|---|
| Hand and Hearth | Give each host named slots and one item handler from the start; put every insert, extract and click through one `mayTouch(kind, slot)` method that answers yes today. That one method becomes the hold |
| Stint | Read and write a station only by named subject and outcome. The tracing table's piece is in one slot, `workpiece` |
| Smithing, bows | A station that only works while somebody plays needs none of this for a first build |
| Golems | Nothing yet; rule 2 and the missing `ServerPlayer` keep the door open |

**Settled by the author:** anyone may take up half-done work nobody attends (2026-12-22). An unwanted half-worked piece is lifted off by hand, still half worked, and breaking the station also gives it back; it remembers its cuts and its mistakes (2026-12-23, rule 11). Machines may feed fuel at any time (2026-12-23, rule 3).

## Not decided here

Rooms, fields, how a process surfaces in EMI and Jade, and whether several players may work at one station at once (Stint holds one player per act-driven stint).
