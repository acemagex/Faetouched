package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.faetouched.faults.Faults;
import net.minecraft.core.Holder;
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

    /** It comes back while the record is written, so only a look after it can find it, however long the record took. */
    @Test
    void anEntryThatComesBackInAMomentIsWaitedFor() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Object value = registry.get(key);
        Runnable back = Faults.gone(registry, key);
        List<String> lines = new ArrayList<>();
        Holder<Object> found = HolderRescue.rescue(key, registry, null, line -> {
            lines.add(line);
            if (line.contains("the check before this: ")) {
                back.run();
            }
        });
        assertSame(value, found.value());
        assertTrue(lines.get(lines.size() - 1).startsWith("create:thing was found by its key at try 2, "), lines.toString());
    }

    @Test
    void anErrorInOneLookupHidesNeitherTheOtherNorTheCrash() {
        MappedRegistry<Object> torn = new MappedRegistry<>(KIND, Lifecycle.stable()) {
            @Override
            public Optional<Holder.Reference<Object>> getHolder(ResourceKey<Object> key) {
                throw new IllegalStateException("torn");
            }
        };
        ResourceKey<Object> key = key("create", false);
        assertNull(HolderRescue.rescue(key, torn, null, line -> { }));
        torn.register(key, new Object(), RegistrationInfo.BUILT_IN);
        List<String> lines = new ArrayList<>();
        assertSame(torn.getHolder(key.location()).orElseThrow(), HolderRescue.rescue(key, torn, null, lines::add));
        assertTrue(lines.get(0).contains("Asking by key failed: java.lang.IllegalStateException: torn"), lines.get(0));
    }

    @Test
    void anotherEntryUnderAnAliasIsNotHandedOut() {
        ResourceKey<Object> key = key("create", false);
        registry.addAlias(key.location(), key("other", true).location());
        assertTrue(registry.getHolder(key).isPresent(), "the registry follows the alias");
        assertNull(HolderRescue.rescue(key, registry, null, line -> { }));
    }

    @Test
    void theRecordsEndWhenTooManyAsk() {
        assertTrue(HolderRescue.fullRecord(2, 20));
        assertFalse(HolderRescue.fullRecord(3, 3));
        assertFalse(HolderRescue.fullRecord(1, 21));
    }

    private String record(ResourceKey<Object> key) {
        List<String> lines = new ArrayList<>();
        HolderRescue.rescue(key, registry, null, lines::add);
        return String.join(" | ", lines);
    }

    @Test
    void theRecordTellsAMisfiledKeyFromAMissingEntry() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Faults.hashOfHolder(registry, key, false);
        String misfiled = record(key);
        assertTrue(misfiled.contains("finds by its key: nothing; by its name: an entry with a value, under the same key"), misfiled);
        assertTrue(misfiled.contains("the map of keys finds nothing; a walk of it meets 1 of this name, under the same key "
                + "object; a fresh copy finds it; ids of this name 1"), misfiled);
        assertTrue(misfiled.contains("found by its name only at try 1, "), misfiled);
    }

    /** What the crash of 2026-12-23, 19:54, left out: nothing can be repaired, and the log says so and why. */
    @Test
    void anEntryLostForGoodStillLeavesARecord() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Faults.halfRemoved(registry, key);
        String lost = record(key);
        assertTrue(lost.contains("finds by its key: nothing; by its name: nothing"), lost);
        assertTrue(lost.contains("a walk of it meets 0 of this name; a fresh copy does not find it; ids of this name 1"), lost);
        assertTrue(lost.contains("the check before this: "), lost);
        assertTrue(lost.contains("NOT REPAIRED: neither key nor name gave a usable entry of create:thing"), lost);
    }

    @Test
    void aSecondKeyObjectOfTheNameIsFoundAndNamed() throws ReflectiveOperationException {
        ResourceKey<Object> key = key("create", true);
        Faults.secondKey(registry, key);
        String record = record(key);
        assertTrue(record.contains("under another key object, create:thing (hash "), record);
        assertSame(registry.getHolder(key.location()).orElseThrow(), HolderRescue.rescue(key, registry, null, line -> { }));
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
