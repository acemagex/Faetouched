// The garden's files on disk, for the dev server (server.ts): what the tab is given, and what it may save. A save is checked
// here again, whatever the page sent: only the garden's own files, and only a garden the mod would load.
//
// Only Node's own modules, so disk.test.ts runs it as it is.
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { parseJsonText } from '../components/editor/json-text.ts'
import { sameJson, type Json } from '../components/editor/pointer.ts'
import type { Desk, FileChange, Refused } from '../components/editor/saves.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { ART } from './art.ts'
import { openGarden, written, type Opened, type Place, type Texts } from './garden.ts'
import { check } from './problems.ts'

/** Everything the tab needs, in one answer. */
export interface Loaded {
  texts: Texts
  /** Trellis's schemas by their path from suite/. */
  schemas: SchemaFiles
  /** Plant and weed models by ID: the pack's own art, and Trellis's stand-ins. */
  models: Record<string, Json>
  /** The items of the last registry dump. */
  items: string[]
}
export type SaveReply = { ok: true; texts: Texts } | Refused

const TRELLIS = 'suite/trellis/'
const ITEMS = 'reference/dumps/item.txt'

const below = (root: string, folder: string, end: string): string[] =>
  existsSync(join(root, folder))
    ? readdirSync(join(root, folder), { recursive: true, encoding: 'utf8' })
        .map((f) => f.replaceAll('\\', '/'))
        .filter((f) => f.endsWith(end))
        .sort()
    : []
const text = (root: string, file: string) => readFileSync(join(root, file), 'utf8')

export function readTexts(root: string, place: Place): Texts {
  const files = [...below(root, place.data, '.json').map((f) => place.data + f), ...[place.lang, place.known].filter((f) => f !== undefined && existsSync(join(root, f)))] as string[]
  return Object.fromEntries(files.map((f) => [f, text(root, f)]))
}

export const readSchemas = (root: string): SchemaFiles =>
  Object.fromEntries(below(root, `${TRELLIS}schemas`, '.schema.json').map((f) => [`trellis/schemas/${f}`, parseJsonText(text(root, `${TRELLIS}schemas/${f}`)) as SchemaNode]))

export const readItems = (root: string): string[] =>
  existsSync(join(root, ITEMS))
    ? text(root, ITEMS)
        .split(/\r?\n/)
        // air is in the dump, and to Trellis no item (TrellisData.isItem)
        .filter((l) => l.includes(':') && l !== 'minecraft:air')
    : []

/** `faetouched:trellis/plant/dewcap_0` and its JSON, from every namespace of an assets folder; one that is no JSON is no model. */
function readModels(root: string, assets: string): Record<string, Json> {
  const out: Record<string, Json> = {}
  for (const f of below(root, assets, '.json')) {
    const m = /^([^/]+)\/models\/(trellis\/(?:plant|weed)\/.+)\.json$/.exec(f)
    if (!m) continue
    try {
      out[`${m[1]}:${m[2]}`] = parseJsonText(text(root, assets + f))
    } catch {
      out[`${m[1]}:${m[2]}`] = null
    }
  }
  return out
}

export const load = (root: string, place: Place): Loaded => ({
  texts: readTexts(root, place),
  schemas: readSchemas(root),
  models: { ...readModels(root, `${TRELLIS}src/main/resources/assets/`), ...readModels(root, ART) },
  items: readItems(root),
})

/** A garden file the editor may write: a plant's or a pairs file, of a name the game can load; the two lists only where they are. */
function mayWrite(place: Place, file: string): boolean {
  if (file === place.lang || file === place.known) return true
  const inside = file.startsWith(place.data) ? file.slice(place.data.length) : ''
  // no part begins with a dot, so none leads out of the folder
  return /^(species|pairs)(\/[a-z0-9_-][a-z0-9_.-]*)+\.json$/.test(inside)
}

/** Why the garden can't take a save, over the files as they are now; null: it can. */
function judge(root: string, place: Place, changes: readonly FileChange[]): { status: number; error: string } | null {
  const no = (error: string) => ({ status: 422, error })
  const texts = readTexts(root, place)
  // what the files would say is opened as the page opens it: written back, it must be the same change and nothing more
  const opened = openGarden(place, changed(texts, changes))
  // a file that can't be read already, and that this save leaves alone, is no reason to refuse it
  const bad = opened.broken.find((b) => changes.some((c) => c.file === b.file))
  if (bad) return no(`${bad.file} would be no JSON (${bad.message}).`)
  const again = written(place, texts, opened.garden)
  const other = changes.find((c) => {
    const a = again.find((x) => x.file === c.file)
    return a === undefined || (a.after === null) !== (c.after === null) || (c.after !== null && !sameJson(parseJsonText(c.after), parseJsonText(a.after!)))
  })
  if (other || again.length !== changes.length) return no(`${(other ?? again.find((a) => !changes.some((c) => c.file === a.file)))!.file} would change in a way that is not the garden's.`)
  const [first] = checker(root, place)(opened)
  return first === undefined ? null : no(first)
}

function changed(texts: Texts, changes: readonly FileChange[]): Texts {
  const next: Texts = { ...texts }
  for (const c of changes) {
    if (c.after === null) delete next[c.file]
    else next[c.file] = c.after
  }
  return next
}

/** Says what is wrong in a garden; the schemas and the items are read once for all that it is asked about. */
function checker(root: string, place: Place): (opened: Opened) => string[] {
  const schemas = readSchemas(root)
  const items = new Set(readItems(root))
  return ({ garden, rest, broken }) => check(place, schemas, garden, rest, (i) => items.has(i), broken.map((b) => b.file)).problems.map((p) => `${p.path.join(' / ')}: ${p.message}`)
}

/** What the tab may save, and where; components/editor/saves.ts does it. */
export const deskOf = (root: string, place: Place): Desk => ({
  root,
  name: 'garden',
  mayWrite: (file) => mayWrite(place, file),
  judge: (changes) => judge(root, place, changes),
  warn: () => {
    const texts = readTexts(root, place)
    const problems = checker(root, place)
    const now = new Set(problems(openGarden(place, texts)))
    return (changes) => problems(openGarden(place, changed(texts, changes))).filter((p) => !now.has(p))
  },
})

/** The pack's own texture of a model (`faetouched:block/dewcap`), or null: Minecraft's are not in the repository. */
export function textureFile(root: string, id: string): string | null {
  const m = /^([a-z0-9_.-]+):([a-z0-9_-]+(?:\/[a-z0-9_-]+)*)$/.exec(id)
  if (!m || /^\.+$/.test(m[1])) return null
  const file = join(root, ART, m[1], 'textures', `${m[2]}.png`)
  return existsSync(file) ? file : null
}
