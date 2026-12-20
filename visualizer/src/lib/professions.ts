// The professions tab's helpers (B-040): which view an entry opens in, the
// quest book (built once per data file), and how a place where a material
// appears is named.
import type { Pack } from '@/lib/data'
import type { Jump } from '@/lib/links'
import { buildBook, questFor, type Book } from '@/shared/quest-layout'
import { parsePathKey, profName, type ProfessionsFile, type ProfessionsIndex, type Use } from '@/shared/professions'

export const VIEWS = ['book', 'matrix', 'lanes', 'ladders', 'milestones', 'materials'] as const
export type ProfView = (typeof VIEWS)[number]
export const VIEW_LABEL: Record<ProfView, string> = { book: 'Quest book', matrix: 'Pair matrix', lanes: 'Tier lanes', ladders: 'Signatures', milestones: 'Milestones', materials: 'Materials' }

const kindOf = (key: string) => key.slice(0, key.indexOf(':'))
const idOf = (key: string) => key.slice(key.indexOf(':') + 1)

/** The view an entry opens in when no view is asked for. */
const HOME: Record<string, ProfView> = { mat: 'materials', sig: 'ladders', ms: 'milestones', chain: 'matrix', path: 'lanes', core: 'lanes', prof: 'lanes' }

const books = new WeakMap<ProfessionsFile, Book>()
export function bookOf(ix: ProfessionsIndex): Book {
  let b = books.get(ix.file)
  if (!b) books.set(ix.file, (b = buildBook(ix.file)))
  return b
}

export function profEntryExists(pack: Pack, key: string): boolean {
  const ix = pack.prof
  if (!ix) return false
  const id = idOf(key)
  switch (kindOf(key)) {
    case 'prof':
      return ix.file.cores.some((c) => c.prof === id)
    case 'core':
      return ix.cores.has(key)
    case 'path': {
      const { prof, tier } = parsePathKey(key)
      return ix.primaries.has(`${prof}.${tier}`)
    }
    case 'chain':
      return ix.chains.has(key)
    case 'sig':
      return ix.sigs.has(id)
    case 'ms':
      return ix.milestones.has(id)
    case 'mat':
      return ix.materials.has(id)
  }
  return false
}

/** The professions tab with an entry selected; `book` opens the quest book at its quest. */
export function professionsJump(pack: Pack, key: string, view?: ProfView): Jump {
  const v = view ?? HOME[kindOf(key)] ?? 'lanes'
  if (v === 'book' && pack.prof) {
    const qu = questFor(bookOf(pack.prof), key)
    return { to: '/quests', search: { view: v, sel: key, ch: qu?.chapter, q: undefined } }
  }
  return { to: '/quests', search: { view: v, sel: key } }
}

/** "MET tier 2 path A, step 3" and the like, for lists of where a material appears. */
export function useText(ix: ProfessionsIndex, u: Use): string {
  const id = idOf(u.key)
  const step = u.step >= 0 ? `, step ${u.step + 1}` : ''
  switch (kindOf(u.key)) {
    case 'core': {
      const [prof, tier] = id.split('.')
      return `${profName(prof)} tier ${tier} core`
    }
    case 'path': {
      const { prof, tier, side } = parsePathKey(u.key)
      const p = ix.primaries.get(`${prof}.${tier}`)
      return `${profName(prof)} T${tier} ${side}: ${p?.[side].name ?? '?'}${u.step < 0 ? ' (tradeoff)' : step}`
    }
    case 'chain': {
      const c = ix.chains.get(u.key)
      return `${c ? `${c.profs.join('-')} T${c.tier} ${c.kind}: ${c.name}` : id}${u.step < 0 ? ' (reward)' : step}`
    }
    case 'ms':
      return `${id}: ${ix.milestones.get(id)?.name ?? ''} (part)`
  }
  return u.key
}
