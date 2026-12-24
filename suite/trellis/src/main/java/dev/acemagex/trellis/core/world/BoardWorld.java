package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Where a board stands, and how the rules' tiles and pests are made there: the same for the test host and for Stint,
 * which differ only in how a block is set ({@link Setter}). {@code origin} is tile (0, 0)'s soil. Server thread only.
 */
public record BoardWorld(ServerLevel level, BlockPos origin, int width, int depth) {

    public BoardWorld {
        origin = origin.immutable();
    }

    /** Sets a block of the board, so that whoever watches the plot expects it. */
    @FunctionalInterface
    public interface Setter {
        void set(BlockPos pos, BlockState state);
    }

    public boolean contains(final BlockPos p) {
        return p.getX() >= origin.getX() && p.getX() < origin.getX() + width && p.getZ() >= origin.getZ() && p.getZ() < origin.getZ() + depth
                && p.getY() >= origin.getY() && p.getY() <= origin.getY() + 2;
    }

    public Tile tile(final BlockPos p) {
        return new Tile(p.getX() - origin.getX(), p.getZ() - origin.getZ());
    }

    public BlockPos ground(final Tile t) {
        return origin.offset(t.x(), 0, t.z());
    }

    // ---- tiles --------------------------------------------------------------------------------------------------

    /** The air above the board, its third layer, cleared where something stands in it. */
    public void clearAbove(final Setter setter) {
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                final BlockPos p = origin.offset(x, 2, z);
                if (!level.getBlockState(p).isAir()) setter.set(p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A tile's ground and what stands on it; a plant's species and a weed's type go into its block entity. {@code shown}: with its short effect. */
    public void place(final Setter setter, final Tile at, final TileState state, final boolean shown) {
        final BlockPos g = ground(at);
        final Optional<TileState> was = shown ? read(at) : Optional.empty();
        final BlockState stood = level.getBlockState(g.above());
        setter.set(g, TrellisRegistry.SOIL.get().defaultBlockState().setValue(TileBlocks.HELD, true)
                .setValue(TileBlocks.TILLED, state.tilled()).setValue(TileBlocks.RING, state.ring()).setValue(TileBlocks.EDGE, state.edge()));
        final BlockPos up = g.above();
        final Top top = state.top();
        setter.set(up, switch (top) {
            case Top.Rock r -> TrellisRegistry.ROCK.get().defaultBlockState().setValue(TileBlocks.HELD, true).setValue(TileBlocks.SIZE, r.size());
            case Top.Grass gr -> TrellisRegistry.GRASS.get().defaultBlockState().setValue(TileBlocks.HELD, true).setValue(TileBlocks.TALL, gr.tall());
            case Top.Obstacle o -> TrellisRegistry.OBSTACLE.get().defaultBlockState().setValue(TileBlocks.HELD, true).setValue(TileBlocks.VARIANT, o.variant());
            case Top.Weed w -> TrellisRegistry.WEED.get().defaultBlockState().setValue(TileBlocks.HELD, true).setValue(TileBlocks.HEALTH, Math.max(1, Math.min(4, w.health())));
            case Top.Plant pl -> TrellisRegistry.PLANT.get().defaultBlockState().setValue(TileBlocks.HELD, true).setValue(TileBlocks.STAGE, pl.stage())
                    .setValue(TileBlocks.DRY, pl.dry()).setValue(TileBlocks.POLLINATING, pl.pollinating()).setValue(TileBlocks.ENCHANTED, pl.enchanted())
                    .setValue(TileBlocks.DEFENDED, pl.defended()).setValue(TileBlocks.MAGICAL, pl.magical());
            default -> Blocks.AIR.defaultBlockState();
        });
        final String id = top instanceof Top.Weed w ? w.type() : top instanceof Top.Plant pl ? pl.species() : null;
        if (id != null && level.getBlockEntity(up) instanceof TileEntity t) t.id(id);
        was.flatMap(w -> TileEffect.of(w, state)).ifPresent(e -> e.play(level, up, stood));
    }

    /** What {@link #place} made of a tile, read back from its blocks; empty where no held tile stands (a garden only now being laid). */
    public Optional<TileState> read(final Tile at) {
        final BlockPos g = ground(at);
        final BlockState soil = level.getBlockState(g);
        if (!(soil.getBlock() instanceof TileBlocks.Soil) || !soil.getValue(TileBlocks.HELD)) return Optional.empty();
        final BlockState s = level.getBlockState(g.above());
        final String id = level.getBlockEntity(g.above()) instanceof TileEntity t ? t.id() : "";
        final Top top = switch (s.getBlock()) {
            case TileBlocks.Rock r -> new Top.Rock(s.getValue(TileBlocks.SIZE));
            case TileBlocks.Grass r -> new Top.Grass(s.getValue(TileBlocks.TALL));
            case TileBlocks.Obstacle r -> new Top.Obstacle(s.getValue(TileBlocks.VARIANT));
            case TileBlocks.Weed r -> new Top.Weed(id, s.getValue(TileBlocks.HEALTH));
            case TileBlocks.Plant r -> new Top.Plant(id, s.getValue(TileBlocks.STAGE), s.getValue(TileBlocks.DRY), s.getValue(TileBlocks.POLLINATING),
                    s.getValue(TileBlocks.ENCHANTED), s.getValue(TileBlocks.DEFENDED), s.getValue(TileBlocks.MAGICAL));
            default -> Top.NONE;
        };
        return Optional.of(new TileState(soil.getValue(TileBlocks.EDGE), soil.getValue(TileBlocks.TILLED), soil.getValue(TileBlocks.RING), top));
    }

    /**
     * The plot afterwards (C19, G7), read from the blocks alone, so it works for a garden whose session cannot be read:
     * every held tile turned ordinary, the edge's mark gone, a plant neither dry nor pollinating nor defended any more,
     * and any weed still there removed, with every plant whose ground is gone.
     * (The rules lay a pollinating plant's and a weed's tile anew as they end.)
     */
    public void ordinary(final Setter setter) {
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                for (int y = 0; y <= 1; y++) {
                    final BlockPos p = origin.offset(x, y, z);
                    final BlockState s = level.getBlockState(p);
                    if (!TrellisRegistry.isTile(s.getBlock()) || !s.getValue(TileBlocks.HELD)) continue;
                    if (s.getBlock() instanceof TileBlocks.Weed || s.getBlock() instanceof TileBlocks.Growing && !level.getBlockState(p.below()).is(GardeningTool.PLOT_GROUND)) {
                        setter.set(p, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    BlockState next = s.setValue(TileBlocks.HELD, false);
                    for (final BooleanProperty play : List.of(TileBlocks.EDGE, TileBlocks.DRY, TileBlocks.POLLINATING, TileBlocks.DEFENDED)) {
                        if (next.hasProperty(play)) next = next.setValue(play, false);
                    }
                    setter.set(p, next);
                }
            }
        }
    }

    // ---- pests --------------------------------------------------------------------------------------------------

    /** Makes a pest's entity, bound to its board, as the garden's own data has its type; nothing when its place is not loaded. */
    public void spawn(final Board board, final PestState pest) {
        final PestType pt = board.play().flatMap(s -> s.pestType(pest)).orElse(null);
        if (pt == null) return;
        final double wx = origin.getX() + pest.x() + 0.5;
        final double wz = origin.getZ() + pest.z() + 0.5;
        if (!level.isLoaded(BlockPos.containing(wx, origin.getY(), wz))) return;
        final EntityType<? extends PestEntity> type = switch (pt.movement()) {
            case FLYING -> TrellisRegistry.FLYING_PEST.get();
            case BURROWING -> TrellisRegistry.BURROWING_PEST.get();
            default -> TrellisRegistry.WALKING_PEST.get();
        };
        final PestEntity e = type.create(level);
        if (e == null) return;
        e.setUUID(pest.id());
        e.bind(board, pest.type(), pt);
        e.moveTo(wx, origin.getY() + 1, wz, 0, 0);
        e.setInvisible(pest.under());
        level.addFreshEntity(e);
    }

    public void remove(final UUID pest, final boolean shown) {
        final Entity e = level.getEntity(pest);
        if (e == null) return;
        if (shown) {
            level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.2, e.getZ(), 6, 0.2, 0.1, 0.2, 0.02);
            level.playSound(null, e.blockPosition(), TileEffect.Sounds.PEST_GONE.get(), SoundSource.NEUTRAL, 0.7f, 1);
        }
        e.discard();
    }

    /** A pest the rules keep and no entity carries (its chunk unloaded and loaded again, a restart): made again. */
    public void respawn(final Board board, final GardenSession session) {
        for (final PestState p : List.copyOf(session.pests())) if (level.getEntity(p.id()) == null) spawn(board, p);
    }

    /** The same, now and then while the garden plays, and only where entities move: elsewhere one may be there and not be found. */
    public void respawnMissing(final Board board, final GardenSession session) {
        for (final PestState p : List.copyOf(session.pests())) {
            final BlockPos at = BlockPos.containing(origin.getX() + p.x() + 0.5, origin.getY() + 1, origin.getZ() + p.z() + 0.5);
            if (level.getEntity(p.id()) == null && level.isPositionEntityTicking(at)) spawn(board, p);
        }
    }

    /** The rules may have sent a burrower under this tick (its meal ended): hidden now, not at its next entity tick. */
    public void hide(final GardenSession session) {
        for (final PestState p : session.pests()) {
            if (level.getEntity(p.id()) instanceof PestEntity.Burrowing b) b.setInvisible(p.under());
        }
    }
}
