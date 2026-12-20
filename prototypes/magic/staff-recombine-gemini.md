# The ten builds taken apart and recombined: Gemini Neon XHigh's second round

Whole and unedited, the reply of a Gemini Neon XHigh run (gemini-4-neon-xhigh, `tools/agy.js creative writer`) of 2026-12-16 to `prototypes/magic/staff-recombine-brief.md`, on the author's word. It follows its first round, `prototypes/magic/staff-builds-gemini.md`, and corrects it in places. Names and numbers are working drafts, none of them taken by the author; the plan session's check is in its log entry, not here.

---

## Work

# Recombining the Ten Cantrip Builds: Is the Parts Bin a Real Construction Kit?

*All 110 core parts below use their exact post-limit numbers from `prototypes/magic/staff-builds-gemini.md`. The six proposed engine guards and the "one damage Result per Named Effect" rule are assumed in force; where a combination breaks, each entry states what holds it (a guard, a part's wording, or nothing).*

---

## First-Round Corrections (Found Before Recombining)

Taking the ten builds apart exposed **seven errors** in my 2026-12-15 analysis:

1. **Two Named Effects broke my own "one damage Result per Named Effect" rule.** *Splinter* still carries two flat-damage Results (*Razor Facet* `2 Ice` + *Sear Facet* `2 Fire`), and *Fracture* carries two (*Echo-Volt* `3 Light` + *Static-Arc* `2 Arcane` to another mob). I keep their numbers unchanged here and trace what *Splinter* breaks in Section 5.
2. **Three post-limit / 6-slot curios violated my own "no input-echo loop" rule.**
   - Build 7's *Sun-Stride* (`2 HP` regen on *Blessing*) triggers *Hearth-Seal* (summon `cantrip:healed` → *Blessing*) via NeoForge's heal event whenever the Titan is hurt (Section 5, Break #7).
   - Build 8's 6-slot *Soothing-Chime* (`+1 ward` on *Toll*) echoes *Chorus-Ring* (ally `warded` → *Toll*).
   - Build 10's 6-slot *Chill-Tag* (fresh `chill`/`root` → *Nudge*) is echoed by *Thorn-Pin* (`chill` 2 s), relying solely on `include_free: false`.
3. **Missed a tag-scope bonus on *Pall of Rot* (Build 3).** *Blight-Vein* adds the `poison` tag at Stage 2, so *Bog-Heart Alder*'s `poison: damage +20%` applies at Stage 3. *Pall of Rot* resolves to `ceil(3 × 1.20) = 4 Dark/pulse` (not `3`), lifting Build 3's true 10 s total from `208` to **`217` (21.7 DPS)**.
4. **Forgot to remove a radius bonus on *Blazing Step* (Build 1).** Post-limit *Rime-Ember Heartwood* moved `radius +1` from `fire` to `ice`, dropping *Blazing Step* from radius 3 to **radius 2**—too small to sweep a radius-4 crowd. Build 1 also left `chill` duration and `burning` `max_stacks` unstated.
5. **Misread Cantrip's Break Effect trigger on curio-caused breaks (Builds 3 and 8 crowd openers).** Under `suite-cantrip.md` 2.13, a curio hit carries no staff spell and never fires the staff's Break Effect. In Build 3's opener, *Mire Anchor* (4) leaves 20 HP mobs at 4/5 meter and *Miasma* (3) breaks them, so *Festering Ground* waits until *Mire Circle*'s first pulse at 1.25 s (clear time stays 1.25 s / 2 casts, but peak 1-cast crowd damage drops from `96` to **`42`**). Same on Build 8's *Rime-Toll* + *Toll* opener.
6. **Small post-limit slips:** *Blight-Chime* (Build 8) is a pulsing zone with base `damage: 2` (below my own floor of `3`); *Ward-Chorus* with *Silver-Willow* (`holy: heal +20%`) heals `5 HP` (not `4`); *Phase-Blink + Rift-Snap* (Build 5) gets radius `3` on *Fulcrum-Arc* if its departure burst reads `radius`; *Blood-Pact* (Build 9) needs base `2` charges (3 with Frame) to match its 18 HP math.
7. **Overstated two big claims from Round 1:**
   - **Negative `%` Frame penalties vanish under `UP` rounding.** *Journeyman's Knot* (`-10%`) costs **0 damage** on every base `≤ 9`; *Scatter-Spire* (`-15%`) costs **0 damage** on every base `≤ 6`; *Conduit-Lattice* and *Resonant-Chime* (`-20%`) cost **0 damage** on every base `≤ 4`—and none of them touch `minion_damage`.
   - **"One damage Result per Named Effect" does NOT make 6 curio slots flat (Question 147).** It stops $3 \times 3$ inside one effect, but 6 slots can still wear **three separate 1+1 damage pairs from three different Named Effects** (+8 to +10 DPS; Section 5, Break #9).

---

## 1. The Bin, Weighed

Verdicts: **hub** (wanted by many builds), **piece** (good in several), **lock** (works only in its home build), **dead** (hardly wanted at all).

### Verdict counts by part kind (110 core parts)

| Kind | Total | Hub | Piece | Lock | Dead |
|---|---:|---:|---:|---:|---:|
| Frames | 10 | 5 | 4 | 1 | 0 |
| Woods | 10 | 4 | 4 | 1 | 1 |
| Faces (Gem + Glyph) | 40 | 14 | 23 | 2 | 1 |
| Enchantments | 10 | 6 | 2 | 1 | 1 |
| Curio Sources | 20 | 9 | 6 | 4 | 1 |
| Curio Results | 20 | 7 | 8 | 3 | 2 |
| **Total** | **110** | **45 (41%)** | **47 (43%)** | **12 (11%)** | **6 (5%)** |

Curios hold **10 of the 18** locks and dead parts; Frames, Faces, and Enchantments recombine far more freely.

### Frames (10)

| Frame (#) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Scatter-Spire** (#1) | `sorcery` projectiles | All 6 other `sorcery` projectiles (#2,#3,#6,#7,#9,#10); `-15%` vanishes on base `≤ 6` | **hub** |
| **Rookery** (#2) | `summoning` faces | *Cinder-Titan* (#7, spawns 2!), *Mirror-Puppet* (#10, spawns 2!) | **piece** |
| **Hourglass-Loom** (#3) | `ritualism` faces | *Spore-Mist* (#6), *Rime-Toll*/*Blight-Chime* (#8), *Hellfire* (#9), *Sleet-Screen* (#10) | **hub** |
| **Aegis-Spindle** (#4) | `enchanting` faces | *Mend*/*Anoint* (#7), *Ward-Chorus* (#8), *Humble-Mending* (#10), *Static-Tag* (#6) | **piece** |
| **Fulcrum-Arc** (#5) | `sorcery` faces | All 15 `sorcery` faces across 8 builds; zero downside | **hub** |
| **Conduit-Lattice** (#6) | Curios, minions, or base `≤ 4` | Adds `+2` heavy charges to #2/#3/#7/#8/#9/#10; nearly eclipsed by *Journeyman's Knot* | **piece** |
| **Monolith-Cradle** (#7) | 1 strong single summon | Only *Mirror-Puppet* (#10, weak DPS); cap-1 breaks swarm faces | **lock** |
| **Resonant-Chime** (#8) | `enchanting` + `ritualism` | Bridges #3, #4, #6, #7, #10 zones, buffs, wards; `-20%` misses base `≤ 4` | **hub** |
| **Crucible-Siphon** (#9) | Damaging `ritualism` | #3 zones, #8 chimes, #10 *Sleet-Screen*; `cast_time -20%` only hits 1 face | **piece** |
| **Journeyman's Knot** (#10) | Nothing (bonus: `self` ward) | Every build; `-10%` costs 0 dmg on base `≤ 9` while adding `+2` heavy charges | **hub** |

### Woods (10)

| Wood (#) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Rime-Ember** (#1) | Fire dmg and/or Ice faces | #7/#9 Fire faces (*Hellfire*, *Soul-Rift*, *Leech*); #8/#10 Ice faces (*Rime-Toll*, *Sleet*) | **hub** |
| **Grave-Yew** (#2) | Dark dmg/area faces | *Pall of Rot*/*Mire Anchor* (#3), *Soul-Rift* (#9) | **piece** |
| **Bog-Heart Alder** (#3) | Poison dmg and/or Dark area | *Spore-Mist* (#6), *Blight-Chime* (#8), *Shade-Hounds* burst (#2) | **piece** |
| **White-Ash** (#4) | Holy dmg + Phys area | *Solar-Lance* (#7), *Humble-Mending* (#10); `phys rad +1` fits only 1 Phys face (*Slam*) | **lock** |
| **Storm-Glass Birch** (#5) | Light dmg + Arcane range | *Static-Tag*/*Flicker-Darts*/*Blink-Switch* (#6), *Bell-Crack* (#8) | **piece** |
| **Copper-Bough** (#6) | Arcane faces + Light lines | `+2` chg on *Mirror-Puppet* (#10, heavy!), *Prism-Pulse* (#5), *Bell-Crack* (#8); *Lance* (#5) | **piece** |
| **Sun-Cedar** (#7) | Holy heal/area + Fire dmg | #4/#8/#10 Holy heals + #1/#9 Fire faces | **hub** |
| **Silver-Willow** (#8) | Holy heal/area + Ice faces | #1/#10 Ice charges + #4/#7/#10 Holy heals | **hub** |
| **Charred-Brimstone** (#9) | Fire dmg + Dark range | Strictly eclipsed on Fire by *Rime-Ember*/*Sun-Cedar* and on Dark by *Grave-Yew* | **dead** |
| **Heart-Oak** (#10) | `zone` and/or `summon` | Sole structural Wood; fits #2, #3, #7, #8, #10 regardless of element | **hub** |

### Faces: Gem + Glyph Pairs (40)

| Face (#) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Cinder Bolt + Bifurcation** (#1) | `+dmg%` or *Scatter-Spire* | *Fulcrum-Arc* + *Rime-Ember* (10 dmg), dual-tag *Splinter*/*Nudge* | **piece** |
| **Frost Shard + Kindling** (#1) | Sorcery or Fire/Ice | *Fulcrum-Arc* (12 + 2 burn), primes *Ember Prism* for #9/hybrids | **piece** |
| **Glacial Burst + Shatter-Rime** (#1) | Sorcery or Ice/Fire | Room-breaker + `chill` primer for *Frost Prism*, *Fulcrum-Arc* | **piece** |
| **Blazing Step + Ember-Mark** (#1) | Nothing | Blink + `burning` + `movement` (*Arc-Coil*) + 7 chg | **hub** |
| **Call Shade-Hounds + Rupture** (#2) | Non-*Monolith* frame | 3×3 Phys bare (9 DPS) on any frame; feeds *Harrow*/*Blessing*/*Cull* | **hub** |
| **Bone Swarm + Shadow-Fangs** (#2) | Non-*Monolith* frame | 2×3 Phys + 2 Dark/s `wither`; secondary swarm + Dark shred kits | **piece** |
| **Dread Bolt + Cull** (#2) | *Scatter*/*Grave-Yew*, or pets | 12–14 Dark on *Scatter*; turns any decoy/*Carrion* into wards | **piece** |
| **Grave-Step + Shadow-Decoy** (#2) | Nothing | Best solo blink: mobility + decoy + *Arc-Coil* + *Mourning Bell*/*Cull* | **hub** |
| **Mire Circle + Fever-Tick** (#3) | Zone/Ritual Frame or Wood | Weak bare (24); strong with *Hourglass*/*Crucible*/*Chime*/*Heart-Oak* | **piece** |
| **Pall of Rot + Blight-Vein** (#3) | Zone/Ritual or Poison/Dark | Dual-tagged (`dark`+`poison`); primes `poisoned` for *Venom-Coil* | **piece** |
| **Venom Needle + Virulence** (#3) | Poison or *Chain*/*Scatter* | Long-range `poisoned` primer; 10 Poison + 2 stacks on *Scatter-Spire* | **piece** |
| **Mire Anchor + Holdfast** (#3) | Nothing | 4–4.9 s AoE root on 3 s cd; holds mobs for #1, #9, zones, *Bog-Lantern* | **hub** |
| **Halo + Endless Vigil** (#4) | Nothing | 4–5 wards (20 s) + thorns; fixes fragile #1/#5/#9 and solo towers | **hub** |
| **Ironblood + Consecrated Edge** (#4) | Melee swings + Holy dmg | `-15% Holy` needs weapon swings; outclassed by *Halo*/*Mending* elsewhere | **lock** |
| **Sanctify Pulse + Aegis-Bloom** (#4) | Nothing | AoE Holy + ally/pet heal + self ward; feeds *Hearth-Seal*/*Aegis* | **piece** |
| **Bulwark Slam + Sunder** (#4) | Nothing | 10 chg Phys AoE pack-breaker + 1.4 knockback peel for *Fulcrum*/*tower* | **piece** |
| **Arc-Surge + Over-Break** (#5) | Lightning or pack-break | 1-cast pack breaker + `-20% Light` shred for *Chain*/*Toll*/*Fracture* | **piece** |
| **Thunder-Lance + Chain-Crack** (#5) | Sorcery or *Chain* | Top workhorse line (10–13); feeds *Arc-Coil* + kill-chain | **piece** |
| **Prism-Pulse + Resonance** (#5) | Frequent breaks | Fast Arcane AoE (`9–10` broken); pairs with any fast breaker | **piece** |
| **Phase-Blink + Rift-Snap** (#5) | Arcane blink | Outclassed by *Blink-Switch* (2 s cd, 8 chg), *Blazing Step*, *Grave-Step* | **dead** |
| **Flicker-Darts + Split-Wire** (#6) | *Scatter* or on-hit curios | 0-cd bus for *Venom-Coil*/*Pebble-Sling*; 6 Arcane/0.5 s on *Scatter* | **piece** |
| **Spore-Mist + Wide-Spray** (#6) | Nothing | Rad 5–6 AoE `poisoned` (1 s cd); #1 primer for *Chain* & *Miasma* | **hub** |
| **Static-Tag + Forked-Tag** (#6) | *Arc-Coil* | `grounded` does nothing and 2 dmg is pitiful outside *Arc-Coil* | **lock** |
| **Blink-Switch + Static-Wake** (#6) | Mobility or *Arc-Coil* | Shortest blink cd (2 s, 8–12 chg) + Light tap; great *Arc-Coil* driver | **piece** |
| **Forge Cinder-Titan + Eternal Kiln** (#7) | Nothing | 80–119 HP, 8–10 Fire/s solo tank on any frame; broken on *Rookery* | **hub** |
| **Shepherd's Mend + Golden Shell** (#7) | Summons or co-op allies | 2.5 s cd heal + ward + `+20%` elem res; feeds *Hearth-Seal* & *Chorus-Ring* | **hub** |
| **Flame-Anoint + Solar-Cleave** (#7) | Active summons | `+25% hit_pre` boosts 8-minion swarms (+33–50%!) as well as Titan | **piece** |
| **Solar-Lance + Rally** (#7) | Nothing (bonus: summons) | Solid 6 Holy workhorse (12 + 8 HP heal on *Scatter*); feeds *Hearth-Seal* | **piece** |
| **Rime-Toll + Deep-Toll** (#8) | Nothing | Rad 4–6 `-25% Phys & Ice` + `chill`; boosts #1, #2, #4, #10, *Toll*/*Miasma* | **hub** |
| **Blight-Chime + Souring** (#8) | Nothing | 4-element shred zone (`Fire/Light/Poison/Dark`); boosts #1, #3, #5, #6, #7, #9 | **hub** |
| **Ward-Chorus + Battle-Hymn** (#8) | Allies or summons | 2 wards + heal + `+15% hit_pre` rad 5–7; great co-op & swarm buff | **piece** |
| **Bell-Crack + Expose** (#8) | Arcane or Holy dmg | Sole Arcane/Holy `-25%` shred + rad 4–5 fast workhorse | **piece** |
| **Hellfire Pillar + Ash-Tithe** (#9) | Another heavy face or Fire | 15–21 Fire room nuke + cross-slot heavy charge battery on kills | **piece** |
| **Soul-Rift + Harvest** (#9) | Fire/Dark or *Arc-Coil* | 13–18 Dark line; dual-tagged (`dark`+`fire`), feeds *Arc-Coil*, heals on kill | **piece** |
| **Blood-Pact + Sanguine-Tap** (#9) | Heavy face + healing | Stretches any heavy bar (#2,#3,#4,#7,#8,#9) + `+20% hit_pre` burst | **piece** |
| **Cinder-Leech + Ember-Drink** (#9) | Nothing | Best solo sustain + `burning` workhorse; doubles to 10 dmg + 4 HP on *Scatter* | **hub** |
| **Gravel-Spray + Flurry** (#10) | Close range | 9–12 Phys workhorse + 3-ward stripper; loves *Scatter*/*Fulcrum*/*Rime-Toll* | **piece** |
| **Sleet-Screen + Hail-Sting** (#10) | Nothing | Sole workhorse zone + `chill` + 1.5 s root; fits #3, #7, #8, #9, towers | **hub** |
| **Mirror-Puppet + Ward-Shell** (#10) | Nothing | 30–38 HP taunter + 2 wards + Arcane; aggro anchor for fragile casters | **hub** |
| **Humble-Mending + Clear-Mind** (#10) | Nothing | Sole debuff cleanse in bin + heal + ward + 4 Holy AoE | **hub** |

### Enchantments (10)

| Enchantment (#) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Thermal Rupture** (#1) | Any staff | Top raw single-target break (8) + strips 2 wards; loves Fire/Ice shred | **hub** |
| **Carrion Call** (#2) | Any staff | Brokenly universal: 1 AoE break spawns 6 full hounds on non-summoners | **hub** |
| **Festering Ground** (#3) | Poison builds | Extends `poisoned` 4 s for *Venom-Coil*/*Virulence*; weak vs Undead/Constructs | **piece** |
| **Martyr's Verdict** (#4) | Any staff | 6 Holy + 2 HP heal; turns pack-breakers into +12 HP heals + offsets *Blood-Pact* | **hub** |
| **Shatter-Nova** (#5) | Any staff | 6 Light + 2 Arc jump; top linear crowd-clear break, loves Light shred | **hub** |
| **Circuit-Dump** (#6) | Worn *Chain* Results | Literally does 0 without *Jolt-Pin*/*Grounding-Pin* | **lock** |
| **Crown of Embers** (#7) | Active summons | AoE 10 HP heal + 1 ward + `+50%` hit on *Titan*, *Hounds*, or *Puppet* | **piece** |
| **Final Peal** (#8) | Shreds or allies | Locks all active shreds 5 s + 1 ward/allies (6 wards on pack break!) | **hub** |
| **Fuel the Pyre** (#9) | Any `heavy` face | 10/40 faces are heavy; 5 Fire + 1 heavy chg/12 s fits #2,#3,#4,#7,#8,#9,#10 | **hub** |
| **Pin-Prick Flurry** (#10) | Any staff | `2 Holy + 2 Arc = 4`; strictly outclassed by *Thermal Rupture* (`4+4 = 8`, also 2 hits) | **dead** |

### Curios: Sources (20) and Results (20)

| Source (Effect, #) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Ember Prism** (*Splinter*, #1) | Fire hit + `burning` | #9 (*Leech*/*Hellfire*) + hybrids with *Frost Shard*/*Blazing Step* | **piece** |
| **Frost Prism** (*Splinter*, #1) | Ice hit + `chill` | #8 (*Rime-Toll*), #10 (*Sleet-Screen*), *Thorn-Pin* chill bridge! | **piece** |
| **Pack-Tooth** (*Harrow*, #2) | Any summon | All 5 summon/decoy faces (#2,#7,#10) + *Carrion Call* | **hub** |
| **Mourning Bell** (*Harrow*, #2) | Dying/expiring summons | Too slow on *Titan* (30 s)/*Puppet* (20 s); mainly swarm/#2 + *Grave-Step* | **lock** |
| **Toad-Stone** (*Miasma*, #3) | Non-periodic fresh `poisoned` | Only 2 faces (#3/#6); `fresh` starves it on bosses; ignores zone poison | **lock** |
| **Bog-Lantern** (*Miasma*, #3) | Paid `ritualism` cast | All 9 `ritualism` faces across #3, #6, #8, #9, #10 | **hub** |
| **Thorn-Brooch** (*Retaliate*, #4) | Taking enemy damage | Any frontline, shotgun, melee, or solo-tower build | **hub** |
| **Bell-Buckler** (*Retaliate*, #4) | Breaking enemies | Literally every build (weapons included) | **hub** |
| **Crack-Bell** (*Fracture*, #5) | Breaking enemies | Literally every build (fast 1.5 s cd) | **hub** |
| **Spark-Lens** (*Fracture*, #5) | Paid hit vs broken | Literally every casting build | **hub** |
| **Venom-Coil** (*Chain*, #6) | Paid hit vs `poisoned` | Fastest cd in bin (1.0 s); any staff splashing 1 of 3 poison faces | **hub** |
| **Arc-Coil** (*Chain*, #6) | Paid `line` or `movement` | All 4 blinks + 3 lines (7 faces across 6 builds); unconditional 1.5 s cd | **hub** |
| **Hearth-Seal** (*Blessing*, #7) | Summon healed | Any summon + *Mend*/*Sanctify*/*Rally*/*Ward-Chorus*/*Mender's Knot* | **piece** |
| **Anvil-Charm** (*Blessing*, #7) | Summon `ward_lost` | Only vs enemy casters + warded summons; dead in melee rooms | **lock** |
| **Resonance-Clapper** (*Toll*, #8) | Fresh shred applied | 5 shred faces (#4,#5,#8) + 3 shred curios; slow on 1-shred bosses | **piece** |
| **Chorus-Ring** (*Toll*, #8) | Ally `warded` | #7 (*Mend*), #8 (*Chorus*), #4/#10 (if self counts), co-op/summoners | **piece** |
| **Cinder-Chalice** (*Tribute*, #9) | Paid kill (cd 5 s) | Dead on lone bosses; 5 s cd weak even in waves | **lock** |
| **Crack-Chalice** (*Tribute*, #9) | Break (cd 6 s) | Strictly worse than *Crack-Bell* (1.5 s) and *Bell-Buckler* (2.0 s) | **dead** |
| **Pebble-Sling** (*Nudge*, #10) | Alternating elements | 9 of 10 builds; unconditional 1.5 s cd | **hub** |
| **Ward-Thread** (*Nudge*, #10) | `ward_lost` (self/pet) | All 7 ward faces (#2,#4,#7,#8,#10), but dead vs melee-only foes | **piece** |

| Result (Effect, #) | Needs | Works beyond home build | Verdict |
|---|---|---|---|
| **Razor Facet** (*Splinter*, #1) | *Splinter* Source | `2 Ice`; weak alone (1 DPS), dangerous beside *Sear Facet* | **piece** |
| **Sear Facet** (*Splinter*, #1) | *Splinter* Source | `2 Fire`; duplicates *Razor Facet*, violates 1-damage-Result rule | **piece** |
| **Wither-Thread** (*Harrow*, #2) | *Harrow* Source | `2 Dark`/2 s (1 DPS); only worth wearing with Dark shred | **lock** |
| **Dread-Pin** (*Harrow*, #2) | *Harrow* + Dark dmg | `-15% Dark` only; weak vs *Bile-Drop* (`-20%` two) / *Hollow-Note* (`-35%`) | **lock** |
| **Rot-Salt** (*Miasma*, #3) | *Miasma* Source | `3 Poison` rad 3; great Ritualist AoE, stalled by Undead/Constructs | **piece** |
| **Bile-Drop** (*Miasma*, #3) | *Miasma* + Poison/Dark | `-20% Poison & Dark` rad 3; supercharges #9 *Soul-Rift* & #2/#3/#8 | **piece** |
| **Sun-Spike** (*Retaliate*, #4) | *Retaliate* Source | `3 Holy` rad 3; universal AoE damage on hurt or break | **hub** |
| **Dawn-Guard** (*Retaliate*, #4) | *Retaliate* Source | `+15%` Phys/Holy res 3 s; universal frontline/tower defence | **piece** |
| **Echo-Volt** (*Fracture*, #5) | *Fracture* Source | `3 Light` single target; universal break-window booster | **hub** |
| **Static-Arc** (*Fracture*, #5) | *Fracture* Source | `2 Arc` to 1 other foe; 0 dmg on bosses, breaks 1-damage-Result rule | **dead** |
| **Jolt-Pin** (*Chain*, #6) | *Chain* Source | `5 Light` × 3 targets; strongest damage Result in bin | **hub** |
| **Grounding-Pin** (*Chain*, #6) | *Chain* Source | `+1 jump` + `-20% Light`; fuels *Jolt-Pin*, #5, and *Shatter-Nova* | **hub** |
| **Radiant-Fist** (*Blessing*, #7) | *Blessing* Source | `4 Holy` rad 2.5 around summon; great on #2 swarms & #10 Puppet | **piece** |
| **Sun-Stride** (*Blessing*, #7) | *Blessing* Source | `+15%` speed + `2 HP` regen; loops with *Hearth-Seal*! | **piece** |
| **Hollow-Note** (*Toll*, #8) | *Toll* + any shred | Upgrades ANY active shred to `-35%`; huge for #3,#4,#5,#6,#8 | **hub** |
| **Bell-Echo** (*Toll*, #8) | *Toll* Source | `3 Holy` + `2 HP` ally heal; solid support/summoner payoff | **piece** |
| **Mana-Wick** (*Tribute*, #9) | *Tribute* Source | `+1 workhorse chg` + `-0.5 s` cd; starved by 5–6 s *Tribute* cds | **lock** |
| **Pyre-Oil** (*Tribute*, #9) | *Tribute* Source | `4 Fire` rad 2 on 5–6 s cd = 0.67 DPS on bosses; strictly outclassed | **dead** |
| **Thorn-Pin** (*Nudge*, #10) | *Nudge* Source | `3 Phys` + `chill` 2 s; universal chip + feeds *Frost Prism*! | **hub** |
| **Mender's Knot** (*Nudge*, #10) | *Nudge* Source | `2 HP` heal self/pet; universal sustain + pays *Blood-Pact* + feeds *Hearth-Seal* | **hub** |

*(6-slot extras note: most are modest crowd/utility tweaks, except *Soothing-Chime* and *Chill-Tag* create input-echo loops, and *Ember-Cup* [self-hurt → Tribute] is locked solely to *Blood-Pact*.)*

---

## 2. How They Recombine

### 2A. All 100 Frame × Wood Pairs

Codes: **S** Strong (47), **F** Fine (19), **P** Pointless (24), **!** Dangerous (10).

| Frame \ Wood | W1 Rime | W2 Yew | W3 Bog | W4 Ash | W5 Birch | W6 Copp | W7 Cedar | W8 Wil | W9 Brim | W10 Oak |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| **F1 Scatter** | **!** | **!** | **!** | **!** | P | F | **!** | F | F | S |
| **F2 Rookery** | P | S | F | P | P | S | S | S | P | **!** |
| **F3 Hourglass** | S | S | S | P | P | P | S | S | F | S |
| **F4 Aegis** | F | P | P | S | F | F | S | S | P | S |
| **F5 Fulcrum** | **!** | S | F | S | S | S | S | S | F | F |
| **F6 Conduit** | F | F | S | P | F | S | S | S | P | **!** |
| **F7 Monolith** | P | P | P | P | P | F | S | S | P | S |
| **F8 Chime** | S | S | S | F | P | F | S | S | P | S |
| **F9 Crucible** | S | S | S | P | P | P | S | S | F | S |
| **F10 Knot** | **!** | S | S | S | S | S | S | S | F | **!** |

**The 10 Dangerous (`!`) Pairs:**
1. **F1 Scatter-Spire × W1 Rime-Ember:** Home pair of Build 1 (already 27.8 DPS) AND turns *Cinder-Leech* into `6×2 = 12 Fire + 4 HP heal + 2 burning`.
2. **F1 × W2 Grave-Yew:** `+20%` cancels `-15%` → *Dread Bolt* hits `7×2 = 14 Dark`, while other base `≤ 6` projectiles dodge `-15%` completely via `UP` rounding.
3. **F1 × W3 Bog-Heart Alder:** *Venom Needle* hits `5×2 = 10 Poison + 2 poisoned stacks`, paired with zero-loss twin *Solar-Lance*/*Cinder-Leech*/*Dread Bolt*.
4. **F1 × W4 White-Ash:** *Solar-Lance* hits `6×2 = 12 Holy + 8 HP summon heal` while *Cinder-Leech*/*Gravel-Spray*/*Dread Bolt* take 0 damage loss (NB6 hits 27.0 DPS + 36 HP healed/10 s!).
5. **F1 × W7 Sun-Cedar:** Cancels `-15%` on *Cinder-Leech*/*Frost Shard* AND boosts *Solar-Lance + Rally* to `10 HP` summon heal per cast.
6. **F2 Rookery × W10 Heart-Oak:** `+25% minion HP` erases *Rookery*'s `-4 HP` downside and spawns **two 91 HP, 7 Fire/s Cinder-Titans for 37.5 s** per cast (39.9 DPS; Section 5, Break #3).
7. **F5 Fulcrum-Arc × W1 Rime-Ember:** `+35%` double-dips across *Cinder Bolt* (10), *Frost Shard* (12 + 2 burn), and *Glacial Burst* (12 in rad 5), plus 18 Dark *Soul-Rift*, at full range with zero downside.
8. **F6 Conduit-Lattice × W10 Heart-Oak:** Grants `+2` heavy charges to *Titan* (3→5), *Hounds* (4→6), and *Mire Circle* (4→6) while `-20%` deals 0 loss to minions and base `≤ 4` zones.
9. **F10 Journeyman's Knot × W1 Rime-Ember:** `-10%` deals 0 loss on bases `≤ 9`, handing out `+2` heavy charges on every slot, `+4` Ice charges, `+10%` Fire, and `+1` self ward for free.
10. **F10 × W10 Heart-Oak:** Same zero-loss `+2` heavy charges across all 4 slots + `+25%` summon HP + `+20%` zone duration + `+1` self ward—strictly dominates most endurance frames.

*Pattern in the 24 Pointless (`P`) pairs:* **12** come from zero Lightning/Arcane/Holy/Physical faces in Ritualism (F3/F9 × W4/W5/W6) and zero Dark/Poison faces in Enchanting (F4 × W2/W3/W9); **6** come from *Monolith-Cradle* (F7) being locked to a single summon.

### 2B. The Ten Named Effects Against Each Other

- **Widely met Sources (cross 4–10 builds):** *Crack-Bell*, *Spark-Lens* (*Fracture*); *Thorn-Brooch*, *Bell-Buckler* (*Retaliate*); *Pebble-Sling* (*Nudge*, 9/10 builds); *Bog-Lantern* (*Miasma*, 9 Ritualism faces across 5 builds); *Arc-Coil* (*Chain*, 7 line/blink faces across 6 builds); *Pack-Tooth* (*Harrow*, 6 summon/decoy faces + *Carrion Call*); *Resonance-Clapper* (*Toll*, 5 shred faces + 3 shred curios).
- **Results that best serve other builds:** *Jolt-Pin* & *Grounding-Pin* (*Chain*) elevate #5, #3, and line/blink hybrids; *Hollow-Note* (*Toll*) turns any single-shred build (#3, #4, #5, #6) into `-35%`; *Mender's Knot* (*Nudge*) pays *Blood-Pact*'s HP tax (#9) and heals summons (#2, #7); *Thorn-Pin* (*Nudge*) supplies `chill` without Ice; *Bile-Drop* (*Miasma*) shreds Dark for #9 *Soul-Rift* off *Hellfire*/*Blood-Pact* casts.
- **Where two Named Effects feed each other (4-slot 2+2 bridges):**
  1. ***Nudge → Splinter* (always works):** *Pebble-Sling* → *Thorn-Pin* applies `chill` (2 s), enabling *Frost Prism* (`paid Ice hit vs chilled`) with zero Ice setup spell (`Frost Prism` reads target state, not who applied it).
  2. ***Nudge → Blessing* (depends on `include_free`):** *Pebble-Sling* → *Mender's Knot* heals a damaged summon every 1.5 s, feeding *Hearth-Seal* → *Radiant-Fist* (`4 Holy` AoE) without a healing spell—unless `include_free: false` blocks free-curio heals.
  3. ***Miasma / Chain / Harrow → Toll* (depends on `include_free`):** *Bile-Drop*, *Grounding-Pin*, or *Dread-Pin* applies a fresh shred, feeding *Resonance-Clapper* → *Hollow-Note* (`-35%`). Even if blocked by `include_free: false`, any paid shred face (*Arc-Surge*, *Rime-Toll*, *Blight-Chime*, *Bell-Crack*) triggers it cleanly.
  4. **Parallel 2+2 (two damage clocks in 4 slots):** Because each Named Effect has 1 damage Result, splitting 4 slots across *two* fast Named Effects (e.g., *Venom-Coil + Jolt-Pin* [1.0 s] + *Pebble-Sling + Thorn-Pin* [1.5 s]) buys **two damage Results** (`~70 dmg/10 s`)—and at 6 slots, **three** (Break #9).

### 2C. The Ten Enchantments Against the Fastest Breakers

Fastest crowd breakers (1 cast breaks all 6 × 20 HP mobs, meter 5): *Arc-Surge*, *Hellfire Pillar*, *Glacial Burst*, *Bulwark Slam*, *Prism-Pulse*, *Bell-Crack*, *Sanctify Pulse*. Fastest 1v1 breakers (0.5–1.5 s on 120 HP, meter 30): shred + *Thunder-Lance*/*Hellfire*/*Soul-Rift*, or *Scatter-Spire* double-bolts.

- **Dangerous on fast breakers:** ***Carrion Call*** spawns **6 full Shade-Hounds** in 1 cast on a Sorcerer (Break #2). ***Final Peal*** (if self counts as ally) grants **6 instant wards** on 1 pack break (Break #6). ***Martyr's Verdict*** heals **12 HP (6 hearts)** per pack break. ***Crown of Embers*** heals/wards all minions **6×** in one pack break (no cooldown!).
- **Well-behaved:** *Thermal Rupture* (`8`), *Shatter-Nova* (`6+2`, linear $O(N)$), and *Fuel the Pyre* (held tight by its 12 s player cooldown).
- **Underperformers:** *Circuit-Dump* (0 without Chain Results), *Festering Ground* (Poison-only), *Pin-Prick Flurry* (strictly half of *Thermal Rupture*).

### 2D. Cross-Build Face Pairs Neither Original Build Had

1. ***Mire Anchor* (#3) + *Hellfire Pillar* (#9):** Root a pack for 4 s so *Hellfire*'s 0.6 s channel never whiffs, then refund another heavy slot via *Ash-Tithe*.
2. ***Rime-Toll* (#8) + *Gravel-Spray* (#10) or *Shade-Hounds* (#2):** First Physical shred (`-25%` / `-50%` broken) for high-hit Physical kits, plus `chill` for *Frost Prism*.
3. ***Blight-Chime* (#8) + *Thunder-Lance* (#5) / *Frost Shard* (#1) / *Cinder-Titan* (#7):** Gives Fire and Lightning builds a `-25%` (`-35%` with *Hollow-Note*) zone shred that doubles break-meter fill.
4. ***Spore-Mist* (#6) + *Thunder-Lance* (#5) / *Pall of Rot* (#3):** Unlocks 1.0 s *Venom-Coil* Chains on real Sorcery/Ritualism spells instead of 2-damage Wiretap pokes.
5. ***Flame-Anoint* (#7) + *Shade-Hounds* (#2):** `+25% hit_pre` on an 8-body swarm boosts DPS by +33% to +50% in one click (`ceil(2×1.25)=3`, `ceil(3×1.25)=4`).
6. ***Shepherd's Mend* (#7) + *Shade-Hounds* (#2):** Turns disposable 12–16 HP hounds into healed, warded, `+20%`-resist packs that feed *Hearth-Seal*.
7. ***Halo of Retribution* (#4) + *Cinder-Leech* (#9):** Solves point-blank fragility on *Scatter-Spire*—4 wards + thorns + 4 HP/cast leech.
8. ***Bell-Crack* (#8) + *Mirror-Puppet* (#10) / *Solar-Lance* (#7):** Sole Arcane & Holy `-25%` shred turns defensive puppets and Holy bolts into real damage.
9. ***Sleet-Screen* (#10) + *Mire Circle* (#3):** Gives zone ritualists a **workhorse** Ice zone that roots foes inside *Mire Circle* and breaks Poison-immune Undead/Constructs.
10. ***Blood-Pact* (#9) + *Humble-Mending* (#10):** Cleanse + 5 HP heal + ward pays *Blood-Pact*'s 6 HP tax cleanly without relying on hitting a bolt.

*(Existing gems & glyphs worth adding as new designs are kept apart in Section 6B—none are used in Section 3.)*

---

## 3. Nine New Builds

*Every build below uses **≥ 2 parts from each of ≥ 3 old builds**, changes no number, and obeys the six engine guards (one `UP` rounding pass per hit, `-40%` shred cap, `once_per_cast` + source cooldowns, `minion_hit` blocked by default, `min_pulse = 10`, `recovery = 10`). Across the nine builds: 9/10 Frames, 8/10 Woods, 30/40 Faces, 7/10 Enchantments, 25/40 Curios (9/10 Named Effects).*

---

### New Build 1: The Plague-Wire Gunner
*Provenance: #5 (3), #6 (4), #8 (2), #10 (2) — 11 parts.*

- **Fantasy:** A mid-range skirmisher who blankets a room in corrosive mist and alternates lightning lines with arcane bursts to drive two overlapping curio clocks.
- **Loadout:** *Fulcrum-Arc* (#5) · *Copper-Bough* (#6) · *Spore-Mist + Wide-Spray* (#6: `2 Poison`, rad 5, `poisoned`, 12 chg, 1 s cd) · *Thunder-Lance + Chain-Crack* (#5: `12 Light`, range 30, 6 chg, 2 s cd) · *Bell-Crack + Expose* (#8: `6 Arcane`, rad 5, 12 chg, 1.5 s cd, `-25% Arc/Holy`) · *Blight-Chime + Souring* (#8: `2 Poison/s`, 6 s, rad 3, 5 heavy chg, 4 s cd, `-25% Fire/Light, -15% Poison/Dark`) · *Shatter-Nova* (#5) · Curios: *Venom-Coil* + *Jolt-Pin* (#6: Chain `5 Light`) + *Pebble-Sling* + *Thorn-Pin* (#10: Nudge `3 Phys` + chill).
- **How it plays:** Drop *Blight-Chime* (t=0) and *Spore-Mist* (t=0.5), then alternate *Thunder-Lance* (Lightning) and *Bell-Crack* (Arcane), refreshing *Spore-Mist* every 2–3 s. Every cast feeds *Venom-Coil* (1.0 s cd) and alternates elements for *Pebble-Sling* (1.5 s cd), while `-25% Light` (`-50%` broken) boosts *Lance*, *Jolt-Pin*, and *Shatter-Nova*.
- **Numbers (neutral targets):**
  - *One target (10 s, breaks at t=1.0 s, window 1.0–6.0 s):* 5 *Thunder-Lances* (`15+18+18+15+15 = 81`) + 5 *Bell-Cracks* (`6+9+9+8+8 = 40`) + 4 *Spore-Mists* (`2+3+3+3 = 11`) + 9 *Blight-Chime* pulses (`2+8×3 = 26`) + 9 *Poisoned* ticks (`9×2 = 18`) + *Shatter-Nova* (`9`) + 8 *Venom-Coil* Chains (`5×8 + 3×7 = 61`) + 6 *Pebble-Sling* Nudges (`6×3 = 18`) = **264 dmg (26.4 DPS; TTK 4.5 s)**.
  - *Crowd (6 × 20 HP):* t=0 *Spore-Mist* (2 all) → t=0.5 *Bell-Crack* (6 all, breaks 6 → 6×8 *Shatter-Nova* + 3×5 *Chain* + 3 *Nudge*; peak 1-cast **102**) → t=1.0 *Thunder-Lance* + kill-recast clears survivors → **1.0 s, 3 casts**.
  - *Endurance:* 5 *Blight-Chimes* + 6 *Lances* + 12 *Bells* + 12 *Spores* → **~22.0 s (~530 dmg)**.
- **Wins / Fails:** Wins in mixed packs and mid-range boss fights; fails in Poison-immune rooms (shuts off *Venom-Coil* until broken) and sustained gauntlets once 6 *Thunder-Lances* empty.

---

### New Build 2: The Blood-Oath Sentinel
*Provenance: #9 (3), #4 (4), #10 (3), #7 (1) — 11 parts.*

- **Fantasy:** A spell-armoured blood knight who pays three hearts in melee to supercharge a channelled fire pillar, healing the wound back with wards, cleansing bursts, and break-verdicts.
- **Loadout:** *Crucible-Siphon* (#9) · *Sun-Cedar* (#7) · *Hellfire Pillar + Ash-Tithe* (#9: `20 Fire`, rad 3, 0.6 s cast, 4 heavy chg, 3 s cd) · *Blood-Pact + Sanguine-Tap* (#9: `-6 HP`, +1 heavy chg, `+20% hit_pre`, 3 chg, 5 s cd) · *Halo of Retribution + Endless Vigil* (#4: 4 wards, 20 s, `4 Holy` thorns cd 1.5 s, 4 heavy chg) · *Humble-Mending + Clear-Mind* (#10: `5 HP` heal, 1 ward, cleanse, `4 Holy` rad 4, 6 chg, 4 s cd) · *Martyr's Verdict* (#4: `6 Holy` + `2 HP`) · Curios: *Thorn-Brooch* + *Sun-Spike* (#4: `3 Holy` rad 3) + *Pebble-Sling* + *Mender's Knot* (#10: `2 HP` heal).
- **How it plays:** Pre-cast *Halo*, open with *Blood-Pact* → *Hellfire Pillar* (`24 Fire`), then weave iron-sword swings between *Humble-Mending* and *Hellfire* cooldowns. Element alternation triggers *Mender's Knot* (+10 HP/10 s), netting +10 HP even after two *Blood-Pacts* (-12 HP).
- **Numbers (1 mob melee hit / 1.5 s):**
  - *One target (10 s, breaks t=2.0 s via sword; Verdict fires on t=2.5 s Mending):* 3 *Hellfire Pillars* (`24+20+24 = 68`) + 2 *Humble-Mendings* (`8`) + *Martyr's Verdict* (`6`) + 6 *Halo* thorns (`24`) + 4 *Thorn-Brooch* Spikes (`12`) + 6 iron-sword swings (`36`) = **154 dmg (15.4 DPS; TTK 7.5 s)** (+22 HP healed vs 12 HP paid).
  - *Crowd (6 × 20 HP):* 1 *Hellfire Pillar* (`20` kills all 6 if melee-clustered, or *Blood-Pact* → *Hellfire* `24`; peak 1-cast **144**, +12 HP from 6 *Verdicts*, *Ash-Tithe* refunds a heavy slot) → **0.6–1.1 s, 1–2 casts**.
  - *Endurance:* 4 *Hellfires* + 3 *Blood-Pacts* + 4 *Halos* (80 s) + 6 *Mendings* → **~45 s (~680 dmg)** on spells, **infinite** melee.
- **Wins / Fails:** Wins in crowded melee dungeons and solo towers (cleanse, wards, massive heal); fails against ranged kiting rooms and Fire-healing Elementals.

---

### New Build 3: The Rime-Sovereign
*Provenance: #3 (4), #1 (3), #8 (3), #10 (1) — 11 parts.*

- **Fantasy:** A winter ritualist who freezes an entire hall inside massive overlapping sleet and blight rings, stripping Ice resistance to −35% while pulsing zones grind foes down.
- **Loadout:** *Hourglass-Loom* (#3) · *Rime-Ember Heartwood* (#1) · *Sleet-Screen + Hail-Sting* (#10: `3 Ice`/0.8 s, 11 pulses in 8.8 s, rad 5, chill + 1.5 s root, 8 workhorse chg, 3 s cd) · *Mire Circle + Fever-Tick* (#3: `3 Poison`/0.75 s, 11 pulses in 8.4 s, rad 3.5, 4 heavy chg, 3 s cd) · *Rime-Toll + Deep-Toll* (#8: `3 Ice`, rad 6, `-25% Phys/Ice` 9.8 s + chill, 10 chg, 3 s cd) · *Glacial Burst + Shatter-Rime* (#1: `5 Ice + 5 Fire`, rad 4, chill, 7 chg, 3 s cd) · *Thermal Rupture* (#1: `4 Fire + 4 Ice`) · Curios: *Bog-Lantern* + *Rot-Salt* (#3: `3 Poison` rad 3) + *Resonance-Clapper* + *Hollow-Note* (#8: upgrades shred to `-35%`).
- **How it plays:** Open with *Rime-Toll* (`-35% Ice` via *Hollow-Note* + *Bog-Lantern*), drop *Sleet-Screen* (1.5 s root) + *Mire Circle*, then blast *Glacial Burst* on cooldown. Workhorse *Sleet-Screen* keeps damage flowing long after heavy *Mire Circles* run dry.
- **Numbers:**
  - *One target (10 s, breaks t=1.5 s on Glacial Burst's Ice hit, window 1.5–6.5 s):* 4 *Rime-Tolls* (`3+6+6+5 = 20`) + 11 *Sleet-Screen* pulses (`5 + 6×6 + 4×5 = 61`) + 11 *Mire Circle* pulses (`33`) + 3 *Glacial Bursts* (`[7+5]+[9+5]+[7+5] = 38`) + *Thermal Rupture* (`4+7 = 11`) + 4 *Bog-Lantern* Miasmas (`12`) = **175 dmg (17.5 DPS; TTK 6.3 s)**.
  - *Crowd (6 × 20 HP):* t=0 *Glacial Burst* (10 all, breaks 6 → 6×8 *Thermal Rupture* = 18 each; peak 1-cast **108**) → t=0.5 *Rime-Toll* (3 all) → **0.5 s, 2 casts**.
  - *Endurance:* 8 workhorse *Sleet-Screens* + 4 *Mire Circles* + 10 *Rime-Tolls* + 7 *Bursts* → **~65 s (~920 dmg)**.
- **Wins / Fails:** Wins against crowds and Undead/Constructs (unlike Build 3, Ice+Fire break them easily); fails against flying/teleporting bosses that leave ground circles immediately.

---

### New Build 4: The Graveyard Choir
*Provenance: #2 (3), #4 (2), #7 (4), #8 (2) — 11 parts.*

- **Fantasy:** A necromantic medic who fields eight full-strength hounds and bone mites—wrapping the pack in double spell-wards and radiant bursts instead of sacrificing them.
- **Loadout:** *Aegis-Spindle* (#4: `enchanting: dur +25%, ward +1, dmg +10%`; global `chg -1`) · *Grave-Yew* (#2) · *Call Shade-Hounds + Rupture* (#2: 3 hounds, `3 Phys`, 16 HP, 20 s, 3 heavy chg, `6 Dark` rad-3 death burst) · *Bone Swarm + Shadow-Fangs* (#2: 2 mites, `3 Phys`, 12 HP, 15 s, 3 heavy chg, `wither` 2 Dark/s) · *Shepherd's Mend + Golden Shell* (#7: heal `8 HP`, 2 wards, `+20%` elem res 6.25 s, rad 5, 9 chg, 2.5 s cd) · *Sanctify Pulse + Aegis-Bloom* (#4: `6 Holy`, heal `3`, 2 self wards, rad 4, 4 chg, 5 s cd) · *Crown of Embers* (#7) · Curios: *Hearth-Seal* + *Radiant-Fist* (#7: `4 Holy` rad 2.5) + *Chorus-Ring* + *Bell-Echo* (#8: `3 Holy` + `2 HP` heal).
- **How it plays:** Three casts fill the 8-minion cap at **full 3 Phys** (no *Rookery* damage tax!). Cast *Shepherd's Mend* and *Sanctify* on cooldown to heal damaged minions (firing *Radiant-Fist*) and ward them (firing *Bell-Echo*), while *Crown of Embers* restores the pack on every break.
- **Numbers (assuming minions take chip damage so Mend heals them):**
  - *One target (10 s, breaks t=2.0 s):* Minions (`5×3 = 15` at t=1 + `8×24 = 192` at t=2–9 + `2` *Crown* = `209`) + 8 *Wither* ticks (`16`) + 2 *Sanctify Pulses* (`12`) + 4 *Hearth-Seal* Fists (`16`) + 3 *Chorus-Ring* Echoes (`9`) = **262 dmg (26.2 DPS; TTK 5.0 s)**.
  - *Crowd (6 × 20 HP):* 8 minions + *Sanctify* (`6` breaks all 6) + *Radiant-Fist* (`4`) + *Bell-Echo* (`3`) → **2.5 s, 4 casts** (peak 1-cast **60**).
  - *Endurance:* 3 *Hounds* + 3 *Swarms* → **~65 s (~1,450 dmg)** if minions survive.
- **Wins / Fails:** Wins in caster-heavy rooms (2 wards every 2.5 s laugh off enemy spells) and long fights; fails against high-armour Physical-99% Constructs and exposes a real leak (full 3-Phys hounds out-DPS *Rookery*'s own swarm!).

---

### New Build 5: The Ash-Rift Arcanist
*Provenance: #6 (3), #2 (3), #9 (2), #5 (3) — 11 parts.*

- **Fantasy:** A long-range decoy-sniper who kites 25+ blocks out, piercing packs with heavy dark rifts and spacing blinks exactly 1.5 seconds apart to keep Chain lightning crackling.
- **Loadout:** *Conduit-Lattice* (#6: global `chg +2, range +20%, dmg -20%`) · *Grave-Yew* (#2: cancels `-20%` on Dark) · *Soul-Rift + Harvest* (#9: `13 Dark`, range 29, 5 heavy chg, 2.5 s cd, +2 HP/kill) · *Dread Bolt + Cull* (#2: `6 Dark`, 14 chg, 1.0 s cd) · *Prism-Pulse + Resonance* (#5: `5 Arcane`, `8` broken, rad 3, 10 chg, 1.5 s cd) · *Grave-Step + Shadow-Decoy* (#2: blink 14, 12 HP `3 Phys` decoy 8 s, 7 chg, 3 s cd) · *Fuel the Pyre* (#9: `5 Fire` + 1 heavy chg/12 s) · Curios: *Arc-Coil* + *Jolt-Pin* (#6: `5 Light` × 3) + *Crack-Bell* + *Echo-Volt* (#5: `3 Light`).
- **How it plays:** Space *Soul-Rift* (`line`) and *Grave-Step* (`movement`) cleanly 1.5 s apart (t=0, 1.5, 3.0, 4.5, 6.0, 8.5) so every cast fires *Arc-Coil* while two decoys hold aggro; weave *Dread Bolt* unbroken and *Prism-Pulse* (`8`) during breaks, refilling *Soul-Rift* via *Fuel the Pyre*.
- **Numbers:**
  - *One target (10 s, breaks t=2.0 s, window 2.0–7.0 s):* 4 *Soul-Rifts* (`52`) + 7 *Dread Bolts* (`42`) + 3 *Prism-Pulses* (`8+8+5 = 21`) + Decoys (`8×3 + 5×3 = 39`) + 6 *Arc-Coil* Chains (`30`) + *Fuel the Pyre* (`5`) + *Crack-Bell* Fracture (`3`) = **192 dmg (19.2 DPS; TTK 6.0 s)**.
  - *Crowd (6 × 20 HP):* *Soul-Rift* pierces 3 (`3×13 + 3×5 Pyre + 3×5 Chain + 3 Fracture = 72` peak 1-cast) + 2 *Prism-Pulses* + *Grave-Step* Chain → **2.5 s, 4 casts**.
  - *Endurance:* 5 *Soul-Rifts* (+2 *Pyre*) + 14 *Dread Bolts* + 10 *Prisms* + 7 *Grave-Steps* → **~25.0 s (~460 dmg)**.
- **Wins / Fails:** Wins in open arenas and dangerous melee-boss towers (decoys + 29-block range); fails in Dark-resistant Undead rooms (`Dark 75%`) and tight corridors that block line-of-sight kiting.

---

### New Build 6: The Ember-Lance Skirmisher
*Provenance: #1 (3), #4 (5), #9 (2), #7 (1) — 11 parts.*

- **Fantasy:** A point-blank battle-gunner wrapped in holy wards who blasts twin bolts of fire and light—draining health off every shot while shrugging off return blows.
- **Loadout:** *Scatter-Spire* (#1: `sorcery: proj +1, dmg -15%, spread +10°`) · *White-Ash* (#4: `holy +15%, phys rad +1`) · *Cinder-Leech + Ember-Drink* (#9: `5×2 = 10 Fire`, `4 HP` heal, 2 `burning`, 10 chg, 1.0 s cd) · *Solar-Lance + Rally* (#7: `6×2 = 12 Holy`, 10 chg, 1.0 s cd) · *Halo of Retribution + Endless Vigil* (#4: 4 wards, 20 s, `5 Holy` thorns cd 1.5 s, 4 heavy chg) · *Bulwark Slam + Sunder* (#4: `6 Phys`, rad 4, kb 1.4, 10 chg, 1.5 s cd) · *Fuel the Pyre* (#9: `5 Fire` + 1 heavy chg/12 s) · Curios: *Ember Prism* + *Sear Facet* (#1: `2 Fire`) + *Thorn-Brooch* + *Dawn-Guard* (#4: `+15%` Phys/Holy res).
- **How it plays:** Pre-cast *Halo*, walk into point-blank range, and alternate *Cinder-Leech* and *Solar-Lance* every 0.5 s; use *Bulwark Slam* to peel or break crowds. Because *Scatter-Spire*'s `-15%` rounds to 0 loss on both base-5 and base-6 projectiles, both bolts hit at full strength and *Cinder-Leech* heals 4 HP per cast!
- **Numbers (point blank, 1 mob melee hit / 1.5 s):**
  - *One target (10 s, breaks t=1.5 s):* 9 *Cinder-Leeches* (`90`, +36 HP healed!) + 9 *Solar-Lances* (`108`) + *Burning* (`3/s × 9 = 27`) + 5 *Ember Prism* Splinters (`10`) + 6 *Halo* thorns (`30`) + *Fuel the Pyre* (`5`) = **270 dmg (27.0 DPS; TTK 4.5 s)** *(mid-range 1 bolt: **13.2 DPS**)*.
  - *Crowd (6 × 20 HP):* *Bulwark Slam* (`6` rad 4, breaks 6 → 6×5 *Pyre*; peak 1-cast **66**) + 2nd *Slam* + *Halo* thorns → **2.5 s, 3 casts**.
  - *Endurance:* 10 *Leeches* + 10 *Lances* + 10 *Slams* + 4 *Halos* (+2 *Pyre*) → **~25.0 s (~415 dmg)**.
- **Wins / Fails:** Wins every close-quarters duel (over-band 27.0 DPS + 36 HP healed/10 s + 4 wards!); fails at mid/long range against flyers (`13.2 DPS`) and proves *Scatter-Spire*'s `-15%` must be tightened (Break #1).

---

### New Build 7: The Venom-Choir Ritualist
*Provenance: #8 (2), #3 (6), #6 (3) — 11 parts.*

- **Fantasy:** A plague-chanter who fills a hall with radius-6 poison mist and dark zones while shielding allies with battle-hymns and firing Chain lightning off poisoned targets.
- **Loadout:** *Resonant-Chime* (#8: `ench & rit: dur +25%, rad +1`; global `dmg -20%`) · *Bog-Heart Alder* (#3: cancels `-20%` on Poison) · *Mire Circle + Fever-Tick* (#3: `3 Poison`/0.75 s, 10 pulses in 8 s, rad 3.5, 4 heavy chg) · *Pall of Rot + Blight-Vein* (#3: `3 Dark`/1.0 s [via `poison` tag], 10 pulses in 10 s, rad 4.5, 4 heavy chg) · *Ward-Chorus + Battle-Hymn* (#8: 2 wards + `4 HP` + `+15% hit_pre` 6.25 s, rad 6, 6 chg, 6 s cd) · *Spore-Mist + Wide-Spray* (#6: `2 Poison`, rad 6, `poisoned`, 12 chg, 1 s cd) · *Festering Ground* (#3: `6 Poison` + 4 s extend) · Curios: *Bog-Lantern* + *Bile-Drop* (#3: `-20% Poison/Dark`) + *Venom-Coil* + *Jolt-Pin* (#6: `5 Light` × 3).
- **How it plays:** Open with *Spore-Mist* (`poisoned` + `bilious` via *Bog-Lantern*), drop *Mire Circle* + *Pall of Rot*, cast *Ward-Chorus* (`+15% hit_pre` + 2 wards), then pulse *Spore-Mist* every 1.0 s to fire *Venom-Coil* Chains.
- **Numbers (solo, assuming self receives *Battle-Hymn*):**
  - *One target (10 s, breaks t=2.0 s, window 2.0–7.0 s):* 10 *Mire Circle* pulses (`4 + 7×5 + 2×4 = 47`) + 8 *Pall of Rot* pulses (`6×5 + 2×4 = 38`) + 9 *Spore-Mists* (`2 + 5×4 + 3×3 = 31`) + 9 *Poisoned* ticks (`18`) + *Festering Ground* (`10`) + 8 *Venom-Coil* Chains (`6×6 + 2×5 = 46`) = **190 dmg (19.0 DPS solo + party wards/buff; TTK 5.5 s)**.
  - *Crowd (6 × 20 HP):* *Spore-Mist* (2 all, `bilious`) → *Mire Circle* → *Spore-Mist* (3 all, breaks 6 → 6×9 *Festering* + 3×5 *Chain*; peak 1-cast **87**) → *Mire* pulse 1 (5) + DoT (2) → **1.25 s, 3 casts**.
  - *Endurance:* 4 *Mires* + 4 *Palls* + 12 *Spores* + 6 *Choruses* → **~45 s (~780 dmg)**.
- **Wins / Fails:** Wins in co-op and multi-mob rooms (doubles Build 8's solo DPS while still bringing *Ward-Chorus*); fails in Poison-immune Undead/Construct dungeons until Dark breaks them.

---

### New Build 8: The Star-Glass Bastion
*Provenance: #10 (5), #5 (4), #8 (2) — 11 parts.*

- **Fantasy:** A solo-tower tactician who sets a taunting arcane puppet on the frontline, layers Lightning and Arcane shreds, and cycles three elements to heal itself while locking both shreds on every break.
- **Loadout:** *Journeyman's Knot* (#10: global `chg +2, dmg -10%`; `self: ward +1`) · *Storm-Glass Birch* (#5) · *Arc-Surge + Over-Break* (#5: `8 Light`, rad 3, 8 chg, 2 s cd, `-20% Light`) · *Gravel-Spray + Flurry* (#10: `3×3 = 9 Phys`, 16 chg, 1.5 s cd) · *Mirror-Puppet + Ward-Shell* (#10: 30 HP, `3 Arcane`/s, 20 s, 2 wards, taunts rad 6, 6 heavy chg) · *Bell-Crack + Expose* (#8: `5 Arcane`, rad 4, 12 chg, 1.5 s cd, `-25% Arc/Holy`) · *Final Peal* (#8: 1 ward allies + refreshes shreds 5 s) · Curios: *Spark-Lens* + *Echo-Volt* (#5: `3 Light` vs broken) + *Pebble-Sling* + *Mender's Knot* (#10: `2 HP` heal self/puppet).
- **How it plays:** Drop *Mirror-Puppet*, then rotate *Arc-Surge* (Lightning) → *Bell-Crack* (Arcane) → *Gravel-Spray* (Physical). Every cast alternates elements (+12 HP healed/10 s via *Mender's Knot*), and *Final Peal* freezes both `-20% Light` (`-40%` broken) and `-25% Arcane` (`-50%` broken) across the entire 5-second break window.
- **Numbers:**
  - *One target (10 s, breaks t=1.5 s, window 1.5–6.5 s):* 5 *Arc-Surges* (`8+12+12+10+10 = 52`) + 5 *Bell-Cracks* (`5+8+8+7+7 = 35`) + 5 *Gravel-Sprays* (`45`) + 9 *Puppet* swings (`4 + 5×5 + 3×4 = 41`) + 2 *Spark-Lens* Fractures (`2×5 = 10`) = **183 dmg (18.3 DPS; TTK 6.0 s)** (+12 HP healed + taunt + wards).
  - *Crowd (6 × 20 HP):* *Bell-Crack* (5 rad 4, breaks all 6 → 6 wards from *Final Peal*! peak 1-cast **30**) → *Arc-Surge* (8) → *Bell-Crack* (8 broken) → **1.5 s, 3 casts**.
  - *Endurance:* 6 *Puppets* (120 s!) + 8 *Surges* + 12 *Bells* + 16 *Sprays* → **~60 s (~820 dmg)**.
- **Wins / Fails:** Wins almost every solo-tower floor (3 elements, ward-stripper, taunt, sustain, +33% faster than Build 10); fails on heavy-debuff floors (no cleanse) and tight DPS races against Lightning+Arcane-resistant Constructs.

---

### New Build 9: The Ashen Juggernaut
*Provenance: #7 (4), #10 (2), #8 (3), #2 (2) — 11 parts.*

- **Fantasy:** An offensive siege-maker who abandons field-medic healing to forge a 119 HP Cinder-Titan, then freezes foes inside a −35% Fire-shred zone for massive 30-damage haymakers.
- **Loadout:** *Monolith-Cradle* (#7: `summon hp +40%, dmg +20%`, cap 1; global `dmg -25%`) · *Heart-Oak* (#10: `zone dur +20%, summon hp +25%`) · *Forge Cinder-Titan + Eternal Kiln* (#7: 119 HP, `10 Fire`/s, 30 s, 3 heavy chg) · *Blight-Chime + Souring* (#8: `2 Poison/s`, 7.2 s, rad 3, 5 heavy chg, `-25% Fire/Light, -15% Poison/Dark`) · *Sleet-Screen + Hail-Sting* (#10: `3 Ice`/0.8 s, 10 pulses in 8 s, rad 3, chill + 1.5 s root, 6 workhorse chg) · *Flame-Anoint + Solar-Cleave* (#7: `+25% hit_pre` 8 s, `3 Fire` shockwave) · *Crown of Embers* (#7: +10 HP, 1 ward, next hit `+50%`) · Curios: *Resonance-Clapper* + *Hollow-Note* (#8: upgrades `corroded` to `-35%`) + *Pack-Tooth* + *Wither-Thread* (#2: `2 Dark`/2 s).
- **How it plays:** Summon the 119 HP Titan, pin the boss inside *Blight-Chime* (`-35% Fire/Poison/Dark` via *Hollow-Note*) + *Sleet-Screen* (1.5 s root), and anoint the Titan. On break, *Crown of Embers* stacks `+50%` on *Anoint*'s `+25%` into `-70% Fire`: `ceil(10 × 1.70 × 1.75) = 30 Fire` in one blow!
- **Numbers:**
  - *One target (10 s, breaks t=2.0 s, window 2.0–7.0 s [ticks 40–139]):* 9 *Titan* swings (`13+17` unbroken + `30+22+22+22` broken + `3×17` unbroken = `177`) + 8 *Blight-Chime* pulses (`2 + 5×4 + 2×3 = 28`) + 10 *Sleet-Screen* pulses (`30`) + 2 *Flame-Anoints* (`3+5 = 8`) + 5 *Pack-Tooth* Harrows (`2 + 2×4 + 2×3 = 16`) = **259 dmg (25.9 DPS; TTK 5.0 s)**.
  - *Crowd (6 × 20 HP):* *Sleet-Screen* (root + 3/pulse) + *Blight-Chime* (`-35%`, 3–4/pulse) + *Anoint* + Titan → **4.0 s, 4 casts** (peak 1-cast **30**).
  - *Endurance:* 3 *Titans* (90 s) + 5 *Chimes* + 6 *Sleets* → **~90 s (~1,800 dmg)**.
- **Wins / Fails:** Wins single-boss brawls and clears crowds far faster than Build 7 (4.0 s vs 6.5 s); fails against Fire-healing Elementals (`minecraft:blaze`) and high-burst bosses that chew through 119 HP with no active heal button.

---

## 4. Are They Any Good?

### Hard judgement on all nine

| Build | 1v1 DPS / TTK | Crowd | Verdict vs. the original ten |
|---|---|---|---|
| **NB1 Plague-Wire** | 26.4 / 4.5 s | 1.0 s | **Genuine new build.** Two setup layers + two real damage spells + dual curio clocks; distinct from both #5 and #6. |
| **NB2 Blood-Oath** | 15.4 / 7.5 s | 0.6 s | **Genuine new build.** Active melee HP-trading around 0.6 s channels; plays unlike both #4 and #9. |
| **NB3 Rime-Sovereign** | 17.5 / 6.3 s | 0.5 s | **Mostly #3 in an Ice coat.** Rotation is near-identical to *Metronome*; worth building strategically (beats Undead/longer bar), not tactically new. |
| **NB4 Graveyard Choir** | 26.2 / 5.0 s | 2.5 s | **Genuine new build (slightly over-band).** Keeping 8 full-strength minions alive with wards flips #2's suicide loop—though 26.2 DPS exposes *Rookery*'s backwards penalty. |
| **NB5 Ash-Rift Arcanist** | 19.2 / 6.0 s | 2.5 s | **Genuine new build.** Decoy-kiting sniper timing 1.5 s *Arc-Coil* windows between *Soul-Rift* and *Grave-Step*; fresh decision loop. |
| **NB6 Ember-Lance** | 27.0 / 4.5 s | 2.5 s | **#1 in heavier armour (over-tuned).** Same point-blank 0.5 s projectile rhythm as *Frostfire*, only immortal via 36 HP/10 s healing and *Halo*. |
| **NB7 Venom-Choir** | 19.0 / 5.5 s | 1.25 s | **#3 in co-op clothes.** Plays just like *Metronome* with *Ward-Chorus* + *Venom-Coil* bolted on. Useful party swap, not a new playstyle. |
| **NB8 Star-Glass** | 18.3 / 6.0 s | 1.5 s | **Genuine rival to #10.** Trades cleanse/root for dual shreds + *Final Peal* lock-in and +33% faster clears; forces shred-timer discipline. |
| **NB9 Ashen Juggernaut** | 25.9 / 5.0 s | 4.0 s | **Genuine re-invention of #7.** Drops passive healing for offensive zone-shredding and 30-dmg break haymakers; asks real positioning decisions. |

**Tally:** **5 genuinely new playstyles** (NB1, NB2, NB4, NB5, NB9), **1 true rival** (NB8), and **3 old builds in different clothes** (NB3, NB6, NB7).

### Three promising builds that turned out dull

1. **The Pure Curio Battery** (*Conduit-Lattice* + *Copper-Bough* + *Static-Tag* + *Flicker-Darts* + *Blink-Switch* + *Phase-Blink* + *Tribute* + *Chain*): Looked like a clever 0-cd trigger engine. *Why it's dull:* *Tribute*'s 5–6 s source cooldowns fire once per boss fight, *Static-Tag*'s `grounded` does nothing, and without *Venom-Coil* (`poisoned`), you mash a 2-damage line for ~11 DPS.
2. **The Monolith Mirror-Tank** (*Monolith-Cradle* + *Copper-Bough* + *Mirror-Puppet* + *Shepherd's Mend* + *Humble-Mending* + *Bell-Crack* + *Anvil-Charm* + *Radiant-Fist*): Looked like an Arcane-decoy sibling to Build 7 (42 HP, 4 dmg, 6 heavy chg). *Why it's dull:* *Monolith-Cradle*'s `-25%` guts *Bell-Crack*, *Anvil-Charm* fires **0 times** against melee mobs, and a 4-DPS toy takes 15+ seconds to kill a single elite.
3. **The Frost-Fire Splinter Weaver** (*Fulcrum-Arc* + *Silver-Willow* + *Cinder Bolt* + *Rime-Toll* + *Sleet-Screen* + *Blazing Step* + *Ember Prism* + *Frost Prism* + *Razor Facet* + *Dawn-Guard*): Looked like a clean status-setup *Splinter* build obeying the 1-damage-Result rule. *Why it's dull:* With only *Razor Facet* (`2 Ice`), *Splinter* adds just 1–2 DPS, *Silver-Willow* buffs neither Fire nor Ice damage, and you do twice the setup for half of Build 1's output.

### Plain answer: Is this a construction kit?

**Yes—about two-thirds of the way to a real construction kit, not ten costumes, with three clear holes still keeping it from feeling seamless.**

- **Share of sensible-looking staves worth playing:** Roughly **55–65%** of coherent combinations (matching a Frame's school, a Wood's elements, and matched curio halves) land in a healthy, distinct **14–25 DPS** slot; **20–25%** work fine mechanically but feel like an old build in worse clothes; and **15–20%** quietly misfire (duds like *Tribute*/*Anvil-Charm*) or punch past 26 DPS via `UP`-rounding leaks.
- **What is over-supplied:** *Sorcery* projectiles/areas (15/40 faces—38% of the bin), Fire/Holy/Dark faces, and unconditional flat-damage curio engines (*Chain*, *Nudge*, *Fracture*).
- **What is missing:**
  1. **Cross-school element faces:** zero Lightning/Arcane/Holy/Physical `ritualism` faces; zero Dark/Poison/Ice `enchanting` faces; only 4 `summon` faces (1 single-body titan, locking *Monolith-Cradle*).
  2. **Channelled spells (`cast_time > 0`):** only **1** in the whole bin (*Hellfire Pillar*), leaving `cast_time` modifiers decorative on 7 of 8 Ritualism faces.
  3. **Structural (non-elemental) Woods:** only **1** (*Heart-Oak*) out of 10.
  4. **Build-shaping utility Curio Results:** outside *Hollow-Note* and *Mender's Knot*, non-damage Results feel too thin to compete with wearing a second damage pair (2+2).

---

## 5. What Breaks (Ranked by Likelihood a Player Finds It)

*Every case assumes the six engine guards and the 1-damage-Result rule are active, unless noted.*

### 1. *Scatter-Spire* `UP`-Rounding Free-Doubling Shotgun *(Over-band DPS — Very High likelihood)*
- **Parts:** *Scatter-Spire* (#1) + *Grave-Yew* (#2, or *White-Ash*/*Sun-Cedar*/*Bog-Heart*) + *Dread Bolt* (#2) + *Solar-Lance* (#7) + *Cinder-Leech* (#9) + *Venom Needle* (#3) + *Thermal Rupture* (#1) + *Venom-Coil* + *Jolt-Pin* (#6) + *Pebble-Sling* + *Thorn-Pin* (#10).
- **Steps:** Stand close and cycle the four 1.0 s projectiles every 0.5 s.
- **Arithmetic:** Under `UP` rounding, *Scatter-Spire*'s `-15%` cuts **0 damage** from every base `≤ 6` (`ceil(6×0.85)=6`, `ceil(5×0.85)=5`, `ceil(4×0.85)=4`) while doubling bolts—and doubling *Cinder-Leech*'s heal (`4 HP`/cast) and *Venom Needle*'s poison stacks (`2`/cast). In 10 s: 5 *Dread Bolts* (`7×2×5 = 70` w/ *Grave-Yew*) + 5 *Solar-Lances* (`60`) + 5 *Cinder-Leeches* (`50`, +20 HP, +24 burn) + 5 *Venom Needles* (`40`, +24 poison) + *Thermal Rupture* (`8`) + 9 *Chains* (`45`) + 6 *Nudges* (`18`) = **339 dmg (33.9 DPS; TTK 3.5 s)** across 4 elements!
- **What holds it:** **Nothing.**
- **Smallest 1-part fix:** Change *Scatter-Spire*'s penalty from `damage -15%` to **`damage -34%`** (cuts base 6→4, 5→4, 4→3, 3→2; drops Build 1's 27.8 DPS cleanly to 22.2 DPS while keeping twin bolts!) and mark bolt `on_hit` heals `once_per_cast`.

### 2. *Carrion Call* on Any Non-Summoner Crowd-Breaker *(Over-band DPS / free army — Very High likelihood)*
- **Parts:** Enchantment *Carrion Call* (#2) + any 1-cast AoE breaker (*Arc-Surge* #5, *Bulwark Slam* #4, *Glacial Burst* #1) on any non-*Rookery* frame (*Fulcrum-Arc* #5 + *Heart-Oak* #10).
- **Steps:** Cast 1 *Arc-Surge* into a 6-mob pack; all 6 break on tick 0.
- **Arithmetic:** All 6 breaks independently fire *Carrion Call*, spawning **6 full-stat Shade-Hounds** (`3 Phys, 16–20 HP, 20 s`) = **18 passive DPS + 96–120 HP of bodies** for 0 summoning slots. Even in 1v1, 1 early break spawns a 20 s hound (`24–60 dmg` vs *Thermal Rupture*'s `8`).
- **What holds it:** Only the global **8-summon cap** (at 8 mobs); **nothing** stops a Sorcerer printing 6 hounds per click.
- **Smallest 1-part fix:** Give *Carrion Call* a **200-tick (10 s) player cooldown** (like *Fuel the Pyre*) and spawn a short-lived hound (`2 Phys, 10 HP, 8 s`).

### 3. Double-Titan *Rookery* + *Heart-Oak* *(Over-band DPS — Very High likelihood)*
- **Parts:** *Rookery* (#2) + *Heart-Oak* (#10) + *Forge Cinder-Titan* (#7) + *Flame-Anoint* (#7) + *Blight-Chime* (#8) + *Crown of Embers* (#7) + *Resonance-Clapper* + *Hollow-Note* (#8) + *Pack-Tooth* + *Wither-Thread* (#2).
- **Steps:** Cast *Cinder-Titan* at t=0 (spawns **2 Titans** at `91 HP, 7 Fire/s, 37.5 s` each!), drop *Blight-Chime* (`-35% Fire`), cast *Flame-Anoint*, then cast *Cinder-Titan* again at t=5.0 s (**4 Titans** active; up to **6** from 3 charges!).
- **Arithmetic:** Each anointed Titan deals `ceil(7×1.35×1.25) = 12` unbroken / `ceil(7×1.70×1.25) = 15` broken. Over 10 s: 2 Titans t=1–5 (`18+24+90+6 Crown = 138`) + **4 Titans** t=6–9 (`2×60 + 2×48 = 216`) + *Chime* (`28`) + *Wither* (`17`) = **399 dmg (39.9 DPS; TTK 3.5 s)**, ~525+ dmg per single cast!
- **What holds it:** **Nothing** (*Monolith-Cradle* held the 1-summon cap, not the *Titan* spell).
- **Smallest 1-part fix:** Put **`max_active: 1` (unique summon)** directly on *Forge Cinder-Titan* (ignoring `num_summons +`).

### 4. *Mire Anchor + Holdfast* Perma-Root *(Enemy can never act — High likelihood)*
- **Parts:** *Mire Anchor + Holdfast* (#3: `root 4 s, cd 3 s, 5 chg`) + *Hourglass-Loom* (#3: `ritualism dur +30%`) [or *Journeyman's Knot* #10: `7 chg`].
- **Steps:** Cast *Mire Anchor* every 3.0 seconds on any grounded melee boss or pack.
- **Arithmetic:** Root lasts `4.0 s` bare or `ceil(60×1.30)+20 = 98 ticks` (**4.9 s**) on *Hourglass-Loom* against a `3.0 s` cooldown → **100% root uptime** for 5–7 casts (**19–25 unbroken seconds** where melee enemies cannot move a block!).
- **What holds it:** **Nothing** (`refresh` resets the full timer cleanly).
- **Smallest 1-part fix:** Raise *Mire Anchor*'s cooldown from `3 s` to **`6 s`** (retains its 4 s trap window; caps uptime at ~67%).

### 5. *Rookery* Swarm + *Rime-Toll* + *Hollow-Note* + *Flame-Anoint* *(Over-band DPS via `UP`-rounding — High likelihood)*
- **Parts:** *Rookery* (#2) + *Silver-Willow* (#8) + *Call Shade-Hounds* (#2) + *Rime-Toll* (#8) + *Flame-Anoint* (#7) + *Shepherd's Mend* (#7) + *Final Peal* (#8) + *Resonance-Clapper* + *Hollow-Note* (#8) + *Pebble-Sling* + *Thorn-Pin* (#10). *(Related: taking *Shade-Hounds* + *Bone Swarm* on ANY non-*Rookery* frame already yields `8×3 = 24 DPS` bare!)*
- **Steps:** Summon 8 hounds (2 casts), apply `-35% Phys` via *Rime-Toll* + *Hollow-Note*, buff all 8 with *Flame-Anoint* (`+25% hit_pre`).
- **Arithmetic:** Even with **one rounding pass**, on base-2 hounds `ceil(2×1.35×1.25) = ceil(3.375) = 4` unbroken (**+100%**) and `ceil(2×1.70×1.25) = ceil(4.25) = 5` broken (**+150%**). Eight hounds alone deal 32/40 DPS → `12 + 5×40 + 3×32 = 308` + spells (`15`) + Nudges (`33`) = **356 dmg (35.6 DPS; TTK 3.5 s)**.
- **What holds it:** **Nothing.**
- **Smallest 1-part fix:** Limit *Flame-Anoint* to **`max_targets: 1` (single summon)** (keeps Build 7 intact!), and set *Shade-Hounds* base to `2 Phys` while removing *Rookery*'s `minion_damage -1` (so *Rookery* isn't worse than non-summon frames!).

### 6. The Unkillable *Final Peal* + *Halo* + *Mending* + *Cinder-Leech* Tank *(Player cannot die — High likelihood)*
- **Parts:** *Aegis-Spindle* (#4) [or *Scatter-Spire* #1] + *Sun-Cedar* (#7) + *Halo* (#4) + *Sanctify Pulse* (#4) + *Humble-Mending* (#10) + *Cinder-Leech* (#9) + *Final Peal* (#8) + *Pebble-Sling* + *Mender's Knot* (#10) + *Thorn-Brooch* + *Dawn-Guard* (#4).
- **Steps:** Maintain *Halo*, cycle *Humble-Mending* + *Sanctify* + *Cinder-Leech*, and break packs with *Final Peal*.
- **Arithmetic (per 10 s):** **13–19 spell wards** (5 *Halo* + 4 *Sanctify* + 4 *Mending* + 6 *Final Peal* per pack break = full spell immunity) **PLUS 34–46 HP healed per 10 s** (`10 Mending + 8 Sanctify + 12 Mender's Knot + 12–24 Cinder-Leech` = **1.7–2.3 full hearts/second**) on top of vanilla armour, `+15%` res, and debuff cleanse.
- **What holds it:** **Nothing** (no active ward cap; no per-cast cooldown on *Final Peal*'s ward or *Martyr's Verdict*'s heal).
- **Smallest 1-part fix:** Engine **cap of 5 active wards per entity** AND a **40-tick (2 s) player cooldown** on *Final Peal*'s ward grant (and *Martyr's Verdict*'s heal).

### 7. *Hearth-Seal* + *Sun-Stride* Auto-Loop *(Loops — High likelihood)*
- **Parts:** *Hearth-Seal* (#7: summon `cantrip:healed`, cd 2 s → *Blessing*) + *Sun-Stride* (#7: *Blessing* grants `+15%` speed & `2 HP` regen) + *Radiant-Fist* (#7: `4 Holy` AoE) + any damaged summon.
- **Steps:** Let a mob scratch your Titan, then trigger *Blessing* once.
- **Arithmetic:** *Sun-Stride*'s regen ticks through NeoForge's heal event (`source: game` → fresh reactive root at depth 0, bypassing `include_free: false`). Every 2.0 s it re-fires *Hearth-Seal* → refreshes *Sun-Stride* + detonates *Radiant-Fist* (`4 Holy` AoE) endlessly at zero cast/charge cost until full HP. *(6-slot *Chorus-Ring* + *Soothing-Chime* forms the same `warded → Toll → ward` loop unless `include_free: false` blocks it.)*
- **What holds it:** Only `cooldown: 2.0 s` throttles its rate; **nothing** stops the loop if regen uses Minecraft's heal event.
- **Smallest 1-part fix:** Replace *Sun-Stride*'s `2 HP regen` with `+15%` knockback resistance (zero healing) and enforce the static load check banning Results that emit their own Named Effect's Source trigger.

### 8. Four-Player Co-op Cross-Element Boss Melt & Hit-Cap Eating *(2–4 players — Medium-High likelihood)*
- **Parts:** 4 distinct staves: **P1** Build 8 (*Bell-Ringer*: `-35%` all elements + `+15% hit_pre`), **P2** NB4 (*Graveyard Choir* + *Flame-Anoint*), **P3** Build 1 (*Frostfire*), **P4** NB1 (*Plague-Wire*).
- **Steps:** Fight a 600 HP neutral boss (meter 150, 5 s break, 5 s lockout).
- **Arithmetic:** P1's all-element `-35%` turns every hit from all 4 players into a weakness (2× fill), breaking the boss by **t=1.0 s**. Inside Break #1 (`-70%`, `+15%` Hymn, one rounding pass): P2's 8 hounds (`40–64 DPS`) + P3 (`~54 DPS`) + P4 (`~42 DPS`) + P1 (`~18 DPS` + 4 Break Effects) = **153–187 DPS → 600 HP dead in ~3.8–4.5 s**, before `break_lockout` even begins! Meanwhile, shared `hits_per_target_tick = 8` silently drops teammates' simultaneous hits.
- **What holds it:** The **`-40%` shred cap** and **one-rounding guard** prevent a 400+ DPS meltdown, and `break_lockout` would cap longer fights—**nothing** holds Break #1 against 4 players, and `hits_per_target_tick = 8` punishes co-op unfairly.
- **Smallest 1-part fix:** Lower *Hollow-Note* from `-35%` to **`-30%`**, scale boss HP/meter in co-op, and change `hits_per_target_tick = 8` to **per-player per-target** (with a 24 global ceiling).

### 9. The 6-Slot 2+2+2 Curio Soup & *Splinter*'s Unfixed Twin Results *(Over-band DPS at 6 slots — Medium-High likelihood)*
- **Parts (6 slots):** *Venom-Coil + Jolt-Pin* (#6, 1.0 s) + *Pebble-Sling + Thorn-Pin* (#10, 1.5 s) + *Bog-Lantern + Rot-Salt* (#3, 2.0 s) [or *Hearth-Seal + Radiant-Fist* #7], OR Build 1 wearing *Ember Prism* + *Frost Prism* + *Razor Facet* + *Sear Facet* + *Venom-Coil* + *Jolt-Pin*.
- **Steps:** Bolt 3 independent 1+1 damage pairs onto any 20+ DPS multi-element staff carrying *Spore-Mist*.
- **Arithmetic (10 s, curios alone):** `50` (*Chain*) + `18` (*Nudge*) + `15–20` (*Miasma*/*Blessing*) = **83–108 pure curio dmg (+8.3 to +10.8 DPS)**, pushing a normal 22 DPS staff straight to **30–32 DPS**.
- **What holds it:** **Nothing** (1-damage-Result-per-Named-Effect only caps *inside* one effect, not *across* three!).
- **Smallest 1-part fix:** Make *Sear Facet* utility (extends `burning`/`chill` +2 s, fixing *Splinter*) AND **either cap magic curios at 4 active** (reopening Question 147 A) **or add a shared 0.5 s global cooldown across all curio damage Results**.

### 10. Packed-Crowd Per-Tick Budget Drop *(Budget flood — Medium likelihood)*
- **Parts:** *Spore-Mist* (#6) + *Arc-Surge* (#5) + *Shatter-Nova* (#5) + *Venom-Coil* + *Arc-Coil* + *Jolt-Pin* + *Grounding-Pin* (#6) vs. a **12-mob** 20 HP pack.
- **Steps:** Poison all 12 with *Spore-Mist*, then break all 12 on one cast of *Arc-Surge* (or line/blink).
- **Arithmetic (1 tick):** 12 × *Shatter-Nova* (`2` actions each = `24` actions) + 2 Chains (`4` targets × `2` Results × `2` = `16` actions) = **40 queued actions** against `player_tick_budget = 24` → **16 actions silently drop on tick 0!**
- **What holds it:** Engine **`player_tick_budget = 24`** stops server lag, at the cost of silently eating the player's Chain jumps and delaying Break Effects.
- **Smallest 1-part fix:** Count one *Shatter-Nova* break (hit + 1 arc) as **1 compound action**, and count one Chain Result across its jumped targets as **1 batched action** (12 mobs + 2 Chains = 16 actions, zero silent drops).

### 11. The Endless Add-Room Heavy-Charge Loop *(Endless charges — Low-Medium likelihood)*
- **Parts:** *Journeyman's Knot* (#10: `+2` heavy charges on every slot!) + *Hellfire Pillar + Ash-Tithe* (#9: 5 chg, paid kill → +1 chg to another spell) + *Forge Cinder-Titan* (#7: 5 chg) + *Blood-Pact* (#9: 4 chg) + *Fuel the Pyre* (#9: +1 heavy chg/12 s).
- **Steps:** In any dungeon with periodic small adds, kill adds with *Hellfire* (refilling *Titan* infinitely) while *Fuel the Pyre* (12 s) and 4 *Blood-Pacts* refill *Hellfire*.
- **Arithmetic:** 5 *Hellfires* + 4 *Blood-Pacts* + 5 *Fuel the Pyres* (over 60 s) = **14 *Hellfires***, each refilling a 30-second *Titan* → **120+ s of non-stop heavy casts** (effectively infinite *Titan* uptime across a whole dungeon).
- **What holds it:** Only add-free boss rooms (and *Fuel the Pyre*'s 12 s cd).
- **Smallest 1-part fix:** Scope *Journeyman's Knot* (`max_charges +2`) to **`workhorse` spells only** (never heavy spells) and add a **6 s cooldown** to *Ash-Tithe*'s charge restore.

### 12. Quiet Duds: Five Combinations That Look Right and Do Nothing *(Very High likelihood)*

| Looks right | What quietly fails | What causes it | Smallest 1-part fix |
|---|---|---|---|
| **A. *Circuit-Dump* without *Chain* Results** (e.g., on Build 5) | Deals **0 damage** and **0 effects** on every break | Part's wording (only runs worn Chain Results) | Give *Circuit-Dump* a `3 Light` base zap even with 0 Chain Results |
| **B. *Anvil-Charm* or *Ward-Thread* in melee dungeons** | Fires **0 times** against melee mobs (wards ignore melee per 19 A) | Engine rule (19 A) | Label "spell wards" clearly; let *Anvil-Charm* also fire on summon taking `≥ 10` dmg (cd 2 s) |
| **C. *Hearth-Seal* + *Solar-Lance + Rally* on a full-HP Titan** | `heal` caps at missing HP (`0`), so **0 Blessings** fire until Titan is hurt | Engine rule (2.1) | Let *Solar-Lance + Rally* grant `1 ward` if summon is full HP, or trigger *Hearth-Seal* on cast |
| **D. *Toad-Stone* + *Pall of Rot* (or on a boss after Cast 1)** | Zone-applied `poisoned` is `periodic` (ignored); `fresh` skips boss refreshes → **0 Miasmas** | Engine guard (`include_periodic: false`) + `fresh` | Rewrite *Toad-Stone* as `paid Poison hit vs poisoned` (`once_per_cast`, cd 2 s) |
| **E. *White-Ash* on *Gravel-Spray*/*Titan*, or *Crucible-Siphon* on non-*Hellfire* Rituals** | Half the Wood/Frame silently does **nothing** (only 1 Phys face has `radius`; only 1 Ritual has `cast_time`) | Missing stats on those spells | Show `0 matching faces` warning at workstation + add matching faces (Section 6B) |

---

## 6. What It Teaches

### 6A. Corrections to Round-1 Authoring Rules

1. **Wrong — "One damage Result per Named Effect makes 6 slots safe" (Curio Results Rule 1 / Q147):** It stops $3 \times 3$ inside one effect, NOT three separate 1+1 damage pairs across three effects at 6 slots (+8 to +10 DPS). *Fix:* Reopen **4 active magic curios** (Q147 A) **or** add a **[Engine] 0.5 s global cooldown shared by all curio damage Results**.
2. **Incomplete — "`ceil()` checks on negative percents" (Frames Rule 1 / Gems Rule 2):** Negative percents on Frames (`-10%`, `-15%`, `-20%`) vanished on bases `≤ 9`, `≤ 6`, `≤ 4` and never touched `minion_damage`. *Fix:* **[Engine load warning]** Any Frame damage tax meant to bite small bases must be `≥ -25%` to `-34%` or a **flat penalty**; never pay for `max_charges +` with a `damage %` tax on a frame that buffs minions or small zones.
3. **Missing — "Unique-summon caps live on the Spell, not the Frame":** *Monolith-Cradle* held cap-1, so *Rookery* cloned *Cinder-Titan*. *Fix:* **[Engine]** Put `max_active` directly on unique summon spells, and balance base swarm damage at `2` so *Rookery* needs no backwards `-1` minion tax.
4. **Missing — "Non-damage Enchantment payloads need player cooldowns too" (Enchantments Rules 2–3):** Leaving *Carrion Call*, *Final Peal*, *Martyr's Verdict*, and *Crown of Embers* without player cooldowns let 1 pack break print 6 hounds, 6 wards, or 12 HP. *Fix:* **[Engine]** Cap non-damage break payloads (summons, wards, heals, minion buffs) with a **per-player cooldown (40–200 ticks)** or `once_per_cast`.
5. **Missing — "CC uptime cap" (Gems/Glyphs):** *Mire Anchor* rooted 4.0–4.9 s on a 3.0 s cd. *Fix:* **[Engine load check]** Max-scaled `root`/`silence` duration must stay **strictly below cooldown** (`≤ 60%` uptime), or apply a brief post-CC immunity.
6. **Too strict — "5–6 s cooldowns on kill/break Sources" (Curio Sources Rule 2):** Rare events (`break`, `kill`) already self-throttle on bosses; 5–6 s cooldowns killed *Tribute*. *Fix:* Use **1.5–2.0 s** anti-crowd-spam cooldowns on `break`/`kill` Sources (reserve 4–5 s for heavy-charge restores only).
7. **Missing — "Workhorse-scoped global charges & per-player `hits_per_target_tick`":** Global `max_charges +2` inflated heavy timers (+67% on *Titan*), and shared `hits_per_target_tick = 8` ate co-op hits. *Fix:* **[Engine]** Add a `workhorse` tag so global charge Frames skip `heavy` spells, and track `hits_per_target_tick = 8` **per player per target** (global ceiling 24).

### 6B. Ten New Parts (or Gem + Glyph Pairs) That Open the Most New Builds

*(Four new pairs from existing gems & glyphs, plus six new parts filling the bin's sharpest holes; all names are working labels.)*

1. **Pair — *Forge Cinder-Titan* (Ruby) + *Glyph of Rupture* (#2):** Smaller **Molten Golem** (45 HP, 6 Fire/s, 15 s, `max_active: 1`) that bursts `10 Fire` rad 3 on death (`include_free: false`). *Opens:* Suicide-golem *Monolith-Cradle* builds and links *Titan* to *Mourning Bell* (*Harrow*) and *Dread Bolt + Cull*.
2. **Pair — *Gravel-Spray* (Quartz) + *Glyph of Over-Break* (#5):** 2 heavy stones (`4 Phys` each, 2 s cd) applying `cracked` (`-20% Phys`, 4 s). *Opens:* First non-Ice Physical shred—unlocking Physical-Sorcery, melee, and Physical-Swarm staves without splashing Ice.
3. **Pair — *Thunder-Lance* (Citrine) + *Glyph of Bifurcation* (#1):** Adds `ice` tag & type (`5 Light + 5 Ice`, 3 s cd, applies `chill`). *Opens:* Lightning/Ice *Chain* + *Frost Prism* snipers bridging *Storm-Glass*, *Copper-Bough*, and *Rime-Ember*.
4. **Pair — *Sleet-Screen* (Sapphire) + *Glyph of Deep-Toll* (#8):** Workhorse Ice zone applying `brittle_frost` (`-20% Phys & Ice`) on first hit (no root). *Opens:* One-slot Ice/Phys shred zone for *Heart-Oak* and *Hourglass-Loom* builds.
5. **New Face — *Citrine → Storm-Totem* (`ritualism, zone, lightning`, `cast_time 15`, 4 Light/s, 8 s, 4 heavy chg) + *Glyph of Grounding-Rod* (applies `grounded`: −20% move speed & `+2` dmg taken from `line` hits):** *Opens:* First Lightning Ritualism face (turns 4 Pointless F3/F9 × W5/W6 grid cells Strong!), 2nd channelled spell for `cast_time` frames, and gives *Static-Tag*'s `grounded` a real payoff!
6. **New Face — *Amethyst → Astral Golem* (`summoning, summon, arcane`, 50 HP, `6 Arcane` ranged bolt/s, 25 s, `max_active: 1`, 3 heavy chg) + *Glyph of Prism-Link* (applies `-15% Arcane` & fires 1 extra bolt vs broken foes):** *Opens:* Rescues *Monolith-Cradle* from `lock` status, giving it a ranged Arcane/break titan pairing with *Storm-Glass*, *Copper-Bough*, *Prism-Pulse*, and *Fracture*.
7. **New Face — *Onyx → Shade-Veil* (`enchanting, self, dark`, 2 wards, 12 s, `+20%` speed & next spell `+25% hit_pre`, 5 workhorse chg, 5 s cd) + *Glyph of Dusk-Cloak* (losing a ward blinks you 4 blocks back & drops `3 Dark` mist):** *Opens:* First Dark Enchanting face (turns 2 Pointless F4 × W2/W3 cells Strong!) and adds non-Holy defence for fragile casters.
8. **New Wood — *Iron-Bark* (`projectile: range +20%, speed +25%`; `area: radius +1`):** *Opens:* Second non-elemental structural Wood—gives multi-element Sorcery/Enchanting solo-tower staves a real alternative to *Heart-Oak* without an elemental tax.
9. **New Curio Source — *Pulse-Reed* (*Tribute* — on spending a `heavy` charge, cd 3.0 s → *Tribute*):** *Opens:* Rescues the entire *Tribute* curio set on lone bosses for *Hellfire*, *Titan*, *Mire Circle*, *Halo*, and *Shade-Hounds*.
10. **New Curio Result — *Snare-Spool* (*Chain* — slows jumped targets 1.5 s and pulls them 1.5 blocks toward the primary target, 0 dmg):** *Opens:* High-value non-damage utility Result that turns *Chain* into a mob-grouping engine for *Mire Circle*, *Sleet-Screen*, *Hellfire Pillar*, and *Scatter-Spire*.

---

## 7. What Could Not Be Settled on Paper

1. **Whether "ally" includes the caster and the caster's summons:** Decides whether *Final Peal* grants solo casters 6 wards on pack breaks, whether *Ward-Chorus* buffs the caster's own zones/minions solo (NB7), and whether *Chorus-Ring* fires solo.
2. **Whether 0-HP overheals fire `cantrip:healed`, and whether free curio heals/shreds satisfy *Hearth-Seal* / *Resonance-Clapper*:** Decides whether 2+2 cross-effect bridges (*Nudge → Blessing* and *Miasma/Chain → Toll*) fire legally and whether *Solar-Lance + Rally* works when a Titan is at full HP.
3. **Exact `max_stacks` on `burning` and duration of `chill`:** Left unstated in Round 1; shifts *Frost Shard*/*Cinder-Leech* by ±3–4 DPS and controls *Frost Prism* uptime without zones.
4. **Gem-swapping vs. multi-staff hoarding under permanent glyphs (139 A):** Paper analysis can count compatible faces, but only real dungeon pacing shows whether players swap cut gems into one carved staff or carve a second staff for each biome.
5. **3D hallway geometry vs. `Chain` jumps, `rad 2.5–3` zones, and `1.4` knockback:** Paper crowds sit neatly inside radius 4; uneven terrain, doorways, and mob pathing will change the real gap between *Chain* (5-block jumps) and ground zones.
6. **Boss HP pools and dodge pressure in 2–4 player co-op:** Whether 4 players truly kill bosses before `break_lockout` begins depends on real boss health, Species immunities, and how often boss attacks force players to move instead of casting every 0.5 s.

---

## Direction

- **Voice & layout:** Short paragraphs and narrow, mobile-scannable tables throughout. Put the entire deliverable under `## Work`, leading with an unvarnished audit of my own Round-1 errors before weighing the bin.
- **Choices & emphasis:** Tested every combination mechanically rather than curating only flattering builds—explicitly exposing where Round 1's own rules leaked (`UP`-rounding erasing negative `%` Frame penalties, 2+2+2 curio soup bypassing the 1-damage-Result rule at 6 slots, non-*Rookery* frames out-DPSing *Rookery* with its own hounds, and un-cooled non-damage break enchantments). Audited every rotation by tick boundaries (`[start, start + 100)` for 5 s breaks) and provenance (all 9 new builds strictly use ≥ 2 parts from each of ≥ 3 old builds).
- **Assumptions:** Held all six engine guards and the 1-damage-Result rule active as requested; treated `burning` as capped at 3 stacks where Build 1 left it unstated; treated `ally` on *Ward-Chorus* and *Final Peal* as including caster/summons in solo math while flagging that ambiguity in Section 7.
- **Invented working labels (Section 6B only, none used in Section 3):** 4 new designs for existing gem+glyph pairs (*Molten Golem*, *Cracked* Gravel-Spray, Frost-Lightning *Thunder-Lance*, Shred *Sleet-Screen*), 3 new faces (*Storm-Totem + Grounding-Rod*, *Astral Golem + Prism-Link*, *Shade-Veil + Dusk-Cloak*), 1 structural wood (*Iron-Bark*), and 2 curios (*Pulse-Reed*, *Snare-Spool*). No Minecraft IDs invented; no files modified.

---

## Summary

Audited Round 1's 110 post-limit parts (finding 7 Round-1 errors first), weighed every part (45 hub, 47 piece, 12 lock, 6 dead—with curios holding 10 of 18 locks/duds), mapped all 100 Frame×Wood pairs (47 strong, 19 fine, 24 pointless, 10 dangerous), cross-checked all 10 Named Effects and Enchantments, and built 9 arithmetic-verified cross-builds (5 genuinely new, 1 true rival, 3 old builds in new clothes) plus 3 dull flops. Verdict: roughly two-thirds of a real construction kit (~55–65% of coherent staves are worth playing). Identified 12 ranked breaks—led by *Scatter-Spire*'s vanishing `-15%` under `UP` rounding (33.9 DPS), non-summoner *Carrion Call* armies, *Rookery* double-Titans (39.9 DPS), *Mire Anchor* perma-root, 6-slot 2+2+2 curio soup (reopening Q147), and 5 quiet duds—plus 7 authoring-rule fixes and 10 high-leverage additions.

Problems hit: none (no tool refusals, no unreadable files, no workarounds).
