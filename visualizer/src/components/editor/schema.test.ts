// The shared editor pieces' logic, against the suite's own schemas and files.
//   node --test src/components/editor/*.test.ts        (from visualizer/; needs no node_modules)
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import { formOf, inWords, locate, nearest, shapeAt, startValue, unsupported, validate, type SchemaFiles } from './schema.ts'
import { parseJsonText } from './json-text.ts'
import type { Json, JsonObject, Path } from './pointer.ts'

const root = fileURLToPath(new URL('../../../../', import.meta.url))
const suite = join(root, 'suite')
const mods = readdirSync(suite).filter((m) => existsSync(join(suite, m, 'schemas')))

const files: SchemaFiles = {}
for (const mod of mods)
  for (const f of readdirSync(join(suite, mod, 'schemas'), { recursive: true, encoding: 'utf8' }))
    if (f.endsWith('.schema.json')) files[`${mod}/schemas/${f.replaceAll('\\', '/')}`] = parseJsonText(readFileSync(join(suite, mod, 'schemas', f), 'utf8')) as JsonObject

interface Kinds {
  kinds: Record<string, { schema: string; pack: string; match?: string }>
  rules?: string
}
const kindsOf = new Map(mods.filter((m) => existsSync(join(suite, m, 'schemas/kinds.json'))).map((m) => [m, JSON.parse(readFileSync(join(suite, m, 'schemas/kinds.json'), 'utf8')) as Kinds]))
const schemaOfKind = (kind: string): string | undefined => {
  for (const [mod, k] of kindsOf) if (k.kinds[kind]) return `${mod}/schemas/${k.kinds[kind].schema}`
}

const jsonFiles = (dir: string): string[] => (existsSync(dir) ? readdirSync(dir, { recursive: true, encoding: 'utf8' }).filter((f) => f.endsWith('.json')) : [])

/** `$.conditions[0].by`, as the fixtures write a place, against a path of ours. */
const dollar = (path: Path): string => '$' + path.map((s) => (typeof s === 'number' ? `[${s}]` : `.${s}`)).join('')

test('no schema in the suite uses a keyword this checker does not know', () => {
  assert.ok(Object.keys(files).length > 40, 'the schemas were found')
  assert.deepEqual(unsupported(files), [])
  assert.deepEqual(unsupported({ 'a.json': { type: 'string', format: 'date' } }), ['a.json#: format'])
  assert.match(unsupported({ 'a.json': { $ref: '#/$defs/gone' } })[0]!, /has nothing at/)
})

test('every data file the suite checks on GitHub is taken', () => {
  let count = 0
  for (const [mod, k] of kindsOf)
    for (const [kind, spec] of Object.entries(k.kinds))
      for (const name of jsonFiles(join(root, spec.pack))) {
        if (spec.match && !name.endsWith(spec.match)) continue
        const value = parseJsonText(readFileSync(join(root, spec.pack, name), 'utf8'))
        assert.deepEqual(validate(files, locate(files, `${mod}/schemas/${spec.schema}`), value), [], `${kind} ${name}`)
        count++
      }
  assert.ok(count > 150, `only ${count} files were checked`)
})

test('every broken sample of the suite is refused, at the place the sample names', () => {
  const dir = join(root, 'tools/suite-schema-fixtures')
  let count = 0
  for (const manifest of readdirSync(dir).filter((f) => /^manifest.*\.json$/.test(f))) {
    const { fixtures } = JSON.parse(readFileSync(join(dir, manifest), 'utf8')) as { fixtures: { file: string; kind: string; schema?: string; pointer?: string; path: string; expect: string }[] }
    for (const f of fixtures) {
      const schema = f.kind === 'rule' ? `${f.schema}/schemas/${kindsOf.get(f.schema!)!.rules}` : schemaOfKind(f.kind)
      assert.ok(schema, `${manifest}: ${f.kind}`)
      const problems = validate(files, locate(files, schema, f.pointer?.slice(1) ?? ''), parseJsonText(readFileSync(join(dir, f.file), 'utf8')))
      // An editor names the missing or unwanted field itself, so a place inside the sample's counts too.
      const at = f.path.replace(/\.<key:(.*)>$/, '.$1')
      assert.ok(
        problems.some((p) => dollar(p.path).startsWith(at) || at.startsWith(dollar(p.path))),
        `${f.file} (${f.expect}) at ${f.path}: ${JSON.stringify(problems)}`,
      )
      count++
    }
  }
  assert.ok(count > 150, `only ${count} samples were checked`)
})

/** The messages for a value against one of Cantrip's schemas, each with its place. */
const said = (schema: string, value: Json): string[] => validate(files, locate(files, `cantrip/schemas/${schema}.schema.json`), value).map((p) => `${dollar(p.path)} ${p.message}`)

test('problems are said in plain words at the field', () => {
  const spell = { format: 1, tags: [], recharge: 'a:b', cast: { piece: 'cantrip:bolt' } }
  assert.deepEqual(said('spell', spell), [])
  assert.deepEqual(said('spell', { ...spell, level: 101 }), ['$.level Must be from 0 to 100; this is 101.'])
  assert.deepEqual(said('spell', { ...spell, level: 1.5 }), ['$.level Needs a whole number (from 0 to 100), not 1.5.'])
  assert.deepEqual(said('spell', { ...spell, stats: { damage: '6' } }), ['$.stats.damage Needs a number, not text.'])
  assert.deepEqual(said('spell', { ...spell, chanel: 'windup' }), ['$.chanel “chanel” isn\'t a field here; did you mean “channel”?'])
  assert.deepEqual(said('spell', { ...spell, channel: 'long' }), ["$.channel “long” isn't one of the choices: windup, stream."])
  assert.match(said('spell', { ...spell, gem: 'Ruby Gem' })[0]!, /“Ruby Gem” isn't a full ID such as minecraft:diamond/)
  assert.deepEqual(said('spell', { format: 1, tags: [], recharge: 'a:b' } as Json), ['$.cast Needs a value.'])
  assert.deepEqual(said('gem', { format: 1, raw: [], cut: 'a:b' }), ['$.raw Needs at least 1 entry.', '$.colour Needs a value (here, or as “color”).'])
  assert.match(said('gem', { format: 1, raw: ['a:b'], cut: 'a:b', colour: '#112233', color: '#112233' })[0]!, /keep one of “colour” or “color”/)
  assert.deepEqual(said('frame', { format: 1, pattern: 'a:b', bonuses: [{ scope: 'tag', stat: 'damage', percent: 10 }] }), ['$.bonuses[0].tag Needs a value.'])
  assert.deepEqual(said('frame', { format: 1, pattern: 'a:b', bonuses: [{ scope: 'global', tag: 'a:b', stat: 'damage', percent: 10 }] }), ['$.bonuses[0].tag Has no place with the other choices here: take it out.'])
  assert.deepEqual(said('recharge', { format: 1, rest: 'some' }), ['$.rest Needs “all” or “none” or a whole number (0 or more).'])
})

test('a shape gathers what the schemas say about one place', () => {
  const spell = shapeAt(files, [locate(files, 'cantrip/schemas/spell.schema.json')], undefined)
  assert.equal([...spell.fields.keys()][0], 'format')
  assert.deepEqual([...spell.required], ['format', 'tags', 'recharge', 'cast'])
  const level = shapeAt(files, spell.fields.get('level')!, 3)
  assert.deepEqual([level.types, level.range?.min, level.range?.max, level.fallback], [['integer'], 0, 100, '1'])
  const cast = shapeAt(files, spell.fields.get('cast')!, undefined)
  assert.ok(cast.defs.includes('pieceCall'))
  // Two schemas speak of a frame bonus's scope; the narrower one counts.
  const frame = shapeAt(files, [locate(files, 'cantrip/schemas/frame.schema.json')], undefined)
  const bonus = shapeAt(files, shapeAt(files, frame.fields.get('bonuses')!, undefined).items!, { scope: 'tag' })
  assert.deepEqual(shapeAt(files, bonus.fields.get('scope')!, undefined).choices?.toSorted(), ['global', 'tag'])
  assert.ok(bonus.required.has('tag'), 'the `if` that holds adds its own needs')
  assert.deepEqual([...bonus.banned], ['spell'], 'and what it shuts out')
  // A pattern that only lists words is a list of choices.
  const source = shapeAt(files, [locate(files, 'cantrip/schemas/curio_source.schema.json')], undefined)
  assert.equal(shapeAt(files, source.fields.get('on')!, undefined).choices?.[0], 'cast')
})

test('a new value starts with what must be there', () => {
  assert.deepEqual(startValue(files, [locate(files, 'cantrip/schemas/enchantment.schema.json')]), { format: 1, break_effect: [{ piece: '' }] })
  const rest = shapeAt(files, shapeAt(files, [locate(files, 'cantrip/schemas/recharge.schema.json')], undefined).fields.get('rest')!, undefined)
  assert.equal(formOf(files, rest.forms!, 'all'), 0)
  assert.equal(formOf(files, rest.forms!, 3), 1)
  assert.equal(formOf(files, rest.forms!, -3), 1)
  assert.equal(inWords(files, rest.forms![1]!), 'a whole number (0 or more)')
})

test('a near miss is named, a far one is not', () => {
  assert.equal(nearest('chanel', ['channel', 'cast']), 'channel')
  assert.equal(nearest('zzz', ['channel', 'cast']), undefined)
  assert.equal(relative(root, suite), 'suite')
})
