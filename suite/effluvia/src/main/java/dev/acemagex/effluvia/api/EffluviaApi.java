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

        Block giving(BlockBehaviour.Properties properties);

        Block seep(BlockBehaviour.Properties properties);

        String gasAt(ServerLevel level, BlockPos pos);

        int layersAt(ServerLevel level, BlockPos pos);

        int add(ServerLevel level, BlockPos pos, String gas, int layers);

        int take(ServerLevel level, BlockPos pos, int layers);

        GasCell cellAt(ServerLevel level, BlockPos pos);

        int roomAt(ServerLevel level, BlockPos pos, String gas);

        int move(ServerLevel level, BlockPos from, BlockPos to, int layers);

        void hold(ServerLevel level, BlockPos pos, int ticks);

        void release(ServerLevel level, BlockPos pos);

        String gasOf(String fluid);

        boolean rises(String gas);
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

    /**
     * A new full block that gives off gas at the game's random ticks and may turn into another, as its file in
     * {@code effluvia/emission/} says. Without a file it does nothing.
     */
    public static Block giving(final BlockBehaviour.Properties properties) {
        return backend().giving(properties);
    }

    /** A new full block that bubbles while a cloud is right below it and water right above. */
    public static Block seep(final BlockBehaviour.Properties properties) {
        return backend().seep(properties);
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

    /** What a cell is to gas, from one look at it. It never waits for a chunk. */
    public static GasCell cellAt(final ServerLevel level, final BlockPos pos) {
        return backend().cellAt(level, pos);
    }

    /**
     * The layers of a gas that fit into exactly this cell now: none beside another gas, and none into a cell whose gas is on
     * the move at this moment. What a collector would take is not counted: {@link #move} there and see.
     *
     * @throws IllegalArgumentException if Effluvia runs no gas of this id
     */
    public static int roomAt(final ServerLevel level, final BlockPos pos, final String gas) {
        return backend().roomAt(level, pos, gas);
    }

    /**
     * Moves up to so many layers out of one cell into exactly another, with the value they carry. The two need not touch, and
     * nothing between them is looked at. Unlike {@link #add} it spills into no other cell: what has no room stays where it is.
     * Two gases never trade places. A cell whose gas is on the move at this moment gives nothing and has no room.
     *
     * <p>If a {@link #collector} stands at {@code to}, the gas goes into its tank, as far as its filter and the tank let it.
     *
     * @return the layers that moved
     */
    public static int move(final ServerLevel level, final BlockPos from, final BlockPos to, final int layers) {
        return backend().move(level, from, to, layers);
    }

    /**
     * Keeps the gas in a cell from moving by itself for so many ticks, as in the current of a fan. It still reacts,
     * takes in gas, thins out at its ceiling, and can be moved and taken. The hold is on the cell, so gas that comes there is
     * held as well. Of several holds the one that ends last counts. Then the gas goes on by itself. Holds are not saved with
     * the world.
     */
    public static void hold(final ServerLevel level, final BlockPos pos, final int ticks) {
        backend().hold(level, pos, ticks);
    }

    /** Ends every hold on a cell at once, and lets its gas go on. */
    public static void release(final ServerLevel level, final BlockPos pos) {
        backend().release(level, pos);
    }

    /** The id of the gas that a tank holds as this fluid, or null if Effluvia runs none. */
    public static String gasOf(final String fluid) {
        return backend().gasOf(fluid);
    }

    /**
     * Whether a gas rises; if not, it sinks.
     *
     * @throws IllegalArgumentException if Effluvia runs no gas of this id
     */
    public static boolean rises(final String gas) {
        return backend().rises(gas);
    }

    private static Backend backend() {
        final Backend b = backend;
        if (b == null) {
            throw new IllegalStateException("Effluvia is not loaded yet");
        }
        return b;
    }
}
