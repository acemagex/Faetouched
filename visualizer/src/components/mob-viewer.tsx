// The Mobs tab's 3D view (B-042): one mob, orbit controls (drag to turn, wheel
// to zoom, right-drag to pan), a block grid, the hitbox, and its clips played back.
import { useEffect, useRef, useState } from 'react'
import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'
import { Pause, Play, RotateCcw } from 'lucide-react'
import type { MobEntry, MobMesh, TextureFrame } from '@/shared/mobs'
import { buildGeo, poseGeo, readClips, readGeo, type GeoClip, type GeoRig } from '@/lib/geo'
import { buildMesh, loadMeshFrames, type BuiltMesh } from '@/lib/mob-mesh'
import { Button } from '@/components/ui/button'

/** Captured clips play at the game's 20 ticks a second. */
const TICK = 1 / 20

const texLoader = new THREE.TextureLoader()
function loadTexture(url: string | undefined, flipY: boolean, frame?: TextureFrame): Promise<THREE.Texture | null> {
  if (!url) return Promise.resolve(null)
  return new Promise((resolve) => {
    texLoader.load(
      url,
      (t) => {
        t.magFilter = THREE.NearestFilter
        t.minFilter = THREE.NearestFilter
        t.generateMipmaps = false
        t.flipY = flipY
        t.colorSpace = THREE.SRGBColorSpace
        // An animated texture: show its first (top) frame only, as the game shows one frame at a time.
        const img = t.image as { width: number; height: number } | undefined
        if (frame && img?.width && img.height) {
          const side = Math.min(img.width, img.height)
          const fw = frame.width ?? frame.height ?? side
          const fh = frame.height ?? frame.width ?? side
          t.repeat.set(fw / img.width, fh / img.height)
          // With flipY the image's top sits at v = 1; without it, at v = 0.
          t.offset.set(0, flipY ? 1 - fh / img.height : 0)
        }
        resolve(t)
      },
      undefined,
      () => resolve(null),
    )
  })
}

interface Loaded {
  object: THREE.Object3D
  clips: { name: string; length: number }[]
  /** Poses the model for a clip at time t (seconds); clip -1 is the rest pose. */
  pose(clip: number, t: number): void
  dispose(): void
  notes: string[]
}

async function loadCaptured(meta: MobMesh): Promise<Loaded> {
  const [data, textures] = await Promise.all([
    loadMeshFrames(`/data/mobs/bin/${meta.file}`),
    Promise.all(meta.groups.map((g) => loadTexture(g.texture ? `/data/mobs/textures/${g.texture}` : undefined, false, g.textureFrame))),
  ])
  const built: BuiltMesh = buildMesh(meta, data, textures)
  const offsets: number[] = []
  let acc = 0
  for (const c of meta.clips) {
    offsets.push(acc)
    acc += c.frames
  }
  const notes = textures.some((t, i) => !t && meta.groups[i].textureId) ? ['Some textures were not found; those parts are grey.'] : []
  return {
    object: built.object,
    clips: meta.clips.map((c) => ({ name: c.name, length: c.frames * TICK })),
    pose(clip, t) {
      if (clip < 0) return built.setFrame(0)
      const c = meta.clips[clip]
      if (!c || c.frames === 0) return built.setFrame(0)
      built.setFrame(offsets[clip] + (Math.floor(t / TICK) % c.frames))
    },
    dispose() {
      built.dispose()
      for (const t of textures) t?.dispose()
    },
    notes,
  }
}

async function loadGecko(geoUrl: string, animUrl: string | undefined, texUrl: string | undefined, frame?: TextureFrame): Promise<Loaded> {
  const [geoJson, animJson, tex] = await Promise.all([
    fetch(geoUrl).then((r) => {
      if (!r.ok) throw new Error(`${geoUrl}: HTTP ${r.status}`)
      return r.json()
    }),
    animUrl ? fetch(animUrl).then((r) => (r.ok ? r.json() : null)) : Promise.resolve(null),
    loadTexture(texUrl, true, frame),
  ])
  const material = new THREE.MeshBasicMaterial({ map: tex, side: THREE.DoubleSide, alphaTest: 0.1, transparent: false })
  if (!tex) material.color.set(0xb0b0b0)
  const rig: GeoRig = buildGeo(readGeo(geoJson), material)
  const holder = new THREE.Group()
  // Bedrock models face north (-z); the game turns them to face the viewer.
  rig.root.rotation.y = Math.PI
  holder.add(rig.root)
  const unknown = new Set<string>()
  const clips: GeoClip[] = animJson ? readClips(animJson, unknown) : []
  // Unknown variables only show when evaluated: pose each clip a few times now, so the notes list them.
  for (const c of clips) for (const f of [0, 0.37, 0.71]) poseGeo(rig, c, c.length * f, c.length * f)
  const notes: string[] = []
  if (!tex) notes.push('The texture was not found; the model is grey.')
  if (unknown.size) notes.push(`Molang it couldn't read (counted as 0): ${[...unknown].slice(0, 6).join(', ')}${unknown.size > 6 ? '…' : ''}`)
  return {
    object: holder,
    clips: clips.map((c) => ({ name: c.name.replace(/^animation\.[^.]+\./, ''), length: c.length })),
    pose(clip, t) {
      poseGeo(rig, clip < 0 ? null : (clips[clip] ?? null), t, t)
    },
    dispose() {
      holder.traverse((o) => {
        if (o instanceof THREE.Mesh) o.geometry.dispose()
      })
      material.dispose()
      tex?.dispose()
    },
    notes,
  }
}

async function loadModel(mob: MobEntry): Promise<Loaded | null> {
  const m = mob.model
  if (m.kind === 'mesh') return loadCaptured(m)
  if (m.kind === 'geckolib') {
    try {
      return await loadGecko(`/data/mobs/geo/${m.geo}`, m.animation ? `/data/mobs/geo/${m.animation}` : undefined, m.texture ? `/data/mobs/textures/${m.texture}` : undefined, m.textureFrame)
    } catch (e) {
      if (!m.fallback) throw e
      const l = await loadCaptured(m.fallback)
      l.notes.unshift(`The GeckoLib model failed (${e instanceof Error ? e.message : String(e)}); showing the captured mesh.`)
      return l
    }
  }
  return null
}

/** Picks the clip to start with: an idle or walk if there is one. */
function defaultClip(clips: { name: string }[]): number {
  const i = clips.findIndex((c) => /idle/i.test(c.name))
  if (i >= 0) return i
  const w = clips.findIndex((c) => /walk|move/i.test(c.name))
  return w >= 0 ? w : clips.length ? 0 : -1
}

export function MobViewer({ mob }: { mob: MobEntry }) {
  const host = useRef<HTMLDivElement>(null)
  const state = useRef<{ clip: number; playing: boolean; speed: number; t: number; loaded: Loaded | null; hitbox?: THREE.Object3D; showBox: boolean }>({
    clip: -1,
    playing: true,
    speed: 1,
    t: 0,
    loaded: null,
    showBox: false,
  })
  const resetView = useRef<() => void>(() => {})
  const [clips, setClips] = useState<{ name: string; length: number }[]>([])
  const [clip, setClip] = useState(-1)
  const [playing, setPlaying] = useState(true)
  const [speed, setSpeed] = useState(1)
  const [showBox, setShowBox] = useState(false)
  const [status, setStatus] = useState<'loading' | 'ready' | 'none' | 'error'>('loading')
  const [message, setMessage] = useState<string[]>([])

  useEffect(() => {
    const el = host.current
    if (!el) return
    // No antialiasing, like the game: with it, flat planes seen edge-on drew as hairlines, and samples taken just
    // outside a face read the transparent texels around its patch, which cutout drawing turned into gaps at the seams.
    const renderer = new THREE.WebGLRenderer({ antialias: false, alpha: true })
    renderer.setPixelRatio(window.devicePixelRatio)
    renderer.outputColorSpace = THREE.SRGBColorSpace
    el.appendChild(renderer.domElement)
    const scene = new THREE.Scene()
    const camera = new THREE.PerspectiveCamera(40, 1, 0.01, 500)
    const controls = new OrbitControls(camera, renderer.domElement)
    controls.enableDamping = true

    const dark = document.documentElement.classList.contains('dark')
    const grid = new THREE.GridHelper(16, 16, dark ? 0x666666 : 0x999999, dark ? 0x333333 : 0xdddddd)
    scene.add(grid)

    const { width: w, height: h } = mob.size
    const box = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(w, h, w)), new THREE.LineBasicMaterial({ color: 0xe0a030 }))
    box.position.y = h / 2
    box.visible = state.current.showBox
    scene.add(box)
    state.current.hitbox = box

    const frame = () => {
      const size = Math.max(w, h, 0.5)
      const dist = size * 2.4 + 0.6
      camera.position.set(dist * 0.6, h * 0.7 + size * 0.5, dist)
      controls.target.set(0, h / 2, 0)
      controls.update()
    }
    resetView.current = frame
    frame()

    const resize = () => {
      const r = el.getBoundingClientRect()
      renderer.setSize(r.width, r.height, false)
      renderer.domElement.style.width = '100%'
      renderer.domElement.style.height = '100%'
      camera.aspect = r.width / Math.max(r.height, 1)
      camera.updateProjectionMatrix()
    }
    const ro = new ResizeObserver(resize)
    ro.observe(el)
    resize()

    let cancelled = false
    setStatus('loading')
    setMessage([])
    setClips([])
    state.current.t = 0
    loadModel(mob).then(
      (l) => {
        if (cancelled) {
          l?.dispose()
          return
        }
        if (!l) {
          setStatus('none')
          return
        }
        state.current.loaded = l
        scene.add(l.object)
        const c = defaultClip(l.clips)
        state.current.clip = c
        setClip(c)
        setClips(l.clips)
        setMessage(l.notes)
        setStatus('ready')
      },
      (e: unknown) => {
        if (cancelled) return
        setStatus('error')
        setMessage([e instanceof Error ? e.message : String(e)])
      },
    )

    const clock = new THREE.Clock()
    let raf = 0
    const tick = () => {
      raf = requestAnimationFrame(tick)
      const dt = clock.getDelta()
      const s = state.current
      if (s.playing) s.t += dt * s.speed
      s.loaded?.pose(s.clip, s.t)
      controls.update()
      renderer.render(scene, camera)
    }
    tick()

    return () => {
      cancelled = true
      cancelAnimationFrame(raf)
      ro.disconnect()
      controls.dispose()
      state.current.loaded?.dispose()
      state.current.loaded = null
      box.geometry.dispose()
      ;(box.material as THREE.Material).dispose()
      grid.dispose()
      renderer.dispose()
      // Browsers keep only a few WebGL contexts: release this one, since every mob makes a new renderer.
      renderer.forceContextLoss()
      el.removeChild(renderer.domElement)
    }
  }, [mob])

  const pick = (i: number) => {
    state.current.clip = i
    state.current.t = 0
    setClip(i)
  }

  return (
    <div className="flex h-full flex-col">
      <div className="relative min-h-0 flex-1 overflow-hidden rounded-lg border bg-muted/30">
        <div ref={host} className="absolute inset-0" />
        {status !== 'ready' && (
          <div className="pointer-events-none absolute inset-0 grid place-items-center text-sm text-muted-foreground">
            {status === 'loading' ? 'Loading the model…' : status === 'none' ? (mob.model.kind === 'none' ? `No model: ${mob.model.reason}` : 'No model') : 'The model failed to load'}
          </div>
        )}
        <div className="absolute top-2 right-2 flex gap-1">
          <Button variant="outline" size="icon-sm" title="Reset the view" onClick={() => resetView.current()}>
            <RotateCcw />
          </Button>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-2 pt-2 text-sm">
        <Button
          variant="outline"
          size="icon-sm"
          disabled={clip < 0}
          title={playing ? 'Pause' : 'Play'}
          onClick={() => {
            state.current.playing = !playing
            setPlaying(!playing)
          }}
        >
          {playing ? <Pause /> : <Play />}
        </Button>
        <select className="h-8 max-w-56 rounded-md border bg-background px-2 text-sm" value={clip} onChange={(e) => pick(Number(e.target.value))} title="Animation">
          <option value={-1}>Rest pose</option>
          {clips.map((c, i) => (
            <option key={i} value={i}>
              {c.name}
            </option>
          ))}
        </select>
        <label className="flex items-center gap-1 text-muted-foreground" title="Playback speed">
          Speed
          <select
            className="h-8 rounded-md border bg-background px-1 text-sm text-foreground"
            value={speed}
            onChange={(e) => {
              const v = Number(e.target.value)
              state.current.speed = v
              setSpeed(v)
            }}
          >
            {[0.25, 0.5, 1, 2].map((v) => (
              <option key={v} value={v}>
                {v}x
              </option>
            ))}
          </select>
        </label>
        <label className="flex items-center gap-1 text-muted-foreground">
          <input
            type="checkbox"
            checked={showBox}
            onChange={(e) => {
              state.current.showBox = e.target.checked
              if (state.current.hitbox) state.current.hitbox.visible = e.target.checked
              setShowBox(e.target.checked)
            }}
          />
          Hitbox
        </label>
        <span className="ml-auto text-xs text-muted-foreground">Drag to turn · wheel to zoom · right-drag to pan</span>
      </div>
      {message.length > 0 && (
        <ul className="pt-1 text-xs text-muted-foreground">
          {message.map((m, i) => (
            <li key={i}>{m}</li>
          ))}
        </ul>
      )}
    </div>
  )
}
