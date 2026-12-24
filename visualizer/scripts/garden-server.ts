// The dev server's side of the Garden tab: gives the page the pack's garden files and the plants' models, and writes
// what the author saves.
//
//   GET  /__garden             every garden data file, the language files that name plants, and which plant models exist
//   GET  /__garden/items       every item's ID (reference/dumps/item.txt), for what a plant leaves
//   GET  /__garden/art/<path>  a model or texture under an assets folder: the pack's own, then Trellis's, then
//                              vanilla's out of the client jar on this computer (read, never copied)
//   POST /__garden/save        { changes: [{ path, before, after }] }: all of them or none
//
// A save is refused when a file is not one the editor may write, when it is no longer as the page knew it (changed by
// hand, in the game's folder or in another window), when a language file would change in more than plants' names, and
// when the mod's reader would refuse a plant or a pair in it.
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import type { IncomingMessage, ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { readGarden } from '../src/shared/garden/defs.ts'
import { ASSETS, DATA, gardenFiles, mayWrite, onlyNamesDiffer, placeOf, type Texts } from '../src/shared/garden/files.ts'

export type SaveChange = { path: string; before: string | null; after: string | null }
export type GardenLoad = { texts: Texts; models: string[] }
export type SaveAnswer = { ok: true; load: GardenLoad } | { ok: false; error: string; load?: GardenLoad }

const TRELLIS = 'suite/trellis/src/main/resources/assets'
const MAX_BODY = 4_000_000
const VANILLA_JAR = path.join(os.homedir(), 'AppData', 'Roaming', 'PrismLauncher', 'libraries', 'com', 'mojang', 'minecraft', '1.21.1', 'minecraft-1.21.1-client.jar')

function filesUnder(dir: string): string[] {
  if (!fs.existsSync(dir)) return []
  return fs.readdirSync(dir, { withFileTypes: true, recursive: true }).filter((e) => e.isFile()).map((e) => path.join(e.parentPath, e.name))
}

const slashes = (p: string) => p.replaceAll('\\', '/')

export function loadGarden(root: string): GardenLoad {
  const texts: Record<string, string> = {}
  const models: string[] = []
  const take = (file: string) => {
    const p = slashes(path.relative(root, file))
    if (placeOf(p)) texts[p] = fs.readFileSync(file, 'utf8')
  }
  const folders = (dir: string) => (fs.existsSync(dir) ? fs.readdirSync(dir, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name) : [])
  for (const ns of folders(path.join(root, DATA))) for (const f of filesUnder(path.join(root, DATA, ns, 'trellis'))) take(f)
  for (const ns of folders(path.join(root, ASSETS))) {
    const language = path.join(root, ASSETS, ns, 'lang', 'en_us.json')
    if (fs.existsSync(language)) take(language)
    const under = path.join(root, ASSETS, ns, 'models')
    for (const f of filesUnder(path.join(under, 'trellis', 'plant'))) if (f.endsWith('.json')) models.push(`${ns}:${slashes(path.relative(under, f)).slice(0, -5)}`)
  }
  return { texts, models: models.sort() }
}

/** Writes every change or none of them, and says why not in words for the page. */
export function saveGarden(root: string, changes: readonly SaveChange[]): SaveAnswer {
  const now = loadGarden(root)
  const no = (error: string): SaveAnswer => ({ ok: false, error, load: now })
  const after: Record<string, string> = { ...now.texts }
  for (const c of changes) {
    if (!mayWrite(c.path)) return no(`${c.path} is no file this editor may write.`)
    if ((now.texts[c.path] ?? null) !== c.before) return no(`${c.path} has changed on disk since it was read, so nothing was saved. Take the new version in, then make the change again.`)
    if (placeOf(c.path)!.what === 'language' && (c.after === null || !onlyNamesDiffer(c.before ?? undefined, c.after))) return no(`${c.path}: the editor may change plants' names in it and nothing else.`)
    if (c.after === null) delete after[c.path]
    else after[c.path] = c.after
  }
  const { files, broken } = gardenFiles(after)
  const ours = new Set(changes.map((c) => c.path))
  const spoilt = broken.find((b) => ours.has(b.path))
  if (spoilt) return no(`${spoilt.path} would be no JSON: ${spoilt.message}`)
  // only what this save brings in: a fault that was there before must not stop the mending of another
  const before = new Set(readGarden(gardenFiles(now.texts).files, { begin: false }).refused)
  const refused = readGarden(files, { begin: false }).refused.filter((r) => !before.has(r))
  if (refused.length) return no(`Trellis would refuse this, so nothing was saved:\n${refused.join('\n')}`)

  const written: SaveChange[] = []
  try {
    for (const c of changes) {
      put(path.join(root, c.path), c.after)
      written.push(c)
    }
  } catch (e) {
    for (const c of written.reverse()) put(path.join(root, c.path), c.before)
    return no(`Could not write, and everything is as it was: ${e instanceof Error ? e.message : String(e)}`)
  }
  return { ok: true, load: loadGarden(root) }
}

let count = 0

function put(file: string, text: string | null) {
  if (text === null) {
    fs.rmSync(file, { force: true })
    return
  }
  fs.mkdirSync(path.dirname(file), { recursive: true })
  const beside = `${file}.${process.pid}.${++count}.tmp`
  try {
    fs.writeFileSync(beside, text, 'utf8')
    fs.renameSync(beside, file)
  } catch (e) {
    fs.rmSync(beside, { force: true })
    throw e
  }
}

let vanilla: Promise<Record<string, Uint8Array>> | undefined

/** Vanilla's block textures; the unzipping library is fetched only here, so that the tests need nothing installed. */
async function vanillaBlocks(): Promise<Record<string, Uint8Array>> {
  if (!fs.existsSync(VANILLA_JAR)) return {}
  const { unzipSync } = await import('fflate')
  return unzipSync(fs.readFileSync(VANILLA_JAR), { filter: (f) => /^assets\/minecraft\/textures\/block\/[a-z0-9_]+\.png$/.test(f.name) })
}

/** `<namespace>/models/….json` or `<namespace>/textures/….png`, from the first place that has it. */
export async function art(root: string, wanted: string): Promise<{ type: string; bytes: Uint8Array } | null> {
  if (!/^[a-z0-9_.-]+\/(models\/[a-z0-9_./-]+\.json|textures\/[a-z0-9_./-]+\.png)$/.test(wanted) || wanted.split('/').includes('..')) return null
  const type = wanted.endsWith('.png') ? 'image/png' : 'application/json'
  for (const from of [ASSETS, TRELLIS]) {
    const file = path.join(root, from, wanted)
    if (fs.existsSync(file)) return { type, bytes: fs.readFileSync(file) }
  }
  if (!wanted.startsWith('minecraft/textures/block/')) return null
  vanilla ??= vanillaBlocks()
  const bytes = (await vanilla)[`assets/${wanted}`]
  return bytes ? { type, bytes } : null
}

function changesOf(body: string): SaveChange[] | null {
  const o = JSON.parse(body) as { changes?: unknown }
  if (!Array.isArray(o.changes) || o.changes.length === 0) return null
  const text = (v: unknown) => v === null || typeof v === 'string'
  const fine = o.changes.every((c: unknown) => {
    const x = c as Partial<SaveChange> | null
    return typeof x === 'object' && x !== null && typeof x.path === 'string' && text(x.before) && text(x.after)
  })
  const paths = new Set(o.changes.map((c: SaveChange) => c.path))
  return fine && paths.size === o.changes.length ? (o.changes as SaveChange[]) : null
}

export function gardenServer(root: string): Plugin {
  const json = (res: ServerResponse, body: unknown, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const save = (req: IncomingMessage, res: ServerResponse) => {
    const origin = req.headers.origin
    if (origin && !/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) return json(res, { ok: false, error: 'origin' }, 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (chunk: Buffer) => {
      bytes += chunk.length
      if (bytes <= MAX_BODY) chunks.push(chunk)
    })
    req.on('end', () => {
      if (bytes > MAX_BODY) return json(res, { ok: false, error: 'That is more than one save may hold.' }, 413)
      let changes: SaveChange[] | null
      try {
        changes = changesOf(Buffer.concat(chunks).toString('utf8'))
      } catch {
        changes = null
      }
      if (!changes) return json(res, { ok: false, error: 'The page sent something that is no save.' }, 400)
      try {
        const answer = saveGarden(root, changes)
        return json(res, answer, answer.ok ? 200 : 409)
      } catch (e) {
        return json(res, { ok: false, error: e instanceof Error ? e.message : String(e) }, 500)
      }
    })
  }
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    const url = req.url?.split('?')[0] ?? ''
    if (!url.startsWith('/__garden')) return next()
    if (url === '/__garden/save' && req.method === 'POST') return save(req, res)
    if (req.method !== 'GET') return next()
    if (url === '/__garden') return json(res, loadGarden(root))
    if (url === '/__garden/items') {
      const dump = path.join(root, 'reference', 'dumps', 'item.txt')
      return json(res, fs.existsSync(dump) ? fs.readFileSync(dump, 'utf8').split(/\r?\n/).filter(Boolean) : [])
    }
    if (url.startsWith('/__garden/art/')) {
      void art(root, decodeURIComponent(url.slice('/__garden/art/'.length))).then(
        (found) => {
          res.statusCode = found ? 200 : 404
          if (found) res.setHeader('Content-Type', found.type)
          res.setHeader('Cache-Control', 'no-cache')
          res.end(found ? Buffer.from(found.bytes) : undefined)
        },
        (e: unknown) => json(res, { error: String(e) }, 500),
      )
      return
    }
    next()
  }
  return {
    name: 'faetouched-garden',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}
