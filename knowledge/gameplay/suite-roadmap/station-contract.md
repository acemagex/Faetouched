---
title: Station Contract
summary: "Proposed contract for a stint played at a station block: reserved and attended, who owns what, hopper rules, leaving, breaking and crash recovery."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-22
relates_to:
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - suite/heddle/docs/targets.md
  - suite/stint/docs/architecture.md
---

# Station Contract

One design for a stint played at a station block: [Hand and Hearth](hand-and-hearth.md)'s hosts, Stint's tracing station, and the smithing, bow and golem designs (issues 53, 54, 55). A proposal: nothing here is built. Station hold is built in Heddle together with the first real station.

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
3. **While reserved, held slots are shut** to hands, hoppers and pipes, both ways. A station may declare a slot `open` during work (fuel for a forge); shut is the default.
4. **A hopper sees a full, stuck slot.** For a shut slot the item handler gives back the whole stack on insert and nothing on extract; `getStackInSlot` still shows the contents, so comparators and Jade read true. Nothing is voided.
5. **The station asks; Heddle does not intercept.** No game event exists for a hopper and suite mods may not mixin the server, so the station's own item handler and its own click ask the hold before acting (`TouchKind.INSERT`, `EXTRACT`, `INTERACT`). A block that is not ours cannot be reserved.
6. **The process keeps running while reserved.** Iron cools while it is worked. A sequence that needs it to stand still says so (`process: "paused"`), and the station resumes from the moment of release.
7. **The player leaves** (distance, idle, death, logout, dimension): attended ends, reserved stays, slots stay shut, the process goes on. Coming back resumes.
8. **The work ends** (completed or failed): in one server tick Stint runs its outcomes, the station takes the results into its slots, the hold is released. What does not fit goes to the player, then to the ground.
9. **The station is broken:** the record ends as `TARGET_GONE`; the station drops its slots as they stand. Inputs a step already used are not given back, as today.
10. **After a crash** the two files may disagree. On load, or at the next touch, the station asks the holding service whether its key is still live, and releases the hold if not. A record whose station has no hold reserves again at its next act. Neither side repairs the other's file.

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
| Stint | Read and write a station only by named subject and outcome. Keep the tracing station's piece in one slot, `workpiece` |
| Smithing, bows | A station that only works while somebody plays needs none of this for a first build |
| Golems | Nothing yet; rule 2 and the missing `ServerPlayer` keep the door open |

## For the author to decide

1. **Half-done work, nobody there:** anyone may take it up (as every stint today; recommended), or only the one who began it, for some time.
2. **A half-worked piece that is no longer wanted:** break the station to get it back as it stands (recommended for a first build), or a way to call the work off by hand.
3. **Fuel during work:** hoppers may keep feeding a fire while somebody works at it (recommended), or everything is shut.

## Not decided here

Rooms, fields, how a process surfaces in EMI and Jade, and whether several players may work at one station at once (Stint holds one player per act-driven stint).
