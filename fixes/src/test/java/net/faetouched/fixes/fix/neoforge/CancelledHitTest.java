package net.faetouched.fixes.fix.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class CancelledHitTest {

    private static final String HURT = "(Lnet/minecraft/world/damagesource/DamageSource;F)Z";

    @Test
    void theCancelledHitComesOffAndTheHitsAroundItStay() {
        final Stack<Object> hits = new Stack<>();
        final Object outer = new Object();
        final Object cancelled = new Object();
        hits.push(outer); // a hit still going on, which caused the cancelled one
        hits.push(cancelled);
        CancelledHit.takeOff(hits, cancelled);
        assertEquals(List.of(outer), hits);
    }

    @Test
    void aHitSomebodyElseTookOffIsNotTakenTwice() {
        final Stack<Object> hits = new Stack<>();
        final Object outer = new Object();
        hits.push(outer);
        CancelledHit.takeOff(hits, new Object());
        assertEquals(List.of(outer), hits);
        CancelledHit.takeOff(hits, outer);
        CancelledHit.takeOff(hits, outer);
        assertTrue(hits.isEmpty());
    }

    @Test
    void theSameHitIsMeantNotAnEqualOne() {
        final Stack<String> hits = new Stack<>();
        final String first = new String("hit");
        hits.push(first);
        CancelledHit.takeOff(hits, new String("hit"));
        assertSame(first, hits.peek());
    }

    /**
     * NeoForge's own {@code hurt} still has the fault, in the one place the mixin names. It fails when NeoForge
     * mends it: the fix can go then.
     */
    @Test
    void neoForgeStillLeavesACancelledHitOnTheStack() throws IOException {
        final ClassNode living = new ClassNode();
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("net/minecraft/world/entity/LivingEntity.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(living, 0);
        }
        assertEquals(1, living.fields.stream()
                .filter(f -> f.name.equals("damageContainers") && f.desc.equals("Ljava/util/Stack;")).count());
        final MethodNode hurt = living.methods.stream()
                .filter(m -> m.name.equals("hurt") && m.desc.equals(HURT)).findFirst().orElseThrow();
        final List<MethodInsnNode> asks = new ArrayList<>();
        for (final AbstractInsnNode insn : hurt.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals("net/neoforged/neoforge/common/CommonHooks")
                    && call.name.equals("onEntityIncomingDamage")) {
                asks.add(call);
            }
        }
        assertEquals(1, asks.size());
        final AbstractInsnNode branch = nextReal(asks.get(0));
        assertTrue(branch instanceof JumpInsnNode && branch.getOpcode() == Opcodes.IFEQ, "goes on unless cancelled");
        final AbstractInsnNode answer = nextReal(branch);
        assertEquals(Opcodes.ICONST_0, answer.getOpcode(), "straight to `return false`, with no pop");
        assertEquals(Opcodes.IRETURN, nextReal(answer).getOpcode());
    }

    /** The next instruction that does something: labels, line numbers and frames are none. */
    private static AbstractInsnNode nextReal(final AbstractInsnNode from) {
        AbstractInsnNode next = from.getNext();
        while (next.getOpcode() < 0) {
            next = next.getNext();
        }
        return next;
    }
}
