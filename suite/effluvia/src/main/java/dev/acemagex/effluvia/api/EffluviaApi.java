package dev.acemagex.effluvia.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** What a pack or another mod may call. */
public final class EffluviaApi {

    /** Effluvia's side of this api. Only Effluvia implements it, once, at startup. */
    public interface Backend {
        Block cloud(CloudLook look);

        Block collector(BlockBehaviour.Properties properties);

        Item blankFilter(Item.Properties properties, String imprinted);

        Item imprintedFilter(Item.Properties properties);

        String gasAt(ServerLevel level, BlockPos pos);

        int layersAt(ServerLevel level, BlockPos pos);

        int add(ServerLevel level, BlockPos pos, String gas, int layers);

        int take(ServerLevel level, BlockPos pos, int layers);
    }

    private static volatile Backend backend;

    private EffluviaApi() {
    }

    /** Effluvia's own startup hands its backend over here; a second call is refused. */
    public static void install(final Backend b) {
        if (backend != null) {
            throw new IllegalStateException("Effluvia's backend is already installed");
        }
        backend = Objects.requireNonNull(b);
    }

    /**
     * A new cloud block, for the caller to register under an id of its own while blocks are being registered. The block has
     * the state property {@code layers} (1 to 8); its blockstate and model files are the caller's.
     */
    public static Block cloud(final boolean rising, final int tint, final int light) {
        return backend().cloud(new CloudLook(rising, tint, light));
    }

    /**
     * A new gas collector, for the caller to register as it does a {@link #cloud}. It draws gas from the clouds against it,
     * and from the blocks of the intake files, into a tank of 4000 mB that pipes reach from every side.
     */
    public static Block collector(final BlockBehaviour.Properties properties) {
        return backend().collector(properties);
    }

    /**
     * A new blank filter. Used on a gas in reach, one becomes an imprinted filter for it and the cloud loses a layer.
     *
     * @param imprinted the id of the item it becomes, made by {@link #imprintedFilter}
     */
    public static Item blankFilter(final Item.Properties properties, final String imprinted) {
        return backend().blankFilter(properties, imprinted);
    }

    /** A new imprinted filter. A collector that holds one draws only its gas. */
    public static Item imprintedFilter(final Item.Properties properties) {
        return backend().imprintedFilter(properties);
    }

    /** The id of the gas in a cell, or null for none. A chunk that does not tick has none. */
    public static String gasAt(final ServerLevel level, final BlockPos pos) {
        return backend().gasAt(level, pos);
    }

    /** The layers of gas in a cell, 0 to 8. */
    public static int layersAt(final ServerLevel level, final BlockPos pos) {
        return backend().layersAt(level, pos);
    }

    /**
     * Puts gas at a cell, and what does not fit into the cell ahead of it, then its four sides. A cell whose gas is on the
     * move at this moment has no room: see {@link #take}.
     *
     * @return the layers that went in
     * @throws IllegalArgumentException if Effluvia runs no gas of this id
     */
    public static int add(final ServerLevel level, final BlockPos pos, final String gas, final int layers) {
        return backend().add(level, pos, gas, layers);
    }

    /**
     * Takes up to so many layers out of a cell, and returns how many it took. When gas appears or goes, the blocks beside it
     * are told in the middle of the move. Until that move is done, the cells it comes from give nothing and take nothing: a
     * block that wants their gas asks again a tick later. The cell where the gas appeared is open at once.
     */
    public static int take(final ServerLevel level, final BlockPos pos, final int layers) {
        return backend().take(level, pos, layers);
    }

    private static Backend backend() {
        final Backend b = backend;
        if (b == null) {
            throw new IllegalStateException("Effluvia is not loaded yet");
        }
        return b;
    }
}
