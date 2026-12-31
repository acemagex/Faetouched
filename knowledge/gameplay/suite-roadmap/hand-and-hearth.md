---
title: Hand and Hearth (Planned Phase 3b/4 Mod)
summary: Interactive and unloaded world-process block mod (handandhearth): ADR 0013 MBD2 boundary, core and all four kinds of block built, Tailor first client, hand stations.
kind: proposal
status: draft
updated: 2026-12-31
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
  - knowledge/gameplay/suite-roadmap/index.md
  - suite/handandhearth/docs/core.md
  - suite/handandhearth/docs/stack.md
  - suite/handandhearth/docs/surface.md
  - suite/handandhearth/docs/vessel.md
  - suite/handandhearth/docs/site.md
  - suite/handandhearth/docs/scripts-and-viewers.md
relates_to:
  - knowledge/gameplay/factories.md
  - knowledge/gameplay/textiles.md
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Hand and Hearth (Planned Phase 3b/4 Mod)

**Mod ID:** `handandhearth`, in `suite/handandhearth/`. **Built:** the core, its data files, the four kinds of block, scripts and viewers ([docs](../../../suite/handandhearth/docs/index.md)). **Planned:** everything else on this page. The mod is in the game.

## Capability Boundaries

1. **Against [Multiblocked2](../factories.md) ([ADR 0013](../../decisions/0013-factories-use-mbd2.md)):** Any machine that is **recipe-shaped and only needs to run while chunk-loaded** uses Multiblocked2 (regardless of size — including animated textile scutchers, hacklers, fulling mills, and Jacquard looms). **`Hand and Hearth` exists exclusively for what MBD2 cannot do:** blocks with multiple clickable parts/hitboxes, player-read physical states, or progression while unloaded.
2. **Against [Stint](../../technical/suite-bridges/suite-stint.md):** *"Does anything happen while nobody is there?"* A stint is an active, player-driven scored sequence on any target; a `Hand and Hearth` host persists, progresses unattended, and can be automated. A timed window the player may walk away from belongs to `Hand and Hearth` (which writes the resulting Qualia); continuous hands-on attention belongs to `Stint` (which may target a `Hand and Hearth` station in Phase 4).

## Architecture & Four Data-Declared Host Kinds

Blocks use non-ticking block entities settled on chunk load or player/hopper interaction (proven registerable from KubeJS `createCustom` in Phase 0 spike `C1`), declaring geometry/IDs at startup while reloading stages, rates, and rules cleanly:

- **Event-stepping unloaded simulation (built):** the core steps from event to event across elapsed time, with **doses accumulated inside windows** (`too little`, `right`, `too much`) and many timers on one shared pool ([the core](../../../suite/handandhearth/docs/core.md)).
- **Work is safe while nobody is there (built):** the author's "Only if set" (2026-12-25). Time away spoils nothing unless the process file says `"spoils_away": true`: a dose that could go over its window [stops halfway through it](../../../suite/handandhearth/docs/core.md) and waits for whoever comes back.
- **Hands alone, where a file says so (built):** `"machines": false` in a [station file](../../../suite/handandhearth/docs/data-formats.md) shuts out hoppers, pipes and deployers. The author's "Only stock" for the first machines (2026-12-24) is then a pack's data: a station whose work is a finished thing gets that line.
- **A golem's hands count as a player's (the author, 2026-12-30; not built):** also at stations that shut out machines, the finest grade included. A golem repeats what a player did there, and is never better than that recording. Today a station takes every stand-in player for a machine.
- **Work that gives off a gas (built):** a dose may be a gas (`gives_off` in a [process file](../../../suite/handandhearth/docs/data-formats.md)). It leaves above the station, or above the water it stands in, through Heddle's medium, so [Effluvia](effluvia.md) runs it from there; what cannot get out gathers and spoils the work.
- **No chunk is held for gas, and flax needs none:** gas flows only where the game ticks, so a process that gives some off says `"away": "waits"`. It stands still while nobody is near and goes on when somebody comes back: nothing spoils, which is the author's rule for time away, and no farm keeps chunks loaded. A mode that asks for a Heddle [chunk hold](../../../suite/heddle/docs/chunk-holds.md) is not built; it is for work that has to go on in live gas with nobody there, if any ever does.
- **Four generic host block kinds:**
  1. **Layered stack ([built](../../../suite/handandhearth/docs/stack.md)):** Real per-layer collision/visual height (1–8 layers), shear/tool harvesting, direct machine handoff (Tailor fibre layers, Carpenter seasoning stacks, Alchemy salt pans).
  2. **Slotted surface ([built](../../../suite/handandhearth/docs/surface.md)):** Multi-hitbox clickable slots with independent timers and visible props/renderers (Tailor 16-slot moon-moth bamboo frame, drying/tempering beds).
  3. **Vessel ([built](../../../suite/handandhearth/docs/vessel.md)):** Sealed or watched containers tracking heat/contents/colour stages over time (flax retting vat, cementation chest, Alchemy Great Work 4-colour vessel, Carpenter casks/vats).
  4. **Process site ([built](../../../suite/handandhearth/docs/site.md)):** Interactive stations and world-placed anchors (underwater fae clam host, hand spinning wheel, annealing bed, quench trough, grindstone, drawing circle).
- **A station in a rule ([built](../../../suite/handandhearth/docs/surface.md)):** the Heddle condition `handandhearth:station` says whether a place holds this station, with so much in a pool or a free place. A creature's tree finds its station with it, through Instinct's `spot`: a moon moth seeks a leaf-lined frame so. A brownie that seeks a worn tool can use the same rule.

## Phased Delivery & Pack Clients

- **Phase 3b (Core + Tailor first client):** Builds the event-stepping engine, all 4 host block kinds, interaction tables, Qualia carry rules in processes, work that gives off gas, and ships [Textiles](../textiles.md)' interactive stages (alongside MBD2 kinetic textile machines and the [Create Compatibility Mod](deferred-and-compat.md)). Includes two author play stops (first hand-worked block, and stack/recipe clarity at chain end).
- **Phase 4 (Hand stations + Metallurgy, Smithing, Alchemy, Carpentry):** Adds the **station-as-Stint-target contract** (reserve station → read Heddle quantity → write outcome back into station) plus deferred Heddle rooms & fields, powering [Pack Craft Designs](../professions/craft-designs.md): tempering beds, quench troughs, annealing beds, cementation chests, seasoning sheds (*"roofed and airy"*), Iron Shadow cold-iron fields, and Alchemy vessels/salt pans.

## Deferred Heddle Prerequisites

Services designed on paper in the gameplan and scheduled for Heddle only when `Hand and Hearth` needs them:

- **Station hold & station-stint contract:** Reserves a station against hoppers and other players while a Stint runs on it, reading/writing station slots through Heddle quantities and outcomes.
- **Rooms & spatial fields (Phase 4):** Capped flood-fill room detection (*roofed & airy*) and spatial fields (`Iron Shadow`, hearth warmth, ward reach).

## In EMI and Jade

EMI has a page for each process at each station, with every stage's time window, conditions and what it becomes. Jade tells pools and levels; how a piece stands is read on the piece itself ([scripts and viewers](../../../suite/handandhearth/docs/scripts-and-viewers.md)).

## Sources

- Extracted from archived [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md) and [systems-suite-components.md](../../archive/proposals/systems-suite-components.md); aligned with [ADR 0013](../../decisions/0013-factories-use-mbd2.md).
