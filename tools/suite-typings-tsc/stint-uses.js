// expect none: Stint's script objects used the way its pages describe them (B-142).
(function () {
  var r = Stint.recordAt(level, pos)
  var key = r === null ? 'none' : r.target + ' ' + r.getFile() + ' ' + r.isReleased() + ' ' + r.memberCount
  var state = r === null ? null : r.stepState('mark')
  var deadline = r === null ? -1 : r.stepDeadline('wait') + r.getBegun()
  var other = Stint.byKey(level, key)
  var n = Stint.count(level) + (Stint.recordOf(player) === null ? 0 : 1)
  StintEvents.begun(function (e) { var who = e.player === null ? 'nobody' : 'someone'; var at = e.target + e.getRecord().getFile() })
  StintEvents.stepResolved(function (e) { var said = e.step + ' ' + e.state + ' ' + e.getReason() })
  StintEvents.completed(function (e) { var why = e.reason === 'COMPLETED' })
  StintEvents.failed(function (e) { var why = e.getDetail() })
  StintEvents.ended(function (e) { var why = e.reason === 'TARGET_GONE' || e.reason === 'RESET_BY_COMMAND' })
})()
