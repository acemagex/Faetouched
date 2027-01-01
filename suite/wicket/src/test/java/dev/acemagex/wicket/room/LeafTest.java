package dev.acemagex.wicket.room;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.flight.Plan;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LeafTest {

    @BeforeAll
    static void game() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record Land(Map<BlockPos, BlockState> blocks) implements BlockGetter {

        @Override
        public BlockState getBlockState(final BlockPos p) {
            return blocks.getOrDefault(p, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(final BlockPos p) {
            return getBlockState(p).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(final BlockPos p) {
            return null;
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    /** A front of fences that hold each other, stairs that look at one side, and one stone that is no part of it. */
    private static Land shut(final Plan.Gate g) {
        final Land l = new Land(new HashMap<>());
        for (int x = g.x0(); x <= g.x1(); x++) {
            for (int y = g.y0(); y <= g.y1(); y++) {
                l.blocks.put(new BlockPos(x, y, g.z1()), Blocks.DARK_OAK_FENCE.defaultBlockState().setValue(BlockStateProperties.EAST, x < g.x1()).setValue(BlockStateProperties.WEST, x > g.x0()));
                l.blocks.put(new BlockPos(x, y, g.z0()), Blocks.OAK_STAIRS.defaultBlockState());
            }
        }
        l.blocks.put(new BlockPos(g.x0(), g.y0(), g.z0()), Blocks.STONE.defaultBlockState());
        return l;
    }

    /** The castle opens it and the game draws it shut: both must mean the same gate, of any width. */
    @Test
    void whatWasOpenedCanBeToldShutAgain() {
        for (final int wide : new int[] {1, 2, 8, 9}) {
            final Plan.Gate g = new Plan.Gate(-4, 101, 20, -5 + wide, 103, 22, Set.of("minecraft:dark_oak_fence", "minecraft:oak_stairs"), Map.of());
            final List<Leaf> shut = Leaf.ofShut(shut(g), g);
            final Land open = new Land(new HashMap<>());
            for (final Leaf leaf : shut) {
                leaf.blocks().forEach((p, b) -> {
                    final BlockPos q = leaf.opened(p);
                    assertEquals(p, leaf.opened(q));
                    assertTrue(q.getX() < g.x0() || q.getX() > g.x1(), "it stands in the way at " + q);
                    assertTrue(q.getZ() < g.z0() && q.getZ() >= g.z0() - 3, "it isn't flat against the wall at " + q);
                    assertEquals(null, open.blocks.put(q, Leaf.turned(b)), "two in one place: " + q);
                });
            }
            assertEquals(shut, Leaf.ofOpen(open, g), wide + " wide");
            // both leaves have the middle row of an odd one, and the stone stays where it is
            assertEquals(3 * (wide * 2 + wide % 2 * 2) - (wide == 1 ? 2 : 1), open.blocks.size(), wide + " wide");
        }
    }

    /** What shines in the gate goes out while it stands open, and is there again in the one that is told shut. */
    @Test
    void theOpenGateRests() {
        final BlockState lamp = Blocks.OCHRE_FROGLIGHT.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z), out = Blocks.YELLOW_STAINED_GLASS.defaultBlockState();
        final Plan.Gate g = new Plan.Gate(0, 101, 20, 1, 101, 20, Set.of("minecraft:ochre_froglight"), Map.of("minecraft:ochre_froglight[axis=z]", "minecraft:yellow_stained_glass", "minecraft:no_such_thing", "minecraft:stone"));
        final Land shut = new Land(new HashMap<>(Map.of(new BlockPos(0, 101, 20), lamp, new BlockPos(1, 101, 20), lamp))), open = new Land(new HashMap<>());
        for (final Leaf leaf : Leaf.ofShut(shut, g)) leaf.blocks().forEach((p, b) -> open.blocks.put(leaf.opened(p), Leaf.turned(leaf.resting(b))));
        assertEquals(List.of(out, out), List.copyOf(open.blocks.values()));
        assertEquals(Leaf.ofShut(shut, g), Leaf.ofOpen(open, g));
    }

    @Test
    void theLeavesLetGoOfEachOther() {
        final Plan.Gate g = new Plan.Gate(-1, 101, 20, 1, 101, 20, Set.of("minecraft:dark_oak_fence"), Map.of());
        final Land l = new Land(new HashMap<>());
        for (int x = -1; x <= 1; x++) l.blocks.put(new BlockPos(x, 101, 20), Blocks.DARK_OAK_FENCE.defaultBlockState().setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true));
        final BlockPos middle = new BlockPos(0, 101, 20);
        final BlockState left = Leaf.ofShut(l, g).get(0).blocks().get(middle), right = Leaf.ofShut(l, g).get(1).blocks().get(middle);
        assertFalse(left.getValue(BlockStateProperties.EAST));
        assertTrue(left.getValue(BlockStateProperties.WEST));
        assertTrue(right.getValue(BlockStateProperties.EAST));
        assertFalse(right.getValue(BlockStateProperties.WEST));
    }
}
