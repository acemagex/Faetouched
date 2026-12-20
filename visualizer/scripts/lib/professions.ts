// professions.json (B-040): the professions design from prototypes/professions/,
// gathered into one file with where each material is made and used. It only
// reads the design files (check2.js stays their checker); what it can't place
// becomes a warning shown in the tab. Called by build-data.ts with the pack's
// English names, and by build-professions.ts on its own.
import fs from 'node:fs'
import path from 'node:path'
import {
  chainKey,
  coreKey,
  msKey,
  nameParts,
  pathKey,
  PROF_CODES,
  ProfessionsFile,
  type Chain,
  type Core,
  type Material,
  type Primary,
  type Signature,
  type Step,
  type Use,
} from '../../src/shared/professions.ts'

/** The files the full design has; the rest of v2/ is read as found. */
const EXPECTED = ['palette.json', 'v2/structure.json', 'v2/primaries-1.json', 'v2/primaries-2.json', ...[1, 2, 3, 4].map((n) => `v2/pairs-${n}.json`), ...[2, 3, 4, 5].map((n) => `v2/trios-${n}.json`)]
/** Out-of-step words that name no material ("out: reward"). */
const NOT_MATERIALS = new Set(['reward'])
/** Pack names matched per material, at most. */
const PACK_MATCHES = 4
/** Same English name, different thing: the metal lead is not the leash ("Lead"). */
const NOT_THE_SAME = new Set(['lead>item:minecraft:lead'])

type Raw = Record<string, any>

export interface ProfessionsBuild {
  file: ProfessionsFile
  warnings: string[]
}

/**
 * @param dir     prototypes/professions/
 * @param repo    the repository, for the source paths shown
 * @param names   the pack's English names by key (names.json), for links to the other tabs
 */
export function buildProfessions(dir: string, repo: string, names: Record<string, string> = {}): ProfessionsBuild {
  const warnings: string[] = []
  const warn = (m: string) => warnings.push(m)
  const sources: string[] = []
  const rel = (f: string) => path.relative(repo, path.join(dir, f)).replace(/\\/g, '/')
  const read = (f: string): Raw | undefined => {
    const file = path.join(dir, f)
    if (!fs.existsSync(file)) return undefined
    try {
      const data = JSON.parse(fs.readFileSync(file, 'utf8')) as Raw
      sources.push(rel(f))
      return data
    } catch (e) {
      warn(`${rel(f)}: ${e instanceof Error ? e.message : String(e)}`)
      return undefined
    }
  }
  const v2 = path.join(dir, 'v2')
  const listed = (re: RegExp) => (fs.existsSync(v2) ? fs.readdirSync(v2).filter((f) => re.test(f)).sort().map((f) => `v2/${f}`) : [])
  const missing = EXPECTED.filter((f) => !fs.existsSync(path.join(dir, f))).map(rel)

  const pal = read('palette.json') ?? {}
  const structure = read('v2/structure.json') ?? {}

  // --- Materials: the palette, then each file's additions ---
  const materials: Material[] = []
  const add = (m: Raw, added?: string) =>
    materials.push({ name: m.n, form: m.f, src: m.src, st: m.st, uses: m.uses ?? '', proposed: m.proposed || undefined, added, made: [], used: [], mentioned: [], pack: [] })
  for (const m of pal.materials ?? []) add(m)

  // --- Cores ---
  const cores: Core[] = []
  for (const [prof, list] of Object.entries((pal.cores ?? {}) as Record<string, Raw[]>)) {
    if (!PROF_CODES.includes(prof)) warn(`palette.json: unknown profession "${prof}"`)
    for (const c of list) cores.push({ prof, tier: c.tier, machines: c.machines ?? [], technique: c.technique ?? null, teaches: c.teaches ?? '', founds: c.founds ?? null, makes: c.makes ?? [] })
  }

  // --- Primaries, pairs and trios ---
  const primaries: Primary[] = []
  const chains: Chain[] = []
  const files = [...listed(/^primaries-.*\.json$/), ...listed(/^pairs-.*\.json$/), ...listed(/^trios-.*\.json$/)]
  for (const f of files) {
    const d = read(f)
    if (!d) continue
    for (const a of d.additions ?? []) add(a, rel(f))
    for (const t of d.tiers ?? []) primaries.push({ prof: t.of, tier: t.tier, title: t.title, question: t.question, A: t.A, B: t.B })
    for (const [kind, list] of [['pair', d.pairs], ['trio', d.trios]] as const)
      for (const c of list ?? []) {
        const profs: string[] = kind === 'pair' ? c.pair : c.trio
        chains.push({ key: chainKey(kind, c.tier, profs), kind, tier: c.tier, profs, name: c.name, steps: c.steps, reward: c.reward })
      }
  }
  const seen = new Set<string>()
  for (const k of [...primaries.map((p) => `${p.prof}.${p.tier}`), ...chains.map((c) => c.key)]) {
    if (seen.has(k)) warn(`${k} is listed twice`)
    seen.add(k)
  }

  // --- Lookups by name (check2.js's rule: a name and each of its parts) ---
  const byName = new Map<string, Material>()
  for (const m of materials)
    for (const p of new Set([m.name, ...nameParts(m.name)])) {
      if (byName.has(p) && byName.get(p) !== m) warn(`material "${p}" is listed twice`)
      byName.set(p, m)
    }
  const unknown = new Map<string, string[]>()
  const resolve = (n: string, where: string): Material[] => {
    if (NOT_MATERIALS.has(n)) return []
    const whole = byName.get(n)
    if (whole) return [whole]
    const parts = nameParts(n).map((p) => byName.get(p))
    if (parts.every(Boolean)) return [...new Set(parts as Material[])]
    unknown.set(n, [...(unknown.get(n) ?? []), where])
    return []
  }
  const note = (list: 'made' | 'used', names: readonly string[], use: Use) => {
    for (const n of names)
      for (const m of resolve(n, use.key)) if (!m[list].some((u) => u.key === use.key && u.step === use.step)) m[list].push(use)
  }

  for (const c of cores) note('made', c.makes, { key: coreKey(c.prof, c.tier), step: -1 })
  const stepsOf: [string, Step[]][] = []
  for (const p of primaries) for (const side of ['A', 'B'] as const) stepsOf.push([pathKey(p.prof, p.tier, side), p[side].steps])
  for (const c of chains) stepsOf.push([c.key, c.steps])
  for (const [key, steps] of stepsOf)
    steps.forEach((s, i) => {
      note('used', s.in, { key, step: i })
      note('made', s.out, { key, step: i })
    })
  const milestones = ((structure.milestones ?? []) as Raw[]).map((m) => ({ id: m.id, after: m.after, opens: m.opens ?? null, name: m.name, story: m.story, parts: m.parts ?? {}, how: m.how ?? '' }))
  for (const m of milestones) note('used', Object.values(m.parts) as string[], { key: msKey(m.id), step: -1 })
  for (const [n, where] of unknown) warn(`"${n}" is in no palette or additions list (${[...new Set(where)].slice(0, 3).join(', ')}${new Set(where).size > 3 ? ', …' : ''})`)

  // --- Gases named in text, beyond the steps that take them in or out ---
  for (const g of materials.filter((m) => m.form === 'gas')) {
    const re = new RegExp(`\\b${g.name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\b`, 'i')
    const mention = (key: string, step: number, text: string) => {
      if (!re.test(text)) return
      if ([...g.made, ...g.used, ...g.mentioned].some((u) => u.key === key && u.step === step)) return
      g.mentioned.push({ key, step })
    }
    for (const p of primaries)
      for (const side of ['A', 'B'] as const) {
        const key = pathKey(p.prof, p.tier, side)
        mention(key, -1, p[side].tradeoff)
        p[side].steps.forEach((s, i) => mention(key, i, `${s.m} ${s.do}`))
      }
    for (const c of chains) {
      c.steps.forEach((s, i) => mention(c.key, i, `${s.m} ${s.do}`))
      const r = c.reward
      mention(c.key, -1, [r.what, r.add, r.changes, r.complication].filter(Boolean).join(' '))
    }
  }

  // --- Signatures, with the chain rewards that modulate them ---
  const signatures: Signature[] = ((structure.signatures ?? []) as Raw[]).map((s) => ({
    id: s.id,
    of: s.of,
    name: s.name,
    core: s.core,
    makes: s.makes,
    from: s.from,
    modulators: (s.modulators ?? []).map((m: Raw) => ({ core: m.core ?? null, kind: m.kind, add: m.add, changes: m.changes, complication: m.complication })),
  }))
  const sigById = new Map(signatures.map((s) => [s.id, s]))
  for (const c of chains) {
    const r = c.reward
    if (r.type !== 'modulator') continue
    const sig = r.modulates ? sigById.get(r.modulates) : undefined
    if (!sig) {
      warn(`${c.key}: its modulator reward names no signature process${r.modulates ? ` ("${r.modulates}")` : ''}`)
      continue
    }
    sig.modulators.push({ core: c.tier, kind: r.kind ?? 'modulator', add: r.add ?? '', changes: r.changes ?? '', complication: r.complication ?? '', via: c.key, what: r.what })
  }
  for (const s of signatures) s.modulators.sort((a, b) => (a.core ?? 0) - (b.core ?? 0) || Number(!!a.via) - Number(!!b.via))

  // --- Links into the other tabs: items and fluids whose English name is the material's ---
  const packByName = new Map<string, string[]>()
  for (const [key, name] of Object.entries(names)) {
    if (!key.startsWith('item:') && !key.startsWith('fluid:')) continue
    const n = name.toLowerCase()
    packByName.set(n, [...(packByName.get(n) ?? []), key])
  }
  for (const m of materials) m.pack = (packByName.get(m.name.toLowerCase()) ?? []).filter((k) => !NOT_THE_SAME.has(`${m.name}>${k}`)).slice(0, PACK_MATCHES)

  // --- Gaps worth a warning: a tier or pairing the design has no entry for ---
  for (const prof of PROF_CODES)
    for (let t = 1; t <= 5; t++) {
      if (!cores.some((c) => c.prof === prof && c.tier === t)) warn(`no shared core for ${prof} tier ${t}`)
      if (!primaries.some((p) => p.prof === prof && p.tier === t)) warn(`no primary for ${prof} tier ${t}`)
    }
  if (!missing.some((f) => f.includes('/pairs-')))
    for (let t = 2; t <= 5; t++) {
      const n = chains.filter((c) => c.kind === 'pair' && c.tier === t).length
      if (n !== 36) warn(`tier ${t} has ${n} pair chains, not 36`)
    }

  const file: ProfessionsFile = {
    builtAt: new Date().toISOString(),
    sources,
    missing,
    warnings,
    rules: pal.rules ?? [],
    cores,
    primaries,
    chains,
    milestones,
    signatures,
    materials,
  }
  // Fails loudly on a design file whose shape changed, so the tab never shows a half-read design.
  return { file: ProfessionsFile.parse(file), warnings }
}

/** The design's folder: PROFESSIONS_DIR when set (to try uncommitted files), else prototypes/professions/. */
export const professionsDir = (repo: string) => process.env.PROFESSIONS_DIR ?? path.join(repo, 'prototypes', 'professions')
