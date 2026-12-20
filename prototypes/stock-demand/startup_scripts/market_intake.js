// Stock Demand prototype: the intake block.
// A plain block with a 27-slot inventory that hoppers, funnels and belts can
// fill from any side. The server script (market.js) reads it once a second.
// Written from the KubeJS 2101.7.2 jar and not yet run in game: the README's
// Part 1 says what to check first. The block has no texture or model here, so
// it shows as the missing-texture cube until the author draws one.

StartupEvents.registry('block', e => {
  e.create('faetouched:market_intake')
    .displayName('Market Intake')
    .hardness(2)
    .blockEntity(info => {
      // Unconfirmed: whether a JS array of side names is accepted here. If the
      // log refuses it, use Direction.ALL_SET (DirectionWrapper has that field).
      info.inventory('goods', ['down', 'up', 'north', 'south', 'west', 'east'], 9, 3)
      info.rightClickOpensInventory('goods')
      info.serverTicking()
      info.tickFrequency(20)
    })
})
