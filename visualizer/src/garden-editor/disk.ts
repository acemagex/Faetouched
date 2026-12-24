// The garden's files on disk, for the dev server (server.ts): what the tab is given, and one save. A save is checked here
// again, whatever the page sent: only the garden's own files, only over the text the page started from, and only a garden
// the mod would load. All files of a save are written, or none.
//
// Only Node's own modules, so disk.test.ts runs it as it is.
import { existsSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { parseJsonText } from '../components/editor/json-text.ts'
import { isObject, sameJson, type Json } from '../components/editor/pointer.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { ART } from './art.ts'
import { openGarden, written, type FileChange, type Place, type Texts } from './garden.ts'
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
export type Saved = { ok: true; texts: Texts } | { ok: false; error: string; /** The files are no longer what the page started from. */ stale?: true }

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

const isChange = (v: unknown): v is FileChange => isObject(v) && typeof v.file === 'string' && [v.before, v.after].every((t) => t === null || typeof t === 'string')

let temp = 0

export function save(root: string, place: Place, sent: unknown): Saved {
  const no = (error: string): Saved => ({ ok: false, error })
  if (!isObject(sent) || !Array.isArray(sent.changes) || sent.changes.length === 0 || !sent.changes.every(isChange)) return no('Nothing was saved: the page sent no list of files.')
  const changes = sent.changes as unknown as FileChange[]
  const barred = changes.find((c) => !mayWrite(place, c.file))
  if (barred) return no(`Nothing was saved: ${barred.file} is not one of the garden's files.`)

  const texts = readTexts(root, place)
  const stale = changes.filter((c) => (texts[c.file] ?? null) !== c.before)
  if (stale.length > 0) return { ok: false, stale: true, error: `Nothing was saved: ${stale.map((c) => c.file).join(', ')} changed on disk since this page read ${stale.length === 1 ? 'it' : 'them'}.` }

  // what the files would say is opened as the page opens it: written back, it must be the same change and nothing more
  const next: Texts = { ...texts }
  for (const c of changes) {
    if (c.after === null) delete next[c.file]
    else next[c.file] = c.after
  }
  const opened = openGarden(place, next)
  // a file that can't be read already, and that this save leaves alone, is no reason to refuse it
  const bad = opened.broken.find((b) => changes.some((c) => c.file === b.file))
  if (bad) return no(`Nothing was saved: ${bad.file} would be no JSON (${bad.message}).`)
  const again = written(place, texts, opened.garden)
  const other = changes.find((c) => {
    const a = again.find((x) => x.file === c.file)
    return a === undefined || (a.after === null) !== (c.after === null) || (c.after !== null && !sameJson(parseJsonText(c.after), parseJsonText(a.after!)))
  })
  if (other || again.length !== changes.length) return no(`Nothing was saved: ${(other ?? again.find((a) => !changes.some((c) => c.file === a.file)))!.file} would change in a way that is not the garden's.`)
  const items = new Set(readItems(root))
  const { problems } = check(place, readSchemas(root), opened.garden, opened.rest, (i) => items.has(i), opened.broken.map((b) => b.file))
  if (problems.length > 0) return no(`Nothing was saved: ${problems[0].path.join(' / ')}: ${problems[0].message}`)

  // every new text first beside its file, then all in place; whatever fails, what was there comes back
  const laid: { from: string; to: string }[] = []
  let at = ''
  const done: FileChange[] = []
  try {
    for (const c of changes) {
      if (c.after === null) continue
      at = c.file
      const to = join(root, c.file)
      const from = `${to}.${process.pid}.${++temp}.tmp`
      mkdirSync(dirname(to), { recursive: true })
      laid.push({ from, to })
      writeFileSync(from, c.after)
    }
    for (const c of changes) {
      at = c.file
      const to = join(root, c.file)
      if (c.after === null) rmSync(to)
      else renameSync(laid.find((l) => l.to === to)!.from, to)
      done.push(c)
    }
  } catch (e) {
    const stuck = done.filter((c) => !putBack(root, c)).map((c) => c.file)
    const why = `${at} can't be written; perhaps another program holds it open (${e instanceof Error ? e.message : String(e)}).`
    return no(stuck.length === 0 ? `Nothing was saved: ${why}` : `The save stopped half way: ${why} These files already have their new text and could not be put back: ${stuck.join(', ')}. Git has them as they were committed.`)
  } finally {
    for (const l of laid) {
      try {
        rmSync(l.from, { force: true })
      } catch {
        // left behind beside the file: the game reads only names that end in .json
      }
    }
  }
  return { ok: true, texts: readTexts(root, place) }
}

/** One file as it was before the save; false where that fails too. */
function putBack(root: string, c: FileChange): boolean {
  try {
    if (c.before === null) rmSync(join(root, c.file), { force: true })
    else writeFileSync(join(root, c.file), c.before)
    return true
  } catch {
    return false
  }
}

/** The pack's own texture of a model (`faetouched:block/dewcap`), or null: Minecraft's are not in the repository. */
export function textureFile(root: string, id: string): string | null {
  const m = /^([a-z0-9_.-]+):([a-z0-9_-]+(?:\/[a-z0-9_-]+)*)$/.exec(id)
  if (!m || /^\.+$/.test(m[1])) return null
  const file = join(root, ART, m[1], 'textures', `${m[2]}.png`)
  return existsSync(file) ? file : null
}
