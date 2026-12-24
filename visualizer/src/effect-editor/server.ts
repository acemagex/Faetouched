// The dev server's side of the effect editor: GET hands over the files, POST
// saves them. vite.config.ts takes it in with one line.
import type { ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { isObject } from '../components/editor/pointer.ts'
import { isChanges, readDisk, saveToDisk } from './disk.ts'
import type { DiskState } from './state.ts'

export type LoadAnswer = { ok: true; state: DiskState } | { ok: false; error: string }
export type SaveReply = { ok: true; state: DiskState } | { ok: false; error: string; stale?: string[]; /** Some of the files were written before it went wrong. */ partly?: boolean }

const MOST = 1024 * 1024
/** Whether a request comes from a page this very server gave out. */
export const fromOwnPage = (origin: string | undefined, host: string | undefined): boolean => host !== undefined && (origin === `http://${host}` || origin === `https://${host}`)

/** `root`: the repository. EFFECT_EDITOR_ROOT names another for a trial. */
export function effectEditor(root: string): Plugin {
  const at = process.env.EFFECT_EDITOR_ROOT ?? root
  const answer = (res: ServerResponse, body: LoadAnswer | SaveReply, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const said = (e: unknown) => (e instanceof Error ? e.message : String(e))
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url === '/__effect-editor' && req.method === 'GET') {
      try {
        return answer(res, { ok: true, state: readDisk(at) })
      } catch (e) {
        return answer(res, { ok: false, error: said(e) }, 500)
      }
    }
    if (req.url !== '/__effect-editor/save' || req.method !== 'POST') return next()
    // Only the visualizer's own page may write: a browser names the page a request comes from.
    if (!fromOwnPage(req.headers.origin, req.headers.host) || !/^application\/json\b/.test(req.headers['content-type'] ?? '')) return answer(res, { ok: false, error: 'This request does not come from the visualizer.' }, 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (chunk: Buffer) => {
      bytes += chunk.length
      if (bytes <= MOST) chunks.push(chunk)
    })
    req.on('end', () => {
      if (bytes > MOST) return answer(res, { ok: false, error: 'The save is too large.' }, 413)
      let body: unknown
      try {
        body = JSON.parse(Buffer.concat(chunks).toString('utf8'))
      } catch {
        return answer(res, { ok: false, error: 'The save could not be read.' }, 400)
      }
      const changes = isObject(body) ? body.changes : undefined
      if (!isChanges(changes)) return answer(res, { ok: false, error: 'The save names no files.' }, 400)
      try {
        const saved = saveToDisk(at, changes)
        if (!saved.ok) return answer(res, { ok: false, error: saved.error, ...(saved.stale && { stale: saved.stale }), ...(saved.partly && { partly: true }) }, saved.status)
        answer(res, { ok: true, state: readDisk(at) })
      } catch (e) {
        answer(res, { ok: false, error: said(e) }, 500)
      }
    })
  }
  return {
    name: 'faetouched-effect-editor',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}
