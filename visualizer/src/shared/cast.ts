// Cast & places planner (B-198): shared entry kinds, field definitions,
// Zod schemas, progress helpers and mutation logic. Shared by the dev server
// (vite.config.ts reads and writes visualizer/cast-and-places.json) and the
// browser app (src/lib/cast-store.ts and src/tabs/cast.tsx).
//
// Field definitions live here with stable IDs; visualizer/cast-and-places.json
// stores only the entries and the author's answers under those IDs, so adding
// or refining fields later never requires migrating the data file.
import { z } from 'zod'

// --- Entry kinds ---------------------------------------------------------------------------

export const ENTRY_KINDS = [
  'mob',
  'ambient',
  'boss',
  'mount',
  'npc',
  'event',
  'faction',
  'structure',
  'biome',
  'feature',
  'rule',
] as const

export const EntryKind = z.enum(ENTRY_KINDS)
export type EntryKind = z.infer<typeof EntryKind>

export interface KindMeta {
  id: EntryKind
  label: string
  shortLabel: string
  description: string
}

export const KIND_META: Record<EntryKind, KindMeta> = {
  mob: {
    id: 'mob',
    label: 'Mob',
    shortLabel: 'Mob',
    description: 'Hostile, neutral, or undecided creature (EntityJS / KubeJS).',
  },
  ambient: {
    id: 'ambient',
    label: 'Passive / Ambient',
    shortLabel: 'Ambient',
    description: 'Non-combat creature with ambient, capture, or offering behaviour.',
  },
  boss: {
    id: 'boss',
    label: 'Boss',
    shortLabel: 'Boss',
    description: 'Major fight with boss bar, phases, counters, arena and rewards.',
  },
  mount: {
    id: 'mount',
    label: 'Tameable / Mount',
    shortLabel: 'Mount',
    description: 'Adds taming, mount/pet abilities, recall and care fields (combine with Mob or Ambient).',
  },
  npc: {
    id: 'npc',
    label: 'NPC',
    shortLabel: 'NPC',
    description: 'Interactable character (Easy NPC): body pipeline, quests, trades and dialogue.',
  },
  event: {
    id: 'event',
    label: 'Event',
    shortLabel: 'Event',
    description: 'World-triggered encounter: weather/moon trigger, world cap, despawn and warding.',
  },
  faction: {
    id: 'faction',
    label: 'Faction / Court',
    shortLabel: 'Faction',
    description: 'Court or faction: realm, members, territory rules and story role.',
  },
  structure: {
    id: 'structure',
    label: 'Structure',
    shortLabel: 'Structure',
    description: 'Built location or dungeon (Structure Dev / jigsaw): placement, layout, rules and loot.',
  },
  biome: {
    id: 'biome',
    label: 'Biome',
    shortLabel: 'Biome',
    description: 'Custom or themed biome: layer, terrain, flora, rarity and inhabitants.',
  },
  feature: {
    id: 'feature',
    label: 'World Feature',
    shortLabel: 'Feature',
    description: 'World feature, dungeon entrance, or gating hazard (rings, mists, hidden doors).',
  },
  rule: {
    id: 'rule',
    label: 'Shared Rule',
    shortLabel: 'Rule',
    description: 'Cross-cutting rule that applies across multiple entries.',
  },
}

/** Sidebar display groups for default order. Every entry lands in exactly one group. */
export const SIDEBAR_GROUPS = [
  { id: 'factions', label: 'Factions' },
  { id: 'rules', label: 'Shared rules' },
  { id: 'bosses', label: 'Bosses' },
  { id: 'npcs', label: 'NPCs' },
  { id: 'mobs', label: 'Mobs & creatures' },
  { id: 'places', label: 'Places & features' },
] as const

export type SidebarGroupId = (typeof SIDEBAR_GROUPS)[number]['id']

/** Picks one primary sidebar group for an entry so multi-kind entries are listed once. */
export function sidebarGroupOf(kinds: readonly EntryKind[]): SidebarGroupId {
  if (kinds.includes('faction')) return 'factions'
  if (kinds.includes('rule')) return 'rules'
  if (kinds.includes('boss')) return 'bosses'
  if (kinds.includes('npc')) return 'npcs'
  if (kinds.includes('mob') || kinds.includes('ambient') || kinds.includes('mount') || kinds.includes('event')) return 'mobs'
  return 'places'
}

// --- Field definitions ---------------------------------------------------------------------

export type FieldControl = 'text' | 'textarea' | 'select' | 'multiselect' | 'boolean' | 'number'

export interface FieldOption {
  value: string
  label: string
}

export const SECTION_IDS = [
  'context',
  'rule',
  'faction',
  'appearance',
  'spawning',
  'combat',
  'ambient',
  'boss',
  'mount',
  'event',
  'drops',
  'npc',
  'structure',
  'biome',
  'feature',
] as const

export type SectionId = (typeof SECTION_IDS)[number]

export const SECTION_META: Record<SectionId, { title: string; subtitle?: string }> = {
  context: { title: 'Progression & context' },
  rule: { title: 'Shared rule specification' },
  faction: { title: 'Faction & court' },
  appearance: { title: 'Appearance & art' },
  spawning: { title: 'Spawning & movement' },
  combat: { title: 'Behaviour & combat' },
  ambient: { title: 'Ambient & non-combat' },
  boss: { title: 'Boss mechanics' },
  mount: { title: 'Taming, mount & pet' },
  event: { title: 'Event & warding rules' },
  drops: { title: 'Drops & rewards' },
  npc: { title: 'NPC role, quests & dialogue' },
  structure: { title: 'Structure & dungeon' },
  biome: { title: 'Biome & worldgen' },
  feature: { title: 'World feature & gating' },
}

export interface FieldDef {
  id: string
  section: SectionId
  label: string
  type: FieldControl
  kinds: readonly EntryKind[]
  hint?: string
  placeholder?: string
  optional?: boolean
  options?: readonly FieldOption[]
  min?: number
  max?: number
  step?: number
  rows?: number
}

const WORLD_KINDS: readonly EntryKind[] = ['mob', 'ambient', 'boss', 'npc', 'event', 'faction', 'structure', 'biome', 'feature']
const CREATURE_KINDS: readonly EntryKind[] = ['mob', 'ambient', 'boss']
const COMBAT_KINDS: readonly EntryKind[] = ['mob', 'boss']
const VISUAL_ENTITY_KINDS: readonly EntryKind[] = ['mob', 'ambient', 'boss', 'npc']

/**
 * Every field the form can show, in display order.
 * Add new fields here with a fresh stable ID; existing JSON entries work unchanged.
 */
export const CAST_FIELDS: readonly FieldDef[] = [
  // --- Context & progression ---
  {
    id: 'act',
    section: 'context',
    label: 'Progression act',
    type: 'select',
    kinds: WORLD_KINDS,
    hint: 'When the player first encounters or accesses this (lines up with the vision’s four stages).',
    options: [
      { value: 'act_1', label: 'Act 1 — Survival' },
      { value: 'act_2', label: 'Act 2 — The Merchant' },
      { value: 'act_3', label: 'Act 3 — The Nobility' },
      { value: 'act_4', label: 'Act 4 — The War' },
      { value: 'any', label: 'Any / from the start' },
      { value: 'spans', label: 'Spans multiple acts' },
    ],
  },
  {
    id: 'access_gate',
    section: 'context',
    label: 'Access / unlock gate',
    type: 'text',
    kinds: WORLD_KINDS,
    hint: 'What gates access (AStages stage, quest, key item, equipment, or none).',
    placeholder: 'e.g. Act 3 stage, special equipment, optional NPC quest…',
  },
  {
    id: 'dimensions',
    section: 'context',
    label: 'Dimension',
    type: 'multiselect',
    kinds: WORLD_KINDS,
    hint: 'Where this exists or can occur.',
    options: [
      { value: 'overworld', label: 'Overworld' },
      { value: 'nether', label: 'Nether' },
      { value: 'end', label: 'End' },
      { value: 'other', label: 'Other / special' },
    ],
  },
  {
    id: 'summary',
    section: 'context',
    label: 'Design intent & extra notes',
    type: 'textarea',
    kinds: [...WORLD_KINDS, 'rule'],
    optional: true,
    rows: 2,
    hint: 'Role in the pack, vibe, or anything that does not fit the specific fields below.',
  },

  // --- Shared rule ---
  {
    id: 'rule_scope',
    section: 'rule',
    label: 'Applies to',
    type: 'textarea',
    kinds: ['rule'],
    rows: 2,
    hint: 'Which entries, kinds, or situations this rule governs.',
  },
  {
    id: 'rule_trigger',
    section: 'rule',
    label: 'Trigger & conditions',
    type: 'textarea',
    kinds: ['rule'],
    rows: 2,
    hint: 'Exact condition, timer, distance, or act that activates this rule.',
  },
  {
    id: 'rule_behaviour',
    section: 'rule',
    label: 'Exact behaviour',
    type: 'textarea',
    kinds: ['rule'],
    rows: 4,
    hint: 'Step-by-step mechanics to implement: states, numbers, effects and end condition.',
  },
  {
    id: 'rule_exceptions',
    section: 'rule',
    label: 'Exceptions & implementation notes',
    type: 'textarea',
    kinds: ['rule'],
    optional: true,
    rows: 2,
    hint: 'Edge cases, overrides on specific entries, or preferred implementation path.',
  },

  // --- Faction / court ---
  {
    id: 'faction_disposition',
    section: 'faction',
    label: 'Default disposition',
    type: 'select',
    kinds: ['faction'],
    hint: 'How faction members treat the player by default.',
    options: [
      { value: 'friendly', label: 'Friendly / interactable' },
      { value: 'neutral', label: 'Neutral / formal' },
      { value: 'hostile', label: 'Aggressive / non-interactable' },
      { value: 'mixed', label: 'Mixed (e.g. hostile troops, peaceful leader)' },
    ],
  },
  {
    id: 'faction_members',
    section: 'faction',
    label: 'Leadership & members',
    type: 'textarea',
    kinds: ['faction'],
    rows: 3,
    hint: 'Named rulers, nobles, servants and rank-and-file mobs in this faction.',
  },
  {
    id: 'faction_territory',
    section: 'faction',
    label: 'Home structures & territory rules',
    type: 'textarea',
    kinds: ['faction'],
    rows: 3,
    hint: 'Castles, dungeons, or biomes they occupy, plus protection or combat rules inside them.',
  },
  {
    id: 'faction_story_role',
    section: 'faction',
    label: 'Progression & quest role',
    type: 'textarea',
    kinds: ['faction'],
    rows: 3,
    hint: 'Milestone contracts, side quests, profession tie-ins, or progression gates this faction drives.',
  },

  // --- Appearance & art ---
  {
    id: 'appearance',
    section: 'appearance',
    label: 'Look, silhouette & variants',
    type: 'textarea',
    kinds: VISUAL_ENTITY_KINDS,
    rows: 2,
    hint: 'Visual design, rough size (tiny, humanoid, large), colours/variants, glow or translucency, held gear.',
  },
  {
    id: 'npc_body',
    section: 'appearance',
    label: 'NPC body pipeline',
    type: 'select',
    kinds: ['npc'],
    hint: 'Easy NPC supports built-in types with custom skins, Doppler (existing mob model), or Blockbench via Easy Model Entities.',
    options: [
      { value: 'builtin_skin', label: 'Built-in Easy NPC type + custom skin' },
      { value: 'doppler', label: 'Doppler (borrows an existing mob model)' },
      { value: 'eme_model', label: 'Custom Blockbench model (Easy Model Entities)' },
      { value: 'entityjs', label: 'Custom EntityJS + GeckoLib entity' },
    ],
  },
  {
    id: 'art_notes',
    section: 'appearance',
    label: 'Animations & audio cues',
    type: 'text',
    kinds: VISUAL_ENTITY_KINDS,
    optional: true,
    hint: 'Key animations (telegraph, bow, vanish, flight) and sound cues needed.',
    placeholder: 'e.g. scream telegraph, bowing animation, ambient chime…',
  },

  // --- Spawning & movement ---
  {
    id: 'spawn_method',
    section: 'spawning',
    label: 'How it spawns',
    type: 'select',
    kinds: CREATURE_KINDS,
    hint: 'Natural biome spawn, structure/spawner resident, world event, or player-summoned.',
    options: [
      { value: 'natural', label: 'Natural biome spawn' },
      { value: 'structure', label: 'Inside / guarding a structure' },
      { value: 'event', label: 'World event / condition' },
      { value: 'summoned', label: 'Summoned / triggered by player' },
      { value: 'mixed', label: 'Multiple ways' },
    ],
  },
  {
    id: 'habitat',
    section: 'spawning',
    label: 'Biomes, structures & conditions',
    type: 'textarea',
    kinds: CREATURE_KINDS,
    rows: 2,
    hint: 'Biomes, structures, depth, water, light level, time of day, weather, or nearby blocks (like exposed ore).',
  },
  {
    id: 'rarity_group',
    section: 'spawning',
    label: 'Rarity & group size',
    type: 'text',
    kinds: CREATURE_KINDS,
    hint: 'Common / rare / unique, and whether solo, pack, flock, or swarm (rough count).',
    placeholder: 'e.g. uncommon, solo or pack of 3–5…',
  },
  {
    id: 'movement',
    section: 'spawning',
    label: 'Movement',
    type: 'multiselect',
    kinds: CREATURE_KINDS,
    hint: 'EntityJS can borrow ground, flying, swimming, amphibious, wall-climbing, or no-clip (phasing) movement.',
    options: [
      { value: 'ground', label: 'Walks / runs' },
      { value: 'flying', label: 'Flies / floats' },
      { value: 'swimming', label: 'Swims / underwater' },
      { value: 'amphibious', label: 'Land & water' },
      { value: 'climbing', label: 'Climbs walls' },
      { value: 'phasing', label: 'Phases through blocks' },
      { value: 'stationary', label: 'Stationary / seated' },
    ],
  },

  // --- Behaviour & combat ---
  {
    id: 'disposition',
    section: 'combat',
    label: 'Disposition & aggro',
    type: 'select',
    kinds: COMBAT_KINDS,
    hint: 'Default attitude toward players.',
    options: [
      { value: 'hostile', label: 'Hostile (attacks on sight)' },
      { value: 'neutral', label: 'Neutral (provoked by hit or proximity)' },
      { value: 'conditional', label: 'Conditional (only under specific conditions)' },
      { value: 'passive', label: 'Passive (flees or ignores)' },
    ],
  },
  {
    id: 'aggro_rules',
    section: 'combat',
    label: 'Aggro trigger & pack rules',
    type: 'textarea',
    kinds: COMBAT_KINDS,
    rows: 2,
    hint: 'Exact trigger (open sky, in water, swing range + 1), pack/swarm aggro, or when it flees/drops aggro.',
  },
  {
    id: 'combat_moves',
    section: 'combat',
    label: 'Attacks, abilities & telegraphs',
    type: 'textarea',
    kinds: COMBAT_KINDS,
    rows: 3,
    hint: 'Melee/ranged moves, readable wind-ups and openings, status effects, or signature gimmicks.',
  },
  {
    id: 'stats_tier',
    section: 'combat',
    label: 'Combat feel & toughness',
    type: 'text',
    kinds: COMBAT_KINDS,
    hint: 'Rough strength, speed, armour, or comparison before exact numbers are tuned.',
    placeholder: 'e.g. glass cannon, high-health tank, quick striker…',
  },
  {
    id: 'max_health',
    section: 'combat',
    label: 'Max health (HP)',
    type: 'number',
    kinds: COMBAT_KINDS,
    optional: true,
    min: 1,
    step: 1,
    hint: 'Exact HP in half-hearts (20 = 10 hearts, 300 = Wither). Leave blank until tuned.',
  },
  {
    id: 'attack_damage',
    section: 'combat',
    label: 'Base attack damage',
    type: 'number',
    kinds: COMBAT_KINDS,
    optional: true,
    min: 0,
    step: 0.5,
    hint: 'Exact melee/base damage in half-hearts (6 = 3 hearts). Leave blank until tuned.',
  },
  {
    id: 'counters_immunities',
    section: 'combat',
    label: 'Weaknesses, resistances & counters',
    type: 'textarea',
    kinds: COMBAT_KINDS,
    rows: 2,
    hint: 'Special damage rules, immunities, required weapon materials, or non-kill counters.',
  },

  // --- Ambient & non-combat ---
  {
    id: 'ambient_behaviour',
    section: 'ambient',
    label: 'Ambient behaviour',
    type: 'textarea',
    kinds: ['ambient'],
    rows: 2,
    hint: 'What it does when left alone (drifts over bogs, sits in ruins, flees when approached, vanishes).',
  },
  {
    id: 'player_interaction',
    section: 'ambient',
    label: 'Non-combat interaction / offering',
    type: 'textarea',
    kinds: ['ambient', 'mob'],
    optional: true,
    rows: 2,
    hint: 'Capture in a jar, give food for a gift, barter, lure, or another verb beyond fighting.',
  },

  // --- Boss mechanics ---
  {
    id: 'has_boss_bar',
    section: 'boss',
    label: 'Has boss bar',
    type: 'boolean',
    kinds: ['boss'],
    hint: 'Shows a screen-top boss health bar during the fight.',
  },
  {
    id: 'boss_breaks_blocks',
    section: 'boss',
    label: 'Breaks blocks in combat',
    type: 'boolean',
    kinds: ['boss'],
    optional: true,
    hint: 'Whether attacks, charges, or projectiles can break terrain or arena blocks.',
  },
  {
    id: 'boss_phases',
    section: 'boss',
    label: 'Phases, summons & escalation',
    type: 'textarea',
    kinds: ['boss'],
    rows: 3,
    hint: 'Health thresholds, minions/pack members (e.g. Erlking’s hounds), shields, or pattern shifts.',
  },
  {
    id: 'boss_arena_retreat',
    section: 'boss',
    label: 'Arena & retreat rules',
    type: 'textarea',
    kinds: ['boss'],
    rows: 2,
    hint: 'Dedicated arena/structure or open-world spawn; whether the shared Boss Retreat rule applies or differs.',
  },
  {
    id: 'boss_quest_tie',
    section: 'boss',
    label: 'Quest / progression tie-in',
    type: 'text',
    kinds: ['boss'],
    hint: 'Story milestone, optional NPC quest, or standalone challenge.',
  },

  // --- Taming & mount ---
  {
    id: 'taming_method',
    section: 'mount',
    label: 'How to tame',
    type: 'textarea',
    kinds: ['mount'],
    rows: 2,
    hint: 'Required item or ritual, when it is acquired, and any conditions during taming.',
  },
  {
    id: 'mount_ability',
    section: 'mount',
    label: 'Mount / pet ability & controls',
    type: 'textarea',
    kinds: ['mount'],
    rows: 2,
    hint: 'Speed, terrain specialty (e.g. underwater travel), steering, inventory, or passive service.',
  },
  {
    id: 'summon_recall',
    section: 'mount',
    label: 'Summon, recall & persistence',
    type: 'textarea',
    kinds: ['mount'],
    rows: 2,
    hint: 'Can it be pocketed, summoned, or recalled? What happens if it dies or is left far away?',
  },
  {
    id: 'care_upkeep',
    section: 'mount',
    label: 'Care / upkeep needs',
    type: 'text',
    kinds: ['mount'],
    optional: true,
    hint: 'Food, healing items, or environmental needs.',
  },

  // --- Event rules ---
  {
    id: 'event_trigger',
    section: 'event',
    label: 'Trigger condition',
    type: 'textarea',
    kinds: ['event'],
    rows: 2,
    hint: 'Weather, moon phase, time, biome, progression stage, or spawn chance.',
  },
  {
    id: 'max_active',
    section: 'event',
    label: 'Max active at once',
    type: 'number',
    kinds: ['event'],
    optional: true,
    min: 1,
    step: 1,
    hint: 'Maximum instances allowed in the world at once (leave blank if no hard cap).',
  },
  {
    id: 'event_cap_note',
    section: 'event',
    label: 'Scope, cooldown & frequency',
    type: 'text',
    kinds: ['event'],
    optional: true,
    hint: 'World-wide vs per-player cap, cooldown between triggers, or warning cue.',
  },
  {
    id: 'event_despawn',
    section: 'event',
    label: 'End / despawn rules',
    type: 'textarea',
    kinds: ['event'],
    rows: 2,
    hint: 'When the event ends or entities despawn (e.g. after storm ends unless in active combat).',
  },
  {
    id: 'event_prevention',
    section: 'event',
    label: 'Prevention / warding',
    type: 'textarea',
    kinds: ['event'],
    rows: 2,
    hint: 'How a player can prevent or suppress spawning (e.g. loaded per-player ward block).',
  },

  // --- Drops & rewards ---
  {
    id: 'drops_loot',
    section: 'drops',
    label: 'Drops & rewards',
    type: 'textarea',
    kinds: CREATURE_KINDS,
    rows: 2,
    hint: 'Items dropped on death (or "drops nothing"), or gifts given on interaction — plain item names, no IDs needed.',
  },

  // --- NPC ---
  {
    id: 'npc_role',
    section: 'npc',
    label: 'Title / role',
    type: 'text',
    kinds: ['npc'],
    hint: 'Who they are (e.g. Fae King, Servant, Swamp witch, Unseelie leader).',
  },
  {
    id: 'npc_unique',
    section: 'npc',
    label: 'Unique named character',
    type: 'boolean',
    kinds: ['npc'],
    hint: 'Yes for one-of-a-kind characters (fixed UUID preset); No for repeatable species/roles.',
  },
  {
    id: 'npc_social',
    section: 'npc',
    label: 'Solitary, trooping, or roving',
    type: 'select',
    kinds: ['npc'],
    hint: 'Whether they live alone, in a structure with other NPCs, in a court, or roam/visit.',
    options: [
      { value: 'solitary', label: 'Solitary (own spot / structure)' },
      { value: 'trooping', label: 'Trooping (structure with other NPCs)' },
      { value: 'court', label: 'Part of a court / faction hall' },
      { value: 'roving', label: 'Wandering / visiting' },
      { value: 'common_spawn', label: 'Relatively common world spawn' },
    ],
  },
  {
    id: 'npc_location',
    section: 'npc',
    label: 'Where they are found',
    type: 'textarea',
    kinds: ['npc'],
    rows: 2,
    hint: 'Specific structure, biome, court, dungeon end, or visiting condition.',
  },
  {
    id: 'npc_invulnerable',
    section: 'npc',
    label: 'Cannot be harmed',
    type: 'boolean',
    kinds: ['npc'],
    hint: 'True if players and mobs cannot damage or kill this NPC (e.g. all Seelie Court NPCs).',
  },
  {
    id: 'npc_hostility',
    section: 'npc',
    label: 'Attitude toward player',
    type: 'select',
    kinds: ['npc'],
    hint: 'How they react when approached or attacked.',
    options: [
      { value: 'friendly', label: 'Friendly / non-aggressive' },
      { value: 'neutral', label: 'Neutral / guarded' },
      { value: 'conditional', label: 'Conditional (depends on stage / reputation)' },
      { value: 'hostile_until', label: 'Hostile until pacified / condition met' },
    ],
  },
  {
    id: 'npc_quests',
    section: 'npc',
    label: 'Quests, contracts & tier',
    type: 'textarea',
    kinds: ['npc'],
    rows: 3,
    hint: 'Story contracts, side quests, quest tier (e.g. optional t1/2 quests, one-at-a-time high-value quests), FTB Quests / AStages rewards.',
  },
  {
    id: 'npc_trades_services',
    section: 'npc',
    label: 'Trades, gifts & services',
    type: 'textarea',
    kinds: ['npc'],
    rows: 2,
    hint: 'Easy NPC trade offers, one-time rewards, healing, profession services, or maps.',
  },
  {
    id: 'npc_dialogue_tone',
    section: 'npc',
    label: 'Personality, dialogue & actions',
    type: 'textarea',
    kinds: ['npc'],
    rows: 2,
    hint: 'Voice, key dialogue beats, gated buttons, or scripted NPC actions.',
  },

  // --- Structure & dungeon ---
  {
    id: 'structure_placement',
    section: 'structure',
    label: 'Biomes, height & rarity',
    type: 'textarea',
    kinds: ['structure'],
    rows: 2,
    hint: 'Biomes, surface / underground / underwater / island / abyssal depths, spacing and rarity.',
  },
  {
    id: 'structure_locate',
    section: 'structure',
    label: 'How players find it',
    type: 'multiselect',
    kinds: ['structure'],
    hint: 'Ways a player discovers or navigates to this structure.',
    options: [
      { value: 'explore', label: 'Exploration' },
      { value: 'merchant_map', label: 'Map from the Merchant' },
      { value: 'compass', label: 'Structure compass' },
      { value: 'quest', label: 'Quest hint / coordinates' },
      { value: 'entrance', label: 'Through a world feature / entrance' },
    ],
  },
  {
    id: 'structure_layout',
    section: 'structure',
    label: 'Assembly style',
    type: 'select',
    kinds: ['structure'],
    hint: 'Shapes the Structure Dev setup (single build vs YUNG’s API / Lithostitched jigsaw).',
    options: [
      { value: 'single', label: 'Single bespoke piece / landmark' },
      { value: 'jigsaw_small', label: 'Small modular jigsaw (a few pieces)' },
      { value: 'jigsaw_dungeon', label: 'Large modular dungeon / multi-room jigsaw' },
      { value: 'hub_underground', label: 'Surface entrance + underground halls' },
    ],
  },
  {
    id: 'structure_pieces',
    section: 'structure',
    label: 'Key rooms, size & architecture',
    type: 'textarea',
    kinds: ['structure'],
    rows: 3,
    hint: 'Visual theme, block palette, rough footprint, and must-have rooms (boss arena, workshop, leader chamber).',
  },
  {
    id: 'structure_protection',
    section: 'structure',
    label: 'Blocks protected / unbreakable',
    type: 'boolean',
    kinds: ['structure'],
    hint: 'True if players cannot break through walls and must traverse it as a dungeon.',
  },
  {
    id: 'structure_rules',
    section: 'structure',
    label: 'Dungeon, hazard & terrain rules',
    type: 'textarea',
    kinds: ['structure'],
    rows: 2,
    hint: 'Block protection scope, locks/keys, traps, equipment gates (e.g. Mist Bank), or clearing trees/water.',
  },
  {
    id: 'structure_inhabitants',
    section: 'structure',
    label: 'Inhabitants & spawns',
    type: 'textarea',
    kinds: ['structure'],
    rows: 2,
    hint: 'NPCs, bosses and mobs placed or spawning inside.',
  },
  {
    id: 'structure_loot',
    section: 'structure',
    label: 'Loot & key rewards',
    type: 'textarea',
    kinds: ['structure'],
    rows: 2,
    hint: 'Chests, special items, or quest objectives found here.',
  },

  // --- Biome ---
  {
    id: 'biome_layer',
    section: 'biome',
    label: 'Biome layer',
    type: 'select',
    kinds: ['biome'],
    hint: 'Where in the world this biome sits.',
    options: [
      { value: 'surface', label: 'Surface land' },
      { value: 'cave', label: 'Underground / cave biome' },
      { value: 'island_coast', label: 'Island / coast' },
      { value: 'water', label: 'Ocean / abyssal / river' },
      { value: 'nether_end', label: 'Nether / End' },
    ],
  },
  {
    id: 'biome_visuals',
    section: 'biome',
    label: 'Terrain, flora & visual palette',
    type: 'textarea',
    kinds: ['biome'],
    rows: 3,
    hint: 'Trees, flowers, ground blocks, lighting, sky/water/fog mood and signature features.',
  },
  {
    id: 'biome_rarity',
    section: 'biome',
    label: 'Rarity & patch size',
    type: 'text',
    kinds: ['biome'],
    hint: 'Common / rare / very rare, and small pool vs wide region.',
  },
  {
    id: 'biome_contents',
    section: 'biome',
    label: 'Mobs, structures & resources',
    type: 'textarea',
    kinds: ['biome'],
    rows: 2,
    hint: 'Mobs that spawn here, structures embedded inside (e.g. castle), and unique ores/plants/gases.',
  },

  // --- World feature ---
  {
    id: 'feature_placement',
    section: 'feature',
    label: 'Where & how it generates',
    type: 'textarea',
    kinds: ['feature'],
    rows: 2,
    hint: 'Biomes, terrain hook (behind waterfalls, over a dungeon, surrounding a structure) and rarity.',
  },
  {
    id: 'feature_visuals',
    section: 'feature',
    label: 'Visuals & footprint',
    type: 'textarea',
    kinds: ['feature'],
    rows: 2,
    hint: 'What it looks like in the world (mushroom ring, earthen mound, mist wall, tomb archway) and rough size.',
  },
  {
    id: 'feature_mechanic',
    section: 'feature',
    label: 'Mechanic / what it leads to',
    type: 'textarea',
    kinds: ['feature'],
    rows: 2,
    hint: 'What it does: spawns fairies, enters an underground hall or dungeon, obscures a structure, etc.',
  },
  {
    id: 'feature_counter',
    section: 'feature',
    label: 'Required equipment / key / counter',
    type: 'text',
    kinds: ['feature'],
    hint: 'Piece of equipment, key item, or progression stage needed to see through, open, or use it.',
  },
]

export const FIELD_BY_ID: ReadonlyMap<string, FieldDef> = new Map(CAST_FIELDS.map((f) => [f.id, f]))
const FIELD_ORDER: ReadonlyMap<string, number> = new Map(CAST_FIELDS.map((f, i) => [f.id, i]))

/** Returns the ordered fields applicable to an entry with the given kinds (deduplicated). */
export function fieldsForKinds(kinds: readonly EntryKind[]): FieldDef[] {
  const set = new Set<EntryKind>(kinds)
  return CAST_FIELDS.filter((f) => f.kinds.some((k) => set.has(k)))
}

/** Groups the visible fields for an entry's kinds into non-empty sections in display order. */
export function sectionsForKinds(kinds: readonly EntryKind[]): { id: SectionId; title: string; subtitle?: string; fields: FieldDef[] }[] {
  const fields = fieldsForKinds(kinds)
  const bySection = new Map<SectionId, FieldDef[]>()
  for (const f of fields) {
    const list = bySection.get(f.section)
    if (list) list.push(f)
    else bySection.set(f.section, [f])
  }
  const out: { id: SectionId; title: string; subtitle?: string; fields: FieldDef[] }[] = []
  for (const id of SECTION_IDS) {
    const list = bySection.get(id)
    if (!list?.length) continue
    out.push({ id, ...SECTION_META[id], fields: list })
  }
  return out
}

// --- Data schemas --------------------------------------------------------------------------

export const FieldValue = z.union([z.string(), z.number(), z.boolean(), z.array(z.string())])
export type FieldValue = z.infer<typeof FieldValue>

export const OpenQuestion = z.object({
  id: z.string().min(1),
  text: z.string().min(1),
  resolved: z.boolean(),
})
export type OpenQuestion = z.infer<typeof OpenQuestion>

export const CastEntry = z.object({
  id: z.string().min(1).regex(/^[a-z0-9-]+$/),
  name: z.string().min(1),
  kinds: z.array(EntryKind).min(1),
  /** Set explicitly by the author; the app never flips this on its own. */
  ready: z.boolean(),
  /** Monotonic per-entry write counter for conflict detection across browser tabs. */
  rev: z.number().int().min(0),
  /** Word-for-word text from 2026-12-14-author-cast-and-places.md (read-only). */
  authorNote: z.string().optional(),
  /** Open questions attached to this entry (unanswered until the author resolves them). */
  openQuestions: z.array(OpenQuestion),
  /** IDs of related entries in this file. */
  links: z.array(z.string().min(1)),
  /** Author's answers keyed by stable field ID from CAST_FIELDS. */
  fields: z.record(z.string(), FieldValue),
  /** ISO 8601 UTC timestamp of the last edit made through the visualizer. */
  updatedAt: z.string().optional(),
})
export type CastEntry = z.infer<typeof CastEntry>

export const CastFile = z.object({
  version: z.literal(1),
  /** Monotonic file-wide write counter; bumped on every saved change. */
  revision: z.number().int().min(0),
  entries: z.array(CastEntry),
})
export type CastFile = z.infer<typeof CastFile>

/** Response of GET /__cast. */
export interface CastLoadResponse {
  file: CastFile | null
  broken: boolean
  error?: string
}

// --- Mutations (one entry / changed fields at a time) --------------------------------------

export const EntryMetaPatch = z.object({
  name: z.string().min(1).optional(),
  kinds: z.array(EntryKind).min(1).optional(),
  ready: z.boolean().optional(),
  openQuestions: z.array(OpenQuestion).optional(),
  links: z.array(z.string().min(1)).optional(),
})
export type EntryMetaPatch = z.infer<typeof EntryMetaPatch>

export const CastMutation = z.union([
  z.object({
    op: z.literal('update_entry'),
    id: z.string().min(1),
    baseRev: z.number().int().min(0),
    /** Only the changed fields; `null` clears a field. Untouched fields (including other kinds') are kept. */
    fields: z.record(z.string(), FieldValue.nullable()).optional(),
    meta: EntryMetaPatch.optional(),
  }),
  z.object({
    op: z.literal('add_entry'),
    name: z.string().min(1),
    kinds: z.array(EntryKind).min(1),
    authorNote: z.string().optional(),
  }),
  z.object({
    op: z.literal('delete_entry'),
    id: z.string().min(1),
    baseRev: z.number().int().min(0),
  }),
])
export type CastMutation = z.infer<typeof CastMutation>

export type CastMutationResponse =
  | { ok: true; revision: number; entry?: CastEntry; deletedId?: string }
  | { ok: false; error: 'conflict'; revision: number; entry: CastEntry | null }
  | { ok: false; error: string }

// --- Progress & value helpers --------------------------------------------------------------

export type ProgressStatus = 'untouched' | 'part_filled' | 'ready'

export function isFieldFilled(value: FieldValue | undefined): boolean {
  if (value === undefined) return false
  if (typeof value === 'string') return value.trim().length > 0
  if (typeof value === 'number') return Number.isFinite(value)
  if (typeof value === 'boolean') return true
  if (Array.isArray(value)) return value.length > 0
  return false
}

export function entryProgress(entry: Pick<CastEntry, 'kinds' | 'ready' | 'fields'>): {
  status: ProgressStatus
  filled: number
  total: number
} {
  const visible = fieldsForKinds(entry.kinds)
  let filled = 0
  for (const f of visible) {
    if (isFieldFilled(entry.fields[f.id])) filled++
  }
  const status: ProgressStatus = entry.ready ? 'ready' : filled > 0 ? 'part_filled' : 'untouched'
  return { status, filled, total: visible.length }
}

export function unresolvedQuestionCount(entry: Pick<CastEntry, 'openQuestions'>): number {
  let n = 0
  for (const q of entry.openQuestions) if (!q.resolved) n++
  return n
}

/** Answers stored on an entry whose field IDs do not belong to any of its current kinds. */
export function hiddenFilledFields(entry: Pick<CastEntry, 'kinds' | 'fields'>): { id: string; def?: FieldDef; value: FieldValue }[] {
  const visibleIds = new Set(fieldsForKinds(entry.kinds).map((f) => f.id))
  const out: { id: string; def?: FieldDef; value: FieldValue }[] = []
  for (const [id, value] of Object.entries(entry.fields)) {
    if (visibleIds.has(id) || !isFieldFilled(value)) continue
    out.push({ id, def: FIELD_BY_ID.get(id), value })
  }
  return out
}

/** Formats any stored FieldValue into readable plain text (used for hidden-field review). */
export function formatFieldValue(id: string, value: FieldValue): string {
  if (typeof value === 'boolean') return value ? 'Yes' : 'No'
  if (typeof value === 'number') return String(value)
  const def = FIELD_BY_ID.get(id)
  if (Array.isArray(value)) {
    return value
      .map((v) => def?.options?.find((o) => o.value === v)?.label ?? v)
      .join(', ')
  }
  return def?.options?.find((o) => o.value === value)?.label ?? value
}

// --- Pure mutation helpers (shared by server & client) -------------------------------------

export function slugifyEntryName(name: string, existingIds: ReadonlySet<string>): string {
  const base =
    name
      .toLowerCase()
      .normalize('NFKD')
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '') || 'entry'
  if (!existingIds.has(base)) return base
  let n = 2
  while (existingIds.has(`${base}-${n}`)) n++
  return `${base}-${n}`
}

/** Sorts an entry's fields in schema order (with unknown keys alphabetically at the end) for clean diffs. */
export function sortEntryFields(fields: Record<string, FieldValue>): Record<string, FieldValue> {
  const entries = Object.entries(fields).sort(([a], [b]) => {
    const oa = FIELD_ORDER.get(a)
    const ob = FIELD_ORDER.get(b)
    if (oa !== undefined && ob !== undefined) return oa - ob
    if (oa !== undefined) return -1
    if (ob !== undefined) return 1
    return a.localeCompare(b)
  })
  return Object.fromEntries(entries)
}

/** Merges a field patch into a copy of `current`, dropping empty/null entries while keeping untouched keys. */
export function mergeFieldPatch(
  current: Record<string, FieldValue>,
  patch: Record<string, FieldValue | null>,
): Record<string, FieldValue> {
  const next: Record<string, FieldValue> = { ...current }
  for (const [key, val] of Object.entries(patch)) {
    if (val === null) {
      delete next[key]
    } else if (typeof val === 'string' && val.trim().length === 0) {
      delete next[key]
    } else if (Array.isArray(val) && val.length === 0) {
      delete next[key]
    } else if (typeof val === 'number' && !Number.isFinite(val)) {
      delete next[key]
    } else {
      next[key] = val
    }
  }
  return sortEntryFields(next)
}

/** Deduplicates kinds in canonical ENTRY_KINDS order. */
export function normalizeKinds(kinds: readonly EntryKind[]): EntryKind[] {
  const set = new Set<EntryKind>(kinds)
  return ENTRY_KINDS.filter((k) => set.has(k))
}

/**
 * Applies a single CastMutation against a loaded CastFile without mutating it.
 * Used by the dev server before writing atomically to visualizer/cast-and-places.json.
 */
export function applyCastMutation(
  file: CastFile,
  mutation: CastMutation,
  nowIso: string,
): { status: 200; next: CastFile; result: CastMutationResponse } | { status: 400 | 409; result: CastMutationResponse } {
  if (mutation.op === 'add_entry') {
    const name = mutation.name.trim()
    if (!name) return { status: 400, result: { ok: false, error: 'Entry name cannot be empty' } }
    const kinds = normalizeKinds(mutation.kinds)
    if (kinds.length === 0) return { status: 400, result: { ok: false, error: 'At least one kind is required' } }
    const existing = new Set(file.entries.map((e) => e.id))
    const entry: CastEntry = {
      id: slugifyEntryName(name, existing),
      name,
      kinds,
      ready: false,
      rev: 0,
      ...(mutation.authorNote ? { authorNote: mutation.authorNote } : {}),
      openQuestions: [],
      links: [],
      fields: {},
      updatedAt: nowIso,
    }
    const next: CastFile = { version: 1, revision: file.revision + 1, entries: [...file.entries, entry] }
    return { status: 200, next, result: { ok: true, revision: next.revision, entry } }
  }

  const idx = file.entries.findIndex((e) => e.id === mutation.id)
  if (idx < 0) {
    return { status: 409, result: { ok: false, error: 'conflict', revision: file.revision, entry: null } }
  }

  const current = file.entries[idx]
  if (current.rev !== mutation.baseRev) {
    return { status: 409, result: { ok: false, error: 'conflict', revision: file.revision, entry: current } }
  }

  if (mutation.op === 'delete_entry') {
    const entries = file.entries
      .filter((e) => e.id !== mutation.id)
      .map((e) => (e.links.includes(mutation.id) ? { ...e, links: e.links.filter((l) => l !== mutation.id) } : e))
    const next: CastFile = { version: 1, revision: file.revision + 1, entries }
    return { status: 200, next, result: { ok: true, revision: next.revision, deletedId: mutation.id } }
  }

  // op === 'update_entry'
  const meta = mutation.meta
  const nextName = meta?.name !== undefined ? meta.name.trim() : current.name
  if (!nextName) return { status: 400, result: { ok: false, error: 'Entry name cannot be empty' } }
  const nextKinds = meta?.kinds !== undefined ? normalizeKinds(meta.kinds) : current.kinds
  if (nextKinds.length === 0) return { status: 400, result: { ok: false, error: 'At least one kind is required' } }

  const validIds = new Set(file.entries.map((e) => e.id))
  const nextLinks =
    meta?.links !== undefined
      ? [...new Set(meta.links.filter((l) => l !== current.id && validIds.has(l)))]
      : current.links

  const nextQuestions =
    meta?.openQuestions !== undefined
      ? meta.openQuestions
          .map((q) => ({ id: q.id, text: q.text.trim(), resolved: q.resolved }))
          .filter((q) => q.text.length > 0)
      : current.openQuestions

  const nextFields = mutation.fields ? mergeFieldPatch(current.fields, mutation.fields) : current.fields

  const updated: CastEntry = {
    ...current,
    name: nextName,
    kinds: nextKinds,
    ready: meta?.ready !== undefined ? meta.ready : current.ready,
    rev: current.rev + 1,
    openQuestions: nextQuestions,
    links: nextLinks,
    fields: nextFields,
    updatedAt: nowIso,
  }
  const entries = file.entries.slice()
  entries[idx] = updated
  const next: CastFile = { version: 1, revision: file.revision + 1, entries }
  return { status: 200, next, result: { ok: true, revision: next.revision, entry: updated } }
}
