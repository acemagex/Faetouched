// The place from which the real castle looks like the painted one, and the way from a painted pixel to a place in the world.
'use strict';

/** The picture of `Night`: the water begins at 0.66 of its height, the castle's sheet is 256 wide with its foot at row 198. */
const SHORE = 0.66, MIDDLE = 128, FOOT = 198;

const WATER = 95; // the height of the water's surface
const GATE = 24; // the gate's plane, looked at from the south
const BLOCK = 2; // painted pixels to a block, in the gate's plane
const AWAY = 170; // from the eye to the gate
const EYE = { x: 2.25, y: WATER + 4, z: GATE + AWAY };
const SCREEN = 360; // the picture's height in painted pixels, at 720, 1080 and 1440 alike
const FOCAL = AWAY * BLOCK;
/** How the eye looks up, so that the painted foot of the castle is the water's surface in the gate's plane. */
const UP = Math.atan((SHORE - 0.5) * SCREEN / FOCAL) - Math.atan((EYE.y - WATER) / AWAY);
const FOV = 2 * Math.atan(SCREEN / 2 / FOCAL);

/** The world's place that is painted at (px, py), at that depth, and how many blocks a painted pixel is there. */
function place(px, py, z) {
  const u = (px - MIDDLE) / FOCAL, w = -((py - FOOT) + (SHORE - 0.5) * SCREEN) / FOCAL;
  const t = (EYE.z - z) / (Math.cos(UP) - w * Math.sin(UP));
  return { x: EYE.x + u * t, y: EYE.y + (Math.sin(UP) + w * Math.cos(UP)) * t, size: t / FOCAL };
}

/** Where a place of the world is painted. */
function painted(x, y, z) {
  const dx = x - EYE.x, dy = y - EYE.y, dz = EYE.z - z;
  const deep = dz * Math.cos(UP) + dy * Math.sin(UP);
  return { px: MIDDLE + FOCAL * dx / deep, py: FOOT - (SHORE - 0.5) * SCREEN - FOCAL * (dy * Math.cos(UP) - dz * Math.sin(UP)) / deep, deep };
}

/** The painted moon as a ball far behind the castle: its middle, its radius, and how many blocks a painted pixel is there. */
const MOON = (() => {
  const z = -178, { x, y, size } = place(199.6, 43, z);
  return { x: Math.round(x), y: Math.round(y), z, radius: 23.3 * size, size };
})();

module.exports = { SHORE, FOOT, WATER, GATE, EYE, UP, FOV, FOCAL, SCREEN, MOON, place, painted };
