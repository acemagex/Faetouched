# Spec 5: the author's second in-game round (B-034, 2026-11-19)

Builds on spec 4 (committed, or staged as `index-spec4` if its commit hasn't landed: build on the working tree either way).
Code: `minecraft/kubejs/server_scripts/faetouched_gases.js`, `minecraft/kubejs/startup_scripts/faetouched_gases.js`.
Rules: CLAUDE.md, `knowledge/lessons.md`, `.claude/rules/kubejs.md` (hidden methods, ambiguous overloads, startup globals,
**no `String.replace` with `$` in the replacement: use split/join**).

## The author's requests
1. Gas passing through permeable blocks stalls the same way it did before pressure, and it should pass through
   **arbitrarily many** permeable blocks.
2. Glimmermist souring (R5) should be **gradual**.
3. Hydrogen explosions should be about **twice as strong**.
4. The condensation rig chamber needs **two blocks of steam**, so the test reaches a full condensate cell and the water
   conversion.
5. Mixing must respect density: **the denser gas always ends on the bottom**, mixing or not.
6. **Condensate evaporates in the Nether.**

## Changes
1. **Permeable, any thickness, and no stall.**
   - Straight moves (rise/sink, sideways spread) skip any number of permeable cells in a row to the first non-permeable
     cell beyond, bounded only by a safety cap `GAS_PERMEABLE_MAX = 64` and the build height (replaces
     `GAS_PERMEABLE_REACH = 2`).
   - The pressure search treats permeable cells as passable (it may path through them, never targets them, and they count
     toward the visit cap), so a body under a permeable layer equalizes through it like through air.
   - The slope search may also look through permeable cells along its line (they don't hold gas: the step it takes still
     goes to a gas-holding cell).
   - Remove the "3 thick holds" expectation everywhere: rig permeable chambers test thicknesses 1, 2 and 5 (config list),
     all pass. Update gases.md.
2. **R5 gradual.** Instead of turning the whole glimmermist cell into miasma, each firing moves **one layer**: the
   glimmermist cell loses 1 layer and the touching bog miasma cell gains 1 (only if it has room; otherwise no firing).
   Chance stays 0.1 per check, with the retry requeue. Rule format: `result: { gas: 'bog_miasma', layers: 1, into:
   'partner' }` with `consume: 1` (a new `into: 'partner'` option, generic). Mass conserved. The miasma grows and keeps
   touching glimmermist, so souring still spreads, slowly.
3. **R2 doubled:** `powerPerLayer: 1.0`, `maxPower: 8`. Rig blast gaps and warnings derive from the rule's max reach
   (`round(maxPower * 1.3 / 0.75)` = 14) rather than the fixed 6, so `GAS_DEBUG_BLAST_GAP` becomes computed. Check the
   full rig still fits under `GAS_DEBUG_MAX_CELLS` with seven gases; if not, raise the cap only as far as needed and say
   so (or lay the reactions row out so the gap doesn't widen the whole box).
4. **R1 chamber with two cells of steam:** the partner map gets a per-rule `gasCells` (R1: 2). The rising layout becomes
   a column: G cells at (0,0) and (0,1), D at (0,2), the ice P at (1,2) on its support. After the break each steam cell in
   turn rises into D and turns into 4 condensate, which sinks through the steam by density swap; the two halves meet as
   one full cell at the bottom, which settles into water after 20 ticks. Test this end to end in the stub.
5. **Density beats mixing.** A mixing swap is allowed only if it doesn't put a denser gas directly above a less dense
   one (check both moved cells against the cells above and below them). With density swaps already on for every pair,
   the settled state then never has a lighter gas under a denser one. Add the scan after the queue drains: no
   lighter-under-denser vertical pair anywhere.
6. **Condensate evaporates in ultrawarm dimensions.** A condition rule type: `with: { condition: 'ultrawarm' }`
   (true in a dimension whose type is ultraWarm, the same check R1 uses). Rule R6: condensate in an ultrawarm dimension
   becomes steam at **1 condensate layer to 2 steam layers** (the inverse of R1). A cell holds one gas, so the whole
   cell converts at once: it becomes steam with `min(8, 2 * L)` layers, and any excess beyond 8 is placed by `gasAdd`
   around it. Chance 1 per check. Settling never runs in an ultrawarm
   dimension. The rig gets no chamber for R6 (it can't fake a dimension), so the partner map marks condition rules as
   skipped without a warning; the stub tests R6 directly.

## Tests
- Permeable: thickness 5 passes; a body under a 3-thick leaf roof with a full cell above the roof (the stall case) ends
  above the roof; the pressure search paths through permeable cells.
- R5: one layer per firing, mass conserved, souring still reaches the whole connected glimmermist eventually.
- R2: strength 1 per layer, max 8; rig gaps follow the reach; box under the cap (or the raised cap documented).
- R1 chamber: two steam cells end as one water source (and no steam left beyond rounding).
- Density over mixing: after the mixing chamber settles, no lighter-under-denser pair; a mutant without the check fails.
- R6: condensate in an ultrawarm level becomes steam at 1:2 (excess spilled), never settles; in the overworld nothing.
- Keep every existing check passing or update it with the reason; a mutant per new rule.

## Docs
gases.md (permeable unlimited, pressure through permeable, R5 gradual, R2 doubled, the R1 chamber, density over mixing,
R6, rig numbers), one log.md line. now.md is mine.

## Changes after the analyst's check and the author's answers (2026-11-18; override everything above)
Analyst's model and numbers: `analyst-gases5/` (findings.md, patch5.js, server5.js, startup5.js).
1. **Mixing is removed as a process** (the author: "Mixing doesn't need to be a process. If we decide specific gases
   should mix, that will be a conversion recipe"). Delete the mixing step, its constants (GAS_MIX_CHANCE, GAS_MIX_RANGE),
   its retry and its wake, the rig's mixing section and chambers, and its tests and mutants. Density swaps apply to every
   pair of different gases, so the denser gas always ends below. Drop spec change 5's bar. Keep the end-of-run scan for
   lighter-under-denser pairs as a regression check (no mutant needed). gases.md: say mixing was removed and why, and
   that combining gases is a reaction rule's job.
2. **Pressure through permeable:** the search crosses a permeable run in a straight line to the first non-permeable cell
   (at most GAS_PERMEABLE_MAX), never branching inside the run and never entering a permeable cell backward (down for a
   rising gas); each crossed cell counts as a visit. Tests: thicknesses 1, 2, 4 and 5 (and one deep run, e.g. 30) leave
   nothing behind, for a rising and a sinking gas.
3. **Density swap through permeable:** the swap looks through a permeable run like the straight move does; the end scan
   also checks pairs across permeable runs.
4. **R5, gradual and still spreading** (the author's choice): each firing consumes one glimmermist layer and places one
   bog miasma layer by `gasAdd` starting at the touching miasma cell (it fills that cell, then spills around it), so the
   miasma grows through the cloud layer by layer until the glimmermist is gone. Chance 0.1, retry requeue. A rule-format
   option such as `result: { gas: 'bog_miasma', layers: 1, at: 'partner' }` (placed by gasAdd from the partner cell).
   The rig partner: 1 layer of miasma. Test: in a full shared room, all glimmermist eventually sours, one layer per firing,
   mass conserved (glimmermist lost = miasma gained).
5. **R1 chamber:** cells (1,0) and (1,1) are shell glass (the ice and its support sit at the top beside D); with (1,0) as
   air the condensate splits 4/4 and never settles. Expect one water source about 42 ticks after the break.
6. **Rig size with R2 doubled:** with the mixing row gone, check the box again; if still over the cap, put the reactions
   row last inside `gasDebugPlan` and set the row gap to 2 (the analyst's 103x14x43 = 62,006 included the mixing row, so
   it should fit). Blast gaps derive from the rule's reach (14). Don't raise the cap unless it still doesn't fit; then say
   by how much.
7. **R6:** add a `condition` partner kind to the rule loader (today an unknown `with` entry is dropped silently, so R6
   would never fire); skip condition rules in the rig plan before `gasDebugPartner`, with no warning. Clamp the steam in the
   cell to 8 and spill the excess by gasAdd; excess with nowhere to go is lost (say so). The "never settles in ultrawarm"
   test switches R6 off to reach the settle gate.
8. Rig permeable thicknesses `[1, 2, 5]`; legends drop "should be held".
