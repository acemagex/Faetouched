# Systems suite proposal (Gemini Neon XHigh, 2026-11-30)

The unedited reply of the `node tools/agy.js creative writer` run of 2026-11-30 on the shared systems-suite brief. A research note, not a decision.

## Work

### Guiding Thesis: Biographical Craft and Conditional Magic

Vanilla equipment forgets everything that happened to it the moment it leaves a crafting grid, and vanilla enchanting replaces craft with arithmetic. Faetouched is a story about an **engineer stranded in a fae realm**: a world where physical materials obey real craft physics (grain, temper, moisture, gas atmosphere, corrosion) while magic obeys folklore (names, thresholds, literal bargains, and obligations).

Everything below follows one shared spine:

1. **Matter carries physical memory (qualia), capped to stay playable.** Stackable intermediates carry at most two discrete axes (maximum 9 variants per material, matching Textiles). Richer combinations live only on unstackable parts and finished assemblies.
2. **Geometry determines function; materials determine survival, feel, and affinity.** Instead of a stat spreadsheet, a tool's *shape* decides what it does, its *metal and wood* decide how it endures and handles, its *textile lining or wrap* protects the wielder and carries magic dye effects, and its *Charter* grants rule-breaking behaviours tied to a vow.
3. **Every system joins at the seams.** Textiles, metals, carpentry, alchemy, enchanting, equipment building, and repair are designed so that none of them reaches its peak without at least two others.
4. **The cozy-builder audience is honoured, never gated.** Every decorative block, building finish, and basic survival tool remains craftable without automation or spreadsheets. Meanwhile, the systems give a builder new decorative textures, cozy domestic benefits, and a valued social role on the server.

---

### 1. Enchanting: Replacing Vanilla Enchanting

Vanilla enchanting fails Faetouched twice: its effects are mostly arithmetic ("more damage, faster dig, infinite durability"), and its loop (XP farming + book rerolling) has nothing to do with an engineer bargaining with a fae realm. Below are three genuinely distinct literary replacements.

#### Comparison of Directions

| Dimension | A. Geasa & True-Name Charters *(Pick)* | B. Deed-Stamping & Plausible Forgery | C. Acoustic Attunement & Bell-Harmonics |
|---|---|---|---|
| **Sources** | Irish *geasa* (*Táin Bó Cúailnge*); Le Guin's *Earthsea* true names; Susanna Clarke's *Jonathan Strange & Mr Norrell* fae pacts | Brandon Sanderson's *The Emperor's Soul* (Soulstamping); Patrick Rothfuss's *Sympathy*; Norse named saga blades (*Tyrfing*, *Skofnung*) | Garth Nix's *Sabriel* (the Seven Bells); Tolkien's *Ainulindalë*; historical European bell-founding |
| **Core loop** | Bind a **Clause** (a tool-specific verb or rule-break) paired with a **Geas** (a literal behavioural vow) at a real world threshold | Accumulate real world deeds on a tool's ledger, then carve a Seal that turns a deed—or a *plausible material lie*—into a function | Strike a resonant tool on a Tuning Frame with a bell-standard so it gains an overtone ability triggered by rhythm or pitch |
| **Main decision** | Which vow fits my playstyle and expedition—and do I build a threshold site for it? | Earn the deed in the world, or forge a plausible lie and match the tool's materials so it holds? | Balance resonance (bell bronze, tonewood) against damping (lead, felt) for loud power vs stealth |
| **Failure & recovery** | Breaking the Geas makes the tool **Oath-Broken** (Clause silenced, frost/crack visual) until a brief, thematic **Atonement** | Material mismatch causes **Slippage** (seal peels off after days or vents waste heat/gas) until rebuilt to match the story | Impacts and damp **detune** the tool so it rings false (alerting mobs/sculk) until retuned to a base master-bell |
| **World presence** | Charter Lecterns on stream bridges and doorways, hanging Jacquard rune-ribbons, untouched seventh-row tithe crops | Stamp-carving benches, racks of stone seals, tools hung outside in storms to earn deeds | Hanging chimes, bell towers, wool-lined acoustic rooms, tuning forks echoing via Sound Physics Remastered |
| **Joins** | Tailor (Jacquard Clause ribbons), Alchemist (Charter inks), Carpenter (threshold lintels/rowan posts), Metallurgist (cold-iron vs fae-metal affinity) | Metallurgist & Carpenter (material plausibility), Alchemist (etching acids & ink), Repair (wrong part invalidates the history) | Metallurgist (bell bronze, lead), Carpenter (spruce/maple tonewood), Tailor (felt damping), Gases (sculk frequencies) |
| **Builder audience** | Zero curses on normal tools; decorative threshold arches/ribbons; optional cosy "Hearth Charters" for landscaping | Passive deeds build quietly during normal play; Forgery stays completely optional | Wind chimes and pretty musical workshops; untuned tools behave normally |

#### Direction A: Geasa & True-Name Charters (In Detail)

A tool never gets "+20% mining speed." It receives a **True Name** and a **Charter** composed of two halves: a **Clause** (a bespoke function unique to that tool class) and a **Geas** (a behavioural rule the bearer must keep).

Illustrative tool-specific Clauses and Geasa:
- **Seam-Pick — *The Bedding-Plane Clause*:** Right-clicking a rock face sends a resonant pulse that outlines nearby cavities or ore veins along the same stratum, or cleaves an entire connected seam of brittle ore in one clean strike without shattering surrounding stone. **Geas:** *Never strike living wood with this head, and never swing it beneath open sky at noon.*
- **Felling Axe — *The Coppicer's Clause*:** Felling a Dynamic Tree leaves a living coppice stool that sprouts a straight-grained polewood shoot rapidly, or peels intact bark sheets without bruising sapwood. **Geas:** *Always plant a seed or leave a grain offering before taking a third tree in one day.*
- **Spade — *The Barrow-Digger's Clause*:** Excavates mud, peat, and bog-ore cleanly without letting adjacent water flood the cut for several seconds (invaluable in swamps and when digging dry air-pockets beneath Fae Clams). **Geas:** *Never turn earth beneath a new moon.*
- **Sword / Polearm — *The Threshold-Keeper's Clause*:** Sneak-right-clicking draws a brief chalk boundary that fae and raiders cannot cross until you step across it; timed Better Combat parries strip a mob's glamour. **Geas:** *Never strike an unaware creature from behind.*
- **Sickle / Hoe — *The Tithe-Reaper's Clause*:** Harvests crops into intact layered sheaves without breaking AgriCraft sticks and preserves dawn-volatile herbs. **Geas:** *Always leave every seventh harvested tile standing as the fae tithe.*
- **Shears — *The Unraveller's Clause*:** Unpicks worn or ruined garments cleanly back into their intact Jacquard rune thread and salvageable lining instead of rags. **Geas:** *Never shear a living animal with these blades.*
- **Shield / Cuirass — *The Hearth-Guest's Clause*:** Standing still beneath a roof or beside hearth-light hides you from wandering monsters; blocking a telegraphed blow reflects stagger back onto the attacker. **Geas:** *Never eat raw flesh while sworn to this harness.*

**Minute-to-minute ritual:** Binding happens at a **Charter Lectern** placed on a genuine **liminal threshold** matching the Clause (a bridge over running water, a doorway between roofed interior and open sky, a crossroads, or a moonlit clearing). You place the assembled tool on the lectern, drape a **Jacquard Rune Ribbon** (Tailor — defines the Clause) beside it, supply an **Alchemical Charter Ink** (Alchemist), and set a **Witness Token** tied to the Geas (cold-iron nails, a silver bell, a rowan sprig). The lectern validates the world conditions (threshold, moon/time, nearby gas, and whether the tool's materials accept fae magic or cold-iron counter-charters) and seals the True Name.

**Failure and recovery:** Breaking a Geas triggers one tactile warning tremor ("The oath strains") on minor slips; a deliberate or repeated breach turns the piece **Oath-Broken**. Its Clause falls silent and pale frost or hairline tarnish coats the model, though the tool still functions physically as a mundane implement. Recovery is never an XP tax—it is a short, specific **Atonement** (submerge the blade in running water at dusk, leave the unpaid tithe bundle at a boundary stone, re-tie a fresh Jacquard ribbon).

#### Direction B: Deed-Stamping & Plausible Forgery (Summary)

Inspired by Sanderson's *The Emperor's Soul*, every crafted tool keeps a quiet ledger of real craft and world facts (quench medium, storm exposure, biome of first blood). An Enchanter carves a **History Seal** to turn a real past event into an active ability—or writes a **Forged History** ("grown in a thunder-struck oak") that grants an ability the tool never earned. Forged histories check **material plausibility** against metal qualia and wood species; an implausible lie peels off after a few days and vents waste gas unless you re-haft or inlay the tool to make the story physically credible.

#### Direction C: Acoustic Attunement & Bell-Harmonics (Summary)

Inspired by Garth Nix's *Sabriel* and bell-founding, tools are tuned on a **Monochord / Tuning Frame** against a master bell or tuning fork charged by world sounds and gas reactions (using the gas engine's existing sculk vibration frequencies). Resonant materials (bell bronze, seasoned spruce) carry clear active overtones (shattering crystal geodes cleanly, interrupting mob wind-ups with a harsh cold-iron clang), while dense/damped materials (lead, fulled felt) suppress sound physics and sculk detection. Hard impacts and damp air gradually detune the piece until it rings false and attracts mobs, demanding retuning.

#### Pick: Direction A (Geasa & True-Name Charters), Borrowing Direction B's Craft-Provenance Compatibility

**Why A wins:** It turns the pack's central narrative (an engineer bound by fae bargains until Stage 4's release) directly into the gear mechanic. Clauses guarantee zero number-go-up creep; Geasa generate genuine social stories among friends ("I can't chop that tree with this axe—I haven't paid my rowan tithe"). Adding B's craft-provenance check (e.g., Moonwater-quenched silver accepts Seelie Clauses easily; Human-Salvage cold iron accepts anti-fae Ward-Bindings while resisting glamour Clauses) rewards good metallurgy and carpentry without turning play into grindy kill-count checklists.

**Why B and C lose:** Pure B risks feeling like hidden achievement grinding ("go kill 30 mobs in thunder so my sword qualifies"). Pure C punishes players who play with low audio or muted sound, and repetitive pitch-retuning on mundane tools wears thin faster than occasional narrative Atonements. (Harmonic mechanics survive in a better home under Experience Mod #2.)

#### Disposition of Vanilla Enchanting & Installed Mods

| Existing Element / Mod | Disposition | Reason |
|---|---|---|
| **Vanilla Enchanting Table** | Disabled (recipe removed, hidden in EMI) | Replaced by the Threshold Charter Lectern |
| **Enchanted Books & Loot Enchantments** | Stripped from chest/mob loot tables via NeoForge Global Loot Modifiers / KubeJS | Replaced in dungeon/structure loot by **Tattered Writs** (discoverable Clause patterns) and rare **Antique Chartered Heirlooms** carrying weird pre-existing Geasa |
| **Anvil Combining** | Removed (see Section 3) | No book-stacking or XP prior-work arithmetic |
| **Villager Trades** | Already removed by installed **No Villager Trades** | Keeps librarian exploits completely absent |
| **Mending Rework** & **Mending + Infinity** | **Remove / disable both** | Only exist to patch vanilla Mending and anvil XP costs, both retired |
| **Enchantment Descriptions** & **EMI Enchanting** | **Remove / disable both** | Read only vanilla's enchantment registry and would clutter EMI with dead mechanics; replaced by our library mod's EMI plugin + Tooltip Overhaul |
| **Modest Magic** | **Keep & repurpose** (disable its vanilla enchanting & tablet-smithing recipes; keep Altar + Pedestals for Exaltation & optional summoning) | Note verified quirk (`processing-techniques.md`): Modest Magic's altar triggers on rising redstone signals, bypassing right-click script gates—so the **Charter Lectern** itself should be a dedicated library-mod block that enforces threshold conditions natively |

**What the Enchanter profession becomes:** The **Scrivener of Names & Oaths**. They decode fae grammar, formulate Charter inks with the Alchemist, commission Jacquard Clause ribbons from the Tailor, build calibrated threshold sites with the Carpenter, bind True Names to finished assemblies, and perform **Oath Transfers** (lifting a Charter cleanly off a retired heirloom onto a successor piece without snapping the vow).

#### Cost & Discoverability

- **Cost:** **Few weeks (2–3 weeks)** on top of `faetouched_core` (Section 7). Charter definitions (Clause ID, Geas trigger, Atonement rule, material affinities, threshold predicates) are **100% datapack JSON**; Java handles the Charter Lectern block/renderer, the event listeners for each Clause verb and Geas trigger (~12–15 reusable predicate/action primitives, scripted further in KubeJS), and the EMI/tooltip display. **Riskiest unknown:** Designing Geas triggers so accidental misclicks feel fair (needs a 1-strike grace warning and clear audio/visual telegraph before Oath-Break).
- **Discoverability (Pillar 5):** Every Charter has a dedicated **EMI Charter tab** showing the required Jacquard ribbon, ink, witness token, threshold condition icon (e.g., *Over Flowing Water*, *Twilight*), Clause description, Geas rule, and Atonement steps. **Ponder scenes** (via installed Ponder for KubeJS) demonstrate placing a lectern on a valid bridge/doorway threshold. Hovering any Chartered tool shows its True Name, Clause, Geas status (*Sworn* / *Strained* / *Oath-Broken*), and Atonement cue in Tooltip Overhaul.

---

### 2. Metal Qualia

Textiles proves that rich craft variety belongs in **discrete data on a small set of items**, not a registry explosion. Metals need the same tactile variability, grounded in real metallurgy and folklore while staying strictly disciplined on stack fragmentation.

#### Comparison of Directions

| Dimension | A. Phase-Locked Four-Axis Metallurgy *(Pick)* | B. Lineage & Reforge Provenance | C. Alchemical Three-Humour Metals |
|---|---|---|---|
| **Sources** | Japanese *tatara* bloom sorting; medieval pattern-welding; Theophilus's *De Diversis Artibus* (c. 1125) quench recipes; real hardness-vs-toughness physics | Tolkien (*Narsil → Andúril*); historical shrine-nail swordsmithing (*wakugi*); Roman *spolia*; Viking *Ulfberht* recycling | Paracelsus's *Tria Prima* (Salt, Sulfur, Mercury) applied to metals; classical red-short / cold-short smithing flaws |
| **Axes carried** | **Ingots/Billets:** Purity (3) × Temper (3). **Forged Parts:** + Grain (3) + Quench-Infusion (1 tag) + Origin (1 tag) | Purity (3) + Origin (4) + Multi-generation Lineage (up to 3 prior item forms) | Purity (3) + Ternary Humour state (7 named leans) |
| **Core tension** | Real metallurgical trade-off: **Hard vs Tough**, plus thermal timing windows and quench-medium selection | Deciding which retired heirlooms or human-world trinkets to sacrifice into a crucible to pass down traits | Shifting a metal's internal balance with fluxes and quicksilver without triggering red-short/cold-short failure |
| **Automation fit** | **Excellent:** feeds directly into Create, MBD2, Gases, and the pack's 44 processing techniques | **Poor at factory scale:** unique ancestral histories fight Factorio-style bulk lines and fragment storage | **Good**, but conceptually blurs Metallurgist into Alchemist |
| **Stack cap** | Hard cap of **9 variants (3×3)** on stackable ingots/billets; extra axes live only on unstackable parts | Unbounded unless heavily truncated | 21 variants on ingots (too noisy for chests) |

#### Pick: Direction A (Phase-Locked Four-Axis Metallurgy), Plus a Single Origin Flag from Direction B

**Where to stop—and why:** **Stop at two axes on stackable items (3 × 3 = 9 states, identical to Textiles) and add the remaining axes only when the metal becomes an unstackable forged head, plate, or precision component.** Going past 9 variants on stackable ingots clogs Create vaults, Sophisticated Backpacks, and EMI; phase-locking gives massive emergent depth on finished gear with zero storage misery.

| Axis | Lives On | Discrete Values | How the Player Causes It | How It Is Measured | How It Feels Later |
|---|---|---|---|---|---|
| **1. Purity** | Ingots, billets, parts | *Bloom/Slaggy* · *Refined* · *Assayed/Star-Pure* | Roasting (vents *reek*), slag hammering, cupellation on absorbent beds, tatara core sorting | **Assaying Touchstone** (streak + drop of vitriol reveals hidden slag); rough blooms visually show speckles | Controls wear rate, machine shaft reliability (slaggy shafts jam/spark at high RPM), and Charter capacity |
| **2. Temper** | Billets, parts | *Annealed (Soft)* · *Spring-Tempered* · *High-Carbon (Hard)* | Sealed cementation chests, CO2-blanketed annealing beds, cold-hammering (work-hardening) | **Grindstone Spark Test** (holding metal to a spinning wheel throws orange trails, yellow bursts, or white starbursts) | **Not a linear upgrade:** *Annealed* can be drawn into wire/leaf without snapping; *Spring* absorbs parry shock & powers clockwork springs; *Hard* holds a keen edge & pierces armour (Apothic attribute) but chips on misuse |
| **3. Grain** | Unstackable parts only | *Cast* · *Forged* · *Pattern-Welded* | Ice/loam casting vs hammering vs sequenced-assembly folding of two metals + acid etch | **Alchemical Etching** reveals banded pattern; Jade & tooltip show structure | *Cast* is cheap & makes intricate bells/housings but snaps under shock; *Forged* flexes; *Pattern-Welded* marries two metals (e.g., bog-iron resilience + cold-iron edge!) |
| **4. Quench-Infusion** | Unstackable parts only | *None* · *Water* · *Oil* · *Brine* · *Rime* · *Moonwater* · *Glimmermist* · *Vitriol* | Spout-quenching or dunking a glowing hot part within seconds before it cools (bursts *steam*) | Visible surface patina/sheen (oil-black, rime-frost, moon-silver) + tooltip | Genuine behaviour: *Rime-quenched* throws **no sparks in firedamp mines** and chills foes; *Oil-quenched* resists impact fatigue; *Moonwater* allows fae Charters even on iron alloys; *Brine* cuts keenest but chips faster |
| **5. Origin** *(1 lightweight flag)* | Raw ores & finished parts | *Bog-Born* · *Deep-Vein* · *Human-Salvage* · *Meteoric* · *Reforged* | Where the ore was gathered, bought from the Merchant, or recycled from a retired heirloom | Assay bench / innate provenance icon | Governs folklore rules: *Bog-Born* resists swamp rust and is fae-tolerated; *Human-Salvage* carries potent anti-fae cold-iron bite; *Reforged* preserves Charter discount from a retired heirloom |

**Minute-to-minute play:** You smell sulfur (*reek*) venting from your roasting hoods, haul a glowing steel billet off the hearth, pause to anneal it under a floor-blanket of carbon dioxide so your wire-draw plates won't snap it, then forge a blade blank and sprint it under a Spout of rime-chilled moonwater before it cools dull red—sending a plume of steam up to the rafters.

**Failure and recovery:**
- Quenching a *Bloom/Slaggy* billet in cold brine causes a **Quench-Crack** (shatters into usable scrap or produces a *Flawed* head that chips immediately until forge-welded with flux).
- Trying to press or wire-draw *High-Carbon* metal without annealing snaps the piece into scrap wire.
- Missing the hot quench window leaves the part *Annealed*—no loss, just reheat and try again.

**World presence:** Slag heaps beside bloomeries, fume hoods ducting *reek* over water scrubbers into vitriol, low basins blanketed with sinking carbon dioxide as annealing beds, spout quench-rigs venting steam plumes, a grindstone spark-test bench, and an Assaying table with touchstones.

**Second audience (fiance):** Plain smelted ingots default to *Refined / Annealed* and craft every decorative block, lantern, railing, and basic tool normally—she never has to touch a touchstone or a CO2 bed unless she wants to watch sparks fly on the grindstone.

#### Cost & Discoverability

- **Cost:** **2 weeks** (data-driven qualia definitions in JSON via `faetouched_core`; Create/MBD2 component propagation handled by the library mod; Java hooks for the Grindstone Spark Test particle effect, hot-billet cooling timer, and firedamp spark suppression on Rime-quenched tools). **Riskiest unknown:** Keeping hot-billet cooling timers fun and legible on Create belts without punishing slight server lag (generous 15–20 second cooling windows solve this).
- **Discoverability (Pillar 5):** **EMI** shows a single clean recipe per process (no 9× variant clutter once `faetouched_core` handles component propagation!) with an explicit qualia-rule badge ("Preserves Purity; sets Temper → Annealed"). **Jade** displays billet heat, quench window countdown, and CO2-blanket status on beds. **Ponder** shows annealing under gas and quench timing visually.

---

### 3. Repair, Degradation, and Lining

Vanilla durability is a silent countdown to deletion, and anvil repair is a single button press. Real armour is a **composite system**—a steel breastplate worn bare bruises your ribs and chafes you raw; the quilted linen or wool gambeson underneath absorbs shock, insulates against cold, wicks moisture, and dies long before the steel plate does.

#### Comparison of Directions

| Dimension | A. Component-Wear, Swappable Linings & Diagnostic Trestle *(Pick)* | B. Cyclic Fatigue & Re-Steeling | C. Environmental Corrosion & Mudroom Upkeep |
|---|---|---|---|
| **Sources** | Medieval armoury (*How a Man Shall Be Armed*, c. 1450); Japanese sword furniture care (*tsuka-ito*, *mekugi*); *Kintsugi* visible gold-seam mending | Engineering fracture mechanics (cyclic fatigue limits); traditional blacksmith re-steeling | Maritime/expedition rot, verdigris, galvanic corrosion; folklore of fae dew rusting iron |
| **Wear structure** | 3 distinct part channels (**Shell/Edge**, **Lining/Haft**, **Bindings/Wedge**) that degrade differently; **never vanishes at 0** | Dual bar: reversible Surface Wear + irreversible Structural Fatigue | Minimal swing wear; heavy wear from water, swamps, rime, vitriol, and galvanic metal contact |
| **Role of fabric quality** | **Primary & swappable:** fabric material, grade, weave, and magic dye directly supply blunt shock absorption, weather/gas resistance, dodge/weight, and active effects—and can be *un-laced and swapped* per expedition | Shock damper slowing metal fatigue | Waterproofing & rot resistance |
| **Repair loop** | Fast **Field Upkeep** (oil rag, whetstone) + **Armourer's Trestle** diagnosis, disassembly, re-lining, re-hafting, or *Kintsugi* hot-mending | Periodic overnight annealing to "rest" tired metal; forge-welding fresh steel edge-bits | Mudroom drying racks, de-rusting vinegar baths, lanolin re-waxing |
| **Weakness** | Slightly richer tooltip/UI to read 3 parts (solved cleanly with a 3-icon diagram in Tooltip Overhaul) | Abstract fatigue bar feels less physical than torn cloth & loose wedges | Combat feels curiously consequence-free on gear in dry biomes |

#### Pick: Direction A (Component-Wear, Swappable Linings & Diagnostic Trestle), Incorporating Direction C's Environmental Hazards

**How equipment is structured (3 independent wear channels):**
- **Armour:** (1) **Metal Shell/Plates** (blocks slashing/piercing via Apothic armour formula), (2) **Textile Lining/Padding** (blocks blunt/knockback/fall shock, insulates against *rime*/heat/gas, carries Jacquard rune + Woad dye effects), (3) **Bindings & Straps** (hold harness tight during movement, climbing, and explosions).
- **Tools & Weapons:** (1) **Working Edge/Head** (cutting/mining clean yield & armour pierce), (2) **Wooden Haft / Cord Grip** (swing ergonomics, recoil damping, grip dye effect), (3) **Socket Wedge / Pin** (keeps head tight to haft).

**What Fabric Quality and Material Actually Do Inside Armour (Marrying Textiles to Metal):**

| Lining Material | Primary Role Inside Armour | Behaviour with Quality & Grade | Environmental Vulnerability |
|---|---|---|---|
| **Flax Linen** | Breathable everyday padding; balanced comfort in warm biomes | Higher quality cuts chafing & doubles lifespan | Rots rapidly in swamps and *bog miasma* unless oiled |
| **Fulled Wool** | Heavy blunt/knockback/fall shock absorption; blocks *rime* slowness | Higher grade grants stronger impact damping & warmth | Waterlogs when swimming (adds drag until dried by a hearth!) |
| **Thistledown Silk** | Feather-light agility: grants Apothic *dodge chance* & preserves Wall-Jump / Better Climbing momentum | Higher grade increases dodge & lightness | Fragile against claws, thorns, and fire |
| **Moon Silk** | Dampens fae glamour/status effects and stabilizes Chartered armour | Higher quality widens Geas forgiveness & boosts Jacquard rune strength | Sensitive to harsh *chlorine* / *vitriol* fumes |
| **Sea Silk (Byssus)** | **Zero waterlogging, zero swamp rot, shields metal from salt/bog corrosion** | Higher grade grants underwater mobility | Rare & laborious to farm from Fae Clams |
| **Spun Gold Inlay** | Diplomatic Court prestige + amplifies active Woad magic dyes | Scales Court Commission & noble respect | Heavy; zero blunt cushioning on its own (best woven as Jacquard pattern thread over wool/silk!) |

**What Degradation Looks and Plays Like BEFORE Breaking (Items Never Self-Delete!):**
Parts step through four readable states (*Sound → Worn → Damaged → Ruined*):
- **Dull / Chipped Edge:** Tool still swings, but yields bruised/rough drops (cobble instead of clean stone, torn fibres) and weapons lose Apothic *armor pierce* and crisp parries.
- **Split Haft / Loose Wedge:** Audible wooden *clack* on swing, brief recoil jitter, and if pushed to *Ruined*, the **head pops off onto the ground as an intact item** instead of vanishing!
- **Torn / Sodden Lining (Armour):** The lining's Woad dye and Jacquard rune switch off; heavy hits deliver **blunt bleed-through** (rattling shock/brief slowness even if the steel shell is intact!); *rime* cold and *bog miasma* creep through the gaps; sodden wool squelches audibly.
- **Dented / Corroded Shell:** Armour rating drops, rusted plates **creak loudly** (increasing Zombie Awareness & Claim Raider detection range via Sound Physics / aggro!), and vitriol/chlorine visibly pits the finish.

**What Repair Asks of the Player (Two Tiers — Zero "Click Button to Fix"):**
1. **Field Care (fast, keeps gear healthy on trips):** Rubbing an oiled rag (Tailor's **lanolin**!) over metal strips early rust; a pocket whetstone dresses a dull edge; standing beside a campfire dries a sodden wool lining. Simple right-click/offhand actions—never tedious.
2. **Workshop Restoration (for Damaged/Ruined parts):** Lay the item onto an **Armourer's Trestle** (renders the piece flat in 3D, visually showing torn cloth, rust, or cracked wood; Jade shows the 3 part conditions):
   - *Re-lining:* Use shears/awl on the Trestle to unlace and pull out the torn lining (Unraveller shears recover rune thread!), then stitch in a fresh cloth bolt—**letting players swap seasonal/expedition linings inside the same prized steel cuirass!**
   - *Hot-Mending & Kintsugi:* Pull off a chipped metal head/plate, anneal it, hammer it on the **Smith's Shaping Anvil** with flux + a small patch of matching-or-better purity metal, and re-quench. Alternatively, fill a crack with **silver or gold inlay (*Kintsugi*)**: faster, leaves a gleaming metallic seam on the model, slightly trims max structural resilience, and permanently *increases* Charter affinity!
   - *Re-Hafting:* Tap out the broken wedge, fit a newly seasoned Carpenter haft, and drive in a fresh wedge.

**What Replaces the Vanilla Anvil, Durability, Mending, and Unbreaking:**
- **Vanilla Anvil, Easy Anvils, Mending Rework, Mending + Infinity:** Disabled/removed. Renaming moves to the **Armourer's Trestle** (mundane label) or **Charter Lectern** (True Name).
- **Durability Bar:** Shows the *lowest* active component state as a subtle colour-coded strip; hovering shows the 3 component icons (Shell/Edge, Lining/Haft, Binding/Wedge) cleanly. Zero never destroys the item.
- **Mending & Unbreaking:** Gone. Longevity is earned through **high-purity oil-quenched metal**, **sea-silk or fulled-wool linings**, **lanolin waterproofing**, and **Field Care**—or a rare Enchanter Charter whose Geas requires resting the blade in a natural spring overnight.

**Second audience (fiance):** Everyday building tools take minimal wear on building blocks, never delete themselves, and stay sharp with a single whetstone wipe. Better yet, she can **re-line her favourite harness with bright woad-dyed Jacquard cloth**, add gleaming *Kintsugi* gold mend-seams, and act as the server's **Master Tailor & Outfitter** supplying friends with fresh winter wool and swamp sea-silk linings!

#### Cost & Discoverability

- **Cost:** **3 weeks** (Java data component for 3-channel wear, Armourer's Trestle & Shaping Anvil block entities with 3D renderers, event hooks modifying Apothic attributes/mining drops/mob aggro from component state, and field-care item interactions; lining stats and environmental corrosion rates are 100% JSON). **Riskiest unknown:** Ensuring non-assembled modded gear (e.g., Twilight Forest or Mowzie's drops, Artifacts) degrades cleanly through a graceful fallback rather than breaking or colliding with custom assemblies.
- **Discoverability (Pillar 5):** Looking at an item on the Trestle gives an instant **Jade diagnostic card** naming exactly which part is damaged and what material/action fixes it ("Lining: Torn — Unlace with Shears & apply Cloth"; "Edge: Chipped — Remove head, anneal & forge-mend"). Tooltip Overhaul renders the 3-part health bar; EMI gets a dedicated **Trestle Maintenance & Lining** category showing every lining's tangible effects.

---

### 4. Alchemy at the Textile Baseline (and Every Other Branch)

Textiles works because every step introduces a **physical, spatial, or living complication** (gas that fouls the batch if trapped, living moths on timers, fans that kill immature plants, layered blocks requiring specialty tools) while keeping registry bloat low via data. Alchemy should hit that exact bar.

#### Comparison of Directions for Alchemy

| Dimension | A. The Living Alembic & Co-Current Atmosphere *(Pick)* | B. Sympathetic Enfleurage & Scent-Chords | C. Symbiotic Bio-Vat Ecology |
|---|---|---|---|
| **Sources** | Jabir ibn Hayyan's *Al-Kimiya*; Renaissance Pelican & Athanor furnaces; the four *Magnum Opus* colour stages (*Nigredo → Albedo → Citrinitas → Rubedo*); Aludel sublimation stacks | Patrick Süskind's *Perfume*; real cold-fat *enfleurage*; Prose Edda's *Gleipnir* (distilling intangibles) | Real industrial microbial bioreactors & *koji* solid-state fermentation; Jeff VanderMeer's *Ambergris* |
| **Core mechanisms** | Tiered heat colour-shift digestion, multi-height Aludel sublimation columns, living Mother-cultures in wooden vats, layered crystal evaporation pans | Capturing heat-shy Top Notes in cold lanolin frames, Heart Notes in steam, Base Notes in fire; chord-blending | Closed-loop living colonies where Vat X's waste feeds Vat Y and gas backpressure flips flora toxic |
| **Failure mode** | Overheating collapses batches into *Caput Mortuum* slag + toxic gas; contaminated Mothers blight pipelines; trapped gas sours open reductions | Scorching burns off volatile Top Notes permanently; clashing chords curdle | Runaway overgrowth or anaerobic collapse wipes the whole vat chain |
| **Weakness** | Needs clean visual colour cues so players read stages without staring at numbers | Can drift into opaque combinatorial guessing; less natural for Stage 4 war-medicine bulk | Steps directly on **Cultivator's** biological/fungal turf |

#### Pick: Direction A (The Living Alembic & Co-Current Atmosphere), Borrowing Direction B's Cold Lanolin *Enfleurage*

**Data-as-Qualia (No Thousand Potions):** A compact registry of base **Reagents, Tinctures, Salts, and Elixirs** carries three discrete data fields: **Purity (1–3)**, **Stage (*Raw / Nigredo / Albedo / Citrinitas / Rubedo*)**, and **Volatility (*Stable / Fuming / Unstable*)**.

**Five Signature Textile-Baseline Mechanisms:**
1. **Staged *Magnum Opus* Digestion (The Athanor & Bain-Marie):** Reagents progress through exact heat regimes (rime-chill → water-bath → sand-bath → open flame → blaze), shifting colour visibly through *Nigredo* (blackening), *Albedo* (clarifying white), *Citrinitas* (golden), and *Rubedo* (crimson fixation). Each stage yields a **different useful product** (*Albedo* = bleaches, dyes, etching clarifies; *Citrinitas* = quench oils & preservatives; *Rubedo* = war-medicine & Charter seals) and emits a telltale gas puff when it transitions. **Failure:** Hold past *Rubedo* or spike heat early and the batch collapses into *Caput Mortuum*—a burst of sinking *reek* plus black crust that **fouls the vessel** until flushed with steam or vitriol. **Automation:** Read the transition via comparator/gas sensor (or sculk vibration frequency!) to tap the vessel at the exact stage.
2. **Aludel Sublimation Columns (Vertical Spatial Sorting):** Stacking hollow ceramic/glass Aludel bells above a heated retort sends vapour climbing upward across a temperature gradient. Heavy salts (*vermilion*, metallic oxides) crystallize on the **bottom shelf**, pure crystalline reagents on the **middle shelf**, and volatile gases (*argent*, *hydrogen*) vent from the **crown** into pipes or collectors. Block the crown and backpressure shatters the glass column!
3. **Layered Evaporation Pans (Direct Textile Layer Parallel):** Saturated solutions poured into shallow sun-lit or heated pans grow **1–8 layers of crystalline salt/reagent** collected only with a **Copper Spatula / Crystal Scraper** (unless piped to a filter). **Gas doping:** Letting *glimmermist*, *rime*, or *zephyr* pool over the pan during crystallization dopes the crystals with special properties; stray *reek* or *bog miasma* ruins the top layer!
4. **Living Mother-Cultures in Coopered Vats:** Bio-alchemical reagents (vinegars, bioleaching broths, healing ferments, woad vat reducers) require a living **Mother** kept inside a **Carpenter's pitched oak vat**. Healthy Mothers slowly improve **Quality** over successive cycles; letting *chlorine*, excessive heat, or starvation hit the vat **blights the Mother**, turning every future output foul until sterilized with steam and re-seeded from a rime-chilled backup jar!
5. **Cold *Enfleurage* on Lanolin Frames (Joining Tailor!):** Delicate fae blossoms and dawn-harvested herbs lose their potency on any heat. Pressing them onto **lanolin-coated glass trays** (giving Tailor's washed-wool lanolin a premier sink!) in a **rime-cooled room** absorbs their volatile essence cleanly; washing the lanolin with distilled spirit yields **Charter Inks** and high-tier elixirs. Sunlight or warmth melts the tray into ruined tallow!

**World presence:** Glass Aludel spires climbing through workshop roofs, tiered Athanor furnaces glowing in shifting colours, shallow terraced crystal pans bathed in *glimmermist*, rime-cellars preserving backup Mother jars and cold lanolin trays, and hooded Create fans scrubbing *reek* and *chlorine*.

**Second audience (fiance):** Pretty apothecary bottles, glowing crystal salt trays, flower-pressed *enfleurage* frames, and safe hand-crafted soaps, wood stains, and herbal teas—zero accidental blasts if she sticks to cold/water-bath recipes.

**Cost & Discoverability:** **3–4 weeks** (reuses `faetouched_core`'s layered-block, gas-sensor, world-process, and fluid-data primitives; Java needed for Athanor colour-rendering, Aludel multi-height sorting, and Mother-culture vat logic). **Riskiest unknown:** Balancing Mother-culture starvation timers so players returning after a weekend offline don't find every vat dead (solution: Mothers go *Dormant* when starved offline rather than dying, dying only from active thermal/gas contamination during operation!). **Discoverability:** Visual fluid colour shifts + Jade stage progress + EMI Alchemy tabs showing safe heat bands and foul outputs + Ponder scenes for Aludel columns and Athanor tapping.

#### Applying the Textile Baseline to Every Other Processing Branch

| Branch | Three to Four Signature Complications (Textile Density) |
|---|---|
| **Metallurgy (MET)** | 1. **Smelt atmosphere & venting:** Open-air roasting vents sinking *reek* that blinds miners and spoils nearby casting pits unless hooded/scrubbed into vitriol.<br>2. **Stratified bloomery / tatara teardown:** Furnaces build layered cores (pure heart, bog-iron skin, bottom slag) requiring selective cleaving/rebuilding.<br>3. **Hot-billet quench windows:** Glowing blanks cool in real seconds; spout-quenching in time fixes crystal traits and vents *steam*.<br>4. **Amalgamation vapour recovery:** Quicksilver retorting sheds ultra-heavy *argent* that pools in low rooms until condensed against *rime*/ice. |
| **Smithing (SMI)** | 1. **Work-hardening vs annealing:** Pressing/drawing shifts metal toward *Brittle* until cycled through a CO2-blanketed Annealing Bed (which cracks if water/cold touches it).<br>2. **Pattern-weld alignment & acid reveal:** Folding alternating metals stays unrevealed until ground and etched; wrong ratios delaminate.<br>3. **Thermal shrink-fitting:** Precision sockets require heating outer collars and chilling inner pins in *rime* so they lock permanently on equalization.<br>4. **Consumable moulds & die wear:** Ice moulds melt outside *rime*; loam moulds blow out if damp or exposed to *reek*; wire draw-plates lose gauge quality as they wear. |
| **Masonry & Glass (MAS)** | 1. **Thermal shock & annealing lehrs:** Kiln bricks and glass shatter into cullet if pulled straight into cold air or rain without slow cooling.<br>2. **Layered quarry cleaving & stone seasoning:** Fresh quarry slabs cleave along bedding planes with wedges and crack in frost unless dried.<br>3. **Optical fining:** Scryer's glass demands acid-washed sand held molten until bubbles rise clear; tapping early yields *Bubbly* distorted lenses.<br>4. **Lime slaking & CO2 mortar curing:** Slaking quicklime erupts in *scalding steam*; lime mortar sets cleanly by absorbing *carbon dioxide* (turning waste CO2 into a Mason accelerant!). |
| **Cultivation (CUL)** | 1. **Sub-soil gases & soil vigour:** Gases act from beneath AgriCraft soils (CO2 accelerates lit crops, bog miasma feeds marsh flora while killing dry crops); monocropping exhausts soil unless rotated/amended.<br>2. **Living pollinator loops:** High-tier fae plants require live Longwings/moths/bees visiting companion flora—toxic gas plumes or closed roofs halt seed-set.<br>3. **Tool & hour sensitivity:** Cold-iron blades scorch fae herbs (requiring bronze/silver/flint sickles); dawn/lunar crops lose volatiles outside their window.<br>4. **Live forest shaping:** Pruning/coppicing Dynamic Trees guides living branches into straight trunks or curved forks for the Carpenter. |
| **Prospecting (PRO)** | 1. **Mine-gas hazards:** Deep drills and broken veins seep rising *firedamp* (flashes on torches and non-rime steel sparks!) and sinking CO2/*reek*, requiring Create ventilation shafts, Safety Lamps, and Beaked Masks.<br>2. **Glamour-veiled & bleeding ores:** Disguised veins drop rubble unless washed under flowing water; *bleeding ores* lose their fluid forever if shattered instead of tapped in place.<br>3. **Drilling slurries & tailings ponds:** Deep veins consume biome-specific muds/brines and output layered tailings silt requiring settling pits.<br>4. **Dowsing & Ore-Bloom beds:** Reading veins with a Carpenter's hazel/rowan dowsing rod and tending gas-sensitive Ore Growth crystal beds. |
| **Carpentry (CAR)** | 1. **Dynamic Trees structural cuts** (trunk vs fork vs root-burl).<br>2. **Covered layered seasoning stacks** (checking/warping if rushed, moulding/spalting if rained on).<br>3. **Steam-box bending** with a timed clamping window.<br>4. **Hardwood charcoal burning** (fuel foundation for the coal-less overworld) & coopered vessel pitching. *(Full design in Section 5.)* |

---

### 5. The Carpenter Profession (CAR)

#### Domain Boundary
- **Cultivator (CUL)** owns *living biology*: soil, breeding, grafting, pollinators, sap-tapping, and **shaping live trees** (pruning, coppicing). Their craft stops at the stump.
- **Carpenter (CAR)** owns *dead timber as an engineering material*: **selecting and cutting branching tree geometry**, riving vs sawing, seasoning moisture, steam-bending curves, charcoal-burning, coopering watertight vessels, and crafting structural hafts, frames, and tonewood.
- **Artificer (ART)** owns *mechanisms and integration*: combining Carpenter's frames, hoops, and gears with Smith's shafts, Mason's lenses, and Tailor's belts into working Create/MBD2 machinery.

#### Comparison of Directions

| Dimension | A. Green-Woodcraft, Dynamic Trees Cuts & Seasoning Physics *(Pick)* | B. Living Arborsculpture & Grown Gear | C. Timber-Frame Structural Load Engineering |
|---|---|---|---|
| **Sources** | English shipwrighting (*compass timber* forks); traditional wheelwrighting & froe riving; Japanese *yakisugi* charring & *kigumi* joinery; real kiln/air seasoning physics | Tolkien's *Lothlórien*; Robert Holdstock's *Mythago Wood*; historical *pleaching* | Medieval hammerbeam trusses; real beam compression/tension & vibration damping |
| **Dynamic Trees hook** | **Branch radius, fork angle, and roots** determine the physical timber cut harvested! | Bolts shaping jigs onto living branches so trees grow straight into finished items | Mostly treats trees as generic beam stock |
| **Signature play** | Selective tree bucking, covered layered drying stacks, steam-bending boxes, riving vs sawing, hardwood charcoal kilns, cooperage | Maintaining forest trellises and alchemical sap feeds | Designing load-bearing factory skeletons to withstand high Create RPM |
| **Weakness** | Needs a clean Dynamic Trees felling hook (or fallback to riving/seasoning if DT mixin proves tricky) | Steps directly on Cultivator's identity ("Cultivator Part 2") | Too narrow for tool hafts/barrels; risks frustrating builders if load limits touch houses |

#### Pick: Direction A (Green-Woodcraft, Dynamic Trees Cuts & Seasoning Physics), Borrowing C's Vibration-Damped Machine Mounts

**Dynamic Trees Integration (Verified Foundations):** Reading the installed Dynamic Trees 1.7.2 jar confirms it tracks real branch blocks (`BasicBranchBlock`, `ThickBranchBlock`), roots (`BasicRootsBlock`), tree volume (`NetVolumeNode`), and felling geometry (`BranchDestructionData`, `FallingTreeEntity`). *(Whether DT 1.7.2 exposes a NeoForge felling event or requires a small mixin on `BranchDestructionData` / `BranchBlock` is unverified.)* Using real branching geometry gives Carpentry an experience no vanilla-log mod can touch:
- **Thick Straight Trunks** (vertical, wide radius) → **Heartwood Baulks** (straight-grained planks, beams, tonewood).
- **Angled Branch Forks** (junctions) → **Compass Timber / Crook-Wood** (naturally curved continuous grain — required for ergonomic curved axe/pick hafts, heavy bows, ship/factory ribs, wheel felloes; cannot be crafted from straight logs!).
- **Slender Young Shoots** (narrow radius / coppiced stools) → **Polewood & Withies** (springy long shafts, spears, Tailor moth-frames, weaving shuttles).
- **Surface Roots & Stump Base** → **Root-Burl / Knotwood** (swirled split-proof grain — premier material for mallets, tool wedges, shield bosses, and Charter staves).

*(And a Cultivator pruning side branches off a growing Dynamic Tree steers it toward tall Heartwood Baulks, while topping a young tree forces low Compass Forks—turning forestry into purposeful timber-farming!)*

**What Wood Carries as Data (Capped Strictly at 9 Stackable Variants):**
- **Wood Family (5 functional families mapped via datapack tags from all ~160 Dynamic Trees species—never 160 separate systems!):**
  1. *Dense Hardwood* (oak, dark oak, walnut, ironwood): strong frames, watertight barrels, hottest clean charcoal.
  2. *Elastic / Shockwood* (ash, hickory, hazel, willow, bamboo): absorbs tool recoil without splitting; best for hafts, bows, wheel spokes.
  3. *Resinous / Rot-Proof* (cedar, cypress, spruce, redwood, mangrove): resists swamp rot & moisture; clean acoustic tonewood.
  4. *Fae-Resonant* (rowan, silver birch, cherry, Twilight woods): conducts Charters cleanly; wards thresholds.
  5. *Deep / Exotic* (Nether/End woods): heat-resistant or weightless specialty frames.
  *(Decorative species colour/texture stays intact for building!)*
- **On Stackable Lumber (2 axes = 3 × 3 = 9 states max):**
  - **Seasoning / Moisture (3):** *Green* (wet — easy to rive and **steam-bend**, shrinks and loosens joints if assembled directly!), *Air-Seasoned* (stable, resilient workhorse), *Kiln-Dried* (extra light, stiff, resonant, more brittle to shock).
  - **Cut / Grain (3):** *Sawn* (fast on Create Saw, cut across grain — ideal for buildings, weaker under bending), *Riven* (split along fibres with froe/wedge — unbreakable along the grain for hafts & staves; sheds bark & shavings byproducts), *Crook / Burl* (harvested from forks/roots).
- **On Finished Parts (unstackable):** **Finish (1 tag):** *Raw*, *Lanolin-Oiled*, *Pitched/Tarred* (waterproof), *Yakisugi Charred* (fire & rot proof), *Borax-Stabilized*.

**Signature Processes & Modulators:**
1. **Covered Sticker-Stacks (Layered Blocks 1–8):** Stacked *Green* lumber dries over time with open sides (accelerated gently by Create fan airflow). **Failures:** Rain on an unroofed stack resets moisture and invites fungal **Spalting** (weaker structurally, *but* prized as marbled decorative wood by builders and Court Commissions!); too-hot air **Case-Hardens / Checks** the wood into cracked firewood. *Modulators:* **Smoke-House Seasoning** (over smouldering charcoal — rot resistance), **Steam-Kiln** (using *steam* gas — fast crack-free drying), **Rime Freeze-Drying** (ultra-light tonewood).
2. **The Steam-Bending Box:** A sealed chamber reading adjacent/piped *steam* gas. Softens *Green* or *Riven* strips so they can be pulled out hot and clamped onto a **Bending Form** before cooling (same ticking window as metal quenching!) into curved hafts, bows, barrel staves, and wheel rims.
3. **Hardwood Charcoal Clamp / Retort (Coal-Less Overworld Backbone!):** Because Faetouched's overworld has no coal, the Carpenter's **Charcoal Pit / Brick Clamp** turns seasoned wood into graded charcoal (*Softwood Charcoal* = smoky low heat; *Seasoned Dense Hardwood Charcoal* = high-heat clean fuel for Metallurgy & Cementation!) while venting *firedamp* / *carbon dioxide* / wood-tar (pyroligneous pitch!) that feeds Alchemist and Mason!
4. **Coopering & Pitching:** Assembling curved riven staves + Smith metal hoops + hot wood-tar/pitch into watertight vats, retting barrels, and fermenters.

#### What Every Other Profession Needs from the Carpenter

| Profession | What They Need from Carpenter |
|---|---|
| **Metallurgist (MET)** | Graded **seasoned hardwood charcoal** (vital in a coal-less overworld!), bellows frames, wooden quench troughs |
| **Smith (SMI)** | Shock-absorbing **riven ash/hickory hafts**, **root-burl mallets & wedges**, wooden casting patterns for loam moulds |
| **Tailor (TAI)** | **Polewood bamboo/willow moth frames**, Jacquard loom timber frames, shuttles, carding paddles, fulling-mill wooden stocks |
| **Alchemist (ALC)** | **Coopered pitch-lined fermentation barrels** (for living Mothers), drying racks, cork/wood stoppers, wood-tar pitch |
| **Artificer (ART)** | **Steam-bent gear rims**, Create casing skeletons, **vibration-damped timber machine mounts**, pulley blocks |
| **Enchanter (ENC)** | **Rowan/fae-wood threshold lintels**, Charter Lectern stands, witness posts, tally sticks, seal handles |
| **Prospector (PRO)** | **Hazel/rowan dowsing rods**, mine shoring props, wooden sluice boxes & ore-washing launders, sieve frames |
| **Mason (MAS)** | **Wooden centering arches** (formwork for kiln/stone domes), brick moulds, clay drying pallets, mortar hods |
| **Cultivator (CUL)** | AgriCraft trellises & crop sticks, grafting splints, pollinator hives, seed-drying trays |

**Second audience (fiance):** **Zero automation gate on building!** Plain green logs still saw straight into all vanilla, Macaw's, Handcrafted, and FramedBlocks building pieces. Meanwhile, she unlocks **gorgeous decorative finishes**—dark *Yakisugi* charred beams, marbled *Spalted* panels (a happy accident of outdoor seasoning!), warm *Oiled* planks, bentwood arches, and cozy stacked firewood/lumber piles.

#### Cost & Discoverability

- **Cost:** **3 weeks** (reuses `faetouched_core`'s layered blocks, gas sensors, and data components; Java needed for the Dynamic Trees felling-cut hook, steam-bending clamping window, and charcoal-clamp multiblock/retort). **Riskiest unknown:** Hooking Dynamic Trees 1.7.2's `FallingTreeEntity` / `BranchDestructionData` cleanly without breaking any of the 8 installed DT biome addons (fallback: a right-click **Felling Wedge / Bucking Saw** tool reading `BranchBlock` radius & neighbours *before* felling, which needs zero DT mixins!).
- **Discoverability (Pillar 5):** Looking at any living Dynamic Tree branch with **Jade** shows its Wood Family and expected Cut ("Thick Ash Trunk — Heartwood Baulk"; "Forked Ash Bough — Compass Crook"). Ponder scenes show roofed drying stacks, steam-bending boxes, and charcoal clamps; EMI lists all wood-family tags cleanly.

---

### 6. Equipment Building: Novelty Without the Tinkers' Matrix

Early Tinkers' Construct felt wondrous because making a tool became a physical, visible, multi-step craft rather than a 3×3 grid recipe. It lost its magic once it turned into a lookup table of optimal material numbers and modifier slots. We recapture the wonder by making **Geometry, Material Pairing, and Physical Assembly** the act of creation.

#### Comparison of Directions

| Dimension | A. Physical Bench-Craft, Functional Geometry & Multi-Material Fitting *(Pick)* | B. Lost-Wax Casting Pits (Monolithic Pouring) | C. Single-Heirloom Continuous Evolution |
|---|---|---|---|
| **Sources** | Real blacksmithing & armoury fitting (shape decides verb; material decides feel & survival); Japanese modular hilt/blade assembly | Historical *cire perdue* (lost-wax) bronze casting; mythic lake/stone-drawn blades | Guild masterpiece progression; literary weapons continuously rebuilt over a lifetime |
| **Act of making** | Shape a glowing blank into a **Geometry** → quench it → physically fit/wedge/lace Head + Haft/Lining + Bindings on a **3D Fitting Trestle** | Sculpt wax + embed physical inclusions inside a buried clay pit → pour molten metal → smash loam to reveal cast piece | Forge one starter tool and perpetually weld, graft, and inlay upgrades onto it forever |
| **Tinkers' trap avoided?** | **Yes:** no part-builder GUI, no pattern table, no stat-per-part matrix, no modifier slots | **Yes:** deeply tactile and dramatic | **Yes:** intensely personal |
| **Weakness** | Needs ~12–15 registered geometric item frames (a *feature* for Better Combat!) | Terrible fit for wood hafts and cloth armour linings (molten steel burns silk!) | Fights the author's goal of carrying **different tools with different functions** |

#### Pick: Direction A (Physical Bench-Craft & 3D Fitting Trestle), Using Direction B for Cast Bronze/Bell Heads and Direction C's Re-Steeling Upgrade Path

**Why this works cleanly with Better Combat (Verified Architectural Insight):** Better Combat assigns attack animations, dual-wielding, combos, and weapon hitboxes by **item ID** (`bettercombat.md`; dynamic per-stack preset swapping is unverified and likely fragile). Therefore, instead of one generic "modular tool" item, we register a tight set of **~12–15 Functional Geometry items** (e.g., *Seam-Pick, War-Pick, Hatchet, Felling Poleaxe, Hewing Adze, Trench Spade, Rapier, Bearded Cleaver, Sickle, Shears, Rim-Bound Shield, Quilted Brigandine, Plate Cuirass, Greaves, Helm*). Each geometry has its own native Better Combat moveset and world interaction; **every piece of material, qualia, wood, textile, repair, and Charter depth rides on its data components!**

**The Three-Step Act of Making (Minute-to-Minute):**
1. **Shape the Geometry (No Pattern Table):** Take a hot refined/pattern-welded billet from the forge and work it with **physical Create or hand verbs** to choose its form:
   - *Draw long* (fuller/hammering) → narrow deep-reaching **Seam-Pick / Rapier Head**.
   - *Spread broad* (pressing/broad-hammering) → wide **Cleaver / Bearded Axe / Spade Head** (or **Armour Plate**).
   - *Lost-Wax Cast* (for bronze/bell-bronze/silver) → intricate **Bell-Boss Shield Rim / Hollowed Fittings**.
   - **Quench in the world** (spout or trough) before it cools to fix Temper + Quench-Infusion.
2. **Fit & Balance on the 3D Trestle (No Assembly GUI):**
   - Place the head on the **Fitting Trestle**. The head renders in 3D on the bench.
   - **Tools & Weapons:** Offer a Carpenter haft—**the haft's Cut chooses which Geometry results!** Putting a bearded axe head onto a *Short Root-Burl* produces a fast one-handed **Hatchet / Riving Froe**; putting the *same head* onto a *Long Straight Polewood* produces a two-handed **Felling Poleaxe** (able to reach high Dynamic Tree branches!); putting it onto a *Compass Crook* produces a **Hewing Adze**. Seat it by driving a **Wedge** with a mallet (or **Shrink-Fitting** hot socket onto rime-chilled haft!), then wind **Tailor Cord** around the grip (applying its Woad Dye and moisture resistance).
   - **Armour & Shields:** Dress the Trestle FIRST with a **Tailor's Quilted Lining** (carries fabric material, grade, quality, Jacquard rune, magic dye), then strap forged **Metal Plates** (or a **Riven Wood Shield Core + Metal Rim/Boss**) over it using **Bindings/Buckles**. Your choice of heavy plate + fulled wool vs light brigandine + thistledown silk defines mobility, Apothic dodge/armour, noise, and environmental resilience!
3. **Material Harmony & Chartering (The Join):**
   - **Material Tension:** Pairing incompatible realms (e.g., a *Human-Salvage Cold-Iron* blade straight onto a *Fae-Resonant Rowan* haft without an insulating leather/bronze collar) creates **Material Rejection** (splintering heat, blocked Charters). Matching harmonious materials (*Moonwater-quenched Silver + Seasoned Rowan + Moon-Silk Wrap*) creates **Affinity**, making Seelie Charters cheaper and more forgiving!
   - **Upgrading Without Abandonment (Direction C's heart):** Later in the game, you can un-wedge your Stage 1 bog-iron pickaxe on the Trestle, forge-weld a new steel cutting bit onto it (or swap its haft for seasoned ash), and **keep its True Name and Charter intact**!

**How a Finished Piece Carries All Four Systems:**
One typed `faetouched:assembly` component stores:
- `shell_or_head`: metal type, Purity, Temper, Grain, Quench-Infusion, Origin, wear state, *Kintsugi* mend count.
- `haft_or_lining`: wood family/species + Cut + Seasoning + Finish (on tools/shields) AND/OR textile material + Grade + Quality + Jacquard Pattern + Woad Dye (on armour/shields/wraps), wear state.
- `binding`: cord/strap/wedge material, oil/wax status, wear state.
- `charter`: optional True Name, Clause, Geas, state (*Sworn / Strained / Oath-Broken*), Maker Hallmarks.

Layered item and armour models tint each visual layer dynamically from these fields (just like Textiles' layered models!), so you literally see the ash grain, the oil-blackened steel, the dyed lining cuff, and any gleaming silver *Kintsugi* seam!

**Second audience (fiance):** Plain mundane starter tools remain quick to craft without a Trestle; on the Trestle, she gets a tactile visual doll-up bench for her own signature garden spade, colourful lined cloak-armour, and gilded trims—zero math required.

#### Cost & Discoverability

- **Cost:** **4–5 weeks** (Java for the 3D Fitting Trestle block entity & interaction state machine, layered dynamic item/armour model tinting, Apothic attribute aggregation from assembly parts, and material-compatibility rules; all geometries, pairings, and balance rules in JSON). **Riskiest unknown:** Custom layered 3D **armour rendering** on players alongside `CosmeticArmours` and `Create: Trimmed` (needs an early visual spike to confirm layer ordering and shader/Iris compatibility!).
- **Discoverability (Pillar 5):** **Ponder scenes** walk through shaping, quenching, and fitting a tool on the Trestle step by step. Placing any head or lining on the Trestle shows **floating ghost previews / Jade prompts** for the next valid part ("Add Haft: Short Burl → Hatchet | Long Pole → Poleaxe | Crook → Adze"). EMI shows a clean **Trestle Assembly** page per Geometry.

---

### 7. The Pack's Own Mods

#### Part 1: One Core Data-Driven Library (`faetouched_core`)

The Textile feasibility check (`reference/research/2026-11-29-textile-feasibility.md`) already revealed the exact walls that KubeJS 7 + Create 6.0.10 + MBD2 21.1.3 hit on Minecraft 1.21.1 / NeoForge 21.1.265:
- KubeJS cannot register typed `DataComponentType`s (forcing fragile untyped `custom_data` where integer `3` fails to stack with byte `3b`).
- Create's fans, basins, presses, and sequenced assembly cannot propagate or compute components from inputs to outputs—forcing 9× duplicate recipe explosions in EMI for every single graded step.
- EMI's `Comparison` API and custom dynamic `EmiRecipe` views require a Java `EmiPlugin` (verified in `emi-1.1.24`).
- KubeJS block entities lack custom `BlockEntityRenderer`s (needed for 16 individual silkworms, drying wood stacks, and the 3D Fitting Trestle), per-layer collision shapes, and client `animateTick`.

Rather than writing seven disconnected Java mods, **one clean library mod (`faetouched_core`)** built on the proven ModDevGradle + Java 21 + NeoForge 21.1.265 pipeline (`fixes/build.gradle`) provides **six reusable data-driven primitives** that power Textiles, Metals, Alchemy, Carpentry, Repair, Equipment, and Charters alike:

| Primitive | 1.21.1 / NeoForge Mechanism | What It Solves Pack-Wide |
|---|---|---|
| **1. Typed Qualia & Assembly Components** | Registered `DataComponentType`s with strict `Codec` + `StreamCodec` (canonical integer/enum types); `DataPackRegistryEvent.NewRegistry` *(exact 21.1.265 signature unverified)* for data-driven Qualia definitions, Wood Families, Dyes, Linings, and Charters | Eliminates untyped `custom_data` stacking bugs forever; enforces phase-locked axes; drives automatic formatted tooltips + Tooltip Overhaul badges |
| **2. Component-Propagating Recipe Bridge** | Custom `ICustomIngredient` (matching by qualia range/tag, e.g., `purity >= 2`) + a data-driven **Qualia Transform** post-processor (`inherit_min`, `set`, `bump`, `reject_if`) hooked into vanilla crafting, MBD2, and (via guarded mixins matching `faetouched_fixes` discipline) Create's `RecipeApplier`, basins, and sequenced assembly *(Create 6.0.10 injection points unverified)* | **Kills the 9× recipe explosion!** One Create/MBD2 recipe handles every grade/purity/temper cleanly, propagates input qualia dynamically, and stays 1 line in EMI |
| **3. World-Process & Layered-Block Engine** | One reusable Java `LayeredProcessBlock` + `BlockEntity` (dynamic per-layer `VoxelShape`, synced component data, specialty-tool loot filter, client `animateTick` particles, and a `BlockEntityRenderer` driven by JSON layer/slot specs) | Powers **textile layers, silk moth frames (all 16 visible worms!), evaporation salt pans, seasoning lumber stacks, annealing beds, and retting vats** from pure datapack JSON with zero KubeJS ticker bloat |
| **4. Unified World-Condition Evaluator** | Data-driven predicate engine reading: **adjacent/below gas** (bridged to the gas engine—and optionally hosting the gas engine's hot loop later), **moon phase & time**, **weather & sky exposure**, **biome/tag**, **threshold geometry** (doorway/bridge/crossroads check), **neighbouring blocks & Create fan currents**, and **Fae Calendar** | One JSON predicate vocabulary shared by Charter Lecterns, Athanors, Drying Stacks, Thistles, Fae Clams, and Quench Rigs |
| **5. Modular Assembly & Component-Wear Runtime** | `AssemblyComponent` + `WearChannel` logic, automatic Apothic `AttributeModifiers` recalculation on assembly/wear changes, layered item/block tinting & model-property providers, and the generic **Bench / Trestle Interaction Framework** (in-world 3D part placement, ghost prompts, tool actions) | Runs the Fitting Trestle, Armourer's Trestle, Shaping Anvil, and Charter Lectern from JSON schemas |
| **6. Native EMI, Jade & KubeJS Integration** | Java `EmiPlugin` (`Comparison` rules + dynamic `EmiRecipe` categories for world processes, Trestle assemblies, Charters, and qualia transforms — verified API); Jade `IWailaPlugin` + `IServerDataProvider` (verified API); `KubeJSPlugin` (verified API) exposing `Faetouched.qualia`, `Faetouched.assembly`, `Faetouched.conditions`, and custom JS callbacks | Guarantees **Pillar 5 (100% EMI discoverability)** automatically for every datapack rule, gives rich Jade inspection on every world block, and lets KubeJS scripts write unique Clause effects or quest hooks without recompiling Java |

**Illustrative Data-File Sketches (Schema Concept Only — No Real Pack IDs):**

*A data-driven World Process (same schema runs flax retting, lumber seasoning, and salt evaporation):*
```json
{
  "process_type": "layered_world_process",
  "input": { "tag": "<green_timber>", "qualia": { "moisture": "green" } },
  "layers_max": 8,
  "harvest_tool_tag": "<specialty_harvest_tool>",
  "duration_ticks": 12000,
  "requires": { "roofed": true, "open_sides_min": 2 },
  "accelerants": [
    { "when": { "in_fan_current": true, "fan_rpm_max": 64 }, "speed_multiplier": 2.0 },
    { "when": { "adjacent_gas": "<steam_gas>" }, "speed_multiplier": 3.0, "prevent_failure": true }
  ],
  "failures": [
    { "when": { "exposed_to_rain": true }, "outcome": "transform_qualia", "set": { "figure": "spalted" } },
    { "when": { "in_fan_current": true, "fan_rpm_min": 128 }, "outcome": "ruin_into", "item": "<checked_firewood>" }
  ],
  "output_transform": { "inherit": ["family", "cut"], "set": { "moisture": "air_seasoned" } }
}
```

*A data-driven Charter definition:*
```json
{
  "charter_id": "<seam_finder>",
  "applies_to_geometry": ["<seam_pick>"],
  "ribbon_pattern": "<rune_seam>",
  "threshold_required": "over_flowing_water_at_twilight",
  "material_affinity": { "bonus": ["<moonwater_quench>", "<fae_wood>"], "blocked_by": ["<uninsulated_cold_iron>"] },
  "clause_hook": "faetouched:cleave_stratum_pulse",
  "geas": { "forbid": ["break_living_wood", "use_under_noon_sky"], "grace_strikes": 1 },
  "atonement": { "action": "submerge_in_flowing_water", "time": "dusk" }
}
```

**What KubeJS Sees:** Through the library's `KubeJSPlugin`, server scripts read and write typed qualia cleanly (`stack.getQualia('purity')`), register bespoke **Clause action handlers** and **Atonement hooks** in 10 lines of JS, trigger **EMI info/world-process entries** automatically, and query `WorldConditions.test(level, pos, id)` without re-implementing fan scans or gas reads.

**What `faetouched_core` Deliberately Leaves OUT:**
- **No hardcoded content** (zero metals, woods, dyes, Charters, or recipes baked into Java—all content stays in pack datapacks/KubeJS so the author can rebalance or cut with `/reload`).
- **No new power/logistics system** (Pillar 3: Create stays the sole mechanical backbone).
- **No custom mob AI framework** (EntityJS + borrowed goals already proved out in game).
- **No quest/economy engine** (FTB Quests + AStages + Numismatics stay in charge).
- **No replacing `faetouched_fixes`** (`fixes/` stays cleanly separated for third-party compat patches under decision 0017).

---

#### Part 2: Experience Mods (Across Every Mode of Engagement)

Eight focused proposals—covering all six modes in the brief plus two missed modes (**Deduction / Scientific Discovery** and **Seasonal World Rhythm**). Two are flagged as **Risky Signature Candidates** that could define Faetouched's identity.

##### 1. Combat — *Glamour-Break & The Rule of Three*
- **The experience:** Fae foes fight behind deceptive illusions and folkloric immunities until you expose their true form with cold iron, running water, salt, or a timed parry—turning combat into a tactile puzzle rather than a DPS bar.
- **Mechanism:** Data-driven `GlamourProfile` entity attachment (usable on EntityJS mobs, Claim Raiders, and Twilight/Mowzie's foes). A glamoured mob disguises its appearance or holds a readable folkloric ward (e.g., *Mirage-Split* on first hit, *Untouchable by non-cold-iron*, *Invisible outside hearth-light*) until a specific **Break Verb** hits (Better Combat parry, splashing with glamour-stripping water, Charter strike, cold-iron edge). Breaking glamour shatters the shell with dramatic sound/particles, opens a stun window in its **True Form**, and unlocks true drops.
- **Why it is new:** Bosses in some mods have invulnerability phases, but applying **diegetic folklore-counter rules** across an ecosystem of roaming fae and Claim Raiders—directly tying metallurgy (cold iron), textiles (moon-silk), and alchemy (glamour solvents) to combat readability—is genuinely fresh in Minecraft.
- **Cost & risk:** **2–3 weeks** (Java attachment + client disguise/shatter renderer + KubeJS/EntityJS bindings). Low-to-medium risk; relies on clear visual/audio telegraphs so players never feel cheated.
- **Pillar / Stage & Builder audience:** Serves **Stage 3–4 (Claim Raids & The War)**. Stays out of the fiance's way inside warded/home zones; she can even craft decorative rowan charms that reveal nearby glamours harmlessly.

##### 2. Automation — *Mechanical Acoustics & Factory Pulse* *(RISKY SIGNATURE #1)*
- **The experience:** Your factory speaks to you by sound and vibration—balanced Create lines and seasoned multiblocks settle into a rich harmonic hum that boosts precision, while slag-ridden shafts or unbraced frames knock, hiss, and alert nearby fae until you tune them or line the workshop walls with fulled wool.
- **Mechanism:** Hooks into Create kinetic networks, MBD2 machines, `Sound Physics Remastered`, and the gas engine's sculk vibration system. Each running cluster computes a lightweight **Resonance & Noise Score** (cached per chunk/network, recalculated on block/RPM change—zero heavy per-tick scanning!) from shaft metal purity, Carpenter vibration-damped mounts, and Tailor acoustic wool panels on nearby walls. Balanced, damped halls achieve **Sympathetic Resonance** (a gentle musical chord + slight quality stability bonus); shrieking, poorly maintained factories shake dust particles off ceilings, slowly loosen un-oiled parts, and radiate noise that draws Claim-edge fae pests. Includes a **Brass Stethoscope** item (shows a visual waveform/harmonic gauge in HUD for low-audio/muted players!).
- **Why it is new:** No Minecraft automation modpack treats **workshop architecture, textiles, and timber damping** as real engineering inputs into factory acoustics. It gives a *physical reason* to build proper framed factory buildings instead of floating cobblestone platforms!
- **Cost & risk:** **3–4 weeks** (Java network listener + chunk acoustics cache + Sound Physics hooks + visual oscilloscope/stethoscope). **High taste risk:** badly mixed factory sounds become irritating fast—requires strict volume ceilings, gentle pleasing timbres, Respect for `Dynamic Sound Culling`, and full visual parity via the Stethoscope.
- **Pillar / Stage & Builder audience:** Serves **Pillar 2 & 3 (Factorio scale on Create)** from Stage 2 onward. **Huge bridge to the fiance:** her cosy architectural walls, heavy oak beams, and Tailor wool tapestries literally quiet and stabilize the engineers' factories!

##### 3. Exploration — *Thin Places, Veiled Glades & Hearth-Anchors* *(RISKY SIGNATURE #2)*
- **The experience:** The Fae realm refuses to sit obediently on a minimap—rare glades and ancient thresholds subtly bend paths and hide in plain mist until approached at the right hour or with a dowsing rod, and pinning one into mundane reality with a cold-iron spike trades its wild magic for reliable access.
- **Mechanism:** Applies a **Veil Field** attachment to designated rare glades/structures (`fae-glades.md`!). Approaching without the Veil's key (e.g., wrong moon phase, no Scryer's Lens or Moon-Silk cloak, carrying unshielded cold iron) softly deflects the player around the perimeter in thick mist—or renders only an empty ring of stones—and obscures exact coordinates on map markers *(Journeymap / Surveyor map-masking API unverified)*. Driving a **Cold-Iron Anchor Spike** at the glade's edge pins it permanently open for friends and Create trains, at the cost of dimming its rare fae spawns/glimmermist density! Crossroads **Tithe Cairns** reward small crafted offerings by pointing your dowsing rod toward the nearest veiled site.
- **Why it is new:** Almost every exploration mod puts static loot structures on a static map. Making **spatial reality itself obey fae rules**—and forcing an engineer's choice between *keeping a place wild and magical* vs *iron-pinning it for industrial logistics*—is pure Faetouched.
- **Cost & risk:** **3–4 weeks** (Java region field, gentle client mist/deflection shader or teleport-free steering, anchor block, map-compat hooks). **High UX risk:** disorientation can annoy players if it ever fires unexpectedly near bases—strictly restricted to opt-in expedition glades and *never* active inside Claimed Wards.
- **Pillar / Stage & Builder audience:** Serves **Stage 1–3 (Story & Exploration)**. Builders exploring peacefully with a Moon-Silk scarf or following Tithe Cairns discover breathtaking secret glades to sketch or screenshot!

##### 4. Building & Domestic Care — *Living Patina & Hearth-Warmth*
- **The experience:** Homes you actually build and decorate come alive—copper streaks with rain patina, untreated timber silvers unless oiled, and finished rooms with lit hearths, windows, rugs, and paintings radiate a tangible **Hearth Comfort** that dries soaked gear, mends worn nerves, and sends friends out into the wild fortified.
- **Mechanism:** Lazy flood-fill **Room & Comfort Evaluator** (runs only when a player rests near a Hearth or a block changes inside a room—never every tick). Scores enclosure, daylight/windows, lit Hearths/campfires, placed **Tailor cloth blocks & carpets**, **Carpenter oiled/spalted woods**, **Handcrafted furniture**, **Fairy Lights**, and **Joy of Painting** canvases. Resting in a high-Comfort room dries sodden wool linings, soothes Oath-Strained Charters, and grants a long-duration **Well-Kept** buff (pairs cleanly with installed *Spice of Life Onion*!). Separately, **Patina** lets builders either *wax/oil-lock* bronze and wood finishes forever, or deliberately age them with vinegar/limewash for lived-in cottages.
- **Why it is new:** *Valheim* proved how transformative Comfort is for builders, yet Minecraft packs almost never tie modded textiles, carpentry finishes, and painting directly into an enclosure-aware Comfort + gear-drying loop that engineers genuinely rely on.
- **Cost & risk:** **2 weeks** (Java lazy room-evaluator + Comfort buff + gear-drying tick near hearths + patina block-state/tint hook). Very low risk; high emotional return.
- **Pillar / Stage & Builder audience:** **Pillar 1's crown jewel.** Elevates the author's fiance from "tolerated side-track" to **the heart of the server**—before every Claim Raid or deep delve, the engineers genuinely want to eat and rest in her cottage!

##### 5. Trade — *The Fae Ledger & Court Commissions*
- **The experience:** Beyond selling bulk crates to Stock Demand, eccentric fae nobles post poetic, one-of-a-kind **Artisan Commissions** demanding exact craft qualia—and pay in **Court Favours, Strange Rights, and Rare Curiosities** rather than mere coins.
- **Mechanism:** Data-driven **Commission Generator** mounted on a physical **Court Notice Board** in the base. Generates rotating small-batch requests referencing real qualia combinations (*"Six yards of moon-bleached linen, Grade 3, dyed in summer mist, woven with the Stag rune"* or *"One oil-quenched, riven-ash war-axe, zero slag"*). Fulfilling a writ pays Numismatics coins *plus* **Court Favours** redeemable at Easy NPC nobles for non-craftable perks: a day of guaranteed clear weather over your farm, a rare Dynamic Trees sapling or cosmetic trim for builders, revealing a deep Ore Excavation vein, or buying an exotic human-world component early.
- **Why it is new:** Most modpack economies only care about raw item volume. Pairing **Stock Demand** (Factorio bulk throughput) with **Court Commissions** (artisan precision across Textiles, Metals, Alchemy, and Carpentry) gives *both* mega-factories and small bespoke workshops a permanent endgame reason to exist!
- **Cost & risk:** **2 weeks** (Java Notice Board block + qualia-matching intake + Favour ledger attachment; commission templates and rewards are JSON). Low risk; builds cleanly beside Stock Demand.
- **Pillar / Stage & Builder audience:** Serves **Pillar 4 (Living Economy) & Stage 3 (The Nobility)**. Gives builders an easy way to spend Favours on rare decorative trees, pigments, and trims!

##### 6. Social Play — *Maker's Hallmarks & Shared Heirlooms*
- **The experience:** Every crafted part remembers who made it—so a weapon forged by one friend, hafted by another, lined by a third, and chartered by a fourth carries a **Joint Maker's Crest** and unlocks shared-oath trust across your group.
- **Mechanism:** Lightweight `MakerStamp` record (`player UUID` + `role`: Forged by / Hafted by / Lined by / Chartered by) stamped automatically on Trestle/Lectern craft steps. Equipment combining parts from **2+ players** displays a braided hallmark crest in Tooltip Overhaul, supports a formal **"Present as Gift"** action (adds a one-line dedication and plays a chime), and grants **Fellowship Trust**: teammates in your FTB Team can wield your Chartered tool without triggering its Geas betrayal, and repairing/re-lining a friend's gear never strips its True Name!
- **Why it is new:** Multiplayer modpacks usually erase authorship inside shared storage. Hallmarks turn specialization across friends (and the fiance's tailoring/carpentry gifts!) into visible, lasting keepsakes.
- **Cost & risk:** **1 week** (tiny extension inside `faetouched_core`'s assembly component + FTB Teams check *(FTB Teams API exact call unverified)*). Virtually zero risk; immense multiplayer warmth.
- **Pillar / Stage & Builder audience:** Serves **Multiplayer Social Play across every Stage**; directly celebrates the fiance's contributions whenever a friend wears a cloak lining stamped with her name.

##### 7. Deduction & Discovery *(Missed Mode #1)* — *The Engineer's Field Notebook*
- **The experience:** Stranded in an alien realm, you don't just memorize recipes—you observe gas reactions, spark-test metals, and assay ores, watching your **Field Notebook** automatically sketch empirical laws and marginalia from what you actually discovered, which you can copy and trade with friends.
- **Mechanism:** Player-level `DiscoveryAttachment` listening to real world events (first time you witness bog miasma sour glimmermist, spark-test spring steel, harvest sea-silk from a clam, or break a fae glamour). **Crucial Pillar 5 rule:** It *never* hides EMI recipes! Instead, each real observation unlocks richly written **Engineer's Deductions vs Fae Folklore Notes**, quantitative process tips, and interactive **Ponder diagrams** inside a Patchouli/custom book—plus lets you **Press a Field Copy** on paper to hand your notes to a friend on the server!
- **Why it is new:** Most progression books either gate/hide recipes annoyingly (Thaumcraft/SevTech) or dump a wall of static wiki text on Day 1. Keeping EMI 100% open while letting empirical observation fill an engineer's journal rewards curiosity without blocking anyone.
- **Cost & risk:** **2 weeks** (Java event tracker + sync + printable note item; all entries are JSON/Patchouli pages). Low risk.
- **Pillar / Stage & Builder audience:** Serves **Pillar 5 & Stage 1–3 Story** ("deduce the properties of the realm"). Builders can collect botanical/biome/textile entries purely through exploration!

##### 8. Living World Rhythm *(Missed Mode #2)* — *The Fae Calendar & Quarter-Days*
- **The experience:** The realm turns through four mythic **Quarter-Days** on a steady multi-day cycle—briefly awakening moon-moth migrations, richer dawn dews, rare threshold windows, and Court festivals without ever punishing or halting everyday play.
- **Mechanism:** World-level `FaeCalendar` attachment advancing strictly on overworld game time (immune to bed-skipping, matching Stock Demand). Every ~10 in-game days, a 1-day **Quarter-Day** (*High Bloom, Harvest Tithe, Thin Veil, Deep Frost*) arrives with subtle sky tints, Chimes ringing at dusk, and hooked world-condition bonuses: Moon Moths spawn generously, dawn glimmermist condenses twice as fast, special Court Commissions appear, and rare Charter thresholds awaken. Outside Quarter-Days, **every single core process still works normally**—Quarter-Days are high-tide opportunities, never dead locks!
- **Why it is new:** Unlike harsh season mods (*Serene Seasons* killing your crops in winter and annoying builders), Fae Quarter-Days create **shared server holidays** friends plan rituals and harvests around, with zero griefing.
- **Cost & risk:** **1–2 weeks** (world attachment + sky/chime client cues + single predicate in `faetouched_core`). Very low risk.
- **Pillar / Stage & Builder audience:** Serves **Atmosphere & Social Rhythm across all Stages**. Builders get seasonal lantern festivals, drifting petals/fireflies, and special Quarter-Day Court aesthetics without losing a single flowerbed!

---

### 8. How It All Interlaces: The Story of *"Hearth-Ward"*

To prove the joins aren't just diagrams on paper, follow **one piece of equipment**—a **Warden's Rim-Bound Heater Shield**—from raw wild materials to a scarred, silver-seamed heirloom shared across a friend group.

1. **The Forest & The Cut (Cultivator → Carpenter):**
   Two weeks earlier, the Cultivator topped a wild **Ash** sapling on a sunny ridge so it would throw sturdy angled boughs, and pruned a neighbour tall and straight. Now the Carpenter walks up with a felling axe: Jade flags the straight trunk as a *Heartwood Baulk* and the arched low fork as a *Compass Crook*. She fells both, **rives** the straight heartwood along its grain with a froe into split-proof shield boards (sending the stripped bark to the Tailor for tannin), and stacks them in a **covered 8-layer drying shed** swept by a gentle 32-RPM Create fan. (She leaves one spare board unroofed in the rain on purpose—a few days later it develops marbled **Spalted** figure, which the fiance claims for her cottage parlour.) Once *Air-Seasoned*, the Carpenter softens the *Compass Crook* in a **steam-bending box** fed by piped steam and clamps it before it cools into a curved ergonomic arm-grip. Her charcoal clamp burns seasoned oak scraps into clean **dense hardwood charcoal** for the smithy—venting wood-tar **pitch** into a side barrel.
2. **The Metal Rim & Boss (Prospector → Metallurgist → Smith):**
   In a deep mountain shaft, the Prospector's **Sapper's Safety Lamp** burns blue—*firedamp*! Before breaking the vein, he rigs a Create fan duct to pull the rising gas clear and drills nickel-iron ore alongside swamp-dredged **bog iron** and a precious ingot of **Human-Salvage Cold Iron** bought from the Merchant. The Metallurgist roasts the ore under a fume hood (venting sinking *reek* over a water basin, which scrubs it into **vitriol condensate**—later bottled for the Alchemist!), packs the cleaned bog iron into a sealed **cementation chest** fired with the Carpenter's hardwood charcoal, and folds a *Refined* steel strip with the *Human-Salvage Cold Iron* through a sequenced **Pattern-Weld**. A quick brush on the spinning **grindstone** throws bright yellow bursts—*Spring-Tempered*, ideal for taking blows without snapping. On the Smith's hearth, he draws the billet into a heavy shield rim and lost-wax casts a **bell-bronze boss** for the centre. While still glowing bright orange, he rushes the rim under a Spout of **rime-chilled moonwater**—a plume of steam shoots to the rafters, locking *Moonwater-Quench* into the lattice (making the composite metal both anti-fae on its cold-iron edge and Charter-receptive!).
3. **The Quilted Lining & Heraldic Face (Tailor + Alchemist):**
   Meanwhile, the Alchemist runs bog-mildew liquor through a tiered **Athanor**, watching the fluid shift from black *Nigredo* to pale white *Albedo*—where a gas sensor snaps open the tap just before it burns into *Caput Mortuum*! That *Albedo* mordant goes into the Tailor's **magical woad vat** alongside washed-wool **lanolin** (kept cold on an **enfleurage tray** pressed with dawn-picked glimmer-petals to make glowing **Charter Ink**!). The Tailor washes fleece with a Create fan, runs it through the **fulling mill** into Grade-3 *Fulled Wool* padding, and weaves a **Moon-Silk** heraldic facing cloth on the **Jacquard loom** bearing the *Threshold-Wall* rune pattern, dyed deep twilight-blue in the woad vat.
4. **Physical Assembly on the 3D Trestle (Equipment Building + Social Hallmarks):**
   On the workshop's **Fitting Trestle**, the player lays down the Tailor's *Fulled Wool Quilted Lining* first, seats the Carpenter's *Riven Air-Seasoned Ash Core* and steam-bent arm-grip over it, seals the wood face with the Alchemist's wood-tar/gesso primer and the dyed *Jacquard Moon-Silk*, and **shrink-fits** the hot *Pattern-Welded Rim* and *Bell-Bronze Boss* tightly around the perimeter, fastening the inner leather/cord arm-straps. Because three different friends crafted the rim, the ash core, and the wool/silk lining, the finished shield gleams with a **Joint Maker's Hallmark Crest**—and because the neutral ash core separates the *Cold-Iron* rim from the *Moon-Silk* face, there is zero Material Rejection!
5. **The Threshold Rite (Enchanter):**
   On the eve of the *Thin Veil* Quarter-Day, the group walks to a wooden bridge over a rushing brook where a **Charter Lectern** stands. They lay the shield down, drape a matching Jacquard Charter Ribbon over its boss, pour the Alchemist's enfleurage ink, and place a sprig of rowan as witness. The lectern reads the flowing water beneath, the twilight hour, and the shield's harmonious *Moonwater-quenched* + *Moon-Silk* construction, inscribing its True Name: **"Hearth-Ward"**—binding **The Threshold-Keeper's Clause** (a timed Better Combat block sends out a resonant shockwave that shatters fae glamour!) to a **Geas** (*Never raise this shield aggressively indoors beneath a lit hearth, and never abandon a fallen teammate inside a Claim Raid*).
6. **Trial, Scar, and Atonement (Claim Raid → Degradation → Kintsugi Repair):**
   During a brutal swamp **Claim Raid** two nights later, *Hearth-Ward* earns its name: the *Fulled Wool* lining absorbs a charging brute's bone-rattling slam with zero knockback bleed-through, and a crisp parry shatters a disguised stalker's glamour into True Form. But the fight drags through waist-deep mire and a burst of *bog miasma* and *vitriol*: the wool lining **soaks heavy and tears** along the arm-strap (switching off its twilight-blue woad buff and letting damp cold seep in!), a heavy mace **dents the bronze boss**, and in the chaos of retreating through a burning wooden watchtower, the bearer panics and raises the shield to shove past a lit fireplace—first feeling the warning tremor, then swinging again and **breaking the Geas**. Pale frost creeps across the moon-silk face; the glamour-break falls silent.
   Back home beside the fiance's roaring fireplace (whose **Hearth Comfort** warms the chilled group and dries their cloaks), the bearer lays *Hearth-Ward* onto the **Armourer's Trestle**. Jade diagnoses three distinct wounds—no anvil button in sight:
   - The fiance uses **Unraveller Shears** to unlace the torn, sodden wool lining cleanly without losing the Jacquard face, and **re-lines the shield with Grade-3 Sea Silk (Byssus)** harvested from the group's underwater Fae Clams—making *Hearth-Ward* permanently swamp- and water-proof for future mire raids!
   - The Smith pops the dented rim free, anneals it on the CO2 bed, hammers out the crease, and fills the stubborn crack across the bronze boss with a **Kintsugi seam of pure silver**—leaving a bright diagonal scar across the shield's 3D model that boosts its Charter resonance.
   - At dusk, the bearer walks back to the wooden bridge, washes the frost from the silver-scarred boss in running water, and ties a fresh Jacquard ribbon. The frost clears, the bell-bronze boss chimes softly, and *Hearth-Ward* hangs by the door: stamped by three friends, waterproofed in sea silk, scarred in silver, and remembered by everyone on the server.

---

### 9. Recommended Build Sequence

Designed for **one author directing AI coding agents**, with friends testing incremental Packwiz releases and clear **stop-and-play gates** before adding the next layer.

| Phase | What Gets Built | What It Unlocks | Playtest Gate (Play Before Moving On!) |
|---|---|---|---|
| **0. The Spine (`faetouched_core` MVP)** | Typed `DataComponentType`s (Qualia, Assembly, Charter), Create/MBD2 component-propagation bridge, `LayeredProcessBlock`, unified World-Condition evaluator, EMI `Comparison` + recipe hook, Jade provider, KubeJS plugin | Replaces all brittle KubeJS `custom_data` hacks in `prototypes/textiles/plan.md`; kills 9× recipe clutter in EMI | **Gate 0:** Build Textiles slices 1–3 on `faetouched_core` and verify stacking, Create propagation, EMI cleanliness, and Jade readouts in game |
| **1. Metal Qualia & Smithy Physics** | Purity + Temper on ingots/billets, Grain + Quench-Infusion + Origin on heads; Touchstone assay, Grindstone Spark Test, CO2 Annealing Bed, hot-billet Spout Quenching | Turns B-017's 15 metals + the working gas engine into a real metallurgical craft loop | **Gate 1:** Author & 1 friend smelt, anneal, quench, and spark-test bog iron & steel. Does Hardness vs Toughness feel intuitive? Tune cooling windows here |
| **2. Carpenter & Timber Craft** | 5 Wood Family tags, Dynamic Trees cut hook (or Bucking Saw fallback), covered layered drying stacks, steam-bending box, hardwood charcoal clamp, coopered vats | Completes the coal-less overworld fuel spine & supplies hafts, frames, and barrels for all crafts | **Gate 2:** Author builds a drying shed and charcoal clamp; **fiance playtests building a cottage** to verify zero friction on decorative wood + delight with *Yakisugi* & *Spalted* finishes |
| **3. Equipment Trestle, Linings & Repair** | 12–15 Geometric tool/armour frames (wired to Better Combat), 3D Fitting & Armourer's Trestle, 3-channel wear, swappable Textile Linings, Field Care + *Kintsugi* mending; retire vanilla anvil, Easy Anvils, Mending Rework, Mending + Infinity | The full **Metal + Wood + Textile** equipment triangle! | **Gate 3 (Major Milestone):** Friends forge, line, wear down, diagnose, re-line, and mend gear across a full weekend Claim Raid test. Tune wear rates & field upkeep before touching magic! |
| **4. Charters & Geasa (Enchanting)** | Threshold Charter Lectern, first **8–10 iconic Charters** (1 per major tool/armour class), Oath-Break + Atonement flow; retire vanilla enchanting table, Enchantment Descriptions, EMI Enchanting | Replaces vanilla enchanting completely with storied fae magic | **Gate 4:** Friends live with Geasa for a week. Are vows fun stories or chores? Adjust grace warnings and Atonement length here |
| **5. Alchemy at Textile Baseline** | Athanor colour-stages, Aludel sublimation column, layered Evaporation Pans, coopered Living Mothers, cold Lanolin *Enfleurage* | Deepens woad mordants, Charter inks, quench oils, etching acids, and Stage 4 medicine | **Gate 5:** Build a small alchemical hall; verify colour readability, Mother dormancy (safe offline!), and gas-venting fun |
| **6. Experience Mods (Staged, Safe-to-Risky)** | 6a: *Hearth-Warmth & Patina* + *Maker's Hallmarks* (quick wins for fiance & friends) → 6b: *Glamour-Break* + *Court Commissions* + *Field Notebook* + *Fae Calendar* → 6c: Risky signatures (*Mechanical Acoustics*, *Thin Places*) | Transforms great crafting systems into an unforgettable world | **Gate 6:** Playtest each Experience Mod individually in a friends' session; cut or soften anything that adds friction without stories |

---

### 10. Risks and What to Cut First

#### Top Technical & Design Risks

| Risk | Why It Matters | Mitigation |
|---|---|---|
| **1. "Second 1,460-Quest Trap" (Combinatorial Bloat)** | Wiring 15 metals × 160 tree species × 15 dyes × 30 Charters individually will stall development for a year | **Strict bucketing:** 5 Wood Families, 4 Metal Behaviour Classes, 8–10 launch Charters, 6–8 launch Woad Dyes; everything else inherits by tag |
| **2. Create 6.0.10 Mixin Fragility** | Propagating qualia through Create basins/fans/sequenced assembly requires targeted mixins (C3/C4 verified limitation) | Follow `faetouched_fixes` (decision 0017) discipline: pin exact tested Create version, use MixinExtras wrappers, fail loudly on mismatch, keep a unit-test harness |
| **3. Art Bottleneck on Layered Assemblies** | The author makes all final art; custom models for every combination would be impossible | **Grayscale tintable layer masks** (like B-017's placeholder pipeline!): author paints ~12 geometry silhouettes × 3 masks (metal, wood/lining, wrap/seam), letting code tint every metal, wood, dye, and *Kintsugi* seam automatically |
| **4. Maintenance & Geas Tedium** | If gear degrades too fast or accidental clicks break oaths, friends will resent the systems | Generous wear pacing (bench restoration every few expeditions, not every trip); 1-click Field Care; 1-strike warning tremor before Oath-Break; never delete items at 0 |
| **5. Third-Party Gear & Modded Drops** | Unassembled armour/weapons from Twilight Forest, Mowzie's, or Artifacts still exist in the pack | Clean fallback: third-party uniques bypass 3-channel wear (or use simple field upkeep) and cannot be broken down on the Trestle unless explicitly opted in |

#### Cut Order (If Scope Runs Large — Cut Top to Bottom Without Breaking the Core)

1. **Cut first:** *Mechanical Acoustics* and *Thin Places* experience mods (highest UX risk; the pack stands tall without them).
2. **Cut second:** *Living Mother-Cultures* and *Cold Enfleurage* in Alchemy (keep Athanor colour-stages, Evaporation Pans, and Aludel columns—still textile-baseline rich!).
3. **Cut third:** *Dynamic Trees Structural Cut Hooks* (drop fork/burl detection; keep 5 Wood Families, Riven vs Sawn, Covered Seasoning Stacks, Steam-Bending, and Charcoal Clamps—saves any DT mixin upkeep while keeping 80% of Carpentry!).
4. **Cut fourth:** *Pattern-Welding Dual-Metal Composites* and *Kintsugi Visual Seams* (keep Purity + Temper + Quench-Infusion and functional Trestle mending).
5. **Cut fifth:** *Field Notebook* and *Fae Calendar* (keep EMI + Ponder + Stock Demand + Court Commissions).
6. **Never cut (The Irreducible Core):** `faetouched_core`'s typed qualia + Create/EMI propagation spine, **Armour as Metal + Swappable Textile Lining**, **Tool Geometry on the Trestle**, and **Geasa/Charter Enchanting**. Those four together *are* the pack's identity.

---

### 11. Questions for the Author (Taste Decisions Only)

1. **Geas strictness:** When a player breaks a Geas, should the first minor slip give a **1-strike warning tremor** before the tool goes *Oath-Broken*, or should every breach bite immediately for stricter folkloric drama?
   - *Recommendation:* **1-strike warning tremor** (resets at dawn). Prevents accidental misclicks from feeling unfair while keeping deliberate shortcuts risky.
2. **Carpenter as a 10th Profession vs splitting Cultivator:** You already have 9 Blockbench NPC models built for the original 9 professions. Should the Carpenter become a **10th full NPC profession**, or share a woodland lodge with the Cultivator as a second craft track?
   - *Recommendation:* **10th full NPC profession** (one new Blockbench model is cheap with the proven Gemini/Blockbench pipeline, and Carpentry feeds all 9 others cleanly).
3. **Permanent breakage vs Ruined-but-intact:** Should neglected gear ever shatter permanently into scrap, or always halt in a **Ruined / Head-Popped-Off** state so cherished heirlooms can always be restored?
   - *Recommendation:* **Never vanish on normal use**—halt as *Ruined* (with heads popping off as drops if wedges fail). Reserve permanent loss only for extreme negligence (dropping into lava/void) so players invest emotionally in named tools.
4. **Hosting the Gas Engine inside `faetouched_core`:** Once `faetouched_core` exists in Java, should the working KubeJS gas engine (`faetouched_gases.js`) stay in KubeJS (easy `/reload` iteration) or eventually port its hot simulation tick into `faetouched_core` for factory-scale performance while keeping its gas/reaction tables data-driven?
   - *Recommendation:* **Keep KubeJS during Phases 0–3**, then port only the hot simulation loop to Java if `spark` profiling ever shows gas ticks competing with factory scale.
5. **Modest Magic's Altar vs a dedicated Charter Lectern:** Keep Modest Magic's Altar strictly for Exaltation/Summoning and build a dedicated **Charter Lectern** block in `faetouched_core` (avoiding Modest Magic's redstone-bypass quirk), or remove Modest Magic altogether once `faetouched_core` lands?
   - *Recommendation:* **Build a dedicated Charter Lectern** for enchanting; keep Modest Magic only if you love its visual pedestals for Exaltation/Summoning, otherwise remove it to keep the magic grammar unified.
6. **Art pipeline for assembled equipment:** Are you happy painting **reusable grayscale layer masks** per Geometry (head/shell, haft/lining, wrap/seam) so code tints all metals, woods, and woad dyes automatically, or do you want bespoke hand-painted sprites for signature metals/woods?
   - *Recommendation:* **Tintable layer masks for the full matrix**, plus optional bespoke sprite overrides for iconic hero metals (starfall iron, sidhe-silver, argetlam) and *Kintsugi* seams.
7. **Comfort buffs for the builder track (*Hearth-Warmth*):** Should the fiance's decorated interiors grant **meaningful expedition buffs & gear-drying** (making her cottages a genuine strategic hub for the engineers), or keep Comfort purely cosmetic/atmospheric?
   - *Recommendation:* **Meaningful expedition buffs + gear-drying.** It rewards builders without ever forcing them to touch a machine, and makes the engineers genuinely grateful for her craftsmanship.

---

## Direction

**Design Stance & Voice:** I took a strong, opinionated stance built around **Biographical Craft and Conditional Magic**—favouring physical, readable world-space craft (trestles, thresholds, covered drying sheds, spark-testing, gas-blanketed beds, swappable linings) over abstract UI bars or numeric multipliers. Where the brief left things open, I made five deliberate architectural calls:

1. **Strict Phase-Locking on Qualia:** Hard-capped stackable items at 2 axes (3×3 = 9 variants) across Textiles, Metals, and Carpentry so Create vaults and backpacks never choke, putting deeper combinations strictly on unstackable tool parts and assemblies.
2. **Geometry-Per-Item for Better Combat Synergy:** Registered ~12–15 geometric item frames (where haft cut decides whether an axe head becomes a one-handed Hatchet, two-handed Poleaxe, or Hewing Adze) so Better Combat's movesets work natively by item ID without fragile combat mixins.
3. **Hardwood Charcoal as Carpenter's Day-1 Anchor:** Connected the new Carpenter profession directly to the pack's existing **coal-less overworld** decision (`materials.md`), making seasoned hardwood charcoal the backbone of early Metallurgy.
4. **Lanolin as the Tailor ↔ Alchemy ↔ Repair Bridge:** Solved `prototypes/textiles/plan.md`'s open question on lanolin by giving it three iconic uses: cold *enfleurage* trays for Charter inks, metal rust-oiling in Field Care, and oiled timber finishes.
5. **Elevation of the Builder Audience:** Designed *Hearth-Warmth*, *Maker's Hallmarks*, *Spalted/Yakisugi* finishes, and *Unraveller Re-Lining* so the author's fiance has joyful, non-automated agency that the technical players genuinely rely on.

**Invented Pack/Lore Elements (Not Yet in the Knowledge Base):**
- The **Charter / Clause / Geas / Atonement** magic vocabulary, sample Clauses (*Seam-Finder, Coppicer, Barrow-Digger, Threshold-Keeper, Tithe-Reaper, Unraveller, Hearth-Guest*), and **Tattered Writs** replacing enchanted books in loot.
- **5 functional Wood Families** (*Dense Hardwood, Elastic/Shockwood, Resinous/Rot-Proof, Fae-Resonant, Deep/Exotic*) and **3 Dynamic Trees structural cuts** (*Heartwood Baulk, Compass Crook, Polewood/Root-Burl*) plus *Spalted* wood as a decorative failure-outcome.
- **Lining behaviour profiles** inside armour (Flax, Fulled Wool, Thistledown, Moon Silk, Sea Silk, Spun Gold), **3-channel equipment wear** halting in a *Ruined* state rather than deleting items, and **Kintsugi** silver/gold seam mending.
- **Athanor colour-stage digestion**, **Aludel sublimation stacks**, **Living Mother** dormancy rules, and **Cold Lanolin Enfleurage** for Alchemy.
- The eight **Experience Mod** concepts (*Glamour-Break, Mechanical Acoustics, Thin Places, Hearth-Warmth & Patina, Court Commissions, Maker's Hallmarks, Engineer's Field Notebook, Fae Quarter-Days*) and the worked example heirloom shield ***"Hearth-Ward"***.

---

## Summary

Proposed a cohesive seven-part systems suite unified by **Biographical Craft & Conditional Magic**: replacing vanilla enchanting with **Geasa & True-Name Charters** bound at world thresholds; phase-locked **Metal Qualia** (Purity/Temper on stackables, Grain/Quench/Origin on parts); **Component-Wear & Swappable Textile Linings** on a 3D Armourer's Trestle with *Kintsugi* mending; **Living Alembic Alchemy** (Athanor colour stages, Aludel columns, evaporation pans, Living Mothers, lanolin *enfleurage*) plus textile-baseline complications for every branch; a **Carpenter** built on Dynamic Trees structural cuts, layered seasoning, steam-bending, and hardwood charcoal; **Physical Trestle Equipment Building** pairing geometry with Better Combat; a unified **`faetouched_core`** data-driven library mod; and eight **Experience Mods** (two risky signatures: *Mechanical Acoustics* and *Thin Places*).

**Problems hit:**
- `knowledge/systems/wards.md` does not exist on `main` (lives on unmerged `task/B-064`); read its summary from `knowledge/now.md` instead.
- One `node tools/jar.js grep` call using `|` was blocked by `faetouched guard` (shell metacharacters); re-ran with plain single-term queries.
- Exact internals of Create 6.0.10 recipe hooks, Dynamic Trees 1.7.2 felling events, Better Combat per-stack presets, NeoForge 21.1.265 datapack-registry signatures, Journeymap/Surveyor map-masking, FTB Teams API, and Tooltip Overhaul custom components were not disassembled and are marked unverified.
