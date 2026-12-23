package net.faetouched.fixes.fix.create;

import static net.faetouched.fixes.fix.create.ItemRescue.Fault.ABSENT;
import static net.faetouched.fixes.fix.create.ItemRescue.Fault.HASH;
import static net.faetouched.fixes.fix.create.ItemRescue.Fault.SECOND_KEY;
import static net.faetouched.fixes.fix.create.ItemRescue.Fault.UNKNOWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import java.util.List;

import net.faetouched.faults.Faults;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Each fault is made in a real Minecraft registry, named, and put right; anything else is refused. */
class ItemRescueTest {

    private static final int COUNT = 500;
    private static final ResourceKey<Registry<Object>> KIND =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("test", "rescue"));

    /** Intrusive, as the item registry is: each value has a holder waiting from its creation to its registration. */
    private final MappedRegistry<Object> registry = new MappedRegistry<>(KIND, Lifecycle.stable(), true);
    private final ResourceKey<Object> broken = key(77);

    private static ResourceKey<Object> key(int i) {
        return ResourceKey.create(KIND, ResourceLocation.fromNamespaceAndPath("create", "item_" + i));
    }

    private void register(ResourceKey<Object> key) {
        Object value = new Object();
        registry.createIntrusiveHolder(value);
        registry.register(key, value, RegistrationInfo.BUILT_IN);
    }

    @BeforeEach
    void fill() {
        for (int i = 0; i < COUNT; i++) {
            register(key(i));
        }
    }

    private void repairAndCheck(ItemRescue.Fault fault, int keys) throws ReflectiveOperationException {
        Object value = registry.get(broken.location());
        ItemRescue<Object> rescue = new ItemRescue<>(registry);
        assertFalse(registry.containsKey(broken), "the fault was not made");
        assertEquals(fault, rescue.faultOf(broken));
        rescue.repair(broken, fault, key -> {
            throw new AssertionError("this fault needs no registration");
        });
        assertSame(value, registry.get(broken));
        assertSame(registry.getHolder(broken.location()).orElseThrow(), registry.getHolder(broken).orElseThrow());
        assertEquals(keys, registry.entrySet().size());
        assertEquals(COUNT, registry.holders().count());
        assertTrue(registry.registrationInfo(broken).isPresent());
        registry.freeze();
    }

    @Test
    void aKeyLostByItsHashIsFiledAgain() throws ReflectiveOperationException {
        Faults.hash(registry, broken, false);
        assertTrue(registry.registrationInfo(broken).isEmpty(), "the fault was not made in the second map");
        repairAndCheck(HASH, COUNT);
    }

    @Test
    void aKeyInTheWrongPlaceIsNotListedTwice() throws ReflectiveOperationException {
        Faults.hash(registry, broken, true);
        repairAndCheck(HASH, COUNT);
    }

    @Test
    void aSecondKeyLeavesBothKeysWorking() throws ReflectiveOperationException {
        Faults.secondKey(registry, broken);
        ResourceKey<Object> second = registry.getHolder(broken.location()).orElseThrow().key();
        repairAndCheck(SECOND_KEY, COUNT + 1);
        assertSame(registry.get(broken), registry.get(second));
    }

    @Test
    void anAbsentEntryIsRegisteredByItsOwner() throws ReflectiveOperationException {
        ResourceKey<Object> absent = key(COUNT);
        ItemRescue<Object> rescue = new ItemRescue<>(registry);
        assertEquals(ABSENT, rescue.faultOf(absent));
        rescue.repair(absent, ABSENT, this::register);
        assertNotNull(registry.get(absent));
        assertEquals(COUNT, registry.getId(registry.get(absent)));
        registry.freeze();
    }

    @Test
    void anAbsentEntryWhoseValueMayBeWaitingIsUnknown() throws ReflectiveOperationException {
        registry.createIntrusiveHolder(new Object());
        assertEquals(UNKNOWN, new ItemRescue<>(registry).faultOf(key(COUNT)));
    }

    @Test
    void anEntryWithOnlyItsIdLeftIsUnknown() throws ReflectiveOperationException {
        Faults.halfRemoved(registry, broken);
        ItemRescue<Object> rescue = new ItemRescue<>(registry);
        assertEquals(UNKNOWN, rescue.faultOf(broken));
        assertEquals("create:item_77: the name gives nothing, keys of that name 0, ids of that name 1, "
                + "values waiting to be registered 0", rescue.traces(broken));
        assertThrows(IllegalArgumentException.class, () -> rescue.repair(broken, UNKNOWN, this::register));
    }

    @Test
    void aNameAnsweredByAnAliasIsUnknown() throws ReflectiveOperationException {
        ResourceKey<Object> absent = key(COUNT);
        registry.addAlias(absent.location(), broken.location());
        assertEquals(UNKNOWN, new ItemRescue<>(registry).faultOf(absent));
    }

    @Test
    void onlyKnownPatternsAreRepaired() {
        assertNull(ItemRescue.refusal(List.of(HASH), 3, 10));
        assertNull(ItemRescue.refusal(List.of(HASH, SECOND_KEY), 3, 10));
        assertNull(ItemRescue.refusal(List.of(ABSENT), 3, 10));
        assertNull(ItemRescue.refusal(List.of(ABSENT, ABSENT, ABSENT), 8, 10));
        assertTrue(ItemRescue.refusal(List.of(HASH, UNKNOWN), 3, 10).contains("does not know"));
        assertTrue(ItemRescue.refusal(List.of(HASH, ABSENT), 3, 10).contains("only not found"));
        assertTrue(ItemRescue.refusal(List.of(ABSENT, ABSENT), 3, 10).contains("between them"));
        assertTrue(ItemRescue.refusal(List.of(ABSENT, ABSENT), 1, 2).contains("none of the items"));
    }
}
