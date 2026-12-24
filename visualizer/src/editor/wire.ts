// What the page and the dev server say to each other at /__files/<name> (server/data-files.ts, store.ts).
import type { Json } from './json.ts'
import type { SchemaFiles } from './schema.ts'
import type { DiskFile } from './session.ts'

/** Whether the mod's own loader can be asked, and if not, why and what to do about it. */
export interface JudgeState {
  ready: boolean
  /** The source has no loader to ask: its schemas are the whole check. */
  none?: boolean
  /** It is being got ready now. */
  busy?: boolean
  why?: string
  /** Its rules are older than the mod's source: what it says may be out of date. */
  old?: boolean
}

export interface Loaded {
  name: string
  /** Each kind of file and its schema. */
  kinds: Record<string, string>
  /** Each kind's folder under a namespace: "cantrip/spell". */
  folders: Record<string, string>
  schemas: SchemaFiles
  layers: { id: string; label: string; dir: string; write: boolean }[]
  files: DiskFile[]
  saves: SavedNote[]
  judge: JudgeState
}

/** One file as it is to be: null takes it away. */
export interface FileChange {
  kind: string
  id: string
  value: Json | null
  /** The rev it was begun from; null when there was no file. */
  base: string | null
}

/** What the mod's own loader says of one file. */
export interface Said {
  kind: string
  id: string
  text: string
}

export interface Verdict {
  /** Files the mod would leave out, each with its reason. */
  refused: Said[]
  /** What it finds odd and lets stand. */
  remarks: Said[]
}

export interface CheckAnswer {
  judge: JudgeState
  verdict?: Verdict
}

export interface SavedNote {
  id: string
  time: string
  label: string
  undone: boolean
  files: { kind: string; id: string; how: 'new' | 'changed' | 'gone' }[]
}

export type SaveAnswer =
  | { ok: true; files: { kind: string; id: string; file: DiskFile | null }[]; saves: SavedNote[] }
  | {
      ok: false
      error: string
      /** Fields a schema refuses. */
      faults?: Said[]
      /** Files the mod's loader would refuse. */
      refused?: Said[]
      /** Files that are not the ones the drafts were begun from; without a rev: gone. */
      stale?: (DiskFile | { kind: string; id: string })[]
      judge?: JudgeState
    }
