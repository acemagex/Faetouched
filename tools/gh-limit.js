// gh-limit: how long to wait when GitHub refuses because the hour's requests are used up. The limit is one for the whole
// account: every session's, the cloud's and the desktop app's requests together.
//
// The time comes from the headers of a real request (`gh api -i`), which GitHub refuses too, but answers with the truth.
// `gh api rate_limit` said "209 of 5000 used" on 2026-12-24 while 5200 were; why is not known.
// Used by tools/merge-train.js and tools/jobs.js. Test: node tools/test-gh-limit.js

const { spawnSync } = require('child_process');

const REPO = 'acemagex/Faetouched';
const HOUR = 3600000;
const UNKNOWN_MS = 5 * 60000; // the headers can't be read
const SPREAD_MS = 60000; // all who wait would wake in the same second

const isLimited = (text) => /rate limit (already )?exceeded|secondary rate limit/i.test(text || '');

const realGh = (args) => {
  const r = spawnSync('gh', args, { encoding: 'utf8', windowsHide: true, timeout: 60000 });
  return { out: r.stdout || '', err: r.stderr || '' };
};

// How long until GitHub answers again, in ms. refused: the arguments of the gh call it refused, since `gh api` and
// everything else (`gh pr`, GraphQL) are counted apart.
function limitMs({ refused = ['api'], gh = realGh, now = Date.now(), random = Math.random() } = {}) {
  const rest = refused[0] === 'api' && refused[1] !== 'graphql';
  const { out } = gh(rest ? ['api', '-i', `repos/${REPO}`] : ['api', '-i', 'graphql', '-f', 'query={viewer{login}}']);
  const header = (name) => { const m = new RegExp(`^${name}: *(\\d+)`, 'im').exec(out); return m ? Number(m[1]) : null; };
  const spread = Math.round(random * SPREAD_MS);
  const after = header('retry-after'); // too many at once, not too many in the hour
  if (after !== null) return Math.min(after * 1000, HOUR) + spread;
  const reset = header('x-ratelimit-reset');
  if (reset === null) return UNKNOWN_MS + spread;
  if (header('x-ratelimit-remaining') > 0) return spread; // it has passed meanwhile
  return Math.min(Math.max(reset * 1000 - now, 0), HOUR) + 5000 + spread;
}

const clock = (ms) => new Date(ms).toTimeString().slice(0, 5);
const limitText = (ms, now = Date.now()) => `GitHub's requests for this hour are used up (one limit for the whole account): waiting until ${clock(now + ms)}`;

module.exports = { isLimited, limitMs, limitText };
