---
type: Pack System
title: Stock Demand
description: A rotating market that asks for goods and pays currency for them, with prices that fall as an item is oversupplied; the market proposal (F2) shows it can be built from installed mods, a KubeJS intake block paying into Numismatics accounts, awaiting the author's verdict.
tags: [economy]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:27:01Z }
sources:
  - id: market
    resource: /proposals/stock-demand-market.md
    title: The market, defined and buildable (Fable week F2), read in the installed jars 2026-11-12
---

# Goal

Give production a purpose beyond progression. The market regularly asks for specific goods, and players earn currency by filling those orders. It belongs to the engineer track: nothing on the builder track should depend on it (see [the vision](/design/vision.md)).

# Design

| Part | Intent |
|---|---|
| Demand pool | One data file: candidate goods, weights, quantities, prices, the stage that unlocks each |
| Rotation | Demands change on a fixed schedule that everyone sees alike and a restart can't reroll |
| Hand-in | Simple by hand at first; an automated intake fed by factories later |
| Rewards | The pack's currency |
| Display | Something readable at a glance; a physical board in the world eventually |
| Saturation | Each delivery lowers that good's price for the period, so players diversify |

# The rate ratchet (author's idea, 2026-10-24)

Players will try to fake production, for example by stockpiling an item and feeding it in slowly. That can't be fully prevented and doesn't need to be. Instead the market measures sustained throughput:

- The market accepts at most X items per second of a good.
- When that rate is held for a set time, the acceptance rate and the payout rate both step up, and that becomes the new baseline.
- If deliveries ever fall below the current baseline, the market resets to step 1.

Proposed reading (Claude, not yet confirmed): a stockpile only buys time, since each step raises the rate until a buffer runs dry, so only real production holds a high step. Flat one-off deliveries (research, the merchant's and nobles' requests) could be a separate system of FTB Quests quests (see [contracts](/systems/contracts.md)).

# Implementation candidates

Not decided. [The market proposal](/proposals/stock-demand-market.md) (F2) specifies every mechanic against the installed jars and awaits the author's verdict:[^market]

- Currency: [Numismatics](/archive/mods-legacy/numismatics.md) coins (installed), paid into a player's bank account by the script with `/numismatics pay`.
- Rotation and pricing: a [KubeJS](/mods/kubejs.md) server script seeded by world seed and a period clock. Early planning said the day number; the proposal recommends overworld game time instead, since a bed advances the day counter and would reroll the market (a question for the author).[^market]
- Hand-in: a KubeJS block with an inventory as the intake, filled by hand or by factory; an intake built from the [factories](/systems/factories.md) system is the alternative the proposal weighs (an MMR machine there; Multiblocked2 since 2026-11-20). Numismatics Vendors trade with a player's hand only, so they suit by-hand trade, not factories.
- Ruled out (the author, 2026-10-24): Create 6's stock keeper and shop blocks, which are storage logistics, not demand tracking, so they don't give Stock Demand's economy.

# Open questions

- Shared demands for everyone, or per player?
- Does a period reset at a real-world time or every in-game day?
- Rewards beyond currency? (FTB Quests' Currency reward has no provider for Numismatics, so a quest pays coins as an item or a command reward.)[^market]
- Ratchet tuning: step size, how long a rate must hold, and whether one ratchet runs per good or per market. The proposal recommends a flat price with a rising cap, a one-step fall and a reset on gaps, as questions for the author.[^market]

Answered by the market proposal (2026-11-13, jars read 2026-11-12):[^market]

- Numismatics Vendors can buy from players (a buy mode), but only from a player's hand; their price can be set from code (`setPrice` is public, not tried).
- Numismatics Utils adds a bank meter and a portable terminal, nothing a market can use.
- Deliveries are counted by a KubeJS intake block: `BlockEvents.blockEntityTick` fires for it every 20 ticks and the script takes what the rules accept; estimated well under a millisecond a tick for dozens of intakes, not yet measured.

[^market]: [The market, defined and buildable](/proposals/stock-demand-market.md): "The short version", the mechanics table, "Currency: what Numismatics gives" and "Tick cost of counting", "Options for the open decisions" (the period clock, the ratchet), with their sources (the Numismatics, Numismatics Utils, KubeJS and FTB Quests jars, and the stack limits report).
