package dev.acemagex.wicket.room;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.flight.Plan;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

/**
 * One leaf of the castle's gate. The castle's file has the gate shut, for people to build on; in the castle it stands open, each
 * leaf turned by half a circle about its inner edge, flat against the wall inside. So whoever wants to can walk out.
 *
 * @param blocks where each of its blocks stands while the gate is shut, and how
 * @param rests  what some of them are while it is open
 */
public record Leaf(Plan.Gate gate, boolean isLeft, Map<BlockPos, BlockState> blocks, Map<BlockState, BlockState> rests) {

    private static final Logger LOG = LogUtils.getLogger();

    /** No neighbour changes its shape for it. */
    public static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Both, out of a gate that is shut. */
    public static List<Leaf> ofShut(final BlockGetter l, final Plan.Gate gate) {
        return both(gate, (leaf, p) -> l.getBlockState(p));
    }

    /** Both, out of a gate that is open. */
    public static List<Leaf> ofOpen(final BlockGetter l, final Plan.Gate gate) {
        final Map<BlockState, BlockState> back = new HashMap<>();
        rests(gate).forEach((shut, open) -> back.put(open, shut));
        return both(gate, (leaf, p) -> {
            final BlockState b = turned(l.getBlockState(leaf.opened(p)));
            return back.getOrDefault(b, b);
        });
    }

    private static List<Leaf> both(final Plan.Gate gate, final BiFunction<Leaf, BlockPos, BlockState> from) {
        final Map<BlockState, BlockState> rests = rests(gate);
        final List<Leaf> both = List.of(new Leaf(gate, true, new HashMap<>(), rests), new Leaf(gate, false, new HashMap<>(), rests));
        for (final Leaf leaf : both) {
            for (final BlockPos p : BlockPos.betweenClosed(gate.x0(), gate.y0(), gate.z0(), gate.x1(), gate.y1(), gate.z1())) {
                if (!leaf.has(p.getX())) continue;
                BlockState b = from.apply(leaf, p);
                if (!gate.of().contains(BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString())) continue;
                // both leaves have the middle row of a gate with an odd width: a fence there lets go of the other leaf
                if (gate.isShared(p.getX()) && reaches(b)) b = b.setValue(leaf.isLeft ? BlockStateProperties.EAST : BlockStateProperties.WEST, false);
                leaf.blocks.put(p.immutable(), b);
            }
        }
        return both;
    }

    private static Map<BlockState, BlockState> rests(final Plan.Gate gate) {
        final Map<BlockState, BlockState> rests = new HashMap<>();
        gate.rests().forEach((shut, open) -> {
            try {
                rests.put(block(shut), block(open));
            } catch (final CommandSyntaxException x) {
                LOG.error("Wicket: {} in the castle's gate stays as it is, also while the gate is open: {}", shut, x.getMessage());
            }
        });
        return rests;
    }

    private static BlockState block(final String written) throws CommandSyntaxException {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), written, false).blockState();
    }

    /** What that block of it is while the gate is open. */
    public BlockState resting(final BlockState b) {
        return rests.getOrDefault(b, b);
    }

    /** A fence, a pane: something with arms, of which half would look odd. */
    public static boolean reaches(final BlockState b) {
        return b.hasProperty(BlockStateProperties.EAST) && b.hasProperty(BlockStateProperties.WEST);
    }

    private boolean has(final int x) {
        return gate.isShared(x) || isLeft == 2 * x < gate.x0() + gate.x1();
    }

    /** Where that place of the shut gate is once the gate is open. */
    public BlockPos opened(final BlockPos p) {
        return new BlockPos((isLeft ? 2 * gate.x0() - 1 : 2 * gate.x1() + 1) - p.getX(), p.getY(), 2 * gate.z0() - 1 - p.getZ());
    }

    /** From shut to open, and from open to shut. */
    public static BlockState turned(final BlockState b) {
        return b.rotate(Rotation.CLOCKWISE_180);
    }

    /** Opens the gate for good. Where something stands in a leaf's way, that stays and the leaf has a hole. */
    static void open(final ServerLevel l, final Plan.Gate gate) {
        final List<Leaf> both = ofShut(l, gate);
        both.forEach(leaf -> leaf.blocks.keySet().forEach(p -> l.setBlock(p, Blocks.AIR.defaultBlockState(), QUIETLY)));
        both.forEach(leaf -> leaf.stand(l));
    }

    /** Its blocks, where they are while the gate is open. */
    public void stand(final Level l) {
        blocks.forEach((p, b) -> {
            final BlockPos q = opened(p);
            if (l.getBlockState(q).isAir()) l.setBlock(q, turned(resting(b)), QUIETLY);
        });
    }
}
