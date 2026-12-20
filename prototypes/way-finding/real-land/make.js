'use strict';
// Made land.txt and cases.json from the author's test of the Leshy's leap (2026-12-17, 15:00 to 15:14, "New World (78)"):
//   node prototypes/way-finding/real-land/make.js <folder>
// The folder holds copies: region/ and entities/ of the world, and latest-copy.log, the game's log. Never the save itself.
// The log has the goals and their times, not where the Leshy stood nor what became of it. So each case is judged by the script
// he ran, leshyLeap, over this land, from where the Leshy most likely stood: at the goal before, if it could have got there.
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { open } = require('./read-region.js');
const { load } = require('./land.js');

const AREA = { x: [-575, -455], y: [45, 100], z: [545, 650] };
const NONE = /:(air|cave_air|short_grass|tall_grass|fern|large_fern|grass_sprouts|seagrass|tall_seagrass|glow_lichen|poppy|dandelion|pink_tulip|lily_of_the_valley|fireweed|pink_lupine|tsubaki)$/;
const THIN = /:(bamboo|bamboo_branch|icicle|silk_cocoon|small_amethyst_bud|medium_amethyst_bud|amethyst_cluster|ice_sheet|barnacles)$/;
function letter(b) {
  if (/:(water|bubble_column)$/.test(b.name) || /:(tall_)?seagrass$/.test(b.name)) return '~';
  if (NONE.test(b.name)) return '.';
  if (/:magma_block$/.test(b.name)) return '!';
  if (THIN.test(b.name)) return 't';
  return /leaves$/.test(b.name) ? 'l' : '#';
}

const dir = process.argv[2], world = open(dir), lines = [];
for (let z = AREA.z[0]; z <= AREA.z[1]; z++) {
  const cols = [];
  for (let x = AREA.x[0]; x <= AREA.x[1]; x++) {
    let c = '';
    for (let y = AREA.y[0]; y <= AREA.y[1]; y++) { const b = world.block(x, y, z); if (!b) throw new Error(`no chunk at ${x} ${z}`); c += letter(b); }
    cols.push(c.replace(/(.)\1*/g, (m, k) => k + m.length));
  }
  const out = [];
  for (let i = 0; i < cols.length;) { let n = 1; while (cols[i + n] === cols[i]) n++; out.push(cols[i]); if (n > 1) out.push(`=${n - 1}`); i += n; }
  lines.push(out.join(' '));
}
fs.writeFileSync(path.join(__dirname, 'land.txt'), [[...AREA.x, ...AREA.y, AREA.z[0]].join(' '), ...lines].join('\n') + '\n');

// ---- the cases ----

const K = path.join(__dirname, '../../../minecraft/kubejs'), own = {}, any = new Proxy({}, { get: () => () => any });
vm.compileFunction(fs.readFileSync(path.join(K, 'startup_scripts/faetouched_leshy.js'), 'utf8'), ['JsonIO', 'StartupEvents', 'Platform', 'Java', 'global'])({ read: () => JSON.parse(fs.readFileSync(path.join(K, 'assets/faetouched/gait/leshy.json'), 'utf8')) }, any, any, any, own);
const { leshyLeap } = vm.compileFunction(`${fs.readFileSync(path.join(K, 'server_scripts/faetouched_leshy_leap.js'), 'utf8')}\nreturn { leshyLeap }`, ['global'])(own);
const land = load(), round = (v) => Math.round(v * 10) / 10;

const log = fs.readFileSync(path.join(dir, 'latest-copy.log'), 'utf8').split('\n').filter((l) => l.includes('[CHAT]'));
const seconds = (l) => { const m = / (\d+):(\d+):(\d+)\./.exec(l); return m[1] * 3600 + m[2] * 60 + Number(m[3]); }, clock = (l) => / (\d+:\d+:\d+)\./.exec(l)[1];
const cases = [];
let stood = null, how = 'a Leshy just put down, its place not in the log';
for (let i = 0; i < log.length; i++) {
  const l = log[i], m = /makes for (-?\d+) (-?\d+) (-?\d+)/.exec(l);
  if (/A Leshy, eight blocks/.test(l)) { stood = null; how = 'a Leshy just put down, its place not in the log'; continue; }
  if (/comes to you|goes to and fro/.test(l)) { stood = null; how = 'moved by another command since'; continue; }
  if (!m) continue;
  const goal = { x: Number(m[1]) + 0.5, y: Number(m[2]), z: Number(m[3]) + 0.5 }, next = log.slice(i + 1).find((q) => /makes for|comes to you|goes to and fro|Removed/.test(q));
  const c = { time: clock(l), goal: [Number(m[1]), goal.y, Number(m[3])], ground: land.at(Number(m[1]), goal.y - 1, Number(m[3])), room: land.free(goal.x, goal.y, goal.z, 4.95), nextCommandAfter: next ? seconds(next) - seconds(l) : null, from: stood && [round(stood.x), stood.y, round(stood.z)], fromIs: how };
  if (stood) {
    const dx = goal.x - stood.x, dz = goal.z - stood.z, gap = Math.hypot(dx, dz), yaw = Math.atan2(dz, dx) * 180 / Math.PI - 90;
    c.away = round(gap); c.rise = goal.y - stood.y;
    c.straight = round(land.open(stood.x, stood.y, stood.z, dx / gap, dz / gap, gap));
    const cut = c.straight < gap - 0.1, tell = (r) => (r.ok ? { land: [round(r.land.x), r.land.y, round(r.land.z)], on: r.feet ? 'feet' : 'hands', ticks: r.ticks, left: round(r.left) } : r.why);
    const ask = (at, moving) => tell(leshyLeap(land, { ...at, yaw, moving, past: [], clear: cut ? Math.max(0, c.straight - Math.hypot(at.x - stood.x, at.z - stood.z)) : 0 }, goal));
    c.leapFromStanding = ask(stood, false);
    // out of the sprint: from each block of the clear run, the first that gives a leap, or the last reason
    c.leapFromSprint = 'no run for it';
    let y = stood.y;
    for (let d = 9; d <= c.straight && typeof c.leapFromSprint === 'string'; d++) {
      const x = stood.x + dx / gap * d, z = stood.z + dz / gap * d, top = land.tops(x, z, y + 1.05, y - 1.05)[0];
      if (top != null) y = top;
      c.leapFromSprint = ask({ x, y, z }, true);
    }
  }
  cases.push(c);
  if (c.room) { stood = goal; how = 'the goal before, if it got there'; } else how = stood ? 'the last goal it could stand at' : how;
}
const last = world.entities('faetouched:leshy').map((e) => ({ at: e.Pos.map(round), leapt: e.KubeJSPersistentData && e.KubeJSPersistentData.leshy_leapt })).filter((e) => e.leapt);
fs.writeFileSync(path.join(__dirname, 'cases.json'), `{"savedLeshies": ${JSON.stringify(last)},\n"cases": [\n${cases.map((c) => JSON.stringify(c)).join(',\n')}\n]}\n`);
console.log(`${cases.length} cases`);
