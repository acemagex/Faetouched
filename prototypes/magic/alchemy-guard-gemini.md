# Cantrip: State Alchemy and Guard, interlaced (Gemini Neon XHigh)

Gemini 4 Neon XHigh's answer to the brief `prototypes/magic/alchemy-guard-brief.md`, the third round of B-159, asked for by the author on 2026-12-14 ("I would like to workshop an interlaced version of of State Alchemy and Guard") and run by the plan session with `node tools/agy.js creative writer` (read-only, 555 seconds, 299,317 tokens in and 58,106 out). The text below is the run's reply, whole and unedited. Its names for states, guards and paths are working labels. Nothing in it is checked by the plan session: its claims about the engine, about creatures and about other games are Gemini's.

---

## Work

# Cantrip: Interlacing State Alchemy and Guard

*A design workshop for B-159 (round three). Four distinct ways to weave State Alchemy and Guard into one system, the forks that separate them, and optional expansions built on Faetouched's own systems. Every name and number here is a working default—chosen and explained, never settled—for you to pick from or remix.*

---

## 1. The joint

State Alchemy and Guard come from the same diagnosis of Cantrip's locked-staff problem: static elemental charts reward homework instead of play, and hard immunities strand a four-spell staff far from home. Yet if you simply stack them—a Living State on a mob *plus* a separate Guard bar—they collide in four wasteful ways:

1. **Two defences doing one job.** A creature carrying both a protective State (*Magma Crust*: Physical 75%, Fire 150%) and a Guard bar (50% damage reduction) taxes the player twice before a single spell lands cleanly.
2. **Two "opened" windows stepping on each other.** State Alchemy flips a coat into an 8-second weakness (*Brittle*); Guard breaks pips into a 4–6 second vulnerability (*Broken* / *Exposed*). Together they either double-stack into boss deletion or make one window pointless.
3. **Two anti-loop brakes.** State Alchemy needs a per-state re-flip cooldown; Guard needs post-break grace and escalating pips.
4. **Too much to read in real time.** A State coat, a Guard count, three crack icons, and an aftermath status put five separate signals on one moving mob in 3D Minecraft. That breaks real-time readability.

Look underneath, though, and the two systems share the exact same **two-beat heartbeat**: **workhorse setup** (dismantle or transform the enemy's posture) followed by **heavy-charge payoff** (cash in during a brief, party-shared opening). Both keep ordinary wildlife plain; both want a locked staff to have more than one way through; both turn a creature's visual state into the prompt.

And **there are two Guards on the table** from round two, pulling in different directions:

- **Fable's Guard** is a uniform **pip count** (2–6 pips) that halves all damage and blocks holds/silences until broken by **three visible cracks** (an element, a spell's delivery shape, and a universal timing Opening). It keeps Cantrip's pure percentage math untouched.
- **Gemini's Guard & Break** is a set of **structural defence forms** that change how hits behave mathematically—hit-count **Wards** (wants rapid multi-hits), **Flat Carapace** (subtracts a flat number per hit, wanting big single nukes), and **Swarm/Dispersed** (resists single bolts, takes bonus damage from areas/lines/zones). It asks to add flat resistance/weakness beside percentages.

When you interlace State Alchemy with either Guard instead of bolting them together, **four clean structural joints** appear—one for each direction of causality between a State and a Guard:

| Joint | Shared part | What each half covers for the other |
|---|---|---|
| **A. Identity** | **The Guard *is* the State.** A creature's Guard is a counted alchemical Mantle (*Magma Crust [3]*). Cracking it to 0 *is* the reaction (*Brittle*). | Eliminates visual overload and status collision; Guard's pips stop 1-hit primer spam; Mantle aftermaths end Guard's identical Break loop. |
| **B. Key** | **An alchemical reaction *cracks* the Guard.** Everyday 4-state alchemy works on all wild mobs; on Guarded elites, triggering any reaction strips 2 pips. | Replaces Guard's latency-fragile timing Opening with network-proof alchemy; brings the system into the open world; Guard caps state spam on elites. |
| **C. Transmutation** | **Alchemy *converts* the Guard's structure.** Guards are structural forms (Wards, Flat Carapace, Dispersed); elements transmute one form into another to fit your staff's shape. | Lets a locked staff solve structural hard-counters (a Summoner turning Carapace into Wards); transmuting never skips the Guard, killing primer spam. |
| **D. Payload** | **Guard *detonates* the State you load into it.** Players prime a Temper onto a Guarded mob; breaking pip 0 sets off that Temper as the Break effect. | Keeps Guard's clean pip bar while letting *the player* author what Break does; collapses the reaction matrix into one effect per Temper. |

---

## 2. The map of forks

Every interlaced design has to make six real decisions. Read this table alone to see the whole space—and which choices lock out others.

| Fork | Options | What it buys | What it costs | Rules out / locks in |
|---|---|---|---|---|
| **F1. How State and Guard join** | **A. Guard *is* a Mantle**<br>**B. Reaction *cracks* Guard**<br>**C. Alchemy *transmutes* Guard form**<br>**D. Guard Break *detonates* loaded State** | **A:** 1 thing to read; unique Break per Mantle.<br>**B:** Rich open world; zero timing needed.<br>**C:** Delivery shapes truly matter; engineering feel.<br>**D:** Player chooses the Break; tiny rule set. | **A:** More Mantle authoring.<br>**B:** 2 things on elites.<br>**C:** Flat math change; quieter meadows.<br>**D:** Co-op last-pip overwrite risk. | **A** rules out blanket 50% Guarded DR (F2-a).<br>**C** requires Structural Forms (F2-b).<br>**D** rules out mid-Guard reaction pops (F1-b). |
| **F2. What Guard blocks while intact** | **a. Blanket half (`HIT_PRE` −50%) + CC-proof** *(Fable)*<br>**b. Structural geometry** *(Gemini: Wards / Flat Carapace / Dispersed)*<br>**c. Mantle-specific resistances** *(State Alchemy, incl. >100% Fed)* | **a:** Zero math changes; never accidentally pushes 75% resist past 100% into healing.<br>**b:** Separates fast vs. heavy vs. area spells.<br>**c:** Makes every Mantle's defence match its theme. | **a:** Every intact Guard feels similar.<br>**b:** Adds flat math & delivery-tag defence keys.<br>**c:** Needs careful per-Mantle balance so nothing is unbreakable. | **b** asks to relax "resistance is purely percentage".<br>**a** works best via `HIT_PRE` (step 5), NOT `+50%` additive resistance (which would turn 75% resist into 125% healing!). |
| **F3. Universal escape hatch for a mismatched staff** | **a. Alchemical reaction** (any 2 elements, or world + 1 element)<br>**b. Structural transmutation** (flip the Guard to your shape)<br>**c. Overload tax** (any unresisted heavy hit ≥8, or every 2nd paid cast, chips 1 pip)<br>**d. Wide enemy-stance window** (1.5–2.0s committed action)<br>**e. World Ban** (light, water, iron, bell, gas) | **a, b:** Pure skill in play & prep; 100% ping-proof.<br>**c:** Zero extra rules; never bricks any staff.<br>**d:** Rewards reading mob animations.<br>**e:** Includes non-caster builders & Create machines. | **a, b:** Rewards multi-element or world tools over pure mono-element.<br>**c:** Can feel like slow attrition.<br>**d:** Fragile on modded mobs without clear wind-ups; ping risk.<br>**e:** Backpack cheese (buckets/torches) if unchecked. | **d** must stay wide (≥1.5s) after the rhythm knack's drop; **a, b, c, e** need no timing window at all. |
| **F4. Open-world presence** | **a. 1-pip Mantles** on wild monsters (0 on wildlife)<br>**b. Guard-free Alchemy** on wild mobs (Guard on elites only)<br>**c. Quiet meadows** (Forms/Guards in caves, night, dungeons only) | **a:** One exact rule everywhere; 1 hit pops wild coats.<br>**b:** Meadows stay lively without pips on zombies.<br>**c:** Zero friction for casual building and travel. | **a:** Small visual pip even on common monsters.<br>**b:** Two paces (pop-on-hit vs. break-guard).<br>**c:** Players rarely meet the system while exploring. | **a** pairs naturally with F1-a; **b** with F1-b and F1-d; **c** with F1-c. |
| **F5. Who authors the Break payoff** | **a. Universal fixed Break** (`Broken` +50% or `Exposed` −75%)<br>**b. Creature's Mantle** (*Magma* → *Brittle*, *Rime* → *Soaked*)<br>**c. Player's loaded State** (*Scorched* → AoE, *Unbound* → wipe resists) | **a:** Instant to learn; every teammate knows "dump heavies now".<br>**b:** Every enemy kind creates a different burst puzzle.<br>**c:** Highest cast-order skill expression. | **a:** Risk of formulaic loop.<br>**b:** Some builds cash in better on *Brittle* than *Soaked*.<br>**c:** Co-op can overwrite the payload before pip 0. | **b** locks into F1-a; **c** locks into F1-d (or pairs onto F1-b). |
| **F6. Reaction matrix topology** | **a. Mantle list** (5–6 self-contained Mantles, 1 Aftermath each)<br>**b. Star / State-owned** (4–6 states; payoff depends on the *state*, not an 8×8 pair grid)<br>**c. 4-rule Form conversion** (Ice, Fire/Dark, Poison, Arcane → Form shift) | **All three kill the 8×8 matrix!** Adding a new element or mob is a 1-file plug-in with no contradictions. | **a:** Less freeform cross-element mixing on plain mobs.<br>**b:** Less bespoke pair flavour (Ice+Fire and Physical+Ice share *Rimed*'s hub).<br>**c:** Alchemy acts on Forms, not raw numbers. | Rejects a full 8×8 pair matrix in every path—preventing long-term data collapse. |

**Note on Qualia visibility across all paths:** Qualia's `tint` and `overlays` reach vanilla, Twilight Forest, Alex's Mobs, Alex's Caves, and living-renderer Mowzie's mobs, **not** GeckoLib or EntityJS mobs—while Qualia's **coloured glow outline (seen through blocks)**, **particles**, **overhead name tag**, and **Jade lines** reach **100% of mobs**. Every path below therefore anchors its critical reads on outlines, overhead tags, and Jade, using texture tints as added polish.

---

## 3. The paths

Every worked fight uses verified entity IDs from `reference/dumps/entity_type.txt` (from enabled mods, keeping to decision 0011's Mowzie's shortlist and Twilight's fae roster) and Cantrip's vertical-slice spells and rounding: **hits round up** (`⌈amount × (100 − r) / 100⌉`), **>100% heals round toward zero** (`⌊amount × (r − 100) / 100⌋`), and **Physical** passes through Apothic armour (`damage × 10 / (10 + armour)`). Creature HP and traits in the examples are illustrative pack data.

---

### Path 1: Living Mantles (*The Guard IS the State*)

#### Mechanism
A dangerous creature does not hold a state beside a guard; **its Guard *is* a living alchemical Mantle with pips.** Plain wildlife has none. Common night and cave monsters wear **1-pip Mantles** (one matching hit pops the coat immediately into its reaction—fast open-world alchemy with no grind), while dungeon elites and bosses wear **3-to-5-pip Mantles**. Each Mantle sets its own thematic defence (including >100% Fed healing where the body is elemental) and **two cracks**: one contrasting **element** (or world/gas match) and one **delivery shape** (`area`, `line`, `zone`, `summon`/melee). A matching hit removes **1 pip** (at most **2 pips per paid cast**; zones remove 1 pip every second pulse if matching). As a universal anti-softlock tax (**Overload**), any non-healing hit that deals **≥8 damage post-resistance**—or every **2nd paid non-healing cast**—also chips 1 pip. At 0 pips, the Mantle **transmutes** into its specific **Aftermath** for **6 seconds** (default: room for 2–3 heavy casts under 10-tick recovery):

| Living Mantle (example core set of 5) | Intact defence | Cracks (1 pip/hit, max 2/cast) | Aftermath on Break (6s default) |
|---|---|---|---|
| **Magma Crust** | Fire 150% *(heals)*, Physical 75% | **Ice** (or water / Rime gas) · **`area`** | **Brittle:** Physical −75%, Lightning −50%, Fire 0%; slowed |
| **Rime Coat** | Ice 150% *(heals)*, Fire −25% | **Fire** (or open flame) · **`line`** | **Soaked:** Lightning −75%, Ice 0%, Fire +25%; chills halted |
| **Glamour Veil** | Arcane 150% *(heals)*, Physical 50% | **Physical** (Cold Iron / melee) · **`area`** | **Unmasked:** Arcane −50%, Dark −50%, Physical 0%; stops blinking |
| **Brine Hide** | Fire 75%, Lightning −25% | **Lightning** (or Fire ×2) · **`zone`** | **Parched:** Fire −50%, Physical −25%, Lightning 0%; brief blind |
| **Blight Husk** | Poison 100%, Dark 50%, regens HP | **Holy** · **`summon`** (minions) | **Soured:** −50% all non-immune elements; halts regen & healing |

When Aftermath ends, elites (≥3 base pips) re-form their Mantle **1 pip larger** (capped at base + 2) with **1.5 seconds of grace** (default) before pips can be stripped; 1-pip wild mobs never re-form.

#### What a player sees on a creature (counted)
**1 unified thing** (the Mantle, which flips into its Aftermath), shown three ways:
1. **Coloured outline glow** (seen through walls, ordered progression): rich Mantle hue (molten orange, frost cyan, glamour violet) → flickers/pales on the **final pip** → flips to a crisp contrasting hue on **Aftermath** (chalky white-blue for *Brittle*, electric teal for *Soaked*, bright gold for *Unmasked*). Living-renderer mobs also take a matching base-texture tint.
2. **Overhead pip bar + 2 small crack cues:** `◆◆◆ [Ice · Area]` on elites, or a lone `◆` on 1-pip wild mobs.
3. **One Jade line on hover:** `Magma Crust ◆◆◆ (Ice / Area)` → swaps cleanly to `Brittle (6s): Physical & Lightning weak`.

#### Lineage
- **From State Alchemy:** Living coats holding the resistances, thematic >100% Fed healing, distinct transmuted vulnerability windows (*Brittle*, *Soaked*, *Unmasked*), and water/flame/gas parity.
- **From Fable's Guard:** Visible pip count, max 2 pips per cast, Element + Shape cracks, +1 pip escalation and brief recovery grace on elites.
- **From Gemini's Guard:** Zero blanket 50% DR on intact mobs (each Mantle's defence is its own), plus Physical/Cold-Iron melee cracking Fae veils.
- **From Bans:** World triggers (water on *Magma Crust*, open flame on *Rime Coat*) strip 1 pip every 2 seconds.

#### Risk ledger
- **Primer spam:** *Cured on elites.* You cannot turn a boss permanently *Brittle* with a single 1-damage spark—you must strip 3–5 pips, and post-Aftermath escalation + 1.5s grace stop infinite loops.
- **Reaction matrix bloat:** *Cured.* No $N \times N$ pair table—just 5–7 self-contained Mantle files. Adding a new Mantle touches zero old ones.
- **Weak build pressure:** *Improved.* Matching a crack breaks in 2–3 cheap workhorse casts; relying on Overload costs double casts or wastes heavy charges before Aftermath.
- **Co-op state interference:** *Cured.* Every teammate's matching hits chip the same Mantle pips toward the same shared Aftermath—a stray cast cannot undo progress (unless it feeds a >100% element, which is readable and fair).
- **Formulaic break loop:** *Cured.* Breaking *Magma Crust* creates a Physical/Lightning window; breaking *Rime Coat* creates a Lightning window; breaking *Glamour Veil* unlocks Arcane/Dark. Every fight ends differently.
- **Open-world absence:** *Cured.* 1-pip Mantles bring the exact same rule to wild night/cave monsters without trash-mob grind.
- **Timing window fragility:** *Cured.* Zero timing windows; 100% network-safe.
- **Engine & cognitive cost:** *Moderate.* Still needs a pip count and break transition, plus a small set of Mantle definitions (higher content-authoring cost per Mantle than a 1-line Fable crack list, though only 5–7 Mantles cover 400+ mobs).
- **Target overload:** *Best-in-class (1 thing on target).*
- **Status collision:** *Cured.* Mantle and Aftermath are two states of one machine; Burning/Chill stay pure DoT/slow and never overwrite a Mantle.
- **Dual-tax drag:** *Cured.* Cracking the Mantle *is* the alchemy; there is no second step.
- **What it makes slightly worse:** A player whose heavy finisher doesn't match the Aftermath's bonus elements (e.g., an Ice finisher into *Brittle*) gets only 0% neutral damage instead of a universal +50%—fair, since the Mantle's defence is gone, but less explosively universal than Fable's *Broken*.

#### Worked fights
1. **Open world, solo, badly matched:** Snowy pine forest at night. Two `rottencreatures:frostbitten` (24 HP each, Undead: Poison 100; **1-pip *Rime Coat***: Ice 150%, Fire −25%; cracks: Fire or `line`). **Staff:** Ice Burst (7, `area`), Summon (4 Physical minion), Blink.
   - *Sloppy:* Ice Burst heals both for `⌊7 × 0.5⌋ = 3`.
   - *Thoughtful:* Because *Rime Coat* does **not** resist Physical, the summoner skips Ice at first—two minions + wand stabs chew through plain 0% Physical! Or drops flint-and-steel fire beside them: open flame pops the 1-pip *Rime Coat* immediately into **Soaked** (Ice drops 150% → 0%), so Ice Burst now lands full 7 + Chill while minions finish them.
2. **Set place, solo, badly matched:** Basalt cavern shrine. One `mowziesmobs:grottol` (45 HP, Bloodless: Poison 100; **3-pip *Magma Crust***: Fire 150%, Physical 75%; cracks: Ice or `area`). **Staff:** Fire Bolt (6), Summon (4 Physical), Blink + G6 (6 Arcane `area` departure burst), Poison Zone (3).
   - *Sloppy:* Fire Bolt heals 3; Poison does 0; minion hits for `⌈4 × 0.25⌉ = 1` before armour.
   - *Thoughtful:* Spots **`area`** on the Mantle! Summons a minion to hold the Grottol in place, then uses **Blink + G6** three times beside it. Each departure `area` burst deals 6 Arcane (0% resist) and strips **1 pip** (`18` total damage, 3 → 0 pips → **Brittle** for 6s: Physical −75%, Fire 0%). Immediately the minion swings for `⌈4 × 1.75⌉ = 7` (3 swings = 21) and one Fire Bolt lands full `6` → `18 + 21 + 6 = 45`. Dead in one cycle with zero Ice! (Alternative: pour a water bucket and body-block it in the puddle—water strips 1 pip every 2s.)
3. **Set place, 2 players (co-op):** Ruined Border keep. One `twilightforest:wraith` (40 HP, **3-pip *Glamour Veil***: Arcane 150%, Physical 50%; cracks: Physical or `area`) + two plain `twilightforest:redcap` (20 HP each, 0 pips). **Player 1:** Arcane Bolt (6), Lightning Line (10), Blink. **Player 2 (casual friend):** Better Combat iron sword (6 Physical) + basic Fire Bolt (6).
   - *Co-op win:* Player 1's Arcane heals the Wraith, so Player 1 focuses on threading Lightning Line across the two Redcaps while Player 2 steps up and slashes the Wraith three times with an iron sword (`⌈6 × 0.5⌉ = 3` each = 9, stripping all 3 pips of *Glamour Veil* → **Unmasked** for 6s: Arcane flips 150% → −50%, blinking stops!). Player 1 immediately fires two Arcane Bolts (`⌈6 × 1.5⌉ = 9` each = 18) + one Lightning Line (`10`) + Player 2's finishing swing (`6`) = 43. The casual player with no staff did the entire break, turning Player 1's "hard-countered" Arcane into the finisher.

#### Skill expression
- **In preparation:** Pairing a cheap workhorse delivery shape (`area`/`line`/minions) with a heavy finisher that exploits the dungeon's Aftermaths (e.g., bringing Lightning into a Frost/Magma dungeon because both *Brittle* and *Soaked* are weak to Lightning!).
- **In the moment:** Reading outlines at a glance to spot 1-pip vs. 3-pip targets, holding AoEs off >100% Fed Mantles until broken, using terrain (water/flame) to save charges, and timing heavy dumps inside the 6-second Aftermath.

#### Locked staff, summons, and data growth
- **Locked staff:** Strong—Shape cracks, Overload, and world triggers give every reasonable staff a route without going home, while matched staffs break twice as fast.
- **Summons:** Physical minions crack *Blight Husk* and *Glamour Veil* directly, hold mobs inside water/flame, and shred *Brittle* Aftermaths.
- **Data growth:** Adding 50 new modded mobs only assigns each a Mantle ID (or none) and a pip count (1 or 3–5). New Mantles are standalone data files with no global table to update.

#### Engine asks against Cantrip 0.1.0
| Item | Kind | Details & rough size |
|---|---|---|
| Mantle & Aftermath resistance changes, Qualia `show` hooks | **Nothing** | Already built in `Statuses.java` & `Resistances.java`. |
| `cantrip:remove_status` piece + `Statuses.remove` | **Code (Small, ~40 lines)** | Cleanly strips a Mantle on pip 0. |
| Mantle definition / pip counter on `Statuses` (`mantle` field on `Defs.CreatureKind` / `Creature`, cracks list, per-cast cap, Overload counter, grace timer, +1 pip escalation) | **Code (Medium, ~160 lines)** | Stored beside `wards` on `Statuses.Bearer`; checked in `Battle.hit()` step 8 (and step 4 for resisted matching cracks), firing `MANTLE_BROKEN` + applying Aftermath status. |
| `no_heal` control in `Model.Controls` | **Code (Small, ~20 lines)** | Checked in `Battle.hit()` step 4 (`resisted < 0`) so *Soured* blocks >100% healing and mob regen. |
| Non-spell melee / world trigger hook | **Code (Small, M2b, ~45 lines)** | Lets iron sword hits (Physical) and water/open-flame ticks call `Battle.chipMantle(...)`. |
| Overhead pip bar + crack cue display | **Code (Small–Medium, M2b/M4)** | Syncs active Mantle pips & cracks via Qualia label/number + client glow look files. |
- **Settled author choices changed:** **None.** Keeps all 8 elements, additive percentages, >100% healing, Poison opt-out, Wards, and `UP` rounding completely untouched.

#### How it fails (and what stops it)
- **Degenerate play:** *Lightning Omni-Finisher* (since both *Brittle* and *Soaked* take bonus Lightning) or *Overload Brute-Forcing* every Mantle with huge nukes.
- **Guardrails:** (1) *Glamour Veil* (*Unmasked*: Arcane/Dark weak) and *Brine Hide* (*Parched*: Fire/Physical weak) leave Lightning at 0%; (2) Overload burns heavy charges *before* Aftermath, leaving the staff empty during the bonus window—making genuine cracks far more charge-efficient.

---

### Path 2: Catalyst Guard (*Alchemy IS the Universal Crack*)

#### Mechanism
**Fable's Guard governs elites; a compact 4-state World Alchemy governs the open world and serves as the universal, ping-proof Guard-breaker.** Ordinary mobs have no Guard and take four everyday **World States**—at most **one active on a creature at a time** (borrowing Marks' anti-clutter rule): **Scorched** (Fire / open flame), **Rimed** (Ice / Rime gas), **Soaked** (water / rain / condensate), and **Soured** (Poison / Bog Miasma / Chlorine). Hitting a stated mob with a contrasting element triggers one simple **Catalyst Reaction** (only **4 rules total**, owned by the state, never an 8×8 grid):

| Active state (1 max/mob) | Catalyzed by... | Reaction payoff (on plain mobs & elites) |
|---|---|---|
| **Scorched** | Ice, Water, or Arcane | **Quench:** +4 burst damage + brief blind/slow (3s) |
| **Rimed** | Physical (spell/sword), Fire, or Arcane | **Shatter / Melt:** Physical lands +50% on this blow; Fire melts it straight into *Soaked* |
| **Soaked** | Lightning, Ice, Fire, or Arcane | **Conduct / Freeze / Boil:** Lightning arcs half damage within 4 blocks; Ice roots 2s; Fire boils for +4 |
| **Soured** | Holy, Dark, Fire, or Arcane | **Fester / Purge:** 6s of −25% all non-immune resistances + blocks healing (`no_heal`) |

*(Note Arcane's signature job: **Arcane catalyzes any of the 4 states cleanly without overwriting**, giving generalists a universal trigger; Holy/Dark/Physical also shine as triggers and Guard cracks!)*

On **Guarded elites** (2–6 pips), Guard uses Fable's structure **via `HIT_PRE` (`−50%` on positive hits after resistance, never additive `+50%` resistance—so a 75% mob is never pushed past 100% into accidental healing!)** plus immunity to root/silence. Each Guarded mob shows **two native cracks** (1 Element + 1 Delivery Shape, each taking **1 pip per hit**, max 2/cast), **plus the universal crack shared by every Guarded creature: triggering ANY Catalyst Reaction strips 2 pips at once!** (Subject to a **2-second per-target reaction cooldown**, default, so multi-hit dual-element gems can't loop reactions in one tick.) At 0 pips, the creature is **Broken for 5 seconds** (default: cannot attack, statuses land, **`HIT_PRE` +50% to all positive damage**). Then Guard returns **+1 pip larger** (capped at base + 2) with **1.5s grace**.

#### What a player sees on a creature (counted)
- **Open-world mobs (0 Guard):** **1 thing** (the 1 active World State—particles/tint + 1 Jade line).
- **Guarded elites:** **2 things**—
  1. **Guard bar:** Silver-amber **outline glow** (flips to bright fractured gold when **Broken**) + overhead `◆◆◆◆ [Lightning · Area]`.
  2. **Primed State:** The 1 active state (`Soaked`, `Rimed`, `Scorched`, or `Soured`) shown as particles/tint + 1 Jade line; when primed, the overhead pips subtly highlight to signal *"ready to catalyze for −2 pips!"*

#### Lineage
- **From Fable's Guard:** Almost the whole Guard frame—uniform pip count, half-damage Guarded posture (moved cleanly to `HIT_PRE`), CC gate, Element + Shape cracks, universal Broken window, +1 pip escalation, recovery grace.
- **From State Alchemy:** World-and-spell states (*Soaked*, *Scorched*, *Rimed*, *Soured*) and intuitive opposite reactions, grounded in water/rain/gases.
- **From Marks:** One state at a time on a target; star-topology rules (4 state entries, no pair grid); triggered payoffs cannot re-trigger reactions (no chains).

#### Risk ledger
- **Primer spam:** *Cured on elites.* Reactions strip 2 pips on a 2s cooldown instead of locking a boss into permanent −75% *Brittle*; escalating pips + grace prevent loops.
- **Reaction matrix bloat:** *Cured.* Only 4 World States exist; new elements plug into existing triggers without expanding a grid.
- **Weak build pressure:** *Improved.* Native Element/Shape cracks break in 1 cast per pip (fast, cheap workhorse stripping), whereas catalyzing costs 2 casts per 2 pips unless you exploit terrain or a teammate—and mismatched builds still pay for the setup.
- **Co-op state interference:** *Turned into a strength!* Because almost any contrasting hit triggers a valid 2-pip reaction, a friend's "wrong" spell on your primed mob usually *cracks 2 pips of the shared Guard* instead of ruining your combo.
- **Formulaic break loop:** *Partially remains!* Because every Broken mob gets the same 5s +50% stun window, repeated dungeon fights can feel slightly rhythmic (mitigated by varied reactions leading *into* Break, and easily upgraded with Path 4's payoffs—see Section 5).
- **Open-world absence:** *Cured.* Everyday 4-state alchemy works on every unguarded monster in the wild.
- **Timing window fragility:** *Cured.* Fable's 0.5s Opening is replaced completely by ping-proof Catalyst Reactions.
- **Engine & cognitive cost:** *Low–Medium.* Keeps Guard and 4-state Alchemy clean and modular; zero settled math changed.
- **Target overload:** *Kept to 2 things on elites* (Guard + 1 primed State)—readable, though one signal busier than Path 1 or Path 3.
- **Status collision:** *Solved cleanly.* World States sit at 1-max; Guarded/Broken are separate `HIT_PRE` posture flags that never overwrite World States.
- **Dual-tax drag:** *Managed.* Catalyzing takes 2 hits for **2 pips** (net 1 pip/hit—matching native cracks' ratio, only slower because of the 2s reaction cooldown).
- **What it makes slightly worse:** A pure **mono-element** staff (say, 4 Fire spells and zero other elements) cannot self-catalyze on dry ground without a water bucket, gas cloud, sword swing, or teammate—pushing players harder toward 2-element staffs or world tools.

#### Worked fights
1. **Open world, solo:** Twilight swamp with three `rottencreatures:swampy` (24 HP each, 0 Guard, standing in shallow water → naturally **Soaked**). **Staff:** Lightning Line (10), Poison Zone (3).
   - *Play:* The swamp itself primes **Soaked** for free. First Lightning Line crosses two Swampy (`10` each) and triggers **Conduct**, arcing `⌈10 × 0.5⌉ = 5` Lightning to the others (15–20 damage across the cluster). One second Line finishes all three in 2 charges—zero Guard pips on fodder, pure world alchemy!
2. **Set place, solo, badly matched:** Flooded grotto with an `alexscaves:deep_one_knight` (60 HP, **Guard 4**; native cracks: **Lightning**, **`area`**). **Staff:** Fire Bolt (6, `projectile`), Poison Zone (3/pulse, `zone`), Summon (4 Physical). Neither Lightning nor `area`!
   - *Sloppy:* Spamming Fire Bolts through Guarded `HIT_PRE` deals `⌈6 × 0.5⌉ = 3` (takes 20 bolts; bar holds 12).
   - *Thoughtful:* Drops **Poison Zone** under the knight (pulse 1 deals `⌈3 × 0.5⌉ = 2` and applies **Soured**) → immediately tags it with **Fire Bolt** (`3` dmg) → triggers **Fester/Purge**, stripping **2 Guard pips** (4 → 2) and dropping resistances −25%! Two seconds later, the Zone's next pulse re-applies **Soured** (`⌈3 × 1.25 × 0.5⌉ = 2`—exact order: step 4 `⌈3 × 1.25⌉ = 4`, step 5 `⌈4 × 0.5⌉ = 2`) → second **Fire Bolt** (step 4 `⌈6 × 1.25⌉ = 8`, step 5 `4`) triggers **Fester/Purge** again → strips the last **2 pips** (2 → 0 → **Broken 5s!**). Inside Broken (+50% `HIT_PRE`, plus *Soured* −25% still ticking!): two Zone pulses land `⌈4 × 1.5⌉ = 6` each (`12`), summoned minion lands 4 blows at `⌈5 × 1.5⌉ = 8` (`32` before armour), and two Fire Bolts land `⌈8 × 1.5⌉ = 12` each (`24`) → over 75 total damage! Solved with 1 Zone, 1 Summon, and 4 Fire Bolts.
3. **Set place, 2 players (co-op):** Dark-forest ruin with a `twilightforest:troll` (60 HP, **Guard 5**; native cracks: **Fire**, **`zone`**) + two plain `twilightforest:kobold` (12 HP each). **Player 1:** Ice Burst (7), Arcane Bolt (6), Blink. **Player 2 (casual friend):** Better Combat iron sword (6 Physical). Neither has Fire or a Zone!
   - *Co-op win:* Player 1 casts **Ice Burst** on the pack (`7` to Kobolds, `⌈7 × 0.5⌉ = 4` to Troll + primes **Rimed**). Player 2 slashes the Rimed Troll (**Physical + Rimed → Shatter!** Deals `⌈6 × 1.5 × 0.5⌉ = 5` before armour and strips **2 Guard pips**, 5 → 3!). Two seconds later, Player 1 re-applies **Rimed** with Ice Burst (`4`, finishing Kobolds) and immediately pops it with **Arcane Bolt** (Universal Catalyst! Strips **2 pips**, 3 → 1!). One more Ice Burst + sword swing breaks the last pip → **Broken (5s)**! Both unload at +50% while the Troll cannot swing back.

#### Skill expression
- **In preparation:** Designing a **Prime + Trigger** pair (cheap workhorse primer + fast catalyst or native shape) while keeping 1–2 Heavy cashers for the 5-second Broken window.
- **In the moment:** Exploiting free world states (luring mobs through puddles/rain/fire to skip priming casts), respecting the 2-second reaction cooldown, deciding whether to use a native crack (fast, 1 pip) or a catalyst (2 pips at once), and holding Heavy charges for Broken.

#### Locked staff, summons, and data growth
- **Locked staff:** Very resilient—any 2-element staff (or 1 element + Arcane, sword, or water/flame) can catalyze any Guard in the pack.
- **Summons:** Physical minions act as steady *Shatter* triggers on *Rimed* targets and shred Broken elites (making them non-overwriting triggers on a 2s cooldown keeps them helpful without stealing control).
- **Data growth:** Adding a new elite takes **one Guard number and two existing tags** (Element + Shape). Adding a new spell needs nothing; its tags already plug in.

#### Engine asks against Cantrip 0.1.0
| Item | Kind | Details & rough size |
|---|---|---|
| Guarded (`-50%`) & Broken (`+50%`) via `HIT_PRE` | **Nothing / Data** | Already built (`cantrip:modify_hit` in step 5)! Needs only `cc_immune` & `cannot_attack` controls (M4 AI hook, shared with any Guard). |
| 4 World States + mutually exclusive "1 state max" group + reaction hook | **Code (Medium, ~110 lines)** | A small `exclusive_group` field on `Defs.Status` (applying a second state in the group either triggers a data-driven reaction or replaces the old one) + 2s reaction cooldown + `Statuses.remove`. |
| Guard count, Element/Shape crack check, 2-pip Catalyst hook, +1 escalation & grace | **Code (Medium, ~120 lines)** | Beside `wards` on `Statuses.Bearer`; reads `hit.element()` and `hit.record().tags()`; fires `GUARD_BROKEN`. |
| `no_heal` control in `Model.Controls` | **Code (Small, ~20 lines)** | For *Soured*'s Fester/Purge reaction. |
| World-state triggers (water → *Soaked*, open flame → *Scorched*, gases) & sword shatter hook | **Code (Small, M2b, ~50 lines)** | Light periodic check on mobs in combat or near players (not every mob in the world). |
| Overhead pips + 2 crack icons + state sync | **Code (Small–Medium, M2b/M4)** | Syncs Guard pips & crack tags + Qualia outline/label writes on change only. |
- **Settled author choices changed:** **None.** Pure percentage math, Wards, >100% healing, Poison opt-out, and rounding all stand intact.

#### How it fails (and what stops it)
- **Degenerate play:** *Dual-Element Gem Instant-Break* (putting G2 Ice on Fire Bolt so every single bolt both primes *Scorched* and immediately triggers *Quench* for 2 pips in 1 click).
- **Guardrails:** (1) A single cast can either **prime** OR **catalyze** on a given target, never both in the same cast ID (1-line check using `castId`—so dual-element bolts still need two casts, and the 2-second reaction cooldown paces them!); (2) Native Element/Shape cracks have *no* 2s cooldown, keeping matched builds plainly faster.

---

### Path 3: Transmuted Forms (*Alchemy Reshapes the Guard's Geometry*)

#### Mechanism
**Built squarely from Gemini's Structural Guard & Break, where State Alchemy does not add percentage multipliers—it *transmutes* one structural defence into another so your staff's delivery shape can crack it.** Wildlife is plain. Substantial foes wear **one visible Structural Form** whose rules reshape hit math:

| Structural Form | How it defends | Direct Break condition | What transmutes it (6s duration, 4s anti-ping-pong cd) |
|---|---|---|---|
| **Aegis** *(2–5 Wards)* | Cantrip's built-in **Wards** (each stops 1 whole spell hit of any size; swords bypass Wards per choice 8.5) | Strip all Wards: rapid multi-hits, zones, minions, or **Arcane** (2 Wards/hit) | **Fire or Dark (*Vitrify / Anchor*):** condenses remaining Wards into **Carapace −4** (Stability = `min(3, wards)`)! |
| **Carapace** *(Flat −4, 3 Stability)* | Subtracts **4 flat** from every hit *before* percentage math (`max(0, amount − 4)`); crushes tiny hits & minions | Land 3 breaching hits (≥4 post-Carapace, i.e. raw ≥8) OR **Lightning** (ignores flat Carapace!) | **Ice / Water / Rime gas (*Quench*):** fractures Carapace into **Brittle Aegis** (Wards = remaining Stability, 0 flat reduction!).<br>**Poison (*Erode*, living only):** halves Carapace (−4 → −2) for 6s! |
| **Dispersed** *(Cohesion 3)* | **+50% res** vs. `projectile` & `summon`; **+3 flat weakness** to `area`, `line`, `zone` | Land 3 `area`/`line`/`zone` hits (max 2/cast) | **Ice or Dark (*Condense / Bind*):** binds it into **Aegis** (Wards = remaining Cohesion, drops `projectile`/`summon` resist to 0%)! |
| **Fed Core** *(rare, e.g. Blaze)* | **150% resistance** to its native element *(heals!)* | Contrasting element (2 hits) | **Arcane (*Unravel*):** suppresses >100% healing down to 0% for 6s! |

**Progress always carries over across a transmutation:** if you cracked 1 of 3 Stability on a Carapace (2 left) and then *Quench* it, it becomes **2 Brittle Wards**, not 3! Breaking *any* Form cancels the creature's active wind-up and inflicts **Exposed (6 seconds, default)**: **0 Carapace, 0 Wards, −75% resistance to all 8 elements**. After 6s, the mob gets **2 seconds of grace** before re-forming its native Form (+1 Ward/Stability, capped at base + 2).

#### What a player sees on a creature (counted)
**1 unified thing** (the creature's current Structural Form + its counter):
1. **Coloured outline glow** (seen through walls): **Iron-slate** = Carapace, **Electric violet-cyan** = Aegis Wards, **Pale misty green** = Dispersed, **Bright gold** = Exposed. (When transmuted, particle bursts show the physical shift—frost cracks for Quenched Wards, glowing slag for Vitrified Carapace.)
2. **Overhead counter tag:** `■−4 (3)` (Carapace), `◈◈◈` (Wards), or `❖❖❖` (Dispersed).
3. **One Jade line:** `Carapace −4 [3] (Heavy / Lightning · Ice → Wards)`—stating both the break and the transmutation right on hover.

#### Lineage
- **From Gemini's Guard & Break:** The structural core—Wards (*Aegis*), Pathfinder 2e flat reduction (*Carapace*), Swarm delivery resistance + flat area weakness (*Dispersed*), Element leverage (Arcane = 2 Wards, Lightning ignores Carapace), and the universal `Exposed` (−75%) payoff.
- **From State Alchemy:** Physical-chemistry transmutation (*Quench*, *Vitrify*, *Erode*, *Condense*, *Unravel*) and water/Rime gas interaction—reframed to rewrite *geometry* instead of adding a damage-multiplier matrix.
- **From Fable's Guard:** Escalating re-form (+1) and recovery grace to stop stunlock loops.

#### Risk ledger
- **Primer spam:** *Cured completely.* Transmuting **never** gives you free vulnerability—it converts one defence into another defence you still have to break! You cannot spam Ice to hold a boss in *Brittle*; you can only turn its Carapace into Wards so your minions can break it.
- **Reaction matrix bloat:** *Cured.* Only 3 core Forms + 4 conversion rules. Adding 100 new mobs adds zero rules.
- **Weak build pressure:** *Best-in-class.* Your staff's **delivery shapes** (multi-hit vs. heavy nuke vs. area/line) AND your **transmutation tools** both matter deeply; a greedy one-shape staff must carry the matching transmutation element or get walled.
- **Co-op state interference:** *Real trade-off (can make slightly worse!).* If Player 1 is a Heavy Sniper ready to smash Carapace, and Player 2 Quenches it into 3 Wards, Player 1's next Heavy Line gets eaten by a Ward! Mitigated by clear visual colour shift + 4s anti-ping-pong cooldown, and turns into fun voice-chat coordination ("don't Quench it—I've got Lines!"), but is a genuine risk in uncoordinated co-op.
- **Formulaic break loop:** *Alleviated on the setup side, modest on the payoff side.* Breaking Aegis, Carapace, and Dispersed all play completely differently—even though every Break lands in the same *Exposed* window.
- **Open-world absence:** *Still its main weakness.* Ordinary wildlife has no Form; meadows stay quiet unless cave/night monsters carry fragile 1-layer Forms (e.g., *Carapace −2 [1]* or *Dispersed [1]*).
- **Timing window fragility:** *Cured.* Zero timing windows; 100% network-safe.
- **Engine & cognitive cost:** *Highest of the four paths.* Asks to add flat resistance/weakness math, delivery-tag lookups, and form-swapping logic (~280–340 lines), and takes a little longer for a brand-new player to internalize than colour pips.
- **Target overload:** *Best-in-class (1 thing on target).*
- **Status collision:** *Cured.* Only one Form exists at a time.
- **Dual-tax drag:** *Very low.* One cheap transmutation tap converts the defence immediately (keeping prior progress), and matched staffs skip transmutation altogether.

#### Worked fights
1. **Open world / cave, solo, badly matched:** Magnetic cavern. One `alexscaves:mine_guardian` (60 HP, Construct: Poison 100; **Carapace −4 [3 Stability]**). **Staff:** Summon + G1 (two 4-dmg Physical minions), Fire Bolt + G2 (adds Ice, −2 dmg → 4 Fire + 4 Ice per cast), Poison Zone (3).
   - *Sloppy:* Minions deal `4 − 4 = 0`; Poison deals 0 (Construct); dual bolts deal `4 − 4 = 0` Fire and `4 − 4 = 0` Ice! Complete bounce.
   - *Thoughtful:* The Ice hit on the dual bolt (or luring the Guardian into a cave puddle) triggers **Quench!** For 6s, `Carapace −4 [3]` transmutes into **Brittle Aegis [3 Wards]** (0 flat reduction!). Instantly the two minions hit once each (2 Wards gone!) and one dual bolt strips the 3rd Ward with Fire and lands `4` Ice → **EXPOSED (6s: 0 Carapace, −75% all!)**. Inside Exposed, both minions swing for `⌈4 × 1.75⌉ = 7` each per second (42 dmg in 3s) and two dual bolts hit for `7` Fire + `7` Ice = 14 each (`28`) → `74` total! The "hard-countered" Summoner engineered the Guardian's armour into Wards and shredded it.
2. **Set place, solo, badly matched:** Shadow ruin. One `twilightforest:wraith` (40 HP, **Aegis [5 Wards]**, regens 1 Ward/6s) + three `minecraft:cave_spider` (12 HP each, **Dispersed [1]**: +50% res vs `projectile`/`summon`, +3 flat weakness to `area`/`line`/`zone`). **Staff:** Fire Bolt (6), Lightning Line (10), Blink + G6 (6 Arcane `area` burst). No multi-hit, no minions, no Arcane bolt!
   - *Sloppy:* Fires Lightning Lines into the Wraith's 5 Wards → 0 damage, empties 5 of 6 charges! Shoots Fire Bolts at Spiders → `⌈6 × 0.5⌉ = 3` each (takes 12 bolts).
   - *Thoughtful:* Blinks out of the Spider cluster with **Blink + G6** (`6 + 3 = 9` Arcane `area` to all three!), then threads **1 Lightning Line** (`10 + 3 = 13`!) to wipe all three Spiders. Next, taps the Wraith with **1 Fire Bolt** → **Vitrify!** Its 5 Wards condense into **Carapace −4 [3 Stability]** for 6s! Now **Lightning Line** (*ignores flat Carapace!*) lands full `10` per cast and cracks 1 Stability each: 3 Lines (`30` dmg) shatter Carapace → **Exposed** (−75% all), and 1 Fire Bolt finishes it for `⌈6 × 1.75⌉ = 11` → `41` total!
3. **Set place, 2 players (co-op):** Deep cavern arena with an `alexscaves:magnetron` (80 HP, Construct: Poison 100; **Carapace −5 [3 Stability]**) + a `mowziesmobs:foliaath` (40 HP, **Dispersed [2]**). **Player 1 (Sniper):** Heavy Physical Spike (illustrative 12 Physical `projectile`), Ice Bolt (6). **Player 2 (casual friend):** Fire Burst (7 `area`) + Better Combat iron sword (6 Physical).
   - *Co-op win:* Player 2 throws two Fire Bursts (`7 + 3 = 10` each!) to break the Foliaath's Dispersed form cleanly. Meanwhile, Player 1 deliberately **does NOT Quench** the Magnetron—because Player 1's 12-dmg Heavy Spike breaches Carapace −5 directly (`12 − 5 = 7 ≥ 4`, cracking it in 3 hits for `21` dmg → **Exposed!**). Once Exposed drops Carapace to 0 and opens −75% all, Player 2 jumps in with Fire Burst (`⌈7 × 1.75⌉ = 13`) and iron sword swings (`11` before armour) while Player 1 lands `⌈12 × 1.75⌉ = 21`! *(Had Player 2 been a Summoner instead, Player 1 WOULD have Quenched Carapace into Wards—real tactical choice based on who you're fighting beside!)*

#### Skill expression
- **In preparation:** Matching your staff's **delivery geometry** with one deliberate **transmuter** (a Summoner packs Ice to turn Carapace into Wards; a Heavy Sniper packs Fire or Dark to condense Wards into Carapace).
- **In the moment:** Reading silhouettes immediately, choosing *whether* to transmute (especially in co-op!), spending workhorse AoEs on Dispersed packs, and holding Heavy nukes for the 6-second Exposed window.

#### Locked staff, summons, and data growth
- **Locked staff:** Strong—one transmutation element opens the one structural Form your staff's delivery shape hates.
- **Summons:** Minions shred Aegis Wards and punish Exposed windows; Carapace forces summoners to pack Ice (Quench), Poison (Erode), or a heavy breaker instead of idling.
- **Data growth:** Every new modded creature picks **1 Form** (or none) and a size (2–5). Delivery tags already live on every spell.

#### Engine asks against Cantrip 0.1.0
| Item | Kind | Details & rough size |
|---|---|---|
| Hit-count Wards (`Aegis`) | **Nothing** | Already built in `Statuses.java` & `Battle.hit()` step 6! |
| Flat resistance & flat weakness + delivery-tag resistance lookup | **Code (Medium, ~110 lines)** | Add optional flat delta `max(0, amount − flatResist + flatWeak)` right before step 4 in `DamageFunction.java`, and let `Resistances.of` check `hit.record().tags()`. |
| Carapace Stability, Dispersed Cohesion, Exposed Break & re-form grace | **Code (Medium, ~120 lines)** | Stored beside `wards` on `Statuses.Bearer`; report remaining wards in `WARD_LOST` (~2 lines); fire `GUARD_BROKEN` to apply `Exposed` and cancel wind-ups (M4 AI hook). |
| Form Transmutation rules (carry-over count, 6s timer, 4s anti-ping-pong cd) | **Code (Medium, ~80 lines)** | Triggered in `Battle.hit()` on matching element; swaps Form preserving remaining count (`min(cap, current)`). |
| Element Form-leverage flags (`ward_break`, `ignores_flat`) | **Code (Small, ~35 lines)** | Small data flags on `Defs.Element` read in `Battle.hit()` & `DamageFunction`. |
| Starting Forms on `creature_kind` / `creature` + overhead tag sync | **Code (Small–Medium, ~60 lines + M2b/M4)** | Applied at spawn; synced through Qualia outlines + overhead tag. |
- **Settled author choices changed:** **This path openly asks to change two settled rules:** (1) add **flat resistance/weakness** beside percentage resistances, because pure percentages treat a 3×2 multi-bolt identically to a 6-damage heavy strike—flat thresholds are what make hit cadence a real mechanical axis; and (2) let resistances key on **delivery tags** (`projectile`, `area`, `line`, `zone`, `summon`) alongside element tags. Keeps all 8 elements, additive percentages, >100% healing, Poison opt-out, Wards, and `UP` rounding intact.

#### How it fails (and what stops it)
- **Degenerate play:** *Lightning + Arcane Omni-Breaker* (Lightning ignores Carapace + Arcane strips 2 Wards + Arcane unravels Fed Cores—bypassing transmutation completely).
- **Guardrails:** (1) Lightning ignoring Carapace still respects `Dispersed` (+50% res vs single bolts) and Fed Cores (*Storm-Fed* heals from Lightning!); (2) Dual-element gems cut base damage per hit (like G2's −2), making split Lightning bolts fall below heavy breach thresholds unless paired with a real Heavy line; (3) Form-transmutation's 4s cooldown stops rapid form-flickering exploits.

---

### Path 4: Crucible Break (*The Guard Detonates the State You Load Into It*)

#### Mechanism
**Guard is a sealed pressure vessel; State Alchemy is the payload you pack inside it before it shatters.** On **unguarded open-world mobs** (0 Guard), your paid spells leave **1 active Temper** (at most one per mob), and a *different* element pops it immediately at **half strength** (snappy open-world casting!). On **Guarded elites** (2–5 pips; while Guarded, **`HIT_PRE` −50% on positive hits** and CC-immune), a Temper **cannot pop while Guard holds**—it steeps inside the Guard. Only **paid, non-periodic hits** change the loaded Temper (so zones, minions, and triggered effects never scramble your payload!).

What strips Guard pips? Fable's **3 cracks** (max 2 pips/cast): **1 Element**, **1 Delivery Shape**, and **1 Wide-Window Stance Opening** *(see the Timing Box below for both the wide-window version and the zero-timing version!)*.

**Crucial order rule on the breaking hit:** When a hit cracks the **final pip** (to 0), the engine **detonates whatever Temper was ALREADY loaded** (or the breaking hit's own element if none was loaded yet)—so you can deliberately load *Scorched* on pip 1 and then crack pip 0 with a *Lightning Line*! For **5 seconds** (default), the creature is **Broken** (cannot attack, **`HIT_PRE` +50% damage**) **plus your loaded Temper's Break Alchemy goes off** (just **6 one-line rules**, zero 8×8 matrix):

| Loaded Temper | Applied by | Crucible Break Payoff (fires at pip 0) |
|---|---|---|
| **Scorched** | Fire | **Meltdown:** 8 Fire burst in 3-block radius (clears escorts!) + Burning (5s) |
| **Rimed** | Ice | **Shatter:** roots target 3s + adds −50% Physical & Lightning during Break |
| **Charged** | Lightning | **Overload Arc:** chains 6 Lightning to up to 3 nearby foes + refunds **1 workhorse charge** to the breaker |
| **Soured** | Poison | **Blight:** 10 Poison lump + blocks all healing & regen (`no_heal`) for 6s |
| **Unbound** | Arcane | **Rupture:** wipes **ALL positive resistances (even 150% Fed!) down to 0%** for the 5s Break window |
| **Hallowed / Dread** | Holy / Dark | **Purge:** strips all Wards/buffs, mutes dungeon tricks for 8s, and grants the breaker **1 Ward** |

*(Physical spells/stabs crack Shapes & Openings without overwriting a loaded elemental Temper—or load **Sundered** [ignores armour during Break] if none is loaded.)* After Break ends, Guard returns **+1 pip larger** (capped at base + 2) with **1.5s grace**.

> **The Timing Fork (weighing the dropped rhythm knack):**
> - **How wide:** **1.5 to 2.0 seconds** (30–40 ticks)—never a 0.5s twitch parry or beat-matching rhythm! It opens only during a mob's long, committed action or recovery (a Troll's post-slam recovery, a Blaze's hover volley, a Skeleton Druid's healing chant), telegraphed by a sharp white outline flash.
> - **Why it survives a real connection:** At 150 ms ping (3 ticks), a 30–40 tick window still leaves 1.2–1.7 seconds of server-accepted margin after latency and bolt travel—testing *observation and patience*, not millisecond reflexes.
> - **What Path 4 looks like WITHOUT any timing window:** Drop the Stance Opening completely and replace Crack 3 with either **(a) a World Ban** (from Fable's Bans: bright light, water, worked iron, or a gas cloud—while the Ban holds, any hit cracks 1 pip, zero latency sensitivity, huge builder appeal!) or **(b) Overload** (every 2nd paid cast cracks 1 pip even if unmatched—slow, charge-costly, 100% network-proof). The entire Crucible Break identity stays intact either way!

#### What a player sees on a creature (counted)
- **Open-world mobs:** **1 thing** (the 1 active Temper tint/particles + 1 Jade line).
- **Guarded elites:** **2 things** (visually merged into one read)—
  1. **Guard pips & cracks** (`◆◆◆◆ [Holy · Line]` overhead) + outline flash on Stance Opening (if kept).
  2. **Loaded Temper:** The **outline glow and overhead pips themselves dye into the loaded Temper's colour** (orange pips = *Scorched* loaded, cyan = *Rimed*, violet = *Unbound*), plus 1 Jade line: `Guard 4 (Holy / Line) · Loaded: Unbound`.

#### Lineage
- **From Fable's Guard:** Uniform pips, `HIT_PRE` half-damage Guard, Element + Shape + Opening cracks, Broken stun, +1 pip escalation, grace window.
- **From State Alchemy:** Elemental Break transmutations (*Meltdown*, *Shatter*, *Rupture*, *Blight*), anti-wall resistance wiping (*Unbound*).
- **From Marks:** The 1-state-at-a-time rule, star-topology 6-rule payoff table (zero pair matrix!), paid-cast-only loading, no chaining.
- **From Bans (no-timing variant):** World conditions serving as Crack 3.

#### Risk ledger
- **Primer spam:** *Cured on elites.* You cannot pop a Temper on an elite without cracking its Guard first; on wild mobs, each Temper requires a different element to pop and gives half-strength payoff.
- **Reaction matrix bloat:** *Cured.* One Break payoff per element (6–7 entries total); adding a new element adds 1 file and touches nothing else.
- **Weak build pressure:** *Strong.* Element/Shape cracks reward matching your staff to the dungeon, AND choosing *which* Temper to load for a room's puzzle (AoE *Meltdown* vs. resistance-stripping *Rupture* vs. anti-heal *Blight*) makes staff slots matter deeply.
- **Co-op state interference:** *Real trade-off (can make worse!).* Because any player's paid cast on pips ≥2 replaces the loaded Temper, an uncoordinated teammate can accidentally swap your *Unbound* into *Scorched* right before pip 0! (Mitigated by paid-only loading—zones, minions, and Physical hits never overwrite—and dyed pips showing everyone what's loaded; optional strict guardrail: lock the Temper on the final pip!)
- **Formulaic break loop:** *Cured.* Breaking the exact same Troll plays completely differently depending on whether you engineered a *Meltdown*, *Shatter*, *Overload Arc*, or *Rupture* Break!
- **Open-world absence:** *Cured.* Plain mobs get instant half-strength Temper pops on contrasting casts.
- **Timing window fragility:** *Explicitly managed (or removed).* 1.5–2.0s survives real lag, though it still depends on modded mobs having readable stances (M4 work); swapping Crack 3 to World Ban or Overload removes the risk entirely.
- **Engine & cognitive cost:** *Medium.* Clean extension of `Statuses` + `Battle.hit()`; if Stance Opening is kept, needs M4 stance hooks on guarded mobs.
- **Target overload:** *Manageable (2 things, visually fused into dyed pips).*
- **Status collision:** *Cured.* Loaded Temper sits dormant inside Guard and transforms into the Break payoff on pip 0.
- **Dual-tax drag:** *Very low.* Normal cracking hits already load a Temper for free; you only spend an extra tap if you specifically want a *different* element's Break payoff than your cracking spell's.

#### Worked fights
1. **Open world, solo:** Dusk forest clearing with three `twilightforest:mist_wolf` (22 HP each, 0 Guard). **Staff:** Ice Burst (7), Fire Bolt (6).
   - *Play:* Zero Guard pips! Ice Burst hits all three for `7` and leaves **Rimed**. Fire Bolt pops **Rimed** immediately at half-Break strength (1.5s root + −25% bonus → `⌈6 × 1.25⌉ = 8`, total `15`); one more Fire Bolt finishes each wolf cleanly.
2. **Set place, solo, badly matched:** Nether fortress bridge with a **Flame-Fed** `minecraft:blaze` (40 HP, Fire 150% [heals!], **Guard 3**; cracks: **Ice**, **`zone`**, **1.8s hover-volley Opening**). **Staff:** Fire Bolt (6), Fire Burst (illustrative 7 Fire `area`), Arcane Bolt (illustrative 6 Arcane `projectile`), Blink. No Ice, no Zone, and Fire heals the Blaze!
   - *Sloppy:* Fire Burst heals Blaze for `⌊7 × 0.5⌋ = 3` (step 4 stops before Guarded `HIT_PRE`).
   - *Thoughtful:* Waits for the Blaze's telegraphed **1.8s volley hover** (outline flashes white!) and fires **Arcane Bolt** (`⌈6 × 0.5⌉ = 3`, strips 1 pip, AND dyes the pips violet = **Unbound** loaded!). Repeats across two more hovers (`9` Arcane total; Guard 3 → 0!). **CRUCIBLE BREAK (`Rupture`!)**: for 5s, the Blaze cannot shoot, takes `+50%` `HIT_PRE` damage, **AND *Unbound* wipes its Fire 150% resistance down to 0%!** Immediately the Fire mage dumps **Fire Burst** (`⌈7 × 1.5⌉ = 11`) + **3 Fire Bolts** (`⌈6 × 1.5⌉ = 9` each = `27`) → `9 + 11 + 27 = 47`! *(In the zero-timing World Ban variant: splash/bucket water wets the Blaze so Arcane Bolts crack all 3 pips without waiting for hovers!)*
3. **Set place, 2 players (co-op):** Ruined keep with a `twilightforest:skeleton_druid` (50 HP, **Guard 4**; cracks: **Holy**, **`line`**, **1.8s heal-chant Opening**; mends allies) + three plain `twilightforest:redcap` (20 HP each). **Player 1:** Fire Bolt (6), Lightning Line (10). **Player 2:** Poison Zone (3/pulse), Summon (4 Physical).
   - *Co-op win:* Player 1 threads three **Lightning Lines** through Redcaps into the Druid (`line` crack: Guard 4 → 1; `15` dmg to Druid, `30` across lined-up Redcaps). Now the pair has a tactical choice!
     - *Crowd-wipe play:* Player 1 taps the Druid once with **Fire Bolt** (paid cast dyes the last pip orange = **Scorched** loaded; Player 2's Poison Zone pulses and Physical minions never overwrite it!). Then Player 1 fires the 4th **Lightning Line** → cracks pip 0 → **existing Temper (*Scorched*) detonates as *Meltdown***! An 8-Fire burst blasts the Druid AND wipes the wounded Redcaps, while the Druid is Broken and can't heal!
     - *Boss-burn play:* Instead of Fire, Player 2's initial paid cast of **Poison Zone** loads **Soured** right before the 4th Line → **Blight Break** deals 10 Poison and blocks the Druid's healing for 6s while Player 2's minions shred it at +50%!

#### Skill expression
- **In preparation:** Building a **Cracker + Loader + Casher** staff (one fast Element/Shape cracker, one utility element for your favourite Crucible payload like *Unbound* or *Meltdown*, and a Heavy finisher).
- **In the moment:** Choosing *which* Crucible Break fits the room right now (crowd clear vs. resistance strip vs. charge refund vs. anti-heal), loading the desired Temper right before the final pip, and (if Stance Opening is kept) reading telegraphed stances without wasting casts.

#### Locked staff, summons, and data growth
- **Locked staff:** Very strong—Crack 3 (Wide Stance OR World Ban/Overload) guarantees every staff can break any Guard, and **Unbound (Arcane)** lets even a mono-element mage break through a 150% Fed elemental boss.
- **Summons:** Minions never overwrite a caster's carefully loaded Temper, can crack `summon`-weak Guards, and cash in hard during *Shatter* or *Sundered* Breaks.
- **Data growth:** New creatures take 1 Guard number + 2 existing tags. New elements optionally add 1 Temper file. No chart ever grows.

#### Engine asks against Cantrip 0.1.0
| Item | Kind | Details & rough size |
|---|---|---|
| Guarded (`-50%`) & Broken (`+50%`) via `HIT_PRE` | **Nothing / Data** | Built (`cantrip:modify_hit`); `cc_immune` & `cannot_attack` are M4 controls (shared). |
| Guard pips + Element/Shape crack check + escalation + grace | **Code (Medium, ~120 lines)** | Beside `wards` on `Statuses.Bearer`; fires `GUARD_BROKEN`. |
| Loaded Temper slot (1 max/mob, paid-only replace, detonate-existing on pip 0, half-strength pop on 0-Guard mobs) | **Code (Medium, ~110 lines)** | Clean hook in `Battle.hit()` right before/at Break; triggers data-defined Break pieces under existing depth & budgets! |
| `wipe_positive_resistances` (`Unbound`) & `no_heal` (`Soured`) controls | **Code (Small, ~35 lines)** | Checked in `Battle.hit()` step 4 (`if (r > 0 && wipePos) r = 0`). |
| Wide Stance Opening hook *(only if timing variant kept)* | **Code (Medium, M4, ~90 lines + per-mob hooks)** | `Battle.setStanceOpen(mob, ticks)` driven by M4/EntityJS animations & vanilla attack-cooldown hooks; **0 lines if replaced by Overload**, ~45 lines if replaced by World Ban. |
| Dyed overhead pips + outline sync | **Code (Small–Medium, M2b/M4)** | Qualia outline + overhead pip display coloured by active Temper. |
- **Settled author choices changed:** **None.** Pure percentage math, additive resistances, >100% healing, Poison opt-out, Wards, and `UP` rounding all stand untouched (`Unbound` is simply a temporary 5-second status control).

#### How it fails (and what stops it)
- **Degenerate play:** *Always load Unbound* (ignoring all other Tempers because wiping resistances + +50% Broken feels universally safe) or *Always load Overload Arc* for infinite workhorse spam.
- **Guardrails:** (1) On any mob with 0% resistance, *Unbound* adds **zero** extra damage or crowd clear—*Meltdown* (8 AoE), *Shatter* (3s root + −50% Phys/Light), and *Blight* (10 lump + anti-heal) crush it wherever resistances aren't a wall; (2) *Overload Arc* restores 1 *workhorse* charge only (never Heavy charges) and respects `include_free: false`.

---

## 4. Expansions

Each expansion sits cleanly outside the core. Every path above can ship and play completely without any of these; add whichever ones pull the pack's other systems into magic.

| Expansion | What it is | Fits paths | What it adds | What it costs | Ship without it? |
|---|---|---|---|---|---|
| **E1. Gas & World Chemistry Bridge** | Connects Faetouched's real layered gases (`gases.md`: vented `rime`, `scalding_steam`, `bog_miasma`, `chlorine`, `glimmermist`, `firedamp`) plus water and open flame to combat states/Mantles, and lets Fire/Ice spells react back with clouds (igniting `firedamp`, condensing `steam` to water). *(Note: `rime` is collected from blue/packed ice in snowy biomes, never natural clouds—making player-vented gas traps a true engineer tool!)* | **All 4** (richest in **1, 2, 3**) | Unifies the engineer's gas network and Create vents/canisters with magic; lets players prepare battlefields or weaponize dungeon clouds. | Small KubeJS/Heddle bridge listening to gas `entityInside` + spell impact hooks; must cap checks so big clouds stay cheap. | **Yes.** All paths run spell-only first. |
| **E2. Fae Bans as Dungeon Overrides** *(from Fable's Bans)* | Gives signature fae creatures (`wraith`, `redcap`, `skeleton_druid`, EntityJS bosses) a folklore Ban—bright light, running water, worked Cold Iron (`iron_block`, `iron_bars`, `chain`, `faetouched:steel_block`), or a rung bell. While broken, the Ban halts Mantle regen, mutes tricks, or acts as Crack 3. | **1, 2, 4** *(premier no-timing Crack 3 for Path 4!)* | Gives non-caster builders and Create contraptions (e.g., a mechanical bell defending a workshop from Redcaps!) a starring combat role. | Medium: world-state checks on nearby mobs + dungeon architecture built around withholding easy Bans. | **Yes.** |
| **E3. Stave Carving, Inscription & Gem-Qualia Synergies** *(Stint + Qualia)* | Lets stave frames (`school`), traced inscriptions (`theme`), and high-grade gem Qualia alter the Guard/Alchemy loop itself—not just +10% damage (e.g., Sorcery frame +1s Break; Ritualism frame lets a zone's initial cast crack/prime; *Quench* inscription refunds 1 charge on Break; high gem clarity extends Aftermath). | **All 4** | Connects carving, tracing, and gem-vein mining directly into combat decisions instead of flat stat sticks. | Small–Medium: data-only once 2–3 new stat/trigger hooks (`break_duration`, `on: guard_broken`) exist in Cantrip M3/M5. | **Yes** (M3/M5 content). |
| **E4. Break Refunds & Fed Reprisals** *(Tempo Economy)* | **Break Refund:** cracking pip 0 refunds 1 charge to the breaking workhorse spell (or 1 heavy charge on a trinket). **Fed Reprisal:** healing a >100% Fed creature (`cantrip:healed`, already in 0.1.0!) restores **1 Guard/Mantle pip** (capped at max). | **All 4** (Fed Reprisal shines in **1, 3**) | Turns Guard-Breaking into real dungeon stamina (SMT-style tempo) and makes sloppy >100% healing visibly repair the enemy's guard instead of just adding 3 HP. | Tiny: ~30 lines (`cantrip:add_guard` piece) + data triggers on existing `HEALED` / `GUARD_BROKEN` events. | **Yes.** |
| **E5. Guard-Gated Creature Tricks** *(M4 AI Behaviours)* | Each signature dungeon mob gets one unmistakable trick active while Guarded/Mantled and **shut off while Broken/Aftermath** (`wraith` blinks, `skeleton_druid` heals, `magnetron` pulls, `foliaath` ambushes). | **All 4** | Elevates Breaking from "bigger numbers" to "turn off the thing killing us." | Medium–Large (open-ended): custom EntityJS / M4 AI hook per creature trick. | **Yes.** Numbers and states work on day one; tricks layer in gradually. |
| **E6. Melee-Staff Catalyst Strikes** *(Choice 8.14)* | Adds a `cantrip:staff_melee` event on Better Combat `wand` stabs with the attuned staff, letting close-range stabs crack Physical/Iron Guards, trigger *Shatter* on *Rimed*/*Brittle*, or detonate a Crucible at zero charge cost. | **All 4** | Enables the melee-mage playstyle the author mused about, and gives a thrilling, risky close-range option when low on charges. | Small–Medium (M2b/M3): one NeoForge melee-hit listener into `Battle`. | **Yes.** |
| **E7. Dungeon Foresight & Auto-Codex** | Visual clues at dungeon doors (frost crystals, basalt heat, mist wisps) plus Spellbook Codex entries that automatically record a creature's Mantles, Cracks, and Aftermaths once you've broken it once. | **All 4** | Solves locked-staff homework at the workstation without hiding live combat cues. | Small–Medium (M3/M5): Codex UI tab + `PlayerData` seen-set. | **Yes.** |

---

## 5. Where the paths can be mixed, and where they cannot

If none of the four paths is your exact ideal whole, these pieces move cleanly—and these combinations break.

### Clean mixes (move freely)
- **Path 1's 1-pip open-world scaling → Paths 3 or 4:** Give cave/night monsters fragile 1-Ward / 1-Stability Forms (Path 3) or 1-pip mini-crucibles (Path 4) so the exact same pip rule teaches itself in the open world with zero grind.
- **Path 4's Player-Authored Break Payoffs → Path 2:** Keep Path 2's 4-state Catalyst Guard, and let the **Catalyst reaction that lands the breaking blow** determine the Break bonus (*Quench Break* = blind + burn clear; *Conduct Break* = chain arc; *Shatter Break* = root + Physical bonus; *Fester Break* = anti-heal)—fixing Path 2's one "formulaic Break" weakness!
- **Path 2's `HIT_PRE` −50% Guarded posture → Path 4 (already used) or any non-Mantle Guard:** Always prefer `HIT_PRE` halving over `+50%` additive resistance whenever base resistances exist, so Guarded never pushes a 75% mob past 100% into accidental healing.
- **Path 1's Overload tax (≥8 dmg or every 2nd paid cast) → Path 4:** Cleanest zero-timing replacement for Path 4's Stance Opening if you don't want Fae Bans in the core.
- **Path 3's Aegis (built-in Wards) on specific shielded mobs inside Paths 1, 2, or 4:** Works cleanly *so long as* an Aegis mob uses Wards **instead of** Guard pips, never beside them.

### Combinations that break (avoid)
- **Path 1's Mantle resistances + Path 2's 50% Guarded DR on one mob:** Double-tax sponge! Physical 75% plus `HIT_PRE` −50% crushes 6-damage spells into 1. Pick one: either the Mantle sets the resistance (Path 1) or Guarded halves uniformly (Paths 2 & 4).
- **Path 2's 4-state Catalyst reactions + Path 3's Structural Transmutations on one mob:** Status collision and readability collapse. Hitting a Carapace mob with Ice must mean *either* "turns Carapace into Wards" *or* "applies Rimed waiting for Physical"—never both.
- **Path 3's Flat Carapace + Fable's pip-per-hit Guard on one mob:** Contradictory math. Flat Carapace punishes rapid small hits; uniform pips reward rapid small hits. Keep them on separate systems (or separate creatures).
- **Simultaneous Wards AND Guard pips on one mob:** Two competing hit counters on one head. Because Cantrip's Wards cancel hits at step 6 before step 8, a player hitting a crack sees a Ward pop while the Guard pip stays stuck—deeply confusing. Never stack Wards on top of a Guard bar.
- **Path 2's "reactions pop immediately" + Path 4's "Temper waits inside Guard until Break":** Directly opposed state lifecycles. If you want Path 2's mid-Guard 2-pip Catalyst cracks *and* Path 4's custom Break payoffs, have the *breaking reaction itself* choose the Break (the clean mix above), not a stored dormant Temper.

---

## 6. What could not be settled on paper

No amount of spreadsheets can answer these six structural questions—only a real play stop in Minecraft (M2b/M4) will show the truth:

1. **Multi-mob 3D legibility under real rendering limits.** Qualia's coloured outlines and overhead pip tags reach every mob (including GeckoLib and EntityJS), whereas texture tints do not. Only fighting 5–6 mixed mobs in a lit cave—with shaders on and off—will show whether **2 signals per elite** (Paths 2 and 4) stays effortless to read or whether **1 unified signal** (Paths 1 and 3) is strictly required.
2. **Full-dungeon charge stamina under setup taxes.** All four paths pass 1-room arithmetic cleanly, but a real dungeon chains 4–6 rooms before a recharge site. Play testing will show whether spending workhorse charges on priming/transmuting feels tense and rewarding, or starves the staff unless **Break Refunds (Expansion E4)** move into the core.
3. **Whether Path 4's wide Stance Opening actually reads on modded mobs.** A 1.5–2.0s window survives real network latency on paper, *if* modded creatures (Twilight Forest, Alex's Caves, Mowzie's Mobs) have clean, server-observable attack/recovery states. If most non-EntityJS mobs lack clear server wind-ups, Path 4 should drop the stance window for a World Ban or Overload crack at once.
4. **Co-op friction vs. co-op fun on Path 3 and Path 4.** Does a friend accidentally Quenching a Sniper's Carapace (Path 3) or overwriting a loaded Temper on pip 2 (Path 4) feel like lively banter between friends—or constant annoyance that makes **Path 1** and **Path 2**'s collision-free co-op far better for this group?
5. **1-pip open-world Mantles (Path 1) over hours of casual play.** Seeing a single pip on wild night mobs looks ideal on paper for teaching one rule everywhere; only normal survival play will show whether it delights a casual builder or feels like combat clutter while gathering wood.
6. **Server tick cost of Qualia writes in big AoE bursts.** Qualia reconciles and syncs on every entity write; an `area` spell dropping pips on 10 mobs simultaneously triggers 10 reconciles in one tick. Profiling that burst under `spark` in M2b will confirm whether overhead pips should travel through Qualia or a lightweight Cantrip-own sync message while Qualia handles the coarse state/outline changes.

---

*If pushed for a single one-line lean after giving all four a fair hearing:* **Path 1 (*Living Mantles*)** gives the cleanest 1-thing-on-target readability and strongest open-world-to-boss unity with zero settled-rule changes, while **Path 3 (*Transmuted Forms*)** is the most mechanically original engineering puzzle if you are happy to add flat Carapace math.

---

## Direction

- **Focus and structure:** Built the workshop around the **four genuinely different causal joints** between State Alchemy and Guard—Identity (*Living Mantles*), Key (*Catalyst Guard*), Transmutation (*Transmuted Forms*), and Payload (*Crucible Break*)—so each path plays, reads, and scales differently rather than shuffling names or numbers. Both round-two Guards (Fable's pip-and-crack Guard and Gemini's structural Wards/Carapace/Swarm Guard) were treated as first-class raw material, and the fork map shows explicitly where they diverge.
- **Author priorities honoured:** Addressed the 2026-12-13 rhythm/latency call head-on (Paths 1–3 need zero timing windows; Path 4 evaluates a generous 1.5–2.0s stance window alongside explicit zero-timing alternatives); anchored all visual counts in Qualia 0.9.0's real renderer reach (glow outlines seen through walls, overhead pips, Jade lines); chose and justified concrete default numbers rather than handing back feel questions; kept every engine ask audited directly against Cantrip 0.1.0's built Java classes (`Battle.java`, `DamageFunction.java`, `Resistances.java`, `Statuses.java`, `Model.java`, `Defs.java`, `Builtins.java`).
- **Key paper catch baked into the designs:** Checking Cantrip's additive resistance math revealed that applying a blanket `+50%` Guarded resistance would push any 75%-resistant mob to `125%` (causing accidental >100% healing!). Paths 2 and 4 therefore place Guarded (`-50%`) and Broken (`+50%`) on Cantrip's built-in `HIT_PRE` step (step 5), avoiding accidental healing and preserving Poison opt-outs cleanly.
- **Assumed or invented working details (all provisional):** Working names (*Living Mantles*, *Catalyst Guard*, *Transmuted Forms*, *Crucible Break*, and Mantle/Temper labels like *Brine Hide*, *Blight Husk*, *Parched*, *Rupture*), default durations/caps (5–6s Break/Aftermath, 1.5–2s grace, 2s reaction cooldown, +2 pip escalation cap, Carapace −4 / Stability 3), illustrative HP and Mantle/Guard assignments for the verified dump creatures, and three illustrative non-slice spells (*Arcane Bolt*, *Fire Burst*, *Heavy Physical Spike*) scaled to the vertical slice's 6–12 damage band.

---

## Summary

Interlacing State Alchemy and Guard turns on **six forks**: (F1) causal joint—Guard *is* State, Reaction *cracks* Guard, Alchemy *transmutes* Guard form, or Break *detonates* loaded State; (F2) intact protection—`HIT_PRE` half-damage, structural flat/ward geometry, or Mantle-specific resists; (F3) mismatched-staff escape—catalyst reaction, transmutation, Overload tax, wide 1.5–2s stance, or World Ban; (F4) open-world presence—1-pip Mantles, 0-Guard alchemy, or quiet meadows; (F5) Break author—fixed, creature Mantle, or player Temper; and (F6) matrix-free topology. Four full paths (**Living Mantles**, **Catalyst Guard**, **Transmuted Forms**, **Crucible Break**), seven Faetouched expansions, mix rules, and play-test questions follow.

Problems hit:
- One `git grep` command on `knowledge/systems/gases.md` was refused by `tools/agy-guard.js` for containing shell metacharacters (quotes and `|`); read the relevant reactions section of `knowledge/systems/gases.md` directly with the file viewer instead.
