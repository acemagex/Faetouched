// The Twilight Forest's four magic trees are out of the pack (issue 16, the author's call, 2026-11-19): the Tree of Time,
// the Tree of Transformation, the Miner's Tree and the Sorting Tree. This removes every recipe that makes something of
// their woods, other mods' signs, boats, shelves and tall doors included. The rest of it:
//   - their saplings leave the one loot table that held them: data/twilightforest/loot_table/tree_cache.json
//   - their cores do nothing: the four ranges in config/twilightforest-common.toml are 0
//   - the recipe viewer hides them: client_scripts/faetouched_twilight_hidden.js
// The pattern is the one in tools/twilight-closed.js (isMagic); tools/test-twilight-closed.js keeps the two the same.

ServerEvents.recipes(e => {
  e.remove({ output: /^(?:twilightforest:(?:hollow_|stripped_)?(?:time|transformation|mining|sorting)_(?!powder)|dttwilightforest:(?:time|transformation|mining|sorting)_|(?:supplementaries|suppsquared):twilightforest\/(?:way_sign|cannon_boat|item_shelf)_(?:time|transformation|mining|sorting)$|dramaticdoors:(?:short|tall)_(?:time|trans|mine|sorting)wood_door$)/ })
})
