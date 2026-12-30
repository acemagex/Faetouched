---
title: Cast & Branching Plotline
summary: Draft 8-character cast, Stages 1-4 narrative arc, 1-pattern exclusive-choice wiring, and contract-dissolution ending.
kind: proposal
status: draft
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/progression/contracts-and-choices.md
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/story/choice-matrix.md
  - knowledge/gameplay/story/merchant-and-delivery.md
  - knowledge/world/creatures/candidates.md
---

# Cast & Branching Plotline

> **Status:** Draft narrative framework (`F6`) fitting [Faetouched Vision](../../vision/pack-vision.md)'s four stages. **The author's own notes of 2026-12-14 ([word for word](../../../reference/research/2026-12-14-author-cast-and-places.md)) come first where they differ:** Oberon and Titania rule, the Seelie are the Overworld's nobility and give contracts from act 3, and the Unseelie are the Nether's, aggressive and not to be spoken with. The draft below still has two Unseelie patrons. Whether any Unseelie can be spoken with is open: "I'm undecided on the Unseelie" (the author, 2026-12-30), to be settled once content needs an answer. Names are editable suggestions; `[OUTLINE]` marks boundaries waiting on the author's progression outline. Some choice pairs (`C5`, `C9`) are broken by mod stations that are disabled or are to be, and are left flagged in [Choice Matrix](choice-matrix.md) for future plotline readjustment (author call, 2026-12-20).

## The Cast

Two rival courts follow the vision's candidate framing of the Nether as Unseelie lands and the End as the Veil's thin edge. See [Folklore Cast Candidates](../../world/creatures/candidates.md) for creature-design inspiration for each character.

| Character | Stage | Court | Wants from Player | Offers / Sells to Player |
|---|---|---|---|---|
| **The Merchant** | 2 | Neither (sells to both) | Engineered goods & local products to trade with other fae | Purchases player goods AND sells human-world trinkets & components **`[OUTLINE: which]`** |
| **The Rootwarden** *(keeper of the old wood)* | 3 | Seelie | Tools and frames that do not offend the trees | `twilightforest:steeleaf_ingot` (living metal) |
| **The Pale Huntsman** *(master of the winter hunt)* | 3 | Unseelie | Arms and traps for his riders | `twilightforest:knightmetal_ingot`, later `twilightforest:arctic_fur` |
| **The Glasswright** *(reader of the Veil)* | 3 | Seelie | Lenses by the crate and optical work | `betterend:amber_gem`, `betterend:aurora_crystal` *(formerly also `infusion_pedestal`, which is to be disabled; plotline to readjust)* |
| **The Ember Countess** *(of the burning lands)* | 3 | Unseelie | Clockwork toys for a bored court | `betternether:nether_ruby`, later `twilightforest:fiery_ingot` |
| **The Dowager Apothecary** *(older than both courts)* | 3–4 | Neither | Medicine in bulk (sells to whoever pays) | `betternether:agave_medicine` and `betternether:herbal_medicine` lore |
| **The Queen** | 4 | Crown | Win the war by outlasting it: medicine, rations, fortifications | Freedom, contract dissolution, and largest factory modules |
| **The King** | 4 | Crown | Win the war quickly: weapons and war machines | Freedom, contract dissolution, and largest factory modules |

- Many noble payments draw on Twilight Forest materials that have no source now the Twilight portal is closed ([Dimensions](../../world/worldgen/dimensions.md)), making contracts valuable. *(Note: Twilight biomes rebuilt in the Overworld still provide some raw items unless gated; no Twilight animals spawn there yet.)*
- The enemy in the Stage 4 war is **`[OUTLINE: who the war is against]`**; nothing in the choice structure depends on that yet, though closing text will.

## One-Pattern Choice Wiring

Every choice point (`C1–C10` in [Choice Matrix](choice-matrix.md)) uses the same five-step wiring from [Contracts & Exclusive Choices](../progression/contracts-and-choices.md):

1. **Fork (`M1`):** An offer quest with `max_completable_dependents: 1` leads to two patron quests; completing one excludes the other.
2. **Patron seal (`M4`):** Each patron's recipe set requires a `faetouched:` seal item (not yet registered; needs author art/placeholder), carrying the lock cleanly into Create and [Multiblocked2](../factories.md) recipes.
3. **Seal delivery:** Either **handed out** directly as a quest item reward (independent of the `astages_ftbquests` Part 0 test) or **crafted** via an `M3`-locked recipe unlocked by `M2` stage grant.
4. **Convergence:** The next story quest requires `"one completed"` across both patron quests so either side continues the arc.
5. **Core fairness rule:** No stage goal may require an item reachable by only one side of a fork — each pair offers two alternative routes to an equivalent capability or contract payment. Seals and stage locks sit in technical recipes only: decoration, survival tools and armour carry none, so a builder can ignore every noble and get cloth, glass and gems by trade or from a friend.

## Stage-by-Stage Narrative Arc

### Stage 1: Survival
No fae speak to the player and no choices occur. The stranded engineer learns the realm's coal-less materials and early machinery alone. **`[OUTLINE: milestone that ends Stage 1 and draws the Merchant's attention.]`**

### Stage 2: The Merchant
Fascinated by human engineering, the Merchant establishes two-way trade — buying the player's local/engineered goods and selling human-world trinkets and components — while introducing the nobles by reputation.
- **C1 (The First Crate):** He can ferry one category of human-world components on his earliest runs and asks which.
- **C2 (What Keeps on the Road):** He backs one preservation route for long-distance trade goods.
- Ends when a curious noble asks to meet the maker behind the Merchant's goods. **`[OUTLINE: Stage 3 gate.]`**

### Stage 3: The Nobility
Rival pairs (Seelie vs Unseelie) compete for the player's factory output; accepting one patron's contract locks out their rival, while the Dowager deals strictly for herself.
- **C3 (Wood or Hunt):** Rootwarden vs Pale Huntsman for metal goods and noble metals.
- **C4 (Glass or Ember):** Glasswright vs Ember Countess for lenses vs jewel bearings.
- **C5 (What a Noble Teaches):** Two nobles offer competing arcane workings *(one original machine is disabled, the other is to be — pending readjustment)*.
- **C6 (What the Court Wears):** Court wedding (or its collapse) demands bulk cloth from one side.
- **C7 (The Dowager's Licence):** She licenses one of two medicines to keep the player bargaining.
- Ends when the player builds automated selling technology **`[OUTLINE: what technology]`** (historical unlock point for [Stock Demand](../economy.md)), drawing the Crown's attention.

### Stage 4: The War & The Ending
The Queen and King offer passage home and dissolution of every contract once victory is assured, though they disagree on strategy.
- **C8 (Season of the Campaign):** Winter vs Fire campaign — deliberately brings back whichever noble (Huntsman or Countess) the player spurned in **C3** or **C4** (narrative callback only; never locks out either choice in C8).
- **C9 (Expedition to the Veil's Edge):** Competing rare-metal expeditions *(Terminite side's `end_stone_smelter` is to be disabled — pending readjustment)*.
- **C10 (The Crown's Quarrel):** The largest war module — the Queen's endurance line or the King's weapons line.

**Contract-Dissolution Ending (`M7`):** Delivering the C10 war order wins the war and dissolves every fae contract. In-story, exclusivity was each patron's price — with every contract dissolved, no patron can forbid anything. The final quest grants every unheld seal and path stage (`M7`), then the player claims their freedom and chooses to stay. An optional non-gating flourish can vary closing text by whether Seelie or Unseelie patrons were favored more often.

**Ideas for the open slots,** from the profession design that was set aside: a lantern lit at the bog's edge draws the Merchant (end of Stage 1); a noble hears of the Merchant's first order (Stage 3 gate); the machine that sells goods unattended opens the market. [Stage Gating](../progression/stage-gating.md) has another for the first: a washed-ore batch and a working fan.

## Open Narrative Questions

1. Keep the two-court split (Seelie vs Unseelie under the Crown) or make nobles independent rivals?
2. Are the Queen and King at odds (as drafted) or unified in one voice?
3. Who is the Stage 4 war fought against (needed for closing text)?
4. Target choice count for a first playthrough: a 4-choice MVP (`C2`, `C3`, `C4`, `C10`) or a fuller 10-choice web?
5. Should a spurned noble react with hostility/price penalties, or is losing their recipe set the entire consequence?
6. One seal per side (`20` items, clearest in EMI) or one per patron (`8` items, less art and stronger story)? Consumed per craft or kept as a key?

## Sources

- Refactored from archived [branching-plotline.md](../../archive/proposals/branching-plotline.md) (F6, 2026-11-12; updated 2026-12-20 per author rulings on removed stations and Merchant's dual buy/sell role).
