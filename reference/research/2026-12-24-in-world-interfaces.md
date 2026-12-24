# In-world interfaces: what works, what failed, and our ring of purchases (2026-12-24)

**The question:** what do the best interfaces in VR and flat games do, which ones failed, and what does that change in [Helve](../../knowledge/gameplay/diegetic-ui/library.md) and the [staff workshop](../../knowledge/gameplay/diegetic-ui/staff-station.md)? The author's open choice comes first.

# The choice: how the garden's rings look

- **A. In the world,** as today: things that stand in the garden, lit like it, with plants around them.
- **B. Flat on the screen:** the ring stays in the middle of the picture, and turning the head moves a white dot.
- **C. In the world, but drawn in front of everything (recommended):** the same ring in the same place as A, aimed at with the crosshair, but no plant or block covers it, and it should stay bright at night (untried).

A and B are built. C has worked in a first trial with a few items and a line of words, not with a ring yet. Until the author answers, A stands. Pictures and reasons: [below](#ring-or-flat-for-purchases).

What NeoForge 1.21.1 already offers is in the [survey of 2026-12-22](2026-12-22-diegetic-ui-survey.md) and isn't repeated here.

**How sure:** **[R]** the page was opened, mostly through a tool that summarises it, so check the wording before quoting. **[S]** only a search result was seen. **[C]** read in our own code. **[I]** our own conclusion. Nearly all measured advice is for headsets. **No test of a ring aimed with a Minecraft-like crosshair was found.**

# In short

1. **Helve's basis is right:** look at a thing, it lights up, press to act. Meta, Apple and Half-Life: Alyx do the same.
2. **The ring in the world is harder to read than it needs to be.** It takes the light of its spot, has nothing behind its icons, and says why a choice is grey only when it is looked at.
3. **Ring or flat has a third answer, and it is the one recommended here:** the ring is a real thing in the world, drawn in front of everything.
4. **Helve makes no sound of its own.** Every guide asks for one when something is chosen or refused.
5. **All our test pictures were taken at noon in clear weather.** Dark and rain are unseen.

# What good ones do

| Subject | What was found | For us |
|---|---|---|
| **Choosing** | Look to aim, a highlight, then a press: [Meta](https://developers.meta.com/vr/documentation/android-apps/gaze-and-hands/) [R], [Apple](https://developer.apple.com/design/human-interface-guidelines/eyes.md) [R]. Alyx's gloves light the target and lock onto it, so a shaking hand can't switch it ([Road to VR](https://www.roadtovr.com/these-details-make-half-life-alyx-unlike-any-other-vr-game-inside-xr-design/)) [R] | Keep. A crosshair also has none of the tired arms and missed holsters below |
| **Size of a target** | At least 1° for a ray and 2° for touch ([Microsoft](https://learn.microsoft.com/en-us/windows/mixed-reality/design/interactable-object)) [R]; about 3° for the eyes (Meta, above) [R]. The area that counts may be larger than the picture ([Meta](https://developers.meta.com/horizon/design/styles_inputs_hit_targets/)) [R] | Our icons are 8° wide and 17° from the middle in the game's view [C]. Large enough even with nine |
| **When words come** | Things that pop up near a looked-at button pull the eye off it (Apple, above) [R]. Owlchemy's speech started whenever a hand passed over something, and talked over itself, until a press was needed ([Unity](https://unity.com/blog/games/developing-for-blindness-low-vision-in-vr-with-cosmonious-high)) [R]. Microsoft waits 150 to 250 ms before it reacts to a look ([gaze](https://learn.microsoft.com/en-us/windows/mixed-reality/design/gaze-and-dwell-eyes)) [R] | Keep Helve's 3 ticks, 150 ms, for parts. In a ring the words come at once [C], which suits a choice made in a second |
| **How much text** | Create shows a label and a hint ([source](https://github.com/Creators-of-Create/Create/tree/mc1.21.1/dev/src/main/java/com/simibubi/create/foundation/blockEntity/behaviour)) [R]. Job Simulator shows food cooking and burning instead of saying it ([Meta](https://developers.meta.com/vr/blog/owlchemy-labs-case-study-lessons-learned-from-job-to-vacation/)) [R] | Keep three lines at most. What can be seen needs no line |
| **Reading it** | On a PC at 1080p at least 18 pixels high ([Xbox 101](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/101)) [R], and a contrast of 4.5 to 1 against the worst background ([Xbox 102](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/102)) [R] | Size is fine from interface size 2 up [I]. Contrast isn't always: see below |
| **Things that cost** | A longer hold for weighty acts, and a separate confirmation for anything that costs money ([Microsoft](https://learn.microsoft.com/en-us/windows/mixed-reality/design/gaze-and-dwell-head)) [R] | Keep the hold for raising a cap and planting a bred seed, and nothing for sale in the middle |
| **Private or shared** | In a study with 32 people, others kept walking into panels they couldn't see. An empty ghost of the panel helped ([paper](https://people.cs.pitt.edu/~muk21/website_files/multi_user_mr/paper.pdf)) [R]. Sea of Thieves shares its maps on purpose, so a crew talks ([MCV](https://mcvuk.com/development-news/when-we-made-sea-of-thieves/)) [R] | The workshop is shared, which is right. A private ring lasts about a second and needs no ghost [I] |

# What failed, and what players complained about

- **Reaching for things on the body.** Boneworks players grab ammunition for a gun and ask for wider zones ([Steam](https://steamcommunity.com/app/823500/discussions/0/3963662449068210745/), one thread) [R]. Our parts sit on blocks, so this doesn't arise.
- **Copying a real motion too closely.** Turning a screwdriver in circles failed in I Expect You To Die; holding it to the screw is enough ([Schell Games](https://schellgames.com/blog/making-great-vr-six-lessons-learned-from-i-expect-you-to-die)) [R].
- **A screen inside a screen.** Fallout 4's wrist computer is cramped and curved ([Kotaku](https://kotaku.com/fallout-4s-user-interface-is-truly-terrible-1743826375)) [R]. The workshop's page of numbers must be as large as the words, not a small picture of a page.
- **ImmersiveMC, the nearest to us:** [an empty box caught clicks](https://github.com/hammy275/immersive-mc/issues/409) meant for the one behind it, [one click placed a whole stack](https://github.com/hammy275/immersive-mc/issues/177), and players [ask for a deliberate press](https://github.com/hammy275/immersive-mc/issues/616) before a box reacts [R].
- **Beautiful but slower.** In a small VR study all six people found the interface in the world more immersive, and the plain one quicker to read ([paper](https://eprints.staffs.ac.uk/9270/1/paper1015_CRC.pdf)) [R].
- **Wheels while time runs on.** GTA V slows time while its weapon wheel is open ([wiki](https://gta.wiki/w/Weapon_Wheel)) [R]. Players say wheels should at least do that ([forum](https://giantbomb.com/forums/radial-menu-210338/how-do-you-feel-about-weapon-wheels-1771617/)) [S]. A shared garden can't, so ours has to be quick.
- **Text in the world with shaders.** Iris [ignores "see through"](https://github.com/IrisShaders/Iris/issues/2415) on the game's text displays, and [name tags turn into black bars](https://github.com/IrisShaders/Iris/issues/3300) with some packs on our game version. Both are open [R]. Helve's words are drawn on the screen and escape this [C].

# Ring or flat for purchases

![The ring in the world, the same with shaders, the flat ring, and a mock-up of the third way](2026-12-24-in-world-interfaces/three-rings.jpg)

*A and B are pictures from Helve's test client, with test items at interface size 3. C is put together from them: nothing draws a ring that way yet. In the real C the game's own crosshair takes the place of the white dot. With shaders it would also look dimmer than here, as in the trial below.*

![Items and words behind stone, leaves and grass, drawn as today and drawn in front, each without and with shaders](2026-12-24-in-world-interfaces/drawn-in-front-trial.jpg)

*The trial of C's drawing, in a real client: the things stand one block behind the stone, the leaves and the grass. Above as today, below drawn in front. Right with shaders (Iris, Complementary Reimagined 5.6.1).*

| | A. In the world | B. Flat on the screen | C. In the world, drawn in front |
|---|---|---|---|
| **State** | Built, today's default | Built (`flattened()`) | Drawing tried, ring not built |
| **Aiming** | The crosshair goes to the choice, as with blocks | The ring stays in the middle of the screen; turning the head moves a white dot, while the garden swings behind it | As A |
| **Among plants** | Icons stand on bare grass; seeds get lost | Dark tile behind each | Dark sheet behind each |
| **Night, shade** | Takes the light of its spot [C] | Always bright | Bright, if the ring is drawn at full light. The trial's things were, but it ran at noon |
| **Shaders** | Colours shift with the pack | Not touched | Words and a chest came out dimmer in the trial, with the leaves faintly showing through. Still readable |
| **What can hide it** | Creatures, and what a mod draws without a block. Blocks only make it come nearer | Nothing | Not stone, leaves or grass. Water, creatures and the player's own hand are untried |
| **A grey choice** | Pale. The ✖ comes only when it is looked at [C] | ✖ always | ✖ always |
| **A price on each** | Needs text in Heddle's scenes, which comes with Heddle 0.25 | Simple | As A |
| **The author's rule** | Kept | Broken for this one act | Kept [I]: it has a place, and the hand reaches for it there. The one unreal thing is that it shows through plants |

**For the world:** the same skill as everything else in the garden, and one rule for all our systems.

**For the screen:** a purchase concerns no place, and health was read better from numbers on the screen, while ammunition was read better on the gun ([study](https://www.yorku.ca/mack/ec2018.html)) [R]. One thesis supposes that the more hurried the play, the more a plain overlay is justified ([Fagerholt and Lorentzon](https://publications.lib.chalmers.se/records/fulltext/111921.pdf)) [R]. Create's value box, the best known in Minecraft, [opens a flat screen](https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/foundation/blockEntity/behaviour/ValueSettingsClient.java) once the button has been held for 5 ticks [R].

**Recommended: C, for both of the garden's rings.** What speaks for the screen is about reading, and what speaks for the world is about aiming. C takes the better half of each. A ring is already one scene of Heddle's with every choice in it [C], so one switch for a whole scene is enough, and its parts still cover each other rightly. The ring no longer has to come nearer when a plant stands in the way.

**What C needs:** three things from Heddle, which would be its version 0.27: the switch, full light as an option, and text in scenes (built in 0.25, not merged yet). Then a small change in Helve.

**Still untried:** a whole ring; water, a creature and the player's own hand in front; night; a second shader pack; VR; what it costs per frame. The dimmer words matter most, because grey and red words are weak already ([contrast](#contrast-of-the-words)).

**Two limits:** with a wide field of view the whole ring gets smaller, so its choices never crowd each other, but prices under them get hard to read [I]. The words beside the ring stay as large as ever, so they carry the price too. And the garden's own row above the crosshair, with the mana in it, lies over the upper choices in all three ways: that row moves, or shows the mana beside the ring.

**If C feels wrong when tried,** take B for purchases and keep A for seeds: a seed belongs to a tile, a purchase to none.

**How many choices:** a study of pen and mouse strokes kept errors under 10% up to eight, with straight up, down, left and right the quickest ([Kurtenbach and Buxton](https://research.autodesk.com/app/uploads/2023/03/the-limits-of-expert.pdf_recyw5wL6ekPqcE4Q.pdf)) [R]. Purchases have 4, 5 or 8. The seed ring may reach 9, and trial F1 already asks about that. **Summoning a seed belongs at the top,** where it always lies on a straight line.

# Contrast of the words

Worked out from the colours, not measured in the game. Below 4.5 is too weak.

| Backing | Behind it | White | Green | Grey | Red |
|---|---|---|---|---|---|
| `0x90`, today | snow | 5.0 | **3.8** | **2.2** | **1.6** |
| `0x90`, today | grass (`#7DA050`) | 10.2 | 7.7 | **4.4** | **3.3** |
| `0xC0` | snow | 10.5 | 7.9 | 4.5 | **3.4** |
| `0xC0` | grass (`#7DA050`) | 15.4 | 11.6 | 6.6 | 4.9 |

Helve writes the reason a choice is grey, and "Hold, then let go", in grey: the weakest words are the ones that explain. Red stays weak on snow, so a red line needs a mark or white words beside it.

# Helve and the workshop against this

| | |
|---|---|
| **Keep** | Look, outline, press. Words beside a part after 150 ms, in front, three lines at most. Nothing moves in an open ring. Letting go picks, and an empty middle picks nothing. A bar for what can't be undone. A shared workshop with one block for each job |
| **Change** | How the ring is drawn (1). Sound (2). The backing (3) |
| **Try** | Night, rain and dusk (4). Whether the workshop needs a thing in the hand to show where it fits before the player looks: a held gem could faintly light every socket within reach (5) |

# Proposals, best first

| | What | Gain | Risk | Effort |
|---|---|---|---|---|
| 1 | **Draw the ring in front** (way C), with a dark sheet behind each choice, ✖ on grey ones, and a price under each | Readable at night and among plants | Medium. Shaders dim it, and the list of untried things is long. A and B stay until the author has compared | Medium in Heddle (0.27), small in Helve; the row above the crosshair is Trellis's |
| 2 | **Three short sounds** in Helve: chosen, refused, bar full. Only the player hears them | An answer without reading; a refusal is noticed while looking elsewhere | Low. Must not cover an owner's own sound, so the owner can turn one off. Final sounds are the author's | Small |
| 3 | **Backing from `0x90` to `0xC0`** | Every explaining word readable, over snow too | Very low: a darker box. Could be a setting | One number |
| 4 | **Interfaces are tried at noon, at night, in rain and at dusk with shaders** | Finds what the pictures so far can't show | None | Small: more lines in the test script |
| 5 | **Faint light on every place that takes the thing in hand,** in the workshop | Shows what can be done without a word | Medium: several outlines may clutter. Try it in the workshop's trial only | Small to medium |

**A trial that settles the ring:** the author buys the same three things in each way, in a running test garden, by day and at night, once with a wide field of view. Count seconds with the ring open, wrong picks, and pests missed meanwhile. This waits for the garden's purchase ring.

# For the author

1. **Purchases:** A in the world, B flat on the screen, or C in the world and drawn in front? Recommended: **C**. Until an answer, the design's default (A) stands, and Heddle 0.27 isn't started.
2. **Seeds the same way as purchases?** A yes, B no. Recommended: **A**.

# What could not be checked

- The ring at night or in rain in the game. That it goes dark is read in Heddle's code (`SceneDraw.light`).
- Dead Space's own design talk is a video and wasn't watched. The inventories of The Long Dark and Prey, and the printer in Astroneer, gave no usable source.
- No study compares a ring aimed by turning the view with one aimed by a cursor, and none compares letting go with clicking.
- Why a studio gave up an interface in the world for a flat one: no first-hand account was found.
- Reddit and Nexus were not searched.
