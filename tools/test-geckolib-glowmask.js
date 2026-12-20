#!/usr/bin/env node
// Tests tools/blockbench/geckolib_glowmask.js outside Blockbench: pure helpers (`core`),
// GLSL shader patching against Blockbench 5.2.4's fragment shader, and the full plugin
// lifecycle (load, glowmask attach, night preview, toggle off/on, reload, clean unload)
// against stand-ins for Blockbench's globals.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const pluginPath = path.join(__dirname, 'blockbench', 'geckolib_glowmask.js');
const core = require(pluginPath);

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; } catch (e) { console.error('FAIL ' + name + ': ' + e.stack); process.exitCode = 1; }
}

// Verbatim fragment shader (`dS`) from Blockbench 5.2.4 resources/app.asar
const BB_524_FRAG = `#ifdef GL_ES
precision highp float;
#endif
#include <common>
#include <clipping_planes_pars_fragment>
uniform sampler2D map;uniform bool SHADE;uniform bool EMISSIVE;uniform vec3 LIGHTCOLOR;centroid varying vec2 vUv;varying float light;varying float lift;void main(void){vec4 color=texture2D(map,vUv);if(color.a<0.01)discard;if(EMISSIVE==false){vec4 lit_color=vec4(lift+color.rgb*light,color.a);gl_FragColor=lit_color;gl_FragColor.r=gl_FragColor.r*LIGHTCOLOR.r;gl_FragColor.g=gl_FragColor.g*LIGHTCOLOR.g;gl_FragColor.b=gl_FragColor.b*LIGHTCOLOR.b;}else{float light_r=(light*LIGHTCOLOR.r)+(1.0-light*LIGHTCOLOR.r)*(1.0-color.a);float light_g=(light*LIGHTCOLOR.g)+(1.0-light*LIGHTCOLOR.g)*(1.0-color.a);float light_b=(light*LIGHTCOLOR.b)+(1.0-light*LIGHTCOLOR.b)*(1.0-color.a);vec4 lit_color=vec4(lift+color.r*light_r,lift+color.g*light_g,lift+color.b*light_b,1.0);gl_FragColor=lit_color;}if(lift>0.2){gl_FragColor.r=gl_FragColor.r*0.6;gl_FragColor.g=gl_FragColor.g*0.7;}
#include <clipping_planes_fragment>
}`;

test('plugin exports pure core helpers outside Blockbench', () => {
  for (const k of ['glowmaskPath', 'splitPath', 'sameFileName', 'patchFragmentShader', 'nightDimValue', 'dimensionsMatch']) {
    assert.strictEqual(typeof core[k], 'function', k);
  }
});

test('glowmaskPath resolves GeckoLib _glowmask.png paths and skips non-candidates', () => {
  assert.strictEqual(core.glowmaskPath('C:\\pack\\textures\\entity\\leshy.png'), 'C:\\pack\\textures\\entity\\leshy_glowmask.png');
  assert.strictEqual(core.glowmaskPath('/a/b/my model.PNG'), '/a/b/my model_glowmask.png');
  assert.strictEqual(core.glowmaskPath('C:\\pack\\textures\\entity\\leshy_glowmask.png'), null);
  assert.strictEqual(core.glowmaskPath('C:\\pack\\textures\\entity\\LESHY_GLOWMASK.PNG'), null);
  assert.strictEqual(core.glowmaskPath('C:\\pack\\textures\\entity\\leshy.jpg'), null);
  assert.strictEqual(core.glowmaskPath(''), null);
  assert.strictEqual(core.glowmaskPath(null), null);
});

test('splitPath and sameFileName handle Windows and POSIX paths', () => {
  assert.deepStrictEqual(core.splitPath('C:\\dir\\sub\\leshy_glowmask.png'), { dir: 'C:\\dir\\sub', base: 'leshy_glowmask.png' });
  assert.deepStrictEqual(core.splitPath('/dir/leshy_glowmask.png'), { dir: '/dir', base: 'leshy_glowmask.png' });
  assert.deepStrictEqual(core.splitPath('leshy.png'), { dir: '.', base: 'leshy.png' });
  assert.strictEqual(core.sameFileName('Leshy_Glowmask.PNG', 'leshy_glowmask.png', true), true);
  assert.strictEqual(core.sameFileName('Leshy_Glowmask.PNG', 'leshy_glowmask.png', false), false);
});

test('patchFragmentShader patches Blockbench 5.2.4 fragment shader cleanly and idempotently', () => {
  const patched = core.patchFragmentShader(BB_524_FRAG);
  assert.ok(patched, 'should patch real BB 5.2.4 shader');
  assert.ok(patched.includes('uniform sampler2D GLOWMASK;'));
  assert.ok(patched.includes('uniform bool USE_GLOWMASK;'));
  assert.ok(patched.includes('uniform float NIGHT_DIM;'));
  const glowPos = patched.indexOf('if (USE_GLOWMASK)');
  const liftPos = patched.indexOf('if(lift>0.2)');
  const clipPos = patched.indexOf('#include <clipping_planes_fragment>');
  assert.ok(glowPos > 0 && glowPos < liftPos && liftPos < clipPos, 'glow block runs before hover tint and clipping');
  assert.strictEqual(core.patchFragmentShader(patched), patched, 'idempotent when called twice');
  assert.strictEqual(core.patchFragmentShader('void main(){}'), null, 'rejects unrecognized shader');
});

test('nightDimValue and dimensionsMatch behave as expected', () => {
  assert.strictEqual(core.nightDimValue(true, false), 1.0);
  assert.strictEqual(core.nightDimValue(false, true), 1.0);
  assert.strictEqual(core.nightDimValue(true, true), core.DEFAULT_NIGHT_DIM);
  assert.strictEqual(core.dimensionsMatch(256, 256, 256, 256), true);
  assert.strictEqual(core.dimensionsMatch(256, 256, 128, 128), false);
  assert.strictEqual(core.dimensionsMatch(0, 0, 256, 256), true);
});

test('full plugin lifecycle against Blockbench stand-ins with real leshy texture & glowmask', () => {
  const leshyPng = path.join(__dirname, '..', 'minecraft', 'kubejs', 'assets', 'faetouched', 'textures', 'entity', 'leshy.png');
  const leshyMask = path.join(__dirname, '..', 'minecraft', 'kubejs', 'assets', 'faetouched', 'textures', 'entity', 'leshy_glowmask.png');
  const smithPng = path.join(__dirname, '..', 'minecraft', 'kubejs', 'assets', 'faetouched', 'textures', 'entity', 'smith.png');
  assert.ok(fs.existsSync(leshyPng), 'leshy.png exists');
  assert.ok(fs.existsSync(leshyMask), 'leshy_glowmask.png exists');

  const disposed = [];
  const addedMenuActions = [];
  const deletedActions = [];
  const listeners = new Map();
  const quickMessages = [];
  let registeredPlugin = null;
  let renders = 0;

  function makeMat(name) {
    const mapTex = { wrapS: 1001, wrapT: 1001 };
    return {
      name,
      map: mapTex,
      uniforms: { map: { type: 't', value: mapTex }, SHADE: { type: 'bool', value: true }, EMISSIVE: { type: 'bool', value: false } },
      fragmentShader: BB_524_FRAG,
      needsUpdate: false
    };
  }

  const texLeshy = { name: 'leshy', path: leshyPng, width: 256, height: 256, material: makeMat('leshy'), getOwnMaterial() { return this.material; } };
  const texSmith = { name: 'smith', path: smithPng, width: 128, height: 64, material: makeMat('smith'), getOwnMaterial() { return this.material; } };

  class FakeTexture {
    constructor(src) { this.image = src; this.disposed = false; }
    dispose() { this.disposed = true; disposed.push(this); }
  }
  class FakeDataTexture extends FakeTexture {
    constructor(data, w, h, fmt) { super({ data, w, h, fmt }); }
  }
  class FakeImage {
    set src(val) {
      this._src = val;
      const buf = Buffer.from(val.replace(/^data:image\/png;base64,/, ''), 'base64');
      // Read actual width/height from PNG IHDR
      this.naturalWidth = this.width = buf.readUInt32BE(16);
      this.naturalHeight = this.height = buf.readUInt32BE(20);
      if (typeof this.onload === 'function') this.onload();
    }
  }
  class FakeToggle {
    constructor(id, opts) { this.id = id; this.value = !!opts.default; this.onChange = opts.onChange; }
    set(v) { this.value = !!v; }
    click() { this.value = !this.value; if (this.onChange) this.onChange(this.value); }
    delete() { deletedActions.push(this.id); }
  }
  class FakeAction {
    constructor(id, opts) { this.id = id; this._click = opts.click; }
    click() { if (this._click) this._click(); }
    delete() { deletedActions.push(this.id); }
  }

  const sandbox = {
    console,
    process,
    require,
    setTimeout,
    clearTimeout,
    Image: FakeImage,
    THREE: { Texture: FakeTexture, DataTexture: FakeDataTexture, NearestFilter: 1003, RGBAFormat: 1023 },
    Toggle: FakeToggle,
    Action: FakeAction,
    MenuBar: { addAction(item, menu) { addedMenuActions.push({ id: item.id, menu, item }); } },
    Preview: { all: [{ render() { renders++; } }] },
    Texture: { all: [texLeshy, texSmith] },
    ModelProject: { all: [{ textures: [texLeshy, texSmith] }] },
    Blockbench: {
      showQuickMessage(msg) { quickMessages.push(msg); },
      on(evs, fn) { listeners.set(evs, fn); },
      removeListener(evs, fn) { if (listeners.get(evs) === fn) listeners.delete(evs); }
    },
    Plugin: { register(id, def) { registeredPlugin = { id, def }; } }
  };

  vm.runInNewContext(fs.readFileSync(pluginPath, 'utf8'), sandbox, { filename: pluginPath });
  assert.ok(registeredPlugin && registeredPlugin.id === 'geckolib_glowmask');

  // 1. Load plugin
  registeredPlugin.def.onload();
  assert.strictEqual(addedMenuActions.length, 3);
  assert.deepStrictEqual(addedMenuActions.map(x => x.menu), ['view', 'view', 'view']);

  // leshy.png has leshy_glowmask.png -> patched & active
  assert.ok(texLeshy.material.fragmentShader.includes(core.PATCH_MARKER));
  assert.strictEqual(texLeshy.material.uniforms.USE_GLOWMASK.value, true);
  assert.strictEqual(texLeshy.material.uniforms.NIGHT_DIM.value, 1.0);
  assert.strictEqual(texLeshy.material.uniforms.GLOWMASK.value.magFilter, 1003);
  assert.strictEqual(texLeshy.material.uniforms.GLOWMASK.value.generateMipmaps, false);
  assert.strictEqual(texLeshy.material.uniforms.GLOWMASK.value.flipY, true);
  assert.strictEqual(texLeshy.material.uniforms.GLOWMASK.value.image.width, 256);

  // smith.png has no smith_glowmask.png -> patched for night dimming, USE_GLOWMASK false
  assert.strictEqual(texSmith.material.uniforms.USE_GLOWMASK.value, false);
  assert.strictEqual(texSmith.material.uniforms.NIGHT_DIM.value, 1.0);

  // 2. Toggle Night Preview ON
  const previewItem = addedMenuActions.find(x => x.id === 'geckolib_glowmask_preview').item;
  const nightItem = addedMenuActions.find(x => x.id === 'geckolib_glowmask_night').item;
  const reloadItem = addedMenuActions.find(x => x.id === 'geckolib_glowmask_reload').item;

  nightItem.click();
  assert.strictEqual(texLeshy.material.uniforms.NIGHT_DIM.value, core.DEFAULT_NIGHT_DIM);
  assert.strictEqual(texSmith.material.uniforms.NIGHT_DIM.value, core.DEFAULT_NIGHT_DIM);
  assert.strictEqual(texLeshy.material.uniforms.USE_GLOWMASK.value, true);

  // 3. Toggle Preview OFF -> turns off both glowmask and night dim
  previewItem.click();
  assert.strictEqual(texLeshy.material.uniforms.USE_GLOWMASK.value, false);
  assert.strictEqual(texLeshy.material.uniforms.NIGHT_DIM.value, 1.0);

  // 4. Turn Night OFF then ON while Preview is OFF -> auto-re-enables Preview
  nightItem.click(); // off
  nightItem.click(); // on
  assert.strictEqual(previewItem.value, true);
  assert.strictEqual(texLeshy.material.uniforms.USE_GLOWMASK.value, true);
  assert.strictEqual(texLeshy.material.uniforms.NIGHT_DIM.value, core.DEFAULT_NIGHT_DIM);

  // 5. Reload action announces loaded glowmask
  reloadItem.click();
  assert.ok(quickMessages.some(m => m.includes('leshy_glowmask.png') && m.includes('256x256')), 'toast reports loaded mask: ' + JSON.stringify(quickMessages));

  // 6. Unload cleans up shaders, uniforms, textures, watchers, listeners, and menu actions
  registeredPlugin.def.onunload();
  assert.strictEqual(texLeshy.material.fragmentShader, BB_524_FRAG);
  assert.strictEqual(texSmith.material.fragmentShader, BB_524_FRAG);
  assert.strictEqual(texLeshy.material.uniforms.GLOWMASK, undefined);
  assert.strictEqual(texLeshy.material.uniforms.USE_GLOWMASK, undefined);
  assert.strictEqual(texLeshy.material.uniforms.NIGHT_DIM, undefined);
  assert.strictEqual(listeners.size, 0);
  assert.strictEqual(deletedActions.length, 3);
  assert.ok(disposed.length >= 2, 'disposes glowmask and dummy textures');
  assert.ok(renders > 0, 'triggers viewport redraws');
});

console.log(`test-geckolib-glowmask: ${passed} passed`);
