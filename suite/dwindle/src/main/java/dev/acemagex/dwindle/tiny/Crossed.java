package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Bushes and webs that are drawn as two crossed planes. To the game each fills its whole block, so a tiny player would be held and pricked
 * by thin air, several of their lengths before the twigs. For them only what is drawn is there.
 */
public final class Crossed {

    /** Blocks drawn so, which hold or prick whoever is inside. */
    public static final TagKey<Block> CROSSED = TagKey.create(Registries.BLOCK, Dwindle.id("crossed"));

    private Crossed() {
    }

    public static void register(final IEventBus game) {
        game.addListener(LivingIncomingDamageEvent.class, e -> {
            if (e.getSource().is(DamageTypes.SWEET_BERRY_BUSH) && e.getEntity() instanceof Player player && SmallBodies.tiny(player) && !touches(player)) e.setCanceled(true);
        });
    }

    /** Whether such a block lets this body pass: the body is tiny, and touches none of its twigs or threads. */
    public static boolean spares(final Player body, final BlockState state) {
        return state.is(CROSSED) && SmallBodies.tiny(body) && !touches(body);
    }

    /** Whether the body touches the planes of any such block. */
    public static boolean touches(final Player body) {
        final AABB box = body.getBoundingBox();
        for (final BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) {
            final BlockState state = body.level().getBlockState(pos);
            if (!state.is(CROSSED)) continue;
            final Vec3 shifted = state.getOffset(body.level(), pos);
            if (planes(box.getCenter().x - pos.getX() - shifted.x, box.getCenter().z - pos.getZ() - shifted.z, box.getXsize() / 2)) return true;
        }
        return false;
    }

    /**
     * Whether a square touches either diagonal of a block, seen from above.
     *
     * @param x the square's middle, from the block's corner
     * @param half half of its side
     */
    static boolean planes(final double x, final double z, final double half) {
        return Math.abs(x - z) <= 2 * half || Math.abs(x + z - 1) <= 2 * half;
    }
}
