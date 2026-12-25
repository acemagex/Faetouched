// Judges the runs of run.js.
//   node check.js <run folder: fix on> <run folder: fix off> [<run folder: the Stint before>]
//   node check.js --stint <run folder> [<run folder: the Stint before>]   only the scene beside a stint
//   node check.js --self-test      each kind of fault planted in good results must be found, alone
'use strict';
const fs = require('fs');
const path = require('path');

const O = 'overworld', N = 'the_nether';
const after = (a, b) => `${a}>${b}@${b}`; // the player is in the new level when mods are told
const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);

/** { part or "stint <name>": row } from a log. A part written twice is a fault of the scene, so the later one doesn't hide the first. */
function rows(text) {
  const out = {};
  for (const m of text.matchAll(/PORTALCROSS (\{.*\})/g)) {
    const o = JSON.parse(m[1]), key = o.part || 'stint ' + o.stint;
    out[key] = out[key] ? { twice: key } : o;
  }
  return out;
}

function events(on, off) {
  const out = [];
  const say = (ok, name, row) => out.push({ ok: !!ok, name, row: row ? JSON.stringify(row) : 'missing' });
  const at = (r, dim) => r && r.server === dim && r.client === dim && r.apart < 1 && r.serverRides === r.clientRides;
  const players = (r) => r.before.filter((x) => x.startsWith('player>'));
  const trip = (r, a, b) => at(r, b) && same(r.after, [after(a, b)]) && same(players(r), ['player>' + b]);

  for (const [w, R] of [['on', on], ['off', off]]) {
    say(trip(R['command-there'], O, N), `control, fix ${w}: a command posts both events once, there`, R['command-there']);
    say(trip(R['command-back'], N, O), `control, fix ${w}: and back`, R['command-back']);
  }
  for (const [n, a, b] of [['walk-there', O, N], ['walk-back', N, O]]) {
    say(at(off[n], b) && !off[n].after.length && !off[n].before.length, `the gap, fix off: ${n} crosses and posts nothing`, off[n]);
    say(trip(on[n], a, b), `fix on: ${n} posts both once`, on[n]);
  }
  // a call from another mod's code can't be refused, so only the event after it is posted
  for (const [n, a, b] of [['api-there', O, N], ['api-back', N, O]]) say(at(on[n], b) && same(on[n].after, [after(a, b)]), `fix on: ${n} posts the event once`, on[n]);
  say(on.item && on.item.before.includes('item>' + N) && on.item.entity === N && !on.item.after.length, 'fix on: an item is asked about and crosses', on.item);
  say(trip(on.pearl, O, N), 'fix on: a pearl through the portal brings its thrower, both events once', on.pearl);
  say(trip(on.ride, O, N) && on.ride.serverRides, 'fix on: a rider crosses with the horse, both events once', on.ride);

  const item = on['refused-item'];
  say(item && item.before.length && item.before.every((x) => x === `item>${N}:refused`) && item.entity === O, 'fix on: a refused item stays', item);
  for (const n of ['refused-walk', 'refused-ride']) {
    const r = on[n];
    say(at(r, O) && !r.after.length && players(r).length && players(r).every((x) => x.endsWith(':refused')), `fix on: ${n}, the player stays, the same on both sides`, r);
    say(at(off[n], N), `the gap, fix off: ${n} crosses, the refusal is not asked for`, off[n]);
  }
  say(on['refused-ride'] && on['refused-ride'].serverRides, 'fix on: a refused rider still rides', on['refused-ride']);
  say(at(on['ride-after-refusal'], O) && on['ride-after-refusal'].serverRides && on['refused-ride'] && on['ride-after-refusal'].z < on['refused-ride'].z - 1,
    'fix on: and can still steer away, both sides agreeing', on['ride-after-refusal']);
  const pearl = on['refused-pearl'], leak = off['refused-pearl'];
  say(at(pearl, O) && !pearl.after.length && same(players(pearl), [`player>${N}:refused`]), 'fix on: a refused pearl leaves its thrower where they are', pearl);
  say(leak && leak.server === N && same(players(leak), [`player>${N}:refused`]), 'the gap, fix off: the pearl teleports a refused thrower anyway', leak);

  const planted = on['planted-twice'];
  say(planted && planted.after.length === 2 && !trip(planted, O, N), 'planted fault: a double post is seen', planted);
  say(trip(on['last-back'], N, O), 'fix on: clean again after the plant', on['last-back']);
  return out;
}

const MOMENTS = ['begun', 'crossed', 'back', 'ordinary change', 'home', 'changed', 'ended'];
function stint(R, kind) {
  const out = [];
  const say = (ok, name, row) => out.push({ ok: !!ok, name, row: row ? JSON.stringify(row) : 'missing' });
  for (const m of MOMENTS) {
    const r = R[`stint ${kind} ${m}`];
    const want = m === 'ended' ? 'none' : m === 'changed' ? 'released' : 'running';
    // whoever has the record is on the server's list, and whoever is on the list has it
    const agree = r && r.server === want && (r.client === 'none' ? r.holds === 0 : r.client === want && r.holds > 0);
    const near = !['begun', 'home', 'crossed', 'back', 'changed'].includes(m) || (r && r.client !== 'none');
    say(agree && near, `Stint, ${kind}, ${m}: the server's list and the client agree`, r);
  }
  return out;
}

/** The older Stint: the crossing leaves the client a record the server no longer counts, a change is missed, a ghost stays. */
function stintBefore(R, kind) {
  const [c, h, e] = ['crossed', 'changed', 'ended'].map((m) => R[`stint ${kind} ${m}`]);
  return [
    { ok: !!c && c.client === 'running' && c.holds === 0, name: `the fault, Stint before, ${kind}: the client keeps a record the server no longer counts`, row: JSON.stringify(c) },
    { ok: !!h && h.server === 'released' && h.client === 'running', name: `the fault, Stint before, ${kind}: a change is missed`, row: JSON.stringify(h) },
    { ok: !!e && e.server === 'none' && e.client !== 'none', name: `the fault, Stint before, ${kind}: a ghost stays`, row: JSON.stringify(e) },
  ];
}

const KINDS = ['blocks', 'entity'];

function selfTest() {
  const row = (dim, o) => ({ server: dim, client: dim, before: [], after: [], serverRides: false, clientRides: false, apart: 0, z: 2, ...o });
  const trip = (a, b, o) => row(b, { before: ['player>' + b], after: [after(a, b)], ...o });
  const good = () => {
    const ride = { serverRides: true, clientRides: true }, refusedPlayer = { before: [`player>${N}:refused`, `player>${N}:refused`] };
    const on = {
      'command-there': trip(O, N), 'command-back': trip(N, O), 'walk-there': trip(O, N), 'walk-back': trip(N, O),
      'api-there': trip(O, N, { before: [] }), 'api-back': trip(N, O, { before: [] }), item: row(O, { before: ['item>' + N], entity: N }),
      pearl: trip(O, N, { before: ['ender_pearl>' + N, 'player>' + N] }), ride: trip(O, N, ride), 'refused-item': row(O, { before: [`item>${N}:refused`], entity: O }),
      'refused-walk': row(O, refusedPlayer), 'refused-ride': row(O, { ...refusedPlayer, ...ride, z: 4 }), 'ride-after-refusal': row(O, { ...ride, z: -4 }),
      'refused-pearl': row(O, { before: ['ender_pearl>' + N, `player>${N}:refused`] }), 'planted-twice': trip(O, N, { after: [after(O, N), after(O, N)] }), 'last-back': trip(N, O),
    };
    const off = {
      'command-there': trip(O, N), 'command-back': trip(N, O), 'walk-there': row(N), 'walk-back': row(O), 'refused-walk': row(N), 'refused-ride': row(N, ride),
      'refused-pearl': row(N, { before: [`player>${N}:refused`] }),
    };
    for (const m of MOMENTS) on['stint blocks ' + m] = { server: m === 'ended' ? 'none' : m === 'changed' ? 'released' : 'running', client: m === 'ended' ? 'none' : m === 'changed' ? 'released' : 'running', holds: m === 'ended' ? 0 : 1 };
    return [on, off];
  };
  let bad = 0;
  const t = (name, plant, want) => {
    const [on, off] = good();
    plant(on, off);
    const found = [...events(on, off), ...stint(on, 'blocks')].filter((x) => !x.ok).map((x) => x.name);
    if (found.length !== want) bad++;
    console.log(found.length === want ? 'ok ' : 'BAD', name, found.length ? '-> ' + found.join(' / ') : '');
  };
  t('good results', () => {}, 0);
  t('posted twice', (a) => a['walk-there'].after.push(after(O, N)), 1);
  t('from and to swapped', (a) => { a['walk-back'].after = [`${O}>${N}@${O}`]; }, 1);
  t('told too early', (a) => { a['walk-there'].after = [`${O}>${N}@${O}`]; }, 1);
  t('a refused player crosses', (a) => { a['refused-walk'].server = N; }, 1);
  t('no gap without the fix', (a, b) => { b['walk-there'] = trip(O, N); }, 1);
  t('a part is missing', (a) => { delete a.item; }, 1);
  t('the client is left behind', (a) => { a['walk-there'].client = O; }, 1);
  t('the plant is not seen', (a) => { a['planted-twice'] = trip(O, N); }, 1);
  t('the pearl overrules the refusal', (a) => { a['refused-pearl'] = row(N, { before: [`player>${N}:refused`] }); }, 1);
  t('the pearl does not leak without the fix', (a, b) => { b['refused-pearl'] = row(O, { before: [`player>${N}:refused`] }); }, 1);
  t('a refused rider is off the horse on one side', (a) => { a['refused-ride'].clientRides = false; }, 1);
  t('a refused rider is far from where the server has them', (a) => { a['refused-ride'].apart = 6; }, 1);
  t('the rider is stuck after it', (a) => { a['ride-after-refusal'].z = 4; }, 1);
  t('Stint forgets the holder', (a) => { a['stint blocks crossed'].holds = 0; }, 1);
  t('Stint leaves a ghost', (a) => { a['stint blocks ended'].client = 'released'; }, 1);
  t('Stint misses a change', (a) => { a['stint blocks changed'].client = 'running'; }, 1);
  t('the client loses the record', (a) => { a['stint blocks crossed'].client = 'none'; a['stint blocks crossed'].holds = 0; }, 1);
  process.exit(bad ? 1 : 0);
}

function main() {
  const onlyStint = process.argv[2] === '--stint';
  const logs = process.argv.slice(onlyStint ? 3 : 2).map((d) => fs.readFileSync(path.join(d, 'latest.log'), 'utf8'));
  if (logs.length < (onlyStint ? 1 : 2)) { console.error('usage: node check.js <fix on> <fix off> [<the Stint before>] | --self-test'); process.exit(2); }
  if (onlyStint) logs.splice(1, 0, null);
  const [on, off, old] = logs.map((t) => t && rows(t));
  const all = [...(off ? events(on, off) : []), ...KINDS.flatMap((k) => stint(on, k)), ...(old ? KINDS.flatMap((k) => stintBefore(old, k)) : [])];
  const armed = logs.map((t) => t === null ? 'not run' : (/Fix immersive_portals_crossing_events (armed|skipped)/.exec(t) || [])[1]);
  all.push({ ok: armed[0] === 'armed' && (armed[1] === 'skipped' || onlyStint) && (!old || armed[2] === 'armed'), name: 'the fix is on, off and on again in the runs (off: skipped)', row: String(armed) });
  const played = logs.filter((t) => t !== null);
  const failed = played.map((t) => (t.match(/STEP FAILED/g) || []).length), over = played.map((t) => t.includes('scene over'));
  all.push({ ok: !failed.some(Boolean) && over.every(Boolean), name: 'every scene was played to its end and no step failed', row: `${failed} / ${over}` });
  for (const x of all) console.log(x.ok ? 'PASS' : 'FAIL', x.name, '|', x.row);
  const wrong = all.filter((x) => !x.ok).length;
  console.log(wrong ? `NOT PASSED: ${wrong} of ${all.length}` : `ALL ${all.length} PASSED`);
  process.exit(wrong ? 1 : 0);
}

if (process.argv[2] === '--self-test') selfTest();
else main();
