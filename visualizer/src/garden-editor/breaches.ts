// Ways the browser's copy of Trellis's rules (rules.ts, readers.ts, looks.ts) could be wrong, for recorded.test.ts: it makes
// each one in a copy of the files and plays the recorded cases, which must catch it. A breach that is not caught is a rule
// no case covers: add a case.
//
// Not here, because nothing in the mod shows them: a crossbreeding plant neither grows nor takes a boost (it was ripe when
// it began), and a plant under defence cannot be harvested (the defence ends as it ripens).

export type Module = 'rules' | 'readers' | 'looks'
/** What is wrong, the file, the text that stands there exactly once, and what to put in its place. */
export type Breach = readonly [what: string, file: Module, from: string, to: string]

export const BREACHES: readonly Breach[] = [
  // rules.ts: numbers and time
  ['times round down to a tick', 'rules', 'export const secs = (seconds: number) => Math.round(', 'export const secs = (seconds: number) => Math.floor('],
  ['a crossbreed\'s time rounds down', 'rules', 'Math.round(((speciesOf(data, a).fertility', 'Math.floor(((speciesOf(data, a).fertility'],
  ['a crossbreed takes both plants\' times together', 'rules', 'speciesOf(data, b).fertility) / 2)', 'speciesOf(data, b).fertility) / 1)'],
  ['random numbers from another source', 'rules', '0xbf58476d1ce4e5b9n', '0xbf58476d1ce4e5b7n'],
  ['a weighted pick leaves the last kind out', 'rules', 'if (r < 0) return key', 'if (r <= 0) return key'],
  // growth and water
  ['a plant ripens in two steps', 'rules', '3 * secs(speciesOf(data, species).growth)', '2 * secs(speciesOf(data, species).growth)'],
  ['a stage comes late', 'rules', 'Math.floor(p.prog / Math.max(1,', 'Math.floor((p.prog - 1) / Math.max(1,'],
  ['a crossbreeding plant drinks no more', 'rules', 'let d = p?.poll ? 2 : 1', 'let d = 1'],
  ['every weed drinks the same', 'rules', 'd += b.data.weeds.get(w.type)!.damage', 'd += 1'],
  ['weeds across the corner drink too', 'rules', '  if (z < b.depth - 1) out.push(i + b.width)', '  if (z < b.depth - 1) out.push(i + b.width)\n  if (z < b.depth - 1 && x > 0) out.push(i + b.width - 1)'],
  ['a dry plant grows on', 'rules', 'if (!p.dry && p.poll === null) p.prog', 'if (p.poll === null) p.prog'],
  ['a plant wilts a tick late', 'rules', 'p.dryTicks >= secs(', 'p.dryTicks > secs('],
  ['a watered plant keeps its dry time', 'rules', '          p.dry = false\n          p.dryTicks = 0\n        } else if', '          p.dry = false\n        } else if'],
  // tools
  ['watering a dry plant boosts it', 'rules', '        } else if (!p.magical && p.poll', '        }\n        if (!p.magical && p.poll'],
  ['watering boosts a bred plant', 'rules', '} else if (!p.magical && p.poll === null', '} else if (p.poll === null'],
  ['a boost grows past ripe', 'rules', 'p.prog = Math.min(ripe(this.data, p.species), p.prog + secs(this.data.settings.waterBoost))', 'p.prog = p.prog + secs(this.data.settings.waterBoost)'],
  ['a charge comes back a tick late', 'rules', 'c.due.filter((t) => t > this.tick)', 'c.due.filter((t) => t >= this.tick)'],
  ['a refused act takes a charge', 'rules', 'if (p === null) return REFUSE(\'can\')\n        if (!this.spend(CAN)) return REFUSE(\'no_charge\')', 'if (!this.spend(CAN)) return REFUSE(\'no_charge\')\n        if (p === null) return REFUSE(\'can\')'],
  ['two acts on one tile in one tick', 'rules', 'if (tiles.some((t) => this.touched.has(t))) return REFUSE(\'busy\')', ''],
  ['a refused act keeps its tile busy', 'rules', 'if (no === null) for (const t of tiles) this.touched.add(t)', 'for (const t of tiles) this.touched.add(t)'],
  ['one cut takes any weed', 'rules', 'if (c.weed.health > 1) c.weed.health--\n          else c.weed = null', 'c.weed = null'],
  // harvest
  ['a harvest takes one plant', 'rules', '      queue.push(n)', '      if (n < 0) queue.push(n)'],
  ['a harvest takes plants that are not ripe', 'rules', '|| !harvestable(b, n)) continue', ') continue'],
  ['a harvest takes other kinds', 'rules', 'b.cells[n].plant?.species !== species', 'b.cells[n].plant === null'],
  ['a dry plant is harvested', 'rules', 'return p !== null && !p.dry &&', 'return p !== null &&'],
  ['a crossbreeding plant is harvested', 'rules', '&& p.poll === null && !p.defended', '&& !p.defended'],
  ['a group is worth more each than it is', 'rules', 's.harvestStep * (size - 1)', 's.harvestStep * size'],
  ['a group\'s worth has no end', 'rules', 'Math.min(s.harvestMax, 1 + s.harvestStep * (size - 1))', '1 + s.harvestStep * (size - 1)'],
  ['an enchanted plant gives no more', 'rules', '* (p.enchanted ? 2 : 1)', '* 1'],
  // crossbreeding
  ['a crossbreed\'s price is one for all', 'rules', 'brushPerDifficulty * speciesOf(data, child).difficulty', 'brushPerDifficulty'],
  ['mana in fractions does not pay the price it shows', 'rules', 'this.mana + MANA_HAIR < price', 'this.mana < price'],
  ['mana falls below nothing', 'rules', 'Math.max(0, this.mana - price)', 'this.mana - price'],
  ['the shown mana is rounded', 'rules', '=> Math.floor(mana + MANA_HAIR)', '=> Math.round(mana)'],
  ['a crossbreed runs on while one is dry', 'rules', 'if (!a.dry && !b.dry) p.left--', 'p.left--'],
  ['a bred seed is a round higher than it is', 'rules', 'Math.max(a.round, b.round) + 1', 'a.round + b.round + 1'],
  ['plants apart crossbreed', 'rules', '|| !neighbours(this, ia).includes(ib)) return', ') return'],
  ['a pair works one way round only', 'rules', '=> (a <= b ? `${a}|${b}` : `${b}|${a}`)', '=> `${a}|${b}`'],
  ['a lost parent leaves the other waiting', 'rules', '      this.freeParents(poll)\n', ''],
  // pests
  ['a meal is as long for every pest', 'rules', '!.strength / (', '!.speed / ('],
  ['a crossbreeding plant is as hardy', 'rules', '* (plant.poll ? 0.5 : 1)', '* 1'],
  ['a pest eats on where its plant was', 'rules', 'for (const q of this.pests) if (q.eating === i) leftMeal(q)', ''],
  // weeds
  ['weeds do not come faster under defence', 'rules', 'const mult = this.defenceRuns() ? this.tier.defenceMultiplier : 1', 'const mult = 1'],
  ['weeds come by every tile of a big board', 'rules', 'Math.min(this.cells.length, this.data.settings.weedTilesCap)', 'this.cells.length'],
  ['weeds come on taken tiles', 'rules', 'if (this.empty(i)) empty.push(i)', 'empty.push(i)'],
  ['weeds spread onto plants', 'rules', '.filter((n) => this.empty(n))', '.filter((n) => this.cells[n].weed === null)'],
  ['a weed spreads once', 'rules', 'w.next += secs(', 'w.next += 1e6 + secs('],
  // planting, defence and the win
  ['seeds go in at the edge', 'rules', 'if (c.edge) return REFUSE(\'edge\')\n', ''],
  ['the lowest bred seed goes first', 'rules', '(bred ? h.seed.round > from.seed.round', '(bred ? h.seed.round < from.seed.round'],
  ['a fairy ring enchants nothing', 'rules', 'enchanted: c.ring', 'enchanted: false'],
  ['any bred plant grown wins', 'rules', 'if (p.round >= this.tier.rounds) won = true', 'won = true'],
  ['a win unlocks the first plant alone', 'rules', 'if (p.round >= this.tier.rounds) won = true', 'if (p.round >= this.tier.rounds) won = true\n      if (won) break'],
  ['a win leaves the weeds', 'rules', '      c.weed = null\n      this.sync(i)\n    })\n    this.pests', '      this.sync(i)\n    })\n    this.pests'],

  // readers.ts
  ['a key nobody knows is let through', 'readers', 'if (!keys.includes(k)) no(`unknown key "${k}"`)', ';'],
  ['a tier past the last', 'readers', 'tier: intIn(o, \'tier\', 1, 11),\n    difficulty', 'tier: intIn(o, \'tier\', 1, 12),\n    difficulty'],
  ['mana with a fraction', 'readers', 'if (!Number.isInteger(v)) no(`${what} must be a whole number`)', ''],
  ['a time shorter than a tick', 'readers', 'return v < TICK ? no(', 'return v < 0 ? no('],
  ['a number past a million', 'readers', '(v > MOST ? no(`${key} must be at most ${MOST}`) : v)', 'v'],
  ['a produce that is no item', 'readers', 'if (s.produce === \'\' || isItem(s.produce)) return s', 'return s'],
  ['a produce with no namespace', 'readers', 'return ITEM_ID.test(id) ? id : no(', 'return id ? id : no('],
  ['a pair listed twice', 'readers', 'if (keys.has(key) || myKeys.has(key))', 'if (myKeys.has(key))'],
  ['a child below its parents', 'readers', 'if (tier < higher) myWarnings', 'if (tier < 0) myWarnings'],
  ['a pairs file with a fault keeps its other pairs', 'readers', '        mine.push({ a, b, child: c })', '        pairs.push({ a, b, child: c })'],
  ['a tier no seeds can begin', 'readers', 'if (not !== null) warnings.push', 'if (not === \'\') warnings.push'],
  ['a round no seeds reach', 'readers', 'bestRound(four, data) >= t.rounds', 'bestRound(four, data) >= 0'],
  ['a weight with a fraction', 'readers', 'out.set(type, whole(w as number, `${key}: ${type}`, 1, MOST))', 'out.set(type, w as number)'],
  ['a starting cap past the highest', 'readers', 'for (const c of caps) if (c > maxCap) no(\'a starting cap above max_cap\')', ';'],

  // looks.ts
  ['the dry model is not looked for', 'looks', 'return drawn !== null && has(drawn)', 'return drawn === null'],
  ['a model goes by the file\'s name always', 'looks', 'const name = model === \'\' ? id : model', 'const name = id'],
  ['a model\'s own namespace is dropped', 'looks', 'colon >= 0 ? name.slice(0, colon)', 'colon >= 99 ? name.slice(0, colon)'],
  ['a name that is no path is looked for', 'looks', 'PATH.test(path)', 'true'],
  ['every stand-in is a bell', 'looks', 'HEADS[((place % 4) + 4) % 4]', 'HEADS[0]'],
  ['a colour a shade off', 'looks', 'rgb(0.22 + 0.2 *', 'rgb(0.22 + 0.21 *'],
  ['a browned colour a shade off', 'looks', '+ 3 * ((WITHERED', '+ 2 * ((WITHERED'],
  ['a name keeps its underscores', 'looks', 'path.split(/[_.-]+/)', 'path.split(/[.-]+/)'],
  ['a language key keeps its folder', 'looks', '.replaceAll(\'/\', \'.\')', ''],
]
