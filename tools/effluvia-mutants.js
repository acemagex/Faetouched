#!/usr/bin/env node
// Effluvia's behaviour mutants: breaks one line of the mod at a time and expects its plain tests to notice, in the test
// class each mutant names. Most are for the engine, whose test replays recorded runs of the live script engine
// (prototypes/gases/traces/).
//
// The work is done in one copy of suite/, the traces and the pack's gas files in the system's temp folder. The clean copy runs first and must
// pass; each replacement must occur exactly once.
//
//   node tools/effluvia-mutants.js [--only <part of a name>[,<another>]] [--from <part of a name>] [--part <n>/<of>] [--java <JDK folder>]
//
// --from starts at the first mutant with that in its name, to go on after a run that stopped. --part runs every n-th one
// of those chosen (tools/parts.js), so that several machines or runs share the list.
//
// About 6 s a mutant, one after another, on two Gradle workers. A build slot is kept for a batch of them, about as long as
// one ordinary build, and then given up: queueing for each one took minutes apiece while other sessions were building.

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { ofPart } = require('./parts.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'effluvia/src/main/java/dev/acemagex/effluvia/';
const ENGINE = JAVA + 'engine/GasEngine.java';
const LEVEL = JAVA + 'engine/GasLevel.java';
const COLLECTING = JAVA + 'engine/Collecting.java';
const READING = JAVA + 'engine/Reading.java';
const SIGHT = JAVA + 'engine/Sight.java';
const REACT = JAVA + 'engine/Reactions.java';
const RULE = JAVA + 'engine/Rule.java';
const RULES = JAVA + 'engine/Rules.java';
const GAS = JAVA + 'engine/Gas.java';
const QUEUE = JAVA + 'engine/DueQueue.java';
const POS = JAVA + 'engine/Pos.java';
const CELLS = JAVA + 'engine/CellAccess.java';
const TABLE = JAVA + 'world/GasTable.java';
const GRADES = JAVA + 'world/GradeTable.java';
const READER = JAVA + 'data/DefinitionReader.java';
const VIEW = JAVA + 'data/JsonView.java';
const DEFS = JAVA + 'data/Definitions.java';
const REACTION = JAVA + 'data/Reaction.java';
const PLAN = JAVA + 'rig/RigPlan.java';
const FILES = JAVA + 'data/FileText.java';
const GASPAGE = JAVA + 'guide/GasPage.java';
const PAGE = JAVA + 'guide/ReactionPage.java';
const NOTES = JAVA + 'guide/Notes.java';
const PAGES = 'PagesTest';
const PACK = 'minecraft/kubejs/data/faetouched/effluvia';
const REPLAY = 'TraceReplayTest';
const OTHER = 'ReactionsTest';

const MUTANTS = [
  // The tick and the queue
  { name: 'one more update a tick', file: ENGINE, from: 'UPDATES_PER_TICK = 64', to: 'UPDATES_PER_TICK = 65', expect: REPLAY },
  { name: 'the first world always first', file: ENGINE, from: '(ticks + i) % levels.size()', to: '(long) i % levels.size()', expect: REPLAY },
  { name: 'pressure visits never reset', file: ENGINE, from: '        pressureVisits = 0;\n', to: '', expect: REPLAY },
  { name: 'a waiting cell queued twice', file: QUEUE, from: 'if (cells.containsKey(pos)) {', to: 'if (false) {', expect: REPLAY },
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
  { name: 'spill to the sides first', file: LEVEL, from: 'cells.add(Pos.offset(pos, 0, gases.get(gas).direction(), 0));', to: 'cells.add(Pos.offset(pos, 0, -gases.get(gas).direction(), 0));', expect: REPLAY },
  { name: 'taking wakes nobody', file: LEVEL, from: '        wakeAround(pos, now + 1);\n        return taken;', to: '        return taken;', expect: REPLAY },
  { name: 'poured layers', file: LEVEL, from: 'LAYER_MB = 125', to: 'LAYER_MB = 120', expect: REPLAY },
  { name: 'refused gas is lost', file: LEVEL, from: 'at.addTo(gas, -placed * LAYER_MB)', to: 'at.addTo(gas, -layers * LAYER_MB)', expect: REPLAY },
  { name: 'a hold never ends', file: LEVEL, from: '        return until > now;', to: '        return until != NEVER;', expect: REPLAY },
  { name: 'holds ignored', file: LEVEL, from: '        return until > now;', to: '        return false;', expect: REPLAY },
  { name: 'a held cell never settles', file: ENGINE, from: '                rest(move, settles, out, now);\n                return;\n            }\n            // Nothing', to: '                return;\n            }\n            // Nothing', expect: REPLAY },
  { name: 'pouring less than nothing', file: LEVEL, from: 'if (mb > 0) {', to: 'if (true) {', expect: 'GasLevelTest' },
  { name: 'a blocked pipe end runs over', file: LEVEL, from: '(int) Math.min(Integer.MAX_VALUE, (long) had + more)', to: 'had + more', expect: 'GasLevelTest' },
  { name: 'waking air', file: LEVEL, from: '        if (read(pos) >= 0) {', to: '        if (true) {', expect: 'GasLevelTest' },
  { name: 'a release that keeps the hold', file: LEVEL, from: '        heldUntil.remove(Pos.of(x, y, z));\n', to: '', expect: 'GasLevelTest' },
  // Settling
  // (Settling a tick early cannot be told apart: a still cell is only looked at when its time is up.)
  { name: 'settles late', file: LEVEL, from: 'return false;\n        }\n        stillSince.remove(pos);', to: 'return false;\n        }\n        if (now == since + gases.get(gas).settleAfter()) return false;\n        stillSince.remove(pos);', expect: REPLAY },
  { name: 'settles in an ultrawarm world', file: LEVEL, from: 'return !ultraWarm && gases', to: 'return gases', expect: REPLAY },
  { name: 'a changed cell keeps its still time', file: LEVEL, from: '        stillSince.remove(pos);\n        final Object before', to: '        final Object before', expect: REPLAY },
  { name: 'a settled cell wakes nobody', file: LEVEL, from: '        wakeWide(pos, now + 1);\n        vibrate(pos', to: '        vibrate(pos', expect: REPLAY },
  // Reactions
  { name: "three explosions a tick", file: REACT, from: "IGNITIONS_PER_TICK = 2", to: "IGNITIONS_PER_TICK = 3", expect: REPLAY },
  { name: "explosions never counted anew", file: ENGINE, from: "        reactions.newTick();\n", to: "", expect: REPLAY },
  { name: "a missed chance tried again sooner", file: REACT, from: "RETRY = 10", to: "RETRY = 9", expect: REPLAY },
  { name: "a missed chance forgotten", file: REACT, from: "return missed ? Outcome.MISSED : Outcome.NOTHING;", to: "return Outcome.NOTHING;", expect: REPLAY },
  { name: "a missed chance ends the update", file: REACT, from: "                missed = true;\n                continue;", to: "                return Outcome.MISSED;", expect: REPLAY },
  { name: "a certain rule rolls", file: REACT, from: "def.chance() < 1 && random", to: "random", expect: REPLAY },
  { name: "fewest layers ignored", file: REACT, from: "layers < def.minLayers() ? null", to: "layers < 1 ? null", expect: REPLAY },
  { name: "fewest layers ignored from the partner", file: REACT, from: " && CellAccess.layersOf(cell) >= r.def().minLayers()", to: "", expect: REPLAY },
  { name: "the ultrawarm rule ignored", file: REACT, from: "def.skipUltrawarm() && level.ultraWarm", to: "false", expect: REPLAY },
  { name: "conditions ignored", file: REACT, from: "if (site != null && !here.holds(def.when())) {", to: "if (false) {", expect: REPLAY },
  { name: "one condition is enough", file: REACT, from: "                if ((holding & bit) == 0) {\n                    return false;", to: "                if ((holding & bit) != 0) {\n                    return true;", expect: REPLAY },
  { name: "conditions read at the partner", file: REACT, from: "new Weather(level, n).holds", to: "new Weather(level, p).holds", expect: OTHER },
  { name: "a pair tried from one side", file: RULES, from: "                    rules.byGas.get(partner).add(new Listed(rule, true));\n", to: "", expect: REPLAY },
  { name: "a cell without fire goes off", file: DEFS, from: " && r.burst() instanceof Reaction.Explosion", to: "", expect: REPLAY },
  { name: "the last explosion rule of a gas", file: DEFS, from: "r.burst() instanceof Reaction.Explosion).findFirst()", to: "r.burst() instanceof Reaction.Explosion).reduce((a, b) -> b)", expect: OTHER },
  { name: "a rule of another gas set off", file: DEFS, from: "r.gas().equals(gas) && r.burst()", to: "r.burst()", expect: PAGES },
  { name: "a blast does not prime", file: LEVEL, from: "                spared.add(pos);\n                prime(pos, now);\n", to: "                spared.add(pos);\n", expect: REPLAY },
  { name: "primed gas is blown away", file: LEVEL, from: "                spared.add(pos);\n", to: "", expect: REPLAY },
  { name: "a blast wakes nobody", file: LEVEL, from: "        if (seen.add(pos)) {", to: "        if (false) {", expect: REPLAY },
  { name: "a blast wakes nobody below its sides", file: LEVEL, from: "                wakeOnce(Pos.offset(Pos.side(pos, s), 0, -1, 0), seen, now);\n", to: "", expect: OTHER },
  { name: "over the limit, forgotten", file: ENGINE, from: "                level.prime(p, now + 1);\n", to: "", expect: REPLAY },
  { name: "a primed mark that stays", file: ENGINE, from: "            level.takePrimed(p);\n            return;", to: "            return;", expect: OTHER },
  { name: "reactions at the ceiling only", file: ENGINE, from: "if (out == Outcome.WAITS || out == Outcome.FIRED) {", to: "if (out == Outcome.WAITS) {", expect: REPLAY },
  { name: "all is one layer", file: RULE, from: "def.consume() == Reaction.ALL ? layers :", to: "def.consume() == Reaction.ALL ? 1 :", expect: REPLAY },
  { name: "a ratio rounded up", file: RULE, from: "Math.floor", to: "Math.ceil", expect: REPLAY },
  { name: "the partner loses nothing", file: REACT, from: "s.partnerCell >= 0 && def.consumeOther() > 0", to: "false", expect: REPLAY },
  { name: "more than a cell holds is lost", file: REACT, from: "            made -= inCell;\n", to: "            made = 0;\n", expect: REPLAY },
  { name: "a full partner never flips the cell", file: REACT, from: "|| g.flip() ||", to: "||", expect: REPLAY },
  { name: "a full partner that counts", file: REACT, from: "return !(r.def().result()", to: "return true || !(r.def().result()", expect: OTHER },
  { name: "the emptied cell is no room", file: REACT, from: "            room += r.product() == r.gas() ? s.layers : MAX_LAYERS;\n", to: "", expect: OTHER },
  { name: "the emptied cell is counted twice", file: REACT, from: "r.product() == r.gas() ? s.layers : MAX_LAYERS", to: "MAX_LAYERS", expect: OTHER },
  { name: "a blast needs room for the product", file: REACT, from: "made > 0 && s.partnerCell >= 0 &&", to: "made > 0 &&", expect: OTHER },
  { name: "a stronger blast than allowed", file: REACT, from: "Math.min(e.maxPower(), e.powerPerLayer() * taken)", to: "e.powerPerLayer() * taken", expect: OTHER },
  { name: "a firing wakes nobody", file: REACT, from: "        level.wakeWide(s.cell, due);\n        if (partnerChanged) {", to: "        if (partnerChanged) {", expect: REPLAY },
  { name: "the partner's neighbours sleep on", file: REACT, from: "            level.wakeWide(s.partner, due);\n", to: "", expect: REPLAY },
  { name: "no bleaching", file: REACT, from: "out == Outcome.FIRED && def.bleachRadius() > 0", to: "false", expect: REPLAY },
  { name: "gas used up for a refused block", file: REACT, from: "        if (left < s.layers) {\n            level.write(s.cell, r.gas(), s.layers", to: "        if (left < 0) {\n            level.write(s.cell, r.gas(), s.layers", expect: OTHER },
  { name: "gas used up for what cannot be put", file: REACT, from: "!level.around.canPut(x, y, z, result) || ", to: "", expect: OTHER },
  { name: "an explosion heard twice", file: RULE, from: "if (r.burst() instanceof Reaction.Explosion) {", to: "if (false) {", expect: REPLAY },
  { name: "a chosen vibration ignored", file: RULE, from: "if (r.vibration() != null) {", to: "if (false) {", expect: OTHER },
  { name: "a fluid heard as a block", file: RULE, from: "when !f.atPartner() -> FLUID_PLACED", to: "when !f.atPartner() -> BLOCK_CHANGED", expect: OTHER },
  { name: "settling unheard", file: LEVEL, from: "        vibrate(pos, Rule.FLUID_PLACED);\n", to: "", expect: REPLAY },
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
  { name: "an id said twice", file: VIEW, from: "            if (!id.isEmpty() && out.contains(id)) {", to: "            if (false) {", expect: 'BadFilesTest' },

  // The test rig
  { name: "a rig with two partners", file: READER, from: "if (named.size() > 1) {", to: "if (false) {", expect: 'BadFilesTest' },
  { name: "a rig partner nobody asks for", file: READER, from: "} else if (alone) {\n            Stream.of(\"gas\"", to: "} else if (false) {\n            Stream.of(\"gas\"", expect: 'BadFilesTest' },
  { name: "a rig state of no block", file: READER, from: "if (v.has(pair[0]) && !v.has(pair[1])) {", to: "if (false) {", expect: 'BadFilesTest' },
  { name: "a rig state no block has", file: READER, from: "                hasState(v, \"state\", b.ref(), b.state());\n                yield b;", to: "                yield b;", expect: 'BadFilesTest' },
  { name: "a stilled cell still waits", file: LEVEL, from: "        queue.drop(pos);\n        stillSince.remove(pos);\n", to: "        stillSince.remove(pos);\n", expect: 'GasLevelTest' },
  { name: "a stilled cell still held", file: LEVEL, from: "        heldUntil.remove(pos);\n        primed.remove(pos);\n        poured.remove(pos);\n    }\n\n    // --- Grades", to: "        primed.remove(pos);\n        poured.remove(pos);\n    }\n\n    // --- Grades", expect: 'GasLevelTest' },
  { name: "a stilled cell still poured into", file: LEVEL, from: "        poured.remove(pos);\n    }\n\n    // --- Grades", to: "    }\n\n    // --- Grades", expect: 'GasLevelTest' },
  { name: "settling gas laid full", file: PLAN, from: "g.motion().settles() ? SHORT : FULL", to: "FULL", expect: 'RigPlanTest' },
  { name: "gas and partner side by side", file: PLAN, from: "final int y = up ? i : i + 1;", to: "final int y = i;", expect: 'RigPlanTest' },
  { name: "gas that fades by day under clear glass", file: PLAN, from: "c.roof = Chamber.SHADE", to: "c.reach = 0", expect: 'RigPlanTest' },
  { name: "gases side by side that never meet", file: PLAN, from: "final int hole = rises ? 0 : 1;", to: "final int hole = rises ? 1 : 0;", expect: 'RigPlanTest' },
  { name: "a settling partner laid full", file: PLAN, from: "r.rig() == null || r.rig().layers() == 0", to: "false", expect: 'RigPlanTest' },
  { name: "blasts among the rest", file: PLAN, from: "blast || blastBefore ? blastGap", to: "false ? blastGap", expect: 'RigPlanTest' },
  { name: "the heavier gas below", file: PLAN, from: "a.motion().density() <= b.motion().density()", to: "a.motion().density() > b.motion().density()", expect: 'RigPlanTest' },

  // The queue by chunk, saving it, and a data load
  { name: 'what waits is not set aside', file: QUEUE, from: 'cells != null && !aside.contains(chunk) && ', to: 'cells != null && ', expect: 'DueQueueTest' },
  { name: 'a place in the line never checked', file: QUEUE, from: ' && cells.get(pos) == due', to: '', expect: 'DueQueueTest' },
  { name: 'brought back overdue', file: QUEUE, from: 'Math.max(cell.getLongValue(), now)', to: 'cell.getLongValue()', expect: 'DueQueueTest' },
  { name: 'brought back in another age', file: QUEUE, from: ', now + MOST_AHEAD)', to: ', Long.MAX_VALUE)', expect: 'DueQueueTest' },
  { name: 'a restored cell goes on at once', file: QUEUE, from: '        note(chunk, pos, due);\n        setAside(chunk);', to: '        note(chunk, pos, due);\n        line(pos, due);', expect: 'DueQueueTest' },
  { name: 'a restored cell counts as a change', file: QUEUE, from: '        note(chunk, pos, due);\n        setAside(chunk);', to: '        note(chunk, pos, due);\n        changed.add(chunk);\n        setAside(chunk);', expect: 'DueQueueTest' },
  { name: 'a wake that changes nothing', file: QUEUE, from: '            changed.add(chunk);\n            line', to: '            line', expect: 'DueQueueTest' },
  { name: 'a cell taken changes nothing', file: QUEUE, from: '        size--;\n        changed.add(chunk);', to: '        size--;', expect: 'DueQueueTest' },
  { name: 'an empty chunk kept', file: QUEUE, from: '        if (cells.isEmpty()) {', to: '        if (false) {', expect: 'DueQueueTest' },
  { name: 'a forgotten chunk still counted', file: QUEUE, from: '        size -= cells(chunk).size();\n', to: '', expect: 'DueQueueTest' },
  { name: 'a forgotten chunk still set aside', file: QUEUE, from: '        byChunk.remove(chunk);\n        aside.remove(chunk);', to: '        byChunk.remove(chunk);', expect: 'DueQueueTest' },
  { name: 'a forgotten chunk still to be saved', file: QUEUE, from: '        aside.remove(chunk);\n        changed.remove(chunk);', to: '        aside.remove(chunk);', expect: 'DueQueueTest' },
  { name: 'chunks that do not tick go on', file: LEVEL, from: '                queue.setAside(chunk);', to: '                continue;', expect: 'GasLevelTest' },
  { name: 'chunks that tick again stay away', file: LEVEL, from: '                queue.bringBack(chunk, now);', to: '                continue;', expect: 'GasLevelTest' },
  { name: 'new rules forget the queue', file: LEVEL, from: 'this.queue = before.queue;', to: 'this.queue = new DueQueue();', expect: 'GasLevelTest' },
  { name: 'new rules forget what is held', file: LEVEL, from: 'this.heldUntil = before.heldUntil;', to: 'this.heldUntil = new Long2LongOpenHashMap();', expect: 'GasLevelTest' },
  { name: 'new rules forget what lies still', file: LEVEL, from: '        this.stillSince = before.stillSince;', to: '        this.stillSince = new Long2LongOpenHashMap();\n        stillSince.defaultReturnValue(NEVER);', expect: 'GasLevelTest' },
  { name: 'new rules forget what is alight', file: LEVEL, from: 'this.primed = before.primed;', to: 'this.primed = new LongOpenHashSet();', expect: 'GasLevelTest' },
  { name: 'poured gas by its old number', file: LEVEL, from: 'rules.gasNamed(before.gases.get(e.getIntKey()).key())', to: 'e.getIntKey()', expect: 'GasLevelTest' },
  { name: 'an unloaded chunk still lies still', file: LEVEL, from: '            stillSince.remove(pos);\n            primed', to: '            primed', expect: 'GasLevelTest' },
  { name: 'an unloaded chunk still alight', file: LEVEL, from: '            primed.remove(pos);\n        }\n        heldUntil', to: '        }\n        heldUntil', expect: 'GasLevelTest' },
  { name: 'an unloaded chunk still waits', file: LEVEL, from: '        queue.forget(chunk);\n', to: '', expect: 'GasLevelTest' },
  { name: 'an unloaded chunk still held', file: LEVEL, from: '        heldUntil.keySet().removeIf((final long pos) -> Pos.chunk(pos) == chunk);\n', to: '', expect: 'GasLevelTest' },
  { name: 'closed cells: gas taken where it moved on', file: LEVEL, from: 'claimed.contains(pos) ? 0 : Math.min(had, layers)', to: 'Math.min(had, layers)', expect: 'GasLevelTest' },
  { name: 'closed cells: gas put where it is written over', file: LEVEL, from: 'claimed.contains(pos) ? 0 : room(cell, gas)', to: 'room(cell, gas)', expect: 'GasLevelTest' },
  { name: 'closed cells: never opened again', file: ENGINE, from: '                level.letGo();\n', to: '', expect: 'GasLevelTest' },
  { name: 'closed cells: open too late', file: ENGINE, from: '        m.level.letGo();\n', to: '', expect: 'GasLevelTest' },
  { name: 'closed cells: one of two that trade places', file: ENGINE, from: '        level.claim(ahead.pos());\n', to: '', expect: 'GasLevelTest' },
  { name: 'closed cells: what lay ahead before the drift', file: ENGINE, from: 'm.moved > 0 ? m.level.read(ahead.pos()) : ahead.cell()', to: 'ahead.cell()', expect: 'GasLevelTest' },
  { name: 'closed cells: the one that moves left open', file: ENGINE, from: '            level.claim(p);\n', to: '', expect: 'GasLevelTest' },
  { name: 'closed cells: a partner left open', file: REACT, from: '            level.claim(s.partner);\n', to: '', expect: 'ReactionsTest' },
  { name: 'closed cells: closed to what the reaction makes', file: REACT, from: '        level.letGo();\n        if (made > 0) {', to: '        if (made > 0) {', expect: 'ReactionsTest' },
  { name: 'closed cells: a partner closed in its own last write', file: REACT, from: 'if (!atPartner) {\n            level.letGo();', to: 'if (made < 0) {\n            level.letGo();', expect: 'ReactionsTest' },
  { name: 'closed cells: room for a product at the partner left open', file: REACT, from: '            level.cellsToFill(s.partner, r.product()).forEach(level::claim);\n', to: '', expect: 'ReactionsTest' },
  { name: 'closed cells: a cell to fill again left open', file: REACT, from: '            level.claim(s.cell);\n', to: '', expect: 'ReactionsTest' },
  { name: 'pouring in while gas appears', file: LEVEL, from: 'List.copyOf(poured.keySet())', to: 'poured.keySet()', expect: 'GasLevelTest' },
  { name: 'gas poured in while gas appears lost', file: LEVEL, from: 'at.addTo(gas, -placed * LAYER_MB);', to: 'at.put(gas, layers * LAYER_MB - placed * LAYER_MB);', expect: 'GasLevelTest' },
  { name: 'a fan moves more than there is', file: LEVEL, from: 'Math.min(Math.min(layers, CellAccess.layersOf(cell)), roomFor(to, there, gas))', to: 'Math.min(layers, roomFor(to, there, gas))', expect: 'GasLevelTest' },
  { name: 'a fan presses gas in', file: LEVEL, from: 'Math.min(Math.min(layers, CellAccess.layersOf(cell)), roomFor(to, there, gas))', to: 'Math.min(layers, CellAccess.layersOf(cell))', expect: 'GasLevelTest' },
  { name: 'gas moved into its own cell', file: LEVEL, from: 'gas < 0 || from == to || ', to: 'gas < 0 || ', expect: 'GasLevelTest' },
  { name: 'a fan moves gas that has moved on', file: LEVEL, from: ' || claimed.contains(from)', to: '', expect: 'GasLevelTest' },
  { name: 'moved gas loses its grade', file: LEVEL, from: 'join(to, gas, moved, gradeOf(from), there)', to: 'join(to, gas, moved, null, there)', expect: 'GradeTest' },
  { name: 'where a fan takes from left open', file: LEVEL, from: '        claim(from);\n', to: '', expect: 'GasLevelTest' },
  { name: 'a fan leaves its cell closed', file: LEVEL, from: '        claimed.rem(from);\n', to: '', expect: 'GasLevelTest' },
  { name: 'a fan opens the cells of an update', file: LEVEL, from: 'claimed.rem(from);', to: 'letGo();', expect: 'GasLevelTest' },
  { name: 'gas taken for a refused move', file: LEVEL, from: '        if (!went) {\n            return 0;\n        }\n', to: '', expect: 'GradeTest' },
  { name: 'moved gas sleeps', file: LEVEL, from: '        queue.add(to, due);\n', to: '', expect: 'GasLevelTest' },
  { name: 'gas a fan leaves behind sleeps', file: LEVEL, from: '        wakeIfGas(from, due);\n', to: '', expect: 'GasLevelTest' },
  { name: 'gas beside what a fan took sleeps', file: LEVEL, from: '        wakeBeside(from, due);\n        return moved;', to: '        return moved;', expect: 'GasLevelTest' },
  { name: 'a short hold ends a long one', file: LEVEL, from: 'heldUntil.mergeLong(Pos.of(x, y, z), until, Math::max);', to: 'heldUntil.put(Pos.of(x, y, z), until);', expect: 'GasLevelTest' },
  { name: 'a hold that wakes nothing at its end', file: LEVEL, from: '                all.remove();\n                goOn(pos, now);\n', to: '                all.remove();\n', expect: 'GasLevelTest' },
  { name: 'a hold that ends again and again', file: LEVEL, from: '                all.remove();\n', to: '', expect: 'GasLevelTest' },
  { name: 'a hold that ends a tick late', file: LEVEL, from: 'hold.getLongValue() <= now', to: 'hold.getLongValue() < now', expect: 'GasLevelTest' },
  { name: 'a hold that ends where nothing ticks', file: LEVEL, from: ' && ticks.test(Pos.chunk(hold.getLongKey()))', to: '', expect: 'GasLevelTest' },
  { name: 'room beside a gas on the move', file: LEVEL, from: 'Math.max(0, roomFor(Pos.of(x, y, z), cellAt(x, y, z), gas))', to: 'Math.max(0, room(cellAt(x, y, z), gas))', expect: 'GasLevelTest' },
  { name: 'less than no room', file: LEVEL, from: 'Math.max(0, roomFor(Pos.of(x, y, z), cellAt(x, y, z), gas))', to: 'roomFor(Pos.of(x, y, z), cellAt(x, y, z), gas)', expect: 'GasLevelTest' },
  { name: 'a fan that fills a tank past its filter', file: COLLECTING, from: 'only == ANY || only == gas ? tank.room(gas, grade, layers) : 0', to: 'tank.room(gas, grade, layers)', expect: 'GearTest' },
  { name: 'a fan that asks for more than there is', file: COLLECTING, from: 'Math.min(layers, CellAccess.layersOf(cell))', to: 'layers', expect: 'GearTest' },
  { name: 'a fan that fills a tank with what stayed', file: COLLECTING, from: '        if (drawn > 0) {\n            tank.add(CellAccess.gasOf(cell), grade, drawn);\n        }', to: '        tank.add(CellAccess.gasOf(cell), grade, fits);', expect: 'GearTest' },
  { name: 'a fan that brings gas without its grade', file: COLLECTING, from: 'tank.add(CellAccess.gasOf(cell), grade, drawn);', to: 'tank.add(CellAccess.gasOf(cell), null, drawn);', expect: 'GearTest' },
  { name: 'a cell of gas without gas', file: JAVA + 'api/GasCell.java', from: 'gas == null || layers < 1', to: 'layers < 1', expect: 'GasCellTest' },
  { name: 'held gas that waits to settle first', file: LEVEL, from: '        if (queue.due(pos, now) > now) {\n            queue.drop(pos);\n        }\n', to: '', expect: 'GasLevelTest' },
  { name: 'gas let go that waits to settle first', file: LEVEL, from: '        goOn(Pos.of(x, y, z), now);\n', to: '        wakeIfGas(x, y, z, now);\n', expect: 'GasLevelTest' },
  { name: 'only the wrapper told apart', file: JAVA + 'world/Writes.java', from: 'while (first.getCause() != null) {', to: 'while (first == null) {', expect: 'WritesTest' },
  { name: 'equal whatever the times', file: TABLE, from: ' && Arrays.equals(due, t.due)', to: '', expect: 'GasTableTest' },
  { name: 'equal whatever the cells', file: TABLE, from: 'Arrays.equals(cells, t.cells) && ', to: '', expect: 'GasTableTest' },
  { name: 'a chunk west of the origin', file: POS, from: 'x(pos) >> 4 & 0xFFFFFFFFL', to: 'x(pos) / 16 & 0xFFFFFFFFL', expect: 'PosTest' },
  { name: 'a chunk by the wrong side', file: POS, from: '(z(pos) >> 4 & 0xFFFFFFFFL) << 32', to: '(x(pos) >> 4 & 0xFFFFFFFFL) << 32', expect: 'PosTest' },
  { name: 'room only at the cell itself', file: LEVEL, from: '            sum += Math.max(0, roomFor(cells.getLong(i), read(cells.getLong(i)), gas));', to: '            sum += i > 0 ? 0 : Math.max(0, roomFor(cells.getLong(i), read(cells.getLong(i)), gas));', expect: 'GasLevelTest' },
  { name: 'a blocked side takes room away', file: LEVEL, from: 'Math.max(0, roomFor(cells.getLong(i), read(cells.getLong(i)), gas))', to: 'room(read(cells.getLong(i)), gas)', expect: 'GasLevelTest' },
  { name: 'cells saved in any order', file: TABLE, from: 'final int[] rank = ranks(found);', to: 'final int[] rank = java.util.stream.IntStream.range(0, n).toArray();', expect: 'GasTableTest' },
  { name: 'cells in order only within 64', file: TABLE, from: 'before[i - 1] + Long.bitCount(there[i - 1])', to: 'before[i - 1] + 64', expect: 'GasTableTest' },
  { name: 'x and z swapped on load', file: TABLE, from: 'chunkX << 4 | cell & 15, (cell >> 8) - Y_OFFSET, chunkZ << 4 | cell >> 4 & 15', to: 'chunkX << 4 | cell >> 4 & 15, (cell >> 8) - Y_OFFSET, chunkZ << 4 | cell & 15', expect: 'GasTableTest' },
  { name: 'a height lost on load', file: TABLE, from: '(cell >> 8) - Y_OFFSET', to: 'cell >> 8', expect: 'GasTableTest' },
  { name: 'every gas kept', file: DEFS, from: 'gases.stream().filter(kept).toList()', to: 'gases', expect: 'ReactionsTest' },
  { name: 'every reaction kept', file: DEFS, from: 'reactions.stream().filter(r -> ids.containsAll(r.gases())).toList()', to: 'reactions', expect: 'ReactionsTest' },
  { name: 'a partner gas not named', file: REACTION, from: '                named.add(g.gas);\n            }\n        });', to: '            }\n        });', expect: 'ReactionsTest' },
  { name: 'a product gas not named', file: REACTION, from: '        if (result instanceof final MakeGas g) {', to: '        if (false && result instanceof final MakeGas g) {', expect: 'ReactionsTest' },
  { name: "a filter nobody minds", file: COLLECTING, from: "return room(tank, only, gas, grade, 1) == 1;", to: "return room(tank, ANY, gas, grade, 1) == 1;", expect: 'GearTest' },
  { name: "a tank nobody asks", file: COLLECTING, from: "? tank.room(gas, grade, layers) : 0", to: "? layers : 0", expect: 'GearTest' },
  { name: "gas the world refused, in the tank all the same", file: COLLECTING, from: " && level.take(atX, atY, atZ, 1, now) == 1", to: " && level.take(atX, atY, atZ, 1, now) >= 0", expect: 'GearTest' },
  { name: "two layers a face", file: COLLECTING, from: "level.take(atX, atY, atZ, 1, now) == 1", to: "level.take(atX, atY, atZ, 2, now) >= 1", expect: 'GearTest' },
  { name: "an intake that needs no luck", file: COLLECTING, from: " && random.getAsDouble() < s.chance", to: "", expect: 'GearTest' },
  { name: "an intake that needs no weather", file: COLLECTING, from: "\n                    && s.when.stream().allMatch(c -> level.around.holds(x, y, z, c))", to: "", expect: 'GearTest' },
  { name: "an intake that needs no block", file: COLLECTING, from: " && level.around.matches(x, y, z, s.block)", to: "", expect: 'GearTest' },
  { name: "every intake of one face", file: COLLECTING, from: "                tank.add(s.gas, null, 1);\n                return;\n", to: "                tank.add(s.gas, null, 1);\n", expect: 'GearTest' },
  { name: "an intake at a tenth of its pace", file: COLLECTING, from: "(double) EVERY / i.every()", to: "1.0 / i.every()", expect: 'GearTest' },
  { name: "an intake of a gas that is not run", file: COLLECTING, from: "            if (d.gasIndex(i.gas()) < 0) {\n                continue;\n            }\n", to: "", expect: 'GearTest' },
  { name: "an intake's dear conditions first", file: COLLECTING, from: ".sorted(Comparator.comparingInt(c -> c.cost))", to: "", expect: 'GearTest' },
  { name: "a reading that counts thin gas", file: READING, from: "hit.layers >= ask.minLayers", to: "hit.layers > 0", expect: 'GearTest' },
  { name: "a reading of one face too few", file: READING, from: "hits.size() < ask.minFaces", to: "hits.size() < ask.minFaces - 1", expect: 'GearTest' },
  { name: "a reading short of gas, met", file: READING, from: " || layers < ask.spend", to: "", expect: 'GearTest' },
  { name: "the thinnest cell first", file: READING, from: ".reversed()", to: "", expect: 'GearTest' },
  { name: "a reading that spends nothing", file: READING, from: "spent += level.take(hit.x, hit.y, hit.z, ask.spend - spent, now);", to: "spent = ask.spend;", expect: 'GearTest' },
  { name: "a reading whose gas was refused, met", file: READING, from: "new Reading(spent == ask.spend,", to: "new Reading(true,", expect: 'GearTest' },
  { name: "a reading of any gas", file: READING, from: " && ask.gases.contains(CellAccess.gasOf(cell))", to: "", expect: 'GearTest' },
  { name: "a look with no end", file: SIGHT, from: " && gone <= range", to: "", expect: 'GearTest' },
  { name: "a look through walls", file: SIGHT, from: "            if (cell == CellAccess.BLOCKED) {\n                return null;\n            }\n", to: "", expect: 'GearTest' },
  { name: "a look that goes one way", file: SIGHT, from: "d > 0 ? at[a] + 1 - eye[a] : eye[a] - at[a]", to: "at[a] + 1 - eye[a]", expect: 'GearTest' },
  { name: "a look of the length it was given", file: SIGHT, from: "look[a] / length", to: "look[a]", expect: 'GearTest' },
  // Grades
  { name: "gas that moves leaves its grade", file: ENGINE, from: "level.join(to, gas, fits, level.gradeOf(from), cell)", to: "level.join(to, gas, fits, null, cell)", expect: 'GradeTest' },
  { name: "gas that swaps leaves its grade", file: LEVEL, from: "        grade(p, gradeOf(q));\n        grade(q, fromP);\n", to: "", expect: 'GradeTest' },
  { name: "an emptied cell keeps its grade", file: LEVEL, from: "layers, had, layers == 0 ? null : gradeOf(pos)", to: "layers, had, gradeOf(pos)", expect: 'GradeTest' },
  { name: "plain gas does not thin a grade", file: LEVEL, from: "layers == 0 || there == null && grade == null ? grade", to: "layers == 0 || there == null && grade == null ? grade : grade == null ? there", expect: 'GradeTest' },
  { name: "the newest grade wins", file: LEVEL, from: "layers == 0 || there == null && grade == null ? grade : grading.merge(there, layers, grade, n)", to: "grade", expect: 'GradeTest' },
  { name: "mixed with the sum instead of what was there", file: LEVEL, from: "grading.merge(there, layers, grade, n)", to: "grading.merge(there, layers + n, grade, n)", expect: 'GradeTest' },
  { name: "a new grade does not have its chunk saved", file: LEVEL, from: "            grades.remove(chunk);\n        }\n        queue.changed().add(chunk);\n", to: "            grades.remove(chunk);\n        }\n", expect: 'GradeTest' },
  { name: "grades outlast their chunk", file: LEVEL, from: "        grades.remove(chunk);\n        queue.forget(chunk);\n", to: "        queue.forget(chunk);\n", expect: 'GradeTest' },
  { name: "a data load loses the grades", file: LEVEL, from: "this.grades = before.grades;", to: "this.grades = new Long2ObjectOpenHashMap<>();", expect: 'GradeTest' },
  { name: "a data load forgets how grades mix", file: LEVEL, from: "this.grading = before.grading;", to: "this.grading = Grading.UNKNOWN;", expect: 'GradeTest' },
  { name: "settled gas leaves its grade", file: LEVEL, from: "        grade(pos, null);\n        wakeWide(pos, now + 1);\n", to: "        wakeWide(pos, now + 1);\n", expect: 'GradeTest' },
  { name: "gas given back without its grade", file: REACT, from: "CellAccess.gas(r.gas(), left), grade);", to: "CellAccess.gas(r.gas(), left), null);", expect: 'GradeTest' },
  { name: "a layer drawn without its grade", file: COLLECTING, from: "tank.add(CellAccess.gasOf(cell), grade, 1);", to: "tank.add(CellAccess.gasOf(cell), null, 1);", expect: 'GearTest' },
  { name: "gas at rest saved without its grade", file: TABLE, from: "n == 0 && graded.isEmpty()", to: "n == 0", expect: 'GradeTableTest' },
  { name: "a table equal whatever the grades", file: TABLE, from: " && grades.equals(t.grades)", to: "", expect: 'GradeTableTest' },
  { name: "grades in the order they came", file: GRADES, from: "final int[] rank = GasTable.ranks(found);", to: "final int[] rank = java.util.stream.IntStream.range(0, n).toArray();", expect: 'GradeTableTest' },
  { name: "every cell the first grade", file: GRADES, from: "which[i] = list.getInt(grade);", to: "which[i] = 0;", expect: 'GradeTableTest' },
  { name: "grades equal whatever they are", file: GRADES, from: " && list.equals(t.list)", to: "", expect: 'GradeTableTest' },
  { name: "grades equal wherever they are", file: GRADES, from: "Arrays.equals(cells, t.cells) && ", to: "", expect: 'GradeTableTest' },
  { name: "grades equal whichever cell has them", file: GRADES, from: " && Arrays.equals(which, t.which)", to: "", expect: 'GradeTableTest' },
  { name: "a grade that is not in the list", file: GRADES, from: "w < 0 || w >= s.list.size()", to: "w < 0", expect: 'GradeTableTest' },
  { name: "bad grades take the table with them", file: GRADES, from: "read.isError() ? DataResult.success(Pair.of(EMPTY, input)) : read", to: "read", expect: 'GradeTableTest' },
  { name: "grades lost and nobody told", file: GRADES, from: "            read.ifError(e -> unread.accept(e.message()));\n", to: "", expect: 'GradeTableTest' },
  { name: "gas made in its cell without a grade", file: REACT, from: "inCell, had, grade)", to: "inCell, had, null)", expect: 'GradeTest' },
  { name: "a cell that turns loses its grade", file: REACT, from: "s.layers, had, own)", to: "s.layers, had, null)", expect: 'GradeTest' },
  { name: "a refused write takes the grade along", file: LEVEL, from: "        grade(pos, before);\n", to: "", expect: 'GradeTest' },
  { name: "a grade that comes after the gas", file: LEVEL, from: "        grade(pos, grade);\n        if (set(pos, layers == 0 ? AIR : CellAccess.gas(gas, layers), had)) {\n", to: "        if (set(pos, layers == 0 ? AIR : CellAccess.gas(gas, layers), had)) {\n            grade(pos, grade);\n", expect: 'GradeTest' },
  { name: "the partner's grade left out", file: REACT, from: "s.partnerCell < 0 || def.consumeOther() == 0", to: "true", expect: 'GradeTest' },
  { name: "all of the partner's gas mixed in", file: REACT, from: "Math.min(def.consumeOther(), CellAccess.layersOf(s.partnerCell))", to: "CellAccess.layersOf(s.partnerCell)", expect: 'GradeTest' },
  // What a client is sent, and its pages
  { name: 'a refused file sent', file: FILES, from: 'if (!refused.contains(kind + " " + id)) {', to: 'if (true) {', expect: PAGES },
  { name: 'one kind of file not sent', file: FILES, from: '            all.add(kind, one);\n', to: '            if (!kind.equals("intake")) {\n                all.add(kind, one);\n            }\n', expect: PAGES },
  { name: 'rising and sinking swapped', file: GASPAGE, from: 'rising() ? "rises" : "sinks"', to: 'rising() ? "sinks" : "rises"', expect: PAGES },
  { name: 'settling not told', file: GASPAGE, from: 'gas.settlesInto() != null', to: 'false', expect: PAGES },
  { name: 'a level one too low', file: GASPAGE, from: 'p.amplifier() + 1', to: 'p.amplifier()', expect: PAGES },
  { name: 'a mask on every page', file: GASPAGE, from: 'm.gases().contains(gas.id())', to: 'true', expect: PAGES },
  { name: 'a detector on every page', file: GASPAGE, from: 'd.signals().containsKey(gas.id())', to: 'true', expect: PAGES },
  { name: 'a sensor on every page', file: GASPAGE, from: 's.gases().contains(gas.id())', to: 'true', expect: PAGES },
  { name: 'an intake on every page', file: GASPAGE, from: 'i.gas().equals(gas.id())', to: 'true', expect: PAGES },
  { name: 'always told as a condition', file: NOTES, from: 'c != Condition.ALWAYS', to: 'true', expect: PAGES },
  { name: 'ticks told as seconds', file: NOTES, from: 'number(ticks / TICKS)', to: 'number(ticks)', expect: PAGES },
  { name: 'all of a gas shown as a layer', file: PAGE, from: 'r.consume() == Reaction.ALL ? CellAccess.MAX_LAYERS : r.consume()', to: 'Math.abs(r.consume())', expect: PAGES },
  { name: 'a slot of no gas', file: PAGE, from: '(used == 0 ? r.minLayers() : used)', to: 'used', expect: PAGES },
  { name: 'a partner slot of no gas', file: PAGE, from: 'Math.max(1, r.consumeOther())', to: 'r.consumeOther()', expect: PAGES },
  { name: 'air shown as a product', file: PAGE, from: 'when b.block().equals(AIR) -> null', to: 'when b.block().isEmpty() -> null', expect: PAGES },
  { name: 'a page that ignores the ratio', file: PAGE, from: 'if (g.ratio() > 0) {', to: 'if (false) {', expect: PAGES },
  { name: 'a page that makes more than was used', file: PAGE, from: 'Math.min(g.layers(), used)', to: 'g.layers()', expect: PAGES },
  { name: 'the layers needed not told', file: PAGE, from: 'r.minLayers() > 1 && r.minLayers() > r.consume()', to: 'false', expect: PAGES },
  { name: 'the least it works with not told', file: PAGE, from: 'r.consume() > r.minLayers()', to: 'false', expect: PAGES },
  { name: 'gas at the neighbour not told', file: PAGE, from: 'case final Reaction.MakeGas g when g.atPartner() ->', to: 'case final Reaction.MakeGas g when g.flip() ->', expect: PAGES },
  { name: 'what happens without room not told', file: PAGE, from: 'if (g.flip()) {', to: 'if (false) {', expect: PAGES },
  { name: 'every blast rule set off by any blast', file: PAGE, from: 'if (r.equals(all.ignition(r.gas()))) {', to: 'if (true) {', expect: PAGES },
  { name: 'the amount of a gas among blocks not told', file: PAGE, from: 'allMatch(Reaction.OfGas.class::isInstance) ? gas', to: 'anyMatch(Reaction.OfGas.class::isInstance) ? gas', expect: PAGES },
  { name: 'the Nether not told', file: PAGE, from: 'if (r.skipUltrawarm()) {', to: 'if (false) {', expect: PAGES },
  { name: 'the chance not told', file: PAGE, from: 'if (r.chance() < 1) {', to: 'if (false) {', expect: PAGES },
  { name: 'a partner said to stay always', file: PAGE, from: 'r.consumeOther() == 0 && ', to: '', expect: PAGES },
  { name: 'a layer of the partner not told to be enough', file: PAGE, from: 'r.consumeOther() > 1 && ', to: 'r.consumeOther() < 0 && ', expect: PAGES },
  { name: 'a block told as a gas used up', file: PAGE, from: 'r.consumeOther() > 1 && r.with().stream().anyMatch(Reaction.OfGas.class::isInstance)', to: 'r.consumeOther() > 1', expect: PAGES },
  { name: 'water told to stay in the Nether', file: PAGE, from: 'f.fluid().equals(WATER)', to: 'f.fluid().isEmpty()', expect: PAGES },
  { name: 'a gas that turns to water told to dry up', file: PAGE, from: 'f.atPartner() && f.fluid()', to: 'f.fluid()', expect: PAGES },
  { name: 'an explosion told as a loss', file: PAGE, from: 'if (!(r.burst() instanceof Reaction.Explosion)) {', to: 'if (true) {', expect: PAGES },
  { name: 'the cell and the neighbour swapped', file: PAGE, from: '!b.atPartner() ? "gas_becomes"', to: 'b.atPartner() ? "gas_becomes"', expect: PAGES },
  { name: 'a fluid in the wrong place', file: PAGE, from: 'f.atPartner() ? "neighbour_becomes" : "gas_becomes"', to: 'f.atPartner() ? "gas_becomes" : "neighbour_becomes"', expect: PAGES },
  { name: 'a blast that spares told as one that breaks', file: PAGE, from: 'e.breaksBlocks() ? "explodes" : "flashes"', to: '"explodes"', expect: PAGES },
  { name: 'fire not told', file: PAGE, from: 'if (e.fire()) {', to: 'if (false) {', expect: PAGES },
  { name: 'bleaching not told', file: PAGE, from: 'if (r.bleachRadius() > 0) {', to: 'if (false) {', expect: PAGES },
  { name: 'a source not told', file: PAGE, from: 'f.source() ? line("source", names.fluid(f.ref())) : names.fluid(f.ref())', to: 'names.fluid(f.ref())', expect: PAGES },
  { name: 'a state not told', file: PAGE, from: 'b.state().isEmpty() ? ', to: 'true ? ', expect: PAGES },
  { name: 'a crop told as any block', file: PAGE, from: 'case final Reaction.OfBlock b when b.growing()', to: 'case final Reaction.OfBlock b when b.ref().isEmpty()', expect: PAGES },
];

/** Mutants run in one turn of a build slot. */
const BATCH = 8;
// Minutes to wait for a slot: other sessions can keep them all for longer than the usual hour.
const WAIT = 240;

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
  const unknown = args.find((a, i) => i % 2 === 0 && !['--from', '--only', '--part', '--java'].includes(a));
  if (unknown || args.length % 2) throw new Error(`usage: node tools/effluvia-mutants.js [--from <name>] [--only <name,name>] [--part <n>/<of>] [--java <home>]${unknown ? `; not known: ${unknown}` : ''}`);
  const opt = (name) => { const i = args.indexOf(name); return i < 0 ? null : args[i + 1]; };
  const first = opt('--from') ? MUTANTS.findIndex((m) => m.name.includes(opt('--from'))) : 0;
  if (first < 0) throw new Error('no mutant has the --from text in its name');
  const only = opt('--only') && opt('--only').split(',');
  const named = MUTANTS.slice(first).filter((m) => !only || only.some((o) => m.name.includes(o)));
  if (!named.length) throw new Error('no mutant has that in its name');
  const chosen = ofPart(named, opt('--part') || undefined);
  const twice = MUTANTS.find((m, i) => MUTANTS.findIndex((o) => o.name === m.name) !== i);
  if (twice) throw new Error(`two mutants are called "${twice.name}"`);
  const java = findJdk(opt('--java') || undefined).home;
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'effluvia-mutants-'));
  const suite = path.join(tmp, 'suite');
  let bad = 0;
  try {
    const skip = new Set(['build', '.gradle', 'run']);
    fs.cpSync(path.join(ROOT, 'suite'), suite, { recursive: true, filter: (f) => !skip.has(path.basename(f)) });
    fs.cpSync(path.join(ROOT, 'prototypes/gases/traces/data'), path.join(tmp, 'prototypes/gases/traces/data'), { recursive: true });
    fs.cpSync(path.join(ROOT, PACK), path.join(tmp, PACK), { recursive: true });
    const proveClean = () => {
      const clean = run(suite, java);
      if (!clean.ok) throw new Error(`the clean copy fails:\n${clean.out.slice(-2000)}`);
      console.log('ok    the clean copy passes');
    };
    const judge = (m) => {
      const f = path.join(suite, m.file);
      const text = fs.readFileSync(f, 'utf8');
      const times = text.split(m.from).length - 1;
      if (times !== 1) { bad++; console.log(`BAD   ${m.name}: its text occurs ${times} times`); return; }
      fs.writeFileSync(f, text.split(m.from).join(m.to));
      const r = run(suite, java);
      fs.writeFileSync(f, text);
      const failed = [...new Set([...r.out.matchAll(/^(\w+) > .*FAILED/gm)].map((x) => x[1]))];
      const right = !r.ok && failed.includes(m.expect);
      if (!right) bad++;
      console.log(right ? `ok    ${m.name}: ${(r.out.match(/(\d+) tests completed, (\d+) failed/) || [r.out])[0]}`
        : `BAD   ${m.name}: ${r.ok ? 'no test noticed' : failed.length ? `failed in ${failed.join(', ')}` : r.out.slice(-600)}`);
    };
    for (let i = 0; i < chosen.length; i += BATCH) {
      withBuildSlot('effluvia mutants', () => {
        if (i === 0) proveClean();
        chosen.slice(i, i + BATCH).forEach(judge);
      }, { wait: WAIT });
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
