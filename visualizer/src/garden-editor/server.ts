// The Garden tab's part of the dev server, at /__garden (components/editor/server.ts), and GET /__garden/texture?id=<namespace>:<path>,
// a texture of the pack's own plant art.
import { createReadStream } from 'node:fs'
import { fileURLToPath } from 'node:url'
import type { Connect, Plugin } from 'vite'
import { editorPlugin } from '../components/editor/server.ts'
import { deskOf, load, readTexts, textureFile } from './disk.ts'
import { PACK } from './garden.ts'

const ROOT = fileURLToPath(new URL('../../../', import.meta.url))

const texture: Connect.NextHandleFunction = (req, res, next) => {
  const url = new URL(req.url ?? '/', 'http://localhost')
  if (url.pathname !== '/__garden/texture' || req.method !== 'GET') return next()
  const file = textureFile(ROOT, url.searchParams.get('id') ?? '')
  if (!file) {
    res.statusCode = 404
    return res.end()
  }
  res.setHeader('Content-Type', 'image/png')
  res.setHeader('Cache-Control', 'no-cache') // the author draws over it
  createReadStream(file)
    .on('error', () => res.destroy())
    .pipe(res)
}

export const gardenEditor = (): Plugin => editorPlugin({ at: '/__garden', desk: deskOf(ROOT, PACK), load: () => load(ROOT, PACK), saved: () => ({ texts: readTexts(ROOT, PACK) }), more: texture })
