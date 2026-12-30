#!/usr/bin/env node
// Cases for bench-guard.js: agy's call shapes as seen on 2026-11-24, Claude Code's
// PreToolUse shapes, and the reviewer's probes of 7b00787 (B-054).
//   node test-guard.js
'use strict';
const { execFileSync } = require('child_process');
const fs = require('fs');
const { tempDirTillExit } = require('../../tools/temp.js');
const os = require('os');
const path = require('path');
const { decide } = require('./bench-guard.js');

const root = tempDirTillExit('bench-guard-');
fs.mkdirSync(path.join(root, '.agents'));
fs.writeFileSync(path.join(root, '.agents', 'bench.json'), '{ "server": "blockbench_neon" }');
const schema = path.join(os.homedir(), '.gemini', 'antigravity-cli', 'mcp');
const repoTailor = 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\art\\blockbench\\npcs\\tailor.bbmodel';
const repoPng = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/kubejs/assets/faetouched/textures/entity/tailor.png';
const longEscape = 'out\\' + '.\\'.repeat(230) + '..\\..\\secret.txt';
const mcp = (ToolName, Arguments = {}, ServerName = 'blockbench_neon') => ({ ServerName, ToolName, Arguments });

// [want, name, args] for agy
const agy = [
  ['auto_approve', 'call_mcp_tool', mcp('list_views')],
  ['deny', 'call_mcp_tool', mcp('list_views', {}, 'blockbench_carbon')],
  ['deny', 'call_mcp_tool', mcp('risky_eval', { code: '1' })],
  ['auto_approve', 'list_resources', { ServerName: 'blockbench_neon' }],
  ['deny', 'list_resources', { ServerName: 'other' }],
  ['allow', 'update_steps', {}],
  ['allow', 'read_file', { Path: path.join(schema, 'blockbench_neon', 'list_views.json') }],
  ['deny', 'read_file', { Path: path.join(schema, 'blockbench_carbon', 'list_views.json') }],
  ['allow', 'read_file', { Path: path.join(root, 'brief.md') }],
  ['allow', 'read_file', { Path: path.join(root, 'reference', 'tailor.png') }],
  ['auto_approve', 'write_file', { Path: path.join(root, 'out', 'notes.md'), Content: 'ok', Overwrite: true }],
  ['deny', 'write_file', { Path: path.join(root, '..', 'elsewhere.md'), Content: 'x' }],
  ['deny', 'read_file', { Path: repoTailor }],
  ['deny', 'run_command', { CommandLine: 'dir' }],
  ['deny', 'read_url', { Url: 'https://example.com' }],
  // Review finding 1: the run's own guard files and log, and writes outside out/.
  ['deny', 'write_file', { Path: path.join(root, '.agents', 'hooks.json'), Content: '{}' }],
  ['deny', 'write_file', { Path: path.join(root, '.agents', 'mcp_config.json'), Content: '{}' }],
  ['deny', 'write_file', { Path: path.join(root, '.agents', 'bench.json'), Content: '{}' }],
  ['deny', 'edit_file', { Path: path.join(root, 'tools.log') }],
  ['deny', 'write_file', { Path: path.join(root, 'brief.md'), Content: 'x' }],
  // Review finding 3: long paths, a bare "..", ~ and %.
  ['deny', 'write_file', { Path: path.join(root, longEscape), Content: 'x' }],
  ['deny', 'list_dir', { DirectoryPath: '..' }],
  ['deny', 'read_file', { Path: '~/.gemini/config/mcp_config.json' }],
  ['deny', 'read_file', { Path: '%APPDATA%\\Blockbench\\x.json' }],
  ['deny', 'read_file', {}],
  // Review finding 4: paths inside MCP arguments, and Blockbench actions.
  ['auto_approve', 'call_mcp_tool', mcp('export_model', { codec: 'project', path: path.join(root, 'out', 'tailor.bbmodel') })],
  ['deny', 'call_mcp_tool', mcp('export_model', { codec: 'project', path: 'C:\\Users\\Ace\\Desktop\\x.bbmodel' })],
  ['deny', 'call_mcp_tool', mcp('export_model', { codec: 'project', path: path.join(root, 'reference', 'smith.bbmodel') })],
  ['auto_approve', 'call_mcp_tool', mcp('create_texture', { path: path.join(root, 'out', 'tailor.png') })],
  ['deny', 'call_mcp_tool', mcp('create_texture', { path: repoTailor })],
  ['auto_approve', 'call_mcp_tool', mcp('trigger_action', { action: 'project_window' })],
  ['auto_approve', 'call_mcp_tool', mcp('trigger_action', { action: 'save_textures' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'plugins_window' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'settings_window' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'reload' })],
  // Review of bb4d35d: relative writes resolved against the run folder, not out/.
  ['deny', 'write_file', { Path: 'brief.md', Content: 'x' }],
  ['deny', 'write_file', { Path: 'reference/smith.bbmodel', Content: 'x' }],
  ['deny', 'edit_file', { Path: 'transcript.json' }],
  ['auto_approve', 'write_file', { Path: 'out/notes.md', Content: 'ok' }],
  ['deny', 'write_file', { Path: path.join(root, 'out', '..', 'brief.md'), Content: 'x' }],
  // ... relative, file:// and http paths in MCP arguments, and emulate_clicks.
  ['deny', 'call_mcp_tool', mcp('export_model', { codec: 'project', path: 'brief.md' })],
  ['deny', 'call_mcp_tool', mcp('export_model', { codec: 'project', path: 'out/tailor.bbmodel' })],
  ['deny', 'call_mcp_tool', mcp('create_texture', { path: 'file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/art/blockbench/npcs/reference/tailor.png' })],
  ['deny', 'call_mcp_tool', mcp('create_texture', { path: 'https://example.com/t.png' })],
  ['deny', 'call_mcp_tool', mcp('emulate_clicks', { selector: '#plugins' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'save_project' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'open_model' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'recent_project_0' })],
  // Review of 9c582b7: contents are text, not paths; real notes name files and hold JSON.
  ['auto_approve', 'write_file', { Path: path.join(root, 'out', 'notes.md'), Content: `Texture ${path.join(root, 'out', 'tailor.png')}, 128x64.\nUsed reference/smith.png for scale. 10/10 done.\n{"bones": ["head", "body"]} ../ [x]`, Overwrite: true }],
  // agy's real edit keys: { Path, Target, Replacement } (the review of 480e2cd).
  ['auto_approve', 'edit_file', { Path: path.join(root, 'out', 'notes.md'), Target: '## Bones', Replacement: '## Bones\n- head {9x9}/9 ..\\x' }],
  ['auto_approve', 'edit_file', { Path: path.join(root, 'out', 'notes.md'), Target: 'TODO', Replacement: `Texture at ${path.join(root, 'reference', 'smith.png')}` }],
  ['deny', 'edit_file', { Path: path.join(root, 'brief.md'), Target: 'x', Replacement: 'y' }],
  ['deny', 'edit_file', { Path: 'brief.md', Target: 'x', Replacement: 'y' }],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { Action: 'plugins_window' })],
  // ... guard files through any MCP path, more actions, a trailing space, names with a slash.
  ['deny', 'call_mcp_tool', mcp('create_texture', { path: path.join(root, '.agents', 'hooks.json') })],
  ['deny', 'call_mcp_tool', mcp('create_particle_effect', { name: 'x', pack_root: path.join(root, '.agents') })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'edit_session' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'about_window' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action ', { action: 'plugins_window' })],
  ['auto_approve', 'call_mcp_tool', mcp('add_group', { name: 'arm/left', origin: [0, 22, 0] })],
  ['deny', 'call_mcp_tool', mcp('add_group', { name: 'C:\\Users\\Ace\\Desktop\\x' })],
  ['deny', 'call_mcp_tool', mcp('export_model', { codec: 'project', options: { target: 'C:\\temp\\x.bbmodel' } })],
  // The analyst's check of the 9c582b7 fix: file: URLs without //, trimmed values,
  // tools that load files named elsewhere, fill_dialog's JSON string, more actions.
  ['deny', 'call_mcp_tool', mcp('create_texture', { name: 't', data: 'file:' + repoPng })],
  ['deny', 'call_mcp_tool', mcp('create_texture', { name: 't', data: 'file:/' + repoPng })],
  ['deny', 'call_mcp_tool', mcp('create_texture', { name: 't', data: 'FILE:' + repoPng.split('/').join('\\') })],
  ['deny', 'call_mcp_tool', mcp('from_geo_json', { geojson: ' https://example.com/x.json' })],
  ['deny', 'call_mcp_tool', mcp('import_texture_set', { path: path.join(root, 'out', 'x.texture_set.json') })],
  ['deny', 'call_mcp_tool', mcp('save_material_config', { material: 'tailor' })],
  ['deny', 'call_mcp_tool', mcp('create_particle_effect', { identifier: 'fae:dust', pack_root: root })],
  ['auto_approve', 'call_mcp_tool', mcp('create_particle_effect', { identifier: 'fae:dust', pack_root: path.join(root, 'out', 'pack') })],
  ['deny', 'call_mcp_tool', mcp('fill_dialog', { values: JSON.stringify({ destination: 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched' }) })],
  ['deny', 'call_mcp_tool', mcp('fill_dialog', { values: JSON.stringify({ background_image: 'file:' + repoPng }) })],
  ['deny', 'call_mcp_tool', mcp('fill_dialog', { values: 'texture_size=128x64' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'timelapse', confirmDialog: false })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'share_model' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'export_over' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'eme_export' })],
  ['deny', 'call_mcp_tool', mcp('trigger_action', { action: 'close_project' })],
  ['deny', 'call_mcp_tool', { ServerName: 'blockbench_neon', ToolName: 'trigger_action', Arguments: '{"action":"plugins_window"}' }],
  ['deny', 'read_file', { Path: ' C:\\Users\\Ace\\Desktop\\x.txt' }],
  ['auto_approve', 'call_mcp_tool', mcp('find_elements_by_criteria', { name_pattern: '^arm_' })],
  ['auto_approve', 'call_mcp_tool', mcp('bone_rigging', { bone: 'right_arm', ik_target: 'right_hand' })],
  ['auto_approve', 'call_mcp_tool', mcp('create_texture', { name: 't', data: 'data:image/png;base64,iVBORw0KGgo=' })],
  ['auto_approve', 'call_mcp_tool', mcp('create_texture', { name: 'tailor', data: path.join(root, 'out', 'tailor.png') })],
  ['auto_approve', 'call_mcp_tool', mcp('fill_dialog', { values: '{"texture_size":[128,64]}' })],
  ['auto_approve', 'call_mcp_tool', mcp('fill_dialog', { values: '{"name":"tailor","ai_used":true,"ai_agents":"gemini"}' })],
  ['auto_approve', 'call_mcp_tool', mcp('export_model', { codec_id: 'project', path: path.join(root, 'out', 'tailor.bbmodel'), options: { bitmaps: false } })],
  ['auto_approve', 'call_mcp_tool', mcp('list_particle_presets', { include_designs: true })],
];

// [want, tool_name, tool_input] for Claude Code ("pass" = left to --allowedTools)
const claude = [
  ['pass', 'mcp__blockbench__list_views', {}],
  ['deny', 'mcp__blockbench__risky_eval', { code: '1' }],
  ['deny', 'mcp__other__list_views', {}],
  ['pass', 'mcp__blockbench__export_model', { codec: 'project', path: path.join(root, 'out', 'tailor.bbmodel') }],
  ['deny', 'mcp__blockbench__export_model', { codec: 'project', path: 'C:\\temp\\x.bbmodel' }],
  ['deny', 'mcp__blockbench__trigger_action', { action: 'plugins_window' }],
  ['pass', 'Read', { file_path: path.join(root, 'reference', 'tailor.png') }],
  ['deny', 'Read', { file_path: repoTailor }],
  ['deny', 'Read', { file_path: path.join(root, '..', 'opus-high-2', 'out', 'tailor.bbmodel') }],
  ['pass', 'Glob', { pattern: '**/*.bbmodel' }],
  ['deny', 'Glob', { pattern: '**/*.bbmodel', path: 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher' }],
  ['deny', 'Glob', { pattern: '../**/tailor.bbmodel' }],
  ['pass', 'Write', { file_path: path.join(root, 'out', 'notes.md'), content: 'x' }],
  ['deny', 'Write', { file_path: path.join(root, 'settings.json'), content: '{}' }],
  ['deny', 'Write', { file_path: path.join(root, 'mcp.json'), content: '{}' }],
  ['deny', 'Bash', { command: 'dir' }],
  ['pass', 'ToolSearch', { query: 'select:mcp__blockbench__set_mode' }],
  // Review of bb4d35d: brace patterns, relative writes, emulate_clicks.
  ['deny', 'Glob', { pattern: '{..,x}/**/*.bbmodel' }],
  ['deny', 'Write', { file_path: 'brief.md', content: 'x' }],
  ['pass', 'Write', { file_path: 'out/notes.md', content: 'x' }],
  ['deny', 'mcp__blockbench__emulate_clicks', { selector: '#plugins' }],
  ['deny', 'mcp__blockbench__export_model', { codec: 'project', path: 'out/tailor.bbmodel' }],
  // Review of 9c582b7: contents are text, Grep's pattern is a regex, glob classes.
  ['pass', 'Write', { file_path: path.join(root, 'out', 'notes.md'), content: 'Texture out/tailor.png, 128x64\n10/10 done\n{"a": [1]} ../x' }],
  ['pass', 'Edit', { file_path: path.join(root, 'out', 'notes.md'), old_string: 'head 8x8/8', new_string: 'head {9x9}/9' }],
  ['pass', 'Grep', { pattern: 'x{2}|bones/[a-z]+', path: path.join(root, 'out') }],
  ['deny', 'Grep', { pattern: 'tailor', path: 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher' }],
  ['deny', 'Glob', { pattern: '[.][.]/**/*.bbmodel' }],
  ['deny', 'mcp__blockbench__create_texture', { name: 't', data: 'file:' + repoPng }],
  ['pass', 'Write', { file_path: path.join(root, 'out', 'notes.md'), content: 'tried file:C:/x, refused' }],
];

let failed = 0;
const check = (label, want, got) => {
  const ok = got === want;
  if (!ok) failed++;
  console.log(`${ok ? 'ok  ' : 'FAIL'} ${want.padEnd(12)} ${label.slice(0, 110)}${ok ? '' : `  -> ${got}`}`);
};
for (const [want, name, args] of agy) check(`agy ${name} ${JSON.stringify(args)}`, want, decide({ toolCall: { name, args }, workspacePaths: [root] })[0]);
for (const [want, name, input] of claude) check(`claude ${name} ${JSON.stringify(input)}`, want, decide({ tool_name: name, tool_input: input, cwd: root })[0]);

// agy's offloaded MCP results: readable only inside this run's own conversation folder.
const brain = path.join(os.homedir(), '.gemini', 'antigravity-cli', 'brain');
const conv = path.join(brain, 'f755efeb-b1f4-460e-bfab-0b74a4188d9a');
const other = path.join(brain, '0a1b2c3d-0000-4000-8000-000000000000');
const media = (p, art) => decide({ toolCall: { name: 'read_file', args: { Path: p } }, workspacePaths: [root], artifactDirectoryPath: art })[0];
check('agy own media_0.png', 'allow', media(path.join(conv, '.system_generated', 'steps', '5', 'media_0.png'), conv));
check('agy own output.txt (art = scratch/)', 'allow', media(path.join(conv, '.system_generated', 'steps', '7', 'output.txt'), path.join(conv, 'scratch')));
check('agy another run\'s media', 'deny', media(path.join(other, '.system_generated', 'steps', '5', 'media_0.png'), conv));
check('agy own folder outside steps', 'deny', media(path.join(conv, 'scratch', 'x.md'), conv));
check('agy art outside brain', 'deny', media('C:\\temp\\x\\.system_generated\\steps\\1\\media_0.png', 'C:\\temp\\x'));
// A raw string, not path.join, which would remove the ".." before the guard sees it.
check('agy steps with ..', 'deny', media(conv + '\\.system_generated\\steps\\..\\..\\..\\' + path.basename(other) + '\\.system_generated\\steps\\5\\media_0.png', conv));
check('agy no artifact path', 'deny', media(path.join(conv, '.system_generated', 'steps', '5', 'media_0.png'), ''));

// A bench.json with a bad server name refuses everything (review finding 2).
fs.writeFileSync(path.join(root, '.agents', 'bench.json'), '{ "server": "..\\\\..\\\\..\\\\.." }');
check('agy with a bad server name: read_file in the folder', 'deny', decide({ toolCall: { name: 'read_file', args: { Path: path.join(root, 'brief.md') } }, workspacePaths: [root] })[0]);
fs.writeFileSync(path.join(root, '.agents', 'bench.json'), '{ "server": "blockbench_neon" }');

// The CLI's two output formats, end to end.
const run = (input) => execFileSync('node', [path.join(__dirname, 'bench-guard.js')], { input: JSON.stringify(input), encoding: 'utf8' });
check('cli agy output', 'auto_approve', JSON.parse(run({ toolCall: { name: 'call_mcp_tool', args: mcp('list_views') }, workspacePaths: [root] })).decision);
const claudeDeny = run({ tool_name: 'Bash', tool_input: { command: 'dir' }, cwd: root });
check('cli claude deny output', 'deny', (JSON.parse(claudeDeny).hookSpecificOutput || {}).permissionDecision);
check('cli claude pass output is empty', '', run({ tool_name: 'mcp__blockbench__list_views', tool_input: {}, cwd: root }));
const logged = fs.readFileSync(path.join(root, 'tools.log'), 'utf8').trim().split('\n').length;
check('tools.log has a line per CLI call', '3', String(logged));

const total = agy.length + claude.length + 12;
console.log(failed ? `${failed} of ${total} failed` : `all ${total} passed`);
process.exit(failed ? 1 : 0);
