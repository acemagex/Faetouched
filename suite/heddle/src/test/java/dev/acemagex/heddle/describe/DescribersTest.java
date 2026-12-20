package dev.acemagex.heddle.describe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import org.junit.jupiter.api.Test;

/**
 * A describer per data component type (Heddle 0.9.0, H4): lines in registration order for the types present, nothing for
 * a type absent, a describer that throws costing only its own lines, one describer per type, and what a describer is
 * handed. Types are made here and never registered (a type's toString reaches the game's registries: the suite README).
 */
class DescribersTest {

    private static final DataComponentType<Integer> RICHNESS = DataComponentType.<Integer>builder().persistent(Codec.INT).build();
    private static final DataComponentType<String> CUT = DataComponentType.<String>builder().persistent(Codec.STRING).build();
    private static final DataComponentType<Integer> BROKEN = DataComponentType.<Integer>builder().persistent(Codec.INT).build();
    private static final DataComponentType<Integer> ABSENT = DataComponentType.<Integer>builder().persistent(Codec.INT).build();

    private static List<Component> describe(final DescribersImpl d, final DataComponentMap map) {
        return d.describe(map, Item.TooltipContext.EMPTY, TooltipFlag.Default.NORMAL, null);
    }

    @Test
    void linesComeInRegistrationOrderForTheTypesPresent() {
        final DescribersImpl d = new DescribersImpl();
        d.register(CUT, x -> List.of(Component.literal("Cut: " + x.value())));
        d.register(RICHNESS, x -> List.of(Component.literal("Richness: " + x.value()), Component.literal("(drawn once)")));
        d.register(ABSENT, x -> List.of(Component.literal("never")));
        d.fix();
        final DataComponentMap map = DataComponentMap.builder().set(RICHNESS, 63).set(CUT, "fair").build();
        final List<String> lines = describe(d, map).stream().map(Component::getString).toList();
        assertEquals(List.of("Cut: fair", "Richness: 63", "(drawn once)"), lines, "registration order, not the map's; nothing for a type absent");
        assertTrue(d.has(RICHNESS));
        assertFalse(d.has(BROKEN));
    }

    @Test
    void aDescriberThatThrowsCostsOnlyItsOwnLines() {
        final DescribersImpl d = new DescribersImpl();
        d.register(BROKEN, x -> { throw new IllegalStateException("a describer's own bug"); });
        d.register(RICHNESS, x -> List.of(Component.literal("Richness: " + x.value())));
        d.fix();
        final DataComponentMap map = DataComponentMap.builder().set(BROKEN, 1).set(RICHNESS, 5).build();
        for (int i = 0; i < 2; i++) assertEquals(List.of("Richness: 5"), describe(d, map).stream().map(Component::getString).toList());
    }

    @Test
    void oneDescriberPerTypeAndNoneAfterTheFix() {
        final DescribersImpl d = new DescribersImpl();
        d.register(RICHNESS, x -> List.of());
        assertThrows(IllegalStateException.class, () -> d.register(RICHNESS, x -> List.of()), "a second describer for one type");
        d.fix();
        assertThrows(IllegalStateException.class, () -> d.register(CUT, x -> List.of()), "after the fix");
    }

    @Test
    void aDescriberIsHandedTheWholeHolder() {
        final DescribersImpl d = new DescribersImpl();
        final AtomicReference<dev.acemagex.heddle.api.Describing<Integer>> seen = new AtomicReference<>();
        d.register(RICHNESS, x -> {
            seen.set(x);
            return List.of();
        });
        d.fix();
        final DataComponentMap map = DataComponentMap.builder().set(RICHNESS, 9).set(CUT, "clean").build();
        describe(d, map);
        assertEquals(9, seen.get().value());
        assertEquals("clean", seen.get().components().get(CUT), "the holder's other components, for a describer reading the whole holder");
        assertTrue(seen.get().stack().isEmpty(), "no stack for a bare component map");
        assertEquals(TooltipFlag.Default.NORMAL, seen.get().flag());
    }
}
