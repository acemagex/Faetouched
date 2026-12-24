// An editor's part of the dev server. For an editor at /__garden:
//   GET  /__garden            what the page needs, in the editor's own form
//   POST /__garden/save       { changes }   writes them all, or none and says why; with live: true, for a save at each edit
//   GET  /__garden/saves      the last saves, and what taking each back would write
//   POST /__garden/take-back  { id }        puts back what that save replaced
// Only the page itself may post, at this computer's own address: another site open in the browser could reach it too.
import type { ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { isObject } from './pointer.ts'
import { keptSaves, saveFiles, takeBack, type Desk, type KeptSave, type Refused, type SaveAnswer } from './saves.ts'

export type SavesReply = { ok: true; saves: KeptSave[] } | Refused

export interface EditorServer {
  /** Its address: /__garden. */
  at: string
  desk: Desk
  /** The whole answer to a GET. */
  load(): object
  /** What the page is given after a save, beside `ok`: the files as they are now. */
  saved(): object
  /** Further addresses of the editor's own. */
  more?: Connect.NextHandleFunction
  /** Files under visualizer/ that are no module and yet change, as globs: they must not make the page load again. */
  unwatched?: string[]
}

const MOST_BYTES = 8 * 1024 * 1024
const HOME = /^(localhost|127\.0\.0\.1|\[::1\])(:\d+)?$/
const said = (e: unknown): string => (e instanceof Error ? e.message : String(e))

export function answerJson(res: ServerResponse, body: object, status = 200): void {
  res.statusCode = status
  res.setHeader('Content-Type', 'application/json')
  res.setHeader('Cache-Control', 'no-store')
  res.end(JSON.stringify(body))
}

/** Whether a request to write comes from the page this server gives out, on this computer. */
const isOwn = (headers: { host?: string; origin?: string; 'content-type'?: string }): boolean =>
  HOME.test(headers.host ?? '') && headers.origin === `http://${headers.host}` && /^application\/json\b/.test(headers['content-type'] ?? '')

export function editorHandler({ at, desk, load, saved, more }: EditorServer): Connect.NextHandleFunction {
  // After taking back, the page reads everything again by itself.
  const posts: Record<string, { run(body: Record<string, unknown>): SaveAnswer; then(): object }> = {
    [`${at}/save`]: { run: (body) => saveFiles(desk, body.changes, body.live === true), then: saved },
    [`${at}/take-back`]: { run: (body) => takeBack(desk, body.id), then: () => ({}) },
  }
  const gets: Record<string, () => object> = { [at]: load, [`${at}/saves`]: () => ({ ok: true, saves: keptSaves(desk) }) satisfies SavesReply }
  return (req, res, next) => {
    const refuse = (status: number, error: string) => answerJson(res, { ok: false, status, error } satisfies Refused, status)
    const path = (req.url ?? '').split('?')[0]!
    const get = req.method === 'GET' && Object.hasOwn(gets, path) ? gets[path] : undefined
    if (get) {
      try {
        return answerJson(res, get())
      } catch (e) {
        return refuse(500, said(e))
      }
    }
    const post = req.method === 'POST' && Object.hasOwn(posts, path) ? posts[path] : undefined
    if (!post) return more ? more(req, res, next) : next()
    if (!isOwn(req.headers)) return refuse(403, 'Nothing was saved: only the visualizer’s own page may do that.')
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (chunk: Buffer) => {
      bytes += chunk.length
      if (bytes <= MOST_BYTES) chunks.push(chunk)
    })
    req.on('end', () => {
      if (bytes > MOST_BYTES) return refuse(413, 'Nothing was saved: that is too much at once.')
      let body: unknown
      try {
        body = JSON.parse(Buffer.concat(chunks).toString('utf8'))
      } catch {
        return refuse(400, 'Nothing was saved: what the page sent can’t be read.')
      }
      let is = 'Nothing was saved'
      try {
        const answer = post.run(isObject(body) ? body : {})
        if (!answer.ok) return answerJson(res, answer, answer.status)
        is = 'The files are saved, but they can’t be read again'
        answerJson(res, { ok: true, ...post.then() })
      } catch (e) {
        refuse(500, `${is}: ${said(e)}`)
      }
    })
  }
}

export function editorPlugin(editor: EditorServer): Plugin {
  const handler = editorHandler(editor)
  return {
    name: `faetouched-${editor.desk.name}-editor`,
    config: () => ({ server: { watch: { ignored: ['**/visualizer/.saves/**', ...(editor.unwatched ?? [])] } } }),
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}
