package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.faetouched.fixes.fix.registrate.RegistrateWrites.Write;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the log says of an entry whose holder is about to throw; the server fault "lost" proves the hook itself. */
class UnboundRecordTest {

    private static final ResourceKey<Registry<Object>> KIND =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", "unbound_record"));
    private static final ResourceKey<Object> KEY =
            ResourceKey.create(KIND, ResourceLocation.fromNamespaceAndPath("create", "thing"));

    private static String record(Registry<Object> registry) {
        List<String> lines = new ArrayList<>();
        UnboundRecord.write(KEY, registry, null, lines::add);
        return String.join(" | ", lines);
    }

    @Test
    void whatTheRegistryAnswersIsWritten() {
        MappedRegistry<Object> registry = new MappedRegistry<>(KIND, Lifecycle.stable());
        String without = record(registry);
        assertTrue(without.contains("finds nothing by its key and nothing by its name; the holder's field reads empty"), without);
        assertTrue(without.contains("the check before this: "), without);
        registry.register(KEY, new Object(), RegistrationInfo.BUILT_IN);
        String with = record(registry);
        assertTrue(with.contains("finds an entry by its key and an entry by its name"), with);
    }

    /** The crash's own error must still come: nothing in here may throw. */
    @Test
    void anErrorInOneLookupHidesNeitherTheOtherNorTheCrash() {
        MappedRegistry<Object> torn = new MappedRegistry<>(KIND, Lifecycle.stable()) {
            @Override
            public Optional<Holder.Reference<Object>> getHolder(ResourceKey<Object> key) {
                throw new IllegalStateException("torn");
            }
        };
        String record = record(torn);
        assertTrue(record.contains("finds an error (java.lang.IllegalStateException: torn) by its key and nothing by its name"), record);
        assertTrue(record(null).contains("there is no registry test:unbound_record"));
    }

    @Test
    void itSaysWhoAskedForTheEntryAndWhoWroteBeside() {
        ResourceKey<Registry<Object>> other = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", "other"));
        List<Write> writes = List.of(new Write("create", other, "thing", "", "first", 1, 0),
                new Write("create", KIND, "thing", "", "createdeco", 7, 5_000_000),
                new Write("create", KIND, "wheel", "", "create", 6, 5_020_000));
        assertEquals("it was asked for by createdeco on thread 7; create on thread 6 wrote unbound_record wheel 20 "
                + "microseconds after it", UnboundRecord.asked(KEY, writes));
        assertEquals("no registrate was ever asked to take it", UnboundRecord.asked(KEY, writes.subList(0, 1)));
    }

    @Test
    void theRecordsEndWhenTooManyAsk() {
        assertTrue(UnboundRecord.due(2, 20));
        assertFalse(UnboundRecord.due(3, 3));
        assertFalse(UnboundRecord.due(1, 21));
    }

    @Test
    void onlyOtherThreadsInRegistryOrCreateCodeAreNamed() {
        StackTraceElement binding =
                new StackTraceElement("net.neoforged.neoforge.registries.DeferredHolder", "bind", "DeferredHolder.java", 1);
        StackTraceElement idle = new StackTraceElement("java.lang.Object", "wait", "Object.java", 1);
        Thread racer = new Thread(null, null, "racer");
        List<String> lines = UnboundRecord.others(Map.of(Thread.currentThread(), new StackTraceElement[] {binding},
                racer, new StackTraceElement[] {idle, binding}, new Thread(), new StackTraceElement[] {idle}),
                Thread.currentThread());
        assertEquals(List.of("thread racer is in java.lang.Object.wait < "
                + "net.neoforged.neoforge.registries.DeferredHolder.bind"), lines);
    }
}
