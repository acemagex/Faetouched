package dev.acemagex.effluvia.land;

import dev.acemagex.effluvia.cloud.CloudBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A full block of the sea floor that shows gas under it: bubbles rise from it for as long as a cloud is right below and water right
 * above. It lets no gas through, and the server knows nothing of the bubbles.
 */
public final class SeepBlock extends Block {

    private static final int BUBBLES = 5;
    private static final double RISE = 0.04;
    private static final int SOUND_ONE_IN = 12;

    public SeepBlock(final BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Whether it bubbles now. */
    public static boolean bubbles(final Level level, final BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof CloudBlock && level.getFluidState(pos.above()).is(FluidTags.WATER);
    }

    @Override
    public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
        if (!bubbles(level, pos)) {
            return;
        }
        final double x = pos.getX() + 0.2 + 0.6 * random.nextDouble();
        final double z = pos.getZ() + 0.2 + 0.6 * random.nextDouble();
        for (int i = 0; i < BUBBLES; i++) {
            level.addAlwaysVisibleParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, pos.getY() + 1 + 0.25 * i, z, 0, RISE, 0);
        }
        if (random.nextInt(SOUND_ONE_IN) == 0) {
            level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.15F + 0.1F * random.nextFloat(), 0.7F + 0.3F * random.nextFloat(), false);
        }
    }
}
