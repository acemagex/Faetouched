package dev.acemagex.stint.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.work.WorkpiecesImpl;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * {@code /stint test carve} (0.7.0, under {@code -Dstint.test=true}): the author's one setup. Three blocks in front of
 * the player, on the ground, a row from left to right two blocks apart: a workpiece (right-click it, then hold attack:
 * carve the staff free, then hold use to trace the line on its shaft; sneak and right-click with an empty hand lifts it off
 * and gives back an oak log, or the piece half worked), a 3 by 2 by 3 blob of cut sandstone with a raw
 * gold block at its top middle (right-click, hold attack: carving at block resolution), and a polished andesite wall 3
 * wide and 2 high (right-click, hold use: trace the line across it). The air they stand in is cleared first. Internal.
 */
public final class CarveSetup {

    private CarveSetup() {
    }

    public static int run(final CommandSourceStack src) throws CommandSyntaxException {
        final ServerPlayer player = src.getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final Direction right = ahead.getClockWise();
        final BlockPos base = player.blockPosition().relative(ahead, 3);
        // clear a strip 3 deep, 11 wide, 3 high in front, so each piece stands in air on what is there
        for (int across = -1; across <= 9; across++) {
            for (int deep = 0; deep <= 2; deep++) {
                for (int up = 0; up <= 2; up++) level.setBlock(base.relative(right, across).relative(ahead, deep).above(up), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // from an item, so it can be lifted off again (0.14.0); by code where the player's own placing is refused
        if (WorkpiecesImpl.INSTANCE.placeFrom(player, base, Direction.UP, new ItemStack(Items.OAK_LOG), false, Optional.empty()) != WorkpieceResult.DONE) {
            WorkpiecesImpl.INSTANCE.place(level, base);
        }
        final BlockPos blob = base.relative(right, 2);
        for (int a = 0; a < 3; a++) for (int d = 0; d < 3; d++) for (int u = 0; u < 2; u++) level.setBlock(blob.relative(right, a).relative(ahead, d).above(u), Blocks.CUT_SANDSTONE.defaultBlockState(), 3);
        level.setBlock(blob.relative(right, 1).relative(ahead, 1).above(1), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), 3);
        // the wall's path is on its north face at y 0.5 from its lowest corner: the wall runs west to east
        final BlockPos wall = base.relative(right, 6).relative(ahead, 1);
        for (int x = 0; x < 3; x++) for (int y = 0; y < 2; y++) level.setBlock(wall.offset(x, y, 0), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
        src.sendSuccess(() -> Component.literal("stint test: a workpiece, a sandstone blob with its gold block, and a wall (trace its north face) in front of you"), false);
        return 1;
    }
}
