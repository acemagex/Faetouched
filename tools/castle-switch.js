// Wicket's castle in a test game's own copy of the settings: on, off, or as it stands. The castle is a second modded process
// of about 3 GB, and it stands before the title that a scene waits for. So a copy of the pack starts without it (the author,
// 2027-01-01), and only Wicket's own trial (prototypes/wicket-title) turns it on. knowledge/guides/testing/hidden-clients.md
// Test: node tools/test-play-scene.js
'use strict';
const fs = require('fs');

/** Where the setting lies, from the game's folder. */
const FILE = 'config/wicket-client.toml';
const LINE = /^([ \t]*castle[ \t]*=[ \t]*)([^\r\n#]*?)([ \t]*(?:#[^\r\n]*)?)$/m;

/** The file's text with the castle on or off. All else in it stays, its line ends too. */
const set = (text, on) => (LINE.test(text) ? text.replace(LINE, `$1${on}$3`) : `castle = ${on}\n${text}`);

/** Whether the text turns the castle on. Without the line Wicket's own default holds: off. */
const isOn = (text) => (LINE.exec(text) || [])[2] === 'true';

/** Turns it off in this file, and says whether it was on. A file that isn't there is left so: that is off too. */
function off(file) {
  if (!fs.existsSync(file)) return false;
  const text = fs.readFileSync(file, 'utf8');
  fs.writeFileSync(file, set(text, false));
  return isOn(text);
}

module.exports = { FILE, set, isOn, off };
