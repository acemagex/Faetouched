package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The parts of {@link CreateItems} that need no started game. */
class CreateItemsTest {

    private static final ResourceKey<Registry<String>> KIND =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", "kind"));

    /** Shaped as Create and Registrate are: a private static field, and a public {@code getAll} in a superclass. */
    public static class RegistrateShape {
        public Collection<Holder<String>> getAll(ResourceKey<? extends Registry<String>> kind) {
            return List.of(holder("first"), holder("second"));
        }
    }

    public static final class CreateRegistrateShape extends RegistrateShape {
    }

    static final class CreateShape {
        private static final CreateRegistrateShape REGISTRATE = new CreateRegistrateShape();
    }

    private static Holder<String> holder(String name) {
        return Holder.Reference.createStandAlone(new HolderOwner<>() {
        }, ResourceKey.create(KIND, ResourceLocation.fromNamespaceAndPath("create", name)));
    }

    @Test
    void theListIsReadInOrderWithTheHoldersOwnKeys() throws ReflectiveOperationException {
        List<ItemAudit.Listed> listed = CreateItems.listed(CreateItems.registrate(CreateShape.class), KIND);
        assertEquals(List.of("create:first", "create:second"), listed.stream().map(ItemAudit.Listed::name).toList());
        assertSame(holder("first").unwrapKey().orElseThrow(), listed.get(0).key());
    }

    @Test
    void aCreateWithoutTheFieldIsAnErrorTheCheckCatches() {
        assertThrows(ReflectiveOperationException.class, () -> CreateItems.registrate(String.class));
    }

    @Test
    void anEmptyListIsNotTakenForAHealthyOne() {
        assertEquals("0 of 7 Create items missing from the item registry", CreateItems.summary(0, 7));
        assertTrue(CreateItems.summary(0, 0).contains("EMPTY"));
    }

    @Test
    void anOptionIsReadAsItIsSet() {
        assertEquals("MaxHeapFreeRatio=70", CreateItems.option("MaxHeapFreeRatio"));
        assertEquals("NoSuchOption hidden (at its default) or not in this Java", CreateItems.option("NoSuchOption"));
    }

    @Test
    void onlyJavasOwnSwitchesAreRecorded() {
        assertEquals(List.of("-XX:+UseCompactObjectHeaders", "-XX:-ReduceAllocationMerges"), CreateItems.compilerOptions(
                List.of("-Xmx8G", "-XX:+UseCompactObjectHeaders", "-Dname=value", "-XX:HeapDumpPath=somewhere",
                        "-XX:-ReduceAllocationMerges")));
    }
}
