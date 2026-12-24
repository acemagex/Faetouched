package dev.acemagex.handandhearth.compat.kubejs;

import dev.acemagex.handandhearth.site.Layout;
import dev.acemagex.handandhearth.site.Layout.Spot;
import dev.acemagex.handandhearth.site.SiteBlock;
import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * {@code event.create(id, 'handandhearth:site')}: places and handles wherever its look has them. Every spot is six numbers in
 * blocks: how far to the right, up, and towards whoever stands before the block, from the middle of its floor, and how wide,
 * high and deep it is.
 */
@ReturnsSelf
public final class SiteBuilder extends SlotsBuilder {

    private static final double ARROW = 0.0625;

    private static final Spot WHOLE = new Spot(0, 0, 0, 1, 1, 1);

    private transient Spot body = WHOLE;
    private final transient List<Spot> places = new ArrayList<>();
    private final transient Map<String, Spot> handles = new LinkedHashMap<>();
    @Nullable
    private transient Spot arrow;

    public SiteBuilder(final ResourceLocation id) {
        super(id);
    }

    @Info("The block itself, which the crosshair and feet meet: right, up, ahead, wide, high, deep. The whole block if this is not said.")
    public SiteBuilder body(final double right, final double up, final double ahead, final double wide, final double high, final double deep) {
        body = new Spot(right, up, ahead, wide, high, deep);
        return this;
    }

    @Info("One more place where a thing lies: right, up, ahead, wide, high, deep. At least one, at most 40.")
    public SiteBuilder place(final double right, final double up, final double ahead, final double wide, final double high, final double deep) {
        places.add(new Spot(right, up, ahead, wide, high, deep));
        return this;
    }

    @Info("A part that a hand works, by the name the station's file has for it: right, up, ahead, wide, high, deep. At most 8.")
    public SiteBuilder handle(final String name, final double right, final double up, final double ahead, final double wide, final double high, final double deep) {
        handles.put(name, new Spot(right, up, ahead, wide, high, deep));
        return this;
    }

    @Info("The arrow that sends a finished thing on: right, up, ahead, wide, high, deep. On the front edge of the body if this is not said.")
    public SiteBuilder arrow(final double right, final double up, final double ahead, final double wide, final double high, final double deep) {
        arrow = new Spot(right, up, ahead, wide, high, deep);
        return this;
    }

    @Override
    protected Block station(final Block.Properties properties) {
        return new SiteBlock(properties, with, new Layout(body, places, handles, arrow != null ? arrow : edge(body)));
    }

    @Override
    protected Block usual(final Block.Properties properties) {
        return new SiteBlock(properties, with, new Layout(WHOLE, List.of(new Spot(0, 1, 0, 0.5, 0.25, 0.5)), Map.of(), edge(WHOLE)));
    }

    /** On the front edge of a body's top. */
    private static Spot edge(final Spot body) {
        return new Spot(body.right(), body.up() + body.high(), body.ahead() + body.deep() / 2 - ARROW, 4 * ARROW, ARROW, 2 * ARROW);
    }
}
