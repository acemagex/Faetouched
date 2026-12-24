// How a bloomery's burn plays out for several smiths (knowledge/gameplay/professions/bloomery.md).
//
//   node prototypes/smithing/bloomery-burn.js                      the page's figures, on charcoal
//   node prototypes/smithing/bloomery-burn.js drift=60             on a fuel that is not steady
//   node prototypes/smithing/bloomery-burn.js layers=1 wander=0    the same with some of them changed
//
// Degrees, and ticks of 1/20 second. Each smith burns 400 charges, seeded, so two runs print the same.
'use strict';

const RULES = {
  steady: 880,  // what the fire comes to alone
  wander: 80,   // how much more or less than that for each layer
  drift: 10,    // how far the flame drifts up and down on the fuel, at most: charcoal 10, coal 35, any other 60
  drifts: 40,   // the ticks from one height of that drift to the next
  short: 20,    // the fire alone stays this much under yellow
  pull: 100,    // what one pull adds
  most: 400,    // the most the pulls add together
  fade: 300,    // the ticks in which two thirds of that is gone
  stroke: 12,   // the ticks one pull takes
  sink: 150,    // what the flame loses as a layer sinks or burns away
  from: 1000,   // yellow starts
  white: 1150,  // white starts
  layers: 4,
  forms: 400,   // the ticks of yellow a layer needs
  rest: 100,    // the ticks under yellow after which an untended charge rests
  warn: 20,     // from this much burning the smith is warned
  limit: 60,    // from this much burning a pull at white can take a layer
};
const R = { ...RULES };
for (const arg of process.argv.slice(2)) {
  const [key, value] = arg.split('=');
  if (!(key in RULES) || !Number.isFinite(Number(value || NaN))) {
    console.error(`"${arg}": write one of ${Object.keys(RULES).join(', ')} as key=number`);
    process.exit(1);
  }
  R[key] = Number(value);
}
// the fuel lets the flame drift no lower than this: from here up, a key held down drives it white before a layer has formed (Bloomery.low)
const BEAT = Math.max(1, Math.ceil(R.stroke / 4)) * 4;
const LEFT = Math.exp(-BEAT / R.fade);
const LOW = R.white - Math.min(R.most, R.pull * (1 - LEFT ** Math.floor((R.forms - 1) / BEAT)) / (1 - LEFT)) * LEFT + 1;
const BURNS = 400;
const LONGEST = 20 * 1200;

function random(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 4294967296;
  };
}

/** One burn. `pulls(tick, flame, lastPull, rnd)` says whether this smith's key goes down now. */
function burn(pulls, seed) {
  const rnd = random(seed);
  const draught = Array.from({ length: R.layers + 1 }, () => (rnd() * 2 - 1) * R.wander);
  const sways = random(seed + 1);
  const heights = [];
  const o = { ticks: LONGEST, pulls: 0, lost: 0, soonest: Infinity, right: 0, dull: 0, white: 0, danger: 0, purity: 0 };
  let ore = R.layers;
  // `gone`: the layers that have formed or burnt away; `burnt`: how far the iron is into its burning; `told`: when the smith was told
  let extra = 0, formed = 0, gone = 0, idle = 0, burnt = 0, told = -1, last = -R.stroke;
  // from one chance height to the next, and still while nothing counts
  const height = n => {
    while (heights.length <= n) heights.push(sways() * 2 - 1);
    return heights[n] * R.drift;
  };
  const drifted = () => {
    const counted = o.right + o.dull + o.white, n = Math.floor(counted / R.drifts), part = counted / R.drifts - n;
    return height(n) * (1 - part) + height(n + 1) * part;
  };
  const flame = () => {
    const draws = R.steady + draught[gone];
    return Math.min(Math.max(draws + drifted(), Math.min(draws, LOW)), R.from - R.short) + extra;
  };
  const layerGone = () => {
    ore--;
    gone++;
    formed = 0;
    extra -= R.sink;
  };
  for (let t = 1; t < LONGEST && ore; t++) {
    if (t - last >= R.stroke && pulls(t, flame(), last, rnd)) {
      if (flame() >= R.white && burnt >= R.limit) {
        if (told < 0) told = t;
        else if (t - told >= R.limit - R.warn) {
          o.lost++;
          o.soonest = Math.min(o.soonest, t - told);
          layerGone();
          burnt = 0;
          told = -1;
        }
      }
      extra = Math.min(R.most, extra + R.pull);
      last = t;
      idle = 0;
      o.pulls++;
    }
    if (!ore) o.ticks = t;
    extra *= Math.exp(-1 / R.fade);
    if (burnt >= R.warn) o.danger++;
    if (flame() >= R.white) {
      o.white++;
      burnt = Math.min(R.limit, burnt + 1);
      continue;
    }
    burnt = Math.max(0, burnt - 1);
    told = -1;
    if (flame() >= R.from) {
      o.right++;
      if (++formed >= R.forms) layerGone();
      if (!ore) o.ticks = t;
    } else if (idle < R.rest) {
      idle++;
      if (o.right) o.dull++;
    }
  }
  o.purity = o.right / (o.right + o.dull + o.white || 1);
  return o;
}

/** Sees the flame with an error, and pulls `late` ticks after it fell under `low`, until it is over `high`. */
function watcher(low, high, late, error) {
  let act = 0;
  return (t, flame, last, rnd) => {
    const seen = flame + (rnd() - 0.5) * 2 * error;
    if (seen < low && !act) act = t + late;
    if (!act || t < act) return false;
    if (seen < high) return true;
    act = 0;
    return false;
  };
}
const beat = seconds => () => (t, flame, last) => t - last >= seconds * 20;

const SMITHS = {
  'watches, pulls early': () => watcher(1040, 1090, 8, 15),
  'watches, pulls as orange shows': () => watcher(1000, 1090, 8, 5),
  'late and rough': () => watcher(985, 1120, 25, 50),
  'a beat of 5 seconds': beat(5),
  'a beat of 6 seconds': beat(6),
  'a beat of 6.5 seconds': beat(6.5),
  'a beat of 7 seconds': beat(7),
  'a beat of 8 seconds': beat(8),
  'key held down': () => () => true,
};

for (const [name, make] of Object.entries(SMITHS)) {
  const burns = Array.from({ length: BURNS }, (_, i) => burn(make(), (i + 1) * 7919));
  const mean = of => burns.reduce((sum, b) => sum + of(b), 0) / burns.length;
  const purities = burns.map(b => Math.round(b.purity * 100));
  const soonest = Math.min(...burns.map(b => b.soonest));
  console.log(`${name.padEnd(32)} purity ${String(Math.round(mean(b => b.purity * 100))).padStart(3)}% (${Math.min(...purities)} to ${Math.max(...purities)}), `
    + `${mean(b => b.ticks / 20).toFixed(0)} s, ${mean(b => b.pulls).toFixed(0)} pulls, ${mean(b => b.lost).toFixed(2)} layers lost`
    + `${soonest < Infinity ? ` (${(soonest / 20).toFixed(1)} s after the word at the soonest)` : ''}, `
    + `${mean(b => b.dull / 20).toFixed(1)} s dull, ${mean(b => b.white / 20).toFixed(1)} s white, in danger for ${Math.round(mean(b => b.danger / b.ticks) * 100)}% of it`);
}
