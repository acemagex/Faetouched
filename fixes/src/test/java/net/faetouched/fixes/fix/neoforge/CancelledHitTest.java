package net.faetouched.fixes.fix.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.mixin.neoforge.CancelledHitMixin;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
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

    /** The mixin's own handler, on a creature that is nothing but its stack: Mixin doesn't run here. */
    private static final class Creature extends CancelledHitMixin {

        private final Stack<DamageContainer> hits = new Stack<>();
        private int asked;

        private Creature() throws ReflectiveOperationException {
            final Field shadow = CancelledHitMixin.class.getDeclaredField("damageContainers");
            shadow.setAccessible(true);
            shadow.set(this, hits);
        }

        private boolean incoming(final DamageContainer hit, final boolean cancelled) throws ReflectiveOperationException {
            final Operation<Boolean> event = arguments -> {
                assertSame(hit, arguments[1]);
                asked++;
                return cancelled;
            };
            return (Boolean) handler().invoke(this, null, hit, event);
        }
    }

    private static Method handler() throws NoSuchMethodException {
        final Method handler = CancelledHitMixin.class.getDeclaredMethod("faetouched_fixes$takeCancelledHitOff",
                LivingEntity.class, DamageContainer.class, Operation.class);
        handler.setAccessible(true);
        return handler;
    }

    @Test
    void theMixinTakesOffCancelledHitsOnlyAndPassesTheAnswerOn() throws ReflectiveOperationException {
        final Creature creature = new Creature();
        final DamageContainer goesOn = new DamageContainer(null, 4);
        final DamageContainer cancelled = new DamageContainer(null, 1);
        creature.hits.push(goesOn);
        assertEquals(false, creature.incoming(goesOn, false));
        assertEquals(List.of(goesOn), creature.hits, "a hit that goes on needs its record");
        creature.hits.push(cancelled);
        assertEquals(true, creature.incoming(cancelled, true));
        assertEquals(List.of(goesOn), creature.hits, "the hit around the cancelled one goes on with its own record");
        assertEquals(2, creature.asked, "mods are asked once for each hit");
    }

    /**
     * NeoForge's own {@code hurt} still has the fault, in the one place the mixin names. It fails when NeoForge
     * mends it: the fix can go then.
     */
    @Test
    void neoForgeStillLeavesACancelledHitOnTheStack() throws IOException, ReflectiveOperationException {
        final WrapOperation place = handler().getAnnotation(WrapOperation.class);
        assertEquals(List.of("hurt"), List.of(place.method()));
        assertEquals(1, living().methods.stream().filter(m -> m.name.equals("hurt")).count());
        final ClassNode living = living();
        assertEquals(1, living.fields.stream()
                .filter(f -> f.name.equals("damageContainers") && f.desc.equals("Ljava/util/Stack;")).count());
        final MethodNode hurt = living.methods.stream()
                .filter(m -> m.name.equals("hurt") && m.desc.equals(HURT)).findFirst().orElseThrow();
        final List<MethodInsnNode> asks = new ArrayList<>();
        for (final AbstractInsnNode insn : hurt.instructions) {
            if (insn instanceof MethodInsnNode call
                    && place.at()[0].target().equals("L" + call.owner + ";" + call.name + call.desc)) {
                asks.add(call);
            }
        }
        assertEquals(1, asks.size(), "calls the mixin wraps");
        final AbstractInsnNode branch = nextReal(asks.get(0));
        assertTrue(branch instanceof JumpInsnNode && branch.getOpcode() == Opcodes.IFEQ, "goes on unless cancelled");
        final AbstractInsnNode answer = nextReal(branch);
        assertEquals(Opcodes.ICONST_0, answer.getOpcode(), "straight to `return false`, with no pop");
        assertEquals(Opcodes.IRETURN, nextReal(answer).getOpcode());
    }

    private static ClassNode living() throws IOException {
        final ClassNode living = new ClassNode();
        try (InputStream in = CancelledHitTest.class.getClassLoader()
                .getResourceAsStream("net/minecraft/world/entity/LivingEntity.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(living, 0);
        }
        return living;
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
