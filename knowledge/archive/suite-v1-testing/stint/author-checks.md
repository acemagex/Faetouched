# Stint 0.13.0: the cut spreads, the rock is unevenly dark; and 0.12.2's drag while you walk (the newest; one sitting)

In a test world with the test switch on, survival, your usual shaders on, a stack of spikes and an iron pickaxe. Say only what is wrong.

**The wood:** `/stint test carve`.

1. Right-click the wooden block on the left, with the chip size at 1 (sneak and scroll). Hold the attack button on the wood and walk sideways past it once, the mouse still. It leaves a groove one pixel deep, with no deeper holes in it. The same walking the other way, on fresh wood.

**The vein:** `/vein deepslate 25`. Play the memory flashes and set the spikes as before.

2. Right-click the web once with the pickaxe. The dark runs out from where you clicked, both ways, in four steps, all within half a second. Each step throws a few chips and gives a tink, over the stone hit of the click itself.
3. Click quickly along the web, five or six times: every click is taken, and each runs out by itself.
4. Look at the cut rock from close, then walk along it and round a corner. It is darker in some patches than in others, and the patches stay where they are on the rock: they do not swim, flicker or change as you move or click again.

# Stint 0.12.1: the chiselled line, drawn cleanly (one pass)

In a test world, survival, your usual shaders on, a stack of spikes and an iron pickaxe: `/vein deepslate 25`. Play the memory flashes and set the spikes as before. Say only what is wrong.

1. Chisel about half of the web and stop. Look at it from close, from some ten blocks off, along the face and with a corner of the vein in between. Where it is cut there is no pale web left, not at the edges either; the rock there is darker with its own texture showing; nothing comes and goes as you move.
2. Chisel the rest and strike the spikes in. The light takes about five seconds round the web, and leaves it lit.

# Stint 0.11.0: the web chiselled, and the lit finish (played 2026-12-16; its line redrawn in 0.12.1, above)

In a test world, survival, a stack of spikes and an iron pickaxe: `/vein deepslate 25`. Play the memory flashes and set the spikes as before. Say only what is wrong.

1. Right-click the web with the pickaxe: about a block of it goes dark, round where you clicked, with a chip of stone. Go round until all of it is dark.
2. Left-click each spike three times: it sinks a step each time, and after the third its head sits on the face, not in it.
3. After the last strike a light runs round the whole web and leaves it lit.
4. Then the blocks pop one by one, in the order the light took, the web going with them.

If something is missing, `/stint client` says what the game holds of the web and the light.

# Stint 0.1.0: what only a real game shows (and, below, 0.2.0's vein and 0.3.0's memory step)

For the author, after the plan session installs Stint 0.1.0. Stint 0.1.0 draws nothing (that comes with Heddle 0.10.0 and segment 4), so these checks are about the paths a headless server cannot run: a real client's right-click, a second client receiving a record, and the commands. Each takes a few minutes. The test files exist only with the test switch, so start the game (and the joinable server) with `-Dstint.test=true -Dheddle.test=true` in the Java arguments, and remove them afterwards.

## Set-up (both rounds)

1. In a survival world (creative cannot hold a stint's session), place three clay blocks touching each other, and two bedrock blocks touching each other a few blocks away.
2. Keep chat open: every check below reads a line in chat or in `/stint client`.

## Single player

| # | Do | Expect |
|---|---|---|
| 1 | Right-click one clay block with an empty hand or a pickaxe | Nothing visible happens, and `/stint client` lists one record whose `mark` step is `passed` and `open` `pending`, with a richness number. `/stint inspect <a clay block's position>` (as an operator) says the same, with you as its one holder |
| 2 | Right-click a clay block while holding a pickaxe that carries Surge or Tempo | The mark goes first: no knack starts (the clay already has a record, so the click is the stint's) |
| 3 | `/stint complete <a clay block's position>` | The three clay blocks vanish and 12 clay balls reach your inventory; `/stint client` lists nothing. In creative the record waits instead (a creative break drops nothing): switch to survival and right-click a clay block |
| 4 | Right-click a bedrock block, then try to mine it in survival | It cannot be broken (nor can vanilla bedrock). Switch to creative and break it by hand: it breaks (your call C20), and `/stint client` drops the record a moment later |
| 5 | Mark a new clay blob, then `/stint reset <position>` and `/stint inspect <position>` | The record is released, its richness kept; right-clicking it again starts a new stint with the same richness |

## The joinable server, two players

Start it with `node tools/headless-test.js hold` and the same two Java switches (`--jvm-prop stint.test=true --jvm-prop heddle.test=true`), then join with both clients.

| # | Do | Expect |
|---|---|---|
| 6 | Player A marks a clay blob; player B, standing near it, runs `/stint client` | B's client already holds the record (sent as B watches its chunk), A as its one holder |
| 7 | B right-clicks the same blob | B is told that A is working it; nothing changes |
| 8 | A walks more than 8 blocks away (or waits a minute without acting), then B right-clicks again | B takes the session over; `/stint client` on both clients shows B as the holder |
| 9 | B walks out of view distance and back, then runs `/stint client` | The record left B's client while out of range and came back on return |
| 10 | A runs `/stint complete <position>` | Both clients' `/stint client` drop the record at once |

## What to tell the plan session

For each row: as expected, or what happened instead. The game's log holds Stint's lines (`Stint:`), including every stint that ended and why, and, under the test switch, every mark that was refused and why.

# Stint 0.2.0: the vein's mechanics, what only a real game shows

For the author, after the plan session installs Stint 0.2.0 (with Heddle 0.10.0). Everything the vein draws is drawn on your client: the spikes, the ghost, the web, its notches, the cracks, the drive and the split. The headless rows (module V) checked what the server keeps and sends; **nobody has yet seen any of it drawn**, nor pressed a key against it. The pack's own tin veins come with segment 5 (B-146); these checks use the test switch's stand-ins, so start the game (and the joinable server) with `-Dstint.test=true -Dheddle.test=true`, and remove them afterwards.

**The test veins** (made by the test switch): **moss blocks** are a tier-1 vein (mark, a beat of six on the vein, then a test step: finish it with `/stint complete <position>`); **honeycomb blocks** are a tier-2 vein (mark, three spikes, the beat along their web with two notches a gap, the drive and the split); the spike is **pointed dripstone**. Build each vein a few blocks long, on the ground, in survival.

## Single player

| # | Do | Expect |
|---|---|---|
| 11 | Mark a moss vein (right-click) and strike it on the beat with a pickaxe | Heddle's cue keeps time on the face you look at, as Knack's strike does; ordinary mining is held on the vein; the beat ends after six beats; `/stint client` shows `strike=passed` |
| 12 | Mark a honeycomb vein with no dripstone | Told you need 3 and have 0; nothing else happens |
| 13 | With 3 pointed dripstone, mark it again | The 3 leave your inventory. Looking at an exposed face, a faint ghost spike sits at the centre of the quarter you aim at, and follows your aim; on a face against stone, or under the vein, there is none |
| 14 | Right-click a face with the ghost showing | A spike appears and settles into the face over a moment (it starts a little out and sinks into place) |
| 15 | Right-click right next to that spike, then on the face under the vein | Told it is too close; told the face is buried; nothing set. The ghost is dimmer where it would be too close |
| 16 | Right-click the spike you set | It is taken back (told so) |
| 17 | Set all three on faces apart from each other | A thin line (the web) appears over the vein's faces joining the three in a loop, with small marks (notches) along it, and the beat begins |
| 18 | Watch the notches without striking | Each beat, the notch of the beat to come lights up in the cue's colour, keeping time with the beat's sound if any; then dims |
| 19 | Strike the lit notch's block on the beat, and once strike a different block of the vein | A crack appears on the notch at once for a good hit; the stray strike leaves no crack (it counts as missed) |
| 20 | Let the beat end | The three spikes drive in one after another, a fifth of a second apart, then particles burst at each (honeycomb bits and yellow dust: a placeholder) and the vein breaks into your inventory; your 3 dripstone come back |
| 21 | `/heddlecalibrate`, then set `cue_lead_ms` to 100 in `heddle-client.toml`, and repeat 17 to 19 | The lit notch moves earlier with the cue, so it still looks on time to you |
| 22 | Repeat 13 to 20 with your shaders on | The spikes are lit like their neighbours; the web, notches and cracks sit on the faces without flicker; the particles show |

## The joinable server, two players

| # | Do | Expect |
|---|---|---|
| 23 | A marks a honeycomb vein with 3 dripstone and sets the spikes; B watches from nearby | B sees each spike appear and settle, as A does; B sees no ghost and cannot set spikes (B's right-clicks on the vein do nothing) |
| 24 | A strikes the beat | B sees the web, the notches and each crack as A hits; only A sees the lit notch (only A runs the beat) |
| 25 | The drive | B sees the spikes driven in and the split at the same moments; the vein's drops and the spikes go to A |
| 26 | A sets one spike and walks away (more than 8 blocks); B, with no dripstone, marks the vein | B takes it over, sees A's spike, sets the other two from the dripstone A gave up, and finishes; the vein and all 3 dripstone go to B |

## What nobody has checked before you look

- How anything is drawn: the size and pose of a spike (an item model at half size standing on the face), where the ghost sits, the web's width and colour, the notch marks, the lit notch's colour, the crack's look, the particles.
- Whether a press is judged against the notch you see lit: the lit notch follows the cue's clock, and the client accepts a strike at the notch of the beat you aim at or its neighbours, the server deciding which beat it was.
- A press at a vein block that is not near the lit notch, on tier 2: the block may show the start of the mining crack for a moment, which the server cancels (the block is never mined, and the press is not a strike).
- That a right-click on the vein while spikes are being set always sets or takes back a spike (a torch cannot be placed there then).
- The beat's and the drive's sounds: the test veins name none, so they are silent (the pack's files may name sounds).
- Death mid-beat: the beat ends with your session; on a moss vein the stint then waits at its test step; on a pack's tier-1 vein the harvest would go to you as you die (drops at the death spot: choice H, for the plan session).

## What to tell the plan session

For each row: as expected, or what happened instead (a screenshot helps for anything drawn). The answers to the open choices A to I of [the 0.2.0 sketch](api-sketch-0.2.md), section 12, come with the vein's play stop.

# Stint 0.3.0: the memory step and the spikes by data, what only a real game shows

For the author, after the plan session installs Stint 0.3.0 (with Heddle 0.10.0). The memory step's flashes are drawn by each client from a timetable the server sends, so every player sees them at the same moments; the headless rows (V7, V9, V10) checked what the server keeps, judges and sends, and **nobody has yet seen a flash drawn**, nor clicked against one. Start the game (and the joinable server) with `-Dstint.test=true -Dheddle.test=true`, as for 0.2.0.

**The test veins** (made by the test switch): **dried kelp blocks** are a tier-1 vein with the memory step (mark, a sequence of four flashes on the vein's faces, then a test step: finish it with `/stint complete <position>`); **wet sponge** is a tier-2 vein (mark, at least three spikes set one at a time with no taking back, the memory step along their web, six flashes judged within 0.3 blocks of each notch, the drive and the split); the spike is **pointed dripstone**. The moss and honeycomb veins still run 0.2.0's beat, which stays on the shelf.

## Single player

| # | Do | Expect |
|---|---|---|
| 27 | Mark a dried kelp vein | After a second, four flashes, one after another, each a white square on a face of the vein (half a second lit, a short gap); `/stint client` shows the memory step open |
| 28 | Left-click the vein while it is still flashing | Told "Watch first."; nothing counted |
| 28a | Mark a kelp vein and keep the right mouse button held through the flashes | The showing goes on to its end and nothing is counted or repeated |
| 28b | Watch where a flash lights a block from the side, then click that block on another face | Every face of the flashed block you can see lights; a click on any face of it is right |
| 28c | Dig a kelp vein out until only one block shows, and mark it | Told to uncover more of it; nothing starts |
| 29 | Left-click the flashed blocks in order, once each | Each answer marks the face you hit, gold; after the fourth the step passes and the stint waits at its test step |
| 30 | On a second kelp vein, get the second answer wrong | The wrong one marks red and the attempt ends there (one shot); the step passes with the share right, the vein is still harvested at the end |
| 31 | Mark a wet sponge vein with 3 pointed dripstone | Nothing leaves your inventory yet. Faint markers show the ideal places for the spikes |
| 32 | Set a spike on a marker, then one well away from any | One dripstone leaves your inventory with each; the marker you used goes; the far one is set but scores 0 (a badly placed spike) |
| 33 | Right-click a spike you set | Told "There is one there already."; it stays. A right-click anywhere on the vein now sets a spike for good: a misclick costs accuracy |
| 34 | Set the third | The web joins the three; after a second, six flashes along it, each on a notch |
| 35 | Click each flashed notch, close to the mark, in order | Each answer marks where you hit, gold; a click on the right block but a little way off the notch counts wrong (red), and ends the attempt |
| 36 | Let it finish | The drive and the split as in 0.2.0; your 3 dripstone come back |

## The joinable server, two players

| # | Do | Expect |
|---|---|---|
| 37 | A marks a kelp vein; B watches | B sees the same four flashes at the same moments as A, and each of A's answers, gold or red, as A gives it |
| 38 | A sets spikes on a sponge vein; B watches | B sees the ideal markers, each spike as it is set (and the markers taken), the web and the flashes on it; B sees no ghost (only the one setting them aims) |
| 39 | B left-clicks the vein during A's memory step | Nothing happens: only the holder answers |

## What nobody has checked before you look

- How the flashes look: their size, colour and texture (white concrete, a placeholder), their timing (half a second lit, a third of a second dark), and whether four or six are easy or hard to follow.
- How the answer marks and the ideal markers look, and whether the markers help or give too much away.
- The success radius around a notch (0.3 blocks): whether it feels fair to aim at.
- The flash's sound: the test veins name none, so they are silent.
- A vein with more than 64 exposed faces: every block should still answer a click (each block's nearest face gets its click area first).
- Leaving mid-attempt (walking away, logging out, quitting, dying): the attempt stays open with its answers, and the next touch goes on from there without showing the sequence again (the author's R7). Worth trying once mid-showing, to see how it feels to answer from memory after a break.
- On a deepslate tin vein (or a wet sponge test vein), a flashed notch's whole block glows faintly on every face you can see as the notch flashes (the author's R4): check you can tell which block it is from the far side.

## What to tell the plan session

For each row: as expected, or what happened instead (a screenshot helps for anything drawn), and your answers to the open choices in [the 0.3.0 sketch](api-sketch-0.3.md), section 9.

# Stint 0.4.0: the memory step after the first play (B-171)

For the author, after the plan session installs Stint 0.4.0 with the pack's files of this branch.

**A vein to test:** stand where you want it and type `/vein` (a tin vein of 20 blocks), `/vein deepslate`, or `/vein tin 40` (1 to 64 blocks). The vein's lowest block is the block directly above your head; nothing of it is below that. It stands in the air, so you can see nearly all of it (a bigger vein may keep a few blocks inside, up to a dozen in the biggest, surrounded by the others: those never flash, and they still come out with the rest).

| # | Do | Expect |
|---|---|---|
| 40 | `/vein`, then right-click its lowest block | The memory step begins; after a second the flashes play, then pause two seconds, then play again, and again |
| 41 | Watch a pass or two, then left-click the first flashed block | The flashing stops at once; you answer the rest from memory, one attempt as before |
| 42 | Right-click other blocks of the vein during the memory step | Nothing happens and nothing is said (before, "it cannot be shown again now") |
| 43 | Left-click before the first pass has ended | "Watch first." as before |
| 44 | `/vein deepslate 30`, three spikes, the notches | The same looping showing on the web's notches |
| 45 | Begin the memory step, then walk more than 8 blocks off (or wait a minute) without answering, and watch from near the vein | Your session ends, but the attempt stays open (as row 8), so the vein keeps flashing and chiming, pass after pass, for anyone near; it stops only when you take it up again and answer, or the stint ends: say if that is too much |

Since 0.5.0 a mark tints the vein and each flash is outlined (below); a flash may land on any block with an open face, the far side included (your V1 "A").

# Stint 0.5.0: the tint and the flash's outline (B-171)

For the author, after the plan session installs Heddle 0.12.0 and Stint 0.5.0 with the pack's files of this branch. Try each row with your shader pack **on and off**. The colours are placeholders, data in the pack's files (`stint/target/vein/*.json` "reveal", `stint/sequence/vein/*.json` "outline"): the outline gold `0xFFFFC832` at medium width, the tint teal at about 22% (`0x3840D8C8`), the flashed faces white as before. Say which you would change.

| # | Do | Expect |
|---|---|---|
| 46 | `/vein`, then right-click it | From the mark, every open face of the vein has a faint teal wash; the vein looks marked |
| 47 | Dig away a block of stone beside the vein (`/vein` in a hillside, or place stone against it and break it again) | The newly open face of the vein takes the teal at once; a face you cover with a block loses it |
| 48 | Watch the memory step's flashes | Each lit block has white faces inside gold edges; the gold goes when the flash goes dark, in the pause between passes and after your first answer |
| 49 | Stand so a flash lands on the far side of the vein, and on a block behind rock | The gold outline shows through the vein's own blocks and through the rock; you can tell where the flash is without walking round |
| 50 | Put water or glass, and a mob, between you and a flashed block | The gold outline is still seen through them |
| 51 | Set `outline_through = false` in `config/heddle-client.toml` (no restart) | The outline is now hidden by what stands in front of it, like an ordinary block outline; set it back to true. If, with your shader pack on, the outline vanishes or looks wrong when true, say so: that is what the switch is for |
| 52 | Look at both at once | The teal wash and the gold lines can be told apart at a glance |
| 53 | `/vein deepslate`, through the spikes and the drive | The tint stays through every step until the vein is harvested; the point flashes and their faint glow sit over the tint |
| 54 | A tier-1 vein with a beat, if a test file has one: look at a vein block during the beat | The beat's blue, gold and red show clean on the face you look at (the tint leaves that face while the beat runs) |
| 55 | Play with a window 2,560 pixels wide or more | The gold lines are a fixed width (medium, 2.5 pixels); the game's own block outline grows with the window and may look thicker. Say if the gold should be thick |
| 56 | A second player watching (if you can) | They see the tint and the outlines as you do |

# Stint 0.6.0: the veins' play after the second sitting (B-172)

For the author, after the plan session installs Stint 0.6.0 with the pack's files of this branch. Heddle stays 0.12.0. The sounds and colours are placeholders in the two sequence files (`minecraft/kubejs/data/faetouched/stint/sequence/vein/tier1.json` and `tier2.json`), yours to change. Nothing here is the sphere layout or the wrapped web: they wait for your answers 104 and 105 (103 was settled from the vein numbers: nine wrap points, fitted to the vein's box).

| # | Do | Expect |
|---|---|---|
| 57 | `/vein`, right-click it, listen to the showing | Each flash plays a short note block pling, not the amethyst chime. If it is still hard to hear, try `minecraft:block.note_block.harp` or `minecraft:block.note_block.xylophone` as `sound` in `tier1.json` |
| 58 | Watch the flashes | Each fades in, slowly at first and quickly at the end, over the first 60% of its time. The flashes run red, then orange, yellow, green, blue, violet, in order: the first is always red and the last always violet |
| 59 | Watch the outline on each flash | It is in that flash's colour, not gold, so a flash behind rock keeps its place in the order |
| 60 | Answer every flash rightly | Each right answer plays a bell, each a step higher than the last, the last answer too (seven answers climb an octave). A second player watching hears them as well |
| 61 | Answer one wrongly (one shot: it ends the attempt) | No bell for the wrong one |
| 62 | On tier 1, watch each block you get right | It is outlined in gold for under a second. The last one is harvested at once, so it has none |
| 63 | `/vein deepslate`, set the spikes | Each face offers nine spots, not four |
| 64 | Watch the web during the showing | Dots sit along the web, one at every place a flash may land |
| 65 | Watch a flash that lands near a face's edge or corner | It is drawn whole, hanging over the edge, not cut off. Try one on a face that points north, west or down, in a cave and in daylight: as bright as on the other faces |
| 66 | Answer each spot rightly | Each right spot is drawn larger in gold and fades; the last one too, even as the step ends |
| 67 | Look for a far-side flash | The see-through outline (0.5.0) is what shows a flash on the vein's far side. Its block's faint glow shows only on faces turned toward you, under the teal tint. Should the glow go? |
| 68 | A second player joins while you answer | They hear no notes already played, and see no old highlight |
| 69 | At 60 and at 144 frames a second | The fade looks the same |

**The answer note's alternatives** (as `answer_sound.id` in either file): `minecraft:entity.experience_orb.pickup` (the familiar reward), `minecraft:block.note_block.chime`, or `minecraft:block.note_block.bit`. `"step": 1` climbs a semitone at a time.

**Report:** yes or no for each row, and whether the pling, the bell, the fade, the colours, the highlight and the dots are right, or too much or too little. Say whether the dots give too much away.
