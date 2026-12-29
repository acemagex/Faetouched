// Compiles the recorder (<work>/perfrecord.jar), the driver (<work>/perfdrive.jar) and the liquid probe (<work>/perfliquid.jar). node build-probe.js [--work <folder>] [--jars <folder>]
// Needs suite/heddle built once in the main checkout (Gradle leaves the game's own classes there) and Prism's libraries.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const env = require('./env.js');

const here = path.join(__dirname, 'probe');
const work = env.work();
const at = process.argv.indexOf('--jars'), jarsTo = at > 0 ? path.resolve(process.argv[at + 1]) : work;
fs.mkdirSync(jarsTo, { recursive: true });
const out = path.join(work, 'probe-classes');
fs.rmSync(out, { recursive: true, force: true });
fs.mkdirSync(out, { recursive: true });

const artifacts = path.join(env.main, 'suite/heddle/build/moddev/artifacts');
const game = fs.existsSync(artifacts) && fs.readdirSync(artifacts).find((f) => f.endsWith('-merged.jar'));
if (!game) env.fail(`no *-merged.jar in ${artifacts}: run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first`);

const jars = [path.join(artifacts, game)];
const walk = (d) => {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    const p = path.join(d, e.name);
    if (e.isDirectory()) walk(p);
    else if (p.endsWith('.jar') && !/natives|srg|sources|slim|extra/.test(p)) jars.push(p);
  }
};
for (const d of ['org/lwjgl', 'org/slf4j', 'org/joml', 'it/unimi/dsi/fastutil', 'net/neoforged/bus', 'net/neoforged/fancymodloader', 'net/neoforged/mergetool', 'net/fabricmc/sponge-mixin', 'com/mojang/authlib',
  'com/mojang/brigadier', 'com/mojang/datafixerupper', 'com/mojang/logging', 'io/netty', 'com/google/guava', 'com/google/code/gson', 'org/apache']) {
  const p = path.join(env.libraries, d);
  if (fs.existsSync(p)) walk(p);
}
for (const f of fs.readdirSync(path.join(env.main, 'minecraft/mods'))) if (/^(kubejs-neoforge|rhino)-.*\.jar$/.test(f)) jars.push(path.join(env.main, 'minecraft/mods', f));

const sources = [];
const src = (d) => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) src(p); else sources.push(p); } };
src(path.join(here, 'src'));
const slash = (p) => p.split(path.sep).join('/');
const args = path.join(work, 'probe.args');
fs.writeFileSync(args, ['-proc:none', '-nowarn', '-g', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(path.join(here, 'src'))}"`, '-cp', `"${jars.map(slash).join(';')}"`, ...sources.map((s) => `"${slash(s)}"`)].join('\n'));

let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
if (r.status !== 0) env.fail('javac failed\n' + (r.stderr || r.error).slice(0, 6000));

// perfrecord.jar records, in a scripted run and in ordinary play alike; perfdrive.jar moves the player and is only for scripted runs;
// perfliquid.jar says why a liquid waits for land, and only a run that names it with --add carries it
for (const [name, res, leave] of [['perfdrive', 'res', /^(perfrecord|perfprobe|perfliquid)\//], ['perfrecord', 'res-record', /^(perfdrive|perfliquid)\//],
  ['perfliquid', 'res-liquid', /^(perfdrive|perfrecord|perfprobe)\//]]) {
  const stage = path.join(work, 'probe-' + name), jar = path.join(jarsTo, name + '.jar');
  fs.rmSync(stage, { recursive: true, force: true });
  fs.cpSync(out, stage, { recursive: true, filter: (s) => !leave.test(slash(path.relative(out, s)) + (fs.statSync(s).isDirectory() ? '/' : '')) });
  fs.cpSync(path.join(here, res), stage, { recursive: true });
  // a fixed date, so that the same source gives the same file
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '--date=2026-12-23T00:00:00Z', '-C', stage, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log(`built ${jar}, SHA-1 ${require('crypto').createHash('sha1').update(fs.readFileSync(jar)).digest('hex')}`);
}
