#!/usr/bin/env node
// Lets an Antigravity session ask Claude for a review or a second opinion
// (B-051; the Antigravity skill .agents/skills/ask-claude/ runs it).
//
//   node tools/ask-claude.js <question.md> [--model sonnet|opus] [--title <text>] [--timeout <minutes>] [--force]
//
// The title (default: the question's first # heading) names the call in the run
// log and in the session meter's Routes list.
// Runs the Claude Code CLI bundled with the desktop app (tools/claude.ps1) in
// this folder, headless and read-only (`--permission-mode plan`), and prints
// Claude's answer; the full JSON goes to .claude/handoffs/.
//   - Loop guard: refuses inside a delegated run (FAETOUCHED_DELEGATE=1), and
//     sets it for Claude, so that Claude can't hand the work back to agy [3].
//   - Usage gate: refuses when the Anthropic weekly or 5-hour meter is at or past the
//     overflow line in .claude/agy-routes.json, since that is when Claude work
//     is being moved off Claude; --force only if the author asks [4].
// Tests: node tools/test-agy.js

'use strict';
const fs = require('fs');
const path = require('path');
const { latestWeekly, overflowGate, parseArgs, briefTitle, runTree } = require('./agy.js');

const ROOT = path.resolve(__dirname, '..');
const MODELS = { sonnet: 'sonnet', opus: 'opus' };

function claudePrompt(questionFile) {
  return [
    'An Antigravity (Gemini) session working on the Faetouched modpack asks for your review or second opinion.',
    'This is a read-only consultation: change no files, run nothing that writes, and do not delegate the work.',
    `The question is in ${questionFile}. Read it, then answer concisely, citing files and lines.`,
  ].join('\n');
}

async function main(argv) {
  const args = parseArgs(argv);
  if (process.env.FAETOUCHED_DELEGATE === '1') { console.log('refused: this is a delegated run, which never calls Claude back (loop guard)'); return 3; }
  const [question] = args._;
  if (!question || !fs.existsSync(question)) { console.log('usage: node tools/ask-claude.js <question.md> [--model sonnet|opus] [--title <text>] [--timeout <min>] [--force]'); return 2; }
  const model = MODELS[args.model || 'sonnet'];
  if (!model) { console.log(`refused: --model is sonnet or opus, not ${args.model}`); return 2; }

  const cfg = JSON.parse(fs.readFileSync(path.join(ROOT, '.claude', 'agy-routes.json'), 'utf8'));
  const logFile = path.join(ROOT, '.claude', 'routing-decisions.jsonl');
  const gate = overflowGate(fs.existsSync(logFile) ? latestWeekly(fs.readFileSync(logFile, 'utf8')) : null, cfg);
  if (gate.on && !args.force) { console.log(`refused: ${gate.why}, so Claude work is being moved off Claude for now; ask the author`); return 4; }

  const handoffs = path.join(ROOT, '.claude', 'handoffs');
  fs.mkdirSync(handoffs, { recursive: true });
  const id = new Date().toISOString().replace(/[-:]/g, '').replace(/\.\d+Z$/, 'Z') + '-ask-claude';
  const copy = path.join(handoffs, `${id}-question.md`);
  fs.copyFileSync(question, copy);
  const questionText = fs.readFileSync(question, 'utf8'); // kept in the result file, like agy.js's brief
  const title = briefTitle(questionText, args.title);

  const minutes = Number(args.timeout || 15);
  const cliArgs = ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(ROOT, 'tools', 'claude.ps1'),
    '-p', claudePrompt(copy), '--permission-mode', 'plan', '--output-format', 'json', '--model', model];
  // Drop a Claude Code host session's own variables (its session ids,
  // messaging socket, the desktop app's auth proxy), which only make sense
  // inside that session; the author's own settings (an API key, a config dir)
  // pass through. Normally the CLI uses its own `/login`, done once by the author.
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(CLAUDECODE|CLAUDE_CODE_|CLAUDE_AGENT_SDK_|CLAUDE_PID$|CLAUDE_EFFORT$|CLAUDE_PREVIEW_|ANTHROPIC_BASE_URL$)/.test(k)));
  Object.assign(env, { FAETOUCHED_DELEGATE: '1', FAETOUCHED_DELEGATE_FROM: 'antigravity' });
  if (!(minutes > 0 && minutes <= 120)) { console.log(`refused: --timeout is minutes from 1 to 120, not ${args.timeout}`); return 2; }
  const started = Date.now();
  const res = await runTree('powershell', cliArgs, { cwd: ROOT, env }, minutes * 60000);
  const seconds = Math.round((Date.now() - started) / 1000);
  let out = null;
  try { out = JSON.parse(res.stdout); } catch { /* reported below */ }
  const resultFile = path.join(handoffs, `${id}-result.json`);
  fs.writeFileSync(resultFile, JSON.stringify({ title, question: questionText, model, exit: res.status, spawnError: res.error ? res.error.message : null, stderr: res.stderr, result: out, raw: out ? undefined : res.stdout }, null, 1));
  fs.appendFileSync(path.join(ROOT, '.claude', 'agy-log.jsonl'), JSON.stringify({
    at: new Date().toISOString(), role: 'ask-claude', title, model, exit: res.status, error: out ? !!out.is_error : null, seconds,
    usage: out && out.usage, session: out && out.session_id, result: path.relative(ROOT, resultFile).replace(/\\/g, '/'),
  }) + '\n');

  console.log(`ask-claude on ${model}: ${out ? (out.is_error ? 'error' : 'answered') : `no JSON (exit ${res.status})`}, ${seconds} s`);
  if (res.error) console.log(`error: ${res.error.message}`);
  if (res.stderr && res.stderr.trim()) console.log(`stderr: ${res.stderr.trim().slice(0, 600)}`);
  if (out && typeof out.result === 'string') console.log(out.result.trim());
  console.log(`full result: ${resultFile}`);
  return out && !out.is_error ? 0 : 1;
}

if (require.main === module) {
  main(process.argv.slice(2)).then((code) => process.exit(code), (err) => { console.log(`error: ${err.message}`); process.exit(1); });
}

module.exports = { claudePrompt };
