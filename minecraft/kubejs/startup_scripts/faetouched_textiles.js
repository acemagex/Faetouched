// Flax and wool, up to the cloth: their things and the stations they are worked at (knowledge/gameplay/textiles.md). What happens at
// each station is data/faetouched/handandhearth/, what a thing carries data/faetouched/qualia/quale/textile_*.json. All of it is a
// placeholder: plain boxes, each in the picture of its own name (assets/faetouched/textures/{item,block}/), until the author's art.

// Without Hand and Hearth there are no stations, and nothing else of it either: nobody could make it.
if (Platform.isLoaded('handandhearth')) {
  StartupEvents.registry('item', function (event) {
    ['retted_flax', 'rotten_stalks', 'scutched_flax', 'flax_fibre', 'flax_tow', 'linen_thread', 'linen_on_the_loom', 'linen',
      'washed_wool', 'lanolin', 'combed_wool', 'wool_noils', 'wool_thread', 'wool_cloth_on_the_loom', 'wool_cloth'].forEach(function (name) {
      event.create('faetouched:' + name)
    })
  })

  StartupEvents.registry('block', function (event) {
    // each by itself: one that an older Hand and Hearth does not know leaves the others as they are. A warning: an error here stops the game from starting
    function make(name, what) {
      try { what() } catch (err) { console.warn('Textiles: no ' + name + ': ' + err) }
    }
    make('retting vat', function () {
      event.create('faetouched:retting_vat', 'handandhearth:vessel').height(0.875).inset(0.0625).holds(1000).lid()
        .hardness(2).woodSoundType().tagBlock('minecraft:mineable/axe')
    })
    make('retting frame', function () {
      event.create('faetouched:retting_frame', 'handandhearth:site').body(0, 0, 0, 1, 0.125, 1)
        .place(-0.375, 0.125, 0.25, 0.2, 0.2, 0.4).place(-0.125, 0.125, 0.25, 0.2, 0.2, 0.4)
        .place(0.125, 0.125, 0.25, 0.2, 0.2, 0.4).place(0.375, 0.125, 0.25, 0.2, 0.2, 0.4)
        .place(-0.375, 0.125, -0.25, 0.2, 0.2, 0.4).place(-0.125, 0.125, -0.25, 0.2, 0.2, 0.4)
        .place(0.125, 0.125, -0.25, 0.2, 0.2, 0.4).place(0.375, 0.125, -0.25, 0.2, 0.2, 0.4)
        .hardness(1).woodSoundType().tagBlock('minecraft:mineable/axe')
    })
    make('scutching board', function () {
      event.create('faetouched:scutching_board', 'handandhearth:site').body(0, 0, 0, 0.75, 0.75, 0.375)
        .place(0, 0.75, 0, 0.4, 0.25, 0.3).handle('blade', 0.35, 0.75, 0, 0.2, 0.4, 0.3)
        .hardness(2).woodSoundType().tagBlock('minecraft:mineable/axe')
    })
    make('hackle', function () {
      event.create('faetouched:hackle', 'handandhearth:site').body(0, 0, 0, 0.875, 0.5, 0.5)
        .place(-0.15, 0.5, 0, 0.4, 0.25, 0.3).handle('stalks', 0.3, 0.5, 0, 0.25, 0.35, 0.4)
        .hardness(2).woodSoundType().tagBlock('minecraft:mineable/axe')
    })
    make('spinning wheel', function () {
      event.create('faetouched:spinning_wheel', 'handandhearth:site').body(0, 0, 0, 1, 0.5, 0.75)
        .place(0.25, 0.5, 0, 0.3, 0.25, 0.3).handle('wheel', -0.25, 0.5, 0, 0.4, 0.5, 0.4)
        .hardness(2).woodSoundType().tagBlock('minecraft:mineable/axe')
    })
    make('flax heap', function () {
      event.create('faetouched:flax_heap', 'handandhearth:stack').heap().tool('#c:tools/shear')
        .hardness(0.5).grassSoundType()
    })
    make('linen laid out', function () {
      event.create('faetouched:linen_laid_out', 'handandhearth:stack').heap().tool('#c:tools/shear')
        .hardness(0.5).soundType('wool')
    })
    make('wool heap', function () {
      event.create('faetouched:wool_heap', 'handandhearth:stack').heap().tool('#c:tools/shear')
        .hardness(0.5).soundType('wool')
    })
    make('wool cloth laid out', function () {
      event.create('faetouched:wool_cloth_laid_out', 'handandhearth:stack').heap().tool('#c:tools/shear')
        .hardness(0.5).soundType('wool')
    })
  })
}
