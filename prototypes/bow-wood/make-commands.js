// Writes commands.json beside this file: a server test of what a log's grade does for a bow.
//   node prototypes/bow-wood/make-commands.js
//   node tools/headless-test.js run --tier test --drop-mod immersive_portals_core --commands prototypes/bow-wood/commands.json
// The rule under test is read out of the pack's own sequence file, so the test can't drift from it: a stave of each grade goes
// through that file's yield (as a loot function), and two logs of each grade through the crafting recipe (in a crafter).
const fs = require('fs')
const path = require('path')

const root = path.join(__dirname, '..', '..')
const sequence = JSON.parse(fs.readFileSync(path.join(root, 'minecraft/kubejs/data/nock/stint/sequence/rough_bow.json'), 'utf8'))
const SOUNDNESS = 'pollard:soundness'
const STORED = { sound: 2, clear: 3 } // a level's place in its quale; plain, the first, is never stored

const outcome = o => ({ function: 'heddle:outcome', outcome: o })
const graded = grade => grade === 'plain' ? [] : [outcome({ type: 'qualia:set_quale', quale: SOUNDNESS, value: grade })]
const table = (name, functions) => JSON.stringify({ pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name, functions }] }] })

const commands = []
const add = (id, cmd, waitFor, failOn) => commands.push({ id, cmd, waitFor, failOn, timeoutMin: 2 })

add('bow-wood-chunk', 'forceload add 0 0', '(Marked|already)', 'Unknown or incomplete')

// What is carved out of a stave of each grade. Only a clear one makes limbs at once, and no grade stays on the bow.
const yields = sequence.yield.map(y => outcome(y.run))
;['plain', 'sound', 'clear'].forEach((grade, i) => {
  const at = `${i * 2} 200 0`
  add(`bow-wood-${grade}-barrel`, `setblock ${at} minecraft:barrel`, 'Changed the block at', 'not loaded')
  add(`bow-wood-${grade}-carved`, `loot insert ${at} loot ${table('nock:bow_stave', [...graded(grade), ...yields])}`, 'Dropped 1', 'Failed to parse|Dropped 0|Unknown|Incorrect')
  add(`bow-wood-${grade}-rough-bow`, `data get block ${at} Items[0].id`, 'nock:rough_bow', 'bow_stave|Found no elements')
  if (grade === 'clear') add('bow-wood-clear-limbs', `data get block ${at} Items[0].components."nock:bow"`, 'has the following block data', 'Found no elements')
  else add(`bow-wood-${grade}-no-limbs`, `data get block ${at} Items[0].components."nock:bow"`, 'Found no elements', 'has the following block data')
  add(`bow-wood-${grade}-grade-off`, `data get block ${at} Items[0].components."qualia:values"`, 'Found no elements', 'has the following block data')
})

// Two logs over each other in a crafter that gives upwards, into a barrel: the stave takes the poorer log's grade.
const pairs = [['clear', 'clear', 'clear'], ['clear', 'sound', 'sound'], ['clear', 'plain', 'plain']]
pairs.forEach(([first, second, grade], i) => {
  const x = i * 3
  const crafter = `${x} 205 4`
  const barrel = `${x} 206 4`
  const id = `bow-wood-${first}-${second}`
  add(`${id}-crafter`, `setblock ${crafter} minecraft:crafter[orientation=up_north]`, 'Changed the block at', 'not loaded|Unknown|Incorrect')
  add(`${id}-barrel`, `setblock ${barrel} minecraft:barrel`, 'Changed the block at', 'not loaded')
  ;[[1, first], [4, second]].forEach(([slot, of]) => add(`${id}-log-${slot}`,
    `loot replace block ${crafter} container.${slot} loot ${table('minecraft:oak_log', graded(of))}`, 'Dropped 1', 'Failed to parse|Dropped 0|Unknown|Incorrect'))
  add(`${id}-pulse`, `setblock ${x + 1} 205 4 minecraft:redstone_block`, 'Changed the block at', 'not loaded')
  add(`${id}-wait`, 'tick sprint 40', 'Sprint completed', 'Unknown or incomplete')
  add(`${id}-stave`, `data get block ${barrel} Items[0].id`, 'nock:bow_stave', 'Found no elements')
  if (STORED[grade]) add(`${id}-grade`, `data get block ${barrel} Items[0].components."qualia:values".values."${SOUNDNESS}"`, `block data: ${STORED[grade]}`, 'Found no elements')
  else add(`${id}-no-grade`, `data get block ${barrel} Items[0].components."qualia:values"`, 'Found no elements', 'has the following block data')
})

// A stave by itself gives the four sticks that splitting a log gave before
add('bow-wood-sticks-crafter', 'setblock 12 205 4 minecraft:crafter[orientation=up_north]{Items:[{Slot:0b,id:"nock:bow_stave",count:1}]}', 'Changed the block at', 'not loaded|Unknown|Incorrect')
add('bow-wood-sticks-barrel', 'setblock 12 206 4 minecraft:barrel', 'Changed the block at', 'not loaded')
add('bow-wood-sticks-pulse', 'setblock 13 205 4 minecraft:redstone_block', 'Changed the block at', 'not loaded')
add('bow-wood-sticks-wait', 'tick sprint 40', 'Sprint completed', 'Unknown or incomplete')
add('bow-wood-sticks', 'execute if items block 12 206 4 container.0 minecraft:stick[count=4]', 'Test passed', 'Test failed|Unknown|Expected')

// What a split log's pieces are marked by, and that the files were taken
add('bow-wood-tag-barrel', 'setblock 0 200 4 minecraft:barrel{Items:[{Slot:0b,id:"nock:bow_stave",count:1}]}', 'Changed the block at', 'not loaded')
add('bow-wood-tag', 'execute if items block 0 200 4 container.0 #pollard:keeps_soundness', 'Test passed', 'Test failed|Unknown')

fs.writeFileSync(path.join(__dirname, 'commands.json'), '[\n' + commands.map(c => '  ' + JSON.stringify(c)).join(',\n') + '\n]\n')
console.log(`${commands.length} commands written`)
