#!/usr/bin/env node
// suite-server: the job of that name in tools/jobs.js, the same on this PC and on GitHub's machines. It builds the
// suite's mods, holds their jars to the rules, then starts them on bare servers (tools/suite.js server --bare): all
// together, Heddle alone, and each mod with only what it requires.
//
//   node tools/suite-server.js
//   node tools/suite-server.js --faults <mod> [--only <name prefix>] [--part <n>/<of>]
//   node tools/suite-server.js --rows <mod>
//
// The second is one mod's planted faults (tools/suite.js world-faults): each must fail its own row on a bare server.
// The third is only the rows those faults use, on the code as it is: each must pass.
//
// Its servers run as one series (tools/headless-test.js series), so they queue once and not some twenty times.
// It accepts no licence: a server starts only where someone has accepted Minecraft's already. On GitHub's machines
// .github/workflows/twin.yml does that, on the author's word; nothing here passes it on.
//
// An outside mod that a suite mod requires (LDLib2, Dynamic Trees) comes from the pack's mods folder. GitHub's machine
// has none, so there Gradle's download of the same file stands in. Each one's SHA-1 is printed, and the comparison of
// the two sides reads it as a verdict: two different files can't pass for one.
// Exit: 0 all passed, 1 a rule or a server failed, 75 it got no slot in time, anything else is no result.
// Test: node tools/test-suite-server.js

const fs = require('fs');
const os = require('os');
const path = require('path');
const crypto = require('crypto');
const { spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const MINUTES = 30; // the most a series may ask for; some twenty servers of about half a minute each

/** The file name the pack's mod list gives a mod that is switched on. */
function jarName(modlist, id) {
  const row = modlist.split(/\r?\n/).map((l) => (l.match(/"([^"]*)"/g) || []).map((x) => x.slice(1, -1))).find((f) => f[1] === id && f[3] === 'True');
  const name = row && row[row.length - 1];
  if (!name || !/^[^\\/]+\.jar$/.test(name)) throw new Error(`reference/modlist.csv gives no jar for ${id}`);
  return name;
}

/** Gradle's download of each outside mod, for a machine without the pack's mods: [{ id, from, name }]. Throws if one is missing. */
function outsideJars(ids, { properties, modlist, cache }) {
  return ids.map((id) => {
    const coord = new RegExp(`^${id}_modrinth_coord=maven\\.modrinth:([A-Za-z0-9_-]+):([A-Za-z0-9_.-]+)\\s*$`, 'm').exec(properties);
    if (!coord) throw new Error(`suite/gradle.properties names no ${id}_modrinth_coord`);
    const dir = path.join(cache, coord[1], coord[2]);
    const want = `${coord[1]}-${coord[2]}.jar`;
    const from = (fs.existsSync(dir) ? fs.readdirSync(dir) : []).map((h) => path.join(dir, h, want)).find((f) => fs.existsSync(f));
    if (!from) throw new Error(`Gradle has not downloaded ${want} (${id})`);
    return { id, from, name: jarName(modlist, id) };
  });
}

/** The outside mods that the given suite mods require, put in place on GitHub's machine, each named with its SHA-1. */
function outside(suiteMods, fetch) {
  const { mainFolder } = require('./game-guard.js');
  const ids = [...new Set(suiteMods.flatMap((m) => Object.keys(m.requiresOutside || {})))];
  if (!ids.length) return;
  const mods = path.join(mainFolder(), 'minecraft', 'mods');
  const modlist = fs.readFileSync(path.join(mainFolder(), 'reference', 'modlist.csv'), 'utf8');
  // Only GitHub's throwaway machine: on a PC the mods folder is the game's, and nothing is put there.
  if (process.env.GITHUB_ACTIONS === 'true') {
    fs.mkdirSync(mods, { recursive: true });
    const cache = path.join(os.homedir(), '.gradle', 'caches', 'modules-2', 'files-2.1', 'maven.modrinth');
    const properties = fs.readFileSync(path.join(ROOT, 'suite', 'gradle.properties'), 'utf8');
    const find = () => outsideJars(ids, { properties, modlist, cache });
    let jars;
    try {
      jars = find();
    } catch (e) {
      if (!fetch) throw e;
      fetch(); // the cache of main's build has none: a compile downloads them
      jars = find();
    }
    for (const j of jars) fs.copyFileSync(j.from, path.join(mods, j.name));
  }
  for (const id of ids) {
    const file = path.join(mods, jarName(modlist, id));
    if (!fs.existsSync(file)) throw new Error(`${id} is not in ${mods}`);
    console.log(`suite-server: outside mod ${id}: ${crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex')}`);
  }
}

/**
 * On this trial branch only: Anneal's rows and, on the same world after a restart, the row that looks for what came through
 * (suite/anneal/docs/testing.md), with Qualia beside it and without. The planted faults show neither.
 */
function annealRows(node, mods) {
  node([path.join(__dirname, 'suite.js'), 'build']);
  const testing = path.join(ROOT, 'suite', 'anneal', 'testing');
  const failed = [];
  for (const ids of [['heddle', 'stint', 'anneal', 'qualia'], ['heddle', 'stint', 'anneal']]) {
    const jars = ids.map((id) => {
      if (!mods.some((m) => m.id === id)) throw new Error(`no suite mod ${id}`);
      const libs = path.join(ROOT, 'suite', id, 'build', 'libs');
      const found = fs.readdirSync(libs).filter((n) => new RegExp(`^${id}-\\d[^-]*\\.jar$`).test(n));
      if (found.length !== 1) throw new Error(`${libs} holds ${found.length} jars of ${id}: ${found.join(', ')}`);
      return path.join(libs, found[0]);
    });
    console.log(`suite-server: Anneal's rows beside ${ids.join(', ')}`);
    const r = spawnSync(process.execPath, [path.join(__dirname, 'headless-test.js'), 'run', '--pack', ROOT, '--bare', ...jars.flatMap((j) => ['--extra-mod', j]),
      '--jvm-prop', 'heddle.test=true', '--commands', path.join(testing, 'world.json'), '--then', path.join(testing, 'world-again.json')], { cwd: ROOT, stdio: 'inherit' });
    console.log(`suite-server: Anneal's rows beside ${ids.join(', ')}: exit ${r.status}`);
    if (r.status !== 0) failed.push(ids.join(', '));
  }
  if (failed.length) throw new Error(`Anneal's rows fail beside ${failed.join(' and beside ')}`);
}

function main() {
  // Here and not at the top: the test needs neither.
  const { SUITE_MODS, withRequirements } = require('./suite.js');
  const node = (args) => {
    const r = spawnSync(process.execPath, args, { cwd: ROOT, stdio: 'inherit' });
    if (r.status !== 0) process.exit(r.status === null ? 2 : r.status);
  };
  const [flag, mod, ...rest] = process.argv.slice(2);
  if (flag !== undefined) {
    const own = SUITE_MODS.find((m) => m.id === mod);
    if (!['--faults', '--rows'].includes(flag) || !own || (flag === '--rows' && rest.length)) throw new Error('usage: node tools/suite-server.js [--faults <mod> [--only <name prefix>] [--part <n>/<of>] | --rows <mod>]');
    outside(withRequirements(own, SUITE_MODS), () => node([path.join(__dirname, 'suite.js'), 'gradle', 'compileJava']));
    // On this trial branch only, twice: the rows run whole, and --only "part 3 of 8" takes one part of the faults on one machine.
    if (flag === '--rows' && mod === 'anneal') return annealRows(node, SUITE_MODS);
    const one = rest[0] === '--only' && /^part (\d+) of (\d+)$/.exec(rest[1]);
    return node([path.join(__dirname, 'suite.js'), 'world-faults', '--mod', mod, '--bare', ...(flag === '--rows' ? [flag] : one ? ['--part', `${one[1]}/${one[2]}`] : rest)]);
  }
  node([path.join(__dirname, 'suite.js'), 'check']);
  console.log('suite-server: the jars keep the rules');

  outside(SUITE_MODS);

  node([path.join(__dirname, 'headless-test.js'), 'series', '--what', 'suite-server: every suite mod on bare servers', '--minutes', String(MINUTES), '--',
    process.execPath, path.join(__dirname, 'suite.js'), 'server', '--bare']);
  console.log('suite-server: every server passed');
}

if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(`suite-server: ${e.message}`);
    process.exit(2);
  }
}

module.exports = { outsideJars };
