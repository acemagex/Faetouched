#!/usr/bin/env node
// PreToolUse hook for the Blockbench benchmark's runs (B-054), for both tools:
//   - Antigravity (Gemini runs): named in the run's .agents/hooks.json; input
//     { toolCall: { name, args }, workspacePaths, ... }, output { decision, reason }
//     with decision "allow" | "auto_approve" | "deny".
//   - Claude Code (Claude runs): named in the run's settings.json (--settings); input
//     { tool_name, tool_input, cwd, ... }, output a PreToolUse permissionDecision
//     ("deny" only; anything not denied is left to --allowedTools).
// setup.ps1 copies it into the bench root.
//
// What a run may do: read files in its own folder; write only under out/; use
// its own Blockbench server's MCP tools (never risky_eval or emulate_clicks, never
// a Blockbench action that opens, saves a project or touches plugins, settings or
// the app), with every path in their arguments absolute and inside the run folder.
// Refused: commands, the web, URLs, other servers, the run's own guard files
// (.agents/, settings.json, mcp.json, tools.log), and paths with ~, %, ".." or
// braces. Every call is logged to <run>/tools.log.
'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');

const MCP_TOOLS = new Set(['call_mcp_tool', 'list_resources', 'read_resource']);
const PLAN_TOOLS = new Set(['update_steps']);
const READ_TOOLS = new Set(['read_file', 'view_file', 'list_dir', 'list_directory', 'grep_search', 'find_by_name', 'view_code_item']);
const FILE_TOOLS = new Set(['write_file', 'edit_file']);
const SERVER_NAME = /^blockbench(_[a-z]+)?$/;
// Blockbench actions a run must not trigger: plugins (code), settings, the app itself.
const BAD_ACTIONS = /plugin|setting|keybind|theme|reload|restart|update|dev_?tools|open|recent|import|load_|risky|eval|script|link|url|quit|exit|close|profile|save_project|save_all|session|about|export|share|upload|timelapse|gif|screenshot|new_window|backup|extrude_texture|reference_image|textures_folder|asset_browser|resource_pack|stitcher|slice_bedrock|reset_layout|fullscreen|pick_screen/i;
// Argument keys that hold paths, whatever their value looks like.
const PATH_KEY = /path|file|dir|folder|target|source|src|dest|uri|location|cwd|pattern|glob|root/i;
// Argument keys that hold text, never paths, whatever the text says: a notes file
// naming out/tailor.png or holding JSON is not a path (the review of 9c582b7).
// The plugin's own path parameters (export_model, import_texture_set, particle tools);
// any other MCP key counts only when its value is location-shaped.
const MCP_PATH_KEY = /^(path|pack_root|destination)$/i;
// A drive, UNC or rooted path, ~ or %, or a URL: file:C:/x and file:/C:/x are file URLs too.
const LOCATION = /^([A-Za-z]:|[\\/]|~|%)|^file:|^[a-z][a-z0-9+.-]+:\/\//i;
// agy's edit_file sends { Path, Target, Replacement } (seen in delegated runs, tools/test-agy.js).
const CONTENT_KEY = /^(content|contents|old_string|new_string|text|code|codecontent|replacementcontent|targetcontent|target|replacement|targetlinterrorids|instruction|instructions|description|query|message|name|label|title)$/i;
// agy file tools name their paths with these keys only; any other key of theirs is
// judged only when its value is location-shaped (and never when it is a content key).
const AGY_PATH_KEY = /^(path|targetfile|absolutepath|directorypath|searchpath|searchdirectory|file|filepath)$/i;

function within(root, p) {
  const rel = path.relative(path.resolve(root), path.resolve(root, p));
  return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel));
}

// The strings to judge as paths, no length limit: every string under a path-like
// key, plus any string elsewhere that can only be a location (a drive or UNC path,
// a rooted path, a URL, ~ or %). Text under a content key is never a path, and a
// name like "arm/left" outside a path key isn't one either.
// content: false for MCP arguments, where a location under any key still counts.
function pathArgs(args, { skip = [], content = true, pathKey = PATH_KEY } = {}) {
  const out = [];
  const walk = (v, key) => {
    if (typeof v === 'string') {
      const s = v.trim(); // from_geo_json trims its argument before reading it
      if ((content && CONTENT_KEY.test(key || '')) || skip.includes(key) || /^data:/i.test(s)) return;
      if (!content && CONTENT_KEY.test(key || '') && !LOCATION.test(s)) return;
      if (pathKey.test(key || '') || LOCATION.test(s)) out.push(s);
    } else if (Array.isArray(v)) v.forEach((x) => walk(x, key));
    else if (v && typeof v === 'object') Object.entries(v).forEach(([k, x]) => walk(x, k));
  };
  walk(args, '');
  return out;
}

// The run's own guard and config files, which no call may change.
function guardFile(root, p) {
  const rel = path.relative(path.resolve(root), path.resolve(root, p)).toLowerCase().split(path.sep).join('/');
  return rel === '.agents' || rel.startsWith('.agents/') || ['tools.log', 'settings.json', 'mcp.json', 'run.json', 'result.json'].includes(rel);
}

// absolute: true for MCP arguments, which Blockbench would resolve against its own
// working directory, not the run folder.
function pathProblem(root, paths, { write = false, absolute = false } = {}) {
  for (const p of paths) {
    if (/^~|%/.test(p)) return `${p}: paths with ~ or % aren't allowed`;
    if (/^file:|^[a-z][a-z0-9+.-]+:\/\//i.test(p)) return `${p}: URLs aren't allowed (a plain path in the run folder only)`;
    if (/(^|[\\/{,])\.\.([\\/},]|$)/.test(p)) return `${p}: ".." isn't allowed in a path`;
    if (/[{}[\]]/.test(p)) return `${p}: braces and brackets aren't allowed in a path`;
    if (absolute && !path.isAbsolute(p)) return `${p}: give the full path inside the run folder`;
    // Resolve once, against the run folder, and judge only the result (a relative
    // write was once resolved against out/ instead, which let "brief.md" through).
    const abs = path.resolve(root, p);
    if (!within(root, abs)) return `${p} is outside this run's folder`;
    if ((write || absolute) && guardFile(root, abs)) return `${p} is the run's own guard or config`;
    if (write && !within(path.join(root, 'out'), abs)) return `${p}: writes go under out/ only`;
  }
  return null;
}

// The server this run may use, from .agents/bench.json (which no call may write).
function runServer(root) {
  try {
    const name = String(JSON.parse(fs.readFileSync(path.join(root, '.agents', 'bench.json'), 'utf8')).server || '');
    return SERVER_NAME.test(name) ? name : null;
  } catch { return null; }
}

// Shared check of one MCP tool call (both tools).
function mcpProblem(root, toolName, mcpArgs) {
  mcpArgs = mcpArgs || {};
  if (/risky_eval/i.test(toolName)) return 'risky_eval is never used in the benchmark';
  // emulate_clicks can click anything in the app (plugin store, settings, recent models),
  // which would get around every check below (the review of bb4d35d).
  if (/emulate_clicks/i.test(toolName)) return 'emulate_clicks is never used in the benchmark';
  // These load or write files named inside other files or derived paths (a texture set's images,
  // a particle pack's folders), which no argument check can see.
  if (/import_texture_set|save_material_config|from_geo_json/i.test(toolName)) return `${toolName.trim()} isn't used in the benchmark`;
  // fill_dialog sends the form as a JSON string: a timelapse's destination folder is a path.
  if (/^\s*fill_dialog\s*$/i.test(toolName)) {
    let values;
    try { values = typeof mcpArgs.values === 'string' ? JSON.parse(mcpArgs.values) : mcpArgs.values; } catch { return 'fill_dialog values must be JSON'; }
    const p = pathProblem(root, pathArgs(values || {}, { content: false }), { write: true, absolute: true });
    if (p) return p;
  }
  if (/^\s*trigger_action\s*$/i.test(toolName)) {
    // Every value under an action-like key, whatever its case (Action, ACTION, id, name).
    const action = Object.entries(mcpArgs || {}).filter(([k]) => /^(action|id|name)$/i.test(k)).map(([, v]) => String(v)).join(' ');
    if (BAD_ACTIONS.test(action)) return `the Blockbench action "${action}" isn't allowed in a benchmark run`;
  }
  // Tools that write files (exports, saves) write only under out/; any other path
  // (create_texture loading out/tailor.png, say) stays inside the run folder.
  const writes = /export|save|write|particle/i.test(toolName); // particle tools write <pack_root>/particles, textures
  return pathProblem(root, pathArgs(mcpArgs || {}, { content: false, pathKey: MCP_PATH_KEY }), { write: writes, absolute: true });
}

// This agy conversation's .system_generated/steps folder, from the hook's artifactDirectoryPath
// (brain/<conversation>, or its scratch/ folder), only if it sits inside agy's brain folder.
function ownStepsDir(input) {
  const art = String((input && input.artifactDirectoryPath) || '').trim();
  if (!art || !path.isAbsolute(art)) return null;
  const brain = path.join(os.homedir(), '.gemini', 'antigravity-cli', 'brain');
  let conv = path.resolve(art);
  if (path.basename(conv).toLowerCase() === 'scratch') conv = path.dirname(conv);
  if (path.dirname(conv).toLowerCase() !== brain.toLowerCase()) return null;
  if (!/^[0-9a-f-]{16,}$/i.test(path.basename(conv))) return null;
  return path.join(conv, '.system_generated', 'steps');
}

// Antigravity: returns [decision, reason].
function decideAgy(input) {
  const call = (input && input.toolCall) || {};
  const name = String(call.name || '');
  const args = call.args || {};
  const root = (input.workspacePaths && input.workspacePaths[0]) || process.cwd();
  const server = runServer(root);
  if (!server) return ['deny', 'no valid server in .agents/bench.json'];

  // agy calls every MCP tool through call_mcp_tool { ServerName, ToolName, Arguments }
  // and lists resources with { ServerName } (seen 2026-11-24).
  if (MCP_TOOLS.has(name)) {
    if (String(args.ServerName || '') !== server) return ['deny', `only this run's server (${server}) may be used`];
    let mcpArgs = args.Arguments;
    if (typeof mcpArgs === 'string') { try { mcpArgs = JSON.parse(mcpArgs); } catch { return ['deny', 'Arguments must be a JSON object']; } }
    const p = mcpProblem(root, String(args.ToolName || ''), mcpArgs);
    if (p) return ['deny', p];
    // auto_approve, not allow: headless agy can't ask for its "mcp" permission and
    // would refuse the call (seen 2026-11-24); tools/agy-guard.js does the same for commands.
    return ['auto_approve', `${server} ${args.ToolName || name}`];
  }
  if (PLAN_TOOLS.has(name)) return ['allow', 'agy planning tool'];
  if (READ_TOOLS.has(name) || FILE_TOOLS.has(name)) {
    const paths = pathArgs(args, { pathKey: AGY_PATH_KEY });
    if (!paths.length) return ['deny', `${name} without a path`];
    // agy reads an MCP tool's schema from ~/.gemini/antigravity-cli/mcp/<server>/<tool>.json first.
    const schemaDir = path.join(os.homedir(), '.gemini', 'antigravity-cli', 'mcp', server);
    if (READ_TOOLS.has(name) && paths.every((p) => path.isAbsolute(p) && within(schemaDir, p))) return ['allow', `reading ${server}'s tool schemas`];
    // agy writes every step's result into (and screenshots as media_N.png beside output.txt)
    // brain/<conversation>/.system_generated/steps/<n>/ and the model reads them back: without
    // this, Gemini runs model blind while Claude runs see every view (2026-11-24). Only this
    // run's own conversation, so no run sees another run's screenshots.
    const steps = ownStepsDir(input);
    if (READ_TOOLS.has(name) && steps && paths.every((p) => path.isAbsolute(p) && within(steps, p))) return ['allow', 'reading its own offloaded MCP results'];
    const p = pathProblem(root, paths, { write: FILE_TOOLS.has(name) });
    if (p) return ['deny', p];
    // Writes need auto_approve too: headless agy refused a write the hook only allowed (2026-11-24).
    return FILE_TOOLS.has(name) ? ['auto_approve', 'write under out/'] : ['allow', 'read inside the run folder'];
  }
  return ['deny', `the tool "${name}" isn't allowed in a benchmark run (Blockbench MCP tools and files in this folder only)`];
}

// Claude Code: returns [decision, reason]; only "deny" is acted on.
function decideClaude(input) {
  const name = String(input.tool_name || '');
  const args = input.tool_input || {};
  const root = input.cwd || process.cwd();
  if (name.startsWith('mcp__blockbench__')) {
    const tool = name.slice('mcp__blockbench__'.length);
    const p = mcpProblem(root, tool, args);
    return p ? ['deny', p] : ['pass', `blockbench ${tool}`];
  }
  if (name.startsWith('mcp__')) return ['deny', 'only the blockbench server may be used'];
  // Loading deferred tool schemas and keeping a task list touch nothing outside.
  if (['ToolSearch', 'TodoWrite', 'TaskCreate', 'TaskUpdate', 'TaskList', 'TaskGet'].includes(name)) return ['pass', name];
  // The plugin's MCP resources (docs and lists, no file reads): agy runs may read them too.
  if (['ListMcpResourcesTool', 'ReadMcpResourceTool'].includes(name)) {
    return String(args.server || 'blockbench') === 'blockbench' ? ['pass', name] : ['deny', 'only the blockbench server may be used'];
  }
  if (['Read', 'Glob', 'Grep', 'Write', 'Edit', 'NotebookEdit'].includes(name)) {
    // Grep's pattern is a regex, not a path (its path and glob keys are checked).
    const paths = pathArgs(args, { skip: name === 'Grep' ? ['pattern'] : [] });
    const p = pathProblem(root, paths, { write: ['Write', 'Edit', 'NotebookEdit'].includes(name) });
    return p ? ['deny', p] : ['pass', `${name} inside the run folder`];
  }
  return ['deny', `the tool "${name}" isn't allowed in a benchmark run`];
}

function decide(input) {
  return input && input.tool_name !== undefined ? decideClaude(input) : decideAgy(input);
}

module.exports = { decide };

if (require.main === module) {
  let raw = '';
  process.stdin.on('data', (d) => { raw += d; });
  process.stdin.on('end', () => {
    let input = null;
    try { input = JSON.parse(raw || 'null'); } catch { /* malformed: deny below */ }
    const claude = !!(input && input.tool_name !== undefined);
    let decision, reason;
    try { [decision, reason] = input ? decide(input) : ['deny', 'no tool call on stdin']; } catch (e) { [decision, reason] = ['deny', `guard error: ${e && e.message}`]; }
    try {
      const root = claude ? (input.cwd || process.cwd()) : ((input && input.workspacePaths && input.workspacePaths[0]) || process.cwd());
      const name = claude ? input.tool_name : ((input && input.toolCall && input.toolCall.name) || '?');
      const argText = JSON.stringify((claude ? input.tool_input : input && input.toolCall && input.toolCall.args) || {}).slice(0, 300);
      const art = claude ? '' : String((input && input.artifactDirectoryPath) || '');
      const line = [new Date().toISOString(), decision, name, reason, argText, art].map((s) => String(s).replace(/[\r\n\t]+/g, ' '));
      fs.appendFileSync(path.join(root, 'tools.log'), `${line.join('\t')}\n`);
    } catch { /* logging must never block the decision */ }
    if (claude) {
      if (decision === 'deny') {
        process.stdout.write(JSON.stringify({ hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: 'deny', permissionDecisionReason: `bench guard: ${reason}` } }));
      }
      return;
    }
    process.stdout.write(JSON.stringify({ decision, reason: `bench guard: ${reason}` }));
  });
}
