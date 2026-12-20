package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornSlot;
import dev.acemagex.heddle.api.WornStack;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The curio files the stacks a creature wears match [contract 3.9], each once however often worn, in the order of their IDs.
 * Only what is worn as a curio counts, never armour. Which stacks those are is Heddle's to say: with no Curios in the game
 * there are none.
 */
public record WornCurios(List<ResourceLocation> sources, List<ResourceLocation> results) {

    public static final WornCurios NONE = new WornCurios(List.of(), List.of());

    public WornCurios {
        sources = List.copyOf(sources);
        results = List.copyOf(results);
    }

    public boolean isEmpty() {
        return sources.isEmpty() && results.isEmpty();
    }

    public static WornCurios of(final LivingEntity who, final Definitions defs) {
        if (defs.curioSources().isEmpty() && defs.curioResults().isEmpty()) return NONE;
        final TreeSet<ResourceLocation> sources = new TreeSet<>();
        final TreeSet<ResourceLocation> results = new TreeSet<>();
        for (final WornStack w : HeddleApi.worn().of(who)) {
            if (!w.slot().group().equals(WornSlot.CURIOS)) continue;
            defs.curioSources().values().stream().filter(s -> names(s.items(), w.stack())).forEach(s -> sources.add(s.id()));
            defs.curioResults().values().stream().filter(r -> names(r.items(), w.stack())).forEach(r -> results.add(r.id()));
        }
        return sources.isEmpty() && results.isEmpty() ? NONE : new WornCurios(List.copyOf(sources), List.copyOf(results));
    }

    /** Whether a file's items have this stack among them. */
    public static boolean names(final Defs.Things items, final ItemStack stack) {
        return !stack.isEmpty() && (items.ids().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                || items.tag().filter(t -> stack.is(TagKey.create(Registries.ITEM, t))).isPresent());
    }
}
