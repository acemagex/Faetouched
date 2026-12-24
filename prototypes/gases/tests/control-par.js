// Control for sim-test5.js: each mutant breaks one thing in a copy of the server script (or the startup script, for
// table mutants); the test must fail on it, with the named checks failing. A mutation must match its script exactly
// once, or the control stops. Copied from builder-gases4/control.js; spec 5 drops the mixing mutants and adds one per
// new rule. Mutations are applied with split/join, never String.replace (a `$` in the replacement would splice text).
// builder-qg1 (quest-gas slice 1): two mutants follow renamed checks or changed code (no-size-cap,
// condition-rule-built), and one mutant per new rig rule is added at the end, before the table mutant.
// builder-qg2 (quest-gas slice 2): renamed checks followed (54 to 146 chambers, 21 density chambers to 78); the three stale
// R5 mutants fixed (r5-at-ignored's expectations, r5-no-room-check moved to gasApply) or dropped (r5-no-react-room is
// equivalent since the whole-cell flip); one mutant per new rule, the open-flame list, the scald and the new rig code.
// builder-qg3 (quest-gas slice 3): renamed checks followed (146 to 153 chambers); the open-flame mutants follow the list's
// new pieces (GAS_FLAME_FIRE, GAS_FLAME_LIT); one mutant per block-result rule (R8, R29 to R33, R39) and per piece of the
// K1 engine, filters and rig layout, before the table mutant; r39-after-r37 is built from the startup text.
// builder-qg4 (quest-gas slice 4): the 36 in rig-no-pair's expectation became 40; the slice 4 mutants are in mutants-qg4.js.
// builder-qg5 (quest-gas slice 5): the rig counts follow the gear section (157 to 164 chambers); the slice 5 mutants are in mutants-qg5.js.
// Usage: node control-par.js <server script> <startup script> [--wait <min>]   (SEED is passed through to the test)
//   ONLY=<prefix>[,...]  just the mutants whose names start with these (while iterating; up to 40 run at once, no queue)
//   WORKERS=<n>          the worker count (default: cores - 2)
//   CONTROL_REQUESTER    who asked, shown in the queue
// More than 40 mutants wait their turn for the whole computer (tools/whole-run.js), up to --wait minutes (default 480),
// never start while the game runs, and give the computer back at the end. Nobody has to approve (the author, 2026-12-23).
// Exit 0: all caught. 1: some not caught. 2: could not run as asked. 3: its turn never came, nothing ran. 4: it began
// and ended without a verdict (stopped, crashed or out of time).
const fs = require('fs')
const path = require('path')
const { spawnSync } = require('child_process')
const ARGS = process.argv.slice(2)
const option = (name, fallback) => { const i = ARGS.indexOf(name); return i < 0 ? fallback : ARGS.splice(i, 2)[1] }
const WAIT = Number(option('--wait', 480))
const SCRATCH = option('--scratch') // the queue's folder, for tools/test-whole-run.js
if (!(WAIT >= 0)) { console.log('CONTROL ERROR: --wait is a number of minutes, 0 or more'); process.exit(2) }
const [serverPath, startupPath] = ARGS
const src = fs.readFileSync(serverPath, 'utf8')
const usrc = fs.readFileSync(startupPath, 'utf8')
const dir = path.join(__dirname, 'mutants')
fs.mkdirSync(dir, { recursive: true })
// spec-kinetic-vent (2026-11-21): a `file: 'spec'` mutant changes a copy of the vent's MBD2 spec, which the test reads through
// MBD2_VENT_SPEC.
const specPath = path.resolve(__dirname, '..', '..', '..', 'mbd2', 'machines', 'gas_vent.json')
const ssrc = fs.existsSync(specPath) ? fs.readFileSync(specPath, 'utf8') : ''

const NL = String.fromCharCode(10)
const SHARED_PD = "var GAS_SHARED_PD = (function () { var m = {}; return { contains: function (k) { return k in m }, getLong: function (k) { return m[k] || 0 }, putLong: function (k, v) { m[k] = v } } })()\n"
const mutants = [
  { name: 'window-air', why: 'the window is air, so a broken divider opens the chamber',
    from: "var GAS_DEBUG_WINDOW = ['minecraft:light', { level: '0' }]", to: "var GAS_DEBUG_WINDOW = ['minecraft:air', {}]",
    expect: ['rig density: no gas outside the chambers', 'rig density: every non-reacting pair keeps its layers'] },
  { name: 'gas-queued', why: 'rig gas written through gasAdd, so it is queued, not dormant',
    from: 'gasWrite(level, at(c.ox + 1 + e.x, c.oy + 1 + e.y, c.oz + 1 + e.z), GASES[e.gi], e.L || 8, 0)', to: 'gasAdd(level, at(c.ox + 1 + e.x, c.oy + 1 + e.y, c.oz + 1 + e.z), e.gi, e.L || 8)',
    expect: ['rig build: dormant (nothing queued)', 'rig command: a rebuild in place unqueues the old gas'] },
  { name: 'density-wide', why: 'density columns 3 wide, where one hole cannot finish the layering',
    from: 'var GAS_DEBUG_DENSITY = { w: 1, d: 1, part: 3 }', to: 'var GAS_DEBUG_DENSITY = { w: 3, d: 3, part: 3 }',
    expect: ['rig density: the lighter gas ends above the heavier in every non-reacting pair'] },
  { name: 'no-unqueue-on-build', why: 'a rebuild leaves the old gas queued',
    from: '  gasDebugUnqueue(level, b)' + NL + '  gasDebugAir(level, b)' + NL + '  gasDebugKillLabels(server, dim, b)' + NL + '  var at', to: '  gasDebugAir(level, b)' + NL + '  gasDebugKillLabels(server, dim, b)' + NL + '  var at',
    expect: ['rig command: a rebuild in place unqueues the old gas and keeps one label per chamber'] },
  { name: 'kill-everywhere', why: 'the label kill has no volume, so it kills labels outside the box',
    from: "',x=' + b.x1 + ',y=' + b.y1 + ',z=' + b.z1 + ',dx=' + (b.x2 - b.x1) + ',dy=' + (b.y2 - b.y1) + ',dz=' + (b.z2 - b.z1) + ']'", to: "']'",
    expect: ['rig clear: the labels in the box are gone, the one outside stays'] },
  { name: 'no-stale-check', why: 'clear empties the box even when the rig is gone',
    from: '  return gasSameState(level.getBlockState(BlockPos.containing(b.x1, b.y1 + 1, b.z1)), Block.getBlock(GAS_DEBUG_SHELL).defaultBlockState())', to: '  return true',
    expect: ['rig clear guard: refuses when the rig is gone, and names force'] },
  { name: 'no-loaded-check', why: 'clear runs while a chunk of the box is not loaded',
    from: 'if (!level.isLoaded(p) || !level.isPositionEntityTicking(p)) return false', to: 'if (false) return false',
    expect: ['rig clear guard: refuses while a chunk of the box is not loaded', 'rig clear guard: reads and writes nothing in the unloaded chunk'] },
  { name: 'no-entity-check', why: 'clear runs while the labels of a chunk are not loaded',
    from: 'if (!level.isLoaded(p) || !level.isPositionEntityTicking(p)) return false', to: 'if (!level.isLoaded(p)) return false',
    expect: ['rig clear guard: refuses while the entities of a chunk are not loaded'] },
  { name: 'no-size-cap', why: 'a build over the cap goes ahead',
    from: 'if (gasDebugVolume(b) > GAS_DEBUG_MAX_CELLS) {', to: 'if (false) {',
    // Slice 1: with rows wrapped, the first table over the cap has 10 gases, so the check no longer names a count.
    expect: ['rig cap: the over-cap build is refused', 'rig 17 gases: /gas debug (all) is refused'] },
  { name: 'no-blast-legend', why: 'the R2 legend loses its explosion warning',
    from: "(blast != null ? '; ' + gasDebugBlastText(blast) : '')", to: "''",
    expect: ['rig build: the R2 and chain legends warn'] },
  // Spec 4.
  { name: 'no-pressure', why: 'pressure searches but never moves',
    from: '      if (pr.target != null) {', to: '      if (false) {',
    expect: ['pressure: the screenshot solo chamber (steam) clears', 'pressure: gas under a roof gets out'] },
  { name: 'pressure-equal-height', why: 'pressure may move a layer to a cell level with p',
    from: 'if (ahead > 0 && gasRoom(c, gi) > 0) return', to: 'if (ahead >= 0 && gasRoom(c, gi) > 0) return',
    // Spec 5: the mixing check this mutant also failed is gone.
    expect: ['pressure: gas under a roof gets out', 'pressure cap: never more than the cap per tick'] },
  { name: 'pressure-behind', why: 'the pressure search may step behind p',
    from: '      if (ahead < 0) continue' + NL + '      var key', to: '      if (false) continue' + NL + '      var key',
    expect: ['pressure: gas under a roof gets out'] },
  { name: 'pressure-no-cap', why: 'no cap on pressure visits per tick',
    from: 'if (gasPressureVisits + GAS_PRESSURE_REACH > GAS_PRESSURE_VISITS_PER_TICK) {', to: 'if (false) {',
    expect: ['pressure cap: never more than the cap per tick'] },
  { name: 'contact-reaction', why: 'a rising reaction chamber puts its partner beside the gas',
    from: '    gasDebugPartnerAt(c, part, 1, n, 0)' + NL + '  } else {', to: '    gasDebugPartnerAt(c, part, 1, n - 1, 0)' + NL + '  } else {',
    expect: ['rig build: in every reaction chamber the gas touches its partner only across an edge', 'rig sealed: every chamber, reaction chambers included, stays put'] },
  { name: 'wake-cube-only', why: 'rule E without the side lines, the cells 2 and 3 above and below, and the runs',
    from: '  gasWakeAround(level, pos, due)' + NL + '  gasWakeThrough(level, pos, due)' + NL, to: '  gasWakeAround(level, pos, due); return' + NL,
    // spec-top-split: with the drift split the random boxes no longer catch it under the default seed (the full control of
    // 2026-11-20 failed only the two targeted wake checks); as wake-six since slice 2, those carry it.
    expect: ['reaction wakes by rule E', 'wake through a run: gas past a 4-leaf run wakes'] },
  { name: 'wake-six', why: 'rule E replaced by the six neighbours',
    from: '  gasWakeAround(level, pos, due)' + NL + '  gasWakeThrough(level, pos, due)' + NL, to: '  for (var a6 = 0; a6 < 6; a6++) gasWakeCell(level, pos.relative(GAS_ALL_DIRS[a6]), due); return' + NL,
    // Slice 2: the random boxes no longer catch it under the default seed; the targeted wake checks do.
    expect: ['reaction wakes by rule E', 'wake through a run: gas past a 4-leaf run wakes'] },
  // The author's interval scale and condensate (2026-11-18).
  { name: 'interval-unscaled', why: 'the server script ignores GAS_INTERVAL_SCALE',
    from: "interval: Math.max(1, Number(gasField(t, 'interval'))) * GAS_INTERVAL_SCALE,", to: "interval: Math.max(1, Number(gasField(t, 'interval'))),",
    expect: ['interval scale: every interval is the table value', 'interval scale: full steam in a sealed shaft climbs one cell every 6 ticks'] },
  { name: 'condensate-ratio', why: 'a ratio rule makes a layer per layer (R1 1:1, R6 1:1)',
    from: 'return r.resultRatio != null ? Math.floor(take * r.resultRatio) :', to: 'return r.resultRatio != null ? take :',
    expect: ['condensate: R1 makes 1 layer per 2 of steam', 'R6: in an ultrawarm level condensate becomes steam at 1:2'] },
  { name: 'settle-early', why: 'a full cell turns to water a tick early',
    from: 'now >= Number(since) + g.settle.after) {', to: 'now >= Number(since) + g.settle.after - 1) {',
    expect: ['condensate: a full cell still for 20 ticks becomes water, not at 19'] },
  { name: 'settle-scaled', why: 'the settle time is scaled like an interval (it is real time)',
    from: 'after: Math.max(1, Number(after !== undefined ? after : 20)), state: null }', to: 'after: Math.max(1, Number(after !== undefined ? after : 20)) * GAS_INTERVAL_SCALE, state: null }',
    expect: ['condensate: a full cell still for 20 ticks becomes water, not at 19'] },
  { name: 'settle-no-forget', why: 'a change to the cell keeps its old still time',
    from: '  if (g.settle != null) gasSettleForget(level, pos)' + NL, to: '',
    expect: ['condensate: a cell changed in between counts again from the change'] },
  { name: 'settle-unguarded', why: 'a /reload before the restart (no settle map) breaks the tick',
    from: '  if (GAS_SETTLE == null) return // a /reload before the restart that makes the map: no gas settles yet' + NL, to: '',
    expect: ['reload before restart: the server script runs without the settle map'] },
  // Spec 5: permeable runs of any thickness.
  { name: 'perm-max-2', why: 'straight moves and spreads cross at most 2 permeable blocks again',
    from: 'var GAS_PERMEABLE_MAX = 64', to: 'var GAS_PERMEABLE_MAX = 2',
    expect: ['leaves 3 thick: steam passes and dissipates', 'leaves 5 thick: steam passes and dissipates', 'rig permeable: every chamber', 'permeable: leaves 1, 2, 4 and 5 thick leave nothing behind'] },
  { name: 'pressure-perm-blocked', why: 'the pressure search treats permeable blocks as solid (spec 4)',
    from: '        if (g.dir * st[1] < 0) continue // never into a run backward', to: '        continue // never through a run',
    // The stall case also clears by straight moves through the opening, so the chamber checks carry this one.
    expect: ['pressure through permeable: the search crosses a 3-leaf column', 'rig permeable: every chamber', 'permeable: leaves 1, 2, 4 and 5 thick leave nothing behind'] },
  { name: 'pressure-perm-backward', why: 'the pressure search may enter a permeable run backward',
    from: '        if (g.dir * st[1] < 0) continue // never into a run backward', to: '        // backward allowed',
    expect: ['pressure through permeable: the search never steps down'] },
  { name: 'swap-no-lookthrough', why: 'the density swap sees only the cell ahead, not past a permeable run',
    from: 'if (b != null && b.code >= 0 && (b.code >> 4) != gi && gasPasses(g, GASES[b.code >> 4])) {', to: 'if (b != null && b.code >= 0 && (b.code >> 4) != gi && gasPasses(g, GASES[b.code >> 4]) && b.pos.equals(gasAhead(g, p))) {',
    expect: ['density swap through permeable'] },
  { name: 'slope-no-lookthrough', why: 'the flow search stops at a permeable block',
    from: '          if (cc == GAS_PERMEABLE) continue' + NL, to: '',
    expect: ['flow search through permeable'] },
  { name: 'wake-wide-no-runs', why: 'rule E does not wake the gas past a permeable run',
    from: '  gasWakeAround(level, pos, due)' + NL + '  gasWakeThrough(level, pos, due)' + NL, to: '  gasWakeAround(level, pos, due)' + NL,
    expect: ['wake through a run: gas past a 4-leaf run wakes'] },
  { name: 'wake-filled-no-runs', why: 'a filled cell wakes only its six neighbours, not the gas past a run',
    from: 'function gasWakeNeighbours(level, pos, due) { gasWakeThrough(level, pos, due) }', to: 'function gasWakeNeighbours(level, pos, due) { for (var a = 0; a < 6; a++) gasWakeCell(level, pos.relative(GAS_ALL_DIRS[a]), due) }',
    expect: ['wake through a run: a cell filled past a 3-leaf run'] },
  { name: 'way-ahead-no-runs', why: 'the spread and the flow search test only the cell ahead, not past a permeable run',
    from: '  return b != null && gasRoom(b.code, gi) > 0' + NL + '}', to: '  return gasRoom(gasCell(level, gasAhead(g, pos)), gi) > 0' + NL + '}',
    expect: ['way ahead through permeable'] },
  { name: 'reaction-wake-cube', why: 'a reaction wakes only the 3x3x3 cube around its changed cells (spec 4)',
    from: '  for (var c = 0; c < changed.length; c++) gasWakeWide(level, changed[c], due)', to: '  for (var c = 0; c < changed.length; c++) gasWakeAround(level, changed[c], due)',
    expect: ['reaction wakes by rule E'] },
  // Spec 5: R5 gradual.
  { name: 'r5-at-ignored', why: 'the loader ignores result at: partner, so the product goes into the reacting cell',
    from: "if (String(rat) == 'partner' && r.partners.some(p => p.kind == 'gas')) r.resultAt = 'partner'", to: "if (false) r.resultAt = 'partner'",
    // The product then spills by gasAdd from the reacting cell, which in the shared room still lands in the miasma
    // below (-1/+1 per firing), so the room checks carry this one: it fires with no room and loses layers.
    expect: ['R5: in a room packed with full cells', 'R5: a row in a sealed tunnel sours at least'] },
  { name: 'r5-no-room-check', why: 'souring fires with no room for the miasma layer (it is lost, no flip)',
    from: '  if (atPartner && !gasPartnerHasRoom(level, r, partner, react, rL)) {', to: '  if (false) {',
    expect: ['R5: in a room packed with full cells'] },
  // Spec 5: R2 doubled; the rig.
  { name: 'blast-gap-fixed', why: 'the rig keeps the fixed blast gap of 6',
    from: 'var GAS_DEBUG_BLAST_GAP = gasDebugBlastGap()', to: 'var GAS_DEBUG_BLAST_GAP = 6',
    expect: ['rig build: the blast gap is the R2 reach (14)'] },
  { name: 'r1-one-cell', why: 'the R1 chamber gets one steam cell (gasCells ignored)',
    from: "condensation: { block: 'minecraft:ice', gasCells: 2 },", to: "condensation: { block: 'minecraft:ice' },",
    expect: ['R1 chamber: two steam cells end as one water source', 'rig build: R1 two full steam cells', 'rig reactions: R1 condensation'] },
  { name: 'r1-hole', why: 'the cell under the ice support is left as air',
    from: 'for (y = 0; y < n; y++) if (!(part.floor != null && y == n - 1)) gasDebugBlock(c, 1, y, 0, shell)', to: 'for (y = 1; y < n; y++) if (!(part.floor != null && y == n - 1)) gasDebugBlock(c, 1, y, 0, shell)',
    expect: ['R1 chamber: two steam cells end as one water source', 'rig build: R1 two full steam cells'] },
  { name: 'condition-rule-built', why: 'the rig plan does not skip condition rules',
    // Slice 1: the skip became a block (it warns when the rule is asked for by name); the check is now "54 chambers".
    from: '      if (r.condition) {', to: '      if (false) {',
    expect: ['rig plan: 230 chambers'] },
  // Spec 5: R6.
  { name: 'condition-dropped', why: 'the loader drops a condition partner silently (the spec 4 loader), so R6 never fires',
    from: "        r.partners.push({ kind: 'condition', condition: cname })" + NL + '        r.condition = true', to: '        return',
    expect: ['R6: the loader keeps evaporation as a condition rule', 'R6: in an ultrawarm level condensate becomes steam at 1:2'] },
  { name: 'r6-no-clamp', why: 'the whole-cell product is written unclamped (16 layers of steam)',
    from: '    var inCell = Math.min(8, resultL)', to: '    var inCell = resultL',
    expect: ['R6: in an ultrawarm level condensate becomes steam at 1:2'] },
  { name: 'r6-no-spill', why: 'the steam over 8 is dropped instead of spilled',
    from: '    resultL -= inCell', to: '    resultL = 0',
    expect: ['R6: in an ultrawarm level condensate becomes steam at 1:2'] },
  { name: 'no-settle-gate', why: 'condensate settles in an ultrawarm dimension too',
    from: '  var settles = g.settle != null && !gasUltraWarm(level)', to: '  var settles = g.settle != null',
    expect: ['R6 off: a full still condensate cell in an ultrawarm level never settles'] },
  // Slice 1 of the quest-gas plan: rows wrap at 64 blocks, the blasts section, /gas debug gas <key> and rule <id>.
  { name: 'no-wrap', why: 'rows never wrap (one row per section, as before)',
    from: 'var GAS_DEBUG_ROW_LEN = 64', to: 'var GAS_DEBUG_ROW_LEN = 100000',
    expect: ['rig wrap: no row over 64 blocks', 'rig wrap: the 136 density chambers wrap into 11 rows', 'rig 17 gases: every row of every build at most 64 blocks'] },
  { name: 'wrap-early', why: 'rows wrap at half the length',
    from: 'x - x0 + c.w + 2 > GAS_DEBUG_ROW_LEN)) {', to: 'x - x0 + c.w + 2 > GAS_DEBUG_ROW_LEN / 2)) {',
    expect: ['rig wrap: no row over 64 blocks, rows filled before they wrap'] },
  { name: 'blasts-in-reactions', why: 'explosive chambers stay in the reactions section',
    from: '  c.blast = blast' + NL + '  // An explosive chamber goes in the blasts section, with the blast gap after it.' + NL + "  if (blast != null) { c.section = 'blasts'; c.gapAfter = GAS_DEBUG_BLAST_GAP }", to: '  c.blast = blast' + NL + '  // An explosive chamber goes in the blasts section, with the blast gap after it.' + NL + '  if (blast != null) { c.gapAfter = GAS_DEBUG_BLAST_GAP }',
    expect: ['rig plan: chambers per section match the tables', 'rig blasts: the reactions section holds no explosive chamber', 'rig rule: each rule builds its own chambers only'] },
  { name: 'blast-row-gap-ignored', why: 'the blasts rows stand only 2 from the row before',
    from: 'z += prev.depth + (prev.blast || blast ? GAS_DEBUG_BLAST_GAP : GAS_DEBUG_ROW_GAP)', to: 'z += prev.depth + GAS_DEBUG_ROW_GAP',
    expect: ['rig build: the blast gap is the R2 reach (14)'] },
  { name: 'gas-filter-off', why: 'gas <key> keeps every reaction and blast chamber',
    from: ': focusGas < 0 || gis.indexOf(focusGas) >= 0 }', to: ': true }',
    expect: ['rig gas: every gas gets its solo, density, side', 'rig 17 gases: gas <key> counts follow the tables'] },
  { name: 'gas-no-partner', why: 'a gas build counts only the reacting gas, not partner gases',
    from: 'function gasDebugRuleGases(r, part) {' + NL + '  var out = [r.gas]', to: 'function gasDebugRuleGases(r, part) {' + NL + '  return [r.gas]' + NL + '  var out = [r.gas]',
    expect: ['rig gas: every gas gets its solo, density, side', 'rig 17 gases: gas <key> counts follow the tables'] },
  { name: 'gas-side-all', why: 'gas <key> keeps every side-by-side pair',
    from: 'if (keep([byDensity[i].index, byDensity[i + 1].index])) side.push', to: 'side.push',
    expect: ['rig gas: every gas gets its solo, density, side'] },
  { name: 'gas-perm-every-gas', why: 'gas <key> builds permeable chambers for any gas, not only the first rising and sinking',
    from: '    firsts = firsts.filter(g => keep([g.index]))', to: '    firsts = focusGas >= 0 ? [GASES[focusGas]] : firsts.filter(g => keep([g.index]))',
    expect: ['rig gas: every gas gets its solo, density, side'] },
  { name: 'rule-filter-off', why: 'rule <id> keeps every reaction and blast chamber',
    from: 'return focusRule != null ? String(id) == focusRule :', to: 'return focusRule != null ? true :',
    expect: ['rig rule: each rule builds its own chambers only', 'rig rule command: /gas debug rule ignition'] },
  { name: 'rule-keeps-gas-chambers', why: 'rule <id> also builds the solo, density, side and permeable chambers',
    from: 'var keep = function (gis) { return focusRule == null && (focusGas < 0', to: 'var keep = function (gis) { return (focusGas < 0',
    expect: ['rig rule: each rule builds its own chambers only'] },
  { name: 'unknown-key-builds', why: 'an unknown gas key or rule id is not refused',
    from: '  if (i < 0) return { error:', to: '  if (false) return { error:',
    expect: ['rig focus: an unknown gas fails and lists every gas', 'rig focus: an unknown rule fails and lists every rule id'] },
  { name: 'condition-rule-silent', why: 'rule <id> on a condition rule builds nothing and gives no reason',
    from: '        if (focusRule != null && String(r.id) == focusRule) plan.warnings.push(', to: '        if (false) plan.warnings.push(',
    expect: ['rig rule: a condition rule (evaporation) builds nothing and says why', 'rig rule: each rule builds its own chambers only'] },
  { name: 'one-chain', why: 'one chain for the whole table, not one per explosive gas',
    from: 'if (rc.blast != null && !chained[r.gas]) {', to: 'if (rc.blast != null && chains.length == 0 && !chained[r.gas]) {',
    expect: ['rig 17 gases: one chain per explosive gas'] },
  // Quest-gas slice 2.
  {"name":"r7-product","file":"startup","why":"R7 makes bog miasma instead of reek","from":"result: { gas: 'reek', layers: 1, at: 'partner', whenFull: 'flip' }","to":"result: { gas: 'bog_miasma', layers: 1, at: 'partner', whenFull: 'flip' }","expect":["R7 souring_reek"]},
  {"name":"r9-min-7","file":"startup","why":"R9 fires from 7 layers","from":"id: 'moonwater_ice', gas: 'glimmermist', with: { block: '#minecraft:ice' }, minLayers: 8","to":"id: 'moonwater_ice', gas: 'glimmermist', with: { block: '#minecraft:ice' }, minLayers: 7","expect":["R9: 7 layers of glimmermist beside ice do nothing"]},
  {"name":"r10-rime-kept","file":"startup","why":"R10 does not use up a rime layer","from":"with: { gas: 'rime' }, minLayers: 8, consume: 8, consumeOther: 1, result: { gas: 'moonwater_condensate', layers: 'same' }","to":"with: { gas: 'rime' }, minLayers: 8, consume: 8, result: { gas: 'moonwater_condensate', layers: 'same' }","expect":["R10 moonwater_rime"]},
  {"name":"r11-water","file":"startup","why":"R11 makes water","from":"with: { block: '#minecraft:ice' }, minLayers: 8, consume: 8, result: { gas: 'quicksilver_condensate', layers: 'same' }","to":"with: { block: '#minecraft:ice' }, minLayers: 8, consume: 8, result: { fluid: 'minecraft:water' }","expect":["R11 quicksilver_ice"]},
  {"name":"r12-rime-1","file":"startup","why":"R12 uses 1 rime layer, not 2","from":"with: { gas: 'rime' }, minLayers: 8, consume: 8, consumeOther: 2, result: { gas: 'quicksilver_condensate', layers: 'same' }","to":"with: { gas: 'rime' }, minLayers: 8, consume: 8, consumeOther: 1, result: { gas: 'quicksilver_condensate', layers: 'same' }","expect":["R12 quicksilver_rime"]},
  {"name":"r20-always","file":"startup","why":"R20 always fires (no quarter chance), so R11 never gets a turn beside reek","from":"result: { gas: 'vermilion_condensate', layers: 'same' }, chance: 0.25","to":"result: { gas: 'vermilion_condensate', layers: 'same' }, chance: 1","expect":["R20 before R11"]},
  {"name":"r13-fire-only","file":"startup","why":"R13 has its own flame list: fire only","from":"{ id: 'thaw', gas: 'rime', with: GAS_OPEN_FLAME,","to":"{ id: 'thaw', gas: 'rime', with: { block: '#minecraft:fire' },","expect":["R13 thaw: a lit candle is an open flame too","open flame: R2, R13, R16, R17 and R40 use one list"]},
  {"name":"r14-rime-kept","file":"startup","why":"R14 does not use up rime","from":"id: 'frost_condensation', gas: 'steam', with: { gas: 'rime' }, minLayers: 2, consume: 'all', consumeOther: 2,","to":"id: 'frost_condensation', gas: 'steam', with: { gas: 'rime' }, minLayers: 2, consume: 'all', consumeOther: 0,","expect":["R14 frost_condensation"]},
  {"name":"r15-reek-kept","file":"startup","why":"R15 does not use up reek","from":"id: 'fouling', gas: 'rime', with: { gas: 'reek' }, consume: 1, consumeOther: 1,","to":"id: 'fouling', gas: 'rime', with: { gas: 'reek' }, consume: 1, consumeOther: 0,","expect":["R15 fouling"]},
  {"name":"r16-tnt","file":"startup","why":"R16 flashes like TNT","from":"fire: false, mode: 'none' }" + NL + "  },","to":"fire: false, mode: 'tnt' }" + NL + "  },","expect":["R16 afterdamp: 8 firedamp beside fire flash"]},
  {"name":"r17-half","file":"startup","why":"R17 burns off at 2:1","from":"result: { gas: 'carbon_dioxide', layers: 'same' },\n    chance: 0.5,","to":"result: { gas: 'carbon_dioxide', ratio: 0.5 },\n    chance: 0.5,","expect":["R17 burn_off"]},
  {"name":"r18-chlorine-2","file":"startup","why":"R18 uses 2 chlorine layers a firing","from":"id: 'sweetening', gas: 'bog_miasma', with: { gas: 'chlorine' }, consume: 1, consumeOther: 1,","to":"id: 'sweetening', gas: 'bog_miasma', with: { gas: 'chlorine' }, consume: 1, consumeOther: 2,","expect":["R18 sweetening"]},
  {"name":"r19-steam-only","file":"startup","why":"R19 ignores scalding steam","from":"with: [{ gas: 'steam' }, { gas: 'scalding_steam' }]","to":"with: { gas: 'steam' }","expect":["R19 acid_mist: beside scalding steam too"]},
  {"name":"r21-chlorine-kept","file":"startup","why":"R21 does not use up chlorine","from":"id: 'sublimate', gas: 'argent', with: { gas: 'chlorine' }, consume: 1, consumeOther: 1,","to":"id: 'sublimate', gas: 'argent', with: { gas: 'chlorine' }, consume: 1, consumeOther: 0,","expect":["R21 sublimate"]},
  {"name":"r22-one-layer","file":"startup","why":"R22 makes 1 layer of bog miasma","from":"consumeOther: 1, result: { gas: 'bog_miasma', layers: 'same' }, chance: 0.25 },","to":"consumeOther: 1, result: { gas: 'bog_miasma', layers: 1 }, chance: 0.25 },","expect":["R22 hepar"]},
  {"name":"r23-condensate","file":"startup","why":"R23 makes condensate","from":"with: { condition: 'ultrawarm' }, consume: 'all', result: { gas: 'steam', layers: 'same' } },","to":"with: { condition: 'ultrawarm' }, consume: 'all', result: { gas: 'condensate', layers: 'same' } },","expect":["R23 thaw_ultrawarm"]},
  {"name":"r24-chlorine-kept","file":"startup","why":"R24 does not use up chlorine","from":"id: 'bleaching', gas: 'glimmermist', with: { gas: 'chlorine' }, consume: 1, consumeOther: 1,","to":"id: 'bleaching', gas: 'glimmermist', with: { gas: 'chlorine' }, consume: 1, consumeOther: 0,","expect":["R24 bleaching"]},
  {"name":"r25-no-steel","file":"startup","why":"steel is not cold iron","from":"{ block: 'minecraft:iron_trapdoor' }, { block: 'faetouched:steel_block' }","to":"{ block: 'minecraft:iron_trapdoor' }","expect":["R25 grounding: zephyr beside a steel block"]},
  {"name":"r26-one-layer","file":"startup","why":"R26 quenches one layer at a time and loses the rest","from":"with: { fluid: '#minecraft:lava' }, consume: 'all', result: { gas: 'steam', layers: 'same' } },","to":"with: { fluid: '#minecraft:lava' }, consume: 1, result: { gas: 'steam', layers: 'same' } },","expect":["R26 quenching_wind"]},
  {"name":"r27-zephyr-kept","file":"startup","why":"R27 does not use up zephyr","from":"id: 'ventilation', gas: 'firedamp', with: { gas: 'zephyr' }, consume: 1, consumeOther: 1,","to":"id: 'ventilation', gas: 'firedamp', with: { gas: 'zephyr' }, consume: 1, consumeOther: 0,","expect":["R27 ventilation"]},
  {"name":"r28-one-to-one","file":"startup","why":"R28 boils 1:1","from":"with: { fluid: '#minecraft:lava' }, consume: 'all', result: { gas: 'steam', ratio: 2 } },","to":"with: { fluid: '#minecraft:lava' }, consume: 'all', result: { gas: 'steam', ratio: 1 } },","expect":["R28 flash_boil","rig reactions: R28"]},
  {"name":"r37-no-condensate","file":"startup","why":"condensate does not cool scalding steam","from":"{ gas: 'rime' }, { gas: 'condensate' }]","to":"{ gas: 'rime' }]","expect":["R37 cooling"]},
  {"name":"r40-steam","file":"startup","why":"R40 leaves steam as it is","from":"result: { gas: 'scalding_steam', layers: 'same' }, chance: 0.25 }","to":"result: { gas: 'steam', layers: 'same' }, chance: 0.25 }","expect":["R40 scorching"]},
  {"name":"flame-no-candles","file":"startup","why":"the open-flame list loses lit candles","from":"  { block: '#minecraft:campfires', state: { lit: true } },\n  { block: '#minecraft:candles', state: { lit: true } }\n","to":"  { block: '#minecraft:campfires', state: { lit: true } }\n","expect":["R2: hydrogen beside a lit candle explodes","R13 thaw: a lit candle is an open flame too","open flame: R2, R13, R16, R17 and R40 use one list"]},
  {"name":"flame-torch","file":"startup","why":"the open-flame list takes torches","from":"concat([{ fluid: '#minecraft:lava' }])","to":"concat([{ fluid: '#minecraft:lava' }, { block: 'minecraft:torch' }])","expect":["R2: an unlit candle or a torch does nothing","open flame: a torch never"]},
  {"name":"candle-any","file":"startup","why":"candles count lit or not","from":"  { block: '#minecraft:candles', state: { lit: true } }\n","to":"  { block: '#minecraft:candles' }\n","expect":["R2: an unlit candle or a torch does nothing"]},
  {"name":"scald-no-limit","file":"startup","why":"the scald hits every call","from":"  if (pd.contains(GAS_DAMAGE_KEY) && now - Number(pd.getLong(GAS_DAMAGE_KEY)) < every) return\n","to":"","expect":["scald: 1 damage of minecraft:hot_floor per hit"]},
  {"name":"scald-2","file":"startup","why":"the scald deals 2","from":"effects: [{ damage: 'minecraft:hot_floor', amount: 1, every: 10 }]","to":"effects: [{ damage: 'minecraft:hot_floor', amount: 2, every: 10 }]","expect":["scald: 1 damage of minecraft:hot_floor per hit"]},
  {"name":"scald-shared-time","file":"startup","why":"one timer for every entity (a script variable, not the entity's data)","from":"  var pd = ent.persistentData\n","to":"  var pd = GAS_SHARED_PD\n","expect":["scald: each entity has its own timer"]},
  {"name":"argent-light","file":"startup","why":"argent lighter than condensate","from":"key: 'argent', name: 'Argent', density: 8000,","to":"key: 'argent', name: 'Argent', density: 4000,","expect":["quest gases: the table holds the 17 gases","condensates: the density order of the sinking liquids"]},
  {"name":"fluid-layout-touch","why":"the rising-gas fluid layout puts the fluid beside the gas","from":"    gasDebugPartnerAt(c, part, 1, n, 0)\n    gasDebugBlock(c, 1, n + 1, 0, shell)","to":"    gasDebugPartnerAt(c, part, 1, n - 1, 0)\n    gasDebugBlock(c, 1, n + 1, 0, shell)","expect":["rig build: in every reaction chamber the gas touches its partner only across an edge"]},
  {"name":"reaction-settle-full","why":"a settling reacting gas gets full cells","from":"  var gL = g.settle != null ? GAS_DEBUG_SETTLE_LAYERS : 8","to":"  var gL = 8","expect":["rig reactions: R28"]},
  {"name":"label-no-others","why":"a chamber label names only the test partner","from":"(others.length > 0 ? ' (or ' + others.join(', ') + ')' : '')","to":"''","expect":["rig gas: every chamber of a gas build names the gas"]},
  {"name":"flash-text-tnt","why":"a flash warns like a TNT blast","from":"  if (!bl.breaks) return 'it flashes","to":"  if (false) return 'it flashes","expect":["rig build: the R2 and chain legends warn, R16"]},
  // Quest-gas slice 3.
  {"name":"r8-min-7","file":"startup","why":"R8 fires from 7 layers of reek","from":"with: { fluid: '#minecraft:water', source: true }, minLayers: 8, consume: 8,","to":"with: { fluid: '#minecraft:water', source: true }, minLayers: 7, consume: 8,","expect":["R8: 7 layers of reek over water do nothing"]},
  {"name":"r8-no-source","file":"startup","why":"R8 takes any water, flowing or in a waterlogged block","from":"id: 'vitriol_scrub', gas: 'reek', with: { fluid: '#minecraft:water', source: true },","to":"id: 'vitriol_scrub', gas: 'reek', with: { fluid: '#minecraft:water' },","expect":["R8: flowing water (not a source) does nothing","R8: a waterlogged block"]},
  {"name":"r8-in-reek","file":"startup","why":"R8 puts the vitriol in the reek cell and keeps the water (the slice 2 form)","from":"result: { fluid: 'faetouched:vitriol', at: 'partner' }","to":"result: { fluid: 'faetouched:vitriol' }","expect":["R8 vitriol_scrub","rig reactions: the 7 block-result chambers"]},
  {"name":"r29-uses-gas","file":"startup","why":"R29 uses a layer of carbon dioxide","from":"with: GAS_FLAME_FIRE, consume: 0,","to":"with: GAS_FLAME_FIRE, consume: 1,","expect":["R29 smothering"]},
  {"name":"r29-own-fire","file":"startup","why":"R29 names its own fire, not the open-flame list's","from":"id: 'smothering', gas: 'carbon_dioxide', with: GAS_FLAME_FIRE,","to":"id: 'smothering', gas: 'carbon_dioxide', with: { block: 'minecraft:fire' },","expect":["open flame: R29 smothers the list"]},
  {"name":"r30-destroys","file":"startup","why":"R30 removes the campfire instead of unlighting it","from":"result: { state: { lit: false }, at: 'partner' }","to":"result: { block: 'minecraft:air', at: 'partner' }","expect":["R30 snuffing: carbon dioxide beside a lit campfire","R30 snuffing: a lit candle of 3"]},
  {"name":"r31-no-growing","file":"startup","why":"R31 ticks crops that are grown","from":"{ block: '#minecraft:crops', growing: true }","to":"{ block: '#minecraft:crops' }","expect":["R31: grown wheat (age 7) gets no tick"]},
  {"name":"r31-no-agricraft","file":"startup","why":"R31 leaves AgriCraft crops out","from":", { block: 'agricraft:crop', growing: true }]","to":"]","expect":["R31: an AgriCraft crop"]},
  {"name":"r32-rime-1","file":"startup","why":"R32 uses 1 rime layer, not 2","from":"consume: 2, result: { block: 'minecraft:ice', at: 'partner' }, chance: 0.25","to":"consume: 1, result: { block: 'minecraft:ice', at: 'partner' }, chance: 0.25","expect":["R32 freezing"]},
  {"name":"r33-rime-kept","file":"startup","why":"R33 leaves the rime whole","from":"minLayers: 8, consume: 8, consumeOther: 1, result: { block: 'minecraft:ice', at: 'self' }","to":"minLayers: 8, consume: 8, consumeOther: 0, result: { block: 'minecraft:ice', at: 'self' }","expect":["R33 ice_formation","rig reactions: the 7 block-result chambers"]},
  {"name":"r39-any-ice","file":"startup","why":"R39 melts packed and blue ice too","from":"{ id: 'ice_melt', gas: 'scalding_steam', with: { block: 'minecraft:ice' },","to":"{ id: 'ice_melt', gas: 'scalding_steam', with: { block: '#minecraft:ice' },","expect":["R39: packed and blue ice hold"]},
  {"name":"k1-no-bpos","why":"gasReact forgets which block partner matched","from":"else if (gasPartnerAt(level, n, part)) { react = p; rL = L; bpos = n }","to":"else if (gasPartnerAt(level, n, part)) { react = p; rL = L }","expect":["R8 vitriol_scrub","R29 smothering","R32 freezing","R39 ice_melt"]},
  {"name":"k1-growing-cached","why":"the growing test is cached per block state (AgriCraft keeps growth in its block entity)","from":"    hit = gasStateMatches(st, part) ? 1 : 0\n    part.cache.put(st, hit)\n  }\n  if (Number(hit) != 1) return false\n  return !part.growing || gasGrowing(level, n, st)","to":"    hit = gasStateMatches(st, part) && (!part.growing || gasGrowing(level, n, st)) ? 1 : 0\n    part.cache.put(st, hit)\n  }\n  return Number(hit) == 1","expect":["R31: an AgriCraft crop"]},
  {"name":"k1-source-ignored","why":"the source filter takes any water","from":"return !part.source || (fs.isSource() && gasSameState(st, fs.createLegacyBlock()))","to":"return true","expect":["R8: flowing water (not a source) does nothing","R8: a waterlogged block","R32: flowing water and a waterlogged block never freeze"]},
  {"name":"k1-source-no-block","why":"the source filter reads only isSource, so a waterlogged block counts","from":"return !part.source || (fs.isSource() && gasSameState(st, fs.createLegacyBlock()))","to":"return !part.source || fs.isSource()","expect":["R8: a waterlogged block","R32: flowing water and a waterlogged block never freeze"]},
  {"name":"k1-no-evaporation","why":"a water result stays water in an ultrawarm dimension","from":"next = k.water && gasUltraWarm(level) ? GAS_AIR_STATE : k.state","to":"next = k.state","expect":["R39: in an ultrawarm level the ice leaves air"]},
  {"name":"k1-no-lava-guard","why":"a random tick runs on a crop holding lava (AgriCraft drops its sticks)","from":"if (!tfs.isEmpty() && tfs.getType().hasTag('minecraft:lava')) return 0","to":"if (false) return 0","expect":["R31: a growing AgriCraft crop holding lava","block results: no reaction drops an item"]},
  {"name":"k1-drop-then-set","why":"the partner is destroyed with drops, then set","from":"      if (!level.setBlock(bpos, next, 3)) {","to":"      if (!(level.destroyBlock(bpos, true), level.setBlock(bpos, next, 3))) {","expect":["block results: no reaction drops an item","block results: the server script calls nothing that drops items"]},
  {"name":"k1-state-loses-props","why":"a state result keeps none of the other properties","from":"var want = props[name] !== undefined ? props[name] : String(st.getValue(plist[j]))","to":"var want = props[name] !== undefined ? props[name] : String(cand.getValue(plist[j]))","expect":["R30 snuffing: carbon dioxide beside a lit campfire (facing east)","R30 snuffing: a lit candle of 3"]},
  {"name":"k1-gas-kept","why":"a block result at the partner never uses the gas","from":"    if (take > 0 && !gasWrite(level, react, g, left, rL)) return 0","to":"    if (false) return 0","expect":["R8 vitriol_scrub","R32 freezing","R39 ice_melt"]},
  {"name":"k1-two-ticks","why":"a tick result gives two random ticks a firing","from":"for (var t = 0; t < k.n; t++)","to":"for (var t = 0; t <= k.n; t++)","expect":["R31 fertilizing","block results: each firing is one setBlock or one random tick"]},
  {"name":"k1-no-partner-check","why":"the loader takes a block result at a gas partner","from":"if (r.partners.length == 0 || !r.partners.every(p => p.kind == 'block' || p.kind == 'fluid')) return bad(","to":"if (false) return bad(","expect":["block results: bad block results are dropped"]},
  {"name":"consume-0-anywhere","why":"consume 0 is kept without a block result","from":"!(r.k1 != null && r.consume === 0)","to":"!(r.consume === 0)","expect":["block results: consume 0 without a block result"]},
  {"name":"rig-no-wheat","why":"R31 has no test partner, so no chamber","from":"  fertilizing: { block: 'minecraft:wheat',","to":"  fertilizing_x: { block: 'minecraft:wheat',","expect":["rig plan: no warnings","rig rule: /gas debug rule <id> builds each of the 7 block-result"]},
  {"name":"rig-no-pair","why":"R33's chamber stacks one 7-layer cell, which never fills","from":"if (part.fluid == null && gL < r.minLayers) {","to":"if (false) {","expect":["rig reactions: in every one of the 40","rig rule: /gas debug rule <id> builds each of the 7 block-result"]},
  // A table mutant (startup script): R2 back to its spec 4 strength.
  { name: 'r2-old-strength', file: 'startup', why: 'R2 at 0.5 per layer, at most 4 (spec 4)',
    from: "effect: { type: 'explode', powerPerLayer: 1.0, maxPower: 8,", to: "effect: { type: 'explode', powerPerLayer: 0.5, maxPower: 4,",
    expect: ['R2: the table says strength 1 per layer, at most 8', 'R2: hydrogen beside fire explodes'] },
]

// Slice 3: R39 tried after R37 (R39's line moved after R37's entry), so cooling wins beside plain ice.
{
  const i39 = usrc.indexOf("  { id: 'ice_melt'"), i40 = usrc.indexOf('  // R40:')
  const seg = usrc.slice(i39, i40), line39 = seg.slice(0, seg.indexOf(NL) + 1)
  mutants.push({ name: 'r39-after-r37', file: 'startup', why: 'R39 is tried after R37, so the steam cools before it melts plain ice', from: seg, to: seg.slice(line39.length) + line39, expect: ['R39 ice_melt', 'block results: scalding steam tries ice_melt'] })
}
// Quest-gas slice 4: the mutants live in mutants-qg4.js (one list for both controls).
mutants.push(...require('./mutants-qg4.js')(src, usrc, NL))
// Quest-gas slice 5: the mutants are in mutants-qg5.js.
mutants.push(...require('./mutants-qg5.js')(src, usrc, NL))
// Condensates (2026-11-20): the mutants are in mutants-cond.js; an asset mutant changes a copy of the assets folder.
mutants.push(...require('./mutants-cond.js')(src, usrc, NL))
// Sculk vibrations (2026-11-20): the mutants are in mutants-sculk.js (all on the server script).
mutants.push(...require('./mutants-sculk.js')(src, usrc, NL))
// Drift (2026-11-20): the mutants are in mutants-drift.js (all on the server script).
mutants.push(...require('./mutants-drift.js')(src, usrc, NL))
// The ceiling at the world's top and the drift split (spec-top-split, 2026-11-20): the mutants are in mutants-top.js (two on the startup script).
mutants.push(...require('./mutants-top.js')(src, usrc, NL))
// The rig's signs (spec-rig-signs, 2026-11-20): the mutants are in mutants-signs.js (all on the server script).
mutants.push(...require('./mutants-signs.js')(src, usrc, NL))
// Bleaching, replaceable clouds, tanks in Jade and the rig sign fixes (spec-bleach-replace-jade, 2026-11-20): the mutants are in mutants-bleach.js (four on the startup script, one on the vent's MBD2 spec since spec-kinetic-vent).
mutants.push(...require('./mutants-bleach.js')(src, usrc, NL))
// Fans, nozzles and gas filters (spec-fans-pumps, 2026-11-20): the mutants are in mutants-fans.js (all on the server script).
mutants.push(...require('./mutants-fans.js')(src, usrc, NL))
// Vent drain, pump speed and nozzle reach (spec-pump-speed, 2026-11-21), and the kinetic vent (spec-kinetic-vent, 2026-11-21): the mutants are in mutants-pump.js (one on the startup script, two on the vent's MBD2 spec).
mutants.push(...require('./mutants-pump.js')(src, usrc, NL))
// Tank view (spec-tank-view, 2026-11-21): the mutants are in mutants-view.js (two on the startup script, two on the vent's MBD2 spec).
mutants.push(...require('./mutants-view.js')(src, usrc, NL))
const { prepareAsset } = require('./mutants-cond.js')
if (process.env.LAST) mutants.splice(0, mutants.length - Number(process.env.LAST))
// ONLY=<prefix>[,<prefix>...] runs just the mutants whose names start with one of the prefixes (pump-, view-, kvent-,
// fans-, ...): the area being iterated on, a few minutes instead of the full control's 45. The full control still runs
// once, on the final text, before the commit (the author's call, 2026-11-21; knowledge/maintainer/model-routing.md).
if (process.env.ONLY) {
  const prefixes = process.env.ONLY.split(',').map(s => s.trim()).filter(Boolean)
  const kept = mutants.filter(m => prefixes.some(p => m.name.startsWith(p)))
  if (!kept.length) { console.log('CONTROL ERROR: ONLY=' + process.env.ONLY + ' matches no mutant name'); process.exit(2) }
  mutants.splice(0, mutants.length, ...kept)
}
const { spawn } = require('child_process')
// Workers: 14 of this machine's 16 cores by default (WORKERS overrides). A run of more than QUEUE_ABOVE mutants is a
// heavy run and takes its turn for the whole computer.
const WORKERS = Math.min(mutants.length, Math.max(1, Math.floor(Number(process.env.WORKERS || require('os').cpus().length - 2)) || 1))
const QUEUE_ABOVE = 40
const SECS_PER_RUN = 46 // one sim-test5 run, measured 2026-11-21 (705 checks)
// Runs in parallel stop scaling at about 9 at once on this 16-core machine (2026-11-21: 498 mutants took 60 min at 6
// workers, 533 took 45 min at 12).
const EFFECTIVE_CAP = 9
const turn = require('../../../tools/whole-run.js')
const running = new Set()
function runOne(m) {
  return new Promise(resolve => {
    const am = m.asset ? prepareAsset(m, dir, serverPath) : null
    const spec = m.file === 'spec'
    const base = am ? src : spec ? ssrc : (m.file === 'startup' ? (m.name === 'scald-shared-time' ? SHARED_PD + usrc : usrc) : src)
    const n = am ? am.n : base.split(m.from).length - 1
    if (n !== 1) return resolve({ m, text: 'CONTROL ERROR ' + m.name + ': the mutation matches ' + n + ' times', bad: 1 })
    const file = path.join(dir, m.name + (spec ? '.json' : '.js'))
    if (!am) fs.writeFileSync(file, base.split(m.from).join(m.to))
    const args = am || spec ? [path.join(__dirname, 'sim-test5.js'), serverPath, startupPath] : m.file === 'startup' ? [path.join(__dirname, 'sim-test5.js'), serverPath, file] : [path.join(__dirname, 'sim-test5.js'), file, startupPath]
    const p = spawn(process.execPath, args, { env: am ? Object.assign({}, process.env, { ASSETS_ROOT: am.root }) : spec ? Object.assign({}, process.env, { MBD2_VENT_SPEC: file }) : process.env })
    running.add(p)
    let out = '', err = ''
    p.stdout.on('data', d => { out += d }); p.stderr.on('data', d => { err += d })
    p.on('close', code => {
      running.delete(p)
      const fails = out.split(/\r?\n/).filter(l => l.startsWith('FAIL ')).map(l => l.slice(5))
      const missing = m.expect.filter(e => !fails.some(f => f.startsWith(e)))
      const caught = code !== 0 && missing.length === 0
      const passes = out.split(/\r?\n/).filter(l => l.startsWith('PASS ')).length
      let text = (caught ? 'CAUGHT' : 'MISSED') + ' ' + m.name + ' (' + m.why + '): exit ' + code + ', ' + passes + ' pass, ' + fails.length + ' fail' + (missing.length ? '; expected failures missing: ' + missing.join(' | ') : '')
      for (const f of fails) text += '\n    FAIL ' + f.slice(0, 160)
      if (err) text += '\n    stderr: ' + err.split(/\r?\n/).slice(0, 3).join(' / ')
      resolve({ m, text, bad: caught ? 0 : 1 })
    })
  })
}
;(async () => {
  // An empty list (LAST=0, a negative LAST) would otherwise report "all 0 mutants caught": a false pass.
  if (!mutants.length) { console.log('CONTROL ERROR: no mutants to run'); process.exit(2) }
  if (mutants.length > QUEUE_ABOVE && !turn.inTurn()) {
    const estimate = Math.ceil(mutants.length * SECS_PER_RUN / Math.min(WORKERS, EFFECTIVE_CAP) / 60)
    if (estimate > turn.MAX_MINUTES) { console.log('CONTROL ERROR: about ' + estimate + ' minutes on ' + WORKERS + ' worker(s), and a turn has at most ' + turn.MAX_MINUTES + ': raise WORKERS, or split the run with ONLY'); process.exit(2) }
    process.exitCode = await turn.runInTurn({
      script: __filename, args: process.argv.slice(2), wait: WAIT, scratch: SCRATCH,
      what: 'gas stub control, ' + mutants.length + ' mutants' + (process.env.CONTROL_REQUESTER ? ', for ' + process.env.CONTROL_REQUESTER : ''),
      minutes: Math.ceil(estimate * 1.5) + 5,
      pauses: true, // worker() waits for the author's game between two mutants
      verdict: /^CONTROL: (all \d+ mutants caught|\d+ mutant\(s\) not caught)$/m
    })
    return
  }
  turn.endWithStarter(() => { for (const p of running) p.kill() })
  console.log('control: ' + mutants.length + ' mutants on ' + WORKERS + ' workers')
  const results = new Array(mutants.length)
  let next = 0
  async function worker() { while (next < mutants.length) { const i = next++; await turn.whileGame(SCRATCH); results[i] = await runOne(mutants[i]) } }
  await Promise.all(Array.from({ length: WORKERS }, worker))
  let bad = 0
  for (const r of results) { console.log(r.text); bad += r.bad }
  const summary = bad ? 'CONTROL: ' + bad + ' mutant(s) not caught' : 'CONTROL: all ' + mutants.length + ' mutants caught'
  console.log(summary)
  process.exitCode = bad ? 1 : 0 // not process.exit: it can cut off the output above
})()
