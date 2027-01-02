// Makes the film of the picture: serves the page that draws and encodes it, and writes down the file the page hands back.
//   node prototypes/wicket-island-castle/film/serve.js [--port 4517] [--from local/temp/picture] [--to local/temp/film/picture.mp4]
// Open http://localhost:4517/ in a browser that can encode H.264 and wait until its title says "written".
'use strict';
const fs = require('fs');
const http = require('http');
const path = require('path');
const { Letters } = require('../swatches.js');
const { writePng } = require('../../../tools/png-rgba.js');

const ROOT = path.join(__dirname, '../../..'), args = process.argv.slice(2), given = (n, other) => args.includes(n) ? args[args.indexOf(n) + 1] : other;
const from = path.resolve(given('--from', path.join(ROOT, 'local/temp/picture'))), to = path.resolve(given('--to', path.join(ROOT, 'local/temp/film/picture.mp4'))), port = Number(given('--port', process.env.PORT || 4517));

/** The film's plan: loading runs unevenly, as it does in the game, and the last picture stays for a while. */
const PLAN = { wide: 640, high: 360, dot: 2, fps: 30, seconds: 19, bits: 9e6, words: true, way: [[0, 0], [1.2, 0.0], [4, 0.24], [5, 0.3], [7.5, 0.55], [8.6, 0.6], [12, 0.83], [14.5, 0.95], [15.6, 0.985], [16.4, 1], [19, 1]] };

/** The words as they lie on the picture in the game, as a sheet of its own. */
function words() {
  const { wide, high } = PLAN, pic = { w: wide, h: high, px: Buffer.alloc(wide * high * 4) }, letters = new Letters();
  for (let y = Math.round(high * 0.72); y < high; y++) for (let x = 0; x < wide; x++) pic.px.set([6, 8, 24, Math.round(112 * Math.min(1, (y - high * 0.72) / (high * 0.07)))], (y * wide + x) * 4);
  const middle = (text, y, colour, size) => {
    const long = letters.write({ w: 1, h: 1, px: Buffer.alloc(4) }, 0, 5000, text, colour, size);
    letters.write(pic, Math.round((wide - long) / 2) + 1, y + 1, text, colour.map((v) => v >> 2), size);
    letters.write(pic, Math.round((wide - long) / 2), y, text, colour, size);
  };
  middle('The castle is waking...', Math.round(high * 0.795), [255, 226, 150], 2);
  middle('Every block and item gets its name', Math.round(high * 0.795) + 24, [205, 214, 240], 1);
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
  const file = url === '/' ? path.join(__dirname, 'index.html') : url === '/play.js' ? path.join(__dirname, '../play.js') : url === '/picture.mp4' ? to : url.startsWith('/sheets/') ? path.join(from, path.basename(url)) : undefined;
  if (!file || !fs.existsSync(file)) { r.writeHead(404); r.end('nothing here'); return; }
  send(fs.readFileSync(file), TYPES[path.extname(file)] || 'text/plain');
}).listen(port, '127.0.0.1', () => console.log(`http://localhost:${port}/`));
