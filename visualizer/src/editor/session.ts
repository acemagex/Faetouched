// What an editor holds besides the files on disk: the author's drafts, and every step
// back and forth between them. Pure functions, so the tests drive them as the page does.
import { sameJson, type Json } from './json.ts'

/** A file as it is on disk, in one of the source's layers. */
export interface DiskFile {
  kind: string
  id: string
  layer: string
  /** Its path from the repository's root. */
  path: string
  text: string
  /** Absent when the text is no JSON; `error` then says why. */
  value?: Json
  error?: string
  /** What the text is known by: a save is refused if this is no longer the file's. */
  rev: string
}

export interface Draft {
  kind: string
  id: string
  /** What the file is to hold; null: the file goes. */
  value: Json | null
  /** The file's rev when the draft was begun; null: there was no file. */
  base: string | null
  /** Where it came from, for the page to show beside it (a note of the Magic tab, say). */
  from?: string
}

export type Drafts = Readonly<Record<string, Draft>>
/** The writable files on disk, by key. */
export type Disk = Readonly<Record<string, DiskFile>>

export interface Step {
  label: string
  /** The drafts before the step was taken (in `past`) or after it (in `future`). */
  drafts: Drafts
}

export interface Session {
  drafts: Drafts
  past: readonly Step[]
  future: readonly Step[]
  /** The last step's box and time: typing on in one box is one step. */
  fold?: { key: string; time: number }
}

export const EMPTY_SESSION: Session = { drafts: {}, past: [], future: [] }

const FOLD_MS = 1500
const MOST_STEPS = 300

export function fileKey(kind: string, id: string): string {
  return `${kind}|${id}`
}

/** Whether a draft differs from the file on disk. */
export function isChange(draft: Draft, disk: DiskFile | undefined): boolean {
  if (!disk) return draft.value !== null
  return draft.value === null || disk.value === undefined || !sameJson(draft.value, disk.value)
}

/** The drafts that would change a file, in the order of their keys. */
export function changes(session: Session, disk: Disk): Draft[] {
  return Object.keys(session.drafts).sort().map((k) => session.drafts[k]).filter((d) => isChange(d, disk[fileKey(d.kind, d.id)]))
}

/** Whether the file has been changed by something else since the draft was begun. */
export function isStale(draft: Draft, disk: DiskFile | undefined): boolean {
  return (disk?.rev ?? null) !== draft.base
}

/** One step: the drafts put in or (undefined) taken out. `fold`: the box being typed in. */
export function change(session: Session, label: string, set: Readonly<Record<string, Draft | undefined>>, now: number, fold?: string): Session {
  const drafts: Record<string, Draft> = { ...session.drafts }
  for (const [key, d] of Object.entries(set)) {
    if (d) drafts[key] = d
    else delete drafts[key]
  }
  const goesOn = fold !== undefined && session.fold?.key === fold && now - session.fold.time < FOLD_MS && session.past.length > 0
  return {
    drafts,
    past: goesOn ? session.past : [...session.past, { label, drafts: session.drafts }].slice(-MOST_STEPS),
    future: [],
    ...(fold !== undefined ? { fold: { key: fold, time: now } } : {}),
  }
}

export function undo(session: Session): Session {
  const last = session.past[session.past.length - 1]
  if (!last) return session
  return { drafts: last.drafts, past: session.past.slice(0, -1), future: [{ label: last.label, drafts: session.drafts }, ...session.future] }
}

export function redo(session: Session): Session {
  const next = session.future[0]
  if (!next) return session
  return { drafts: next.drafts, past: [...session.past, { label: next.label, drafts: session.drafts }], future: session.future.slice(1) }
}

/**
 * After files were written (a save, or a save taken back): the present drops the drafts the disk now holds, and every
 * step back or forth still leads to the text it led to before, now as a draft against the new file.
 */
export function rebase(session: Session, written: readonly { key: string; before: DiskFile | undefined; after: DiskFile | undefined; kind: string; id: string }[]): Session {
  const base = (drafts: Drafts): Drafts => {
    const out: Record<string, Draft> = { ...drafts }
    for (const w of written) {
      const old = out[w.key] ?? { kind: w.kind, id: w.id, value: w.before?.value ?? null, base: null }
      out[w.key] = { ...old, base: w.after?.rev ?? null }
    }
    return out
  }
  const steps = (list: readonly Step[]) => list.map((s) => ({ ...s, drafts: base(s.drafts) }))
  const drafts: Record<string, Draft> = {}
  for (const [key, d] of Object.entries(session.drafts)) {
    const w = written.find((x) => x.key === key)
    if (!w) drafts[key] = d
    else if (isChange(d, w.after)) drafts[key] = { ...d, base: w.after?.rev ?? null }
  }
  return { drafts, past: steps(session.past), future: steps(session.future) }
}

/** A session as it was kept in the browser, or an empty one if that can't be read. */
export function reviveSession(text: string | null): Session {
  if (!text) return EMPTY_SESSION
  try {
    const raw = JSON.parse(text) as { drafts?: unknown }
    const drafts: Record<string, Draft> = {}
    for (const [key, d] of Object.entries((raw.drafts ?? {}) as Record<string, Draft>)) {
      if (typeof d?.kind === 'string' && typeof d.id === 'string' && 'value' in d && key === fileKey(d.kind, d.id)) {
        drafts[key] = { kind: d.kind, id: d.id, value: d.value, base: typeof d.base === 'string' ? d.base : null, ...(typeof d.from === 'string' ? { from: d.from } : {}) }
      }
    }
    return { ...EMPTY_SESSION, drafts }
  } catch {
    return EMPTY_SESSION
  }
}
