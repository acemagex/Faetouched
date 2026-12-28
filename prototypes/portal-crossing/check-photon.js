// Judges the two clients of "run.js --scenes photon": Photon's effects beside portals, with our fix and without it.
//   node check-photon.js <run folder: fix on> <run folder: fix off>
//   node check-photon.js --self-test      each kind of fault planted in good results must be found, alone
// "middle" is how much greener the middle of the picture is with the effect than without it, 0 to 255; "light" is the whole
// picture's brightness in the same way.
'use strict';
const fs = require('fs');
const path = require('path');

const SEEN = 3, NOTHING = 0.5;
const O = 'overworld', N = 'the_nether';

function rows(text) {
  const out = {};
  for (const m of text.matchAll(/PORTALCROSS (\{.*\})/g)) {
    const o = JSON.parse(m[1]);
    out[o.part.replace(/^photon /, '')] = o;
  }
  return out;
}

/** The kinds of error in one log that the other has not: without times, threads, numbers and addresses. */
function newErrors(log, other) {
  const kinds = (t) => new Set(t.split(/\r?\n/).filter((l) => /\/(ERROR|FATAL)\]|OpenGL Error/.test(l) && !l.includes('PORTALCROSS'))
    .map((l) => l.replace(/^\[[^\]]*\] \[[^\]]*\] /, '').replace(/0x[0-9a-f]+|@[0-9a-f]+|\d+/gi, '#').slice(0, 240)));
  const known = kinds(other);
  return [...kinds(log)].filter((k) => !known.has(k));
}

function judge(on, off) {
  const out = [];
  const say = (ok, name, row) => out.push({ ok: !!ok, name, row: row ? JSON.stringify(row) : 'missing' });
  const seen = (r, dim) => r && r.client === dim && r.alive && r.middle > SEEN;
  const dark = (r) => r && r.client === O && Math.abs(r.middle) < NOTHING;

  say(dark(off.own), 'the fault, fix off: an effect before the player is not seen', off.own);
  say(dark(off.through), 'the fault, fix off: nor one seen through a portal', off.through);
  say(seen(on.own, O), 'fix on: the same effect is seen', on.own);
  say(seen(on.through, O), 'fix on: one in the nether is seen through the portal', on.through);
  say(dark(on.wall), 'fix on: a wall hides it', on.wall);
  say(on.light && on.light.light > SEEN, 'fix on: a light of Photon\'s lights the hall, the picture is not lost', on.light);
  // laid over the picture twice, the spot in the portal would be about twice as bright
  const ratio = on.both && on.through ? on.both.middle / on.through.middle : NaN;
  say(seen(on.both, O) && on.both.sideNow > SEEN && ratio > 0.75 && ratio < 1.3, `fix on: with one on each side both are seen, the far one no brighter (${ratio.toFixed(2)})`, on.both);
  say(dark(on.behind), 'fix on: one behind the portal does not shine through it', on.behind);
  say(seen(on.crossed, N), 'fix on: after a walk through the portal the same effect goes on and is seen', on.crossed);
  const e = on.ended;
  say(e && e.client === O && e.held > 0 && e.left === 0 && e.own > 0, 'fix on: a world that ends takes its effects along, and only its own', e);
  const s = (o, k) => o[k + '-shaders'];
  say(dark(s(off, 'own')), 'the fault under shaders, fix off: an effect before the player is not seen', s(off, 'own'));
  say(seen(s(on, 'own'), O), 'shaders, fix on: the same effect is seen', s(on, 'own'));
  say(dark(s(on, 'wall')), 'shaders, fix on: a wall hides it', s(on, 'wall'));
  const beside = s(on, 'beside');
  say(beside && beside.client === O && beside.alive && beside.side > SEEN, 'shaders, fix on: one beside a portal is seen', beside);
  say(seen(s(on, 'through'), O), 'shaders, fix on: one in the nether is seen through the portal', s(on, 'through'));
  say(dark(s(on, 'behind')), 'shaders, fix on: one behind the portal does not shine through it', s(on, 'behind'));
  const errors = Object.values(on).reduce((n, r) => n + (r.glErrors || 0), 0);
  say(Object.keys(on).length && errors === 0, `fix on: OpenGL refused nothing (${errors} errors)`, on.own);
  return out;
}

function selfTest() {
  const r = (o) => ({ client: O, glErrors: 0, alive: true, middle: 0, side: 0, light: 0, sideNow: 0, ...o });
  const good = () => [{
    own: r({ middle: 20 }), wall: r({}), light: r({ light: 30 }), through: r({ middle: 20 }), both: r({ middle: 21, sideNow: 12 }), behind: r({}), crossed: r({ client: N, middle: 40 }),
    ended: { client: O, glErrors: 0, held: 2, left: 0, own: 2 },
    'own-shaders': r({ middle: 20 }), 'wall-shaders': r({}), 'beside-shaders': r({ side: 20 }), 'through-shaders': r({ middle: 20 }), 'behind-shaders': r({}),
  }, { own: r({ alive: false }), through: r({ alive: false }), 'own-shaders': r({ alive: false }) }];
  let bad = 0;
  const t = (name, plant, want) => {
    const [on, off] = good();
    plant(on, off);
    const found = judge(on, off).filter((x) => !x.ok).map((x) => x.name);
    if (found.length !== want) bad++;
    console.log(found.length === want ? 'ok ' : 'BAD', name, found.length ? '-> ' + found.join(' / ') : '');
  };
  t('good results', () => {}, 0);
  t('seen without the fix too', (a, b) => { b.own.middle = 20; }, 1);
  t('not seen with it', (a) => { a.own.middle = 0; }, 1);
  t('seen through the wall', (a) => { a.wall.middle = 20; }, 1);
  t('the light makes the picture black', (a) => { a.light.light = -9; }, 1);
  t('laid over the picture twice', (a) => { a.both.middle = 40; }, 1);
  t('shines through the portal', (a) => { a.behind.middle = 15; }, 1);
  t('lost at the crossing', (a) => { a.crossed.alive = false; }, 1);
  t('the player did not cross', (a) => { a.crossed.client = O; }, 1);
  t('kept after its world ended', (a) => { a.ended.left = 2; }, 1);
  t('the player\'s own were taken too', (a) => { a.ended.own = 0; }, 1);
  t('nothing was there to take', (a) => { a.ended.held = 0; }, 1);
  t('a refused copy', (a) => { a.wall.glErrors = 12; }, 1);
  t('shaders: seen without the fix too', (a, b) => { b['own-shaders'].middle = 20; }, 1);
  t('shaders: not seen with it', (a) => { a['own-shaders'].middle = 0; }, 1);
  t('shaders: seen through the wall', (a) => { a['wall-shaders'].middle = 20; }, 1);
  t('shaders: lost beside a portal', (a) => { a['beside-shaders'].side = 0; }, 1);
  t('shaders: not seen through the portal', (a) => { a['through-shaders'].middle = 0; }, 1);
  t('shaders: shines through the portal', (a) => { a['behind-shaders'].middle = 15; }, 1);
  t('shaders: an effect in front of a portal is not judged', (a) => { a['front-shaders'] = r({}); }, 0);
  t('a part is missing', (a) => { delete a.behind; }, 1);
  const line = (time, text) => `[${time}] [Render thread/ERROR] [some.Class/]: ${text}`;
  const both = line('28Dec2026 16:00:01.000', 'texture 41 is gone');
  const same = newErrors(both, line('28Dec2026 16:09:09.999', 'texture 7 is gone')), more = newErrors(`${both}\n${line('x', 'a shader failed')}`, both);
  if (same.length !== 0 || more.length !== 1) bad++;
  console.log(same.length === 0 && more.length === 1 ? 'ok ' : 'BAD', 'only a new kind of error in the log is named');
  process.exit(bad ? 1 : 0);
}

function main() {
  if (process.argv.length < 4) { console.error('usage: node check-photon.js <fix on> <fix off> | --self-test'); process.exit(2); }
  const logs = process.argv.slice(2, 4).map((d) => fs.readFileSync(path.join(d, 'latest.log'), 'utf8'));
  const [on, off] = logs.map(rows), all = judge(on, off);
  const armed = logs.map((t) => (/Fix immersive_portals_photon (armed|skipped)/.exec(t) || [])[1]);
  all.push({ ok: armed[0] === 'armed' && armed[1] === 'skipped', name: 'the fix is on, then off (skipped)', row: String(armed) });
  const failed = logs.map((t) => (t.match(/STEP FAILED/g) || []).length), over = logs.map((t) => t.includes('scene over'));
  all.push({ ok: !failed.some(Boolean) && over.every(Boolean), name: 'every scene was played to its end and no step failed', row: `${failed} / ${over}` });
  for (const x of all) console.log(x.ok ? 'PASS' : 'FAIL', x.name, '|', x.row);
  // not judged: under shaders the portal is laid over an effect in front of it, and Photon's lights are another matter
  for (const [fix, part] of [['fix on', on], ['fix off', off]]) {
    for (const [k, r] of Object.entries(part).filter(([n]) => /^(front|light)-shaders$/.test(n))) console.log('LOOK', fix, k, Math.abs(r.middle) < NOTHING ? 'nothing seen' : r.middle > SEEN ? 'seen' : 'unclear', '|', JSON.stringify(r));
  }
  const fresh = newErrors(logs[0], logs[1]);
  console.log(fresh.length ? 'LOOK kinds of error only in the log with the fix:\n  ' + fresh.join('\n  ') : 'no kind of error only in the log with the fix');
  // nor whether this graphics driver refuses Photon's own copies
  console.log('OpenGL errors with the fix off:', Object.entries(off).map(([k, r]) => `${k} ${r.glErrors}`).join(', '));
  const wrong = all.filter((x) => !x.ok).length;
  console.log(wrong ? `NOT PASSED: ${wrong} of ${all.length}` : `ALL ${all.length} PASSED`);
  process.exit(wrong ? 1 : 0);
}

if (process.argv[2] === '--self-test') selfTest();
else main();
