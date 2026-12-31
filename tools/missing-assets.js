// Finds every block state, model, texture, animation, sound, name and particle that
// something in the pack names and that isn't there, plus items and blocks with no
// model at all: in the game, all enabled mods (jars inside jars too), our suite,
// KubeJS and the resource packs, stacked in the order the game's own log gives.
//
//   node tools/missing-assets.js                  what is missing and not yet explained
//   node tools/missing-assets.js --all            the explained ones too, by verdict
//   node tools/missing-assets.js --json out.json  everything, for a script
//   node tools/missing-assets.js --only faetouched,heddle   findings of these mods
//   node tools/missing-assets.js --kind name      findings of one kind
//   node tools/missing-assets.js --without kubejs leave a pack out (a control)
//   node tools/missing-assets.js --log <file>     compare with another log (.gz too)
//   node tools/missing-assets.js --logs           what all kept logs say was missing when shown
//
// The game's log names what is missing among the files it loads at the start:
// models, their textures, registered sounds. It is silent about a face with no
// texture named, a name, an effect's icon, an entity's skin. So a finding of the
// first sort that the log does not repeat was made at run time after all and is
// left out, and the rest is looked at by hand once and explained in
// tools/missing-assets.json, so that a new gap stands out after an update.
//
// So the log has to be of a whole start with the mods as they are now: the finder says so
// when it isn't, and then leaves nothing out. An explanation with "n" covers that many
// findings; when it fits more, something new hides behind it, and that is told too
// ("any": its reason holds for every one to come).
//
// Exit 0: nothing new. 1: something new. 2: couldn't look (a jar that didn't open, a log
// that ends before the game had loaded its files).
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { modsFolder, readEntries, readEntry } = require('./jar');
const { readClass } = require('./class-steps');
const { closedWhy } = require('./closed-jars');
const { KINDS, classFacts, constantsRead, looseJson, makeWorld, scan, scriptFacts } = require('./missing-assets-rules');

const NL = String.fromCharCode(10);
const VALID = /^[a-z0-9_.\-/]+$/;
const TEXTS = /\.(json|mcmeta|obj|mtl)$/;

// Width and height from a PNG's first bytes; zeros if it isn't one.
function pngSize(data) {
  if (data.length < 24 || data.readUInt32BE(0) !== 0x89504e47) return { w: 0, h: 0 };
  return { w: data.readUInt32BE(16), h: data.readUInt32BE(20) };
}

function entryOf(name, data) {
  const e = { size: data.length };
  if (TEXTS.test(name)) e.text = data.toString('utf8');
  else if (name.endsWith('.png')) e.png = pngSize(data);
  return e;
}

// The mod IDs a jar declares, its version and the picture it names for the mod list.
function modsOf(read) {
  const toml = read('META-INF/neoforge.mods.toml');
  if (toml) {
    const mods = [];
    let logo;
    for (const part of toml.split('[[').slice(1)) {
      if (!/^\s*mods\s*\]\]/.test(part)) continue;
      const id = /^\s*modId\s*=\s*["']([^"']+)/m.exec(part);
      const pic = /^\s*logoFile\s*=\s*["']([^"']*)/m.exec(part);
      if (id) mods.push(id[1]);
      if (pic && pic[1]) logo = pic[1];
    }
    // Data packs wrapped by Modrinth write the list the other way: mods = [ { modId = 'x', ... } ]
    const list = /^\s*mods\s*=\s*\[([\s\S]*?)^\s*\]/m.exec(toml);
    if (list) for (const m of list[1].matchAll(/modId\s*=\s*["']([^"']+)/g)) mods.push(m[1]);
    const top = /^\s*logoFile\s*=\s*["']([^"']*)/m.exec(toml.split('[[')[0]);
    return { mods, logo: logo || (top && top[1]) || undefined };
  }
  const fabric = read('fabric.mod.json');
  if (fabric) { try { const j = looseJson(fabric); return { mods: [j.id], fabric: true }; } catch { return { mods: [] }; } }
  return { mods: [] };
}

// One jar as a layer, and the jars inside it as layers of their own. `shut`: why the jar around it is left closed.
function readJar(buf, label, into, problems, depth = 0, shut = undefined) {
  let entries;
  try { entries = readEntries(buf); shut = shut || closedWhy(buf); } catch (err) { problems.push(`${label}: ${err.message}`); return; }
  const byName = new Map(entries.map((e) => [e.name, e]));
  const read = (name) => (byName.has(name) ? readEntry(buf, byName.get(name)).toString('utf8') : undefined);
  const { mods, logo } = modsOf(read);
  const layer = { id: mods[0] || label, mods, jar: label, shut, files: new Map(), extra: new Map(), badNames: [], code: [], reads: new Set(), spaces: new Set() };
  if (logo && mods.length) layer.logo = { file: logo, there: byName.has(logo) };
  for (const e of entries) {
    if (e.name.endsWith('/')) continue;
    if (/^META-INF\/(jarjar|jars)\/.*\.jar$/.test(e.name)) {
      if (depth < 3) readJar(readEntry(buf, e), `${label}!${e.name.split('/').pop()}`, into, problems, depth + 1, shut);
      continue;
    }
    const pack = /^(resourcepacks\/[^/]+|[^/]+\/resourcepacks\/[^/]+)\/((?:assets|data)\/.+)$/.exec(e.name);
    const name = pack ? pack[2] : e.name;
    if (/^(assets|data)\/[^/]+\/.+/.test(name)) {
      const [side, space] = name.split('/');
      if (side === 'assets' && !pack) layer.spaces.add(space);
      if (side === 'data' && !name.endsWith('.json')) continue;
      if (!VALID.test(name)) { if (side === 'assets' && /\/(textures|models|blockstates|sounds|particles|geo|animations)\//.test(name) && !pack) layer.badNames.push(name); continue; }
      let data;
      try { data = readEntry(buf, e); } catch (err) { problems.push(`${label}!${e.name}: ${err.message}`); continue; }
      if (pack) {
        if (!layer.extra.has(pack[1])) layer.extra.set(pack[1], new Map());
        layer.extra.get(pack[1]).set(name, entryOf(name, data));
      } else layer.files.set(name, entryOf(name, data));
    } else if (name.endsWith('.class') && !name.startsWith('META-INF/') && !shut) {
      try {
        const c = readClass(readEntry(buf, e));
        for (const f of classFacts(c)) layer.code.push(f);
        for (const r of constantsRead(c)) layer.reads.add(r);
      } catch (err) { problems.push(`${label}!${e.name}: ${err.message}`); }
    }
  }
  // The same library sits in many jars: the game loads one of each.
  if (mods.length) {
    const same = into.findIndex((l) => l.id === layer.id);
    if (same < 0) into.push(layer);
    else if (versionOf(layer.jar) > versionOf(into[same].jar)) into[same] = layer;
  }
}
const versionOf = (jar) => (/(\d+(?:\.\d+)+)(?!.*\d+\.\d+)/.exec(jar.replace(/1\.21(\.1)?/g, '')) || ['', ''])[1].split('.').map((n) => n.padStart(6, '0')).join('.');

function readFolder(root, id) {
  const files = new Map();
  const badNames = [];
  const walk = (dir, at) => {
    let list;
    try { list = fs.readdirSync(dir, { withFileTypes: true }); } catch { return; }
    for (const e of list) {
      const name = at ? `${at}/${e.name}` : e.name;
      if (e.isDirectory()) walk(path.join(dir, e.name), name);
      else if (/^(assets|data)\/[^/]+\/.+/.test(name)) {
        if (!VALID.test(name)) badNames.push(name);
        else if (!name.startsWith('data/') || name.endsWith('.json')) files.set(name, entryOf(name, fs.readFileSync(path.join(dir, e.name))));
      }
    }
  };
  walk(root, '');
  return { id, mods: [id], files, badNames };
}

// What our own scripts name: texts, pictures, sounds and particles.
function readScripts(kubejs) {
  const facts = [];
  for (const kind of ['startup_scripts', 'server_scripts', 'client_scripts']) {
    const dir = path.join(kubejs, kind);
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir, { recursive: true })) if (f.endsWith('.js')) facts.push(...scriptFacts(fs.readFileSync(path.join(dir, f), 'utf8'), `${kind}/${f.split(path.sep).join('/')}`));
  }
  return facts;
}

// The game itself: its jar, and the sounds and languages the launcher keeps apart.
function readVanilla(launcher) {
  const jar = path.join(launcher, 'libraries', 'com', 'mojang', 'minecraft', '1.21.1', 'minecraft-1.21.1-client.jar');
  const buf = fs.readFileSync(jar);
  const files = new Map();
  for (const e of readEntries(buf)) if (/^(assets|data)\/[^/]+\/.+[^/]$/.test(e.name) && (e.name.startsWith('assets/') || e.name.endsWith('.json'))) files.set(e.name, entryOf(e.name, readEntry(buf, e)));
  const index = JSON.parse(fs.readFileSync(path.join(launcher, 'assets', 'indexes', '17.json'), 'utf8')).objects;
  for (const [name, o] of Object.entries(index)) {
    const p = `assets/${name}`;
    if (files.has(p)) continue;
    const at = path.join(launcher, 'assets', 'objects', o.hash.slice(0, 2), o.hash);
    files.set(p, /sounds\.json$|lang\/en_/.test(name) ? entryOf(p, fs.readFileSync(at)) : { size: o.size });
  }
  return { id: 'vanilla', mods: ['minecraft'], files };
}

const readLog = (file) => { const b = fs.readFileSync(file); return (file.endsWith('.gz') ? zlib.gunzipSync(b) : b).toString('utf8'); };

// NeoForge's own assets, which mods' models build on. The launcher keeps the version beside the game's folder.
function readNeoForge(launcher, minecraft, problems) {
  const list = JSON.parse(fs.readFileSync(path.join(minecraft, '..', 'mmc-pack.json'), 'utf8')).components;
  const version = list.find((c) => c.uid === 'net.neoforged').version;
  const found = [];
  readJar(fs.readFileSync(path.join(launcher, 'libraries', 'net', 'neoforged', 'neoforge', version, `neoforge-${version}-universal.jar`)), `neoforge-${version}`, found, problems);
  return { ...found[0], logo: undefined };
}

// The packs of a launch from the lowest to the highest, as its log lists them.
function packOrder(log) {
  const line = log.split(NL).find((l) => l.includes('Reloading ResourceManager:'));
  if (!line) return null;
  // The joined ID of a jar with several mods has commas without a space; the names of KubeJS's packs have one.
  return line.slice(line.indexOf('Reloading ResourceManager:') + 26).trim().replace(/\[([^\]]*)\]/g, (m) => m.replace(/, /g, ',')).split(', ');
}

// What a log says is missing, in the words of our kinds.
function logGaps(log) {
  const gaps = [];
  const lines = log.split(NL);
  const add = (kind, id, missing) => gaps.push({ kind, id, missing });
  lines.forEach((l, i) => {
    let m;
    if ((m = /missing model for variant: '([^#']+)#/.exec(l))) add('blockstate', m[1]);
    else if ((m = /Unable to load model: '([^']+)' referenced from: ([^:]+:[^:]+):/.exec(l))) add('model', m[2].replace(/#.*/, ''), m[1]);
    else if ((m = /Missing textures in model ([^#]+)#(.*):/.exec(l))) {
      for (let j = i + 1; j < lines.length && /^\s{4}\S/.test(lines[j]); j++) add('model texture', m[1], lines[j].trim().replace(/^minecraft:textures\/atlas\/[^:]+:/, ''));
    } else if ((m = /Missing sound for event: (\S+)/.exec(l))) add('registered sound', m[1]);
    else if ((m = /File (\S+) does not exist, cannot add it to event (\S+)/.exec(l))) add('sound file', m[2], m[1]);
    else if ((m = /(?:Missing sprite|Unable to find texture)[: ]+(\S+)/.exec(l))) add('atlas sprite', m[1]);
    else if ((m = /Missing particle sprites: (.+)/.exec(l))) for (const s of m[1].trim().split(',')) add('particle sprite', s);
    else if ((m = /Failed to load texture: (\S+)/.exec(l))) add('texture when shown', m[1]);
    else if ((m = /Unable to play (?:unknown|empty) soundEvent: (\S+)/.exec(l))) add('sound when played', m[1]);
    else if ((m = /Invalid path in pack: (.+?), ignoring/.exec(l))) add('file name', m[1]);
    else if ((m = /with name "([^"]+)": \[sound\] Could not get sound type from "([^"]+)"/.exec(l))) add('step sound', m[1], m[2]);
    else if ((m = /ColorMultiplier resource '([^']+)' could not be found/.exec(l))) add('leaf colour', m[1]);
    else if ((m = /Failed to load item light source "([^"]+)"/.exec(l))) add('held light', m[1]);
    else if ((m = /Invalid frame index on sprite (\S+) (frame \d+)/.exec(l))) add('animated texture', m[1], m[2]);
  });
  const seen = new Set();
  return gaps.filter((g) => { const k = `${g.kind}|${g.id}|${g.missing}`; if (seen.has(k)) return false; seen.add(k); return true; });
}

// Which of our findings of files loaded at the start the log repeats, and what only the log knows.
function compare(findings, gaps) {
  const said = new Set();
  const key = (g) => {
    if (g.kind === 'registered sound') return `sound|${g.id}`;
    if (g.kind === 'model') return `model|${g.missing}`;
    if (g.kind === 'model texture') return `texture|${g.id}|${g.missing}`;
    if (g.kind === 'file name') return `name|${g.id.replace(':', '/')}`;
    return `${g.kind}|${g.id}`;
  };
  const textureId = (p) => p.replace(/^assets\/([^/]+)\/textures\/(.+)\.png$/, '$1:$2');
  const keys = new Map(gaps.map((g) => [key(g), g]));
  for (const f of findings) {
    if (KINDS[f.kind].log !== 'start') continue;
    const model = (p) => p.replace(/^assets\/([^/]+)\/models\/(.+)\.json$/, '$1:$2');
    const mine = {
      'blockstate': [`blockstate|${f.id}`],
      'block model': [`model|${model(f.missing)}`], 'item model': [`model|${model(f.missing)}`], 'parent model': [`model|${model(f.missing)}`],
      'model texture': [`texture|${f.id}|${textureId(f.missing)}`],
      'atlas sprite': [`atlas sprite|${textureId(f.missing)}`, `atlas sprite|${f.missing.replace(/^assets\/([^/]+)\//, '$1:')}`],
      'particle sprite': [`particle sprite|${f.missing.replace(/^assets\/([^/]+)\/textures\/particle\/(.+)\.png$/, '$1:$2')}`],
      'sound file': [`sound file|${f.id}`],
      'animated texture': [`animated texture|${textureId(f.id).replace(/:(particle|gui\/sprites|mob_effect|painting)\//, ':')}`, `animated texture|${textureId(f.id)}`],
      'file name': [`name|${f.id.replace(/^assets\//, '')}`],
    }[f.kind];
    if (!mine) continue;
    const hit = mine.find((k) => keys.has(k));
    f.log = !!hit;
    if (hit) said.add(hit);
  }
  return [...keys].filter(([k]) => !said.has(k)).map(([, g]) => g);
}

// When the game of a log was started, and whether that log reaches the end of loading its files.
function logState(log) {
  const m = /^\[(\d\d)([A-Z][a-z]{2})(\d{4}) (\d\d):(\d\d):(\d\d)/.exec(log);
  const at = log.indexOf('Reloading ResourceManager');
  const loaded = at >= 0 && log.indexOf('Sound engine started', at) > 0 && /Created: \S+ minecraft:textures\/atlas\/blocks\.png/.test(log.slice(at));
  return { started: m ? new Date(Number(m[3]), 'JanFebMarAprMayJunJulAugSepOctNovDec'.indexOf(m[2]) / 3, ...[m[1], m[4], m[5], m[6]].map(Number)).getTime() : undefined, loaded };
}

// Our own asset files that the game of that log can't have read as they are here.
function changedSince(root, minecraft, started) {
  const base = path.join(root, 'minecraft', 'kubejs', 'assets');
  const installed = path.join(minecraft, 'kubejs', 'assets');
  if (!fs.existsSync(base)) return [];
  return fs.readdirSync(base, { recursive: true }).map(String).filter((f) => {
    const [here, there] = [path.join(base, f), path.join(installed, f)];
    if (!fs.statSync(here).isFile()) return false;
    if (!fs.existsSync(there) || fs.statSync(there).mtimeMs > started) return true;
    return here !== there && !fs.readFileSync(here).equals(fs.readFileSync(there));
  });
}

function readPack({ root, mods, launcher, log, started, without = [] }) {
  const problems = [];
  const layers = [];
  const newer = new Set();
  for (const f of fs.readdirSync(mods).filter((n) => n.endsWith('.jar')).sort()) {
    const from = layers.length;
    readJar(fs.readFileSync(path.join(mods, f)), f, layers, problems);
    const { mtimeMs, birthtimeMs } = fs.statSync(path.join(mods, f));
    if (started && Math.max(mtimeMs, birthtimeMs) > started) for (const l of layers.slice(from)) newer.add(l.id);
  }
  layers.push(readNeoForge(launcher, path.dirname(mods), problems));
  const order = log && packOrder(log);
  const rank = new Map();
  (order || []).forEach((name, i) => { for (const id of name.replace(/^mod\//, '').split(',')) rank.set(id, i); });
  const place = (l) => Math.min(...l.mods.map((m) => (rank.has(m) ? rank.get(m) : 1e6)));
  const notInLog = order ? layers.filter((l) => place(l) === 1e6).map((l) => l.id) : [];
  const ids = new Set(['minecraft', ...layers.flatMap((l) => l.mods)]);
  const noJar = (order || []).filter((n) => n.startsWith('mod/') && !n.slice(4).split(',').some((m) => ids.has(m)));
  layers.sort((a, b) => place(a) - place(b));

  const minecraft = path.dirname(mods);
  const above = [];
  const generated = path.join(minecraft, 'dynamic-resource-pack-cache');
  if (fs.existsSync(generated)) for (const d of fs.readdirSync(generated)) if (fs.statSync(path.join(generated, d)).isDirectory()) above.push({ ...readFolder(path.join(generated, d), `made at run time: ${d}`), mods: [] });
  for (const l of layers) for (const [name, files] of l.extra) {
    const asked = (order || []).some((o) => o === `builtin/${l.id}_${name.replace(/[^a-z0-9]/g, '_')}` || o.includes(`${l.id}/${name}`));
    if (asked) above.push({ id: `${l.id}/${name}`, mods: [], files });
  }
  const packs = path.join(minecraft, 'config', 'paxi');
  for (const kind of ['resourcepacks', 'datapacks']) { const dir = path.join(packs, kind); if (fs.existsSync(dir)) for (const d of fs.readdirSync(dir)) if (fs.statSync(path.join(dir, d)).isDirectory()) above.push({ ...readFolder(path.join(dir, d), `paxi: ${d}`), mods: [] }); }
  const kubejs = readFolder(path.join(root, 'minecraft', 'kubejs'), 'kubejs folder');
  kubejs.mods = ['faetouched'];
  kubejs.code = readScripts(path.join(root, 'minecraft', 'kubejs'));
  above.push(kubejs);
  let all = [readVanilla(launcher), ...layers, ...above];
  const left = all.filter((l) => without.some((w) => l.id === w || l.id === `${w} folder`)).map((l) => l.id);
  all = all.filter((l) => !left.includes(l.id));
  return { layers: all, problems, notInLog, noJar, ids, left, newer };
}

function readRegistries(minecraft, root) {
  const out = {};
  const live = path.join(minecraft, 'local', 'dumps');
  for (const name of ['item', 'block', 'entity_type', 'fluid', 'mob_effect', 'particle_type', 'sound_event']) {
    const json = path.join(live, `${name}.json`);
    const text = path.join(root, 'reference', 'dumps', `${name}.txt`);
    if (fs.existsSync(json)) out[name] = new Set(JSON.parse(fs.readFileSync(json, 'utf8')));
    else if (fs.existsSync(text)) out[name] = new Set(fs.readFileSync(text, 'utf8').split(/\r?\n/).filter(Boolean));
  }
  return out;
}

// What `seen` in tools/missing-assets.json says of a gap: can a player see or hear it?
const SEEN = { yes: 'SEEN', rarely: 'seldom seen', no: 'not seen' };

// The first explanation whose words fit a finding.
function verdictOf(f, known) {
  const fits = (want, have) => want === undefined || (want.includes('*') ? new RegExp(`^${want.split('*').map((x) => x.replace(/[.+?^${}()|[\]\\]/g, '\\$&')).join('.*')}$`).test(have || '') : want === have);
  return known.find((k) => fits(k.kind, f.kind) && fits(k.layer, f.layer) && fits(k.id, f.id) && fits(k.missing, f.missing) && fits(k.by, f.by));
}

// What of all this is new, what the log shows to be made at run time, and which explanations no longer fit.
// `loaded`: the log reaches the end of loading. `newer`: packs put in after that log, and `changed`: files of ours
// that differ from what its game read. It can't judge either.
function sortOut({ findings, onlyLog, known, loaded, newer = new Set(), changed = new Set() }) {
  for (const f of [...findings, ...onlyLog]) f.verdict = verdictOf(f, known);
  const named = (by) => changed.has(by) || changed.has(String(by).replace(/^([^/:]+):(.+)$/, 'assets/$1/models/$2.json'));
  const atRun = findings.filter((f) => loaded && f.log === false && !newer.has(f.layer) && !named(f.by));
  const rest = findings.filter((f) => !atRun.includes(f));
  const count = new Map(known.map((k) => [k, 0]));
  for (const f of [...findings, ...onlyLog]) if (f.verdict) count.set(f.verdict, count.get(f.verdict) + 1);
  // What failed while someone played is in one log and not in the next.
  const steady = known.filter((k) => !/ when /.test(k.kind));
  return {
    atRun, rest,
    fresh: rest.filter((f) => !f.verdict),
    newInLog: onlyLog.filter((g) => !g.verdict),
    idle: steady.filter((k) => !count.get(k)),
    more: steady.filter((k) => k.n !== 'any' && count.get(k) > (k.n || 1)).map((k) => ({ ...k, now: count.get(k) })),
  };
}

function show(findings, title) {
  console.log(`${NL}${title}: ${findings.length}`);
  const kinds = new Map();
  for (const f of findings) { if (!kinds.has(f.kind)) kinds.set(f.kind, []); kinds.get(f.kind).push(f); }
  for (const [kind, list] of kinds) {
    console.log(`${NL}  ${kind} (${list.length}): ${KINDS[kind].see}`);
    for (const f of list) console.log(`    [${f.layer}] ${f.id === f.missing ? '' : `${f.id}: `}${f.missing}${f.by && f.by !== f.id ? `, named by ${f.by}` : ''}${f.note ? ` (${f.note})` : ''}${f.verdict ? ` -> ${SEEN[f.verdict.seen]}: ${f.verdict.what}` : ''}`);
  }
}

const OPTIONS = { '--all': 0, '--logs': 0, '--json': 1, '--only': 1, '--kind': 1, '--without': 1, '--log': 1 };

function main(argv) {
  for (let i = 0; i < argv.length; i += 1 + OPTIONS[argv[i]]) {
    if (argv[i] in OPTIONS) continue;
    const head = fs.readFileSync(__filename, 'utf8').split(NL);
    console.log(head.slice(0, head.findIndex((l) => !l.startsWith('//'))).map((l) => l.slice(3)).join(NL));
    return argv[i] === '--help' ? 0 : 2;
  }
  const value = (name) => { const i = argv.indexOf(name); return i < 0 ? undefined : argv[i + 1]; };
  const root = path.join(__dirname, '..');
  const mods = modsFolder(root);
  const minecraft = path.dirname(mods);
  const launcher = path.resolve(minecraft, '..', '..', '..');
  if (argv.includes('--logs')) {
    const tally = new Map();
    const dir = path.join(minecraft, 'logs');
    let read = 0;
    for (const f of fs.readdirSync(dir)) {
      if (!/^(latest\.log|\d{4}-\d\d-\d\d-\d+\.log\.gz)$/.test(f)) continue;
      read++;
      for (const g of logGaps(readLog(path.join(dir, f)))) if (/when/.test(g.kind)) { const k = `${g.kind}: ${g.id}`; const t = tally.get(k) || { n: 0, last: '' }; t.n++; const day = /^\d{4}-\d\d-\d\d/.exec(f); t.last = [t.last, day ? day[0] : 'the newest log'].sort().pop(); tally.set(k, t); }
    }
    for (const [k, t] of [...tally].sort((a, b) => b[1].n - a[1].n)) console.log(`${String(t.n).padStart(4)} logs, last ${t.last}  ${k}`);
    console.log(`${tally.size} things in ${read} logs`);
    return 0;
  }
  const logFile = value('--log') || path.join(minecraft, 'logs', 'latest.log');
  const log = fs.existsSync(logFile) ? readLog(logFile) : '';
  const { started, loaded } = logState(log);
  const pack = readPack({ root, mods, launcher, log, started, without: (value('--without') || '').split(',').filter(Boolean) });
  const world = makeWorld(pack.layers, readRegistries(minecraft, root));
  world.mods = pack.ids;
  const { findings, counts } = scan(world);
  const gaps = logGaps(log);
  // No list of ours holds the registered sounds: one that no sounds.json knows is told by the log alone.
  let told = 0;
  const onlyLog = compare(findings, gaps).filter((g) => {
    if (g.kind !== 'registered sound') return true;
    findings.push({ kind: 'sound event', id: g.id, missing: 'an entry in sounds.json', by: 'the sound registry, by the log', layer: g.id.split(':')[0].replace(/^minecraft$/, 'vanilla'), log: true });
    told++;
    return false;
  });
  const known = JSON.parse(fs.readFileSync(path.join(__dirname, 'missing-assets.json'), 'utf8')).known;
  const changed = started ? changedSince(root, minecraft, started).map((f) => `assets/${f.split(path.sep).join('/')}`) : [];
  const sorted = sortOut({ findings, onlyLog, known, loaded, newer: pack.newer, changed: new Set(changed) });
  const { atRun, newInLog } = sorted;
  let rest = sorted.rest;
  if (value('--only')) { const only = value('--only').split(','); rest = rest.filter((f) => only.includes(f.layer) || only.includes(String(f.id).split(':')[0])); }
  if (value('--kind')) rest = rest.filter((f) => f.kind === value('--kind'));
  const fresh = rest.filter((f) => !f.verdict);

  console.log(`${pack.layers.length} packs, ${counts.textures} textures, ${counts.sounds} sounds, ${counts.words} English texts, ${(world.registries.item || new Set()).size} items, ${(world.registries.block || new Set()).size} blocks${pack.left.length ? `; left out: ${pack.left.join(', ')}` : ''}`);
  console.log(`stack order from ${logFile}${log ? '' : ' (no log: folder order)'}`);
  if (pack.notInLog.length) console.log(`in the mods folder and not in that log: ${pack.notInLog.join(', ')}`);
  if (pack.noJar.length) console.log(`in that log and no jar found: ${pack.noJar.join(', ')}`);
  if (log && !loaded) console.log('THAT LOG ENDS BEFORE THE GAME HAD LOADED ITS FILES: start the game once and run this again. Nothing is left out below, so files made at run time are listed too.');
  if (pack.newer.size) console.log(`put in after that log, so the log can't judge them (start the game once): ${[...pack.newer].join(', ')}`);
  if (changed.length) console.log(`asset files of ours that the game of that log hadn't read as they are here: ${changed.length} (${changed.slice(0, 3).join(', ')}${changed.length > 3 ? ', …' : ''})`);
  for (const l of pack.layers) if (l.shut) console.log(`LEFT CLOSED ${l.jar}: its files are checked, not what its code asks for: ${l.shut}`);
  for (const p of pack.problems) console.log(`NOT READ ${p}`);
  show(fresh, 'Missing and not explained yet');
  const spread = Object.keys(SEEN).map((s) => `${rest.filter((f) => f.verdict && f.verdict.seen === s).length} ${SEEN[s]}`).join(', ');
  if (argv.includes('--all')) for (const s of Object.keys(SEEN)) show(rest.filter((f) => f.verdict && f.verdict.seen === s), `Explained in tools/missing-assets.json, ${SEEN[s]}`);
  else console.log(`${NL}Explained in tools/missing-assets.json: ${spread} (--all lists them).`);
  const say = (k) => `${NL}  ${[k.kind, k.layer, k.id, k.missing, k.by].filter(Boolean).join(' ')}`;
  const more = value('--without') ? [] : sorted.more;
  if (more.length) console.log(`${NL}Explanations that fit more than when they were written, so something new is behind them (--all lists all):${more.map((k) => `${say(k)}: ${k.now}, not ${k.n || 1}`).join('')}`);
  const idle = log && !loaded ? [] : sorted.idle;
  if (!value('--without') && idle.length) console.log(`${NL}Explanations that fit nothing any more, so mended or gone (take them out):${idle.map((k) => `${say(k)} -> ${k.what}`).join('')}`);
  console.log(`${NL}The log names ${gaps.length} gaps; ${gaps.length - onlyLog.length - told} of them are found here too${told ? `, ${told} are known by the log alone and listed above` : ''}.`);
  for (const g of argv.includes('--all') ? onlyLog : newInLog) console.log(`  only in the log: ${g.kind} ${g.id}${g.missing ? ` -> ${g.missing}` : ''}${g.verdict ? ` -> ${SEEN[g.verdict.seen]}: ${g.verdict.what}` : ''}`);
  if (onlyLog.length > newInLog.length) console.log(`  only in the log and explained: ${onlyLog.length - newInLog.length}`);
  console.log(`${atRun.length} findings are not in the log, though the game would say so at the start: made at run time.`);
  if (value('--json')) fs.writeFileSync(value('--json'), JSON.stringify({ findings: rest, atRun, onlyLog, gaps }, null, 1));
  return pack.problems.length || (log && !loaded) ? 2 : fresh.length || newInLog.length || more.length ? 1 : 0;
}

if (require.main === module) {
  try { process.exitCode = main(process.argv.slice(2)); } catch (err) { console.error(`missing-assets.js: ${err.stack}`); process.exitCode = 2; }
}

module.exports = { compare, logGaps, logState, modsOf, packOrder, pngSize, readFolder, readJar, sortOut, verdictOf };
