# Cantrip: creature kinds and resistances, three tables (Gemini Neon XHigh)

Gemini 4 Neon XHigh's answer to the brief `prototypes/magic/creature-kinds-brief.md`, asked for by the author on 2026-12-12 (B-159) and run by the plan session with `node tools/agy.js creative writer` (read-only, 626 seconds, 251,969 tokens in and 69,934 out). Saved whole and unedited below the line. A Claude Fable session answers the same brief on its own in `prototypes/magic/creature-kinds-fable.md`; neither saw the other's work. Nothing here is decided: the choice is the author's.

---

## Work

*Column key for all three grids:* **Fir** Fire · **Ice** Ice · **Ltn** Lightning · **Arc** Arcane · **Phy** Physical · **Drk** Dark · **Hly** Holy · **Psn** Poison. All values are whole percentages (negative is a weakness). Element defaults are `0` across all eight elements, including Poison ("poison everything unless a kind opts out").

---

# Table 1: The Naturalist's Ledger

## 1. Name and premise

**The Naturalist's Ledger** treats the realm the way an engineer trapped in Faerie would catalogue it: every creature is a **Tier 1 Chassis** (what its body is made of, priority 10) optionally wearing a **Tier 2 Mantle** (what elemental hazard saturates it, priority 20).

It asks **nothing new of Cantrip's engine**. Resistances stay mostly in a forgiving **−50% to +75%** band, saving 100% immunity strictly for abiotic Poison opt-outs and pure elemental bodies, so a mono-element staff feels real charge pressure without hitting brick walls during casual exploration.

## 2. The kinds

**Tier 1 — Chassis (priority 10):** owns body, soul, and Poison opt-outs.

- **Fleshborn:** ordinary blooded beasts, dinosaurs, and mortal raiders; the neutral yardstick whose defence is health and armour. *Examples:* Grizzly Bear (`alexsmobs:grizzly_bear`), Tremorsaurus (`alexscaves:tremorsaurus`), Pillager (`minecraft:pillager`), Ravager (`minecraft:ravager`), Piglin Brute (`minecraft:piglin_brute`), Mist Wolf (`twilightforest:mist_wolf`), Troll (`twilightforest:troll`).
- **Wildroot:** living flora, fungi, and moss-creatures; dry tinder that grounds electricity and withers to blight. *Examples:* Foliaath (`mowziesmobs:foliaath`), Bunfungus (`alexsmobs:bunfungus`), Mungus (`alexsmobs:mungus`), Pumpkin Warden (`biomeswevegone:pumpkin_warden`), Creeper (`minecraft:creeper`), Mushroom Creeper (`creeperoverhaul:mushroom_creeper`).
- **Chitinous:** fast arthropods and hive-swarms; vulnerable to fire, crushing impact, and toxins, indifferent to dread. *Examples:* Spider (`minecraft:spider`), Silverfish (`minecraft:silverfish`), Cave Centipede (`alexsmobs:centipede_head`), Tarantula Hawk (`alexsmobs:tarantula_hawk`), Crimson Mosquito (`alexsmobs:crimson_mosquito`), Trilocaris (`alexscaves:trilocaris`), Jumping Spider (`crittersandcompanions:jumping_spider`).
- **Mineral & Wrought:** living stone, crystal, and forged constructs; shrug off fire, raw magic, purifying light, and toxins, but shatter or short under lightning. *Examples:* Grottol (`mowziesmobs:grottol`), Rocky Roller (`alexsmobs:rocky_roller`), Iron Golem (`minecraft:iron_golem`), Shulker (`minecraft:shulker`), Mine Guardian (`alexscaves:mine_guardian`), Sand Snapper (`yungscavebiomes:sand_snapper`), Mimic (`artifacts:mimic`).
- **Risen:** corporeal undead of bone and rot; fed by dark magic, brittle to impact, burned by flame and holy radiance, unpoisonable. *Examples:* Zombie (`minecraft:zombie`), Skeleton (`minecraft:skeleton`), Wither Skeleton (`minecraft:wither_skeleton`), Skeleton Druid (`twilightforest:skeleton_druid`), Mummy (`rottencreatures:mummy`), Undead Miner (`rottencreatures:undead_miner`), Bone Serpent (`alexsmobs:bone_serpent`), Verdant (`variantsandventures:verdant`).
- **Fae-Kin:** native dwellers of Faerie and glamour-casters; steeped in raw arcana and bright glamour, cut badly by cold iron (Physical) and earthly toxins. *Examples:* Redcap (`twilightforest:redcap`), Redcap Sapper (`twilightforest:redcap_sapper`), Kobold (`twilightforest:kobold`), Lantern (`mowziesmobs:lantern`), Allay (`minecraft:allay`), Vex (`minecraft:vex`), Witch (`minecraft:witch`), Evoker (`minecraft:evoker`), Quest Ram (`twilightforest:quest_ram`).
- **Veil-Born:** creatures of the End, deep shadows, and half-phased spirits; mundane blows pass half through them, while ordered Arcane and Holy pin them down. *Examples:* Enderman (`minecraft:enderman`), End Islands Enderman (`endermanoverhaul:end_islands_enderman`), Shadow Walker (`betterend:shadow_walker`), Spectre (`alexsmobs:spectre`), Void Worm (`alexsmobs:void_worm`), Watcher (`alexscaves:watcher`), Forsaken (`alexscaves:forsaken`), Wraith (`twilightforest:wraith`), Phantom (`minecraft:phantom`).

**Tier 2 — Mantles (priority 20):** sparse elemental overlays that sit cleanly atop any Chassis.

- **Cinder-Born:** flame, magma, and scorched-waste creatures. *Examples:* Blaze (`minecraft:blaze`), Magma Cube (`minecraft:magma_cube`), Ghast (`minecraft:ghast`), Laviathan (`alexsmobs:laviathan`), Dropbear (`alexsmobs:dropbear`), Naga (`betternether:naga`), Burned (`rottencreatures:burned`, on Risen), Crimson Forest Enderman (`endermanoverhaul:crimson_forest_enderman`, on Veil-Born).
- **Rime-Bound:** glacier, snow, and permafrost creatures. *Examples:* Stray (`minecraft:stray`, on Risen), Frostbitten (`rottencreatures:frostbitten`, on Risen), Gelid (`variantsandventures:gelid`, on Risen), Froststalker (`alexsmobs:froststalker`, on Fleshborn), Ice Cube (`yungscavebiomes:ice_cube`, on Mineral & Wrought), Ice Spikes Enderman (`endermanoverhaul:ice_spikes_enderman`, on Veil-Born), Snowy Creeper (`creeperoverhaul:snowy_creeper`, on Wildroot).
- **Tide-Bound:** deep-sea, drenched, and trench creatures. *Examples:* Deep One, Deep One Knight, Deep One Mage, Hullbreaker (`alexscaves:deep_one`, `deep_one_knight`, `deep_one_mage`, `hullbreaker`), Guardian (`minecraft:guardian`), Drowned (`minecraft:drowned`, on Risen), Murk (`variantsandventures:murk`, on Risen), Skelewag (`alexsmobs:skelewag`, on Risen), Ocean Creeper (`creeperoverhaul:ocean_creeper`, on Wildroot), Cubozoa (`betterend:cubozoa`).
- **Storm-Charged:** wind, static, and sky creatures. *Examples:* Breeze (`minecraft:breeze`), Zap & Immortal (`rottencreatures:zap`, `immortal`, on Risen), Guster (`alexsmobs:guster`), Sunbird (`alexsmobs:sunbird`), Hydrogen Jellyfish (`betternether:hydrogen_jellyfish`), Subterranodon (`alexscaves:subterranodon`).
- **Miasmic:** bog-gas, ooze, and venomous creatures; immune to toxins, volatile to flame. *Examples:* Slime (`minecraft:slime`), Bogged (`minecraft:bogged`, on Risen), Swampy (`rottencreatures:swampy`, on Risen), Cave Spider (`minecraft:cave_spider`, on Chitinous), Warped Mosco & Warped Toad (`alexsmobs:warped_mosco`, `warped_toad`), Komodo Dragon (`alexsmobs:komodo_dragon`), Swamp Creeper (`creeperoverhaul:swamp_creeper`, on Wildroot).

## 3. The grid

**Empty cell (`—`):** **unset**. On a Mantle it passes through to the Chassis underneath; on a Chassis it falls back to the element's `0` default.

**Number scale:** `±25` is a mild lean (noticeable on medium/heavy hits, leaves small 1–3 damage pulses untouched because Cantrip rounds up); `±50` is a defining strength or flaw (halves damage or adds half); `+75` is a hard check that taxes charges sharply without bricking you; `+100` is true immunity (only abiotic Poison opt-outs and pure elemental media).

| Kind | Pri | Fir | Ice | Ltn | Arc | Phy | Drk | Hly | Psn |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **Fleshborn** | 10 | — | — | — | — | — | — | — | — |
| **Wildroot** | 10 | -50 | -25 | +50 | — | — | -50 | +25 | — |
| **Chitinous** | 10 | -50 | — | — | — | -25 | +25 | — | -25 |
| **Mineral & Wrought** | 10 | +50 | — | -50 | +50 | +25 | — | +50 | +100 |
| **Risen** | 10 | -25 | +25 | — | — | -25 | +75 | -50 | +100 |
| **Fae-Kin** | 10 | — | — | — | +75 | -50 | -25 | +50 | -25 |
| **Veil-Born** | 10 | — | -25 | +25 | -50 | +50 | +50 | -50 | — |
| *Cinder-Born* | 20 | +100 | -50 | — | — | — | — | — | — |
| *Rime-Bound* | 20 | -50 | +100 | — | — | — | — | — | — |
| *Tide-Bound* | 20 | +75 | +25 | -50 | — | — | — | — | — |
| *Storm-Charged* | 20 | — | -25 | +100 | — | — | — | — | — |
| *Miasmic* | 20 | -50 | — | — | — | — | — | — | +100 |

*Note on pure ghosts:* incorporeal undead like `twilightforest:wraith` or `alexsmobs:underminer` take Veil-Born plus a creature-level `Poison: 100` override (or pair Risen with a Physical override), so living Veil horrors like Endermen and Forsaken stay poisonable.

## 4. How kinds combine

**Engine ask: none.** Works natively on Cantrip's exact priority-override rule ("highest priority that sets an element wins; unset passes through").

The discipline that makes priority override safe here is **strict domain separation**:
- **Tier 1 (Chassis)** owns `Arcane, Physical, Dark, Holy` and baseline `Poison`.
- **Tier 2 (Mantles)** touch *only* `{Fire, Ice, Lightning}` plus `Miasmic`'s `Poison +100`.

Because no Mantle touches `Arcane, Physical, Dark, Holy`, and no Mantle sets a partial Poison value (like `+50` that would accidentally downgrade a Risen skeleton's `+100`), all **35 Chassis × Mantle pairings** compose with zero surprises. A Burned zombie (*Risen* + *Cinder-Born*) keeps Dark +75, Holy −50, Physical −25, and Poison +100 while flipping Fire to +100 and Ice to −50. An Ice Cube (*Mineral & Wrought* + *Rime-Bound*) keeps Lightning −50, Arcane +50, Physical +25, Holy +50, and Poison +100 while becoming Ice +100 and Fire −50.

## 5. Balance reasoning

- **Why the numbers are where they sit:**
  - **Physical stays modest (+25 on Mineral, +50 only on 0-armour Veil-Born)** because Physical also hits Minecraft/Apothic armour. Giving Mineral +50 on top of 10 armour would double-dip to 75% total reduction; +25 keeps Physical honest against stone while rewarding it hugely against unarmoured Fae-Kin (−50).
  - **Ice leans −25 rather than −50** (except against Cinder-Born's −50) because Ice spells naturally carry Chill/Slowness control. You trade raw burst for tempo against fast flyers and Veil mobs.
  - **Every element has real walls and real prey.** Arcane looks smooth against weather Mantles, which makes it tempting—until you walk into a Fae stronghold (+75) or Construct vault (+50). Dark eats the living wilds (Wildroot −50, Fae-Kin −25) and stalls on Risen (+75) and Veil (+50). Holy is Dark's mirror (wrecks Risen/Veil −50, stalls on Mineral/Fae +50). Poison hits Fleshborn, Wildroot, Veil-Born, Chitinous (−25), and Fae-Kin (−25), opting out only on Mineral, Risen, and Miasmic.
- **Mono-element player:** **Playable almost everywhere, inefficient in bad biomes.** Against a +75 check (say, Fire in Abyssal Chasm, or Arcane in a Fae fort), your spells still land, so a casual player never gets stranded—but a 60 HP enemy burns 4× the charges, emptying heavy spells fast. A Fire mage walking into a Cinder dungeon is the only true 100% brick, which one dual-element gem (adding Ice) or a single off-element slot solves cleanly.
- **Two-element player:** **The sweet spot.** Almost any non-redundant pair (Fire + Lightning, Ice + Physical, Arcane + Physical, Holy + Poison) covers every Chassis and Mantle with zero bricks and frequent −50 bonuses, while keeping 1–2 staff slots open for Blink, Ward, or utility and letting an Inscription focus on one core theme.
- **Generalist player:** **Rewards School Frames (Sorcery/Summoning) over elemental Inscriptions.** Carrying three elements lets you chase −50 weaknesses across mixed rooms and stretch Workhorse charges further, at the cost of lower peak damage per hit when fighting neutral Fleshborn bosses.
- **Dual-element gems:** Because a dual-element gem adds a second full hit (with a base-damage penalty), adding Ice to a Fire bolt turns a 0-damage brick against *Cinder-Born* into a 6-damage Ice hit (`ceil(4 × 1.5)`), making dual-element gems premier "all-weather insurance."
- **Party play & dungeons:** A dungeon built from layered kinds—say, *Risen* skeletons with *Tide-Bound* guards and a *Mineral* mini-boss—gives every party member a job without benching anyone. Even a builder-leaning friend with one comfortable staff contributes on adds while the specialist melts the +75 elites.
- **Difficulty layering & future M4 behaviours:** Adding a Mantle onto a Chassis narrows the list of unresisted elements without inflating health. For M4, *Mineral & Wrought* naturally wants a "shrug off light rapid hits" behaviour, *Fae-Kin* wants a "glamour decoy on spell hit," and *Veil-Born* wants a "blink after taking Physical."

## 6. What other systems have had to decide

- **The Immunity Wall (*Diablo II* Hell vs. *Path of Exile* / *DCSS*):** *Diablo II* put 100% immunities everywhere, stranding mono-element characters and forcing everyone into the same dual-element meta. *Path of Exile* caps normal monster resists at 75% so specialization bends under pressure rather than snapping. **This table sides with *Path of Exile*:** 75% is the standard hard wall, and 100% is reserved only for blindingly obvious visual immunities (fire monsters vs. Fire, rocks/skeletons vs. Poison).
- **The Unresisted Element Trap (*D&D 5e*'s Force damage):** When esoteric elements like Arcane or Holy have few counters, optimizers default to them and ignore the rest of the chart. **This table explicitly guards Arcane and Holy** with high-frequency pack kinds (Fae-Kin +75/+50, Mineral +50/+50) so no element is safe everywhere.
- **Rounding and small DoTs (Cantrip-specific):** Because Cantrip rounds damage *up*, +25% resistance reduces a 3-damage Poison pulse (`ceil(2.25) = 3`) by nothing at all. **This table uses ±50% as its real mechanical step** and puts Poison opt-outs at +100% rather than relying on +25% nibbles.
- **Priority-override leakage (layered template RPGs):** When templates overwrite fields instead of adding, a careless high-priority overlay silently weakens a base monster (e.g., an elemental template overwriting undead Poison immunity). **This table prevents leakage by architectural convention:** Chassis and Mantles write disjoint columns.

## 7. Risks and open questions

- **Risk — too polite for hardcore puzzle lovers:** If the author specifically wants a dungeon to *force* a player back to the workstation to rebuild their staff from scratch, 75% ceilings may be overcome by brute-forcing with extra draughts or out-of-combat workhorse refills.
- **Risk — priority-convention discipline:** Adding a future Mantle that touches `Dark` or `Holy` breaks the disjoint-column guarantee unless someone remembers to split Mantles into a third priority band.
- **Open question:** Should **Fleshborn** stay completely neutral (`0` across all eight), or take `-25` to Dark/Poison so living wildlife also rewards element choice?
- **Open question:** Are three elemental immunities (*Cinder*, *Rime*, *Storm* at +100) still too harsh for the pack's casual players, or should even those cap at +75 until elite dungeons?

---

# Table 2: The Compounding Crucible

## 1. Name and premise

**The Compounding Crucible** turns Cantrip's resistance chart into a **high-contrast build puzzle** in the spirit of *Shin Megami Tensei* and dual-typed tactical RPGs. It makes **one explicit ask of the engine**: creature kinds **add together** instead of overriding by priority, and weaknesses have **no −100% floor** (using the author's allowance for values past 100%).

Alone, every kind is crisp and balanced around a **zero-sum budget**; stacked in pairs or triples inside a dungeon, kinds combine into **over-capped immunities (+125% to +150%)** that shrug off a single shred debuff AND **shattering hyper-weaknesses (−100% to −150%)** that double or 2.5× your damage—making scouting, counter-staves, and dual-element gems feel electric.

## 2. The kinds

Every creature carries **1 to 3 kinds** whose numbers sum directly.

- **Vital:** warm-blooded beasts, dinosaurs, and mortal raiders; susceptible to toxins and dark curses, slightly steady against purifying light. *Examples:* Grizzly Bear (`alexsmobs:grizzly_bear`), Tremorsaurus (`alexscaves:tremorsaurus`), Vallumraptor (`alexscaves:vallumraptor`), Pillager (`minecraft:pillager`), Hoglin (`minecraft:hoglin`), Boar (`twilightforest:boar`), Troll (`twilightforest:troll`).
- **Verdant:** plants, fungi, and overgrown horrors; ignite fiercely and wither to shadow, but insulate lightning and shrug off light. *Examples:* Foliaath (`mowziesmobs:foliaath`), Bunfungus (`alexsmobs:bunfungus`), Mungus (`alexsmobs:mungus`), Pumpkin Warden (`biomeswevegone:pumpkin_warden`), Jungle Creeper (`creeperoverhaul:jungle_creeper`), Thicket & Verdant (`variantsandventures:thicket`, `verdant`, paired with *Cadaverous*).
- **Cadaverous:** skeletons, zombies, mummies, and bone horrors; drink dark magic, crumble under holy light and flame, opt out of poison. *Examples:* Zombie (`minecraft:zombie`), Skeleton (`minecraft:skeleton`), Wither Skeleton (`minecraft:wither_skeleton`), Skeleton Druid (`twilightforest:skeleton_druid`, + *Verdant*), Mummy (`rottencreatures:mummy`), Bone Serpent (`alexsmobs:bone_serpent`), Jungle Skeleton (`betternether:jungle_skeleton`).
- **Lithic:** stone-hided burrowers, crystal shells, and rock creatures; resist fire and ground lightning, crack to frost-wedging and runic Arcane, opt out of poison. *Examples:* Grottol (`mowziesmobs:grottol`), Rocky Roller (`alexsmobs:rocky_roller`), Shulker (`minecraft:shulker`), Sand Snapper (`yungscavebiomes:sand_snapper`), Dripstone Creeper (`creeperoverhaul:dripstone_creeper`, + *Verdant*).
- **Ironbound:** forged metal guardians and heavy-plated foes; cold iron deadens Arcane and blocks poison, while conducting Lightning fiercely and softening in Fire. *Examples:* Iron Golem (`minecraft:iron_golem`), Mine Guardian (`alexscaves:mine_guardian`, + *Tide-Sworn*), Deep One Knight (`alexscaves:deep_one_knight`, *Vital* + *Tide-Sworn* + *Ironbound*), Redcap Sapper (`twilightforest:redcap_sapper`, + *Glamoured*), Mimic (`artifacts:mimic`).
- **Glamoured:** fae, wisps, illusionists, and enchanted folk; completely shrug off raw Arcane, fold fast to Cold Iron (Physical) and Unseelie Dark. *Examples:* Redcap (`twilightforest:redcap`), Kobold (`twilightforest:kobold`), Mist Wolf (`twilightforest:mist_wolf`), Lantern (`mowziesmobs:lantern`), Vex (`minecraft:vex`), Evoker (`minecraft:evoker`), Witch (`minecraft:witch`), Allay (`minecraft:allay`).
- **Unmoored:** End dwellers, void beasts, and phased spirits; solid blows slip right through them, while Arcane bindings and Holy light tear them open. *Examples:* Enderman (`minecraft:enderman`), Shadow Walker (`betterend:shadow_walker`), Spectre (`alexsmobs:spectre`), Void Worm (`alexsmobs:void_worm`), Farseer (`alexsmobs:farseer`), Watcher & Forsaken (`alexscaves:watcher`, `forsaken`), Wraith (`twilightforest:wraith`, + *Cadaverous*), Phantom (`minecraft:phantom`, + *Cadaverous*).
- **Pyric:** creatures of flame, magma, and cinder. *Examples:* Blaze (`minecraft:blaze`, + *Unmoored*), Magma Cube (`minecraft:magma_cube`, + *Blighted*), Ghast (`minecraft:ghast`), Laviathan (`alexsmobs:laviathan`, + *Vital*), Dropbear (`alexsmobs:dropbear`, + *Vital*), Naga (`betternether:naga`), Burned (`rottencreatures:burned`, + *Cadaverous*), Crimson Forest Enderman (`endermanoverhaul:crimson_forest_enderman`, + *Unmoored*).
- **Glacial:** creatures of ice, rime, and snow. *Examples:* Polar Bear (`minecraft:polar_bear`, + *Vital*), Froststalker (`alexsmobs:froststalker`, + *Vital*), Ice Cube (`yungscavebiomes:ice_cube`), Stray (`minecraft:stray`, + *Cadaverous*), Frostbitten & Glacial Hunter (`rottencreatures:frostbitten`, `glacial_hunter`, + *Cadaverous*), Gelid (`variantsandventures:gelid`, + *Cadaverous*), Ice Spikes Enderman (`endermanoverhaul:ice_spikes_enderman`, + *Unmoored*).
- **Tide-Sworn:** deep-ocean, drenched, and trench dwellers. *Examples:* Deep One & Deep One Mage (`alexscaves:deep_one`, `deep_one_mage`, + *Vital*), Hullbreaker (`alexscaves:hullbreaker`, + *Vital*), Guardian (`minecraft:guardian`, + *Lithic*), Drowned (`minecraft:drowned`, + *Cadaverous*), Murk (`variantsandventures:murk`, + *Cadaverous*), Skelewag (`alexsmobs:skelewag`, + *Cadaverous*), Coral Enderman (`endermanoverhaul:coral_enderman`, + *Unmoored*).
- **Tempest:** creatures of wind, thunder, and charged skies. *Examples:* Breeze (`minecraft:breeze`), Guster (`alexsmobs:guster`), Sunbird (`alexsmobs:sunbird`, + *Vital*), Zap & Immortal (`rottencreatures:zap`, `immortal`, + *Cadaverous*), Hydrogen Jellyfish (`betternether:hydrogen_jellyfish`), Subterranodon (`alexscaves:subterranodon`, + *Vital*).
- **Blighted:** oozes, swamp-gas undead, and venomous horrors; opt out of poison, thrive in dark, flash-ignite to flame. *Examples:* Slime (`minecraft:slime`), End Slime (`betterend:end_slime`, + *Unmoored*), Bogged (`minecraft:bogged`, + *Cadaverous*), Swampy (`rottencreatures:swampy`, + *Cadaverous*), Cave Spider (`minecraft:cave_spider`, + *Vital*), Warped Mosco (`alexsmobs:warped_mosco`), Swamp Creeper (`creeperoverhaul:swamp_creeper`, + *Verdant*).

## 3. The grid

**Empty cell (`—`):** **0** (contributes nothing to the additive sum).

**Number scale:** Every kind follows a **zero-sum budget** (excluding abiotic `+100` Poison opt-outs, every row sums to between **−25 and +25**). `±25` nudges compound totals past breakpoints; `±50` is a clean trait that doubles to `±100` when paired; `±75` is a dominant polarity that pushes pairings into **±125% to ±150%**; `+100` is a pure elemental or Poison immunity that still yields smoothly if paired with an opposing flaw.

| Kind | Fir | Ice | Ltn | Arc | Phy | Drk | Hly | Psn |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| **Vital** | — | — | — | — | — | -25 | +25 | -25 |
| **Verdant** | -75 | -25 | +75 | +25 | — | -50 | +50 | +25 |
| **Cadaverous** | -50 | +50 | — | — | -25 | +75 | -75 | +100 |
| **Lithic** | +75 | -50 | +50 | -75 | +25 | — | — | +100 |
| **Ironbound** | -25 | +25 | -75 | +75 | +25 | — | — | +100 |
| **Glamoured** | — | — | — | +100 | -75 | -50 | +50 | -25 |
| **Unmoored** | — | -25 | — | -75 | +75 | +75 | -75 | +50 |
| **Pyric** | +100 | -75 | — | -25 | — | — | — | — |
| **Glacial** | -75 | +100 | — | — | -25 | — | — | — |
| **Tide-Sworn** | +75 | +25 | -75 | — | — | — | — | -25 |
| **Tempest** | — | -50 | +100 | -25 | — | -25 | — | — |
| **Blighted** | -50 | — | -25 | — | +25 | +50 | -25 | +100 |

## 4. How kinds combine — and the ask of the engine

**Ask of the engine (two small changes in resistance calculation):**
1. **Additive base kinds:** instead of taking the highest-priority kind that sets an element, a creature's base resistance for an element is its own creature-file override if set, else `element.default_resistance + sum(kind.resist[elem])` across all its kinds. (Priority is no longer needed for base math.)
2. **Uncapped storage, upper cap at 100 only when applying damage:** keep raw totals above `+100` (so a `−25` shred status cannot pierce a `+150` double-immunity, while `+100` still means 0 damage, never healing), and **remove the −100 lower clamp** so compound weaknesses like `−125` (`2.25×`) and `−150` (`2.5×`) work at full force.

**What this buys:** intuitive, emergent dual-typing without writing hundreds of bespoke creature overrides.
- **Wet metal conducts catastrophically:** `alexscaves:mine_guardian` (*Tide-Sworn* + *Ironbound*) sums to **Lightning −150%** (a 10-damage Lightning line hits for **25**!), Fire `+50%` (`+75 − 25`), Ice `+75%`, Arcane `+75%`, Poison `+100%`.
- **Frozen undead explode to fire:** `rottencreatures:frostbitten` (*Cadaverous* + *Glacial*) sums to **Fire −125%** (a 6-damage Fire bolt hits for **14**!), **Ice +150%** (over-capped immunity), Physical `−50%`, Holy `−75%`, Dark `+75%`, Poison `+100%`.
- **Burning undead cancel out naturally:** `rottencreatures:burned` (*Cadaverous* + *Pyric*) sums to **Fire +50%** (`−50 + 100`) instead of pure flame immunity—a burning corpse still chars, just slower—while keeping Ice `−25%` (`+50 − 75`), Holy `−75%`, Dark `+75%`.
- **Ghostly undead polarize completely:** `twilightforest:wraith` (*Cadaverous* + *Unmoored*) sums to **Dark +150%**, **Holy −150%**, **Poison +150%**, Arcane `−75%`, Physical `+50%` (`−25 + 75`), Fire `−50%`.
- **Armoured living knights stay slightly poisonable:** `alexscaves:deep_one_knight` (*Vital* + *Tide-Sworn* + *Ironbound*) sums Poison to `+50%` (`−25 − 25 + 100`), instead of Ironbound blindly granting total poison immunity to a living fish-warrior!

## 5. Balance reasoning

- **Why the zero-sum budget matters:** Under additive stacking, the classic danger is that a 3-kind boss stacks `+50` on everything and becomes invincible. Holding every row to `[−25, +25]` guarantees a mathematical invariant: **every wall a layered enemy erects tears open an equal or deeper fault line elsewhere.** Even a 3-kind boss has 2–3 immunities AND 2–3 devastating −100% to −150% weak points.
- **Mono-element player:** **High risk, high drama.** Walking into a dungeon aligned against your element hits real 100%+ brick walls. A pure mono-element staff survives only if it builds around **strong resistance-shred statuses** (which break +100, though not +150), carries **one dual-element gem** as a pressure valve, or brings a Physical summon. This table *intentionally* punishes trying to beat every dungeon with one unchanged staff.
- **Two-element player:** **The tactical core—and which pair you pick matters.** Because the eight elements form rough natural pairs, picking **orthogonal elements** (Fire + Lightning, Ice + Physical, Arcane + Fire, Holy + Lightning) gives astonishing coverage: almost every 2-kind enemy in the pack is neutral-to-−150% against at least one of your two elements. Picking **colliding elements** (Dark + Poison both stall on Cadaverous) is a real deckbuilding mistake you learn to avoid at the workstation.
- **Generalist player:** **The weakness hunter.** A 3- or 4-element staff with a Sorcery Frame trades raw inscription damage for **constant 1.75× to 2.5× multipliers**, cutting charge consumption in half across mixed dungeons—a huge deal for 3-to-5-charge Heavy spells that never recharge on time.
- **Dual-element gems:** Because adding a second element produces a second full hit, dual-element gems are both **anti-brick insurance** and **combo bombs**—hitting a *Cadaverous* + *Glacial* enemy with a Fire+Physical spell triggers −125% on Fire AND −50% on Physical in one cast.
- **Party play & dungeons:** This is the richest table for a **tailored dungeon crawl**. When the pack gates a prized spell behind an Abyssal or Forlorn dungeon, the party scouts the first room, reads the Jade tags, teleports back to the workstation, and tunes two complementary staves (say, one Arcane/Holy specialist and one Lightning/Fire specialist). Casual friends can simply run an all-purpose 2-element "safe pair" (Fire + Lightning or Physical + Arcane) and contribute well everywhere.
- **Difficulty layering & future M4 behaviours:** Layering a second or third kind onto dungeon elites is trivially easy for pack designers—slap *Glamoured* onto a *Lithic* guardian and suddenly Arcane cancels to `+25%`, Physical drops to `−50%`, and Fire/Lightning stay sharp. For M4, *Unmoored* wants projectile-phasing, *Ironbound* wants lightning-arc reflection to nearby allies, and *Blighted* wants a gas cloud on death.

## 6. What other systems have had to decide

- **Compound Dual-Typing (*Pokémon* & *Rift Wizard* modifiers):** *Pokémon* achieves massive tactical depth from just 18 types because dual-typing multiplies into 4× weaknesses and double resistances—making every monster a memorable puzzle. *Rift Wizard* layers modifier templates to scale difficulty without HP bloat. **This table adopts additive dual-typing** because Cantrip already sums percentages everywhere else (no hidden multiplications!).
- **Weaknesses as Economy (*Shin Megami Tensei / Persona* vs. *D&D 5e*):** *D&D 5e* barely uses vulnerabilities, reducing elements to "avoid the penalty." *SMT* makes hitting weaknesses the engine of turn economy. In Cantrip, **charges are the economy**: hitting −125% instead of 0% doubles how many rooms one Heavy spell bar clears. **This table puts weaknesses front and centre.**
- **Over-capped Immunity & Shred (*Path of Exile* / *Rift Wizard*):** When resistance-shred statuses exist, a simple 100% cap lets any tiny −10% debuff break a fire elemental's fire immunity. **Keeping raw totals >100% (e.g., +150%)** lets ordinary +100% immunities be cracked by dedicated shred builds while double-typed +150% walls hold firm.
- **Preventing Additive Invincibility (tabletop template systems like *Pathfinder* / *D&D 3.5e*):** Unbounded template stacking famously created monsters immune to every damage type. **This table solves it up front with the row-sum budget (`[−25, +25]`)**, making invincibility structurally impossible by construction.

## 7. Risks and open questions

- **Risk — explosive burst damage:** With −125% and −150% multipliers, a multi-bolt or dual-element gem could one-shot 60 HP elites unless spell/gem ceilings in the random-loadout test are checked against −150% targets (a 15-damage hit at −150% jumps to 38).
- **Risk — casual friction in the overworld:** A builder-track player wandering into an unfamiliar cave biome with a mono-element staff may hit a true 100% wall and feel forced back to base. (Mitigable by keeping overworld wildlife mostly single-kind *Vital* / *Verdant* and saving 2–3-kind layering for caves, Nether, End, and dungeons.)
- **Risk — Jade clutter on 3-kind creatures:** Three additive kinds can leave 6 or 7 non-zero numbers on one mob. Jade's display may want to show only values `≥ +50` and `≤ −50` by default (full list on sneak).
- **Open question:** Should the engine set a softer lower cap like **−150%** (2.5×) as a safety rail against stacking a −125% creature with a −50% vulnerability status (which would otherwise reach −175% / 2.75×), or leave weakness truly uncapped?

---

# Table 3: The Unravelling Court

## 1. Name and premise

**The Unravelling Court** throws out generic fantasy monster biology and sorts every creature by **its place in Faetouched's own folklore** (Seelie Summer, Unseelie Winter, Cold-Iron Wrought, Barrow-Dead, Old Wood, Deepstone, Thin-Veil, Mortal). The eight elements are **explicitly asymmetric**—each has a narrative job rather than sitting on a symmetric wheel.

Its mechanical twist is **one small ask of the engine**: supernatural and armoured kinds carry a **Cracked shift** that triggers automatically at **50% health or below**, shattering 1–2 resistances when a glamour breaks, a stone shell fractures, or a phantom is pinned to solid ground. Fighting tough enemies becomes a **two-beat rhythm**: open with a Workhorse spell that cracks their guard, then spend scarce Heavy charges into the exposed heart.

## 2. The kinds

Ordered by priority band: **base world (10)**, **courts & realms (15)**, **elemental extremes (20)**.

- **Mortal-Bred (P10):** earthly animals, dinosaurs, and unenchanted raiders; honest flesh with no veil to crack. *Examples:* Grizzly Bear (`alexsmobs:grizzly_bear`), Tiger (`alexsmobs:tiger`), Tremorsaurus (`alexscaves:tremorsaurus`), Grottoceratops (`alexscaves:grottoceratops`), Pillager (`minecraft:pillager`), Ravager (`minecraft:ravager`), Hoglin (`minecraft:hoglin`), Boar & Deer (`twilightforest:boar`, `deer`).
- **Old-Wood (P10):** sentient briars, fungal wardens, and mossy creepers; tough outer bark resists lightning and half of poison until split open. *Examples:* Foliaath (`mowziesmobs:foliaath`), Bunfungus (`alexsmobs:bunfungus`), Mungus (`alexsmobs:mungus`), Pumpkin Warden (`biomeswevegone:pumpkin_warden`), Creeper (`minecraft:creeper`), Dark Oak & Mushroom Creeper (`creeperoverhaul:dark_oak_creeper`, `mushroom_creeper`).
- **Barrow-Dead (P10):** cursed corpses and restless bone; cold, dark, and unpoisonable, their bindings unravel when battered past half. *Examples:* Zombie (`minecraft:zombie`), Skeleton (`minecraft:skeleton`), Wither Skeleton (`minecraft:wither_skeleton`), Stray (`minecraft:stray`), Skeleton Druid (`twilightforest:skeleton_druid`), Mummy (`rottencreatures:mummy`), Frostbitten (`rottencreatures:frostbitten`), Gelid & Verdant (`variantsandventures:gelid`, `verdant`), Bone Serpent (`alexsmobs:bone_serpent`).
- **Deepstone (P10):** crystal-crusted burrowers and earthen shells; turn aside fire, stone-blunts, and light until Lightning fractures the crust. *Examples:* Grottol (`mowziesmobs:grottol`), Rocky Roller (`alexsmobs:rocky_roller`), Shulker (`minecraft:shulker`), Sand Snapper (`yungscavebiomes:sand_snapper`), Dripstone Creeper (`creeperoverhaul:dripstone_creeper`).
- **Seelie-Touched (P15):** summer-court fae, wisps, and radiant tricksters; shining glamour turns Arcane and Holy aside until Cold Iron (Physical), Ice, or earthly Poison tears it away. *Examples:* Lantern (`mowziesmobs:lantern`), Allay (`minecraft:allay`), Quest Ram (`twilightforest:quest_ram`), Kobold (`twilightforest:kobold`), Sunbird (`alexsmobs:sunbird`), Flutter (`alexsmobs:flutter`), Witch & Evoker (`minecraft:witch`, `evoker`), plus future Seelie pack mobs.
- **Unseelie-Sworn (P15):** winter-court killers, dark-wood stalkers, and Nether border horrors; icy and steeped in dread until Fire or iron breaks their poise. *Examples:* Redcap & Redcap Sapper (`twilightforest:redcap`, `redcap_sapper`), Mist Wolf & Hostile Wolf (`twilightforest:mist_wolf`, `hostile_wolf`), Troll (`twilightforest:troll`), Froststalker (`alexsmobs:froststalker`), Dropbear (`alexsmobs:dropbear`), Forsaken & Watcher (`alexscaves:forsaken`, `watcher`), Naga (`betternether:naga`), Piglin Brute (`minecraft:piglin_brute`).
- **Wrought-Iron (P15):** forged metal constructs and iron-bound guardians (human-world cold iron made animate); deaden Arcane magic until Lightning buckles their plates. *Examples:* Iron Golem (`minecraft:iron_golem`), Mine Guardian (`alexscaves:mine_guardian`), Mimic (`artifacts:mimic`), plus future clockwork/war constructs.
- **Abyss-Drowned (P15):** trench folk, sea-beasts, and sunken dead; brine quenches flame and conducts lightning deeper once their scales tear. *Examples:* Deep One, Deep One Knight, Deep One Mage, Hullbreaker (`alexscaves:deep_one`, `deep_one_knight`, `deep_one_mage`, `hullbreaker`), Guardian & Elder Guardian (`minecraft:guardian`, `elder_guardian`), Drowned (`minecraft:drowned`, on Barrow-Dead), Murk (`variantsandventures:murk`, on Barrow-Dead), Skelewag (`alexsmobs:skelewag`, on Barrow-Dead), Cubozoa (`betterend:cubozoa`).
- **Thin-Veil (P15):** End dwellers, wind-spirits, and half-material ghosts where reality wears thin; Physical blows slip past until Arcane or Holy pins them solid. *Examples:* Enderman (`minecraft:enderman`), End Islands & Soulsand Valley Enderman (`endermanoverhaul:end_islands_enderman`, `soulsand_valley_enderman`), Shadow Walker (`betterend:shadow_walker`), Spectre (`alexsmobs:spectre`), Enderiophage (`alexsmobs:enderiophage`), Void Worm (`alexsmobs:void_worm`), Wraith (`twilightforest:wraith`), Phantom (`minecraft:phantom`), Breeze (`minecraft:breeze`), Guster (`alexsmobs:guster`).
- **Hearth-Cinder (P20):** pure magma and wildfire overlays; immune to flame, quenched to a brittle core by Ice. *Examples:* Blaze (`minecraft:blaze`, on Thin-Veil), Magma Cube (`minecraft:magma_cube`, on Deepstone), Ghast (`minecraft:ghast`), Laviathan (`alexsmobs:laviathan`), Skull (`betternether:skull`, on Barrow-Dead), Burned (`rottencreatures:burned`, on Barrow-Dead), Crimson Forest Enderman (`endermanoverhaul:crimson_forest_enderman`, on Thin-Veil).
- **Mire-Kin (P20):** bog-gas, slime, and venomous overlays; opt out of poison, rupture violently to flame and frost. *Examples:* Slime (`minecraft:slime`), End Slime (`betterend:end_slime`, on Thin-Veil), Bogged (`minecraft:bogged`, on Barrow-Dead), Swampy (`rottencreatures:swampy`, on Barrow-Dead), Cave Spider (`minecraft:cave_spider`), Warped Mosco & Warped Toad (`alexsmobs:warped_mosco`, `warped_toad`), Swamp Creeper (`creeperoverhaul:swamp_creeper`, on Old-Wood).

## 3. The grid

**Empty cell (`—`):** **unset** (passes through to lower-priority kind, else `0`).

**Number scale:** `±25` is a subtle lean; `±50` is a clear opener weakness or solid guard; `+75` is an **intact shell or glamour** explicitly inviting you to crack it rather than brute-force it; `+100` is true immunity (Poison opt-outs and Hearth-Cinder Fire). **Cracked shift** is a delta added to the creature's resistance while `health ≤ 50%` (the arrow shows the resulting value on a single-kind creature).

| Kind | Pri | Fir | Ice | Ltn | Arc | Phy | Drk | Hly | Psn | Cracked Shift (≤50% HP) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| **Mortal-Bred** | 10 | — | — | — | — | — | — | — | — | None |
| **Old-Wood** | 10 | -50 | — | +75 | — | — | -50 | +25 | +50 | Fir -50 (→ -100), Psn -50 (→ 0) |
| **Barrow-Dead** | 10 | -25 | +50 | — | — | — | +75 | -50 | +100 | Phy -50 (→ -50), Hly -50 (→ -100) |
| **Deepstone** | 10 | +75 | +25 | -50 | +25 | +50 | — | +50 | +100 | Phy -75 (→ -25), Ice -75 (→ -50) |
| **Seelie-Touched** | 15 | +50 | -50 | — | +75 | -50 | — | +50 | -25 | Arc -100 (→ -25), Drk -50 (→ -50) |
| **Unseelie-Sworn** | 15 | -50 | +75 | — | +50 | -25 | +75 | -50 | — | Hly -50 (→ -100), Arc -50 (→ 0) |
| **Wrought-Iron** | 15 | -25 | +50 | -75 | +75 | +25 | — | — | +100 | Fir -50 (→ -75), Arc -50 (→ +25) |
| **Abyss-Drowned** | 15 | +75 | +25 | -50 | — | — | — | — | — | Ltn -50 (→ -100), Drk -50 (→ -50) |
| **Thin-Veil** | 15 | — | -25 | +50 | -50 | +75 | +50 | -50 | +50 | Phy -100 (→ -25), Arc -50 (→ -100) |
| *Hearth-Cinder* | 20 | +100 | -75 | — | — | — | — | — | — | Phy -50 (→ -50), Ltn -50 (→ -50) |
| *Mire-Kin* | 20 | -50 | — | — | — | — | — | — | +100 | Fir -50 (→ -100), Ice -50 (→ -50) |

## 4. How kinds combine — and the ask of the engine

**Ask of the engine (one small feature in resistance lookup):**
- Add an optional **`bloodied_shift`** map (at most 2 elements) to creature kinds. While a living entity's health is `≤ 50%` of its maximum, those deltas are added to its resistance (after base lookup, alongside statuses). Crossing the 50% line triggers Qualia's resistance-display update once—so Jade updates and Qualia can fire a visible "cracked / glamour broken" tint or particle cue.

**How multiple kinds combine:**
- **Base resistances** keep Cantrip's exact **highest-priority wins ("set if unset")** rule. P20 overlays (*Hearth-Cinder*, *Mire-Kin*) touch only Fire/Ice/Poison, and *Abyss-Drowned* touches only Fire/Ice/Lightning, so stacking them on *Barrow-Dead*, *Old-Wood*, or *Thin-Veil* never clobbers soul/metaphysics resistances.
- **Cracked shift:** only the **highest-priority kind that defines a `bloodied_shift`** applies at ≤50% HP. That keeps every creature to at most **two shifting numbers**, preventing real-time mental overload. For example, a Bogged (*Barrow-Dead* P10 + *Mire-Kin* P20) starts at Fire −50, Ice +50, Dark +75, Holy −50, Poison +100; at half health *Mire-Kin*'s rupture triggers, pushing Fire to **−100%** and dropping Ice from `+50` to `0`.

## 5. Balance reasoning

- **Asymmetric element identities (why every number sits where it does):**
  - **Physical** is the **Cold-Iron Opener & Shatter Finisher**: cuts straight into intact Seelie (−50) and Unseelie (−25), bounces off Deepstone (+50) and Thin-Veil (+75) at first, then shatters them (−25 to −50) the instant their shell or veil cracks!
  - **Arcane** is the **Unravel Finisher**: stonewalled by intact Fae glamour (+75/+50) and Cold Iron (+75), then surges through once the glamour breaks (Seelie flips +75 → −25; Thin-Veil plunges to −100%).
  - **Poison** is the **Quiet Cracker**: works at 0% or −25% on Mortal, Seelie, Unseelie, and Abyssal enemies. A Poison zone ticks steadily in the background to grind tough targets down to the 50% crack line, letting you hold Heavy finisher charges until the shell breaks.
  - **Fire & Ice** embody the **Summer/Winter Courts** (Seelie vs. Unseelie) and crack crusts/bark/mire. **Lightning** cracks heavy mineral, iron, and sea-plate. **Holy & Dark** are executioners once courts or dead expose their hearts (−100% Holy on cracked Barrow/Unseelie; −50% Dark on cracked Seelie/Abyss).
- **Mono-element player:** **Always functional, rarely optimal.** Because no non-Fire element hits a 100% wall (outside Poison opt-outs), a mono-element player can fight anywhere—but feels the pacing gap: an Arcane mage struggles through the top half of a Seelie enemy's health bar before finally breaking through, while a Physical/Ice mage opens fast and finishes slowly. That nudges even mono-element players to carry one contrasting utility spell or dual-element gem!
- **Two-element player:** **The centerpiece of the table—Opener + Finisher.** You don't just pick "two coverage elements"; you pick a **Workhorse Opener** (fast, recharging out of combat, e.g., Ice or Physical or Lightning) to push tough enemies past 50%, paired with a **Heavy Finisher** (scarce charges, e.g., Arcane, Holy, or Fire) that cashes in when the Cracked shift fires. On a 60 HP *Deepstone* enemy, two Lightning lines (`15` each) fracture the shell at 30 HP; then Ice jumps from `6` to `11` and Physical minions jump from `2` to `5`.
- **Generalist player:** **Strong solo rhythm.** A 3- or 4-element staff can execute the two-beat dance against every Court and biome without returning to the workstation, trading single-theme Inscription damage for crisp phase execution and high charge efficiency.
- **Dual-element gems:** Shines uniquely here—a single spell carrying both an Opener element and a Finisher element (e.g., Physical + Arcane on a bolt) smoothly hands off its own damage across the 50% threshold!
- **Party play & dungeons:** **Built for co-op synergy.** One player (even a casual friend with a simple Physical/Poison/Ice staff or a Better Combat sword!) acts as the **Breaker** who cracks glamours and stone shells; the second player acts as the **Executioner** dropping Heavy Arcane/Holy/Fire spells on every cracked target. A Seelie dungeon asks for Cold Iron/Ice openers and Dark/Arcane closers; an Unseelie/Nether fortress flips that to Fire openers and Holy closers.
- **What happens on weak swarm mobs:** On 12–20 HP enemies, one spell often kills or cracks them immediately—which is a feature, not a bug. Trash swarms stay snappy (one AOE cracks them, the next sweeps them), while 40–100+ HP elites, guardians, and dungeon bosses deliver the full two-phase dance.
- **Difficulty layering & future M4 behaviours:** Dungeons layer Court kinds (P15) with Elemental overlays (P20) and mixed roles (e.g., *Deepstone* frontliners shielding *Seelie-Touched* casters). For M4, the 50% Cracked threshold is an instant hook for phase behaviours—*Thin-Veil* stops teleporting once pinned, *Seelie-Touched* drops invisibility when glamour shatters, *Wrought-Iron* vents steam when overheated.

## 6. What other systems have had to decide

- **Part-Breaking & Guard-Cracking (*Monster Hunter* / *Divinity: Original Sin 2* / *Octopath Traveler*):** *Divinity: OS2*'s physical/magical armour bars notoriously punished mixed parties (forcing everyone into one damage type). *Monster Hunter* and *Octopath* avoid that trap by letting **one damage type crack open a vulnerability for another**. **This table takes the *Monster Hunter* lesson:** cracking a glamour or shell *opens* the door for teammates and secondary spells instead of isolating them.
- **Linking Damage Types to Resource Tempo (Cantrip's hybrid charges):** Most RPGs treat resistances as a flat DPS multiplier. Because Cantrip splits spells into regenerating **Workhorse** charges and scarce **Heavy** charges, **a 50% HP threshold gives players a tactical reason to hold Heavy charges** instead of dumping them on tick 1.
- **Symmetric Wheel vs. Diegetic Folklore (*Pokémon* vs. *Witcher* / tabletop *Ars Magica*):** Symmetric wheels are tidy on spreadsheets but feel abstract in a story-driven world. **This table anchors every resistance in Faetouched's world rules** (Cold Iron hurts Fae, Summer resists Fire, Winter resists Ice, Iron deadens Magic)—so a player who knows the story can guess half the table without opening a wiki.
- **Real-time readability vs. state complexity:** Dynamic resistances fail in real time if players can't see when the shift happened. **Restricting every creature to one threshold (50% HP), at most 2 shifting elements, and a Qualia visual cue** keeps the state readable at a glance.

## 7. Risks and open questions

- **Risk — one-shot bypass:** Late-game high-damage loadouts or stacked triggers might one-shot a 50 HP mob straight from 100% to 0%, skipping the Cracked mechanic on mid-tier enemies. (Healthy on trash, undesirable on mini-bosses—bosses may need higher HP or Wards to guarantee the phase transition.)
- **Risk — healing edge case:** If a mob heals back above 50% HP (like `rottencreatures:immortal` or a healer mob), does its shell/glamour **mend** (pure state check: `hp <= 50%`), or stay permanently cracked once broken? Pure state check is simpler in code and makes stopping enemy healing meaningful, while permanent-crack feels better for shattered shells.
- **Risk — engine coupling for Qualia sync:** Crossing 50% HP must check for threshold transitions on heal/hurt without spamming Qualia reconciles every tick (only fire on the boolean flip `wasBloodied != isBloodied`).
- **Open question:** Should **Mortal-Bred** beasts stay shiftless (clean baseline for casual exploration), or should big predators (*Tremorsaurus*, *Grizzly Bear*) get a "Cornered" shift too?
- **Open question:** Does the author want **melee weapons** (Better Combat swords, especially bog iron vs. cold steel!) to count as Physical openers that crack Fae glamour, bridging martial and magic play in co-op? (Since the threshold is pure HP ≤ 50%, any sword hit already cracks the glamour for your mage friend automatically!)

---

# Comparison

| Axis | 1. The Naturalist's Ledger | 2. The Compounding Crucible | 3. The Unravelling Court |
|---|---|---|---|
| **Core hook** | Clean 2-tier Chassis × Mantle layering; gentle-to-firm ceilings | Additive dual-typing with >100% walls & −150% hyper-weaknesses | Faerie-folklore asymmetry + 50% HP Cracked opener/finisher dance |
| **Engine ask** | **None** (100% native today) | **Medium** (additive base kinds + drop −100% clamp) | **Small** (`bloodied_shift` at ≤50% HP + boolean-flip Qualia sync) |
| **Best at** | Frictionless open-world sandbox, zero surprise bricks, rock-solid balance for mixed skill levels | Deep *Rift Wizard* / *SMT* dungeon puzzles, rewarding scouting, counter-builds & shred statuses | Marrying Cantrip's Workhorse/Heavy charge economy, co-op teamwork, and Faetouched's folklore |
| **Worst at** | Forcing dramatic staff rebuilds before a tough dungeon (75% ceilings can be muscled through) | Casual wandering (100%+ bricks punish an unprepared staff) and burst-ceiling safety | Low-HP trash fights (1-hit kills bypass the 50% crack) and Jade clarity if visuals aren't strong |
| **Mono-element feel** | Taxed on charges, rarely stuck | Hard-checked; needs dual-element gem, shred, or summon | Lopsided across the two halves of a fight; nudged to pair a secondary |
| **4-spell staff design** | 1–2 main spells + 1 coverage + utility | Tight orthogonal element pair + anti-brick gem | Workhorse Opener + Heavy Finisher + utility |

## Optional recommendation

- If you want Cantrip's **closest spiritual match to Rift Wizard's build-puzzle bite**—where a dungeon truly forces you back to the workstation to solve its locks—take **Table 2 (The Compounding Crucible)**, and keep overworld wildlife mostly single-kind so casual exploration stays welcoming while dungeons stack 2–3 kinds.
- If you want **the strongest synergy with Faetouched's folklore, co-op play (friends + builder/melee partner), and the Workhorse/Heavy charge split**, take **Table 3 (The Unravelling Court)**—it asks very little of the engine and turns every tough fight into a memorable two-beat rhythm without ever bricking a solo explorer.
- **Table 1 (The Naturalist's Ledger)** is the **zero-risk baseline**: if you want to ship M2a/M2b immediately with zero engine changes and test how real-time casting feels first, Table 1 works out of the box—and its exact Chassis/Mantle data cleanly upgrades into either Table 2 or Table 3 later if playtests want sharper teeth.

---

## Direction

- **Voice & layout:** Plain, punchy, phone-readable prose—short paragraphs, bold lead-ins, compact 8-column grids (`Fir / Ice / Ltn / Arc / Phy / Drk / Hly / Psn`), and explicit number scales up front so every single cell traces straight back to design intent rather than guesswork.
- **Three genuinely divergent architectures:** Rather than varying numbers on one taxonomy, I gave each table a distinct mechanical engine stance, game-design lineage, and player loop:
  1. *The Naturalist's Ledger* — zero engine asks, exploiting priority override via disjoint Chassis/Mantle columns (*Path of Exile* / *DCSS* soft ceilings).
  2. *The Compounding Crucible* — additive kind stacking + uncapped weakness with a strict row-sum invariant (*Pokémon* / *SMT* / *Rift Wizard* lock-and-key puzzles).
  3. *The Unravelling Court* — Faetouched-native folklore taxonomy with asymmetric element roles and a 50% HP `bloodied_shift` that links resistance math directly to Cantrip's Workhorse/Heavy charge split and co-op play (*Monster Hunter* / *Octopath* shell-breaking).
- **Grounded in pack reality:** Every creature example was verified against [entity_type.txt](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/reference/dumps/entity_type.txt) and filtered by active pack decisions—using only the kept Twilight Forest shortlist and Mowzie's trio from [0011-fae-and-fantasy-mobs.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/decisions/0011-fae-and-fantasy-mobs.md) and the three active Alex's Caves biomes from [alexscaves.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/mods/alexscaves.md), avoiding all disabled biomes and bosses. No names or lists were taken from [2026-12-11-rift-wizard-mechanics.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/reference/research/2026-12-11-rift-wizard-mechanics.md).
- **Facts invented / assumed:**
  - Referred to future pack-crafted EntityJS fae retainers and Stage 3–4 clockwork/war constructs as natural future homes for *Seelie-Touched* and *Wrought-Iron* in Table 3 (consistent with [vision.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/design/vision.md) and [suite-magic.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/proposals/suite-magic.md), not yet built).
  - Treated `minecraft:creeper` (and biome creepers) as plant/moss-based under *Wildroot* / *Verdant* / *Old-Wood*, and `minecraft:blaze` as an animated elemental/spirit construct for multi-kind examples.
  - Suggested an optional Jade sneak-to-expand threshold (`≥ +50` / `≤ −50`) as a UX mitigation in Table 2's risks, and sketched candidate M4 behaviours per kind as invited by the brief.

## Summary

Designed three structurally distinct creature-kind resistance tables for Cantrip using verified active mobs from [entity_type.txt](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/reference/dumps/entity_type.txt), all original terminology, `0` default Poison with opt-outs, Physical/armour accounting, and explicit balance reasoning tied to Cantrip's four-spell staff, dual-element hits, upward rounding, and hybrid charge economy:

1. **The Naturalist's Ledger:** zero engine asks; orthogonal priority-10 Chassis × priority-20 Mantle layers with forgiving −50% to +75% ceilings.
2. **The Compounding Crucible:** asks for additive kind stacking and no −100% clamp; zero-sum row budgets produce −150% hyper-weaknesses and +150% over-capped immunities without invincible bricks.
3. **The Unravelling Court:** asks for an optional 50% HP `bloodied_shift`; folklore-first asymmetric elements turn tough fights into Workhorse-opener / Heavy-finisher two-beat dances.

**Problems hit:** Two `node tools/jar.js grep` lookups failed (exit 1) because I passed mod IDs (`biomeswevegone`, `regions_unexplored`) instead of jar filename prefixes (`Oh-The-Biomes`, `regions-unexplored`); read [biomeswevegone.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/mods/biomeswevegone.md) and [regions_unexplored.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/mods/regions_unexplored.md) instead and excluded unconfirmed mobs from examples.
