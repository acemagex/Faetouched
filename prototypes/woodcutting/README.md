# Woodcutting: prototypes

Nothing here is loaded by the game. Woodcutting is not built; its plan on paper is in Stint's contract (`knowledge/archive/apis/suite-stint-legacy.md`, "Woodcutting, on paper"), and the ideas for its steps are in `knowledge/ideas.md`.

## Do the pack's trees lean? (2026-12-18)

The author asked how a tree's lean could be determined and shown, since several suggested steps (the notch that sets the fall, felling wedges) rest on it. `tree-lean.js` reads a generated world's region files, takes every Dynamic Trees tree (the branch blocks reached from a rooty soil block), weighs each branch block by its cross-section (radius squared), and reports how far the centre of that weight sits from the base of the trunk. Leaves are not weighed.

    node prototypes/woodcutting/tree-lean.js "minecraft/saves/<world>" --regions 12

**Result: they do not lean.** Run on `New World (84)`, generated on 2026-12-18 with the mod list of 2026-12-17, its 12 largest region files (12,286 chunks, 12,197 trees of 6 or more branch blocks, 23 species with 15 or more trees):

- Over all trees the centre of weight is 0.00 blocks off the base at the median and 0.20 at the 90th percentile; 1% of trees are off by half a block or more, none by two. As an angle: 0.0 degrees at the median, 2.7 at the 90th percentile.
- The most lopsided kinds are still slight: BWG palm (median 0.36 blocks, 5.0 degrees; 39% off by half a block), jungle (0.36, 4.8; 23%), mangrove (0.14), cherry (0.12). Birch, redwood, pine, the mushrooms and most of the rest are at zero.
- The reason is the trunk: the branch blocks off the trunk's own column are 5% of a tree's weight at the median. Taken alone, that crown sits 0.19 blocks off the trunk at the median and 0.96 at the 90th percentile; 9% of crowns are off by a block or more, none by two.
- Among the 111 trees off by half a block or more, the direction is spread over all eight compass sectors (17, 19, 11, 8, 16, 17, 16, 7).

**What it means for a design:** a lean read from the tree's own weight would be invisible and nearly always zero, so it cannot carry a step. A lean has to come from somewhere else: the slope a tree stands on, a wind, or a lean the system gives each tree from its position and shows by drawing the tree tilted. None of those is measured or designed here.

**Limits:** one world; world-generated trees only (a tree a player grew from a sapling may differ); leaves not weighed, which would add a little to the crown; two trees whose branches touch along an axis would be read as one (none were met: no root was reached from another tree's branches).
