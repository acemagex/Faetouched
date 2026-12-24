// The Garden tab's part of the dev server: GET /__garden gives the garden's files, POST /__garden/save writes a save
// (disk.ts checks it), GET /__garden/texture?id=<namespace>:<path> gives a texture of the pack's own plant art. Only the
// page itself may save.
import { createReadStream } from 'node:fs'
import type { ServerResponse } from 'node:http'
import { fileURLToPath } from 'node:url'
import type { Connect, Plugin } from 'vite'
import { load, save, textureFile, type Saved } from './disk.ts'
import { PACK } from './garden.ts'

const ROOT = fileURLToPath(new URL('../../../', import.meta.url))
const MOST_BYTES = 4_194_304

export function gardenEditor(): Plugin {
  const json = (res: ServerResponse, body: unknown, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const refuse = (res: ServerResponse, error: string, status: number) => json(res, { ok: false, error } satisfies Saved, status)
  const failed = (res: ServerResponse, e: unknown) => refuse(res, e instanceof Error ? e.message : String(e), 500)

  const handler: Connect.NextHandleFunction = (req, res, next) => {
    const url = new URL(req.url ?? '/', 'http://localhost')
    if (url.pathname === '/__garden/texture' && req.method === 'GET') {
      const file = textureFile(ROOT, url.searchParams.get('id') ?? '')
      if (!file) {
        res.statusCode = 404
        return res.end()
      }
      res.setHeader('Content-Type', 'image/png')
      res.setHeader('Cache-Control', 'no-cache') // the author draws over it
      return void createReadStream(file)
        .on('error', () => res.destroy())
        .pipe(res)
    }
    if (url.pathname === '/__garden' && req.method === 'GET') {
      try {
        return json(res, load(ROOT, PACK))
      } catch (e) {
        return failed(res, e)
      }
    }
    if (url.pathname !== '/__garden/save' || req.method !== 'POST') return next()
    if (!req.headers.host || req.headers.origin !== `http://${req.headers.host}`) return refuse(res, 'Only the page itself may save.', 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (c: Buffer) => {
      bytes += c.length
      if (bytes <= MOST_BYTES) chunks.push(c)
    })
    req.on('end', () => {
      if (bytes > MOST_BYTES) return refuse(res, 'That is too long to save.', 413)
      try {
        const saved = save(ROOT, PACK, JSON.parse(Buffer.concat(chunks).toString('utf8')))
        json(res, saved, saved.ok ? 200 : saved.stale ? 409 : 400)
      } catch (e) {
        failed(res, e)
      }
    })
  }
  return {
    name: 'faetouched-garden-editor',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}
