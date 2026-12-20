package dev.acemagex.qualia.compat.jade;

import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.api.Carrier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * An entity's qualia in Jade (0.4.0): the formatter's lines for the values the client already holds, synced with
 * Qualia's entity attachment, so no server data is asked for. The same lines as a stack's. An entity at every default
 * shows nothing. Its uid is its on/off switch in Jade's plugin settings.
 */
public final class EntityQualia implements IEntityComponentProvider {

    static final EntityQualia INSTANCE = new EntityQualia();
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("qualia", "entity_qualia");

    private EntityQualia() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final EntityAccessor accessor, final IPluginConfig config) {
        final RuleContext ctx = RuleContext.of(accessor.getLevel()).entity(accessor.getEntity()).build();
        for (final Component line : Qualia.core().lines(ctx, Carrier.ENTITY)) tooltip.add(line);
    }
}
