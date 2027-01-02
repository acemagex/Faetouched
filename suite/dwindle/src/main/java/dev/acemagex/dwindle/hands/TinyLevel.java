package dev.acemagex.dwindle.hands;

import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.ticks.ScheduledTick;
import org.jetbrains.annotations.Nullable;

/**
 * The world as a tiny hand builds in it (docs/tiny-hands.md): one block here is a tiny one there, counted from the corner of a real block,
 * over its edges too. Blocks are asked in it how they stand and whom they join, in their own code. Nothing happens in it: what is set here
 * is only noted, for {@link Hands} to carry over. It says that it is a client's, as the game has every block answer there too, without doing
 * anything. Server thread only.
 */
final class TinyLevel extends Level {

    private static final int SIDE = TinyCells.SIDE;
    /** Far more than anybody asks for: it has no top and no bottom. */
    private static final int HIGH = 4096;

    /** The one of the world that was built in last. */
    @Nullable
    private static TinyLevel last;

    private final ServerLevel real;
    private BlockPos base = BlockPos.ZERO;
    private final Map<BlockPos, BlockState> changed = new HashMap<>();
    private final Asked ticks = new Asked();

    private TinyLevel(final ServerLevel real) {
        super((WritableLevelData) real.getLevelData(), real.dimension(), real.registryAccess(), real.dimensionTypeRegistration(), real.getProfilerSupplier(), true, false, 0, 0);
        this.real = real;
    }

    /** Counted from this real block on, with nothing changed yet. */
    static TinyLevel from(final ServerLevel real, final BlockPos base) {
        if (last == null || last.real != real) last = new TinyLevel(real);
        last.base = base.immutable();
        last.changed.clear();
        last.ticks.asked = false;
        return last;
    }

    /** A server that stopped isn't held on to. */
    static void forget() {
        last = null;
    }

    // ---- what stands where ------------------------------------------------------------------------------------------

    /** The real block that a tiny one lies in. */
    BlockPos real(final BlockPos tiny) {
        return base.offset(Math.floorDiv(tiny.getX(), SIDE), Math.floorDiv(tiny.getY(), SIDE), Math.floorDiv(tiny.getZ(), SIDE));
    }

    static int spot(final BlockPos tiny) {
        return Spot.whole(Math.floorMod(tiny.getX(), SIDE), Math.floorMod(tiny.getY(), SIDE), Math.floorMod(tiny.getZ(), SIDE));
    }

    /** From a place in the real world. */
    Vec3 tiny(final Vec3 place) {
        return place.subtract(Vec3.atLowerCornerOf(base)).scale(SIDE);
    }

    /** And back. */
    AABB real(final AABB tiny) {
        final double one = 1.0 / SIDE;
        return new AABB(tiny.minX * one, tiny.minY * one, tiny.minZ * one, tiny.maxX * one, tiny.maxY * one, tiny.maxZ * one).move(base);
    }

    /** Whether tiny blocks stand there, or may. */
    boolean holds(final BlockPos tiny) {
        return real.isLoaded(real(tiny)) && real.getBlockState(real(tiny)).is(TinyBlockEntity.BLOCK.get());
    }

    /** Whether it is a part of a real block that was carved. */
    boolean rest(final BlockPos tiny) {
        return TinyBlock.in(real, real(tiny)).rest(spot(tiny));
    }

    /** All that was noted, by the real block it lies in and its {@link Spot} there. */
    Map<BlockPos, Map<Integer, BlockState>> changes() {
        final Map<BlockPos, Map<Integer, BlockState>> out = new HashMap<>();
        changed.forEach((p, s) -> out.computeIfAbsent(real(p), k -> new HashMap<>()).put(spot(p), s));
        return out;
    }

    /** A real block is there as itself when it fills its place, so that a tiny flower finds earth; of any other, what fills a tiny block is like stone. */
    @Override
    public BlockState getBlockState(final BlockPos tiny) {
        final BlockState now = changed.get(tiny);
        if (now != null) return now;
        final BlockPos at = real(tiny);
        if (!real.isLoaded(at)) return Blocks.AIR.defaultBlockState();
        final BlockState s = real.getBlockState(at);
        if (s.isAir()) return s;
        if (s.is(TinyBlockEntity.BLOCK.get())) return TinyBlock.in(real, at).state(spot(tiny));
        if (s.isCollisionShapeFullBlock(real, at)) return s;
        final AABB one = real(new AABB(tiny)).move(-at.getX(), -at.getY(), -at.getZ()).deflate(1e-4);
        for (final AABB box : s.getCollisionShape(real, at).toAabbs()) {
            if (box.contains(one.minX, one.minY, one.minZ) && box.contains(one.maxX, one.maxY, one.maxZ)) return Blocks.STONE.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public FluidState getFluidState(final BlockPos tiny) {
        return getBlockState(tiny).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(final BlockPos tiny) {
        return null;
    }

    @Override
    public boolean setBlock(final BlockPos tiny, final BlockState state, final int flags, final int depth) {
        return false;
    }

    void note(final BlockPos tiny, final BlockState state) {
        changed.put(tiny.immutable(), state);
    }

    // ---- the rest of a world, from the real one or not at all -------------------------------------------------------

    @Override
    public boolean isLoaded(final BlockPos tiny) {
        return real.isLoaded(real(tiny));
    }

    @Override
    public boolean hasChunk(final int x, final int z) {
        return true;
    }

    @Override
    public int getMinBuildHeight() {
        return -HIGH;
    }

    @Override
    public int getHeight() {
        return 2 * HIGH;
    }

    @Override
    public int getHeight(final Heightmap.Types kind, final int x, final int z) {
        return -HIGH;
    }

    @Override
    public int getBrightness(final LightLayer kind, final BlockPos tiny) {
        return real.getBrightness(kind, real(tiny));
    }

    @Override
    public int getRawBrightness(final BlockPos tiny, final int darker) {
        return real.getRawBrightness(real(tiny), darker);
    }

    @Override
    public boolean canSeeSky(final BlockPos tiny) {
        return real.canSeeSky(real(tiny));
    }

    @Override
    public Holder<Biome> getBiome(final BlockPos tiny) {
        return real.getBiome(real(tiny));
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(final int x, final int y, final int z) {
        return real.getBiome(base);
    }

    @Override
    public float getShade(final Direction side, final boolean shaded) {
        return 1;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return real.getLightEngine();
    }

    @Override
    public ChunkSource getChunkSource() {
        return real.getChunkSource();
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return ticks;
    }

    /** Whether a block has asked for a tick since this was asked last. None ever comes. */
    boolean waited() {
        final boolean out = ticks.asked;
        ticks.asked = false;
        return out;
    }

    private static final class Asked implements LevelTickAccess<Block> {
        private boolean asked;

        @Override
        public void schedule(final ScheduledTick<Block> tick) {
            asked = true;
        }

        @Override
        public boolean hasScheduledTick(final BlockPos tiny, final Block of) {
            return false;
        }

        @Override
        public boolean willTickThisTick(final BlockPos tiny, final Block of) {
            return false;
        }

        @Override
        public int count() {
            return 0;
        }
    }

    /** It has none. The real one of that number lies somewhere else, and would be loaded for it. */
    @Override
    public ChunkAccess getChunk(final int x, final int z, final ChunkStatus how, final boolean make) {
        throw new UnsupportedOperationException("there are no chunks among tiny blocks");
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public void sendBlockUpdated(final BlockPos tiny, final BlockState from, final BlockState to, final int flags) {
    }

    @Override
    public void playSeededSound(@Nullable final Player but, final double x, final double y, final double z, final Holder<SoundEvent> sound, final SoundSource from, final float loud, final float high, final long seed) {
    }

    @Override
    public void playSeededSound(@Nullable final Player but, final Entity of, final Holder<SoundEvent> sound, final SoundSource from, final float loud, final float high, final long seed) {
    }

    @Override
    public void levelEvent(@Nullable final Player but, final int what, final BlockPos tiny, final int data) {
    }

    @Override
    public void gameEvent(final Holder<GameEvent> what, final Vec3 place, final GameEvent.Context by) {
    }

    @Override
    public void addParticle(final ParticleOptions what, final double x, final double y, final double z, final double dx, final double dy, final double dz) {
    }

    @Override
    public boolean addFreshEntity(final Entity entity) {
        return false;
    }

    @Override
    public void destroyBlockProgress(final int by, final BlockPos tiny, final int how) {
    }

    @Override
    public String gatherChunkSourceStats() {
        return "tiny";
    }

    @Nullable
    @Override
    public Entity getEntity(final int id) {
        return null;
    }

    @Override
    public List<? extends Player> players() {
        return List.of();
    }

    @Override
    public TickRateManager tickRateManager() {
        return real.tickRateManager();
    }

    @Nullable
    @Override
    public MapItemSavedData getMapData(final MapId id) {
        return null;
    }

    @Override
    public void setMapData(final MapId id, final MapItemSavedData data) {
    }

    @Override
    public MapId getFreeMapId() {
        return new MapId(0);
    }

    @Override
    public Scoreboard getScoreboard() {
        return real.getScoreboard();
    }

    @Override
    public RecipeManager getRecipeManager() {
        return real.getRecipeManager();
    }

    @Override
    public PotionBrewing potionBrewing() {
        return real.potionBrewing();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return real.enabledFeatures();
    }

    @Override
    public void setDayTimeFraction(final float part) {
    }

    @Override
    public float getDayTimeFraction() {
        return real.getDayTimeFraction();
    }

    @Override
    public float getDayTimePerTick() {
        return real.getDayTimePerTick();
    }

    @Override
    public void setDayTimePerTick(final float ticks) {
    }

    @Override
    protected LevelEntityGetter<Entity> getEntities() {
        return NOBODY;
    }

    /** No creature lives in it: who stands in the way is asked of the real world. */
    private static final LevelEntityGetter<Entity> NOBODY = new LevelEntityGetter<>() {
        @Nullable
        @Override
        public Entity get(final int id) {
            return null;
        }

        @Nullable
        @Override
        public Entity get(final UUID id) {
            return null;
        }

        @Override
        public Iterable<Entity> getAll() {
            return List.of();
        }

        @Override
        public <U extends Entity> void get(final EntityTypeTest<Entity, U> kind, final AbortableIterationConsumer<U> to) {
        }

        @Override
        public void get(final AABB in, final Consumer<Entity> to) {
        }

        @Override
        public <U extends Entity> void get(final EntityTypeTest<Entity, U> kind, final AABB in, final AbortableIterationConsumer<U> to) {
        }
    };
}
