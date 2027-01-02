package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/** The flame on a tiny candle or torch. The game's own is a speck that the block lets off now and then, a tiny block wide. */
public final class TinyFlame {

    private static final DeferredRegister<ParticleType<?>> KINDS = DeferredRegister.create(Registries.PARTICLE_TYPE, Dwindle.MOD_ID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KIND = KINDS.register("tiny_flame", () -> new SimpleParticleType(false));
    /** How far over the wax it burns, as a share of the candle's block. */
    private static final double OVER = 0.125;
    /** A torch's flame beside a candle's. */
    private static final double TORCH = 2;

    private TinyFlame() {
    }

    static void register(final IEventBus modBus) {
        KINDS.register(modBus);
    }

    /** On a client: one flame for each candle that is lit, and for each torch. */
    static void burn(final Level level, final BlockPos pos, final TinyCells cells) {
        for (final int spot : cells.where(s -> wick(s) != null)) {
            final BlockState s = cells.state(spot);
            final Vec3 at = Spot.corner(spot).add(wick(s).scale(Spot.size(spot))).scale(1.0 / TinyCells.SIDE);
            final boolean soul = s.is(Blocks.SOUL_TORCH) || s.is(Blocks.SOUL_WALL_TORCH);
            level.addParticle(KIND.get(), pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, Spot.size(spot) * (s.getBlock() instanceof TorchBlock ? TORCH : 1), soul ? 1 : 0, 0);
        }
    }

    /** Where it burns, as a share of its block; null for what doesn't. Of a torch as the game has it. */
    @Nullable
    private static Vec3 wick(final BlockState s) {
        if (s.getBlock() instanceof AbstractCandleBlock && s.getValue(AbstractCandleBlock.LIT)) return new Vec3(0.5, TinyCells.outline(s).max(Direction.Axis.Y) + OVER, 0.5);
        if (!(s.getBlock() instanceof TorchBlock)) return null;
        final Vec3 top = new Vec3(0.5, 0.7, 0.5);
        return s.hasProperty(WallTorchBlock.FACING) ? top.add(0, 0.22, 0).relative(s.getValue(WallTorchBlock.FACING).getOpposite(), 0.27) : top;
    }
}
