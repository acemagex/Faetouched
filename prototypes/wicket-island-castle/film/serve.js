// Makes the film of the picture: serves the page that draws and encodes it, and writes down the file the page hands back.
//   node prototypes/wicket-island-castle/film/serve.js [--port 4517] [--from local/temp/picture] [--to local/temp/film/picture.mp4]
// Open http://localhost:4517/ in a browser that can encode H.264 and wait until its title says "written".
// http://localhost:4517/twin compares the game's shader with this player instead, /watch shows twelve moments of the finished film,
// and /heaven is the sky that the game paints around the real castle.
'use strict';
const fs = require('fs');
const http = require('http');
const path = require('path');
const { Letters } = require('../swatches.js');
const { writePng } = require('../../../tools/png-rgba.js');

const ROOT = path.join(__dirname, '../../..'), args = process.argv.slice(2), given = (n, other) => args.includes(n) ? args[args.indexOf(n) + 1] : other;
const from = path.resolve(given('--from', path.join(ROOT, 'local/temp/picture'))), to = path.resolve(given('--to', path.join(ROOT, 'local/temp/film/picture.mp4'))), port = Number(given('--port', process.env.PORT || 4517));

/** The film's plan: loading runs unevenly, as it does in the game, and stops for three seconds near the middle; the last picture stays for a while. */
const PLAN = { wide: 640, high: 360, dot: 2, fps: 30, seconds: 24, bits: 9e6, words: true, way: [[0, 0], [1.2, 0.0], [4.5, 0.2], [5.5, 0.26], [8.5, 0.5], [11.5, 0.5], [13, 0.6], [17, 0.83], [20, 0.95], [21, 1], [24, 1]] };

/** The words as they lie on the picture in the game, as a sheet of its own. */
function words() {
  const { wide, high } = PLAN, pic = { w: wide, h: high, px: Buffer.alloc(wide * high * 4) }, letters = new Letters();
  // as in the game: a little night behind the words. Never below 0: a byte would make that the darkest of all
  const at = JSON.parse(fs.readFileSync(path.join(from, 'picture.json'))).words, top = Math.round(high * at);
  for (let y = Math.round(high * (at - 0.07)); y < high; y++) for (let x = 0; x < wide; x++) pic.px.set([6, 8, 24, Math.round(112 * Math.max(0, Math.min(1, (y / high - at + 0.07) / 0.07)))], (y * wide + x) * 4);
  const middle = (text, y, colour, size) => {
    const long = letters.write({ w: 1, h: 1, px: Buffer.alloc(4) }, 0, 5000, text, colour, size);
    letters.write(pic, Math.round((wide - long) / 2) + 1, y + 1, text, colour.map((v) => v >> 2), size);
    letters.write(pic, Math.round((wide - long) / 2), y, text, colour, size);
  };
  middle('The castle is waking...', top, [255, 226, 150], 2);
  middle('Every block and item gets its name', top + 22, [205, 214, 240], 1);
  return writePng(pic);
}

const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.png': 'image/png', '.json': 'application/json', '.mp4': 'video/mp4' };
http.createServer((q, r) => {
  const url = new URL(q.url, 'http://x').pathname;
  const send = (body, type) => { r.writeHead(200, { 'content-type': type, 'cache-control': 'no-store' }); r.end(body); };
  if (q.method === 'POST' && url === '/done') {
    const parts = [];
    q.on('data', (d) => parts.push(d));
    q.on('end', () => {
      fs.mkdirSync(path.dirname(to), { recursive: true });
      fs.writeFileSync(to, Buffer.concat(parts));
      send(`written: ${Buffer.concat(parts).length} bytes`, 'text/plain');
    });
    return;
  }
  if (url === '/film.json') return send(JSON.stringify(PLAN), TYPES['.json']);
  if (url === '/sheets/words.png') return send(words(), TYPES['.png']);
  const file = url === '/' ? path.join(__dirname, 'index.html') : /^\/(twin|watch|heaven)$/.test(url) ? path.join(__dirname, url.slice(1) + '.html') : url === '/play.js' ? path.join(__dirname, '../play.js') : /^\/(picture|heaven)\.[vf]sh$/.test(url) ? path.join(ROOT, 'suite/wicket/src/main/resources/assets/wicket/shaders/core', url.slice(1)) : url === '/picture.mp4' ? to : url.startsWith('/sheets/') ? path.join(from, path.basename(url)) : undefined;
  if (!file || !fs.existsSync(file)) { r.writeHead(404); r.end('nothing here'); return; }
  const body = fs.readFileSync(file), part = /^bytes=(\d+)-(\d*)$/.exec(q.headers.range || '');
  // a browser can only go to a later moment of a film if it may ask for a part of the file
  if (part) {
    const a = Number(part[1]), b = Math.min(body.length - 1, part[2] ? Number(part[2]) : Infinity);
    r.writeHead(206, { 'content-type': TYPES[path.extname(file)], 'content-range': `bytes ${a}-${b}/${body.length}`, 'accept-ranges': 'bytes', 'cache-control': 'no-store' });
    r.end(body.subarray(a, b + 1));
    return;
  }
  send(body, TYPES[path.extname(file)] || 'text/plain');
}).listen(port, '127.0.0.1', () => console.log(`http://localhost:${port}/`));
