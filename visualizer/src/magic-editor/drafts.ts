// What the author is doing, as one value: every file they are changing and the
// staff on the bench. Each change makes a new one, so undo and redo go through
// all of it, whichever file is open.
import { getAt, isObject, setAt, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import type { History } from '../components/editor/history.ts'
import { emptyStaff, type Staff } from './bench.ts'
import { ALL_KINDS, EDITED_KINDS, full, textsOf, type Kind } from './data.ts'
import type { Example } from './examples.ts'
import type { FromNote } from './notes.ts'
import type { Reading } from './rules.ts'
import { changedTexts, isChanged, isThere, langOf, parsedOnce, type DiskFile, type DiskState, type Draft } from './state.ts'

export interface Work {
  drafts: readonly Draft[]
  staff: Staff
}
export const startWork = (): Work => ({ drafts: [], staff: emptyStaff() })

/** The file on disk that is in force: the pack's, else Cantrip's own. */
export const diskFile = (state: DiskState, kind: Kind, id: string): DiskFile | undefined => {
  const all = state.files.filter((f) => f.kind === kind && f.id === id)
  return all.find((f) => !f.own) ?? all[0]
}
export const uidOf = (kind: Kind, id: string): string => `${kind} ${id}`
export const fromUid = (uid: string): { kind: Kind; id: string } | undefined => {
  const [kind, id] = uid.split(' ')
  return id && EDITED_KINDS.includes(kind as Kind) ? { kind: kind as Kind, id } : undefined
}
export const isTaken = (state: DiskState, work: Work, kind: Kind) => (id: string): boolean => state.files.some((f) => f.kind === kind && f.id === id) || work.drafts.some((d) => d.kind === kind && d.id === id)

/** A file as a draft, changed or not; undefined where there is none, or where its text is no JSON. */
export function draftOf(state: DiskState, work: Work, uid: string): Draft | undefined {
  // A new file has a uid of its own, so that its ID can change; it answers to its kind and ID as well.
  const mine = work.drafts.find((d) => d.uid === uid || uidOf(d.kind, d.id) === uid)
  if (mine) return mine
  const is = fromUid(uid)
  const file = is && diskFile(state, is.kind, is.id)
  const at = file && !file.own ? parsedOnce(file) : undefined
  return at && 'value' in at ? { uid, ...is!, value: at.value, base: file!.text, texts: {} } : undefined
}

export const put = (work: Work, draft: Draft): Work => ({
  ...work,
  drafts: work.drafts.some((d) => d.uid === draft.uid) ? work.drafts.map((d) => (d.uid === draft.uid ? draft : d)) : [...work.drafts, draft],
})
export const drop = (work: Work, uid: string): Work => ({ ...work, drafts: work.drafts.filter((d) => d.uid !== uid) })

export interface NewDraft {
  kind: Kind
  id: string
  name?: string
  value: Json
  from?: FromNote
  example?: boolean
}
/** Never used twice: a step of undo, or another window, may still hold a draft that is saved or dropped here. */
const newUid = (): string => `new-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`
export function add(work: Work, { kind, id, name, value, from, example }: NewDraft): { work: Work; uid: string } {
  const key = textsOf(kind, id)[0]?.key
  const draft: Draft = { uid: newUid(), kind, id, value, base: null, texts: name && key ? { [key]: name } : {}, ...(from && { from }), ...(example && { example }) }
  return { work: put(work, draft), uid: draft.uid }
}

/** Another ID for a new file; the drafts that name it follow. */
export function rename(work: Work, uid: string, id: string, reading: Reading): Work {
  const mine = work.drafts.find((d) => d.uid === uid)
  if (!mine || mine.id === id) return work
  const keys = textsOf(mine.kind, id).map((t) => t.key)
  const texts = Object.fromEntries(textsOf(mine.kind, mine.id).flatMap(({ key }, i) => (mine.texts[key] === undefined ? [] : [[keys[i]!, mine.texts[key]]])))
  const drafts = work.drafts.map((d) => {
    if (d.uid === uid) return { ...d, id, texts }
    let value = d.value
    for (const r of reading.get(uidOf(d.kind, d.id))?.refs ?? []) {
      if (r.kind !== mine.kind || r.id !== mine.id) continue
      const named = getAt(value, r.path)
      if (typeof named === 'string' && full(named) === mine.id) value = setAt(value, r.path, id)
      else if (r.path.at(-1) === mine.id) value = renamedKey(value, r.path, id)
    }
    return value === d.value ? d : { ...d, value }
  })
  return { ...work, drafts, staff: renamedPart(work.staff, mine.kind, mine.id, id) }
}
/** The ID stands as a map's key: a resistance's element, a bonus's name. */
function renamedKey(value: Json, path: Path, to: string): Json {
  const map = getAt(value, path.slice(0, -1))
  return isObject(map) ? setAt(value, path.slice(0, -1), Object.fromEntries(Object.entries(map).map(([k, v]) => [k === path.at(-1) ? to : k, v]))) : value
}
function renamedPart(staff: Staff, kind: Kind, from: string, to: string): Staff {
  if (kind === 'frame' || kind === 'wood' || kind === 'enchantment') return staff[kind] === from ? { ...staff, [kind]: to } : staff
  if (kind === 'spell' || kind === 'glyph') return staff.faces.some((f) => f[kind] === from) ? { ...staff, faces: staff.faces.map((f) => (f[kind] === from ? { ...f, [kind]: to } : f)) } : staff
  return staff
}

/** An example's files as drafts, but for those that are there already, and its staff on the bench. */
export function addExample(state: DiskState, work: Work, example: Example): { work: Work; uid: string } {
  let now = work
  let uid = ''
  for (const f of example.files) {
    const there = now.drafts.find((d) => d.kind === f.kind && d.id === f.id)?.uid ?? (diskFile(state, f.kind, f.id) && uidOf(f.kind, f.id))
    if (there) uid = there
    else ({ work: now, uid } = add(now, { ...f, example: true }))
  }
  return { work: example.staff ? { ...now, staff: example.staff } : now, uid }
}

/** The drafts that would change something on disk. */
export const changedDrafts = (state: DiskState, work: Work): Draft[] => work.drafts.filter((d) => isChanged(state, d))

/** What a step of undo or redo changed: a draft's uid, or `staff`. The page follows it there. */
export function touched(state: DiskState, was: Work, now: Work): string | undefined {
  // By what the files would hold: a save turns drafts into files, and changes nothing by that.
  const look = (work: Work, d: Draft) => {
    const at = draftOf(state, work, uidOf(d.kind, d.id))
    return at && JSON.stringify([at.gone ?? false, at.value, changedTexts(state, at)])
  }
  const changed = [...now.drafts, ...was.drafts].find((d) => look(was, d) !== look(now, d))
  return changed ? changed.uid : JSON.stringify(was.staff) !== JSON.stringify(now.staff) ? 'staff' : undefined
}

/** The drafts whose file is no longer as it was when they were begun, and says something else than they do. */
export const staleDrafts = (state: DiskState, work: Work): Draft[] =>
  work.drafts.filter((d) => {
    const file = diskFile(state, d.kind, d.id)
    return (file && !file.own ? file.text : null) !== d.base && !isThere(state, d)
  })
/** Keeps the draft and takes the file's present text as what it is compared with. */
export const rebased = (state: DiskState, work: Work, uid: string): Work => {
  const d = work.drafts.find((x) => x.uid === uid)
  const file = d && diskFile(state, d.kind, d.id)
  return d ? put(work, { ...d, base: file && !file.own ? file.text : null }) : work
}

/**
 * The history after a save. The saved files leave the drafts, and every earlier step says outright what those files
 * were then, so undo still leads back to it: as a draft, which a second save puts on disk.
 */
export function afterSave(h: History<Work>, before: DiskState, after: DiskState, saved: readonly Draft[]): History<Work> {
  const lang = langOf(before.lang)
  const langNow = langOf(after.lang)
  const then = (work: Work): Work => {
    let out = work
    for (const s of saved) {
      const mine = out.drafts.find((d) => d.kind === s.kind && d.id === s.id)
      const file = diskFile(before, s.kind, s.id)
      const now = diskFile(after, s.kind, s.id)
      const at = file && !file.own ? parsedOnce(file) : undefined
      // In that step the draft may have had another ID: it stays there as it was, beside this file.
      const was: Draft = mine ?? { uid: uidOf(s.kind, s.id), kind: s.kind, id: s.id, base: null, texts: {}, ...(at && 'value' in at ? { value: at.value } : { value: {}, gone: true }) }
      const texts = { ...was.texts }
      for (const { key } of textsOf(s.kind, s.id)) if (texts[key] === undefined && lang[key] !== langNow[key]) texts[key] = typeof lang[key] === 'string' ? lang[key] : ''
      out = put(out, { ...was, texts, base: now && !now.own ? now.text : null })
    }
    return out
  }
  const done = saved.reduce((w, s) => drop(w, s.uid), h.now)
  // The save is no step of its own: before and after it the files hold the same.
  return { ...h, past: h.past.map((p) => ({ ...p, value: then(p.value) })), now: done, future: [], group: null }
}

/** Work kept by the browser, if it still has the form this version writes. */
export function readWork(text: string | null): Work | undefined {
  if (text === null) return undefined
  try {
    const v = JSON.parse(text) as { format?: unknown; work?: unknown }
    const w = v.work as Partial<Work> | undefined
    const drafts = v.format === 1 && Array.isArray(w?.drafts) && w.drafts.every((d) => isObject(d) && typeof d.uid === 'string' && ALL_KINDS.includes(d.kind as Kind) && typeof d.id === 'string' && isObject((d as unknown as JsonObject).texts) && 'value' in d)
    return drafts && isObject(w?.staff) && Array.isArray(w.staff.faces) ? (w as Work) : undefined
  } catch {
    return undefined
  }
}
export const workText = (work: Work): string => JSON.stringify({ format: 1, work })
