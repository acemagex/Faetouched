// Loads the live gas scripts in the stub world of ../tests/sim-test5.js, without its checks, for record.js.
// The stub's code is read from that file up to its first test, so there is one stub, not two that drift apart.
// Every call of load() gives a fresh stub and fresh script copies: no cache, queue or counter survives between traces.
const fs = require('fs')
const path = require('path')

const ROOT = path.resolve(__dirname, '..', '..', '..')
const STUB = path.join(__dirname, '..', 'tests', 'sim-test5.js')
const SERVER = path.join(ROOT, 'prototypes', 'gases', 'engine', 'server_scripts', 'faetouched_gases.js')
const STARTUP = path.join(ROOT, 'prototypes', 'gases', 'engine', 'startup_scripts', 'faetouched_gases.js')
const FIRST_TEST = '// ===== First-slice tests (steam), unchanged in substance ====='

const stubParts = fs.readFileSync(STUB, 'utf8').split(FIRST_TEST)
if (stubParts.length !== 2) throw new Error('harness: the line that starts the tests is not in ' + STUB + ' exactly once: ' + FIRST_TEST)

// What the recorder adds after the stub: the startup table's own ceilings go back (the stub's tests use Y 10), then a second
// copy of the server script loads with them, with every rule on (the stub parks R38 in its own copy only).
const SUFFIX = `
TABLE.forEach((t, i) => { t.ceiling = TABLE_CEILING[i] })
const LIVE = serverCtx(TABLE, __editRules(sctx.global.faetouchedGasReactions))
let __draws = 0
SeededMath.random = () => { __draws++; return rnd() }
return {
  ctx: LIVE, vm, handlers, startup: sctx.global, makeLevel, Pos, HashMap, SimpleEntry, skyInfo, stateOf, gasStates, AIR,
  setSeed(n) { seed = n; __draws = 0 }, draws: () => __draws,
  named: Object.assign({}, FLUID_BLOCKS, { 'minecraft:stone': STONE, 'minecraft:packed_ice': PACKED_ICE, 'minecraft:blue_ice': BLUE_ICE,
    'flowing water': WATER_FLOWING, 'wet stairs': WET_STAIRS, 'lava crop': AGRI_LAVA })
}`
const compiled = new Function('require', 'process', '__dirname', '__editRules', stubParts[0] + SUFFIX)

// opts.serverText: another text for the server script (a changed copy, for control.js); opts.editRules: changes the reaction table first.
function load(opts) {
  opts = opts || {}
  const fakeProcess = { argv: ['node', STUB, SERVER, STARTUP], env: {} }
  const read = opts.serverText == null ? fs : Object.assign({}, fs, { readFileSync: (p, enc) => (p === SERVER ? opts.serverText : fs.readFileSync(p, enc)) })
  return compiled(n => (n === 'fs' ? read : require(n)), fakeProcess, path.dirname(STUB), opts.editRules || (r => r))
}

module.exports = { load, ROOT, STUB, SERVER, STARTUP }
