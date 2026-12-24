// Pictures of plants from the very model files the game would draw: the pack's own, or Trellis's stand-ins with the
// colours of the plant's place (src/shared/garden/looks.ts). One small off-screen renderer draws each look once, seen
// from above and to the side, and the page keeps the picture. A stand-in's textures are vanilla's, read from the game's
// jar on this computer by the dev server (scripts/garden-server.ts) and never stored.
import { useEffect, useState } from 'react'
import * as THREE from 'three'
import { withered, type Look } from '@/shared/garden/looks'

type Side = 'up' | 'down' | 'north' | 'south' | 'east' | 'west'
interface Face {
  uv?: [number, number, number, number]
  texture: string
  tintindex?: number
  rotation?: number
}
interface Element {
  from: [number, number, number]
  to: [number, number, number]
  rotation?: { origin: [number, number, number]; axis: 'x' | 'y' | 'z'; angle: number; rescale?: boolean }
  shade?: boolean
  faces: Partial<Record<Side, Face>>
}
interface Model {
  parent?: string
  textures?: Record<string, string>
  elements?: Element[]
}

const SIZE = 144
/** How bright the game draws each side of a block. */
const SHADE: Record<Side, number> = { up: 1, down: 0.5, north: 0.8, south: 0.8, east: 0.6, west: 0.6 }

const artUrl = (id: string, folder: 'models' | 'textures', ending: string) => {
  const [ns, path] = id.includes(':') ? id.split(':') : ['minecraft', id]
  return `/__garden/art/${ns}/${folder}/${path}.${ending}`
}

const models = new Map<string, Promise<Model | null>>()

/** A model with what its parents give it. */
function loadModel(id: string, depth = 0): Promise<Model | null> {
  const known = models.get(id)
  if (known) return known
  const made = (async () => {
    const res = await fetch(artUrl(id, 'models', 'json'))
    if (!res.ok || depth > 8) return null
    const m = (await res.json()) as Model
    if (!m.parent) return m
    const p = await loadModel(m.parent, depth + 1)
    return { textures: { ...p?.textures, ...m.textures }, elements: m.elements ?? p?.elements }
  })().catch(() => null)
  models.set(id, made)
  return made
}

const textures = new Map<string, Promise<THREE.Texture | null>>()

function loadTexture(id: string): Promise<THREE.Texture | null> {
  const known = textures.get(id)
  if (known) return known
  const made = new THREE.TextureLoader().loadAsync(artUrl(id, 'textures', 'png')).then(
    (t) => {
      t.magFilter = THREE.NearestFilter
      t.minFilter = THREE.NearestFilter
      t.generateMipmaps = false
      t.colorSpace = THREE.SRGBColorSpace
      // an animated texture is a strip of frames: the first is drawn
      const { width, height } = t.image as { width: number; height: number }
      if (height > width) {
        t.repeat.set(1, width / height)
        t.offset.set(0, 1 - width / height)
      }
      return t
    },
    () => null,
  )
  textures.set(id, made)
  return made
}

function resolveTexture(m: Model, name: string): string | null {
  let at = name
  for (let k = 0; k < 8 && at.startsWith('#'); k++) at = m.textures?.[at.slice(1)] ?? ''
  return at === '' || at.startsWith('#') ? null : at
}

/** A side's corners, seen from outside: top left, bottom left, bottom right, top right. */
function corners(side: Side, [x0, y0, z0]: number[], [x1, y1, z1]: number[]): number[][] {
  switch (side) {
    case 'up':
      return [[x0!, y1!, z0!], [x0!, y1!, z1!], [x1!, y1!, z1!], [x1!, y1!, z0!]]
    case 'down':
      return [[x0!, y0!, z1!], [x0!, y0!, z0!], [x1!, y0!, z0!], [x1!, y0!, z1!]]
    case 'north':
      return [[x1!, y1!, z0!], [x1!, y0!, z0!], [x0!, y0!, z0!], [x0!, y1!, z0!]]
    case 'south':
      return [[x0!, y1!, z1!], [x0!, y0!, z1!], [x1!, y0!, z1!], [x1!, y1!, z1!]]
    case 'west':
      return [[x0!, y1!, z0!], [x0!, y0!, z0!], [x0!, y0!, z1!], [x0!, y1!, z1!]]
    case 'east':
      return [[x1!, y1!, z1!], [x1!, y0!, z1!], [x1!, y0!, z0!], [x1!, y1!, z0!]]
  }
}

/** The part of the texture a side shows when its model doesn't say. */
function defaultUv(side: Side, [x0, y0, z0]: number[], [x1, y1, z1]: number[]): [number, number, number, number] {
  switch (side) {
    case 'up':
      return [x0!, z0!, x1!, z1!]
    case 'down':
      return [x0!, 16 - z1!, x1!, 16 - z0!]
    case 'north':
      return [16 - x1!, 16 - y1!, 16 - x0!, 16 - y0!]
    case 'south':
      return [x0!, 16 - y1!, x1!, 16 - y0!]
    case 'west':
      return [z0!, 16 - y1!, z1!, 16 - y0!]
    case 'east':
      return [16 - z1!, 16 - y1!, 16 - z0!, 16 - y0!]
  }
}

async function build(look: Look): Promise<THREE.Group | null> {
  const m = await loadModel(look.model)
  if (!m?.elements) return null
  const group = new THREE.Group()
  for (const e of m.elements) {
    const turn = new THREE.Matrix4()
    if (e.rotation) {
      const { origin, axis, angle, rescale } = e.rotation
      const a = (angle * Math.PI) / 180
      const grow = rescale ? 1 / Math.cos(a) : 1
      const s = new THREE.Vector3(axis === 'x' ? 1 : grow, axis === 'y' ? 1 : grow, axis === 'z' ? 1 : grow)
      const v = new THREE.Vector3(axis === 'x' ? 1 : 0, axis === 'y' ? 1 : 0, axis === 'z' ? 1 : 0)
      turn
        .makeTranslation(origin[0], origin[1], origin[2])
        .multiply(new THREE.Matrix4().makeScale(s.x, s.y, s.z))
        .multiply(new THREE.Matrix4().makeRotationAxis(v, a))
        .multiply(new THREE.Matrix4().makeTranslation(-origin[0], -origin[1], -origin[2]))
    }
    for (const [side, f] of Object.entries(e.faces) as [Side, Face][]) {
      const id = resolveTexture(m, f.texture)
      const map = id === null ? null : await loadTexture(id)
      const g = new THREE.BufferGeometry()
      const points = corners(side, e.from, e.to).flatMap((c) => new THREE.Vector3(...(c as [number, number, number])).applyMatrix4(turn).toArray())
      const [u0, v0, u1, v1] = (f.uv ?? defaultUv(side, e.from, e.to)).map((n) => n / 16) as [number, number, number, number]
      const at = [[u0, 1 - v0], [u0, 1 - v1], [u1, 1 - v1], [u1, 1 - v0]]
      const by = Math.round((f.rotation ?? 0) / 90)
      const uv = at.flatMap((_, k) => at[(k + by) % 4]!)
      g.setAttribute('position', new THREE.Float32BufferAttribute(points, 3))
      g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
      g.setIndex([0, 1, 2, 0, 2, 3])
      let rgb = look.placeholder && f.tintindex === 0 ? look.leaf : look.placeholder && f.tintindex === 1 ? look.head : 0xffffff
      if (look.withered) rgb = withered(rgb)
      const colour = new THREE.Color(rgb).multiplyScalar(e.shade === false ? 1 : SHADE[side])
      // no texture to be had: the bare colour still shows the plant's shape
      const flat = Math.min(...[0, 1, 2].map((k) => Math.abs(e.to[k]! - e.from[k]!))) === 0
      group.add(new THREE.Mesh(g, new THREE.MeshBasicMaterial({ map, color: colour, alphaTest: 0.1, side: THREE.DoubleSide, ...(map === null && flat ? { transparent: true, opacity: 0.35 } : {}) })))
    }
  }
  if (look.withered) group.scale.y = 0.55
  return group
}

let renderer: THREE.WebGLRenderer | null | undefined
/** One picture at a time: they share the renderer. */
let line: Promise<unknown> = Promise.resolve()

async function draw(looks: readonly Look[]): Promise<string | null> {
  if (renderer === undefined) {
    try {
      renderer = new THREE.WebGLRenderer({ alpha: true, antialias: true, preserveDrawingBuffer: true })
      renderer.setPixelRatio(1)
      renderer.setSize(SIZE, SIZE, false)
    } catch {
      renderer = null
    }
  }
  if (renderer === null) return null
  const scene = new THREE.Scene()
  for (const l of looks) {
    const g = await build(l)
    if (g) scene.add(g)
  }
  if (!scene.children.length) return null
  const camera = new THREE.OrthographicCamera(-13, 13, 14.5, -11.5, 0.1, 200)
  camera.position.set(8 + 30, 8 + 30, 8 + 38)
  camera.lookAt(8, 6.5, 8)
  renderer.setClearColor(0, 0)
  renderer.render(scene, camera)
  const url = renderer.domElement.toDataURL('image/png')
  scene.traverse((o) => {
    if (o instanceof THREE.Mesh) {
      ;(o.geometry as THREE.BufferGeometry).dispose()
      ;(o.material as THREE.Material).dispose()
    }
  })
  return url
}

const pictures = new Map<string, Promise<string | null>>()
const ready = new Map<string, string | null>()

function picture(looks: readonly Look[]): Promise<string | null> {
  const key = JSON.stringify(looks)
  const known = pictures.get(key)
  if (known) return known
  const made = line.then(() => draw(looks)).catch(() => null)
  line = made
  pictures.set(key, made)
  void made.then((url) => ready.set(key, url))
  return made
}

/** Forgets every model, texture and picture, so that art changed on disk is drawn anew. */
export function forgetArt() {
  models.clear()
  textures.clear()
  pictures.clear()
  ready.clear()
}

/** The picture of a look; undefined while it is drawn, null where it can't be. The last one stays until the next is there. */
export function usePicture(looks: readonly Look[] | null): string | null | undefined {
  const key = looks ? JSON.stringify(looks) : ''
  const [shown, setShown] = useState<string | null | undefined>(() => ready.get(key))
  useEffect(() => {
    if (key === '') return
    if (ready.has(key)) {
      setShown(ready.get(key))
      return
    }
    let gone = false
    void picture(JSON.parse(key) as Look[]).then((url) => {
      if (!gone) setShown(url)
    })
    return () => {
      gone = true
    }
  }, [key])
  return key === '' ? null : shown
}
