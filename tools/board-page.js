// What the visualizer's Board tab shows and may do (B-215). The page speaks for
// the author: whatever is posted there is his, so no agent posts through it.
// visualizer/vite.config.ts serves it at /__board, to pages of this computer only.
'use strict';
const path = require('path');
const lib = require('./board-lib.js');
const { mainOfTaskFolder } = require('./task.js');

const HERE = path.resolve(__dirname, '..');
const MAIN = process.env.FAETOUCHED_BOARD_MAIN || mainOfTaskFolder(HERE) || HERE;
const PAST = 40; // finished jobs shown

const open = () => lib.openBoard(MAIN);

// Everything open, and the last finished ones, the newest first.
function view(b = open(), now = Date.now()) {
  lib.markStuck(b, now); // also when nobody listens
  const s = lib.state(b, now);
  // Why a job waits is the watcher's word, and old once it is gone.
  const hold = (j) => (s.listeners.antigravity && s.listeners.antigravity.alive ? j.hold : null);
  const job = (j) => ({
    id: j.id, from: j.from, to: j.to, title: j.title, text: j.text, state: j.state, item: j.item, word: j.word, because: j.because, files: j.files, needs: j.needs, minutes: j.minutes, hold: hold(j),
    at: j.at, since: (j.started || j.taken || {}).at || null, ended: (j.done || j.closed || j.stuck || {}).at || null,
    failed: Boolean(j.done && j.done.failed), closedWhy: (j.closed && j.closed.why) || null, report: j.state === 'done' ? j.report : null,
    ran: j.ran && j.ran.models && j.ran.models.length ? { models: j.ran.models, tokens: j.ran.input + j.ran.output, cached: j.ran.cached } : null,
  });
  const isOpen = (j) => ['waiting', 'running', 'stuck'].includes(j.state);
  const past = s.jobs.filter((j) => !isOpen(j)).sort((x, y) => Date.parse((y.done || y.closed).at) - Date.parse((x.done || x.closed).at));
  return { at: s.at, paused: s.paused && { by: s.paused.by || null, why: s.paused.why || '', at: s.paused.at }, listeners: s.listeners, chatsToday: s.chatsToday, chatsADay: s.settings.chatsADay, open: s.jobs.filter(isOpen).map(job), past: past.slice(0, PAST).map(job) };
}

const words = (v) => (typeof v === 'string' ? v : '');
// Does one thing for the author and returns what to say; throws lib.Refused with words.
function act(body, b = open(), now = Date.now()) {
  const o = body && typeof body === 'object' ? body : {};
  const id = words(o.id);
  if (o.do === 'post') {
    if (!lib.SIDES.includes(o.to)) throw new lib.Refused('a job goes to Claude or to Antigravity');
    const j = lib.post(b, { from: 'author', to: o.to, title: words(o.title), text: words(o.text), needs: o.to === 'antigravity' && Array.isArray(o.needs) ? o.needs.map(String) : [] }, now);
    return `${j.id} is on the board.`;
  }
  if (o.do === 'answer') {
    const j = lib.job(b, id);
    if (!j || j.to !== 'author') throw new lib.Refused(`${id} is no question for you`);
    if (words(o.text).length > 8000) throw new lib.Refused('an answer has at most 8000 characters');
    lib.report(b, id, 'author', words(o.text), false, now);
    return 'Your answer is on the board.';
  }
  if (o.do === 'close') { lib.close(b, id, 'author', 'closed on the page', now); return `${id} is closed.`; }
  if (o.do === 'again') return `${lib.again(b, id, 'author', now).id} is ${id} once more.`;
  if (o.do === 'pause') { lib.pause(b, 'author', '', now); return 'Paused: nothing new starts.'; }
  if (o.do === 'resume') { lib.resume(b, 'author', now); return 'The board goes on.'; }
  throw new lib.Refused('the board does not know that');
}

module.exports = { view, act, Refused: lib.Refused };
