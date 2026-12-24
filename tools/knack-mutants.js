#!/usr/bin/env node
// Knack's behaviour mutants (B-125, B-126; suite/knack/docs/behaviours-plan-0.2.md, section 6): proves that the plain
// tests catch each rule of the ramp and the burst that could break silently, and that the activation
// note is exact and checked on the server (B-129; since Knack 0.3.0 on Heddle 0.9.0 a note is one long, the slot's and
// the knack's hashes in its two halves, and B-129's size-limit mutant is gone with the limit); and Heddle's own rules
// for the notes (B-130's three became B-136's five: the cap of 16, a throw costing only its note, the long on the wire),
// whose mutants name `mod: 'heddle'` and run Heddle's tests instead of Knack's. `node tools/suite.js
// mutants` cannot carry these: it applies every breach to one copy and asks the jar check to name each, while a breach a
// test catches fails the build itself. So here each mutant gets a copy of suite/ of its own (without suite/spike/ and
// build output), one replacement that must occur exactly once, and a run of its own mod's tests alone (Knack's, or Heddle's for `mod: 'heddle'`), which must fail in the
// test class the mutant names. The clean copy runs first and must pass.
//
//   node tools/knack-mutants.js [--only <name prefix>] [--java <JDK folder>]
//
// About 30 s a mutant on this machine (Gradle without its daemon).

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { mainFolder } = require('./game-guard.js');
const { SUITE_MODS } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'knack/src/main/java/dev/acemagex/knack/';
const HEDDLE = 'heddle/src/main/java/dev/acemagex/heddle/';

const MUTANTS = [
  { name: 'guard allows a rise', file: JAVA + 'behaviour/speed/SpeedGuard.java',
    from: 'if (allowed < a.applied()) f *= allowed / a.applied();', to: 'f *= allowed / a.applied();', expect: 'SpeedGuardTest' },
  { name: 'guard allows speed outside survival', file: JAVA + 'behaviour/speed/SpeedGuard.java',
    from: 'return survival && held ? Math.max(1, fromView) : 1;', to: 'return held ? Math.max(1, fromView) : 1;', expect: 'SpeedGuardTest' },
  { name: 'no margin after a knack leaves the hand', file: JAVA + 'behaviour/speed/SpeedGuard.java',
    from: 'return clock - since < dev.acemagex.knack.api.KnackRuns.MARGIN_TICKS && clock >= since;', to: 'return false;', expect: 'SpeedGuardTest' },
  { name: 'ramp grace off by one', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return running && clock - lastMined > graceTicks;', to: 'return running && clock - lastMined >= graceTicks;', expect: 'RampTest' },
  { name: 'ramp cap ignored', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return capped ? Math.min(v, s.wornMax()) : v;', to: 'return v;', expect: 'RampTest' },
  { name: 'ramp cap lifted by the same tool', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (capped && remaining > cappedAtRemaining) capped = false;', to: 'if (capped && remaining >= cappedAtRemaining) capped = false;', expect: 'RampTest' },
  { name: 'ramp cap cleared at a lapse', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'running = false;\n            built = 0;', to: 'running = false;\n            capped = false;\n            built = 0;', expect: 'RampTest' },
  { name: 'ramp never reaches a top that is not a whole number of steps', file: JAVA + 'behaviour/ramp/Ramp.java',
    from: 'if (elapsed >= s.rampTicks()) return s.max();', to: 'if (elapsed >= s.rampTicks()) return 1 + Math.floor((s.max() - 1) / s.step() + 1e-9) * s.step();', expect: 'RampTest' },
  { name: 'burst plays end on the client for a stop', file: JAVA + 'behaviour/burst/BurstWatch.java',
    from: 'if (timing && !timingNow && running) out.add(Sound.END);', to: 'if (timing && !timingNow) out.add(Sound.END);', expect: 'BurstTest' },
  { name: 'burst server plays end inside the margin', file: JAVA + 'behaviour/burst/Burst.java',
    from: 'return statedEnd.isEmpty() || clock < statedEnd.getAsLong();', to: 'return true;', expect: 'BurstTest' },
  // B-136: the activation note as one long (Knack 0.3.0 on Heddle 0.9.0; B-129's size limit is gone with Heddle's tag notes)
  { name: 'activation note of the knack alone', file: JAVA + 'act/Activation.java',
    from: 'return ((long) slot.hashCode() << 32) | (knack.toString().hashCode() & 0xFFFF_FFFFL);', to: 'return knack.toString().hashCode();', expect: 'ActivationNoteTest' },
  { name: 'activation note lets the knack sign spill', file: JAVA + 'act/Activation.java',
    from: 'return ((long) slot.hashCode() << 32) | (knack.toString().hashCode() & 0xFFFF_FFFFL);', to: 'return ((long) slot.hashCode() << 32) | knack.toString().hashCode();', expect: 'ActivationNoteTest' },
  { name: 'activation note that agrees with anything', file: JAVA + 'act/Activation.java',
    from: 'return note == noteFor(slot, knack);', to: 'return true;', expect: 'ActivationNoteTest' },
  // B-181: Momentum builds only while mining, with a bonus at each finished block
  { name: 'ramp counts time, not mining', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: '} else if (clock > lastMined) {' + String.fromCharCode(10) + '                built++;', to: '} else if (clock > lastMined) {' + String.fromCharCode(10) + '                built += clock - lastMined;', expect: 'RampTest' },
  { name: 'ramp let-go tick still counts', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (finished) mined(clock);', to: 'if (running) mined(clock);', expect: 'RampTest' },
  { name: 'ramp block bonus dropped', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'built += bonusTicks;', to: 'built += 0;', expect: 'RampTest' },
  { name: 'ramp bonus for any block', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (mining != null && mining.equals(at)) {', to: 'if (at != null) {', expect: 'RampTest' },
  { name: 'ramp pause between blocks lost', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'built += clock - brokeAt - 1;', to: 'built += 0;', expect: 'RampTest' },
  { name: 'ramp bar change sent as a fall', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return target > now + 1e-9 || bar != nowBar ? Write.RISE : Write.NONE;', to: 'return target > now + 1e-9 ? Write.RISE : bar != nowBar ? Write.FALL : Write.NONE;', expect: 'RampTest' },
  { name: 'ramp bar never written', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return target > now + 1e-9 || bar != nowBar ? Write.RISE : Write.NONE;', to: 'return target > now + 1e-9 ? Write.RISE : Write.NONE;', expect: 'RampTest' },
  { name: 'ramp bar ignores the cap', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return Ramp.barPixels(s, capped ? Math.min(line, s.wornMax()) : line);', to: 'return Ramp.barPixels(s, line);', expect: 'RampTest' },
  { name: 'ramp leftover checks the step only', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'return Ramp.stepOf(view) > 1 || Ramp.barOf(view) > 0;', to: 'return Ramp.stepOf(view) > 1;', expect: 'RampTest' },
  { name: 'ramp any gap counts as a pause', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'clock - brokeAt <= BREAK_PAUSE_TICKS', to: 'clock - brokeAt > 0', expect: 'RampTest' },
  { name: 'ramp abort with nothing under way keeps grace', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (!destroying) return;', to: '', expect: 'RampTest' },
  // B-136: Heddle's notes as one long each (its tests, so `mod: 'heddle'`); B-130's size limit is gone
  { name: 'heddle note cap lets a 17th through', mod: 'heddle', file: HEDDLE + 'client/NoteCollector.java',
    from: 'if (notes.size() >= UnusedUsePayload.MAX_NOTES) {', to: 'if (notes.size() > UnusedUsePayload.MAX_NOTES) {', expect: 'NoteCollectorTest' },
  { name: 'heddle throwing handler costs the other notes', mod: 'heddle', file: HEDDLE + 'client/NoteCollector.java',
    from: 'complaints.once(h.getKey(), "Heddle: the unused right-click note of " + h.getKey() + " failed", e);', to: 'complaints.once(h.getKey(), "Heddle: the unused right-click note of " + h.getKey() + " failed", e);\n                break;', expect: 'NoteCollectorTest' },
  { name: 'heddle silent handler uses up the cap', mod: 'heddle', file: HEDDLE + 'client/NoteCollector.java',
    from: 'if (note == null || note.isEmpty()) continue;\n                notes.put(h.getKey(), note.getAsLong());', to: 'notes.put(h.getKey(), note == null || note.isEmpty() ? 0L : note.getAsLong());', expect: 'NoteCollectorTest' },
  { name: 'heddle payload reads a note as an int', mod: 'heddle', file: HEDDLE + 'input/UnusedUsePayload.java',
    from: 'notes.put(id, buf.readLong());', to: 'notes.put(id, (long) buf.readInt());', expect: 'UnusedUseTest' },
  { name: 'heddle payload takes a 17th note', mod: 'heddle', file: HEDDLE + 'input/UnusedUsePayload.java',
    from: 'if (n < 0 || n > MAX_NOTES)', to: 'if (n < 0 || n > MAX_NOTES + 1)', expect: 'UnusedUseTest' },
  // B-136: Heddle 0.9.0's kinds of target, anchors, describers and timed input on real time (its tests, so `mod: 'heddle'`)
  { name: 'heddle blob limit off by one', mod: 'heddle', file: HEDDLE + 'api/BlobFill.java',
    from: 'if (members.size() > maxSize) return new Result.TooLarge(maxSize);', to: 'if (members.size() >= maxSize) return new Result.TooLarge(maxSize);', expect: 'BlobFillTest' },
  // B-171: Heddle 0.12.0's outlines
  { name: 'heddle outline through whatever the setting says', mod: 'heddle', file: HEDDLE + 'client/OutlineService.java',
    from: '        return through && settingAllows ? Depth.THROUGH : Depth.TESTED;', to: '        return through ? Depth.THROUGH : Depth.TESTED;', expect: 'OutlineTest' },
  { name: 'heddle outline on the block own faces', mod: 'heddle', file: HEDDLE + 'client/OutlineGeometry.java',
    from: '    static final float MARGIN = 0.002F;', to: '    static final float MARGIN = 0F;', expect: 'OutlineTest' },
  { name: 'heddle blob not lowest first', mod: 'heddle', file: HEDDLE + 'api/BlobFill.java',
    from: 'members.sort(LOWEST_FIRST);', to: '', expect: 'BlobFillTest' },
  { name: 'heddle blob reads past an unloaded chunk', mod: 'heddle', file: HEDDLE + 'api/BlobFill.java',
    from: 'if (s == null) return new Result.Unloaded(n);', to: 'if (s == null) continue;', expect: 'BlobFillTest' },
  { name: 'heddle north face u mirrored', mod: 'heddle', file: HEDDLE + 'api/Anchor.java',
    from: 'case NORTH -> new Vec3(1 - u, 1 - v, 0);', to: 'case NORTH -> new Vec3(u, 1 - v, 0);', expect: 'TargetCodecTest' },
  { name: 'heddle anchor reads a newer format', mod: 'heddle', file: HEDDLE + 'api/Anchor.java',
    from: 'p -> p.getFirst().orElse(FORMAT) == FORMAT ? DataResult.success(p.getSecond())', to: 'p -> true ? DataResult.success(p.getSecond())', expect: 'TargetCodecTest' },
  { name: 'heddle entity identity with a dimension', mod: 'heddle', file: HEDDLE + 'api/TargetIdentity.java',
    from: 'if (id instanceof TargetId.OfEntity && dimension.isPresent()) return "an entity\'s target identity has no dimension";', to: '', expect: 'TargetCodecTest' },
  { name: 'heddle target takes a member twice', mod: 'heddle', file: HEDDLE + 'api/Target.java',
    from: 'if (BlobFill.LOWEST_FIRST.compare(members.get(i - 1), members.get(i)) >= 0)', to: 'if (BlobFill.LOWEST_FIRST.compare(members.get(i - 1), members.get(i)) > 0)', expect: 'TargetCodecTest' },
  { name: 'heddle target_number ignores its default', mod: 'heddle', file: HEDDLE + 'rule/Builtins.java',
    from: 'return v.isPresent() && Double.isFinite(v.getAsDouble()) ? v.getAsDouble() : fallback;', to: 'return v.isPresent() && Double.isFinite(v.getAsDouble()) ? v.getAsDouble() : 0.0;', expect: 'TargetNumberTest' },
  { name: 'heddle area box one block short', mod: 'heddle', file: HEDDLE + 'activity/ActivitiesImpl.java',
    from: 'at.x - (b.maxX() + 1)', to: 'at.x - b.maxX()', expect: 'AnchorDistanceTest' },
  { name: 'heddle followed entity held to its first dimension', mod: 'heddle', file: HEDDLE + 'activity/ActivitiesImpl.java',
    from: '        if (anchor.entity().isPresent()) {', to: '        if (!dimension.equals(anchor.dimension())) return Double.NaN;\n        if (anchor.entity().isPresent()) {', expect: 'AnchorDistanceTest' },
  // the yaw moved from target/TargetsImpl.java to api/AnchorFrames.vanillaFrame in Heddle 0.10.0 (B-141); B-157 re-pointed it
  { name: 'heddle entity frame turns the wrong way', mod: 'heddle', file: HEDDLE + 'api/AnchorFrames.java',
    from: 'Math.toRadians(-yawDegrees)', to: 'Math.toRadians(yawDegrees)', expect: 'FrameAndDistanceTest' },
  { name: 'heddle beat ahead on the clock alone', mod: 'heddle', file: HEDDLE + 'timed/BeatLedger.java',
    from: 'if (b > Math.max(currentBeat(now), currentBeatReal(nanos)) + 1) return RUNS_AHEAD;', to: 'if (b > currentBeat(now) + 1) return RUNS_AHEAD;', expect: 'BeatLedgerTest' },
  { name: 'heddle describer lines out of order', mod: 'heddle', file: HEDDLE + 'describe/DescribersImpl.java',
    from: 'for (final Component c : got) if (c != null) out.add(c);', to: 'for (final Component c : got) if (c != null) out.add(0, c);', expect: 'DescribersTest' },
  { name: 'heddle zone watch notices one change again and again', mod: 'heddle', file: HEDDLE + 'zone/WatchGrid.java',
    from: 'expected[index] = found;', to: '/* not updated */', expect: 'ZoneWatchTest' },
  { name: 'heddle zone watch notices a position never seen', mod: 'heddle', file: HEDDLE + 'zone/WatchGrid.java',
    from: 'if (was == null || was == found) return null;', to: 'if (was == found) return null; if (was == null) return found;', expect: 'ZoneWatchTest' },
  { name: 'heddle zone watch keeps the turn for ever', mod: 'heddle', file: HEDDLE + 'zone/ZoneWatchesImpl.java',
    from: '            rem -= take;', to: '', expect: 'ZoneWatchTest' },
  { name: 'heddle zone watch passes the turn after one tick', mod: 'heddle', file: HEDDLE + 'zone/ZoneWatchesImpl.java',
    from: 'return new Turn(share, i, rem);', to: 'return new Turn(share, (i + 1) % n, -1);', expect: 'ZoneWatchTest' },
  { name: 'heddle zone watch keeps causes for ever', mod: 'heddle', file: HEDDLE + 'zone/CauseBook.java',
    from: 'return n != null && n.until() >= now ? n : null;', to: 'return n;', expect: 'ZoneWatchTest' },
  // B-138: the timing readout's clock (Heddle) and the word for a run whose tool is gone (Knack)
  { name: 'heddle beat time on the wrong side', mod: 'heddle', file: HEDDLE + 'timed/BeatClock.java',
    from: 'return nanos - Math.round((ticksAt(nanos) - beatTicks) * NANOS_PER_TICK);', to: 'return nanos + Math.round((ticksAt(nanos) - beatTicks) * NANOS_PER_TICK);', expect: 'TimingReadoutTest' },
  { name: 'heddle clock reads nothing before its last advance', mod: 'heddle', file: HEDDLE + 'timed/BeatClock.java',
    from: 'final long extra = paused ? 0 : nanos - lastNanos;', to: 'final long extra = paused || nanos <= lastNanos ? 0 : nanos - lastNanos;', expect: 'TimingReadoutTest' },
  { name: 'heddle calibration keeps its slips', mod: 'heddle', file: HEDDLE + 'timed/Calibration.java',
    from: 'if (Math.abs(t - median) <= limit) kept.add(t);\n            else dropped++;', to: 'kept.add(t);', expect: 'CalibrationTest' },
  { name: 'heddle calibration trusts an uneven round', mod: 'heddle', file: HEDDLE + 'timed/Calibration.java',
    from: 'if (kept.spread() > MAX_SPREAD_MS) {', to: 'if (false) {', expect: 'CalibrationTest' },
  { name: 'running elsewhere names the tool\'s own knack', file: JAVA + 'act/Activation.java',
    from: 'if (carried.isPresent() && carried.get().equals(k)) continue;', to: '', expect: 'RunningElsewhereTest' },
  { name: 'a tool on an activated knack ends the running mode', file: JAVA + 'act/Activation.java',
    from: 'if (carried.isPresent() && carriedActivated) return Optional.empty();', to: '', expect: 'ModeToEndTest' },
  // pull request 203: five fixes from a bug hunt
  { name: 'a number a hair past its top edge is refused', file: JAVA + 'behaviour/shared/Fields.java',
    from: 'v > max + EDGE', to: 'v > max', expect: 'RampTest' },
  { name: 'a file that is not JSON is only logged', file: JAVA + 'data/DefinitionsLoader.java',
    from: 'unread.put(kind + id, kind + id + ": the file could not be read (" + ex + ")");', to: 'LOG.error("{}", ex.toString());', expect: 'DefinitionsLoaderTest' },
  { name: 'a tool type\'s refusal replaces its knack\'s', file: JAVA + 'data/Definitions.java',
    from: 'refused.put("tool type " + e.getKey(), r.error().get().message());', to: 'refused.put("knack " + e.getKey(), r.error().get().message());', expect: 'DefinitionsLoaderTest' },
  { name: 'remove by knack stops at the first slot', file: JAVA + 'rule/KnackRules.java',
    from: '            after = after.without(e.getKey());', to: '            after = after.without(e.getKey());\n            break;', expect: 'OutcomesTest' },
  { name: 'remove ends the mode of a knack another slot holds', file: JAVA + 'rule/KnackRules.java',
    from: 'takenOff.stream().filter(k -> !inEffect.contains(k)).toList()', to: 'takenOff', expect: 'OutcomesTest' },
  { name: 'one world\'s definitions reach the next', file: JAVA + 'run/Lifecycle.java',
    from: 'definitions.serverStopped();', to: 'definitions.dropPrevious();', expect: 'LifecycleTest' },
  // 0.4.3: what the bug hunt suspected
  { name: 'a quiet client goes on mining', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (destroying && swinging) mined(clock);', to: 'if (destroying) mined(clock);', expect: 'RampTest' },
  { name: 'a swing with no block is mining', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'if (destroying && swinging) mined(clock);', to: 'if (swinging) mined(clock);', expect: 'RampTest' },
  { name: 'a lapse forgets the block under way', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: '            destroying = under;\n', to: '', expect: 'RampTest' },
  { name: 'a swing is remembered a tick too long', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: '-(SWING_TICKS + 0.5f)', to: '-(SWING_TICKS + 1.5f)', expect: 'RampTest' },
  { name: 'a tool with no attack speed always mines', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'Float.isFinite(delay) ? strengthThen <= 0 : arm', to: 'strengthThen <= 0', expect: 'RampTest' },
  { name: 'a refused break goes on as mining', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'destroying = !atOnce;', to: 'destroying = true;', expect: 'RampTest' },
  { name: 'a late abort restarts the grace', file: JAVA + 'behaviour/ramp/RampMining.java',
    from: 'else if (clock - lastMined <= 1) lastMined = clock;', to: 'else lastMined = clock;', expect: 'RampTest' },
  { name: 'new tags keep the old answers', file: JAVA + 'resolve/ResolutionCache.java',
    from: '        map.clear();\n', to: '', expect: 'CacheAndSidesTest' },
];

function args() {
  const a = process.argv.slice(2);
  const opt = (n) => { const i = a.indexOf(n); return i >= 0 ? a[i + 1] : undefined; };
  return { only: opt('--only'), java: opt('--java') };
}

// -P<id>Jar for every optional mod a suite mod compiles against (Gradle evaluates every subproject, so Qualia's Jade and
// EMI too): the installed jars, by mod ID in the main folder's reference/modlist.csv, as tools/suite.js does.
function compileJarArgs() {
  const main = mainFolder();
  const csv = fs.readFileSync(path.join(main, 'reference', 'modlist.csv'), 'utf8').split(/\r?\n/);
  const header = csv[0].split(',').map((h) => h.replace(/"/g, ''));
  const col = (n) => header.indexOf(n);
  const ids = [...new Set(SUITE_MODS.flatMap((m) => m.compileAgainst || []))];
  return ids.map((id) => {
    const row = csv.slice(1).map((l) => (l.match(/"([^"]*)"/g) || []).map((x) => x.slice(1, -1)))
      .find((f) => (f[col('mod_ids')] || '').split(/[;, ]+/).includes(id) && f[col('enabled')] === 'True');
    if (!row) throw new Error(`knack-mutants: ${id} is not an enabled mod in the main folder's modlist.csv`);
    return `-P${id}Jar=${path.join(main, 'minecraft', 'mods', row[col('file')]).split(path.sep).join('/')}`;
  });
}

function copySuite(dir, suite = path.join(ROOT, 'suite')) {
  const spike = path.join(suite, 'spike');
  const skip = new Set(['build', '.gradle', 'run']);
  // build output sits at the suite's top or a mod's top; a Java package of the same name (Knack's run/) is copied
  const outputAt = (src) => skip.has(path.basename(src)) && path.relative(suite, src).split(path.sep).length <= 2;
  fs.cpSync(suite, dir, { recursive: true, filter: (src) => path.resolve(src) !== spike && !outputAt(src) });
}

// the Gradle test tasks of the mods named (a mutant's `mod`, default knack)
function knackTests(jdk, dir, jars, mods = ['knack']) {
  const wrapper = path.join(dir, 'gradlew.bat');
  const home = jdk.home.split(path.sep).join('/');
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${home}`, '-PsourceTree=unstamped', ...jars, ...mods.map((m) => `:${m}:test`)];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = withBuildSlot('knack mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[wrapper, ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 }), { keep: true, minutes: PIECE_MINUTES });
  return { status: r.status, timedOut: r.timedOut, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  const jdk = findJdk(opts.java);
  const jars = compileJarArgs();
  const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'knack-mutants-'));
  let failed = 0;
  try {
    // the clean copy first: a mutant's failure means nothing if the tests fail without it
    const clean = path.join(base, 'clean');
    copySuite(clean);
    const c = knackTests(jdk, clean, jars, [...new Set(chosen.map((m) => m.mod || 'knack'))]);
    if (c.status !== 0) {
      console.log(c.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error('knack-mutants: the clean copy\'s tests fail; fix them first');
    }
    console.log('knack-mutants: the clean copy passes');
    chosen.forEach((m, i) => {
      const dir = path.join(base, `m${i}`);
      copySuite(dir, clean); // not the folder again: a merge into it meanwhile would test code the clean run never saw
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      if (text.split(m.from).length !== 2) throw new Error(`knack-mutants: "${m.name}": the text to replace is not in ${m.file} exactly once`);
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = knackTests(jdk, dir, jars, [m.mod || 'knack']);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) failed++;
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${r.timedOut ? '; it ran past its time limit' : r.status === 0 ? '; every test passed' : ''})`);
      fs.rmSync(dir, { recursive: true, force: true });
    });
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (failed) {
    console.log(`knack-mutants: ${failed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`knack-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

try {
  main();
} catch (e) {
  console.error(e.message);
  process.exit(e.exit || 2);
}
