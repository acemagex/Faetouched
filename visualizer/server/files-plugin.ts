// The editors' addresses on the dev server, for each source of data files (data-files.ts):
//   GET  /__files/<name>        everything the page needs: the kinds, their schemas, the files, the last saves
//   POST /__files/<name>/check  { files }          what the mod's own loader makes of them; nothing is written
//   POST /__files/<name>/save   { files, label }   writes them all, or none and says why
//   POST /__files/<name>/undo   { save }           puts back what that save replaced
//   POST /__files/<name>/ready  {}                 gets the mod's own loader ready, when its judge can do that
// Only the page itself may post: another page open in the browser could reach this address too.
import type { ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { z } from 'zod'
import type { DataFiles } from './data-files.ts'
import type { Json } from '../src/editor/json.ts'

const MOST_BYTES = 4_194_304

const Change = z.object({ kind: z.string().max(100), id: z.string().max(300), value: z.json(), base: z.string().max(100).nullable() })
const Check = z.object({ files: z.array(Change).max(500) })
const Save = Check.extend({ label: z.string().max(300) })
const Undo = z.object({ save: z.string().max(100) })

/** What a source can be asked besides its files: its judge got ready (a build, say). */
export interface Extra {
  ready?(): Promise<unknown>
  /** Further addresses of this source: POST /__files/<name>/<word>, answered with JSON. */
  ask?: Readonly<Record<string, (body: unknown) => Promise<unknown>>>
}

export function dataFilesPlugin(sources: readonly { files: DataFiles; extra?: Extra }[]): Plugin {
  const json = (res: ServerResponse, body: unknown, status = 200) => {
    res.statusCode = status
    res.setHeader('Content-Type', 'application/json')
    res.setHeader('Cache-Control', 'no-store')
    res.end(JSON.stringify(body))
  }
  const handler: Connect.NextHandleFunction = (req, res, next) => {
    const m = /^\/__files\/([a-z-]+)(?:\/([a-z-]+))?$/.exec(req.url?.split('?')[0] ?? '')
    if (!m) return next()
    const source = sources.find((s) => s.files.source.name === m[1])
    if (!source) return json(res, { ok: false, error: `There is no editor named “${m[1]}”.` }, 404)
    const failed = (e: unknown) => json(res, { ok: false, error: e instanceof z.ZodError ? z.prettifyError(e) : e instanceof Error ? e.message : String(e) }, e instanceof z.ZodError || e instanceof SyntaxError ? 400 : 500)
    if (!m[2]) {
      if (req.method !== 'GET') return json(res, { ok: false, error: 'GET only' }, 405)
      try {
        return json(res, source.files.load())
      } catch (e) {
        return failed(e)
      }
    }
    if (req.method !== 'POST') return json(res, { ok: false, error: 'POST only' }, 405)
    if (!req.headers.host || req.headers.origin !== `http://${req.headers.host}`) return json(res, { ok: false, error: 'only the page itself may post' }, 403)
    const chunks: Buffer[] = []
    let bytes = 0
    req.on('data', (c: Buffer) => {
      bytes += c.length
      if (bytes <= MOST_BYTES) chunks.push(c)
    })
    req.on('end', () => {
      if (bytes > MOST_BYTES) return json(res, { ok: false, error: 'That is too much at once.' }, 413)
      const answer = async (): Promise<unknown> => {
        const body = JSON.parse(Buffer.concat(chunks).toString('utf8')) as unknown
        if (m[2] === 'check') return source.files.check(changes(Check.parse(body).files))
        if (m[2] === 'save') {
          const b = Save.parse(body)
          return source.files.save(changes(b.files), b.label)
        }
        if (m[2] === 'undo') return source.files.undoSave(Undo.parse(body).save)
        if (m[2] === 'ready' && source.extra?.ready) return source.extra.ready()
        const more = source.extra?.ask?.[m[2]]
        if (more) return more(body)
        throw new SyntaxError(`There is no “${m[2]}” here.`)
      }
      void answer().then((a) => json(res, a), failed)
    })
  }
  return {
    name: 'faetouched-data-files',
    configureServer: (server) => void server.middlewares.use(handler),
    configurePreviewServer: (server) => void server.middlewares.use(handler),
  }
}

/** Zod's own JSON type is this one by another name. */
function changes(files: z.infer<typeof Change>[]): { kind: string; id: string; value: Json | null; base: string | null }[] {
  return files as { kind: string; id: string; value: Json | null; base: string | null }[]
}
