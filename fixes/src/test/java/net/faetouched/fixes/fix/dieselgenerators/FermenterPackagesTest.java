package net.faetouched.fixes.fix.dieselgenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reads the real fermenter: who sets the flag, who asks for it, and that the mixin changes the one value between them.
 * The loss itself needs a game: the fault mod's {@code fermenter} (fixes/docs/item-losses.md).
 */
class FermenterPackagesTest {

    private static final String FERMENTER = "com/jesz/createdieselgenerators/content/bulk_fermenter/BulkFermenter";
    private static final String BLOCK = FERMENTER + "BlockEntity";

    /** When this fails, the handler looks for the controller itself: retire the fix. */
    @Test
    void theHandlerAloneSetsTheFlagOnTheBlockItFaces() throws IOException {
        MethodNode unpack = method(FERMENTER + "UnpackingHandler", "unpack");
        assertTrue(calls(unpack).noneMatch(call -> call.name.startsWith("getController")));
        assertTrue(flagUses(unpack).allMatch(use -> use.getOpcode() == Opcodes.PUTFIELD));
        assertTrue(flagUses(unpack).count() > 0);
    }

    @Test
    void theSharedInventoryAsksTheBlockThatBuiltIt() throws IOException {
        List<FieldInsnNode> uses = flagUses(method(BLOCK + "$2", "insertItem")).toList();
        assertEquals(1, uses.size());
        assertEquals(Opcodes.GETFIELD, uses.get(0).getOpcode());
        assertTrue(uses.get(0).getPrevious() instanceof FieldInsnNode owner && owner.name.equals("this$0"));
    }

    @Test
    void theMixinHandsItTheControllerAtTheOnePlaceItLooksForABlock() throws IOException {
        MethodNode handler = read("net/faetouched/fixes/mixin/dieselgenerators/FermenterPackagesMixin").methods.stream()
                .filter(method -> method.name.startsWith("faetouched_fixes$")).findFirst().orElseThrow();
        AnnotationNode injector = handler.visibleAnnotations.get(0);
        assertEquals(List.of("unpack"), value(injector, "method"));
        AnnotationNode at = (AnnotationNode) (value(injector, "at") instanceof List<?> list ? list.get(0) : value(injector, "at"));
        assertEquals(1, calls(method(FERMENTER + "UnpackingHandler", "unpack"))
                .filter(call -> value(at, "target").equals("L" + call.owner + ";" + call.name + call.desc)).count());
        assertTrue(instructions(handler).filter(node -> node.getOpcode() == Opcodes.ARETURN)
                .allMatch(end -> end.getPrevious() instanceof MethodInsnNode call && call.name.equals("controllerOf")));
        List<String> asked = calls(method("net/faetouched/fixes/fix/dieselgenerators/FermenterPart", "controllerOf"))
                .map(call -> call.name).toList();
        assertTrue(asked.containsAll(List.of("getControllerBE", "isController", "isWhole")), () -> "asks only " + asked);
    }

    private static Stream<FieldInsnNode> flagUses(MethodNode method) {
        return instructions(method).filter(FieldInsnNode.class::isInstance).map(FieldInsnNode.class::cast)
                .filter(use -> use.name.equals("packagerMode"));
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
        try (InputStream in = FermenterPackagesTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
