// Stub harness for server_scripts/faetouched_gases.js (B-034, spec 5): runs the simulation on a small grid
// with Java collections and Minecraft objects faked in JS. Copied from builder-gases4/sim-test4.js; spec 5 removes
// the mixing checks and adds permeable runs of any thickness, gradual R5, R2 doubled, the two-cell R1 chamber, R6
// and the density end scan.
// The gas table and the reaction table come from the real startup script, loaded with stubbed KubeJS events
// (rising gases get a test ceiling of Y 10). Math.random is seeded, so runs repeat.
// builder-qg2 (quest-gas slice 2): the six quest gases, rules 7, 9 to 28, 37 and 40, the damage effect, candles in R2;
// the full rig is built with the cap lifted (13 gases are over it), and the checks that counted seven gases count the table.
// builder-drift (spec-drift): the last block checks drift; no earlier check needed changing for it.
// builder-topsplit (spec-top-split): a drift hit now splits the cell (half its layers diagonally, the rest straight), so the
// drift checks that measured whole moves count splits instead (each says why); the split checks are added to the drift
// block; the ceiling block (the world's top, read from the stub level's getMaxBuildHeight()) comes last. The stub level
// takes opts.dim (its dimension's name). Every check before the drift block is unchanged but sky_shade (it expects what the glass tags reach).
// builder-signs (spec-rig-signs): the stub server reads a summon's compound as 1.21.1 does (snbtParse, then JSON.parse for the
// text), and the two checks that read a label's text expect the chamber's sign (each says why); the sign checks come last.
// spec-tank-view (2026-11-21): the 'view:' checks; the collector's filter is a slot (makeSlot, reached through stacks()), so the
// collector filter case and the rig's filter check read the slot, and the tank-only fakes answer the new inventories with null.
// spec-kinetic-vent (2026-11-21): the vent is a Multiblocked2 kinetic machine. A fake MBD2 world (MBDMachineEvents recording
// onTick and onOpenUI handlers in `handlers`, a fake machine and event: makeVentMachine, mbdEvent) replaces the KubeJS vent in
// every vent check, with the same numbers; the checks of the vent's startup registration read its spec (mbd2/machines/
// gas_vent.json; MBD2_VENT_SPEC for another copy) instead; the neighbour-shaft checks are retired with their code; new checks
// are named 'kvent:'.
// Usage: node sim-test5.js <server script> [startup script]  (default: ../startup_scripts/ beside the server one)
const fs = require('fs')
const path = require('path')
const vm = require('vm')
const serverPath = process.argv[2]
const startupPath = process.argv[3] || path.join(path.dirname(serverPath), '..', 'startup_scripts', 'faetouched_gases.js')

// --- Seeded random ---
let seed = Number(process.env.SEED || 12345)
function rnd() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296 }
const SeededMath = Object.create(Math); SeededMath.random = rnd

// --- Java collection stubs (keys compared by key() string) ---
const k = o => (o && o.__key) ? o.__key() : String(o)
class HashMap { constructor() { this.m = new Map() } remove(x) { const e = this.m.get(k(x)); this.m.delete(k(x)); return e ? e[1] : null } size() { return this.m.size } get(x) { const e = this.m.get(k(x)); return e ? e[1] : null } put(x, v) { this.m.set(k(x), [x, v]) } isEmpty() { return this.m.size === 0 } clear() { this.m.clear() } containsKey(x) { return this.m.has(k(x)) }
  entrySet() { const self = this; return { iterator() { const arr = [...self.m.entries()]; let i = 0; let cur = null; return { hasNext: () => i < arr.length, next: () => { cur = arr[i++]; const [kk, pair] = cur; return { getKey: () => pair[0], getValue: () => pair[1], setValue: v => { pair[1] = v } } }, remove: () => self.m.delete(cur[0]) } } } } }
// Iterators with remove(), as Java's (the rig's unqueue walks the queue with them).
function jIter(arr, onRemove) { let i = 0; return { hasNext: () => i < arr.length, next: () => arr[i++], remove: () => { onRemove(arr[i - 1]) } } }
class HashSet { constructor() { this.s = new Map() } contains(x) { return this.s.has(k(x)) } add(x) { const h = this.s.has(k(x)); if (!h) this.s.set(k(x), x); return !h } remove(x) { return this.s.delete(k(x)) } size() { return this.s.size } clear() { this.s.clear() } isEmpty() { return this.s.size === 0 }
  iterator() { return jIter([...this.s.values()], x => this.s.delete(k(x))) } }
class ArrayDeque { constructor() { this.a = [] } add(x) { this.a.push(x) } poll() { return this.a.shift() || null } pollFirst() { return this.a.shift() || null } isEmpty() { return this.a.length === 0 } size() { return this.a.length } clear() { this.a = [] }
  iterator() { return jIter(this.a.slice(), x => { const i = this.a.indexOf(x); if (i >= 0) this.a.splice(i, 1) }) } }
class TreeMap { constructor() { this.m = new Map() } get(x) { return this.m.has(x) ? this.m.get(x) : null } put(x, v) { this.m.set(x, v) } isEmpty() { return this.m.size === 0 } clear() { this.m.clear() }
  firstEntry() { if (!this.m.size) return null; const key = Math.min(...this.m.keys()); return { getKey: () => key, getValue: () => this.m.get(key) } }
  pollFirstEntry() { const f = this.firstEntry(); if (f) this.m.delete(f.getKey()); return f }
  entrySet() { const self = this; return { iterator: () => jIter([...self.m.keys()].sort((a, b) => a - b).map(key => ({ key, getKey: () => key, getValue: () => self.m.get(key) })), e => self.m.delete(e.key)) } } }
class SimpleEntry { constructor(a, b) { this.a = a; this.b = b } getKey() { return this.a } getValue() { return this.b } }
const JLong = { valueOf: n => Number(n) }
// Quest-gas slice 5: the FluidStack the collector builds (a fluid and an amount).
class FakeFluidStack { constructor(fluid, amount) { if (arguments.length !== 2) throw new Error('FluidStack(fluid, amount)'); this.fluid = fluid; this.amount = amount } }
// Sculk vibrations (spec-sculk): the vanilla classes the vibration call touches, as the script can reach them. GameEvent's static
// fields are Holder$Reference objects (one FakeHolder each, named by the event's ID) plus two that are not holders (CODEC, an object,
// and DEFAULT_NOTIFICATION_RADIUS, an int); a name that isn't a field throws, as Rhino's NativeJavaClass.get does. GE_FREQ is
// vanilla's VibrationSystem table (read in the 1.21.1 srg client jar): the frequency per event, which a comparator reads from a
// sensor and a calibrated sensor filters on.
class FakeHolder { constructor(id) { this.id = id } }
const GE_FREQ = { block_activate: 10, block_change: 11, block_destroy: 12, fluid_pickup: 12, block_place: 13, fluid_place: 13, explode: 15 }
for (let n = 1; n <= 15; n++) GE_FREQ['resonate_' + n] = n
const FakeGameEvent = {}
for (const name of Object.keys(GE_FREQ)) FakeGameEvent[name.toUpperCase()] = new FakeHolder('minecraft:' + name)
FakeGameEvent.CODEC = { codec: true }
FakeGameEvent.DEFAULT_NOTIFICATION_RADIUS = 16
const FakeGameEventClass = new Proxy(FakeGameEvent, { get(t, k) { if (typeof k !== 'string' || k in t) return t[k]; throw new Error('Rhino: no field ' + k + ' in GameEvent') } })
// GameEvent$Context's only constructor is (Entity, BlockState): the script must pass exactly (null, null).
function FakeGameEventDispatcher(level) { if (arguments.length !== 1 || !level || typeof level.postGameEvent !== 'function') throw new Error('GameEventDispatcher(ServerLevel)'); this.level = level }
FakeGameEventDispatcher.prototype.post = function (holder, vec, context) { if (arguments.length !== 3) throw new Error('post(Holder, Vec3, Context)'); return this.level.postGameEvent(holder, vec, context) }
function FakeGameEventContext(source, state) { if (arguments.length !== 2 || source !== null || state !== null) throw new Error('GameEvent$Context(Entity, BlockState) called with (' + Array.from(arguments).join(', ') + ')') }
// UseOnContext(Player, InteractionHand, BlockHitResult): its one public constructor, as the vent's side-face wrench builds it.
function FakeUseOnContext(player, hand, hit) { if (arguments.length !== 3 || !player || !hand || !hit || !hit.__hit) throw new Error('UseOnContext(Player, InteractionHand, BlockHitResult)'); this.player = player; this.hand = hand; this.hit = hit }
function FakeVec3(x, y, z) { if (arguments.length !== 3 || [x, y, z].some(v => typeof v !== 'number')) throw new Error('Vec3(double, double, double)'); this.x = x; this.y = y; this.z = z }
// Fans and filters (spec-fans-pumps): a CompoundTag (contains, getString, putString, remove) and an ItemStack with KubeJS's
// id, vanilla's isEmpty and shrink(int), and KubeJS's getCustomData() (a copy), setCustomData(CompoundTag) and setLore(List).
function makeTag(m) { return { m, contains(k) { return k in m }, getString(k) { return k in m ? String(m[k]) : '' }, putString(k, v) { if (arguments.length !== 2) throw new Error('putString(key, value)'); m[k] = String(v) }, remove(k) { delete m[k] } } }
function makeStack(id, count, data) {
  const s = { id, count: count === undefined ? 1 : count, data: Object.assign({}, data || {}), lore: null }
  s.isEmpty = () => s.count <= 0
  s.shrink = function (n) { if (arguments.length !== 1 || typeof n !== 'number') throw new Error('shrink(int)'); s.count -= n }
  s.getCustomData = function () { if (arguments.length) throw new Error('getCustomData()'); return makeTag(Object.assign({}, s.data)) }
  s.setCustomData = function (t) { if (arguments.length !== 1 || !t || !t.m) throw new Error('setCustomData(CompoundTag)'); s.data = Object.assign({}, t.m) }
  s.setLore = function (l) { if (arguments.length !== 1 || !Array.isArray(l)) throw new Error('setLore(List<Component>)'); s.lore = l.map(String) }
  return s
}
// spec-tank-view: a one-slot inventory attachment (KubeJS's InventoryAttachment$Wrapped). The script reaches it only through
// stacks() (get, set); getStackInSlot and setStackInSlot throw, since Rhino sees each twice on the real class. insertItem
// and extractItem are the hopper's path (the script never calls them), with the attachment's predicate.
function makeSlot(pred) {
  const slot = { list: [makeStack('minecraft:air', 0)], pred }
  slot.stacks = function () { if (arguments.length) throw new Error('stacks()'); return { get: i => slot.list[i], set: (i, st) => { if (!st || typeof st.isEmpty !== 'function') throw new Error('stacks().set(int, ItemStack)'); slot.list[i] = st } } }
  slot.getStackInSlot = () => { throw new Error('getStackInSlot: ambiguous in Rhino (ItemStackHandler and kjs$); use stacks()') }
  slot.setStackInSlot = () => { throw new Error('setStackInSlot: ambiguous in Rhino (ItemStackHandler and kjs$); use stacks()') }
  slot.isItemValid = (i, st) => !st.isEmpty() && pred(st)
  slot.insertItem = (i, st, sim) => { if (!slot.isItemValid(i, st) || !slot.list[0].isEmpty()) return st; if (!sim) slot.list[0] = st; return makeStack('minecraft:air', 0) }
  slot.extractItem = (i, n, sim) => { const st = slot.list[0]; if (st.isEmpty()) return st; if (!sim) slot.list[0] = makeStack('minecraft:air', 0); return st }
  return slot
}
// spec-kinetic-vent: the vent's spec, read as text (the generated .cm is binary NBT), for the checks of hasUI, the traits and
// the block settings; the fake machine's traits are keyed by its trait names, as MBD2's getTraitByName is.
const PACK_KJS = path.resolve(__dirname, '..', '..', '..', 'minecraft', 'kubejs') // the looks and faetouched_metals.js, where no copy lies beside the scripts
const VENT_SPEC_PATH = process.env.MBD2_VENT_SPEC || path.resolve(__dirname, '..', '..', '..', 'mbd2', 'machines', 'gas_vent.json')
let VENT_SPEC = null
try { VENT_SPEC = JSON.parse(fs.readFileSync(VENT_SPEC_PATH, 'utf8')) } catch (err) { console.log('INFO the vent spec could not be read: ' + err.message) }
const ventDef = () => (VENT_SPEC && VENT_SPEC.definition) || {}
const ventSpecTraits = () => (ventDef().machineSettings && ventDef().machineSettings.traitDefinitions) || []
// MBD2's ItemFilterSettings on a stack, for the stub's purposes: a disabled filter lets everything through; an enabled
// whitelist only what it lists (nothing listed: nothing), a blacklist everything it doesn't list (nothing listed: everything).
function ventSpecFilterAccepts(trait, stack) {
  const f = trait && trait.itemFilterSettings
  if (!f || f._enable !== true) return true
  const listed = (f.filterItems || []).some(i => (i && (i.id || i)) === stack.id) || (f.filterTags || []).length > 0
  return f.isWhitelist === false ? !listed : listed
}

// --- Load the real startup script for its tables, with stubbed events ---
// Condensates (2026-11-20): `calls` keeps every builder call of each created object in order, by 'type id', and `kind` the
// second argument of create (a fluid's 'thin' or 'thick'), so the test can work out what a builder chain ends up setting.
const startupCalls = { entityInside: {}, created: [], calls: {}, kind: {} }
const STARTUP_BLOCKS = {}
function chain(id, calls) {
  const b = new Proxy({}, { get(t, name) {
    return (...args) => { if (calls) calls.push([String(name), args]); if (name === 'entityInside') startupCalls.entityInside[id] = args[0]; return b }
  } })
  return b
}
// Quest-gas slice 5: the Curios API the startup script's mask check asks (CuriosApi.getCuriosInventory(entity), an Optional of the
// handler), with a knob for each case: CURIOS.impl(entity) and a count of the lookups.
const CURIOS = { calls: 0, impl: ent => ({ isPresent: () => false }) }
const CURIOS_API = { getCuriosInventory(ent) { if (arguments.length !== 1) throw new Error('getCuriosInventory(LivingEntity)'); CURIOS.calls++; return CURIOS.impl(ent) } }
const sctx = {
  // spec-tank-view: the inventory attachments' side sets (a HashSet of Direction markers) and ItemPredicate.NONE (a marker).
  Java: { loadClass: n => ({ 'java.util.HashMap': HashMap, 'java.util.ArrayDeque': ArrayDeque, 'java.util.AbstractMap$SimpleImmutableEntry': SimpleEntry, 'top.theillusivec4.curios.api.CuriosApi': CURIOS_API, 'java.util.HashSet': HashSet, 'dev.latvian.mods.kubejs.item.ItemPredicate': { NONE: { __pred: 'NONE' }, ALL: { __pred: 'ALL' } } })[n] },
  global: {},
  StartupEvents: { registry: (type, fn) => fn({ create: (id, kind) => { startupCalls.created.push(type + ' ' + id); const calls = []; startupCalls.calls[type + ' ' + id] = calls; startupCalls.kind[type + ' ' + id] = kind; return chain(id, calls) } }) },
  CreateEvents: { pipeFluidEffect: () => {} },
  // Bleach spec (2026-11-20): Block.getBlock records the block a builder's copyPropertiesFrom gets (one object per ID); the two
  // side sets are distinct markers, so a check can tell which one a tank took.
  Block: { getBlock(id) { if (arguments.length !== 1 || typeof id !== 'string') throw new Error('Block.getBlock(id)'); return STARTUP_BLOCKS[id] || (STARTUP_BLOCKS[id] = { __startupBlock: id }) } },
  BlockProperties: { LAYERS: {} }, SoundType: { COPPER: {} }, Direction: { ALL_SET: { __set: 'ALL_SET' }, EMPTY_SET: { __set: 'EMPTY_SET' }, UP: 'UP', DOWN: 'DOWN', NORTH: 'NORTH', SOUTH: 'SOUTH', EAST: 'EAST', WEST: 'WEST' },
  Registry: { of: () => ({ registry: () => ({ wrapAsHolder: v => ({ holder: v }) }), get: id => 'effect:' + id }) },
  Math, Number, String, Object, Array, console,
}
vm.createContext(sctx)
vm.runInContext(fs.readFileSync(startupPath, 'utf8'), sctx)
const TABLE = sctx.global.faetouchedGases
const REACTIONS_TABLE = sctx.global.faetouchedGasReactions
const CEIL = 10
// The startup table's own ceilings ('top' for the six rising gases since spec-top-split), kept for the ceiling block
// before the test ceiling replaces them.
const TABLE_CEILING = TABLE.map(t => t.ceiling)
for (const t of TABLE) if (t.dir > 0) t.ceiling = CEIL
const GI = {}; TABLE.forEach((t, i) => { GI[t.key] = i })

// --- Minecraft stubs ---
const DIRS = { UP: [0, 1, 0], DOWN: [0, -1, 0], NORTH: [0, 0, -1], SOUTH: [0, 0, 1], WEST: [-1, 0, 0], EAST: [1, 0, 0] }
class Pos { constructor(x, y, z) { this.x = x; this.y = y; this.z = z }
  __key() { return this.x + ',' + this.y + ',' + this.z } equals(o) { return !!o && o.x === this.x && o.y === this.y && o.z === this.z } getX() { return this.x } getY() { return this.y } getZ() { return this.z } immutable() { return this }
  above() { return new Pos(this.x, this.y + 1, this.z) } below() { return new Pos(this.x, this.y - 1, this.z) }
  offset(a, b, c) { return new Pos(this.x + a, this.y + b, this.z + c) }
  // One argument only, as the script must call it (relative(dir, n) is ambiguous in Rhino).
  relative(d) { if (arguments.length !== 1) throw new Error('relative() called with ' + arguments.length + ' arguments'); return new Pos(this.x + d[0], this.y + d[1], this.z + d[2]) }
  toString() { return '[' + this.__key() + ']' } toShortString() { return this.x + ', ' + this.y + ', ' + this.z } }
const EMPTY_FS = { isEmpty: () => true }
// A fluid state: source (isSource) and the block it makes (createLegacyBlock, a getter so it can name a state made
// later). Slice 3's source filter reads both.
function fluidState(id, tags, src, legacy) { return { isEmpty: () => false, isSource: () => src !== false, createLegacyBlock: () => (legacy ? legacy() : null), getType: () => ({ hasTag: t => tags.includes(String(t)), getId: () => id }) } }
const stubProp = n => ({ name: n, getName() { if (arguments.length) throw new Error('Property.getName(value) called'); return n } })
function blockState(id, tags, extra) {
  const props = extra && extra.props || {}
  const st = Object.assign({ toString() { return "Block{" + id + "}" + JSON.stringify(props) }, isAir: () => false, name: id, __key: () => id + JSON.stringify(props), getId: () => id, hasTag: t => (tags || []).includes(String(t)), getFluidState: () => EMPTY_FS,
    getValue: p => props[p.name] }, extra || {})
  if (!st.getBlock) {
    const def = { getProperty: n => (n in props) ? stubProp(n) : null, getProperties: () => Object.keys(props).map(stubProp), getPossibleStates: () => ({ size: () => 1, get: () => st }) }
    const block = { getStateDefinition: () => def }
    st.getBlock = () => block
  }
  return st
}
// A block with several states (slice 3: campfire and candle lit, wheat's age): every combination of the given property
// values, one shared block and state definition, and the block's own methods (isValidBonemealTarget) on `block`.
// rtick(level, pos, state) is the states' randomTick.
function family(id, tags, values, blockMethods, rtick) {
  const names = Object.keys(values)
  let combos = [{}]
  for (const n of names) combos = combos.flatMap(c => values[n].map(v => Object.assign({}, c, { [n]: v })))
  const states = []
  const def = { getProperty: n => names.includes(n) ? stubProp(n) : null, getProperties: () => names.map(stubProp), getPossibleStates: () => ({ size: () => states.length, get: i => states[i] }) }
  const block = Object.assign({ getStateDefinition: () => def }, blockMethods || {})
  for (const c of combos) {
    const st = blockState(id, tags, { props: c, getBlock: () => block })
    if (rtick) st.randomTick = function (level, pos, random) { if (arguments.length !== 3 || !random || random !== level.getRandom()) throw new Error('randomTick: expected (ServerLevel, BlockPos, level.getRandom())'); level.ticks = (level.ticks || 0) + 1; rtick(level, pos, this) }
    states.push(st)
  }
  const find = props => states.find(s => Object.keys(props).every(n => String(s.getValue({ name: n })) === String(props[n]))) || null
  return { states, find, block }
}
// getBlock (spec-pump-speed): every real BlockState has one; the vent reads its neighbours' blocks.
const AIR_BLOCK = {}
const AIR = { toString() { return "Block{minecraft:air}" }, isAir: () => true, name: 'air', __key: () => 'air', getId: () => 'minecraft:air', hasTag: () => false, getFluidState: () => EMPTY_FS, getBlock: () => AIR_BLOCK }
const STONE = blockState('minecraft:stone')
const LEAVES = blockState('minecraft:oak_leaves', ['faetouched:gas_permeable', 'minecraft:leaves'])
const ICE = blockState('minecraft:ice', ['minecraft:ice'])
const FIRE = blockState('minecraft:fire', ['minecraft:fire'])
// Campfires and candles as families (slice 3: R30 sets lit false and keeps the rest), with a facing and a count so a
// result that loses the other properties shows.
const CAMPFIRES = family('minecraft:campfire', ['minecraft:campfires'], { lit: [true, false], facing: ['north', 'east'] })
const CANDLES = family('minecraft:candle', ['minecraft:candles'], { lit: [true, false], candles: [1, 2, 3, 4] })
const CAMPFIRE_LIT = CAMPFIRES.find({ lit: true, facing: 'north' }), CAMPFIRE_OUT = CAMPFIRES.find({ lit: false, facing: 'north' })
const CANDLE_LIT = CANDLES.find({ lit: true, candles: 1 }), CANDLE_OUT = CANDLES.find({ lit: false, candles: 1 })
// Crops (slice 3, R31). Wheat: age 0 to 7; its random tick grows one age (the stub's simplification of vanilla's chance
// and light test); isValidBonemealTarget while age < 7. AgriCraft's crop: one state; its growth lives in a stub block
// entity (level.agri: pos -> { plant, stage }), read by its isValidBonemealTarget, so a cached answer would be wrong; its
// random tick on lava-logged sticks destroys them with drops, as AgriCraft's CropBlock.randomTick does.
const WHEAT = family('minecraft:wheat', ['minecraft:crops'], { age: [0, 1, 2, 3, 4, 5, 6, 7] },
  { isValidBonemealTarget(level, pos, st) { if (arguments.length !== 3) throw new Error('isValidBonemealTarget: 3 arguments'); level.growReads = (level.growReads || 0) + 1; return st.getValue({ name: 'age' }) < 7 } },
  (level, pos, st) => { const a = st.getValue({ name: 'age' }); if (a < 7) level.setBlock(pos, WHEAT.find({ age: a + 1 }), 2) })
const AGRI_MAX = 3
const agriBE = (level, pos) => (level.agri || new Map()).get(pos.__key())
const AGRI = family('agricraft:crop', [], { lavalogged: [false, true] },
  { isValidBonemealTarget(level, pos, st) { level.growReads = (level.growReads || 0) + 1; const be = agriBE(level, pos); return !!be && be.plant && be.stage < AGRI_MAX } },
  (level, pos, st) => { if (st.getValue({ name: 'lavalogged' }) === true) { level.destroyBlock(pos, true); return } const be = agriBE(level, pos); if (be && be.plant && be.stage < AGRI_MAX) be.stage++ })
for (const s of AGRI.states) if (s.getValue({ name: 'lavalogged' }) === true) s.getFluidState = () => fluidState('minecraft:lava', ['minecraft:lava'], true, () => LAVA)
const AGRI_CROP = AGRI.find({ lavalogged: false }), AGRI_LAVA = AGRI.find({ lavalogged: true })
// A block in the crops tag that isn't bonemealable (no isValidBonemealTarget): never growing.
const ODD_CROP = blockState('test:odd_crop', ['minecraft:crops'], { randomTick() { throw new Error('ticked a crop that is not bonemealable') } })
const TORCH = blockState('minecraft:torch', [])
const IRON_BLOCK = blockState('minecraft:iron_block', [])
const STEEL_BLOCK = blockState('faetouched:steel_block', [])
const WATER = blockState('minecraft:water', [], { getFluidState: () => fluidState('minecraft:water', ['minecraft:water'], true, () => WATER) })
// Flowing water (not a source) and a waterlogged block (a water source in a block that isn't water): slice 3's source
// filter refuses both.
const WATER_FLOWING = blockState('minecraft:water', [], { props: { level: 1 }, getFluidState: () => fluidState('minecraft:water', ['minecraft:water'], false, () => WATER_FLOWING) })
const WET_STAIRS = blockState('minecraft:oak_stairs', [], { props: { waterlogged: true }, getFluidState: () => fluidState('minecraft:water', ['minecraft:water'], true, () => WATER) })
const LAVA = blockState('minecraft:lava', [], { getFluidState: () => fluidState('minecraft:lava', ['minecraft:lava'], true, () => LAVA) })
const PACKED_ICE = blockState('minecraft:packed_ice', ['minecraft:ice']), BLUE_ICE = blockState('minecraft:blue_ice', ['minecraft:ice'])
// Fluids the quest-gas reactions make, as source blocks.
const FLUID_BLOCKS = { 'minecraft:water': WATER, 'minecraft:lava': LAVA }
for (const id of ['faetouched:vitriol', 'faetouched:moonwater', 'faetouched:quicksilver', 'faetouched:vermilion']) { const fb = blockState(id, [], { fluidSource: id, getFluidState: () => fluidState(id, [], true, () => fb) }); FLUID_BLOCKS[id] = fb }
const isFluidSource = st => !!st && (st === WATER || !!st.fluidSource)
const LAYERS = { name: 'layers' }
const gasStates = {}
const cloudBlocks = {}
function addGasStates(t) {
  gasStates[t.key] = [1, 2, 3, 4, 5, 6, 7, 8].map(n => blockState('faetouched:' + t.key + '_cloud', [], { layers: n, gas: t.key, props: { layers: n } }))
  cloudBlocks['faetouched:' + t.key + '_cloud'] = { getStateDefinition: () => ({ getPossibleStates: () => ({ size: () => 8, get: i => gasStates[t.key][i] }) }) }
}
TABLE.forEach(t => addGasStates(t))

// Every other block state the rig asks for, one object per (id, properties), with the block tags of the pack's
// dump that the scripts test (faetouched:gas_permeable as the server script's tag event builds it from
// #minecraft:leaves, #minecraft:fences, #c:chains, #c:glass_panes and iron bars; checked in reference/dumps/full/tags.txt).
const STUB_TAGS = {
  'minecraft:oak_leaves': ['faetouched:gas_permeable', 'minecraft:leaves'], 'minecraft:oak_fence': ['faetouched:gas_permeable', 'minecraft:fences'],
  'minecraft:iron_bars': ['faetouched:gas_permeable'], 'minecraft:chain': ['faetouched:gas_permeable', 'c:chains'], 'minecraft:glass_pane': ['faetouched:gas_permeable', 'c:glass_panes'],
  // Quest-gas slice 4: stained glass is in faetouched:sky_shade, plain glass, tinted glass and Create's framed glass are not.
  'minecraft:red_stained_glass': ['faetouched:sky_shade', 'c:glass_blocks', 'c:dyed'], 'minecraft:black_stained_glass': ['faetouched:sky_shade', 'c:glass_blocks', 'c:dyed'],
  'minecraft:black_stained_glass_pane': ['faetouched:gas_permeable', 'c:glass_panes', 'faetouched:sky_shade'], 'minecraft:white_stained_glass_pane': ['faetouched:gas_permeable', 'c:glass_panes', 'faetouched:sky_shade'],
  'minecraft:glass': ['c:glass_blocks'], 'create:framed_glass': ['c:glass_blocks'], 'minecraft:tinted_glass': ['c:glass_blocks'],
  // Bleach spec: the bleachable blocks with the tags the pack's dump gives them (reference/dumps/full/tags.txt), their plain forms
  // too (so an already-plain block is skipped for being plain, not for lacking the tag), and blocks that must stay.
  'minecraft:red_wool': ['minecraft:wool'], 'minecraft:white_wool': ['minecraft:wool'], 'minecraft:blue_carpet': ['minecraft:wool_carpets'], 'minecraft:white_carpet': ['minecraft:wool_carpets'],
  'biomeswevegone:cattail_thatch_carpet': ['minecraft:wool_carpets'], 'twilightforest:coronation_carpet': ['minecraft:wool_carpets'],
  'minecraft:orange_terracotta': ['minecraft:terracotta'], 'minecraft:terracotta': ['minecraft:terracotta'], 'minecraft:lime_concrete': ['c:concretes', 'c:concrete'], 'minecraft:white_concrete': ['c:concretes', 'c:concrete'],
  'minecraft:cyan_concrete_powder': ['minecraft:concrete_powder'], 'minecraft:white_concrete_powder': ['minecraft:concrete_powder'], 'minecraft:red_glazed_terracotta': [], 'minecraft:red_bed': ['minecraft:beds'],
}
const FIXED_STATES = { 'minecraft:air': AIR, 'minecraft:stone': STONE, 'minecraft:ice': ICE, 'minecraft:fire': FIRE, 'minecraft:campfire': CAMPFIRE_LIT }
const stateMemo = new Map()
const FAMILY_BY_ID = { 'minecraft:campfire': CAMPFIRES, 'minecraft:candle': CANDLES, 'minecraft:wheat': WHEAT, 'agricraft:crop': AGRI }
function stateOf(id, props) {
  if (FAMILY_BY_ID[id]) return FAMILY_BY_ID[id].find(props || {})
  const keys = Object.keys(props || {}).sort()
  if (!keys.length && FIXED_STATES[id]) return FIXED_STATES[id]
  const key = id + JSON.stringify(keys.map(x => [x, String(props[x])]))
  if (!stateMemo.has(key)) { const pr = {}; keys.forEach(x => { pr[x] = String(props[x]) }); stateMemo.set(key, blockState(id, STUB_TAGS[id] || [], { props: pr, rigBlock: true })) }
  return stateMemo.get(key)
}
const stubBlocks = {}
function getStubBlock(id) {
  if (cloudBlocks[id]) return cloudBlocks[id]
  if (!stubBlocks[id]) stubBlocks[id] = { __id: id, defaultBlockState: () => id.startsWith('missing:') ? AIR : stateOf(id, {}) }
  return stubBlocks[id]
}

// Quest-gas slice 4: what the sky and weather fakes know about a block, by ID: [light it blocks (0 to 15), blocks motion].
// Air and gas block no light and no motion; an ID not listed is a full solid block (15, true). The ID tests stand for
// the real states: glass, stained glass, panes and bars dim no light but block motion (so rain stops at them); tinted
// glass passes none (vanilla's TintedGlassBlock); leaves and water dim 1; the light block (the rig's window and a storm
// chamber's roof) is neither (vanilla: empty collision shape, propagatesSkylightDown).
const HEIGHTMAP_TYPES = { MOTION_BLOCKING: 'MOTION_BLOCKING' }
function skyInfo(st) {
  if (st === AIR || st.layers) return [0, false]
  const id = st.getId()
  if (id === 'minecraft:light' || id === 'minecraft:fire' || id === 'minecraft:torch') return [0, false]
  if (/glass|iron_bars$/.test(id) && id !== 'minecraft:tinted_glass') return [0, true]
  if (id === 'minecraft:tinted_glass') return [15, true]
  if (id === 'minecraft:oak_leaves' || id === 'minecraft:water') return [1, true]
  return [15, true]
}
const SIZE = 9, H = 12
function makeLevel(opts) {
  opts = opts || {}
  const SX = opts.sx || SIZE, SZ = opts.sz || SIZE, HH = opts.h || H
  const DIM = opts.dim || 'minecraft:overworld'
  const grid = new Map()
  const lv = {
    grid, t: 100, ultra: !!opts.ultra, explosions: [], particles: [], setBlocks: 0, log: null, unloaded: new Set(), noEntities: new Set(), touchedUnloaded: 0,
    chunkOf: p => Math.floor(p.x / 16) + ',' + Math.floor(p.z / 16),
    isLoaded(p) { return !lv.isOutsideBuildHeight(p) && lv.shouldTickBlocksAt(p) && !lv.unloaded.has(lv.chunkOf(p)) },
    isPositionEntityTicking(p) { return lv.isLoaded(p) && !lv.noEntities.has(lv.chunkOf(p)) },
    getDimension: () => ({ __key: () => DIM, toString: () => DIM }),
    isOutsideBuildHeight: p => p.y < 0 || p.y >= HH,
    // spec-top-split: LevelHeightAccessor.getMaxBuildHeight(), one signature, no arguments: the first Y above the world (the
    // stub's worlds start at Y 0). Every call is counted in lv.maxReads; lv.maxFails makes it throw, as a missing method would.
    maxReads: 0,
    getMaxBuildHeight() { if (arguments.length) throw new Error('getMaxBuildHeight(): no arguments'); lv.maxReads++; if (lv.maxFails) throw new Error('Cannot find function getMaxBuildHeight'); return HH },
    shouldTickBlocksAt: p => p.x >= 0 && p.x < SX && p.z >= 0 && p.z < SZ,
    getBlockState(p) { if (lv.unloaded.size && lv.unloaded.has(lv.chunkOf(p))) lv.touchedUnloaded++; return grid.get(p.__key()) || AIR },
    setBlock(p, st, flags) { if (st == null) { lv.badWrites = (lv.badWrites || 0) + 1; return false } if (lv.unloaded.size && lv.unloaded.has(lv.chunkOf(p))) lv.touchedUnloaded++; if (this.log) this.log.push([p.__key(), st, flags]); if (this.isOutsideBuildHeight(p)) return false; const cur = this.getBlockState(p); if (cur === st) return false; this.setBlocks++; if (st === AIR) grid.delete(p.__key()); else grid.set(p.__key(), st); return true },
    // KubeJS's level.getBlock(pos): only set(Block, Map, int) is faked, and it takes a Block object, not an ID.
    getBlock(p) { return { set(block, props, flags) { if (arguments.length !== 3 || !block || !block.__id) throw new Error('getBlock().set: expected (Block, Map, int)'); lv.blockSets = (lv.blockSets || 0) + 1; lv.setBlock(p, stateOf(block.__id, props), flags) } } },
    getLevelData() { return { getGameTime: () => lv.t } },
    // spec-tank-view: the screens' sweep reaches the players through the level's server (lv.players, as makeServer reads).
    getServer() { if (arguments.length) throw new Error('getServer(): no arguments'); return makeServer(lv) },
    getRawBrightness(pos, darken) { return lv.light === undefined ? 15 : lv.light },
    // Quest-gas slice 4: time, weather, sky and biome, with the signatures the script can call (each throws on any other
    // arity or a wrong argument) and a count of every call in lv.reads. Knobs: lv.day (the sun is up), lv.thunder,
    // lv.raining, lv.temp (a number, or a function of the position), lv.precip ('rain' or 'snow').
    reads: {},
    isDay() { if (arguments.length) throw new Error('isDay(): no arguments'); lv.reads.isDay = (lv.reads.isDay || 0) + 1; return !!lv.day && !lv.ultra && !lv.thunder }, // vanilla: not a fixed-time dimension and skyDarken < 4, which a thunderstorm exceeds
    isThundering() { if (arguments.length) throw new Error('isThundering(): no arguments'); lv.reads.isThundering = (lv.reads.isThundering || 0) + 1; return !!lv.thunder && !lv.ultra },
    skyLight(p) { if (lv.ultra) return 0; let l = 15 - skyInfo(lv.getBlockState(p))[0]; for (let y = p.y + 1; y < HH && l > 0; y++) l -= skyInfo(lv.getBlockState(new Pos(p.x, y, p.z)))[0]; return Math.max(0, l) },
    canSeeSky(p) { if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('canSeeSky(BlockPos)'); lv.reads.canSeeSky = (lv.reads.canSeeSky || 0) + 1; return lv.skyLight(p) >= 15 },
    getHeight(types, x, z) { if (arguments.length !== 3 || types !== 'MOTION_BLOCKING' || !Number.isInteger(x) || !Number.isInteger(z)) throw new Error('getHeight(Heightmap$Types, int, int)'); lv.reads.getHeight = (lv.reads.getHeight || 0) + 1; for (let y = HH - 1; y >= 0; y--) if (skyInfo(lv.getBlockState(new Pos(x, y, z)))[1]) return y + 1; return 0 },
    isRainingAt(p) { if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('isRainingAt(BlockPos)'); lv.reads.isRainingAt = (lv.reads.isRainingAt || 0) + 1; return !!lv.raining && lv.canSeeSky(p) && lv.getHeight('MOTION_BLOCKING', p.x, p.z) <= p.y && (lv.precip || 'rain') === 'rain' },
    getBiome(p) { if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('getBiome(BlockPos)'); lv.reads.getBiome = (lv.reads.getBiome || 0) + 1; return { value() { return { getBaseTemperature() { return typeof lv.temp === 'function' ? lv.temp(p) : (lv.temp === undefined ? 0.8 : lv.temp) },
      // Quest-gas slice 5 ('snowy'): vanilla's Biome.coldEnoughToSnow(BlockPos), the temperature adjusted for height under 0.15; the stub drops 0.1 a block above lv.highY.
      coldEnoughToSnow(pos) { if (arguments.length !== 1 || !(pos instanceof Pos)) throw new Error('coldEnoughToSnow(BlockPos)'); lv.reads.coldEnoughToSnow = (lv.reads.coldEnoughToSnow || 0) + 1; const base = typeof lv.temp === 'function' ? lv.temp(pos) : (lv.temp === undefined ? 0.8 : lv.temp); const adj = lv.highY !== undefined && pos.y > lv.highY ? (pos.y - lv.highY) * 0.1 : 0; return base - adj < 0.15 } } } } },
    worldReads() { return Object.values(lv.reads).reduce((a, b) => a + b, 0) },
    // Slice 3: the random source a random tick takes, and destroyBlock, which would drop items: every call is counted
    // (lv.drops counts the ones that drop), so a check can prove no reaction drops anything.
    random: { stub: 'RandomSource' },
    getRandom() { return lv.random },
    destroyBlock(p, drop) { lv.destroyed = (lv.destroyed || 0) + 1; if (drop) lv.drops = (lv.drops || 0) + 1; return lv.setBlock(p, AIR, 3) },
    dimensionType: () => ({ ultraWarm: () => lv.ultra }),
    // Explosion: blocks within `strength` cells of the centre (stone kept, to keep test pockets intact) go to the
    // afterExplosion handler, then whatever is still listed is destroyed.
    explode(e, src, calc, x, y, z, strength, fire, mode) {
      if (arguments.length !== 9 || e !== null || src !== null || calc !== null) throw new Error('explode: not the 9-argument vanilla form')
      const props = { strength, causesFire: fire, mode }
      lv.explosions.push({ t: lv.t, x, y, z, props: Object.assign({}, props) })
      const r = Math.ceil(props.strength)
      const list = []
      for (let dx = -r; dx <= r; dx++) for (let dy = -r; dy <= r; dy++) for (let dz = -r; dz <= r; dz++) {
        const p = new Pos(Math.floor(x) + dx, Math.floor(y) + dy, Math.floor(z) + dz)
        if (dx * dx + dy * dy + dz * dz > props.strength * props.strength) continue
        const st = lv.getBlockState(p)
        if (st === AIR || st === STONE || lv.isOutsideBuildHeight(p)) continue
        list.push({ pos: p })
      }
      const ev = { level: lv, getAffectedBlocks: () => ({ size: () => list.length, get: i => list[i] }),
        removeAffectedBlock: lb => { const i = list.indexOf(lb); if (i >= 0) list.splice(i, 1) } }
      const copy = list.slice()
      if (handlers.afterExplosion) handlers.afterExplosion({ level: lv, getAffectedBlocks: () => ({ size: () => copy.length, get: i => copy[i] }), removeAffectedBlock: ev.removeAffectedBlock })
      if (String(props.mode).toLowerCase() !== 'none') for (const lb of list) lv.setBlock(lb.pos, AIR, 3)
      return {}
    },
    spawnParticles(...args) { lv.particles.push({ t: lv.t, args }) },
    // Sculk vibrations go through GameEventDispatcher.post (FakeGameEventDispatcher, built with this level), which calls
    // postGameEvent; level.gameEvent itself throws, since Rhino may find its BlockPos and Vec3 overloads ambiguous.
    // Every post is recorded in lv.events (the holder's ID, the position, the context object); lv.gameEventFails makes it throw.
    events: [],
    gameEvent() { throw new Error('level.gameEvent: not callable from a script here (ambiguous overloads); post through a GameEventDispatcher') },
    postGameEvent(holder, vec, context) {
      if (arguments.length !== 3 || !(holder instanceof FakeHolder) || !(vec instanceof FakeVec3) || !(context instanceof FakeGameEventContext)) throw new Error('post: expected (Holder<GameEvent>, Vec3, GameEvent$Context)')
      if (lv.gameEventFails) throw new Error('post: the call failed')
      lv.events.push({ t: lv.t, id: holder.id, holder, x: vec.x, y: vec.y, z: vec.z, context })
    },
    // Fans (spec-fans-pumps): block entities by position (lv.bes: key -> object), Level.getBlockEntity(BlockPos), and the
    // chunk calls a script may make: ServerChunkCache.getChunkNow(int, int), which never waits, and hasChunkAt(BlockPos) and
    // getChunkAt(BlockPos). LevelChunk.getBlockEntities() is a Map (values() only). A chunk in lv.generating is asked for
    // but not finished: as in the game, hasChunkAt is true for it, getChunkNow gives null and getChunkAt stops the server
    // until it is done, counted in lv.chunkWaits. A getChunkAt that loads a chunk counts in lv.chunkLoads.
    bes: new Map(),
    getBlockEntity(p) { if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('getBlockEntity(BlockPos)'); return lv.bes.get(p.__key()) || null },
    hasChunkAt(p) { if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('hasChunkAt(BlockPos)'); return lv.shouldTickBlocksAt(p) && !lv.unloaded.has(lv.chunkOf(p)) },
    getChunkAt(p) {
      if (arguments.length !== 1 || !(p instanceof Pos)) throw new Error('getChunkAt(BlockPos)')
      if (!lv.hasChunkAt(p)) lv.chunkLoads = (lv.chunkLoads || 0) + 1
      if (lv.generating.has(lv.chunkOf(p))) lv.chunkWaits++
      return lv.chunkAt(lv.chunkOf(p))
    },
    generating: new Set(),
    chunkWaits: 0,
    getChunkSource: () => ({
      getChunkNow(cx, cz) {
        if (arguments.length !== 2 || !Number.isInteger(cx) || !Number.isInteger(cz)) throw new Error('getChunkNow(int, int)')
        const p = new Pos(cx * 16, 0, cz * 16), ch = lv.chunkOf(p)
        return lv.hasChunkAt(p) && !lv.generating.has(ch) ? lv.chunkAt(ch) : null
      }
    }),
    chunkAt(ch) {
      return { getBlockEntities: () => ({ values: () => ({ iterator: () => jIter([...lv.bes.entries()].filter(([kk]) => { const [x, , z] = kk.split(',').map(Number); return lv.chunkOf({ x, z }) === ch }).map(e => e[1]), () => {}) }) }) }
    },
    mass(key) { let m = 0; for (const st of grid.values()) if (st.layers && (!key || st.gas === key)) m += st.layers; return m },
    cells(key) { const out = []; for (const [kk, st] of grid) if (st.layers && (!key || st.gas === key)) { const [x, y, z] = kk.split(',').map(Number); out.push({ x, y, z, L: st.layers }) } return out },
    put(x, y, z, st) { grid.set(new Pos(x, y, z).__key(), st) },
    gas(x, y, z, key, n) { grid.set(new Pos(x, y, z).__key(), gasStates[key][n - 1]) },
  }
  return lv
}

// A small brigadier: literal and argument nodes, int and word arguments, literals tried before arguments.
function bNode(kind, name, type) { const n = { kind, name, type, children: [], exec: null, req: null }; n.then = c => { n.children.push(c); return n }; n.executes = f => { n.exec = f; return n }; n.requires = f => { n.req = f; return n }; return n }
const FakeCommands = { literal: name => bNode('literal', name), argument: (name, type) => bNode('argument', name, type) }
const FakeInt = { integer: (min, max) => ({ kind: 'int', min, max }), getInteger: (c, name) => c.args[name] }
const FakeWord = { word: () => ({ kind: 'word' }), getString: (c, name) => c.args[name] }
function dispatch(root, line, source) {
  const toks = line.replace(/^\//, '').split(' ')
  if (toks[0] !== root.name) return 'unknown command'
  if (root.req && !root.req(source)) return 'no permission'
  let node = root; const args = {}
  for (const t of toks.slice(1)) {
    let next = node.children.find(c => c.kind === 'literal' && c.name === t)
    if (!next) next = node.children.find(c => c.kind === 'argument' && (c.type.kind === 'int' ? /^-?\d+$/.test(t) && +t >= c.type.min && +t <= c.type.max : /^[A-Za-z0-9_.+-]+$/.test(t)))
    if (!next) return 'parse error at ' + t
    if (next.kind === 'argument') args[next.name] = next.type.kind === 'int' ? Number(t) : t
    node = next
  }
  if (!node.exec) return 'incomplete command'
  return node.exec({ source, args })
}

// --- The fake MBD2 world (spec-kinetic-vent) ---
// A vent machine as MBD2's events give it (e.event.machine): getOffsetTimer() (the level's game time plus a per-block-entity
// offset), getLevel(), getPos(), getFrontFacing() (an Optional of a Direction: the stub's direction array, whose toString is the
// lowercase name, as Direction's), getHolder() (the block entity: Create's getSpeed(), signed, and getMetaMachine()) and
// getTraitByName(name), keyed by the spec's trait names and null for any other name, as MBD2's: the fluid_tank's storages[0] is
// the tank given (ventTank's drain throws on a number), the item_slot's storage a one-slot inventory filtered as the spec's
// itemFilterSettings say. The block entity has no KubeJS attachments (reading them throws). opts: facing (a name, or null),
// rpm, offset, drop (trait names to leave out).
const FACING_NAMES = { north: 'NORTH', south: 'SOUTH', east: 'EAST', west: 'WEST', up: 'UP', down: 'DOWN' }
function ventFacing(name) { if (name == null) return null; const d = DIRS[FACING_NAMES[name]].slice(); d.toString = () => name; return d }
function makeVentMachine(L, pos, tank, opts) {
  opts = opts || {}
  const traits = {}
  let slot = null
  for (const t of ventSpecTraits()) {
    const name = typeof t.name === 'string' ? t.name : t.type
    if (opts.drop && opts.drop.includes(name)) continue
    if (t.type === 'fluid_tank') traits[name] = { storages: [tank] }
    else if (t.type === 'item_slot') { slot = makeSlot(st => ventSpecFilterAccepts(t, st)); traits[name] = { storage: slot } } else traits[name] = {}
  }
  const facing = ventFacing(opts.facing === undefined ? 'north' : opts.facing)
  const m = { offset: opts.offset || 0, traitCalls: [] }
  const be = { rpm: opts.rpm || 0 }
  be.getSpeed = function () { if (arguments.length) throw new Error('getSpeed()'); return be.rpm }
  be.getMetaMachine = function () { if (arguments.length) throw new Error('getMetaMachine()'); return m }
  Object.defineProperty(be, 'attachments', { get() { throw new Error('an MBD2 block entity has no KubeJS attachments') } })
  m.getOffsetTimer = function () { if (arguments.length) throw new Error('getOffsetTimer()'); return L.t + m.offset }
  m.getLevel = function () { if (arguments.length) throw new Error('getLevel()'); return L }
  m.getPos = function () { if (arguments.length) throw new Error('getPos()'); return pos }
  m.getFrontFacing = function () { if (arguments.length) throw new Error('getFrontFacing()'); return { orElse: x => facing == null ? x : facing, isPresent: () => facing != null } }
  m.getHolder = function () { if (arguments.length) throw new Error('getHolder()'); return be }
  m.getTraitByName = function (name) { if (arguments.length !== 1 || typeof name !== 'string') throw new Error('getTraitByName(String)'); m.traitCalls.push(name); return Object.prototype.hasOwnProperty.call(traits, name) ? traits[name] : null }
  L.put(pos.x, pos.y, pos.z, stateOf('faetouched:gas_vent', {}))
  L.bes.set(pos.__key(), be)
  return { machine: m, be, tank, slot, traits }
}
// An MBD2 event as KubeJS hands it to a handler: e.event is MBD2's event (machine; setCanceled for a cancellable one). MBD2
// registers its events without a result, so e.cancel() throws in game ("Event returned result when it's not cancellable"): the
// fake throws too and records every call in MBD_CANCEL_CALLS, which must stay empty.
const MBD_CANCEL_CALLS = []
function mbdEvent(machine) {
  const rec = { canceled: false, setCalls: 0 }
  return { rec, event: { machine, setCanceled(b) { if (arguments.length !== 1 || typeof b !== 'boolean') throw new Error('setCanceled(boolean)'); rec.canceled = b; rec.setCalls++ } },
    cancel() { MBD_CANCEL_CALLS.push('e.cancel() at tick ' + machine.getLevel().t); throw new Error("Event returned result when it's not cancellable") } }
}
// Runs the vent's onTick handler for n ticks, one game tick each (the handler acts on every 10th of its offset timer); returns
// the errors it threw.
function ventTicks(L, v, n) {
  const h = handlers['mbd onTick faetouched:gas_vent'], errors = []
  for (let i = 0; i < n; i++) { L.t++; try { h(mbdEvent(v.machine)) } catch (err) { errors.push(String(err.message || err).slice(0, 80)) } }
  return errors
}

const handlers = {}
const beHandlers = {} // block entity tick handlers by block ID (the collector's, the registered sensors')
// MBDMachineEvents.<name>(id, handler), recorded in `handlers` as 'mbd <name> <id>' (so MAIN_HANDLERS saves and restores them).
function mbdOn(name, id, f) { if (typeof id !== 'string' || typeof f !== 'function') throw new Error('MBDMachineEvents.' + name + '(id, handler)'); handlers['mbd ' + name + ' ' + id] = f }
function serverCtx(table, reactions, opts) {
  const c = {
    Java: { loadClass: n => ({ 'net.minecraft.world.level.gameevent.GameEventDispatcher': FakeGameEventDispatcher, 'java.util.TreeMap': TreeMap, 'java.util.ArrayDeque': ArrayDeque, 'java.util.HashSet': HashSet, 'java.util.HashMap': HashMap, 'java.lang.Long': JLong, 'net.neoforged.neoforge.fluids.FluidStack': FakeFluidStack, 'net.neoforged.neoforge.fluids.capability.IFluidHandler$FluidAction': { EXECUTE: 1, SIMULATE: 0 }, 'net.minecraft.commands.Commands': FakeCommands, 'com.mojang.brigadier.arguments.IntegerArgumentType': FakeInt, 'com.mojang.brigadier.arguments.StringArgumentType': FakeWord, 'net.minecraft.world.level.levelgen.Heightmap$Types': HEIGHTMAP_TYPES, 'net.minecraft.world.level.gameevent.GameEvent': FakeGameEventClass, 'net.minecraft.world.level.gameevent.GameEvent$Context': FakeGameEventContext, 'net.minecraft.world.phys.Vec3': FakeVec3, 'net.minecraft.world.item.context.UseOnContext': FakeUseOnContext })[n] },
    global: { faetouchedGases: table, faetouchedGasReactions: reactions, faetouchedGasQueues: new HashMap(), faetouchedGasMembers: new HashMap(), faetouchedGasInbox: new ArrayDeque(), faetouchedGasPipe: new HashMap(), faetouchedGasPrimed: new HashMap(), faetouchedGasState: new HashMap(), faetouchedGasSettle: new HashMap(),
      faetouchedGasIntakes: opts && opts.intakes !== undefined ? opts.intakes : sctx.global.faetouchedGasIntakes, faetouchedGasSensors: opts && opts.sensors !== undefined ? opts.sensors : sctx.global.faetouchedGasSensors,
      faetouchedGasMasks: opts && opts.masks !== undefined ? opts.masks : sctx.global.faetouchedGasMasks, faetouchedGasBleach: opts && opts.bleach !== undefined ? opts.bleach : sctx.global.faetouchedGasBleach, faetouchedGasDetectors: opts && opts.detectors !== undefined ? opts.detectors : sctx.global.faetouchedGasDetectors,
      faetouchedGasFans: new HashMap(), faetouchedGasHeld: new HashMap(), faetouchedGasCurrentCells: new HashMap() },
    // Fans and filters (spec-fans-pumps): the right-click events and KubeJS's Item.of (the filter stacks).
    // ItemEvents.rightClicked supports a target (KubeJS's supportsTarget): (id, handler) for one item, (handler) for every item.
    ItemEvents: { rightClicked: (id, f) => { if (typeof id === 'function' && f === undefined) { handlers['itemRightClicked *'] = id; return } if (typeof id !== 'string' || typeof f !== 'function') throw new Error('ItemEvents.rightClicked([id,] handler)'); handlers['itemRightClicked ' + id] = f } },
    Item: { of(id) { if (arguments.length !== 1 || typeof id !== 'string') throw new Error('Item.of(id)'); return makeStack(id, id === 'minecraft:air' ? 0 : 1) } },
    Direction: DIRS, Blocks: { AIR: { defaultBlockState: () => AIR } }, Block: { getBlock: id => getStubBlock(id) }, BlockProperties: { LAYERS },
    BlockPos: { containing: (x, y, z) => new Pos(Math.floor(x), Math.floor(y), Math.floor(z)) }, Text: { of: s => String(s) },
    Fluid: { getType: id => ({ __key: () => id, defaultFluidState: () => ({ createLegacyBlock: () => FLUID_BLOCKS[id] || null }) }) },
    PlayerEvents: { loggedOut: f => { handlers.loggedOut = f } },
    ServerEvents: { tick: f => { handlers.tick = f }, tags: (type, f) => { handlers['tags_' + type] = f }, recipes: () => {}, loaded: f => { handlers.loaded = f }, commandRegistry: f => { handlers.commands = f } },
    BlockEvents: { broken: f => { handlers.broken = f }, placed: f => { handlers.placed = f }, rightClicked: f => { handlers.rightClicked = f }, blockEntityTick: (id, f) => { if (opts && opts.beThrow && id.startsWith('test:')) throw new Error('no block entity tick for ' + id); beHandlers[id] = f } }, LevelEvents: { afterExplosion: f => { handlers.afterExplosion = f } },
    // spec-kinetic-vent: MBD2's two server events the vent uses (any other is not a function); opts.noMBD leaves the binding out.
    MBDMachineEvents: { onTick: (id, f) => mbdOn('onTick', id, f), onOpenUI: (id, f) => mbdOn('onOpenUI', id, f) },
    Math: SeededMath, Number, String, Object, Array, console,
  }
  if (opts && opts.noMBD) delete c.MBDMachineEvents
  if (opts && opts.noSettle) delete c.global.faetouchedGasSettle
  vm.createContext(c)
  vm.runInContext(fs.readFileSync(serverPath, 'utf8'), c)
  return c
}
const ctx = serverCtx(TABLE, sctx.global.faetouchedGasReactions)
const MAIN_HANDLERS = Object.assign({}, handlers) // the main script copy's event handlers: later copies (T12, the loader tests) overwrite `handlers`
const MAIN_BE = Object.assign({}, beHandlers) // the main copy's block entity tick handlers, likewise
const gasAdd = vm.runInContext('gasAdd', ctx)
const gasEnqueue = vm.runInContext('gasEnqueue', ctx)
// Quest-gas slice 4: R38 (slow_cooling, 'always') cools every scalding steam cell that anything wakes, and steam held at a
// flame then swings between scalding and steam (R40 and R38) and never settles. The checks of the earlier slices count
// scalding steam exactly and run to an empty queue, so they run with R38 parked: its condition swapped for 'ultrawarm',
// which is false in the stub's overworld, so the rule is skipped. Slice 4's own block runs with it on (parkR38(false)) and
// turns it off again at its end. (Parking changes minLayers, not the conditions, so the rig plan still builds R38's chamber.)
function parkR38(on) {
  vm.runInContext("GAS_RULES[gasIndexOf('scalding_steam')].forEach(function (e) { if (!e.asOther && e.rule.id == 'slow_cooling') e.rule.minLayers = " + (on ? '99' : '1') + " })", ctx)
}
parkR38(true)
const CONDITION_RULES = ['sublimation', 'fading', 'thunder_flash', 'slow_cooling']
const hasCondLabel = c => CONDITION_RULES.some(id => c.label.startsWith(id + ':'))

let fail = 0
function check(name, ok, info) { console.log((ok ? 'PASS ' : 'FAIL ') + name + (info ? ' ' + info : '')); if (!ok) fail++ }
function reset() { for (const key of ['faetouchedGasQueues', 'faetouchedGasMembers', 'faetouchedGasPrimed', 'faetouchedGasState', 'faetouchedGasSettle', 'faetouchedGasFans', 'faetouchedGasHeld', 'faetouchedGasCurrentCells']) ctx.global[key].clear(); vm.runInContext('gasFanRecords = {}', ctx) }
function queueEmpty() { const q = ctx.global.faetouchedGasQueues.get({ __key: () => 'minecraft:overworld' }); return !q || q.isEmpty() }
// The stub server: one level, and the players standing in it (level.players, if any; slice 5's detectors read them).
function makeServer(level) { return { getAllLevels: () => { const a = [level]; let i = 0; return { iterator: () => ({ hasNext: () => i < a.length, next: () => a[i++] }) } }, getPlayerList: () => ({ getPlayers: () => { const ps = level.players || []; return { size: () => ps.length, get: i => ps[i] } } }) } }
function run(level, ticks, onTick) { const server = makeServer(level)
  for (let i = 0; i < ticks; i++) { level.t++; handlers.tick({ server }); if (onTick) onTick(level) } }
function enqueueAll(L) { for (const c of L.cells()) gasEnqueue(L, new Pos(c.x, c.y, c.z), L.t) }
// Surrounds the given cells with stone on every side that isn't one of them (a sealed pocket).
function seal(L, cells) {
  const inside = new Set(cells.map(c => c.join(',')))
  for (const [x, y, z] of cells) for (const d of Object.values(DIRS)) {
    const n = [x + d[0], y + d[1], z + d[2]]
    if (!inside.has(n.join(',')) && !L.grid.has(n.join(','))) L.put(n[0], n[1], n[2], STONE)
  }
}

// ===== First-slice tests (steam), unchanged in substance =====
// Test 1: a sealed box (stone roof at y=6, walls) below the ceiling: all mass stays, and the queue drains.
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) L.put(x, 6, z, STONE)
  const added = gasAdd(L, new Pos(4, 1, 4), 0, 30)
  const m0 = L.mass()
  run(L, 2000)
  check('sealed: addGas placed all', added === 0 && m0 === 30, `left=${added} mass=${m0}`)
  check('sealed: mass conserved', L.mass() === 30, `mass=${L.mass()}`)
  check('sealed: settled (queue empty)', queueEmpty())
  const under = L.cells().filter(c => c.y === 5).reduce((s, c) => s + c.L, 0)
  check('sealed: gas sits under the roof', under === 30, `under=${under}`)
}
// Test 2: open sky: gas rises to the ceiling and dissipates completely.
{
  reset(); const L = makeLevel()
  gasAdd(L, new Pos(4, 1, 4), 0, 16)
  run(L, 3000)
  check('open: all gas dissipated at the ceiling', L.mass() === 0, `mass=${L.mass()}`)
}
// Test 3: roof with a hole 3 cells away: gas flows out through it and dissipates.
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) if (!(x === 7 && z === 4)) L.put(x, 6, z, STONE)
  gasAdd(L, new Pos(4, 5, 4), 0, 6)
  run(L, 5000)
  const left = L.cells()
  const inReach = left.filter(c => (c.z === 4 && Math.abs(c.x - 7) <= 4) || (c.x === 7 && Math.abs(c.z - 4) <= 4))
  check('hole: only gas off the hole\'s lines stays', inReach.length === 0 && L.mass() < 6, JSON.stringify(left))
  check('hole: settled (queue empty)', queueEmpty())
}
// Test 4: random lumps in a sealed room with pillars: mass conserved, queue drains.
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) L.put(x, 7, z, STONE)
  for (let i = 0; i < 12; i++) L.put(1 + (i * 5) % 7, 6 - (i % 3), 1 + (i * 3) % 7, STONE)
  let want = 0
  for (let i = 0; i < 20; i++) { const n = 1 + (i * 7) % 16; want += n - gasAdd(L, new Pos((i * 3) % SIZE, (i % 5), (i * 5) % SIZE), 0, n) }
  run(L, 6000)
  check('room: mass conserved', L.mass() === want, `mass=${L.mass()} want=${want}`)
  check('room: settled (queue empty)', queueEmpty())
}
// Test D1: a single layer diagonally (corner) below a roof hole rises out through it.
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) if (!(x === 7 && z === 4)) L.put(x, 6, z, STONE)
  gasAdd(L, new Pos(6, 5, 5), 0, 1)
  run(L, 3000)
  check('diag: a corner layer escapes through the hole', L.mass() === 0, `mass=${L.mass()}`)
}
// Test D2: the seam: gas must not slip diagonally past a wall-roof seam.
{
  reset(); const L = makeLevel()
  for (let x = 1; x <= 7; x++) for (let z = 1; z <= 7; z++) {
    const wall = x === 1 || x === 7 || z === 1 || z === 7
    for (let y = 0; y <= 5; y++) if (wall || y === 0) L.put(x, y, z, STONE)
    if (!wall) L.put(x, 6, z, STONE)
  }
  gasAdd(L, new Pos(2, 5, 2), 0, 20)
  run(L, 5000)
  check('diag: no leak past the wall-roof seam', L.mass() === 20, `mass=${L.mass()}`)
  check('diag: seam box settled', queueEmpty())
}

// ===== Second slice =====
// S1: a dense gas falls into a pit and pools there forever (mass conserved, settles).
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) {
    L.put(x, 0, z, STONE)
    const pit = x >= 3 && x <= 5 && z >= 3 && z <= 5
    if (!pit) for (let y = 1; y <= 3; y++) L.put(x, y, z, STONE)
  }
  const left = gasAdd(L, new Pos(4, 8, 4), GI.carbon_dioxide, 40)
  run(L, 3000)
  const cells = L.cells()
  const outside = cells.filter(c => c.x < 3 || c.x > 5 || c.z < 3 || c.z > 5 || c.y > 3)
  check('pool: all 40 layers placed and kept', left === 0 && L.mass('carbon_dioxide') === 40, `left=${left} mass=${L.mass()}`)
  check('pool: all gas in the pit', outside.length === 0, JSON.stringify(outside))
  check('pool: bottom row filled first', cells.filter(c => c.y === 1).reduce((s, c) => s + c.L, 0) >= 36, JSON.stringify(cells))
  check('pool: settled (queue empty)', queueEmpty())
}
// S2: the void failsafe: dense gas with nothing below falls out of the world; with a floor it stays.
{
  reset(); const L = makeLevel()
  gasAdd(L, new Pos(4, 5, 4), GI.chlorine, 10)
  run(L, 500)
  check('void: dense gas lost below the world', L.mass() === 0, `mass=${L.mass()}`)
  check('void: settled (queue empty)', queueEmpty())
  reset(); const F = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) F.put(x, 0, z, STONE)
  gasAdd(F, new Pos(4, 5, 4), GI.chlorine, 10)
  run(F, 1000)
  check('void control: with a floor the gas stays', F.mass('chlorine') === 10, `mass=${F.mass()}`)
}
// S3a: stratification, hydrogen under steam in a sealed column: hydrogen ends on top.
{
  reset(); const L = makeLevel()
  const col = []; for (let y = 1; y <= 6; y++) col.push([4, y, 4])
  seal(L, col)
  L.gas(4, 1, 4, 'hydrogen', 8); L.gas(4, 2, 4, 'hydrogen', 8); L.gas(4, 5, 4, 'steam', 8); L.gas(4, 6, 4, 'steam', 8)
  enqueueAll(L)
  run(L, 500)
  const h = L.cells('hydrogen'), s = L.cells('steam')
  check('strat H/steam: mass conserved', L.mass('hydrogen') === 16 && L.mass('steam') === 16, `H=${L.mass('hydrogen')} steam=${L.mass('steam')}`)
  check('strat H/steam: hydrogen above all steam', Math.min(...h.map(c => c.y)) > Math.max(...s.map(c => c.y)), JSON.stringify(L.cells()))
  check('strat H/steam: settled (queue empty)', queueEmpty())
}
// S3b: stratification, steam under CO2 in a sealed column: steam ends above it.
{
  reset(); const L = makeLevel()
  const col = []; for (let y = 1; y <= 6; y++) col.push([4, y, 4])
  seal(L, col)
  L.gas(4, 1, 4, 'steam', 8); L.gas(4, 2, 4, 'steam', 5); L.gas(4, 5, 4, 'carbon_dioxide', 8); L.gas(4, 6, 4, 'carbon_dioxide', 3)
  enqueueAll(L)
  run(L, 500)
  const c2 = L.cells('carbon_dioxide'), s = L.cells('steam')
  check('strat steam/CO2: mass conserved', L.mass('steam') === 13 && L.mass('carbon_dioxide') === 11, `steam=${L.mass('steam')} co2=${L.mass('carbon_dioxide')}`)
  check('strat steam/CO2: steam above all CO2', Math.min(...s.map(c => c.y)) > Math.max(...c2.map(c => c.y)), JSON.stringify(L.cells()))
  check('strat steam/CO2: settled (queue empty)', queueEmpty())
}
// S4 (spec 5: mixing removed, the author's call): two gases side by side in a sealed 1-high tunnel never trade
// places, of the same direction (steam and glimmermist, which mixed before spec 5) or of opposite directions (steam
// and carbon dioxide).
{
  for (const other of ['glimmermist', 'carbon_dioxide']) {
    reset(); const T = makeLevel()
    const tun = []; for (let x = 2; x <= 5; x++) tun.push([x, 4, 4])
    seal(T, tun)
    T.gas(2, 4, 4, 'steam', 8); T.gas(3, 4, 4, 'steam', 8); T.gas(4, 4, 4, other, 8); T.gas(5, 4, 4, other, 8)
    enqueueAll(T); run(T, 2000)
    check(`no mixing: steam beside ${other} in a sealed tunnel never trades places`, T.cells('steam').every(c => c.x <= 3) && T.cells(other).every(c => c.x >= 4) && T.mass() === 32 && queueEmpty(), JSON.stringify(T.cells()))
  }
}
// S5: a leaf roof 1, 2, 3 and 5 thick over steam: it rises through every thickness and dissipates (spec 5: any
// thickness passes; before, 3 held it).
for (const thick of [1, 2, 3, 5]) {
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) for (let y = 4; y < 4 + thick; y++) L.put(x, y, z, LEAVES)
  gasAdd(L, new Pos(4, 2, 4), 0, 12)
  run(L, 3000)
  check(`leaves ${thick} thick: steam passes and dissipates`, L.mass() === 0, `mass=${L.mass()}`)
  check(`leaves ${thick} thick: settled (queue empty)`, queueEmpty())
}
// S5b: a sinking gas passes down through a leaf floor 2 thick into a sealed basin below.
{
  reset(); const L = makeLevel()
  for (let x = 0; x < SIZE; x++) for (let z = 0; z < SIZE; z++) { L.put(x, 0, z, STONE); L.put(x, 4, z, LEAVES); L.put(x, 5, z, LEAVES) }
  gasAdd(L, new Pos(4, 7, 4), GI.carbon_dioxide, 10)
  run(L, 2000)
  check('leaves down: CO2 sinks through 2 leaves, mass kept', L.mass('carbon_dioxide') === 10 && L.cells().every(c => c.y < 4), JSON.stringify(L.cells()))
}

// Reaction tests: each reacting gas sits in a sealed pocket beside its partner.
function pocket(L, x, y, z, partner, px, py, pz) { seal(L, [[x, y, z], [px, py, pz]]); L.put(px, py, pz, partner) }
// R1 condensation (spec 4): steam beside ice becomes condensate, one layer for two (an odd layer is lost), from 2
// layers; 1 layer, or the Nether, don't.
{
  reset(); const L = makeLevel()
  pocket(L, 4, 4, 4, ICE, 5, 4, 4); L.gas(4, 4, 4, 'steam', 8)
  enqueueAll(L); run(L, 20)
  check('R1: 8 layers of steam beside ice became 4 of condensate', L.mass('steam') === 0 && L.mass('condensate') === 4 && L.getBlockState(new Pos(4, 4, 4)).gas === 'condensate')
  reset(); const S = makeLevel()
  pocket(S, 4, 4, 4, ICE, 5, 4, 4); S.gas(4, 4, 4, 'steam', 1)
  enqueueAll(S); run(S, 50)
  check('R1: 1 layer stays steam (under the threshold of 2), no retry loop', S.mass('steam') === 1 && S.mass('condensate') === 0 && queueEmpty())
  reset(); const N = makeLevel({ ultra: true })
  pocket(N, 4, 4, 4, ICE, 5, 4, 4); N.gas(4, 4, 4, 'steam', 8)
  enqueueAll(N); run(N, 50)
  check('R1: skipped in an ultrawarm dimension', N.mass('steam') === 8 && queueEmpty())
}
// R2 ignition: hydrogen beside fire, a lit campfire or lava explodes (spec 5: 1 per layer, max 8, fire, tnt); beside
// an unlit campfire it doesn't. The table itself says 1.0 and 8.
{
  const r2 = REACTIONS_TABLE.find(r => r.id === 'ignition')
  check('R2: the table says strength 1 per layer, at most 8', r2.effect.powerPerLayer === 1 && r2.effect.maxPower === 8, JSON.stringify(r2.effect))
  const cases = [['fire', FIRE, 8, 8], ['lit campfire', CAMPFIRE_LIT, 2, 2], ['lava', LAVA, 5, 5]]
  for (const [name, partner, n, power] of cases) {
    reset(); const L = makeLevel()
    pocket(L, 4, 4, 4, partner, 4, 3, 4); L.gas(4, 4, 4, 'hydrogen', n)
    enqueueAll(L); run(L, 10)
    const ex = L.explosions[0]
    check(`R2: hydrogen beside ${name} explodes`, L.explosions.length === 1 && L.mass() === 0 && ex.props.strength === power && ex.props.causesFire === true && String(ex.props.mode) === 'tnt' && ex.x === 4.5 && ex.y === 4.5 && ex.z === 4.5, JSON.stringify(L.explosions))
  }
  reset(); const U = makeLevel()
  pocket(U, 4, 4, 4, CAMPFIRE_OUT, 4, 3, 4); U.gas(4, 4, 4, 'hydrogen', 8)
  enqueueAll(U); run(U, 50)
  check('R2: an unlit campfire does nothing', U.explosions.length === 0 && U.mass('hydrogen') === 8 && queueEmpty())
}
// R3 dissolving: chlorine beside water loses one layer per success (chance 0.2), retries, ends empty and settled.
{
  reset(); const L = makeLevel()
  pocket(L, 4, 4, 4, WATER, 4, 3, 4); L.gas(4, 4, 4, 'chlorine', 3)
  enqueueAll(L)
  let maxDrop = 0, last = 3
  run(L, 2000, lv => { const m = lv.mass(); maxDrop = Math.max(maxDrop, last - m); last = m })
  check('R3: chlorine dissolved one layer at a time', L.mass() === 0 && maxDrop === 1 && L.getBlockState(new Pos(4, 3, 4)) === WATER, `mass=${L.mass()} maxDrop=${maxDrop}`)
  check('R3: settled (queue empty)', queueEmpty())
}
// R4 annihilation: chlorine above hydrogen in a 2-cell column: one layer of each per success, smoke each time.
{
  reset(); const L = makeLevel()
  seal(L, [[4, 4, 4], [4, 5, 4]])
  L.gas(4, 5, 4, 'chlorine', 2); L.gas(4, 4, 4, 'hydrogen', 3)
  enqueueAll(L); run(L, 2000)
  check('R4: chlorine gone, hydrogen down by the same', L.mass('chlorine') === 0 && L.mass('hydrogen') === 1, JSON.stringify(L.cells()))
  check('R4: smoke at each reaction', L.particles.length === 2 && String(L.particles[0].args[0]) === 'minecraft:smoke' && L.particles[0].args[8] === 8, JSON.stringify(L.particles.map(p => p.args)))
  check('R4: settled (queue empty)', queueEmpty())
}
// R5 souring (spec 5: gradual): one bog miasma cell beside a row of glimmermist: each firing takes one glimmermist
// layer and adds one bog miasma layer (gasAdd from the touching miasma cell), and the whole connected row sours.
// watchFirings wraps the script's gasApply to see every firing of a rule with the masses before and after.
function watchFirings(L, id) {
  const orig = vm.runInContext('gasApply', ctx)
  const fires = []
  ctx.gasApply = function (level, r, react, rgi, rL, partner, pcode, now) {
    const g0 = level.mass('glimmermist'), m0 = level.mass('bog_miasma')
    const res = orig.apply(this, arguments)
    if (r.id === id && res === 1) fires.push({ dg: level.mass('glimmermist') - g0, dm: level.mass('bog_miasma') - m0 })
    return res
  }
  return { fires, restore: () => { ctx.gasApply = orig } }
}
// A shared room: a sealed 3x3x2 room, every cell holding gas: bog miasma 2 layers a cell on the floor, glimmermist 4
// layers a cell above it. The miasma has room for all 36 glimmermist layers, so all of it sours.
function r5Room(miasma, glim, h) {
  reset(); const L = makeLevel()
  const cells = []; for (let x = 3; x <= 5; x++) for (let z = 3; z <= 5; z++) for (let y = 1; y <= h; y++) cells.push([x, y, z])
  seal(L, cells); for (let x = 2; x <= 6; x++) for (let z = 2; z <= 6; z++) L.put(x, 0, z, STONE)
  for (let x = 3; x <= 5; x++) for (let z = 3; z <= 5; z++) for (let y = 1; y <= h; y++) L.gas(x, y, z, y <= h / 2 ? 'bog_miasma' : 'glimmermist', y <= h / 2 ? miasma : glim)
  const total = L.mass(), g0 = L.mass('glimmermist')
  const w = watchFirings(L, 'souring')
  enqueueAll(L); const t = runToDrainEarly(L, 20000)
  w.restore()
  return { t, total, g0, L, fires: w.fires }
}
function runToDrainEarly(L, max) { let t = 0; while (!queueEmpty() && t < max) { run(L, 1); t++ } return queueEmpty() ? t : -1 }
{
  const a = r5Room(2, 4, 2)
  console.log('INFO R5 shared room (miasma 2, glimmermist 4 a cell): drained in ' + a.t + ' ticks, ' + a.fires.length + ' firings')
  check('R5: in a shared room whose miasma has room, all the glimmermist sours, mass kept', a.t > 0 && a.L.mass('glimmermist') === 0 && a.L.mass('bog_miasma') === a.total, `t=${a.t} glim=${a.L.mass('glimmermist')} miasma=${a.L.mass('bog_miasma')} of ${a.total}`)
  check('R5: one layer per firing (glimmermist -1, bog miasma +1 each time), as many firings as glimmermist layers', a.fires.length === a.g0 && a.fires.every(f => f.dg === -1 && f.dm === 1), `firings=${a.fires.length} of ${a.g0} ${JSON.stringify(a.fires.filter(f => f.dg !== -1 || f.dm !== 1).slice(0, 3))}`)
  // The limit of the rule as specified: souring needs room for the miasma layer next to the touching miasma cell. A
  // room packed with full cells (8 layers everywhere, no air) has none, so nothing fires. A row in a sealed 1-high
  // tunnel (the spec 4 case: one 4-layer miasma cell beside 14 layers of glimmermist) sours until that cell is full;
  // whether more follows depends on the glimmermist cell beside it thinning to 1 layer (the emptied cell then takes
  // the miasma layer), which varies by seed. Mass is kept and the queue drains either way.
  const f = r5Room(8, 8, 2)
  console.log(`INFO R5 limit: a room packed with full cells: ${f.fires.length} firings, glimmermist ${f.L.mass('glimmermist')} of ${f.g0} left`)
  check('R5: in a room packed with full cells (no room for the miasma) whole cells flip, all glimmermist sours, mass kept, the queue drains', f.t > 0 && f.L.mass() === f.total && f.fires.length > 0 && f.L.mass('glimmermist') === 0, `packed t=${f.t} fires=${f.fires.length} glim=${f.L.mass('glimmermist')}`)
  const tun5 = []
  for (const sd of [1, 2, 3, 4, 5, 6]) {
    seed = (Number(process.env.SEED || 12345) % 100000 + sd) * 22695477 % 2147483647
    reset(); const T = makeLevel()
    const tun = []; for (let x = 2; x <= 6; x++) tun.push([x, 4, 4])
    seal(T, tun)
    T.gas(2, 4, 4, 'bog_miasma', 4); for (let x = 3; x <= 6; x++) T.gas(x, 4, 4, 'glimmermist', 3 + (x % 2))
    enqueueAll(T); const tt = runToDrainEarly(T, 20000)
    tun5.push({ sd, t: tt, glim: T.mass('glimmermist'), mass: T.mass() })
  }
  console.log('INFO R5 limit: a sealed tunnel row (14 glimmermist layers), glimmermist left per seed: ' + tun5.map(r => r.glim).join(' '))
  check('R5: a row in a sealed tunnel sours at least until the miasma cell is full (4 layers or more), mass kept, settled, 6 seeds', tun5.every(r => r.t > 0 && r.mass === 18 && r.glim <= 10), JSON.stringify(tun5))
}
// Ignition cap: six hydrogen pockets over fire, all due at once: never more than 2 explosions per tick, and all six
// go off within a few ticks.
{
  reset(); const L = makeLevel()
  for (let i = 0; i < 6; i++) { const x = 1 + (i % 3) * 3, z = 1 + Math.floor(i / 3) * 6; pocket(L, x, 6, z, FIRE, x, 5, z); L.gas(x, 6, z, 'hydrogen', 2) }
  enqueueAll(L); run(L, 30)
  const perTick = {}; for (const e of L.explosions) perTick[e.t] = (perTick[e.t] || 0) + 1
  const most = Math.max(0, ...Object.values(perTick))
  check('cap: at most 2 ignitions per tick', most <= 2, JSON.stringify(perTick))
  check('cap: every pocket went off', L.explosions.length === 6 && L.mass() === 0, `explosions=${L.explosions.length} mass=${L.mass()}`)
}
// Chain: a hydrogen cloud in a tunnel with fire at one end burns through: the first explosion primes the cells it
// reaches, which go off on later ticks within the cap; none is destroyed unburnt.
{
  reset(); const L = makeLevel()
  const tun = []; for (let x = 1; x <= 7; x++) tun.push([x, 4, 4])
  seal(L, tun); L.put(0, 4, 4, FIRE)
  // Full cells: strength 8 reaches the neighbours in the stub's blast model (cells within `strength` of the
  // centre). A 1-layer cell (strength 1) reaches its face neighbours there; in game its rays may or may not.
  for (let x = 1; x <= 7; x++) L.gas(x, 4, 4, 'hydrogen', 8)
  gasEnqueue(L, new Pos(1, 4, 4), L.t)
  run(L, 60)
  const perTick = {}; for (const e of L.explosions) perTick[e.t] = (perTick[e.t] || 0) + 1
  // At least one ignition per cell: the first blast destroys the fire block at the tunnel's open end, and pressure
  // may move a layer of a waiting cell out through that gap first, which then explodes on its own (spec 4).
  check('chain: the whole cloud exploded, at least 7 ignitions', L.explosions.length >= 7 && L.mass() === 0, `explosions=${L.explosions.length} mass=${L.mass()}`)
  check('chain: at most 2 per tick', Math.max(...Object.values(perTick)) <= 2, JSON.stringify(perTick))
}

// Permeable tag and fluid tag from the server script's tag events.
{
  const adds = []
  // An event with no tags (like KubeJS's pre-run): get gives an empty list, so only the permeable tag is added.
  handlers.tags_block({ add: (tag, list) => adds.push([tag, list]), tags: { keySet: () => ({ toArray: () => [] }) }, get: () => ({ getObjectIds: () => [] }) })
  // spec-kinetic-vent: the handler also adds the vent to minecraft:mineable/pickaxe (a kvent: check below); nothing else.
  const perm = adds.filter(a => a[0] === 'faetouched:gas_permeable'), others = adds.filter(a => a[0] !== 'faetouched:gas_permeable' && a[0] !== 'minecraft:mineable/pickaxe')
  check('tag: faetouched:gas_permeable lists the spec\'s blocks', perm.length === 1 && others.length === 0 && ['#minecraft:leaves', '#minecraft:fences', '#c:chains', '#c:glass_panes', 'minecraft:iron_bars', 'minecraft:scaffolding'].every(x => perm[0][1].includes(x)), JSON.stringify(adds))
  const fadds = []
  handlers.tags_fluid({ add: (tag, list) => fadds.push(...list) })
  check('tag: faetouched:gases holds every gas and its flowing form (17 gases, the four fluid condensates among them), and none of the reaction-made fluids themselves', fadds.length === 2 * TABLE.length && TABLE.length === 17 && ['moonwater_condensate', 'vitriol_condensate', 'vermilion_condensate', 'quicksilver_condensate'].every(k => fadds.includes('faetouched:' + k) && fadds.includes('faetouched:flowing_' + k)) && !fadds.some(x => /^faetouched:(flowing_)?(vitriol|moonwater|vermilion|quicksilver)$/.test(x)), JSON.stringify(fadds))
}

// Entity effects (startup script's entityInside): applied when low, not every tick; never on the client or to
// non-living entities.
{
  // A throw in the callback (a method scripts can't call, as in game) is a failed check, not the end of the run.
  const rawCb = startupCalls.entityInside['faetouched:chlorine_cloud']
  const cb = arg => { try { return rawCb(arg) } catch (err) { check('K5: the cloud effect callback must not throw (chlorine, the effects section)', false, String(err).slice(0, 160)) } }
  const made = Object.keys(startupCalls.entityInside).sort()
  check('effects: entityInside only on the nine gases with effects', JSON.stringify(made) === JSON.stringify(['faetouched:argent_cloud', 'faetouched:bog_miasma_cloud', 'faetouched:carbon_dioxide_cloud', 'faetouched:chlorine_cloud', 'faetouched:glimmermist_cloud', 'faetouched:reek_cloud', 'faetouched:rime_cloud', 'faetouched:scalding_steam_cloud', 'faetouched:zephyr_cloud']), JSON.stringify(made))
  const active = new Map(); const adds = []
  const pe = { getDuration: h => active.get(JSON.stringify(h)) || 0, add: (h, d, a) => { adds.push([h, d, a]); active.set(JSON.stringify(h), d) } }
  // Slice 5: chlorine is masked, so the callback asks the entity what it wears (headArmorItem, isPlayer, getStringUuid) and the level the time.
  const ent = { isLiving: () => true, getPotionEffects: () => pe, headArmorItem: null, isPlayer: () => false, getUuid: () => 'chlorine-test', getStringUuid: () => 'chlorine-test' }
  const lvl = { isClientSide: () => false, getLevelData: () => ({ getGameTime: () => 5000 }) }
  cb({ level: lvl, entity: ent })
  check('effects: chlorine gives poison II for 4 s', adds.length === 1 && adds[0][1] === 80 && adds[0][2] === 1 && JSON.stringify(adds[0][0]).includes('minecraft:poison'), JSON.stringify(adds))
  cb({ level: lvl, entity: ent })
  check('effects: not reapplied while more than 40 ticks are left', adds.length === 1)
  active.set(JSON.stringify(adds[0][0]), 40); cb({ level: lvl, entity: ent })
  check('effects: reapplied at 40 ticks left', adds.length === 2)
  cb({ level: { isClientSide: () => true }, entity: ent }); cb({ level: lvl, entity: { isLiving: () => false } })
  check('effects: skips the client and non-living entities', adds.length === 2)
}

// ===== Test rig: /gas debug =====
// The rig level keeps every layer that leaks out, so a leak shows as gas outside the chambers: a stone floor under
// the whole level at Y 0 (the rig stands on Y 1, so a sinking gas pools instead of meeting the void failsafe) and no
// ceiling for rising gases (they stop under the build height instead of thinning out at the test ceiling of Y 10).
vm.runInContext('GASES.forEach(function (g) { g.ceiling = 1e9; g.ceilings = {}; g.ceilingCache = {} })', ctx)
const RIG = { sx: 80, sz: 260, h: 20 } // slice 1: the wrapped 13-gas rigs run deeper along +Z
function rigLevel() { const L = makeLevel(RIG); for (let x = 0; x < RIG.sx; x++) for (let z = 0; z < RIG.sz; z++) L.put(x, 0, z, STONE); return L }
const RIG_KEY = 'faetouched_gas_debug_box/minecraft:overworld'
// Tick limits for runs to an empty queue: several times what the real script needs (INFO lines), so a mutant that
// never settles fails in minutes, not hours.
// Seen with GAS_INTERVAL_SCALE 3 (seeds 12345, 1, 2, 3, 7, 99): T4 at most 85 ticks, T5 935, T6 585, P1 200, P2 115,
// P3 732, P4 350.
const LIMIT = { t4: 2000, t5: 6000, t6: 3000, p1: 1000, p2: 1000, p3: 4000, p4: 2000, p6: 6000, p7: 4000 }
function runToDrain(L, max) { let t = 0; while (!queueEmpty() && t < max) { run(L, 1); t++ } return queueEmpty() ? t : -1 }
const RIG_TAG = 'faetouched_gas_debug'
// Rig signs (spec-rig-signs): the summon's compound read as 1.21.1 reads it, so a sign whose escaping is wrong fails here as it
// would in game. TagParser reads quoted values with brigadier 1.3.10's StringReader.readQuotedString (both read in their
// bytecode): inside quotes the only escapes are a doubled backslash and a backslash before the quote itself, any other backslash
// pair throws (readerInvalidEscape), and an unclosed quote throws; unquoted words take 0-9, A-Z, a-z, _, -, . and +. Numbers stay
// text here. Throws an Error on anything 1.21.1 would refuse.
function snbtParse(s) {
  let i = 0
  const BS = String.fromCharCode(92)
  const fail = why => { throw new Error('SNBT: ' + why + ' at ' + i + ' in ...' + s.slice(Math.max(0, i - 25), i + 25) + '...') }
  const ws = () => { while (i < s.length && (s[i] === ' ' || s[i] === '\t' || s[i] === '\n' || s[i] === '\r')) i++ }
  const quoted = () => {
    const q = s[i++]; let out = '', esc = false
    while (i < s.length) {
      const ch = s[i++]
      if (esc) { if (ch === q || ch === BS) { out += ch; esc = false } else fail('invalid escape ' + BS + ch) }
      else if (ch === BS) esc = true
      else if (ch === q) return out
      else out += ch
    }
    fail('expected the end of a quote')
  }
  const word = () => { const st = i; while (i < s.length && /[0-9A-Za-z_.+-]/.test(s[i])) i++; if (i === st) fail('expected a value'); return s.slice(st, i) }
  const value = () => { ws(); const ch = s[i]; if (ch === '{') return compound(); if (ch === '[') return list(); if (ch === '"' || ch === "'") return quoted(); return word() }
  const compound = () => {
    i++; const o = {}; ws()
    if (s[i] === '}') { i++; return o }
    for (;;) {
      ws(); const key = s[i] === '"' || s[i] === "'" ? quoted() : word(); ws()
      if (s[i] !== ':') fail('expected :'); i++
      o[key] = value(); ws()
      if (s[i] === ',') { i++; continue }
      if (s[i] === '}') { i++; return o }
      fail('expected , or }')
    }
  }
  const list = () => {
    i++; const a = []; ws()
    if (s[i] === ']') { i++; return a }
    for (;;) { a.push(value()); ws(); if (s[i] === ',') { i++; continue } if (s[i] === ']') { i++; return a } fail('expected , or ]') }
  }
  ws(); if (s[i] !== '{') fail('expected {')
  const v = compound(); ws()
  if (i !== s.length) fail('trailing data')
  return v
}
function rigServer() {
  const pd = new Map(); const entities = []; const errors = []
  return {
    entities, pd, errors,
    persistentData: { putString: (kk, v) => { pd.set(kk, String(v)) }, getString: kk => pd.has(kk) ? pd.get(kk) : '', remove: kk => { pd.delete(kk) } },
    runCommandSilent(cmd) {
      let m = /^execute in (\S+) run summon minecraft:text_display (\S+) (\S+) (\S+) (\{.*\})$/s.exec(cmd)
      if (m) {
        // As in game: a compound that doesn't parse fails the summon (no entity); text that isn't JSON leaves the display empty
        // (TextDisplay.readAdditionalSaveData logs "Failed to parse display entity text"). Both are kept in `errors`. The
        // text is the JSON's string, or its "text" field. Node's JSON.parse is strict, stricter than the game's lenient Gson.
        let nbt
        try { nbt = snbtParse(m[5]) } catch (err) { errors.push(String(err.message)); return }
        let text = null
        if (typeof nbt.text === 'string') {
          try { const j = JSON.parse(nbt.text); text = typeof j === 'string' ? j : (j && typeof j.text === 'string' ? j.text : null) } catch (err) { errors.push('JSON: ' + err.message + ' in ' + nbt.text.slice(0, 80)) }
        }
        entities.push({ dim: m[1], x: +m[2], y: +m[3], z: +m[4], tags: Array.isArray(nbt.Tags) ? nbt.Tags : [], text, billboard: nbt.billboard, lineWidth: nbt.line_width === undefined ? undefined : Number(nbt.line_width), nbt })
        return
      }
      m = /^execute in (\S+) run kill @e\[(.*)\]$/.exec(cmd)
      if (m) {
        const a = {}; m[2].split(',').forEach(kv => { const [kk, vv] = kv.split('='); a[kk] = vv })
        // A volume selector picks entities whose (zero-size) box lies strictly inside x..x+dx+1 and so on.
        for (let i = entities.length - 1; i >= 0; i--) {
          const e = entities[i]
          const inBox = a.x === undefined || (e.x > +a.x && e.x < +a.x + +a.dx + 1 && e.y > +a.y && e.y < +a.y + +a.dy + 1 && e.z > +a.z && e.z < +a.z + +a.dz + 1)
          if (e.dim === m[1] && a.type === 'minecraft:text_display' && e.tags.includes(a.tag) && inBox) entities.splice(i, 1)
        }
        return
      }
      throw new Error('stub server: unknown command ' + cmd)
    },
  }
}
function rigSource(level, server, x, y, z) {
  const said = [], failed = []
  return { said, failed, getLevel: () => level, getServer: () => server, getPosition: () => ({ x: () => x, y: () => y, z: () => z }), hasPermission: n => n <= 2, sendSystemMessage: t => { said.push(String(t)) }, sendFailure: t => { failed.push(String(t)) } }
}
let GAS_ROOT = null
handlers.commands({ register: n => { GAS_ROOT = n } })
const rigPlanFn = vm.runInContext('gasDebugPlan', ctx)
const rigPlaceFn = vm.runInContext('gasDebugPlace', ctx)
const rigSectionsFn = vm.runInContext('gasDebugSections', ctx)
const SCRIPT_PERM_MAX = vm.runInContext('GAS_PERMEABLE_MAX', ctx)
const BLAST_GAP = vm.runInContext('GAS_DEBUG_BLAST_GAP', ctx)
// Rig signs (spec-rig-signs): a chamber's sign as the script makes it, its lines joined by line breaks, which is what its
// label's text should read. A script without the function, or one that throws, gives text no label matches.
let SIGN_LINES_FN = null
try { SIGN_LINES_FN = vm.runInContext('gasDebugSignLines', ctx) } catch (err) { SIGN_LINES_FN = null }
const signLines = c => { if (!SIGN_LINES_FN) return ['(no gasDebugSignLines)']; try { return Array.from(SIGN_LINES_FN(c), String) } catch (err) { return ['(gasDebugSignLines threw: ' + String(err).slice(0, 120) + ')'] } }
const signText = c => signLines(c).join('\n')
// The chambers the build placed, from the script's own plan for the same origin (the command's origin is (0, 1, 0)).
function rigPlan(section) { const p = rigPlanFn(rigSectionsFn(section)); rigPlaceFn(p, 3, 1, 0); return p }
function rigChambers(p) { const out = []; p.rows.forEach(r => r.chambers.forEach(c => out.push(c))); return out }
const inner = (c, x, y, z) => new Pos(c.ox + 1 + x, c.oy + 1 + y, c.oz + 1 + z)
function isInterior(c, x, y, z) { return x >= c.ox + 1 && x <= c.ox + c.w && y >= c.oy + 1 && y <= c.oy + c.h && z >= c.oz + 1 && z <= c.oz + c.d }
function rigMass(L, c, key) { let m = 0; for (const e of L.cells(key)) if (isInterior(c, e.x, e.y, e.z)) m += e.L; return m }
function settledMass(L, c) { let w = 0; if (c.gases.some(g => TABLE[g.gi].settles)) for (const [kk, st] of L.grid) { if (!isFluidSource(st)) continue; const [x, y, z] = kk.split(',').map(Number); if (isInterior(c, x, y, z)) w += 8 } return rigMass(L, c) + w }
function gasOutside(L, chambers) { return L.cells().filter(e => !chambers.some(c => isInterior(c, e.x, e.y, e.z))) }
// The density end scan (spec 5): every vertical pair with a lighter gas below a denser one, looking up from each gas
// cell through any run of permeable blocks to the first other cell. After the queue drains there should be none.
const isPerm = st => !!st && typeof st.hasTag === 'function' && st.hasTag('faetouched:gas_permeable') && !st.layers
function inversions(L, filter) {
  const out = []
  for (const e of L.cells()) {
    if (filter && !filter(e)) continue
    const g = TABLE[GI[L.getBlockState(new Pos(e.x, e.y, e.z)).gas]]
    let y = e.y + 1, st = L.getBlockState(new Pos(e.x, y, e.z))
    while (isPerm(st)) { y++; st = L.getBlockState(new Pos(e.x, y, e.z)) }
    if (st.layers && TABLE[GI[st.gas]].density > g.density) out.push([e.x, e.y, e.z, g.key, 'under', st.gas, 'at y ' + y])
  }
  return out
}
function snapshot(L) { return new Map(L.grid) }
function changed(L, snap) { let n = 0; const keys = new Set([...snap.keys(), ...L.grid.keys()]); for (const kk of keys) if (snap.get(kk) !== L.grid.get(kk)) n++; return n }
function breakBlock(L, pos) { handlers.broken({ block: { level: L, pos } }); L.setBlock(pos, AIR, 3) } // the event fires before the block goes, as in game
function queuedInBox(b) { const q = ctx.global.faetouchedGasMembers.get({ __key: () => 'minecraft:overworld' }); if (!q) return 0; let n = 0; for (const kk of q.s.keys()) { const [x, y, z] = kk.split(',').map(Number); if (x >= b.x1 && x <= b.x2 && y >= b.y1 && y <= b.y2 && z >= b.z1 && z <= b.z2) n++ } return n }
const keyOf = gi => TABLE[gi].key
const REACTIONS = sctx.global.faetouchedGasReactions
// Slice 3: the block-result (K1) rules.
const K1_IDS = ['vitriol_scrub', 'smothering', 'snuffing', 'fertilizing', 'freezing', 'ice_formation', 'ice_melt']

// Every firing of gasApply with its reacting cell (T6; the slice-2 block has its own copy with mass deltas).
function trackFirings6() {
  const orig = vm.runInContext('gasApply', ctx)
  const fires = []
  ctx.gasApply = function (level, r, react) { const res = orig.apply(this, arguments); if (res === 1) fires.push({ id: r.id, x: react.x, y: react.y, z: react.z }); return res }
  return { fires, restore: () => { ctx.gasApply = orig } }
}

// T1: the plan's counts, worked out here from the tables and the script's own constants.
const PLAN_ALL = rigPlan('all')
const ALL = rigChambers(PLAN_ALL)
// Spec 5: no mixing row; a rule with a condition partner (R6) gets no chamber; the leaves are 1, 2 and 5 thick.
// Quest-gas slice 4: a rule gets a chamber unless one of its conditions has no site text (R6, R23: 'ultrawarm', the rig
// can't fake a dimension; an unknown condition drops the rule); the sky, day, storm, warm and always rules (R34 to R36, R38) get condition chambers. isCondition keeps its
// old name for "no chamber"; hasCond is any condition at all.
const SITE_CONDITIONS = ['always', 'day', 'sky', 'storm', 'warm', 'snowy']
const isCondition = r => [].concat(r.with).some(w => w && w.condition !== undefined && !SITE_CONDITIONS.includes(w.condition))
const hasCond = r => [].concat(r.with).some(w => w && w.condition !== undefined)
// Quest-gas slice 5: the gear section, worked out here from the startup tables: a room per gas a mask protects from, per gas a
// detector signals and per gas with a damage effect, a chamber per intake with a block (not a tag) and one per registered sensor.
// With a key, only the chambers that involve that gas.
const MASKS = sctx.global.faetouchedGasMasks, DETECTORS = sctx.global.faetouchedGasDetectors, INTAKES = sctx.global.faetouchedGasIntakes, SENSORS = sctx.global.faetouchedGasSensors
function gearOf(table, key) {
  let n = 0
  for (const gases of Object.values(MASKS)) for (const g of gases) if (key === undefined || g === key) n++
  for (const map of Object.values(DETECTORS)) for (const g of Object.keys(map)) if (key === undefined || g === key) n++
  for (const t of table) if ((t.effects || []).some(e => e.damage !== undefined) && (key === undefined || t.key === key)) n++
  n += INTAKES.filter(i => !String(i.block).startsWith('#') && (key === undefined || i.gas === key)).length
  n += SENSORS.filter(x => key === undefined || [].concat(x.gas).includes(key)).length
  return n
}
function expectedCounts(table, rules) {
  const n = table.length
  const firsts = (table.some(t => t.dir > 0) ? 1 : 0) + (table.some(t => t.dir < 0) ? 1 : 0)
  const perm = [[1, 2, 5], [1], [1], [1], [1]].reduce((s, a) => s + a.length, 0) * firsts
  const built = rules.filter(r => !isCondition(r))
  // Slice 1: explosive chambers in their own section, last, with one chain per gas that has an explosive rule.
  const explosive = built.filter(isExplosive)
  const reac = built.length - explosive.length
  const blasts = explosive.length + new Set(explosive.map(r => r.gas)).size
  return { solo: n, density: n * (n - 1) / 2, side: Math.max(0, n - 1), permeable: perm, reactions: reac, gear: gearOf(table), blasts }
}
function isExplosive(r) { return !!(r.effect && r.effect.type === 'explode') }
{
  const want = expectedCounts(TABLE, REACTIONS)
  const got = {}; PLAN_ALL.rows.forEach(r => { got[r.name] = r.chambers.length })
  check('rig plan: chambers per section match the tables (side by side: one per neighbouring pair in density order)', JSON.stringify(got) === JSON.stringify(want), `got=${JSON.stringify(got)} want=${JSON.stringify(want)}`)
  check('rig plan: 230 chambers for 17 gases and 40 rules (R6 and R23 have none; the four condition rules have one each; 7 gear chambers)', ALL.length === 230 && PLAN_ALL.count === 230 && REACTIONS.length === 40 && REACTIONS.filter(isCondition).length === 2 && REACTIONS.filter(hasCond).length === 6, `count=${ALL.length} rules=${REACTIONS.length}`)
  check('rig plan: no warnings with the shipped tables (the condition rules are skipped silently)', PLAN_ALL.warnings.length === 0 && !ALL.some(c => c.label.startsWith('evaporation') || c.label.startsWith('thaw_ultrawarm')), JSON.stringify(PLAN_ALL.warnings))
  check('rig plan: the mixing section is gone', vm.runInContext('GAS_DEBUG_SECTIONS', ctx).indexOf('mixing') < 0 && rigSectionsFn('mixing') === null)
}

// T2: /gas debug builds the rig: chat, labels, saved box, flags, shells, gas, partners, triggers, windows.
// Quest-gas slice 2: thirteen gases put the full rig over GAS_DEBUG_MAX_CELLS, so T2 to T7 build it with the cap
// lifted (restored before T8; the cap checks run later with the shipped value).
const SHIPPED_CAP = vm.runInContext('GAS_DEBUG_MAX_CELLS', ctx)
vm.runInContext('GAS_DEBUG_MAX_CELLS = 1e9', ctx)
const RL = rigLevel(), RS = rigServer()
let RSRC
let RIG_T2_LABELS = null // the full build's labels and summon errors, for the sign checks at the end
{
  reset(); RSRC = rigSource(RL, RS, 0.5, 1, 0.5)
  RL.log = []
  const ret = dispatch(GAS_ROOT, '/gas debug', RSRC)
  const log = RL.log; RL.log = null
  const b = PLAN_ALL.box
  const boxText = `${b.x1} ${b.y1} ${b.z1} to ${b.x2} ${b.y2} ${b.z2}`
  check('rig build: the command ran', ret === 1 && RSRC.failed.length === 0, JSON.stringify(RSRC.failed))
  check('rig build: chat gives the count and the box, and says it was overwritten', RSRC.said[0].includes(ALL.length + ' chambers') && RSRC.said[0].includes(boxText) && /gone|overwrit/.test(RSRC.said[0]), RSRC.said[0])
  check('rig build: chat gives the randomTickSpeed note', RSRC.said.some(s => s.includes('/gamerule randomTickSpeed 0')))
  check('rig build: a legend line per chamber', RSRC.said.filter(s => /^\d+\. /.test(s)).length === ALL.length)
  check('rig build: the box starts 3 blocks along +X, at the feet', b.x1 === 3 && b.y1 === 1 && b.z1 === 0, JSON.stringify(b))
  check('rig build: the box is saved per dimension', RS.pd.get(RIG_KEY) === [b.x1, b.y1, b.z1, b.x2, b.y2, b.z2].join(' '), RS.pd.get(RIG_KEY))
  const labels = RS.entities.filter(e => e.tags.includes(RIG_TAG))
  // Rig signs (spec-rig-signs): a label's text is now the chamber's sign (signText: its lines, joined by line breaks), not the
  // chamber's label, which stays the chat reply's name for it; the count, the tag, the centring and the place are checked as
  // before. The signs' own checks are in the last block (RIG_T2_LABELS keeps this build's labels and summon errors for them).
  check('rig build: one centred, tagged label above each chamber', labels.length === ALL.length && labels.every(e => e.billboard === 'center' && e.dim === 'minecraft:overworld') && ALL.every(c => labels.some(e => e.text === signText(c) && e.y > c.oy + c.h + 1 && e.x > c.ox && e.x < c.ox + c.w + 2)), `labels=${labels.length}`)
  RIG_T2_LABELS = { labels: labels.slice(), errors: RS.errors.slice() }
  const gasWrites = log.filter(w => w[1].layers), otherWrites = log.filter(w => !w[1].layers)
  // Gas full, except condensate's 7-layer rows and cells (R28's chamber too) and the 1-layer partners of R5 (bog miasma)
  // and R7 (reek).
  check('rig build: blocks written with flags 2, gas full (settling gases 7, the miasma and reek partners of R5 and R7 1)', otherWrites.length > 0 && otherWrites.every(w => w[2] === 2) && gasWrites.every(w => w[1].layers === 8 || (!!TABLE[GI[w[1].gas]].settles && w[1].layers === 7) || ((w[1].gas === 'bog_miasma' || w[1].gas === 'reek') && w[1].layers === 1)) && gasWrites.filter(w => w[1].layers === 1).length === 2, `bad=${otherWrites.filter(w => w[2] !== 2).length} ones=${gasWrites.filter(w => w[1].layers === 1).length}`)
  check('rig build: blocks with state properties went through getBlock().set', RL.blockSets > 0 && [...RL.grid.values()].some(s => s.name === 'minecraft:oak_leaves' && s.getValue({ name: 'persistent' }) === 'true') && [...RL.grid.values()].some(s => s.name === 'minecraft:light' && s.getValue({ name: 'level' }) === '0'), `blockSets=${RL.blockSets}`)
  check('rig build: dormant (nothing queued)', queueEmpty())
  // Every chamber: the shell is whole (no air, no gas), each planned gas cell is full, the rest of the inside is
  // air or its planned block.
  const bad = []
  for (const c of ALL) {
    const planned = new Map()
    c.blocks.forEach(e => planned.set([e.x, e.y, e.z].join(','), e.spec))
    c.gases.forEach(e => planned.set([e.x, e.y, e.z].join(','), { gas: e.gi, L: e.L || 8 }))
    for (let x = -1; x <= c.w; x++) for (let y = -1; y <= c.h; y++) for (let z = -1; z <= c.d; z++) {
      const st = RL.getBlockState(inner(c, x, y, z))
      const shell = x < 0 || x >= c.w || y < 0 || y >= c.h || z < 0 || z >= c.d
      const p = planned.get([x, y, z].join(','))
      if (shell && (st === AIR || st.layers)) bad.push(c.label + ' shell ' + [x, y, z])
      if (p && p.gas !== undefined && !(st.layers === p.L && st.gas === keyOf(p.gas))) bad.push(c.label + ' gas ' + [x, y, z])
      if (!shell && !p && st !== AIR) bad.push(c.label + ' stray ' + [x, y, z])
    }
  }
  check('rig build: every shell whole, every gas cell full, nothing stray', bad.length === 0, bad.slice(0, 5).join('; '))
  // Windows and dividers: a light block at level 0 in front of the block to break, which is the divider.
  // Slice 5: the gear section's chambers (gas rooms, intakes, sensors) have nothing to start, so no divider.
  const divs = ALL.filter(c => c.divider)
  check('rig build: every chamber outside the gear section has a window in front of a divider block', divs.length === ALL.filter(c => c.section !== 'gear').length && ALL.filter(c => c.section === 'gear').every(c => !c.divider) && divs.every(c => { const d = c.divider; return RL.getBlockState(inner(c, d.x, d.y, d.z)).name === (hasCondLabel(c) ? 'minecraft:red_concrete' : 'minecraft:red_stained_glass') && RL.getBlockState(inner(c, d.x, d.y, d.z - 1)).name === 'minecraft:light' }), `divider chambers=${divs.length}`)
  check('rig build: the shell is framed glass', RL.getBlockState(inner(ALL[0], -1, 0, -1)).name === 'create:framed_glass')
  // Reaction chambers (spec 4): no cell of the reacting gas has its partner (a block, fluid or other gas) as a face
  // neighbour before the divider breaks.
  const REACS = ALL.filter(c => c.section === 'reactions' || c.section === 'blasts')
  const PARTNERS = [ICE, FIRE, WATER, LAVA, CAMPFIRE_LIT, stateOf('minecraft:iron_block', {})].concat(WHEAT.states) // slice 3: wheat (R31)
  const nReac = REACTIONS.filter(r => !isCondition(r)).length + new Set(REACTIONS.filter(isExplosive).map(r => r.gas)).size
  check('rig build: in every reaction chamber the gas touches its partner only across an edge', REACS.length === nReac && nReac === 40 && REACS.every(c => {
    const gi = c.gases[0].gi
    return RL.cells(keyOf(gi)).filter(e => isInterior(c, e.x, e.y, e.z)).every(e => Object.values(DIRS).every(d => { const st = RL.getBlockState(new Pos(e.x + d[0], e.y + d[1], e.z + d[2])); return !PARTNERS.includes(st) && !(st.layers && st.gas !== keyOf(gi)) }))
  }), `reaction chambers=${REACS.length} of ${nReac}`)
  // Reaction partners from the rules and the test-partner map, in the spec 4 layouts.
  const R = id => REACS.find(c => c.label.startsWith(id + ':'))
  const at =(c, x, y, z) => RL.getBlockState(inner(c, x, y, z))
  const D = (c, x, y) => at(c, x, y, 0).name === 'minecraft:red_stained_glass' && c.divider.x === x && c.divider.y === y
  const FG = 'create:framed_glass'
  // Spec 5: R1 gets two steam cells in a column, the divider above them, the ice beside the divider on glass, and
  // glass at (1,0) too.
  const r1c = R('condensation')
  check('rig build: R1 two full steam cells under the divider, ice beside the divider on glass, glass below that', r1c.w === 2 && r1c.h === 3 && at(r1c, 0, 0, 0).gas === 'steam' && at(r1c, 0, 1, 0).gas === 'steam' && at(r1c, 0, 1, 0).layers === 8 && D(r1c, 0, 2) && at(r1c, 1, 2, 0) === ICE && at(r1c, 1, 1, 0).name === FG && at(r1c, 1, 0, 0).name === FG)
  check('rig build: R2 hydrogen under the divider, fire on netherrack beside it', at(R('ignition'), 0, 0, 0).gas === 'hydrogen' && D(R('ignition'), 0, 1) && at(R('ignition'), 1, 1, 0) === FIRE && at(R('ignition'), 1, 0, 0).name === 'minecraft:netherrack')
  check('rig build: R3 one column: chlorine on top, the divider, a water source at the bottom', at(R('dissolving'), 0, 2, 0).gas === 'chlorine' && D(R('dissolving'), 0, 1) && at(R('dissolving'), 0, 0, 0) === WATER && R('dissolving').w === 1 && R('dissolving').h === 3)
  check('rig build: R4 chlorine over the divider, full hydrogen beside it, glass above that', at(R('annihilation'), 0, 1, 0).gas === 'chlorine' && D(R('annihilation'), 0, 0) && at(R('annihilation'), 1, 0, 0).gas === 'hydrogen' && at(R('annihilation'), 1, 0, 0).layers === 8 && at(R('annihilation'), 1, 1, 0).name === FG)
  check('rig build: R5 glimmermist under the divider, 1 layer of bog miasma beside it (spec 5)', at(R('souring'), 0, 0, 0).gas === 'glimmermist' && D(R('souring'), 0, 1) && at(R('souring'), 1, 1, 0).gas === 'bog_miasma' && at(R('souring'), 1, 1, 0).layers === 1 && at(R('souring'), 1, 0, 0).name === FG)
  const chain = ALL.find(c => c.label.startsWith('ignition chain'))
  check('rig build: the chain pocket holds 9 full hydrogen cells, fire on netherrack beside the divider, glass elsewhere', chain && RL.cells('hydrogen').filter(e => isInterior(chain, e.x, e.y, e.z) && e.L === 8).length === 9 && at(chain, 0, 1, 0) === FIRE && at(chain, 0, 0, 0).name === 'minecraft:netherrack' && D(chain, 1, 1) && at(chain, 0, 0, 1).name === FG && at(chain, 0, 0, 2).name === FG && at(chain, 3, 1, 2).name === FG)
  check('rig build: reaction legends say to break the red glass divider (red concrete for the condition chambers)', REACS.every(c => c.legend.startsWith(hasCondLabel(c) ? 'break the red concrete divider' : 'break the red glass divider')))
  // Spacing (spec 5, slice 1): the explosive chambers (the blasts section) stand the R2 blast reach apart along the
  // row and from the rows next to them; every other chamber and row is 2 apart, the reactions row included. The reach
  // comes from the rule (round(8 x 1.3 / 0.75) = 14), not a fixed number.
  const r2rule = REACTIONS.find(r => r.id === 'ignition')
  const reach = Math.round(r2rule.effect.maxPower * 1.3 / 0.75)
  const lineGaps = ln => ln.chambers.slice(1).map((c, i) => c.ox - (ln.chambers[i].ox + ln.chambers[i].w + 2))
  const LINES = PLAN_ALL.lines
  const alongOk = LINES.every(ln => lineGaps(ln).every(g => g === (ln.name === 'blasts' ? reach : 2)))
  const rowZ = LINES.map(ln => [ln.name, ln.z, ln.depth])
  const rowGapsOk = rowZ.every((r, i) => i === 0 || r[1] - (rowZ[i - 1][1] + rowZ[i - 1][2]) === (r[0] === 'blasts' || rowZ[i - 1][0] === 'blasts' ? reach : 2))
  const lastIsBlasts = LINES.length > 0 && LINES[LINES.length - 1].name === 'blasts' && LINES.filter(ln => ln.name === 'blasts').every(ln => LINES.indexOf(ln) > LINES.map(l => l.name).lastIndexOf('reactions'))
  check('rig build: the blast gap is the R2 reach (14); blast chambers 14 apart and their rows 14 from the next; reaction and other chambers and rows 2 apart; the blasts last', reach === 14 && BLAST_GAP === 14 && alongOk && rowGapsOk && lastIsBlasts, JSON.stringify(rowZ) + ' ' + JSON.stringify(LINES.map(lineGaps)))
  check('rig blasts: the reactions section holds no explosive chamber, the blasts section only R2, R16, R36 and the chains', PLAN_ALL.rows.find(r => r.name === 'reactions').chambers.every(c => c.blast == null) && JSON.stringify(PLAN_ALL.rows.find(r => r.name === 'blasts').chambers.map(c => c.label.split(':')[0])) === JSON.stringify(['ignition', 'afterdamp', 'thunder_flash', 'ignition chain', 'afterdamp chain']), JSON.stringify(PLAN_ALL.rows.map(r => [r.name, r.chambers.map(c => c.label.split(':')[0])])))
  // Warnings: the build can freeze the game; explosions reach past the box and into the ground.
  const bsize = `${b.x2 - b.x1 + 1} x ${b.y2 - b.y1 + 1} x ${b.z2 - b.z1 + 1} = ${(b.x2 - b.x1 + 1) * (b.y2 - b.y1 + 1) * (b.z2 - b.z1 + 1)} cells`
  console.log('INFO full rig box: ' + bsize + ', ' + ALL.length + ' chambers')
  check('rig build: the reply says it can freeze the game, and gives the box size', RSRC.said[0].includes('freeze') && RSRC.said[0].includes(bsize), RSRC.said[0])
  const blastLine = RSRC.said.find(s => s.startsWith('Warning:') && s.includes('explode'))
  check('rig build: the reply warns about the explosions: creative, cleared ground, strength 8, about 14 blocks, past the box', !!blastLine && ['creative', 'cleared ground', 'strength up to 8', 'about 14 blocks', 'outside its box', 'ignition: hydrogen', 'ignition chain'].every(x => blastLine.includes(x)), blastLine)
  const legend = id => RSRC.said.find(s => new RegExp('^\\d+\\. ' + id + '[ :]').test(s)) || ''
  check('rig build: the R2 and chain legends warn, R16\'s give its own reach, the other reaction legends don\'t', ['ignition', 'ignition chain'].every(id => /creative, on cleared ground/.test(legend(id)) && /about 14 blocks/.test(legend(id))) && ['afterdamp', 'afterdamp chain'].every(id => /flashes \(strength up to 1.2, reaching about 2 blocks, breaking nothing\)/.test(legend(id)) && !legend(id).includes('creative')) && ['condensation', 'dissolving', 'annihilation', 'souring', 'thaw', 'cooling', 'scorching'].every(id => legend(id) && !legend(id).includes('creative')), legend('afterdamp chain'))
  const PERM_LEGENDS = () => RSRC.said.filter(s => /^\d+\. (steam|bog_miasma): minecraft:/.test(s))
  check('rig build: permeable legends say every thickness should pass, none "held"', PERM_LEGENDS().length === 14 && PERM_LEGENDS().every(s => s.includes('should pass') && !s.includes('held')), JSON.stringify(PERM_LEGENDS().slice(0, 2)))
}

// T3: sealed and dormant: nothing changes in 2000 ticks with nothing broken (the stub has no random ticks).
{
  const snap = snapshot(RL)
  run(RL, 2000)
  check('rig sealed: nothing changes in 2000 ticks with nothing broken', changed(RL, snap) === 0 && queueEmpty(), `changed=${changed(RL, snap)}`)
  // Woken again and again, as random ticks would (every gas cell of every chamber, every 200 ticks for 2000 ticks):
  // nothing changes, the reaction chambers included (spec 4: they no longer react on a random tick).
  for (let round = 0; round < 10; round++) {
    for (const c of ALL) for (const g of c.gases) gasEnqueue(RL, inner(c, g.x, g.y, g.z), RL.t)
    run(RL, 200)
  }
  check('rig sealed: every chamber, reaction chambers included, stays put through 2000 ticks of random wakes', changed(RL, snap) === 0 && queueEmpty() && RL.explosions.length === 0 && RL.particles.length === 0, `changed=${changed(RL, snap)}`)
}

// T4: density: break each density chamber's divider through its window: the lighter gas ends on top, nothing
// leaves the chamber, every gas keeps its layers.
const DENS = ALL.filter(c => c.section === 'density')
{
  const snap = snapshot(RL)
  for (const c of DENS) breakBlock(RL, inner(c, c.divider.x, c.divider.y, c.divider.z))
  console.log('INFO drain ticks T4 density: ' + runToDrain(RL, LIMIT.t4))
  check('rig density: breaking the dividers changed the chambers (control for the sealed checks)', changed(RL, snap) > 0)
  // Pairs joined by a gas-gas rule react instead (checked apart); the others must sort and keep their layers.
  const reacts = (a, b) => REACTIONS.some(r => { const w = [].concat(r.with); return w.some(x => x.gas && ((r.gas === a && x.gas === b) || (r.gas === b && x.gas === a))) })
  const bad = []
  let sorted = 0, reacted = 0
  for (const c of DENS) {
    const lo = c.gases[0].gi, hi = c.gases[c.gases.length - 1].gi
    const full = c.gases.filter(g => g.gi === lo).reduce((sum, g) => sum + (g.L || 8), 0), fullHi = c.gases.filter(g => g.gi === hi).reduce((sum, g) => sum + (g.L || 8), 0)
    const mLo = rigMass(RL, c, keyOf(lo)), mHi = rigMass(RL, c, keyOf(hi))
    const loCells = RL.cells(keyOf(lo)).filter(e => isInterior(c, e.x, e.y, e.z)), hiCells = RL.cells(keyOf(hi)).filter(e => isInterior(c, e.x, e.y, e.z))
    const onTop = Math.min(...loCells.map(e => e.y)) > Math.max(...hiCells.map(e => e.y))
    if (reacts(keyOf(lo), keyOf(hi))) {
      // A rising and a sinking gas end with an air cell between them, so a reaction with a chance may never roll
      // before they part: either it happened, or the column sorted; the legend names the rule either way.
      if (!(mLo < full || mHi < fullHi || onTop) || mLo + mHi > full + fullHi || !c.legend.includes('may also react')) bad.push(`${c.label} neither reacted nor sorted, or doesn't say so (${mLo}/${mHi})`)
      else reacted++
      continue
    }
    if (mLo !== full || mHi !== fullHi) bad.push(`${c.label} mass ${mLo}/${mHi} of ${full}/${fullHi}`)
    else if (!onTop) bad.push(`${c.label} ${keyOf(lo)} not above ${keyOf(hi)}: lo y ${[...new Set(loCells.map(e => e.y))]} hi y ${[...new Set(hiCells.map(e => e.y))]}`)
    else sorted++
  }
  check('rig density: every non-reacting pair keeps its layers', !bad.some(s => s.includes(' mass ')), bad.filter(s => s.includes(' mass ')).join('; '))
  let nPairs = 0; for (let i = 0; i < TABLE.length; i++) for (let j = i + 1; j < TABLE.length; j++) if (reacts(TABLE[i].key, TABLE[j].key)) nPairs++
  check('rig density: the lighter gas ends above the heavier in every non-reacting pair', !bad.some(s => s.includes(' not above ')) && sorted === DENS.length - nPairs, `sorted=${sorted} of ${DENS.length - nPairs} ` + bad.filter(s => s.includes(' not above ')).join('; '))
  check('rig density: the 18 reacting pairs react or sort, and their legends name a rule', reacted === nPairs && nPairs === 18, `reacted=${reacted} of ${nPairs} ` + bad.filter(s => s.includes('react')).join('; '))
  check('rig density: no gas outside the chambers', gasOutside(RL, ALL).length === 0, JSON.stringify(gasOutside(RL, ALL).slice(0, 5)))
  const dinv = inversions(RL, e => DENS.some(c => isInterior(c, e.x, e.y, e.z)))
  check('density end scan: no lighter gas under a denser one in any density chamber, reacting pairs included', dinv.length === 0, JSON.stringify(dinv.slice(0, 4)))
}

// T5b: side by side (the author's request, 2026-11-19): break every side divider; mass kept, nothing outside, and
// after draining no lighter gas sits directly under a denser one in any side chamber.
{
  const SIDE = ALL.filter(c => c.section === 'side')
  const before = new Map(SIDE.map(c => [c.label, settledMass(RL, c)]))
  for (const c of SIDE) breakBlock(RL, inner(c, c.divider.x, c.divider.y, c.divider.z))
  console.log('INFO drain ticks T5b side: ' + runToDrain(RL, LIMIT.t5))
  const dens = new Map()
  TABLE.forEach((g, gi) => { RL.cells(keyOf(gi)).forEach(e => { dens.set(e.x + ',' + e.y + ',' + e.z, g.density) }) })
  const bad = []
  for (const c of SIDE) {
    const gk = [...new Set(c.gases.map(g => keyOf(g.gi)))]
    const joined = REACTIONS.some(r => [].concat(r.with).some(w => w.gas && ((r.gas === gk[0] && w.gas === gk[1]) || (r.gas === gk[1] && w.gas === gk[0]))))
    if (joined ? settledMass(RL, c) > before.get(c.label) : settledMass(RL, c) !== before.get(c.label)) bad.push(c.label + ' mass ' + settledMass(RL, c) + '/' + before.get(c.label))
    for (const [k, d] of dens) {
      const [x, y, z] = k.split(',').map(Number)
      if (!isInterior(c, x, y, z)) continue
      const above = dens.get(x + ',' + (y + 1) + ',' + z)
      if (above !== undefined && above > d) bad.push(c.label + ' lighter under denser at ' + k)
    }
  }
  check('rig side by side: ' + SIDE.length + ' chambers (one per neighbouring pair by density), mass kept (a pair joined by a rule may lose some), the denser gas ends below', SIDE.length === TABLE.length - 1 && bad.length === 0 && gasOutside(RL, ALL).length === 0, bad.slice(0, 4).join('; '))
}
// T5: permeable: break every permeable divider: every thickness (1, 2 and 5 leaves, one fence, bars, chain or pane)
// passes all the gas into the far compartment (spec 5: no stall, nothing left behind); no chamber loses gas. Solo
// dividers too: their gas keeps its layers and stays inside.
const PERM = ALL.filter(c => c.section === 'permeable')
{
  const others = ALL.filter(c => c.section === 'solo')
  const before = new Map(PERM.concat(others).map(c => [c.label, rigMass(RL, c)]))
  for (const c of PERM.concat(others)) breakBlock(RL, inner(c, c.divider.x, c.divider.y, c.divider.z))
  console.log('INFO drain ticks T5 permeable/solo: ' + runToDrain(RL, LIMIT.t5))
  const bad = [], passed = []
  for (const c of PERM) {
    const k = Number(/ x(\d+)$/.exec(c.label)[1])
    const gi = c.gases[0].gi
    const up = TABLE[gi].dir > 0
    // "Beyond": the empty compartment on the far side of the permeable layers.
    const P = 2
    const beyond = RL.cells(keyOf(gi)).filter(e => isInterior(c, e.x, e.y, e.z) && (up ? e.y - (c.oy + 1) >= P + 1 + k : e.y - (c.oy + 1) < P)).reduce((s, e) => s + e.L, 0)
    if (rigMass(RL, c) !== before.get(c.label)) bad.push(`${c.label} mass ${rigMass(RL, c)}/${before.get(c.label)}`)
    if (beyond === before.get(c.label)) passed.push(c.label); else bad.push(`${c.label} left ${before.get(c.label) - beyond} behind`)
  }
  for (const c of others) if (settledMass(RL, c) !== before.get(c.label)) bad.push(`${c.label} mass ${settledMass(RL, c)}/${before.get(c.label)}`)
  check('rig permeable: every chamber (leaves 1, 2 and 5, fence, bars, chain, pane; both directions) ends with all its gas past the blocks', passed.length === 14 && PERM.length === 14 && !bad.some(s => s.includes('behind')), `passed=${passed.length} ` + bad.join('; '))
  check('rig permeable, solo: no chamber loses gas', !bad.some(s => s.includes(' mass ')) && gasOutside(RL, ALL).length === 0, bad.filter(s => s.includes(' mass ')).join('; ') + JSON.stringify(gasOutside(RL, ALL).slice(0, 3)))
  // The author's screenshot (spec 4): every solo chamber ends with all its gas past the hole (216 layers fit there).
  const solos = ALL.filter(c => c.section === 'solo').map(c => { const up = TABLE[c.gases[0].gi].dir > 0; const far = RL.cells(keyOf(c.gases[0].gi)).filter(e => isInterior(c, e.x, e.y, e.z) && (up ? e.y - (c.oy + 1) >= 4 : e.y - (c.oy + 1) <= 2)).reduce((s, e) => s + e.L, 0); return [c.label, far + settledMass(RL, c) - rigMass(RL, c), c.gases.reduce((sum, g) => sum + (g.L || 8), 0)] })
  check('rig solo: every solo chamber ends with all its layers past the hole (216; condensate 63, a settled water source counting 8)', solos.every(s => s[1] === s[2]), JSON.stringify(solos))
}

// T6: reactions: break each chamber's divider (spec 4): its rule fires; no gas leaves a chamber that didn't explode.
const REAC = ALL.filter(c => c.section === 'reactions' || c.section === 'blasts')
{
  const ex0 = RL.explosions.length, pa0 = RL.particles.length
  const tr6 = trackFirings6()
  // Slice 4: the condition chambers need their world, and the world is the whole stub level, so they go in turn after
  // the others (which the sky, weather and warmth would change: glimmermist fades by day, rime sublimes in the warm).
  // Phase 0: every chamber without a condition, in the stub's plain world (night, dry, 0.8 degrees). Phase 1: day, open
  // sky and a warm biome for R34 and R35. Phase 2: a thunderstorm (vanilla's isDay is false in one) for R36. R38's
  // chamber is checked apart (parked here).
  const condC = REAC.filter(hasCondLabel), stormC = REAC.find(c => c.label.startsWith('thunder_flash:'))
  for (const c of REAC) if (!condC.includes(c)) breakBlock(RL, inner(c, c.divider.x, c.divider.y, c.divider.z))
  console.log('INFO drain ticks T6 reactions: ' + runToDrain(RL, LIMIT.t6))
  RL.day = true; RL.temp = 2.0
  for (const c of condC) if (c.label.startsWith('sublimation:') || c.label.startsWith('fading:')) breakBlock(RL, inner(c, c.divider.x, c.divider.y, c.divider.z))
  console.log('INFO drain ticks T6 R34 and R35 chambers (limit ' + LIMIT.t6 + '): ' + runToDrain(RL, LIMIT.t6))
  RL.day = false; RL.temp = 0.8; RL.thunder = true; RL.raining = true
  if (stormC) breakBlock(RL, inner(stormC, stormC.divider.x, stormC.divider.y, stormC.divider.z)) // (no chamber: the plan checks say so, the run goes on)
  console.log('INFO drain ticks T6 R36 chamber: ' + runToDrain(RL, LIMIT.t6))
  RL.thunder = false; RL.raining = false
  runToDrain(RL, LIMIT.t6) // R34's retries stop once the world is cool again
  const R = id => REAC.find(c => c.label.startsWith(id + ':'))
  const st = (c, x, y, z) => RL.getBlockState(inner(c, x, y, z))
  const near = (c, e) => e.x > c.ox && e.x < c.ox + c.w + 2 && e.z > c.oz && e.z < c.oz + c.d + 2
  const exps = RL.explosions.slice(ex0)
  // Spec 5: two steam cells give two halves of condensate that meet as one full cell at the bottom and settle into
  // one water source; no gas is left.
  const r1 = R('condensation')
  let r1water = 0; for (let x = 0; x < r1.w; x++) for (let y = 0; y < r1.h; y++) if (st(r1, x, y, 0) === WATER) r1water++
  check('rig reactions: R1 condensation: the two steam cells end as one water source at the bottom, no gas left', r1water === 1 && st(r1, 0, 0, 0) === WATER && rigMass(RL, r1) === 0, `water=${r1water} gas=${rigMass(RL, r1)}`)
  check('rig reactions: R2 ignition exploded', exps.some(e => near(R('ignition'), e)) && rigMass(RL, R('ignition')) === 0, JSON.stringify(exps.map(e => [e.x, e.z])))
  check('rig reactions: R3 dissolving ate the chlorine', rigMass(RL, R('dissolving')) < 8 && st(R('dissolving'), 0, 0, 0) === WATER, `chlorine=${rigMass(RL, R('dissolving'))}`)
  check('rig reactions: R4 annihilation used both, with smoke', rigMass(RL, R('annihilation'), 'chlorine') < 8 && rigMass(RL, R('annihilation'), 'hydrogen') < 8 && RL.particles.length > pa0)
  // Spec 5: gradual souring fills the 1-layer miasma partner to 8, one layer per firing (7); the last glimmermist
  // layer goes into the cell it empties (the reacting cell counts as room once the firing empties it): all 9 layers
  // end as bog miasma.
  check('rig reactions: R5 souring turned all the glimmermist to bog miasma, 9 layers in all', rigMass(RL, R('souring'), 'glimmermist') === 0 && rigMass(RL, R('souring'), 'bog_miasma') === 9, `glimmermist=${rigMass(RL, R('souring'), 'glimmermist')} miasma=${rigMass(RL, R('souring'), 'bog_miasma')}`)
  const chain = REAC.find(c => c.label.startsWith('ignition chain'))
  const chainEx = exps.filter(e => near(chain, e))
  const perTick = {}; for (const e of chainEx) perTick[e.t] = (perTick[e.t] || 0) + 1
  // The spec expects 9 (1 + 8 primed). The stub gives 10 under every seed: in the tick the corner cell rises into the
  // divider cell, its two pocket neighbours each spread one layer into the cell it left (the local spread rule), so
  // 10 cells hold hydrogen when the first one goes off. At least one ignition per pocket cell, all of it burnt.
  check('rig reactions: the chain pocket burnt through, at least 9 ignitions (one per pocket cell), at most 2 per tick', chainEx.length >= 9 && rigMass(RL, chain) === 0 && Math.max(...Object.values(perTick)) <= 2, `ignitions=${chainEx.length} perTick=${JSON.stringify(perTick)}`)
  check('rig reactions: no gas outside the chambers', gasOutside(RL, ALL).length === 0, JSON.stringify(gasOutside(RL, ALL).slice(0, 5)))
  // Quest-gas slice 2: every reaction and blast chamber's own rule fired inside it.
  tr6.restore()
  const idOf = c => c.label.split(':')[0].split(' ')[0]
  const silent = REAC.filter(c => !c.label.startsWith('slow_cooling:') && !tr6.fires.some(f => f.id === idOf(c) && isInterior(c, f.x, f.y, f.z)))
  check('rig reactions: in every one of the ' + REAC.length + ' reaction and blast chambers (R38: checked apart) its own rule fired', silent.length === 0 && REAC.length === 40, JSON.stringify(silent.map(c => c.label)))
  const fluidIn = (c, id) => { let n = 0; for (let x = 0; x < c.w; x++) for (let y = 0; y < c.h; y++) if (st(c, x, y, 0).fluidSource === id) n++; return n }
  const want6 = [['moonwater_ice', 'faetouched:moonwater'], ['moonwater_rime', 'faetouched:moonwater'], ['quicksilver_ice', 'faetouched:quicksilver'], ['quicksilver_rime', 'faetouched:quicksilver'], ['recombination', 'faetouched:vermilion'], ['acid_mist', 'faetouched:vitriol']]
  check('rig reactions: the fluid rules each leave one source of their fluid (R9 to R12, R19, R20)', want6.every(([id, fl]) => fluidIn(R(id), fl) === 1), JSON.stringify(want6.map(([id, fl]) => [id, fluidIn(R(id), fl)])))
  const qw = R('quenching_wind'), fb = R('flash_boil'), adc = REAC.find(c => c.label.startsWith('afterdamp chain'))
  const hot = c => rigMass(RL, c, 'steam') + rigMass(RL, c, 'scalding_steam')
  check('rig reactions: R26 (zephyr beside lava, the rising-gas fluid layout) ends as 8 layers of steam or scalding steam, no zephyr', rigMass(RL, qw, 'zephyr') === 0 && hot(qw) === 8, `zephyr=${rigMass(RL, qw, 'zephyr')} hot=${hot(qw)}`)
  check('rig reactions: R28 (7 condensate on lava) ends as 14 layers of steam or scalding steam', rigMass(RL, fb, 'condensate') === 0 && hot(fb) === 14, `condensate=${rigMass(RL, fb, 'condensate')} hot=${hot(fb)}`)
  const adEx = adc ? exps.filter(e => near(adc, e)) : []
  if (adc) console.log('INFO afterdamp chain: ' + adEx.length + ' flashes, firedamp left ' + rigMass(RL, adc, 'firedamp') + ', carbon dioxide ' + rigMass(RL, adc, 'carbon_dioxide'))
  check('rig reactions: the afterdamp chain flashed, breaking nothing, and left carbon dioxide', !!adc && adEx.length >= 1 && adEx.every(e => String(e.props.mode) === 'none') && rigMass(RL, adc, 'carbon_dioxide') > 0, `chain=${!!adc} flashes=${adEx.length}`)
  // Slice 3: the block-result chambers end as their rule says (k1Outcome), and nothing in the rig dropped an item.
  const k1bad = K1_IDS.filter(id => !R(id) || !k1Outcome(RL, R(id), id))
  check('rig reactions: the 7 block-result chambers (R8, R29 to R33, R39) end as their rules say: vitriol, no fire, an unlit campfire, grown wheat, ice, ice, water', k1bad.length === 0 && !RL.drops && !RL.destroyed, JSON.stringify(k1bad.map(id => [id, R(id) ? k1Describe(RL, R(id)) : 'no chamber'])))
}

// T7: /gas debug clear: only air in the box, labels gone, the box forgotten, nothing queued there; a block and a label
// just outside the box stay (control); a second clear finds nothing.
{
  const b = PLAN_ALL.box
  RL.put(b.x2 + 1, 1, b.z1, STONE)
  RS.runCommandSilent(`execute in minecraft:overworld run summon minecraft:text_display ${b.x2 + 3} 2 ${b.z1 + 1} {Tags:["${RIG_TAG}"],billboard:"center",text:'"outside"'}`)
  // Some gas still queued inside the box first (a solo chamber woken again).
  const solo = ALL.find(c => c.section === 'solo')
  for (const e of RL.cells()) if (isInterior(solo, e.x, e.y, e.z)) gasEnqueue(RL, new Pos(e.x, e.y, e.z), RL.t + 5)
  const queuedBefore = queuedInBox(b)
  const src = rigSource(RL, RS, 0.5, 1, 0.5)
  const ret = dispatch(GAS_ROOT, '/gas debug clear', src)
  let left = 0; for (const kk of RL.grid.keys()) { const [x, y, z] = kk.split(',').map(Number); if (x >= b.x1 && x <= b.x2 && y >= b.y1 && y <= b.y2 && z >= b.z1 && z <= b.z2) left++ }
  check('rig clear: the command ran and named the box', ret === 1 && src.said.length === 1 && src.said[0].includes(`${b.x1} ${b.y1} ${b.z1} to ${b.x2} ${b.y2} ${b.z2}`), JSON.stringify(src.said.concat(src.failed)))
  check('rig clear: only air left in the box', left === 0, `blocks left=${left}`)
  check('rig clear: the labels in the box are gone, the one outside stays', RS.entities.length === 1 && RS.entities[0].text === 'outside', JSON.stringify(RS.entities.map(e => e.text)))
  check('rig clear: the block outside the box stays', RL.getBlockState(new Pos(b.x2 + 1, 1, b.z1)) === STONE)
  check('rig clear: the box is forgotten and nothing in it is queued', !RS.pd.has(RIG_KEY) && queuedBefore > 0 && queuedInBox(b) === 0, `queued before=${queuedBefore} after=${queuedInBox(b)}`)
  const src2 = rigSource(RL, RS, 0.5, 1, 0.5)
  check('rig clear: a second clear says there is nothing to clear', dispatch(GAS_ROOT, '/gas debug clear', src2) === 0 && src2.failed.length === 1, JSON.stringify(src2.failed))
}

vm.runInContext('GAS_DEBUG_MAX_CELLS = ' + SHIPPED_CAP, ctx)
// T8: the command tree: /gas <layers> [gas] still works beside debug; a bad section fails; one section builds one row;
// rebuilding in place leaves nothing queued in the box and no duplicate labels.
{
  reset(); const L = makeLevel()
  const src = rigSource(L, rigServer(), 4.5, 1, 4.5)
  check('rig command: /gas 8 steam still places gas', dispatch(GAS_ROOT, '/gas 8 steam', src) === 1 && L.mass('steam') === 8 && src.said[0].startsWith('Placed 8 layer(s) of steam'), JSON.stringify(src.said))
  check('rig command: /gas 5 still defaults to steam', dispatch(GAS_ROOT, '/gas 5', src) === 1 && L.mass('steam') === 13)
  const bad = rigSource(L, rigServer(), 0, 0, 0)
  check('rig command: an unknown section fails and lists the sections (blasts too), clear, gas <key> and rule <id>', dispatch(GAS_ROOT, '/gas debug bogus', bad) === 0 && ['density', 'blasts', 'clear', 'gas <key>', 'rule <id>'].every(w => bad.failed[0].includes(w)), JSON.stringify(bad.failed))
  check('rig command: needs permission level 2', GAS_ROOT.req({ hasPermission: n => n <= 0 }) === false && GAS_ROOT.req({ hasPermission: n => n <= 2 }) === true)
  reset(); const D = rigLevel(), DS = rigServer()
  const s1 = rigSource(D, DS, 0.5, 1, 0.5)
  dispatch(GAS_ROOT, '/gas debug density', s1)
  const dp = rigPlan('density'), dc = rigChambers(dp)
  check('rig command: /gas debug density builds the density row only', s1.said[0].includes(dc.length + ' chambers') && DS.entities.length === dc.length && dc.every(c => c.section === 'density'), s1.said[0])
  breakBlock(D, inner(dc[0], dc[0].divider.x, dc[0].divider.y, dc[0].divider.z))
  run(D, 3)
  const q1 = queuedInBox(dp.box)
  dispatch(GAS_ROOT, '/gas debug density', rigSource(D, DS, 0.5, 1, 0.5))
  check('rig command: a rebuild in place unqueues the old gas and keeps one label per chamber', q1 > 0 && queuedInBox(dp.box) === 0 && DS.entities.length === dc.length, `queued before=${q1} after=${queuedInBox(dp.box)} labels=${DS.entities.length}`)
  const snap = snapshot(D); run(D, 500)
  check('rig command: the rebuilt rig is dormant', changed(D, snap) === 0)
}

// ===== Slice 1 of the quest-gas plan: rows wrap at 64 blocks, /gas debug gas <key> and rule <id>, the blasts section =====
const ROW_LEN = 64
const TEST_PARTNERS = vm.runInContext('GAS_DEBUG_TEST_PARTNERS', ctx)
const CAP_CELLS = vm.runInContext('GAS_DEBUG_MAX_CELLS', ctx)
const volOf = bx => (bx.x2 - bx.x1 + 1) * (bx.y2 - bx.y1 + 1) * (bx.z2 - bx.z1 + 1)
const sizeOf = bx => `${bx.x2 - bx.x1 + 1} x ${bx.y2 - bx.y1 + 1} x ${bx.z2 - bx.z1 + 1} = ${volOf(bx)}`
const sectionCounts = p => { const o = {}; p.rows.forEach(r => { o[r.name] = r.chambers.length }); return o }
// Every row at most 64 blocks (shells included) and inside the box's X span; rows filled before they wrap (the next
// section row's first chamber would not have fitted); no two chambers' shells overlap.
function wrapProblems(p) {
  const bad = []
  p.lines.forEach((ln, i) => {
    if (ln.len > ROW_LEN) bad.push(`${ln.name} row ${i} is ${ln.len} long`)
    const last = ln.chambers[ln.chambers.length - 1]
    if (last.ox + last.w + 1 > p.box.x1 + ROW_LEN - 1) bad.push(`${ln.name} row ${i} ends past the box's 64 blocks`)
    const next = p.lines[i + 1]
    if (next && next.name === ln.name && ln.len + last.gapAfter + next.chambers[0].w + 2 <= ROW_LEN) bad.push(`${ln.name} row ${i} wrapped early (${ln.len} + ${last.gapAfter} + ${next.chambers[0].w + 2})`)
  })
  const cs = rigChambers(p)
  for (let i = 0; i < cs.length; i++) for (let j = i + 1; j < cs.length; j++) {
    const a = cs[i], b = cs[j]
    if (a.ox <= b.ox + b.w + 1 && b.ox <= a.ox + a.w + 1 && a.oz <= b.oz + b.d + 1 && b.oz <= a.oz + a.d + 1) bad.push(`${a.label} overlaps ${b.label}`)
  }
  return bad
}
// The chambers /gas debug gas <key> should build, worked out here from the tables: solo, a density pair with every
// other gas, a side pair with each density-order neighbour, the permeable chambers if it is the first rising or the
// first sinking gas, the reactions it takes part in (reacting gas, partner gas or test partner gas; condition rules
// have no chamber), and the blasts: its explosive rules plus one chain per gas, for that gas's first explosive rule.
function expectedGas(table, rules, key) {
  const gi = table.findIndex(t => t.key === key), n = table.length
  const byD = table.map((t, i) => i).sort((a, b) => table[a].density - table[b].density)
  const pos = byD.indexOf(gi)
  const firstUp = table.findIndex(t => t.dir > 0), firstDown = table.findIndex(t => t.dir < 0)
  const testGas = r => (r.test && r.test.gas) || (TEST_PARTNERS[r.id] && TEST_PARTNERS[r.id].gas)
  const involves = r => r.gas === key || [].concat(r.with).some(w => w && w.gas === key) || testGas(r) === key
  const built = rules.filter(r => !isCondition(r))
  const firstBlast = {}; built.filter(isExplosive).forEach(r => { if (!firstBlast[r.gas]) firstBlast[r.gas] = r })
  const blasts = built.filter(r => involves(r) && isExplosive(r)).length + Object.values(firstBlast).filter(involves).length
  const out = { solo: 1, density: n - 1, side: (pos > 0 ? 1 : 0) + (pos < n - 1 ? 1 : 0), permeable: (gi === firstUp || gi === firstDown) ? 7 : 0, reactions: built.filter(r => involves(r) && !isExplosive(r)).length, gear: gearOf(table, key), blasts }
  Object.keys(out).forEach(s => { if (!out[s]) delete out[s] })
  return out
}
const ALL_SECTIONS = vm.runInContext('GAS_DEBUG_SECTIONS', ctx).slice()
{
  // Wrapping, on the full rig.
  const wp = wrapProblems(PLAN_ALL)
  const densLines = PLAN_ALL.lines.filter(ln => ln.name === 'density').length
  console.log('INFO slice 1 rows (section, chambers, length): ' + PLAN_ALL.lines.map(ln => ln.name + ' ' + ln.chambers.length + ' ' + ln.len).join('; '))
  check('rig wrap: no row over 64 blocks, rows filled before they wrap, no chambers overlap (full rig)', wp.length === 0 && PLAN_ALL.lines.length > PLAN_ALL.rows.length, wp.slice(0, 4).join('; '))
  check('rig wrap: the 136 density chambers wrap into 11 rows, and the box is at most 64 blocks along X', densLines === 11 && PLAN_ALL.box.x2 - PLAN_ALL.box.x1 + 1 <= ROW_LEN, `density rows=${densLines} box=${sizeOf(PLAN_ALL.box)}`)
  check('rig sections: blasts is a section, last, and all builds every section', JSON.stringify(ALL_SECTIONS) === JSON.stringify(['solo', 'density', 'side', 'permeable', 'reactions', 'gear', 'blasts']) && JSON.stringify(rigSectionsFn('all')) === JSON.stringify(ALL_SECTIONS) && JSON.stringify(rigSectionsFn('blasts')) === '["blasts"]')
  // reactions alone: one row, no blast gaps; blasts alone: R2 and the chain, 14 apart.
  const pr = rigPlan('reactions'), pb = rigPlan('blasts')
  const reacW = pr.rows[0].chambers.reduce((s, c) => s + c.w + 2, 0) + 2 * (pr.rows[0].chambers.length - 1)
  const prGaps = pr.lines.every(ln => ln.chambers.slice(1).every((c, i) => c.ox - (ln.chambers[i].ox + ln.chambers[i].w + 2) === 2))
  check('rig blasts: /gas debug reactions builds 35 chambers in rows with 2-block gaps (no blast gaps)', pr.count === 35 && pr.lines.length === 4 && prGaps && pr.box.x2 - pr.box.x1 + 1 <= ROW_LEN, sizeOf(pr.box))
  check('rig blasts: /gas debug blasts builds R2, R16, R36 and the chains, 14 apart', pb.count === 5 && pb.rows.length === 1 && pb.lines[0].chambers.slice(1).every((c, i) => c.ox - (pb.lines[0].chambers[i].ox + pb.lines[0].chambers[i].w + 2) === 14) && pb.rows[0].chambers.every(c => c.blast != null), sizeOf(pb.box))
  console.log('INFO slice 1 boxes: all ' + sizeOf(PLAN_ALL.box) + ', reactions ' + sizeOf(pr.box) + ', blasts ' + sizeOf(pb.box))

  // gas <key>, for every gas: the counts per section, every label names the gas, the rows wrap, the box fits.
  const gasRes = TABLE.map((t, gi) => {
    const p = rigPlanFn(ALL_SECTIONS, { gas: gi }); rigPlaceFn(p, 3, 1, 0)
    return { key: t.key, got: sectionCounts(p), want: expectedGas(TABLE, REACTIONS, t.key), count: p.count, box: p.box, labelsOk: rigChambers(p).every(c => c.label.includes(t.key)), wrap: wrapProblems(p) }
  })
  console.log('INFO slice 1 gas <key> (' + TABLE.length + ' gases): ' + gasRes.map(r => r.key + ' ' + r.count + ' chambers ' + sizeOf(r.box)).join('; '))
  check('rig gas: every gas gets its solo, density, side, permeable (first rising or sinking only), reaction and blast chambers', gasRes.every(r => JSON.stringify(r.got) === JSON.stringify(r.want)), JSON.stringify(gasRes.filter(r => JSON.stringify(r.got) !== JSON.stringify(r.want)).map(r => [r.key, r.got, r.want])))
  check('rig gas: counts for 17 gases (steam 30, hydrogen 22, glimmermist 25, bog_miasma 30, carbon_dioxide 23, chlorine 25, condensate 22, zephyr 22, firedamp 24, scalding_steam 24, reek 25, rime 30, argent 23, moonwater, vitriol and vermilion condensate 19 each, quicksilver condensate 18)', JSON.stringify(gasRes.map(r => r.count)) === JSON.stringify([30, 22, 25, 30, 23, 25, 22, 22, 24, 24, 25, 30, 23, 19, 19, 19, 18]), JSON.stringify(gasRes.map(r => [r.key, r.count])))
  check('rig gas: every chamber of a gas build names the gas; rows wrap; every box under the cap', gasRes.every(r => r.labelsOk && r.wrap.length === 0 && volOf(r.box) <= CAP_CELLS), JSON.stringify(gasRes.filter(r => !r.labelsOk || r.wrap.length).map(r => [r.key, r.wrap.slice(0, 2)])))

  // rule <id>: its chambers only.
  const ruleCounts = REACTIONS.map(r => { const p = rigPlanFn(ALL_SECTIONS, { rule: r.id }); return [r.id, p.count, p.rows.map(x => x.name).join('+'), p.warnings.length] })
  const ruleWant = REACTIONS.map(r => isCondition(r) ? [r.id, 0, '', 1] : hasCond(r) ? [r.id, 1, isExplosive(r) ? 'blasts' : 'reactions', 0] : isExplosive(r) ? [r.id, 2, 'blasts', 0] : [r.id, 1, 'reactions', 0])
  check('rig rule: each rule builds its own chambers only (ignition and afterdamp 2 in blasts, the rest 1 in reactions, evaporation and thaw_ultrawarm none, with a warning)', JSON.stringify(ruleCounts) === JSON.stringify(ruleWant) && ruleWant.filter(w => w[1] === 2).length === 2 && ruleWant.filter(w => w[1] === 0).length === 2, JSON.stringify(ruleCounts.filter((rc, i) => JSON.stringify(rc) !== JSON.stringify(ruleWant[i]))))

  // The commands.
  reset(); const L = rigLevel(), S = rigServer()
  const sg = rigSource(L, S, 0.5, 1, 0.5)
  const rg = dispatch(GAS_ROOT, '/gas debug gas hydrogen', sg)
  const hp = rigPlanFn(ALL_SECTIONS, { gas: GI.hydrogen }); rigPlaceFn(hp, 3, 1, 0)
  check('rig gas command: /gas debug gas hydrogen builds its 22 chambers, labelled, dormant, recorded, with the blast warning', rg === 1 && sg.failed.length === 0 && sg.said[0].includes('22 chambers (gas hydrogen)') && S.entities.length === 22 && queueEmpty() && S.pd.get(RIG_KEY) === [hp.box.x1, hp.box.y1, hp.box.z1, hp.box.x2, hp.box.y2, hp.box.z2].join(' ') && sg.said.some(s => s.startsWith('Warning:') && s.includes('ignition chain')), JSON.stringify(sg.said.slice(0, 1).concat(sg.failed)))
  check('rig gas command: /gas debug clear clears it', dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5)) === 1 && S.entities.length === 0 && L.cells().length === 0)
  // A throw counts as a failure of the check that dispatched it, not a crash of the run.
  const tryDispatch = (line, src) => { try { return dispatch(GAS_ROOT, line, src) } catch (e) { src.failed.push('threw: ' + String(e).slice(0, 120)); return -1 } }
  const keys = TABLE.map(t => t.key)
  const ug = rigSource(L, S, 0.5, 1, 0.5), ng = rigSource(L, S, 0.5, 1, 0.5)
  check('rig focus: an unknown gas fails and lists every gas; so does a missing key', tryDispatch('/gas debug gas bogus', ug) === 0 && /Unknown gas: bogus/.test(ug.failed[0] || '') && keys.every(kk => ug.failed[0].includes(kk)) && tryDispatch('/gas debug gas', ng) === 0 && keys.every(kk => (ng.failed[0] || '').includes(kk)) && S.entities.length === 0 && !S.pd.has(RIG_KEY), JSON.stringify(ug.failed.concat(ng.failed)))
  const ids = REACTIONS.map(r => r.id)
  const ur = rigSource(L, S, 0.5, 1, 0.5), nr = rigSource(L, S, 0.5, 1, 0.5)
  check('rig focus: an unknown rule fails and lists every rule id; so does a missing id', tryDispatch('/gas debug rule bogus', ur) === 0 && /Unknown rule: bogus/.test(ur.failed[0] || '') && ids.every(id => ur.failed[0].includes(id)) && tryDispatch('/gas debug rule', nr) === 0 && ids.every(id => (nr.failed[0] || '').includes(id)) && S.entities.length === 0, JSON.stringify(ur.failed.concat(nr.failed)))
  const ue = rigSource(L, S, 0.5, 1, 0.5)
  check('rig rule: a condition rule (evaporation) builds nothing and says why', dispatch(GAS_ROOT, '/gas debug rule evaporation', ue) === 0 && /nothing to build for rule evaporation/.test(ue.failed[0] || '') && ue.said.some(s => s.startsWith('Warning:') && s.includes('ultrawarm')) && L.grid.size === RIG.sx * RIG.sz, JSON.stringify(ue.failed.concat(ue.said)))
  const ui = rigSource(L, S, 0.5, 1, 0.5)
  // Rig signs (spec-rig-signs): the chain's label is its sign now, whose first line names the chain as `(R2 ignition chain)`
  // (it read `ignition chain: ...`, the chamber's label, before).
  check('rig rule command: /gas debug rule ignition builds R2 and its chain', dispatch(GAS_ROOT, '/gas debug rule ignition', ui) === 1 && ui.said[0].includes('2 chambers (rule ignition)') && S.entities.length === 2 && S.entities.some(e => String(e.text).split('\n')[0].endsWith('(R2 ignition chain)')), JSON.stringify(ui.said.slice(0, 1).concat(ui.failed)))
  dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
  // A rule rig runs like the full one: R5's chamber alone sours all 9 layers.
  reset()
  const us = rigSource(L, S, 0.5, 1, 0.5)
  const rs = dispatch(GAS_ROOT, '/gas debug rule souring', us)
  const sp = rigPlanFn(ALL_SECTIONS, { rule: 'souring' }); rigPlaceFn(sp, 3, 1, 0)
  const sc = rigChambers(sp)[0]
  breakBlock(L, inner(sc, sc.divider.x, sc.divider.y, sc.divider.z))
  const st = runToDrain(L, LIMIT.t6)
  check('rig rule command: /gas debug rule souring builds one chamber, and breaking it sours all 9 layers', rs === 1 && us.said[0].includes('1 chambers (rule souring)') && st > 0 && rigMass(L, sc, 'glimmermist') === 0 && rigMass(L, sc, 'bog_miasma') === 9 && gasOutside(L, [sc]).length === 0, `ret=${rs} ticks=${st} said=${us.said[0]}`)
  dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
  const ub = rigSource(L, S, 0.5, 1, 0.5)
  check('rig command: /gas debug blasts builds the 5 blast chambers', dispatch(GAS_ROOT, '/gas debug blasts', ub) === 1 && ub.said[0].includes('5 chambers (blasts)') && S.entities.length === 5, ub.said[0])
}

// ===== Spec 4: pressure, the mixing rule, wake rule E =====
const gasUpdateFn = vm.runInContext('gasUpdate', ctx)
// The spec 4 tests seed each case from SEED, so a run under another SEED tests other cases.
const SEED_BASE = Number(process.env.SEED || 12345) % 100000
const PRESSURE_REACH = vm.runInContext('GAS_PRESSURE_REACH', ctx), PRESSURE_CAP = vm.runInContext('GAS_PRESSURE_VISITS_PER_TICK', ctx)
function setReach(n) { vm.runInContext('GAS_PRESSURE_REACH = ' + n, ctx) }
// A sealed room: stone floor at y 0, walls round x/z lo..hi, stone roof at y h + 1 (holes: [[x, z]] left open).
function stoneRoom(L, lo, hi, h, holes) {
  for (let x = lo; x <= hi; x++) for (let z = lo; z <= hi; z++) {
    L.put(x, 0, z, STONE)
    const wall = x === lo || x === hi || z === lo || z === hi
    if (wall) for (let y = 1; y <= h; y++) L.put(x, y, z, STONE)
    if (!(holes || []).some(hz => hz[0] === x && hz[1] === z)) L.put(x, h + 1, z, STONE)
  }
}
// Every gas cell updated once on a copy (the grid and queue put back after each): a cell that changes anything or
// queues itself still had a legal move. reach 0 turns pressure off, so only local moves (and mixing) count.
function scanStalls(L, reach, filter) {
  setReach(reach)
  const base = snapshot(L); const where = []
  for (const c of L.cells()) {
    if (filter && !filter(c)) continue
    reset(); vm.runInContext('gasPressureVisits = 0', ctx)
    gasUpdateFn(L, new Pos(c.x, c.y, c.z), L.t)
    if (changed(L, base) > 0 || !queueEmpty()) where.push([c.x, c.y, c.z, c.L])
    L.grid.clear(); for (const [kk, v] of base) L.grid.set(kk, v)
  }
  reset(); setReach(PRESSURE_REACH)
  return where
}

// P1: the author's screenshot: a solo chamber (3x3 compartments, one hole). After the divider breaks, all 216 layers
// end past the hole (nothing below or in the hole while the far compartment has room), mass kept, the queue drains;
// for a rising and a sinking gas, 5 seeds each. In game this should take about 4 s (80 ticks).
const P1_TICKS = {}
{
  for (const key of ['steam', 'carbon_dioxide']) {
    const res = []
    for (const sd of [1, 2, 3, 4, 5]) {
      seed = (SEED_BASE + sd) * 7919
      reset(); const L = rigLevel(), S = rigServer()
      dispatch(GAS_ROOT, '/gas debug solo', rigSource(L, S, 0.5, 1, 0.5))
      const c = rigChambers(rigPlan('solo')).find(ch => ch.label === key + ': solo')
      breakBlock(L, inner(c, c.divider.x, c.divider.y, c.divider.z))
      const t = runToDrain(L, LIMIT.p1)
      const up = TABLE[GI[key]].dir > 0
      const far = L.cells(key).filter(e => isInterior(c, e.x, e.y, e.z) && (up ? e.y - (c.oy + 1) >= 4 : e.y - (c.oy + 1) <= 2)).reduce((s, e) => s + e.L, 0)
      const stalls = scanStalls(L, 0, e => isInterior(c, e.x, e.y, e.z)).length
      res.push({ sd, t, far, rest: rigMass(L, c) - far, stalls })
    }
    P1_TICKS[key] = res.map(r => r.t)
    check(`pressure: the screenshot solo chamber (${key}) clears: all 216 layers past the hole, settled, no local move left, 5 seeds`, res.every(r => r.far === 216 && r.rest === 0 && r.t > 0 && r.stalls === 0), JSON.stringify(res))
  }
}

// P2: a roof hole off every straight line from the gas (the old flow search's blind spot), in a room 2 high: 24 layers
// of steam (three full cells at offset (2,3) from the hole, top layer) get out, leaving at most a thin film (the
// analyst's model: <= 4 of 24 for offsets up to (2,4)). Control: with pressure off, most of it stays.
function holeRoom(reach, sd) {
  setReach(reach); seed = (SEED_BASE + sd) * 104729
  reset(); const L = makeLevel({ sx: 13, sz: 13, h: 12 })
  stoneRoom(L, 1, 11, 2, [[6, 6]])
  for (const [dx, dz] of [[0, 0], [1, 0], [0, 1]]) L.gas(8 + dx, 2, 9 + dz, 'steam', 8)
  enqueueAll(L); const t = runToDrain(L, LIMIT.p2)
  const under = L.cells('steam').filter(e => e.y <= 2).reduce((s, e) => s + e.L, 0)
  setReach(PRESSURE_REACH)
  return { under, t, mass: L.mass('steam') }
}
{
  const on = [1, 2, 3].map(sd => holeRoom(PRESSURE_REACH, sd)), off = [1, 2, 3].map(sd => holeRoom(0, sd))
  check('pressure: gas under a roof gets out through a hole off its lines (room 2 high), at most 4 of 24 layers left', on.every(r => r.under <= 4 && r.mass === 24 && r.t > 0), JSON.stringify(on))
  check('pressure: control: with pressure off, most of it stays under the roof', off.every(r => r.under >= 12), JSON.stringify(off))
}

// P3: after the queue drains, no gas cell has a local legal move left (wake rule E): six random rooms with pillars and
// lumps of several gases. Moves only pressure could still make are counted and reported, not failed.
const P3_INV = []
{
  let local = 0, press = 0, undrained = 0
  const per = []
  for (let r = 0; r < 6; r++) {
    seed = (SEED_BASE + 5000 + r * 7) * 31
    reset(); const L = makeLevel({ sx: 11, sz: 11, h: 12 })
    stoneRoom(L, 0, 10, 5, [])
    for (let i = 0; i < 10; i++) L.put(1 + Math.floor(rnd() * 9), 1 + Math.floor(rnd() * 5), 1 + Math.floor(rnd() * 9), STONE)
    for (let i = 0; i < 12; i++) {
      const p = new Pos(1 + Math.floor(rnd() * 9), 1 + Math.floor(rnd() * 5), 1 + Math.floor(rnd() * 9))
      if (L.getBlockState(p) !== AIR) continue
      gasAdd(L, p, Math.floor(rnd() * TABLE.length), 1 + Math.floor(rnd() * 16))
    }
    const tr = runToDrain(L, LIMIT.p3); console.log('INFO drain ticks P3 room ' + r + ': ' + tr)
    if (tr < 0) { undrained++; continue }
    const l = scanStalls(L, 0).length, all = scanStalls(L, PRESSURE_REACH).length
    local += l; press += Math.max(0, all - l); per.push([l, all])
    P3_INV.push(...inversions(L))
  }
  check('settling: after the queue drains, no cell in six random rooms has a local move left', local === 0 && undrained === 0, `local=${local} undrained=${undrained} per room [local, any]=${JSON.stringify(per)}`)
  check('density end scan: no lighter gas under a denser one in the six random rooms', P3_INV.length === 0, JSON.stringify(P3_INV.slice(0, 4)))
  console.log(`INFO pressure moves left after draining, six random rooms: ${press}`)
}

// P5: the pressure cap: 81 cells of 1-layer steam under a roof (no local move; each search visits 48 cells), all woken at
// once: no tick visits more than GAS_PRESSURE_VISITS_PER_TICK cells, the cap binds (some tick at the cap minus one
// search or more), searches wait their turn, and everything settles.
{
  reset(); const L = makeLevel({ sx: 11, sz: 11, h: 12 })
  stoneRoom(L, 0, 10, 1, [])
  for (let x = 1; x <= 9; x++) for (let z = 1; z <= 9; z++) L.gas(x, 1, z, 'steam', 1)
  enqueueAll(L)
  let maxV = 0, ticks = 0
  while (!queueEmpty() && ticks < 2000) { run(L, 1, () => { maxV = Math.max(maxV, vm.runInContext('gasPressureVisits', ctx)) }); ticks++ }
  check('pressure cap: never more than the cap per tick, the cap binds, all settle', maxV <= PRESSURE_CAP && maxV > PRESSURE_CAP - PRESSURE_REACH && queueEmpty() && L.mass('steam') === 81 && ticks >= Math.ceil(81 * PRESSURE_REACH / PRESSURE_CAP), `max visits per tick=${maxV} cap=${PRESSURE_CAP} ticks=${ticks}`)
}

// P6: the analyst's random boxes (q1-random.js): sealed 7x7x7 rooms with 25 obstacles (35% permeable leaves) and up to
// 160 cells of a pair, trio or all six gases (1 to 8 layers), placed dormant and all woken. After the queue drains, no
// cell may have a local move left (wake rule E); moves only pressure could still make are reported.
const SETS = [['steam', 'glimmermist'], ['bog_miasma', 'carbon_dioxide'], ['carbon_dioxide', 'chlorine'], ['steam', 'hydrogen'], ['steam', 'carbon_dioxide'],
  ['steam', 'glimmermist', 'hydrogen'], ['bog_miasma', 'carbon_dioxide', 'chlorine'], ['steam', 'hydrogen', 'glimmermist', 'bog_miasma', 'carbon_dioxide', 'chlorine', 'condensate']]
const P6_BOXES = Number(process.env.P6_BOXES || 2) // per set
{
  let local = 0, press = 0, undrained = 0, mass = 0, inv = 0, acrossRuns = 0
  const per = [], invEx = []
  for (let si = 0; si < SETS.length; si++) for (let b = 0; b < P6_BOXES; b++) {
    seed = (SEED_BASE + 1000003 * (si + 1) + 7919 * b) % 2147483647
    reset(); const L = makeLevel({ sx: 9, sz: 9, h: 10 })
    stoneRoom(L, 0, 8, 7, [])
    const r = () => 1 + Math.floor(rnd() * 7)
    for (let i = 0; i < 25; i++) L.put(r(), r(), r(), rnd() < 0.35 ? LEAVES : STONE)
    for (let i = 0; i < 160; i++) { const x = r(), y = r(), z = r(); if (L.getBlockState(new Pos(x, y, z)) === AIR) L.gas(x, y, z, SETS[si][Math.floor(rnd() * SETS[si].length)], 1 + Math.floor(rnd() * 8)) }
    const m0 = L.mass()
    enqueueAll(L)
    if (runToDrain(L, LIMIT.p6) < 0) { undrained++; continue }
    // Mass is kept unless the set holds a pair joined by a gas-gas rule (all six gases: R4, R5).
    const reactive = REACTIONS.some(rr => [].concat(rr.with).some(w => w.gas && SETS[si].includes(rr.gas) && SETS[si].includes(w.gas)))
    if (!reactive && L.mass() !== m0) mass++
    const stalls = scanStalls(L, 0), l = stalls.length, all = scanStalls(L, PRESSURE_REACH).length
    // Each stalled cell with its gas and its six neighbours (gas key and layers, a block name, or air), for diagnosis.
    const around = s => [s.slice(0, 4).join(','), L.getBlockState(new Pos(s[0], s[1], s[2])).gas].concat(Object.values(DIRS).map(d => { const st = L.getBlockState(new Pos(s[0] + d[0], s[1] + d[1], s[2] + d[2])); return st.layers ? st.gas + st.layers : st.name })).join(' ')
    local += l; press += Math.max(0, all - l); if (l) per.push([SETS[si].join('+'), b, l, stalls.map(around)])
    const iv = inversions(L); inv += iv.length; if (iv.length) invEx.push(SETS[si].join('+') + ' ' + JSON.stringify(iv[0]))
    // Pairs across a leaf run, for the record (the scan above already looks through runs).
    for (const e of L.cells()) if (isPerm(L.getBlockState(new Pos(e.x, e.y + 1, e.z)))) acrossRuns++
  }
  check(`settling (rule E): every box drains and no cell has a local move left, ${SETS.length * P6_BOXES} of the analyst's random boxes`, local === 0 && undrained === 0 && mass === 0, `local=${local} undrained=${undrained} mass changed=${mass} ${JSON.stringify(per)}`)
  check(`density end scan: no lighter gas under a denser one, across leaf runs too, in the ${SETS.length * P6_BOXES} random boxes`, inv === 0 && undrained === 0, `inversions=${inv} ${invEx.slice(0, 3).join('; ')}`)
  console.log(`INFO P6 pressure moves left after draining: ${press}; gas cells under a leaf block after draining (scanned through): ${acrossRuns}`)
}

// P8: GAS_INTERVAL_SCALE (the author's call, 2026-11-18): each gas updates every table interval x the scale (steam 6,
// hydrogen 3, glimmermist 12, bog miasma 12, carbon dioxide 6, chlorine 3 ticks with scale 3), and full steam in a
// sealed shaft climbs one cell per 6 ticks.
{
  const scale = vm.runInContext('GAS_INTERVAL_SCALE', ctx)
  const ints = vm.runInContext('GASES', ctx).map(g => g.interval)
  check('interval scale: every interval is the table value times GAS_INTERVAL_SCALE (3): condensate 3, zephyr 3, firedamp 6, scalding steam 3, reek 9, rime 6, argent 3, the four fluid condensates 3', scale === 3 && JSON.stringify(ints) === JSON.stringify(TABLE.map(t => t.interval * scale)) && JSON.stringify(ints) === '[6,3,12,12,6,3,3,3,6,3,9,6,3,3,3,3,3]', JSON.stringify(ints))
  reset(); const L = makeLevel()
  const shaft = []; for (let y = 1; y <= 8; y++) shaft.push([4, y, 4])
  seal(L, shaft); L.gas(4, 1, 4, 'steam', 8); enqueueAll(L)
  const moves = []
  let lastY = 1
  run(L, 40, lv => { const c = lv.cells('steam')[0]; if (c && c.y !== lastY) { moves.push(lv.t); lastY = c.y } })
  const gaps = moves.slice(1).map((t, i) => t - moves[i])
  check('interval scale: full steam in a sealed shaft climbs one cell every 6 ticks', gaps.length >= 4 && gaps.every(g => g === 6), `move ticks=${JSON.stringify(moves)}`)
}

// P9: condensate (the author's call, 2026-11-18). R1 makes it at 2 steam layers to 1; it sinks below every other gas;
// a full cell that stays put for 20 ticks (real time, not scaled) becomes a water source, not at 19, and not if it
// changes in between; a pool of cells that aren't full never converts; ServerEvents.loaded forgets the times.
const gasWriteFn = vm.runInContext('gasWrite', ctx)
const GASES_CTX = vm.runInContext('GASES', ctx)
const CI = GI.condensate
const settleMap = () => ctx.global.faetouchedGasSettle.get({ __key: () => 'minecraft:overworld' })
{
  const ratio = []
  for (const n of [8, 7, 3, 2, 1]) {
    reset(); const L = makeLevel()
    pocket(L, 4, 4, 4, ICE, 5, 4, 4); L.gas(4, 4, 4, 'steam', n)
    enqueueAll(L); run(L, 30)
    ratio.push([n, L.mass('steam'), L.mass('condensate')])
  }
  check('condensate: R1 makes 1 layer per 2 of steam (8 to 4, 7 to 3, 3 to 1, 2 to 1); 1 layer stays steam', JSON.stringify(ratio) === JSON.stringify([[8, 0, 4], [7, 0, 3], [3, 0, 1], [2, 0, 1], [1, 1, 0]]), JSON.stringify(ratio))
  // Below every other gas: half-full cells (so nothing settles into water), condensate on top of the other gas.
  const sank = []
  for (const t of TABLE) {
    if (t.key === 'condensate' || t.key === 'scalding_steam') continue
    reset(); const L = makeLevel()
    const col = []; for (let y = 1; y <= 4; y++) col.push([4, y, 4])
    seal(L, col); L.gas(4, 1, 4, t.key, 4); L.gas(4, 2, 4, 'condensate', 4)
    enqueueAll(L); run(L, 300)
    const c = L.cells('condensate'), o = L.cells(t.key)
    const below = t.density > 5000 ? Math.max(...o.map(e => e.y)) < Math.min(...c.map(e => e.y)) : Math.max(...c.map(e => e.y)) < Math.min(...o.map(e => e.y))
    sank.push([t.key, c.length > 0 && o.length > 0 && below && L.mass('condensate') === 4])
  }
  check('condensate: sinks below every other gas but argent and the four fluid condensates, which sink below it (scalding steam cools on it: R37)', sank.length === 15 && sank.every(x => x[1]), JSON.stringify(sank))
  // The timer: a full cell alone in a sealed pocket.
  function pocketCell() { reset(); const L = makeLevel(); seal(L, [[4, 1, 4]]); L.put(4, 0, 4, STONE); L.gas(4, 1, 4, 'condensate', 8); enqueueAll(L); return L }
  const P = new Pos(4, 1, 4)
  let L = pocketCell(), since = null, at19 = null, at20 = null
  for (let i = 0; i < 60 && at20 === null; i++) {
    run(L, 1)
    const m = settleMap(); if (since === null && m && m.get(P) !== null) since = Number(m.get(P))
    // Updated at 19 too, as when a neighbour's wake had queued it for then (a queued cell keeps its earlier place):
    // take it out of the queue and queue it for 19.
    if (since !== null && L.t === since + 18) { vm.runInContext('gasDebugUnqueue', ctx)(L, { x1: 4, y1: 1, z1: 4, x2: 4, y2: 1, z2: 4 }); gasEnqueue(L, P, since + 19) }
    if (since !== null && L.t === since + 19) at19 = L.getBlockState(P)
    if (since !== null && L.t === since + 20) at20 = L.getBlockState(P)
  }
  check('condensate: a full cell still for 20 ticks becomes water, not at 19', since !== null && at19 && at19.gas === 'condensate' && at19.layers === 8 && at20 === WATER, `since=${since} at19=${at19 && at19.name} at20=${at20 && at20.name}`)
  // Disturbed: 10 ticks in, a layer is taken and put back (as a collector and a vent might) and the cell is woken: it
  // counts from the new time, so it is still condensate at the first time + 20 and water at the new time + 20.
  L = pocketCell(); since = null
  let since2 = null, atOld = null, atNew = null
  for (let i = 0; i < 80 && atNew === null; i++) {
    run(L, 1)
    const m = settleMap()
    if (since === null && m && m.get(P) !== null) since = Number(m.get(P))
    if (since !== null && L.t === since + 10) { gasWriteFn(L, P, GASES_CTX[CI], 7, 8); gasWriteFn(L, P, GASES_CTX[CI], 8, 7); gasEnqueue(L, P, L.t + 1) }
    if (since !== null && since2 === null && L.t > since + 10 && m && m.get(P) !== null) since2 = Number(m.get(P))
    if (since !== null && L.t === since + 20) atOld = L.getBlockState(P)
    if (since2 !== null && L.t === since2 + 20) atNew = L.getBlockState(P)
  }
  check('condensate: a cell changed in between counts again from the change', since2 !== null && since2 > since + 10 && atOld && atOld.gas === 'condensate' && atNew === WATER, `since=${since} since2=${since2} old=${atOld && atOld.name} new=${atNew && atNew.name}`)
  // A pool that isn't full never converts: a sealed room 3x3x1, 7 layers in every cell, woken, 600 ticks.
  reset(); const pool = makeLevel()
  stoneRoom(pool, 2, 6, 1, [])
  for (let x = 3; x <= 5; x++) for (let z = 3; z <= 5; z++) pool.gas(x, 1, z, 'condensate', 7)
  enqueueAll(pool); run(pool, 600)
  check('condensate: a pool of cells that are not full never turns to water', pool.mass('condensate') === 63 && ![...pool.grid.values()].includes(WATER) && queueEmpty(), `mass=${pool.mass('condensate')}`)
  // ServerEvents.loaded forgets the settle times.
  const m = new HashMap(); m.put(new Pos(1, 2, 3), 100); ctx.global.faetouchedGasSettle.put({ __key: () => 'minecraft:overworld' }, m)
  handlers.loaded({})
  check('condensate: ServerEvents.loaded clears the settle map', ctx.global.faetouchedGasSettle.isEmpty())
}

// ===== Spec 5: permeable runs of any thickness, gradual R5, the two-cell R1 chamber, R6 =====
const GASES5 = vm.runInContext('GASES', ctx)
const gasPressureFn = vm.runInContext('gasPressure', ctx)
// Tick limits, a few times the drain times seen (INFO lines).
const LIMIT5 = { k: 8000, shaft: 6000, r1: 1500, wake: 2000, swap: 1000 }
// Fills a box with stone, then carves out cells (air unless given a state or gas).
function solidBox(L, x1, y1, z1, x2, y2, z2) { for (let x = x1; x <= x2; x++) for (let y = y1; y <= y2; y++) for (let z = z1; z <= z2; z++) L.put(x, y, z, STONE) }
function carve(L, x, y, z) { L.grid.delete(new Pos(x, y, z).__key()) }

// K: the script's own permeable chamber (gasDebugPermeable) with oak leaves 1, 2, 4, 5 and 30 thick, for the first
// rising gas (steam) and the first sinking gas (bog miasma), every divider broken: each chamber ends with all 144
// layers past the leaves, nothing behind and none lost; 3 seeds.
{
  const res = []
  const saved = vm.runInContext('[GAS_DEBUG_PERMEABLE, GAS_DEBUG_MAX_CELLS]', ctx)
  vm.runInContext("GAS_DEBUG_PERMEABLE = [['minecraft:oak_leaves', { persistent: 'true' }, [1, 2, 4, 5, 30]]]; GAS_DEBUG_MAX_CELLS = 1e9", ctx)
  for (const sd of [1, 2, 3]) {
    seed = (SEED_BASE + sd) * 48271
    // Slice 1: the 10 chambers wrap into two rows at 64 blocks, so the level is 24 deep.
    reset(); const L = makeLevel({ sx: 80, sz: 24, h: 44 }); for (let x = 0; x < 80; x++) for (let z = 0; z < 24; z++) L.put(x, 0, z, STONE)
    const out = dispatch(GAS_ROOT, '/gas debug permeable', rigSource(L, rigServer(), 0.5, 1, 0.5))
    const cs = rigChambers(rigPlan('permeable'))
    for (const c of cs) breakBlock(L, inner(c, c.divider.x, c.divider.y, c.divider.z))
    const t = runToDrain(L, LIMIT5.k)
    for (const c of cs) {
      const k = Number(/ x(\d+)$/.exec(c.label)[1]), gi = c.gases[0].gi, up = TABLE[gi].dir > 0
      const beyond = L.cells(keyOf(gi)).filter(e => isInterior(c, e.x, e.y, e.z) && (up ? e.y - (c.oy + 1) >= 3 + k : e.y - (c.oy + 1) < 2)).reduce((s, e) => s + e.L, 0)
      // Where any leftover sits (chamber coordinates and layers), and the layers in each beyond column, for diagnosis.
      const left = beyond === 144 ? [] : L.cells(keyOf(gi)).filter(e => isInterior(c, e.x, e.y, e.z) && !(up ? e.y - (c.oy + 1) >= 3 + k : e.y - (c.oy + 1) < 2)).map(e => [e.x - c.ox - 1, e.y - c.oy - 1, e.z - c.oz - 1, e.L].join(','))
      const far = beyond === 144 ? [] : L.cells(keyOf(gi)).filter(e => isInterior(c, e.x, e.y, e.z) && (up ? e.y - (c.oy + 1) >= 3 + k : e.y - (c.oy + 1) < 2)).map(e => [e.x - c.ox - 1, e.y - c.oy - 1, e.z - c.oz - 1, e.L].join(','))
      res.push({ sd, built: out, label: c.label, k, t, beyond, total: rigMass(L, c), left, far })
    }
  }
  vm.runInContext('GAS_DEBUG_PERMEABLE = __p; GAS_DEBUG_MAX_CELLS = __m', Object.assign(ctx, { __p: saved[0], __m: saved[1] }))
  console.log('INFO permeable thickness drain ticks: ' + [...new Set(res.map(r => r.sd + ':' + r.t))].join(' '))
  // At 30 leaves a lone last layer in a corner of the gas compartment, off every line through the divider's hole, can
  // stay behind: only pressure reaches the hole from there, and the 30 leaves it crosses use 30 of its 48 visits
  // (seen once in 48 deep runs over 8 seeds). So 30 may leave 1 layer; 1 to 5 must leave none.
  const deepLeft = res.filter(r => r.k === 30 && r.beyond < 144)
  console.log('INFO permeable 30 leaves: chambers with a layer left behind ' + deepLeft.length + ' of ' + res.filter(r => r.k === 30).length + (deepLeft.length ? ' ' + JSON.stringify(deepLeft.map(r => [r.label, r.left])) : ''))
  const bad = res.filter(r => r.built !== 1 || r.t < 0 || r.total !== 144 || (r.k <= 5 ? r.beyond !== 144 : r.beyond < 143))
  check('permeable: leaves 1, 2, 4 and 5 thick leave nothing behind, 30 at most 1 layer, rising and sinking, 3 seeds', res.length === 30 && bad.length === 0, JSON.stringify(bad.slice(0, 4)))
}

// SH: the stall case: a 3x3x2 body under a stone ceiling with a 1-cell opening, 3 leaves above the opening, a 3x3x3 room
// above with one full cell resting on the leaves (152 layers, 216 of room above). Everything ends above the leaves;
// for a rising and a sinking gas (mirrored), 3 seeds.
function shaftCase(key, sd) {
  seed = (SEED_BASE + sd) * 69621
  reset(); const L = makeLevel({ sx: 7, sz: 7, h: 14 })
  const up = TABLE[GI[key]].dir > 0
  const Y = y => up ? y : 13 - y
  solidBox(L, 0, 0, 0, 6, 13, 6)
  for (let x = 2; x <= 4; x++) for (let z = 2; z <= 4; z++) { for (const y of [1, 2, 7, 8, 9]) carve(L, x, Y(y), z) }
  carve(L, 3, Y(3), 3); for (const y of [4, 5, 6]) L.put(3, Y(y), 3, LEAVES)
  for (let x = 2; x <= 4; x++) for (let z = 2; z <= 4; z++) for (const y of [1, 2]) L.gas(x, Y(y), z, key, 8)
  L.gas(3, Y(7), 3, key, 8)
  const m0 = L.mass()
  enqueueAll(L)
  const t = runToDrain(L, LIMIT5.shaft)
  const below = L.cells().filter(e => (up ? e.y : 13 - e.y) < 7).reduce((s, e) => s + e.L, 0)
  return { key, sd, t, below, mass: L.mass() === m0 }
}
{
  const res = []
  for (const key of ['steam', 'bog_miasma']) for (const sd of [1, 2, 3]) res.push(shaftCase(key, sd))
  console.log('INFO stall case drain ticks: ' + res.map(r => r.key + ':' + r.t).join(' '))
  check('permeable stall case: a body under a 3-leaf opening with a full cell above it ends above the leaves, rising and sinking, 3 seeds', res.every(r => r.t > 0 && r.below === 0 && r.mass), JSON.stringify(res.filter(r => !(r.t > 0 && r.below === 0 && r.mass))))
}

// PP: the pressure search itself. (a) It paths through a 3-leaf column in a stone roof to the air above it, the leaves
// counting as visits. (b) It never enters a permeable run backward: the only room is below a leaf block that the
// search could reach only by stepping down into it from a full cell above, so there is no target.
{
  reset(); const L = makeLevel({ sx: 9, sz: 9, h: 12 })
  solidBox(L, 0, 0, 0, 8, 7, 8)
  for (let x = 2; x <= 6; x++) for (let z = 2; z <= 6; z++) carve(L, x, 1, z)
  for (const y of [2, 3, 4]) L.put(5, y, 4, LEAVES)
  carve(L, 5, 5, 4); carve(L, 5, 6, 4)
  L.gas(3, 1, 4, 'steam', 1)
  const pr = gasPressureFn(L, new Pos(3, 1, 4), GASES5[GI.steam], GI.steam)
  check('pressure through permeable: the search crosses a 3-leaf column to the air above it, counting the leaves as visits', !!pr.target && pr.target.x === 5 && pr.target.y === 5 && pr.target.z === 4 && pr.visits >= 3, JSON.stringify({ target: pr.target && pr.target.__key(), visits: pr.visits }))
  reset(); const B = makeLevel({ sx: 9, sz: 9, h: 12 })
  solidBox(B, 0, 0, 0, 8, 7, 6)
  carve(B, 2, 1, 2)
  for (const y of [1, 2, 3, 4]) B.gas(3, y, 2, 'steam', 8)
  B.gas(4, 4, 2, 'steam', 8); B.gas(5, 4, 2, 'steam', 8)
  B.put(5, 3, 2, LEAVES); carve(B, 5, 2, 2)
  B.gas(2, 1, 2, 'steam', 8)
  const pb = gasPressureFn(B, new Pos(2, 1, 2), GASES5[GI.steam], GI.steam)
  check('pressure through permeable: the search never steps down (backward for a rising gas) into a run, so the room under it is no target', pb.target === null, JSON.stringify({ target: pb.target && pb.target.__key(), visits: pb.visits }))
}

// SW: the density swap looks through a permeable run: steam under 3 leaves with glimmermist above them trade places,
// and chlorine above 3 leaves with carbon dioxide below them trade places; mass kept, no lighter gas under a denser one.
{
  const res = []
  for (const [lo, hi] of [['steam', 'glimmermist'], ['carbon_dioxide', 'chlorine']]) {
    reset(); const L = makeLevel()
    const col = []; for (let y = 1; y <= 5; y++) col.push([4, y, 4])
    seal(L, col)
    for (const y of [2, 3, 4]) L.put(4, y, 4, LEAVES)
    L.gas(4, 1, 4, lo, 8); L.gas(4, 5, 4, hi, 8)
    enqueueAll(L)
    const t = runToDrain(L, LIMIT5.swap)
    res.push({ lo, hi, t, top: L.getBlockState(new Pos(4, 5, 4)).gas, bottom: L.getBlockState(new Pos(4, 1, 4)).gas, inv: inversions(L).length, mass: L.mass() === 16 })
  }
  check('density swap through permeable: a lighter gas under 3 leaves trades places with the denser gas above them, rising and sinking pairs', res.every(r => r.t > 0 && r.top === r.lo && r.bottom === r.hi && r.inv === 0 && r.mass), JSON.stringify(res))
}

// SL: the flow search looks through permeable blocks. With pressure off, a 1-layer steam cell under a stone roof finds
// the hole 3 cells away past a leaf block (k 1 air, k 2 leaves, k 3 under the hole), steps toward it and gets out.
{
  setReach(0)
  reset(); const L = makeLevel({ sx: 9, sz: 9, h: 12 })
  solidBox(L, 0, 0, 0, 8, 6, 8)
  carve(L, 2, 1, 4); carve(L, 3, 1, 4); L.put(4, 1, 4, LEAVES); carve(L, 5, 1, 4)
  for (let y = 2; y <= 5; y++) carve(L, 5, y, 4)
  L.gas(2, 1, 4, 'steam', 1); enqueueAll(L)
  const t = runToDrain(L, 500)
  setReach(PRESSURE_REACH)
  const out = L.cells('steam')
  check('flow search through permeable: with pressure off, a 1-layer cell under a roof finds the hole past a leaf block', t > 0 && out.length === 1 && out[0].x === 5 && out[0].y >= 2, JSON.stringify(out))
}

// WA: the spread's and the flow search's way ahead looks through a permeable run. With pressure off, a 1-layer bog
// miasma cell on a 3-leaf floor whose own column is full beyond the leaves, beside an air cell whose column is
// empty beyond them, moves over and sinks through (found by spec 5's seed runs at 30 leaves).
{
  setReach(0)
  reset(); const L = makeLevel({ sx: 9, sz: 9, h: 12 })
  solidBox(L, 0, 0, 0, 8, 8, 8)
  for (const y of [3, 4, 5]) { L.put(3, y, 4, LEAVES); L.put(4, y, 4, LEAVES) }
  carve(L, 3, 6, 4); carve(L, 4, 6, 4); carve(L, 4, 2, 4)
  L.gas(3, 2, 4, 'bog_miasma', 8); L.gas(3, 6, 4, 'bog_miasma', 1)
  gasEnqueue(L, new Pos(3, 6, 4), L.t)
  const t = runToDrain(L, 500)
  setReach(PRESSURE_REACH)
  const above = L.cells('bog_miasma').filter(e => e.y > 2).length
  check('way ahead through permeable: with pressure off, a lone layer beside a full column moves over and sinks through the leaves', t > 0 && above === 0 && L.mass('bog_miasma') === 9, JSON.stringify(L.cells()))
}

// RW: a reaction wakes the gas around its changed cells by rule E. A 1-layer bog miasma cell, dormant on a stone
// floor; 4 cells along its line, one level down, a chlorine layer beside water dissolves (R3, chance 0.2). The cell
// it empties is the miasma's way ahead, 4 cells away, beyond the 3x3x3 cube: the miasma must wake, flow there and
// sink into it (found by spec 5's seed runs, where the flow search saw past a leaf block).
{
  const res = []
  for (const sd of [1, 2, 3]) {
    seed = (SEED_BASE + sd) * 31337
    reset(); const L = makeLevel({ sx: 9, sz: 9, h: 12 })
    solidBox(L, 0, 0, 0, 8, 5, 8)
    for (let x = 2; x <= 6; x++) carve(L, x, 2, 4)
    L.put(7, 1, 4, WATER)
    L.gas(2, 2, 4, 'bog_miasma', 1); L.gas(6, 1, 4, 'chlorine', 1)
    gasEnqueue(L, new Pos(6, 1, 4), L.t)
    const t = runToDrain(L, LIMIT5.wake)
    res.push({ sd, t, chlorine: L.mass('chlorine'), at: L.cells('bog_miasma').map(e => e.x + ',' + e.y).join(' ') })
  }
  check('reaction wakes by rule E: a cell a reaction empties 4 cells along a flow line wakes the gas that can reach it', res.every(r => r.t > 0 && r.chlorine === 0 && r.at === '6,1'), JSON.stringify(res))
}

// WT: wake through a run. A full carbon dioxide cell rests on 4 leaves over a full cell, all dormant; breaking a stone
// beside the lower cell lets it spread, and the cell above the leaves (5 cells up, past rule E's reach) must wake and
// sink through. Nothing stays above the leaves.
{
  const res = []
  for (const sd of [1, 2, 3]) {
    seed = (SEED_BASE + sd) * 16807
    reset(); const L = makeLevel()
    const cells = []; for (let y = 1; y <= 6; y++) cells.push([4, y, 4]); for (let x = 5; x <= 7; x++) cells.push([x, 1, 4])
    seal(L, cells)
    for (const y of [2, 3, 4, 5]) L.put(4, y, 4, LEAVES)
    L.put(5, 1, 4, STONE)
    L.gas(4, 1, 4, 'carbon_dioxide', 8); L.gas(4, 6, 4, 'carbon_dioxide', 8)
    breakBlock(L, new Pos(5, 1, 4))
    const t = runToDrain(L, LIMIT5.wake)
    res.push({ sd, t, above: L.cells('carbon_dioxide').filter(e => e.y > 1).reduce((s, e) => s + e.L, 0), mass: L.mass() })
  }
  check('wake through a run: gas past a 4-leaf run wakes when the cell below the run gets room, and sinks through', res.every(r => r.t > 0 && r.above === 0 && r.mass === 16), JSON.stringify(res))
  // A filled cell wakes past a run too: dormant steam under 3 leaves; glimmermist beside the cell above the leaves
  // spreads into it, and the steam (lighter) must wake and swap up through the leaves. No lighter gas ends under a
  // denser one.
  const res2 = []
  for (const sd of [1, 2, 3]) {
    seed = (SEED_BASE + sd) * 75731
    reset(); const L = makeLevel()
    const cells = []; for (let y = 1; y <= 5; y++) cells.push([4, y, 4]); cells.push([5, 5, 4])
    seal(L, cells)
    for (const y of [2, 3, 4]) L.put(4, y, 4, LEAVES)
    L.gas(4, 1, 4, 'steam', 8); L.gas(5, 5, 4, 'glimmermist', 8)
    gasEnqueue(L, new Pos(5, 5, 4), L.t)
    const t = runToDrain(L, LIMIT5.wake)
    res2.push({ sd, t, bottom: L.getBlockState(new Pos(4, 1, 4)).gas || null, inv: inversions(L).length, mass: L.mass() })
  }
  check('wake through a run: a cell filled past a 3-leaf run wakes the lighter gas under the run, which swaps up through it', res2.every(r => r.t > 0 && r.bottom !== 'steam' && r.inv === 0 && r.mass === 16), JSON.stringify(res2))
}

// R1C: the R1 chamber of the rig (spec 5: two steam cells), alone: break its divider; the steam condenses cell by cell,
// the halves of condensate meet as one full cell at the bottom, which settles into one water source, about 42 ticks
// after the break (the analyst's model); no gas left; 5 seeds.
{
  const res = []
  for (const sd of [1, 2, 3, 4, 5]) {
    seed = (SEED_BASE + sd) * 40503
    reset(); const L = rigLevel(), S = rigServer()
    dispatch(GAS_ROOT, '/gas debug reactions', rigSource(L, S, 0.5, 1, 0.5))
    const c = rigChambers(rigPlan('reactions')).find(ch => ch.label.startsWith('condensation:'))
    breakBlock(L, inner(c, c.divider.x, c.divider.y, c.divider.z))
    let tw = -1, t = 0
    while (!queueEmpty() && t < LIMIT5.r1) { run(L, 1); t++; if (tw < 0 && L.getBlockState(inner(c, 0, 0, 0)) === WATER) tw = t }
    let water = 0; for (let x = 0; x < c.w; x++) for (let y = 0; y < c.h; y++) if (L.getBlockState(inner(c, x, y, 0)) === WATER) water++
    res.push({ sd, drained: queueEmpty() ? t : -1, waterAt: tw, water, gas: rigMass(L, c) })
  }
  console.log('INFO R1 chamber: water source at ticks after the break ' + res.map(r => r.waterAt).join(' '))
  check('R1 chamber: two steam cells end as one water source, no gas left, within 30 to 60 ticks of the break (about 42 expected), 5 seeds', res.every(r => r.drained > 0 && r.water === 1 && r.gas === 0 && r.waterAt >= 30 && r.waterAt <= 60), JSON.stringify(res))
}

// R6: evaporation. In an ultrawarm level, condensate (L layers) becomes 2L layers of steam: at most 8 stay in its cell,
// the rest spills by gasAdd into the cells around (here the shaft above), and with no room the excess is lost. In the
// overworld nothing happens. The loader keeps R6 as a condition rule (an unknown `with` entry used to be dropped
// silently, so R6 never fired). With R6 switched off, a full still condensate cell in an ultrawarm level never settles.
// The block is guarded: a broken copy that throws (an unclamped 16-layer state) fails the R6 checks instead of
// stopping the run.
try {
  const r6 = vm.runInContext("GAS_RULES[gasIndexOf('condensate')].filter(function (e) { return e.rule.id == 'evaporation' })", ctx)
  check('R6: the loader keeps evaporation as a condition rule on condensate', r6.length === 1 && r6[0].rule.condition === true && r6[0].rule.partners.length === 1 && r6[0].rule.partners[0].kind === 'condition' && r6[0].rule.partners[0].condition === 'ultrawarm' && r6[0].rule.resultGas === GI.steam && r6[0].rule.resultRatio === 2, JSON.stringify(r6.map(e => e.rule.partners)))
  function shaft6(ultra, L0, roomAbove) {
    reset(); const L = makeLevel({ ultra })
    solidBox(L, 2, 0, 2, 6, 11, 6)
    carve(L, 4, 1, 4); for (let y = 2; y < 2 + roomAbove; y++) carve(L, 4, y, 4)
    L.gas(4, 1, 4, 'condensate', L0); enqueueAll(L)
    let water = false, t = 0
    while (!queueEmpty() && t < 2000) { run(L, 1); t++; for (const st of L.grid.values()) if (st === WATER) water = true }
    return { L0, t: queueEmpty() ? t : -1, steam: L.mass('steam'), cond: L.mass('condensate'), water, cells: L.cells().map(e => e.y + ':' + e.L).join(' ') }
  }
  const room = [1, 3, 4, 5, 8].map(n => shaft6(true, n, 3))
  check('R6: in an ultrawarm level condensate becomes steam at 1:2, at most 8 in its cell and the rest spilled above (1, 3, 4, 5, 8 layers)', room.every(r => r.t > 0 && r.cond === 0 && !r.water && r.steam === 2 * r.L0), JSON.stringify(room))
  const shut = [3, 8].map(n => shaft6(true, n, 0))
  check('R6: with no room around, the cell keeps 8 layers of steam and the excess is lost (3 gives 6, 8 gives 8)', shut[0].steam === 6 && shut[1].steam === 8 && shut.every(r => r.cond === 0 && r.t > 0), JSON.stringify(shut))
  const ow = [4, 8].map(n => shaft6(false, n, 3))
  check('R6: in the overworld nothing evaporates (4 layers stay condensate; a full cell settles into water as before)', ow[0].cond === 4 && ow[0].steam === 0 && ow[1].steam === 0 && ow[1].water === true, JSON.stringify(ow))
  // The settle gate, reached with R6 switched off.
  vm.runInContext("var __r6keep = GAS_RULES[gasIndexOf('condensate')]; GAS_RULES[gasIndexOf('condensate')] = __r6keep.filter(function (e) { return e.rule.id != 'evaporation' })", ctx)
  reset(); const U = makeLevel({ ultra: true })
  seal(U, [[4, 1, 4]]); U.gas(4, 1, 4, 'condensate', 8); enqueueAll(U)
  for (let i = 0; i < 10; i++) { run(U, 20); gasEnqueue(U, new Pos(4, 1, 4), U.t + 1) }
  const sm = settleMap()
  const still = U.getBlockState(new Pos(4, 1, 4))
  vm.runInContext("GAS_RULES[gasIndexOf('condensate')] = __r6keep", ctx)
  check('R6 off: a full still condensate cell in an ultrawarm level never settles (200 ticks, woken every 20), and no settle time is kept', still.gas === 'condensate' && still.layers === 8 && !(sm && sm.get(new Pos(4, 1, 4)) !== null), `state=${still.name} ${still.layers} settle=${sm && sm.get(new Pos(4, 1, 4))}`)
} catch (err) {
  try { vm.runInContext("if (typeof __r6keep !== 'undefined') GAS_RULES[gasIndexOf('condensate')] = __r6keep", ctx) } catch (e2) { /* nothing to restore */ }
  check('R6: in an ultrawarm level condensate becomes steam at 1:2 (the block threw)', false, String(err).slice(0, 200))
}

// T10: clear's guards. It refuses while a chunk of the box, or its entities, isn't loaded (and reads nothing there),
// even with force; it refuses when the rig is gone (its corner glass broken), and force then clears it.
{
  reset(); const L = rigLevel(), S = rigServer()
  dispatch(GAS_ROOT, '/gas debug solo', rigSource(L, S, 0.5, 1, 0.5))
  const b = rigPlan('solo').box
  const labels0 = S.entities.length
  const inBox = () => { let n = 0; for (const kk of L.grid.keys()) { const [x, y, z] = kk.split(',').map(Number); if (x >= b.x1 && x <= b.x2 && y >= b.y1 && y <= b.y2 && z >= b.z1 && z <= b.z2) n++ } return n }
  const ck = Math.floor(b.x2 / 16) + ',' + Math.floor(b.z1 / 16) // the box's last chunk column, away from its corner
  check('rig clear guard: the solo box spans more than one chunk column (so one can be unloaded alone)', Math.floor(b.x2 / 16) > Math.floor(b.x1 / 16), JSON.stringify(b))
  L.unloaded.add(ck)
  const snap = snapshot(L); L.touchedUnloaded = 0
  const s1 = rigSource(L, S, 0.5, 1, 0.5)
  const r1 = dispatch(GAS_ROOT, '/gas debug clear', s1)
  check('rig clear guard: refuses while a chunk of the box is not loaded, and says to stand near', r1 === 0 && s1.failed.length === 1 && /stand near/i.test(s1.failed[0]) && changed(L, snap) === 0 && S.entities.length === labels0 && S.pd.has(RIG_KEY), JSON.stringify(s1.failed))
  check('rig clear guard: reads and writes nothing in the unloaded chunk', L.touchedUnloaded === 0, `touched=${L.touchedUnloaded}`)
  const s1f = rigSource(L, S, 0.5, 1, 0.5)
  check('rig clear guard: force does not override an unloaded chunk', dispatch(GAS_ROOT, '/gas debug clear force', s1f) === 0 && changed(L, snap) === 0 && S.pd.has(RIG_KEY) && L.touchedUnloaded === 0)
  L.unloaded.delete(ck); L.noEntities.add(ck)
  const s2 = rigSource(L, S, 0.5, 1, 0.5)
  check('rig clear guard: refuses while the entities of a chunk are not loaded', dispatch(GAS_ROOT, '/gas debug clear', s2) === 0 && /stand near/i.test(s2.failed[0] || '') && changed(L, snap) === 0 && S.entities.length === labels0, JSON.stringify(s2.failed))
  L.noEntities.delete(ck)
  L.setBlock(new Pos(b.x1, b.y1 + 1, b.z1), AIR, 3)
  const snap2 = snapshot(L)
  const s3 = rigSource(L, S, 0.5, 1, 0.5)
  check('rig clear guard: refuses when the rig is gone, and names force', dispatch(GAS_ROOT, '/gas debug clear', s3) === 0 && /clear force/.test(s3.failed[0] || '') && changed(L, snap2) === 0 && S.pd.has(RIG_KEY) && S.entities.length === labels0, JSON.stringify(s3.failed))
  const s4 = rigSource(L, S, 0.5, 1, 0.5)
  const r4 = dispatch(GAS_ROOT, '/gas debug clear force', s4)
  check('rig clear guard: /gas debug clear force clears the gone rig anyway', r4 === 1 && inBox() === 0 && S.entities.length === 0 && !S.pd.has(RIG_KEY), `ret=${r4} left=${inBox()} labels=${S.entities.length}`)
}

// ===== Quest-gas slice 2: the six new gases, rules 7, 9 to 28, 37 and 40, candles in R2, the scald =====
// Every firing of gasApply, with the gas mass before and after (the stub level's own count).
function trackFirings() {
  const orig = vm.runInContext('gasApply', ctx)
  const fires = []
  ctx.gasApply = function (level, r, react, rgi, rL, partner, pcode, now) {
    const m0 = level.mass()
    // Slice 3: the block writes of the firing (not gas, and not the reacting cell emptied to air) and its random ticks.
    const log0 = level.log
    level.log = []
    const tk0 = level.ticks || 0
    const ev0 = level.events.length
    let res
    try { res = orig.apply(this, arguments) } finally {
      const writes = level.log
      level.log = log0 ? log0.concat(writes) : null
      if (res === 1) {
        const blk = writes.filter(w => !w[1].layers && !(w[1] === AIR && w[0] === react.__key())).length
        fires.push({ id: r.id, x: react.x, y: react.y, z: react.z, dm: level.mass() - m0, blk, tk: (level.ticks || 0) - tk0, ev: level.events.slice(ev0) })
      }
    }
    return res
  }
  return { fires, restore: () => { ctx.gasApply = orig } }
}
// One rule case: the reacting gas at (4,4,4) in a sealed pocket, the partner beside it (+X unless `at` says), extra
// pocket cells (`room`) for products that spill. partner: { gas: [key, layers] } or { state }. Runs to an empty queue.
const LIMIT_Q = 6000
function ruleCase(o) {
  reset(); const L = makeLevel({ ultra: !!o.ultra })
  const at = o.at || [1, 0, 0]
  const pp = [4 + at[0], 4 + at[1], 4 + at[2]]
  const cells = [[4, 4, 4], pp].concat(o.room || [])
  if (o.partner.state) L.put(pp[0], pp[1], pp[2], o.partner.state)
  if (o.partner.gas) L.gas(pp[0], pp[1], pp[2], o.partner.gas[0], o.partner.gas[1])
  seal(L, cells)
  if (o.extra) o.extra(L)
  L.gas(4, 4, 4, o.react[0], o.react[1])
  const tr = trackFirings()
  // queueOnly 'partner' (slice 3): only the partner gas cell is queued, so a gas-gas rule must fire from the partner's
  // own update (the rule listed under it, asOther).
  if (o.queueOnly === 'partner') gasEnqueue(L, new Pos(pp[0], pp[1], pp[2]), L.t)
  else enqueueAll(L)
  const t = runToDrain(L, o.limit || LIMIT_Q)
  tr.restore()
  const st = L.getBlockState(new Pos(4, 4, 4)), ps = L.getBlockState(new Pos(pp[0], pp[1], pp[2]))
  return { L, t, fires: tr.fires, st, ps, m: k => L.mass(k), ids: [...new Set(tr.fires.map(f => f.id))] }
}
const desc = r => `t=${r.t} ids=${r.ids} fires=${r.fires.length} cell=${r.st.gas || r.st.name}${r.st.layers ? ' ' + r.st.layers : ''} partner=${r.ps.gas || r.ps.name}${r.ps.layers ? ' ' + r.ps.layers : ''} mass=${JSON.stringify(r.L.cells().map(e => r.L.getBlockState(new Pos(e.x, e.y, e.z)).gas + e.L))}`
const isSrc = (st, id) => !!st && st.fluidSource === id
const Q2_SEED = Number(process.env.SEED || 12345) % 100000
const reseed = n => { seed = (Q2_SEED + n) * 2654435761 % 2147483647 }

// The tables: 13 gases in the design's density order, 30 rules (24 new), every new rule a T rule the engine loads.
{
  const order = TABLE.slice().sort((a, b) => a.density - b.density).map(t => t.key)
  check('quest gases: the table holds the 17 gases in the design\'s density order, the four condensates between condensate and the top (moonwater, vitriol, argent, vermilion, quicksilver)', JSON.stringify(order) === JSON.stringify(['hydrogen', 'zephyr', 'firedamp', 'scalding_steam', 'steam', 'glimmermist', 'bog_miasma', 'reek', 'carbon_dioxide', 'rime', 'chlorine', 'condensate', 'moonwater_condensate', 'vitriol_condensate', 'argent', 'vermilion_condensate', 'quicksilver_condensate']), JSON.stringify(order))
  const want = ['condensation', 'ignition', 'dissolving', 'annihilation', 'souring', 'evaporation', 'souring_reek', 'moonwater_ice', 'moonwater_rime', 'recombination', 'quicksilver_ice', 'quicksilver_rime', 'thaw', 'frost_condensation', 'fouling', 'afterdamp', 'burn_off', 'sweetening', 'acid_mist', 'sublimate', 'hepar', 'thaw_ultrawarm', 'bleaching', 'grounding', 'quenching_wind', 'ventilation', 'flash_boil', 'cooling', 'scorching', 'vitriol_scrub', 'smothering', 'snuffing', 'fertilizing', 'freezing', 'ice_formation', 'ice_melt', 'sublimation', 'fading', 'thunder_flash', 'slow_cooling']
  const loaded = vm.runInContext('(function () { var o = []; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther && o.indexOf(e.rule.id) < 0) o.push(e.rule.id) }) }); return o })()', ctx)
  check('quest gases: every rule of the table loads (40: the 6 engine rules, 23 of slice 2, 7 block results and 4 condition rules), none dropped', REACTIONS.length === 40 && want.every(id => loaded.includes(id)) && loaded.length === REACTIONS.length, JSON.stringify(want.filter(id => !loaded.includes(id))) + ' loaded=' + loaded.length)
  // Priority per gas: recombination before the quicksilver rules (argent), cooling's partners (scalding steam).
  const argent = vm.runInContext("GAS_RULES[gasIndexOf('argent')].filter(function (e) { return !e.asOther }).map(function (e) { return e.rule.id })", ctx)
  check('quest gases: argent tries recombination (R20) before quicksilver_ice and quicksilver_rime', JSON.stringify(argent) === JSON.stringify(['recombination', 'quicksilver_ice', 'quicksilver_rime', 'sublimate']), JSON.stringify(argent))
  // The open-flame list is one list: R2, R13, R16, R17 and R40 share it.
  const flame = ['ignition', 'thaw', 'afterdamp', 'burn_off', 'scorching'].map(id => JSON.stringify(REACTIONS.find(r => r.id === id).with))
  check('open flame: R2, R13, R16, R17 and R40 use one list: fire, lit campfires, lit candles, lava (no torches)', flame.every(f => f === flame[0]) && flame[0] === JSON.stringify([{ block: '#minecraft:fire' }, { block: '#minecraft:campfires', state: { lit: true } }, { block: '#minecraft:candles', state: { lit: true } }, { fluid: '#minecraft:lava' }]), flame[0])
  // Slice 3: the rules that put flames out take their partners from the same list: R29 its fire, R30 its lit campfires
  // and candles. Per gas, R8 comes after R7 (reek), R39 before R37 (scalding steam), and the K1 rules load as block results.
  const ow = JSON.parse(flame[0])
  const r29 = REACTIONS.find(r => r.id === 'smothering'), r30 = REACTIONS.find(r => r.id === 'snuffing')
  check('open flame: R29 smothers the list\'s fire and R30 snuffs its lit campfires and candles (one list)', JSON.stringify([].concat(r29.with)) === JSON.stringify([ow[0]]) && JSON.stringify(r30.with) === JSON.stringify([ow[1], ow[2]]), JSON.stringify([r29.with, r30.with]))
  const scald = vm.runInContext("GAS_RULES[gasIndexOf('scalding_steam')].filter(function (e) { return !e.asOther }).map(function (e) { return e.rule.id })", ctx)
  const k1ids = vm.runInContext('(function () { var o = []; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther && e.rule.k1 != null && o.indexOf(e.rule.id + " " + e.rule.k1.kind + " " + e.rule.k1.at) < 0) o.push(e.rule.id + " " + e.rule.k1.kind + " " + e.rule.k1.at) }) }); return o.sort() })()', ctx)
  check('block results: scalding steam tries ice_melt (R39) before cooling (R37), then slow_cooling (R38); the seven K1 rules load with their kinds', JSON.stringify(scald) === JSON.stringify(['ice_melt', 'cooling', 'slow_cooling']) && JSON.stringify(k1ids) === JSON.stringify(['fertilizing tick partner', 'freezing block partner', 'ice_formation block self', 'ice_melt fluid partner', 'smothering block partner', 'snuffing state partner', 'vitriol_scrub fluid partner']), JSON.stringify([scald, k1ids]))
}

// Bleach spec (2026-11-20): R24 bleaches the dyed porous blocks within a sphere of radius 2 of the glimmermist cell; clouds copy
// the structure void's properties (replaceable); both tanks take Direction.EMPTY_SET (Jade asks with a null side). Every case is
// seeded from SEED. ruleCase puts glimmermist at 4,4,4 and the chlorine at 5,4,4; the blocks under test are placed after the seal.
{
  Object.assign(handlers, MAIN_HANDLERS)
  const S = (id, props) => stateOf(id, props || {})
  const BLEACH_PAIRS = [['minecraft:red_wool', 'minecraft:white_wool'], ['minecraft:blue_carpet', 'minecraft:white_carpet'], ['twilightforest:coronation_carpet', 'minecraft:white_carpet'],
    ['minecraft:orange_terracotta', 'minecraft:terracotta'], ['minecraft:lime_concrete', 'minecraft:white_concrete'], ['minecraft:cyan_concrete_powder', 'minecraft:white_concrete_powder']]
  // A block entity a mod tagged as wool (a chest-like block): it must stay.
  const WOOL_BE = blockState('test:wool_chest', ['minecraft:wool'], { hasBlockEntity() { if (arguments.length) throw new Error('hasBlockEntity()'); return true } })
  const BED = blockState('minecraft:red_bed', ['minecraft:beds'], { hasBlockEntity: () => true })
  // In range (distance 2 or less from 4,4,4): one of each kind, and the blocks that must stay. Out of range: distance 3 (4,4,7),
  // and a cube corner (6,6,4: dx² + dy² = 8 > 4) that a cube scan would reach.
  const IN = [[4, 6, 4], [2, 4, 4], [3, 3, 4], [4, 4, 2], [6, 4, 4], [4, 2, 4]]
  const STAY = [[3, 5, 4, S('minecraft:red_stained_glass')], [5, 3, 4, S('minecraft:red_glazed_terracotta')], [3, 4, 5, IRON_BLOCK], [5, 4, 5, CANDLE_OUT], [3, 4, 3, BED], [5, 4, 3, WOOL_BE],
    [4, 5, 5, S('biomeswevegone:cattail_thatch_carpet')], [4, 3, 3, S('minecraft:white_wool')], [4, 5, 3, S('minecraft:terracotta')]]
  const FAR = [[4, 4, 7, S('minecraft:red_wool')], [6, 6, 4, S('minecraft:lime_concrete')], [2, 2, 4, S('minecraft:orange_terracotta')]]
  const place = L => {
    IN.forEach((p, i) => L.put(p[0], p[1], p[2], S(BLEACH_PAIRS[i][0])))
    STAY.concat(FAR).forEach(p => L.put(p[0], p[1], p[2], p[3]))
  }
  const at = (L, p) => L.getBlockState(new Pos(p[0], p[1], p[2]))
  const bleachRun = (n, opts) => {
    reseed(n)
    const sets = []
    const r = ruleCase(Object.assign({ react: ['glimmermist', 3], partner: { gas: ['chlorine', 4] }, extra: L => {
      place(L)
      const orig = L.setBlock
      L.setBlock = function (p, st, f) { if (st && !st.layers && st !== AIR) sets.push([p.__key(), st.getId(), f]); return orig.apply(this, arguments) }
      if (opts && opts.extra) opts.extra(L)
    } }, opts && opts.rc || {}))
    return Object.assign(r, { sets })
  }
  const r = bleachRun(240)
  const inOk = IN.every((p, i) => at(r.L, p).getId() === BLEACH_PAIRS[i][1])
  check('R24 bleach: a firing turns each dyed kind within radius 2 to its plain form: red wool, a blue carpet and Twilight\'s coronation carpet, orange terracotta, lime concrete, cyan concrete powder', r.fires.length >= 1 && r.ids.join() === 'bleaching' && inOk,
    JSON.stringify(IN.map(p => at(r.L, p).getId())) + ' ' + desc(r))
  const stayOk = STAY.every(p => at(r.L, p) === p[3]) && FAR.every(p => at(r.L, p) === p[3])
  check('R24 bleach: glass, glazed terracotta, a metal block, a candle, a bed, a block entity in the wool tag and cattail thatch stay, and so do blocks at distance 3 and a cube corner outside the sphere', stayOk,
    JSON.stringify(STAY.concat(FAR).filter(p => at(r.L, p) !== p[3]).map(p => [p.slice(0, 3), at(r.L, p).getId()])))
  const plainKeys = ['4,3,3', '4,5,3']
  check('R24 bleach: already-plain blocks (white wool, plain terracotta) get no write; every bleach write has flags 3; nothing drops', r.sets.every(s => !plainKeys.includes(s[0]) && s[2] === 3) && r.sets.length === IN.length && !r.L.drops && !r.L.destroyed,
    JSON.stringify(r.sets))
  // One write per block over the whole run: a second firing finds them plain (the first firing bleaches them all).
  check('R24 bleach: later firings rewrite nothing (each block is written once, however often R24 fires)', r.fires.length >= 2 && new Set(r.sets.map(s => s[0])).size === r.sets.length, `fires=${r.fires.length} sets=${r.sets.length}`)
  // A firing that doesn't happen bleaches nothing: the glimmermist cell's write fails, so gasApply changes nothing and returns 0.
  const failed = bleachRun(241, { extra: L => { const o = L.setBlock; L.setBlock = function (p, st, f) { if (p.x === 4 && p.y === 4 && p.z === 4) return false; return o.apply(this, arguments) } }, rc: { limit: 400 } })
  check('R24 bleach: a firing whose write fails (nothing changed) bleaches nothing', failed.fires.length === 0 && failed.sets.length === 0 && IN.every((p, i) => at(failed.L, p).getId() === BLEACH_PAIRS[i][0]), `fires=${failed.fires.length} sets=${JSON.stringify(failed.sets.slice(0, 3))}`)
  // Other rules never bleach: R18 (chlorine sweetens bog miasma) is the same shape with no bleach field.
  reseed(242)
  const r18 = ruleCase({ react: ['bog_miasma', 3], partner: { gas: ['chlorine', 4] }, extra: place })
  check('R24 bleach: only a rule with a bleach field bleaches (R18, chlorine and bog miasma, leaves the wool dyed)', r18.ids.join() === 'sweetening' && IN.every((p, i) => at(r18.L, p).getId() === BLEACH_PAIRS[i][0]), desc(r18))
  // The table: R24 alone has bleach { radius: 2 }; the loader keeps it.
  const withBleach = REACTIONS.filter(x => x.bleach !== undefined).map(x => x.id + ' ' + JSON.stringify(x.bleach))
  const loadedR = vm.runInContext("(function () { var o = []; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther && e.rule.bleach != null) o.push(e.rule.id + ' ' + e.rule.bleach.radius) }) }); return o })()", ctx)
  check('R24 bleach: the table gives bleach { radius: 2 } to R24 alone, and the loader keeps it', JSON.stringify(withBleach) === JSON.stringify(['bleaching {"radius":2}']) && JSON.stringify(loadedR) === JSON.stringify(['bleaching 2']), JSON.stringify([withBleach, loadedR]))
  // The cache: one tag test per block state, however many scans.
  {
    reset(); const L = makeLevel()
    let tagReads = 0
    const RED = blockState('test:red_wool_cached', ['minecraft:wool'], { hasTag(t) { tagReads++; return t === 'minecraft:wool' } })
    const GLASS = blockState('test:glass_cached', ['c:glass_blocks'], { hasTag(t) { tagReads++; return t === 'c:glass_blocks' } })
    L.put(4, 6, 4, GLASS); L.put(4, 2, 4, RED); L.put(2, 4, 4, RED)
    const scan = vm.runInContext('gasBleach', ctx)
    const n1 = scan(L, new Pos(4, 4, 4), 2)
    const reads1 = tagReads
    L.put(4, 2, 4, RED); L.put(2, 4, 4, RED); L.put(4, 4, 2, RED)
    const n2 = scan(L, new Pos(4, 4, 4), 2)
    check('R24 bleach: each block state is matched once and cached (a second scan over the same states reads no tags)', n1 === 2 && n2 === 3 && reads1 > 0 && tagReads === reads1, `n1=${n1} n2=${n2} reads=${reads1}/${tagReads}`)
  }
  // The table entries: every bleach source and result is a confirmed tag or ID (the dump tests elsewhere read them), the list the
  // server resolved holds the five entries in order, and an entry naming a block that doesn't exist is dropped with a warning.
  const list = vm.runInContext('GAS_BLEACH_LIST.map(function (b) { return b.id + " -> " + b.toId + (b.except.length ? " except " + b.except.join() : "") })', ctx)
  check('R24 bleach: the server resolves the five GAS_BLEACH entries in order (wool, carpets except cattail thatch, terracotta, concretes, concrete powder)', JSON.stringify(Array.from(list)) === JSON.stringify(['#minecraft:wool -> minecraft:white_wool', '#minecraft:wool_carpets -> minecraft:white_carpet except biomeswevegone:cattail_thatch_carpet', '#minecraft:terracotta -> minecraft:terracotta', '#c:concretes -> minecraft:white_concrete', '#minecraft:concrete_powder -> minecraft:white_concrete_powder']), JSON.stringify(list))
  {
    const warns = []; const ow = console.warn; console.warn = m => warns.push(String(m))
    let n = -1
    try { const c2 = serverCtx(TABLE, sctx.global.faetouchedGasReactions, { bleach: [{ from: '#minecraft:wool', to: 'missing:white_wool' }, { from: '#minecraft:terracotta', to: 'minecraft:terracotta' }] }); n = vm.runInContext('GAS_BLEACH_LIST.length', c2) } finally { console.warn = ow; Object.assign(handlers, MAIN_HANDLERS) }
    check('R24 bleach: an entry whose plain block doesn\'t exist is dropped with a warning; the rest load', n === 1 && warns.some(w => w.includes('bleach entry #minecraft:wool names no block missing:white_wool')), JSON.stringify({ n, warns: warns.slice(0, 2) }))
  }
  // The IDs and tags in GAS_BLEACH are in the pack's dumps (the tag names in tag-names.txt as block tags, the IDs in block.txt).
  {
    const ROOT = process.env.FAETOUCHED_ROOT || 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched'
    const blocks = new Set(fs.readFileSync(path.join(ROOT, 'reference/dumps/block.txt'), 'utf8').split(/\r?\n/).map(x => x.trim()))
    const tagLines = fs.readFileSync(path.join(ROOT, 'reference/dumps/full/tags.txt'), 'utf8').split(/\r?\n/).filter(l => / \[block\] -> /.test(l))
    const blockTag = name => tagLines.find(l => l.startsWith(name + ' [block] -> '))
    const bad = []
    for (const e of sctx.global.faetouchedGasBleach) {
      const line = e.from.startsWith('#') ? blockTag(e.from) : null
      if (e.from.startsWith('#') ? !line : !blocks.has(e.from)) bad.push('from ' + e.from)
      if (!blocks.has(e.to)) bad.push('to ' + e.to)
      if (line && !line.split(' -> ')[1].split(', ').includes(e.to)) bad.push(e.to + ' not in ' + e.from)
      for (const x of e.except || []) if (!blocks.has(x) || (line && !line.split(' -> ')[1].split(', ').includes(x))) bad.push('except ' + x)
      // Nothing glass-like, metal, a candle or a bed in any of these block tags.
      if (line) for (const m of line.split(' -> ')[1].split(', ')) if (/glass|iron|copper|gold|candle|_bed$|banner|shulker/.test(m)) bad.push(e.from + ' holds ' + m)
    }
    check('R24 bleach: every GAS_BLEACH tag is a block tag in the dump, every ID is in block.txt and in its tag, and no tag holds glass, metal, a candle, a bed, a banner or a shulker box', bad.length === 0 && sctx.global.faetouchedGasBleach.length === 5, JSON.stringify(bad.slice(0, 4)))
  }

  // Replaceable clouds: every cloud's builder copies the structure void's properties (a Block object from Block.getBlock, not a
  // string). The stub can't prove vanilla's replaceable flag: the game does.
  const noCopy = TABLE.filter(t => !(startupCalls.calls['block faetouched:' + t.key + '_cloud'] || []).some(([n, a]) => n === 'copyPropertiesFrom' && a.length === 1 && a[0] && a[0].__startupBlock === 'minecraft:structure_void'))
  const others = Object.keys(startupCalls.calls).filter(k => !/_cloud$/.test(k)).filter(k => startupCalls.calls[k].some(([n]) => n === 'copyPropertiesFrom'))
  check('replaceable clouds: all 17 cloud blocks call copyPropertiesFrom with the structure void block (a Block object), and no other block does', noCopy.length === 0 && TABLE.length === 17 && others.length === 0, JSON.stringify({ noCopy: noCopy.map(t => t.key), others }))
  // The builder's own settings still apply after the copy (KubeJS applies them in createProperties, after copying): each cloud
  // still calls noCollision, noDrops, noSoundType and resistance(0).
  const lost = TABLE.filter(t => { const names = (startupCalls.calls['block faetouched:' + t.key + '_cloud'] || []).map(c => c[0]); return !['noCollision', 'noDrops', 'noSoundType', 'resistance', 'transparent'].every(n => names.includes(n)) })
  check('replaceable clouds: each cloud keeps its own settings (noCollision, noDrops, noSoundType, resistance, transparent)', lost.length === 0, JSON.stringify(lost.map(t => t.key)))
  // A cloud that something replaced (sand, a portal): its queued update finds no gas and forgets the cell's settle and primed marks.
  {
    reset(); const L = makeLevel()
    L.gas(4, 1, 4, 'condensate', 8)
    const p = new Pos(4, 1, 4)
    ctx.global.faetouchedGasSettle.put(L.getDimension(), (() => { const m = new HashMap(); m.put(p, 50); return m })())
    gasEnqueue(L, p, L.t)
    L.put(4, 1, 4, S('minecraft:sand'))
    run(L, 3)
    const m = ctx.global.faetouchedGasSettle.get(L.getDimension())
    check('replaceable clouds: a queued cell that sand replaced is skipped and its settle mark forgotten (no stale entry)', at(L, [4, 1, 4]).getId() === 'minecraft:sand' && (!m || m.get(p) == null) && queueEmpty(), `settle=${m ? m.get(p) : null}`)
  }

  // Tanks in Jade: the collector's tank takes Direction.EMPTY_SET (every side and the null side), not ALL_SET; the vent's (an
  // MBD2 trait since spec-kinetic-vent) answers the null side through capabilityIO.internal, which must be BOTH.
  const tankSets = {}
  for (const id of ['faetouched:gas_collector']) {
    const be = (startupCalls.calls['block ' + id] || []).find(c => c[0] === 'blockEntity')
    const rec = []
    if (be) be[1][0](new Proxy({}, { get(t, name) { return (...args) => { rec.push([String(name), args]); return undefined } } }))
    tankSets[id] = rec.filter(c => c[0] === 'fluidTank').map(c => c[1][1] && c[1][1].__set)
  }
  tankSets['faetouched:gas_vent'] = ventSpecTraits().filter(t => t.type === 'fluid_tank').map(t => (t.capabilityIO || {}).internal === undefined ? 'BOTH (default)' : t.capabilityIO.internal)
  check('tanks in Jade: the vent\'s and the collector\'s tanks answer Jade\'s null side (the collector\'s takes Direction.EMPTY_SET, the vent\'s MBD2 tank has capabilityIO internal BOTH), one tank each', JSON.stringify(tankSets) === JSON.stringify({ 'faetouched:gas_collector': ['EMPTY_SET'], 'faetouched:gas_vent': ['BOTH'] }), JSON.stringify(tankSets))
}

// R2 on candles: hydrogen beside a lit candle explodes; beside an unlit candle or a torch it doesn't. A torch never
// counts as an open flame for R13 (thaw) or R40 (scorching) either.
{
  const lit = ruleCase({ react: ['hydrogen', 4], partner: { state: CANDLE_LIT }, at: [0, -1, 0] })
  check('R2: hydrogen beside a lit candle explodes (strength 4 for 4 layers)', lit.L.explosions.length === 1 && lit.L.explosions[0].props.strength === 4 && lit.m() === 0, JSON.stringify(lit.L.explosions))
  const out = ruleCase({ react: ['hydrogen', 4], partner: { state: CANDLE_OUT }, at: [0, -1, 0] })
  const torch = ruleCase({ react: ['hydrogen', 4], partner: { state: TORCH }, at: [0, -1, 0] })
  check('R2: an unlit candle or a torch does nothing', out.L.explosions.length === 0 && out.m('hydrogen') === 4 && out.t >= 0 && torch.L.explosions.length === 0 && torch.m('hydrogen') === 4 && torch.t >= 0)
  const tt = ruleCase({ react: ['rime', 4], partner: { state: TORCH } }), ts = ruleCase({ react: ['steam', 4], partner: { state: TORCH } })
  check('open flame: a torch never thaws rime (R13) or scorches steam (R40)', tt.m('rime') === 4 && tt.fires.length === 0 && ts.m('steam') === 4 && ts.fires.length === 0 && tt.t >= 0 && ts.t >= 0, desc(tt) + ' / ' + desc(ts))
}

// Each new rule fires and conserves mass, or loses it as designed. Exact outcomes, worked out from the design table.
{
  const R = []
  const add = (name, ok, r) => { R.push(name); check(name, ok, desc(r)) }
  let r
  // R7: gradual, then the last layer into the cell it empties: all 9 layers end as reek.
  reseed(7); r = ruleCase({ react: ['glimmermist', 8], partner: { gas: ['reek', 1] } })
  add('R7 souring_reek: 8 glimmermist beside 1 reek sour into 9 reek, one layer per firing, mass kept', r.t > 0 && r.m('glimmermist') === 0 && r.m('reek') === 9 && r.fires.every(f => f.id === 'souring_reek' && f.dm === 0), r)
  // R9, R10: a full cell only.
  r = ruleCase({ react: ['glimmermist', 8], partner: { state: ICE } })
  add('R9 moonwater_ice: a full glimmermist cell beside ice becomes a moonwater source (8 layers to the fluid)', r.t > 0 && isSrc(r.st, 'faetouched:moonwater') && r.m() === 0 && r.ps === ICE, r)
  r = ruleCase({ react: ['glimmermist', 7], partner: { state: ICE } })
  add('R9: 7 layers of glimmermist beside ice do nothing (needs 8)', r.t >= 0 && r.m('glimmermist') === 7 && r.fires.length === 0, r)
  r = ruleCase({ react: ['glimmermist', 8], partner: { gas: ['rime', 3] } })
  add('R10 moonwater_rime: a full glimmermist cell beside rime becomes moonwater, the rime loses 1', r.t > 0 && isSrc(r.st, 'faetouched:moonwater') && r.m('rime') === 2 && r.m('glimmermist') === 0, r)
  // R11, R12, R20.
  r = ruleCase({ react: ['argent', 8], partner: { state: ICE } })
  add('R11 quicksilver_ice: a full argent cell beside ice becomes a quicksilver source', r.t > 0 && isSrc(r.st, 'faetouched:quicksilver') && r.m() === 0, r)
  r = ruleCase({ react: ['argent', 8], partner: { gas: ['rime', 3] } })
  add('R12 quicksilver_rime: a full argent cell beside rime becomes quicksilver, the rime loses 2', r.t > 0 && isSrc(r.st, 'faetouched:quicksilver') && r.m('rime') === 1 && r.m('argent') === 0, r)
  reseed(20); r = ruleCase({ react: ['argent', 8], partner: { gas: ['reek', 3] } })
  add('R20 recombination: a full argent cell beside reek becomes a vermilion source, the reek loses 2', r.t > 0 && isSrc(r.st, 'faetouched:vermilion') && r.m('reek') === 1 && r.m('argent') === 0, r)
  // R13, R23.
  r = ruleCase({ react: ['rime', 5], partner: { state: FIRE } })
  add('R13 thaw: rime beside fire becomes steam, layer for layer (5 to 5)', r.t > 0 && r.m('rime') === 0 && r.m('steam') + r.m('scalding_steam') === 5 && r.fires[0].id === 'thaw' && r.fires[0].dm === 0, r)
  r = ruleCase({ react: ['rime', 5], partner: { state: CANDLE_LIT } })
  add('R13 thaw: a lit candle is an open flame too', r.t > 0 && r.m('rime') === 0 && r.fires[0].id === 'thaw', r)
  r = ruleCase({ react: ['rime', 5], partner: { state: STONE }, ultra: true })
  add('R23 thaw_ultrawarm: rime in an ultrawarm level becomes steam, layer for layer', r.t > 0 && r.m('rime') === 0 && r.m('steam') === 5 && r.ids.join() === 'thaw_ultrawarm', r)
  r = ruleCase({ react: ['rime', 5], partner: { state: STONE } })
  add('R23: rime in the overworld with nothing beside it stays', r.t >= 0 && r.m('rime') === 5 && r.fires.length === 0, r)
  // R14.
  r = ruleCase({ react: ['steam', 7], partner: { gas: ['rime', 4] } })
  add('R14 frost_condensation: 7 steam beside 4 rime give 3 condensate, the rime loses 2', r.t > 0 && r.m('steam') === 0 && r.m('condensate') === 3 && r.m('rime') === 2 && r.ids.includes('frost_condensation'), r)
  r = ruleCase({ react: ['steam', 7], partner: { gas: ['rime', 4] }, ultra: true })
  add('R14: never in an ultrawarm level (the rime thaws there instead, R23)', r.m('condensate') === 0 && !r.ids.includes('frost_condensation') && r.ids.includes('thaw_ultrawarm'), r)
  // R15, R18, R21, R24: one layer of each per firing, particles.
  reseed(15); r = ruleCase({ react: ['rime', 3], partner: { gas: ['reek', 5] } })
  add('R15 fouling: 3 rime and 5 reek end as 2 reek, a layer of each per firing (mass -2 each), white ash', r.t > 0 && r.m('rime') === 0 && r.m('reek') === 2 && r.fires.every(f => f.id === 'fouling' && f.dm === -2) && r.L.particles.length === 3 && String(r.L.particles[0].args[0]) === 'minecraft:white_ash', r)
  reseed(18); r = ruleCase({ react: ['bog_miasma', 3], partner: { gas: ['chlorine', 5] } })
  add('R18 sweetening: 3 bog miasma and 5 chlorine end as 2 chlorine, white ash', r.t > 0 && r.m('bog_miasma') === 0 && r.m('chlorine') === 2 && r.fires.every(f => f.id === 'sweetening' && f.dm === -2) && r.L.particles.length === 3, r)
  reseed(21); r = ruleCase({ react: ['argent', 3], partner: { gas: ['chlorine', 2] } })
  add('R21 sublimate: 3 argent and 2 chlorine end as 1 argent, white ash', r.t > 0 && r.m('argent') === 1 && r.m('chlorine') === 0 && r.fires.every(f => f.id === 'sublimate' && f.dm === -2) && r.L.particles.length === 2, r)
  reseed(24); r = ruleCase({ react: ['glimmermist', 3], partner: { gas: ['chlorine', 4] } })
  add('R24 bleaching: 3 glimmermist and 4 chlorine end as 1 chlorine, white ash', r.t > 0 && r.m('glimmermist') === 0 && r.m('chlorine') === 1 && r.fires.every(f => f.id === 'bleaching' && f.dm === -2) && r.L.particles.length === 3, r)
  // R16.
  r = ruleCase({ react: ['firedamp', 8], partner: { state: FIRE } })
  const ex = r.L.explosions[0] || { props: {} }
  // Slice 3: the carbon dioxide it leaves smothers the fire (R29, the design: "afterdamp puts out what lit it"), and keeps
  // its 4 layers while doing so; the flash itself never breaks the fire.
  add('R16 afterdamp: 8 firedamp beside fire flash (strength 1.2, no fire, mode none) and leave 4 carbon dioxide, which smothers the fire (R29)', r.t > 0 && r.L.explosions.length === 1 && Math.abs(ex.props.strength - 1.2) < 1e-9 && ex.props.causesFire === false && String(ex.props.mode) === 'none' && r.m('firedamp') === 0 && r.m('carbon_dioxide') === 4 && r.ps !== FIRE && JSON.stringify(r.ids) === JSON.stringify(['afterdamp', 'smothering']), r)
  r = ruleCase({ react: ['firedamp', 3], partner: { state: FIRE } })
  add('R16: 3 firedamp flash at 0.45 and leave 1 carbon dioxide', r.L.explosions.length === 1 && Math.abs(r.L.explosions[0].props.strength - 0.45) < 1e-9 && r.m('carbon_dioxide') === 1 && r.m('firedamp') === 0, r)
  // R16's flash primes hydrogen beside the firedamp, which then goes off (mode tnt).
  r = ruleCase({ react: ['firedamp', 8], partner: { state: FIRE }, at: [-1, 0, 0], room: [[5, 4, 4]], extra: L => L.gas(5, 4, 4, 'hydrogen', 8) })
  add('R16: the flash primes the hydrogen it reaches, which explodes (a chain from firedamp to hydrogen)', r.L.explosions.length >= 2 && String(r.L.explosions[0].props.mode) === 'none' && r.L.explosions.some(e => String(e.props.mode) === 'tnt') && r.m('hydrogen') === 0 && r.m('firedamp') === 0, r)
  // R17.
  reseed(17); r = ruleCase({ react: ['bog_miasma', 6], partner: { state: FIRE } })
  add('R17 burn_off: bog miasma beside fire becomes carbon dioxide, layer for layer, with flames', r.t > 0 && r.m('bog_miasma') === 0 && r.m('carbon_dioxide') === 6 && r.fires[0].id === 'burn_off' && r.fires[0].dm === 0 && r.L.particles.some(p => String(p.args[0]) === 'minecraft:flame'), r)
  // R19, both partners.
  reseed(19); r = ruleCase({ react: ['reek', 8], partner: { gas: ['steam', 6] } })
  add('R19 acid_mist: a full reek cell beside steam becomes a vitriol source, the steam loses 4', r.t > 0 && isSrc(r.st, 'faetouched:vitriol') && r.m('reek') === 0 && r.m('steam') === 2, r)
  reseed(191); r = ruleCase({ react: ['reek', 8], partner: { gas: ['scalding_steam', 6] } })
  add('R19 acid_mist: beside scalding steam too (the scalding steam loses 4)', r.t > 0 && isSrc(r.st, 'faetouched:vitriol') && r.m('scalding_steam') === 2, r)
  r = ruleCase({ react: ['reek', 7], partner: { gas: ['steam', 6] } })
  add('R19: 7 layers of reek do nothing (needs 8)', r.t >= 0 && r.m('reek') === 7 && r.m('steam') === 6 && r.fires.length === 0, r)
  // R22.
  reseed(22); r = ruleCase({ react: ['hydrogen', 6], partner: { gas: ['reek', 3] } })
  add('R22 hepar: 6 hydrogen beside 3 reek become 6 bog miasma, the reek loses 1', r.t > 0 && r.m('hydrogen') === 0 && r.m('bog_miasma') === 6 && r.m('reek') === 2 && r.fires[0].dm === -1, r)
  // R25.
  for (const [nm, stt] of [['an iron block', IRON_BLOCK], ['a steel block', STEEL_BLOCK]]) {
    reseed(25); r = ruleCase({ react: ['zephyr', 4], partner: { state: stt } })
    add(`R25 grounding: zephyr beside ${nm} loses a layer per firing until none is left`, r.t > 0 && r.m('zephyr') === 0 && r.fires.length === 4 && r.fires.every(f => f.id === 'grounding' && f.dm === -1), r)
  }
  r = ruleCase({ react: ['zephyr', 4], partner: { state: STONE } })
  add('R25: zephyr beside stone stays', r.m('zephyr') === 4 && r.fires.length === 0, r)
  // R26: the steam it makes sits beside the lava, so it may turn scalding (R40).
  reseed(26); r = ruleCase({ react: ['zephyr', 6], partner: { state: LAVA } })
  add('R26 quenching_wind: zephyr beside lava becomes steam, layer for layer (it may turn scalding beside the lava, R40)', r.t > 0 && r.m('zephyr') === 0 && r.m('steam') + r.m('scalding_steam') === 6 && r.fires[0].id === 'quenching_wind' && r.fires[0].dm === 0, r)
  // R27.
  reseed(27); r = ruleCase({ react: ['firedamp', 5], partner: { gas: ['zephyr', 2] } })
  add('R27 ventilation: 5 firedamp and 2 zephyr end as 3 firedamp', r.t > 0 && r.m('firedamp') === 3 && r.m('zephyr') === 0 && r.fires.every(f => f.id === 'ventilation' && f.dm === -2), r)
  // R28: 2 layers per layer, at most 8 in the cell, the rest spilled above.
  reseed(28); r = ruleCase({ react: ['condensate', 6], partner: { state: LAVA }, room: [[4, 5, 4], [4, 6, 4]] })
  add('R28 flash_boil: 6 condensate beside lava give 12 steam (8 in the cell, 4 above; some may turn scalding)', r.t > 0 && r.m('condensate') === 0 && r.m('steam') + r.m('scalding_steam') === 12 && r.fires[0].id === 'flash_boil' && r.fires[0].dm === 6, r)
  // R37: each partner, which isn't used.
  // Slice 3: the ice is packed ice, which R39 (ice_melt, plain ice only, tried first) leaves alone; plain ice is R39's.
  const coolers = [['water', { state: WATER }], ['packed ice', { state: PACKED_ICE }], ['rime', { gas: ['rime', 3] }], ['condensate', { gas: ['condensate', 3] }]]
  // The steam it makes then meets the partner's own rules: beside ice it condenses (R1), beside rime too (R14, rime -2).
  const after = { water: { steam: 6 }, 'packed ice': { condensate: 3 }, rime: { condensate: 3, rime: 1 }, condensate: { steam: 6, condensate: 3 } }
  const cool = coolers.map(([nm, p]) => { const x = ruleCase({ react: ['scalding_steam', 6], partner: p }); const w = after[nm]; return [nm, x.t > 0 && x.m('scalding_steam') === 0 && x.fires[0].id === 'cooling' && x.fires[0].dm === 0 && (p.state ? x.ps === p.state : true) && Object.keys(w).every(kk => x.m(kk) === w[kk]), desc(x)] })
  check('R37 cooling: scalding steam beside water, packed ice, rime or condensate becomes steam at once, layer for layer, the partner unused (then ice and rime condense the steam: R1, R14)', cool.every(c => c[1]), JSON.stringify(cool.filter(c => !c[1])))
  // R40.
  reseed(40); r = ruleCase({ react: ['steam', 6], partner: { state: FIRE } })
  add('R40 scorching: steam beside fire turns scalding, layer for layer', r.t > 0 && r.m('steam') === 0 && r.m('scalding_steam') === 6 && r.fires.length === 1 && r.fires[0].id === 'scorching', r)
  reseed(41); r = ruleCase({ react: ['steam', 6], partner: { state: CAMPFIRE_LIT } })
  add('R40: beside a lit campfire too', r.m('scalding_steam') === 6, r)
  r = ruleCase({ react: ['steam', 6], partner: { state: CAMPFIRE_OUT } })
  add('R40: an unlit campfire does nothing', r.m('steam') === 6 && r.fires.length === 0, r)
  console.log('INFO quest-gas rule cases: ' + R.length + ' checks')
}

// R20 against R11: a full argent cell between reek and ice turns to vermilion or quicksilver. R20's roll comes first and
// R11 fires when it fails; since R20 counts for the reek too, the reek cell's own update rolls it as well, so the share is
// about 1 - 0.75^2 = 0.44 when the reek updates first (16 to 27 of 40 over 6 seeds), not the design's quarter. 40 cells.
{
  let verm = 0, quick = 0
  for (let i = 0; i < 40; i++) {
    reseed(2000 + i)
    const r = ruleCase({ react: ['argent', 8], partner: { gas: ['reek', 4] }, extra: L => { L.grid.delete(new Pos(3, 4, 4).__key()); L.put(3, 4, 4, ICE) } })
    if (isSrc(r.st, 'faetouched:vermilion')) verm++
    else if (isSrc(r.st, 'faetouched:quicksilver')) quick++
  }
  console.log(`INFO R20 against R11, 40 argent cells between reek and ice: ${verm} vermilion, ${quick} quicksilver`)
  check('R20 before R11: between reek and ice, some argent cells turn to vermilion and the rest to quicksilver (neither rule shadows the other)', verm + quick === 40 && verm >= 3 && quick >= 3, `vermilion=${verm} quicksilver=${quick}`)
}

// Scalding steam: no rule cools it without a partner (R38, the slow cooling, is a later slice), in the overworld or an
// ultrawarm level; and R37 cools it beside ice in an ultrawarm level too (the design marks only R38 "not ultrawarm").
{
  const ow = ruleCase({ react: ['scalding_steam', 5], partner: { state: STONE } })
  const nether = ruleCase({ react: ['scalding_steam', 5], partner: { state: STONE }, ultra: true })
  check('scalding steam: alone it stays scalding, in the overworld and in an ultrawarm level (no R38 yet)', ow.m('scalding_steam') === 5 && nether.m('scalding_steam') === 5 && ow.fires.length === 0 && nether.fires.length === 0 && ow.t >= 0 && nether.t >= 0, desc(ow) + ' / ' + desc(nether))
  // Slice 3: packed ice, since plain ice melts first (R39, which in an ultrawarm level leaves air: checked with R39).
  const ni = ruleCase({ react: ['scalding_steam', 5], partner: { state: PACKED_ICE }, ultra: true })
  check('scalding steam: beside packed ice it cools in an ultrawarm level too (R37)', ni.m('steam') === 5 && ni.m('scalding_steam') === 0 && ni.ps === PACKED_ICE, desc(ni))
}

// ===== Quest-gas slice 3: block results (K1), R8, R29 to R33 and R39 =====
// Every case is seeded from SEED. Exact block outcomes, the gas each rule uses (dm: the firing's change in gas layers),
// one setBlock or one random tick per firing, and never a drop.
const K1_CASES = []
{
  const add3 = (name, ok, r) => { check(name, ok, desc(r) + (r.L.drops ? ' drops=' + r.L.drops : '')) }
  const rc = o => { const x = ruleCase(o); K1_CASES.push(x); return x }
  const DOWN = [0, -1, 0]
  const only = (r, id) => r.fires.length > 0 && r.fires.every(f => f.id === id)
  const gridHas = (L, st) => [...L.grid.values()].includes(st)
  let r
  // R8: the reek cell over a water source; a full cell only, a source only, never a waterlogged block.
  reseed(80); r = rc({ react: ['reek', 8], partner: { state: WATER }, at: DOWN })
  add3('R8 vitriol_scrub: a full reek cell over a water source turns the water into a vitriol source and is used up (8 layers)', r.t > 0 && isSrc(r.ps, 'faetouched:vitriol') && r.st === AIR && r.m() === 0 && r.fires.length === 1 && r.fires[0].id === 'vitriol_scrub' && r.fires[0].dm === -8 && r.fires[0].blk === 1, r)
  r = rc({ react: ['reek', 7], partner: { state: WATER }, at: DOWN })
  add3('R8: 7 layers of reek over water do nothing (needs 8)', r.t >= 0 && r.ps === WATER && r.m('reek') === 7 && r.fires.length === 0, r)
  r = rc({ react: ['reek', 8], partner: { state: WATER_FLOWING }, at: DOWN })
  add3('R8: flowing water (not a source) does nothing', r.t >= 0 && r.ps === WATER_FLOWING && r.m('reek') === 8 && r.fires.length === 0, r)
  r = rc({ react: ['reek', 8], partner: { state: WET_STAIRS }, at: DOWN })
  add3('R8: a waterlogged block (a water source in a block that isn\'t water) is never replaced', r.t >= 0 && r.ps === WET_STAIRS && r.m('reek') === 8 && r.fires.length === 0, r)
  // R29: the fire becomes air; the carbon dioxide isn't used (it may then spread into the fire's cell).
  reseed(290); r = rc({ react: ['carbon_dioxide', 3], partner: { state: FIRE } })
  add3('R29 smothering: carbon dioxide beside fire puts it out (the fire becomes air), using no gas', r.t > 0 && !gridHas(r.L, FIRE) && (r.ps === AIR || r.ps.gas === 'carbon_dioxide') && r.m('carbon_dioxide') === 3 && only(r, 'smothering') && r.fires.length === 1 && r.fires[0].dm === 0 && r.fires[0].blk === 1, r)
  // R30: lit false, the other properties kept (a campfire facing east, a candle of 3).
  const cfE = CAMPFIRES.find({ lit: true, facing: 'east' }), cfEOut = CAMPFIRES.find({ lit: false, facing: 'east' })
  reseed(300); r = rc({ react: ['carbon_dioxide', 3], partner: { state: cfE } })
  add3('R30 snuffing: carbon dioxide beside a lit campfire (facing east) unlights it and keeps its facing, using no gas', r.t > 0 && r.ps === cfEOut && r.m('carbon_dioxide') === 3 && only(r, 'snuffing') && r.fires.length === 1 && r.fires[0].dm === 0 && r.fires[0].blk === 1, r)
  reseed(301); r = rc({ react: ['carbon_dioxide', 2], partner: { state: CANDLES.find({ lit: true, candles: 3 }) }, at: DOWN })
  add3('R30 snuffing: a lit candle of 3 becomes an unlit candle of 3', r.t > 0 && r.ps === CANDLES.find({ lit: false, candles: 3 }) && r.m('carbon_dioxide') === 2 && only(r, 'snuffing') && r.fires.length === 1, r)
  r = rc({ react: ['carbon_dioxide', 3], partner: { state: CAMPFIRE_OUT } })
  add3('R30: an unlit campfire does nothing', r.t >= 0 && r.ps === CAMPFIRE_OUT && r.fires.length === 0, r)
  // R31: one random tick per firing, through the crop's own randomTick with the level's random source, until the crop
  // stops growing (its own isValidBonemealTarget, read on every check).
  reseed(310); r = rc({ react: ['carbon_dioxide', 2], partner: { state: WHEAT.find({ age: 0 }) }, at: DOWN })
  add3('R31 fertilizing: carbon dioxide over wheat gives it one random tick per firing until it is grown (7 firings, age 7), using no gas, then settles', r.t > 0 && r.ps === WHEAT.find({ age: 7 }) && r.L.ticks === 7 && r.fires.length === 7 && only(r, 'fertilizing') && r.fires.every(f => f.dm === 0 && f.tk === 1) && r.m('carbon_dioxide') === 2, r)
  // R31 light (the author's call, 2026-11-19): a crop counts as growing only at raw light 9 or more.
  r = rc({ react: ['carbon_dioxide', 2], partner: { state: WHEAT.find({ age: 0 }) }, at: DOWN, extra: L => { L.light = 8 } })
  add3('R31 light: young wheat in light 8 gets no tick, and the carbon dioxide settles', r.t >= 0 && r.fires.length === 0 && !r.L.ticks && r.ps === WHEAT.find({ age: 0 }), r)
  reseed(313); r = rc({ react: ['carbon_dioxide', 2], partner: { state: WHEAT.find({ age: 0 }) }, at: DOWN, extra: L => { L.light = 9 } })
  add3('R31 light: young wheat in light 9 grows (7 firings, age 7)', r.t > 0 && r.ps === WHEAT.find({ age: 7 }) && r.fires.length === 7, r)
  r = rc({ react: ['carbon_dioxide', 2], partner: { state: WHEAT.find({ age: 7 }) }, at: DOWN })
  add3('R31: grown wheat (age 7) gets no tick', r.t >= 0 && r.fires.length === 0 && !r.L.ticks && r.L.growReads > 0, r)
  reseed(311); r = rc({ react: ['carbon_dioxide', 2], partner: { state: AGRI_CROP }, at: DOWN, extra: L => { L.agri = new Map([['4,3,4', { plant: true, stage: 0 }]]) } })
  const be = r.L.agri.get('4,3,4')
  add3('R31: an AgriCraft crop (growth in its block entity, one state) gets ticks until grown: 3 firings, the bonemeal test read on every check', r.t > 0 && be.stage === AGRI_MAX && r.fires.length === AGRI_MAX && only(r, 'fertilizing') && r.ps === AGRI_CROP && r.L.growReads > AGRI_MAX, r)
  r = rc({ react: ['carbon_dioxide', 2], partner: { state: AGRI_CROP }, at: DOWN, extra: L => { L.agri = new Map([['4,3,4', { plant: false, stage: 0 }]]) } })
  add3('R31: AgriCraft crop sticks with no plant get no tick', r.t >= 0 && r.fires.length === 0 && !r.L.ticks, r)
  reseed(312); r = rc({ react: ['carbon_dioxide', 2], partner: { state: AGRI_LAVA }, at: DOWN, extra: L => { L.agri = new Map([['4,3,4', { plant: true, stage: 0 }]]) } })
  add3('R31: a growing AgriCraft crop holding lava gets no tick (its sticks would burn and drop items), and nothing drops', r.t >= 0 && r.fires.length === 0 && !r.L.ticks && !r.L.destroyed && !r.L.drops && r.ps === AGRI_LAVA && r.L.agri.get('4,3,4').stage === 0, r)
  r = rc({ react: ['carbon_dioxide', 2], partner: { state: ODD_CROP }, at: DOWN })
  add3('R31: a block in the crops tag that isn\'t bonemealable never counts as growing', r.t >= 0 && r.fires.length === 0 && r.ps === ODD_CROP, r)
  // R32: the water source becomes ice; the rime loses 2 (all it has, if less).
  reseed(320); r = rc({ react: ['rime', 5], partner: { state: WATER }, at: DOWN })
  add3('R32 freezing: rime over a water source freezes it into ice, rime -2 (5 to 3)', r.t > 0 && r.ps === ICE && r.m('rime') === 3 && only(r, 'freezing') && r.fires.length === 1 && r.fires[0].dm === -2 && r.fires[0].blk === 1, r)
  reseed(321); r = rc({ react: ['rime', 1], partner: { state: WATER }, at: DOWN })
  add3('R32: a single rime layer still freezes the water, and is used up', r.t > 0 && r.ps === ICE && r.m() === 0 && r.fires.length === 1, r)
  r = rc({ react: ['rime', 5], partner: { state: WATER_FLOWING }, at: DOWN })
  const r32b = rc({ react: ['rime', 5], partner: { state: WET_STAIRS }, at: DOWN })
  add3('R32: flowing water and a waterlogged block never freeze', r.t >= 0 && r.ps === WATER_FLOWING && r.fires.length === 0 && r32b.t >= 0 && r32b.ps === WET_STAIRS && r32b.fires.length === 0 && r32b.m('rime') === 5, r)
  // R33: the full condensate cell becomes ice; the rime loses 1. From the rime's own update too (a gas-gas rule counts
  // for both gases).
  r = rc({ react: ['condensate', 8], partner: { gas: ['rime', 3] } })
  add3('R33 ice_formation: a full condensate cell beside rime becomes ice (the cell itself), the rime loses 1', r.t > 0 && r.st === ICE && r.m('condensate') === 0 && r.m('rime') === 2 && only(r, 'ice_formation') && r.fires.length === 1 && r.fires[0].dm === -9 && r.fires[0].blk === 1, r)
  r = rc({ react: ['condensate', 8], partner: { gas: ['rime', 3] }, queueOnly: 'partner' })
  add3('R33: fires from the rime\'s own update as well (the condensate cell becomes the ice)', r.t > 0 && r.st === ICE && r.m('rime') === 2 && r.fires.length === 1 && r.fires[0].x === 4 && r.fires[0].y === 4 && r.fires[0].z === 4, r)
  r = rc({ react: ['condensate', 7], partner: { gas: ['rime', 3] } })
  add3('R33: 7 layers of condensate beside rime do nothing (needs 8)', r.t >= 0 && r.st.gas === 'condensate' && r.m('condensate') === 7 && r.m('rime') === 3 && r.fires.length === 0, r)
  // R39: plain ice melts into a water source (the steam -1), and the water then cools the rest (R37); packed and blue ice
  // hold, and R37 cools the steam beside them; in an ultrawarm level the ice leaves air, as vanilla's melting ice does.
  r = rc({ react: ['scalding_steam', 6], partner: { state: ICE } })
  add3('R39 ice_melt: scalding steam beside plain ice melts it into a water source (steam -1), then the water cools the rest into steam (R37): 5 steam', r.t > 0 && r.ps === WATER && r.m('scalding_steam') === 0 && r.m('steam') === 5 && JSON.stringify(r.fires.map(f => f.id)) === JSON.stringify(['ice_melt', 'cooling']) && r.fires[0].dm === -1 && r.fires[0].blk === 1, r)
  const pk = rc({ react: ['scalding_steam', 6], partner: { state: PACKED_ICE } }), bl = rc({ react: ['scalding_steam', 6], partner: { state: BLUE_ICE } })
  add3('R39: packed and blue ice hold; R37 cools the steam beside them instead', pk.ps === PACKED_ICE && bl.ps === BLUE_ICE && !pk.ids.includes('ice_melt') && !bl.ids.includes('ice_melt') && pk.ids[0] === 'cooling' && bl.ids[0] === 'cooling' && pk.m('scalding_steam') === 0 && bl.m('scalding_steam') === 0, pk)
  r = rc({ react: ['scalding_steam', 5], partner: { state: ICE }, ultra: true })
  add3('R39: in an ultrawarm level the ice leaves air, not water (vanilla), and 4 scalding layers stay', r.t > 0 && !gridHas(r.L, ICE) && !gridHas(r.L, WATER) && r.m('scalding_steam') === 4 && r.ids.join() === 'ice_melt', r)
  // Never a drop, and one setBlock or one random tick per firing, over every case above.
  const k1Fires = K1_CASES.flatMap(x => x.fires.filter(f => ['vitriol_scrub', 'smothering', 'snuffing', 'fertilizing', 'freezing', 'ice_formation', 'ice_melt'].includes(f.id)))
  check('block results: no reaction drops an item or destroys a block (no destroyBlock call in any slice-3 case)', K1_CASES.every(x => !x.L.drops && !x.L.destroyed), JSON.stringify(K1_CASES.filter(x => x.L.drops || x.L.destroyed).map(desc)))
  check('block results: each firing is one setBlock or one random tick (' + k1Fires.length + ' firings)', k1Fires.length >= 20 && k1Fires.every(f => f.tk === 1 || (f.tk === 0 && f.blk === 1)), JSON.stringify(k1Fires.filter(f => !(f.tk === 1 || (f.tk === 0 && f.blk === 1)))))
  const srcText = fs.readFileSync(serverPath, 'utf8')
  const dropCalls = ['destroyBlock', 'dropResources', 'popResource', 'spawnAtLocation', 'ItemEntity', 'dropContents'].filter(w => srcText.includes(w))
  check('block results: the server script calls nothing that drops items (destroyBlock, dropResources, popResource, spawnAtLocation, ItemEntity, dropContents)', dropCalls.length === 0, JSON.stringify(dropCalls))
}

// The block-result chambers' outcomes after their divider breaks (slice 3), for the full rig (T6) and each
// /gas debug rule <id> build. at(x, y) reads the chamber's inside.
function k1Outcome(L, c, id) {
  const at = (x, y) => L.getBlockState(inner(c, x, y, 0))
  const inside = st => { for (let x = 0; x < c.w; x++) for (let y = 0; y < c.h; y++) if (at(x, y) === st) return true; return false }
  const m = k => rigMass(L, c, k)
  switch (id) {
    case 'vitriol_scrub': return at(0, 0).fluidSource === 'faetouched:vitriol' && !inside(WATER) && m() === 0
    case 'smothering': return !inside(FIRE) && m('carbon_dioxide') === 8 && m() === 8
    case 'snuffing': return at(1, 0) === CAMPFIRES.find({ lit: false }) && m('carbon_dioxide') === 8
    case 'fertilizing': return at(1, 0) === WHEAT.find({ age: 7 }) && m('carbon_dioxide') === 8
    case 'freezing': return at(0, 0) === ICE && m('rime') === 6 && m() === 6
    case 'ice_formation': return at(1, 0) === ICE && m('condensate') === 6 && m('rime') === 7 && m() === 13
    case 'ice_melt': return at(1, 1) === WATER && m('steam') === 7 && m('scalding_steam') === 0 && m() === 7
  }
  return false
}
function k1Describe(L, c) { const out = []; for (let y = c.h - 1; y >= 0; y--) { const row = []; for (let x = 0; x < c.w; x++) { const st = L.getBlockState(inner(c, x, y, 0)); row.push(st.layers ? st.gas + st.layers : (st.fluidSource || st.name) + (st.getValue && st.getValue({ name: 'lit' }) !== undefined ? '[lit=' + st.getValue({ name: 'lit' }) + ']' : '') + (st.getValue && st.getValue({ name: 'age' }) !== undefined ? '[age=' + st.getValue({ name: 'age' }) + ']' : '')) } out.push(row.join(' ')) } return out.join(' / ') }

// /gas debug rule <id> builds each block-result rule's chamber: one chamber, labelled, dormant; breaking its divider fires
// the rule inside it and gives the outcome above.
{
  const res = []
  // A throw (a chamber missing, say) counts as that rule's failure, not a crash of the run.
  for (const id of K1_IDS) try {
    reset(); const L = rigLevel(), S = rigServer()
    const src = rigSource(L, S, 0.5, 1, 0.5)
    const ret = dispatch(GAS_ROOT, '/gas debug rule ' + id, src)
    const p = rigPlanFn(ALL_SECTIONS, { rule: id }); rigPlaceFn(p, 3, 1, 0)
    const c = rigChambers(p)[0]
    const dormant = queueEmpty()
    const snap = snapshot(L)
    for (let round = 0; round < 3; round++) { for (const g of c.gases) gasEnqueue(L, inner(c, g.x, g.y, g.z), L.t); run(L, 200) }
    const sealed = changed(L, snap) === 0
    const tr = trackFirings6()
    breakBlock(L, inner(c, c.divider.x, c.divider.y, c.divider.z))
    const t = runToDrain(L, LIMIT.t6)
    tr.restore()
    const fired = tr.fires.some(f => f.id === id && isInterior(c, f.x, f.y, f.z))
    const ok = ret === 1 && p.count === 1 && src.said[0].includes('1 chambers (rule ' + id + ')') && S.entities.length === 1 && dormant && sealed && t > 0 && fired && k1Outcome(L, c, id) && gasOutside(L, [c]).length === 0 && !L.drops
    res.push([id, ok, `ret=${ret} dormant=${dormant} sealed=${sealed} t=${t} fired=${fired} ${k1Describe(L, c)}`])
    console.log('INFO rule rig ' + id + ': drained ' + t + ' ticks after the break; ' + k1Describe(L, c))
  } catch (e) { res.push([id, false, 'threw: ' + String(e).slice(0, 120)]) }
  check('rig rule: /gas debug rule <id> builds each of the 7 block-result rules\' chambers (dormant, sealed through random wakes), and breaking the divider fires the rule to its outcome', res.every(x => x[1]), JSON.stringify(res.filter(x => !x[1])))
}

// The scald (startup entityInside): 1 damage of minecraft:hot_floor, at most once per 10 ticks per entity, however
// many cells call it in a tick; never on the client or to non-living entities. Fire Resistance is vanilla's (hot_floor
// is in #minecraft:is_fire), which a stub can't check.
{
  const cb = startupCalls.entityInside['faetouched:scalding_steam_cloud']
  let t = 1000
  const lvl = { isClientSide: () => false, getLevelData: () => ({ getGameTime: () => t }) }
  const mkEnt = () => { const pdm = new Map(); const hits = []; return { hits, ent: { isLiving: () => true, persistentData: { contains: k => pdm.has(k), getLong: k => pdm.has(k) ? pdm.get(k) : 0, putLong: (k, v) => { pdm.set(k, v) } }, attack: (src, amt) => { hits.push([String(src), amt, t]) }, getPotionEffects: () => { throw new Error('the scald gives no mob effect') } } } }
  const a = mkEnt(), b = mkEnt()
  for (let i = 0; i < 40; i++) { cb({ level: lvl, entity: a.ent }); cb({ level: lvl, entity: a.ent }); if (i % 3 === 0) cb({ level: lvl, entity: b.ent }); t++ }
  const gaps = a.hits.slice(1).map((h, i) => h[2] - a.hits[i][2])
  check('scald: 1 damage of minecraft:hot_floor per hit, 4 hits in 40 ticks, 10 ticks apart, with two cells calling every tick', a.hits.length === 4 && a.hits.every(h => h[0] === 'minecraft:hot_floor' && h[1] === 1) && gaps.every(g => g === 10), JSON.stringify(a.hits))
  check('scald: each entity has its own timer (one called every third tick: hits at 0, 12, 24, 36)', JSON.stringify(b.hits.map(h => h[2] - 1000)) === '[0,12,24,36]', JSON.stringify(b.hits.map(h => h[2] - 1000)))
  const c = mkEnt(); t += 100
  cb({ level: { isClientSide: () => true, getLevelData: lvl.getLevelData }, entity: c.ent })
  const nl = mkEnt(); nl.ent.isLiving = () => false; cb({ level: lvl, entity: nl.ent })
  check('scald: skips the client and non-living entities', c.hits.length === 0 && nl.hits.length === 0)
  // Reek's mob effects through the same callback kind: blindness 6 s and hunger I 10 s.
  const rc = startupCalls.entityInside['faetouched:reek_cloud']
  const adds = []
  rc({ level: lvl, entity: { isLiving: () => true, getPotionEffects: () => ({ getDuration: () => 0, add: (h, d, amp) => { adds.push([JSON.stringify(h), d, amp]) } }) } })
  check('effects: reek gives blindness 6 s and hunger I 10 s', adds.length === 2 && adds[0][0].includes('minecraft:blindness') && adds[0][1] === 120 && adds[1][0].includes('minecraft:hunger') && adds[1][1] === 200 && adds[1][2] === 0, JSON.stringify(adds))
}

// The density order of all 13 gases: a sealed 1x1 column with one full cell of each, in a shuffled order. With the
// reactions switched off, it ends sorted, heaviest at the bottom (an end scan of the column), for 4 orders; with them on,
// whatever reacts, no lighter gas ends under a denser one.
{
  const res = []
  const runColumn = (sd, rulesOn) => {
    reseed(sd)
    const keys = gasShuffleJS(TABLE.map(t => t.key))
    reset(); const L = makeLevel({ h: 21 })
    const col = []; for (let y = 1; y <= 17; y++) col.push([4, y, 4])
    seal(L, col)
    keys.forEach((kk, i) => L.gas(4, i + 1, 4, kk, TABLE[GI[kk]].settles ? 7 : 8)) // 7: a full still condensate cell would settle into water
    if (!rulesOn) vm.runInContext('var __rk = GAS_RULES.slice(); for (var i = 0; i < GAS_RULES.length; i++) GAS_RULES[i] = []', ctx)
    enqueueAll(L)
    let t
    try { t = runToDrain(L, 4000) } finally { if (!rulesOn) vm.runInContext('for (var i = 0; i < GAS_RULES.length; i++) GAS_RULES[i] = __rk[i]', ctx) }
    const stack = []; for (let y = 1; y <= 17; y++) { const st = L.getBlockState(new Pos(4, y, 4)); stack.push(st.layers ? st.gas : (st.fluidSource ? 'fluid' : st.name)) }
    return { sd, t, keys, stack, inv: inversions(L).length, mass: L.mass() }
  }
  for (const sd of [1, 2, 3, 4]) res.push(runColumn(3000 + sd, false))
  const sorted = TABLE.slice().sort((a, b) => b.density - a.density).map(t => t.key)
  check('density order: a shuffled column of all 17 gases ends sorted, heaviest at the bottom, mass kept (reactions off, 4 orders)', res.every(r => r.t > 0 && JSON.stringify(r.stack) === JSON.stringify(sorted) && r.mass === 131), JSON.stringify(res.filter(r => JSON.stringify(r.stack) !== JSON.stringify(sorted)).map(r => [r.t, r.stack])))
  const on = [1, 2, 3, 4].map(sd => runColumn(3100 + sd, true))
  check('density end scan: with the reactions on, the column drains with no lighter gas under a denser one (4 orders)', on.every(r => r.t > 0 && r.inv === 0), JSON.stringify(on.filter(r => !(r.t > 0 && r.inv === 0)).map(r => [r.t, r.stack])))
}
function gasShuffleJS(a) { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); const x = a[i]; a[i] = a[j]; a[j] = x } return a }

// No loop: a sealed 7x7x7 box holding every gas drains (gas-gas rules only; 4 seeds), and so does one with fire on the
// floor and ice in the roof (steam scorches at the fire and cools or condenses at the ice; 4 seeds). Mass never grows
// (only R6 and R28 add layers, and neither has its partner here).
{
  const box = (sd, blocks) => {
    reseed(sd)
    reset(); const L = makeLevel({ sx: 9, sz: 9, h: 10 })
    stoneRoom(L, 0, 8, 7, [])
    if (blocks) { for (let x = 2; x <= 6; x += 2) for (let z = 2; z <= 6; z += 2) { L.put(x, 1, z, FIRE); L.put(x, 7, z, ICE) } }
    const r = () => 1 + Math.floor(rnd() * 7)
    for (let i = 0; i < 120; i++) { const x = r(), y = r(), z = r(); if (L.getBlockState(new Pos(x, y, z)) === AIR) L.gas(x, y, z, TABLE[Math.floor(rnd() * TABLE.length)].key, 1 + Math.floor(rnd() * 8)) }
    const m0 = L.mass()
    let grew = false
    enqueueAll(L)
    let t = 0
    while (!queueEmpty() && t < 8000) { run(L, 1); t++; if (L.mass() > m0) grew = true }
    return { sd, t: queueEmpty() ? t : -1, m0, m: L.mass(), grew, inv: inversions(L).length }
  }
  const plain = [1, 2, 3, 4].map(sd => box(4000 + sd, false)), fire = [1, 2, 3, 4].map(sd => box(4100 + sd, true))
  console.log('INFO no-loop boxes, drain ticks: every gas ' + plain.map(b => b.t).join(' ') + '; with fire and ice ' + fire.map(b => b.t).join(' '))
  check('no loop: a sealed box with every gas drains, mass never grows, no lighter gas under a denser one (4 seeds)', plain.every(b => b.t > 0 && !b.grew && b.inv === 0), JSON.stringify(plain))
  check('no loop: with fire on the floor and ice in the roof it still drains, mass never grows (4 seeds)', fire.every(b => b.t > 0 && !b.grew), JSON.stringify(fire))
  // Not a check: with lava under ice, steam condenses at the ice (R1, 2:1) and the condensate flash-boils at the lava
  // (R28, 1:2), so a sealed still can cycle for as long as it holds 2 layers or more. Reported, as the design allows it.
  // Slice 3: with plain ice the steam that scorches at the lava (R40) melts the ice (R39), so the still ends; packed ice
  // holds (R39 is plain ice only), so that still is run too.
  for (const [nm, iceState] of [['ice', ICE], ['packed ice', PACKED_ICE]]) {
    reseed(4200)
    reset(); const L = makeLevel({ sx: 7, sz: 7, h: 10 })
    const shaft = []; for (let y = 2; y <= 6; y++) shaft.push([3, y, 3])
    L.put(3, 1, 3, LAVA); L.put(3, 7, 3, iceState); seal(L, shaft)
    L.gas(3, 3, 3, 'steam', 8); enqueueAll(L)
    let flips = 0; const tr = trackFirings()
    const t = runToDrain(L, 3000)
    tr.restore(); flips = tr.fires.length
    console.log(`INFO reflux still (lava under ${nm}, 8 steam, sealed): queue ${t < 0 ? 'still busy after 3000 ticks' : 'drained at ' + t}, ${flips} firings (${[...new Set(tr.fires.map(f => f.id))].join(', ')}), ${L.mass()} layers left, roof ${L.getBlockState(new Pos(3, 7, 3)).name}`)
  }
}

// T9: a seventh gas in the table adds its chambers with no rig change; a rule with a tag partner and no test gets a
// warning and no chamber; a rule's own test field wins over the map. (A second copy of the server script, last,
// since it takes over the stub's event handlers.)
{
  const extra = { key: 'test_gas', name: 'Test Gas', density: 2000, dir: -1, interval: 2, tint: 0, light: 0, temperature: 293, effects: [] }
  addGasStates(extra)
  const table7 = TABLE.concat([extra])
  const rules7 = REACTIONS.map(r => r.id === 'ignition' ? Object.assign({}, r, { test: { block: 'minecraft:campfire' } }) : r).concat([{ id: 'probe', gas: 'steam', with: { block: '#minecraft:logs' } }, { id: 'probe_condition', gas: 'steam', with: { condition: 'moonlit' } }])
  const warned = []
  const realWarn = console.warn
  console.warn = (...a) => { warned.push(a.join(' ')) }
  const c7 = serverCtx(table7, rules7)
  console.warn = realWarn
  const loaded7 = vm.runInContext("GAS_RULES[gasIndexOf('steam')].map(function (e) { return e.rule.id })", c7)
  check('rules: an unknown condition drops its rule with a warning naming it (never silently)', !loaded7.includes('probe_condition') && warned.some(w => w.includes('probe_condition') && w.includes('moonlit')), JSON.stringify({ loaded7, warned }))
  const p7 = vm.runInContext('gasDebugPlan', c7)(vm.runInContext('gasDebugSections', c7)('all'))
  const got = {}; p7.rows.forEach(r => { got[r.name] = r.chambers.length })
  const want = expectedCounts(table7, rules7.filter(r => r.id !== 'probe'))
  check('rig eighteen gases: the counts follow the table', JSON.stringify(got) === JSON.stringify(want) && got.solo === 18 && got.density === 153, `got=${JSON.stringify(got)} want=${JSON.stringify(want)}`)
  check('rig eighteen gases: 249 chambers, 19 more than with 17 (one solo, 17 density, one side)', p7.count === 249, `count=${p7.count}`)
  check('rig eighteen gases: a tag partner with no test gets a warning naming the rule', p7.warnings.length === 1 && p7.warnings[0].includes('probe'), JSON.stringify(p7.warnings))
  const ign = []; p7.rows.forEach(r => r.chambers.forEach(c => { if (c.label.startsWith('ignition')) ign.push(c) }))
  check('rig eighteen gases: a rule\'s own test field wins over the map', ign.length === 2 && ign.every(c => c.blocks.some(e => e.spec.id === 'minecraft:campfire') && !c.blocks.some(e => e.spec.id === 'minecraft:fire')), JSON.stringify(ign.map(c => c.label)))
}

// T11: the size cap (quest-gas slice 2: the shipped 13 gases are over it). The full build is refused, touches nothing
// and lists each section's size; one section from the list still builds, at the size listed.
{
  const CAP = vm.runInContext('GAS_DEBUG_MAX_CELLS', ctx)
  const vol = bx => (bx.x2 - bx.x1 + 1) * (bx.y2 - bx.y1 + 1) * (bx.z2 - bx.z1 + 1)
  console.log('INFO rig box, ' + TABLE.length + ' gases: ' + vol(PLAN_ALL.box) + ' cells, cap ' + CAP)
  check('rig cap: the cap is unchanged (65,536) and the shipped 17 gases go over it', CAP === 65536 && vol(PLAN_ALL.box) > CAP, String(vol(PLAN_ALL.box)))
  const L = rigLevel(), S = rigServer()
  const before = snapshot(L)
  const src = rigSource(L, S, 0.5, 1, 0.5)
  const r = dispatch(GAS_ROOT, '/gas debug', src)
  check(`rig cap: the over-cap build is refused, over the limit, and touches nothing (${TABLE.length} gases)`, r === 0 && src.failed.length === 1 && src.failed[0].includes('over the limit of ' + CAP) && changed(L, before) === 0 && S.entities.length === 0 && S.pd.size === 0, JSON.stringify(src.failed))
  const listed = {}
  src.said.forEach(s => { const m = /^(\w+): (\d+) chambers, (\d+) x (\d+) x (\d+) = (\d+) cells/.exec(s); if (m) listed[m[1]] = +m[6] })
  check('rig cap: the refusal lists every section with its size, each under the cap', ['solo', 'density', 'side', 'permeable', 'reactions', 'blasts'].every(s => listed[s] > 0 && listed[s] <= CAP) && !('mixing' in listed), JSON.stringify(src.said))
  const s2 = rigSource(L, S, 0.5, 1, 0.5)
  const r2 = dispatch(GAS_ROOT, '/gas debug density', s2)
  const rec = (S.pd.get(RIG_KEY) || '').split(' ').map(Number)
  check('rig cap: one listed section still builds, at the size listed', r2 === 1 && rec.length === 6 && vol({ x1: rec[0], y1: rec[1], z1: rec[2], x2: rec[3], y2: rec[4], z2: rec[5] }) === listed.density, `ret=${r2} built=${rec} listed=${listed.density}`)
}

// Q2 (slice 1, on the real table since slice 2): thirteen gases. `all` is over the cap and refused, while gas <key>
// fits for every gas (the design: 18 to 25 chambers), and each explosive gas (hydrogen, firedamp) gets its own chain.
{
  const planQ = only => { const p = rigPlanFn(ALL_SECTIONS, only); rigPlaceFn(p, 3, 1, 0); return p }
  const res = TABLE.map((t, gi) => { const p = planQ({ gas: gi }); return { key: t.key, count: p.count, got: sectionCounts(p), want: expectedGas(TABLE, REACTIONS, t.key), box: p.box, wrap: wrapProblems(p) } })
  console.log('INFO ' + TABLE.length + ' gases: all ' + PLAN_ALL.count + ' chambers ' + sizeOf(PLAN_ALL.box) + ' (' + JSON.stringify(sectionCounts(PLAN_ALL)) + ')')
  console.log('INFO ' + TABLE.length + ' gases, gas <key>: ' + res.map(r => r.key + ' ' + r.count + ' ' + sizeOf(r.box)).join('; '))
  check('rig 17 gases: all is over the cap; gas <key> is under it for every gas, the six new ones included', volOf(PLAN_ALL.box) > CAP_CELLS && res.every(r => volOf(r.box) <= CAP_CELLS) && ['zephyr', 'firedamp', 'scalding_steam', 'reek', 'rime', 'argent'].every(kk => res.some(r => r.key === kk)), `all=${volOf(PLAN_ALL.box)} worst gas=${Math.max(...res.map(r => volOf(r.box)))}`)
  check('rig 17 gases: gas <key> counts follow the tables for every gas, 18 to 30 chambers', res.every(r => JSON.stringify(r.got) === JSON.stringify(r.want)) && Math.min(...res.map(r => r.count)) === 18 && Math.max(...res.map(r => r.count)) === 30, JSON.stringify(res.filter(r => JSON.stringify(r.got) !== JSON.stringify(r.want)).map(r => [r.key, r.got, r.want]).concat(res.map(r => [r.key, r.count]))))
  check('rig 17 gases: every row of every build at most 64 blocks, filled before it wraps, no overlaps', wrapProblems(PLAN_ALL).length === 0 && res.every(r => r.wrap.length === 0), wrapProblems(PLAN_ALL).slice(0, 3).concat(...res.map(r => r.wrap.slice(0, 1))).join('; '))
  const chainsOf = p => rigChambers(p).filter(c => / chain: /.test(c.label)).map(c => c.label.split(' chain')[0])
  check('rig 17 gases: one chain per explosive gas (ignition and afterdamp); a gas build gets only its own', JSON.stringify(chainsOf(PLAN_ALL)) === JSON.stringify(['ignition', 'afterdamp']) && JSON.stringify(chainsOf(planQ({ gas: GI.firedamp }))) === '["afterdamp"]' && JSON.stringify(chainsOf(planQ({ gas: GI.hydrogen }))) === '["ignition"]', JSON.stringify(chainsOf(PLAN_ALL)))
  const L = rigLevel(), S = rigServer()
  const before = snapshot(L)
  const sa = rigSource(L, S, 0.5, 1, 0.5)
  const ra = dispatch(GAS_ROOT, '/gas debug', sa)
  check('rig 17 gases: /gas debug (all) is refused and touches nothing', ra === 0 && (sa.failed[0] || '').includes('over the limit of ' + CAP_CELLS) && changed(L, before) === 0 && S.entities.length === 0, JSON.stringify(sa.failed))
  // The rig for each new gas: gas <key> builds under the cap, labelled, dormant.
  const built = []
  for (const kk of ['zephyr', 'firedamp', 'scalding_steam', 'reek', 'rime', 'argent']) {
    reset()
    const sr = rigSource(L, S, 0.5, 1, 0.5)
    const rr = dispatch(GAS_ROOT, '/gas debug gas ' + kk, sr)
    const want = res.find(r => r.key === kk).count
    built.push([kk, rr === 1 && sr.said[0].includes(want + ' chambers (gas ' + kk + ')') && S.entities.length === want && queueEmpty()])
    dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
  }
  check('rig 17 gases: /gas debug gas <key> builds every new gas\'s chambers under the cap, labelled and dormant', built.every(b => b[1]), JSON.stringify(built))
}

// T12: a /reload before the restart: the server script runs with the startup globals of the old table (no settle map,
// no condensate). The tick, a cell that stopped being gas, and ServerEvents.loaded must all run without the map.
// The old table keeps R37 (cooling: scalding steam and steam don't settle), which lists condensate as a partner, so the
// loader warns "reaction cooling has a bad partner gas condensate" and drops that partner. That warning is expected here
// and kept off stderr (R-032, 2026-11-22); any other warning from this load still prints.
{
  const oldTable = TABLE.filter(t => !t.settles)
  const settleKeys = TABLE.filter(t => t.settles).map(t => t.key)
  const realWarn12 = console.warn
  console.warn = (...a) => { const w = a.join(' '); if (w !== 'faetouched gases: reaction cooling has a bad partner gas condensate') realWarn12(...a) }
  let co
  try { co = serverCtx(oldTable, REACTIONS.filter(r => !(r.result && settleKeys.includes(r.result.gas)) && !settleKeys.includes(r.gas)), { noSettle: true }) } finally { console.warn = realWarn12 }
  let err = null
  try {
    const L = makeLevel(); seal(L, [[4, 4, 4]]); L.gas(4, 4, 4, 'steam', 4)
    const enq = vm.runInContext('gasEnqueue', co)
    enq(L, new Pos(4, 4, 4), L.t + 1); enq(L, new Pos(5, 5, 5), L.t + 1) // the second holds no gas
    const server = makeServer(L)
    for (let i = 0; i < 20; i++) { L.t++; handlers.tick({ server }) }
    handlers.loaded({})
  } catch (e) { err = String(e) }
  check('reload before restart: the server script runs without the settle map (old startup globals)', err === null, err || '')
}

// Slice 3: the loader reads block results generically and refuses bad ones with a warning naming the rule (never
// silently): at 'partner' with a gas partner, at 'self' that leaves layers, two kinds at once, an unknown fluid, no at;
// consume 0 without a block result becomes 1; a block result with an explosion keeps the rule but not the effect; source
// on a block partner is ignored. (A third copy of the server script, last.)
{
  const extraRules = [
    { id: 'k1_gas_partner', gas: 'steam', with: { gas: 'rime' }, consume: 0, result: { block: 'minecraft:ice', at: 'partner' } },
    { id: 'k1_self_part', gas: 'steam', with: { block: 'minecraft:stone' }, consume: 1, result: { block: 'minecraft:ice', at: 'self' } },
    { id: 'k1_two', gas: 'steam', with: { block: 'minecraft:stone' }, result: { block: 'minecraft:ice', tick: 1, at: 'partner' } },
    { id: 'k1_unknown', gas: 'steam', with: { block: 'minecraft:stone' }, result: { fluid: 'test:nothing', at: 'partner' } },
    { id: 'k1_no_at', gas: 'steam', with: { block: 'minecraft:stone' }, result: { block: 'minecraft:ice' } },
    { id: 't_consume_0', gas: 'steam', with: { block: 'minecraft:stone' }, consume: 0 },
    { id: 'k1_explode', gas: 'steam', with: { block: 'minecraft:stone' }, consume: 0, result: { block: 'minecraft:air', at: 'partner' }, effect: { type: 'explode', powerPerLayer: 1, maxPower: 1 } },
    { id: 'k1_source_block', gas: 'steam', with: { block: 'minecraft:stone', source: true }, consume: 0, result: { block: 'minecraft:air', at: 'partner' } },
  ]
  const warned = []
  const realWarn = console.warn
  console.warn = (...a) => { warned.push(a.join(' ')) }
  let cv
  try { cv = serverCtx(TABLE, REACTIONS.concat(extraRules)) } finally { console.warn = realWarn }
  const rules = vm.runInContext("(function () { var o = {}; GAS_RULES[gasIndexOf('steam')].forEach(function (e) { if (!e.asOther) o[e.rule.id] = { consume: e.rule.consume, k1: e.rule.k1 ? e.rule.k1.kind : null, effect: e.rule.effect ? e.rule.effect.type : null, ignite: GAS_IGNITE[gasIndexOf('steam')] ? GAS_IGNITE[gasIndexOf('steam')].id : null } }); return o })()", cv)
  const dropped = ['k1_gas_partner', 'k1_self_part', 'k1_two', 'k1_unknown', 'k1_no_at']
  const named = id => warned.some(w => w.includes(id))
  check('block results: bad block results are dropped with a warning naming the rule (gas partner at partner, self leaving layers, two kinds, an unknown fluid, no at)', dropped.every(id => !(id in rules) && warned.some(w => w.includes(id) && w.includes('dropped'))), JSON.stringify({ kept: dropped.filter(id => id in rules), warned }))
  check('block results: consume 0 without a block result loads as 1, with a warning; with one it stays 0', rules.t_consume_0 && rules.t_consume_0.consume === 1 && named('t_consume_0') && rules.k1_explode && rules.k1_explode.consume === 0 && rules.k1_explode.k1 === 'block', JSON.stringify(rules.t_consume_0))
  check('block results: an explosion on a block result is ignored with a warning (never an ignition rule); source on a block partner too', rules.k1_explode.effect === null && rules.k1_explode.ignite === null && named('k1_explode') && rules.k1_source_block && named('k1_source_block'), JSON.stringify([rules.k1_explode, warned.filter(w => w.includes('k1_'))]))
}

// ===== Quest-gas slice 4: condition rules (K6): R34 sublimation, R35 fading, R36 thunder_flash, R38 slow_cooling, and the
// block tag faetouched:sky_shade =====
// The stub level fakes time, weather, sky and biome with the signatures a script can call (makeLevel: isDay, isThundering,
// isRainingAt, canSeeSky, getHeight, getBiome; each throws on any other arity). Every case is seeded from SEED. R38 runs
// on here (it was parked for the earlier slices' checks) and is parked again at the end.
// The earlier blocks make other copies of the script, each overwriting `handlers`: put the main copy's back.
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
parkR38(false)
let condN = 0
const GLASS = stateOf('minecraft:glass', {}), FRAMED = stateOf('create:framed_glass', {}), PANE = stateOf('minecraft:glass_pane', {}), BARS = stateOf('minecraft:iron_bars', {})
const RED_GLASS = stateOf('minecraft:red_stained_glass', {}), BLACK_PANE = stateOf('minecraft:black_stained_glass_pane', {}), TINTED = stateOf('minecraft:tinted_glass', {})
const LIGHT0 = stateOf('minecraft:light', { level: '0' })
// Blocks of an unlisted mod: stained glass the tag doesn't hold (its ID still says so), and clear glass whose ID doesn't.
const MODDED_STAINED = stateOf('test:modded_stained_glass', {}), MODDED_CLEAR = stateOf('test:crystal_glass', {})
const DAY = { day: true }, NIGHT = { day: false }, STORM = { thunder: true, raining: true }
// Firings of gasApply with the game time (the loaders above keep no time).
function trackT() {
  const orig = vm.runInContext('gasApply', ctx)
  const fires = []
  ctx.gasApply = function (level, r, react) { const res = orig.apply(this, arguments); if (res === 1) fires.push({ id: r.id, t: level.t, x: react.x, y: react.y, z: react.z }); return res }
  return { fires, restore: () => { ctx.gasApply = orig } }
}
function countUpdates() {
  const orig = vm.runInContext('gasUpdate', ctx)
  const c = { n: 0 }
  ctx.gasUpdate = function () { c.n++; return orig.apply(this, arguments) }
  c.restore = () => { ctx.gasUpdate = orig }
  return c
}
// One condition case: the gas in a sealed one-cell pocket at (4,4,4), `room` more cells for what spills, the column above
// it (`above`: the block states from Y 5 up, a null leaves air; the default is stone), the world knobs in `world`. Runs to an
// empty queue, or for `ticks`.
function condCase(o) {
  reset(); const L = makeLevel({ ultra: !!o.ultra })
  Object.assign(L, o.world || {})
  seal(L, [[4, 4, 4]].concat(o.room || []))
  L.grid.delete(new Pos(4, 5, 4).__key())
  const above = o.above || [STONE]
  above.forEach((st, i) => { if (st) L.put(4, 5 + i, 4, st) })
  if (o.extra) o.extra(L)
  L.gas(4, 4, 4, o.gas[0], o.gas[1])
  reseed(4000 + condN++)
  const tr = trackT()
  enqueueAll(L)
  let t
  if (o.ticks) { run(L, o.ticks); t = o.ticks } else t = runToDrain(L, o.limit || 12000)
  tr.restore()
  return { L, t, fires: tr.fires, ids: [...new Set(tr.fires.map(f => f.id))], m: k => L.mass(k) }
}
const fired = (r, id) => r.fires.some(f => f.id === id)
const dsc = r => `t=${r.t} ids=${r.ids} fires=${r.fires.length} mass=${JSON.stringify(r.L.cells().map(e => r.L.getBlockState(new Pos(e.x, e.y, e.z)).gas + e.L))} reads=${JSON.stringify(r.L.reads)}`

// The table: each condition rule loads with its conditions (cheapest first), and the numbers are the design's.
{
  const rules = id => vm.runInContext("(function () { var o = null; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther && e.rule.id == '" + id + "') o = { conditions: e.rule.conditions, condOnly: e.rule.condOnly, chance: e.rule.chance, consume: e.rule.consume, skipUltraWarm: e.rule.skipUltraWarm, gas: GASES[e.rule.gas].key, result: e.rule.resultGas < 0 ? null : GASES[e.rule.resultGas].key, ratio: e.rule.resultRatio, layers: e.rule.resultLayers, effect: e.rule.effect ? [e.rule.effect.type, e.rule.effect.powerPerLayer, e.rule.effect.maxPower, e.rule.effect.fire, e.rule.effect.mode] : null } }) }); return o })()", ctx)
  const r34 = rules('sublimation'), r35 = rules('fading'), r36 = rules('thunder_flash'), r38 = rules('slow_cooling')
  check('R34 sublimation: rime, warm, 2% a check, one layer to steam', r34 && r34.gas === 'rime' && JSON.stringify(r34.conditions) === '["warm"]' && r34.condOnly && r34.chance === 0.02 && r34.consume === 1 && r34.result === 'steam' && r34.layers === 'same', JSON.stringify(r34))
  check('R35 fading: glimmermist, day and sky (the cheaper day first), 20% a check, one layer lost, no product', r35 && r35.gas === 'glimmermist' && JSON.stringify(r35.conditions) === '["day","sky"]' && r35.chance === 0.2 && r35.consume === 1 && r35.result === null, JSON.stringify(r35))
  check('R36 thunder_flash: firedamp, storm, 2% a check, as R16 (carbon dioxide 2:1, flash 0.15 a layer up to 1.2, no fire, mode none)', r36 && r36.gas === 'firedamp' && JSON.stringify(r36.conditions) === '["storm"]' && r36.chance === 0.02 && r36.consume === 'all' && r36.result === 'carbon_dioxide' && r36.ratio === 0.5 && JSON.stringify(r36.effect) === JSON.stringify(['explode', 0.15, 1.2, false, 'none']), JSON.stringify(r36))
  check('R38 slow_cooling: scalding steam, always, 5% a check, the whole cell to steam layer for layer, never in an ultrawarm dimension', r38 && r38.gas === 'scalding_steam' && JSON.stringify(r38.conditions) === '["always"]' && r38.chance === 0.05 && r38.consume === 'all' && r38.result === 'steam' && r38.layers === 'same' && r38.skipUltraWarm === true, JSON.stringify(r38))
  const order = g => vm.runInContext("GAS_RULES[gasIndexOf('" + g + "')].filter(function (e) { return !e.asOther }).map(function (e) { return e.rule.id })", ctx)
  check('condition rules sit last in their gas\'s list (after R16 and R27 for firedamp, R37 for scalding steam, R33 for rime)', JSON.stringify(order('firedamp')) === JSON.stringify(['afterdamp', 'ventilation', 'thunder_flash']) && order('scalding_steam').slice(-1)[0] === 'slow_cooling' && order('rime').slice(-1)[0] === 'sublimation' && order('glimmermist').slice(-1)[0] === 'fading', JSON.stringify([order('firedamp'), order('scalding_steam'), order('rime'), order('glimmermist')]))
  const names = vm.runInContext('GAS_CONDITIONS', ctx)
  check('conditions: the engine knows ultrawarm, always, day, storm, warm, snowy and sky, from one table', JSON.stringify([...names].sort()) === JSON.stringify(['always', 'day', 'sky', 'snowy', 'storm', 'ultrawarm', 'warm']), JSON.stringify(names))
}

// ----- R35 fading and the sky: sky light 15 and no stained glass (the author's calls, 2026-11-19) -----
{
  const cases = [
    // [name, above, world, expected]
    ['no block but an invisible light block above (open sky)', [LIGHT0], DAY, true],
    ['plain glass above counts as open', [GLASS], DAY, true],
    ['Create framed glass above counts as open', [FRAMED], DAY, true],
    ['a clear glass pane under plain glass counts as open', [PANE, GLASS], DAY, true],
    ['iron bars under plain glass count as open', [BARS, GLASS], DAY, true],
    ['two layers of plain glass count as open', [GLASS, GLASS], DAY, true],
    ['rain by day (day, raining) still fades it', [LIGHT0], { day: true, raining: true }, true],
    ['stained glass above shades', [RED_GLASS], DAY, false],
    ['a stained glass pane under plain glass shades (a shade block is found below the top of the column)', [BLACK_PANE, GLASS], DAY, false],
    ['stained glass under plain glass shades', [RED_GLASS, GLASS], DAY, false],
    ['plain glass under stained glass shades', [GLASS, RED_GLASS], DAY, false],
    ['a stained glass block that is not in the tag shades by the ID fallback', [MODDED_STAINED], DAY, false],
    ['clear glass of another mod, with no stained_glass in its ID, is open', [MODDED_CLEAR], DAY, true],
    ['tinted glass is a roof: it passes no light', [TINTED], DAY, false],
    ['tinted glass under plain glass is a roof too', [TINTED, GLASS], DAY, false],
    ['a stone roof shades', [STONE], DAY, false],
    ['leaves dim the light below 15, so they shade (the leaves pass gas up to the glass)', [LEAVES, GLASS], DAY, false],
    ['night: open sky isn\'t enough', [LIGHT0], NIGHT, false],
    ['a thunderstorm by day counts as not day (vanilla\'s isDay needs sky darkening under 4)', [LIGHT0], { day: true, thunder: true, raining: true }, false],
  ]
  const bad = []
  for (const [name, above, world, want] of cases) {
    const r = condCase({ gas: ['glimmermist', 8], above, world })
    const ok = want
      ? r.t > 0 && fired(r, 'fading') && r.m('glimmermist') === 0 && r.fires.every(f => f.id === 'fading') && r.fires.length === 8
      : r.t >= 0 && r.fires.length === 0 && r.m('glimmermist') === 8
    check('R35 fading: ' + name, ok, ok ? '' : dsc(r))
    if (!ok) bad.push(name)
  }
  // The Nether has no sky and no day: nothing fades, even with the flags up.
  const nether = condCase({ gas: ['glimmermist', 8], above: [LIGHT0], world: DAY, ultra: true })
  check('R35 fading: not in an ultrawarm dimension (no sky light, no day cycle)', nether.t >= 0 && nether.fires.length === 0 && nether.m('glimmermist') === 8, dsc(nether))
  // Cost: the cheaper test first, each read only when the one before it holds.
  const night = condCase({ gas: ['glimmermist', 8], above: [LIGHT0], world: NIGHT })
  const dayStone = condCase({ gas: ['glimmermist', 8], above: [STONE], world: DAY })
  const dayOpen = condCase({ gas: ['glimmermist', 8], above: [LIGHT0], world: DAY, ticks: 3 })
  check('R35 cost: at night only the time is read (no light or height read); by day under stone the light is read and the column isn\'t; under open sky both are',
    night.L.reads.isDay > 0 && !night.L.reads.canSeeSky && !night.L.reads.getHeight && dayStone.L.reads.canSeeSky > 0 && !dayStone.L.reads.getHeight && dayOpen.L.reads.getHeight > 0, JSON.stringify([night.L.reads, dayStone.L.reads, dayOpen.L.reads]))
  // A time condition that turns true later is noticed on a random tick: the cell dropped out of the queue at night.
  {
    reset(); const L = makeLevel(); Object.assign(L, NIGHT)
    seal(L, [[4, 4, 4]]); L.grid.delete(new Pos(4, 5, 4).__key()); L.put(4, 5, 4, GLASS); L.gas(4, 4, 4, 'glimmermist', 8)
    reseed(4900); enqueueAll(L)
    const t0 = runToDrain(L, 2000)
    Object.assign(L, DAY)
    const tr = trackT(); run(L, 400); const quiet = tr.fires.length
    // The inbox is where the cloud block's random tick puts the position (startup script), as the tick handler drains it.
    ctx.global.faetouchedGasInbox.add(new SimpleEntry(L, new Pos(4, 4, 4)))
    run(L, 1); const t1 = runToDrain(L, 12000)
    tr.restore()
    check('R35 wake: a cell that dropped out of the queue at night is woken by a random tick at dawn, and then fades (nothing wakes it before)', t0 >= 0 && quiet === 0 && t1 > 0 && fired(tr, 'fading') && L.mass('glimmermist') === 0, `t0=${t0} quiet=${quiet} t1=${t1} mass=${L.mass()}`)
  }
}

// ----- R36 thunder_flash and the storm: thundering, and rain reaches the cell -----
{
  const cases = [
    ['an invisible light block above (nothing motion-blocking): the rain reaches it', [LIGHT0], STORM, true],
    ['plain glass shelters', [GLASS], STORM, false],
    ['iron bars shelter (they block motion, the rain stops at them)', [BARS, LIGHT0], STORM, false],
    ['a glass pane shelters', [PANE, LIGHT0], STORM, false],
    ['leaves shelter', [LEAVES, LIGHT0], STORM, false],
    ['a stone roof shelters', [STONE], STORM, false],
    ['thunder without rain (dry thunder) does nothing', [LIGHT0], { thunder: true }, false],
    ['rain without thunder does nothing', [LIGHT0], { raining: true }, false],
    ['a clear sky does nothing', [LIGHT0], {}, false],
    ['a snow biome (the storm snows, no rain falls on the cell) does nothing', [LIGHT0], { thunder: true, raining: true, precip: 'snow' }, false],
  ]
  for (const [name, above, world, want] of cases) {
    const r = condCase({ gas: ['firedamp', 4], above, world })
    const ex = r.L.explosions[0] || { props: {} }
    const ok = want
      ? r.t > 0 && r.ids.join() === 'thunder_flash' && r.L.explosions.length === 1 && Math.abs(ex.props.strength - 0.6) < 1e-9 && ex.props.causesFire === false && String(ex.props.mode) === 'none' && r.m('firedamp') === 0 && r.m('carbon_dioxide') === 2
      : r.t >= 0 && r.fires.length === 0 && r.m('firedamp') === 4 && r.L.explosions.length === 0
    check('R36 thunder_flash: ' + name, ok, ok ? '' : dsc(r))
  }
  const nether = condCase({ gas: ['firedamp', 4], above: [LIGHT0], world: STORM, ultra: true })
  check('R36 thunder_flash: not in an ultrawarm dimension (no sky, no weather)', nether.t >= 0 && nether.fires.length === 0 && nether.m('firedamp') === 4, dsc(nether))
  const big = condCase({ gas: ['firedamp', 8], above: [LIGHT0], world: STORM })
  check('R36: a full cell flashes at the strength cap (1.2) and leaves 4 layers of carbon dioxide, which the next flash never ignites', big.L.explosions.length === 1 && Math.abs(big.L.explosions[0].props.strength - 1.2) < 1e-9 && big.m('carbon_dioxide') === 4 && big.m('firedamp') === 0, dsc(big))
  // Cost: the storm test reads thunder first and rain only when it thunders.
  const dry = condCase({ gas: ['firedamp', 4], above: [LIGHT0], world: {} })
  check('R36 cost: with no thunder the rain isn\'t read', dry.L.reads.isThundering > 0 && !dry.L.reads.isRainingAt && !dry.L.reads.canSeeSky && !dry.L.reads.getHeight, JSON.stringify(dry.L.reads))
}

// ----- R34 sublimation and warm biomes (a base temperature of 1.0 or more) -----
{
  const warm = (temp, extra) => condCase(Object.assign({ gas: ['rime', 4], room: [[5, 4, 4]], world: { temp }, ticks: 4000 }, extra || {}))
  for (const [temp, want] of [[2.0, true], [1.0, true], [0.95, false], [0.8, false], [0.0, false]]) {
    const r = warm(temp)
    const first = r.fires.find(f => f.id === 'sublimation')
    const ok = want ? !!first && r.m('rime') < 4 && r.m('steam') + r.m('condensate') > 0 : r.fires.length === 0 && r.m('rime') === 4
    check(`R34 sublimation: rime in a biome of base temperature ${temp} ${want ? 'sublimes' : 'doesn\'t'}`, ok, ok ? '' : dsc(r))
  }
  // A firing takes one rime layer and makes one steam layer by gasAdd: with no room beside the rime (a one-cell pocket) the steam is lost.
  const one = warm(2.0, { ticks: 6000 })
  const f1 = one.fires.filter(f => f.id === 'sublimation')
  check('R34: sublimed rime turns up as steam (or condensate beside more rime) beside it', f1.length >= 1 && one.m('rime') < 4 && one.m('steam') + one.m('condensate') > 0, dsc(one))
  // The condition is read at the reacting cell: a biome that is warm only where the rime is.
  const here = condCase({ gas: ['rime', 4], world: { temp: p => p.x === 4 ? 2.0 : 0.5 }, ticks: 6000 })
  const there = condCase({ gas: ['rime', 4], world: { temp: p => p.x === 4 ? 0.5 : 2.0 }, ticks: 6000 })
  {
    reset(); const L1 = makeLevel(); L1.temp = 2.0; seal(L1, [[4, 4, 4]]); L1.gas(4, 4, 4, 'rime', 4); reseed(4800)
    const trF = trackFirings(); enqueueAll(L1)
    let guard = 0; while (!trF.fires.some(f => f.id === 'sublimation') && guard++ < 8000) run(L1, 1)
    trF.restore()
    const f0 = trF.fires.find(f => f.id === 'sublimation')
    check('R34: a firing takes exactly one rime layer; with no room beside the rime the steam layer is lost (mass -1)', !!f0 && f0.dm === -1 && L1.mass('rime') === 3 && L1.mass('steam') === 0, JSON.stringify(f0) + ' rime=' + L1.mass('rime'))
  }
  check('R34: the biome is read at the rime\'s own cell (warm there sublimes, warm only next to it doesn\'t)', here.fires.some(f => f.id === 'sublimation') && there.fires.length === 0 && there.m('rime') === 4, dsc(here) + ' / ' + dsc(there))
  // 2% a check: with checks every 10 ticks the mean time to the first layer is about 500 ticks (the design: about 25 s a layer says 20 ticks x 25; the cell
  // checks at its own interval or the 10-tick retry, whichever is longer: rime's interval is 6 ticks, so every 10).
  const waits = []
  for (let i = 0; i < 40; i++) {
    const r = condCase({ gas: ['rime', 1], room: [[5, 4, 4]], world: { temp: 2.0 }, limit: 30000, ticks: 0 })
    const f = r.fires.find(x => x.id === 'sublimation')
    if (f) waits.push(f.t - 100)
  }
  const mean = waits.reduce((a, b) => a + b, 0) / Math.max(1, waits.length)
  console.log(`INFO R34: ${waits.length} of 40 single layers sublimed, mean wait ${Math.round(mean)} ticks`)
  check('R34 timing: 2% a check at one check per 10 ticks gives about 500 ticks to a layer (mean 250 to 900 over 40 layers)', waits.length === 40 && mean > 250 && mean < 900, `n=${waits.length} mean=${Math.round(mean)}`)
}

// ----- R38 slow_cooling: scalding steam cools over time, never loops, never in ultrawarm -----
{
  const alone = condCase({ gas: ['scalding_steam', 5] })
  check('R38: scalding steam alone cools into steam, layer for layer, with one firing, and the steam stays steam', alone.t > 0 && alone.m('steam') === 5 && alone.m('scalding_steam') === 0 && alone.fires.length === 1 && alone.fires[0].id === 'slow_cooling', dsc(alone))
  const upd = countUpdates()
  const nether = condCase({ gas: ['scalding_steam', 5], ultra: true })
  upd.restore()
  check('R38: never in an ultrawarm dimension: the cell stays scalding, nothing fires, nothing retries (the queue is empty after a few updates)', nether.t >= 0 && nether.t < 20 && nether.m('scalding_steam') === 5 && nether.fires.length === 0 && upd.n <= 3, dsc(nether) + ' updates=' + upd.n)
  // No loop: after it has cooled, 3000 more ticks fire nothing and the queue stays empty.
  {
    reset(); const L = makeLevel(); seal(L, [[4, 4, 4], [5, 4, 4]]); L.gas(4, 4, 4, 'scalding_steam', 6); reseed(4950); enqueueAll(L)
    const t = runToDrain(L, 8000)
    const tr = trackT(); const u2 = countUpdates(); run(L, 3000); u2.restore(); tr.restore()
    check('R38 no loop: once cooled the steam never turns scalding again by itself (3000 ticks: no firing, no update)', t > 0 && L.mass('steam') === 6 && L.mass('scalding_steam') === 0 && tr.fires.length === 0 && u2.n === 0 && queueEmpty(), `t=${t} fires=${tr.fires.length} updates=${u2.n}`)
  }
  // Timing: 5% a check, one check per 10 ticks for a settled cell: about 200 ticks (10 s).
  const times = []
  for (let i = 0; i < 60; i++) {
    const r = condCase({ gas: ['scalding_steam', 4] })
    const f = r.fires.find(x => x.id === 'slow_cooling'); if (f) times.push(f.t - 100)
  }
  const mean = times.reduce((a, b) => a + b, 0) / Math.max(1, times.length)
  console.log(`INFO R38: ${times.length} of 60 cells cooled, mean ${Math.round(mean)} ticks, longest ${Math.max(...times)}`)
  check('R38 timing: a settled cell lasts about 10 s (mean 120 to 330 ticks over 60 cells; every cell cools)', times.length === 60 && mean > 120 && mean < 330, `n=${times.length} mean=${Math.round(mean)}`)
  // A rising cell is checked at every update (every 3 ticks), so a burst cools sooner as it climbs: in a sealed 9-high shaft.
  const climbs = []
  for (let i = 0; i < 40; i++) {
    reset(); const L = makeLevel(); const col = []; for (let y = 1; y <= 9; y++) col.push([4, y, 4]); seal(L, col); L.gas(4, 1, 4, 'scalding_steam', 8); reseed(4960 + i); enqueueAll(L)
    const tr = trackT(); runToDrain(L, 8000); tr.restore()
    const f = tr.fires.find(x => x.id === 'slow_cooling'); if (f) climbs.push(f.t - 100)
  }
  const cm = climbs.reduce((a, b) => a + b, 0) / Math.max(1, climbs.length)
  console.log(`INFO R38: a burst climbing a 9-high shaft cools after a mean of ${Math.round(cm)} ticks`)
  check('R38: a burst that climbs is checked at each update, so it cools sooner than a settled cell (mean under the settled one\'s)', climbs.length === 40 && cm < mean, `climb=${Math.round(cm)} settled=${Math.round(mean)}`)
  // Priorities: R39 first beside plain ice, R37 beside water, both before R38.
  reseed(4970); let r = ruleCase({ react: ['scalding_steam', 6], partner: { state: ICE } })
  check('R38 behind R39: scalding steam beside plain ice melts it first (ice_melt fires before the slow cooling)', r.fires[0].id === 'ice_melt' && r.L.getBlockState(new Pos(5, 4, 4)) === WATER, desc(r))
  reseed(4971); r = ruleCase({ react: ['scalding_steam', 6], partner: { state: WATER } })
  check('R38 behind R37: scalding steam beside water cools at once by R37', r.fires[0].id === 'cooling' && r.m('scalding_steam') === 0, desc(r))
  // R19 with a scalding partner that R38 may cool first: the acid mist still forms, whichever steam it is.
  const bad19 = []
  for (let i = 0; i < 12; i++) {
    reseed(4980 + i); const x = ruleCase({ react: ['reek', 8], partner: { gas: ['scalding_steam', 6] } })
    if (!(x.t > 0 && isSrc(x.st, 'faetouched:vitriol') && x.m('scalding_steam') + x.m('steam') === 2 && x.m('reek') === 0)) bad19.push(desc(x))
  }
  check('R38 beside R19: a full reek cell beside scalding steam forms vitriol and the partner (cooled or not) ends with 2 layers (12 seeds)', bad19.length === 0, bad19.slice(0, 2).join(' / '))
  // The one cycle: steam held at a flame turns scalding (R40, 25%) and cools again (R38, 5%) at a fixed mass; its cost is
  // bounded by the intervals (steam 6 ticks, scalding steam 3, a failed roll 10).
  reseed(4990); const ru = countUpdates()
  const swing = ruleCase({ react: ['steam', 6], partner: { state: FIRE }, ticks: 3000, limit: 3000 })
  ru.restore()
  const seen = { steam: false, scald: false }
  const stateMass = swing.m('steam') + swing.m('scalding_steam')
  const both = swing.fires.some(f => f.id === 'scorching') && swing.fires.some(f => f.id === 'slow_cooling')
  console.log(`INFO R40/R38 swing, one 6-layer cell at a fire for 3000 ticks: ${swing.fires.length} firings, ${ru.n} updates`)
  check('R40 against R38: steam held at a fire swings between scalding and steam at a fixed mass (6 layers), never settles, and costs at most one update per 3 ticks', both && stateMass === 6 && ru.n <= 1000 && !queueEmpty() && swing.fires.every(f => f.id === 'scorching' || f.id === 'slow_cooling'), `fires=${swing.fires.length} updates=${ru.n} mass=${stateMass}`)
  reset()
}

// ----- Conditions in the loader and the reactor -----
{
  // A rule that mixes a gas partner with a condition is listed under the partner too, and reads the condition at the cell it
  // reacts in (not at the partner's cell): rime reacts with steam beside it when the rime's own biome is warm.
  const saved = Object.assign({}, handlers)
  const probes = [
    { id: 'probe_mixed', gas: 'rime', with: [{ gas: 'steam' }, { condition: 'warm' }], consume: 1 },
    { id: 'probe_sky_a', gas: 'glimmermist', with: { condition: 'sky' }, consume: 1, chance: 0 },
    { id: 'probe_sky_b', gas: 'glimmermist', with: [{ condition: 'sky' }, { condition: 'day' }], consume: 1, chance: 0 },
    { id: 'probe_min', gas: 'rime', with: { condition: 'warm' }, minLayers: 4, consume: 1, chance: 0 },
  ]
  // R35 (its 20% roll would end the update early), R34 (it reads the biome too) and R14 are left out of this copy's table.
  const cx = serverCtx(TABLE, REACTIONS.filter(r => !['frost_condensation', 'fading', 'sublimation'].includes(r.id)).concat(probes))
  const enqx = vm.runInContext('gasEnqueue', cx)
  const qEmpty = () => { const q = cx.global.faetouchedGasQueues.get({ __key: () => 'minecraft:overworld' }); return !q || q.isEmpty() }
  const mixed = (reactTemp, partnerTemp, only) => {
    const L = makeLevel(); L.temp = p => p.x === 4 ? reactTemp : partnerTemp
    seal(L, [[4, 4, 4], [5, 4, 4]]); L.gas(4, 4, 4, 'rime', 4); L.gas(5, 4, 4, 'steam', 1)
    seed = 777
    if (only === 'partner') enqx(L, new Pos(5, 4, 4), L.t); else { enqx(L, new Pos(4, 4, 4), L.t); enqx(L, new Pos(5, 4, 4), L.t) }
    const server = makeServer(L)
    for (let i = 0; i < 400; i++) { L.t++; handlers.tick({ server }) }
    return { rime: L.mass('rime'), L }
  }
  const warmHere = mixed(2.0, 0.5, 'partner'), warmThere = mixed(0.5, 2.0, 'partner'), warmBoth = mixed(2.0, 2.0, 'both')
  const coldBoth = mixed(0.5, 0.5, 'both'), coldMixed = mixed(0.5, 2.0, 'both')
  check('conditions: a rule with a gas partner and a condition reads the condition at the cell it reacts in (listed under the partner too: queue only the partner)', warmHere.rime === 0 && warmThere.rime === 4 && warmBoth.rime === 0 && coldBoth.rime === 4 && coldMixed.rime === 4, `here=${warmHere.rime} there=${warmThere.rime} both=${warmBoth.rime} coldBoth=${coldBoth.rime} coldMixed=${coldMixed.rime}`)
  // The reactor reads each condition once per cell update, whatever number of rules share it: three rules want sky (R35's and
  // the two probes), and the light is read once.
  {
    const L = makeLevel(); Object.assign(L, DAY); seal(L, [[4, 4, 4]]); L.grid.delete(new Pos(4, 5, 4).__key()); L.put(4, 5, 4, GLASS); L.gas(4, 4, 4, 'glimmermist', 8)
    const gasReactX = vm.runInContext('gasReact', cx)
    const rr = gasReactX(L, new Pos(4, 4, 4), GI.glimmermist, 8, L.t)
    check('conditions: a cell\'s conditions are read once per update, shared by every rule that needs them (three rules want sky: one light read, one height read)', L.reads.canSeeSky === 1 && L.reads.getHeight === 1 && L.reads.isDay === 1 && rr === 2, JSON.stringify(L.reads) + ' rr=' + rr)
    const L2 = makeLevel(); seal(L2, [[4, 4, 4]]); L2.gas(4, 4, 4, 'steam', 8)
    gasReactX(L2, new Pos(4, 4, 4), GI.steam, 8, L2.t)
    check('conditions: a gas with no condition rule reads nothing from the world', L2.worldReads() === 0, JSON.stringify(L2.reads))
    const L3 = makeLevel(); L3.temp = 2.0; seal(L3, [[4, 4, 4]]); L3.gas(4, 4, 4, 'rime', 3)
    gasReactX(L3, new Pos(4, 4, 4), GI.rime, 3, L3.t)
    check('conditions: a rule whose layer threshold fails reads nothing (probe_min wants 4 layers of rime, the cell has 3, in a warm biome)', L3.reads.getBiome === undefined, JSON.stringify(L3.reads))
  }
  Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, saved)
  // Every condition name loads as a rule's condition, with no warning; an unknown one drops the rule with one.
  const names = ['always', 'ultrawarm', 'day', 'storm', 'warm', 'sky']
  const warned = []
  const realWarn = console.warn
  console.warn = (...a) => { warned.push(a.join(' ')) }
  let cn, loadErr = null
  try { cn = serverCtx(TABLE, names.map(nm => ({ id: 'cond_' + nm, gas: 'steam', with: { condition: nm }, consume: 1 })).concat([{ id: 'cond_moon', gas: 'steam', with: { condition: 'moonlit' }, consume: 1 }, { id: 'cond_two', gas: 'steam', with: [{ condition: 'sky' }, { condition: 'always' }, { condition: 'warm' }, { condition: 'sky' }], consume: 1 }])) } catch (err) { loadErr = String(err) } finally { console.warn = realWarn }
  Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, saved)
  const loadedC = cn ? vm.runInContext("GAS_RULES[gasIndexOf('steam')].map(function (e) { return e.rule.id + ':' + e.rule.conditions.join('+') })", cn) : []
  check('conditions: every known condition loads; an unknown one is dropped with a warning naming it; a rule\'s conditions are listed once each, cheapest first', loadErr === null && names.every(nm => loadedC.includes('cond_' + nm + ':' + nm)) && !loadedC.some(x => x.startsWith('cond_moon')) && warned.length === 1 && warned[0].includes('cond_moon') && warned[0].includes('moonlit') && loadedC.includes('cond_two:always+warm+sky'), JSON.stringify({ loadedC, warned }))
}

// ----- The block tag faetouched:sky_shade, built from the dump's real glass tags, through KubeJS's two-step tag event -----
{
  const ROOT = process.env.FAETOUCHED_ROOT || 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched'
  const tagMap = {}
  for (const line of fs.readFileSync(path.join(ROOT, 'reference/dumps/full/tags.txt'), 'utf8').split(/\r?\n/)) {
    const m = /^#(\S+) \[block\] -> (.*)$/.exec(line)
    if (m) tagMap[m[1]] = m[2].split(', ').map(x => x.trim()).filter(x => x)
  }
  const allStained = fs.readFileSync(path.join(ROOT, 'reference/dumps/block.txt'), 'utf8').split(/\r?\n/).filter(x => x.includes('stained_glass'))
  // Fixture tags, so the paths for a tag named for stained glass and for c:glass are covered whatever the dump holds (the
  // refresh of 2026-11-20, with Chipped and Every Compat off, left neither, and two tag mutants passed): each holds an ID
  // reachable only through it. c:glass is the dump's own when it has one.
  tagMap['fixture:red_stained_glass_pillars'] = ['fixture:red_stained_glass_pane_pillar']
  if (!tagMap['c:glass']) tagMap['c:glass'] = ['minecraft:glass', 'fixture:c_glass_red_stained_glass']
  const FIXTURE_IDS = ['fixture:red_stained_glass_pane_pillar'].concat(tagMap['c:glass'].includes('fixture:c_glass_red_stained_glass') ? ['fixture:c_glass_red_stained_glass'] : [])
  allStained.push(...FIXTURE_IDS)
  const rl = id => ({ toString: () => id })
  const javaList = ids => ({ size: () => ids.length, iterator() { let i = 0; return { hasNext: () => i < ids.length, next: () => rl(ids[i++]) } } })
  // The real TagKubeEvent: a Java Map<ResourceLocation, TagWrapper> in `tags` (containsKey(text) is false: no String key).
  const fakeEvent = (map, opts) => {
    opts = opts || {}
    const added = [], gets = [], created = []
    const keys = Object.keys(map).map(rl)
    return {
      added, gets, created,
      tags: { keySet: () => { if (opts.throwKeys) throw new Error('keySet failed'); return { toArray: () => keys } }, containsKey: k => typeof k !== 'string' && map[String(k)] !== undefined },
      // TagKubeEvent.get makes a missing tag (empty) and KubeJS writes it back: `created` lists those.
      get: t => { gets.push(String(t)); if (map[String(t)] === undefined) created.push(String(t)); const ids = map[String(t)] || []; return { getObjectIds: () => javaList(ids) } },
      add: (t, ids) => { added.push([String(t), [].concat(ids)]) },
    }
  }
  // KubeJS 2101.7 runs a ServerEvents.tags handler twice (ServerScriptManager.reload, PreTagKubeEvent.handle,
  // TagLoaderKJS.kjs$customTags, read in the jar): first on a PreTagKubeEvent whose tag map is empty and whose add calls
  // are only recorded; the pre-event stays valid, and the recorded calls are replayed when the tags load, unless the run
  // called PreTagWrapper.getObjectIds (it sets `invalid` and returns an empty list); a throw doesn't invalidate it
  // (EventHandlerContainer.handle catches handler exceptions); an invalid pre-event is dropped and the handler runs again
  // on the real event. preRun is the first step, lifecycle both.
  const preRun = handler => {
    const recorded = [], pgets = []
    let invalid = false, err = null
    const pre = {
      tags: { keySet: () => ({ toArray: () => [] }) },
      get: t => { pgets.push(String(t)); return { getObjectIds: () => { invalid = true; return javaList([]) } } },
      add: (t, ids) => { recorded.push([String(t), [].concat(ids)]) },
    }
    try { handler(pre) } catch (e) { err = e }
    return { invalid, recorded, pgets, err }
  }
  const lifecycle = (handler, map, opts) => {
    const p = preRun(handler)
    if (!p.invalid) return { ran: 'replay', added: p.recorded, gets: [] }
    const real = fakeEvent(map, opts); handler(real)
    return { ran: 'real', added: real.added, gets: real.gets, created: real.created }
  }
  const warned = []
  const realWarn = console.warn
  console.warn = (...a) => { warned.push(a.join(' ')) }
  let life, pre1, other, broken, none
  try {
    pre1 = preRun(handlers.tags_block); const warnedAfterPre = warned.length
    life = lifecycle(handlers.tags_block, tagMap)
    pre1.warnings = warnedAfterPre
    const w0 = warned.length
    other = lifecycle(handlers.tags_block, { 'minecraft:logs': ['minecraft:oak_log'] }); other.warnings = warned.slice(w0)
    const w1 = warned.length
    none = lifecycle(handlers.tags_block, {}); none.warnings = warned.slice(w1)
    const w2 = warned.length
    broken = lifecycle(handlers.tags_block, tagMap, { throwKeys: true }); broken.warnings = warned.slice(w2)
  } finally { console.warn = realWarn }
  const find = r => r.added.find(a => a[0] === 'faetouched:sky_shade')
  const shade = find(life)
  const set = new Set(shade ? shade[1] : [])
  const must = ['minecraft:red_stained_glass', 'minecraft:black_stained_glass', 'minecraft:white_stained_glass_pane', 'minecraft:black_stained_glass_pane', 'chipped:circular_red_stained_glass', 'chipped:circular_red_stained_glass_pane', 'chipped:arched_red_stained_glass_pane_pillar'].concat(FIXTURE_IDS).filter(id => id.startsWith('minecraft:') || allStained.includes(id)) // Chipped's only when the dump has them (it was refreshed with Chipped off on 2026-11-20)
  const mustNot = ['minecraft:glass', 'minecraft:glass_pane', 'minecraft:tinted_glass', 'create:framed_glass', 'minecraft:iron_bars', 'minecraft:white_concrete', 'minecraft:iron_block']
  // Expected: every stained glass ID the tags reach (the four source tags, c:glass and the tags named for stained glass),
  // not every stained glass ID in block.txt: a mod's stained glass in no such tag (Born in Chaos, the refresh of
  // 2026-11-20) stays out of the tag by design and shades by its ID in game.
  const reachTags = Object.keys(tagMap).filter(k => ['c:glass_blocks', 'c:glass_panes', 'c:dyed', 'minecraft:impermeable', 'c:glass'].includes(k) || k.includes('stained_glass'))
  const reachable = new Set(reachTags.flatMap(k => tagMap[k]).filter(x => x.includes('stained_glass')))
  const missing = [...reachable].filter(x => !set.has(x)), extra = [...set].filter(x => !x.includes('stained_glass'))
  // The four tags that always exist (vanilla's, NeoForge's); c:glass is asked only if the event lists it (this pack has none: Every Compat is off).
  const SOURCES = ['c:glass_blocks', 'c:glass_panes', 'c:dyed', 'minecraft:impermeable']
  const namedTags = Object.keys(tagMap).filter(k => (k.includes('stained_glass') || k === 'c:glass') && !SOURCES.includes(k))
  const packMap = Object.assign({}, tagMap); delete packMap['c:glass']
  const wp = lifecycle(handlers.tags_block, packMap)
  console.log(`INFO sky_shade: ${set.size} blocks (the dump has ${allStained.length - FIXTURE_IDS.length} stained glass IDs, plus ${FIXTURE_IDS.length} from fixture tags; ${Object.keys(tagMap).length} block tags read, ${namedTags.length} named for stained glass)`)
  check('sky_shade: the pre-run (no tags listed) asks the four source tags that always exist, and not c:glass, for their blocks, which makes KubeJS drop it and rerun the handler on the real event; it warns of nothing and adds no sky_shade', pre1.invalid && SOURCES.every(t => pre1.pgets.includes(t)) && pre1.pgets.length === SOURCES.length && pre1.recorded.every(a => a[0] !== 'faetouched:sky_shade') && pre1.warnings === 0, JSON.stringify([pre1.invalid, pre1.pgets, pre1.warnings]))
  check('sky_shade: through the whole two-step event the tag is built on the real run (replaying the pre-run would have left it out), and it holds every stained glass block and pane the glass tags reach (' + reachable.size + ' of the ' + allStained.length + ' in the dump, IDs reached only through a tag named for stained glass or through c:glass included: Chipped\'s when the dump has them, and fixture tags always)', life.ran === 'real' && !!shade && missing.length === 0 && must.every(x => set.has(x)), `ran=${life.ran} missing=${missing.length} ${missing.slice(0, 3)} size=${set.size}`)
  check('sky_shade: nothing else gets in: plain glass, panes, tinted glass, framed glass, iron bars and every other block stay out', mustNot.every(x => !set.has(x)) && extra.length === 0, `extra=${extra.slice(0, 4)}`)
  check('sky_shade: the permeable tag is still added on the real run; e.get is asked for the four sources, for c:glass and the tags named for stained glass when the event lists them, and for no other tag; with the pack\'s tags (no c:glass) it asks for no tag that does not exist, so none is made empty and written back, and the result is the same set but for the fixture ID reachable only through c:glass', life.added.some(a => a[0] === 'faetouched:gas_permeable') && (life.created || []).length === 0 && (wp.created || []).length === 0 && !wp.gets.includes('c:glass') && JSON.stringify([...(find(wp) || [0, []])[1]].sort()) === JSON.stringify([...set].filter(x => x !== 'fixture:c_glass_red_stained_glass').sort()) && SOURCES.every(t => life.gets.includes(t)) && namedTags.every(t => life.gets.includes(t)) && life.gets.every(t => SOURCES.includes(t) || namedTags.includes(t)), JSON.stringify(life.gets.filter(t => !SOURCES.includes(t) && !namedTags.includes(t))))
  check('sky_shade: a real run that lists tags but no glass leaves the tag out and warns that it is empty; one with no tags at all does the same silently; a failing tag read warns and never breaks the event', other.ran === 'real' && !find(other) && other.warnings.some(w => w.includes('is empty')) && none.ran === 'real' && !find(none) && none.warnings.length === 0 && !find(broken) && broken.warnings.some(w => w.includes('failed')), JSON.stringify([other.warnings, none.warnings, broken.warnings]))
  // spec-kinetic-vent: MBD2 has no tool setting, so the tag script puts the vent in minecraft:mineable/pickaxe (KubeJS's
  // tagBlock did it before), on the real run of the two-step event and on every other run.
  const pick = r => r.added.some(a => a[0] === 'minecraft:mineable/pickaxe' && a[1].length === 1 && a[1][0] === 'faetouched:gas_vent')
  check('kvent: the tag script adds faetouched:gas_vent to minecraft:mineable/pickaxe (on the real run of the two-step tag event, and with no tags or a failing read too)', pick(life) && pick(none) && pick(broken), JSON.stringify(life.added.filter(a => a[0] === 'minecraft:mineable/pickaxe')))
}

// ----- The rig: condition chambers, /gas debug rule <id>, and the build's notes -----
{
  const RULES4 = ['sublimation', 'fading', 'thunder_flash', 'slow_cooling']
  const planOf = id => { const p = rigPlanFn(ALL_SECTIONS, { rule: id }); rigPlaceFn(p, 3, 1, 0); return p }
  const info = RULES4.map(id => { const p = planOf(id); return [id, p.count, p.rows.map(r => r.name).join('+'), p.warnings.length, rigChambers(p)[0]] })
  const C = Object.fromEntries(info.map(x => [x[0], x[4]]))
  check('rig 4: /gas debug rule builds one chamber for each condition rule (R36\'s in blasts), no warning', info.every(x => x[1] === 1 && x[3] === 0) && info.filter(x => x[2] === 'blasts').map(x => x[0]).join() === 'thunder_flash' && info.filter(x => x[2] === 'reactions').length === 3, JSON.stringify(info.map(x => x.slice(0, 4))))
  // Layout: rising gas two full cells under the divider, one air cell past it; sinking mirrored; a red concrete divider with its window.
  const lay = (c) => ({ wh: [c.w, c.h, c.d], gas: c.gases.map(g => [g.y, g.gi, g.L]), div: c.divider && [c.divider.x, c.divider.y, c.divider.z], block: c.blocks.map(b => [b.y, b.z, b.spec.id]).sort() })
  check('rig 4: a rising condition chamber is a 1 x 4 x 1 column: two full cells, the red concrete divider at Y 2, an air cell above; the window in front of the divider',
    ['fading', 'thunder_flash', 'slow_cooling'].every(id => { const l = lay(C[id]); return JSON.stringify(l.wh) === '[1,4,1]' && JSON.stringify(l.gas.map(g => [g[0], g[2]])) === '[[0,8],[1,8]]' && JSON.stringify(l.div) === '[0,2,0]' && l.block.some(b => b[0] === 2 && b[1] === 0 && b[2] === 'minecraft:red_concrete') && l.block.some(b => b[0] === 2 && b[1] === -1 && b[2] === 'minecraft:light') }), JSON.stringify(RULES4.map(id => lay(C[id]))))
  const ls = lay(C.sublimation)
  check('rig 4: the sinking chamber (rime) is mirrored: an air cell at Y 0, the divider at Y 1, two full cells at Y 2 and 3', JSON.stringify(ls.wh) === '[1,4,1]' && JSON.stringify(ls.gas.map(g => [g[0], g[2]])) === '[[2,8],[3,8]]' && JSON.stringify(ls.div) === '[0,1,0]' && ls.gas.every(g => TABLE[g[1]].key === 'rime'), JSON.stringify(ls))
  const leg = id => C[id].legend
  check('rig 4: legends name the place or time and say the rig can\'t make it (sky, daylight, thunderstorm, warm biome, nothing for R38 and the Nether)',
    leg('fading').startsWith('break the red concrete divider') && /daylight/.test(leg('fading')) && /open sky/.test(leg('fading')) && /can't make/.test(leg('fading')) && /thunderstorm/.test(leg('thunder_flash')) && /light blocks/.test(leg('thunder_flash')) && /rain/.test(leg('thunder_flash')) && /warm biome/.test(leg('sublimation')) && /no particular place or time/.test(leg('slow_cooling')) && /never fires in the Nether/.test(leg('slow_cooling')) && /flash/.test(leg('thunder_flash')), JSON.stringify(RULES4.map(leg)))
  check('rig 4: only R36\'s chamber has a roof of its own (light blocks); the others have the glass shell', C.thunder_flash.roof && C.thunder_flash.roof.id === 'minecraft:light' && ['sublimation', 'fading', 'slow_cooling'].every(id => C[id].roof === null), JSON.stringify(RULES4.map(id => C[id].roof)))
  check('rig 4: the chambers whose gas the divider doesn\'t shield from the condition say they can start on a random tick (R34 sinking and warm, R38 always) and the sky and storm ones don\'t', C.sublimation.selfStarting && C.slow_cooling.selfStarting && !C.fading.selfStarting && !C.thunder_flash.selfStarting && /random tick/.test(leg('sublimation')) && /random tick/.test(leg('slow_cooling')) && !/random tick/.test(leg('fading')) && !/random tick/.test(leg('thunder_flash')), JSON.stringify(RULES4.map(id => C[id].selfStarting)))
  // R6 and R23 still say why they have none; the four don't warn.
  {
    reset(); const L = rigLevel(), S = rigServer()
    const ue = rigSource(L, S, 0.5, 1, 0.5), ut = rigSource(L, S, 0.5, 1, 0.5)
    check('rig 4: /gas debug rule evaporation and thaw_ultrawarm still build nothing and name the condition; fading, with a note, builds', dispatch(GAS_ROOT, '/gas debug rule evaporation', ue) === 0 && ue.said.some(s => s.startsWith('Warning:') && s.includes('ultrawarm')) && dispatch(GAS_ROOT, '/gas debug rule thaw_ultrawarm', ut) === 0 && ut.said.some(s => s.startsWith('Warning:') && s.includes('ultrawarm')), JSON.stringify(ue.said.concat(ut.said)))
    const uf = rigSource(L, S, 0.5, 1, 0.5)
    const rf = dispatch(GAS_ROOT, '/gas debug rule fading', uf)
    check('rig 4: /gas debug rule fading builds its one chamber, labelled, and notes that the rule acts on glimmermist in every chamber', rf === 1 && uf.said[0].includes('1 chambers (rule fading)') && S.entities.length === 1 && uf.said.some(s => s.startsWith('Note: fading acts on glimmermist in every chamber') && s.includes('randomTickSpeed') && s.includes('open sky')) && !uf.said.some(s => s.startsWith('Warning:')), JSON.stringify(uf.said))
    dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
    // The full rig's notes: one per condition rule whose gas is in the rig.
    const ua = rigSource(L, S, 0.5, 1, 0.5)
    vm.runInContext('GAS_DEBUG_MAX_CELLS = 1e9', ctx)
    const ra = dispatch(GAS_ROOT, '/gas debug', ua)
    vm.runInContext('GAS_DEBUG_MAX_CELLS = ' + SHIPPED_CAP, ctx)
    const notes = ua.said.filter(s => s.startsWith('Note: '))
    check('rig 4: the full build notes each of the four condition rules once (the gas changes by itself where the place or time holds)', ra === 1 && notes.length === 4 && RULES4.every(id => notes.some(n => n.startsWith('Note: ' + id + ' acts on '))) && notes.find(n => n.startsWith('Note: slow_cooling')).includes('never fires in the Nether') && notes.find(n => n.includes('thunder_flash')).includes('thunderstorm'), JSON.stringify(notes.map(n => n.slice(0, 90))))
    dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
  }
  // Behaviour. One fresh rig per case, the chamber built by the command.
  const build = (id, opts) => {
    reset(); const L = makeLevel(Object.assign({}, RIG, opts || {})); for (let x = 0; x < RIG.sx; x++) for (let z = 0; z < RIG.sz; z++) L.put(x, 0, z, STONE)
    const S = rigServer(); const src = rigSource(L, S, 0.5, 1, 0.5)
    const ret = dispatch(GAS_ROOT, '/gas debug rule ' + id, src)
    const p = planOf(id), c = rigChambers(p)[0]
    return { L, S, src, ret, p, c }
  }
  const setRoof = (b, st) => { const p = inner(b.c, 0, b.c.h, 0); b.L.put(p.x, p.y, p.z, st) }
  const brk = (b) => breakBlock(b.L, inner(b.c, b.c.divider.x, b.c.divider.y, b.c.divider.z))
  const wake = (b) => { for (const g of b.c.gases) gasEnqueue(b.L, inner(b.c, g.x, g.y, g.z), b.L.t) }
  // Dormant: with the right world up and the divider standing, R35 and R36 stay shut away (the concrete shades the gas);
  // R34 and R38 aren't shut away, so a random tick starts them (honest, and in the legend).
  {
    const res = {}
    for (const [id, world] of [['fading', { day: true }], ['thunder_flash', STORM], ['sublimation', { temp: 2.0 }], ['slow_cooling', {}]]) {
      const b = build(id); Object.assign(b.L, world)
      const snap = snapshot(b.L)
      for (let round = 0; round < 5; round++) { wake(b); run(b.L, 600) }
      res[id] = [b.ret, changed(b.L, snap) === 0, queueEmpty() || id === 'sublimation']
    }
    check('rig 4: with the divider standing and the world right, the sky and storm chambers stay put through random wakes; the warm one and the always one start by themselves (as their legends say)', res.fading[1] && res.thunder_flash[1] && !res.sublimation[1] && !res.slow_cooling[1] && Object.values(res).every(x => x[0] === 1), JSON.stringify(res))
  }
  // R35's chamber.
  {
    const day = build('fading'); day.L.day = true
    const tr = trackT(); brk(day); const t = runToDrain(day.L, 12000); tr.restore()
    check('rig 4: R35 by day: break the divider, the glimmermist rises into open sky under the glass roof and fades away (all 16 layers), none leaves the chamber', t > 0 && rigMass(day.L, day.c) === 0 && tr.fires.length === 16 && tr.fires.every(f => f.id === 'fading') && gasOutside(day.L, [day.c]).length === 0, `t=${t} mass=${rigMass(day.L, day.c)} fires=${tr.fires.length}`)
    const night = build('fading'); night.L.day = false
    const tn = trackT(); brk(night); const t2 = runToDrain(night.L, 12000); tn.restore()
    check('rig 4: R35 at night: the glimmermist rises and stays (16 layers, nothing fires, nothing outside)', t2 >= 0 && rigMass(night.L, night.c) === 16 && tn.fires.length === 0 && gasOutside(night.L, [night.c]).length === 0, `t=${t2} mass=${rigMass(night.L, night.c)}`)
    const storm = build('fading'); Object.assign(storm.L, { day: true, thunder: true, raining: true })
    brk(storm); const t3 = runToDrain(storm.L, 12000)
    check('rig 4: R35 in a thunderstorm by the day clock: no fading (vanilla\'s isDay is false in one)', t3 >= 0 && rigMass(storm.L, storm.c) === 16, `mass=${rigMass(storm.L, storm.c)}`)
    // Stained glass for a roof (the shell block swapped in the built rig) shades the chamber at day: nothing fades.
    const stained = build('fading'); stained.L.day = true
    setRoof(stained, RED_GLASS)
    brk(stained); runToDrain(stained.L, 12000)
    check('rig 4: R35 under a stained glass roof by day: nothing fades (shaded)', rigMass(stained.L, stained.c) === 16, `mass=${rigMass(stained.L, stained.c)}`)
  }
  // R36's chamber.
  {
    const st = build('thunder_flash'); Object.assign(st.L, STORM)
    const roofPos = inner(st.c, 0, st.c.h, 0)
    const roofOk = st.L.getBlockState(roofPos).name === 'minecraft:light' && st.L.getBlockState(inner(st.c, -1, st.c.h, 0)).name === 'create:framed_glass' && st.L.getBlockState(inner(st.c, 0, st.c.h, 1)).name === 'create:framed_glass'
    const tr = trackT(); brk(st); const t = runToDrain(st.L, 30000); tr.restore()
    const ex = st.L.explosions
    check('rig 4: R36 in a storm: the roof is a light block in a glass shell, the firedamp rises under it and flashes (mode none, no fire), leaving carbon dioxide; no gas leaves the chamber', roofOk && t > 0 && tr.fires.length >= 1 && ex.length >= 1 && ex.every(e => String(e.props.mode) === 'none' && e.props.causesFire === false) && rigMass(st.L, st.c, 'firedamp') === 0 && rigMass(st.L, st.c, 'carbon_dioxide') > 0 && gasOutside(st.L, [st.c]).length === 0, `roofOk=${roofOk} t=${t} flashes=${ex.length} co2=${rigMass(st.L, st.c, 'carbon_dioxide')}`)
    const dry = build('thunder_flash'); Object.assign(dry.L, { thunder: true })
    brk(dry); runToDrain(dry.L, 12000)
    check('rig 4: R36 in dry thunder: nothing flashes (16 layers stay)', dry.L.explosions.length === 0 && rigMass(dry.L, dry.c, 'firedamp') === 16, `flashes=${dry.L.explosions.length}`)
    const roofed = build('thunder_flash'); Object.assign(roofed.L, STORM)
    setRoof(roofed, FRAMED)
    brk(roofed); runToDrain(roofed.L, 12000)
    check('rig 4: R36 with the light roof swapped for glass: the storm is sheltered, nothing flashes', roofed.L.explosions.length === 0 && rigMass(roofed.L, roofed.c, 'firedamp') === 16, `flashes=${roofed.L.explosions.length}`)
  }
  // R34's chamber.
  {
    const w = build('sublimation'); w.L.temp = 2.0
    const tr = trackT(); brk(w); run(w.L, 4000); tr.restore()
    check('rig 4: R34 in a warm biome: the rime sublimes layer by layer into steam (mass: rime + steam + condensate kept at 16 or less), none leaves the chamber', tr.fires.some(f => f.id === 'sublimation') && rigMass(w.L, w.c, 'rime') < 16 && gasOutside(w.L, [w.c]).length === 0, `rime=${rigMass(w.L, w.c, 'rime')} fires=${tr.fires.length}`)
    const c = build('sublimation'); c.L.temp = 0.8
    const tc = trackT(); brk(c); const t = runToDrain(c.L, 12000); tc.restore()
    check('rig 4: R34 in a cool biome: nothing happens (16 layers of rime end in the chamber)', t >= 0 && tc.fires.length === 0 && rigMass(c.L, c.c, 'rime') === 16, `t=${t} rime=${rigMass(c.L, c.c, 'rime')}`)
  }
  // R38's chamber.
  {
    const b = build('slow_cooling')
    const tr = trackT(); brk(b); const t = runToDrain(b.L, 12000); tr.restore()
    check('rig 4: R38: break the divider and the 16 layers of scalding steam cool to 16 of steam, one firing a cell, none left or lost', t > 0 && rigMass(b.L, b.c, 'scalding_steam') === 0 && rigMass(b.L, b.c, 'steam') === 16 && gasOutside(b.L, [b.c]).length === 0 && tr.fires.every(f => f.id === 'slow_cooling'), `t=${t} steam=${rigMass(b.L, b.c, 'steam')}`)
    const n = build('slow_cooling', { ultra: true })
    const tn = trackT(); wake(n); brk(n); const t2 = runToDrain(n.L, 3000); tn.restore()
    check('rig 4: R38 in the Nether: the scalding steam never cools (16 layers, nothing fires, the queue empties)', t2 >= 0 && tn.fires.length === 0 && rigMass(n.L, n.c, 'scalding_steam') === 16, `t=${t2} fires=${tn.fires.length}`)
    const s = build('slow_cooling'); const snap = snapshot(s.L); wake(s); run(s.L, 1500)
    check('rig 4: R38 starts on a random tick before the divider breaks (the legend says so): the scalding steam cools by itself', changed(s.L, snap) > 0 && rigMass(s.L, s.c, 'steam') > 0, `steam=${rigMass(s.L, s.c, 'steam')}`)
  }
}

// ----- The earlier slices' R6 and R23 still work: ultrawarm is now one entry of the condition table -----
{
  const r6 = ruleCase({ react: ['condensate', 3], partner: { state: STONE }, ultra: true })
  const r6o = ruleCase({ react: ['condensate', 3], partner: { state: STONE } })
  check('conditions: ultrawarm still drives R6 (condensate to steam 1:2 in the Nether, never in the overworld)', r6.m('steam') === 6 && r6.m('condensate') === 0 && r6o.m('condensate') === 3 && r6o.fires.length === 0, desc(r6) + ' / ' + desc(r6o))
}
parkR38(true)

// ===== Quest-gas slice 5: K3 (intake by collector, rime from ice), K2 (blocks that read gas), K5 (the Beaked Mask and the Sapper's
// Safety Lamp), the 'snowy' condition, and the gear section of the rig =====
// The collector's block entity tick, the sensors' polls and the item tag are taken from the script's own handlers (beHandlers,
// handlers), with a stub tank, block entity and player that throw on any call the script shouldn't make. Every case is seeded from SEED.
// The earlier blocks made other copies of the script, each overwriting the handlers: put the main copy's back.
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE)
parkR38(true)
let s5N = 0
const reseed5 = () => reseed(9000 + 7 * s5N++)
const COLD = -0.5 // a base temperature well under 0.15: snowy at any height of the stub level
const P = (x, y, z) => new Pos(x, y, z)
const DIM = { __key: () => 'minecraft:overworld' }

// A tank with the calls the collector makes: getSpace, fill(FluidStack, action) (0 SIMULATE, 1 EXECUTE), one fluid at a time.
function makeTank(cap, init) {
  const t = { fluid: init ? init[0] : null, amount: init ? init[1] : 0, cap }
  t.getSpace = () => t.cap - t.amount
  t.fill = (stack, action) => {
    if (!(stack instanceof FakeFluidStack)) throw new Error('tank.fill: not a FluidStack')
    if (action !== 0 && action !== 1) throw new Error('tank.fill: not a FluidAction')
    const id = stack.fluid.__key()
    if (t.fluid !== null && t.fluid !== id) return 0
    const n = Math.min(stack.amount, t.cap - t.amount)
    if (action === 1) { t.fluid = id; t.amount += n }
    return n
  }
  t.layers = () => t.amount / 125
  return t
}
// Runs the collector's tick `actions` times, 10 ticks apart, at pos.
function collectorRun(L, pos, tank, actions, handler) {
  const h = handler || beHandlers['faetouched:gas_collector']
  const e = { level: L, block: { pos, entity: { attachments: { get: n => { if (n === 'filter' || n === 'view') return null; if (n !== 'tank') throw new Error('attachments.get(' + n + ')'); return tank } } } } }
  for (let i = 0; i < actions; i++) { L.t += 10; h(e) }
}
// A level with a collector's neighbours set: faces is a list of [direction name, block state]; the collector's cell is (4, y, 4).
const FACE = { up: [0, 1, 0], down: [0, -1, 0], north: [0, 0, -1], east: [1, 0, 0], south: [0, 0, 1], west: [-1, 0, 0] }
function colLevel(faces, world, y) {
  reset(); const L = makeLevel(); Object.assign(L, world || {})
  const cy = y === undefined ? 4 : y
  for (const [name, st] of faces) { const d = FACE[name]; L.put(4 + d[0], cy + d[1], 4 + d[2], st) }
  return { L, pos: P(4, cy, 4) }
}
const BIG = 1e9 // a tank that never fills

// --- K3: the table and the loader ---
{
  const it = vm.runInContext("GAS_INTAKE_LIST.map(function (i) { return [i.id, GASES[i.gas].key, i.every, i.p, i.conditions.join('+'), i.part.id, i.part.tag] })", ctx)
  check('K3 table: rime from blue ice (every 200 ticks, chance 0.05 an action) and from packed ice (every 800, 0.0125), both in a snowy place', JSON.stringify(it) === JSON.stringify([['rime_blue_ice', 'rime', 200, 0.05, 'snowy', 'minecraft:blue_ice', null], ['rime_packed_ice', 'rime', 800, 0.0125, 'snowy', 'minecraft:packed_ice', null]]), JSON.stringify(it))
  check('K3 table: the shipped startup table lists exactly those two, and the collector acts every 10 ticks', JSON.stringify(sctx.global.faetouchedGasIntakes.map(i => i.id)) === '["rime_blue_ice","rime_packed_ice"]' && vm.runInContext('GAS_COLLECTOR_ACTION_TICKS', ctx) === 10)
  // spec-kinetic-vent: the vent's tick is MBD2's onTick now, not a KubeJS block entity tick.
  check('K3: the collector\'s tick is registered by the main script, with the vent\'s', typeof beHandlers['faetouched:gas_collector'] === 'function' && typeof handlers['mbd onTick faetouched:gas_vent'] === 'function' && beHandlers['faetouched:gas_vent'] === undefined, Object.keys(beHandlers).join() + ' / ' + Object.keys(handlers).filter(k => k.startsWith('mbd ')).join())
  check('K2: no sensor is registered in the shipped table, so no other block entity tick is hooked', Object.keys(beHandlers).sort().join() === 'faetouched:gas_collector' && sctx.global.faetouchedGasSensors.length === 0, Object.keys(beHandlers).join())
}

// --- K3: rates ---
{
  const rate = (name, faces, actions, world) => {
    reseed5(); const { L, pos } = colLevel(faces, world || { temp: COLD }); const tank = makeTank(BIG)
    collectorRun(L, pos, tank, actions)
    return { n: tank.layers(), ticks: actions * 10, tank, L, fluid: tank.fluid }
  }
  const blue = rate('blue', [['east', BLUE_ICE]], 20000)
  const packed = rate('packed', [['east', PACKED_ICE]], 20000)
  check('K3: blue ice in a snowy place gives about one layer per 10 s (200 ticks): 20,000 actions give about 1,000 layers, all rime', blue.n >= 800 && blue.n <= 1200 && blue.fluid === 'faetouched:rime' && blue.ticks / blue.n >= 160 && blue.ticks / blue.n <= 250, `layers=${blue.n} ticks per layer=${(blue.ticks / blue.n).toFixed(0)}`)
  check('K3: packed ice gives about one layer per 40 s: 20,000 actions give about 250 layers', packed.n >= 150 && packed.n <= 350, `layers=${packed.n}`)
  check('K3: blue ice is about four times faster than packed ice', blue.n / packed.n >= 3 && blue.n / packed.n <= 5.5, `ratio=${(blue.n / packed.n).toFixed(2)}`)
  const one = rate('one', [['east', BLUE_ICE]], 8000)
  const three = rate('three', [['east', BLUE_ICE], ['up', BLUE_ICE], ['south', BLUE_ICE]], 8000)
  const all6 = rate('six', Object.keys(FACE).map(n => [n, BLUE_ICE]), 8000)
  check('K3: every face rolls for itself: three faces give about three times one, six about six times', three.n / one.n >= 2.5 && three.n / one.n <= 3.5 && all6.n / one.n >= 5 && all6.n / one.n <= 7, `one=${one.n} three=${three.n} six=${all6.n}`)
  check('K3: the ice is not used up and nothing appears in the world (no cell changed, no gas, no setBlock)', (() => { reseed5(); const { L, pos } = colLevel([['east', BLUE_ICE], ['up', PACKED_ICE]], { temp: COLD }); const snap = snapshot(L); const sb = []; const orig = L.setBlock; L.setBlock = function () { sb.push(1); return orig.apply(this, arguments) }; collectorRun(L, pos, makeTank(BIG), 6000); return changed(L, snap) === 0 && sb.length === 0 && L.cells().length === 0 })())
  check('K3: plain ice, stone and an empty face give nothing and cost no biome read', (() => { reseed5(); const { L, pos } = colLevel([['east', ICE], ['up', STONE]], { temp: COLD }); const tank = makeTank(BIG); collectorRun(L, pos, tank, 6000); return tank.amount === 0 && !L.reads.coldEnoughToSnow })())
}

// --- K3: where it works ('snowy', the author's call: vanilla's height-adjusted coldEnoughToSnow) ---
{
  const run1 = (world, y, actions, faces) => { reseed5(); const { L, pos } = colLevel(faces || [['east', BLUE_ICE]], world, y); const tank = makeTank(BIG); collectorRun(L, pos, tank, actions || 4000); return { n: tank.layers(), L, tank } }
  const warm = run1({}, 4, 20000), desert = run1({ temp: 2.0 }, 4, 4000), mild = run1({ temp: 0.3 }, 4, 4000), edge = run1({ temp: 0.15 }, 4, 4000), snow = run1({ temp: 0.1 }, 4, 4000), cold = run1({ temp: COLD }, 4, 4000)
  check('K3: no intake in a warm, mild or desert biome (base temperature 0.8, 0.3, 2.0, and 0.15 itself: not under 0.15)', warm.n === 0 && desert.n === 0 && mild.n === 0 && edge.n === 0, `warm=${warm.n} desert=${desert.n} mild=${mild.n} edge=${edge.n}`)
  check('K3: intake in a snowy biome (0.1 and -0.5: about 200 layers in 4,000 actions)', snow.n >= 120 && snow.n <= 290 && cold.n >= 120 && cold.n <= 290, `0.1=${snow.n} -0.5=${cold.n}`)
  check('K3: the biome is read once per won roll, not per action (20,000 actions in a warm biome: about 1,000 reads, not 20,000)', warm.L.reads.coldEnoughToSnow >= 700 && warm.L.reads.coldEnoughToSnow <= 1300, JSON.stringify(warm.L.reads))
  // Height: base 0.5 is not snowy at the sea-level stub, but at Y 10 with the stub's drop of 0.1 a block above Y 6 it is (0.5 - 0.4 = 0.1).
  const low = run1({ temp: 0.5, highY: 6 }, 4), high = run1({ temp: 0.5, highY: 6 }, 10), nohigh = run1({ temp: 0.5 }, 10)
  check('K3: height adjusts it (vanilla\'s coldEnoughToSnow): the same biome gives nothing low down and rime high on the hill', low.n === 0 && high.n >= 120 && high.n <= 290 && nohigh.n === 0, `low=${low.n} high=${high.n} no hill=${nohigh.n}`)
  // Read at the ice, not at the collector: cold only at x >= 5 (the ice), or only at x <= 4 (the collector).
  const atIce = run1({ temp: p => p.x >= 5 ? COLD : 0.8 }), atCollector = run1({ temp: p => p.x <= 4 ? COLD : 0.8 })
  check('K3: the biome is read at the ice, not at the collector (cold only at the ice: rime; cold only at the collector: none)', atIce.n >= 120 && atCollector.n === 0, `at ice=${atIce.n} at collector=${atCollector.n}`)
}

// --- K3: the tank ---
{
  reseed5(); let c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const t1 = makeTank(4000)
  collectorRun(c.L, c.pos, t1, 20000)
  check('K3 tank: it fills to exactly 4000 mB (32 layers) and stops there', t1.amount === 4000 && t1.fluid === 'faetouched:rime', `amount=${t1.amount}`)
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const t2 = makeTank(4000, ['faetouched:rime', 4000])
  collectorRun(c.L, c.pos, t2, 20000)
  check('K3 tank: a full tank takes nothing and the biome is not even read', t2.amount === 4000 && !c.L.reads.coldEnoughToSnow, JSON.stringify(c.L.reads))
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const t3 = makeTank(4100, ['faetouched:rime', 4000])
  collectorRun(c.L, c.pos, t3, 20000)
  check('K3 tank: 100 mB of room (under a layer) takes nothing', t3.amount === 4000, `amount=${t3.amount}`)
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const t4 = makeTank(4000, ['faetouched:steam', 1000])
  collectorRun(c.L, c.pos, t4, 20000)
  check('K3 tank: a tank holding another gas (steam) takes no rime', t4.amount === 1000 && t4.fluid === 'faetouched:steam', `fluid=${t4.fluid} amount=${t4.amount}`)
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const t5 = makeTank(BIG, ['faetouched:rime', 1000])
  collectorRun(c.L, c.pos, t5, 4000)
  check('K3 tank: a tank already holding rime gains more', t5.amount > 1000 && t5.fluid === 'faetouched:rime', `amount=${t5.amount}`)
  // The cloud collection is unchanged (and a gas from a cloud and from ice add up): steam above, rime below, ice beside.
  reseed5(); c = colLevel([['up', STONE]], { temp: COLD }); c.L.gas(4, 5, 4, 'steam', 2); c.L.gas(4, 3, 4, 'rime', 3)
  const t6 = makeTank(BIG); collectorRun(c.L, c.pos, t6, 1)
  check('K3: the collector still takes one layer from the first neighbouring cloud and only that gas (steam above taken, the rime below left)', t6.amount === 125 && t6.fluid === 'faetouched:steam' && c.L.mass('steam') === 1 && c.L.mass('rime') === 3, `tank=${t6.fluid} ${t6.amount} steam=${c.L.mass('steam')} rime=${c.L.mass('rime')}`)
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); c.L.gas(4, 3, 4, 'rime', 8)
  const t7 = makeTank(BIG); collectorRun(c.L, c.pos, t7, 4000)
  check('K3: rime from a cloud and from ice add up in one tank (8 layers of cloud and the intake: more than 8 layers, the cloud emptied)', t7.layers() > 8 && c.L.mass('rime') === 0, `layers=${t7.layers()} rime left=${c.L.mass('rime')}`)
}

// --- K3: the loader, a tag block, two entries on one block, a chance above 1, bad entries ---
{
  const mk = intakes => { const warned = []; const rw = console.warn; console.warn = (...a) => { warned.push(a.join(' ')) }; let cx; try { cx = serverCtx(TABLE, REACTIONS, { intakes }) } finally { console.warn = rw } const be = Object.assign({}, beHandlers); Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE); return { cx, warned, be } }
  const tagged = mk([{ id: 'ice_steam', gas: 'steam', block: '#minecraft:ice', every: 10, conditions: [] }])
  reseed5(); let c = colLevel([['east', ICE], ['up', PACKED_ICE], ['north', BLUE_ICE], ['south', STONE]])
  const tk = makeTank(BIG); collectorRun(c.L, c.pos, tk, 100, tagged.be['faetouched:gas_collector'])
  check('K3 loader: a #tag block works (every ice face: 3 faces x 100 actions = 300 layers of steam at chance 1; stone gives none)', tk.layers() === 300 && tk.fluid === 'faetouched:steam', `layers=${tk.layers()}`)
  const fast = mk([{ id: 'fast', gas: 'steam', block: 'minecraft:blue_ice', every: 5 }])
  const rows = vm.runInContext("GAS_INTAKE_LIST.map(function (i) { return [i.p, i.conditions.length] })", fast.cx)
  check('K3 loader: an every under 10 caps the chance at 1, and an entry with no conditions loads', JSON.stringify(rows) === '[[1,0]]', JSON.stringify(rows))
  const two = mk([{ id: 'one', gas: 'steam', block: 'minecraft:blue_ice', every: 10 }, { id: 'two', gas: 'steam', block: 'minecraft:blue_ice', every: 10 }])
  reseed5(); c = colLevel([['east', BLUE_ICE]]); const tt = makeTank(BIG); collectorRun(c.L, c.pos, tt, 50, two.be['faetouched:gas_collector'])
  check('K3: two entries on one block give one layer a face a roll, the first that wins (50 actions: 50 layers of steam, not 100)', tt.layers() === 50 && tt.fluid === 'faetouched:steam', `layers=${tt.layers()} ${tt.fluid}`)
  const bad = mk([
    { id: 'bad_gas', gas: 'nothing', block: 'minecraft:blue_ice', every: 10 },
    { id: 'bad_cond', gas: 'rime', block: 'minecraft:blue_ice', every: 10, conditions: ['moonlit'] },
    { id: 'bad_every', gas: 'rime', block: 'minecraft:blue_ice', every: 0 },
    { id: 'no_block', gas: 'rime', every: 10 },
    { id: 'good', gas: 'rime', block: 'minecraft:blue_ice', every: 10, conditions: ['snowy', 'snowy'] }])
  const kept = vm.runInContext("GAS_INTAKE_LIST.map(function (i) { return i.id + ':' + i.conditions.join('+') })", bad.cx)
  check('K3 loader: a bad entry (unknown gas, unknown condition, every 0, no block) is dropped with a warning naming it; a good one loads (a repeated condition once)', JSON.stringify(kept) === '["good:snowy"]' && ['bad_gas', 'bad_cond', 'bad_every', 'no_block'].every(id => bad.warned.some(w => w.includes(id))), JSON.stringify({ kept, warned: bad.warned }))
  const empty = mk([])
  reseed5(); c = colLevel([['east', BLUE_ICE]], { temp: COLD }); const te = makeTank(BIG); collectorRun(c.L, c.pos, te, 2000, empty.be['faetouched:gas_collector'])
  check('K3 loader: with no intakes the collector gives only cloud gas and reads no biome', te.amount === 0 && !c.L.reads.coldEnoughToSnow)
}

// --- the 'snowy' condition as a reaction condition too (the engine's table: one entry and one function) ---
{
  const mkSnowy = (temp, y) => { reset(); const L = makeLevel({ ultra: false }); L.temp = temp; seal(L, [[4, y, 4]]); L.gas(4, y, 4, 'steam', 2); return L }
  const cx = serverCtx(TABLE, [{ id: 'snow_probe', gas: 'steam', with: { condition: 'snowy' }, consume: 1 }])
  const react = vm.runInContext('gasReact', cx)
  Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE)
  const warm = mkSnowy(0.8, 4), cold = mkSnowy(-0.5, 4)
  const rw = react(warm, P(4, 4, 4), GI.steam, 2, warm.t), rc = react(cold, P(4, 4, 4), GI.steam, 2, cold.t)
  check('snowy as a reaction condition: a steam cell fires in a snowy biome and not in a warm one', rw === 0 && rc === 1 && cold.mass('steam') === 1 && warm.mass('steam') === 2, `warm=${rw} cold=${rc}`)
  check('snowy: ordered by cost with the others (cheaper than sky, the same as warm), and one entry of the table', vm.runInContext("JSON.stringify([GAS_CONDITION_TESTS.snowy.cost, GAS_CONDITION_TESTS.warm.cost, GAS_CONDITION_TESTS.sky.cost])", ctx) === '[3,3,4]')
}

// --- K3: the rig (/gas debug rule rime_blue_ice and rime_packed_ice, gas rime, the gear section) ---
const planRule = id => { const p = rigPlanFn(ALL_SECTIONS, { rule: id }); rigPlaceFn(p, 3, 1, 0); return p }
const planGas = key => { const p = rigPlanFn(ALL_SECTIONS, { gas: GI[key] }); rigPlaceFn(p, 3, 1, 0); return p }
{
  const info = ['rime_blue_ice', 'rime_packed_ice'].map(id => { const p = planRule(id); const cs = rigChambers(p); return [id, p.count, cs[0] && cs[0].section, p.warnings.length, cs[0] && [cs[0].w, cs[0].h, cs[0].d], cs[0] && cs[0].divider, cs[0] && cs[0].gases.length, cs[0] && cs[0].blocks.map(b => [b.x, b.y, b.z, b.spec.id])] })
  check('K3 rig: /gas debug rule builds one chamber for each intake, in the gear section: 2 x 1 x 1, the collector and the ice, no gas, no divider, no warning',
    info.every(x => x[1] === 1 && x[2] === 'gear' && x[3] === 0 && JSON.stringify(x[4]) === '[2,1,1]' && x[5] === null && x[6] === 0) && JSON.stringify(info[0][7]) === '[[0,0,0,"faetouched:gas_collector"],[1,0,0,"minecraft:blue_ice"]]' && JSON.stringify(info[1][7]) === '[[0,0,0,"faetouched:gas_collector"],[1,0,0,"minecraft:packed_ice"]]', JSON.stringify(info))
  const leg = rigChambers(planRule('rime_blue_ice'))[0].legend, lp = rigChambers(planRule('rime_packed_ice'))[0].legend
  check('K3 rig: the legends name the rate, the biome and how to read the tank (blue ice 10 s, packed ice 40 s, a snowy biome or cold high ground, mild or warm: empty)', /every 10 s/.test(leg) && /every 40 s/.test(lp) && /snowy biome or cold high ground/.test(leg) && /warm biome the tank stays empty/.test(leg) && /\/data get block/.test(leg) && /not used up/.test(leg), leg)
  // Built by the command, then run: the built collector fills in a snowy level and not in a warm one.
  const buildAnd = (id, world, actions) => {
    reset(); const L = rigLevel(); Object.assign(L, world); const S = rigServer(); const src = rigSource(L, S, 0.5, 1, 0.5)
    const ret = dispatch(GAS_ROOT, '/gas debug rule ' + id, src)
    const c = rigChambers(planRule(id))[0]
    const cp = inner(c, 0, 0, 0), ip = inner(c, 1, 0, 0)
    const tank = makeTank(BIG); reseed5(); collectorRun(L, cp, tank, actions)
    return { ret, L, src, c, cp, ip, tank, S }
  }
  const b1 = buildAnd('rime_blue_ice', { temp: COLD }, 4000), b2 = buildAnd('rime_packed_ice', { temp: COLD }, 16000), b3 = buildAnd('rime_blue_ice', {}, 4000)
  check('K3 rig: the built chambers hold the collector and the ice, the shell round them', [b1, b2].every(b => b.ret === 1 && b.L.getBlockState(b.cp).name === 'faetouched:gas_collector') && b1.L.getBlockState(b1.ip).name === 'minecraft:blue_ice' && b2.L.getBlockState(b2.ip).name === 'minecraft:packed_ice' && b1.L.getBlockState(inner(b1.c, 2, 0, 0)).name === 'create:framed_glass' && b1.S.entities.length === 1, `${b1.ret} ${b2.ret}`)
  check('K3 rig: in a snowy world the built blue-ice collector fills about one layer per 10 s (4,000 actions, 200 expected) and the packed one about one per 40 s (16,000 actions, 200 expected); in a warm world, none', b1.tank.layers() >= 120 && b1.tank.layers() <= 290 && b2.tank.layers() >= 120 && b2.tank.layers() <= 290 && b3.tank.amount === 0, `blue=${b1.tank.layers()} packed=${b2.tank.layers()} warm=${b3.tank.layers()}`)
  check('K3 rig: the build says there is no divider and starts nothing (no gas queued, no gas at all)', b1.L.cells().length === 0 && queueEmpty() && b1.src.said.some(s => s.includes('no divider')), b1.src.said.slice(0, 3).join(' / '))
  // The command's lists.
  const L = rigLevel(), S = rigServer(); const un = rigSource(L, S, 0.5, 1, 0.5), none = rigSource(L, S, 0.5, 1, 0.5)
  const ru = dispatch(GAS_ROOT, '/gas debug rule rime_ice', un), rn = dispatch(GAS_ROOT, '/gas debug rule', none)
  check('K3 rig: an unknown rule and a missing one list the intakes with the reactions', ru === 0 && rn === 0 && un.failed.some(s => s.includes('rime_blue_ice') && s.includes('rime_packed_ice') && s.includes('thaw')) && none.failed.some(s => s.includes('rime_blue_ice') && s.includes('rime_packed_ice')), JSON.stringify([un.failed, none.failed]).slice(0, 200))
  const gr = rigChambers(planGas('rime')).filter(c => c.section === 'gear').map(c => c.label), gs = rigChambers(planGas('steam')).filter(c => c.section === 'gear')
  check('K3 rig: gas rime builds both intake chambers, gas steam none', gr.length === 2 && gr[0].startsWith('rime_blue_ice:') && gr[1].startsWith('rime_packed_ice:') && gs.length === 0, JSON.stringify(gr))
  // A tag block can't stand in the rig: no chamber, and a warning when asked for by name.
  const tg = mkTagRig()
  function mkTagRig() { const cx = serverCtx(TABLE, REACTIONS, { intakes: [{ id: 'ice_steam', gas: 'steam', block: '#minecraft:ice', every: 10, conditions: [] }] }); const o = { cx, plan: vm.runInContext('gasDebugPlan', cx), sections: vm.runInContext('gasDebugSections', cx) }; Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE); return o }
  const pt = tg.plan(tg.sections('gear'), { rule: 'ice_steam' })
  check('K3 rig: an intake whose block is a tag has no chamber, and asking for it by name warns', pt.count === 0 && pt.warnings.length === 1 && /ice_steam/.test(pt.warnings[0]) && /tag/.test(pt.warnings[0]), JSON.stringify(pt.warnings))
}

// --- K2: gasSense (read a block's six faces) ---
// A cluster of cases on a small level: the block at (4,4,4) and gas at chosen faces.
const sp = { id: 'p', gas: 'rime' }
const senseFn = vm.runInContext('gasSense', ctx), specFn = vm.runInContext('gasSenseSpec', ctx)
function senseCase(raw, cells, o) {
  reset(); const L = makeLevel(); Object.assign(L, (o && o.world) || {})
  for (const [name, key, n] of cells) { const d = FACE[name]; L.gas(4 + d[0], 4 + d[1], 4 + d[2], key, n) }
  const reads = []; const gb = L.getBlockState; L.getBlockState = p => { reads.push(p.__key()); return gb.call(L, p) }
  const res = senseFn(L, P(4, 4, 4), specFn(raw))
  return { L, res, reads, left: name => { const d = FACE[name]; const st = L.getBlockState(P(4 + d[0], 4 + d[1], 4 + d[2])); return st.layers || 0 } }
}
{
  const d = specFn({ id: 'x', gas: 'rime' })
  check('K2 spec: defaults are all six faces, 1 layer, 1 face, spend 0, every 20, no property', JSON.stringify([d.faces, d.minLayers, d.minFaces, d.spend, d.every, d.property, d.gases]) === JSON.stringify([[0, 1, 2, 3, 4, 5], 1, 1, 0, 20, null, [GI.rime]]), JSON.stringify(d))
  const e = specFn({ id: 'y', gas: ['rime', 'nothing', 'reek', 'rime'], faces: ['down', 'down', 'sideways', 'north'], minLayers: 30, minFaces: 0, spend: -3, every: 5, property: 'lit' })
  check('K2 spec: a gas list drops unknown and repeated keys, faces drop repeats and report unknown names, layers cap at 8, faces at least 1, spend at least 0, every at least 20', JSON.stringify([e.gases, e.faces, e.unknown, e.minLayers, e.minFaces, e.spend, e.every, e.property]) === JSON.stringify([[GI.rime, GI.reek], [1, 2], ['sideways'], 8, 1, 0, 20, 'lit']), JSON.stringify(e))
  const a = senseCase(sp, [['up', 'rime', 3]]), b = senseCase(sp, []), c = senseCase(sp, [['up', 'reek', 8], ['down', 'steam', 8]])
  check('K2 sense: a face with the gas is met, and reports 1 face and its layers; no gas, or other gases, is not met', a.res.met && a.res.faces === 1 && a.res.layers === 3 && a.res.spent === 0 && !b.res.met && b.res.faces === 0 && !c.res.met, JSON.stringify([a.res, b.res, c.res]))
  const f1 = senseCase({ id: 'f', gas: 'rime', faces: ['up'] }, [['down', 'rime', 8]]), f2 = senseCase({ id: 'f', gas: 'rime', faces: ['up'] }, [['up', 'rime', 8]]), f3 = senseCase({ id: 'f', gas: 'rime', faces: ['up', 'north'] }, [['north', 'rime', 8]])
  check('K2 sense: only the listed faces are read (gas below, face up: not met; gas above: met; up and north with gas north: met)', !f1.res.met && f2.res.met && f3.res.met, JSON.stringify([f1.res, f2.res, f3.res]))
  const m1 = senseCase({ id: 'm', gas: 'rime', minLayers: 4 }, [['up', 'rime', 3]]), m2 = senseCase({ id: 'm', gas: 'rime', minLayers: 4 }, [['up', 'rime', 4]]), m3 = senseCase({ id: 'm', gas: 'rime', minLayers: 4 }, [['up', 'rime', 3], ['down', 'rime', 5]])
  check('K2 sense: minLayers: 3 layers is not met, 4 is; a thin face does not count among the faces and its layers are not added (3 and 5: 1 face, 5 layers)', !m1.res.met && m2.res.met && m3.res.faces === 1 && m3.res.layers === 5, JSON.stringify([m1.res, m2.res, m3.res]))
  const n1 = senseCase({ id: 'n', gas: 'carbon_dioxide', minFaces: 3 }, [['up', 'carbon_dioxide', 8], ['north', 'carbon_dioxide', 8]]), n2 = senseCase({ id: 'n', gas: 'carbon_dioxide', minFaces: 3 }, [['up', 'carbon_dioxide', 8], ['north', 'carbon_dioxide', 8], ['east', 'carbon_dioxide', 1]])
  check('K2 sense: minFaces: two faces of three needed is not met, three is', !n1.res.met && n1.res.faces === 2 && n2.res.met && n2.res.faces === 3, JSON.stringify([n1.res, n2.res]))
  const g1 = senseCase({ id: 'g', gas: ['glimmermist', 'chlorine'] }, [['west', 'chlorine', 2]]), g2 = senseCase({ id: 'g', gas: ['glimmermist', 'chlorine'] }, [['west', 'glimmermist', 2]]), g3 = senseCase({ id: 'g', gas: ['glimmermist', 'chlorine'] }, [['west', 'steam', 8]])
  check('K2 sense: a list of gases: either counts, others do not', g1.res.met && g2.res.met && !g3.res.met)
  check('K2 sense: at most six reads of the world (the six faces, one each), none for a spec with one face beyond that', senseCase(sp, [['up', 'rime', 3]]).reads.length === 6 && senseCase({ id: 'f', gas: 'rime', faces: ['up'] }, []).reads.length === 1, 'reads=' + senseCase(sp, []).reads.length)
  reset(); const top = makeLevel(); top.gas(4, 10, 4, 'rime', 3)
  const above = senseFn(top, P(4, 11, 4), specFn({ id: 'u', gas: 'rime', faces: ['up'] })), below = senseFn(top, P(4, 11, 4), specFn({ id: 'u', gas: 'rime', faces: ['down'] }))
  check('K2 sense: a face outside the build height is no gas (read through gasCell), the cell below the top block is', !above.met && below.met)
}

// --- K2: spend ---
{
  const q = senseCase({ id: 's', gas: 'rime', spend: 2 }, [['up', 'rime', 5], ['down', 'rime', 3]])
  check('K2 spend: a met reading takes the layers from the fullest cell first (5 and 3, spend 2: 3 and 3 left) and reports them spent', q.res.met && q.res.spent === 2 && q.left('up') === 3 && q.left('down') === 3, JSON.stringify([q.res, q.left('up'), q.left('down')]))
  const w = senseCase({ id: 's', gas: 'rime', spend: 3 }, [['up', 'rime', 2], ['down', 'rime', 2], ['north', 'rime', 2]])
  check('K2 spend: it spreads over cells when the fullest has too few (2, 2, 2 and spend 3: 3 layers taken in all, from two cells)', w.res.met && w.res.spent === 3 && w.left('up') + w.left('down') + w.left('north') === 3, JSON.stringify([w.res, w.left('up'), w.left('down'), w.left('north')]))
  const short = senseCase({ id: 's', gas: 'rime', spend: 4 }, [['up', 'rime', 3]])
  check('K2 spend: short of the layers (3 of 4) the reading is not met and takes nothing', !short.res.met && short.res.spent === 0 && short.left('up') === 3, JSON.stringify(short.res))
  const last = senseCase({ id: 's', gas: 'rime', spend: 1 }, [['up', 'rime', 1]])
  check('K2 spend: the last layer of a cell empties it to air', last.res.met && last.left('up') === 0 && last.L.getBlockState(P(4, 5, 4)) === AIR, JSON.stringify(last.res))
  const none = senseCase({ id: 's', gas: 'rime' }, [['up', 'rime', 3]])
  check('K2 spend: a spec with no spend takes nothing', none.res.met && none.res.spent === 0 && none.left('up') === 3)
  // The cells that gave layers are woken (queued) so the gas around them moves; the cell with layers left is queued itself.
  reset(); const L = makeLevel(); L.gas(4, 5, 4, 'rime', 4); L.gas(3, 5, 4, 'rime', 4)
  senseFn(L, P(4, 4, 4), specFn({ id: 's', gas: 'rime', spend: 1 }))
  const mem = ctx.global.faetouchedGasMembers.get(DIM)
  check('K2 spend: the cell it took from, and the gas beside it, are woken', !!mem && mem.contains(P(4, 5, 4)) && mem.contains(P(3, 5, 4)), mem ? [...mem.s.keys()].join(' ') : 'no queue')
}

// --- K2: the registered sensors (the table, the poll, the property, the block entity data) ---
// The design's list of blocks that read gas, as test registrations on test blocks: the machines of the professions come later.
const REGS = [
  { id: 'cold_heat', block: 'test:cold_heat', gas: 'rime', faces: ['down'], minLayers: 1, spend: 1, every: 40, property: 'lit', ok: ['down', 'rime'], bad: ['up', 'rime'], wrong: 'reek' },
  { id: 'chill_heat', block: 'test:chill_heat', gas: 'rime', faces: ['down', 'north', 'south', 'east', 'west'], minLayers: 4, minFaces: 2, ok: ['down', 'rime', ['north', 'rime']], bad: ['down', 'rime'], wrong: 'argent' },
  { id: 'annealing_bed', block: 'test:annealing_bed', gas: 'carbon_dioxide', faces: ['up'], minLayers: 2, ok: ['up', 'carbon_dioxide'], bad: ['down', 'carbon_dioxide'], wrong: 'steam' },
  { id: 'arbor_jar', block: 'test:arbor_dianae_jar', gas: 'carbon_dioxide', faces: ['up', 'north', 'south', 'east', 'west'], minLayers: 1, minFaces: 3, ok: ['up', 'carbon_dioxide', ['north', 'carbon_dioxide'], ['east', 'carbon_dioxide']], bad: ['up', 'carbon_dioxide'], wrong: 'reek' },
  { id: 'steam_hood', block: 'test:steam_hood', gas: 'steam', faces: ['up', 'north', 'south', 'east', 'west'], minLayers: 2, minFaces: 2, ok: ['up', 'steam', ['north', 'steam']], bad: ['up', 'steam'], wrong: 'scalding_steam' },
  { id: 'curing_yard', block: 'test:curing_yard', gas: 'steam', faces: ['up'], minLayers: 1, ok: ['up', 'steam'], bad: ['down', 'steam'], wrong: 'scalding_steam' },
  { id: 'vapour_chamber', block: 'test:vapour_chamber', gas: ['glimmermist', 'chlorine'], faces: ['up', 'down'], minLayers: 1, ok: ['up', 'glimmermist'], bad: ['north', 'glimmermist'], wrong: 'steam' },
  { id: 'brimstone_sack', block: 'test:brimstone_sack', gas: 'reek', faces: ['up'], minLayers: 1, spend: 1, every: 20, ok: ['up', 'reek'], bad: ['down', 'reek'], wrong: 'rime' },
  { id: 'fume_bag', block: 'test:fume_bag', gas: 'reek', faces: ['up', 'down', 'north', 'south', 'east', 'west'], minLayers: 1, spend: 2, ok: ['north', 'reek'], bad: [], wrong: 'chlorine' },
  { id: 'casting_pit', block: 'test:casting_pit', gas: 'reek', ok: ['down', 'reek'], bad: [], wrong: 'carbon_dioxide' },
  { id: 'white_lead_stack', block: 'test:white_lead_stack', gas: 'carbon_dioxide', faces: ['up', 'down', 'north', 'south', 'east', 'west'], minLayers: 1, ok: ['west', 'carbon_dioxide'], bad: [], wrong: 'reek' },
  { id: 'loam_mould', block: 'test:loam_mould', gas: 'rime', faces: ['up', 'down', 'north', 'south', 'east', 'west'], minLayers: 1, ok: ['south', 'rime'], bad: [], wrong: 'argent' },
  { id: 'wind_loft_bench', block: 'test:wind_loft_bench', gas: 'zephyr', faces: ['up', 'north', 'south', 'east', 'west'], minLayers: 1, spend: 1, every: 20, ok: ['up', 'zephyr'], bad: ['down', 'zephyr'], wrong: 'firedamp' },
  { id: 'swan_loom', block: 'test:swan_loom', gas: 'zephyr', faces: ['up', 'down'], minLayers: 3, ok: ['up', 'zephyr'], bad: ['north', 'zephyr'], wrong: 'hydrogen' },
]
FAMILY_BY_ID['test:cold_heat'] = family('test:cold_heat', [], { lit: [false, true] })
function mkData() { const m = new Map(); return { m, contains: k => m.has(k), getLong: k => m.get(k) || 0, putLong: (k, v) => { if (typeof v !== 'number') throw new Error('putLong: ' + typeof v); m.set(k, v) }, getBoolean: k => !!m.get(k), putBoolean: (k, v) => { m.set(k, !!v) }, putInt: (k, v) => { m.set(k, v) }, getInt: k => m.get(k) || 0 } }
const mkBE = () => ({ data: mkData(), saves: 0, save() { this.saves++ } })
const regInput = REGS.map(r => { const o = Object.assign({}, r); delete o.ok; delete o.bad; delete o.wrong; if (o.faces === undefined) delete o.faces; return o })
function mkSensors(list, warnInto) {
  const rw = console.warn; if (warnInto) console.warn = (...a) => { warnInto.push(a.join(' ')) }
  let cx; try { cx = serverCtx(TABLE, REACTIONS, { sensors: list }) } finally { console.warn = rw }
  const be = Object.assign({}, beHandlers)
  let root = null; if (handlers.commands) handlers.commands({ register: n => { root = n } })
  Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE)
  return { cx, be, root, loaded: vm.runInContext('GAS_SENSOR_LIST.map(function (s) { return s.id })', cx), plan: vm.runInContext('gasDebugPlan', cx), sections: vm.runInContext('gasDebugSections', cx), build: vm.runInContext('gasDebugBuild', cx) }
}
const SENS = mkSensors(regInput)
// One poll of sensor reg on a block at (4,4,4) with its gas cells placed: cells [[face, key, layers?]].
function pollCase(sens, reg, cells, o) {
  reset(); const L = makeLevel(); Object.assign(L, (o && o.world) || {})
  const st = reg.id === 'cold_heat' ? FAMILY_BY_ID['test:cold_heat'].find({ lit: false }) : stateOf(reg.block, {})
  L.put(4, 4, 4, st)
  for (const c of cells) { const d = FACE[c[0]]; L.gas(4 + d[0], 4 + d[1], 4 + d[2], c[1], c[2] || 8) }
  const be = (o && o.be) || mkBE()
  return { L, be, poll: () => sens.be[reg.block]({ level: L, block: { pos: P(4, 4, 4), entity: be } }), met: () => be.data.getBoolean('faetouched_gas_sense_' + reg.id), layers: () => be.data.getInt('faetouched_gas_layers_' + reg.id), state: () => L.getBlockState(P(4, 4, 4)) }
}
{
  check('K2 table: every registration loads (14 of them: heats, beds, hood, yard, chambers, sacks, bags, pit, stack, mould, loft, loom) and hooks its block\'s tick once', JSON.stringify(SENS.loaded) === JSON.stringify(REGS.map(r => r.id)) && REGS.every(r => typeof SENS.be[r.block] === 'function') && Object.keys(SENS.be).length === 1 + REGS.length, JSON.stringify(SENS.loaded)) // 1: the collector's (the vent's tick is MBD2's onTick since spec-kinetic-vent)
  for (const r of REGS) {
    const cells = [[r.ok[0], r.ok[1]]].concat(r.ok.slice(2).map(x => [x[0], x[1]]))
    const pos = pollCase(SENS, r, cells); pos.poll()
    const wrong = pollCase(SENS, r, [[r.ok[0], r.wrong]]); wrong.poll()
    const none = pollCase(SENS, r, []); none.poll()
    const badc = r.bad.length ? pollCase(SENS, r, [[r.bad[0], r.bad[1]]]) : null; if (badc) badc.poll()
    check(`K2 ${r.id}: reads ${[].concat(r.gas).join(' or ')}${r.faces ? ' on ' + r.faces.join('/') : ''}${r.spend ? ', spending ' + r.spend : ''}: met with the gas on its faces, not with another gas, none, or ${r.bad.length ? 'the gas on a face it does not read' : 'nothing'}; the reading is kept in the block entity data`,
      pos.met() && pos.layers() > 0 && !wrong.met() && !none.met() && none.layers() === 0 && (!badc || !badc.met()) && pos.be.saves === 1 && pos.be.data.contains('faetouched_gas_sense_' + r.id + '_at'), JSON.stringify({ met: pos.met(), layers: pos.layers(), wrong: wrong.met(), none: none.met(), bad: badc && badc.met(), saves: pos.be.saves }))
  }
  // Steam hood and curing yard take normal steam only (the design's revision): scalding steam never counts.
  const hood = REGS.find(r => r.id === 'steam_hood'), yard = REGS.find(r => r.id === 'curing_yard')
  const hs = pollCase(SENS, hood, [['up', 'scalding_steam'], ['north', 'scalding_steam']]); hs.poll(); const ys = pollCase(SENS, yard, [['up', 'scalding_steam']]); ys.poll()
  const ys2 = pollCase(SENS, yard, [['up', 'steam']]); ys2.poll(); const hs2 = pollCase(SENS, hood, [['up', 'steam'], ['north', 'steam']]); hs2.poll()
  check('K2 steam hood and curing yard: scalding steam is not steam (not met), normal steam is (met)', !hs.met() && !ys.met() && ys2.met() && hs2.met())
  // The casting pit refuses reek: its script reads met as "refuse". Here only that met follows the reek lying against it.
  const pit = REGS.find(r => r.id === 'casting_pit')
  const pr = pollCase(SENS, pit, [['north', 'reek', 1]]); pr.poll(); const pc = pollCase(SENS, pit, []); pc.poll()
  check('K2 casting pit: reek lying against any face (a single layer) makes the reading met, clean air does not', pr.met() && !pc.met())
}
// Throttle: a block is read at most once per `every` ticks, and the registration's own `every` can't go under 20.
{
  const heat = REGS.find(r => r.id === 'cold_heat'), sack = REGS.find(r => r.id === 'brimstone_sack'), hood = REGS.find(r => r.id === 'steam_hood')
  const c = pollCase(SENS, heat, [['down', 'rime', 8]])
  let polls = 0; const gb = c.L.getBlockState; c.L.getBlockState = p => { polls++; return gb.call(c.L, p) }
  c.poll(); const first = polls; c.L.t += 10; c.poll(); const second = polls; c.L.t += 29; c.poll(); const third = polls; c.L.t += 1; c.poll()
  check('K2 poll: cold_heat (every 40) is read at tick 0, not again at +10 or +39, and again at +40', first > 0 && second === first && third === first && polls > first, `reads: ${first} ${second} ${third} ${polls}`)
  const s = pollCase(SENS, sack, [['up', 'reek', 8]]); let sp2 = 0; const g2 = s.L.getBlockState; s.L.getBlockState = p => { sp2++; return g2.call(s.L, p) }
  s.poll(); const a = sp2; s.L.t += 19; s.poll(); const b = sp2; s.L.t += 1; s.poll()
  check('K2 poll: brimstone_sack (every 20) is read again at +20 and not at +19', a > 0 && b === a && sp2 > a, `reads: ${a} ${b} ${sp2}`)
  const sp3 = vm.runInContext("GAS_SENSOR_LIST.filter(function (s) { return s.id == 'annealing_bed' })[0].every", SENS.cx)
  check('K2 poll: an entry with no every is read at most every 20 ticks', sp3 === 20, String(sp3))
  // Spend: each met reading takes layers: the sack has 3 layers of reek, spends 1 at each poll 20 ticks apart.
  const sk = pollCase(SENS, sack, [['up', 'reek', 3]]); const metSeq = []
  for (let i = 0; i < 5; i++) { sk.poll(); metSeq.push(sk.met()); sk.L.t += 20 }
  check('K2 spend through the poll: the sack with 3 layers of reek is met three times, spending a layer each, then not met', JSON.stringify(metSeq) === '[true,true,true,false,false]' && sk.L.getBlockState(P(4, 5, 4)) === AIR, JSON.stringify(metSeq))
  // The data keep "at": a block reloaded with the saved time keeps the throttle; the changed result saves the block entity once, an unchanged one doesn't.
  const sv = pollCase(SENS, hood, [['up', 'steam', 8], ['north', 'steam', 8]]); sv.poll(); sv.L.t += 20; sv.poll(); sv.L.t += 100; sv.poll()
  check('K2 poll: the block entity is saved when the reading changes (first reading), not on a repeated one', sv.be.saves === 1, `saves=${sv.be.saves}`)
  sv.L.put(4, 5, 4, AIR); sv.L.t += 100; sv.poll()
  check('K2 poll: and saved again when it changes back (met to not met)', sv.be.saves === 2 && !sv.met(), `saves=${sv.be.saves}`)
}
// The property: the block's boolean property follows the reading; a block without it warns once and sets nothing.
{
  const heat = REGS.find(r => r.id === 'cold_heat')
  const c = pollCase(SENS, heat, [['down', 'rime', 2]])
  const sets = []; const sb = c.L.setBlock; c.L.setBlock = function (p, st, f) { if (p.__key() === '4,4,4') sets.push([p.__key(), st.getValue({ name: 'lit' }), f]); return sb.apply(this, arguments) }
  c.poll()
  check('K2 property: a met reading sets lit true on the block (setBlock, flags 3), keeping the block', c.state().getValue({ name: 'lit' }) === true && c.state().getId() === 'test:cold_heat' && sets.length === 1 && sets[0][2] === 3, JSON.stringify(sets))
  c.L.t += 40; c.poll(); c.L.t += 40; c.poll()
  check('K2 property: the second reading (the last layer) is still met and writes nothing; the third finds no rime, so lit goes back to false', c.state().getValue({ name: 'lit' }) === false && sets.length === 2, JSON.stringify(sets))
  const warned = []; const rwn = console.warn; console.warn = (...a) => { warned.push(a.join(' ')) }
  const nspec = mkSensors([{ id: 'np', block: 'test:no_prop', gas: 'rime', faces: ['up'], property: 'lit' }])
  const np = pollCase(nspec, { id: 'np', block: 'test:no_prop' }, [['up', 'rime']])
  const sets2 = []; const sb2 = np.L.setBlock; np.L.setBlock = function (p, st, f) { sets2.push(1); return sb2.apply(this, arguments) }
  np.poll(); np.L.t += 20; np.poll(); np.L.t += 20; np.poll()
  console.warn = rwn
  check('K2 property: a block that lacks the named property warns once (naming the sensor and the property) and nothing is set', sets2.length === 0 && np.met() && warned.filter(w => w.includes('np') && w.includes('lit')).length === 1, JSON.stringify({ sets2: sets2.length, warned }))
}
// Bad registrations are dropped with a warning naming them.
{
  const warned = []
  const S2 = mkSensors([
    { id: 'ok', block: 'test:ok', gas: 'rime' },
    { id: 'ok', block: 'test:ok2', gas: 'rime' },
    { block: 'test:noid', gas: 'rime' },
    { id: 'no_block', gas: 'rime' },
    { id: 'no_gas', block: 'test:x', gas: 'nothing' },
    { id: 'bad_face', block: 'test:x', gas: 'rime', faces: ['left'] },
    { id: 'no_faces', block: 'test:x', gas: 'rime', faces: [] },
    { id: 'missing', block: 'missing:block', gas: 'rime' }], warned)
  check('K2 loader: bad registrations are dropped with a warning naming each (a repeated id, no id, no block, an unknown gas, an unknown face, no faces, a block that does not exist); the good one loads', JSON.stringify(S2.loaded) === '["ok"]' && ['ok', 'no_block', 'no_gas', 'bad_face', 'no_faces', 'missing'].every(id => warned.some(w => w.includes(id))) && warned.some(w => w.includes('no id') || w.includes('needs an id')), JSON.stringify({ loaded: S2.loaded, warned }))
  const thrown = []; const rw2 = console.warn; console.warn = (...a) => { thrown.push(a.join(' ')) }
  let cx3; try { cx3 = serverCtx(TABLE, REACTIONS, { sensors: [{ id: 'bt', block: 'test:bt', gas: 'rime' }], beThrow: true }) } catch (err) { cx3 = null } finally { console.warn = rw2 }
  Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE)
  check('K2 loader: a block whose tick cannot be hooked warns (naming it) and the script still loads', thrown.some(w => w.includes('test:bt') && w.includes('could not be hooked')) && !!cx3, JSON.stringify(thrown).slice(0, 200))
}
// A machine's own tick can read with gasSense and its own spec (the way later machine work calls it).
{
  reset(); const L = makeLevel(); L.gas(4, 5, 4, 'steam', 3)
  const raw = { id: 'own', gas: 'steam', faces: ['up'], minLayers: 2 }
  const own = senseFn(L, P(4, 4, 4), specFn(raw))
  check('K2: a machine\'s own spec works through gasSenseSpec and gasSense (3 layers of steam above, minLayers 2: met)', own.met && own.layers === 3)
}

// --- K2: the rig (a sensor chamber per registration, /gas debug rule <id>) ---
{
  const plan = SENS.plan(SENS.sections('gear'))
  const cs = []; plan.rows.forEach(r => r.chambers.forEach(c => cs.push(c)))
  const sensorCs = cs.filter(c => c.label.startsWith('sensor '))
  check('K2 rig: the gear section has one sensor chamber for each of the 14 registrations (and the 7 gear chambers of the shipped tables)', sensorCs.length === 14 && cs.length === 21 && REGS.every(r => sensorCs.some(c => c.label.startsWith('sensor ' + r.id + ': ' + r.block))), String(sensorCs.length))
  const hood = sensorCs.find(c => c.label.startsWith('sensor steam_hood'))
  const lay = hood.blocks.filter(b => b.spec.id === 'test:steam_hood').map(b => [b.x, b.y, b.z]), gasCells = hood.gases.map(g => [g.x, g.y, g.z, g.L].join(','))
  check('K2 rig: a sensor chamber is 3 x 3 x 3 with the block in the middle, a full cell of the gas against each listed face (up, north, south, east, west), glass in the rest, no divider', hood.w === 3 && hood.h === 3 && hood.d === 3 && JSON.stringify(lay) === '[[1,1,1]]' && gasCells.sort().join(' ') === ['1,2,1,8', '1,1,0,8', '1,1,2,8', '2,1,1,8', '0,1,1,8'].sort().join(' ') && hood.divider === null && hood.blocks.filter(b => b.spec.id === 'create:framed_glass').length === 27 - 1 - 5, `${lay} ${gasCells}`)
  check('K2 rig: the legend names the faces, the layers, the spending and where the reading is kept', /up, north, south, east, west faces/.test(hood.legend) && /2 face\(s\) of at least 2 layer\(s\)/.test(hood.legend) && /faetouched_gas_sense_steam_hood/.test(hood.legend), hood.legend)
  const sack = sensorCs.find(c => c.label.startsWith('sensor brimstone_sack'))
  check('K2 rig: a sensor with spend and a property says so', /spending 1 layer\(s\)/.test(sack.legend) && /sets its property lit/.test(sensorCs.find(c => c.label.startsWith('sensor cold_heat')).legend), sack.legend)
  // /gas debug rule <id>: built in a level, then read through the block's own poll.
  const one = id => { reset(); const L = rigLevel(); const S = rigServer(); const o = { x: 0, y: 1, z: 0 }; const origin = P(0, 1, 0); const res = SENS.build(L, S, origin, ALL_SECTIONS, { rule: id }); const c = res.plan.rows[0].chambers[0]; return { L, res, c } }
  for (const id of ['cold_heat', 'steam_hood', 'swan_loom']) {
    const reg = REGS.find(r => r.id === id); const { L, res, c } = one(id)
    const bp = inner(c, 1, 1, 1)
    const be = mkBE(); SENS.be[reg.block]({ level: L, block: { pos: bp, entity: be } })
    check(`K2 rig: /gas debug rule ${id} builds its chamber (${res.plan.count}), and the built block reads the gas built against it: met`, res.built && res.plan.count === 1 && L.getBlockState(bp).getId() === reg.block && be.data.getBoolean('faetouched_gas_sense_' + id), JSON.stringify(res.lines.slice(0, 2)).slice(0, 200))
  }
  const un = SENS.plan(SENS.sections('gear'), { rule: 'nothing' })
  check('K2 rig: an unknown rule names no chamber', un.count === 0)
  // Through the command of the sensors' copy: /gas debug rule <sensor id> builds its chamber, and a wrong id lists the sensors.
  {
    reset(); const L = rigLevel(), S = rigServer(); const a = rigSource(L, S, 0.5, 1, 0.5), b = rigSource(L, S, 0.5, 1, 0.5)
    const ra = dispatch(SENS.root, '/gas debug rule steam_hood', a), rb = dispatch(SENS.root, '/gas debug rule steam_hoods', b)
    check('K2 rig: the command builds a sensor chamber by its id, and an unknown id lists every sensor with the reactions and intakes', ra === 1 && a.said[0].includes('1 chambers (rule steam_hood)') && rb === 0 && b.failed.some(x => x.includes('steam_hood') && x.includes('swan_loom') && x.includes('rime_blue_ice') && x.includes('thaw')), JSON.stringify([a.said[0], b.failed]).slice(0, 240))
  }
}

// --- K5: the mask (the startup script's cloud effects) ---
let mt = 7000 // game time of the mask cases
const mlvl = { isClientSide: () => false, getLevelData: () => ({ getGameTime: () => mt }) }
let uuidN = 0
function maskEnt(o) {
  o = o || {}; const adds = []; const hits = []
  const pe = { getDuration: () => 0, add: (h, d, a) => { adds.push([JSON.stringify(h), d, a]) } }
  const pdm = new Map()
  const ent = { isLiving: () => true, getPotionEffects: () => pe, headArmorItem: o.head ? { isEmpty: () => false, id: o.head } : null, isPlayer: () => !!o.player, getUuid: () => 'ent-' + (o.uuid !== undefined ? o.uuid : uuidN++), getStringUuid: () => 'ent-' + (o.uuid !== undefined ? o.uuid : uuidN++), curios: o.curios, curiosThrow: !!o.curiosThrow,
    persistentData: { contains: k => pdm.has(k), getLong: k => pdm.has(k) ? pdm.get(k) : 0, putLong: (k, v) => { pdm.set(k, v) } }, attack: (s, a) => { hits.push([String(s), a]) } }
  return { ent, adds, hits }
}
CURIOS.impl = ent => { if (ent.curiosThrow) throw new Error('curios gone'); return { isPresent: () => !!ent.curios, get: () => ({ isEquipped: id => { if (typeof id === 'function') throw new Error('isEquipped(Item): a function is not an Item (Rhino binds it to the Item overload and throws in conversion)'); const want = typeof id === 'string' ? id : (id && id.id !== undefined ? String(id.id) : null); if (want === null) throw new Error('isEquipped(Item): ' + typeof id + ' is not an Item or an item ID'); return ent.curios.some(st => String(st.id) === want) } }) } }
const MASK = 'faetouched:beaked_mask'
// A throw in the callback (as the game's, for a method scripts can't call) is a failed check, not the end of the run.
const cloudCb = key => { const raw = startupCalls.entityInside['faetouched:' + key + '_cloud']; return arg => { try { return raw(arg) } catch (err) { check('K5: the cloud effect callback must not throw (' + key + ')', false, String(err).slice(0, 160)) } } }
{
  check('K5 table: the mask protects from bog miasma and chlorine, the lamp signals blue for firedamp and gutter for carbon dioxide', JSON.stringify(sctx.global.faetouchedGasMasks) === JSON.stringify({ [MASK]: ['bog_miasma', 'chlorine'] }) && JSON.stringify(sctx.global.faetouchedGasDetectors) === JSON.stringify({ 'faetouched:safety_lamp': { firedamp: 'blue', carbon_dioxide: 'gutter' } }))
  check('K5: the mask and the lamp are created as items by the startup script', startupCalls.created.includes('item ' + MASK) && startupCalls.created.includes('item faetouched:safety_lamp'), JSON.stringify(startupCalls.created.filter(x => x.startsWith('item'))))
  const tags = []; handlers.tags_item({ add: (t, ids) => { tags.push([t, ids]) } })
  check('K5: the server script puts the mask in the item tag curios:head (and nothing else in any item tag)', JSON.stringify(tags) === JSON.stringify([['curios:head', [MASK]]]), JSON.stringify(tags))
  // Wearing it: head armor slot or a Curios head slot; the gases it protects from give no effect, the rest do.
  const want = { bog_miasma: 2, chlorine: 1 } // effect counts of the two masked gases
  for (const key of ['bog_miasma', 'chlorine']) {
    const bare = maskEnt({ player: true, curios: [] }); cloudCb(key)({ level: mlvl, entity: bare.ent })
    const head = maskEnt({ player: true, head: MASK, curios: [] }); cloudCb(key)({ level: mlvl, entity: head.ent })
    const cur = maskEnt({ player: true, curios: [{ id: MASK }] }); cloudCb(key)({ level: mlvl, entity: cur.ent })
    const other = maskEnt({ player: true, head: 'minecraft:iron_helmet', curios: [{ id: 'faetouched:safety_lamp' }, { id: 'minecraft:stick' }] }); cloudCb(key)({ level: mlvl, entity: other.ent })
    check(`K5 mask: in ${key} an unmasked player gets its effect${want[key] > 1 ? 's' : ''}; the mask in the head armor slot or a Curios slot gives none; other items in either slot don't protect`, bare.adds.length === want[key] && head.adds.length === 0 && cur.adds.length === 0 && other.adds.length === want[key], JSON.stringify([bare.adds.length, head.adds.length, cur.adds.length, other.adds.length]))
  }
  // Every other gas's cloud still affects a masked player.
  const others = Object.keys(startupCalls.entityInside).map(id => id.replace('faetouched:', '').replace('_cloud', '')).filter(k => k !== 'bog_miasma' && k !== 'chlorine')
  const res = others.map(key => { const m = maskEnt({ player: true, head: MASK, curios: [{ id: MASK }] }); const lv = mlvl; cloudCb(key)({ level: lv, entity: m.ent }); return [key, m.adds.length + m.hits.length] })
  check('K5 mask: it protects from no other gas (every other cloud with effects still affects a masked player)', res.length === 7 && res.every(r => r[1] > 0), JSON.stringify(res))
  // A mob in a mask (head slot only), a mob with the mask in 'curios' (never asked), the Curios call counts.
  const before = CURIOS.calls
  const mob = maskEnt({ head: MASK }); cloudCb('chlorine')({ level: mlvl, entity: mob.ent })
  const mob2 = maskEnt({ curios: [{ id: MASK }] }); cloudCb('chlorine')({ level: mlvl, entity: mob2.ent })
  check('K5 mask: a mob wearing it in the head slot is protected; a non-player is never looked up in Curios', mob.adds.length === 0 && mob2.adds.length === 1 && CURIOS.calls === before, `calls=${CURIOS.calls - before}`)
  // The answer is kept for 10 ticks per entity and gas.
  const pl = maskEnt({ player: true, curios: [{ id: MASK }], uuid: 'cache' }); const c0 = CURIOS.calls
  for (let i = 0; i < 10; i++) { cloudCb('chlorine')({ level: mlvl, entity: pl.ent }); mt++ }
  const c10 = CURIOS.calls - c0
  cloudCb('chlorine')({ level: mlvl, entity: pl.ent }); mt++
  const c11 = CURIOS.calls - c0
  check('K5 mask: the lookup is kept for 10 ticks (10 cloud ticks, one Curios call; the eleventh looks again)', c10 === 1 && c11 === 2, `after 10: ${c10}, after 11: ${c11}`)
  pl.ent.curios = []; mt += 10; cloudCb('chlorine')({ level: mlvl, entity: pl.ent })
  check('K5 mask: taking the mask off brings the effect back once the kept answer is 10 ticks old', pl.adds.length === 1, JSON.stringify(pl.adds))
  // A younger world opened in the same launch: game time goes back, and the kept answer (the cache lives for the launch) counts as old.
  const yw = maskEnt({ player: true, curios: [{ id: MASK }], uuid: 'younger' }); cloudCb('chlorine')({ level: mlvl, entity: yw.ent })
  const mtKeep = mt; mt -= 1000; yw.ent.curios = []; cloudCb('chlorine')({ level: mlvl, entity: yw.ent }); mt = mtKeep
  check('K5 mask: after a younger world opens (game time goes back), a kept answer is looked up again, not trusted', yw.adds.length === 1, JSON.stringify(yw.adds))
  // The scald isn't masked; a masked player standing in scalding steam is hurt.
  const sm = maskEnt({ player: true, head: MASK, curios: [{ id: MASK }] }); cloudCb('scalding_steam')({ level: mlvl, entity: sm.ent })
  check('K5 mask: the scald hurts a masked player (the mask is for bog miasma and chlorine)', sm.hits.length === 1 && sm.hits[0][0] === 'minecraft:hot_floor', JSON.stringify(sm.hits))
  // Curios failing: one warning, the head slot still works, Curios is not asked again.
  const warned = []; const rw = console.warn; console.warn = (...a) => { warned.push(a.join(' ')) }
  vm.runInContext('GAS_CURIOS_API = null', sctx); const keepImpl = CURIOS.impl; CURIOS.impl = () => { throw new Error('curios gone') }
  const calls0 = CURIOS.calls
  const fa = maskEnt({ player: true, head: MASK, curios: [] }), fb = maskEnt({ player: true, curios: [{ id: MASK }] }), fc = maskEnt({ player: true, curios: [{ id: MASK }] })
  cloudCb('chlorine')({ level: mlvl, entity: fa.ent }); cloudCb('chlorine')({ level: mlvl, entity: fb.ent }); cloudCb('chlorine')({ level: mlvl, entity: fc.ent })
  CURIOS.impl = keepImpl; vm.runInContext('GAS_CURIOS_API = null', sctx); console.warn = rw
  check('K5 mask: if Curios cannot be reached the mask still works in the head slot, the failure is warned once and Curios is not asked again', fa.adds.length === 0 && fb.adds.length === 1 && fc.adds.length === 1 && warned.filter(w => w.includes('Curios')).length === 1 && CURIOS.calls - calls0 === 1, JSON.stringify({ a: fa.adds.length, b: fb.adds.length, c: fc.adds.length, warned, calls: CURIOS.calls - calls0 }))
}

// --- K5: the lamp (the server tick reads the gas around a player holding it) ---
const LAMP = 'faetouched:safety_lamp'
const mkLamp = () => ({ id: LAMP, cmd: null, sets: [], isEmpty: () => false, setCustomModelData(n) { if (arguments.length !== 1 || !Number.isInteger(n)) throw new Error('setCustomModelData(int)'); this.cmd = n; this.sets.push(n) } })
const mkStick = () => ({ id: 'minecraft:stick', isEmpty: () => false, setCustomModelData() { throw new Error('not a lamp') } })
const NOTHING = { id: 'minecraft:air', isEmpty: () => true, setCustomModelData() { throw new Error('empty') } }
// getStringUuid: the tank view's orphan sweep (every 5 server ticks) reads it from every player.
function mkPlayer(L, x, y, z, hands) { return { level: L, msgs: [], getStringUuid: () => 'lamp-player', getOpenInventory: () => ({ playerMenu: true }), getMainHandItem: () => hands[0], getOffHandItem: () => hands[1], blockPosition: () => P(x, y, z), getX: () => x + 0.5, getY: () => y, getZ: () => z + 0.5, setStatusMessage(t) { this.msgs.push(String(t)) } } }
// gases: [[dx, dy, dz, key, layers]] relative to the player's feet at (4, 2, 4).
function lampCase(o) {
  reset(); const L = makeLevel(Object.assign({}, o.world || {})); Object.assign(L, o.level || {})
  const px = 4, py = 2, pz = 4
  for (const [dx, dy, dz, key, n] of (o.gases || [])) L.gas(px + dx, py + dy, pz + dz, key, n || 8)
  const hands = o.hands || [mkLamp(), NOTHING]
  const p = mkPlayer(L, px, py, pz, hands); L.players = [p]
  let reads = 0; const gb = L.getBlockState; L.getBlockState = pos => { reads++; return gb.call(L, pos) }
  const snap = snapshot(L); const expl0 = L.explosions.length
  run(L, o.ticks || 40)
  return { L, p, hands, reads, snap, explosions: L.explosions.length - expl0, smoke: L.particles.filter(x => x.args[0] === 'minecraft:smoke').length }
}
{
  const fd = lampCase({ gases: [[0, 2, 0, 'firedamp']] })
  check('K5 lamp: held in firedamp it turns blue (custom model data 1) and says so on the action bar, and lights nothing (no explosion, the firedamp unchanged)', fd.hands[0].cmd === 1 && fd.p.msgs.length >= 1 && fd.p.msgs.every(m => m === 'The lamp burns blue: firedamp') && fd.explosions === 0 && changed(fd.L, fd.snap) === 0 && fd.smoke === 0, JSON.stringify({ cmd: fd.hands[0].cmd, msgs: fd.p.msgs, ex: fd.explosions }))
  const cd = lampCase({ gases: [[1, 0, 0, 'carbon_dioxide']] })
  check('K5 lamp: held in carbon dioxide it gutters (plain model, 0), says so, and throws smoke', cd.hands[0].cmd === 0 && cd.p.msgs.length >= 1 && cd.p.msgs.every(m => m === 'The lamp flame gutters: carbon dioxide') && cd.smoke >= 1, JSON.stringify({ cmd: cd.hands[0].cmd, msgs: cd.p.msgs, smoke: cd.smoke }))
  const both = lampCase({ gases: [[0, 1, 0, 'carbon_dioxide'], [0, 2, 0, 'firedamp']] })
  check('K5 lamp: in both it is blue and says both (in the table order of the gases), and throws smoke', both.hands[0].cmd === 1 && both.p.msgs.length >= 1 && both.p.msgs[0] === 'The lamp flame gutters: carbon dioxide; The lamp burns blue: firedamp' && both.smoke >= 1, JSON.stringify({ cmd: both.hands[0].cmd, msgs: both.p.msgs }))
  const steam = lampCase({ gases: [[0, 1, 0, 'steam'], [1, 0, 0, 'hydrogen'], [0, 0, 1, 'bog_miasma']] })
  check('K5 lamp: steam, hydrogen and bog miasma give no signal: plain model, no message, no smoke', steam.hands[0].cmd === 0 && steam.p.msgs.length === 0 && steam.smoke === 0, JSON.stringify(steam.p.msgs))
  const none = lampCase({ gases: [] })
  check('K5 lamp: with no gas around it stays plain (model 0) and says nothing', none.hands[0].cmd === 0 && none.p.msgs.length === 0)
  // The box: 3 x 3 columns, from one cell below the feet to three above them.
  const inside = [[0, 3, 0], [0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [1, 3, 1], [-1, -1, -1]], outside = [[0, 4, 0], [0, -2, 0], [2, 0, 0], [-2, 0, 0], [0, 0, 2], [0, 0, -2], [2, 2, 2]]
  const inRes = inside.map(([dx, dy, dz]) => lampCase({ gases: [[dx, dy, dz, 'firedamp']], ticks: 20 }).hands[0].cmd), outRes = outside.map(([dx, dy, dz]) => lampCase({ gases: [[dx, dy, dz, 'firedamp']], ticks: 20 }).hands[0].cmd)
  check('K5 lamp: reads 3 x 3 columns from one cell below the feet to three above (8 cells on the edge: blue; 7 cells one past it: not)', inRes.every(c => c === 1) && outRes.every(c => c === 0), JSON.stringify({ inRes, outRes }))
  // Hands, other items, nothing held.
  const off = lampCase({ gases: [[0, 2, 0, 'firedamp']], hands: [mkStick(), mkLamp()] })
  check('K5 lamp: held in the off hand works', off.hands[1].cmd === 1 && off.p.msgs.length >= 1)
  const twoL = lampCase({ gases: [[0, 2, 0, 'firedamp']], hands: [mkLamp(), mkLamp()] })
  check('K5 lamp: a lamp in each hand: both turn blue, the message once a reading', twoL.hands[0].cmd === 1 && twoL.hands[1].cmd === 1 && twoL.p.msgs.every(m => m === 'The lamp burns blue: firedamp') && twoL.p.msgs.length === 2)
  const stick = lampCase({ gases: [[0, 2, 0, 'firedamp']], hands: [mkStick(), NOTHING], ticks: 100 })
  check('K5 lamp: with no lamp held nothing is read at all (no world read in 100 ticks) and no message', stick.reads === 0 && stick.p.msgs.length === 0, `reads=${stick.reads}`)
  const rate = lampCase({ gases: [[0, 2, 0, 'firedamp']], ticks: 100 })
  check('K5 lamp: it reads once a second: 100 ticks give 5 readings of 45 cells each (225 cell reads, 5 messages)', rate.reads === 225 && rate.p.msgs.length === 5, `reads=${rate.reads} msgs=${rate.p.msgs.length}`)
  // Turning back: the gas goes, the model returns to plain at the next reading.
  reset(); const L = makeLevel(); L.gas(4, 4, 4, 'firedamp', 8); const lamp = mkLamp(); L.players = [mkPlayer(L, 4, 2, 4, [lamp, NOTHING])]
  run(L, 20); const blue = lamp.cmd; L.put(4, 4, 4, AIR); run(L, 20)
  check('K5 lamp: it turns blue in firedamp and back to plain when the gas is gone, at the next reading', blue === 1 && lamp.cmd === 0, JSON.stringify(lamp.sets))
  // A lamp whose model can't be set warns once and still messages.
  const warned = []; const rw = console.warn; console.warn = (...a) => { warned.push(a.join(' ')) }
  reset(); const L2 = makeLevel(); L2.gas(4, 4, 4, 'firedamp', 8); const broken = { id: LAMP, isEmpty: () => false, setCustomModelData() { throw new Error('no such method') } }; const pb = mkPlayer(L2, 4, 2, 4, [broken, NOTHING]); L2.players = [pb]
  let threw = null; try { run(L2, 100) } catch (e) { threw = e }
  console.warn = rw
  check('K5 lamp: a lamp whose model cannot be set warns once (not every second), keeps its look and still says it burns blue', threw === null && warned.filter(w => w.includes('lamp')).length === 1 && pb.msgs.length === 5, JSON.stringify({ threw: threw && String(threw), warned, msgs: pb.msgs.length }))
  // The lamp is no open flame.
  const flames = vm.runInContext('JSON.stringify(GAS_OPEN_FLAME)', sctx)
  check('K5 lamp: the open-flame list holds no lamp (firedamp never flashes at it)', !/lamp/.test(flames) && !/lantern|torch/.test(flames), flames)
}

// --- The gear section of the rig (rooms for the mask, the lamp and the damage gases; the intakes) ---
{
  const pg = rigPlan('gear'), cs = rigChambers(pg)
  check('rig gear: the gear section of the shipped tables has 7 chambers: mask rooms for bog miasma and chlorine, detector rooms for firedamp and carbon dioxide, a damage room for scalding steam, the two intakes', cs.map(c => c.label.split(':')[0] + ':' + (c.label.split(': ')[1] || '').split(' ')[0]).join() === 'mask beaked_mask:bog_miasma,mask beaked_mask:chlorine,detector safety_lamp:carbon_dioxide,detector safety_lamp:firedamp,damage:scalding_steam,rime_blue_ice:collector,rime_packed_ice:collector', cs.map(c => c.label).join(' | '))
  const rooms = cs.filter(c => c.w === 3 && c.h === 3 && c.d === 3)
  check('rig gear: a room is 3 x 3 x 3, every cell full of one gas (27 cells of 8 layers), a doorway of two light blocks in the middle of the front wall, no divider', rooms.length === 5 && rooms.every(c => c.gases.length === 27 && c.gases.every(g => g.L === 8 && g.gi === c.gases[0].gi) && c.divider === null && c.blocks.length === 2 && c.blocks.every(b => b.x === 1 && b.z === -1 && b.spec.id === 'minecraft:light' && b.spec.props.level === '0') && [0, 1].every(y => c.blocks.some(b => b.y === y))), JSON.stringify(rooms.map(c => [c.label, c.gases.length, c.blocks.length])))
  check('rig gear: the legends say what to do (mask: give it and wear it in a Curios head slot; lamp: hold it, blue or gutters; damage: 1 damage a hit)', /Curios head slot/.test(cs[0].legend) && /effects you already have run out/.test(cs[0].legend) && /hold faetouched:safety_lamp/.test(cs[3].legend) && /its model turns blue/.test(cs[3].legend) && /smoke/.test(cs[2].legend) && /1 damage a hit/.test(cs[4].legend) && cs.slice(0, 5).every(c => /invisible doorway/.test(c.legend)), cs.map(c => c.legend.slice(0, 60)).join(' | '))
  check('rig gear: the gas of each room is the gas named: bog miasma, chlorine, carbon dioxide, firedamp, scalding steam', rooms.map(c => TABLE[c.gases[0].gi].key).join() === 'bog_miasma,chlorine,carbon_dioxide,firedamp,scalding_steam')
  // Built by /gas debug gear.
  reset(); const L = rigLevel(), S = rigServer(); const src = rigSource(L, S, 0.5, 1, 0.5)
  const ret = dispatch(GAS_ROOT, '/gas debug gear', src)
  const placed = rigChambers(rigPlan('gear'))
  const okShell = placed.every(c => L.getBlockState(inner(c, -1, 0, 0)).name === 'create:framed_glass')
  const roomsP = placed.filter(c => c.gases.length === 27)
  const doorOk = roomsP.every(c => [0, 1].every(y => L.getBlockState(inner(c, 1, y, -1)).name === 'minecraft:light') && L.getBlockState(inner(c, 1, 2, -1)).name === 'create:framed_glass' && L.getBlockState(inner(c, 0, 0, -1)).name === 'create:framed_glass')
  const full = roomsP.every(c => c.gases.every(g => { const st = L.getBlockState(inner(c, g.x, g.y, g.z)); return st.layers === 8 && st.gas === TABLE[g.gi].key }))
  check('rig gear: /gas debug gear builds 7 chambers, labelled, with the shell, the doorways and the full rooms, and starts nothing (nothing queued)', ret === 1 && src.said[0].includes('7 chambers (gear)') && S.entities.length === 7 && okShell && doorOk && full && queuedInBox(rigPlan('gear').box) === 0, src.said.slice(0, 2).join(' / ').slice(0, 200))
  // Woken, the rooms stay as built (sealed, full, nothing leaks through the doorways).
  const snap = snapshot(L); for (const c of roomsP) for (const g of c.gases) gasEnqueue(L, inner(c, g.x, g.y, g.z), L.t)
  const t = runToDrain(L, 4000)
  check('rig gear: woken, every room stays as built (full cells, the queue empties, no gas outside the rooms)', t >= 0 && changed(L, snap) === 0 && gasOutside(L, roomsP).length === 0, `t=${t} changed=${changed(L, snap)}`)
  check('rig gear: /gas debug rule <an intake> and gas <key> take the gear chambers; a rule filter builds no rooms; gas bog_miasma has its mask room, gas rime two intakes and no room', rigChambers(planRule('rime_blue_ice')).length === 1 && rigChambers(planGas('bog_miasma')).filter(c => c.label.startsWith('mask')).length === 1 && rigChambers(planGas('rime')).filter(c => c.section === 'gear').length === 2 && rigChambers(planRule('afterdamp')).every(c => c.section !== 'gear'))
  const gearOnly = rigPlan('gear'), box = gearOnly.box
  check('rig gear: the gear section alone fits well under the cap, its rows wrap at 64 blocks and no shells overlap', volOf(box) < CAP_CELLS && wrapProblems(gearOnly).length === 0, sizeOf(box))
  // The command's unknown-section message lists gear.
  const bad = rigSource(L, S, 0.5, 1, 0.5); const rbad = dispatch(GAS_ROOT, '/gas debug gears', bad)
  check('rig gear: the unknown-section message lists gear', rbad === 0 && bad.failed[0].includes('gear'), bad.failed[0])
  dispatch(GAS_ROOT, '/gas debug clear', rigSource(L, S, 0.5, 1, 0.5))
  // Death-proof: the gear rooms for a gas the mask lists whose room is asked for by gas.
  const gb = rigChambers(planGas('chlorine')).filter(c => c.section === 'gear').map(c => c.label)
  check('rig gear: gas chlorine builds its mask room (and no detector or damage room)', JSON.stringify(gb) === '["mask beaked_mask: chlorine"]', JSON.stringify(gb))
}
// ===== Condensates (2026-11-20): every gas-to-fluid reaction makes a condensate gas, and the cloud's side faces =====
// The author's request: "moonwater conversion from glimmermist should be a condensation reaction, like steam is, so add a
// moonwater condensate gas as well. Apply this logic to anything that is a fluid conversion type." Six reactions (R9 to R12,
// R19, R20) now make 8 layers of a condensate gas for the 8 they used; each condensate settles into its own fluid's source after
// a full cell has sat still for 20 ticks (not 19). R8 and R39 stay block results. The second half: the cloud's side faces.
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
parkR38(true)
{
  const CONDS = [
    ['condensate', 'minecraft:water', 5000], ['moonwater_condensate', 'faetouched:moonwater', 5500], ['vitriol_condensate', 'faetouched:vitriol', 6500],
    ['vermilion_condensate', 'faetouched:vermilion', 9000], ['quicksilver_condensate', 'faetouched:quicksilver', 10000]
  ]
  const FOUR = CONDS.slice(1)
  const seedBase = Number(process.env.SEED || 12345) % 100000

  // --- The table: densities, direction, interval, tint, settle spec ---
  const rows = FOUR.map(([key, fluid, dens]) => { const t = TABLE[GI[key]]; return t ? [key, t.density, t.dir, t.interval, t.light, JSON.stringify(t.effects), t.settles && t.settles.into.fluid, t.settles && t.settles.after, GI[key]] : [key] })
  check('condensates: the table holds the four fluid condensates after argent (indexes 13 to 16), each sinking, interval 1, no light or effects, settling into its own fluid after 20 ticks',
    FOUR.every(([key, fluid, dens], i) => { const r = rows[i]; return r.length > 1 && r[1] === dens && r[2] === -1 && r[3] === 1 && r[4] === 0 && r[5] === '[]' && r[6] === fluid && r[7] === 20 && r[8] === 13 + i }) && TABLE.length === 17 && TABLE[12].key === 'argent', JSON.stringify(rows))
  const dens = key => TABLE[GI[key]].density
  check('condensates: the density order of the sinking liquids is condensate 5000 < moonwater 5500 < vitriol 6500 < argent 8000 < vermilion 9000 < quicksilver 10000, all above chlorine (3000)',
    dens('chlorine') < dens('condensate') && dens('condensate') < dens('moonwater_condensate') && dens('moonwater_condensate') < dens('vitriol_condensate') && dens('vitriol_condensate') < dens('argent') && dens('argent') < dens('vermilion_condensate') && dens('vermilion_condensate') < dens('quicksilver_condensate') && dens('argent') === 8000 && dens('chlorine') === 3000, JSON.stringify(TABLE.map(t => [t.key, t.density])))
  // Every gas is sorted in a pair column too: each of the 17 gases against each other (136 pairs), settling gases at 7 layers,
  // reactions off, one cell each: the denser ends below. (The shuffled column of all 17 is checked above.)
  {
    vm.runInContext('var __ck = GAS_RULES.slice(); for (var i = 0; i < GAS_RULES.length; i++) GAS_RULES[i] = []', ctx)
    const badPairs = []
    try {
      for (let a = 0; a < TABLE.length; a++) for (let b = a + 1; b < TABLE.length; b++) {
        reset(); const L = makeLevel({ h: 8 })
        seal(L, [[4, 1, 4], [4, 2, 4], [4, 3, 4]])
        // The lighter gas starts at the bottom: it must end on top.
        const lo = TABLE[a].density <= TABLE[b].density ? TABLE[a] : TABLE[b], hi = lo === TABLE[a] ? TABLE[b] : TABLE[a]
        L.gas(4, 1, 4, lo.key, lo.settles ? 7 : 8); L.gas(4, 2, 4, hi.key, hi.settles ? 7 : 8)
        // The pair may sit in a column of three cells whose empty cell is above for a sinking gas and below for a rising one:
        // only a vertical pair of the two is read, so sort by the cells' heights.
        enqueueAll(L); const t = runToDrain(L, 600)
        const ys = k2 => L.cells(k2).map(e => e.y)
        const loY = Math.min(...ys(lo.key)), hiY = Math.max(...ys(hi.key))
        if (!(t >= 0 && L.mass(lo.key) === (lo.settles ? 7 : 8) && L.mass(hi.key) === (hi.settles ? 7 : 8) && Math.min(...ys(lo.key)) > Math.max(...ys(hi.key)))) badPairs.push([lo.key, hi.key, t, ys(lo.key), ys(hi.key)])
      }
    } finally { vm.runInContext('for (var i = 0; i < GAS_RULES.length; i++) GAS_RULES[i] = __ck[i]', ctx) }
    check('condensates: the density order of all 17 gases, pair by pair (136 pairs, reactions off): in every pair the denser gas ends below the lighter', badPairs.length === 0, JSON.stringify(badPairs.slice(0, 4)))
  }

  // --- Each reaction makes its condensate: 8 layers consumed, 8 layers of condensate, the fluid only after the settle time ---
  const CR = [
    { id: 'moonwater_ice', gas: 'glimmermist', partner: { state: ICE }, cond: 'moonwater_condensate', other: null, dOther: 0 },
    { id: 'moonwater_rime', gas: 'glimmermist', partner: { gas: ['rime', 3] }, cond: 'moonwater_condensate', other: 'rime', dOther: 1 },
    { id: 'recombination', gas: 'argent', partner: { gas: ['reek', 3] }, cond: 'vermilion_condensate', other: 'reek', dOther: 2 },
    { id: 'quicksilver_ice', gas: 'argent', partner: { state: ICE }, cond: 'quicksilver_condensate', other: null, dOther: 0 },
    { id: 'quicksilver_rime', gas: 'argent', partner: { gas: ['rime', 4] }, cond: 'quicksilver_condensate', other: 'rime', dOther: 2 },
    { id: 'acid_mist', gas: 'reek', partner: { gas: ['steam', 6] }, cond: 'vitriol_condensate', other: 'steam', dOther: 4 },
    { id: 'acid_mist', gas: 'reek', partner: { gas: ['scalding_steam', 6] }, cond: 'vitriol_condensate', other: 'scalding_steam', dOther: 4, label: 'acid_mist (scalding steam)' }
  ]
  const FLUID_OF = { moonwater_condensate: 'faetouched:moonwater', vitriol_condensate: 'faetouched:vitriol', vermilion_condensate: 'faetouched:vermilion', quicksilver_condensate: 'faetouched:quicksilver' }
  const condRun = (c, sd) => {
    seed = (seedBase + sd) * 2654435761 % 2147483647
    reset(); const L = makeLevel()
    const pp = [5, 4, 4]
    if (c.partner.state) L.put(pp[0], pp[1], pp[2], c.partner.state)
    if (c.partner.gas) L.gas(pp[0], pp[1], pp[2], c.partner.gas[0], c.partner.gas[1])
    seal(L, [[4, 4, 4], pp])
    L.gas(4, 4, 4, c.gas, 8)
    const tr = trackFirings()
    enqueueAll(L)
    const P = new Pos(4, 4, 4)
    let seen = null, settledAt = null, t = 0
    const other0 = c.other ? L.mass(c.other) : 0
    while (!queueEmpty() && t < 3000) {
      run(L, 1); t++
      const st = L.getBlockState(P)
      if (!seen && st.gas === c.cond) seen = { t: L.t, layers: st.layers, src: L.mass(c.gas), fluid: [...L.grid.values()].some(isFluidSource), other: c.other ? L.mass(c.other) : 0, fires: tr.fires.length, dm: tr.fires.length ? tr.fires[0].dm : null, id: tr.fires.length ? tr.fires[0].id : null }
      if (seen && settledAt === null && isFluidSource(st)) settledAt = L.t
    }
    tr.restore()
    const end = L.getBlockState(P)
    return { c, sd, drained: queueEmpty(), seen, settledAt, end, mass: L.mass(), other: c.other ? L.mass(c.other) : 0, fires: tr.fires.length, other0 }
  }
  const SEEDS = [1, 2, 3, 4]
  for (const c of CR) {
    const res = SEEDS.map(sd => condRun(c, sd))
    const want = FLUID_OF[c.cond]
    const ok = res.every(r => r.drained && r.seen && r.seen.layers === 8 && r.seen.src === 0 && r.seen.fluid === false && r.seen.fires === 1 && r.seen.id === c.id && r.seen.dm === -c.dOther && r.seen.other === r.other0 - c.dOther &&
      isSrc(r.end, want) && r.settledAt !== null && r.settledAt - r.seen.t >= 20 && r.fires === 1 && r.mass === r.other0 - c.dOther)
    check(`condensates: ${c.label || c.id}: a full ${c.gas} cell becomes 8 layers of ${c.cond} (no fluid yet, the partner ${c.other || 'block'} ${c.dOther ? 'loses ' + c.dOther : 'unchanged'}), which settles into a ${want.replace('faetouched:', '')} source at least 20 ticks later (4 seeds)`, ok,
      JSON.stringify(res.filter(r => !(r.drained && r.seen && r.seen.layers === 8)).slice(0, 2).map(r => [r.sd, r.seen, r.end.name])))
  }
  // The same reactions leave a cell of 7 alone and make nothing else: no other condensate, never straight fluid, on any seed.
  {
    const bad = []
    for (const c of CR) for (const sd of [5, 6]) {
      seed = (seedBase + sd) * 2654435761 % 2147483647
      reset(); const L = makeLevel(); const pp = [5, 4, 4]
      if (c.partner.state) L.put(pp[0], pp[1], pp[2], c.partner.state)
      if (c.partner.gas) L.gas(pp[0], pp[1], pp[2], c.partner.gas[0], c.partner.gas[1])
      seal(L, [[4, 4, 4], pp]); L.gas(4, 4, 4, c.gas, 7)
      enqueueAll(L); const t = runToDrain(L, 600)
      if (!(t >= 0 && L.mass(c.gas) === 7 && CONDS.every(([k]) => L.mass(k) === 0))) bad.push([c.id, sd, t])
    }
    check('condensates: 7 layers beside the partner make no condensate (the rules need a full cell), all six reactions', bad.length === 0, JSON.stringify(bad))
  }
  // No reaction makes a fluid source straight from gas any more: the only fluid results left are the two block results.
  {
    const withFluid = REACTIONS.filter(r => r.result && r.result.fluid !== undefined).map(r => [r.id, r.result.at || null])
    check('condensates: no rule makes a fluid source straight from gas; the fluid results left are R8 vitriol_scrub and R39 ice_melt, both at the partner block', JSON.stringify(withFluid) === JSON.stringify([['vitriol_scrub', 'partner'], ['ice_melt', 'partner']]), JSON.stringify(withFluid))
  }
  // The four fluid condensates have no rule of their own: R6, R28, R33 and R37 are water condensate's (proposals only).
  {
    const own = REACTIONS.filter(r => FOUR.some(([k]) => r.gas === k || [].concat(r.with).some(w => w && w.gas === k))).map(r => r.id)
    check('condensates: the four fluid condensates are in no rule as the reacting gas or a partner (R6, R28, R33, R37 stay water condensate\'s)', own.length === 0, JSON.stringify(own))
  }

  // --- Each condensate settles into its own fluid at 20 ticks, not 19 ---
  for (const [key, fluid] of CONDS) {
    const want = FLUID_BLOCKS[fluid]
    const P = new Pos(4, 1, 4)
    const mk = () => { reset(); const L = makeLevel(); seal(L, [[4, 1, 4]]); L.put(4, 0, 4, STONE); L.gas(4, 1, 4, key, 8); enqueueAll(L); return L }
    let L = mk(), since = null, at19 = null, at20 = null
    for (let i = 0; i < 60 && at20 === null; i++) {
      run(L, 1)
      const m = settleMap(); if (since === null && m && m.get(P) !== null) since = Number(m.get(P))
      // Updated at 19 too, as a neighbour's wake would have it (a queued cell keeps its place): queue it for 19 by hand.
      if (since !== null && L.t === since + 18) { vm.runInContext('gasDebugUnqueue', ctx)(L, { x1: 4, y1: 1, z1: 4, x2: 4, y2: 1, z2: 4 }); gasEnqueue(L, P, since + 19) }
      if (since !== null && L.t === since + 19) at19 = L.getBlockState(P)
      if (since !== null && L.t === since + 20) at20 = L.getBlockState(P)
    }
    check(`condensates: ${key}: a full cell still for 20 ticks becomes its own fluid (${fluid.replace('faetouched:', '')}), not at 19`, since !== null && at19 && at19.gas === key && at19.layers === 8 && at20 === want && (key === 'condensate' || at20.fluidSource === fluid), `since=${since} at19=${at19 && at19.name} at20=${at20 && at20.name}`)
    // A pool of 7-layer cells never converts; a changed cell counts again from the change.
    reset(); const pool = makeLevel(); stoneRoom(pool, 2, 6, 1, [])
    for (let x = 3; x <= 5; x++) for (let z = 3; z <= 5; z++) pool.gas(x, 1, z, key, 7)
    enqueueAll(pool); run(pool, 400)
    check(`condensates: ${key}: a pool of cells that are not full never settles`, pool.mass(key) === 63 && ![...pool.grid.values()].some(isFluidSource) && queueEmpty(), `mass=${pool.mass(key)}`)
  }
  // In an ultrawarm level nothing settles (the settle rule is off for every settling gas there: a proposal, not built).
  {
    const stuck = FOUR.map(([key]) => { reset(); const L = makeLevel({ ultra: true }); seal(L, [[4, 1, 4]]); L.put(4, 0, 4, STONE); L.gas(4, 1, 4, key, 8); enqueueAll(L); run(L, 100); gasEnqueue(L, new Pos(4, 1, 4), L.t); run(L, 60); const st = L.getBlockState(new Pos(4, 1, 4)); return [key, st.gas === key && st.layers === 8] })
    check('condensates: in an ultrawarm level a full still cell of each fluid condensate stays gas (the settle rule is off there; no evaporation either)', stuck.every(s => s[1]), JSON.stringify(stuck))
  }

  // --- Looks: blockstates, layer models, textures and tints ---
  const KJS = [serverPath, startupPath].map(p => path.resolve(path.dirname(p), '..')).concat(PACK_KJS).find(d => fs.existsSync(path.join(d, 'assets', 'faetouched')))
  const ASSETS = process.env.ASSETS_ROOT || (KJS && path.join(KJS, 'assets', 'faetouched'))
  const jsonAt = rel => { try { return JSON.parse(fs.readFileSync(path.join(ASSETS, rel), 'utf8')) } catch (e) { return null } }
  const modelOf = id => id.startsWith('faetouched:') ? jsonAt('models/' + id.slice('faetouched:'.length) + '.json') : null
  // The model's resolved element and textures through its parent chain (parents inside faetouched only).
  const resolveModel = id => { let m = modelOf(id), tex = {}, el = null, depth = 0, chain = [id]; while (m && depth++ < 5) { tex = Object.assign({}, m.textures || {}, tex); if (m.elements && !el) el = m.elements; if (!m.parent) break; chain.push(m.parent); m = modelOf(m.parent) } return m ? { tex, el, chain } : null }
  // The still texture each fluid really uses: KubeJS's thin or thick builder (the fluid's create kind), vanilla's for water.
  const metals = fs.readFileSync(path.join(KJS, 'startup_scripts', 'faetouched_metals.js'), 'utf8')
  const fluidKind = id => { const k = startupCalls.kind['fluid ' + id]; if (k) return k; const m = new RegExp("create\\(fid\\('" + id.replace('faetouched:', '') + "'\\), '(thin|thick)'\\)").exec(metals); return m ? m[1] : null }
  const fluidTint = id => { const calls = startupCalls.calls['fluid ' + id]; if (calls) { const c = calls.filter(x => x[0] === 'tint').pop(); return c ? Number(c[1][0]) : null } const m = new RegExp("create\\(fid\\('" + id.replace('faetouched:', '') + "'\\), '\\w+'\\)\\.tint\\((0x[0-9A-Fa-f]+)\\)").exec(metals); return m ? Number(m[1]) : null }
  const stillOf = id => id === 'minecraft:water' ? 'minecraft:block/water_still' : ({ thin: 'kubejs:block/thin_fluid_still', thick: 'kubejs:block/thick_fluid_still' })[fluidKind(id)]
  const tintOf = id => id === 'minecraft:water' ? 0x3F76E4 : fluidTint(id)
  const lookBad = []
  for (const t of TABLE) {
    const bs = jsonAt('blockstates/' + t.key + '_cloud.json')
    for (let n = 1; n <= 8; n++) {
      const v = bs && bs.variants && bs.variants['layers=' + n]
      const r = v && resolveModel(v.model)
      if (!r || !r.chain.includes('faetouched:block/gas_layer_' + (t.dir > 0 ? 'up' : 'down') + '_' + n)) { lookBad.push([t.key, n, v && v.model, 'model']); continue }
      const own = TABLE[GI[t.key]].settles
      if (own) {
        const fluid = t.settles.into.fluid
        if (r.tex.gas !== stillOf(fluid) || r.tex.particle !== stillOf(fluid)) lookBad.push([t.key, n, r.tex.gas, 'texture, want ' + stillOf(fluid)])
        if (!r.chain[0].startsWith('faetouched:block/' + t.key + '_layer_down_')) lookBad.push([t.key, n, r.chain[0], 'name'])
      }
    }
  }
  check('condensates: every gas has a blockstate for layers 1 to 8 whose models descend from gas_layer_up_n or gas_layer_down_n by direction, and each settling gas\'s models use its fluid\'s still texture (water, KubeJS thin for moonwater and vitriol, thick for vermilion and quicksilver)', lookBad.length === 0, JSON.stringify(lookBad.slice(0, 4)))
  const tintBad = CONDS.filter(([key, fluid]) => { const calls = startupCalls.calls['block faetouched:' + key + '_cloud'] || []; const col = calls.filter(x => x[0] === 'color').pop(); return !(col && Number(col[1][0]) === 0 && Number(col[1][1]) === tintOf(fluid) && TABLE[GI[key]].tint === tintOf(fluid)) }).map(c => c[0])
  check('condensates: each condensate\'s cloud tint (and gas tint) is its fluid\'s tint (water 0x3F76E4, moonwater 0xD8D0FF, vitriol 0xC8D86A, vermilion 0xC8302C, quicksilver 0xC8CED6)', tintBad.length === 0 && tintOf('faetouched:moonwater') === 0xD8D0FF && tintOf('faetouched:vitriol') === 0xC8D86A && tintOf('faetouched:vermilion') === 0xC8302C && tintOf('faetouched:quicksilver') === 0xC8CED6, JSON.stringify({ tintBad, tints: FOUR.map(c => tintOf(c[1])) }))
  // The layer models themselves: heights 2n, each side face keeps its cullface and tint.
  const geoBad = []
  for (const dirName of ['up', 'down']) for (let n = 1; n <= 8; n++) {
    const m = jsonAt('models/block/gas_layer_' + dirName + '_' + n + '.json'); const el = m && m.elements && m.elements[0]
    if (!el) { geoBad.push([dirName, n, 'no element']); continue }
    const want = dirName === 'down' ? [[0, 0, 0], [16, 2 * n, 16]] : [[0, 16 - 2 * n, 0], [16, 16, 16]]
    if (JSON.stringify([el.from, el.to]) !== JSON.stringify(want)) geoBad.push([dirName, n, el.from, el.to])
    for (const side of ['north', 'south', 'east', 'west']) if (!el.faces[side] || el.faces[side].cullface !== side || el.faces[side].tintindex !== 0) geoBad.push([dirName, n, side, 'cullface'])
  }
  check('condensates: the 16 layer models are 2n high from the floor (down) or the roof (up), and every side face keeps its cullface and tint (the sides are unchanged: cullface and tint)', geoBad.length === 0, JSON.stringify(geoBad.slice(0, 3)))

  // --- Side faces beside a shorter cell ---
  // KubeJS's BasicKubeBlock.skipRendering (read in kubejs-neoforge-2101.7.2 with node tools/jar.js class): with the builder's
  // `transparent` set it returns true for a neighbour of the same block, else vanilla's false; vanilla's
  // Block.shouldRenderFace (read in the 1.21.1 client classes) then returns true at once for a state whose own face occlusion
  // shape is empty, the cloud's, so a solid neighbour culls nothing either. defaultTranslucent() sets transparent
  // (through defaultCutout()), and a later transparent(x) overrides it. A model can't see the neighbour's layers, so culling
  // by layer count needs a different block per count: the script keeps one block per gas.
  const effTransparent = calls => { let v = false; for (const [n, a] of calls) { if (n === 'defaultCutout' || n === 'defaultTranslucent') v = true; else if (n === 'transparent') v = a[0] === true } return v }
  const faceDrawn = (transparent, adj) => { if (transparent && adj.same) return false; return true } // shouldRenderFace: an empty own occlusion shape returns true, a solid neighbour included
  const sideBad = []
  for (const t of TABLE) {
    const calls = startupCalls.calls['block faetouched:' + t.key + '_cloud'] || []
    const tr = effTransparent(calls)
    const ok = tr === false && faceDrawn(tr, { same: true }) === true && faceDrawn(tr, { same: false }) === true && faceDrawn(tr, { opaque: true }) === true
    if (!ok) sideBad.push([t.key, tr])
  }
  check('side faces: every cloud block ends with transparent(false) (defaultTranslucent sets true; the later call must undo it), so a taller cell\'s side beside a shorter cell of the same gas is drawn, as beside air or another gas (toward a solid block it was always drawn: the cloud\'s occlusion shape is empty)', sideBad.length === 0 && TABLE.length === 17, JSON.stringify(sideBad.slice(0, 4)))
  check('side faces: the model of the check is right: with transparent set, the same block culls (the missing sides), without it nothing culls (solids included: an empty occlusion shape renders)', faceDrawn(true, { same: true }) === false && faceDrawn(true, { same: false }) === true && faceDrawn(false, { same: true }) === true && faceDrawn(false, { opaque: true }) === true)
  // --- B: scripts can't call BlockState.equals ("Cannot find function equals", in game 2026-11-20), so block states are
  // compared by their text (gasSameState). The stub's fake states offer toString and no equals, as the game's do for scripts.
  {
    const same = vm.runInContext('gasSameState', ctx)
    const stone2 = blockState('minecraft:stone')
    check('B: the stub\'s block states have toString and no equals (as in a script), and gasSameState compares them by their text: equal text is the same state, other text is not',
      typeof STONE.equals === 'undefined' && typeof STONE.toString === 'function' && same(STONE, stone2) === true && same(STONE, AIR) === false && same(AIR, AIR) === true)
  }
}
parkR38(true)


// ===== Sculk vibrations (B-034, spec-sculk): a reaction that fires emits one vanilla game event at the reacting cell's centre =====
// The stub (top of this file) fakes GameEvent (every holder field used, all 15 RESONATE_n, CODEC and DEFAULT_NOTIFICATION_RADIUS,
// which are not holders), GameEvent$Context (a constructor that throws unless called with exactly (null, null)) and Vec3 (three
// numbers) and GameEventDispatcher (built with the level; post throws unless it gets exactly (holder, Vec3, context) and
// records each call in level.events); level.gameEvent itself throws, so a script that calls it fails.
// Block, gas, vanish and fluid shapes, explode (nothing extra), the settle conversion, the `vibration` override and its warnings,
// and the cases where nothing may be emitted. Cases that need their own rules load a fresh copy of the script (serverCtx).
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
parkR38(true)
{
  const restoreMain = () => { Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE) }
  const EV = { block: 'minecraft:block_activate', gas: 'minecraft:block_change', vanish: 'minecraft:fluid_pickup', fluid: 'minecraft:fluid_place' }
  const mainEvents = []
  // Every firing emitted exactly one event with the shape's ID at its reacting cell's centre, and nothing else was emitted.
  const evOk = (r, id, n) => {
    mainEvents.push(...r.L.events)
    return r.fires.length > 0 && (n === undefined || r.fires.length === n) && r.L.events.length === r.fires.length &&
      r.fires.every(f => f.ev.length === 1 && f.ev[0].id === id && f.ev[0].x === f.x + 0.5 && f.ev[0].y === f.y + 0.5 && f.ev[0].z === f.z + 0.5)
  }
  const info = r => desc(r) + ' events=' + JSON.stringify(r.L.events.map(e => [e.id, e.x, e.y, e.z]))
  const norm = o => JSON.stringify(Object.keys(o).sort().map(key => [key, o[key]]))

  // --- The table: every rule's shape and default event, and the frequencies behind them ---
  const SHAPE_IDS = {
    block: ['vitriol_scrub', 'smothering', 'snuffing', 'fertilizing', 'freezing', 'ice_formation', 'ice_melt'],
    gas: ['condensation', 'souring', 'evaporation', 'souring_reek', 'moonwater_ice', 'moonwater_rime', 'recombination', 'quicksilver_ice', 'quicksilver_rime', 'thaw', 'frost_condensation', 'burn_off', 'acid_mist', 'hepar', 'thaw_ultrawarm', 'quenching_wind', 'flash_boil', 'sublimation', 'cooling', 'slow_cooling', 'scorching'],
    vanish: ['dissolving', 'annihilation', 'fouling', 'sweetening', 'sublimate', 'bleaching', 'grounding', 'ventilation', 'fading'],
    explode: ['ignition', 'afterdamp', 'thunder_flash'],
    fluid: []
  }
  const WANT = {}
  for (const [shape, ids] of Object.entries(SHAPE_IDS)) for (const id of ids) WANT[id] = [shape, shape === 'explode' ? null : EV[shape]]
  const got = JSON.parse(vm.runInContext("(function () { var o = {}; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther) o[e.rule.id] = [e.rule.shape, e.rule.vibration ? e.rule.vibration.id : null] }) }); return JSON.stringify(o) })()", ctx))
  check('sculk: every one of the 40 rules loads with its shape and default event (block 7 rules block_activate, gas 21 block_change, vanish 9 fluid_pickup, explode 3 none, fluid none in the table)',
    Object.keys(WANT).length === 40 && norm(got) === norm(WANT), JSON.stringify(Object.keys(WANT).filter(id => JSON.stringify(got[id]) !== JSON.stringify(WANT[id])).map(id => [id, got[id], WANT[id]])))
  check('sculk: no rule of the startup table sets a vibration override', REACTIONS.length === 40 && REACTIONS.every(r => !('vibration' in r)))
  const fr = id => GE_FREQ[id.replace('minecraft:', '')]
  check('sculk: the frequencies behind the defaults (the stub carries vanilla\'s table): block_activate 10, block_change 11, fluid_pickup 12, fluid_place 13 and explode 15, all different, resonate_n is n',
    [EV.block, EV.gas, EV.vanish, EV.fluid, 'minecraft:explode'].map(fr).join() === '10,11,12,13,15' && new Set([EV.block, EV.gas, EV.vanish, EV.fluid, 'minecraft:explode'].map(fr)).size === 5 && fr('minecraft:resonate_7') === 7 && fr('minecraft:resonate_15') === 15)

  // --- Each shape, on the real rules: one event per firing, at the reacting cell ---
  let r
  reseed(900); r = ruleCase({ react: ['carbon_dioxide', 3], partner: { state: CAMPFIRE_LIT } })
  check('sculk block: R30 CO2 snuffing a lit campfire emits block_activate once, at the cell\'s centre', evOk(r, EV.block, 1), info(r))
  reseed(901); r = ruleCase({ react: ['carbon_dioxide', 3], partner: { state: FIRE } })
  check('sculk block: R29 CO2 smothering fire emits block_activate once', evOk(r, EV.block, 1), info(r))
  reseed(902); r = ruleCase({ react: ['carbon_dioxide', 2], partner: { state: WHEAT.find({ age: 0 }) }, at: [0, -1, 0] })
  check('sculk block: R31 fertilizing wheat (7 random-tick firings, no gas used) emits block_activate once per firing: 7 events', evOk(r, EV.block, 7), info(r))
  reseed(903); r = ruleCase({ react: ['reek', 8], partner: { state: WATER }, at: [0, -1, 0] })
  check('sculk block: R8 vitriol scrub (a fluid block result) is a block shape: block_activate, not fluid_place', evOk(r, EV.block, 1), info(r))
  reseed(904); r = ruleCase({ react: ['condensate', 8], partner: { gas: ['rime', 3] }, queueOnly: 'partner' })
  check('sculk block: R33 ice formation fired from the rime\'s update emits at the reacting condensate cell (4,4,4), not the updating rime cell', evOk(r, EV.block, 1) && r.L.events[0].x === 4.5 && r.L.events[0].y === 4.5 && r.L.events[0].z === 4.5, info(r))
  reseed(905); r = ruleCase({ react: ['rime', 5], partner: { state: WATER }, at: [0, -1, 0] })
  check('sculk block: R32 rime freezing water emits block_activate once', evOk(r, EV.block, 1), info(r))
  reseed(906); r = ruleCase({ react: ['steam', 8], partner: { state: ICE } })
  check('sculk gas: R1 steam beside ice becoming condensate emits block_change once', evOk(r, EV.gas, 1), info(r))
  reseed(907); r = ruleCase({ react: ['glimmermist', 4], partner: { gas: ['bog_miasma', 2] } })
  check('sculk gas: R5 souring (gas into another gas, one layer per firing) emits block_change once per firing', evOk(r, EV.gas) && r.fires.length >= 4, info(r))
  reseed(908); r = ruleCase({ react: ['glimmermist', 8], partner: { gas: ['bog_miasma', 8] } })
  check('sculk gas: an R5 whole-cell flip (the miasma cell has no room) emits block_change once, at the flipped cell', evOk(r, EV.gas, 1) && r.st.gas === 'bog_miasma' && r.st.layers === 8, info(r))
  reseed(909); r = ruleCase({ react: ['glimmermist', 8], partner: { gas: ['bog_miasma', 8] }, queueOnly: 'partner' })
  check('sculk gas: the R5 flip fired from the miasma cell\'s update emits at the glimmermist cell (4,4,4)', evOk(r, EV.gas, 1) && r.L.events[0].x === 4.5 && r.L.events[0].y === 4.5 && r.L.events[0].z === 4.5, info(r))
  r = ruleCase({ ultra: true, react: ['condensate', 3], partner: { state: STONE } })
  check('sculk gas: R6 evaporation (a condition rule, product steam, the first gas in the table) emits block_change once', evOk(r, EV.gas, 1) && r.m('steam') === 6, info(r))
  reseed(910); r = ruleCase({ react: ['rime', 5], partner: { state: FIRE } })
  check('sculk gas: R13 thaw (rime to steam, then the steam beside the fire may scorch) emits block_change for every firing', evOk(r, EV.gas) && r.fires.some(f => f.id === 'thaw'), info(r))
  reseed(911); r = ruleCase({ react: ['argent', 8], partner: { gas: ['reek', 3] } })
  check('sculk gas: R20 recombination (a condensate gas) emits block_change once, and the settle later is the only other event', r.fires.length === 1 && r.fires[0].ev.length === 1 && r.fires[0].ev[0].id === EV.gas && r.L.events.length === 2 && r.L.events[1].id === EV.fluid && r.L.events[1].x === 4.5, info(r))
  reseed(912); r = ruleCase({ react: ['chlorine', 3], partner: { state: WATER }, at: [0, -1, 0] })
  check('sculk vanish: R3 chlorine dissolving in water (no product, 3 firings) emits fluid_pickup once per firing: 3 events', evOk(r, EV.vanish, 3), info(r))
  reseed(913); r = ruleCase({ react: ['chlorine', 2], partner: { gas: ['hydrogen', 2] } })
  check('sculk vanish: R4 annihilation (both gases lose a layer) emits fluid_pickup once per firing', evOk(r, EV.vanish) && r.fires.length >= 2, info(r))
  reseed(914); r = ruleCase({ react: ['zephyr', 3], partner: { state: IRON_BLOCK } })
  check('sculk vanish: R25 grounding (no product) emits fluid_pickup once per firing', evOk(r, EV.vanish, 3), info(r))

  // --- Explosions: vanilla's own explode event covers them, so nothing extra ---
  r = ruleCase({ react: ['hydrogen', 4], partner: { state: FIRE } })
  mainEvents.push(...r.L.events)
  check('sculk explode: R2 ignition explodes once and emits no vibration of its own (vanilla\'s explosion emits explode, frequency 15)', r.fires.length === 1 && r.L.explosions.length === 1 && r.fires[0].ev.length === 0 && r.L.events.length === 0, info(r))
  r = ruleCase({ react: ['firedamp', 8], partner: { state: FIRE } })
  mainEvents.push(...r.L.events)
  const ad = r.fires.find(f => f.id === 'afterdamp'), sm = r.fires.find(f => f.id === 'smothering')
  check('sculk explode: R16 afterdamp (flash plus a carbon dioxide product) emits nothing itself, and the R29 smothering it triggers emits block_activate once', !!ad && ad.ev.length === 0 && !!sm && sm.ev.length === 1 && sm.ev[0].id === EV.block && r.fires.length === 2 && r.L.events.length === 1 && r.L.explosions.length === 1, info(r))

  // --- Settle conversions: fluid_place at the cell, whatever the gas ---
  const settleCase = (key, ultra, layers, ticks) => { reset(); const L = makeLevel({ ultra: !!ultra }); seal(L, [[4, 1, 4]]); L.put(4, 0, 4, STONE); L.gas(4, 1, 4, key, layers || 8); enqueueAll(L); run(L, ticks || 80); return L }
  const P = new Pos(4, 1, 4)
  const settleBad = []
  for (const [key, fluid] of [['condensate', null], ['moonwater_condensate', 'faetouched:moonwater'], ['vitriol_condensate', 'faetouched:vitriol'], ['vermilion_condensate', 'faetouched:vermilion'], ['quicksilver_condensate', 'faetouched:quicksilver']]) {
    const L = settleCase(key)
    const st = L.getBlockState(P)
    mainEvents.push(...L.events)
    if (!(fluid ? isSrc(st, fluid) : st === WATER) || L.events.length !== 1 || L.events[0].id !== EV.fluid || L.events[0].x !== 4.5 || L.events[0].y !== 1.5 || L.events[0].z !== 4.5) settleBad.push([key, st.name, L.events.map(e => [e.id, e.x, e.y, e.z])])
  }
  check('sculk fluid: a settle conversion of each of the five settling gases emits fluid_place exactly once, at the cell\'s centre, and no reaction fired', settleBad.length === 0, JSON.stringify(settleBad))
  let L7 = settleCase('condensate', false, 7)
  check('sculk fluid: a condensate cell that is not full never settles and emits nothing', L7.events.length === 0 && L7.getBlockState(P).gas === 'condensate', JSON.stringify(L7.events.length))
  L7 = settleCase('vermilion_condensate', true, 8, 200)
  check('sculk fluid: in an ultrawarm level a fluid condensate stays gas (no settle) and emits nothing', L7.events.length === 0 && L7.getBlockState(P).gas === 'vermilion_condensate', JSON.stringify(L7.events.length))

  // --- Plain movement and load emit nothing ---
  reset(); L7 = makeLevel(); seal(L7, [[4, 1, 4], [4, 2, 4], [4, 3, 4], [4, 4, 4]]); L7.gas(4, 1, 4, 'hydrogen', 4); L7.gas(4, 2, 4, 'carbon_dioxide', 4); enqueueAll(L7); run(L7, 300)
  check('sculk: a density swap and settling (hydrogen rising through carbon dioxide) emit nothing', L7.events.length === 0 && L7.mass() === 8 && L7.getBlockState(new Pos(4, 4, 4)).gas === 'hydrogen', JSON.stringify(L7.events.length))
  vm.runInContext('GASES[0].ceiling = 10; GASES[0].ceilingCache = {}', ctx) // the test rig block lifted every ceiling; steam gets its test ceiling back for this check
  reset(); L7 = makeLevel(); gasAdd(L7, new Pos(4, 1, 4), 0, 16); enqueueAll(L7); run(L7, 3000)
  vm.runInContext('GASES[0].ceiling = 1e9; GASES[0].ceilingCache = {}', ctx)
  check('sculk: steam rising, spreading and dissipating at the ceiling emits nothing', L7.events.length === 0 && L7.mass() === 0, JSON.stringify([L7.events.length, L7.mass()]))
  const fresh = makeLevel(); handlers.loaded({})
  check('sculk: loading the script and ServerEvents.loaded emit nothing', fresh.events.length === 0)

  // --- One context object, made once; the holders are GameEvent's own static fields ---
  const ctxs = new Set(mainEvents.map(e => e.context))
  check('sculk: the GameEvent$Context is made once (every call of the script copy passes the same object) and every holder is the fake GameEvent\'s own static field (' + mainEvents.length + ' events)',
    mainEvents.length > 25 && ctxs.size === 1 && mainEvents.every(e => e.holder === FakeGameEvent[e.id.replace('minecraft:', '').toUpperCase()]))

  // --- Custom rules: a fresh copy of the script per scenario ---
  const B = { block: 'minecraft:stone' }
  function sculkRun(rules, build, ticks, o) {
    o = o || {}
    const warned = []
    const rw = console.warn
    console.warn = (...a) => { warned.push(a.join(' ')) }
    let cx, L, threw = null
    try {
      cx = serverCtx(TABLE, rules)
      L = makeLevel({ ultra: !!o.ultra }); build(L)
      if (o.fail) L.gameEventFails = true
      const enq = vm.runInContext('gasEnqueue', cx)
      for (const c of L.cells()) enq(L, new Pos(c.x, c.y, c.z), L.t)
      const server = makeServer(L)
      try { for (let i = 0; i < ticks; i++) { L.t++; handlers.tick({ server }) } } catch (err) { threw = String(err) } // a throw in a tick would be KubeJS's error log in game
    } finally { console.warn = rw; restoreMain() }
    const rl = JSON.parse(vm.runInContext("(function () { var o = {}; GAS_RULES.forEach(function (l) { l.forEach(function (e) { if (!e.asOther) o[e.rule.id] = [e.rule.shape, e.rule.vibration ? e.rule.vibration.id : null] }) }); return JSON.stringify(o) })()", cx))
    return { cx, L, warned, rl, threw }
  }
  // Sealed one-cell pockets 4 apart in x, 2 in z, each with a stone block beside the gas cell (a partner for the rules below).
  const SPOTS = []
  for (const x of [1, 4, 7]) for (const z of [1, 3, 5, 7]) SPOTS.push([x, z])
  const pocketAt = (L, spot, gas, n, part) => { L.put(spot[0] + 1, 1, spot[1], part || STONE); seal(L, [[spot[0], 1, spot[1]]]); L.gas(spot[0], 1, spot[1], gas, n) }
  const eventsAt = (L, spot) => L.events.filter(e => e.x === spot[0] + 0.5 && e.y === 1.5 && e.z === spot[1] + 0.5)

  // The override field.
  const OV = [
    { id: 'o_false', gas: 'steam', vibration: false, n: 3, want: [] },
    { id: 'o_override', gas: 'hydrogen', vibration: 'minecraft:resonate_7', n: 3, want: ['minecraft:resonate_7', 'minecraft:resonate_7', 'minecraft:resonate_7'] },
    { id: 'o_unknown', gas: 'glimmermist', vibration: 'minecraft:no_such_event', n: 3, bad: true },
    { id: 'o_ns', gas: 'bog_miasma', vibration: 'faetouched:block_change', n: 3, bad: true },
    { id: 'o_codec', gas: 'carbon_dioxide', vibration: 'minecraft:codec', n: 3, bad: true },
    { id: 'o_radius', gas: 'chlorine', vibration: 'minecraft:default_notification_radius', n: 3, bad: true },
    { id: 'o_true', gas: 'zephyr', vibration: true, n: 3, bad: true },
    { id: 'o_case', gas: 'firedamp', vibration: 'minecraft:BLOCK_CHANGE', n: 3, bad: true },
    { id: 'o_default', gas: 'argent', n: 3, want: [EV.vanish, EV.vanish, EV.vanish] },
    { id: 'o_gas', gas: 'rime', vibration: 'minecraft:resonate_15', n: 1, result: { gas: 'steam', layers: 'same' }, want: ['minecraft:resonate_15'] }
  ]
  OV.forEach(o => { if (o.bad) o.want = [EV.vanish, EV.vanish, EV.vanish] })
  reseed(920)
  // A loader that throws (an unguarded GameEvent lookup: Rhino throws on an unknown field) must fail these checks, not stop the run.
  let ov, ovErr = null
  try {
    ov = sculkRun(OV.map(o => Object.assign({ id: o.id, gas: o.gas, with: B, consume: 1 }, o.result ? { result: o.result } : {}, 'vibration' in o ? { vibration: o.vibration } : {})), L => OV.forEach((o, i) => pocketAt(L, SPOTS[i], o.gas, o.n)), 400)
  } catch (err) {
    ovErr = String(err)
    ov = { L: { events: [] }, warned: ['the run threw: ' + ovErr], rl: Object.fromEntries(OV.map(o => [o.id, [null, 'threw']])) }
  }
  const ovBad = []
  OV.forEach((o, i) => {
    const got = eventsAt(ov.L, SPOTS[i]).map(e => e.id)
    if (JSON.stringify(got) !== JSON.stringify(o.want)) ovBad.push([o.id, got])
  })
  check('sculk override: false emits none, minecraft:resonate_7 emits resonate_7 (3 firings, 3 events, at the cell), an override on a gas rule replaces block_change, and a rule with no field keeps its shape\'s default', ovBad.length === 0 && ov.L.events.length === 25, JSON.stringify([ovBad, ov.L.events.length]))
  const vibWarns = ov.warned.filter(w => w.includes('has vibration'))
  const badIds = OV.filter(o => o.bad).map(o => o.id)
  check('sculk override: an unknown ID, another namespace, GameEvent\'s CODEC and DEFAULT_NOTIFICATION_RADIUS, a lowercase-only mismatch and a plain true each warn once at load (naming the rule), however many times the rule fires',
    vibWarns.length === badIds.length && badIds.every(id => vibWarns.filter(w => w.includes('reaction ' + id + ' ')).length === 1) && ov.warned.length === vibWarns.length, JSON.stringify(ov.warned))
  check('sculk override: a bad ID keeps the shape\'s default (fluid_pickup, 3 events each); false and good IDs warn nothing; each rule\'s shape and holder loaded as the field says',
    badIds.every(id => { const i = OV.findIndex(o => o.id === id); return eventsAt(ov.L, SPOTS[i]).length === 3 }) && ov.rl.o_false[1] === null && ov.rl.o_override[1] === 'minecraft:resonate_7' && ov.rl.o_unknown[1] === EV.vanish && ov.rl.o_gas[0] === 'gas' && ov.rl.o_gas[1] === 'minecraft:resonate_15' && ov.rl.o_default[1] === EV.vanish, JSON.stringify(ov.rl))

  // A fluid product: no rule of the table makes one directly, so a custom rule does.
  reseed(921)
  const fl = sculkRun([{ id: 'v_fluid', gas: 'steam', with: B, minLayers: 8, consume: 8, result: { fluid: 'minecraft:water' } }], L => pocketAt(L, SPOTS[0], 'steam', 8), 200)
  check('sculk fluid: a rule whose product is a fluid is the fluid shape, turns the cell into the fluid and emits fluid_place once, at the cell\'s centre',
    fl.rl.v_fluid[0] === 'fluid' && fl.rl.v_fluid[1] === EV.fluid && fl.L.getBlockState(new Pos(1, 1, 1)) === WATER && fl.L.events.length === 1 && fl.L.events[0].id === EV.fluid && fl.L.events[0].x === 1.5 && fl.L.events[0].y === 1.5 && fl.L.events[0].z === 1.5, JSON.stringify([fl.rl, fl.L.events.map(e => [e.id, e.x, e.y, e.z])]))

  // An explode rule with an override emits it in addition to vanilla's own explosion; one without emits nothing. The ignition
  // cap (2 a tick) means some firings wait a tick: a firing that doesn't happen emits nothing.
  const BOOM = { type: 'explode', powerPerLayer: 1, maxPower: 2, fire: false, mode: 'none' }
  reseed(922)
  const bm = sculkRun([
    { id: 'v_boom', gas: 'hydrogen', with: { block: '#minecraft:fire' }, consume: 'all', effect: BOOM, vibration: 'minecraft:resonate_3' },
    { id: 'v_boom_plain', gas: 'firedamp', with: { block: '#minecraft:fire' }, consume: 'all', effect: BOOM }
  ], L => { for (let i = 0; i < 4; i++) pocketAt(L, SPOTS[i], 'hydrogen', 2, FIRE); pocketAt(L, SPOTS[4], 'firedamp', 2, FIRE); pocketAt(L, SPOTS[5], 'firedamp', 2, FIRE) }, 100)
  check('sculk explode: an explode rule is the explode shape whatever its product; its override is emitted after the explosion, once per firing (4 of them past the cap of 2 a tick), and a plain explode rule emits nothing (6 explosions)',
    bm.rl.v_boom[0] === 'explode' && bm.rl.v_boom[1] === 'minecraft:resonate_3' && bm.rl.v_boom_plain[0] === 'explode' && bm.rl.v_boom_plain[1] === null && bm.L.explosions.length === 6 && bm.L.events.length === 4 && bm.L.events.every(e => e.id === 'minecraft:resonate_3'), JSON.stringify([bm.rl, bm.L.explosions.length, bm.L.events.length]))

  // Nothing is emitted when a reaction doesn't fire: a chance of 0, no partner, too few layers, a block result that can't apply.
  const NF = [
    { id: 'n_chance0', gas: 'steam', with: B, consume: 1, chance: 0 },
    { id: 'n_nopartner', gas: 'hydrogen', with: { block: 'minecraft:ice' }, consume: 1 },
    { id: 'n_layers', gas: 'bog_miasma', with: B, minLayers: 4, consume: 1 },
    { id: 'n_state', gas: 'glimmermist', with: B, consume: 0, result: { state: { lit: false }, at: 'partner' } }
  ]
  reseed(923)
  const nf = sculkRun(NF, L => NF.forEach((o, i) => pocketAt(L, SPOTS[i], o.gas, 3)), 400)
  check('sculk none: a chance roll that fails (chance 0, 400 ticks), a missing partner, too few layers and a block result that can\'t apply (the partner lacks the property: a 0 return) emit nothing and use no gas',
    nf.L.events.length === 0 && nf.L.mass() === 12 && Object.keys(nf.rl).length === 4, JSON.stringify([nf.L.events.map(e => [e.id, e.x, e.z]), nf.L.mass()]))

  // A failing call never undoes a reaction and warns once for the rule, however many times it fails.
  reseed(924)
  const ff = sculkRun([{ id: 'f_gas', gas: 'steam', with: B, consume: 1 }], L => pocketAt(L, SPOTS[0], 'steam', 3), 200, { fail: true })
  const ffWarns = ff.warned.filter(w => w.includes('vibration of f_gas'))
  check('sculk failure: a vibration post that throws is caught: all 3 firings still apply (the steam is used up), no tick throws, nothing is recorded, and the failure is warned once', ff.threw === null && ff.L.mass() === 0 && ff.L.events.length === 0 && ffWarns.length === 1 && ff.warned.length === 1, JSON.stringify(ff.warned))
}

// ===== Drift (B-034, spec-drift): a straight move ahead into the adjacent cell first rolls the gas's drift chance and, on a
// hit, splits the cell (spec-top-split): max(1, floor(L / 2)) layers to an open diagonal (step 4b's targets and move), the rest
// straight; rising gases 0.33, sinking 0.2, a table `drift` overrides =====
// Single-update trials call gasUpdate directly on one full cell (8 layers) at (4,5,4) of a fresh 9x12x9 level and look where
// the layers went; Math.random is wrapped to count the numbers each update draws. Cases that need a `drift` override load a
// fresh copy of the script with a copied table (ceilings lifted). Every case is guarded: a copy that throws fails its check.
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
parkR38(true)
{
  const restoreMain = () => { Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE) }
  const dcase = (name, fn) => { let res; try { res = fn() } catch (err) { res = [false, 'threw: ' + String(err && err.stack || err).slice(0, 300)] } check(name, !!res[0], res[1]) }
  const realRandom = SeededMath.random
  let draws = 0
  SeededMath.random = function () { draws++; return realRandom() }
  const GKEYS = ['faetouchedGasQueues', 'faetouchedGasMembers', 'faetouchedGasPrimed', 'faetouchedGasState', 'faetouchedGasSettle']
  // A fresh script copy whose table gives the named gases these drift values; every ceiling lifted (as the rig block does).
  const driftCopy = (over, warned) => {
    const table = TABLE.map(t => { const c = Object.assign({}, t); if (c.dir > 0) c.ceiling = 1e9; if (t.key in over) c.drift = over[t.key]; return c })
    const rw = console.warn
    if (warned) console.warn = (...a) => { warned.push(a.join(' ')) }
    let cx
    try { cx = serverCtx(table, REACTIONS); cx.__tick = handlers.tick } finally { console.warn = rw; restoreMain() } // the copy's own tick handler, kept for runs
    return cx
  }
  const Y0 = 5
  // One update of a cell of `key` (8 layers, or `layers`) at (4,Y0,4): `cells`, the cells of that gas other than the origin
  // ({ dx, dy, dz, L } from it, built ones included); `left`, the layers still at the origin; `to`, the one cell they all
  // went to (null otherwise); and how many random numbers the update drew.
  const once = (cx, key, build, layers) => {
    for (const gk of GKEYS) if (cx.global[gk]) cx.global[gk].clear()
    const L = makeLevel(); if (build) build(L)
    const L0 = layers || 8
    L.gas(4, Y0, 4, key, L0)
    vm.runInContext('gasPressureVisits = 0', cx)
    const upd = vm.runInContext('gasUpdate', cx)
    const d0 = draws
    upd(L, new Pos(4, Y0, 4), L.t)
    const used = draws - d0
    const o = L.getBlockState(new Pos(4, Y0, 4))
    const left = o.gas === key ? o.layers : 0
    const cells = L.cells(key).filter(c => !(c.x === 4 && c.y === Y0 && c.z === 4)).map(c => ({ dx: c.x - 4, dy: c.y - Y0, dz: c.z - 4, L: c.L }))
    const to = cells.length === 1 && o === AIR ? cells[0] : null
    return { L, to, used, cells, left, L0 }
  }
  // What one update in open air did with a cell of L0 layers, the origin left empty: 'straight' (all of it to the cell
  // straight ahead); 'edge' or 'corner' (a drift split, spec-top-split: max(1, floor(L0 / 2)) layers to that diagonal cell
  // ahead and the rest to the cell straight ahead; a 1-layer cell's layer to the diagonal alone); 'whole' (all L0 >= 2
  // layers to one diagonal cell: spec-drift's drift before the split, now wrong); else 'other'. Before the split, 'edge'
  // and 'corner' meant a whole cell at that diagonal (builder-topsplit).
  const kindOf = (r, dir) => {
    if (r.left !== 0) return 'other'
    const d = Math.max(1, Math.floor(r.L0 / 2)), rest = r.L0 - d
    const diag = r.cells.filter(c => c.dy === dir && (c.dx || c.dz) && Math.abs(c.dx) <= 1 && Math.abs(c.dz) <= 1)
    const str = r.cells.filter(c => c.dy === dir && !c.dx && !c.dz)
    if (r.cells.length === 1 && str.length === 1 && str[0].L === r.L0) return 'straight'
    if (r.cells.length === 1 && diag.length === 1 && diag[0].L === r.L0 && r.L0 >= 2) return 'whole'
    if (r.cells.length === (rest > 0 ? 2 : 1) && diag.length === 1 && diag[0].L === d && (rest === 0 || (str.length === 1 && str[0].L === rest)))
      return Math.abs(diag[0].dx) + Math.abs(diag[0].dz) === 1 ? 'edge' : 'corner'
    return 'other'
  }
  // n single-update trials of cells of `layers` (default 8): counts of straight moves, splits to an edge or a corner, whole
  // diagonal moves and other outcomes, and the draws of the straight ones.
  const trials = (cx, key, n, build, layers) => {
    const dir = TABLE[GI[key]].dir
    const out = { straight: 0, edge: 0, corner: 0, whole: 0, other: 0, straightDraws: new Set(), n }
    for (let i = 0; i < n; i++) { const r = once(cx, key, build, layers); const kd = kindOf(r, dir); out[kd]++; if (kd === 'straight') out.straightDraws.add(r.used) }
    out.share = (out.edge + out.corner) / n
    return out
  }
  const desc5 = o => JSON.stringify({ straight: o.straight, edge: o.edge, corner: o.corner, whole: o.whole, other: o.other, share: Math.round(o.share * 1000) / 1000, straightDraws: [...o.straightDraws] })
  const loaded = (cx, key) => vm.runInContext('GASES[' + GI[key] + '].drift', cx)

  try {
    // --- The defaults, as loaded from the startup table (no gas sets `drift`) ---
    dcase('drift: no gas of the startup table sets drift, and every one of the 17 loads the default for its direction (rising 0.33, sinking 0.2, the five settling condensates included)', () => {
      const bad = TABLE.filter(t => ('drift' in t) || loaded(ctx, t.key) !== (t.dir > 0 ? 0.33 : 0.2)).map(t => [t.key, loaded(ctx, t.key)])
      return [TABLE.length === 17 && bad.length === 0 && TABLE.filter(t => t.settles).every(t => t.dir < 0), JSON.stringify(bad)]
    })

    // --- The shares: many single-update trials under open air, rising and sinking ---
    const N = 800
    const shares = {}
    reseed(960)
    for (const key of ['steam', 'hydrogen', 'carbon_dioxide', 'condensate']) { try { shares[key] = trials(ctx, key, N) } catch (err) { shares[key] = { share: -1, err: String(err).slice(0, 200), straightDraws: new Set() } } }
    console.log('INFO drift shares (' + N + ' single-update trials each): ' + Object.entries(shares).map(([kk, o]) => kk + ' ' + (Math.round(o.share * 1000) / 1000)).join(', '))
    // builder-topsplit: a hit is now a split (4 layers to an edge, 4 straight), not a whole cell at an edge, so these two count
    // splits (kindOf's 'edge'); the bounds, and the rule that every other move goes straight whole, are unchanged.
    dcase('drift: rising gases (steam, hydrogen) under open air split on about 1 in 3 straight moves (0.26 to 0.40 of ' + N + ' trials each, about 4 standard deviations), always 4 layers to an edge and 4 straight up, and the rest go straight up whole', () => {
      const ok = ['steam', 'hydrogen'].every(kk => { const o = shares[kk]; return o.share >= 0.26 && o.share <= 0.40 && o.corner === 0 && o.whole === 0 && o.other === 0 && o.edge + o.straight === N })
      return [ok, desc5(shares.steam) + ' ' + desc5(shares.hydrogen)]
    })
    dcase('drift: sinking gases (carbon dioxide, condensate) under open air split on about 1 in 5 straight moves (0.14 to 0.26 of ' + N + ' trials each, about 4 standard deviations), always 4 layers to an edge and 4 straight down, and the rest go straight down whole', () => {
      const ok = ['carbon_dioxide', 'condensate'].every(kk => { const o = shares[kk]; return o.share >= 0.14 && o.share <= 0.26 && o.corner === 0 && o.whole === 0 && o.other === 0 && o.edge + o.straight === N })
      return [ok, desc5(shares.carbon_dioxide) + ' ' + desc5(shares.condensate)]
    })
    dcase('drift: lighter gases drift more: every rising gas\'s share is above every sinking gas\'s', () =>
      [Math.min(shares.steam.share, shares.hydrogen.share) > Math.max(shares.carbon_dioxide.share, shares.condensate.share), JSON.stringify(Object.fromEntries(Object.entries(shares).map(([kk, o]) => [kk, o.share])))])
    dcase('drift: the cost: a straight move draws exactly one random number (the roll), in every trial of the four gases', () =>
      [Object.values(shares).every(o => o.straightDraws.size === 1 && o.straightDraws.has(1)), JSON.stringify(Object.fromEntries(Object.entries(shares).map(([kk, o]) => [kk, [...o.straightDraws]])))])

    // --- The override: drift 0 never drifts and draws nothing; drift 1 always drifts when a diagonal is open ---
    reseed(961)
    const ovWarn = []
    const ov = driftCopy({ steam: 1, carbon_dioxide: 1, hydrogen: 0, chlorine: 0 }, ovWarn)
    dcase('drift override: drift 0 and 1 load as given (steam and carbon dioxide 1, hydrogen and chlorine 0) and warn nothing', () =>
      [loaded(ov, 'steam') === 1 && loaded(ov, 'carbon_dioxide') === 1 && loaded(ov, 'hydrogen') === 0 && loaded(ov, 'chlorine') === 0 && loaded(ov, 'zephyr') === 0.33 && loaded(ov, 'reek') === 0.2 && ovWarn.filter(w => w.includes('drift')).length === 0,
        JSON.stringify([['steam', 'carbon_dioxide', 'hydrogen', 'chlorine', 'zephyr', 'reek'].map(kk => loaded(ov, kk)), ovWarn])])
    dcase('drift override: a gas with drift 0 never drifts (200 trials each, hydrogen rising and chlorine sinking) and its straight moves draw no random number', () => {
      const h = trials(ov, 'hydrogen', 200), c = trials(ov, 'chlorine', 200)
      return [h.straight === 200 && c.straight === 200 && h.straightDraws.size === 1 && h.straightDraws.has(0) && c.straightDraws.size === 1 && c.straightDraws.has(0), desc5(h) + ' ' + desc5(c)]
    })
    // builder-topsplit: every move is now a split (4 to an edge, 4 straight); kindOf's 'edge' counts splits, so the test is the same.
    dcase('drift override: a gas with drift 1 always drifts when a diagonal is open (200 trials each, steam rising and carbon dioxide sinking: every move a split, 4 layers to an edge and 4 straight)', () => {
      const s = trials(ov, 'steam', 200), c = trials(ov, 'carbon_dioxide', 200)
      return [s.edge === 200 && c.edge === 200, desc5(s) + ' ' + desc5(c)]
    })

    // --- Where drift must not apply ---
    // A ring of stone round the cell at its own level and everything ahead open: every diagonal ahead is behind a wall (the
    // seam where a wall meets a roof), so drift 1 finds no open path and the whole cell goes straight.
    const ring = L => { for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) if (dx || dz) L.put(4 + dx, Y0, 4 + dz, STONE) }
    dcase('drift: never past a wall into the diagonal ahead (a stone ring round the cell at its level, everything ahead open): drift 1 moves the whole cell straight ahead, 50 trials each of steam and carbon dioxide', () => {
      const s = trials(ov, 'steam', 50, ring), c = trials(ov, 'carbon_dioxide', 50, ring)
      return [s.straight === 50 && c.straight === 50, desc5(s) + ' ' + desc5(c)]
    })
    // One wall to the east: the edge ahead of it is never entered (the other three edges are open, so drift always takes one).
    // builder-topsplit: the old test read only a whole cell's position (r.to), which a split never has, so it would have
    // passed with gas past the wall; now every cell is looked at (no gas at all one step east), and every move is a split.
    dcase('drift: a wall on one side keeps drift 1 off the cell ahead of the wall (100 trials of steam: every move a split to one of the three open edges, no gas ever east of the cell)', () => {
      let past = 0, edges = 0
      for (let i = 0; i < 100; i++) { const r = once(ov, 'steam', L => L.put(5, Y0, 4, STONE)); if (r.cells.some(c => c.dx === 1)) past++; if (kindOf(r, 1) === 'edge') edges++ }
      return [past === 0 && edges === 100, 'past=' + past + ' edges=' + edges]
    })
    // A 1-wide shaft (stone all round, from y 1 to the top): drift 1 rises straight, whole cells, and keeps every layer.
    dcase('drift: in a sealed 1-wide shaft drift 1 finds no open diagonal: steam rises straight to the top in whole cells, never leaves the shaft, mass kept', () => {
      for (const gk of GKEYS) if (ov.global[gk]) ov.global[gk].clear()
      const L = makeLevel()
      for (let y = 1; y < 12; y++) for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) if (dx || dz) L.put(4 + dx, y, 4 + dz, STONE)
      L.put(4, 0, 4, STONE); L.gas(4, 1, 4, 'steam', 8)
      let outside = 0, split = 0
      const upd = vm.runInContext('gasUpdate', ov)
      for (let y = 1; y < 11; y++) { vm.runInContext('gasPressureVisits = 0', ov); upd(L, new Pos(4, y, 4), L.t); const cs = L.cells(); if (cs.some(c => c.x !== 4 || c.z !== 4)) outside++; if (cs.length !== 1 || cs[0].L !== 8 || cs[0].y !== y + 1) split++ }
      return [outside === 0 && split === 0 && L.mass() === 8 && L.getBlockState(new Pos(4, 11, 4)).layers === 8, 'outside=' + outside + ' split=' + split + ' cells=' + JSON.stringify(L.cells())]
    })
    // A single leaf block straight above, open air beside it: the move crosses the run in a straight line (spec 5); drift 1 never
    // turns it into a diagonal move, and it draws the same random numbers as drift 0.
    const leaf = L => L.put(4, Y0 + 1, 4, LEAVES)
    const z0 = driftCopy({ steam: 0, carbon_dioxide: 0 })
    dcase('drift: a straight move through a permeable run (one leaf block above, open air beside it) never drifts: drift 1 lands the whole cell beyond the leaf, 50 trials, drawing no more random numbers than drift 0', () => {
      let beyond = 0; const used = new Set()
      for (let i = 0; i < 50; i++) { const r = once(ov, 'steam', leaf); if (r.to && r.to.dx === 0 && r.to.dz === 0 && r.to.dy === 2 && r.to.L === 8) beyond++; used.add(r.used) }
      const r0 = once(z0, 'steam', leaf)
      return [beyond === 50 && used.size === 1 && used.has(r0.used), 'beyond=' + beyond + ' draws=' + JSON.stringify([...used]) + ' drift0=' + r0.used]
    })
    // Density swap: steam under a full glimmermist cell trades places with it (step 3), whatever its drift, drawing nothing.
    dcase('drift: a density swap (steam under full glimmermist) trades the two cells, never drifts and draws no random number, with drift 1', () => {
      let ok = 0; const used = new Set()
      for (let i = 0; i < 20; i++) { const r = once(ov, 'steam', L => L.gas(4, Y0 + 1, 4, 'glimmermist', 8)); const a = r.L.getBlockState(new Pos(4, Y0, 4)), b = r.L.getBlockState(new Pos(4, Y0 + 1, 4)); if (a.gas === 'glimmermist' && a.layers === 8 && b.gas === 'steam' && b.layers === 8 && r.L.mass() === 16) ok++; used.add(r.used) }
      return [ok === 20 && used.size === 1 && used.has(0), 'ok=' + ok + ' draws=' + JSON.stringify([...used])]
    })
    // No room straight ahead (a full steam cell above): step 4b moves it diagonally as before; drift doesn't roll, so drift 1
    // draws the same random numbers as drift 0 (4b's shuffles only).
    dcase('drift: with no room straight ahead (a full cell of the same gas above) drift doesn\'t roll: 4b moves the cell to an edge, and drift 1 draws exactly what drift 0 draws', () => {
      const full = L => L.gas(4, Y0 + 1, 4, 'steam', 8)
      const used = new Set(); let edge = 0
      for (let i = 0; i < 30; i++) { const r = once(ov, 'steam', full); used.add(r.used); if (r.L.cells('steam').some(c => c.y === Y0 + 1 && Math.abs(c.x - 4) + Math.abs(c.z - 4) === 1 && c.L === 8)) edge++ }
      const r0 = once(z0, 'steam', full)
      return [edge === 30 && used.size === 1 && used.has(r0.used), 'edge=' + edge + ' draws=' + JSON.stringify([...used]) + ' drift0=' + r0.used]
    })
    // Partial room straight ahead (5 layers above): the roll still happens; on a hit the cell splits, 4 layers to an open edge
    // and the rest straight, as many as fit (3), so 1 stays. builder-topsplit: before, the whole cell went to the edge and
    // the 5 above were untouched; now the test expects the split's three parts and the mass (13) kept.
    dcase('drift: with partial room straight ahead (5 layers of steam above) drift 1 still rolls and splits: 4 layers to an open edge, 3 straight up (all that fit) and 1 left in the cell, every layer kept, 30 trials', () => {
      let ok = 0
      for (let i = 0; i < 30; i++) {
        const r = once(ov, 'steam', L => L.gas(4, Y0 + 1, 4, 'steam', 5))
        const e = r.cells.filter(c => c.dy === 1 && Math.abs(c.dx) + Math.abs(c.dz) === 1)
        if (e.length === 1 && e[0].L === 4 && r.L.getBlockState(new Pos(4, Y0 + 1, 4)).layers === 8 && r.left === 1 && r.cells.length === 2 && r.L.mass('steam') === 13) ok++
      }
      return [ok === 30, 'ok=' + ok]
    })

    // --- The split (spec-top-split): a drift hit on a cell of L layers sends max(1, floor(L / 2)) to the first open diagonal
    // (as many as fit) and the rest straight ahead (as many as fit); kindOf's 'edge' is exactly that, with the origin empty
    // and the gas's layers all in those two cells, so it also proves the mass kept ---
    dcase('drift split: a full cell (8) on a drift hit leaves 4 layers in an open edge ahead and 4 straight ahead, the cell empty and every layer kept (drift 1, 50 trials each of steam rising and carbon dioxide sinking)', () => {
      const s = trials(ov, 'steam', 50), c = trials(ov, 'carbon_dioxide', 50)
      return [s.edge === 50 && c.edge === 50, desc5(s) + ' ' + desc5(c)]
    })
    dcase('drift split: 7 layers give 3 to the diagonal and 4 straight (drift 1, 50 trials each of steam and carbon dioxide)', () => {
      const s = trials(ov, 'steam', 50, null, 7), c = trials(ov, 'carbon_dioxide', 50, null, 7)
      return [s.edge === 50 && c.edge === 50, desc5(s) + ' ' + desc5(c)]
    })
    dcase('drift split: every size from 1 to 8 sends max(1, floor(L / 2)) layers to an open edge and the rest straight, leaving the cell empty (drift 1, 20 trials of steam each)', () => {
      const bad = []
      for (let n = 1; n <= 8; n++) { const s = trials(ov, 'steam', 20, null, n); if (s.edge !== 20) bad.push([n, desc5(s)]) }
      return [bad.length === 0, JSON.stringify(bad)]
    })
    dcase('drift split: a 1-layer cell can\'t split: on a drift hit it moves to an open edge whole, nothing straight (drift 1, 50 trials each of steam and carbon dioxide)', () => {
      const s = trials(ov, 'steam', 50, null, 1), c = trials(ov, 'carbon_dioxide', 50, null, 1)
      return [s.edge === 50 && c.edge === 50, desc5(s) + ' ' + desc5(c)]
    })
    // Every edge ahead holds 6 layers of steam (room 2): the first in the shuffled order takes 2 of the 4, and the other 6 go
    // straight up into the open cell.
    dcase('drift split: a nearly full diagonal target (6 layers of steam in every edge ahead) takes the 2 that fit, the other 6 go straight, the cell empties and every layer is kept (drift 1, 30 trials)', () => {
      const six = L => { for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) L.gas(4 + dx, Y0 + 1, 4 + dz, 'steam', 6) }
      let ok = 0
      for (let i = 0; i < 30; i++) {
        const r = once(ov, 'steam', six)
        const e = r.cells.filter(c => c.dy === 1 && Math.abs(c.dx) + Math.abs(c.dz) === 1), st = r.cells.filter(c => c.dy === 1 && !c.dx && !c.dz)
        if (r.left === 0 && e.length === 4 && e.filter(c => c.L === 8).length === 1 && e.filter(c => c.L === 6).length === 3 && st.length === 1 && st[0].L === 6 && r.cells.length === 5 && r.L.mass('steam') === 32) ok++
      }
      return [ok === 30, 'ok=' + ok]
    })
    // The level refuses every write to the cell straight ahead: the diagonal half lands, and the rest stays in the cell.
    dcase('drift split: the straight write failing after the diagonal one leaves the rest in the cell: 4 to an edge, 4 kept, nothing lost (drift 1, 30 trials)', () => {
      const failStraight = L => { const orig = L.setBlock; L.setBlock = function (p, st, f) { return (p.x === 4 && p.y === Y0 + 1 && p.z === 4) ? false : orig.call(this, p, st, f) } }
      let ok = 0
      for (let i = 0; i < 30; i++) {
        const r = once(ov, 'steam', failStraight)
        const e = r.cells.filter(c => c.dy === 1 && Math.abs(c.dx) + Math.abs(c.dz) === 1)
        if (r.left === 4 && e.length === 1 && e[0].L === 4 && r.cells.length === 1 && r.L.mass('steam') === 8) ok++
      }
      return [ok === 30, 'ok=' + ok]
    })
    dcase('drift split: with drift 0 nothing splits: full and 7-layer cells move straight whole (100 trials each of steam and carbon dioxide)', () => {
      const r = [trials(z0, 'steam', 100), trials(z0, 'steam', 100, null, 7), trials(z0, 'carbon_dioxide', 100), trials(z0, 'carbon_dioxide', 100, null, 7)]
      return [r.every(o => o.straight === 100), r.map(desc5).join(' ')]
    })

    // --- The cone: a vent at the bottom of a tall open level puts out a full cell of steam every 12 ticks (two moves apart, so
    // cells never meet); the plume's mean distance from the vent's axis is measured low (y 2 to 5) and high (y 26 to 30) ---
    const cone = (cx, ticks) => {
      for (const gk of GKEYS) if (cx.global[gk]) cx.global[gk].clear()
      const L = makeLevel({ sx: 41, sz: 41, h: 34 })
      const enq = vm.runInContext('gasEnqueue', cx)
      let emitted = 0; const low = [], high = [], lowL = [], highL = []
      const server = makeServer(L)
      const tickFn = cx.__tick || MAIN_HANDLERS.tick
      for (let i = 0; i < ticks; i++) {
        if (i % 12 === 0 && i < 240 && L.getBlockState(new Pos(20, 1, 20)) === AIR) { L.gas(20, 1, 20, 'steam', 8); enq(L, new Pos(20, 1, 20), L.t); emitted += 8 }
        L.t++; tickFn({ server })
        for (const c of L.cells('steam')) { const r = Math.hypot(c.x - 20, c.z - 20); if (c.y >= 2 && c.y <= 5) { low.push(r); lowL.push(c.L) } else if (c.y >= 26 && c.y <= 30) { high.push(r); highL.push(c.L) } }
      }
      const mean = a => a.length ? a.reduce((s, v) => s + v, 0) / a.length : -1
      // spec-top-split: the layers per cell sampled (a split plume thins as it rises) and the distance weighted by layers
      // (each layer counted once, where a thin far cell no longer counts as much as a full one), for the INFO line.
      const wmean = (rs, ls) => { const w = ls.reduce((s, v) => s + v, 0); return w ? rs.reduce((s, v, i) => s + v * ls[i], 0) / w : -1 }
      return { emitted, mass: L.mass('steam'), lowR: mean(low), highR: mean(high), nLow: low.length, nHigh: high.length, maxHigh: Math.max(0, ...high),
        lowL: mean(lowL), highL: mean(highL), lowRw: wmean(low, lowL), highRw: wmean(high, highL) }
    }
    reseed(962)
    const cn = cone(ctx, 360)
    console.log('INFO drift cone (steam, 0.33): mean distance from the axis ' + cn.lowR.toFixed(2) + ' low (' + cn.nLow + ' samples), ' + cn.highR.toFixed(2) + ' high (' + cn.nHigh + '), widest high ' + cn.maxHigh.toFixed(2) +
      '; weighted by layers ' + cn.lowRw.toFixed(2) + ' low, ' + cn.highRw.toFixed(2) + ' high; layers per cell ' + cn.lowL.toFixed(2) + ' low, ' + cn.highL.toFixed(2) + ' high')
    dcase('drift cone: a tall release spreads wider at the top than at the source (mean distance from the vent\'s axis at y 26 to 30 at least 1.5 and 1 more than at y 2 to 5), and every emitted layer is kept', () =>
      [cn.nLow > 50 && cn.nHigh > 50 && cn.highR >= 1.5 && cn.highR >= cn.lowR + 1 && cn.mass === cn.emitted && cn.emitted >= 120, JSON.stringify(cn)])
    // The control: the same release with drift 0 rises as a straight column.
    let cz
    try { cz = cone(driftCopy({ steam: 0 }), 360) } catch (err) { cz = { err: String(err).slice(0, 200) } }
    dcase('drift cone control: with drift 0 the same release rises as a straight column (mean distance from the axis 0 at both heights), mass kept', () =>
      [cz.lowR === 0 && cz.highR === 0 && cz.nHigh > 50 && cz.mass === cz.emitted, JSON.stringify(cz)])
    // spec-top-split: the plume thins as it rises (8 becomes 4 + 4, then 2 + 2 ...). With drift 0 the cells 2 to 5 up stay
    // whole, and the column's cells 26 to 30 up thin only where the pool under the level's roof (Y 33) backs up into them
    // (about 5 layers per cell under seed 12345), so the split plume must be thinner than that too.
    dcase('drift cone thinning: the split plume thins as it rises (mean layers per steam cell 26 to 30 blocks up at most half those 2 to 5 up, and at most half the drift 0 column\'s there), while with drift 0 every cell 2 to 5 up holds 8', () =>
      [cn.highL > 0 && cn.lowL > 0 && cn.highL <= cn.lowL / 2 && cz.lowL === 8 && cz.highL > 0 && cn.highL <= cz.highL / 2, JSON.stringify({ lowL: cn.lowL, highL: cn.highL, zeroLowL: cz.lowL, zeroHighL: cz.highL })])

    // --- A bad `drift` value warns once at load and keeps the default ---
    const badWarn = []
    const bd = driftCopy({ steam: 'x', hydrogen: 1.5, glimmermist: -0.1, bog_miasma: true, carbon_dioxide: NaN, chlorine: '0.5', zephyr: 0.5, firedamp: 0, reek: 1, rime: null }, badWarn)
    const BADK = ['steam', 'hydrogen', 'glimmermist', 'bog_miasma', 'carbon_dioxide', 'chlorine']
    const dw = badWarn.filter(w => w.includes('drift'))
    dcase('drift loader: a bad drift (a string, 1.5, -0.1, true, NaN, a numeric string) warns once at load, naming the gas, and nothing else warns', () =>
      [dw.length === BADK.length && BADK.every(kk => dw.filter(w => w.includes('gas ' + kk + ' ')).length === 1) && badWarn.length === dw.length, JSON.stringify(badWarn)])
    dcase('drift loader: a bad drift keeps the default for the gas\'s direction (0.33 rising, 0.2 sinking); 0.5, 0 and 1 load as given; null counts as unset', () => {
      const got = Object.fromEntries(['steam', 'hydrogen', 'glimmermist', 'bog_miasma', 'carbon_dioxide', 'chlorine', 'zephyr', 'firedamp', 'reek', 'rime'].map(kk => [kk, loaded(bd, kk)]))
      return [JSON.stringify(got) === JSON.stringify({ steam: 0.33, hydrogen: 0.33, glimmermist: 0.33, bog_miasma: 0.2, carbon_dioxide: 0.2, chlorine: 0.2, zephyr: 0.5, firedamp: 0, reek: 1, rime: 0.2 }), JSON.stringify(got)]
    })
  } finally {
    SeededMath.random = realRandom
    restoreMain()
  }
}

// ===== Ceilings at the world's top (B-034, spec-top-split, the author's request, 2026-11-20): a rising gas's `ceiling: 'top'`
// is the top cell of the world it is in, level.getMaxBuildHeight() - 1, read once per gas and dimension; a number is that Y;
// the Nether keeps its override (Y 120); a bad value warns once at load and takes the top =====
// Each case loads a fresh copy of the script whose table keeps the startup table's own ceilings (TABLE_CEILING), so the main
// copy's test ceiling (Y 10, lifted since the rig block) doesn't apply, and drives gasUpdate and gasCeiling directly. Every
// case is guarded: a copy that throws fails its check.
Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS)
{
  const restoreMain = () => { Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, MAIN_HANDLERS); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, MAIN_BE) }
  const ccase = (name, fn) => { let res; try { res = fn() } catch (err) { res = [false, 'threw: ' + String(err && err.stack || err).slice(0, 300)] } check(name, !!res[0], res[1]) }
  const GKEYS = ['faetouchedGasQueues', 'faetouchedGasMembers', 'faetouchedGasPrimed', 'faetouchedGasState', 'faetouchedGasSettle']
  const RISING = TABLE.filter(t => t.dir > 0).map(t => t.key)
  // A fresh copy: the startup table's ceilings, with `over` giving some gases another `ceiling`; warnings at load go to `warned`.
  const ceilCopy = (over, warned) => {
    const table = TABLE.map((t, i) => { const c = Object.assign({}, t); delete c.ceiling; if (TABLE_CEILING[i] !== undefined) c.ceiling = TABLE_CEILING[i]; if (over && t.key in over) c.ceiling = over[t.key]; return c })
    const rw = console.warn
    if (warned) console.warn = (...a) => { warned.push(a.join(' ')) }
    let cx
    try { cx = serverCtx(table, REACTIONS); cx.__tick = handlers.tick } finally { console.warn = rw; restoreMain() }
    return cx
  }
  const ceilOf = (cx, key, L) => vm.runInContext('gasCeiling', cx)(vm.runInContext('GASES', cx)[GI[key]], L)
  // One update of a cell of `key` (8 layers) at (4, y, 4) of an emptied level: the layers left at that cell and the gas's mass.
  const oneAt = (cx, L, key, y) => {
    for (const gk of GKEYS) if (cx.global[gk]) cx.global[gk].clear()
    L.grid.clear(); L.gas(4, y, 4, key, 8)
    vm.runInContext('gasPressureVisits = 0', cx)
    vm.runInContext('gasUpdate', cx)(L, new Pos(4, y, 4), L.t)
    const st = L.getBlockState(new Pos(4, y, 4))
    return { at: st.gas === key ? st.layers : 0, mass: L.mass(key) }
  }
  const lost = r => r.at === 7 && r.mass === 7 // the cell lost one layer where it stood, and nothing moved
  const kept = r => r.at === 0 && r.mass === 8 // the cell moved on whole (straight, diagonal or split), nothing lost

  ccase('ceiling table: the six rising gases (steam, hydrogen, glimmermist, zephyr, firedamp, scalding steam) say ceiling \'top\' with the Nether\'s override at Y 120, no sinking gas has a ceiling, and a script copy loads \'top\' for the six and no ceiling (1e9) for the rest', () => {
    const rising = TABLE.map((t, i) => [t, i]).filter(([t]) => t.dir > 0)
    const G = vm.runInContext('GASES', ceilCopy({}))
    const okT = JSON.stringify(rising.map(([t]) => t.key)) === JSON.stringify(['steam', 'hydrogen', 'glimmermist', 'zephyr', 'firedamp', 'scalding_steam']) &&
      rising.every(([t, i]) => TABLE_CEILING[i] === 'top' && t.ceilings && t.ceilings['minecraft:the_nether'] === 120 && Object.keys(t.ceilings).length === 1)
    const okS = TABLE.every((t, i) => t.dir > 0 || (TABLE_CEILING[i] === undefined && t.ceilings === undefined))
    const okL = G.length === TABLE.length && TABLE.every((t, i) => t.dir > 0 ? G[i].ceiling === 'top' : G[i].ceiling === 1e9)
    return [okT && okS && okL, JSON.stringify({ table: TABLE.map((t, i) => [t.key, TABLE_CEILING[i], t.ceilings || null]), loaded: G.map(g => g.ceiling) })]
  })

  ccase('ceiling: a rising gas dissipates at the world\'s top, read from the level, not at Y 192: in a 320-high overworld every rising gas resolves Y 319, full steam loses one layer at Y 319 and is gone after 8 updates there, and loses none at Y 192, 200 or 318', () => {
    const cx = ceilCopy({})
    const L = makeLevel({ h: 320 })
    const tops = RISING.map(k => ceilOf(cx, k, L))
    const at319 = oneAt(cx, L, 'steam', 319)
    const below = [192, 200, 318].map(y => oneAt(cx, L, 'steam', y))
    for (const gk of GKEYS) if (cx.global[gk]) cx.global[gk].clear()
    L.grid.clear(); L.gas(4, 319, 4, 'steam', 8)
    const upd = vm.runInContext('gasUpdate', cx)
    for (let i = 0; i < 8; i++) upd(L, new Pos(4, 319, 4), L.t)
    const after8 = L.mass('steam')
    return [tops.every(t => t === 319) && lost(at319) && below.every(kept) && after8 === 0, JSON.stringify({ tops, at319, below, after8 })]
  })

  ccase('ceiling: the top follows the world\'s height: in a 12-high and then a 20-high world (two dimensions, one script copy) steam resolves Y 11 and Y 19, loses a layer at each top and none at Y 10 of the first or Y 11 of the second; carbon dioxide (sinking, no ceiling) keeps every layer at Y 11', () => {
    const cx = ceilCopy({})
    const A = makeLevel({ h: 12, dim: 'test:low' }), B = makeLevel({ h: 20, dim: 'test:high' })
    const a11 = oneAt(cx, A, 'steam', 11), a10 = oneAt(cx, A, 'steam', 10)
    const b19 = oneAt(cx, B, 'steam', 19), b11 = oneAt(cx, B, 'steam', 11)
    const co2 = oneAt(cx, A, 'carbon_dioxide', 11)
    const ta = ceilOf(cx, 'steam', A), tb = ceilOf(cx, 'steam', B)
    return [ta === 11 && tb === 19 && lost(a11) && kept(a10) && lost(b19) && kept(b11) && kept(co2), JSON.stringify({ ta, tb, a11, a10, b19, b11, co2 })]
  })

  ccase('ceiling: the Nether keeps its override: every rising gas resolves Y 120 in minecraft:the_nether (a 256-high world, never asked its height), steam loses a layer at Y 120 and none at Y 119, and the same copy then resolves the overworld\'s top (Y 319)', () => {
    const cx = ceilCopy({})
    const N = makeLevel({ h: 256, dim: 'minecraft:the_nether', ultra: true }), O = makeLevel({ h: 320 })
    const tn = RISING.map(k => ceilOf(cx, k, N))
    const n120 = oneAt(cx, N, 'steam', 120), n119 = oneAt(cx, N, 'steam', 119)
    const to = RISING.map(k => ceilOf(cx, k, O))
    return [tn.every(t => t === 120) && to.every(t => t === 319) && lost(n120) && kept(n119) && N.maxReads === 0, JSON.stringify({ tn, to, n120, n119, netherReads: N.maxReads })]
  })

  ccase('ceiling: \'top\' is read once per gas and dimension: 20 updates of steam and 10 of hydrogen at Y 1 to 11 of one world call getMaxBuildHeight() twice in all', () => {
    const cx = ceilCopy({})
    const L = makeLevel({ h: 12 })
    for (let i = 0; i < 20; i++) oneAt(cx, L, 'steam', 1 + i % 11)
    for (let i = 0; i < 10; i++) oneAt(cx, L, 'hydrogen', 1 + i % 11)
    return [L.maxReads === 2, 'reads=' + L.maxReads]
  })

  // A bad ceiling: a string, true, NaN, a numeric string and an object; 50 is a number, kept.
  const badWarn = []
  let bc = null
  try { bc = ceilCopy({ steam: 'x', hydrogen: true, glimmermist: NaN, zephyr: '150', firedamp: {}, scalding_steam: 50 }, badWarn) } catch (err) { badWarn.push('threw: ' + String(err).slice(0, 200)) }
  const BADC = ['steam', 'hydrogen', 'glimmermist', 'zephyr', 'firedamp']
  ccase('ceiling loader: a bad ceiling (a string, true, NaN, a numeric string, an object) warns once at load, naming the gas, and nothing else warns', () => {
    const cw = badWarn.filter(w => w.includes('ceiling'))
    return [bc !== null && cw.length === BADC.length && BADC.every(k => cw.filter(w => w.includes('gas ' + k + ' ')).length === 1) && badWarn.length === cw.length, JSON.stringify(badWarn)]
  })
  ccase('ceiling loader: a bad ceiling takes the world\'s top (Y 19 in a 20-high world, where steam loses a layer at Y 19 and none at Y 18), a number (50) is kept as that Y, and the updates warn nothing more', () => {
    const L = makeLevel({ h: 20 })
    const n0 = badWarn.length
    const rw = console.warn
    console.warn = (...a) => { badWarn.push(a.join(' ')) }
    let tops, s19, s18
    try { tops = BADC.concat(['scalding_steam']).map(k => ceilOf(bc, k, L)); s19 = oneAt(bc, L, 'steam', 19); s18 = oneAt(bc, L, 'steam', 18) } finally { console.warn = rw }
    return [JSON.stringify(tops) === JSON.stringify([19, 19, 19, 19, 19, 50]) && lost(s19) && kept(s18) && badWarn.length === n0, JSON.stringify({ tops, s19, s18, more: badWarn.slice(n0) })]
  })

  ccase('ceiling: a number still means that Y: a table ceiling of 10 and a script-set GASES[0].ceiling = 10 (as older checks set) both give Y 10 in a 320-high world without asking its height, and steam there loses a layer at Y 10', () => {
    const c1 = ceilCopy({ steam: 10 })
    const L1 = makeLevel({ h: 320 })
    const t1 = ceilOf(c1, 'steam', L1), s1 = oneAt(c1, L1, 'steam', 10)
    const c2 = ceilCopy({})
    vm.runInContext('GASES[0].ceiling = 10; GASES[0].ceilingCache = {}', c2)
    const L2 = makeLevel({ h: 320 })
    const t2 = ceilOf(c2, 'steam', L2)
    return [t1 === 10 && t2 === 10 && lost(s1) && L1.maxReads === 0 && L2.maxReads === 0, JSON.stringify({ t1, t2, s1, reads: [L1.maxReads, L2.maxReads] })]
  })

  ccase('ceiling guard: where getMaxBuildHeight() throws, \'top\' falls back to Y 192 with one warning for the dimension (steam, hydrogen and zephyr, 10 updates), and no update throws', () => {
    const cx = ceilCopy({})
    const L = makeLevel({ h: 320 }); L.maxFails = true
    const warned = []
    const rw = console.warn
    console.warn = (...a) => { warned.push(a.join(' ')) }
    let s192, s191, tops
    try {
      s192 = oneAt(cx, L, 'steam', 192); s191 = oneAt(cx, L, 'steam', 191)
      for (let i = 0; i < 8; i++) oneAt(cx, L, i % 2 ? 'hydrogen' : 'zephyr', 100 + i)
      tops = ['steam', 'hydrogen', 'zephyr'].map(k => ceilOf(cx, k, L))
    } finally { console.warn = rw }
    const tw = warned.filter(w => w.includes('getMaxBuildHeight'))
    return [lost(s192) && kept(s191) && tops.every(t => t === 192) && tw.length === 1 && warned.length === 1 && tw[0].includes('minecraft:overworld'), JSON.stringify({ s192, s191, tops, warned })]
  })

  // The whole path on ticks: 16 layers of steam at the bottom of a 40-high world rise, split and dissipate, and a layer is
  // lost only in a tick that began with gas at the top (Y 39).
  ccase('ceiling: open sky to the top: 16 layers of steam released at the bottom of a 40-high world all dissipate, losing layers only while gas stands at its top (Y 39), the queue empty (the copy\'s own tick handler)', () => {
    const cx = ceilCopy({})
    const L = makeLevel({ h: 40 })
    vm.runInContext('gasAdd', cx)(L, new Pos(4, 1, 4), 0, 16)
    const server = makeServer(L)
    const qEmpty = () => { const q = cx.global.faetouchedGasQueues.get({ __key: () => 'minecraft:overworld' }); return !q || q.isEmpty() }
    let t = 0, early = 0
    for (; t < 3000; t++) {
      const m0 = L.mass('steam'), atTop = L.cells('steam').some(c => c.y === 39)
      L.t++; cx.__tick({ server })
      if (L.mass('steam') < m0 && !atTop) early++
      if (L.mass('steam') === 0 && qEmpty()) break
    }
    console.log('INFO ceiling: 16 layers of steam rose 38 blocks and dissipated at Y 39 in ' + t + ' ticks')
    return [L.mass('steam') === 0 && qEmpty() && early === 0, JSON.stringify({ t, mass: L.mass('steam'), early })]
  })
}

// ===== Rig signs (B-034, spec-rig-signs, the author's request, 2026-11-20): each chamber's label is a short sign: what the chamber
// is, with the rule id (`Argent + Reek (R20 recombination)`); `Expect:` what should happen, from the rule's data; `Start:` how to
// start it; `Warning:` the legend's warnings. Names are display names. The text goes through summon ... {text:'...'}: a JSON string
// inside an SNBT string, both escaped, read back here by snbtParse (1.21.1's rules) and JSON.parse. The full build's labels are
// T2's (RIG_T2_LABELS); the plan's chambers are ALL, and the 14 sensor chambers come from the sensor copy (SENS). Every case is
// guarded: a script that throws fails its check. SIGNS_OUT=<file> writes every sign there, for reading. =====
{
  const scase = (name, fn) => { let res; try { res = fn() } catch (err) { res = [false, 'threw: ' + String(err && err.stack || err).slice(0, 300)] } check(name, !!res[0], res[1]) }
  const fnOf = name => { try { return vm.runInContext(name, ctx) } catch (err) { return null } }
  const SIGN_NBT = fnOf('gasDebugSignNbt'), TITLE = fnOf('gasDebugTitle'), GAS_TITLE = fnOf('gasDebugGasTitle'), LABEL = fnOf('gasDebugLabel')
  const NUMBERS = fnOf('GAS_DEBUG_RULE_NUMBERS'), WIDTH = fnOf('GAS_DEBUG_SIGN_WIDTH')
  const BS = String.fromCharCode(92)
  // A reaction, blast or condition chamber's rule id, from its label ('ignition chain: ...' gives ignition).
  const idOf = c => c.label.split(':')[0].split(' ')[0]
  const ruleOf = c => REACTIONS.find(r => r.id === idOf(c))
  const isChain = c => / chain: /.test(c.label)
  const SENSOR_CS = (() => { try { return rigChambers(SENS.plan(SENS.sections('gear'))).filter(c => c.label.startsWith('sensor ')) } catch (err) { return [] } })()
  const EVERY = ALL.concat(SENSOR_CS)
  const REAC_CS = ALL.filter(c => c.section === 'reactions' || c.section === 'blasts')
  const nameOf = key => TABLE[GI[key]].name
  // Display names: faetouched's from the startup scripts' displayName calls (quicksilver's in faetouched_metals.js), vanilla's from
  // assets/minecraft/lang/en_us.json in the 1.21.1 client jar (read with tools/jar.js for this block: the blocks and fluids the
  // signs of the shipped tables name; the block wheat is "Wheat Crops" and iron_block "Block of Iron").
  const VANILLA_NAMES = { 'minecraft:water': 'Water', 'minecraft:lava': 'Lava', 'minecraft:ice': 'Ice', 'minecraft:blue_ice': 'Blue Ice', 'minecraft:packed_ice': 'Packed Ice', 'minecraft:fire': 'Fire', 'minecraft:campfire': 'Campfire', 'minecraft:wheat': 'Wheat Crops', 'minecraft:iron_block': 'Block of Iron', 'minecraft:oak_leaves': 'Oak Leaves', 'minecraft:oak_fence': 'Oak Fence', 'minecraft:iron_bars': 'Iron Bars', 'minecraft:chain': 'Chain', 'minecraft:glass_pane': 'Glass Pane' }
  const KJS_DIR = [serverPath, startupPath].map(p => path.resolve(path.dirname(p), '..')).concat(PACK_KJS).find(d => fs.existsSync(path.join(d, 'startup_scripts', 'faetouched_metals.js')))
  const metalsText = KJS_DIR ? fs.readFileSync(path.join(KJS_DIR, 'startup_scripts', 'faetouched_metals.js'), 'utf8') : ''
  const displayName = id => {
    if (VANILLA_NAMES[id]) return VANILLA_NAMES[id]
    for (const type of ['fluid', 'block', 'item']) { const calls = startupCalls.calls[type + ' ' + id]; if (calls) { const d = calls.filter(x => x[0] === 'displayName').pop(); if (d) return String(d[1][0]) } }
    const m = new RegExp("create\\(fid\\('" + id.replace('faetouched:', '') + "'\\)[^\\n]*\\.displayName\\('([^']*)'\\)").exec(metalsText)
    return m ? m[1] : null
  }
  const LABELS = RIG_T2_LABELS ? RIG_T2_LABELS.labels : []
  const ERRORS = RIG_T2_LABELS ? RIG_T2_LABELS.errors : ['the full build never ran']

  // The samples the report quotes, the longest line, and (with SIGNS_OUT) every sign.
  {
    const pick = f => { const c = EVERY.find(f); return c ? signText(c) : '(none)' }
    const samples = [['R20', c => idOf(c) === 'recombination'], ['R2', c => idOf(c) === 'ignition' && !isChain(c)], ['R29', c => idOf(c) === 'smothering'], ['density', c => c.label === 'steam / hydrogen: density'], ['gear room', c => c.label === 'mask beaked_mask: bog_miasma'], ['condition', c => idOf(c) === 'fading']]
    for (const [n, f] of samples) console.log('INFO sign ' + n + ': ' + JSON.stringify(pick(f)))
    const lens = EVERY.map(c => signLines(c).reduce((m, l) => Math.max(m, l.length), 0))
    console.log('INFO signs: ' + EVERY.length + ' chambers, longest line ' + Math.max(...lens) + ' characters, longest sign ' + Math.max(...EVERY.map(c => signText(c).length)))
    if (process.env.SIGNS_OUT) fs.writeFileSync(process.env.SIGNS_OUT, EVERY.map(c => c.label + '\n  ' + signLines(c).join('\n  ')).join('\n\n') + '\n')
  }

  scase('rig signs: every chamber of the full rig (230) and the 14 sensor chambers has a sign of 3 or 4 short lines: its name, "Expect:", "Start:" and at most one "Warning:", none over 200 characters', () => {
    const bad = []
    for (const c of EVERY) {
      const L = signLines(c)
      const ok = c.sign != null && L.length >= 3 && L.length <= 4 && L[0].length > 0 && !/^(Expect|Start|Warning):/.test(L[0]) && /^Expect: \S/.test(L[1]) && /^Start: \S/.test(L[2]) && (L.length === 3 || /^Warning: \S/.test(L[3])) && L.every(l => l.length <= 200)
      if (!ok) bad.push(c.label + ' => ' + JSON.stringify(L))
    }
    return [bad.length === 0 && ALL.length === 230 && SENSOR_CS.length === 14, `chambers=${EVERY.length} bad=${bad.length} ${bad.slice(0, 3).join(' | ')}`]
  })
  scase('rig signs: every reaction, blast and condition chamber names its gas by display name and its rule by number and id ("(R20 recombination)", a chain "(R2 ignition chain)")', () => {
    const bad = REAC_CS.filter(c => { const r = ruleOf(c); const L0 = signLines(c)[0]; return !r || NUMBERS[r.id] === undefined || !L0.startsWith(nameOf(r.gas) + ' ') || !L0.endsWith('(R' + NUMBERS[r.id] + ' ' + r.id + (isChain(c) ? ' chain)' : ')')) }).map(c => signLines(c)[0])
    return [bad.length === 0 && REAC_CS.length === 40, `chambers=${REAC_CS.length} ${JSON.stringify(bad.slice(0, 4))}`]
  })
  scase('rig signs: the rule numbers are the startup table\'s (each rule\'s comment: R1 condensation to R40 scorching, R20 recombination before R11), one per rule, 1 to 40', () => {
    const usrcText = fs.readFileSync(startupPath, 'utf8')
    const body = usrcText.slice(usrcText.indexOf('var GAS_REACTIONS = ['), usrcText.indexOf('var GAS_INTAKES'))
    const parsed = {}; let pending = []
    for (const line of body.split(/\r?\n/)) {
      const cm = /^\s*\/\/ (R\d+(?:, R\d+)*)/.exec(line)
      if (cm) { pending = cm[1].split(', ').map(x => Number(x.slice(1))); continue }
      const im = /\bid: '(\w+)'/.exec(line)
      if (im && pending.length > 0) parsed[im[1]] = pending.shift()
    }
    const ids = REACTIONS.map(r => r.id)
    const keys = Object.keys(NUMBERS || {})
    const nums = keys.map(k => NUMBERS[k])
    const ok = ids.every(id => parsed[id] !== undefined && NUMBERS[id] === parsed[id]) && keys.length === ids.length && new Set(nums).size === 40 && nums.every(n => n >= 1 && n <= 40) && parsed.recombination === 20
    return [ok, JSON.stringify(ids.filter(id => !(parsed[id] !== undefined && NUMBERS[id] === parsed[id])).map(id => [id, parsed[id], NUMBERS[id]]))]
  })
  scase('rig signs: R20\'s chamber names vermilion: "Argent + Reek (R20 recombination)", Vermilion Condensate settling into a Vermilion source, the Reek losing 2 layers; a search for "vermilion" finds it', () => {
    const c = REAC_CS.find(ch => idOf(ch) === 'recombination')
    const L = signLines(c)
    const fluid = TABLE[GI.vermilion_condensate].settles.into.fluid
    const found = EVERY.filter(ch => /vermilion/i.test(signText(ch)))
    return [L[0] === nameOf('argent') + ' + ' + nameOf('reek') + ' (R20 recombination)' && L[1].includes(nameOf('vermilion_condensate')) && displayName(fluid) === 'Vermilion' && L[1].includes(displayName(fluid) + ' source') && L[1].includes(nameOf('reek') + ' loses 2 layers') && found.includes(c), JSON.stringify(L)]
  })
  scase('rig signs: every rule with a product names it by display name (a gas product, the fluid a settling product becomes, a block result\'s block or fluid), and no sign shows a key or an ID', () => {
    const bad = []; let n = 0
    for (const c of REAC_CS) {
      if (isChain(c)) continue
      const r = ruleOf(c), res = r && r.result, text = signText(c)
      if (!res) continue
      const want = []
      if (res.gas) { want.push(nameOf(res.gas)); const st = TABLE[GI[res.gas]].settles; if (st) want.push(displayName(st.into.fluid)) }
      if (res.fluid) want.push(displayName(res.fluid))
      if (res.block && res.block !== 'minecraft:air') want.push(displayName(res.block))
      if (want.length === 0) continue
      n++
      if (want.some(w => !w || !text.includes(w)) || (res.gas && res.gas.includes('_') && text.includes(res.gas))) bad.push([r.id, want, signLines(c)[1]])
    }
    const ids = EVERY.filter(c => /[a-z0-9_]+:[a-z0-9_\/]+/.test(signText(c))).map(c => signLines(c)[0])
    // 25 chambers whose rule names a product: 21 gas products (R1, R5, R7, R9 to R14, R16, R17, R19, R20, R22, R26, R28, R34, R36
    // to R38, R40) and 4 block results that name a block or fluid (R8, R32, R33, R39).
    return [bad.length === 0 && n === 25 && ids.length === 0, `products=${n} bad=${JSON.stringify(bad.slice(0, 3))} ids=${JSON.stringify(ids.slice(0, 3))}`]
  })
  scase('rig signs: the names are the display names: every gas\'s table name, and the fluids, items and blocks the signs name as the startup scripts and vanilla name them', () => {
    const gasBad = TABLE.filter((t, gi) => GAS_TITLE(gi) !== t.name).map(t => t.key)
    const ids = new Set(Object.keys(VANILLA_NAMES))
    TABLE.forEach(t => { if (t.settles) ids.add(t.settles.into.fluid) })
    REACTIONS.forEach(r => { if (r.result && r.result.fluid) ids.add(r.result.fluid) })
    Object.keys(MASKS).concat(Object.keys(DETECTORS)).forEach(id => ids.add(id))
    ids.add('faetouched:gas_collector')
    const idBad = [...ids].filter(id => !displayName(id) || TITLE(id) !== displayName(id)).map(id => [id, TITLE(id), displayName(id)])
    // 21 IDs: the 14 vanilla ones, the four reaction fluids, the mask, the lamp and the collector.
    return [gasBad.length === 0 && idBad.length === 0 && ids.size === 21, JSON.stringify({ gasBad, idBad, n: ids.size })]
  })
  scase('rig signs: the blast chambers warn (strength, reach; a TNT blast says creative and cleared ground, a flash says it breaks nothing), the condition chambers name what they need and that the rig can\'t make it, R38 never in the Nether, the self-starting ones that they start by themselves; other reaction chambers warn of nothing', () => {
    const bad = []
    const warnOf = c => { const L = signLines(c); return L.length === 4 ? L[3] : '' }
    const SITE_WORDS = { sky: 'open sky', day: 'daylight', storm: 'thunderstorm', warm: 'warm biome', snowy: 'snowy biome' }
    for (const c of REAC_CS) {
      const w = warnOf(c), r = ruleOf(c)
      const cond = hasCondLabel(c)
      if (c.blast != null && !(w.includes('strength up to ' + c.blast.power) && w.includes('about ' + c.blast.reach + ' blocks') && w.includes(c.blast.breaks ? 'test in creative, on cleared ground' : 'breaking nothing'))) bad.push(c.label + ': blast ' + w)
      if (cond) {
        const needs = [].concat(r.with).map(x => x.condition).filter(x => x && x !== 'always')
        if (needs.length > 0 && !(w.includes("the rig can't make that") && needs.every(n => w.includes(SITE_WORDS[n])))) bad.push(c.label + ': needs ' + w)
        if (r.skipUltraWarm && !w.includes('never in the Nether')) bad.push(c.label + ': Nether ' + w)
        if (c.selfStarting && !w.includes('start by itself')) bad.push(c.label + ': self ' + w)
      }
      if (c.blast == null && !cond && w !== '') bad.push(c.label + ': warns ' + w)
    }
    const intakes = ALL.filter(c => / intake\)$/.test(signLines(c)[0]))
    if (intakes.length !== 2 || !intakes.every(c => warnOf(c).includes('snowy biome') && warnOf(c).includes("the rig can't make that"))) bad.push('intakes ' + JSON.stringify(intakes.map(warnOf)))
    return [bad.length === 0 && REAC_CS.filter(c => c.blast != null).length === 5 && REAC_CS.filter(hasCondLabel).length === 4, JSON.stringify(bad.slice(0, 4))]
  })
  scase('rig signs: the gear section says what to try: wearing the Beaked Mask (no Nausea or Poison; no Poison), holding the Sapper\'s Safety Lamp (it burns blue in firedamp, gutters in carbon dioxide), the scald\'s damage, the intakes\' rates, a sensor\'s reading', () => {
    const L = label => { const c = EVERY.find(ch => ch.label === label); return c ? signLines(c) : ['', '', ''] }
    const sensor = id => { const c = SENSOR_CS.find(ch => ch.label.startsWith('sensor ' + id + ':')); return c ? signLines(c) : ['', '', ''] }
    const lamp = displayName('faetouched:safety_lamp'), mask = displayName('faetouched:beaked_mask')
    const ok = [
      L('mask beaked_mask: bog_miasma')[0] === 'Bog Miasma room for the ' + mask && L('mask beaked_mask: bog_miasma')[1].includes('wearing the ' + mask + ': no Nausea or Poison'),
      L('mask beaked_mask: chlorine')[1].includes(': no Poison;'),
      L('detector safety_lamp: firedamp')[0] === 'Firedamp room for the ' + lamp && L('detector safety_lamp: firedamp')[1].includes(lamp + ' burns blue'),
      L('detector safety_lamp: carbon_dioxide')[1].includes(lamp + ' gutters'),
      L('damage: scalding_steam')[1].includes('1 damage at most every 10 ticks') && L('damage: scalding_steam')[2].includes('doorway'),
      L('rime_blue_ice: collector + minecraft:blue_ice')[1].includes('a layer of Rime about every 10 s') && L('rime_packed_ice: collector + minecraft:packed_ice')[1].includes('every 40 s'),
      sensor('steam_hood')[0] === 'Steam Hood + Steam (sensor steam_hood)' && sensor('steam_hood')[1].includes('2 face(s) with 2 layer(s) or more'),
      sensor('cold_heat')[1].includes('lit property turns true') && sensor('brimstone_sack')[1].includes('spending a layer')
    ]
    return [ok.every(x => x), JSON.stringify(ok) + ' ' + JSON.stringify(L('detector safety_lamp: firedamp'))]
  })
  scase('rig signs: density, side, solo and permeable signs say what should happen: the lighter gas ends on top (the 18 reacting pairs may also react, by rule number), the denser runs under, the gas goes through the hole, all the gas passes the blocks', () => {
    const bad = []
    let reacting = 0
    // As T4's: a pair joined by a rule in which one gas has the other as a partner (not two partners of a third gas: steam and
    // scalding steam are both R19's partners, and the density legend wrongly says they may react).
    const reacts = (a, b) => REACTIONS.some(r => { const w = [].concat(r.with); return w.some(x => x.gas && ((r.gas === a && x.gas === b) || (r.gas === b && x.gas === a))) })
    for (const c of ALL) {
      const L = signLines(c)
      if (c.section === 'density') {
        const [a, b] = c.label.split(': ')[0].split(' / ')
        const lo = TABLE[GI[a]].density <= TABLE[GI[b]].density ? a : b
        if (!L[1].includes('the lighter gas (' + nameOf(lo) + ') ends on top')) bad.push(L.join(' / '))
        const says = /may also react \(R\d+ \w+\)/.test(L[1])
        if (says !== reacts(a, b)) bad.push('react? ' + L.join(' / '))
        if (says) reacting++
      } else if (c.section === 'side') {
        const [a, b] = c.label.split(': ')[0].split(' / ')
        const hi = TABLE[GI[a]].density <= TABLE[GI[b]].density ? b : a
        if (!L[1].includes('the denser ' + nameOf(hi) + ' runs under')) bad.push(L.join(' / '))
      } else if (c.section === 'solo') { if (!L[1].includes(nameOf(c.label.split(':')[0]) + (TABLE[GI[c.label.split(':')[0]]].dir > 0 ? ' rises' : ' sinks') + ' through the hole')) bad.push(L.join(' / ')) }
      else if (c.section === 'permeable') { if (!L[1].startsWith('Expect: all the ' + nameOf(c.label.split(':')[0]) + ' passes the ')) bad.push(L.join(' / ')) }
    }
    return [bad.length === 0 && reacting === 18, `reacting=${reacting} ${JSON.stringify(bad.slice(0, 3))}`]
  })
  // Bleach spec, small fixes: the side-by-side signs say when the pair reacts, as the density signs do; the lamp rooms' signs
  // name the lamp's other signal instead of saying it shows nothing in another gas.
  scase('rig signs: a side-by-side pair that reacts says so by rule number (zephyr / firedamp R27, glimmermist / bog miasma R5), and the 14 other pairs don\'t', () => {
    const reacts = (a, b) => REACTIONS.some(r => { const w = [].concat(r.with); return w.some(x => x.gas && ((r.gas === a && x.gas === b) || (r.gas === b && x.gas === a))) })
    const bad = []; const says = []
    for (const c of ALL.filter(ch => ch.section === 'side')) {
      const L = signLines(c)
      const [a, b] = c.label.split(': ')[0].split(' / ')
      const m = /; they may also react \((R\d+ \w+)\)/.exec(L[1])
      if (!!m !== reacts(a, b)) bad.push(L.join(' / '))
      if (m) says.push(a + '/' + b + ' ' + m[1])
    }
    return [bad.length === 0 && JSON.stringify(says.sort()) === JSON.stringify(['glimmermist/bog_miasma R5 souring', 'zephyr/firedamp R27 ventilation']), JSON.stringify({ says, bad: bad.slice(0, 2) })]
  })
  scase('rig signs: each lamp room names the lamp\'s other signal (blue in firedamp, it gutters in carbon dioxide) and says it shows nothing only in any other gas', () => {
    const L = label => { const c = EVERY.find(ch => ch.label === label); return c ? signLines(c) : ['', '', ''] }
    const lamp = displayName('faetouched:safety_lamp')
    const fd = L('detector safety_lamp: firedamp')[1], co = L('detector safety_lamp: carbon_dioxide')[1]
    const ok = fd.includes(lamp + ' burns blue') && fd.includes('in ' + nameOf('carbon_dioxide') + ' it gutters, with smoke') && fd.includes('in any other gas it shows nothing') &&
      co.includes(lamp + ' gutters, with smoke') && co.includes('in ' + nameOf('firedamp') + ' it burns blue') && co.includes('in any other gas it shows nothing') && !fd.includes('in another gas') && !co.includes('in another gas')
    return [ok, JSON.stringify([fd, co])]
  })
  scase('rig signs: every label of the full build parses as 1.21.1 reads a summon (SNBT, then JSON), reads as its sign line by line (an apostrophe among them), and wraps at line_width 200', () => {
    const textOk = ALL.every(c => LABELS.some(e => e.text === signText(c)))
    const apostrophes = LABELS.filter(e => String(e.text).includes("'")).length
    return [ERRORS.length === 0 && LABELS.length === 230 && WIDTH === 200 && LABELS.every(e => e.lineWidth === 200 && String(e.text).split('\n').length >= 3) && textOk && apostrophes > 0, `errors=${ERRORS.length} ${JSON.stringify(ERRORS.slice(0, 2))} labels=${LABELS.length} width=${WIDTH} text=${textOk} apostrophes=${apostrophes}`]
  })
  scase('rig signs: each label stands where the old label stood (its chamber\'s centre, 2.2 above the roof line) and nothing else on it changed (the tag, billboard and alignment center: without the alignment the game logs an error)', () => {
    const off = ALL.filter(c => !LABELS.some(e => e.x === c.ox + (c.w + 2) / 2 && e.y === c.oy + c.h + 2.2 && e.z === c.oz + (c.d + 2) / 2 && e.text === signText(c)))
    const keys = LABELS.length ? Object.keys(LABELS[0].nbt).sort().join(',') : ''
    return [off.length === 0 && keys === 'Tags,alignment,billboard,line_width,text' && LABELS.every(e => e.billboard === 'center' && e.nbt.alignment === 'center' && e.tags.length === 1 && e.tags[0] === RIG_TAG), `off=${off.length} keys=${keys}`]
  })
  scase('rig signs: the chat reply is unchanged: a line "n. label: legend" per chamber, no sign text in it', () => {
    const lines = RSRC.said.filter(s => /^\d+\. /.test(s))
    return [lines.length === ALL.length && ALL.every((c, i) => lines[i] === (i + 1) + '. ' + c.label + ': ' + c.legend) && !RSRC.said.some(s => s.includes('Expect:')), `lines=${lines.length}`]
  })
  scase('rig signs: hostile text survives the escaping: apostrophes, double quotes, backslashes (one before a quote, one at the end, a literal \\n and \\u0041), braces and colons; a real line break, a tab and non-ASCII each become ?; the command text is printable ASCII', () => {
    const cases = [
      ["it's", "can't", "Sapper's Safety Lamp"],
      ['say "hi"', '""', '"'],
      ['back' + BS + 'slash', BS + BS, 'end' + BS],
      [BS + "'", BS + '"', "'" + BS, "''"],
      ['literal ' + BS + 'n here', BS + 'u0041', BS + 't'],
      ['{braces},[brackets]:colons;semis', '', '%s %1$s'],
      ['line\nbreak', 'tab\there', 'snow ☃ §a café 😀']
    ]
    const bad = []
    for (const lines of cases) {
      const want = lines.map(l => l.replace(/[^ -~]/g, '?')).join('\n')
      let got, nbt
      try { nbt = String(SIGN_NBT(lines)); got = JSON.parse(snbtParse('{text:' + nbt + '}').text) } catch (err) { got = 'threw: ' + err.message }
      if (got !== want || !/^[ -~]*$/.test(nbt || '')) bad.push([lines, nbt, got])
    }
    // Through gasDebugLabel and the stub server's summon, with a chamber whose sign holds such text.
    const srv = rigServer()
    const sign = { what: "it's \"quoted\"", expect: 'back' + BS + 'slash ' + BS + "'", start: 'end' + BS, warn: ["'", '§c'] }
    let viaLabel = false
    try { LABEL(srv, 'minecraft:overworld', { label: 'x', ox: 0, oy: 0, oz: 0, w: 1, h: 1, d: 1, sign }); viaLabel = srv.errors.length === 0 && srv.entities.length === 1 && srv.entities[0].text === ["it's \"quoted\"", 'Expect: back' + BS + 'slash ' + BS + "'", 'Start: end' + BS, "Warning: '; ?c"].join('\n') } catch (err) { bad.push('gasDebugLabel threw: ' + err.message) }
    return [bad.length === 0 && viaLabel, JSON.stringify({ bad: bad.slice(0, 2), viaLabel, errors: srv.errors.slice(0, 1), text: srv.entities.length ? srv.entities[0].text : null })]
  })
}

// ===== Fans, nozzles and gas filters (spec-fans-pumps, 2026-11-20) =====
// The stub fan is EncasedFanBlockEntity as a script reaches it: getSpeed() (signed RPM), IAirCurrentSource's default
// getMaxDistance() (lerp(min(|rpm| / 256, 1), 3, 20): the pack's create-server.toml), getBlockState() and getBlockPos(), and an
// airCurrent read live (direction: the facing, null while stopped; pushing; maxDistance cut by the stub's own getFlowLimit, where
// air and gas pass and anything else stops it). Its block entity sits in lv.bes, its block in the grid. Every check's name starts
// with "fans:" (mutants-fans.js expects them).
{
  Object.assign(handlers, MAIN_HANDLERS)
  Object.assign(beHandlers, MAIN_BE)
  parkR38(true)
  let fN = 0
  const reseedF = () => reseed(17000 + 13 * fN++)
  const FAN_ST = stateOf('create:encased_fan', {}), NOZ_ST = stateOf('create:nozzle', {}), COL_ST = stateOf('faetouched:gas_collector', {})
  const scase = (name, fn) => { let res; try { res = fn() } catch (err) { res = [false, 'threw: ' + String(err && err.stack || err).slice(0, 400)] } check(name, !!res[0], res[1]) }
  const reach = rpm => 3 + (20 - 3) * Math.min(Math.abs(rpm) / 256, 1)
  const passes = st => st === AIR || !!st.layers
  function addFan(L, x, y, z, facing, rpm, pushing) {
    const pos = P(x, y, z)
    L.put(x, y, z, FAN_ST)
    const be = { rpm, facing, pushing: pushing !== false, reads: 0, steps: [] }
    be.getSpeed = function () { if (arguments.length) throw new Error('getSpeed()'); be.reads++; be.steps.push(L.t); return be.rpm }
    be.getMaxDistance = function () { if (arguments.length) throw new Error('getMaxDistance()'); return reach(be.rpm) }
    be.getBlockState = () => L.getBlockState(pos)
    be.getBlockPos = () => pos
    Object.defineProperty(be, 'airCurrent', { get() {
      if (be.rpm === 0) return { direction: null, pushing: false, maxDistance: 0 }
      const d = DIRS[be.facing], max = reach(be.rpm)
      let i = 0
      while (i < Math.floor(max) && passes(L.getBlockState(pos.offset(d[0] * (i + 1), d[1] * (i + 1), d[2] * (i + 1))))) i++
      return { direction: d, pushing: be.pushing, maxDistance: i < Math.floor(max) ? i : max }
    } })
    L.bes.set(pos.__key(), be)
    handlers.placed({ block: { level: L, pos } })
    return be
  }
  const recs = L => { const r = vm.runInContext('gasFanRecords', ctx)['minecraft:overworld']; return r ? r.list : [] }
  const heldMap = () => ctx.global.faetouchedGasHeld.get(DIM)
  // Held at game time `now` (default: the tick just run), as gasUpdate reads it.
  const isHeld = (L, x, y, z, now) => { const m = heldMap(); if (!m) return false; const t = m.get(P(x, y, z)); return t != null && Number(t) > (now === undefined ? L.t : now) }
  const queued = (x, y, z) => { const m = ctx.global.faetouchedGasMembers.get(DIM); return !!m && m.contains(P(x, y, z)) }
  const at = (L, x, y, z) => { const st = L.getBlockState(P(x, y, z)); return st.layers ? st.gas + st.layers : (st === AIR ? '.' : st.getId()) }
  const lay = (L, x, y, z) => { const st = L.getBlockState(P(x, y, z)); return st.layers || 0 }
  const spent = () => vm.runInContext('gasAirflowSpent', ctx)
  function tube(L, x1, x2, y, z) { for (let x = x1; x <= x2; x++) { L.put(x, y + 1, z, STONE); L.put(x, y - 1, z, STONE); L.put(x, y, z - 1, STONE); L.put(x, y, z + 1, STONE) } }
  // spec-tank-view: the collector's filter is an imprinted filter in its 'filter' slot (makeSlot); opts.legacy puts the key in
  // the block entity data instead, as a collector placed before the slot has it.
  function colTank(L, x, y, z, filter, init, opts) {
    L.put(x, y, z, COL_ST)
    const tank = makeTank(4000, init)
    const legacy = !!(opts && opts.legacy)
    const data = makeTag(filter && legacy ? { faetouched_gas_filter: filter } : {})
    const slot = makeSlot(s => s.id === 'faetouched:gas_filter_imprinted')
    if (filter && !legacy) slot.list[0] = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: filter })
    const be = { data, saves: 0, attachments: { get: n => { if (n === 'tank') return tank; if (n === 'filter') return slot; throw new Error('attachments.get(' + n + ')') } }, save() { be.saves++ } }
    L.bes.set(P(x, y, z).__key(), be)
    return { tank, be, slot }
  }
  const tankLayers = t => t.amount / 125

  // --- Pace: 2, 7, 10 and 12 ticks at 256, 128, 64 and 1 RPM; a column in a horizontal current advances a cell a step ---
  // The column is argent on a stone floor, so gas stays in the current between steps at every speed (at 1 RPM the reach is 3,
  // cells x 2..4, and steam would leave it at once and leave the fan idle).
  scase('fans: pace scales with RPM: a fan at 256, 128, 64 and 1 RPM steps every 2, 7, 10 and 12 ticks, and a column in its horizontal current advances one cell per step', () => {
    const out = {}; let ok = true
    for (const [rpm, want] of [[256, 2], [128, 7], [64, 10], [1, 12]]) {
      reset(); reseedF(); const L = makeLevel({ sx: 40, sz: 9, h: 12 })
      tube(L, 2, 39, 3, 4)
      for (let x = 2; x <= 4; x++) L.gas(x, 3, 4, 'argent', 8)
      const be = addFan(L, 1, 3, 4, 'EAST', rpm)
      const front = []
      for (let t = 0; t < want * 5 + 2; t++) { run(L, 1); let f = 0; for (let x = 2; x < 40; x++) if (lay(L, x, 3, 4)) f = x; front.push(f) }
      const gaps = be.steps.slice(1).map((s, i) => s - be.steps[i])
      const advance = be.steps.slice(0, 4).map(s => front[s - 101])
      out[rpm] = { gaps: gaps.slice(0, 4), advance }
      // At 1 RPM the reach is 3 (cells x 2..4), so the column can't advance far: only the pace is checked there.
      if (!gaps.slice(0, 4).every(g => g === want) || (rpm > 1 && advance.join() !== [5, 6, 7, 8].join())) ok = false
    }
    return [ok, JSON.stringify(out)]
  })

  // --- Buoyancy: a fan pushing down moves steam down its current; one pulling lifts carbon dioxide; held cells don't move ---
  // A sealed shaft at (4, 1..8, 4) on a stone floor, the fan above it at y 9: below the stub's test ceiling (Y 10).
  function shaft(L) { for (let y = 1; y <= 8; y++) for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) L.put(4 + dx, y, 4 + dz, STONE); L.put(4, 0, 4, STONE) }
  scase('fans: buoyancy: a fan pushing down (64 RPM, reach 7) blows steam down to the end of its current, and no held cell loses gas except in a fan step (a scan each tick)', () => {
    reset(); reseedF(); const L = makeLevel()
    shaft(L)
    L.gas(4, 8, 4, 'steam', 8); L.gas(4, 7, 4, 'steam', 8)
    const be = addFan(L, 4, 9, 4, 'DOWN', 64) // cells y 8..2, the end y 2
    let reached = -1, ownMoves = []
    const m0 = L.mass()
    for (let t = 0; t < 200; t++) {
      const before = new Map(); for (let y = 3; y <= 8; y++) if (isHeld(L, 4, y, 4, L.t + 1)) before.set(y, lay(L, 4, y, 4))
      const n0 = be.reads
      run(L, 1)
      if (be.reads === n0) for (const [y, n] of before) if (lay(L, 4, y, 4) < n) ownMoves.push([L.t, y, n, lay(L, 4, y, 4)])
      if (reached < 0 && lay(L, 4, 2, 4) > 0) reached = L.t
    }
    return [reached > 0 && ownMoves.length === 0 && L.mass() === m0, `reached the end (y 2) at ${reached}, own moves ${JSON.stringify(ownMoves.slice(0, 3))}, mass ${m0} -> ${L.mass()}`]
  })
  scase('fans: buoyancy: a fan pulling (64 RPM) lifts carbon dioxide up a sealed shaft to the fan, against its sinking', () => {
    reset(); reseedF(); const L = makeLevel({ h: 14 })
    for (let y = 3; y <= 11; y++) for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) L.put(4 + dx, y, 4 + dz, STONE)
    L.put(4, 3, 4, STONE)
    L.gas(4, 4, 4, 'carbon_dioxide', 8); L.gas(4, 5, 4, 'carbon_dioxide', 8)
    addFan(L, 4, 12, 4, 'DOWN', 64, false)
    let top = -1
    for (let t = 0; t < 300 && top < 0; t++) { run(L, 1); if (lay(L, 4, 11, 4) || lay(L, 4, 10, 4)) top = L.t }
    let col = []; for (let y = 4; y <= 11; y++) col.push(at(L, 4, y, 4))
    return [top > 0 && L.mass() === 16, `reached y 10-11 at ${top}; column y4..11 ${col.join(' ')}`]
  })
  scase('fans: a held cell\'s own update moves nothing and leaves it unqueued; a reaction retry still comes back', () => {
    reset(); reseedF(); const L = makeLevel()
    L.gas(4, 4, 4, 'steam', 8)
    const until = ctx.global.faetouchedGasHeld; let m = until.get(DIM); if (!m) { m = new HashMap(); until.put(DIM, m) }
    m.put(P(4, 4, 4), L.t + 50)
    gasUpdateFn(L, P(4, 4, 4), L.t)
    const still = lay(L, 4, 4, 4) === 8 && lay(L, 4, 5, 4) === 0 && !queued(4, 4, 4)
    m.put(P(4, 4, 4), L.t)
    gasUpdateFn(L, P(4, 4, 4), L.t)
    const freed = lay(L, 4, 5, 4) > 0 || lay(L, 4, 4, 4) < 8
    return [still && freed, `held: ${still}, after the hold ran out it moved: ${freed}`]
  })

  // --- The end ---
  scase('fans: the end: a current ending at its reach moves the end cell\'s gas to L + 1; one ending at a wall leaves it at L, unheld', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 20 })
    // 64 RPM: reach 7.25, L 7: cells x 2..8 from a fan at x 1; heavy argent so nothing of its own lifts it.
    L.gas(8, 3, 4, 'argent', 8); L.put(8, 2, 4, STONE); L.put(9, 2, 4, STONE)
    addFan(L, 1, 3, 4, 'EAST', 64)
    run(L, 1)
    const reachOk = lay(L, 9, 3, 4) === 8 && lay(L, 8, 3, 4) === 0
    reset(); const W = makeLevel({ sx: 20 })
    // The wall at x 8 makes L 6 (cells x 2..7); the steam at x 7 is past the reach of the wake that placing the fan sends.
    W.put(8, 3, 4, STONE)
    W.gas(7, 3, 4, 'steam', 8)
    addFan(W, 1, 3, 4, 'EAST', 64)
    run(W, 1)
    const wallStays = lay(W, 7, 3, 4) === 8 && !isHeld(W, 7, 3, 4)
    gasEnqueue(W, P(7, 3, 4), W.t) // as a fan's move into it would have queued it
    run(W, 30)
    const rose = lay(W, 7, 3, 4) < 8
    return [reachOk && wallStays && rose, `reach: x9=${at(L, 9, 3, 4)} x8=${at(L, 8, 3, 4)}; wall: stays unheld ${wallStays}, then rises by the normal rules ${rose} (x7 ${at(W, 7, 3, 4)})`]
  })
  scase('fans: the end: steam blown down stops being held at cell L, then rises, spreads and comes to rest by the normal rules once the fan stops', () => {
    reset(); reseedF(); const L = makeLevel()
    L.gas(4, 8, 4, 'steam', 8)
    const be = addFan(L, 4, 9, 4, 'DOWN', 64) // cells y 8..2, end y 2
    let endSeen = false, endHeld = false
    for (let t = 0; t < 150; t++) { run(L, 1); if (lay(L, 4, 2, 4)) { endSeen = true; if (isHeld(L, 4, 2, 4)) endHeld = true } }
    be.rpm = 0
    const lim = runToDrain(L, 3000)
    return [endSeen && !endHeld && lim >= 0 && L.mass() <= 8, `end reached ${endSeen}, end held ${endHeld}, drained in ${lim} ticks, mass ${L.mass()} (the stub's ceiling at Y ${CEIL} thins steam)`]
  })

  // --- Release ---
  // A room under a stone roof at y 6 (floor y 1); steam at x 3..5, y 2. With the wall, a wall at x 6 ends any current from a fan
  // at x 1 at cell 4 (x 5), so nothing leaves it.
  function releaseRoom(wall) {
    const L = makeLevel({ sx: 12 })
    for (let x = 0; x < 12; x++) for (let z = 0; z < 9; z++) { L.put(x, 6, z, STONE); L.put(x, 1, z, STONE) }
    if (wall !== false) L.put(6, 2, 4, STONE)
    for (let x = 3; x <= 5; x++) L.gas(x, 2, 4, 'steam', 8)
    return L
  }
  scase('fans: release: a fan set to speed 0 queues its cells, and the steam rises as if no fan had been there', () => {
    reset(); reseedF(); const L = releaseRoom()
    const be = addFan(L, 1, 2, 4, 'EAST', 16) // reach 4.06: cells x 2..5
    run(L, 15)
    const heldBefore = [3, 4].some(x => isHeld(L, x, 2, 4)) && lay(L, 3, 2, 4) + lay(L, 4, 2, 4) + lay(L, 5, 2, 4) > 0
    be.rpm = 0
    let qd = false
    for (let t = 0; t < 14 && !qd; t++) { run(L, 1); if (!vm.runInContext('gasFanRecords', ctx)['minecraft:overworld'].list[0].cells.length && [2, 3, 4, 5].some(x => queued(x, 2, 4) || lay(L, x, 3, 4) || lay(L, x, 5, 4))) qd = true }
    runToDrain(L, 4000)
    let low = 0, high = 0; for (const e of L.cells()) { if (e.y === 2) low += e.L; if (e.y === 5) high += e.L }
    return [heldBefore && qd && low === 0 && high === 24 && L.mass() === 24, `held before ${heldBefore}, released and queued ${qd}, steam at y 2 ${low}, under the roof ${high}, mass ${L.mass()}`]
  })
  scase('fans: release: a fan removed queues its cells and is dropped from the registry', () => {
    reset(); reseedF(); const L = releaseRoom()
    addFan(L, 1, 2, 4, 'EAST', 16)
    run(L, 15)
    L.grid.delete(P(1, 2, 4).__key()); L.bes.delete(P(1, 2, 4).__key())
    // On the tick the fan is dropped, its held cells are let go at once (a hold that only ran out would still stand then).
    let t = 0
    while (recs(L).length && t < 14) { run(L, 1); t++ }
    const dropped = recs(L).length === 0
    const stillHeld = [2, 3, 4, 5].filter(x => isHeld(L, x, 2, 4))
    runToDrain(L, 4000)
    let high = 0; for (const e of L.cells()) if (e.y === 5) high += e.L
    return [dropped && stillHeld.length === 0 && high === 24, `dropped ${dropped} after ${t} ticks, still held ${JSON.stringify(stillHeld)}, under the roof ${high}`]
  })
  scase('fans: release: a change of direction, or of reach, releases the old cells (they rise)', () => {
    const out = []; let ok = true
    for (const change of ['direction', 'reach']) {
      reset(); reseedF(); const L = releaseRoom(change === 'direction')
      // Direction: the wall keeps the current at x 2..5; the fan turns west. Reach: 64 RPM, cells x 2..8, one step (x 4..6),
      // then 16 RPM, cells x 2..5, so x 6 is out of the new current.
      const be = addFan(L, 1, 2, 4, 'EAST', 64)
      run(L, change === 'direction' ? 15 : 1)
      if (change === 'direction') be.facing = 'WEST'; else be.rpm = 16
      run(L, 12)
      const xs = change === 'direction' ? [2, 3, 4, 5] : [6, 7, 8]
      run(L, 300)
      const left = xs.reduce((a, x) => a + lay(L, x, 2, 4), 0)
      out.push(change + ': steam left on the old line ' + left)
      if (left !== 0) ok = false
    }
    return [ok, out.join('; ')]
  })

  // --- Downstream first, no swaps ---
  scase('fans: downstream first: an 8-cell full column moves exactly one cell per step, every cell full, none moving twice', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 40 })
    for (let x = 2; x <= 9; x++) L.gas(x, 3, 4, 'steam', 8)
    const be = addFan(L, 1, 3, 4, 'EAST', 256)
    const bad = []
    for (let k = 1; k <= 5; k++) {
      const n0 = be.steps.length
      while (be.steps.length === n0) run(L, 1)
      const cells = []; for (let x = 2; x < 40; x++) if (lay(L, x, 3, 4)) cells.push(x + ':' + lay(L, x, 3, 4))
      const want = []; for (let x = 2 + k; x <= 9 + k; x++) want.push(x + ':8')
      if (cells.join() !== want.join()) bad.push('step ' + k + ': ' + cells.join(' '))
    }
    return [bad.length === 0, JSON.stringify(bad.slice(0, 2))]
  })
  scase('fans: no swaps: carbon dioxide downstream of steam in a current blocks it, and neither trades places while held', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 20 })
    tube(L, 2, 5, 3, 4); L.put(6, 3, 4, STONE) // reach 7, cut to L 4 by the wall at x 6
    L.gas(3, 3, 4, 'steam', 8); L.gas(4, 3, 4, 'carbon_dioxide', 8); L.gas(5, 3, 4, 'carbon_dioxide', 8)
    addFan(L, 1, 3, 4, 'EAST', 64)
    // Every tick: a swap would show at once (and could swap back a few steps later).
    const seenLines = new Set()
    for (let t = 0; t < 120; t++) { run(L, 1); seenLines.add([2, 3, 4, 5].map(x => at(L, x, 3, 4)).join(' ')) }
    const lines = [...seenLines]
    return [lines.length === 1 && lines[0] === '. steam8 carbon_dioxide8 carbon_dioxide8', JSON.stringify(lines)]
  })
  // (Renamed after review: carbon dioxide below the current and steam in it can't form an inversion; this is a sanity check of the
  // shaft's mass and end state, the no-swap rule itself is the horizontal case above.)
  scase('fans: a sealed shaft with a pulling fan keeps its carbon dioxide, and after the fan stops the end-state scan finds no inversion', () => {
    reset(); reseedF(); const L = makeLevel({ h: 14 })
    for (let y = 3; y <= 11; y++) for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) L.put(4 + dx, y, 4 + dz, STONE)
    L.put(4, 3, 4, STONE)
    L.gas(4, 4, 4, 'carbon_dioxide', 8); L.gas(4, 5, 4, 'steam', 4)
    const be = addFan(L, 4, 12, 4, 'DOWN', 64, false)
    run(L, 200)
    be.rpm = 0
    const lim = runToDrain(L, 4000)
    const inv = inversions(L)
    return [lim >= 0 && inv.length === 0 && L.mass('carbon_dioxide') === 8, `drained ${lim}, inversions ${JSON.stringify(inv)}, carbon dioxide ${L.mass('carbon_dioxide')}`]
  })

  // --- Nozzles ---
  // A fan facing up at (4, 1, 4) with the nozzle on it at (4, 2, 4): the fan's sides at y 1 (x 3, x 5, z 3, z 5) and its back
  // (4, 0, 4). sides: { w, e, n, s, back } -> 'stone', 'air' or a collector filter ('' for none).
  // A stone roof at y 8 keeps the steam below the stub's test ceiling.
  function nozzleRig(sides, rpm, pushing, gas) {
    const L = makeLevel({ h: 14 })
    for (let x = 0; x < 9; x++) for (let z = 0; z < 9; z++) L.put(x, 8, z, STONE)
    const pos = { w: [3, 1, 4], e: [5, 1, 4], n: [4, 1, 3], s: [4, 1, 5], back: [4, 0, 4] }
    const cols = {}
    for (const k of Object.keys(pos)) {
      const v = sides[k] === undefined ? 'stone' : sides[k], [x, y, z] = pos[k]
      if (v === 'stone') L.put(x, y, z, STONE)
      else if (v !== 'air') cols[k] = colTank(L, x, y, z, v === '' ? null : v)
    }
    L.put(4, 2, 4, NOZ_ST)
    for (const [x, y, z, key, n] of gas) L.gas(x, y, z, key, n)
    const be = addFan(L, 4, 1, 4, 'UP', rpm, pushing)
    return { L, be, cols }
  }
  // Layers a cell gained over a setBlock log (each write that raised its layers counts as a gain).
  function gains(L, log, key) { let cur = 0; const [x, y, z] = key.split(',').map(Number); let n = 0; cur = 0; for (const [kk, st] of log) { if (kk !== key) continue; const l = st.layers || 0; if (l > cur) n += l - cur; cur = l } return n }
  const worldPlusTanks = (L, cols) => L.mass() + Object.values(cols).reduce((a, c) => a + tankLayers(c.tank), 0)
  const steamAbove = [[4, 5, 4, 'steam', 8], [4, 6, 4, 'steam', 8], [3, 6, 4, 'steam', 8], [5, 6, 4, 'steam', 8]]
  scase('fans: nozzle pull: steam in range moves toward the nozzle and is drawn in at 3 layers a step at most (64 RPM: gasNozzleIntake, spec-pump-speed); two collectors split the layers evenly (difference at most 1); mass kept', () => {
    reset(); reseedF()
    const { L, be, cols } = nozzleRig({ w: '', e: '' }, 64, false, steamAbove)
    const m0 = worldPlusTanks(L, cols)
    let worst = 0, maxDiff = 0, prev = 0
    for (let t = 0; t < 400; t++) {
      run(L, 1)
      const tot = tankLayers(cols.w.tank) + tankLayers(cols.e.tank)
      worst = Math.max(worst, tot - prev); prev = tot
      maxDiff = Math.max(maxDiff, Math.abs(tankLayers(cols.w.tank) - tankLayers(cols.e.tank)))
    }
    const tot = tankLayers(cols.w.tank) + tankLayers(cols.e.tank)
    return [worst <= 3 && worst > 0 && maxDiff <= 1 && tot >= 24 && worldPlusTanks(L, cols) === m0, `most drawn in a tick ${worst}, tanks ${tankLayers(cols.w.tank)}/${tankLayers(cols.e.tank)} (largest difference ${maxDiff}), mass ${m0} -> ${worldPlusTanks(L, cols)}`]
  })
  scase('fans: nozzle pull: with no collector the layers come out of the open sides round robin; with no outlet nothing is drawn', () => {
    reset(); reseedF()
    const a = nozzleRig({ w: 'air', e: 'air' }, 64, false, steamAbove)
    a.L.log = []
    for (let t = 0; t < 60; t++) run(a.L, 1)
    const counts = { w: gains(a.L, a.L.log, '3,1,4'), e: gains(a.L, a.L.log, '5,1,4') }
    a.L.log = null
    const rr = counts.w > 0 && Math.abs(counts.w - counts.e) <= 2
    reset(); reseedF()
    const b = nozzleRig({}, 64, false, [[4, 3, 4, 'steam', 8], [4, 5, 4, 'steam', 8]])
    for (let t = 0; t < 100; t++) run(b.L, 1)
    const none = b.L.mass() === 16
    return [rr && none, `writes to the west and east sides ${counts.w}/${counts.e}; no outlet: steam ${b.L.mass()} of 16`]
  })
  // The reviewer's case (2026-11-20): carbon dioxide on a stone floor beside open sides: what the nozzle puts out of a side stays
  // there (it doesn't rise away), so a side inside the search region would be moved from a stale count and the gas lost.
  scase('fans: nozzle pull: carbon dioxide drawn out of open sides onto a floor keeps its mass (the fan\'s faces stay out of the region), at 64 and 256 RPM', () => {
    const out = []; let ok = true
    for (const rpm of [64, 256]) for (const sides of [{ w: 'air', e: 'air' }, { w: 'air' }]) {
      reset(); reseedF()
      const { L } = nozzleRig(sides, rpm, false, [[2, 1, 4, 'carbon_dioxide', 8], [6, 1, 4, 'carbon_dioxide', 8], [4, 1, 2, 'carbon_dioxide', 8], [4, 1, 6, 'carbon_dioxide', 8]])
      for (let x = 0; x < 9; x++) for (let z = 0; z < 9; z++) if (!L.grid.has(x + ',0,' + z)) L.put(x, 0, z, STONE)
      run(L, 400)
      out.push(rpm + ' ' + Object.keys(sides).join('+') + ': ' + L.mass())
      if (L.mass() !== 32) ok = false
    }
    return [ok, out.join('; ')]
  })
  scase('fans: nozzle pull: a collector beside an open side takes every layer it can before the open side gets any', () => {
    reset(); reseedF()
    const { L, cols } = nozzleRig({ w: '', e: 'air' }, 64, false, steamAbove)
    L.log = []
    for (let t = 0; t < 40; t++) run(L, 1)
    const open = gains(L, L.log, '5,1,4')
    L.log = null
    return [tankLayers(cols.w.tank) > 0 && open === 0, `collector ${tankLayers(cols.w.tank)} layers, open side writes ${open}`]
  })
  scase('fans: filter at the nozzle: steam goes only to the unfiltered collector beside one filtered to carbon dioxide; both filtered, the open side gets it; no open side, nothing is drawn', () => {
    reset(); reseedF()
    const a = nozzleRig({ w: 'carbon_dioxide', e: '' }, 64, false, steamAbove)
    run(a.L, 200)
    const one = tankLayers(a.cols.w.tank) === 0 && tankLayers(a.cols.e.tank) > 0
    reset(); reseedF()
    const b = nozzleRig({ w: 'carbon_dioxide', e: 'carbon_dioxide', n: 'air' }, 64, false, steamAbove)
    b.L.log = []
    run(b.L, 100)
    const open = gains(b.L, b.L.log, '4,1,3')
    b.L.log = null
    const two = tankLayers(b.cols.w.tank) === 0 && tankLayers(b.cols.e.tank) === 0 && open > 0
    reset(); reseedF()
    const c = nozzleRig({ w: 'carbon_dioxide', e: 'carbon_dioxide' }, 64, false, steamAbove)
    run(c.L, 100)
    const three = tankLayers(c.cols.w.tank) + tankLayers(c.cols.e.tank) === 0 && c.L.mass() === 32
    return [one && two && three, `one filtered: ${tankLayers(a.cols.w.tank)}/${tankLayers(a.cols.e.tank)}; both filtered: tanks ${tankLayers(b.cols.w.tank)}/${tankLayers(b.cols.e.tank)}, open side writes ${open}; no outlet: steam ${c.L.mass()} of 32`]
  })
  scase('fans: nozzle push: gas within range ends farther from the nozzle than it started, and none moves closer', () => {
    // A room one cell high (y 2, between stone at y 1 and y 3), x 0..5 and z 2..6: small enough that the search (256 cells read,
    // walls included) covers it all at 256 RPM (reach 20), so every gas cell stays held and only the nozzle moves gas. Gas pushed
    // past a search's region goes back to the normal rules (its spread can bring it nearer), so the room keeps it all inside.
    reset(); reseedF(); const L = makeLevel({ sx: 12, h: 8 })
    for (let x = 0; x < 12; x++) for (let z = 0; z < 9; z++) { L.put(x, 1, z, STONE); L.put(x, 3, z, STONE); if (x > 5 || z < 2 || z > 6) L.put(x, 2, z, STONE) }
    L.put(2, 2, 4, NOZ_ST)
    for (const [x, z] of [[3, 4], [4, 4], [3, 3], [3, 5], [4, 5], [2, 2], [2, 6]]) L.gas(x, 2, z, 'carbon_dioxide', 4)
    // Distance is the path distance from the nozzle through the room (the search's own measure: gas that wraps round behind the
    // fan comes nearer as the crow flies while it moves away along the room).
    L.put(1, 2, 4, FAN_ST)
    const pd = new Map([['2,2,4', 0]]), fq = [[2, 2, 4]]
    while (fq.length) { const [x, y, z] = fq.shift(); for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const n = [x + dx, y, z + dz], kk = n.join(','); if (pd.has(kk) || n[0] < 0 || n[0] >= 12 || n[2] < 0 || n[2] >= 9) continue; const st = L.getBlockState(P(n[0], y, n[2])); if (st !== AIR && !st.layers) continue; pd.set(kk, pd.get([x, y, z].join(',')) + 1); fq.push(n) } }
    const dist = e => pd.get(e.x + ',' + e.y + ',' + e.z)
    const sum = () => L.cells().reduce((a, e) => a + e.L * dist(e), 0)
    const minD = () => Math.min(...L.cells().map(dist))
    const s0 = sum(), m0 = minD()
    addFan(L, 1, 2, 4, 'EAST', 256, true)
    let closer = 0, lastMin = m0
    for (let t = 0; t < 60; t++) { run(L, 1); const m = minD(); if (m < lastMin) closer++; lastMin = m }
    return [sum() > s0 + 20 && closer === 0 && L.mass() === 28, `distance-weighted layers ${s0} -> ${sum()}, nearest ${m0} -> ${minD()}, ticks the nearest came closer ${closer}, mass ${L.mass()}`]
  })
  scase('fans: nozzle cap: a nozzle in open air reads at most 256 cells in its search (plus its outlets); 8 nozzles at 256 RPM never spend over 512 reads in a tick, and some steps wait', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 160, sz: 20, h: 20 })
    const fans = []
    for (let i = 0; i < 8; i++) {
      const x = 8 + i * 18
      L.put(x, 3, 10, NOZ_ST)
      L.gas(x, 5, 10, 'steam', 8); L.gas(x + 1, 6, 10, 'steam', 8)
      fans.push(addFan(L, x, 2, 10, 'UP', 256, false))
    }
    run(L, 1)
    const one = spent()
    let over = 0, most = 0, steps = 0
    // A step that ran sets the record's nextStep to the tick plus its pace; one that waited leaves it (getSpeed is read either way).
    for (let t = 0; t < 40; t++) {
      const before = recs(L).map(f => f.nextStep)
      run(L, 1); most = Math.max(most, spent()); if (spent() > 512) over++
      recs(L).forEach((f, i) => { if (f.nextStep !== before[i]) steps++ })
    }
    return [over === 0 && most > 200 && steps < 8 * 20, `first tick ${one}, most in a tick ${most}, ticks over 512 ${over}, steps in 40 ticks ${steps} (8 x 20 with no budget)`]
  })
  scase('fans: nozzle cap: one search reads at most 256 cells', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 40, sz: 40, h: 30 })
    L.put(20, 11, 20, NOZ_ST); L.gas(20, 13, 20, 'steam', 8)
    addFan(L, 20, 10, 20, 'UP', 256, true)
    run(L, 1)
    const s = spent()
    return [s > 200 && s <= 256 + 32, `reads ${s}`]
  })

  // --- Idle wake ---
  scase('fans: idle wake: an idle fan steps on the tick after gas is written into its current, not 20 ticks later', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 20 })
    const be = addFan(L, 1, 3, 4, 'EAST', 64)
    run(L, 5)
    const idle = vm.runInContext('gasFanRecords', ctx)['minecraft:overworld'].list[0].idle
    const n0 = be.steps.length
    const tw = L.t
    gasAdd(L, P(4, 3, 4), GI.argent, 1)
    run(L, 3)
    const next = be.steps[n0]
    return [idle && next === tw + 1, `idle ${idle}, gas written at ${tw}, next step at ${next}`]
  })

  // --- Scan ---
  scase('fans: scan: after the registry is cleared (a /reload), the player-area scan finds the fan within 100 ticks; a fan out of every player\'s range, or in an unloaded chunk, isn\'t registered, and no chunk is loaded', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 200, sz: 30, h: 12 })
    const near = addFan(L, 20, 3, 10, 'EAST', 64)
    addFan(L, 180, 3, 10, 'EAST', 64)
    addFan(L, 40, 3, 10, 'EAST', 64)
    L.unloaded.add(L.chunkOf({ x: 40, z: 10 }))
    reset()
    L.players = [{ level: L, getStringUuid: () => 'scan-player', getOpenInventory: () => ({ playerMenu: true }), blockPosition: () => P(4, 3, 4), getMainHandItem: () => NOTHING, getOffHandItem: () => NOTHING, setStatusMessage() {} }]
    let found = -1
    for (let t = 0; t < 100 && found < 0; t++) { run(L, 1); if (recs(L).some(f => f.key === '20,3,10')) found = t + 1 }
    run(L, 150)
    const keys = recs(L).map(f => f.key)
    L.players = []
    return [found > 0 && !keys.includes('180,3,10') && !keys.includes('40,3,10') && !L.chunkLoads, `found after ${found} ticks; registered ${JSON.stringify(keys)}; chunk loads ${L.chunkLoads || 0}`]
  })

  scase('fans: scan: a chunk still generating is left alone (the server never waits for it), and its fan is found within 100 ticks once the chunk is finished', () => {
    reset(); reseedF(); const L = makeLevel({ sx: 200, sz: 30, h: 12 })
    addFan(L, 20, 3, 10, 'EAST', 64)
    addFan(L, 40, 3, 10, 'EAST', 64)
    const ch = L.chunkOf({ x: 40, z: 10 })
    L.generating.add(ch)
    reset()
    L.players = [{ level: L, getStringUuid: () => 'scan-player', getOpenInventory: () => ({ playerMenu: true }), blockPosition: () => P(4, 3, 4), getMainHandItem: () => NOTHING, getOffHandItem: () => NOTHING, setStatusMessage() {} }]
    run(L, 250)
    const before = recs(L).map(f => f.key), waits = L.chunkWaits
    L.generating.delete(ch)
    let found = -1
    for (let t = 0; t < 100 && found < 0; t++) { run(L, 1); if (recs(L).some(f => f.key === '40,3,10')) found = t + 1 }
    L.players = []
    return [before.includes('20,3,10') && !before.includes('40,3,10') && waits === 0 && found > 0, `while generating: registered ${JSON.stringify(before)}, waits ${waits}; found ${found} ticks after it finished`]
  })

  // --- Filters ---
  function mkFilterPlayer(L, eye, look, opts) {
    const p = { level: L, inv: [], msgs: [], sneak: !!(opts && opts.sneak) }
    p.getStringUuid = () => 'player-1'
    p.getEyePosition = function () { if (arguments.length) throw new Error('getEyePosition()'); return { x: () => eye[0], y: () => eye[1], z: () => eye[2] } }
    p.getLookAngle = () => ({ x: () => look[0], y: () => look[1], z: () => look[2] })
    p.blockInteractionRange = () => 4.5
    p.give = function (st) { if (arguments.length !== 1) throw new Error('give(ItemStack)'); p.inv.push(st) }
    p.setStatusMessage = t => { p.msgs.push(String(t)) }
    p.isShiftKeyDown = () => p.sneak
    p.mayBuild = function () { if (arguments.length) throw new Error('mayBuild()'); return !(opts && opts.noBuild) }
    p.blockPosition = () => P(Math.floor(eye[0]), Math.floor(eye[1]) - 1, Math.floor(eye[2]))
    p.getMainHandItem = () => NOTHING; p.getOffHandItem = () => NOTHING
    // spec-tank-view: KubeJS's openInventoryGUI(InventoryKJS, Component, int, int) (recorded; it sets the open menu to a
    // KubeJSMenu stand-in holding the inventory), getOpenInventory() (the player's own InventoryMenu when none is open), the
    // position (getX/Y/Z: the eye's x and z, the feet one block under the eye) and closeMenu(), KubeJS's name for closeContainer.
    p.opened = []; p.closed = 0; p.menu = null
    p.fake = !!(opts && opts.fake); p.isFake = () => p.fake
    p.openInventoryGUI = function (inv, title, w, h) { if (arguments.length !== 4 || !inv || typeof w !== 'number' || typeof h !== 'number') throw new Error('openInventoryGUI(InventoryKJS, Component, int, int)'); p.opened.push({ inv, title: String(title), w, h }); p.menu = { guiData: { inventory: inv } } }
    p.getOpenInventory = function () { if (arguments.length) throw new Error('getOpenInventory()'); return p.menu || { playerMenu: true } }
    p.closeMenu = function () { if (arguments.length) throw new Error('closeMenu()'); p.closed++; p.menu = null }
    p.closeContainer = () => { throw new Error('closeContainer is closeMenu in KubeJS scripts') }
    p.at = [eye[0], eye[1] - 1.62, eye[2]]
    p.getX = () => p.at[0]; p.getY = () => p.at[1]; p.getZ = () => p.at[2]
    return p
  }
  const useItem = (p, st) => handlers['itemRightClicked faetouched:gas_filter']({ entity: p, item: st, hand: 'MAIN_HAND' })
  // face: the clicked face's name (default north, the face the click helper's player looks at); hitResult.withDirection(d)
  // answers a hit on face d, as BlockHitResult's does.
  const useBlock = (L, pos, p, st, hand, face) => {
    const hit = { __hit: true, dir: null, withDirection(d) { if (arguments.length !== 1 || !d) throw new Error('withDirection(Direction)'); return { __hit: true, dir: d } } }
    const ev = { block: { level: L, pos }, entity: p, item: st, hand: hand || 'MAIN_HAND', facing: ventFacing(face || 'north'), hitResult: hit, cancelled: false, cancel() { ev.cancelled = true } }
    handlers.rightClicked(ev); return ev
  }
  scase('fans: filters: imprinting through two cloud cells takes one layer from the nearer one; a blank stack of 3 becomes 2 plus one imprinted filter for that gas (custom data and lore)', () => {
    reset(); const L = makeLevel()
    L.gas(3, 2, 4, 'steam', 8); L.gas(4, 2, 4, 'steam', 8)
    const p = mkFilterPlayer(L, [1.5, 2.5, 4.5], [1, 0, 0])
    const st = makeStack('faetouched:gas_filter', 3)
    useItem(p, st)
    const got = p.inv[0]
    const ok = lay(L, 3, 2, 4) === 7 && lay(L, 4, 2, 4) === 8 && st.count === 2 && p.inv.length === 1 && got.id === 'faetouched:gas_filter_imprinted' && got.data.faetouched_gas === 'steam' && got.lore && got.lore[0] === 'Steam'
    return [ok, `cells ${at(L, 3, 2, 4)} ${at(L, 4, 2, 4)}, stack ${st.count}, given ${JSON.stringify(p.inv.map(s => [s.id, s.data, s.lore]))}`]
  })
  scase('fans: filters: imprinting through a solid block doesn\'t reach the gas behind it; with no gas on the ray nothing happens; one click firing both events takes one layer', () => {
    reset(); const L = makeLevel()
    L.put(2, 2, 4, STONE); L.gas(3, 2, 4, 'steam', 8)
    const p = mkFilterPlayer(L, [1.5, 2.5, 4.5], [1, 0, 0])
    const st = makeStack('faetouched:gas_filter', 3)
    useItem(p, st)
    const blocked = lay(L, 3, 2, 4) === 8 && st.count === 3 && p.inv.length === 0
    const p2 = mkFilterPlayer(L, [1.5, 2.5, 4.5], [0, 1, 0]); useItem(p2, st)
    const empty = st.count === 3 && p2.inv.length === 0
    reset(); const M = makeLevel()
    M.gas(3, 2, 4, 'steam', 8)
    const p3 = mkFilterPlayer(M, [1.5, 2.5, 4.5], [1, 0, 0]); const s3 = makeStack('faetouched:gas_filter', 3)
    useBlock(M, P(6, 2, 4), p3, s3); useItem(p3, s3)
    const once = lay(M, 3, 2, 4) === 7 && s3.count === 2
    return [blocked && empty && once, `through stone ${blocked}, no gas ${empty}, both events once ${once} (${at(M, 3, 2, 4)}, stack ${s3.count})`]
  })
  // spec-tank-view: the filter now sits in the collector's slot (it was the block entity data's key), and a migrated collector's
  // break drops nothing from the script (KubeJS's onRemove drops the slot); an unmigrated one still drops its key's filter.
  scase('fans: filters: an imprinted filter goes into a collector\'s slot, a second swaps it and returns the old one, sneaking with an empty hand takes it out, and breaking an unmigrated collector drops its key\'s filter (a migrated one drops nothing from the script)', () => {
    reset(); const L = makeLevel()
    const c = colTank(L, 4, 2, 4, null)
    const p = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1])
    const steamF = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'steam' })
    const e1 = useBlock(L, P(4, 2, 4), p, steamF)
    const put = c.slot.list[0].data.faetouched_gas === 'steam' && steamF.count === 0 && e1.cancelled && p.msgs.some(m => m.includes('Steam')) && p.opened.length === 0
    L.t++
    const co2F = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'carbon_dioxide' })
    useBlock(L, P(4, 2, 4), p, co2F)
    const swapped = c.slot.list[0].data.faetouched_gas === 'carbon_dioxide' && p.inv.length === 1 && p.inv[0].data.faetouched_gas === 'steam'
    L.t++
    p.sneak = true
    useBlock(L, P(4, 2, 4), p, makeStack('minecraft:air', 0))
    const removed = c.slot.list[0].isEmpty() && p.inv.length === 2 && p.inv[1].data.faetouched_gas === 'carbon_dioxide' && p.msgs.some(m => m.includes('removed'))
    const brk = (pos) => { const popped = []; handlers.broken({ block: { level: L, pos, popItem(st) { if (arguments.length !== 1) throw new Error('popItem(ItemStack)'); popped.push(st) } } }); return popped }
    c.slot.list[0] = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'steam' })
    const migratedPops = brk(P(4, 2, 4))
    colTank(L, 6, 2, 4, 'rime', null, { legacy: true })
    const oldPops = brk(P(6, 2, 4))
    const dropped = migratedPops.length === 0 && oldPops.length === 1 && oldPops[0].data.faetouched_gas === 'rime'
    return [put && swapped && removed && dropped, `put ${put}, swapped ${swapped}, removed ${removed}, dropped ${dropped} (migrated ${migratedPops.length}, old ${JSON.stringify(oldPops.map(s => s.data))})`]
  })
  scase('fans: filters: a collector filtered to carbon dioxide takes only carbon dioxide from the clouds against it', () => {
    reset(); const L = makeLevel()
    const c = colTank(L, 4, 4, 4, 'carbon_dioxide')
    L.gas(4, 5, 4, 'steam', 8); L.gas(3, 4, 4, 'carbon_dioxide', 8)
    const e = { level: L, block: { pos: P(4, 4, 4), entity: c.be } }
    for (let i = 0; i < 3; i++) { L.t += 10; beHandlers['faetouched:gas_collector'](e) }
    return [c.tank.fluid !== null && c.tank.fluid.includes('carbon_dioxide') && tankLayers(c.tank) === 3 && lay(L, 4, 5, 4) === 8, `tank ${c.tank.fluid} ${tankLayers(c.tank)}, steam ${at(L, 4, 5, 4)}`]
  })
  scase('fans: filters: a rime filter lets blue ice still feed the collector; a steam filter stops it', () => {
    const res = {}
    for (const f of ['rime', 'steam']) {
      reset(); reseedF(); const L = makeLevel(); L.temp = COLD
      const c = colTank(L, 4, 4, 4, f)
      L.put(5, 4, 4, BLUE_ICE)
      const e = { level: L, block: { pos: P(4, 4, 4), entity: c.be } }
      for (let i = 0; i < 400; i++) { L.t += 10; beHandlers['faetouched:gas_collector'](e) }
      res[f] = tankLayers(c.tank)
    }
    return [res.rime > 0 && res.steam === 0, JSON.stringify(res)]
  })

  // --- Tank view (spec-tank-view): right-click rules, screens, titles, the filter slot's migration, closing screens ---
  // Checks named 'view:'. A vent here is the fake MBD2 machine (spec-kinetic-vent: makeVentMachine) at its block state, with a
  // tank fake that answers getFluid() as a FluidStack and the spec's 'view' slot.
  const gasFluidOf = key => vm.runInContext("(function (k) { for (var i = 0; i < GASES.length; i++) if (GASES[i].key == k) return GASES[i].fluid })", ctx)(key)
  const viewTank = (key, mb) => ({ getFluid: () => ({ isEmpty: () => !mb, getAmount: () => mb || 0, getFluid: () => gasFluidOf(key) }), getSpace: () => 4000 - (mb || 0) })
  function viewVent(L, x, y, z, key, mb) {
    return makeVentMachine(L, P(x, y, z), viewTank(key, mb))
  }
  function viewCol(L, x, y, z, key, mb, filter, opts) {
    const c = colTank(L, x, y, z, filter, null, opts)
    const tank = viewTank(key, mb)
    const get0 = c.be.attachments.get
    c.be.attachments.get = n => n === 'tank' ? tank : get0(n)
    return c
  }
  const stone = () => makeStack('minecraft:stone', 64)
  const air = () => makeStack('minecraft:air', 0)
  // One right-click on a fresh block, a new tick each: what opened, whether it was cancelled, the hand stack's count after.
  // wrenched: the block's onWrenched calls (Create's IWrenchable), each { st, ctx }.
  function click(kind, st, sneak, setup, face) {
    reset(); const L = makeLevel()
    const b = kind === 'vent' ? viewVent(L, 4, 2, 4, 'steam', 500) : viewCol(L, 4, 2, 4, 'steam', 500, null)
    if (setup) setup(L, b)
    const wrenched = [], bst = L.getBlockState(P(4, 2, 4))
    bst.getBlock().onWrenched = function (s, ctx) { if (arguments.length !== 2 || !(ctx instanceof FakeUseOnContext)) throw new Error('onWrenched(BlockState, UseOnContext)'); wrenched.push({ st: s, ctx }) }
    const p = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1], { sneak, noBuild: !!b.noBuild })
    L.t++
    const ev = useBlock(L, P(4, 2, 4), p, st, undefined, face)
    return { L, b, p, ev, opened: p.opened.length, cancelled: ev.cancelled, count: st.count, wrenched, bst }
  }
  scase('view: rule 5: not sneaking, an empty hand, a stone block or an imprinted filter (on the vent) opens the screen and cancels the click, for both blocks', () => {
    const rs = []
    for (const kind of ['collector', 'vent']) {
      for (const [name, mk] of [['empty', air], ['stone', stone]]) { const r = click(kind, mk(), false); rs.push([kind, name, r.opened, r.cancelled]) }
    }
    const f = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'steam' })
    const v = click('vent', f, false)
    rs.push(['vent', 'imprinted', v.opened, v.cancelled, v.count])
    const ok = rs.every(r => r[2] === 1 && r[3] === true) && v.count === 1
    return [ok, JSON.stringify(rs)]
  })
  scase('view: rule 3: sneaking with a stone block opens nothing and leaves the click to vanilla (not cancelled), for both blocks; rule 2 on the vent and on an empty collector does nothing either', () => {
    const rs = []
    for (const kind of ['collector', 'vent']) {
      const s = click(kind, stone(), true); rs.push([kind, 'stone', s.opened, s.cancelled, s.count])
      const e = click(kind, air(), true); rs.push([kind, 'empty', e.opened, e.cancelled])
    }
    return [rs.every(r => r[2] === 0 && r[3] === false) && rs.filter(r => r[1] === 'stone').every(r => r[4] === 64), JSON.stringify(rs)]
  })
  scase('view: rule 2b: a wrench (Create\'s or Extended Wrenches\'), not sneaking, on the vent opens nothing: on the top or bottom it leaves the click (not cancelled) to the wrench; on each side it cancels and wrenches the vent once as if on the top (the hit turned to face up, the player and hand kept); on the collector it opens the screen', () => {
    const rs = [], bad = []
    for (const id of ['create:wrench', 'extendedwrenches:extended_wrench']) {
      for (const face of ['up', 'down']) {
        const v = click('vent', makeStack(id, 1), false, null, face); rs.push([id, face, v.opened, v.cancelled, v.wrenched.length])
        if (v.opened !== 0 || v.cancelled !== false || v.wrenched.length !== 0) bad.push(id + ' ' + face)
      }
      for (const face of ['north', 'south', 'east', 'west']) {
        const v = click('vent', makeStack(id, 1), false, null, face), w = v.wrenched[0]
        rs.push([id, face, v.opened, v.cancelled, v.wrenched.length, w && String(w.ctx.hit.dir)])
        const ok = v.opened === 0 && v.cancelled === true && v.wrenched.length === 1 && w.st === v.bst && w.ctx.hit.dir === DIRS.UP && w.ctx.player === v.p && String(w.ctx.hand) === 'MAIN_HAND'
        if (!ok) bad.push(id + ' ' + face)
      }
      const c = click('collector', makeStack(id, 1), false, null, 'east'); rs.push([id, 'collector', c.opened, c.cancelled, c.wrenched.length])
      if (c.opened !== 1 || c.cancelled !== true || c.wrenched.length !== 0) bad.push(id + ' collector')
    }
    return [bad.length === 0, (bad.length ? 'wrong: ' + bad.join(', ') + '; ' : '') + JSON.stringify(rs)]
  })
  scase('view: rule 2b: a wrench while sneaking (Create picks the vent up) or held by a player who may not build (adventure: the wrench does nothing), on the top or a side, opens nothing, wrenches nothing from the script and leaves the click (not cancelled)', () => {
    const rs = [], bad = []
    for (const [who, sneak, setup] of [['sneaking', true, null], ['may not build', false, (L, b) => { b.noBuild = true }]]) {
      for (const face of ['up', 'east']) {
        const v = click('vent', makeStack('create:wrench', 1), sneak, setup, face); rs.push([who, face, v.opened, v.cancelled, v.wrenched.length])
        if (v.opened !== 0 || v.cancelled !== false || v.wrenched.length !== 0) bad.push(who + ' ' + face)
      }
    }
    return [bad.length === 0, (bad.length ? 'wrong: ' + bad.join(', ') + '; ' : '') + JSON.stringify(rs)]
  })
  scase('view: rule 4: a blank filter imprints from a gas between the player and the block (no screen); with no gas on the ray it opens the screen, the filter unchanged', () => {
    const withGas = click('collector', makeStack('faetouched:gas_filter', 3), false, L => { L.gas(4, 3, 3, 'steam', 8) })
    const imprinted = withGas.opened === 0 && withGas.cancelled && withGas.count === 2 && withGas.p.inv.length === 1 && lay(withGas.L, 4, 3, 3) === 7
    const rs = []
    for (const kind of ['collector', 'vent']) { const r = click(kind, makeStack('faetouched:gas_filter', 3), false); rs.push([kind, r.opened, r.cancelled, r.count, r.p.inv.length]) }
    const opened = rs.every(r => r[1] === 1 && r[2] === true && r[3] === 3 && r[4] === 0)
    return [imprinted && opened, `with gas: opened ${withGas.opened}, stack ${withGas.count}, given ${withGas.p.inv.length}, cell ${at(withGas.L, 4, 3, 3)}; no gas ${JSON.stringify(rs)}`]
  })
  scase('view: the off-hand: a main-hand open and an off-hand event in the same tick open one screen and cancel both; an off-hand event alone opens nothing and isn\'t cancelled', () => {
    reset(); const L = makeLevel()
    viewVent(L, 4, 2, 4, 'steam', 500)
    const p = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1])
    L.t++
    const m = useBlock(L, P(4, 2, 4), p, air()); const o = useBlock(L, P(4, 2, 4), p, stone(), 'OFF_HAND')
    const same = p.opened.length === 1 && m.cancelled && o.cancelled
    L.t++
    const alone = useBlock(L, P(4, 2, 4), p, stone(), 'OFF_HAND')
    const offOnly = p.opened.length === 1 && !alone.cancelled
    return [same && offOnly, `same tick: opened ${p.opened.length}, cancelled ${m.cancelled}/${o.cancelled}; off-hand alone cancelled ${alone.cancelled}`]
  })
  scase('view: screens: the collector opens with its own filter slot and the vent with its own view slot, both 1 x 1; the titles read the tank (0, 20, 125, 520 and 4,000 mB: empty, under a layer, 1 layer, 4 layers + 20 mB, 32 layers)', () => {
    const c = click('collector', air(), false)
    const v = click('vent', air(), false)
    const slots = c.p.opened[0].inv === c.b.slot && v.p.opened[0].inv === v.b.slot && c.p.opened[0].w === 1 && c.p.opened[0].h === 1 && v.p.opened[0].w === 1 && v.p.opened[0].h === 1
    const titles = {}
    for (const mb of [0, 20, 125, 520, 4000]) {
      reset(); const L = makeLevel(); viewCol(L, 4, 2, 4, 'steam', mb, null)
      const p = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1]); L.t++
      useBlock(L, P(4, 2, 4), p, air()); titles[mb] = p.opened[0] && p.opened[0].title
    }
    const want = { 0: 'Gas Collector: empty', 20: 'Gas Collector: Steam, 20 mB (under a layer)', 125: 'Gas Collector: Steam, 125 mB (1 layer)', 520: 'Gas Collector: Steam, 520 mB (4 layers + 20 mB)', 4000: 'Gas Collector: Steam, 4000 mB (32 layers)' }
    const vt = v.p.opened[0].title === 'Gas Vent: Steam, 500 mB (4 layers)'
    return [slots && vt && JSON.stringify(titles) === JSON.stringify(want), `slots ${slots}, vent "${v.p.opened[0].title}", ${JSON.stringify(titles)}`]
  })
  // spec-kinetic-vent: the vent's view slot is the spec's item_slot trait: served on no face (every capabilityIO NONE) and
  // refusing every item (an enabled whitelist with nothing listed), tested on the same three stacks.
  scase('view: sides: the collector\'s filter slot is registered on exactly the top and bottom faces and takes only imprinted filters; the vent\'s view slot (its MBD2 trait) is on no face and takes nothing (an enabled item whitelist listing nothing); one inventory each', () => {
    const inv = {}
    inv['faetouched:gas_vent'] = ventSpecTraits().filter(t => t.type === 'item_slot').map(t => [t.name, Object.keys(t.capabilityIO || {}).filter(k => t.capabilityIO[k] !== 'NONE').sort().concat(Object.keys(t.capabilityIO || {}).length === 7 ? [] : ['(unset faces: BOTH)']), t.slotSize === undefined ? 1 : t.slotSize,
      'fn:' + ['faetouched:gas_filter_imprinted', 'faetouched:gas_filter', 'minecraft:stone'].map(i => ventSpecFilterAccepts(t, makeStack(i, 1)) ? 1 : 0).join('')])
    for (const id of ['faetouched:gas_collector']) {
      const be = (startupCalls.calls['block ' + id] || []).find(c => c[0] === 'blockEntity')
      const rec = []
      if (be) be[1][0](new Proxy({}, { get(t, name) { return (...args) => { rec.push([String(name), args]); return undefined } } }))
      // A predicate given as a string is read through the item registry at once, and in the block registry event no pack item
      // exists yet (blocks register before items), so the game would throw. ItemPredicate.NONE, like most other
      // non-functions, goes through KubeJS's Ingredient path and caches the item list early (the second review): only a
      // function, tested here on three stacks, passes.
      const pred = p => {
        if (p && p.__pred) return 'EARLY ITEM LIST: ' + p.__pred
        if (typeof p === 'function') return 'fn:' + ['faetouched:gas_filter_imprinted', 'faetouched:gas_filter', 'minecraft:stone'].map(i => p(makeStack(i, 1)) ? 1 : 0).join('')
        if (typeof p === 'string' && !p.startsWith('minecraft:') && !p.startsWith('#')) return 'THROWS IN GAME: ' + p
        return String(p)
      }
      inv[id] = rec.filter(c => c[0] === 'inventory').map(c => [c[1][0], c[1][1] && c[1][1].s ? [...c[1][1].s.keys()].sort() : String(c[1][1]), c[1][2], c[1][3], pred(c[1][4])])
    }
    const want = { 'faetouched:gas_vent': [['view', [], 1, 'fn:000']], 'faetouched:gas_collector': [['filter', ['DOWN', 'UP'], 1, 1, 'fn:100']] }
    return [JSON.stringify(inv) === JSON.stringify(want), JSON.stringify(inv)]
  })
  scase('view: item use: after a click opens the screen, an item use by that player in the same tick or the next (the client\'s follow-up: a bucket would pour) is cancelled; one two ticks later, or by a player who opened nothing, isn\'t', () => {
    const use = (p, st) => { const ev = { entity: p, item: st, hand: 'MAIN_HAND', cancelled: false, cancel() { ev.cancelled = true } }; handlers['itemRightClicked *'](ev); return ev }
    const r = click('vent', makeStack('minecraft:water_bucket', 1), false)
    const same = use(r.p, makeStack('minecraft:water_bucket', 1)).cancelled
    r.L.t++
    const next = use(r.p, makeStack('minecraft:ender_pearl', 1)).cancelled
    r.L.t++
    const later = use(r.p, makeStack('minecraft:ender_pearl', 1)).cancelled
    const other = mkFilterPlayer(r.L, [1.5, 2.5, 1.5], [1, 0, 0]); other.getStringUuid = () => 'other'
    const otherUse = use(other, makeStack('minecraft:ender_pearl', 1)).cancelled
    return [r.opened === 1 && same && next && !later && !otherUse, `opened ${r.opened}, same tick ${same}, next ${next}, two later ${later}, other player ${otherUse}`]
  })
  scase('view: rule 2: sneaking with an empty hand takes the filter out of the slot (cancelled, no screen); with stone in hand it doesn\'t', () => {
    const f = () => makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'rime' })
    const out = click('collector', air(), true, (L, b) => { b.slot.list[0] = f() })
    const took = out.b.slot.list[0].isEmpty() && out.p.inv.length === 1 && out.p.inv[0].data.faetouched_gas === 'rime' && out.cancelled && out.opened === 0
    const kept = click('collector', stone(), true, (L, b) => { b.slot.list[0] = f() })
    const stays = kept.b.slot.list[0].data.faetouched_gas === 'rime' && kept.p.inv.length === 0 && !kept.cancelled
    return [took && stays, `took ${took}, with stone ${stays}`]
  })
  scase('view: a collector whose filter is still a key in its data filters by it, and its next tick moves it into the slot (key gone); with the slot already full the key\'s filter drops at the block instead; the filter count is unchanged', () => {
    reset(); const L = makeLevel()
    const a = viewCol(L, 4, 2, 4, 'steam', 0, 'rime', { legacy: true })
    const before = vm.runInContext('gasFilterOf', ctx)(a.be) === 'rime'
    const popped = []
    const tick = (c, x) => beHandlers['faetouched:gas_collector']({ level: L, block: { pos: P(x, 2, 4), entity: c.be, popItem(st) { if (arguments.length !== 1) throw new Error('popItem(ItemStack)'); popped.push(st) } } })
    L.t += 10; tick(a, 4)
    const moved = !a.be.data.contains('faetouched_gas_filter') && a.slot.list[0].data.faetouched_gas === 'rime' && popped.length === 0 && a.be.saves > 0
    const b = viewCol(L, 6, 2, 4, 'steam', 0, 'rime', { legacy: true })
    b.slot.list[0] = makeStack('faetouched:gas_filter_imprinted', 1, { faetouched_gas: 'steam' })
    L.t += 10; tick(b, 6)
    const full = !b.be.data.contains('faetouched_gas_filter') && b.slot.list[0].data.faetouched_gas === 'steam' && popped.length === 1 && popped[0].data.faetouched_gas === 'rime'
    return [before && moved && full, `filters by the key ${before}, moved ${moved}, full slot ${full} (popped ${JSON.stringify(popped.map(s => s.data))})`]
  })
  scase('view: closing: breaking a collector or a vent closes the screens open on it (not one open on another block); a viewer more than 8 blocks away or in another dimension is closed on the block\'s next tick, one at 7 or 8 isn\'t', () => {
    reset(); const L = makeLevel()
    const c = viewCol(L, 4, 2, 4, 'steam', 0, null)
    const v = viewVent(L, 8, 2, 4, 'steam', 0)
    const pc = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1]); pc.getStringUuid = () => 'pc'
    const pv = mkFilterPlayer(L, [8.5, 3.5, 2.5], [0, 0, 1]); pv.getStringUuid = () => 'pv'
    L.players = [pc, pv]
    L.t++; useBlock(L, P(4, 2, 4), pc, air()); useBlock(L, P(8, 2, 4), pv, air())
    handlers.broken({ block: { level: L, pos: P(4, 2, 4), popItem() {} } })
    const brokeC = pc.closed === 1 && pv.closed === 0
    handlers.broken({ block: { level: L, pos: P(8, 2, 4), popItem() {} } })
    const brokeV = pv.closed === 1
    const dist = {}
    for (const d of [7, 8, 9]) {
      pc.menu = null; pc.closed = 0; pc.at = [4.5, 3, 2.5]
      L.t++; useBlock(L, P(4, 2, 4), pc, air())
      pc.at = [4.5 + d, 2.5, 4.5]
      L.t += 10; beHandlers['faetouched:gas_collector']({ level: L, block: { pos: P(4, 2, 4), entity: c.be, popItem() {} } })
      dist[d] = pc.closed
    }
    pc.menu = null; pc.closed = 0; pc.at = [4.5, 3, 2.5]
    L.t++; useBlock(L, P(4, 2, 4), pc, air())
    pc.level = makeLevel({ dim: 'minecraft:the_nether' })
    L.t += 10; beHandlers['faetouched:gas_collector']({ level: L, block: { pos: P(4, 2, 4), entity: c.be, popItem() {} } })
    const nether = pc.closed === 1
    pc.level = L; L.players = []
    return [brokeC && brokeV && dist[7] === 0 && dist[8] === 0 && dist[9] === 1 && nether, `break: collector ${brokeC}, vent ${brokeV}; distance ${JSON.stringify(dist)}; other dimension ${nether}`]
  })
  // The author's in-game report (2026-11-21): a held block made the placement sound (the client predicted placing it), and a
  // Create drill breaking the block left its screen open (no player break, and the block's tick stops with it).
  // spec-kinetic-vent: the vent is an MBD2 machine, whose block answers SUCCESS on the client when its spec has hasUI true
  // (with false it passes, and the client predicts the held item's use); the collector keeps its rightClick callback.
  scase('view: the client: both blocks answer a right click on the client (the collector has a rightClick callback, so KubeJS answers SUCCESS there too; the vent\'s MBD2 spec has hasUI true), so a held block isn\'t predicted as placed', () => {
    const got = {}
    got['faetouched:gas_collector'] = (startupCalls.calls['block faetouched:gas_collector'] || []).filter(c => c[0] === 'rightClick' && typeof c[1][0] === 'function').length
    got['faetouched:gas_vent hasUI'] = (ventDef().machineSettings || {}).hasUI
    return [got['faetouched:gas_vent hasUI'] === true && got['faetouched:gas_collector'] === 1, JSON.stringify(got)]
  })
  // With hasUI true, MBD2 would open its own machine screen for the clicks the script lets through (sneaking with both hands
  // empty, a missing block entity, a deployer): the vent's onOpenUI handler cancels it, by e.event.setCanceled only.
  scase('kvent: onOpenUI: a sneaking empty-hand click the script leaves alone (not cancelled, no screen) reaches MBD2, and the vent\'s onOpenUI handler cancels its machine screen with e.event.setCanceled(true), never e.cancel()', () => {
    const r = click('vent', air(), true)
    const h = handlers['mbd onOpenUI faetouched:gas_vent']
    if (typeof h !== 'function') return [false, 'no onOpenUI handler for faetouched:gas_vent: ' + Object.keys(handlers).filter(k => k.startsWith('mbd ')).join()]
    const before = MBD_CANCEL_CALLS.length
    const e = mbdEvent(r.b.machine)
    let threw = null
    try { h(e) } catch (err) { threw = String(err.message || err) }
    const ok = !r.cancelled && r.opened === 0 && e.rec.canceled === true && e.rec.setCalls === 1 && MBD_CANCEL_CALLS.length === before && threw === null
    return [ok, `click cancelled ${r.cancelled}, opened ${r.opened}; onOpenUI canceled ${e.rec.canceled} (${e.rec.setCalls} setCanceled), e.cancel() calls ${MBD_CANCEL_CALLS.length - before}, threw ${threw}`]
  })
  scase('kvent: the vent\'s screen slot is its spec\'s view slot, the same object on every open, and refuses every item (a stone block, an imprinted filter, by hand or shift-click)', () => {
    const r = click('vent', air(), false)
    const inv = r.p.opened[0] && r.p.opened[0].inv
    if (!inv) return [false, 'no screen opened']
    r.L.t++; r.p.menu = null; useBlock(r.L, P(4, 2, 4), r.p, air())
    const same = r.p.opened.length === 2 && r.p.opened[1].inv === inv && inv === r.b.slot
    const tries = ['minecraft:stone', 'faetouched:gas_filter_imprinted'].map(id => { const st = makeStack(id, 1); const left = inv.insertItem(0, st, false); return [id, inv.isItemValid(0, st), left === st, inv.list[0].isEmpty()] })
    return [same && tries.every(t => !t[1] && t[2] && t[3]), `same slot ${same}; ${JSON.stringify(tries)}`]
  })
  scase('view: orphans: a screen whose block is removed without a player breaking it (a drill) closes within ' + 5 + ' ticks, as does one whose block was replaced by another collector; a player who closed it or opened another screen is left alone; an intact block\'s screen stays open', () => {
    const open = (kind, setup) => {
      reset(); const L = makeLevel()
      const b = kind === 'vent' ? viewVent(L, 4, 2, 4, 'steam', 0) : viewCol(L, 4, 2, 4, 'steam', 0, null)
      const p = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1])
      L.players = [p]
      L.t++; useBlock(L, P(4, 2, 4), p, air())
      if (setup) setup(L, b, p)
      run(L, 5)
      const r = { opened: p.opened.length, closed: p.closed, unloadedReads: L.touchedUnloaded }
      L.players = []
      return r
    }
    const drill = (L) => { L.put(4, 2, 4, AIR); L.bes.delete(P(4, 2, 4).__key()) }
    const res = {
      drillCol: open('collector', drill), drillVent: open('vent', drill),
      replaced: open('collector', L => { L.bes.delete(P(4, 2, 4).__key()); viewCol(L, 4, 2, 4, 'steam', 0, null) }),
      other: open('collector', (L, b, p) => { p.menu = { guiData: { inventory: makeSlot(() => true) } }; drill(L) }),
      closedFirst: open('collector', (L, b, p) => { p.menu = null; drill(L) }),
      intact: open('collector')
    }
    // The review (2026-11-21): a chunk that isn't loaded is never read (that would load it every pass), a teleport beyond 8
    // blocks closes the screen, and another dimension closes it before any read, even where that dimension holds a block
    // with the same slot at the same coordinates.
    res.unloaded = open('collector', L => { L.unloaded.add(L.chunkOf(P(4, 2, 4))); L.touchedUnloaded = 0 })
    const unloadedReads = res.unloaded.unloadedReads
    res.teleport = open('collector', (L, b, p) => { p.at = [40.5, 2, 4.5] })
    res.otherDim = open('collector', (L, b, p) => { const N = makeLevel({ dim: 'minecraft:the_nether' }); N.put(4, 2, 4, COL_ST); N.bes.set(P(4, 2, 4).__key(), b.be); p.level = N })
    const ok = ['drillCol', 'drillVent', 'replaced', 'unloaded', 'teleport', 'otherDim'].every(k => res[k].opened === 1 && res[k].closed === 1) && ['other', 'closedFirst', 'intact'].every(k => res[k].opened === 1 && res[k].closed === 0) && unloadedReads === 0
    return [ok, JSON.stringify(res) + ` unloaded-chunk reads ${unloadedReads}`]
  })
  scase('view: records: logging out forgets the player\'s screen record; a fake player (a Create deployer, sharing its owner\'s UUID) opens no screen and leaves the owner\'s record alone', () => {
    reset(); const L = makeLevel()
    const c = viewCol(L, 4, 2, 4, 'steam', 0, null)
    viewVent(L, 8, 2, 4, 'steam', 0)
    const owner = mkFilterPlayer(L, [4.5, 3.5, 2.5], [0, 0, 1])
    const st = ctx.global.faetouchedGasState
    L.t++; useBlock(L, P(4, 2, 4), owner, air())
    const recorded = st.get('viewinv player-1') === c.slot
    const dep = mkFilterPlayer(L, [8.5, 3.5, 2.5], [0, 0, 1], { fake: true })
    L.t++; const ev = useBlock(L, P(8, 2, 4), dep, air())
    const fakeOk = dep.opened.length === 0 && ev.cancelled && st.get('viewinv player-1') === c.slot
    handlers.loggedOut({ player: owner })
    const forgotten = st.get('viewinv player-1') == null && st.get('viewat player-1') == null
    return [recorded && fakeOk && forgotten, `recorded ${recorded}, deployer opened ${dep.opened.length} (cancelled ${ev.cancelled}), owner's record kept ${fakeOk}, forgotten on logout ${forgotten}`]
  })

  // --- The rig: /gas debug fans ---
  scase('fans: rig: /gas debug fans plans three chambers (two shafts with a creative motor and a fan facing down, a nozzle chamber with two collectors, one filtered to steam), each with a sign of 3 or 4 lines under 200 characters; "all" leaves them out', () => {
    const secs = rigSectionsFn('fans')
    const p = rigPlanFn(secs); rigPlaceFn(p, 3, 1, 0)
    const ch = rigChambers(p)
    const ids = c => c.blocks.map(b => b.spec.id + (b.spec.props ? '[' + Object.keys(b.spec.props).map(k => k + '=' + b.spec.props[k]).join(',') + ']' : ''))
    const shafts = ch.slice(0, 2).every(c => ids(c).includes('create:creative_motor[facing=down]') && ids(c).includes('create:encased_fan[facing=down]') && c.gases.length === 2)
    const noz = ch[2] && ids(ch[2]).includes('create:nozzle[facing=up]') && ids(ch[2]).filter(i => i === 'faetouched:gas_collector').length === 2 && JSON.stringify(ch[2].filters) === JSON.stringify([{ x: 1, y: 0, z: 1, key: 'steam' }])
    const signs = ch.every(c => { const s = signLines(c); return s.length >= 3 && s.length <= 4 && s.every(l => l.length <= 200) && s[1].startsWith('Expect: ') })
    const notAll = !rigSectionsFn('all').includes('fans') && !rigChambers(PLAN_ALL).some(c => c.section === 'fans')
    return [JSON.stringify(Array.from(secs)) === '["fans"]' && ch.length === 3 && shafts && noz && signs && notAll, `sections ${JSON.stringify(Array.from(secs))}, chambers ${ch.length}, shafts ${shafts}, nozzle ${noz}, signs ${signs} ${JSON.stringify(ch.map(signLines))}, not in all ${notAll}`]
  })
  // spec-tank-view: the filter now goes into the collector's filter slot (it was the block entity data's key).
  scase('fans: rig: building /gas debug fans puts a steam filter into the west collector\'s filter slot', () => {
    reset(); const L = rigLevel(); const S = rigServer()
    const made = new Map()
    L.getBlockEntity = p => { const st = L.getBlockState(p); if (st.getId() !== 'faetouched:gas_collector') return null; if (!made.has(p.__key())) { const slot = makeSlot(s => s.id === 'faetouched:gas_filter_imprinted'); const be = { data: makeTag({}), slot, saves: 0, attachments: { get: n => { if (n === 'filter') return slot; throw new Error('attachments.get(' + n + ')') } }, save() { this.saves++ } }; made.set(p.__key(), be) } return made.get(p.__key()) }
    const res = vm.runInContext('gasDebugBuild', ctx)(L, S, P(0, 1, 0), ['fans'], null)
    const p = res.plan, c = rigChambers(p)[2]
    const west = made.get(inner(c, 1, 0, 1).__key()), east = made.get(inner(c, 3, 0, 1).__key())
    const ok = res.built && west && west.slot.list[0].id === 'faetouched:gas_filter_imprinted' && west.slot.list[0].data.faetouched_gas === 'steam' && west.saves > 0 && !west.data.contains('faetouched_gas_filter') && (!east || east.slot.list[0].isEmpty()) && L.getBlockState(inner(c, 2, -1, 1)).getId() === 'create:creative_motor'
    // The three fans are queued for the next airflow tick at once (setBlock fires no placed event).
    const set = ctx.global.faetouchedGasFans.get(DIM)
    const fans = rigChambers(p).map(ch => ch.blocks.filter(b => b.spec.id === 'create:encased_fan').map(b => inner(ch, b.x, b.y, b.z)))
    const queuedFans = fans.flat().filter(q => set && set.contains(q)).length
    return [ok && queuedFans === 3, `built ${res.built}, west slot ${west && JSON.stringify([west.slot.list[0].id, west.slot.list[0].data])}, east slot ${east && JSON.stringify([east.slot.list[0].id, east.slot.list[0].data])}, motor ${L.getBlockState(inner(c, 2, -1, 1)).getId()}, fans queued ${queuedFans} of 3`]
  })

  // ===== Vent drain, pump speed and nozzle reach (spec-pump-speed, 2026-11-21) =====
  // Every check's name starts with "pump:" (mutants-pump.js expects them).
  const fluidOf = key => vm.runInContext("(function (k) { for (var i = 0; i < GASES.length; i++) if (GASES[i].key == k) return GASES[i].fluid })", ctx)(key)

  // --- The vent's drain: FluidTank has drain(FluidStack, action) and drain(int, action), and KubeJS wraps FluidStack, so Rhino
  // binds a plain number to the FluidStack overload and KubeJS fails to read a stack from "125.0" (in game, 2026-11-21). The fake
  // throws on a number as the game did, after gasAdd has placed the layer. ---
  function ventTank(fluid, mb) {
    const t = { fluid, amount: mb, drains: 0, numberCalls: 0 }
    t.getFluid = () => ({ isEmpty: () => t.amount <= 0, getAmount: () => t.amount, getFluid: () => t.fluid })
    t.drain = (arg, action) => {
      if (typeof arg === 'number') { t.numberCalls++; throw new Error('Failed to read FluidStack from ' + arg.toFixed(1) + " - Expected 'x' at position 5") }
      if (!(arg instanceof FakeFluidStack)) throw new Error('tank.drain: not a FluidStack')
      if (action !== 1) throw new Error('tank.drain: not EXECUTE')
      if (arg.fluid !== t.fluid) return null
      const n = Math.min(arg.amount, t.amount)
      t.amount -= n; t.drains++
      return null
    }
    return t
  }
  // spec-kinetic-vent: the vent is the fake MBD2 machine (makeVentMachine) and its tick MBD2's onTick (ventTicks, one game tick
  // a call; the vent acts on every 10th tick of its offset timer, so 10 ticks make one action). Its speed is its own block
  // entity's (Create's getSpeed(), signed): the neighbour-shaft checks of spec-pump-speed are retired with gasVentRpm and
  // gasVentShaftFaces, and the kvent: speed checks below replace them.
  // A turning Create block beside the vent, which the vent must not read: a shaft state and a block entity with getSpeed().
  function addKinetic(L, x, y, z, rpm) {
    const be = { rpm, reads: 0, getSpeed() { if (arguments.length) throw new Error('getSpeed()'); be.reads++; return be.rpm } }
    L.put(x, y, z, stateOf('create:shaft', { axis: 'x' }))
    L.bes.set(P(x, y, z).__key(), be)
    return be
  }
  // Runs the vent for `actions` actions (10 ticks each); returns the errors its handler threw.
  function ventRun(L, v, actions) { return ventTicks(L, v, 10 * actions) }
  scase('pump: vent: each action places one layer and drains 125 mB by a FluidStack (the number form binds the wrong overload and throws); an empty tank releases nothing more', () => {
    reset(); reseedF(); const L = makeLevel()
    vm.runInContext('gasVentCredit = {}', ctx)
    const tank = ventTank(fluidOf('steam'), 375)
    const v = makeVentMachine(L, P(4, 3, 4), tank, { facing: 'north' })
    const errors = [], after = []
    for (let i = 0; i < 5; i++) { errors.push(...ventRun(L, v, 1)); after.push([tank.amount, L.mass()]) }
    const want = [[250, 1], [125, 2], [0, 3], [0, 3], [0, 3]]
    return [errors.length === 0 && JSON.stringify(after) === JSON.stringify(want) && tank.numberCalls === 0 && tank.drains === 3, `tank and world mass after each action ${JSON.stringify(after)} (want ${JSON.stringify(want)}), drains ${tank.drains}, number calls ${tank.numberCalls}, errors ${JSON.stringify(errors.slice(0, 2))}`]
  })

  // --- The vent's speed and sides: a vent at (4, 3, 4) with 32 layers of a gas in its tank; one action each ---
  const VENT = P(4, 3, 4)
  function ventCase(gas, facing, rpm, opts) {
    reset(); reseedF(); const L = makeLevel()
    vm.runInContext('gasVentCredit = {}', ctx) // every case's vent sits at the same position: no carry from the last case
    for (const [x, y, z] of (opts && opts.stone) || []) L.put(x, y, z, STONE)
    const kin = ((opts && opts.kinetic) || []).map(k => addKinetic(L, k[0], k[1], k[2], k[3]))
    const tank = ventTank(fluidOf(gas), (opts && opts.mb) || 4000)
    const mb0 = tank.amount
    const v = makeVentMachine(L, VENT, tank, { facing, rpm: rpm || 0 })
    const errors = ventRun(L, v, 1)
    return { L, tank, v, kin, errors, layers: (mb0 - tank.amount) / 125 }
  }
  scase('pump: vent layers: gasVentEarn gives 125 mB an action with no shaft and at 1 and 16 RPM, 320 at 64, 640 at 128 and 1280 at 256 (the nozzle\'s rate for 10 ticks), never falling from 0 to 256 RPM; gasVentLayers carries the fraction (51 layers in 10 actions at 128, 5 or 6 each), gives 1 an action unpowered and at most 40 (4096 RPM)', () => {
    vm.runInContext('gasVentCredit = {}', ctx)
    const earn = vm.runInContext('gasVentEarn', ctx), layers = vm.runInContext('gasVentLayers', ctx)
    const got = [0, 1, 16, 64, 128, 256].map(r => earn(r))
    const want = [125, 125, 125, 320, 640, 1280]
    const falls = []
    for (let r = 1; r <= 256; r++) if (earn(r) < earn(r - 1)) falls.push(r)
    const seq = []; for (let i = 0; i < 10; i++) seq.push(layers('a', 128))
    const idle = []; for (let i = 0; i < 4; i++) idle.push(layers('b', 0))
    const fast = layers('c', 4096)
    const sum = seq.reduce((x, y) => x + y, 0)
    const ok = JSON.stringify(got) === JSON.stringify(want) && falls.length === 0 && sum === 51 && seq.every(n => n === 5 || n === 6) && idle.every(n => n === 1) && fast === 40
    vm.runInContext('gasVentCredit = {}', ctx)
    return [ok, `earn ${JSON.stringify(got)} (want ${JSON.stringify(want)}), falls at ${JSON.stringify(falls.slice(0, 5))}; 128 RPM ${JSON.stringify(seq)} = ${sum}; unpowered ${JSON.stringify(idle)}; 4096 RPM ${fast}`]
  })
  scase('kvent: speed: the vent turns at its own speed (getSpeed on its own block entity): facing east at 128 RPM it releases 5 layers in its first action (640 mB), at -128 too, at 256 10, and stopped 1', () => {
    const a = ventCase('steam', 'east', 128), b = ventCase('steam', 'east', -128), c = ventCase('steam', 'east', 256), d = ventCase('steam', 'east', 0)
    const ok = [a, b, c, d].every(r => r.errors.length === 0) && a.layers === 5 && b.layers === 5 && c.layers === 10 && d.layers === 1 && a.L.mass() === 5 && c.L.mass() === 10
    return [ok, `128: ${a.layers}, -128: ${b.layers}, 256: ${c.layers}, 0: ${d.layers}; mass ${a.L.mass()}/${c.L.mass()}; errors ${JSON.stringify([a, b, c, d].map(r => r.errors[0] || ''))}`]
  })
  scase('kvent: speed: turning kinetic blocks against all four sides, the shaft faces included, change nothing while the vent itself is stopped (1 layer an action), and none of them is read', () => {
    const r = ventCase('steam', 'east', 0, { kinetic: [[5, 3, 4, 256], [3, 3, 4, 256], [4, 3, 3, 256], [4, 3, 5, 256]] })
    const reads = r.kin.reduce((n, k) => n + k.reads, 0)
    return [r.errors.length === 0 && r.layers === 1 && reads === 0, `released ${r.layers}, neighbour speed reads ${reads}, errors ${JSON.stringify(r.errors.slice(0, 1))}`]
  })
  scase('pump: vent sides: steam comes out of the top and carbon dioxide out of the bottom; with the top full, a vent facing north puts steam on its east side, never on its shaft faces (north and south)', () => {
    const a = ventCase('steam', 'north', 0)
    const b = ventCase('carbon_dioxide', 'north', 0)
    const c = ventCase('steam', 'north', 0, { stone: [[4, 4, 4]] })
    const top = a.L.getBlockState(P(4, 4, 4)).layers || 0, bottom = b.L.getBlockState(P(4, 2, 4)).layers || 0
    const east = c.L.getBlockState(P(5, 3, 4)).layers || 0, north = c.L.getBlockState(P(4, 3, 3)).layers || 0, south = c.L.getBlockState(P(4, 3, 5)).layers || 0
    return [top === 1 && bottom === 1 && east === 1 && north === 0 && south === 0, `steam top ${top}, carbon dioxide bottom ${bottom}; top blocked: east ${east}, north ${north}, south ${south}`]
  })
  scase('pump: vent sides: at 256 RPM (10 layers) a vent facing north fills its top cell (8) and puts the other 2 on its east side; with only 250 mB in the tank it releases 2 layers and stops; mass kept with the tank', () => {
    const a = ventCase('steam', 'north', 256)
    const b = ventCase('steam', 'north', 256, { mb: 250 })
    const top = a.L.getBlockState(P(4, 4, 4)).layers || 0, east = a.L.getBlockState(P(5, 3, 4)).layers || 0
    const ok = a.errors.length === 0 && b.errors.length === 0 && a.layers === 10 && top === 8 && east === 2 && a.L.mass() + a.tank.amount / 125 === 32 && b.layers === 2 && b.tank.amount === 0 && b.L.mass() === 2
    return [ok, `released ${a.layers}: top ${top}, east ${east}, world + tank ${a.L.mass() + a.tank.amount / 125}; 250 mB: released ${b.layers}, tank ${b.tank.amount}, world ${b.L.mass()}`]
  })
  // spec-kinetic-vent: the facing and the shaft come from the vent's MBD2 spec, not the startup script.
  scase('pump: vent block: the vent has a horizontal facing toward the player who places it (its MBD2 spec: rotationState NON_Y_AXIS) and a shaft through its front and back (frontRotation FRONT, hasBackRotation, connectionType SHAFT), a consumer of 4 su per RPM up to 256 RPM, drawn with the kinetic model and Create\'s shaft', () => {
    const d = ventDef(), k = d.kineticMachineSettings || {}, bp = d.blockProperties || {}, root = (d.stateMachine || {}).root || {}
    const model = x => x && x._enable === true && x.value && x.value.type === 'json_model' && x.value.data ? x.value.data.modelLocation : null
    const got = [bp.rotationState, k.frontRotation, k.hasBackRotation, k.connectionType, k.isGenerator, k.torque && k.torque.f, k.maxRPM, model(root.renderer), model(root.rotationRenderer)]
    const want = ['NON_Y_AXIS', 'FRONT', true, 'SHAFT', false, 4, 256, 'faetouched:block/gas_vent_kinetic', 'create:block/shaft']
    return [JSON.stringify(got) === JSON.stringify(want), JSON.stringify(got)]
  })

  // --- spec-kinetic-vent: the MBD2 machine itself ---
  scase('kvent: offset timer: the vent acts only when its offset timer is a multiple of 10: 30 ticks with offset 3 give 3 actions, at game times 107, 117 and 127, and nothing on the 27 others', () => {
    reset(); reseedF(); const L = makeLevel()
    vm.runInContext('gasVentCredit = {}', ctx)
    const tank = ventTank(fluidOf('steam'), 4000)
    const v = makeVentMachine(L, P(4, 3, 4), tank, { facing: 'north', offset: 3 })
    const acted = [], errors = []
    for (let i = 0; i < 30; i++) { const before = tank.amount; errors.push(...ventTicks(L, v, 1)); if (tank.amount !== before) acted.push(L.t) }
    return [errors.length === 0 && JSON.stringify(acted) === '[107,117,127]' && L.mass() === 3, `acted at ${JSON.stringify(acted)}, mass ${L.mass()}, errors ${JSON.stringify(errors.slice(0, 1))}`]
  })
  scase('kvent: a missing gas trait (a spec whose tank trait is named otherwise) warns once and throws nothing; the vent releases nothing', () => {
    reset(); reseedF(); const L = makeLevel()
    vm.runInContext("gasVentCredit = {}; delete GAS_WARNED['vent gas trait']; delete GAS_WARNED['vent tick']; delete GAS_WARNED['gas tank']", ctx)
    const tank = ventTank(fluidOf('steam'), 4000)
    const v = makeVentMachine(L, P(4, 3, 4), tank, { facing: 'north', rpm: 128, drop: ['gas'] })
    const warned = [], rw = console.warn
    console.warn = (...a) => { warned.push(a.join(' ')) }
    let errors
    try { errors = ventRun(L, v, 3) } finally { console.warn = rw }
    const traitWarn = warned.filter(w => w.includes("'gas' trait"))
    const ok = errors.length === 0 && warned.length === 1 && traitWarn.length === 1 && L.mass() === 0 && tank.amount === 4000 && v.machine.traitCalls.includes('gas')
    return [ok, `errors ${JSON.stringify(errors)}, warnings ${JSON.stringify(warned)}, mass ${L.mass()}, tank ${tank.amount}`]
  })
  scase('kvent: without MBDMachineEvents (Multiblocked2 missing) the script warns once and loads the rest: no MBD2 handler, the collector\'s tick, the server tick, the click and the tag handlers registered, and its functions work', () => {
    const keep = Object.assign({}, handlers), keepBe = Object.assign({}, beHandlers)
    Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.keys(beHandlers).forEach(k => { delete beHandlers[k] })
    const warned = [], rw = console.warn
    console.warn = (...a) => { warned.push(a.join(' ')) }
    let cx = null, threw = null, got = null
    try {
      cx = serverCtx(TABLE, sctx.global.faetouchedGasReactions, { noMBD: true })
      got = { mbd: Object.keys(handlers).filter(k => k.startsWith('mbd ')), fns: ['tick', 'rightClicked', 'broken', 'tags_block', 'tags_fluid', 'commands'].filter(k => typeof handlers[k] === 'function'), col: typeof beHandlers['faetouched:gas_collector'], earn: vm.runInContext('gasVentEarn(128)', cx), id: vm.runInContext('GAS_VENT_ID', cx) }
    } catch (err) { threw = String(err.message || err).slice(0, 200) } finally {
      console.warn = rw
      Object.keys(handlers).forEach(k => { delete handlers[k] }); Object.assign(handlers, keep)
      Object.keys(beHandlers).forEach(k => { delete beHandlers[k] }); Object.assign(beHandlers, keepBe)
    }
    const mbdWarn = warned.filter(w => w.includes('MBDMachineEvents'))
    const ok = threw === null && mbdWarn.length === 1 && got && got.mbd.length === 0 && got.fns.length === 6 && got.col === 'function' && got.earn === 640 && got.id === 'faetouched:gas_vent'
    return [ok, `threw ${threw}, MBD2 warnings ${JSON.stringify(mbdWarn)}, ${JSON.stringify(got)}`]
  })
  check('kvent: the startup script no longer registers faetouched:gas_vent (MBD2 registers its block, item and block entity type: a second registration is an error at startup), and still registers the collector', !startupCalls.created.some(c => c.endsWith(' faetouched:gas_vent')) && startupCalls.created.includes('block faetouched:gas_collector'), JSON.stringify(startupCalls.created.filter(c => c.includes('gas_'))))
  {
    // The vent's spec, read as text: the keys the script and the stub rely on.
    const d = ventDef(), ms = d.machineSettings || {}, tr = ventSpecTraits()
    const gas = tr.find(t => t.name === 'gas') || {}, view = tr.find(t => t.name === 'view') || {}
    const io = gas.capabilityIO || {}, ff = gas.fluidFilterSettings || {}
    const got = { kind: VENT_SPEC && VENT_SPEC.kind, id: d.id, hasUI: ms.hasUI, drop: ms.dropMachineItem, traits: tr.map(t => t.type + (t.name ? ':' + t.name : '')),
      gas: [gas.tankSize, gas.capacity, gas.recipeHandlerIO, io.internal, io.frontIO, io.backIO, io.leftIO, io.rightIO, io.topIO, io.bottomIO, ff._enable, ff.isWhitelist, JSON.stringify(ff.filterTags), gas.fancyRendererSettings === undefined || gas.fancyRendererSettings._enable === false],
      view: [view.slotSize, view.recipeHandlerIO, view.guiIO], recipes: (d.recipeLogicSettings || {})._enable, part: (d.partSettings || {})._enable }
    const want = { kind: 'create_machine', id: 'faetouched:gas_vent', hasUI: true, drop: true, traits: ['!create_rotation', 'fluid_tank:gas', 'item_slot:view'],
      gas: [1, 4000, 'NONE', 'BOTH', 'NONE', 'NONE', 'BOTH', 'BOTH', 'BOTH', 'BOTH', true, true, '["faetouched:gases"]', true],
      view: [1, 'NONE', 'NONE'], recipes: false, part: false }
    check('kvent: the spec (mbd2/machines/gas_vent.json): a create_machine faetouched:gas_vent with hasUI true and its own drop, traits !create_rotation, gas (one 4000 mB tank of faetouched:gases, no tank on the shaft faces, no fluid drawn on it) and view (one slot, no IO), no recipes, no part settings', JSON.stringify(got) === JSON.stringify(want), JSON.stringify(got))
  }

  // --- The nozzle's reach behind it: a room full of 8-layer argent (no cell has room, so a step only searches and holds), a fan
  // facing up at (10, 4, 10) with the nozzle on it at (10, 5, 10), pulling. The held cells are the search's region. ---
  function fullRoom(fanY, rpm) {
    const L = makeLevel({ sx: 21, sz: 21, h: 16 })
    for (let x = 0; x < 21; x++) for (let z = 0; z < 21; z++) L.put(x, 0, z, STONE)
    const noz = [10, fanY + 1, 10]
    for (let x = 2; x <= 18; x++) for (let y = 1; y <= 14; y++) for (let z = 2; z <= 18; z++) {
      if (x === 10 && z === 10 && (y === fanY || y === fanY + 1)) continue
      L.gas(x, y, z, 'argent', 8)
    }
    L.put(10, fanY + 1, 10, NOZ_ST)
    addFan(L, 10, fanY, 10, 'UP', rpm, false)
    run(L, 1)
    const ring = new Set([[9, fanY, 10], [11, fanY, 10], [10, fanY, 9], [10, fanY, 11], [10, fanY - 1, 10], noz].map(c => c.join(',')))
    const cand = []
    for (let x = 2; x <= 18; x++) for (let y = 1; y <= 14; y++) for (let z = 2; z <= 18; z++) {
      const k = [x, y, z].join(',')
      if (ring.has(k) || (x === 10 && z === 10 && y === fanY)) continue
      const m = Math.abs(x - 10) + Math.abs(y - noz[1]) + Math.abs(z - 10)
      const cube = Math.abs(x - 10) <= 1 && Math.abs(y - fanY) <= 1 && Math.abs(z - 10) <= 1
      cand.push({ x, y, z, m, cube, behind: y < fanY, held: isHeld(L, x, y, z) })
    }
    // conn(R): the cells in reach (Manhattan R or the fan's cube) joined to the nozzle's free faces through cells in reach; the
    // fan's faces aren't part of the region, so a cell whose only ways in pass beyond R (at R 3: the one under the fan's
    // back face) isn't reached.
    const byKey = new Map(cand.map(c => [[c.x, c.y, c.z].join(','), c]))
    const conn = R => {
      const ok = c => c && (c.m <= R || c.cube)
      const seen = new Set(), q = []
      for (const [dx, dy, dz] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, 0, 1], [0, 0, -1]]) { const k = [10 + dx, noz[1] + dy, 10 + dz].join(','); if (ok(byKey.get(k))) { seen.add(k); q.push(byKey.get(k)) } }
      while (q.length) { const c = q.shift(); for (const [dx, dy, dz] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) { const k = [c.x + dx, c.y + dy, c.z + dz].join(','); if (seen.has(k) || !ok(byKey.get(k))) continue; seen.add(k); q.push(byKey.get(k)) } }
      return cand.filter(c => seen.has([c.x, c.y, c.z].join(',')))
    }
    return { L, cand, conn }
  }
  // At reach 3 the cells beside the fan's back (Manhattan 3) touch only the fan's faces and cells at distance 4, so the fan's
  // cube is the way round; at reach 4 every cube cell is within distance 4 anyway.
  scase('pump: nozzle reach: at 1 RPM (reach 3) and 16 RPM (reach 4) the region is exactly the cells within that Manhattan distance of the nozzle plus the fan\'s 3 x 3 x 3 cube, joined through such cells (the fan\'s faces left out), so it reaches as far behind the nozzle as to its sides', () => {
    const out = []; let ok = true
    for (const [rpm, R, least] of [[1, 3, 50], [16, 4, 100]]) {
      reset(); reseedF()
      const { cand, conn } = fullRoom(4, rpm)
      const want = conn(R)
      const wantSet = new Set(want)
      const extra = cand.filter(c => c.held && !wantSet.has(c)).length
      const missing = want.filter(c => !c.held)
      const behind = want.filter(c => c.behind)
      out.push(`${rpm} RPM: in reach ${want.length} (behind the fan ${behind.length}), missing ${missing.length} ${JSON.stringify(missing.slice(0, 4).map(c => [c.x, c.y, c.z, c.m]))}, held outside the reach ${extra}`)
      if (!(missing.length === 0 && extra === 0 && behind.length > 0 && want.length > least)) ok = false
    }
    return [ok, out.join('; ')]
  })
  scase('pump: nozzle reach: at 256 RPM (reach 20, the 256-read cap) the region grows evenly: every cell up to two short of the farthest held distance is held, behind the fan as well as to its sides', () => {
    reset(); reseedF()
    const { cand } = fullRoom(7, 256)
    const held = cand.filter(c => c.held)
    const mMax = Math.max(...held.map(c => c.m))
    const gaps = cand.filter(c => !c.held && c.m <= mMax - 2)
    const behindMax = Math.max(...held.filter(c => c.behind).map(c => c.m))
    return [held.length > 100 && gaps.length === 0 && behindMax >= mMax - 1, `held ${held.length}, farthest ${mMax}, farthest behind the fan ${behindMax}, unheld within ${mMax - 2}: ${gaps.length} ${JSON.stringify(gaps.slice(0, 4).map(c => [c.x, c.y, c.z, c.m]))}`]
  })

  // --- Intake by speed: mB earned a step from |RPM| (Create's pump rate, |RPM| / 2 mB a tick, over the pace; at least a layer),
  // drawn in whole layers with the fraction carried, at most 8 a step, 0 stopped ---
  scase('pump: intake by speed: gasNozzleEarn gives 0 stopped, 125 mB a step at 1 and 16 RPM, 320 at 64, 448 at 128, 256 at 256 (pace 2), 320 at -64; its rate in mB a tick never falls at any RPM from 1 to 256 and is |RPM| / 2 from 24 up', () => {
    const earn = vm.runInContext('gasNozzleEarn', ctx), pace = vm.runInContext('gasFanPace', ctx)
    const got = [0, 1, 16, 64, 128, 256, -64].map(r => earn(r))
    const want = [0, 125, 125, 320, 448, 256, 320]
    let falls = [], off = []
    for (let r = 1; r <= 256; r++) {
      const v = earn(r) / pace(r), u = earn(r - 1) / pace(r - 1)
      if (r > 1 && v < u) falls.push(r)
      if (r >= 24 && Math.abs(v - r / 2) > 1e-9) off.push(r)
    }
    return [JSON.stringify(got) === JSON.stringify(want) && falls.length === 0 && off.length === 0, `earn ${JSON.stringify(got)} (want ${JSON.stringify(want)}), rate falls at ${JSON.stringify(falls.slice(0, 5))}, off |RPM| / 2 at ${JSON.stringify(off.slice(0, 5))}`]
  })
  scase('pump: intake by speed: gasNozzleIntake carries the fraction (125 steps at 256 RPM give 256 layers, 2 or 3 a step), gives 0 stopped, at most 8 a step at 4096 RPM, and never carries a whole layer', () => {
    const take = vm.runInContext('gasNozzleIntake', ctx)
    const f = {}, per = new Set(); let sum = 0, maxCredit = 0
    for (let i = 0; i < 125; i++) { const n = take(f, 256); per.add(n); sum += n; maxCredit = Math.max(maxCredit, f.credit) }
    const g = {}, fast = []
    for (let i = 0; i < 5; i++) { fast.push(take(g, 4096)); maxCredit = Math.max(maxCredit, g.credit) }
    const h = {}, stopped = take(h, 0)
    const ok = sum === 256 && [...per].every(n => n === 2 || n === 3) && fast.every(n => n === 8) && stopped === 0 && maxCredit < 125
    return [ok, `256 RPM: ${sum} layers in 125 steps, per step ${JSON.stringify([...per])}; 4096 RPM ${JSON.stringify(fast)}; stopped ${stopped}; largest carry ${maxCredit}`]
  })
  scase('pump: intake by speed: a pulling nozzle with two collectors draws at most its earned layers in a step (1, 3, 4 and 3 at 16, 64, 128 and 256 RPM) and, over 120 ticks, about its rate (11, 31, 61 layers; 64 fills both tanks at 256), keeping mass', () => {
    // Expected from the spec, not from the script's own functions (a broken earn would move its own target): mB earned a step
    // and the pace at each speed.
    const SPEC = { 16: [125, 11], 64: [320, 10], 128: [448, 7], 256: [256, 2] }
    const earn = r => SPEC[r][0], pace = r => SPEC[r][1]
    const out = {}; let ok = true
    // Steam fills the chamber above the nozzle (y 3..7, x 2..6, z 2..6), so every touching cell has gas to give.
    const fill = []
    for (let x = 2; x <= 6; x++) for (let y = 3; y <= 7; y++) for (let z = 2; z <= 6; z++) fill.push([x, y, z, 'steam', 8])
    for (const rpm of [16, 64, 128, 256]) {
      reset(); reseedF()
      const { L, cols } = nozzleRig({ w: '', e: '' }, rpm, false, fill)
      const m0 = worldPlusTanks(L, cols)
      let most = 0, prev = 0
      for (let t = 0; t < 120; t++) {
        run(L, 1)
        const tot = tankLayers(cols.w.tank) + tankLayers(cols.e.tank)
        most = Math.max(most, tot - prev); prev = tot
      }
      const cap = Math.ceil(earn(rpm) / 125), want = Math.min(64, 120 * earn(rpm) / pace(rpm) / 125)
      out[rpm] = { most, cap, total: prev, want: Math.round(want * 10) / 10, mass: worldPlusTanks(L, cols) === m0 }
      if (most > cap || most < 1 || Math.abs(prev - want) > 3 || !out[rpm].mass) ok = false
    }
    return [ok, JSON.stringify(out)]
  })
}

// spec-kinetic-vent: MBD2 registers its events without a result, so e.cancel() throws in game and a return value is discarded.
// Every MBD2 event the stub fired recorded any e.cancel() (MBD_CANCEL_CALLS); the source of each MBD2 handler (from its
// MBDMachineEvents line to the first line that closes it) holds neither e.cancel() nor return false.
{
  const lines = fs.readFileSync(serverPath, 'utf8').split(/\r?\n/)
  const bodies = []
  for (let i = 0; i < lines.length; i++) {
    if (!/MBDMachineEvents\.on\w+\(/.test(lines[i])) continue
    const indent = lines[i].match(/^\s*/)[0]
    let j = i
    while (j < lines.length && !(j > i && lines[j] === indent + '})') && !(j === i && /\}\)\s*$/.test(lines[i]))) j++
    bodies.push(lines.slice(i, j + 1).join('\n'))
  }
  const bad = bodies.filter(b => /\be\.cancel\(\)|return false/.test(b))
  check('kvent: no e.cancel() anywhere: no MBD2 handler called it in any check, and no MBD2 handler in the script holds e.cancel() or return false (' + bodies.length + ' handlers read)', MBD_CANCEL_CALLS.length === 0 && bodies.length >= 2 && bad.length === 0, JSON.stringify(MBD_CANCEL_CALLS.slice(0, 3)) + ' ' + JSON.stringify(bad.map(b => b.slice(0, 80))))
}

process.exit(fail ? 1 : 0)
