// The editor's files on disk, for the dev server and the tests: reading them
// all, and writing a save. A save is refused whole where a file changed since
// it was opened, or where Cantrip would refuse one of the files it writes.
import { existsSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { isObject } from '../components/editor/pointer.ts'
import { parseJsonText } from '../components/editor/json-text.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { fromDataPath, kindWord, type Kind } from './data.ts'
import { keyOf, readWorld } from './rules.ts'
import { langBroken, LANG_FILE, PACK_DATA, parsed, STAVES_FILE, stavesOf, worldOf, writable, type Change, type DiskFile, type DiskState } from './state.ts'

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

export type SaveAnswer = { ok: true } | { ok: false; status: number; error: string; /** Files that are not as they were when they were opened. */ stale?: string[] }

/** Whether a request's body is a list of changes; anything else is refused before a file is touched. */
export const isChanges = (v: unknown): v is Change[] =>
  Array.isArray(v) && v.length > 0 && v.length <= 200 && v.every((c) => isObject(c) && typeof c.file === 'string' && (c.before === null || typeof c.before === 'string') && (c.after === null || typeof c.after === 'string'))

let temp = 0
export function saveToDisk(root: string, changes: readonly Change[]): SaveAnswer {
  const no = (status: number, error: string, stale?: string[]): SaveAnswer => ({ ok: false, status, error: `${error} Nothing was saved.`, ...(stale && { stale }) })
  const at = changes.map((c) => writable(c.file))
  const outside = changes.filter((_, i) => at[i] === null)
  if (outside.length > 0) return no(400, `The editor does not write ${outside.map((c) => c.file).join(', ')}.`)
  if (new Set(changes.map((c) => c.file)).size < changes.length) return no(400, 'A file stands twice in one save.')

  const now = (file: string) => (existsSync(join(root, file)) ? read(join(root, file)) : null)
  const stale = changes.filter((c) => now(c.file) !== c.before).map((c) => c.file)
  if (stale.length > 0) return no(409, `Changed outside the editor since you opened ${stale.length === 1 ? 'it' : 'them'}: ${stale.join(', ')}.`, stale)

  // What the author was shown is checked once more, against the files as they are now.
  const state = readDisk(root)
  const files = state.files.filter((f) => f.own || !changes.some((c) => c.file === f.path))
  const written: [Kind, string][] = []
  for (const [i, c] of changes.entries()) {
    const is = at[i]!
    if (c.after === null) {
      if (typeof is === 'string') return no(400, `${c.file} can't be taken out.`)
      continue
    }
    const value = parsed(c.after)
    if ('broken' in value) return no(422, `${c.file} would not be JSON: ${value.broken}`)
    if (is === 'lang') {
      const broken = langBroken(c.before ?? '')
      if (broken) return no(422, `${c.file} can't be read as it stands, so it is left alone: ${broken}`)
      if (!isObject(value.value) || !Object.values(value.value).every((v) => typeof v === 'string')) return no(422, 'The language file holds texts only.')
    } else if (is === 'staves') {
      const staves = stavesOf(c.after)
      if (!Array.isArray(staves)) return no(422, `${c.file}: ${staves.broken}`)
    } else {
      files.push({ path: c.file, ...is, text: c.after, own: false })
      written.push([is.kind, is.id])
    }
  }
  const reading = readWorld(worldOf({ ...state, files }))
  for (const [kind, id] of written) {
    const first = reading.get(keyOf(kind, id))?.problems[0]
    if (first) return no(422, `Cantrip would refuse the ${kindWord(kind)} ${id}: ${first.message}`)
  }

  // All texts lie beside their files before the first one takes its place.
  const moves: { change: Change; beside: string; file: string }[] = []
  const done: Change[] = []
  try {
    for (const change of changes)
      if (change.after !== null) {
        const file = join(root, change.file)
        const beside = `${file}.${process.pid}.${++temp}.tmp`
        mkdirSync(dirname(file), { recursive: true })
        moves.push({ change, beside, file })
        writeFileSync(beside, change.after, 'utf8')
      }
    for (const { change, beside, file } of moves) {
      renameSync(beside, file)
      done.push(change)
    }
    for (const change of changes)
      if (change.after === null) {
        rmSync(join(root, change.file))
        done.push(change)
      }
  } catch (e) {
    const why = `Could not write: ${e instanceof Error ? e.message : String(e)}.`
    for (const { beside } of moves) works(() => rmSync(beside, { force: true }))
    // One file that can't be written (another program holds it open) is no reason to save half of them.
    const left = done.filter((c) => !works(() => (c.before === null ? rmSync(join(root, c.file)) : writeFileSync(join(root, c.file), c.before, 'utf8'))))
    if (left.length === 0) return no(500, why)
    return { ok: false, status: 500, error: `${why} ${left.length === 1 ? 'This file is' : 'These files are'} saved all the same, and could not be put back: ${left.map((c) => c.file).join(', ')}. Nothing else was saved.` }
  }
  return { ok: true }
}
function works(f: () => void): boolean {
  try {
    f()
    return true
  } catch {
    return false
  }
}

