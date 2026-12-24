import { spawn } from 'node:child_process'
import fs from 'node:fs'
import { createRequire } from 'node:module'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import type { ServerResponse } from 'node:http'
import { defineConfig, type Connect, type Plugin } from 'vite'
import { z } from 'zod'
import { isShotFile, manualFile, Pick, Picks, ShotsLog, type ShotsState } from './src/shared/biome-shots.ts'
import { applyCastMutation, CastFile, CastMutation, type CastLoadResponse } from './src/shared/cast.ts'
import { applyMagicMutations, MagicFile, MagicMutateRequest, serializeMagicFile, type MagicLoadResponse, type MagicMutateResponse } from './src/shared/magic.ts'
import { dataFilesPlugin } from './server/files-plugin.ts'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

const HERE = path.dirname(fileURLToPath(import.meta.url))
// Icon Exporter's PNGs stay where the game wrote them (git-ignored); the app
// reads them at /icons/<file> instead of copying 39,000 files.
const ICONS = path.resolve(HERE, '..', 'minecraft', 'icon-exports-x32')

function serveIcons(): Plugin {
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (!req.url?.startsWith('/icons/')) return next()
    const name = decodeURIComponent(req.url.slice('/icons/'.length).split('?')[0])
    const file = path.join(ICONS, name)
    if (path.dirname(file) !== ICONS || !fs.existsSync(file)) {
      res.statusCode = 404
      return res.end()
    }
    res.setHeader('Content-Type', 'image/png')
    res.setHeader('Cache-Control', 'max-age=86400')
    fs.createReadStream(file)
      .on('error', () => {
        res.statusCode = 500
        res.end()
      })
      .pipe(res)
  }
  return {
    name: 'faetouched-icons',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

// Biome shots (B-024) stay where the game wrote them, minecraft/screenshots/
// (git-ignored), served at /biome-shots/<file>. GET /__biome-shots gives the
// review page the run log and the picks; POST /__biome-picks { biome, pick }
// saves one pick ("manual", "disable", { file, crop }, or null to clear) to
// biome-picks.json, which is in git and which the data build reads.
const SHOTS = path.resolve(HERE, '..', 'minecraft', 'screenshots')
const SHOTS_LOG = path.resolve(HERE, '..', 'minecraft', 'local', 'visualizer', 'biome-shots.json')
const PICKS = path.resolve(HERE, 'biome-picks.json')

function biomeShots(): Plugin {
  const json = (res: ServerResponse, body: unknown, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const state = (): ShotsState => {
    const raw = readJson(SHOTS_LOG)
    const log = raw ? ShotsLog.safeParse(raw) : undefined
    const picks = Picks.safeParse(fs.existsSync(PICKS) ? readJson(PICKS) : {})
    const ids = Object.keys(log?.success ? log.data.biomes : {})
    return {
      log: log?.success ? log.data : null,
      picks: picks.success ? picks.data : {},
      picksBroken: !picks.success,
      manual: ids.filter((id) => fs.existsSync(path.join(SHOTS, manualFile(id)))),
    }
  }
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url?.startsWith('/biome-shots/')) {
      const name = decodeURIComponent(req.url.slice('/biome-shots/'.length).split('?')[0])
      const file = path.join(SHOTS, name)
      if (!isShotFile(name) || !fs.existsSync(file)) {
        res.statusCode = 404
        return res.end()
      }
      res.setHeader('Content-Type', 'image/png')
      res.setHeader('Cache-Control', 'no-cache') // a re-run overwrites a shot under the same name
      return void fs
        .createReadStream(file)
        .on('error', () => {
          res.statusCode = 500
          res.end()
        })
        .pipe(res)
    }
    if (req.url === '/__biome-shots' && req.method === 'GET') return json(res, state())
    if (req.url === '/__biome-picks' && req.method === 'POST') {
      const origin = req.headers.origin
      if (origin && !/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) return json(res, { error: 'origin' }, 403)
      let body = ''
      req.on('data', (b: Buffer) => (body += b))
      req.on('end', () => {
        const parsed = z.object({ biome: z.string().min(1), pick: Pick.nullable() }).safeParse((() => { try { return JSON.parse(body) } catch { return undefined } })())
        if (!parsed.success || (parsed.data.pick !== null && typeof parsed.data.pick === 'object' && !isShotFile(parsed.data.pick.file))) return json(res, { error: 'bad request' }, 400)
        // Saving over a file that can't be read would lose every pick in it.
        const current = state()
        if (current.picksBroken) return json(res, { error: 'biome-picks.json is unreadable' }, 409)
        const picks = current.picks
        if (parsed.data.pick === null) delete picks[parsed.data.biome]
        else picks[parsed.data.biome] = parsed.data.pick
        // Sorted keys keep the file's diffs small.
        const sorted = Object.fromEntries(Object.entries(picks).sort(([a], [b]) => a.localeCompare(b)))
        fs.writeFileSync(PICKS, JSON.stringify(sorted, null, 2) + '\n')
        json(res, state())
      })
      return
    }
    next()
  }
  return {
    name: 'faetouched-biome-shots',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

// The game's export and the data built from it, for the header's data-age
// badge: GET /__data/status compares the export's own time with the one the
// build recorded; POST /__data/rebuild runs `npm run data` (dev server only).
const EXPORT_META = path.resolve(HERE, '..', 'minecraft', 'local', 'visualizer', 'meta.json')
const BUILT_META = path.resolve(HERE, 'public', 'data', 'meta.json')

function readJson(file: string): Record<string, unknown> | undefined {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8')) as Record<string, unknown>
  } catch {
    return undefined
  }
}

function dataStatus(): Plugin {
  let running: Promise<{ ok: boolean; output: string }> | undefined
  const rebuild = () =>
    (running ??= new Promise<{ ok: boolean; output: string }>((done) => {
      const child = spawn(process.execPath, ['scripts/build-data.ts'], { cwd: HERE })
      let output = ''
      child.stdout.on('data', (b: Buffer) => (output += b))
      child.stderr.on('data', (b: Buffer) => (output += b))
      child.on('error', (e) => done({ ok: false, output: String(e) }))
      child.on('close', (code) => done({ ok: code === 0, output: output.slice(-4000) }))
    }).finally(() => (running = undefined)))
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    const send = (body: unknown) => {
      res.setHeader('Content-Type', 'application/json')
      res.setHeader('Cache-Control', 'no-store')
      res.end(JSON.stringify(body))
    }
    if (req.url === '/__data/status' && req.method === 'GET') {
      const exported = readJson(EXPORT_META)?.exported_at
      const built = readJson(BUILT_META)
      return send({ exportedAt: typeof exported === 'string' ? exported : null, builtFrom: built?.exportedAt ?? null, builtAt: built?.builtAt ?? null, rebuilding: !!running })
    }
    if (req.url === '/__data/rebuild' && req.method === 'POST') {
      // Only the app itself: another page open in the browser could post here too.
      const origin = req.headers.origin
      if (origin && !/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) {
        res.statusCode = 403
        return res.end()
      }
      return void rebuild().then(send)
    }
    next()
  }
  return { name: 'faetouched-data-status', configureServer: (server) => void server.middlewares.use(handler) }
}

// The job board (B-215): GET /__board gives what the Board tab shows, POST /__board
// does one thing for the author. Both are tools/board-page.js's, the board's own
// code, read when the server starts: restart it after a change there. Only this
// page may post, since what is posted here is the author's word; and no other page
// may hold it in a frame (server.headers below), where a click could be stolen.
const boardPage = createRequire(import.meta.url)('../tools/board-page.js') as { view(): unknown; act(body: unknown): string; Refused: new () => Error }

function jobBoard(): Plugin {
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url !== '/__board') return next()
    const json = (body: unknown, status = 200) => {
      res.statusCode = status
      res.setHeader('Content-Type', 'application/json')
      res.setHeader('Cache-Control', 'no-store')
      res.end(JSON.stringify(body))
    }
    const failed = (e: unknown) => json({ ok: false, text: e instanceof Error ? e.message : String(e) }, e instanceof boardPage.Refused || e instanceof SyntaxError ? 400 : 500)
    if (req.method === 'GET') {
      try {
        return json(boardPage.view())
      } catch (e) {
        return failed(e)
      }
    }
    if (req.method !== 'POST') return json({ ok: false, text: 'GET or POST' }, 405)
    // The page itself, by its own address: Vite has checked that the Host is this computer's.
    if (!req.headers.host || req.headers.origin !== `http://${req.headers.host}`) return json({ ok: false, text: 'only the page itself may post' }, 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (c: Buffer) => {
      bytes += c.length
      if (bytes <= 65_536) chunks.push(c)
    })
    req.on('end', () => {
      if (bytes > 65_536) return json({ ok: false, text: 'That is too long.' }, 413)
      try {
        json({ ok: true, text: boardPage.act(JSON.parse(Buffer.concat(chunks).toString('utf8'))) })
      } catch (e) {
        failed(e)
      }
    })
  }
  return {
    name: 'faetouched-board',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

// Cast & places planner (B-198): the author's structured notes for every NPC,
// mob, boss, faction, structure, biome, feature and rule, stored in
// visualizer/cast-and-places.json (in git). GET /__cast returns the validated
// file; POST /__cast/mutate applies one narrow mutation (changed fields, meta,
// add or delete), checks per-entry revision to stop stale tabs overwriting
// newer edits, and writes atomically via a temp file + rename.
const CAST_FILE = path.resolve(HERE, 'cast-and-places.json')
const CAST_MAX_BODY = 1_048_576
let castTmpSeq = 0

function writeJsonAtomic(target: string, data: unknown) {
  const tmp = `${target}.${process.pid}.${++castTmpSeq}.tmp`
  try {
    fs.writeFileSync(tmp, JSON.stringify(data, null, 2) + '\n', 'utf8')
    fs.renameSync(tmp, target)
  } catch (err) {
    try {
      if (fs.existsSync(tmp)) fs.unlinkSync(tmp)
    } catch {
      // ignore cleanup failure; original error is more informative
    }
    throw err
  }
}

function castAndPlaces(): Plugin {
  const json = (res: ServerResponse, body: unknown, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const readCast = (): CastLoadResponse => {
    if (!fs.existsSync(CAST_FILE)) return { file: null, broken: false }
    let raw: unknown
    try {
      raw = JSON.parse(fs.readFileSync(CAST_FILE, 'utf8'))
    } catch (e) {
      return { file: null, broken: true, error: e instanceof Error ? e.message : String(e) }
    }
    const parsed = CastFile.safeParse(raw)
    if (!parsed.success) return { file: null, broken: true, error: z.prettifyError(parsed.error) }
    return { file: parsed.data, broken: false }
  }
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url === '/__cast' && req.method === 'GET') return json(res, readCast())
    if (req.url === '/__cast/mutate' && req.method === 'POST') {
      const origin = req.headers.origin
      if (origin && !/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) {
        return json(res, { ok: false, error: 'origin' }, 403)
      }
      const chunks: Buffer[] = []
      let bytes = 0
      let tooBig = false
      req.on('data', (chunk: Buffer) => {
        bytes += chunk.length
        if (bytes > CAST_MAX_BODY) {
          tooBig = true
          return
        }
        chunks.push(chunk)
      })
      req.on('end', () => {
        if (tooBig) return json(res, { ok: false, error: 'Request too large' }, 413)
        let body: unknown
        try {
          body = JSON.parse(Buffer.concat(chunks).toString('utf8'))
        } catch {
          return json(res, { ok: false, error: 'Malformed JSON body' }, 400)
        }
        const parsed = CastMutation.safeParse(body)
        if (!parsed.success) {
          return json(res, { ok: false, error: `Invalid request: ${z.prettifyError(parsed.error)}` }, 400)
        }
        // Never overwrite a missing or unreadable file.
        const current = readCast()
        if (current.broken) return json(res, { ok: false, error: 'cast-and-places.json is unreadable, so nothing was saved' }, 409)
        if (!current.file) return json(res, { ok: false, error: 'cast-and-places.json does not exist' }, 409)

        const applied = applyCastMutation(current.file, parsed.data, new Date().toISOString())
        if (applied.status !== 200) return json(res, applied.result, applied.status)
        try {
          writeJsonAtomic(CAST_FILE, applied.next)
        } catch (e) {
          return json(res, { ok: false, error: `Could not write file: ${e instanceof Error ? e.message : String(e)}` }, 500)
        }
        return json(res, applied.result, 200)
      })
      return
    }
    next()
  }
  return {
    name: 'faetouched-cast-and-places',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

// The Magic tab (B-234): the author's design for Cantrip's parts, stored in
// visualizer/magic-system.json (in git) for an AI session to read later.
// GET /__magic returns the validated file; POST /__magic/mutate { mutations }
// applies the changes in order with the same function the browser uses
// (src/shared/magic.ts), skipping and reporting any that name a section, entry
// or field that isn't there, and writes atomically. A file that fails to parse
// is reported and never overwritten.
const MAGIC_FILE = path.resolve(HERE, 'magic-system.json')
const MAGIC_MAX_BODY = 1_048_576
let magicTmpSeq = 0

function magicSystem(): Plugin {
  const json = (res: ServerResponse, body: MagicLoadResponse | MagicMutateResponse, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const readMagic = (): MagicLoadResponse => {
    if (!fs.existsSync(MAGIC_FILE)) return { file: null, broken: true, error: 'visualizer/magic-system.json does not exist (git holds the last committed copy).' }
    let raw: unknown
    try {
      raw = JSON.parse(fs.readFileSync(MAGIC_FILE, 'utf8'))
    } catch (e) {
      return { file: null, broken: true, error: e instanceof Error ? e.message : String(e) }
    }
    const parsed = MagicFile.safeParse(raw)
    if (!parsed.success) return { file: null, broken: true, error: z.prettifyError(parsed.error) }
    return { file: parsed.data, broken: false }
  }
  const writeMagic = (file: MagicFile) => {
    const tmp = `${MAGIC_FILE}.${process.pid}.${++magicTmpSeq}.tmp`
    try {
      fs.writeFileSync(tmp, serializeMagicFile(file), 'utf8')
      fs.renameSync(tmp, MAGIC_FILE)
    } catch (err) {
      try {
        if (fs.existsSync(tmp)) fs.unlinkSync(tmp)
      } catch {
        // ignore cleanup failure; the original error is more informative
      }
      throw err
    }
  }
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url === '/__magic' && req.method === 'GET') return json(res, readMagic())
    if (req.url === '/__magic/mutate' && req.method === 'POST') {
      const origin = req.headers.origin
      if (origin && !/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) return json(res, { ok: false, error: 'origin' }, 403)
      const chunks: Buffer[] = []
      let bytes = 0
      req.on('data', (chunk: Buffer) => {
        bytes += chunk.length
        if (bytes <= MAGIC_MAX_BODY) chunks.push(chunk)
      })
      req.on('end', () => {
        if (bytes > MAGIC_MAX_BODY) return json(res, { ok: false, error: 'Request too large' }, 413)
        let body: unknown
        try {
          body = JSON.parse(Buffer.concat(chunks).toString('utf8'))
        } catch {
          return json(res, { ok: false, error: 'Malformed JSON body' }, 400)
        }
        const parsed = MagicMutateRequest.safeParse(body)
        if (!parsed.success) return json(res, { ok: false, error: `Invalid request: ${z.prettifyError(parsed.error)}` }, 400)
        // Never save over a missing or unreadable file.
        const current = readMagic()
        if (current.broken || !current.file) return json(res, { ok: false, error: `magic-system.json is unreadable, so nothing was saved: ${current.error ?? ''}` }, 409)
        const applied = applyMagicMutations(current.file, parsed.data.mutations)
        if (applied.refused.length < parsed.data.mutations.length) {
          try {
            writeMagic(applied.file)
          } catch (e) {
            return json(res, { ok: false, error: `Could not write the file: ${e instanceof Error ? e.message : String(e)}` }, 500)
          }
        }
        return json(res, { ok: true, file: applied.file, refused: applied.refused })
      })
      return
    }
    next()
  }
  return {
    name: 'faetouched-magic-system',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

// The editors (src/editor/): each reads and writes one mod's data files by that mod's own
// schemas. An editor adds its source here; AGENTS.md, "Editors", says how.
const EDITORS: Parameters<typeof dataFilesPlugin>[0] = []

export default defineConfig({
  plugins: [react(), tailwindcss(), serveIcons(), dataStatus(), biomeShots(), castAndPlaces(), magicSystem(), jobBoard(), dataFilesPlugin(EDITORS)],
  resolve: { alias: { '@': path.resolve(HERE, 'src') } },
  server: {
    port: 5178,
    strictPort: true,
    headers: { 'X-Frame-Options': 'DENY', 'Content-Security-Policy': "frame-ancestors 'none'" },
    // Tailwind scans every file here for class names, and a change to a scanned
    // file that is no module reloads the page: without this, each save of the
    // cast and magic tabs (and their temp files) would reload it under the author's typing.
    watch: { ignored: ['**/cast-and-places.json*', '**/magic-system.json*', '**/.saves/**'] },
    // The schema validator is shared with tools/suite-schemas.js.
    fs: { allow: [HERE, path.resolve(HERE, '..', 'tools', 'lib')] },
  },
})
