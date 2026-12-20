#!/usr/bin/env node
'use strict';
// Calls the Cascadeur bridge (cascadeur-mcp-plus) from the command line, for an agent that has no such MCP tools (B-224).
//
//   node tools/cascadeur.js <tool> [<arguments as JSON>]       one call:  scene '{"action":"list"}'
//   node tools/cascadeur.js <tool> --in <file.json>            its arguments from a file
//   node tools/cascadeur.js py <script.py> [<ARGS as JSON>]    runs a script inside Cascadeur; it reads the JSON as ARGS
//   node tools/cascadeur.js physics-done [<from byte>]         whether AutoPhysics has finished since that point of Cascadeur's log
//   node tools/cascadeur.js mark                               the log's size now, for physics-done
//   --timeout <s>    how long to wait for the answer (120)
//   --image <file>   where to write a picture the call returns
//
// It starts the bridge's own stdio proxy, says what an MCP client says, prints the answer and stops the proxy again. The
// bridge itself lives in Cascadeur and goes on running. Cascadeur must be open, with Scripts > MCP > Start script server.
// The tools and their arguments: tools_manifest.json beside the proxy. The method and its traps: knowledge/guides/cascadeur/index.md.
// Exit 1: the call failed, or a script raised. Exit 2: wrong use, or no bridge.

const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');

const LOCAL = process.env.LOCALAPPDATA || '';
const PROXY = process.env.CASCADEUR_PROXY || path.join(LOCAL, 'Programs', 'cascadeur-mcp-plus', 'proxy.py');
const PYTHON = process.env.CASCADEUR_PYTHON || path.join(LOCAL, 'Programs', 'Python', 'Python312', 'python.exe');
const LOG = path.join(LOCAL, 'Nekki Limited', 'Cascadeur', 'logs', 'cascadeur_log.log');
const DONE = 'Autophysics core finished'; // the last line of a whole solve; snapping sooner drops the secondary motion

// One call. Gives the tool's result ({ content, isError }); throws when the bridge cannot be reached.
function call(tool, args, seconds = 120) {
  return new Promise((resolve, reject) => {
    const child = spawn(PYTHON, ['-I', PROXY], { stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true });
    let out = '', err = '', over = false;
    const end = (fn, value) => {
      if (over) return;
      over = true;
      clearTimeout(clock);
      child.kill();
      fn(value);
    };
    const clock = setTimeout(() => end(reject, new Error(`no answer in ${seconds} s. The call may still be running in Cascadeur: look before sending it again`)), seconds * 1000);
    const send = (m) => child.stdin.write(JSON.stringify({ jsonrpc: '2.0', ...m }) + '\n');
    child.on('error', (e) => end(reject, new Error(`${PYTHON}: ${e.message}`)));
    child.on('close', () => end(reject, new Error(`the proxy stopped: ${err.trim()}`)));
    child.stdin.on('error', () => {}); // 'close' says why
    child.stderr.on('data', (d) => { err += d; });
    child.stdout.setEncoding('utf8');
    child.stdout.on('data', (d) => {
      out += d;
      for (let i; (i = out.indexOf('\n')) >= 0; out = out.slice(i + 1)) {
        const line = out.slice(0, i).trim();
        if (!line) continue;
        const m = JSON.parse(line);
        if (m.id === 1) {
          send({ method: 'notifications/initialized' });
          send({ id: 2, method: 'tools/call', params: { name: tool, arguments: args } });
        } else if (m.id === 2) end(m.error ? reject : resolve, m.error ? new Error(m.error.message) : m.result);
      }
    });
    send({ id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'faetouched-cascadeur', version: '1' } } });
  });
}

// A script with its arguments in front. The code goes in as text, so __file__ is set for it.
function scriptCode(file, args) {
  const full = path.resolve(file).replace(/\\/g, '/');
  return `import json\nARGS = json.loads(${JSON.stringify(JSON.stringify(args))})\n__file__ = ${JSON.stringify(full)}\n`
    + `exec(compile(open(__file__, encoding="utf-8").read(), __file__, "exec"), globals())\nresult = globals().get("result")\n`;
}

// Whether a solve ended in this piece of the log.
const solved = (text) => text.includes(DONE);

function logFrom(at) {
  const size = fs.statSync(LOG).size, from = at <= size ? at : 0; // a new log when Cascadeur was restarted
  const fd = fs.openSync(LOG, 'r'), buf = Buffer.alloc(size - from);
  fs.readSync(fd, buf, 0, buf.length, from);
  fs.closeSync(fd);
  return buf.toString('utf8');
}

async function main(argv) {
  const opt = (name) => { const i = argv.indexOf(name); return i < 0 ? null : argv.splice(i, 2)[1]; };
  const seconds = Number(opt('--timeout') || 120), image = opt('--image'), file = opt('--in');
  let [tool, given] = argv;
  if (!tool || !(seconds > 0)) { console.error('usage: node tools/cascadeur.js <tool> [<arguments as JSON>]: see the head of the file'); return 2; }
  if (tool === 'mark') { console.log(fs.statSync(LOG).size); return 0; }
  if (tool === 'physics-done') { const ok = solved(logFrom(Number(given || 0))); console.log(ok ? 'finished' : 'not finished'); return ok ? 0 : 1; }
  let args;
  try {
    if (tool === 'py') {
      if (!given) throw new Error('name a script');
      args = { code: scriptCode(given, JSON.parse(argv[2] || '{}')), timeout: Math.max(5, seconds - 10) };
      fs.accessSync(given);
      tool = 'run_python';
    } else args = JSON.parse(file ? fs.readFileSync(file, 'utf8') : given || '{}');
  } catch (e) { console.error(e.message); return 2; }
  let r;
  try { r = await call(tool, args, seconds); } catch (e) { console.error(e.message); return 2; }
  for (const c of r.content || []) {
    if (c.type === 'text') console.log(c.text);
    else if (c.type === 'image' && image) { fs.writeFileSync(image, Buffer.from(c.data, 'base64')); console.log(`picture: ${image}`); } else console.log(`[${c.type}: give --image <file> to keep it]`);
  }
  return r.isError ? 1 : 0;
}

if (require.main === module) main(process.argv.slice(2)).then((code) => { process.exitCode = code; });
module.exports = { call, scriptCode, solved };
