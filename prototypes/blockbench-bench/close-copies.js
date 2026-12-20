#!/usr/bin/env node
// Closes every project open in the bench's Blockbench copies, without the save prompt (B-072):
//   node close-copies.js [port ...]      default: 3103 3104 (the two NPC candidate copies)
// Through risky_eval, Blockbench's own ModelProject.close(true), as render-views.js closes its
// tabs. The author's standing say-so (2026-11-25, B-072), for the bench copies only: any port
// outside 3101-3104 is refused, so the author's own Blockbench (3000) is never touched. Run it
// only after each run has saved its files to out/ (npc-compare.js reads those, not the editor).
// Then a handshake must show the empty window's 17 tools, or the script exits 1.
'use strict';

const ports = (process.argv.slice(2).length ? process.argv.slice(2) : ['3103', '3104']).map(Number);
const bad = ports.filter((p) => !(p >= 3101 && p <= 3104));
if (bad.length) { console.error(`refused: only the bench copies' ports 3101-3104, not ${bad.join(', ')}`); process.exit(2); }

// The say-so covers projects a finished run left open, never a live run's: refuse a port that any
// run started and hasn't finished (the started/finished test run.ps1 and npc-setup.ps1 use: a
// stderr log without its result file, for the first attempt or a resume).
const fs = require('fs');
const path = require('path');
const runsRoot = path.join(require('os').homedir(), 'blockbench-bench', 'runs');
const BOM = new RegExp('^' + String.fromCharCode(0xfeff));
const live = [];
for (const id of fs.existsSync(runsRoot) ? fs.readdirSync(runsRoot) : []) {
  const dir = path.join(runsRoot, id);
  const has = (f) => fs.existsSync(path.join(dir, f));
  if (!has('run.json')) continue;
  let port;
  try { port = JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8').replace(BOM, '')).port; } catch { continue; }
  const firstLive = has('stderr.log') && !has('result.json') && !has('result-resume.json');
  const resumeLive = has('stderr-resume.log') && !has('result-resume.json');
  if ((firstLive || resumeLive) && ports.includes(Number(port))) live.push(`${id} (port ${port})`);
}
if (live.length) { console.error(`refused: a run is still going (or stopped without a result) on ${live.join(', ')}; close only after it finishes`); process.exit(3); }

async function rpc(port, session, body) {
  const headers = { 'content-type': 'application/json', accept: 'application/json, text/event-stream' };
  if (session) headers['mcp-session-id'] = session;
  const res = await fetch(`http://localhost:${port}/bb-mcp`, { method: 'POST', headers, body: JSON.stringify(body) });
  const text = await res.text();
  const data = text.includes('data:') ? text.split('\n').filter((l) => l.startsWith('data:')).pop().slice(5) : text;
  return { session: res.headers.get('mcp-session-id') || session, json: data ? JSON.parse(data) : null };
}
async function open(port) {
  const init = await rpc(port, null, { jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'bench-close', version: '0' } } });
  await rpc(port, init.session, { jsonrpc: '2.0', method: 'notifications/initialized' });
  return init.session;
}
async function toolCount(port) {
  const s = await open(port);
  const r = await rpc(port, s, { jsonrpc: '2.0', id: 2, method: 'tools/list' });
  return (r.json.result.tools || []).length;
}

(async () => {
  let failed = 0;
  for (const port of ports) {
    try {
      const s = await open(port);
      const code = '(() => { const all = ModelProject.all.slice(); const names = all.map((p) => p.name || "(unnamed)"); all.forEach((p) => p.close(true)); return JSON.stringify({ closed: names, left: ModelProject.all.length }); })()';
      const r = await rpc(port, s, { jsonrpc: '2.0', id: 3, method: 'tools/call', params: { name: 'risky_eval', arguments: { code } } });
      if (r.json.error || r.json.result.isError) throw new Error(JSON.stringify(r.json.error || r.json.result.content));
      const text = (r.json.result.content || []).filter((c) => c.type === 'text').map((c) => c.text).join('');
      // The tool list refreshes a moment after the last project closes.
      let n = 0;
      for (let i = 0; i < 10; i++) { n = await toolCount(port); if (n <= 17) break; await new Promise((ok) => setTimeout(ok, 500)); }
      console.log(`${port}: ${text}; now ${n} tools${n > 17 ? ' (NOT empty)' : ''}`);
      if (n > 17) failed++;
    } catch (e) {
      failed++;
      console.log(`${port}: FAILED ${e.message}`);
    }
  }
  process.exit(failed ? 1 : 0);
})();
