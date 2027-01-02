package dev.acemagex.dwindle.hands;

import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.EmptyBlockGetter;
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
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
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
 *
 * <p>There are two of each: in the other one a block is a small piece, half as large. What is noted in one is seen in the other.
 */
final class TinyLevel extends Level implements TinyBlock.Halves {

    /** One place of the small pieces, among the eight of a tiny block. */
    private static final double HALF = 0.5;
    /** So little of a body reaches over by rounding alone. */
    private static final double SKIN = 1e-4;
    /** Far more than anybody asks for: it has no top and no bottom. */
    private static final int HIGH = 4096;

    /** The one of the world that was built in last. */
    @Nullable
    private static TinyLevel last;

    private final ServerLevel real;
    /** Places to an edge of a real block. */
    private final int side;
    /** The same world by small pieces; that one has none. */
    @Nullable
    private final TinyLevel halves;
    private BlockPos base = BlockPos.ZERO;
    /** By the real block and the {@link Spot} in it. */
    private final Map<BlockPos, Map<Integer, Piece>> changed;
    private final Asked ticks = new Asked();
    /** Where an item is asked what it would set down, and what it said. */
    @Nullable
    private BlockPos asked;
    @Nullable
    private BlockState offered;

    private TinyLevel(final ServerLevel real, final boolean small, final Map<BlockPos, Map<Integer, Piece>> changed) {
        super((WritableLevelData) real.getLevelData(), real.dimension(), real.registryAccess(), real.dimensionTypeRegistration(), real.getProfilerSupplier(), true, false, 0, 0);
        this.real = real;
        this.changed = changed;
        this.side = small ? 2 * TinyCells.SIDE : TinyCells.SIDE;
        this.halves = small ? null : new TinyLevel(real, true, changed);
    }

    /** Counted from this real block on, with nothing changed yet. */
    static TinyLevel from(final ServerLevel real, final BlockPos base) {
        if (last == null || last.real != real) last = new TinyLevel(real, false, new HashMap<>());
        last.changed.clear();
        for (final TinyLevel l : List.of(last, last.halves)) {
            l.base = base.immutable();
            l.ticks.asked = false;
        }
        return last;
    }

    /** The same world, with the same notes, in which a block is a small piece. */
    TinyLevel halves() {
        return halves == null ? this : halves;
    }

    /** Whether it is that one. */
    boolean small() {
        return halves == null;
    }

    /** A server that stopped isn't held on to. */
    static void forget() {
        last = null;
    }

    // ---- what stands where ------------------------------------------------------------------------------------------

    /** The real block that a tiny one lies in. */
    BlockPos real(final BlockPos tiny) {
        return base.offset(Math.floorDiv(tiny.getX(), side), Math.floorDiv(tiny.getY(), side), Math.floorDiv(tiny.getZ(), side));
    }

    int spot(final BlockPos tiny) {
        final int x = Math.floorMod(tiny.getX(), side), y = Math.floorMod(tiny.getY(), side), z = Math.floorMod(tiny.getZ(), side);
        return small() ? Spot.small(x, y, z) : Spot.whole(x, y, z);
    }

    /** And back: where a {@link Spot} of this size lies here. */
    BlockPos place(final BlockPos in, final int spot) {
        return Spot.place(spot).offset(in.subtract(base).multiply(side));
    }

    /** From a place in the real world. */
    Vec3 tiny(final Vec3 place) {
        return place.subtract(Vec3.atLowerCornerOf(base)).scale(side);
    }

    /** And back. */
    AABB real(final AABB tiny) {
        final double one = 1.0 / side;
        return new AABB(tiny.minX * one, tiny.minY * one, tiny.minZ * one, tiny.maxX * one, tiny.maxY * one, tiny.maxZ * one).move(base);
    }

    /** What somebody set down there, of the size that a block has here; else air. What is left of a real block is none: it never changes by what goes on beside it. */
    Piece piece(final BlockPos tiny) {
        final BlockPos at = real(tiny);
        if (!real.isLoaded(at) || !real.getBlockState(at).is(TinyBlockEntity.BLOCK.get())) return Piece.AIR;
        final TinyCells cells = TinyBlock.in(real, at);
        return cells.rest(spot(tiny)) ? Piece.AIR : one(at, cells, spot(tiny));
    }

    private Piece one(final BlockPos at, final TinyCells cells, final int spot) {
        final Piece now = changed.getOrDefault(at, Map.of()).get(spot);
        return now != null ? now : cells.piece(spot);
    }

    private BlockState stands(final BlockPos at, final TinyCells cells, final int spot) {
        return one(at, cells, spot).state();
    }

    /** All that was noted, by the real block it lies in and its {@link Spot} there. */
    Map<BlockPos, Map<Integer, Piece>> changes() {
        return changed;
    }

    /** Where small pieces may notice what was noted of whole tiny blocks: all eight places in each. */
    List<BlockPos> touched() {
        final List<BlockPos> out = new ArrayList<>();
        changed.forEach((in, what) -> what.keySet().forEach(spot -> {
            if (Spot.small(spot)) return;
            final BlockPos from = Spot.place(spot).multiply(2).offset(in.subtract(base).multiply(side));
            BlockPos.betweenClosed(from, from.offset(1, 1, 1)).forEach(p -> out.add(p.immutable()));
        }));
        return out;
    }

    /** A real block is there as itself when it fills its place, so that a tiny flower finds earth; of any other, what fills a tiny block is like stone. */
    @Override
    public BlockState getBlockState(final BlockPos tiny) {
        final BlockPos at = real(tiny);
        if (!real.isLoaded(at)) return Blocks.AIR.defaultBlockState();
        final BlockState s = real.getBlockState(at);
        if (s.isAir() || s.is(TinyBlockEntity.BLOCK.get())) {
            final TinyCells cells = TinyBlock.in(real, at);
            final BlockState one = stands(at, cells, spot(tiny));
            return small() && one.isAir() ? half(stands(at, cells, Spot.cell(spot(tiny))), tiny) : one;
        }
        if (s.isCollisionShapeFullBlock(real, at)) return s;
        final AABB one = real(new AABB(tiny)).move(-at.getX(), -at.getY(), -at.getZ()).deflate(1e-4);
        for (final AABB box : s.getCollisionShape(real, at).toAabbs()) {
            if (box.contains(one.minX, one.minY, one.minZ) && box.contains(one.maxX, one.maxY, one.maxZ)) return Blocks.STONE.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * A whole tiny block, as it is met in one of its eight places: itself where it fills all, like stone where it fills this one, and where it
     * only reaches into it the block of tiny ones, whose body here is {@link #part}.
     */
    private static BlockState half(final BlockState whole, final BlockPos tiny) {
        if (whole.isAir()) return whole;
        final AABB place = place(tiny);
        final AABB in = place.deflate(SKIN);
        if (TinyCells.outline(whole).toAabbs().stream().noneMatch(in::intersects)) return Blocks.AIR.defaultBlockState();
        if (whole.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) return whole;
        return Shapes.joinIsNotEmpty(Shapes.create(place), body(whole), BooleanOp.ONLY_FIRST) ? TinyBlockEntity.BLOCK.get().defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** In its tiny block. */
    private static AABB place(final BlockPos tiny) {
        return new AABB(0, 0, 0, HALF, HALF, HALF).move(HALF * (tiny.getX() & 1), HALF * (tiny.getY() & 1), HALF * (tiny.getZ() & 1));
    }

    private static VoxelShape body(final BlockState whole) {
        return whole.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** What of a whole tiny block lies in this place, as large as the place is here. */
    @Override
    public VoxelShape part(final BlockPos tiny) {
        return part(tiny, TinyLevel::body);
    }

    @Override
    public VoxelShape holds(final BlockPos tiny) {
        return part(tiny, s -> s.getBlockSupportShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    private VoxelShape part(final BlockPos tiny, final Function<BlockState, VoxelShape> of) {
        final BlockPos at = real(tiny);
        if (!small() || !real.isLoaded(at)) return Shapes.empty();
        final AABB place = place(tiny);
        final double twice = 1 / HALF;
        return of.apply(stands(at, TinyBlock.in(real, at), Spot.cell(spot(tiny)))).toAabbs().stream().filter(place.deflate(SKIN)::intersects).map(place::intersect)
                .map(b -> Shapes.create((b.minX - place.minX) * twice, (b.minY - place.minY) * twice, (b.minZ - place.minZ) * twice, (b.maxX - place.minX) * twice, (b.maxY - place.minY) * twice, (b.maxZ - place.minZ) * twice))
                .reduce(Shapes.empty(), Shapes::or);
    }

    /** Whether a small piece has no place there any more: the tiny block that it stood beside has grown into it. */
    boolean filled(final BlockPos tiny) {
        final BlockPos at = real(tiny);
        return small() && !half(stands(at, TinyBlock.in(real, at), Spot.cell(spot(tiny))), tiny).isAir();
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

    /** Nothing is set here. What an item wanted to set where it was asked to is remembered. */
    @Override
    public boolean setBlock(final BlockPos tiny, final BlockState state, final int flags, final int depth) {
        if (tiny.equals(asked)) offered = state;
        return false;
    }

    /** What an item would set down here, by its own code: a torch knows floor and wall, and a door looks for its hinge. Null when nothing would stand. */
    @Nullable
    BlockState offers(final BlockItem item, final BlockPlaceContext to) {
        asked = to.getClickedPos();
        offered = null;
        try {
            item.place(to);
        } finally {
            asked = null;
        }
        return offered;
    }

    /** What is set down there, or that nothing is there any more. */
    void note(final BlockPos tiny, final Piece now) {
        changed.computeIfAbsent(real(tiny), k -> new HashMap<>()).put(spot(tiny), now);
    }

    /** The one that stands there is in another state: it carries on what it did. */
    void note(final BlockPos tiny, final BlockState now) {
        final BlockPos at = real(tiny);
        note(tiny, one(at, TinyBlock.in(real, at), spot(tiny)).now(now));
    }

    // ---- the rest of a world, from the real one or not at all -------------------------------------------------------

    /** There are no wires: a lever beside a door doesn't hold it open. */
    @Override
    public int getSignal(final BlockPos tiny, final Direction from) {
        return 0;
    }

    @Override
    public int getDirectSignal(final BlockPos tiny, final Direction from) {
        return 0;
    }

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
