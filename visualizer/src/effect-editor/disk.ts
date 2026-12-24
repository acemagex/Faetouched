// The effect files on disk, for the dev server and the tests: reading them all,
// and what a save of them may not do. The shared saves.ts does the writing.
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { parseJsonText } from '../components/editor/json-text.ts'
import { saveFiles, type Desk, type FileChange, type SaveAnswer } from '../components/editor/saves.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { problemsOf, type Kind } from './rules.ts'
import { fromAssetPath, PACK_ASSETS, parsed, worldOf, writable, type DiskFile, type DiskState } from './state.ts'

interface Is {
  kind: Kind
  id: string
}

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

/** The files with some changed, and which of them those are. */
function changed(state: DiskState, changes: readonly FileChange[]): { state: DiskState; written: Is[] } {
  const files: DiskFile[] = state.files.filter((f) => !changes.some((c) => c.file === f.path))
  const written: Is[] = []
  for (const c of changes) {
    const is = writable(c.file)
    if (c.after === null || !is) continue
    files.push({ path: c.file, ...is, text: c.after, own: false })
    written.push(is)
  }
  return { state: { ...state, files }, written }
}

/** What the author was shown is checked once more, against the files as they are now. */
function judge(root: string, changes: readonly FileChange[]): { status: number; error: string } | null {
  const no = (error: string) => ({ status: 422, error })
  for (const c of changes) {
    const value = c.after === null ? undefined : parsed(c.after)
    if (value && 'broken' in value) return no(`${c.file} would not be JSON: ${value.broken}`)
  }
  const next = changed(readDisk(root), changes)
  const world = worldOf(next.state)
  for (const { kind, id } of next.written) {
    const first = problemsOf(world, kind, (kind === 'effect' ? world.effects : world.layers).get(id)!, id)[0]
    if (first) return no(`Heddle would refuse the ${kind} ${id}: ${first.message}`)
  }
  return null
}

/** What Heddle refuses among these files, by its name. */
function refused(state: DiskState): Map<string, string> {
  const world = worldOf(state)
  return new Map(
    (['effect', 'layer'] as const).flatMap((kind) =>
      [...(kind === 'effect' ? world.effects : world.layers)].flatMap(([id, value]): [string, string][] => {
        const first = problemsOf(world, kind, value, id)[0]
        return first ? [[`${kind} ${id}`, first.message]] : []
      }),
    ),
  )
}

/** What the editor may save, and where; components/editor/saves.ts does it. */
export const deskOf = (root: string): Desk => ({
  root,
  name: 'effects',
  mayWrite: (file) => writable(file) !== null,
  judge: (changes) => judge(root, changes),
  warn: () => {
    const state = readDisk(root)
    const now = refused(state)
    return (changes) => [...refused(changed(state, changes).state)].filter(([key]) => !now.has(key)).map(([key, why]) => `Heddle would refuse the ${key}: ${why}`)
  },
})
export const saveToDisk = (root: string, changes: unknown): SaveAnswer => saveFiles(deskOf(root), changes)
