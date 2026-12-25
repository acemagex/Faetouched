package net.faetouched.fixes.fix.registrate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Every method of the real Registrate that uses one of its tables is either locked by the mixins or known to run where
 * no second thread does. A new Registrate with another way into a table, or a lock taken out, fails here.
 */
class TableUsersTest {

    private static final Set<String> TABLES = Set.of("registrations", "registerCallbacks", "afterRegisterCallbacks",
            "completedRegistrations", "creativeModeTabModifiers");

    /** Registration events and the tab event come after every mod is constructed, and run other mods' callbacks. */
    private static final Set<String> AFTER_CONSTRUCTION = Set.of("onRegister", "onRegisterLate",
            "onBuildCreativeModeTabContents", "isRegistered");

    @Test
    void everyWayIntoARegistratesTablesIsLockedOrAlone() throws IOException {
        assertEquals(AFTER_CONSTRUCTION, unlocked("com/tterrag/registrate/AbstractRegistrate", TABLES, "TableLockMixin"));
    }

    @Test
    void everyWayIntoTheWaitingListenersIsLocked() throws IOException {
        assertEquals(Set.of(), unlocked("com/tterrag/registrate/util/OneTimeEventReceiver", Set.of("waitingModListeners"),
                "WaitingListenersLockMixin"));
    }

    /**
     * The methods that use these fields and that this mixin does not wrap whole, or in which it leaves a call to one of
     * Guava's tables unwrapped, named with that call.
     */
    private static Set<String> unlocked(String type, Set<String> fields, String mixin) throws IOException {
        Set<String> locked = locked(mixin, "WrapMethod");
        Set<String> steps = locked(mixin, "WrapOperation");
        Set<String> unlocked = new HashSet<>();
        for (MethodNode method : read(type).methods) {
            boolean covered = method.name.endsWith("init>") || locked.contains(method.name)
                    || locked.contains(method.name + method.desc);
            method.instructions.forEach(instruction -> {
                if (covered) {
                    return;
                }
                boolean inSteps = steps.stream().anyMatch(step -> step.startsWith(method.name + " "));
                if (!inSteps && instruction instanceof FieldInsnNode use && fields.contains(use.name)) {
                    unlocked.add(method.name);
                }
                if (inSteps && instruction instanceof MethodInsnNode call && call.owner.startsWith("com/google/common/collect/")
                        && !steps.contains(method.name + " L" + call.owner + ";" + call.name + call.desc)) {
                    unlocked.add(method.name + " calls " + call.name);
                }
            });
        }
        return unlocked;
    }

    /** What injectors of one kind name: a method, and with "at" its target after a space. */
    private static Set<String> locked(String mixin, String injector) throws IOException {
        Set<String> names = new HashSet<>();
        for (MethodNode method : read("net/faetouched/fixes/mixin/registrate/" + mixin).methods) {
            if (method.visibleAnnotations != null) {
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (annotation.desc.endsWith("/" + injector + ";")) {
                        String step = value(annotation, "at") instanceof List<?> at
                                ? " " + value((AnnotationNode) at.get(0), "target") : "";
                        ((List<?>) value(annotation, "method")).forEach(name -> names.add(name + step));
                    }
                }
            }
        }
        return names;
    }

    private static Object value(AnnotationNode annotation, String name) {
        int at = annotation.values.indexOf(name);
        return at < 0 ? null : annotation.values.get(at + 1);
    }

    private static ClassNode read(String type) throws IOException {
        try (InputStream in = TableUsersTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
