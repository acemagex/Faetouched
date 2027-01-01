---
title: "Faetouched Fixes: The Guide Book"
summary: "patchouli_guide_book hands Patchouli the pack's guide book as a mod's own, so that scripts can make its pages."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/patchouli/**
  - fixes/src/main/resources/guide_book.json
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - knowledge/gameplay/factories.md
---

# The Guide Book

## `patchouli_guide_book` (both sides, no mixin)

- **Targets:** `patchouli 1.21.1-93-NEOFORGE`.
- **Problem:** Patchouli reads the pages of a book in the pack's own folder (`patchouli_books/`) from that folder alone (`BookContentsBuilder.getContentLoader`). Pages that a KubeJS script makes lie in a resource pack, and only a mod's book looks there. No setting changes that.
- **Fix:** once every mod's setup is through, `GuideBook` gives Patchouli the title file `guide_book.json` as the book `faetouched:guide` of this mod. The title file lies outside the folder in which Patchouli looks for mods' books, so the switch holds it back.
- **Where the rest is:** its words are keys of the pack's `assets/faetouched/lang/en_us.json`. Its pages are at `faetouched:patchouli_books/guide/en_us/`, made by [the factories' guide script](../../knowledge/gameplay/factories.md) or laid there as files.
- **Switched off,** or with another Patchouli, the game has no such book. Nothing else changes.

## Sources

- Read in `Patchouli-1.21.1-93-NEOFORGE.jar`: `BookRegistry`, `BookContentsBuilder`, `BookContentExternalLoader`, `BookContentResourceListenerLoader`.
