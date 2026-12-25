// Unit tests for tools/gh-limit.js. GitHub is never asked. Run with: node tools/test-gh-limit.js
'use strict';

const assert = require('assert');
const { isLimited, limitMs, limitText } = require('./gh-limit.js');

let passed = 0;
function test(name, fn) {
  fn();
  passed++;
  console.log(`ok - ${name}`);
}
const NOW = 1798156000000;
const answer = (headers) => { const asked = []; return { asked, gh: (args) => { asked.push(args); return { out: headers.join('\r\n'), err: '' }; } }; };
const wait = (headers, more = {}) => limitMs({ ...answer(headers), now: NOW, random: 0, ...more });

test('GitHub\'s words for a used-up limit, and no others', () => {
  for (const s of ['gh: API rate limit exceeded for user ID 1. If you reach out (HTTP 403)', 'GraphQL: API rate limit already exceeded for user ID 1.', 'You have exceeded a secondary rate limit.']) assert.strictEqual(isLimited(s), true, s);
  for (const s of ['HTTP 403: Resource not accessible by integration', 'HTTP 404', '', undefined]) assert.strictEqual(isLimited(s), false, String(s));
});

test('it waits until the reset that a real request names, a little longer, and never over an hour', () => {
  assert.strictEqual(wait(['HTTP/2.0 403 Forbidden', 'X-Ratelimit-Remaining: 0', 'X-Ratelimit-Reset: 1798156517']), 517000 + 5000);
  assert.strictEqual(wait(['X-Ratelimit-Remaining: 0', 'X-Ratelimit-Reset: 1798155000']), 5000, 'a reset just past');
  assert.strictEqual(wait(['X-Ratelimit-Remaining: 0', 'X-Ratelimit-Reset: 1799999999']), 3600000 + 5000);
  assert.strictEqual(wait(['X-Ratelimit-Remaining: 4999', 'X-Ratelimit-Reset: 1798159000']), 0, 'it has passed meanwhile');
  assert.strictEqual(wait(['Retry-After: 60', 'X-Ratelimit-Remaining: 0', 'X-Ratelimit-Reset: 1798159000']), 60000);
  assert.strictEqual(wait([]), 300000, 'no headers');
  assert.strictEqual(wait(['X-Ratelimit-Remaining: 4999', 'X-Ratelimit-Reset: 1798159000'], { random: 0.5 }), 30000, 'not all wake at once');
});

test('the counter that was used up is asked, never rate_limit', () => {
  for (const [refused, url] of [[['api', 'repos/x'], 'repos/acemagex/Faetouched'], [['pr', 'view', '1'], 'graphql'], [['api', 'graphql'], 'graphql']]) {
    const a = answer([]);
    limitMs({ refused, gh: a.gh, now: NOW });
    assert.deepStrictEqual([a.asked.length, a.asked[0][0], a.asked[0][1], a.asked[0][2]], [1, 'api', '-i', url]);
  }
});

test('one line says until when', () => {
  assert.match(limitText(60000, NOW), /used up .*waiting until \d\d:\d\d$/);
});

console.log(`${passed} tests passed`);
