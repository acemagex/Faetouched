// Condensate mutants (builder-cond, 2026-11-20): one per rule of the six gas-to-fluid reactions (a straight fluid, half the
// layers, the wrong condensate), per condensate (the settle fluid, 19 and 21 ticks, the tint, the density order, the interval),
// the side-face fix (transparent) and the Curios and UUID calls of the slice 5 review. Shared by control.js and control-par.js.
// Each `from` must match its script exactly once; `file: 'startup'` mutants change the startup script, the others the server
// script, and an `asset` mutant changes one file of a copy of the assets folder (the test reads it through ASSETS_ROOT).
const fs = require('fs')
const path = require('path')
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(Object.assign({ name, why, from, to, expect }, file ? { file } : {}))
  const addAsset = (name, why, asset, from, to, expect) => m.push({ name, why, asset, from, to, expect })
  // --- The six reactions: the rule's text from its id to its result, taken from the startup script ---
  const RULES = [
    ['moonwater_ice', 'moonwater_condensate', 'faetouched:moonwater', 'vitriol_condensate', ['condensates: moonwater_ice:']],
    ['moonwater_rime', 'moonwater_condensate', 'faetouched:moonwater', 'quicksilver_condensate', ['condensates: moonwater_rime:']],
    ['recombination', 'vermilion_condensate', 'faetouched:vermilion', 'moonwater_condensate', ['condensates: recombination:']],
    ['quicksilver_ice', 'quicksilver_condensate', 'faetouched:quicksilver', 'vermilion_condensate', ['condensates: quicksilver_ice:']],
    ['quicksilver_rime', 'quicksilver_condensate', 'faetouched:quicksilver', 'vitriol_condensate', ['condensates: quicksilver_rime:']],
    ['acid_mist', 'vitriol_condensate', 'faetouched:vitriol', 'quicksilver_condensate', ['condensates: acid_mist:', 'condensates: acid_mist (scalding steam):']]
  ]
  for (const [id, cond, fluid, wrong, expect] of RULES) {
    const i0 = usrc.indexOf("id: '" + id + "'")
    const tag = "result: { gas: '" + cond + "', layers: 'same' }"
    const i1 = usrc.indexOf(tag, i0)
    if (i0 < 0 || i1 < 0) throw new Error('rule ' + id + ' not found in the startup script')
    const seg = usrc.slice(i0, i1 + tag.length)
    add(id + '-straight-fluid', id + ' makes the fluid source straight from the gas again', seg, seg.split(tag).join("result: { fluid: '" + fluid + "' }"), expect.concat(['condensates: no rule makes a fluid source']), 'startup')
    add(id + '-half', id + ' makes 4 layers of condensate for the 8 it used', seg, seg.split(tag).join("result: { gas: '" + cond + "', ratio: 0.5 }"), expect, 'startup')
    add(id + '-wrong-gas', id + ' makes ' + wrong + ' instead of ' + cond, seg, seg.split(tag).join("result: { gas: '" + wrong + "', layers: 'same' }"), expect, 'startup')
  }
  // --- The four condensates: settle fluid, settle time, tint, density order, interval ---
  const G = [
    ['moonwater_condensate', 'Moonwater Condensate', 5500, 'faetouched:moonwater', 'faetouched:vitriol', '0xD8D0FF', '0xD8D0FE'],
    ['vitriol_condensate', 'Vitriol Condensate', 6500, 'faetouched:vitriol', 'faetouched:moonwater', '0xC8D86A', '0xC8D86B'],
    ['vermilion_condensate', 'Vermilion Condensate', 9000, 'faetouched:vermilion', 'faetouched:quicksilver', '0xC8302C', '0xC8302D'],
    ['quicksilver_condensate', 'Quicksilver Condensate', 10000, 'faetouched:quicksilver', 'faetouched:vermilion', '0xC8CED6', '0xC8CED7']
  ]
  for (const [key, name, dens, fluid, other, tint, badTint] of G) {
    const settle = "settles: { into: { fluid: '" + fluid + "' }, after: 20 }"
    const own = ['condensates: ' + key + ': a full cell still for 20 ticks', 'condensates: the table holds the four fluid condensates']
    add(key + '-settle-fluid', key + ' settles into ' + other + ' instead of its own fluid', settle, "settles: { into: { fluid: '" + other + "' }, after: 20 }", own, 'startup')
    add(key + '-settle-19', key + ' settles after 19 ticks', settle, settle.split('after: 20').join('after: 19'), own, 'startup')
    add(key + '-settle-21', key + ' settles after 21 ticks', settle, settle.split('after: 20').join('after: 21'), own, 'startup')
    add(key + '-tint', key + ' has a tint one off its fluid\'s', "key: '" + key + "', name: '" + name + "', density: " + dens + ", dir: -1, interval: 1, tint: " + tint + ",", "key: '" + key + "', name: '" + name + "', density: " + dens + ", dir: -1, interval: 1, tint: " + badTint + ",", ["condensates: each condensate's cloud tint"], 'startup')
    add(key + '-interval-2', key + ' flows at interval 2', "key: '" + key + "', name: '" + name + "', density: " + dens + ", dir: -1, interval: 1,", "key: '" + key + "', name: '" + name + "', density: " + dens + ", dir: -1, interval: 2,", ['condensates: the table holds the four fluid condensates'], 'startup')
  }
  const dens = (key, name, from, to, why, expect) => add(key + '-density-' + to, why, "key: '" + key + "', name: '" + name + "', density: " + from + ",", "key: '" + key + "', name: '" + name + "', density: " + to + ",", expect, 'startup')
  const ORDER = ['condensates: the table holds the four fluid condensates', 'condensates: the density order of the sinking liquids', 'quest gases: the table holds the 17 gases']
  dens('quicksilver_condensate', 'Quicksilver Condensate', 10000, 7000, 'quicksilver condensate lighter than argent', ORDER)
  dens('vermilion_condensate', 'Vermilion Condensate', 9000, 7000, 'vermilion condensate lighter than argent', ORDER)
  dens('vitriol_condensate', 'Vitriol Condensate', 6500, 8500, 'vitriol condensate heavier than argent', ORDER)
  dens('moonwater_condensate', 'Moonwater Condensate', 5500, 4500, 'moonwater condensate lighter than condensate', ORDER)
  dens('vitriol_condensate', 'Vitriol Condensate', 6500, 5500, 'vitriol condensate as heavy as moonwater condensate', ['condensates: the table holds the four fluid condensates', 'condensates: the density order of the sinking liquids'])
  // --- The fluids' own textures: the cloud models follow the fluid's builder kind ---
  add('moonwater-fluid-thick', 'moonwater is a thick fluid, so its still texture is not the cloud models\'', "e.create(gasId('moonwater'), 'thin')", "e.create(gasId('moonwater'), 'thick')", ['condensates: every gas has a blockstate'], 'startup')
  add('vermilion-fluid-thin', 'vermilion is a thin fluid, so its still texture is not the cloud models\'', "e.create(gasId('vermilion'), 'thick')", "e.create(gasId('vermilion'), 'thin')", ['condensates: every gas has a blockstate'], 'startup')
  // --- The side-face fix ---
  add('side-transparent-true', 'the cloud blocks are transparent again: faces toward the same block are culled whatever the layers', '      .transparent(false)' + NL, '      .transparent(true)' + NL, ['side faces: every cloud block ends with transparent(false)'], 'startup')
  add('side-no-override', 'the transparent(false) line is gone, so defaultTranslucent\'s true stands', '      .transparent(false)' + NL + '      .notSolid()', '      .notSolid()', ['side faces: every cloud block ends with transparent(false)'], 'startup')
  // --- The engine: the density swap and the settle fluid ---
  add('swap-sinking-inverted', 'a sinking gas passes the lighter gases only when it is lighter (inverted)', 'function gasPasses(g, h) { return g.dir > 0 ? g.density < h.density : g.density > h.density }', 'function gasPasses(g, h) { return g.dir > 0 ? g.density < h.density : g.density < h.density }', ['condensates: the density order of all 17 gases', 'density order: a shuffled column of all 17 gases'])
  add('settle-shared-fluid', 'every settling gas turns into water (one shared source state)', "g.settle.state = Fluid.getType(g.settle.fluid).defaultFluidState().createLegacyBlock()", "g.settle.state = Fluid.getType('minecraft:water').defaultFluidState().createLegacyBlock()", ['condensates: moonwater_condensate: a full cell still for 20 ticks', 'condensates: vitriol_condensate: a full cell still for 20 ticks', 'condensates: vermilion_condensate: a full cell still for 20 ticks', 'condensates: quicksilver_condensate: a full cell still for 20 ticks'])
  // --- The slice 5 review fixes (EntityMixin renames getStringUUID; isEquipped(fn) binds the Item overload) ---
  add('mask-getuuid', 'the mask cache asks for getUUID(), which scripts do not have', 'String(ent.getStringUuid())', 'String(ent.getUUID())', ['K5: the cloud effect callback must not throw'], 'startup')
  add('curios-function', 'isEquipped is given a function, which binds the Item overload', 'for (var i = 0; i < itemIds.length; i++) if (handler.isEquipped(itemIds[i]) == true) return true' + NL + '    return false', 'return handler.isEquipped(function (st) { return itemIds.indexOf(String(st.id)) >= 0 }) == true', ['K5'], 'startup')
  // --- B: BlockState.equals is not callable from scripts, so gasSameState compares the states' text ---
  const SAME = 'function gasSameState(a, b) { return String(a) == String(b) }'
  add('same-state-equals', 'gasSameState calls BlockState.equals again (the stub\'s states have none, so the run throws, as the game did)', SAME, 'function gasSameState(a, b) { return a.equals(b) }', [])
  add('same-state-identity', 'gasSameState compares by identity, so two equal states differ', SAME, 'function gasSameState(a, b) { return a === b }', ['B: the stub'])
  add('same-state-true', 'gasSameState says every pair is the same state', SAME, 'function gasSameState(a, b) { return true }', ['B: the stub', 'R8: a waterlogged block', 'R32: flowing water and a waterlogged block never freeze'])
  // --- The assets: models, blockstates, textures ---
  const A = 'models/block/'
  addAsset('asset-vitriol-texture', 'a vitriol condensate model uses the thick texture', A + 'vitriol_condensate_layer_down_5.json', '"gas": "kubejs:block/thin_fluid_still"', '"gas": "kubejs:block/thick_fluid_still"', ['condensates: every gas has a blockstate'])
  addAsset('asset-vermilion-particle', 'a vermilion condensate model has the wrong particle texture', A + 'vermilion_condensate_layer_down_2.json', '"particle": "kubejs:block/thick_fluid_still"', '"particle": "kubejs:block/thin_fluid_still"', ['condensates: every gas has a blockstate'])
  addAsset('asset-quicksilver-parent', 'a quicksilver condensate model has the wrong layer parent', A + 'quicksilver_condensate_layer_down_8.json', '"parent": "faetouched:block/gas_layer_down_8"', '"parent": "faetouched:block/gas_layer_down_7"', ['condensates: every gas has a blockstate'])
  addAsset('asset-moonwater-variant', 'the moonwater blockstate maps 3 layers to the 2-layer model', 'blockstates/moonwater_condensate_cloud.json', '"model": "faetouched:block/moonwater_condensate_layer_down_3"', '"model": "faetouched:block/moonwater_condensate_layer_down_2"', ['condensates: every gas has a blockstate'])
  addAsset('asset-water-texture', 'the water condensate model uses a thin texture', A + 'condensate_layer_down_2.json', '"gas": "minecraft:block/water_still"', '"gas": "kubejs:block/thin_fluid_still"', ['condensates: every gas has a blockstate'])
  addAsset('asset-zephyr-down', 'a rising gas maps a layer to a down model', 'blockstates/zephyr_cloud.json', '"model": "faetouched:block/gas_layer_up_1"', '"model": "faetouched:block/gas_layer_down_1"', ['condensates: every gas has a blockstate'])
  addAsset('asset-layer-height', 'the 3-layer up model is 7 high', A + 'gas_layer_up_3.json', '"from": [0, 10, 0]', '"from": [0, 9, 0]', ['condensates: the 16 layer models'])
  addAsset('asset-no-cullface', 'a layer model loses the cullface of a side face', A + 'gas_layer_down_4.json', '"cullface": "north"', '"cullface": "up"', ['condensates: the 16 layer models'])
  addAsset('asset-no-tint', 'a layer model loses the tint of a side face', A + 'gas_layer_down_6.json', '"uv": [0, 4, 16, 16],' + NL + '          "texture": "#gas",' + NL + '          "tintindex": 0,' + NL + '          "cullface": "south"', '"uv": [0, 4, 16, 16],' + NL + '          "texture": "#gas",' + NL + '          "cullface": "south"', ['condensates: the 16 layer models'])
  return m
}
// Prepares an asset mutant: a copy of the blockstates and block models with the one change; returns { n, root }.
module.exports.prepareAsset = function (m, dir, serverPath) {
  const real = path.resolve(path.dirname(serverPath), '..', 'assets', 'faetouched')
  const root = path.join(dir, 'assets-' + m.name)
  fs.rmSync(root, { recursive: true, force: true })
  for (const sub of ['blockstates', path.join('models', 'block')]) fs.cpSync(path.join(real, sub), path.join(root, sub), { recursive: true })
  const f = path.join(root, m.asset)
  const t = fs.readFileSync(f, 'utf8')
  const n = t.split(m.from).length - 1
  if (n === 1) fs.writeFileSync(f, t.split(m.from).join(m.to))
  return { n, root }
}
