# The staff design through ten builds: Gemini Neon XHigh's analysis

Whole and unedited, the reply of a Gemini Neon XHigh run (gemini-4-neon-xhigh, `tools/agy.js creative writer`) of 2026-12-15 to `prototypes/magic/staff-builds-brief.md`, on the author's word. Names and numbers are working drafts, none of them taken by the author; the plan session's check of its arithmetic is in its log entry, not here.

---

## Work

# Cantrip Staff Design: Ten Attempts to Break It, and the Limits That Hold

*Every name for a frame, wood, gem cut, glyph, enchantment, curio, and named effect below is a working label for you to rename. Every recommended number is a default with a mechanical reason.*

---

## 1. The Seams

Looked at one piece at a time, Cantrip's math is locked tight: percentages sum instead of compounding, triggers stop at depth 4 and 24 actions per tick, and breaks have a 5-second lockout. Put all six parts of the 2026-12-15 staff together, though, and **seven structural seams** open right where parts meet.

1. **Cross-stat multiplication across Frame, Wood, and Glyph** *(Critical).* Additive math only stops multipliers *within one stat*. Damage output is a product of separate stats: `damage × num_projectiles × damage_types`, `damage × (duration / pulse)`, and `num_summons × minion_damage × minion_duration`. Because Frames buff playstyle stats (`num_projectiles`, `duration`, `num_summons`) while Woods buff element stats (`damage`, `radius`), they hand players two separate factors of a multiplication. Add a hyperbolic denominator like `pulse` (floored at 1 tick) or `recovery` (floored at 0), and purely additive stats yield **5× to 10×** damage.
2. **Dual-element double-dipping** *(Critical).* A glyph that adds a second damage type makes the spell deal its single `damage` stat **twice**—once per element—and gives the spell both element tags. Any Wood or Frame buffing both tags stacks onto that one `damage` stat and gets collected twice per cast.
3. **Quadratic $O(N^2)$ AoE break cascades** *(Severe).* Marking break-effect hits `from_break` stops a break effect from setting off another break effect, **not** from damaging other creatures. When one area spell breaks 6 clustered small mobs (meter 5) at once, *the paid spell* broke all 6, so all 6 independently queue the Enchantment. If the Enchantment is an AoE burst, all 6 blasts overlap on all 6 broken mobs—36 broken-value hits from one cast.
4. **$M \times N$ curio explosion and the 4-to-6 slot cliff** *(Severe).* Under 144 B (two sources of one named effect make two separate effects), wearing 2 Sources and 2 Results produces $2 \times 2 = 4$ result fires per trigger. At **6 slots**, 3 Sources × 3 Results jumps to **9** (a 2.25× spike from two slots). Pair an "on hit" source with a 3-bolt dual-element cast (6 hits), and one click slams straight into the 24-actions/tick cap.
5. **Unclamped resistance shreds × break doubling × co-op** *(Severe).* Distinct statuses each apply once, there is no lower resistance floor, and breaking doubles every weakness. Stacking four or five distinct shreds pushes a neutral boss to −180% unbroken and **−360% to −440% broken** (up to 5.4× damage), letting a casual friend's plain iron sword hit for 40+ per swing. Worse, `UP` rounding (`ceil`) stacks silently with small hits and `hit_pre`: a 3-damage hit under −35% shred (`ceil(4.05) = 5`) and +15% `hit_pre` (`ceil(5.75) = 6`) doubles (+100%) from two mild buffs.
6. **Minion and reactive bypass of recovery and charges** *(High).* Player casts are paced by 0.5 s recovery and finite charges. Eight autonomous minions carry their summon spell's record (paid, not marked periodic), delivering 8 hits/second—and potentially 8 "on hit" curio triggers/second—off one charge. Meanwhile, `cantrip:hurt` / `ward_lost` loops and heavy `restore_charges` triggers sidestep the Workhorse vs. Heavy charge economy completely.
7. **`UP`-rounding chip-damage floor and the permanent-glyph trap** *(Moderate–High).* Under `UP` rounding, `ceil(1 × 0.01) = 1`: a 1-damage hit deals **100% full damage** through 99% resistance. Multi-hit 1-damage spells ignore every resistance below 100% immunity. Separately, permanent glyphs paired with swappable gems create a tension: niche glyphs risk bricking a hand-carved staff when you later find new dungeon gem cuts, pushing players toward carving one safe "universal chassis" staff.

### Plain verdict on the design

- **What is strong:** Fixing every staff at **four faces** (135 A) removes an entire balance axis cleanly. **Permanent glyphs × swappable cut gems** with freely authored pairs gives staves lasting crafted identity without locking players out of dungeon adaptation. **Source + Result curios** turn gear slots into mini-programs instead of flat stat rings. **The break meter + 99% Physical cap** solves locked-staff immunity softlocks and lets a non-caster friend with an iron sword contribute directly to a caster's burst.
- **What is weak:** **Wood** risks collapsing into an automatic mono-element tax that rewards mono-element staves and punishes 3-to-4-element solo-tower staves. **Lone curio halves doing nothing** (143 B) creates dead-slot friction whenever a player wears one utility curio (like the Beaked Mask in a gas cave) in a 4-slot setup. **Enchantments being break-only** means small mobs (breaking on hit 1) feed enchantments constantly while bosses starve them during the 5-second lockout.
- **Parts with "one right answer" unless guarded:** (1) Any Enchantment that restores **heavy charges** on break; (2) any Curio Result giving a **large universal resistance shred**; (3) any Glyph that combines **extra hits + a second element** or shrinks **`pulse`/`recovery`**; and (4) a mobility gem (`blink`) claiming 1 of the 4 slots in almost every solo tower build unless frames or curios offer other ways to survive.

---

## 2. The Ten Builds

### Shared benchmark (used for every build, before and after limits)

For scale: an iron sword deals 6 Physical × 1.6/s = **9.6 DPS** (kills a 120 HP neutral elite in 12.5 s). The target band for a tuned full modular staff is **~18–26 DPS** for specialists, **~13–17 DPS** for supports, zero-cast tanks, and ultra-versatile tower builds.

Every build is measured three ways on neutral (0% resistance, 0 armour) targets under Cantrip's exact rules (`UP` rounding on stats and hits, 0.5 s recovery between paid casts, 5 s break window, 5 s lockout, 8 hits/target/tick, 24 actions/player/tick, 48 actions/root, depth 4, 8-summon cap):

1. **One Target:** Total damage / **DPS over 10 s (200 ticks)** and **time-to-kill (TTK)** on a **120 HP neutral elite** (break meter 30).
2. **Crowd:** **Clear time & casts** on **6 × 20 HP neutral foes** (120 HP total, meter 5 each) clustered in radius 4, plus **peak 1-cast crowd damage**.
3. **Charge Endurance:** **Active combat seconds** and **total single-target damage** from one full staff of charges in continuous combat (no rest, shrine, or draughts, so out-of-combat workhorse recharge never ticks).

Curio numbers assume **4 worn curios**; each build states what changes at **6 curios**.

---

### Build 1: The Frostfire Shotgun *(Sorcery — Fire, Ice)*

**Fantasy:** A point-blank arcane gunner blasting fans of frost-and-flame shrapnel that crackle with elemental splinters, deleting elites up close while dropping off sharply at range.

**Unrestricted loadout:**
- **Frame:** *Scatter-Spire Frame* (`sorcery`: `damage +30%`, `num_projectiles +1`, `range −20%`).
- **Wood:** *Rime-Ember Heartwood* (`fire`: `damage +25%`, `radius +1`; `ice`: `damage +25%`, `max_charges +2`).
- **Gems & Glyphs:**
  1. **Ruby → Cinder Bolt** (`sorcery`, `projectile`, `fire`; dmg 6, 1 bolt, 12 chg, 0 cd, workhorse) + **Glyph of Bifurcation** (adds `ice` tag & type, `damage −1`, `num_projectiles +2`, spread 10°).
  2. **Sapphire → Frost Shard** (`sorcery`, `projectile`, `ice`; dmg 7, 1 bolt, 10 chg, 0.5 s cd, workhorse) + **Glyph of Kindling** (adds `fire` tag & type, `damage −1`, applies 1 `burning` [1 Fire/s, 3 s] per hit).
  3. **Sapphire → Glacial Burst** (`sorcery`, `area`, `ice`; dmg 7, rad 3, 5 chg, 2 s cd, workhorse, applies `chill`) + **Glyph of Shatter-Rime** (adds `fire` tag & type, `damage −1`, `radius +1`).
  4. **Ruby → Blazing Step** (`sorcery`, `movement`, `fire`; blink 12, arrival burst 5 Fire rad 2, 5 chg, 3 s cd, workhorse) + **Glyph of Lingering Ash** (`max_charges +2`, leaves 3 s Fire zone at 3/s).
- **Enchantment:** *Thermal Rupture* — deals `6 Fire + 6 Ice` on break.
- **Curios (4 — Named Effect: *Splinter*):**
  - *Source 1 (Ember Prism):* On paid Fire hit → **Splinter**.
  - *Source 2 (Frost Prism):* On paid Ice hit → **Splinter**.
  - *Result 1 (Razor Facet):* **Splinter** deals `3 Ice`.
  - *Result 2 (Sear Facet):* **Splinter** deals `3 Fire`.

**The break attempt (Seam: Cross-stat product + dual-element Wood double-dip):**
- Because *Bifurcation* puts both `fire` and `ice` tags on Cinder Bolt, the spell collects Frame (+30%) + Wood Fire (+25%) + Wood Ice (+25%) = **+80%** onto its single `damage` stat: `ceil(6 × 1.80 − 1) = 10`.
- It fires `1 + 1 (Frame) + 2 (Glyph) = 4 bolts`, each hitting **twice** (`10 Fire + 10 Ice = 20`), for **80 damage in 8 hits** from one workhorse cast.
- *Where an existing rule intervenes:* Those 8 bolt hits fill `hits_per_target_tick = 8` on tick 0, so the 16 queued Splinter hits and the Break Effect drop on that tick on a single target (though Splinters jumping to nearby mobs or landing on Frost Shard's 4-hit casts still fire).
- **Unrestricted numbers:**
  - *One target:* Cast 1 (80, breaks on hit 3) + Cast 2 at 0.5 s (80) = **120 HP dead in 0.5 s**. Over 10 s (14 Cinder Bolts + 7 Frost Shards + Splinters/burn): **~1,554 dmg (155.4 DPS)**.
  - *Crowd:* Glacial Burst deals `ceil(7 × 1.80 − 1) = 12 Ice + 12 Fire = 24` to all 6 in radius 5 (+ 24 capped Splinter actions = 72) → **0.0 s, 1 cast** (peak 1-cast crowd damage: **216**).
  - *Charge endurance:* 38 workhorse casts over **19.0 s (~1,988 dmg)**.
- **At 6 curios (unrestricted):** A 3rd Source (on 3+ projectile cast) + 3rd Result (`3 Lightning`) immediately caps `player_tick_budget = 24` on every burst and adds +18 to every Frost Shard.

**The limits (keep the close-range frost-and-fire shotgun feel):**
- **Reach for first:** **No Wood may grant `damage%` to two elements at once**, and **no Glyph may both add a second damage type and add extra projectiles on the same pair.**
- **Frame (*Scatter-Spire*):** `sorcery`: `num_projectiles +1`, **`damage −15%`** (shotgun split), `range −25%`, `spread +10°` (only lands both bolts within ~4–5 blocks).
- **Wood (*Rime-Ember Heartwood*):** `fire`: `damage +20%`; `ice`: `max_charges +2`, `radius +1` (no Ice damage).
- **Glyphs:**
  - *Bifurcation* on Cinder Bolt: adds `ice`, **`damage −4`**, **`cooldown +20` (1.0 s)**, no extra bolts (`ceil(6 × 1.05 − 4) = 3 Fire + 3 Ice = 6`/bolt × 2 Frame bolts = **12**, 14 chg).
  - *Kindling* on Frost Shard: adds `fire`, **`damage −4`**, applies 1 `burning`/hit, **`cooldown +30` (2.0 s total)** (`ceil(7 × 1.05 − 4) = 4 Ice + 4 Fire = 8`/bolt × 2 = **16**, 12 chg).
  - *Shatter-Rime* on Glacial Burst: adds `fire`, `damage −4`, `cooldown +20` (3.0 s) → `4 Ice + 4 Fire = 8`, rad 4, 7 chg.
  - *Ember-Mark* (replaces Lingering Ash) on Blazing Step: `max_charges +2`, applies 1 `burning`, no free zone (`6 Fire`, rad 3, 7 chg).
- **Enchantment (*Thermal Rupture*):** `4 Fire + 4 Ice` (= **8**).
- **Curios (mutually staggered under 144 B):**
  - *Ember Prism:* Paid Fire hit on a **`burning`** target (`once_per_cast`, cd 2.0 s) → **Splinter**.
  - *Frost Prism:* Paid Ice hit on a **`chilled`** target (`once_per_cast`, cd 2.0 s) → **Splinter**.
  - *Razor Facet / Sear Facet:* `2 Ice` / `2 Fire` (= **4** per Splinter).
- *Rejected:* Cutting Cinder Bolt to 1 bolt (kills the shotgun fantasy) or banning dual-element glyphs altogether (kills frostfire identity).

**What beats it:**
- **Counter-dungeon:** A room mixing Fire-healing Elementals (like `minecraft:blaze`, 150% Fire) and Ice-healing undead (`rottencreatures:frostbitten` with a frost coat)—every dual-element shot heals one side while chipping the other—plus agile ranged mobs (`minecraft:breeze`) that stay outside point-blank 10° spread.
- **Solo tower:** High risk. Point-blank reliance forces close trades with zero wards or healing, and dual Fire+Ice leaves it soft-walled by frost-and-flame floors.

**Numbers after limits:**
- *One target (10 s, point blank):* 9 Cinder Bolts (108) + 5 Frost Shards (80) + 2 Glacial Bursts (16) + 1 Break (8) + 10 Splinters (40) + Burning (26) = **278 dmg (27.8 DPS; TTK 4.0 s)**. At mid-range (1 bolt hits): **17.0 DPS (TTK 6.5 s)**.
- *Crowd (6 × 20 HP):* t=0.0 s Glacial Burst (8 each, breaks all 6 → 6×8 Break = 16 each; peak 1-cast **96**) + t=0.5 s Blazing Step (6 each) → **0.5 s, 2 casts**.
- *Charge endurance:* 40 workhorse casts over **22.5 s (~574 dmg)**.
- *At 6 curios (after limits):* Adding a 3rd Source (on Break → Splinter) + a utility Result (Splinter applies 2 s Slowness I) raises 10 s damage by only +4 (**28.2 DPS**), with zero combinatorial jump.

---

### Build 2: The Chaff Engine *(Summoning #1: Swarm — Physical, Dark)*

**Fantasy:** A necromantic swarm-lord flooding the room with chittering hounds and bone mites whose nonstop bites and violent deaths set off dark bursts—winning by volume instead of big casts.

**Unrestricted loadout:**
- **Frame:** *Rookery Frame* (`summoning`: `num_summons +2`, `minion_duration +50%`, `minion_damage +25%`).
- **Wood:** *Grave-Yew* (`dark`: `damage +25%`, `radius +1`; `summon`: `max_charges +2`).
- **Gems & Glyphs:**
  1. **Onyx → Call Shade-Hounds** (`summoning`, `summon`, `dark`, `physical`; 2 hounds, 4 Phys, 16 HP, 20 s, 4 chg, 1 s cd, heavy) + **Glyph of Rupture** (`num_summons +2`, on hound death [`include_free: true`] burst `6 Dark` rad 2).
  2. **Onyx → Bone Swarm** (`summoning`, `summon`, `physical`; 2 mites, 3 Phys, 12 HP, 15 s, 4 chg, 1 s cd, heavy) + **Glyph of Shadow-Fangs** (adds `dark` tag & type to mite attacks, `minion_damage −1`).
  3. **Onyx → Dread Bolt** (`sorcery`, `projectile`, `dark`; dmg 6, 12 chg, 0 cd, workhorse) + **Glyph of Cull** (kills own minion in 1 hit and restores 1 `summon` charge).
  4. **Onyx → Grave-Step** (`summoning`, `movement`, `dark`; blink 12, 5 chg, 3 s cd, workhorse) + **Glyph of Shadow-Decoy** (leaves 1 hound behind).
- **Enchantment:** *Carrion Call* — spawns 2 Shade-Hounds on break.
- **Curios (4 — Named Effect: *Harrow*):**
  - *Source 1 (Pack-Tooth):* On summon `cantrip:hit` (no cd) → **Harrow**.
  - *Source 2 (Mourning Bell):* On `cantrip:summon_lost` (no cd) → **Harrow**.
  - *Result 1 (Wither-Thread):* **Harrow** deals `4 Dark`.
  - *Result 2 (Plague-Spur):* **Harrow** deals `3 Physical`.

**The break attempt (Seam: Minions bypassing recovery/charges to spam `paid` hit triggers + filler double-dip):**
- One cast spawns `2 + 2 + 2 = 6` Shade-Hounds (5 Phys each, 30 s life); a second spawns 2 dual-element mites (hit cap 8 summons, 3 Phys + 3 Dark each) → **10 minion hits/sec = 42 passive DPS**.
- Because minion attacks carry the paid summon record (not marked `periodic`), every bite fires *Pack-Tooth* for **+70 curio DPS**, plus *Dread Bolt* spam on top.
- *Where an existing rule intervenes:* The summon cap holds total bodies at 8, `hits_per_target_tick = 8` drops excess simultaneous bites, and **`root_budget = 48` rides on each summon cast's record**—cutting off *Pack-Tooth* after 24 Harrows (48 actions = 168 dmg across two casts) until the player culls and resummons via *Cull* (which resets the root budget AND refunds heavy charges!).
- **Unrestricted numbers:**
  - *One target:* 420 minion dmg + 168 capped Harrows + Dread Bolts/deaths → **~650 dmg in 10 s (65.0 DPS; TTK 1.8 s)**.
  - *Crowd:* 1 hound cast + 1 *Cull* chain (depth 4 stops free-death chains after 4 hops, still detonating 4–6 hounds + Harrows) → **1.5 s, 2 casts** (peak 1-cast detonation **~180**).
  - *Charge endurance:* **Infinite** via *Cull* charge refunds (over 180 s / 3,000+ dmg even without *Cull*).
- **At 6 curios (unrestricted):** Adding a 3rd damage Result hits `root_budget = 48` in 1.5 s, turning the optimal loop into culling and resummoning every 2 seconds to refresh the root budget.

**The limits (keep the disposable 8-body swarm-lord feel):**
- **Reach for first:** **Mark minion attacks `minion_hit` in the engine** (ignored by triggers by default like `periodic`, while still qualifying for Break Effects per 127 A; opt-in curios require `cooldown ≥ 40 ticks`), and **give Summoning frames a non-summon `damage` penalty** so 8 minions + workhorse bolt spam cannot add up to 45 DPS.
- **Frame (*Rookery Frame*):** `summoning`: `num_summons +1`, `minion_duration +25%`, **`minion_damage −1` flat** (note: under `UP` rounding, `−20%` on base 4 gives `ceil(3.2) = 4`, doing nothing—flat `−1` actually bites!), **`minion_health −4` flat**; **global non-minion `damage −40%`**.
- **Wood (*Grave-Yew*):** `dark`: `damage +20%`, `radius +1` (no `max_charges` on heavy summons).
- **Gems & Glyphs:**
  - *Shade-Hounds* base `minion_damage 3` (Frame `−1` → **2 Phys**, 12 HP, 25 s) + *Rupture*: `num_summons +1` (**4/cast**—takes 2 casts to reach 8), death burst base `5 Dark` (`ceil(5 × 0.80) = 4 Dark` rad 3, **`include_free: false`** so blasts never chain-kill other hounds!).
  - *Bone Swarm* base 2 mites, `3 Phys` → **3 mites**, `2 Phys`, 8 HP, 19 s + *Shadow-Fangs*: no second damage type; adds `dark` tag and applies `wither` (`1 Dark/s`, stacks to **2** = 2 Dark/s combined hit).
  - *Dread Bolt* (`ceil(6 × 0.80) = 5 Dark`, `cooldown 20` [1.0 s]) + *Cull*: double damage to own minions + `1 ward` on ally kill (cd 2 s); **never restores heavy charges**.
  - *Grave-Step* + *Shadow-Decoy*: 1 decoy (8 HP, 2 Phys, 8 s, counts toward 8 cap).
- **Enchantment (*Carrion Call*):** Spawns **1** Shade-Hound (up to cap 8; at cap, adds +4 s to oldest hound).
- **Curios:**
  - *Pack-Tooth:* On `minion_hit` (`include_minion: true`, **cd 2.0 s**) → **Harrow**.
  - *Mourning Bell:* On `cantrip:summon_lost` (**cd 2.0 s**) → **Harrow**.
  - *Wither-Thread:* **Harrow** deals `2 Dark` (the only damage Result for Harrow).
  - *Dread-Pin:* **Harrow** applies `frail` (`refresh`, 4 s: **−15% Dark resistance**).
- *Rejected:* Lowering the global summon cap from 8 to 3 (destroys the swarm fantasy and blurs it into Build 7).

**What beats it:**
- **Counter-dungeon:** Heavy-armour Constructs (`alexscaves:mine_guardian`) with high Physical resistance and Dark-resistant undead (`twilightforest:wraith` / `E3`-style mobs, Dark 75%), plus enemies with wide AoE cleave that wipe 8–12 HP hounds in one swing before they repay their heavy charges.
- **Solo tower:** Solid early, dangerous on AoE-boss floors where minions evaporate in 2 seconds and leave the caster holding a 5-damage Dread Bolt.

**Numbers after limits:**
- *One target (10 s):* Minions (14 + 14 + 7×16 = 140; breaks at 2.0 s, spawns 8th) + Wither (8×3 = 24) + Pack-Tooth (2 + 4×3 = 14) + 9 Dread Bolts (59) = **237 dmg (23.7 DPS active; 17.8 DPS passive; TTK 5.0 s)**.
- *Crowd (6 × 20 HP):* 8 minions + 2 controlled *Rupture* pops (4–5 Dark rad 3) → **4.5 s, 4 casts** (peak 1-cast pop **~30**).
- *Charge endurance:* 4 Shade-Hounds (100 s) + 4 Bone Swarms (76 s) → **~100 s (~1,900 dmg)** if minions survive their timers.
- *At 6 curios (after limits):* Adding a 3rd Source (on break → Harrow, cd 2 s) + utility Result (Harrow heals minions 2 HP) lifts 10 s DPS only to **24.3 DPS** while improving minion survival.

---

### Build 3: The Metronome *(Ritualism — Poison, Dark)*

**Fantasy:** A plague-circle ritualist who traps foes inside layered blight rings whose pulses tick faster and faster like a racing heartbeat until everything inside dissolves.

**Unrestricted loadout:**
- **Frame:** *Hourglass-Loom Frame* (`ritualism`: `duration +50%`, `pulse −40%`, `radius +1`).
- **Wood:** *Bog-Heart Alder* (`poison`: `damage +25%`, `duration +25%`; `dark`: `radius +1`, `max_charges +2`).
- **Gems & Glyphs:**
  1. **Peridot → Mire Circle** (`ritualism`, `zone`, `poison`; 3 Poison/pulse, pulse 20, dur 160, rad 2.5, 4 chg, 3 s cd, heavy) + **Glyph of Fever-Tick** (`pulse −8` flat, `duration +40` flat).
  2. **Onyx → Pall of Rot** (`ritualism`, `zone`, `dark`; 3 Dark/pulse, pulse 20, dur 160, rad 2.5, 4 chg, 3 s cd, heavy) + **Glyph of Blight-Vein** (adds `poison` tag & type, `damage −1`, `pulse −6` flat).
  3. **Peridot → Venom Needle** (`sorcery`, `projectile`, `poison`; dmg 4, applies `poisoned` [2/s, 6 s, stacks to 3], 12 chg, 0 cd, workhorse) + **Glyph of Virulence** (`poisoned` pulse −5 ticks, 2 stacks/hit).
  4. **Onyx → Mire Anchor** (`ritualism`, `area`, `dark`; dmg 4, rad 3, root 3 s, 5 chg, 3 s cd, workhorse) + **Glyph of Holdfast** (`duration +40` [5 s root], `radius +1`).
- **Enchantment:** *Festering Ground* — drops a 4 s Poison zone (3 Poison every 10 ticks = 24 dmg) on break.
- **Curios (4 — Named Effect: *Miasma*):**
  - *Source 1 (Toad-Stone):* On Poison zone pulse (`include_periodic: true`) → **Miasma**.
  - *Source 2 (Bog-Lantern):* On Dark hit vs `poisoned` (`include_periodic: true`) → **Miasma**.
  - *Result 1 (Rot-Salt):* **Miasma** deals `2 Poison`.
  - *Result 2 (Bile-Drop):* **Miasma** lowers Poison & Dark resistance by **−30%** (4 s).

**The break attempt (Seam: Hyperbolic denominator collapse on `pulse` + periodic curio triggers):**
- On Mire Circle, `pulse = ceil(20 × 0.60 − 8) = 4 ticks` (5 pulses/sec!) and `duration = ceil(160 × 1.75 + 40) = 320 ticks` (16 s) = **80 pulses** instead of 8 (**10×** from additive stats!). At `ceil(3 × 1.25) = 4` Poison/pulse, **one cast deals 320 Poison**.
- Pall of Rot adds 46 pulses of `3 Dark + 3 Poison` (276 dmg), Mire Anchor roots foes inside for 5 s, and *Festering Ground* drops a third zone on break.
- *Where an existing rule intervenes:* `root_budget = 48` silences each zone's periodic *Miasma* procs after ~3 seconds, and `hits_per_target_tick = 8` caps simultaneous ticks—yet the bare zones alone still exceed 55 DPS.
- **Unrestricted numbers:**
  - *One target:* Breaks at 0.8 s, **120 HP dead at 1.8 s**. Over 10 s: **~820 dmg (82.0 DPS)**.
  - *Crowd:* Radius 4.5 covers all 6 → **1.0 s, 2 casts** (1-cast zone total over life across 6 mobs: **1,920**).
  - *Charge endurance:* 10 heavy zones lasting ~15 s each → **~80–150 s (~3,000+ dmg)**.
- **At 6 curios (unrestricted):** `root_budget = 48` already throttles periodic spam; extra curios just dump the 48 actions in the first 1.5 s.

**The limits (keep the fast-pulsing ritual cauldron feel):**
- **Reach for first:** **Hard engine floor `min_pulse_ticks = 10` (0.5 s), forbid percentage bonuses on `pulse`, and forbid `include_periodic: true` on Curio Sources.**
- **Frame (*Hourglass-Loom*):** `ritualism`: `duration +30%`, `radius +1`, `cast_time −25%` (**no `pulse` reduction**).
- **Wood (*Bog-Heart Alder*):** `poison`: `damage +20%`; `dark`: `radius +1` (no `duration` or `max_charges`).
- **Glyphs:**
  - *Fever-Tick* on Mire Circle: **`pulse −5` flat** (20 → 15 ticks = 0.75 s) paired with **`duration −40` flat** (`ceil(160 × 1.30 − 40) = 168 ticks` = 8.4 s, **11 pulses** instead of 8—genuinely faster heartbeat, +38% total output instead of +900%!). `4 Poison`/pulse, rad 3.5.
  - *Blight-Vein* on Pall of Rot: no second damage type, no pulse cut; adds `poison` tag and applies 1 `poisoned` on each enemy's first hit (`3 Dark`/pulse, 10 pulses in 10.4 s, rad 4.5).
  - *Virulence* on Venom Needle: `cooldown 20` (1.0 s), `max_charges +2` (14 chg), `poisoned` stacks to 3 (1/s per stack = max 3/s combined hit; `5 Poison`/shot).
  - *Holdfast* on Mire Anchor: base rad 2 (4 with Frame + Wood), root +1 s (4 s total), `4 Dark`.
- **Enchantment (*Festering Ground*):** Deals `6 Poison` and extends `poisoned` by 4 s (**no free second zone**).
- **Curios (zero periodic triggers):**
  - *Toad-Stone:* On `cantrip:status_applied` (`fresh` `poisoned`, `include_periodic: false`, cd 1.5 s) → **Miasma** (rad 3).
  - *Bog-Lantern:* On paid `ritualism` cast (cd 2.0 s) → **Miasma** (rad 3 at placement).
  - *Rot-Salt:* **Miasma** deals `3 Poison`.
  - *Bile-Drop:* **Miasma** applies `bilious` (`refresh`, 5 s: **−20% Poison & Dark resistance**).
- *Rejected:* Allowing only 1 active zone per player (kills the "overlapping ritual circles" fantasy).

**What beats it:**
- **Counter-dungeon:** Undead (`minecraft:skeleton`, `twilightforest:skeleton_druid`) and Constructs (`alexscaves:magnetron`) whose Kind is **Poison immune (100%)**—until Dark or a weapon breaks them, Mire Circle and Venom Needle deal **0**—plus mobile flyers (`minecraft:vex`, `minecraft:phantom`) that leave ground circles immediately.
- **Solo tower:** Struggles on Undead/Construct floors and against bosses that leap out of zones every 3 seconds.

**Numbers after limits:**
- *One target (10 s):* Mire Circle (62 across 11 pulses) + Pall of Rot (41 across 9 pulses) + Break (9) + Mire Anchor & Bog-Lantern Miasmas (27) + 5 Venom Needles & Toad Miasma (37) + Poisoned DoT (32) = **208 dmg (20.8 DPS; TTK 5.5 s)**.
- *Crowd (6 × 20 HP):* t=0.0 s Mire Anchor (4) + Miasma (3, bilious) breaks all 6 → 6×9 Break = 16 each (peak 1-cast **96**) + t=0.5 s Mire Circle (first pulse at 1.25 s deals 6) → **1.25 s, 2 casts**.
- *Charge endurance:* 4 Mire Circles + 4 Pall of Rots + workhorses → **~42 s (~800 dmg)** before heavy zones empty.
- *At 6 curios (after limits):* Adding *Plague-Censer* (on poisoned kill → Miasma, cd 1.5 s) + *Mire-Glue* (Miasma slows 2 s) improves crowd control with **0 DPS gain on 1v1 bosses (20.8 DPS)**.

---

### Build 4: The Iron Warden *(Enchanting + Melee — Physical, Holy — Hardly Casts at All)*

**Fantasy:** A spell-armoured knight who casts two buffs before walking into the fray, then fights sword-in-hand—letting blocks, wards, and melee breaks trigger holy retaliation while barely spending a charge all dungeon.

**Unrestricted loadout:**
- **Frame:** *Aegis-Spindle Frame* (`enchanting`: `duration +50%`, `ward +2`, `damage +25%`).
- **Wood:** *White-Ash* (`holy`: `damage +25%`, `heal +25%`; `physical`: `ward +1`).
- **Gems & Glyphs:**
  1. **Topaz → Halo of Retribution** (`enchanting`, `self`, `holy`; 3 wards, dur 15 s, thorns 4 Holy on hurt, 4 chg, 5 s cd, heavy) + **Glyph of Endless Vigil** (`duration +10 s` [32.5 s total], restores +1 ward 1 s after any ward breaks).
  2. **Quartz → Ironblood Mantle** (`enchanting`, `self`, `physical`; 2 wards, dur 15 s, +30% Phys & Holy res, 4 chg, 5 s cd, workhorse) + **Glyph of Consecrated Edge** (weapon hits apply `judged` [−25% Phys & Holy res, 5 s] and pulse `3 Holy` rad 2).
  3. **Topaz → Sanctify Pulse** (`enchanting`, `area`, `holy`; dmg 5, heal 4 allies, rad 4, 5 chg, 3 s cd, workhorse) + **Glyph of Aegis-Bloom** (+2 wards to caster).
  4. **Quartz → Bulwark Slam** (`sorcery`, `area`, `physical`; dmg 6, rad 3, knockback 0.8, 8 chg, 1.5 s cd, workhorse) + **Glyph of Sunder** (adds `holy` tag & type, `damage −1`).
- **Enchantment:** *Martyr's Verdict* — `8 Holy` rad 3, heals caster 4 HP, grants 2 wards.
- **Curios (4 — Named Effect: *Retaliate*):**
  - *Source 1 (Thorn-Brooch):* On `cantrip:hurt` (no cd) → **Retaliate** (rad 3).
  - *Source 2 (Bell-Buckler):* On `cantrip:ward_lost` or `cantrip:break` (no cd) → **Retaliate** (rad 3).
  - *Result 1 (Sun-Spike):* **Retaliate** deals `5 Holy` in rad 3.
  - *Result 2 (Vow-Keeper):* **Retaliate** grants `1 ward` to caster.

**The break attempt (Seam: Non-cast combat + self-feeding `ward_lost → ward` loop):**
- Cast 2 buffs before the fight (`t=0.0 s`, `0.5 s`), then stop casting and swing an iron sword (1.6 hits/s).
- Against enemy casters, losing a ward fires *Bell-Buckler* → *Vow-Keeper* immediately refunds the ward: **permanent spell immunity** plus 5 Holy AoE per spell taken.
- Against melee (which bypasses wards), every mob swing fires Halo (`6 Holy`) + *Thorn-Brooch* (`5 Holy` AoE + 1 ward), while *Consecrated Edge* turns a plain iron sword into `8 Phys + 3 Holy` AoE (17.6 DPS, breaking in 1.2 s and doubling `judged` to −50%!).
- *Where an existing rule intervenes:* Wards ignore melee damage, weapon hits alone never fire the staff's Break Effect (2.12 point 7), and player-vs-player hurt bounces stop at `max_depth = 4`.
- **Unrestricted numbers (assuming 1 mob melee hit every 1.5 s in 1v1, 4 hits/s in a 6-mob crowd):**
  - *One target:* Sword + Consecrated Edge (~200) + Halo/Retaliate (~75) + Break (~20) = **~295 dmg in 10 s (29.5 DPS; TTK 4.0 s)** using **only 2 casts**.
  - *Crowd:* Walk into 6 mobs after pre-buffing; 6 swings in 1.5 s trigger 66 Holy AoE → **1.5 s, 0 combat casts** (peak 1.5 s burst **66/mob**).
  - *Charge endurance:* **Infinite** (4 Halos = 130 s buffed; iron sword never runs out).
- **At 6 curios (unrestricted):** Adding *Iron-Oath* (on `warded` → Retaliate) + *Mending Seal* (Retaliate heals 2 HP) creates an instant `ward → Retaliate → ward + heal` cascade capped only at `max_depth = 4` (20 Holy AoE + 8 HP healed every time anything touches you).

**The limits (keep the low-cast frontline knight feel):**
- **Reach for first:** **Forbid any Curio Result from producing the trigger condition of its own Named Effect's Sources** (static load check: no `ward` or `heal` on a `ward_lost`/`hurt` effect!), and **enforce `cooldown ≥ 40 ticks` (2.0 s) on every `hurt`/`ward_lost` Source.**
- **Frame (*Aegis-Spindle*):** `enchanting`: `duration +25%`, `ward +1`, `damage +10%`; **global `max_charges −1` flat (min 1)** (rewards long buffs over spell spam).
- **Wood (*White-Ash*):** `holy`: `damage +15%`; `physical`: `radius +1` (no free wards on Wood).
- **Glyphs:**
  - *Endless Vigil* on Halo: `duration +5 s` (23.75 s total), `ward +1` (5 wards total), **thorns cd 1.5 s** (`5 Holy`), **no auto-regenerating ward** (3 heavy chg).
  - *Consecrated Edge* on Ironblood Mantle (18.75 s, +20% Phys/Holy res, 3 workhorse chg): weapon hits apply `judged` (**−15% Holy res ONLY**, 4 s—sets up your Holy thorns/break instead of multiplying your sword), **no free AoE per swing**.
  - *Aegis-Bloom* on Sanctify Pulse: `1 ward`, heal `3 HP`, `cooldown 100` (5 s), 4 chg.
  - *Sunder* on Bulwark Slam: stays pure Physical (`6 Phys`, rad 4), `knockback +0.6`, `max_charges +2` (9 chg).
- **Enchantment (*Martyr's Verdict*):** `6 Holy` (**single target**), heals caster `2 HP` (no wards).
- **Curios:**
  - *Thorn-Brooch:* On `cantrip:hurt` by enemy (**cd 2.0 s**) → **Retaliate** (rad 3).
  - *Bell-Buckler:* On `cantrip:break` by bearer (weapon breaks count! **cd 2.0 s**) → **Retaliate** (rad 3).
  - *Sun-Spike:* **Retaliate** deals `3 Holy` in rad 3.
  - *Dawn-Guard:* **Retaliate** grants `+15%` Phys & Holy res for 3 s (`refresh`, replaces `Vow-Keeper` ward loop).
- *Rejected:* Making weapon hits ignore the break meter (breaks the author's ghost rule and kills the hybrid knight identity).

**What beats it:**
- **Counter-dungeon:** Ranged kiting casters (`twilightforest:skeleton_druid`, `alexscaves:deep_one_mage`) and high-armour/Physical-99% foes (`twilightforest:wraith`, `alexscaves:mine_guardian`) that deny melee uptime and chip HP slowly from range.
- **Solo tower:** High survival and endless endurance, but slow against flying or ranged floors where it must lean on its small workhorse slots.

**Numbers after limits:**
- *One target (10 s; 2 pre-buffs + 1 Bulwark Slam + 14 sword swings + 6 mob swings):* Sword (84) + Halo thorns (38) + Thorn-Brooch (12) + Bell-Buckler (4) + Verdict (8) + Bulwark Slam (6) = **152 dmg (15.2 DPS; 14.6 DPS with zero combat casts; TTK 8.0 s)**.
- *Crowd (6 × 20 HP):* Pre-buffs + 1 Bulwark Slam (`6` breaks all 6 → 6×8 Verdict + 1×4 Bell-Buckler = **108 peak 1-cast crowd dmg**) + thorns/sword → **4.0 s, 1 combat cast**.
- *Charge endurance:* 3 Halos = **71 s buffed (~1,080 dmg)**; **Infinite** baseline melee.
- *At 6 curios (after limits):* Adding *Sanctuary-Pin* (on `heal` → Retaliate, cd 2 s) + *Vigil-Seal* (Retaliate slows 2 s) fires 1 extra Retaliate off Verdict's heal (**15.6 DPS**) with zero loop.

---

### Build 5: The Glass Domino *(Sorcery — Lightning, Arcane — Lives on Breaks)*

**Fantasy:** A brittle storm-breaker who cracks one flaw in a pack and watches the entire room shatter in a chain of thunderous shockwaves.

**Unrestricted loadout:**
- **Frame:** *Fulcrum-Arc Frame* (`sorcery`: `damage +30%`, `radius +1`, `cooldown −20%`).
- **Wood:** *Storm-Glass Birch* (`lightning`: `damage +25%`, `range +25%`; `arcane`: `radius +1`).
- **Gems & Glyphs:**
  1. **Citrine → Arc-Surge** (`sorcery`, `area`, `lightning`; dmg 8, rad 3, 6 chg, 2 s cd, workhorse) + **Glyph of Over-Break** (`radius +1`, applies `shocked` [**−50% Lightning & Arcane res**, 4 s]).
  2. **Citrine → Thunder-Lance** (`sorcery`, `line`, `lightning`; dmg 10, range 24, 6 chg, 1.5 s cd, workhorse) + **Glyph of Chain-Crack** (on paid kill **or break**: free Thunder-Lance at nearest foe within 12).
  3. **Amethyst → Prism-Pulse** (`sorcery`, `area`, `arcane`; dmg 6, rad 3, 8 chg, 1 s cd, workhorse) + **Glyph of Resonance** (adds `lightning` tag & type, `damage −1`).
  4. **Amethyst → Phase-Blink** (`sorcery`, `movement`, `arcane`; blink 12, 5 chg, 3 s cd, workhorse) + **Glyph of Rift-Snap** (departure burst `6 Arcane`, rad 3).
- **Enchantment:** *Shatter-Nova* — **burst of `8 Lightning` in radius 4** around the broken enemy.
- **Curios (4 — Named Effect: *Fracture*):**
  - *Source 1 (Crack-Bell):* On `cantrip:break` (no cd) → **Fracture**.
  - *Source 2 (Spark-Lens):* On paid hit vs broken target (no cd) → **Fracture**.
  - *Result 1 (Echo-Volt):* **Fracture** deals `5 Lightning` in rad 3.
  - *Result 2 (Rift-Siphon):* **Fracture** restores `1 charge` to a random spell.

**The break attempt (Seam: Quadratic $O(N^2)$ AoE break overlap + break charge refunds):**
- One cast of Arc-Surge (`ceil(8 × 1.55) = 13 Lightning`, rad 5) hits all 6 clustered 20 HP mobs, **breaking all 6 simultaneously** and applying `shocked` (−50% → **−100% broken = 2×**).
- All 6 mobs independently queue *Shatter-Nova* (`16 Lightning` each in rad 4) plus 6 *Crack-Bell* Fractures (`10 Lightning` rad 3 + 6 charges refunded!).
- *Where an existing rule intervenes:* `from_break` stops nothing here because *the paid Arc-Surge* broke all 6! Only `hits_per_target_tick = 8` (1 Surge + 6 Novas + 1 Fracture = 8 hits) and `player_tick_budget = 24` cap it—still leaving **119 damage per mob (714 total!)** from one free-refunded cast.
- **Unrestricted numbers:**
  - *One target:* Arc-Surge (13) + Thunder-Lance (24, breaks → +16 Nova, +32 free Lance, +10 Fracture) + Prism-Pulse (36 + 10) = **120 HP dead in 1.0 s**. Over 10 s: **~540 dmg (54.0 DPS)**.
  - *Crowd:* **0.0 s, 1 cast** (peak 1-cast crowd damage: **714**, capped by `hits_per_target_tick`).
  - *Charge endurance:* **Infinite** via *Rift-Siphon*.
- **At 6 curios (unrestricted):** A 3rd Source (on Lightning kill) + 3rd Result (`4 Arcane` AoE) caps `player_tick_budget` every cast and pushes boss DPS past 65.

**The limits (keep the chain-shattering break specialist feel):**
- **Reach for first:** **An Enchantment Break Effect may never be a wide multi-target AoE burst**—author it as **single-target + 1 bounded arc** (linear $O(N)$ across a broken pack, never quadratic $O(N^2)$!), and **ban uncapped charge refunds on Curio Results.**
- **Frame (*Fulcrum-Arc*):** `sorcery`: `damage +15%`, `radius +1` (no cooldown cut).
- **Wood (*Storm-Glass Birch*):** `lightning`: `damage +15%`; `arcane`: `range +25%` (no second `radius`).
- **Gems & Glyphs:**
  - *Arc-Surge* base `7 Lightning` (`ceil(7 × 1.30) = 10`, rad 4, 2 s cd, 6 chg) + *Over-Break*: `shocked` (**−20% Lightning ONLY**, 4 s → −40% broken).
  - *Thunder-Lance* (`ceil(10 × 1.30) = 13`, `cooldown 40` [2 s], 6 chg) + *Chain-Crack*: triggers on **paid kill only** (`include_free: false`), never on break.
  - *Prism-Pulse* (`ceil(6 × 1.15) = 7 Arcane`, rad 4, 1.5 s cd, 8 chg) + *Resonance*: no second element; deals **`+3` flat Arcane vs broken targets** (`10` broken).
  - *Phase-Blink* (range 15, 3 s cd, 5 chg) + *Rift-Snap*: `5 Arcane` (`6` resolved), rad 2.
- **Enchantment (*Shatter-Nova*):** Deals `6 Lightning` to the broken enemy **+ arcs `2 Arcane` to 1 other enemy within 3 blocks**. Six broken mobs still flash with six crackling domino arcs—dealing linear `11` bonus each instead of quadratic `96`!
- **Curios:**
  - *Crack-Bell:* On `cantrip:break` (**cd 1.5 s**) → **Fracture** (single target).
  - *Spark-Lens:* On paid hit vs broken (`once_per_cast`, **cd 2.0 s**) → **Fracture** (single target).
  - *Echo-Volt:* **Fracture** deals `3 Lightning` to target (not AoE).
  - *Static-Arc:* **Fracture** arcs `2 Arcane` to 1 other enemy within 4 (replaces *Rift-Siphon*).
- *Rejected:* Putting a global cooldown on Enchantment Break Effects so only 1 mob in a pack triggers them (contradicts the author's 5.6 rule that all six swarm members fire their break effects, and dulls the crowd domino feel).

**What beats it:**
- **Counter-dungeon:** Lightning-immune Elementals or Arcane-healing Fae paired with high-HP bosses that have extended `break_lockout` (10 s) or high `break_share` (40%), starving *Prism-Pulse* and *Fracture* while its tiny 13.5 s charge bar runs dry.
- **Solo tower:** Explosive on dense mob floors; fragile and charge-starved in long endurance boss gauntlets with no out-of-combat breather.

**Numbers after limits:**
- *One target (10 s):* Arc-Surge (10, 14, 14, 12, 12) + Thunder-Lance (16, 19, 19, 16, 16) + Prism-Pulse (10, 10, 10, 7, 7) + 1 Break (9) + 4 Fractures (20) = **221 dmg (22.1 DPS; TTK 4.5 s)**.
- *Crowd (6 × 20 HP):* 1 Arc-Surge (10 each, breaks all 6 → 6×[9 + 2] Shatter-Nova + 1 Crack-Bell [7]) = 21+ each → **0.0 s, 1 cast** (peak 1-cast crowd damage: **133**).
- *Charge endurance:* 25 workhorse casts over **13.5 s (~307 dmg)**.
- *At 6 curios (after limits):* Adding *Chain-Clasp* (on paid kill → Fracture, cd 1.5 s) + *Voltaic-Bead* (Fracture extends `shocked` +2 s) adds **0 boss DPS** while smoothing mob-wave pacing.

---

### Build 6: The Wiretap *(Sorcery / Enchanting — Arcane, Poison, Lightning — Lives on Curios Alone)*

**Fantasy:** A trinket engineer who treats spells as cheap wiring—packing zero raw spell-damage scaling and routing every ping and debuff into an interlocking curio circuit that does the killing.

**Unrestricted loadout:**
- **Frame:** *Conduit-Lattice Frame* (`global`: `max_charges +4`, `num_projectiles +1`, `cooldown −20%`, `damage −25%`).
- **Wood:** *Copper-Bough* (`arcane`: `num_projectiles +1`, `max_charges +2`; `lightning`: `range +25%`).
- **Gems & Glyphs:**
  1. **Amethyst → Flicker-Darts** (`sorcery`, `projectile`, `arcane`; dmg 1, 2 darts, 16 chg, 0 cd, workhorse) + **Glyph of Split-Wire** (`num_projectiles +2`, adds `lightning` tag & type).
  2. **Peridot → Spore-Mist** (`ritualism`, `area`, `poison`; dmg 1, rad 4, applies `poisoned`, 12 chg, 1 s cd, workhorse) + **Glyph of Wide-Spray** (`radius +2`, hits twice per cast).
  3. **Citrine → Static-Tag** (`enchanting`, `line`, `lightning`; dmg 1, range 20, applies `grounded` [no damage], 14 chg, 0 cd, workhorse) + **Glyph of Forked-Tag** (adds `arcane` tag & type).
  4. **Amethyst → Blink-Switch** (`sorcery`, `movement`, `arcane`; blink 12, 8 chg, 2 s cd, workhorse) + **Glyph of Static-Wake** (`1 Lightning` along blink path).
- **Enchantment:** *Circuit-Dump* — applies `poisoned` + `grounded` and fires 3 `1-damage` Arcane pings to proc curios.
- **Curios (4 — Named Effect: *Chain*, from the author's own example in 141):**
  - *Source 1 (Venom-Coil):* If target is `poisoned`, on paid hit → **Chain** (target + 2 jumps within 5; no cd).
  - *Source 2 (Arc-Coil):* If spell has `lightning` tag, on paid hit → **Chain** (target + 2 jumps; no cd).
  - *Result 1 (Jolt-Pin):* **Chain** deals `3 Lightning` to each target.
  - *Result 2 (Venom-Pin):* **Chain** deals `3 Poison` to each target.

**The break attempt (Seam: $M \times N$ curio explosion fed by multi-hit zero-damage spells, and the 4 → 6 slot cliff):**
- One Flicker-Darts cast fires `2 + 1 + 1 + 2 = 6 darts` × 2 elements = 12 hits (capped at 8 on one target). Each hit triggers **both** Sources = 16 Chains × 2 Results = 32 triggered actions!
- *Where an existing rule intervenes:* `player_tick_budget = 24` drops actions 25–32, and `hits_per_target_tick = 8` cuts single-target same-tick procs—so the player swaps to 2-hit *Static-Tag* (2 spell hits + 6 curio hits = 20 dmg every 0.5 s = **40 DPS**) or fires staggered darts at crowds for 24 actions × 3 targets = **216 crowd damage** off a 1-damage spell!
- **Unrestricted numbers:**
  - *One target:* **38.0 DPS** via Static-Tag (TTK 3.0 s), up to **60.0 DPS** with staggered darts (TTK 1.5 s).
  - *Crowd:* 1 cast of Spore-Mist (hits 6 mobs twice = 12 hits → 24 capped Chain actions × 3 targets) → **0.0 s, 1 cast** (peak 1-cast crowd damage: **216**).
  - *Charge endurance:* 70 workhorse casts over **35.0 s (~1,400 dmg)**.
- **At 6 curios (unrestricted — the 4 → 6 cliff!):** Adding *Arcane-Coil* (Source 3: `arcane` tag → Chain) + *Acid-Pin* (Result 3: `3 Arcane`) turns 2 × 2 = **4** into 3 × 3 = **9** result fires per hit (**2.25× jump**)—even a single 1-hit poke deals 27 single-target and 81 across 3 targets!

**The limits (keep the "70% of my damage is my curio circuit" tinkerer feel):**
- **Reach for first:** **Two rules together:** (1) **`once_per_cast: true` and mandatory `cooldown` on every Curio Source** in the engine; and (2) **Authoring rule for 144 B: at most ONE raw-damage Result per Named Effect in the entire pack**—every other Result for that Named Effect is utility, jumps, slow, or capped shred!
- **Frame (*Conduit-Lattice*):** `global`: `max_charges +2`, `range +20%`, `damage −20%` (no extra projectiles, no cooldown cut).
- **Wood (*Copper-Bough*):** `lightning`: `range +25%`, `num_targets +1`; `arcane`: `max_charges +2`.
- **Gems & Glyphs:**
  - *Flicker-Darts:* single-bolt ping (`damage 3 Arcane` [obeys ≥ 3 floor!], `ceil(3 × 0.80) = 3`, 20 chg, 0 cd) + *Split-Wire*: `range +6`, `speed +50%` (no extra bolts, no second type).
  - *Spore-Mist:* single hit (`damage 2 Poison`, rad 4, applies `poisoned` 1/s for 5 s, 14 chg, 1 s cd) + *Wide-Spray*: `radius +1` (hits once!).
  - *Static-Tag:* (`damage 2 Lightning`, line, 16 chg, 0 cd) + *Forked-Tag*: `num_targets +2` (no second type).
  - *Blink-Switch:* (12 chg, 2 s cd) + *Static-Wake*: `2 Lightning` along path.
- **Enchantment (*Circuit-Dump*):** Fires **1 single-target Chain pulse** (0 jumps, runs your worn Chain Results on the broken enemy only—keeps crowd damage linear!).
- **Curios (staggered sources + 1 damage Result only):**
  - *Venom-Coil:* Paid hit vs `poisoned` (`once_per_cast`, **cd 1.0 s**) → **Chain** (target + 2 jumps within 5).
  - *Arc-Coil:* Paid `line` or `movement` cast (`once_per_cast`, **cd 1.5 s**) → **Chain** (target + 2 jumps).
  - *Jolt-Pin:* **Chain** deals `5 Lightning` (the *only* damage Result for Chain!).
  - *Grounding-Pin:* **Chain** adds `+1 jump` (4 targets total) and applies `grounded_shred` (`refresh`, 4 s: **−20% Lightning resistance**).
- *Rejected:* Blocking two Sources of one Named Effect altogether (contradicts the author's 144 B; the one-damage-Result rule fulfills 144 B cleanly at both 4 and 6 slots!).

**What beats it:**
- **Counter-dungeon:** Poison-immune Undead/Constructs (`minecraft:skeleton`, `alexscaves:mine_guardian`) shut down *Venom-Coil* completely (target can't be poisoned until broken!), and Lightning-immune foes wall *Jolt-Pin* until broken.
- **Solo tower:** Great in multi-mob rooms; sluggish against lone Poison-immune bosses where half the circuit goes silent until break.

**Numbers after limits:**
- *One target (10 s):* 10 Venom-Coil Chains (64) + 7 Arc-Coil Chains (46) + 1 Circuit-Dump (7) + Spells (2 Spores [4] + 7 Statics [20] + 11 Darts [33] = 57) + Poisoned DoT (9) = **183 dmg (18.3 DPS — 64% pure curio circuit!; TTK 6.5 s)**.
- *Crowd (6 × 20 HP):* t=0.0 s Spore-Mist (2 all 6) + t=0.5 s Static-Tag + both Chains (44 across 4 mobs; peak 1-cast **47**) + t=1.5–2.0 s follow-up Chains/Circuit-Dump → **2.0 s, 5 casts**.
- *Charge endurance:* 62 workhorse casts over **31.0 s (~549 dmg)**.
- *At 6 curios (after limits):* Adding *Snap-Coil* (on break → Chain, cd 2 s) + *Static-Snare* (Chain slows 2 s) adds just 1 Chain per break (**19.0 DPS**)—the 4 → 6 cliff is gone!

---

### Build 7: The Colossus Shepherd *(Summoning #2: Single Titan + Enchanting — Holy, Physical, Fire)*

**Fantasy:** A royal guardian-maker who invests all four staff slots into one towering radiant golem—healing it, shielding it, anointing its fists with fire, and letting it duel bosses toe-to-toe while you play field medic.

**Unrestricted loadout:**
- **Frame:** *Monolith-Cradle Frame* (`summoning`: `minion_health +60%`, `minion_damage +50%`, `minion_duration +60%`, `num_summons −1` [min 1]).
- **Wood:** *Sun-Cedar* (`holy`: `heal +40%`, `ward +1`; `fire`: `minion_damage +25%`, `damage +25%`).
- **Gems & Glyphs:**
  1. **Ruby → Forge Cinder-Titan** (`summoning`, `summon`, `fire`, `physical`; 1 Titan, 60 HP, 8 Fire dmg, 30 s life, 2 chg, 5 s cd, heavy) + **Glyph of Eternal Kiln** (`minion_health +40`, `minion_damage +4`, `minion_duration +20 s`, adds `holy` tag).
  2. **Topaz → Shepherd's Mend** (`enchanting`, `area`, `holy`; heal 8 to allies/summons, rad 5, 10 chg, 1.5 s cd, workhorse) + **Glyph of Golden Shell** (grants `3 wards` and `+40%` all-element resistance for 10 s).
  3. **Ruby → Flame-Anoint** (`enchanting`, `area`, `fire`; dur 10 s, rad 4, grants summon `+40% hit_pre`, 6 chg, 3 s cd, workhorse) + **Glyph of Solar-Cleave** (Titan attacks cleave rad 3 for full damage).
  4. **Topaz → Solar-Lance** (`sorcery`, `projectile`, `holy`; dmg 6, 10 chg, 0 cd, workhorse) + **Glyph of Rally** (heals active summon 6 HP and extends its duration +4 s on hit!).
- **Enchantment:** *Crown of Embers* — heals summons to full HP, grants 3 wards, and empowers their next hit `+100% hit_pre`.
- **Curios (4 — Named Effect: *Blessing*):**
  - *Source 1 (Hearth-Seal):* On `cantrip:healed` (summon, no cd) → **Blessing**.
  - *Source 2 (Anvil-Charm):* On `cantrip:warded` (summon, no cd) → **Blessing**.
  - *Result 1 (Radiant-Fist):* **Blessing** bursts `6 Holy` (rad 3) around the summon.
  - *Result 2 (Sun-Plate):* **Blessing** grants `+30%` all resistances to summon (8 s).

**The break attempt (Seam: Tri-stat Titan scaling + 100% resistance cap + infinite duration + dual-firing Mend):**
- Titan resolves at `136 HP`, `ceil(8 × 1.75 + 4) = 18 Fire` (`26 Fire` rad-3 cleave with Anoint!), and **68-second duration** (made permanent by *Rally*!).
- *Golden Shell* (+40%) + *Sun-Plate* (+30%) + innate Fire/Phys resistance pushes the Titan straight to the **100% player-summon immunity cap**, while every *Shepherd's Mend* heals AND wards—firing BOTH curio sources at once for `12 Holy` AoE around the Titan.
- *Where an existing rule intervenes:* The player-summon 100% cap stops the Titan from *healing* off its own Fire, and `from_break` doesn't stop *Crown of Embers* from doubling a 26-damage cleave to 52.
- **Unrestricted numbers:**
  - *One target:* 9 Titan swings (234) + Break (26) + 3 Mends (36) + 5 Solar-Lances/Blessings (60) = **356 dmg in 10 s (35.6 DPS; TTK 3.5 s)**.
  - *Crowd:* 26-damage rad-3 cleave kills all 6 in **1.5 s, 2 casts** (peak 1-swing cleave **156**).
  - *Charge endurance:* **Infinite** via *Rally* duration extension (136 s base even without it).
- **At 6 curios (unrestricted):** Adding *Titan's Stride* (on summon hit → Blessing) + *Solar-Flare* (`4 Fire` burst) pushes Titan cleave to 46 AoE/sec.

**The limits (keep the towering, actively-shepherded single-Titan feel):**
- **Reach for first:** **Never stack all three of `minion_health`, `minion_damage`, and `minion_duration` together; ban duration extension on heavy summons; and change *Anvil-Charm* from `warded` to `ward_lost`** so one Mend never double-fires both sources.
- **Frame (*Monolith-Cradle*):** `summoning`: `minion_health +40%`, `minion_damage +20%`, **max active summons locked to 1**; **global non-minion `damage −25%`** (no `minion_duration`).
- **Wood (*Sun-Cedar*):** `holy`: `heal +25%`, `radius +1`; `fire`: `damage +15%` (no `minion_damage` or `ward` on Wood).
- **Gems & Glyphs:**
  - *Forge Cinder-Titan:* 3 heavy charges, 30 s hard timer, base 60 HP (`104 HP`), base 8 Fire (`10 Fire`/s) + *Eternal Kiln*: `minion_health +20` only (adds `holy` tag; no damage, no duration).
  - *Shepherd's Mend* (2.5 s cd, 10 workhorse chg): heals `10 HP` + *Golden Shell*: `1 ward`, `+20%` elemental resistance (5 s, `refresh`, never stacks with curios to 100%).
  - *Flame-Anoint* (8 s dur, 4 s cd, 6 workhorse chg): `+25% hit_pre` (`13 Fire` single target) + *Solar-Cleave*: `4 Fire` rad-2.5 shockwave **on cast only** (not every swing!).
  - *Solar-Lance* (`ceil(6 × 0.75) = 5 Holy`, 1.0 s cd, 10 workhorse chg) + *Rally*: heals Titan `4 HP` on hit (**no duration extension**).
- **Enchantment (*Crown of Embers*):** Heals Titan `10 HP`, grants `1 ward`, and gives its next single hit `+50% hit_pre`.
- **Curios:**
  - *Hearth-Seal:* On summon `cantrip:healed` (**cd 2.0 s**) → **Blessing**.
  - *Anvil-Charm:* On summon `cantrip:ward_lost` (**cd 2.0 s**) → **Blessing**.
  - *Radiant-Fist:* **Blessing** deals `4 Holy` burst (rad 2.5) around summon.
  - *Sun-Stride:* **Blessing** grants `+15%` speed and `2 HP` regen (replaces `+30%` all-res).
- *Rejected:* Dropping the Titan's HP to 40 (makes a "colossus" feel like paper and collapses it into Build 2).

**What beats it:**
- **Counter-dungeon:** Fire-healing Elementals (`minecraft:blaze`, `minecraft:magma_cube`, 150% Fire—the Titan literally heals them until broken by Holy!) and wide swarms that surround the caster while the single-target Titan punches one mob at a time.
- **Solo tower:** Very strong on single-boss floors; slow on timed/swarm floors and stalled by Fire-healing bosses.

**Numbers after limits:**
- *One target (10 s):* Titan (7×13 + 1×18 [Crown] + 1×10 = 119) + 2 Flame-Anoint shockwaves (8) + 9 Solar-Lances (45) + 5 Hearth-Seal Blessings (20) = **192 dmg (19.2 DPS; TTK 6.0 s)**.
- *Crowd (6 × 20 HP):* Single-target Titan + periodic 4-damage shockwaves/Blessings → **6.5 s, 7 casts** (peak 1-cast crowd damage: **24**).
- *Charge endurance:* 3 Titans × 30 s = **90.0 s (~1,500 dmg)**.
- *At 6 curios (after limits):* Adding *Oath-Bell* (on Titan break → Blessing, cd 2 s) + *Vigil-Seal* (+15% Phys res 4 s) adds +4 Holy per break (**19.6 DPS**) with no immunity cap cheese.

---

### Build 8: The Bell-Ringer *(Enchanting / Ritualism — Holy, Ice, Poison, Arcane — Made for a Group)*

**Fantasy:** A fae herald whose chimes strip away every defence on a boss and wrap friends in protective wards—turning a casual sword-swinging ally or a specialized caster into a wrecking ball.

**Unrestricted loadout:**
- **Frame:** *Resonant-Chime Frame* (`enchanting` & `ritualism`: `duration +50%`, `radius +2`, `max_charges +2`).
- **Wood:** *Silver-Willow* (`holy`: `radius +1`, `ward +1`; `ice`: `duration +25%`).
- **Gems & Glyphs:**
  1. **Sapphire → Rime-Toll** (`ritualism`, `area`, `ice`; dmg 3, rad 4, applies `brittle_frost` [**−40% Phys/Fire/Ice**, 8 s], 8 chg, 2 s cd, workhorse) + **Glyph of Deep-Toll** (adds distinct status `cracked_hide` [**−30% Phys/Fire**], dur +2 s).
  2. **Peridot → Blight-Chime** (`ritualism`, `zone`, `poison`; 2/s, rad 3, 8 s, applies `corroded` [**−40% Light/Arcane/Dark**, 6 s], 5 chg, 3 s cd, heavy) + **Glyph of Souring** (adds distinct `soured` [**−30% ALL res**]).
  3. **Topaz → Ward-Chorus** (`enchanting`, `area`, `holy`; 2 wards + heal 6 to allies in rad 6, 6 chg, 3 s cd, workhorse) + **Glyph of Battle-Hymn** (allies gain `+30% hit_pre` for 8 s).
  4. **Amethyst → Bell-Crack** (`sorcery`, `area`, `arcane`; dmg 5, rad 4, 10 chg, 1 s cd, workhorse) + **Glyph of Expose** (adds distinct `unravelled` [**−30% ALL res**, 6 s]).
- **Enchantment:** *Final Peal* — applies distinct `shattered_core` (**−40% ALL res**, 5 s) + 2 wards to all allies in rad 8.
- **Curios (4 — Named Effect: *Toll*):**
  - *Source 1 (Resonance-Clapper):* On fresh debuff applied (no cd) → **Toll**.
  - *Source 2 (Chorus-Ring):* On paid `enchanting`/`ritualism` cast → **Toll** (rad 5).
  - *Result 1 (Hollow-Note):* **Toll** applies `hollow` (**−50% Fire/Ice/Phys**, 6 s—the author's 141 example).
  - *Result 2 (Dissonant-Note):* **Toll** applies `dissonant` (**−40% Light/Arcane/Holy**, 6 s).

**The break attempt (Seam: Unclamped distinct shred statuses × break doubling × co-op):**
- After 3 casts (1.5 s), six distinct statuses stack additively on a neutral 0% boss: Physical/Fire/Ice hit **−180% unbroken**, then with *Final Peal* (**−220%**) double on break to **−440% (5.4× damage!)**; Lightning/Arcane hit **−360% broken (4.6×!)**.
- A casual friend with a plain 6-damage iron sword (plus `+30% hit_pre` if spell-typed, or plain `6 × 5.4 = 33`/swing = **52.8 DPS** pure melee!) deletes bosses in seconds; even the support's own tiny spells hit for 45 DPS solo!
- *Where an existing rule intervenes:* Literally **nothing** in 0.1.0/0.2.0 stops distinct statuses from stacking to −440% broken—only the data-load warning flags the pack's deepest weakness.
- **Unrestricted numbers:**
  - *One target:* **~45.0 DPS solo (TTK 2.5 s)**; lifts a casual iron-sword ally from 9.6 to **52.8–68.8 DPS**!
  - *Crowd:* Rime-Toll + Bell-Crack (16 each) → **1.0 s, 2 casts** (peak 1-cast **96**).
  - *Charge endurance:* **25.0 s solo / 80 s co-op**.
- **At 6 curios (unrestricted):** A 3rd shred Result pushes broken bosses to **−500% (6× damage)**.

**The limits (keep the indispensable force-multiplier & protector feel):**
- **Reach for first:** **Engine rule: cap total status-sourced resistance reduction per element (`max_status_shred = −40%` unbroken, or "only the single largest shred status per element applies at once")** across ALL spells, glyphs, curios, enchantments, and players combined! That preserves −80% broken (1.8×) on neutral bosses and −180% broken (2.8×) when matching an innate −50% weakness, while making −440% mathematically impossible.
- **Frame (*Resonant-Chime*):** `enchanting` & `ritualism`: `duration +25%`, `radius +1`; **global `damage −20%`**.
- **Wood (*Silver-Willow*):** `holy`: `heal +20%`, `radius +1`; `ice`: `max_charges +2`.
- **Gems & Glyphs (each covers different elements instead of stacking the same one):**
  - *Rime-Toll* (`3 Ice`, rad 5, 3 s cd, 10 chg): `brittle_frost` (**−25% Phys & Ice**, 6 s) + *Deep-Toll*: `+2 s` dur + `chill` (no second shred!).
  - *Blight-Chime* (`2 Poison/s`, 7.5 s, rad 4, 4 s cd, 5 heavy chg): `corroded` (**−25% Fire & Light**, 6 s) + *Souring*: adds `−15% Poison/Dark` to `corroded`.
  - *Ward-Chorus* (`2 wards`, heal `4 HP` allies in rad 7, 6 s cd, 6 workhorse chg) + *Battle-Hymn*: **`+15% hit_pre`** for 5 s (down from +30%).
  - *Bell-Crack* (`4 Arcane`, rad 4, 1.5 s cd, 10 chg) + *Expose*: `unravelled` (**−25% Arcane & Holy**, 5 s).
- **Enchantment (*Final Peal*):** Grants `1 ward` to allies in rad 8 and **refreshes active shreds for the full 5 s break window** (never adds another shred layer).
- **Curios:**
  - *Resonance-Clapper:* On fresh shred applied (**cd 2.0 s**) → **Toll** (rad 4).
  - *Chorus-Ring:* On ally `cantrip:warded` (**cd 3.0 s**) → **Toll** (rad 5).
  - *Hollow-Note:* **Toll** upgrades active shreds on enemies in radius to **−35%** (single capped value, replaces −50% stack).
  - *Bell-Echo:* **Toll** deals `3 Holy` to enemies and heals allies `2 HP`.
- *Rejected:* Banning resistance shreds from curios (kills the author's lingering-shred example in 141 and robs support builds of their best knob).

**What beats it:**
- **Counter-dungeon:** Solo play with no allies to multiply, plus high-damage single targets that outlast its modest 10.3–13.6 solo DPS, or status-cleansing Species.
- **Solo tower:** Very tough to die in, but painfully slow (takes 2–3× longer per room than solo builds and risks running dry on heavy *Blight-Chime* charges).

**Numbers after limits:**
- *One target (10 s, solo):* Bell-Crack (43) + Rime-Toll (20) + Blight-Chime (21) + Tolls (19) = **103 dmg (10.3 DPS spells alone)**; weaving 3 broken sword swings = **136 dmg (13.6 DPS; TTK 8.8 s)**. *(With a casual iron-sword friend: lifts the friend's sword from 9.6 → **17.5 DPS**, giving a clean **27.8 DPS** duo!)*
- *Crowd (6 × 20 HP, solo):* Rime-Toll + Toll (breaks all 6) + Bell-Cracks + Blight-Chime → **3.5 s, 4 casts** (peak 1-cast **42**).
- *Charge endurance:* **30.0 s solo (~340 dmg) / ~60 s co-op**.
- *At 6 curios (after limits):* Adding *Peal-Gem* (on ally break → Toll, cd 2 s) + *Soothing-Chime* (Toll gives +1 ward to allies, cd 3 s) adds +1 Toll/break (+6 dmg/10 s) while shred stays locked at −35%.

---

### Build 9: The Charge Forger *(Ritualism / Sorcery — Dark, Fire)*

**Fantasy:** A blood-and-cinder pyromancer who slings dramatic heavy rituals nonstop—bleeding their own health and recycling kills and breaks back into fresh charges so the big guns stay hot.

**Unrestricted loadout:**
- **Frame:** *Crucible-Siphon Frame* (`ritualism` & `sorcery`: `damage +25%`, **`global max_charges +2`**, `cast_time −30%`).
- **Wood:** *Charred-Brimstone* (`fire`: `damage +25%`, `radius +1`; `dark`: `max_charges +2`).
- **Gems & Glyphs:**
  1. **Ruby → Hellfire Pillar** (`ritualism`, `area`, `fire`; dmg 16, rad 3, `cast_time 10` [0.5 s], 3 chg, 2 s cd, **heavy** [`triggers: true`]) + **Glyph of Ash-Tithe** (on kill by this spell: restores `+1 charge` to Hellfire Pillar).
  2. **Onyx → Soul-Rift** (`sorcery`, `line`, `dark`; dmg 14, range 24, 3 chg, 2 s cd, **heavy** [`triggers: true`]) + **Glyph of Harvest** (adds `fire` tag & type, `damage −2`, on kill restores `+1 charge` to all `dark` spells).
  3. **Onyx → Blood-Pact** (`ritualism`, `self`, `dark`; costs `4 HP`, restores `2 charges` to all heavy spells, 4 chg, 3 s cd, **workhorse**) + **Glyph of Sanguine-Tap** (`+1` more charge [3 total], `−1 HP` cost).
  4. **Ruby → Cinder-Leech** (`sorcery`, `projectile`, `fire`; dmg 6, heals caster `3 HP`, 10 chg, 0 cd, workhorse) + **Glyph of Ember-Drink** (heals `+3 HP` more → pays for Blood-Pact for free).
- **Enchantment:** *Fuel the Pyre* — `6 Fire` + restores `+1 charge` to **every spell on the staff** on break.
- **Curios (4 — Named Effect: *Tribute*):**
  - *Source 1 (Cinder-Chalice):* On paid `cantrip:kill` → **Tribute**.
  - *Source 2 (Crack-Chalice):* On `cantrip:break` → **Tribute**.
  - *Result 1 (Mana-Wick):* **Tribute** restores `1 charge` to a random heavy spell.
  - *Result 2 (Pyre-Oil):* **Tribute** bursts `4 Fire` (rad 3).

**The break attempt (Seam: Subverting the Heavy recharge profile with self-funding `restore_charges` loops):**
- Hellfire Pillar hits for `24 Fire` (5 heavy chg) and dual-element Soul-Rift hits for `19 Dark + 19 Fire = 38` (7 heavy chg).
- Every break refunds +5 charges; every kill refunds +3; and even against an unkillable boss, workhorse *Blood-Pact* refunds +3 to every heavy spell while *Cinder-Leech* heals the 3 HP cost back in one click. The heavy charge bar literally cannot empty.
- *Where an existing rule intervenes:* None—heavy spells set `triggers: true` by default (5.1), and `cantrip:restore_charges` has no cooldown or self-funding check.
- **Unrestricted numbers:**
  - *One target:* Soul-Rift (38, breaks → +10) + Hellfire (24) + Soul-Rift (38) + Leech (9) + Hellfire (24) = **120 HP dead in 3.0 s at FULL charges**. Over 10 s: **332 dmg (33.2 DPS)**.
  - *Crowd:* 1 Hellfire Pillar (0.5 s channel) deals 24 to all 6 → **0.5 s, 1 cast** (peak **192+**, generating +30 refunded charges!).
  - *Charge endurance:* **Infinite**.
- **At 6 curios (unrestricted):** Adding *Blood-Cup* (on self-hurt → Tribute) + *Ash-Surge* (+20% dmg 4 s) turns *Blood-Pact* into a damage-buffing AoE bomb (40+ DPS).

**The limits (keep the risky blood-and-pyre recycler feel):**
- **Reach for first:** **Ban self-funding charge glyphs (a spell's glyph may never restore charges to that same spell), put a 12-second player cooldown on Enchantment heavy-charge restores, keep heavy-restore off Curio Results, and give *Blood-Pact* a `triggers: false, time: none` profile** so it stretches a heavy bar instead of going infinite.
- **Frame (*Crucible-Siphon*):** `ritualism`: `damage +15%`, `cast_time −20%`, `max_charges +1` (`ritualism` only, never global).
- **Wood (*Charred-Brimstone*):** `fire`: `damage +15%`; `dark`: `range +25%` (no extra heavy charges).
- **Gems & Glyphs:**
  - *Hellfire Pillar:* base `15 Fire` (`ceil(15 × 1.30) = 20 Fire`), rad 3, `cast_time 15` (0.6 s after Frame), 3 s cd, 4 heavy chg + *Ash-Tithe*: on paid kill (`once_per_cast`), restores `1 charge` to a **different non-self spell** (feeds Soul-Rift, never itself).
  - *Soul-Rift:* base `13 Dark` (`ceil(13 × 1.15) = 15 Dark`), range 30, 3 s cd, 3 heavy chg + *Harvest*: adds `fire` tag (no second damage type!), `cooldown −10` (2.5 s), heals caster `2 HP` on kill (`once_per_cast`).
  - *Blood-Pact:* **costs `6 HP` (3 full hearts!)**, restores **`1 charge` to 1 heavy spell**, **3 charges (`triggers: false, time: none` — rest/site only!)**, 5 s cd + *Sanguine-Tap*: next cast within 4 s gets `+20% hit_pre` (turns the blood tax into a tactical burst button).
  - *Cinder-Leech:* base `5 Fire` (`6 Fire`), heals `2 HP`, 1.0 s cd, 10 workhorse chg + *Ember-Drink*: adds 1 `burning` (1/s, 3 s).
- **Enchantment (*Fuel the Pyre*):** Deals `5 Fire` and restores `1 heavy charge` with a **12-second player cooldown (`240 ticks`)** (at most 1 per boss break cycle!).
- **Curios:**
  - *Cinder-Chalice:* On paid `cantrip:kill` (`once_per_cast`, **cd 5.0 s**) → **Tribute**.
  - *Crack-Chalice:* On `cantrip:break` (`once_per_cast`, **cd 6.0 s**) → **Tribute**.
  - *Mana-Wick:* **Tribute** restores `1 workhorse charge` (never heavy!) and shaves `0.5 s` off active spell cooldowns.
  - *Pyre-Oil:* **Tribute** deals `4 Fire` (rad 2).
- *Rejected:* Setting `triggers: false` on all heavy spells (wipes out the entire Charge Forger fantasy; stretching 7 heavy casts to 12 through blood, kills, and breaks is the sweet spot).

**What beats it:**
- **Counter-dungeon:** Fire-healing + Dark-resistant rooms (Blazes paired with `E3`-style undead at Dark 75%) and aggressive burst mobs (`twilightforest:redcap_sapper`, `alexscaves:forsaken`) that punish dropping 3 hearts on *Blood-Pact* or standing still during *Hellfire Pillar*'s 0.6 s channel.
- **Solo tower:** Thrilling on burst floors, perilous on back-to-back endurance bosses where 12 heavy casts run dry and 6 HP sacrifices risk death.

**Numbers after limits:**
- *One target (10 s):* 3 Hellfire Pillars (20 + 24 [Sanguine-Tap] + 20 = 64) + 4 Soul-Rifts (60) + 6 Cinder-Leeches (36) + Break (5) + Tribute (4) + Burning (14) = **183 dmg (18.3 DPS; TTK 5.7 s)**.
- *Crowd (6 × 20 HP):* 1 Hellfire Pillar (`20` to all 6 + 4 Tribute) → **0.6 s, 1 cast** (peak **124**; earns 1 cross-spell charge + 1 Break heavy charge on 12 s cd).
- *Charge endurance:* 12 heavy casts + workhorse leeches over **28.0 s (~360 dmg)**, spending 18 HP offset by leeching.
- *At 6 curios (after limits):* Adding *Ember-Cup* (on self-hurt from Blood-Pact → Tribute, cd 5 s) + *Soot-Veil* (Tribute grants 1 ward) adds +4 Fire and safety to Blood-Pact (**19.1 DPS**), never infinite heavy charges.

---

### Build 10: The Cobbler's Staff *(All 4 Schools — Physical, Ice, Arcane, Holy — Looks Bad on Paper and Is Not)*

**Fantasy:** A pragmatic solo-tower veteran carrying an unglamorous Swiss-army staff of four elements, wards, roots, healing, and a taunting decoy—looking laughable on dummy DPS spreadsheets while calmly clearing every counter-dungeon and tower floor that murders flashier builds.

**Unrestricted loadout:**
- **Frame:** *Journeyman's Knot Frame* (`global`: `max_charges +3`, **`recovery −4 ticks`** [0.3 s global cadence!], `ward +1`).
- **Wood:** *Heart-Oak* (`projectile`: `num_projectiles +2`; `zone`: `duration +40%`; `summon`: `minion_health +40%`; `self`: `ward +1`).
- **Gems & Glyphs:**
  1. **Quartz → Gravel-Spray** (`sorcery`, `projectile`, `physical`; **dmg 1**, 4 pebbles, 16 chg, 0 cd, workhorse) + **Glyph of Flurry** (`num_projectiles +4`, adds `arcane` tag & type → 10 pebbles × 2 = 20 hits of `1`!).
  2. **Sapphire → Sleet-Screen** (`ritualism`, `zone`, `ice`; **dmg 1/pulse**, rad 3, dur 8 s, pulse 10, applies `chill`, 6 chg, 2 s cd, workhorse) + **Glyph of Hail-Sting** (`pulse −6` [4 ticks = 5/s], roots 1 s every 3rd pulse).
  3. **Amethyst → Mirror-Puppet** (`summoning`, `summon`, `arcane`; 1 decoy, 30 HP, **dmg 1 Arcane**, 20 s, taunts, 4 chg, 2 s cd, heavy) + **Glyph of Ward-Shell** (spawns with 5 wards, attacks 2/s).
  4. **Topaz → Humble-Mending** (`enchanting`, `self`, `holy`; heal 4, 2 wards, 6 chg, 2 s cd, workhorse) + **Glyph of Clear-Mind** (cleanses debuffs, restores 1 workhorse charge to every other slot).
- **Enchantment:** *Pin-Prick Flurry* — 4 separate hits of `1 Holy` (punches 99% Holy resistance AND strips 4 wards).
- **Curios (4 — Named Effect: *Nudge*):**
  - *Source 1 (Pebble-Sling):* On any spell hit dealing `≤ 2` damage (no cd) → **Nudge**.
  - *Source 2 (Ward-Thread):* On `cantrip:warded` (no cd) → **Nudge**.
  - *Result 1 (Thorn-Pin):* **Nudge** deals `1 Physical`.
  - *Result 2 (Frost-Pin):* **Nudge** deals `1 Ice` + applies `chill`.

**The break attempt (Seam: `UP`-rounding true-damage floor + `recovery` shrinkage):**
- On paper, every spell says `damage: 1`. In play, `ceil(1 × 0.01) = 1` ignores every resistance up to 99%!
- At `0.3 s` recovery, *Gravel-Spray* lands 8 capped hits of `1` every 0.3 s (**26.7 true DPS** even against a 90%-all-resist tower boss where Build 1 deals 3 DPS!), while *Sleet-Screen* perm-roots, *Puppet* tanks with 5 wards, and *Clear-Mind* makes workhorse charges infinite.
- *Where an existing rule intervenes:* `hits_per_target_tick = 8` caps the 20-hit Gravel-Spray at 8 hits per cast—which is still 26.7 true DPS!
- **Unrestricted numbers:**
  - *One target:* **~266 dmg in 10 s (26.6 DPS neutral — and ~24.0 DPS against a 90%-resist boss!; TTK 4.2 s)**.
  - *Crowd:* Sleet-Screen perm-root + spread pebbles/Nudges → **2.5 s, 5 casts** (peak **34**).
  - *Charge endurance:* **Infinite** via *Clear-Mind*.
- **At 6 curios (unrestricted):** A 3rd `1-damage` Result + 3rd Source caps `hits_per_target_tick = 8` on every single tick with unstoppable 1-damage packets.

**The limits (keep the ugly-on-paper, unbeatable-in-solo-towers Swiss-army feel):**
- **Reach for first:** **Lock `recovery` permanently at 10 ticks (never modifiable by stats), and enforce a minimum base `damage` of `3` on multi-hit projectiles and pulsing zones** (at `3`, 75% resistance actually cuts `3 → 1`, restoring resistance math while keeping the author's `UP` rule for ghost-breaking intact!).
- **Frame (*Journeyman's Knot*):** `global`: `max_charges +2`, `damage −10%`; `self`: `ward +1` (**no `recovery` change**).
- **Wood (*Heart-Oak* — a non-elemental structural Wood!):** `zone`: `duration +20%`; `summon`: `minion_health +25%`.
- **Gems & Glyphs:**
  - *Gravel-Spray:* base `3 Phys` × 2 stones (spread 12°, 16 chg, 0.5 s cd, workhorse) + *Flurry*: `+1 stone` (3 stones = **9 Phys** point blank, 6 mid-range) + **`cooldown +20` (1.5 s total)** (no second element).
  - *Sleet-Screen:* base `3 Ice`, dur 9.6 s (with Wood), pulse 20, 8 chg, 3 s cd, workhorse + *Hail-Sting*: `pulse −4` (0.8 s), `duration −1.6 s` (8.0 s = 10 pulses), **roots 1.5 s once per enemy per zone** (no perm-root).
  - *Mirror-Puppet:* 38 HP, `3 Arcane`/s (1/s), 20 s, 6 heavy chg, 3 s cd + *Ward-Shell*: spawns with `2 wards` and taunts within 6 blocks.
  - *Humble-Mending:* heal `4 HP`, `2 wards`, 8 workhorse chg, 4 s cd + *Clear-Mind*: cleanses 1 debuff and bursts `4 Holy` rad 3 (**no charge refilling**).
- **Enchantment (*Pin-Prick Flurry*):** `2 Holy + 2 Arcane` (= **4** neutral; still strips 2 wards on break and touches two elements).
- **Curios (rewarding 4-element alternation!):**
  - *Pebble-Sling:* On casting a spell of a **different element** than your previous paid cast (**cd 1.5 s**) → **Nudge**.
  - *Ward-Thread:* On `cantrip:ward_lost` (caster or puppet, **cd 2.0 s**) → **Nudge**.
  - *Thorn-Pin:* **Nudge** deals `3 Physical` and chills 2 s.
  - *Mender's Knot:* **Nudge** heals caster (or puppet) `2 HP`.
- *Rejected:* Changing global `UP` rounding to `TOWARD_ZERO` (breaks the author's Physical-99% ghost-breaking guarantee).

**What beats it:**
- **Counter-dungeon:** Strict DPS races (regenerating bosses that heal 10+ HP/sec or enrage timers) where 13.8 DPS simply cannot outpace enemy sustain.
- **Solo tower:** **Best in class.** Four elements break every immunity, 3-stone spray + 2-hit Break strips wards, and Puppet + root + chill + 2 wards/4 s + 18 HP healing/10 s let it walk out of every mixed-theme tower floor alive.

**Numbers after limits:**
- *One target (10 s):* Mirror-Puppet (27) + Sleet-Screen (30) + 6 Gravel-Sprays (54) + 2 Humble-Mendings (8) + 5 Pebble-Sling Nudges (15) + Break (4) = **138 dmg (13.8 DPS; TTK 8.0 s)**—looks dismal on a dummy, yet adds **+18 HP healed, 4+ wards, a 38 HP taunt, and permanent chill** every 10 s!
- *Crowd (6 × 20 HP):* Sleet-Screen (root + 5 pulses = 15) + Humble-Mending (4) + Break (4) → **3.7 s, 3 casts** (peak 1-cast **42**).
- *Charge endurance:* 16 Gravel-Sprays + 8 Sleet-Screens + 6 Puppets + 8 Mendings → **~120 s (~836 dmg)**.
- *At 6 curios (after limits):* Adding *Chill-Tag* (on fresh chill/root → Nudge, cd 2 s) + *Steady-Pin* (+10% all-res 4 s) nudges DPS to **14.4 DPS** while hardening tower survival.

---

## 3. The Ten Side by Side

*(All numbers below are **after limits**, at 4 curios, on neutral targets.)*

| # | Build | 1v1 (10 s DPS / TTK) | Crowd (6×20 HP) | Endurance (Active / Total) | Counter-Dungeon | Solo Tower | Group |
|---|---|---|---|---|---|---|---|
| 1 | **Frostfire Shotgun** | **27.8** *(17.0 mid)* / 4.0 s | 0.5 s (2 casts) | 22.5 s / ~574 | Poor *(Fire/Ice heal)* | Fragile | Strong *(with tank/shred)* |
| 2 | **Chaff Engine** | **23.7** *(17.8 idle)* / 5.0 s | 4.5 s (4 casts) | ~100 s / ~1,900 | Poor *(AoE/Dark-Phys)* | Good *(weak to AoE)* | Fair *(friendly-fire risk)* |
| 3 | **Metronome** | **20.8** / 5.5 s | 1.25 s (2 casts) | ~42 s / ~800 | Bricked *(Undead/Construct)* | Medium | Good *(zone lockdown)* |
| 4 | **Iron Warden** | **15.2** *(2–3 casts)* / 8.0 s | 4.0 s (1 cast) | 71 s / ∞ melee | Weak *(ranged/Phys-99)* | Steady | Great *(frontline tank)* |
| 5 | **Glass Domino** | **22.1** / 4.5 s | **0.0 s (1 cast)** | 13.5 s / ~307 | Poor *(Light-imm/lockout)* | Risky *(short bar)* | Great *(add clearer)* |
| 6 | **Wiretap** | **18.3** / 6.5 s | 2.0 s (5 casts) | 31.0 s / ~549 | Bricked *(Poison-imm)* | Medium | Good *(chain chip)* |
| 7 | **Colossus Shepherd** | **19.2** / 6.0 s | 6.5 s (7 casts) | 90.0 s / ~1,500 | Bricked *(Fire-heal)* | Good *(slow on swarms)* | Good *(off-tank)* |
| 8 | **Bell-Ringer** | **10.3** *(13.6 sword)* / 8.8 s | 3.5 s (4 casts) | 30 s solo / 60 s grp | Slow *(solo)* | Poor *(too slow)* | **MVP *(×1.7–1.8 party)*** |
| 9 | **Charge Forger** | **18.3** / 5.7 s | 0.6 s (1 cast) | 28.0 s / ~360 | Poor *(Fire-heal/burst)* | Risky *(HP tax)* | Good *(burst nuker)* |
| 10 | **Cobbler's Staff** | **13.8** / 8.0 s | 3.7 s (3 casts) | ~120 s / ~836 | Weak *(regen races)* | **MVP *(zero walls)*** | Fair *(self-sufficient)* |

### Still too strong or too weak after limits

- **Still too strong (by ~20–25%):** **Build 1 (*Frostfire Shotgun*) at point blank (27.8 DPS)** still sits 5–6 DPS above other pure casters because alternating two dual-element cooldowns dodges a single spell's cooldown. Cutting Frost Shard's base from 7 to 6 (12 dmg instead of 16) brings point blank to **~24.8 DPS**, right at the top of the specialist band. Separately, **Builds 2 and 7 (Summoners)** show **3× to 6× the charge-bar endurance** (~1,500–1,900 dmg) of Sorcerers (~307–574) *if minions stay alive*—playtesting must check whether enemy AoE brings that in line (Section 6).
- **Still too weak (by ~15–20%):** **Build 9 (*Charge Forger*, 18.3 DPS)** pays heavy charges, a 0.6 s channel, *and* 3 hearts of self-damage, yet trails workhorse Sorcerers (#1 and #5). Raising *Sanguine-Tap* from +20% to +35% `hit_pre` and *Soul-Rift* base from 13 to 15 lifts it to **~21.5 DPS**—earning its blood tax. **Build 6 (*Wiretap*, 18.3 DPS)** is fair overall given its 2.0 s crowd clear, just ~10% soft on lone bosses (fixing *Jolt-Pin* to deal +1 when Chain finds no jump target solves it cleanly).

### Playing three together: Builds 8 (*Bell-Ringer*) + 1 (*Frostfire Shotgun*) + 4 (*Iron Warden*)

Even **after every limit above**, watch what happens when these three fight a **300 HP neutral boss** (break meter 75, 5 s break, 5 s lockout):

- **Sum of solo DPS:** `27.8 (#1) + 15.2 (#4) + 10.3 (#8) = 53.3 DPS`.
- **What actually happens together:**
  1. **Role cover:** Build 4 holds boss aggro so Build 1 stands safely at point blank without dying, while Build 8's *Ward-Chorus* heals and shields both of them.
  2. **The shred + break accelerator:** Build 8 applies −35% Fire/Ice/Physical/Holy (`Hollow-Note` cap) and `+15% hit_pre` (`Battle-Hymn`, spells only—weapon hits skip `hit_pre`). Because Fire, Ice, and Physical are now weaknesses, every hit fills the 75-point break meter at **double rate**: the trio breaks a 300 HP boss in **0.5 seconds** (40 fill at t=0.0 s + 44 from Frost Shard at t=0.5 s = 84/75!).
  3. **The hidden double-rounding spike:** Build 1's small 3-damage bolts pass through two `UP`-rounded steps while broken (−70% + +15% `hit_pre`): `ceil(3 × 1.70) = 6`, then `ceil(6 × 1.15) = 7` (**+133% damage** from −70% and +15%!). Cinder Bolt jumps from `12 → 28`, Frost Shard from `16 → 36`. Build 4's iron sword jumps from `6 → 11` (broken −70% Phys), and Halo thorns from `5 → 11`!
  4. **Combined result:** In the first 3.5 s, Build 1 lands ~202 dmg, Build 4 ~90 dmg, Build 8 ~35 dmg = **327 damage — killing a 300 HP boss in 3.3 seconds**, before the first break ends or `break_lockout` even starts! Over a 10 s dummy window: **~93.0 DPS** (`56 + 24 + 13`)—a **1.74× multiplicative jump** over their 53.3 solo sum.
- **Casual-friend check:** Swap Build 4 out for the casual friend with an unenchanted iron sword and basic Fire Bolt. Build 8 lifts her iron sword from 9.6 to **17.5 DPS**, shields her from hits, and Build 1's break turns her swings into huge chunky blows—she genuinely helps carry the fight without needing a spreadsheet.

---

## 4. The Rules of Authoring

Keep this sheet when writing the next hundred parts. Rules marked **[Engine]** cannot be trusted to discipline alone and should be enforced in Java or at data load.

### Frames
1. **Never stack two multiplicative factors of one school** on one frame (`num_projectiles` + big `damage%`; `num_summons` + `minion_damage`; `duration` + `pulse` cut). Pair a hit-count or body-count buff with a mild `damage` penalty (`−15%` to `−20%` or `−1` flat).
2. **Summoning and Support frames must tax off-role spell damage** (`−20%` to `−40%` on non-summon or global `damage`), or autonomous minions + workhorse bolt spam will out-DPS pure Sorcerers.
3. **Never modify `recovery` (the 0.5 s global cast cadence)** on any frame, wood, or glyph **[Engine: reject `recovery` modifiers at load]**.
4. **Never put global `max_charges +`** on a frame that also buffs heavy-spell schools; scope extra charges to a single school or workhorse tag.

### Woods
1. **At most ONE element's `damage%` per Wood, capped at +15% to +20%** **[Engine: data-load check]**. If a Wood touches two tags, the second must be non-damage utility (`radius`, `range`, `max_charges`, `heal`)—never a second `damage%` that a dual-element glyph can double-dip.
2. **Never put `num_projectiles`, `num_summons`, `minion_damage`, or `pulse` reductions on a Wood.** Leave delivery multiplication to Frames and Glyphs so Wood + Frame stay readable.
3. **Include non-elemental structural Woods** (like *Heart-Oak*: zone duration, summon health, range, charges) so 3-to-4-element solo-tower staves aren't taxed for being versatile.

### Gems (Spells)
1. **Minimum base `damage` of `3` on any multi-hit projectile or pulsing zone** **[Engine: data-load warning/check]**. At `1` or `2`, `UP` rounding lets tiny hits punch straight through 75–99% resistances.
2. **Check `ceil()` on small bases before writing negative percents.** Under `UP` rounding, `−20%` on base 3 or 4 rounds right back to 3 or 4 (`ceil(3.2) = 4`). Use flat penalties (`−1`) or `≥ −25%` / `−34%`.
3. **Any spell that restores heavy charges** (like a blood-sacrifice spell) must use a `triggers: false, time: none` recharge profile and carry a real non-refillable cost (e.g., 6 HP) so it stretches a bar rather than looping infinitely.
4. **Keep base zone `pulse` ≥ 20 ticks (1.0 s)** so glyphs have safe headroom without flirting with tick-spam.

### Glyphs
1. **Dual-element rule:** A glyph that adds a second damage type must cut `damage` by at least `ceil(base / 2)` flat (e.g., −3 to −4 on base 6–7), add `cooldown ≥ 10–20` ticks if base cooldown is 0, and **never also add `num_projectiles`, `num_summons`, or cut `pulse` on that pair** **[Engine: load check]**.
2. **Pulse rule:** Only glyphs may shorten `pulse`, by flat ticks only, **never below `max(10, base / 2)`** **[Engine: hard floor `min_pulse_ticks = 10` and ignore `%` on `pulse`]**, and always paired with a `duration` cut so total pulses grow modestly.
3. **No self-funding or infinite-timer glyphs:** A glyph may **never** restore charges to its own spell **[Engine: load check]**, and may never extend a heavy summon's duration.
4. **Default `include_free: false`** on every kill-recast and minion-death-burst glyph.
5. **Compatibility floor (anti-dead-face):** Give every glyph authored designs across at least 4–6 gems of its school/theme—and preview compatible gem types at the tracing station *before* carving—while keeping narrow specialist glyphs slightly punchier than broad universal ones.

### Enchantments (Break Effects)
1. **Linear crowd scaling only ($O(N)$, never $O(N^2)$):** Because one AoE spell breaks an entire pack simultaneously, make Break Effects single-target (`5–8` dmg), single-target + 1 bounded jump (`6 + 2`), or a small splash capped at **2 break-splash hits per target per tick** **[Engine]**. Never a wide radius-3+ AoE burst.
2. **Heavy-charge restore cap:** Any Break Effect restoring a heavy charge requires a **player-level cooldown of ≥ 240 ticks (12 s)** **[Engine]** and restores 1 charge to 1 spell, never "all spells."
3. **No free multi-pulse zones or multi-summons:** Spawn at most 1 minion (under the 8 cap), and extend/refresh statuses or zones instead of spawning duplicate zone entities.
4. **Refresh shreds, don't stack past the cap:** Support Break Effects should lock in existing shreds for the 5 s window rather than piling a fresh shred on top.

### Curio Sources
1. **Default `once_per_cast: true` on every Curio Source** **[Engine]**: a 3-bolt or 2-element cast triggers each Source at most once per cast, never once per hit.
2. **Mandatory cooldown on every Curio Source** **[Engine: schema requires `cooldown ≥ 20`]**: setup/status triggers `20–40 ticks` (1–2 s); always-on tag/cast triggers `30–40 ticks` (1.5–2 s); hurt/ward/break/kill triggers `40–100 ticks` (2–5 s).
3. **No periodic triggers and no raw minion triggers** **[Engine]**: `include_periodic: false` on Curio Sources, and minion hits (`minion_hit`) are ignored unless explicitly opted in with `cooldown ≥ 40 ticks`.
4. **Stagger twin sources under 144 B:** Never author two Sources of the same Named Effect that can fire from one bare cast (pair "hit vs burning" with "hit vs chilled", or "on heal" with "on ward lost"—never "Fire hit" + "Ice hit" on a dual-element bolt).

### Curio Results
1. **One raw-damage Result per Named Effect (the 144 B safeguard):** Across the entire pack, each Named Effect has **at most ONE flat-damage Result** (3–5 damage). All other Results for that Named Effect are utility, +1 jump, slow, heal, speed, or capped shred. This single rule makes 144 B safe at both **4 slots and 6 slots**.
2. **No input-echo loops** **[Engine: static graph check at data load]**: A Result on Named Effect $X$ may never emit the trigger condition of any Source of $X$ (e.g., no `ward` on a `ward_lost` effect; no `poisoned` on a `poisoned`-applied effect).
3. **Shared resistance-shred cap** **[Engine]**: All status-sourced resistance reductions share a cap (`max_status_shred = −40%` unbroken per element, or largest shred per element wins) across spells, glyphs, curios, enchantments, and co-op allies.
4. **No heavy-charge battery on Results:** Curio Results restore `workhorse` charges or shave ≤ 0.5 s of cooldown only.

---

## 5. What I Would Change in the Design Itself

Six specific proposals, stated plainly with what each costs:

1. **Cap total status-sourced resistance shred per element (`max_status_shred = −40%` unbroken, or largest shred wins).** *This asks to change 2.11's unclamped additive status sum*, because without it one support (or a co-op group) stacks four or five distinct shreds into −400% broken (5× damage), trivializing every boss. *What is lost:* Unbounded debuff-stacking combo memes (innate enemy weaknesses still stack with the −40% shred, so matching a −50% weakness still reaches −180% broken / 2.8×).
2. **Mark minion attacks `minion_hit` (ignored by triggers by default like `periodic`, while still qualifying for Break Effects).** *This asks to add one flag to 2.9*, because otherwise 8 autonomous minions bypass player recovery and fire `paid` curio triggers 8 times per second. *What is lost:* Passive pet-proc machine-gunning (pet-proc builds still work cleanly via opt-in `include_minion: true` curios with a 2 s cooldown).
3. **Add `once_per_cast`, mandatory Source cooldowns, `min_pulse_ticks = 10` (no `%` on `pulse`), and unmodifiable `recovery` to the engine.** *This asks to tighten 2.3 and 1.141*, because multi-hit delivery buses and denominator shrinkage defeat additive math faster than any damage bonus can. *What is lost:* Ultra-fast 4-tick zone blenders and per-pellet curio floods.
4. **Combine step 4 (resistance) and step 5 (`hit_pre`) into one final `UP` rounding pass.** *This asks to change 2.4 step 5 from rounding twice to rounding once*, because our 3-player group test showed small 3-damage hits jumping `3 → 5 → 6` (+100%) from just −35% shred and +15% `hit_pre`. *What is lost:* A hidden 1–2 point free bonus on small multi-hits under buffs; *what is gained:* predictable co-op scaling.
5. **Give Cantrip curios a cap of 4 active magic curios (or their own 4 slots) separate from utility curios like the Beaked Mask.** *This asks to revisit 142 C (sharing ordinary curio slots)*, because under 143 B (lone half does nothing), wearing one Beaked Mask in a gas cave drops a 4-slot caster to 3 slots—leaving one curio half dead or forcing awkward 2+1 splits—while simply adding more shared slots (6+) risks $3 \times 3$ pressure if any Named Effect ever gets a second damage Result. *What is lost:* Simplicity of reusing existing slots with zero slot config.
6. **Show every glyph's compatible gem types (even unlearned cuts, by gem family) at the tracing station before carving.** *This asks to add UI info beside 139 A (permanent glyphs)*, not to remove permanence—so a player never ruins a carved staff by guessing wrong on which dungeon cuts will later pair with its permanent glyphs. *What is lost:* Blind mystery about which pairs exist; *what is gained:* permanence feels strategic instead of punishing.

---

## 6. What Could Not Be Settled on Paper

Only real play can measure these seven things:

1. **Real 3D bolt hit rates under spread:** Build 1 drops from 27.8 DPS (point blank, 2/2 bolts) to 17.0 DPS (mid-range, 1/2 bolts). Real mob hitboxes (tiny `twilightforest:kobold` vs. huge `twilightforest:troll` or `minecraft:iron_golem`) and 3D dodging will show where its true average lands.
2. **Real minion lifespan and AI uptime:** Builds 2 and 7 look 3×–6× ahead in charge endurance (~1,500–1,900 dmg) assuming minions survive their full 20–30 s and swing once a second. Real mob AoE, knockback, pathing obstacles, and friendly-fire spells (3.5) will decide whether minions actually last 25 s or die in 6 s.
3. **Real enemy attack speed against reactive builds (#4):** Build 4's damage scales directly with how often mobs swing at the player (assumed 1 per 1.5 s) and how often casters pop wards; modded mobs vary widely.
4. **Zone uptime and crowd clustering in 3D space (#3 and #5):** Whether mobs stay inside a 3.5-block circle for 8 seconds or cluster 6-deep in radius 4 depends on actual dungeon room width, doorways, and mob AI (kiting ranged mobs vs. rushing melee packs).
5. **Solo tower pacing between floors:** A 5-second out-of-combat gap between rooms fully refills workhorse staves (#1, #5, #6, #10) while leaving heavy staves (#2, #3, #7, #9) drained. Tower room spacing and shrine/draught placement will shift the Workhorse vs. Heavy balance dramatically.
6. **Portable workstation behaviour:** If players carry a workstation to swap gems right outside every boss room or dungeon door, counter-dungeons lose their teeth and Build 10's versatility advantage vanishes; testing will show whether workstations must be anchored or slow to re-attune.
7. **Server tick cost in multi-player chaos:** Four players combining minions, zones, Chain curios, and 20-mob dungeon packs will test real tick time and Qualia outline sync overhead even inside the 24-action/tick budget.

---

## Direction

- **Voice & structure:** Plain, mobile-friendly prose with short paragraphs, zero subjective feel questions (every recommended limit carries a concrete default and mechanical reason), and narrow tables. All six deliverable sections sit inside `## Work` so it can be lifted straight into `prototypes/magic/` if wanted.
- **What I chose to emphasise:** Cross-part interactions rather than single-part tuning—especially the hidden multiplicative seams (`damage × projectiles × 2 elements`, `duration / pulse`, $O(N^2)$ simultaneous AoE break blasts, $M \times N$ curio explosion under 144 B, and double `UP`-rounding in co-op)—and honoring the author's settled calls (144 B via staggered sources + one damage Result per Named Effect; `UP` rounding kept intact by flooring multi-hit base damage at 3).
- **Benchmark assumptions:** Standardized all ten builds on three neutral (0% resist, 0 armour) measures directly scaled from `suite-cantrip.md` section 5: (1) 10 s DPS and TTK on a 120 HP elite (meter 30, 5 s break, 5 s lockout); (2) clear time, casts, and peak 1-cast damage on 6 × 20 HP foes in radius 4 (meter 5 each); (3) active combat seconds and total damage from one full charge bar in continuous combat (`in_combat: false` time recharge paused). Assumed 1 mob melee hit per 1.5 s for Build 4's reactive math, 100% minion survival for Builds 2 and 7, and 100% zone uptime for Build 3—all flagged in Section 6 as play-dependent.
- **Invented facts (all working labels, none claiming pack IDs):**
  - *Gem families mapped to elements:* Ruby (Fire), Sapphire (Ice), Citrine (Lightning), Amethyst (Arcane), Quartz (Physical), Onyx (Dark), Topaz (Holy), Peridot (Poison).
  - *Ten frames:* Scatter-Spire, Rookery, Hourglass-Loom, Aegis-Spindle, Fulcrum-Arc, Conduit-Lattice, Monolith-Cradle, Resonant-Chime, Crucible-Siphon, Journeyman's Knot.
  - *Ten woods:* Rime-Ember Heartwood, Grave-Yew, Bog-Heart Alder, White-Ash, Storm-Glass Birch, Copper-Bough, Sun-Cedar, Silver-Willow, Charred-Brimstone, Heart-Oak.
  - *Forty working spell cuts, forty glyph pairs, ten break enchantments, and ten named curio effects* (*Splinter, Harrow, Miasma, Retaliate, Fracture, Chain, Blessing, Toll, Tribute, Nudge*) with 40+ working Source/Result curios.
  - *Verified creatures named from `reference/dumps/entity_type.txt` and decision 0011:* `minecraft:blaze`, `minecraft:magma_cube`, `minecraft:breeze`, `minecraft:skeleton`, `minecraft:vex`, `minecraft:phantom`, `minecraft:iron_golem`, `twilightforest:wraith`, `twilightforest:skeleton_druid`, `twilightforest:redcap_sapper`, `twilightforest:kobold`, `twilightforest:troll`, `alexscaves:mine_guardian`, `alexscaves:magnetron`, `alexscaves:deep_one_mage`, `alexscaves:forsaken`, `rottencreatures:frostbitten`.

---

## Summary

Analysed the 2026-12-15 Cantrip staff design through seven cross-part seams and ten full, arithmetic-checked builds covering all four schools, all eight elements, two distinct summoners, a near-zero-cast melee enchanter, a break specialist, a curio-only build, a co-op support, a heavy-charge recycler, and a paper-ugly solo-tower Swiss-army staff. Before limits, builds reached 26–155 DPS and 714-damage single-cast crowd wipes; after component limits, solo builds settle cleanly into 10.3–27.8 DPS while preserving each fantasy, and a 3-player group test (Builds 8 + 1 + 4) uncovered a 1.74× co-op spike driven by double `UP` rounding on small multi-hits. Distilled authoring rules for all seven part types (highlighting the "one damage Result per Named Effect" rule that makes 144 B safe at 4 and 6 slots), six open design-change asks, and seven play-only measurements.

Problems hit: none (no tool refusals, no unreadable files, no workarounds).
