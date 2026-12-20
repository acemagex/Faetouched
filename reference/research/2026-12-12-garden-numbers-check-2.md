# Furrow's numbers, checked again under the author's rules (2026-12-12)

*Saved by B-153's session from a `model-router:analyst`'s report, word for word below the line. Its scripts were copied unchanged from the analyst's scratch folder into [`prototypes/garden-numbers/`](../../prototypes/garden-numbers/) (`core2.js`, `player2.js`, `plans2.js`, `tiers2.js`, `edge.js`, `sloppy.js`, `sloppy2.js`, `stuck.js`, `dbg2.js`; see its `README.md`); `node tiers2.js 1 10 prompt` was rerun from there and gave the tier-1 median below (223 s). The analyst read the page before its choices were renumbered: its "G21" (the edge rule) is the contract's **G16**. How each finding was taken into the contract is in [Furrow's contract](../../knowledge/apis/suite-garden.md), "The arithmetic, under the author's rules" and "What the second check changed".*

---

This is an analyst's second check of [Furrow's contract](../../knowledge/apis/suite-garden.md) (task branch B-153) under the author's answers G1 to G15. The page's rules were simulated in 1-second steps, with pests that walk and a player who walks and reaches. Nothing has been played.

**Summary.** The author's three rules hold. Nothing a player can buy shortens a defence or a pollination. Raising the can to 8 or spending spares on boosts moves no tier's finish by more than 20 s, and mana never turns into time. Two things fail.

- **The timers don't scale with the work.** One crossbreeding round is the same work at every tier from 1 to 8 (a prompt player finishes in 222 to 367 s). So the prompt player's share of the timer falls from 56% at tier 3 to 27% at tier 8.
- **The edge.** Edge weeds that can't be cut but still spread fill a 12 x 12 board's edge in 8 to 13 minutes. Keeping the interior clear then takes 23 to 79 cuts a minute, against a scythe that gives 12 (32 at cap 8). On a 10 x 10 interior this decides tier 11 (85% won in time). With arrivals counted per 100 tiles, a 24 x 24 tier-11 plot is close to a coin toss (53%).

Fix (b) restores 100% on the small board; large plots also need their arrivals capped. Pests never eat a plant of an attentive player, and they kill the whole garden of one who ignores them. Tier 1 is won comfortably by a newcomer. A sloppy player can lose it, mainly because pollination stops while a parent that drains double is dry.

## Findings

1. **Timers against work. High.**
   - **Page:** 8, 9, 11, 11, 13, 14, 16, 17, 26, 28 and 40 minutes.
   - **Prompt shares:** 46, 55, 56, 39, 38, 32, 28, 27, 33, 32 and 35%.
   - **Across round steps the tandem roughly holds.** Prompt time rises ×1.9 (278 → 522 s) and ×1.6 (522 → 846 s); the timer rises ×1.5 and ×1.4.
   - **Within tiers 1 to 8 it fails.** Any round-1 child wins, and Moonbell (225 s) is open to any set holding Dewcap and Glimmerbean. Tiers 5 to 8's own species (Saltreed, Ghostcap, Bramblethorn, Owlclover) are in no pair, so those tiers add hazards but no chain work.
   - **Recommended:** timer ≈ 2.5 × the prompt time on the tier's slowest intended path: 9, 12, 15, 11, 12, 11, 11, 12, 22, 23 and 33 minutes (shares 39 to 41%). This can't be monotonic, because the work at tiers 2 to 8 follows the chosen child, not the tier.
   - **Alternatives:** a monotonic compromise (9, 11, 13, 13 through tier 8, then 22, 23, 33) keeps shares at 33 to 47%. Or give tiers 5 to 8 crossbreeds of their own (the author's call).

2. **The edge. High.** Page: edge weeds can't be removed and spread like any weed (G21). Measured with no plants and a perfect scythe on the interior, 12 x 12 board:

   | Rule | Tier 5 | Tier 8 | Tier 10 |
   |---|---|---|---|
   | | edge 90% full; interior cuts a minute at 8 / 15 min | | |
   | Author's | 779 s; 10 / 23 | 708 s; 23 / 44 | 478 s; 55 / 79 |
   | (a) edge weeds don't spread | never; 1.5 / 1.4 | never; 2 / 2 | never; 4 / 3.6 |
   | (b) spread once inward, then leave | never; 1.5 / 1.8 | never; 2.5 / 2.6 | never; 5 / 4.8 |
   | (c) spread only inward | never; 4.5 / 6.8 | never; 7 / 11.6 | never; 17.5 / 27.8 |

   - **In a tier-10 defence (arrivals x3):** 70 to 83 cuts a minute under the author's rule, 11 to 14 under (a), 12 to 16 under (b), 33 to 61 under (c).
   - **In play:** a prompt player wins tier 11 (10 x 10) in time 85% of runs under the author's rule (91% if it never summons), and 100% under (a), (b) or (c) (792 to 802 s). A slow player wins tier 10 60% under the author's rule and 72% under (b).
   - **Recommended: (b), the smallest fix that keeps weeds a threat.** The edge stays where weeds break through, every arrival reaches the interior once, and the load stays near the arrival rate.
     - (a) leaves the roughly 30% of arrivals that land on the edge as inert decoration.
     - (c) still grows without bound, only more slowly.

3. **Large plots. High.**
   - **Page:** arrivals counted per 100 board tiles, against one scythe.
   - **Effect at tier 11 on a 24 x 24 interior:** about 12 weeds arrive a minute (36 in a defence), and the interior holds about 314 weeds by 6 minutes under every edge rule. Prompt players win in time 53% of runs (author's rule) and 78% (a or b).
   - **Recommended:** fix (b) plus arrivals counted over at most 196 tiles (a 14 x 14 board). That gives 100%, at 798 s.

4. **Defences and exploits. Resolved; two statements needed. Medium.**
   - **The floor nothing buys** (pollinations plus magical growth) is 133 of 222 s at tier 1, 383 of 522 s at tier 9 and 633 of 846 s at tier 11.
   - **Can raised to 8 (100 mana):** 0, +2, 0 and −20 s at tiers 2, 5, 9 and 11.
   - **Spares spent on boosts** (14 to 27 a session): within 8 s.
   - **Dryness keeps its teeth** where it matters: weeds push water need to 18 to 37 waterings a minute at tiers 10 and 11.
   - **Two readings would break this:**
     - A spare that refills like a charge (a permanent +1 cap for 4 mana): −58 s at tier 11 and 18 to 58% more mana.
     - Boosts that shorten pollination.
   - **Recommended:** state that a spare is used once and never refills, and that watering never shortens pollination. For scale, without the magic rule the chain would be 15 to 98 s shorter.

5. **Brought crossbreeds and the defence. Medium.**
   - **Page:** "planting any crossbreed seed starts its defence". Tiers 4 and 9 to 11 plant brought Sunthistle, Ashblossom, Starglass or Wyrdrose as parents.
   - **Read literally:** prompt tier-11 wins in time fall from 91% to 57%, and a slow player's tier-10 wins from 60% to 23%.
   - **Recommended:** only a seed bred in this session starts a defence.

6. **Weeds against a player who never scythes. Medium.**
   - **Result** (never scythes, otherwise prompt): 100% won at tiers 5 and 8, 97% at 9, 82% at 10, 5% at 11.
   - **Why:** at tiers 5 to 9 the session ends before spreading matters.
   - **Consequence:** 9a's test "a player who never scythes loses where weeds exist" would fail at tiers 5 to 9. If the author wants weeds to bite there: more initial weeds, or faster early arrivals.

7. **Pests. Medium.**
   - **Attentive player:** lost no plant to pests in any run. A walker takes 4 to 40 s to eat, and plants sit 3 tiles in from the edge. Pests cost about 8 points of busy time at tier 10 (52% against 44% without them).
   - **Player who ignores them:** loses every tier. At tier 3, six Nibblers eat all eight plants by about 150 s.
   - **So pests are trivial or fatal,** and the cap matters only to the neglectful player.

8. **Tier 1 and wilt. Medium.**
   - **Comfortable:** a player who looks every 5 to 15 s and waters what is due wins every time, in 280 to 371 s.
   - **Losable:** sloppy players win this share in time:

     | Sloppy players (look every 15 to 30 s or miss a quarter of acts; or every 10 s missing half) | Won in time |
     |---|---|
     | Wilt 30, 8-minute timer | 3 to 90% |
     | Wilt 45, 8-minute timer | 11 to 96% |
     | Wilt 45, 9-minute timer | 25 to 100% |

   - **Never watering** loses every time.
   - **The main cause is a pause, not wilting** (median 0 to 7 deaths). A pollinating Glimmerbean dries 22.5 s after watering. A player who waters only what looks dry kept both parents dry about half the time, and one 42.5 s pollination took 281 s.
   - **Recommended:** wilt 30 is right from tier 3, where pests and weeds take plants. Give tier-1 and tier-2 species wilt 45 (it is already per-species data), with a 9-minute tier-1 timer.

9. **The within-tier scale s. Low.**
   - **Smallest sets** at tiers 5 to 8 fall below the floor (Saltreed, Dewcap, Glimmerbean, Thimbleroot: 9 against 14), so optimising players sit at s = 0.75.
   - **From s 0.75 to 1.5:** the prompt finish changes by 7 s or less, but slow players' tier-10 wins fall from 58% to 30%.
   - **High-difficulty companions are only a penalty;** nothing but their mana rewards them.

10. **Seed hand and mana. Low.**
    - **Without losses,** two seeds each and 10 mana don't bind: the first brush comes at 89 s (tier 1) to 154 s (tier 10).
    - **After losses they do.** The tier-11 stalls (9 to 15%) end with Wyrdrose beside Starglass, 22 to 70 mana against Faerune's 72, no seeds and nothing to harvest.
    - **Summons don't rescue it:** random draws, 13% chance of an Ashblossom, and summoned seeds wilt on a weed-choked board. Fix the weeds first.

11. **Tier 2 and 3 paths. Low.**
    - **Tier 3:** the page's set forces Ashblossom, whose 48-mana brush needs two harvest cycles (first brush at 177 s, a 56% share). Add Dewcap and Glimmerbean, and the same tier is won in 225 s.
    - **Tier 2:** same pattern, 295 s by Sunthistle and 225 s by Moonbell.

## Tiers

Seeds: D Dewcap, G Glimmerbean, T Thimbleroot, H Hushmoss, B Brindlewort, E Emberpod, Su Sunthistle, Sr Saltreed, Gc Ghostcap, Bt Bramblethorn, Oc Owlclover, A Ashblossom, W Wyrdrose, S Starglass. Times are medians in seconds (p10 to p90). "Slow" looks every 6 s from 60 s.

| Tier | Seeds (D, s) | Path | Timer | Prompt | Share | Slow | Share | Won in time: prompt / slow | Proposed timer (share) |
|---|---|---|---|---|---|---|---|---|---|
| 1 | D G T H (8, 1.00) | Moonbell | 8 | 222 (220-225) | 46% | 318 | 66% | 100 / 100% | 9 (41%) |
| 2 | G B D H (10, 1.00) | Sunthistle | 9 | 295 (291-339) | 55% | 393 | 73% | 100 / 100% | 12 (41%) |
| 3 | E H D B (13, 1.08) | Ashblossom | 11 | 367 (362-372) | 56% | 450 | 68% | 100 / 100% | 15 (41%) |
| 4 | Su D G H (13, 1.00) | Moonbell | 11 | 255 | 39% | | | 100% | 11 (39%) |
| 5 | Sr G B H (13, 0.93) | Sunthistle | 13 | 294 (268-301) | 38% | 393 | 50% | 100 / 100% | 12 (41%) |
| 6 | Gc G B H (14, 0.93) | Sunthistle | 14 | 268 | 32% | | | 100% | 11 (41%) |
| 7 | Bt G B H (15, 0.94) | Sunthistle | 16 | 269 | 28% | | | 100% | 11 (41%) |
| 8 | Oc G B H (16, 0.94) | Sunthistle | 17 | 278 (272-282) | 27% | 375 | 37% | 100 / 100% | 12 (39%) |
| 9 | A G B H (17, 0.94) | Su, then Wyrdrose | 26 | 522 (515-536) | 33% | 645 | 41% | 100 / 100% | 22 (40%) |
| 10 | W G B A (24, 1.09) | Su, then Wyrdrose | 28 | 540 (535-553) | 32% | 682 | 41% | 100 / 60% | 23 (39%) |
| 11, 10 x 10 | G B A S (23, 0.885) | Su, Wyrdrose, Faerune | 40 | 846 (794-916) | 35% | one win | | 85 / 1% | 33 with fix (b) (40%) |
| 11, 24 x 24 | same | same | 40 | 948 (902-1039) | 40% | none | | 53 / 0% | 33 with (b) and the area cap |

## Method and limits

- **Engine:** Node scripts in 1-second steps; 100 boards per tier case, 40 to 60 per variant, 200 per tier-1 sloppy case. The timer was tripled so whole finishing times are seen, then counted against the real timer.
- **Modelled as the page states:**
  - generation by tier, with shares scaled by s (tier 1 dirt only);
  - charges refilling one by one, spares from tier 2, cap raises;
  - boosts on ordinary plants only, wilt, the fist's group harvest, brush at 6 x the child's difficulty;
  - pollination paused while a parent is dry, with its own drain doubled;
  - rounds counted per seed, the defence (x3) and the win;
  - weeds on any empty tile per 100 board tiles, spread and damage, the edge rule and fixes (a) to (c);
  - pests from edge tiles walking straight at their speed and eating in 8 x hardiness / strength, unhittable on the edge or underground, Mothlings fleeing;
  - the player walking 4.317 blocks a second, reaching tiles at 4.5 and pests at 3.
- **Players:**
  - prompt: 2 acts and 4 hits a second; waters when due and spends spare charges on boosts;
  - slow: looks every 6 s from 60 s, 4 acts a look, waters only what would dry before the next look;
  - sloppy: looks every k s, misses a share of acts.
  - All of them replant, re-pair a broken pair and summon when a parent species is gone.
- **Assumed where the page is silent:**
  - the pest mix at tiers 8 and 9, and the weed mix at tier 9, taken as 2:1;
  - a raise's new charge arrives full; a spare is used once;
  - a pest that leaves restarts its eating;
  - brought crossbreeds start no defence (except in finding 5);
  - the seed sets for tiers 3 to 8 are this check's choices.
- **Not modelled:** the trowel, use of fairy rings, pathing around rocks, swarms eating together, a party, time spent in menus, aim. The players are heuristics, not optimal.
- **Traced:** at least one run of every kind of loss reported. Five bugs in the simulated player were found that way and fixed before any figure was kept:
  - boosts starving plants that were due;
  - 2-act looks that couldn't water a parent and brush in the same look;
  - broken pairs never re-paired;
  - summons spent on a saturated board;
  - weed-blocked cells for the never-scythe player.
