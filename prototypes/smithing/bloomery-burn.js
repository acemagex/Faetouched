// How a bloomery's burn plays out for several smiths (knowledge/gameplay/professions/bloomery.md).
//
//   node prototypes/smithing/bloomery-burn.js                 the page's figures
//   node prototypes/smithing/bloomery-burn.js '{"wander":0}'  the same with some of them changed
//
// Degrees, and ticks of 1/20 second. Each smith burns 40 charges, seeded, so two runs print the same.
'use strict';

const RULES = {
  steady: 880,  // what the fire comes to alone
  wander: 80,   // how much more or less than that for each layer
  pull: 100,    // what one pull adds
  most: 300,    // the most the pulls add together
  fade: 300,    // the ticks in which two thirds of that is gone
  stroke: 12,   // the ticks one pull takes
  sink: 150,    // what the flame loses as a layer sinks
  from: 1000,   // yellow starts
  white: 1150,  // white starts
  layers: 4,
  forms: 400,   // the ticks of yellow a layer needs
  rest: 100,    // the ticks under yellow after which an untended charge rests
  warn: 20,     // the ticks of white from which the smith is warned
  limit: 60,    // the ticks of white after which a pull at white takes a layer
};
const R = { ...RULES, ...JSON.parse(process.argv[2] || '{}') };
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
  const o = { ticks: LONGEST, pulls: 0, lost: 0, right: 0, dull: 0, white: 0, purity: 0 };
  let layers = R.layers;
  let extra = 0, formed = 0, sunk = 0, idle = 0, burnt = 0, told = -1, last = -R.stroke;
  const share = () => o.right / (o.right + o.dull + o.white || 1);
  for (let t = 1; t < LONGEST; t++) {
    let flame = R.steady + draught[sunk] + extra;
    if (t - last >= R.stroke && pulls(t, flame, last, rnd)) {
      if (flame >= R.white && burnt >= R.limit) {
        if (told < 0) told = t;
        else if (t - told >= R.limit - R.warn) {
          layers--;
          o.lost++;
          formed = Math.max(0, formed - R.forms);
          burnt = 0;
          told = -1;
          if (!layers) return { ...o, ticks: t };
        }
      }
      extra = Math.min(R.most, extra + R.pull);
      last = t;
      idle = 0;
      o.pulls++;
    }
    extra *= Math.exp(-1 / R.fade);
    flame = R.steady + draught[sunk] + extra;
    if (flame >= R.white) {
      o.white++;
      burnt = Math.min(R.limit, burnt + 1);
    } else if (flame >= R.from) {
      o.right++;
      formed++;
      if (formed >= layers * R.forms) return { ...o, ticks: t, purity: share() };
      if (Math.floor(formed / R.forms) > sunk) {
        sunk++;
        extra -= R.sink;
      }
    } else if (idle < R.rest) {
      idle++;
      if (o.right) o.dull++;
    }
  }
  return { ...o, purity: share() };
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
  'a beat of 7 seconds': beat(7),
  'a beat of 8 seconds': beat(8),
  'key held down': () => () => true,
};

for (const [name, make] of Object.entries(SMITHS)) {
  const burns = Array.from({ length: 40 }, (_, i) => burn(make(), (i + 1) * 7919));
  const mean = of => burns.reduce((sum, b) => sum + of(b), 0) / burns.length;
  const purities = burns.map(b => Math.round(b.purity * 100));
  console.log(`${name.padEnd(32)} purity ${String(Math.round(mean(b => b.purity * 100))).padStart(3)}% (${Math.min(...purities)} to ${Math.max(...purities)}), `
    + `${mean(b => b.ticks / 20).toFixed(0)} s, ${mean(b => b.pulls).toFixed(0)} pulls, ${mean(b => b.lost).toFixed(1)} layers lost, `
    + `${mean(b => b.dull / 20).toFixed(1)} s dull, ${mean(b => b.white / 20).toFixed(1)} s white`);
}
