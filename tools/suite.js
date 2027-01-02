#!/usr/bin/env node
// Builds, checks, installs and removes the Faetouched systems suite's mods (B-094, knowledge/gameplay/
// suite-roadmap/index.md; how to use it: suite/README.md). Their source is suite/, one Gradle build with one
// subproject per mod (the spike's throwaway project, suite/spike/, was retired by B-201). Modelled on tools/fixes.js.
//
//   node tools/suite.js build [--java <path>]    build suite/<mod>/build/libs/<mod>-<version>.jar for every mod
//   node tools/suite.js check [--java <path>]    build, then enforce the build's rules on the jars (below)
//   node tools/suite.js check --no-build         the rules on the jars already built (GitHub's build job, after
//                                                gradlew build -PsourceTree=<suite.js stamp>). Refuses if a jar is
//                                                missing or its stamp is not suite/'s current one. Needs no JDK
//   node tools/suite.js gradle <arguments>       any other Gradle run of suite/, such as :stint:test --tests '*Clock*'
//                                                Every Gradle run of this tool takes one of the machine's build slots
//                                                (tools/headless-slots.js) and waits for it; gradlew by hand does not.
//                                                A run task (:trellis:runRing) starts a game client: it goes to a desktop
//                                                that nobody sees, or with --visible it stays (tools/hidden-desktop.js).
//                                                build and check read the source, the stamp and their own rules only once
//                                                they hold it, and refuse if any of them changed before they were done
//   node tools/suite.js mutants [--java <path>]  prove the rules bite: build a copy of suite/ with one deliberate
//                                                breach per rule (MUTANTS below) and require check to name each
//   node tools/suite.js server [--bare] [--wait <min>] [--java <path>]
//                                                load the built jars on the headless dedicated server
//                                                (tools/headless-test.js): --bare with nothing but NeoForge, the
//                                                suite's jars and an outside mod a jar's entry allows
//                                                (requiresOutside); without it, beside the pack's mods (test tier).
//                                                Requires each mod's "<Name> <version> loaded" line in the log.
//                                                --bare runs every jar, then Heddle alone (B-114), then each mod
//                                                with what it requires and nothing else (B-124, B-144).
//                                                --wait: how long each server waits for a slot and for the
//                                                game to be closed (headless-test.js)
//   node tools/suite.js world-faults [--mod <id>] [--only <name prefix>[,<another>]] [--part <n>/<of>] [--bare [--rows]]
//                                                prove each world fault (rule 8, tools/suite-world.js) is caught
//                                                by its own row, each in a copy: a console row on a bare server, a
//                                                test-world row on the pack's server with the copy's suite jars.
//                                                --rows: only the clean rows that the faults use, no fault
//   node tools/suite.js staves [--data <folder>] [--count <n>] [--damage <n>] [--cast <n>] [--charges <n>] [--held <n>] [--effects <n>] [--spent <n>]
//                                                Cantrip's random-loadout test over a data folder (B-208): random
//                                                staves of its parts, each fought for ten seconds, and a list, worst
//                                                first, of those past a limit: damage in ten seconds, damage of one
//                                                cast, charges, percent of the time held, free actions of
//                                                one cast, damage of one that kills its caster's own minions (STAVES). Nothing fails. The
//                                                folder defaults to the pack's, minecraft/kubejs/data
//   node tools/suite.js install                  copy the jars into the MAIN folder's minecraft/mods/ (older ones
//                                                to the Recycle Bin), then run tools/modlist.ps1 and mod-meta.ps1
//   node tools/suite.js remove                   recycle the suite's jars from the main folder's mods, then the same
//   node tools/suite.js status                   what is built (and its stamp) and what is installed
//   node tools/suite.js stamp                    print the source stamp of suite/ as it is now
//
// The rules check enforces, on the built jars (classes are read through their constant pools, so a reference in
// a string, a descriptor or a class constant cannot hide; resources are read as text, and a jar under META-INF/<mod>/ is
// opened and held to rules 2 and 3):
//   1. A public surface: each mod's classes all live under dev/acemagex/<mod>/, its api package
//      (dev/acemagex/<mod>/api/package-info.class) exists, and its api names none of its own internal classes.
//   2. No suite mod names another, except through the api package of a suite library it requires (SUITE_LIBRARIES:
//      Heddle, which every mod requires but one marked standalone (B-214); Stint, which a system mod may require where its SUITE_MODS entry says so,
//      B-144, and Heddle, Qualia and Knack never; Helve, the same way, and Heddle, Qualia, Knack and Stint never), or of a suite mod its entry lists as optional (SUITE_OPTIONAL:
//      Qualia, Instinct), and that one only from classes under dev/acemagex/<mod>/compat/<that mod>/: any dev/acemagex/<other>/
//      (slashes or dots) elsewhere fails, and so does naming one that mods.toml does not declare. In mods.toml a mod declares only neoforge, minecraft, the libraries its entry
//      requires (as required), its listed optional mods, and an outside mod its entry allows by the author's name
//      (requiresOutside, B-144). Its versionRange on each suite mod it declares is one this tool reads, with a lower
//      bound, that the workspace's version of that mod satisfies (B-144). The table itself is checked (tableProblems), and the
//      three places a mod is written agree (layoutProblems: its folder, settings.gradle's include, SUITE_MODS).
//   3. The pack's namespace stays out: no entry name with a "faetouched" path segment, no "faetouched:" and no
//      "faetouched_fixes" in any class or resource.
//   4. Server safety and only declared dependencies: common code (outside any package segment named "client")
//      names no client-only class (nor another suite mod's api.client package, B-144, nor an outside mod's packages
//      its allowance marks client-only), and every class a mod names comes from the JDK's java.*, Minecraft, NeoForge,
//      the libraries they ship (ALLOWED_PREFIXES) or a dependency the mod declares. LWJGL is on the player's side only,
//      so it is not in that list: its calls to the system (org/lwjgl/system/) are open to the classes an entry's
//      `lwjgl` names, and to no other. JNA's (com/sun/jna/) go the same way, by `jna`. A class naming an optional
//      mod's classes sits under dev/acemagex/<mod>/compat/<that mod>/, and no class outside a compat package names
//      one inside it, so nothing that names an optional mod is loaded without it. Mixins, the one kind of invasive
//      code (Qualia 0.6.0, B-102: the author asked for it "fenced in one client-only package"), are held to the client
//      side: a class naming Mixin's or MixinExtras' annotations sits in a "client" package, and a mixin config
//      (every config mods.toml's [[mixins]] or the manifest's MixinConfigs names, which must be in the jar, and any
//      *.mixins.json) lists classes only under "client", each in a "client" package. A config's plugin is created
//      on both sides by Mixin, so it may sit in common code; it names only org/spongepowered/asm/mixin/extensibility/
//      and ASM, which this rule allows there. The direct proof is `server --bare` and `server`. The one exception is a mod
//      whose entry says `patches`: it may patch that one mod on both sides, from its patch package (Cotter,
//      tools/suite-patches.js holds it to its own rules).
//   5. Mixin targets exist (B-114, tools/mixin-targets.js): each mixin's @Mixin class, method selectors and @At
//      targets, read from the class file's annotations, name members NeoForge's patched game classes have (the merged
//      jar in suite/heddle/build/moddev/artifacts), or, for an @At target, NeoForge's event bus. The mixins fail
//      silent in game, so this is the only automated check that a target has not drifted. A mod's patches of another
//      mod are held against that mod's own jar.
//   6. Every translation key a mod's classes name in full is in its assets/<mod>/lang/en_us.json, when it has one
//      (B-114). Keys built from a prefix at run time are kept in the file by hand.
//   7. The schemas and typings travel in the jar (B-161): META-INF/<mod>/schemas/ and typings/<mod>.d.ts hold exactly
//      suite/<mod>/schemas/**/*.schema.json and typings/<mod>.d.ts, byte for byte, and nothing else (shippedProblems).
//   8. What the world acts on is marked, watched and broken (B-169, tools/suite-world.js; read from the source):
//      each key a mod's schemas/kinds.json marks (a field, or a path to a nested setting, B-179) and each behaviour
//      its testing/behaviours.json names (no data key behind it, B-179) has a server row that watches it and a fault
//      that breaks it.
//   Plus the metadata (mod ID, version, name, licence, no unexpanded ${...}) and the source stamp.
//
// The source stamp: the git tree hash of suite/ without suite/spike/, as git would track it (ignored build output
// left out), through a temporary index; equal to sourceTree(<commit>) once committed unchanged. The jars' manifests
// carry it as Suite-Source-Tree; tools/testpack.js ships them only when it equals the release commit's.
//
// install and remove refuse while the game's process runs (tools/game-guard.js's check: Java processes by command line,
// never the log's age) or when the processes can't be listed. They work from a task folder too: the jars go to the
// main folder, where the game runs; the regenerated reference/modlist.csv and reference/mod-meta.json are then moved
// into the task folder (to be committed on its branch) and the main folder's copies put back as committed, so
// main's reference/ changes only when the branch is merged.
//
// Exit 0: done. 1: a check failed. 2: could not run.
'use strict';
const fs = require('fs');
const os = require('os');
const { tempDir, tempRoot } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const jar = require('./jar.js');
const mixinTargets = require('./mixin-targets.js');
const suitePatches = require('./suite-patches.js');
const { findJdk, parseManifest } = require('./fixes.js');
const { mainFolder, refuseIfGameRunning } = require('./game-guard.js');
const { withBuildSlot } = require('./headless-slots.js');
const { inSlot, rulesWatch, movedReason } = require('./build-in-slot.js');
const hidden = require('./hidden-desktop.js');
const world = require('./suite-world.js');
const { GAVE_UP } = require('./headless-slots.js');

const ROOT = path.resolve(__dirname, '..');
const rulesChanged = rulesWatch();
const STAMP_KEY = 'Suite-Source-Tree';
const ROOT_PACKAGE = 'dev/acemagex';
// Every mod's licence (suite/gradle.properties) but for one whose entry says another. That one brings the whole text in its jar.
const LICENSE = 'MIT';
const LIBRARY = 'heddle';

// The mods in the build, in build order. To add one: node tools/suite-new.js <id> "<Name>" "<description>", which writes
// its folder, its line in suite/settings.gradle and its entry here (check's layout rule names any of the three left out). `name`
// is its display name (and the start of its "loaded" log line); `requires` the suite mods it requires, each one of
// SUITE_LIBRARIES below and Heddle always (B-144: a system mod may require Stint as well, by the author's allowance),
// except for a mod marked `standalone: true` (B-214), which requires none and is checked to name none;
// `requiresOutside` (B-144), an outside mod the mod may require, given by the author by name for that mod alone
// (Cantrip's LDLib2 and Photon), never a general loosening: `{ <mod id>: { prefixes: [...], clientPrefixes: [...] } }`, the class
// prefixes it brings (each a package path of three segments or more, ending in "/") and those of them that are
// client-only, which rule 4 then holds to client code (or, with `named: false`, the prefixes that nothing in the mod's
// jar may hold: it requires that mod and names nothing of it); its jar, found in the main folder's reference/modlist.csv as
// compileAgainst's are, joins every bare server round of the mod; `optional` the mods it may declare as optional
// dependencies, with the class prefixes each brings: mods from outside, and a suite mod of SUITE_OPTIONAL below, which
// brings its api package alone and which its build names with `compileOnly project(':<mod>')`, not in compileAgainst. Heddle's KubeJS plugin (B-096) names
// KubeJS and Rhino; Rhino comes with KubeJS, which requires it, so its classes are listed under KubeJS rather than
// declared as a second optional mod. Qualia names EMI (0.8.0) and no other recipe viewer. A mod's classes that name an optional
// mod's classes must sit under dev/acemagex/<mod>/compat/<optional mod>/, which nothing else names (rule 4).
// `lwjgl` names the single classes outside a client package that may use LWJGL's calls to the system (Snag's Cycles): the
// game brings LWJGL along on the player's side alone, so such a class is reached from the client and does without it.
// `jna` names the single classes that may call the system through JNA (Wicket's Rest). Minecraft ships it for the game and the server
// alike, but a call past Java can end the program, so no other class gets it unasked.
// `compileAgainst` lists the optional mods whose installed jars the build compiles against (passed to Gradle as
// -P<id>Jar=<path>, found by mod ID in the main folder's reference/modlist.csv).
const SUITE_MODS = [
  // Heddle 0.10.0 (B-141) adds two client hooks, each a class under compat/<mod>/client/ that Heddle's client loads by
  // name from META-INF/heddle/hooks.properties only when that mod is present (rule 4's hooks file, checked below):
  // Photon plays its effect files, GeckoLib draws props with bones. LDLib2, which Photon stands on, is compiled against
  // for the supertypes of Photon's classes, and since 0.28.0 named beside them (its registries and gradients), as Rhino is
  // beside KubeJS: it is there wherever Photon is.
  // Heddle 0.11.0 (B-152) adds a common hook for Curios, under compat/curios/ (no client segment), loaded on both sides
  // from META-INF/heddle/common-hooks.properties only when Curios is present (rule 4's common hooks file, checked below).
  // Heddle 0.36.0 adds a second for Multiblocked2, under compat/mbd2/: a recipe condition that asks a Heddle rule. LDLib2
  // finds the class itself by its @LDLRegister annotation; it stands under Multiblocked2, as under Photon. That class loads
  // on both sides, so the client-only packages of both libraries are marked (optionalClient).
  // Heddle 0.39.0 adds two client hooks for faces with a light and a material of their own: Sodium, with Fabric's renderer interface
  // that it carries and speaks, and Iris.
  { id: 'heddle', name: 'Heddle', requires: [], optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'], photon: ['com/lowdragmc/photon/', 'com/lowdragmc/lowdraglib2/'], geckolib: ['software/bernie/geckolib/'], curios: ['top/theillusivec4/curios/'], mbd2: ['com/lowdragmc/mbd2/', 'com/lowdragmc/lowdraglib2/'],
    sodium: ['net/caffeinemc/mods/sodium/client/', 'net/fabricmc/fabric/api/renderer/v1/'], iris: ['net/irisshaders/iris/'] }, compileAgainst: ['kubejs', 'rhino', 'photon', 'geckolib', 'ldlib2', 'curios', 'mbd2', 'sodium', 'iris'],
    optionalClient: ['net/caffeinemc/mods/sodium/client/', 'net/fabricmc/fabric/api/renderer/v1/', 'net/irisshaders/iris/', 'com/lowdragmc/mbd2/client/', 'com/lowdragmc/lowdraglib2/client/', 'com/lowdragmc/lowdraglib2/gui/ui/rendering/', 'com/lowdragmc/lowdraglib2/gui/ui/window/', 'com/lowdragmc/lowdraglib2/gui/hud/'] },
  // Qualia's KubeJS binding (B-097) names KubeJS and Rhino, the same way as Heddle's plugin; its Jade plugin (B-098)
  // names Jade's api, found by Jade through its @WailaPlugin annotation; its EMI plugin (B-108, Qualia 0.8.0) names
  // EMI's api, found by EMI through its @EmiEntrypoint annotation in the mods' scan data, under compat/emi/client/.
  { id: 'qualia', name: 'Qualia', requires: ['heddle'], optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'], jade: ['snownee/jade/'], emi: ['dev/emi/emi/'] }, compileAgainst: ['kubejs', 'rhino', 'jade', 'emi'] },
  // Knack (B-124, phase 2a segment 2): its KubeJS plugin (KnackEvents and the read-only Knack object) names KubeJS
  // and Rhino, as Heddle's and Qualia's do; no other optional mod.
  { id: 'knack', name: 'Knack', requires: ['heddle'], optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'] }, compileAgainst: ['kubejs', 'rhino'] },
  // Stint (B-142, phase 2b segment 3): a library other suite mods may require (SUITE_LIBRARIES, B-144); Stint itself
  // requires only Heddle. Its KubeJS plugin (StintEvents and the read-only Stint object) names KubeJS and
  // Rhino, as Knack's does; no other optional mod.
  { id: 'stint', name: 'Stint', requires: ['heddle'], optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'] }, compileAgainst: ['kubejs', 'rhino'] },
  // Cantrip (B-154, the rules engine; 0.2.0, B-208, the staff's rules; 0.3.0, B-210, the enemies'; 0.4.0, B-212, the first
  // playable staff; 0.5.0, B-220, the workstation; 0.8.0, its Jade plugin; 0.12.0, its EMI plugin): requires Heddle, and LDLib2 for its screens ("LDLib2 is fine as long as it's a
  // required dependency anyways", the author, 2026-12-11). Taffy is the layout library inside LDLib2's jar, which LDLib2's own
  // signatures name. gui/holder/ holds the menu beside the client's screens, so it is no client prefix: common code that named one
  // of those screens would be caught by the bare server alone.
  // Photon draws its spells since 0.17.0 ("The spell system, breaking initial intention, should use photon as a required
  // dependency.", the author, 2026-12-25). Heddle plays them, so Cantrip names nothing of Photon's, and so it stays MIT beside
  // Photon's licence (knowledge/technical/photon-effects.md).
  // Instinct, for the creatures its trees drive, is optional: Cantrip runs without it (0.11.0).
  // Helve since 0.19.0: the workshop's blocks are worked by hand.
  { id: 'cantrip', name: 'Cantrip', requires: ['heddle', 'helve'], optional: { jade: ['snownee/jade/'], emi: ['dev/emi/emi/'], instinct: ['dev/acemagex/instinct/api/'] }, compileAgainst: ['ldlib2', 'jade', 'emi'],
    requiresOutside: { ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/', 'dev/vfyjxf/taffy/'],
      clientPrefixes: ['com/lowdragmc/lowdraglib2/client/', 'com/lowdragmc/lowdraglib2/gui/ui/rendering/', 'com/lowdragmc/lowdraglib2/gui/ui/window/', 'com/lowdragmc/lowdraglib2/gui/hud/'] },
      photon: { prefixes: ['com/lowdragmc/photon/'], named: false } } },
  // Trellis (B-163): the gardening mod, the first that requires Stint, and the first that requires Helve; only its wiring names either (its own ArchitectureTest).
  { id: 'trellis', name: 'Trellis', requires: ['heddle', 'stint', 'helve'], optional: {}, compileAgainst: [] },
  // Lode (B-166, 0.1.0: the vein generator; B-173, 0.2.0: the dowsing rod): requires only Heddle; no optional mod and no outside mod.
  { id: 'lode', name: 'Lode', requires: ['heddle'], optional: {}, compileAgainst: [] },
  // Tendon (B-214): standalone, so it requires no suite mod; GeckoLib through a client hook, as Heddle's.
  { id: 'tendon', name: 'Tendon', standalone: true, requires: [], optional: { geckolib: ['software/bernie/geckolib/'] }, compileAgainst: ['geckolib'] },
  // Effluvia: the engine of the pack's gases. Qualia, for the qualities of its gases, is optional: it runs without it (2026-12-23).
  // KubeJS too: its plugin gives server scripts the object Effluvia.
  { id: 'effluvia', name: 'Effluvia', requires: ['heddle'], optional: { qualia: ['dev/acemagex/qualia/api/'], kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'], jade: ['snownee/jade/'], emi: ['dev/emi/emi/'] }, compileAgainst: ['kubejs', 'rhino', 'jade', 'emi'] },
  // Instinct (#45): what a creature does, from its state tree; requires only Heddle.
  { id: 'instinct', name: 'Instinct', requires: ['heddle'], optional: {}, compileAgainst: [] },
  // Hand and Hearth: blocks worked by hand; requires Helve, which its surfaces and vessels are worked through. Scripts make
  // blocks of it through KubeJS, and Jade and EMI show what its files say (HEA-7).
  { id: 'handandhearth', name: 'Hand and Hearth', requires: ['heddle', 'helve'], optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'], jade: ['snownee/jade/'], emi: ['dev/emi/emi/'] }, compileAgainst: ['kubejs', 'rhino', 'jade', 'emi'] },
  // Haft and Helm: tools and armour of parts that wear and are mended by hand. Seams are Stint's traces, and the fitting form is to be worked through Helve.
  { id: 'haftandhelm', name: 'Haft and Helm', requires: ['heddle', 'stint', 'helve'], optional: {}, compileAgainst: [] },
  // Helve: things in the world worked by hand; a library other suite mods may require (SUITE_LIBRARIES). Requires only Heddle.
  { id: 'helve', name: 'Helve', requires: ['heddle'], optional: {}, compileAgainst: [] },
  // Anneal (CR-13, 0.1.0: the forge hearth and the smith's anvil): requires Heddle and Stint; Qualia only through its data files.
  { id: 'anneal', name: 'Anneal', requires: ['heddle', 'stint'], optional: {}, compileAgainst: [] },
  // Pollard (CR-8 and CR-10, #52): requires Heddle and Stint, and Dynamic Trees, whose trees it fells.
  { id: 'pollard', name: 'Pollard', requires: ['heddle', 'stint'], optional: { jade: ['snownee/jade/'] }, compileAgainst: ['dynamictrees', 'jade'],
    requiresOutside: { dynamictrees: { prefixes: ['com/dtteam/dynamictrees/'],
      clientPrefixes: ['com/dtteam/dynamictrees/client/', 'com/dtteam/dynamictrees/model/', 'com/dtteam/dynamictrees/entity/render/'] } } },
  // Nock (CR-19a, 0.1.0: the tillering stick; 0.4.0, its EMI plugin under compat/emi/client/).
  { id: 'nock', name: 'Nock', requires: ['heddle', 'stint'], optional: { emi: ['dev/emi/emi/'] }, compileAgainst: ['emi'] },
  // Cotter (CC-1, 0.1.0: gas from open pipe ends; CC-3, 0.2.0: grades through machines; 0.3.0: placed blocks on contraptions): requires Heddle, and Create, which it stands
  // beside and, alone of all, may patch on the server too (patches: tools/suite-patches.js holds it to what that allows). catnip is the library
  // nested in Create's jar that Create's own signatures name. The client prefixes are the packages of both that hold nothing but
  // client code (read in 6.0.10's jar); the client classes that sit among common ones they can't name.
  { id: 'cotter', name: 'Cotter', requires: ['heddle'], optional: { qualia: ['dev/acemagex/qualia/api/'] }, compileAgainst: ['create'], patches: { mod: 'create' },
    requiresOutside: { create: { prefixes: ['com/simibubi/create/', 'net/createmod/catnip/'],
      clientPrefixes: [
        ...['foundation/render', 'foundation/item/render', 'foundation/model', 'foundation/blockEntity/renderer', 'foundation/gui/widget', 'foundation/ponder', 'infrastructure/ponder',
          'infrastructure/gui', 'content/schematics/client', 'content/contraptions/render', 'compat/jei'].map(p => `com/simibubi/create/${p}/`),
        ...['render', 'gui', 'client', 'impl/client', 'outliner', 'ghostblock', 'config/ui'].map(p => `net/createmod/catnip/${p}/`)] } } },
  // Snag: standalone, the hitch recorder. Client only, no mixins. Its Cycles
  // asks Windows through LWJGL how long a thread ran: Java's own figure comes in steps of 16 ms.
  { id: 'snag', name: 'Snag', standalone: true, requires: [], optional: {}, lwjgl: ['dev/acemagex/snag/look/Cycles'], compileAgainst: [] },
  // Gobo: the spell editor, Photon's own editor extended by us (knowledge/technical/photon-effects.md). It names Photon's classes and
  // extends them, so it alone is under Photon's licence and not MIT. Client only: all of both mods counts as client code here, and on a
  // server Gobo does nothing.
  { id: 'gobo', name: 'Gobo', requires: ['heddle'], optional: {}, compileAgainst: ['photon', 'ldlib2'], license: 'GPL-3.0-only',
    requiresOutside: { photon: { prefixes: ['com/lowdragmc/photon/'], clientPrefixes: ['com/lowdragmc/photon/'] },
      // taffy and yoga: the layout libraries nested in LDLib2's jar that LDLib2's own signatures name
      ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/', 'dev/vfyjxf/taffy/', 'org/appliedenergistics/yoga/'], clientPrefixes: ['com/lowdragmc/lowdraglib2/', 'dev/vfyjxf/taffy/', 'org/appliedenergistics/yoga/'] } } },
  // Dwindle: a player's body follows its size, and grows back only where there is room.
  // Dwindle 0.13.0 asks LambDynamicLights how strongly a creature shines, for the light in a tiny room: a client hook.
  { id: 'dwindle', name: 'Dwindle', requires: ['heddle'], optional: { qualia: ['dev/acemagex/qualia/api/'], lambdynlights: ['dev/lambdaurora/lambdynlights/'] }, compileAgainst: ['lambdynlights'], optionalClient: ['dev/lambdaurora/lambdynlights/'] },
  // Wicket: standalone, a castle beside the title menu, on a server of its own that the game starts. Its jar holds a second,
  // small one with that server's start class (suite/wicket/build.gradle).
  { id: 'wicket', name: 'Wicket', standalone: true, requires: [], optional: {}, jna: ['dev/acemagex/wicket/room/Rest'], compileAgainst: [] },
];
// The suite mods another may require (rule 2), each with the one package of its own a dependent may name: its api
// (api.client included, from client code only: rule 4). Heddle, which every suite mod requires but a standalone one; and Stint (B-144):
// "if it winds up being functionally necessary for future mods, I don't mind other dependencies being required" (the
// author, 2026-12-09), first used by the garden (knowledge/archive/apis/suite-stint-legacy.md, "The build's rule, changed").
// Helve by the same allowance: whoever's blocks have parts worked in the world needs it, first Hand and Hearth's surfaces and the garden's rings.
const SUITE_LIBRARIES = { heddle: `${ROOT_PACKAGE}/heddle/api/`, stint: `${ROOT_PACKAGE}/stint/api/`, helve: `${ROOT_PACKAGE}/helve/api/` };
// The suite mods another may list as optional (rule 2), each with the one package of its own that classes under the
// other's compat/<mod>/ may name. A mod that lists one runs without it. It goes one way: no two list each other. Qualia
// was first listed by Effluvia, Instinct by Cantrip (both 2026-12-23).
const SUITE_OPTIONAL = { qualia: `${ROOT_PACKAGE}/qualia/api/`, instinct: `${ROOT_PACKAGE}/instinct/api/` };
// Suite mod IDs that are planned but have no entry yet: none may appear among another's dependencies before it exists.
// The built mods' own IDs join from SUITE_MODS, so a new mod's line is the only place its ID is written.
const PLANNED_IDS = [];
const SUITE_IDS = [...new Set([...SUITE_MODS.map((m) => m.id), ...PLANNED_IDS])];
// Classes any suite mod may name: the JDK's java.*, Minecraft, NeoForge and what they put on every classpath.
const ALLOWED_PREFIXES = [
  'java/', 'javax/annotation/', 'net/minecraft/', 'com/mojang/', 'net/neoforged/', 'org/slf4j/', 'com/google/',
  'it/unimi/dsi/fastutil/', 'org/jetbrains/annotations/', 'org/joml/', 'io/netty/', 'org/apache/commons/lang3/',
  'org/apache/logging/log4j/', 'org/spongepowered/asm/', 'org/objectweb/asm/',
  // The JDK's own words on its garbage collector, threads and processor load (modules java.management and
  // jdk.management, in every full Java 21): Snag hears of Java's memory pauses through them.
  'javax/management/', 'com/sun/management/',
  // FML's own API returns it (IModInfo.getVersion()), so FML puts it on every classpath.
  'org/apache/maven/artifact/versioning/',
  // MixinExtras ships inside NeoForge (jar-in-jar in neoforge-21.1.265-universal.jar, version 0.5.5), so it is no new
  // dependency; rule 4 keeps it to client packages (MIXIN_CLASSES below).
  'com/llamalad7/mixinextras/',
];
// The ways past Java into the system, each for the classes an entry names under that word. LWJGL is missing on a server.
const SYSTEM_CALLS = { lwjgl: 'org/lwjgl/system/', jna: 'com/sun/jna/' };
const CLIENT_PREFIXES = ['net/minecraft/client/', 'com/mojang/blaze3d/', 'com/mojang/realmsclient/', 'net/neoforged/neoforge/client/'];
// A mod's entry class (it carries @Mod on the class itself, read from its RuntimeVisibleAnnotations) may name its own client classes, which it reaches only behind its dist check:
// rule 4's one exception to "common code names no class under the mod's own client packages" (B-124,
// knowledge/archive/suite-api-sketches/knack/api-sketch-0.1.md, P16), since Heddle's entry names dev/acemagex/heddle/client/HeddleClient that way. Qualia and Knack instead give their
// client half a @Mod of its own (dist = Dist.CLIENT), which sits in a client package.
const MOD_ANNOTATION = 'Lnet/neoforged/fml/common/Mod;';

// The types of the annotations a class file carries on the class itself (its RuntimeVisibleAnnotations attribute), as
// descriptors ("Lnet/neoforged/fml/common/Mod;"). Fields, methods and their attributes are skipped, so a field, a local
// variable or a string naming an annotation type does not count (a review of 91b0f06d).
function classAnnotations(buf) {
  const count = buf.readUInt16BE(8);
  const utf8 = new Map();
  let p = 10;
  for (let i = 1; i < count; i++) {
    const tag = buf[p];
    if (tag === 1) {
      const len = buf.readUInt16BE(p + 1);
      utf8.set(i, buf.toString('utf8', p + 3, p + 3 + len));
      p += 3 + len;
    } else if (tag === 5 || tag === 6) {
      p += 9;
      i++;
    } else if ([3, 4, 9, 10, 11, 12, 17, 18].includes(tag)) p += 5;
    else if (tag === 15) p += 4;
    else if ([7, 8, 16, 19, 20].includes(tag)) p += 3;
    else throw new Error(`unknown constant pool tag ${tag} at entry ${i}`);
  }
  p += 6; // access flags, this class, super class
  p += 2 + 2 * buf.readUInt16BE(p); // interfaces
  const skipMembers = () => {
    const n = buf.readUInt16BE(p);
    p += 2;
    for (let m = 0; m < n; m++) {
      p += 6;
      const attrs = buf.readUInt16BE(p);
      p += 2;
      for (let a = 0; a < attrs; a++) p += 6 + buf.readUInt32BE(p + 2);
    }
  };
  skipMembers(); // fields
  skipMembers(); // methods
  const out = [];
  if (p + 2 > buf.length) return out;
  const attrs = buf.readUInt16BE(p);
  p += 2;
  for (let a = 0; a < attrs; a++) {
    const name = utf8.get(buf.readUInt16BE(p));
    const len = buf.readUInt32BE(p + 2);
    if (name === 'RuntimeVisibleAnnotations') {
      // only each annotation's type is read; its element values are skipped by the attribute's length
      const n = buf.readUInt16BE(p + 6);
      let q = p + 8;
      for (let k = 0; k < n; k++) {
        out.push(utf8.get(buf.readUInt16BE(q)));
        q = skipAnnotation(buf, q);
      }
    }
    p += 6 + len;
  }
  return out;
}

// The offset just past one annotation structure (JVMS 4.7.16) starting at q.
function skipAnnotation(buf, q) {
  const pairs = buf.readUInt16BE(q + 2);
  q += 4;
  for (let i = 0; i < pairs; i++) q = skipElementValue(buf, q + 2);
  return q;
}

function skipElementValue(buf, q) {
  const tag = String.fromCharCode(buf[q]);
  if ('BCDFIJSZsc'.includes(tag)) return q + 3;
  if (tag === 'e') return q + 5;
  if (tag === '@') return skipAnnotation(buf, q + 1);
  if (tag === '[') {
    const n = buf.readUInt16BE(q + 1);
    let r = q + 3;
    for (let i = 0; i < n; i++) r = skipElementValue(buf, r);
    return r;
  }
  throw new Error(`unknown annotation element tag ${tag}`);
}
// What makes a class a mixin (rule 4: only in a "client" package): Mixin's annotations and MixinExtras. Exact names
// for Mixin's top-level annotations, so the config plugin's org/spongepowered/asm/mixin/extensibility/ stays allowed.
const MIXIN_CLASSES = ['org/spongepowered/asm/mixin/Mixin', 'org/spongepowered/asm/mixin/Shadow', 'org/spongepowered/asm/mixin/Unique',
  'org/spongepowered/asm/mixin/Overwrite', 'org/spongepowered/asm/mixin/Final', 'org/spongepowered/asm/mixin/Mutable'];
const MIXIN_PREFIXES = ['org/spongepowered/asm/mixin/injection/', 'org/spongepowered/asm/mixin/gen/', 'com/llamalad7/mixinextras/'];
const isMixinClass = (c) => MIXIN_CLASSES.includes(c) || MIXIN_PREFIXES.some((p) => c.startsWith(p));
// Rule 4 on a mixin config's text: every class listed under "client" only, and each in a "client" package.
// Rule 4's hooks file (B-141, Heddle 0.10.0): META-INF/<mod>/hooks.properties names, per optional mod, one class the
// mod's own client code loads by name only when that mod is present (ModList). Each key must be one of the mod's
// optional mods, and each class must sit under dev/acemagex/<mod>/compat/<key>/client/ and be in the jar, so the file
// can reach nothing but a compat class of a mod it names, on a client. The rule is widened for it on purpose: a
// resource the mod reads, not only one the optional mod reads (as kubejs.plugins.txt), since Photon and GeckoLib have
// no entrypoint of their own to find a hook through (suite/README.md, rule 4).
// Its common twin (B-152, Heddle 0.11.0): META-INF/<mod>/common-hooks.properties names, per optional mod, one class the
// mod's common code loads by name on either side only when that mod is present; the same checks, but the class sits
// under dev/acemagex/<mod>/compat/<key>/ and in no client package (a common hook may not reach a client class).
function hooksProblems(name, text, mod, own, names, common = false) {
  const out = [];
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const eq = line.indexOf('=');
    if (eq < 0) { out.push(`${name}: a line that is not key=class: ${line}`); continue; }
    const key = line.slice(0, eq).trim();
    const cls = line.slice(eq + 1).trim().split('.').join('/');
    if (!Object.keys(mod.optional).includes(key)) out.push(`${name}: hook ${key} is not one of the mod's optional mods in tools/suite.js`);
    if (common) {
      if (!cls.startsWith(`${own}compat/${key}/`)) out.push(`${name}: hook ${key} names ${cls}, outside ${own}compat/${key}/`);
      else if (cls.split('/').includes('client')) out.push(`${name}: hook ${key} names ${cls}, a client class in a common hooks file`);
      else if (!names.has(`${cls}.class`)) out.push(`${name}: hook ${key} names ${cls}, which is not in the jar`);
    } else if (!cls.startsWith(`${own}compat/${key}/client/`)) out.push(`${name}: hook ${key} names ${cls}, outside ${own}compat/${key}/client/`);
    else if (!names.has(`${cls}.class`)) out.push(`${name}: hook ${key} names ${cls}, which is not in the jar`);
  }
  return out;
}

function mixinConfigProblems(name, text, patchPkg = null) {
  let cfg;
  try {
    cfg = JSON.parse(text);
  } catch (err) {
    return [`${name}: a mixin config that is not JSON (${err.message})`];
  }
  if (cfg === null || typeof cfg !== 'object' || Array.isArray(cfg)) return [`${name}: a mixin config that is not a JSON object`];
  const out = [];
  const pkg = typeof cfg.package === 'string' ? cfg.package : '';
  if (patchPkg && `${pkg.replace(/\./g, '/')}/` === patchPkg) return []; // tools/suite-patches.js holds it to its own rules
  for (const key of Object.keys(cfg)) {
    if (!Array.isArray(cfg[key]) || !['mixins', 'server', 'client'].includes(key)) continue;
    for (const cls of cfg[key]) {
      const full = pkg ? `${pkg}.${cls}` : String(cls);
      if (key !== 'client') out.push(`${name}: lists ${full} under "${key}", not "client" (a mixin applies on the client only)`);
      else if (!full.split('.').slice(0, -1).includes('client')) out.push(`${name}: lists ${full}, outside a "client" package`);
    }
  }
  return out;
}
// The mixin configs a jar names, whatever their file names: mods.toml's [[mixins]] config="..." blocks and the
// manifest's MixinConfigs attribute (FML still reads both). Mixin applies exactly these.
function namedMixinConfigs(tomlText, manifestText) {
  const out = new Set();
  for (const block of (tomlText || '').split(/^\s*\[\[/m).slice(1)) {
    if (!/^mixins\s*\]\]/.test(block)) continue;
    const m = /^\s*config\s*=\s*"([^"]*)"/m.exec(block);
    if (m) out.add(m[1]);
  }
  const attr = /^MixinConfigs:\s*(.*(?:\r?\n .*)*)/m.exec(manifestText || '');
  if (attr) for (const c of attr[1].replace(/\r?\n /g, '').split(',')) if (c.trim()) out.add(c.trim());
  return out;
}

function git(args, opts = {}) {
  const r = spawnSync('git', args, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1 << 26, ...opts });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')} failed: ${(r.stderr || '').trim()}`);
  return r.stdout.trim();
}

function readProps(file) {
  const out = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = /^\s*([\w.]+)\s*=\s*(.*?)\s*$/.exec(line);
    if (m && !line.trim().startsWith('#')) out[m[1]] = m[2];
  }
  return out;
}

// ---------- the source stamp ----------

// The tree hash of suite/ without suite/spike/: of the working files (ref null) or of a commit.
function sourceTree(root = ROOT, ref = null) {
  const dir = tempDir('suite-stamp-');
  const env = { ...process.env, GIT_INDEX_FILE: path.join(dir, 'index') };
  const run = (args) => spawnSync('git', args, { cwd: root, env, encoding: 'utf8' });
  try {
    // Seeded from HEAD (or the ref), so committed files keep their recorded mode (see tools/fixes.js).
    const seed = run(['read-tree', ref || 'HEAD']);
    if (ref && seed.status !== 0) throw new Error(`no commit ${ref}`);
    if (!ref) {
      const r = run(['add', '-A', '--', 'suite', ':(exclude)suite/spike']);
      if (r.status !== 0) throw new Error(`git add (temporary index) failed: ${(r.stderr || '').trim()}`);
    }
    run(['rm', '-r', '-q', '--cached', '--ignore-unmatch', '--', 'suite/spike']);
    const top = run(['write-tree']);
    if (top.status !== 0) throw new Error(`git write-tree failed: ${(top.stderr || '').trim()}`);
    const sub = run(['rev-parse', '--verify', '-q', `${top.stdout.trim()}:suite`]);
    if (sub.status !== 0) return null;
    return sub.stdout.trim();
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

// ---------- jars and classes ----------

function jarEntries(buf) {
  return jar.readEntries(buf).map((e) => ({ name: e.name, read: () => jar.readEntry(buf, e) }));
}

function jarStamp(buf) {
  const m = jarEntries(buf).find((e) => e.name === 'META-INF/MANIFEST.MF');
  return m ? parseManifest(m.read().toString('utf8'))[STAMP_KEY] || null : null;
}

// A class file's constant pool: every Utf8 string, and the names of its Class constants.
function readConstantPool(buf) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) throw new Error('not a class file');
  const count = buf.readUInt16BE(8);
  const utf8 = new Map();
  const classRefs = [];
  let p = 10;
  for (let i = 1; i < count; i++) {
    const tag = buf[p];
    if (tag === 1) {
      const len = buf.readUInt16BE(p + 1);
      utf8.set(i, buf.toString('utf8', p + 3, p + 3 + len));
      p += 3 + len;
    } else if (tag === 7) {
      classRefs.push(buf.readUInt16BE(p + 1));
      p += 3;
    } else if (tag === 5 || tag === 6) {
      p += 9;
      i++;
    } else if ([3, 4, 9, 10, 11, 12, 17, 18].includes(tag)) p += 5;
    else if (tag === 15) p += 4;
    else if ([8, 16, 19, 20].includes(tag)) p += 3;
    else throw new Error(`unknown constant pool tag ${tag} at entry ${i}`);
  }
  return { strings: [...utf8.values()], classes: classRefs.map((i) => utf8.get(i)).filter(Boolean) };
}

// The classes a class file names: its Class constants (arrays unwrapped) and every L...; in its descriptors.
function namedClasses(pool) {
  const out = new Set();
  for (const c of pool.classes) {
    const m = /^\[*L(.+);$/.exec(c);
    if (m) out.add(m[1]);
    else if (!c.startsWith('[')) out.add(c);
  }
  for (const s of pool.strings) for (const m of s.matchAll(/L([A-Za-z_$][\w$]*(?:\/[\w$]+)+);/g)) out.add(m[1]);
  return out;
}

// Each mention of dev/acemagex/<seg>[/.]<next> (slashes or dots) in a text.
function suiteMentions(text) {
  const out = [];
  for (const m of text.matchAll(/dev[/.]acemagex[/.]([A-Za-z0-9_]+)(?:[/.$]([A-Za-z0-9_$]*))?/g)) out.push({ text: m[0], mod: m[1], next: m[2] || '' });
  return out;
}

// [[dependencies.<id>]] blocks of a mods.toml, as { modId, type }.
function tomlDependencies(text) {
  const out = [];
  for (const block of text.split(/^\s*\[\[/m).slice(1)) {
    if (!/^dependencies\./.test(block)) continue;
    const get = (k) => (new RegExp(`^\\s*${k}\\s*=\\s*"([^"]*)"`, 'm').exec(block) || [])[1];
    out.push({ modId: get('modId'), type: (get('type') || '').toLowerCase(), versionRange: get('versionRange') });
  }
  return out;
}

// ---------- versions (B-144) ----------

// A version as numbers ("0.10.0" -> [0, 10, 0]), with a qualifier after "-" or "+" kept on the array as .qualifier
// ("0.11.0-pre"). null if not one.
function parseVersion(v) {
  const m = /^(\d+(?:\.\d+)*)(?:[-+](.*))?$/.exec(String(v || '').trim());
  if (!m) return null;
  const out = m[1].split('.').map(Number);
  if (m[2] !== undefined) out.qualifier = m[2];
  return out;
}

// Numbers first; on equal numbers a qualified version comes before the plain one, as Maven and FML order a
// pre-release ("0.11.0-pre" < "0.11.0"; a review of 7baf507e), and two qualifiers compare as text.
function compareVersions(a, b) {
  for (let i = 0; i < Math.max(a.length, b.length); i++) {
    const d = (a[i] || 0) - (b[i] || 0);
    if (d) return d < 0 ? -1 : 1;
  }
  const qa = a.qualifier;
  const qb = b.qualifier;
  if (qa === qb) return 0;
  if (qa === undefined) return 1;
  if (qb === undefined) return -1;
  return qa < qb ? -1 : 1;
}

// A Maven version range as FML reads it ("[0.9,)", "[0.1,0.2)", "(,1.0]", "[1.0]"), or null if it is not one this
// tool reads. A bare version ("0.9") is a soft requirement in Maven and asks nothing of the version: null, and the
// check says so.
function parseRange(text) {
  const m = /^([[(])\s*([^,\])]*?)\s*(?:(,)\s*([^\])]*?)\s*)?([\])])$/.exec(String(text || '').trim());
  if (!m) return null;
  const [, open, lowText, comma, highText, close] = m;
  if (!comma) {
    const v = parseVersion(lowText);
    return v && open === '[' && close === ']' ? { low: v, lowInclusive: true, high: v, highInclusive: true } : null;
  }
  const low = lowText ? parseVersion(lowText) : null;
  const high = highText ? parseVersion(highText) : null;
  if ((lowText && !low) || (highText && !high)) return null;
  return { low, lowInclusive: open === '[', high, highInclusive: close === ']' };
}

function inRange(range, version) {
  if (range.low) {
    const c = compareVersions(version, range.low);
    if (c < 0 || (c === 0 && !range.lowInclusive)) return false;
  }
  if (range.high) {
    const c = compareVersions(version, range.high);
    if (c > 0 || (c === 0 && !range.highInclusive)) return false;
  }
  return true;
}

// The version-range rule (B-144): a mod's range on each suite mod it declares is a range this tool reads, with a lower
// bound, and the workspace's own version of that mod lies within it, so the jars built together load together. No
// policy beyond that while the suite is 0.x (the author, 2026-12-12: ranges get an upper bound before any release).
function rangeProblems(depId, rangeText, workspaceVersion) {
  if (!rangeText) return [`mods.toml requires ${depId} with no versionRange`];
  const range = parseRange(rangeText);
  if (!range) return [`mods.toml requires ${depId} ${rangeText}, not a version range this check reads (write it as [low,) or [low,high))`];
  if (!range.low) return [`mods.toml requires ${depId} ${rangeText}, with no lower bound`];
  const v = parseVersion(workspaceVersion);
  // A version that can't be read fails, never passes quietly (a review of 7baf507e).
  if (!v) return [`mods.toml requires ${depId} ${rangeText}, and the workspace's version of ${depId} (${workspaceVersion === undefined ? 'none found' : workspaceVersion}) can't be read to check it`];
  if (!inRange(range, v)) return [`mods.toml requires ${depId} ${rangeText}, which the workspace's ${depId} ${workspaceVersion} does not satisfy`];
  return [];
}

// A range whose lower bound is the next minor version above v ("0.2.0" -> "[0.3,)"), so v never satisfies it, whatever
// v becomes (B-155: the version-range mutant's range, which a release had overtaken as a fixed number).
function rangeAbove(v) {
  const p = parseVersion(v);
  if (!p) throw new Error(`rangeAbove: the version ${v === undefined ? '(none found)' : v} can't be read`);
  return `[${p[0] || 0}.${(p[1] || 0) + 1},)`;
}

// The workspace's version of each mod in a suite folder (its gradle.properties' mod_version), by mod ID (B-155).
function workspaceVersions(suiteDir) {
  const out = {};
  for (const d of fs.readdirSync(suiteDir, { withFileTypes: true })) {
    const f = path.join(suiteDir, d.name, 'gradle.properties');
    if (!d.isDirectory() || !fs.existsSync(f)) continue;
    const p = readProps(f);
    if (p.mod_id && p.mod_version) out[p.mod_id] = p.mod_version;
  }
  return out;
}

// A mutant's replacement as applied: its third part is text, or a function of the workspace's versions (B-155).
const replaceText = (m, versions) => (typeof m.replace[2] === 'function' ? m.replace[2](versions) : m.replace[2]);

// The mutants whose breach is a version range the workspace must not satisfy (their expect names "does not
// satisfy"), each checked against these versions before a build: a range the workspace satisfies would not bite
// (B-155, after [0.2,) met Stint 0.2.0). Returns one line per stale or unreadable mutant.
function staleRangeMutants(mutants, versions) {
  const out = [];
  for (const m of mutants) {
    if (!/does not satisfy/.test(m.expect.source)) continue;
    const text = [m.toml || '', m.replace ? replaceText(m, versions) : ''].join('\n');
    const pairs = [...text.matchAll(/modId="([^"]+)"\s*type="required"\s*versionRange="([^"]*)"/g)];
    if (!pairs.length) { out.push(`mutant "${m.rule}": sets no required versionRange`); continue; }
    for (const [, id, rangeText] of pairs) {
      const range = parseRange(rangeText);
      const v = parseVersion(versions[id]);
      if (!range || !v) out.push(`mutant "${m.rule}": ${id} ${rangeText} against the workspace's ${id} ${versions[id]} can't be read`);
      else if (inRange(range, v)) out.push(`mutant "${m.rule}": the workspace's ${id} ${versions[id]} satisfies ${rangeText}, so the mutant can't bite`);
    }
  }
  return out;
}

// ---------- the table and the layout (B-144) ----------

// The mods that may never require a library, whatever their entry says (B-144, Stint's contract, "The build's rule,
// changed": "a required dependency on Stint by Heddle, Qualia or Knack" stays forbidden).
// Helve, the hand in the world, is for the mods a player works with: none of the four below them requires it.
const NEVER_REQUIRE = { stint: ['heddle', 'qualia', 'knack'], helve: ['heddle', 'qualia', 'knack', 'stint'] };
// An outside allowance's prefix: a package path of three segments or more, ending in "/" ("com/lowdragmc/lowdraglib2/"),
// so a short or empty one cannot switch the declared-dependency check off (a review of 7baf507e).
const OUTSIDE_PREFIX = /^[a-z][a-z0-9_]*(\/[A-Za-z0-9_$]+){2,}\/$/;

// Rule 2 on the table itself: each mod requires Heddle (Heddle none, and a mod marked standalone none), and only suite libraries, never itself, nor one
// NEVER_REQUIRE forbids it; a library requires only libraries; a suite mod listed as optional is one of SUITE_OPTIONAL,
// brings its api package alone, is listed by no library or standalone mod, and lists none that lists it; an outside allowance names no suite mod and gives
// package prefixes (its client ones among them), none the suite's own or an always-allowed library's.
function tableProblems(mods) {
  const out = [];
  for (const m of mods) {
    const say = (what) => out.push(`suite: tools/suite.js's entry for ${m.id} ${what}`);
    if (m.id === LIBRARY && m.requires.length) say(`requires ${m.requires.join(', ')}: the library requires no suite mod`);
    // standalone (B-214, the author: "a standalone mod"): a mod that loads with NeoForge and Minecraft alone and names no
    // suite mod at all, the library included; the rules on its jar then follow from its empty `requires`.
    if (m.standalone !== undefined && m.standalone !== true) say('has standalone set to something other than true');
    if (m.standalone && m.id === LIBRARY) say('is marked standalone: the library needs no such mark');
    if (m.standalone && m.requires.length) say(`is marked standalone and requires ${m.requires.join(', ')}: a standalone mod requires no suite mod`);
    if (m.id !== LIBRARY && !m.standalone && !m.requires.includes(LIBRARY)) say(`does not require ${LIBRARY}: every suite mod does, unless its entry marks it standalone`);
    for (const r of m.requires) {
      if (r === m.id) say('requires itself');
      else if (!SUITE_LIBRARIES[r]) say(`requires ${r}, which is not one of the suite's libraries (${Object.keys(SUITE_LIBRARIES).join(', ')})`);
      else if ((NEVER_REQUIRE[r] || []).includes(m.id)) say(`requires ${r}, which ${m.id} may never require`);
      else if (!mods.some((x) => x.id === r)) say(`requires ${r}, which has no entry`);
    }
    if (SUITE_LIBRARIES[m.id]) for (const r of m.requires) if (!SUITE_LIBRARIES[r]) say(`is a library and requires ${r}, which is not one`);
    for (const [id, prefixes] of Object.entries(m.optional || {})) {
      if (!SUITE_IDS.includes(id)) continue;
      if (id === m.id) say('lists itself as optional');
      else if (!SUITE_OPTIONAL[id]) say(`lists the suite mod ${id} as optional, which is not one another may (${Object.keys(SUITE_OPTIONAL).join(', ')})`);
      else if (SUITE_LIBRARIES[m.id] || m.standalone) say(`lists the suite mod ${id} as optional: a library or a standalone mod names no such mod`);
      else if (!mods.some((x) => x.id === id)) say(`lists ${id} as optional, which has no entry`);
      else if (!Array.isArray(prefixes) || prefixes.length !== 1 || prefixes[0] !== SUITE_OPTIONAL[id]) say(`gives the optional suite mod ${id} other class prefixes than ${SUITE_OPTIONAL[id]}`);
      const back = mods.find((x) => x.id === id);
      if (id !== m.id && back && Object.keys(back.optional || {}).includes(m.id)) say(`lists the suite mod ${id} as optional, which lists ${m.id} in return: it goes one way`);
    }
    if (m.license !== undefined && (typeof m.license !== 'string' || !m.license.trim() || m.license === LICENSE)) say(`has license ${JSON.stringify(m.license)}: name it only where it is another than ${LICENSE}`);
    if (m.license !== undefined && SUITE_LIBRARIES[m.id]) say(`is a library under ${m.license}: the mods that require it are ${LICENSE}`);
    for (const way of Object.keys(SYSTEM_CALLS)) {
      if (m[way] === undefined) continue;
      const own = `${ROOT_PACKAGE}/${m.id}/`;
      if (!Array.isArray(m[way]) || !m[way].length) say(`has ${way} without a class: name each class that may use it`);
      else for (const c of m[way]) if (typeof c !== 'string' || !c.startsWith(own) || !/^[A-Za-z0-9_/$]*[A-Za-z0-9_$]$/.test(c)) say(`gives ${way} ${JSON.stringify(c)}: one class of its own, such as ${own}look/Cycles`);
    }
    // notInstalled (B-169, the plan session's call after Cantrip reached the author's game unrun): install leaves the
    // mod out until it is cleared; the value says why, so a bare "true" or an empty reason is refused.
    if (m.notInstalled !== undefined) {
      if (typeof m.notInstalled !== 'string' || !m.notInstalled.trim()) say('has notInstalled without a reason: give the reason as text (install leaves the mod out until the plan session removes it)');
      // A held library would leave the installed mods that require it unable to load.
      const needing = mods.filter((x) => x.notInstalled === undefined && x.requires.includes(m.id)).map((x) => x.id);
      if (needing.length) say(`is not installed, and ${needing.join(', ')} (installed) ${needing.length === 1 ? 'requires' : 'require'} it: hold ${needing.length === 1 ? 'that' : 'those'} too, or install it`);
    }
    for (const [id, allowance] of Object.entries(m.requiresOutside || {})) {
      if (SUITE_IDS.includes(id)) say(`lists the suite mod ${id} as an outside mod`);
      const prefixes = allowance && allowance.prefixes;
      const clientPrefixes = (allowance && allowance.clientPrefixes) || [];
      if (!Array.isArray(prefixes) || !prefixes.length) {
        say(`gives the outside mod ${id} no class prefixes ({ prefixes: [...], clientPrefixes: [...] })`);
        continue;
      }
      for (const p of [...prefixes, ...clientPrefixes]) {
        if (typeof p !== 'string' || !OUTSIDE_PREFIX.test(p)) say(`gives the outside mod ${id} the prefix ${JSON.stringify(p)}: a package path of three segments or more, ending in "/"`);
        else if (p.startsWith(`${ROOT_PACKAGE}/`) || ALLOWED_PREFIXES.some((a) => p.startsWith(a) || a.startsWith(p))) say(`gives the outside mod ${id} the prefix ${p}, which overlaps the suite's own or an always-allowed library`);
      }
      for (const p of clientPrefixes) if (!prefixes.some((q) => p.startsWith(q))) say(`gives the outside mod ${id} the client prefix ${p}, outside its prefixes`);
      if (allowance.named !== undefined && allowance.named !== false) say(`gives the outside mod ${id} a "named" other than false`);
      if (allowance.named === false && clientPrefixes.length) say(`says that nothing names the outside mod ${id}, and gives it client prefixes`);
    }
  }
  // patches: the one exception to the mixin rules (tools/suite-patches.js), for a mod that requires the one it patches.
  for (const m of mods) {
    if (m.patches === undefined) continue;
    const id = m.patches && m.patches.mod;
    if (typeof id !== 'string' || !(m.requiresOutside || {})[id]) out.push(`suite: tools/suite.js's entry for ${m.id} patches ${JSON.stringify(id)}, which its requiresOutside does not name`);
  }
  // Rule 2's dependencies may not loop (the build order follows them, not the table's order).
  const visit = (id, trail) => {
    if (trail.includes(id)) {
      out.push(`suite: tools/suite.js's entries require each other in a loop: ${[...trail, id].join(' -> ')}`);
      return;
    }
    const m = mods.find((x) => x.id === id);
    for (const r of (m && m.requires) || []) visit(r, [...trail, id]);
  };
  for (const m of mods) visit(m.id, []);
  return [...new Set(out)];
}

// The three places a mod is written agree (B-144): every folder of suite/ holding a gradle.properties (the spike
// apart) is in settings.gradle's include and has an entry in SUITE_MODS, and each entry has its folder and include.
function layoutProblems(suiteDir, mods) {
  const out = [];
  const folders = fs.readdirSync(suiteDir, { withFileTypes: true })
    .filter((d) => d.isDirectory() && d.name !== 'spike' && fs.existsSync(path.join(suiteDir, d.name, 'gradle.properties')))
    .map((d) => d.name);
  const settings = fs.readFileSync(path.join(suiteDir, 'settings.gradle'), 'utf8');
  const included = [];
  // An include statement, continued over lines that end with a comma; comments are dropped first.
  const text = settings.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/.*$/gm, '');
  for (const stmt of text.matchAll(/^\s*include\b([^\n]*?(?:,[ \t]*\r?\n[^\n]*?)*)(?=\r?\n|$)/gm)) {
    for (const q of stmt[1].matchAll(/['"]:?([A-Za-z0-9_]+)['"]/g)) included.push(q[1]);
  }
  const ids = mods.map((m) => m.id);
  for (const f of folders) {
    if (!included.includes(f)) out.push(`suite: suite/${f} holds a gradle.properties but is not included in suite/settings.gradle`);
    if (!ids.includes(f)) out.push(`suite: suite/${f} is a mod's folder with no entry in SUITE_MODS in tools/suite.js`);
  }
  for (const id of ids) {
    if (!folders.includes(id)) out.push(`suite: SUITE_MODS names ${id}, which has no folder suite/${id} with a gradle.properties`);
    if (!included.includes(id)) out.push(`suite: SUITE_MODS names ${id}, which suite/settings.gradle does not include`);
  }
  return out;
}

// A mod and every suite mod it requires, and theirs, in build order (B-144: a bare run loads a mod with all it needs).
function withRequirements(mod, mods) {
  const want = new Set();
  const add = (id) => {
    if (want.has(id)) return;
    want.add(id);
    const m = mods.find((x) => x.id === id);
    if (m) for (const r of m.requires) add(r);
  };
  add(mod.id);
  return mods.filter((m) => want.has(m.id));
}

// The files a mod's jar carries from its source folder (B-161), as built by suite/build.gradle's processResources:
// every suite/<mod>/schemas/**/*.schema.json at META-INF/<mod>/schemas/<same path>, and suite/<mod>/typings/<mod>.d.ts
// at META-INF/<mod>/typings/<mod>.d.ts. A Map of jar entry name to [source path relative to suite/, bytes].
const SHIPPED_DIRS = (id) => [`META-INF/${id}/schemas/`, `META-INF/${id}/typings/`];
function shippedFiles(suiteDir, id) {
  const out = new Map();
  const walk = (dir, rel) => {
    if (!fs.existsSync(dir)) return;
    for (const d of fs.readdirSync(dir, { withFileTypes: true })) {
      const r = rel ? `${rel}/${d.name}` : d.name;
      if (d.isDirectory()) walk(path.join(dir, d.name), r);
      else if (d.name.endsWith('.schema.json')) out.set(`META-INF/${id}/schemas/${r}`, [`${id}/schemas/${r}`, fs.readFileSync(path.join(dir, d.name))]);
    }
  };
  walk(path.join(suiteDir, id, 'schemas'), '');
  const typings = path.join(suiteDir, id, 'typings', `${id}.d.ts`);
  if (fs.existsSync(typings)) out.set(`META-INF/${id}/typings/${id}.d.ts`, [`${id}/typings/${id}.d.ts`, fs.readFileSync(typings)]);
  return out;
}

// The shipped-files rule (B-161): the jar carries each of the mod's schemas and typings byte for byte, and nothing
// else under those two folders (a file left behind after its source was removed or renamed is a stale copy).
function shippedProblems(entries, mod, shipped) {
  const out = [];
  const byName = new Map(entries.map((e) => [e.name, e]));
  for (const [name, [src, bytes]] of shipped) {
    const e = byName.get(name);
    if (!e) out.push(`${name}: missing from the jar (its source is suite/${src})`);
    else if (!e.read().equals(bytes)) out.push(`${name}: differs from its source suite/${src} (a stale copy: rebuild)`);
  }
  const dirs = SHIPPED_DIRS(mod.id);
  for (const e of entries) {
    if (!dirs.some((d) => e.name.startsWith(d)) || shipped.has(e.name)) continue;
    // A folder entry is fine over a shipped file; an empty one (a mod with no schemas or typings) is not.
    if (e.name.endsWith('/')) {
      if (![...shipped.keys()].some((n) => n.startsWith(e.name))) out.push(`${e.name}: an empty folder in the jar (a mod with no such files ships none)`);
      continue;
    }
    out.push(`${e.name}: in the jar with no source under suite/${mod.id}/ (a stale copy, or a file put there by hand)`);
  }
  return out;
}

// The rules on one mod's jar. mod: a SUITE_MODS entry; props: its gradle.properties; stamp: the current source
// stamp (null skips that check); versions: the workspace's version of each mod, for the version-range rule; shipped:
// shippedFiles' map for this mod (null skips rule 7, the schemas and typings in the jar; checkJars always gives one).
// Returns problems, each "<mod>: <what>".
function checkModJar(buf, mod, { props, stamp, versions = {}, shipped = null }) {
  const problems = [];
  const say = (what) => problems.push(`${mod.id}: ${what}`);
  const own = `${ROOT_PACKAGE}/${mod.id}/`;
  const api = `${own}api/`;
  const outside = mod.requiresOutside || {};
  // The api packages of the suite mods it requires (B-144: Stint's too, for a mod that requires Stint).
  const requiredApis = mod.requires.map((r) => SUITE_LIBRARIES[r]).filter(Boolean);
  const outsidePrefixes = Object.values(outside).flatMap((a) => (a && a.prefixes) || []);
  // An outside mod's client-only packages (B-144): client code too, held to client packages as Minecraft's are.
  const outsideClient = Object.values(outside).flatMap((a) => (a && a.clientPrefixes) || []).concat(mod.optionalClient || []);
  // The outside mods it requires and names nothing of: [mod ID, a package of it, with slashes or dots].
  const unnamed = Object.entries(outside).filter(([, a]) => a && a.named === false).flatMap(([id, a]) => a.prefixes.flatMap((p) => [[id, p], [id, p.split('/').join('.')]]));
  const allowed = [...ALLOWED_PREFIXES, own, ...Object.values(mod.optional).flat(), ...outsidePrefixes, ...requiredApis];
  // The suite mods it may name from its own compat/<mod>/ alone (SUITE_OPTIONAL).
  const optionalSuite = Object.keys(mod.optional).filter((id) => SUITE_OPTIONAL[id]);
  const compatOf = (name) => (name.startsWith(`${own}compat/`) ? name.slice(`${own}compat/`.length).split('/')[0] : null);
  const apisText = mod.requires.length ? [...mod.requires.map((r) => `${r}'s api package`), ...optionalSuite.map((id) => `${id}'s from compat/${id}/`)].join(' and ') : null;
  const entries = jarEntries(buf);
  const names = new Set(entries.map((e) => e.name));
  // The package of a mod that may patch another (tools/suite-patches.js): what is in it, and the config that lists it, has rules of its own.
  const patchPkg = suitePatches.patchPackage(ROOT_PACKAGE, mod);

  // Metadata.
  const tomlEntry = entries.find((e) => e.name === 'META-INF/neoforge.mods.toml');
  const manifestEntry = entries.find((e) => e.name === 'META-INF/MANIFEST.MF');
  const mixinConfigs = namedMixinConfigs(tomlEntry ? tomlEntry.read().toString('utf8') : '', manifestEntry ? manifestEntry.read().toString('utf8') : '');
  for (const c of mixinConfigs) if (!names.has(c)) say(`${c}: a mixin config the jar names (mods.toml [[mixins]] or MixinConfigs) is not in the jar`);
  let deps = [];
  if (!tomlEntry) say('no META-INF/neoforge.mods.toml');
  else {
    const t = tomlEntry.read().toString('utf8');
    if (!t.includes(`modId="${mod.id}"`)) say(`mods.toml does not declare modId "${mod.id}"`);
    if (props && !t.includes(`version="${props.mod_version}"`)) say(`mods.toml does not carry version ${props.mod_version}`);
    if (!t.includes(`displayName="${mod.name}"`)) say(`mods.toml does not carry displayName "${mod.name}"`);
    const licence = (/^license\s*=\s*"([^"]+)"/m.exec(t) || [])[1];
    if (!licence) say('mods.toml has no licence');
    else if (licence !== (mod.license || LICENSE)) say(`mods.toml carries the licence ${licence}, and ${mod.license ? 'its entry in tools/suite.js says' : 'the suite is'} ${mod.license || LICENSE}`);
    if (t.includes('${')) say('mods.toml still holds an unexpanded ${...} placeholder');
    deps = tomlDependencies(t);
    const mayRequire = ['neoforge', 'minecraft', ...mod.requires, ...Object.keys(outside)];
    for (const d of deps) {
      if (d.modId === mod.id) continue;
      // A suite mod in mods.toml: only one it requires in tools/suite.js, and only as required (B-144: Stint too), or
      // one its entry lists as optional, and only as optional.
      const suiteDep = (mod.requires.includes(d.modId) && d.type === 'required') || (optionalSuite.includes(d.modId) && d.type === 'optional');
      if (SUITE_IDS.includes(d.modId) && !suiteDep) say(`mods.toml declares a dependency on the suite mod ${d.modId}: ${mod.id === LIBRARY ? 'the library depends on none' : mod.standalone ? 'a standalone mod depends on none' : `${mod.id} may depend only on ${mod.requires.join(' and ')}, as required${optionalSuite.length ? `, and on ${optionalSuite.join(' and ')}, as optional` : ''}`}`);
      else if (d.type === 'required' && !mayRequire.includes(d.modId)) say(`mods.toml requires ${d.modId}, which is not one of its declared dependencies (${mayRequire.join(', ')}; an outside mod needs the author's allowance in its requiresOutside)`);
      else if (d.type !== 'required' && !SUITE_IDS.includes(d.modId) && !Object.keys(mod.optional).includes(d.modId)) say(`mods.toml names ${d.modId} (${d.type || 'no type'}), which is not in its optional list in tools/suite.js`);
      // The version-range rule (B-144): the workspace's version of each suite mod it declares satisfies its range.
      if (suiteDep) for (const p of rangeProblems(d.modId, d.versionRange, versions[d.modId])) say(p);
    }
    for (const r of mayRequire) {
      if (!deps.some((d) => d.modId === r && d.type === 'required')) say(`mods.toml does not require ${r}`);
    }
  }
  if (mod.license && !entries.some((e) => e.name === 'META-INF/LICENSE' && e.read().length > 1000)) say(`no META-INF/LICENSE with the text of its own licence, ${mod.license}`);
  if (!names.has(`${api}package-info.class`)) say(`no api package: ${api}package-info.class is missing`);
  const stampValue = jarStamp(buf);
  if (stamp && stampValue !== stamp) say(`source stamp ${stampValue} is not suite/'s current ${stamp} (rebuild)`);
  // The schemas and typings the jar carries (B-161).
  if (shipped) for (const p of shippedProblems(entries, mod, shipped)) say(p);

  const system = Object.entries(SYSTEM_CALLS).map(([way, prefix]) => ({ way, prefix, classes: new Set((mod[way] || []).map((c) => `${c}.class`)) }));
  for (const { way, classes } of system) for (const c of classes) if (!names.has(c)) say(`${c}: named under ${way} in tools/suite.js, and not in the jar (take it out there)`);
  const undeclared = new Set();
  // A jar of its own that a mod carries (Wicket's start class) is opened: packed, its classes would show no names, and its
  // table of contents false ones. Rules 2 and 3 hold in there.
  const nested = (e) => e.name.startsWith(`META-INF/${mod.id}/`) && e.name.endsWith('.jar');
  const inner = (e) => jarEntries(e.read()).map((i) => ({ name: `${e.name}!/${i.name}`, read: () => i.read() }));
  for (const e of entries.flatMap((x) => (nested(x) ? inner(x) : [x]))) {
    if (e.name.endsWith('/')) continue;
    // Rule 3, entry names.
    if (/(^|\/)faetouched(\/|$)/i.test(e.name)) say(`${e.name}: a path in the pack's namespace "faetouched"`);
    const isClass = e.name.endsWith('.class');
    let texts;
    let pool = null;
    let annotations = [];
    if (isClass) {
      try {
        pool = readConstantPool(e.read());
        annotations = classAnnotations(e.read());
      } catch (err) {
        say(`${e.name}: unreadable class (${err.message})`);
        continue;
      }
      texts = pool.strings;
    } else texts = [e.read().toString('utf8')];
    // Rule 4, a mixin config (any file the jar names as one, or named like one): classes listed under "client" only,
    // each in a "client" package.
    if (!isClass && (e.name.endsWith('.mixins.json') || mixinConfigs.has(e.name))) for (const p of mixinConfigProblems(e.name, texts[0], patchPkg)) say(p);
    // Rule 4, a hooks file (B-141): the one resource through which a mod's own code may reach its compat classes.
    if (!isClass && e.name === `META-INF/${mod.id}/hooks.properties`) for (const p of hooksProblems(e.name, texts[0], mod, own, names)) say(p);
    // Rule 4, a common hooks file (B-152): the same, for classes loaded on either side.
    if (!isClass && e.name === `META-INF/${mod.id}/common-hooks.properties`) for (const p of hooksProblems(e.name, texts[0], mod, own, names, true)) say(p);
    // Rule 3, contents.
    for (const t of texts) {
      if (/faetouched:/i.test(t)) say(`${e.name}: holds the pack's namespace "faetouched:"`);
      if (/faetouched_fixes/i.test(t)) say(`${e.name}: names Faetouched Fixes ("faetouched_fixes")`);
    }
    // Rule 2: an outside mod it requires and never names, in a class (reflection too) or a resource.
    for (const [id, pkg] of unnamed) if (texts.some((t) => t.includes(pkg))) say(`${e.name}: names ${pkg} from ${id}, which ${mod.id} requires and may name nothing of`);
    // Rule 2: another suite mod, named by slashes or dots, in a class or a resource.
    const seen = new Set();
    for (const t of texts) {
      for (const m of suiteMentions(t)) {
        if (m.mod === mod.id) continue;
        if (mod.requires.includes(m.mod) && m.next === 'api') continue;
        if (isClass && optionalSuite.includes(m.mod) && m.next === 'api' && compatOf(e.name) === m.mod) {
          // Undeclared, its version range would be checked by nobody, and an older one would fail only in the game.
          if (!deps.some((d) => d.modId === m.mod && d.type === 'optional')) undeclared.add(m.mod);
          continue;
        }
        if (seen.has(m.text)) continue;
        seen.add(m.text);
        say(`${e.name}: names ${m.text}, ${apisText ? `another suite mod outside ${apisText}` : `another suite mod: ${mod.standalone ? 'a standalone mod' : 'the library'} names none`}`);
      }
    }
    if (!isClass || e.name === 'module-info.class' || e.name.startsWith('META-INF/')) continue;
    // Rule 1: own package, and the api names nothing internal.
    if (!e.name.startsWith(own)) say(`${e.name}: a class outside ${own}`);
    const refs = namedClasses(pool);
    if (e.name.startsWith(api)) {
      for (const c of refs) if (c.startsWith(own) && !c.startsWith(api)) say(`${e.name}: the api names the internal class ${c}`);
    }
    // Rule 4: client-only classes from common code, and classes from undeclared mods.
    const common = !e.name.split('/').slice(0, -1).includes('client');
    const entryClass = common && annotations.includes(MOD_ANNOTATION);
    // A package of the mod's own with a "client" segment (dev/acemagex/<mod>/client/, .../api/client/, .../hud/client/).
    const ownClient = (c) => c.startsWith(own) && c.slice(own.length).split('/').slice(0, -1).includes('client');
    const inCompat = compatOf(e.name);
    const open = system.filter((x) => x.classes.has(e.name));
    for (const { way, prefix } of open) if (![...refs].some((c) => c.startsWith(prefix))) say(`${e.name}: named under ${way} in tools/suite.js, and uses none of it (take it out there)`);
    for (const c of refs) {
      // Rule 4, optional mods: named only from their own compat package, which only its own package names. A library that
      // several optional mods bring (LDLib2: Photon and Multiblocked2) is there beside each, so each one's package may name it.
      const from = Object.entries(mod.optional)
        .filter(([opt, prefixes]) => !optionalSuite.includes(opt) && prefixes.some((p) => c.startsWith(p))) // rule 2 above holds a suite mod to the same folder
        .map(([opt]) => opt);
      if (from.length && !from.includes(inCompat)) say(`${e.name}: names ${c} from ${from.join(' and ')}, an optional mod, outside ${from.map((opt) => `${own}compat/${opt}/`).join(' and ')} (a class naming it would load without it)`);
      if (compatOf(c) !== null && compatOf(c) !== inCompat) say(`${e.name}: names ${c}, inside a compat package, from outside it (only the optional mod itself reaches a compat package)`);
    }
    for (const c of refs) {
      if (common && CLIENT_PREFIXES.some((p) => c.startsWith(p))) say(`${e.name}: common code names the client-only class ${c} (put it under a "client" package and reach it only on the client)`);
      if (common && outsideClient.some((p) => c.startsWith(p))) say(`${e.name}: common code names ${c}, in a package of an outside mod its allowance marks client-only (reach it only on the client)`);
      // Rule 4, the mod's own client packages (B-124): such a class drags client-only classes in when it is resolved.
      if (common && !entryClass && ownClient(c)) say(`${e.name}: common code names ${c}, in the mod's own client package (reach it only on the client, from a client entry)`);
      // Rule 4 (B-144): another suite mod's api.client is client code too (a gap found on 2026-12-11), from common code
      // never, the entry class included.
      const otherClient = new RegExp(`^${ROOT_PACKAGE}/([A-Za-z0-9_]+)/api/client/`).exec(c);
      if (common && otherClient && otherClient[1] !== mod.id) say(`${e.name}: common code names ${c}, in ${otherClient[1]}'s api.client package (reach it only from client code)`);
      if (common && isMixinClass(c) && !(patchPkg && e.name.startsWith(patchPkg))) say(`${e.name}: common code names the mixin class ${c} (a mixin sits in a "client" package)`);
      // A class this same jar ships is not a dependency (one outside the mod's package already failed rule 1).
      if (!c.startsWith(`${ROOT_PACKAGE}/`) && !names.has(`${c}.class`) && !allowed.some((p) => c.startsWith(p)) && !open.some((x) => c.startsWith(x.prefix))) say(`${e.name}: names ${c}, which is not from the JDK's java.*, Minecraft, NeoForge, their libraries or a declared dependency`);
    }
  }
  for (const id of undeclared) say(`compat/${id}/ names ${id}'s api, and mods.toml does not declare ${id} as optional`);
  return problems;
}

// ---------- building ----------

function builtJar(suiteDir, mod) {
  const props = readProps(path.join(suiteDir, mod.id, 'gradle.properties'));
  return { file: path.join(suiteDir, mod.id, 'build', 'libs', `${mod.id}-${props.mod_version}.jar`), props };
}

function gradle(jdk, dir, args) {
  const wrapper = path.join(dir, process.platform === 'win32' ? 'gradlew.bat' : 'gradlew');
  const home = jdk.home.split(path.sep).join('/');
  // -D, not -P: Gradle 9 deprecates the toolchain paths as a project property (fixes.js likewise).
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${home}`, ...args];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  // A .bat needs cmd.exe; every part is quoted so paths with spaces survive (/s strips only the outer pair).
  const r = withBuildSlot(`gradle ${args.filter((a) => !a.startsWith('-')).join(' ')} in ${dir}`, (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[wrapper, ...mark, ...all].map((a) => `"${a}"`).join(' ')}"`], { cwd: dir, stdio: 'inherit', env, windowsVerbatimArguments: true })
    : spawnSync(wrapper, [...mark, ...all], { cwd: dir, stdio: 'inherit', env }));
  if (r.status !== 0) throw Object.assign(new Error(`gradle ${args.join(' ')} failed (exit ${r.status})`), { exit: 1 });
}

function gradleCommand(opts) {
  if (opts.args.some((a) => /^([\w:-]*:)?run[A-Z]\w*$/.test(a)) && hidden.again(opts.args)) return;
  gradle(findJdk(), path.join(ROOT, 'suite'), ['-PsourceTree=unstamped', ...compileJarArgs(), ...opts.args]);
}

// -P<id>Jar=<path> for every optional mod a suite mod compiles against when the local jar is installed
// in the main folder's minecraft/mods/; if absent (clean clone / CI), Gradle resolves the pinned
// Modrinth Maven coordinate from suite/gradle.properties instead.
function compileJarArgs() {
  const ids = [...new Set(SUITE_MODS.flatMap((m) => m.compileAgainst || []))];
  if (!ids.length) return [];
  let main;
  try { main = mainFolder(); } catch { return []; }
  const out = [];
  for (const id of ids) {
    try {
      const jar = installedModJar(id, main, 'a suite mod compiles against it');
      out.push(`-P${id}Jar=${jar.split(path.sep).join('/')}`);
    } catch {
      // Missing locally (e.g. CI or contributor clean clone): Gradle falls back to Modrinth Maven.
    }
  }
  return out;
}

// The installed jar of an enabled mod, found by mod ID in the main folder's reference/modlist.csv (a task folder has no
// jars): for compileAgainst, and for an outside mod a bare round needs (B-144). Stops, naming the file, if missing.
function installedModJar(id, main = mainFolder(), why = 'a suite mod requires it') {
  const csv = fs.readFileSync(path.join(main, 'reference', 'modlist.csv'), 'utf8').split(/\r?\n/);
  const header = csv[0].split(',').map((h) => h.replace(/"/g, ''));
  const col = (n) => header.indexOf(n);
  const row = csv.slice(1).map((l) => l.match(/"([^"]*)"/g) || []).map((f) => f.map((x) => x.slice(1, -1)))
    .find((f) => (f[col('mod_ids')] || '').split(/[;, ]+/).includes(id) && f[col('enabled')] === 'True');
  if (!row) throw Object.assign(new Error(`suite: ${id} is not an enabled mod in ${main}/reference/modlist.csv, and ${why}`), { exit: 2 });
  const file = path.join(main, 'minecraft', 'mods', row[col('file')]);
  if (!fs.existsSync(file)) throw Object.assign(new Error(`suite: ${file} (${id}) is missing, and ${why}`), { exit: 2 });
  return file;
}

// tests: false builds the jars without the plain tests (Gradle's assemble), for a world fault the plain tests already
// catch, so its row is still run (B-179, tools/suite-world.js).
function build(opts, suiteDir = path.join(ROOT, 'suite'), stamp = sourceTree(), mods = SUITE_MODS, { tests = true } = {}) {
  const jdk = findJdk(opts.java);
  const started = Date.now();
  console.log(`suite: building with ${jdk.home} (Java ${jdk.major}); source stamp ${stamp || 'none (unstamped copy)'}${tests ? '' : '; without the plain tests'}`);
  const jars = mods.map((m) => ({ mod: m, ...builtJar(suiteDir, m) })); // named by the versions of now, not of a change meanwhile
  // A copy has no stamp, and nothing else writes in it.
  const moved = () => (stamp ? movedReason('suite/', stamp, sourceTree()) : null);
  try {
    gradle(jdk, suiteDir, [`-PsourceTree=${stamp || 'unstamped'}`, ...compileJarArgs(), tests ? 'build' : 'assemble']);
  } catch (e) {
    const why = moved();
    if (why) throw Object.assign(new Error(`${e.message}. That may say nothing about the code: ${why}. Run it again`), { exit: 2 });
    throw e;
  }
  const why = moved();
  if (why) {
    // Removed, so that server and install can't take them once the folder is back at the stamp they carry.
    for (const j of jars) fs.rmSync(j.file, { force: true });
    throw Object.assign(new Error(`the jars are refused and removed, since nobody can say which source they hold: ${why}. Run it again`), { exit: 2 });
  }
  for (const j of jars) if (!fs.existsSync(j.file)) throw new Error(`the build finished but ${j.file} is missing`);
  console.log(`suite: built ${jars.map((j) => path.basename(j.file)).join(', ')} in ${Math.round((Date.now() - started) / 1000)} s`);
  return { jars, stamp };
}

// The jars already built, for check --no-build: every one there and built from suite/ as it is now, or none are read.
function asBuilt(suiteDir = path.join(ROOT, 'suite'), stamp = sourceTree(), mods = SUITE_MODS) {
  const refuse = (why) => { throw Object.assign(new Error(`${why}: build with node tools/suite.js build, or gradlew build -PsourceTree=<node tools/suite.js stamp>`), { exit: 2 }); };
  if (!stamp) refuse('suite/ has no source stamp to compare the jars with');
  const jars = mods.map((m) => ({ mod: m, ...builtJar(suiteDir, m) }));
  const bad = [];
  for (const j of jars) {
    const name = path.basename(j.file);
    if (!fs.existsSync(j.file)) { bad.push(`${name} is not built`); continue; }
    const has = jarStamp(fs.readFileSync(j.file));
    if (has !== stamp) bad.push(`${name} was built from suite/ tree ${has}, and it is ${stamp} now`);
  }
  if (bad.length) refuse(bad.join('; '));
  return { jars, stamp };
}

const TEST_WORLD_TESTS = path.join(ROOT, 'minecraft', 'kubejs', 'server_scripts', 'test_world', 'tests');
// testsDir: the test-world tests rule 8 reads (the mutants pass a copy holding the stand-in's test too, B-179).
function checkJars(jars, stamp, suiteDir = path.join(ROOT, 'suite'), mods = SUITE_MODS, testsDir = TEST_WORLD_TESTS) {
  const problems = [...tableProblems(mods), ...layoutProblems(suiteDir, mods)];
  // Rule 8 (B-169): behaviours acted on in the world are marked, watched by a server row, and broken by a fault
  // (tools/suite-world.js; from the source, not the jars).
  problems.push(...world.worldProblems(suiteDir, mods.map((m) => m.id), testsDir));
  // The workspace's version of each mod, for the version-range rule (B-144).
  const versions = Object.fromEntries(jars.map((j) => [j.mod.id, j.props && j.props.mod_version]));
  let classes = null;
  const libraries = mixinTargets.libraryClasses(suiteDir);
  const gameLookup = () => {
    if (!classes) {
      const merged = mixinTargets.findMergedJar(suiteDir);
      if (merged) classes = mixinTargets.gameClasses(merged);
    }
    return classes;
  };
  for (const j of jars) {
    if (!fs.existsSync(j.file)) {
      problems.push(`${j.mod.id}: ${j.file} is not built`);
      continue;
    }
    const buf = fs.readFileSync(j.file);
    problems.push(...checkModJar(buf, j.mod, { props: j.props, stamp, versions, shipped: shippedFiles(suiteDir, j.mod.id) }));
    problems.push(...langProblems(buf, j.mod));
    // Rule 5 (B-114, B1): every mixin's target class, method selectors and @At targets exist in NeoForge's patched
    // game classes, since the mixins are written to fail silent (tools/mixin-targets.js).
    const patchPkg = suitePatches.patchPackage(ROOT_PACKAGE, j.mod);
    for (const e of jarEntries(buf)) {
      if (!e.name.endsWith('.class') || patchPkg && e.name.startsWith(patchPkg)) continue;
      const b = e.read();
      if (!b.includes(MIXIN_DESCRIPTOR)) continue;
      if (!gameLookup()) {
        problems.push(`${j.mod.id}: ${e.name}: a mixin, and no merged game jar under ${path.join(suiteDir, 'heddle', 'build', 'moddev', 'artifacts')} to check its targets against`);
        continue;
      }
      for (const p of mixinTargets.mixinTargetProblems(e.name, b, classes, libraries)) problems.push(`${j.mod.id}: ${p}`);
    }
    if (patchPkg) for (const p of patchesOf(buf, j.mod, gameLookup(), suiteDir)) problems.push(`${j.mod.id}: ${p}`);
  }
  return problems;
}
const MIXIN_DESCRIPTOR = Buffer.from('Lorg/spongepowered/asm/mixin/Mixin;');

// Rules 4 and 5 for a mod that may patch another (tools/suite-patches.js), on its jar.
function patchesOf(buf, mod, game, suiteDir) {
  const entries = jarEntries(buf);
  const text = (name) => { const e = entries.find((x) => x.name === name); return e ? e.read().toString('utf8') : ''; };
  const toml = text('META-INF/neoforge.mods.toml');
  const configs = [...namedMixinConfigs(toml, text('META-INF/MANIFEST.MF'))].map((name) => [name, text(name)]);
  return suitePatches.patchProblems(entries, mod, { rootPackage: ROOT_PACKAGE, deps: tomlDependencies(toml), configs, game, suiteDir });
}

// Rule 6 (B-114, B3): a mod with a language file lists every translation key its classes name in full, so a
// translator sees every line (Qualia's 0.8.0 lines were drawn from their fallbacks, absent from en_us.json). A key
// is a class constant "<mod>.<a>.<b>..." of lower-case words; a resource name (".json" and the like) is not one. A
// key built from a prefix ("qualia.carry." + how) cannot be seen here: keep those in the file by hand.
const NOT_KEYS = /\.(json|toml|png|txt|properties|mcmeta|class|java)$/;
function langProblems(buf, mod) {
  const entries = jarEntries(buf);
  const langEntry = entries.find((e) => e.name === `assets/${mod.id}/lang/en_us.json`);
  if (!langEntry) return [];
  let lang;
  try {
    lang = JSON.parse(langEntry.read().toString('utf8'));
  } catch (err) {
    return [`${mod.id}: ${langEntry.name} is not JSON (${err.message})`];
  }
  const keyPattern = new RegExp(`^${mod.id}\\.[a-z0-9_]+(\\.[a-z0-9_]+)+$`);
  const missing = new Set();
  for (const e of entries) {
    if (!e.name.endsWith('.class')) continue;
    for (const s of readConstantPool(e.read()).strings) if (keyPattern.test(s) && !NOT_KEYS.test(s) && !(s in lang)) missing.add(s);
  }
  return [...missing].sort().map((k) => `${mod.id}: the translation key ${k} is named in the code and missing from ${langEntry.name}`);
}

function check(opts) {
  const { jars, stamp } = opts.noBuild ? asBuilt() : build(opts);
  const problems = checkJars(jars, stamp);
  const why = movedReason('suite/', stamp, sourceTree(), rulesChanged());
  if (why) throw Object.assign(new Error(`no verdict: ${why}. Run it again`), { exit: 2 });
  if (problems.length) {
    for (const p of problems) console.error(`suite check: ${p}`);
    throw Object.assign(new Error(`${problems.length} problem(s)`), { exit: 1 });
  }
  console.log(`suite check: OK (${jars.length} jars: the table and the layout agree, metadata, api package, no suite mod named outside the api of what it requires or, from its compat package, lists as optional, no pack namespace, no client class in common code (another mod's api.client included), only declared dependencies, version ranges the workspace satisfies, mixin targets exist, every translation key in the language file, the schemas and typings in the jar as in suite/, every key and behaviour the world acts on watched and broken, source stamp)`);
  if (/All Rights Reserved/.test(readProps(path.join(ROOT, 'suite', 'gradle.properties')).mod_license || '')) console.log('suite check: note: the licence is still the placeholder "All Rights Reserved" (the author has not chosen one)');
}

// ---------- mutants: one deliberate breach per rule ----------

const J = (pkg, cls, body) => [`${pkg.replace(/\./g, '/')}/${cls}.java`, `package ${pkg};\n\n${body}\n`];
// The stand-in's rule 8 files (B-169): its world-faults.json with a fault whose "from" is the given text, and its
// kinds.json with the given marks. The clean copy has from "public StintUser() {}" (in StintUser.java once) and the
// marks mode=hop and, through a step type's settings, steps.settings.height (B-179); a behaviour with no data key,
// thing-glows, in testing/behaviours.json, watched by the stand-in's test-world test ZZ1 (row "glows"), whose fault
// names that row (glowRow). The rule's mutants write other versions over them.
const STINTUSER_JAVA = 'stintuser/src/main/java/dev/acemagex/stintuser/StintUser.java';
const STINTUSER_FAULTS = (from, glowRow = 'glows') => ({ commands: 'rows.json', jvmProps: ['stintuser.test=true'], faults: [
  { name: 'the thing never hops', key: 'stintuser_thing.mode=hop', row: 'thing-hops', file: STINTUSER_JAVA, from, to: 'public StintUser() { }' },
  { name: 'the thing stays low', key: 'stintuser_thing.steps.settings.height', row: 'thing-height', file: STINTUSER_JAVA, from: 'return 2;', to: 'return 0;' },
  { name: 'the thing never glows', key: 'stintuser/thing-glows', test: 'ZZ1', row: glowRow, file: STINTUSER_JAVA, from: 'return true;', to: 'return false;' },
] });
const STINTUSER_KINDS = (world) => `${JSON.stringify({ kinds: { stintuser_thing: { schema: 'thing.schema.json', world } } }, null, 2)}\n`;
const STINTUSER_BEHAVIOURS = (list) => `${JSON.stringify({ behaviours: list }, null, 2)}\n`;
const STINTUSER_GLOWS = { name: 'thing-glows', says: 'a thing lights the blocks around it', file: STINTUSER_JAVA };
// A schema with steps whose settings each step type defines (as Stint's sequence does): hop's height, and a sound in
// both hop and jump.
const STINTUSER_SCHEMA = { type: 'object', properties: { mode: { enum: ['plain', 'hop'] }, size: { type: 'number' }, steps: { type: 'array', items: { $ref: '#/$defs/step' } } },
  $defs: {
    step: { type: 'object', properties: { type: { enum: ['hop', 'jump'] }, optional: { type: 'boolean' }, settings: { type: 'object' } },
      allOf: [{ if: { properties: { type: { const: 'hop' } } }, then: { properties: { settings: { $ref: '#/$defs/hop' }, optional: { const: false } } } },
        { if: { properties: { type: { const: 'jump' } } }, then: { properties: { settings: { $ref: '#/$defs/jump' } } } }] },
    hop: { type: 'object', properties: { height: { type: 'number' }, sound: { type: 'string' } } },
    jump: { type: 'object', properties: { sound: { type: 'string' } } },
  } };
// The stand-in's test-world test: it watches thing-glows, and its one row is "glows".
const STINTUSER_TEST = "// The stand-in mod's test (tools/suite.js mutants only).\nTEST_WORLD_TESTS['ZZ1'] = {\n  id: 'ZZ1',\n  watches: ['stintuser/thing-glows'],\n  run: function (t) { t.row('glows', 'pass'); t.fromRows() }\n}\n";

const MUTANTS = [
  { rule: '1 own package', mod: 'qualia', add: [J('com.example.stray', 'Stray', 'public final class Stray {}')], expect: /^qualia: com\/example\/stray\/Stray\.class: a class outside dev\/acemagex\/qualia\//m },
  { rule: '1 api package', mod: 'qualia', drop: 'dev/acemagex/qualia/api/package-info.java', expect: /^qualia: no api package/m },
  { rule: '1 api names nothing internal', mod: 'heddle', add: [J('dev.acemagex.heddle.api', 'Leak', 'public final class Leak {\n    public static Class<?> entry() { return dev.acemagex.heddle.Heddle.class; }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/api\/Leak\.class: the api names the internal class dev\/acemagex\/heddle\/Heddle/m },
  { rule: '2 Qualia names Heddle outside its api', mod: 'qualia', add: [J('dev.acemagex.qualia', 'Reach', 'final class Reach {\n    static String name() { return dev.acemagex.heddle.Heddle.class.getName(); }\n}')], expect: /^qualia: dev\/acemagex\/qualia\/Reach\.class: names dev\/acemagex\/heddle\/Heddle, another suite mod outside heddle's api package/m },
  { rule: '2 Heddle names another suite mod (by reflection)', mod: 'heddle', add: [J('dev.acemagex.heddle', 'Back', 'final class Back {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.qualia.api.Anything"); }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/Back\.class: names dev\.acemagex\.qualia\.api, another suite mod: the library names none/m },
  { rule: '2 Heddle declares a suite mod', mod: 'heddle', toml: '\n[[dependencies.${mod_id}]]\nmodId="qualia"\ntype="optional"\nversionRange="[0.1,)"\nordering="NONE"\nside="BOTH"\n', expect: /^heddle: mods\.toml declares a dependency on the suite mod qualia/m },
  { rule: '3 namespace in a class', mod: 'heddle', add: [J('dev.acemagex.heddle', 'Pack', 'final class Pack {\n    static String id(String path) { return "faetouched:" + path; }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/Pack\.class: holds the pack's namespace "faetouched:"/m },
  { rule: '3 Faetouched Fixes in a resource', mod: 'qualia', resource: ['qualia/mutant.json', '{ "needs": "faetouched_fixes" }\n'], expect: /^qualia: qualia\/mutant\.json: names Faetouched Fixes/m },
  { rule: '3 namespace as a path', mod: 'heddle', resource: ['assets/faetouched/lang/en_us.json', '{}\n'], expect: /^heddle: assets\/faetouched\/lang\/en_us\.json: a path in the pack's namespace/m },
  { rule: '4 client class in common code', mod: 'qualia', add: [J('dev.acemagex.qualia', 'Screen', 'final class Screen {\n    static Object game() { return net.minecraft.client.Minecraft.getInstance(); }\n}')], expect: /^qualia: dev\/acemagex\/qualia\/Screen\.class: common code names the client-only class net\/minecraft\/client\/Minecraft/m },
  { rule: '4 undeclared dependency', mod: 'heddle', add: [J('dev.acemagex.heddle', 'Desk', 'final class Desk {\n    static Class<?> window() { return javax.swing.JFrame.class; }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/Desk\.class: names javax\/swing\/JFrame, which is not from/m },
  { rule: '4 optional mod named outside its compat package', mod: 'heddle', add: [J('dev.acemagex.heddle.rule', 'Kube', 'final class Kube {\n    static Class<?> plugin() { return dev.latvian.mods.kubejs.plugin.KubeJSPlugin.class; }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/rule\/Kube\.class: names dev\/latvian\/mods\/kubejs\/plugin\/KubeJSPlugin from kubejs, an optional mod, outside/m },
  { rule: '4 mixin outside a client package', mod: 'qualia', add: [J('dev.acemagex.qualia.mixin', 'StrayMixin', '@org.spongepowered.asm.mixin.Mixin(net.minecraft.world.entity.Entity.class)\nabstract class StrayMixin {\n}')], expect: /^qualia: dev\/acemagex\/qualia\/mixin\/StrayMixin\.class: common code names the mixin class org\/spongepowered\/asm\/mixin\/Mixin/m },
  { rule: '4 MixinExtras outside a client package', mod: 'qualia', add: [J('dev.acemagex.qualia.look', 'StrayWrap', 'final class StrayWrap {\n    static Class<?> op() { return com.llamalad7.mixinextras.injector.wrapoperation.Operation.class; }\n}')], expect: /^qualia: dev\/acemagex\/qualia\/look\/StrayWrap\.class: common code names the mixin class com\/llamalad7\/mixinextras\//m },
  { rule: '4 mixin listed outside the config\'s client list', mod: 'qualia', resource: ['stray.mixins.json', '{ "package": "dev.acemagex.qualia.client.mixin", "mixins": ["StrayMixin"] }\n'], expect: /^qualia: stray\.mixins\.json: lists dev\.acemagex\.qualia\.client\.mixin\.StrayMixin under "mixins", not "client"/m },
  { rule: '4 mixin config named in mods.toml under another file name', mod: 'qualia', toml: '\n[[mixins]]\nconfig="stray-mixins.json"\n', resource: ['stray-mixins.json', '{ "package": "dev.acemagex.qualia.client.mixin", "server": ["StrayMixin"] }\n'], expect: /^qualia: stray-mixins\.json: lists dev\.acemagex\.qualia\.client\.mixin\.StrayMixin under "server", not "client"/m },
  { rule: '4 mixin config named but missing', mod: 'heddle', toml: '\n[[mixins]]\nconfig="absent.mixins.json"\n', expect: /^heddle: absent\.mixins\.json: a mixin config the jar names \(mods\.toml \[\[mixins\]\] or MixinConfigs\) is not in the jar/m },
  { rule: '4 client mixin outside a client package', mod: 'qualia', resource: ['stray2.mixins.json', '{ "package": "dev.acemagex.qualia.mixin", "client": ["StrayMixin"] }\n'], expect: /^qualia: stray2\.mixins\.json: lists dev\.acemagex\.qualia\.mixin\.StrayMixin, outside a "client" package/m },
  { rule: '5 a mixin\'s @At target exists', mod: 'qualia', replace: ['dev/acemagex/qualia/client/mixin/LevelRendererMixin.java', 'getTeamColor()I', 'getTeamColour()I'], expect: /^qualia: dev\/acemagex\/qualia\/client\/mixin\/LevelRendererMixin\.class: \S+'s @At target "Lnet\/minecraft\/world\/entity\/Entity;getTeamColour\(\)I" names a method that/m },
  { rule: '5 a mixin\'s method selector exists', mod: 'qualia', replace: ['dev/acemagex/qualia/client/mixin/MinecraftMixin.java', '"shouldEntityAppearGlowing"', '"shouldEntityAppearGlowng"'], expect: /^qualia: dev\/acemagex\/qualia\/client\/mixin\/MinecraftMixin\.class: \S+ selects method "shouldEntityAppearGlowng", which/m },
  { rule: '6 every translation key is in the language file', mod: 'qualia', replace: ['dev/acemagex/qualia/api/Shape.java', '"qualia.shape.range"', '"qualia.shape.span"'], expect: /^qualia: the translation key qualia\.shape\.span is named in the code and missing from assets\/qualia\/lang\/en_us\.json/m },
  // Rule 4's hooks file (B-141): the three breaches share one file in the copy (every mutant is applied to one copy),
  // the first mutant writing it and each expecting its own line.
  { rule: '4 hooks file names a mod not optional', mod: 'heddle', resource: ['META-INF/heddle/hooks.properties', 'stray=dev.acemagex.heddle.compat.stray.client.Hook\nphoton=dev.acemagex.heddle.client.Hooks\ngeckolib=dev.acemagex.heddle.compat.geckolib.client.Absent\n'], expect: /^heddle: META-INF\/heddle\/hooks\.properties: hook stray is not one of the mod's optional mods/m },
  { rule: '4 hooks file names a class outside its compat client package', mod: 'heddle', shares: '4 hooks file names a mod not optional', expect: /^heddle: META-INF\/heddle\/hooks\.properties: hook photon names dev\/acemagex\/heddle\/client\/Hooks, outside/m },
  // (the stray key's class is missing too, so this one names both lines' second fault)
  { rule: '4 hooks file names a class not in the jar', mod: 'heddle', shares: '4 hooks file names a mod not optional', expect: /^heddle: META-INF\/heddle\/hooks\.properties: hook (geckolib|stray) names dev\/acemagex\/heddle\/compat\/(geckolib|stray)\/client\/(Absent|Hook), which is not in the jar/m },
  // Rule 4's common hooks file (B-152): three breaches in one file, as for the client one.
  { rule: '4 common hooks file names a mod not optional', mod: 'heddle', resource: ['META-INF/heddle/common-hooks.properties', 'stray=dev.acemagex.heddle.compat.stray.Hook\ncurios=dev.acemagex.heddle.compat.curios.client.CuriosWorn\nphoton=dev.acemagex.heddle.compat.photon.Absent\ngeckolib=dev.acemagex.heddle.worn.WornService\n'], expect: /^heddle: META-INF\/heddle\/common-hooks\.properties: hook stray is not one of the mod's optional mods/m },
  { rule: '4 common hooks file names a class outside its compat package', mod: 'heddle', shares: '4 common hooks file names a mod not optional', expect: /^heddle: META-INF\/heddle\/common-hooks\.properties: hook geckolib names dev\/acemagex\/heddle\/worn\/WornService, outside dev\/acemagex\/heddle\/compat\/geckolib\//m },
  { rule: '4 common hooks file names a client class', mod: 'heddle', shares: '4 common hooks file names a mod not optional', expect: /^heddle: META-INF\/heddle\/common-hooks\.properties: hook curios names dev\/acemagex\/heddle\/compat\/curios\/client\/CuriosWorn, a client class in a common hooks file/m },
  // (the stray key's class is missing too, so this one names both lines' second fault)
  { rule: '4 common hooks file names a class not in the jar', mod: 'heddle', shares: '4 common hooks file names a mod not optional', expect: /^heddle: META-INF\/heddle\/common-hooks\.properties: hook (photon|stray) names dev\/acemagex\/heddle\/compat\/(photon|stray)\/(Absent|Hook), which is not in the jar/m },
  { rule: '4 compat package named from outside it', mod: 'heddle', add: [J('dev.acemagex.heddle.rule', 'Into', 'final class Into {\n    static Class<?> plugin() { return dev.acemagex.heddle.compat.kubejs.HeddleKubePlugin.class; }\n}')], expect: /^heddle: dev\/acemagex\/heddle\/rule\/Into\.class: names dev\/acemagex\/heddle\/compat\/kubejs\/HeddleKubePlugin, inside a compat package, from outside it/m },
  // Knack, the third mod (B-124): each rule shown to bite on it too, not only on Heddle and Qualia.
// Cotter, which may patch Create (tools/suite-patches.js): a patch of the game, with all that a patch may not do, and a breach of each other rule.
  { rule: '4 a patch of a class outside the patched mod', mod: 'cotter', add: [J('dev.acemagex.cotter.patch', 'StrayPatch', '@org.spongepowered.asm.mixin.Mixin(net.minecraft.world.entity.Entity.class)\npublic abstract class StrayPatch {\n    @org.spongepowered.asm.mixin.Shadow\n    public int tickCount;\n\n    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @org.spongepowered.asm.mixin.injection.At("HEAD"))\n    private void cotter$stray(final org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {\n        final Runnable late = () -> { };\n        late.run();\n    }\n}')], expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: a patch of net\/minecraft\/world\/entity\/Entity, outside com\/simibubi\/create\//m },
  { rule: '4 a patch that its config does not list', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: cotter\.mixins\.json: does not list the patch (Stray|Quiet)Patch$/m },
  { rule: '4 a patch that leaves no room for others', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: cotter\$stray is a @Inject: /m },
  { rule: '4 a patch that takes a field', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: tickCount: a patch has no field/m },
  { rule: '4 a patch with a lambda', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: makes a lambda/m },
  { rule: '4 a patch that does work of its own', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: names java\/lang\/(Runnable|invoke\/LambdaMetafactory)\./m },
  { rule: '4 a patch that patches nothing', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: a patch that patches nothing$/m },
  { rule: '4 a patch that calls a method of its own', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: names dev\/acemagex\/cotter\/patch\/StrayPatch\.lambda/m },
  { rule: '4 a patch whose lambda becomes a method of its own', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: lambda\$cotter\$stray\$0 has no mark of a patch/m },
  { rule: '4 a stray patch that the entry does not load', mod: 'cotter', shares: '4 a patch of a class outside the patched mod', expect: /^cotter: dev\/acemagex\/cotter\/patch\/StrayPatch\.class: patches net\/minecraft\/world\/entity\/Entity, which the entry class does not name/m },
  { rule: '4 a patch that puts its own method in the place of one', mod: 'cotter', add: [J('dev.acemagex.cotter.patch', 'QuietPatch', '@org.spongepowered.asm.mixin.Mixin(value = com.simibubi.create.content.fluids.spout.FillingBySpout.class, targets = "com.simibubi.create.content.kinetics.saw.SawBlockEntity")\npublic abstract class QuietPatch implements java.io.Serializable {\n    private static int cotter$count;\n\n    public static boolean canItemBeFilled(final net.minecraft.world.level.Level level, final net.minecraft.world.item.ItemStack stack) { return true; }\n\n    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "fillItem", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/transfer/FillingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))\n    private static java.util.List<net.minecraft.world.item.ItemStack> cotter$deaf(final com.simibubi.create.content.fluids.transfer.FillingRecipe recipe, final net.minecraft.util.RandomSource random, final com.llamalad7.mixinextras.injector.wrapoperation.Operation<java.util.List<net.minecraft.world.item.ItemStack>> create) { return null; }\n}')], expect: /^cotter: dev\/acemagex\/cotter\/patch\/QuietPatch\.class: canItemBeFilled has no mark of a patch/m },
  { rule: '4 a patch that never goes on to what it wraps', mod: 'cotter', shares: '4 a patch that puts its own method in the place of one', expect: /^cotter: dev\/acemagex\/cotter\/patch\/QuietPatch\.class: cotter\$deaf never goes on to what it wraps/m },
  { rule: '4 a patch that names a class as a string', mod: 'cotter', shares: '4 a patch that puts its own method in the place of one', expect: /^cotter: dev\/acemagex\/cotter\/patch\/QuietPatch\.class: names com\.simibubi\.create\.content\.kinetics\.saw\.SawBlockEntity as a string/m },
  { rule: '4 a patch with a field of its own', mod: 'cotter', shares: '4 a patch that puts its own method in the place of one', expect: /^cotter: dev\/acemagex\/cotter\/patch\/QuietPatch\.class: cotter\$count: a patch has no field/m },
  { rule: '4 a patch that extends something', mod: 'cotter', shares: '4 a patch that puts its own method in the place of one', expect: /^cotter: dev\/acemagex\/cotter\/patch\/QuietPatch\.class: is a java\/io\/Serializable: a patch extends nothing/m },
  { rule: '4 a class that names a patch', mod: 'cotter', add: [J('dev.acemagex.cotter.grade', 'StrayUse', 'final class StrayUse {\n    static Class<?> patch() { return dev.acemagex.cotter.patch.StrayPatch.class; }\n}')], expect: /^cotter: dev\/acemagex\/cotter\/grade\/StrayUse\.class: names dev\/acemagex\/cotter\/patch\/StrayPatch, a patch/m },
  { rule: '4 a patched class that the entry does not load', mod: 'cotter', replace: ['dev/acemagex/cotter/Cotter.java', 'RecipeApplier.class, ', ''], expect: /^cotter: dev\/acemagex\/cotter\/patch\/RecipeApplierPatch\.class: patches com\/simibubi\/create\/foundation\/recipe\/RecipeApplier, which the entry class does not name/m },
  { rule: '4 patches that may go missing: required', mod: 'cotter', replace: ['resources/cotter.mixins.json', '"required": true', '"required": false'], expect: /^cotter: cotter\.mixins\.json: "required" is not true/m },
  { rule: '4 patches that may go missing: defaultRequire', mod: 'cotter', replace: ['resources/cotter.mixins.json', '"defaultRequire": 1', '"defaultRequire": 0'], expect: /^cotter: cotter\.mixins\.json: "injectors\.defaultRequire" is not 1 or more/m },
  { rule: '4 a patch config with a plugin', mod: 'cotter', replace: ['resources/cotter.mixins.json', '"minVersion": "0.8",', '"minVersion": "0.8", "plugin": "dev.acemagex.cotter.grade.Room",'], expect: /^cotter: cotter\.mixins\.json: names a plugin/m },
  { rule: '4 a patch for one side alone', mod: 'cotter', replace: ['resources/cotter.mixins.json', '"mixins": [', '"client": ["RecipeApplierPatch"], "mixins": [ "GonePatch",'], expect: /^cotter: cotter\.mixins\.json: lists RecipeApplierPatch under "client"/m },
  { rule: '4 a patch config that lists what is not there', mod: 'cotter', shares: '4 a patch for one side alone', expect: /^cotter: cotter\.mixins\.json: lists GonePatch, which is no patch in /m },
  { rule: '4 patches of any version of the other mod', mod: 'cotter', replace: ['templates/META-INF/neoforge.mods.toml', 'versionRange="[6.0.10]"', 'versionRange="[6.0.10,)"'], expect: /^cotter: mods\.toml asks for create \[6\.0\.10,\), and its patches were checked against 6\.0\.10 alone/m },
  { rule: '5 a mixin\'s @At target on the event bus exists', mod: 'wicket', replace: ['dev/acemagex/wicket/client/door/mixin/TagCollectorMixin.java', 'IEventBus;post(', 'IEventBus;posted('], expect: /^wicket: dev\/acemagex\/wicket\/client\/door\/mixin\/TagCollectorMixin\.class: \S+'s @At target "Lnet\/neoforged\/bus\/api\/IEventBus;posted\(.*" names a method that/m },
  { rule: '5 a patch\'s method exists once', mod: 'cotter', replace: ['dev/acemagex/cotter/patch/BeltDeployerPatch.java', 'method = "activate"', 'method = "activat"'], expect: /^cotter: dev\/acemagex\/cotter\/patch\/BeltDeployerPatch\.class: cotter\$held selects "activat", and .* declares 0 such methods/m },
  { rule: '5 a patch wraps a call that the method makes', mod: 'cotter', replace: ['dev/acemagex/cotter/patch/FillingBySpoutPatch.java', 'method = "fillItem"', 'method = "canItemBeFilled"'], expect: /^cotter: dev\/acemagex\/cotter\/patch\/FillingBySpoutPatch\.class: cotter\$filled wraps .*rollResults.*, which canItemBeFilled does not call/m },
  { rule: '5 a patch wraps a call that exists', mod: 'cotter', replace: ['dev/acemagex/cotter/patch/SequencedAssemblyPatch.java', 'enforceNextResult(', 'enforceNextResults('], expect: /^cotter: dev\/acemagex\/cotter\/patch\/SequencedAssemblyPatch\.class: cotter\$step wraps .*enforceNextResults.*, which does not exist/m },
  { rule: '1 own package (Knack)', mod: 'knack', add: [J('com.example.knackstray', 'Stray', 'public final class Stray {}')], expect: /^knack: com\/example\/knackstray\/Stray\.class: a class outside dev\/acemagex\/knack\//m },
  { rule: '1 api package (Knack)', mod: 'knack', drop: 'dev/acemagex/knack/api/package-info.java', expect: /^knack: no api package/m },
  { rule: '1 api names nothing internal (Knack)', mod: 'knack', add: [J('dev.acemagex.knack.api', 'Leak', 'public final class Leak {\n    public static Class<?> entry() { return dev.acemagex.knack.Knack.class; }\n}')], expect: /^knack: dev\/acemagex\/knack\/api\/Leak\.class: the api names the internal class dev\/acemagex\/knack\/Knack/m },
  { rule: '2 Knack names Qualia (a feature mod naming another)', mod: 'knack', add: [J('dev.acemagex.knack', 'Cross', 'final class Cross {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.qualia.api.QualiaApi"); }\n}')], expect: /^knack: dev\/acemagex\/knack\/Cross\.class: names dev\.acemagex\.qualia\.api, another suite mod outside heddle's api package/m },
  { rule: '2 Knack names Heddle outside its api', mod: 'knack', add: [J('dev.acemagex.knack', 'Reach', 'final class Reach {\n    static String name() { return dev.acemagex.heddle.Heddle.class.getName(); }\n}')], expect: /^knack: dev\/acemagex\/knack\/Reach\.class: names dev\/acemagex\/heddle\/Heddle, another suite mod outside heddle's api package/m },
  { rule: '2 Knack declares a feature mod', mod: 'knack', toml: '\n[[dependencies.${mod_id}]]\nmodId="qualia"\ntype="optional"\nversionRange="[0.1,)"\nordering="NONE"\nside="BOTH"\n', expect: /^knack: mods\.toml declares a dependency on the suite mod qualia/m },
  { rule: '3 namespace in a resource (Knack)', mod: 'knack', resource: ['knack/mutant.json', '{ "knack": "faetouched:surge" }\n'], expect: /^knack: knack\/mutant\.json: holds the pack's namespace "faetouched:"/m },
  { rule: '4 client class in common code (Knack)', mod: 'knack', add: [J('dev.acemagex.knack', 'Screen', 'final class Screen {\n    static Object game() { return net.minecraft.client.Minecraft.getInstance(); }\n}')], expect: /^knack: dev\/acemagex\/knack\/Screen\.class: common code names the client-only class net\/minecraft\/client\/Minecraft/m },
  { rule: '4 api.client reached from common code', mod: 'knack', add: [J('dev.acemagex.knack.api.client', 'Drawn', 'public final class Drawn {}'), J('dev.acemagex.knack.api', 'Draws', 'public final class Draws {\n    public static Class<?> hud() { return dev.acemagex.knack.api.client.Drawn.class; }\n}')], expect: /^knack: dev\/acemagex\/knack\/api\/Draws\.class: common code names dev\/acemagex\/knack\/api\/client\/Drawn, in the mod's own client package/m },
  { rule: '4 own client package reached from common code (not the @Mod class)', mod: 'knack', add: [J('dev.acemagex.knack', 'Boot', 'final class Boot {\n    static Class<?> client() { return dev.acemagex.knack.client.KnackClient.class; }\n}')], expect: /^knack: dev\/acemagex\/knack\/Boot\.class: common code names dev\/acemagex\/knack\/client\/KnackClient, in the mod's own client package/m },
  { rule: '4 optional mod named outside its compat package (Knack)', mod: 'knack', add: [J('dev.acemagex.knack', 'Kube', 'final class Kube {\n    static Class<?> plugin() { return dev.latvian.mods.kubejs.plugin.KubeJSPlugin.class; }\n}')], expect: /^knack: dev\/acemagex\/knack\/Kube\.class: names dev\/latvian\/mods\/kubejs\/plugin\/KubeJSPlugin from kubejs, an optional mod, outside/m },
  { rule: '6 every translation key is in the language file (Knack)', mod: 'knack', add: [J('dev.acemagex.knack', 'Words', 'final class Words {\n    static final String KEY = "knack.mutant.word";\n}')], expect: /^knack: the translation key knack\.mutant\.word is named in the code and missing from assets\/knack\/lang\/en_us\.json/m },
  // Stint (B-142): the same breaches in Stint, so every rule is proven on its jar too.
  { rule: '1 own package (Stint)', mod: 'stint', add: [J('com.example.stintstray', 'Stray', 'public final class Stray {}')], expect: /^stint: com\/example\/stintstray\/Stray\.class: a class outside dev\/acemagex\/stint\//m },
  { rule: '1 api package (Stint)', mod: 'stint', drop: 'dev/acemagex/stint/api/package-info.java', expect: /^stint: no api package/m },
  { rule: '1 api names nothing internal (Stint)', mod: 'stint', add: [J('dev.acemagex.stint.api', 'Leak', 'public final class Leak {\n    public static Class<?> entry() { return dev.acemagex.stint.Stint.class; }\n}')], expect: /^stint: dev\/acemagex\/stint\/api\/Leak\.class: the api names the internal class dev\/acemagex\/stint\/Stint/m },
  { rule: '2 Stint names Qualia (a feature mod naming another)', mod: 'stint', add: [J('dev.acemagex.stint', 'Cross', 'final class Cross {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.qualia.api.QualiaApi"); }\n}')], expect: /^stint: dev\/acemagex\/stint\/Cross\.class: names dev\.acemagex\.qualia\.api, another suite mod outside heddle's api package/m },
  { rule: '2 Stint names Heddle outside its api', mod: 'stint', add: [J('dev.acemagex.stint', 'Reach', 'final class Reach {\n    static String name() { return dev.acemagex.heddle.Heddle.class.getName(); }\n}')], expect: /^stint: dev\/acemagex\/stint\/Reach\.class: names dev\/acemagex\/heddle\/Heddle, another suite mod outside heddle's api package/m },
  { rule: '2 Stint declares a feature mod', mod: 'stint', toml: '\n[[dependencies.${mod_id}]]\nmodId="qualia"\ntype="optional"\nversionRange="[0.1,)"\nordering="NONE"\nside="BOTH"\n', expect: /^stint: mods\.toml declares a dependency on the suite mod qualia/m },
  { rule: '3 namespace in a resource (Stint)', mod: 'stint', resource: ['stint/mutant.json', '{ "stint": "faetouched:surge" }\n'], expect: /^stint: stint\/mutant\.json: holds the pack's namespace "faetouched:"/m },
  { rule: '4 client class in common code (Stint)', mod: 'stint', add: [J('dev.acemagex.stint', 'Screen', 'final class Screen {\n    static Object game() { return net.minecraft.client.Minecraft.getInstance(); }\n}')], expect: /^stint: dev\/acemagex\/stint\/Screen\.class: common code names the client-only class net\/minecraft\/client\/Minecraft/m },
  { rule: '4 api.client reached from common code (Stint)', mod: 'stint', add: [J('dev.acemagex.stint.api.client', 'Drawn', 'public final class Drawn {}'), J('dev.acemagex.stint.api', 'Draws', 'public final class Draws {\n    public static Class<?> hud() { return dev.acemagex.stint.api.client.Drawn.class; }\n}')], expect: /^stint: dev\/acemagex\/stint\/api\/Draws\.class: common code names dev\/acemagex\/stint\/api\/client\/Drawn, in the mod's own client package/m },
  { rule: '4 own client package reached from common code, not the @Mod class (Stint)', mod: 'stint', add: [J('dev.acemagex.stint', 'Boot', 'final class Boot {\n    static Class<?> client() { return dev.acemagex.stint.client.StintClient.class; }\n}')], expect: /^stint: dev\/acemagex\/stint\/Boot\.class: common code names dev\/acemagex\/stint\/client\/StintClient, in the mod's own client package/m },
  { rule: '4 optional mod named outside its compat package (Stint)', mod: 'stint', add: [J('dev.acemagex.stint', 'Kube', 'final class Kube {\n    static Class<?> plugin() { return dev.latvian.mods.kubejs.plugin.KubeJSPlugin.class; }\n}')], expect: /^stint: dev\/acemagex\/stint\/Kube\.class: names dev\/latvian\/mods\/kubejs\/plugin\/KubeJSPlugin from kubejs, an optional mod, outside/m },
  { rule: '6 every translation key is in the language file (Stint)', mod: 'stint', add: [J('dev.acemagex.stint', 'Words', 'final class Words {\n    static final String KEY = "stint.mutant.word";\n}')], expect: /^stint: the translation key stint\.mutant\.word is named in the code and missing from assets\/stint\/lang\/en_us\.json/m },
  // B-154: Cantrip's rows, as Knack's (each adds files and never rewrites a resource Cantrip's tests read).
  { rule: '1 own package (Cantrip)', mod: 'cantrip', add: [J('com.example.cantripstray', 'Stray', 'public final class Stray {}')], expect: /^cantrip: com\/example\/cantripstray\/Stray\.class: a class outside dev\/acemagex\/cantrip\//m },
  { rule: '1 api package (Cantrip)', mod: 'cantrip', drop: 'dev/acemagex/cantrip/api/package-info.java', expect: /^cantrip: no api package/m },
  { rule: '1 api names nothing internal (Cantrip)', mod: 'cantrip', add: [J('dev.acemagex.cantrip.api', 'Leak', 'public final class Leak {\n    public static Class<?> engine() { return dev.acemagex.cantrip.engine.Battle.class; }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/api\/Leak\.class: the api names the internal class dev\/acemagex\/cantrip\/engine\/Battle/m },
  { rule: '2 Cantrip names Knack (a feature mod naming another)', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Cross', 'final class Cross {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.knack.api.KnackApi"); }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Cross\.class: names dev\.acemagex\.knack\.api, another suite mod outside heddle's api package/m },
  { rule: '2 Cantrip names Heddle outside its api', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Reach', 'final class Reach {\n    static String name() { return dev.acemagex.heddle.Heddle.class.getName(); }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Reach\.class: names dev\/acemagex\/heddle\/Heddle, another suite mod outside heddle's api package/m },
  { rule: '2 Cantrip declares a feature mod', mod: 'cantrip', toml: '\n[[dependencies.${mod_id}]]\nmodId="qualia"\ntype="optional"\nversionRange="[0.1,)"\nordering="NONE"\nside="BOTH"\n', expect: /^cantrip: mods\.toml declares a dependency on the suite mod qualia/m },
  // Instinct is Cantrip's optional suite mod: its api alone, from compat/instinct/ alone, never required, and never in return.
  { rule: '2 Cantrip names Instinct outside its compat package', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Minds', 'final class Minds {\n    static Class<?> asks() { return dev.acemagex.instinct.api.InstinctApi.class; }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Minds\.class: names dev\/acemagex\/instinct\/api, another suite mod outside heddle's api package and helve's api package and instinct's from compat\/instinct\/$/m },
  { rule: '2 Cantrip names Instinct outside its api', mod: 'cantrip', add: [J('dev.acemagex.cantrip.compat.instinct', 'Inside', 'final class Inside {\n    static Class<?> mod() { return dev.acemagex.instinct.Instinct.class; }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/compat\/instinct\/Inside\.class: names dev\/acemagex\/instinct\/Instinct, another suite mod outside/m },
  { rule: '2 Cantrip requires Instinct', mod: 'cantrip', toml: '\n[[dependencies.${mod_id}]]\nmodId="instinct"\ntype="required"\nversionRange="[0.2,)"\nordering="AFTER"\nside="BOTH"\n', expect: /^cantrip: mods\.toml declares a dependency on the suite mod instinct: cantrip may depend only on heddle and helve, as required, and on instinct, as optional/m },
  { rule: '2 Instinct names Cantrip in return', mod: 'instinct', add: [J('dev.acemagex.instinct', 'Back', 'final class Back {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.cantrip.api.RegisterCantripEvent"); }\n}')], expect: /^instinct: dev\/acemagex\/instinct\/Back\.class: names dev\.acemagex\.cantrip\.api, another suite mod outside heddle's api package/m },
  // B-220: LDLib2 and Photon are Cantrip's by the author's allowance, and nothing else is; LDLib2's client classes are for
  // client code, and Photon's for nobody.
  { rule: '2 Cantrip requires another outside mod than LDLib2 and Photon', mod: 'cantrip', toml: '\n[[dependencies.${mod_id}]]\nmodId="geckolib"\ntype="required"\nversionRange="[2.0,)"\nordering="NONE"\nside="BOTH"\n', expect: /^cantrip: mods\.toml requires geckolib, which is not one of its declared dependencies/m },
  { rule: '2 Cantrip names Photon, which it requires and may not name (by reflection)', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Sparks', 'final class Sparks {\n    static Object find() throws Exception { return Class.forName("com.lowdragmc.photon.Photon"); }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Sparks\.class: names com\.lowdragmc\.photon\. from photon, which cantrip requires and may name nothing of/m },
  { rule: '2 Cantrip no longer requires Photon', mod: 'cantrip', replace: ['templates/META-INF/neoforge.mods.toml', 'modId="photon"', 'modId="neoforge"'], expect: /^cantrip: mods\.toml does not require photon$/m },
  { rule: '4 LDLib2 client class in common code (Cantrip)', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Paint', 'final class Paint {\n    static Class<?> brush() { return com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext.class; }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Paint\.class/m },
  { rule: '3 namespace in a resource (Cantrip)', mod: 'cantrip', resource: ['cantrip/mutant.json', '{ "spell": "faetouched:bolt" }\n'], expect: /^cantrip: cantrip\/mutant\.json: holds the pack's namespace "faetouched:"/m },
  { rule: '4 client class in common code (Cantrip)', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Screen', 'final class Screen {\n    static Object game() { return net.minecraft.client.Minecraft.getInstance(); }\n}')], expect: /^cantrip: dev\/acemagex\/cantrip\/Screen\.class: common code names the client-only class net\/minecraft\/client\/Minecraft/m },
  { rule: '6 every translation key is in the language file (Cantrip)', mod: 'cantrip', add: [J('dev.acemagex.cantrip', 'Words', 'final class Words {\n    static final String KEY = "cantrip.mutant.word";\n}')], expect: /^cantrip: the translation key cantrip\.mutant\.word is named in the code and missing from assets\/cantrip\/lang\/en_us\.json/m },
  // B-214: a standalone mod names no suite mod, the library and its api included, and declares none.
  { rule: '1 api package (Tendon)', mod: 'tendon', drop: 'dev/acemagex/tendon/api/package-info.java', expect: /^tendon: no api package/m },
  { rule: '2 a standalone mod names Heddle\'s api', mod: 'tendon', add: [J('dev.acemagex.tendon', 'Reach', 'final class Reach {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.heddle.api.HeddleApi"); }\n}')], expect: /^tendon: dev\/acemagex\/tendon\/Reach\.class: names dev\.acemagex\.heddle\.api, another suite mod: a standalone mod names none/m },
  { rule: '2 a standalone mod requires Heddle', mod: 'tendon', toml: '\n[[dependencies.${mod_id}]]\nmodId="heddle"\ntype="required"\nversionRange="[0.10,)"\nordering="AFTER"\nside="BOTH"\n', expect: /^tendon: mods\.toml declares a dependency on the suite mod heddle: a standalone mod depends on none/m },
  { rule: '3 namespace in a resource (Tendon)', mod: 'tendon', resource: ['tendon/mutant.json', '{ "entity": "faetouched:giant" }\n'], expect: /^tendon: tendon\/mutant\.json: holds the pack's namespace "faetouched:"/m },
  { rule: '4 client class in common code (Tendon)', mod: 'tendon', add: [J('dev.acemagex.tendon.core', 'Eye', 'final class Eye {\n    static Object game() { return net.minecraft.client.Minecraft.getInstance(); }\n}')], expect: /^tendon: dev\/acemagex\/tendon\/core\/Eye\.class: common code names the client-only class net\/minecraft\/client\/Minecraft/m },
  { rule: '4 GeckoLib named outside its compat package (Tendon)', mod: 'tendon', add: [J('dev.acemagex.tendon.client', 'Geo', 'final class Geo {\n    static Class<?> bone() { return software.bernie.geckolib.cache.object.GeoBone.class; }\n}')], expect: /^tendon: dev\/acemagex\/tendon\/client\/Geo\.class: names software\/bernie\/geckolib\/cache\/object\/GeoBone from geckolib, an optional mod, outside/m },
  { rule: '6 every translation key is in the language file (Tendon)', mod: 'tendon', add: [J('dev.acemagex.tendon', 'Words', 'final class Words {\n    static final String KEY = "tendon.mutant.word";\n}')], expect: /^tendon: the translation key tendon\.mutant\.word is named in the code and missing from assets\/tendon\/lang\/en_us\.json/m },
  // B-144: the rules for mods that require Stint, on the stand-in (FIXTURE_MOD), and the rules changed with them.
  { rule: '2 a Stint dependent names Stint outside its api', mod: 'stintuser', add: [J('dev.acemagex.stintuser', 'Inside', 'final class Inside {\n    static Class<?> core() { return dev.acemagex.stint.Stint.class; }\n}')], expect: /^stintuser: dev\/acemagex\/stintuser\/Inside\.class: names dev\/acemagex\/stint\/Stint, another suite mod outside heddle's api package and stint's api package/m },
  { rule: '2 a Stint dependent names another system mod', mod: 'stintuser', add: [J('dev.acemagex.stintuser', 'Cross', 'final class Cross {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.knack.api.KnackApi"); }\n}')], expect: /^stintuser: dev\/acemagex\/stintuser\/Cross\.class: names dev\.acemagex\.knack\.api, another suite mod outside heddle's api package and stint's api package/m },
  { rule: '2 Qualia requires Stint (not allowed for it)', mod: 'qualia', toml: '\n[[dependencies.${mod_id}]]\nmodId="stint"\ntype="required"\nversionRange="[0.1,)"\nordering="AFTER"\nside="BOTH"\n', expect: /^qualia: mods\.toml declares a dependency on the suite mod stint: qualia may depend only on heddle, as required/m },
  { rule: '2 Stint requires Helve (not allowed for it)', mod: 'stint', toml: '\n[[dependencies.${mod_id}]]\nmodId="helve"\ntype="required"\nversionRange="[0.1,)"\nordering="AFTER"\nside="BOTH"\n', expect: /^stint: mods\.toml declares a dependency on the suite mod helve: stint may depend only on heddle, as required/m },
  { rule: '2 an outside mod required without an allowance', mod: 'knack', toml: '\n[[dependencies.${mod_id}]]\nmodId="ldlib2"\ntype="required"\nversionRange="[2.0,)"\nordering="NONE"\nside="BOTH"\n', expect: /^knack: mods\.toml requires ldlib2, which is not one of its declared dependencies/m },
  { rule: '2 an optional suite mod named outside its compat package', mod: 'stintuser', add: [J('dev.acemagex.stintuser', 'Loose', 'final class Loose {\n    static Class<?> uses() { return dev.acemagex.qualia.api.QualiaApi.class; }\n}')], expect: /^stintuser: dev\/acemagex\/stintuser\/Loose\.class: names dev\/acemagex\/qualia\/api, another suite mod outside heddle's api package and stint's api package and qualia's from compat\/qualia\/$/m },
  { rule: '2 an optional suite mod named outside its api', mod: 'stintuser', add: [J('dev.acemagex.stintuser.compat.qualia', 'Core', 'final class Core {\n    static Object find() throws Exception { return Class.forName("dev.acemagex.qualia.QualiaCore"); }\n}')], expect: /^stintuser: dev\/acemagex\/stintuser\/compat\/qualia\/Core\.class: names dev\.acemagex\.qualia\.QualiaCore, another suite mod outside/m },
  // B-155: the range is worked out from the workspace's own Stint (the next minor above it), never written as a
  // number: a fixed [0.2,) stopped biting once Stint reached 0.2.0 (B-149). staleRangeMutants checks it before a build.
  { rule: '2 a version range the workspace does not satisfy', mod: 'stintuser', replace: ['templates/META-INF/neoforge.mods.toml', 'modId="stint"\ntype="required"\nversionRange="[0.1,)"', (v) => `modId="stint"\ntype="required"\nversionRange="${rangeAbove(v.stint)}"`], expect: /^stintuser: mods\.toml requires stint \[\d+\.\d+,\), which the workspace's stint \d+\.\d+\.\d+(-\S+)? does not satisfy/m },
  { rule: '4 common code names another mod\'s api.client (Stint\'s)', mod: 'stintuser', add: [J('dev.acemagex.stintuser', 'Hud', 'final class Hud {\n    static Class<?> records() { return dev.acemagex.stint.api.client.ClientRecords.class; }\n}')], expect: /^stintuser: dev\/acemagex\/stintuser\/Hud\.class: common code names dev\/acemagex\/stint\/api\/client\/ClientRecords, in stint's api\.client package/m },
  { rule: '4 common code names another mod\'s api.client (Heddle\'s, from Knack)', mod: 'knack', add: [J('dev.acemagex.knack', 'Cues', 'final class Cues {\n    static Class<?> cues() { return dev.acemagex.heddle.api.client.BlockCues.class; }\n}')], expect: /^knack: dev\/acemagex\/knack\/Cues\.class: common code names dev\/acemagex\/heddle\/api\/client\/BlockCues, in heddle's api\.client package/m },
  // B-161: the schemas and typings each jar carries, one breach for each way its copy can go wrong. The first two
  // change the build in the copy (a mod's build.gradle), as a stale or partial build would, since the source alone
  // can't make the jar and its source disagree. Gradle matches exclude and filesMatching against a file's path in its
  // source folder (typings/heddle.d.ts is "heddle.d.ts"), not its path in the jar: patterns written as jar paths
  // matched nothing and both mutants missed (first run on the branch).
  { rule: 'shipped: a jar lacks its typings', mod: 'heddle', gradle: "\ntasks.named('processResources', ProcessResources) { exclude '**/heddle.d.ts' }\n", expect: /^heddle: META-INF\/heddle\/typings\/heddle\.d\.ts: missing from the jar \(its source is suite\/heddle\/typings\/heddle\.d\.ts\)/m },
  { rule: 'shipped: a jar carries a stale schema', mod: 'qualia', gradle: "\ntasks.named('processResources', ProcessResources) { filesMatching('**/quale.schema.json') { filter { line -> line + ' ' } } }\n", expect: /^qualia: META-INF\/qualia\/schemas\/quale\.schema\.json: differs from its source suite\/qualia\/schemas\/quale\.schema\.json/m },
  { rule: 'shipped: a jar carries a schema with no source', mod: 'stint', resource: ['META-INF/stint/schemas/stray.schema.json', '{}\n'], expect: /^stint: META-INF\/stint\/schemas\/stray\.schema\.json: in the jar with no source under suite\/stint\//m },
  // B-169, rule 8 (tools/suite-world.js), on the stand-in: a second mark with no row, a mark naming no
  // value of its schema (one kinds.json for the three), and a fault whose "from" no longer matches its file.
  { rule: 'world: a marked key no row watches', mod: 'stintuser', file: [['stintuser/schemas/kinds.json', STINTUSER_KINDS(['mode=hop', 'steps.settings.height', 'size', 'mode=jump', 'steps.settings.depth', 'steps.settings.sound'])]], expect: /^stintuser: world: stintuser_thing\.size is marked, and no server row watches it/m },
  { rule: 'world: a mark that names no value of its schema', mod: 'stintuser', shares: 'world: a marked key no row watches', expect: /^stintuser: world: stintuser_thing\.mode=jump: "jump" is not one of thing\.schema\.json's values for "mode"/m },
  { rule: 'world: a fault whose text is gone from its file', mod: 'stintuser', file: [['stintuser/testing/world-faults.json', `${JSON.stringify(STINTUSER_FAULTS('public StintUser() { /* gone */ }', 'dims'), null, 2)}\n`]], expect: /^stintuser: world: fault "the thing never hops": its "from" text is in suite\/stintuser\/src\/main\/java\/dev\/acemagex\/stintuser\/StintUser\.java 0 times, not once/m },
  // B-179: a path to a nested setting, a behaviour with no data key, and a fault on a test-world row, on the stand-in
  // (the kinds.json and world-faults.json of the mutants above, and one behaviours.json for the three behaviour ones).
  { rule: 'world: a path mark that reaches no setting', mod: 'stintuser', shares: 'world: a marked key no row watches', expect: /^stintuser: world: stintuser_thing\.steps\.settings\.depth: thing\.schema\.json has no property path "steps\.settings\.depth" \(nothing named "depth" under "steps\.settings"\)/m },
  { rule: 'world: a path mark naming settings of several step types', mod: 'stintuser', shares: 'world: a marked key no row watches', expect: /^stintuser: world: stintuser_thing\.steps\.settings\.sound: "steps\.settings\.sound" in thing\.schema\.json names 2 different settings \(in \$defs\.hop, \$defs\.jump\)/m },
  { rule: 'world: a behaviour no row watches', mod: 'stintuser', file: [['stintuser/testing/behaviours.json', STINTUSER_BEHAVIOURS([STINTUSER_GLOWS, { name: 'thing-sings', says: 'a thing plays a tune', file: STINTUSER_JAVA }, { name: 'thing-moved', says: 'a thing that moved', file: 'stintuser/src/main/java/dev/acemagex/stintuser/Gone.java' }])]], expect: /^stintuser: world: stintuser\/thing-sings is marked, and no server row watches it/m },
  { rule: 'world: a behaviour whose code is gone', mod: 'stintuser', shares: 'world: a behaviour no row watches', expect: /^stintuser: world: suite\/stintuser\/testing\/behaviours\.json: behaviour "thing-moved": its file suite\/stintuser\/src\/main\/java\/dev\/acemagex\/stintuser\/Gone\.java is missing/m },
  { rule: 'world: a test-world fault whose row is gone from its test', mod: 'stintuser', shares: 'world: a fault whose text is gone from its file', expect: /^stintuser: world: fault "the thing never glows": "dims" is not a row of test ZZ1/m },
  // B-169, the table's notInstalled (install leaves the mod out): it must give a reason.
  { rule: 'table: notInstalled without a reason', mod: 'stintuser', entry: { notInstalled: '' }, expect: /^suite: tools\/suite\.js's entry for stintuser has notInstalled without a reason/m },
  // The licence: every mod's is the suite's but for one that says its own, and that one brings the text (Gobo).
  { rule: 'licence: another than the suite\'s, unsaid', mod: 'lode', replace: ['templates/META-INF/neoforge.mods.toml', 'license="${mod_license}"', 'license="GPL-3.0-only"'], expect: /^lode: mods\.toml carries the licence GPL-3\.0-only, and the suite is MIT/m },
  { rule: 'licence: its own without the text', mod: 'gobo', gradle: "\ntasks.named('jar', Jar) { exclude '**/LICENSE' }\n", expect: /^gobo: no META-INF\/LICENSE with the text of its own licence, GPL-3\.0-only/m },
  { rule: 'layout: a mod folder outside settings.gradle and the table', mod: 'heddle', file: [['strayfolder/gradle.properties', 'mod_id=strayfolder\n']], expect: /^suite: suite\/strayfolder (holds a gradle\.properties but is not included in suite\/settings\.gradle|is a mod's folder with no entry in SUITE_MODS)/m },
];

// A stand-in for a mod that requires Stint (B-144), added to the mutants' copy only, since no such mod is built yet
// (the garden will be the first): it names Heddle's and Stint's api packages, and Stint's api.client from its client
// package, all allowed, so a clean copy proves the allowance and the breaches below prove its limits. Its ID is no
// suite mod's, and it never leaves the copy.
const FIXTURE_TOML = `modLoader="javafml"
loaderVersion="\${loader_version_range}"
license="\${mod_license}"

[[mods]]
modId="\${mod_id}"
version="\${mod_version}"
displayName="\${mod_name}"
authors="\${mod_authors}"
description='''\${mod_description}'''

[[dependencies.\${mod_id}]]
modId="neoforge"
type="required"
versionRange="[21.1.265,)"
ordering="NONE"
side="BOTH"

[[dependencies.\${mod_id}]]
modId="minecraft"
type="required"
versionRange="\${minecraft_version_range}"
ordering="NONE"
side="BOTH"

[[dependencies.\${mod_id}]]
modId="heddle"
type="required"
versionRange="[0.10,)"
ordering="AFTER"
side="BOTH"

[[dependencies.\${mod_id}]]
modId="stint"
type="required"
versionRange="[0.1,)"
ordering="AFTER"
side="BOTH"

[[dependencies.\${mod_id}]]
modId="qualia"
type="optional"
versionRange="[0.1,)"
ordering="AFTER"
side="BOTH"
`;
const FIXTURE_MOD = {
  mod: { id: 'stintuser', name: 'Stint User', requires: ['heddle', 'stint'], optional: { qualia: ['dev/acemagex/qualia/api/'] } },
  files: [
    ['stintuser/gradle.properties', 'mod_id=stintuser\nmod_name=Stint User\nmod_version=0.1.0\nmod_description=A stand-in for a mod that requires Stint, made by tools/suite.js mutants only.\n'],
    ['stintuser/build.gradle', 'dependencies {\n    implementation project(\':heddle\')\n    implementation project(\':stint\')\n    compileOnly project(\':qualia\')\n}\n'],
    ['stintuser/src/main/templates/META-INF/neoforge.mods.toml', FIXTURE_TOML],
    ['stintuser/src/main/java/dev/acemagex/stintuser/api/package-info.java', 'package dev.acemagex.stintuser.api;\n'],
    ['stintuser/src/main/java/dev/acemagex/stintuser/StintUser.java', 'package dev.acemagex.stintuser;\n\n@net.neoforged.fml.common.Mod("stintuser")\npublic final class StintUser {\n    public StintUser() {}\n\n    static Class<?> uses() { return dev.acemagex.stint.api.StintApi.class; }\n\n    static Class<?> alsoUses() { return dev.acemagex.heddle.api.HeddleApi.class; }\n\n    static int height() { return 2; }\n\n    static boolean glows() { return true; }\n}\n'],
    // B-169, rule 8: behaviours acted on in the world, marked, watched by a row and broken by a fault, all clean (B-179:
    // a nested step setting, and a behaviour with no data key watched by a test-world row); the rule's mutants below
    // break each part in the copy.
    ['stintuser/schemas/kinds.json', STINTUSER_KINDS(['mode=hop', 'steps.settings.height'])],
    ['stintuser/schemas/thing.schema.json', `${JSON.stringify(STINTUSER_SCHEMA, null, 2)}\n`],
    ['stintuser/testing/behaviours.json', STINTUSER_BEHAVIOURS([STINTUSER_GLOWS])],
    ['stintuser/testing/rows.json', `${JSON.stringify([{ id: 'thing-hops', watches: ['stintuser_thing.mode=hop'], cmd: 'say hop', waitFor: 'hop' }, { id: 'thing-height', watches: ['stintuser_thing.steps.settings.height'], cmd: 'say height', waitFor: 'height' }], null, 2)}\n`],
    ['stintuser/testing/world-faults.json', `${JSON.stringify(STINTUSER_FAULTS('public StintUser() {}'), null, 2)}\n`],
    // An optional suite mod, named from its own compat folder: allowed (rule 2).
    ['stintuser/src/main/java/dev/acemagex/stintuser/compat/qualia/Values.java', 'package dev.acemagex.stintuser.compat.qualia;\n\nfinal class Values {\n    static Class<?> uses() { return dev.acemagex.qualia.api.QualiaApi.class; }\n}\n'],
    ['stintuser/src/main/java/dev/acemagex/stintuser/client/Draws.java', 'package dev.acemagex.stintuser.client;\n\npublic final class Draws {\n    static Class<?> records() { return dev.acemagex.stint.api.client.ClientRecords.class; }\n}\n'],
  ],
};

// What the mods' build files read outside suite/, from the repository's root: a copy of suite/ gets it beside it, in the
// same place. test-suite.js holds this list against the build files.
const BESIDE_SUITE = ['prototypes/gases/traces/data', 'minecraft/kubejs/data'];

// Copies suite/ into dir without suite/spike/ and build output (the mutants' copy, and each world fault's, B-169), and
// BESIDE_SUITE next to dir. A folder missing there is left out: the test that reads it then fails or is skipped, and says so.
function copySuite(suiteDir, dir) {
  const beside = path.resolve(dir, '..');
  if ([tempRoot(), path.resolve(os.tmpdir())].includes(beside)) throw new Error(`copySuite: ${dir} needs a folder of its own around it, because ${BESIDE_SUITE.join(', ')} goes next to it`);
  const skip = new Set(['build', '.gradle', 'run']);
  const spike = path.join(suiteDir, 'spike');
  // Build output sits at the suite's top or a mod's top (suite/build, suite/<mod>/run): skipped only there, so a Java
  // package of the same name (Knack's dev/acemagex/knack/run/) is copied (B-124).
  const outputAt = (src) => skip.has(path.basename(src)) && path.relative(suiteDir, src).split(path.sep).length <= 2;
  fs.cpSync(suiteDir, dir, { recursive: true, filter: (src) => path.resolve(src) !== spike && !outputAt(src) });
  for (const rel of BESIDE_SUITE) {
    const from = path.resolve(suiteDir, '..', rel);
    const to = path.join(beside, rel);
    if (from !== to && fs.existsSync(from)) fs.cpSync(from, to, { recursive: true });
  }
}

// Copies suite/ (without suite/spike/ and build output) into dir, adds the stand-in mod, and applies every mutant.
function makeMutantCopy(suiteDir, dir) {
  copySuite(suiteDir, dir);
  const writeIn = (rel, text) => {
    const f = path.join(dir, ...rel.split('/'));
    fs.mkdirSync(path.dirname(f), { recursive: true });
    fs.writeFileSync(f, text);
  };
  for (const [rel, text] of FIXTURE_MOD.files) writeIn(rel, text);
  const settings = path.join(dir, 'settings.gradle');
  fs.appendFileSync(settings, `\ninclude '${FIXTURE_MOD.mod.id}'\n`);
  // The copy's own versions, for a replacement worked out from them (B-155).
  const versions = workspaceVersions(dir);
  for (const m of MUTANTS) {
    const base = path.join(dir, m.mod, 'src', 'main');
    // A file anywhere in the copy (B-144: a stray mod folder for the layout rule).
    for (const [rel, text] of m.file || []) writeIn(rel, text);
    for (const [rel, text] of m.add || []) {
      fs.mkdirSync(path.dirname(path.join(base, 'java', rel)), { recursive: true });
      fs.writeFileSync(path.join(base, 'java', rel), text);
    }
    if (m.drop) {
      const f = path.join(base, 'java', m.drop);
      if (!fs.existsSync(f)) throw new Error(`mutant "${m.rule}": ${m.drop} is not in the copy`);
      fs.rmSync(f);
    }
    if (m.resource) {
      const f = path.join(base, 'resources', m.resource[0]);
      fs.mkdirSync(path.dirname(f), { recursive: true });
      fs.writeFileSync(f, m.resource[1]);
    }
    // A change to the mod's own build in the copy (B-161: a jar whose shipped copy is missing or stale).
    if (m.gradle) fs.appendFileSync(path.join(dir, m.mod, 'build.gradle'), m.gradle);
    if (m.toml) fs.appendFileSync(path.join(base, 'templates', 'META-INF', 'neoforge.mods.toml'), m.toml);
    if (m.replace) {
      const [rel, from] = m.replace;
      const to = replaceText(m, versions);
      // Relative to src/main/java, or to src/main for a template or a resource (B-144: a version range in mods.toml).
      const f = /^(templates|resources)\//.test(rel) ? path.join(base, ...rel.split('/')) : path.join(base, 'java', rel);
      const text = fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : '';
      if (text.split(from).length !== 2) throw new Error(`mutant "${m.rule}": "${from}" is not in ${rel} exactly once`);
      fs.writeFileSync(f, text.split(from).join(to));
    }
  }
}

function mutants(opts) {
  const base = tempDir('suite-mutants-');
  const dir = path.join(base, 'suite');
  // The test-world tests rule 8 reads, with the stand-in's own (B-179): a copy, so the pack's folder is never written.
  const testsDir = tempDir('suite-mutants-tests-');
  try {
    fs.cpSync(TEST_WORLD_TESTS, testsDir, { recursive: true });
    fs.writeFileSync(path.join(testsDir, 'zz1_stintuser.js'), STINTUSER_TEST);
    // A version-range mutant the workspace already satisfies would only show as MISSED after the build (B-155).
    const stale = staleRangeMutants(MUTANTS, workspaceVersions(path.join(ROOT, 'suite')));
    if (stale.length) throw Object.assign(new Error(`stale version-range mutant(s):\n${stale.join('\n')}`), { exit: 1 });
    makeMutantCopy(path.join(ROOT, 'suite'), dir);
    console.log(`suite mutants: ${MUTANTS.length} breaches applied to a copy in ${dir}, with the stand-in mod ${FIXTURE_MOD.mod.id}`);
    // A mutant's "entry" changes its mod's table entry for this run (B-169: the notInstalled rule).
    const mods = [...SUITE_MODS, FIXTURE_MOD.mod].map((m) => Object.assign({}, m, ...MUTANTS.filter((x) => x.entry && x.mod === m.id).map((x) => x.entry)));
    // Without the plain tests: the check must catch each breach, some of the tests catch one too (Cantrip's LangTest a word
    // with no text, another Instinct naming another mod), and a failed build has no jars for the rules to read.
    const { jars } = build(opts, dir, null, mods, { tests: false });
    const problems = checkJars(jars, null, dir, mods, testsDir);
    const text = problems.join('\n');
    let missed = 0;
    for (const m of MUTANTS) {
      const hit = m.expect.test(text);
      if (!hit) missed++;
      console.log(`${hit ? 'BITES ' : 'MISSED'} rule ${m.rule}`);
    }
    // Every problem must come from a mutant: an unexplained one means the clean build itself breaks a rule.
    const stray = problems.filter((p) => !MUTANTS.some((m) => m.expect.test(p)));
    for (const p of stray) console.log(`EXTRA  ${p}`);
    if (missed || stray.length) throw Object.assign(new Error(`${missed} rule(s) did not bite, ${stray.length} unexpected problem(s)`), { exit: 1 });
    console.log(`suite mutants: OK, each of the ${MUTANTS.length} breaches failed the check with its own problem`);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
    fs.rmSync(testsDir, { recursive: true, force: true });
  }
}

// ---------- server runs ----------

function server(opts) {
  const main = mainFolder();
  const stamp = sourceTree();
  const jars = SUITE_MODS.map((m) => ({ mod: m, ...builtJar(path.join(ROOT, 'suite'), m) }));
  for (const j of jars) {
    if (!fs.existsSync(j.file)) throw new Error(`${path.relative(ROOT, j.file)} is not built: run node tools/suite.js check first`);
    if (jarStamp(fs.readFileSync(j.file)) !== stamp) throw new Error(`${path.basename(j.file)} was not built from suite/ as it is now: run node tools/suite.js check first`);
  }
  runServer(opts, main, jars);
  console.log(`suite: every suite mod loaded on the ${opts.bare ? 'bare ' : ''}dedicated server and every check passed`);
  // B-114 (B5): the library alone too, so the suite's own checks show Heddle starting with no feature mod beside it
  // ("every suite mod works in any combination" with Heddle); the round's Fable review ran this by hand. B-124: and
  // Heddle with each feature mod alone, so a feature mod is shown to load without the others (Knack without Qualia).
  if (opts.bare) {
    runServer(opts, main, jars.filter((j) => j.mod.id === LIBRARY));
    console.log(`suite: ${LIBRARY} alone loaded on the bare dedicated server and every check passed`);
    // B-144: each mod with everything it requires and nothing else (a mod requiring Stint gets Heddle and Stint).
    for (const j of jars.filter((x) => x.mod.id !== LIBRARY)) {
      const need = withRequirements(j.mod, SUITE_MODS).map((m) => m.id);
      runServer(opts, main, jars.filter((x) => need.includes(x.mod.id)));
      console.log(`suite: ${j.mod.id} with what it requires (${need.filter((id) => id !== j.mod.id).join(', ')}) loaded alone on the bare dedicated server and every check passed`);
    }
  }
}

/** One headless run with these built jars; requires each one's "<Name> <version> loaded" line and a clean report. */
function runServer(opts, main, jars) {
  const args = serverArgs(opts, main, jars);
  console.log(`suite: node ${args.slice(0).map((a) => (/\s/.test(a) ? `"${a}"` : a)).join(' ')}`);
  const r = spawnSync(process.execPath, args, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1 << 28, stdio: ['ignore', 'pipe', 'inherit'] });
  process.stdout.write(r.stdout || '');
  if (r.status === GAVE_UP) throw Object.assign(new Error('the server got no slot in time\nGAVE UP: this server never ran (its own line is above)'), { exit: GAVE_UP });
  const m = /console output: (.+)$/m.exec(r.stdout || '');
  if (!m) throw new Error(`headless-test.js wrote no console log (exit ${r.status})`);
  const log = fs.readFileSync(m[1].trim(), 'utf8');
  const missing = [];
  for (const j of jars) {
    const line = `${j.mod.name} ${j.props.mod_version} loaded`;
    const found = log.split(/\r?\n/).find((l) => l.includes(line));
    if (found) console.log(`suite: ${found.trim()}`);
    else missing.push(line);
  }
  if (missing.length) throw Object.assign(new Error(`not in the server log: ${missing.map((l) => `"${l}"`).join(', ')}`), { exit: 1 });
  if (r.status !== 0) throw Object.assign(new Error(`the headless run reported failed checks (exit ${r.status}); its report is above`), { exit: 1 });
}

/** headless-test.js's arguments for a run with these built jars (also a world fault's bare run, B-169). */
function serverArgs(opts, main, jars) {
  // Only enabled jars count: a disabled one (.jar.disabled) is not given to the server, so the built jar goes in
  // beside it (a first version stripped .disabled and then read a file that did not exist: Review-fix of 0cd21eb).
  const installed = installedJars(main).map((p) => path.basename(p)).filter((f) => f.endsWith('.jar'));
  const args = [path.join(__dirname, 'headless-test.js'), 'run', '--pack', ROOT, '--mods', path.join(main, 'minecraft', 'mods')];
  if (opts.java) args.push('--java', opts.java);
  if (opts.wait) args.push('--wait', String(opts.wait));
  if (opts.bare) {
    args.push('--bare');
    // An outside mod a mod of this round requires by the author's allowance (B-144, a review of 7baf507e): its
    // installed jar joins the bare round, or FML refuses the missing dependency. (If that mod requires others in turn,
    // the round fails and says so: the allowance's mod is then not one a bare run can show alone.)
    for (const id of [...new Set(jars.flatMap((j) => Object.keys(j.mod.requiresOutside || {})))]) args.push('--extra-mod', installedModJar(id, main));
  }
  // A world fault's test-world run (B-179): the pack's own jar of each of these mods is left out and the given one
  // goes in, whatever the pack holds, so a faulted jar replaces the installed one (as B-178 and B-183 did by hand).
  if (opts.replaceInstalled) {
    for (const j of jars) {
      // by the installed file's exact name: headless-test.js also reads a --drop-mod key as a file-name prefix, so an
      // ID would drop another mod's jar that starts with it (a review of 751f4211)
      for (const f of installed.filter((x) => suiteModOfJar(x).id === j.mod.id)) args.push('--drop-mod', f);
      args.push('--extra-mod', j.file);
    }
    return args;
  }
  // The built jars, unless the pack's mods already hold these same files (installed from this build).
  for (const j of jars) {
    const same = installed.includes(path.basename(j.file)) && fs.readFileSync(path.join(main, 'minecraft', 'mods', path.basename(j.file))).equals(fs.readFileSync(j.file));
    if (opts.bare || !same) {
      if (!opts.bare && installed.some((f) => f.startsWith(`${j.mod.id}-`))) throw new Error(`the main folder's mods hold another ${j.mod.id} jar: install this build first, or remove it`);
      args.push('--extra-mod', j.file);
    }
  }
  return args;
}

// The world faults' run (B-169, rule 8; tools/suite-world.js): each fault alone in one copy of suite/, its console rows on a
// bare server, its test-world rows on the pack's server (B-179).
function worldFaults(opts) {
  // headless-test.js refuses while the game runs, as for `server`.
  world.worldFaults(opts, { ROOT, SUITE_MODS, build, copySuite, serverArgs, mainFolder, withRequirements, installedSuiteIds });
}

// The suite mods whose enabled jar the main folder's mods hold (B-179: a test-world fault's run swaps each).
function installedSuiteIds(main) {
  return installedJars(main).map((p) => path.basename(p)).filter((f) => f.endsWith('.jar')).map((f) => suiteModOfJar(f).id);
}

// ---------- install, remove, status ----------

// A suite mod's jar file name ("heddle-0.1.0.jar"), also disabled; its SUITE_MODS entry or null.
function suiteModOfJar(name) {
  const m = /^([a-z0-9_]+)-\d[^/\\]*\.jar(\.disabled)?$/.exec(name);
  return (m && SUITE_MODS.find((x) => x.id === m[1])) || null;
}

function installedJars(main) {
  const mods = path.join(main, 'minecraft', 'mods');
  return fs.readdirSync(mods).filter((f) => suiteModOfJar(f)).map((f) => path.join(mods, f));
}

function recycle(files) {
  if (!files.length) return;
  const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, 'recycle.ps1'), ...files], { stdio: 'inherit' });
  if (r.status !== 0) throw new Error('recycling failed');
}

const REFERENCE = ['reference/modlist.csv', 'reference/mod-meta.json'];

// Reruns the main folder's modlist.ps1 and mod-meta.ps1. From a task folder, moves their output into it and puts
// the main folder's copies back as committed.
function refreshReference(main) {
  const fromTask = path.resolve(main) !== path.resolve(ROOT);
  for (const script of ['modlist.ps1', 'mod-meta.ps1']) {
    const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(main, 'tools', script)], { cwd: main, stdio: 'inherit' });
    if (r.status !== 0) throw new Error(`${script} failed (exit ${r.status})`);
  }
  if (!fromTask) {
    console.log(`suite: commit ${REFERENCE.join(' and ')} with the change that needed it.`);
    return;
  }
  for (const rel of REFERENCE) {
    fs.copyFileSync(path.join(main, rel), path.join(ROOT, rel));
    const committed = spawnSync('git', ['show', `HEAD:${rel}`], { cwd: main, maxBuffer: 1 << 28 });
    if (committed.status !== 0) throw new Error(`git show HEAD:${rel} failed in ${main}`);
    fs.writeFileSync(path.join(main, rel), committed.stdout);
  }
  console.log(`suite: ${REFERENCE.join(' and ')} regenerated and moved into this task folder (commit them on its branch); the main folder's copies are back as committed until the merge.`);
}

function refuseDirtyReference(main) {
  const dirty = spawnSync('git', ['status', '--porcelain', '--', ...REFERENCE], { cwd: main, encoding: 'utf8' });
  if (dirty.status !== 0) throw new Error('git status failed in the main folder');
  if (path.resolve(main) !== path.resolve(ROOT) && dirty.stdout.trim()) {
    throw new Error(`the main folder has uncommitted changes in ${REFERENCE.join(' or ')} (another session's?): they would be overwritten, so install refuses`);
  }
}

// What install does with the table (B-169): the mods it copies, and the ones it leaves out with their reason
// (notInstalled on the entry: built and checked, not yet cleared for the author's game).
function installPlan(mods = SUITE_MODS) {
  return { install: mods.filter((m) => m.notInstalled === undefined), held: mods.filter((m) => m.notInstalled !== undefined).map((m) => ({ id: m.id, why: m.notInstalled })) };
}

function install() {
  const main = mainFolder();
  refuseIfGameRunning(main);
  refuseDirtyReference(main);
  const stamp = sourceTree();
  // Every jar is checked, a held one too; only the mods the plan installs are copied.
  const plan = installPlan();
  const all = SUITE_MODS.map((m) => ({ mod: m, ...builtJar(path.join(ROOT, 'suite'), m) }));
  const problems = checkJars(all, stamp);
  if (problems.length) throw Object.assign(new Error(`the built jars fail the check (run node tools/suite.js check): ${problems.join('; ')}`), { exit: 1 });
  const jars = all.filter((j) => plan.install.includes(j.mod));
  const old = installedJars(main);
  // A jar the author disabled stays disabled: the new one goes in as .disabled too (as tools/fixes.js does).
  const disabled = new Set(old.filter((p) => p.endsWith('.disabled')).map((p) => path.basename(p).replace(/-\d.*$/, '')));
  // Every old suite jar goes to the Recycle Bin, a held mod's too: it is not to be in the game until cleared.
  recycle(old);
  for (const h of plan.held) console.log(`suite: not installing ${h.id}: ${h.why}`);
  for (const j of jars) {
    const dst = path.join(main, 'minecraft', 'mods', path.basename(j.file) + (disabled.has(j.mod.id) ? '.disabled' : ''));
    fs.copyFileSync(j.file, dst);
    console.log(`suite: installed ${dst}${disabled.has(j.mod.id) ? ' (disabled, as the old jar was)' : ''}`);
  }
  if (old.length) console.log(`suite: recycled ${old.map((p) => path.basename(p)).join(', ')}`);
  refreshReference(main);
}

function remove() {
  const main = mainFolder();
  refuseIfGameRunning(main);
  refuseDirtyReference(main);
  const old = installedJars(main);
  if (!old.length) { console.log('suite: no suite jar installed'); return; }
  recycle(old);
  console.log(`suite: recycled ${old.map((p) => path.basename(p)).join(', ')}`);
  refreshReference(main);
}

function status() {
  const stamp = sourceTree();
  console.log(`suite: source stamp now ${stamp}`);
  for (const m of SUITE_MODS) {
    const { file } = builtJar(path.join(ROOT, 'suite'), m);
    const s = fs.existsSync(file) ? jarStamp(fs.readFileSync(file)) : null;
    console.log(`  ${m.id}: ${fs.existsSync(file) ? `built ${path.basename(file)}, stamp ${s}${s === stamp ? ' (current)' : ' (stale: rebuild)'}` : 'not built'}${m.notInstalled !== undefined ? `; not installed: ${m.notInstalled}` : ''}`);
  }
  const inst = installedJars(mainFolder());
  console.log(`  installed in the main folder: ${inst.length ? inst.map((p) => path.basename(p)).join(', ') : 'none'}`);
}

// What `staves` holds a staff to unless told otherwise: about what the slice's fullest staff does, until the author sets
// the pack's own (the contract, 5.7).
const STAVES = { count: 2000, damage: 750, cast: 200, charges: 18, held: 50, effects: 10, spent: 500 };

function staves(opts) {
  const data = path.resolve(opts.data || path.join(mainFolder(), 'minecraft', 'kubejs', 'data'));
  if (!fs.existsSync(data)) throw new Error(`no folder ${data} (--data names one that holds <namespace>/cantrip/<kind>/...)`);
  const jdk = findJdk(opts.java);
  const out = path.join(ROOT, 'suite', 'cantrip', 'build', 'staves.txt');
  fs.rmSync(out, { force: true });
  const slash = (p) => p.split(path.sep).join('/');
  gradle(jdk, path.join(ROOT, 'suite'), ['-PsourceTree=unstamped', ...compileJarArgs(), `-Pstaves.data=${slash(data)}`, `-Pstaves.out=${slash(out)}`,
    ...Object.keys(STAVES).map((k) => `-Pstaves.${k}=${opts[k] ?? STAVES[k]}`), ':cantrip:staves']);
  if (!fs.existsSync(out)) throw new Error('the run ended and wrote no list');
  console.log(`\nsuite: staves drawn from ${data}\n${fs.readFileSync(out, 'utf8')}`);
}

function parseArgs(argv) {
  const opts = { command: argv[0] };
  if (opts.command === 'gradle') {
    if (argv.length < 2) throw new Error('usage: node tools/suite.js gradle <arguments for gradlew>');
    return { ...opts, args: argv.slice(1) };
  }
  const number = (text, name) => {
    if (!/^[1-9][0-9]{0,6}$/.test(text)) throw new Error(`--${name} takes a whole number from 1, not ${text}`);
    return Number(text);
  };
  for (let i = 1; i < argv.length; i++) {
    if (argv[i] === '--java' && i + 1 < argv.length) opts.java = argv[++i];
    else if (argv[i] === '--no-build' && opts.command === 'check') opts.noBuild = true;
    else if (argv[i] === '--bare' && opts.command === 'server') opts.bare = true;
    else if (argv[i] === '--wait' && opts.command === 'server' && i + 1 < argv.length) opts.wait = number(argv[++i], 'wait');
    // B-169: world-faults --mod <id> (one mod's faults) and --only <name prefix>
    else if (argv[i] === '--mod' && opts.command === 'world-faults' && i + 1 < argv.length) opts.mod = argv[++i];
    else if (argv[i] === '--only' && opts.command === 'world-faults' && i + 1 < argv.length) opts.only = argv[++i];
    // --part <n>/<of>: one of several machines' share; --bare: only the faults whose rows a bare server runs
    else if (argv[i] === '--part' && opts.command === 'world-faults' && i + 1 < argv.length) opts.part = argv[++i];
    else if (argv[i] === '--bare' && opts.command === 'world-faults') opts.bareOnly = true;
    else if (argv[i] === '--rows' && opts.command === 'world-faults') opts.rowsOnly = true;
    else if (argv[i] === '--data' && opts.command === 'staves' && i + 1 < argv.length) opts.data = argv[++i];
    else if (opts.command === 'staves' && argv[i].startsWith('--') && Object.hasOwn(STAVES, argv[i].slice(2)) && i + 1 < argv.length) {
      const name = argv[i].slice(2);
      opts[name] = number(argv[++i], name);
    } else throw new Error(`unknown option ${argv[i]}`);
  }
  if (opts.rowsOnly && (!opts.bareOnly || opts.only || opts.part)) throw new Error('--rows plants no fault: it takes --bare, and neither --only nor --part');
  if (opts.noBuild && opts.java) throw new Error('--no-build builds nothing, so it takes no --java');
  if (!['build', 'check', 'mutants', 'server', 'world-faults', 'staves', 'install', 'remove', 'status', 'stamp'].includes(opts.command)) {
    throw new Error('usage: node tools/suite.js build|check [--no-build]|gradle <arguments>|mutants|server [--bare] [--wait <min>]|world-faults [--mod <id>] [--only <name prefix>] [--part <n>/<of>] [--bare [--rows]]|staves [--data <folder>] [--count|--damage|--cast|--charges|--held|--effects|--spent <n>]|install|remove|status|stamp [--java <JDK folder>]');
  }
  return opts;
}

function main() {
  let opts;
  try {
    opts = parseArgs(process.argv.slice(2));
  } catch (e) {
    console.error(e.message);
    process.exit(2);
  }
  try {
    if (opts.command === 'build' || (opts.command === 'check' && !opts.noBuild)) {
      const code = inSlot(__filename, process.argv.slice(2), `suite.js ${opts.command} in ${ROOT}`);
      if (code !== null) process.exit(code);
    }
    if (opts.command === 'stamp') console.log(sourceTree());
    else ({ build: (o) => build(o), gradle: gradleCommand, check, mutants, server, 'world-faults': worldFaults, staves, install, remove, status })[opts.command](opts);
  } catch (e) {
    console.error(`suite: ${e.message}`);
    process.exit(e.exit || 2);
  }
}

if (require.main === module) main();

module.exports = { SUITE_MODS, SUITE_IDS, SUITE_LIBRARIES, SUITE_OPTIONAL, FIXTURE_MOD, LIBRARY, STAMP_KEY, MUTANTS, parseVersion, parseRange, inRange, rangeProblems, rangeAbove, workspaceVersions, staleRangeMutants, tableProblems, layoutProblems, withRequirements, sourceTree, asBuilt, jarStamp, compileJarArgs, installedModJar, shippedFiles, shippedProblems, readConstantPool, namedClasses, suiteMentions, tomlDependencies, checkModJar, suiteModOfJar, installedJars, makeMutantCopy, copySuite, serverArgs, installPlan, parseArgs, STAVES };
