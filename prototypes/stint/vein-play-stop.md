# The tin vein's play stop

For the author. The pack's two tin veins are now worked through Stint 0.3.0, with your memory game in place of the beat. A
headless server has no screen, so **nothing here has been seen drawn or played with a real mouse**. That is what this stop
is for.

**The question:** by the tenth vein, do you still want to work the next one, and which tier wore better? A "no" sends the
work back.

**Known before you start:** since Lode (B-166) the veins are placed by the pack's own generator, whole: 8 to 48 blocks,
sealed in rock, never touching another, in chunks generated after Lode was installed. Chunks generated before keep the
old veins, where about 3 in 10 are under 8 blocks and **a single-block tin vein (in stone) cannot be finished or mined**
(the memory game needs two blocks showing). So use new chunks ([vein-feature.md](vein-feature.md)).

## The two veins

| | Tier 1: tin vein (in stone) | Tier 2: deepslate tin vein (in deepslate) |
|---|---|---|
| What you do | right-click a vein block, watch blocks flash, click them back in order | right-click, set spikes, watch the line's notches flash, click them back in order, watch the drive |
| You need | nothing: an empty hand works | spikes: at least 3, up to 4 for a large vein |
| You get | one raw tin a block, with Richness and **Recall (working name)** | the same plus **Cut**, and your spikes back |
| How long the sequence is | 3 to 7 flashes by Richness: 3 up to 12, 4 up to 37, 5 up to 62, 6 up to 87, then 7 | the same |

**Recall** is the share of the sequence you got right. **Cut** (rough, fair, clean) is how close your spikes stood to the
faint markers. Spikes: 2 copper ingots above a stick make 4. The vein blocks cannot be broken, by you or by machines.

## A test world (cheats on, about five minutes)

1. Survival world, `/give @s faetouched:spike 16`, take an iron pickaxe (to dig).
2. Stand on flat ground. Make a block of rock under your feet with a vein of 27 blocks inside it (a 3 by 3 by 3 cube; the
   generator's veins are rounder, but a cube plays the same). Keep the minus signs in the numbers:

```
/fill ~-6 ~-12 ~-6 ~6 ~-1 ~6 minecraft:stone
```

```
/fill ~-1 ~-7 ~-1 ~1 ~-5 ~1 faetouched:tin_vein
```

3. Dig down until you see it, and uncover a good part of it.
4. For tier 2, walk a few dozen blocks away and do the same with `minecraft:deepslate` in the first command and
   `faetouched:deepslate_tin_vein` in the second.

The vein feature these steps used before Lode is gone: veins are placed only when a chunk is generated.

## A fresh survival world

Tin veins are new world generation, so use a new world or new chunks. Since Lode they never show in a cave wall or under
water: dig into solid rock to find one.

| Vein | Height | How often |
|---|---|---|
| tin | y 8 to 80 | about one chunk in 6 |
| deepslate tin | y -48 to 0 | about one chunk in 8 |

The loose tin ore is still there beside them. If EMI does not show the spike or its recipe, run `/emiacc reload --force`.

## Step by step

**Tier 1**

1. Uncover at least two blocks of the vein, then right-click one. (With only one showing you are told to uncover more; a
   vein that is only one block has no more, and stays stuck.)
2. Blocks of the vein light up one after another, with a chime. Clicks during this are refused.
3. Left-click the same blocks in the same order. Any face of the right block counts. It is one try: the first wrong click
   ends it.
4. The whole vein comes into your inventory, whatever your score.

**Tier 2**

1. Right-click a vein block with no spikes. You should be told you need one to begin.
2. With spikes, right-click it again. Faint markers show where spikes are best placed.
3. Aim at an open face and right-click to set a spike. Each one leaves your inventory as you set it. **There is no taking
   one back**, and a badly placed spike scores nothing. You need at least three.
4. A plain line joins the spikes. Points along it (the notches) flash one after another; no mark shows where a notch is
   until it flashes. The block under a flashing notch glows faintly, so you can find one on the far side.
5. Left-click those points in the same order, close to each. One try.
6. The spikes drive in, the rock splits, and the ore and your spikes come back.

## What to look at

Work ten veins of both tiers in a row. Do a round with shaders off and one with shaders on. If you have a second player,
do one vein each on the joinable server while the other watches.

- [ ] A right-click starts it, also with Surge or Tempo on the pickaxe.
- [ ] The flashes: can you see and follow them? Is the pace right, and the chime?
- [ ] The markers and spikes: can you tell where to set them? A vein too buried to take three.
- [ ] Clicking notches: is it forgiving enough, or too forgiving?
- [ ] The split: the spikes going in, the particles, the ore coming out.
- [ ] Walk away, or log out, during the answering: the attempt should wait for you, with your answers kept and the flashes
      **not** shown again.
- [ ] The watcher sees your markers, spikes, flashes and answers, and cannot work the vein while you do.
- [ ] The raw tin shows Richness, Recall and (tier 2) Cut. A wrong answer lowers Recall, never the ore.
- [ ] Tempo striking pauses while you work a vein and comes back after.

## Choices for you

| | Choice | How it is now | The other way |
|---|---|---|---|
| 1 | The name of the memory game's quality | "Recall (working name)", a percentage | your name; or three named grades like Cut |
| 2 | Tier 1 and Cut | tier 1 has no spikes, so its raw tin gets **no Cut** | the memory game also sets Cut on tier 1 |
| 3 | The chime at each flash | the game's amethyst chime | another game sound, or yours |
| 4 | How long a sequence gets | 3 to 7 by Richness | longer or shorter, or different per tier |
| 5 | Colours of a flash and of a right or wrong click | white, gold, red | your colours or art |

## Placeholders for you

| What | File |
|---|---|
| The split's particles | `minecraft/kubejs/assets/faetouched/heddle_effects/vein_split.json` (vein-block chips and pale dust). To replace it: make an effect in Photon's editor, save it as `minecraft/kubejs/assets/faetouched/fx/vein_split.fx`, and add `"photon": "faetouched:vein_split"` to this file |
| The words "Richness" and "Recall (working name)" | `minecraft/kubejs/assets/faetouched/lang/en_us.json` |
| The flash sound | `minecraft/kubejs/data/faetouched/stint/sequence/vein/tier1.json` and `tier2.json`, `"sound"` |
| The spike set into the rock | a two-box placeholder model for you to replace: `minecraft/kubejs/assets/faetouched/models/heddle_prop/spike.json` |
| The spike item's and the veins' textures | listed in `minecraft/kubejs/placeholders-faetouched.md` |
| The flash's picture | a plain white square from the game |
| Sounds for the spikes and the drive | none named yet |

The messages Stint shows are Stint's own wording.

## What to tell the plan session

Your answer to the question, "keep" or your other way for choices 1 to 5, and anything that looked wrong (a screenshot
helps).
