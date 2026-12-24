// The editor's files on disk, for the dev server and the tests: reading them
// all, and what a save may write (components/editor/saves.ts writes it): only
// files that Cantrip would not refuse.
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { isObject } from '../components/editor/pointer.ts'
import { parseJsonText } from '../components/editor/json-text.ts'
import { saveFiles, type Desk, type FileChange, type SaveAnswer } from '../components/editor/saves.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { fromDataPath, kindWord, type Kind } from './data.ts'
import { keyOf, readWorld } from './rules.ts'
import { langBroken, LANG_FILE, PACK_DATA, parsed, STAVES_FILE, stavesOf, worldOf, writable, type DiskFile, type DiskState } from './state.ts'

const CANTRIP_DATA = 'suite/cantrip/src/main/resources/data'
const OWN_LANG = 'suite/cantrip/src/main/resources/assets/cantrip/lang/en_us.json'
const read = (path: string): string => readFileSync(path, 'utf8')
const slashes = (path: string): string => path.replaceAll('\\', '/')

function jsonUnder(folder: string): string[] {
  return existsSync(folder) ? readdirSync(folder, { recursive: true, encoding: 'utf8' }).map(slashes).filter((f) => f.endsWith('.json')).toSorted() : []
}

/** Cantrip's files under a data folder, whatever the namespace. */
export function dataFiles(root: string, folder: string, own: boolean): DiskFile[] {
  const at = join(root, folder)
  return !existsSync(at)
    ? []
    : readdirSync(at, { withFileTypes: true })
        .filter((d) => d.isDirectory())
        .flatMap((ns) =>
          jsonUnder(join(at, ns.name, 'cantrip')).flatMap((f): DiskFile[] => {
            const rel = `${ns.name}/cantrip/${f}`
            const is = fromDataPath(rel)
            return is ? [{ path: `${folder}/${rel}`, ...is, text: read(join(at, rel)), own }] : []
          }),
        )
}

/** Cantrip's schemas and Heddle's, by their path from suite/, so that a `$ref` between them is followed. */
export function readSchemas(root: string): SchemaFiles {
  return Object.fromEntries(
    ['cantrip', 'heddle'].flatMap((mod) =>
      jsonUnder(join(root, 'suite', mod, 'schemas'))
        .filter((f) => f.endsWith('.schema.json'))
        .map((f) => [`${mod}/schemas/${f}`, parseJsonText(read(join(root, 'suite', mod, 'schemas', f))) as SchemaNode]),
    ),
  )
}

/** One ID a line; the pack's own that came after the last export stand in extra-ids*.txt. */
function readLists(root: string): DiskState['lists'] {
  const dumps = join(root, 'reference/dumps')
  const lines = (name: string): string[] | null => (existsSync(join(dumps, name)) ? read(join(dumps, name)).split(/\r?\n/).map((l) => l.trim()).filter((l) => l !== '' && !l.startsWith('//')) : null)
  const extra = existsSync(dumps) ? readdirSync(dumps).filter((f) => /^extra-ids.*\.txt$/.test(f)).flatMap((f) => (lines(f) ?? []).map((l) => l.split(/\s/)[0]!).filter((l) => /^[a-z0-9_.-]+:/.test(l))) : []
  const withExtra = (name: string) => {
    const own = lines(name)
    return own && [...new Set([...own, ...extra])]
  }
  return { item: withExtra('item.txt'), block: withExtra('block.txt'), entity_type: withExtra('entity_type.txt'), tag: lines('tag-names.txt')?.map((t) => t.replace(/^#/, '')) ?? null }
}

export function readDisk(root: string): DiskState {
  const staves = join(root, STAVES_FILE)
  return {
    version: /^mod_version\s*=\s*(\S+)/m.exec(read(join(root, 'suite/cantrip/gradle.properties')))?.[1] ?? '?',
    schemas: readSchemas(root),
    files: [...dataFiles(root, CANTRIP_DATA, true), ...dataFiles(root, PACK_DATA, false)],
    lang: read(join(root, LANG_FILE)),
    ownLang: read(join(root, OWN_LANG)),
    staves: existsSync(staves) ? read(staves) : null,
    lists: readLists(root),
  }
}

/** The files with some changed, and which of them those are. */
function changed(state: DiskState, changes: readonly FileChange[]): { state: DiskState; written: [Kind, string][] } {
  const files = state.files.filter((f) => f.own || !changes.some((c) => c.file === f.path))
  const written: [Kind, string][] = []
  for (const c of changes) {
    const is = writable(c.file)
    if (c.after === null || is === null || typeof is === 'string') continue
    files.push({ path: c.file, ...is, text: c.after, own: false })
    written.push([is.kind, is.id])
  }
  return { state: { ...state, files }, written }
}

/** What the author was shown is checked once more, against the files as they are now. */
function judge(root: string, changes: readonly FileChange[]): { status: number; error: string } | null {
  const no = (error: string, status = 422) => ({ status, error })
  for (const c of changes) {
    const is = writable(c.file)
    if (c.after === null) {
      if (typeof is === 'string') return no(`${c.file} can't be taken out.`, 400)
      continue
    }
    const value = parsed(c.after)
    if ('broken' in value) return no(`${c.file} would not be JSON: ${value.broken}`)
    if (is === 'lang') {
      const broken = langBroken(c.before ?? '')
      if (broken) return no(`${c.file} can't be read as it stands, so it is left alone: ${broken}`)
      if (!isObject(value.value) || !Object.values(value.value).every((v) => typeof v === 'string')) return no('the language file holds texts only.')
    } else if (is === 'staves') {
      const staves = stavesOf(c.after)
      if (!Array.isArray(staves)) return no(`${c.file}: ${staves.broken}`)
    }
  }
  const next = changed(readDisk(root), changes)
  const reading = readWorld(worldOf(next.state))
  for (const [kind, id] of next.written) {
    const first = reading.get(keyOf(kind, id))?.problems[0]
    if (first) return no(`Cantrip would refuse the ${kindWord(kind)} ${id}: ${first.message}`)
  }
  return null
}

/** What the editor may save, and where; components/editor/saves.ts does it. */
export const deskOf = (root: string): Desk => ({
  root,
  name: 'magic',
  mayWrite: (file) => writable(file) !== null,
  judge: (changes) => judge(root, changes),
  warn: () => {
    const state = readDisk(root)
    const refused = (of: DiskState) => [...readWorld(worldOf(of))].filter(([, v]) => v.problems.length > 0)
    const now = new Set(refused(state).map(([key]) => key))
    return (changes) =>
      refused(changed(state, changes).state)
        .filter(([key]) => !now.has(key))
        .map(([key, v]) => `Cantrip would refuse the ${kindWord(key.split(' ')[0] as Kind)} ${key.split(' ')[1]}: ${v.problems[0]!.message}`)
  },
})
export const saveToDisk = (root: string, changes: unknown): SaveAnswer => saveFiles(deskOf(root), changes)
