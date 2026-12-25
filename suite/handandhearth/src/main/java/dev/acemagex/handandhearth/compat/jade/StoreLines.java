package dev.acemagex.handandhearth.compat.jade;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.HostEntity.Store;
import dev.acemagex.handandhearth.host.Telling;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** A line for each pool and each level of a station: fuel, brine, heat. The server knows them; the client has the words. */
public final class StoreLines implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    static final StoreLines INSTANCE = new StoreLines();
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, "stores");
    private static final String KEY = "handandhearth:stores";
    /** How many are told at a glance; all of them to one who sneaks. */
    private static final int GLANCE = 4;

    private StoreLines() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(final CompoundTag data, final BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof final HostEntity here)) return;
        final ListTag list = new ListTag();
        for (final Store s : here.stores()) {
            final CompoundTag one = new CompoundTag();
            one.putString("name", s.name());
            one.putLong("has", s.has());
            one.putLong("holds", s.holds());
            list.add(one);
        }
        if (!list.isEmpty()) data.put(KEY, list);
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final BlockAccessor accessor, final IPluginConfig config) {
        final ListTag list = accessor.getServerData().getList(KEY, Tag.TAG_COMPOUND);
        final List<Store> stores = list.stream().map(t -> (CompoundTag) t).map(t -> new Store(t.getString("name"), t.getLong("has"), t.getLong("holds"))).toList();
        stores.stream().limit(accessor.showDetails() ? stores.size() : GLANCE).map(Telling::store).forEach(tooltip::add);
    }
}
