// World Preview's map held against the worlds that its seeds make, with the pack's server. See README.md.
//
//   node run.js build                 compile the test mod (in a build slot). First: node tools/fixes.js build
//   node run.js <run> [<run> ...]     play these runs (they wait for a pack slot, up to --wait minutes, default 900)
//   node run.js judge [<run> ...]     judge the results that are there (default: the runs that must hold)
//
// Runs: the names in RUNS below. A run is judged as soon as it has ended, too.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { withBuildSlot } = require(path.join(env.repo, 'tools/headless-slots.js'));

/** order: the seeds whose maps are drawn, in this order; world: the seed of the world made afterwards; off: fixes left out. */
const RUNS = {
  second: { order: '123', world: 2 },
  first: { order: '312', world: 3, many: 8 },
  untouched: { order: '', world: 2 },
  'fault-land': { order: '123', world: 2, off: ['world_preview_own_land'], fails: 'land' },
  'fault-announced': { order: '123', world: 2, off: ['world_preview_quiet_server'], fails: 'announced' },
  'fault-world': { order: '123', world: 2, off: ['world_preview_running_world'], fails: 'world' },
  'fault-reading': { order: '123', world: 2, off: ['world_preview_one_reading'], fails: 'readings' },
  'as-it-was': { order: '123', world: 2, off: ['world_preview_own_land', 'world_preview_quiet_server', 'world_preview_running_world', 'world_preview_one_reading'], fails: 'land' },
};
const MUST = ['second', 'first', 'untouched'];
/** So many fixes are for World Preview. world_preview_put_away and world_preview_cooked_tags stay on in every run: without the first no map can be closed beside C2ME. */
const FIXES = 7;
const SEEDS = ['20261231', '-7340915526687421', '4711'];

const argv = process.argv.slice(2);
const wait = argv.includes('--wait') ? argv.splice(argv.indexOf('--wait'), 2)[1] : '900';
const work = path.join(env.repo, 'local/temp/world-preview');
const mods = path.join(env.main, 'minecraft/mods');
const slash = (p) => p.split(path.sep).join('/');
fs.mkdirSync(work, { recursive: true });

function one(dir, test, hint) {
  const hit = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => test.test(f)) : [];
  if (hit.length !== 1) env.fail(`${hit.length} jars in ${dir} match ${test}${hint}`);
  return path.join(dir, hit[0]);
}
const version = /^mod_version=([\d.]+)\s*$/m.exec(fs.readFileSync(path.join(env.repo, 'fixes/gradle.properties'), 'utf8'))[1];
const fixes = () => one(path.join(env.repo, 'fixes/build/libs'), new RegExp(`^faetouched_fixes-${version.split('.').join('\\.')}\\.jar$`), ': run node tools/fixes.js build');
const preview = () => one(mods, /^world_preview-.*\.jar$/, '');
const proof = path.join(work, 'landproof.jar');

function build() {
  const merged = one(path.join(env.main, 'suite/heddle/build/moddev/artifacts'), /-merged\.jar$/, ': run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first');
  const { version: forge } = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged');
  const jar = (tool, args, cwd) => {
    const r = spawnSync(path.join(env.jdk, 'bin', tool), args, { cwd, encoding: 'utf8' });
    if (r.status !== 0) env.fail(`${tool} failed\n${String(r.stderr || r.error).slice(0, 12000)}`);
  };
  jar('jar.exe', ['xf', path.join(env.libraries, 'net/neoforged/neoforge', forge, `neoforge-${forge}-installer.jar`), 'version.json'], work);
  const libraries = JSON.parse(fs.readFileSync(path.join(work, 'version.json'), 'utf8')).libraries.map((l) => path.join(env.libraries, l.downloads.artifact.path));
  const game = JSON.parse(fs.readFileSync(path.join(env.prism, 'meta/net.minecraft/1.21.1.json'), 'utf8')).libraries.filter((l) => l.downloads && l.downloads.artifact)
    .map((l) => { const [g, n, v] = l.name.split(':'); return path.join(env.libraries, ...g.split('.'), n, v, `${n}-${v}.jar`); });
  const cp = [merged, preview(), fixes(), ...new Set([...libraries, ...game])].filter((j) => fs.existsSync(j));
  const src = path.join(__dirname, 'mod/src'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const files = fs.readdirSync(src, { recursive: true }).filter((f) => f.endsWith('.java')).map((f) => `"${slash(path.join(src, f))}"`);
  // without a source path javac takes the game's own .java files out of the merged jar and compiles those too
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(src)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...files].join('\n'));
  jar('javac.exe', ['@' + args]);
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  jar('jar.exe', ['--create', '--file', proof, '-C', out, '.']);
  console.log('built ' + proof);
}

function play(name) {
  const run = RUNS[name], commands = path.join(work, 'commands.json'), results = path.join(work, name);
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'landproof', waitFor: '\\[landproof\\] (done|FAILED)', failOn: '\\[landproof\\] FAILED', timeoutMin: 25 }]));
  const props = { 'landproof.order': run.order || '0', 'landproof.world': run.world, 'landproof.many': run.many || 0 };
  for (const id of run.off || []) props[`faetouched.fixes.${id}`] = 'false';
  const r = spawnSync(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', '--tier', 'full', '--memory', '8', '--mods', mods, '--drop-mod', 'faetouched_fixes', '--extra-mod', fixes(), '--extra-mod', preview(), '--extra-mod', proof,
    '--seed', SEEDS[run.world - 1], ...Object.entries(props).flatMap(([k, v]) => ['--jvm-prop', `${k}=${v}`]),
    '--commands', commands, '--collect-dir', results, '--report', path.join(work, `report-${name}.md`), '--wait', wait, '--timeout', '45'],
  { cwd: env.repo, stdio: 'inherit', windowsHide: true });
  return r.status;
}

const read = (name) => {
  const dir = path.join(work, name);
  const f = fs.existsSync(dir) ? fs.readdirSync(dir, { recursive: true }).find((x) => path.basename(x) === 'land.json') : null;
  return f ? JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')) : null;
};

/** How many of the places have another biome somewhere from top to bottom. */
const places = (a, b) => a.reduce((n, column, i) => n + (column.some((id, k) => id !== b[i][k]) ? 1 : 0), 0);
const starts = (a, b) => [...new Set([...Object.keys(a), ...Object.keys(b)])].filter((k) => a[k] !== b[k]);

/** The facts of one run: [group, what, holds, figures]. */
function facts(name) {
  const r = read(name), out = [];
  if (!r) return [['run', 'the run left a result', false, '']];
  const say = (group, what, holds, figures) => out.push([group, what, holds, figures === undefined ? '' : String(figures)]);
  say('run', 'the world has the seed it was given', r.seed === SEEDS[RUNS[name].world - 1], r.seed);
  const off = RUNS[name].off || [], asleep = r.fixes.filter((f) => f.endsWith(' off')).map((f) => f.split(' ')[0]);
  say('run', 'every fix for World Preview is at work, but those left out', r.fixes.length === FIXES && asleep.sort().join() === [...off].sort().join(), r.fixes.join(', '));
  const broken = r.maps.filter((m) => m.error);
  say('run', 'every map was drawn', !broken.length, broken.length ? broken.map((m) => `${m.when} ${m.seed} ${m.dimension}: ${m.error.split('\n').slice(0, 2).join(' ')}`).join('; ') : `${r.maps.length} maps`);
  const maps = r.maps.filter((m) => m.places && m.dimension === 'overworld');
  const own = maps.filter((m) => m.seed === r.seed);
  for (const m of own) {
    say('land', `the map of the world's seed, drawn ${m.when} (number ${maps.filter((x) => x.when === m.when).indexOf(m) + 1}), against the made world`, places(m.places, r.made) === 0, `${places(m.places, r.made)} of ${r.made.length} places differ`);
    const off = m.high.map((h, i) => Math.abs(h - r.high[i])).filter((d) => d > 0);
    say('land', `its heights (${m.when})`, !off.length, `${off.length} of ${m.high.length} differ${off.length ? ', by up to ' + Math.max(...off) : ''}`);
    const s = starts(m.structures, r.structures);
    say('other', `its structures (${m.when})`, !s.length, `${s.length} of ${Object.keys(r.structures).length} chunks differ${s.length ? ': ' + s.slice(0, 3).map((k) => `${k} map ${m.structures[k]} world ${r.structures[k]}`).join(' | ') : ''}`);
  }
  for (const m of maps.filter((x) => x.when === 'beside')) {
    const t = maps.find((x) => x.when === 'title' && x.seed === m.seed);
    if (t) say('land', `the map of ${m.seed} is the same with no world and beside one`, places(m.places, t.places) === 0, `${places(m.places, t.places)} differ`);
  }
  for (const m of maps.filter((x) => x.when === 'title' && x.seed !== r.seed)) say('run', `control: the map of ${m.seed} is another land`, places(m.places, r.made) > r.made.length / 4, `${places(m.places, r.made)} of ${r.made.length} differ`);
  for (const d of ['nether', 'end']) {
    const m = r.maps.find((x) => x.places && x.dimension === `the_${d}`);
    if (m) say('other', `the map of the ${d}`, places(m.places, r[`the_${d}`]) === 0, `${places(m.places, r[`the_${d}`])} of ${m.places.length} places differ`);
  }
  // the same seed in a game of its own: a world must not know which maps were looked at before it
  if (!RUNS[name].order) say('run', 'there is a run with maps whose world has this seed', Object.keys(RUNS).some((o) => o !== name && !RUNS[o].off && (read(o) || {}).seed === r.seed), 'without one this run says nothing');
  for (const o of Object.keys(RUNS)) {
    const other = o !== name && !RUNS[o].off && read(o);
    if (!other) continue;
    if (other.seed === r.seed) say('land', `the world is the one that the run "${o}" made of this seed`, places(other.made, r.made) === 0 && !starts(other.structures, r.structures).length, `${places(other.made, r.made)} places differ`);
    for (const m of maps.filter((x) => x.when === 'title' && x.seed === other.seed && other.seed !== r.seed)) say('land', `the map of ${m.seed} against its world, made in the run "${o}"`, places(m.places, other.made) === 0, `${places(m.places, other.made)} differ`);
  }
  if (maps.length) {
    say('announced', 'no stand-in was announced to the mods', r.announced === 0, `${r.announced} times`);
    say('announced', 'the game\'s current server and all server settings stay the world\'s', !r.changed.some((c) => /current server|the settings/.test(c)), r.changed.filter((c) => /current server|the settings/.test(c)).slice(0, 4).join('; '));
    const known = r.changed.filter((c) => !/current server|the settings/.test(c));
    say('world', 'what the other mods know of the world, and of the data read last, stays', !known.length, [...new Set(known.map((c) => c.replace(/ after the map of .*/, '')))].join('; '));
    say('world', 'Wover writes into the world\'s own folder', r.woverSaves.length > 0, r.woverSaves.join(', '));
    say('land', 'a map that is drawn while the world makes land stays right', r.roundsBeside > 0 && r.roundsWrong === 0, `${r.roundsWrong} of ${r.roundsBeside} rounds wrong`);
    say('readings', 'the data is read once for each map', r.maps.every((m) => m.error || m.readings === 1), r.maps.map((m) => m.readings).join(' '));
    say('run', 'the world went on meanwhile', r.ticks > 100, `${r.ticks} ticks, ${r.notes} notes compared`);
  }
  return out;
}

function judge(names) {
  let bad = 0;
  for (const name of names) {
    const all = facts(name), fails = RUNS[name].fails, r = read(name);
    const unplayed = MUST.filter((o) => o !== name && !read(o));
    console.log(`\n${name}${RUNS[name].off ? ` (without ${RUNS[name].off.join(', ')})` : ''}`);
    for (const [group, what, holds, figures] of all) console.log(`  ${holds ? 'ok  ' : 'FAIL'} ${what}${figures ? ': ' + figures : ''}`);
    if (unplayed.length) console.log(`  --   not compared with ${unplayed.join(' and ')}: not played yet`);
    if (r) for (const m of r.maps) console.log(`       ${m.when} ${m.seed} ${m.dimension}: read ${m.msRead} ms, made ${m.msMake} ms, 1200 samples ${m.msSample} ms`);
    if (r && r.memory) console.log(`       memory after each further map (MB, threads): ${r.memory.map((x) => x.join('/')).join(' ')}`);
    const failed = all.filter(([group, , holds]) => !holds && group !== 'other').map(([group]) => group);
    const good = fails ? failed.includes(fails) : !failed.length;
    if (!good) bad++;
    console.log(fails ? `  ${good ? 'ok  ' : 'FAIL'} the planted fault is seen by its own check (${fails}); also: ${[...new Set(failed)].filter((g) => g !== fails).join(', ') || 'nothing'}` : `  ${good ? 'all hold' : `${failed.length} do not hold`}`);
  }
  return bad ? 1 : 0;
}

const names = argv.filter((a) => RUNS[a]);
if (argv.some((a) => !RUNS[a] && !['build', 'judge'].includes(a))) env.fail(`runs: ${Object.keys(RUNS).join(', ')}`);
if (argv[0] === 'judge') process.exit(judge(names.length ? names : MUST));
if (argv[0] === 'build' || !fs.existsSync(proof)) withBuildSlot('javac of prototypes/world-preview', build);
for (const name of names) {
  const code = play(name);
  if (code !== 0) console.log(`the run ${name} ended with ${code}`);
  if (code === 2 || code === 75) process.exit(code);
}
if (names.length) process.exit(judge(names));
