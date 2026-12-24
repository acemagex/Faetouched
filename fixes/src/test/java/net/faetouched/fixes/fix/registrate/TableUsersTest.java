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

    /** The methods that use these fields and that no injector of this mixin names. */
    private static Set<String> unlocked(String type, Set<String> fields, String mixin) throws IOException {
        Set<String> locked = locked(mixin);
        Set<String> unlocked = new HashSet<>();
        for (MethodNode method : read(type).methods) {
            boolean covered = method.name.endsWith("init>") || locked.contains(method.name)
                    || locked.contains(method.name + method.desc);
            method.instructions.forEach(instruction -> {
                if (!covered && instruction instanceof FieldInsnNode use && fields.contains(use.name)) {
                    unlocked.add(method.name);
                }
            });
        }
        return unlocked;
    }

    private static Set<String> locked(String mixin) throws IOException {
        Set<String> names = new HashSet<>();
        for (MethodNode method : read("net/faetouched/fixes/mixin/registrate/" + mixin).methods) {
            if (method.visibleAnnotations != null) {
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    int at = annotation.values == null ? -1 : annotation.values.indexOf("method");
                    if (at >= 0) {
                        ((List<?>) annotation.values.get(at + 1)).forEach(name -> names.add(name.toString()));
                    }
                }
            }
        }
        return names;
    }

    private static ClassNode read(String type) throws IOException {
        try (InputStream in = TableUsersTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
