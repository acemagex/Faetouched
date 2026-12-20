// GeckoLib models and animations in three.js (B-042).
// Reads Bedrock-format `.geo.json` (format 1.12+ `minecraft:geometry`, and the
// older 1.8 `geometry.<name>` keys) and `.animation.json` files as the mods ship
// them, the way Blockbench imports them: x is mirrored (pivots and cube origins
// negated on x, rotations negated on x and y), Euler order ZYX, units of 1/16 block.
import * as THREE from 'three'
import { compileMolang, type Molang, type MolangVars } from './molang'

type V3 = [number, number, number]
interface FaceUv {
  uv: [number, number]
  uv_size?: [number, number]
}
interface GeoCube {
  origin: V3
  size: V3
  uv?: [number, number] | Record<string, FaceUv>
  inflate?: number
  mirror?: boolean
  pivot?: V3
  rotation?: V3
}
interface GeoBone {
  name: string
  parent?: string
  pivot?: V3
  rotation?: V3
  mirror?: boolean
  inflate?: number
  cubes?: GeoCube[]
}
export interface GeoModel {
  texW: number
  texH: number
  bones: GeoBone[]
}

/** Pulls the first geometry out of a geo file, either format. */
export function readGeo(json: unknown): GeoModel {
  const j = json as Record<string, unknown>
  const list = j['minecraft:geometry'] as { description?: { texture_width?: number; texture_height?: number }; bones?: GeoBone[] }[] | undefined
  if (Array.isArray(list) && list[0]) {
    const g = list[0]
    return { texW: g.description?.texture_width ?? 64, texH: g.description?.texture_height ?? 64, bones: g.bones ?? [] }
  }
  for (const [k, v] of Object.entries(j)) {
    if (k.startsWith('geometry.') && v && typeof v === 'object') {
      const g = v as { texturewidth?: number; textureheight?: number; bones?: GeoBone[] }
      return { texW: g.texturewidth ?? 64, texH: g.textureheight ?? 64, bones: g.bones ?? [] }
    }
  }
  throw new Error('no geometry in the file')
}

const D = Math.PI / 180
const FACES = ['north', 'south', 'east', 'west', 'up', 'down'] as const
type FaceName = (typeof FACES)[number]

/** Box-UV rectangles [u, v, width, height] in texels, as Bedrock and Blockbench lay them out. */
function boxUv(u: number, v: number, s: V3, mirror: boolean): Record<FaceName, [number, number, number, number]> {
  // Box UV uses whole texels (Blockbench floors the size the same way).
  const [w, h, d] = s.map((x) => Math.floor(x + 1e-6)) as V3
  const r: Record<FaceName, [number, number, number, number]> = {
    east: [u, v + d, d, h],
    north: [u + d, v + d, w, h],
    west: [u + d + w, v + d, d, h],
    south: [u + d + w + d, v + d, w, h],
    up: [u + d, v, w, d],
    down: [u + d + w, v + d, w, -d],
  }
  if (mirror) {
    const e = r.east
    r.east = r.west
    r.west = e
    for (const f of FACES) {
      const q = r[f]
      r[f] = [q[0] + q[2], q[1], -q[2], q[3]]
    }
  }
  return r
}

/** A cube's corners per face, top-left, top-right, bottom-right, bottom-left as seen from outside. */
function faceCorners(f: FaceName, a: THREE.Vector3, b: THREE.Vector3): THREE.Vector3[] {
  const V = (x: number, y: number, z: number) => new THREE.Vector3(x, y, z)
  switch (f) {
    case 'north':
      return [V(b.x, b.y, a.z), V(a.x, b.y, a.z), V(a.x, a.y, a.z), V(b.x, a.y, a.z)]
    case 'south':
      return [V(a.x, b.y, b.z), V(b.x, b.y, b.z), V(b.x, a.y, b.z), V(a.x, a.y, b.z)]
    case 'east':
      return [V(b.x, b.y, b.z), V(b.x, b.y, a.z), V(b.x, a.y, a.z), V(b.x, a.y, b.z)]
    case 'west':
      return [V(a.x, b.y, a.z), V(a.x, b.y, b.z), V(a.x, a.y, b.z), V(a.x, a.y, a.z)]
    case 'up':
      return [V(a.x, b.y, a.z), V(b.x, b.y, a.z), V(b.x, b.y, b.z), V(a.x, b.y, b.z)]
    case 'down':
      return [V(a.x, a.y, b.z), V(b.x, a.y, b.z), V(b.x, a.y, a.z), V(a.x, a.y, a.z)]
  }
}

/** Faces thinner than this (in model pixels) are left out. */
const SLIVER_PX = 0.02

function cubeGeometry(c: GeoCube, boneMirror: boolean, boneInflate: number, texW: number, texH: number): THREE.BufferGeometry {
  const inflate = c.inflate ?? boneInflate
  const from = new THREE.Vector3(-(c.origin[0] + c.size[0]) - inflate, c.origin[1] - inflate, c.origin[2] - inflate)
  const to = new THREE.Vector3(-c.origin[0] + inflate, c.origin[1] + c.size[1] + inflate, c.origin[2] + c.size[2] + inflate)
  const mirror = c.mirror ?? boneMirror
  let rects: Partial<Record<FaceName, [number, number, number, number]>>
  if (Array.isArray(c.uv) || c.uv === undefined) {
    const [u, v] = (c.uv as [number, number] | undefined) ?? [0, 0]
    rects = boxUv(u, v, c.size, mirror)
  } else {
    rects = {}
    for (const f of FACES) {
      const fu = (c.uv as Record<string, FaceUv>)[f]
      if (fu?.uv) rects[f] = [fu.uv[0], fu.uv[1], fu.uv_size?.[0] ?? 0, fu.uv_size?.[1] ?? 0]
    }
  }
  const pos: number[] = []
  const uv: number[] = []
  const idx: number[] = []
  for (const f of FACES) {
    const r = rects[f]
    if (!r || (r[2] === 0 && r[3] === 0)) continue
    // A flat cube (one size 0) still has four edge faces with no width; drawn, they showed as stray hairlines.
    const ext = { x: Math.abs(to.x - from.x), y: Math.abs(to.y - from.y), z: Math.abs(to.z - from.z) }
    const spans = f === 'north' || f === 'south' ? [ext.x, ext.y] : f === 'east' || f === 'west' ? [ext.z, ext.y] : [ext.x, ext.z]
    if (Math.min(...spans) < SLIVER_PX) continue
    const corners = faceCorners(f, from, to)
    const tex: [number, number][] = [
      [r[0], r[1]],
      [r[0] + r[2], r[1]],
      [r[0] + r[2], r[1] + r[3]],
      [r[0], r[1] + r[3]],
    ]
    const base = pos.length / 3
    corners.forEach((p, i) => {
      pos.push(p.x, p.y, p.z)
      uv.push(tex[i][0] / texW, 1 - tex[i][1] / texH)
    })
    idx.push(base, base + 3, base + 2, base, base + 2, base + 1)
  }
  const g = new THREE.BufferGeometry()
  g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3))
  g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
  g.setIndex(idx)
  g.computeVertexNormals()
  return g
}

export interface GeoRig {
  root: THREE.Group
  bones: Map<string, { group: THREE.Group; restPos: THREE.Vector3; restRot: THREE.Euler }>
}

/** Builds the model as nested groups, one per bone, with its cubes as meshes. */
export function buildGeo(model: GeoModel, material: THREE.Material): GeoRig {
  const root = new THREE.Group()
  const bones: GeoRig['bones'] = new Map()
  const pivots = new Map<string, THREE.Vector3>()
  for (const b of model.bones) {
    const p = b.pivot ?? [0, 0, 0]
    pivots.set(b.name, new THREE.Vector3(-p[0], p[1], p[2]))
  }
  for (const b of model.bones) {
    const group = new THREE.Group()
    group.name = b.name
    const pivot = pivots.get(b.name)!
    const parentPivot = b.parent ? (pivots.get(b.parent) ?? new THREE.Vector3()) : new THREE.Vector3()
    group.position.copy(pivot).sub(parentPivot)
    const r = b.rotation ?? [0, 0, 0]
    group.rotation.set(-r[0] * D, -r[1] * D, r[2] * D, 'ZYX')
    for (const c of b.cubes ?? []) {
      const geo = cubeGeometry(c, b.mirror ?? false, b.inflate ?? 0, model.texW, model.texH)
      // Cube coordinates are model-space; shift them into the bone's frame.
      geo.translate(-pivot.x, -pivot.y, -pivot.z)
      const mesh = new THREE.Mesh(geo, material)
      if (c.rotation && (c.rotation[0] || c.rotation[1] || c.rotation[2])) {
        const cp = c.pivot ?? [0, 0, 0]
        const cpv = new THREE.Vector3(-cp[0], cp[1], cp[2]).sub(pivot)
        const holder = new THREE.Group()
        holder.position.copy(cpv)
        holder.rotation.set(-c.rotation[0] * D, -c.rotation[1] * D, c.rotation[2] * D, 'ZYX')
        geo.translate(-cpv.x, -cpv.y, -cpv.z)
        holder.add(mesh)
        group.add(holder)
      } else group.add(mesh)
    }
    bones.set(b.name, { group, restPos: group.position.clone(), restRot: group.rotation.clone() })
  }
  for (const b of model.bones) {
    const g = bones.get(b.name)!.group
    const parent = b.parent ? bones.get(b.parent)?.group : undefined
    ;(parent ?? root).add(g)
  }
  root.scale.setScalar(1 / 16)
  return { root, bones }
}

// --- Animations -------------------------------------------------------------------

type Ease = (t: number, arg?: number) => number
const back = (k = 1.70158) => (t: number) => t * t * ((k + 1) * t - k)
const elastic = (b = 1) => (t: number) => 1 - Math.pow(Math.cos((t * Math.PI) / 2), 3) * Math.cos(t * b * Math.PI)
const bounce = (t: number) => {
  const n = 7.5625
  const d = 2.75
  const x = 1 - t
  let r: number
  if (x < 1 / d) r = n * x * x
  else if (x < 2 / d) r = n * (x - 1.5 / d) * (x - 1.5 / d) + 0.75
  else if (x < 2.5 / d) r = n * (x - 2.25 / d) * (x - 2.25 / d) + 0.9375
  else r = n * (x - 2.625 / d) * (x - 2.625 / d) + 0.984375
  return 1 - r
}
const IN: Record<string, (t: number, a?: number) => number> = {
  sine: (t) => 1 - Math.cos((t * Math.PI) / 2),
  quad: (t) => t * t,
  cubic: (t) => t * t * t,
  quart: (t) => t ** 4,
  quint: (t) => t ** 5,
  expo: (t) => (t === 0 ? 0 : Math.pow(2, 10 * t - 10)),
  circ: (t) => 1 - Math.sqrt(1 - t * t),
  back: (t, a) => back(a)(t),
  elastic: (t, a) => elastic(a)(t),
  bounce: (t) => bounce(t),
}
/** GeckoLib's easing names: `easeInSine`, `easeOutBack`, `easeInOutBounce`, `linear`, `step`. */
function easing(name: string | undefined): Ease {
  if (!name || name === 'linear' || name === 'catmullrom') return (t) => t
  if (name === 'step') return (t) => (t < 1 ? 0 : 1)
  const m = /^ease(InOut|In|Out)(\w+)$/.exec(name)
  const f = m && IN[m[2].toLowerCase()]
  if (!m || !f) return (t) => t
  if (m[1] === 'In') return f
  if (m[1] === 'Out') return (t, a) => 1 - f(1 - t, a)
  return (t, a) => (t < 0.5 ? f(t * 2, a) / 2 : 1 - f((1 - t) * 2, a) / 2)
}

interface Key {
  time: number
  pre: Molang[]
  post: Molang[]
  ease: Ease
  easeArg?: number
  catmull: boolean
}
type Channel = Key[]
interface BoneAnim {
  rotation?: Channel
  position?: Channel
  scale?: Channel
}
export interface GeoClip {
  name: string
  length: number
  loop: 'loop' | 'hold' | 'once'
  bones: Map<string, BoneAnim>
}

function vec(v: unknown, unknown: Set<string>): Molang[] {
  if (Array.isArray(v)) return [0, 1, 2].map((i) => compileMolang(v[i] ?? 0, unknown))
  const one = compileMolang(v, unknown)
  return [one, one, one]
}

function channel(raw: unknown, unknown: Set<string>): Channel | undefined {
  if (raw === undefined || raw === null) return undefined
  // A constant: an array, a number or one expression.
  if (Array.isArray(raw) || typeof raw !== 'object') {
    const v = vec(raw, unknown)
    return [{ time: 0, pre: v, post: v, ease: (t) => t, catmull: false }]
  }
  const obj = raw as Record<string, unknown>
  if ('vector' in obj) {
    const v = vec(obj.vector, unknown)
    return [{ time: 0, pre: v, post: v, ease: (t) => t, catmull: false }]
  }
  const keys: Key[] = []
  for (const [t, k] of Object.entries(obj)) {
    const time = parseFloat(t)
    if (Number.isNaN(time)) continue
    let pre: Molang[]
    let post: Molang[]
    let ease: Ease = (x) => x
    let easeArg: number | undefined
    let catmull = false
    if (Array.isArray(k) || typeof k !== 'object' || k === null) {
      pre = post = vec(k, unknown)
    } else {
      const kk = k as Record<string, unknown>
      if ('vector' in kk) pre = post = vec(kk.vector, unknown)
      else {
        const p = kk.pre ?? kk.post
        const q = kk.post ?? kk.pre
        pre = vec(Array.isArray(p) || typeof p !== 'object' ? p : (p as Record<string, unknown>).vector, unknown)
        post = vec(Array.isArray(q) || typeof q !== 'object' ? q : (q as Record<string, unknown>).vector, unknown)
      }
      ease = easing(kk.easing as string | undefined)
      const args = kk.easingArgs as number[] | undefined
      easeArg = args?.[0]
      catmull = kk.lerp_mode === 'catmullrom' || kk.easing === 'catmullrom'
    }
    keys.push({ time, pre, post, ease, easeArg, catmull })
  }
  keys.sort((a, b) => a.time - b.time)
  return keys.length ? keys : undefined
}

/** Reads every animation in an animation file; expressions it can't read are added to `unknown`. */
export function readClips(json: unknown, unknown: Set<string>): GeoClip[] {
  const anims = (json as { animations?: Record<string, Record<string, unknown>> }).animations ?? {}
  const out: GeoClip[] = []
  for (const [name, a] of Object.entries(anims)) {
    const bones = new Map<string, BoneAnim>()
    let maxT = 0
    for (const [bone, ch] of Object.entries((a.bones as Record<string, Record<string, unknown>>) ?? {})) {
      const ba: BoneAnim = { rotation: channel(ch.rotation, unknown), position: channel(ch.position, unknown), scale: channel(ch.scale, unknown) }
      for (const c of [ba.rotation, ba.position, ba.scale]) if (c) maxT = Math.max(maxT, c[c.length - 1].time)
      bones.set(bone, ba)
    }
    const loopRaw = a.loop
    const loop = loopRaw === true || loopRaw === 'true' ? 'loop' : loopRaw === 'hold_on_last_frame' ? 'hold' : 'once'
    out.push({ name, length: typeof a.animation_length === 'number' ? a.animation_length : maxT, loop, bones })
  }
  return out
}

function sample(c: Channel, t: number, vars: MolangVars): [number, number, number] {
  const ev = (m: Molang[]) => [m[0](vars), m[1](vars), m[2](vars)] as [number, number, number]
  if (t <= c[0].time) return ev(c[0].pre)
  const last = c[c.length - 1]
  if (t >= last.time) return ev(last.post)
  let i = 0
  while (c[i + 1].time < t) i++
  const a = c[i]
  const b = c[i + 1]
  const span = b.time - a.time
  const x = span > 0 ? (t - a.time) / span : 1
  const va = ev(a.post)
  const vb = ev(b.pre)
  if (a.catmull || b.catmull) {
    const v0 = ev((c[i - 1] ?? a).post)
    const v3 = ev((c[i + 2] ?? b).pre)
    const cr = (p0: number, p1: number, p2: number, p3: number) =>
      0.5 * (2 * p1 + (-p0 + p2) * x + (2 * p0 - 5 * p1 + 4 * p2 - p3) * x * x + (-p0 + 3 * p1 - 3 * p2 + p3) * x * x * x)
    return [0, 1, 2].map((k) => cr(v0[k], va[k], vb[k], v3[k])) as [number, number, number]
  }
  // GeckoLib applies the destination keyframe's easing to the segment leading into it.
  const e = b.ease(x, b.easeArg)
  return [0, 1, 2].map((k) => va[k] + (vb[k] - va[k]) * e) as [number, number, number]
}

/** Poses the rig at time `t` seconds into `clip` (null: the rest pose). */
export function poseGeo(rig: GeoRig, clip: GeoClip | null, t: number, lifeTime: number) {
  for (const b of rig.bones.values()) {
    b.group.position.copy(b.restPos)
    b.group.rotation.copy(b.restRot)
    b.group.scale.set(1, 1, 1)
  }
  if (!clip) return
  let time = t
  if (clip.length > 0) {
    if (clip.loop === 'loop') time = t % clip.length
    else time = Math.min(t, clip.length)
  }
  const vars: MolangVars = {
    'query.anim_time': time,
    'query.life_time': lifeTime,
    'query.ground_speed': 4,
    'query.modified_distance_moved': lifeTime * 4,
    'query.health': 20,
    'query.max_health': 20,
    'query.is_on_ground': 1,
    'query.head_x_rotation': 0,
    'query.head_y_rotation': 0,
    'query.yaw_speed': 0,
    'query.limb_swing': lifeTime * 4,
    'query.limb_swing_amount': 0.5,
  }
  for (const [name, ba] of clip.bones) {
    const b = rig.bones.get(name)
    if (!b) continue
    if (ba.rotation) {
      const r = sample(ba.rotation, time, vars)
      b.group.rotation.set(b.restRot.x - r[0] * D, b.restRot.y - r[1] * D, b.restRot.z + r[2] * D, 'ZYX')
    }
    if (ba.position) {
      const p = sample(ba.position, time, vars)
      b.group.position.set(b.restPos.x - p[0], b.restPos.y + p[1], b.restPos.z + p[2])
    }
    if (ba.scale) {
      const s = sample(ba.scale, time, vars)
      b.group.scale.set(s[0], s[1], s[2])
    }
  }
}
