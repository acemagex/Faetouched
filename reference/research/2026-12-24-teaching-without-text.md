# Teaching without text: the first carving, the first blade, the first garden (2026-12-24)

**The question:** how do games teach by placing things, by light and sound, by failures that cost little, and by watching others? Then the same for three of our own cases: the first carved block, the first blade at the anvil, the first garden.

**How sure:** **[R]** the page was opened, mostly through a tool that summarises it, so check the wording before quoting. **[S]** only a search result was seen. **[C]** read in our own code or data. **[I]** our own conclusion: nobody has watched a new player at any of the three.

# In short

1. **Most of it can be shown, not said.** Five things can't: letting go of the button after the first chip, the hearth's bellows, water before a plant looks dry, mana before the first cross, and the brush. Those need a sight made for them or a few words.
2. **The first failure should cost little or nothing.** For smithing that takes a data file and a blank of its own; for carving it belongs into the code that first makes a workpiece from a log. The author has ruled that a bad smith can lose metal, so an easy first piece is their exception to make (question 1).
3. **The anvil uses the same sparks for a good blow and for burning metal.** Players of Kingdom Come: Deliverance 2 stumble over just that.
4. **The garden asks for eight new things under a nine-minute clock.** It is the hardest of the three to learn, by far.
5. **Friends can learn by watching,** except in the garden: its tool looks the same in all six modes.

# How games teach

| Means | What was found |
|---|---|
| **Placing** | Super Mario Bros. arranges its first screen so that the mushroom is hard to miss ([Iwata Asks](https://iwataasks.nintendo.com/interviews/wii/nsmb/1/4/)) [R]. Super Mario 3D Land takes one idea through four steps: learn it safely, use it, meet a twist, show it ([Nintendo Life](https://www.nintendolife.com/news/2012/04/super_mario_3d_land_director_shares_level_design_inspirations)) [R]. Portal's testers ran past what mattered until a pause, particles and a sound held them there ([commentary](https://theportalwiki.com/wiki/Portal_developer_commentary)) [R] |
| **Light and sound** | Portal lights what matters warmly against cool walls (above) [R]. Colour must never be the only sign ([Xbox 103](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/103)) [R]: 8 to 10% of men see red and green poorly ([guideline](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)) [R] |
| **Cheap failure** | How hard a game feels is the chance of failing times what it costs, says Super Meat Boy's maker ([interview](https://gamedeveloper.com/pc/-i-super-meat-boy-i-s-mcmillen-explains-why-so-hard-)) [R]. Players who failed a little and then won liked a game best, and more so when they blamed themselves ([Juul](https://jesperjuul.net/text/fearoffailing/), a small study) [R] |
| **Watching** | Nintendo recorded its help films calmly and without tricks, so that viewers would think "I can do that" ([Iwata Asks](https://www.nintendo.com/en-gb/Iwata-Asks/Iwata-Asks-New-Super-Mario-Bros-Wii/Volume-3/4-The-Peer-Evaluated-Super-Guide/4-The-Peer-Evaluated-Super-Guide-219590.html)) [R]. What is only copied may not last ([Palmiter](https://deepblue.lib.umich.edu/items/b40cb208-6c5d-477f-be6c-d7c8e7725ae6)) [S], so the watcher should act at once |

**When words are needed.** A test with 45,000 players found that hints during play helped a lot in the one unfamiliar game: 75% more levels finished than with none, and far more than a manual gave. In two games built on familiar ideas they helped neither, and a button for help sometimes did harm ([Andersen and others](https://grail.cs.washington.edu/wp-content/uploads/2015/08/andersen2012tio.pdf), read in full) [R]. Our three crafts are unfamiliar. The maker of Plants vs. Zombies advises about eight words at a time, shown only to players who are doing it wrong ([ten tips](https://gamedeveloper.com/design/gdc-2012-10-tutorial-tips-from-i-plants-vs-zombies-i-creator-george-fan)) [R].

**Where it fails.**
- **A hidden first condition.** A Vintage Story player couldn't knap at all, because nothing showed that a second stone belongs in the hand ([forum](https://www.vintagestory.at/forums/topic/18726-issues-when-knapping-tools/)) [R].
- **A slow, invisible rule.** Animal Crossing's flower breeding was worked out by the community, not by players in their gardens ([GamesRadar](https://www.gamesradar.com/au/animal-crossing-new-horizons-flowers-hybrid-breeding/)) [S].
- **One sign with two meanings.** In Kingdom Come: Deliverance 2 sparks mean a good hit, and too much heat as well; a player reports getting the bad sign for a hit the tutorial had praised ([Steam](https://steamcommunity.com/app/1771300/discussions/0/601895917151374123/?ctp=2)) [S].
- **An opening that teaches only itself.** Factorio's old one taught how to solve the tutorial, not the game ([blog](https://factorio.com/blog/post/fff-241)) [R].

# 1. The first carved block

**Already good** [C]: the shape glows through the wood, an outline shows what the next chip takes, chips come off at once, and everyone near sees the same shape and wood.

| What a new player gets wrong | Why | What shows it |
|---|---|---|
| Thinks the glowing shape is what to cut away | Nothing says "keep this" | **The finished thing stands beside the first log,** the same size and turned the same way |
| Holds the button, as on any tree, and drags into the shape | Minecraft has taught that for years. A held drag cuts wherever it goes | **A shape far from the surface:** a fat, plain first pattern under three or more layers of waste. The first strokes can't touch it |
| Never finds the bigger chips | Carving starts at the smallest chip, one cell [C], and sneak and scroll is invisible. A fat first shape is then slow work | A line once a dozen chips are off: "Sneak and scroll: bigger cut". Not at the start, where the small chip is the safe one |
| Doesn't know why it broke | One chip too deep ruins it at once, with no colour before | The chip that did it stays lit for a second, and the wood cracks from there [I] |

**The first failure is free.** The author's ruling stands: the player may ruin their staff, and no colour warns them. The sequence's `remains` already says what a ruined piece leaves [C]. For a beginner's pattern it can leave the raw log, with `consume: true` so that the ruined piece goes: the shape is lost, the wood isn't. Later patterns leave a broken staff. **This waits for code that isn't written:** nothing in the pack turns a log into a workpiece yet. That code must also choose the sequence for each pattern, and give back the wood that went in, because `remains` names one fixed item.

**The order, by the four steps:** a peg (safe), a club with one narrow neck (use), a shape with a hole or an arm (twist), a staff (show it). The shapes are examples; content is the author's.

**Words that remain:** "Carve down to the glow", once, at the first log.

# 2. The first blade at the anvil

**Already good** [C]: colour, a note that climbs with the heat, a ring for a good blow and a crack for a cold one, a line above the hotbar that says why, and the tooltip.

| What a new player gets wrong | Why | What shows it |
|---|---|---|
| Never finds the bellows | A click on the hearth's **side** pulls them, a click on its top takes the piece. The block shows neither. Left alone, the piece stops at orange, which still works, so nothing seems wrong | **A bellows on the side of the model,** which moves with the pull. Looked at, that side gets an outline of its own |
| Takes burning for a good sign | A good blow and burning metal throw **the same particle,** the game's lava spark (`StrikeStep`, `Cues`) | **A short burst for a good blow; smoke and white flakes, without pause, for burning** |
| Goes on striking after the glow has gone | Yellow to cherry takes about 8 seconds in still air and about 7 blows under the hammer, and the player looks at the blow count | The sound of each good blow already sinks as the metal cools [C]. A test should show whether that is heard. Colour-blind players have only the brightness and the sound |
| Doesn't connect cracks with breaking | The count is a line of text | Cracks that show on the piece, one for each |

**The first failure is free.** A work file says what a lost piece leaves (`leaves`), how many cracks it bears (`crack.limit`) and how many blows it needs [C]. So a beginner's work can ask for 6 blows instead of 18, break at the eighth crack instead of the fourth, and leave its own blank, both when it burns away and when it breaks (`leaves` stands under each). One yellow heat finishes it, and a spoiled one can be tried again at once. The real blade keeps its numbers. Every work needs a blank of its own, so this is one file and two new items. The figures are placeholders.

**Held at the moment that matters.** Like Portal's pause: the first work is best heated with the anvil behind the player and the hearth in front, so the climb from dark to yellow fills the view. That is a matter of how a forge is built, and a found forge in the world can show it.

**Words that remain:** none new. The line above the hotbar already names a mistake as it happens. It also counts every good blow, which draws the eye from the metal: a count on every blow could give way to one when the player looks at the anvil [I].

# 3. The first garden

The four seeds are spent at the start, and the clock runs nine minutes [C]. Before a win the player must:

1. stake a plot by two corners, and offer four different seeds;
2. switch the tool's mode, today by sneaking and using it on the air, later by sneak and scroll;
3. break up the soil, of which only a tenth starts ready;
4. plant;
5. water in time;
6. **harvest for mana: the garden starts with 10, and the easiest cross costs 30;**
7. **use the brush on two grown neighbours that happen to be a pair;**
8. plant the child, and keep it alive until it is grown.

Steps 6 and 7 are the wall. Nothing on the plot hints at either, and the first try at step 7 is refused for lack of mana or because the two make no pair.

| What a new player gets wrong | What shows it |
|---|---|
| Waters too late | The dry plant browns and droops [C]. Better earlier: the soil pales as the water runs down |
| Doesn't harvest, since harvesting sets the plant back | The first harvest sends its mana **flying to the count by the crosshair,** so the number is seen to grow |
| Never tries the brush | **Pollen drifts between any two different grown neighbours.** Any two, pair or not: finding pairs stays the player's part. With the brush in hand it grows stronger |
| Doesn't know which mode is in hand; a friend watching can't tell either | **The tool looks like its mode** in the hand. Today all six modes share one picture [C] |

**A garden that shows how it is done.** Somewhere early in the world lies a small old garden: two grown plants that touch, pollen between them, and beside them a third that is plainly both. Trellis's plants stay in the world as ordinary blocks once no garden holds them [C], so it can be built from the real thing. It can't show that the cross first gives a seed, which the player then plants. It gives away one pair. Whether the author wants that is question 2.

**Time.** A clock over a first lesson works against it: a student study found that having to start over lowered both learning and interest ([paper](https://rd.springer.com/chapter/10.1007/978-3-319-07221-0_48)) [S]. The gentlest answer is more time in tier 1, one number (`timer`) in its file. A lost garden is also cheaper than it seems: its plants stay, and each gives back at least one seed when broken [C]. Nothing says so.

**Words that remain:** "The brush crosses two grown neighbours", once, to a player who has had two for a while and hasn't tried.

# What a friend sees who only watches

| | Carving | Anvil | Garden |
|---|---|---|---|
| The thing being worked | yes, with the guide | yes, with its glow | yes |
| What the hand is doing | the swing | the swing, the hammer | **not which mode** |
| Good or bad | the chip, the ruin | ring or crack | bursts for each change |
| Why | no | no: that line goes to the smith alone | no |

That is nearly enough. With the tool's modes visible, a friend can teach all three crafts by doing them, which suits a pack played by a few friends of very different experience.

# Proposals, best first

| | What | Gain | Risk | Effort |
|---|---|---|---|---|
| 1 | **A beginner's work and a beginner's pattern that forgive:** few blows, many cracks, the raw piece back | Nobody loses material while learning; later pieces keep their teeth | Low. The beginner's piece stays free to practise on forever, so its result must be worth little | Smithing: small, one data file and two items. Carving: part of the code that makes a workpiece |
| 2 | **The gardening tool shows its mode in the hand** | Player and friends see what it does | Low | Small to medium. Six pictures, art by the author. The row by the crosshair shows only the modes that have charges, so brush and fist are seen nowhere today |
| 3 | **Different sparks for a good blow and for burning** | Ends the double meaning | Very low | Small, in Anneal |
| 4 | **Pollen between grown neighbours, and mana that flies to the count** | Shows both hidden steps of the garden | Medium: players may read pollen as "these two are a pair". The refusal then says otherwise | Medium, in Trellis |
| 5 | **A visible bellows on the hearth** | The hidden click becomes a thing to click | Low | Small in code; the model is the author's |

**The test that decides:** one person who hasn't seen the crafts, no explanation, the author only watching. Note where they stop for more than half a minute. Three such places tell more than this page.

# For the author

1. **May a ruined piece give its raw material back?** Your words of 2026-12-22 were that a bad smith can lose metal, so this would be an exception. A for one beginner's carving and one beginner's blade, however often they are made; B for every piece; C never. Recommended: **A**. Giving it back only the first time a player fails would need code.
2. **May an old garden in the world show one pair?** A yes; B show the brush but no child; C no. Recommended: **A**, with the easiest pair.
3. **More time in the first garden?** A leave nine minutes until somebody new has tried; B raise it now. Recommended: **A**.

# What could not be checked

- How long a beginner takes with any of the three. The usual time to win a tier 1 garden comes from scripted gardeners, not people.
- Whether the glow can be told apart with colour-blind eyes: no source on heat colours was found.
- When losing material for good teaches and when it drives players away: no study was found.
- Miyazaki on Dark Souls' bloodstains, and any developer's account of how players learn from each other in Journey, Sea of Thieves or Minecraft.
- Steam threads could be seen in search results only.
