// One of each kind of station, for the row "scripted" (docs/testing.md).
StartupEvents.registry('block', event => {
  event.create('hearth_scripts:rack', 'handandhearth:stack').tool('#minecraft:pickaxes')
  event.create('hearth_scripts:heap', 'handandhearth:stack').heap().tag('minecraft:mineable/shovel')
  event.create('hearth_scripts:bench', 'handandhearth:surface').grid(3, 2).height(0.5).margin(0.125).hardness(2)
  event.create('hearth_scripts:tub', 'handandhearth:vessel').height(0.75).inset(0.0625).holds(3000).lid()
  event.create('hearth_scripts:wheel', 'handandhearth:site')
    .body(0, 0, 0, 1, 0.5, 0.75)
    .place(0.25, 0.5, 0, 0.3, 0.25, 0.3)
    .place(0, 0.5, 0, 0.2, 0.25, 0.3)
    .handle('crank', -0.3, 0.5, 0, 0.25, 0.5, 0.5)
})
