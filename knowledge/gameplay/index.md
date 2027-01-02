---
title: Gameplay & Systems
summary: Router for Faetouched gameplay: progression, story, materials, processing, factories, gases, textiles, professions, magic, economy, and suite roadmap.
kind: router
status: active
updated: 2026-12-31
---

# Gameplay & Systems

Canonical domain for how Faetouched plays — both live implemented mechanics (`status: active`) and active design proposals (`status: draft`). Standalone custom NeoForge mod specs live under `suite/<mod>/docs/` (bridged via [Suite Roadmap](suite-roadmap/index.md) and `knowledge/technical/suite-bridges/suite-*.md`).

## Subdomains & Specs

| Area | Kind | Status | Read when you need... |
|---|---|---|---|
| [Progression & Contracts](progression/index.md) | router | active | Stage gating models, exclusive contract choices (`M1–M7`), exploits, and jar-verified FTB Quests / AStages / Easy NPC internals |
| [Story & Cast](story/index.md) | router | active | The Merchant & delivery stack, 8-character cast, Stages 1–4 plotline beats, and `C1–C10` exclusive choice matrix |
| [Materials & Ores](materials/index.md) | router | active | Cold-iron spine, live 15-metal / 13-ore B-017 slice, coal-less overworld, Lode/Stint veins, and 8 backbone chains |
| [Processing Techniques](processing/index.md) | router | draft | Author rules and complete catalogue of 43 active processing techniques across Create, MBD2, Hand & Hearth, Gases, and Qualia |
| [Factories](factories.md) | spec | draft | Factorio-scale schematic frames, tiered fillers, real core machines, MBD2 architecture, and the ADR 0013 `Hand and Hearth` boundary |
| [Gases](gases/index.md) | router | active | Live dual-form KubeJS gas engine (18 gases, 40 reactions, vent/collector/fans/mask/lamp, Heddle bridge, test rig) |
| [Textiles](textiles.md) | proposal | draft | Author textile craft design (6 fibre chains, Jacquard loom, grass bleaching, woad vat) reconciled with Systems Suite |
| [Textiles as Built](textiles-built.md) | spec | active | Flax, wool and thistledown in the game, step by step, by hand and by machine |
| [Moon Silk](textiles-moon-silk.md) | spec | active | Moon moths, lined frames, silkworms, cocoons and the reeler, as built |
| [Sea Silk](textiles-sea-silk.md) | spec | active | Methane pockets under the sea, fae clams, byssus and the cloth, as built |
| [Professions](professions/index.md) | router | draft | 10-profession incremental direction (+ Carpenter), reusable structural patterns, and pack craft designs (Smithing, Equipment, Carpentry, Alchemy) |
| [Magic (Pack Design)](magic.md) | proposal | draft | Faetouched's 4 magic schools, what may be taken from Rift Wizard 3, four-face staff alignment with Cantrip, dungeons, solo towers, and Segments 5–7 |
| [Enchanting & Mining](enchanting-and-mining.md) | proposal | draft | Vanilla enchanting removal & Enchantment Ledger, Knack mining abilities, Builder's Floor, and upcoming vein stints (`B-236`) |
| [Diegetic UI](diegetic-ui/index.md) | router | draft | The author's rule for in-world interfaces in our own systems, the staff workshop worked by hand, and the shared library behind it |
| [Enchantment Ledger](enchantment-ledger.md) | spec | active | All 112 enchantments, where each comes from, its fate, and what can't be replaced yet |
| [Economy (Stock Demand)](economy.md) | proposal | draft | Parked Vision Pillar 4 rotating market, 2026-12-10 freeze, post-Numismatics currency gap, and `tools/market-sim.js` ratchet takeaways |
| [Lobby World](lobby-world.md) | proposal | draft | A walkable castle in place of the title menu: what a doorway can show while a world loads, cost, fallback, and decisions |
| [Lobby Castle](lobby-castle.md) | proposal | draft | The author's words on the castle and the way in, and the first draft |
| [Lobby Wheel](lobby-wheel.md) | proposal | draft | How a world or server is picked beside the castle's door: two orbs, each opening into a wheel of thumbnails |
| [Lobby Door](lobby-door.md) | proposal | draft | The way out through the door, the player who waits behind it, and the door in the joined world |
| [Lobby: A New World](lobby-new-world.md) | proposal | draft | How a new world is named, set, looked at and made in the wheel's place, about a map of its land |
| [Lobby Trials](lobby-trials.md) | reference | active | What the three trials showed: two worlds open at once, the live door between them, what the real mod must do, memory |
| [Systems Suite Roadmap](suite-roadmap/index.md) | router | active | The suite's mods, amended suite rules, and the plans of those still being built (`Effluvia`, `Hand and Hearth`, `Haft and Helm`, compat mods) |
