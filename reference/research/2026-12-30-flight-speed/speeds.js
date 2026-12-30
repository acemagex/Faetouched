// How fast one flies: the game's own gliding (LivingEntity.travel, 1.21.1) replayed tick by tick, with the push of each mod, and with our limit.
//   node speeds.js                     today, and with the limit as it ships
//   node speeds.js level=16 pace=0.4   the same with other settings; the pace is the setting `speed` as a share of 25.2
//   node speeds.js --choices           what was weighed, one line each
// Speeds are blocks a second. Looking up is positive here (the game counts down as positive).
'use strict';

const TICKS = 20;
const rad = (deg) => (deg * Math.PI) / 180;

/** Ours, as it ships. The same rules and numbers stand in fixes/, in fix/flight/AirBrake.java and FlightNumber.java. */
const SHIPPED = { pace: 0.5, level: 20, dive: 30, climb: 8, begins: 0.75, loses: 0.05 };

/** How fast one may go in the direction one goes: along an ellipse, so that no slant is faster ahead than level flight. */
function limit(x, y, l) {
  const v = Math.hypot(x, y);
  return v === 0 ? Infinity : v / Math.hypot((x * TICKS) / l.level, (y * TICKS) / (y < 0 ? l.dive : l.climb));
}

/** One tick of the limit: near it one gains less and less, and what is over it goes little by little. `s.last` is the speed of the tick before. */
function brake(s, l) {
  const now = Math.hypot(s.x, s.y), most = limit(s.x, s.y, l), last = s.last === undefined ? now : s.last;
  let speed = now;
  if (now > last && now > most * l.begins) speed = last + (now - last) * Math.min(1, Math.max(0, (most - last) / (most * (1 - l.begins))));
  if (speed > most) speed = last >= most ? most + (speed - most) * (1 - l.loses) : most;
  s.last = speed;
  if (speed === now) return;
  s.x *= speed / now;
  s.y *= speed / now;
}

/** One tick of gliding, looking `deg` up. Gravity and lift come first, then the way is made, then the mods push. */
function glide(s, deg, push, l) {
  const pace = l ? l.pace : 1;
  const f = -rad(deg), lookX = Math.cos(f), lookY = -Math.sin(f), lift = Math.cos(f) ** 2, was = Math.abs(s.x);
  s.y += 0.08 * pace * (-1 + lift * 0.75);
  if (s.y < 0) {
    const turned = s.y * -0.1 * lift;
    s.x += turned;
    s.y += turned;
  }
  if (f < 0) {
    const risen = was * -Math.sin(f) * 0.04;
    s.x -= risen;
    s.y += risen * 3.2;
  }
  s.x += (was - s.x) * 0.1;
  s.x *= 0.99;
  s.y *= 0.98;
  if (l) brake(s, l);
  s.wayX = (s.wayX || 0) + s.x;
  s.wayY = (s.wayY || 0) + s.y;
  s.seenX = s.x;
  s.seenY = s.y;
  push(s, lookX * pace, lookY * pace, deg);
}

const pushes = {
  'nothing (elytra)': () => {},
  'Icarus, forward held': (s, x, y, deg) => {
    const p = 0.0125 * (90 - deg <= 15 ? 2.75 : 1);
    s.x += x * p + (x * 1.5 - s.x) * p;
    s.y += y * p + (y * 1.5 - s.y) * p;
  },
  'a rocket burning': (s, x, y) => {
    s.x += x * 0.1 + (x * 1.5 - s.x) * 0.5;
    s.y += y * 0.1 + (y * 1.5 - s.y) * 0.5;
  },
};
const WINGS = pushes['Icarus, forward held'];

/** The speed that settles with one look. */
function settles(deg, push, l) {
  const s = { x: 0.1, y: 0 };
  for (let i = 0; i < 4000; i++) glide(s, deg, push, l);
  return { deg, ahead: s.seenX * TICKS, up: s.seenY * TICKS };
}

function best(from, to, step, of, score) {
  let top = null;
  for (let d = from; d <= to; d += step) {
    const r = of(d), v = score(r);
    if (v !== null && (!top || v > top.v)) top = { ...r, v };
  }
  return top;
}

const held = (push, l) => best(-5, 60, 0.25, (d) => settles(d, push, l), (r) => (r.up >= -0.02 ? r.ahead : null));

/** Dives and pulls up in turns, as well as it can be done: the best average ahead without losing height. */
function swings(push, l) {
  let top = { ahead: 0, fast: 0 };
  for (let down = -60; down <= 0; down += 10) {
    for (let up = 5; up <= 60; up += 5) {
      for (const td of [10, 20, 40, 80, 160]) {
        for (const tu of [10, 20, 40, 80, 160]) {
          const s = { x: 0.1, y: 0 }, turns = Math.ceil(800 / (td + tu));
          for (let i = 0; i < turns * (td + tu); i++) glide(s, i % (td + tu) < td ? down : up, push, l);
          const x0 = s.wayX, y0 = s.wayY;
          let fast = 0;
          for (let i = 0; i < 4 * (td + tu); i++) {
            glide(s, i % (td + tu) < td ? down : up, push, l);
            fast = Math.max(fast, s.seenX * TICKS);
          }
          const t = (4 * (td + tu)) / TICKS, ahead = (s.wayX - x0) / t, rise = (s.wayY - y0) / t;
          if (rise >= -0.05 && ahead > top.ahead) top = { ahead, rise, down, up, td, tu, fast };
        }
      }
    }
  }
  return top;
}

const n = (v) => v.toFixed(1).padStart(7);

function table(l) {
  console.log((l ? `With ours: ${Object.entries(l).map(([k, v]) => `${k} ${v}`).join(', ')}` : 'Today') + '\n');
  console.log('push                    height held   straight ahead     20 deg down    fastest ahead     fastest down      fastest up   swinging');
  for (const [name, push] of Object.entries(pushes)) {
    const of = (d) => settles(d, push, l), level = held(push, l), flat = of(0), slant = of(-20);
    const ahead = best(-90, 60, 1, of, (r) => r.ahead), down = best(-90, 0, 1, of, (r) => -r.up), up = best(0, 90, 1, of, (r) => r.up);
    const sw = swings(push, l);
    console.log(name.padEnd(22) + (level ? n(level.ahead) + ` (${level.deg})`.padEnd(7) : '    no        ')
      + n(flat.ahead) + n(flat.up) + '  ' + n(slant.ahead) + n(slant.up) + '  ' + n(ahead.ahead) + ` (${ahead.deg})`.padEnd(8) + n(down.up) + ` (${down.deg})`.padEnd(8)
      + n(up.up) + ` (${up.deg})`.padEnd(7) + n(sw.ahead) + (sw.fast ? ` most ${sw.fast.toFixed(1)}` : ''));
  }
}

/** What isn't gliding: from the settings and the code of each. */
function others() {
  console.log('\nOthers');
  // the hang glider: the game's own step in the air (forward held), then its push, its air resistance and what it leaves of the fall
  for (const [name, push, resist, fall, key] of [['hang glider', 0.025, 0.985, 0.55, 1], ['hang glider, sneaking', 0.05, 0.985, 0.675, 0.3],
    ['reinforced', 0.04, 0.99, 0.55, 1], ['reinforced, sneaking', 0.08, 0.99, 0.675, 0.3]]) {
    let v = 0, y = 0, way = 0, sink = 0;
    for (let i = 0; i < 500; i++) {
      v += 0.02 * 0.98 * key;
      way = v;
      sink = y;
      v = (v * 0.91 + push) * resist;
      y = (y - 0.08) * 0.98 * fall;
    }
    console.log(`  ${name.padEnd(40)} ahead ${n(way * TICKS)}  sinks ${n(-sink * TICKS)}`);
  }
  console.log(`  ${'jetpack, up'.padEnd(40)} ${n(0.35 * TICKS)}; the diesel one ${n(0.55 * TICKS)}`);
  console.log(`  ${'jetpack thrusting, ahead, sprinting'.padEnd(40)} ${n(((0.026 * 0.98) / 0.09) * TICKS)}; hovering ${n((0.1 + 0.05 * 0.98) * TICKS)}, sprinting ${n((0.1 + 0.1 * 0.98) * TICKS)}`);
  console.log(`  ${'falling'.padEnd(40)} ${n(((0.08 * 0.98) / 0.02) * TICKS)}`);
  console.log(`  ${'creative flight, sprinting'.padEnd(40)} ${n(((0.1 * 0.98) / 0.09) * TICKS)}`);
}

/** Speeds every half second of one flight; each step is [ticks, look]. */
function told(name, s, steps, l) {
  const line = [`${(Math.hypot(s.x, s.y) * TICKS).toFixed(0)}`];
  let i = 0;
  for (const [ticks, deg] of steps) {
    for (let k = 0; k < ticks; k++) {
      glide(s, deg, WINGS, l);
      if (++i % 10 === 0) line.push(`${(Math.hypot(s.seenX, s.seenY) * TICKS).toFixed(0)}/${(s.seenX * TICKS).toFixed(0)}`);
    }
  }
  console.log(`  ${name.padEnd(34)} ${line.join('  ')}`);
}

function stories(l) {
  console.log('\nOne flight, every half second: speed / of it ahead');
  told('from a standstill, looking ahead', { x: 0, y: 0 }, [[120, 0]], l);
  const dive = { x: 0.5, y: 0 };
  for (let i = 0; i < 400; i++) glide(dive, -60, WINGS, l);
  told('out of a dive at 60 degrees', dive, [[80, 5]], l);
  told('wings opened in a fall at 78', { x: 0, y: -3.9 }, [[80, 5]], l);
}

const args = process.argv.slice(2);
if (args[0] === '--choices') {
  console.log(' pace level  dive climb | height held, straight ahead (sinks), ahead at most, down, up | elytra ahead (sinks) | swinging (most)');
  for (const c of [
    { pace: 1, level: 14, dive: 28, climb: 7 }, { pace: 1, level: 20, dive: 30, climb: 8 },
    { pace: 0.3 }, { pace: 0.35 }, { pace: 0.4 }, { pace: 0.45 }, { pace: 0.5 }, { pace: 0.6 },
    { pace: 0.5, level: 16 }, { pace: 0.5, level: 200, dive: 200, climb: 200 },
  ]) {
    const l = { ...SHIPPED, ...c }, of = (d) => settles(d, WINGS, l), flat = of(0), sail = settles(0, pushes['nothing (elytra)'], l), sw = swings(WINGS, l);
    console.log([l.pace, l.level, l.dive, l.climb].map((v) => String(v).padStart(5)).join(' ') + ` |${n(held(WINGS, l).ahead)}${n(flat.ahead)} (${(-flat.up).toFixed(1)})${n(best(-90, 60, 1, of, (r) => r.ahead).ahead)}`
      + `${n(best(-90, 0, 1, of, (r) => -r.up).up)}${n(best(0, 90, 1, of, (r) => r.up).up)} |${n(sail.ahead)} (${(-sail.up).toFixed(1)}) |${n(sw.ahead)} (${sw.fast.toFixed(1)})`);
  }
} else {
  const l = { ...SHIPPED };
  for (const a of args) {
    const [k, v] = a.split('=');
    if (!(k in l) || !(Number(v) > 0)) {
      console.error(`speeds.js: ${a} is not one of ${Object.keys(l).join(', ')} with a number`);
      process.exit(1);
    }
    l[k] = Number(v);
  }
  table(null);
  others();
  stories(null);
  console.log();
  table(l);
  stories(l);
}
