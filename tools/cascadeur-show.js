#!/usr/bin/env node
'use strict';
// Shows a creature's finished clips in Cascadeur, as the game will play them, to look at and render (B-224): what a clip looked
// like in the scene it was made in says nothing of what the exporter made of it.
//
//   node tools/cascadeur-show.js <mob> <clip> [<clip> ...] --speed <blocks a tick> [--loop <clip>]
//     makes a new tab with the bare model, the clips one after another, going ahead at that speed; --loop plays that loop for
//     a stride before and after each, joined where the numbers of the copies say. Prints where each clip lies, and
//     writes the creature's way to show.path.json in the system's folder for temporary files, for tools/cascadeur-sheet.js (--out <file> for another place).
// Writes nothing to the pack, and saves no scene.

const fs = require('fs');
const os = require('os');
const path = require('path');
const { call, scriptCode } = require('./cascadeur.js');
const mobx = require('./mob-export.js');
const { poser } = require('./mob-paces.js');
const { stand } = require('./mob-overlay.js');
const { loadGltf } = require('./gltf-to-geckolib.js');

const ROOT = path.resolve(__dirname, '..'), CM = 6.25, FPS = 30;

// Cascadeur faces +z where the model faces -z: everything is turned half round the upright axis, in centimetres.
const turned = (m) => m.map((r, i) => r.map((v, j) => ((i === 1) === (j === 1) ? v : -v)));
const spot = (p, ahead) => [-p[0] * CM, p[1] * CM, -p[2] * CM + ahead];

const across = (m, v) => [0, 1, 2].map((i) => m[0][i] * v[0] + m[1][i] * v[1] + m[2][i] * v[2]); // by the turn's inverse
function quaternion(m) { // w, x, y, z, as Cascadeur takes it
  const w = Math.sqrt(Math.max(0, 1 + m[0][0] + m[1][1] + m[2][2])) / 2, pick = (a, b, c) => Math.sign(c || 1) * Math.sqrt(Math.max(0, 1 + a - b)) / 2;
  return [w, pick(m[0][0], m[1][1] + m[2][2], m[2][1] - m[1][2]), pick(m[1][1], m[0][0] + m[2][2], m[0][2] - m[2][0]), pick(m[2][2], m[0][0] + m[1][1], m[1][0] - m[0][1])];
}

// The frames of all the clips: { frames: [{ bone: [place, turn] }], each seen from its parent in the Cascadeur model, marks: { clip: [first, last] }, path }
function film(mob, names, speed, loop) {
  const spec = JSON.parse(fs.readFileSync(path.join(ROOT, 'art/blockbench/mobs', `${mob}.mob.json`), 'utf8')), ns = spec.id.split(':')[0];
  const bones = mobx.readBones(JSON.parse(fs.readFileSync(path.join(ROOT, 'art/blockbench/mobs', spec.model), 'utf8')));
  const clips = JSON.parse(fs.readFileSync(path.join(ROOT, `minecraft/kubejs/assets/${ns}/animations/entity/${mob}.animation.json`), 'utf8')).animations;
  const model = path.join(ROOT, 'art/blockbench/mobs', spec.model.replace('.bbmodel', '.cascadeur.glb')), nodes = loadGltf(model).json.nodes, parent = {};
  for (const n of nodes) for (const c of n.children || []) parent[nodes[c].name] = n.name; // the legs hang on the hips there
  const { read } = poser(bones, bones.map((b) => b.name), mobx.channelAt), frames = [], marks = {}, way = [];
  const put = (clip, t) => {
    const ahead = speed * 100 * (20 / FPS) * frames.length, s = stand(bones, read(clip, t));
    const here = Object.fromEntries(Object.entries(s).map(([b, q]) => [b, { at: spot(q.at, ahead), turn: turned(q.turn) }]));
    frames.push(Object.fromEntries(Object.entries(here).map(([b, q]) => {
      const up = here[parent[b]];
      if (!up) return [b, [q.at, quaternion(q.turn)]];
      const columns = [0, 1, 2].map((j) => across(up.turn, q.turn.map((r) => r[j])));
      return [b, [across(up.turn, q.at.map((v, i) => v - up.at[i])), quaternion([0, 1, 2].map((i) => columns.map((c) => c[i])))]];
    })));
    way.push([0, 0, ahead]);
  };
  const eighth = (n) => Number((/\.(\d+)$/.exec(n) || [0, 0])[1]);
  for (const n of [...names, ...(loop ? [loop] : [])]) if (!clips[n]) throw new Error(`no clip ${n}`);
  for (const n of names) {
    const clip = clips[n], run = loop && clips[loop], length = run && Math.round(run.animation_length * FPS), last = Math.round(clip.animation_length * FPS);
    const from = run ? (eighth(n) * length) / 8 : 0;
    if (run) for (let f = 0; f < length; f++) put(run, ((from + f) % length) / FPS);
    marks[n] = [frames.length, frames.length + last];
    for (let f = 0; f <= last; f++) put(clip, f / FPS);
    if (run) for (let f = 1; f <= length; f++) put(run, ((from + last + f) % length) / FPS);
  }
  return { frames, marks, way, model };
}

async function main(argv) {
  const opt = (n, d) => { const i = argv.indexOf(n); return i < 0 ? d : argv.splice(i, 2)[1]; };
  const speed = Number(opt('--speed', 0)), loop = opt('--loop'), [mob, ...names] = argv, out = opt('--out', path.join(os.tmpdir(), 'show.path.json'));
  if (!mob || !names.length || !(speed >= 0)) throw new Error('usage: see the head of the file');
  const { frames, marks, way, model } = film(mob, names.filter((n) => n !== '--out' && n !== out), speed, loop);
  const ask = async (tool, args) => { const r = await call(tool, args, 300), t = r.content.map((c) => c.text || '').join(''); if (r.isError || /"ok": false/.test(t)) throw new Error(t.slice(0, 900)); return t; };
  const data = path.join(path.dirname(out), 'show.frames.json');
  fs.writeFileSync(data, JSON.stringify(frames));
  fs.writeFileSync(out, JSON.stringify({ path: way, clips: marks }));
  await ask('scene', { action: 'new' });
  await ask('import_export', { action: 'import_model', path: model, enter_rig_mode: false });
  await ask('timeline', { action: 'set_range', first: 0, last: frames.length - 1 });
  await ask('keys', { action: 'set', frames: frames.map((_, i) => i) });
  await ask('run_python', { code: scriptCode(path.join(__dirname, 'cascadeur-show.py'), { frames: data.replace(/\\/g, '/'), texture: path.join(ROOT, `minecraft/kubejs/assets/faetouched/textures/entity/${mob}.png`).replace(/\\/g, '/') }), timeout: 280 });
  console.log(`${frames.length} frames; ${Object.entries(marks).map(([n, m]) => `${n} ${m.join('-')}`).join(', ')}\n${out}`);
}

if (require.main === module) main(process.argv.slice(2)).catch((e) => { console.error(e.message); process.exitCode = 1; });
module.exports = { film };
