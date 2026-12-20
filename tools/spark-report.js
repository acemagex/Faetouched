// Reads a spark profile saved to a file (/spark profiler stop --save-to-file,
// which writes minecraft/config/spark/profile-<date>.sparkprofile) and says
// where the tick time went: by mod, by system, by block entity and by entity.
//
//   node tools/spark-report.js report <profile> [--thread <name>] [--top <n>] [--json <file>]
//   node tools/spark-report.js compare <profile> <profile> [...]
//   node tools/spark-report.js check <profile> --budget <budget.json>
//
// Options for all three: --systems <file> (default tools/spark-systems.json).
// The file format is spark's protobuf message SamplerData, read here without
// any library; the field numbers come from the generated classes in
// spark-1.10.124-neoforge.jar (me/lucko/spark/proto/SparkSamplerProtos).
// No real saved profile existed when this was written (2026-11-12): it is
// tested on synthetic profiles only (tools/test-spark-report.js).
'use strict';
const fs = require('fs');
const path = require('path');

// ---- protobuf wire format: just enough to read (and, for tests, write) ----

function readVarint(buf, pos) {
  let result = 0n;
  let shift = 0n;
  for (;;) {
    if (pos >= buf.length) throw new Error('truncated varint');
    const byte = buf[pos++];
    result |= BigInt(byte & 0x7f) << shift;
    if (!(byte & 0x80)) break;
    shift += 7n;
  }
  return [result, pos];
}

// Returns [{ field, wire, value }]: value is a BigInt (varint), a number
// (double, float, fixed32) or a Buffer (length-delimited).
function readFields(buf) {
  const fields = [];
  let pos = 0;
  while (pos < buf.length) {
    let key;
    [key, pos] = readVarint(buf, pos);
    const field = Number(key >> 3n);
    const wire = Number(key & 7n);
    let value;
    if (wire === 0) [value, pos] = readVarint(buf, pos);
    else if (wire === 1) {
      if (pos + 8 > buf.length) throw new Error('truncated 64-bit field');
      value = buf.readDoubleLE(pos);
      pos += 8;
    } else if (wire === 2) {
      let len;
      [len, pos] = readVarint(buf, pos);
      const end = pos + Number(len);
      if (end > buf.length) throw new Error('truncated field ' + field);
      value = buf.subarray(pos, end);
      pos = end;
    } else if (wire === 5) {
      if (pos + 4 > buf.length) throw new Error('truncated 32-bit field');
      value = buf.readFloatLE(pos);
      pos += 4;
    } else throw new Error('unsupported wire type ' + wire + ' (not a spark profile?)');
    fields.push({ field, wire, value });
  }
  return fields;
}

// Repeated doubles and ints arrive packed (one buffer) or one by one.
function doubles(fields, number) {
  const out = [];
  for (const f of fields) {
    if (f.field !== number) continue;
    if (f.wire === 1) out.push(f.value);
    else if (f.wire === 2) for (let i = 0; i + 8 <= f.value.length; i += 8) out.push(f.value.readDoubleLE(i));
  }
  return out;
}

function ints(fields, number) {
  const out = [];
  for (const f of fields) {
    if (f.field !== number) continue;
    if (f.wire === 0) out.push(Number(f.value));
    else if (f.wire === 2) {
      let pos = 0;
      while (pos < f.value.length) {
        let v;
        [v, pos] = readVarint(f.value, pos);
        out.push(Number(v));
      }
    }
  }
  return out;
}

const first = (fields, number) => fields.find((f) => f.field === number);
const str = (fields, number) => { const f = first(fields, number); return f ? f.value.toString('utf8') : ''; };
const int = (fields, number) => { const f = first(fields, number); return f ? Number(f.value) : 0; };
const num = (fields, number) => { const f = first(fields, number); return f ? f.value : 0; };
const sub = (fields, number) => { const f = first(fields, number); return f ? readFields(f.value) : []; };

function stringMap(fields, number) {
  const map = new Map();
  for (const f of fields) {
    if (f.field !== number) continue;
    const entry = readFields(f.value);
    map.set(str(entry, 1), str(entry, 2));
  }
  return map;
}

// ---- SamplerData ----

const sum = (list) => list.reduce((a, b) => a + b, 0);

// StackTraceNode: 3 class, 4 method, 7 descriptor, 8 times (ms, one per time
// window), 9 children as indexes into the thread's flat node list.
function parseNode(buf) {
  const f = readFields(buf);
  return { className: str(f, 3), method: str(f, 4), desc: str(f, 7), time: sum(doubles(f, 8)), refs: ints(f, 9) };
}

// ThreadNode: 1 name, 3 flat node list, 4 times, 5 root indexes.
function parseThread(buf) {
  const f = readFields(buf);
  const nodes = f.filter((x) => x.field === 3).map((x) => parseNode(x.value));
  for (const node of nodes) {
    node.children = node.refs.map((i) => {
      if (!nodes[i]) throw new Error('node index ' + i + ' out of range');
      return nodes[i];
    });
    node.self = Math.max(0, node.time - sum(node.children.map((c) => c.time)));
  }
  const roots = ints(f, 5).map((i) => nodes[i]);
  return { name: str(f, 1), time: sum(doubles(f, 4)), roots, nodes };
}

function parseProfile(buf) {
  const top = readFields(buf);
  const meta = sub(top, 1);
  if (!meta.length && !top.some((f) => f.field === 2)) throw new Error('no metadata and no threads: not a spark sampler profile');
  const aggregator = sub(meta, 5);
  const platform = sub(meta, 7);
  const mspt = sub(sub(sub(meta, 8), 5), 1); // platform statistics > mspt > last 1 minute
  const tps = sub(sub(meta, 8), 4);
  const sources = new Map();
  for (const f of meta) {
    if (f.field !== 13) continue;
    const entry = readFields(f.value);
    const mod = readFields((first(entry, 2) || { value: Buffer.alloc(0) }).value);
    sources.set(str(entry, 1), { name: str(mod, 1), version: str(mod, 2) });
  }
  const windows = [];
  for (const f of top) {
    if (f.field !== 7) continue;
    const entry = readFields(f.value);
    const w = sub(entry, 2);
    windows.push({ id: int(entry, 1), ticks: int(w, 1), tps: num(w, 4), msptMedian: num(w, 5), msptMax: num(w, 6), entities: int(w, 8), blockEntities: int(w, 9), chunks: int(w, 10) });
  }
  return {
    comment: str(meta, 6),
    startTime: int(meta, 2),
    endTime: int(meta, 11),
    intervalMicros: int(meta, 3),
    ticks: int(meta, 12),
    includedTicks: int(aggregator, 4),
    tickThresholdMicros: int(aggregator, 3),
    platform: { name: str(platform, 2), version: str(platform, 3), minecraft: str(platform, 4) },
    mspt: mspt.length ? { mean: num(mspt, 1), max: num(mspt, 2), min: num(mspt, 3), median: num(mspt, 4), p95: num(mspt, 5) } : null,
    tps: tps.length ? { last1m: num(tps, 1), last5m: num(tps, 2), last15m: num(tps, 3) } : null,
    sources,
    windows,
    classSources: stringMap(top, 3),
    methodSources: stringMap(top, 4),
    threads: top.filter((f) => f.field === 2).map((f) => parseThread(f.value)),
  };
}

function readProfile(file) {
  return parseProfile(fs.readFileSync(file));
}

// ---- attribution ----

const DEFAULT_SYSTEMS = path.join(__dirname, 'spark-systems.json');

function loadSystems(file) {
  const raw = JSON.parse(fs.readFileSync(file || DEFAULT_SYSTEMS, 'utf8'));
  const compile = (list) => (list || []).map((s) => new RegExp(s));
  return {
    systems: (raw.systems || []).map((s) => ({ name: s.name, frames: compile(s.frames), idle: !!s.idle })),
    packages: (raw.packages || []).map((p) => ({ prefix: p.prefix, mod: p.mod })),
    blockEntityAnchors: compile(raw.blockEntityAnchors),
    entityAnchors: compile(raw.entityAnchors),
    wrappers: compile(raw.wrappers),
  };
}

const frameName = (node) => node.className + '.' + node.method;
const shortClass = (className) => className.slice(className.lastIndexOf('.') + 1);

// The mod a frame belongs to: spark's own answer first (it looks up which mod
// file each class was loaded from), then the package table.
function modOf(node, profile, rules) {
  const byMethod = profile.methodSources.get(node.className + ';' + node.method + ';' + node.desc);
  if (byMethod) return byMethod;
  const byClass = profile.classSources.get(node.className);
  if (byClass) return byClass;
  for (const p of rules.packages) if (node.className.startsWith(p.prefix)) return p.mod;
  return '(unknown)';
}

function add(map, key, value) {
  map.set(key, (map.get(key) || 0) + value);
}

// Under an anchor frame, the first frame that is not a vanilla wrapper is the
// thing being ticked: its class names the block entity or entity.
function tickedThings(node, rules, out) {
  if (rules.wrappers.some((re) => re.test(frameName(node)))) {
    for (const child of node.children) tickedThings(child, rules, out);
  } else add(out, node.className, node.time);
}

function analyse(profile, rules, threadName) {
  const wanted = threadName || 'Server thread';
  const thread = profile.threads.find((t) => t.name === wanted) || (threadName ? null : profile.threads[0]);
  if (!thread) throw new Error('no thread "' + wanted + '"; the profile has: ' + profile.threads.map((t) => t.name).join(', '));
  const mods = new Map();
  const systems = new Map();
  const blockEntities = new Map();
  const entities = new Map();
  const frames = new Map(); // inclusive time per Class.method, counted once per stack
  const walk = (node, inSystem, inAnchor, seen) => {
    const name = frameName(node);
    let fresh = false;
    if (!seen.has(name)) {
      seen.add(name);
      fresh = true;
      add(frames, name, node.time);
    }
    // Systems are listed most specific first. A frame claims its time for the
    // first system it matches; a more specific system found deeper takes its
    // share back out of the enclosing one (drills out of "block entities").
    let system = inSystem;
    const hit = rules.systems.findIndex((s) => s.frames.some((re) => re.test(name)));
    if (hit !== -1 && (system === null || hit < system)) {
      if (system !== null) add(systems, rules.systems[system].name, -node.time);
      system = hit;
      add(systems, rules.systems[hit].name, node.time);
    }
    // Time spent waiting for the next tick is not work: it stays out of the mods.
    if (system === null || !rules.systems[system].idle) add(mods, modOf(node, profile, rules), node.self);
    let anchor = inAnchor;
    if (!anchor) {
      const target = rules.blockEntityAnchors.some((re) => re.test(name)) ? blockEntities
        : rules.entityAnchors.some((re) => re.test(name)) ? entities : null;
      if (target) {
        anchor = true;
        for (const child of node.children) tickedThings(child, rules, target);
      }
    }
    for (const child of node.children) walk(child, system, anchor, seen);
    if (fresh) seen.delete(name);
  };
  for (const root of thread.roots) walk(root, null, false, new Set());
  // The server thread sleeps between ticks and spark samples the sleep too.
  // Systems marked idle are taken out: "total" is the time spent working.
  const sampled = thread.time || sum(thread.roots.map((r) => r.time));
  let idle = 0;
  for (const s of rules.systems) {
    if (!s.idle) continue;
    idle += systems.get(s.name) || 0;
    systems.delete(s.name);
  }
  const total = Math.max(0, sampled - idle);
  const ticks = profile.includedTicks || profile.ticks;
  add(systems, '(other)', Math.max(0, total - sum([...systems.values()])));
  return { thread: thread.name, sampled, idle, total, ticks, perTick: ticks ? total / ticks : null, mods, systems, blockEntities, entities, frames };
}

// ---- output ----

const sorted = (map) => [...map.entries()].sort((a, b) => b[1] - a[1]);
const fmt = (ms) => (ms >= 100 ? ms.toFixed(0) : ms >= 10 ? ms.toFixed(1) : ms.toFixed(3));

function table(title, map, result, top, label) {
  const rows = sorted(map).filter(([, ms]) => ms > 0).slice(0, top);
  if (!rows.length) return [];
  const lines = ['', title];
  for (const [key, ms] of rows) {
    const share = result.total ? ((100 * ms) / result.total).toFixed(1).padStart(5) + '%' : '';
    const per = result.ticks ? fmt(ms / result.ticks).padStart(9) + ' ms/tick' : fmt(ms).padStart(9) + ' ms';
    lines.push('  ' + per + '  ' + share + '  ' + (label ? label(key) : key));
  }
  return lines;
}

function describe(profile, file) {
  const lines = [path.basename(file) + (profile.comment ? ' - "' + profile.comment + '"' : '')];
  const seconds = profile.endTime && profile.startTime ? ((profile.endTime - profile.startTime) / 1000).toFixed(0) + ' s' : 'length unknown';
  lines.push('  ' + [profile.platform.name, profile.platform.minecraft].filter(Boolean).join(' ') + ', ' + seconds + ', ' + profile.ticks + ' ticks'
    + (profile.includedTicks ? ', ' + profile.includedTicks + ' of them over ' + profile.tickThresholdMicros / 1000 + ' ms (only those were sampled)' : ''));
  if (profile.mspt) lines.push('  tick length, last minute: mean ' + fmt(profile.mspt.mean) + ' ms, median ' + fmt(profile.mspt.median) + ', 95th percentile ' + fmt(profile.mspt.p95) + ', max ' + fmt(profile.mspt.max));
  return lines;
}

function report(file, options) {
  const profile = readProfile(file);
  const rules = loadSystems(options.systems);
  const result = analyse(profile, rules, options.thread);
  const top = options.top || 15;
  const lines = describe(profile, file);
  lines.push('  thread "' + result.thread + '": ' + fmt(result.total) + ' ms of work sampled' + (result.idle ? ' (and ' + fmt(result.idle) + ' ms waiting for the next tick, left out)' : '') + (result.perTick !== null ? ', ' + fmt(result.perTick) + ' ms per tick' : ' (no tick count in the profile: totals only)'));
  lines.push(...table('By system (most specific match wins)', result.systems, result, top));
  lines.push(...table('By mod (self time of each frame)', result.mods, result, top, (id) => {
    const meta = profile.sources.get(id);
    return meta && meta.version ? id + ' ' + meta.version : id;
  }));
  lines.push(...table('Block entities (by ticking class)', result.blockEntities, result, top, shortClass));
  lines.push(...table('Entities (by ticking class)', result.entities, result, top, shortClass));
  if (options.json) fs.writeFileSync(options.json, JSON.stringify(toJson(profile, result, file), null, 2) + '\n');
  return lines.join('\n');
}

function toJson(profile, result, file) {
  const obj = (map) => Object.fromEntries(sorted(map));
  return {
    file: path.basename(file), comment: profile.comment, thread: result.thread, ticks: result.ticks, totalMs: result.total, idleMs: result.idle, msPerTick: result.perTick,
    mspt: profile.mspt, systems: obj(result.systems), mods: obj(result.mods), blockEntities: obj(result.blockEntities), entities: obj(result.entities),
  };
}

// Compares ms per tick (or, with no tick counts, share of the thread) across profiles.
function compare(files, options) {
  const rules = loadSystems(options.systems);
  const runs = files.map((file) => {
    const profile = readProfile(file);
    return { file, profile, result: analyse(profile, rules, options.thread) };
  });
  const perTick = runs.every((r) => r.result.ticks);
  const value = (r, ms) => (perTick ? ms / r.result.ticks : r.result.total ? (100 * ms) / r.result.total : 0);
  const unit = perTick ? 'ms per tick' : '% of the thread (a profile has no tick count)';
  const lines = ['Comparing ' + runs.length + ' profiles, in ' + unit + '. The last column is last minus first.'];
  runs.forEach((r, i) => lines.push('  ' + String.fromCharCode(65 + i) + ': ' + path.basename(r.file) + (r.profile.comment ? ' - "' + r.profile.comment + '"' : '')));
  const section = (title, pick, top) => {
    const keys = new Map();
    for (const r of runs) for (const [k, ms] of pick(r.result)) keys.set(k, Math.max(keys.get(k) || 0, value(r, ms)));
    const rows = sorted(keys).filter(([, v]) => v > 0).slice(0, top);
    if (!rows.length) return;
    lines.push('', title, '  ' + runs.map((_, i) => String.fromCharCode(65 + i).padStart(9)).join('') + '    change');
    for (const [k] of rows) {
      const vals = runs.map((r) => value(r, pick(r.result).get(k) || 0));
      const delta = vals[vals.length - 1] - vals[0];
      lines.push('  ' + vals.map((v) => fmt(v).padStart(9)).join('') + ('  ' + (delta >= 0 ? '+' : '') + fmt(delta)).padStart(10) + '  ' + k);
    }
  };
  section('Whole thread', (res) => new Map([['whole thread', res.total]]), 1);
  section('By system', (res) => res.systems, options.top || 15);
  section('By mod', (res) => res.mods, options.top || 15);
  section('Block entities', (res) => new Map([...res.blockEntities].map(([k, v]) => [shortClass(k), v])), options.top || 15);
  section('Entities', (res) => new Map([...res.entities].map(([k, v]) => [shortClass(k), v])), options.top || 15);
  return lines.join('\n');
}

// Budget file: { "tick_ms": 50, "systems": { name: ms }, "mods": { id: ms },
// "block_entities": { class: ms }, "entities": { class: ms }, "frames": { "Class.method": ms } }.
// All limits are ms per tick. Class and frame keys match the end of the full name.
function check(file, options) {
  if (!options.budget) throw new Error('check needs --budget <file>');
  const budget = JSON.parse(fs.readFileSync(options.budget, 'utf8'));
  const profile = readProfile(file);
  const result = analyse(profile, loadSystems(options.systems), options.thread);
  if (!result.ticks) throw new Error('the profile has no tick count, so ms per tick is unknown: nothing to check');
  const lines = describe(profile, file);
  let over = 0;
  const line = (label, ms, limit) => {
    const bad = ms > limit;
    if (bad) over++;
    lines.push('  ' + (bad ? 'OVER' : 'ok  ') + '  ' + fmt(ms).padStart(8) + ' of ' + String(limit).padStart(6) + ' ms/tick  ' + label);
  };
  const bySuffix = (map, key) => sum([...map].filter(([k]) => k === key || k.endsWith('.' + key)).map(([, v]) => v));
  if (budget.tick_ms !== undefined) line('whole thread', result.perTick, budget.tick_ms);
  for (const [k, limit] of Object.entries(budget.systems || {})) line('system: ' + k, (result.systems.get(k) || 0) / result.ticks, limit);
  for (const [k, limit] of Object.entries(budget.mods || {})) line('mod: ' + k, (result.mods.get(k) || 0) / result.ticks, limit);
  for (const [k, limit] of Object.entries(budget.block_entities || {})) line('block entity: ' + k, bySuffix(result.blockEntities, k) / result.ticks, limit);
  for (const [k, limit] of Object.entries(budget.entities || {})) line('entity: ' + k, bySuffix(result.entities, k) / result.ticks, limit);
  for (const [k, limit] of Object.entries(budget.frames || {})) line('frame: ' + k, bySuffix(result.frames, k) / result.ticks, limit);
  lines.push(over ? over + ' over budget' : 'within budget');
  return { text: lines.join('\n'), over };
}

// ---- writing profiles (tests and samples only) ----

function varint(n) {
  let v = BigInt(n);
  const bytes = [];
  do {
    let b = Number(v & 0x7fn);
    v >>= 7n;
    if (v) b |= 0x80;
    bytes.push(b);
  } while (v);
  return Buffer.from(bytes);
}
const key = (field, wire) => varint((field << 3) | wire);
const vint = (field, n) => Buffer.concat([key(field, 0), varint(n)]);
const bytes = (field, buf) => Buffer.concat([key(field, 2), varint(buf.length), buf]);
const text = (field, s) => bytes(field, Buffer.from(s, 'utf8'));
const dbl = (field, d) => { const b = Buffer.alloc(8); b.writeDoubleLE(d); return Buffer.concat([key(field, 1), b]); };
const packedDoubles = (field, list) => { const b = Buffer.alloc(8 * list.length); list.forEach((d, i) => b.writeDoubleLE(d, 8 * i)); return bytes(field, b); };
const packedInts = (field, list) => bytes(field, Buffer.concat(list.map((n) => varint(n))));

// spec: { comment, ticks, includedTicks, mspt: {mean, median, p95, max}, classSources: {class: mod},
//   sources: {mod: version}, threads: [{ name, frames: [tree] }] }, a tree being
//   ['Class.method', ms, [children]]. Thread time is the sum of its roots.
function encodeProfile(spec) {
  const parts = [];
  const meta = [vint(2, spec.startTime || 1000), vint(3, 4000), text(6, spec.comment || ''), vint(11, spec.endTime || 301000), vint(12, spec.ticks || 0)];
  if (spec.includedTicks) meta.push(bytes(5, Buffer.concat([vint(3, 50000), vint(4, spec.includedTicks)])));
  meta.push(bytes(7, Buffer.concat([text(2, 'NeoForge'), text(4, '1.21.1')])));
  if (spec.mspt) {
    const m = spec.mspt;
    const values = Buffer.concat([dbl(1, m.mean), dbl(2, m.max), dbl(3, m.min || 0), dbl(4, m.median), dbl(5, m.p95)]);
    meta.push(bytes(8, bytes(5, bytes(1, values))));
  }
  for (const [mod, version] of Object.entries(spec.sources || {})) meta.push(bytes(13, Buffer.concat([text(1, mod), bytes(2, Buffer.concat([text(1, mod), text(2, version)]))])));
  parts.push(bytes(1, Buffer.concat(meta)));
  for (const thread of spec.threads) {
    const flat = [];
    const place = (tree) => {
      const [name, ms, children = []] = tree;
      const refs = children.map(place);
      const dot = name.lastIndexOf('.');
      flat.push(Buffer.concat([text(3, name.slice(0, dot)), text(4, name.slice(dot + 1)), text(7, '()V'), packedDoubles(8, [ms]), packedInts(9, refs)]));
      return flat.length - 1;
    };
    const roots = thread.frames.map(place);
    const total = sum(thread.frames.map((f) => f[1]));
    parts.push(bytes(2, Buffer.concat([text(1, thread.name), ...flat.map((n) => bytes(3, n)), packedDoubles(4, [total]), packedInts(5, roots)])));
  }
  for (const [cls, mod] of Object.entries(spec.classSources || {})) parts.push(bytes(3, Buffer.concat([text(1, cls), text(2, mod)])));
  return Buffer.concat(parts);
}

// ---- command line ----

function parseArgs(argv) {
  const options = {};
  const files = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a.startsWith('--')) {
      const name = a.slice(2);
      if (!['thread', 'top', 'json', 'budget', 'systems'].includes(name)) throw new Error('unknown option ' + a);
      if (i + 1 >= argv.length) throw new Error(a + ' needs a value');
      options[name] = name === 'top' ? Number(argv[++i]) : argv[++i];
    } else files.push(a);
  }
  return { options, files };
}

function main(argv) {
  const [command, ...rest] = argv;
  const { options, files } = parseArgs(rest);
  if (command === 'report' && files.length === 1) {
    console.log(report(files[0], options));
    return 0;
  }
  if (command === 'compare' && files.length >= 2) {
    console.log(compare(files, options));
    return 0;
  }
  if (command === 'check' && files.length === 1) {
    const { text: out, over } = check(files[0], options);
    console.log(out);
    return over ? 1 : 0;
  }
  console.error('usage: node tools/spark-report.js report <profile> | compare <profile> <profile> [...] | check <profile> --budget <file>');
  console.error('       options: --thread <name> --top <n> --json <file> --systems <file>');
  return 2;
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error('spark-report: ' + err.message);
    process.exitCode = 2;
  }
}

module.exports = { analyse, check, compare, encodeProfile, loadSystems, main, parseProfile, readFields, readProfile, report };
