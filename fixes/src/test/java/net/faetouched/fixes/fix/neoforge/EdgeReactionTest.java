package net.faetouched.fixes.fix.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class EdgeReactionTest {

    /** The chunks asked about, so that a test sees which they were; the listed ones are not made. */
    private static boolean beside(int x, int z, List<String> asked, String... unmade) {
        return EdgeReaction.besideUnmadeLand(x, z, (cx, cz) -> {
            asked.add(cx + "," + cz);
            return !List.of(unmade).contains(cx + "," + cz);
        });
    }

    @Test
    void aBlockInsideItsChunkAsksNothing() {
        final List<String> asked = new ArrayList<>();
        assertFalse(EdgeReaction.onChunkEdge(8, 8));
        assertFalse(EdgeReaction.onChunkEdge(1, 14));
        assertFalse(beside(8, 8, asked, "0,0", "1,0", "-1,0"));
        assertEquals(List.of(), asked);
    }

    @Test
    void eachEdgeAsksTheChunkAcrossIt() {
        final List<String> west = new ArrayList<>();
        assertTrue(beside(32, 40, west, "1,2"));
        assertEquals(List.of("1,2"), west);
        final List<String> east = new ArrayList<>();
        assertTrue(beside(47, 40, east, "3,2"));
        assertEquals(List.of("3,2"), east);
        final List<String> north = new ArrayList<>();
        assertTrue(beside(40, 32, north, "2,1"));
        assertEquals(List.of("2,1"), north);
        final List<String> south = new ArrayList<>();
        assertTrue(beside(40, 47, south, "2,3"));
        assertEquals(List.of("2,3"), south);
    }

    @Test
    void anEdgeBesideMadeLandPutsNothingOff() {
        assertFalse(beside(47, 40, new ArrayList<>(), "1,2"));
    }

    @Test
    void aCornerAsksBothChunksBesideItAndNeverTheOneAcrossTheCorner() {
        final List<String> asked = new ArrayList<>();
        assertFalse(beside(47, 47, asked, "3,3"));
        assertEquals(List.of("3,2", "2,3"), asked);
        assertTrue(beside(47, 47, new ArrayList<>(), "2,3"));
    }

    @Test
    void negativeCoordinatesLieInTheirOwnChunks() {
        // the probe's place of 2026-12-29: block -208 is the first of chunk -13
        final List<String> asked = new ArrayList<>();
        assertTrue(EdgeReaction.onChunkEdge(-208, -84));
        assertTrue(beside(-208, -84, asked, "-14,-6"));
        assertEquals(List.of("-14,-6"), asked);
        assertTrue(beside(-193, -84, new ArrayList<>(), "-12,-6"));
    }

    /** The put-off reaction rides on a block tick of the liquid, which would be lost if LiquidBlock had one of its own. */
    @Test
    void liquidBlocksStillHaveNoTickOfTheirOwn() throws IOException {
        assertTrue(method(LiquidBlock.class, "tick").isEmpty(), "LiquidBlock has a tick now: look at it first");
        assertEquals(1, method(LiquidBlock.class, "neighborChanged").size());
    }

    @Test
    void theTwoHooksFindWhatTheyHang() throws IOException, NoSuchFieldException {
        assertEquals(1, method(FluidInteractionRegistry.class, "canInteract").size());
        FluidInteractionRegistry.class.getDeclaredField("INTERACTIONS");
        int ticks = 0;
        for (MethodNode m : method(ServerLevel.class, "tickBlock")) {
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode call && call.name.equals("tick")
                        && call.owner.equals("net/minecraft/world/level/block/state/BlockState")) {
                    ticks++;
                }
            }
        }
        assertEquals(1, ticks, "ServerLevel.tickBlock runs a block's tick in one place");
    }

    private static List<MethodNode> method(Class<?> of, String name) throws IOException {
        final ClassNode node = new ClassNode();
        final String file = "/" + of.getName().replace('.', '/') + ".class";
        try (InputStream in = EdgeReactionTest.class.getResourceAsStream(file)) {
            new ClassReader(in).accept(node, 0);
        }
        return node.methods.stream().filter(m -> m.name.equals(name)).toList();
    }
}
