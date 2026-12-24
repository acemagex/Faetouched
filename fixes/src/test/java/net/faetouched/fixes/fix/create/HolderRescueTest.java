package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import java.util.List;
import java.util.Map;

import net.faetouched.faults.Faults;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** An empty holder is filled only with what the registry really has; the server faults prove the hook itself. */
class HolderRescueTest {

    private static final ResourceKey<Registry<Object>> KIND =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", "holder_rescue"));

    private final MappedRegistry<Object> registry = new MappedRegistry<>(KIND, Lifecycle.stable());

    private ResourceKey<Object> key(String namespace, boolean registered) {
        ResourceKey<Object> key = ResourceKey.create(KIND, ResourceLocation.fromNamespaceAndPath(namespace, "thing"));
        if (registered) {
            registry.register(key, new Object(), RegistrationInfo.BUILT_IN);
        }
        return key;
    }

    @Test
    void anEntryTheRegistryHasIsHandedOut() {
        ResourceKey<Object> key = key("create", true);
        assertSame(registry.getHolder(key).orElseThrow(), HolderRescue.retry(key, registry, null));
    }

    @Test
    void anEntryTheRegistryLacksStaysUnbound() {
        assertNull(HolderRescue.retry(key("create", false), registry, null));
        assertNull(HolderRescue.retry(key("create", false), null, null));
    }

    /** As the crash of 2026-12-23, 19:54, may have been: the check found every item, then the lookup by key missed. */
    @Test
    void anEntryLostByItsKeyAfterTheCheckIsFoundByItsName() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Faults.hashOfHolder(registry, key, false);
        assertTrue(registry.getHolder(key).isEmpty(), "the fault was not made");
        assertSame(registry.getHolder(key.location()).orElseThrow(), HolderRescue.retry(key, registry, null));
    }

    @Test
    void anEntryThatComesBackInAMomentIsWaitedFor() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Object value = registry.get(key);
        Faults.gone(registry, key, 20);
        assertTrue(registry.getHolder(key.location()).isEmpty(), "the fault was not made");
        assertSame(value, HolderRescue.retry(key, registry, null).value());
    }

    @Test
    void anotherModsEntryIsLeftAlone() {
        assertNull(HolderRescue.retry(key("other", true), registry, null));
    }

    @Test
    void onlyOtherThreadsInRegistryOrCreateCodeAreNamed() {
        StackTraceElement binding =
                new StackTraceElement("net.neoforged.neoforge.registries.DeferredHolder", "bind", "DeferredHolder.java", 1);
        StackTraceElement idle = new StackTraceElement("java.lang.Object", "wait", "Object.java", 1);
        Thread racer = new Thread(null, null, "racer");
        List<String> lines = HolderRescue.others(Map.of(Thread.currentThread(), new StackTraceElement[] {binding},
                racer, new StackTraceElement[] {idle, binding}, new Thread(), new StackTraceElement[] {idle}),
                Thread.currentThread());
        assertEquals(List.of("thread racer is in java.lang.Object.wait < "
                + "net.neoforged.neoforge.registries.DeferredHolder.bind"), lines);
    }
}
