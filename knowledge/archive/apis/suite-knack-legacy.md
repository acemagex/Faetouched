---
type: Scripting API
title: Knack, the contract on paper
description: Paper contract for the Knack mod of the systems suite, written before any Knack code (phase 2a, B-122) and revised after an analyst's check against the game's code. What a knack is, the split between a behaviour (Java, in the mod) and a knack (data, the pack's), carriers, tool types with one active slot, the three sources, activation by a right-click the game found nothing to do with, running state kept on the player, cost, the first three behaviours (a ramp, a burst, a timed strike, which the pack declares as Momentum, Surge and Tempo striking) with starting numbers, what is fixed in the formats now, what Heddle must gain first, the segments of phase 2a, the author's answers of 2026-12-08 and three questions the check opened.
tags: [java, knack, mining, architecture]
status: draft
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-14T07:06:24Z }
sources:
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "The third review", "The author's answers", "Shared services", "The lines between the mods", "What 'professions as data' means", "Knacks and equipment", "Build order" and "Decisions")
  - id: suite
    resource: /proposals/systems-suite.md
    title: The systems suite (the author's direction for mining, 2026-11-30, as that page records it)
  - id: components
    resource: /proposals/systems-suite-components.md
    title: The systems suite, components (the five abilities and what is hard in each)
  - id: heddle
    resource: /apis/suite-heddle.md
    title: Heddle, the contract on paper (the registries, the shared services and what 0.6.0 built)
  - id: answers
    resource: /log.md
    title: The knowledge log, 2026-12-08 (the author's answers on phase 2 and on this contract, quoted)
  - id: check
    resource: ../../reference/research/2026-12-08-knack-contract-check.md
    title: The Knack contract's check, what the game really does (an analyst's read of NeoForge 21.1.265's patched sources, 2026-12-08)
---

# Knack, the contract on paper

The first piece of phase 2a of [the gameplan](/proposals/systems-suite-gameplan.md) (backlog B-122).[^plan] It fixes what Knack promises before any of its code is written, as [Qualia's contract](/apis/suite-qualia.md) did for Qualia.

Marks: **[author]** the author's call, with the date; a quotation directly beside the mark is the author's own words from that day, typing included, as [the log](/log.md) keeps them.[^answers] **[plan]** stated in the gameplan, which names who reached it. **[components]** from the components page, which marks its own unverified points.[^components] **[check]** read from the game's code by the analyst's check; nothing in it was run in the game.[^check] A mark covers the sentence it follows. **A sentence with no mark is the session's proposal.**

# What a knack is

- A knack is an ability bound to a tool, a piece of equipment or a player. **[plan]**
- A knack changes how an ordinary action resolves; a stint replaces the ordinary action on a declared target. A knack turns skill into throughput; a stint turns skill into quality. **[plan]**
- Different players should pick different ones: tools "carry abilities that reward a way of using them". **[plan]** The play stop of phase 2a asks exactly that: "Is skill on a pick fun, and is choosing a knack a real choice?" **[plan]**
- The mod holds no content. The author: "their function is to supply behavior and functionality that can be utilized by either KubeJS or a datapack." **[author, 2026-11-30]** So Knack defines no item, no block and no named knack.

# A behaviour and a knack

Two words, kept apart everywhere:

| Word | What it is | Whose |
|---|---|---|
| **Behaviour** | Code: one way a knack can act (speed that builds, a burst, a strike on the beat). A Java type, registered at startup | The mod's, or another Java mod's |
| **Knack** | Data: one behaviour with its settings, a name, a cost and its cues. "Momentum" is a knack | The pack's |

- The pack's data declares Momentum, Surge and the rest from the behaviours the mod supplies. **[components]**
- So the names Momentum, Surge and Tempo striking never appear in the mod, only in the pack's data and in the mod's test files.
- **A behaviour is never a script.** The first draft let a script register one; the check corrected it. The agreed layers keep scripts on the server, "never drawing or timing" **[plan]**, and a behaviour runs on both sides: break speed is computed on the client and on the server, and the cue and the window are the client's. **[check]** Scripts reach knacks through Heddle's conditions, quantities and outcomes, through the plugin's events, and through an outcome that a knack's data may name to run on the server when it is activated.

# Carriers

- A knack sits on a **carrier**: the player, the held stack, worn equipment, or a part nested in any of them. **[plan]**
- **Carrier order by kind of trigger:** a tool-use trigger looks at the held tool first, so a player's own knack does not shadow every pick's. **[plan: the third review, which replaces the older order that put the player first]**
- **Phase 2a builds and tests the held tool only;** the contract covers every carrier. **[author, 2026-12-08: "Sounds good."]**
- Nested parts arrive with Haft and Helm in phase 5. **[plan]**

# Tool types, slots and sources

- **A list of knacks per tool type:** the author plans the knacks designed for each kind of tool; which knacks a tool type may hold is data. **[author, 2026-11-30]**
- A **tool type** is a data file: a Heddle condition that says which stacks belong to it, the slots such a tool has, and the knacks each slot may hold.
- What makes a stack a pickaxe is asked of the stack, never read from an item tag. **[plan: "A tool's rules, asked of the stack"]** For vanilla-style tools the stack answers NeoForge's pickaxe question (`pickaxe_dig`), which exists at this version **[check]** and which an assembled tool of Haft and Helm can answer later. That condition must be one that answers on a client, since the client decides activation and draws the cue; Heddle's default is server-only. **[check]**
- **Phase 2a ships one tool type, pickaxes,** whose knacks act on anything a pickaxe mines; veins are left to phase 2b. **[author, 2026-12-08: "That's fine"]**
- **Slots are typed in data.** A passive slot is a line of data a pack maker adds. **[plan]**
- **A tool never has more than one active knack.** The author: "A tool should not be allowed to have multiple active knacks, by design. They should be mutually exclusive under all conditions." **[author, 2026-12-08]** Read here as a rule the data cannot break: a tool type declares at most one active slot; that slot names one source; a tool type file that declares two is refused when it loads; and a stack belongs to one tool type only, the first that matches in an order the files state (so a tool that is both pickaxe and axe is one of them). So no right-click ever has two knacks to choose between.
- **Three sources, side by side.** The author: "innate, designated via enchanting, imbuing, or material type. Both conferred and derived should coexist." **[author, 2026-11-30]** So: **innate** (declared for the item type), **conferred** (written onto the carrier by an outcome), **derived** (computed by a rule from a tool's parts, materials and qualia, never stored). **[plan]**
- **Conferred knacks have slots of their own.** The author: "Separate slots for conferred knacks." **[author, 2026-11-30]** A material's or an item's own knack never blocks one a player chose. **[plan]** With one active knack per tool, that holds for everything that is not active: an item's own passive knack never blocks the active one a player chose, and an item type whose own knack is active has no slot for a conferred active one.
- A conferred knack can be swappable or fixed. **[plan]**
- No enchantment that confers a knack is built. The author: "When someone asks. Or never, probably, since enchanting will change it's meaning when we get to it." **[author, 2026-11-30]**
- A tool with no knack mines exactly as the game does without the mod. Put to the author on 2026-12-08 as an assumption and accepted with the rest of the draft ("The only thing I disagree with is a running knack ending when its tool leaves your hand").

# Activation

The author: "Activation will be with a right-click, while not looking at anything interactable. The offhand takes precendence, so if it can place or use something, it will block activation." **[author, 2026-12-08]** So there is no key of Knack's own.

**The rule:** Knack lets the game run its ordinary right-click and activates only when that run ends with nothing done and nothing refused, on a fresh press.

- The game tries the main hand first, then the offhand; for each, the thing looked at, then the item. **[check]** So a block that opens, a lever, an entity that trades and an offhand torch that can be placed each take the click, and no knack fires. The offhand's precedence is over the knack: the block and the main hand are still tried before it, as the game always does. **[check]**
- **A use the game refuses also blocks activation.** A torch aimed at a face it cannot hold to is refused, which ends the click. **[check]** A torch aimed at open air is not refused, so the knack fires.
- **A fresh press only.** The game repeats a held right-click every 4 ticks **[check]**; Knack counts the press, not the repeats.
- **Where it is decided.** The one reliable point is on the client, at the end of the game's own right-click method. **[check]** The server learns of it from Knack's own message and can only refuse: it does so unless the main hand still holds the stack, no item is in use, no menu is open, and the cooldown and the cost allow.
- **A mod that gives a right-click a meaning uses it up on the client too.** A rule for every suite mod, or a stint's "touch the vein" in phase 2b would also fire a knack. **[check]**
- **Survival only.** No knack runs in creative, spectator or adventure mode: a creative break is already instant and costs no durability, and the other two cannot mine. **[check for the facts]**
- **Only real players.** A machine's stand-in player (a Create deployer) never runs a knack.
- **While mining.** The game ignores a right-click while the mining button is breaking a block. **[check]** Whether Knack takes that press anyway is open question 1.
- **Sneaking at a usable block.** The author accepted "never activates" on 2026-12-08, but the check found that nothing in the game says whether a block would be used without using it. **[check]** Open question 2.

# Running state and what a player is doing

- **A running knack belongs to the player, not to the tool, and does not stop when the tool leaves the hand.** The author: "If a player needs to place blocks to navigate, or switch to a shovel, or fight, it shouldn't stop the knack. The cooldown and remaining duration of the knack should be attached to the player." **[author, 2026-12-08]**
- The cooldown and the remaining duration are kept on the player, by knack, and saved with the player. A second tool that carries the same knack shares them, so it neither skips a cooldown nor starts a fresh duration.
- They count down only while the player is in the world, so logging out neither spends a duration nor waits out a cooldown. They are sent to that player as times to count from, not tick by tick.
- **A knack acts only while a stack that carries it is held.** The author: "A knack only affects the tool that carries it." **[author, 2026-12-08]** A burst started on a pickaxe does not speed a shovel; it is still running, with whatever time is left, when the pickaxe comes back.
- So more than one knack can be running for one player (one from each of two tools). Each acts only through a tool that carries it, and the HUD shows the held tool's.
- **Running state never lives on the stack.** Any change to a held stack's data except its damage resets the block being mined **[check]**, so a knack that wrote its charge onto the tool would break its own mining. The stack holds only which knack it carries.
- **Death ends every running knack and leaves the cooldowns.** The author: "Death ends a running knack with cooldowns kept." **[author, 2026-12-08]** Logging out and a change of dimension keep a running knack, since it is the player's. A reload of the pack's data ends running knacks and leaves the cooldowns.
- Heddle's arbiter decides which things a player is doing exclude each other and which pause. **[plan]** In phase 2a only knacks exist; stints join in phase 2b.
- Every block a knack breaks is broken through Heddle's "acting on the world as a player": the real tool stack, the events other mods expect, the ordinary damage method. **[plan]** The question "may this action touch this block?" is asked at that point from phase 2a on, a phase before the rest of reservations. **[plan]** The game's own method for it leaves four checks to the caller (reach, protection, an unbreakable block, the right tool) and gives the striker neither sound nor particles **[check]**, so the service adds all of them.

# Cost

- Wear is the cost of using a knack. **[plan]** The wear system comes much later, so until then the cost is **durability, as a number in the knack's data, set high enough to feel**, so that choosing a knack is a real trade. **[author, 2026-12-08: "Sounds good"]**
- A knack's data says what it costs and when: on activation, per block broken, or per successful strike. The amount is a Heddle quantity, so it can depend on the knack's charge; a bare number is a constant.
- The cost is taken through the stack's ordinary damage method, so anything that changes durability loss applies to it. **[plan]** A cost is therefore not exact: anything that spares durability by chance spares a knack's too. **[check]**
- **A knack never breaks its own tool:** when the cost, counted with the point the game itself takes for a broken block, would take the last of the durability, the knack does not act and the player is told. **[author, 2026-12-08: the session's pick, accepted; counting the game's own point is the check's]**

# What the player sees and hears

- A small element near the crosshair shows the running knack's state: a meter for speed that builds, a timer for a burst. **[author, 2026-12-08: "Agreed"]** The same element shows a cooldown. It sits above the crosshair by default: below it, Heddle's row overlaps vanilla's attack indicator (the author, 2026-12-09: "The row can draw at -12 instead for now, above the crosshair"; Heddle 0.7.1's default).
- Sounds are named in the knack's data, with vanilla sounds as placeholders until the author makes final ones. **[author, 2026-12-08: "Agreed"]**
- The item's tooltip names the knack a stack carries. Jade and EMI show nothing of knacks in phase 2a.
- Only the player sees their own cues.

# The first three behaviours

The three type names are the session's picks, accepted by the author on 2026-12-08. Every number is a starting value in reloadable data, the session's to propose and the author's to tune in play. **The numbers below replace the first draft's,** which the check showed did not make three real choices: the game spends a fixed 6 ticks on every block that is not broken at once, so 2.5 times and 3 times the speed came to the same pace on stone. **[check]** They are worked out from the game's formula and have not been played.

Ticks per block (20 ticks are a second), iron and diamond pickaxes:

| | Plain | Momentum at full | Surge | Tempo, every beat hit |
|---|---|---|---|---|
| Stone, iron | 14 | 9 | at once | 8 |
| Stone, diamond | 12 | 9 | at once | 8 |
| Deepslate, iron | 21 | 12 | 8 | 8 |
| Deepslate, diamond | 18 | 11 | 8 | 8 |

So Momentum is the steady gain for a long dig, Surge clears soft stone in a rush and then waits, and Tempo is the fastest on hard rock for a player who keeps the beat. The plain, Momentum and deepslate figures are the check's; the rest is the same formula applied to the numbers below.[^check]

## Speed that builds: `knack:ramp`

The author's Momentum, as [the suite page](/proposals/systems-suite.md) records it: "mining speed builds while the mining button is held; releasing it ends the effect."[^suite]

- A multiplier on break speed that rises while the player keeps mining. **[components]**
- No activation: it works whenever its tool mines.
- **It ends after a grace window in which the player has not mined with its tool,** whatever the reason: the button released, the aim off any block, the tool out of the hand. The author: "A grace window feels appropriate". **[author, 2026-12-08]** One window for all three is the session's reading of that answer beside the older "releasing it ends the effect": the server is not told of a release during the game's pause between blocks **[check]**, and a single rule needs no message for it.
- The window must be longer than the game's own pause, which is 6 ticks before lag. **[check]** The first draft's 8 ticks left no room.
- It reaches the client as a vanilla attribute modifier on the player: the spike's A1 passed on a dedicated server the author joined (B-121, 2026-12-09; the author: "Headless test passed; changing block break speed to 4 increased break speed as expected."; [the spike plan](/archive/proposals/systems-suite-spike.md), "A1"), so the break-speed event with a copy on the client is not needed for it. The test ran with no network delay, so the moment a speed falls is still unseen in play. **[author]** Both sides must agree, or blocks flicker back. **[check]** Because a knack only affects the tool that carries it, the boost is taken off while another tool is held.
- Starting values: up to 2.5 times over 6 seconds; a grace window of 20 ticks; one extra point of durability per block broken above 2 times.

## A burst: `knack:burst`

The author's Surge, as the suite page records it: "a temporary burst of mining speed when activated."[^suite]

- The same multiplier, flat, for a duration, then a cooldown. **[components]**
- Activation starts it. Activating during the cooldown does nothing but show the cooldown. As built in 0.2.0 it takes an activation cost only, no per-block cost (the build's decision, 2026-12-10, not the author's: a refused per-block cost would have to stop a run the player plays to its stated end). **Accepted [author, 2026-12-10]: "Burst taking activation cost only is fine"**; the author took it for a data choice, but the behaviour refuses a per-block cost in code, so changing it later is a small mod change, which the plan's session told the author.
- Starting values: 8 times for 5 seconds, a cooldown of 30 seconds, 10 points of durability on activation. At 8 times an iron pickaxe breaks stone at once, which is the point of it.

## A strike on the beat: `knack:timed_strike`

**Archived in Knack 0.4.0 (B-181, the author, 2026-12-13): no longer part of the mod or the pack.** The code, data and tests are in [suite/archive/tempo](../../suite/archive/tempo/README.md). This section, and the other places on this page that name the timed strike or Tempo striking, record what was built up to 0.3.3. Momentum, the first behaviour, has since 0.4.0 also built only while a block is mined, over 600 ticks in the pack, with a bonus at each finished block.

The author's Tempo striking, as the suite page records it: "an instant break, but only on the rhythm. The block looked at gets an overlay that fades in from transparent to opaque blue, then turns gold during the window."[^suite]

- **Activation switches it on and off,** so the tool can still mine plainly. **[author, 2026-12-08: the session's pick, accepted]**
- **One steady beat.** The author: "A steadbeat, and messing up just does nothing but flash the block red to indicate a miss." **[author, 2026-12-08]** Read here as: the beat belongs to the player and keeps running from block to block, so a player can sweep along a wall in time; it does not restart on each block.
- **A strike** is a fresh press of the mining button. Inside the window, the block looked at breaks at once. Outside it, the block flashes red and nothing else happens: no durability is spent, the beat does not reset, the mode stays on. **[author, 2026-12-08]**
- **A miss spends the beat it was aimed at.** Without this, pressing fast always lands one press inside every window and the rhythm stops mattering. **[author, 2026-12-08: the session's pick, accepted]** A press at open air is not a strike and spends nothing.
- **A quiet sound marks each beat** while it is on, named in data. **[author, 2026-12-08: the session's pick, accepted]**
- **It takes over only the blocks it can break.** While it is on, ordinary mining with that tool is suppressed **[components]** on blocks the strike can break; on anything else (dirt under a pickaxe) the tool mines as it always does.
- It breaks only what the tool could mine and harvest, never an unbreakable block, and nothing above a hardness set in its data. Open question 3.
- The cue is drawn on the block looked at, when the strike can break it and it is in reach. **On the face looked at, not on the whole block** (the author, 2026-12-09, of Heddle's test cue, which covered every face: "The flash is not on the face I am looking at, it is on the whole block"): Heddle's `CueFaces.LookedAt`. On a block that is not a full cube the cue does not follow the shape, which the author accepts for now.
- The window is judged on the client, from the moment of the press and not from whole ticks **[check]**; the server holds a bound on how often a strike can land, which is a setting, loose in this pack **[plan]**, and which allows a few at once, since messages bunch after a stall. **[check]**
- It ends when activated again and on death. It stays on while another item is held: the beat keeps its time, clicks with the other item do what they always do, and the cue comes back with the tool, while the beat's sound never stops: "The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active." **[author, 2026-12-08, for staying on, and 2026-12-09 for the sound; that the cue waits for the tool is the plan's reading]** Heddle 0.7.1 already sounds every beat of a running input whatever is held (the build session's read of `TimedClient.onTick`), so this needs nothing new of Heddle.
- As Heddle 0.7.0 builds a beat, the first one falls one period after the mode is switched on, not at that moment.
- Starting values: a beat every 8 ticks (150 to the minute); a window of 2 ticks either side of the beat; one point of durability per block on top of the game's own; one strike breaks anything up to a hardness of 5 (stone is 1.5, deepslate 3, a block of iron 5).

# What is fixed now, because later is harder

The gameplan's test: a thing is harder to add later when it changes a signature every registered type implements, a format that is stored or synced, or a rule every mod must follow. **[plan]** Applied to Knack by the check: **[check for the list]**

- **A behaviour's methods take one context object** (the player, the kind of carrier, the carrier's stack, the slot, the knack's settings, which side), so a field can be added without changing every behaviour.
- **A behaviour has a break-speed hook on both sides,** whatever A1 shows (it passed, 2026-12-09: the hook stays for what an attribute cannot say, such as a speed on some blocks only).
- **A behaviour's client half** (its HUD piece, its cue) **is registered apart,** so a dedicated server never loads it.
- **A knack ends for a stated reason** from a fixed list (activated again, ran out, death, reload), which the script event carries.
- **A slot has an ID,** is active or passive, and names its sources. The stack's component keeps knacks by slot ID, replaced whole when it changes and carrying a format number, as Qualia's is. A knack in a slot that no longer exists stays stored and inactive.
- **The activation message names the slot,** and running state is a list, though phase 2a has one of each.
- **The player's saved knack data carries a format number.**
- **Knack and tool type files reach the client** through Heddle's sync, since the client needs them to decide activation and to draw.

# What scripts and data can ask

Through Heddle's registries, so no other mod names Knack: **[plan for the examples]**

| Kind | Type | Answers |
|---|---|---|
| Condition | the carrier has this knack | So a stint's step can need a knack **[plan]** |
| Quantity | a running knack's charge | "a knack's charge" is the gameplan's own example **[plan]** |
| Outcome | grant, remove and swap a conferred knack | Acquisition is an outcome, not a part of Knack **[plan]**; remove and swap are Gemini's **[plan]** |

- A KubeJS plugin inside the mod, found only when KubeJS is present: events when a knack is activated and when it ends, and an object to read a carrier's knacks. **[plan: plugins inside each mod]**
- Every data file carries one whole-number format version, has a schema, and is described in a markdown page written with the code. **[plan: "fit to publish"]**

# The swap item

From the first play stop there is a plain item that puts a knack on a tool or swaps it freely, so players can test choosing; the real acquisition loop is designed after that stop. **[plan]** It is the pack's item, registered by a KubeJS script, with no recipe. Proposal: held in the offhand and used, it moves the main-hand tool's conferred knack to the next one its tool type allows and names it on the action bar. That also shows the activation rule at work: the offhand's use comes first. **Built as proposed (B-127, 2026-12-10): the Knack Swapper**, `faetouched:knack_swapper`; a pickaxe with no knack takes the first on the first use and there is no empty step; it cannot take a knack off. For the author to judge at the stop: while it is in the off hand it uses every right-click, so Surge and Tempo cannot be started until it is put away.

# What Heddle gains first

None of these exists in Heddle 0.6.0; the gameplan places each in phase 2a. **[plan]**[^heddle] They are B-123, built from a signatures sketch that writes out Stint's calls as well as Knack's, and **built as Heddle 0.7.0 (merged and installed 2026-12-09)**, all but the service that answers a rule for a watching client ([Heddle's contract](/apis/suite-heddle.md), "As built in 0.7.0").

| Service | For |
|---|---|
| Acting on the world as a player, with the "may this action touch this block?" point, which takes the actor and who is asking | Every block a knack breaks; the cost |
| Timed input: a beat with an owner, a start and an end; each beat's result (hit and by how much, mistimed, not played); ordinary mining suppressed only where the timed action applies | The timed strike, and the first vein stint in phase 2b, which counts its beats and reuses the cue **[plan]** |
| One arbiter of what a player is doing | Running knacks now, stints next |
| A tool's rules, asked of the stack, answering on a client | Tool types |
| A piece on the HUD, and a cue on any face of a block that the caller names | The meter, the timer and the strike's cue; a vein's faces in phase 2b |
| State sent to one player, with the service by which the server answers a rule for a watching client | Running state. The service is the author's call of 2026-12-04 ("option 1 plus the service"), which Heddle's contract places with Knack; the first draft of this page left it out **[check]** |
| Better Combat's switch, as optional code beside the arbiter | Not in phase 2a. The pack's settings never touch a pickaxe **[plan]**, so nobody could see it work; it is built with the first knack on a tool Better Combat touches. **[author, 2026-12-08: the session's pick, accepted]** This moves a line of the gameplan's phase 2a |

An interface change in Heddle is its own branch, merged first. **[plan]**

# Phase 2a in segments

Each is a backlog item and a nested session, on the model the plan's session picks for it. **[author, 2026-12-08]** The order is fixed by what depends on what; the last column is the session's proposal.

| # | Segment | Depends on | Session |
|---|---|---|---|
| 0 | The spike's A1 on a server the author can join (B-121) | | Sonnet, xhigh (done: the author joined and A1 passed, 2026-12-09) |
| 1 | Heddle 0.7.0: the services above, from a signatures sketch read before it is built (B-123) | The build waits for B-120's merge, which edits the same pages | Opus, xhigh (done 2026-12-09) |
| 2 | Knack's core, from a signatures sketch of its own: the mod in the suite's build, the data formats, the component, tool types and slots, the cost, the rules and the KubeJS plugin, with pages and schemas, and the shared files segments 3 and 4 both add to | 1 | Opus, xhigh |
| 3 | The ramp and the burst, the HUD piece | 0, 2 | Opus, high |
| 4 | The timed strike: beat, cue, suppression, the miss | 2 | Opus, xhigh |
| 5 | The pack's side: three knacks and the pickaxe tool type as data, the swap item, the test world's checks, typings, and the play stop's page (set-ups, what to look for, blocks a minute) | 3, 4 | Sonnet, xhigh |

Segments 3 and 4 can run side by side once segment 2 has laid down the files both touch. Then the play stop, in single player and once on the joinable server, where the timed strike can be felt on a real connection ahead of phase 2b's own check.

# Open questions

Three, each opened by the check, each with the session's pick. None stops segment 1.

1. **Can a knack be activated while the mining button is held?** The game ignores a right-click while a block is being broken, so Surge could not be started mid-swing without letting go first. Pick: Knack takes that press itself, so a burst can be started without stopping. **Answered [author, 2026-12-09]: "Activating while the mining button is held should be valid."** Heddle reports such a press marked while mining (seen in the game's log the same day).
2. **A sneaking right-click at a usable block.** The accepted "never activates" cannot be built as worded, since the game offers no way to ask whether a block would be used. Three ways: (a) let it activate: sneaking with a tool in hand, the game does nothing with that click anyway, so no chest or door loses it; (b) never activate while sneaking, at anything; (c) a block tag the pack fills with what counts as usable. Pick: (a). **Answered [author, 2026-12-09]: "Sneak right clicking at a usable block should activate the knack."** So (a).
3. **Tempo striking on very hard blocks.** With no limit, one strike breaks obsidian, about 19 times faster than mining it. **[check]** Three ways: (a) a hardness limit in data, above which the strike does not apply and the tool mines plainly; (b) harder blocks take several beats in a row; (c) no limit. Pick: (a) for the first build, at a hardness of 5; (b) is the richer design and can follow the play stop. **Answered [author, 2026-12-09]: "Tempo's hardness limit as data is fine."** So (a), at 5.

## From the core's sketch (B-124, 2026-12-09)

The core's signatures sketch (`suite/knack/docs/api-sketch-0.1.md` on `task/B-124`) and its fit check (`reference/research/2026-12-09-knack-01-sketch-check.md`) found three statements of this contract that cannot be built exactly as written, and left ten choices to the author. Nothing is built until they are answered, since the field names and the end reasons are fixed in formats.

- **A per-block cost cannot stop the block in progress.** The cost is known only when the block breaks, so the block that would take the tool's last point is still mined fast; no cost is taken, the player is told, and the knack stops from the next block. On activation and per strike "the knack does not act" holds exactly.
- **"The activation message names the slot"**: there is no message of Knack's; its note inside Heddle's report carries one int, a hash of the slot and the knack the client saw, which the server holds against its own reading of the held stack (0.2.1, B-129; 0.2.0's note named both as strings and could never pass Heddle's limit, so no knack started on a real client).
- **The fixed list of end reasons** grows from four to eight (leaving survival, outranked, stopped by code, the knack gone), if the author accepts A5.
- **A toggle left on after its knack is swapped off the tool** was not foreseen here: nothing would switch it off. The proposal (choice A10): starting a mode ends the player's other running mode; an outcome that takes a knack off a tool ends its actor's mode of that knack; the beat sounds and shows only while the tool is held. A run still never ends because the tool left the hand.
- **Client and server on break speed:** a speed rises on the server first and falls on the client first, so the client is never the faster side; the player gets the stated duration, and the server holds a speed a margin past the end the client plays to. **With the speed carried by an attribute modifier (A1), the fall is guarded [author, 2026-12-10: "Guard the drop"]:** the build found that a modifier alone leaves the client the faster side for one network window at each fall, so the client divides the modifier out the moment it learns of the fall and the server lowers the modifier a margin later; the other way, accepting that window, was turned down. **Built in Knack 0.2.0 (2026-12-10):** the server sets the modifier each tick from its own view while a stack carrying the knack is held and keeps it for the 10-tick margin after the knack leaves the hand; a client break-speed listener divides each of Knack's modifiers down to what the client's view allows, and only ever down. A want the build left for Knack's next api change: `KnackApi.acts(Player)`, since the built-in behaviours carry their own copy of "a player Knack acts for".

**Answered by the author (2026-12-09):** "I agree with A1-A10 except for the last part of A10. The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active." The choices were put to the author with the plan's session's recommendation for each, and that is what is agreed: A1, a knack file's fields are `behaviour`, `settings`, `cost` (`when`, `amount`; one object or a list), `sounds`, `cues`, `on_activate`, `name`; A2, a tool type file's are `stacks`, `order` (lowest first) and `slots` with `id`, `kind`, `source`, `knacks`, `pick`; A3, the tooltip reads "Knack: Surge" in gold, a passive in grey, "Surge (inactive)" in dark grey; A4, the action bar says "This would break your tool" and "%s is ready in %s s"; A5, the end reasons are this contract's four plus `GAME_MODE`, `OUTRANKED`, `STOPPED`, `GONE`; A6, the swap item cycles with no empty step; A7, the folders are `knack/knack/` and `knack/tool_type/`; **A8, a pack may not write knacks under `knack:`** (the sketch proposed the other way, so the sketch changes and Knack's test pack takes a namespace of its own); A9, the ramp and the burst speed a pickaxe on every block, dirt included; A10, starting a mode ends the player's other running mode, and an outcome that takes a knack off a tool ends its actor's mode of that knack, both as proposed, **but the beat sounds for as long as the mode runs, whatever the player holds**. The plan's session's reading, not the author's words: the beat's cue on the block still shows only while the tool is held, since the author changed the sound alone. If Heddle's timed input cannot sound a beat while its tool is not held, that is a want for Heddle, raised by the build and not worked around. The choices as first put: A1 (the knack file's field names), A2 (the tool type file's), A3 (the tooltip's wording), A4 (the action-bar messages), A5 (the end reasons a script sees), A6 (the swap item cycles with no empty step), A7 (the folders), A8 (whether a pack may write knacks under `knack:`), A9 (whether the ramp and the burst speed a pickaxe on every block or only on blocks a pickaxe is the right tool for), A10 (the toggle rules above). Each is written out with its alternative in the sketch's section 16.

## Answered by the author on 2026-12-08

The first draft put nine questions. The author: "The only thing I disagree with is a running knack ending when its tool leaves your hand", one more call on the ninth, and then the three that those answers opened.

| Question | Answer |
|---|---|
| The behaviour types' names | `knack:ramp`, `knack:burst`, `knack:timed_strike` (archived in 0.4.0), as picked |
| Does a timed strike switch on and off? | Yes, as picked |
| Does a miss spend the beat it was aimed at? | Yes, as picked |
| A sound on each beat? | Yes, quiet, named in data, as picked |
| A sneaking right-click on a usable block | "Never activates", as picked; reopened by the check as open question 2, and answered on 2026-12-09: it activates |
| A running knack ends when its tool leaves the hand? | **No.** "If a player needs to place blocks to navigate, or switch to a shovel, or fight, it shouldn't stop the knack. The cooldown and remaining duration of the knack should be attached to the player." |
| A knack never breaks its own tool? | Yes, as picked |
| Better Combat's switch | With the first knack on a tool Better Combat touches, as picked |
| A tool with two active knacks | **Never.** "A tool should not be allowed to have multiple active knacks, by design. They should be mutually exclusive under all conditions." |
| Does a running knack act through a tool that does not carry it? | No. "A knack only affects the tool that carries it." |
| Speed that builds, when the tool is put away | "A grace window feels appropriate" |
| Does death end a running knack? | "Death ends a running knack with cooldowns kept." |

To see in the game before or during the build, since the check read them and ran nothing: the ticks per block in the table; a sneaking right-click on a chest with a pickaxe; a torch held to a ceiling's underside; mining across a step forward; whether the striker hears a block that a strike breaks.[^check]

[^plan]: The gameplan: "The third review" ("Knacks"), "The author's answers" (6 and 7), "Shared services", "The lines between the mods", "What 'professions as data' means" (the layers, with scripts "Server side; never drawing or timing"), "Knacks and equipment: what is fixed before any code", "Build order" (phase 2a) and decisions 8 and 12.
[^answers]: The log, 2026-12-08: the author's answers to the opening questions of phase 2, to this contract's nine questions and to the three that followed, each quoted.
[^suite]: The systems suite, "The author's direction for mining (2026-11-30)". That page records the author's direction; its wording may be the page's, not the author's typing.
[^components]: The components page, "The five abilities" and the rows above it on running state and the guard.
[^heddle]: Heddle's contract, "Shared services", "As built in 0.5.1 and 0.6.0" and the open question "Is a rule ever evaluated on the client?"; its `api` package on 2026-12-08 holds the registries, mergers, the made notice, the medium and sync, and none of the services in this table.
[^check]: The check's note: "A right-click", "Mining", "Ticks per block, from the formula", "Heddle" and "To see in the game". Read from NeoForge 21.1.265's patched sources; nothing was run.
