package dev.acemagex.handandhearth.world;

import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.StationFile;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Ran;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;

/**
 * A look at a station: everything since the last one is worked out, and what is around it is seen anew. Whoever holds a
 * station's state looks when it is touched, when a neighbour changes, and at least every {@link dev.acemagex.handandhearth.rules.Engine#LOOK}
 * ticks while its chunk ticks.
 */
public final class Looks {

    private Looks() {
    }

    /** A new station of this kind; empty while its file is not loaded. */
    public static Optional<State> fresh(final ServerLevel level, final BlockPos from, final ResourceLocation station, final int slots) {
        return file(station).map(f -> State.empty(clock(f, level), level.getGameTime(), slots).seeing(readings(level, from, station)));
    }

    /** A station that was saved at another place, in a structure perhaps; empty while its file is not loaded. */
    public static Optional<State> elsewhere(final ServerLevel level, final BlockPos from, final ResourceLocation station, final State state) {
        return file(station).map(f -> state.elsewhere(clock(f, level), level.getGameTime()).seeing(readings(level, from, station)));
    }

    /**
     * The station now, and what turned since the last look. One whose file is not loaded stays as it was.
     *
     * @param from  where its readings are taken: for a block no light gets into, the place above it
     * @param taken the slots where nothing begins by itself
     */
    public static Ran look(final ServerLevel level, final BlockPos from, final ResourceLocation station, final State state, final IntPredicate taken) {
        final Definitions<Item> data = HearthData.of(level);
        final Optional<StationFile<Item>> file = file(station);
        if (file.isEmpty()) return new Ran(state, List.of(), 0);
        final Ran ran = data.engine(station).orElseThrow().run(state, clock(file.get(), level), level.getGameTime(), taken);
        return new Ran(ran.state().seeing(readings(level, from, station)), ran.turns(), ran.looks());
    }

    /** The clock a station's file names. */
    private static WorldClock clock(final StationFile<Item> file, final ServerLevel level) {
        return new WorldClock(file.clock(), level);
    }

    private static Optional<StationFile<Item>> file(final ResourceLocation station) {
        return Optional.ofNullable(HearthData.server().definitions().stations().get(station));
    }

    /** What the station's rules say here and now; nothing where the place is not loaded, so that what was seen last stands. */
    public static Map<String, Long> readings(final ServerLevel level, final BlockPos from, final ResourceLocation station) {
        final Map<String, Long> out = new HashMap<>();
        // the place above a block at the top of the world is outside it, where Heddle sees nothing: the highest there is stands for it
        final BlockPos there = from.getY() < level.getMaxBuildHeight() ? from : from.atY(level.getMaxBuildHeight() - 1);
        if (!level.isLoaded(there)) return out;
        final RuleContext here = RuleContext.of(level).position(there).build();
        for (final Map.Entry<String, Quantity> e : HearthData.server().readings().getOrDefault(station, Map.of()).entrySet()) {
            out.put(e.getKey(), Amount.of(e.getValue().value(here)));
        }
        return out;
    }
}
