// The Magic tab (B-234): the author's design for Cantrip's parts, kept in
// visualizer/magic-system.json (in git) for an AI session to read later.
// Shared by the dev server (vite.config.ts applies every change here before it
// writes the file) and the browser (src/lib/magic-store.ts applies the same
// changes to its own copy at once, src/tabs/magic.tsx shows them).
//
// Everything in the file is the author's own text: sections hold entries,
// entries hold fields, and a field is a label and its text. No field types, no
// required fields, nothing pre-filled.
import { z } from 'zod'

// --- Sections ------------------------------------------------------------------------------

/** The six kinds of part, in the order the tab and the file show them. */
export const SECTION_KEYS = ['frames', 'woods', 'gems', 'glyphs', 'enchantments', 'curios'] as const

export const SectionKey = z.enum(SECTION_KEYS)
export type SectionKey = z.infer<typeof SectionKey>

export const SECTION_META: Record<SectionKey, { label: string; one: string; prefix: string }> = {
  frames: { label: 'Frames', one: 'frame', prefix: 'frame' },
  woods: { label: 'Woods', one: 'wood', prefix: 'wood' },
  gems: { label: 'Gems', one: 'gem', prefix: 'gem' },
  glyphs: { label: 'Glyphs', one: 'glyph', prefix: 'glyph' },
  enchantments: { label: 'Enchantments', one: 'enchantment', prefix: 'enchantment' },
  curios: { label: 'Curios', one: 'curio', prefix: 'curio' },
}

// --- The file ------------------------------------------------------------------------------

// Loose objects: a key added to the file by hand is kept on the next save, never dropped.
export const MagicField = z.looseObject({
  label: z.string(),
  text: z.string(),
})
export type MagicField = z.infer<typeof MagicField>

export const MagicEntry = z.looseObject({
  /** `<prefix>-<n>`, given once and never reused, so a renamed entry keeps its id. */
  id: z.string().regex(/^[a-z]+-[1-9][0-9]*$/),
  name: z.string(),
  fields: z.array(MagicField),
})
export type MagicEntry = z.infer<typeof MagicEntry>

export const MagicSection = z.looseObject({
  /** "Notes for this kind": rules that hold for every entry of the section. */
  notes: z.string(),
  entries: z.array(MagicEntry),
  /** The number the next new entry's id takes; kept so a deleted entry's id is never given again. */
  nextId: z.number().int().min(1).default(1),
})
export type MagicSection = z.infer<typeof MagicSection>

export const MAGIC_ABOUT = "The author's design for the magic system's parts. Every value is his own text."

export const MagicFile = z
  .looseObject({
    version: z.literal(1),
    about: z.string(),
    sections: z.looseObject({
      frames: MagicSection,
      woods: MagicSection,
      gems: MagicSection,
      glyphs: MagicSection,
      enchantments: MagicSection,
      curios: MagicSection,
    }),
  })
  .superRefine((file, ctx) => {
    const seen = new Set<string>()
    for (const key of SECTION_KEYS) {
      for (const e of file.sections[key].entries) {
        if (seen.has(e.id)) ctx.addIssue({ code: 'custom', message: `Entry id "${e.id}" is used twice`, path: ['sections', key] })
        seen.add(e.id)
      }
    }
  })
export type MagicFile = z.infer<typeof MagicFile>

/** The file as it starts: six empty sections. */
export function emptyMagicFile(): MagicFile {
  const section = (): MagicSection => ({ notes: '', entries: [], nextId: 1 })
  return {
    version: 1,
    about: MAGIC_ABOUT,
    sections: {
      frames: section(),
      woods: section(),
      gems: section(),
      glyphs: section(),
      enchantments: section(),
      curios: section(),
    },
  }
}

/** The file as written to disk: two-space indentation and a final newline, so git diffs read well. */
export function serializeMagicFile(file: MagicFile): string {
  return JSON.stringify(file, null, 2) + '\n'
}

/** Answer of GET /__magic. */
export interface MagicLoadResponse {
  file: MagicFile | null
  broken: boolean
  error?: string
}

// --- Changes -------------------------------------------------------------------------------

const Name = z.string().max(500)
const Text = z.string().max(200_000)
const Id = z.string().min(1).max(100)
const Index = z.number().int().min(0)
const Dir = z.enum(['up', 'down'])

/** One change the author makes. Fields are addressed by their place in the entry. */
export const MagicMutation = z.discriminatedUnion('op', [
  z.object({ op: z.literal('add_entry'), section: SectionKey, name: Name }),
  z.object({ op: z.literal('rename_entry'), section: SectionKey, id: Id, name: Name }),
  z.object({ op: z.literal('duplicate_entry'), section: SectionKey, id: Id }),
  z.object({ op: z.literal('move_entry'), section: SectionKey, id: Id, dir: Dir }),
  z.object({ op: z.literal('delete_entry'), section: SectionKey, id: Id }),
  z.object({ op: z.literal('add_field'), section: SectionKey, id: Id }),
  z.object({ op: z.literal('set_field'), section: SectionKey, id: Id, index: Index, label: Name.optional(), text: Text.optional() }),
  z.object({ op: z.literal('move_field'), section: SectionKey, id: Id, index: Index, dir: Dir }),
  z.object({ op: z.literal('delete_field'), section: SectionKey, id: Id, index: Index }),
  z.object({ op: z.literal('copy_labels'), section: SectionKey, id: Id, from: Id }),
  z.object({ op: z.literal('set_notes'), section: SectionKey, notes: Text }),
])
export type MagicMutation = z.infer<typeof MagicMutation>

/** POST /__magic/mutate: changes applied in order; one that is refused is skipped, the rest still apply. */
export const MagicMutateRequest = z.object({ mutations: z.array(MagicMutation).min(1).max(500) })
export type MagicMutateRequest = z.infer<typeof MagicMutateRequest>

export type MagicMutateResponse =
  | { ok: true; file: MagicFile; refused: { index: number; error: string }[] }
  | { ok: false; error: string; file?: MagicFile }

export type MagicApplyResult = { ok: true; file: MagicFile; created?: string } | { ok: false; error: string }

/** A label is one line: line breaks typed or pasted into it become spaces. */
export function oneLine(s: string): string {
  return s.replace(/\r\n|\r|\n/g, ' ')
}

function labelKey(s: string): string {
  return s.trim().toLowerCase()
}

/** The next id for a section: never one in use, never one below its counter. */
function nextEntryId(file: MagicFile, section: SectionKey): { id: string; nextId: number } {
  const prefix = SECTION_META[section].prefix
  const used = new Set<string>()
  let n = file.sections[section].nextId
  for (const key of SECTION_KEYS) {
    for (const e of file.sections[key].entries) {
      used.add(e.id)
      const m = /^([a-z]+)-([0-9]+)$/.exec(e.id)
      if (m && m[1] === prefix) n = Math.max(n, Number(m[2]) + 1)
    }
  }
  while (used.has(`${prefix}-${n}`)) n++
  return { id: `${prefix}-${n}`, nextId: n + 1 }
}

function withSection(file: MagicFile, key: SectionKey, section: MagicSection): MagicFile {
  return { ...file, sections: { ...file.sections, [key]: section } }
}

function withEntries(file: MagicFile, key: SectionKey, entries: MagicEntry[], nextId?: number): MagicFile {
  const cur = file.sections[key]
  return withSection(file, key, { ...cur, entries, ...(nextId !== undefined ? { nextId } : {}) })
}

function swap<T>(list: readonly T[], i: number, j: number): T[] {
  const out = list.slice()
  const t = out[i]
  out[i] = out[j]
  out[j] = t
  return out
}

/**
 * Applies one change to a copy of the file; the file passed in is never changed.
 * A change naming a section, entry or field that isn't there is refused.
 */
export function applyMagicMutation(file: MagicFile, mutation: MagicMutation): MagicApplyResult {
  const key = mutation.section
  if (!(SECTION_KEYS as readonly string[]).includes(key)) return { ok: false, error: `There is no section "${String(key)}"` }
  const section = file.sections[key]

  if (mutation.op === 'set_notes') {
    return { ok: true, file: withSection(file, key, { ...section, notes: mutation.notes }) }
  }

  if (mutation.op === 'add_entry') {
    const name = oneLine(mutation.name).trim()
    if (!name) return { ok: false, error: 'An entry needs a name' }
    const { id, nextId } = nextEntryId(file, key)
    const entry: MagicEntry = { id, name, fields: [] }
    return { ok: true, file: withEntries(file, key, [...section.entries, entry], nextId), created: id }
  }

  const at = section.entries.findIndex((e) => e.id === mutation.id)
  if (at < 0) return { ok: false, error: `There is no entry "${mutation.id}" in ${SECTION_META[key].label}` }
  const entry = section.entries[at]
  const setEntry = (next: MagicEntry): MagicFile => {
    const entries = section.entries.slice()
    entries[at] = next
    return withEntries(file, key, entries)
  }
  const fieldAt = (index: number) => (index < entry.fields.length ? entry.fields[index] : undefined)
  const noField = (index: number) => ({ ok: false as const, error: `"${entry.name}" has no field ${index + 1}` })

  switch (mutation.op) {
    case 'rename_entry': {
      const name = oneLine(mutation.name).trim()
      if (!name) return { ok: false, error: 'An entry needs a name' }
      return { ok: true, file: setEntry({ ...entry, name }) }
    }
    case 'duplicate_entry': {
      const { id, nextId } = nextEntryId(file, key)
      const copy: MagicEntry = { ...entry, id, name: `${entry.name} (copy)`, fields: entry.fields.map((f) => ({ ...f })) }
      const entries = [...section.entries.slice(0, at + 1), copy, ...section.entries.slice(at + 1)]
      return { ok: true, file: withEntries(file, key, entries, nextId), created: id }
    }
    case 'move_entry': {
      const to = mutation.dir === 'up' ? at - 1 : at + 1
      if (to < 0 || to >= section.entries.length) return { ok: false, error: `"${entry.name}" is already ${mutation.dir === 'up' ? 'first' : 'last'}` }
      return { ok: true, file: withEntries(file, key, swap(section.entries, at, to)) }
    }
    case 'delete_entry':
      return { ok: true, file: withEntries(file, key, section.entries.filter((_, i) => i !== at)) }
    case 'add_field':
      return { ok: true, file: setEntry({ ...entry, fields: [...entry.fields, { label: '', text: '' }] }) }
    case 'set_field': {
      const field = fieldAt(mutation.index)
      if (!field) return noField(mutation.index)
      if (mutation.label === undefined && mutation.text === undefined) return { ok: false, error: 'Nothing to change' }
      const next: MagicField = {
        ...field,
        ...(mutation.label !== undefined ? { label: oneLine(mutation.label) } : {}),
        ...(mutation.text !== undefined ? { text: mutation.text } : {}),
      }
      const fields = entry.fields.slice()
      fields[mutation.index] = next
      return { ok: true, file: setEntry({ ...entry, fields }) }
    }
    case 'move_field': {
      if (!fieldAt(mutation.index)) return noField(mutation.index)
      const to = mutation.dir === 'up' ? mutation.index - 1 : mutation.index + 1
      if (to < 0 || to >= entry.fields.length) return { ok: false, error: `That field is already ${mutation.dir === 'up' ? 'first' : 'last'}` }
      return { ok: true, file: setEntry({ ...entry, fields: swap(entry.fields, mutation.index, to) }) }
    }
    case 'delete_field': {
      if (!fieldAt(mutation.index)) return noField(mutation.index)
      return { ok: true, file: setEntry({ ...entry, fields: entry.fields.filter((_, i) => i !== mutation.index) }) }
    }
    case 'copy_labels': {
      if (mutation.from === entry.id) return { ok: false, error: 'An entry cannot copy its own fields' }
      const from = section.entries.find((e) => e.id === mutation.from)
      if (!from) return { ok: false, error: `There is no entry "${mutation.from}" in ${SECTION_META[key].label}` }
      // Labels this entry already has are not added twice.
      const have = new Set(entry.fields.map((f) => labelKey(f.label)))
      const added: MagicField[] = []
      for (const f of from.fields) {
        const k = labelKey(f.label)
        if (!k || have.has(k)) continue
        have.add(k)
        added.push({ label: f.label, text: '' })
      }
      return { ok: true, file: setEntry({ ...entry, fields: [...entry.fields, ...added] }) }
    }
  }
}

/** Applies changes in order, skipping (and reporting) any that are refused. */
export function applyMagicMutations(
  file: MagicFile,
  mutations: readonly MagicMutation[],
): { file: MagicFile; refused: { index: number; error: string }[] } {
  let cur = file
  const refused: { index: number; error: string }[] = []
  mutations.forEach((m, index) => {
    const r = applyMagicMutation(cur, m)
    if (r.ok) cur = r.file
    else refused.push({ index, error: r.error })
  })
  return { file: cur, refused }
}

// --- Helpers for the tab -------------------------------------------------------------------

/** Labels used by the section's other entries, first use first, each once (for the label box's suggestions). */
export function labelSuggestions(section: MagicSection, exceptId: string): string[] {
  const out: string[] = []
  const seen = new Set<string>()
  for (const e of section.entries) {
    if (e.id === exceptId) continue
    for (const f of e.fields) {
      const k = labelKey(f.label)
      if (!k || seen.has(k)) continue
      seen.add(k)
      out.push(f.label.trim())
    }
  }
  return out
}

/** How many labels `copy_labels` from `from` would add to `entry`. */
export function labelsToCopy(entry: MagicEntry, from: MagicEntry): number {
  const have = new Set(entry.fields.map((f) => labelKey(f.label)))
  let n = 0
  for (const f of from.fields) {
    const k = labelKey(f.label)
    if (!k || have.has(k)) continue
    have.add(k)
    n++
  }
  return n
}

/** Whether two changes edit the same text, so the newer can replace the older before either is sent. */
export function sameTextTarget(a: MagicMutation, b: MagicMutation): boolean {
  if (a.op === 'set_notes' && b.op === 'set_notes') return a.section === b.section
  if (a.op === 'set_field' && b.op === 'set_field') return a.section === b.section && a.id === b.id && a.index === b.index
  return false
}

/** Folds a newer text change into an older one aimed at the same text (see sameTextTarget). */
export function mergeTextChange(older: MagicMutation, newer: MagicMutation): MagicMutation {
  if (older.op === 'set_field' && newer.op === 'set_field') {
    return {
      ...older,
      ...(newer.label !== undefined ? { label: newer.label } : {}),
      ...(newer.text !== undefined ? { text: newer.text } : {}),
    }
  }
  return newer
}
