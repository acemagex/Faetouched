// GeckoLib Glowmask Preview: a Blockbench plugin that renders GeckoLib 4 AutoGlowingTexture
// (`<texture>_glowmask.png`) files directly in the 3D viewport without adding extra textures
// to the project.
//
// How it works (matching GeckoLib 4.9.4's AutoGlowingTexture / GeoGlowingTextureMeta):
//   - For any linked texture `<dir>/<name>.png`, looks for `<dir>/<name>_glowmask.png`.
//   - Patches the texture's Three.js ShaderMaterial in place (reversible on toggle or unload)
//     so non-zero pixels in `_glowmask.png` render full-bright using the base texture's RGB
//     blended by the glowmask pixel's alpha, ignoring directional shadow and night dimming.
//   - Watches the texture's folder so external edits to `_glowmask.png` refresh live.
//   - Never touches Project.textures, `.bbmodel` files, or exports.
//
// Controls (View menu, or action search with F):
//   GeckoLib Glowmask Preview   toggle full-bright `_glowmask.png` rendering (default on)
//   Glowmask Night Preview      dim non-emissive shading to 22% so glowing regions stand out
//   Reload Glowmasks            rescan disk for `*_glowmask.png` files and report status
//
// Load in Blockbench with File > Plugins > Load Plugin from File. The file's name must stay
// geckolib_glowmask.js (matching the plugin ID).
// Pure helpers (`core`) are tested outside Blockbench by `node tools/test-geckolib-glowmask.js`.
// Written against Blockbench 5.2.4's Texture ShaderMaterial (`uniform sampler2D map`, `LIGHTCOLOR`, `lift`).
(function () {
  'use strict';

  const DEFAULT_NIGHT_DIM = 0.22;
  const WATCH_DEBOUNCE_MS = 150;
  const PATCH_MARKER = '/* geckolib_glowmask_v1 */';

  const UNIFORM_DECLS =
    '\n' + PATCH_MARKER +
    '\nuniform sampler2D GLOWMASK;' +
    '\nuniform bool USE_GLOWMASK;' +
    '\nuniform float NIGHT_DIM;\n';

  const GLOW_SNIPPET =
    '\n' + PATCH_MARKER + '\n' +
    'if (NIGHT_DIM < 0.999) {\n' +
    '  gl_FragColor.rgb *= NIGHT_DIM;\n' +
    '}\n' +
    'if (USE_GLOWMASK) {\n' +
    '  vec4 _gm = texture2D(GLOWMASK, vUv);\n' +
    '  if (_gm.a > 0.004 || (_gm.r + _gm.g + _gm.b) > 0.004) {\n' +
    '    float _ga = _gm.a > 0.004 ? _gm.a : 1.0;\n' +
    '    gl_FragColor.rgb = mix(gl_FragColor.rgb, color.rgb, _ga);\n' +
    '  }\n' +
    '}\n';

  const core = {
    DEFAULT_NIGHT_DIM,
    PATCH_MARKER,

    /**
     * Given a linked texture path (`.../leshy.png`), returns its GeckoLib 4 glowmask path
     * (`.../leshy_glowmask.png`), or null when the path is missing, not a PNG, or already a glowmask.
     */
    glowmaskPath(texPath) {
      if (typeof texPath !== 'string' || !texPath.trim()) return null;
      const m = texPath.match(/^(.*?)(\.[^.\\/]+)$/);
      if (!m) return null;
      const stem = m[1];
      const ext = m[2];
      if (!/^\.png$/i.test(ext)) return null;
      if (/_glowmask$/i.test(stem)) return null;
      return stem + '_glowmask' + ext.toLowerCase();
    },

    /** Directory and filename parts of a Windows or POSIX path, without requiring Node `path`. */
    splitPath(filePath) {
      if (typeof filePath !== 'string' || !filePath) return null;
      const idx = Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\'));
      if (idx < 0) return { dir: '.', base: filePath };
      const dir = idx === 0 ? filePath.slice(0, 1) : filePath.slice(0, idx);
      return { dir, base: filePath.slice(idx + 1) };
    },

    /** Case-insensitive filename match on Windows, exact otherwise. */
    sameFileName(a, b, isWin) {
      if (typeof a !== 'string' || typeof b !== 'string') return false;
      return isWin ? a.toLowerCase() === b.toLowerCase() : a === b;
    },

    /**
     * Patches Blockbench 5.2.4's Texture fragment shader to support GeckoLib `_glowmask.png`
     * rendering and Night Preview dimming. Returns the patched GLSL string, or null if the
     * shader does not match the expected structure. Idempotent on already-patched shaders.
     */
    patchFragmentShader(src) {
      if (typeof src !== 'string' || !src) return null;
      if (src.includes(PATCH_MARKER)) return src;
      const mapDecl = /uniform\s+sampler2D\s+map\s*;/;
      if (!mapDecl.test(src)) return null;
      let out = src.replace(mapDecl, match => match + UNIFORM_DECLS);

      const liftGuard = /if\s*\(\s*lift\s*>\s*0\.2\s*\)/;
      const clipInclude = /#include\s*<clipping_planes_fragment>/;
      if (liftGuard.test(out)) {
        out = out.replace(liftGuard, match => GLOW_SNIPPET + match);
      } else if (clipInclude.test(out)) {
        out = out.replace(clipInclude, match => GLOW_SNIPPET + match);
      } else {
        return null;
      }
      return out;
    },

    /** Effective NIGHT_DIM uniform value for the current toggle state. */
    nightDimValue(previewEnabled, nightEnabled) {
      return (previewEnabled && nightEnabled) ? DEFAULT_NIGHT_DIM : 1.0;
    },

    /** Checks whether a loaded glowmask's dimensions match the base texture (GeckoLib requires equality). */
    dimensionsMatch(baseW, baseH, maskW, maskH) {
      if (!baseW || !baseH) return true;
      return baseW === maskW && baseH === maskH;
    }
  };

  // Outside Blockbench (Node unit tests), export `core` and stop.
  if (typeof Plugin === 'undefined' || typeof Blockbench === 'undefined') {
    if (typeof module !== 'undefined') module.exports = core;
    return;
  }

  let fs = null;
  try {
    if (typeof require === 'function') fs = require('fs');
  } catch (e) {
    fs = null;
  }
  const IS_WIN = typeof process !== 'undefined' && process && process.platform === 'win32';

  let previewEnabled = true;
  let nightEnabled = false;
  let togglePreview = null;
  let toggleNight = null;
  let reloadAction = null;
  let emptyGlowTex = null;

  // Map<THREE.ShaderMaterial, {
  //   origFrag: string,
  //   maskPath: string | null,
  //   glowTex: THREE.Texture | null,
  //   hasGlow: boolean,
  //   loadSeq: number,
  //   warnedMismatch: boolean
  // }>
  const patchedMaterials = new Map();

  // Map<string (dir), { watcher: fs.FSWatcher, timer: any, refs: Set<string (maskPath)> }>
  const dirWatchers = new Map();

  // Listeners registered via Blockbench.on, removed cleanly on unload.
  const boundEvents = 'select_project load_project add_texture change_texture_path update_scene_shading close_project';
  let eventHandler = null;

  function say(text) {
    try {
      if (typeof Blockbench.showQuickMessage === 'function') Blockbench.showQuickMessage(text, 2200);
    } catch (e) {
      console.info(text);
    }
  }

  function getEmptyGlowTexture() {
    if (emptyGlowTex) return emptyGlowTex;
    const data = new Uint8Array([0, 0, 0, 0]);
    const tex = new THREE.DataTexture(data, 1, 1, THREE.RGBAFormat);
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.generateMipmaps = false;
    tex.needsUpdate = true;
    emptyGlowTex = tex;
    return emptyGlowTex;
  }

  function redrawViewports() {
    try {
      if (typeof Preview !== 'undefined' && Array.isArray(Preview.all)) {
        for (const p of Preview.all) {
          if (p && typeof p.render === 'function') p.render();
        }
      }
    } catch (e) {
      // Viewport renders continuously on desktop; ignore if Preview.all is unavailable.
    }
  }

  function getMaterialForTexture(tex) {
    if (!tex) return null;
    if (typeof tex.getOwnMaterial === 'function') return tex.getOwnMaterial();
    return tex.material || null;
  }

  function ensurePatched(mat) {
    if (!mat || !mat.uniforms || typeof mat.fragmentShader !== 'string') return null;
    let entry = patchedMaterials.get(mat);
    if (entry) return entry;

    const patched = core.patchFragmentShader(mat.fragmentShader);
    if (!patched) {
      console.warn('GeckoLib Glowmask: could not patch unexpected fragment shader for material', mat.name);
      return null;
    }

    entry = {
      origFrag: mat.fragmentShader,
      maskPath: null,
      glowTex: null,
      hasGlow: false,
      loadSeq: 0,
      warnedMismatch: false
    };
    mat.uniforms.GLOWMASK = { type: 't', value: getEmptyGlowTexture() };
    mat.uniforms.USE_GLOWMASK = { type: 'bool', value: false };
    mat.uniforms.NIGHT_DIM = { type: 'float', value: core.nightDimValue(previewEnabled, nightEnabled) };
    mat.fragmentShader = patched;
    mat.needsUpdate = true;
    patchedMaterials.set(mat, entry);
    return entry;
  }

  function clearGlowTexture(mat, entry) {
    if (!entry) return;
    if (entry.glowTex) {
      try { entry.glowTex.dispose(); } catch (e) { /* ignore */ }
      entry.glowTex = null;
    }
    entry.hasGlow = false;
    if (mat && mat.uniforms && mat.uniforms.GLOWMASK && mat.uniforms.USE_GLOWMASK) {
      mat.uniforms.GLOWMASK.value = getEmptyGlowTexture();
      mat.uniforms.USE_GLOWMASK.value = false;
    }
  }

  function syncUniforms(mat, entry) {
    if (!mat || !mat.uniforms || !entry) return;
    if (mat.uniforms.USE_GLOWMASK) {
      mat.uniforms.USE_GLOWMASK.value = !!(previewEnabled && entry.hasGlow);
    }
    if (mat.uniforms.NIGHT_DIM) {
      mat.uniforms.NIGHT_DIM.value = core.nightDimValue(previewEnabled, nightEnabled);
    }
  }

  function disposeMaterialPatch(mat, entry) {
    if (!entry) return;
    if (entry.glowTex) {
      try { entry.glowTex.dispose(); } catch (e) { /* ignore */ }
    }
    if (mat && mat.uniforms) {
      delete mat.uniforms.GLOWMASK;
      delete mat.uniforms.USE_GLOWMASK;
      delete mat.uniforms.NIGHT_DIM;
      mat.fragmentShader = entry.origFrag;
      mat.needsUpdate = true;
    }
    patchedMaterials.delete(mat);
  }

  function syncWatchers(activeMaskPaths) {
    if (!fs || typeof fs.watch !== 'function') return;
    const neededByDir = new Map();
    for (const mp of activeMaskPaths) {
      const parts = core.splitPath(mp);
      if (!parts) continue;
      let set = neededByDir.get(parts.dir);
      if (!set) {
        set = new Set();
        neededByDir.set(parts.dir, set);
      }
      set.add(parts.base);
    }

    // Close watchers for directories no longer needed.
    for (const [dir, w] of dirWatchers.entries()) {
      if (!neededByDir.has(dir)) {
        if (w.timer) clearTimeout(w.timer);
        try { w.watcher.close(); } catch (e) { /* ignore */ }
        dirWatchers.delete(dir);
      } else {
        w.refs = neededByDir.get(dir);
      }
    }

    // Open watchers for new directories.
    for (const [dir, bases] of neededByDir.entries()) {
      if (dirWatchers.has(dir)) continue;
      try {
        const record = { watcher: null, timer: null, refs: bases };
        record.watcher = fs.watch(dir, (eventType, filename) => {
          if (filename) {
            let hit = false;
            for (const wanted of record.refs) {
              if (core.sameFileName(String(filename), wanted, IS_WIN)) { hit = true; break; }
            }
            if (!hit) return;
          }
          if (record.timer) clearTimeout(record.timer);
          record.timer = setTimeout(() => {
            record.timer = null;
            refreshAllTextures(false);
          }, WATCH_DEBOUNCE_MS);
        });
        record.watcher.on('error', err => {
          console.warn('GeckoLib Glowmask: watcher error for ' + dir, err);
        });
        dirWatchers.set(dir, record);
      } catch (e) {
        console.warn('GeckoLib Glowmask: could not watch ' + dir, e);
      }
    }
  }

  function closeAllWatchers() {
    for (const w of dirWatchers.values()) {
      if (w.timer) clearTimeout(w.timer);
      try { w.watcher.close(); } catch (e) { /* ignore */ }
    }
    dirWatchers.clear();
  }

  function loadMaskIntoMaterial(tex, mat, entry, maskPath, onDone) {
    const seq = ++entry.loadSeq;
    entry.maskPath = maskPath;

    if (!fs || !maskPath) {
      clearGlowTexture(mat, entry);
      syncUniforms(mat, entry);
      if (onDone) onDone(false);
      return;
    }

    let bytes;
    try {
      if (!fs.existsSync(maskPath)) {
        clearGlowTexture(mat, entry);
        syncUniforms(mat, entry);
        if (onDone) onDone(false);
        return;
      }
      bytes = fs.readFileSync(maskPath);
    } catch (e) {
      console.warn('GeckoLib Glowmask: could not read ' + maskPath, e);
      clearGlowTexture(mat, entry);
      syncUniforms(mat, entry);
      if (onDone) onDone(false);
      return;
    }

    const img = new Image();
    img.onload = () => {
      if (entry.loadSeq !== seq || !patchedMaterials.has(mat)) return;
      const mw = img.naturalWidth || img.width;
      const mh = img.naturalHeight || img.height;
      if (!mw || !mh) {
        clearGlowTexture(mat, entry);
        syncUniforms(mat, entry);
        if (onDone) onDone(false);
        return;
      }
      if (!core.dimensionsMatch(tex.width, tex.height, mw, mh) && !entry.warnedMismatch) {
        entry.warnedMismatch = true;
        console.warn(
          'GeckoLib Glowmask: ' + maskPath + ' is ' + mw + 'x' + mh +
          ' but base texture is ' + tex.width + 'x' + tex.height +
          ' (GeckoLib requires matching dimensions in game)'
        );
      }

      let source = img;
      if (typeof document !== 'undefined' && typeof document.createElement === 'function') {
        const canvas = document.createElement('canvas');
        canvas.width = mw;
        canvas.height = mh;
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.clearRect(0, 0, mw, mh);
          ctx.drawImage(img, 0, 0);
          source = canvas;
        }
      }

      const glowTex = new THREE.Texture(source);
      glowTex.magFilter = THREE.NearestFilter;
      glowTex.minFilter = THREE.NearestFilter;
      glowTex.generateMipmaps = false;
      glowTex.flipY = true;
      if (mat.map) {
        glowTex.wrapS = mat.map.wrapS;
        glowTex.wrapT = mat.map.wrapT;
      }
      glowTex.needsUpdate = true;

      if (entry.glowTex) {
        try { entry.glowTex.dispose(); } catch (e) { /* ignore */ }
      }
      entry.glowTex = glowTex;
      entry.hasGlow = true;
      mat.uniforms.GLOWMASK.value = glowTex;
      syncUniforms(mat, entry);
      redrawViewports();
      if (onDone) onDone(true, maskPath, mw, mh);
    };
    img.onerror = err => {
      if (entry.loadSeq !== seq || !patchedMaterials.has(mat)) return;
      console.warn('GeckoLib Glowmask: failed to decode ' + maskPath, err);
      clearGlowTexture(mat, entry);
      syncUniforms(mat, entry);
      if (onDone) onDone(false);
    };
    img.src = 'data:image/png;base64,' + bytes.toString('base64');
  }

  function pruneClosedMaterials() {
    if (typeof ModelProject === 'undefined' || !Array.isArray(ModelProject.all)) return;
    const liveMats = new Set();
    for (const proj of ModelProject.all) {
      if (!proj || !Array.isArray(proj.textures)) continue;
      for (const tex of proj.textures) {
        const mat = getMaterialForTexture(tex);
        if (mat) liveMats.add(mat);
      }
    }
    for (const [mat, entry] of Array.from(patchedMaterials.entries())) {
      if (!liveMats.has(mat)) disposeMaterialPatch(mat, entry);
    }
  }

  function refreshAllTextures(announce) {
    pruneClosedMaterials();
    const textures = (typeof Texture !== 'undefined' && Array.isArray(Texture.all)) ? Texture.all : [];
    const activeMats = new Set();
    const activeMaskPaths = new Set();

    let pending = 0;
    const loadedInfo = [];

    function maybeAnnounce() {
      if (!announce || pending > 0) return;
      if (!loadedInfo.length) {
        say('GeckoLib Glowmask: no *_glowmask.png found beside active textures');
      } else if (loadedInfo.length === 1) {
        const x = loadedInfo[0];
        const parts = core.splitPath(x.path);
        say('GeckoLib Glowmask: loaded ' + (parts ? parts.base : x.path) + ' (' + x.w + 'x' + x.h + ')');
      } else {
        say('GeckoLib Glowmask: loaded ' + loadedInfo.length + ' glowmasks');
      }
    }

    for (const tex of textures) {
      const mat = getMaterialForTexture(tex);
      if (!mat) continue;
      activeMats.add(mat);
      const entry = ensurePatched(mat);
      if (!entry) continue;
      const maskPath = core.glowmaskPath(tex.path);
      if (maskPath) activeMaskPaths.add(maskPath);
      pending++;
      loadMaskIntoMaterial(tex, mat, entry, maskPath, (ok, p, w, h) => {
        if (ok) loadedInfo.push({ path: p, w, h });
        pending--;
        maybeAnnounce();
      });
    }

    // Update uniforms on any background-tab materials that remain tracked.
    for (const [mat, entry] of patchedMaterials.entries()) {
      if (!activeMats.has(mat)) syncUniforms(mat, entry);
    }

    syncWatchers(activeMaskPaths);
    redrawViewports();
    if (pending === 0) maybeAnnounce();
  }

  function updateUniformsOnly() {
    for (const [mat, entry] of patchedMaterials.entries()) {
      syncUniforms(mat, entry);
    }
    redrawViewports();
  }

  Plugin.register('geckolib_glowmask', {
    title: 'GeckoLib Glowmask Preview',
    author: 'Faetouched',
    description: 'Renders GeckoLib 4 AutoGlowingTexture (*_glowmask.png) files full-bright in the 3D viewport with an optional Night Preview mode.',
    icon: 'flare',
    version: '0.1.0',
    variant: 'desktop',
    min_version: '5.0.0',

    onload() {
      previewEnabled = true;
      nightEnabled = false;

      togglePreview = new Toggle('geckolib_glowmask_preview', {
        name: 'GeckoLib Glowmask Preview',
        description: 'Render *_glowmask.png emissive layers full-bright over linked textures',
        icon: 'flare',
        category: 'view',
        default: true,
        onChange(val) {
          previewEnabled = !!val;
          if (previewEnabled) refreshAllTextures(false);
          else updateUniformsOnly();
        }
      });

      toggleNight = new Toggle('geckolib_glowmask_night', {
        name: 'Glowmask Night Preview',
        description: 'Dim non-emissive model shading so glowmask pixels stand out in darkness',
        icon: 'nights_stay',
        category: 'view',
        default: false,
        onChange(val) {
          nightEnabled = !!val;
          if (nightEnabled && !previewEnabled) {
            previewEnabled = true;
            if (togglePreview) {
              if (typeof togglePreview.set === 'function') togglePreview.set(true);
              else togglePreview.value = true;
            }
            refreshAllTextures(false);
            return;
          }
          updateUniformsOnly();
        }
      });

      reloadAction = new Action('geckolib_glowmask_reload', {
        name: 'Reload Glowmasks',
        description: 'Reload *_glowmask.png files from disk for the active project',
        icon: 'refresh',
        category: 'view',
        click() {
          refreshAllTextures(true);
        }
      });

      try {
        if (typeof MenuBar !== 'undefined' && typeof MenuBar.addAction === 'function') {
          MenuBar.addAction(togglePreview, 'view');
          MenuBar.addAction(toggleNight, 'view');
          MenuBar.addAction(reloadAction, 'view');
        }
      } catch (e) {
        console.warn('GeckoLib Glowmask: could not add actions to View menu; find them via action search (F)', e);
      }

      eventHandler = () => {
        setTimeout(() => refreshAllTextures(false), 30);
      };
      try {
        if (typeof Blockbench.on === 'function') Blockbench.on(boundEvents, eventHandler);
      } catch (e) {
        console.warn('GeckoLib Glowmask: could not bind project/texture listeners', e);
      }

      refreshAllTextures(false);
    },

    onunload() {
      try {
        if (eventHandler && typeof Blockbench.removeListener === 'function') {
          Blockbench.removeListener(boundEvents, eventHandler);
        }
      } catch (e) {
        console.warn('GeckoLib Glowmask: could not remove listeners on unload', e);
      }
      eventHandler = null;

      closeAllWatchers();

      for (const [mat, entry] of Array.from(patchedMaterials.entries())) {
        disposeMaterialPatch(mat, entry);
      }
      if (emptyGlowTex) {
        try { emptyGlowTex.dispose(); } catch (e) { /* ignore */ }
        emptyGlowTex = null;
      }

      if (togglePreview) togglePreview.delete();
      if (toggleNight) toggleNight.delete();
      if (reloadAction) reloadAction.delete();
      togglePreview = toggleNight = reloadAction = null;
      redrawViewports();
    }
  });
})();
