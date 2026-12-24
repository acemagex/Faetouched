// What the magic editor edits: Cantrip's kinds of file, where each lies, and
// the world they are read in (every file together, and what the game has).
// Which fields a file has is never said here: the schemas in
// suite/cantrip/schemas/ say it, and the editor reads them as they are.
import { isObject, type Json } from '../components/editor/pointer.ts'
import { locate, type Located, type SchemaFiles, type Words } from '../components/editor/schema.ts'

/** Every kind Cantrip reads, in its own order (DataReader.KINDS). */
export const ALL_KINDS = [
  'tag',
  'element',
  'recharge',
  'status',
  'control_group',
  'gem',
  'spell',
  'glyph',
  'pair',
  'frame',
  'wood',
  'enchantment',
  'named_effect',
  'curio_source',
  'curio_result',
  'kind',
  'type',
  'species',
  'resistance_display',
  'break_display',
] as const
export type Kind = (typeof ALL_KINDS)[number]

export interface KindWords {
  one: string
  many: string
  says: string
}

/** The kinds the editor makes and changes, in the order of its list. */
export const EDITED: Partial<Record<Kind, KindWords>> = {
  spell: { one: 'Spell', many: 'Spells', says: 'What a cut gem casts: its numbers, its tags and the tree of pieces it runs.' },
  gem: { one: 'Gem', many: 'Gems', says: 'A gem type: the raw items, the item it is cut into, its colour. Its spells name it.' },
  glyph: { one: 'Glyph', many: 'Glyphs', says: 'The symbol carved in a face. What it does is always a pair’s.' },
  pair: { one: 'Pair', many: 'Pairs', says: 'What one glyph does to one spell. A glyph with no pair for the spell beside it sleeps.' },
  frame: { one: 'Frame', many: 'Frames', says: 'The staff’s shape: bonuses for every spell or for a school, and resistances.' },
  wood: { one: 'Wood', many: 'Woods', says: 'What the staff is carved from: bonuses and resistances.' },
  enchantment: { one: 'Enchantment', many: 'Enchantments', says: 'What happens when the bearer breaks an enemy. It never changes a number.' },
  status: { one: 'Status', many: 'Statuses', says: 'Something a creature or a player carries for a time.' },
  recharge: { one: 'Recharge profile', many: 'Recharge profiles', says: 'The ways a spell’s charges come back.' },
  tag: { one: 'Tag', many: 'Tags', says: 'A word a spell carries (a school, an element, a delivery) that bonuses and triggers ask for.' },
  named_effect: { one: 'Curio effect', many: 'Curio effects', says: 'What curio sources make and curio results add to.' },
  curio_source: { one: 'Curio source', many: 'Curio sources', says: 'A worn curio that makes an effect when something happens.' },
  curio_result: { one: 'Curio result', many: 'Curio results', says: 'A worn curio that adds to what an effect does.' },
}
export const EDITED_KINDS = ALL_KINDS.filter((k) => EDITED[k]).toSorted((a, b) => Object.keys(EDITED).indexOf(a) - Object.keys(EDITED).indexOf(b))

const OTHER_NAMES: Partial<Record<Kind, string>> = { element: 'element', control_group: 'control group', kind: 'creature kind', type: 'creature type', species: 'species', resistance_display: 'resistance display', break_display: 'break display' }
/** A kind in a sentence: "recharge profile". */
export const kindWord = (kind: Kind): string => EDITED[kind]?.one.toLowerCase() ?? OTHER_NAMES[kind] ?? kind

/** What the game has that a file may name. */
export type GameThing = 'item' | 'block' | 'entity_type' | 'mob_effect'

/** Everything one reading sees: each kind's files by ID, the schemas, and the game's own things. */
export interface World {
  schemas: SchemaFiles
  files: ReadonlyMap<Kind, ReadonlyMap<string, Json>>
  /** Whether the game has it; undefined where there is no list to ask. */
  has(what: GameThing | 'item_tag' | 'block_tag', id: string): boolean | undefined
  /** Whether a file is there that this editor can't read. */
  unread?(kind: Kind, id: string): boolean
}

export const fileOf = (world: World, kind: Kind, id: string): Json | undefined => world.files.get(kind)?.get(id)

export const schemaPath = (kind: Kind | 'common' | 'pieces' | 'rules'): string => `cantrip/schemas/${kind}.schema.json`
export const schemaOf = (schemas: SchemaFiles, kind: Kind): Located => locate(schemas, schemaPath(kind))
export const pieceDef = (schemas: SchemaFiles, name: string): Located | undefined => {
  const defs = isObject(schemas[schemaPath('pieces')]) ? (schemas[schemaPath('pieces')] as Record<string, unknown>).$defs : undefined
  return isObject(defs) && Object.hasOwn(defs, name) ? locate(schemas, schemaPath('pieces'), `/$defs/${name}`) : undefined
}

/** Better words than the schemas' code for what a value may be. */
export const WORDS: Words = {
  defs: { quantity: 'a rule (a Heddle quantity)', condition: 'a condition (Heddle)', outcome: 'an outcome (Heddle)' },
  patterns: { '^[a-z0-9_]{1,64}$': 'a word of small letters, digits and _' },
}

/** `faetouched/cantrip/spell/ember.json` under a data folder, both ways. */
export const dataPath = (kind: Kind, id: string): string => {
  const [ns, path] = id.split(':')
  return `${ns}/cantrip/${kind}/${path}.json`
}
export function fromDataPath(path: string): { kind: Kind; id: string } | null {
  const [, ns, kind, rest] = /^([a-z0-9_.-]+)\/cantrip\/([a-z_]+)\/([a-z0-9_./-]+)\.json$/.exec(path) ?? []
  return ns && rest && ALL_KINDS.includes(kind as Kind) && ![ns, ...rest.split('/')].some((s) => s === '' || s === '.' || s === '..') ? { kind: kind as Kind, id: `${ns}:${rest}` } : null
}

/** An ID with Cantrip's own namespace where a piece leaves it off. */
export const full = (name: string): string => (name.includes(':') ? name : `cantrip:${name}`)
/** `cantrip:damage` as `damage`; another mod's stays whole. */
export const short = (id: string): string => (id.startsWith('cantrip:') ? id.slice(8) : id)

/** The game's own order of IDs: the path first, then the namespace. Of two that clash, Cantrip keeps the lower. */
export const compareIds = (a: string, b: string): number => {
  const [an = '', ap = ''] = a.split(':')
  const [bn = '', bp = ''] = b.split(':')
  return ap < bp ? -1 : ap > bp ? 1 : an < bn ? -1 : an > bn ? 1 : 0
}

/** The lines of the language file that belong to a file: its name, and for some a line of words of the author's own. */
export function textsOf(kind: Kind, id: string): { key: string; label: string; says: string }[] {
  const at = id.replace(':', '.').replaceAll('/', '.')
  const named = kind === 'named_effect' ? 'effect' : kind
  if (kind === 'recharge') return []
  if (kind === 'pair') return [{ key: `cantrip.pair.${at}`, label: 'In words', says: 'A line of your own for what the glyph does here. Left out, the game writes one from the numbers.' }]
  const name = { key: `cantrip.${named}.${at}`, label: 'Name', says: 'What the game shows, from the pack’s language file.' }
  if (kind !== 'curio_source' && kind !== 'curio_result') return [name]
  return [name, { key: `cantrip.${kind}_words.${at}`, label: 'In words', says: kind === 'curio_source' ? 'When it acts, as the tooltip says it: “when you break an enemy”.' : 'What it adds, as the tooltip says it.' }]
}
