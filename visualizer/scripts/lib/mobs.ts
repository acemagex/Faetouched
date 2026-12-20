// The mob catalogue (B-042): public/data/mobs.json and public/data/mobs/.
//
// Reads:  minecraft/local/visualizer/mobs/index.json and its .bin files (the dump
//         mod, tools/mob-dump/: names, stats, renderer, GeckoLib resources, captured
//         meshes with idle and walk frames), entities.json and loot/ (the export),
//         the biomes already built (spawns), and the jars (textures, GeckoLib files).
// Writes: public/data/mobs.json (src/shared/mobs.ts), public/data/mobs/bin/,
//         public/data/mobs/textures/<ns>/<path>, public/data/mobs/geo/<ns>/<path>.
// Without a dump the catalogue still builds from entities.json (non-misc
// types), with no models, stats or sizes.
import fs from 'node:fs'
import path from 'node:path'
import { unzipSync } from 'fflate'
import { z } from 'zod'
import type { BiomesFile, Drop } from '../../src/shared/data.ts'
import { MobsFile, type MobEntry, type MobMesh, type MobModel, type MobSpawn } from '../../src/shared/mobs.ts'
import { drops, readDir } from './biomes.ts'

/** The dump's index.json, as tools/mob-dump writes it. Loose: unknown keys pass. */
const DumpGroup = z.object({ texture: z.string().nullable().optional(), renderType: z.string(), mode: z.string().optional(), start: z.number().int(), count: z.number().int() })
const DumpMesh = z.object({
  file: z.string(),
  vertexCount: z.number().int(),
  groups: z.array(DumpGroup),
  clips: z.array(z.object({ name: z.string(), frames: z.number().int() })),
})
const DumpEntity = z.looseObject({
  living: z.boolean().optional(),
  mob: z.boolean().optional(),
  name: z.string().optional(),
  category: z.string().optional(),
  width: z.number().optional(),
  height: z.number().optional(),
  stats: z.record(z.string(), z.number()).optional(),
  flags: z.array(z.string()).optional(),
  renderer: z.string().optional(),
  texture: z.string().nullable().optional(),
  geckolib: z.object({ model: z.string().nullable().optional(), texture: z.string().nullable().optional(), animation: z.string().nullable().optional() }).optional(),
  mesh: DumpMesh.optional(),
  meshError: z.string().optional(),
  error: z.string().optional(),
})
const DumpIndex = z.object({ dumpedAt: z.string().optional(), complete: z.boolean().optional(), entities: z.record(z.string(), DumpEntity) })

export interface MobJar {
  name: string
  file: string
  enabled: boolean
}

/** `ns:textures/entity/pig.png` -> `assets/ns/textures/entity/pig.png`. */
const assetPath = (rl: string) => {
  const i = rl.indexOf(':')
  return i < 0 ? `assets/minecraft/${rl}` : `assets/${rl.slice(0, i)}/${rl.slice(i + 1)}`
}
/** The served path under /data/mobs/<kind>/: `ns/path`. */
const servedPath = (rl: string) => {
  const i = rl.indexOf(':')
  return i < 0 ? `minecraft/${rl}` : `${rl.slice(0, i)}/${rl.slice(i + 1)}`
}

/**
 * Finds asset files (textures, geo and animation JSON) by resource location:
 * first minecraft/kubejs/assets/, then the namespace's own jar, then every other
 * enabled jar in one pass, then the vanilla client jar.
 */
function findAssets(
  wanted: Set<string>,
  kubejsAssets: string,
  jarsByNs: Map<string, MobJar>,
  allJars: string[],
  vanillaJar: string,
): { found: Map<string, Uint8Array>; metas: Map<string, Uint8Array> } {
  const found = new Map<string, Uint8Array>()
  // A texture's `.mcmeta` (animated textures) is taken from wherever the texture itself is found, never searched for.
  const metas = new Map<string, Uint8Array>()
  for (const rl of wanted) {
    const f = path.join(kubejsAssets, assetPath(rl).slice('assets/'.length))
    if (fs.existsSync(f)) found.set(rl, fs.readFileSync(f))
    if (fs.existsSync(f + '.mcmeta')) metas.set(rl, fs.readFileSync(f + '.mcmeta'))
  }
  const fromJar = (jar: string, rls: string[]) => {
    if (!rls.length || !fs.existsSync(jar)) return
    const byPath = new Map(rls.map((r) => [assetPath(r), r]))
    const files = unzipSync(fs.readFileSync(jar), { filter: (e) => byPath.has(e.name) || (e.name.endsWith('.png.mcmeta') && byPath.has(e.name.slice(0, -'.mcmeta'.length))) })
    for (const [name, data] of Object.entries(files)) {
      if (name.endsWith('.mcmeta')) metas.set(byPath.get(name.slice(0, -'.mcmeta'.length))!, data)
      else found.set(byPath.get(name)!, data)
    }
  }
  const missing = () => [...wanted].filter((r) => !found.has(r))
  // Own jars first.
  const byNs = new Map<string, string[]>()
  for (const rl of missing()) {
    const n = rl.includes(':') ? rl.slice(0, rl.indexOf(':')) : 'minecraft'
    byNs.set(n, [...(byNs.get(n) ?? []), rl])
  }
  for (const [n, rls] of byNs) {
    const jar = jarsByNs.get(n)
    if (jar?.file) fromJar(jar.file, rls)
  }
  fromJar(vanillaJar, missing().filter((r) => !r.includes(':') || r.startsWith('minecraft:')))
  // Anything left may live in another mod's jar (addons, shared libraries).
  for (const jar of allJars) {
    const left = missing()
    if (!left.length) break
    fromJar(jar, left)
  }
  return { found, metas }
}

/**
 * An animated texture stacks its frames top to bottom; the game shows one frame at a time, so a model's UVs
 * cover one frame, not the whole image. Returns the frame size the `.mcmeta` gives (absent: the viewer takes
 * a square of the image's smaller side, the game's default), or undefined for a still texture.
 */
function animationFrame(meta: Uint8Array | undefined): { width?: number; height?: number } | undefined {
  if (!meta) return undefined
  try {
    const anim = JSON.parse(new TextDecoder().decode(meta)).animation
    if (!anim || typeof anim !== 'object') return undefined
    return { ...(typeof anim.width === 'number' ? { width: anim.width } : {}), ...(typeof anim.height === 'number' ? { height: anim.height } : {}) }
  } catch {
    return undefined
  }
}

export interface BuiltMobs {
  file: z.infer<typeof MobsFile>
  /** Drop refs, so the build can add their names and icons. */
  dropRefs: Drop[]
  /** Writes the served files; returns how many. */
  write(out: string): number
}

export function buildMobs(opts: {
  exportDir: string
  biomes: BiomesFile
  lang: ReadonlyMap<string, string>
  /** Jar and mod name per namespace. */
  jarsByNs: Map<string, MobJar>
  allJars: string[]
  kubejsAssets: string
  vanillaJar: string
  warn: (m: string) => void
}): BuiltMobs {
  const { exportDir, biomes, lang, jarsByNs, warn } = opts
  const warnings: string[] = []
  const note = (m: string) => {
    warnings.push(m)
  }
  const dumpDir = path.join(exportDir, 'mobs')
  const indexFile = path.join(dumpDir, 'index.json')
  let dump: z.infer<typeof DumpIndex> | undefined
  if (fs.existsSync(indexFile)) {
    const parsed = DumpIndex.safeParse(JSON.parse(fs.readFileSync(indexFile, 'utf8')))
    if (parsed.success) {
      dump = parsed.data
      if (dump.complete === false) note('The mob dump stopped part-way (index.json says not complete): run /mobdump again.')
    }
    else warn(`mobs/index.json is malformed, building the catalogue without it: ${z.prettifyError(parsed.error).split('\n')[0]}`)
  } else note('No mob dump yet (run /mobdump in game, tools/mob-dump/README.md): no models, stats or sizes.')

  const entitiesFile = path.join(exportDir, 'entities.json')
  const entities: Record<string, { category: string; loot_table: string }> = fs.existsSync(entitiesFile) ? JSON.parse(fs.readFileSync(entitiesFile, 'utf8')) : {}
  const loot = readDir(path.join(exportDir, 'loot'))

  // Spawns by mob, from the biomes already built.
  const spawns = new Map<string, MobSpawn[]>()
  for (const b of biomes.biomes)
    for (const [group, list] of Object.entries(b.spawns))
      for (const s of list) {
        const arr = spawns.get(s.mob) ?? []
        arr.push({ biome: b.id, dims: b.dims, group, weight: s.weight, min: s.min, max: s.max, ...(b.disabled ? { disabled: true } : {}) })
        spawns.set(s.mob, arr)
      }

  // Which entity types are mobs: the dump's Mob flag, or without a dump a non-misc category.
  // A dump that stopped part-way keeps the types it didn't reach (non-misc ones, without models), so none vanish from the tab.
  const nonMisc = Object.keys(entities).filter((id) => entities[id].category !== 'misc')
  const ids = dump
    ? [...Object.keys(dump.entities).filter((id) => dump!.entities[id].mob), ...(dump.complete === false ? nonMisc.filter((id) => !(id in dump!.entities)) : [])]
    : nonMisc
  const langName = (id: string) => lang.get(`entity.${id.replace(':', '.').replaceAll('/', '.')}`)
  const ns = (id: string) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')

  // Collect the assets to find.
  const wantTex = new Set<string>()
  const wantGeo = new Set<string>()
  for (const id of ids) {
    const d = dump?.entities[id]
    for (const g of d?.mesh?.groups ?? []) if (g.texture) wantTex.add(g.texture)
    if (d?.geckolib?.model) wantGeo.add(d.geckolib.model)
    if (d?.geckolib?.animation) wantGeo.add(d.geckolib.animation)
    if (d?.geckolib?.texture) wantTex.add(d.geckolib.texture)
  }
  const { found: assets, metas } = findAssets(new Set([...wantTex, ...wantGeo]), opts.kubejsAssets, jarsByNs, opts.allJars, opts.vanillaJar)
  const frameOf = (rl: string) => {
    const f = animationFrame(metas.get(rl))
    return f ? { textureFrame: f } : {}
  }
  const missingTex = [...wantTex].filter((t) => !assets.has(t))
  const missingGeo = [...wantGeo].filter((t) => !assets.has(t))
  if (missingTex.length) note(`${missingTex.length} mob textures not found (dynamic or generated?), e.g. ${missingTex.slice(0, 3).join(', ')}`)
  if (missingGeo.length) note(`${missingGeo.length} GeckoLib files not found, e.g. ${missingGeo.slice(0, 3).join(', ')}`)

  const bins = new Set<string>()
  const meshOf = (m: z.infer<typeof DumpMesh>): MobMesh => {
    bins.add(m.file)
    return {
      kind: 'mesh',
      file: m.file,
      vertexCount: m.vertexCount,
      groups: m.groups.map((g) => ({
        ...(g.texture && assets.has(g.texture) ? { texture: servedPath(g.texture) } : {}),
        ...(g.texture ? { textureId: g.texture, ...frameOf(g.texture) } : {}),
        renderType: g.renderType,
        ...(g.mode ? { mode: g.mode } : {}),
        start: g.start,
        count: g.count,
      })),
      clips: m.clips,
    }
  }

  const mobs: MobEntry[] = []
  const dropRefs: Drop[] = []
  let failed = 0
  for (const id of ids) {
    const d = dump?.entities[id]
    const ent = entities[id]
    const mobDrops = drops(ent && loot[ent.loot_table], loot)
    dropRefs.push(...mobDrops)
    let model: MobModel
    const geo = d?.geckolib
    const mesh = d?.mesh && fs.existsSync(path.join(dumpDir, d.mesh.file)) ? meshOf(d.mesh) : undefined
    if (geo?.model && assets.has(geo.model)) {
      model = {
        kind: 'geckolib',
        geo: servedPath(geo.model),
        ...(geo.animation && assets.has(geo.animation) ? { animation: servedPath(geo.animation) } : {}),
        ...(geo.texture && assets.has(geo.texture) ? { texture: servedPath(geo.texture) } : {}),
        ...(geo.texture ? { textureId: geo.texture, ...frameOf(geo.texture) } : {}),
        ...(mesh ? { fallback: mesh } : {}),
      }
    } else if (mesh) model = mesh
    else {
      const reason = !dump ? 'no dump yet' : (d?.meshError ?? d?.error ?? 'the renderer drew nothing')
      model = { kind: 'none', reason }
      if (dump) failed++
    }
    const modJar = jarsByNs.get(ns(id))
    mobs.push({
      id,
      name: d?.name ?? langName(id) ?? id,
      mod: ns(id) === 'minecraft' ? 'Minecraft' : (modJar?.name ?? ns(id)),
      category: d?.category ?? ent?.category ?? 'unknown',
      flags: (d?.flags ?? []).filter((f) => f !== 'Mob'),
      stats: d?.stats ?? {},
      size: { width: d?.width ?? 0, height: d?.height ?? 0 },
      spawns: spawns.get(id) ?? [],
      drops: mobDrops,
      ...(d?.renderer ? { renderer: d.renderer } : {}),
      model,
    })
  }
  if (failed) note(`${failed} mobs have no model (errors in the dump: see each mob's "No model" reason)`)
  for (const s of spawns.keys()) if (!ids.includes(s)) note(`${s} spawns in biomes but is not in the catalogue`)
  mobs.sort((a, b) => (a.mod === b.mod ? a.name.localeCompare(b.name) : a.mod === 'Minecraft' ? -1 : b.mod === 'Minecraft' ? 1 : a.mod.localeCompare(b.mod)))

  const file = { builtAt: new Date().toISOString(), ...(dump?.dumpedAt ? { dumpedAt: dump.dumpedAt } : {}), mobs, warnings }
  const check = MobsFile.safeParse(file)
  if (!check.success) throw new Error(`mobs.json fails its schema:\n${z.prettifyError(check.error)}`)
  for (const w of warnings) warn(`mobs: ${w}`)

  return {
    file: check.data,
    dropRefs,
    write(out: string) {
      const root = path.join(out, 'mobs')
      // Files are overwritten, never deleted (the project deletes only through
      // tools/recycle.ps1); a removed mob's files stay unused until the folder is cleared.
      let n = 0
      for (const [rl, data] of assets) {
        const kind = wantGeo.has(rl) ? 'geo' : 'textures'
        const dest = path.join(root, kind, servedPath(rl))
        fs.mkdirSync(path.dirname(dest), { recursive: true })
        fs.writeFileSync(dest, data)
        n++
      }
      for (const b of bins) {
        const dest = path.join(root, 'bin', b)
        fs.mkdirSync(path.dirname(dest), { recursive: true })
        fs.copyFileSync(path.join(dumpDir, b), dest)
        n++
      }
      fs.writeFileSync(path.join(out, 'mobs.json'), JSON.stringify(check.data))
      return n
    },
  }
}
