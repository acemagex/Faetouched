// priority: 100
// Stock Demand: the market's rules, with no game calls in them.
//
// This one file is run in two places: by KubeJS in the game (it fills
// global.MarketCore, which market.js uses), and by tools/market-sim.js in
// Node, which loads this same text. So the simulator tunes the rules the game
// would run, not a copy of them. Keep it plain: no KubeJS calls, no modern
// syntax Rhino might refuse (no classes, spread, optional chaining, default
// parameters or destructuring).
//
// Time is in seconds, rates in items per second, money in thousandths of a
// spur ("milli"), so cheap goods can cost less than one coin each.
(function () {
  var C = {}

  // Placeholder numbers, for testing only. The author sets the real ones.
  C.defaults = function () {
    return {
      baseRate: 1, // items per second accepted at step 1
      rate: { type: 'geometric', factor: 2 }, // how the accepted rate grows per step
      price: { type: 'geometric', factor: 1.25 }, // how the price per item grows per step
      maxStep: 8,
      holdSeconds: 600, // how long the rate must be held to step up
      holdGrowth: 1, // each step's hold time is the last one's times this
      windowSeconds: 30, // deliveries are judged once per window
      tolerance: 0.1, // a window counts as full at (1 - tolerance) of the cap
      floor: 'previous', // the baseline: 'previous' step's cap, 'current' cap, or a share of the current cap (0..1)
      onMiss: 'reset', // a window under the baseline: 'reset' to step 1, or 'drop' one step
      gap: 'pause', // the intake was not ticking (unloaded, removed): 'pause', 'reset' or 'decay'
      gapSeconds: 0, // a silence longer than this is a gap; 0 means one window
      decaySeconds: 600, // with gap 'decay': one step lost per this much silence
      saturation: { shape: 'none', quota: 0, floor: 0.25 }, // 'none' or 'hyperbolic'
    }
  }

  C.params = function (over) {
    var p = C.defaults()
    if (over) for (var k in over) p[k] = over[k]
    return p
  }

  C.grow = function (spec, step) {
    if (!spec) return 1
    if (spec.type === 'linear') return 1 + spec.add * (step - 1)
    if (spec.type === 'table') return spec.values[Math.min(step, spec.values.length) - 1]
    return Math.pow(spec.factor, step - 1)
  }

  C.capAt = function (p, step) {
    return p.baseRate * C.grow(p.rate, step)
  }

  C.priceMult = function (p, step) {
    return C.grow(p.price, step)
  }

  C.holdAt = function (p, step) {
    return p.holdSeconds * Math.pow(p.holdGrowth, step - 1)
  }

  // The rate deliveries must not fall under, once past step 1.
  C.floorAt = function (p, step) {
    if (step <= 1) return 0
    if (p.floor === 'previous') return C.capAt(p, step - 1)
    if (p.floor === 'current') return C.capAt(p, step)
    return p.floor * C.capAt(p, step)
  }

  // Items a whole window may take at this step. Never less than one.
  C.windowBudget = function (p, step) {
    return Math.max(1, Math.ceil(C.capAt(p, step) * p.windowSeconds - 1e-9))
  }

  C.saturationMult = function (p, volume) {
    var s = p.saturation
    if (!s || s.shape !== 'hyperbolic' || !(s.quota > 0)) return 1
    return Math.max(s.floor, 1 / (1 + volume / s.quota))
  }

  C.newState = function () {
    return { step: 1, held: 0, winStart: -1, winSum: 0, last: -1, period: -1, volume: 0, carry: 0, ups: 0, misses: 0, best: 1 }
  }

  function closeWindow(p, s, events) {
    var w = p.windowSeconds
    var full = s.winSum >= C.windowBudget(p, s.step) * (1 - p.tolerance) - 1e-9
    if (full) {
      s.held += w
      if (s.step < p.maxStep && s.held >= C.holdAt(p, s.step) - 1e-9) {
        s.step++
        s.held = 0
        s.ups++
        if (s.step > s.best) s.best = s.step
        events.push('up')
      }
    } else {
      s.held = 0
      if (s.step > 1 && s.winSum < C.floorAt(p, s.step) * w * (1 - p.tolerance) - 1e-9) {
        s.step = p.onMiss === 'drop' ? s.step - 1 : 1
        s.misses++
        events.push('miss')
      }
    }
    s.winStart += w
    s.winSum = 0
  }

  // One reading of one intake. `now` is the market's clock in seconds, `offered`
  // the items of this good waiting, `priceMilli` the good's price at step 1,
  // `period` the rotation period (saturation starts again when it changes).
  // Returns what to take and what to pay; the caller removes the items.
  C.sample = function (p, s, now, offered, priceMilli, period) {
    var events = []
    if (s.winStart < 0) {
      s.winStart = now
      s.last = now
    }
    var limit = p.gapSeconds > 0 ? p.gapSeconds : p.windowSeconds
    var silence = now - s.last
    if (silence > limit) {
      if (p.gap === 'reset') {
        if (s.step > 1) events.push('gap-reset')
        s.step = 1
        s.held = 0
      } else if (p.gap === 'decay') {
        var lost = Math.floor(silence / p.decaySeconds)
        if (lost > 0 && s.step > 1) events.push('gap-decay')
        s.step = Math.max(1, s.step - lost)
        s.held = 0
      }
      // 'pause': the step and the time held so far are kept.
      s.winStart = now
      s.winSum = 0
    }
    while (now >= s.winStart + p.windowSeconds) closeWindow(p, s, events)
    if (period !== s.period) {
      s.period = period
      s.volume = 0
    }

    var room = C.windowBudget(p, s.step) - s.winSum
    var accepted = Math.max(0, Math.min(Math.floor(offered), room))
    var before = C.saturationMult(p, s.volume)
    s.winSum += accepted
    s.volume += accepted
    var after = C.saturationMult(p, s.volume)
    var milli = accepted * priceMilli * C.priceMult(p, s.step) * (before + after) / 2 + s.carry
    var spurs = Math.floor(milli / 1000 + 1e-9)
    s.carry = milli - spurs * 1000
    s.last = now
    return { accepted: accepted, spurs: spurs, step: s.step, events: events }
  }

  // ----- Rotation: the same goods for everyone, from the seed and the period -----

  // Java's String.hashCode, kept inside 32 bits.
  C.hash = function (text) {
    var h = 0
    for (var i = 0; i < text.length; i++) h = ((h << 5) - h + text.charCodeAt(i)) | 0
    return h
  }

  // xorshift32: only shifts and xors, so every JavaScript engine agrees.
  C.rng = function (seed) {
    var x = seed | 0
    if (x === 0) x = 0x9e3779b9 | 0
    return function () {
      x ^= x << 13
      x ^= x >>> 17
      x ^= x << 5
      return (x >>> 0) / 4294967296
    }
  }

  // `count` goods from `pool` ({ id, weight }), heavier ones more often, never
  // one twice. The same seed text and period always give the same answer.
  C.rotation = function (pool, seedText, period, count) {
    var next = C.rng(C.hash(seedText + ':' + period))
    for (var warm = 0; warm < 8; warm++) next()
    var left = []
    for (var i = 0; i < pool.length; i++) if (pool[i].weight > 0) left.push(pool[i])
    left.sort(function (a, b) {
      return a.id < b.id ? -1 : a.id > b.id ? 1 : 0
    })
    var out = []
    while (out.length < count && left.length) {
      var total = 0
      for (var j = 0; j < left.length; j++) total += left[j].weight
      var roll = next() * total
      var at = 0
      while (at < left.length - 1 && roll >= left[at].weight) {
        roll -= left[at].weight
        at++
      }
      out.push(left[at].id)
      left.splice(at, 1)
    }
    return out
  }

  // ----- Coins -----

  C.COINS = [
    ['sun', 4096],
    ['crown', 512],
    ['cog', 64],
    ['sprocket', 16],
    ['bevel', 8],
    ['spur', 1],
  ]

  // A sum in spurs as the fewest coins: [['cog', 2], ['spur', 5]].
  C.coins = function (spurs) {
    var out = []
    var left = Math.floor(spurs)
    for (var i = 0; i < C.COINS.length; i++) {
      var n = Math.floor(left / C.COINS[i][1])
      if (n > 0) out.push([C.COINS[i][0], n])
      left -= n * C.COINS[i][1]
    }
    return out
  }

  global.MarketCore = C
})()
