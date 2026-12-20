// expect TS2339: Heddle.value's number treated as text
(function () {
  var v = Heddle.value(Heddle.quantity(70), Heddle.context(level).build()).toUpperCase()
})()
