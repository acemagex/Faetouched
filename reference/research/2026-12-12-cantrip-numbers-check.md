# Cantrip's vertical slice: an analyst's check of the numbers and loops (B-148)

Written by an analyst subagent (claude-code/claude-opus-5-5) on 2026-12-12. It checks section 5 of [Cantrip's contract](../../knowledge/apis/suite-cantrip.md) on task/B-148 against the contract's own rules (2.3, 2.4, 2.7, 2.9, 2.10). When it was read, the contract was not yet committed: it was an untracked file in the task/B-148 working tree (git blob `69b32d12`, 97,759 bytes, `generated` 2026-12-13T01:15:53Z). If section 5 has changed since, recheck the rows the change touches.

## In short

- **Most of 5.5's arithmetic holds.** All of the resistance table checks out, as do the casts to kill for S1 to S4, the full bar of 72 and the count of designs (16 of 36). Four statements are wrong: S5 against E2, "no single base spell answers all three", the "biggest cast" row that carries T3, and "a gem that adds a type roughly doubles a spell". Two smaller errors are the formula order in the G2 row and the sword's "against armour". Three rules that the slice's numbers depend on are contradicted or left open elsewhere in the contract: the cadence key (2.4 step 2), G3's `include_free` (2.9), and whether a free cast is checked for cooldown (3.3). Details are in section 1.
- **E2 dies in 1.75 s,** under the contract's 2 s line for a runaway. S2+G4 at 0 and 15 ticks, S3+G2 at 25 and S2+G4 at 35 deal 15 + 15 + 17 + 15 = 62, with T2 worn. 36 of the 1,128 candidate loadouts searched do this. It comes from the tempo, not from anything compounding, but by the contract's own test it fails.
- **Nothing compounds.** Every multiplication in the engine runs once per hit. The biggest counts that multiply a cast are G1's 3 bolts and G2's 2 elements, and they never meet: one gem per slot. G2 with T1 makes T1 count twice on that spell. That is linear and capped at two hits per added type.
- **Every chain in the slice is bounded,** and with the contract's defaults no chain goes past depth 1. Only G3's chain can feed itself, and only if its trigger sets `include_free: true`. Then one paid S2 kills a crowd of 30 with 30 free lines. The root budget of 48 binds only in crowds of about 50 or more. The guards miss two paths, neither in the slice: the death of a summon, and `cantrip:hurt`. Neither carries the depth of the hit behind it.
- **The slice is not useless, but leans trivial.** Every pen falls to many loadouts. S2 alone answers all three pens, and one cast clears the swarm for most sensible builds. Because damage rounds up, T3's −10% costs nothing on most spells.
- **Suggested changes:** G4 on S2, cooldown −15 to −10; T3, damage −10% to −20%; E3, health 10 to 12. Also, G3's trigger should state `include_free: false`.
- **Ceilings for M2a's test** (section 6): one hit ≤ 20; one paid cast on one target ≤ 36 for its burst and ≤ 48 over its whole life, minions counted apart; max charges 18; free actions per root ≤ 12, with no root-budget drops. Add an exact oracle for the arithmetic, because the slice's trinkets cannot show compounding.

## How this was checked, and what was assumed

The figures below were worked by hand from the rules as written, and with a small scratch simulator. The simulator does whole-number arithmetic, keeps the game's health in 32-bit floats, and searches every order of casts for the fastest kill and for the fewest charges. It is in `C:\Users\Ace\AppData\Local\Temp\claude\s\169121061957\scratchpad\analyst-numbers\` (`sim.js`, and `run1.js` to `run7.js` with their outputs), outside the repository.

- **Armour** applies to Physical only (2.1). The formula is the pack's own, read from Apothic Attributes 2.11.0's `ALCombatRules` and from `minecraft/config/apotheosis/apothic_attributes.cfg`: damage × a/(a + armour), with a = 10 below 20 damage, and no rounding. So 4 Physical against armour 2 lands 3.333, and 6 lands 5.
- **Rounding.** Stats follow 2.3: base × (100 + Σ%)/100 + Σflat, rounded up. Hits follow 2.4 step 4: ⌈amount × (100 − r)/100⌉. Step 5 does nothing in the slice, since no boon adds a pre-hit percent.
- **Tempo.** At most one paid cast every 10 ticks (the recovery), plus each spell's cooldown. Lines and bursts land on the tick of the cast. Bolt flight is ignored: S1 at speed 1.5 takes about 5 ticks over 8 blocks, so add that where the killing hit is a bolt. Triggered actions run at the end of the tick, and their own triggers at the end of the next one.
- **No recharge during a fight.** The workhorse profile refills only out of combat, and the heavy profile never refills on time.
- **Zones** first pulse 20 ticks after the cast: 160 ticks give 8 pulses, 220 give 11.
- **Minions** first hit 20 ticks after the cast, then once every 20 ticks (the game's melee goal), so at most 20 hits in a life of 400 ticks. Their hits are taken as Cantrip Physical hits (gap 5 below), and enemies are taken not to fight back.
- **Burning** pulses every 20 ticks from its first stack, 1 Fire for each live stack. A stack lives 60 ticks, which is 3 pulses. A pulse is taken as one hit of N; where five hits of 1 would change a result, both are shown.
- **Geometry.** G1's three bolts all meet one target only at close range: a spread of 8° parts them by about 0.14 blocks per block flown, so beyond about 3 blocks only one bolt hits a target 0.6 wide. For the swarm (six within a 3-block radius): a burst of radius 3 or more at the centre hits all six, a burst of radius 2 hits three, a line crosses two, and each of G1's bolts hits a different member.
- **Order within `on_hit`:** damage first, then the status, so a hit that kills applies no chill.

## 1. Section 5.5 against the rules

**Table 1: damage a hit lands, after resistance.** Every figure is right under the ceiling rule.

| Hit | E1 | E2 | E3 | Working |
|---|---|---|---|---|
| S1, 6 Fire | 6 | 3 | 8 | E2: ⌈6 × 0.5⌉ = 3; E3: ⌈6 × 1.25⌉ = ⌈7.5⌉ = 8 |
| S2, 10 Lightning | 10 | 15 | 10 | E2: ⌈10 × 1.5⌉ = 15 |
| S3, 7 Ice | 7 | 4 | 7 | E2: ⌈3.5⌉ = 4 |
| S4, 3 Poison | 3 | 0 | 0 | in the slice Poison's default is 100, and only K1 opts in |
| S5's minion, 4 Physical | 3.333 (the page says "about 3") | 2 | 4 | E1: 4 × 10/12, and health keeps the fraction; E2: ⌈4 × 0.5⌉ = 2 |

**Table 2: casts to kill.**

| Cell | The page | By the rules | Verdict |
|---|---|---|---|
| S1 on E1 / E2 / E3 | 4 of 12 / 20, not enough (36) / 2 each, 12 | the same | right |
| S2 on E1 / E2 / E3 | 2 / 4 of 6 over 90 ticks / 1 per member struck | the same (casts at 0, 30, 60, 90) | right |
| S3 on E1 / E2 / E3 | 3 of 5 / 15, not enough / 2 | the same | right |
| S4 on E1 / E2 / E3 | 7 pulses / immune / immune | the same (8 pulses a zone) | right |
| S5 on E1 | 7 minion hits | 7, but only through float rounding: six hits of 3.3333333 leave 0.0000005 health | right, on a knife edge |
| S5 on E2 | "30 hits: one minion's whole 20 s life" | 30 hits are needed, but one minion lands at most 20 in its 400-tick life (40 of 60). E2 takes one and a half minion lives: three casts together kill it in about 11 s, or G1's two minions from one cast in about 15 s | **wrong** |
| S5 on E3 | 3 hits each | the same (18 for all six) | right |

**The prose under table 2.**

- "So no single base spell answers all three" is **wrong**. Base S2 answers each pen from a full bar. It kills E1 in 2 casts and E2 in 4 of its 6. The swarm takes 3 casts when each line crosses two members, and 6 (exactly the bar) at worst. E2 is weak to Lightning, and E3's 10 health is exactly S2's 10.
- "A full bar of S1 deals 72, a little more than seven seconds of an iron sword" is right: 72 / 9.6 = 7.5 s. Spending the bar takes 110 ticks.
- The opening of section 5 says the sword lands "near 9.6 a second, against armour". 9.6 is the figure before armour: against E1's armour 2 a sword lands 5 a hit, 8 a second. A minor error.

**Table 3: the biggest single casts.**

| Row | The page | By the rules | Verdict |
|---|---|---|---|
| S1+G1+T1+T3 | ⌈6 × 1.15⌉ = 7 a bolt, 21 | 7 a bolt, 21, but this is not the biggest cast. T3's −10% costs a point here, and **S1+G1+T1 is ⌈7.5⌉ = 8 a bolt, 24** (30 against E3's Fire −25) | arithmetic right; **wrong** as the maximum |
| S1+G2+T1 | ⌈6 × 1.25⌉ − 2 = 6 Fire and 6 Ice, 12 | 2.3 rounds after the flat: ⌈6 × 1.25 − 2⌉ = ⌈5.5⌉ = 6. The value is the same, because a whole-number flat passes through the ceiling unchanged; a fractional flat (a Heddle quantity) would not | value right; formula order **wrong** |
| its note, "a gem that adds a type roughly doubles a spell" | | At base it adds a third on S1 (4 + 4 against 6) and 43% on S3 (5 + 5 against 7); with T1 it adds half (12 against 8). It nears double only as percent bonuses grow, because G2's −2 is flat. Against a weakness to the added element it is far more: S3+G2 lands 3 + 8 = 11 on E2, where S3 lands 4 | **overstated** |
| S1+G5 | 6, then 5 stacks at most, 5 Fire a second while kept up | right. Keeping 5 stacks needs a cast at least every 12 ticks, and the recovery of 10 allows it | right |
| S2+G3 against E3 | each kill a free S2 at depth 1, and so on; at most 48 | depends on gaps 2 and 3 below; with the contract's defaults the chain stops at depth 1 | **rests on data not stated** |
| S3+G2+T2 | 5 Ice + 5 Lightning, chill, then 4 Lightning on each fresh chill | right on E1 (14) and E2 (3 + 8 + 6 = 17). On E3, 5 + 5 kills every member before the chill lands, so T2 never fires there | right, with that note |

**Rule gaps that the figures in 5.5 depend on.** These are not arithmetic errors, but the figures above hold only once each is settled.

1. **2.4 step 2 contradicts G1 and G2.** It says "the same piece of the same cast hits the same target at most once per its pulse window (a bolt or a line once)". As written, that drops G1's second and third bolt on one target (7 or 8 instead of 21 or 24) and G2's second element (6 Fire instead of 12), while 2.12 says "a three-bolt gem lands three hits". Fix: key the cadence on the cast, the piece, the projectile's index and the element.
2. **G3's chain needs `include_free: true`, which 5.2 does not state.** Under 2.9's default of `false`, a kill by the free S2 does not set G3 off again, so the "and so on" of the table and of loop 1 never happens: the chain is one generation. A recommendation is in section 4.
3. **A free cast must skip the readiness checks.** 3.3 sends a trigger's free cast to "the same server method" and says the server "re-checks everything (2.8 step 8)". The paid S2 has just started its 30-tick cooldown and the 10-tick recovery, so a re-checked free S2 is refused and G3 never fires. 2.9 should say that a free cast ignores charges, cooldown and recovery, and whether it needs the staff in hand.
4. **Loop 2 (T2 with G5 on S4) assumes that a status applied by a periodic pulse is not periodic to triggers.** 2.9 marks periodic hits only. If the mark carries over to `status_applied`, T2 never fires from a zone.
5. **S5's figures assume a minion's attack is a Cantrip Physical hit through 2.4,** carrying the summon's record, with `minion_damage` as its amount. If it is the game's own mob attack instead, E2's Physical 50 does not apply (4 a hit, so 15 hits), Apothic Attributes' 5% critical strike does, and the kill fires no `cantrip:kill`.
6. **Burning's `per_stack: true` must mean one hit of amount × stacks.** Five hits of 1 would ignore any resistance below 100, since ⌈1 × 0.5⌉ = 1. This decides whether S1+G5 kills E2 from a bar: with one hit per pulse, 12 casts deal 54 of 60 and fail; with five hits, 68 and it passes at 6.0 s.

## 2. Time to kill, and charges spent

Each pen is fought alone, from a full bar. Time runs from the first cast to the killing hit, at 20 ticks a second. "Cannot" means a full bar does not kill. The fastest order the search found is given, and the cheapest in charges where it differs.

**Each spell with its best designed gem, no trinkets:**

| Spell | E1 (20, armour 2) | E2 (60) | E3 (six of 10) |
|---|---|---|---|
| S1 | G1 at close range: 2 casts, 10 ticks. At range, G2 or G5: 3 casts, 20 ticks. Base: 4 casts, 30 | G1 at close range: 7 casts, 60 ticks. Every other gem cannot: base deals 36, G2 48, G4 48, G5 54 (or 68 and a kill at 120 ticks if pulses are hits of 1) | G1: 4 casts, 30 ticks. G5: 6 casts, 70 ticks (the burning pulse finishes each member: ⌈1 × 1.25⌉ = 2). Base: 12 casts, 110 |
| S2 | G4: 2 casts, 15 ticks | G4: 4 casts, 45 ticks (base: 4 casts, 90) | G3: 1 cast, the same tick (2 kills, then 2 free lines kill 4 more). G4: 3 casts, 30 ticks |
| S3 | G2: 2 casts, 40 ticks (exactly 20) | cannot with any gem (G2: 11 a cast, 55 of 60; G4: 28) | G2: 1 cast. Base: 2 casts, 40 ticks |
| S4 | any gem: 1 cast, 140 ticks (two zones: 2 casts, 100) | cannot (immune) | cannot (immune) |
| S5 | G1: 3 casts, 40 ticks; or 1 cast, 80 ticks | G1: 3 casts, 120 ticks; or 1 cast, 300. Base: 3 casts, 220 | G1: 3 casts, 80 ticks; or 1 cast, 180 |
| S6 | G6: 4 casts, 180 ticks | cannot (G6 deals 30) | cannot (a radius-2 burst lands 3 on each member it reaches) |

**Five loadouts with trinkets.** T4 does nothing in the slice (section 5).

| Loadout | Charges | E1 | E2 | E3 |
|---|---|---|---|---|
| A: S1+G1, S2+G4, S3+G2, S6+G6; T1, T2, T3, T4 | 36 (14, 8, 7, 7) | 1 cast at point blank (3 × 7 = 21) | 5 casts, 40 ticks (S1+G1 five times, 12 each) | 1 cast (S3+G2) |
| A without T3 (T1, T2, T4) | 28 | 1 cast (24) | **4 casts, 35 ticks (1.75 s):** S2+G4 at 0 and 15, S3+G2 at 25 (3 + 8, plus T2's 6), S2+G4 at 35 | 1 cast |
| B: S5+G1, S4+G5, S3+G6, S2+G3; T2, T3, T4 | 26 | 2 casts, 10 ticks (S3+G6's 7 + T2's 4, then S2's 9); or 1 charge, 80 ticks | 5 casts, 60 ticks; or 1 charge (S5+G1), 300 ticks | 1 cast (S3+G6: 7 + T2's 4 = 11 on each) |
| C: S1+G5, S3+G2, S5+G3, S6+G6; T1, T2, T3, T4 | 33 | 2 casts, 10 ticks | 8 casts, 70 ticks; or 2 charges, 310 ticks | 1 cast (S3+G2) |
| D, a fresh staff with no trinkets: S1+G4, S2+G3, S3+G1, S5+G1 | 30 | 3 casts, 20 ticks | 5 casts, 60 ticks; or 1 charge, 300 ticks | 1 cast (S2+G3's chain) |

**Recharge.** None of this needs it. Every pen falls to at most 8 charges, and every loadout holds 26 to 36. Between pens, a workhorse spell starts refilling 100 ticks after the fight ends, then gains a charge every 40 ticks, each spell on its own clock; S2's three spent charges are back in 11 s. Over a run of pens, only S4 and S5 (heavy) run down, and they refill at rest or at a site.

## 3. Runaway: the worst single paid cast

This covers every legal loadout: each of the six spells with no gem or a designed one, and up to four distinct trinkets (the slice puts no statuses on the caster). It is measured on unkillable dummies carrying each pen's resistances, so overkill counts.

| Measure | Worst at resistance 0 | Worst against a pen's resistances | The cast |
|---|---|---|---|
| One target: the cast's tick and its triggered actions | 24 | 30 (E3's, Fire −25); 17 (E2's, by S3+G2+T2) | S1+G1+T1, all three bolts landing |
| One target: the cast's whole life | 160 | 133 (E1's armour); 80 (E2's) | S5+G1: two minions, 20 hits each of 4 |
| The same, minions aside | 33 | 33 (E1's) | S4+G4: 11 pulses of 3 |
| All targets, six within radius 3 | 84 | 84 (E3's) | S3+G2+T2: 5 + 5 + 4 on each |
| One hit | 10 | 15 (S2 on E2's −50) | S2 |
| If four copies of one trinket could be worn | 36 | 45 (E3's) | S1+G1 with four T1 |

**Does anything compound? No.** On its way from stat to health, one hit passes:

1. the summed percent, once, and its ceiling;
2. the resistance, once, and its ceiling;
3. the pre-hit percent, once (unused in the slice), and its ceiling;
4. armour, for Physical only.

Each ceiling adds less than a point at its step, and a later step can at most double that.

Only a few counts multiply a cast: G1's 3 bolts, G2's 2 elements, G1's 2 minions, a zone's pulses and a chain's free casts. With one gem per slot, the bolts and the elements never meet.

One catch for the test: with the slice's distinct trinkets, compounding cannot be seen at all. T1 and T3 summed (×1.15) and multiplied (×1.125) round to the same value on every spell (S1: 7 and 7; S1+G2: 5 and 5). Section 6 adds test boons for that.

**G2 with T1.** The tag bonus raises the spell's whole `damage`, and G2 deals that `damage` once for each type. So every percent bonus on the spell counts twice: 2 × ⌈6(1 + p) − 2⌉ against ⌈6(1 + p)⌉. That is 8 against 6 at p = 0, 12 against 8 with T1, and 20 against 12 at +100%.

This is linear, not compounding, and an added type is capped at one per slot. Its real edge shows against a weakness: the added element gets a second roll against the target's resistances, which is why S3+G2 is the only S3 that comes near E2.

It is not a runaway in the slice. It would become one through a future gem that adds two types (three hits), or a frame that adds types. Section 9 of the contract already says to cost each such design.

## 4. Loops and chains

**Every trigger in the slice, and whether it can feed itself:**

| Trigger | Event | Action | Feeds itself? | What bounds it |
|---|---|---|---|---|
| G3 on S2 | a kill by S2 | a free S2 from the victim | only with `include_free: true`, when a free S2's kill sets it off again | depth 4, root 48, tick 24; in practice the size of the crowd |
| G3 on S5 | one of the caster's minions dies | a free burst of 6 Physical, radius 2 | yes, through the caster's own minions: area spells hit them (3.5), and a burst can kill a damaged one | the number of minions (the summon cap of 8); **not** depth (below) |
| G6 on S6 | a blink | a free burst of 6 Arcane, radius 2 | no: a burst moves nothing (a triggered hit's knockback is 0), so no `moved` fires | one per paid blink |
| T2 | a fresh chill applied by the bearer, in a paid chain | a hit of 4 Lightning | no: the hit applies no status | one per target for each chill's life (100 or 160 ticks) |
| T4 | the bearer hurt by a living entity | 1 ward, trigger cooldown 200 | no: a ward deals nothing | one per 10 s |
| burning's pulse | (a status, periodic) | 1 Fire per stack | no: no trigger in the slice sees periodic hits | |
| a zone's pulse | (periodic) | 3 Poison, and chill with G5 | only through T2, once per target (loop 2) | |

"G3 on S5 with G1" cannot happen within one slot, since a slot holds one gem. It could happen only if one spell were allowed in two slots, which the contract does not rule out (gap 6 below).

**G3 on S2 against a crowd.** One paid line, with each line crossing two living members:

| Crowd | `include_free` | Killed | Free S2s | Dropped | Deepest | Most in one tick |
|---|---|---|---|---|---|---|
| 6 | false (the default) | 6 | 2 | 0 | 1 | 2 |
| 6 | true | 6 | 6 | 0 | 2 | 4 |
| 30 | false | 6 | 2 | 0 | 1 | 2 |
| 30 | true | 30 | 30 | 0 | 4 | 16 |
| 100 | true | 62 | 30 | 32 (depth) | 4 | 16 |
| 100, three members a line | true | 100 | 48 | 52 (root budget) | 4 | 24 |

When each line crosses only one member, the chain runs in single file. With `include_free: true` it kills 5 of the 6, and the cast that the fifth kill would trigger (a sixth line, at depth 5) is dropped. With T3 worn, S2 deals 9, no longer kills a member of 10 health, and G3 never fires.

**So every chain is bounded.**

- The most free casts one paid cast can cause is 48, the root budget. Only G3 with `include_free: true`, in a crowd of about 50 or more, reaches it.
- With the default `include_free: false`, a paid S2 causes no more free S2s than its own line kills: 2 or 3 here, perhaps 5 to 10 through a dense crowd.
- Against a swarm of 30, the root budget of 48 does not bind at all. Depth 4 with a branching of two already allows 2 + 4 + 8 + 16 = 30, so G3 with `include_free: true` wipes the whole 30 for one charge.
- If that is not wanted, the lever is G3's design, not the budget. Recommended: G3's trigger states `include_free: false`, which makes it one generation. Keep 48 as a safety net, not a balance knob.
- The end-of-tick queue never holds more than 24 in these cases, against its cap of 64.

**Gaps the guards do not catch.** None occurs in the slice as designed, but each is legal in the contract's formats.

1. **A summon's death.** A summon carries the record of the cast that made it (2.9), and nothing says which record `summon_lost` carries. If it is the summon's own, a minion killed by a burst at depth 3 fires its event at depth 0, and its own burst runs at depth 1. Depth never grows; `include_free` never filters (the summon came from a paid cast); and the count goes to the summon's root, not the killer's. G3 on S5 is then bounded only by how many minions there are. Fix: an event caused by a hit carries that hit's record (its depth, root and paid or free), and `summon_lost` uses the killing hit's record when there is one.
2. **`cantrip:hurt`** carries the source, the amount and the causing entity, but no cast record. Two players with PvP on, each wearing a boon that damages whatever is near when hurt, would hit each other indefinitely. The only limits would be the triggers' cooldowns and the per-tick budget, which cap a rate, not a total, and each hurt starts a new root at depth 0. Fix: when the damage is a Cantrip hit, `hurt` carries that hit's record; and a trigger on `hurt` from any other damage gets a minimum cooldown (a setting, say 20 ticks).
3. **No root for events without a cast.** T4's hurt by a mob is not part of any cast. The contract should say which root such an action starts and counts against.
4. **What the budgets count.** 2.9 counts "triggered actions". Pulses and minion hits are not triggers and must not count. If they did, S4+G4 on six targets (66 pulse hits) would use up a root budget of 48, and the zone would fall silent.
5. **Dropped, or held over?** 2.9 drops actions over a budget, but also keeps a queue of 64. Whether an action over the 24-a-tick budget waits in the queue for the next tick or is lost decides whether the queue ever holds more than 24.
6. **Two runaway sources the formats allow,** though neither is a loop:
   - Four copies of one trinket: four T1 give +100% and a cast of 45; four T3 give 24 charges.
   - One spell in two slots. That would let G1 and G3 meet on S5 across two slots, and make "a kill by this spell" ambiguous. And since charges are per spell, the two slots would share one count under two different maximums.

   Recommended: a trinket's boon counts once per player, and a spell sits in at most one slot.

## 5. Trivial or useless?

**Not useless.** Every pen falls to many loadouts from a full bar. The only 4-slot loadouts that cannot kill E2 are near-empty ones, such as S1, S3, S4 and S6 with no gems and no trinkets (36 + 20 = 56 of 60).

**Leaning trivial.**

- Base S2 answers all three pens.
- One cast clears the swarm with S3+G2, with S3 plus T2 (7 + 4 = 11), or with S2+G3. That covers every loadout in section 2. The cause is E3's health of 10: exactly S2's 10, and exactly S3+G2's 5 + 5.
- E2 dies in 35 ticks to S2+G4 and S3+G2 with T2.
- T3 is nearly free. Under the ceiling, its −10% leaves S1 (⌈5.4⌉ = 6), S3 (⌈6.3⌉ = 7), S4 (⌈2.7⌉ = 3), S1+G2 (4) and S3+G2 (5) where they were, and costs S2 one point. Everyone wears it for +2 charges on every spell, which is +67% on S5.
- T4 does nothing in the slice: its resistances and its ward answer only Cantrip hits, and no enemy deals one.
- S4 hurts only E1, by design, since it is there to test the Poison opt-in.

**Suggested changes:** three numbers and one data value.

| Change | Why | Effect, checked with the simulator |
|---|---|---|
| G4 on S2: cooldown −15 → **−10** (S2's cooldown becomes 20) | a cooldown of 15 on S2 is what fits four casts inside 2 s | no loadout kills E2 in under 40 ticks (before: 36 of 1,128), and the fastest becomes 2.0 s. Raising E2's health from 60 to 64 does the same, if the author would rather change the pen |
| T3: damage −10% → **−20%** | the ceiling swallows −10% on every damage stat below 10 | S1 5, S2 8, S3 6, S3+G2 4, S1+G2 3; S4 stays 3; S1 with T1 stays 7 |
| E3: health 10 → **12** | 10 sits exactly on the one-shot line of S2 and of S3+G2 | only S3+G2+T2 (14) clears all six in one cast. S2+G3 alone needs 4 casts; S3 then S2+G3 takes 2, so the chain becomes a finisher. S2 alone needs its whole bar (150 ticks). M2b's row "budgets under G3 in the swarm pen" would then have to hurt the swarm first, or keep a stand-in with 10 health for that row |
| G3's trigger: `include_free: false`, written into 5.2 | otherwise the chain's reach is the crowd's size (30 of 30) | one generation: each kill by a paid line casts one free line |

The text of 5.5 also needs fixing in six places: S5 against E2; "no single base spell answers all three"; the biggest-cast row with T3; "roughly doubles"; the formula order in the G2 row; and the sword's "against armour".

## 6. Ceilings for M2a's random-loadout test

The slice's trinkets cannot show compounding, and stand-ins that die cap every total at their health. So the test needs three things beside the fixed ceilings:

- **An exact oracle:** a short, independent reference of 2.3 and 2.4 in the test, checking every resolved stat and every hit's amount.
- **Test-only caster statuses,** which the contract's test already allows, such as X1, global damage +50%; X2, Fire damage +50%; and X3, global −50%. Then S1 with T1, X1 and X2 is ⌈6 × 2.25⌉ = 14 when summed and 17 when compounded, so a compounding bug shows.
- **A dummy pass:** unkillable stand-ins carrying E1's, E2's and E3's resistances, on which the per-cast ceilings are measured.

The fight should also run **600 ticks**, not 400. S5's minions live exactly 400, so their expiry (`summon_lost`) would otherwise fall on the test's last tick.

| Ceiling | Value | The slice's maximum | A runaway it catches |
|---|---|---|---|
| One hit's amount after steps 4 and 5 | **20** | 15 (S2 on E2) | a resistance or percent applied twice (S2 on E2, twice: 23) |
| One paid cast on one target: its tick and its triggered actions, without pulses or minions, on the dummies | **36** (54 if duplicate trinkets stay legal) | 30 (S1+G1+T1 against E3's resistances) | a bolt or an element hit counted twice (48 to 60); four T1 (45), if a trinket counts once |
| One paid cast on one target over its whole life, minions aside | **48** | 33 (S4+G4) | a zone pulsing twice as often (66); a status that never ends |
| Minion hits | each minion at most 1 hit per 20 ticks and 20 in its life; at most 200 from one cast | 160 (S5+G1) | minions that never expire (240 in 600 ticks) |
| One paid cast on all targets, its tick, six dummies within radius 3 | **100** | 84 (S3+G2+T2) | a burst counting its elements twice on every target |
| Max charges of one spell | **18**, and at most twice its base; current charges never above the max or below 0 | 18 (S1+G4+T3); twice the base (S6+G4+T3) | charges added again at each recompute; duplicate T3 (24) |
| Free (triggered) actions per root | **12**; free casts per root at most 6 | 6 (T2 on six fresh chills; G3 among the six) | a loop that escapes the depth cap |
| Budget drops | **0** for the root budget, the per-tick budget and the queue's cap, in every slice loadout. Depth drops only in loadouts that hold S2+G3, and none at all if G3 is `include_free: false` | 0 | anything that reaches 48 or 24 |
| The queue | **empty within 5 ticks** of the last event that fed it | 2 ticks | a chain that never drains |

Beside the contract's own depth fixture, add two negative controls:

- Two stand-in players, each with a damaging boon triggered by being hurt. The test must see them stop; today they would not (section 4, gap 2).
- A minion-death chain among eight damaged minions, whose depth must grow (section 4, gap 1).

## 7. Risks, unknowns, and what to check in the game

**Risks and unknowns**

- **The armour figures rest on the pack's config:** `"Armor Formula"=a / (a + armor)`, with an a-value of `if(damage < 20, 10, 10 + (damage - 20) / 2)`, read on 2026-12-12. Any change to `apothic_attributes.cfg` moves every Physical figure. S5's 7 hits on E1 rest on float rounding: six hits leave 0.0000005 health.
- **Knife edges,** where one point flips a result:
  - E3's 10 health against S2's 10. T3 drops S2 to 9, which silences G3.
  - S3+G2's two casts on E1, which deal exactly 20.
  - E2: four casts within 30 ticks reach 59 of 60.
  - S1+G5 on E2: 54 of 60 with one hit per pulse.
- **The geometry is assumed.** G1's three bolts meet one target only within about 3 blocks, and how many swarm members a line crosses sets G3's branching. Enemies were taken not to fight back, so minions live out their whole life.
- **Not read for this note:** the reference game's own rounding and chain caps (this note checks the contract's rules only), and how a minion attacks, which the summon kit has not designed yet.

**What to verify in the game** (as M2b test rows):

1. **S1+G1 at point blank on E1:** three hits land, not one (21 with T3, 24 without). This proves the cadence key.
2. **S3+G2:** 3 + 8 = 11 a cast on E2. On E3, all six die and T2 stays silent.
3. **A minion:** 3.33 a hit on E1, with the seventh hit killing. 2 a hit on E2, which proves minion hits go through 2.4.
4. **S2+G3 in the swarm pen, watched with `/cantrip budget`:** free casts equal kills, and depth stays at 1 under the default.
5. **S4+G5 with T2:** one T2 hit per target per zone, or none if the periodic mark carries over.
6. **Burning at five stacks on E2:** 3 a pulse with one hit of N, 5 with hits of 1.
7. **The four-cast sequence on E2,** timed on a real connection if the cooldown change is not taken: S2+G4, S2+G4, S3+G2, S2+G4.
