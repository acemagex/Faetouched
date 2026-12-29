#!/usr/bin/env node
'use strict';
// Whether what the hound's body file says of its clips is what they show, without the game: node tools/test-hound-moves.js
// Its group and its tests read each moment from data/faetouched/instinct/hound.body.json, and its tree repeats two: when a clip is
// redone, this says what to write there.
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const text = (f) => fs.readFileSync(path.join(__dirname, '..', 'minecraft', 'kubejs', f), 'utf8');
const TICKS = 20; // in a second
const START = text('startup_scripts/faetouched_hound.js');
const number = (re, what) => { const m = re.exec(START); assert.ok(m, `the startup script no longer says ${what}`); return m.slice(1).map(Number); };

const loose = (n) => Math.round(n * 1000) / 1000;
// The keys of a bone's turning about x, in ticks since the clip is told: the blend into it comes first.
const turns = (clip, bone, blend) => Object.entries(clip.bones[bone].rotation).map(([at, k]) => ({ at: loose(Number(at) * TICKS + blend), x: k.vector[0] }));

// What is wrong with a body file for these clips, and with what a tree repeats of it, in words.
function faults(body, clips, numbers) {
  const half = Math.max(...JSON.parse(text('assets/faetouched/geo/entity/hound.geo.json'))['minecraft:geometry'][0].bones.flatMap((b) => (b.cubes || []).map((c) => Math.max(-c.origin[0], c.origin[0] + c.size[0])))) / 16;
  const out = [], say = (ok, why) => { if (!ok) out.push(why); };
  const [blend] = number(/addAnimationController\('main', (\d+),/, 'how long it blends');
  const [wide, high] = number(/\.sized\(([\d.]+), ([\d.]+)\)/, 'how large it is');
  const [walks] = number(/HOUND_WALKS = ([\d.]+)/, 'when its legs move'), [runs] = number(/HOUND_RUNS = ([\d.]+)/, 'when it runs');
  for (const [n, c] of Object.entries(body.clips)) {
    const clip = clips[`animation.hound.${n}`];
    if (!clip) { say(false, `there is no clip ${n}`); continue; }
    const ticks = Math.ceil(loose(clip.animation_length * TICKS + blend));
    say(c.ticks === ticks, `${n} lasts ${ticks} ticks, not ${c.ticks}`);
    for (const [m, at] of Object.entries(c.marks)) say(at <= ticks, `${n}.${m} is past the clip's end`);
  }
  const bite = clips['animation.hound.bite'], marks = body.clips.bite.marks, jaw = turns(bite, 'jaw', blend), head = turns(bite, 'head', blend);
  const widest = jaw.reduce((a, k) => (k.x >= a.x ? k : a)), shut = jaw.find((k) => k.at > widest.at && k.x === 0), down = head.reduce((a, k) => (k.x < a.x ? k : a));
  say(shut && marks.snap === Math.ceil(shut.at), `its jaws shut at tick ${shut && Math.ceil(shut.at)}, not ${marks.snap}`);
  say(marks.snap_end >= marks.snap && marks.snap_end >= down.at && marks.snap_end <= down.at + 2, `its head snaps on until tick ${down.at}: its teeth hurt until then or up to 2 ticks more, not until ${marks.snap_end}`);
  say(numbers.bite_notice.value === marks.snap, `the tree's bite_notice is ${numbers.bite_notice.value}, and its teeth shut at tick ${marks.snap}`);
  say(numbers.spring.value === body.clips.bite.carries, `the tree's spring is ${numbers.spring.value}, and its bite carries ${body.clips.bite.carries} blocks a tick`);
  say(body.clips.bite.carries === body.paces.run, 'a bite keeps the pace it comes out of');
  // from standing: the same warning and the same teeth, on legs that stand
  const stands = body.clips.bite_standing, still = clips['animation.hound.bite_standing'];
  say(stands.ticks === body.clips.bite.ticks && JSON.stringify(stands.marks) === JSON.stringify(marks), 'the bite from standing has other moments than the bite: its group reckons with the one');
  say(!stands.carries, 'the bite from standing carries it on, past whoever stands before it');
  say(['jaw', 'head', 'body'].every((b) => JSON.stringify(still.bones[b]) === JSON.stringify(bite.bones[b])) && !Object.keys(still.bones).some((b) => b.startsWith('leg_')), 'the bite from standing does not show itself as the bite does, on legs that stand');
  say(body.boxes.standing[0] === wide && body.boxes.standing[1] === high, `it is ${wide} wide and ${high} high`);
  say(body.front[0] === 0 && body.front[1] === half, `seen from before it, its model is ${half} blocks to either side`);
  say(walks < body.paces.walk && body.paces.walk < runs && runs < body.paces.run, 'at one of its paces it shows the legs of another');
  return out;
}

const body = () => JSON.parse(text('data/faetouched/instinct/hound.body.json')), numbers = () => JSON.parse(text('data/faetouched/instinct/hound.tree.json')).numbers;
const clips = JSON.parse(text('assets/faetouched/animations/entity/hound.animation.json')).animations;
assert.deepStrictEqual(faults(body(), clips, numbers()), []);
console.log("  PASS: the hound's body file says the lengths, moments, paces, box and front that are drawn, and its tree the same");

// each of these must be seen, or the check above shows nothing
const spoils = {
  'a clip of another length': (b) => { b.clips.howl.ticks--; },
  'a clip that is not there': (b) => { b.clips.pounce = { ticks: 4, marks: {} }; },
  'jaws that shut later': (b, f) => { f.bite_notice.value = b.clips.bite_standing.marks.snap = ++b.clips.bite.marks.snap; },
  'jaws that shut sooner': (b, f) => { f.bite_notice.value = b.clips.bite_standing.marks.snap = --b.clips.bite.marks.snap; },
  'a snap that ends too soon': (b) => { b.clips.bite.marks.snap_end = b.clips.bite_standing.marks.snap_end = 12; },
  'a snap that ends too late': (b) => { b.clips.bite.marks.snap_end = b.clips.bite_standing.marks.snap_end = 16; },
  'a mark past the end': (b) => { b.clips.howl.marks.high = b.clips.howl.ticks + 1; },
  'a bite at another pace': (b, f) => { f.spring.value = b.clips.bite.carries = 0.2; },
  'a tree that reckons with other teeth': (b, f) => { f.bite_notice.value++; },
  'a tree that springs otherwise': (b, f) => { f.spring.value = 0.3; },
  'a standing bite that shuts sooner': (b) => { b.clips.bite_standing.marks.snap--; },
  'a standing bite that carries': (b) => { b.clips.bite_standing.carries = 0.32; },
  'another box': (b) => { b.boxes.standing[1] = 1; },
  'a wider model': (b) => { b.front[1] = 0.1; },
  'a run that shows a walk': (b, f) => { b.paces.run = f.spring.value = b.clips.bite.carries = 0.19; },
};
for (const [n, spoil] of Object.entries(spoils)) { const b = body(), f = numbers(); spoil(b, f); assert.strictEqual(faults(b, clips, f).length, 1, `${n}: ${JSON.stringify(faults(b, clips, f))}`); }
console.log(`  PASS: ${Object.keys(spoils).length} ways to be wrong are each seen, and only they`);
