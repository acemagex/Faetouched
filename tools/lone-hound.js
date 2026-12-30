#!/usr/bin/env node
'use strict';
// The hound's own rules for Instinct's rows. GitHub's bare servers have no KubeJS and so no hound: there a fox of its size
// hunts by a copy of the hound's tree and body (rows bite-pond and bite-room). The copy leaves out what a hound does in a
// group, its area and its way home. This makes it, and says when it is no longer what the hound does.
//
//   node tools/lone-hound.js           exit 1 if the copy is not the hound's rules (part of tools/suite-schemas.js)
//   node tools/lone-hound.js --write   makes it again, after a change to the hound's tree or body
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const FROM = path.join(ROOT, 'minecraft', 'kubejs', 'data', 'faetouched', 'instinct');
const TO = path.join(ROOT, 'suite', 'instinct', 'src', 'main', 'resources', 'instinct_test', 'data', 'instinct_test', 'instinct');
const LONE = ['calm', 'calm.stand', 'calm.stroll', 'hunt', 'hunt.run', 'hunt.loose', 'hunt.near', 'hunt.square', 'bite', 'bite_standing'];

function loneTree(hound) {
  const missing = LONE.filter((s) => !hound.states[s]);
  if (missing.length) throw new Error(`the hound's tree has no state ${missing.join(', ')} any more: say in LONE which ones a lone hound hunts by`);
  const doors = (list) => (Array.isArray(list) ? list.filter((d) => LONE.includes(d.to)) : list);
  const states = {};
  for (const n of Object.keys(hound.states).filter((s) => LONE.includes(s))) {
    const s = { ...hound.states[n] };
    for (const k of ['start', 'go', 'then']) if (s[k] !== undefined) s[k] = doors(s[k]);
    states[n] = s;
  }
  const tree = {
    ...hound,
    creature: 'minecraft:fox',
    says: "The test creature that hunts alone, by the rules of a pack's hound: made by tools/lone-hound.js, never by hand.",
    body: 'fox.body.json',
    anytime: doors(hound.anytime),
    states,
  };
  delete tree.area;
  // the facts, numbers and memory that nothing left asks for go too, and then those that only they asked for
  const named = (name, ...where) => new RegExp(`(?<![\\w.])${name}(?![\\w.])`).test(JSON.stringify(where));
  for (let before = ''; before !== JSON.stringify(tree);) {
    before = JSON.stringify(tree);
    for (const kind of ['numbers', 'facts', 'memory']) {
      const uses = Object.entries(tree.facts).map(([n, f]) => [n, { ...f }]);
      tree[kind] = Object.fromEntries(Object.entries(tree[kind]).filter(([n]) => named(n, tree.states, tree.anytime, uses.filter(([f]) => kind !== 'facts' || f !== n).map(([, f]) => f))));
    }
  }
  return tree;
}

function loneBody(hound, tree) {
  const plays = Object.values(tree.states).flatMap((s) => s.do || []).filter((t) => t.type === 'play').map((t) => t.clip);
  return { ...hound, note: "The body of the test creature that hunts alone, a pack's hound's: made by tools/lone-hound.js, never by hand.", clips: Object.fromEntries(Object.entries(hound.clips).filter(([n]) => plays.includes(n))) };
}

const read = (f) => JSON.parse(fs.readFileSync(f, 'utf8'));
const text = (o) => `${JSON.stringify(o, null, 2)}\n`;

function made() {
  const tree = loneTree(read(path.join(FROM, 'hound.tree.json')));
  return { 'fox.tree.json': text(tree), 'fox.body.json': text(loneBody(read(path.join(FROM, 'hound.body.json')), tree)) };
}

/** What is wrong with the copy, in words. */
function problems() {
  let files;
  try {
    files = made();
  } catch (e) {
    return [e.message];
  }
  return Object.entries(files).filter(([f, want]) => {
    const at = path.join(TO, f);
    return !fs.existsSync(at) || fs.readFileSync(at, 'utf8').replace(/\r\n/g, '\n') !== want;
  }).map(([f]) => `suite/instinct/src/main/resources/instinct_test/data/instinct_test/instinct/${f} is not what the hound does now: run node tools/lone-hound.js --write`);
}

module.exports = { loneTree, loneBody, problems };

if (require.main === module) {
  if (process.argv.includes('--write')) for (const [f, t] of Object.entries(made())) fs.writeFileSync(path.join(TO, f), t);
  const wrong = problems();
  for (const w of wrong) console.log(`lone-hound: ${w}`);
  if (!wrong.length) console.log("lone-hound: the fox of Instinct's rows hunts by the hound's own rules");
  process.exitCode = wrong.length ? 1 : 0;
}
