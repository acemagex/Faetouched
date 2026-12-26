// Compares /biome bench results (B-109): headless runs from run.js or the game's own minecraft/local/unibench/ files.
//
//   node prototypes/unium-bench/compare.js <dir or .json> [...] [--json <out.json>] [--base <setup>]
//
// --base: the setup the others' speed is compared against (default off; without an off run the first of b111-off, unium-order-off, lean-off and fastnoise-biome-on).
// Each argument is a results file or a folder searched for them (any *.json with a "pregen" block). A run's setup is
// the folder name's prefix (off-1 -> off) when it is one of run.js's, else it is read from the file: Unium loaded or
// not, and its chunkyInFlight. Timing is compared only between runs of the same slot and radius (the same land);
// the terrain check compares every run's chunk hashes with the first run of the first setup ("reference").

const fs = require('fs');
const path = require('path');

const BOM = String.fromCharCode(0xfeff);

function findReports(target, out) {
  if (!fs.existsSync(target)) { console.error(`not found: ${target}`); return out; }
  const st = fs.statSync(target);
  if (st.isDirectory()) {
    for (const f of fs.readdirSync(target).sort()) findReports(path.join(target, f), out);
  } else if (/\.json$/i.test(target)) {
    let j;
    try { j = JSON.parse(fs.readFileSync(target, 'utf8').split(BOM).join('')); } catch (e) { return out; }
    if (j && j.pregen && j.version) out.push({ file: target, r: j });
  }
  return out;
}

function setupOf(file, r) {
  const parts = file.replace(/\\/g, '/').split('/');
  for (const p of parts.reverse()) {
    // b111 setup names may hold hyphens (b111-order-memo-1 -> b111-order-memo): the round is the last number.
    const m = p.match(/^(off|on|on-stats|on-stats-nomemo|nochunky|sr-[a-z0-9]+|(?:b111|b231|unium|lean|fastnoise|dh)-[a-z0-9-]+?)-\d+$/);
    if (m) return m[1];
  }
  const u = r.mods && r.mods.unium;
  if (!u || !u.loaded) return 'off';
  const inflight = r.config && r.config.unium && r.config.unium['general.chunkyInFlight'];
  return inflight === '0' ? 'nochunky' : 'on';
}

const mean = (a) => (a.length ? a.reduce((s, v) => s + v, 0) / a.length : NaN);
const sd = (a) => { const m = mean(a); return a.length > 1 ? Math.sqrt(a.reduce((s, v) => s + (v - m) * (v - m), 0) / (a.length - 1)) : 0; };
const f1 = (v) => (v == null || Number.isNaN(v) ? '-' : (Math.round(v * 10) / 10).toFixed(1));
const pad = (s, n) => String(s).padEnd(n);

// A chunk's fingerprint as text (older results hold one hash per chunk, newer ones { s: [section hashes], h }).
const chunkText = (f) => (typeof f === 'string' ? f : `${f.s.join('.')}/${f.h}`);

function sameShare(a, b) {
  const keys = Object.keys(a || {});
  if (!keys.length) return null;
  let same = 0;
  let both = 0;
  for (const k of keys) { if (b && k in b) { both++; if (chunkText(a[k]) === chunkText(b[k])) same++; } }
  return both ? { same, both } : null;
}

// Where two fingerprints differ: identical sections by height band, and identical heightmaps (newer results only).
function bandShares(a, b, minY) {
  const bands = [['below 0', -1e9, 0], ['0-63', 0, 64], ['64-127', 64, 128], ['128 up', 128, 1e9]];
  const counts = bands.map(() => ({ same: 0, all: 0 }));
  let hSame = 0;
  let hAll = 0;
  for (const k of Object.keys(a)) {
    const x = a[k];
    const y = b[k];
    if (!y || typeof x === 'string' || typeof y === 'string') return null;
    x.s.forEach((hash, i) => {
      const bottom = minY + 16 * i;
      const bi = bands.findIndex(([, lo, hi]) => bottom >= lo && bottom < hi);
      counts[bi].all++;
      if (y.s[i] === hash) counts[bi].same++;
    });
    hAll++;
    if (x.h === y.h) hSame++;
  }
  if (!hAll) return null;
  return bands.map(([name], i) => `${name} ${counts[i].all ? Math.round((100 * counts[i].same) / counts[i].all) : '-'}%`).join(', ') + `; heightmaps ${Math.round((100 * hSame) / hAll)}%`;
}

// The cpu.json run.js writes beside a run's results (the run folder, one or two levels above the report).
function cpuOf(file) {
  let d = path.dirname(file);
  for (let i = 0; i < 3; i++, d = path.dirname(d)) {
    const p = path.join(d, 'cpu.json');
    if (fs.existsSync(p)) { try { return JSON.parse(fs.readFileSync(p, 'utf8')); } catch (e) { return null; } }
  }
  return null;
}

function main() {
  const args = process.argv.slice(2);
  let jsonOut = null;
  let baseArg = null;
  const targets = [];
  for (let i = 0; i < args.length; i++) {
    if (args[i] === '--json') jsonOut = args[++i];
    else if (args[i] === '--base') baseArg = args[++i];
    else targets.push(args[i]);
  }
  if (!targets.length) { console.error('usage: node prototypes/unium-bench/compare.js <dir or .json> [...] [--json out] [--base setup]'); process.exit(2); }
  const reports = [];
  for (const t of targets) findReports(path.resolve(t), reports);
  if (!reports.length) { console.error('no /biome bench results found'); process.exit(1); }
  const rows = reports.map(({ file, r }) => ({
    file, r, setup: setupOf(file, r), land: `slot ${r.slot} r${r.radius}`, profiled: !!r.profile, cpu: r.profile ? null : cpuOf(file),
  }));
  const order = ['off', 'nochunky', 'on', ...[...new Set(rows.map((x) => x.setup))].filter((s) => !['off', 'nochunky', 'on'].includes(s)).sort()];
  rows.sort((a, b) => order.indexOf(a.setup) - order.indexOf(b.setup) || a.r.started.localeCompare(b.r.started));
  // The setup the others are compared against: --base, else the first of these that ran (B-111's batches have no plain off).
  const has = (s) => rows.some((x) => x.setup === s);
  if (baseArg && !has(baseArg)) { console.error(`--base ${baseArg}: no run of that setup`); process.exit(2); }
  const baseSetup = baseArg || ['off', 'b111-off', 'unium-order-off', 'lean-off', 'fastnoise-biome-on'].find(has) || 'off';

  console.log('\n# Runs\n');
  const wide = Math.max(9, ...rows.map((x) => x.setup.length + 3)); // room for the * and ! marks
  console.log(pad('setup', wide) + pad('land', 15) + pad('chunks', 8) + pad('seconds', 9) + pad('chunks/s', 10) + pad('CPU s', 8) + pad('ch/CPU s', 10) + pad('others', 8) + pad('TPS', 7) + pad('avg tick', 10) + pad('gap p95', 9) + pad('gap max', 9) + pad('terrain', 10) + 'flight (missing %, lead)');
  for (const x of rows) {
    const p = x.r.pregen;
    const c = x.cpu || {};
    const fl = x.r.flight && !x.r.flight.skipped ? `${x.r.flight.missingShare.mean}% (worst ${x.r.flight.missingShare.max}%), ${x.r.flight.leadBlocks.mean} blocks, arrive ${x.r.flight.arriveSeconds} s` : '-';
    console.log(pad(x.setup + (x.profiled ? '*' : '') + (x.cpu && x.cpu.overlapped ? '!' : ''), wide) + pad(x.land, 15) + pad(p.done, 8) + pad(f1(p.seconds), 9) + pad(f1(p.chunksPerSecond), 10) + pad(c.serverCpuSeconds == null ? '-' : f1(c.serverCpuSeconds), 8) + pad(c.chunksPerCpuSecond == null ? '-' : c.chunksPerCpuSecond, 10) + pad(c.otherBusyCores == null ? '-' : c.otherBusyCores, 8) + pad(f1(p.tps), 7) + pad(f1(p.avgTickMs) + ' ms', 10) + pad(p.tickGapMs.p95 + ' ms', 9) + pad(p.tickGapMs.max + ' ms', 9) + pad(x.r.fingerprint ? x.r.fingerprint.combined : '-', 10) + fl);
  }
  console.log('\n(! another headless server was seen during the run: left out of the means below.)');
  console.log('(* profiled with spark: its timing is not compared. CPU s: the server process during generation; ch/CPU s: chunks per');
  console.log(' CPU second, which other programs on the machine barely move; others: busy cores the server did not use, i.e. competition.)');

  // Timing by setup, per land, unprofiled runs only.
  const summary = {};
  const lands = [...new Set(rows.map((x) => x.land))];
  console.log('\n# Chunk generation by setup (same land, unprofiled)\n');
  for (const land of lands) {
    // A run another headless server overlapped (cpu.json, B-143's slots) measured the machine: left out, and said.
    const lapped = rows.filter((x) => x.land === land && x.cpu && x.cpu.overlapped);
    if (lapped.length) console.log(`${land}: ${lapped.length} run(s) overlapped by another headless server, left out: ${lapped.map((x) => path.basename(path.dirname(path.dirname(x.file)))).join(', ')}`);
    const group = rows.filter((x) => x.land === land && !x.profiled && !x.r.pregen.timedOut && !x.r.error && !(x.cpu && x.cpu.overlapped));
    if (!group.length) continue;
    console.log(`${land}:`);
    const base = mean(group.filter((x) => x.setup === baseSetup).map((x) => x.r.pregen.chunksPerSecond));
    for (const s of order) {
      const g = group.filter((x) => x.setup === s);
      if (!g.length) continue;
      const v = g.map((x) => x.r.pregen.chunksPerSecond);
      const tps = g.map((x) => x.r.pregen.tps);
      const vs = Number.isNaN(base) || s === baseSetup ? '' : `  ${base ? f1((100 * (mean(v) - base)) / base) : '-'}% against ${baseSetup}`;
      console.log(`  ${pad(s, 9)} ${f1(mean(v))} chunks/s (sd ${f1(sd(v))}, runs: ${v.map(f1).join(', ')}), TPS ${f1(mean(tps))}${vs}`);
      const e = g.filter((x) => x.cpu && x.cpu.chunksPerCpuSecond).map((x) => x.cpu.chunksPerCpuSecond);
      const eBase = mean(group.filter((x) => x.setup === baseSetup && x.cpu && x.cpu.chunksPerCpuSecond).map((x) => x.cpu.chunksPerCpuSecond));
      if (e.length) console.log(`  ${pad('', 9)} ${(Math.round(mean(e) * 100) / 100).toFixed(2)} chunks per CPU s (sd ${sd(e).toFixed(2)}, runs: ${e.join(', ')})${s === baseSetup || Number.isNaN(eBase) ? '' : `  ${f1((100 * (mean(e) - eBase)) / eBase)}% against ${baseSetup}`}`);
      summary[`${land}/${s}`] = { runs: v, mean: mean(v), sd: sd(v), tps: mean(tps), againstOff: Number.isNaN(base) ? null : (mean(v) - base) / base, perCpuSecond: e };
    }
  }

  // Terrain: chunk hashes against the first run of the same land.
  console.log('\n# Terrain (chunk hashes against the first run on the same land)\n');
  for (const land of lands) {
    const group = rows.filter((x) => x.land === land && x.r.fingerprint);
    if (group.length < 2) continue;
    const ref = group[0];
    console.log(`${land}, reference ${ref.setup} (${path.basename(path.dirname(ref.file))}):`);
    for (const x of group.slice(1)) {
      const s = sameShare(ref.r.fingerprint.hashes, x.r.fingerprint.hashes);
      const diff = s ? Object.keys(ref.r.fingerprint.hashes).filter((k) => x.r.fingerprint.hashes[k] !== ref.r.fingerprint.hashes[k]) : [];
      const bands = bandShares(ref.r.fingerprint.hashes, x.r.fingerprint.hashes, ref.r.fingerprint.minY == null ? -64 : ref.r.fingerprint.minY);
      console.log(`  ${pad(x.setup, 9)} ${s ? `${s.same} of ${s.both} chunks identical` : 'no shared chunks'}${bands ? `; sections identical: ${bands}` : diff.length ? `; differing: ${diff.slice(0, 8).join(' ')}${diff.length > 8 ? ' ...' : ''}` : ''}`);
    }
  }
  if (jsonOut) fs.writeFileSync(jsonOut, JSON.stringify({ runs: rows.map((x) => ({ file: x.file, setup: x.setup, land: x.land, profiled: x.profiled, pregen: { ...x.r.pregen, samples: undefined }, flight: x.r.flight ? { ...x.r.flight, samples: undefined } : null, fingerprint: x.r.fingerprint ? x.r.fingerprint.combined : null })), summary }, null, 2));
}

main();
