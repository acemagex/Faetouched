#!/usr/bin/env node
// MCP handshake against benchmark Blockbench copies (B-054):
//   node handshake.js 3101 3102 ...
// For each port: initialize, then tools/list; prints the server name and tool count.
'use strict';

async function rpc(port, session, body) {
  const headers = { 'content-type': 'application/json', accept: 'application/json, text/event-stream' };
  if (session) headers['mcp-session-id'] = session;
  const res = await fetch(`http://localhost:${port}/bb-mcp`, { method: 'POST', headers, body: JSON.stringify(body) });
  const text = await res.text();
  // Streamable HTTP may answer as SSE: take the last data: line.
  const data = text.includes('data:') ? text.split('\n').filter((l) => l.startsWith('data:')).pop().slice(5) : text;
  return { session: res.headers.get('mcp-session-id') || session, status: res.status, json: data ? JSON.parse(data) : null };
}

(async () => {
  const ports = process.argv.slice(2);
  if (!ports.length) { console.error('usage: node handshake.js <port> [port...]'); process.exit(2); }
  let failed = 0;
  for (const port of ports) {
    try {
      const init = await rpc(port, null, { jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'bench-handshake', version: '0' } } });
      const info = init.json && init.json.result && init.json.result.serverInfo;
      await rpc(port, init.session, { jsonrpc: '2.0', method: 'notifications/initialized' });
      const list = await rpc(port, init.session, { jsonrpc: '2.0', id: 2, method: 'tools/list' });
      const tools = (list.json && list.json.result && list.json.result.tools) || [];
      console.log(`${port}: ${info ? `${info.name} ${info.version}` : 'no serverInfo'}, session ${init.session ? 'yes' : 'no'}, ${tools.length} tools`);
      if (!info || !tools.length) failed++;
    } catch (e) {
      console.log(`${port}: FAILED ${e.message}`);
      failed++;
    }
  }
  process.exit(failed ? 1 : 0);
})();
