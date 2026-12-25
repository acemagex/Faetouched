// Reading Cantrip's files as Cantrip's loader does: each file by its schema,
// then what no schema can see (another file that is not there, a damage type
// that is no tag, a pair's change to a piece the spell has not), then refusals
// that spread and files that claim the same thing. All of it in plain words, at
// the field.
//
// The loader is suite/cantrip/src/main/java/dev/acemagex/cantrip/data/DataReader.java.
// The two are held together by recorded verdicts: record.ts writes what this file
// says of some thousands of altered files, and Cantrip's EditorVerdictsTest asks
// the loader the same.
import { isObject, isUnder, toPointer, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { formOf, nearest, shapeAt, validate, type Located, type Problem, type Shape } from '../components/editor/schema.ts'
import { ALL_KINDS, compareIds, fileOf, full, kindWord, pieceDef, schemaOf, short, WORDS, type GameThing, type Kind, type World } from './data.ts'
import { flat, isPulse, listsOf, pieceFields, piecesOf, splitList } from './tree.ts'

export interface Ref {
  kind: Kind
  id: string
  path: Path
  /** Cantrip does not look it up when it reads the file, so nothing is refused for it. */
  soft?: true
}
export interface Verdict {
  /** Why Cantrip refuses the file, each at its field. Empty: it is read. */
  problems: Problem[]
  /** What Cantrip lets stand and reports (rule `report`), and what this editor finds odd (rule `note`). */
  notes: Problem[]
  refs: Ref[]
}
export type Reading = ReadonlyMap<string, Verdict>
export const keyOf = (kind: Kind, id: string): string => `${kind} ${id}`

// ---------- What a place names ----------

/** The definitions in Cantrip's schemas that stand for the ID of a file. */
const FILE_IDS: Record<string, Kind> = {
  tagId: 'tag',
  elementId: 'element',
  spellId: 'spell',
  gemId: 'gem',
  glyphId: 'glyph',
  statusId: 'status',
  controlGroupId: 'control_group',
  rechargeId: 'recharge',
  namedEffectId: 'named_effect',
  kindId: 'kind',
  typeId: 'type',
  // A piece's own settings: an ID with no namespace is Cantrip's.
  elementName: 'element',
  statusName: 'status',
  spellName: 'spell',
  tagName: 'tag',
}
/** Cantrip does not look these up when it reads the file, so a wrong one is only a note. */
const UNCHECKED = new Set(['tagName', 'entityName'])

export const fileKindOf = (defs: readonly string[]): Kind | undefined => defs.map((d) => FILE_IDS[d]).find((k) => k !== undefined)
export const gameThingOf = (defs: readonly string[]): GameThing | undefined =>
  defs.includes('itemId') ? 'item' : defs.includes('entityName') || defs.includes('entityId') || defs.includes('creatureId') ? 'entity_type' : defs.includes('mobEffectId') ? 'mob_effect' : undefined

/** Heddle's rules have files and names of their own: the walk stops there. */
const RULES = ['quantity', 'condition', 'outcome']

/** Visits every place of a value with what the schemas say of it. */
export function walk(world: World, from: readonly Located[], value: Json, visit: (value: Json, path: Path, shape: Shape) => void, path: Path = []): void {
  let shape = shapeAt(world.schemas, from, value)
  visit(value, path, shape)
  if (shape.defs.some((d) => RULES.includes(d))) return
  if (shape.forms) {
    const form = shape.forms[formOf(world.schemas, shape.forms, value)]!
    const chosen = shapeAt(world.schemas, [form], value)
    if (chosen.defs.some((d) => RULES.includes(d))) return
    if (typeof value === 'string') visit(value, path, chosen)
    if (shape.fields.size === 0 && !shape.items && !shape.others) shape = chosen
  }
  if (Array.isArray(value)) {
    if (shape.items) value.forEach((v, i) => walk(world, shape.items!, v, visit, [...path, i]))
  } else if (isObject(value))
    for (const [k, v] of Object.entries(value)) {
      if (shape.keys) visit(k, [...path, k], { ...shapeAt(world.schemas, shape.keys, k), description: undefined })
      const at = shape.fields.get(k) ?? shape.others
      if (at) walk(world, at, v, visit, [...path, k])
    }
}

// ---------- One file ----------

interface Named {
  value: string | Json[]
  path: Path
  defs: string[]
}
/** What the schemas alone say of a file. It stays true until the file changes, and one change alters one file of a hundred. */
interface Looked {
  problems: Problem[]
  named: Named[]
  /** Pieces of other mods, which only the game can know. */
  pieces: { id: string; path: Path }[]
}
const looked = new WeakMap<JsonObject, Looked & { schemas: unknown; kind: Kind }>()
function look(world: World, kind: Kind, value: Json): Looked {
  const at = schemaOf(world.schemas, kind)
  if (!isObject(value)) return { problems: validate(world.schemas, at, value, WORDS), named: [], pieces: [] }
  const before = looked.get(value)
  if (before?.schemas === world.schemas && before.kind === kind) return before
  const named: Named[] = []
  const pieces: Looked['pieces'] = []
  walk(world, [at], value, (v, path, { defs }) => {
    if (isObject(v) && defs.includes('pieceCall') && typeof v.piece === 'string' && /^(?!cantrip:)[a-z0-9_.-]+:/.test(v.piece)) pieces.push({ id: v.piece, path: [...path, 'piece'] })
    if (Array.isArray(v) ? defs.some((d) => d === 'items' || d === 'blocks') : typeof v === 'string' && v !== '' && (fileKindOf(defs) || gameThingOf(defs))) named.push({ value: v as string | Json[], path, defs })
  })
  const now = { schemas: world.schemas, kind, problems: validate(world.schemas, at, value, WORDS), named, pieces }
  looked.set(value, now)
  return now
}

function readFile(world: World, kind: Kind, id: string, value: Json): Verdict {
  const { problems: first, named, pieces } = look(world, kind, value)
  const problems = [...first]
  const notes: Problem[] = []
  const refs: Ref[] = []
  const bad = (path: Path, message: string, rule = 'cantrip'): void => {
    if (!problems.some((p) => p.message === message && toPointer(p.path) === toPointer(path))) problems.push({ path, rule, message })
  }
  const note = (path: Path, message: string, rule = 'note'): void => void notes.push({ path, rule, message })
  if (!isObject(value)) return { problems, notes, refs }

  const wrong = (path: Path) => problems.some((p) => toPointer(p.path) === toPointer(path))
  for (const { value: v, path, defs } of named) {
    if (Array.isArray(v)) {
      things(v, path, defs.includes('items') ? 'item' : 'block')
      continue
    }
    if (wrong(path)) continue
    const names = fileKindOf(defs)
    const game = gameThingOf(defs)
    const soft = defs.some((d) => UNCHECKED.has(d))
    const say = soft ? note : bad
    if (names) {
      const to = full(v)
      if (fileOf(world, names, to) !== undefined) {
        refs.push({ kind: names, id: to, path, ...(soft && { soft }) })
      } else if (world.unread?.(names, to)) note(path, `The ${kindWord(names)} file ${to} is there, but this editor can’t read it, so it can’t say whether it fits.`)
      else say(path, `There is no ${kindWord(names)} file ${to}${almost(to, world.files.get(names)?.keys())}.${soft ? ' Cantrip reads the file all the same, and this piece finds nothing.' : ''}`)
    } else if (game && !v.startsWith('#')) inGame(game, full(v), path, say)
  }

  function things(list: Json[], path: Path, what: 'item' | 'block'): void {
    list.forEach((v, i) => {
      if (typeof v !== 'string' || wrong([...path, i])) return
      if (!v.startsWith('#')) inGame(what, v, [...path, i], bad)
      else if (world.has(`${what}_tag`, v.slice(1)) === false) note([...path, i], `The pack has no ${what} tag ${v} in its last list. Cantrip reads the file all the same, and then it holds nothing.`)
    })
  }
  function inGame(what: GameThing, name: string, path: Path, say: typeof bad): void {
    const words = { item: 'item', block: 'block', entity_type: 'creature', mob_effect: 'mob effect' }[what]
    const there = world.has(what, name)
    if (there === false) say(path, `The game has no ${words} ${name}${say === note ? '. Cantrip reads the file all the same, and calls nothing' : ''}.`)
    if (there === undefined) note(path, `There is no list of ${words}s to check ${name} against: Cantrip checks it when the game loads.`)
  }

  for (const p of pieces) note(p.path, `${p.id} is not one of Cantrip’s pieces. Unless another mod adds it, Cantrip refuses the file.`)

  const own = OWN[kind]
  if (own) own({ world, id, value, bad, note, refs })
  return { problems, notes, refs }
}

const almost = (id: string, known: Iterable<string> | undefined): string => {
  const near = nearest(id, [...(known ?? [])])
  return near ? `; did you mean ${near}?`.slice(0, -1) + '?' : ''
}

interface Here {
  world: World
  id: string
  value: JsonObject
  bad: (path: Path, message: string, rule?: string) => void
  note: (path: Path, message: string, rule?: 'report') => void
  refs: Ref[]
}

const texts = (v: Json | undefined): string[] => (Array.isArray(v) ? v.filter((x) => typeof x === 'string') : [])
const tagKind = (world: World, id: string): Json | undefined => {
  const tag = fileOf(world, 'tag', id)
  return isObject(tag) ? tag.kind : undefined
}
const under = (path: Path, problems: Problem[]): Problem[] => problems.map((p) => ({ ...p, path: [...path, ...p.path] }))

// ---------- What no schema can see, kind by kind ----------

const needsTag = (kind: string) => ({ world, id, bad, refs }: Here): void => {
  const has = tagKind(world, id)
  if (fileOf(world, 'tag', id) === undefined) bad([], `Needs a tag file of the same ID, of kind ${kind.replaceAll('_', ' ')}.`)
  else if (has !== undefined && has !== kind) bad([], `The tag ${id} is of kind ${String(has).replaceAll('_', ' ')}, and this needs one of kind ${kind.replaceAll('_', ' ')}.`)
  if (fileOf(world, 'tag', id) !== undefined) refs.push({ kind: 'tag', id, path: [] })
}

const OWN: Partial<Record<Kind, (here: Here) => void>> = {
  element: needsTag('element'),
  kind: needsTag('creature_kind'),
  type: needsTag('creature_type'),
  species(here) {
    needsTag('species')(here)
    const { value, bad, note } = here
    const key = value.behaviours === undefined ? 'behaviors' : 'behaviours'
    const all = value[key]
    if (!Array.isArray(all)) return
    all.forEach((b, i) => {
      if (!isObject(b)) return
      const name = b.behaviour ?? b.behavior
      if (typeof name === 'string' && /^(?!cantrip:)[a-z0-9_.-]+:/.test(name)) note([key, i], `${name} is not one of Cantrip’s behaviours. Unless another mod adds it, Cantrip refuses the file.`)
      const range = typeof b.range === 'number' ? b.range : 8
      if (name === 'cantrip:blink_away' && typeof b.least === 'number' && b.least > range) bad([key, i, 'least'], `Must be ${range} or less: that is how far “range” lets it go${b.range === undefined ? ' when it is left out' : ''}.`)
    })
  },

  spell({ value, bad, note }) {
    twice(value.stats, ['stats'], full, note)
    const tags = texts(value.tags)
    texts(value.damage_types).forEach((t, i) => !tags.includes(t) && bad(['damage_types', i], `${t} must stand among the tags too.`))
    if (value.gem === undefined) note(['gem'], 'No gem can be cut into it: it exists only for a trigger’s free cast.')
    else {
      const charges = Object.entries(isObject(value.stats) ? value.stats : {}).findLast(([stat]) => full(stat) === 'cantrip:max_charges')
      if (!charges) note(['stats'], 'It has no max charges, so its gem is always empty: outside creative it can’t be cast, unless the glyph beside it gives it some. Give it “max_charges”.')
      else if (typeof charges[1] === 'number' && charges[1] <= 0) note(['stats', charges[0]], 'With no charges its gem is always empty: outside creative it can’t be cast, unless its glyph, the frame or the wood adds some.')
    }
    if (isObject(value.cast) && value.cast.piece !== undefined && full(String(value.cast.piece)) === 'cantrip:chain') note(['cast', 'piece'], 'A chain starts at an event’s target, and a spell’s own cast has none.')
  },

  gem({ world, id, value, bad, note }) {
    if (typeof value.cut === 'string' && texts(value.raw).includes(value.cut)) bad(['cut'], `${value.cut} is also a raw item of this gem: the cut item must be another.`)
    const cuts = [...(world.files.get('spell') ?? [])].filter(([, s]) => isObject(s) && s.gem === id)
    if (cuts.length === 0) note([], 'No spell names this gem yet, so it can’t be cut into anything.')
  },

  frame({ world, value, bad }) {
    if (!Array.isArray(value.bonuses)) return
    value.bonuses.forEach((b, i) => {
      if (!isObject(b) || b.scope !== 'tag' || typeof b.tag !== 'string') return
      const kind = tagKind(world, b.tag)
      if (kind !== undefined && kind !== 'school') bad(['bonuses', i, 'tag'], `A frame’s bonus needs a tag of kind school, and ${b.tag} is of kind ${String(kind).replaceAll('_', ' ')}.`)
    })
  },

  wood({ world, value, note }) {
    if (!Array.isArray(value.bonuses)) return
    value.bonuses.forEach((b, i) => {
      if (isObject(b) && b.scope === 'tag' && typeof b.tag === 'string' && tagKind(world, b.tag) === 'school') note(['bonuses', i, 'tag'], `${b.tag} is a school: a way of playing is the frame’s to help, by your own rules.`, 'report')
    })
  },

  pair: readPair,

  status({ id, value, bad, note }) {
    const pulse = isObject(value.pulse) ? value.pulse.do : undefined
    if (flat(pulse).some((c) => full(String(c.piece)) === 'cantrip:status' && typeof c.status === 'string' && full(c.status) === id)) bad(['pulse', 'do'], 'The pulse gives this status itself. A pulse spends no budget, so a status may spread only through a trigger.')
    const floors = (at: Json | undefined) => Array.isArray(at) && at.some((c) => isObject(c) && c.floor !== undefined)
    if (floors(value.controls) && isObject(value.boon) && floors(value.boon.controls)) bad(['boon', 'controls'], 'A floor stands in both “controls” and the boon’s controls: write it once.')
    const slowed = Array.isArray(value.mob_effects) ? value.mob_effects.findIndex((m) => isObject(m) && m.effect === 'minecraft:slowness' && typeof m.amplifier === 'number' && m.amplifier >= 6) : -1
    if (slowed >= 0 && texts(value.groups).length === 0) note(['mob_effects', slowed], 'Slowness at amplifier 6 or more stops its bearer, and the status names no control group, so no clarity follows.', 'report')
  },

  control_group({ world, id, value, bad }) {
    const clarity = typeof value.clarity === 'string' ? fileOf(world, 'status', value.clarity) : undefined
    if (!isObject(clarity)) return
    const blocks = [clarity.controls, isObject(clarity.boon) ? clarity.boon.controls : undefined].flatMap((c) => (Array.isArray(c) ? c : [])).some((c) => isObject(c) && c.blocks === id)
    if (!blocks) bad(['clarity'], `${value.clarity as string} does not block this control group: its controls need { "blocks": "${id}" }.`)
    if (texts(clarity.groups).length > 0) bad(['clarity'], `${value.clarity as string} is itself in a control group, so a hold could refuse it.`)
    if (clarity.duration === 'permanent') bad(['clarity'], `${value.clarity as string} is permanent: one hold would make a creature immune for good.`)
  },

  named_effect({ world, value, bad }) {
    if (!isObject(value.deliver) || typeof value.deliver.piece !== 'string' || typeof value.results !== 'string') return
    const piece = pieceFields(world.schemas, value.deliver.piece)
    if (piece && !piece.adds.includes(value.results)) bad(['results'], `${full(value.deliver.piece)} has no list “${value.results}” that takes more pieces${piece.adds.length > 0 ? `: write ${piece.adds.join(' or ')}` : ''}.`)
  },

  curio_source({ world, value, bad, note }) {
    const effect = typeof value.effect === 'string' ? fileOf(world, 'named_effect', value.effect) : undefined
    if (isObject(effect) && isObject(effect.deliver) && typeof effect.deliver.piece === 'string' && isObject(value.settings)) checkOpen(world, effect.deliver.piece, value.settings, ['settings'], bad)
    if (value.once_per_cast !== true && (value.cooldown === undefined || value.cooldown === 0)) note(['once_per_cast'], 'It has neither “once per cast” nor a cooldown, so it acts on every creature a cast reaches.', 'report')
  },

  curio_result({ world, value, bad }) {
    const effect = typeof value.effect === 'string' ? fileOf(world, 'named_effect', value.effect) : undefined
    if (isObject(effect) && isObject(effect.deliver) && isPulse(String(effect.deliver.piece), String(effect.results))) noCastsInPulse(world, value.do, ['do'], bad)
  },
}

/** Two keys of a map that say one thing (`damage`, `cantrip:damage`): Cantrip reads both, and the later one holds. */
function twice(map: Json | undefined, path: Path, meaning: (key: string) => string, note: Here['note']): void {
  const seen = new Map<string, string>()
  for (const key of isObject(map) ? Object.keys(map) : []) {
    const before = seen.get(meaning(key))
    if (before !== undefined) note([...path, before], `“${key}” stands here as well and says the same thing: Cantrip keeps the last of the two, and this one does nothing.`)
    seen.set(meaning(key), key)
  }
}

/** Changes to a piece from outside its spell: only what the piece opens, within the piece's own limits. */
function checkOpen(world: World, piece: string, change: JsonObject, path: Path, bad: Here['bad']): void {
  const open = pieceDef(world.schemas, `${short(full(piece))}_open`)
  const fields = pieceFields(world.schemas, piece)
  if (!fields) return
  for (const key of Object.keys(change)) if (!fields.open.includes(key)) bad([...path, key], fields.open.length > 0 ? `Only ${fields.open.join(', ')} of ${full(piece)} can be changed from here, not “${key}”.` : `Nothing of ${full(piece)} can be changed from here.`)
  if (open) for (const p of under(path, validate(world.schemas, open, Object.fromEntries(Object.entries(change).filter(([k]) => fields.open.includes(k))), WORDS))) bad(p.path, p.message, p.rule)
}

function noCastsInPulse(world: World, calls: Json | undefined, path: Path, bad: Here['bad']): void {
  const list = pieceDef(world.schemas, 'pulseList')
  if (list && calls !== undefined) for (const p of under(path, validate(world.schemas, list, calls, WORDS))) if (p.rule === 'not') bad(p.path, p.message, p.rule)
}

function readPair({ world, value, bad, note }: Here): void {
  twice(value.stats, ['stats'], full, note)
  twice(value.add_children, ['add_children'], (key) => Object.values(splitList(key)).join('|'), note)
  const spell = typeof value.spell === 'string' ? fileOf(world, 'spell', value.spell) : undefined
  if (!isObject(spell)) return
  const places = piecesOf(spell.cast, spell.channel === 'stream')
  const missing = (place: string) => `The spell has no piece at ${place}; it has ${[...places.keys()].join(', ')}.`
  if (places.size > 0) {
    if (isObject(value.settings)) checkOpen(world, places.get('cast')!.piece, value.settings, ['settings'], bad)
    if (isObject(value.piece_settings))
      for (const [place, change] of Object.entries(value.piece_settings)) {
        const at = places.get(place)
        if (!at) bad(['piece_settings', place], missing(place))
        else if (isObject(change)) checkOpen(world, at.piece, change, ['piece_settings', place], bad)
      }
    if (isObject(value.add_children))
      for (const [key, calls] of Object.entries(value.add_children)) {
        const { place, list } = splitList(key)
        const at = places.get(place)
        const path: Path = ['add_children', key]
        if (!at) {
          bad(path, missing(place))
          continue
        }
        const adds = pieceFields(world.schemas, at.piece)?.adds
        if (adds && !adds.includes(list)) bad(path, adds.length > 0 ? `${at.piece} takes more pieces only in ${adds.join(', ')}, not in “${list}”.` : `${at.piece} takes no more pieces.`)
        if (at.inPulse || isPulse(at.piece, list)) noCastsInPulse(world, calls, path, bad)
      }
  }
  const tags = [...texts(spell.tags), ...texts(value.add_tags)]
  texts(value.add_damage_types).forEach((t, i) => !tags.includes(t) && bad(['add_damage_types', i], `${t} must be among the spell’s tags: put it into “Add tags” too.`))
  const stats = isObject(spell.stats) ? new Set(Object.keys(spell.stats).map(full)) : new Set<string>()
  if (isObject(value.stats))
    for (const [stat, change] of Object.entries(value.stats))
      if (isObject(change) && full(stat) !== 'cantrip:recovery' && !stats.has(full(stat)) && change.flat === undefined) note(['stats', stat], `The spell has no ${short(full(stat)).replaceAll('_', ' ')}, and a percentage of nothing is nothing: write a flat number to give it one.`)
}

// ---------- All of them together ----------

/** Reads every file as Cantrip would: a file it refuses takes those that name it with it. */
export function readWorld(world: World): Reading {
  const out = new Map<string, Verdict>()
  for (const kind of ALL_KINDS) for (const [id, value] of world.files.get(kind) ?? []) out.set(keyOf(kind, id), readFile(world, kind, id, value))
  const refused = (kind: Kind, id: string) => out.get(keyOf(kind, id))!.problems.length > 0
  for (;;) {
    const next: [Verdict, Problem][] = []
    for (const [key, v] of out) {
      if (v.problems.length > 0) continue
      for (const r of v.refs) if (!r.soft && refused(r.kind, r.id)) next.push([v, { path: r.path, rule: 'refused', message: key === keyOf(r.kind, r.id) ? 'It names itself.' : `Cantrip refuses the ${kindWord(r.kind)} ${r.id} as it is now, and this file with it: put that one right first.` }])
    }
    next.forEach(([v, p]) => v.problems.push(p))
    if (next.length === 0 && !duplicates(world, out)) break
  }
  reports(world, out)
  return out
}

interface Claim {
  key: string
  what: string
  path: Path
}
const CLAIMS: [Kind, (file: JsonObject) => Claim[]][] = [
  ['gem', (g) => [...listed(g.raw, 'raw', 'the raw item'), ...(typeof g.cut === 'string' ? [{ key: `cut ${g.cut}`, what: `the cut item ${g.cut}`, path: ['cut'] }] : [])]],
  ['wood', (w) => listed(w.logs, 'logs', 'the log')],
  ['species', (s) => listed(s.entities, 'entities', 'the creature')],
  ['break_display', () => [{ key: '', what: 'the pack’s one break display', path: [] }]],
  ['pair', (p) => [{ key: `${String(p.spell)} + ${String(p.glyph)}`, what: `a pair of ${String(p.spell)} and ${String(p.glyph)}`, path: ['glyph'] }]],
]
const listed = (list: Json | undefined, key: string, what: string): Claim[] => texts(list).map((v, i) => ({ key: v, what: `${what} ${v}`, path: [key, i] }))

/** Of two files that claim the same thing the lower ID is kept; one kind at a time, as Cantrip does. */
function duplicates(world: World, out: Map<string, Verdict>): boolean {
  for (const [kind, claims] of CLAIMS) {
    const held = new Map<string, string>()
    let any = false
    for (const [id, file] of [...(world.files.get(kind) ?? [])].toSorted(([a], [b]) => compareIds(a, b))) {
      const verdict = out.get(keyOf(kind, id))!
      if (verdict.problems.length > 0 || !isObject(file)) continue
      const mine = claims(file)
      const clashes = mine.filter((c) => held.has(c.key))
      for (const c of clashes) verdict.problems.push({ path: c.path, rule: 'duplicate', message: `${c.what.charAt(0).toUpperCase()}${c.what.slice(1)} is in ${held.get(c.key)} too, and Cantrip keeps only that one.` })
      if (clashes.length > 0) any = true
      else for (const c of mine) held.set(c.key, id)
    }
    if (any) return true
  }
  return false
}

// ---------- What Cantrip reports and lets stand ----------

const applied = (calls: Json | undefined): string[] => flat(calls).flatMap((c) => (full(String(c.piece)) === 'cantrip:status' && typeof c.status === 'string' ? [full(c.status)] : []))
const holds = (calls: Json | undefined, piece: string): boolean => flat(calls).some((c) => full(String(c.piece)) === piece)

function reports(world: World, out: Map<string, Verdict>): void {
  const kept = (kind: Kind): [string, JsonObject][] =>
    [...(world.files.get(kind) ?? [])]
      .toSorted(([a], [b]) => compareIds(a, b))
      .flatMap(([id, f]) => (isObject(f) && out.get(keyOf(kind, id))!.problems.length === 0 ? [[id, f] as [string, JsonObject]] : []))
  const note = (kind: Kind, id: string, path: Path, message: string) => out.get(keyOf(kind, id))!.notes.push({ path, rule: 'report', message })

  const sources = kept('curio_source')
  const results = kept('curio_result')
  for (const [id] of kept('named_effect')) {
    const makes = sources.filter(([, s]) => s.effect === id)
    const adds = results.filter(([, r]) => r.effect === id)
    if (makes.length === 0) note('named_effect', id, [], 'No curio source makes it, so its results do nothing.')
    if (adds.length === 0) note('named_effect', id, [], 'No curio result adds to it, so its sources do nothing.')
    const damaging = adds.filter(([, r]) => holds(r.do, 'cantrip:damage'))
    for (const [again] of damaging.slice(1)) note('curio_result', again, ['do'], `${damaging[0]![0]} deals damage for the same effect already: by your own rules one result does, and the others do something else.`)
    for (const [rid, r] of adds)
      for (const [sid, s] of makes) {
        const what = waitsFor(s, r)
        if (what) note('curio_result', rid, ['do'], `It ${what}, which its own source ${sid} waits for: a result never brings about its source’s condition.`)
      }
  }

  const permanent = new Set(kept('status').flatMap(([id, s]) => (texts(s.groups).length > 0 && s.duration === 'permanent' ? [id] : [])))
  const actions = (list: Json | undefined) => (Array.isArray(list) ? list.flatMap((t) => (isObject(t) && Array.isArray(t.do) ? t.do : [])) : [])
  const calls: [Kind, (f: JsonObject) => Json | undefined, Path][] = [
    ['spell', (f) => f.cast, ['cast']],
    ['pair', (f) => [...(isObject(f.add_children) ? Object.values(f.add_children).flat() : []), ...actions(f.triggers)], []],
    ['enchantment', (f) => f.break_effect, ['break_effect']],
    ['named_effect', (f) => f.deliver, ['deliver']],
    ['curio_result', (f) => f.do, ['do']],
    ['kind', (f) => actions(f.triggers), ['triggers']],
    ['type', (f) => actions(f.triggers), ['triggers']],
    ['species', (f) => actions(f.triggers), ['triggers']],
  ]
  for (const [kind, of, path] of calls) for (const [id, f] of kept(kind)) for (const s of new Set(applied(of(f)))) if (permanent.has(s)) note(kind, id, path, `It gives ${s}, a hold that never ends, so no clarity follows.`)
}

/** What of a result brings about the thing its effect's source waits for, if anything. */
function waitsFor(source: JsonObject, result: JsonObject): string | undefined {
  const gives = new Set(applied(result.do))
  const match = isObject(source.match) ? source.match : {}
  const on = short(full(String(source.on)))
  const waited = new Set(typeof match.target_status === 'string' ? [match.target_status] : texts(match.target_status))
  if (on === 'status_applied' || on === 'status_ended') {
    if (typeof match.status === 'string') waited.add(match.status)
    else gives.forEach((s) => waited.add(s))
  }
  for (const s of [...waited].toSorted(compareIds)) if (gives.has(s)) return `gives ${s}`
  if ((on === 'ward_lost' || on === 'warded') && holds(result.do, 'cantrip:ward')) return 'gives a ward'
  if (on === 'healed' && holds(result.do, 'cantrip:heal')) return 'heals'
}

/** Whether a problem lies at a place or anywhere inside it. */
export const problemsUnder = (problems: readonly Problem[], path: Path): Problem[] => problems.filter((p) => isUnder(p.path, path))
export { listsOf }
