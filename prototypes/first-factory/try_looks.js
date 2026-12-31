// Never part of the pack: overlay.js --look brings it into the test client. /factorylook <#rrggbb> <tint_alpha> <alpha> <pulse>
// <brightest|dimmest|pulsing> shows the ghosts of the building modes going on in another look, held at one end of the pulse.
ServerEvents.commandRegistry(function (e) {
  var C = e.commands, A = e.arguments
  e.register(C.literal('factorylook').requires(function (s) { return s.hasPermission(2) }).then(C.argument('look', A.GREEDY_STRING.create(e)).executes(function (c) {
    var words = String(A.GREEDY_STRING.getResult(c, 'look')).split(' '), ghosts = FACTORY_FILE.ghosts
    ghosts.tint = words[0]
    ghosts.tint_alpha = Number(words[1])
    ghosts.alpha = Number(words[2])
    ghosts.pulse = words[4] == 'brightest' ? 0 : Number(words[3])
    ghosts.pulse_ticks = words[4] == 'dimmest' ? 100000000 : 50 // the world is young, so this stays at the pulse's start
    Object.keys(FACTORY_GHOSTS).forEach(function (uuid) { FACTORY_GHOSTS[uuid].sent = '' })
    return 1
  })))
  // /factorypage <makes|uses|1|2|3> <item>: opens that page of EMI (try_pages.js)
  e.register(C.literal('factorypage').requires(function (s) { return s.hasPermission(2) }).then(C.argument('page', A.GREEDY_STRING.create(e)).executes(function (c) {
    var words = String(A.GREEDY_STRING.getResult(c, 'page')).split(' ')
    c.source.getPlayerOrException().sendData('factorypage', { what: words[0], id: words[1] })
    return 1
  })))
})
