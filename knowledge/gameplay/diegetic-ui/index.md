---
title: Diegetic UI (Hands Instead of Menus)
summary: "Router and author's rule for in-world interfaces across our own systems, with the staff workshop and the shared library."
kind: router
status: draft
updated: 2027-01-01
relates_to:
  - knowledge/ideas.md
  - knowledge/gameplay/magic.md
---

# Diegetic UI (Hands Instead of Menus)

A diegetic interface lives in the world: the player works the object itself and no menu opens.

## The Author's Rule

It holds for **all of our own systems**, and not for other mods.

- 2026-12-22: "is there a note an diagetic UI anywhere? That's a big focus to remember. I think the entire staff building system has to be rebuilt with that in mind, because a big cluttered menu is the opposite."
- 2026-12-18: "God it just looks so much more engaging and tactile. Not necessary for pre-existing systems, but for all of OUR stuff... How hard? Could we build a mod specifically to solve this problem that others could use as a library? Are there other solutions already?"

- 2026-12-22, on the staff station: the author chose "A workshop", one block for each job.
- 2026-12-22, on the shared parts: the author chose a mod of their own, which needs Heddle, and named it Helve.
- 2026-12-22, on blocks near each other: "Workshop blocks near each other should have a way a player can move an output with one click to a near compatible workshop block. That will feel the best and keep player interaction true."
- 2026-12-23, after trying the throwaway workshop: "I prefer the workshop words beside the part." and "The text should always render in front." Apart from two drawing bugs: "Everything else works."
- 2026-12-24, on the garden's ring of choices: the author chose "In the world, in front", not flat on the screen.
- 2026-12-30: the author chose the staff workshop as the next thing to build, as [the design](staff-station.md) has it.
- 2027-01-01, on the old staff station and its screen: "It can go now".
- 2027-01-01, on what tells a player the order from a tree to a staff: "There will be a quest for this which is given by an NPC, so it will be explained by the NPC, then restated in the quest chapter. The stations should only inform their status as text when they are accessed, so it doesn't clutter the world when glancing around."
  - **The second sentence is a rule for every station of ours.** What it means in each case they chose by menu the same day:
  - **When a station counts as accessed:** "A click or M": a click on it, or looking closer with M, shows its words; they go 3 seconds after you look away.
  - **The hint "Right-click to start" at a workpiece:** "Only with the right tool": it appears only while you hold the tool that fits the workpiece.
  - **Nock's words (bow stick, arrows):** "Only who works": others near see the work, but no floating words.
  - The rule is kept in one place, [Heddle's `Accessed`](../../../suite/heddle/docs/station-words.md), which Helve (the staff workshop, Hand and Hearth) and Stint use. Anneal and Haft and Helm speak only after a click or a blow.
- 2027-01-01, on a tooltip that counts a plate's blows: "Keep it for now. We'll audit unnecessary text throughout the pack later."

## Pages

| Page | Read when you need... |
|---|---|
| [Plain words and decisions](plain-words.md) | The whole proposal on one page, with what the author has decided |
| [The staff workshop](staff-station.md) | The four blocks, every action of the old screen and where it went, and how players learn the order |
| [Helve, the shared library](library.md) | The parts other systems need, where they live, build pieces, and trials |
| [The fan](fan.md) | A ring of choices in the air, and surfaces that only one player sees, as the garden needs them |
| [Drawn in front](draw-in-front.md) | What Heddle must add so that nothing covers the ring: a wall, night, shader packs, and the checks |
| [The garden's fans and sockets](garden-fan.md) | What the garden puts into them: each choice's act, when it is grey, and what asks for a hold |
| [Survey](../../../reference/research/2026-12-22-diegetic-ui-survey.md) | What exists for NeoForge 1.21.1, and what was read or only seen described |
| [In-world interfaces elsewhere](../../../reference/research/2026-12-24-in-world-interfaces.md) | What works and fails in VR and flat games, measured against Helve, and ring or flat for purchases with pictures |

The lobby world has [its own page](../lobby-world.md). The library page says only which parts it could share.
