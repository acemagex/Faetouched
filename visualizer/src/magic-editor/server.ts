// The dev server's side of the magic editor: GET hands over the files, POST
// saves them. vite.config.ts takes it in with one line.
import type { ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { isObject } from '../components/editor/pointer.ts'
import { isChanges, readDisk, saveToDisk } from './disk.ts'
import type { DiskState } from './state.ts'

export type LoadAnswer = { ok: true; state: DiskState } | { ok: false; error: string }
export type SaveReply = { ok: true; state: DiskState } | { ok: false; error: string; stale?: string[] }

/** The language file goes both ways with each save. */
const MOST = 8 * 1024 * 1024
const HOME = /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/

/** `root`: the repository. MAGIC_EDITOR_ROOT names another for a trial (scripts/try-magic-editor.ts). */
export function magicEditor(root: string): Plugin {
  const at = process.env.MAGIC_EDITOR_ROOT ?? root
  const answer = (res: ServerResponse, body: LoadAnswer | SaveReply, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const said = (e: unknown) => (e instanceof Error ? e.message : String(e))
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    if (req.url === '/__magic-editor' && req.method === 'GET') {
      try {
        return answer(res, { ok: true, state: readDisk(at) })
      } catch (e) {
        return answer(res, { ok: false, error: said(e) }, 500)
      }
    }
    if (req.url !== '/__magic-editor/save' || req.method !== 'POST') return next()
    // Only the visualizer's own page may write: another site's request names that site, or comes as a plain form.
    const origin = req.headers.origin
    if ((origin && !HOME.test(origin)) || !/^application\/json\b/.test(req.headers['content-type'] ?? '')) return answer(res, { ok: false, error: 'This request does not come from the visualizer. Nothing was saved.' }, 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (chunk: Buffer) => {
      bytes += chunk.length
      if (bytes <= MOST) chunks.push(chunk)
    })
    req.on('end', () => {
      if (bytes > MOST) return answer(res, { ok: false, error: 'The save is too large. Nothing was saved.' }, 413)
      let body: unknown
      try {
        body = JSON.parse(Buffer.concat(chunks).toString('utf8'))
      } catch {
        return answer(res, { ok: false, error: 'The save could not be read. Nothing was saved.' }, 400)
      }
      const changes = isObject(body) ? body.changes : undefined
      if (!isChanges(changes)) return answer(res, { ok: false, error: 'The save names no files. Nothing was saved.' }, 400)
      let is = 'Nothing was saved.'
      try {
        const saved = saveToDisk(at, changes)
        if (!saved.ok) return answer(res, { ok: false, error: saved.error, ...(saved.stale && { stale: saved.stale }) }, saved.status)
        is = 'The files are saved, but they can’t be read again.'
        answer(res, { ok: true, state: readDisk(at) })
      } catch (e) {
        answer(res, { ok: false, error: `${said(e)} ${is}` }, 500)
      }
    })
  }
  return {
    name: 'faetouched-magic-editor',
    // Tailwind reads every file under visualizer/, and one that is no module reloads the page when it changes.
    config: () => ({ server: { watch: { ignored: ['**/magic-staves.json*'] } } }),
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}
