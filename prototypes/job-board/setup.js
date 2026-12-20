#!/usr/bin/env node
// Lays out B-215's small test. It makes new files only and overwrites nothing:
//   <home>/agy-board-test/board/    the test board
//   <home>/agy-board-test/given/    the jobs' texts, which the chats read
//   <home>/agy-board-test/answers/  where the chats write their reports and jobs
//   <home>/agy-board-test/model/    a scratch copy of a model, for Blockbench
// and, only with --install, the two files the author switches on:
//   <home>/.gemini/config/sidecars/faetouched-board-test/{sidecar.json,gate.js}
// The chats' workspace is the task folder this script lies in, so that this
// repository's AGENTS.md, rules and guard (.agents/hooks.json) apply to them.
// Nothing here switches anything on.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');

const REPO = path.resolve(__dirname, '..', '..');

// What the test's jobs need, named one by one. It is no limit: on the author's
// computer Antigravity allows everything anyway (README.md, "What a chat may do").
function sidecarJson(home, repo = REPO) {
  const dir = path.join(home, '.gemini', 'config', 'sidecars', 'faetouched-board-test');
  const test = path.join(home, 'agy-board-test');
  const slashed = (...p) => path.join(test, ...p).split(path.sep).join('/');
  return {
    builtin: 'schedule',
    args: ['* * * * *', 'node', path.join(dir, 'gate.js'), test],
    restart_policy: 'always',
    display_name: 'Faetouched board test',
    description: 'B-215, a small test: looks for jobs on a test board and starts a chat for each, at most 6 in all. Stops by itself after 20 December 2026.',
    agent_permissions: {
      workspace_uris: ['file:///' + repo.split(path.sep).join('/')],
      access_grants: [`read_file(${slashed('given')})`, `write_file(${slashed('answers')})`, 'mcp(blockbench/get_project_info)', 'mcp(blockbench/list_outline)', 'mcp(blockbench/add_group)'],
      allows_user_interactions: false,
    },
  };
}

// Why `repo` cannot be the chats' workspace, or null. A task folder, never the
// main folder, and one whose guard refuses when it fails itself (B-217).
function workspaceProblem(repo) {
  let hooks = '';
  try { hooks = fs.readFileSync(path.join(repo, '.agents', 'hooks.json'), 'utf8'); } catch { /* said below */ }
  if (!hooks.includes('agy-guard-run.js') || !fs.existsSync(path.join(repo, 'tools', 'agy-guard-run.js'))) return `${repo} has no guard that fails closed: merge B-217, then bring main in`;
  if (!fs.existsSync(path.join(repo, '.git')) || !fs.statSync(path.join(repo, '.git')).isFile()) return `${repo} is not a task folder`;
  return null;
}

function setup(home, install, repo = REPO) {
  const test = path.join(home, 'agy-board-test');
  const ready = path.join(test, 'board', 'ready.json');
  const made = [];
  const put = (f, t) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, t, { flag: 'wx' }); made.push(f); };
  if (fs.existsSync(test) && !fs.existsSync(ready)) throw new Error(`${test} is there but was never finished: recycle it and run this again`);
  if (install && workspaceProblem(repo)) throw new Error(workspaceProblem(repo));
  if (!fs.existsSync(test)) {
    for (const d of ['board/jobs', 'board/taken', 'board/reports', 'board/chats', 'board/marks', 'given', 'answers/reports', 'answers/outbox']) fs.mkdirSync(path.join(test, d), { recursive: true });
    // Its own project name, so a chat can tell that the right model is open, and the
    // picture itself in place of the path to the pack's texture, which saving would write to.
    const model = JSON.parse(fs.readFileSync(path.join(repo, 'art', 'blockbench', 'npcs', 'tailor.bbmodel'), 'utf8'));
    put(path.join(test, 'model', 'board-test-model.bbmodel'), JSON.stringify({ ...model, name: 'board-test-model', textures: model.textures.map(({ path: gone, ...x }) => ({ ...x, internal: true, source: 'data:image/png;base64,' + fs.readFileSync(path.join(repo, 'minecraft', 'kubejs', 'assets', 'faetouched', 'textures', 'entity', 'tailor.png')).toString('base64') })) }));
    put(ready, '{}\n'); // last: the watcher does nothing without it
  }
  if (install) {
    const dir = path.join(home, '.gemini', 'config', 'sidecars', 'faetouched-board-test');
    put(path.join(dir, 'gate.js'), fs.readFileSync(path.join(__dirname, 'gate.js'), 'utf8'));
    put(path.join(dir, 'sidecar.json'), JSON.stringify(sidecarJson(home, repo), null, 2) + '\n');
  }
  return made;
}

module.exports = { setup, sidecarJson, workspaceProblem };
if (require.main === module) {
  const a = process.argv.slice(2);
  if (a.some((x) => x !== '--install')) { console.log('usage: setup.js [--install]'); process.exit(2); }
  try { for (const f of setup(os.homedir(), a.includes('--install'))) console.log(`made ${f}`); } catch (err) { console.log(`stopped: ${err.message}`); process.exit(1); }
}
