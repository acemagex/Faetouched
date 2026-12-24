#!/usr/bin/env node
// Anneal's rule mutants: proves that the plain tests catch each rule of the heat, the blows and the data readers that could
// break silently. One copy of suite/ in the temporary folder takes each mutant in turn: one replacement, which must occur
// exactly once, a run of Anneal's tests alone, which must fail in the test class the mutant names, and the file put back.
// The clean copy runs first and must pass.
//
//   node tools/anneal-mutants.js [--only <name prefix>] [--java <JDK folder>]
//
// About 15 s a mutant on this machine, after the first build of the copy.

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { copySuite } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'anneal/src/main/java/dev/acemagex/anneal/';

const MUTANTS = [
  { name: 'a hearth works a pull out from the last stored reading of the fire', file: JAVA + 'rules/Fire.java',
    from: 'soak, extra(blaze, piece.at()), fade)', to: 'soak, blaze.extra(), fade)', expect: 'CourseTest' },
  { name: 'an unattended hearth can burn', file: JAVA + 'rules/Fire.java',
    from: 'Math.min(steady, metal.burnsFrom() - SHORT_OF_BURNING)', to: 'steady', expect: 'CourseTest' },
  { name: 'the bellows take pulls without end', file: JAVA + 'rules/Fire.java',
    from: 'Math.min(most, extra(blaze, now) + pull)', to: 'extra(blaze, now) + pull', expect: 'FireTest' },
  { name: 'a stroke can be cut short', file: JAVA + 'rules/Fire.java',
    from: 'now - blaze.at() >= stroke || now < blaze.at()', to: 'true', expect: 'FireTest' },
  { name: 'the fire has no form for a fade as long as the soak', file: JAVA + 'rules/Course.java',
    from: 'return Math.abs(fade - soak) < 1e-6 * soak;', to: 'return false;', expect: 'CourseTest' },
  { name: 'the count of burning ticks misses the turn', file: JAVA + 'rules/Course.java',
    from: 'final double turn = course.turn();', to: 'final double turn = Double.NaN;', expect: 'CourseTest' },
  { name: 'the count of burning ticks is one off', file: JAVA + 'rules/Course.java',
    from: 'return atFirst ? same - first + 1 : last - other + 1;', to: 'return atFirst ? same - first : last - other + 1;', expect: 'CourseTest' },
  { name: 'a clock behind the reading heats the piece', file: JAVA + 'rules/Piece.java',
    from: 'return now <= at ? degrees : course.at(now - at);', to: 'return course.at(now - at);', expect: 'CourseTest' },
  { name: 'burning goes on past the limit', file: JAVA + 'rules/Piece.java',
    from: 'Math.min(shaping.burn().most(), burnt + Course.above', to: 'Math.max(0, burnt + Course.above', expect: 'PieceTest' },
  { name: 'a piece burnt to its limit is lost once cool', file: JAVA + 'rules/Piece.java',
    from: 'spent(shaping) && metal.band(degrees).burns()', to: 'spent(shaping)', expect: 'PieceTest' },
  { name: 'a piece is taken at the first word', file: JAVA + 'rules/Piece.java',
    from: 'at - told >= shaping.burn().most() - shaping.burn().warn()', to: 'true', expect: 'PieceTest' },
  { name: 'a warning goes over to the next burning', file: JAVA + 'rules/Piece.java',
    from: 'metal.band(is).burns() || seen >= shaping.burn().most() ? told : UNTOLD', to: 'told', expect: 'PieceTest' },
  { name: 'a limit passed unseen keeps the older word', file: JAVA + 'rules/Piece.java',
    from: 'kept(is, burnt, metal, shaping)', to: 'kept(is, all, metal, shaping)', expect: 'PieceTest' },
  { name: 'a word from a clock ahead of this one counts', file: JAVA + 'rules/Piece.java',
    from: 'told <= now ? kept(', to: 'true ? kept(', expect: 'PieceTest' },
  { name: 'a moment under white gives a piece at its limit a word of its own', file: JAVA + 'rules/Piece.java',
    from: 'metal.band(is).burns() || seen >= shaping.burn().most() ? told', to: 'metal.band(is).burns() ? told', expect: 'SmithsTest' },
  { name: 'a piece at its limit is not told once it burns no more', file: JAVA + 'rules/Piece.java',
    from: '!metal.band(degrees).burns() && !spent(shaping)) return this;', to: '!metal.band(degrees).burns()) return this;', expect: 'PieceTest' },
  { name: 'a warning is forgotten out of the fire', file: JAVA + 'rules/Piece.java',
    from: 'heats, true, blows, cracks, told);', to: 'heats, true, blows, cracks, UNTOLD);', expect: 'PieceTest' },
  { name: 'every word is the first', file: JAVA + 'rules/Piece.java',
    from: 'if (told != UNTOLD || burnt <', to: 'if (burnt <', expect: 'PieceTest' },
  { name: 'metal too hot is called too cold', file: JAVA + 'rules/Metal.java',
    from: 'bands.subList(0, i).stream().anyMatch(Band::works)', to: 'false', expect: 'PieceTest' },
  { name: 'a client is sent another pace of cooling', file: JAVA + 'data/MetalFile.java',
    from: 'new Air(m.air(), m.slow())', to: 'new Air(m.air(), m.slow() + 1)', expect: 'CourseTest' },
  { name: 'a number loses what is after its point', file: JAVA + 'data/Strict.java',
    from: 'v == Math.rint(v) ? DataResult.success((int) (double) v)', to: 'true ? DataResult.success((int) (double) v)', expect: 'DefinitionsTest' },
  { name: 'a file that is no JSON is not counted', file: JAVA + 'data/Definitions.java',
    from: 'files.unread().forEach(refuse);', to: 'files.unread().forEach(log);', expect: 'DefinitionsTest' },
  { name: 'taking a piece out begins a heat', file: JAVA + 'rules/Piece.java',
    from: 'return new Piece(degrees, at, burnt, heats, true, blows, cracks, told);', to: 'return new Piece(degrees, at, burnt, heats + 1, true, blows, cracks, told);', expect: 'PieceTest' },
  { name: 'the score of a finished blade shows as a raw key', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"quale.anneal.forging"', to: '"quale.anneal.forged"', expect: 'LangTest' },
  { name: 'a sound has no subtitle', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"anneal.subtitle.sparks"', to: '"anneal.subtitle.spark"', expect: 'LangTest' },
  { name: 'the last warning before a piece breaks shows as a raw key', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"anneal.strike.cracked.near"', to: '"anneal.strike.cracked.close"', expect: 'LangTest' },
  { name: 'every blow is a heat', file: JAVA + 'rules/Piece.java',
    from: 'fresh ? heats + 1 : heats, false, blows + 1', to: 'heats + 1, false, blows + 1', expect: 'PieceTest' },
  { name: 'a cold blow shapes', file: JAVA + 'rules/Piece.java',
    from: 'heats, fresh, blows, cracks + 1, word)', to: 'heats, fresh, blows + 1, cracks + 1, word)', expect: 'PieceTest' },
  { name: 'one crack more is borne', file: JAVA + 'rules/Piece.java',
    from: 'next.cracks() >= shaping.crack().most()', to: 'next.cracks() > shaping.crack().most()', expect: 'PieceTest' },
  { name: 'a blow takes no heat', file: JAVA + 'rules/Piece.java',
    from: 'Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill())', to: 'degrees', expect: 'PieceTest' },
  { name: 'a blow can cool a piece below the air', file: JAVA + 'rules/Piece.java',
    from: 'Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill())', to: 'degrees - shaping.chill()', expect: 'PieceTest' },
  { name: 'heats cost nothing', file: JAVA + 'rules/Shaping.java',
    from: 'forging.perHeat() * Math.max(0, piece.heats() - forging.heats())', to: '0', expect: 'PieceTest' },
  { name: 'cracks cost nothing', file: JAVA + 'rules/Shaping.java',
    from: 'forging.perCrack() * piece.cracks()', to: '0', expect: 'PieceTest' },
  { name: 'the colour jumps at an edge', file: JAVA + 'rules/Metal.java',
    from: 'if (blend <= 0) return degrees >= from ? 1 : 0;', to: 'if (true) return degrees >= from ? 1 : 0;', expect: 'PieceTest' },
  { name: 'an unknown key passes', file: JAVA + 'data/Strict.java',
    from: 'if (own == null) wrong.add(', to: 'if (own == null) System.out.println(', expect: 'DefinitionsTest' },
  { name: 'the other spelling is not known', file: JAVA + 'data/Strict.java',
    from: 'Spelling.other(key).filter(known::contains).orElse(null)', to: 'null', expect: 'DefinitionsTest' },
  { name: 'both spellings pass', file: JAVA + 'data/Strict.java',
    from: 'else if (!seen.add(own)) wrong.add(', to: 'else if (!seen.add(own)) System.out.println(', expect: 'DefinitionsTest' },
  { name: 'bands in any order', file: JAVA + 'data/MetalFile.java',
    from: 'if (b.from() <= under.from()) {', to: 'if (false) {', expect: 'DefinitionsTest' },
  { name: 'a danger never shown', file: JAVA + 'data/WorkFile.java',
    from: 'validate(l -> l.warn() < l.limit()', to: 'validate(l -> true', expect: 'DefinitionsTest' },
  { name: 'a work of a metal that did not load', file: JAVA + 'data/Definitions.java',
    from: 'if (!metals.containsKey(w.metal()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'two works of one blank', file: JAVA + 'data/Definitions.java',
    from: 'if (blanks.containsKey(w.blank()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a finish that cannot be read passes', file: JAVA + 'data/Definitions.java',
    from: 'read.isError() ? read.error().map(DataResult.Error::message) : end.error().map(DataResult.Error::message)', to: 'read.error().map(DataResult.Error::message)', expect: 'DefinitionsTest' },
  { name: 'a finish whose conditions fail is read all the same', file: JAVA + 'data/Definitions.java',
    from: 'if (!holds.test(json.getAsJsonObject())) return', to: 'if (false) return', expect: 'DefinitionsTest' },
  { name: 'a component sent short', file: JAVA + 'piece/PieceState.java',
    from: 'buf.writeVarInt(p.cracks());', to: 'buf.writeVarInt(0);', expect: 'PieceStateTest' },
  { name: 'a warning is not saved', file: JAVA + 'piece/PieceState.java',
    from: '.forGetter(Piece::told)', to: '.forGetter(p -> Piece.UNTOLD)', expect: 'PieceStateTest' },
  { name: 'the strike step rounds its interval down', file: JAVA + 'strike/StrikeStep.java',
    from: 'Strict.whole(1, 100).optionalFieldOf("interval", 5)', to: 'Codec.intRange(1, 100).optionalFieldOf("interval", 5)', expect: 'StrikeSettingsTest' },
];

const USAGE = `usage: node tools/anneal-mutants.js [--only <name prefix>] [--java <JDK folder>]
With no option, all ${MUTANTS.length} mutants run, about 15 s each.`;

function args() {
  const a = process.argv.slice(2);
  if (a.includes('--help') || a.includes('-h')) return { help: true };
  const opts = {};
  for (let i = 0; i < a.length; i += 2) {
    if (a[i] !== '--only' && a[i] !== '--java') throw new Error(`anneal-mutants: unknown option ${a[i]}\n${USAGE}`);
    if (!a[i + 1] || a[i + 1].startsWith('--')) throw new Error(`anneal-mutants: ${a[i]} needs a value\n${USAGE}`);
    opts[a[i].slice(2)] = a[i + 1];
  }
  return opts;
}

function annealTests(jdk, dir) {
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${jdk.home.split(path.sep).join('/')}`, '-PsourceTree=unstamped', ':anneal:test'];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = withBuildSlot('anneal mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[path.join(dir, 'gradlew.bat'), ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 }), { keep: true, minutes: PIECE_MINUTES });
  return { status: r.status, timedOut: r.timedOut, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  if (opts.help) return console.log(USAGE);
  const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  if (!chosen.length) throw new Error(`anneal-mutants: no mutant's name starts with "${opts.only}"`);
  const stale = MUTANTS.filter((m) => fs.readFileSync(path.join(ROOT, 'suite', m.file), 'utf8').split(m.from).length !== 2);
  if (stale.length) throw new Error(`anneal-mutants: the text to replace is not in its file exactly once:\n${stale.map((m) => `  ${m.name} (${m.file})`).join('\n')}`);
  const jdk = findJdk(opts.java);
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'anneal-mutants-'));
  const dir = path.join(base, 'suite');
  let missed = 0;
  try {
    copySuite(path.join(ROOT, 'suite'), dir);
    const clean = annealTests(jdk, dir);
    if (clean.status !== 0) {
      console.log(clean.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error("anneal-mutants: the clean copy's tests fail; fix them first");
    }
    console.log('anneal-mutants: the clean copy passes');
    for (const m of chosen) {
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = annealTests(jdk, dir);
      fs.writeFileSync(file, text);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) missed++;
      const why = r.timedOut ? '; it ran past its time limit' : r.status === 0 ? '; every test passed' : /error: /.test(r.out) ? '; it did not compile' : '';
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${caught ? '' : why})`);
    }
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (missed) {
    console.log(`anneal-mutants: ${missed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`anneal-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

try {
  main();
} catch (e) {
  console.error(e.message);
  process.exit(e.exit || 2);
}
