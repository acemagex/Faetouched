package dev.acemagex.cotter.pipe;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.slf4j.Logger;

/**
 * The gas waiting at the open pipe ends of one dimension, saved with it as {@code data/cotter_pipe_ends.dat}. Once a second
 * each end offers its whole layers to Heddle's medium; what finds no room goes on waiting (docs/pipe-ends.md).
 */
public final class PipeEnds extends SavedData {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String NAME = "cotter_pipe_ends";
    private static final SavedData.Factory<PipeEnds> FACTORY = new SavedData.Factory<>(PipeEnds::new, PipeEnds::load, null);
    private static final int EVERY = 20;

    /** Who takes the gas: how much of the stack at the cell. */
    @FunctionalInterface
    interface Taker {
        int take(ServerLevel level, BlockPos cell, FluidStack gas);
    }

    static final Taker HEDDLE = (level, cell, gas) -> HeddleApi.medium().emit(level, cell, gas, IFluidHandler.FluidAction.EXECUTE).accepted();
    /** Heddle's medium, but for the server rows that put a stand-in here. */
    static Taker taker = HEDDLE;

    /** A fluid with its data, whatever the amount: two grades of one gas are two of these. */
    record Gas(FluidStack stack) {

        static Gas of(final FluidStack stack) {
            return new Gas(stack.copyWithAmount(1));
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Gas g && FluidStack.isSameFluidSameComponents(stack, g.stack);
        }

        @Override
        public int hashCode() {
            return FluidStack.hashFluidAndComponents(stack);
        }
    }

    private final Map<BlockPos, Waiting<Gas>> ends = new HashMap<>();

    static void add(final ServerLevel level, final BlockPos outlet, final FluidStack gas) {
        final PipeEnds here = of(level);
        final PipeRules rules = PipeRules.now();
        here.ends.computeIfAbsent(outlet, p -> new Waiting<>()).add(Gas.of(gas), gas.getAmount(), rules.layer(), rules.most());
        here.setDirty();
    }

    public static void tick(final ServerLevel level) {
        // the level goes on calling while /tick freeze holds the game time, and one turn would then never end
        if (!level.tickRateManager().runsNormally()) return;
        final PipeEnds here = level.getDataStorage().get(FACTORY, NAME);
        if (here != null) here.offer(level);
    }

    /** Each end has its own tick of the second, so many ends never fall on one. */
    private void offer(final ServerLevel level) {
        final long now = level.getGameTime();
        final int layer = PipeRules.now().layer();
        for (final Iterator<Map.Entry<BlockPos, Waiting<Gas>>> it = ends.entrySet().iterator(); it.hasNext();) {
            final Map.Entry<BlockPos, Waiting<Gas>> end = it.next();
            final BlockPos cell = end.getKey();
            if (Math.floorMod(now + cell.hashCode(), EVERY) != 0 || end.getValue().total() < layer || !level.shouldTickBlocksAt(cell)) continue;
            final long before = end.getValue().total();
            end.getValue().offer(layer, (gas, whole) -> taker.take(level, cell, gas.stack().copyWithAmount(whole)));
            final long after = end.getValue().total();
            if (after == 0) it.remove();
            if (after != before) setDirty();
        }
    }

    // ---- for the server rows ----

    static PipeEnds of(final ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    long waiting(final BlockPos cell) {
        final Waiting<Gas> end = ends.get(cell);
        return end == null ? 0 : end.total();
    }

    void forget(final BlockPos cell) {
        ends.remove(cell);
    }

    // ---- saving ----

    static PipeEnds load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final PipeEnds out = new PipeEnds();
        for (final Tag e : tag.getList("ends", Tag.TAG_COMPOUND)) {
            final CompoundTag end = (CompoundTag) e;
            final Waiting<Gas> waiting = new Waiting<>();
            for (final Tag g : end.getList("gases", Tag.TAG_COMPOUND)) {
                final Optional<FluidStack> gas = FluidStack.parse(registries, g);
                if (gas.isEmpty()) LOG.warn("Cotter: gas that waited at a pipe end could not be read and is left out: {}", g);
                else waiting.restore(Gas.of(gas.get()), gas.get().getAmount());
            }
            if (waiting.total() > 0) out.ends.put(BlockPos.of(end.getLong("at")), waiting);
        }
        return out;
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ListTag list = new ListTag();
        ends.forEach((at, waiting) -> {
            final CompoundTag end = new CompoundTag();
            end.putLong("at", at.asLong());
            final ListTag gases = new ListTag();
            waiting.each((gas, amount) -> gases.add(gas.stack().copyWithAmount(amount).save(registries)));
            end.put("gases", gases);
            list.add(end);
        });
        tag.put("ends", list);
        return tag;
    }
}
