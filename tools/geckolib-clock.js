'use strict';
// GeckoLib 4.9.4's AnimationController, its clock only, for the tests that play a creature's startup script without the game
// (tools/test-leshy-leap.js, tools/test-leshy-moves.js). A held clip stays at its end. clips: the animation file's; poser: what paces.poser gives.
const assert = require('assert');

function controllerOf(clips, { read, mix }) {
  return class Controller {
    constructor(handler, mob) { Object.assign(this, { handler, mob, state: 'STOPPED', offset: 0, transition: 4, raw: null, hold: false, reset: false, just: false, justStopped: true, log: [] }); }
    transitionLength(n) { assert.ok(Number.isInteger(n) && n > 0, `a blend of ${n} ticks`); this.transition = n; }
    getAnimationState() { return this.state; }
    adjust(now) { if (!this.reset) return Math.max(now - this.offset, 0); if (this.state !== 'STOPPED') this.offset = now; this.reset = false; return 0; }
    forceAnimationReset() { this.force = true; }
    set(name, hold, now) {
      if (name === this.raw && hold === this.hold && !this.force) return;
      this.force = false;
      assert.ok(clips[name], `no clip ${name}`);
      this.log.push({ name, now, hold, blend: this.transition, from: this.raw });
      Object.assign(this, { raw: name, hold, reset: true, state: 'TRANSITIONING', just: true, from: this.pose });
    }
    frame(now, partial) {
      let t = this.adjust(now);
      if (this.state === 'TRANSITIONING' && t >= this.transition) { this.reset = true; this.state = 'RUNNING'; t = this.adjust(now); }
      this.at = t;
      this.handler({ entity: this.mob, getController: () => this, getAnimationTick: () => now, getPartialTick: () => partial, thenLoop: (n) => this.set(n, false, now), thenPlayAndHold: (n) => this.set(n, true, now) });
      if (this.just && (this.reset || this.justStopped)) { this.justStopped = false; t = this.adjust(now); }
      if (this.state === 'TRANSITIONING') this.just = false;
      const length = clips[this.raw].animation_length * 20;
      if (this.state === 'RUNNING' && t >= length) { if (this.hold) t = length; else { this.reset = true; t = this.adjust(now); } }
      this.at = t;
      const first = read(clips[this.raw], 0);
      this.pose = this.state === 'RUNNING' ? read(clips[this.raw], t / 20) : this.from ? mix(this.from, first, Math.min(1, t / this.transition)) : first;
    }
  };
}

module.exports = { controllerOf };
