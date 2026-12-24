package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reads the real Deployer: its movement reads the saved item, its click only writes it, and the mixin adds the reading.
 * The loss itself needs a game: the fault mod's {@code deployer} (fixes/docs/item-losses.md).
 */
class DeployerHeldItemTest {

    private static final String DEPLOYER = "com/simibubi/create/content/kinetics/deployer/Deployer";

    /** When this fails, the click reads the item itself: retire the fix. */
    @Test
    void theClickAloneNeverReadsTheSavedItem() throws IOException {
        MethodNode click = method(DEPLOYER + "MovingInteraction", "handlePlayerInteraction");
        assertTrue(namesTheSavedItem(click));
        assertFalse(readsIt(click));
    }

    @Test
    void theMovementReadsItWhenItBuildsTheSameHand() throws IOException {
        MethodNode getPlayer = method(DEPLOYER + "MovementBehaviour", "getPlayer");
        assertTrue(namesTheSavedItem(getPlayer));
        assertTrue(readsIt(getPlayer));
    }

    @Test
    void theMixinReadsItAtTheOnePlaceTheClickLoadsTheHand() throws IOException {
        MethodNode handler = read("net/faetouched/fixes/mixin/create/DeployerHeldItemMixin").methods.stream()
                .filter(method -> method.name.startsWith("faetouched_fixes$")).findFirst().orElseThrow();
        AnnotationNode at = handler.visibleAnnotations.stream()
                .filter(annotation -> annotation.values != null && annotation.values.contains("at"))
                .map(injector -> value(injector, "at"))
                .map(value -> (AnnotationNode) (value instanceof List<?> list ? list.get(0) : value)).findFirst().orElseThrow();
        assertEquals(1, calls(method(DEPLOYER + "MovingInteraction", "handlePlayerInteraction"))
                .filter(call -> value(at, "target").equals("L" + call.owner + ";" + call.name + call.desc)).count());
        assertTrue(namesTheSavedItem(handler));
        assertTrue(readsIt(handler));
        assertTrue(calls(handler).anyMatch(call -> call.name.equals("setItemInHand")));
    }

    private static boolean namesTheSavedItem(MethodNode method) {
        return instructions(method).anyMatch(node -> node instanceof LdcInsnNode text && text.cst.equals("HeldItem"));
    }

    private static boolean readsIt(MethodNode method) {
        return calls(method).anyMatch(call -> call.owner.equals("net/minecraft/world/item/ItemStack") && call.name.startsWith("parse"));
    }

    private static Stream<MethodInsnNode> calls(MethodNode method) {
        return instructions(method).filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast);
    }

    private static Stream<AbstractInsnNode> instructions(MethodNode method) {
        return StreamSupport.stream(method.instructions.spliterator(), false);
    }

    private static Object value(AnnotationNode annotation, String name) {
        return annotation.values.get(annotation.values.indexOf(name) + 1);
    }

    private static MethodNode method(String type, String name) throws IOException {
        return read(type).methods.stream()
                .filter(method -> method.name.equals(name) && (method.access & Opcodes.ACC_BRIDGE) == 0).findFirst().orElseThrow();
    }

    private static ClassNode read(String type) throws IOException {
        try (InputStream in = DeployerHeldItemTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
