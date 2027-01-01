package net.faetouched.fixes.fix.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.mixin.neoforge.QuietTabEventMixin;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingException;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** NeoForge's own {@code ModContainer.acceptEvent} is the measure: what it does to the same mods, the fix must do. */
class QuietTabEventTest {

    public static final class Told extends Event implements IModBusEvent {
    }

    private static final class Mod extends ModContainer {

        private final IEventBus bus;

        private Mod(final String id, final boolean listens) {
            super(standIn(IModInfo.class, id, Map.of("getModId", id, "getNamespace", id, "getOwningFile",
                    standIn(IModFileInfo.class, id, Map.of("getFile", standIn(IModFile.class, id, Map.of()))))));
            // as NeoForge makes a mod's own bus
            bus = listens ? BusBuilder.builder().markerType(IModBusEvent.class).allowPerPhasePost().build() : null;
        }

        @Override
        public IEventBus getEventBus() {
            return bus;
        }

        /** Answers what is asked of a mod that fails, and null to the rest. */
        private static <T> T standIn(final Class<T> type, final String name, final Map<String, Object> answers) {
            return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                    (self, method, arguments) -> switch (method.getName()) {
                        case "toString" -> name;
                        case "hashCode" -> name.hashCode();
                        case "equals" -> self == arguments[0];
                        default -> answers.get(method.getName());
                    }));
        }
    }

    private final List<String> heard = new ArrayList<>();

    private Mod mod(final String id, final EventPriority... priorities) {
        final Mod mod = new Mod(id, true);
        for (final EventPriority priority : priorities) {
            mod.bus.addListener(priority, Told.class, event -> heard.add(id + " " + priority));
        }
        return mod;
    }

    /** What {@code ModLoader.postEvent} does, with NeoForge's own method for each mod. */
    private static void neoForge(final List<Mod> mods, final Told event) {
        for (final EventPriority phase : EventPriority.values()) {
            mods.forEach(mod -> mod.acceptEvent(phase, event));
        }
    }

    private static void quietly(final List<Mod> mods, final Told event) {
        final Consumer<Consumer<ModContainer>> inOrder = mods::forEach;
        QuietTabEvent.post(inOrder, event);
    }

    private List<String> heardBy(final Runnable way) {
        heard.clear();
        way.run();
        return List.copyOf(heard);
    }

    @Test
    void theModsHearItInNeoForgesOrder() {
        final List<Mod> mods = List.of(mod("first", EventPriority.LOW, EventPriority.NORMAL), new Mod("deaf", false),
                mod("second", EventPriority.HIGHEST, EventPriority.NORMAL), mod("third", EventPriority.LOWEST, EventPriority.HIGH));
        final List<String> theirs = heardBy(() -> neoForge(mods, new Told()));
        assertEquals(List.of("second HIGHEST", "third HIGH", "first NORMAL", "second NORMAL", "first LOW", "third LOWEST"),
                theirs);
        assertEquals(theirs, heardBy(() -> quietly(mods, new Told())));
    }

    @Test
    void aModThatFailsIsNamedAsNeoForgeNamesIt() {
        final RuntimeException fault = new IllegalStateException("planted");
        final Mod broken = new Mod("broken", true);
        broken.bus.addListener(EventPriority.NORMAL, Told.class, event -> {
            throw fault;
        });
        final List<Mod> mods = List.of(mod("before", EventPriority.NORMAL), broken, mod("after", EventPriority.NORMAL));
        final List<ModLoadingIssue> issues = new ArrayList<>();
        final List<String> theirs = heardBy(() -> issues.addAll(
                assertThrows(ModLoadingException.class, () -> neoForge(mods, new Told())).getIssues()));
        final List<String> ours = heardBy(() -> issues.addAll(
                assertThrows(ModLoadingException.class, () -> quietly(mods, new Told())).getIssues()));
        assertEquals(List.of("before NORMAL"), theirs);
        assertEquals(theirs, ours);
        assertEquals(2, issues.size());
        assertEquals(issues.get(0), issues.get(1));
        assertSame(broken.getModInfo(), issues.get(1).affectedMod());
        assertSame(fault, issues.get(1).cause());
    }

    /** The one place the mixin names is there, and NeoForge still writes the two lines: without them the fix can go. */
    @Test
    void neoForgeStillWritesTheLinesAndPostsInTheOnePlace() throws IOException, ReflectiveOperationException {
        final Method handler = QuietTabEventMixin.class.getDeclaredMethod("faetouched_fixes$postWithoutLogLines",
                Event.class, Operation.class);
        final WrapOperation place = handler.getAnnotation(WrapOperation.class);
        assertEquals(List.of("onCreativeModeTabBuildContents"), List.of(place.method()));
        final String target = place.at()[0].target();
        assertEquals(1, calls("net/neoforged/neoforge/event/EventHooks", place.method()[0], null).stream()
                .filter(call -> target.equals("L" + call.owner + ";" + call.name + call.desc)).count());
        assertEquals(2, calls("net/neoforged/fml/ModContainer", "acceptEvent",
                "(Lnet/neoforged/bus/api/EventPriority;Lnet/neoforged/bus/api/Event;)V").stream()
                .filter(call -> call.name.equals("trace")).count());
    }

    private static List<MethodInsnNode> calls(final String owner, final String name, final String descriptor)
            throws IOException {
        final ClassNode node = new ClassNode();
        try (InputStream in = QuietTabEventTest.class.getClassLoader().getResourceAsStream(owner + ".class")) {
            assertNotNull(in, owner);
            new ClassReader(in).accept(node, 0);
        }
        final List<MethodInsnNode> calls = new ArrayList<>();
        for (final MethodNode method : node.methods) {
            if (method.name.equals(name) && (descriptor == null || method.desc.equals(descriptor))) {
                for (final AbstractInsnNode instruction : method.instructions) {
                    if (instruction instanceof MethodInsnNode call) {
                        calls.add(call);
                    }
                }
            }
        }
        return calls;
    }
}
