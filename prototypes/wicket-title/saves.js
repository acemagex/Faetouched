// Lays what an opening through the door left behind beside what a normal opening leaves: the running world's ids, tags, recipes
// and settings, the save on the disk, and the chat. README.md, "The door".
//   node saves.js <folder with the .txt files of Digest>
//   node saves.js --self-test      each kind of fault planted in good results must be found, alone
'use strict';
const fs = require('fs');
const path = require('path');

const NORMAL = ['normal1', 'normal2', 'normal3'];
const PLAYED = ['door', 'again', 'short', 'late'];
// chosen and given up: nobody was in them, so the world before they were copied is the measure
const UNTOUCHED = ['givenup', 'switched'];
// What two openings of the same save differ in by themselves: clocks, the land made meanwhile, where the player ended up.
const CLOCKS = [
  /^level\/Data\/(LastPlayed|Time|DayTime|DataPacks|WanderingTrader|ServerBrands|rainTime|thunderTime|clearWeatherTime)/,
  /^(level\/Data\/Player|player)\/(Pos|Motion|Rotation|foodExhaustionLevel|foodSaturationLevel|foodTickTimer|OnGround|FallDistance|HurtTime|HurtByTimestamp|Fire|SleepTimer|TimeSinceRest|XpSeed|LastDeathLocation|active_effects\/\d+\/duration)/,
  /^file (.*\/)?(region|entities|poi)\//,
  /^stats\/.*\/minecraft:custom\/minecraft:(play_time|total_world_time|time_since_death|time_since_rest|walk_one_cm|fall_one_cm|walk_on_water_one_cm|walk_under_water_one_cm|swim_one_cm|sneak_time)/,
  /^([^/]+\/)*data\/raids(_end)?\.dat\/data\/Tick = /,
];
const clock = (l) => CLOCKS.some((r) => r.test(l));
// The player's own clock: it may be off by the ticks an opening takes, but not by the time someone waited in the castle.
const OWN_CLOCK = /^((?:level\/Data\/Player|player)\/warden_spawn_tracker\/ticks_since_last_warning) = (\d+)$/;
const closeTo = (l, others) => { const m = OWN_CLOCK.exec(l); return !!m && others.some((o) => { const n = OWN_CLOCK.exec(o); return n && n[1] === m[1] && Math.abs(n[2] - m[2]) <= 40; }); };
// The game keeps a player's attributes without an order, and may turn it round each time it reads and stores them: here each goes by its name.
const PLACE = /^((?:level\/Data\/Player|player)\/attributes\/)(\d+)(\/.*)$/;
function byName(lines) {
  const names = new Map();
  for (const l of lines) { const m = PLACE.exec(l), id = m && /^\/id = (.*)$/.exec(m[3]); if (id) names.set(m[1] + m[2], id[1]); }
  return lines.map((l) => { const m = PLACE.exec(l); return m && names.has(m[1] + m[2]) ? m[1] + names.get(m[1] + m[2]) + m[3] : l; });
}
// Opened beside the castle, closed for want of memory, and opened again in the ordinary way: that one was left once more, and the game counts it. No other world, and no more than one.
const LEFT = /^(stats\/.*\/minecraft:custom\/minecraft:leave_game) = (\d+)$/;
function leftTwice(lines) {
  return lines.map((l) => { const m = LEFT.exec(l); return m ? `${m[1]} = ${m[2] - 1}` : l; });
}
/** What a line is about, without its value and without the moment an advancement was reached. */
const about = (l) => l.slice(2).split(' = ')[0];
const plain = (l) => (/^advancements\/.*\/criteria\//.test(l) ? l.split(' = ')[0] : l);

function differences(a, b, ignore = () => false) {
  const x = a.map(plain), y = b.map(plain), A = new Set(x), B = new Set(y);
  return [...x.filter((l) => !B.has(l) && !ignore(l) && !closeTo(l, y)).map((l) => '- ' + l), ...y.filter((l) => !A.has(l) && !ignore(l) && !closeTo(l, x)).map((l) => '+ ' + l)];
}

/** texts: { name: [line] }. pack: mods have clocks of their own, and what normal openings differ in is not held against the door. */
function judge(texts, pack) {
  const out = [], say = (ok, name, more) => out.push({ ok: !!ok, name, more: typeof more === 'string' ? more : JSON.stringify(more) });
  const T = (n) => texts['tables-' + n] || [], S = (n) => { const l = byName(texts['saved-' + n] || []); return n === 'late' ? leftTwice(l) : l; }, C = (n) => texts['chat-' + n];
  const planted = differences(T('normal1'), T('planted-setting'));
  say(T('normal1').length > 1000 && planted.length === 2, 'control: one setting changed on purpose is found', planted.slice(0, 8));
  const own = new Set();
  for (const n of NORMAL.slice(1)) for (const l of [...differences(T('normal1'), T(n)), ...differences(S('normal1'), S(n), clock)]) own.add(about(l));
  say(T('normal2').length > 1000 && T('normal3').length > 1000 && S('normal2').length > 100 && S('normal3').length > 100 && own.size < (pack ? 80 : 1), 'the normal openings are nearly alike', `${own.size}: ${[...own].slice(0, 80).join('; ')}`);
  const strange = (l) => !own.has(about(l));
  for (const n of PLAYED) {
    const a = differences(T('normal1'), T(n)).filter(strange), b = differences(S('normal1'), S(n), clock).filter(strange);
    say(T(n).length > 1000 && !a.length, `${n}: ids, tags, recipes and settings as in a normal opening`, a.slice(0, 8));
    say(S(n).length > 100 && !b.length, `${n}: the save on the disk as after a normal opening`, b.slice(0, 12));
    const said = C(n) && C('normal1') ? differences(C('normal1'), C(n)) : ['not written'];
    say(!said.length, `${n}: the chat reads as after a normal opening`, said.slice(0, 6));
  }
  for (const n of UNTOUCHED) {
    const b = differences(S('source'), S(n), clock).filter(strange);
    say(S(n).length > 100 && !b.length, `${n}: a world that was given up is as it was before`, b.slice(0, 12));
  }
  return { rows: out, own: [...own] };
}

function read(dir) {
  const texts = {};
  for (const n of fs.existsSync(dir) ? fs.readdirSync(dir) : []) if (n.endsWith('.txt')) texts[n.slice(0, -4)] = fs.readFileSync(path.join(dir, n), 'utf8').split(/\r?\n/).filter(Boolean);
  return texts;
}

function good(pack) {
  const table = Array.from({ length: 1200 }, (_, i) => `id block a:${i} ${i}`).concat('config x y = true');
  const saved = Array.from({ length: 120 }, (_, i) => `player/Inventory/${i} = ${i}`).concat('level/Data/Time = 5', 'player/warden_spawn_tracker/ticks_since_last_warning = 463', 'advancements/u.json/minecraft:story/root/criteria/x = "2026-01-01"', 'stats/u.json/stats/minecraft:custom/minecraft:jump = 0', 'data/raids.dat/data/NextAvailableID = 1');
  const t = { 'tables-planted-setting': table.map((l) => l.replace('y = true', 'y = false')) };
  [...NORMAL, ...PLAYED, ...UNTOUCHED, 'source'].forEach((n, i) => {
    t['tables-' + n] = [...table];
    t['saved-' + n] = [...saved.map((l) => l.replace('Time = 5', 'Time = ' + i).replace('2026-01-01', '2026-01-0' + (i % 9 + 1)))];
    // the order of the two is turned round in every other world
    const [a, b] = i % 2 ? [1, 0] : [0, 1];
    t['saved-' + n].push(`player/attributes/${a}/base = 3.0d`, `player/attributes/${a}/id = a:near`, `player/attributes/${b}/base = 4.5d`, `player/attributes/${b}/id = a:far`,
      `stats/u.json/stats/minecraft:custom/minecraft:leave_game = ${n === 'late' ? 4 : 3}`, `DIM1/data/raids_end.dat/data/Tick = ${700 + i}`);
    t['chat-' + n] = ['chat Welcome'];
    if (pack) t['saved-' + n].push('player/somemod/clock = ' + i);
  });
  return t;
}

function selfTest() {
  const faults = {
    'a changed id': (t) => { t['tables-door'][3] = 'id block a:3 77'; },
    'a changed setting': (t) => { t['tables-again'][1200] = 'config x y = false'; },
    'a lost item': (t) => { t['saved-again'].splice(4, 1); },
    'an item from the castle': (t) => { t['saved-door'].push('player/Inventory/200 = 1'); },
    'aged while waiting': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('= 463', '= 900')); },
    'an advancement from the castle': (t) => { t['saved-door'].push('advancements/u.json/a:b/criteria/c = "2026-01-01"'); },
    'a jump that was made in the castle': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('jump = 0', 'jump = 9')); },
    'an attribute that changed': (t) => { t['saved-late'] = t['saved-late'].map((l) => l.replace('= 4.5d', '= 6.0d')); },
    'an attribute lost': (t) => { t['saved-door'] = t['saved-door'].filter((l) => !/attributes\/0\//.test(l)); },
    'left once more through the door': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('leave_game = 3', 'leave_game = 4')); },
    'left twice more': (t) => { t['saved-late'] = t['saved-late'].map((l) => l.replace('leave_game = 4', 'leave_game = 5')); },
    'a raid from the castle': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('NextAvailableID = 1', 'NextAvailableID = 2')); },
    'a line of chat from the castle': (t) => { t['chat-door'].push('chat hello'); },
    'a welcome that never came': (t) => { t['chat-late'] = []; },
    'a file more': (t) => { t['saved-short'].push('file data/castle.dat'); },
    'a world given up that changed': (t) => { t['saved-givenup'].splice(7, 1); },
    'a record that was not written': (t) => { delete t['saved-switched']; },
    'the planted setting is not found': (t) => { t['tables-planted-setting'] = t['tables-normal1']; },
  };
  let failed = 0;
  for (const pack of [false, true]) {
    const bad = judge(good(pack), pack).rows.filter((x) => !x.ok);
    if (bad.length) { failed++; console.log('FAILED: good results are refused\n' + bad.map((x) => `  ${x.name}: ${x.more}`).join('\n')); }
    for (const [name, plant] of Object.entries(faults)) {
      const t = good(pack);
      plant(t);
      const found = judge(t, pack).rows.filter((x) => !x.ok);
      if (found.length !== 1) { failed++; console.log(`FAILED: "${name}" was found ${found.length} times: ${found.map((x) => x.name).join('; ')}`); }
    }
  }
  console.log(failed ? `${failed} failed` : `ok: good results pass, and each of ${Object.keys(faults).length} planted faults is found, alone`);
  return failed ? 1 : 0;
}

function report(dir, pack) {
  const { rows, own } = judge(read(dir), pack);
  for (const x of rows) console.log(`${x.ok ? 'ok  ' : 'FAIL'} ${x.name}${x.ok ? '' : ': ' + x.more}`);
  if (own.length) console.log('Normal openings differ among themselves in: ' + own.join('; '));
  return rows.filter((x) => !x.ok).length;
}

module.exports = { report };
if (require.main === module) {
  if (process.argv[2] === '--self-test') process.exitCode = selfTest();
  else if (!process.argv[2]) { console.error('node saves.js <folder> [pack] | --self-test'); process.exitCode = 2; } else process.exitCode = report(path.resolve(process.argv[2]), process.argv[3] === 'pack') ? 1 : 0;
}
