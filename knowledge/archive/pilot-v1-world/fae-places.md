---
type: Proposal
title: Fae places and structures, a glossary of candidates
description: A glossary of about 220 places and structures from fae folklore and fairy literature (Irish, Scottish, Welsh, Cornish, Manx, English, Breton and French, Norse and Germanic, Slavic and Baltic, Iberian, Italian, Greek, Hungarian, Persian and a few others), each with a hook for the pack (its form, where it would sit and what it could serve), plus the rules of Faerie that make a place feel fae, fae counterparts for the structures B-025 may disable, and a first shortlist. Builds nothing.
tags: [worldgen, structures, lore, story, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
mods: { twilightforest: "4.8.3345", create: "6.0.10", yungsapi: "1.21.1-NeoForge-5.1.9", easy_npc: "7.22.2" }
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (the story, the four stages, the pillars, the Nether as Unseelie lands and the End as the Veil's edge)
  - id: worldgen
    resource: /systems/worldgen.md
    title: Worldgen (the fae pool's gaps, the Seelie summer band idea, fairy rings as an open question)
  - id: plotline
    resource: /proposals/branching-plotline.md
    title: The branching plotline (the cast of nobles and their courts)
  - id: materials
    resource: /systems/materials.md
    title: Materials (cold iron, bog iron, cobalt, nickel, bell bronze, sidhe-silver and starfall iron with no source yet)
  - id: gases
    resource: /systems/gases.md
    title: Gases (glimmermist, bog miasma, firedamp, rime, zephyr and steam, their behaviour and reactions)
  - id: structures
    resource: ../../reference/research/2026-11-22-structures.md
    title: Structures in the pack and what only they give (B-025), 2026-11-22
  - id: custom
    resource: /archive/proposals/custom-structures.md
    title: Custom structures and a Structure Dev world (how the pack builds its own structures)
---

# Fae places and structures: a glossary of candidates

The author's request (2026-11-24): a glossary of fae locations and structures, as exhaustive as possible, with descriptions, as candidates to consider for the pack. B-025 is about to switch off most of the pack's structures,[^structures] and the Structure Dev world can now build the pack's own,[^custom] so this is the menu of what could take their place. Nothing here is built or chosen.

## How to read it

- Each entry gives the place, its tradition, what it is in the lore, then **Pack:** its likely form, where it would sit and what it could serve.
- **Forms:** *structure* (a jigsaw or single-piece structure, built in the Structure Dev world); *feature* (a small placed feature, from a few blocks to one template, scattered by biome); *region* (a biome or a patch of land with its own rules); *realm* (dimension scale); *block* (a decorative or working block, often for the builder track); *event* (something that happens at a set time: a night, a moon phase, a season); *mechanic* (a rule that many places share).
- **Where:** *realm* means the overworld, which is the fae realm itself; *Unseelie* the Nether and *Veil's edge* the End, as the vision and worldgen drafts frame them.[^vision][^worldgen]
- Real places are named as the source of a motif. Whether the game uses the real names is question 2.
- The lore is from Claude's general knowledge and wasn't checked against sources; check a tradition before a structure is named after it. Points Claude is unsure of are marked *(unsure)*.
- Entries are grouped by kind; several could sit in more than one group, and section 13 lists the places that move, vanish or appear on a cycle.
- **Related:** [Fae glades and wandering side quests](/proposals/fae-glades.md), a glade biome with its own structure and side-quest NPCs, where many of these places could sit; and a glossary of 296 fae creatures, characters and groups written the same day as a Claude Doc (https://claude.ai/artifact/VAjTmq7R4rCKGCWF9UdVck), the beings who would live in them.

## The rules of Faerie

What makes a place feel fae is mostly how it behaves, not how it looks. These motifs recur in nearly every tradition below; each could become one mechanic that many structures share.

1. **Thresholds.** Faerie is reached at boundaries: doorways, fords, shores, hedges, dusk and dawn, and the turns of the year (Samhain, Beltane, Midsummer). *Mechanic:* entrances open only at dusk, at night or on a moon phase.
2. **Time runs differently.** One night's dance is a year outside, or a hundred (Oisín, the fiddlers of Tomnahurich, Urashima). *Mechanic:* a room that moves the world clock forward when the player leaves: crops ripe, a note from "years" gone by.
3. **Glamour.** Fairy palaces are caves seen through enchantment, and fairy gold is leaves or withered gorse by morning; an ointment or a holed stone shows the truth. *Mechanic:* a structure with two states swapped by a lens item; loot that rots to leaves if carried out before sunrise.
4. **The food taboo.** Eat or drink in Faerie and you may never leave (Thomas the Rhymer is warned off the fruit; Goblin Market). *Mechanic:* tempting food in fae halls with a strong buff and a binding.
5. **Cold iron.** Iron, steel and horseshoes repel the fae; the materials draft already builds the story on it, with soft bog iron as the realm's tolerable iron and steel as human-world cold iron,[^materials] and the gas engine has zephyr grounded by cold iron (R25).[^gases] *Mechanic:* iron near a fae place dims it, opens it or angers it; a horseshoe over a door as a ward.
6. **Rowan, salt, bread and turned clothes.** Rowan crosses bound with red thread, salt across a threshold, bread in the pocket, a coat turned inside out to break being pixie-led. *Mechanic:* wards against fae effects.
7. **Being led astray.** Pixie-led travellers, the stray sod (fóidín mearaí), will-o'-the-wisps: people walk in circles in a field they know. *Mechanic:* places where maps and compasses fail or a path loops back.
8. **Courtesy and names.** Call them the Good Folk, the Gentry, the Fair Folk; a true name gives power over its owner (Tom Tit Tot, Rumpelstiltskin). *Mechanic:* NPC dialogue rules; a contract bound by a name.
9. **Bargains and tithes.** Every gift must be repaid, and the court pays a tithe (the teind) to hell every seven years (Tam Lin). *Mechanic:* the merchant's and nobles' contracts; a seven-day cycle at the court.
10. **Don't build on the path, don't cut the thorn.** Houses on a fairy pass suffer, and roads are bent round lone thorns. *Mechanic:* building on a marked trod, or felling a fairy tree, brings a curse.
11. **Threes and sevens.** Three tasks, three nights, three blows, seven years.
12. **The host passes at night.** The fairy rade, the Sluagh and the Wild Hunt ride on set nights along set roads. *Mechanic:* processions along trods.
13. **Offerings.** Milk, butter, porridge, a pin or the first of the harvest, left at a stone, a well or a hearth. *Mechanic:* offering blocks that return a favour.

## Glossary

### 1. Ways in and out: thresholds, crossings and gates

- **Fairy ring** *(nearly all of Europe)*: a ring of mushrooms, darker grass or bare earth where the fae danced; a mortal who steps in may be held in the dance for a year and a day, or carried off. Germans call it a witches' ring (Hexenring). **Pack:** feature, realm meadows and woods; the signature ambient fae feature (worldgen asks whether fairy rings could be a datapack feature[^worldgen]); at night it pulls a player into the dance (slowness, a time skip).
- **The thin place** *(Irish and Scottish, modern usage)*: where the boundary between the worlds is thin. **Pack:** the story's own idea, the Veil; the arrival site (section 15) and the End.
- **The door in the hill** *(Irish sídhe, Scottish knowes)*: the hollow hill opens on certain nights to show light, music and feasting. Ben Bulben's pale square high on its cliff is called a fairy door *(unsure)*. **Pack:** a gate for the hollow hills (section 3) that opens only at night or at full moon.
- **Fairy door** *(modern British and Irish custom)*: a tiny door at the foot of a tree or wall. **Pack:** block for builders; or a feature marking a small hidden room below.
- **Hag stone (adder stone)** *(British)*: a stone with a natural hole; looking through it shows the fae and breaks glamours, and hung by the door it wards the house. **Pack:** an item that reveals hidden structures (rule 3), found in rivers and on beaches.
- **Men-an-Tol** *(Cornwall)*: a holed standing stone between two uprights; crawling through cures ailments, and a guardian fairy was said to return a stolen child for a changeling passed through it *(unsure)*. **Pack:** feature; a stone that changes your state when you pass through (ends a fae curse, iron sickness or glamour).
- **The three roads** *(the ballad of Thomas the Rhymer)*: the Queen of Elfland shows Thomas a narrow thorny road to righteousness, a broad lily-lined road to wickedness and a bonny road winding up the ferny hillside to Elfland; they wade dark rivers of blood under the earth to reach it, and she gives him an apple that leaves him a tongue that cannot lie. **Pack:** structure; a three-way fork at a hill where only one road leads in, and an unlit water passage as the approach to a court.
- **Crossroads** *(widespread)*: where the iele dance (Romania), where bargains are struck, and where Tam Lin is pulled from his horse at Miles Cross. **Pack:** feature at path forks, with a shrine; events at midnight.
- **Ford** *(Scottish, Irish, Breton)*: where the washer at the ford launders the shrouds of those about to die. **Pack:** feature at river shallows; see the washer's ford in section 6.
- **Stile and hedge gap** *(English)*: the crossing points of the hedge, the old boundary of the known. **Pack:** blocks and small features along fae roads.
- **Mist bank** *(Irish, Welsh, Manx)*: Manannán's cloak of mist hides islands and the Otherworld, and travellers lose their way in it. **Pack:** event; a drifting fog that hides structures or moves the player.
- **The twilight border** *(Lord Dunsany, The King of Elfland's Daughter, 1924)*: Elfland lies past a frontier of twilight at the end of the known fields, and it ebbs and flows like a tide over mortal land. **Pack:** region; a border at the Veil's edge that advances and recedes.
- **Well into another land** *(German, Grimm's Mother Holle)*: a girl falls down a well and wakes in a meadow in Mother Holle's land; when she shakes out Holle's featherbed it snows in the world above. **Pack:** structure; a well whose shaft drops into a hidden meadow pocket; snow above while it's used.
- **Hollow tree door** *(widespread)*: a door in the roots of an old oak or ash leads underground. **Pack:** feature; the way into a burrow structure.
- **Waterfall curtain** *(Irish, Poulaphouca, "the Púca's hole")*: the Púca's pool below a waterfall. **Pack:** structure behind a falls.
- **Fairy path (trod)** *(Northern English trods, Irish fairy passes)*: invisible straight lines between forts and hills along which the host travels; nothing may be built on them. **Pack:** mechanic; a line of night particles between fae structures, and a curse on building over it (rule 10).
- **Moon road** *(sea lore, widespread)*: the path of moonlight on the sea, walked by the fae or the dead. **Pack:** event; at full moon a walkable path on the ocean to a phantom island (section 7).
- **Rainbow bridge** *(Norse Bifröst; Lithuanian "the laumės' sash")*: the bridge between worlds, or the belt of the fairy women. **Pack:** structure or event; a stained-glass bridge that appears after rain.
- **Cave of the Cats** *(Irish, Oweynagat at Rathcroghan)*: a souterrain-cave called the gate of the Otherworld, from which monsters pour out at Samhain. **Pack:** structure; an Unseelie gate in the realm, a natural way to the Nether.
- **Gates of horn and ivory** *(Greek, the Odyssey)*: true dreams pass through the gate of horn, false ones through ivory. **Pack:** a paired gate in a court; one shows the truth, one lies.
- **The mirror** *(George MacDonald, Phantastes, 1858; folk tales)*: mirrors that show, or open on, Faerie. **Pack:** block; a fae mirror that reveals hidden places nearby.

### 2. Rings, circles and dancing grounds

- **Elf dance (älvdans)** *(Swedish, Danish)*: rings of morning mist over meadows where elf maidens dance; a young man who joins them wastes away. **Pack:** event; mist rings on meadows at dawn.
- **Vila's ring (vilino kolo)** *(South Slavic)*: rings of trampled grass where the vilas danced; disturbing one brings their punishment. **Pack:** feature on hilltops and mountain meadows.
- **Iele's circle** *(Romanian)*: where the iele danced at night the grass is scorched and never grows again. **Pack:** feature; a burnt ring, the Unseelie twin of the fairy ring.
- **Sânziene fields** *(Romanian)*: the Midsummer fairies, kindly by day and dangerous at night, named for the yellow lady's bedstraw gathered on their feast. **Pack:** event; Midsummer flowers on a field, the Seelie side of the iele.
- **Korrigan stones** *(Breton)*: korrigans dance round menhirs and dolmens at night and make passing travellers dance until they drop; the rows at Carnac are a Roman army turned to stone by Saint Cornély. **Pack:** structure; menhir rows with a dance at night.
- **Petrified dancers** *(Cornwall's Merry Maidens; the Rollright Stones)*: stone circles that were girls turned to stone for dancing on a Sunday, with their pipers nearby; at Rollright the fairies are said to come out by the King Stone to dance at midnight *(unsure)*. **Pack:** feature; a stone circle that comes alive at midnight.
- **Revel green** *(English)*: a level patch, greener than the rest, where the fair folk hold their revels. **Pack:** feature; a flat clearing kept free of trees.
- **The dance that lasts a year** *(Welsh and many others)*: a man joins a fairy dance for what feels like minutes and steps out to find a year, or many, gone. **Pack:** event; the time-skip trap (rule 2).
- **Mount Acidale** *(Spenser, The Faerie Queene, Book VI)*: a hill where the Graces and a ring of maidens dance to Colin Clout's pipe, and vanish the moment a stranger steps out of hiding. **Pack:** structure; a hilltop glade whose dancers disappear when approached.

### 3. Mounds, hills and barrows: the hollow hills

- **Sídh (sí)** *(Irish)*: the fairy mounds, often ancient burial mounds, where the Tuatha Dé Danann went to live after they gave up the surface; the aos sí are "the people of the mounds". **Pack:** structure, realm; the pack's core fae dungeon: a grassed mound with a hidden door and halls inside.
- **Knowe, sìthean** *(Scottish)*: a fairy hill. In Shetland and Orkney the trowie knowe is home to the trows, who come out at night, love music and lure fiddlers inside. **Pack:** structure; a smaller mound with a musicians' hall.
- **Howe** *(Yorkshire, Willy Howe)*: a round barrow where a rider saw a feast through an open door, was offered a cup, threw out the drink and galloped off with the cup. **Pack:** structure; a feast hall with a treasure to steal and a chase out.
- **Long barrow and the smith** *(English, Wayland's Smithy)*: a Neolithic chambered barrow named for Wayland the smith; leave a horse and a coin there overnight and find it shod in the morning. **Pack:** structure; a barrow that repairs tools overnight for an offering (the Smith profession).
- **Passage tomb** *(Irish, Brú na Bóinne)*: Newgrange, home of the Dagda and then of Aengus; the winter solstice sunrise shines down its passage into the chamber. **Pack:** structure; a chamber that opens only when the sunrise reaches it.
- **Hollow hills of the fairy kings and queens** *(Irish)*: Knockma (Finvarra, king of the Connacht fairies), Knockainey (Áine, with torches carried round it at Midsummer), Slievenamon (the mountain of the women, with Bodb Derg's sídh), Knockfierna (Donn Fírinne). **Pack:** structure; a seat for each noble (section 15).
- **Tomnahurich** *(Inverness)*: a fairy hill where two fiddlers played one night and came out a hundred years later, crumbling to dust in church. **Pack:** event; the time-slip again.
- **Doon Hill** *(Aberfoyle, Scotland)*: the minister Robert Kirk, who wrote The Secret Commonwealth (1691) about the fairies, was said to be taken into the hill; a lone pine on top holds him. **Pack:** structure; a hill with a single tree and a captive scholar, an earlier mortal (section 15).
- **Hob Hurst's House** *(Derbyshire)*: a barrow on the moor named for a hob, a hearth or wood spirit. **Pack:** structure; a hob's barrow.
- **Elf rocks (álfhóll)** *(Iceland)*: boulders and hillocks where the hidden people (huldufólk) live; roads are still bent round some. **Pack:** feature; large boulders that show lit windows at night.
- **Elf church** *(Iceland)*: a rock formation where the hidden people are said to hold their services. **Pack:** feature; a church-shaped rock with singing inside at night.
- **Fairy Glen** *(Skye; a modern name)*: a miniature landscape of small conical grassy hills and a rock outcrop called Castle Ewen. **Pack:** region; a terrain patch of small cone hills, each a candidate knowe.
- **Venusberg (Hörselberg)** *(German, the Tannhäuser legend)*: a mountain hiding the court of Venus, where the knight Tannhäuser spent a year in pleasure. **Pack:** structure; a court inside a mountain, the Unseelie pleasure hall.
- **Untersberg** *(Austria and Bavaria)*: a mountain full of halls, dwarfs and a sleeping emperor; people who wander in come back years later. **Pack:** structure; mountain halls with a time slip.
- **Houses of the janas (domus de janas)** *(Sardinia)*: rock-cut tombs called the houses of the janas, tiny fairies who weave on golden looms. **Pack:** structure; small rooms cut into a cliff face, with a loom (the Tailor profession).
- **La Roche-aux-Fées** *(Brittany)*: a long gallery grave the fairies built, carrying the stones in their aprons. **Pack:** structure; a long dolmen corridor.
- **Mámoa and anta** *(Galicia and Portugal)*: burial mounds and dolmens, homes of the mouras, enchanted maidens who guard treasure. **Pack:** structure; a mound with a guardian and a hoard.
- **The Green Chapel** *(Sir Gawain and the Green Knight, 14th century)*: the Green Knight's chapel is a hollow, overgrown barrow beside a stream, ominous and cave-like. **Pack:** structure; an Unseelie duelling ground.
- **Twilight's hollow hills**: Twilight Forest's three sizes of hollow hill generate only in its dimension, which B-022 closes.[^structures] **Pack:** their role (ore-rich hills with guardians) passes to the pack's own sídh.

### 4. Forts, earthworks and stones

- **Ringfort (ráth, lios, dún)** *(Irish)*: circular earthen banks of early medieval farmsteads, tens of thousands of them, long held to be fairy forts; damaging one brings ruin. **Pack:** structure, realm; the commonest small fae structure: a ring bank with hawthorns, a fae spawner inside.
- **Souterrain and fogou** *(Irish, Scottish, Breton; Cornish fogou)*: stone-lined passages under forts; the Cornish fogous are tied to the little people in lore *(unsure)*. **Pack:** structure under ringforts, the dungeon room.
- **Crannóg** *(Irish, Scottish)*: an artificial island dwelling in a lake, reached by a causeway or boat. **Pack:** structure; lake folk's hall.
- **Spriggans' hillfort** *(Cornwall, Trencrom Hill)*: spriggans, ugly guardians of the giants' treasure, haunt hillforts, cairns and cromlechs and can swell to giant size. **Pack:** structure; a hilltop ruin with a guardian that grows.
- **Castro** *(Galicia, Asturias, northern Portugal)*: Iron Age hillforts of round stone houses, home of the mouras encantadas. **Pack:** structure; a ring of round huts on a hill.
- **Stone circle** *(British, Irish, Breton)*: circles tied to fairies, giants and petrified dancers. **Pack:** feature or small structure.
- **Garden of the builders (mairubaratza)** *(Basque)*: small stone circles called the gardens of the mairu; the dolmens were thrown into place by the jentilak, the old giants. **Pack:** feature.
- **Dolmen (portal tomb, cromlech)** *(Irish "giant's grave", Welsh, Breton)*: a capstone on standing stones, a fairy table or a giant's bed. **Pack:** feature; an offering table (rule 13).
- **Standing stone** *(widespread)*: a menhir, a petrified person or a fairy marker; some go down to drink at the river at midnight in English tales. **Pack:** feature; stones that move at midnight.
- **Cairn** *(British, Irish)*: a heap of stones over a grave, guarded by spriggans or hiding a hoard. **Pack:** feature; buried treasure's counterpart.
- **Elf mill (älvkvarn)** *(Sweden)*: rocks with cup-shaped hollows where people left butter or coins for the elves to cure illness. **Pack:** block or feature; an offering stone that heals.
- **Fairy chimneys (peri bacaları)** *(Turkish, Cappadocia)*: tall cones of soft rock, called the chimneys of the peris, carved into dwellings. **Pack:** feature; rock spires with rooms, for dry land or the Unseelie Nether.
- **Fairy Steps** *(Cumbria)*: a narrow cleft stair in a limestone scar; climb it without touching either side and the fairies grant a wish. **Pack:** feature; a narrow stair with a wish at the top.
- **Fairy Bridge** *(Isle of Man)*: a bridge where travellers greet the little people aloud, or have bad luck. **Pack:** feature; a bridge that curses whoever crosses without the greeting (an interaction).

### 5. Trees, groves and gardens

- **Lone thorn (fairy tree)** *(Irish, British)*: a solitary hawthorn in a field belongs to the fae; felling it brings death or ruin, and roads have been rerouted round them in recent decades. **Pack:** feature; a single tree that curses whoever breaks it (rule 10).
- **Rag tree (clootie tree)** *(Scottish, Irish)*: a tree by a holy well hung with strips of cloth for healing. **Pack:** feature beside wells; decoration.
- **Elder Mother (Hyldemoer)** *(Danish, English)*: the spirit in the elder tree; ask her leave before cutting, or she follows. **Pack:** feature; an elder that must be asked (an interaction) before harvesting.
- **Oak, ash and thorn** *(English; Kipling's verse in Puck of Pook's Hill, 1906)*: where the three grow together the fairies may be seen. **Pack:** feature; a knot of three trees as a sighting place.
- **Herne's Oak** *(Windsor Forest)*: the oak haunted by Herne the Hunter, a horned rider of winter nights. **Pack:** feature; the Wild Hunt's rallying tree (the Pale Huntsman[^plotline]).
- **The Erl-King's alder wood** *(Goethe's ballad, 1782)*: the Erlkönig lures a child away in the mist; "alder king" is a mistranslation of the Danish elf king. **Pack:** region; a misty alder bog.
- **The Ghillie Dhu's birches** *(Scottish Highlands)*: a shy fae of birch thickets, dressed in leaves and moss. **Pack:** feature; a birch grove with a hidden hut.
- **The Leshy's forest** *(Slavic)*: the forest lord turns paths round, swaps signs and leads travellers in circles. **Pack:** region; a looping wood (rule 7).
- **Dryad grove** *(Greek)*: a grove whose nymphs live and die with their trees. **Pack:** feature.
- **Nemeton** *(Celtic, Gaulish)*: a sacred grove, the open-air temple of the druids. **Pack:** structure; a ritual clearing ringed by old trees.
- **Hollow-tree home** *(widespread)*: fae houses in hollow trunks and roots. **Pack:** structure; a cousin of the treehouse village.
- **The silver branch** *(Irish, the Voyage of Bran)*: a silver branch with white blossoms that makes music, from the apple trees of the Otherworld isles. **Pack:** feature; a silver-leafed apple tree that plays music.
- **The garden on the road to Elfland** *(Thomas the Rhymer)*: the Queen forbids Thomas to touch the fruit of a garden they pass. **Pack:** feature; fruit with the food taboo (rule 4).
- **Carterhaugh** *(the ballad of Tam Lin)*: a wood with a well and roses; picking a rose there summons Tam Lin. **Pack:** structure; a rose garden that summons an NPC.
- **Titania's bower** *(Shakespeare, A Midsummer Night's Dream)*: a bank of wild thyme, oxlips, violets, woodbine, musk-roses and eglantine where the fairy queen sleeps. **Pack:** feature; a flowered bank, rich builder decoration.
- **Bower of Bliss** *(Spenser, Book II)*: an enchanted garden of idle pleasure where knights forget their quests, destroyed by Guyon. **Pack:** structure; an Unseelie garden that traps those who rest in it.
- **Garden of Adonis** *(Spenser, Book III)*: the seed-garden where all living forms are born and to which they return. **Pack:** structure; a nursery of saplings and seeds (the Cultivator profession).
- **The golden apple tree** *(Hungarian, the tale of Árgyélus)*: a king's tree of golden apples, stripped each night by the fairy queen Tündér Ilona and her maidens; the prince who keeps watch follows her to fairyland. **Pack:** structure; a walled garden whose golden fruit vanishes at night.
- **The fairy widower's garden** *(Cornish, Cherry of Zennor)*: a girl goes to keep house for a widower and finds a lovely garden; the ointment for his child's eyes, rubbed in her own, shows her the little people all around. **Pack:** structure; a manor garden in glamour (rule 3).
- **Briar hedge** *(Sleeping Beauty, Perrault and Grimm)*: a thorn hedge grows over the sleeping castle for a hundred years. **Pack:** feature; a thorn wall round a ruin.
- **The tower of air** *(Arthurian, Brocéliande)*: Viviane shuts Merlin in an invisible tower of air, or under a hawthorn, with a spell he taught her. **Pack:** structure; an invisible enclosure in a wood, found by touch or a lens.
- **Fern-flower glade** *(Slavic, Kupala Night)*: on Midsummer night a fern blooms for a moment; whoever finds the flower gains luck and finds buried treasure. **Pack:** event; a glowing fern on one night of the year.
- **Toadstool grove** *(fairy-tale and Welsh lore: the ellyllon eat toadstools and "fairy butter")*: giant mushrooms and small lights. **Pack:** region feature; a mushroom hamlet.

### 6. Wells, springs, lakes and rivers

- **Fairy well (holy well)** *(British, Irish)*: wells with a guardian spirit, where pins, coins and rags are left for wishes and cures. **Pack:** feature; an offering well (rule 13), the desert well's counterpart.
- **Well of Segais (Connla's Well)** *(Irish)*: the well of wisdom under nine hazels; the nuts fall in and feed the salmon of knowledge. **Pack:** structure; a well with a fish to catch that grants knowledge (the earned-knowledge seed in [ideas](/ideas.md)).
- **Mímir's well** *(Norse)*: wisdom at the price of an eye. **Pack:** structure; knowledge at a lasting cost.
- **Fountain of Barenton** *(Breton, Brocéliande; Chrétien de Troyes' Yvain)*: pour its water on the stone beside it and a storm breaks, and the fountain's knight rides out. **Pack:** structure; a spring that starts a thunderstorm and a fight.
- **Valley of No Return (Val sans Retour)** *(Arthurian, Brocéliande)*: Morgan's valley, which holds unfaithful lovers until a true knight breaks the spell. **Pack:** region; a valley you can't leave until a task is done.
- **The lake maiden's lake** *(Welsh, Llyn y Fan Fach)*: a fairy woman rises with her magic cattle to marry a farmer, and leaves after three causeless blows, cattle and all; her sons become the Physicians of Myddfai. **Pack:** structure; a lake with fae cattle and a physician's lore (the Dowager Apothecary[^plotline]).
- **Lough Gur** *(Irish)*: Áine's enchanted lake; every seven years the enchanted Earl of Desmond rides across it, and in some tellings the water draws back to show a sacred tree *(unsure)*. **Pack:** event structure; a lake that drains on a cycle.
- **The Lady of the Lake's palace** *(Arthurian)*: Viviane's palace, hidden by an illusion of water. **Pack:** structure; a dry palace under a lake surface.
- **Lake with a hidden island** *(Welsh, Llyn Cwm Llwch)*: a door in a rock opened every May Day onto an invisible island garden in the lake, until a visitor stole a flower and it never opened again. **Pack:** event structure; a door open one day a year.
- **Nixie pond and Undine** *(German; Fouqué's Undine, 1811)*: water spirits who drown mortals or marry them. **Pack:** feature; a pond with a water spirit.
- **Näcken's waterfall** *(Swedish; the Norwegian fossegrim)*: a fiddler spirit of streams and falls who teaches music for an offering. **Pack:** feature; a falls that teaches a skill for a price (the Enchanter profession?).
- **Lorelei's rock** *(German, Brentano and Heine)*: a siren on a cliff over the Rhine whose song wrecks boatmen. **Pack:** feature; a river cliff with a lure.
- **Jenny Greenteeth's pond** *(Lancashire)*: a hag under duckweed-covered ponds who drags children in. **Pack:** feature; a weed-choked pond with a lurker.
- **Peg Powler's river** *(River Tees)*: a green-haired river hag; the river's froth is "Peg Powler's suds". **Pack:** feature.
- **Kelpie loch and each-uisge** *(Scottish)*: the water horse carries its rider into the loch; the each-uisge of the sea lochs is worse. **Pack:** feature; a loch mob that offers a ride.
- **The washer at the ford** *(Scottish bean-nighe; Breton night washerwomen)*: a woman washes the shrouds of the soon-to-die at a ford at night; seize her and she must grant wishes. **Pack:** feature and event.
- **The rusalka's willows** *(Slavic)*: drowned maidens sit in willows and birches by rivers in Rusalka Week and draw swimmers down. **Pack:** feature; riverside willows.
- **The vodyanoy's millpond** *(Slavic)*: the water grandfather lives in a palace under millponds, rich from sunken boats; millers bargained with him. **Pack:** structure; a palace under a mill pond beside a Create water wheel.
- **The haunted mill (njuggle)** *(Shetland)*: a water horse stops the wheels of water mills at night until driven off with fire or a knife. **Pack:** structure; a mill whose wheel stops at night (Create).
- **Fairy pools** *(Skye; a modern name)*: a chain of clear blue pools and waterfalls. **Pack:** feature.
- **Kitezh** *(Russian)*: a city made invisible beneath Lake Svetloyar to escape invaders; the pure still hear its bells and see its lights. **Pack:** structure; a city under a lake, seen only with a lens.
- **Nymphaeum** *(Greek and Roman)*: a grotto shrine built over a nymphs' spring. **Pack:** structure; a columned grotto fountain, the jungle temple's counterpart.
- **The xana's fountain** *(Asturias)*: xanas comb golden hair at springs and caves and guard treasure. **Pack:** feature.
- **The lamia's river** *(Basque)*: the lamiak, with webbed or duck feet, comb their hair with golden combs by rivers. **Pack:** feature.
- **Samodiva spring** *(Bulgarian, Serbian)*: springs of the samodivi and vilas; drink without leave at your peril. **Pack:** feature; a spring with a courtesy rule.

### 7. The sea, shores and islands

- **Tír na nÓg** *(Irish)*: the land of youth across the western sea; Oisín rode there with Niamh, stayed three years and came home to find three hundred gone. **Pack:** realm, or a far island.
- **Mag Mell** *(Irish)*: the plain of delight, an Otherworld paradise. **Pack:** region.
- **Tír fo Thuinn** *(Irish)*: the land under the waves. **Pack:** structure; a dry city on the sea floor.
- **Emain Ablach and Avalon** *(Irish, Welsh, Arthurian)*: the isle of apples, home of Manannán, or of Morgan and her sisters. **Pack:** structure; an apple island.
- **The Isle of Women** *(Irish, the Voyage of Bran)*: Bran's men stay what seems a year; the one who leaps ashore back in Ireland turns to ashes. **Pack:** structure; an island with a time slip.
- **Hy-Brasil** *(Irish)*: a phantom island off the west coast, visible one day in seven years. **Pack:** event structure; an island that appears on a cycle.
- **Hildaland and Finfolkaheem** *(Orkney)*: the Finfolk summer on Hildaland, an island invisible to mortals, and winter in Finfolkaheem, a glittering city on the sea floor. **Pack:** structure pair; a hidden island and a lit undersea city, the ocean monument's counterpart.
- **Selkie skerry** *(Orkney, Shetland, Faroes, Ireland)*: rocks where seals shed their skins and dance as people; hide a skin and the selkie must stay. **Pack:** feature; a skerry with seal folk.
- **The merrow's house** *(Irish; Croker's The Soul Cages, 1825)*: a merrow keeps the souls of drowned sailors in lobster pots under the sea. **Pack:** structure; an undersea cottage with caged souls.
- **The Minch** *(Scottish)*: the strait of the Blue Men, who challenge captains to rhyme and sink those who fail. **Pack:** feature; a whirlpool strait.
- **The Cailleach's whirlpool** *(Scottish, Corryvreckan)*: the winter hag washes her great plaid in the whirlpool before winter, and it comes out white, the snow that covers the land. **Pack:** event; a whirlpool that starts the winter (the Unseelie winter band in worldgen[^worldgen]).
- **Ys** *(Breton)*: a city drowned when the princess Dahut opened the sluice gates; its bells ring under the sea. **Pack:** structure; a drowned city with sluice gates.
- **Lyonesse** *(Cornish)*: a land between Cornwall and Scilly drowned in a night. **Pack:** region; drowned ruins along a coast.
- **Cantre'r Gwaelod** *(Welsh)*: the drowned hundred, lost when the sluice keeper got drunk; its bells are heard under Cardigan Bay. **Pack:** structure; a drowned town with bells (bell bronze is a pack alloy[^materials]).
- **Buyan** *(Russian)*: an island in the ocean that comes and goes, with the Alatyr stone and the oak where Koschei hid his death. **Pack:** structure; an island with a magic stone.
- **The Dragon Palace (Ryūgū-jō)** *(Japanese, Urashima Tarō)*: the sea king's palace; Urashima stays three days and returns three hundred years later. **Pack:** structure; the time slip from another tradition.
- **The sea king's palace** *(Andersen, The Little Mermaid, 1837)*: walls of coral and amber windows at the bottom of the sea. **Pack:** structure.
- **Fata Morgana** *(Italian, Strait of Messina)*: mirages of castles in the air over the sea, credited to Morgan le Fay. **Pack:** event; mirage castles on the horizon that vanish when approached (rule 3).
- **The bucca's shore** *(Cornish)*: fishermen left a fish on the sand for the bucca, the sea spirit. **Pack:** feature; an offering shore.
- **Nereids' caves** *(Greek)*: sea caves of the sea nymphs. **Pack:** feature.

### 8. Underground: caves, mines and halls

- **Knockers' mine** *(Cornish; Welsh coblynau)*: knockers tap in the tin mines to lead miners to rich lodes, or warn them before a collapse, and get a corner of the pasty. **Pack:** structure; the mineshaft's counterpart; knocking that points to ore, and to firedamp, the pack's explosive mine gas.[^gases]
- **Kobold mine** *(German)*: kobolds plagued the miners; cobalt is named after them, and nickel after Kupfernickel, "copper-demon". Both are pack metals.[^materials] **Pack:** structure; a mine rich in cobalt and nickel with firedamp-belching kobolds (a seed in [ideas](/ideas.md)).
- **Dwarf forges** *(Norse Niðavellir and Svartálfaheimr; German Alberich)*: underground smiths who forge treasures for the gods. **Pack:** structure; a forge hall (the Smith and Metallurgist professions).
- **Hall of the Mountain King** *(Norwegian, Dovre; Ibsen's Peer Gynt, 1867)*: the troll king's hall inside the mountain. **Pack:** structure; a troll hall under the peaks.
- **Hob hole** *(Yorkshire, Runswick Bay)*: a cave where a hob cured whooping cough if mothers called to him. **Pack:** feature; a healing cave.
- **Pixies' Holt and Pixies' Parlour** *(Devon)*: caves where pixies gather; visitors leave a pin. **Pack:** feature; a small cave with an offering.
- **Black Annis's Bower** *(Leicestershire)*: a cave in the Dane Hills, under an oak, that a blue-faced hag dug with her nails. **Pack:** structure; an Unseelie hag's cave.
- **St Martin's Land** *(English, the Green Children of Woolpit, 12th century)*: two green-skinned children said they came from a twilight land where the sun never rose, with a bright land across a river, and arrived by following their flocks into a cavern. **Pack:** realm or region; a twilight country underground, a home for a cave biome.
- **Mari's cave** *(Basque)*: the goddess Mari lives in mountain caves (Anboto) among gold; visitors must address her familiarly and leave facing her *(unsure on the details)*. **Pack:** structure with courtesy rules (rule 8).
- **The sleeping host** *(Welsh Craig-y-Dinas, German Kyffhäuser, English Sewingshields)*: a king and his warriors sleep under a hill until they're needed; a bell, a horn or a sword wakes them. **Pack:** structure; the war stage's army in reserve, woken for the war.
- **The monaciello's tunnels** *(Naples)*: the little monk haunts the old aqueduct tunnels, playing tricks or leaving coins. **Pack:** structure; old aqueducts under the land.
- **Crystal grotto** *(fairy-tale)*: a cave of crystals and fae light. **Pack:** already in the biome pool (glowing grotto, prismachasm[^worldgen]); a small grotto structure for the rest.

### 9. Courts, palaces and castles

- **The Seelie Court** *(Scottish)*: the blessed fae, mostly kindly, who ride out in procession. **Pack:** region and structures; the summer court of worldgen's warm band.[^worldgen]
- **The Unseelie Court** *(Scottish)*: the host that is never blessed, riding at night. **Pack:** the Nether as their lands.[^vision]
- **Elfhame (Elphame)** *(Scottish; Tam Lin, Thomas the Rhymer, the witch trials)*: the Queen of Elfland's realm and court, reached under the hill. **Pack:** the rulers' court (section 15).
- **Caer Siddi** *(Welsh, Preiddeu Annwfn in the Book of Taliesin)*: the fortress of Annwn where Gwair lay chained. **Pack:** structure; a prison fortress.
- **Caer Pedryvan** *(Welsh, same poem)*: the four-cornered fortress, which in one reading turns four times *(readings differ)*, where the cauldron of Annwn's chief, which won't boil a coward's food, was kept. **Pack:** structure; a castle that rotates on a Create bearing, with a cauldron.
- **Caer Wydyr** *(Welsh, same poem)*: the glass fortress, with six thousand men on its walls whose sentinel would not speak. **Pack:** structure; a glass fortress, the Glasswright's seat.[^plotline]
- **The other caers of Annwn** *(Welsh, same poem)*: Caer Feddwid (the fort of carousal), Caer Golud, Caer Rigor, Caer Vandwy, Caer Ochren; of Arthur's three shiploads, only seven came back. **Pack:** a series of trial structures, the trial chambers' counterpart.
- **Gwyn ap Nudd's palace** *(the Life of Saint Collen)*: Collen was led into a splendid palace on Glastonbury Tor, threw holy water, and found himself alone on the bare hill. **Pack:** event structure; a palace that is glamour (rule 3).
- **Castle spinning on a duck's leg** *(Hungarian folk tales)*: a castle that turns on a duck's leg. **Pack:** structure; a rotating palace on a Create contraption.
- **Tündér Ilona's castle** *(Hungarian)*: the fairy queen's castle, which the prince Árgyélus seeks across the world. **Pack:** structure.
- **The castle on the glass hill** *(Norwegian, The Princess on the Glass Hill; Polish, The Glass Mountain)*: a princess or castle atop a hill of slick glass that only the bold can climb. **Pack:** structure; a climbing challenge.
- **The castle east of the sun and west of the moon** *(Norwegian)*: a troll castle that can be reached only by riding the four winds. **Pack:** structure; reached by riding a wind (zephyr gives slow falling[^gases]).
- **Lusignan** *(French, Mélusine)*: the fairy Mélusine built the castle overnight; her husband broke his vow never to see her bathing on Saturdays and saw her serpent's tail. **Pack:** structure; a castle with a forbidden chamber.
- **Hautdesert** *(Sir Gawain and the Green Knight)*: a splendid castle that appears in a wild forest on Christmas Eve; its lord, the Green Knight in disguise, proposes an exchange of winnings for three days. **Pack:** structure; a castle with a guest bargain, the woodland mansion's counterpart.
- **Oberon's realm** *(the French romance Huon of Bordeaux, 13th century)*: Oberon, a small king of fairy, rules Momur, beyond an enchanted wood *(unsure on the spelling)*. **Pack:** structure; a fae king's seat behind a wood that misleads.
- **The fairy palace of Phantastes** *(George MacDonald, 1858)*: a white marble palace where statues dance when no one looks, and a library whose books you live inside. **Pack:** structure; statues that move when unseen (the Easy Model Entities seed in [ideas](/ideas.md)).
- **The elf hill (Elverhøj)** *(Danish; Andersen's The Elfin Hill, 1845)*: a hill raised on pillars where the elf king holds a feast. **Pack:** structure; a hill that lifts to show a hall on feast nights.
- **The Snow Queen's palace** *(Andersen, 1844)*: halls of driven snow lit by the northern lights, a frozen lake cracked into pieces at the centre. **Pack:** structure; the winter court's seat, built of blue and packed ice that a gas collector can draw rime from (rime never forms as natural clouds, the author's call).[^gases]
- **Vila's cloud castle** *(South Slavic)*: vilas live on mountain peaks and in clouds, and build castles at the clouds' edge *(unsure)*. **Pack:** structure; a floating castle.
- **Peristan and Mount Qaf** *(Persian)*: the land of the peris, by the emerald mountains that ring the world. **Pack:** realm; the Veil's edge as the mountain at the rim of the world.
- **The keep with the fairy flag** *(Dunvegan, Skye)*: a clan's silk banner, a fairy gift that brings help when waved, three times only. **Pack:** structure; a mortal keep holding a fae relic.
- **The castle in the thorns** *(Sleeping Beauty)*: the castle that slept a hundred years under its briar hedge. **Pack:** structure; a ruin wrapped in thorn (see the briar hedge).

### 10. Markets, fairs and processions

- **Goblin Market** *(Christina Rossetti, 1862)*: goblin men cry their fruit in the glen at evening; one taste brings longing and wasting. **Pack:** event structure; a dusk market in a glen, with the food taboo; a setting for the living-economy pillar.[^vision]
- **The fairy fair** *(English, the Blackdown Hills)*: a man saw a fair of little people on a hillside with stalls and crowds; when he rode in, he felt a blow and saw nothing *(unsure on the details)*. **Pack:** event; a market seen from afar that's gone up close.
- **The fairy rade** *(Scottish)*: the court rides in procession with bells on its bridles at Beltane and Samhain; Tam Lin rides in it. **Pack:** event; a night procession along a trod.
- **The Wild Hunt** *(Germanic and English; the Welsh Cŵn Annwn)*: a spectral hunt with hounds sweeping the winter sky; Gwyn ap Nudd leads the Welsh hunt. **Pack:** event; the Pale Huntsman's riders.[^plotline]
- **The fairy funeral** *(Cornish, Lelant; Robert Hunt's Popular Romances, 1865)*: a tiny funeral procession seen at night inside a church. **Pack:** event.
- **The teind** *(Tam Lin)*: every seven years the court pays a tithe to hell and chooses a mortal to send. **Pack:** event; a seven-day cycle at the court, a story beat.
- **Midsummer revel** *(Shakespeare; Slavic Kupala; Swedish Midsummer)*: the fae's great festival on the shortest night. **Pack:** event; a yearly festival with the fern flower and the Sânziene.
- **The border fruit trade** *(Hope Mirrlees, Lud-in-the-Mist, 1926)*: fairy fruit is smuggled over the hills into a town that has outlawed it. **Pack:** a model for the merchant's trade between the realms.[^vision]

### 11. The household and the farm

- **The brownie's corner** *(Scottish, Northern English)*: a brownie works through the night for a bowl of cream and a bannock; give it clothes and it leaves for good. **Pack:** block; a hearth corner that does small chores while fed, and leaves if given cloth.
- **The hob's hearth** *(English, Lob-lie-by-the-fire)*: a hairy hearth spirit who does the farm's heavy work for a place by the fire. **Pack:** block.
- **The night workshop** *(German, the Heinzelmännchen of Cologne; Grimm's The Elves and the Shoemaker)*: little folk did the craftsmen's work at night, until a tailor's wife scattered peas on the stairs to see them and they left; the shoemaker's elves left once given clothes. **Pack:** structure; a town workshop where work gets done overnight, a fae echo of the factory theme.
- **The tomte's barn** *(Scandinavian tomte and nisse)*: the farm's guardian lives in the barn and wants porridge with butter at Yule. **Pack:** structure; a fae farmstead.
- **The domovoi's stove** *(Slavic)*: the household spirit behind the stove, carried to a new house in a shoe or with embers from the old hearth. **Pack:** block; a hearth spirit moved with its embers.
- **The bannik's bathhouse** *(Slavic)*: the spirit of the banya, who takes every third or fourth steaming for himself and his guests. **Pack:** structure; a bathhouse full of the pack's steam.[^gases]
- **The ovinnik's barn** *(Slavic)*: the spirit of the grain-drying barn, who burns it down if slighted. **Pack:** structure; a drying barn.
- **The fenodyree's barn** *(Manx)*: a hairy fae who mows and threshes for a farmer; given clothes, he leaves. **Pack:** structure; a farm barn.
- **The clurichaun's cellar** *(Irish)*: the leprechaun's drunken cousin haunts wine cellars. **Pack:** structure; a cellar room.
- **The leprechaun's bench** *(Irish)*: a solitary shoemaker under a hedge, with a crock of gold he'll trick you out of. **Pack:** feature; a tiny bench with a buried crock, buried treasure's counterpart.
- **The fairy midwife's errand** *(widespread)*: a midwife is fetched at night to a fine house to deliver a fairy child; ointment in her eye shows her a cave instead. **Pack:** structure in glamour (rule 3).
- **Changeling's cradle** *(widespread)*: the cradle where a fairy child was swapped for a mortal one. **Pack:** block or room; a story clue.
- **Apotropaic marks** *(English; daisy wheels, witch bottles, horseshoes)*: protective carvings round doors and hearths, bottles buried under thresholds. **Pack:** blocks for the builder track that also ward (rule 5).

### 12. Hostile and haunted places

- **The redcap's tower** *(Scottish Borders, Hermitage Castle)*: redcaps live in ruined border towers where blood was spilt and re-dye their caps in it; they wear iron boots, and scripture drives them off. **Pack:** structure; the pillager outpost's counterpart, Unseelie.
- **The powrie's tower** *(Scottish Borders)*: a sound like flax being beaten in old towers foretells a death. **Pack:** feature of the redcap's tower.
- **The buggane's chapel** *(Isle of Man, St Trinian's)*: a chapel whose roof the buggane tore off each time it was rebuilt. **Pack:** structure; a ruin you can't roof: placed roof blocks are torn away at night.
- **The boggart's clough** *(Lancashire, Boggart Hole Clough)*: a wooded ravine haunted by a boggart, a house spirit gone bad. **Pack:** feature.
- **The barghest's lane** *(Yorkshire)*: a black dog haunting lanes, snickets and churchyards. **Pack:** feature; a mob spawn along a sunken lane.
- **Will-o'-the-wisp marsh** *(widespread; Welsh ellylldan, Somerset hinkypunk)*: lights over the bog that lead travellers into the mire. **Pack:** region feature; real wisps are marsh gas, so the pack's bog miasma and glimmermist could make them.[^gases]
- **The gwyllion's road** *(Welsh)*: mountain hags who mislead travellers on the high paths. **Pack:** feature; a mountain path with rule 7.
- **The nuckelavee's shore** *(Orkney)*: a skinless horse-and-rider demon from the sea that can't cross fresh water. **Pack:** event; an Unseelie shore, with streams as refuges.
- **The baobhan sith's shieling** *(Scottish Highlands)*: lovely women who come dancing to a hunters' hut and drink their blood. **Pack:** structure; a hunters' bothy that's a trap.
- **The glaistig's castle** *(Scottish)*: a half-woman, half-goat spirit bound to a castle and its cattle, kindly or cruel. **Pack:** structure; a ruined keep with a guardian.
- **The banshee's castle** *(Irish)*: a family's keening spirit, heard before a death. **Pack:** structure; keening heard before an attack.
- **The dullahan's road** *(Irish)*: a headless rider for whom gates fly open; gold drives him off. **Pack:** event; a rider on a night road.
- **The Sluagh's west window** *(Scottish Highlands)*: the host of the restless dead comes from the west, so west-facing windows are kept shut. **Pack:** mechanic; an open west window draws night attacks.
- **The noon witch's field** *(Slavic poludnitsa)*: she strikes down field workers at midday. **Pack:** event; fields dangerous at noon.
- **Baba Yaga's hut** *(Slavic)*: a hut on chicken legs that turns on command, inside a fence of bones topped with skull lanterns. **Pack:** structure; a turning or walking hut (a Create contraption or a script mob).

### 13. Places that move, vanish or come on a cycle

These need a structure that changes state, which is the costly part (open questions).

| Place | Section | How it behaves |
|---|---|---|
| Hy-Brasil | 7 | appears one day in seven years |
| Hildaland | 7 | invisible to mortals |
| Lough Gur | 6 | drains, or its rider comes, every seven years |
| The hidden island of Llyn Cwm Llwch | 6 | its door opens one day a year |
| Kitezh | 6 | seen only by the worthy |
| Gwyn ap Nudd's palace | 9 | gone when holy water touches it |
| Hautdesert | 9 | appears in the wild on one night |
| Fata Morgana | 7 | gone when approached |
| The fairy fair | 10 | gone when approached |
| Goblin Market | 10 | only at dusk |
| Fern-flower glade | 5 | one night a year |
| The door in the hill | 1 | open on set nights |
| Caer Pedryvan, the spinning castle | 9 | rotates |
| Baba Yaga's hut | 12 | turns and walks |
| Will-o'-the-wisps | 12 | move and lead away |
| The twilight border | 1 | ebbs and flows |

### 14. Otherworlds: realm-scale places

| Realm | Tradition | What it is | Pack fit |
|---|---|---|---|
| Elfhame | Scottish | the Queen of Elfland's realm under the hill | the realm at large, the overworld |
| Annwn | Welsh | the Otherworld of Arawn, later of Gwyn ap Nudd; Pwyll rules it for a year in Arawn's shape | the caers (section 9) as a dungeon series |
| Tír na nÓg, Mag Mell, Tír Tairngire | Irish | the lands of youth, delight and promise over the sea | a far island, or the story's "other side" |
| Tír fo Thuinn | Irish | the land under the waves | the deep ocean |
| Avalon, Emain Ablach | Arthurian, Irish | the isle of apples | an island |
| Álfheimr | Norse | the light elves' world, given to Freyr | the Seelie summer court |
| Svartálfaheimr, Niðavellir | Norse | the dark elves' and dwarves' world | the underground, the forges |
| Tündérország | Hungarian | fairyland | the realm at large |
| Iriy (Vyraj) | Slavic | the warm land beyond the sea where birds winter and souls go *(unsure on its keeper)* | the Veil's edge |
| Peristan, Mount Qaf | Persian | the peris' land at the emerald mountains ringing the world | the Veil's edge as the world's rim |
| St Martin's Land | English | a twilight land underground | the cave biomes |
| Faerie Land | Spenser | the allegorical realm of the Faerie Queene | the source of entries in sections 2 and 5 |
| Elfland | Dunsany | a land beyond a tide of twilight | the Veil's edge |

### 15. The pack's own: places from its story and systems

Not from any one tradition: places the pack's story and systems call for, each dressed in the motifs above.

- **The arrival site**: where the engineer came through the Veil while surveying a property for research; a survey camp half-swallowed by the realm (tent, tripod, notes). **Pack:** structure near spawn; the story's opening and its first lessons.[^vision]
- **The workshops of earlier mortals**: the realm has taken humans before (Thomas the Rhymer's seven years, Robert Kirk, the Green Children); ruins of their failed workshops, with journals that hint at the realm's rules. **Pack:** structure; the trail ruins' counterpart and a vehicle for the earned-knowledge seed in [ideas](/ideas.md).
- **The merchant's crossing**: a toll bridge, ford or caravan halt at a thin place where the merchant comes and goes; how to call and dismiss him is still open.[^vision] **Pack:** structure; his post.
- **The noble seats**[^plotline]: the Rootwarden in a living hall in a great tree or nemeton (section 5); the Pale Huntsman in a winter hunting lodge with kennels by Herne's Oak (sections 5, 10); the Glasswright in a glass fortress or lens tower (Caer Wydyr, section 9); the Ember Countess in an Unseelie pleasure court in the Nether (Venusberg, the Bower of Bliss); the Dowager Apothecary in a physic garden by a lake (the lake maiden's physicians, section 6). **Pack:** structures; places for stage 3.
- **The rulers' court**: Elfhame under a great hill, the seat of stage 4, where the teind is paid. **Pack:** structure, the largest.
- **The market hall**: where the stage 3 technology opens the market, set as a fae fair (Goblin Market, the fairy fair). **Pack:** structure; a setting for the living economy.
- **The war camp and the sleeping host**: stage 4's camps, and the sleeping host (section 8) as the army the player arms. **Pack:** structure.
- **Bog-iron beds and a bloomery ruin**: the realm's soft iron, smelted in an old fae bloomery by the bog. **Pack:** feature; teaches bog iron.[^materials]
- **Starfall crater**: a meteor crater with a fae shrine, the source of starfall iron, which has none yet.[^materials] **Pack:** structure; realm or the Veil's edge.
- **The sidhe-silver lode**: the hollow hill's treasure as the source of sidhe-silver, which also has none yet.[^materials] **Pack:** the reward inside a sídh (section 3).
- **The quicksilver spring**: a red-stained spring with pools of quicksilver among cinnabar (no cinnabar generates until B-026). **Pack:** feature; alchemy's raw stuff.
- **Wisp hollows**: glimmermist welling from fissures in hollows at night, fading under the open sky by day, as the realm's fairy lights.[^gases] **Pack:** feature.
- **Miasma mires**: sinking bog miasma pooling in hollows, the wisp marsh's hazard.[^gases] **Pack:** region feature.
- **Rime shrines**: winter-court shrines of blue and packed ice on cold heights, where a gas collector draws rime when it's cold enough to snow; rime never forms as natural clouds (the author's call) and sublimes in warm biomes.[^gases] **Pack:** feature; the igloo's counterpart.
- **Moonwater pools**: pools that fill with moonwater, a pack fluid, at full moon. **Pack:** event feature.
- **The iron-sick hospice**: where fae hurt by cold iron are tended; the war's medicine and the Dowager's trade. **Pack:** structure.
- **Fae hamlets**: the treehouse village under way in the Structure Dev world,[^custom] plus a toadstool hamlet, a crannóg village and a night-workshop town (section 11). **Pack:** structures; the villages' counterparts.

## Fae counterparts for the structures B-025 may disable

B-025 is deciding which of the pack's 98 still-generating structures to switch off.[^structures] Where a disabled structure gave the world something (a place to find, a loot source, a reason to travel), a fae counterpart could take its place:

| Disabled or doubtful structure | Fae counterparts |
|---|---|
| Villages (already off) | fae hamlets: the treehouse village, a toadstool hamlet, a crannóg village, the night-workshop town |
| Pillager outpost | the redcap's tower |
| Mineshaft | the knockers' mine, the kobold mine |
| Stronghold (the way to the End) | a passage tomb or a sídh holding a Veil gate |
| Ocean monument | Finfolkaheem, Tír fo Thuinn |
| Ocean ruins, shipwrecks | Ys, Cantre'r Gwaelod, Lyonesse, the merrow's house |
| Buried treasure | the leprechaun's crock, a spriggan's cairn |
| Desert and jungle temples | a nymphaeum, the houses of the janas, fairy chimneys |
| Swamp hut | the hag's cave, Jenny Greenteeth's pond, a wisp marsh |
| Igloo | a rime shrine, the Pale Huntsman's lodge |
| Woodland mansion | Hautdesert, Lusignan |
| Trial chambers | the caers of Annwn |
| Trail ruins | the workshops of earlier mortals, ringforts with something to dig up |
| Ruined portals | a collapsed Veil gate, a broken fairy ring |
| Ancient city (removed with the deep dark, [caves](/archive/proposals/caves.md)) | Kitezh, St Martin's Land |
| Monster room (dungeon) | a souterrain, Black Annis's Bower |
| Desert well | a fairy well, a rag tree |
| Twilight's hollow hills (with the dimension) | the sídh, the knowes |
| Nether fortress, bastion | the Ember Countess's court, the Venusberg |
| End city | Caer Wydyr, Peristan's palace at the world's rim |

## A first shortlist

Chosen for what they fill (a B-025 gap, a story need), what they reuse (gases, materials, Create, the Structure Dev tool) and cost. S: a feature or one template; M: a jigsaw of a few pieces; L: a large jigsaw, NPCs or a structure that changes state.

| # | Candidate | Form | Cost | Why |
|---|---|---|---|---|
| 1 | Fairy ring | feature | S | the pack's signature fae sight, everywhere; worldgen already asks for it |
| 2 | Ringfort with a souterrain | structure | M | the commonest fae structure; small enough to learn the tool on after the village |
| 3 | Sídh (the hollow hill) | structure | L | the main fae dungeon; the night door; home for sidhe-silver and later the noble seats |
| 4 | Knockers' mine | structure | M | replaces the mineshaft; knocking points to ore and firedamp |
| 5 | Wisp hollows and miasma mires | feature | S-M | makes the bogs fae with gases that already exist |
| 6 | Fairy wells and offering stones | feature | S | one offering mechanic (rule 13) used by many places |
| 7 | The arrival site and earlier mortals' workshops | structure | M | the story's opening; teaches the realm's rules |
| 8 | The redcap's tower | structure | M | replaces the outpost; Unseelie; cold iron in play |
| 9 | A drowned town with bells | structure | M | fills the empty ocean; bell bronze |
| 10 | Lone thorns and fairy paths | feature and mechanic | S | rule 10 is cheap and gives the realm teeth |
| 11 | Goblin Market | event structure | L | the economy's face; needs NPCs (Easy NPC) |
| 12 | Finfolkaheem | structure | L | replaces the ocean monument |

The author builds the pieces in the Structure Dev world; agents lay out the boxes, write the specs and wire the pools.[^custom]

## How it serves the pillars

1. **Two tracks:** the bowers, gardens, crannógs and treehouses are sights and models for the builder; decorative blocks found in them must stay obtainable without machines.[^vision]
2. **Factorio-scale production without the lag:** structures cost generation time, not tick time; places that change state cost scripts, so keep them few (section 13).
3. **One shared backbone:** the rotating castles, mills and millponds use Create.
4. **A living economy:** the market, the fair and the merchant's crossing give it places.
5. **Every recipe discoverable:** unaffected.

## Questions for the author

1. **Which traditions?** The Celtic core (Irish, Scottish, Welsh, Cornish, Manx, Breton) with the rest as accents, or all of them evenly?
2. **Real names or the pack's own?** Recommended: the real names. The author wants things recognizable (2026-12-16, said of creatures; places not asked yet).
3. **Which rules of Faerie become mechanics?** Time slips, glamour, the food taboo, fairy paths, cold iron?
4. **Should the counterparts replace B-025's disabled structures one for one,** or only where something is lost?
5. **Which shortlist entries first?** Recommended: the fairy ring and the ringfort.
6. **The verdict:** adopted, parked or rejected.

## Left out on purpose

- **Living indigenous traditions** with fae-like peoples (the Māori patupaiarehe of misty hilltops, the Filipino engkanto of balete trees, the Hawaiian menehune builders, the Cherokee Yunwi Tsunsdi, the Malay orang bunian): not covered in this glossary yet, but open to use: the author ruled out leaving anything out on these grounds (2026-12-16).
- **Works under copyright** (Dunsany and Mirrlees among those named here, depending on the country): used only as general motifs, never named in game.
- **Witches, giants, dragons and the dead,** except where a tradition ties them to the fae.

## Open questions

- The *(unsure)* points are unchecked; a research pass could check them, and every entry, before any is named in game.
- How cheaply can a structure change state (vanish, appear, open, turn)? A script swapping blocks, or a Create contraption for rotation; neither is tested for this.
- Which of the remaining biomes host which entries, now that 165 are disabled.
- Whether a structure can open only on a moon phase or at a time of day without a script on every chunk.

[^structures]: [The structure list for B-025](../../reference/research/2026-11-22-structures.md), 2026-11-22: 155 structures in 12 mods, 98 still generating, Twilight Forest's only in its dimension, which B-022 closes.
[^custom]: [Custom structures](/archive/proposals/custom-structures.md): YUNG's jigsaw engine by default, the Structure Dev world in which the author builds pieces, and the treehouse village as its first structure.
[^vision]: [The vision](/design/vision.md): the story, the four stages and the pillars; the Nether as the Unseelie lands and the End as the Veil's edge are a proposal the author is open to.
[^worldgen]: [Worldgen](/systems/worldgen.md), "The fae pool checked against the pack": the golden summer band for the Seelie court against the snowy Unseelie band, the cave biomes in the pool, and the open question on fairy rings as features.
[^plotline]: [The branching plotline](/proposals/branching-plotline.md), "The cast": the Rootwarden, the Pale Huntsman, the Glasswright, the Ember Countess and the Dowager Apothecary.
[^materials]: [Materials](/systems/materials.md): cold iron and bog iron, cobalt, nickel and bell bronze in the pack, and sidhe-silver and starfall iron with no source yet.
[^gases]: [Gases](/systems/gases.md): firedamp, glimmermist (rises, fades under open sky by day), bog miasma (sinks and pools), rime (never natural clouds: drawn from blue or packed ice by a collector where it's cold enough to snow; sublimes in warm biomes), zephyr (rises, gives slow falling, grounded by cold iron in R25) and steam; moonwater is one of the pack's fluids.
