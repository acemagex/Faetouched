package dev.acemagex.effluvia.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.cloud.Insides;
import dev.acemagex.effluvia.cloud.Wakes;
import dev.acemagex.effluvia.data.DefinitionReader;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.engine.GasEngine;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.engine.Rules;
import dev.acemagex.effluvia.gear.Detecting;
import dev.acemagex.effluvia.gear.Gear;
import dev.acemagex.effluvia.gear.Sensing;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongPredicate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Runs the gas of every level: hands the engine its tick, the world's events and the saved queue. It runs only gases whose
 * cloud block came from {@link dev.acemagex.effluvia.api.EffluviaApi#cloud}, so a pack whose script still registers and
 * moves its own clouds never has two engines on one cloud. Server thread only.
 */
public final class GasService {

    public static final GasService INSTANCE = new GasService();
    /** Blocks gas passes through. */
    public static final TagKey<Block> PERMEABLE = tag("permeable");
    /** Blocks that let light through and still count as shade. */
    public static final TagKey<Block> SKY_SHADE = tag("sky_shade");

    private static final Logger LOG = LogUtils.getLogger();

    /** What one data load gives the engine. The rules and the lists beside them count the gases alike. */
    private record Running(DefinitionReader.Loaded from, Definitions definitions, Rules rules, List<CloudBlock> clouds, List<BlockState> settled,
                           List<Definitions.Bleach> bleaches, CloudEffects effects, Gear gear) {
    }

    private final GasEngine engine = new GasEngine(RandomSource.create()::nextDouble);
    private final Map<ServerLevel, GasLevel> levels = new HashMap<>();
    private final Sensing sensing = new Sensing();
    private Running running;

    private GasService() {
    }

    private static TagKey<Block> tag(final String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("effluvia", name));
    }

    public void register() {
        final IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Pre.class, e -> saveAll());
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(ServerStoppingEvent.class, e -> saveAll());
        bus.addListener(ServerStoppedEvent.class, e -> {
            levels.clear();
            sensing.clear();
        });
        bus.addListener(LevelEvent.Unload.class, e -> {
            levels.remove(e.getLevel());
            sensing.forget(e.getLevel());
        });
        bus.addListener(ChunkEvent.Load.class, this::chunkLoaded);
        bus.addListener(ChunkEvent.Unload.class, this::chunkUnloaded);
        bus.addListener(EventPriority.LOWEST, BlockEvent.BreakEvent.class, this::blockChanged);
        bus.addListener(EventPriority.LOWEST, BlockEvent.EntityPlaceEvent.class, this::blockChanged);
        bus.addListener(EventPriority.LOWEST, ExplosionEvent.Detonate.class, this::exploded);
        Wakes.sink((level, pos) -> of(level).wake(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime()));
        Wakes.goneSink((level, pos) -> of(level).cloudGone(pos.getX(), pos.getY(), pos.getZ()));
        Insides.sink((cloud, entity) -> running().effects.inside(cloud, entity));
    }

    /** One level's gas. Ask anew each time: a data load replaces it. */
    public GasLevel of(final ServerLevel level) {
        final GasLevel gas = levels.get(level);
        if (gas != null) {
            return gas;
        }
        final Running now = running();
        final GasLevel made = new GasLevel(cells(level, now), around(level, now), now.rules, level.dimension().location().toString(),
                level.getMinBuildHeight(), level.getMaxBuildHeight() - 1, level.dimensionType().ultraWarm(), Gradings.current());
        levels.put(level, made);
        return made;
    }

    private static WorldCells cells(final ServerLevel level, final Running now) {
        return new WorldCells(level, now.clouds, s -> s.is(PERMEABLE), now.settled::get);
    }

    private static WorldSurroundings around(final ServerLevel level, final Running now) {
        return new WorldSurroundings(level, now.bleaches, s -> s.is(SKY_SHADE));
    }

    // --- Data ---

    /** The gases it runs and their reactions. Good until the next data load, as {@link #of} is. */
    public Definitions definitions() {
        return running().definitions;
    }

    /** The fluid of each gas it runs, by the gas's number. Good until the next data load, as {@link #of} is. */
    List<Fluid> fluids() {
        return running().gear.fluids();
    }

    /** What the data says of collectors, sensors and detectors. Good until the next data load, as {@link #of} is. */
    public Gear gear() {
        return running().gear;
    }

    /** What the last data load gave. Seen here first at the next tick or event, when the tags of that load are in place too. */
    private Running running() {
        final DefinitionReader.Loaded loaded = GasData.loaded();
        if (running == null || running.from != loaded) {
            running = read(loaded);
            levels.replaceAll((level, before) -> new GasLevel(before, cells(level, running), around(level, running), running.rules));
        }
        return running;
    }

    /** Whether Effluvia runs a gas: only one whose cloud block it made. A server and its clients answer alike, since both have the blocks. */
    static boolean runs(final GasFile gas) {
        return block(gas.cloud()) instanceof CloudBlock;
    }

    private static Running read(final DefinitionReader.Loaded loaded) {
        final Definitions d = loaded.definitions().only(GasService::runs);
        final List<CloudBlock> clouds = new ArrayList<>();
        final List<BlockState> settled = new ArrayList<>();
        final CloudEffects effects = new CloudEffects();
        final List<Fluid> fluids = new ArrayList<>();
        for (final GasFile gas : d.gases()) {
            final CloudBlock cloud = (CloudBlock) block(gas.cloud());
            clouds.add(cloud);
            settled.add(gas.settlesInto() == null ? Blocks.AIR.defaultBlockState()
                    : BuiltInRegistries.FLUID.get(ResourceLocation.parse(gas.settlesInto())).defaultFluidState().createLegacyBlock());
            effects.add(cloud, gas, d.masks());
            fluids.add(BuiltInRegistries.FLUID.get(ResourceLocation.parse(gas.fluid())));
        }
        LOG.info("Effluvia: runs {} of {} gases and {} of {} reactions", d.gases().size(), loaded.definitions().gases().size(),
                d.reactions().size(), loaded.definitions().reactions().size());
        return new Running(loaded, d, Rules.of(d), clouds, settled, d.bleaches(), effects, Gear.of(d, fluids));
    }

    private static Block block(final String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    // --- The tick ---

    private void tick(final MinecraftServer server) {
        running();
        final long now = server.overworld().getGameTime();
        final List<GasLevel> all = new ArrayList<>();
        for (final ServerLevel level : server.getAllLevels()) {
            final GasLevel gas = of(level);
            final LongPredicate ticks = chunk -> ReadyBlocks.ticks(level, chunk);
            gas.sortChunks(ticks, now);
            gas.endHolds(ticks, now);
            all.add(gas);
        }
        engine.tick(all, now);
        gearTick(server, now);
        // Another mod's stand-in for a level never ticks, and must not be kept for having been seen once.
        if (levels.size() > all.size()) {
            levels.values().retainAll(all);
            sensing.keepOnly(levels.keySet());
        }
        saveAll();
    }

    /** After the engine and before the tables are written, so that what this wakes is saved too. */
    private void gearTick(final MinecraftServer server, final long now) {
        final Gear gear = running.gear;
        // While the game stands still this is called all the same, and a sensor would have the same turn again and again.
        if (server.tickRateManager().runsNormally()) {
            for (final ServerLevel level : server.getAllLevels()) {
                sensing.tick(level, of(level), gear, now);
            }
        }
        for (final ServerPlayer player : server.getPlayerList().getPlayers()) {
            Detecting.tick(player, of(player.serverLevel()), gear);
        }
    }

    // --- Saving ---

    /**
     * After the engine's tick, and before the next: players' packets come in between, and what they wake must be in its table
     * before the level's tick can unload the chunk. Writing it as the chunk unloads is too late: C2ME has it saved by then.
     */
    private void saveAll() {
        levels.forEach(GasService::save);
    }

    private static void save(final ServerLevel level, final GasLevel gas) {
        for (final LongIterator i = gas.unsaved().iterator(); i.hasNext(); ) {
            final long at = i.nextLong();
            // Fetched anew each time, as ChunkTables asks. One on its way out is not there: it is saved with its last table.
            final LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at));
            if (chunk != null) {
                ChunkTables.write(chunk, GasTable.of(gas.waitingIn(at), gas.gradesIn(at)));
                i.remove();
            }
        }
    }

    /** No block of another chunk may be read here: the chunks beside this one may still be being made. */
    private void chunkLoaded(final ChunkEvent.Load e) {
        if (e.getLevel() instanceof final ServerLevel level && e.getChunk() instanceof final LevelChunk chunk) {
            sensing.loaded(level, chunk.getPos());
            final GasTable table = ChunkTables.read(chunk);
            if (!table.isEmpty()) {
                table.forEach(chunk.getPos().x, chunk.getPos().z, of(level)::restore);
                // Of this chunk alone, which is made. A cloud taken away while the game did not run this has left its grade behind.
                table.grades().forEach(chunk.getPos().x, chunk.getPos().z, (pos, grade) -> {
                    if (chunk.getBlockState(BlockPos.of(pos)).getBlock() instanceof CloudBlock) {
                        of(level).restoreGrade(pos, grade);
                    }
                });
            }
        }
    }

    private void chunkUnloaded(final ChunkEvent.Unload e) {
        if (e.getLevel() instanceof final ServerLevel level) {
            sensing.unloaded(level, e.getChunk().getPos());
        }
        final GasLevel gas = levels.get(e.getLevel());
        if (gas != null) {
            gas.forgetChunk(e.getChunk().getPos().toLong());
        }
    }

    // --- The world's changes ---

    /** A block an entity broke or placed. Breaking is told of before it is done, and the gas moves at the end of the tick. */
    private void blockChanged(final BlockEvent e) {
        if (e.getLevel() instanceof final ServerLevel level) {
            final BlockPos pos = e.getPos();
            of(level).blockChanged(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime());
        }
    }

    private void exploded(final ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof final ServerLevel level) || running().clouds.isEmpty()) {
            return;
        }
        final LongArrayList reached = new LongArrayList(e.getAffectedBlocks().size());
        e.getAffectedBlocks().forEach(pos -> reached.add(pos.asLong()));
        final LongOpenHashSet spared = new LongOpenHashSet(of(level).exploded(reached, level.getGameTime()));
        if (!spared.isEmpty()) {
            e.getAffectedBlocks().removeIf(pos -> spared.contains(pos.asLong()));
        }
    }
}
