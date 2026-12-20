// expect TS2339: KnackEvents.activated is a notice: its event has no cancel
(function () {
  KnackEvents.activated(function (e) { e.cancel() })
})()
