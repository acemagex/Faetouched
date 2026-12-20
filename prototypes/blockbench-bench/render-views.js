#!/usr/bin/env node
// Renders standard views of finished benchmark models (B-054) through a Blockbench copy's
// MCP server, for the author's side-by-side comparison.
//   node render-views.js <port> [run id ...]     no ids: every run with out/tailor.bbmodel
// For each run it opens out/tailor.bbmodel in that copy as a new tab (risky_eval: this is
// the bench operator, not a run), renders front, back, side and three-quarter views in an
// offscreen view, saves them to %USERPROFILE%\blockbench-bench\renders\<id>-<view>.png, and
// closes the tab again. Projects already open in the copy are left alone, and a model whose
// file is already open there is refused (Blockbench would reuse that tab). Use a copy no run
// is using.
'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');

const bench = path.join(os.homedir(), 'blockbench-bench');
const runsRoot = path.join(bench, 'runs');
const outDir = path.join(bench, 'renders');
const SIZE = 640;
// The same cameras for every model, so heights compare: it stands on the origin and the
// entity front faces north (-Z). At orthographic zoom 0.3 a model about 55 px tall fills the
// 640-pixel frame (zoom 1 shows only the chest), checked on opus-high-1.
const VIEWS = [
  { name: 'front', position: [0, 23, -80], target: [0, 23, 0], projection: 'orthographic', zoom: 0.3 },
  { name: 'back', position: [0, 23, 80], target: [0, 23, 0], projection: 'orthographic', zoom: 0.3 },
  { name: 'side', position: [80, 23, 0], target: [0, 23, 0], projection: 'orthographic', zoom: 0.3 },
  { name: 'three_quarter', position: [-40, 38, -48], target: [0, 22, 0], projection: 'perspective', zoom: 1, fov: 45 },
];
// Closes every tab this script opened (tagged bench_render), including ones a failed run left.
const CLOSE_OURS = '(() => { const ours = ModelProject.all.filter((x) => x.bench_render); ours.forEach((p) => p.close(true)); return ours.length; })()';

async function rpc(port, session, body) {
  const headers = { 'content-type': 'application/json', accept: 'application/json, text/event-stream' };
  if (session) headers['mcp-session-id'] = session;
  const res = await fetch(`http://localhost:${port}/bb-mcp`, { method: 'POST', headers, body: JSON.stringify(body) });
  const text = await res.text();
  const data = text.includes('data:') ? text.split('\n').filter((l) => l.startsWith('data:')).pop().slice(5) : text;
  return { session: res.headers.get('mcp-session-id') || session, json: data ? JSON.parse(data) : null };
}
let session = null, nextId = 10;
async function call(port, name, args) {
  const r = await rpc(port, session, { jsonrpc: '2.0', id: nextId++, method: 'tools/call', params: { name, arguments: args } });
  if (r.json.error) throw new Error(`${name}: ${JSON.stringify(r.json.error)}`);
  const content = r.json.result.content || [];
  if (r.json.result.isError) throw new Error(`${name}: ${content.map((c) => c.text || '').join(' ')}`);
  return content;
}
const textOf = (content) => content.filter((c) => c.type === 'text').map((c) => c.text).join('\n');
async function evalJs(port, code) {
  const t = textOf(await call(port, 'risky_eval', { code }));
  try { return JSON.parse(t); } catch { return t; }
}

(async () => {
  const [port, ...want] = process.argv.slice(2);
  if (!port) { console.error('usage: node render-views.js <port> [run id ...]'); process.exit(2); }
  // NPC candidate runs (B-072) name their subject in run.json; benchmark runs are the Tailor.
  const subjectOf = (id) => {
    try { return JSON.parse(fs.readFileSync(path.join(runsRoot, id, 'run.json'), 'utf8').replace(new RegExp('^' + String.fromCharCode(0xFEFF)), '')).subject || 'tailor'; } catch { return 'tailor'; }
  };
  const modelOf = (id) => path.join(runsRoot, id, 'out', `${subjectOf(id)}.bbmodel`);
  const ids = want.length ? want : fs.readdirSync(runsRoot)
    .filter((d) => !d.startsWith('smoke') && fs.existsSync(modelOf(d))).sort();
  fs.mkdirSync(outDir, { recursive: true });
  const init = await rpc(port, null, { jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'bench-render', version: '0' } } });
  session = init.session;
  await rpc(port, session, { jsonrpc: '2.0', method: 'notifications/initialized' });
  console.log(`closed ${await evalJs(port, CLOSE_OURS)} tab(s) left by an earlier render`);
  let failed = 0;
  for (const id of ids) {
    const file = modelOf(id);
    try {
      // Open the model as a new tab and tag it, so only this tab is closed afterwards.
      // loadModelFile switches to a tab that already holds the same file instead of opening
      // a new one (Blockbench's app.asar), and that tab may hold unsaved work: refuse then,
      // and check a new tab really opened before tagging it.
      const opened = await evalJs(port, `(() => {
        const p = ${JSON.stringify(file)};
        const same = (x) => !!x && x.toLowerCase().replace(/\\\\/g, '/') === p.toLowerCase().replace(/\\\\/g, '/');
        if (ModelProject.all.some((m) => same(m.save_path) || same(m.export_path))) return { refused: 'this model is already open in the copy: close its tab, or render in another copy' };
        const before = Project;
        loadModelFile({ path: p, content: require('fs').readFileSync(p, 'utf8') });
        if (!Project || Project === before) return { refused: 'no new tab opened' };
        Project.bench_render = ${JSON.stringify(id)};
        return { name: Project.name, cubes: Cube.all.length, textures: Texture.all.map((t) => t.error ? 'ERROR ' + t.path : t.name) };
      })()`);
      if (opened && opened.refused) throw new Error(`not opened: ${opened.refused}`);
      console.log(`${id}: opened ${JSON.stringify(opened)}`);
      const view = `bench_${id.replace(/[^a-z0-9]/gi, '_')}`;
      await call(port, 'create_offscreen_view', { id: view, width: SIZE, height: SIZE, antialias: false, copy_view: 'none' });
      for (const v of VIEWS) {
        const cam = { view, position: v.position, target: v.target, projection: v.projection, zoom: v.zoom, max_size: SIZE, format: 'png' };
        if (v.fov) cam.fov = v.fov;
        const content = await call(port, 'set_camera_angle', cam);
        const img = content.find((c) => c.type === 'image');
        if (!img) throw new Error(`no image for ${v.name}`);
        fs.writeFileSync(path.join(outDir, `${id}-${v.name}.png`), Buffer.from(img.data, 'base64'));
      }
      // delete_offscreen_view reports "onContextMenu is not defined" in plugin 1.10.1 (2026-11-24),
      // but its finally block still frees the view (the plugin allows 4; 13 renders ran in one go).
      try { await call(port, 'delete_offscreen_view', { view }); } catch { /* error reported, view freed */ }
      console.log(`${id}: 4 views saved`);
    } catch (e) {
      failed++;
      console.log(`${id}: FAILED ${e.message}`);
    }
    await evalJs(port, CLOSE_OURS);
  }
  console.log(`${ids.length - failed} of ${ids.length} rendered into ${outDir}`);
  process.exit(failed ? 1 : 0);
})().catch((e) => { console.error('FAILED', e.message); process.exit(1); });
