#!/usr/bin/env node
// Whether this machine runs the maintainer's own Claude Code automation (ADR 0020).
//
// .claude/settings.json is shared by everyone who clones the repository, and some of its hooks
// only make sense on the maintainer's machine: they look for private plugins, end the desktop
// app's spare processes and summarise local sessions. Those hooks ask here first and do nothing
// unless the machine opted in, once per clone:
//
//   git config faetouched.maintainer true
//
// The setting lives in .git/config, so it is never committed, and every worktree of the clone
// shares it. FAETOUCHED_MAINTAINER=1 or 0 overrides it (for tests). Any error means "no".
//
//   node tools/maintainer.js   prints whether the automation is on here

'use strict';
const path = require('path');
const { spawnSync } = require('child_process');

function isMaintainer(dir = path.join(__dirname, '..'), env = process.env) {
  if (env.FAETOUCHED_MAINTAINER === '1') return true;
  if (env.FAETOUCHED_MAINTAINER === '0') return false;
  try {
    const r = spawnSync('git', ['-C', dir, 'config', '--type=bool', '--get', 'faetouched.maintainer'],
      { encoding: 'utf8', timeout: 5000, windowsHide: true });
    return r.status === 0 && r.stdout.trim() === 'true';
  } catch {
    return false;
  }
}

if (require.main === module) {
  console.log(isMaintainer()
    ? 'maintainer automation: on'
    : 'maintainer automation: off (contributors need nothing here; to turn it on: git config faetouched.maintainer true)');
}

module.exports = { isMaintainer };
