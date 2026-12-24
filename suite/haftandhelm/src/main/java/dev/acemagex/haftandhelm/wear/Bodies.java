package dev.acemagex.haftandhelm.wear;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import dev.acemagex.haftandhelm.api.item.PartedItem;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * What bodies have of the tools and garments they hold and wear. The game counts it as one is put on, and takes it off again by
 * asking the stack for it once more: after a reload that is another answer, so what a file gave before would stay for good.
 */
public final class Bodies {

    private Bodies() {
    }

    /** Counts everybody's anew, once a reload has given the files and the tags. One who joins has nothing from before. */
    public static void reloaded(final OnDatapackSyncEvent e) {
        if (e.getPlayer() != null) return;
        for (final ServerLevel level : e.getPlayerList().getServer().getAllLevels()) {
            for (final Entity entity : level.getAllEntities()) if (entity instanceof LivingEntity who) anew(who);
        }
    }

    private static void anew(final LivingEntity who) {
        final Set<ResourceLocation> names = new HashSet<>();
        final Multimap<Holder<Attribute>, AttributeModifier> now = LinkedHashMultimap.create();
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            final ItemStack stack = who.getItemBySlot(slot);
            if (!(stack.getItem() instanceof PartedItem)) continue;
            names.addAll(Wearing.names(stack, slot));
            stack.forEachModifier(slot, now::put);
        }
        if (!names.isEmpty()) anew(who.getAttributes(), names, now);
    }

    /** Takes off every modifier with one of these names, and gives these. */
    static void anew(final AttributeMap body, final Set<ResourceLocation> names, final Multimap<Holder<Attribute>, AttributeModifier> now) {
        BuiltInRegistries.ATTRIBUTE.holders().forEach(attribute -> {
            for (final ResourceLocation name : names) if (body.hasModifier(attribute, name)) body.getInstance(attribute).removeModifier(name);
        });
        body.addTransientAttributeModifiers(now);
    }
}
