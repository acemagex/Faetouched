// The shared editor pieces' logic, against the suite's own schemas and files.
//   node --test src/components/editor/*.test.ts        (from visualizer/; needs no node_modules)
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import { formOf, inWords, locate, nearest, patternChoices, shapeAt, startForm, startValue, unsupported, validate, type SchemaFiles } from './schema.ts'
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
  kinds: Record<string, { schema: string; pack: string | string[]; match?: string }>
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
      for (const [pack, name] of [spec.pack].flat().flatMap((p) => jsonFiles(join(root, p)).map((n) => [p, n] as const))) {
        if (spec.match && !name.endsWith(spec.match)) continue
        const value = parseJsonText(readFileSync(join(root, pack, name), 'utf8'))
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

/** A schema of the test's own, in the suite's ways: a mod may change its schemas without breaking the words here. */
const sample: SchemaFiles = {
  'mod/schemas/thing.schema.json': {
    type: 'object',
    required: ['format', 'item', 'parts'],
    additionalProperties: false,
    properties: {
      format: { const: 1 },
      item: { $ref: 'shared.schema.json#/$defs/id' },
      parts: { type: 'array', minItems: 1, items: { type: 'string', not: { enum: ['zone'], description: 'A pulse may hold no zone.' } } },
      level: { type: 'integer', minimum: 0, maximum: 100, description: 'How strong it is (default 1).' },
      channel: { enum: ['windup', 'stream'] },
      on: { type: 'string', pattern: '^(mod:)?(cast|hit)$' },
      stats: { type: 'object', additionalProperties: { type: 'number' } },
      rest: { anyOf: [{ enum: ['all', 'none'] }, { type: 'integer', minimum: 0 }] },
      bonuses: { type: 'array', items: { allOf: [{ $ref: 'shared.schema.json#/$defs/bonus' }, { properties: { scope: { enum: ['tag', 'global'] } } }] } },
      colour: { type: 'string', pattern: '^#[0-9A-Fa-f]{6}$' },
      color: { type: 'string', pattern: '^#[0-9A-Fa-f]{6}$' },
    },
    oneOf: [{ required: ['colour'] }, { required: ['color'] }],
  },
  'mod/schemas/shared.schema.json': {
    $defs: {
      id: { type: 'string', pattern: '^[a-z0-9_.-]+:[a-z0-9_./-]+$', description: 'An ID.' },
      bonus: {
        type: 'object',
        required: ['scope'],
        additionalProperties: false,
        properties: { scope: { enum: ['spell', 'tag', 'global'] }, spell: { $ref: '#/$defs/id' }, tag: { $ref: '#/$defs/id' } },
        allOf: [
          { if: { properties: { scope: { const: 'tag' } }, required: ['scope'] }, then: { required: ['tag'], not: { required: ['spell'] } } },
          { if: { properties: { scope: { const: 'global' } }, required: ['scope'] }, then: { not: { anyOf: [{ required: ['spell'] }, { required: ['tag'] }] } } },
        ],
      },
    },
  },
}
const thing = locate(sample, 'mod/schemas/thing.schema.json')
const good: JsonObject = { format: 1, item: 'a:b', parts: ['bolt'], colour: '#112233' }
const said = (more: JsonObject): string[] => validate(sample, thing, { ...good, ...more }).map((p) => `${dollar(p.path)} ${p.message}`)

test('problems are said in plain words at the field', () => {
  assert.deepEqual(said({}), [])
  assert.deepEqual(said({ level: 101 }), ['$.level Must be from 0 to 100; this is 101.'])
  assert.deepEqual(said({ level: 1.5 }), ['$.level Needs a whole number (from 0 to 100), not 1.5.'])
  assert.deepEqual(said({ stats: { damage: '6' } }), ['$.stats.damage Needs a number, not text.'])
  assert.deepEqual(said({ chanel: 'windup' }), ['$.chanel “chanel” isn\'t a field here; did you mean “channel”?'])
  assert.deepEqual(said({ channel: 'long' }), ["$.channel “long” isn't one of the choices: windup, stream."])
  assert.deepEqual(said({ on: 'moved' }), ["$.on “moved” isn't one of cast, hit."])
  assert.match(said({ item: 'Ruby Gem' })[0]!, /“Ruby Gem” isn't a full ID such as minecraft:diamond/)
  const { item: _, ...noItem } = good
  assert.deepEqual(validate(sample, thing, noItem).map((p) => `${dollar(p.path)} ${p.message}`), ['$.item Needs a value.'])
  const { colour: __, ...noColour } = good
  assert.deepEqual(validate(sample, thing, { ...noColour, parts: [] }).map((p) => `${dollar(p.path)} ${p.message}`), ['$.parts Needs at least 1 entry.', '$.colour Needs a value (here, or as “color”).'])
  assert.match(said({ color: '#112233' })[0]!, /keep one of “colour” or “color”/)
  assert.deepEqual(said({ bonuses: [{ scope: 'tag' }] }), ['$.bonuses[0].tag Needs a value.'])
  assert.deepEqual(said({ bonuses: [{ scope: 'global', tag: 'a:b' }] }), ['$.bonuses[0].tag Has no place with the other choices here: take it out.'])
  assert.deepEqual(said({ rest: 'some' }), ['$.rest Needs “all” or “none” or a whole number (0 or more).'])
  assert.deepEqual(said({ parts: ['zone'] }), ['$.parts[0] “zone” is not allowed here. A pulse may hold no zone.'])
})

test('for the check on GitHub, a problem stands where the schema says it, under its keyword', () => {
  const at = (files: SchemaFiles, value: Json) => validate(files, locate(files, Object.keys(files)[0]!), value, { places: 'schema' }).map((p) => `${dollar(p.path)} ${p.rule}`)
  const { item: _, colour: __, ...less } = good
  assert.deepEqual(at(sample, less), ['$ required', '$ oneOf'])
  assert.deepEqual(at(sample, { ...good, color: '#112233' }), ['$ oneOf'])
  assert.deepEqual(at(sample, { ...good, rest: 'some', chanel: 1 }), ['$.rest anyOf', '$.chanel additionalProperties'])
  assert.deepEqual(at(sample, { ...good, bonuses: [{ scope: 'global', tag: 'a:b' }] }), ['$.bonuses[0] not'])
  const other: SchemaFiles = {
    'a.json': {
      dependentRequired: { a: ['b'] },
      propertyNames: { pattern: '^[a-z]+$' },
      properties: { a: { contains: { type: 'string' }, maxContains: 1 }, c: { contains: { const: 1 }, minContains: 2 } },
    },
  }
  assert.deepEqual(at(other, { a: ['x'], b: 1, c: [1, 1] }), [])
  assert.deepEqual(at(other, { a: [1], c: [1], 'B-': 0 }), ['$ dependentRequired', '$.<key:B-> pattern', '$.a contains', '$.c minContains'])
  assert.deepEqual(at(other, { a: ['x', 'y'], b: 1 }), ['$.a maxContains'])
  const [none] = validate(sample, thing, { ...good, rest: -1 }, { places: 'schema' })
  assert.equal(none!.message, 'Fits no form of several. /rest: Must be 0 or more; this is -1.', 'and still says what the nearest form lacks')
})

test('a shape gathers what the schemas say about one place', () => {
  const shape = shapeAt(sample, [thing], undefined)
  assert.deepEqual([...shape.fields.keys()].slice(0, 3), ['format', 'item', 'parts'])
  assert.deepEqual([...shape.required], ['format', 'item', 'parts'])
  const level = shapeAt(sample, shape.fields.get('level')!, 3)
  assert.deepEqual([level.types, level.range?.min, level.range?.max, level.fallback], [['integer'], 0, 100, '1'])
  assert.ok(shapeAt(sample, shape.fields.get('item')!, undefined).defs.includes('id'))
  // Two schemas speak of a bonus's scope; only what both allow is a choice.
  const bonus = shapeAt(sample, shapeAt(sample, shape.fields.get('bonuses')!, undefined).items!, { scope: 'tag' })
  assert.deepEqual(shapeAt(sample, bonus.fields.get('scope')!, undefined).choices?.toSorted(), ['global', 'tag'])
  assert.ok(bonus.required.has('tag'), 'the `if` that holds adds its own needs')
  assert.deepEqual([...bonus.banned], ['spell'], 'and what it shuts out')
  // A pattern that only lists words is a list of choices.
  assert.deepEqual(shapeAt(sample, shape.fields.get('on')!, undefined).choices, ['cast', 'hit'])
  assert.deepEqual(patternChoices('^(mod:)?(cast|hit)$', 'mod:hit'), ['mod:cast', 'mod:hit'], 'as the value is written')
})

test('a new value starts with what must be there', () => {
  assert.deepEqual(startValue(sample, [thing]), { format: 1, item: '', parts: [''] })
  const rest = shapeAt(sample, shapeAt(sample, [thing], undefined).fields.get('rest')!, undefined)
  assert.equal(formOf(sample, rest.forms!, 'all'), 0)
  assert.equal(formOf(sample, rest.forms!, 3), 1)
  assert.equal(formOf(sample, rest.forms!, -3), 1)
  assert.equal(inWords(sample, rest.forms![1]!), 'a whole number (0 or more)')
  // A number's box, emptied or half typed, does not turn into another form under the cursor.
  assert.deepEqual(['', '3x'].map((v) => formOf(sample, rest.forms!, v, 1)), [1, 1])
  assert.equal(formOf(sample, rest.forms!, 'all', 1), 0, 'but a value that is another form is that form')
})

test('each form that is chosen starts as itself, though another would take its first value', () => {
  const heddle = 'heddle/schemas/rule.schema.json'
  const forms = [{ type: 'number' }, { $ref: '#/$defs/quantity' }].map((schema, i) => ({ file: heddle, at: `/x/${i}`, schema }))
  assert.equal(formOf(files, forms, startValue(files, [forms[1]!])), 0, 'a rule may be a plain number, so its own start is one')
  assert.deepEqual(forms.map((_, i) => formOf(files, forms, startForm(files, forms, i))), [0, 1])
})

test('a near miss is named, a far one is not', () => {
  assert.equal(nearest('chanel', ['channel', 'cast']), 'channel')
  assert.equal(nearest('zzz', ['channel', 'cast']), undefined)
  assert.equal(relative(root, suite), 'suite')
})
