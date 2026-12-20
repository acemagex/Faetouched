#!/usr/bin/env node
'use strict'
// Makes one page for a phone out of ../explained.md and the pictures beside this file.   node page.js <where to write it.html>
// It knows only the Markdown that text uses, and stops on an item that lacks one of its parts.
const fs = require('fs')
const path = require('path')
const { all: pictures } = require('./draw.js')

const VERDICTS = ['Taken', 'Taken in part', 'Kept for later', 'Not taken']
const MARKS = ['Read', 'Read and rechecked', 'Gemini read it', 'Only seen']
const ORDER = ['What it is', 'Why', 'How it works', 'How it went', 'Our verdict']
const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
const slug = (s) => s.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')
const inline = (s) => esc(s)
  .replace(/!\[([^\]]*)\]\(explained\/([a-z-]+)\.svg\)/g, (_, says, name) => { if (!pictures[name]) throw new Error('no picture ' + name); return `<figure>${pictures[name].replace(/<rect class="paper"[^>]*>/, '').replace(' color="#17211B"', '').trim()}<figcaption>${says}</figcaption></figure>` })
  .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2">$1</a>')
  .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>').replace(/\*(.+?)\*/g, '<em>$1</em>')
  .replace(/\[(seen|Gemini)\]/g, (_, w) => `<span class="src ${w.toLowerCase()}">${w === 'seen' ? 'only seen' : 'Gemini read it'}</span>`)

function page(text) {
  const blocks = text.replace(/\r/g, '').split(/\n{2,}/).map((b) => b.trim()).filter(Boolean)
  const body = [], parts = [], count = Object.fromEntries(VERDICTS.map((v) => [v, 0]))
  let item = null, seen = []
  const close = () => {
    if (!item) return
    const want = ORDER.filter((o) => !seen.some((s) => s.startsWith(o)))
    if (want.length) throw new Error(`"${item}" lacks: ${want.join(', ')}`)
    const at = ORDER.map((o) => seen.findIndex((s) => s.startsWith(o)))
    if (at.some((a, i) => i && a < at[i - 1])) throw new Error(`"${item}" has its parts out of order: ${seen.join(', ')}`)
    body.push('</article>'); item = null; seen = []
  }
  for (const b of blocks) {
    const head = /^### (\d+)\. (.+)\n\*(.+?) · (.+)\*$/.exec(b)
    if (head) {
      close()
      const [, n, name, verdict, marks] = head, [, source, more] = /^([^(]+?)(?: \((.+)\))?$/.exec(marks)
      if (!MARKS.includes(source)) throw new Error(`"${name}": the mark "${source}" is none of ${MARKS.join(', ')}`)
      if (!VERDICTS.includes(verdict)) throw new Error(`"${name}": the verdict "${verdict}" is none of ${VERDICTS.join(', ')}`)
      count[verdict]++
      parts[parts.length - 1].items.push({ n, name, verdict })
      item = name
      body.push(`<article id="i${n}" data-verdict="${slug(verdict)}"><h3><span class="n">${n}</span>${esc(name)}</h3><p class="marks"><span class="v ${slug(verdict)}">${verdict}</span><span class="s">${source}${more ? ` <i>(${esc(more)})</i>` : ''}</span></p>`)
      continue
    }
    if (/^#+ /.test(b)) {
      if (/^###/.test(b)) throw new Error('an item without its marks: ' + b.slice(0, 80))
      close()
      const deep = /^#+/.exec(b)[0].length, t = b.replace(/^#+ /, '')
      if (b === blocks[0]) { body.push(`<h1>${esc(t)}</h1>`); continue }
      const id = slug(t)
      if (deep === 1) parts.push({ t, id, items: [] })
      body.push(`<h2 id="${id}">${esc(t)}</h2>`)
      if (deep === 1 && /^Part/.test(t)) body.push('')
      continue
    }
    const label = /^\*\*([^*:.,]+)[.:,]/.exec(b)
    if (item && label) seen.push(label[1])
    if (/^\|/.test(b)) {
      const rows = b.split('\n').filter((r) => !/^\|[-| ]+\|$/.test(r)).map((r) => r.slice(1, -1).split('|').map((c) => inline(c.trim())))
      const [h, ...rest] = rows
      body.push(`<div class="wide"><table><thead><tr>${h.map((c) => `<th>${c}</th>`).join('')}</tr></thead><tbody>${rest.map((r) => `<tr>${r.map((c, i) => `<td data-h="${h[i]}">${c}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`)
    } else if (/^- /.test(b)) body.push(`<ul>${b.split(/\n(?=- )/).map((l) => `<li>${inline(l.slice(2).replace(/\n/g, ' '))}</li>`).join('')}</ul>`)
    else if (/^!\[/.test(b)) body.push(inline(b))
    else if (/^More: /.test(b)) body.push(`<p class="more">${inline(b)}</p>`)
    else body.push(`<p${/^\*\*Our verdict/.test(b) ? ' class="verdict"' : ''}>${inline(b.replace(/\n/g, ' '))}</p>`)
  }
  close()
  const contents = `<nav id="contents" aria-label="Contents"><h2>Contents</h2>${parts.map((p) => (p.items.length ? `<details><summary>${esc(p.t)} <span>${p.items.length}</span></summary><ul>${p.items.map((i) => `<li><a href="#i${i.n}"><i class="dot ${slug(i.verdict)}"></i>${i.n}. ${esc(i.name)}</a></li>`).join('')}</ul></details>` : `<p><a href="#${p.id}">${esc(p.t)}</a></p>`)).join('')}</nav>`
  const total = Object.values(count).reduce((a, b) => a + b, 0)
  const filter = `<div class="filter" role="group" aria-label="Show items by verdict"><button type="button" data-v="" aria-pressed="true">All ${total}</button>${VERDICTS.map((v) => `<button type="button" data-v="${slug(v)}" aria-pressed="false">${v} ${count[v]}</button>`).join('')}</div>`
  const first = body.findIndex((b) => /^<h2 id="part-1-/.test(b))
  body.splice(first, 0, contents, `<p class="pick" id="pick">Show only what was</p>${filter}`)
  const css = fs.readFileSync(path.join(__dirname, 'page.css'), 'utf8'), title = 'How creatures think and move'
  return { count, html: `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title}</title>
<meta name="claude:search" content="A long, plain-words explainer of ${total} systems that games, Minecraft mods, engines and robots use to make creatures decide, find their way, climb, fly and fight, each with how it works, how it went for its makers, and whether it was taken for one modpack's boss. Read it or filter it by verdict. Also: survey of game AI, state machines, behaviour trees, pathfinding.">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Bitter:wght@600;700&amp;family=Source+Sans+3:ital,wght@0,400;0,600;0,700;1,400&amp;display=swap">
<style>
${css}</style>
</head>
<body>
<main>
${body.join('\n')}
</main>
<a class="top" href="#contents">Contents</a>
<script>
// shows only the items with the chosen verdict; all of them to begin with
const buttons = document.querySelectorAll('.filter button')
buttons.forEach((b) => b.addEventListener('click', () => {
  buttons.forEach((o) => o.setAttribute('aria-pressed', String(o === b)))
  document.querySelectorAll('article').forEach((a) => { a.hidden = !!b.dataset.v && a.dataset.verdict !== b.dataset.v })
}))
// a link to an item that the choice has hidden shows everything again
addEventListener('hashchange', () => { const a = document.getElementById(location.hash.slice(1)); if (a && a.hidden) { buttons[0].click(); a.scrollIntoView() } })
</script>
</body>
</html>
` }
}

if (require.main === module) {
  const r = page(fs.readFileSync(path.join(__dirname, '..', 'explained.md'), 'utf8'))
  if (process.argv[2]) fs.writeFileSync(process.argv[2], r.html)
  console.log(JSON.stringify(r.count), r.html.length + ' characters')
}
module.exports = { page }
