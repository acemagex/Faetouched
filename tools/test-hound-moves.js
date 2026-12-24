#!/usr/bin/env node
'use strict';
// Whether what the hound's body file says of its clips is what they show, without the game: node tools/test-hound-moves.js
// Its tree, its group and its tests read each moment from data/faetouched/instinct/hound.body.json: when a clip is redone, this says
// what to write there.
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

// What is wrong with a body file for these clips, in words.
function faults(body, clips) {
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
  say(marks.snap_end >= marks.snap && marks.snap_end >= down.at, `its head snaps on until tick ${down.at}, and ${marks.snap_end} is before that`);
  say(body.clips.bite.carries === body.paces.run, 'a bite keeps the pace it comes out of');
  say(body.boxes.standing[0] === wide && body.boxes.standing[1] === high, `it is ${wide} wide and ${high} high`);
  say(walks < body.paces.walk && body.paces.walk < runs && runs < body.paces.run, 'at one of its paces it shows the legs of another');
  return out;
}

const body = () => JSON.parse(text('data/faetouched/instinct/hound.body.json')), clips = JSON.parse(text('assets/faetouched/animations/entity/hound.animation.json')).animations;
assert.deepStrictEqual(faults(body(), clips), []);
console.log("  PASS: the hound's body file says the lengths, moments, paces and box that are drawn");

// each of these must be seen, or the check above shows nothing
const spoils = {
  'a clip of another length': (b) => { b.clips.howl.ticks--; },
  'a clip that is not there': (b) => { b.clips.pounce = { ticks: 4, marks: {} }; },
  'jaws that shut later': (b) => { b.clips.bite.marks.snap++; },
  'jaws that shut sooner': (b) => { b.clips.bite.marks.snap--; },
  'a snap that ends too soon': (b) => { b.clips.bite.marks.snap_end = 12; },
  'a mark past the end': (b) => { b.clips.bite.marks.snap_end = 21; },
  'a bite at another pace': (b) => { b.clips.bite.carries = 0.2; },
  'another box': (b) => { b.boxes.standing[1] = 1; },
  'a run that shows a walk': (b) => { b.paces.run = b.clips.bite.carries = 0.19; },
};
for (const [n, spoil] of Object.entries(spoils)) { const b = body(); spoil(b); assert.strictEqual(faults(b, clips).length, 1, `${n}: ${JSON.stringify(faults(b, clips))}`); }
console.log(`  PASS: ${Object.keys(spoils).length} ways to be wrong are each seen, and only they`);
