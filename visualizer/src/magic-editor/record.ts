// Writes what the editor says and makes for Cantrip's own tests to check:
//
//   node visualizer/src/magic-editor/record.ts
//
// into suite/cantrip/src/test/resources/editor/:
//   verdicts.json  the slice with one thing changed each time, and whether the editor lets it stand
//   staves.json    staves, and what the bench makes of them
//   made/          the files of a gem, a spell and all a staff needs, made and saved with the editor, and that staff
// Cantrip's EditorVerdictsTest, EditorStavesTest and EditorFilesTest ask the mod's own code the same, and record.test.ts
// fails when what stands there is no longer what the editor says. So run this after any change to Cantrip's schemas or to
// the editor's rules, then Cantrip's tests.
import { cpSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { startHistory } from '../components/editor/history.ts'
import { isObject, setAt, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { alterations, record } from './altered.ts'
import { emptyStaff, FACES, outcomeOf, type Staff } from './bench.ts'
import type { Kind, World } from './data.ts'
import { dataFiles, readDisk, readSchemas, saveToDisk } from './disk.ts'
import { add, draftOf, put, startWork, type Work } from './drafts.ts'
import { emptyFile } from './notes.ts'
import { keyOf, readWorld } from './rules.ts'
import { componentOf } from './staff.ts'
import { changesOf, filesOf, LANG_FILE, PACK_DATA, worldOf, type DiskState } from './state.ts'
import { listsOf } from './tree.ts'

const { tempDir } = createRequire(import.meta.url)('../../../tools/temp.js') as { tempDir(prefix: string): string }

export const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '../../..')
export const RECORDED = 'suite/cantrip/src/test/resources/editor'
const SLICE = 'suite/cantrip/src/main/resources/cantrip_slice/data'

/** Cantrip's slice, in a game that has everything of the namespace minecraft and nothing else, as in Cantrip's TestEnv. */
export function sliceWorld(root = ROOT): World {
  const own = readDisk(root).files.filter((f) => f.own)
  return {
    schemas: readSchemas(root),
    files: filesOf({ files: [...own, ...dataFiles(root, SLICE, false)] } as DiskState),
    has: (what, id) => (id.startsWith('minecraft:') ? true : what.endsWith('_tag') ? undefined : false),
  }
}

// ---------- Staves ----------

/** Numbers that round, sink below a floor or meet a stat that is not there: the slice's own are all tidy. */
const AWKWARD: [Kind, string, Json][] = [
  ['spell', 'cantrip_test:odd', { format: 1, gem: 'cantrip_test:j1', tags: ['cantrip:projectile', 'cantrip:fire', 'cantrip_test:sorcery'], damage_types: ['cantrip:fire'], stats: { damage: 7.335, radius: 1.005, range: 0.29, 'cantrip:num_projectiles': 1, max_charges: 3 }, recharge: 'cantrip_test:workhorse', cast: { piece: 'bolt', on_hit: [{ piece: 'damage' }] } }],
  ['pair', 'cantrip_test:l1_odd', { format: 1, spell: 'cantrip_test:odd', glyph: 'cantrip_test:l1', stats: { damage: { percent: -33.335, flat: 0.005 }, max_charges: { flat: -9 }, duration: { percent: 50, flat: 10.5 }, cast_time: { flat: 20 }, recovery: { percent: 25 } } }],
  // One stat and one list, each written in both its ways: the last holds.
  ['pair', 'cantrip_test:l2_odd', { format: 1, spell: 'cantrip_test:odd', glyph: 'cantrip_test:l2', stats: { 'cantrip:damage': { flat: 5 }, radius: { flat: 1 }, damage: { flat: 2 } }, add_children: { 'cast|on_hit': [{ piece: 'damage', amount: 1 }], on_hit: [{ piece: 'damage', amount: 2 }] } }],
  ['frame', 'cantrip_test:odd', { format: 1, pattern: 'cantrip_test:stave_1', bonuses: [{ scope: 'global', stat: 'damage', percent: 33.33 }, { scope: 'global', stat: 'cantrip:radius', percent: -250 }, { scope: 'tag', tag: 'cantrip_test:sorcery', stat: 'cantrip:range', percent: 0.1, flat: 0.005 }, { scope: 'global', stat: 'cantrip:num_projectiles', percent: 1 }], resistances: { 'cantrip:fire': 5 } }],
  ['wood', 'cantrip_test:odd', { format: 1, logs: ['minecraft:cherry_log'], bonuses: [{ scope: 'tag', tag: 'cantrip:fire', stat: 'cantrip:damage', flat: 1.115 }, { scope: 'global', stat: 'cantrip:duration', percent: 12.5 }], resistances: { 'cantrip:fire': -15, 'cantrip:ice': 20 } }],
]

/** Every spell with every glyph and with none, over every frame and wood there is. */
function stavesOver(world: World): Staff[] {
  const ids = (k: Kind) => [...world.files.get(k)!.keys()].filter((id) => id.startsWith('cantrip_test:')).toSorted()
  const [spells, glyphs] = [ids('spell'), [undefined, ...ids('glyph')]]
  const [frames, woods, enchantments] = [[undefined, ...ids('frame')], [undefined, ...ids('wood')], [undefined, ...ids('enchantment')]]
  const out: Staff[] = []
  glyphs.forEach((_, g) => {
    for (let s = 0; s < spells.length; s += FACES) {
      for (const [f, frame] of frames.entries()) {
        const wood = woods[(f + g + s) % woods.length]
        const enchantment = enchantments[(f + g) % enchantments.length]
        const faces = Array.from({ length: FACES }, (_, i) => {
          const spell = spells[s + i]
          const glyph = glyphs[(g + i) % glyphs.length]
          return { ...(spell && { spell }), ...(glyph && { glyph }) }
        })
        out.push({ ...(frame && { frame }), ...(wood && { wood }), ...(enchantment && { enchantment }), faces })
      }
    }
  })
  const [first] = spells
  return [...out, { faces: [{ spell: first! }, { spell: first!, glyph: glyphs[1]! }, {}, { glyph: glyphs[2]! }] }, emptyStaff()]
}

/** A tree without the ways of writing it: each piece, its settings, its lists. */
const plain = (call: Json | undefined): Json => {
  if (!isObject(call)) return null
  const lists = listsOf(call)
  const settings = Object.fromEntries(Object.entries(call).filter(([k]) => k !== 'piece' && !lists.some(([l]) => l === k)))
  return { piece: String(call.piece).includes(':') ? call.piece! : `cantrip:${String(call.piece)}`, settings, lists: Object.fromEntries(lists.map(([l, kids]) => [l, kids.map(plain)])) }
}

function staves(): string {
  const slice = sliceWorld()
  const files = new Map([...slice.files].map(([k, m]) => [k, new Map(m)]))
  for (const [kind, id, value] of AWKWARD) files.get(kind)!.set(id, value)
  const world = { ...slice, files }
  const reading = readWorld(world)
  for (const [kind, id] of AWKWARD) for (const p of reading.get(keyOf(kind, id))!.problems) throw new Error(`The ${kind} ${id} can't be read, so it tries nothing: ${p.path.join('/')}: ${p.message}`)
  const rows = stavesOver(world).map((staff): Json => {
    const o = outcomeOf(world, reading, staff)
    return {
      staff: staff as unknown as Json,
      faces: o.faces.map((f) =>
        f.recharge === undefined
          ? null
          : { state: f.state, tags: f.tags, damage_types: f.damageTypes, stats: Object.fromEntries(f.stats.map((l) => [l.stat, l.value]).toSorted()), cast: plain(f.cast), triggers: f.triggers.length, held: f.held ?? null, recharge: f.recharge },
      ),
      resistances: Object.fromEntries(o.resistances.map((r) => [r.element, r.frame + r.wood]).toSorted()),
    }
  })
  return `{\n"over": [\n${AWKWARD.map((a) => JSON.stringify(a)).join(',\n')}\n],\n"staves": [\n${rows.map((r) => JSON.stringify(r)).join(',\n')}\n]\n}\n`
}

// ---------- Files made with the editor ----------

/** A repository with Cantrip's schemas and own data and a pack that holds nothing yet, to save into. */
export function sampleRoot(from = ROOT): string {
  const root = tempDir('magic-editor-')
  for (const f of ['suite/cantrip/schemas', 'suite/heddle/schemas', 'suite/cantrip/gradle.properties', 'suite/cantrip/src/main/resources/data', 'suite/cantrip/src/main/resources/assets/cantrip/lang']) cpSync(join(from, f), join(root, f), { recursive: true })
  const write = (file: string, text: string) => {
    mkdirSync(dirname(join(root, file)), { recursive: true })
    writeFileSync(join(root, file), text)
  }
  write(LANG_FILE, '{\n  "item.faetouched.cantrip_staff": "Staff",\n  "cantrip.frame.faetouched.none": "No frame",\n  "block.faetouched.last": "The last line"\n}\n')
  write('reference/dumps/item.txt', ['amethyst_shard', 'prismarine_crystals', 'prismarine_shard', 'cherry_log', 'stripped_cherry_log', 'oak_log'].map((i) => `minecraft:${i}`).join('\r\n'))
  write('reference/dumps/block.txt', 'minecraft:cherry_log\nminecraft:stripped_cherry_log\nminecraft:oak_log\n')
  write('reference/dumps/entity_type.txt', 'minecraft:zombie\nminecraft:wolf\n')
  write('reference/dumps/tag-names.txt', '#minecraft:logs\n')
  return root
}

/** What is filled in, field by field, as in the forms (visualizer/scripts/try-magic-editor.ts does the same in a browser). */
export const MADE: { kind: Kind; id: string; name?: string; fields: [Path, Json][] }[] = [
  { kind: 'gem', id: 'cantrip_made:shard', name: 'Made gem', fields: [[['raw'], ['minecraft:amethyst_shard']], [['cut'], 'minecraft:prismarine_crystals'], [['colour'], '#4FB8A8']] },
  { kind: 'recharge', id: 'cantrip_made:slow', fields: [[['time'], { every: 60, amount: 1 }], [['rest'], 'all']] },
  {
    kind: 'spell',
    id: 'cantrip_made:lance',
    name: 'Made spell',
    fields: [
      [['gem'], 'cantrip_made:shard'],
      [['tags'], ['cantrip:projectile', 'cantrip:ice']],
      [['damage_types'], ['cantrip:ice']],
      [['stats'], { damage: 6, range: 24, num_projectiles: 1, max_charges: 8 }],
      [['recharge'], 'cantrip_made:slow'],
      [['cast'], { piece: 'cantrip:bolt', on_hit: [{ piece: 'cantrip:damage' }] }],
    ],
  },
  { kind: 'glyph', id: 'cantrip_made:fork', name: 'Made glyph', fields: [[['paths'], 'cantrip_made:fork']] },
  { kind: 'pair', id: 'cantrip_made:fork_lance', name: 'three weaker ones', fields: [[['spell'], 'cantrip_made:lance'], [['glyph'], 'cantrip_made:fork'], [['stats'], { num_projectiles: { flat: 2 }, damage: { percent: -40 } }], [['settings'], { spread: 10 }]] },
  { kind: 'frame', id: 'cantrip_made:stave', name: 'Made frame', fields: [[['pattern'], 'cantrip_made:stave'], [['bonuses'], [{ scope: 'global', stat: 'range', percent: 25 }]]] },
  { kind: 'wood', id: 'cantrip_made:cherry', name: 'Made wood', fields: [[['logs'], ['minecraft:cherry_log']], [['bonuses'], [{ scope: 'tag', tag: 'cantrip:ice', stat: 'damage', percent: 50 }]], [['resistances'], { 'cantrip:ice': 10 }]] },
]
export const MADE_STAFF: Staff = { frame: 'cantrip_made:stave', wood: 'cantrip_made:cherry', faces: [{ spell: 'cantrip_made:lance', glyph: 'cantrip_made:fork' }, {}, {}, {}] }

export function makeThem(state: DiskState): Work {
  let work = startWork()
  for (const m of MADE) {
    let uid
    ;({ work, uid } = add(work, { kind: m.kind, id: m.id, ...(m.name && { name: m.name }), value: emptyFile(worldOf(state, work.drafts), m.kind) }))
    for (const [path, to] of m.fields) {
      const d = draftOf(state, work, uid)!
      work = put(work, { ...d, value: setAt(d.value, path, to) })
    }
  }
  return { ...work, staff: MADE_STAFF }
}

function made(): [string, string][] {
  const root = sampleRoot()
  try {
    const state = readDisk(root)
    const work = startHistory(makeThem(state)).now
    const saved = saveToDisk(root, changesOf(state, work.drafts))
    if (!saved.ok) throw new Error(saved.error)
    const after = readDisk(root)
    const { value, missing } = componentOf(worldOf(after), work.staff)
    if (missing.length > 0) throw new Error(missing.join(' '))
    return [
      ...readdirSync(join(root, PACK_DATA), { recursive: true, encoding: 'utf8' })
        .map((f) => f.replaceAll('\\', '/'))
        .filter((f) => f.endsWith('.json'))
        .toSorted()
        .map((f): [string, string] => [`made/data/${f}`, readFileSync(join(root, PACK_DATA, f), 'utf8')]),
      ['made/en_us.json', readFileSync(join(root, LANG_FILE), 'utf8')],
      ['made/staff.json', JSON.stringify(value satisfies JsonObject, null, 2) + '\n'],
    ]
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
}

// ---------- All of it ----------

/** Every recorded file by its path under the folder. */
export const RECORDINGS: Record<'verdicts' | 'staves' | 'made', () => [string, string][]> = {
  verdicts() {
    const world = sliceWorld()
    return [['verdicts.json', `[\n${alterations(world, ['cantrip_test', 'cantrip']).map((a) => JSON.stringify(record(world, a))).join(',\n')}\n]\n`]]
  },
  staves: () => [['staves.json', staves()]],
  made,
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const folder = join(ROOT, RECORDED)
  // Only this script's own files lie there, so none is left over from an earlier run.
  rmSync(folder, { recursive: true, force: true })
  for (const [name, text] of Object.values(RECORDINGS).flatMap((r) => r())) {
    mkdirSync(dirname(join(folder, name)), { recursive: true })
    writeFileSync(join(folder, name), text)
    console.log(`${RECORDED}/${name}`)
  }
}
