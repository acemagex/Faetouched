// A picture of a plant's model: the model file's own boxes and planes, drawn once with three.js and kept as an image, so a
// plot of eighty tiles is eighty small pictures and not eighty 3D views. The pack's own art is drawn with its textures.
// Minecraft's textures are not in the repository: where a model uses one, a plain pattern in the tint's colour is drawn,
// which is what every stand-in shows.
import * as THREE from 'three'
import { isObject, type Json, type JsonObject } from '@/components/editor/pointer'
import { ART } from './art'
import { witheredColour, type Look } from './looks'

export interface Picture {
  url: string
  /** What of it is not shown as the game will: said beside the picture. */
  notes: string[]
}
export type Models = Record<string, Json>

const full = (id: string) => (id.includes(':') ? id : `minecraft:${id}`)
const plane = (angle: number): JsonObject => {
  const side = { uv: [0, 0, 16, 16], texture: '#cross', tintindex: 0 }
  return { from: [0.8, 0, 8], to: [15.2, 16, 8], shade: false, rotation: { origin: [8, 8, 8], axis: 'y', angle, rescale: true }, faces: { north: side, south: side } }
}
const upright = (axis: 'x' | 'z', at: number): JsonObject => {
  const side = { uv: [0, 0, 16, 16], texture: '#crop' }
  return axis === 'x' ? { from: [at, -1, 0], to: [at, 15, 16], shade: false, faces: { west: side, east: side } } : { from: [0, -1, at], to: [16, 15, at], shade: false, faces: { north: side, south: side } }
}
/** The shapes of Minecraft's that plant art usually starts from: two crossed planes, and a crop's four. */
const PARENTS: Record<string, JsonObject[]> = {
  'minecraft:block/cross': [plane(45), plane(-45)],
  'minecraft:block/tinted_cross': [plane(45), plane(-45)],
  'minecraft:block/crop': [upright('x', 4), upright('x', 12), upright('z', 4), upright('z', 12)],
}

interface Flat {
  elements: JsonObject[]
  textures: Record<string, string>
  notes: string[]
}

/** A model with its parents' boxes and textures, as the game puts them together. */
function flatten(models: Models, model: JsonObject): Flat {
  const textures: Record<string, string> = {}
  const notes: string[] = []
  let at: JsonObject | undefined = model
  for (let depth = 0; at && depth < 8; depth++) {
    if (isObject(at.textures)) for (const [k, v] of Object.entries(at.textures)) if (typeof v === 'string' && !(k in textures)) textures[k] = v
    if (Array.isArray(at.elements)) return { elements: at.elements.filter(isObject), textures, notes }
    if (typeof at.parent !== 'string') break
    const parent = full(at.parent)
    if (PARENTS[parent]) return { elements: PARENTS[parent], textures, notes }
    const next: Json | undefined = models[parent]
    if (!isObject(next)) {
      notes.push(`Its shape comes from ${parent}, which can't be shown here.`)
      break
    }
    at = next
  }
  if (notes.length === 0) notes.push('It has no boxes to draw.')
  return { elements: [], textures, notes }
}

const resolve = (textures: Record<string, string>, name: unknown): string | null => {
  let at = typeof name === 'string' ? name : ''
  for (let i = 0; at.startsWith('#') && i < 8; i++) at = textures[at.slice(1)] ?? ''
  return at === '' || at.startsWith('#') ? null : full(at)
}

// ---- textures ---------------------------------------------------------------------------------------------------------

function canvasTexture(paint: (put: (x: number, y: number, light: number) => void) => void): THREE.Texture {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 16
  const g = canvas.getContext('2d')!
  paint((x, y, light) => {
    const v = Math.round(255 * light)
    g.fillStyle = `rgb(${v},${v},${v})`
    g.fillRect(x, y, 1, 1)
  })
  return pixels(new THREE.CanvasTexture(canvas))
}
function pixels<T extends THREE.Texture>(t: T): T {
  t.magFilter = t.minFilter = THREE.NearestFilter
  t.generateMipmaps = false
  t.colorSpace = THREE.SRGBColorSpace
  return t
}
/** A frond: a stem with leaves to both sides. */
const leafy = () =>
  canvasTexture((put) => {
    for (let y = 2; y < 16; y++) put(8, y, 0.72)
    for (const [y, reach] of [[14, 4], [11, 7], [8, 6], [5, 4], [3, 2]])
      for (let k = 1; k <= reach; k++)
        for (const side of [-1, 1]) {
          const at = y - Math.floor(k / 2)
          put(8 + side * k, at, k > reach - 2 ? 1 : 0.86)
          if (k < reach) put(8 + side * k, at + 1, 0.7)
        }
  })
const solid = () =>
  canvasTexture((put) => {
    for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) put(x, y, (x * 7 + y * 13) % 5 === 0 ? 0.9 : 0.98)
  })
let own: { leafy: THREE.Texture; solid: THREE.Texture } | undefined

async function loadTexture(id: string): Promise<THREE.Texture | null> {
  try {
    const t = pixels(await new THREE.TextureLoader().loadAsync(`/__garden/texture?id=${encodeURIComponent(id)}`))
    const { width, height } = t.image as { width: number; height: number }
    // a strip of frames: the first
    if (height > width) {
      t.repeat.set(1, width / height)
      t.offset.set(0, 1 - width / height)
    }
    return t
  } catch {
    return null
  }
}
const textureName = (id: string) => `${ART}${id.replace(':', '/textures/')}.png`

// ---- drawing --------------------------------------------------------------------------------------------------------------

const SIZE = 192
/** Brightness by side, as the game shades blocks. */
const SHADE: Record<string, number> = { up: 1, north: 0.8, south: 0.8, east: 0.62, west: 0.62, down: 0.5 }

type V = [number, number, number]
const triple = (v: Json | undefined, or: V): V => (Array.isArray(v) && v.length === 3 && v.every((n) => typeof n === 'number') ? (v as V) : or)

/** A side's corners (top left, bottom left, bottom right, top right as one looks at it) and the texture it takes by default. */
function sideOf(name: string, [x0, y0, z0]: V, [x1, y1, z1]: V): { corners: V[]; uv: number[] } | null {
  switch (name) {
    case 'north':
      return { corners: [[x1, y1, z0], [x1, y0, z0], [x0, y0, z0], [x0, y1, z0]], uv: [16 - x1, 16 - y1, 16 - x0, 16 - y0] }
    case 'south':
      return { corners: [[x0, y1, z1], [x0, y0, z1], [x1, y0, z1], [x1, y1, z1]], uv: [x0, 16 - y1, x1, 16 - y0] }
    case 'west':
      return { corners: [[x0, y1, z0], [x0, y0, z0], [x0, y0, z1], [x0, y1, z1]], uv: [z0, 16 - y1, z1, 16 - y0] }
    case 'east':
      return { corners: [[x1, y1, z1], [x1, y0, z1], [x1, y0, z0], [x1, y1, z0]], uv: [16 - z1, 16 - y1, 16 - z0, 16 - y0] }
    case 'up':
      return { corners: [[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]], uv: [x0, z0, x1, z1] }
    case 'down':
      return { corners: [[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]], uv: [x0, 16 - z1, x1, 16 - z0] }
    default:
      return null
  }
}

function turned(rotation: Json | undefined): THREE.Matrix4 {
  const m = new THREE.Matrix4()
  if (!isObject(rotation)) return m
  const [ox, oy, oz] = triple(rotation.origin, [8, 8, 8])
  const angle = THREE.MathUtils.degToRad(typeof rotation.angle === 'number' ? rotation.angle : 0)
  const by = new THREE.Matrix4()
  if (rotation.axis === 'x') by.makeRotationX(angle)
  else if (rotation.axis === 'z') by.makeRotationZ(angle)
  else by.makeRotationY(angle)
  if (rotation.rescale === true) {
    const k = 1 / Math.cos(angle)
    by.multiply(new THREE.Matrix4().makeScale(rotation.axis === 'x' ? 1 : k, rotation.axis === 'y' ? 1 : k, rotation.axis === 'z' ? 1 : k))
  }
  return m.makeTranslation(ox, oy, oz).multiply(by).multiply(new THREE.Matrix4().makeTranslation(-ox, -oy, -oz))
}

let renderer: THREE.WebGLRenderer | null | undefined
function theRenderer(): THREE.WebGLRenderer | null {
  if (renderer !== undefined) return renderer
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true })
    renderer.setSize(SIZE, SIZE, false)
    renderer.outputColorSpace = THREE.SRGBColorSpace
  } catch {
    renderer = null // no 3D in this browser: the plot shows letters
  }
  return renderer
}

async function draw(models: Models, model: JsonObject, tints: [leaf: number, head: number], withered: boolean): Promise<Picture | null> {
  const gl = theRenderer()
  if (!gl) return null
  const flat = flatten(models, model)
  const notes = [...flat.notes]
  own ??= { leafy: leafy(), solid: solid() }

  const wanted = new Set<string>()
  for (const e of flat.elements) if (isObject(e.faces)) for (const f of Object.values(e.faces)) if (isObject(f)) wanted.add(resolve(flat.textures, f.texture) ?? '')
  const loaded = new Map<string, THREE.Texture | null>()
  await Promise.all([...wanted].filter((id) => id !== '' && !id.startsWith('minecraft:')).map(async (id) => void loaded.set(id, await loadTexture(id))))
  for (const [id, t] of loaded) if (!t) notes.push(`Its texture is missing: ${textureName(id)}`)
  if (tints[0] === -1 && [...wanted].some((id) => id.startsWith('minecraft:'))) notes.push('It uses Minecraft\'s own textures, which are not shown here.')

  const scene = new THREE.Scene()
  const made: { dispose(): void }[] = []
  let top = 0
  for (const e of flat.elements) {
    const [from, to] = [triple(e.from, [0, 0, 0]), triple(e.to, [16, 16, 16])]
    top = Math.max(top, to[1])
    const move = turned(e.rotation)
    const isPlane = from.some((v, i) => v === to[i])
    for (const [name, f] of Object.entries(isObject(e.faces) ? e.faces : {})) {
      const side = sideOf(name, from, to)
      if (!side || !isObject(f)) continue
      const uv = Array.isArray(f.uv) && f.uv.length === 4 ? (f.uv as number[]) : side.uv
      const [u0, v0, u1, v1] = uv.map((v) => v / 16)
      // the corners' places on the texture, moved round once for each quarter turn
      const spots = [[u0, v0], [u0, v1], [u1, v1], [u1, v0]]
      const turns = typeof f.rotation === 'number' ? (((f.rotation / 90) % 4) + 4) % 4 : 0
      const geometry = new THREE.BufferGeometry()
      geometry.setAttribute('position', new THREE.Float32BufferAttribute(side.corners.flat(), 3))
      geometry.setAttribute('uv', new THREE.Float32BufferAttribute(spots.flatMap((_, i) => { const [u, v] = spots[(i + turns) % 4]; return [u, 1 - v] }), 2))
      geometry.setIndex([0, 1, 2, 0, 2, 3])
      geometry.applyMatrix4(move)
      const id = resolve(flat.textures, f.texture) ?? ''
      const map = loaded.get(id) ?? (isPlane ? own.leafy : own.solid)
      const tint = typeof f.tintindex === 'number' ? (tints[f.tintindex] ?? -1) : -1
      let colour = tint === -1 ? 0xffffff : tint
      if (withered) colour = witheredColour(colour)
      const material = new THREE.MeshBasicMaterial({ map, alphaTest: 0.5, side: isPlane ? THREE.DoubleSide : THREE.FrontSide })
      material.color.set(colour).multiplyScalar(e.shade === false ? 1 : (SHADE[name] ?? 1))
      scene.add(new THREE.Mesh(geometry, material))
      made.push(geometry, material)
    }
  }
  if (withered) {
    // a dry plant hangs its head
    scene.rotation.z = -0.16
    scene.scale.y = 0.88
    scene.position.set(-0.5, 1.2, 0)
  }
  const half = Math.max(12, (top + 6) / 2)
  const camera = new THREE.OrthographicCamera(-half, half, half, -half, 0.1, 200)
  const centre = new THREE.Vector3(8, half - 4.5, 8)
  camera.position.copy(centre).add(new THREE.Vector3(24, 34, 52))
  camera.lookAt(centre)
  gl.setClearColor(0, 0)
  gl.clear()
  gl.render(scene, camera)
  const url = gl.domElement.toDataURL()
  for (const m of made) m.dispose()
  for (const t of loaded.values()) t?.dispose()
  return { url, notes }
}

/** Drawn once each, until the models are read again; `now` is there from then on. */
const kept = new Map<string, { drawing: Promise<void>; now?: Picture | null }>()
let keptFor: Models | undefined

/** The picture of a model: null where it can't be drawn; while it is being drawn, `drawing` says when to ask again. */
export function picture(models: Models, look: Pick<Look, 'model' | 'leaf' | 'head' | 'withered'>): { drawing: Promise<void>; now?: Picture | null } {
  if (keptFor !== models) {
    kept.clear()
    keptFor = models
  }
  const key = [look.model, look.leaf, look.head, look.withered].join(' ')
  let p = kept.get(key)
  if (!p) {
    const model = models[look.model]
    const made: { drawing: Promise<void>; now?: Picture | null } = { drawing: Promise.resolve() }
    made.drawing = (isObject(model) ? draw(models, model, [look.leaf, look.head], look.withered) : Promise.resolve(null)).then(
      (d) => void (made.now = d),
      () => void (made.now = null),
    )
    kept.set(key, (p = made))
  }
  return p
}
