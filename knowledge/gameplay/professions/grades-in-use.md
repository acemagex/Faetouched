---
title: Grades in Use
summary: Design for what a grade does once an item has it, starting with a vein's Cut: cleaner tin smelts sooner and gives more metal when crushed.
kind: proposal
status: draft
date: 2026-12-24
updated: 2026-12-24
covers:
  - minecraft/kubejs/server_scripts/faetouched_ore_cut.js
depends_on:
  - knowledge/gameplay/materials/metals-and-ores.md
  - suite/qualia/docs/recipes.md
relates_to:
  - knowledge/gameplay/professions/vein-by-ear.md
  - knowledge/gameplay/professions/reusable-patterns.md
  - knowledge/gameplay/professions/grades-by-craft.md
---

# Grades in Use

Crafts and veins give items grades. The author picked the first to count: a vein's **Cut** (2026-12-24). It is built for tin (`faetouched_ore_cut.js`); no other grade is read yet. **Every number here is a placeholder;** content and amounts are the author's.

## What a Cut of Ore Does

Raw tin from a deepslate vein is cut `rough`, `fair` or `clean`, by how well the vein was worked. A cleaner cut holds less waste rock. One reason gives two effects:

| Cut | In a furnace | In a blast furnace | Under crushing wheels |
|---|---|---|---|
| **Rough**, and all plain tin | 1 ingot in 10 s | 1 ingot in 5 s | 1 crushed tin |
| **Fair** | 1 ingot in 8 s | 1 ingot in 4 s | 1, and a 20% chance of another |
| **Clean** | 1 ingot in 5 s | 1 ingot in 2.5 s | 1, and a 50% chance of another |

- **Rough is exactly what tin gives today.** No cut ever gives less, so the [Builder's Floor](../enchanting-and-mining.md#ore-veins-builders-floor--b-236-redesign) holds: a player who only wants tin loses nothing by working a vein badly.
- **It counts from the first furnace.** The furnace makes only one kind of result, in one slot, so there the cut saves time and fuel. Extra metal waits for the crushing wheels, which can give a second result.
- **The grade is spent there.** Crushed tin and ingots carry no Cut, so they all stack together.
- **Other crafts** have [a page of their own](grades-by-craft.md).
- **Richness does nothing yet.** It is rolled, not earned, so it is a separate question.

## Where Each Cut Comes From

| Source | Cut |
|---|---|
| Deepslate vein, worked by hand | By the work: the spikes and the chiselling today, the wedges too once [the vein by ear](vein-by-ear.md) is live |
| Stone vein | Rough, until its one blow by ear is built |
| Loose tin ore | Rough |
| Drilled tin, once a drill gives any | Rough at first |

**Machines** ([the settled rule](reusable-patterns.md#machines-and-handwork-settled)): furnaces and crushing wheels take every cut, by hand or by hopper. Whether a machine may one day work a vein, and which upgrades would lift its cut, is **not picked yet**.

## What It Uses

- Qualia's recipe ingredient, already in the pack. Each of the three recipe kinds is written once for each cut, with the test `exactly`, so no tin matches two recipes and none matches zero.
- Create's own recipe for crushing raw tin takes any cut, so the pack's three replace it. The pack's two recipes for cooking raw tin are replaced the same way.
- The numbers sit in one table at the top of the script.
- No mod needs a change, and Stint's new versions are not needed: the live deepslate vein writes Cut already.

## Limits

- Tin merges only with tin of the same Cut **and** the same Richness, a number drawn for each vein. So tin from several veins takes several slots, as it does today. Sorting it needs a filter that reads grades; a mixed line still works, since every cut has a recipe.
- Create's fans smelt at the fan's own speed, so a cut changes nothing there.
- The recipe viewer shows three recipes where there was one, each with the cut it wants.

## Questions for the Author

1. **Where does the cut count?** A: in the furnace and under the crushing wheels, as above (recommended). B: the vein itself pays extra raw tin at once, and the tin carries no grade. C: the cut passes on to the ingot, and counts in what is made of it.
2. **Is extra metal the right reward for a clean cut?** A: yes, with the time saved (recommended). B: only time saved, no extra metal.
3. **Does the same rule hold for later ores with a hand-worked vein?** A: yes, one rule for every ore, with numbers for each (recommended). B: each ore gets an effect of its own.
