// expect TS2345: a position given as text, which KubeJS's BlockPos wrapper refuses in game (the B-120 probe)
(function () {
  Heddle.context(level).position('nowhere')
})()
