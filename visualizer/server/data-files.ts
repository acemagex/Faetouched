// The dev server's side of the editors (src/editor/): a mod's data files read, checked, saved and taken back.
// No Vite and no package here, so plain Node tests drive it (data-files.test.ts); vite.config.ts puts it at /__files/<name>
// by way of files-plugin.ts.
//
// A save is all or nothing. It is refused when a file is no longer the one the draft was begun from, when the mod's
// schemas (suite/<mod>/schemas/) find a fault, or when the mod's own loader (the source's judge) refuses a file it
// touches or, because of it, one that was fine before. What it replaces is kept in visualizer/.saves/<name>/ (not in git),
// so that any of the last saves can be taken back, after a restart too.
import crypto from 'node:crypto'
import fs from 'node:fs'
import path from 'node:path'
import type { JsonSchema } from '../../tools/lib/json-schema.mjs'
import { idFault } from '../src/editor/ids.ts'
import type { Json } from '../src/editor/json.ts'
import { problems } from '../src/editor/plain.ts'
import { Schemas, type SchemaFiles } from '../src/editor/schema.ts'
import type { DiskFile } from '../src/editor/session.ts'
import type { CheckAnswer, FileChange, JudgeState, Loaded, SaveAnswer, SavedNote, Verdict } from '../src/editor/wire.ts'

export interface Layer {
  id: string
  label: string
  /** From the repository's root, the folder that holds the namespaces: minecraft/kubejs/data. */
  dir: string
  /** The one layer the editor writes to; the others are shown, and can be copied from. */
  write?: boolean
}

/** The mod's own loader, asked what it makes of the files with some changed. */
export interface Judge {
  state(): JudgeState
  /** Every refusal and remark over all of the source's files, with these changes made. Throws if it can't be asked. */
  ask(changes: readonly FileChange[]): Promise<Verdict>
}

export interface Source {
  /** Its name in the address: /__files/<name>. */
  name: string
  /** Whose schemas: suite/<mod>/schemas/kinds.json names them. A kind loses the mod's name: cantrip_gem is "gem". */
  mod: string
  /** The lowest first: a file in a later layer replaces the same one in an earlier, as the game's packs do. */
  layers: readonly Layer[]
  /** The folder of a kind's files under <layer>/<namespace>/. */
  folder(kind: string): string
  judge?: Judge
}

const revOf = (text: string) => crypto.createHash('sha256').update(text).digest('hex').slice(0, 16)

interface SaveRecord {
  time: string
  label: string
  undone?: boolean
  files: { kind: string; id: string; path: string; before: string | null; after: string | null }[]
}

const KEPT_SAVES = 100

export class DataFiles {
  readonly source: Source
  private readonly root: string
  private readonly saves: string
  private queue: Promise<unknown> = Promise.resolve()

  /** @param saves where what a save replaced is kept */
  constructor(root: string, source: Source, saves = path.join(root, 'visualizer', '.saves')) {
    this.root = root
    this.source = source
    this.saves = path.join(saves, source.name)
  }

  // ---- reading ----

  /** The mod's kinds and the schemas they lean on. Read anew each time: a schema may have changed. */
  kinds(): { kinds: Record<string, string>; schemas: SchemaFiles } {
    const dir = `suite/${this.source.mod}/schemas`
    const listed = JSON.parse(this.text(`${dir}/kinds.json`)) as { kinds: Record<string, { schema: string }> }
    const kinds: Record<string, string> = {}
    for (const [name, k] of Object.entries(listed.kinds)) kinds[name.replace(`${this.source.mod}_`, '')] = `${dir}/${k.schema}`
    const schemas: Record<string, JsonSchema> = {}
    const take = (file: string) => {
      if (schemas[file] !== undefined) return
      const text = this.text(file)
      schemas[file] = JSON.parse(text) as JsonSchema
      for (const [, ref] of text.matchAll(/"\$ref"\s*:\s*"([^"#]+)(?:#[^"]*)?"/g)) take(path.posix.join(path.posix.dirname(file), ref))
    }
    Object.values(kinds).forEach(take)
    return { kinds, schemas }
  }

  files(kinds: readonly string[]): DiskFile[] {
    const out: DiskFile[] = []
    for (const layer of this.source.layers) {
      const at = path.join(this.root, layer.dir)
      const namespaces = fs.existsSync(at) ? fs.readdirSync(at, { withFileTypes: true }).filter((d) => d.isDirectory()) : []
      for (const ns of namespaces) {
        for (const kind of kinds) {
          const dir = path.join(at, ns.name, ...this.source.folder(kind).split('/'))
          for (const rel of walk(dir)) out.push(this.read(kind, `${ns.name}:${rel.slice(0, -'.json'.length)}`, layer))
        }
      }
    }
    return out
  }

  load(): Loaded {
    const { kinds, schemas } = this.kinds()
    const folders = Object.fromEntries(Object.keys(kinds).map((k) => [k, this.source.folder(k)]))
    return { name: this.source.name, kinds, folders, schemas, layers: this.source.layers.map((l) => ({ id: l.id, label: l.label, dir: l.dir, write: l.write === true })), files: this.files(Object.keys(kinds)), saves: this.notes(), judge: this.judge() }
  }

  private judge(): JudgeState {
    return this.source.judge?.state() ?? { ready: false, none: true }
  }

  private text(rel: string): string {
    const raw = fs.readFileSync(path.join(this.root, rel), 'utf8')
    return raw.charCodeAt(0) === 0xfeff ? raw.slice(1) : raw
  }

  private place(kind: string, id: string, layer: Layer): string {
    const [ns, name] = id.split(':')
    return `${layer.dir}/${ns}/${this.source.folder(kind)}/${name}.json`
  }

  private read(kind: string, id: string, layer: Layer): DiskFile {
    const rel = this.place(kind, id, layer)
    const text = this.text(rel)
    const file = { kind, id, layer: layer.id, path: rel, text, rev: revOf(text) }
    try {
      return { ...file, value: parseExact(text) }
    } catch (e) {
      return { ...file, error: e instanceof Error ? e.message : String(e) }
    }
  }

  private get writable(): Layer {
    const layer = this.source.layers.find((l) => l.write)
    if (!layer) throw new Error(`${this.source.name} has no folder to write to`)
    return layer
  }

  // ---- checking ----

  /** What the mod's loader makes of the files with these changes, without writing anything. */
  async check(changes: readonly FileChange[]): Promise<CheckAnswer> {
    const judge = this.source.judge
    const state = this.judge()
    if (!judge || !state.ready) return { judge: state }
    // A judge may lay the files out in a folder of its own: only what can be a file reaches it.
    const { kinds } = this.kinds()
    const unfit = changes.flatMap(({ kind, id }) => {
      const text = Object.hasOwn(kinds, kind) ? idFault(id) : `${this.source.mod} has no kind of file named “${kind}”.`
      return text === undefined ? [] : [{ kind, id, text }]
    })
    try {
      const verdict = await judge.ask(changes.filter((c) => !unfit.some((u) => u.kind === c.kind && u.id === c.id)))
      return { judge: judge.state(), verdict: { ...verdict, refused: [...unfit, ...verdict.refused] } }
    } catch (e) {
      return { judge: { ...judge.state(), ready: false, why: e instanceof Error ? e.message : String(e) } }
    }
  }

  // ---- saving ----

  save(changes: readonly FileChange[], label: string): Promise<SaveAnswer> {
    return this.inTurn(() => this.saveNow(changes, label))
  }

  /** One save at a time: the next begins when this one has written its files or been refused. */
  private inTurn<T>(work: () => Promise<T>): Promise<T> {
    const next = this.queue.then(work, work)
    this.queue = next.catch(() => undefined)
    return next
  }

  private async saveNow(changes: readonly FileChange[], label: string): Promise<SaveAnswer> {
    if (changes.length === 0) return { ok: false, error: 'There is nothing to save.' }
    const layer = this.writable
    const { kinds, schemas } = this.kinds()
    const known = new Schemas(schemas)
    const faults: { kind: string; id: string; text: string }[] = []
    const seen = new Set<string>()
    for (const c of changes) {
      const say = (text: string) => faults.push({ kind: c.kind, id: c.id, text })
      if (!Object.hasOwn(kinds, c.kind)) return { ok: false, error: `${this.source.mod} has no kind of file named “${c.kind}”.` }
      const fault = idFault(c.id)
      if (fault) say(fault)
      if (seen.has(`${c.kind}|${c.id}`)) say('This file is in the save twice.')
      seen.add(`${c.kind}|${c.id}`)
      if (c.value !== null) for (const p of problems(known, known.root(kinds[c.kind]), c.value)) say(p.at.length > 0 ? `${p.at.join(' › ')}: ${p.text}` : p.text)
    }
    if (faults.length > 0) return { ok: false, error: 'Not saved: some fields still need a change.', faults }
    const stale = this.stale(changes, layer)
    if (stale.length > 0) return { ok: false, error: 'Not saved: a file has changed on disk since you began.', stale }

    if (this.source.judge) {
      const state = this.source.judge.state()
      if (!state.ready) return { ok: false, error: `Not saved: ${state.why ?? 'the mod’s own check isn’t ready'}.`, judge: state }
      let before: Verdict
      let after: Verdict
      try {
        before = await this.source.judge.ask([])
        after = await this.source.judge.ask(changes)
      } catch (e) {
        return { ok: false, error: `Not saved: the mod’s own check could not run (${e instanceof Error ? e.message : String(e)}).`, judge: this.source.judge.state() }
      }
      const bad = after.refused.filter((r) => seen.has(`${r.kind}|${r.id}`) || !before.refused.some((b) => b.kind === r.kind && b.id === r.id))
      if (bad.length > 0) return { ok: false, error: 'Not saved: the mod itself would refuse this.', refused: bad }
      // The check takes a moment: nothing may have been written under it.
      const late = this.stale(changes, layer)
      if (late.length > 0) return { ok: false, error: 'Not saved: a file has changed on disk since you began.', stale: late }
    }

    const files = changes.flatMap((c) => {
      const rel = this.place(c.kind, c.id, layer)
      const at = path.join(this.root, rel)
      const before = fs.existsSync(at) ? fs.readFileSync(at, 'utf8') : null
      if (before === null && c.value === null) return []
      let after = c.value === null ? null : `${JSON.stringify(c.value, null, 2)}\n`
      if (after !== null && before?.includes('\r\n')) after = after.split('\n').join('\r\n')
      return [{ kind: c.kind, id: c.id, path: rel, before, after }]
    })
    // What is about to be replaced is kept first: if that fails nothing is touched, and if a write fails halfway the old text is there.
    const kept = this.keep({ time: new Date().toISOString(), label, files })
    this.writeAll(files.map((f) => ({ path: f.path, from: f.before, to: f.after })), () => fs.rmSync(kept, { force: true }))
    return { ok: true, files: this.now(files, layer), saves: this.notes() }
  }

  private stale(changes: readonly FileChange[], layer: Layer): DiskFile[] | { kind: string; id: string }[] {
    return changes.flatMap((c) => {
      const there = fs.existsSync(path.join(this.root, this.place(c.kind, c.id, layer)))
      const now = there ? this.read(c.kind, c.id, layer) : undefined
      return (now?.rev ?? null) === c.base ? [] : [now ?? { kind: c.kind, id: c.id }]
    })
  }

  private now(files: readonly { kind: string; id: string; path: string }[], layer: Layer): { kind: string; id: string; file: DiskFile | null }[] {
    return files.map((f) => ({ kind: f.kind, id: f.id, file: fs.existsSync(path.join(this.root, f.path)) ? this.read(f.kind, f.id, layer) : null }))
  }

  /** Every file or none: a write that fails puts back what was written before it, and `undone` is told that all is as it was. */
  private writeAll(files: readonly { path: string; from: string | null; to: string | null }[], undone: () => void): void {
    const top = path.join(this.root, this.writable.dir)
    const put = (rel: string, text: string | null) => {
      const at = path.join(this.root, rel)
      if (text === null) {
        fs.rmSync(at, { force: true })
        try {
          // A folder made for this file alone goes with it: rmdir takes only an empty one.
          for (let dir = path.dirname(at); dir.length > top.length && fs.readdirSync(dir).length === 0; dir = path.dirname(dir)) fs.rmdirSync(dir)
        } catch {
          // Something stands in that folder (a terminal, say): it stays, empty.
        }
        return
      }
      fs.mkdirSync(path.dirname(at), { recursive: true })
      const tmp = `${at}.${process.pid}.tmp`
      try {
        fs.writeFileSync(tmp, text, 'utf8')
        fs.renameSync(tmp, at)
      } finally {
        fs.rmSync(tmp, { force: true })
      }
    }
    try {
      for (const f of files) put(f.path, f.to)
    } catch (e) {
      const lost = files.filter((f) => {
        try {
          if (this.textNow(f.path) !== f.from) put(f.path, f.from)
          return false
        } catch {
          return true
        }
      })
      const why = e instanceof Error ? e.message : String(e)
      if (lost.length > 0) throw new Error(`${why}. These could not be put back, and what they held is kept in ${this.saves}: ${lost.map((f) => f.path).join(', ')}`)
      undone()
      throw e
    }
  }

  /** A file's text as it is now; null when there is none, and also when something else stands there. */
  private textNow(rel: string): string | null {
    const at = path.join(this.root, rel)
    return fs.existsSync(at) && fs.statSync(at).isFile() ? fs.readFileSync(at, 'utf8') : null
  }

  // ---- taking a save back ----

  private records(): { file: string; record: SaveRecord }[] {
    if (!fs.existsSync(this.saves)) return []
    return fs.readdirSync(this.saves).filter((f) => f.endsWith('.json')).sort().reverse().flatMap((file) => {
      try {
        return [{ file, record: JSON.parse(fs.readFileSync(path.join(this.saves, file), 'utf8')) as SaveRecord }]
      } catch {
        return []
      }
    })
  }

  /** Keeps what a save replaces, and gives the record's path. Records are counted: the clock can step back. */
  private keep(record: SaveRecord): string {
    fs.mkdirSync(this.saves, { recursive: true })
    const last = fs.readdirSync(this.saves).reduce((n, f) => Math.max(n, Number(/^(\d+)_/.exec(f)?.[1] ?? 0)), 0)
    const at = path.join(this.saves, `${String(last + 1).padStart(8, '0')}_${record.time.replace(/[:.]/g, '-')}.json`)
    fs.writeFileSync(at, JSON.stringify(record, null, 2))
    for (const old of this.records().slice(KEPT_SAVES)) fs.rmSync(path.join(this.saves, old.file), { force: true })
    return at
  }

  /** The last saves, the newest first. */
  notes(): SavedNote[] {
    return this.records().slice(0, 20).map(({ file, record }) => ({
      id: file.slice(0, -'.json'.length), time: record.time, label: record.label, undone: record.undone === true,
      files: record.files.map((f) => ({ kind: f.kind, id: f.id, how: f.before === null ? 'new' : f.after === null ? 'gone' : 'changed' })),
    }))
  }

  /** Puts back what a save replaced, if nothing has touched those files since. */
  undoSave(id: string): Promise<SaveAnswer> {
    return this.inTurn(async () => {
      const found = this.records().find((r) => r.file === `${id}.json`)
      if (!found) return { ok: false, error: 'That save is no longer kept.' }
      if (found.record.undone) return { ok: false, error: 'That save is already taken back.' }
      const layer = this.writable
      const moved = found.record.files.filter((f) => {
        const at = path.join(this.root, f.path)
        return (fs.existsSync(at) ? fs.readFileSync(at, 'utf8') : null) !== f.after
      })
      if (moved.length > 0) return { ok: false, error: `Not taken back: ${moved.map((f) => f.id).join(', ')} changed again after that save.` }
      const note = (undone: boolean) => fs.writeFileSync(path.join(this.saves, found.file), JSON.stringify({ ...found.record, undone }, null, 2))
      note(true)
      this.writeAll(found.record.files.map((f) => ({ path: f.path, from: f.after, to: f.before })), () => note(false))
      return { ok: true, files: this.now(found.record.files, layer), saves: this.notes() }
    })
  }
}

/** A file's value. A whole number too long to be held exactly would come back changed: such a file is not for this editor. */
function parseExact(text: string): Json {
  const look = (_key: string, value: unknown, context?: { source?: string }) => {
    if (typeof value === 'number' && Number.isInteger(value) && !Number.isSafeInteger(value) && /^-?\d+$/.test(context?.source ?? '')) throw new Error(`the number ${context?.source} is too long to be kept exactly here`)
    return value
  }
  return JSON.parse(text, look) as Json
}

function walk(dir: string, under = ''): string[] {
  if (!fs.existsSync(dir)) return []
  return fs.readdirSync(dir, { withFileTypes: true }).sort((a, b) => (a.name < b.name ? -1 : 1)).flatMap((e) => {
    if (e.isDirectory()) return walk(path.join(dir, e.name), `${under}${e.name}/`)
    return e.name.endsWith('.json') ? [under + e.name] : []
  })
}
