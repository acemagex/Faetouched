---
type: Proposal
title: Fae creatures and characters, a glossary of candidates
description: A glossary of 298 fae creatures, characters and groups from folklore and fairy literature (Gaelic, Brythonic, English, Norse and Germanic, Slavic, Baltic, Finnic and Carpathian, southern and Alpine, Greek, and 36 from beyond Europe), each with a one-line pack angle (mob, NPC, boss, spirit of place and so on), including 47 named rulers and literary figures, plus a first shortlist by the vision's stages and folklore models for the plotline's cast. Builds nothing.
tags: [mobs, npc, lore, story, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
mods: { twilightforest: "4.8.3345", easy_npc: "7.22.2" }
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (the story, the four stages, the pillars, the Nether as the Unseelie lands and the End as the Veil's edge)
  - id: d0011
    resource: /decisions/0011-fae-and-fantasy-mobs.md
    title: 0011 Fae and fantasy mobs (the Twilight Forest and Mowzie's mobs kept for their fae fit; no 1.21.1 NeoForge mod adds folklore fae)
  - id: plotline
    resource: /proposals/branching-plotline.md
    title: The branching plotline (the Merchant, five nobles and two rulers; the war's enemy still open)
  - id: merchant
    resource: /systems/merchant.md
    title: The merchant (a protected villager, Easy NPC or a custom entity)
  - id: custom
    resource: /proposals/custom-mobs.md
    title: Custom mobs with real mechanics (EntityJS borrowing goals from installed mods; a Java mod on GeckoLib only for what borrowing misses)
  - id: materials
    resource: /systems/materials.md
    title: Materials, "The proposed spine" (bog iron the fae tolerate, human-world iron and steel as cold iron)
---

# Fae creatures and characters: a glossary of candidates

The author's request (2026-11-24): a glossary of fae creatures and characters, as exhaustive as possible, with descriptions, as candidates for the pack. No 1.21.1 NeoForge mod adds folklore fae,[^d0011] so each pick would be custom work, and this is the menu to pick from. Nothing here is built or chosen. It was first drafted as a Claude Doc (https://claude.ai/artifact/VAjTmq7R4rCKGCWF9UdVck), where the author can comment on entries; this concept is the copy kept in the bundle, and later edits to the doc aren't carried over unless it is filed again.

## How to read it

- Each table row gives the name (with other spellings), what the being is in folklore, and a **pack angle**: how it could enter the pack.
- **Roles:** *mob* (hostile, spawns in the world); *neutral* (leaves the player alone until provoked or offended); *ambient* (harmless life that makes a biome feel inhabited); *NPC* (traded with, quested for, bargained with); *boss* (a set-piece fight or summoned encounter); *mount* and *companion* (rideable or tameable); *spirit of place* (bound to one block, building, tree or water, and reacting to how it is treated); *event* (a timed or conditional encounter: a night procession, a stolen item, a bargain offered).
- **Where:** the realm is the overworld; the Unseelie lands are the Nether and the Veil's edge is the End, as the vision proposes.[^vision]
- "Already in the pack" marks beings that the Twilight Forest and Mowzie's Mobs supply today: the redcap, kobold, troll and wraith, and Mowzie's lantern as a will-o'-the-wisp.[^d0011]
- Creatures keep their folklore names in game, so players recognise them (the author's call, 2026-12-16: "I want things to be recognizable and relatable"). The plotline's cast has names of its own.[^plotline]
- The lore is from Claude's general knowledge and wasn't checked against sources; check a tradition before a creature is named after it (references at the end).
- **Places** and the rules of Faerie (cold iron, fairy food, time slips) are in the companion glossary written the same day, [Fae places and structures](/proposals/fae-places.md).

## Courts, hosts and kinds

Folklore sorts fae less by species than by allegiance and habit, and these groupings are the readiest frame for the pack's nobility and its war. They are factions and categories, not single creatures.

| Name | What it is | Pack angle |
| --- | --- | --- |
| Seelie Court | Scottish "blessed" court: fae inclined to help humans, though touchy and quick to punish insult. Rides in procession at the turn of the seasons. | Faction: nobles of both courts place contracts, in the plotline's rival pairs. |
| Unseelie Court | The "unblessed" court: malicious fae who attack travellers at night and never need provocation. | Faction: one candidate for the war's enemy; fits the Nether as the Unseelie lands. |
| Trooping fairies | Fae who live in communities under a ruler, travel in processions, and keep halls, feasts and hunts. | Settlements, processions, the nobility as a social class. |
| Solitary fairies | Fae who live alone and are usually tied to a task, place or household (brownies, leprechauns, banshees). | One-off encounters, NPCs and spirits of place scattered through the world. |
| Daoine Sídhe (Aos Sí) | "People of the mounds": the Irish fae nobility, said to descend from the Tuatha Dé Danann, living under hills and in fairy forts. | The ruling class; their mounds as structures. |
| Tuatha Dé Danann | The divine race of Irish myth, driven underground by the Milesians and remembered as the Sídhe. | Ancient precursors: ruins, relics and lore for the realm's history. |
| Wild Hunt | A spectral host of riders and hounds that sweeps across the sky on stormy nights, led by a figure such as Odin, Herne, Gwyn ap Nudd or King Arthur; seeing it foretells disaster or sweeps the watcher along. | Boss event during storms; its hounds as mobs. |
| Sluagh | The Scottish host of the restless dead, flying from the west in flocks and trying to snatch dying souls through west-facing windows. | Night event; a reason to build without west windows. |
| Fairy Rade | The formal procession of the Seelie Court, with bells on the horses' bridles, seen at Beltane and Halloween. | Ambient seasonal event; the moment to petition a noble. |
| Elphame / Elfhame | Scottish name for the land of the fae and its queen's realm. | Name for the realm itself. |
| Good Neighbours / Fair Folk / Gentry | Euphemisms used so as not to call the fae by name and draw their notice. | Flavour: villagers and lore books never say "fairy". |
| Changelings | Fae left in a human child's place, often an aged fae or a carved stock of wood under glamour. | Story hook for the player's own arrival; a mob that mimics villagers. |

## Ireland, Scotland and the Isle of Man

The Gaelic world gives the richest roster, 53 entries, and most of the images people already have of fae: banshees, water horses, selkies, the hollow hills.

### Ireland

| Name | What it is | Pack angle |
| --- | --- | --- |
| Banshee (bean sídhe) | A fae woman whose keening foretells a death in certain old families; sometimes seen combing her hair with a silver comb. | Event: a wail that warns of a boss or danger nearby. |
| Leprechaun (leipreachán) | Solitary fae shoemaker with a hidden crock of gold; caught and watched, he must give it up, but tricks his captor into looking away. | Neutral: a catch-and-hold encounter that pays out treasure. |
| Clurichaun | The leprechaun's night-time cousin, who haunts wine cellars, drinks the stock and rides sheep and dogs about the fields. | Spirit of place in cellars and breweries. |
| Far darrig (fear dearg) | "Red man": a small fae in a red coat and cap who plays gruesome practical jokes and asks to warm himself at the fire. | Event trickster; refusing him invites a worse joke. |
| Púca (pooka) | Shapeshifter, most often a sleek black horse with yellow eyes, also a goat, hare or dog; carries riders on a wild night ride. After Samhain it spoils the blackberries. | Mount you never control; seasonal event. |
| Dullahan | Headless rider who carries his own head and a whip made from a human spine; where he stops, someone dies. Gold drives him off. | Boss or night event, with gold as its weakness. |
| Cóiste bodhar | The "silent coach": a black death coach drawn by headless horses, often driven by the Dullahan. | Night event; a vehicle mob. |
| Fear gorta | "Man of hunger": an emaciated figure who begs in hard times and brings luck to those who share food. | NPC event: feed it for a reward. |
| Merrow (murúch) | Irish merfolk who travel through water by wearing a red feathered cap; the women are beautiful and marry humans, the men are ugly. | Ambient sea folk; the cap as a water-breathing item. |
| Leanan sídhe (Manx lhiannan shee) | A fae lover and muse whose poets and artists burn brightly and die young. | NPC bargain: a strong buff with a cost. |
| Gancanagh | "Love-talker": a male fae whose charm leaves those he meets pining to death. | Trickster NPC; probably one to skip. |
| Fetch | A spirit double of a living person; seen in the morning it means long life, at night an early death. | Mob that copies the player's look. |
| Grogoch | Small, hairy half-human fae, shared with Kintyre, who helps on farms and avoids clergy. | Helper NPC. |
| Sheerie | Wandering lights, said to be restless souls, that lead travellers astray in bogs. | Ambient bog lights. |
| Fomorians | Monstrous seafaring race, enemies of the Tuatha Dé Danann, often one-eyed or misshapen. | War faction: the realm's ancient enemy. |

### Scotland

| Name | What it is | Pack angle |
| --- | --- | --- |
| Brownie (brùnaidh) | Shaggy household spirit who does chores at night for a bowl of cream or porridge; leaves for good if given clothes or praised, and may turn into a boggart if wronged. | Companion or spirit of place that does small tasks. |
| Kelpie | Shape-shifting water horse of rivers and lochs whose sticky hide traps riders, whom it drowns. Whoever bridles it commands it. | Mob, or a mount once bridled. |
| Each-uisge (Irish each uisce) | Deadlier water horse of sea and loch that eats its riders and leaves only the liver. | Coastal night mob. |
| Selkie | Seals who shed their skins to walk as people; whoever hides a selkie's skin keeps her ashore until she finds it. | Ambient coastal folk; NPC with a quest to return a skin. |
| Ceasg | Highland mermaid with a salmon's tail who grants three wishes when caught. | Rare water encounter. |
| Blue Men of the Minch | Blue-skinned men in the strait off Lewis who raise storms and challenge captains to finish their rhymes. | Event: answer the rhyme or face the storm. |
| Bean nighe | The washer at the ford, washing the grave-clothes of those about to die; seize her and she may grant a wish. | Omen event at rivers. |
| Cù-sìth | Dark green hound the size of a calf; whoever hears its third bark dies. | Neutral hound; three barks as a warning. |
| Cat-sìth | Large black cat with a white spot on its chest, said to steal a soul before burial; some say a witch in cat form. | Neutral, or a rare pet. |
| Baobhan sìth | Beautiful women in green dresses hiding deer hooves, who dance with hunters and drink their blood. | Night mob disguised as an NPC. |
| Glaistig | Woman, half goat, in a green dress, who guards cattle or a house and may lure men to their deaths. | Spirit of place on farms. |
| Ghillie Dhu | Shy, dark-haired fae of birch woods, dressed in leaves and moss, kind to lost children. | Ambient in birch forests. |
| Ùruisg (urisk) | Lonely half-man, half-goat of waterfalls and pools, who follows travellers wanting company. | Neutral at waterfalls. |
| Redcap | Border goblin of ruined castles who dyes his cap in his victims' blood and wears iron boots. Shared with northern England. | Already in the pack (Twilight Forest). |
| Powrie and dunter | Border goblins of peel towers; the dunter's noise, like beating flax, foretells misfortune. | Spirit of place in ruins. |
| Bodach | Bogeyman who comes down the chimney for naughty children. | Night spook. |
| Fachan | Highland monster with one eye, one arm and one leg out of the middle of its body, hating all living things. | Mob. |
| Nuckelavee | Orcadian sea demon: a skinless horse with a man's torso fused to its back, whose breath blights crops. It can't cross fresh water. | Boss; streams as its border. |
| Trows | Small, ugly night fae of Orkney and Shetland who live in mounds, love music and kidnap fiddlers. | NPCs or neutrals in mound structures. |
| Finfolk | Sorcerous sea people of Orkney who carry humans off to Finfolkaheem, under the sea, and the vanishing island Hildaland. | Faction of the deep. |
| Hogboon | Orkney mound-dweller who guards the farm built beside his barrow (Norse haugbúi). | Spirit of place on farms. |
| Nuggle (njuggle, shoopiltee) | Shetland water horse that stops water mills at night by holding the wheel; a burning brand dropped down the shaft drives it off. | Spirit of place that stalls water wheels. |
| Wulver | Shetland man with a wolf's head who leaves fish on the windowsills of the poor. | Helpful NPC. |
| Shellycoat | Bogle covered in rattling shells who leads travellers astray near water. | Trickster near rivers. |
| Brollachan | Shapeless thing of darkness with only eyes and a mouth, which can say only "myself" and "thyself". | Mob. |
| Gunna | Tiree spirit in a fox skin who keeps cattle out of the crops. | Spirit of place on farms. |
| Loireag | Hebridean water fae who watches weaving and punishes sloppy work and bad singing. | Spirit of place at looms. |
| Seonaidh (Shony) | Sea spirit of Lewis, given ale in return for seaweed to manure the fields. | Spirit of place at the shore. |
| Cailleach Bheur | Hag of winter who shapes mountains with her hammer and freezes the ground with her staff. | Seasonal boss. |
| Bogle | General Scots name for a goblin that frightens or misleads but rarely harms. | Category for minor tricksters. |

### Isle of Man

| Name | What it is | Pack angle |
| --- | --- | --- |
| Fenodyree (phynnodderee) | Hairy, very strong Manx brownie who mowed and threshed for farmers and left when given clothes. | Helper NPC for farm work. |
| Buggane | Huge black-haired ogre with tusks, said to have torn the roof off St Trinian's church each time it was built. | Boss that wrecks roofs. |
| Glashtyn | Water goblin or water horse that comes up from the sea at night. | Coastal mob. |
| Moddey Dhoo | Black dog that haunted the guardroom of Peel Castle. | Spirit of place in castles. |
| Ben-varrey | Manx mermaid, sometimes generous with treasure to those who help her. | Ambient water NPC. |
| Arkan sonney | "Lucky piglet": a white fae pig that brings luck, and a coin in the pocket, to whoever catches it. | Ambient luck creature. |
| Tarroo-ushtey | Water bull that comes out of lakes to mix with cattle. | Neutral at lakes. |
| Mooinjer veggey | "Little people": the Manx fae, still greeted aloud at the Fairy Bridge. | Faction name; a greeting ritual. |

## Wales, Cornwall and Brittany

The Brythonic lands add lake maidens, mine spirits and the dancers of the standing stones, 28 entries; Welsh lake fae taught medicine, and Cornish knockers point miners to ore.

### Wales

| Name | What it is | Pack angle |
| --- | --- | --- |
| Tylwyth Teg | "Fair family": Welsh fae who dance in rings, live under lakes and hills and steal children; also called Bendith y Mamau. | Faction. |
| Gwragedd Annwn | Lake maidens who marry mortals but leave after three causeless blows; the Lady of Llyn y Fan Fach taught her sons the herb lore of the Physicians of Myddfai. | NPC who teaches medicine, which the war stage demands. |
| Ellyllon | Tiny elves who live on toadstools and "fairy butter" fungus; Queen Mab rules them. | Ambient. |
| Coblynau | Small mine fae who knock where rich ore lies. | Spirit of place in mines. |
| Bwbach | Welsh brownie who works for a bowl of cream and dislikes teetotallers and dissenting preachers. | Helper. |
| Pwca | Welsh puck who leads travellers by lantern to a cliff edge, then blows it out. | Trickster. |
| Gwyllion | Mountain hags who lead night travellers astray; they fear a drawn knife. | Mob in mountains. |
| Cŵn Annwn | White hounds with red ears, the hunting pack of the otherworld; their baying grows quieter as they come closer. | Mob; the Wild Hunt's pack. |
| Gwrach y Rhibyn | "Hag of the mist": a leathery-winged Welsh banshee who calls at windows before a death. | Omen event. |
| Ceffyl dŵr | Welsh water horse that can dissolve into mist from under its rider. | Mount or mob. |
| Afanc | Lake monster (beaver, crocodile or dwarf, by telling) that floods the land and was hauled from its lake by oxen. | Water boss. |
| Twrch Trwyth | A king turned into a giant boar, with a comb and shears between his ears, hunted across Wales by Arthur in Culhwch and Olwen. | Boss with loot between its ears. |
| Bwgan | Welsh bogey who frightens people at night. | Category for spooks. |

### Cornwall

| Name | What it is | Pack angle |
| --- | --- | --- |
| Piskies (pixies) | Small fae of Cornwall, Devon and Somerset who lead travellers astray ("pixy-led"), cured by turning your coat inside out; some thresh corn at night. | Trickster ambient on moors. |
| Knockers | Mine spirits who knock to show rich lodes or warn of collapse; miners left them the crust of their pasty. Emigrant miners took them to America as Tommyknockers. | Spirit of place in mines: a sound that hints at ore. |
| Spriggans | Ugly guardians of fairy treasure at cairns and cromlechs who can swell to giant size; they steal children and send blight. | Guardian mob at ruins. |
| Bucca | Sea spirit of fishermen, once given a share of the catch; later split into Bucca Gwidden (white, good) and Bucca Dhu (black, evil). | Spirit of place in harbours. |
| Browney | Spirit who guards bees; housewives called "Browney!" to settle a swarm. | Spirit of place for apiaries. |
| Small People and muryans | Cornish fae said to be ancient spirits who dwindle until they become ants (muryans). | Ambient lore: ants as fae. |
| Joan the Wad | Queen of the piskies, a wandering light paired with Jack o' Lantern; her figure is a Cornish luck charm. | NPC or luck charm. |

### Brittany

| Name | What it is | Pack angle |
| --- | --- | --- |
| Korrigans | Small fae of springs and standing stones who dance at night, lovely by night and withered by day, and punish whoever disturbs the dance. | NPCs at standing stones. |
| Kornandons, korils and poulpicans | Dwarfish fae of dolmens and heaths who force passers-by into their night dances until they drop. | Night event at dolmens. |
| Kannerezed noz | Night washerwomen who ask passers-by to help wring their sheets, then crush those who do it wrong. | Night event at rivers. |
| Morgens (mari-morgans) | Water women of Breton and Welsh lore who drown sailors and keep palaces under the sea. | Coastal mob. |
| Groac'h | Breton water witch or fae; the Groac'h of the Isle of Lok turns her lovers into fish. | Island boss or NPC. |
| Bugul-noz | "Night shepherd": a hideous but kind forest being who drives people home at dusk. | Neutral at dusk. |
| Teuz | Benevolent field spirit who helps farmers in need. | Helper. |
| Ankou | Death's servant, the last person to die each year in a parish, who collects souls in a creaking cart; death rather than fae, but met beside them. | Omen event. |

## England and the Lowlands

English lore, 23 entries, is strongest in household spirits, black dogs and water hags, and holds the two best engineering hooks in the glossary: the Kilmoulis of the mill and the Tiddy Mun, angered when the fens were drained.

| Name | What it is | Pack angle |
| --- | --- | --- |
| Hob (lob-lie-by-the-fire, hobthrust) | English household spirit who works at night for cream and plays tricks if slighted. "Dobby", a Yorkshire name, is now tied to Harry Potter and best avoided. | Helper NPC. |
| Hobgoblin | Friendly household goblin in older lore, later recast as wicked. | Category. |
| Boggart | A household spirit turned malicious, or a spirit of marsh and field; it follows a family that moves house. | Spirit of place that turns hostile. |
| Barghest | Monstrous black dog of Yorkshire with huge teeth and claws, an omen of death. | Mob. |
| Black Shuck | One-eyed black dog of East Anglia, said to have burst into Bungay church during a storm in 1577. | Mob or storm event. |
| Gytrash | Northern spirit in the shape of a horse, mule or great dog that haunts lonely roads. | Neutral roadside encounter. |
| Padfoot | Yorkshire black dog known by the sound of padding feet behind you. | Night stalker mob. |
| Grindylow | Water demon of Yorkshire and Lancashire ponds that drags children under. | Pond mob. |
| Jenny Greenteeth | Green-skinned river hag who drowns children under duckweed; Peg Powler is the River Tees' version. | River mob. |
| Black Annis | Blue-faced hag with iron claws who lived in a cave in Leicestershire's Dane Hills and ate children. | Boss in a cave lair. |
| Tiddy Mun | Spirit of the Lincolnshire fens who held back the floods; when the fens were drained, sickness came until people poured water back as an offering. | Spirit of place angered by draining and earthworks. |
| Yallery Brown | Tiny malicious being freed from under a stone, who curses his rescuer for thanking him. | Trickster event. |
| Hedley Kow | Northumbrian bogie that turns from a pot of gold into iron, then a stone, to tease whoever finds it. | Trickster event. |
| Brag | Northumbrian goblin horse or donkey that lets people mount, then throws them into a pond. | Trickster mount. |
| Kilmoulis | Lowland mill brownie with a huge nose and no mouth, who both helps and pesters the miller. | Spirit of place in mills. |
| Brown Man of the Muirs | Dwarfish Northumbrian guardian of moorland animals, hostile to hunters. | Spirit of place on moors. |
| Will-o'-the-wisp | Marsh light that leads travellers astray; also called jack-o'-lantern, hinkypunk, hobby lantern, spunkie and lantern man. | Ambient light; already in the pack as Mowzie's lantern. |
| Asrai | Shy water fae who come up only at night and melt into water if caught by sunlight. | Nocturnal ambient. |
| Feeorin | Small green Lancashire fae in red caps who love music and dancing. | Ambient. |
| Orchard guardians | Awd Goggie, the Gooseberry Wife, Churnmilk Peg and Melsh Dick: spirits that guard unripe fruit and nuts from children. | Spirits of place for crops. |
| Green Man | Foliate face carved in churches, read as a spirit of growth; Jack in the Green walks on May Day. | Decorative blocks for the builder track; a spring event. |
| Tom Tit Tot | Suffolk imp who spins for a girl and claims her unless she guesses his name; the English Rumpelstiltskin. | NPC event: guess the name. |
| Hytersprites | East Anglian fae, sometimes in bird form, who watch over children. | Ambient protectors. |

## Scandinavia, Iceland and the Germanic lands

Northern lore, 27 entries, supplies the smiths and miners: dwarves who forge treasures, kobolds who named cobalt, and mine monks who judge miners.

### Scandinavia and Iceland

| Name | What it is | Pack angle |
| --- | --- | --- |
| Álfar (elves) | Norse elves: light elves of Álfheimr and dark elves of uncertain kind; later Icelandic lore merges them with the hidden people. | Faction. |
| Huldufólk | Iceland's hidden people, who live in rocks and hills; roads are still routed around their rocks. | Spirit of place: build around elf stones or pay for it. |
| Huldra | Forest woman, beautiful from the front, with a cow's tail or a back hollow like a rotten tree, who lures men into the forest or the mountain. | NPC or neutral in forests. |
| Rå (skogsrå, sjörå, bergsrå) | Swedish keepers of forest, lake and mountain who reward respect and punish trespass; the skogsrå watches over charcoal burners' kilns. | Spirits of place, one per biome. |
| Ellefolk | Danish elf women who dance on moonlit meadows, hollow behind like a dough trough, ruled by an elf king. | Ambient night dancers. |
| Nisse / tomte | Small old farm guardian in a red cap who expects porridge with butter at Christmas and punishes laziness or slights. | Spirit of place on farms (the Tomtenissar mod was passed on). |
| Näcken / nøkken | Male water spirit who plays the fiddle to lure people into the water, and teaches it for an offering. | NPC teacher; water mob. |
| Fossegrim | Norwegian waterfall spirit who teaches the fiddle in exchange for a white kid on a Thursday night. | NPC at waterfalls. |
| Bäckahästen | Swedish brook horse that lures children onto its back, then plunges into the water. | Mob or mount. |
| Mara (mare) | Spirit that sits on sleepers' chests and rides horses at night, leaving their manes tangled. | Event that targets sleeping players. |
| Trolls | Big mountain trolls and smaller forest trolls who hate church bells and turn to stone in sunlight. | Mob; one is in the pack already (Twilight Forest). |
| Dvergar (dwarves) | Underground smiths who forged the gods' treasures, Mjölnir, Gleipnir and Draupnir among them; sunlight turns them to stone. | NPC smiths and crafters. |
| Vättar / vittra | Underground folk who live beneath farms; barns are built off their paths and dirty water is not thrown where they live. | Spirit of place underground. |
| Havfrue and havmand | Danish mermaid and merman, omens of storms. | Ambient sea folk. |

### German lands and the Low Countries

| Name | What it is | Pack angle |
| --- | --- | --- |
| Kobold | Household or mine spirit; cobalt is named after the mine kobolds blamed for ore that gave no metal. | Already in the pack (Twilight Forest's kobold; Kobold ore). |
| Heinzelmännchen | Cologne house gnomes who did the town's work at night until a tailor's wife scattered peas to see them; they never came back. | Helpers who leave if spied on. |
| Wichtel | Small helpful house and mine sprites. | Helpers. |
| Nixe / Nix | German water spirits; the female nixe sits on the bank combing her hair. | Ambient water folk. |
| Alp | Nightmare spirit that presses on sleepers, often wearing a hat of invisibility. | Sleep event. |
| Klabautermann | Ship kobold who helps the crew and is seen only when the ship is doomed. | Spirit of place on ships and contraptions. |
| Moosleute (moss people) | Small forest folk clad in moss, hunted by the Wild Hunt; they repay bread with leaves or shavings that turn to gold. | Ambient NPCs; the Hunt's quarry. |
| Weiße Frauen | White ladies near castles and springs who guard treasure and appear at noon or dusk. | Spirits of place. |
| Waldschrat | Shaggy wild sprite of the forest. | Ambient. |
| Bergmönch | Harz mine spirit in a monk's habit who rewards honest miners and punishes the rest. | Spirit of place in mines. |
| Witte wieven | Dutch "wise women": spirits seen as mist over barrows. | Ambient over barrows. |
| Kabouter | Dutch and Flemish gnome. | Ambient. |
| Ossaert | Flemish bogey that leaps on travellers' backs and grows heavier with every step. | Mob. |

## Slavic, Baltic, Finnic and Carpathian

Eastern Europe, 30 entries, gives a spirit to nearly every building on a farm, from the house and yard to the bathhouse and the drying barn, plus water spirits who bargain with millers.

### Slavic

| Name | What it is | Pack angle |
| --- | --- | --- |
| Leshy | Lord of the forest who grows from grass-high to tree-tall and leads people astray; wearing clothes inside out breaks the spell. Hunters and herders made pacts with him. | Forest boss, or an NPC to bargain with. |
| Rusalka | Water maidens who leave the rivers in Rusalia week to dance in the fields, and may tickle men to death. | Summer night mob. |
| Vodyanoy | Frog-faced "water grandfather" with a green beard who drowns people; millers bargained with him, and when angry he wrecks dams and mill wheels. | Spirit of place at water mills. |
| Domovoy | House spirit who lives behind the stove and is carried to a new home in embers. | Spirit of place in houses. |
| Kikimora | Female house spirit who helps a tidy house and torments a messy one; another kind lives in swamps. | Spirit of place. |
| Bannik | Bathhouse spirit; the third round of steam belongs to him. | Spirit of place in bathhouses. |
| Ovinnik | Spirit of the grain-drying barn, who burns it down if angered. | Spirit of place in barns. |
| Dvorovoy and polevik | Spirits of the farmyard and of the open fields. | Spirits of place on farms. |
| Poludnitsa (Lady Midday; Czech polednice) | Field spirit in white who appears at noon during harvest and questions or strikes workers. | Noon event in fields. |
| Vila | South Slavic nymphs of mountains, clouds and waters: warlike, skilled healers who shoot arrows at oath-breakers. | War allies; healer NPCs. |
| Bolotnik | Spirit of the swamp who drags walkers into the mire. | Swamp mob. |
| Likho | One-eyed embodiment of misfortune. | Curse event. |
| Vodník | Czech water goblin in a green coat who keeps drowned souls under upturned teacups. | Spirit of place; souls to free. |
| Permoník | Czech mine dwarf who helps miners. | Spirit of place in mines. |
| Skarbnik | Silesian mine treasurer who guards miners and treasure and punishes disrespect. | Spirit of place in mines. |
| Boginki | Polish water women who swap babies. | Water mob or event. |
| Alkonost, Sirin and Gamayun | Bird-women of paradise whose songs bring joy, sorrow or prophecy. | Ambient creatures. |
| Firebird (zhar-ptitsa) | Glowing bird whose single feather can light a room; the goal of many quests. | Rare creature; a light-source item. |

### Baltic and Finnic

| Name | What it is | Pack angle |
| --- | --- | --- |
| Laumės | Baltic fae women who weave, help orphans and steal children; tied to the rainbow. | NPC weavers. |
| Kaukas | Lithuanian hearth spirit who brings wealth to the house. | Helper. |
| Aitvaras | Lithuanian flying spirit, a fiery serpent or rooster, that brings stolen grain and gold to its owner. | Companion that fetches items. |
| Haltija | Finnish guardian spirit of a place: a house (tonttu), forest or water. | Spirit of place. |
| Näkki | Finnish water spirit who lurks under docks and drowns children. | Water mob. |
| Menninkäinen and maahinen | Finnish earth sprites and underground folk. | Ambient underground. |
| Hiisi | Spirits of sacred groves in old Finnish belief, later trolls or demons. | Forest mob. |

### Hungary and Romania

| Name | What it is | Pack angle |
| --- | --- | --- |
| Tündér | Hungarian fairies; Tündér Ilona is their queen. | NPC court. |
| Lidérc | Hungarian spirit hatched from a black hen's egg kept warm in an armpit; it brings its owner treasure and wears them out. | Bargain companion. |
| Iele | Romanian fae women who dance in rings at night; whoever watches goes mad or lame. | Night event. |
| Zâne | Kind Romanian fairies. | NPCs. |
| Ursitoare | Three fate fairies who decide a newborn's destiny. | Story NPCs. |

## France, Iberia, Italy and the Alps

Southern and Alpine lore, 27 entries, adds builders and teachers: Basque lamiak who raise bridges in a night, a wild man who taught smithing, and little Venetian prospectors who know where the gems are.

### France

| Name | What it is | Pack angle |
| --- | --- | --- |
| Fées | French fairies, often fate-women at a birth; they include the fées des houles of Breton and Norman sea caves. | NPCs. |
| Lutin (farfadet) | House sprite who helps or plays tricks and braids horses' manes at night. | Helper or trickster. |
| Gobelin | Norman household goblin, the source of the English word. | Helper. |
| Dames blanches | White ladies at bridges and ravines who demand a dance or a courtesy and throw the rude into ditches. | Event at bridges. |
| Drac | Provençal water dragon that took human shape and lured women into the Rhône to nurse its young. | River mob. |
| Matagot | Magic cat that brings its owner a gold coin each day if given the first mouthful of every meal. | Companion. |

### Iberia

| Name | What it is | Pack angle |
| --- | --- | --- |
| Xana | Asturian water nymphs who comb golden hair at springs, guard treasure and swap their babies (xaninos) for human ones. | NPCs at springs. |
| Trasgu | Asturian house goblin with a red cap, a limp and a hole in his left hand; driven off by an impossible task, such as carrying water in a basket. | Trickster. |
| Busgosu | Asturian half-goat guardian of the forest. | Neutral in forests. |
| Cuélebre | Asturian winged serpent that guards the xanas' treasure in caves. | Boss. |
| Nuberu | Asturian storm spirit who brings hail. | Storm event. |
| Mouras encantadas | Galician and Portuguese enchanted maidens who guard treasure in hillforts and springs. | NPCs at ruins. |
| Lamiak | Basque water fae with duck feet who comb their hair with golden combs and build bridges and dolmens in a single night. | Builder NPCs. |
| Basajaun | Basque "lord of the woods", a giant hairy wild man who guards flocks; humans stole his secrets of farming and smithing. | NPC who holds craft knowledge. |
| Iratxoak | Basque imps who do all your work while kept busy and make mischief when idle. | Helpers that need work. |
| Minairons | Catalan tiny beings kept in a needle case who must always be given work, or they turn on their owner. | Helpers that need work. |
| Encantades | Catalan water nymphs of springs and caves. | Ambient. |
| Duende | Spanish house goblin, also widespread in Latin America. | Helper or trickster. |
| Santa Compaña | Galician night procession of the dead, led by a living person carrying a cross. | Night event. |

### Italy, Sardinia and the Alps

| Name | What it is | Pack angle |
| --- | --- | --- |
| Monaciello | Neapolitan "little monk" who leaves coins or plays pranks, perhaps born of well-diggers moving through the city's tunnels. | Trickster. |
| Linchetto | Tuscan night sprite who torments sleepers. | Sleep event. |
| Salvanel | Wild man of the Dolomites who taught herders to make butter and cheese. | NPC teacher. |
| Aguane | Alpine water women with goat or backward feet who guard streams. | Spirits of place. |
| Saligen Fräulein | Blessed maidens of the Alps who protect chamois and give an endless ball of yarn; insulted, they leave forever. | NPCs. |
| Venediger Mandl | "Little Venetians": small foreign prospectors who visit the Alps for gold and gems and sometimes reward a helper with riches. | Merchant or prospector NPC. |
| Nörggen | Tyrolean dwarfs. | Ambient. |
| Janas | Sardinian tiny fairies who live in rock-cut tombs (domus de janas) and weave on golden looms. | Structure dwellers. |

## Greek and classical nature spirits

The nymphs, 15 entries, give the cleanest system for spirits of place: one kind per tree, spring, mountain, meadow and sea.

| Name | What it is | Pack angle |
| --- | --- | --- |
| Dryads and hamadryads | Tree nymphs; a hamadryad is bound to a single tree and dies when it is felled. | Spirits of place in trees. |
| Meliae | Nymphs of ash trees, born from the blood of Uranus. | Spirits of place in ash trees. |
| Oreads | Mountain nymphs; Echo was one. | Mountain ambient. |
| Naiads and limnades | Nymphs of springs, rivers, wells and lakes. | Spirits of place at springs. |
| Nereids and oceanids | Sea nymphs: the fifty daughters of Nereus, who calm storms, and the daughters of Oceanus. | Ocean ambient. |
| Alseids and leimakides | Nymphs of groves and of meadows. | Ambient. |
| Hesperides | Nymphs of the evening who tend a garden of golden apples guarded by the serpent Ladon. | Structure: a guarded garden. |
| Lampads | Torch-bearing nymphs of the underworld who follow Hecate. | Nether ambient. |
| Satyrs and fauns | Greek satyrs with horse or goat traits, followers of Dionysus; Roman fauns are goat-legged forest spirits. | Neutral forest NPCs. |
| Sirens | Bird-women whose song lures sailors onto the rocks. | Coastal mob. |
| Kallikantzaroi | Greek goblins who spend the year sawing at the world tree's roots and come up during the twelve days of Christmas to make mischief. | Winter event. |
| Neraides | In modern Greek folklore the nereids became fae who dance at springs and crossroads and carry off mortals. | Night event. |
| Kobaloi | Mischievous sprites of Dionysus' train; the word is possibly an ancestor of goblin, and perhaps of kobold (both contested). | Lore link to the kobolds. |
| Lares and penates | Roman household spirits, honoured at a shrine in every home. | A house-shrine block. |
| Genius loci | The Roman spirit of one particular place. | The idea behind every spirit of place here. |

## Beyond Europe

These 36 beings fill the same roles as the European fae elsewhere, and any of them may be used: no creature is ruled out or flagged for belonging to a living religion or tradition (the author's call, 2026-12-16).

| Name | Where | What it is | Pack angle |
| --- | --- | --- | --- |
| Peri (pari) | Persia | Winged spirits of great beauty, shut out of paradise until they atone; English writers translated them as fairies. | NPC court. |
| Div | Persia | Monstrous demons, enemies of peris and heroes. | War enemy. |
| Jinn | Arabia, the Islamic world | Beings of smokeless fire with free will. | Aggressive fire mob that throws fireballs. |
| Apsaras and gandharvas | India, Southeast Asia | Celestial dancers and musicians of Hindu and Buddhist tradition. | Ambient dancers and musicians at a court. |
| Yakshas | India | Nature spirits who guard treasure among tree roots. | Neutral guardian of buried treasure under old trees. |
| Nagas | India, Southeast Asia | Serpent beings of waters and the underworld. | Water or underground boss. |
| Fox spirits (kitsune, huli jing, gumiho) | Japan, China, Korea | Foxes that gain tails and power with age; tricksters and seducers; in Japan also messengers of Inari. | Neutral mob or trickster NPC. |
| Tanuki | Japan | Shapeshifting raccoon dogs who trick people with leaves turned into money. | Trickster. |
| Tengu | Japan | Mountain bird-men who teach swordsmanship and punish arrogance. | NPC teacher; mountain mob. |
| Kappa | Japan | River imps with a water-filled dish on the head; bow to one and it bows back, spills the water and loses its strength. They love cucumbers. | Water mob with a courtesy weakness. |
| Kodama | Japan | Spirits that live in old trees; cutting such a tree brings misfortune. | Spirit of place in trees. |
| Yuki-onna | Japan | Snow woman who freezes travellers with her breath. | Snow mob. |
| Zashiki-warashi | Japan | Child spirit of a house who brings fortune while it stays. | Spirit of place. |
| Tsukumogami | Japan | Tools and household objects that come alive after a hundred years and resent being thrown away. | Spirit of place: old machines that wake. |
| Kijimuna | Okinawa | Red-haired sprites of banyan trees who fish and help those they befriend. | Ambient; helps players who befriend it. |
| Dokkaebi | Korea | Goblins with magic clubs that summon anything; they love wrestling, pranks and buckwheat jelly. | Trader or wrestling NPC. |
| Diwata | Philippines | Guardian spirits of forests, mountains and seas. | Spirit of place for a forest, mountain or sea. |
| Engkanto | Philippines | Fair-skinned enchanted beings who lure mortals into their realm. | Event: a lure into another realm. |
| Duwende | Philippines | Small beings of anthills and old houses; people say "tabi tabi po" (excuse me) when passing. | Spirit of place; trampling its mound has a price. |
| Kapre | Philippines | Tall, dark tree giant who smokes a cigar in balete trees. | Neutral giant in large trees. |
| Tikbalang | Philippines | Horse-headed trickster who leads travellers astray; a shirt worn inside out breaks it, as in Europe. | Trickster event that turns travellers round. |
| Orang bunian | Malaysia, Indonesia | Invisible "hidden people" of the forest, close to Iceland's huldufólk. | Hidden NPC village in a forest. |
| Menehune | Hawaiʻi | Small craftspeople said to build fishponds and temples in a single night. | Helpers who build something overnight. |
| Patupaiarehe | Aotearoa (Māori) | Pale fae of misty hills who lure people with flute music and fear fire and red ochre. | Mist mob drawn by music and driven off by fire. |
| Saci | Brazil | One-legged prankster in a red cap who rides dust devils; trapped in a bottle, he must obey. | Trickster, caught in a bottle. |
| Curupira | Brazil | Forest guardian with backward-turned feet that confuse hunters' tracking. | Spirit of place in forests. |
| Chaneques | Mexico | Small earth guardians who frighten the soul out of trespassers. | Small mob that guards caves and springs. |
| Alux | Maya regions | Small field guardians who must be given offerings. | Spirit of place for farms; wants offerings. |
| Aziza | Fon (Benin) | Forest fae who give hunters practical knowledge and magic. | Forest NPC who teaches. |
| Mmoatia | Akan (Ghana) | Small forest beings with backward feet who teach herbal medicine. | NPC who teaches herbal remedies. |
| Yumboes | Wolof (Senegal) | Pale little people of the hills near Gorée who feast at night on stolen food. | Night event: a feast that steals food. |
| Abatwa | Zulu (South Africa) | Tiny people who ride ants and hide under grass blades. | Ambient; tiny ant riders. |
| North American little people | Many nations | Many nations tell of little people (Cherokee Yunwi Tsunsdi, Wampanoag pukwudgie and others). | Forest tricksters. |
| Wendigo (windigo) | Algonquian peoples (North America) | Gaunt, ever-hungry cannibal being of the northern winter, tied to famine and greed. | Winter hunter mob. Added at the author's request (2026-12-16). |
| Hidebehind | North America (lumber camps) | One of the loggers' tall-tale "fearsome critters": it stalks people in the woods and is always behind a tree, or behind them, when they turn to look. | Forest mob that moves only while unseen and ducks behind trunks when looked at. Added at the author's request (2026-12-16). |
| Mimi | Arnhem Land (Australia) | Thin spirits of the rock country who taught people to hunt and paint. | Ambient or NPC in rocky country. |

## Named rulers, heroes and literary fae

These 47 named figures are the readiest cast for the nobility and the war: fae kings and queens with their own courts and quarrels, and craft gods whose stories are already about making things.

| Name | Who they are | Pack angle |
| --- | --- | --- |
| Oberon | King of the fairies in A Midsummer Night's Dream, from the French romance Huon of Bordeaux; his name comes from the dwarf Alberich. | Noble. |
| Titania | Oberon's queen in the same play, attended by Peaseblossom, Cobweb, Moth and Mustardseed. | Noble with a retinue. |
| Puck (Robin Goodfellow) | Oberon's jester and England's best-known household trickster. | Trickster NPC. |
| Puck of Pook's Hill | Kipling's Puck (1906), the last of the People of the Hills, who shows two children England's past. | Lore narrator. |
| Queen Mab | "The fairies' midwife" in Romeo and Juliet, who drives a hazelnut chariot over sleepers and gives them dreams. | Dream event; noble. |
| Gloriana | The Faerie Queene of Spenser's poem (1590), ruler of Faerie Land. | Ruler. |
| Ariel | Air spirit bound to serve Prospero in The Tempest. | A bound servant. |
| Morgan le Fay | Enchantress and healer of Arthurian legend, ruler of the Isle of Apples. | Noble healer or rival. |
| Lady of the Lake (Nimue, Viviane) | Lake fae who gives Arthur Excalibur and raises Lancelot. | NPC who grants a weapon. |
| Mélusine | Water fae who becomes a serpent from the waist down every Saturday; she raised castles for her husband until he spied on her. | Noble who builds; a taboo quest. |
| Finvarra | King of the Connacht fae, ruling from Knockma; he carries off brides and loves horse racing. | Noble. |
| Áine | Fae queen of Munster, tied to Knockainey, midsummer and the harvest. | Noble. |
| Aoibheall | Fae queen of north Munster at Craig Liath, and judge of Merriman's poem The Midnight Court (1780). | Noble who judges disputes. |
| Clíodhna | Queen of the banshees, whose three birds sing the sick to health; a wave at Glandore bears her name. | Noble; healing birds. |
| Manannán mac Lir | Sea god of the Tuatha Dé Danann, lord of the Isle of Man, whose cloak of mist hides the otherworld. | Keeper of the Veil. |
| Fand | Manannán's wife, who loved Cú Chulainn. | Noble. |
| Midir | Lord of Brí Léith, who won Étaín back by wagering on games of fidchell with the king. | Noble who bargains over board games. |
| Niamh | Golden-haired princess of Tír na nÓg who took Oisín there; his three years were three hundred at home. | Story frame: time runs differently. |
| Balor | Fomorian king whose eye kills whatever it looks on; its lid takes four men to lift. | War boss. |
| Nuada | King of the Tuatha who lost his hand in battle and was given a working silver one. | Noble whose story is engineering. |
| Dian Cécht and Miach | Physicians of the Tuatha: the father made Nuada's silver hand, the son grew a flesh one, and the jealous father killed him. | Medicine NPCs for the war. |
| Goibniu, Credne and Luchta | The three craft gods of the Tuatha (smith, brazier and wright) who made a spear in three strokes; Goibniu's ale kept drinkers from ageing. | Patrons of the engineer; weapon contracts. |
| Lugh | Master of every art, admitted to Tara as the only one who held all of them. | Ruler; a master-of-all-skills goal. |
| Gwyn ap Nudd | Welsh lord of Annwn and the Tylwyth Teg, leader of the Wild Hunt. | War leader. |
| Arawn | King of Annwn who traded places with Pwyll for a year. | Noble. |
| Rhiannon | Welsh otherworld queen whose birds wake the dead and lull the living to sleep. | Noble. |
| Queen of Elphame | The unnamed fae queen of the Scottish ballads and witch trials, who takes Thomas the Rhymer. | Ruler. |
| Thomas the Rhymer | Thirteenth-century Scot who spent seven years in Elfland and came back unable to lie. | A human model for the player. |
| Tam Lin | A man taken by the fae and won back at Halloween by Janet, who holds him through every shape they turn him into. | Rescue event. |
| Herne the Hunter | Antlered spectre of Windsor Forest, later a leader of the Wild Hunt. | Boss. |
| King Herla | British king who feasted at a dwarf king's wedding and came home to find two centuries gone; he rides on forever. | Wild Hunt leader; time-loss lore. |
| Wayland the Smith (Völundr) | Legendary smith, called a prince of elves in the Edda; leave a horse and a coin at Wayland's Smithy overnight and it is shod by morning. | Smith NPC: leave an item and a coin, collect it improved. |
| Alberich | The dwarf of the Nibelungenlied who guards the Nibelungs' hoard and a cloak of invisibility (a dwarf king in later tellings). | Keeper of a dwarf hoard. |
| Andvari | Dwarf whose cursed ring was taken by Loki. | Story item. |
| Brokkr and Eitri (Sindri) | Dwarf brothers who forged Mjölnir to win a contest against the sons of Ivaldi. | Crafting-contest event. |
| Laurin | Dwarf king of the Tyrol whose rose garden was fenced by a silk thread; by his curse the Rosengarten peaks glow red at dusk. | Noble who wants decorative work. |
| Dovregubben | The Mountain King of the Dovre trolls in Ibsen's Peer Gynt (1867). | Troll ruler. |
| Rübezahl | Weather spirit of the Giant Mountains, generous to the poor and cruel to mockers. | Mountain NPC. |
| Erlking (Erlkönig) | Elf king who lures a feverish child to his death in Goethe's ballad (1782). | Night event. |
| Lorelei | Siren of a Rhine rock whose song wrecks boatmen (Brentano 1801, Heine 1824). | River boss. |
| Frau Holle and Perchta | Winter figures who reward the hard-working and punish the lazy; when Holle shakes her featherbed, it snows. | Seasonal NPC. |
| Rumpelstiltskin | Imp who spins straw into gold for a firstborn child, unless his name is guessed (Grimm, 1812). | Name-guessing event. |
| Baba Yaga | Forest witch in a hut on chicken legs who flies in a mortar and tests her visitors. | NPC with a walking structure. |
| Koschei the Deathless | Sorcerer whose death is hidden in a needle, in an egg, in a duck, in a hare, in a chest. | Boss behind a hidden-heart quest. |
| Pan | Greek god of shepherds and wild places. | Patron of the wild. |
| Goblin merchants | The fruit-selling goblins of Christina Rossetti's Goblin Market (1862), whose wares leave eaters craving more until they waste away. | A model for the merchant. |
| Tinker Bell | Barrie's fairy (1904), whose name and look are now tied to Disney. | Avoid. |

Everything here comes from folklore, myth or literature old enough to be out of copyright; later versions (Disney's Tinker Bell, Harry Potter's Dobby, twentieth-century fantasy novels) are not.

## A first shortlist

The strongest fits are the spirits that react to machines (mills, water wheels, dams, mines), because they show the pack's premise from the fae's side.

| Role in the pack | Candidates | Why they fit |
| --- | --- | --- |
| The merchant (stage 2) | Goblin merchants, Venediger Mandl, leprechaun, Wayland the Smith | Travellers between lands who deal in curiosities; Goblin Market's binding wares and Wayland's overnight smithing both suit a dealer in human-world parts.[^merchant] |
| The nobles and rulers (stages 3 and 4) | See the next table | Folklore models for the plotline's cast. |
| The war's enemy (stage 4) | The Fomorians under Balor; the Unseelie host with the Sluagh; the Wild Hunt with the Cŵn Annwn; the Dullahan; vila as allies | The plotline leaves the enemy open;[^plotline] the Fomorians are the ancient enemy of Irish myth, and the others are ready-made hosts with leaders. The Wild Hunt overlaps the Pale Huntsman, modelled on its leaders below, so it fits one role, not both. |
| The Nether as the Unseelie lands | Sluagh, redcaps, baobhan sìth, lampads, barghest and Black Shuck, Nuckelavee | The Nuckelavee can't cross fresh water, and the Nether has none. |
| The End as the Veil's edge | Manannán mac Lir, fetches and changelings, Finfolk and Hildaland, Hy-Brasil (places glossary) | Mist, doubles and islands that come and go suit the place where the Veil is thinnest. |
| Spirits of the machines | Kilmoulis, nuggle, vodyanoy, Tiddy Mun, knockers, coblynau, Skarbnik, Permoník, Bergmönch, Klabautermann, tsukumogami | Each reacts to something an engineer does: mills, water wheels, dams, drainage, mines, contraptions, old tools. |
| Building rules | Huldufólk, hamadryads, kodama | Reasons for the builder track to build around things; fairy thorns and fairy paths are in the places glossary. |
| Helpers | Brownie, fenodyree, Heinzelmännchen, minairons, iratxoak, bwbach | Small chores; minairons and iratxoak turn on the player when idle, a reason to keep a factory busy, and brownies leave if paid in clothes. |
| Builder-track figures | Laurin, Mélusine, lamiak, janas | Gardens, castles, bridges and looms: requests and sights for the builder that need no machines. |
| Ambient life | Ellyllon, Ghillie Dhu, moss people, asrai, selkies, merrows, arkan sonney, feeorin | Inhabitants that make biomes feel lived in. |
| Already in the pack | The Twilight Forest's redcap, kobold, troll and wraith; Mowzie's lantern as a will-o'-the-wisp; mist wolves as fae hounds | New picks need not duplicate these.[^d0011] |

## Folklore models for the plotline's cast

The plotline's cast has names of its own;[^plotline] folklore offers each member a model to borrow traits, requests and weaknesses from.

| Cast member | Folklore models | What to borrow |
| --- | --- | --- |
| The Merchant | Goblin merchants, Venediger Mandl, Wayland the Smith | A foreigner who comes and goes, bargains that bind, and work left overnight and collected improved. |
| The Rootwarden | Leshy, Brown Man of the Muirs, Green Man, hamadryads, Basajaun | A keeper who punishes careless felling, and a wild man who knows farming and smithing. |
| The Pale Huntsman | Gwyn ap Nudd, Herne the Hunter, King Herla, the Cŵn Annwn | A host that rides the sky in storms, and time lost by whoever joins it. |
| The Glasswright | Manannán mac Lir; Goibniu, Credne and Luchta | Mist as the Veil itself, and craft gods who made a spear in three strokes. |
| The Ember Countess | Lidérc, aitvaras, firebird, Queen Mab | Fiery familiars that bring their owner riches at a cost, and a capricious court hungry for novelties. |
| The Dowager Apothecary | Cailleach Bheur; Dian Cécht and Miach; the Lady of Llyn y Fan Fach; Morgan le Fay | A hag older than the hills, and healers whose knowledge founded a line of physicians. |
| The Queen and the King | Titania and Oberon, Finvarra, the Queen of Elphame | A royal quarrel (Oberon and Titania fall out over a changeling) and a court that keeps mortals for years. |

## How it serves the pillars

1. **Two tracks:** the builder-track figures and the helpers give the builder encounters that need no machines; any decorative block a creature drops or guards must stay obtainable without machines.[^vision]
2. **Factorio-scale production without the lag:** spirits of place that watch machines mustn't check every block every tick; they should react to events (a wheel placed, a dam built) or check rarely, as the [MBD2 performance rules](/apis/mbd2-machines.md) ask of machines.
3. **One shared backbone:** the machine spirits react to Create's kinetics (wheels, mills, contraptions), so they teach nothing new about power.
4. **A living economy:** the merchant's models and the goblin merchants give the market a face.
5. **Every recipe discoverable:** unaffected, as long as creature drops used in recipes are shown in EMI like any other mob drop.

## Rough cost

Every pick is custom work,[^d0011] and the author's art (model and texture) is probably the largest part of each (an estimate). S: a config or a short script; M: a model, a texture and a script; L: several of those, or a new mechanic.

| Kind | Route | Cost |
| --- | --- | --- |
| NPC (the merchant, nobles, helpers who talk) | Easy NPC presets, with skins in `config/easy_npc/skin/`[^merchant] | S each, plus a skin |
| Ambient or neutral creature | A custom entity with borrowed vanilla or modded goals[^custom] | M |
| Hostile mob with a mechanic (the kappa's bow, the nuggle's stalled wheel) | The same route, plus script goals | M to L |
| Boss | The same route; a pack-owned Java mod on GeckoLib only where borrowing falls short[^custom] | L |
| Spirit of place | KubeJS block and entity events, often with no creature at all | S to M |
| Event (a procession, a night visit) | KubeJS on a schedule or condition, with existing or new mobs | M |

## Questions for the author

1. **Which traditions?** Europe only, or the beyond-Europe entries too? **Answered (the author, 2026-12-16):** any tradition, living religions and Indigenous ones included.
2. **Folklore names or the pack's own?** **Answered for creatures (the author, 2026-12-16):** the recognizable folklore names.
3. **Which creatures react to cold iron, and how?** The materials draft already makes human-world iron and steel cold iron, with bog iron the fae tolerate;[^materials] redcaps could flee steel, brownies refuse a house with it, and nobles take it as an insult.
4. **How hard should the machine spirits bite?** Flavour (a sound, a sight), a small cost (a stalled wheel until appeased) or a real threat? The vision's anti-goal is GregTech-style gating, where even survival gear takes grind and infrastructure,[^vision] so a light touch is the default.
5. **Which roles first?** Recommended: the merchant's model and one machine spirit (the Kilmoulis or the nuggle), since both touch systems already being designed.
6. **The war's enemy:** the Fomorians, the Unseelie host, or something else?
7. **The verdict:** adopted, parked or rejected.

## Left out on purpose

- **Modern versions under copyright** (Disney's Tinker Bell, Harry Potter's Dobby, twentieth-century fantasy novels): motifs only, never by name.
- **Witches, giants, dragons and the dead,** except where a tradition ties them to the fae (the Ankou, the Sluagh, Black Annis).

## Open questions

- No entry was checked against a source; a research pass with the references below could check them before any is named in game.
- Which roles the Twilight Forest and Mowzie's mobs already fill well enough once B-022 sets their spawns.
- Whether a spirit of place can watch Create's kinetics (a wheel's speed, a mill running) from KubeJS without a check every tick.

## References to check against

- Katharine Briggs, *An Encyclopedia of Fairies* (1976; in the UK, *A Dictionary of Fairies*): the main reference for Britain and Ireland.
- Thomas Keightley, *The Fairy Mythology* (1828, revised 1850): Europe-wide.
- Robert Kirk, *The Secret Commonwealth* (1691): Scottish belief at first hand.
- Robert Hunt, *Popular Romances of the West of England* (1865): Cornwall.
- Wirt Sikes, *British Goblins* (1880): Wales.
- W. B. Yeats, *Fairy and Folk Tales of the Irish Peasantry* (1888): Ireland.
- Anatole Le Braz, *La Légende de la mort* (1893): Brittany.
- John Gregorson Campbell, *Superstitions of the Highlands and Islands of Scotland* (1900).
- Jacob Grimm, *Teutonic Mythology* (1835; English translation 1880 to 1888): the German lands and Scandinavia.
- W. R. S. Ralston, *The Songs of the Russian People* (1872): Slavic spirits.
- Toriyama Sekien, *Gazu Hyakki Yagyō* (1776): Japanese yōkai.
- Henry H. Tryon, *Fearsome Critters* (1939): the North American lumber camps' tall tales.
- Carol Rose, *Spirits, Fairies, Leprechauns, and Goblins: An Encyclopedia* (1996): a worldwide index.

[^vision]: [The vision](/design/vision.md): the story, the four stages and the pillars; the Nether as the Unseelie lands and the End as the Veil's edge are an idea the author is open to.
[^d0011]: [0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md): the Twilight Forest's redcap, kobold, troll, wraith, mist wolf and others, and Mowzie's lantern, kept for their fae fit; true folklore fae don't exist as mods for 1.21.1 NeoForge.
[^plotline]: [The branching plotline](/proposals/branching-plotline.md), "The cast": the Merchant, the Rootwarden, the Pale Huntsman, the Glasswright, the Ember Countess, the Dowager Apothecary, the Queen and the King; the war's enemy is left open.
[^merchant]: [The merchant](/systems/merchant.md): a protected villager, Easy NPC (skins in `config/easy_npc/skin/`) or a custom entity.
[^custom]: [Custom mobs with real mechanics](/proposals/custom-mobs.md): EntityJS borrowing goals, movement and projectiles from installed mods, with a Java mod on GeckoLib only for what borrowing misses.
[^materials]: [Materials](/systems/materials.md), "The proposed spine": the realm's soft bog iron, which the fae tolerate, and human-world iron and steel as cold iron.
