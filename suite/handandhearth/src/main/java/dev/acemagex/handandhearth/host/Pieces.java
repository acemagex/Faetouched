package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.rules.Work;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A piece is the very item that was laid down, with its work written on it once there is any: its name and whatever else is on it stay. */
public final class Pieces {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "handandhearth");

    /** {@code handandhearth:work}: what a half-worked piece remembers. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Work>> WORK =
            COMPONENTS.registerComponentType("work", b -> b.persistent(Saved.WORK).cacheEncoding());

    private Pieces() {
    }

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    /** The work one of these would go on with at a station, or begin there; empty where it has nothing to do. */
    public static Optional<Work> work(final Definitions<Item> data, final ResourceLocation station, final ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        final Work half = stack.get(WORK.get());
        if (half != null) return data.engine(station).flatMap(e -> e.stage(half)).map(s -> half);
        return data.startedBy(station, stack.getItem(), tag -> stack.is(TagKey.create(Registries.ITEM, tag)))
                .map(id -> new Work(id.toString(), data.processes().get(id).process().stages().getFirst().name(), Map.of()));
    }

    /** What is kept of it in a layer: the thing alone, its work being kept beside it. */
    public static ItemStack bare(final ItemStack stack) {
        final ItemStack one = stack.copyWithCount(1);
        one.remove(WORK.get());
        return one;
    }

    /** The half-worked piece as an item. One that nothing has happened to yet is what it was, and stacks with the others. */
    public static ItemStack half(final Definitions<Item> data, final ItemStack bare, final Work work) {
        // the thing of a mod that is gone: the game has one empty stack for everybody, and nothing may be written on it
        if (bare.isEmpty()) return bare;
        final ItemStack out = bare.copy();
        final ResourceLocation id = ResourceLocation.tryParse(work.process());
        final boolean untouched = id != null && data.processes().containsKey(id)
                && data.processes().get(id).process().stages().getFirst().name().equals(work.stage()) && work.doses().values().stream().allMatch(d -> d == 0);
        if (!untouched) out.set(WORK.get(), work);
        return out;
    }
}
