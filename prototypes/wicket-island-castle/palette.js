// What the castle is made of. Every material is a part (wall, trim, roof ...), chosen by eye from the boards of `swatches.js`; the
// building never names a stone itself. A material is a function of the place, so that a wall is darker and mossier at its foot than
// under its roof, in patches and not in single specks.
'use strict';
const { hash3, noise3, clamp, smooth } = require('./grid.js');

/** The shapes of each family that the castle uses: a name's stairs, slab and wall. */
const SHAPES = {
  'create:cut_andesite_bricks': 'create:cut_andesite_brick', 'create:small_andesite_bricks': 'create:small_andesite_brick', 'create:cut_deepslate_bricks': 'create:cut_deepslate_brick',
  'create:small_deepslate_bricks': 'create:small_deepslate_brick', 'create:cut_calcite_bricks': 'create:cut_calcite_brick', 'create:cut_asurine_bricks': 'create:cut_asurine_brick',
  'create:polished_cut_asurine': 'create:polished_cut_asurine', 'create:polished_cut_andesite': 'create:polished_cut_andesite', 'create:polished_cut_deepslate': 'create:polished_cut_deepslate',
  'createdeco:blue_bricks': 'createdeco:blue_brick', 'createdeco:long_blue_bricks': 'createdeco:long_blue_brick', 'betternether:blue_obsidian_bricks': 'betternether:blue_obsidian_bricks',
  'betternether:blue_obsidian_tile': 'betternether:blue_obsidian_tile', 'betterend:umbralith_bricks': 'betterend:umbralith_bricks', 'betternether:cincinnasite_block': 'betternether:cincinnasite',
  'regions_unexplored:chalk_bricks': 'regions_unexplored:chalk_brick', stone_bricks: 'stone_brick', mossy_stone_bricks: 'mossy_stone_brick', deepslate_bricks: 'deepslate_brick', deepslate_tiles: 'deepslate_tile',
  'biomeswevegone:rocky_stone': 'biomeswevegone:rocky_stone', 'biomeswevegone:mossy_stone': 'biomeswevegone:mossy_stone', dark_oak_planks: 'dark_oak', spruce_planks: 'spruce', mossy_cobblestone: 'mossy_cobblestone',
  'biomeswevegone:cattail_thatch': 'biomeswevegone:cattail_thatch',
};

const TURNS = { n: 'north', s: 'south', e: 'east', w: 'west' };
const family = (of) => { if (!SHAPES[of]) throw new Error(`no stairs, slab or wall known for ${of}`); return SHAPES[of]; };
/** A stair of a family: `way` is the side its back is on (the high side), `top` turns it upside down. */
const stairs = (of, way, top = false, shape = 'straight') => `${family(of)}_stairs[facing=${TURNS[way] || way},half=${top ? 'top' : 'bottom'},shape=${shape},waterlogged=false]`;
const slab = (of, top = false) => `${family(of)}_slab[type=${top === 'double' ? 'double' : top ? 'top' : 'bottom'},waterlogged=false]`;
/** A wall's post; `on` names the sides it runs on to. */
const post = (of, on = '', up = true) => `${family(of)}_wall[up=${up},north=${on.includes('n') ? 'low' : 'none'},south=${on.includes('s') ? 'low' : 'none'},east=${on.includes('e') ? 'low' : 'none'},west=${on.includes('w') ? 'low' : 'none'},waterlogged=false]`;

/** One of a list, by weight. */
const among = (list, h) => {
  let sum = 0;
  for (const [, w] of list) sum += w;
  let at = h * sum;
  for (const [n, w] of list) if ((at -= w) < 0) return n;
  return list[list.length - 1][0];
};
/** In patches about `size` blocks wide, with a few strays. */
const patches = (list, seed, size = 5) => (x, y, z) => among(list, clamp(noise3(x, y * 1.4, z, size, seed) * 1.5 - 0.25 + (hash3(x, y, z, seed + 9) - 0.5) * 0.35, 0, 0.999));

const MAIN = patches([['create:small_andesite_bricks', 2], ['create:cut_andesite_bricks', 5], ['stone_bricks', 3], ['createdeco:blue_bricks', 1.2]], 11);
const FOOT = patches([['create:cut_deepslate_bricks', 4], ['create:small_deepslate_bricks', 2], ['deepslate_bricks', 2], ['create:polished_cut_deepslate', 1]], 12);
const MOSS = patches([['mossy_stone_bricks', 3], ['biomeswevegone:mossy_stone', 2], ['mossy_cobblestone', 1]], 13, 3);

/** How overgrown a place is, 0 to 1; set by the building (its right side is the wild one). */
let wild = () => 0;
const overgrown = (f) => { wild = f; };

const PART = {
  /** The castle's walls: deepslate at the foot, andesite above, moss where the plants are. */
  wall: (x, y, z) => {
    const up = (y - 100) / 26 + (noise3(x, y, z, 7, 31) - 0.5) * 0.9, green = wild(x, y, z) * 1.1 + (y < 104 ? 0.25 : 0);
    if (noise3(x, y, z, 4, 32) + hash3(x, y, z, 33) * 0.2 < green * 0.75) return MOSS(x, y, z);
    return up < 0.24 ? FOOT(x, y, z) : MAIN(x, y, z);
  },
  foot: FOOT,
  main: MAIN,
  moss: MOSS,
  /** Dark stone for shafts, ribs and everything that should stand back. */
  dark: patches([['create:cut_deepslate_bricks', 3], ['create:layered_deepslate', 1], ['create:small_deepslate_bricks', 2]], 14),
  /** Pale stone the colour of the moon: edges, frames, the ring. */
  trim: () => 'createdeco:long_blue_bricks',
  pale: patches([['create:cut_calcite_bricks', 4], ['regions_unexplored:chalk_bricks', 2], ['createdeco:long_blue_bricks', 2]], 15, 4),
  accent: () => 'create:cut_asurine_bricks',
  band: () => 'create:polished_cut_asurine',
  roof: patches([['betternether:blue_obsidian_bricks', 5], ['betternether:blue_obsidian_tile', 3], ['betterend:umbralith_bricks', 2]], 16, 4),
  ridge: () => 'betternether:cincinnasite_block',
  gold: () => 'betternether:cincinnasite_carved',
  beam: () => 'dark_oak_planks',
  floor: (x, y, z) => (x + z & 1) ? 'create:polished_cut_andesite' : 'create:polished_cut_calcite',
  rock: (x, y, z) => among([['biomeswevegone:rocky_stone', 4], ['stone', 2], ['andesite', 1.2], ['tuff', 1.4], ['deepslate', 2.4]], clamp(noise3(x, y * 2.2, z, 8, 21) * 1.5 - 0.25 + (78 - y) / 90 + (hash3(x, y, z, 22) - 0.5) * 0.25, 0, 0.999)),
};

/** For a roof, whose stairs must be of one family with it. */
const ofFamily = (name) => SHAPES[name] ? name : 'betternether:blue_obsidian_bricks';

const GLASS = {
  gold: 'betternether:quartz_glass_framed_yellow', blue: 'minecraft:blue_stained_glass', pale: 'betternether:quartz_glass_framed_light_blue', plain: 'yellow_stained_glass',
};
const LAMP = { gold: 'ochre_froglight[axis=y]', warm: 'shroomlight', pale: 'pearlescent_froglight[axis=y]', green: 'verdant_froglight[axis=y]', blue: 'regions_unexplored:glowing_blue_bioshroom_block' };

/** What stands in for a mod's block where the mod is missing; the build refuses a block that is in no list. */
const INSTEAD = [
  [/^create:.*andesite/, 'stone_bricks'], [/^create:.*deepslate/, 'deepslate_bricks'], [/^create:.*calcite/, 'polished_diorite'], [/^create:.*asurine/, 'prismarine_bricks'],
  [/^createdeco:.*blue/, 'polished_andesite'], [/^betternether:blue_obsidian/, 'deepslate_tiles'], [/^betterend:umbralith/, 'polished_blackstone_bricks'],
  [/^betternether:cincinnasite/, 'cut_copper'], [/^regions_unexplored:chalk/, 'calcite'], [/^biomeswevegone:rocky/, 'stone'], [/^biomeswevegone:mossy/, 'mossy_cobblestone'],
  [/^biomeswevegone:cattail_thatch/, 'hay_block'], [/^betternether:quartz_glass/, 'yellow_stained_glass'], [/^regions_unexplored:glowing_blue/, 'sea_lantern'], [/^regions_unexplored:glowing_yellow/, 'shroomlight'],
];

module.exports = { PART, SHAPES, stairs, slab, post, patches, among, ofFamily, GLASS, LAMP, INSTEAD, overgrown, wildness: (x, y, z) => wild(x, y, z), smooth };
