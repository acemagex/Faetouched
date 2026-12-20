# How much speed the game can give us (B-229)

**Asked** by the author on 2026-12-17, after reading the explained survey: "I know people have big, complex projects to attempt to fill in these gaps, like C2ME. Am I missing any right now? What could we build to give us the performance freedom we want? I don't want to have to, ya know, reinvent a complicated system that is likely to break everything, but if others have built stable-enough-and-powerful-enough system, that we could maybe patch to be consistent enough for us... That's what I want." Word for word in `reference/research/2026-12-12-author-answers.md`. With it, his note on dense dungeons, answered for Instinct in [the notes file](../2026-12-17-state-tree-survey/12-author-notes.md), notes 2 and 8.

**Files:** [1-server.md](1-server.md), the server's side (creatures, chunks, light, networking); [2-client.md](2-client.md), the players' computers (drawing, memory, clips and IK). Each claim there is marked READ or SAW. Research only: no mod was added, removed or tried.

## The answer in short

- **You are not missing a big, stable system.** The pack already has the stable ones: C2ME for land and chunks, Lithium for the game's own code, ScalableLux for light, ModernFix and FerriteCore for memory, Sodium and ImmediatelyFast for drawing. Every larger project that makes Java Minecraft tick creatures on several cores is, for NeoForge 1.21.1, an alpha that its own authors warn about (Async), or does not support 1.21.1 and crashes with Create (Moonrise).
- **The reason is not effort but the game's shape.** Every mod's code that runs in a creature's tick assumes it is alone. A threading mod can make the game's own data safe, as Async does in 90 places, but not 270 other mods' data. "Patch it until it is consistent for us" would mean auditing Create, Dynamic Trees, KubeJS and every creature mod: the complicated, breaking system you don't want to reinvent, only bigger.
- **What is missing is small and safe:** a few client mods (More Culling, Dynamic FPS, BadOptimizations), one switch in ModernFix that is off, and a profile from spark of the scenes you care about.
- **The freedom you want comes from our own mods being cheap,** which we control: a shared time budget, slower thinking far from players, shared maps, and searches on a worker thread where they read only a copy. That is work in the suite, below.

## Every candidate, with a verdict

Verdicts: **add** (safe, a clear gain), **try** (on a test copy first), **leave** (no gain here), **avoid** (risk greater than gain). Adding or removing a mod is your decision: each "add" and "try" is question 181. He answered on 2026-12-17 that he settles the mods himself, in a revamp of what is in the pack: no session adds or tries one.

| Mod | Side | What it gives | Verdict | Why |
|---|---|---|---|---|
| More Culling | Client | Leaves out hidden faces of leaves, fences and such | **Add** | Stable on this NeoForge; try once with Iris and Create |
| Dynamic FPS | Client | Draws less when the window is behind | **Add** | Safe, small |
| ModernFix's `dynamic_resources` switch | Client (already installed) | Much less memory for models in a pack this size | **Try** | One line in its config; untested here |
| BadOptimizations | Client | Caches light map and sky colour | **Try** | Cheap, little risk |
| GeckolibBetterFPS | Client | GeckoLib's clips some 25% cheaper (its own claim) | **Try**, later | Alpha; needs Sodium 0.8.15; replaces three of GeckoLib's methods, so Tendon must be tried with it |
| Sodium 0.8.15 | Client (update) | A release, where the pack has a beta | **Try** | Needed by the above |
| Ksyxis | Server | Shorter world loads | **Try** | Small |
| Neruina | Server | One crashing creature frozen, not the whole world | **Try** | A safety net, not speed |
| ServerCore | Server | Far creatures tick less, spawning tuned | **Try**, later | Little alone in single player; off by default |
| Let Me Despawn | Server | Item-holding mobs can despawn | **Try** | A small change to play |
| Sodium Extra | Client | More settings | **Leave** unless wanted | Settings, not speed |
| Krypton Reno | Server | Leaner networking | **Leave**; try on the dedicated server | Nothing for single player |
| Flerovium | Client | Faster items, particles, vanilla mobs | **Leave** | Crashes with the Sodium the pack has |
| Noisium, Saturn, TT20, Tritium, Alternate Current, Packet Fixer, NoTick, Does It Tick, VMP | Both | | **Leave** | Covered by what is in, hides lag rather than cures it, or not needed |
| Distant Horizons 3.4.1 | Client | Far land | **Not judged** | Why the pack turned it off was never written down: a question of its own |
| **Async** | Server | Creatures ticked on several cores | **Avoid** | Alpha; freezes and Create reports; unsafe for other mods' code |
| **Moonrise** | Server | Paper's chunk system | **Avoid** | 1.21.1 unsupported; crashes with Create; replaces C2ME and ScalableLux |
| Sepals, HariMT, Create Threaded Trains | Server | | **Avoid** | Crash reports with Lithium; alpha; deadlocks with a Create add-on in the pack |
| Starlight, Canary, Krypton, Voxy, Nvidium, ThreadTweak, Carpet and others | | | **None** for 1.21.1 NeoForge | Nothing to install |

**Found on the side:** C2ME's own config notes that one of its settings (`optimizeStructureWeightSampler`) is incompatible with the Twilight Forest version in the pack, and that C2ME itself turns it off for that reason (`c2me.toml`, its note on that setting, read by the reviewer). Nothing to do.

## What the suite can build itself, cheapest first

| # | What | Where | Cost in sittings | What it gives |
|---|---|---|---|---|
| 1 | **Measure with spark** in the scenes that matter: a dungeon with many creatures, the Leshy's fight, a Create factory. A profile says which mods take the tick | Nothing built: a run on a test server, or your own game with `/spark profiler` | 0.5 | Tells us whether any of the rest is needed, and where |
| 2 | **ModernFix's switch, and the client adds** (his own to do, by his answer to 181) | Config and mods | 0.5, with a test pass | Memory and frames, at once |
| 3 | **A shared time budget in Heddle:** each suite mod asks it for time in a tick; a total cap, a share each, and a command that shows who spent what | Heddle | 1 | No suite mod can make a hitch alone; one place to see the suite's cost |
| 4 | **Slower thinking far from players:** creatures nobody is near decide every 4th tick, and search with a tenth of the budget | Instinct step 7; Cantrip's creatures alike | 0.5 | The largest gain for the least: most of a dungeon is not near anyone |
| 5 | **Shared maps:** one kept map for a dungeon or lair, kept true by block-change notices; one map of arrows for a pack | Instinct steps 8, 11 and 12 | in those steps | Many creatures share the reading of the land |
| 6 | **A worker thread for searches,** reading only those copies, answers returned by question number | Heddle (the pool) and Instinct (its use) | 1 | Only if spark shows searches heavy; with 3 to 5 in place it is a small step |
| 7 | **Mending other mods** where spark finds a hot spot | Faetouched Fixes, case by case | per case | Only for a cause a profile names |

**Order I recommend:** 1, then 2, then 3 and 4 with Instinct's step 7, 5 with its steps, 6 only if measured. **Not recommended:** building our own creature threading, or patching Async or Moonrise for this pack: each is the system you said you don't want to reinvent, and neither is close to safe with Create.

**A threaded creature tick for the suite's own creatures alone** was weighed and set aside: even Instinct's creatures run Cantrip's rules, KubeJS events and Dynamic Trees' felling in their ticks, so they too touch code we do not own.

## Minecraft in Rust

The projects that rebuild Minecraft in Rust (Valence, Pumpkin and the like) are new servers written from nothing: they speak the game's network language, but run none of its Java mods. Create, Dynamic Trees, Twilight Forest and every other mod in the pack would have to be written again for them, and the client would still be Java Minecraft. They are no route for a pack whose content is other people's mods. (From general knowledge; not researched for this report.)

## His questions

Numbered after those in [the notes file](../2026-12-17-state-tree-survey/12-author-notes.md#his-questions-from-177). My pick is first. **The next free number is 183.**

**Answered by him on 2026-12-17,** word for word:

> 181 - I'm working on a bit of a revamp for what is in the pack, so I'll solve this.
> 182 - A, as necessary, not for literally every change or whatever. We will later do some granular profiling to see where we can find more optimizations.

**181. Which speed mods may be tried?**
- **A. More Culling, Dynamic FPS, BadOptimizations and ModernFix's memory switch, on a test copy first, then kept if they hold** (my pick).
- B. A, and also Sodium 0.8.15 with GeckolibBetterFPS (alpha) in the same test.
- C. None for now.

**182. What speed work should the suite do?**
- **A. Measure with spark first; then a shared budget in Heddle and slower thinking far away, inside Instinct's step 7; a worker thread only if the measurement asks for it** (my pick).
- B. Build the worker thread now, before measuring.
- C. Nothing until there are dungeons to measure.
