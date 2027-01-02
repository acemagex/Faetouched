// The place from which the picture is painted and from which the flight begins, so that picture and castle are one.
'use strict';

const SCREEN = 360; // the picture's height in painted pixels, at 720, 1080 and 1440 alike
const FOCAL = 270; // painted pixels to a block that is one block away
const EYE = { x: 0.5, y: 128, z: 216, yaw: 180, pitch: 0 };
/** How far the eye looks up, in the game's degrees (below 0 is up). A level look keeps every upright line upright. */
EYE.pitch = 0;
EYE.fov = 2 * Math.atan(SCREEN / 2 / FOCAL) * 180 / Math.PI;

/** Where a place of the world is painted, on a picture of that width, and how many painted pixels a block is there. */
function painted(x, y, z, wide = 640) {
  const deep = EYE.z - z, size = FOCAL / deep;
  return { px: wide / 2 + (x - EYE.x) * size, py: SCREEN / 2 - (y - EYE.y) * size, size };
}

/** Views for judging the whole: each a place, a look, and the light. */
const NIGHT = { how: 'shader', sky: [[-1, [6, 9, 26]], [-0.05, [30, 38, 86]], [0.25, [14, 20, 54]], [1, [5, 7, 22]]], fog: { from: 130, to: 620, colour: [30, 40, 92], most: 0.75 }, moon: [-0.35, 0.62, 0.7], expose: 1.5 };
const VIEWS = {
  front: { ...EYE }, moon: { x: 7.5, y: 186, z: 20, yaw: 180, pitch: -7, fov: 60 },
  above: { x: -150, y: 300, z: 190, yaw: 218, pitch: 38, fov: 50 },
  east: { x: 300, y: 160, z: 20, yaw: 97, pitch: 7, fov: 50 },
  west: { x: -300, y: 170, z: 10, yaw: -96, pitch: 8, fov: 50 },
  back: { x: 120, y: 190, z: -290, yaw: 24, pitch: 11, fov: 50 },
  under: { x: 190, y: 34, z: 160, yaw: 128, pitch: -16, fov: 55 },
  plan: { x: 0.5, y: 560, z: -19, yaw: 180, pitch: 89.9, fov: 30 },
  gate: { x: 0.5, y: 103, z: 84, yaw: 180, pitch: -18, fov: 70 },
  hall: { x: 0.5, y: 103, z: 40, yaw: 180, pitch: -9, fov: 75 },
  door: { x: 0.5, y: 102.62, z: 6, yaw: 180, pitch: 0, fov: 70 },
  back_hall: { x: 0.5, y: 115, z: 1, yaw: 0, pitch: 4, fov: 75 },
  well: { x: 11.5, y: 104, z: -8, yaw: 140, pitch: -2, fov: 85 },
  table: { x: 12, y: 117, z: -10, yaw: 130, pitch: 2, fov: 85 },
  library: { x: -38.5, y: 103, z: 21, yaw: 155, pitch: -12, fov: 85 },
  tavern: { x: 9, y: 102.6, z: -62.5, yaw: 140, pitch: -2, fov: 85 },
  tower: { x: -57, y: 110, z: 44, yaw: 130, pitch: 0, fov: 90 },
  gallery: { x: -24, y: 110.6, z: 39.5, yaw: 90, pitch: 2, fov: 75 },
  cradle: { x: 17, y: 163, z: -14, yaw: 90, pitch: -14, fov: 85 },
  forecourt: { x: 15, y: 104, z: 59, yaw: 125, pitch: -14, fov: 80 },
  gallery_wood: { x: -48, y: 103, z: 52, yaw: 80, pitch: 2, fov: 80 },
  grotto: { x: 0.5, y: 84, z: 64, yaw: 180, pitch: 3, fov: 62 }, pond: { x: -7, y: 80.6, z: 48, yaw: -70, pitch: -8, fov: 80 }, balcony: { x: 0.5, y: 90.6, z: 44, yaw: 0, pitch: 28, fov: 85 },
  lake: { x: 26, y: 94, z: 84, yaw: 120, pitch: 16, fov: 85 }, landing: { x: -24, y: 81.6, z: 66, yaw: -75, pitch: 2, fov: 85 }, mill: { x: -84, y: 97, z: 90, yaw: -155, pitch: 6, fov: 75 }, millroom: { x: -71, y: 98.6, z: 63, yaw: 60, pitch: 4, fov: 90 },
  crag: { x: 70, y: 106, z: 86, yaw: -140, pitch: 4, fov: 75 }, cave: { x: 105, y: 97.6, z: 38, yaw: 50, pitch: -4, fov: 90 }, rotunda: { x: 104, y: 117, z: 22, yaw: -45, pitch: -8, fov: 85 }, tarn: { x: -58, y: 107, z: -93, yaw: 130, pitch: 10, fov: 80 }, bridge: { x: 14, y: 83, z: 81, yaw: 105, pitch: 4, fov: 80 }, southwest: { x: -150, y: 128, z: 150, yaw: -130, pitch: 16, fov: 60 }, southeast: { x: 150, y: 128, z: 140, yaw: 130, pitch: 12, fov: 60 },
  north: { x: 20, y: 150, z: -230, yaw: 4, pitch: 16, fov: 65 },
  north_court: { x: -12, y: 105, z: -57, yaw: -25, pitch: -12, fov: 85 },
  pool: { x: 77, y: 107, z: -33, yaw: -60, pitch: 20, fov: 80 },
  stones: { x: 24, y: 103, z: -105, yaw: 180, pitch: 5, fov: 80 },
  islet: { x: -96, y: 104, z: -24, yaw: 85, pitch: -3, fov: 75 },
  below: { x: -60, y: 46, z: 90, yaw: -160, pitch: -24, fov: 80 },
  west_court: { x: -24, y: 106, z: 34, yaw: 165, pitch: -14, fov: 75 },
};

module.exports = { EYE, SCREEN, FOCAL, painted, VIEWS, NIGHT };
