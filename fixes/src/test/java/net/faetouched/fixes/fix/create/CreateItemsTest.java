package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.faetouched.fixes.fix.registrate.RegistrateWrites.Write;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The check against the registry, without a started game; the server faults prove it on Create itself. */
class CreateItemsTest {

    private static final ResourceKey<Registry<Object>> ITEM = kind("item");
    private static final ResourceKey<Registry<Object>> BLOCK = kind("block");

    private final List<Write> writes = List.of(write(BLOCK, "wheel"), write(ITEM, "wheel"), write(ITEM, "hand"));

    private static ResourceKey<Registry<Object>> kind(String name) {
        return ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", name));
    }

    private static Write write(ResourceKey<?> kind, String name) {
        return new Write("create", kind, name, new Object(), "create", 1, 0);
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("create", name);
    }

    @Test
    void whatTheRegistryLacksIsMissingAndOnlyOfItsOwnKind() {
        assertEquals(List.of(), CreateItems.missing(writes, ITEM, Set.of(id("wheel"), id("hand"))::contains));
        assertEquals(List.of(writes.get(2)), CreateItems.missing(writes, ITEM, Set.of(id("wheel"))::contains));
        assertEquals(List.of(writes.get(0)), CreateItems.missing(writes, BLOCK, Set.of(id("hand"))::contains));
    }

    /** Registering both would throw, and the start would stop instead of being repaired. */
    @Test
    void anEntryAskedForTwiceIsRepairedOnceByTheLaterOne() {
        Write again = write(ITEM, "hand");
        List<Write> lost = CreateItems.missing(List.of(writes.get(2), writes.get(1), again), ITEM, Set.of()::contains);
        assertEquals(2, lost.size());
        assertSame(again.registration(), lost.get(0).registration());
    }

    @Test
    void anEmptyListIsNotTakenForAHealthyOne() {
        assertEquals("0 of 7 Create items and 0 of 5 Create blocks missing from their registries; written by create on "
                + "thread 1: 12", CreateItems.summary(0, 7, 0, 5, "create on thread 1: 12"));
        assertTrue(CreateItems.summary(0, 0, 0, 0, "").contains("this check proves nothing"));
    }

    @Test
    void theStartGoesOnOnlyWhenTheRegistryHasEveryLostItem() {
        Set<ResourceLocation> registry = new HashSet<>();
        assertDoesNotThrow(() -> CreateItems.repair(writes, registry::contains, lost -> registry.add(id(lost.name()))));
        registry.clear();
        String left = assertThrows(IllegalStateException.class, () -> CreateItems.repair(writes, registry::contains,
                lost -> registry.add(id("wheel")))).getMessage();
        assertTrue(left.endsWith("[create:hand]"), left);
    }

    @Test
    void aLossThatIsNotRepairedStopsTheStartAndSaysWhatToDo() {
        assertDoesNotThrow(() -> CreateItems.stopFor(List.of()));
        String said = assertThrows(IllegalStateException.class, () -> CreateItems.stopFor(writes)).getMessage();
        assertTrue(said.contains("lost 3 of its entries") && said.contains("block create:wheel")
                && said.contains("start the game again"), said);
    }

    @Test
    void aRepairThatFailsStopsTheStartWithItsCause() {
        IllegalStateException cause = new IllegalStateException("made to fail");
        assertEquals(cause, assertThrows(IllegalStateException.class,
                () -> CreateItems.repair(writes, id -> true, lost -> {
                    throw cause;
                })).getCause());
    }
}
