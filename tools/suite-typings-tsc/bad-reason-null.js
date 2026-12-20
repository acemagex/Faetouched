// expect TS2531: Heddle.reason's answer used without a null check (it is null for a yes)
(function () {
  var rule = Heddle.condition({ type: 'chance', probability: 0.5 })
  var shout = Heddle.reason(rule, Heddle.context(level).build()).toUpperCase()
})()
