# Fae and fantasy mob survey for 1.21.1 NeoForge (2026-10-29)

Researcher report extending [2026-10-28-fae-mobs-rowan.md](2026-10-28-fae-mobs-rowan.md) (Feywild and the weaker fae candidates there are not repeated). The Twilight Forest is covered elsewhere. Read-only: jars were downloaded into the session scratchpad (not the pack) to read entity IDs and spawn data; nothing was installed. Sinytra Connector 2.0.0-beta.17 IS in `reference/modlist.csv`, so Fabric-only mods are possible with a note. Already installed and skipped: Creeper Overhaul, Critters and Companions, Variants&Ventures (same author as Friends&Foes, so Resourceful Lib is present), Rotten Creatures, Enderman Overhaul, Fairy Lights, Modest Magic, GeckoLib 4, InControl, WITS.

Entity IDs below come from each jar's `en_us.json` entity keys; "(jar)" means read from the downloaded 1.21.1 NeoForge jar. Dates are Modrinth publish dates. Art style is judged from descriptions and model files only; gallery images were not viewed.

## A. Fae and folklore creatures

### Mythocraft (`mythocraft`) - strongest new find
- NeoForge 1.3 for 1.21.1 (2026-04-03); GPL-3.0-only; requires LMCC (`lmcc`, a library by the same author).
- Mobs (jar): `mythocraft:satyr` (friendly, wooded biomes), `mythocraft:pegasus`, `mythocraft:minotaur`, `mythocraft:cyclops`, `mythocraft:blacksmith_cyclops`, `mythocraft:nemean_lion`.
- Fae fit: **strong for satyr and pegasus** (classical myth, matches "classical second"). Cyclops, minotaur and lion are hostile classical monsters, optional.
- Spawns: NeoForge `add_spawns` biome modifiers (jar): satyr in `#minecraft:is_forest`, weight 20, group 1-2; pegasus via tag `#mythocraft:spawns_pegasus`, group 2-4. Lion and cyclops come with a Greek Temple structure. Fully datapack/In Control overridable.
- Clutter: Greek Temple structure, Nemean Coat, Helm of Hades, Ambrosia, a few drops. Small. Art style not confirmed.

### Kobolds (`kobolds`)
- NeoForge 4.0.2 (2026-10-19); MIT (GitHub master, pushed 2026-10-15); no dependencies; 654k downloads.
- Mobs (jar): `kobolds:kobold` (friendly, tradeable, likes amethyst shards, enchanter with a Prospector enchantment), `kobolds:kobold_zombie`.
- Fae fit: **strong** (kobold = mine/hearth spirit in Germanic folklore; the "tiny lizard people" take is a fantasy twist but reads as fae-adjacent underground folk).
- Spawns: kobolds appear in **Kobold Den structures** (biome tag `kobolds:has_structure/kobold_den` = `#minecraft:is_forest`, `#minecraft:is_taiga`); zombolds via biome modifier `spawns_zombold`, tag `has_zombolds` = plains. Free-roaming kobold spawns are not in the biome modifiers, so In Control would be needed to add them.
- Clutter: dens, one enchantment, trades. Small. Art style unconfirmed.

### Gnomes! (`gnomes-mod`)
- NeoForge 1.1.0 (2026-02-22); All Rights Reserved; no dependencies.
- Mob (jar): `gnomes:gnome`. Rare, drops random loot plus a spawn egg, dyeable hat, sometimes rides foxes or disguises as other mobs.
- Fae fit: **some** (gnome = folklore earth spirit; the comedic "cheeky little freaks" tone and loot-pinata gimmick are off-tone; probably wants a loot override).
- Spawns: five biome modifiers (overworld, nether, end, Incendium and Terralith hooks), jar-confirmed. Controllable via In Control.
- Clutter: minimal. Supplementaries jar capture supported.

### Gnyfty Gnomes (`gnyfty-gnomes`)
- NeoForge 1.0.0 (2026-07-25); All Rights Reserved; needs GeckoLib (installed) and SmartBrainLib (not in modlist).
- Mobs (jar): `gnyftygnomes:healing_gnome`, `archer_gnome`, `warrior_gnome`. Placed as blocks in villages, right-click to wake into a tamed helper, shift-right-click to return to a block.
- Fae fit: **some** (garden-gnome / brownie-like helpers). No biome modifiers in the jar; village structure placement.

### Tomtenissar - Mischievous Elves (`tomtenissar-mischievous-elves`)
- NeoForge 3.0.0 (2025-01-24, old); All Rights Reserved; needs SmartBrainLib.
- Mob (jar): `tomtemod:tomte`. Nordic house spirit that shears sheep, milks cows, guards the base and pranks if unhappy.
- Fae fit: **strong in concept** (a brownie/hob in all but name; Scandinavian rather than British). No biome modifiers in the jar, so the spawn route is unclear (likely structure or egg only). Stale since January 2025.

### Ice and Fire Community Edition (`iceandfire-ce`)
- NeoForge 2.1-beta.1 (2026-07-18); LGPL-3.0-or-later (Modrinth); needs GeckoLib, Uranus, Jupiter (library mods, last two not installed).
- Pixies are real: GitHub `IAFEnvoy/IceAndFire-CE` has `PixieEntity`, `PixieVillageStructure`, pixie houses, jars and dust. The structure generates with chance `worldGen.generatePixieVillageChance` in `iaf-common.json`; pixies live in the village houses. The repo's default branch appears to target a newer Minecraft than 1.21.1, so the exact 1.21.1 entity ID (probably `iceandfire:pixie`) is unconfirmed; the jar was not downloaded.
- Other relevant creatures (from repo class names): hippogryph, hippocampus, siren, troll (forest troll), cyclops, gorgon, amphithere, cockatrice, stymphalian bird, ghost, death worm, dread undead.
- Fae fit: **some**. Pixie villages and forest trolls are on theme; the mod's identity is dragons, which the brief says to avoid. Large clutter (dragons, forges, armor sets, many structures, library dependencies). High-detail 3D art, clashes with vanilla style. Only worth it if the author wants hippogryphs/sirens and accepts dragons (disable via config/In Control).

### Wisp & Willow (`wisp-willow`)
- NeoForge 2.0.0 (2026-10-07); CC-BY-4.0; needs GeckoLib, Patchouli (both installed).
- Mobs (jar): `wispwillow:wisp_familiar`, `glimmerfawn` (pale deer, "the one creature in the Spirit Realm with any weight"), `wispfly`, `fen_heron`, `willow_hound`, plus axolotl/bat/frog/raven familiars.
- Fae fit: **strong for theme** (wisps, spirit deer, fen creatures, willow tree). But it is a full magic mod: elemental sigils, ritual crafting at a Willow Altar, astral ore, chalk, grimoire. Heavy clutter, and overlaps the pack's own magic/Patchouli plans. Biome modifiers in the jar are only ore, fen traces and reeds, so wild creature spawning is unconfirmed (the glimmerfawn entry mentions a "Spirit Realm", suggesting a dimension or ritual space). 3D GeckoLib models, high-detail.

### Goblin's Tyranny (`goblins-tyranny`)
- NeoForge 1.2.4 (2026-10-18); All Rights Reserved (page says modpack use allowed); needs GeckoLib.
- Mobs (jar): `goblins_tyranny:gobs` (Mini Gob), `drunk_gobs`, `goblin_hunter`, `goblin_huntsman`, `shaman_goblin`, `knight_goblin`, `blacksmith_goblin`, `bartender_goblin`, `bard`, `wanderer_goblin` (peaceful trader), `cave_goblin`, `champion_goblin`, `leader_goblin`, `engineer_goblin`, `engineeress_goblin`, plus `glitteron`, `chubby_glitteron`, `grobot`, `droblin`, `merchant`, `decoy_entity`.
- Fae fit: **some** (goblins are fae-kin, but this is RPG goblin villages with robots and engineers and a Create/ISS compat; mostly hostile). Spawns: biome modifiers for cave goblin and wanderer goblin only; the rest come from structures (random-generated goblin villages are the draw). Clutter: villages, coins, decoys, mounts, pets. Large.
- Orc Invasion (orcs/goblins, All Rights Reserved) is off-tone.

### Longwings (`longwings`)
- NeoForge 0.9.5 (2026-05-02); All Rights Reserved; no dependencies.
- Mobs (jar): `longwings:butterfly`, `longwings:moth` (about 70 variants in total); biome-modifier spawns `butterfly_spawns`, `moth_spawns` (controllable); catch/keep with cages and butterfly-keeping blocks.
- Fae fit: **some**: ambient moths/butterflies are the closest thing to fae-realm atmosphere, and they stand in for the Whisperwoods moths that do not exist for 1.21.1. Clutter: cages, keeping blocks, items. Realistic-pixel art.

### Others checked in section A
- **Born in Chaos** (`borninchaos`; NeoForge 1.7.6, 2026-06-17; All Rights Reserved; GeckoLib): dark-horror aggressive mobs. Fae fit: none.
- **Enchanted: Witchcraft** (`enchanted-witchcraft`; NeoForge 4.2.7, 2026-05-07; All Rights Reserved; needs StateObserver, Modopedia, GeckoLib): "inspired by paganism and celtic folklore". Mobs (jar): `enchanted:mandrake`, `familiar_cat`, `broomstick`. Strong theme match but a very large magic mod (herbology, circle magic, rites) with only three mobs. As a mob source: none; as a theme match: strong. Noted for the author, not recommended as a mob mod.
- **Friends&Foes** (`friends-and-foes-forge`; NeoForge 5.0.4, 2026-10-26; CC-BY-NC-ND-4.0; Resourceful Lib, installed): mobs (jar) `friendsandfoes:glare`, `moobloom`, `copper_golem`, `tuff_golem`, `crab`, `penguin`, `rascal`, `wildfire`, `mauler`, `iceologer`, `illusioner`, `barnacle`. One `friendsandfoes` biome modifier plus an in-mod config; vanilla-style art, small clutter. Fae fit: **some** for `glare` (glow-lichen dweller) and `moobloom` (flower cow); wildfire/iceologer/illusioner are hostile and off-tone. Variants&Ventures is already installed from the same author.
- **Ribbits** (`ribbits`; NeoForge 4.1.6, 2025-12-19; LGPL-3.0-only; GeckoLib and YUNG's API installed): `ribbits:ribbit` swamp frog villagers who play music, trade and cast buffs. No biome modifiers (swamp village structure). Fae fit: **some** (bog frog folk, whimsical). Clutter: swamp village, maracas, plants.
- **Grimoire of Gaia** (`grimoire-of-gaia`; 6.0.0-alpha.9, 2025-04-27; All Rights Reserved): monster-girl mobs, alpha, art does not fit. Fae fit: none for tone. Mob IDs not read.
- **The Aether** (`aether`; NeoForge 1.21.1-1.5.10, 2025-09-28; custom licence; needs owo-lib): mobs (jar) `aether:aerbunny`, `moa`, `phyg`, `flying_cow`, `sheepuff`, `zephyr`, `aerwhale`, `cockatrice`, `valkyrie`, `sentry`, `mimic`, `aechor_plant`, `blue_swet`. No biome modifiers in the jar, so spawns are hardcoded in the Aether dimension's biomes; In Control could add them to the Overworld, but the mod ships a full dimension, three dungeons and a gear tier. Fae fit: **some** (sheepuff, aerbunny, moa); high clutter. **Deep Aether** (`deep-aether`; LGPL-3.0-only; 1.1.5.1, 2026-03-29; needs Aether, TerraBlender): `quail`, `aerglow_fish`, `windfly`, `venomite`.
- **Myths & Legends** (`myths-and-legends`; seen last report): jar IDs include `mythsandlegends:lampad`, `draugr`, `jiangshi`, `gargoyle`, `imp`, `amarok`, `karakondjul`, `omecuaime`, `eidolon`; 12 per-mob biome modifiers. Dark and global. Lampad (nymph of the underworld) is the only fae-adjacent one.
- **Fertile Grounds, Fairy Tales, Dairatz, Domix's Creatures**: assessed last report. Dairatz now lists Forge/NeoForge categories in its Modrinth entry (modified 2026-07-18), but its 1.21.1 NeoForge build was not checked.
- **Ars Nouveau** (`ars-nouveau`; 5.13.3, 2026-10-03; All Rights Reserved): creatures include Starbuncle, Whirlisprig (flora sprite), Wixie, Drygmy, Wilden. IDs not read (not downloaded). Fae fit: **some**, but it is a full spellcasting/progression mod.

### Excluded or dead for this target
- **Whisperwoods**: latest builds are 1.20.1 only (Fabric 2024-12-26, Forge 2024-12-07); no 1.21.1 build. Moths, Hidebehind, Hirschgeist and wisps are therefore unavailable. Longwings and Wisp & Willow partly substitute.
- **Goblin Traders** (MrCrayfish): his dashboard lists 1.21.1 builds for Fabric and Forge only; NeoForge builds start at 1.21.4. Modrinth's Fabric listing is 1.19 only.
- **Whispering Spirits** (`whispering-spirits`; NeoForge 1.4.0, 2026-03-08): glowing eyes in the dark, harmless, abandoned, horror-themed. Atmosphere only.
- **Mythical Critters**: still one mob (`mythicalcritters:shroom`); already excluded last report.
- **Nordic Adventure** (buildings), **Cryptozoologist** (cryptids/dinosaurs), **Mobs of Mythology** (kobolds/drakes, no fae): not fae.
- **Tamable Fairy** (Touhou Little Maid addon), **Fairytale Origins** (Origins addon), **IFR25KU**, **Fairy Tale Elements**: not creature mods for this pack.
- Searched with no usable 1.21.1 NeoForge result: dryad, nymph, banshee, selkie, kelpie, brownie, leprechaun, centaur, hobgoblin, standalone pixie.

## B. General fantasy creatures that fit a fae realm

### Mowzie's Mobs (`mowzies-mobs`)
- NeoForge 1.8.2 (2026-03-15); custom Mowzie's licence; needs GeckoLib only.
- Mobs (jar): `mowziesmobs:foliaath` (and `baby_foliaath`), `lantern` (glowing floating light-fungus), `grottol` (small cave rock creature), `umvuthana` / `umvuthana_raptor` / `umvuthana_crane` / `umvuthi` (tribal masked humanoids), `naga`, `frostmaw`, `ferrous_wroughtnaut`, `sculptor`, `bluff`, `elokosa_howler`.
- Fae fit: **some**. Lantern and Grottol are the best cave-fae fits (will-o-wisp-adjacent light; mine-spirit adjacent); Foliaath is a fine bog/jungle plant monster. The Umvuthana are African-inspired and clash with a British-Celtic setting. Naga, Frostmaw, Wroughtnaut and Sculptor are bosses with ability-weapon drops.
- Spawns: one custom biome modifier `mowziesmobs:mowzie_mob_spawns` (jar) driven by the mod's own config; In Control layers on top. Clutter: boss structures, ability weapons/armor. Art: high-detail GeckoLib, consistent; fits Create's chunkier look better than vanilla pixel.

### Deer Mod (`deermod`)
- NeoForge 0.6.1+1.21.1 (2025-12-19); GPL-3.0-or-later; no dependencies. Deer, deer banner pattern, deer crackers. Fae fit: **some** (stag/hart imagery); plain animal. Spawn mechanism not read.
- TheNorthWild: Hunt (`thenorthwild-hunt`; 2026-05-04; All Rights Reserved): deer, moose, owls, wolves, bears, squirrels. Realistic fauna, not fae.

### Others
- Friends&Foes `glare`/`moobloom` and Longwings moths (section A) are the lightest B-type additions.
- Faunus (Fabric only, American animals) and Animal Garden Narwhal/Owl (real animals; narwhal billed as "unicorns of the sea") are marginal.

## Ranking and recommendation

1. **Mythocraft**: satyr (forest, weight 20) and pegasus are the only satyr and winged-mount mobs found for NeoForge; small footprint, data-driven spawns. Take satyr and pegasus; keep minotaur/cyclops/lion off via In Control, or leave the temple as a rare structure.
2. **Kobolds**: den folk with trading and an enchanter; no dependencies, MIT, tiny clutter. Add free-roam spawns via In Control if wanted outside dens.
3. **Mowzie's Mobs**: take Lantern, Grottol, Foliaath; suppress Umvuthana and bosses via its config or In Control. Best will-o-wisp stand-in available.
4. **Longwings**: ambient butterflies and moths for fae-realm life; replaces the unavailable Whisperwoods moths.
5. **Friends&Foes**: `glare` and `moobloom` only; vanilla-style; same author and Resourceful Lib as the installed Variants&Ventures.
6. **Tomtenissar** (brownie/hob) or **Gnyfty Gnomes**: house-spirit helpers; both need SmartBrainLib, and Tomtenissar is stale; verify spawning before committing.
7. **Gnomes!**: small, but the joke tone needs tuning; low priority.
8. **Ice and Fire CE** (pixies, hippogryphs, sirens, forest trolls) is heavy and dragon-centric; only if dragons are accepted. **Wisp & Willow** has the right wisps and spirit deer but is a full magic system; only if the author wants that route.

Where fae meets general fantasy: Mowzie's Lantern/Grottol/Foliaath (cave and bog spirits), Friends&Foes `glare`, Mythocraft's satyr and pegasus (classical), and Longwings moths. Dragons, Aether fauna, Umvuthana and the dark-fantasy bestiaries are better skipped.

## Sources
- Last report: reference/research/2026-10-28-fae-mobs-rowan.md
- Modrinth pages and API (project and version endpoints): https://modrinth.com/mod/mythocraft, https://modrinth.com/mod/kobolds, https://modrinth.com/mod/gnomes-mod, https://modrinth.com/mod/gnyfty-gnomes, https://modrinth.com/mod/tomtenissar-mischievous-elves, https://modrinth.com/mod/iceandfire-ce, https://modrinth.com/mod/wisp-willow, https://modrinth.com/mod/goblins-tyranny, https://modrinth.com/mod/longwings, https://modrinth.com/mod/borninchaos, https://modrinth.com/mod/enchanted-witchcraft, https://modrinth.com/mod/friends-and-foes-forge, https://modrinth.com/mod/ribbits, https://modrinth.com/mod/grimoire-of-gaia, https://modrinth.com/mod/aether, https://modrinth.com/mod/deep-aether, https://modrinth.com/mod/mowzies-mobs, https://modrinth.com/mod/deermod, https://modrinth.com/mod/thenorthwild-hunt, https://modrinth.com/mod/whisperwoods, https://modrinth.com/mod/whispering-spirits, https://modrinth.com/mod/myths-and-legends, https://modrinth.com/mod/faunus
- Ice and Fire CE source: https://github.com/IAFEnvoy/IceAndFire-CE; docs: https://iaf-docs.pages.dev/docs/mod/ice-and-fire-ce
- Goblin Traders versions: https://dashboard.mrcrayfish.com/mods/goblintraders
- Kobolds source: https://github.com/Jusey1/kobolds; Friends&Foes: https://github.com/Faboslav/friends-and-foes; Mythocraft: https://github.com/Larsens-Mods/mythocraft
- Entity IDs and biome modifiers read from the downloaded jars (scratchpad copies only): Mowzie's 1.8.2, Kobolds 4.0.2, Mythocraft 1.3, Gnomes 1.1.0, Friends&Foes 5.0.4, Ribbits 4.1.6, Goblin's Tyranny 1.2.4, Wisp & Willow 2.0.0, Longwings 0.9.5, Tomtenissar 3.0.0, Aether 1.5.10, Deep Aether 1.1.5.1, Myths & Legends 1.1.0, Gnyfty Gnomes 1.0.0, Enchanted 4.2.7.

## Unconfirmed
- Ice and Fire CE: the 1.21.1 pixie entity ID, default village chance, and whether free pixie spawns exist; jar not downloaded. GitHub master appears to target a later Minecraft.
- Ars Nouveau creature IDs and spawn rules (not read).
- Born in Chaos (jar download failed on a bracketed filename), Grimoire of Gaia, Orc Invasion, Deer Mod, Cryptozoologist: mob IDs and spawn mechanics not read.
- Wisp & Willow: how wisps, glimmerfawn and willow hounds spawn in the wild (no creature biome modifiers found; "Spirit Realm" may be a dimension).
- Tomtenissar and Gnyfty Gnomes: how tomtes and gnomes first appear (no biome modifiers; likely structures or eggs).
- Kobolds: whether kobolds roam outside dens.
- Mowzie's Mobs: config file name and per-mob spawn keys.
- SmartBrainLib, LMCC, Uranus, Jupiter, owo-lib, Modopedia, StateObserver: dependency names taken from Modrinth; only GeckoLib, Patchouli, Resourceful Lib and YUNG's API were confirmed installed. SmartBrainLib was not seen in the modlist.
- Licences are Modrinth metadata; Friends&Foes GitHub says NOASSERTION; the Ribbits repo default branch is 1.20.1.
- Art styles are from text and model formats; gallery images were not viewed.
- Compatibility with the pack's other mods (Variants&Ventures, Rotten Creatures, WITS) was not tested.