// The effect files on disk, for the dev server and the tests: reading them all,
// and writing a save. A save is refused whole where a file changed since it was
// opened, or where Heddle would refuse one of the files it writes.
import { existsSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { isObject } from '../components/editor/pointer.ts'
import { parseJsonText } from '../components/editor/json-text.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { problemsOf } from './rules.ts'
import { fromAssetPath, PACK_ASSETS, parsed, worldOf, writable, type Change, type DiskFile, type DiskState } from './state.ts'

const read = (path: string): string => readFileSync(path, 'utf8')
const foldersIn = (at: string): string[] =>
  existsSync(at)
    ? readdirSync(at, { withFileTypes: true })
        .filter((d) => d.isDirectory())
        .map((d) => d.name)
    : []

/** The files under a folder with an ending, that ending taken off. */
function under(folder: string, ending: string): string[] {
  if (!existsSync(folder)) return []
  return readdirSync(folder, { recursive: true, encoding: 'utf8' })
    .filter((f) => f.endsWith(ending))
    .map((f) => f.replaceAll('\\', '/').slice(0, -ending.length))
    .toSorted()
}

export function readSchemas(root: string): SchemaFiles {
  const at = join(root, 'suite/heddle/schemas')
  return Object.fromEntries(under(at, '.schema.json').map((f) => [`heddle/schemas/${f}.schema.json`, parseJsonText(read(join(at, `${f}.schema.json`))) as SchemaNode]))
}

export function readDisk(root: string): DiskState {
  const state: DiskState = { schemas: readSchemas(root), files: [], sprites: [], photon: [] }
  const assets = [...foldersIn(join(root, 'suite')).map((mod) => `suite/${mod}/src/main/resources/assets`), PACK_ASSETS]
  for (const folder of assets)
    for (const ns of foldersIn(join(root, folder))) {
      const at = join(root, folder, ns)
      for (const kind of ['heddle_effects', 'heddle_layers'])
        for (const f of under(join(at, kind), '.json')) {
          const path = `${ns}/${kind}/${f}.json`
          const is = fromAssetPath(path)
          if (is) state.files.push({ path: `${folder}/${path}`, ...is, text: read(join(root, folder, path)), own: folder !== PACK_ASSETS })
        }
      state.sprites.push(...under(join(at, 'textures/particle'), '.png').map((f) => `${ns}:${f}`))
      state.photon.push(...under(join(at, 'fx'), '.fx').map((f) => `${ns}:${f}`))
    }
  return state
}

export type SaveAnswer = { ok: true } | { ok: false; status: number; error: string; /** Files that are not as they were when they were opened. */ stale?: string[]; /** Some of the files were written before it went wrong. */ partly?: boolean }

/** Whether a request's body is a list of changes; anything else is refused before a file is touched. */
export const isChanges = (v: unknown): v is Change[] =>
  Array.isArray(v) && v.length > 0 && v.length <= 200 && v.every((c) => isObject(c) && typeof c.file === 'string' && (c.before === null || typeof c.before === 'string') && (c.after === null || typeof c.after === 'string'))

/** Puts a file in its place. Windows refuses that while a program has the old one open, as the game has for a moment. */
export function putInPlace(from: string, to: string, rename = renameSync): void {
  for (let left = 25; ; left--)
    try {
      return rename(from, to)
    } catch (e) {
      if (left === 0 || !['EPERM', 'EACCES', 'EBUSY'].includes((e as NodeJS.ErrnoException).code ?? '')) throw e
      Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 20)
    }
}

let temp = 0
export function saveToDisk(root: string, changes: readonly Change[]): SaveAnswer {
  const no = (status: number, error: string, stale?: string[]) => ({ ok: false as const, status, error, ...(stale && { stale }) })
  const outside = changes.filter((c) => writable(c.file) === null)
  if (outside.length > 0) return no(400, `The editor does not write ${outside.map((c) => c.file).join(', ')}.`)
  if (new Set(changes.map((c) => c.file)).size < changes.length) return no(400, 'A file stands twice in one save.')
  const now = (file: string) => (existsSync(join(root, file)) ? read(join(root, file)) : null)
  const stale = changes.filter((c) => now(c.file) !== c.before).map((c) => c.file)
  if (stale.length > 0) return no(409, `Changed outside the editor since you opened ${stale.length === 1 ? 'it' : 'them'}: ${stale.join(', ')}.`, stale)

  // What the author was shown is checked once more, against the files as they are now.
  const state = readDisk(root)
  const files: DiskFile[] = state.files.filter((f) => !changes.some((c) => c.file === f.path))
  for (const c of changes) {
    if (c.after === null) continue
    const value = parsed(c.after)
    if ('broken' in value) return no(422, `${c.file} would not be JSON: ${value.broken}`)
    files.push({ path: c.file, ...writable(c.file)!, text: c.after, own: false })
  }
  const world = worldOf({ ...state, files })
  for (const c of changes) {
    if (c.after === null) continue
    const { kind, id } = writable(c.file)!
    const first = problemsOf(world, kind, (kind === 'effect' ? world.effects : world.layers).get(id)!, id)[0]
    if (first) return no(422, `Heddle would refuse the ${kind} ${id}: ${first.message}`)
  }

  // All texts lie beside their files before the first one takes its place; the game looks at .json files only.
  const moves: [string, string][] = []
  let done = 0
  try {
    for (const c of changes) {
      if (c.after === null) continue
      const file = join(root, c.file)
      const beside = `${file}.${process.pid}.${++temp}.tmp`
      mkdirSync(dirname(file), { recursive: true })
      moves.push([beside, file])
      writeFileSync(beside, c.after, 'utf8')
    }
    for (const [from, to] of moves) {
      putInPlace(from, to)
      done++
    }
    for (const c of changes)
      if (c.after === null && c.before !== null) {
        rmSync(join(root, c.file))
        done++
      }
  } catch (e) {
    for (const [from] of moves) rmSync(from, { force: true })
    const why = `Could not write: ${e instanceof Error ? e.message : String(e)}.`
    return done === 0 ? no(500, why) : { ...no(500, `${why} ${done} of ${changes.length} files were saved before it.`), partly: true }
  }
  return { ok: true }
}
