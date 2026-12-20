# The garden's numbers, checked (2026-12-12)

*Saved by B-147's session from a `model-router:analyst`'s report, word for word below this line. The simulation's scripts were copied, unchanged, from the analyst's scratch folder into [`prototypes/garden-numbers/`](../../prototypes/garden-numbers/) (`core.js`, `player.js`, `plans.js`, `tier1.js`, `slow.js`, `weeds.js`, `chain.js`, `geom.js`, `boostfix.js`; its patch, trace and leftover scripts were not kept), so "the session's scratch folder" below now means that folder. How each finding was taken into the contract is in [the garden's contract](../../knowledge/apis/suite-garden.md), "The arithmetic" and "What the numbers check changed". The contract's choices were renumbered after this check: its G9 and G11 below are the contract's G10 and G12, and G5 its G6.*

---

This is an analyst's check of the numbers in [the garden's contract](../../knowledge/apis/suite-garden.md) (task branch B-147, the page as stamped 2026-12-13T01:16Z), done by simulating the page's rules in 1-second steps. Nothing here is the garden's code, and nothing has been played.

**Summary.** Under its own assumptions, the page's tier-1 timeline holds within about 15 s: brush at 95 s and win at 223 s, against the page's 105 and 240 s. Three things compound. First, every watering of a plant that is not dry boosts its growth, and spare can charges cost 4 mana with no limit. So the defence, the stint's climax, can be bought short: the Moonbell's 85 s falls to 42 s, the Faerune's 135 s to 40 s. Second, tier 1 cannot be lost to weeds. A player who never scythes wins on all 300 boards, as fast as a tidy one, because the game ends (about 3.5 minutes) before weed growth outruns the watering can, and dryness costs nothing. Third, the timers do not scale in tandem: a prompt player uses 25% of tier 1's timer, 42% of tier 2's and 35% of tier 3's. Tier 2's defence is holdable at about a quarter of the player's time. In tier 3, weeds outrun the scythe during a defence, and on a large board from the start.

## Findings

1. **Defences can be bought. High.**
   - **Page:** "less 5 s for each boosting watering: about 75 to 90 s"; a spare charge costs 4 mana.
   - **Simulated:** keeping the can on the defended plant gives a 50 s Moonbell defence, 42 s with spares. Tier 2's Wyrdrose falls from 125 s to 45 s, and tier 3's Faerune from 135 s to 40 s, for 11 to 17 spares a session. A prompt tier-3 player ends with about 224 mana unspent: 56 spares, or 280 s of growth.
   - **Recommended:** a watering boosts growth only when the plant's timer is at or below half its `water`. Simulated with that rule, defences stay within 15 s of their full length whatever is spent. The page's 75 to 90 s becomes the real range (75 s at best, by watering at half).

2. **Tier 1 has no weed loss. High, for the page's claim and 9a's test.**
   - Never scythe: 300/300 wins, median 205 to 222 s.
   - A slow, late player who acts one second in six from 180 s and never scythes: 300/300 wins, median 490 s, p90 581 s.
   - A 30 s dry-death rule (G9 b) changes nothing.
   - The only tier-1 losses found are never watering (0/300; mana stays at 10, as the page says) and idling past the timer.
   - **Choice:** keep tier 1 gentle ("doesn't overwhelm") and make 9a's test "never waters loses", or give tier-1 weeds teeth.

3. **Timers. Medium.**
   - **Prompt player, watering only when due:** wins at 223 s (tier 1), 631 s (tier 2) and 743 s (tier 3). The timers are 4.0, 2.4 and 2.8 times those.
   - **Tuned play** (can focused, spares bought): 166, 595 and 576 s.
   - **Slow, late player:**
     - tier 1: 475 s (p90 512);
     - tier 2: 1,092 s (p90 1,299; 96% won);
     - tier 3: 1,344 s (50% won; the losses are weed stalls, see finding 9, not the timer).
   - **Recommended:** tier 1 at 10 minutes (2.7 times a prompt run). Keep tiers 2 and 3 until pests are measured; the board simulation leaves pests out.
   - Tier 2's path is three pollinations (90 mana) and three defences, not two.

4. **Tier 1's mana table. Low.** Every watering made before drying also boosts. The cycles are therefore 54.5, 54.0, 69.6 and 84.7 s, and income is 27.4 mana a minute, not 25.2.

5. **Water against weeds. Low.**
   - The page's 8.4 waterings a minute is right.
   - The can is exceeded at about two weed contacts, not at "one weed beside every plant" (which needs 16.8 a minute). One Creepvine beside a Glimmerbean adds 1.33 a minute against 1.6 spare.
   - Never scything, the need passes 10 a minute at 3 minutes (28 weeds) and settles at 18.9 once the board is full (116 weeds).

6. **When the scythe can no longer catch up.** Neglect time before the player scythes at the full rate, on tier 1's board:

   | Targeting | Always catches up | Sometimes | Never |
   |---|---|---|---|
   | The weed due to spread first (the page shows no spread timer) | 150 s (18 weeds) | 180 s (28), 1 in 10 | 210 s |
   | Random | 120 s (14) | 150 s, 12% | 180 s |
   | In a defence (arrivals x3) | 120 s (next-to-spread), 90 s (random) | | |

   Break-even is about 8 weeds cut at random (N/60 + 2/60 arriving and spreading, against 10/60 cut), or 18 when cutting the next to spread.

7. **Setup. Low.** "The mattock not needed" is wrong: the 10 pre-tilled tiles are scattered, so the pairs need 4 to 6 tills (median 5). Planting still ends at 11 to 21 s.

8. **Tier 2's defence. Low.**
   - Holdable: answering arrivals takes 23% of the time in a defence (8% outside one) with the plants clustered, and 39% with them spread out.
   - Edge to plant takes 2.0 to 4.7 s (0.7 to 2.1 s spread), not "5 to 7 s".
   - Once a Nibbler reaches a plant, the player has the whole eating time: 24 s for a Sunthistle, 12 s while it pollinates. The page's "17 s" is wrong.
   - The tightest window is a pollinating Glimmerbean: 4 s to eat, 4.7 to 6.7 s from the edge.
   - Unstated: what an eaten pollinating parent costs.

9. **Pollination among weeds. Medium.**
   - Pollinating doubles the whole drain, weed damage included. A Brindlewort beside three Creepvine dries in about 6 s, and two such parents need 20 waterings a minute.
   - Whether pollination pauses while a parent is dry is unclear (G9's "cannot be ... pollinated"). If it pauses, never-scythe players win 75% of tier 2 and 43% of tier 3. If it runs on, 88% and 68%.
   - **Recommended:** state which; consider doubling only the base drain.

10. **Tier 3's weeds and board size. Medium.**
    - In a defence, weeds arrive 7.2 a minute. If half are Thornrush (the page gives no mix), that is 10.8 cuts a minute against the scythe's 10, before any spreading.
    - A 24 x 24 interior starts with 12 weeds, past break-even. Prompt scything still peaks at 300 to 420 weeds, and walking to edge weeds takes 69% of a defence (37% on a 14 x 14 interior).
    - Arrivals are counted per board, so the smallest legal plot is the easiest.
    - **Recommended:** scale arrivals to the edge's length, cap initial weeds, and state the weed mix.

11. **Charges. Medium.**
    - Refill is one charge per 6 s at any cap, so a raise adds burst, never throughput (10 a minute per mode). A 4-mana spare does add throughput, so spares dominate raises.
    - Costs: the can from 4 to 8 is 100 mana; the mattock or scythe from 3 to 8 is 150. If "raises so far" counts across modes, all fourteen raises cost 1,050; the page should say which.
    - **Recommended:** a raise also shortens the refill, or spares rise in price within a session.

12. **Brush price. Low.** A flat 30 is reached at 80 to 95 s in tier 1 and gates nothing later: tier 2 ends about 120 mana spare, tier 3 about 224. **Recommended:** 6 x the child's difficulty (Moonbell 30 as now, Sunthistle 42, Wyrdrose 60, Faerune 72).

13. **Staking against the generator. Medium.** Staking asks the interior to hold the plot sizes summed (G5); the generator guarantees twice that in unobstructed tiles. A 5 x 4 tier-1 interior passes the first rule and breaks the second.

14. **Thresholds. Low.**
    - Four different species sum to at least 8 (1+2+2+3). Tier 1's "4 to" and the weed threshold at 6 are never reached from below, so every board has weeds.
    - From the six base species, the only tier-2 set that can reach level 2 is Glimmerbean, Brindlewort, Hushmoss, Emberpod; G11 (a) refuses the rest.
    - Unstated: two defences at once (tier 2's can overlap), x3 or x9.

## Method and limits

- **Scripts:** Node, 1-second steps.
  - `core.js`: the rules.
  - `player.js` and `plans.js`: the players.
  - `tier1.js`, `slow.js`, `weeds.js`, `chain.js` and `boostfix.js`: the experiments.
  - `geom.js`: walking.
- **Runs:** 300 boards per tier-1 case, 100 per tier-2 or tier-3 case; p10, median and p90 reported.
- **Where they are:** the session's scratch folder, which is temporary. Copy them into `prototypes/garden-numbers/` to keep them.
- **Modelled as the page states:**
  - generation by its shares;
  - charges, refill and spares;
  - weed arrival, spread and damage;
  - water timers, growth and boosts;
  - groups and the multiplier;
  - the brush, pollination, levels, the defence (x3) and the win.
- **The simulated players:**
  - fixed layouts: tier 1 the cheapest 2 x 4 block; tiers 2 and 3 the page's paths, clustered;
  - two acts a second, planting costing two;
  - they harvest whole groups, water by urgency, and water a dry parent before brushing.
- **Assumed where the page is silent:**
  - pollination pauses while a parent is dry (the other reading was tested too);
  - a cut weed leaves its tile tilled or untilled as it was;
  - tier 3's two weeds arrive in equal numbers;
  - a boost does not shorten pollination;
  - the player is always present.
- **Not modelled in the board simulation:**
  - Pests: taken as killed before they eat, so the tier-2 and tier-3 times are lower bounds.
  - Walking: `geom.js` models it separately, in straight lines at 4.317 blocks a second, with reach 4.5 for blocks and 3 for entities.
  - Also not modelled: summons, the trowel, cap raises, fairy rings, rocks' effect on pathing, a party, and the time menus take.
- **Player quality:** the players are heuristics, not optimal; a better player is faster still.
