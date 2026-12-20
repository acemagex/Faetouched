// expect none: Knack's script objects used the way module K's scripts and its pages use them.
(function () {
  var ids = Knack.knacks()
  var first = ids.size() > 0 ? ids.get(0) : 'mypack:surge'
  var type = Knack.toolType(stack)
  var named = type === null ? 'none' : type
  var slots = Knack.slots(stack)
  var activeSlot = slots.size() > 0 && slots.get(0).active && slots.get(0).knack !== null
  var allowed = Knack.allowed(stack, 'active')
  var carries = Knack.carries(stack, first) === true
  var runs = Knack.running(player)
  var left = runs.size() > 0 ? runs.get(0).ticksLeft : -1
  var cooldown = Knack.cooldown(player, first) + Knack.charge(player, first)
  KnackEvents.activated(function (e) { var said = e.knack + ' ' + e.slot + ' ' + e.getSlot() })
  KnackEvents.ended(function (e) { var why = e.reason === 'RAN_OUT' || e.getReason() === 'STOPPED' })
})()
