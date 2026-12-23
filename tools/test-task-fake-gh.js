// A stand-in for GitHub's `gh`, for tools/test-task.js. Loaded with
// `node --require` before task.js, it answers every spawnSync('gh', ...) from the
// JSON file named in FAKE_GH_STATE, so no test reaches GitHub. (A fake gh on PATH
// doesn't work on Windows: spawnSync without a shell finds only a real gh.exe.)
// State: { labels: [], state: 'OPEN', failView?, failEdit?, calls: [] }
'use strict';
const fs = require('fs');
const childProcess = require('child_process');

const real = childProcess.spawnSync;
const file = process.env.FAKE_GH_STATE;

function gh(args) {
  const s = JSON.parse(fs.readFileSync(file, 'utf8'));
  s.calls.push(args.join(' '));
  let r = { status: 1, stdout: '', stderr: `fake gh: no answer for ${args.join(' ')}` };
  if (args[0] === 'issue' && args[1] === 'view' && !s.failView) {
    const all = { title: 'A test issue', url: `https://example.invalid/${args[2]}`, state: s.state, labels: s.labels.map((name) => ({ name })) };
    const wanted = args[args.indexOf('--json') + 1].split(',');
    r = { status: 0, stdout: JSON.stringify(Object.fromEntries(wanted.map((k) => [k, all[k]]))), stderr: '' };
  } else if (args[0] === 'issue' && args[1] === 'edit' && s.failEdit) {
    r = { status: 1, stdout: '', stderr: 'fake gh: label change refused' };
  } else if (args[0] === 'issue' && args[1] === 'edit') {
    const values = (flag) => args.flatMap((a, i) => (args[i - 1] === flag ? a.split(',') : []));
    const removed = values('--remove-label');
    s.labels = [...new Set([...s.labels, ...values('--add-label')])].filter((l) => !removed.includes(l));
    r = { status: 0, stdout: '', stderr: '' };
  }
  fs.writeFileSync(file, JSON.stringify(s));
  return r;
}

childProcess.spawnSync = (cmd, args, opts) => (cmd === 'gh' ? gh(args) : real(cmd, args, opts));
