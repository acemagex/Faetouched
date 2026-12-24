// Saving an editor's files, for the dev server (server.ts) and the tests. A save is all or nothing. It is refused where it
// names a file that is not the editor's, where a file is no longer the text the page began from, and where the editor's own
// check finds something. What it replaces is kept in visualizer/.saves/<name>/ (not in git), so that each of the last saves
// can be taken back, after a restart too.
//
// Only Node's own modules and relative .ts files, so a plain Node test runs it.
import { isUtf8 } from 'node:buffer'
import { existsSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, statSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { isObject } from './pointer.ts'

export interface FileChange {
  /** From the repository's root. */
  file: string
  /** `null`: the file is new. */
  before: string | null
  /** `null`: the file goes. */
  after: string | null
}

export type Refused = { ok: false; status: number; error: string; /** The files that are not as they were when they were opened. */ stale?: string[] }
export type SaveAnswer = { ok: true } | Refused

/** What one editor may save, and where. */
export interface Desk {
  /** The repository. */
  root: string
  /** The folder its saves are kept in: visualizer/.saves/<name>. */
  name: string
  mayWrite(file: string): boolean
  /** Why these changes can't be saved, over the files as they are now; null: they can. */
  judge(changes: readonly FileChange[]): { status: number; error: string } | null
  /**
   * Reads the files, and then says of some changes what would be wrong after them that isn't now. It stops nothing: where
   * it fails, that is what is said.
   */
  warn?(): (changes: readonly FileChange[]) => string[]
}

/** A save that is kept: what it did, and what taking it back would write. */
export interface KeptSave {
  id: string
  /** ISO time. */
  time: string
  /** It took back the save of this time. */
  tookBack?: string
  files: { file: string; how: 'new' | 'changed' | 'gone' }[]
  /** Files that have changed again since: it can't be taken back. */
  moved: string[]
  /** What taking it back writes; none where it can't be. */
  back: FileChange[]
  /** What would be wrong afterwards. */
  warnings: string[]
}
interface SaveRecord {
  time: string
  /** The page saved it by itself, at an edit. */
  live?: true
  tookBack?: string
  files: FileChange[]
}

const KEPT = 100
const SHOWN = 20
/** Live saves this far apart are still one piece of work. */
const LIVE_GAP = 10 * 60_000

/** A file's text; null when there is none, and also when something else stands there. */
const textOf = (root: string, file: string): string | null => {
  const at = join(root, file)
  return existsSync(at) && statSync(at).isFile() ? readFileSync(at, 'utf8') : null
}
/** What a request wants done, in the words of its refusal. */
type Deed = 'saved' | 'taken back'
const refuse = (status: number, why: string, deed: Deed = 'saved', stale?: string[]): Refused => ({ ok: false, status, error: `Nothing was ${deed}: ${why}`, ...(stale && { stale }) })
const said = (e: unknown): string => (e instanceof Error ? e.message : String(e))
const works = (f: () => void): boolean => {
  try {
    f()
    return true
  } catch {
    return false
  }
}

const isText = (v: unknown): v is string | null => v === null || typeof v === 'string'
/** Whether a request's `changes` are a list of files; anything else is refused before a file is touched. */
export const isChanges = (v: unknown): v is FileChange[] =>
  Array.isArray(v) && v.length > 0 && v.every((c) => isObject(c) && typeof c.file === 'string' && isText(c.before) && isText(c.after) && (c.before !== null || c.after !== null))

/** `live`: the page saves at each edit. Such saves of the same files, one after another, are kept as one. */
export function saveFiles(desk: Desk, changes: unknown, live = false): SaveAnswer {
  if (!isChanges(changes)) return refuse(400, 'the page sent no list of files.')
  const no = notNow(desk, changes)
  if (no) return no
  const why = desk.judge(changes)
  if (why) return refuse(why.status, why.error)
  return write(desk, { time: new Date().toISOString(), ...(live && { live }), files: changes })
}

/** Why these files can't be written at all, whatever they would hold. */
function notNow({ root, mayWrite }: Desk, changes: readonly FileChange[], deed: Deed = 'saved'): Refused | null {
  const outside = changes.filter((c) => !mayWrite(c.file)).map((c) => c.file)
  if (outside.length > 0) return refuse(400, `the editor does not write ${outside.join(', ')}.`, deed)
  if (new Set(changes.map((c) => c.file)).size < changes.length) return refuse(400, 'a file stands twice in one save.')
  // Such a byte is lost in a text already, so no comparison would show it.
  const odd = changes.filter((c) => c.before !== null && existsSync(join(root, c.file)) && !isUtf8(readFileSync(join(root, c.file)))).map((c) => c.file)
  if (odd.length > 0) return refuse(422, `${odd.join(', ')} holds letters that are not UTF-8, which would be lost: mend that by hand first.`, deed)
  return moved(root, changes, deed)
}

/** Refuses where a file is not what the change takes it to be. */
function moved(root: string, changes: readonly FileChange[], deed: Deed): Refused | null {
  const stale = changes.filter((c) => textOf(root, c.file) !== c.before).map((c) => c.file)
  return stale.length > 0 ? refuse(409, `${stale.join(', ')} changed ${deed === 'saved' ? `on disk since the page read ${stale.length === 1 ? 'it' : 'them'}` : 'again since that save'}.`, deed, stale) : null
}

// ---------- Writing ----------

let temp = 0

/** Windows refuses to replace a file that a program has open, as the running game has for a moment after a save: so try for half a second. */
function whenFree(act: () => void): void {
  for (let left = 25; ; left--)
    try {
      return act()
    } catch (e) {
      if (left === 0 || !['EPERM', 'EACCES', 'EBUSY'].includes((e as NodeJS.ErrnoException).code ?? '')) throw e
      Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 20)
    }
}

/** Every file or none. What is replaced is kept first: where that fails, nothing is touched. */
function write(desk: Desk, record: SaveRecord): SaveAnswer {
  const deed: Deed = record.tookBack === undefined ? 'saved' : 'taken back'
  let kept: string
  try {
    kept = keep(desk, record)
  } catch (e) {
    return refuse(500, `what it replaces could not be kept (${said(e)}).`, deed)
  }
  // All texts lie beside their files before the first one takes its place, and what goes goes last.
  const laid: { change: FileChange; beside: string }[] = []
  const done: FileChange[] = []
  let at = ''
  try {
    for (const change of record.files) {
      if (change.after === null) continue
      at = change.file
      const beside = `${join(desk.root, change.file)}.${process.pid}.${++temp}.tmp`
      mkdirSync(dirname(beside), { recursive: true })
      laid.push({ change, beside })
      writeFileSync(beside, change.after, 'utf8')
    }
    // All that came before took a while, and a hand may have changed one of them meanwhile.
    const no = moved(desk.root, record.files, deed)
    if (no) {
      works(() => rmSync(join(desk.root, kept)))
      return no
    }
    for (const { change, beside } of laid) {
      at = change.file
      whenFree(() => renameSync(beside, join(desk.root, change.file)))
      done.push(change)
    }
    for (const change of record.files) {
      if (change.after !== null) continue
      at = change.file
      whenFree(() => rmSync(join(desk.root, change.file)))
      done.push(change)
    }
  } catch (e) {
    // One file that can't be written (another program holds it open) is no reason to save half of them.
    const stuck = done.filter((c) => !works(() => (c.before === null ? rmSync(join(desk.root, c.file)) : writeFileSync(join(desk.root, c.file), c.before, 'utf8')))).map((c) => c.file)
    const why = `${at} can't be written; perhaps another program holds it open (${said(e)}).`
    if (stuck.length > 0) return { ok: false, status: 500, error: `This stopped half way: ${why} ${stuck.length === 1 ? 'This file already has its new text and could' : 'These files already have their new texts and could'} not be put back: ${stuck.join(', ')}. What stood there is kept in ${kept}.` }
    works(() => rmSync(join(desk.root, kept)))
    return refuse(500, why, deed)
  } finally {
    // One left behind does no harm: the game reads only names that end in .json.
    for (const { beside } of laid) works(() => rmSync(beside, { force: true }))
  }
  // The files are saved: where this fails, two saves are kept instead of one.
  if (record.live) works(() => joinLive(desk, record))
  return { ok: true }
}

// ---------- Kept saves ----------

const folderOf = (desk: Desk): string => `visualizer/.saves/${desk.name}`

/** Every record, the newest first. One that can't be read is passed over. */
function records(desk: Desk): { id: string; record: SaveRecord }[] {
  const folder = join(desk.root, folderOf(desk))
  if (!existsSync(folder)) return []
  return readdirSync(folder)
    .filter((f) => f.endsWith('.json'))
    .toSorted()
    .toReversed()
    .flatMap((f) => {
      try {
        const record = JSON.parse(readFileSync(join(folder, f), 'utf8')) as SaveRecord
        return isChanges(record.files) ? [{ id: f.slice(0, -'.json'.length), record }] : []
      } catch {
        return []
      }
    })
}

/** Keeps what a save replaces and gives the record's place. Records are counted, for a clock can step back. */
function keep(desk: Desk, record: SaveRecord): string {
  const folder = join(desk.root, folderOf(desk))
  mkdirSync(folder, { recursive: true })
  const all = readdirSync(folder).filter((f) => /^\d+_.*\.json$/.test(f)).toSorted()
  const file = `${String(Number(all.at(-1)?.split('_')[0] ?? 0) + 1).padStart(8, '0')}_${record.time.replace(/[:.]/g, '-')}.json`
  writeFileSync(join(folder, file), JSON.stringify(record, null, 1), 'utf8')
  for (const old of all.slice(0, Math.max(0, all.length + 1 - KEPT))) works(() => rmSync(join(folder, old)))
  return `${folderOf(desk)}/${file}`
}

/** Makes one of a live save and the live save before it: taking it back then leads to where the work began, not one edit back. */
function joinLive(desk: Desk, record: SaveRecord): void {
  const [last, before] = records(desk)
  if (!last || !before?.record.live || Date.parse(record.time) - Date.parse(before.record.time) > LIVE_GAP) return
  const was = new Map(before.record.files.map((c) => [c.file, c]))
  if (was.size !== record.files.length || !record.files.every((c) => was.get(c.file)?.after === c.before)) return
  const files = record.files.map((c) => ({ ...c, before: was.get(c.file)!.before }))
  const at = (id: string) => join(desk.root, folderOf(desk), `${id}.json`)
  // Back where it began, there is nothing to take back.
  if (files.every((c) => c.before === c.after)) rmSync(at(last.id))
  else writeFileSync(at(last.id), JSON.stringify({ ...record, files }, null, 1), 'utf8')
  rmSync(at(before.id))
}

const backOf = (record: SaveRecord): FileChange[] => record.files.map(({ file, before, after }) => ({ file, before: after, after: before }))

function warnings(desk: Desk): (changes: readonly FileChange[]) => string[] {
  const fails = (e: unknown) => [`What would be wrong then can’t be said: ${said(e)}`]
  try {
    const warn = desk.warn?.() ?? (() => [])
    return (changes) => {
      try {
        return warn(changes)
      } catch (e) {
        return fails(e)
      }
    }
  } catch (e) {
    return () => fails(e)
  }
}

/** The last saves, the newest first. */
export function keptSaves(desk: Desk): KeptSave[] {
  const warn = warnings(desk)
  return records(desk)
    .slice(0, SHOWN)
    .map(({ id, record }) => {
      const moved = record.files.filter((c) => textOf(desk.root, c.file) !== c.after).map((c) => c.file)
      const back = moved.length > 0 ? [] : backOf(record)
      return {
        id,
        time: record.time,
        ...(record.tookBack && { tookBack: record.tookBack }),
        files: record.files.map((c) => ({ file: c.file, how: c.before === null ? 'new' : c.after === null ? 'gone' : 'changed' })),
        moved,
        back,
        warnings: back.length > 0 ? warn(back) : [],
      }
    })
}

/**
 * Puts back what a save replaced, to the byte, where nothing has touched its files since. The editor's check is not asked:
 * what stood there before may be put back even where the editor would not write it. This is a save of its own, so it can be
 * taken back in turn.
 */
export function takeBack(desk: Desk, id: unknown): SaveAnswer {
  const found = records(desk).find((r) => r.id === id)
  if (!found) return refuse(404, 'that save is no longer kept.', 'taken back')
  const files = backOf(found.record)
  return notNow(desk, files, 'taken back') ?? write(desk, { time: new Date().toISOString(), tookBack: found.record.time, files })
}
