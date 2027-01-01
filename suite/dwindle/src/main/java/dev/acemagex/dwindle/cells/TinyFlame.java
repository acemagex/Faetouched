package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The flame on a tiny candle. The game's own is a speck that the block lets off now and then, a tiny block wide. */
public final class TinyFlame {

    private static final DeferredRegister<ParticleType<?>> KINDS = DeferredRegister.create(Registries.PARTICLE_TYPE, Dwindle.MOD_ID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KIND = KINDS.register("tiny_flame", () -> new SimpleParticleType(false));
    /** How far over the wax it burns, as a share of the candle's block. */
    private static final double OVER = 0.125;

    private TinyFlame() {
    }

    static void register(final IEventBus modBus) {
        KINDS.register(modBus);
    }

    /** On a client: one flame for each candle that is lit. */
    static void burn(final Level level, final BlockPos pos, final TinyCells cells) {
        for (final int spot : cells.where(s -> s.getBlock() instanceof AbstractCandleBlock && s.getValue(AbstractCandleBlock.LIT))) {
            final VoxelShape wax = TinyCells.outline(cells.state(spot));
            final Vec3 at = Spot.corner(spot).add(new Vec3(0.5, wax.max(Direction.Axis.Y) + OVER, 0.5).scale(Spot.size(spot))).scale(1.0 / TinyCells.SIDE);
            level.addParticle(KIND.get(), pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, Spot.size(spot), 0, 0);
        }
    }
}
