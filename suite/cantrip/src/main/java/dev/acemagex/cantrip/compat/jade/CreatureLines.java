package dev.acemagex.cantrip.compat.jade;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.world.CreatureView;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** A creature's {@link CreatureView} in Jade. The client holds none of Cantrip's files and no battle, so the server says it
 *  each time Jade asks. Its uid is its on/off switch in Jade's plugin settings. */
public final class CreatureLines implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {

    static final CreatureLines INSTANCE = new CreatureLines();
    private static final ResourceLocation UID = Cantrip.id("creature");
    /** The key in Jade's shared server data tag. */
    private static final String KEY = "cantrip:creature";

    private CreatureLines() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(final CompoundTag data, final EntityAccessor accessor) {
        if (!(accessor.getEntity() instanceof LivingEntity e)) return;
        CreatureView.of(e).flatMap(v -> CreatureView.CODEC.encodeStart(NbtOps.INSTANCE, v).result()).ifPresent(t -> data.put(KEY, t));
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final EntityAccessor accessor, final IPluginConfig config) {
        final CompoundTag data = accessor.getServerData();
        if (!data.contains(KEY, Tag.TAG_COMPOUND)) return;
        CreatureView.CODEC.parse(NbtOps.INSTANCE, data.getCompound(KEY)).result().ifPresent(v -> v.lines().forEach(tooltip::add));
    }
}
