// Which facts of the door's parts are times. On this PC they are facts like any other. With --times-told (a computer that may
// be slower, see knowledge/guides/testing/scenes-on-another-pc.md) one that misses is told, and fails nothing.
// Test: node tools/test-play-scene.js, which also looks for each name in the test mod.
'use strict';

/** How their names end. */
const TIMES = [
  ', the way out: back within 5 s',
  ', the way out: it stands for 3 s',
  ', the way out: it was closed by itself, soon after 4 s',
  ': within a second',
  ' brings them there within a second',
  ': the number never stood for long, and never jumped',
  'waiting: the world lives on meanwhile',
  'waiting: unseen, the world goes on',
  'waiting: unseen, the world goes on, and they live in it',
  'waiting: seen again, it goes on',
  'waiting: with the menu closed it goes on',
  'in the castle: the world goes on, and they live in it',
  'back in: it goes on, and they live in it',
  'fades: after 3 s',
  'on foot: the door stood open from the walk back on, and a step counted at once',
];

/**
 * Whether this fact missed only by how long something took. One that says it never happened at all is no matter of speed: a
 * world that stood still (0 ticks), or a moment that never came (a time below zero).
 */
function onlyLate({ name, ok, detail = '' }) {
  if (ok || !TIMES.some((t) => name.endsWith(t))) return false;
  const ticks = /^(\d+) ticks of \d+(?:, and they (\d+))?/.exec(detail);
  if (ticks) return ticks.slice(1).every((n) => n === undefined || Number(n) > 0);
  return /^\d/.test(detail);
}

module.exports = { TIMES, onlyLate };
