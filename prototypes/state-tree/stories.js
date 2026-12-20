'use strict'
// Writes the stories (stories/*.json) from this short form, so that they stay easy to compare. The stories are what a person
// or an agent would write beside a tree; each is a list of facts by tick, with what is expected.
const fs = require('fs')
const path = require('path')
const leshy = '../leshy.tree.json', wisp = '../wisp.tree.json'
const player = (gap, more) => ({ prey: 'player', gap, off: 2, rise: 0, ahead: 'open', clear_ahead: 32, going: 'under_way', wall: '812 71 -340', ...more })
// from standing calm to a sprint at a player 25 blocks off
const run = [
  { at: 10, facts: player(25), expect: 'hunt.walk' },
  { at: 19, expect: 'hunt.jog' },
  { at: 28, expect: 'hunt.sprint', holds: { box: 'all_fours', pace: 'sprint' } },
]
// a leap offered at t=35 and taken: the way plays it whole, and says how far it has got
const leapt = [
  ...run,
  { at: 35, facts: { crossing: 'leap' }, expect: 'hunt.leap' },
  { at: 36, facts: { crossing: 'none', stage: 'lead' } },
  { at: 45, facts: { stage: 'wind_up' }, expect: 'hunt.leap' },
  { at: 63, facts: { stage: 'air', airborne: 1 }, expect: 'hunt.leap' },
]
const held = [ // gored at t=40, turned, reached at t=67, taken hold at the mark, carried from t=87
  ...run,
  { at: 40, facts: { gap: 4.6 }, expect: 'gore' },
  { at: 60, facts: { gap: 3.9, off: 80 } },
  { at: 64, expect: 'turn' },
  { at: 67, facts: { off: 20 }, expect: 'grab.reach', holds: { grip: null } },
  { at: 76, expect: 'grab.reach', holds: { grip: null } },
  { at: 77, facts: { held: 'player' }, expect: 'grab.reach', holds: { grip: 'prey' } },
  { at: 87, expect: 'grab.carry', holds: { grip: 'prey', pace: 'walk', ways: ['walk'] } },
]
const stories = {
  'hunt-gore-throw': { tree: leshy, says: 'Sees a player 25 blocks off, sprints, gores, turns, grabs, carries them to a trunk, throws and recovers.', steps: [
    { at: 5, expect: 'calm.stand' }, ...held,
    { at: 130, facts: { going: 'arrived' }, expect: 'grab.throw', holds: { grip: 'prey' } },
    { at: 142, expect: 'grab.throw', holds: { grip: 'prey' } },
    { at: 143, facts: { held: null, gap: 14, going: 'under_way' }, expect: 'grab.throw', holds: { grip: null } },
    { at: 154, expect: 'recover' },
    { at: 178, expect: 'hunt.walk' }], end: 200 },
  'steps-out-of-its-area': { tree: leshy, says: 'Hurt, it hunts a player to the edge of its area. They step out, so to it they are nobody: it goes calm, and after five seconds with nobody there it heals fast. They step in again, and it hunts.', steps: [
    ...run,
    { at: 35, facts: { health: 0.4, hurt_ago: 5 }, expect: 'hunt.sprint' },
    { at: 40, facts: { prey: null, gap: 999, off: 180, going: 'no_way', empty_for: 0, hurt_ago: 999 } },
    { at: 41, expect: 'calm.stand' },
    { at: 139, facts: { empty_for: 99 }, holds: { heals: null } },
    { at: 140, facts: { empty_for: 100 }, expect: 'calm.mend', holds: { heals: 'heal_speed', pace: 'still' } },
    { at: 200, facts: { ...player(20), health: 0.7, empty_for: 0 }, holds: { heals: null } },
    { at: 201, expect: 'hunt.walk' }], end: 205 },
  'heals-and-strolls-on': { tree: leshy, says: 'Healed, it stands and strolls as before.', steps: [
    { at: 5, facts: { health: 0.9, empty_for: 300 }, expect: 'calm.mend' },
    { at: 30, facts: { health: 1 }, expect: 'calm.stand' }], end: 32 },
  'steps-back-in-time': { tree: leshy, says: 'The player steps back before the hand closes: it closes on nothing, lets the arm fall, and recovers.', steps: [
    ...run,
    { at: 40, facts: { gap: 4.6 }, expect: 'gore' },
    { at: 60, facts: { gap: 3.9, off: 20 } },
    { at: 65, expect: 'grab.reach' },
    { at: 75, facts: { gap: 5 }, fail: { reach_for: 'nobody in reach' }, expect: 'grab.miss', holds: { grip: null } },
    { at: 85, expect: 'recover' }], end: 90 },
  'logs-out-in-hand': { tree: leshy, says: 'Awkward case 1: the player logs out while it carries them. Nobody is in its hand, so it recovers and goes calm; nothing is left held.', steps: [
    ...held,
    { at: 100, facts: { prey: null, held: null, gap: 999, off: 180 }, lose: { grip: 'the player left the game' }, expect: 'recover', holds: { grip: null } },
    { at: 124, expect: 'calm.stand' }], end: 140 },
  'logs-out-as-it-closes': { tree: leshy, says: 'The same, on the very tick the hand closes: the hold cannot be kept.', steps: [
    ...held.slice(0, -1),
    { at: 80, facts: { prey: null, held: null, gap: 999, off: 180 }, lose: { grip: 'the player left the game' }, expect: 'grab.miss', holds: { grip: null } },
    { at: 90, expect: 'recover' }], end: 95 },
  'leaps-and-runs-on': { tree: leshy, says: 'A gap in its way at a sprint: it leaps, lands on its hands and runs on, and the hunt and its way were never left.', steps: [
    ...leapt,
    { at: 83, facts: { stage: 'landing', airborne: 0, landed: 'hands' }, expect: 'hunt.sprint', holds: { pace: 'sprint' } }], runs_on: 'go_to', end: 90 },
  'leaps-up-and-judges-again': { tree: leshy, says: 'A ledge higher up: lands on its feet, stands, and judges again.', steps: [
    ...leapt,
    { at: 83, facts: { stage: 'none', airborne: 0, landed: 'feet' }, expect: 'hunt.walk' },
    { at: 84, facts: { crossing: 'leap' }, expect: 'hunt.leap' }], end: 86 },
  'landing-gone': { tree: leshy, says: 'Awkward case 2, while it rears back: the ground it meant to land on is dug away. The way looks once more at the top of the rear and gives the leap up; it stands and recovers.', steps: [
    ...leapt.slice(0, -1),
    { at: 55, facts: { stage: 'none' }, fail: { cross: 'its landing is gone' }, expect: 'fall' },
    { at: 56, expect: 'recover' }], end: 90 },
  'landing-gone-in-the-air': { tree: leshy, says: 'Awkward case 2, in the air: a block is put in its way, the body leaves the plan, the way says so, and it falls, stands and recovers.', steps: [
    ...leapt,
    { at: 68, facts: { stage: 'none', airborne: 6 }, fail: { cross: 'left its plan by 0.4 blocks' }, expect: 'fall' },
    { at: 75, facts: { airborne: 0, fell: 0.8 }, expect: 'recover' }], end: 90 },
  'offer-lapses': { tree: leshy, says: 'An offer that is gone again the next tick, the land having changed: nothing is begun, and it runs on.', steps: [
    ...run,
    { at: 35, facts: { ahead: 'round' }, expect: 'hunt.jog' },
    { at: 36, facts: { ahead: 'open' }, expect: 'hunt.jog' },
    { at: 45, expect: 'hunt.sprint' }], end: 50 },
  'gores-at-a-wall': { tree: leshy, says: 'The way closes before its head is up: it breaks off and wheels round.', steps: [
    ...run,
    { at: 40, facts: { gap: 4.6 }, expect: 'gore' },
    { at: 44, facts: { clear_ahead: 1.5 }, expect: 'turn' }], end: 46 },
  'gored-far': { tree: leshy, says: 'Thrown well away: it runs on after them. And when they are gone by then, it recovers.', steps: [
    ...run,
    { at: 40, facts: { gap: 4.6 }, expect: 'gore' },
    { at: 60, facts: { gap: 15 } },
    { at: 64, expect: 'hunt.sprint' },
    { at: 130, facts: { gap: 4.6 }, expect: 'gore' },
    { at: 140, facts: { prey: null, gap: 999 } },
    { at: 154, expect: 'recover' }], end: 160 },
  'leaves-while-left-be': { tree: leshy, says: 'Left be, the player walks away for good: it is calm again.', steps: [
    { at: 10, facts: player(12, { going: 'no_way', rise: 5 }), expect: 'hunt.walk' },
    { at: 332, expect: 'leave_be' },
    { at: 400, facts: { prey: null, gap: 999 }, expect: 'calm.stand' }], end: 405 },
  'gone-while-it-searches': { tree: leshy, says: 'It looks about for a way to them, and they are gone: it is calm again.', steps: [
    { at: 10, facts: player(12, { going: 'no_way', rise: 5 }), expect: 'hunt.walk' },
    { at: 111, expect: 'search' },
    { at: 150, facts: { prey: null, gap: 999 } },
    { at: 231, expect: 'calm.stand' }], end: 235 },
  'comes-when-called': { tree: leshy, says: 'Called by command from below a ledge: it comes, climbs it, comes on, and stops when it is there.', steps: [
    { at: 10, facts: { caller: 'admin', call_gap: 20, going: 'under_way' }, expect: 'called.on' },
    { at: 40, facts: { crossing: 'climb' }, expect: 'called.climb' },
    { at: 41, facts: { crossing: 'none' } },
    { at: 88, expect: 'called.on' },
    { at: 120, facts: { going: 'arrived', call_gap: 4 }, expect: 'calm.stand' }], end: 130 },
  'reload-mid-gore': { tree: leshy, says: 'Awkward case 3: /reload while it gores. The gore stops and it begins again where the tree starts; the next tick it hunts, and the gore still rests.', steps: [
    ...run,
    { at: 40, facts: { gap: 4.6 }, expect: 'gore' },
    { at: 45, settle: 'the files were loaded again', expect: 'hunt.walk' },
    { at: 46, facts: { gap: 25 } },
    { at: 63, expect: 'hunt.sprint' },
    { at: 70, facts: { gap: 4.5 }, expect: 'hunt.sprint' },
    { at: 72, facts: { gap: 2.4 }, expect: 'hunt.jog' }], end: 73 },
  'unloaded-in-a-leap': { tree: leshy, says: 'Its land unloads in mid-leap. When the land is back it stands where it last stood well, at full health and calm, and nothing of the hunt is left. It senses the player, and hunts.', steps: [
    ...leapt,
    { at: 70, save_and_load: true, facts: { ...player(999), prey: null, off: 180, going: 'idle', crossing: 'none', stage: 'none', airborne: 0 }, expect: 'calm.stand', holds: { box: 'upright' } },
    { at: 80, facts: player(12), expect: 'hunt.walk' }], end: 85 },
  'broken-while-holding': { tree: leshy, says: 'Cantrip breaks it while it carries a player: it drops them at once.', steps: [
    ...held,
    { at: 100, facts: { broken: true }, expect: 'staggered', holds: { grip: null } },
    { at: 160, facts: { broken: false, held: null, gap: 8 }, expect: 'recover' }], end: 170 },
  'broken-in-the-air': { tree: leshy, says: 'Cantrip breaks it in the air: it lands first.', steps: [
    ...leapt,
    { at: 65, facts: { broken: true }, expect: 'hunt.leap' },
    { at: 83, facts: { stage: 'landing' }, expect: 'staggered' }], end: 90 },
  'fights-free': { tree: leshy, says: 'The player in its hand deals it fifteen half hearts: it drops them.', steps: [
    ...held,
    { at: 110, facts: { held_hurt: 15 }, expect: 'recover', holds: { grip: null } }], end: 115 },
  'on-a-pillar': { tree: leshy, says: 'The player stands on a pillar for two minutes. It stares for five seconds, looks about once, stares again, leaves them be for twenty seconds, and then tries again. It does not flicker.', steps: [
    { at: 10, facts: player(12, { going: 'no_way', rise: 5 }), expect: 'hunt.walk' },
    { at: 11, expect: 'hunt.baffled' },
    { at: 111, expect: 'search' },
    { at: 231, expect: 'hunt.walk' },
    { at: 332, expect: 'leave_be' },
    { at: 700, expect: 'leave_be' },
    { at: 732, expect: 'hunt.walk' }], most_changes: 40, end: 2400 },
  'shoots-from-the-pillar': { tree: leshy, says: 'Left be, the player shoots it: it comes at once.', steps: [
    { at: 10, facts: player(12, { going: 'no_way', rise: 5 }), expect: 'hunt.walk' },
    { at: 332, expect: 'leave_be' },
    { at: 400, facts: { hurt_ago: 0 }, expect: 'hunt.walk' }], end: 405 },
  'on-a-ledge-beside-it': { tree: leshy, says: 'The player stands three blocks up, right beside it: it has arrived and cannot reach. It does not stand there for ever.', steps: [
    { at: 10, facts: player(2, { going: 'arrived', rise: 3 }), expect: 'hunt.walk' },
    { at: 11, expect: 'hunt.baffled' },
    { at: 332, expect: 'leave_be' }], end: 340 },
  'wisp-leads-kindly': { tree: wisp, says: 'At dusk a wisp notices a traveller, makes up its mind by its odds, leads, waits for them, and gives.', steps: [
    { at: 2, facts: { light: 2, treasure: 'chest', bog: 'mud' }, expect: 'drift' },
    { at: 20, facts: { traveller: 'player', gap: 10 } },
    { at: 42, roll: 0.1, expect: 'beckon.kind' },
    { at: 72, facts: { left_to_go: 30 }, expect: 'lead.on' },
    { at: 90, facts: { gap: 13 }, expect: 'lead.wait' },
    { at: 120, facts: { gap: 7 }, expect: 'lead.on' },
    { at: 200, facts: { left_to_go: 3 }, expect: 'gift' },
    { at: 230, expect: 'wink', holds: { glow: 0, untouchable: true } }], end: 280 },
}
const dir = path.join(__dirname, 'stories')
fs.mkdirSync(dir, { recursive: true })
for (const [n, s] of Object.entries(stories)) fs.writeFileSync(path.join(dir, n + '.json'), JSON.stringify(s, null, 1).replace(/\n {3,}/g, ' ').replace(/\n {2}([}\]])/g, ' $1') + '\n')
module.exports = { dir, names: Object.keys(stories) }
