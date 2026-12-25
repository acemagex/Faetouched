package dev.acemagex.cotter.grade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The list an in-between item carries, with the game's items but no game. A fluid needs NeoForge's own registries: a server row has those. */
class WentInTest {

    @BeforeAll
    static void items() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** With a mark that stands in for a grade. */
    private static ItemStack stack(final Item item, final int count, final int mark) {
        final ItemStack s = new ItemStack(item, count);
        if (mark > 0) s.set(DataComponents.REPAIR_COST, mark);
        return s;
    }

    private static WentIn of(final ItemStack... stacks) {
        return WentIn.NOTHING.and(List.of(stacks), List.of());
    }

    @Test
    void theSameThingTwiceIsOneStack() {
        final WentIn all = of(stack(Items.STICK, 1, 0), stack(Items.STRING, 1, 0), stack(Items.STICK, 2, 0));
        assertEquals(2, all.items().size());
        assertEquals(3, all.items().getFirst().getCount());
        assertEquals(List.of(64, 1), of(stack(Items.STICK, 63, 0), stack(Items.STICK, 2, 0)).items().stream().map(ItemStack::getCount).toList());
        assertEquals(2, of(stack(Items.STICK, 1, 1), stack(Items.STICK, 1, 2)).items().size(), "two grades stay two");
        assertEquals(1, of(ItemStack.EMPTY, stack(Items.STICK, 1, 0)).items().size());
    }

    @Test
    void itHoldsCopies() {
        final ItemStack mine = stack(Items.STICK, 1, 0);
        final WentIn first = of(mine);
        first.and(of(stack(Items.STICK, 1, 0)));
        mine.setCount(9);
        assertEquals(1, first.items().getFirst().getCount());
    }

    /** Two in-between items stack only if all they carry is equal, and a stack of the game compares by identity. */
    @Test
    void twoOfTheSameAreEqual() {
        final WentIn one = of(stack(Items.STICK, 2, 5), stack(Items.STRING, 1, 0));
        final WentIn two = of(stack(Items.STICK, 2, 5), stack(Items.STRING, 1, 0));
        assertEquals(one, two);
        assertEquals(one.hashCode(), two.hashCode());
        assertNotEquals(one, of(stack(Items.STICK, 2, 6), stack(Items.STRING, 1, 0)));
        assertNotEquals(one, of(stack(Items.STICK, 1, 5), stack(Items.STRING, 1, 0)));
        assertNotEquals(one, of(stack(Items.STICK, 2, 5)));
    }

    @Test
    void itIsWrittenAndReadTheSame() {
        final WentIn one = of(stack(Items.STICK, 2, 5), stack(Items.STRING, 1, 0));
        final JsonElement written = WentIn.CODEC.encodeStart(JsonOps.INSTANCE, one).getOrThrow();
        assertEquals(one, WentIn.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
    }

    @Test
    void anAnswerThatChangesNothingIsNone() {
        final List<ItemStack> given = List.of(stack(Items.STICK, 2, 5));
        assertTrue(Notices.same(given, List.of(), List.of(stack(Items.STICK, 2, 5)), List.of()));
        assertFalse(Notices.same(given, List.of(), List.of(stack(Items.STICK, 2, 6)), List.of()));
        assertFalse(Notices.same(given, List.of(), List.of(stack(Items.STICK, 3, 5)), List.of()));
        assertFalse(Notices.same(given, List.of(), List.of(), List.of()));
    }
}
