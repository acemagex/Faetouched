# Systems suite: a thing is what it has been through (Fable proposal, 2026-11-30)

Researcher: Claude Fable 5.2, for the author's request of 2026-11-30. Nothing here is built, and no item, block or recipe ID is proposed. Claims about installed mods and NeoForge are marked **[checked]** (read in a jar or the vanilla data on 2026-11-30, listed in the last section) or **[unverified]** (from memory or inference).

**The stance.** Every system below follows one rule: *a thing is what it has been through.* A piece of metal carries how it was won, worked and quenched. A board carries the tree it came from and how it dried. A tool carries what it has done, how it failed and who mended it. Enchantment is not a layer added on top: it is that history, named out loud and bound by a promise. Repair does not reset an item, it adds to it. This gives one loop that all seven requests feed: **make, use, wear, mend, name**. An item that goes round that loop a few times is an heirloom nobody else on the server has, and the reason is visible on it.

Three consequences I hold to throughout:

1. **Properties are verbs, not numbers.** A quale changes *what happens* (it chips, it bends, it rings, it rusts, it refuses to cut elder), never only how fast or how much.
2. **Nothing is hidden that the player made.** What you made, you know. Only found, bought and salvaged things need assay. (The author cut hidden thread properties on 2026-11-29; this keeps to that.)
3. **Crude tools stay one click away.** Vanilla-style tools remain as a crude tier so survival never waits on infrastructure (pillar 1). Everything here is the better road, not the toll gate.

## 1. Enchanting: names and geasa

**In short.** Remove vanilla enchanting whole. In its place a tool earns **epithets** from what it has actually done and been made from (Norse sword-names such as Kvernbítr, "quern-biter"; the Kalevala's origin-charms). At a rite the player **names** it and binds one **boon** under one **geis**: a prohibition the game watches (the geasa of Cú Chulainn and Conaire Mór). Boons are behaviours particular to that kind of tool and to that tool's history: a pick that has delved deep can be taught to *knock* toward ore like a Cornish knocker; a shield can *moan* before an unseen blow, as Conchobar's Óchain did. Break the geis and the boon turns against you until you atone. The other directions considered: lodged spirits paid in cream (kept, but as the repair helper in section 3), sympathy and contagion (kept, as a library primitive), glamour as borrowed seeming (kept small), runes placed by position (rejected: it is socketing with a saga quote). Cost: Java, three to five weeks for the engine and a first dozen boons; each further boon is a day or two.

### The directions

| | A. Names and geasa | B. Tenants | C. Sympathy and contagion | D. Glamour |
|---|---|---|---|---|
| **Source** | Norse sword-names earned by deeds (Kvernbítr cut a quernstone; Leggbítr, "leg-biter"); the Kalevala, rune IX, where iron cannot be commanded until its origin is recited; Earthsea's true names; the geasa of the Ulster Cycle and *Togail Bruidne Dá Derga*, where power lasts while a prohibition is kept | The brownie who works for a bowl of cream and leaves if given clothes; the Grimms' "Elves and the Shoemaker"; Cornish knockers fed a corner of pasty | Frazer's two laws in *The Golden Bough* (like affects like; things once joined stay joined); Sir Kenelm Digby's powder of sympathy, applied to the weapon to heal the wound | Fairy gold that is leaves by morning; the fairy ointment tales; the *féth fíada* |
| **Minute to minute** | Use a tool; it gathers deeds. At dawn or dusk, before a witness, tie a woven cord to it, name it, choose a boon its deeds allow and a geis to hold it by. Then live with the promise | Set tools on a hearth shelf at night with an offering. Whatever lodges in one does its own small work alongside yours. Keep paying | Split one billet, one tree or one bolt of cloth into two things; they stay kin. What happens to one shows on the other | Buy or brew a seeming: a bog-iron pick that *is* steel until dawn, until it touches iron ore, or until someone looks at it through a holed stone |
| **The decision** | Which of the things this tool has earned to wake, and which promise you can actually keep with the way you play | Which tools get a tenant, what you can afford nightly, which house rule you accept | What to make as a pair, and who holds the other half | What the job is and whether it avoids every breaking condition |
| **What goes wrong, and recovery** | The geis is broken: the boon turns into its bane until you atone at the witness | Wage missed: the tenant sulks, then leaves, then (if insulted) turns boggart and spoils work until driven out with cold iron | The twin is lost, burnt or sold, and the link drags the survivor down; cut the link with cold iron | It ends mid-job. Nothing to recover: it was a loan |
| **What a visitor sees** | Tools with coloured cords, each different; a witness stone or tree by the door; the owner refusing to cut the elder | A shelf of tools by the hearth, a bowl of cream, things moved in the night | Matched pairs: a bell that rings when the far door opens; a haft and the tree it came from | A tool that shimmers at the edge; a heap of leaves where a pick was |
| **Joins** | Deeds are written by every other system (what it mined, how it was quenched, who mended it). The cord is the Tailor's. The witness tree is the Carpenter's and Cultivator's | Offerings come from cooking and cultivation; the shelf is furniture | Needs lots and pairs from metals, wood and cloth; feeds repair (the living haft) and trade (the split tally) | Alchemy brews it; cold iron breaks it; the merchant sells it |

A fifth, **placed runes** (Sigrdrífumál tells Sigurd to cut victory-runes on the hilt and wave-runes on the rudder; in *Egils saga* badly cut runes make a girl sick), I reject outright. However good the source, on the screen it is sockets: positions that accept effects. The author's dislike list covers it.

### The pick: A, with pieces of the others put where they belong

**Why A wins.** It is the only direction where the request's first sentence ("different tools have different functions") falls out of the mechanism without a design table saying so. A pick that has only ever cut sandstone cannot be offered what a pick that has been to the bottom of the world can. Two players' axes differ because the players differ. And it is the only one whose cost is a *decision about your own behaviour*, which is the thing folklore says enchantment costs.

**Why the others lose as the core.** Tenants are upkeep; upkeep as the *main* enchanting loop is a nightly chore, though as a helper it is charming, so the brownie moves to repair (section 3). Sympathy is not a system, it is a relation, and it is far more useful as a library primitive that repair, trade and the worked example all borrow (section 7). Glamour is a consumable; it stays as a small alchemy product and as the merchant's first lesson that the realm lies, and it powers one experience mod.

#### 1. Deeds and epithets

Every assembled tool, weapon, shield and garment keeps a small ledger of what has happened to it. When a ledger line crosses a mark, the item gains an **epithet**: one hyphenated word shown under its name. Epithets come from three places, so that every other system writes into this one:

| Where from | Examples (illustrative, not a final list) |
|---|---|
| **Use** | Oak-Feller (felled its hundredth oak-class tree), Deep-Delver (worked below the slate line), Quern-Biter (broke something far harder than itself and did not chip), Hedge-Layer, Reaper, Night-Worker (most of its work done after dusk), Fae-Blooded |
| **Making** (sections 2, 5, 6) | Moon-Quenched, Storm-Struck, Bog-Born, Star-Iron, Rowan-Hafted, Riven, Nine-Folded, Made-In-Rain (birthmarks: whatever the sky was doing during the last heat) |
| **Mending** (section 3) | Twice-Forged, Gold-Seamed, Far-Mended (repaired in the field more than at the bench), Thrice-Hafted, Stranger's-Hand (mended by someone other than the maker) |

**Deeds are not experience points.** A ledger that only counted would be number-go-up by the back door, so three rules keep it honest. A deed has one mark and no ranks: there is no Oak-Feller II. Where it can, a deed counts *occasions* and not repetitions (distinct trees, distinct veins, distinct nights, distinct enemies), so standing at a farm earns nothing. And an item shows at most five epithets under its name, its first making-mark and its latest four; the rest stay in the ledger, where Reading finds them and boons can still ask for them. The use-name has to stay short enough to say aloud.

Cold iron (origin: cold, section 2) earns no epithets and takes no name. It has no origin in this realm for anyone to recite. That is the Kalevala's rule, and it gives the human-world metal a character instead of a tier: dead, honest, reliable, and poison to everything in this section.

#### 2. The rite

No table, no screen full of slots. The player needs four things in one place at one time:

- **The tool**, with at least one epithet.
- **A cord**, woven by the Tailor on the rune loom with the pattern for one boon (the textile plan already carries a rune pattern on cloth as data). The cord's *fibre* decides the family of boon it can hold: linen holds boons of work, wool boons of the hearth and the body, thistledown boons of air and reach, moon silk boons of seeming, sea silk boons of water, spun gold anything. That gives all six textile materials a reason to exist here.
- **A witness**: something in the world that hears the promise and will later hold you to it.
- **A threshold hour**: dawn or dusk.

The player ties the cord (it shows on the item from then on), and a short sentence-builder opens with three lines: *I name you ___. You shall ___. You shall never ___.* The name is typed. The boon is picked from those this tool's epithets and this cord allow. The geis is picked from those this witness keeps.

| Witness | Keeps geasa of | Examples | Atonement happens |
|---|---|---|---|
| Running water | **Place** | Never carried under the earth. Never taken through a gate between worlds | Left in running water for a night |
| A hearth fire | **Hand and table** | Never used by a hand not its namer's (a deployer counts). Never raised against anyone who has eaten at your table. Never left out of doors overnight | Rested on the hearth shelf with an offering |
| A standing stone | **The tithe** | Never take the last: the last ore of a vein, the last sheaf of a field, the last tree of a stand | The value of what was taken, laid on the stone |
| A living fae tree (rowan, elder, hawthorn) | **Kind** | Never cut elder. Never strike a beast with young. Never draw fae blood, or never draw any other | Plant one of what was wronged and tend it to flower |
| The open moon | **Hour** | Never used by daylight. Never used on the day of its metal | Kept dark until the moon is back where it stood at the naming |

"Your table" is the namer's household, not a piece of furniture: food or drink given by anyone of the namer's team, on the namer's claimed land, is the table, wherever it is eaten. A cup handed over in the orchard counts. The game can watch that (an item given or a feeding action, by a team member, inside a claim), and it makes the geis one that a kind friend can trip for you without meaning to.

Fifteen geasa to start. Each must pass three tests before it goes in: the game can watch it from events; a careful player can keep it; and ordinary play *tempts* it. "Never take the last ore of a vein" passes all three and is the model: it is the knockers' share, it costs a real ore block each time, and the day you are one tin short you will look at that block for a long while.

#### 3. Boons are verbs

One name, one boon, one geis per item. No levels. A boon is a behaviour. A first dozen, to show the kind:

| Tool | Needs | Boon | Source |
|---|---|---|---|
| Pick | Deep-Delver | **Knocks.** Strike bare stone and hear knocking from the direction of the nearest ore of the kind it has mined most. No marker, no glow: sound only | Cornish knockers |
| Pick | Quern-Biter | **Stone-courtesy.** What it undermines waits a few breaths before falling | Miners' tales of the warning creak |
| Axe | Oak-Feller | **Fells true.** The tree falls where the feller faces, and the stump lives to coppice | Hedgers' and woodwards' craft |
| Sickle, scythe | Reaper | **Keeps the virtue.** What it cuts goes to the pack at full alchemical potency, provided it never touches the ground | Pliny's druids taking mistletoe with a golden sickle into a white cloak |
| Shears | any Making epithet | **Clean hand.** Harvested layers never lose quality to the cut | Section 3's rule that dull shears lower grade |
| Blade | Fae-Blooded | **Answerer.** A creature it has wounded shows its next blow before it lands | Fragarach, the sword of Manannán, before which none could lie |
| Blade | Night-Worker | **Sings.** It hums when something hostile stands behind a wall near you | Many; Tolkien's Sting is the modern form |
| Blade | Twice-Forged | **Peace-bound.** It cannot kill: it fells a creature to helplessness and holds it. (Live capture, which spirit drawing and several mob designs want) | The peace-strings tied on swords at an assembly |
| Shield | Stranger's-Hand or any | **Moans.** It cries out before a blow from outside your sight, and every shield of the same making answers | Óchain, Conchobar's shield, in the Ulster Cycle |
| Spade | Bog-Born | **Barrow-wise.** It digs without sound and without waking what listens | Sexton lore; and vanilla's own vibration rules |
| Any holding tool | Rowan-Hafted | **Lifts whole.** It takes a block up as itself | Replaces Silk Touch (below) |
| Any named thing | none | **Answers.** Say its true name aloud (in chat) and it rattles where it lies, loud enough to walk to | Rumpelstiltskin read the other way: a name gives you a hold |

The last is given free to every named item, and it does two jobs: it makes losing a tool on death a small adventure instead of a menu, and it makes the name a secret worth keeping, because anyone who knows it can call it too. Other players see only the use-name (the epithets).

#### 4. Keeping, straining, breaking, atoning

- **Kept.** The boon works.
- **Strained.** The moment before a breach, the tool warns: it shivers in the hand, with a sound and a slowed swing. A geis is broken by choice or by real carelessness, never by a slip.
- **Broken.** The boon **turns**. Each boon names its own bane: the knocking pick knocks toward nothing; the true-felling axe drops trees on its feller; the moaning shield cries wolf. A turned tool can be silenced by driving a cold-iron nail into it, which is safe and dull.
- **Atoned.** One act, at the kind of witness that heard the promise (table above). The boon returns. Nothing is ever lost for good.
- **Kin share the turn.** Where a boon reaches a thing's kin (the moaning shield's answer), its bane reaches them the same way. A turned shield cries wolf, and every shield of the same making answers the false cry. A broken promise is therefore never quite private, and on a server, or in a company armed from one lot, that is the point.

The **cord** wears like any wrap (section 3). Frayed, the boon flickers. Parted, it sleeps until a new cord of the same rune is tied; no new rite is needed. Cold-iron shears cut a cord on purpose: that is unbinding.

#### 5. What happens to vanilla and the installed mods

| Thing | What happens | How |
|---|---|---|
| Enchanting table | No offers. The block stays as decoration, or its recipe goes | Empty the enchantment tag the table draws from. The tags exist as data files in 1.21.1: `in_enchanting_table`, `on_random_loot`, `tradeable`, `on_mob_spawn_equipment`, `on_traded_equipment` **[checked]** |
| Enchanted books and loot enchantments | Never generated. Books already in loot become a pack item (a page of fae script: lore, or rite ingredient) | The same tags, plus a global loot modifier as the backstop that strips enchantment components from all generated loot, because some loot functions may not name a tag (25 vanilla loot files use `enchant_randomly`; whether each names a tag was not read) **[partly checked]** |
| Villager trades | Librarians stop offering enchanted books | `tradeable` emptied. What the trade slot shows instead is **[unverified]** (from memory: a plain book) |
| Mob equipment | Unenchanted | `on_mob_spawn_equipment` emptied **[checked: tag exists]** |
| Anvil combining and renaming | Gone with the anvil screen (section 3). Naming is the rite | Section 3 |
| Silk Touch, Fortune, Looting | The *enchantments* stay registered, unobtainable, because hundreds of loot tables across the mods test for them. A verb such as "lifts whole" answers those tests | NeoForge's `GetEnchantmentLevelEvent` exists in 21.1.265 **[checked]**: the mod reports a level for the stack in hand without the enchantment being on it. Fortune and Looting get no replacement: yield is the business of qualia and tools, not luck |
| Mending Rework, Mending + Infinity | Remove both | Nothing left for them to change |
| Enchantment Descriptions, EMI Enchanting | Remove both | Nothing left to describe or list |
| Easy Anvils | Remove | Its features are all on the screen that goes |
| Modest Magic | Keep the altar for infusing and summoning (the techniques catalogue uses infusing for Exaltation). Remove its enchanting recipes and tablets | They are ordinary data files under its recipe folder **[checked]**, so a KubeJS removal covers them |
| Apothic Attributes | Keep. Its protection formula stops mattering (no protection enchantments); its attributes are how a few boons and linings talk to combat | No change |

#### 6. What the Enchanter becomes

Not a seller of effects: **the keeper of names and promises**, a notary with a dangerous practice. Three signature processes: **Reading** (laying a thing under the glass to see its deeds, its epithets, what it could be taught and what deed it still lacks), **Binding** (the rite) and **Loosing** (atonement, unbinding, silencing a turned thing). Modulators, in the author's x-y-z sense: new witnesses open new geis families; new cord fibres open new boon families; and at the war stage the **standard**: one name bound to a banner and shared by every weapon forged from one heat of metal, under one geis kept or broken by the whole company. That last is how enchanting meets automation. The factory's problem becomes keeping a lot pure from furnace to crate, because one stray billet in the batch is one weapon that does not answer to the name.

**For the player who builds.** Nothing here is asked of her: crude and decorative things keep no ledger and make no promises. What it offers is the part with no fighting in it. Shears with a clean hand, a sickle that keeps the virtue of her herbs, a cloak lined with spun gold that can itself be named, a lost trowel that rattles when called. And the rite is a small ceremony at her own hearth, with a cord whose colour she chose.

### Cost

- **Data:** every deed, epithet, geis and witness (a trigger plus a predicate each); the rune-to-boon and fibre-to-family tables; all text.
- **Java:** the ledger and its event listeners; the geis state machine; the rite and its sentence screen; the cord on the item model; each boon's behaviour. About a third of boons are "on this trigger, play that sound or apply that effect" and can be data; the rest are code.
- **How much:** two to three weeks for the engine, then a day or two per coded boon. A first dozen: four to six weeks in all.
- **Riskiest unknown:** watching geasa without false alarms. "The last ore of a vein" needs a bounded search each time an ore breaks; "another hand" must decide what a deployer is (I say it counts: bound tools resent machines, which also keeps personal enchanting and factory work cleanly apart).

### Discoverability

- **The tooltip is the sentence**, in plain words: "It knocks toward tin. It must never take the last of a vein. Kept."
- **Reading** shows what a tool could be taught, and for the nearest misses, what it still has to do ("It has not yet worked below the slate").
- **EMI** gets a generated category, one card per boon (tool kind, epithet, cord rune, fibre) and one per geis (witness, promise, atonement), from the same data files the engine reads, so the viewer cannot drift from the truth.
- **The strain warning** teaches each geis's edge the first time the player nears it.

## 2. Metal qualia

**In short.** Five axes and no more. On **stock** (blooms, ingots, sheet): **purity** (1 to 3) and **origin** (bog, mountain, star, cold, salvage). On **parts** (heads, blades, plates, springs): also **temper** (the real oxide colours: straw, bronze, purple, blue, read off the item's tint), **work** (cast, wrought, folded) and one **infusion** (what the metal took in at the quench or in the chest: carbon, moonwater, storm and so on). Each changes behaviour: hard tempers chip, soft ones bend; cast parts shatter, wrought ones fail slowly; cold iron cannot be named and kills magic near it, which becomes a factory layout rule (the **iron shadow**). Measurement is physical: sparks at the grindstone, the ring of a dropped billet, the streak on a touchstone, the temper colour itself. Rejected as separate axes: grain, carburisation depth, inclusions, age (each folds into one of the five).

### The directions

| | A. Five worked axes | B. Pedigree only | C. Temperament | D. Composition by ratio |
|---|---|---|---|---|
| **Source** | Workshop metallurgy: temper colours, quench media (Theophilus, *On Divers Arts*), laid steel, pattern welding, the tatara; the touchstone and the hallmark | The Kalevala's origin of iron; Narsil reforged; Wayland filing Mimung to dust, feeding it to geese and smelting what came out (*Þiðreks saga*) | The Masamune and Muramasa legend: two blades in a stream, one cutting every leaf, one only what deserved it. Metal takes the maker's character | Bronze Age practice; bell-founders' and gunfounders' recipes |
| **How it plays** | A few properties, each caused by one act, read by one instrument, felt as one behaviour | The metal carries a list of what was done to it; consumers look for steps in the list | Conduct during forging (patience, interruption, anger) sets a disposition that shows later | Alloys are continuous mixtures; properties follow the percentages |
| **The decision** | Where on each trade-off this part should sit for the job it will do | Which route to take | How to behave at the forge | The charge calculation |
| **What goes wrong** | The wrong temper for the work: it chips, or bends. Regrind, re-temper, or accept it | A step missing: start over | A sullen blade, with no clear way to know why | An off-spec melt: dilute and re-melt |
| **Verdict** | **Pick** | Loses: histories fragment stacks without limit and offer nothing to tune. Its best part, "what it was before", survives as origin and as inherited epithets | Loses: unreadable, so it plays as a random affix. Its best part survives as birthmarks (section 1) | Loses: it is arithmetic, and TerraFirmaCraft has done it well (from memory, **[unverified]**) |

### The five

| Quale | Values | How the player causes it | How it is measured | In a tool | In a machine part | In trade |
|---|---|---|---|---|---|---|
| **Purity** (stock and parts) | 1 to 3 | Refining acts: roasting, cupellation on a bed, fluxing, and **folding**, which raises purity a step and burns carbon out a step, as it truly does. So clean steel has to start over-carburised, and the charge is planned backwards | The **ring**: drop a billet on the anvil and hear dull, clear or bell. Precious metals: the streak on a **touchstone** | Impure edges chip under less provocation, and cannot be made thin (no leaf, no fine wire, no razor) | Impure gears and dies shed swarf and wear a factory filler down faster | Courts buy purity 3 silver; a punched **hallmark** certifies it, and a false one is fraud |
| **Origin** (stock and parts) | bog, mountain, star, cold, salvage | Where it came from. It cannot be changed, only diluted: any melt containing cold iron is cold | Known if you won it. Bought or salvaged metal is unknown until assayed | Decides whether it can be named at all (section 1) and which epithet it is born with | **Cold iron casts an iron shadow** (below) | Provenance is a price. Star iron is sold by the story |
| **Temper** (parts only) | straw, bronze, purple, blue, and **differential** | After the quench a part is glass-hard and useless. It is warmed on a tempering bed and the colours run across it in order; the player takes it off at the colour wanted. Overrun to grey is dead soft: harden again. The machine route is the catalogue's graded heating, one exact heat per colour | **By eye**: the colour is on the item | Straw holds an edge longest and chips on anything too hard. Blue never chips; it bends, and a bent tool pulls off line until straightened over a stump. Purple and bronze sit between | Springs must be blue. Dies and draw-plates must be straw. A gear wants purple | Rarely sold: a temper suits a job, not a market |
| **Work** (parts only) | cast, wrought, folded | How the shape was got: poured, hammered, or stacked and welded | The **etch** shows a folded pattern; a cast surface shows its skin | Cast parts fail all at once (they shatter, leaving shards that can be reforged). Wrought parts fail by degrees. Folded parts show their pattern and never hide a flaw | Cast is right for big, still, compressive things (frames, bells, anvils); wrong for anything that flexes | Pattern is the smith's signature and sells as one |
| **Infusion** (parts only; one at most) | none, moon, storm, mist, ash | What the metal took in at its last heat: quenched in moonwater; struck by lightning as it cooled; soaked in glimmermist; case-packed in the charcoal of a fae wood | The **spark**: on a powered grindstone each throws a different spark, in colour and in branching | Each is an **affinity**, not a damage type. Moon works fae fibre and glamoured ore without spoiling them. Storm draws loose iron to itself, and draws lightning too (natural lodestones are thought to be iron ore magnetised by lightning strikes). Loose iron includes what rides a belt: true iron leans toward storm iron as it passes, and a glamoured fake does not. Mist never rusts and takes a magic dye, which bare metal otherwise cannot. Ash cannot be stolen or copied by fae hands | Moon-infused cutters for the moon-silk line; mist-infused pipe for glimmermist; ash-cased locks | Sold to those who need the affinity |

**Differential temper** is the top of the craft and deliberately needs three professions: the Mason's clay painted on the spine, the Smith's quench, the Metallurgist's steel. The clay slows the spine's cooling, so one part comes out with a straw edge and a blue back, the only way to own a blade that neither chips nor bends. It is the Japanese hamon, and the line shows on the item.

**The quench is deterministic.** Medium against purity gives a known result, printed in EMI as a small table: brine hardens most and cracks anything below purity 3; water cracks purity 1; oil cracks nothing and cannot reach straw. A crack is a named flaw on the part (it will shatter at the first hard blow), visible at once, never a hidden dice roll. The player is planning, not gambling.

**The iron shadow.** Cold iron suppresses fae processes within a few blocks: glimmermist carried in a cold-iron pipe arrives as plain steam, moon moths will not lay near it, a marriage vessel (section 4) stalls, a named tool on a rack beside it falls silent. Steel is the strongest structural metal the player has, and it is exactly the one that cannot stand next to the delicate work. So a factory has a hard side and a soft side, bronze and silver machinery where the magic is, and a reason to care which metal a frame or a filler is made of. This is the metal branch's spatial problem, the equivalent of retting needing somewhere for its miasma to go.

**Fillers carry qualia.** The vision's factory growth is "more modules, bigger frames, higher-tier fillers". I would make a higher filler tier *the same filler made of better-worked metal*, read from its qualia, instead of a new block. Then everything in this section matters at Factorio scale without one tool being involved, and the engineer who never forges a sword still has every reason to run a clean, well-tempered line.

### Where I stop, and why

Five axes, because each has its own **act**, its own **instrument** and its own **behaviour**, and I cannot find a sixth that does. An axis without an instrument is a spreadsheet column. Rejected as separate axes: grain (it is work), carburisation depth (carbon is the alloy's identity here: bog iron, blister steel and tatara steel are different materials already), slag inclusions (purity), age (it lives on the item as epithets, not in the metal), fold count beyond "folded" (a number with no behaviour).

Only purity and origin ride on **stock**, so belts and vaults see at most fifteen kinds of an ingot in theory and two or three in practice. Temper, work and infusion exist only on parts, which do not stack anyway. A named thing melted down alone passes one epithet to what is made from it; mixed with anything else it passes nothing. That is the shards-of-Narsil rule, and it costs nothing in stacks.

**Mixing collapses; it never multiplies.** A melt takes the lowest purity that went into it. Metal of unlike origins melts to salvage, and any cold iron in the charge makes the whole melt cold. So a careless works drifts toward a single kind, purity 1 salvage, which stacks perfectly and is worth least, and keeping lots apart is something the engineer does on purpose, for a reason, on the lines where it pays. Any step that joins two quality-carrying inputs (alloying above all) runs in one of the pack's own vessels, where the result is computed, never in a Create machine, where it would need one recipe for every pairing (section 10, risk 2).

**For the player who builds.** Metal qualia stay out of her way: no building block asks for a purity or a temper. What reaches her is on the surface. Temper colours and folded patterns are finishes she can choose for the look of a thing (a blue latch, a pattern-welded door band), and a bell's tone follows its bronze.

The pack's seven classical metals (gold, silver, quicksilver, copper, iron, tin and lead are all present, per the materials concept) are the seven planetary metals of the alchemists. Section 4 and the Almanac (section 7) use that.

### Cost

- **Data and scripts:** the qualia definitions; the quench table; carry rules on Create steps (through the library's templates, section 7); the tempering bed, quench trough and powered grindstone as script or Multiblocked2 blocks.
- **Java:** only the library (the component, the tint by temper, the iron-shadow condition).
- **How much:** two to three weeks after the library exists, for the bog-iron line end to end.
- **Riskiest unknown:** whether strict-match recipe variants on Create steps stay manageable in number once purity and origin both ride on stock (the textile plan's check A2 asks the same of cloth). The mechanism itself is sound: Create 6.0.10's processing recipes take ordinary ingredients, so NeoForge's component ingredient with its strict flag applies, and their outputs carry a component patch **[checked: `ProcessingRecipe`, `ProcessingOutput`, `DataComponentIngredient`]**. What is untested is the count, and how belts, filters and the viewer behave under it.

### Discoverability

Temper is seen. Purity is heard. Infusion throws sparks. Everything the player made shows as coloured pips on the tooltip. EMI shows each carried quale as a badge on one collapsed recipe and prints the quench table and the iron shadow's radius as information pages. Jade names the colour on the tempering bed as it runs.

## 3. Repair, degradation and lining

**In short.** Equipment is an **assembly**: working metal, carrier (haft or garment), joint, and wrap or lining. Each part has a few named states with *symptoms* instead of a durability bar: an edge goes keen, dull, chipped; a haft goes sound, loose, cracked; plates dent and rust; a lining packs down, tears, soaks. Symptoms are things that happen (a loose axe head rattles and can fly off; dull shears lower the grade of the cloth they cut; a torn lining lets the next blow through). Repair is diagnosis, then the right craft at the right place: whetstone in the field, powered grindstone for chips (each regrind takes metal, and a much-ground sword becomes a knife that keeps its name), wedge or re-haft, needle and thread of the right grade, lanolin against rust. Repairs leave **visible marks** and add epithets. Armour is built on the Tailor's garment, so **fabric quality is how many heavy blows the lining takes before the metal starts to suffer**, and fabric grade and dye decide what the lining does (wool silences, sea silk never soaks, dyed moon silk carries the magic). The vanilla anvil screen goes; the anvil stays as a work surface. Durability, Mending and Unbreaking go. A household brownie mends one small thing a night for a bowl of cream: the gentle path.

### The directions

| | A. The assembly and its symptoms | B. The keeping | C. Becoming, not repairing | D. Jams and field-stripping |
|---|---|---|---|---|
| **Source** | Armourers' and wheelwrights' practice: every trade repairs by part. The arming doublet to which plate was tied. Lanolin and linseed as rust-proofing | Japanese sword care (powder, clove oil, a set order); *hari-kuyō*, the memorial service for broken needles; *tsukumogami*, tools that turn spiteful after long neglect | *Boro* (cloth patched for generations), *kintsugi* (the break mended in gold and shown), the ship of Theseus, swords ground down into knives | Far Cry 2, S.T.A.L.K.E.R. |
| **Minute to minute** | Use wears the part doing the work, and misuse wears it fast. Each part shows named states with symptoms. Mend the part that is wrong with the craft that fits it | Gear wants attention on a rhythm: cleaned, oiled, rested. Kept gear thrives; neglected gear sours | Nothing returns to new. Every regrind, patch and splice changes the item for good, and "repair" means choosing what it becomes | The weapon fails mid-fight; a quick action clears it |
| **The decision** | Fix now or push on; field fix or proper fix; which mark to leave | How much kit you can keep up | What to let this thing turn into | Carry spares |
| **What goes wrong** | Small faults cascade (below) | A neglected tool turns on its keeper | You grind away the thing you loved | It jams when it matters |
| **What a visitor sees** | A bench with a shield laid open on it; a grindstone throwing sparks; a rack where one axe has a pale new haft | A row of kit laid out on oiling day | A knife with a sword's name | Nothing |
| **Verdict** | **Pick** | Loses as the core: scheduled chores. Its brownie stays as the gentle path | Not a rival but a rule, adopted into A: repairs leave marks, and metal ground away is gone | Loses: done, and it is a timer that punishes |

### The pick: assemblies with symptoms, mended by part, marked by mending

#### Parts and their states

A tool or weapon is working metal, a haft, a joint and a wrap. Armour is a garment with plates on it (section 6). Each part has three or four named states. There is no bar anywhere.

| Part | States | The symptom (what actually happens) | What causes it | Field fix | Proper fix |
|---|---|---|---|---|---|
| **Edge** | keen, working, dull, chipped | Dull: blows *glance* (a swing that does nothing, with its own sound), and what it harvests is bruised: dull shears lower the quality of the cloth layers they cut, a dull sickle lowers a herb's potency. Chipped: it tears; drops come damaged or not at all | Dulling is slow honest wear. Chipping is always a *provocation*: a straw temper struck on something too hard, an axe put to stone | Whetstone, anywhere (dull to working) | Powered grindstone takes out chips and **takes metal with them** |
| **Body** | true, bent, cracked | Bent (soft tempers): the tool pulls off line, so the block beside the one aimed at is struck now and then. Cracked: it will shatter at the next hard blow, and says so | Bending: levering and overloading. Cracks: a bad quench, or a cast part asked to flex | Straighten a bend over a stump with a mallet | Forge-weld with flux, rivet a plate over it, or mend it in gold (below) |
| **Haft** | sound, loose, cracked | Loose: the head rattles audibly, and on a heavy swing it can **fly off** and land some blocks ahead. Cracked: it will break, and the break stings the hand | Loosening: heavy blows, faster in a haft fitted green (section 5). Cracks: glancing blows that land the haft on the work | Soak the head in water (swells the wood for a day: real practice, and it truly is temporary), or drive a wedge | Re-haft. The head, the name and the deeds stay; the tool earns Thrice-Hafted in time |
| **Joint** | tight, working, failed | A failed lashing or glue line lets the form shift or drop | Glue fails wet; lashings fray; rivets rust | Re-lash | Remake the joint |
| **Wrap or cord** | whole, frayed, parted | Frayed: the grip slips in rain, and a bound boon flickers. Parted: the boon sleeps | Use, wet, fire | Bind it with tow | A new wrap or cord from the Tailor |
| **Plates** (armour) | sound, dented, rusted, holed | Dents are harmless until they stack; a rusted plate pits and becomes permanently thin; a holed plate lets a share of blows through at that place | Dents: blows the lining could not take. Rust: wet and unoiled, far worse in bog miasma | Oil with lanolin or linseed (both byproducts of the textile chain) | Planish dents on a stake; scour rust and lose a little plate; patch holes |
| **Lining** (armour) | lofty, packed, torn, soaked | Packed: it absorbs less. Torn: plates shift, and blows find the gap. Soaked: heavy, cold, and it rusts the plate over it | Blows; water; time | Dry by a fire; stitch a tear | Re-pad or re-line at the bench with cloth of the right kind |

**Faults cascade, and that is the content.** A dull axe glances. Glancing blows land on the haft. The haft loosens. A loose head flies off, into the pond. None of this is random: each step has a cause the player could have removed, each has a tell before it bites, and the story of the afternoon it all went wrong at once is the kind told to a friend.

**Wear comes from what you do, not from a count.** A player who never puts an axe to stone, oils plate before the bog and keeps an edge honed will see tools last a very long time. Degradation teaches the use of the thing.

#### What fabric does inside armour

I read the textile plan's two numbers this way (it leaves both open): **quality** is soundness, **grade** is fineness.

- **Quality is how many heavy blows the lining takes before the metal starts to suffer.** The lining is the sacrificial part by design. Good padding means plates do not dent; cheap padding packs down in one fight and the dents begin. Cloth is cheap to replace and plate is not, so the Tailor is who keeps the Smith's work alive.
- **Grade decides whether the lining can carry anything beyond padding.** A magic dye's effect rides on the lining and nowhere else: bare metal cannot hold it (section 2, unless mist-infused). Coarse cloth holds a dye's colour; only fine cloth holds its effect.
- **Fibre decides what the lining does**, as a behaviour:

| Lining | What it does |
|---|---|
| Wool | **Silence.** Padded armour makes no vibration. Vanilla already says wool muffles sound; this carries that rule onto the body, against sculk and against any pack creature that hunts by ear. Lanolin-rich wool also sheds rain |
| Linen | **Clean.** It does not hold miasma or reek: the cloud's effect ends when the wearer steps out, where other linings keep it lingering a while |
| Thistledown | **Light.** The whole harness is unburdened: no penalty to swimming, no louder fall |
| Moon silk | **Seeming.** The one lining that carries a dye's effect at full strength, and the one a glamour will sit on |
| Sea silk | **Dry.** It never soaks, so the plate over it never rusts from within |
| Spun gold | **Oath-cloth.** A garment lined with it can itself be named and bound like a tool |

**A shield's face is a lining by another name.** The cloth glued over a shield's boards obeys the same three rules: its quality is how many heavy blows it takes before the wood under it takes any, its grade decides whether it carries a dye's effect or only its colour, and its fibre decides what it does. It is also what holds a cracked board in place until the fight is over, which is why real shields were faced.

#### Repair: diagnosis, material, craft, place, person

- **Diagnosis** is looking. In the hand, the tooltip lists each part's state in words. Laid on a **mending bench** the item opens out, part by part, in the world, and each fault names what would mend it.
- **Material** must suit the part: thread no coarser than the cloth it sews, a wedge of dry wood for a green haft, a patch plate no purer than it needs to be.
- **Craft and place**: a whetstone works anywhere; chips need a grindstone on rotation; dents need an anvil and a stake; a weld needs a forge heat and flux from the Alchemist; a re-line needs the bench.
- **Person**: before the player has a craft, that profession's master will do the repair for a favour. On a server, a friend can; a tool mended by another hand earns Stranger's-Hand, which is an epithet and so opens boons no solitary player's tools can have.

**Repairs leave marks, and marks are history.** A scarfed haft shows its splice. A patch shows the patch cloth's own dye and pattern. A riveted plate shows its rivets. A cracked part can be **mended in gold** (lacquer from the Alchemist, gold from the Metallurgist): costly, plainly visible, as strong as new, and it earns Gold-Seamed. Because epithets are the vocabulary of naming (section 1), a much-mended thing can be bound in ways a pristine one cannot. Damage is not only loss here; it is how an item becomes itself.

**Metal ground away is gone.** A blade has stock for a few regrinds. After the last it is **thin** and becomes the next smaller thing: a sword a long knife, a scythe a sickle, a felling axe a hatchet. It keeps its name and its deeds and changes its verb. The choice between grinding out a chip and living with it is real, and so is the day the player decides to forge new steel onto an old name instead (Twice-Forged).

#### The gentle path: the brownie

A hearth, a shelf beside it, a bowl of cream set out at dusk. In the morning one small fault on one thing left on the shelf is put right: an edge honed, a head tightened, a tear stitched, rust wiped. It cannot do forge work. Two rules from the tales: nobody sees it done (the shelf must be unwatched), and it must never be paid in clothing. Leave a garment as the offering and it takes the garment and is gone from that house for good. For the player who builds and never forges, this is the whole of repair: keep a nice hearth.

#### What happens to the vanilla pieces

| Thing | What happens |
|---|---|
| Durability | Assembled equipment shows none and spends none. NeoForge lets an item answer every "damage this stack" call itself (`IItemExtension.damageItem`, present in 21.1.265 **[checked]**), but only for a stack that counts as damageable: the patched `ItemStack.hurtAndBreak` tests for the durability components first and asks the item second **[checked: read in the bytecode]**. So an assembly carries a durability it never shows: the item answers zero to every call, so the stack loses nothing; it hides the bar (`isBarVisible` and `isDamaged` are the item's to answer **[checked]**); and it treats the call as a wear event. The call brings an amount and a wielder, not a cause, so wear is routed from the cause's own event (a block broken, a blow landed) and the damage call is only the net that catches other mods' uses. What else treats such a stack as damageable (two-in-the-grid repair, sorting mods, the advanced tooltip's durability line) is **[unverified]** and each needs a look. At its last state an assembly **comes apart into its parts**; it never vanishes |
| Crude tools | Keep vanilla durability and vanish when spent. That is what makes them crude |
| The anvil | The block stays as the Smith's work surface. Its screen (combine, repair, rename) is closed: NeoForge's anvil event **[checked: `AnvilUpdateEvent` exists]** can refuse every combination, and the block's use is taken over by the pack |
| Mending | Gone. Its niche is the brownie, and the living haft (a haft linked by sympathy to its parent tree tightens itself while the tree lives; section 7, links) |
| Unbreaking | Gone. Its niche is choosing the right temper and a good lining |
| Other mods' damageable items | Unchanged: vanilla durability, and vanilla's two-in-the-grid repair still works for them |

A cut-first extension, named so it is not mistaken for core: **wetness** as a general state (rain and swimming soak cloth, fire and sun dry it, soaked wool in rime gas freezes stiff). It multiplies joins with the gas engine and it is one step past what the first version needs.

### Cost

- **Data:** every part, state, symptom threshold, cause and fix; the lining table; the mark overlays.
- **Scripts or Multiblocked2:** the grindstone, the stake, the bench's recipes.
- **Java:** the assembly component and wear routing (library), the symptoms (glance, fly-off, pull, gap), the bench's open view, the brownie.
- **How much:** three to four weeks after the library, for tools; two more for armour.
- **Riskiest unknown:** not technical. It is **how often a symptom should fire before it stops being a story and becomes a nag**. That number can only be found by playing, which is why the build sequence stops here for a week.

### Discoverability

Symptoms are heard and seen before they cost anything. The tooltip speaks in words, never bars. The bench names the fix. EMI gets a generated Mending category (state, fix, material, station) from the same data.

## 4. Alchemy at the textile baseline

**In short.** Paracelsus's three principles as the data model, a living vessel as the process. Every reagent is separated into **salt** (the fixed body: ash), **sulphur** (the virtue: an oil) and **mercury** (the volatile spirit: a gas, in the gas engine). A preparation is one item carrying which source gave each of the three, so chimeras are possible without a thousand items. The three are not mixed: they are **married** in a sealed vessel kept at a gentle heat, which passes through the Great Work's colours (black, white, yellow, red) in view, must be let breathe at the right stage, and bursts or dies if mishandled. The vessel's metal matters (the seven planetary metals are all in the pack), so the Metallurgist's purity bounds the Alchemist's clarity. Products are mostly *reagents for the other crafts*: quench media, mordants, glues, fluxes, inks, varnish, and medicine that treats named conditions. Signature complications for the other branches are listed as a table.

### The directions

| | A. The three principles | B. The living work | C. The table of affinities | D. Signatures and hours |
|---|---|---|---|---|
| **Source** | Paracelsus's *tria prima* and the spagyric method: separate a thing into salt, sulphur and mercury, purify each, recombine | The Great Work as husbandry: Maria the Jewess's water bath, the athanor's slow constant heat, the sealed "philosophical egg", the colour stages (nigredo, albedo, citrinitas, rubedo), Ripley's *Twelve Gates* | Geoffroy's *Table des rapports* (1718): what displaces what from a compound | The doctrine of signatures (a plant's look tells its use); Pliny on the druids' sixth day of the moon; the seven planetary metals and their days |
| **Minute to minute** | Three parallel lines out of every reagent, then a choice of which three to put back together | Tending vessels: feeding, warming, sealing and unsealing at the right colour, keeping lineages alive and apart | Designing a separation as a chain of displacements | Gathering the right thing at the right hour into the right metal |
| **The decision** | Whose body, whose virtue, whose spirit | When to open, when to seal, what to seed from | The order of reagents | When and with what |
| **What goes wrong** | A spirit lost to the air; a salt contaminated | A vessel bursts, or dies to a dead head | A wrong order locks the product up | A day's wait |
| **Verdict** | **Pick, as the data model** | **Pick, as the process** | Loses for alchemy: it is a logic puzzle with nothing alive in it. It belongs to the Metallurgist's parting of silver, where it is true | Kept as two modulators (the vessel's metal, the Almanac day), not as a system: alone it is a calendar gate |

Nearest thing in Minecraft, honestly: Thaumcraft's aspects, which also break items into essences and recombine them (from memory, **[unverified]** for current versions). The difference is that there the essences are the content; here the three principles are a *carrier* whose content is the other professions' materials.

### The pick: three principles, married alive

#### The data model

A **preparation** is one item carrying five small values. It replaces what would otherwise be hundreds of potion and treatment items.

| Value | What it is | Kinds | What it decides |
|---|---|---|---|
| **Sulphur** | The virtue: an oil pressed or steeped from the source | A dozen to start: refusing fire, refusing rot, clinging, quiet, lightness, waking, sleep, true sight, and so on | **What** the preparation does |
| **Salt** | The fixed body: an ash, leached and crystallised | Five: potash (plants), soda (kelp and shore plants), bone ash, lime (shell), vitriol (metal) | **What it clings to**: flesh, cloth, wood, stone or metal |
| **Mercury** | The volatile spirit, driven off by heat | Four: ardent, lunar, sweet, sharp | **How it acts**: quick and brief; slow and lasting; only when warmed in; bitingly and for good, at a cost to the host |
| **Potency** | Grade | 1 to 3 | From how the source was gathered, and from lineage |
| **Clarity** | Quality | 1 to 3 | Capped by the vessel's metal purity and the glass |

**The salt is the join to every other craft.** The virtue "refuses fire" married on potash is a draught. On soda it is a soak for cloth: a lining that will not burn. On bone ash it is a wood finish: a forge roof that will not catch. On lime it goes into mortar. On vitriol it is a metal infusion, entering at the quench (section 2). One system makes medicine, textile finishes, timber treatments, mortars and metal infusions, and the Alchemist stops being a potion vendor and becomes the craft that moves properties between materials. The grid of virtue against salt has holes on purpose: where a virtue means nothing for a host, the marriage yields only dead head.

#### The mechanisms, held against the textile list

| Textiles have | Alchemy's equivalent |
|---|---|
| Fibres harvested with the right tool | **Gathering with virtue.** A herb's potency is set when it is cut: a keen sickle, the right hour, and (for the best) never touching the ground |
| Layers of up to 8, taken only with a special tool | **Salt pans.** Leached ash liquor evaporates in shallow pans and the crystals build as a layered crust, taken up only with a salt rake. Evaporation sheds steam, so pans under a roof drip |
| Retting that sheds miasma and fouls with nowhere to send it | **The spirit is a gas.** Each of the four mercuries leaves the still's head as a cloud in the gas engine and has to be *led* to somewhere cold to condense, as steam already condenses on ice. Each behaves differently: ardent rises fast and flashes at an open flame, so a careless still-house burns; sharp spirit eats the metal it touches and must be ducted in glass or lead; lunar sinks and condenses only on rime; sweet is heavy and gums what it settles on |
| Living things on timers (moths, worms, clams) | **The marriage.** Salt, sulphur and spirit are sealed in a glass egg and set in a gentle heat. Over minutes it turns black, white, yellow, red, in plain view. Black must *breathe* (it sheds rot gas; sealed, it bursts). White must stay *shut* (opened, it dies). Yellow wants *light* (sun or moon, by its mercury). Red must be *taken* in its window, or it over-ripens |
| Machine-to-machine handoff | **Still to receiver to egg**: a receiver imprinted to one still (the gas filter already imprints from a cloud) takes only that still's spirit |
| Grade and quality as data | Potency and clarity |
| Magic dyes with real effects | The preparations themselves; and the Tailor's dyes need the Alchemist's **mordants**, which is historically exact |

Three more of its own:

- **Gentle heats are places, not numbers.** A water bath (the water boils away as steam and must be kept up), a sand bath, an ash bath, and dung heat: a working compost heap from the Cultivator, the slowest and gentlest of all, which the old texts really used.
- **Lineage.** A pinch of a finished red work seeds the next of its kind, which then runs faster and clearer. A lineage is an asset to keep alive, and it is spoiled if a different work vents or bursts beside it. So a laboratory needs spacing and airflow, and a visitor sees rows of eggs at different colours with gaps between the kinds.
- **The vessel answers back.** Clarity is capped by the purity of the still's metal. Each metal tolerates some spirits and not others, as a small printed table: sharp spirit is held only by lead and glass; lead sweetens whatever is made in it and makes it slowly poisonous (the Roman *sapa*, and plainly labelled); bog iron blackens anything with tannin in it, which is a fault in a medicine and exactly how ink is made. All seven planetary metals get a use as vessels.

**Failure has uses.** A burst egg throws glass and releases its spirit (an ardent one as a fireball). A dead work is *caput mortuum*, which is a real pigment and polishing rouge: the Tailor and the Smith both want a little, so a beginner's failures are not waste.

**At scale** the marriage is a control problem the engineer will enjoy: an athanor line where valves open and close on colour, read from the vessel's state by a comparator or an observer. Nothing about it is a hidden timer.

#### What it makes

Mostly things the other crafts are waiting for: quench media and fluxes (Smith), mordants and fabric soaks (Tailor), glues, varnish and wood finishes (Carpenter), ink for the Enchanter's rune cards (oak gall, vitriol and gum: three professions in one bottle), lacquer for mending in gold, mortar additives (Mason), drilling fluids (Prospector), soil dressings (Cultivator). And **medicine that treats named conditions** (bleeding, grievous wounds, poison, miasma, and iron sickness in the fae), which is diagnosis-then-remedy, the same shape as repair. The war wants medicine by the crate, and its clarity will matter there (section 7, Dispatches).

**For the player who builds.** She needs no still. Gathering at the right hour with a keen sickle is hers already, and it is the half of alchemy that happens in a garden. What comes back to her are finishes: the preparation that refuses fire, on bone ash, for a thatched hall's timbers; the one that refuses rot, on soda, for curtains and awnings; varnish, ink and limewash. And a row of eggs turning black, white, yellow and red on a windowsill is furniture.

### The same test for the other branches

Each branch needs three or four signature complications of the textile kind: something alive or reactive, something spatial, a failure with consequences, and qualities as data.

| Branch | Its signature complications |
|---|---|
| **Metallurgy** | (1) The furnace is built for the run and broken open to get the bloom out; the catalogue's tatara already says so. (2) Slag is a fluid that must be tapped at the right moment and run downhill in a trench, where it freezes and has to be dug out. (3) Fumes: reek and argent, already in the engine. (4) **Heats must not mix**: one charge of metal is one lot, and keeping lots apart through a factory is the purity problem at scale. (5) Fuel has a species: charcoal from different timber classes burns to different heats (section 5) |
| **Smithing** | (1) Work has a heat window: a billet is a glowing block that cools, per the catalogue's quenching. (2) Temper is taken by eye, in time. (3) The quench bursts into steam, and its medium decides the result. (4) The smith's own tools (dies, draw-plates, files) are smith's products that wear by their own qualia, so the craft has to bootstrap itself |
| **Masonry and glass** | (1) A kiln has hot and cool places, so *where a piece is stacked* decides how it fires. (2) Glass must anneal down a gradient or it shatters: a long lehr with a belt through it is a natural Create build. (3) Lime is alive: slaking is violent and throws steam, putty improves for months in a pit, and mortar sets only by taking carbon dioxide from the air, which the gas engine can supply or starve. (4) Arches need the Carpenter's wooden centring until the keystone is in. (5) Glass colour comes from metals: cobalt for blue, gold and tin for ruby |
| **Cultivation** | (1) Grafting: rootstock and scion as data on a sapling (the bench is already noted as needed). (2) Soil tires; rotation and dressings restore it. (3) Pollinators are creatures with needs; the moon moths are the pattern. (4) **The last sheaf**: a field cut to the last stalk is tired next year, unless the last sheaf is left standing or bound into a corn dolly and kept indoors till spring. The harvest custom of half of Europe, and a tithe the player can see |
| **Prospecting** | (1) Signs before ore: indicator plants over a lode, and stream sediment that gets richer upstream until the lode is found. (2) Veins have a strike and a dip, and a rich shoot within them. (3) Workings fill with firedamp, bad air and water; dewatering a mine is the historical reason engines exist. (4) Pit props: softwood props *creak before they fail*, which is why miners chose them over stronger oak. (5) Found ore is unassayed |
| **Carpentry** | Section 5: the shape of the tree, moisture that moves, joints that fail in their own ways, vessels whose wood flavours what they hold |

### Cost

- **Data and scripts:** almost all of it. The preparation's values, the virtue-by-salt grid, the vessel table, four gas rows, recipes with carry templates.
- **Blocks:** the still, the receiver, pans, the egg and the baths, as script or Multiblocked2 blocks on the library's process primitive.
- **Java:** none beyond the library.
- **How much:** four to six weeks for a first slice: one herb through all three roads, the marriage, and six virtues on two or three hosts.
- **Riskiest unknown:** the grid. Every filled cell is a behaviour on some other system's material, so the content cost is the product of virtues and hosts. Start narrow and let the holes be holes.

### Discoverability

The egg's colour is the progress bar. Jade says what the stage wants ("white: keep it shut"). EMI shows the grid as generated recipes (salt, virtue, spirit, host, result), the vessel table and the heats as information pages, and each world process as a world-interaction card.

## 5. The Carpenter

**In short.** The Carpenter owns the tree from the moment it falls: **reading**, **converting**, **seasoning**, **joining**. The signature, which only this pack can do because Dynamic Trees makes trees real branching structures: **compass timber**. Shipwrights walked forests looking for the natural crook that would make a knee. Here, where you cut a tree decides what you get: a long straight **bole**, a **crook**, a **fork**, a rare **burl**. A scythe snath wants an S-crook; a mill shaft wants nine straight blocks of oak; a dowsing rod is a hazel fork. Wood carries **class** (six timber classes mapped from species), **cut** (riven, flat-sawn, quarter-sawn), **seasoning** (green, seasoned, checked) and **figure**. Green against seasoned is a real choice, not a ladder. The Cultivator keeps the living tree; the Artificer keeps mixed-material mechanisms; the Carpenter supplies hafts, vessels, frames, patterns, props and charcoal to all eight others.

### The directions

| | A. The reader of trees | B. The keeper of moisture | C. The wright | D. The petitioner |
|---|---|---|---|---|
| **Source** | Compass timber: naval shipwrights surveying forests for naturally grown knees and crooks; hedgers and wheelwrights choosing a tree for one part (George Sturt, *The Wheelwright's Shop*) | Green woodworking: chair-makers driving dry tenons into green legs that shrink tight; a year's air-drying per inch; bog oak | The named wood trades: cooper, wheelwright, millwright, patternmaker, turner, collier | The Elder Mother, whose leave is asked before cutting ("give me of thy wood"); Erysichthon cursed with hunger for felling Demeter's oak (Ovid, *Metamorphoses* 8) |
| **Minute to minute** | Walk the wood looking at *shapes*. Mark a tree, cut at the place that yields the piece | Stack, sticker, roof, wait, turn. Choose what to make green and what dry | Build the wooden organs every other craft runs on | Ask, offer, replant; some trees say no |
| **The decision** | Which tree, and where on it | Green or seasoned, for this joint | Which wood class for which duty | What you owe |
| **What goes wrong** | A twisted bole that will not rive; the one good crook cut a block too low | Checks from drying too fast; mould from drying shut in | A cask of the wrong wood taints its contents | A debt |
| **What a visitor sees** | Trees with scribe marks; a rack of crooks and forks sorted by curve | A timber yard: roofed stacks at different ages, one mouldy | Casks, wheels, a saw frame, a pattern loft | An elder nobody will touch |
| **Verdict** | **Pick, as the signature** | **Pick, bounded**, as the processing depth | **Pick**, as the output | Loses as a profession; it is already the geasa of kind in section 1 |

Unlike the other sections these are not rivals so much as layers, and my position is about which one *leads*: **A leads.** B alone is waiting. C alone is a recipe list. A is the only one that makes the player look at a forest differently, and it exists only because this pack's trees are real structures.

### Domain: where the Carpenter starts and stops

| | Owns | Hands over |
|---|---|---|
| **Cultivator** | The living tree: species, grafting, coppice stools, training a sapling to grow a crook over years (as navy foresters did) | A standing tree |
| **Carpenter** | The tree from the fall: reading it, breaking it down, seasoning, bending, joining; things made wholly or mainly of wood; charcoal | Hafts, vessels, frames, patterns, props, casks, cogs |
| **Artificer** | Mechanisms of mixed materials: what the wooden frame, the metal part and the cloth belt become together | Machines |

I move **charcoal** to the Carpenter (colliers were woodland workers, and charcoal's quality is a matter of which wood). That gives the Metallurgist a standing dependency on the new profession from the first furnace.

### Compass timber: the shape harvest

With Dynamic Trees a trunk is a chain of branch blocks, each with a thickness, forking where the tree forks. The mod exposes each branch block's radius to other code **[checked]**. So a tree can be *read*:

| Shape | What it is in the tree | What it is for |
|---|---|---|
| **Bole** | A straight run of thick trunk with no large side branch. Its length is counted | Beams, masts, mill shafts, long hafts, anything riven. Length is the scarce thing |
| **Crook** | A run that turns | Scythe snaths, sled runners, plough beams, ship knees, the hoe's bent neck |
| **Fork** | A node where two limbs of like thickness part | Pitchforks, yokes, dowsing rods (hazel), the two-headed haft of section 6 |
| **Burl** | A rare swelling, on old trees only | Figured blanks for bowls, veneer and inlay: the builder's prize |

The player carries a **timber scribe** (the real tool foresters marked trees with). Pointing it at a tree shows what a cut *here* would yield: "a bole of seven, oak-kind", "a natural crook". The marked piece comes down as one timber item carrying its shape, length and class; the rest of the tree falls as ordinary logs.

Why this is worth the trouble: it turns forests into places with *particular trees in them*. The nine-block oak bole for a mill shaft is somewhere, and the player will remember where they found it. A hazel fork is a reason to go for a walk. It is exploration that the builder enjoys as much as the engineer, and nothing in it is a machine.

### What wood carries

| Value | Kinds | Caused by | Felt as |
|---|---|---|---|
| **Class** | Six: oak-kind (hard, rives, full of tannin), ash-kind (springy, takes shock), pine-kind (light, resinous, creaks before it fails), willow-kind (bends green, weaves), fruitwood (dense, fine, turns and wears well), and the fae woods (rowan, elder, hawthorn), each its own | The species, mapped by tag. The pack's tree inventory under `reference/research/` is the list to map from | Which duties it suits |
| **Cut** | riven, flat-sawn, quarter-sawn | How the bole was broken down. Riving is by hand with froe and mallet, follows the tree's own grain, and works only on a straight bole of a class that rives. Flat-sawing is a Create saw and takes anything. Quarter-sawing needs a saw frame that turns the log between passes | Riven hafts do not crack. Flat-sawn boards are cheap and cup. Quarter-sawn boards stay flat and, in oak-kind, show figure |
| **Seasoning** | green, seasoned, checked | The stack (below) | A real choice. Green wood rives, bends and carves; and a dry tenon in a green mortise shrinks tight with no glue. But a haft fitted green loosens within days (section 3) |
| **Figure** | plain, figured | Burls, forks and quarter-sawn oak-kind | Nothing technical. Figured wood is for the builder: panels, veneers, turned work, furniture that shows its tree |

A timber item also carries its shape and length until it is broken down.

### Signature processes and their modulators

1. **The Break-down** (bole to stock). *Start:* rive by hand, or flat-saw. *Later:* the saw frame (quarter-sawing, with the log to be turned), then the veneer knife (one figured blank becomes many faces), then steam (below). *Complications added:* sawdust to route (it is the Metallurgist's cementation packing and the ice-house's insulation); a twisted bole that binds the frame.
2. **The Stack** (green to seasoned). Boards build up in a **stickered stack**, layer on layer up to eight, on the textile principle. It needs air on two sides, a roof, and to be off the ground. It advances with world time even while the player is away. Too near a fire, it checks. Shut in, it moulds and sheds bog miasma. *Later:* a kiln (heat, a fan, and **steam** let in from the gas engine to stop the surface drying ahead of the core, which is how real kilns work); and the bog: oak-kind sunk in a bog beside bog iron turns, over a long while, to black, hard **bog oak**. That last ties the new profession to the pack's oldest material.
3. **The Joint.** How two pieces are held decides how the thing fails and how it is mended.

| Joint | Needs | Fails | Mends |
|---|---|---|---|
| Wedged | A wedge of dry wood | Loosens | Drive it again |
| Pegged | Riven pegs | Seldom | Knocks apart cleanly: the joint for anything to be repaired or moved |
| Green on dry | One green part, one seasoned | Never, once shrunk | Cannot be undone |
| Lashed | The Tailor's cord or rope | Frays | Re-lash anywhere |
| Glued | The Alchemist's glue | Lets go when wet or hot | Re-glue at the bench |
| Nailed or riveted | The Smith's nails | Rusts; splits the wood | Draw and replace |

4. **Bending and coopering** (a modulator family on the three above). A steam chest that works while its cells hold steam bends green stock into bows, rims and staves. Casks, tuns and vats are the vessels of the other crafts, and **the cask's class enters what it holds**: tannin from oak-kind, resin from pine-kind. The Alchemist's steeps and the retting and dye vats all sit in the Carpenter's work.

### What the other eight need from it

| Profession | Needs |
|---|---|
| Metallurgist | Charcoal by class; bellows boards; wooden patterns to cast from; launders and troughs |
| Smith | Hafts and helves; the anvil's stump; the quench tub; the trip hammer's beam |
| Artificer | Frames and cases; fruitwood cog teeth (millwrights used apple); shafts; bearings |
| Cultivator | Trellis, hives, cold frames; and gives back coppice poles and trained crooks |
| Alchemist | Casks, racks, the screw press; hardwood ash for potash; oak bark and galls for tanning and ink |
| Enchanter | Witness posts of fae wood; the **split tally** (a stick notched and split so the halves match only each other: the medieval receipt, and a ready-made sympathetic pair) |
| Prospector | Pit props (pine-kind, because it creaks first); sluice boxes; ladders; the hazel fork |
| Tailor | Looms, wheels, shuttles and bobbins, tenter frames, the moths' bamboo frames |
| Mason | Centring for arches, scaffolding, brick moulds, kiln fuel |

**For the builder:** figure is hers. Riving, carving and joining by hand need no machine (pillar 1), decorative wood never warps or wears, and the most beautiful panels in the pack come from the one burl walnut somebody found on a walk.

### Cost

- **Java:** the tree reading and the shape harvest, as an addition to the pack's own mod, pinned to the Dynamic Trees version like a Fixes entry. One to two weeks.
- **Data:** species-to-class tags for every tree in the pack (generated from the tree inventory, then corrected by hand).
- **Scripts, Multiblocked2 and the library:** the stack and kiln (processes), the saw frame and steam chest (machines), joints (assembly data).
- **How much:** four to five weeks in all.
- **Riskiest unknown:** taking one shaped piece out of a tree that Dynamic Trees is felling. The mod publishes no "tree felled" event (its event package holds registry, seed, sapling and generation events only) and its branch block posts none **[checked]**. But its branch block's `destroyBranchFromNode` returns a record that is nearly the whole of what the shape harvest needs **[checked: fields and methods read]**: the species, every destroyed branch's position relative to the cut, its radius and its connections, the end points, the trunk height, the cut position and direction, and the wood volume, a plain object with public methods to add to or scale it. So the shape of what fell (how long the straight run, where it turned, where it forked) can be read from the record after the cut, with no walk of the live tree, and the piece taken out can in principle be paid for by lowering the volume the log drops are made from. Two things remain **[unverified]** and are the first spike: that the log drops are computed from that volume *after* a point the pack's mod can reach (a mixin on the method that calls it is the likely hook, and Faetouched Fixes already ships mixins), and how leaves and the falling-tree animation behave when a piece is withheld. The scribe's preview on a standing tree is the easy half: each branch block answers its own radius **[checked]**. Also open from the materials concept: no mod supplies a rowan, so the fae woods need at least one new species.

### Discoverability

The scribe is the teacher: it names what it sees. Jade on a stack says its state and what is wrong ("no air on the north side"). EMI shows class tags on every wood input, the conversions with their carried values, and the stack, kiln and bog as world-interaction cards. A Ponder scene (Ponder for KubeJS is installed) shows a stack being built right and wrong.

## 6. Equipment building: the wright's grammar

**In short.** No part builder, no pattern, no stat matrix, no slots. A tool is a **haft shape** plus one or two **metal forms** fixed at a position and an orientation with a **joint**. There are six forms (wedge, spike, blade, plate, hook, mass). *What the tool is follows from the geometry*: a wedge on the end of a short haft with its edge in line is an axe; turn the edge crosswise and it is an adze; a hook on a long pole reaches fruit and leaves; a plate crosswise on a crook is a hoe. Nobody tells the player the list: the trestle shows what the thing in front of them *would do* as they compose it. Armour uses the same idea on a different chassis: the Tailor's garment, with plates pointed or riveted to it. Nearest precedent, honestly: Tears of the Kingdom's Fuse. Tinkers', Tetra and Silent Gear all assemble parts into a fixed schema of tool types; none derives the tool from the arrangement. Cost: the largest single piece here, six to ten weeks in Java, mostly the composite renderer and the verbs.

### The directions

| | A. The wright's grammar | B. The pour | C. Heats and blows | D. Tillering |
|---|---|---|---|---|
| **Source** | The history of hand tools itself: the same few shapes of iron on different sticks (adze and axe are one wedge turned a quarter; the English bill is a hedger's billhook on a pole). Brokkr and Sindri forging Mjölnir with its handle too short because the bellows stopped (*Skáldskaparmál*) | Bell-founding: pattern, loam mould, burn-out, pour, break-out (Schiller's "Song of the Bell"; the bell sequence of Tarkovsky's *Andrei Rublev*) | The smith's sequence of drawing, upsetting, bending, punching at a welding heat | The bowyer's tiller; hanging an axe; peening and setting a scythe to its mower |
| **Minute to minute** | Clamp a haft in the horse. Offer a form to its end, in line or crosswise. Fix it with a joint. See what the thing now is | Carve a pattern, invest it, lay runners and vents as blocks, pour, break the mould | Strike a glowing workpiece in the right order before it cools | After assembly, adjust in small strokes and feel each change |
| **The decision** | Which shape, where, which way round, on what stick, held how | How to gate and vent the mould | The order of blows | Where on each trade-off to set it |
| **What goes wrong** | It is not what you meant: knock the wedge out and turn it | Misruns and blowholes; re-melt | A cold shut; reheat | Over-adjusted; start again |
| **What a visitor sees** | A horse with a half-made thing in it; a wall of odd tools nobody else has | A casting pit, glowing | An anvil | A tiller on the wall |
| **Has it been done?** | Not in Minecraft that I know (**[unverified]**). Nearest in spirit: *Tears of the Kingdom*'s Fuse | Yes: channels, tables and basins are Tinkers' Construct's own second half | Yes: TerraFirmaCraft's anvil; Vintage Story's smithing (from memory, **[unverified]**) | Partly, as tuning screens |
| **Verdict** | **Pick** | Loses for tools because it mirrors Tinkers'. Kept for what is truly cast: bells, frames, and the patterns the Carpenter cuts for them | Loses: done, and it is a minigame laid over a recipe | Loses as the core (sliders by another name). One piece kept: the **hang**, the orientation chosen at assembly |

### The pick

What made early Tinkers' Construct feel new was not parts. It was that the player discovered tools were *made of decisions*, and that the result was theirs. The way to give that feeling again is not a better part system; it is to remove the list of tools altogether.

#### Six forms, six hafts and a board, four mounts, two orientations

**Forms** are simple shapes the Smith forges from stock. Each has one verb.

| Form | Verb | In line on a haft's end | Crosswise | Elsewhere |
|---|---|---|---|---|
| **Wedge** | splits | Axe (short haft), felling axe (long) | Adze: hews a log in place into a beam, hollows a trough | Hand-held with no haft: a splitting wedge, driven by a mass |
| **Spike** | pierces, pries | Spear point, awl | Pick | With a wedge on the same eye: a pick-mattock |
| **Blade** | slices | Knife (stub), sword (short), glaive (long) | On a long crook: a scythe, which reaps a swath | Along a stub with two grips: a drawknife |
| **Plate** | lifts, spreads | Spade, shovel; on a long pole, a **peel** that reaches into a hot kiln or forge and takes the work out | On a crook: a hoe | Small on a stub: a trowel |
| **Hook** | pulls, reaps | Sickle (stub), billhook (short) | n/a | On a long pole: a pruning hook that brings down fruit and leaves from six blocks up, a gaff, and with a spike beside it, a **bill** that pulls a rider from a mount |
| **Mass** | strikes, drives | Hammer, maul, mace | n/a | As the back of an axe head: the axe can now drive wedges |

**Hafts** come from the Carpenter, and their shapes come from the tree (section 5): stub, short, long, **crook**, **fork** (which carries a form on each tine, or two forms side by side) and **stave** (a springing stave: strung with the Tailor's cord it is a bow, and nothing else is). **Mounts** are the end (through an eye), the socket, along the shaft, and the butt. **Orientation** is in line or crosswise. A **joint** from section 5 holds each form.

A seventh carrier is not a stick at all: the **board**, glued up edge to edge from sawn stock and faced with cloth. Its own verb is *turns* (a blow). A dished plate at its centre is a boss, and the boss adds *strikes*. Its size is its count of boards: two make a buckler, four a round shield, six a pavise that stands on the ground and is fought behind. The shield is where all four of the crafts that make equipment meet on one object, which is why section 8 follows one.

**The tool is whatever the arrangement is.** A data file (the grammar) maps form, mount, orientation and haft shape to a verb with its reach and sweep. There are perhaps forty meaningful rows. Everything outside them is "an implement": it can still hit things, it cost nothing but a wedge, and it is funny.

Two forms on one haft give two verbs, the second on the alternate use. The axe with a poll, the pick-mattock and the bill all fall out of that rule without being designed.

**Verbs are behaviours, not speeds.** Split goes with the grain and fells a tree. Hew shapes a block where it stands. Pierce takes one block of stone exactly and finds gaps in armour. Slice cuts a row. Lift moves loose ground and carries hot things. Pull brings the drop to your feet and the far thing near. Strike drives, crushes and stuns. So choosing a form is choosing what you can *do*, and a long haft or a crook changes where and how widely you can do it.

#### The wright's horse

The station is a block with the haft visibly clamped in it. The player offers a form to an end; a second use turns it a quarter. As they compose, the horse shows one line: *"This would: split along the grain; drive."* Then a joint: a wedge, a peg, a lashing, glue. Wedged and pegged joints knock out again, so trying things is free; glue and green-on-dry are for when you are sure. That is the joint choice doing double duty as an experiment budget.

**Birthmarks.** Whatever was true when the last joint went in is recorded as a making-epithet (section 1): raining, full moon, deep underground, a storm overhead. Brokkr's bellows stopped for a moment and Mjölnir's handle was short for ever after. The first line of a tool's history is the day it was made.

#### Armour: the garment is the chassis

Real plate was tied by points to an arming doublet. So armour here starts with the Tailor: a cap, a doublet, hose, shoes. Each garment has two or three **places** that take protection, and three kinds to put there.

| Kind | Made of | Behaves | Mended |
|---|---|---|---|
| **Plate** | Sheet, dished and planished | Best against blows; dents; needs good padding under it | Planish at the stake |
| **Mail** | Wire, drawn and linked | Never dents; lets blunt force through to the lining; rusts fastest | Replace links, anywhere |
| **Scale** | Small plates sewn in rows | Cheap; fails one scale at a time; noisy | Sew on new scales |

Fixed by **points** (cords: off and on in the field, and they fray) or by **rivets** (for good). Riveted *inside* the cloth it is a brigandine: outside, only rows of rivet heads and the Tailor's cloth, with its dye, its rune pattern and its magic showing. That is the armour the builder will want to wear, and it is historically the fashionable one.

#### What a finished thing carries

One stack, one assembly. An illustrative sketch of its data (not a format proposal):

```
assembly:
  parts:
    head:  { form: hook, orient: in_line,
             metal: { alloy: blister_steel, purity: 2, origin: bog,
                      temper: bronze, work: wrought, infusion: none },
             edge: working, body: true, stock: 2 }
    haft:  { shape: short, wood: { class: ash_kind, cut: riven, seasoning: seasoned },
             state: sound, marks: [scarfed] }
    joint: { type: wedged, state: tight }
    wrap:  { cloth: { fibre: linen, grade: 2, quality: 3, dye: 4, pattern: 7 },
             state: whole }
  deeds:    { hazel_cut: 212, hedges_laid: 31, mended_by_other: 1 }
  epithets: [hedge_layer, riven, strangers_hand]
  name:     { use: "Hedge-Layer", true: <known to its namer>, boon: fells_true,
              geis: never_cut_elder, state: kept }
```

- **The metal's qualia** decide how the head behaves and fails (section 2): this bronze-temper edge will neither chip easily nor bend easily; being wrought, it will fail by degrees.
- **The haft** decides reach by its shape, shock and soundness by its class and cut, and how soon it loosens by its seasoning.
- **The wrap or lining** carries the dye's effect and the binding cord, and is the first thing to wear.
- **The name belongs to the assembly, not to a part.** Replace the haft, regrind the head, re-line the coat: it is still itself, and each replacement is written into its deeds. The ship of Theseus is answered the way people actually answer it.

#### The practical joints with the rest of the game

- **Crude tools stay.** Crafting-table tools of wood, flint, stone and bog iron remain, one click, vanilla durability, unnameable. The grammar is the better road.
- **Other mods must still recognise an axe.** Three per-stack mechanisms do most of it, and all three exist. Mining speed and "is this the right tool" are read from the stack's own tool component, not from the item's class **[checked: `Item.getDestroySpeed` and `isCorrectToolForDrops` read it from the stack]**, so an assembly writes its own mining rules from its verb, its temper and its edge state, and a dull edge can be slower in fact. NeoForge lets an item answer per stack which tool actions it can perform (`canPerformAction`, present in 21.1.265 **[checked]**), which covers stripping, tilling and the like. And Better Combat 2.4.0 looks first for a per-stack preset component and only then at the item's registry name **[checked: `WeaponRegistry.getAttributes(ItemStack)`]**, so a blade on a long haft can carry the glaive's moveset and the same blade on a short one the sword's, with no Better Combat data written per item. What is left for registered items is tags: the stack's item is chosen by its primary verb (nine items: one per verb and one implement), each in the tags other mods test.
- **Art stays small**, which matters because the author makes it: six forms, six hafts, the board and a wrap overlay, all greyscale and tinted by alloy, temper, wood class and dye. About twenty textures, not hundreds.

### Cost

- **Data:** the grammar; reach and sweep per row; all part definitions.
- **Java:** the assembly items and their composite renderer (drawn from part models at render time through the client item extension, which exists in 21.1.265 **[checked]**); the verbs; the horse; armour places.
- **How much:** six to ten weeks. It is the largest single piece in this document.
- **Riskiest unknowns:** (1) mods that test for vanilla tool *classes* (`instanceof` an axe or a sword) instead of tags, actions or components will not see an assembled tool as one. Better Combat does not do this **[checked, above]**. Create's deployer and the pack's other tool-using machines are **[unverified]**, and worth a spike before anything else. (2) Whether forty grammar rows feel like discovery or like a list with gaps; only play will say.

### Discoverability

The horse's preview line is the tutorial. A **wright's book** (Patchouli is installed) fills in a page the first time each row is made, by anyone on the team. And because pillar 5 says every recipe is discoverable, EMI gets a generated category with one card per grammar row (form, mount, orientation, haft, verb), so nothing is secret; the pleasure is in trying before looking.

## 7. The pack's own mods

**In short.** One library, working name **Warp** (the threads everything else is woven across), providing eight primitives: **qualia** (one data component holding typed, data-defined properties), **carry** (recipe templates expanded per quale value, collapsed again in EMI), **processes** (state machines that advance in the world and catch up when a chunk loads), **conditions** (vanilla predicates extended with moon, weekday, gas, neighbours, iron shadow), **assemblies and wear**, **deeds**, **bindings** (boons and geasa) and **links** (sympathy). It registers no content. Then ten experience mods, of which the three I would stake the pack on: **Dispatches** (the war is fought with what you delivered, and letters from the front tell you what failed), **Lleu's Death** (champions who can only be killed by a contrivance you must engineer) and **the Teind** (the realm's tithe, payable in goods, in a fight, or in fairy gold if you dare).

### Part one: the library

**Two jars, not seven.** *Warp* is the library: mechanisms only, no items, no blocks, no content. *Faetouched* is the content mod built on it: equipment, boons, verbs and the experience features below, as modules with toggles in one list, the way Faetouched Fixes lists its fixes. Fixes itself stays separate, because its rule (exact tested versions of other mods, fail loudly) is a different contract. The build pipeline already exists (Gradle, ModDevGradle, Java 21).

#### The eight primitives

| Primitive | What it gives | Written as | 1.21.1 mechanism relied on |
|---|---|---|---|
| **Qualia** | Typed properties on a stack that define, display and compare themselves | A definition file per quale: kind (level or named values), display, default carry rule | **One** data component holding a small sorted map, so equal things stack. One, because component types are registered in code before data loads, so data-defined qualia cannot each have their own (inference from registry freezing, **[unverified]**; consistent with the textile note that KubeJS cannot register component types). Definitions live in a datapack registry (`DataPackRegistryEvent.NewRegistry` **[checked]**) |
| **Carry** | Qualia passing from inputs to outputs through *any* recipe type, including Create's, which cannot compute data | A `carry` list on a recipe template | **Template expansion**: one authored recipe becomes one strict-match recipe per value combination, generated inside KubeJS's recipe event (the route the textile plan already uses for its nine-per-step loop), with the library supplying the helper and the value domains. No mixin into Create: its processing recipes take ordinary ingredients (so NeoForge's strict component ingredient applies) and their outputs accept a component patch **[checked]**, and the pack's own scripts already generate recipes in loops inside that event **[checked]**. The rule that keeps the count down: **one carried input per Create step**; steps that join two carried inputs use a recipe type where carry is computed. An EMI plugin then **collapses** the variants back to one card with a "carries" badge. Computed carry (minimum, formula) is available where code runs: the library's own crafting recipe types, Multiblocked2 scripts, bench actions |
| **Processes** | Things that advance in the world over time, with states, needs, emissions and failure | A state machine file: states, durations, the condition each state needs, what each transition emits or places | Stored on the chunk (data attachments, `AttachmentType` **[checked]**), not ticked per block. A process **catches up** from elapsed world time when its chunk loads, so retting, seasoning and marriages go on while the player is elsewhere. States that need a continuous condition advance only while loaded |
| **Conditions** | The world as an ingredient: one vocabulary every other primitive tests | Vanilla predicate files, which already cover place, time, weather and light, plus new condition types | New loot-condition types registered beside vanilla's (**[unverified]**, but the standard route): moon phase, Almanac day, threshold hour, open sky, running water, neighbours by tag and count, gas in a relative cell (gas clouds are ordinary blocks with a layers property, so Java reads them directly), iron shadow, witness present |
| **Assemblies and wear** | Parts with their own qualia and states; wear events routed to the right part; symptoms | Part, state and wear tables; the grammar | Components for the assembly; `IItemExtension.damageItem` **[checked]** to take over every damage call, which needs the stack to carry durability components it never spends (section 3) **[checked]**; the stack's own tool component for mining rules **[checked]**; `canPerformAction` **[checked]** for tool actions; Better Combat's per-stack preset component for movesets **[checked]**; `ItemAttributeModifierEvent` **[checked]** where a state must speak to combat attributes |
| **Deeds** | A bounded ledger on an item (and on a team), and epithets earned from it | A deed file: trigger, predicate, counter, mark, epithet | NeoForge events as triggers (block break, block drops **[checked: `BlockDropsEvent`]**, living damage **[checked]**, game events **[checked: `VanillaGameEvent`]**) |
| **Bindings** | Boons, geasa, their four states, atonement | A geis file (a watch: trigger and predicate, the strain margin, the atonement); a boon file naming a handler and its parameters | Handlers in Java, or registered from KubeJS for prototyping; `GetEnchantmentLevelEvent` **[checked]** for boons that must look like Silk Touch to other mods' loot |
| **Links** | Sympathy: pairs and lots that stay kin across distance | A link kind file: what propagates, and how | An id on both things and a per-world ledger (saved data); effects apply when the far end is loaded, or are settled lazily when it next loads. Kin are made by **any shared lot**: parts from one heat of metal, pieces from one tree, lengths from one bolt or one cord. "Of the same making", wherever this document says it, means that |

Plus the **surfaces**, which are a tenth of the code and most of the value: one tooltip renderer for qualia and part states; a Jade provider (`IBlockComponentProvider`, `IServerDataProvider` **[checked]**) that says what a process is doing *and what it is waiting for*; an EMI plugin (`EmiPlugin`, `EmiRecipe`, `EmiInfoRecipe`, `EmiWorldInteractionRecipe` **[checked]**) that generates its categories from the same data files the mechanisms read; and a KubeJS plugin (`KubeJSPlugin` and its plugin list file **[checked]**).

#### What the files look like (illustrative only)

```
# a quale
{ "kind": "level", "min": 1, "max": 3, "on": "stock_and_parts",
  "display": { "style": "pips", "colour": "#c8ced6" }, "carry": "minimum" }

# a process
{ "host": "#<the stack block tag>",
  "states": {
    "green":    { "for": "6d", "needs": "<predicate: air on two sides, roofed>",
                  "else": "mouldy", "then": "seasoned" },
    "mouldy":   { "emits": { "gas": "<bog miasma>", "every": "1m" }, "terminal": true },
    "seasoned": { "terminal": true } },
  "catch_up": true }

# a deed and its epithet
{ "trigger": "block_broken", "where": "<predicate: below the slate line>",
  "counts": "deep_blocks", "mark": 500, "epithet": "deep_delver" }

# a geis
{ "witness": "standing_stone",
  "never": { "trigger": "block_broken", "where": "<predicate: last ore of its vein>" },
  "strain": "on_start_breaking", "atone": "<predicate: its worth laid on the stone>" }
```

#### What KubeJS would see (illustrative only)

```
Warp.qualia(stack)                         // { purity: 2, origin: 'bog' }
Warp.withQualia(stack, { purity: 3 })      // a canonical copy, safe to stack
Warp.expand(event, template)               // one template -> its strict-match variants
Warp.test(level, pos, '<a predicate>')     // any condition, from script
Warp.startProcess(level, pos, '<process>')
WarpEvents.processTransition(e => { })
WarpEvents.deedMarked(e => { })
WarpEvents.geisBroken(e => { })
Warp.registerBoon('<name>', { onUse(ctx) { } })   // prototype in JS, harden in Java
```

The textile plan's shared helper (`textileData`, always writing ints in key order) is this library's first primitive written by hand. Textiles should be its first client.

**Where carry's expansion runs is a choice the pack has already half made.** The textile plan expands inside KubeJS's recipe event when the game loads. The pack's draft recipe-pipeline proposal goes the other way: one data file and a generator under `tools/` that writes recipes out as datapack files ahead of time, each with an explicit `faetouched:` ID. If that proposal is adopted, carry templates belong in it, not in a script: the variants then have stable IDs (the template's ID plus its values, which the pack's rule on recipe IDs asks for anyway), they appear in the recipe graph and the visualizer like any other recipe, and they cost nothing at load. The library's part is the same either way: the value domains, the canonical component, and the collapse in the viewer. I read only that proposal's summary; fitting the two together is a job for whoever briefs step 1.

#### What it deliberately leaves out

- **Machines, energy, pipes, multiblocks, a recipe viewer.** Create, Multiblocked2 and EMI are the backbone (pillars 3 and 5). The library attaches to them.
- **The gas engine.** It works and it is the pack's. The library reads gas cells as blocks and asks nothing of it.
- **Worldgen, mobs, quests, stages.** Datapacks, EntityJS, FTB Quests and AStages have those.
- **Player levels, skills, experience trees.** Nothing here is a number on the player.
- **Content.** Not one item.

#### Why it has to be Java, what it costs, and its riskiest unknown

The vision says custom Java only as a last resort, so the case has to be made. Five things here cannot be done from data or scripts, and every system above needs at least two of them: registering a component type (the textile plan records that KubeJS cannot, its finding K4); answering for an item per stack (its wear, its tool actions, whether its bar shows); drawing one item from several part models; keeping state on a chunk and settling it from elapsed time; and writing viewer and overlay plugins whose pages are generated from the same files the mechanisms read. Everything else stays where the author can reach it: definitions in datapack files, behaviour hooks in KubeJS, machines in Multiblocked2. The test for whether something belongs in the library is that a second system would otherwise have to write it again.

**Cost.** The spine (qualia, carry, tooltip, viewer collapse, script binding) is two to three weeks. Processes, conditions and the overlay are two to three more. Deeds and links are about a week each. Assemblies, wear and bindings are counted in sections 3, 6 and 1, where their behaviour lives. So the library proper is six to eight weeks, spread across steps 1, 2, 4 and 8 of the build sequence, never built ahead of the first system that needs each piece.

**Riskiest unknown.** Not whether it can be built: every mechanism the table marks as checked exists in the installed versions, and the two it marks unverified (new condition types, and data-defined qualia inside one component) follow the standard routes. It is **the canonical form of the one component**. Two stacks merge only if their components are equal, so the library must own every write (sorted keys, no stored defaults, one integer width), and any machine or mod that copies a stack some other way, or builds its output from the item alone, silently drops or forks the qualia. Carry by generated recipes is the answer for Create. Every other mod that moves or makes the pack's stock (Multiblocked2, storage, logistics) needs the same question asked once, at step 1, with a belt, a vault and a filter in a test world.

### Part two: experience mods

Ten, each a module of the content jar. The modes the brief lists are combat, automation, exploration, building, trade and social play. I add three it misses: **listening** (a pack this physical should be playable partly by ear), **keeping house**, and **waiting well** (a calendar that makes time a material).

**1. Dispatches** (automation and combat; stage 4; risky, and my first choice for the pack's signature).
*The experience:* you read a letter from the front saying the third company's blades broke on the shield-wall, and you know exactly which quench did it.
*Mechanism:* the war is fought off-screen with what you delivered. Each campaign has conditions (a wet season in the fens, an enemy that fears cold iron, a winter siege). The muster samples the qualia of your crates against them and writes what happened, in words, naming the failure: rust, brittle edges, linings that soaked, medicine too cloudy to work. Some gear comes home, damaged, carrying deeds earned without you: a sword with an epithet from a battle you never saw.
*Why new:* factory games grade output by count. This grades it by character and answers in prose. I know of nothing like it (**[unverified]**).
*Cost:* two to three weeks; it is server logic and writing. *Serves:* the war stage and pillar 2. It makes every quale matter at scale. *Risk:* a text simulation can feel remote; the returned heirlooms and a front-line map are the answer.

**2. Lleu's Death** (combat; stages 3 and 4; signature).
*The experience:* the champion cannot be killed, and over a week you learn why, and then you build the afternoon on which he can.
*Mechanism:* each great enemy has a death-condition set, as Lleu Llaw Gyffes had in the Fourth Branch of the Mabinogi (neither by day nor night, indoors nor out, and only by a spear worked on for a year of holy days). The conditions are the library's predicates; the clues come from trade, hospitality and Reading. The weapon usually has to be *made* a certain way: of a certain origin, tempered so, named and bound, on certain days.
*Why new:* bosses with a trick exist everywhere. Bosses whose trick is an engineering and crafting project across the pack's own systems do not, that I know.
*Cost:* a week for the engine, about a week per champion. *Serves:* the nobility and the war; it is where every system in this document is examined at once.

**3. The Teind** (trade and pressure; stages 2 to 4; risky; signature).
*The experience:* "we paid the tithe in fairy gold and they found out."
*Mechanism:* in "Tam Lin" the fae pay a teind to hell every seven years. Here, on the Almanac's quarter days, the realm assesses what a claimed land produced and asks its share at a tithe stone. Pay in kind, and the market notes it. Refuse, and the collectors come: this is the author's claim raid, given a cause, a date and an alternative. Or cheat with glamoured goods, and gamble on whether the collectors carry a holed stone.
*Why new:* raids as taxation with three honest answers. *Cost:* two to three weeks on top of the raids. *Serves:* pillar 4, and it makes the economy bite back. Unclaimed land owes nothing, so the builder's cottage is never taxed.

**4. The Knockers** (exploration, by ear; from stage 1).
*The experience:* you stop digging because something under the floor knocked three times, fast.
*Mechanism:* leave a crust at the mine mouth. Below ground, knocking comes from the direction of ore, and three quick knocks come before firedamp or bad air. Unfed, they hide dropped tools in a cache you must find. No overlay at any point.
*Why new:* prospecting delivered as located sound with manners attached. *Cost:* one to two weeks. *Serves:* the Prospector, the gas engine, and the listening mode.

**5. The Holed Stone** (exploration; risky).
*The experience:* you hold a pebble with a hole in it to your eye and the hillside has a door.
*Mechanism:* the realm is glamoured in places: ore that looks like stone (the catalogue's glamour stripping), doors, bridges that are solid but unseen, a changeling among the sheep, coin that is leaves. Looked at through the stone, like a spyglass, the truth shows.
*Why new:* a second layer of the same world, hand-held. *Cost:* two to four weeks, and the rendering is the risk: swapping what blocks look like for one viewer means dynamic models and re-drawing chunks, **[unverified]** for cost. *Serves:* exploration in every stage, and it is how fraud in trade is caught.

**6. Guest-right** (building and social; for the builder above all).
*The experience:* a stranger at the door at dusk asks for fire and food, and what your house is like decides what happens next.
*Mechanism:* a home is a room with a hearth and a threshold. Nothing fae crosses a threshold unasked (this is where the ward work is already heading). Guests come: give hospitality and they leave something (a rumour of a place, a seed, a brownie who stays); refuse and the milk sours until amends are made. Noble guests *judge the hall*: its wood and figure, its cloth and dye, its variety. A hall that pleases brings commissions.
*Why new:* building judged by characters with consequences, and beauty as a way into the story. *Cost:* three to four weeks. *Serves:* pillar 1 and the vision's open question of how the builder track meets the story. This is my answer to it.

**7. Stocks at the Gate** (automation; risky).
*The experience:* one ingot on the belt is a piece of wood wearing a glamour, and your factory has to be the kind that notices.
*Mechanism:* in the tales the fae leave a *stock*, a log made to look like what they took. A thief swaps one item in an unguarded chest or belt for a stock. It passes for the real thing until it goes under cold iron, through running water, or meets the dawn. Fed to a machine, it jams it. The defences are layout: an iron bar over the intake belt, a splash of running water, chests cased in fae-wood ash (section 2's infusion, which fae hands cannot take).
*Why new:* quality control as play; qualia as security. *Cost:* two weeks, plus the thief mob the custom-mobs proposal already sketches. *Risk:* paranoia. Keep it rare, and tied to land that owes the teind.

**8. Oaths** (social).
*The experience:* your friend swore before the hearth to deliver sixty-four steel by the full moon, and now the server can see that he did not.
*Mechanism:* the geis engine pointed at players. Two players, a witness, terms from a small grammar (deliver this by then; never enter there; do no harm to that). Breach marks the oath-breaker's name as forsworn; the fae will not trade with the forsworn; the wronged party sets the atonement.
*Why new:* enforceable promises between friends, in a game that has only ever had trust. *Cost:* a week, since the engine exists. *Serves:* the contracts the story is already about.

**9. Bells** (building, sound, signalling).
*The experience:* you can hear, from the orchard, that the dye vat is done.
*Mechanism:* bells are cast (the pour, kept from section 6's direction B) in the pack's bell bronze, and purity sets the tone. A bell struck by a machine carries its pitch across the base; listening blocks answer to one pitch. Fae creatures flinch from bells, as the old belief had it; named things answer them. A factory acquires a sound.
*Why new:* the factory as an instrument you read by ear. *Cost:* two to three weeks. *Serves:* pillars 2 and 3, and the listening mode.

**10. The Almanac** (waiting well; cheap; under several of the others).
*The experience:* "not today, it is lead's day."
*Mechanism:* a week of seven days named for the seven metals, crossed with the moon. Vanilla's moon has eight faces, and seven and eight share no factor, so every pairing of day and moon comes round exactly once in fifty-six days. That span is the Almanac's **year**: about nineteen hours of the server being up, with a quarter day every fourteen. "Silver's day at the full moon" is then a date that happens once a year, which is what a rite or a champion's death-condition wants. A dial shows it. Rites care about the day; processes get a clarity bonus on their metal's day and are never blocked; the market's rotation, the fairs and the teind's quarter days sit on it in plain view.
*Why new:* it is not; calendars exist. But nothing else here costs four days and touches six systems. *Serves:* pillar 4 and every condition file.

## 8. How it all interlaces: one shield

**In short.** A linden shield, from the tree chosen for its bole to the thing that hangs over the hall door three in-game years later with a new face, a riveted boss and a name the whole server knows. It passes through every system above.

Three players share a server. **Hale** smiths. **Ivo** keeps the still-house and the looms. **Corrie** builds, keeps bees and the hall, and has never placed a machine. Dates are the Almanac's (section 7): a year is fifty-six days, the one span in which each metal's day meets each face of the moon exactly once, with a quarter day every fourteen. Three years is about fifty-six hours of the server being up. Numbers in brackets name the section that owns the rule being used.

One honest note first. The pack has no linden today (no linden or basswood in the item dump **[checked]**). I keep it because *lind* is simply the Old English for "shield", and the shields in *Beowulf* are yellow linden. It maps to willow-kind, and until a linden species exists a willow or a poplar plays the part, which is what the excavated shields are mostly made of anyway.

### Year one: made in a hurry

**The tree** [5]. The first quarter day is nine days off. The realm will assess the claim, and the three have agreed to refuse the teind and stand at the gate. Hale wants a shield. The wood for one is linden: light on the arm, and it will not split, so a blade that bites it sticks fast instead of opening the board. He walks the stream bank with the timber scribe. The first linden: "a bole of three, twisted". The second: "a bole of six, willow-kind; a fork above". It is the best tree on the bank and it is Corrie's bee tree, with her hives under it. She says no. The third gives a bole of four, which is four boards, which is exactly one shield with nothing to spare. He takes it. Nobody consulted a machine, and the first decision in this object's life was made by the player who builds.

**The stack** [5]. A Create saw flat-saws the bole into four green boards. Glue will not hold green wood through its shrinking, so they must season: six days in a stickered stack, roofed, with air on two sides. Rain is coming and the only roof with room is the forge lean-to. Jade on the stack says "too warm on the east side". He leaves it. On the sixth day three boards are seasoned and the fourth is **checked**: a crack a hand long, in from one end. There is no fifth board and there are not six more days. He turns the check to the rim and tells himself it will not matter there.

**The glue** [4]. Glue is the virtue *clinging*, and clinging is the sulphur of mistletoe: birdlime was boiled from its berries. Ivo cuts a bough from Corrie's apple tree with a keen sickle and catches it in a cloth, because potency is set at the cut and lost on the ground. Pressed, it gives the oil. Bone ash is the salt that clings to wood. For the spirit he picks **sweet**, which acts only when warmed in: a hot glue, strong, and one that lets go again when wet or hot, so the shield can be taken apart to mend. Sharp spirit would hold for good and eat a little of the board. That is a real choice and he makes the other one. The egg sits in the water bath and goes black; he cracks the seal and the rot gas goes out through the still-house louvres. White: shut. Yellow: carried out into the sun. Red: taken. Clarity 2, because the still is copper of purity 2 and no glue made in it will be clearer. His first egg, the week before, he opened at white to look, and it died. The dead head went to Hale as polishing rouge.

**The face** [3, textiles]. A shield board is faced with cloth, and the face is to a shield what the lining is to a breastplate: the part that is meant to be spent. Ivo has linen of grade 1 and quality 3, coarse and sound. Sound means it takes many heavy blows before the wood under it takes any. Coarse means it holds a dye's colour and nothing else. He dyes it weld-yellow, for *Beowulf*.

**The boss** [2]. The bloom came out of a furnace built for the run and broken open, fired with oak-kind charcoal from Hale's own clamps. Dropped on the anvil, the billet rings clear, not bell: purity 2, origin bog. He hammers a dished plate out of it (wrought, so it will fail by degrees and never all at once), quenches it in oil, which cracks nothing, and on the tempering bed lets the colours run all the way to **blue**. A boss should give. It is the eve of the quarter day and a storm is overhead. The cooling rack stands under the lightning rod that guards the forge thatch. The rod is struck, and the boss on the rack takes the stroke with it. A new pip is on the tooltip at once: **storm**. He did not plan it. Storm iron draws loose iron to itself, and draws lightning. There is no time to make another.

**The horse** [6]. A shield is the grammar's widest carrier: a board where a tool has a stick. He clamps the glued-up board in the wright's horse and offers the boss to its centre. The horse says: *"This would: turn a blow; strike."* Four of his own nails, clenched over, rivet the boss through the board. The grip behind it is pegged, so it will knock out cleanly. The carrying strap is the Tailor's cord, lashed. The last rivet goes in with thunder overhead, and that is written down for good. Its first epithet is **Storm-Struck**.

**The first quarter day** [7 the Teind, 3]. At the tithe stone they refuse. The collectors come at dusk. Elf-shot is flint, so the storm boss draws none of it, which Hale learns by watching it not happen. The yellow face takes the heavy blows one after another, each leaving a scuff the others can see, and at the eleventh it tears. The twelfth lands on wood. The checked board opens along its check from rim to boss, and the tooltip changes its words: "Fourth board: cracked. It will not turn another heavy blow." He fights on behind four rivets and a torn cloth. Under his doublet the wool padding (quality 2) has packed flat and the left shoulder plate has begun to dent. They hold the gate. The market notes the refusal in its prices the next morning.

**The mending** [3]. On the mending bench the shield opens out, part by part: face torn, one board cracked, boss dented, grip sound. Each fault names its cure. Hale planishes the boss on a stake. The tear is small work, so the shield spends a night on the shelf by Corrie's hearth beside a bowl of cream, and in the morning the tear is closed with small even stitches in a thread none of them spun. The board is the real question. A new one means a new tree and six days. Corrie, who has been joining panels for the hall all year, mends the crack **in gold** instead: Ivo's lacquer, a pinch of gold, a bright line from rim to boss, as strong as the board ever was. The shield now reads Storm-Struck, **Tithe-Turner**, **Gold-Seamed**, **Stranger's-Hand**. The last two exist only because it broke.

**The naming** [1]. Laid under the Enchanter-master's glass for a favour, it shows what it could be taught: a shield mended by another hand can learn to **moan**. Ivo weaves the cord on the rune loom in wool, the fibre of hearth and body. At dusk on gold's day, before Corrie's hearth, Hale ties it on and the three lines open. *I name you Hush. You shall cry out before the blow I do not see. You shall never be raised against anyone who has eaten at my table.* The name is his joke about a shield that moans. Only he knows it.

### Year two: used, lost, found

After that first evening they pay the teind in kind. The works can afford it now.

**Kin** [1, 7 links]. Ivo's buckler has a boss from the same heat. The first time Hush cries out, in the lower drift, with something behind Hale in the dark, Ivo's buckler answers from its peg in the still-house four hundred blocks away, and Ivo is already running.

**The line** [2, 7 Stocks at the Gate, the Holed Stone]. Walking the intake belt with Hush on his back, Hale sees every ingot lean a little toward the boss as he passes, and one that does not. Ivo looks at it through the holed stone: a billet of wood under a glamour, left by something that took the real one. They hang a cold-iron bar over the intake, which unmasks a stock outright, and learn its price the same week: on the rack beside it Hush has gone silent. The iron shadow. The rack moves to the soft side of the works.

**Lost** [7 the Knockers, 1, 3]. In the lower drift the knockers give three quick knocks and Hale, mid-swing, does not stop. Firedamp. He wakes at the hall with nothing. The shield has gone down a flooded stope. He walks back and types its name. *Hush.* Far below, something rattles. *Hush.* Ivo, in chat: "what?" *Not you. Hush.* By the time he has it in his hands the whole server has read its true name eleven times. Since that day anyone can make it rattle on its peg, and they do.

Two days under water have done what water does. The sweet glue has let go, the face is lifting, the boards have parted, the boss is brown. Nothing is broken; everything is undone. The brownie wipes off the worst of the rust, lanolin does the rest, and the same glue warmed again closes the boards in an evening at the bench. Ivo offers the sharp-spirit glue once more. Hale thinks about the stope and still says no.

### Year three: the war, the guest, the door

**The crates** [7 Dispatches and Oaths, 4]. The war wants shields. Hale swears before the hearth to deliver sixty-four by the full moon, and the server can see the oath. The works turn out bosses by the heat, cooled under a row of lightning rods the three now call the storm rack, and the shields go out faced in coarse linen on sweet glue, because that is what a shield is. The letter comes back on tin's day: *The fen company held the causeway two days. On the third their shields came apart in their hands. The facings had drunk the fen and the glue let go.* Hale knows exactly which glue did it. He has stood at a bench putting Hush back together for the same reason.

So the line changes. The glue is re-married on **lunar** spirit, slow to set and lasting, which sinks and condenses only on rime, so the still-house grows a cold end. The facings are cut from one long bolt of fine linen soaked in the virtue that refuses rot, married on soda. Sixty-four faces come off that bolt, and a sixty-fifth, because Hush's yellow face is three parts patch by now and Ivo cuts cloth the way a Tailor does, to the end of the bolt. Nobody thinks about what that makes them.

**The guest** [7 Lleu's Death and Guest-right, 1]. The enemy's champion comes into the country and cannot be killed. It takes a week to learn why: a rumour left by a guest, a price paid at the market, his dropped glove laid under the glass. *No edge and no point shall open him. Nothing whole shall break him. Not within doors nor without.* The answer has been hanging on a peg for two years. A boss is neither edge nor point. A thing seamed with gold is not whole. A threshold is neither in nor out. So he must be brought to the hall door, and nothing fae crosses a threshold unasked, so he must be invited: a noble guest, come to judge the hall. And a guest who has eaten at the table is the one creature Hush may never be raised against.

So the afternoon is built. The invitation is for dusk on iron's day. Nothing is to pass his lips until he is over the sill. Hale stands behind the door.

Corrie keeps the hall, and to her a guest at the gate is a guest. She has met him in the orchard with a cup of mead, made from the honey of the linden Hale was not allowed to fell.

On the threshold Hale raises Hush and it **shivers** in his hand. That shiver is the first he knows of the mead. He has one breath to choose. He strikes. The champion dies on the sill, and his last blow, a spike, goes through the boss.

**What it cost** [1, 3, 7]. The geis is broken and the boon turns. All that winter Hush cries wolf from its peg, at any hour. And at the front sixty-four shields, cut from the same bolt, answer it. The next letter: *The fen company stood to arms nine nights running on a warning that never came. They are tired. On the tenth night they did not stand to.* A cold-iron nail would silence it for good. Hale will not. The milk in Corrie's dairy stays sour until the hall has made its amends for a guest killed on its sill. Hush spends a night on the hearth shelf with the last of the linden honey beside it, and in the morning it is quiet. Its ledger has a line it will always have: **Forsworn-Once**. Epithets are not all honours.

**Over the door.** The boss is holed. Hale does not forge another: he rivets a plate over the hole, five heads showing. The face is the company's. The gold seam is on the back, where you see it when you take the shield down. The cord has frayed and been bound with tow. A crate comes home from the fen that spring, and one shield in it carries an epithet none of them gave it, **Causeway-Keeper**; Corrie hangs it beside Hush. Sometimes, when a new friend joins the server, somebody types the word, and over the hall door something rattles.

### What it carries at the end

Illustrative, in the same sketch form as section 6:

```
assembly:
  parts:
    board:  { wood: { class: willow_kind, cut: flat_sawn, seasoning: seasoned },
              state: sound, marks: [gold_seam] }
    boss:   { form: plate, metal: { purity: 2, origin: bog, temper: blue,
                                    work: wrought, infusion: storm },
              state: sound, marks: [riveted_patch] }
    face:   { cloth: { fibre: linen, grade: 3, quality: 3, soak: refuses_rot },
              state: whole, lot: <the fen company's bolt> }
    joints: { boards: glued_sweet, boss: riveted, grip: pegged, strap: lashed }
    cord:   { fibre: wool, rune: <moans>, state: frayed, marks: [tow_bound] }
  deeds:    { heavy_blows_turned: 412, mended_by_other: 3, nights_under_water: 2,
              champions_felled: 1, geis_broken: 1 }
  epithets: [storm_struck, tithe_turner, gold_seamed, strangers_hand, forsworn_once]
  name:     { use: "Tithe-Turner", true: "Hush", boon: moans,
              geis: never_against_a_guest, state: kept }
```

Not one line of that is a bigger number than the day it was made. Every line is something that happened.

### What each system did

| System | What it gave the story | Without it |
|---|---|---|
| Carpenter [5] | A particular tree, a refused tree, a checked board that failed where it was weak | The board is "4 planks" and nothing about it can go wrong |
| Metal qualia [2] | A boss that dents instead of cracking; an accident of weather that became a tool for finding frauds | The boss is "1 iron" |
| Alchemy [4] | A glue with a character (it lets go when wet), which set up the stope, the dispatch and the fix | Glue is a slimeball |
| Textiles and lining [3] | A face that was spent so the wood was not, and a bolt that made sixty-five shields kin | Cloth quality is a tooltip |
| Wear and mending [3] | Three repairs by three hands, each of which left a mark and two of which opened a boon | A bar refilled at an anvil |
| The grammar [6] | A shield as an arrangement, taken apart and put together again four times | A crafting recipe |
| Names and geasa [1] | The joke name, the lost-shield hunt, the shiver on the threshold, the winter of false alarms | Protection III |
| The library [7] | Every bracket above: one component, one process engine, one set of conditions, one ledger, one link table | Seven mods that cannot see each other |
| The experience mods [7] | Why it was made (the Teind), how its lessons scaled (Dispatches), what it was for in the end (Lleu's Death), who mended it (the brownie), how the hall mattered (Guest-right) | A shield with a history and nothing to do |

### What the example leaned on that the sections had not said

Writing it out forced six rules that sections 1 to 7 did not yet state. Each is small, and each is the kind of join the author asked for, so I list them instead of hiding them. They are written into their sections in this revision.

1. **A board is a carrier** [6]: the grammar's seventh, after the six hafts.
2. **A shield's face is its lining** [3]: the same sacrificial rule, the same reading of grade and quality.
3. **"Of the same making" means any shared lot** [7, links]: one heat, one tree or one bolt.
4. **A bane travels to kin exactly as an answer does** [1]. This is the rule that let a broken promise at home cost the army sleep, and I think it is the best consequence in the document.
5. **A cup from the household is the household's table** [1], wherever it is drunk.
6. **The Almanac's year is fifty-six days** [7].

## 9. Recommended build sequence

**In short.** Library spine first, with textiles as its first client. Then one metal line, then wear on one crude assembly, and **stop and play for a week**: that is the test of whether maintenance is a pleasure or a chore. Then the Carpenter, the grammar, lining, names and geasa, alchemy, and the experience mods cheapest first. Deed counting ships early, so tools made in week one have a history when naming arrives.

A "week" below is a calendar week of the author directing agents in the evenings, with friends on the server at the weekend. Writing the code is not what takes the time. The author's hours in the game are, so the sequence is arranged to spend them where only a person can tell the answer.

### Three rules the order follows

1. **Spikes before builds.** Each unknown that could kill a section is tested first with throwaway code, in a test world, before anything is designed on top of it.
2. **The pack is whole at every stop.** No step leaves a system half replaced. Vanilla enchanting, Mending and Unbreaking go at step 4 and not before, because that is the first step whose test they would spoil, and from then on the crude tools and the first assemblies cover everything a survival player needs.
3. **Play stops are steps.** They have a question, a way to measure the answer, and a rule for what the answer changes. Three of them are in the table, and nothing after a stop should be briefed until it has been held.

### Step 0: four spikes (about a week, nothing kept)

The jar reads made for this document (last section) answered part of each. What is left is what only a running game can say.

| Spike | Already read in the jars | Still to test in game | If the answer is no |
|---|---|---|---|
| **Carry through Create** | Create's recipes accept strict component ingredients and component-carrying outputs; KubeJS generates recipes in loops | Fifteen variants of one step on belts, in filters, in EMI and in Create's stock logistics. (The textile plan's check A2 is this test for cloth) | Qualia ride only through the pack's own machines; Create steps wash them out, and the factory's quality problem is redesigned around that |
| **A piece out of a falling tree** | Dynamic Trees hands back the whole felled shape and its wood volume | Withholding one piece: do the drops, the leaves and the falling animation stay right? | The scribe marks, and a hand tool takes the piece from the *standing* tree before it is felled (which may be the better design anyway) |
| **An assembled axe is an axe** | Mining rules and Better Combat's moveset are both read per stack | A Create deployer, and the tree-felling path, holding a stack whose item is not a vanilla axe class | One registered item per verb carries more of the weight, or deployers take crude tools only (section 11, question 11) |
| **Wear without durability** | Answered: the damage call reaches only a damageable stack, so assemblies carry a durability they never show or spend | What else notices: grid repair, sorting, tooltips, other mods' repair items | Each offender is patched in Faetouched Fixes, or the item stops answering to it |

### The steps

| # | Step | Builds | Unlocks | Tested alone? | Weeks |
|---|---|---|---|---|---|
| 1 | **Warp's spine** | The qualia component, carry templates, the tooltip pips, the EMI collapse, the KubeJS binding. Textiles are moved onto it as the first client | Every quality-carrying chain in the pack. The textile plan stops needing its hand-written helper | Yes: creative mode, a belt, EMI open | 2 to 3 |
| 2 | **Processes and conditions** | The process engine with catch-up, the condition vocabulary, the Jade provider, and the Almanac's dial (it is four days' work and every condition file wants it) | Retting, seasoning, marriages, pans: everything that happens while the player is elsewhere | Yes: start a process, leave, come back; `/time add` | 2 to 3 |
| 3 | **One metal line** | Bog iron from bloom to part: purity and origin on stock, the ring, the quench table, the tempering bed with its colours, the grindstone's sparks. Infusion waits | Parts with temper and work, so the next step has something to wear out. Fillers read from qualia | Yes | 2 to 3 |
| 4 | **Wear on one fixed assembly** | One axe with a fixed layout (head, haft, wedge, wrap): edge and haft states, the glance, the rattle and the flying head, the whetstone, the soak, the re-haft, the first marks. **Deed counting starts here**, silently. Vanilla enchanting and the anvil screen are removed | The heirloom loop's first two verbs: use and mend | Yes, though it is better with friends | 2 to 3 |
| | **Stop 1: play for a week** | | | | 1 |
| 5 | **The Carpenter** | The scribe and the shape harvest (bole and crook first), the six classes as tags, riving and sawing, the stack and its failures, charcoal by class | Hafts with real differences for step 4's axe; the timber yard; a reason to walk | Yes. The scribe is the one piece here the builder can test with no instruction | 4 to 5 |
| | **Stop 1b: one evening's walk** | | | | |
| 6 | **The grammar** | The horse, the six forms, the composite renderer, the verbs, and a first **twelve** rows. Then the board, then the rest of the forty | Every tool in the pack as an arrangement. The fixed axe of step 4 becomes one row among many, with its history kept | Yes | 6 to 10 |
| | **Stop 2: the novelty test** (after the twelve rows, before the forty) | | | | 1 |
| 7 | **Garments, lining, the bench, the brownie** | Armour places on the Tailor's garments, plate first; the lining rules; the mending bench's open view; the hearth shelf | Fabric quality has its function. The builder has her whole repair system | Yes | 3 to 4 |
| 8 | **Names and geasa** | The ledger's epithets made visible, Reading, the rite, five witnesses, fifteen geasa, a first dozen boons, the EMI cards | The author's first request. By now tools carry weeks of real deeds | Partly: kin, Stranger's-Hand and calling a name in chat need a second player | 4 to 6 |
| | **Stop 3: play for two weeks** | | | | 2 |
| 9 | **Alchemy's first slice** | One herb down all three roads, the four spirits as gases, the egg and its colours, six virtues on two or three hosts | The reagents the other crafts have been using as stand-ins become real | Yes | 4 to 6, on a second lane |
| 10 | **Experience mods, cheapest first** | Oaths (the geis engine already exists), the Knockers, Bells, then the Teind once claim raids exist, Dispatches once the war stage has content, Lleu's Death, Guest-right, Stocks at the Gate, and the Holed Stone last | The reasons to own everything above | Mostly no: these are the social ones | 1 to 4 each |

Steps 1 to 8 come to about thirty to forty weeks with their stops. That is most of a year, and I would not pretend otherwise. The first heirloom that has been round the whole loop is possible at the end of step 8.

**A shortcut I would take.** Naming is the author's first request and it sits eighth. A thin slice of it (one witness, two geasa, three boons, on step 4's fixed axe) can be pulled forward to straight after stop 1. It costs about two weeks, nothing in it is thrown away, and it means the stance of this whole document, make, use, wear, mend, name, is playable end to end in roughly **twelve to sixteen weeks**. If that small loop is not a pleasure, nothing after it should be built as designed.

### The stops

**Stop 1: is maintenance a pleasure or a nag?** A week of ordinary survival play, friends included, with assembled axes only. Everyone keeps one note: each time a symptom fires, was it a story or a sigh? The thresholds are data, so they are tuned between sessions. *The rule:* a symptom that is still a sigh after two rounds of tuning is demoted to a tell (it is heard and seen, and it stops biting). If slow wear as a whole is a sigh, dulling by use goes, and only provoked faults stay: put an axe to stone and it chips; use it properly and it never changes. That fallback is cheap and it still honours "wear comes from what you do".

**Stop 1b: does she go looking for a tree?** One evening. Give the scribe to the player who builds, with one sentence of explanation. If she walks off to find a crook, the profession's signature works. If the scribe's words need explaining, they are rewritten before the grammar is built on shapes.

**Stop 2: is it discovery or a list with gaps?** After the first twelve rows. Friends get the horse, the forms and the hafts. The wright's book is empty and the EMI category is switched off for the evening. Count the rows found unprompted, and whether anyone made a useless implement on purpose and kept it. *The rule:* if they find the adze by turning the wedge and somebody laughs, fill out the forty. If they ask for the list within ten minutes, the fix is in the horse's preview (it should show more of what the thing would do), not in more rows. If it is flat, stop at twelve, call it a good assembly system, and keep the four weeks.

**Stop 3: is a geis a temptation or a nuisance?** Two weeks, because promises need time to be inconvenient. Count strain warnings, and of the geasa broken, how many were chosen. *The rule:* a geis nobody was ever tempted to break is decoration and is rewritten; a geis broken only by accident fails the second of its three tests and is removed.

### Lanes, stand-ins and what is the author's alone

- **A second lane.** Alchemy needs only steps 1 and 2 and the gas engine, so it can run beside steps 3 to 8 under a second agent. So can the data that needs no code: species-to-class tags from the tree inventory, the geis and boon text, the grammar's rows.
- **Stand-ins.** Until alchemy lands, glue, flux, lacquer and the quench media are plain recipes for plain items. Until the rune loom lands, the cord is a plain item. Each stand-in is replaced without touching what consumed it, because consumers ask for a tag.
- **Art.** Nothing before step 6 needs the author's art; tints and scripted placeholders cover it. Step 6 needs about twenty greyscale textures (six forms, seven carriers, the wrap and cord overlays, the marks). They should be listed, with paths, when that step is briefed.
- **Questions that block steps.** From section 11: question 10 before step 2; question 7 before step 3; questions 2, 5 and 12 before step 4; question 3 before step 5; question 11 before step 6; questions 1, 4 and 6 before step 8; questions 8 and 9 before step 10.

## 10. Risks, and what to cut first

**In short.** The three real risks are chore (maintenance that nags), fragmentation (qualia splitting stacks in automation) and the cost of behaviours (every boon and verb is code). Cut order: experience mods beyond the two cheapest; three-principle recombination; lot bindings; forks and burls; armour-on-garment. Never cut the triangle of qualia with carry, wear with symptoms, and names with geasa: that triangle is the heirloom loop.

The author set aside a design of about 1,460 quests as too large. Built in full, this document is about a year of evenings. So this section is written to be used: the order to cut in, what each cut saves and loses, and the smallest version that is still the idea.

### The risks, in the order I fear them

**1. Chore.** A whetstone is a pleasure the first time and can be a tax the fortieth. This is the risk that decides whether section 3 was a good idea, and no amount of design settles it on paper.
*The early sign:* at stop 1, players carrying three spare axes instead of one whetstone. Spares mean mending costs more attention than it returns.
*What holds it down:* wear follows misuse, not use, so careful play is rewarded with silence; every fault has a tell before it bites; the field fix is always one action with something already in the pack; the brownie takes the small faults off anyone who keeps a hearth.
*The fallback:* provoked faults only (section 9, stop 1). The system loses its slow rhythm and keeps its stories.

**2. Fragmentation.** Qualia on stock split stacks. Purity and origin together make up to fifteen kinds of one ingot, and a factory that sorts fifteen kinds of everything is not fun, it is a sorting problem.
*The early sign:* spike 1 and the first metal line. If a vault view of the bog-iron line shows more than three or four kinds in ordinary play, the design is leaking.
*What holds it down:* three rules. Only two axes ride on stock at all. **One carried input per Create step**: any step that joins two quality-carrying inputs (alloying, laminating, lining) happens in one of the pack's own machines, where carry is computed, so no recipe ever needs the product of two value sets as strict-match variants. And mixing collapses instead of multiplying: a melt takes the lowest purity that went into it, and unlike origins melt to salvage (cold iron excepted: any cold makes it cold). A careless factory therefore drifts toward one kind, purity 1 salvage, which stacks perfectly and is worth least. Fragmentation is self-limiting, and keeping lots apart is a thing the engineer chooses to do for a reason.
*The fallback:* origin leaves stock and lives only on blooms and parts. Three kinds of ingot.

**3. The cost of behaviours.** Properties that are verbs are code, or at least content, where numbers would have been free. Counted honestly, the first version asks for a dozen boons, eight verbs over forty rows, about twenty symptoms and fixes, six linings, fifteen geasa and a virtue-by-salt grid. Every one is small. The danger is the tail: the thirteenth boon is always a good idea.
*What holds it down:* a fixed budget per release (a dozen of each kind, then a play stop); the library's rule that a third of behaviours are data; and the test from section 1 applied everywhere, that a new entry must be a thing a player would tell a friend about.
*The fallback:* fewer, never thinner. Six boons that are verbs beat twenty that are percentages.

**4. Other mods' insides.** The shape harvest reads Dynamic Trees; carry leans on how Create matches ingredients; assembled tools must pass for tools in other mods' eyes. Each is pinned to an installed version the way a Faetouched Fixes entry is.
*What holds it down:* each such join is a module that checks the version it was written for and, if it does not match, switches itself off loudly and leaves the plain behaviour (the tree falls as logs; the recipe loses its carry). A broken join must never take the pack down with it.

**5. The second audience.** The danger is not that she lacks things to do here (figure, the brownie, guest-right and the scribe are hers). It is leakage: a decorative tool that dulls, a watering can with a haft state, a recipe for a pretty panel that needs a temper.
*What holds it down:* three rules. Crude tools do every building job and never change. Nothing decorative wears or carries a quale that matters. No building block's recipe requires a quality above the lowest. Ask her at each stop whether anything got in her way; that is the only test.

**6. Friends are not always kind.** A true name shouted in chat, a borrowed axe put to elder, an oath recorded where everyone can see. On the author's server these are the stories. They are also every tool a griefer needs.
*What holds it down:* this is a pack for people who know each other, and I would design for that and say so. One server setting, off by default, makes geasa breakable only by the namer's own hand.

**7. Weight on the server.** The ledger rides on the stack, so it must be small and bounded (a fixed table of counters, never a list of events). A geis that searches for "the last ore of a vein" runs a bounded flood-fill on a block break. Processes are settled from elapsed time when a chunk loads, not ticked. Thousands of generated recipe variants cost load time and viewer memory. None of these is alarming and all four want measuring at the step that introduces them, with spark, which is installed.

**8. The author's art.** The composite renderer keeps it to about twenty greyscale textures, but they are twenty the whole look of the pack's equipment hangs on. If the tinted look is not good enough, the grammar's cost goes up by an art problem that agents cannot solve.

### What to cut, in order

Each cut is chosen because what it removes stands on the rest, and nothing else stands on it.

| # | Cut | Saves | Loses | Kept in its place |
|---|---|---|---|---|
| 1 | **Experience mods beyond the two cheapest** (the Almanac and Oaths stay) | Seventeen to twenty-five weeks: the largest single saving | The reasons to own the gear: the Teind, Dispatches, the champions | Nothing is damaged. They are modules, and each can come back alone. Dispatches returns first, when the war stage is built |
| 2 | **Recombination of the three principles** | The virtue-by-salt grid, which is the content cost of section 4 | Chimeras, and the Alchemist as the craft that moves properties between materials | The egg, the colours, the spirits as gases, and a fixed list of preparations as ordinary recipes. Alchemy is still at the textile baseline; it is no longer the hub |
| 3 | **Lot bindings** (the standard, kin by the bolt or the heat at scale) | The hardest part of links and of bindings: effects settled across many unloaded things | Enchanting's join to the factory, and section 8's best consequence | Pairs: the split tally, the living haft, two shields from one heat |
| 4 | **Forks and burls** | The rare-shape detection and two carrier shapes | The dowsing rod, the two-headed haft, the pitchfork; the burl as a find | Bole and crook, which carry the idea. Figure can drop rarely from old trees |
| 5 | **Armour on the garment** | Places, points and rivets, three kinds of protection, their rendering on the body: about two weeks | The brigandine, armour as the Tailor's work with metal on it | Ordinary armour pieces with one lining each. Fabric quality keeps its whole function |

**Shrink before cutting.** Every list in this document has a smaller honest size: five geasa (one per witness) instead of fifteen; six boons instead of twelve; twelve grammar rows instead of forty; edge and haft states only; three metal axes (purity, temper, work) with origin reduced to cold or not. A design at those sizes is still this design.

### What never to cut

The triangle: **qualia with carry** (a thing remembers how it was made), **wear with symptoms** (a thing shows what it has been through), **names with geasa** (what it has been through is what it can become). Take one side away and the other two are each a mod that already exists: quality tiers, a durability overhaul, an enchanting replacement. Together they are the loop of make, use, wear, mend, name, and that loop is the only thing here I would call the pack's own.

**The floor.** The spine, one metal line, five fixed tools with edge and haft states, five geasa and six boons: twelve to sixteen weeks (section 9's shortcut). It answers the author's first three requests in small, it needs no art, and if it is not a pleasure it has cost a season and saved a year.

## 11. Questions for the author

**In short.** Twelve questions of taste, each with a recommended answer; the weightiest are whether a friend can break your tool's geis, whether tools may permanently shrink, and whether the Carpenter makes ten professions.

These are the ones no research settles. For each: why it is taste, what I would answer, and what the other answer does to the design. Section 9 says which step each one blocks.

**1. Can someone else break your tool's geis?** A friend borrows the axe and cuts the elder. Is the promise broken?
*Why it is taste:* it is the difference between a private system and a social one, and between a story and a grievance.
*My answer:* **yes.** The geis binds the thing, not the person. The borrower gets the strain warning like anyone, so it is never an ambush, and the hearth's geis "never used by another hand" exists for those who would sooner not lend at all. Lending a named tool becomes an act of trust, which is what it is in every tale.
*The other answer:* geasa watch only the namer. Safer, and it removes Stranger's-Hand's dark twin and most of what Oaths builds on.

**2. May a tool shrink for good?** Each regrind takes metal, and a sword ground thin becomes a long knife with the same name.
*Why it is taste:* some players will love a knife that used to be a sword; some will feel robbed of the sword.
*My answer:* **yes**, with the remaining stock always shown in words ("ground twice; one regrind left"), and with a road back that adds to the item instead of resetting it: new steel forged onto the old name, earning Twice-Forged. Loss that cannot be seen coming is the only kind I would rule out.
*The other answer:* regrinding is free. Then a chip costs nothing but a walk to the grindstone, and temper stops mattering.

**3. Is the Carpenter a tenth profession, and does it take charcoal?** The author asked for the profession. The earlier call gave forestry to the Cultivator.
*Why it is taste:* it sets how many masters, tiers and commission lines the pack carries.
*My answer:* **ten, split at the fall of the tree.** The Cultivator keeps everything alive, including trees trained to grow a crook. The Carpenter takes everything felled, and charcoal with it, so the Metallurgist depends on the new profession from the first furnace. I would not fold it into the Artificer: wood has its own data and its own waiting, and the Artificer's subject is mechanisms.
*The other answer:* nine, with carpentry as the Cultivator's upper tiers. It saves a master and makes the Cultivator the only profession with two unrelated halves.

**4. Is a true name a secret, and is it spoken in open chat?** The design has one name only its giver knows, called by typing it where everyone can read it.
*Why it is taste:* it puts a mechanic in the chat box, and it lets players name things anything at all.
*My answer:* **secret, free text, open chat.** The whole charm is that calling your lost shield costs you its secret. A whispered call (a command only the namer sees) should exist and should carry a third as far, so the choice between discretion and reach is real.
*The other answer:* names are public labels. Then naming is renaming with a ceremony.

**5. Do Fortune and Looting vanish with nothing in their place?** Lifts-whole answers for Silk Touch. Nothing answers for the two luck enchantments.
*Why it is taste:* Fortune is the most loved enchantment in the game, and removing it changes how mining feels in the first week.
*My answer:* **gone.** More from the same block is exactly number-go-up. Yield belongs to method: the right verb on the right ground, a keen edge, a rich shoot found by prospecting. If mining feels thin without it, the answer is richer veins, not a multiplier.
*The other answer:* a boon that doubles drops. Everyone takes it, and it becomes the tax every pick pays.

**6. When a geis breaks, does the boon turn, or only sleep?** I have the knocking pick knock toward nothing and the true axe drop trees on its feller.
*Why it is taste:* it is how sharp the pack's teeth are.
*My answer:* **it turns**, because a boon that merely switches off makes a geis a rental agreement. Three things keep it fair: the strain warning before, the cold-iron nail as a dull and certain way out, and an atonement that is always one act.
*The other answer:* it sleeps until atoned. Kinder, and nobody will ever tell the story of the winter the shield cried wolf.

**7. Is the human world's metal the dead one?** Cold iron cannot be named, earns nothing, and stills fae work near it, while being the strongest structural metal the engineer has.
*Why it is taste:* it says something about the protagonist. The engineer's own best material is the one the realm cannot abide.
*My answer:* **yes, and lean on it.** It gives the factory a hard side and a soft side, gives bronze and silver a reason to exist late, and makes the story's two worlds a layout problem.
*The other answer:* cold iron is simply iron that hurts fae. Then it is a damage type, which the author asked not to have.

**8. How dark may the realm be?** In this document a guest is killed on a threshold, a tithe is owed that the ballad says goes to hell, a lead still slowly poisons whoever drinks from it, and something steals from your belts and leaves wood.
*Why it is taste:* tone, and what the player who builds is willing to live next door to.
*My answer:* **fairy-tale dark: consequence without cruelty.** Everything can be atoned for, nothing is taken that cannot be got back, nothing happens on unclaimed land, and harm is always announced first. The thief takes stock from belts, never a named thing and never from a house.
*The other answer:* gentler, with the Teind as a market fee and champions as ordinary bosses. It costs the pack its fae and keeps its factory.

**9. Is the war fought off the screen?** Dispatches turns the war into letters, a map and gear that comes home.
*Why it is taste:* the vision promises arming a war; whether the player also stands in it is the author's story to tell.
*My answer:* **off the screen, with its edges on it.** The champions and the collectors come to you; the battles do not. A battle the engine has to stage will always be smaller than one a letter describes, and the letter can be about your quench.
*The other answer:* staged battles. Months of work in mob behaviour, and the factory's output goes back to being counted.

**10. May the calendar ever say no?** The Almanac gives a bonus on a metal's day and blocks nothing, but rites need dawn or dusk and a champion may need a date that comes once a year.
*Why it is taste:* waiting is the one cost a player cannot work to reduce.
*My answer:* **processes are never blocked; ceremonies may be.** Work that makes things gets at most a bonus. The rare acts that make meaning (a naming, a killing that was a year in the planning) are allowed to have an hour, because the hour is part of what they are. Nothing blocked by the calendar should ever sit between the player and survival.
*The other answer:* no gating at all. The Almanac becomes flavour and Lleu's Death loses a third of its conditions.

**11. May machines use made tools?** A deployer swinging an assembled axe.
*Why it is taste:* it decides whether the two halves of the pack, the bench and the factory, share their best things.
*My answer:* **unnamed tools, yes; named tools, never.** A deployer's axe wears and needs its edge kept like anyone's, which makes tool maintenance a factory problem with a factory answer (a grindstone on the line). A named tool counts a machine as another hand and resents it. The heirloom stays personal and the factory still wants good steel.
*The other answer:* machines take only crude tools. Simpler, and the Smith loses the factory as a customer for tools.

**12. What becomes of renaming?** The anvil's screen goes, and with it the plain renaming of any item, which builders use for labelled chests, item frames and pets' name tags.
*Why it is taste:* it is a small comfort that the player who builds may use every day.
*My answer:* **keep it, somewhere better.** A scribe's desk (ink from the Alchemist, a quill) renames anything that is not an assembly, for nothing but ink. Equipment is named only by the rite. The two kinds of name should look different in the tooltip, so that nobody mistakes a label for a name.
*The other answer:* leave renaming on the anvil. Then the anvil keeps a screen, and one of the three things this document removes from it is back.

## Problems hit and claims not checked

This document was written in two runs of the same researcher. The first wrote sections 1 to 7 and was cut off when the app's process ended. The second wrote sections 8 to 11, deepened 1 to 7, and made every check below. All checks are of 2026-11-30, against the installed jars, with `node tools/jar.js` or with `javap` and `jar` from Prism's bundled Java where the class is not in a mod jar.

### Checked, and what was read

| Claim | What was read | Result |
|---|---|---|
| Create recipes can match and write item data, so carry needs no mixin (sections 2, 7, 9) | Create 6.0.10: `ProcessingRecipe` (fields) and `ProcessingOutput` (fields, codec keys). NeoForge 21.1.265: `DataComponentIngredient` | Inputs are ordinary `Ingredient`s; outputs hold an item, a count, a component patch and a chance; NeoForge's component ingredient has a `strict` field. Computed carry is not possible there, static carry is |
| KubeJS can generate the variants (section 7) | The pack's own `server_scripts/faetouched_metals.js` | It already builds recipes in loops inside the recipe event, each with an explicit ID. Nothing was run |
| Wear can take over the damage call (sections 3, 7, 9) | NeoForge's patched `ItemStack.hurtAndBreak` and `isDamageableItem` (bytecode); `Item.isBarVisible`; `IItemExtension` (`damageItem`, `isDamaged`, `getMaxDamage`) | **The first draft was wrong here and is corrected.** The call reaches the item only if the stack has the durability components. Assemblies must carry a durability they never show or spend |
| An assembly can say per stack what it mines (section 6) | `Item.getDestroySpeed` and `isCorrectToolForDrops` (bytecode) | Both read the tool component from the stack |
| Better Combat can give an assembly a moveset per stack (section 6) | Better Combat 2.4.0: `WeaponRegistry.getAttributes(ItemStack)`, `BetterCombatDataComponents` | It reads a per-stack preset component first and the item's registry name second |
| Dynamic Trees says what fell (section 5) | Dynamic Trees 1.7.2: `BranchDestructionData` (all fields and methods), `BranchBlock` (method list; searched for event posts), `NetVolumeNode.Volume`, the `event` package's file list | The record holds species, each branch's relative position, radius and connections, end points, trunk height, cut position and direction, and a wood volume with public methods to change it. No felling event exists |
| The NeoForge hooks named in sections 1, 3, 6 and 7 exist | The file list of the NeoForge 21.1.265 universal jar | Present: `GetEnchantmentLevelEvent`, `AnvilUpdateEvent`, `DataPackRegistryEvent.NewRegistry`, `AttachmentType`, `BlockDropsEvent`, `VanillaGameEvent`, `ItemAttributeModifierEvent`, `LivingDamageEvent`, `IClientItemExtensions`; `canPerformAction(ItemStack, ItemAbility)` on `IItemExtension` |
| The viewer, overlay and script plugin points exist (section 7) | File lists of EMI 1.1.24, Jade 15.10.6, KubeJS 2101.7.2 | `EmiPlugin`, `EmiRecipe`, `EmiInfoRecipe`, `EmiWorldInteractionRecipe`; `IBlockComponentProvider`, `IServerDataProvider`; `KubeJSPlugin` and `kubejs.plugins.txt` |
| The five enchantment tags are data files (section 1) | The file list of the vanilla 1.21.1 client data jar | All five present |
| Modest Magic's enchanting recipes are data files (section 1) | Modest Magic 1.4.2: its recipe folder | 56 entries under its recipe folder; the enchanting ones use the mod's own enchanting recipe type |
| No linden in the pack (section 8) | `reference/dumps/item.txt`, searched for linden and basswood | None |
| spark, Patchouli and Ponder for KubeJS are installed; no seasons mod; Gravestone is disabled | `reference/modlist.csv` | As stated. The seasons search was by the usual mod IDs only |
| KubeJS cannot register component types (section 7) | `prototypes/textiles/plan.md`, its finding K4 | The plan says so; its evidence was not re-read |

### Not checked: still first-draft claims

In the order they could hurt.

1. **Whether a Create deployer, and the pack's other tool-using machines, accept an assembled tool.** Not read. Spike 3.
2. **Whether Dynamic Trees computes its log drops from the wood volume after a point the pack's mod can reach**, and what leaves and the falling animation do when a piece is withheld. The class that spawns the falling tree was not read. Spike 2.
3. **Whether one component can hold data-defined qualia and stay canonical through every mod that moves stacks** (Multiblocked2, storage, logistics). Inference only.
4. **The count and behaviour of generated variants**, and whether EMI's API can collapse them into one card. EMI's classes were confirmed to exist; no method that hides or groups recipes was looked for.
5. **What else treats a stack with hidden durability as damageable** (grid repair, sorting, tooltips).
6. **New loot-condition types** as the route for moon, weekday, gas and iron shadow: stated as the standard route, not read.
7. **Vanilla details in section 1:** what a librarian's slot shows once the tradeable tag is empty; whether each of the loot functions that enchant names a tag (the first run's count of 25 loot files was not recounted).
8. **Costs in weeks.** Every figure is a judgement, not a measurement. The Holed Stone's rendering cost and the server-weight claims in section 10 are the least grounded.
9. **Facts taken from the knowledge base by the first run and not re-read by the second:** that gas clouds are ordinary blocks with a layers property, that the gas filter imprints from a cloud, that steam condenses on ice, that the pack has all seven classical metals, that no mod supplies a rowan, and the textile plan's rune pattern on cloth.
10. **Every claim of novelty.** No web search was made in either run. "Not done in Minecraft that I know" (the grammar, Dispatches, Lleu's Death) and the comparisons to Tinkers' Construct, Tetra, Silent Gear, TerraFirmaCraft, Vintage Story, Thaumcraft and *Tears of the Kingdom* are from memory.
11. **Every citation of literature, folklore and history.** All from memory; none was looked up. Those a reader is most likely to want confirmed: Kvernbítr and Leggbítr; rune IX of the Kalevala; Óchain and Fragarach; the *Þiðreks saga* account of Mimung; Pliny on the mistletoe and the sixth day of the moon; Theophilus on quenching; Geoffroy's table of 1718; the Roman *sapa*; Sturt on the wheelwright's choice of trees; the excavated Anglo-Saxon shield woods; lightning and lodestones. The champion's three conditions in section 8 are my own, made in the pattern of Lleu's, not quoted from the Mabinogi.

### Problems hit

- **The first run was lost** about 25 minutes in, when the app's process ended, cause unknown to me. Its draft was on disk and nothing in it was lost. Its closing section had not been filled, so its **[checked]** tags had no list behind them; I re-verified each one I could (the table above) rather than trust them. All held except the durability claim.
- **The first draft's durability mechanism was wrong** (an item with no durability never receives the damage call). Found by reading the bytecode; corrected in sections 3, 7 and 9.
- **Linden, which the summary promised, is not in the pack.** Kept, with the reason and a stand-in, at the top of section 8.
- **`node tools/jar.js class create ...` failed with exit 2**: "create" matches ten jars. Because the output went to a file, the first sign was only the exit code. Used the full name `create-1.21.1-6.0.10` after that. Cause known; nothing lost.
- **`tools/jar.js` reads only the mods folder**, so NeoForge's and vanilla's own classes were read by calling `javap.exe` and `jar.exe` from Prism's Java runtime directly on the jars under Prism's `libraries` folder. It worked first time.
- **One shell command used `cd`** and drew the pack's command-check note about absolute paths. The command ran correctly; later commands used absolute paths.
- **A search of the textile plan for the definitions of its findings C1 to C5 found nothing** with the pattern I used (cause: my pattern, most likely). I did not chase it, because my own read of Create's classes covers the same ground.
- **The recipe-pipeline proposal was found late** (from a knowledge note, after section 7 was written) and only its summary was read. A paragraph in section 7 now says how carry should sit with it; the fit is not worked out.
- **The Blockbench connection was reported down** at the start of the second run. Nothing here needed it.
- **Section 8 forced six rules the sections had not stated.** They are listed at its end and written into sections 1, 3, 6 and 7. Three more were added for the same reason while writing section 10 (mixing collapses, one carried input per Create step, the whispered call in question 4); the first two are in sections 2 and 7, and the third exists only in section 11 and should be added to section 1 if the author answers that question as I recommend.
- **Not done:** no game, server or build was started; nothing was committed; no file but this one was written in the repository; no web page was fetched.
