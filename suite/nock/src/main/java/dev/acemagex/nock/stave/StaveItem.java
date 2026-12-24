package dev.acemagex.nock.stave;

import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.WorkpieceResult;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.SoundType;

/** The wood of one bow. Used on a block it stands there as a workpiece of Stint's, two blocks high, to be carved. */
public final class StaveItem extends Item {

    public StaveItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(final UseOnContext use) {
        if (use.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(use.getPlayer() instanceof ServerPlayer player)) return InteractionResult.FAIL;
        final BlockPos at = new BlockPlaceContext(use).getClickedPos();
        final WorkpieceResult placed = StintApi.workpieces().placeFrom(player, at, use.getClickedFace(), use.getItemInHand(), true, Optional.empty());
        if (placed != WorkpieceResult.DONE) {
            player.displayClientMessage(Component.translatable(Staves.whyNot(placed)), true);
            return InteractionResult.FAIL;
        }
        use.getLevel().playSound(null, at, SoundType.WOOD.getPlaceSound(), SoundSource.BLOCKS, 1, 0.8F);
        return InteractionResult.CONSUME;
    }
}
