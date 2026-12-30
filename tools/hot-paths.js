// Finds, in the mods' bytecode, the code the game runs every tick or frame, and what that code reaches that can be slow.
// It reads; it runs nothing and measures nothing. A finding is a place to look at, never a proof that it costs time.
//
//   node tools/hot-paths.js                      one line for every enabled mod, the highest score first
//   node tools/hot-paths.js --mod <text>         every entry point of the mods whose file name holds <text>, with the way to each finding
//   node tools/hot-paths.js --threads            the threads, pools and timers the mods make themselves
//   node tools/hot-paths.js --json <file>        everything, for a script
//   options: --mods <folder> (default: the pack's), --top <n> (entry points for each mod, default 12), --hits <n> (default 6)
//
// How: 1. Entry points: listeners on tick, render, entity, chunk and level events; mixins into the paths of those; tickers,
// renderers, goals, items and blocks the game calls by itself. 2. From each, the calls inside the same jar (nested jars
// included) are followed, counting the loops passed. 3. What is reached is compared with a list of known costs (SMELLS).
// Not seen: calls into other mods, code behind a setting that is off, reflection, and how often something really runs.
// A jar whose notice to AI (META-INF/NOTICE-AI.txt) or licence text forbids reading its code is left closed and named as such.
// Exit 0: every jar was read or left closed. 2: a jar or class could not be read (named at the end), so a mod without findings proves nothing.
'use strict';
const fs = require('fs');
const path = require('path');
const jar = require('./jar.js');
const { prismPath } = require('./prism-data.js');
const { parse, parseHead } = require('./class-code.js');

// ---- how often an entry point runs. The weight only orders the list.
const FREQ = {
  often: { weight: 30, says: 'many times a tick or frame' },
  frameEach: { weight: 12, says: 'every frame, for each thing drawn' },
  tickEach: { weight: 10, says: 'every tick, for each creature, player or machine' },
  chunk: { weight: 5, says: 'for each chunk loaded, made or drawn anew' },
  block: { weight: 5, says: 'for each block update or random tick' },
  frame: { weight: 4, says: 'every frame' },
  tick: { weight: 2, says: 'every tick' },
  screen: { weight: 0.5, says: 'every frame while a screen is open' },
};

// ---- 1a. NeoForge's events, by the end of the class name; the first match counts.
const EVENTS = [
  [/event\/tick\/(EntityTickEvent|PlayerTickEvent)/, 'tickEach'],
  [/event\/tick\/(ServerTickEvent|LevelTickEvent)/, 'tick'],
  [/client\/event\/(ClientTickEvent|MovementInputUpdateEvent|SelectMusicEvent)/, 'tick'],
  [/client\/event\/(RenderLivingEvent|RenderPlayerEvent|RenderNameTagEvent|RenderItemInFrameEvent)/, 'frameEach'],
  [/client\/event\/(RenderFrameEvent|RenderLevelStageEvent|RenderGui(Layer)?Event|RenderHandEvent|RenderArmEvent|ViewportEvent|RenderHighlightEvent|RenderBlockScreenEffectEvent|CustomizeGuiOverlayEvent|ComputeFovModifierEvent|CalculateDetachedCameraDistanceEvent|CalculatePlayerTurnEvent)/, 'frame'],
  [/client\/event\/(ScreenEvent\$Render|ContainerScreenEvent\$Render|RenderTooltipEvent)/, 'screen'],
  [/event\/entity\/player\/ItemTooltipEvent/, 'screen'],
  [/event\/(ItemAttributeModifierEvent|enchanting\/GetEnchantmentLevelEvent)/, 'often'],
  [/event\/entity\/(EntityEvent\$(EnteringSection|Size)|EntityInvulnerabilityCheckEvent|living\/(LivingBreatheEvent|LivingEvent\$LivingVisibilityEvent|LivingChangeTargetEvent|MobDespawnEvent|LivingEntityUseItemEvent\$Tick)|player\/PlayerEvent\$(BreakSpeed|HarvestCheck|NameFormat|TabListNameFormat))/, 'tickEach'],
  [/event\/entity\/(EntityJoinLevelEvent|EntityLeaveLevelEvent|EntityEvent\$EntityConstructing|living\/(FinalizeSpawnEvent|MobSpawnEvent|SpawnClusterSizeEvent))/, 'chunk'],
  [/event\/level\/(ChunkEvent|ChunkDataEvent|ChunkWatchEvent|ChunkTicketLevelUpdatedEvent|LevelEvent\$PotentialSpawns)/, 'chunk'],
  [/event\/level\/BlockEvent\$NeighborNotifyEvent|event\/level\/(block\/)?CropGrowEvent/, 'block'],
  [/event\/PlayLevelSoundEvent|client\/event\/sound\/PlaySoundEvent/, 'tickEach'],
];
// Other libraries' events (Fabric API, Architectury, Balm, Puzzles Lib): "Owner.FIELD" or a class handed to register(...).
const REGISTER = /^(register|addListener|registerListener|onTickEvent|onEvent|listen|subscribe)$/;
const callbackFreq = (text) => {
  if (/(Player|Entity|Living)\w*Tick|(PLAYER|ENTITY|LIVING)_\w*(PRE|POST|TICK|START|END)/.test(text) && /tick/i.test(text)) return 'tickEach';
  if (/tick/i.test(text)) return 'tick';
  if (/Tooltip|Screen/i.test(text)) return 'screen';
  if (/Render|Hud\b|HUD/.test(text) && !/Renderer|Register|Layer(Definition|s)|Reload/i.test(text)) return 'frame';
  if (/Chunk|SPAWN|ENTITY_LOAD|EntityJoin/.test(text)) return 'chunk';
  return null;
};

// ---- 1b. How often a method of the game (or of another mod) that a mixin sits in runs; the first match counts. null: not a hot one.
const NOT_HOT = /^(<init>|<clinit>|init|load|save|read|write|close|reload|onResourceManagerReload|create\w*|bootstrap|register\w*|addAdditionalSaveData|readAdditionalSaveData|defineSynchedData|hurt|die|kill|remove|setRemoved|interact\w*|mobInteract|use|useOn|useItemOn|useWithoutItem|openMenu|place|setPlacedBy|resize|onClose|removed|added|mouse\w*|key\w*|char\w*|drop\w*|codec|stop\w*|shutdown|disconnect|respawn|finalizeSpawn|get(Name|DisplayName|Description\w*))$/;
const TARGETS = [
  [/world\/level\/(Level|LevelReader|BlockGetter|LevelAccessor|LevelHeightAccessor|chunk\/(LevelChunk|LevelChunkSection|ChunkAccess|ProtoChunk|ImposterProtoChunk|PalettedContainer|LinearPalette|HashMapPalette))$/, /^(get|set)(BlockState|FluidState|BlockEntity|Chunk|ChunkNow|LightEmission|Brightness|RawBrightness|MaxLocalRawBrightness|Biome|NoiseBiome|Height)?$|^(isLoaded|hasChunk\w*|isEmptyBlock|isOutside\w*|noCollision|getBlockCollisions|hasOnlyAir)$/, 'often'],
  [/world\/level\/block\/state\/(BlockBehaviour|StateHolder|BlockState)|BlockBehaviour\$(BlockStateBase|Properties)/, /^(is|get|can|has|use|supports|propagates|should|emissive|entityInside)/, 'often'],
  [/world\/item\/ItemStack$/, /^(getItem|is|isEmpty|getCount|get|has|getOrDefault|set|update|getMaxStackSize|getMaxDamage|isSame\w*|matches|getComponents|getHoverName|getAttributeModifiers|forEachModifier|inventoryTick|isDamage\w*)$/, 'often'],
  [/network\/syncher\/SynchedEntityData|ai\/attributes\/(AttributeInstance|AttributeMap|AttributeSupplier)$/, /./, 'often'],
  [/world\/level\/(pathfinder|biome\/(Climate|BiomeManager|Biome)|lighting|entity)\b/, /./, 'tickEach'],
  [/client\/renderer\/(chunk|block)\/|client\/renderer\/ItemBlockRenderTypes|SectionCompiler|ModelBlockRenderer|LiquidBlockRenderer/, /./, 'chunk'],
  [/client\/gui\/(screens|components)|client\/gui\/screens\/inventory/, /./, 'screen'],
  [/client\/(renderer\/(entity|blockentity|item|texture|Item|Buffer|RenderType|Shader|MultiBuffer|CompositeState|RenderStateShard|culling|Outline|PostChain|EffectInstance)|model\/|particle\/|gui\/(GuiGraphics|Font)|gui\/font|resources\/model|animation)|com\/mojang\/(blaze3d|math)/, /./, 'frameEach'],
  [/client\/(renderer\/|gui\/|Camera|DeltaTracker|MouseHandler)/, /./, 'frame'],
  [/client\/Minecraft$/, /^(runTick|renderNames|getFramerateLimit|getTarget\w*|isPaused|getMainRenderTarget|getInstance|shouldRender\w*|getFps)$/, 'frame'],
  [/client\/(Minecraft|multiplayer|player|sounds)/, /tick|^update|poll|aiStep|sendPosition|getSkyDarken|getSkyColor|getEffectiveGain/i, 'tick'],
  [/server\/(MinecraftServer|level\/(ServerLevel|ServerChunkCache|ChunkMap|DistanceManager|ServerPlayerGameMode|TickingTracker)|players\/PlayerList|dedicated)/, /tick|poll|haveTime|broadcast|runDistance|collect|update|managed|waitUntil|getGameRules/i, 'tick'],
  [/server\/level\/|world\/level\/(chunk|levelgen|storage)|worldgen/, /./, 'chunk'],
  [/world\/level\/NaturalSpawner/, /./, 'tickEach'],
  [/world\/entity\/|server\/level\/(ServerPlayer|ServerEntity)/, /tick|aiStep|^(travel|move|collide|push\w*|check\w*|update\w*|is[A-Z]\w*|get[A-Z]\w*|can[A-Z]\w*|should\w*|does\w*|has\w*|handle\w*|refresh\w*|serverAiStep|customServerAiStep|detect\w*|maybe\w*|sendChanges|playerTouch|merge\w*|spinAttack|onBelow\w*|test|start|stop)$/i, 'tickEach'],
  [/world\/level\/Level$/, /tick|neighbor|update|explode|playSound|addFreshEntity|getEntities/i, 'tickEach'],
  [/world\/level\/block\//, /tick|^(neighborChanged|updateShape|entityInside|getShape|getCollisionShape|getStateForPlacement|canSurvive|animateTick)$/i, 'block'],
  [/world\/(inventory|Container)/, /broadcast|slotsChanged|getItem|canPlace/i, 'screen'],
  [/world\/item\/crafting\/RecipeManager/, /getRecipe/, 'tickEach'],
  [/./, /tick/i, 'tickEach'],
  [/./, /^(render|draw)/i, 'frame'],
];
function targetFreq(owner, method) {
  if (NOT_HOT.test(method)) return null;
  const hit = TARGETS.find(([o, m]) => o.test(owner) && m.test(method));
  return hit ? hit[2] : null;
}

// ---- 1c. Methods the game calls by itself on a mod's own classes: [an ancestor, method, how often].
const E = 'net/minecraft/world/entity/', C = 'net/minecraft/client/', B = 'net/minecraft/world/level/';
const OVERRIDES = [
  [`${E}Entity`, /^(tick|baseTick|aiStep|customServerAiStep|serverAiStep|travel|tickDeath)$/, 'tickEach'],
  [`${E}ai/goal/Goal`, /^(tick|canUse|canContinueToUse)$/, 'tickEach'],
  [`${E}ai/behavior/Behavior`, /^(tick|checkExtraStartConditions|canStillUse)$/, 'tickEach'],
  [`${E}ai/sensing/Sensor`, /^doTick$/, 'tickEach'],
  [`${E}ai/control/`, /^tick$/, 'tickEach'],
  [`${E}ai/navigation/PathNavigation`, /^tick$/, 'tickEach'],
  [`${B}block/entity/BlockEntity`, /^(tick|serverTick|clientTick|commonTick|lazyTick|onLoad)$/, 'tickEach'],
  [`${B}block/entity/BlockEntityTicker`, /^tick$/, 'tickEach'],
  [`${B}block/Block`, /^(tick|randomTick|entityInside|neighborChanged|updateShape|animateTick|onNeighborChange)$/, 'block'],
  [`${B}levelgen/feature/Feature`, /^place$/, 'chunk'],
  [`${B}levelgen/placement/PlacementModifier`, /^getPositions$/, 'chunk'],
  [`${B}levelgen/structure/templatesystem/StructureProcessor`, /^(process|processBlock|finalizeProcessing)$/, 'chunk'],
  [`${B}levelgen/structure/Structure`, /^findGenerationPoint$/, 'chunk'],
  [`${B}levelgen/DensityFunction`, /^(compute|fillArray)$/, 'often'],
  ['net/minecraft/world/item/Item', /^(inventoryTick|onArmorTick|onUseTick|getBarWidth|getBarColor|isFoil|getAttributeModifiers|onEntityItemUpdate)$/, 'tickEach'],
  ['net/minecraft/world/effect/MobEffect', /^applyEffectTick$/, 'tickEach'],
  [`${C}renderer/blockentity/BlockEntityRenderer`, /^(render|renderSafe|shouldRender|getRenderBoundingBox)$/, 'frameEach'],
  [`${C}renderer/entity/EntityRenderer`, /^(render|shouldRender|getTextureLocation|getBlockLightLevel)$/, 'frameEach'],
  [`${C}renderer/entity/layers/RenderLayer`, /^render$/, 'frameEach'],
  [`${C}model/Model`, /^(setupAnim|renderToBuffer|prepareMobModel)$/, 'frameEach'],
  [`${C}renderer/BlockEntityWithoutLevelRenderer`, /^renderByItem$/, 'frameEach'],
  [`${C}particle/Particle`, /^(tick|render)$/, 'tickEach'],
  [`${C}resources/model/BakedModel`, /^(getQuads|getModelData|getRenderTypes)$/, 'chunk'],
  [`${C}renderer/block/BlockRenderer`, /^render/, 'chunk'],
  [`${C}color/block/BlockColor`, /^getColor$/, 'chunk'],
  [`${C}gui/LayeredDraw$Layer`, /^render$/, 'frame'],
  [`${C}resources/sounds/TickableSoundInstance`, /^tick$/, 'tickEach'],
  [`${C}gui/screens/Screen`, /^(render|renderBg|renderBackground|tick|containerTick|renderLabels)$/, 'screen'],
  ['net/minecraft/world/inventory/AbstractContainerMenu', /^broadcastChanges$/, 'screen'],
];

// ---- 3. What can be slow: [kind, weight, owner, method, only counts inside a loop].
const SMELLS = [
  ['scan for creatures', 8, /world\/level\/|server\/level\/|EntityGetter|client\/multiplayer/, /^(getEntities|getEntitiesOfClass|getEntityCollisions|getNearbyEntities|getNearbyPlayers|getNearestPlayer|getNearestEntity|getPlayers)$/],
  ['all creatures', 10, /./, /^(getAllEntities|entitiesForRendering)$/],
  ['area of blocks', 8, /BlockPos|core\//, /^(betweenClosed|betweenClosedStream|withinManhattan\w*|findClosestMatch|randomInCube|spiralAround|breadthFirstTraversal)$/],
  ['search of the world', 12, /server\/level|levelgen|PoiManager|biome\/BiomeSource/, /^(findNearestMapStructure|findClosestBiome3d|findBiomeHorizontal|findClosest\w*|findAll\w*|getInRange|getInSquare)$/],
  ['ray', 3, /world\/level|ProjectileUtil/, /^(clip|clipIncludingBorder|traverseBlocks|getEntityHitResult|getHitResult\w*|isBlockInLine)$/],
  ['chunk asked for (can wait for it)', 4, /world\/level\/(Level|LevelReader|LevelAccessor|CommonLevelAccessor|chunk\/ChunkSource)$|server\/level\/(ServerLevel|ServerChunkCache|WorldGenRegion)/, /^(getChunk|getChunkAt|getChunkFuture)$/],
  ['block looked up', 0.6, /world\/level|server\/level|client\/multiplayer|BlockAndTintGetter|LevelReader/, /^(getBlockState|getFluidState|getBlockEntity|getBiome|getBrightness|getRawBrightness|getMaxLocalRawBrightness|getHeight|getHeightmapPos|getShade)$/],
  ['recipe search', 10, /RecipeManager|crafting/, /^(getRecipeFor|getAllRecipesFor|getRecipesFor|getRecipes|getAllRecipes|getOrderedRecipes)$/],
  ['slot by slot', 1.5, /Container|IItemHandler|Inventory|ItemStackHandler|StackHandler/i, /^(getStackInSlot|getItem|getSlots|insertItem|extractItem)$/, true],
  ['reflection', 5, /^java\/lang\/(reflect\/(Method|Field|Constructor)|Class)$/, /^(invoke|get|set|getInt|getBoolean|newInstance|forName|getDeclared\w+|getMethods?|getFields?)$/],
  ['stack trace', 10, /^java\/lang\/(Thread|Throwable|StackWalker)$/, /^(getStackTrace|walk|fillInStackTrace|dumpStack)$/],
  ['file', 10, /^java\/(nio\/file\/Files|nio\/channels\/FileChannel|io\/(File(Input|Output)Stream|FileReader|FileWriter|RandomAccessFile))$|javax\/imageio|nbt\/NbtIo/, /./],
  ['file looked at', 5, /^java\/io\/File$/, /^(exists|listFiles|list|length|lastModified|isFile|isDirectory|mkdirs?|delete|renameTo|createNewFile)$/],
  ['internet', 12, /^java\/net\/(URL|HttpURLConnection|Socket|http\/HttpClient|InetAddress)/, /^(openConnection|openStream|connect|send|getByName|getInputStream)$/],
  ['packet sent', 4, /PacketDistributor|ServerCommonPacketListener|ServerGamePacketListenerImpl|ClientPacketListener|PlayerList|NetworkManager|SimpleChannel|NetworkHelper/, /^(send\w*|broadcast\w*|multicast)$/],
  ['wait', 12, /^java\/(lang\/(Thread|Object|Process)|util\/concurrent)/, /^(sleep|join|wait|waitFor|await|acquire|park|parkNanos|onSpinWait|yield|invokeAll)$/],
  ['wait', 12, /BlockableEventLoop|MinecraftServer/, /^(managedBlock|executeBlocking|submitAndJoin)$/],
  ['wait for a result', 6, /^java\/util\/concurrent\/(CompletableFuture|Future|FutureTask|ForkJoinTask)$/, /^(get|join|invoke)$/],
  ['lock', 3, /^java\/util\/concurrent\/locks/, /^(lock|lockInterruptibly|writeLock|readLock)$/],
  ['graphics card asked (can wait)', 8, /lwjgl\/opengl|GlStateManager|RenderSystem|NativeImage/, /^(_?gl(Finish|ReadPixels|GetTexImage|GetInteger\w*|GetFloat\w*|GetBoolean|GetError|IsEnabled|GetBufferSubData|ClientWaitSync|MapBuffer|GetTexLevelParameter\w*)|_getTexLevelParameter|_getInteger|_getString|readPixels|downloadTexture)$/i],
  ['texture sent', 5, /DynamicTexture|NativeImage|TextureUtil/, /^(upload|prepareImage|_upload)$/],
  ['shader compiled', 10, /GlStateManager|lwjgl\/opengl/, /^(gl)?(CompileShader|LinkProgram|glCompileShader|glLinkProgram)$/],
  ['stream', 1.5, /./, /^(stream|parallelStream|streamOrNull)$/],
  ['sort', 2, /./, /^(sort|sorted|sortThis)$/],
  ['text built', 2, /^java\/(lang\/String|util\/Formatter|text\/)/, /^(format|formatted|join|replaceAll|split|matches)$/],
  ['pattern built', 4, /^java\/util\/regex\/Pattern$/, /^compile$/],
  ['text component', 1, /network\/chat\/Component$/, /^(translatable|literal|copy|getString)$/],
  ['item copied', 2, /world\/item\/ItemStack$/, /^(copy|copyWithCount|save|saveOptional)$/],
  ['data written', 3, /nbt\/|ItemStack$|BlockEntity$|entity\/Entity$/, /^(saveWithoutId|saveWithFullMetadata|saveCustomOnly|saveAdditional|getUpdateTag|saveAsPassenger|encodeStart|parse|parseTag)$/],
  ['log line', 1, /^(org\/slf4j\/Logger|org\/apache\/logging\/log4j\/Logger|java\/util\/logging\/Logger)$/, /^(info|warn|error|debug|trace|log)$/],
  ['console line', 4, /^java\/io\/PrintStream$/, /^print/],
  ['memory cleaned by hand', 25, /^java\/lang\/(System|Runtime)$/, /^gc$/],
  ['registry walked', 3, /core\/(Registry|DefaultedRegistry|MappedRegistry|HolderLookup)/, /^(entrySet|holders|iterator|keySet|listElements|registryKeySet|asLookup)$/],
  ['command run', 10, /commands\/Commands$/, /^perform\w*$/],
];
const LOOPING = /^(forEach|forEachOrdered|removeIf|map|filter|flatMap|mapToInt|mapToObj|mapToDouble|anyMatch|allMatch|noneMatch|forEachRemaining|replaceAll|peek|forAllBoxes|forEachChunk|getEntitiesOfClass|getEntities|reduce|collect|sort|sorted|int2ObjectEntrySet|fastForEach)$/;

function smellOf(i) {
  if (i.op === 'lock') return ['lock', 3];
  if (i.op === 'concat') return ['text built', 1.5];
  if (i.op === 'new') return i.array && i.type !== '[primitive' ? null : ['new object', 0.25];
  if (i.op !== 'call') return null;
  for (const [kind, weight, owner, name, inLoop] of SMELLS) if (name.test(i.name) && owner.test(i.owner)) return inLoop && !i.depth ? null : [kind, weight];
  return null;
}
const loopFactor = (d) => [1, 5, 12, 20][Math.min(d, 3)];

// ---- threads a mod starts itself
const THREADS = [
  [/^java\/lang\/Thread$/, /^(<init>|ofVirtual|ofPlatform|startVirtualThread)$/, 'thread'],
  [/^java\/util\/Timer$/, /^<init>$/, 'timer'],
  [/^java\/util\/concurrent\/Executors$/, /^new/, 'pool'],
  [/^java\/util\/concurrent\/(ThreadPoolExecutor|ScheduledThreadPoolExecutor|ForkJoinPool)$/, /^(<init>|commonPool)$/, 'pool'],
  [/^java\/util\/concurrent\/ScheduledExecutorService$/, /^schedule/, 'timer'],
  [/^java\/util\/concurrent\/CompletableFuture$/, /Async$/, 'task beside'],
  [/^net\/minecraft\/Util$/, /^(backgroundExecutor|ioPool|nonCriticalIoPool)$/, 'task beside'],
  [/./, /^parallelStream$/, 'task beside'],
];

// ---- reading

const FORBIDS = /(may not|shall not|must not|not permit|not allowed|prohibit|forbid)[^.]{0,200}(revers[a-z]*[ -]?engineer|decompil|disassembl)/i;
/** Whether the jar's developer says in the jar that its code must not be read: a notice to AI, or a licence at the top that forbids it. */
const closed = (buf) => jar.readEntries(buf).some((e) => /^META-INF[/]NOTICE-AI([.][a-z]+)?$/i.test(e.name)
  || (/^(META-INF[/])?[^/]*(licen[sc]e|terms|eula|copying)[^/]*$/i.test(e.name) && !/[.](class|jar|png)$/i.test(e.name) && FORBIDS.test(jar.readEntry(buf, e).toString('utf8'))));

/** The classes, mixin lists and nested jars of one jar, by nested jar ('' = the jar itself). */
function openJar(buf, label = '', out = { units: [], problems: [] }) {
  const unit = { label, classes: [], mixins: new Set(), configs: 0, functions: new Map(), onTick: new Set() };
  out.units.push(unit);
  for (const e of jar.readEntries(buf)) {
    const isClass = e.name.endsWith('.class') && !/^META-INF\//.test(e.name) && !/(^|\/)(package|module)-info\.class$/.test(e.name);
    const isJar = /\.jar$/i.test(e.name);
    const isData = /^data[/][^/]+[/](functions?[/].+[.]mcfunction|tags[/]functions?[/]tick[.]json)$/.test(e.name);
    if (!isClass && !isJar && !isData && !/^[^/]+[.]json$/.test(e.name)) continue;
    let data;
    try { data = jar.readEntry(buf, e); } catch (err) { out.problems.push(`${label}!${e.name}: ${err.message}`); continue; }
    if (isJar) {
      try { openJar(data, `${label ? label + '!' : ''}${path.posix.basename(e.name)}`, out); } catch (err) { out.problems.push(`${label}!${e.name}: ${err.message}`); }
    } else if (isClass) unit.classes.push(data);
    else if (isData) addFunction(unit, e.name.split('/'), data.toString('utf8'));
    else {
      let c;
      try { c = JSON.parse(data.toString('utf8').replace(/^\ufeff/, '').replace(/^\s*\/\/.*$/gm, '')); } catch { continue; }
      if (!c || typeof c.package !== 'string') continue;
      unit.configs++;
      for (const list of [c.mixins, c.client, c.server]) for (const m of Array.isArray(list) ? list : []) unit.mixins.add(`${c.package}.${m}`.replace(/\./g, '/'));
    }
  }
  return out;
}

/** A data pack's command function, or the list of those the game runs every tick. No bytecode shows either. */
function addFunction(unit, way, text) {
  if (way[2] !== 'tags') { unit.functions.set(`${way[1]}:${way.slice(3).join('/').replace(/[.]mcfunction$/, '')}`, text); return; }
  if (way[1] !== 'minecraft') return;
  let list;
  try { list = JSON.parse(text).values; } catch { return; }
  for (const v of Array.isArray(list) ? list : []) unit.onTick.add(typeof v === 'string' ? v : v.id);
}
/** The functions run every tick, or put on the clock by a "schedule function" line, with what they look for. */
function functionEntries(units) {
  const out = [];
  for (const u of units) {
    const every = new Map([...u.onTick].map((id) => [id, 1]));
    for (const text of u.functions.values()) {
      for (const m of text.matchAll(/^[^#\n]*schedule function ([a-z0-9_.:/-]+) ([0-9.]+)([tsd]?)/gm)) {
        const ticks = Number(m[2]) * ({ s: 20, d: 24000 }[m[3]] || 1);
        if (!every.has(m[1]) || ticks < every.get(m[1])) every.set(m[1], ticks);
      }
    }
    for (const [id, ticks] of every) {
      const lines = (u.functions.get(id) || '').split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('#'));
      const hits = lines.filter((l) => /@[en]([^a-z]|$)/.test(l)).map((l) => {
        const nbt = /nbt=/.test(l);
        return { kind: nbt ? 'every creature saved to be compared' : 'scan for creatures', what: l.slice(0, 120), at: id, way: [id], loops: 1, times: 1, rare: false, score: nbt ? 200 : 60 };
      });
      const score = Math.round((5 + hits.reduce((a, h) => a + h.score, 0)) / Math.min(Math.max(ticks, 1), 10));
      out.push({ kind: 'command function', what: ticks > 1 ? `every ${ticks} ticks` : 'every tick', freq: 'tick', at: id, everyN: ticks > 1, listed: true, methods: lines.length, news: 0, hits, score });
    }
  }
  return out;
}

/** What each class extends and implements, over every jar given and the game's own: Map name -> [super, ...interfaces]. */
function addHeads(heads, buffers, problems, label) {
  for (const b of buffers) {
    try { const h = parseHead(b); if (!heads.has(h.name)) heads.set(h.name, [h.superName, ...h.interfaces]); } catch (err) { problems.push(`${label}: ${err.message}`); }
  }
}
function ancestors(heads, name, cache) {
  if (cache.has(name)) return cache.get(name);
  const out = new Set();
  const todo = [name];
  while (todo.length) { const n = todo.pop(); if (!n || out.has(n)) continue; out.add(n); const h = heads.get(n); if (h) todo.push(...h); }
  cache.set(name, out);
  return out;
}

// ---- the search in one mod

const asList = (v) => (v === undefined || v === null ? [] : Array.isArray(v) ? v : [v]);
const key = (o, n, d) => `${o}.${n}${d}`;
const short = (o) => o.replace(/^.*\//, '');

/** units: from openJar; skip: labels whose own entry points were counted under another mod already. */
function analyse(units, heads, cache, skip = new Set()) {
  const classes = new Map(), problems = [], unitOf = new Map(), listed = new Set();
  for (const u of units) {
    for (const m of u.mixins) listed.add(m);
    for (const b of u.classes) {
      try { const c = parse(b); if (!classes.has(c.name)) { classes.set(c.name, c); unitOf.set(c.name, u.label); } } catch (err) { problems.push(`${u.label || 'the jar'}: ${err.message}`); }
    }
  }
  const methods = new Map(), children = new Map(), handled = new Set();
  for (const c of classes.values()) {
    for (const m of c.methods) { m.owner = c.name; methods.set(key(c.name, m.name, m.desc), m); for (const i of m.ins) if (i.op === 'lambda') handled.add(key(i.handle.owner, i.handle.name, i.handle.desc)); }
    for (const p of [c.superName, ...c.interfaces]) if (classes.has(p)) { if (!children.has(p)) children.set(p, []); children.get(p).push(c.name); }
  }
  const declared = (owner, name, desc) => { for (let o = owner; o && classes.has(o); o = classes.get(o).superName) { const m = methods.get(key(o, name, desc)); if (m) return m; } return null; };
  /** The methods a call can reach inside this jar: the declared one and, when it can be overridden in few places, those. */
  function reach(i) {
    const own = declared(i.owner, i.name, i.desc), out = own ? [own] : [];
    if (i.virtual && classes.has(i.owner)) {
      const over = [], todo = [...(children.get(i.owner) || [])];
      while (todo.length && over.length < 4) { const n = todo.pop(); const m = methods.get(key(n, i.name, i.desc)); if (m) over.push(m); todo.push(...(children.get(n) || [])); }
      if (over.length < 4) for (const m of over) if (!out.includes(m)) out.push(m);
    }
    return out;
  }

  // Entry points
  const entries = new Map(), aside = new Set();
  const add = (m, kind, what, freq, extra) => { if (!m || !freq || skip.has(unitOf.get(m.owner))) return; const k = key(m.owner, m.name, m.desc); const old = entries.get(k); if (!old || FREQ[freq].weight > FREQ[old.freq].weight) entries.set(k, { method: m, kind, what, freq, ...extra }); };
  const threads = [];
  for (const c of classes.values()) {
    if (skip.has(unitOf.get(c.name))) continue;
    const up = ancestors(heads, c.name, cache);
    const mixin = c.annotations.find((a) => a.type === 'org/spongepowered/asm/mixin/Mixin');
    const targets = mixin ? [...asList(mixin.values.value).map((v) => v.type), ...asList(mixin.values.targets).map((t) => String(t).replace(/\./g, '/'))].filter(Boolean) : [];
    if (up.has('java/lang/Thread') || up.has('java/util/TimerTask')) threads.push({ kind: up.has('java/lang/Thread') ? 'thread' : 'timer', at: c.name.replace(/\//g, '.'), what: 'a class of its own' });
    for (const m of c.methods) {
      const k = key(c.name, m.name, m.desc);
      if (mixin) {
        for (const a of m.annotations) {
          const names = a.type === 'org/spongepowered/asm/mixin/Overwrite' ? [m.name] : /^(org\/spongepowered\/asm\/mixin\/injection\/|com\/llamalad7\/mixinextras\/|com\/bawnorton\/)/.test(a.type) ? asList(a.values.method).filter((s) => typeof s === 'string') : [];
          for (const s of names) for (const t of targets) {
            const name = s.replace(/^L[^;]+;/, '').replace(/[({*].*$/, '');
            if (!targetFreq(t, name) && !skip.has(unitOf.get(c.name))) aside.add(`${short(t)}.${name}`);
            add(m, 'mixin', `${short(t)}.${name}`, targetFreq(t, name), { target: `${t}.${name}`, how: short(a.type), listed: listed.has(c.name) });
          }
        }
      } else {
        const params = m.desc.slice(0, m.desc.lastIndexOf(')'));
        const ev = params.includes('neoforge') && EVENTS.find(([r]) => r.test(params));
        if (ev && (m.annotations.some((a) => /SubscribeEvent$/.test(a.type)) || handled.has(k) || /^(accept|invoke)$/.test(m.name))) add(m, 'event', short(ev[0].exec(params)[0]), ev[1]);
        for (const [base, name, freq] of OVERRIDES) if (name.test(m.name) && m.ins.length && !(m.access & 0x1000)) { if (base.endsWith('/') ? [...up].some((u) => u.startsWith(base)) : up.has(base)) { add(m, 'called by the game', `${short(base) || 'control'}.${m.name}`, freq); break; } }
      }
      let lambda = null, about = '';
      m.ins.forEach((i, n) => {
        if (i.op === 'lambda') {
          lambda = { i, n };
          if (/BlockEntityTicker$/.test(i.iface)) add(methods.get(key(i.handle.owner, i.handle.name, i.handle.desc)), 'called by the game', 'BlockEntityTicker', 'tickEach');
          if (/LayeredDraw\$Layer$/.test(i.iface)) add(methods.get(key(i.handle.owner, i.handle.name, i.handle.desc)), 'called by the game', 'a HUD layer', 'frame');
        } else if (i.op === 'get' && i.static) about = `${short(i.owner)}.${i.name}`;
        else if (i.op === 'class') about = short(i.type);
        else if (i.op === 'call' && REGISTER.test(i.name) && lambda && n - lambda.n <= 4) {
          const freq = callbackFreq(about), h = lambda.i.handle;
          if (freq) add(methods.get(key(h.owner, h.name, h.desc)), 'callback', about, freq);
          lambda = null; about = '';
        }
        if (i.op === 'call') for (const [o, name, kind] of THREADS) if (o.test(i.owner) && name.test(i.name)) { threads.push({ kind, at: `${c.name.replace(/\//g, '.')}.${m.name}`, what: `${short(i.owner)}.${i.name}` }); break; }
      });
    }
  }

  // From each entry point, inwards: breadth first, so each finding keeps its shortest way.
  const own = new Map();
  const costs = (m) => { if (!own.has(m)) own.set(m, m.ins.map((i) => [i, smellOf(i)]).filter(([, s]) => s)); return own.get(m); };
  const out = [];
  for (const e of entries.values()) {
    const seen = new Map([[e.method, 0]]), todo = [{ m: e.method, loops: 0, way: [], rare: e.method.throttle, share: 1 }], hits = new Map();
    let score = 0, news = 0;
    while (todo.length && seen.size < 500) {
      const { m, loops, way, rare, share } = todo.shift();
      const here = [...way, `${short(m.owner)}.${m.name}`];
      for (const [i, [kind, weight]] of costs(m)) {
        const d = loops + i.depth, s = weight * loopFactor(d) * 0.85 ** way.length * (rare ? 0.15 : 1) * share;
        if (kind === 'new object') { news++; score += Math.min(s, 1.5); continue; }
        const what = i.op === 'call' ? `${short(i.owner)}.${i.name}` : i.op === 'lock' ? 'synchronized' : 'string +';
        const k = `${kind}|${what}`, old = hits.get(k);
        if (!old) { hits.set(k, { kind, what, at: here[here.length - 1], way: here, loops: d, rare, times: 1, score: s }); score += s; } else { old.times++; if (s > old.score) { score += s - old.score; Object.assign(old, { at: here[here.length - 1], way: here, loops: d, rare, score: s }); } }
      }
      if (way.length >= 8) continue;
      m.ins.forEach((i, n) => {
        let next = [], extra = 0, later = 1;
        if (i.op === 'call') next = reach(i);
        else if (i.op === 'lambda') {
          const t = methods.get(key(i.handle.owner, i.handle.name, i.handle.desc)); if (t) next = [t];
          for (let q = n + 1; q < Math.min(n + 3, m.ins.length); q++) if (m.ins[q].op === 'call' && LOOPING.test(m.ins[q].name)) { extra = 1; break; }
          if (!extra) later = 0.4; // handed on: perhaps run later, or once
        }
        for (const t of next) { const d = loops + i.depth + extra; if (seen.has(t) && seen.get(t) >= d) continue; seen.set(t, d); todo.push({ m: t, loops: d, way: here, rare: rare || t.throttle, share: share * later }); }
      });
    }
    out.push({
      kind: e.kind, what: e.what, freq: e.freq, at: `${e.method.owner.replace(/\//g, '.')}.${e.method.name}`, unit: unitOf.get(e.method.owner), ...(e.how ? { how: e.how, target: e.target, listed: e.listed } : {}),
      everyN: e.method.throttle, methods: seen.size, news, score: Math.round(score * FREQ[e.freq].weight), hits: [...hits.values()].sort((a, b) => b.score - a.score).map((h) => ({ ...h, score: Math.round(h.score * 10) / 10 })),
    });
  }
  out.sort((a, b) => b.score - a.score);
  return { classes: classes.size, entries: out, aside: [...aside], threads, problems };
}

// ---- all mods

function gameJar() {
  const dir = prismPath('libraries', 'net', 'minecraft', 'client');
  try { for (const v of fs.readdirSync(dir)) for (const f of fs.readdirSync(path.join(dir, v))) if (/^client-1\.21\.1-.*-srg\.jar$/.test(f)) return path.join(dir, v, f); } catch { /* not a Prism computer */ }
  return null;
}

/** A mod's score: its entry points together, each counted less than the one before, so forty small ones don't pass for a big one. */
const modScore = (entries) => Math.round(entries.reduce((a, e, i) => a + e.score / (1 + i / 4), 0));

function run({ mods, only, game = gameJar(), log = () => {} }) {
  const found = fs.readdirSync(mods).filter((f) => /\.jar$/i.test(f)).sort((a, b) => a.localeCompare(b, 'en'));
  if (!found.length) throw new Error(`no jar in ${mods}`);
  const problems = [], notRead = [];
  const files = found.filter((f) => { try { if (!closed(fs.readFileSync(path.join(mods, f)))) return true; notRead.push(f); } catch (err) { problems.push(`${f}: ${err.message}`); } return false; });
  const heads = new Map(), cache = new Map(), done = new Set(), out = [];
  if (game) addHeads(heads, openJar(fs.readFileSync(game)).units[0].classes, problems, 'the game');
  for (const f of files) {
    try { const o = openJar(fs.readFileSync(path.join(mods, f))); for (const u of o.units) addHeads(heads, u.classes, [], f); } catch (err) { problems.push(`${f}: ${err.message}`); }
  }
  log(`${heads.size} classes known${game ? '' : ', without the game\'s own (its jar was not found: overrides are missed)'}`);
  for (const f of files) {
    const wanted = !only || f.toLowerCase().includes(only.toLowerCase());
    let o;
    try { o = openJar(fs.readFileSync(path.join(mods, f))); } catch { continue; }
    const skip = new Set(o.units.map((u) => u.label).filter((l) => l && done.has(l.replace(/^.*!/, ''))));
    for (const u of o.units) if (u.label) done.add(u.label.replace(/^.*!/, ''));
    if (!wanted) continue;
    const a = analyse(o.units, heads, cache, skip);
    a.entries = [...a.entries, ...functionEntries(o.units.filter((u) => !skip.has(u.label)))].sort((x, y) => y.score - x.score);
    problems.push(...[...o.problems, ...a.problems].map((p) => `${f}: ${p}`));
    out.push({ file: f, nested: o.units.filter((u) => u.label).map((u) => u.label), countedElsewhere: [...skip], classes: a.classes, score: modScore(a.entries), entries: a.entries, aside: a.aside, threads: a.threads });
    log(`${f}: ${a.classes} classes, ${a.entries.length} entry points`);
  }
  out.sort((a, b) => b.score - a.score);
  return { files: found.length, notRead, game: !!game, mods: out, problems };
}

function main(argv) {
  const opt = (n, d) => { const i = argv.indexOf(n); return i < 0 ? d : argv[i + 1]; };
  const top = Number(opt('--top', 12)), nHits = Number(opt('--hits', 6)), only = opt('--mod', ''), json = opt('--json', '');
  const r = run({ mods: opt('--mods', '') || jar.modsFolder(), only, log: json ? (t) => process.stderr.write(`${t}\n`) : undefined });
  if (json) fs.writeFileSync(json, JSON.stringify(r));
  if (only && !r.mods.length && !r.notRead.some((f) => f.toLowerCase().includes(only.toLowerCase()))) throw new Error(`no enabled jar holds "${only}" in its name`);
  if (argv.includes('--threads')) {
    for (const m of r.mods) { if (!m.threads.length) continue; console.log(m.file); for (const t of new Set(m.threads.map((x) => `  ${x.kind}: ${x.what} in ${x.at}`))) console.log(t); }
  } else if (only) {
    for (const m of r.mods) {
      console.log(`${m.file}: score ${m.score}, ${m.entries.length} entry points, ${m.classes} classes${m.nested.length ? `, nested: ${m.nested.join(', ')}` : ''}${m.countedElsewhere.length ? ` (counted elsewhere: ${m.countedElsewhere.join(', ')})` : ''}`);
      for (const e of m.entries.slice(0, top)) {
        console.log(`  [${e.score}] ${e.kind} ${e.what}, ${FREQ[e.freq].says}${e.everyN ? ', perhaps only every n ticks' : ''}${e.listed === false ? ', NOT in a mixin list' : ''}`);
        console.log(`      ${e.at}: ${e.methods} methods reached, ${e.news} places make objects`);
        for (const h of e.hits.slice(0, nHits)) console.log(`      - ${h.kind}: ${h.what}${h.loops ? `, ${h.loops} loop${h.loops > 1 ? 's' : ''} deep` : ''}${h.times > 1 ? `, ${h.times} places` : ''}${h.rare ? ', perhaps not each time' : ''}; ${h.way.join(' > ')}`);
      }
      for (const t of new Set(m.threads.map((x) => `  ${x.kind}: ${x.what} in ${x.at}`))) console.log(t);
      if (m.aside.length) console.log(`  mixins set aside as not running each tick or frame: ${m.aside.join(', ')}`);
    }
  } else {
    console.log('score  entries  frame  tick  chunk  mod');
    for (const m of r.mods) { const n = (...f) => String(m.entries.filter((e) => f.includes(e.freq)).length).padStart(5); console.log(`${String(m.score).padStart(6)} ${String(m.entries.length).padStart(7)} ${n('frame', 'frameEach')} ${n('tick', 'tickEach', 'often')} ${n('chunk', 'block')}  ${m.file}`); }
  }
  for (const f of r.notRead) console.log(`LEFT CLOSED ${f}: its licence, or a notice in it, forbids reading the code`);
  for (const p of r.problems) console.log(`NOT READ ${p}`);
  console.log(`${r.mods.length} of ${r.files} jars, ${r.problems.length} things not read${r.game ? '' : '; the game\'s own jar was not found, so tickers, renderers and goals are missed'}`);
  return r.problems.length || !r.game ? 2 : 0;
}

if (require.main === module) {
  try { process.exitCode = main(process.argv.slice(2)); } catch (err) { console.error(`hot-paths.js: ${err.message}`); process.exitCode = 2; }
}

module.exports = { analyse, functionEntries, openJar, addHeads, run, targetFreq, callbackFreq, smellOf, FREQ };
