package dev.acemagex.handandhearth.compat.kubejs;

import dev.acemagex.handandhearth.surface.Grid;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** {@code event.create(id, 'handandhearth:surface')}: places in rows on a flat top. */
@ReturnsSelf
public final class SurfaceBuilder extends SlotsBuilder {

    private transient int across = 1;
    private transient int deep = 1;
    private transient double height = 1;
    private transient double margin;

    public SurfaceBuilder(final ResourceLocation id) {
        super(id);
    }

    @Info("How many places side by side, and how many rows; up to 40 in all. One if this is not said.")
    public SurfaceBuilder grid(final int across, final int deep) {
        this.across = across;
        this.deep = deep;
        return this;
    }

    @Info("How high the top is, in blocks: above 0, and 1 if this is not said.")
    public SurfaceBuilder height(final double height) {
        this.height = height;
        return this;
    }

    @Info("How much of the top stays free along each edge, in blocks: 0 to 0.4, and 0 if this is not said.")
    public SurfaceBuilder margin(final double margin) {
        this.margin = margin;
        return this;
    }

    @Override
    protected Block station(final Block.Properties properties) {
        return new SurfaceBlock(properties, with, new Grid(across, deep, height, margin));
    }

    @Override
    protected Block usual(final Block.Properties properties) {
        return new SurfaceBlock(properties, with, new Grid(1, 1, 1, 0));
    }
}
