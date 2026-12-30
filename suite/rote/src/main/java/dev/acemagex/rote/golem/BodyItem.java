package dev.acemagex.rote.golem;

import dev.acemagex.rote.RoteThings;
import dev.acemagex.rote.hearth.HearthEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A golem's body, not awake: set on the ground near a burning hearth it wakes, and looks where whoever set it looked. */
public final class BodyItem extends Item {

    public BodyItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(final UseOnContext context) {
        final Level level = context.getLevel();
        final BlockPos at = context.getClickedPos().above();
        if (context.getClickedFace() != Direction.UP || context.getPlayer() == null || !context.getPlayer().mayBuild()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        final Optional<BlockPos> hearth = burning(server, at);
        final Optional<Golem> golem = hearth.flatMap(h -> stand(server, at, context.getHorizontalDirection(), h));
        if (golem.isEmpty()) {
            context.getPlayer().displayClientMessage(Component.translatable(hearth.isEmpty() ? "rote.body.no_hearth" : "rote.body.no_room"), true);
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, context.getPlayer());
        golem.get().playSound(SoundEvents.PACKED_MUD_PLACE, 1F, 0.6F);
        return InteractionResult.CONSUME;
    }

    /** The nearest hearth that burns, within a golem's reach. */
    static Optional<BlockPos> burning(final ServerLevel level, final BlockPos at) {
        return BlockPos.findClosestMatch(at, Work.REACH, Work.REACH, p -> level.isLoaded(p) && level.getBlockState(p).is(RoteThings.HEARTH) && level.getBlockEntity(p) instanceof HearthEntity h && h.lit());
    }

    /** Wakes a golem there; empty where it has no room. */
    public static Optional<Golem> stand(final ServerLevel level, final BlockPos at, final Direction faces, final BlockPos hearth) {
        final Golem golem = RoteThings.GOLEM.get().create(level);
        if (golem == null) return Optional.empty();
        golem.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, faces.toYRot(), 0);
        golem.setYHeadRot(faces.toYRot());
        golem.setYBodyRot(faces.toYRot());
        if (!level.noCollision(golem)) return Optional.empty();
        golem.wake(hearth);
        return level.addFreshEntity(golem) ? Optional.of(golem) : Optional.empty();
    }
}
