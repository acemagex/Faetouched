// priority: 0
// Stock Demand prototype: the market around the rules in market_core.js.
//
// What it does: every second each Market Intake block takes what the market
// accepts of today's goods from its inventory, and the block's placer is paid
// into their Numismatics bank account. The demand is the same for everyone and
// comes from the world seed and the game time, so a restart cannot reroll it.
// `/market` shows the goods, the prices and your steps.
//
// Written from the installed jars and not yet run in game. Lines marked
// UNCONFIRMED are the ones the README's test plan checks first. Every number
// and every good below is a placeholder for testing, not a design decision.

const Market = global.MarketCore

// ----- Test settings (placeholders) -----

const MARKET = {
  rules: Market.params({
    baseRate: 0.2, // overridden per good below
    holdSeconds: 120, // short, so a test climbs in minutes
    windowSeconds: 20,
    maxStep: 6,
    gap: 'reset',
  }),
  periodTicks: 6000, // how long one set of demands lasts: 5 minutes for the test
  slots: 2, // goods asked for at once
  rotate: true, // false: every good in the pool is always bought
  // Vanilla goods only, so the test needs nothing from the pack's chains.
  // price: thousandths of a spur per item at step 1. rate: items per second at step 1.
  pool: [
    { id: 'bread', item: 'minecraft:bread', weight: 3, price: 2000, rate: 0.2 },
    { id: 'iron', item: 'minecraft:iron_ingot', weight: 2, price: 4000, rate: 0.2 },
    { id: 'paper', item: 'minecraft:paper', weight: 3, price: 500, rate: 0.5 },
    { id: 'glass', item: 'minecraft:glass', weight: 2, price: 250, rate: 1 },
  ],
}

// ----- State: kept in memory, written to the server's saved data now and then -----

const SAVE_KEY = 'faetouched_market'
let state = null // { ratchets: { '<owner>|<good>': {...} }, owed: { '<owner>': spurs }, names: { '<owner>': name } }
let dirty = false

function loadState(server) {
  if (state) return state
  state = { ratchets: {}, owed: {}, names: {} }
  try {
    // UNCONFIRMED: reading a string back out of persistentData.
    const text = server.persistentData.getString(SAVE_KEY)
    if (text && text.length > 2) state = JSON.parse(text)
  } catch (err) {
    console.error('[market] could not read saved state, starting fresh: ' + err)
  }
  return state
}

function saveState(server) {
  if (!state || !dirty) return
  server.persistentData.putString(SAVE_KEY, JSON.stringify(state))
  dirty = false
}

// ----- The clock and the rotation -----

// Overworld game time: it is saved with the world, and sleeping does not move it.
function nowTicks(server) {
  return server.overworld().getGameTime() // UNCONFIRMED spelling: overworld() or .overworld
}

function period(server) {
  return Math.floor(nowTicks(server) / MARKET.periodTicks)
}

let cachedPeriod = -1
let cachedGoods = []

function goodsNow(server) {
  const p = period(server)
  if (p !== cachedPeriod) {
    cachedPeriod = p
    if (MARKET.rotate) {
      const seed = String(server.overworld().getSeed())
      const ids = Market.rotation(MARKET.pool, seed, p, MARKET.slots)
      cachedGoods = MARKET.pool.filter(g => ids.indexOf(g.id) >= 0)
    } else {
      cachedGoods = MARKET.pool
    }
  }
  return cachedGoods
}

function rulesFor(good) {
  const p = Market.params(MARKET.rules)
  p.baseRate = good.rate
  return p
}

// ----- The intake: one reading a second per block -----

BlockEvents.blockEntityTick('faetouched:market_intake', event => {
  const server = event.level.server
  const st = loadState(server)
  const entity = event.block.entity
  if (!entity.placerId) return // placed by a machine: nobody to pay
  const owner = String(entity.placerId)
  const inv = entity.attachments.get('goods') // UNCONFIRMED: or event.block.inventory
  const now = Math.floor(nowTicks(server) / 20)
  const per = period(server)

  goodsNow(server).forEach(good => {
    const key = owner + '|' + good.id
    let ratchet = st.ratchets[key]
    const offered = inv.count(good.item)
    // No reading is stored for a good nobody has ever delivered.
    if (!ratchet && offered === 0) return
    if (!ratchet) ratchet = st.ratchets[key] = Market.newState()

    const result = Market.sample(rulesFor(good), ratchet, now, offered, good.price, per)
    dirty = true
    if (result.accepted > 0) takeItems(inv, good.item, result.accepted)
    if (result.spurs > 0) st.owed[owner] = (st.owed[owner] || 0) + result.spurs
    result.events.forEach(what => tellOwner(server, owner, good, what, result.step))
  })
})

function takeItems(inv, item, amount) {
  let left = amount
  for (let slot = 0; slot < inv.slots && left > 0; slot++) {
    const stack = inv.getStackInSlot(slot)
    if (stack.isEmpty() || String(stack.id) !== item) continue
    left -= inv.extractItem(slot, left, false).count
  }
  if (left > 0) console.error('[market] could not take ' + left + ' of ' + item)
}

function tellOwner(server, owner, good, what, step) {
  const player = server.getPlayer(owner) // a UUID as text is accepted (PlayerSelector.wrap)
  if (!player) return
  if (what === 'up') player.tell(Text.green('Market: ' + good.id + ' rose to step ' + step + '.'))
  else player.tell(Text.red('Market: ' + good.id + ' fell to step ' + step + '.'))
}

// ----- Paying out: every 5 seconds, to owners who are online -----

ServerEvents.tick(event => {
  const server = event.server
  if (server.tickCount % 100 !== 0 || !state) return
  Object.keys(state.owed).forEach(owner => {
    const spurs = state.owed[owner]
    if (!(spurs > 0)) return
    const player = server.getPlayer(owner)
    if (!player) return // paid when they are next online
    // Numismatics 1.1.0: /numismatics pay <player> <amount> [coin], permission level 2.
    // With no coin named the amount is in spurs (PayCommand's two-argument form uses Coin.SPUR).
    server.runCommandSilent('numismatics pay ' + player.username + ' ' + spurs)
    state.owed[owner] = 0
    dirty = true
  })
  if (server.tickCount % 1200 === 0) saveState(server)
})

ServerEvents.unloaded(event => saveState(event.server))

// ----- The display, for now: a command -----

ServerEvents.basicPublicCommand('market', event => {
  const server = event.level.server
  const st = loadState(server)
  const owner = String(event.player.uuid)
  const ticksLeft = MARKET.periodTicks - (nowTicks(server) % MARKET.periodTicks)
  event.respond(Text.gold('The market asks for (' + Math.ceil(ticksLeft / 1200) + ' min left):'))
  goodsNow(server).forEach(good => {
    const ratchet = st.ratchets[owner + '|' + good.id]
    const step = ratchet ? ratchet.step : 1
    const rules = rulesFor(good)
    const perItem = good.price * Market.priceMult(rules, step) / 1000
    event.respond(Text.of(
      '  ' + good.item + ': step ' + step + ', up to ' + Market.capAt(rules, step).toFixed(2) +
      ' a second, ' + perItem.toFixed(2) + ' spurs each' +
      (ratchet ? ', held ' + ratchet.held + ' of ' + Market.holdAt(rules, step) + ' s' : '')
    ))
  })
  const owed = st.owed[owner] || 0
  if (owed > 0) event.respond(Text.gray('  Waiting to be paid: ' + owed + ' spurs'))
})
