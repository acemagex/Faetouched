# The Prospector's script: the vein stints, their steps, and the words a player reads (writer brief for phase 2b)

> **Shelved, not to be sent (B-133, 2026-12-10).** The author: "Yeah we ain't doin any writing yet. Shelving is right." The vein it describes has since changed: it is tiered, with a sequence per ore, spikes drawn from the inventory, tin in place of copper for testing, no enchantment effects and no smelter, and teaching is put off ([Stint's contract](../../knowledge/archive/apis/suite-stint-legacy.md), "The tiered vein"). Before any run, the brief is rewritten against that page, its reading list and its "what is fixed" brought in line (`suite-first-vein-stint.md` is deprecated), and it goes to a creative run only on the plan session's word.

A brief for a creative writing run (`node tools/agy.js creative writer <this file>`), started by the systems suite's plan session. It is written by the session that planned phase 2b (B-132, 2026-12-10). It gives every piece of context and every rule the script must keep, and leaves the voice, the mood and the inventions to you. Where it says "the author decided", that is fixed; everything else is yours to propose.

## What this is for

Faetouched is a Minecraft 1.21.1 modpack with a fae theme. Its author is building the pack's own mods. Phase 2b builds **Stint**: ore veins that cannot be mined in the ordinary way and are instead worked through a short sequence of hands-on actions, a **stint**, whose result sets the quality of what the vein gives. The mechanism is designed (read the pages below); what it lacks is the **content and the words**: the Prospector's vein stints beyond the first, the steps a player sees and what they are called, and every line of text a player reads while working a vein, including how the newest player is taught.

The gameplan records the author's approval (2026-12-01) that "the rest of the Prospector's script is written just before phase 2b". This is that script.

## Read these first (in the pack's repository)

- `knowledge/archive/apis/suite-stint-legacy.md`: the Stint contract. Above all "The contract" (what a stint, a step, a sequence and the record are), "The play stop", and "The author's choices" (B4 on teaching, B6 on an optional step).
- `knowledge/apis/suite-first-vein-stint.md`: the first vein stint, the one already agreed, as data, with what the exercise found.
- `knowledge/proposals/systems-suite-gameplan.md`: "Ore and the builder", "Stints are resumable", "The lines between the mods".
- `knowledge/proposals/systems-suite.md`: "The author's present direction" and "The author's direction for mining".
- `knowledge/systems/profession-palette.md`, section "## Prospector" (the profession's tiers, machines and techniques), and `knowledge/systems/profession-questlines.md`, section "## Prospector".
- `knowledge/systems/profession-crossings.md`: the Prospector's crossings with the other professions (for flavour and for steps that could touch them later).
- `knowledge/design/vision.md`: the pack's pitch, story and pillars.
- `knowledge/systems/materials.md`: the pack's metals and ores (the "coal-less overworld", copper's place in bronze).

## What is fixed (the author's decisions; keep every one)

- A stint is "a series of tactile actions taken in the world to obtain a resource". The author does not want it called a minigame.
- A stint is made of **steps**. Each step is **open** (the player may leave and come back) or **time-gated** (fails if not met in time), and **required** or **optional**. A sequence is ordered and **ends on a required step**. An optional step stays open to anyone until the next required step resolves, then is skipped for good.
- **Resumable, never redone:** a player may leave during an open step and come back; a step that has resolved stays resolved; anyone may resume another player's stint; a vein's record never expires.
- **Both floors on ore:** loose surface deposits stay normally mineable; and a vein's stint can always be finished with no skill, giving the full count at the lowest grade. So a required step on a vein needs nothing beyond a pickaxe that may mine that ore, and a failure may lower the grade, never the amount.
- **Ore's two qualities:** **Richness** ("richer than ordinary", a whole percentage 0 to 100, from the vein itself, by chance for now) and **Cut** ("how little waste rock came out with the ore", three levels: rough, fair, clean, from how well the stint was played). Do not add a new quality as a fact; you may propose one as an option for the author, marked as such.
- **The first vein stint:** touching the vein with a pickaxe marks it (open); then one steady beat, struck on the face looked at, with a small progress ring on screen (time-gated); six to twelve seconds for an ordinary vein, longer for a big one up to about thirty. Walking away during the beat counts the beats not played as missed. Props placed in the world come later, not in this phase.
- **A knack is not a stint:** knacks (Momentum, Surge, Tempo striking) change how ordinary mining resolves and turn skill into speed; a stint replaces mining on a declared target and turns skill into quality. Stints and knacks must not be confused in the words.

## What the script must cover

1. **The Prospector's vein stints, as sequences of steps,** beyond the first: for the ores and the tiers in the profession palette, what stints a Prospector works, which steps each has, in what order, which are optional, which are open and which time-gated, and **what each optional step adds** (a better Cut, a larger yield, revealing Richness before committing, or something you propose). Keep each required step on ore playable with a plain pickaxe. Name each step the way a player would say it. For each step, a short plain description of what the hands do (a step is a reusable action: strike on a beat, set a wedge, pry, read an instrument; you may invent new ones, described well enough for a programmer to see what it asks of the player).
2. **One optional step for the first vein stint** (the author's choice B6 is still open; the recommendation is one optional open step, for example sounding the vein before working it). Propose one or two, each with what it adds.
3. **Names:** the vein blocks as a player sees them (one per veined ore, starting with copper: for example "Copper Vein"), the step names, the crude smelter that pays for a better grade, and the name of the first quest about veins.
4. **Every line a player reads while working a vein,** as a table of keys and English text. At least:
   - the hint when a player tries to mine a vein block in the ordinary way (it cannot be mined; it must be worked), shown again only now and then;
   - the Jade line on a vein block before it is marked, while it is marked and between steps, and during the beat (what to do next, in a few words);
   - the action-bar lines when a vein is marked, when a step begins, when a step passes or fails, when the beat ends, when the vein is harvested (naming the Cut earned), and when another player is already working the vein;
   - the refusals: no tool that may mine it; a step needs something the player lacks (the reason is given by the game; write the frame around it); too far away;
   - the prompts that teach a newcomer at each step, the first few times only (written so a player who has never seen a vein understands from the game alone what to do);
   - the first quest's title, description and completion text;
   - the tooltip line a graded raw ore shows near its qualities (one short line, if you think it helps), and the smelter's line saying better grades give more metal.
5. **The Prospector's voice in these lines,** if the Prospector speaks at all: whether the texts are neutral instructions, the Prospector's own sayings, or a mix, is yours to propose.

## Criteria

- **The newest player** must understand a vein from the game alone: the hint, the Jade line and the first prompts carry it. The play stop asks "can the newest player get copper?"; every word that teaches serves that.
- **The tenth vein** must still be worth working: the play stop asks "the tenth vein". Variety in the stints across ores and tiers, and optional steps that reward attention, serve that; repetition of the same wording ten times works against it (the prompts stop after the first few veins).
- **Short.** Action-bar and Jade lines fit on one line at the default GUI scale (aim under 45 characters; Jade cuts a line wider than 250 pixels). Hints and prompts: one sentence.
- **Plain about the mechanism, free in flavour:** a player must always be able to tell what to do next, and that leaving an open step loses nothing.
- **No claims the mechanism does not keep:** never say a failure loses ore, that a vein resets or expires, or that a stint is locked to the player who began it.
- **Fae theme as the pack's own pages set it;** voice and mood are yours.
- **No IDs.** Name things in words; the building session turns them into keys and IDs. Where you want a key name, write it as a suggestion.

## The answer's form

One markdown document:

1. A short note on the voice you chose and why.
2. **The stints:** a table per stint (ore or tier, then each step: name, open or time-gated, required or optional, what the hands do, what an optional step adds), with a sentence on what makes each stint feel different.
3. **The first vein's optional step:** one or two proposals.
4. **Names:** a list.
5. **The lines:** a table with a suggested key, where it shows, and the English text.
6. **Questions for the author:** anything you had to assume.

Mark every proposal that would change a fixed rule above as **[needs the author]** rather than writing it as settled.
