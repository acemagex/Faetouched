// Trellis's rules stand here a second time, in TypeScript, and copies drift. This holds the two together: it plays the
// cases the mod's own code recorded (suite/trellis/src/test/resources/preview/, written and guarded by the mod's tests:
// Recorded.java) and fails at the first line where the browser's copy comes to another. It proves itself too: it breaks
// a copy of the rules in each way of breaches.ts, and the cases must catch every one.
//
// When it fails, the mod's rules have changed: make rules.ts, readers.ts or looks.ts follow (each names its Java twin).
//   node tools/test-editors.js        (from the repository's root; needs no node_modules)
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { BREACHES, type Module } from './breaches.ts'
import type * as Looks from './looks.ts'
import type * as Readers from './readers.ts'
import type * as Rules from './rules.ts'
import type { Files, Json, JsonObject } from './readers.ts'

const { tempDir } = createRequire(import.meta.url)('../../../tools/temp.js') as { tempDir(prefix: string): string }

const HERE = fileURLToPath(new URL('.', import.meta.url))
const TRELLIS = fileURLToPath(new URL('../../../suite/trellis/', import.meta.url))
const CASES = join(TRELLIS, 'src/test/resources/preview')
const DATA = join(TRELLIS, 'src/main/resources/data/trellis_test/trellis')
const NS = 'trellis_test:'
const KINDS: Record<string, keyof Files> = { species: 'species', pairs: 'pairs', pest: 'pests', weed: 'weeds', tier: 'tiers', settings: 'settings' }
const MODULES: readonly Module[] = ['rules', 'readers', 'looks']

interface Copy {
  rules: typeof Rules
  readers: typeof Readers
  looks: typeof Looks
}
const load = async (folder: string): Promise<Copy> => {
  const [rules, readers, looks] = await Promise.all(MODULES.map((m) => import(pathToFileURL(join(folder, `${m}.ts`)).href)))
  return { rules, readers, looks } as Copy
}

type At = [x: number, z: number]
interface Case {
  name: string
  expect?: string[] | Record<string, string[]>
  // a case's data, over the starting files of the mod
  drop?: string[]
  files?: Record<string, Json>
  change?: Record<string, JsonObject>
  items?: string[]
}
interface Step {
  tick: number
  do: 'plant' | 'water' | 'cut' | 'harvest' | 'brush' | 'pest'
  at: At
  species?: string
  round?: number
  with?: At
  type?: string
}
interface Garden extends Case {
  board: At
  tier: number
  seed: number
  weeds?: boolean
  mana?: number
  rings?: At[]
  stand?: { at: At; weed: string }[]
  steps: Step[]
  ticks: number
  sample: number
}
interface Look extends Case {
  ask: 'plant' | 'weed' | 'colours' | 'name'
  id?: string
  model?: string
  place?: number
  places?: number
  has?: string[]
}

// ---- a case's data, as Recorded.read makes it

const json = (file: string) => JSON.parse(readFileSync(file, 'utf8')) as Json

let starting: string | null = null // read from disk once: the breaches play thousands of cases
/** The mod's starting files, a copy of its own for each caller, since a case changes them. */
export function startingFiles(): Files {
  if (starting === null) {
    const files: Files = { species: {}, pairs: {}, pests: {}, weeds: {}, tiers: {}, settings: {} }
    for (const [folder, kind] of Object.entries(KINDS))
      for (const f of readdirSync(join(DATA, folder)).sort()) files[kind][NS + f.slice(0, -5)] = json(join(DATA, folder, f))
    starting = JSON.stringify(files)
  }
  return JSON.parse(starting) as Files
}

function read(copy: Copy, c: Case) {
  const files = startingFiles()
  const at = (key: string): [Record<string, Json>, string] => [files[KINDS[key.split('/')[0]]], NS + key.slice(key.indexOf('/') + 1)]
  for (const d of c.drop ?? []) {
    const [file, key] = d.split('.')
    const [kind, id] = at(file)
    if (key === undefined) delete kind[id]
    else delete (kind[id] as JsonObject)[key]
  }
  for (const [key, whole] of Object.entries(c.files ?? {})) {
    const [kind, id] = at(key)
    kind[id] = whole
  }
  for (const [key, set] of Object.entries(c.change ?? {})) {
    const [kind, id] = at(key)
    Object.assign(kind[id] as JsonObject, set)
  }
  return copy.readers.read(files, c.items && ((i) => c.items!.includes(i)))
}

// ---- the three subjects, each line as the mod's tests write it

/** A number as Recorded.number writes it: the shortest digits, and never with an exponent. */
function plain(v: number): string {
  const m = /^(-?)(\d)(?:\.(\d+))?e-(\d+)$/.exec(String(v))
  return m ? `${m[1]}0.${'0'.repeat(Number(m[4]) - 1)}${m[2]}${m[3] ?? ''}` : String(v)
}

/** One garden: PreviewGardensTest.Played, step for step. */
function playGarden(copy: Copy, c: Garden): string[] {
  const { rules } = copy
  const { data } = read(copy, c)
  const [width, depth] = c.board
  const tier = data.tiers.get(c.tier)!
  const none = new Map<string, number>()
  const s = new rules.GardenSession({ data, width, depth, seed: BigInt(c.seed), tier: { ...tier, pests: none, weeds: c.weeds !== false ? tier.weeds : none } })
  if (c.mana !== undefined) s.mana = c.mana
  const index = ([x, z]: At) => z * width + x
  const name = (i: number) => `${i % width},${Math.floor(i / width)}`
  for (const r of c.rings ?? []) s.cells[index(r)].ring = true
  for (const w of c.stand ?? []) s.newWeed(index(w.at), NS + w.weed)
  s.cells.forEach((_, i) => s.sync(i))
  const lines: string[] = []
  const line = (what: string) => void lines.push(`${s.tick}: ${what}`)
  s.watcher = { place: (i) => line(`${name(i)} is ${s.state(i)}`), won: (species) => line(`won ${species.join(' ')}`) }

  const step = (st: Step) => {
    const i = index(st.at)
    if (st.do === 'pest') {
      s.pestEats(NS + st.type, i)
      return line(`a pest at ${name(i)}`)
    }
    const act = {
      plant: () => {
        const round = st.round ?? 0
        s.give({ species: NS + st.species, bred: round > 0, round }, 1)
        return s.plant(i, NS + st.species, round > 0)
      },
      water: () => s.use('watering_can', i),
      cut: () => s.use('scythe', i),
      harvest: () => s.use('fist', i),
      brush: () => s.brush(i, index(st.with!)),
    }[st.do]
    line(`${st.do} ${name(i)}: ${act() ?? 'done'}`)
  }
  const sample = () => {
    const order = (h: (typeof s.hand)[number]) => `${h.seed.species} ${h.seed.bred ? 1 : 0} ${String(h.seed.round).padStart(3)}`
    const hand = [...s.hand].sort((a, b) => (order(a) < order(b) ? -1 : 1)).map((h) => ` ${h.seed.species}${h.seed.bred ? `*${h.seed.round}` : ''} x${h.count}`)
    line(`mana ${plain(s.mana)} shown ${rules.shownMana(s.mana)}, can ${s.available(rules.CAN)}, scythe ${s.available(rules.SCYTHE)}, weeds due ${plain(s.weedAcc)}, hand${hand.join('')}`)
    s.cells.forEach((cell, i) => {
      if (cell.weed) line(`  ${name(i)} spreads at ${cell.weed.next}`)
      const p = cell.plant
      if (p) line(`  ${name(i)} grown ${p.prog} water ${p.water} dry ${p.dryTicks} pollination ${p.poll ? p.poll.left : 0}`)
    })
    const meals = s.pests.flatMap((p) => (p.eating === null ? [] : [` ${name(p.eating)} ${plain(p.meal)}`]))
    if (meals.length) line(`  meals${meals.join('')}`)
  }

  let next = 0
  for (;;) {
    for (; next < c.steps.length && c.steps[next].tick === s.tick; next++) step(c.steps[next])
    if (s.tick >= c.ticks || s.over) break
    if (s.tick > 0 && s.tick % c.sample === 0) sample()
    s.step()
  }
  sample()
  line(`random ${s.rng.state}`)
  return lines
}

function playReaders(copy: Copy, c: Case) {
  const { refused, warnings } = read(copy, c)
  return { refused, warnings }
}

function playLooks({ looks }: Copy, c: Look): string[] {
  const has = (m: string) => (c.has ?? []).includes(m)
  const hex = (n: number) => (n >>> 0).toString(16)
  const line = (l: Looks.Look) => `${l.model}${l.standIn ? ' stand-in' : ''}${l.withered ? ' withered' : ''} ${hex(l.leaf)} ${hex(l.head)}`
  const [id, model, place] = [c.id ?? '', c.model ?? '', c.place ?? 0]
  if (c.ask === 'plant') return [0, 1, 2, 3].flatMap((stage) => [false, true].map((dry) => line(looks.plantLook(has, id, model, place, stage, dry))))
  if (c.ask === 'weed') return [1, 2, 3, 4].map((health) => line(looks.weedLook(has, id, model, place, health)))
  if (c.ask === 'name') return [`${looks.nameKey(id)} = ${looks.spelled(id)}`]
  return Array.from({ length: c.places! + 1 }, (_, k) => k - 1).map((p) => [p, ...[looks.leafColour(p), looks.headColour(p), looks.aloneColour(p), looks.witheredColour(looks.headColour(p))].map(hex)].join(' '))
}

const PLAY = {
  garden: (copy: Copy, c: Case) => playGarden(copy, c as Garden),
  readers: playReaders,
  looks: (copy: Copy, c: Case) => playLooks(copy, c as Look),
}
type Subject = keyof typeof PLAY
const SUBJECTS = Object.keys(PLAY) as Subject[]
const RECORDED = Object.fromEntries(SUBJECTS.map((s) => [s, (json(join(CASES, `${s}.json`)) as unknown as { cases: Case[] }).cases])) as Record<Subject, Case[]>

/** The first line where the two part, in words, or null. */
function parted(mod: Case['expect'], browser: string[] | Record<string, string[]>, where = ''): string | null {
  if (mod === undefined) return 'nothing is recorded yet: run the mod\'s tests with -PtrellisRecord'
  if (!Array.isArray(mod) || !Array.isArray(browser)) {
    for (const key of ['refused', 'warnings']) {
      const at = parted((mod as Record<string, string[]>)[key], (browser as Record<string, string[]>)[key], `${key}, `)
      if (at) return at
    }
    return null
  }
  for (let i = 0; i < Math.max(mod.length, browser.length); i++)
    if (mod[i] !== browser[i]) return `${where}line ${i + 1}\n  the mod:     ${mod[i] ?? '(nothing more)'}\n  the browser: ${browser[i] ?? '(nothing more)'}`
  return null
}

const ours = await load(HERE)
for (const subject of SUBJECTS) {
  test(`${subject}: browser and mod come to the same`, () => {
    assert.ok(RECORDED[subject].length >= 20, 'the cases were found')
    const wrong = RECORDED[subject].flatMap((c) => {
      const at = parted(c.expect, PLAY[subject](ours, c))
      return at ? [`"${c.name}", ${at}`] : []
    })
    assert.equal(wrong.length, 0, `${wrong.length} of ${RECORDED[subject].length} cases:\n${wrong.slice(0, 5).join('\n')}`)
  })
}

// Every case, the shortest first: one that catches a breach ends the search, and a long garden takes much longer to play.
const QUICKEST = SUBJECTS.flatMap((s) => RECORDED[s].map((c) => ({ s, c, ticks: (c as Garden).ticks ?? 0 }))).sort((a, b) => a.ticks - b.ticks)

test('the recorded cases catch every way to get a rule wrong', async () => {
  const caught = (copy: Copy) =>
    QUICKEST.some(({ s, c }) => {
      try {
        return parted(c.expect, PLAY[s](copy, c)) !== null
      } catch {
        return true
      }
    })
  assert.equal(caught(ours), false, 'the rules as they are break nothing')
  const text = Object.fromEntries(MODULES.map((m) => [m, readFileSync(join(HERE, `${m}.ts`), 'utf8').replaceAll('\r\n', '\n')])) as Record<Module, string>
  const folder = tempDir('garden-editor-')
  try {
    const missed: string[] = []
    for (const [i, [what, file, from, to]] of BREACHES.entries()) {
      const parts = text[file].split(from)
      assert.equal(parts.length, 2, `the breach "${what}" looks for text that stands ${parts.length - 1} times in ${file}.ts, not once: mend breaches.ts`)
      const copy = join(folder, String(i))
      mkdirSync(copy)
      for (const m of MODULES) writeFileSync(join(copy, `${m}.ts`), m === file ? parts.join(to) : text[m])
      if (!caught(await load(copy))) missed.push(what)
    }
    assert.deepEqual(missed, [], `no recorded case covers these rules, so the browser could have them wrong: add a case for each to ${CASES}`)
  } finally {
    rmSync(folder, { recursive: true, force: true })
  }
})

test('what a plant leaves by hand is still what its block says', () => {
  // it is written into the block (TileBlocks.Plant.getDrops), which no plain test can run: these lines are rules.ts' `leaves`
  const file = join(TRELLIS, 'src/main/java/dev/acemagex/trellis/core/world/TileBlocks.java')
  assert.ok(existsSync(file), `${file} has moved: find where a plant's drops are now`)
  const block = readFileSync(file, 'utf8')
  for (const line of ['if (s.getValue(STAGE) < 3) return List.of(SeedItem.of(t.id(), 1));', 'out.add(SeedItem.of(t.id(), 2));', 'TrellisData.get().species(t.id()).map(Species::produce)'])
    assert.ok(block.includes(line), `TileBlocks.java no longer says "${line}": see that \`leaves\` in rules.ts is still what a plant leaves, then change this line`)
})
