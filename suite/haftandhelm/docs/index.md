---
title: "Haft and Helm Documentation"
summary: "Standalone technical documentation for Haft and Helm (0.6.0): tools and armour put together from pieces, whose parts wear, show it, and are mended by hand."
kind: router
status: active
updated: 2026-12-31
covers:
  - suite/haftandhelm/gradle.properties
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/HaftAndHelm.java
---

# Haft and Helm (`0.6.0`)

Tools and armour made of parts, where each part wears in its own visible way and is mended rather than replaced. A standalone NeoForge 1.21.1 mod (`haftandhelm`, `dev.acemagex.haftandhelm`, MIT) that needs Heddle `>= 0.30`, Stint `>= 0.30` and Helve `>= 0.7` on both sides. Stint carries its seams. Helve is for the fitting form, which is not built.

The mod supplies an item class for tools and one for armour, a mending bench's block class, the wear and its rules. A pack registers the items and the bench, and writes their parts, symptoms, mends, causes, pieces, traits and builds as data. Wear does not show on a body.

| Doc | Kind | Scope |
|---|---|---|
| [item-class.md](item-class.md) | reference | Registering an item, why nothing uses it up, where wear is kept, commands, what other mods make of it |
| [armour.md](armour.md) | reference | Registering a garment, what happens to a blow, what wears a garment, putting it on and mending it |
| [data-files.md](data-files.md) | reference | The part, tool, mend and cause files, symptoms, and the mod's rule types |
| [making.md](making.md) | reference | Piece and build files, putting a tool together at a bench and taking it apart, what stays with each piece |
| [traits.md](traits.md) | reference | Trait files: what a piece gives by what is on its own stack, such as a dye, and what a rule there may read |
| [mending.md](mending.md) | reference | Mending in the hand and at a bench, what it leaves behind, model properties, the loader for marks laid over a tool, why no tool is lost |
| [forms.md](forms.md) | reference | What lies on a fitting form open to every player, why no crash doubles or loses it, and half-sewn seams. The form is not built |
| [testing.md](testing.md) | guide | Plain tests, server rows, faults, the Deployer rows, the test switch |
