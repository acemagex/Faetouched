// The scenarios record.js runs. Each is plain data in the form the fixtures hold (README.md): levels made of block lines and
// gas lines, and actions at ticks. `expect` is checked while recording and is not written out:
//   fires: rule ids that must fire; never: rule ids that must not; drained: the queue must (true) or must not (false) end empty.
// gases(table) is called with the reaction table, so a rule added to the pack without a scenario stops the recording.

const RULES = {
  R1: 'condensation', R2: 'ignition', R3: 'dissolving', R4: 'annihilation', R5: 'souring', R6: 'evaporation', R7: 'souring_reek',
  R8: 'vitriol_scrub', R9: 'moonwater_ice', R10: 'moonwater_rime', R11: 'quicksilver_ice', R12: 'quicksilver_rime', R13: 'thaw',
  R14: 'frost_condensation', R15: 'fouling', R16: 'afterdamp', R17: 'burn_off', R18: 'sweetening', R19: 'acid_mist',
  R20: 'recombination', R21: 'sublimate', R22: 'hepar', R23: 'thaw_ultrawarm', R24: 'bleaching', R25: 'grounding',
  R26: 'quenching_wind', R27: 'ventilation', R28: 'flash_boil', R29: 'smothering', R30: 'snuffing', R31: 'fertilizing',
  R32: 'freezing', R33: 'ice_formation', R34: 'sublimation', R35: 'fading', R36: 'thunder_flash', R37: 'cooling',
  R38: 'slow_cooling', R39: 'ice_melt', R40: 'scorching'
}

const RISING = ['steam', 'hydrogen', 'glimmermist', 'zephyr', 'firedamp', 'scalding_steam']
const SINKING = ['bog_miasma', 'carbon_dioxide', 'chlorine', 'condensate', 'reek', 'rime', 'argent', 'moonwater_condensate',
  'vitriol_condensate', 'vermilion_condensate', 'quicksilver_condensate']
const GASES = RISING.concat(SINKING)
const SETTLING = ['condensate', 'moonwater_condensate', 'vitriol_condensate', 'vermilion_condensate', 'quicksilver_condensate']
const STONE = 'minecraft:stone'
const LEAVES = 'minecraft:oak_leaves[persistent=true]'
const NETHER = { dimension: 'minecraft:the_nether', ultraWarm: true }

// The blocks that stand for each partner of the table. `no`: blocks close to the partner that must not match it.
const FLAMES = {
  '#minecraft:fire': ['minecraft:fire'],
  '#minecraft:campfires': ['minecraft:campfire[facing=east,lit=true]'],
  '#minecraft:candles': ['minecraft:candle[candles=3,lit=true]']
}
const PARTNER_BLOCKS = Object.assign({
  '#minecraft:ice': ['minecraft:ice', 'minecraft:packed_ice', 'minecraft:blue_ice'],
  '#minecraft:lava': ['minecraft:lava'],
  '#minecraft:water': ['minecraft:water', 'minecraft:water[level=1]', 'minecraft:oak_stairs[waterlogged=true]'],
  '#minecraft:crops': ['minecraft:wheat[age=5]'],
  'agricraft:crop': ['agricraft:crop[lavalogged=false]']
}, FLAMES)
const UNLIT = ['minecraft:campfire[facing=east,lit=false]', 'minecraft:candle[candles=3,lit=false]', 'minecraft:torch']
const NOT_PARTNER = {
  ignition: UNLIT, afterdamp: UNLIT, thaw: UNLIT, burn_off: UNLIT, scorching: UNLIT, snuffing: UNLIT,
  vitriol_scrub: ['minecraft:water[level=1]', 'minecraft:oak_stairs[waterlogged=true]'],
  freezing: ['minecraft:water[level=1]', 'minecraft:oak_stairs[waterlogged=true]'],
  ice_melt: ['minecraft:packed_ice', 'minecraft:blue_ice'], fertilizing: ['minecraft:wheat[age=7]', 'agricraft:crop[lavalogged=true]']
}

// A level under construction. Coordinates are block coordinates; cells outside the size count as blocked.
class Level {
  constructor(size, opts) { Object.assign(this, { size, dimension: 'minecraft:overworld', ultraWarm: false, blocks: [], gas: [] }, opts || {}); this.filled = new Set() }
  fill(state, x1, y1, z1, x2, y2, z2) {
    if (x2 === undefined) { x2 = x1; y2 = y1; z2 = z1 }
    this.blocks.push([x1, y1, z1, x2, y2, z2, state].join(' '))
    for (let x = x1; x <= x2; x++) for (let y = y1; y <= y2; y++) for (let z = z1; z <= z2; z++) this.filled.add([x, y, z].join())
    return this
  }
  put(gas, x, y, z, layers) { this.gas.push([x, y, z, gas + ':' + layers].join(' ')); this.filled.add([x, y, z].join()); return this }
  // Stone on every free side of the given cells, but not on the cells themselves.
  seal(cells) {
    const inside = new Set(cells.map(c => c.join()))
    for (const [x, y, z] of cells) for (const d of [[0, 1, 0], [0, -1, 0], [0, 0, -1], [1, 0, 0], [0, 0, 1], [-1, 0, 0]]) {
      const n = [x + d[0], y + d[1], z + d[2]]
      if (!inside.has(n.join()) && !this.filled.has(n.join())) this.fill(STONE, ...n)
    }
    return this
  }
  // A stone shell around the box, its inside left free; roof: another block for the top.
  shell(x1, y1, z1, x2, y2, z2, roof) {
    this.fill(STONE, x1, y1, z1, x2, y1, z2)
    this.fill(roof || STONE, x1, y2, z1, x2, y2, z2)
    this.fill(STONE, x1, y1 + 1, z1, x1, y2 - 1, z2).fill(STONE, x2, y1 + 1, z1, x2, y2 - 1, z2)
    this.fill(STONE, x1 + 1, y1 + 1, z1, x2 - 1, y2 - 1, z1).fill(STONE, x1 + 1, y1 + 1, z2, x2 - 1, y2 - 1, z2)
    return this
  }
}

// The scenarios' own random numbers (layouts only), apart from the engine's.
function layoutRandom(n) { let s = (n * 2654435761 + 12345) >>> 0; return k => { s = (Math.imul(s, 1664525) + 1013904223) >>> 0; return Math.floor(s / 4294967296 * k) } }

const list = v => (Array.isArray(v) ? v : [v])
const condNames = r => list(r.with).filter(w => w.condition).map(w => w.condition)

// The level settings under which a rule's conditions hold, and the roof that lets them.
function conditionSetup(names) {
  const o = {}
  let roof = STONE
  for (const n of names) {
    if (n === 'ultrawarm') Object.assign(o, NETHER)
    else if (n === 'day') o.day = true
    else if (n === 'sky') roof = 'minecraft:glass'
    else if (n === 'storm') { o.thunder = true; o.raining = true; roof = 'minecraft:light[level=0]' } else if (n === 'warm') o.temperature = 2
    else if (n !== 'always') throw new Error('scenarios: no setup for condition ' + n)
  }
  return { o, roof }
}

function partnersOf(r) {
  const out = []
  for (const w of list(r.with)) {
    if (w.gas) out.push({ gas: w.gas })
    else if (w.block || w.fluid) {
      const ref = w.block || w.fluid
      let blocks = PARTNER_BLOCKS[ref] || (ref[0] === '#' ? null : [ref])
      if (!blocks) throw new Error('scenarios: rule ' + r.id + ' has partner ' + ref + ', and no block stands for it')
      if (w.source) blocks = blocks.slice(0, 1)
      blocks.forEach(b => out.push({ block: b }))
    }
  }
  return out
}

function ruleScenarios(r) {
  const out = []
  const conds = condNames(r)
  const { o, roof } = conditionSetup(conds)
  const min = r.minLayers || 1
  const slow = r.chance !== undefined && r.chance <= 0.02
  const A = [2, 2, 2]
  const B = [3, 2, 2]
  const crop = b => (/^agricraft/.test(b) ? { crops: ['3 2 2 0'] } : {})
  const add = (name, about, level, wakes, expect, ticks) => out.push({ id: r.id + '/' + name, about, seed: 100 + out.length, levels: [level], actions: wakes.map(c => '1 0 wake ' + c.join(' ')), ticks: ticks || (slow ? 8000 : 600), expect })
  const pocket = (extra) => new Level([6, 5, 5], Object.assign({}, o, extra || {}))
  const partners = partnersOf(r)

  if (partners.length === 0) {
    // Condition rules: one sealed cell under a roof that lets the condition through.
    const cell = (L, extra, top) => { const l = pocket(extra); l.fill(top || roof, 2, 3, 2); l.put(r.gas, ...A, L); return l.seal([A]) }
    const sizes = slow ? [1, 2] : [8, 5, 1]
    sizes.forEach(L => add('layers-' + L, r.gas + ' at ' + L + ' layers where the conditions hold', cell(L), [A], { fires: [r.id] }))
    const room = pocket().fill(roof, 2, 3, 1, 2, 3, 3).put(r.gas, 2, 2, 1, 4).put(r.gas, 2, 2, 3, 7)
    room.seal([[2, 2, 1], [2, 2, 2], [2, 2, 3]])
    add('spill', 'two cells with a free one between them, so products spill and spread', room, [[2, 2, 1], [2, 2, 3]], { fires: [r.id] })
    const off = (name, about, extra, top) => add('not-' + name, about, cell(8, extra, top), [A], { never: [r.id] }, 300)
    if (conds.includes('ultrawarm')) off('overworld', 'an ordinary dimension', { dimension: 'minecraft:overworld', ultraWarm: false })
    if (conds.includes('day')) { off('night', 'open sky by night', { day: false }); off('storm', 'day in a thunderstorm counts as dark', { thunder: true, raining: true }) }
    if (conds.includes('sky')) { off('stained-glass', 'a stained glass roof shades', {}, 'minecraft:red_stained_glass'); off('tinted-glass', 'tinted glass passes no light', {}, 'minecraft:tinted_glass'); off('leaves-above', 'a leaf block above the glass dims the light', { blocks: ['2 4 2 2 4 2 ' + LEAVES] }) }
    if (conds.includes('storm')) { off('dry', 'thunder with no rain', { raining: false }); off('rain-only', 'rain with no thunder', { thunder: false }); off('snow', 'a biome that snows', { precipitation: 'snow' }); off('glass-roof', 'glass shelters', {}, 'minecraft:glass') }
    if (conds.includes('warm')) { off('mild', 'a biome at 0.8', { temperature: 0.8 }); off('jungle', 'a biome at 0.95', { temperature: 0.95 }) }
    if (r.skipUltraWarm) off('ultrawarm', 'an ultrawarm dimension', NETHER)
    return out
  }

  partners.forEach((p, i) => {
    const tag = p.gas ? p.gas : p.block.replace(/^[a-z]+:/, '').replace(/[^a-z0-9=]+/g, '-').replace(/-$/, '')
    const pair = (L, pl, extra) => {
      const l = pocket(Object.assign(p.block ? crop(p.block) : {}, extra || {}))
      l.put(r.gas, ...A, L)
      if (p.gas) l.put(p.gas, ...B, pl); else l.fill(p.block, ...B)
      return l.seal([A, B])
    }
    const lone = p.gas ? { fires: [r.id] } : { fires: [r.id] }
    add(tag, r.gas + ' (8) beside ' + (p.gas || p.block), pair(8, 8), [A], lone)
    if (p.gas) {
      add(tag + '-woken-by-partner', 'only the partner gas is woken, so the rule is reached from its side', pair(8, 8), [B], lone)
      add(tag + '-1-layer', 'a partner of one layer, less than some rules take', pair(8, 1), [A, B], lone)
    }
    if (i > 0) return
    if (min < 8) for (const L of [3, 5]) if (L >= min) add(tag + '-from-' + L, 'an odd number of layers', pair(L, 8), [A], lone)
    if (min > 1) add('below-minimum', 'one layer too few', pair(min - 1, 8), [A, B].slice(0, p.gas ? 2 : 1), { never: [r.id] }, 200)
    if (r.skipUltraWarm) add('not-ultrawarm', 'an ultrawarm dimension', pair(8, 8, NETHER), [A], { never: [r.id] }, 200)
    // A room, where the gas moves, meets the partner in the middle and the products spread.
    for (const seed of [1, 2]) {
      const l = new Level([7, 6, 7], Object.assign({}, o, p.block && /^agricraft/.test(p.block) ? { crops: ['3 2 3 0'] } : {})).shell(0, 0, 0, 6, 5, 6)
      const actions = ['1 0 add 2 2 2 ' + r.gas + ' 20']
      if (p.block) l.fill(p.block, 3, 2, 3); else actions.push('1 0 add 4 3 4 ' + p.gas + ' 20')
      out.push({ id: r.id + '/room-' + seed, about: 'a sealed 5x4x5 room with 20 layers of ' + r.gas + (p.gas ? ' and 20 of ' + p.gas : ' and ' + p.block + ' in the middle'), seed: 7000 + seed, levels: [l], actions, ticks: 400, expect: {} })
    }
  })
  for (const b of NOT_PARTNER[r.id] || []) {
    const l = pocket(/lavalogged=true/.test(b) ? { crops: ['3 2 2 0'] } : {}).put(r.gas, ...A, 8).fill(b, ...B).seal([A, B])
    add('not-' + b.replace(/^[a-z]+:/, '').replace(/[^a-z0-9=]+/g, '-').replace(/-$/, ''), b + ' is no partner', l, [A], { never: [r.id] }, 200)
  }
  return out
}

// Cases about more than one rule, or about how reactions are carried out.
function reactionScenarios() {
  const out = []
  const add = (id, about, seed, level, actions, ticks, expect) => out.push({ id, about, seed, levels: list(level), actions, ticks, expect: expect || {} })
  const six = [[2, 3, 2], [2, 1, 2], [2, 2, 1], [3, 2, 2], [2, 2, 3], [1, 2, 2]]
  const around = (gas, layers, blocks, opts) => { const l = new Level([5, 5, 5], opts).put(gas, 2, 2, 2, layers); six.forEach((c, i) => { if (blocks[i]) l.fill(blocks[i], ...c) }); return l.seal([[2, 2, 2]].concat(six.filter((c, i) => blocks[i]))) }
  const W = '1 0 wake 2 2 2'
  add('partner-order/six-fires', 'fires on all six sides go out in the order the sides are read', 11, around('carbon_dioxide', 8, Array(6).fill('minecraft:fire')), [W], 600, { fires: ['smothering'] })
  add('partner-order/six-waters', 'rime freezes four of six waters, two layers each', 12, around('rime', 8, Array(6).fill('minecraft:water')), [W], 600, { fires: ['freezing'] })
  add('partner-order/flames', 'the first flame on the sides decides for hydrogen', 13, around('hydrogen', 4, [null, 'minecraft:lava', 'minecraft:fire', null, 'minecraft:campfire[facing=east,lit=true]', null]), [W], 100, { fires: ['ignition'] })
  add('rule-order/melt-before-cool', 'plain ice and water: the ice melts (R39) before the steam cools (R37)', 14, around('scalding_steam', 8, ['minecraft:ice', 'minecraft:water', null, null, null, null]), [W], 200, { fires: ['ice_melt', 'cooling'] })
  const argent = new Level([5, 5, 5]).put('argent', 2, 2, 2, 8).put('reek', 3, 2, 2, 8).put('rime', 1, 2, 2, 8).fill('minecraft:ice', 2, 2, 1).seal([[2, 2, 2], [3, 2, 2], [1, 2, 2], [2, 2, 1]])
  for (const seed of [15, 16, 17]) add('rule-order/argent-' + seed, 'argent beside reek, ice and rime: R20 rolls first, a failed roll falls through to R11', seed, argent, [W], 200, {})
  const cond = new Level([5, 5, 5]).put('condensate', 2, 2, 2, 8).put('rime', 3, 2, 2, 8).fill('minecraft:lava', 2, 2, 1).seal([[2, 2, 2], [3, 2, 2], [2, 2, 1]])
  add('rule-order/condensate', 'condensate beside lava and rime: table order picks R28', 18, cond, [W], 200, { fires: ['flash_boil'] })

  // Bleaching: every listed kind, the exceptions, and the edge of the sphere.
  const dyed = ['minecraft:red_wool', 'minecraft:blue_carpet', 'twilightforest:coronation_carpet', 'biomeswevegone:cattail_thatch_carpet', 'minecraft:orange_terracotta', 'minecraft:terracotta', 'minecraft:lime_concrete', 'minecraft:cyan_concrete_powder', 'minecraft:red_glazed_terracotta', 'minecraft:red_stained_glass', 'minecraft:white_wool', 'minecraft:red_bed']
  const bl = new Level([9, 9, 9]).put('glimmermist', 4, 4, 4, 8).put('chlorine', 5, 4, 4, 8)
  const near = []
  for (let x = 2; x <= 6; x++) for (let y = 2; y <= 6; y++) for (let z = 2; z <= 6; z++) if ((x - 4) ** 2 + (y - 4) ** 2 + (z - 4) ** 2 <= 4 && !(y === 4 && z === 4 && (x === 4 || x === 5))) near.push([x, y, z])
  near.forEach((c, i) => bl.fill(dyed[i % dyed.length], ...c))
  bl.fill('minecraft:red_wool', 6, 5, 4).fill('minecraft:red_wool', 6, 6, 4).fill('minecraft:red_wool', 7, 4, 4)
  bl.seal([[4, 4, 4], [5, 4, 4]])
  const corner = new Level([4, 4, 4]).put('glimmermist', 1, 1, 1, 8).put('chlorine', 2, 1, 1, 8).fill('minecraft:red_wool', 0, 1, 1).fill('minecraft:red_wool', 1, 0, 1).seal([[1, 1, 1], [2, 1, 1]])
  add('bleach/world-edge', 'the sphere reaches past the edge of the world', 26, corner, ['1 0 wake 1 1 1'], 400, { fires: ['bleaching'] })
  add('nether/ice-melt', 'ice melted in the Nether leaves air, not water', 27, new Level([6, 5, 5], NETHER).put('scalding_steam', 2, 2, 2, 8).fill('minecraft:ice', 3, 2, 2).seal([[2, 2, 2], [3, 2, 2]]), [W], 200, { fires: ['ice_melt'] })
  add('held/reaction', 'a held cell still reacts, and tries again after a failed roll', 28, new Level([6, 5, 5]).put('hydrogen', 2, 2, 2, 8).put('reek', 3, 2, 2, 8).seal([[2, 2, 2], [3, 2, 2]]), ['1 0 hold 2 2 2 400', '1 0 hold 3 2 2 400', W], 300, { fires: ['hepar'] })
  add('bleach/every-kind', 'porous dyed blocks within two blocks turn plain; glass, glazed terracotta, beds, thatch and blocks farther off stay', 21, bl, ['1 0 wake 4 4 4'], 400, { fires: ['bleaching'] })

  // Explosions: the cap of two ignitions a tick, priming, and a chain.
  const row = new Level([20, 5, 5])
  for (let i = 0; i < 6; i++) row.put('hydrogen', 1 + i * 3, 2, 2, 2).fill('minecraft:fire', 1 + i * 3, 1, 2)
  row.seal([0, 1, 2, 3, 4, 5].flatMap(i => [[1 + i * 3, 2, 2], [1 + i * 3, 1, 2]]))
  add('explosions/cap', 'six pockets of hydrogen catch fire at once: two ignite each tick', 22, row, [0, 1, 2, 3, 4, 5].map(i => '1 0 wake ' + (1 + i * 3) + ' 2 2'), 60, { fires: ['ignition'] })
  for (const gas of ['hydrogen', 'firedamp']) for (const layers of [2, 8]) {
    const c = new Level([14, 5, 5])
    const cells = []
    for (let x = 1; x <= 11; x++) { c.put(gas, x, 2, 2, layers); cells.push([x, 2, 2]) }
    c.fill('minecraft:fire', 12, 2, 2).seal(cells.concat([[12, 2, 2]]))
    add('explosions/chain-' + gas + '-' + layers, 'a line of ' + gas + ' at ' + layers + ' layers with a fire at one end', 23, c, ['1 0 wake 11 2 2'], 200, { fires: [gas === 'hydrogen' ? 'ignition' : 'afterdamp'] })
  }
  const blast = new Level([9, 9, 9]).shell(0, 0, 0, 8, 8, 8)
  add('explosions/outside-blast', 'a blast from outside primes hydrogen and firedamp and destroys other gas', 24, blast, ['1 0 add 3 3 3 hydrogen 16', '1 0 add 5 3 5 firedamp 16', '1 0 add 4 2 4 carbon_dioxide 24', '60 0 explode 4 4 4 4 false tnt'], 400, { fires: ['ignition'] })

  // Soaks: random rooms with random gases, partners and disturbances, every rule on.
  for (let n = 1; n <= 12; n++) out.push(soak('soak-reactions/' + n, n, true))
  return out
}

function soak(id, n, reactions) {
  const r = layoutRandom(n + (reactions ? 0 : 500))
  const l = new Level([11, 11, 11], n % 4 === 0 ? NETHER : { day: n % 2 === 0, temperature: n % 3 === 0 ? 2 : 0.8 }).shell(0, 0, 0, 10, 10, 10, n % 2 === 0 ? 'minecraft:glass' : STONE)
  const c = () => [1 + r(9), 1 + r(9), 1 + r(9)].join(' ')
  for (let i = 0; i < 14; i++) l.fill(r(3) === 0 ? LEAVES : STONE, ...[1 + r(9), 1 + r(9), 1 + r(9)])
  for (let i = 0; i < 4; i++) { const x = 1 + r(6), y = 2 + r(7), z = 1 + r(6); l.fill(r(2) ? STONE : 'minecraft:iron_bars', x, y, z, x + r(4), y, z + r(4)) }
  if (reactions) for (const b of ['minecraft:ice', 'minecraft:water', 'minecraft:lava', 'minecraft:fire', 'minecraft:iron_block', 'minecraft:candle[candles=2,lit=true]', 'minecraft:wheat[age=1]']) if (r(3)) l.fill(b, ...[1 + r(9), 1 + r(9), 1 + r(9)])
  const actions = []
  for (let i = 0; i < 7; i++) actions.push('1 0 add ' + c() + ' ' + GASES[r(GASES.length)] + ' ' + (3 + r(28)))
  for (let i = 0; i < 6; i++) actions.push((60 + i * 45) + ' 0 ' + (r(2) ? 'break ' + c() : 'add ' + c() + ' ' + GASES[r(GASES.length)] + ' ' + (1 + r(12))))
  return { id, about: 'a random 9x9x9 room, seven gases, six disturbances' + (reactions ? ', partner blocks' : ''), seed: 90000 + n, reactions, levels: [l], actions, ticks: 700, expect: {} }
}

// Movement, with the reaction table emptied: what the engine core must match before it has any reaction.
function movementScenarios() {
  const out = []
  const add = (id, about, seed, level, actions, ticks, expect) => out.push({ id, about, seed, reactions: false, levels: list(level), actions, ticks, expect: expect || {} })
  const wakes = cells => cells.map(c => '1 0 wake ' + c.join(' '))
  const up = g => RISING.includes(g)

  GASES.forEach((g, i) => {
    add('open/' + g, up(g) ? 'released in the open: rises, drifts and thins out at the top of the world' : 'released above a floor with a hole: pools, drains and falls out of the world', 300 + i,
      up(g) ? new Level([11, 16, 11]) : new Level([11, 12, 11]).fill(STONE, 0, 2, 0, 10, 2, 10).fill('minecraft:air', 7, 2, 5),
      ['1 0 add 5 ' + (up(g) ? 1 : 10) + ' 5 ' + g + ' 40'], 3000, {})
  })
  for (const seed of [1, 2]) {
    const cone = (g, y) => add('plume/' + g + '-' + seed, 'eight layers every ten ticks for 100 ticks, in a tall open space', 400 + seed, new Level([17, 40, 17]), Array.from({ length: 10 }, (_, i) => (1 + i * 10) + ' 0 add 8 ' + y + ' 8 ' + g + ' 8'), 260)
    cone('steam', 1); cone('chlorine', 38)
  }

  // Rooms: a roof or floor with a way out near, far and round a corner.
  for (const g of ['steam', 'carbon_dioxide']) {
    const s = up(g)
    const roof = s ? 6 : 5
    const start = s ? 5 : 6
    for (const [name, x, z] of [['1-away', 5, 4], ['3-away', 7, 4], ['4-away', 8, 4], ['corner', 5, 5]]) add('hole/' + g + '-' + name, 'a plate with one hole; gas starts against it', 420, new Level([9, 12, 9]).fill(STONE, 0, roof, 0, 8, roof, 8).fill('minecraft:air', x, roof, z), ['1 0 add 4 ' + start + ' 4 ' + g + ' 13'], 3000)
    add('hole/' + g + '-out-of-reach', 'the hole is out of the flow search, so only pressure can find it', 421, new Level([13, 12, 3]).fill(STONE, 0, roof, 0, 12, roof, 2).fill('minecraft:air', 12, roof, 1), ['1 0 add 1 ' + start + ' 1 ' + g + ' 48'], 3000)
    add('seam/' + g, 'a sealed box: nothing slips past the seam of wall and roof', 422, new Level([9, 9, 9]).shell(1, 1, 1, 7, 6, 7), ['1 0 add 2 3 2 ' + g + ' 40'], 3000, { drained: true })
    // Communicating vessels: a U-shaped tunnel.
    const u = new Level([11, 11, 3]).fill(STONE, 0, 0, 0, 10, 10, 2)
    const a = s ? [1, 8] : [2, 9]
    u.fill('minecraft:air', 1, a[0], 1, 1, a[1], 1).fill('minecraft:air', 9, a[0], 1, 9, a[1], 1)
    u.fill('minecraft:air', 1, s ? 1 : 9, 1, 9, s ? 1 : 9, 1)
    add('pressure/u-tube-' + g, 'gas fills one arm of a U and climbs the other', 423, u, ['1 0 add 1 ' + (s ? 7 : 3) + ' 1 ' + g + ' 48', '300 0 add 1 ' + (s ? 7 : 3) + ' 1 ' + g + ' 40', '600 0 add 1 ' + (s ? 2 : 8) + ' 1 ' + g + ' 40'], 3000)
  }
  // Pressure limits: a long tunnel past the reach of one search, and more searches than a tick allows.
  const long = new Level([64, 5, 3]).fill(STONE, 0, 0, 0, 63, 4, 2).fill('minecraft:air', 1, 1, 1, 61, 1, 1).fill('minecraft:air', 61, 2, 1, 61, 3, 1)
  for (let x = 1; x <= 60; x++) long.put('steam', x, 1, 1, 8)
  add('pressure/reach', 'a full 60-cell tunnel under a shaft: only cells within 48 visits find it', 424, long, wakes([[1, 1, 1], [14, 1, 1], [30, 1, 1], [60, 1, 1]]), 1500)
  const many = new Level([24, 6, 24])
  const mw = []
  for (let i = 0; i < 8; i++) for (let j = 0; j < 8; j++) { many.shell(i * 3, 1, j * 3, i * 3 + 2, 4, j * 3 + 2); many.put('steam', i * 3 + 1, 3, j * 3 + 1, 8).put('steam', i * 3 + 1, 2, j * 3 + 1, 8); mw.push([i * 3 + 1, 3, j * 3 + 1], [i * 3 + 1, 2, j * 3 + 1]) }
  add('budget/updates', '128 cells due at once: 64 updates a tick', 425, many, wakes(mw), 60, { drained: true })
  const open = new Level([26, 6, 26])
  const ow = []
  for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) { open.shell(i * 8, 0, j * 8, i * 8 + 7, 3, j * 8 + 7); for (let x = 1; x <= 6; x++) for (let z = 1; z <= 6; z++) open.put('steam', i * 8 + x, 2, j * 8 + z, 7); ow.push([i * 8 + 3, 2, j * 8 + 3], [i * 8 + 4, 2, j * 8 + 4]) }
  add('budget/pressure', 'eighteen stuck cells search at once: 192 visits a tick, the rest wait', 426, open, wakes(ow), 100, { drained: true })

  // Density: every pair in its own shaft, two layouts; and one tall column holding every gas.
  for (const seed of [1, 2]) {
    const d = new Level([34, 9, 16])
    const dw = []
    let i = 0
    for (let a = 0; a < GASES.length; a++) for (let b = a + 1; b < GASES.length; b++, i++) {
      const x = 1 + (i % 17) * 2 - 1
      const z = Math.floor(i / 17) * 2
      const order = seed === 1 ? [a, b, a, b] : [b, b, a, a]
      d.fill(STONE, x, 0, z).fill(STONE, x, 8, z)
      order.forEach((g, k) => { d.put(GASES[g], x, 2 + k, z, 1 + (i + k * 3) % 8); dw.push([x, 2 + k, z]) })
      for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (let y = 1; y <= 7; y++) if (x + dx >= 0 && x + dx < 34 && z + dz >= 0 && z + dz < 16 && !d.filled.has([x + dx, y, z + dz].join())) d.fill(STONE, x + dx, y, z + dz)
    }
    add('density/pairs-' + seed, 'all 136 pairs of gases, each in a sealed shaft seven high', 430 + seed, d, wakes(dw), 1500, { drained: true })
    const tall = new Level([3, 40, 3]).shell(0, 0, 0, 2, 39, 2)
    const rnd = layoutRandom(seed)
    const order = GASES.slice()
    for (let k = order.length - 1; k > 0; k--) { const j = rnd(k + 1); const t = order[k]; order[k] = order[j]; order[j] = t }
    order.forEach((g, k) => tall.put(g, 1, 5 + k, 1, 1 + rnd(8)))
    add('density/all-gases-' + seed, 'all 17 gases in one shaft sort by weight', 432 + seed, tall, wakes(order.map((g, k) => [1, 5 + k, 1])), 3000)
  }
  for (const [a, b] of [['steam', 'hydrogen'], ['chlorine', 'steam'], ['reek', 'carbon_dioxide'], ['argent', 'rime']]) add('density/room-' + a + '-' + b, 'two gases released into one room', 436, new Level([9, 9, 9]).shell(0, 0, 0, 8, 8, 8), ['1 0 add 3 4 4 ' + a + ' 40', '1 0 add 5 4 4 ' + b + ' 40'], 1500)

  // Permeable runs, up to the cap of 64 blocks and past it.
  for (const g of ['steam', 'bog_miasma']) for (const n of [1, 2, 5, 30, 63, 64, 65]) {
    const l = new Level([3, n + 8, 3]).shell(0, 0, 0, 2, n + 7, 2).fill(LEAVES, 1, 4, 1, 1, 3 + n, 1)
    const y = up(g) ? 2 : n + 5
    l.put(g, 1, y, 1, 8)
    add('permeable/' + g + '-' + n, n + ' leaves between two rooms' + (n > 64 ? ': too many, the gas stays' : ''), 440, l, wakes([[1, y, 1]]), 600, { drained: true })
  }
  const swap = new Level([3, 12, 3]).shell(0, 0, 0, 2, 11, 2).fill('minecraft:oak_fence', 1, 4, 1, 1, 6, 1).put('steam', 1, 3, 1, 5).put('chlorine', 1, 7, 1, 6)
  add('permeable/swap', 'steam under chlorine with three fences between: they trade places through them', 441, swap, wakes([[1, 3, 1]]), 600)
  const side = new Level([15, 5, 3]).shell(0, 0, 0, 14, 3, 2)
  side.fill('minecraft:iron_bars', 4, 1, 1, 6, 2, 1).fill('minecraft:glass_pane', 10, 1, 1, 10, 2, 1)
  add('permeable/sideways', 'gas spreads along a corridor through bars and a pane', 442, side, ['1 0 add 1 1 1 steam 16', '1 0 add 13 2 1 carbon_dioxide 16'], 2000)
  const search = new Level([9, 6, 3]).shell(0, 0, 0, 8, 3, 2).fill('minecraft:air', 5, 3, 1).fill('minecraft:chain', 3, 2, 1).put('steam', 2, 2, 1, 3)
  add('permeable/flow-search', 'the way out lies behind a chain', 443, search, wakes([[2, 2, 1]]), 1000)
  const pu = new Level([12, 9, 3]).fill(STONE, 0, 0, 0, 11, 8, 2).fill('minecraft:air', 1, 1, 1, 10, 1, 1).fill('minecraft:air', 1, 2, 1, 1, 5, 1).fill('minecraft:air', 10, 2, 1, 10, 7, 1).fill(LEAVES, 4, 1, 1, 7, 1, 1).fill(LEAVES, 10, 3, 1, 10, 4, 1)
  add('permeable/pressure', 'a U-tube with leaves in its bottom and its far arm', 444, pu, ['1 0 add 1 3 1 steam 48', '200 0 add 1 3 1 steam 48'], 2000)

  const back = new Level([5, 7, 3]).fill(STONE, 0, 0, 0, 4, 6, 2)
  const full = [[1, 2, 1], [1, 3, 1], [1, 4, 1], [1, 5, 1], [2, 5, 1], [3, 5, 1]]
  full.forEach(c => back.put('steam', ...c, 8))
  back.fill(LEAVES, 3, 4, 1).fill('minecraft:air', 3, 3, 1)
  add('permeable/never-backward', 'a free cell higher than the stuck gas, but reached only by going down through a leaf: pressure does not', 445, back, wakes(full), 300, { drained: true })
  const wide = new Level([70, 4, 3]).shell(0, 0, 0, 69, 2, 2).fill(LEAVES, 2, 1, 1, 66, 1, 1).put('steam', 1, 1, 1, 8)
  add('permeable/sideways-too-long', '65 leaves along a corridor stop a spread', 446, wide, wakes([[1, 1, 1]]), 100, { drained: true })

  const last = new Level([5, 6, 3]).fill(STONE, 0, 0, 0, 4, 5, 2).put('steam', 1, 1, 1, 1).fill(LEAVES, 2, 1, 1).fill('minecraft:air', 3, 1, 1, 3, 3, 1)
  add('permeable/last-layer', 'one layer under a roof goes sideways through a leaf, since it can rise beyond it', 447, last, wakes([[1, 1, 1]]), 100, { drained: true })

  // Ceilings, the void and the Nether's own height.
  add('ceiling/world-top', 'rising gas already at the top of a 20-high world', 450, new Level([5, 20, 5]).put('glimmermist', 2, 19, 2, 8).put('steam', 2, 18, 2, 5), wakes([[2, 19, 2], [2, 18, 2]]), 600)
  add('ceiling/nether', 'the Nether thins rising gas from Y 120, below its top', 451, new Level([5, 130, 5], NETHER).put('steam', 2, 112, 2, 8).put('hydrogen', 2, 125, 2, 8), wakes([[2, 112, 2], [2, 125, 2]]), 600)
  add('ceiling/void', 'sinking gas on the lowest cell falls out of the world', 452, new Level([5, 6, 5]).put('argent', 2, 0, 2, 8).put('condensate', 1, 0, 1, 8), wakes([[2, 0, 2], [1, 0, 1]]), 100, { drained: true })

  // Settling into fluid.
  const well = (opts) => new Level([5, 6, 5], opts)
  for (const g of SETTLING) add('settle/' + g, 'a full still cell becomes fluid after 20 ticks', 460, well().put(g, 2, 2, 2, 8).seal([[2, 2, 2]]), wakes([[2, 2, 2]]), 100, { drained: true })
  add('settle/seven-layers', 'a cell that is not full never settles', 461, well().put('condensate', 2, 2, 2, 7).seal([[2, 2, 2]]), wakes([[2, 2, 2]]), 100, { drained: true })
  add('settle/nether', 'nothing settles in an ultrawarm dimension', 462, well(NETHER).put('moonwater_condensate', 2, 2, 2, 8).seal([[2, 2, 2]]), wakes([[2, 2, 2]]), 100, { drained: true })
  add('settle/filled-late', 'the last layer arrives after ten ticks, so the time starts then', 463, well().put('condensate', 2, 2, 2, 7).seal([[2, 2, 2]]), ['1 0 wake 2 2 2', '10 0 add 2 2 2 condensate 1', '15 0 wake 2 2 2', '29 0 wake 2 2 2'], 100, { drained: true })
  add('settle/drained', 'the floor breaks on tick 15, so the gas falls and starts again below', 464, new Level([5, 9, 5]).put('vitriol_condensate', 2, 5, 2, 8).seal([[2, 5, 2]]).shell(1, 0, 1, 3, 3, 3), ['1 0 wake 2 5 2', '15 0 break 2 4 2', '40 0 break 2 3 2'], 300, { drained: true })
  add('settle/refilled', 'two full cells stacked over a floor that breaks on tick 15: a full cell is queued for the end of its 20 ticks and keeps that place, so nothing falls before then', 466, new Level([5, 7, 5]).put('condensate', 2, 3, 2, 8).put('condensate', 2, 4, 2, 8).seal([[2, 3, 2], [2, 4, 2], [2, 2, 2]]).fill(STONE, 2, 2, 2), ['1 0 wake 2 3 2', '1 0 wake 2 4 2', '15 0 break 2 2 2'], 100, { drained: true })
  add('settle/taken-from', 'a collector takes a layer on tick 10 and it is refilled on tick 12: the time starts anew', 467, well().put('condensate', 2, 2, 2, 8).seal([[2, 2, 2]]), ['1 0 wake 2 2 2', '10 0 take 2 2 2 1', '12 0 add 2 2 2 condensate 1'], 100, { drained: true })
  add('settle/pool', 'a pool settles cell by cell as each comes to rest', 465, new Level([7, 7, 7]).shell(0, 0, 0, 6, 6, 6), ['1 0 add 3 3 3 condensate 48', '1 0 add 2 4 2 condensate 30'], 1500, { drained: true })

  // What wakes gas, and gas from outside the engine.
  const lid = () => new Level([7, 12, 7]).shell(1, 1, 1, 5, 4, 5)
  add('wake/break', 'a roof block broken lets settled gas out', 470, lid(), ['1 0 add 3 2 3 steam 60', '300 0 break 2 4 2'], 1500, { drained: true })
  add('wake/place', 'a block placed into settled gas replaces it and wakes the rest', 471, lid(), ['1 0 add 3 2 3 steam 60', '300 0 place 3 3 3 minecraft:stone'], 1500, { drained: true })
  add('wake/silent', 'a block removed with no event (setblock) wakes nothing; a random tick later does', 472, lid(), ['1 0 add 3 2 3 steam 60', '300 0 set 2 4 2 minecraft:air', '340 0 random 2 3 2'], 1500, { drained: true })
  add('wake/through-leaves', 'a block broken past a run of leaves wakes the gas behind it', 473, new Level([3, 14, 3]).shell(0, 0, 0, 2, 13, 2).fill(LEAVES, 1, 4, 1, 1, 8, 1).fill(STONE, 1, 9, 1).put('steam', 1, 3, 1, 8), ['1 0 wake 1 3 1', '50 0 break 1 9 1'], 300, { drained: true })
  add('wake/taken', 'a collector takes two layers from a full cell over a stuck one: the one below follows', 479, new Level([5, 6, 5]).put('steam', 2, 3, 2, 8).put('steam', 2, 2, 2, 3).seal([[2, 2, 2], [2, 3, 2]]), ['1 0 wake 2 2 2', '1 0 wake 2 3 2', '50 0 take 2 3 2 2'], 200, { drained: true })
  add('pipe/leak', 'a pipe end gives 60 mB a tick: a layer at each full 125 mB, the rest waits', 474, new Level([9, 9, 9]).shell(0, 0, 0, 8, 8, 8), Array.from({ length: 30 }, (_, i) => (i + 1) + ' 0 pipe 4 3 4 bog_miasma 60'), 600)
  add('pipe/blocked', 'a pipe end into a sealed full cell keeps what it cannot place', 475, new Level([5, 5, 5]).put('steam', 2, 2, 2, 6).seal([[2, 2, 2]]), ['1 0 pipe 2 2 2 steam 1000', '50 0 break 2 3 2'], 200)
  add('held/current', 'cells held (by a fan, in game) do not move until the hold ends; settling still counts', 476, new Level([7, 9, 7]).shell(0, 0, 0, 6, 8, 6).put('steam', 3, 3, 3, 8).put('condensate', 2, 4, 2, 8), ['1 0 hold 3 3 3 140', '1 0 hold 2 4 2 160', '1 0 wake 3 3 3', '1 0 wake 2 4 2', '20 0 wake 3 3 3', '39 0 wake 3 3 3', '45 0 wake 3 3 3'], 300, {})
  add('add/spill', 'gas released into a tight pocket: what has no room is refused', 477, new Level([5, 5, 5]).seal([[2, 2, 2], [2, 3, 2], [3, 2, 2]]), ['1 0 add 2 2 2 steam 30', '1 0 add 2 2 2 chlorine 3'], 100, { drained: true })
  add('dimensions/shared-budget', 'two dimensions share the 64 updates; the one that goes first alternates', 478, [0, 1].map(i => { const l = new Level([12, 8, 12], i ? NETHER : {}).shell(0, 0, 0, 11, 7, 11); for (let x = 1; x <= 10; x++) for (let z = 1; z <= 10; z++) l.put(i ? 'chlorine' : 'steam', x, i ? 5 : 2, z, 1 + (x + z) % 8); return l }),
    [0, 1].flatMap(i => { const w = []; for (let x = 1; x <= 10; x++) for (let z = 1; z <= 10; z++) w.push('1 ' + i + ' wake ' + x + ' ' + (i ? 5 : 2) + ' ' + z); return w }), 300)
  for (let n = 1; n <= 8; n++) out.push(soak('soak-movement/' + n, n, false))
  return out
}

// Fixture file name -> its scenarios.
function files(reactionTable) {
  const byId = {}
  reactionTable.forEach(r => { byId[r.id] = r })
  const known = Object.values(RULES)
  const missing = reactionTable.filter(r => !known.includes(r.id)).map(r => r.id)
  if (missing.length || known.some(id => !byId[id])) throw new Error('scenarios: RULES and the reaction table differ (new in the table: ' + missing.join(', ') + '; gone from it: ' + known.filter(id => !byId[id]).join(', ') + ')')
  const out = {}
  const split = scenarios => scenarios.forEach(s => { const f = s.id.split('/')[0]; (out[f] = out[f] || []).push(s) })
  split(movementScenarios())
  split(reactionScenarios())
  for (const n of Object.keys(RULES)) out['rule-' + n.slice(1).padStart(2, '0') + '-' + RULES[n]] = ruleScenarios(byId[RULES[n]])
  return out
}

module.exports = { files, RULES }
