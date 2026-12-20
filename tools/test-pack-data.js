// Tests tools/pack-data.js on made-up data, plus one check that the metals'
// data file (prototypes/recipe-pipeline/pack-data.json) still generates what it
// did. Nothing here reads the game's export; `pack-data.js compare` does that.
// Run with: node tools/test-pack-data.js
const assert = require('assert')
const fs = require('fs')
const os = require('os')
const path = require('path')
const pd = require('./pack-data')

let count = 0
const test = (name, fn) => {
  try {
    fn()
    count++
  } catch (e) {
    e.message = `${name}: ${e.message}`
    throw e
  }
}
const base = (more = {}) => ({ format: 1, namespace: 'pack', ...more })
const gen = (more) => pd.generate(base(more))
const refuses = (more, pattern) => assert.throws(() => gen(more), (e) => e instanceof pd.DataError && pattern.test(e.message), `expected a refusal matching ${pattern}`)
const one = (recipe, more = {}) => { const g = gen({ recipes: [{ id: 'r', ...recipe }], ...more }); return Object.fromEntries(g.recipes) }

test('fill replaces fields and refuses an unknown one', () => {
  assert.deepStrictEqual(pd.fill({ a: ['{key}_x', 3], b: '{name} of {key}' }, { key: 'tin', name: 'Block' }, 't'), { a: ['tin_x', 3], b: 'Block of tin' })
  assert.throws(() => pd.fill('{nmae}', { name: 'x' }, 't'), /no field "nmae"/)
})

test('stacks', () => {
  assert.deepStrictEqual(pd.parseStack('pack', 'tin', 't'), { id: 'pack:tin', tag: false })
  assert.deepStrictEqual(pd.parseStack('pack', '9x other:tin', 't'), { id: 'other:tin', tag: false, count: 9 })
  assert.deepStrictEqual(pd.parseStack('pack', '75% tin', 't'), { id: 'pack:tin', tag: false, chance: 0.75 })
  assert.deepStrictEqual(pd.parseStack('pack', '250mb water', 't'), { id: 'pack:water', tag: false, amount: 250 })
  assert.deepStrictEqual(pd.parseStack('pack', '#c:ores/tin', 't'), { id: 'c:ores/tin', tag: true })
  for (const bad of ['9 x tin', 'Tin', '0x tin', '150% tin', 'two words', 7]) assert.throws(() => pd.parseStack('pack', bad, 't'), pd.DataError, String(bad))
})

test('cook makes a smelting and a blasting recipe with their own IDs', () => {
  assert.deepStrictEqual(one({ kind: 'cook', out: 'ingot', in: '#c:ores/tin', xp: 0.7 }), {
    'pack:r_smelting': { type: 'minecraft:smelting', category: 'misc', cookingtime: 200, experience: 0.7, ingredient: { tag: 'c:ores/tin' }, result: { id: 'pack:ingot', count: 1 } },
    'pack:r_blasting': { type: 'minecraft:blasting', category: 'misc', cookingtime: 100, experience: 0.7, ingredient: { tag: 'c:ores/tin' }, result: { id: 'pack:ingot', count: 1 } },
  })
  assert.strictEqual(one({ kind: 'smelting', out: 'a', in: 'b', xp: 0, time: 40 })['pack:r'].cookingtime, 40)
  refuses({ recipes: [{ id: 'r', kind: 'cook', out: 'a', in: 'b' }] }, /"xp" must be a number/)
  refuses({ recipes: [{ id: 'r', kind: 'cook', out: 'a', in: '2x b', xp: 1 }] }, /takes one item/)
})

test('crafting', () => {
  assert.deepStrictEqual(one({ kind: 'shaped', out: 'block', pattern: ['II', 'II'], key: { I: 'ingot' } })['pack:r'],
    { type: 'kubejs:shaped', category: 'misc', key: { I: { item: 'pack:ingot' } }, pattern: ['II', 'II'], result: { id: 'pack:block', count: 1 } })
  assert.deepStrictEqual(one({ kind: 'shapeless', out: '9x ingot', in: ['block', '2x #c:x'] })['pack:r'],
    { type: 'kubejs:shapeless', category: 'misc', ingredients: [{ item: 'pack:block' }, { tag: 'c:x' }, { tag: 'c:x' }], result: { id: 'pack:ingot', count: 9 } })
  assert.strictEqual(one({ kind: 'shaped', out: 'a', pattern: ['I'], key: { I: 'b' } }, { crafting: 'minecraft' })['pack:r'].type, 'minecraft:crafting_shaped')
  assert.strictEqual(one({ kind: 'shapeless', out: 'a', in: ['b'] }, { crafting: 'minecraft' })['pack:r'].type, 'minecraft:crafting_shapeless')
  refuses({ recipes: [{ id: 'r', kind: 'shaped', out: 'a', pattern: ['IX'], key: { I: 'b' } }] }, /uses "X"/)
  refuses({ recipes: [{ id: 'r', kind: 'shaped', out: 'a', pattern: ['I'], key: { I: 'b', X: 'c' } }] }, /names "X"/)
  refuses({ recipes: [{ id: 'r', kind: 'shaped', out: 'a', pattern: ['II', 'I'], key: { I: 'b' } }] }, /rows of equal length/)
  refuses({ crafting: 'vanilla' }, /"crafting" must be/)
})

test('Create kinds', () => {
  assert.deepStrictEqual(one({ kind: 'pressing', out: 'sheet', in: 'ingot' })['pack:r'], { type: 'create:pressing', ingredients: [{ item: 'pack:ingot' }], results: [{ id: 'pack:sheet' }] })
  assert.deepStrictEqual(one({ kind: 'cutting', out: '2x rod', in: 'ingot' })['pack:r'], { type: 'create:cutting', ingredients: [{ item: 'pack:ingot' }], processing_time: 100, results: [{ id: 'pack:rod', count: 2 }] })
  assert.deepStrictEqual(one({ kind: 'crushing', out: ['dust', '75% dust', '2x other:bit'], in: '#c:ores/x', time: 400 })['pack:r'],
    { type: 'create:crushing', ingredients: [{ tag: 'c:ores/x' }], processing_time: 400, results: [{ id: 'pack:dust' }, { id: 'pack:dust', chance: 0.75 }, { id: 'other:bit', count: 2 }] })
  assert.deepStrictEqual(one({ kind: 'mixing', out: '4x alloy', in: ['3x a', 'b'] })['pack:r'],
    { type: 'create:mixing', ingredients: [{ item: 'pack:a' }, { item: 'pack:a' }, { item: 'pack:a' }, { item: 'pack:b' }], results: [{ id: 'pack:alloy', count: 4 }] })
  assert.deepStrictEqual(one({ kind: 'mixing', out: '250mb melt', in: ['a'] })['pack:r'].results, [{ id: 'pack:melt', amount: 250 }])
  refuses({ recipes: [{ id: 'r', kind: 'crushing', out: ['a'], in: 'b' }] }, /"time" must be a number/)
  refuses({ recipes: [{ id: 'r', kind: 'pressing', out: '#c:x', in: 'b' }] }, /cannot be a tag/)
  refuses({ recipes: [{ id: 'r', kind: 'mixing', out: 'a', in: ['50% b'] }] }, /cannot have a chance/)
})

test('raw passes a recipe through', () => {
  const json = { type: 'other:machine', anything: [1, 2] }
  assert.deepStrictEqual(one({ kind: 'raw', json })['pack:r'], json)
  refuses({ recipes: [{ id: 'r', kind: 'raw', json: { no: 'type' } }] }, /with a "type"/)
})

test('every recipe gets an ID in the namespace, once', () => {
  refuses({ recipes: [{ kind: 'pressing', out: 'a', in: 'b' }] }, /needs an "id"/)
  refuses({ recipes: [{ id: 'other:r', kind: 'pressing', out: 'a', in: 'b' }] }, /needs an "id"/)
  refuses({ recipes: [{ id: 'Bad Id', kind: 'pressing', out: 'a', in: 'b' }] }, /needs an "id"/)
  refuses({ recipes: [{ id: 'r', kind: 'pressing', out: 'a', in: 'b' }, { id: 'r', kind: 'pressing', out: 'c', in: 'd' }] }, /used twice/)
  // cook's two IDs collide with a recipe that already has one of them
  refuses({ recipes: [{ id: 'r_smelting', kind: 'smelting', out: 'a', in: 'b', xp: 0 }, { id: 'r', kind: 'cook', out: 'a', in: 'b', xp: 0 }] }, /used twice/)
  assert.ok([...gen({ recipes: [{ id: 'a/b/c', kind: 'pressing', out: 'a', in: 'b' }] }).recipes.keys()].every((id) => id.startsWith('pack:')))
})

test('typos are refused, not ignored', () => {
  refuses({ recipes: [{ id: 'r', kind: 'pressing', out: 'a', in: 'b', tmie: 3 }] }, /unknown key "tmie"/)
  refuses({ recipes: [{ id: 'r', kind: 'press', out: 'a', in: 'b' }] }, /unknown recipe kind/)
  refuses({ recipies: [] }, /unknown key "recipies"/)
  refuses({ things: [{ kind: 'item', id: 'a', name: 'A', tag: [] }] }, /unknown key "tag"/)
  refuses({ things: [{ kind: 'thing', id: 'a', name: 'A' }] }, /item, block or fluid/)
  refuses({ things: [{ kind: 'item', id: 'a', name: ' ' }] }, /has no name/)
  assert.throws(() => pd.generate({ format: 2, namespace: 'pack' }), /reads format 1/)
  assert.throws(() => pd.generate({ format: 1 }), /"namespace" is missing/)
})

const CLASSES = {
  metal: {
    forms: {
      ingot: { kind: 'item', id: '{key}_ingot', name: '{name} Ingot', tags: ['+c:ingots/{key}'] },
      block: { kind: 'block', id: '{key}_block', name: 'Block of {name}', tags: ['+c:storage_blocks/{key}'], blockTags: ['minecraft:mineable/pickaxe', '{tool}'] },
      sheet: { kind: 'item', id: '{key}_sheet', name: '{name} Sheet' },
    },
    defaultForms: ['ingot', 'block'],
    recipes: [
      { needs: ['ingot', 'block'], id: '{key}/block', kind: 'shapeless', out: '9x {key}_ingot', in: ['{key}_block'] },
      { needs: ['sheet'], id: '{key}/sheet', kind: 'pressing', out: '{key}_sheet', in: '{key}_ingot' },
      { if: 'ore', id: '{key}/from_ore', kind: 'cook', out: '{key}_ingot', in: '{ore}', xp: 0.7 },
    ],
    entries: {
      tin: { name: 'Tin', tool: 'minecraft:needs_stone_tool', ore: '#c:ores/tin', forms: ['ingot', 'block', 'sheet'] },
      steel: { name: 'Steel', tool: 'minecraft:needs_iron_tool' },
      rare: { name: 'Rare', tool: 'x:y', forms: ['ingot'] },
    },
  },
}

test('a class writes each form and recipe once per entry that has it', () => {
  const g = gen({ classes: CLASSES })
  assert.deepStrictEqual(g.things.map((t) => `${t.kind} ${t.id} "${t.name}" ${t.from}`), [
    'item pack:tin_ingot "Tin Ingot" metal:tin/ingot', 'block pack:tin_block "Block of Tin" metal:tin/block', 'item pack:tin_sheet "Tin Sheet" metal:tin/sheet',
    'item pack:steel_ingot "Steel Ingot" metal:steel/ingot', 'block pack:steel_block "Block of Steel" metal:steel/block',
    'item pack:rare_ingot "Rare Ingot" metal:rare/ingot',
  ])
  assert.deepStrictEqual([...g.recipes.keys()], ['pack:tin/block', 'pack:tin/sheet', 'pack:tin/from_ore_smelting', 'pack:tin/from_ore_blasting', 'pack:steel/block'])
  assert.deepStrictEqual(g.lang, { 'item.pack.tin_ingot': 'Tin Ingot', 'block.pack.tin_block': 'Block of Tin', 'item.pack.tin_sheet': 'Tin Sheet', 'item.pack.steel_ingot': 'Steel Ingot', 'block.pack.steel_block': 'Block of Steel', 'item.pack.rare_ingot': 'Rare Ingot' })
})

test('tags: "+" files a tag under its parent; block tags are apart from item tags', () => {
  const g = gen({ classes: CLASSES })
  assert.deepStrictEqual(Object.fromEntries(g.tags), {
    'item|c:ingots/tin': ['pack:tin_ingot'],
    'item|c:ingots': ['#c:ingots/tin', '#c:ingots/steel', '#c:ingots/rare'],
    'item|c:storage_blocks/tin': ['pack:tin_block'],
    'item|c:storage_blocks': ['#c:storage_blocks/tin', '#c:storage_blocks/steel'],
    'block|minecraft:mineable/pickaxe': ['pack:tin_block', 'pack:steel_block'],
    'block|minecraft:needs_stone_tool': ['pack:tin_block'],
    'item|c:ingots/steel': ['pack:steel_ingot'],
    'item|c:storage_blocks/steel': ['pack:steel_block'],
    'block|minecraft:needs_iron_tool': ['pack:steel_block'],
    'item|c:ingots/rare': ['pack:rare_ingot'],
  })
  refuses({ things: [{ kind: 'item', id: 'a', name: 'A', tags: ['+c:toplevel'] }] }, /no parent tag/)
  refuses({ things: [{ kind: 'item', id: 'a', name: 'A', tags: ['ingots'] }] }, /not a valid tag/)
  refuses({ things: [{ kind: 'item', id: 'a', name: 'A', blockTags: ['c:x'] }] }, /has no block tags/)
  refuses({ things: [{ kind: 'fluid', id: 'a', name: 'A', tags: ['c:x'] }] }, /fluid tags are not supported/)
})

test('a class refuses what it cannot place', () => {
  const broken = (change) => { const c = JSON.parse(JSON.stringify(CLASSES)); change(c.metal); return { classes: c } }
  refuses(broken((m) => { m.entries.tin.forms = ['ingot', 'plate'] }), /"plate" is not a form/)
  refuses(broken((m) => { m.recipes[0].needs = ['ingto'] }), /"ingto", which is not a form/)
  refuses(broken((m) => { delete m.entries.steel.tool }), /no field "tool"/)
  refuses(broken((m) => { m.entries.tin.key = 'x' }), /cannot be a field/)
  refuses(broken((m) => { m.defaultForms = ['nugget'] }), /"nugget", which is not a form/)
  refuses({ classes: CLASSES, things: [{ kind: 'item', id: 'tin_ingot', name: 'Again' }] }, /already made by metal:tin\/ingot/)
  // an item and a block cannot share an ID (the block's item would collide); a fluid can
  refuses({ things: [{ kind: 'item', id: 'a', name: 'A' }, { kind: 'block', id: 'a', name: 'A' }] }, /already made/)
  assert.strictEqual(gen({ things: [{ kind: 'item', id: 'a', name: 'A' }, { kind: 'fluid', id: 'a', name: 'A' }] }).things.length, 2)
})

test('files: one per recipe and tag, a lang file, a manifest', () => {
  const g = gen({ classes: CLASSES, things: [{ kind: 'fluid', id: 'melt', name: 'Melt' }] })
  const f = pd.files(g)
  assert.strictEqual(f.size, g.recipes.size + g.tags.size + 2)
  assert.deepStrictEqual(JSON.parse(f.get('data/pack/recipe/tin/sheet.json')), g.recipes.get('pack:tin/sheet'))
  assert.deepStrictEqual(JSON.parse(f.get('data/c/tags/item/ingots.json')), { replace: false, values: ['#c:ingots/tin', '#c:ingots/steel', '#c:ingots/rare'] })
  assert.ok(f.has('data/minecraft/tags/block/mineable/pickaxe.json'))
  assert.strictEqual(JSON.parse(f.get('assets/pack/lang/en_us.json'))['fluid_type.pack.melt'], 'Melt')
  assert.strictEqual(JSON.parse(f.get('manifest.json')).recipes.length, g.recipes.size)
})

test('build, then check: a changed, missing or left-over file is reported', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pack-data-test-'))
  try {
    const g = gen({ classes: CLASSES })
    assert.strictEqual(pd.build(g, dir), pd.files(g).size)
    assert.deepStrictEqual(pd.stale(g, dir), [])
    fs.writeFileSync(path.join(dir, 'data/pack/recipe/tin/sheet.json'), '{}')
    fs.rmSync(path.join(dir, 'data/c/tags/item/ingots.json'))
    fs.writeFileSync(path.join(dir, 'data/pack/recipe/by_hand.json'), '{}')
    assert.deepStrictEqual(pd.stale(g, dir), ['differs: data/pack/recipe/tin/sheet.json', 'missing: data/c/tags/item/ingots.json', 'not generated (left over or added by hand): data/pack/recipe/by_hand.json'])
    assert.throws(() => pd.build(g, dir), /would not write/)
    fs.rmSync(path.join(dir, 'data/pack/recipe/by_hand.json'))
    pd.build(g, dir)
    assert.deepStrictEqual(pd.stale(g, dir), [])
    // a recipe taken out of the data file leaves its file behind: check says so
    const fewer = gen({ classes: { metal: { ...CLASSES.metal, recipes: CLASSES.metal.recipes.slice(1) } } })
    assert.deepStrictEqual(pd.stale(fewer, dir).filter((d) => d.startsWith('not generated')).length, 2)
  } finally {
    fs.rmSync(dir, { recursive: true, force: true })
  }
})

test('lint: every ID is declared here or known to the game', () => {
  const g = gen({ things: [{ kind: 'item', id: 'a', name: 'A', tags: ['c:mine'] }, { kind: 'fluid', id: 'melt', name: 'Melt' }], recipes: [
    { id: 'ok', kind: 'mixing', out: '250mb melt', in: ['a', '#c:mine', 'other:known', '#c:full'] },
    { id: 'bad', kind: 'mixing', out: ['typo', '100mb mlet'], in: ['other:unknown', '#c:empty', '#c:absent'] },
  ] })
  const game = { items: new Set(['other:known']), fluids: new Set(), tags: { 'tag:c:full': ['x:y'], 'tag:c:empty': [] } }
  assert.deepStrictEqual(pd.lint(g, game), [
    'pack:bad: item other:unknown is not declared in the data file or registered in the game',
    'pack:bad: item pack:typo is not declared in the data file or registered in the game',
    'pack:bad: fluid pack:mlet is not declared in the data file or registered in the game',
    'pack:bad: tag #c:empty has no members',
    'pack:bad: tag #c:absent has no members',
  ])
  // without the game's dumps only the data file's own namespace can be judged
  assert.deepStrictEqual(pd.lint(g), ['pack:bad: item pack:typo is not declared in the data file', 'pack:bad: fluid pack:mlet is not declared in the data file'])
})

test('same: key order does not count, array order and types do', () => {
  assert.ok(pd.same({ a: 1, b: [{ c: 2, d: 3 }] }, { b: [{ d: 3, c: 2 }], a: 1 }))
  assert.ok(!pd.same([1, 2], [2, 1]))
  assert.ok(!pd.same({ a: 1 }, { a: 1, b: undefined }))
  assert.ok(!pd.same({ a: 1 }, { a: '1' }))
  assert.ok(!pd.same({ count: 1, id: 'x' }, { id: 'x' }))
  assert.ok(!pd.same(null, {}))
})

test('compare finds every kind of difference', () => {
  const g = gen({ things: [{ kind: 'item', id: 'a', name: 'A', tags: ['+c:ingots/a'] }, { kind: 'block', id: 'b', name: 'B' }], recipes: [
    { id: 'same', kind: 'pressing', out: 'a', in: 'b' }, { id: 'changed', kind: 'cutting', out: 'a', in: 'b' }, { id: 'new', kind: 'pressing', out: 'b', in: 'a' },
  ] })
  const exported = {
    'pack:same': { results: [{ id: 'pack:a' }], ingredients: [{ item: 'pack:b' }], type: 'create:pressing', _recipe_type: 'create:pressing' },
    'pack:changed': { type: 'create:cutting', ingredients: [{ item: 'pack:b' }], processing_time: 50, results: [{ id: 'pack:a' }] },
    'pack:gone': { type: 'create:pressing', ingredients: [], results: [] },
  }
  const scripts = { things: [{ kind: 'item', id: 'pack:a', name: 'A' }, { kind: 'block', id: 'pack:b', name: 'Bee' }], tagAdds: ['item|c:ingots/a|pack:a', 'item|c:ingots|#c:ingots/a', 'item|c:extra|pack:a'] }
  const game = { items: new Set(['pack:a']), blocks: new Set(['pack:b']), fluids: new Set(), tags: { 'tag:c:ingots/a': ['pack:a'], 'tag:c:ingots': [] } }
  const [recipes, tags, names, dumps] = pd.compare(g, { exported, scripts, game })
  assert.deepStrictEqual(recipes.diffs.map((d) => d.split('\n')[0]), ['differs: pack:changed', 'in the game, not generated: pack:gone', 'generated, not in the game: pack:new'])
  assert.deepStrictEqual(tags.diffs, ['in the script, not generated: item|c:extra|pack:a'])
  assert.deepStrictEqual(names.diffs, ['in the script, not generated: block|pack:b|Bee', 'generated, not in the script: block|pack:b|B'])
  assert.deepStrictEqual(dumps.diffs.slice(0, 2), ['the game\'s #c:ingots [item] does not hold pack:a', 'block pack:b has no item in the game'])
  assert.ok(!pd.renderComparison([recipes, tags]).ok)
  // and an exact match is reported as one
  const clean = pd.compare(gen({ recipes: [{ id: 'same', kind: 'pressing', out: 'a', in: 'b' }] }), { exported: { 'pack:same': exported['pack:same'] } })
  assert.ok(pd.renderComparison(clean).ok)
})

test('runScript collects what a KubeJS script registers and tags', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pack-data-test-'))
  try {
    const file = path.join(dir, 's.js')
    fs.writeFileSync(file, [
      "StartupEvents.registry('item', e => { e.create('pack:a').displayName('A'); e.create('pack:b', 'kind').hardness(3).displayName('B').stoneSoundType() })",
      "ServerEvents.tags('item', e => { e.add('c:x', ['pack:a', 'pack:b']); e.add('c:y', '#c:x') })",
      "ServerEvents.recipes(e => { throw new Error('recipes are not run') })",
    ].join('\n'))
    const r = pd.runScript(file)
    assert.deepStrictEqual(r.things, [{ kind: 'item', id: 'pack:a', name: 'A' }, { kind: 'item', id: 'pack:b', name: 'B' }])
    assert.deepStrictEqual(r.tagAdds, ['item|c:x|pack:a', 'item|c:x|pack:b', 'item|c:y|#c:x'])
  } finally {
    fs.rmSync(dir, { recursive: true, force: true })
  }
})

test('the metals data file generates what the comparison was run on', () => {
  const g = pd.generate(JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'prototypes', 'recipe-pipeline', 'pack-data.json'), 'utf8')))
  assert.strictEqual(g.recipes.size, 105)
  assert.strictEqual(g.things.length, 69)
  assert.strictEqual(g.tags.size, 97)
  assert.ok([...g.recipes.keys()].every((id) => id.startsWith('faetouched:metals/')))
  assert.deepStrictEqual(pd.lint(g), [])
  const byType = {}
  for (const r of g.recipes.values()) byType[r.type] = (byType[r.type] ?? 0) + 1
  assert.deepStrictEqual(byType, { 'kubejs:shaped': 27, 'kubejs:shapeless': 27, 'create:pressing': 5, 'minecraft:smelting': 16, 'minecraft:blasting': 17, 'create:cutting': 1, 'create:crushing': 5, 'create:mixing': 7 })
})

console.log(`pack-data tests passed (${count})`)
