// Builds the app's data (public/data/) from the in-game export.
//
// Reads:  minecraft/local/visualizer/   (zz_dump_visualizer.js, on world load or /reload)
//         minecraft/local/dumps/        (zz_dump_registries.js: item and fluid IDs, tags)
//         reference/modlist.csv         (mod names, versions, jar files)
//         the mod jars and the vanilla client jar (English names)
//         minecraft/icon-exports-x32/   (Icon Exporter's PNGs; served, not copied)
//         minecraft/kubejs/assets/      (the fallback for items without one: their
//                                        texture layers, scripts/lib/textures.ts)
//         scope.json5                   (what the pack's progression uses)
// Writes: public/data/*.json, validated against src/shared/data.ts (links.json
//         is the cross-link index, scripts/lib/links.ts), and
//         public/data/raw/<namespace>.json, the recipes' own JSON for the detail panel, and
//         public/data/mods/<namespace>.json, each namespace's items and blocks for the mods tab, and
//         public/data/textures/, the fallback icons' texture layers.
//         Also reads knowledge/technical/mods/**/*.md, suite/*/docs/index.md, and
//         reference/testpack-tiers.json for the mods tab.
//         biomes.json (scripts/lib/biomes.ts) comes from the export's biomes, features, loot and entities.
//
// Run: npm run data
import fs from 'node:fs'
import path from 'node:path'
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import JSON5 from 'json5'
import { unzipSync } from 'fflate'
import { z } from 'zod'
import { DATA_FILES, ModEntriesFile, type DataFiles, type ModConcept, type ModEntry, type ModInfo, type Recipe, type RecipeTypeInfo } from '../src/shared/data.ts'
import { adapt } from './lib/adapters.ts'
import { buildLinks } from './lib/links.ts'
import { buildBiomes } from './lib/biomes.ts'
import { textureIcons } from './lib/textures.ts'
import { buildProfessions, professionsDir } from './lib/professions.ts'
import { buildMobs, type MobJar } from './lib/mobs.ts'
import { buildBiomeIndex } from '../src/shared/biome-index.ts'
import { buildRecipeIndex, recipesContaining } from '../src/shared/recipe-index.ts'

const HERE = path.dirname(fileURLToPath(import.meta.url))
const APP = path.resolve(HERE, '..')
const REPO = path.resolve(APP, '..')
const GAME = path.join(REPO, 'minecraft')
const EXPORT = path.join(GAME, 'local', 'visualizer')
const DUMPS = path.join(GAME, 'local', 'dumps')
const ICONS = path.join(GAME, 'icon-exports-x32')
const KUBEJS_ASSETS = path.join(GAME, 'kubejs', 'assets')
const OUT = path.join(APP, 'public', 'data')
const { prismPath } = createRequire(import.meta.url)('../../tools/prism-data.js') as { prismPath(...parts: string[]): string }
const VANILLA_JAR = prismPath('libraries', 'com', 'mojang', 'minecraft', '1.21.1', 'minecraft-1.21.1-client.jar')

const warnings: string[] = []
const warn = (m: string) => {
  warnings.push(m)
  console.warn('warning: ' + m)
}
const readJson = (file: string): unknown => JSON.parse(fs.readFileSync(file, 'utf8'))
const ns = (id: string) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')

// --- Inputs, validated -----------------------------------------------------------

const ExportMeta = z.object({
  exported_at: z.string(),
  sections: z.record(z.string(), z.object({ count: z.number(), failed: z.number(), errors: z.array(z.string()) })),
})
const RecipeJson = z.looseObject({ type: z.string(), _recipe_type: z.string().optional() })
const RecipeNamespaceFile = z.record(z.string(), RecipeJson)
const Scope = z.object({
  roots: z.array(z.string()).default([]),
  alwaysNamespaces: z.array(z.string()).default([]),
  exclude: z.object({ namespaces: z.array(z.string()).default([]), types: z.array(z.string()).default([]) }).default({ namespaces: [], types: [] }),
  mods: z.object({ variants: z.array(z.string()).default([]) }).default({ variants: [] }),
})

function loadExport() {
  const metaFile = path.join(EXPORT, 'meta.json')
  if (!fs.existsSync(metaFile)) throw new Error(`No export at ${EXPORT}. Load a world (or /reload) with zz_dump_visualizer.js installed.`)
  const meta = ExportMeta.parse(readJson(metaFile))
  for (const [name, s] of Object.entries(meta.sections)) if (s.failed) warn(`export section ${name}: ${s.failed} failed, e.g. ${s.errors[0]}`)
  const raw: Record<string, Record<string, z.infer<typeof RecipeJson>>> = {}
  const dir = path.join(EXPORT, 'recipes')
  // Only the namespaces the latest export wrote: it can't delete files, so a removed mod's recipes stay
  // behind (feywild, chipped and four more on 2026-11-25; tools/export-files.js does the same for the tools).
  const listed: unknown = (readJson(metaFile) as { sections?: { recipes?: { namespaces?: unknown } } }).sections?.recipes?.namespaces
  const live = Array.isArray(listed) ? new Set(listed as string[]) : null
  const stale: string[] = []
  for (const file of fs.readdirSync(dir).filter((f) => f.endsWith('.json'))) {
    if (live && !live.has(file.slice(0, -5))) { stale.push(file.slice(0, -5)); continue }
    const parsed = RecipeNamespaceFile.safeParse(readJson(path.join(dir, file)))
    if (!parsed.success) throw new Error(`recipes/${file} is malformed: ${z.prettifyError(parsed.error)}`)
    raw[file.slice(0, -5)] = parsed.data
  }
  if (stale.length) warn(`skipped recipe files the latest export didn't write (removed mods): ${stale.join(', ')}`)
  return { meta, raw }
}

/** A mod ID from modlist.csv, with its jar. */
interface JarMod {
  id: string
  name: string
  version: string
  enabled: boolean
  file: string
  /** Every mod ID the jar declares. */
  ids: string[]
}

function loadMods(): Map<string, JarMod> {
  const lines = fs.readFileSync(path.join(REPO, 'reference', 'modlist.csv'), 'utf8').trim().split(/\r?\n/)
  const header = parseCsvLine(lines[0])
  const col = (name: string) => header.indexOf(name)
  const mods = new Map<string, JarMod>()
  for (const line of lines.slice(1)) {
    const c = parseCsvLine(line)
    const ids = c[col('mod_ids')].split(' ').filter(Boolean)
    for (const id of ids) {
      mods.set(id, { id, name: c[col('name')], version: c[col('version')], enabled: c[col('enabled')] === 'True', file: c[col('file')], ids })
    }
  }
  mods.set('minecraft', { id: 'minecraft', name: 'Minecraft', version: '1.21.1', enabled: true, file: '', ids: ['minecraft'] })
  return mods
}

/**
 * Loads curated mod docs from knowledge/technical/mods/<group>/<mod>.md (plus suite/<mod>/docs/index.md
 * and fixes/docs/index.md) and merges test-pack tiers from reference/testpack-tiers.json.
 * Stores repo-relative doc paths in `file` so GitHub links resolve directly.
 */
function loadConcepts(): Map<string, ModConcept> {
  const byMod = new Map<string, ModConcept>()
  const firstOf = new Set<string>()
  const tiersPath = path.join(REPO, 'reference', 'testpack-tiers.json')
  const tiersMap: Record<string, { title?: string; tier?: string; reason?: string }> = fs.existsSync(tiersPath)
    ? (JSON.parse(fs.readFileSync(tiersPath, 'utf8')).mods ?? {})
    : {}

  const unquote = (s = '') => s.replace(/^["'](.*)["']$/, '$1')
  const list = (s = '') => s.replace(/^\[|\]$/g, '').split(',').map((x) => x.trim()).filter(Boolean)

  const readDoc = (absFile: string, relFile: string, fallbackId: string, fallbackTag?: string) => {
    const text = fs.readFileSync(absFile, 'utf8')
    const front = /^---\r?\n([\s\S]*?)\r?\n---/.exec(text)?.[1]
    if (!front) return
    const fields = new Map<string, string>()
    for (const line of front.split(/\r?\n/)) {
      const m = /^(\w+):\s*(.*)$/.exec(line)
      if (m) fields.set(m[1], m[2].trim())
    }
    const ids = [...(fields.get('mods') ?? '').matchAll(/([\w.-]+)\s*:/g)].map((m) => m[1])
    if (ids.length === 0) ids.push(fallbackId)
    const primary = ids[0]
    const tier = fields.get('testpack') || tiersMap[primary]?.tier
    const parsedTags = list(fields.get('tags'))
    const concept: ModConcept = {
      file: relFile,
      description: unquote(fields.get('summary') ?? fields.get('description')),
      status: fields.get('status') ?? '',
      ...(tier ? { testpack: tier } : {}),
      tags: parsedTags.length ? parsedTags : (fallbackTag ? [fallbackTag] : []),
    }
    ids.forEach((id, i) => {
      if (i === 0) firstOf.add(id)
      if (i === 0 || !firstOf.has(id)) byMod.set(id, concept)
    })
  }

  const walk = (dir: string, groupTag?: string) => {
    if (!fs.existsSync(dir)) return
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const abs = path.join(dir, entry.name)
      if (entry.isDirectory()) walk(abs, entry.name)
      else if (entry.name.endsWith('.md') && entry.name !== 'index.md') {
        const rel = path.relative(REPO, abs).split(path.sep).join('/')
        readDoc(abs, rel, path.basename(entry.name, '.md'), groupTag)
      }
    }
  }

  const v2ModsDir = path.join(REPO, 'knowledge', 'technical', 'mods')
  if (fs.existsSync(v2ModsDir)) walk(v2ModsDir)
  else walk(path.join(REPO, 'knowledge', 'mods'))

  const suiteDir = path.join(REPO, 'suite')
  if (fs.existsSync(suiteDir)) {
    for (const d of fs.readdirSync(suiteDir, { withFileTypes: true })) {
      if (!d.isDirectory()) continue
      const idx = path.join(suiteDir, d.name, 'docs', 'index.md')
      if (fs.existsSync(idx)) readDoc(idx, `suite/${d.name}/docs/index.md`, d.name, 'suite')
    }
  }
  const fixesIdx = path.join(REPO, 'fixes', 'docs', 'index.md')
  if (fs.existsSync(fixesIdx)) readDoc(fixesIdx, 'fixes/docs/index.md', 'faetouched_fixes', 'suite')

  // Ensure every enabled mod in reference/testpack-tiers.json gets its testpack tier even without a curated note.
  for (const [id, entry] of Object.entries(tiersMap)) {
    const existing = byMod.get(id)
    if (existing) {
      if (!existing.testpack && entry.tier) existing.testpack = entry.tier
    } else {
      byMod.set(id, {
        file: 'knowledge/generated/mod-catalog.md',
        description: entry.reason ?? '',
        status: 'active',
        ...(entry.tier ? { testpack: entry.tier } : {}),
        tags: [],
      })
    }
  }
  return byMod
}

/** Display names for namespaces with items but no mod ID in modlist.csv. */
const PSEUDO_MODS: Record<string, string> = { faetouched: 'Faetouched (the pack)' }

function parseCsvLine(line: string): string[] {
  const out: string[] = []
  let cur = ''
  let quoted = false
  for (let i = 0; i < line.length; i++) {
    const ch = line[i]
    if (quoted) {
      if (ch === '"' && line[i + 1] === '"') { cur += '"'; i++ }
      else if (ch === '"') quoted = false
      else cur += ch
    } else if (ch === '"') quoted = true
    else if (ch === ',') { out.push(cur); cur = '' }
    else cur += ch
  }
  out.push(cur)
  return out
}

/** English names from every enabled jar's assets/<ns>/lang/en_us.json. */
function loadLang(mods: Map<string, JarMod>): Map<string, string> {
  const lang = new Map<string, string>()
  const jars = new Set<string>()
  if (fs.existsSync(VANILLA_JAR)) jars.add(VANILLA_JAR)
  else warn(`vanilla client jar not found at ${VANILLA_JAR}: vanilla names fall back to IDs`)
  for (const m of mods.values()) if (m.enabled && m.file) jars.add(path.join(GAME, 'mods', m.file))
  for (const jar of jars) {
    if (!fs.existsSync(jar)) continue
    try {
      const files = unzipSync(fs.readFileSync(jar), { filter: (f) => /^assets\/[^/]+\/lang\/en_us\.json$/.test(f.name) })
      for (const data of Object.values(files)) {
        try {
          const entries = JSON5.parse(new TextDecoder().decode(data)) as Record<string, unknown>
          for (const [k, v] of Object.entries(entries)) if (typeof v === 'string' && !lang.has(k)) lang.set(k, v)
        } catch {
          /* a broken lang file only costs names */
        }
      }
    } catch (e) {
      warn(`could not read ${path.basename(jar)}: ${(e as Error).message}`)
    }
  }
  return lang
}

function loadTags(): Map<string, string[]> {
  // zz_dump_registries.js writes "#ns:path [registry]" -> "a, b, c"
  const raw = readJson(path.join(DUMPS, 'tags.json')) as Record<string, string>
  const tags = new Map<string, string[]>()
  for (const [k, v] of Object.entries(raw)) {
    const m = /^#(\S+) \[(item|fluid|block)\]$/.exec(k)
    if (m) tags.set(`${m[2] === 'item' ? 'tag' : m[2] + '_tag'}:${m[1]}`, v ? v.split(', ') : [])
  }
  return tags
}

// --- Scope ---------------------------------------------------------------------------

/**
 * In scope: recipes in an always-in namespace, plus every recipe needed,
 * transitively, to make a root or an always-in recipe's inputs (so the pack's
 * own chains reach the ore, B-023). Tag inputs are leaves for now (any member
 * satisfies them); the recipe tree (phase 3) decides how far to follow them.
 */
function applyScope(recipes: Recipe[], scope: z.infer<typeof Scope>, known: Set<string>) {
  const excludedNs = new Set(scope.exclude.namespaces)
  const excludedTypes = new Set(scope.exclude.types)
  const always = new Set(scope.alwaysNamespaces)
  const usable = recipes.filter((r) => always.has(ns(r.id)) || (!excludedNs.has(ns(r.id)) && !excludedTypes.has(r.type)))
  const producers = new Map<string, Recipe[]>()
  for (const r of usable)
    for (const s of r.outputs)
      for (const a of s.alts) if (a.kind === 'item' || a.kind === 'fluid') {
        const key = `${a.kind}:${a.id}`
        producers.set(key, [...(producers.get(key) ?? []), r])
      }
  const queue: string[] = []
  for (const root of scope.roots) {
    const key = root.startsWith('fluid:') ? root : `item:${root.replace(/^item:/, '')}`
    if (!known.has(key)) warn(`scope root ${root} is not a known item or fluid`)
    queue.push(key)
  }
  for (const r of recipes)
    if (always.has(ns(r.id))) for (const s of r.inputs) for (const a of s.alts) if (a.kind === 'item' || a.kind === 'fluid') queue.push(`${a.kind}:${a.id}`)
  const seen = new Set<string>()
  while (queue.length) {
    const key = queue.pop()!
    if (seen.has(key)) continue
    seen.add(key)
    for (const r of producers.get(key) ?? []) {
      r.inScope = true
      for (const s of r.inputs) for (const a of s.alts) if (a.kind === 'item' || a.kind === 'fluid') queue.push(`${a.kind}:${a.id}`)
    }
  }
  for (const r of recipes) if (always.has(ns(r.id))) r.inScope = true
}

// --- Build -------------------------------------------------------------------------

function main() {
  const started = Date.now()
  const { meta: exportMeta, raw } = loadExport()
  const scope = Scope.parse(JSON5.parse(fs.readFileSync(path.join(APP, 'scope.json5'), 'utf8')))
  const mods = loadMods()

  // Normalize every recipe through its adapter.
  const recipes: Recipe[] = []
  const missingType = new Map<string, number>()
  for (const file of Object.values(raw)) {
    for (const [id, json] of Object.entries(file)) {
      const { _recipe_type, ...own } = json
      // Absent when the type object has no registry key (Create Mechanical
      // Extruder) and for recipe-event fallbacks;
      // "null" from exports before 2026-10-27T20:30Z.
      const type = _recipe_type && _recipe_type !== 'null' ? _recipe_type : undefined
      if (!type) missingType.set(json.type, (missingType.get(json.type) ?? 0) + 1)
      const a = adapt(json.type, own)
      recipes.push({
        id,
        type: type ?? json.type,
        serializer: json.type,
        inputs: a.inputs,
        outputs: a.outputs,
        ...(a.time !== undefined ? { time: a.time } : {}),
        adapter: a.adapter,
        extras: a.extras,
        inScope: false,
      })
    }
  }
  if (missingType.size > 8) warn(`${[...missingType.values()].reduce((a, b) => a + b)} recipes have no _recipe_type (an export older than the exporter): grouped by serializer instead. /reload in game, then rebuild.`)
  else if (missingType.size) console.log(`grouped by serializer (recipe type has no registry key): ${[...missingType].map(([s, n]) => `${s} ${n}`).join(', ')}`)
  recipes.sort((a, b) => a.id.localeCompare(b.id))

  const items = new Set((readJson(path.join(DUMPS, 'item.json')) as string[]).map((i) => `item:${i}`))
  const fluids = new Set((readJson(path.join(DUMPS, 'fluid.json')) as string[]).map((f) => `fluid:${f}`))
  applyScope(recipes, scope, new Set([...items, ...fluids]))

  // Recipe types with counts.
  const types = new Map<string, RecipeTypeInfo>()
  for (const r of recipes) {
    let t = types.get(r.type)
    if (!t) types.set(r.type, (t = { id: r.type, mod: ns(r.type), count: 0, inScope: 0, serializers: [], adapters: {} }))
    t.count++
    if (r.inScope) t.inScope++
    if (!t.serializers.includes(r.serializer)) t.serializers.push(r.serializer)
    t.adapters[r.adapter] = (t.adapters[r.adapter] ?? 0) + 1
  }

  // Names, tags and icons for everything the recipes mention.
  const lang = loadLang(mods)
  const tagMembers = loadTags()
  const iconFiles = fs.existsSync(ICONS) ? new Set(fs.readdirSync(ICONS)) : (warn(`no icons at ${ICONS}`), new Set<string>())
  const names: Record<string, string> = {}
  const tags: Record<string, string[]> = {}
  const icons: Record<string, string> = {}
  const nameFor = (kind: string, id: string): string | undefined => {
    const [n, p] = [ns(id), id.slice(id.indexOf(':') + 1).replaceAll('/', '.')]
    const keys =
      kind === 'item' ? [`item.${n}.${p}`, `block.${n}.${p}`]
      : kind === 'fluid' ? [`fluid_type.${n}.${p}`, `fluid.${n}.${p}`, `block.${n}.${p}`]
      : [`tag.${kind === 'tag' ? 'item' : kind.replace('_tag', '')}.${n}.${p}`]
    for (const k of keys) if (lang.has(k)) return lang.get(k)
  }
  const visit = (kind: string, id: string) => {
    const key = `${kind}:${id}`
    if (key in names || key in tags) return
    const name = nameFor(kind, id)
    if (name) names[key] = name
    if (kind.endsWith('tag')) {
      const members = tagMembers.get(key)
      if (members) {
        tags[key] = members
        for (const m of members) visit(kind === 'fluid_tag' ? 'fluid' : 'item', m)
      }
    } else {
      const file = iconFor(kind, id)
      if (file) icons[key] = file
    }
  }
  const textures = textureIcons(KUBEJS_ASSETS, VANILLA_JAR, warn)
  const iconFor = (kind: string, id: string): string | undefined => {
    const base = `${ns(id)}__${id.slice(id.indexOf(':') + 1).replaceAll('/', '__')}.png`
    const file = kind === 'fluid' ? `fluid__${base}` : base
    if (iconFiles.has(file)) return file
    if (kind === 'item') return textures.iconFor(id)
  }
  for (const r of recipes) for (const s of [...r.inputs, ...r.outputs]) for (const a of s.alts) visit(a.kind, a.id)

  // The biomes tab: names and icons for its materials, drops and vein outputs too.
  const biomes = buildBiomes(EXPORT, raw, lang, warn)
  for (const b of biomes.biomes) for (const m of b.materials) for (const block of m.blocks) visit('item', block)
  for (const mob of Object.values(biomes.mobs)) for (const d of mob.drops) visit(d.kind, d.id)
  for (const v of biomes.veins) for (const o of [...v.outputs, ...(v.icon ? [{ kind: 'item', id: v.icon }] : [])]) visit(o.kind, o.id)

  // The mob catalogue (B-042): its own file, loaded by the Mobs tab only.
  const jarsByNs = new Map<string, MobJar>()
  for (const m of mods.values()) if (m.enabled && m.file) jarsByNs.set(m.id, { name: m.name, file: path.join(GAME, 'mods', m.file), enabled: m.enabled })
  const mobs = buildMobs({
    exportDir: EXPORT,
    biomes,
    lang,
    jarsByNs,
    allJars: [...new Set([...jarsByNs.values()].map((j) => j.file))],
    kubejsAssets: KUBEJS_ASSETS,
    vanillaJar: VANILLA_JAR,
    warn,
  })
  for (const d of mobs.dropRefs) visit(d.kind, d.id)

  const ix = buildRecipeIndex(recipes, tags)

  // Mods: content or functional by whether the item or block dumps have IDs
  // in their namespace (decision 0010, "Mods"), and each namespace's entries
  // for the mods tab's grid.
  const concepts = loadConcepts()
  const variants = new Set(scope.mods.variants)
  const entries = new Map<string, ModEntry[]>()
  const blockOnly = (readJson(path.join(DUMPS, 'block.json')) as string[]).filter((b) => !items.has(`item:${b}`))
  for (const [kind, ids] of [['item', [...items].map((k) => k.slice('item:'.length))], ['block', blockOnly]] as const) {
    for (const id of ids) {
      const key = `${kind}:${id}`
      const name = nameFor('item', id)
      const icon = iconFor('item', id)
      const inScope = [...recipesContaining(ix, key).keys()].some((r) => r.inScope)
      const list = entries.get(ns(id)) ?? (entries.set(ns(id), []), entries.get(ns(id))!)
      list.push({ kind, id, ...(name ? { name } : {}), ...(icon ? { icon } : {}), ...(inScope ? { inScope } : {}) })
    }
  }
  for (const n of entries.keys())
    if (!mods.has(n)) {
      if (!PSEUDO_MODS[n]) warn(`namespace ${n} has items or blocks but no mod in modlist.csv`)
      mods.set(n, { id: n, name: PSEUDO_MODS[n] ?? n, version: '', enabled: true, file: '', ids: [n] })
    }
  const modsOut: Record<string, ModInfo> = {}
  const modCounts = new Map<string, [number, number]>()
  for (const [id, m] of mods) {
    const own = entries.get(id) ?? []
    const inScope = own.filter((e) => e.inScope).length
    const concept = concepts.get(id) ?? m.ids.map((i) => concepts.get(i)).find(Boolean)
    if (own.length) modCounts.set(id, [own.length, inScope])
    modsOut[id] = {
      id,
      name: m.name,
      version: m.version,
      enabled: m.enabled,
      ids: m.ids,
      kind: variants.has(id) ? 'variants' : own.length ? 'content' : 'functional',
      items: own.filter((e) => e.kind === 'item').length,
      blocks: own.filter((e) => e.kind === 'block').length,
      inScope,
      ...(concept ? { concept } : {}),
    }
  }
  for (const list of entries.values()) list.sort((a, b) => (a.name ?? a.id).localeCompare(b.name ?? b.id))

  // The cross-link index every right-click menu reads.
  const links = buildLinks({ recipes, tags, ix, modCounts, biomes, biomeIx: buildBiomeIndex(biomes) })

  const counts = {
    recipes: recipes.length,
    inScope: recipes.filter((r) => r.inScope).length,
    types: types.size,
    generic: recipes.filter((r) => r.adapter === 'generic').length,
    names: Object.keys(names).length,
    tags: Object.keys(tags).length,
    icons: Object.keys(icons).length,
    langEntries: lang.size,
    linkedKeys: Object.keys(links).length,
    contentMods: Object.values(modsOut).filter((m) => m.kind === 'content' && m.ids[0] === m.id).length,
    modConcepts: Object.values(modsOut).filter((m) => m.concept && m.ids[0] === m.id).length,
    biomes: biomes.biomes.length,
    biomesGenerated: biomes.biomes.filter((b) => b.dims.length).length,
    mobs: Object.keys(biomes.mobs).length,
    veins: biomes.veins.length,
  }
  const out: DataFiles = {
    meta: {
      exportedAt: exportMeta.exported_at,
      builtAt: new Date().toISOString(),
      counts,
      scope: { roots: scope.roots, alwaysNamespaces: scope.alwaysNamespaces, excludedNamespaces: scope.exclude.namespaces, excludedTypes: scope.exclude.types, variantMods: scope.mods.variants },
      warnings,
    },
    recipes,
    types: [...types.values()].sort((a, b) => a.id.localeCompare(b.id)),
    mods: modsOut,
    names,
    tags,
    icons,
    links,
    biomes,
  }

  // Validate everything before writing anything, so a bad build leaves the last good data.
  for (const [name, schema] of Object.entries(DATA_FILES)) {
    const result = schema.safeParse(out[name as keyof DataFiles])
    if (!result.success) throw new Error(`${name}.json fails its schema:\n${z.prettifyError(result.error)}`)
  }
  for (const [n, list] of entries) {
    const result = ModEntriesFile.safeParse(list)
    if (!result.success) throw new Error(`mods/${n}.json fails its schema:\n${z.prettifyError(result.error)}`)
  }
  fs.mkdirSync(path.join(OUT, 'raw'), { recursive: true })
  fs.mkdirSync(path.join(OUT, 'mods'), { recursive: true })
  for (const [name, data] of Object.entries(out)) fs.writeFileSync(path.join(OUT, name + '.json'), JSON.stringify(data))
  for (const [n, list] of entries) fs.writeFileSync(path.join(OUT, 'mods', n + '.json'), JSON.stringify(list))
  // The raw files show recipes as the game encodes them, so the exporter's
  // own _recipe_type is left out. They are copied as read, not validated.
  for (const [namespace, file] of Object.entries(raw)) {
    const own = Object.fromEntries(Object.entries(file).map(([id, { _recipe_type, ...json }]) => [id, json]))
    fs.writeFileSync(path.join(OUT, 'raw', namespace + '.json'), JSON.stringify(own))
  }
  const textureCount = textures.write(OUT)
  const mobFiles = mobs.write(OUT)
  // The professions design (B-040): its own file, also built alone by build-professions.ts.
  // Its warnings stay in that file (the tab shows them), not in meta.json's.
  // A half-written design file must not fail the pack's build: warn and keep the last professions.json.
  let professions: ReturnType<typeof buildProfessions> | undefined
  try {
    professions = buildProfessions(professionsDir(REPO), REPO, names)
    fs.writeFileSync(path.join(OUT, 'professions.json'), JSON.stringify(professions.file))
  } catch (e) {
    console.warn(`warning: professions.json not rebuilt (run npm run data:professions for the details): ${e instanceof Error ? e.message.split('\n')[0] : String(e)}`)
  }

  console.log(`Built ${OUT} in ${Date.now() - started} ms from the export of ${exportMeta.exported_at}`)
  console.log(Object.entries(counts).map(([k, v]) => `  ${k}: ${v}`).join('\n'))
  console.log(`  textures (icon fallback): ${textureCount}`)
  console.log(`  mob catalogue: ${mobs.file.mobs.length} mobs, ${mobs.file.mobs.filter((m) => m.model.kind !== 'none').length} with models, ${mobFiles} files${mobs.file.dumpedAt ? ` (dump of ${mobs.file.dumpedAt})` : ' (no dump yet)'}`)
  if (professions)
    console.log(`  professions: ${professions.file.chains.length} chains, ${professions.warnings.length} warning(s)${professions.file.missing.length ? `, ${professions.file.missing.length} file(s) missing` : ''}`)
  if (warnings.length) console.log(`${warnings.length} warning(s), listed in meta.json`)
}

main()
