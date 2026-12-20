// The professions design (B-040; knowledge/systems/profession-principles.md): the shape of
// public/data/professions.json, which scripts/lib/professions.ts builds from
// prototypes/professions/ (palette.json, v2/structure.json, v2/primaries-*.json,
// v2/pairs-*.json, v2/trios-*.json), and its keys and lookups. Shared by the
// build and the app. Design names only: nothing here is a registry ID.
//
// Keys (decision 0010's global keys, one per entry):
//   prof:MET              a profession
//   core:MET.1            a profession's shared core of a tier
//   path:MET.1.A          one side of a tier's fork
//   chain:pair.2.SMI-TAI  a pair chain (professions in the data's order); chain:trio.2.MET-SMI-ART
//   sig:MET.bloom         a signature process
//   ms:M1                 a milestone
//   mat:<name>            a material or gas of the palette (or a file's additions)
// A step has no key of its own: it is its path or chain plus the URL's `step`.
import { z } from 'zod'

export const PROFS = [
  { code: 'MET', name: 'Metallurgist' },
  { code: 'SMI', name: 'Smith' },
  { code: 'ART', name: 'Artificer' },
  { code: 'CUL', name: 'Cultivator' },
  { code: 'ALC', name: 'Alchemist' },
  { code: 'ENC', name: 'Enchanter' },
  { code: 'PRO', name: 'Prospector' },
  { code: 'TAI', name: 'Tailor' },
  { code: 'MAS', name: 'Mason' },
] as const
export type ProfCode = (typeof PROFS)[number]['code']
export const PROF_CODES = PROFS.map((p) => p.code) as readonly string[]
export const profName = (code: string) => PROFS.find((p) => p.code === code)?.name ?? code

export const TIERS = [
  { n: 1, name: 'Foothold' },
  { n: 2, name: 'Bargain' },
  { n: 3, name: 'Court' },
  { n: 4, name: 'Market' },
  { n: 5, name: 'Muster' },
] as const
export const tierName = (n: number) => TIERS.find((t) => t.n === n)?.name ?? `Tier ${n}`

export const REWARD_TYPES = ['filler', 'frame', 'gear', 'modulator'] as const

const Step = z.object({
  /** The processing technique, or null for plain work. */
  t: z.string().nullable(),
  /** The machine or place. */
  m: z.string(),
  in: z.array(z.string()),
  out: z.array(z.string()),
  do: z.string(),
  /** Chains only: the profession that does the step. */
  by: z.string().optional(),
})
export type Step = z.infer<typeof Step>

const Path = z.object({ name: z.string(), tradeoff: z.string(), steps: z.array(Step) })
export type Path = z.infer<typeof Path>

const Core = z.object({
  prof: z.string(),
  tier: z.number().int(),
  machines: z.array(z.string()),
  technique: z.string().nullable(),
  teaches: z.string(),
  /** The signature process(es) it founds, by name ("The Grove; The Bog"). */
  founds: z.string().nullable(),
  makes: z.array(z.string()),
})
export type Core = z.infer<typeof Core>

const Primary = z.object({
  prof: z.string(),
  tier: z.number().int(),
  title: z.string(),
  question: z.string(),
  A: Path,
  B: Path,
})
export type Primary = z.infer<typeof Primary>

const Reward = z.object({
  type: z.enum(REWARD_TYPES),
  what: z.string(),
  /** A modulator: the signature it changes, and how (as a signature's modulators read). */
  modulates: z.string().optional(),
  kind: z.string().optional(),
  add: z.string().optional(),
  changes: z.string().optional(),
  complication: z.string().optional(),
})
export type Reward = z.infer<typeof Reward>

const Chain = z.object({
  key: z.string(),
  kind: z.enum(['pair', 'trio']),
  tier: z.number().int(),
  profs: z.array(z.string()),
  name: z.string(),
  steps: z.array(Step),
  reward: Reward,
})
export type Chain = z.infer<typeof Chain>

const Milestone = z.object({
  id: z.string(),
  after: z.number().int(),
  opens: z.number().int().nullable(),
  name: z.string(),
  story: z.string(),
  /** The part each profession brings: a material's name. */
  parts: z.record(z.string(), z.string()),
  how: z.string(),
})
export type Milestone = z.infer<typeof Milestone>

const Modulator = z.object({
  core: z.number().int().nullable(),
  kind: z.string(),
  add: z.string(),
  changes: z.string(),
  complication: z.string(),
  /** Set when a chain's reward is this modulator: the chain's key. */
  via: z.string().optional(),
  /** That reward's name. */
  what: z.string().optional(),
})
export type Modulator = z.infer<typeof Modulator>

const Signature = z.object({
  id: z.string(),
  of: z.string(),
  name: z.string(),
  core: z.number().int(),
  makes: z.string(),
  from: z.string(),
  modulators: z.array(Modulator),
})
export type Signature = z.infer<typeof Signature>

/** Where a material appears: the owner's key (core, path or chain) and the step (0-based; -1 a core's makes, a milestone's part). */
const Use = z.object({ key: z.string(), step: z.number().int() })
export type Use = z.infer<typeof Use>

const Material = z.object({
  name: z.string(),
  /** ore, metal, mineral, stone, plant, creature, fluid, fuel, component, byproduct, essence, cloth, gas */
  form: z.string(),
  /** raw, merchant, chain Tn or "<PROF> Tn". */
  src: z.string(),
  /** pack (exists in the pack), new (to be made) or gas. */
  st: z.string(),
  uses: z.string(),
  proposed: z.boolean().optional(),
  /** The file whose `additions` list it, if not the palette. */
  added: z.string().optional(),
  made: z.array(Use),
  used: z.array(Use),
  /** Gases only: steps, rewards and tradeoffs that name it in their text without taking it in or out. */
  mentioned: z.array(Use),
  /** Items and fluids in the pack whose English name is this name (a link into the other tabs). */
  pack: z.array(z.string()),
})
export type Material = z.infer<typeof Material>

export const ProfessionsFile = z.object({
  builtAt: z.string(),
  /** The files read, relative to the repository. */
  sources: z.array(z.string()),
  /** Expected files not found (the pair and trio files, before they are committed). */
  missing: z.array(z.string()),
  warnings: z.array(z.string()),
  rules: z.array(z.string()),
  cores: z.array(Core),
  primaries: z.array(Primary),
  chains: z.array(Chain),
  milestones: z.array(Milestone),
  signatures: z.array(Signature),
  materials: z.array(Material),
})
export type ProfessionsFile = z.infer<typeof ProfessionsFile>

// --- Keys --------------------------------------------------------------------------------

export const PROF_KINDS = ['prof', 'core', 'path', 'chain', 'sig', 'ms', 'mat'] as const
export type ProfKind = (typeof PROF_KINDS)[number]
export const isProfKey = (key: string) => (PROF_KINDS as readonly string[]).includes(key.slice(0, key.indexOf(':')))

export const profKey = (code: string) => `prof:${code}`
export const coreKey = (prof: string, tier: number) => `core:${prof}.${tier}`
export const pathKey = (prof: string, tier: number, side: 'A' | 'B') => `path:${prof}.${tier}.${side}`
export const chainKey = (kind: 'pair' | 'trio', tier: number, profs: readonly string[]) => `chain:${kind}.${tier}.${profs.join('-')}`
export const sigKey = (id: string) => `sig:${id}`
export const msKey = (id: string) => `ms:${id}`
export const matKey = (name: string) => `mat:${name}`

/** A material name in a step can name two palette entries' parts ("nickel, cobalt"): split as check2.js does. */
export const nameParts = (n: string) => n.split(/, | and /).map((s) => s.trim())

// --- Lookups -----------------------------------------------------------------------------

export interface ProfessionsIndex {
  file: ProfessionsFile
  cores: Map<string, Core>
  primaries: Map<string, Primary>
  chains: Map<string, Chain>
  sigs: Map<string, Signature>
  milestones: Map<string, Milestone>
  /** By name and by each part of a name (check2.js's rule). */
  materials: Map<string, Material>
  /** Item and fluid keys to the materials named after them. */
  byPackKey: Map<string, Material[]>
}

export function indexProfessions(file: ProfessionsFile): ProfessionsIndex {
  const materials = new Map<string, Material>()
  const byPackKey = new Map<string, Material[]>()
  for (const m of file.materials) {
    // The last listing wins, as in the build and check2.js (which warn about a name listed twice).
    for (const p of new Set([m.name, ...nameParts(m.name)])) materials.set(p, m)
    for (const k of m.pack) byPackKey.set(k, [...(byPackKey.get(k) ?? []), m])
  }
  return {
    file,
    cores: new Map(file.cores.map((c) => [coreKey(c.prof, c.tier), c])),
    primaries: new Map(file.primaries.map((p) => [`${p.prof}.${p.tier}`, p])),
    chains: new Map(file.chains.map((c) => [c.key, c])),
    sigs: new Map(file.signatures.map((s) => [s.id, s])),
    milestones: new Map(file.milestones.map((m) => [m.id, m])),
    materials,
    byPackKey,
  }
}

/** A path key's parts: `path:MET.1.A` -> MET, 1, A. */
export function parsePathKey(key: string) {
  const [prof, tier, side] = key.slice('path:'.length).split('.')
  return { prof, tier: Number(tier), side: side as 'A' | 'B' }
}

/** What an entry is called, for menus, the history and the detail panel. */
export function profEntryName(ix: ProfessionsIndex | undefined, key: string): string {
  const kind = key.slice(0, key.indexOf(':'))
  const id = key.slice(key.indexOf(':') + 1)
  switch (kind) {
    case 'prof':
      return profName(id)
    case 'core': {
      const [prof, tier] = id.split('.')
      return `${profName(prof)} tier ${tier} core`
    }
    case 'path': {
      const { prof, tier, side } = parsePathKey(key)
      const p = ix?.primaries.get(`${prof}.${tier}`)
      return p ? p[side].name : id
    }
    case 'chain':
      return ix?.chains.get(key)?.name ?? id
    case 'sig':
      return ix?.sigs.get(id)?.name ?? id
    case 'ms':
      return ix?.milestones.get(id)?.name ?? id
    default:
      return id
  }
}

/** The label a menu shows for the kind. */
export const PROF_KIND_LABEL: Record<ProfKind, string> = {
  prof: 'profession',
  core: 'shared core',
  path: 'path',
  chain: 'chain',
  sig: 'signature process',
  ms: 'milestone',
  mat: 'design material',
}
