// The Effect editor's part of the dev server, at /__effect-editor (components/editor/server.ts). vite.config.ts takes it in with one line.
import type { Plugin } from 'vite'
import type { Refused } from '../components/editor/saves.ts'
import { editorPlugin } from '../components/editor/server.ts'
import { deskOf, readDisk } from './disk.ts'
import type { DiskState } from './state.ts'

export type LoadAnswer = { ok: true; state: DiskState } | Refused
export type SaveReply = LoadAnswer

/** `root`: the repository. EFFECT_EDITOR_ROOT names another for a trial. */
export function effectEditor(root: string): Plugin {
  const at = process.env.EFFECT_EDITOR_ROOT ?? root
  const saved = () => ({ state: readDisk(at) })
  return editorPlugin({ at: '/__effect-editor', desk: deskOf(at), load: () => ({ ok: true, ...saved() }), saved })
}
