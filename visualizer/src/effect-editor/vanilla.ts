// The names of vanilla 1.21.1's particle pictures (textures/particle/) and
// particles (particles/), from the client's jar: names to suggest, no pictures.
// The pack's and the suite's own are read from their folders (disk.ts).
const ids = (words: string): readonly string[] => words.trim().split(/\s+/).map((w) => `minecraft:${w}`)

export const VANILLA_SPRITES = ids(`
  angry big_smoke_0 big_smoke_1 big_smoke_10 big_smoke_11 big_smoke_2 big_smoke_3 big_smoke_4 big_smoke_5 big_smoke_6
  big_smoke_7 big_smoke_8 big_smoke_9 bubble bubble_pop_0 bubble_pop_1 bubble_pop_2 bubble_pop_3 bubble_pop_4 cherry_0
  cherry_1 cherry_10 cherry_11 cherry_2 cherry_3 cherry_4 cherry_5 cherry_6 cherry_7 cherry_8 cherry_9 critical_hit
  damage drip_fall drip_hang drip_land effect_0 effect_1 effect_2 effect_3 effect_4 effect_5 effect_6 effect_7
  enchanted_hit explosion_0 explosion_1 explosion_10 explosion_11 explosion_12 explosion_13 explosion_14 explosion_15
  explosion_2 explosion_3 explosion_4 explosion_5 explosion_6 explosion_7 explosion_8 explosion_9 flame flash generic_0
  generic_1 generic_2 generic_3 generic_4 generic_5 generic_6 generic_7 glint glitter_0 glitter_1 glitter_2 glitter_3
  glitter_4 glitter_5 glitter_6 glitter_7 glow goldheart_0 goldheart_1 goldheart_2 gust_0 gust_1 gust_10 gust_11 gust_2
  gust_3 gust_4 gust_5 gust_6 gust_7 gust_8 gust_9 heart infested lava nautilus note ominous_spawning raid_omen
  sculk_charge_0 sculk_charge_1 sculk_charge_2 sculk_charge_3 sculk_charge_4 sculk_charge_5 sculk_charge_6
  sculk_charge_pop_0 sculk_charge_pop_1 sculk_charge_pop_2 sculk_charge_pop_3 sculk_soul_0 sculk_soul_1 sculk_soul_10
  sculk_soul_2 sculk_soul_3 sculk_soul_4 sculk_soul_5 sculk_soul_6 sculk_soul_7 sculk_soul_8 sculk_soul_9 sga_a sga_b
  sga_c sga_d sga_e sga_f sga_g sga_h sga_i sga_j sga_k sga_l sga_m sga_n sga_o sga_p sga_q sga_r sga_s sga_t sga_u sga_v
  sga_w sga_x sga_y sga_z shriek small_gust_0 small_gust_1 small_gust_2 small_gust_3 small_gust_4 small_gust_5
  small_gust_6 sonic_boom_0 sonic_boom_1 sonic_boom_10 sonic_boom_11 sonic_boom_12 sonic_boom_13 sonic_boom_14
  sonic_boom_15 sonic_boom_2 sonic_boom_3 sonic_boom_4 sonic_boom_5 sonic_boom_6 sonic_boom_7 sonic_boom_8 sonic_boom_9
  soul_0 soul_1 soul_10 soul_2 soul_3 soul_4 soul_5 soul_6 soul_7 soul_8 soul_9 soul_fire_flame spark_0 spark_1 spark_2
  spark_3 spark_4 spark_5 spark_6 spark_7 spell_0 spell_1 spell_2 spell_3 spell_4 spell_5 spell_6 spell_7 splash_0
  splash_1 splash_2 splash_3 sweep_0 sweep_1 sweep_2 sweep_3 sweep_4 sweep_5 sweep_6 sweep_7 trial_omen
  trial_spawner_detection_0 trial_spawner_detection_1 trial_spawner_detection_2 trial_spawner_detection_3
  trial_spawner_detection_4 trial_spawner_detection_ominous_0 trial_spawner_detection_ominous_1
  trial_spawner_detection_ominous_2 trial_spawner_detection_ominous_3 trial_spawner_detection_ominous_4 vault_connection
  vibration
`)

export const VANILLA_PARTICLES = ids(`
  ambient_entity_effect angry_villager ash bubble bubble_column_up bubble_pop campfire_cosy_smoke campfire_signal_smoke
  cherry_leaves cloud composter crimson_spore crit current_down damage_indicator dolphin dragon_breath
  dripping_dripstone_lava dripping_dripstone_water dripping_honey dripping_lava dripping_obsidian_tear dripping_water
  dust dust_color_transition dust_plume effect egg_crack electric_spark enchant enchanted_hit end_rod entity_effect
  explosion falling_dripstone_lava falling_dripstone_water falling_dust falling_honey falling_lava falling_nectar
  falling_obsidian_tear falling_spore_blossom falling_water firework fishing flame flash glow glow_squid_ink gust
  happy_villager heart infested instant_effect landing_honey landing_lava landing_obsidian_tear large_smoke lava mycelium
  nautilus note ominous_spawning poof portal raid_omen rain reverse_portal scrape sculk_charge sculk_charge_pop
  sculk_soul shriek small_flame small_gust smoke sneeze snowflake sonic_boom soul soul_fire_flame spit splash
  spore_blossom_air squid_ink sweep_attack totem_of_undying trial_omen trial_spawner_detection
  trial_spawner_detection_ominous underwater vault_connection vibration warped_spore wax_off wax_on white_ash white_smoke
  witch
`)
