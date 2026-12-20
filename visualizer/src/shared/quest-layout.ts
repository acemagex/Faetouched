// The professions design laid out as FTB Quests would hold it (B-040): chapter
// groups, chapters, and quests with x, y, shape, size and dependencies, placed
// by fixed rules rather than a graph layout, so the same positions can later be
// written out as the quest files (config/ftbquests/quests/). Units are FTB
// Quests' own: one unit is a size-1 quest's width.
//
// The book (the author's pick, 2026-11-20):
//   Professions   nine chapters, one per profession, its five tiers left to right:
//                 [M link] → core → fork ◆ → path A (above) / path B (below) → part
//   Crossings     "Pairs · Tier n" and "Trios · Tier n": each chain a short row,
//                 starting from links to its professions' cores, ending in its reward
//   The Veil      the milestones, each fed by links to the nine parts
//
// FTB Quests 2101.1.38 settings this uses (read from its jar, 2026-11-20): the
// shapes (circle, square, rsquare, diamond, pentagon, hexagon, octagon, heart,
// gear, none), size, quest links (a quest shown in another chapter), chapter
// groups, `dependency_requirement` "one_completed" (a part needs either path),
// `max_completable_dependents` (the fork: completing one path excludes the
// other; knowledge/proposals/exclusive-choices.md) and optional quests.
import {
  coreKey,
  msKey,
  pathKey,
  PROFS,
  PROF_CODES,
  profName,
  tierName,
  type Chain,
  type ProfessionsFile,
  type Reward,
} from './professions.ts'

export type QuestShape = 'circle' | 'square' | 'rsquare' | 'diamond' | 'pentagon' | 'hexagon' | 'octagon' | 'heart' | 'gear'
export type QuestKind = 'core' | 'fork' | 'step' | 'part' | 'milestone' | 'reward' | 'link'

export interface Quest {
  /** Unique in the book. */
  id: string
  chapter: string
  kind: QuestKind
  /** The design entry it shows (core:, path:, chain:, ms:): the detail panel opens it. */
  key: string
  /** A step of a path or chain (0-based). */
  step?: number
  x: number
  y: number
  size: number
  shape: QuestShape
  label: string
  deps: string[]
  /** "one_completed": unlocked by any one dependency (FTB's default is all). */
  requirement?: 'one_completed'
  /** FTB's max_completable_dependents: 1 on a fork. */
  maxDependents?: number
  optional?: boolean
  side?: 'A' | 'B'
  /** The profession doing it (colours the quest). */
  prof?: string
  /** A quest link: the quest it shows. */
  linkTo?: string
  reward?: Reward['type']
}

export interface Label {
  chapter: string
  x: number
  y: number
  text: string
  /** A tier's heading (larger) or a chain's name. */
  big?: boolean
}

export interface Chapter {
  id: string
  group: 'professions' | 'crossings' | 'veil'
  title: string
  /** The design entry the chapter is about, for its menu. */
  key?: string
}

export interface Book {
  chapters: Chapter[]
  quests: Quest[]
  labels: Label[]
  byId: Map<string, Quest>
}

export const GROUPS: { id: Chapter['group']; title: string }[] = [
  { id: 'veil', title: 'The Veil' },
  { id: 'professions', title: 'Professions' },
  { id: 'crossings', title: 'Crossings' },
]

/** One shape per role; the author may well change these. */
export const SHAPE: Record<QuestKind, QuestShape> = { core: 'square', fork: 'diamond', step: 'circle', part: 'rsquare', milestone: 'octagon', reward: 'pentagon', link: 'circle' }
export const REWARD_SHAPE: Record<Reward['type'], QuestShape> = { filler: 'pentagon', frame: 'hexagon', gear: 'gear', modulator: 'heart' }
const SIZE: Record<QuestKind, number> = { core: 1.75, fork: 1.25, step: 1, part: 1.25, milestone: 2.5, reward: 1.25, link: 0.75 }

/** Spacing, in quest units. */
const STEP_DX = 1.6
const PATH_DY = 1.6

export const profChapterId = (code: string) => `prof-${code}`
export const crossChapterId = (kind: 'pair' | 'trio', tier: number) => `${kind}s-${tier}`

/** Pairs and trios in the matrix's order: by their professions' places in PROFS. */
const order = (c: Chain) => c.profs.map((p) => PROF_CODES.indexOf(p)).join('.')

export function buildBook(file: ProfessionsFile): Book {
  const chapters: Chapter[] = []
  const quests: Quest[] = []
  const labels: Label[] = []
  const q = (x: Quest) => (quests.push(x), x.id)

  // --- The Veil: milestones fed by the nine parts ---
  chapters.push({ id: 'veil', group: 'veil', title: 'The Veil' })
  const milestones = [...file.milestones].sort((a, b) => a.after - b.after)
  milestones.forEach((m, i) => {
    const x0 = i * 7
    labels.push({ chapter: 'veil', x: x0 + 1.5, y: -5.6, text: `${m.id} · ${m.name}`, big: true })
    PROFS.forEach((p, k) =>
      q({ id: `veil:${m.id}:${p.code}`, chapter: 'veil', kind: 'link', key: msKey(m.id), x: x0, y: -4 + k, size: SIZE.link, shape: SHAPE.part, label: m.parts[p.code] ?? '?', deps: [], prof: p.code, linkTo: `part:${p.code}.${m.after}` }),
    )
    // Dependencies name the real quests: a quest link holds only shape, size and place in FTB Quests.
    q({ id: `ms:${m.id}`, chapter: 'veil', kind: 'milestone', key: msKey(m.id), x: x0 + 3, y: 0, size: SIZE.milestone, shape: SHAPE.milestone, label: m.name, deps: PROFS.map((p) => `part:${p.code}.${m.after}`) })
  })

  // --- One chapter per profession ---
  for (const p of PROFS) {
    const ch = profChapterId(p.code)
    chapters.push({ id: ch, group: 'professions', title: p.name, key: `prof:${p.code}` })
    let x = 0
    let prev: string | undefined
    for (let t = 1; t <= 5; t++) {
      const prim = file.primaries.find((x) => x.prof === p.code && x.tier === t)
      const core = file.cores.find((c) => c.prof === p.code && c.tier === t)
      labels.push({ chapter: ch, x, y: -3.4, text: `Tier ${t} · ${tierName(t)}${prim ? ` — ${prim.title}` : ''}`, big: true })
      const before = file.milestones.find((m) => m.opens === t)
      if (before) {
        q({ id: `${ch}:link:${before.id}`, chapter: ch, kind: 'link', key: msKey(before.id), x, y: 0, size: 1.5, shape: SHAPE.milestone, label: before.name, deps: [], linkTo: `ms:${before.id}` })
        prev = `ms:${before.id}`
        x += 2.25
      }
      const coreId = q({ id: `core:${p.code}.${t}`, chapter: ch, kind: 'core', key: coreKey(p.code, t), x, y: 0, size: SIZE.core, shape: SHAPE.core, label: core ? `Core: ${core.makes.at(-1) ?? 'tier ' + t}` : `Core ${t} (missing)`, deps: prev ? [prev] : [], prof: p.code })
      x += 2
      if (!prim) {
        prev = coreId
        x += 1.5
        continue
      }
      const forkId = q({ id: `fork:${p.code}.${t}`, chapter: ch, kind: 'fork', key: pathKey(p.code, t, 'A'), x, y: 0, size: SIZE.fork, shape: SHAPE.fork, label: prim.question, deps: [coreId], maxDependents: 1, prof: p.code })
      x += 1.6
      const ends: string[] = []
      for (const side of ['A', 'B'] as const) {
        let last = forkId
        prim[side].steps.forEach((s, i) => {
          last = q({ id: `${pathKey(p.code, t, side)}#${i}`, chapter: ch, kind: 'step', key: pathKey(p.code, t, side), step: i, x: x + i * STEP_DX, y: side === 'A' ? -PATH_DY : PATH_DY, size: SIZE.step, shape: SHAPE.step, label: s.out.join(', ') || s.do, deps: [last], side, prof: p.code })
        })
        labels.push({ chapter: ch, x, y: side === 'A' ? -PATH_DY - 0.95 : PATH_DY + 0.95, text: `${side} · ${prim[side].name}` })
        ends.push(last)
      }
      x += Math.max(prim.A.steps.length, prim.B.steps.length) * STEP_DX + 0.3
      const ms = file.milestones.find((m) => m.after === t)
      prev = q({ id: `part:${p.code}.${t}`, chapter: ch, kind: 'part', key: ms ? msKey(ms.id) : coreKey(p.code, t), x, y: 0, size: SIZE.part, shape: SHAPE.part, label: ms?.parts[p.code] ?? 'part', deps: ends, requirement: 'one_completed', prof: p.code })
      x += 2.5
    }
  }

  // --- Crossings: pairs and trios per tier, each chain a row ---
  for (const kind of ['pair', 'trio'] as const)
    for (let t = 2; t <= 5; t++) {
      const list = file.chains.filter((c) => c.kind === kind && c.tier === t).sort((a, b) => order(a).localeCompare(order(b), undefined, { numeric: true }))
      if (!list.length) continue
      const ch = crossChapterId(kind, t)
      chapters.push({ id: ch, group: 'crossings', title: `${kind === 'pair' ? 'Pairs' : 'Trios'} · Tier ${t}` })
      const cols = kind === 'pair' ? 4 : 3
      const rowH = kind === 'pair' ? 2.6 : 3.4
      const colW = Math.max(...list.map((c) => 1.4 + c.steps.length * 1.25 + 1.6)) + 0.8
      list.forEach((c, i) => {
        const x0 = (i % cols) * colW
        const y0 = Math.floor(i / cols) * rowH
        labels.push({ chapter: ch, x: x0 - 0.4, y: y0 - 1.35 - (kind === 'trio' ? 0.3 : 0), text: `${c.name} (${c.profs.join(' + ')})` })
        c.profs.forEach((prof, k) =>
          q({ id: `${c.key}:in:${prof}`, chapter: ch, kind: 'link', key: coreKey(prof, t), x: x0, y: y0 + (k - (c.profs.length - 1) / 2) * 0.85, size: SIZE.link, shape: SHAPE.core, label: `${profName(prof)} core ${t}`, deps: [], prof, linkTo: `core:${prof}.${t}` }),
        )
        let last: string[] = c.profs.map((prof) => `core:${prof}.${t}`)
        c.steps.forEach((s, k) => {
          last = [q({ id: `${c.key}#${k}`, chapter: ch, kind: 'step', key: c.key, step: k, x: x0 + 1.4 + k * 1.25, y: y0, size: SIZE.step, shape: SHAPE.step, label: s.out.join(', ') || s.do, deps: last, optional: true, prof: s.by })]
        })
        q({ id: `${c.key}:reward`, chapter: ch, kind: 'reward', key: c.key, x: x0 + 1.4 + c.steps.length * 1.25 + 0.3, y: y0, size: SIZE.reward, shape: REWARD_SHAPE[c.reward.type], label: c.reward.what, deps: last, optional: true, reward: c.reward.type })
      })
    }

  return { chapters, quests, labels, byId: new Map(quests.map((x) => [x.id, x])) }
}

/** The quest a design key (and step) shows first in the book, for "Show in quest book". */
export function questFor(book: Book, key: string, step?: number): Quest | undefined {
  const kind = key.slice(0, key.indexOf(':'))
  if (kind === 'path' && step === undefined) return book.byId.get(`${key}#0`)
  if (step !== undefined) return book.byId.get(`${key}#${step}`)
  if (kind === 'core') return book.byId.get(key)
  if (kind === 'ms') return book.byId.get(`ms:${key.slice(3)}`)
  if (kind === 'chain') return book.byId.get(`${key}#0`)
  if (kind === 'prof') return book.byId.get(`core:${key.slice(5)}.1`)
  return undefined
}

/** What FTB Quests would be told about a quest, as lines for the detail panel. */
export function questSettings(qu: Quest, book: Book): string[] {
  const out = [`shape: ${qu.shape}`, `size: ${qu.size}`, `x: ${qu.x.toFixed(2)}, y: ${qu.y.toFixed(2)}`]
  const name = (d: string) => {
    const x = book.byId.get(d)
    if (!x) return d
    return x.kind === 'step' ? `${x.side ?? x.prof ?? ''}${(x.step ?? 0) + 1} ${x.label}` : x.label
  }
  if (qu.deps.length) out.push(`dependencies: ${qu.deps.map(name).join('; ')}`)
  if (qu.requirement) out.push(`dependency_requirement: ${qu.requirement}`)
  if (qu.maxDependents) out.push(`max_completable_dependents: ${qu.maxDependents} (choosing one path excludes the other)`)
  if (qu.optional) out.push('optional: true')
  if (qu.linkTo) out.push(`quest link to: ${book.byId.get(qu.linkTo)?.label ?? qu.linkTo} (${book.byId.get(qu.linkTo)?.chapter ?? '?'})`)
  return out
}
