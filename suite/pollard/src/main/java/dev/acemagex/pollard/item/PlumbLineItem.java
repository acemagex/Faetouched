package dev.acemagex.pollard.item;

import dev.acemagex.pollard.tree.Trunk;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A plumb line: hung on a trunk its string drops straight while the trunk does not, so the gap at the foot shows which way the
 * tree leans and how much. Only the one who hangs it sees it, and their own game draws it: a tree's lean is known from where
 * it stands, so the server has nothing to say.
 */
public final class PlumbLineItem extends Item {

    /** What the client does with a line hung on the tree whose foot is here; nothing on a server. */
    public static Consumer<BlockPos> hang = foot -> { };

    public PlumbLineItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(final UseOnContext ctx) {
        final Optional<BlockPos> foot = Trunk.foot(ctx.getLevel(), ctx.getClickedPos());
        if (foot.isEmpty()) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide) hang.accept(foot.get());
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
}
