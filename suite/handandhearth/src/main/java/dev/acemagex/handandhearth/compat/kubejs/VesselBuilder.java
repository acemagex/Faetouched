package dev.acemagex.handandhearth.compat.kubejs;

import dev.acemagex.handandhearth.vessel.Body;
import dev.acemagex.handandhearth.vessel.VesselBlock;
import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** {@code event.create(id, 'handandhearth:vessel')}: a tub that things and a fluid go into together. */
@ReturnsSelf
public final class VesselBuilder extends HostBuilder {

    private transient double height = 1;
    private transient double inset;
    private transient int holds = 1000;
    private transient boolean lid;

    public VesselBuilder(final ResourceLocation id) {
        super(id);
    }

    @Info("How high its rim is, in blocks: above 0, and 1 if this is not said.")
    public VesselBuilder height(final double height) {
        this.height = height;
        return this;
    }

    @Info("How far its sides are from the block's, in blocks: 0 to 0.25, and 0 if this is not said.")
    public VesselBuilder inset(final double inset) {
        this.inset = inset;
        return this;
    }

    @Info("How much of a fluid it holds, in thousandths of a bucket. One bucket if this is not said.")
    public VesselBuilder holds(final int amount) {
        this.holds = amount;
        return this;
    }

    @Info("It has a lid that a hand opens and shuts.")
    public VesselBuilder lid() {
        this.lid = true;
        return this;
    }

    @Override
    protected Block station(final Block.Properties properties) {
        return new VesselBlock(properties, new Body(height, inset, holds, lid));
    }

    @Override
    protected Block usual(final Block.Properties properties) {
        return new VesselBlock(properties, new Body(1, 0, 1000, lid));
    }
}
