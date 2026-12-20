// The icon fallback (B-021): for an item Icon Exporter has no icon for, the
// flat texture layers its KubeJS assets name, copied to public/data/textures/.
// The app stacks the layers (src/components/slot.tsx), so an ore drawn as a
// vanilla base plus the pack's overlay shows as one. Covers namespaces with
// KubeJS assets (the pack's own content); textures under `minecraft:` come
// from the vanilla client jar. Icon Exporter's icons, once re-run, win.
import fs from 'node:fs'
import path from 'node:path'
import { unzipSync } from 'fflate'

const readJson = (file: string): Record<string, unknown> | undefined => {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8')) as Record<string, unknown>
  } catch {
    return undefined
  }
}

/** `faetouched:block/tin_ore_overlay` -> [`faetouched`, `block/tin_ore_overlay`] */
function splitRef(ref: string): [string, string] {
  const i = ref.indexOf(':')
  return i < 0 ? ['minecraft', ref] : [ref.slice(0, i), ref.slice(i + 1)]
}

/**
 * A model's texture layers, bottom first: each element's first face texture
 * (`#base`, then `#overlay`), or, without elements, `layer0`.. or the first of
 * `all`, `side`, `top`, `particle`. `#name` references are followed.
 */
function modelLayers(model: Record<string, unknown>): string[] {
  const textures = (model.textures ?? {}) as Record<string, string>
  const resolve = (ref: string | undefined): string | undefined => {
    for (let r = ref, n = 0; r && n < 8; n++) {
      if (!r.startsWith('#')) return r
      r = textures[r.slice(1)]
    }
  }
  const elements = (model.elements ?? []) as { faces?: Record<string, { texture?: string }> }[]
  const fromElements = elements.map((e) => resolve(Object.values(e.faces ?? {})[0]?.texture)).filter((t): t is string => !!t)
  if (fromElements.length) return [...new Set(fromElements)]
  const layers = Object.keys(textures)
    .filter((k) => /^layer\d+$/.test(k))
    .sort((a, b) => Number(a.slice(5)) - Number(b.slice(5)))
    .map((k) => textures[k])
  if (layers.length) return layers
  const one = resolve(textures.all ?? textures.side ?? textures.top ?? textures.particle)
  return one ? [one] : []
}

export interface TextureIcons {
  /** The icon for an item without an exported one: layers as `textures/<ns>/<path>.png`, joined by `+`. */
  iconFor(id: string): string | undefined
  /** Writes the textures used, under `<out>/textures/`; call once the data has validated. */
  write(out: string): number
}

export function textureIcons(kubejsAssets: string, vanillaJar: string, warn: (m: string) => void): TextureIcons {
  /** Texture file contents by `<ns>/<path>`, for the ones used. */
  const used = new Map<string, Uint8Array>()
  let vanilla: Record<string, Uint8Array> | undefined
  const vanillaTexture = (p: string): Uint8Array | undefined => {
    if (!vanilla) {
      try {
        vanilla = fs.existsSync(vanillaJar) ? unzipSync(fs.readFileSync(vanillaJar), { filter: (f) => /^assets\/minecraft\/textures\/(block|item)\//.test(f.name) }) : {}
      } catch (e) {
        warn(`icon fallback: could not read the vanilla jar: ${(e as Error).message}`)
        vanilla = {}
      }
    }
    return vanilla[`assets/minecraft/textures/${p}.png`]
  }

  /** A texture reference to its file under textures/, if it can be found. */
  const texture = (ref: string): string | undefined => {
    const [n, p] = splitRef(ref)
    const key = `${n}/${p}`
    if (!used.has(key)) {
      const file = path.join(kubejsAssets, n, 'textures', p + '.png')
      const data = fs.existsSync(file) ? fs.readFileSync(file) : n === 'minecraft' ? vanillaTexture(p) : undefined
      if (!data) return
      used.set(key, data)
    }
    return `textures/${key}.png`
  }

  const iconFor = (id: string): string | undefined => {
    const [n, p] = splitRef(id)
    const assets = path.join(kubejsAssets, n)
    if (!fs.existsSync(assets)) return
    const candidates: (() => string[])[] = [
      () => modelLayers(readJson(path.join(assets, 'models', 'item', p + '.json')) ?? {}),
      () => [`${n}:item/${p}`],
      () => [`${n}:block/${p}`],
      () => modelLayers(readJson(path.join(assets, 'models', 'block', p + '.json')) ?? {}),
    ]
    for (const layers of candidates) {
      const files = layers().map(texture)
      if (files.length && files.every(Boolean)) return files.join('+')
    }
  }

  return {
    iconFor,
    write(out) {
      for (const [key, data] of used) {
        const file = path.join(out, 'textures', key + '.png')
        fs.mkdirSync(path.dirname(file), { recursive: true })
        fs.writeFileSync(file, data)
      }
      return used.size
    },
  }
}
