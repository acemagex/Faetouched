// Prototype for F5, the "show locked recipes" side. NOT loaded by the pack: copy it to
// minecraft/kubejs/client_scripts/ in a test instance (see ../README.md).
//
// With Astages' client setting "Recipe Viewer" = "NONE", EMI keeps showing recipes a
// player has not unlocked. This adds a line to each output's EMI info page saying which
// path opens it, so a visible-but-locked recipe explains itself.
//
// TO TEST: the event name and its 'item' target. AddInformationKubeEvent.add(ingredient,
// list of text) was read in the KubeJS 2101.7.2 jar; the registration line was not run.

RecipeViewerEvents.addInformation('item', event => {
  event.add('minecraft:compass', [Text.of('Path: the Smith, side A. Locked until that contract is taken, or the story ends.')])
  event.add('minecraft:clock', [Text.of('Path: the Smith, side B. Locked until that contract is taken, or the story ends.')])
  event.add('minecraft:spyglass', [Text.of('Path: the Weaver, side A. Locked until that contract is taken, or the story ends.')])
  event.add('minecraft:lantern', [Text.of('Path: the Weaver, side B. Locked until that contract is taken, or the story ends.')])
})
