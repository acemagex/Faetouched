---
title: "Cantrip in a Recipe Viewer (EMI)"
summary: "The pages Cantrip gives EMI for cuts, frames, woods, enchantments and glyphs, what a player who has not learned a cut sees, and the words a pack writes."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/compat/emi/**
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/station/Pages.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/station/PageItems.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/staff/MadeParts.java
depends_on:
  - suite/cantrip/docs/data-formats-staff-and-curios.md
---
# Cantrip in a recipe viewer

With EMI installed (optional, `0.12.0`), Cantrip's parts have pages, made from the pack's own files: a pack writes nothing for them, and a part with a file has its page. Three tabs hold them.

| Tab | A page for each | Shows | Opens from |
|---|---|---|---|
| Gem Cutting | cut (a spell with a `gem`) | raw gem → cut gem; its tags, its numbers before any staff's, and what each glyph does to it | the raw gem, the cut gem (a bare one opens every cut of its type), a workstation, a cutting block |
| Staff Parts | frame, wood, enchantment | the staff with that part on it, a wood's logs before it; bonuses, resistances, what a break does | a staff, a log |
| Glyphs | glyph | the staff with that glyph on it; how many cuts of each gem type it works with, and what it does with each cut the reader knows | a staff, a cut gem it works with |

Cutting is the one thing here that is done in a fixed place, so it alone has blocks beside its tab: every `WorkstationBlock` and every `CuttingBlock`. How a frame is carved, a glyph traced or a staff enchanted is a pack's to say (its sequences run Cantrip's [making outcomes](data-formats-making.md)), and these pages do not: they say what the part **does**.

## A cut that is not learned

A cut the reader does not know is **counted and never named**, as in the workstation's codex. Its page in Gem Cutting says "A cut you have not found yet" and shows the bare cut gem; a glyph's page counts it; a bonus for that one spell says "a cut not found yet". What a player knows is read each time a page is opened, so a cut learned is named at once, with no reload of EMI.

EMI also handles a page where no reader is asked: its favourite key takes the page's first output, and its setting `show-recipe-ids` prints the page's ID. So a cut's page leads with the bare gem, and its ID is made from the spell's without saying it.

## Words a pack writes

Every name is a translation, and the ID stands where there is none. In a resource pack or in KubeJS's `assets/<namespace>/lang/en_us.json`:

| Key | Says |
|---|---|
| `cantrip.<kind>.<namespace>.<path>` | a part's name; the kinds are `spell`, `gem`, `glyph`, `frame`, `wood`, `enchantment`, `tag` (elements too), `status`, `piece`, `effect`, `curio_source`, `curio_result` and `kind` |
| `cantrip.stat.<namespace>.<path>` | a stat's name |
| `cantrip.pair.<namespace>.<path>` | what this pair does, in place of the line made from its file (in the workstation and the codex too) |
| `cantrip.enchantment_words.<namespace>.<path>` | what this enchantment does on a break, in place of the names of its pieces |

A `/` in a path is a `.` in its key. A line made from a file is never wrong and always plain ("+2 projectiles; -2 damage"), so an enchantment with more than one piece is worth its own line.

## Switching it off

`recipe_viewer = false` in `config/cantrip-client.toml` gives EMI no pages, from its next reload on. If something in them fails as they are made, the log says so and EMI goes on without any of them.

## Inside

`compat/emi/client/` alone names EMI. What a page says is `station/Pages`, what it shows is `station/PageItems`; both run on a server, where the row `recipe-pages` watches them. The bonuses, tags and numbers come from the server through the Heddle channel `cantrip:making` (`staff/MadeParts`), sent beside `cantrip:parts` and `cantrip:pairs`; Heddle sends its channels before the recipes that EMI's reload waits for, so they are there in time.
