// Captured mob meshes (B-042): reads the dump mod's MOB1 files into three.js.
// Layout, little-endian: "MOB1", u32 vertexCount, u32 frameCount, then UV0
// (2 x f32 per vertex), colour (u32 ARGB per vertex), then per frame the
// positions (3 x f32 per vertex). Vertices come in quads (4 per face), in the
// order the renderer drew them; positions are in blocks, feet at y = 0, the mob
// facing +z (south), as the game's renderer leaves them.
import * as THREE from 'three'
import type { MobMesh } from '@/shared/mobs'

export interface MeshFrames {
  vertexCount: number
  frames: Float32Array[]
  uv: Float32Array
  /** RGBA, 0..1. */
  color: Float32Array
}

export async function loadMeshFrames(url: string): Promise<MeshFrames> {
  const res = await fetch(url)
  if (!res.ok) throw new Error(`${url}: HTTP ${res.status}`)
  const buf = await res.arrayBuffer()
  const dv = new DataView(buf)
  const magic = String.fromCharCode(dv.getUint8(0), dv.getUint8(1), dv.getUint8(2), dv.getUint8(3))
  if (magic !== 'MOB1') throw new Error(`${url}: not a MOB1 file`)
  const n = dv.getUint32(4, true)
  const frameCount = dv.getUint32(8, true)
  let off = 12
  const uv = new Float32Array(buf.slice(off, off + n * 8))
  off += n * 8
  const color = new Float32Array(n * 4)
  for (let i = 0; i < n; i++) {
    const argb = dv.getUint32(off + i * 4, true)
    color[i * 4] = ((argb >>> 16) & 255) / 255
    color[i * 4 + 1] = ((argb >>> 8) & 255) / 255
    color[i * 4 + 2] = (argb & 255) / 255
    color[i * 4 + 3] = ((argb >>> 24) & 255) / 255
  }
  off += n * 4
  const frames: Float32Array[] = []
  for (let f = 0; f < frameCount; f++) {
    frames.push(new Float32Array(buf.slice(off, off + n * 12)))
    off += n * 12
  }
  if (off > buf.byteLength) throw new Error(`${url}: file shorter than its header says`)
  return { vertexCount: n, frames, uv, color }
}

/** Translucent and emissive render types: drawn blended, after the rest. */
const isTranslucent = (rt: string) => /translucent|eyes|energy|glint|beacon|lightning|breeze_wind/i.test(rt)
const isEmissive = (rt: string) => /eyes|energy|emissive|beacon|lightning/i.test(rt)

/** 0.02 of a model pixel, the same cut as GeckoLib models get. */
const SLIVER_BLOCKS = 0.02 / 16

export interface BuiltMesh {
  object: THREE.Mesh
  /** Copies frame `i` of the whole file into the geometry. */
  setFrame(i: number): void
  dispose(): void
}

/** One geometry for the whole mob, with a material per group; quads split into triangles. */
export function buildMesh(meta: MobMesh, data: MeshFrames, textures: (THREE.Texture | null)[]): BuiltMesh {
  const n = data.vertexCount
  const g = new THREE.BufferGeometry()
  const pos = new THREE.BufferAttribute(new Float32Array(data.frames[0] ?? new Float32Array(n * 3)), 3)
  pos.setUsage(THREE.DynamicDrawUsage)
  g.setAttribute('position', pos)
  // The game's UVs run top-down; the viewer loads these textures with flipY off, so they are used as they are.
  g.setAttribute('uv', new THREE.BufferAttribute(data.uv, 2))
  g.setAttribute('color', new THREE.BufferAttribute(data.color, 4))
  const idx: number[] = []
  const materials: THREE.Material[] = []
  // Flat parts (the hoglin's mane, zero-width planes) keep edge faces with almost no width; drawn, they showed
  // as stray hairlines. A quad narrower than this (area / longest side, in blocks, first frame) is left out.
  const f0 = data.frames[0]
  const sliver = (q: number) => {
    if (!f0) return false
    const P = (i: number) => new THREE.Vector3(f0[(q + i) * 3], f0[(q + i) * 3 + 1], f0[(q + i) * 3 + 2])
    const [a, b, c, d] = [P(0), P(1), P(2), P(3)]
    const area = new THREE.Vector3().crossVectors(c.clone().sub(a), d.clone().sub(b)).length() / 2
    const longest = Math.max(a.distanceTo(b), b.distanceTo(c), c.distanceTo(d), d.distanceTo(a))
    return longest > 0 && area / longest < SLIVER_BLOCKS
  }
  meta.groups.forEach((grp, gi) => {
    const first = idx.length
    const mode = grp.mode ?? 'QUADS'
    if (mode === 'QUADS') {
      for (let q = grp.start; q + 3 < grp.start + grp.count; q += 4) if (!sliver(q)) idx.push(q, q + 1, q + 2, q, q + 2, q + 3)
    } else if (mode === 'TRIANGLES') for (let i = grp.start; i < grp.start + grp.count; i++) idx.push(i)
    // Lines, strips and fans (leashes, debug shapes) are left out.
    g.addGroup(first, idx.length - first, gi)
    const tex = textures[gi] ?? null
    const translucent = isTranslucent(grp.renderType)
    const emissive = isEmissive(grp.renderType)
    // Like the game: entity_translucent blends but still writes depth and drops alpha under 0.1 (piglins and the
    // allay use it for a mostly opaque skin; without depth, arms and ears drawn later showed through the body).
    // Only glowing layers (eyes, energy) leave depth alone.
    const mat = new THREE.MeshBasicMaterial({
      map: tex,
      vertexColors: true,
      side: THREE.DoubleSide,
      transparent: translucent,
      alphaTest: emissive ? 0 : 0.1,
      depthWrite: !emissive,
      ...(emissive ? { blending: THREE.AdditiveBlending } : {}),
    })
    if (!tex) mat.color.set(0xb0b0b0)
    materials.push(mat)
  })
  g.setIndex(idx)
  g.computeBoundingBox()
  const mesh = new THREE.Mesh(g, materials)
  // Translucent groups after the cutout ones, like the game's batches.
  mesh.renderOrder = 0
  return {
    object: mesh,
    setFrame(i: number) {
      const f = data.frames[i]
      if (!f) return
      ;(pos.array as Float32Array).set(f)
      pos.needsUpdate = true
    },
    dispose() {
      g.dispose()
      for (const m of materials) m.dispose()
    },
  }
}
