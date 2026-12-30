package dev.acemagex.haftandhelm.wear;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import dev.acemagex.haftandhelm.api.item.PartedItem;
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
        final Multimap<Holder<Attribute>, ResourceLocation> own = LinkedHashMultimap.create();
        final Multimap<Holder<Attribute>, AttributeModifier> now = LinkedHashMultimap.create();
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            final ItemStack stack = who.getItemBySlot(slot);
            if (!(stack.getItem() instanceof PartedItem)) continue;
            Wearing.own(stack).forEach(slot, (attribute, m) -> own.put(attribute, m.id()));
            stack.forEachModifier(slot, now::put);
        }
        // one with nothing of the kind too: they may have laid it off in this very tick, before the game has counted that
        anew(who.getAttributes(), own, now);
    }

    /**
     * Takes off all that is ours, and gives these.
     *
     * @param own the names of the stacks' own modifiers, each on its attribute alone: elsewhere the name may be another's
     */
    static void anew(final AttributeMap body, final Multimap<Holder<Attribute>, ResourceLocation> own, final Multimap<Holder<Attribute>, AttributeModifier> now) {
        BuiltInRegistries.ATTRIBUTE.holders().forEach(attribute -> Wearing.GIVEN.forEach(name -> without(body, attribute, name)));
        own.forEach((attribute, name) -> without(body, attribute, name));
        body.addTransientAttributeModifiers(now);
    }

    private static void without(final AttributeMap body, final Holder<Attribute> attribute, final ResourceLocation name) {
        if (body.hasModifier(attribute, name)) body.getInstance(attribute).removeModifier(name);
    }
}
