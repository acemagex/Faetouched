#!/usr/bin/env node
// Follows a benchmark run's own words live (B-054): its thinking, its messages and its
// tool calls. Gemini runs: agy's live transcript at ~/.gemini/antigravity-cli/brain/
// <conversation>/.system_generated/logs/transcript_full.jsonl, the conversation found from
// the run's tools.log (the guard logs agy's artifact path). Claude runs: the run's own
// transcript.jsonl (Claude Code's stream-json, written by run.ps1).
//   node watch-thinking.js neon-high-1          Ctrl+C stops watching; the run carries on.
//   node watch-thinking.js neon                 follows the newest neon run, switching as rounds go
//                                               (slots: neon, carbon, opus, fable)
//   node watch-thinking.js neon-high-1 --all    also prints each tool result's first line
'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');
const { StringDecoder } = require('string_decoder');

const arg = process.argv[2];
const showResults = process.argv.includes('--all');
if (!arg) { console.error('usage: node watch-thinking.js <run id | slot> [--all]   (slot: neon, carbon, opus, fable: follows its newest run)'); process.exit(2); }
const runsRoot = path.join(os.homedir(), 'blockbench-bench', 'runs');
// A slot name (no "-") follows that slot's newest run, by its tools.log's time.
function latestRun() {
  if (arg.includes('-')) return arg;
  let dirs;
  try { dirs = fs.readdirSync(runsRoot); } catch { return null; }
  const cands = dirs.filter((d) => d.startsWith(`${arg}-`) && !d.startsWith('smoke'))
    .map((d) => { try { return [d, fs.statSync(path.join(runsRoot, d, 'tools.log')).mtimeMs]; } catch { return null; } }).filter(Boolean);
  cands.sort((a, b) => b[1] - a[1]);
  return cands.length ? cands[0][0] : null;
}
let id = latestRun();
let runDir = id ? path.join(runsRoot, id) : null;
const C = { y: '\x1b[33m', g: '\x1b[32m', w: '\x1b[97m', d: '\x1b[90m', c: '\x1b[36m', r: '\x1b[31m', x: '\x1b[0m' };

function conversation() {
  if (!runDir) return null;
  try {
    const lines = fs.readFileSync(path.join(runDir, 'tools.log'), 'utf8').trim().split('\n');
    const art = lines.map((l) => l.split('\t')[5]).filter(Boolean).pop();
    return art ? path.basename(art.trim()) : null;
  } catch { return null; }
}
const time = (s) => { const d = new Date(s); return isNaN(d) ? '        ' : d.toLocaleTimeString('en-GB'); };
const one = (s, n) => String(s).replace(/\s+/g, ' ').trim().slice(0, n);

// Claude Code's stream-json (a Claude run's transcript.jsonl): assistant messages hold
// thinking, text and tool_use blocks; user messages hold tool results.
// assistant and user events carry a timestamp; system, rate-limit and result events don't,
// so the result line takes the last time seen (blank if none) plus the run's duration.
let lastTs = null;
function showClaude(e) {
  if (e.timestamp) lastTs = e.timestamp;
  const t = e.timestamp ? time(e.timestamp) : (lastTs ? time(lastTs) : '        ');
  if (e.type === 'result') {
    const s = e.duration_ms ? Math.round(e.duration_ms / 1000) : null;
    const dur = s === null ? '' : s < 120 ? ` after ${s} s` : ` after ${Math.round(s / 60)} min`;
    console.log(`${C.c}${t}  run ended: ${e.subtype || ''}${e.is_error ? ' (error)' : ''}${dur}${C.x}`);
    return;
  }
  const blocks = (e.message && Array.isArray(e.message.content)) ? e.message.content : [];
  if (e.type === 'assistant') {
    for (const b of blocks) {
      // Claude Code's stream-json sends thinking blocks with their text left empty (only a
      // signature), so all a viewer can show is that the model thought at this point.
      if (b.type === 'thinking') console.log(`${C.y}${t}  thinking: ${String(b.thinking || '').trim() || '(thought here; Claude Code does not pass the text on)'}${C.x}`);
      else if (b.type === 'redacted_thinking') console.log(`${C.y}${t}  thinking: (redacted)${C.x}`);
      else if (b.type === 'text' && String(b.text || '').trim()) console.log(`${C.w}${t}  says: ${String(b.text).trim()}${C.x}`);
      else if (b.type === 'tool_use') console.log(`${C.g}${t}  -> ${String(b.name || '?').replace(/^mcp__blockbench__/, '')}${C.x}`);
    }
    return;
  }
  if (e.type === 'user') {
    for (const b of blocks) {
      if (b.type !== 'tool_result') continue;
      const body = Array.isArray(b.content) ? b.content.map((c) => c.text || (c.type === 'image' ? '[image]' : '')).join(' ') : String(b.content || '');
      if (b.is_error) console.log(`${C.r}${t}  error: ${one(body, 200)}${C.x}`);
      else if (showResults) console.log(`${C.d}${t}     ${one(body, 140)}${C.x}`);
    }
  }
}

function show(e) {
  if (mode === 'claude') return showClaude(e);
  const t = time(e.created_at);
  if (e.thinking) console.log(`${C.y}${t}  thinking: ${String(e.thinking).trim()}${C.x}`);
  // A model turn is a PLANNER_RESPONSE: thinking, tool calls, and (in the last one) the
  // final report as content with neither (seen in three real transcripts).
  if (e.type === 'PLANNER_RESPONSE' || e.tool_calls || e.thinking !== undefined) {
    if (e.content && String(e.content).trim()) console.log(`${C.w}${t}  says: ${String(e.content).trim()}${C.x}`);
    for (const tc of [].concat(e.tool_calls || [])) {
      const name = tc.name || tc.tool_name || (tc.function && tc.function.name) || '?';
      const args = tc.args || tc.arguments || (tc.function && tc.function.arguments) || {};
      const inner = name === 'call_mcp_tool' ? (args.ToolName || (typeof args === 'string' ? one(args, 60) : '')) : '';
      console.log(`${C.g}${t}  -> ${name}${inner ? ` ${inner}` : ''}${C.x}`);
    }
    return;
  }
  if (e.error) { console.log(`${C.r}${t}  error: ${one(e.error, 200)}${C.x}`); return; }
  if (showResults && e.content) {
    const body = String(e.content).replace(/^(Created At|Completed At):.*$/gm, '').trim();
    console.log(`${C.d}${t}     ${one(body, 140)}${C.x}`);
  }
}

console.log(`${C.c}Watching ${arg.includes('-') ? arg : `the newest ${arg} run`}'s thinking. Ctrl+C stops watching; the run carries on.${C.x}`);
let file = null, offset = 0, rest = '', tick = 0, decoder = new StringDecoder('utf8'), mode = 'agy';
setInterval(() => {
  // In slot mode, switch to a newer run when one starts (checked every 10 s).
  if (!arg.includes('-') && tick++ % 10 === 0) {
    const now = latestRun();
    if (now && now !== id) {
      id = now; runDir = path.join(runsRoot, id); file = null; offset = 0; rest = ''; decoder = new StringDecoder('utf8'); lastTs = null;
      console.log(`${C.c}==== now watching ${id} ====${C.x}`);
    }
  }
  if (!file && runDir) {
    // A Claude run writes its stream-json transcript into its own folder (run.ps1).
    let meta = {};
    try { meta = JSON.parse(fs.readFileSync(path.join(runDir, 'run.json'), 'utf8')); } catch { /* not ready */ }
    if (meta.tool === 'claude') {
      if (!fs.existsSync(path.join(runDir, 'transcript.jsonl'))) return;
      mode = 'claude'; file = path.join(runDir, 'transcript.jsonl');
      console.log(`${C.d}Claude transcript ${file}${C.x}`);
    } else mode = 'agy';
  }
  if (!file) {
    const conv = conversation();
    if (!conv) return;
    file = path.join(os.homedir(), '.gemini', 'antigravity-cli', 'brain', conv, '.system_generated', 'logs', 'transcript_full.jsonl');
    console.log(`${C.d}conversation ${conv}${C.x}`);
  }
  let size;
  try { size = fs.statSync(file).size; } catch { return; }
  if (size < offset) { offset = 0; rest = ''; decoder = new StringDecoder('utf8'); }
  if (size === offset) return;
  const buf = Buffer.alloc(size - offset);
  try {
    const fd = fs.openSync(file, 'r');
    try { fs.readSync(fd, buf, 0, buf.length, offset); } finally { fs.closeSync(fd); }
  } catch { return; } // the file went away between the size check and the read: try next tick
  offset = size;
  // The decoder keeps a character split across two reads whole (é, emoji).
  const text = rest + decoder.write(buf);
  const lines = text.split('\n');
  rest = lines.pop();
  for (const l of lines) { if (!l.trim()) continue; try { show(JSON.parse(l)); } catch { /* partial line */ } }
}, 1000);
