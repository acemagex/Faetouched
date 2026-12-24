// The Magic editor's part of the dev server, at /__magic-editor (components/editor/server.ts). vite.config.ts takes it in with one line.
import type { Plugin } from 'vite'
import type { Refused } from '../components/editor/saves.ts'
import { editorPlugin } from '../components/editor/server.ts'
import { deskOf, readDisk } from './disk.ts'
import type { DiskState } from './state.ts'

export type LoadAnswer = { ok: true; state: DiskState } | Refused
export type SaveReply = LoadAnswer

/** `root`: the repository. MAGIC_EDITOR_ROOT names another for a trial (scripts/try-magic-editor.ts). */
export function magicEditor(root: string): Plugin {
  const at = process.env.MAGIC_EDITOR_ROOT ?? root
  const saved = () => ({ state: readDisk(at) })
  return editorPlugin({ at: '/__magic-editor', desk: deskOf(at), load: () => ({ ok: true, ...saved() }), saved, unwatched: ['**/magic-staves.json*'] })
}
