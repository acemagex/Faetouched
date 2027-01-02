package dev.acemagex.wicket.room;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The door of Wicket's own castle, and the way to it. */
class FrameTest {

    @TempDir
    static Path at;
    private static Land castle;
    private static Vec3 arrives;

    @BeforeAll
    static void game() throws IOException {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        arrives = Building.put(at, "", mod -> true, at.resolve("world")).arrives();
        castle = new Land(at.resolve("world"));
    }

    /** The castle, and what somebody has built in it. */
    private record Built(BlockGetter land, Map<BlockPos, BlockState> blocks) implements BlockGetter {

        private Built() {
            this(castle, new HashMap<>());
        }

        private Built fill(final Block b, final int x0, final int y0, final int z0, final int x1, final int y1, final int z1) {
            BlockPos.betweenClosedStream(x0, y0, z0, x1, y1, z1).forEach(p -> blocks.put(p.immutable(), b.defaultBlockState()));
            return this;
        }

        @Override
        public BlockState getBlockState(final BlockPos p) {
            return blocks.getOrDefault(p, land.getBlockState(p));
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
            return land.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return land.getMinBuildHeight();
        }
    }

    /** What the doorway draws into is free in the castle's file, and there are stones on all sides of it. */
    @Test
    void theDoorHasAnOpeningAndStonesAroundIt() throws IOException {
        final Frame door = Building.door();
        assertEquals(5 * 6 * 2, door.blocks().size());
        for (final BlockPos p : BlockPos.betweenClosed(-2, 100, -2, 2, 105, -1)) {
            final boolean inside = Math.abs(p.getX()) <= 1 && p.getY() >= 101 && p.getY() <= 104 && p.getZ() == -1;
            assertEquals(inside, door.isOpen(p), p.toShortString() + " is " + door.blocks().get(p));
        }
        assertFalse(door.has(new BlockPos(0, 101, 0)), "before the door everything is free to change");
        assertFalse(door.has(new BlockPos(3, 101, -1)), "the wall beside it too");
    }

    @Test
    void oneWalksToTheDoorOfWicketsOwnCastle() {
        assertTrue(leads(castle));
        assertEquals(new Vec3(0.5, 101, 6), arrives, "the tests of the doorway look at it from there");
    }

    private static boolean leads(final BlockGetter land) {
        return Walk.leadsToTheDoor(land, arrives);
    }

    @Test
    void aCastleThatNobodyCanUseIsKnown() {
        assertFalse(leads(new Built().fill(Blocks.STONE, 0, 101, 5, 0, 102, 5)), "they arrive with one foot inside a stone");
        assertFalse(leads(new Built().fill(Blocks.STONE, -1, 101, 4, 1, 103, 7).fill(Blocks.AIR, 0, 101, 5, 0, 102, 6)), "they are walled in");
        assertFalse(leads(new Built().fill(Blocks.GLASS_PANE, -1, 101, 0, 1, 104, 0)), "panes stand before the door");
        assertFalse(leads(new Built().fill(Blocks.AIR, -60, -64, -60, 60, 100, 60)), "they fall out of the world");
        assertFalse(leads(new Built().fill(Blocks.AIR, -60, 99, 0, 60, 100, 60)), "the floor lies too deep to come up to the door");
    }

    @Test
    void whatOneGetsOverIsNoWall() {
        assertTrue(leads(new Built().fill(Blocks.STONE, -10, 101, 2, 10, 101, 2)), "one block high");
        assertTrue(leads(new Built().fill(Blocks.LANTERN, -10, 101, 2, 10, 101, 2)), "lanterns");
        assertTrue(leads(new Built().fill(Blocks.WATER, -10, 99, 0, 10, 100, 3)), "a ditch full of water");
        assertTrue(leads(new Built().fill(Blocks.STONE, -8, 101, 2, 10, 110, 2)), "a wall with a gap before the bookshelves");
    }
}
