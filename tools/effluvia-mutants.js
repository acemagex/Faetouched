#!/usr/bin/env node
// Effluvia's behaviour mutants: breaks one line of the mod at a time and expects its plain tests to notice, in the test
// class each mutant names. Most are for the engine, whose test replays recorded runs of the live script engine
// (prototypes/gases/traces/).
//
// The work is done in one copy of suite/, the traces and the pack's gas files in the system's temp folder. The clean copy runs first and must
// pass; each replacement must occur exactly once.
//
//   node tools/effluvia-mutants.js [--only <part of a name>] [--java <JDK folder>]
//
// About 6 s a mutant, one after another, on two Gradle workers.

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'effluvia/src/main/java/dev/acemagex/effluvia/';
const ENGINE = JAVA + 'engine/GasEngine.java';
const LEVEL = JAVA + 'engine/GasLevel.java';
const GAS = JAVA + 'engine/Gas.java';
const QUEUE = JAVA + 'engine/DueQueue.java';
const POS = JAVA + 'engine/Pos.java';
const CELLS = JAVA + 'engine/CellAccess.java';
const TABLE = JAVA + 'world/GasTable.java';
const READER = JAVA + 'data/DefinitionReader.java';
const VIEW = JAVA + 'data/JsonView.java';
const DEFS = JAVA + 'data/Definitions.java';
const PACK = 'minecraft/kubejs/data/faetouched/effluvia';
const REPLAY = 'TraceReplayTest';

const MUTANTS = [
  // The tick and the queue
  { name: 'one more update a tick', file: ENGINE, from: 'UPDATES_PER_TICK = 64', to: 'UPDATES_PER_TICK = 65', expect: REPLAY },
  { name: 'the first world always first', file: ENGINE, from: '(ticks + i) % levels.size()', to: '(long) i % levels.size()', expect: REPLAY },
  { name: 'pressure visits never reset', file: ENGINE, from: '        pressureVisits = 0;\n', to: '', expect: REPLAY },
  { name: 'a waiting cell queued twice', file: QUEUE, from: 'if (waiting.add(pos)) {', to: 'if (waiting.add(pos) || true) {', expect: REPLAY },
  { name: 'due a tick late', file: QUEUE, from: 'byTime.firstKey() <= now', to: 'byTime.firstKey() < now', expect: REPLAY },
  { name: 'pace', file: ENGINE, from: 'INTERVAL_SCALE = 3', to: 'INTERVAL_SCALE = 2', expect: REPLAY },
  // Ceiling, floor of the world, swaps
  { name: 'ceiling a cell higher', file: LEVEL, from: 'Pos.y(pos) >= ceilings[gas]', to: 'Pos.y(pos) > ceilings[gas]', expect: REPLAY },
  { name: 'ceiling takes all', file: ENGINE, from: 'move.moved = 1;', to: 'move.moved = layers;', expect: REPLAY },
  { name: 'dimension ceilings ignored', file: GAS, from: 'ceilings.getOrDefault(dimension, ceiling)', to: 'ceiling', expect: REPLAY },
  { name: 'no fall out of the world', file: ENGINE, from: 'level.isBelowWorld(Pos.y(p) - 1)', to: 'level.isBelowWorld(Pos.y(p))', expect: REPLAY },
  { name: 'rising gas passes the lighter', file: GAS, from: 'rising ? density < other.density', to: 'rising ? density > other.density', expect: REPLAY },
  { name: 'sinking gas passes the heavier', file: GAS, from: ': density > other.density', to: ': density < other.density', expect: REPLAY },
  { name: 'a swap wakes one end', file: ENGINE, from: '            level.wakeWide(ahead.pos(), due);\n', to: '', expect: REPLAY },
  // Ahead, diagonal, spread, flow
  { name: 'no drift share', file: ENGINE, from: 'Math.max(1, m.layers / 2)', to: 'm.layers', expect: REPLAY },
  { name: 'drift past a permeable run', file: ENGINE, from: ' && Pos.y(ahead.pos()) == Pos.y(m.from) + m.g.direction()', to: '', expect: REPLAY },
  { name: 'slips through a seam at an edge', file: ENGINE, from: '            if (open[s]) {', to: '            if (true) {', expect: REPLAY },
  { name: 'slips through a seam at a corner', file: ENGINE, from: 'if (open[s] || open[next]) {', to: 'if (true) {', expect: REPLAY },
  { name: 'a blocked diagonal ignored', file: ENGINE, from: 'if (isPassable(m, diagonal)) {', to: 'if (true) {', expect: REPLAY },
  { name: 'corners before edges', file: ENGINE, from: '        shuffle(edges);\n        shuffle(corners);', to: '        shuffle(corners);\n        shuffle(edges);', expect: REPLAY },
  { name: 'spread to a level side', file: ENGINE, from: '<= left - 2', to: '<= left - 1', expect: REPLAY },
  { name: 'the last layer never spreads', file: ENGINE, from: 'left >= 2 || m.level.hasRoomAhead(to.pos(), m.gas)', to: 'left >= 2', expect: REPLAY },
  { name: 'the last layer always spreads', file: ENGINE, from: 'left >= 2 || m.level.hasRoomAhead(to.pos(), m.gas)', to: 'true', expect: REPLAY },
  { name: 'flow reach', file: LEVEL, from: 'FLOW_REACH = 4', to: 'FLOW_REACH = 3', expect: REPLAY },
  { name: 'flow takes the last side found', file: ENGINE, from: '                    if (k < best) {', to: '                    if (true) {', expect: REPLAY },
  { name: 'flow stops at permeable blocks', file: ENGINE, from: '                if (cell == PERMEABLE) {\n                    continue;\n                }\n                final int room = GasLevel.room(cell, m.gas);\n                if (room < 0) {\n                    break;',
    to: '                final int room = GasLevel.room(cell, m.gas);\n                if (room < 0) {\n                    break;', expect: REPLAY },
  // Pressure
  { name: 'pressure reach', file: ENGINE, from: 'PRESSURE_REACH = 48', to: 'PRESSURE_REACH = 47', expect: REPLAY },
  { name: 'pressure visits a tick', file: ENGINE, from: 'PRESSURE_PER_TICK = 192', to: 'PRESSURE_PER_TICK = 240', expect: REPLAY },
  { name: 'pressure searches behind', file: ENGINE, from: 'if (dir * (Pos.y(at) - level) < 0 || seen.contains(at)) {', to: 'if (seen.contains(at)) {', expect: REPLAY },
  { name: 'pressure to its own level', file: ENGINE, from: 'dir * (Pos.y(at) - level) > 0) {', to: 'dir * (Pos.y(at) - level) >= 0) {', expect: REPLAY },
  { name: 'pressure enters a run backward', file: ENGINE, from: 'if (dir * Pos.DY[a] < 0) {', to: 'if (false) {', expect: REPLAY },
  { name: 'a run costs no visits', file: ENGINE, from: '                        visits++;\n                        at =', to: '                        at =', expect: REPLAY },
  { name: 'the pushed cloud sleeps on', file: ENGINE, from: '                    m.pushed = through;\n', to: '', expect: REPLAY },
  // Permeable runs and waking
  { name: 'permeable run length', file: LEVEL, from: 'if (n == PERMEABLE_MAX) {', to: 'if (n == PERMEABLE_MAX - 1) {', expect: REPLAY },
  { name: 'no wake past a run', file: LEVEL, from: '        wakeAround(pos, due);\n        wakeBeside(pos, due);\n', to: '        wakeAround(pos, due);\n', expect: REPLAY },
  { name: 'filled cells wake nobody', file: ENGINE, from: '            m.level.wakeBeside(m.filled.getLong(i), due);\n', to: '', expect: REPLAY },
  { name: 'no wake along the sides', file: LEVEL, from: 'for (int k = 2; k <= FLOW_REACH; k++) {', to: 'for (int k = 2; k < FLOW_REACH; k++) {', expect: REPLAY },
  { name: 'no wake three away', file: LEVEL, from: 'for (int k = 2; k <= 3; k++) {', to: 'for (int k = 2; k <= 2; k++) {', expect: REPLAY },
  // Gas in and out
  { name: 'gas put in sleeps', file: LEVEL, from: '        queue.add(pos, now + 1);\n        return layers - fits;', to: '        return layers - fits;', expect: REPLAY },
  { name: 'spill to the sides first', file: LEVEL, from: 'gases.get(gas).direction(), 0), gas, left, now);\n        for', to: '-gases.get(gas).direction(), 0), gas, left, now);\n        for', expect: REPLAY },
  { name: 'taking wakes nobody', file: LEVEL, from: '        wakeAround(pos, now + 1);\n        return taken;', to: '        return taken;', expect: REPLAY },
  { name: 'poured layers', file: LEVEL, from: 'LAYER_MB = 125', to: 'LAYER_MB = 120', expect: REPLAY },
  { name: 'refused gas is lost', file: LEVEL, from: 'one.getIntValue() - placed * LAYER_MB', to: 'one.getIntValue() - layers * LAYER_MB', expect: REPLAY },
  { name: 'a hold never ends', file: LEVEL, from: '        return until > now;', to: '        return until != NEVER;', expect: REPLAY },
  { name: 'holds ignored', file: LEVEL, from: '        return until > now;', to: '        return false;', expect: REPLAY },
  { name: 'a held cell never settles', file: ENGINE, from: '                if (settles && layers == MAX_LAYERS) {\n                    level.layStill(p, gas, now);\n                }\n                return;\n            }\n            final Seen', to: '                return;\n            }\n            final Seen', expect: REPLAY },
  { name: 'pouring less than nothing', file: LEVEL, from: 'if (mb > 0) {', to: 'if (true) {', expect: 'GasLevelTest' },
  { name: 'a blocked pipe end runs over', file: LEVEL, from: '(int) Math.min(Integer.MAX_VALUE, (long) had + more)', to: 'had + more', expect: 'GasLevelTest' },
  { name: 'waking air', file: LEVEL, from: '        if (read(pos) >= 0) {', to: '        if (true) {', expect: 'GasLevelTest' },
  { name: 'a release that keeps the hold', file: LEVEL, from: '        heldUntil.remove(Pos.of(x, y, z));\n', to: '', expect: 'GasLevelTest' },
  // Settling
  // (Settling a tick early cannot be told apart: a still cell is only looked at when its time is up.)
  { name: 'settles late', file: LEVEL, from: 'return false;\n        }\n        stillSince.remove(pos);', to: 'return false;\n        }\n        if (now == since + gases.get(gas).settleAfter()) return false;\n        stillSince.remove(pos);', expect: REPLAY },
  { name: 'settles in an ultrawarm world', file: LEVEL, from: 'this.settling = !ultraWarm;', to: 'this.settling = true;', expect: REPLAY },
  { name: 'a changed cell keeps its still time', file: LEVEL, from: '        stillSince.remove(pos);\n        return set(', to: '        return set(', expect: REPLAY },
  { name: 'a settled cell wakes nobody', file: LEVEL, from: '        wakeWide(pos, now + 1);\n        return true;', to: '        return true;', expect: REPLAY },
  // Places, cells, faces, the table
  { name: 'z loses its sign', file: POS, from: 'pos << 26 >> 38', to: 'pos << 26 >>> 38', expect: 'PosTest' },
  { name: 'a cell code eight wide', file: CELLS, from: 'return gas << 4 | layers;', to: 'return gas << 3 | layers;', expect: 'CellAccessTest' },
  { name: 'a cell of no layers', file: CELLS, from: 'gas < 0 || layers < 1', to: 'gas < 0 || layers < 0', expect: 'CellAccessTest' },
  { name: 'equal sides both drawn', file: JAVA + 'cloud/CloudFaces.java', from: 'return other >= own;', to: 'return other > own;', expect: 'CloudFacesTest' },
  { name: 'a due time saved wrong', file: TABLE, from: 'Arrays.stream(s.due())', to: 'Arrays.stream(s.due()).map(d -> d + 1)', expect: 'GasTableTest' },
  { name: 'a table keeps the caller\'s array', file: TABLE, from: 'due.clone()', to: 'due', expect: 'GasTableTest' },
  { name: 'a missing cell due at 0', file: TABLE, from: 'return i < 0 ? otherwise : due[i];', to: 'return i < 0 ? 0 : due[i];', expect: 'GasTableTest' },
  { name: 'a cell listed twice', file: TABLE, from: 's.cells[i - 1] >= s.cells[i]', to: 's.cells[i - 1] > s.cells[i]', expect: 'GasTableTest' },
  { name: 'cells sharing a number', file: TABLE, from: '(z & 15) << 4', to: '(z & 7) << 4', expect: 'GasTableTest' },
  // The data files
  { name: "names held by a refused file", file: READER, from: "                out.add(one);\n                taken.putAll(wanted);\n            } else {", to: "                out.add(one);\n                taken.putAll(wanted);\n            } else {\n                taken.putAll(wanted);", expect: 'BadFilesTest' },
  { name: "a second fault for one bad density", file: READER, from: "final boolean told = faults.size() == before;", to: "final boolean told = true;", expect: 'BadFilesTest' },
  { name: "a fluid with no block", file: READER, from: "!game.stands(id)", to: "false", expect: 'BadFilesTest' },
  { name: "bleached into air", file: READER, from: "game.air(to)", to: "false", expect: 'BadFilesTest' },
  { name: "a state no block has", file: READER, from: "!game.hasState(ref, k, value)", to: "false", expect: 'BadFilesTest' },
  { name: "a state asked of a tag", file: READER, from: "!ref.isEmpty() && !ref.startsWith(\"#\") && game", to: "!ref.isEmpty() && game", expect: 'BadFilesTest' },
  { name: "more spent than the faces hold", file: READER, from: "LAYERS * read", to: "LAYERS * FACES.size()", expect: 'BadFilesTest' },
  { name: "seconds and level swapped", file: READER, from: "v.whole(\"seconds\", 1, MANY), v.whole(\"amplifier\", 0, 255, 0)", to: "v.whole(\"amplifier\", 0, 255, 0), v.whole(\"seconds\", 1, MANY)", expect: 'PackFilesTest' },
  { name: "a state number as it was written", file: VIEW, from: "p.isNumber() ? Long.toString(p.getAsLong()) : p.getAsString()", to: "p.getAsString()", expect: 'BadFilesTest' },
  { name: "half a state", file: VIEW, from: " || p.isNumber() && p.getAsDouble() != Math.rint(p.getAsDouble())", to: "", expect: 'BadFilesTest' },
  { name: "a fault that leaves the file in", file: READER, from: "            if (faults.isEmpty()) {\n                out.add(one);", to: "            if (one != null) {\n                out.add(one);", expect: 'BadFilesTest' },
  { name: "a file of any format", file: READER, from: ".error().ifPresent(x -> faults.add(x.message()))", to: ".error().ifPresent(x -> { })", expect: 'BadFilesTest' },
  { name: "keys nobody knows", file: VIEW, from: "            if (!asked.contains(k)) {", to: "            if (false) {", expect: 'BadFilesTest' },
  { name: "two gases in one block", file: READER, from: "taken.putAll(wanted);", to: "", expect: 'BadFilesTest' },
  { name: "a gas against its cloud", file: READER, from: "told && is != Cloud.FOREIGN && rising", to: "false && rising", expect: 'BadFilesTest' },
  { name: "a sinking gas that drifts as a rising one", file: READER, from: "rising ? Gas.DRIFT_RISING : Gas.DRIFT_SINKING", to: "Gas.DRIFT_RISING", expect: 'PackFilesTest' },
  { name: "no ceiling for the top", file: READER, from: "? Gas.WORLD_TOP :", to: "? Gas.NO_CEILING :", expect: 'PackFilesTest' },
  { name: "ceilings lost", file: READER, from: "ceilings == null ? Map.of() : ceilings", to: "Map.of()", expect: 'PackFilesTest' },
  { name: "settling lost", file: READER, from: "settles == null ? 0 : settles.after", to: "0", expect: 'PackFilesTest' },
  { name: "a rule with nothing to meet", file: READER, from: "!v.has(\"with\") && !v.has(\"when\")", to: "false", expect: 'BadFilesTest' },
  { name: "all of it is one layer", file: READER, from: "all ? Reaction.ALL :", to: "all ? 1 :", expect: 'PackFilesTest' },
  { name: "gas for nothing", file: READER, from: "consume == 0 && (result == null", to: "false && (result == null", expect: 'BadFilesTest' },
  { name: "a block in half a cell", file: READER, from: "when !b.atPartner() && !emptied", to: "when !b.atPartner() && !emptied && consume > LAYERS", expect: 'BadFilesTest' },
  { name: "a block result on a gas", file: READER, from: "changesPartner && (with.isEmpty() || !noGas)", to: "false", expect: 'BadFilesTest' },
  { name: "the ultrawarm rule lost", file: READER, from: "v.flag(\"skip_ultrawarm\")", to: "v.flag(\"skip_ultrawarm\") && false", expect: 'PackFilesTest' },
  { name: "a source that need not be one", file: READER, from: "v.flag(\"source\")", to: "v.flag(\"source\") && false", expect: 'PackFilesTest' },
  { name: "a flip forgotten", file: READER, from: "new Reaction.MakeGas(gasNamed(v, \"gas\"), layers, 0, atPartner, flip)", to: "new Reaction.MakeGas(gasNamed(v, \"gas\"), layers, 0, atPartner, false)", expect: 'PackFilesTest' },
  { name: "every blast breaks blocks", file: READER, from: "v.flag(\"fire\"), v.flag(\"breaks_blocks\")", to: "v.flag(\"fire\"), v.flag(\"breaks_blocks\") || true", expect: 'PackFilesTest' },
  { name: "dear conditions first", file: READER, from: "Comparator.comparingInt(c -> c.cost)", to: "Comparator.comparingInt(c -> -c.cost)", expect: 'BadFilesTest' },
  { name: "a gas that is not there", file: READER, from: "!id.isEmpty() && !gases.containsKey(id)", to: "false", expect: 'BadFilesTest' },
  { name: "names nobody has", file: READER, from: "!id.isEmpty() && !game.has(kind, id)", to: "false", expect: 'BadFilesTest' },
  { name: "equal orders in silence", file: READER, from: "sorted.get(i).getValue().equals(sorted.get(i - 1).getValue())", to: "false", expect: 'BadFilesTest' },
  { name: "a foreign cloud in silence", file: READER, from: "            foreign.add(id);\n", to: "", expect: 'BadFilesTest' },
  { name: "rules by name", file: DEFS, from: "Comparator.comparingInt(Reaction::order).thenComparing(Reaction::id)", to: "Comparator.comparing(Reaction::id)", expect: 'PackFilesTest' },
  { name: "bleaches by name", file: DEFS, from: "Comparator.comparingInt(Bleach::order).thenComparing(Bleach::id)", to: "Comparator.comparing(Bleach::id)", expect: 'PackFilesTest' },
  { name: "numbers of any size", file: VIEW, from: "p.getAsDouble() == Math.rint(p.getAsDouble()) && p.getAsDouble() >= min && p.getAsDouble() <= max", to: "p.getAsDouble() == Math.rint(p.getAsDouble())", expect: 'BadFilesTest' },
  { name: "an id said twice", file: VIEW, from: "            if (!id.isEmpty() && out.contains(id)) {", to: "            if (false) {", expect: 'BadFilesTest' }
];

function run(suite, java) {
  const args = [':effluvia:test', '--max-workers=2', '--console=plain'];
  const opts = { cwd: suite, encoding: 'utf8', env: { ...process.env, JAVA_HOME: java } };
  const r = withBuildSlot('effluvia mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[path.join(suite, 'gradlew.bat'), ...mark, ...args].map((x) => `"${x}"`).join(' ')}"`], { ...opts, windowsVerbatimArguments: true })
    : spawnSync('sh', ['gradlew', ...mark, ...args], opts), { keep: true, minutes: PIECE_MINUTES });
  return { ok: r.status === 0, out: `${r.stdout || ''}${r.stderr || ''}${r.error ? r.error.message : ''}${r.timedOut ? '\nit ran past its time limit' : ''}` };
}

function main() {
  const args = process.argv.slice(2);
  const opt = (name) => { const i = args.indexOf(name); return i < 0 ? null : args[i + 1]; };
  const chosen = MUTANTS.filter((m) => !opt('--only') || m.name.includes(opt('--only')));
  if (!chosen.length) throw new Error('no mutant has that in its name');
  const java = findJdk(opt('--java') || undefined).home;
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'effluvia-mutants-'));
  const suite = path.join(tmp, 'suite');
  let bad = 0;
  try {
    const skip = new Set(['build', '.gradle', 'run']);
    fs.cpSync(path.join(ROOT, 'suite'), suite, { recursive: true, filter: (f) => !skip.has(path.basename(f)) });
    fs.cpSync(path.join(ROOT, 'prototypes/gases/traces/data'), path.join(tmp, 'prototypes/gases/traces/data'), { recursive: true });
    fs.cpSync(path.join(ROOT, PACK), path.join(tmp, PACK), { recursive: true });
    const clean = run(suite, java);
    if (!clean.ok) throw new Error(`the clean copy fails:\n${clean.out.slice(-2000)}`);
    console.log('ok    the clean copy passes');
    for (const m of chosen) {
      const f = path.join(suite, m.file);
      const text = fs.readFileSync(f, 'utf8');
      const times = text.split(m.from).length - 1;
      if (times !== 1) { bad++; console.log(`BAD   ${m.name}: its text occurs ${times} times`); continue; }
      fs.writeFileSync(f, text.split(m.from).join(m.to));
      const r = run(suite, java);
      fs.writeFileSync(f, text);
      const failed = [...new Set([...r.out.matchAll(/^(\w+) > .*FAILED/gm)].map((x) => x[1]))];
      const right = !r.ok && failed.includes(m.expect);
      if (!right) bad++;
      console.log(right ? `ok    ${m.name}: ${(r.out.match(/(\d+) tests completed, (\d+) failed/) || [r.out])[0]}`
        : `BAD   ${m.name}: ${r.ok ? 'no test noticed' : failed.length ? `failed in ${failed.join(', ')}` : r.out.slice(-600)}`);
    }
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true, maxRetries: 5, retryDelay: 500 });
  }
  console.log(bad ? `${bad} of ${chosen.length} wrong` : `all ${chosen.length} mutants were noticed`);
  return bad ? 1 : 0;
}

if (require.main === module) {
  try { process.exitCode = main(); } catch (e) { console.error(`effluvia-mutants: ${e.message}`); process.exitCode = e.exit || 2; }
}
