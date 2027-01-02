// Judges a run of run.js.
//   node check.js <game folder of the run>
//   node check.js --self-test      each kind of fault planted in good results must be found, alone
// PASS and FAIL are judged; LOOK lines only say what happened. The pictures in shots/ are for eyes.
'use strict';
const fs = require('fs');
const path = require('path');

const SIZE = 1 / 32, TALL = 1.8 * SIZE, EYES = 1.62 * SIZE, RIM = 1 / 9;
const FIRST = ['straight', 'along', 'foot', 'ceiling', 'ceiling, ahead'];
const BEHIND = ['behind, back to the wall', 'behind, along the wall', 'behind, looking up', 'behind, under the ceiling'];
const near = (a, b, by) => typeof a === 'number' && Math.abs(a - b) <= by;

/** A share of sight lines must end beyond 140 blocks, or the far ridge isn't in the picture and nothing is shown. */
function hills(say, of) {
  for (const shaders of [false, true]) {
    for (const fov of [70, 110]) {
      const h = of('hills', { shaders, fov })[0];
      say(h && h.far > 0.03 && h.mended <= h.apart + 0.02, `${shaders ? 'with shaders' : 'without shaders'}, a view of ${fov}: hills up to 170 blocks away look as they do when the picture begins at 0.05`, h);
    }
  }
}

function lift(say, look, of) {
  for (const up of [false, true]) {
    const row = (l) => l && { on: l.on, aside: l.aside, apart: l.apart, travelled: l.travelled }, text = up ? 'up' : 'down';
    const l = of('lift', { up, size: SIZE })[0], full = of('lift', { up, size: 1 })[0];
    say(full && full.on, `a full-size player rides the lift ${text} (the control)`, row(full));
    say(l && l.on && l.travelled > (up ? 9 : 14), `a tiny one rides it ${text} for ${up ? 15 : 23} seconds`, row(l));
    look(`at a quarter, ${text}`, row(of('lift', { up, size: 0.25 })[0]));
  }
}

/** Only the far hills. */
function judgeOutside(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const of = (part, want = {}) => all.filter((o) => o.part === part && Object.entries(want).every(([k, v]) => o[k] === v));
  hills(say, of);
  say(of('over').length === 1, 'the scene was played to its end', of('over')[0]);
  return out;
}

function judge(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const look = (name, row) => out.push({ kind: 'LOOK', name, row: JSON.stringify(row) || 'missing' });
  const of = (part, want = {}) => all.filter((o) => o.part === part && Object.entries(want).every(([k, v]) => o[k] === v));

  for (const shaders of [false, true]) {
    const text = shaders ? 'with shaders' : 'without shaders', row = (v) => [v.what, v.through];
    const control = of('view', { shaders, control: true }).filter((v) => FIRST.includes(v.what));
    say(control.length === FIRST.length && control.some((v) => v.through > 0.02), `${text}: at 0.05 one sees through a block (so there is something to mend)`, control.map(row));
    for (const fov of [70, 110]) {
      for (const [who, names] of [['with one\'s own eyes', FIRST], ['from behind', BEHIND]]) {
        const got = of('view', { shaders, control: false, fov }).filter((v) => names.includes(v.what));
        say(got.length === names.length && got.every((v) => v.through < 0.001), `${text}, a view of ${fov}, ${who}: through no block`, got.map(row));
      }
    }
  }
  const told = of('view', { shaders: true, control: false });
  say(told.length === 20 && told.every((v) => near(v.told, v.near, v.near * 0.01)), 'shaders are told where the picture begins', told.slice(0, 1).concat(told.slice(-1)).map((v) => [v.fov, v.near, v.told]));

  hills(say, of);
  const pixels = of('pixels', { size: SIZE })[0];
  say(pixels && near(pixels.tall, 0.9, 1e-3) && near(pixels.eyes, 0.81, 1e-3), 'beside a block they are 0.9 pixels tall, the eyes at 0.81', pixels);

  for (const sneaks of [false, true]) {
    const w = of('walk', { sneaks })[0];
    say(w && w.way > 0.05 && near(w.angle, 20, 0.5), `${sneaks ? 'sneaking' : 'walking'} at 20 degrees goes 20 degrees`, w);
  }

  const f = of('float')[0];
  say(f && f.low > -TALL && f.high < 0 && f.low + f.eyes > 0, 'held at the surface: feet in the water, eyes out of it', f);
  if (f) look('how much they bob up and down, in parts of their height', Number(((f.high - f.low) / TALL).toFixed(3)));
  const o = of('out')[0];
  say(o && o.ticks <= 600 && o.height > -0.01 && o.height < RIM, 'out of the pool, over its rim', o);

  const joined = of('both', { when: 'joined' })[0], grown = of('both', { when: 'grown' })[0];
  say(joined && near(joined.size, SIZE, 1e-4) && near(joined.sizeThere, SIZE, 1e-4) && joined.moved <= 0.01 && joined.apart <= 0.01, 'left and joined under a ledge: as small, at the same place', joined);
  say(grown && near(grown.size, 1, 1e-4) && near(grown.sizeThere, 1, 1e-4) && grown.free && grown.apart <= 0.01 && grown.moved < 3, 'grown there: big, in no block, close by, the same on both sides', grown);

  lift(say, look, of);

  for (const who of ['full-size', 'tiny']) {
    const c = of('cost', { who })[0];
    say(c && c.tick < 5000 && c.frame < 3000, `${who}: our lines cost under 5 microseconds a tick and 3 a frame`, c && { tick: c.tick, frame: c.frame });
  }
  say(of('over').length === 1, 'the scene was played to its end', of('over')[0]);
  return out;
}

function good() {
  const all = [];
  for (const shaders of [false, true]) {
    for (const what of [...FIRST, 'away']) all.push({ part: 'view', what, fov: 70, shaders, control: true, near: 0.0058, through: 0.4 });
    for (const fov of [70, 110]) for (const what of [...FIRST, 'away', ...BEHIND]) all.push({ part: 'view', what, fov, shaders, control: false, near: 0.0058, told: 0.0058, through: 0 });
  }
  for (const sneaks of [false, true]) all.push({ part: 'walk', sneaks, way: 0.3, angle: 20.01 });
  all.push({ part: 'float', low: -0.7 * TALL, high: -0.6 * TALL, eyes: EYES }, { part: 'out', ticks: 120, height: 0, z: -5.9 });
  for (const shaders of [false, true]) for (const fov of [70, 110]) all.push({ part: 'hills', shaders, fov, near: 0.0029, apart: 0.01, mended: 0.015, far: 0.1 });
  all.push({ part: 'pixels', size: 2 * SIZE, tall: 1.8, eyes: 1.62, wide: 0.6 }, { part: 'pixels', size: SIZE, tall: 0.9, eyes: 0.81, wide: 0.3 });
  all.push({ part: 'both', when: 'joined', size: SIZE, sizeThere: SIZE, apart: 0, moved: 0, free: true });
  all.push({ part: 'both', when: 'grown', size: 1, sizeThere: 1, apart: 0, moved: 1.2, free: true });
  for (const up of [false, true]) for (const size of [1, 0.25, SIZE]) all.push({ part: 'lift', up, size, on: true, aside: 0.01, apart: 0.01, travelled: size === SIZE ? 14.375 : 1.875 });
  for (const who of ['full-size', 'tiny']) all.push({ part: 'cost', who, tick: 400, frame: 100 });
  all.push({ part: 'over' });
  return all;
}

function selfTest() {
  let bad = 0;
  const t = (name, plant, want = 1, by = judge, from = good) => {
    const all = from();
    plant((part, w = {}) => all.find((o) => o.part === part && Object.entries(w).every(([k, v]) => o[k] === v)), all);
    const found = by(all).filter((x) => x.kind === 'FAIL').map((x) => x.name);
    if (found.length !== want) bad++;
    console.log(found.length === want ? 'ok ' : 'BAD', name, found.length ? '-> ' + found.join(' / ') : '');
  };
  t('good results', () => {}, 0);
  t('nothing to mend', (o, all) => { for (const v of all) if (v.control && !v.shaders) v.through = 0; });
  t('through the ceiling at a wide view', (o) => { o('view', { what: 'ceiling', fov: 110, shaders: false, control: false }).through = 0.01; });
  t('through the wall from behind', (o) => { o('view', { what: 'behind, looking up', fov: 70, shaders: true, control: false }).through = 0.01; });
  t('a picture is missing', (o, all) => { all.splice(all.findIndex((v) => v.what === 'foot' && !v.control), 1); });
  t('shaders are told 0.05', (o) => { o('view', { what: 'straight', fov: 110, shaders: true, control: false }).told = 0.05; });
  t('the way turns toward the axis', (o) => { o('walk', { sneaks: true }).angle = 0; });
  t('no step at all', (o) => { Object.assign(o('walk', { sneaks: true }), { way: 0, angle: 0 }); });
  t('leaps out of the water', (o) => { o('float').high = 0.1; });
  t('eyes under water', (o) => { o('float').low = -0.98 * TALL; });
  t('far hills flicker', (o) => { o('hills', { shaders: true, fov: 110 }).mended = 0.2; });
  t('the far ridge is hidden', (o) => { o('hills', { shaders: false, fov: 70 }).far = 0; });
  t('still twice as big', (o) => { o('pixels', { size: SIZE }).tall = 1.8; });
  t('stuck in the pool', (o) => { Object.assign(o('out'), { ticks: 601, height: -0.2 }); });
  t('moved by joining', (o) => { o('both', { when: 'joined' }).moved = 0.2; });
  t('big after joining', (o) => { o('both', { when: 'joined' }).size = 1; });
  t('grown into the ledge', (o) => { o('both', { when: 'grown' }).free = false; });
  t('server and client apart', (o) => { o('both', { when: 'grown' }).apart = 0.3; });
  t('fell off the lift', (o) => { o('lift', { up: true, size: SIZE }).on = false; });
  t('too dear', (o) => { o('cost', { who: 'full-size' }).tick = 9000; });
  t('ended early', (o, all) => { all.pop(); });
  const m = (name, what, size, change) => t('moves: ' + name, (o) => { Object.assign(o('move', { what, size }), change); }, change ? 1 : 0, judgeMoves, goodMoves);
  const way = (n, y, z) => Array.from({ length: n + 1 }, (_, i) => [0, y * i, z * i]);
  m('good results', 'elytra', 1, null);
  m('a tiny one falls as fast on the hang glider', 'hang glider', SIZE, { rows: way(100, -0.1, 0.075) });
  m('nobody flies at all', 'creative, ahead', 1, { rows: way(60, 0, 0) });
  m('a rocket at its full pull', 'elytra with a rocket', SIZE, { rows: way(25, 0, 1.6) });
  m('the held key spends the second jump', 'a jump', SIZE, { top: 0.18 });
  m('the leap of a full-size player', 'wall jump', SIZE, { rows: way(14, 0.14, -0.02) });
  m('a stripped log is climbed', 'up a stripped log', SIZE, { rows: way(30, 0.0294, 0) });
  m('a ladder at its full pace', 'up a ladder', SIZE, { rows: way(30, 0.1176, 0) });
  m('drops from a wall', 'letting go of a cobblestone', SIZE, { rows: way(8, -0.18, 0) });
  m('slides while sneaking', 'sneaking on a cobblestone', SIZE, { rows: way(10, -0.0375, 0) });
  m('the wings fold as they grow', 'grows: elytra', 1, { goesOn: false });
  m('dust of a full-size player', 'dust of a sprint', SIZE, { wide: 0.19 });
  m('dust over their head', 'dust of a landing', SIZE, { high: 0.3 });
  m('crumbs far from the mouth', 'crumbs', SIZE, { far: 0.9 });
  m('grown somewhere else', 'grows: hang glider', 1, { moved: 70 });
  m('a fence is a wall', 'under a fence', SIZE, { way: 0.7, there: 0.7 });
  m('the server puts them back', 'under a gate', SIZE, { there: 0.7 });
  m('a full-size one walks through too', 'under a fence', 1, { way: 3 });
  m('thin air holds them in a web', 'between the threads of a web', SIZE, { way: 0.04 });
  m('a web holds nobody', 'in the threads of a web', SIZE, { way: 0.31 });
  m('steps as far apart as a full-size one\'s', 'footsteps', SIZE, { count: 1 });
  m('steps as loud', 'footsteps', SIZE, { loud: 0.15 });
  m('they slide along on still legs', 'footsteps', SIZE, { legs: 0.11 });
  t('carry: nothing wrong', () => {}, 0, judgeCarry, goodCarry);
  t('carry: it falls twice', (o) => { o('carried')['lie there'] = '1 dwindle:tiny_blocks, 1 dwindle:tiny_blocks'; }, 1, judgeCarry, goodCarry);
  t('carry: it stays in the hand too', (o) => { o('carried')['left in the hand'] = 1; }, 1, judgeCarry, goodCarry);
  t('carry: it stands as the compass had it', (o) => { o('carried')['front there'] = 'south'; }, 1, judgeCarry, goodCarry);
  t('carry: the chest is empty', (o) => { o('carried')['in its chest'] = '[]'; }, 1, judgeCarry, goodCarry);
  t('carry: a bag of them stops the picture', (o) => { o('bag').houses[1] = 12; }, 1, judgeCarry, goodCarry);
  t('carry: it broke off', (o, all) => { all.splice(1, 0, { part: 'stopped', what: 'in the hand', why: 'x' }); }, 1, judgeCarry, goodCarry);
  t('hands: nothing wrong', () => {}, 0, judgeHands, goodHands);
  t('hands: a stone costs a whole one each', (o) => { o('built')['left of the stone'] = '14 and 0'; }, 1, judgeHands, goodHands);
  t('hands: a furnace is set down', (o) => { o('built')['a furnace'] = true; }, 1, judgeHands, goodHands);
  t('hands: the fence stands alone', (o) => { o('built')['the fence joins'] = false; }, 1, judgeHands, goodHands);
  t('hands: one comes off at a touch', (o) => { o('built')['ticks to the first'] = 1; }, 1, judgeHands, goodHands);
  t('hands: none comes off', (o) => { Object.assign(o('built'), { 'ticks to the first': 0, 'ticks to the second': 61 }); }, 1, judgeHands, goodHands);
  t('hands: the crumbs are large', (o) => { o('built')['the largest crumb'] = 0.055; }, 1, judgeHands, goodHands);
  t('hands: no crumbs', (o) => { o('built').crumbs = 0; }, 1, judgeHands, goodHands);
  t('hands: a heap stays beside the pouch', (o) => { o('pouch')['heaps beside it'] = 1; }, 1, judgeHands, goodHands);
  t('hands: the wheel turns the hotbar', (o) => { o('pouch')['the hotbar stays'] = false; }, 1, judgeHands, goodHands);
  t('hands: the wheel chooses nothing', (o) => { o('pouch')['chosen then'] = o('pouch')['chosen first']; }, 1, judgeHands, goodHands);
  t('hands: the name is not sent', (o) => { o('pouch')['its tiny ones'] = '0 Old Stone'; }, 1, judgeHands, goodHands);
  t('hands: the name is lost at the end', (o) => { o('pouch')['the stone with its name again'] = 0; }, 1, judgeHands, goodHands);
  t('hands: a click in creative takes two', (o) => { o('creative')['left standing'] = 2; }, 1, judgeHands, goodHands);
  t('hands: a large hand builds', (o) => { o('large').more = 1; }, 1, judgeHands, goodHands);
  t('lights: nothing wrong', () => {}, 0, judgeLights, goodLights);
  t('lights: one stood elsewhere', (o) => { o('pair').off = 0.6; }, 1, judgeLights, goodLights);
  t('lights: faces made over and over', (o) => { o('still').times = 3; }, 1, judgeLights, goodLights);
  t('lights: a tiny torch shines as far as any', (o) => { o('torch', { tiny: true }).levels = [13, 11, 9, 8, 6, 4, 2, 0, 0]; }, 1, judgeLights, goodLights);
  t('lights: half a pair', (o) => { o('pair').name = 'another'; }, 1, judgeLights, goodLights);
  t('carve: nothing wrong', () => {}, 0, judgeCarve, goodCarve);
  t('carve: stone for stone', (o) => { Object.assign(o('carved'), { 'cobblestone in the bag': 0, 'stone in the bag': 2 }); }, 1, judgeCarve, goodCarve);
  t('carve: glass goes without a word', (o) => { o('carved').glass = 'stays: false, words: '; }, 1, judgeCarve, goodCarve);
  t('carve: it stays a block of tiny ones', (o) => { o('carved')['real earth again'] = false; }, 1, judgeCarve, goodCarve);
  t('carve: a face for every pixel', (o) => { o('faces')['times, faces, microseconds'] = [8, 24000, 40000]; }, 1, judgeCarve, goodCarve);
  t('carve: the day comes through stone', (o) => { o('light')['carved from outside'] = 12; }, 1, judgeCarve, goodCarve);
  t('carve: a large hand gets stone', (o) => { o('taken').name = 'Carved Stone'; }, 1, judgeCarve, goodCarve);
  t('small: nothing wrong', () => {}, 0, judgeSmall, goodSmall);
  t('small: a door costs two', (o) => { o('small')['doors left'] = 65532; }, 1, judgeSmall, goodSmall);
  t('small: one leaf opens alone', (o) => { o('small')['both doors open'] = false; }, 1, judgeSmall, goodSmall);
  t('small: half a door stays', (o) => { o('small')['a door by its upper half'] = false; }, 1, judgeSmall, goodSmall);
  t('small: the chest is emptied into nothing', (o) => { o('small').diamonds = 0; }, 1, judgeSmall, goodSmall);
  t('small: the torch hangs on', (o) => { o('small')['the torch falls with it'] = false; }, 1, judgeSmall, goodSmall);
  t('small: no flames', (o) => { o('small').flames = 0; }, 1, judgeSmall, goodSmall);
  t('small: a flame as large as the block', (o) => { o('small')['the largest flame'] = 0.03; }, 1, judgeSmall, goodSmall);
  t('hands: it broke off', (o, all) => { all.splice(1, 0, { part: 'stopped', what: 'the pouch', why: 'x' }); }, 1, judgeHands, goodHands);
  t('held: nothing wrong', () => {}, 0, judgeHeld, goodHeld);
  t('held: a full-size spark in a tiny hand', (o) => { o('held', { what: 'LavaParticle', size: SIZE }).wide = 0.5; }, 1, judgeHeld, goodHeld);
  t('held: smoke of a spark at full size', (o) => { o('held', { what: 'SmokeParticle', size: SIZE }).wide = 0.29; }, 1, judgeHeld, goodHeld);
  t('held: smoke far from the eyes', (o) => { o('held', { what: 'LargeSmokeParticle', size: SIZE }).far = 0.8; }, 1, judgeHeld, goodHeld);
  t('held: no sparks at all', (o) => { o('held', { what: 'LavaParticle', size: SIZE }).count = 0; }, 1, judgeHeld, goodHeld);
  t('held: it broke off', (o, all) => { all.unshift({ part: 'stopped', what: 'a burning piece, tiny', why: 'the size is 1' }); }, 1, judgeHeld, goodHeld);
  const f = (name, what, size, change, want = 1) => t('flights: ' + name, (o) => { Object.assign(o('flight', { what, size }), change); }, want, judgeFlights, goodFlights);
  f('nothing wrong', 'cheats', 1, {}, 0);
  f('as fast as without the limit', 'limit alone: wings, ahead', 1, { rows: Array.from({ length: 121 }, (_, i) => [0, -0.13 * i, 2 * i]) });
  f('the slower pace is missing', 'wings, height held', 1, { rows: Array.from({ length: 121 }, (_, i) => [0, 0, 1.23 * i]) });
  f('a tiny one flies like a big one', 'wings, ahead', SIZE, { rows: Array.from({ length: 121 }, (_, i) => [0, -0.0675 * i, 0.9335 * i]) });
  f('the wings closed on the way', 'elytra, ahead', 1, { glides: false });
  f('an honest flight is set back', 'wings, straight down', 1, { put: 1 });
  f('a fall stops dead', 'wings, opened in a fall', 1, { rows: Array.from({ length: 101 }, (_, i) => [0, -0.6 * i, 0]) });
  f('the rocket pulls as ever', 'elytra with a rocket', 1, { rows: Array.from({ length: 26 }, (_, i) => [0, 0, 1.65 * i]) });
  f('a cheat gets through', 'cheats', 1, { way: 560, put: 0 });
  f('the control was held too', 'cheats in their own world', SIZE, { way: 62 });
  t('golem: nothing wrong', () => {}, 0, judgeGolem, goodGolem);
  t('golem: only one sheaf', (o) => { o('golem').sheaves = 1; }, 1, judgeGolem, goodGolem);
  t('golem: its sheaves differ', (o) => { o('golem').unlike = 1; }, 1, judgeGolem, goodGolem);
  t('golem: alike, but worse than it was taught', (o) => { o('golem').arrows = '8 nock:arrow{nock:made=>Made[crooked=2]}'; }, 1, judgeGolem, goodGolem);
  t('golem: one stance never seen', (o) => { o('stance', { want: 'WAITS' }).seen = 'WORKS'; }, 1, judgeGolem, goodGolem);
  t('golem: nothing over the chest', (o) => { o('stance', { want: 'SEEKS' }).shown = '0 minecraft:air'; }, 1, judgeGolem, goodGolem);
  t('golem: its taps are taken for a player\'s', (o) => { o('replayed', { who: 'a golem' }).replayed = false; }, 1, judgeGolem, goodGolem);
  t('golem: it was never woken', (o, all) => { all.splice(0, 1, { part: 'stopped', what: 'a golem is woken', why: 'x' }); }, 3, judgeGolem, goodGolem);
  t('numbers: nothing wrong', () => {}, 0, judgeNumbers, goodNumbers);
  t('numbers: a client that was never told', (o, all) => { for (const v of all) if (v.when) v.client = 1; }, 4, judgeNumbers, goodNumbers);
  t('numbers: whoever is in is not told', (o) => { o('numbers', { when: 'set to 10' }).client = 0.5; }, 1, judgeNumbers, goodNumbers);
  t('numbers: a client that is told late', (o) => { o('numbers', { when: 'joined again' }).client = 1; }, 1, judgeNumbers, goodNumbers);
  t('numbers: forgotten when the world closed', (o) => { Object.assign(o('numbers', { when: 'joined again' }), { client: 0.5, server: 0.5 }); }, 1, judgeNumbers, goodNumbers);
  t('spells: nothing wrong', () => {}, 0, judgeSpells, goodSpells);
  t('spells: a small hand as far off as a large one', (o) => { o('spell', { what: 'bolt', size: SIZE }).count = 0; }, 1, judgeSpells, goodSpells);
  t('spells: full-size sparks at a tiny hand', (o) => { o('spell', { what: 'bolt', size: SIZE }).wide = 0.15; }, 1, judgeSpells, goodSpells);
  t('spells: a full-size gem from a tiny hand', (o) => { o('spell', { what: 'bolt', size: SIZE }).drawn = 1; }, 1, judgeSpells, goodSpells);
  t('spells: a wind-up that shows nothing', (o) => { o('spell', { what: 'wind-up', size: SIZE }).sprites = [0, 0]; }, 1, judgeSpells, goodSpells);
  t('spells: a wind-up in the floor', (o) => { o('spell', { what: 'wind-up', size: SIZE }).above = -0.2; }, 1, judgeSpells, goodSpells);
  t('spells: it broke off', (o, all) => { all.unshift({ part: 'stopped', what: 'a bolt, tiny', why: 'the size is 1' }); }, 1, judgeSpells, goodSpells);
  t('moves: a section broke off', (o, all) => { all.unshift({ part: 'stopped', what: 'dust, tiny', why: 'the player did not arrive' }); }, 1, judgeMoves, goodMoves);
  const h = (name, change) => t('houses: ' + name, (o, all) => { if (change) change(all); }, change ? 1 : 0, judgeHouses, goodHouses);
  h('good results', null);
  h('they stay large', (all) => { all[0].size = 1; });
  h('nobody gets through the door', (all) => { all.find((o) => o.part === 'house').crossing = 201; });
  h('the lamp stays dark', (all) => { all.find((o) => o.part === 'house').lever = false; });
  h('the candle burns on', (all) => { all.find((o) => o.part === 'house')['candle again'] = false; });
  h('they fall off the ladder', (all) => { all.find((o) => o.part === 'house').loft = -4; });
  h('no chest opens', (all) => { all.find((o) => o.part === 'house').chest = false; });
  h("another mod's small door stays shut", (all) => { all.find((o) => o.part === 'shelf')['mcwdoors:oak_cottage_door'] = false; });
  h('no village with shaders', (all) => { all.splice(all.findIndex((o) => o.part === 'village' && o.houses && o.shaders), 1); });
  h('every door makes its neighbours anew', (all) => { all.find((o) => o.part === 'village' && o.houses)['doors made'] = 45; });
  h('faces are kept for good', (all) => { all.find((o) => o.part === 'village' && o.houses)['ticks until let go'] = 1201; });
  h('a section broke off', (all) => { all.unshift({ part: 'stopped', what: 'x', why: 'y' }); });
  console.log(bad ? `${bad} BAD` : 'self-test: all found');
  process.exit(bad ? 1 : 0);
}


/** The lift alone: a tiny player must do on it what a full-size one does. */
function judgeLift(all) {
  const out = [];
  for (const o of all.filter((x) => x.part === 'ride')) {
    const end = o.rows.at(-1), from = o.rows[0], aside = Math.hypot(end[1] - from[1], end[2] - from[2]);
    const row = JSON.stringify({ above: end[0], aside: Number(aside.toFixed(4)), pushed: o.rows.filter((r) => Math.hypot(r[3], r[5]) > 0.01).length });
    out.push({ kind: Math.abs(end[0]) < 0.01 && aside < 0.05 ? 'PASS' : 'FAIL', name: `${o.size === 1 ? 'full-size' : 'tiny'}: ${o.what}`, row });
  }
  out.push({ kind: out.length === 9 && all.at(-1).part === 'over' ? 'PASS' : 'FAIL', name: 'the scene was played to its end', row: String(out.length) });
  return out;
}

/** Step 2, with the real keys. What a big one can do shows that the scene really tried it. */
function judgeAmong(all) {
  const out = [], tiny = SIZE, of = (what, size) => all.find((o) => o.part === 'among' && o.what === what && o.size === size);
  const say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  for (const what of ['dig', 'dig, says the server', 'place', 'place, says the server', 'draw a bow', 'draw a bow, says the server']) {
    const big = of(what, 1), small = of(what, tiny);
    say(big && big.done && !big.sign && small && !small.done, `${what}: a big one does, a tiny one doesn't`, [big, small]);
    if (small && 'sign' in small) say(/too small to .*Home/.test(small.sign), `${what}: the sign names the reason and the key`, small.sign);
  }
  for (const what of ['aim past grass', 'open the chest behind it']) say(of(what, 1) && !of(what, 1).done && of(what, tiny) && of(what, tiny).done, `${what}: only a tiny one does`, [of(what, 1), of(what, tiny)]);
  for (const what of ['grow back by the key', 'in no block then', 'who dies tiny wakes big', 'a grave stands there, and holds what they had', 'sneaking in it gives everything back']) say(of(what, 1) && of(what, 1).done, what, of(what, 1));
  say(all.at(-1).part === 'over', 'the scene was played to its end', all.at(-1));
  return out;
}

/** Step 3, with the real keys. Full size is the control: a tiny flight must be the same one, a quarter as large. */
function judgeMoves(all) {
  const out = [], of = (what, size) => all.find((o) => o.part === 'move' && o.what === what && o.size === size);
  const say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const rows = (what, size) => (of(what, size) || { rows: [[0, 0, 0]] }).rows, end = (what, size) => rows(what, size).at(-1);
  const steps = (r) => r.slice(1).map((x, i) => Math.hypot(x[0] - r[i][0], x[1] - r[i][1], x[2] - r[i][2]));
  const short = (n) => Number(n.toFixed(4));
  for (const [what, axes] of [['creative, ahead', 'z'], ['creative, up', 'y'], ['elytra', 'yz'], ['feathered wings', 'yz'], ['hang glider', 'yz'], ['jetpack, up', 'y'], ['jetpack, hovering ahead', 'z'], ['jetpack, hovering up', 'y']]) {
    for (const axis of axes) {
      const i = axis === 'y' ? 1 : 2, big = end(what, 1)[i], small = end(what, SIZE)[i];
      say(Math.abs(big) > 1.5 && near(small / big, 0.25, 0.015), `${what}: a quarter of the way ${axis === 'y' ? 'up or down' : 'ahead'}`, { big: short(big), small: short(small), share: short(small / big) });
    }
  }
  const fast = [1, SIZE].map((s) => Math.max(0, ...steps(rows('elytra with a rocket', s))));
  say(fast[0] > 0.5 && near(fast[1] / fast[0], 0.25, 0.02), 'elytra with a rocket: a quarter as fast at the most', fast.map(short));
  const jump = [1, SIZE].map((s) => (of('a jump', s) || {}).top), two = [1, SIZE].map((s) => (of('two jumps', s) || {}).top);
  say(near(jump[0], 1.252, 0.02) && near(jump[1], 0.156, 0.008), 'a jump with the key held stays one jump', jump);
  say(two[0] > 1.4 * jump[0] && two[1] > 1.4 * jump[1], 'a second press in the air jumps again', two);
  const clings = [1, SIZE].map((s) => (of('clings to a wall', s) || {}).done);
  say(clings[0] && clings[1], 'both cling to a wall', clings);
  say([1, SIZE].every((s) => rows('on the wall', s).length > 5 && near(end('on the wall', s)[1], 0, 0.005)), 'and hold on there', [1, SIZE].map((s) => end('on the wall', s)));
  const leap = [1, SIZE].map((s) => Math.max(...rows('wall jump', s).map((r) => r[1]))), away = [1, SIZE].map((s) => -end('wall jump', s)[2]);
  say(leap[0] > 1 && leap[1] / leap[0] > 0.08 && leap[1] / leap[0] < 0.16 && away[0] > 0.5 && away[1] > 0.02, 'the leap from it is as much lower as their jump', { up: leap.map(short), away: away.map(short) });
  const rate = (what, size) => { const r = rows(what, size); return r.length < 2 ? NaN : r.at(-1)[1] / (r.length - 1); };
  const climbs = (what, size, want, by) => say(near(rate(what, size), want, by), `${what}, ${size === 1 ? 'full-size' : 'tiny'}: ${want} blocks a tick`, short(rate(what, size)));
  // Better Climbing makes everybody faster the longer they climb: so not the pace of the game alone, but a quarter of the full-size one
  const up = [1, SIZE].map((s) => rate('up a ladder', s));
  say(up[0] > 0.115 && near(up[1] / up[0], 0.25, 0.01), 'up a ladder: a quarter as fast', up.map(short));
  // a banner has no body: they are at the wall behind it a little later
  for (const [what, least] of [['cobblestone', 0.95], ['bark', 0.95], ['banner', 0.8]]) {
    const r = rows('up a ' + what, SIZE), as = 4 * r.at(-1)[1] / (rows('up a ladder', 1)[r.length - 1] || [0, NaN])[1];
    say(r.length > 10 && as > least && as < 1.05, `up a ${what}, tiny: a quarter as fast as up a ladder`, short(as));
  }
  climbs('up a stripped log', SIZE, 0, 0.001);
  for (const what of ['cobblestone', 'bark', 'banner', 'stripped log']) climbs('up a ' + what, 1, 0, 0.001);
  for (const what of ['ladder', 'cobblestone']) {
    climbs('sneaking on a ' + what, SIZE, 0, 0.001);
    climbs('letting go of a ' + what, SIZE, -0.0375, 0.01);
  }
  // a key is held, so they fly on at their new pace for some ticks: no more than that
  for (const what of ['creative', 'elytra', 'feathered wings', 'hang glider', 'jetpack']) {
    const o = of('grows: ' + what, 1);
    say(o && o.scale === 1 && o.there === 1 && o.goesOn && o.moved < 5 && o.hurt === 0, `who grows in the middle of it goes on where they are: ${what}`, o);
  }
  for (const what of ['dust of a sprint', 'dust of a landing', 'crumbs']) {
    const big = of(what, 1), small = of(what, SIZE), share = (k) => (big && small ? short(small[k] / big[k]) : NaN);
    const is = { count: [big && big.count, small && small.count], wide: share('wide'), high: share('high'), far: share('far') };
    // the widest and the highest of some dozens by chance
    say(big && small && big.count > 5 && small.count > 5 && near(is.wide, SIZE, 0.012) && is.high < 2.2 * SIZE && is.far < 2.2 * SIZE, `${what}: as much smaller as they are`, is);
  }
  for (const what of ['under a fence', 'under a gate']) {
    const big = of(what, 1), small = of(what, SIZE);
    say(big && small && big.way < 0.7 && small.way > 1.2 && near(small.there, small.way, 0.1), `${what}: a tiny player walks through, a full-size one doesn't`, { big, small });
  }
  const web = ['between the threads of a web', 'in the threads of a web'].map((w) => (of(w, SIZE) || {}).way);
  say(web[0] > 0.2 && web[1] < 0.5 * web[0], 'a web holds a tiny player in its threads and not between them', web);
  const feet = [1, SIZE].map((s) => of('footsteps', s) || {});
  say(feet[0].count >= 4 && near(feet[1].count / feet[0].count, 1.55, 0.35), 'their steps follow each other half as quickly again', feet);
  say(near(feet[1].loud / feet[0].loud, 0.4, 0.01) && near(feet[1].pitch / feet[0].pitch, 1.5, 0.01), 'and are softer and higher', feet);
  say(feet[0].legs > 0.7 && feet[1].legs > 0.9 * feet[0].legs, 'their legs swing as far', feet.map((f) => f.legs));
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

/** Results of the moves scene as they should be; `node check.js --self-test` breaks them one by one. */
function goodMoves() {
  const all = [], line = (n, y, z) => Array.from({ length: n + 1 }, (_, i) => [0, y * i, z * i]);
  const put = (what, big, small, more) => { all.push({ part: 'move', what, size: 1, ...big }, { part: 'move', what, size: SIZE, ...small }); };
  const fly = (what, n, y, z) => put(what, { rows: line(n, y, z) }, { rows: line(n, y / 4, z / 4) });
  fly('creative, ahead', 60, 0, 0.5); fly('creative, up', 40, 0.3, 0); fly('elytra', 100, -0.2, 0.4); fly('feathered wings', 100, -0.1, 0.9); fly('hang glider', 100, -0.1, 0.3);
  fly('jetpack, up', 40, 0.3, 0); fly('jetpack, hovering ahead', 60, 0, 0.5); fly('jetpack, hovering up', 40, 0.1, 0); fly('elytra with a rocket', 25, 0, 1.6);
  put('a jump', { top: 1.252 }, { top: 0.156 }); put('two jumps', { top: 2.5 }, { top: 0.27 }); put('clings to a wall', { done: true }, { done: true });
  put('on the wall', { rows: line(10, 0, 0) }, { rows: line(10, 0, 0) }); put('wall jump', { rows: line(14, 0.14, -0.2) }, { rows: line(14, 0.0156, -0.02) });
  put('up a ladder', { rows: line(30, 0.1176, 0) }, { rows: line(30, 0.0294, 0) });
  for (const what of ['cobblestone', 'bark', 'banner']) put('up a ' + what, { rows: line(30, 0, 0) }, { rows: line(30, 0.0294, 0) });
  put('up a stripped log', { rows: line(30, 0, 0) }, { rows: line(30, 0, 0) });
  for (const what of ['ladder', 'cobblestone']) { put('sneaking on a ' + what, { rows: line(10, 0, 0) }, { rows: line(10, 0, 0) }); put('letting go of a ' + what, { rows: line(8, -0.15, 0) }, { rows: line(8, -0.0375, 0) }); }
  for (const what of ['creative', 'elytra', 'feathered wings', 'hang glider', 'jetpack']) all.push({ part: 'move', what: 'grows: ' + what, size: 1, scale: 1, there: 1, goesOn: true, moved: 0.4, hurt: 0 });
  for (const what of ['dust of a sprint', 'dust of a landing', 'crumbs']) put(what, { count: 40, wide: 0.19, high: 0.8, far: 1.7 }, { count: 40, wide: 0.0058, high: 0.024, far: 0.055 });
  for (const what of ['under a fence', 'under a gate']) put(what, { way: 0.575, there: 0.575 }, { way: 1.6, there: 1.6 });
  put('between the threads of a web', { way: 0.4, there: 0.4 }, { way: 0.31, there: 0.31 }); put('in the threads of a web', { way: 0.4, there: 0.4 }, { way: 0.04, there: 0.04 });
  put('footsteps', { count: 6, loud: 0.15, pitch: 1, legs: 0.86 }, { count: 9, loud: 0.06, pitch: 1.5, legs: 1 });
  all.push({ part: 'over' });
  return all;
}

/** Step 4's house: what must work in it. What it costs, how high one jumps and what one walks over is for the page, so it is only shown. */
function judgeHouses(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const look = (name, row) => out.push({ kind: 'LOOK', name, row: JSON.stringify(row) || 'missing' });
  const down = all.find((o) => o.part === 'set down'), h = all.find((o) => o.part === 'house') || {}, shelf = all.find((o) => o.part === 'shelf') || {};
  say(down && near(down.size, SIZE, 1e-4) && down.apart < 0.02, 'one command sets the house down and makes the player tiny before it', down);
  say(h.door === true && h.crossing <= 200, 'both leaves of the small door open by the key, and they walk in', { door: h.door, on: h['door aimed at'], ticks: h.crossing });
  say(h.lever === true && h['lever again'] === true, 'the small lever turns the lamp on and off', { lever: h.lever, again: h['lever again'], on: h['lever aimed at'] });
  say(h.candle === true && h['candle again'] === true, 'the small candle on the table is lit and put out', { candle: h.candle, again: h['candle again'], on: h['candle aimed at'] });
  say(h.climb <= 300 && near(h.loft, 0, 0.1), 'up the small ladder and onto the loft', { ticks: h.climb, loft: h.loft });
  say(h.chest === true, 'the small chest opens', { chest: h.chest, on: h['chest aimed at'] });
  look('ticks to cross nine blocks, blocks a jump lifts', [h.crossing, h.jump]);
  look('how high one gets by walking against something', all.find((o) => o.part === 'steps'));
  for (const door of ['minecraft:oak_door', 'mcwdoors:oak_cottage_door']) say(shelf[door] === true, `a small ${door} opens`, { open: shelf[door], on: shelf[door + ' aimed at'] });
  const villages = all.filter((o) => o.part === 'village');
  const rooms = all.some((o) => o.part === 'rooms only');
  if (!rooms) say([false, true].every((houses) => [false, true].every((shaders) => villages.some((v) => v.houses === houses && v.shaders === shaders))), 'a hundred houses and bare grass were timed, with and without shaders', villages.length);
  // twenty doors swing, and only their own blocks may be made anew, not what shares the terrain with them
  if (!rooms) say(villages.filter((v) => v.houses).every((v) => v['doors made'] === 20 && v['ticks until let go'] <= 1200), 'faces are kept while something changes, and let go after', villages.map((v) => [v['doors made'], v['ticks until let go']]));
  for (const v of villages) look(`${v.houses ? 'a hundred houses' : 'bare grass'}${v.shaders ? ', shaders' : ''}`, v);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

/** Results of the houses scene as they should be. */
function goodHouses() {
  const all = [{ part: 'set down', apart: 0, size: SIZE }, { part: 'house', door: true, crossing: 30, jump: 2.5, lever: true, 'lever again': true, candle: true, 'candle again': true, climb: 60, loft: 0, chest: true },
    { part: 'steps', 'the chest': 0.44 }, { part: 'shelf', 'minecraft:oak_door': true, 'mcwdoors:oak_cottage_door': true }];
  for (const shaders of [false, true]) for (const houses of [false, true]) all.push({ part: 'village', houses, shaders, 'doors made': 20, 'ticks until let go': 640 });
  all.push({ part: 'over' });
  return all;
}

/** How wide each kind can be at the most on a full-size body, from the game's own classes. */
const WIDEST = { LavaParticle: 0.88, SmokeParticle: 0.3, LargeSmokeParticle: 0.75 };

/** What a burning piece gives off in the hand: as small as whoever holds it, and before their eyes. */
function judgeHeld(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  for (const [what, widest] of Object.entries(WIDEST)) {
    const [big, small] = [1, SIZE].map((size) => all.find((o) => o.part === 'held' && o.what === what && o.size === size) || {});
    say(big.count >= 5 && big.wide > 0.3 * widest && big.wide <= 1.001 * widest, `${what}: seen in a full-size hand (the control)`, big);
    say(small.count >= 5 && small.wide > 0 && small.wide <= 1.001 * widest * SIZE, `${what}: as small as a tiny holder`, small);
    if (what !== 'SmokeParticle') say(small.far < 0.1, `${what}: begins before a tiny holder's eyes`, small.far);
  }
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

/** Results of the held scene as they should be. */
function goodHeld() {
  const all = [];
  for (const [what, widest] of Object.entries(WIDEST)) for (const size of [1, SIZE]) all.push({ part: 'held', what, size, count: 40, wide: 0.9 * widest * size, far: 0.9 * size });
  all.push({ part: 'over' });
  return all;
}

/** What leaves the hand: as far from the eyes as the hand is, and as large as its caster. A small flame is 0.2 wide at the most. */
function judgeSpells(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  for (const size of [1, SIZE]) {
    const who = size === 1 ? 'full-size (the control)' : 'tiny', of = (what) => all.find((o) => o.part === 'spell' && o.what === what && o.size === size) || {};
    const bolt = of('bolt'), wound = of('wind-up');
    say(bolt.count >= 4 && bolt.wide > 0.3 * 0.2 * size && bolt.wide <= 1.001 * 0.2 * size, `the sparks of a cast begin at the hand and fit it, ${who}`, bolt);
    say(near(bolt.drawn, size, 1e-6), `the bolt is drawn as large as its caster, ${who}`, bolt.drawn);
    say(wound.count >= 1 && Math.max(0, ...(wound.sprites || [])) > 3 && near(wound.first / size, 0.768, 0.01) && wound.above > 0, `a wind-up is at the hand, above the floor, ${who}`, wound);
  }
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

/** Results of the scene of spells as they should be. */
function goodSpells() {
  const all = [];
  for (const size of [1, SIZE]) {
    all.push({ part: 'spell', what: 'bolt', size, count: 6, wide: 0.18 * size, first: 0.6 * size, drawn: size },
      { part: 'spell', what: 'wind-up', size, count: 2, sprites: [0, 4, 8], first: 0.768 * size, above: 1.2 * size });
  }
  all.push({ part: 'over' });
  return all;
}

/** Mean speeds over the last second, blocks a second: ahead and up. From reference/research/2026-12-30-flight-speed/speeds.js, begun from rest as here. */
const FLIGHTS = {
  'wings, height held': [12.57, 0], 'wings, ahead': [18.67, -1.35], 'wings, straight down': [0, -29.6], 'wings, 75 up': [2.69, 7.36], 'elytra, ahead': [12.69, -1.49],
};
/** The same without the slower pace: all that holds them is the limit of 20 ahead, 30 down and 8 up. */
const LIMITED = {
  'limit alone: wings, ahead': [19.94, -2.35], 'limit alone: wings, 24 down': [19.68, -5.37], 'limit alone: wings, straight down': [0, -30], 'limit alone: wings, 75 up': [3.97, 7.84],
};

/** How fast one flies: as was worked out beforehand, a quarter of it when tiny, and never set back by the server, which does set back who cheats. */
function judgeFlights(all) {
  const out = [], of = (what, size) => all.find((o) => o.part === 'flight' && o.what === what && o.size === size) || {};
  const say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const speeds = (o) => (o.rows || []).slice(1).map((x, i) => [(x[2] - o.rows[i][2]) * 20, (x[1] - o.rows[i][1]) * 20]);
  const mean = (l, k) => Number((l.reduce((a, x) => a + x[k], 0) / l.length).toFixed(2)), fast = (l) => Math.max(0, ...l.map((x) => Math.hypot(...x)));
  for (const [size, who, share] of [[1, 'full-size', 1], [SIZE, 'tiny', 0.25]]) {
    for (const [what, [ahead, up]] of Object.entries(size === 1 ? { ...FLIGHTS, ...LIMITED } : FLIGHTS)) {
      const o = of(what, size), end = speeds(o).slice(-20), is = [mean(end, 0) / share, mean(end, 1) / share];
      say(end.length === 20 && o.glides && near(is[0], ahead, 0.35) && near(is[1], up, 0.35), `${what}, ${who}: ${ahead} ahead and ${up} up${share === 1 ? '' : ', a quarter of it'}`, is);
      say(o.put === 0, `${what}, ${who}: the server lets them`, o.put);
    }
    const fall = of('wings, opened in a fall', size), v = speeds(fall).map((x) => Math.hypot(...x) / share);
    say(v.length === 100 && near(v[0], 47.3, 2) && near(v[29], 21.8, 2) && near(v[99], 13.7, 1), `wings opened in a fall of 78, ${who}: 47 in the fourth tick, 22 a second and a half later, then 13.7`, [v[0], v[10], v[29], v[99]].map((x) => x && Number(x.toFixed(1))));
    say(fall.put === 0, `wings opened in a fall, ${who}: the server lets them`, fall.put);
    const rocket = of('elytra with a rocket', size), top = fast(speeds(rocket)) / share;
    say(near(top, 16.7, 0.8), `elytra with a rocket, ${who}: 16.7 at the most`, Number(top.toFixed(2)));
    const caught = of('cheats', size), free = of('cheats in their own world', size), ticks = caught.ticks;
    say(free.way / share > 2.5 * ticks && free.put === 0, `who leaps three blocks a tick in their own world is let, ${who} (the control)`, free);
    say(caught.put > 0 && caught.way / share < 1.05 * (100 + 1.1 * ticks) && caught.way / share > 100, `and as a guest comes no farther than five seconds and a tenth over the limit, ${who}`, caught);
  }
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

/** Results of the scene of flights as they should be. */
function goodFlights() {
  const all = [], line = (n, ahead, up) => Array.from({ length: n + 1 }, (_, i) => [0, (up * i) / 20, (ahead * i) / 20]);
  for (const size of [1, SIZE]) {
    const s = size === 1 ? 1 : 0.25;
    for (const [what, [ahead, up]] of Object.entries(size === 1 ? { ...FLIGHTS, ...LIMITED } : FLIGHTS)) all.push({ part: 'flight', what, size, put: 0, glides: true, rows: line(120, ahead * s, up * s) });
    const fall = [[0, 0, 0]];
    for (let i = 0; i < 100; i++) fall.push([0, fall[i][1] - (s * (13.7 + 33.4 * 0.95 ** i)) / 20, 0]);
    all.push({ part: 'flight', what: 'wings, opened in a fall', size, put: 0, glides: true, rows: fall }, { part: 'flight', what: 'elytra with a rocket', size, put: 0, glides: true, rows: line(25, 16.7 * s, 0) },
      { part: 'flight', what: 'cheats', size, way: 250 * s, ticks: 160, put: 60 }, { part: 'flight', what: 'cheats in their own world', size, way: 560 * s, ticks: 160, put: 0 });
  }
  all.push({ part: 'over' });
  return all;
}

/** Both sides go by what the operator set: 12.6 of the game's own 25.2 as it ships, then 10, also after joining again. */
function judgeNumbers(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  for (const [when, speed] of NUMBERS) {
    const o = all.find((x) => x.part === 'numbers' && x.when === when) || {};
    say(near(o.client, speed / 25.2, 1e-4) && near(o.server, speed / 25.2, 1e-4), `${when}: the player's own game and the server both go by ${speed}`, o);
  }
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}
const NUMBERS = [['as they joined', 12.6], ['set to 10', 10], ['joined again', 10], ['set back', 12.6]];
const goodNumbers = () => [...NUMBERS.map(([when, speed]) => ({ part: 'numbers', when, client: speed / 25.2, server: speed / 25.2 })), { part: 'over' }];

const STANCES = ['WORKS', 'SEEKS', 'HOLDS', 'SLUMPS', 'ASKS', 'SHRUGS', 'PUZZLES', 'WAITS'];
const goodGolem = () => [{ part: 'golem', taught: 1, taps: 7, sheaves: 2, unlike: 0, arrows: '8 nock:arrow{nock:made=>Made[crooked=0]}' }, { part: 'replayed', who: 'by hand', replayed: false }, { part: 'replayed', who: 'a golem', replayed: true },
  ...STANCES.map((s) => ({ part: 'stance', want: s, seen: s, shown: { SEEKS: '1 minecraft:flint', HOLDS: '4 nock:arrow' }[s] || '0 minecraft:air' })), { part: 'over' }];

/** Stint's golem: what it makes is as good as the sheaf it was taught, and each like the last, so its arrows lie together. */
function judgeGolem(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const g = all.find((o) => o.part === 'golem') || {};
  say(g.sheaves >= 2 && g.unlike === 0, 'a golem makes sheaf after sheaf, all alike', g);
  // taught a sheaf that is fully true, it must make fully true ones; the scene taps until every part is
  say(g.taught === 1 && /crooked=0\b/.test(g.arrows), 'its arrows are as true as those it was taught', g);
  const stood = all.filter((o) => o.part === 'stance'), wrong = STANCES.filter((s) => !stood.some((o) => o.want === s && o.seen === s));
  say(!wrong.length, 'a client sees each stance, with what is missing and what it holds', wrong);
  const shown = (s) => (stood.find((o) => o.want === s) || {}).shown || '';
  say(/flint/.test(shown('SEEKS')) && /nock:arrow/.test(shown('HOLDS')), 'it shows the flint that is missing, and the arrows it has no room for', stood);
  const who = (w) => (all.find((o) => o.part === 'replayed' && o.who === w) || {}).replayed;
  say(who('by hand') === false && who('a golem') === true, 'a client knows a golem\'s work from a player\'s', all.filter((o) => o.part === 'replayed'));
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

const goodCarry = () => [{ part: 'carried', blocks: 900, front: 'south', 'ticks to break': 18, 'lie there': '1 dwindle:tiny_blocks', 'in the bag': 1, 'stand there': 1, 'blocks there': 900, 'front there': 'east', 'left in the hand': 0,
  'in its chest': '[{Items:[{Slot:0b,count:5,id:"minecraft:diamond"},{Slot:1b,count:64,id:"minecraft:oak_planks"}],cell:33000}]' }, { part: 'bag', planks: [6000, 0.8, 1.5], houses: [3000, 1.6, 3] }, { part: 'over' }];

/** The tiny house in a large hand. How it looks is for eyes. */
function judgeCarry(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const c = all.find((o) => o.part === 'carried') || {}, bag = all.find((o) => o.part === 'bag') || {};
  say(c['lie there'] === '1 dwindle:tiny_blocks' && c['in the bag'] === 1, 'broken by hand, one item lies there and is taken up', c);
  say(c['stand there'] === 1 && c['blocks there'] === c.blocks && c.blocks > 100 && c['left in the hand'] === 0, 'set down it stands there once, with as many blocks, and the hand is empty', c);
  // looked at from the south when taken, and from the east when set down
  say(c.front === 'south' && c['front there'] === 'east', 'its door looks at whoever sets it down', c);
  say(/count:5,id:"minecraft:diamond"/.test(c['in its chest']) && /count:64,id:"minecraft:oak_planks"/.test(c['in its chest']), 'in its chest lies what lay there', c['in its chest']);
  // a frame has 16.7 ms: a whole bag of houses may take a third of it
  say(bag.houses && bag.planks && bag.houses[1] - bag.planks[1] < 5.5, 'a bag full of houses is drawn in time (frames, the middle one and the slowest of a hundred in ms)', bag);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

const goodHands = () => [{ part: 'built', 'a stone': true, 'a fence beside it': true, stairs: true, earth: true, 'a stone against a stone': true, 'a flower on the real grass': true, 'the fence joins': true, 'left of the stone': '15 and 4094', 'a furnace': false,
  'ticks to the first': 7, 'ticks to the second': 12, crumbs: 40, 'the largest crumb': 0.0018, 'stones then': '16 and 0', 'the fence lets go': true }, { part: 'pouch', 'heaps beside it': 0, 'chosen first': 'minecraft:oak_fence', 'chosen then': 'minecraft:spruce_stairs', 'the hotbar stays': true, 'earth out of it': true,
  'a stone with a name': true, 'its tiny ones': '4095 Old Stone', 'plain ones beside them': 0, 'the stone with its name again': 1 },
{ part: 'creative', 'left standing': 3 }, { part: 'large', more: 0, 'looks at tiny blocks': true }, { part: 'over' }];

/** A tiny player builds with the real buttons. How heaps and the pouch look is for eyes. */
function judgeHands(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const [b, p, c, g] = ['built', 'pouch', 'creative', 'large'].map((part) => all.find((o) => o.part === part) || {});
  say(['a stone', 'a fence beside it', 'stairs', 'earth', 'a stone against a stone', 'a flower on the real grass'].every((k) => b[k] === true), 'each click sets one down, on the ground and against another', b);
  say(b['a furnace'] === false, 'a furnace is refused', b);
  say(b['the fence joins'] === true && b['the fence lets go'] === true, 'a fence joins the stone beside it and lets go of it', b);
  say(b['left of the stone'] === '15 and 4094' && b['stones then'] === '16 and 0', 'two of a stone\'s 4,096 are used, and taken up they are a whole one again', [b['left of the stone'], b['stones then']]);
  // a quarter of a second each, and the way to the server and back
  const first = b['ticks to the first'], then = b['ticks to the second'] - first;
  say(first >= 5 && first <= 12 && then >= 4 && then <= 9, 'held, the button takes one after the other, each after a quarter of a second', [first, b['ticks to the second']]);
  // half an edge, in blocks: a tiny block's own half is 0.03, and the game's crumbs are up to 0.06
  say(b.crumbs > 0 && b['the largest crumb'] < 0.005, 'the crumbs of a tiny blow are tiny', [b.crumbs, b['the largest crumb']]);
  say(p['heaps beside it'] === 0 && p['earth out of it'] === true, 'the pouch takes the heaps in and sets down what it holds', p);
  say(p['chosen first'] && p['chosen then'] && p['chosen first'] !== p['chosen then'] && p['the hotbar stays'] === true, 'the wheel chooses another kind, and the hotbar stays', p);
  say(p['a stone with a name'] === true && p['its tiny ones'] === '4095 Old Stone' && p['plain ones beside them'] === 0 && p['the stone with its name again'] === 1, 'a stone with a name is opened, its tiny ones have the name, and it is whole again with it', p);
  // stone, fence, stairs, earth and flower stood there
  say(c['left standing'] === 3, 'in creative a click takes one', c);
  say(g.more === 0 && g['looks at tiny blocks'] === true, 'a large hand sets none down', g);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

const goodCarve = () => [{ part: 'carved', 'ticks to the first': 7, 'ticks to the second': 12, 'left of the stone': 4094, 'cobblestone in the bag': 2, 'stone in the bag': 0, 'with an empty hand': 'stays, with words', glass: 'stays, with words', 'a chest': 'stays, with words', 'earth in the bag': 1, 'real earth again': true },
{ part: 'faces', 'times, faces, microseconds': [8, 9000, 40000] }, { part: 'light', whole: 0, 'carved from outside': 0, 'carved through': 14 }, { part: 'taken', 'ticks to break': 12, name: 'Carved Cobblestone' }, { part: 'over' }];

/** A tiny player carves real blocks with the real button. How they look is for eyes. */
function judgeCarve(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const [c, f, l, t] = ['carved', 'faces', 'light', 'taken'].map((part) => all.find((o) => o.part === part) || {});
  const first = c['ticks to the first'], then = c['ticks to the second'] - first;
  say(first >= 5 && first <= 12 && then >= 4 && then <= 9, 'held, the button takes one pixel after the other, each after a quarter of a second', [first, c['ticks to the second']]);
  say(c['left of the stone'] === 4094 && c['cobblestone in the bag'] === 2 && c['stone in the bag'] === 0, 'two pixels of cobblestone for two of stone', c);
  say(['with an empty hand', 'glass', 'a chest'].every((k) => c[k] === 'stays, with words'), 'what takes a better tool, what would crumble and what holds something stay whole, with words', c);
  say(c['earth in the bag'] === 1 && c['real earth again'] === true, 'the pixel set back, it is real earth again', c);
  const [times, faces, took] = f['times, faces, microseconds'] || [];
  // eight kinds, and a niche of 8 by 10 by 9 pixels has about 420 of them on its sides
  say(times >= 8 && faces / times < 2500 && took / times < 50000, 'a carved block is worked out within a picture or three (times, faces, microseconds)', f);
  say(l.whole === 0 && l['carved from outside'] === 0 && l['carved through'] > 7, 'the day comes in through a hole, not through a wall that is carved from outside', l);
  say(t['ticks to break'] < 40 && t.name === 'Carved Cobblestone', 'a large hand gets what its tool gives of the whole one', t);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

const goodLights = () => [...Array.from({ length: 80 }, (_, i) => ({ part: 'pair', name: 'view ' + (i >> 1), tiny: i % 2 === 1, size: i % 2 ? SIZE : 0.5, off: 0.001 })), { part: 'torch', tiny: false, levels: [13, 11, 9, 8, 6, 4, 2, 0, 0] }, { part: 'torch', tiny: true, levels: [10, 5, 0, 0, 0, 0, 0, 0, 0] }, { part: 'still', ticks: 100, times: 0, micros: 0 }, { part: 'faces', times: 9 }, { part: 'over' }];

/** Real blocks and tiny ones from the same place. How alike they are is for eyes, and for Pairs.java's numbers. */
function judgeLights(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const pairs = all.filter((o) => o.part === 'pair'), names = [...new Set(pairs.map((p) => p.name))];
  const alone = names.filter((n) => pairs.filter((p) => p.name === n).length !== 2);
  say(names.length === 40 && !alone.length, 'every view was seen twice, among real blocks and among tiny ones', [names.length, alone]);
  const off = pairs.filter((p) => !(p.off < 0.1) || !near(p.size, p.tiny ? SIZE : SIZE * 16, 1e-4));
  say(pairs.length && !off.length, 'each from the same place in the scene, by somebody half a block tall', off.slice(0, 5));
  const torch = (tiny) => (all.find((o) => o.part === 'torch' && o.tiny === tiny) || {}).levels || [], large = torch(false), small = torch(true);
  say(large[4] > 3 && small[0] > 8 && small.length === 9 && small.slice(3).every((l) => l <= 0), 'a torch in a tiny hand lights the ground close by alone, and in one sixteen times as large it shines as ever', [large, small]);
  const still = all.find((o) => o.part === 'still');
  say(still && still.ticks >= 90 && still.times === 0 && still.micros === 0, 'while nothing changes no face is made and no light looked for', still);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

const SET = ['a door', 'a second door', 'a torch on the wall', 'a torch on the ground', 'ladder 1', 'ladder 2', 'ladder 3', 'ladder 4', 'a lever', 'a lantern', 'a chest', 'a pot', 'a flower in it', 'a candle', 'a second candle', 'a soul torch'];
const goodSmall = () => [{ part: 'small', ...Object.fromEntries(SET.map((k) => [k, true])), 'the candles are lit': true, 'doors left': 32766, flames: 20, 'the largest flame': 0.004, 'both doors open': true, 'the chest opens': true, 'the chest': true, diamonds: 5,
  'both doors shut': true, 'a door by its upper half': true, 'the other leaf stays': true, 'doors then': 32767, torches: 32766, 'the wall behind the torch': true, 'the torch falls with it': true, 'torches then': 32767 }, { part: 'over' }];

/** A tiny player furnishes a wall with the real buttons. How it looks is for eyes. */
function judgeSmall(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const s = all.find((o) => o.part === 'small') || {};
  const not = SET.filter((k) => s[k] !== true);
  say(!not.length, 'each click sets a small piece down, where it was aimed at', not.length ? not : SET.length);
  say(s['doors left'] === 32766 && s['doors then'] === 32767, 'a real door makes 32,768 small ones, and one taken by half is one', [s['doors left'], s['doors then']]);
  say(s['both doors open'] === true && s['both doors shut'] === true && s['the candles are lit'] === true, 'a click opens and shuts both leaves, and lights candles', s);
  say(s['a door by its upper half'] === true && s['the other leaf stays'] === true, 'one leaf is taken whole, and the other stays', s);
  say(s['the chest opens'] === true && s['the chest'] === true && s.diamonds === 5, 'a chest is taken with what lies in it', s);
  say(s['the wall behind the torch'] === true && s['the torch falls with it'] === true && s['torches then'] === s.torches + 1, 'a torch falls with its wall, into the bag', s);
  // half an edge, in blocks: the game's own flame at a torch is up to 0.13
  say(s.flames > 0 && s['the largest flame'] > 0.001 && s['the largest flame'] < 0.01, 'flames burn, and are as small as what they burn on', [s.flames, s['the largest flame']]);
  const broke = all.filter((o) => o.part === 'stopped').map((o) => `${o.what}: ${o.why}`);
  say(all.at(-1).part === 'over' && !broke.length, 'the scene was played to its end', broke.length ? broke : all.at(-1));
  return out;
}

if (process.argv[2] === '--self-test') selfTest();

const lines = fs.readFileSync(path.join(process.argv[2], 'results.jsonl'), 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));
const golem = process.argv.includes('--golem') || lines.some((l) => l.part === 'golem');
const out = golem ? judgeGolem(lines) : lines.some((l) => l.part === 'pair') ? judgeLights(lines) : lines.some((l) => l.part === 'carried' || l.part === 'bag') ? judgeCarry(lines) : lines.some((l) => l.part === 'built' || l.part === 'pouch') ? judgeHands(lines) : lines.some((l) => l.part === 'carved') ? judgeCarve(lines) : lines.some((l) => l.part === 'small') ? judgeSmall(lines) : lines.some((l) => l.part === 'numbers') ? judgeNumbers(lines) : lines.some((l) => l.part === 'ride') ? judgeLift(lines) : lines.some((l) => l.part === 'flight') ? judgeFlights(lines) : lines.some((l) => l.part === 'among') ? judgeAmong(lines) : lines.some((l) => l.part === 'held') ? judgeHeld(lines) : lines.some((l) => l.part === 'spell') ? judgeSpells(lines) : lines.some((l) => l.part === 'move') ? judgeMoves(lines) : lines.some((l) => l.part === 'house' || l.part === 'set down') ? judgeHouses(lines) : lines.some((l) => l.part === 'hills') && !lines.some((l) => l.part === 'view') ? judgeOutside(lines) : judge(lines);
for (const x of out) console.log(`${x.kind}  ${x.name}  ${x.row.slice(0, 600)}`);
const failed = out.filter((x) => x.kind === 'FAIL').length;
console.log(failed ? `${failed} FAILED` : 'all passed');
process.exit(failed ? 1 : 0);
