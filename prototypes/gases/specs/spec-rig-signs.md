# Spec: rig chamber signs that say what should happen (B-034, the author's request, 2026-11-20)

The author, after testing: "I verified the other three condensates work, but couldn't find a vermilion chamber in the
reactions debug zone. Can you add signs on each of the chambers that describe the expected function?" The R20 chamber
was there, labelled `recombination: argent + reek`: nothing said vermilion.

## Behaviour
- Every chamber `/gas debug` builds keeps its floating `text_display` label (same tag, placement and clear logic), but
  the text becomes a short multi-line sign:
  1. **What**: the chamber's name in plain words, then the rule id: `Argent + reek (R20 recombination)`.
  2. **Expect**: what should happen, from the rule or section, in plain words: `Expect: argent turns to vermilion
     condensate, which settles into a vermilion pool; reek -2` / `Expect: the hydrogen explodes` / `Expect: the fire goes
     out` / for density pairs `Expect: the lighter gas ends on top` / solo `Expect: the gas leaves through the hole` /
     permeable `Expect: all the gas passes the leaves` / gear rooms what to try (`Walk in wearing the Beaked Mask: no
     poison`). Product names use the gases' and fluids' display names (`Vermilion Condensate`, `Vermilion`), never bare
     keys, so a search for "vermilion" finds it.
  3. **Start**: how to start it (the current legend's first clause: `Start: break the red glass divider`), plus the
     legend's warnings (blasts, conditions the rig can't make).
- Build the expect line from the rule data (result gas, fluid, block result, effect, condition), with a small table of
  overrides only where generated text would mislead. Every rule chamber, condition chamber, blast chamber, gear room,
  intake and sensor chamber gets one.
- Text displays take JSON text with `\n` line breaks; set `line_width` (about 200) so lines wrap, and keep each sign to
  at most about 4 lines of short text. Quote and escape correctly: the label goes through `summon ... {text:'...'}`
  (today a regex replaces anything outside `[A-Za-z0-9 _/:.,+()-]` with `?`; widen it only as far as the escaping is
  safe, and test apostrophes, quotes and backslashes).
- The chat reply of `/gas debug` stays as it is.

## Tests
- Every chamber of the full rig plan has a sign with the three parts; R20's names vermilion; every rule with a product
  names the product's display name; blast and condition chambers carry their warnings; no sign text breaks the summon
  command (escaping checked against a parser of the command's NBT string, or at least the characters that could).
- The label count, positions, the clear command and the rig's other checks unchanged.
- Mutants: the expect line missing, the product name left as the key, escaping removed, a sign missing on one section.

## Docs
gases.md's rig section (what the signs say), the in-game check (read a few signs), a log line.
