package dev.acemagex.trellis;

import dev.acemagex.trellis.core.rules.GardenHost;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A host that records what the rules ask of it: placed tiles, pests, views, the end. */
public final class FakeHost implements GardenHost {

    public static final UUID ALEX = new UUID(0, 1);
    public static final UUID SAM = new UUID(0, 2);

    public final Set<UUID> holders = new LinkedHashSet<>(List.of(ALEX));
    public final Map<Tile, TileState> board = new HashMap<>();
    public final List<Tile> placements = new ArrayList<>();
    /** Of those, the ones a player should notice. */
    public final List<Tile> shown = new ArrayList<>();
    public final Map<UUID, PestState> pests = new HashMap<>();
    public final List<GardenView> views = new ArrayList<>();
    public Set<String> won;
    public String failed;

    @Override
    public Set<UUID> holders() {
        return holders;
    }

    @Override
    public void place(final Tile at, final TileState state, final boolean notice) {
        board.put(at, state);
        placements.add(at);
        if (notice) shown.add(at);
    }

    @Override
    public void spawnPest(final PestState pest) {
        pests.put(pest.id(), pest);
    }

    @Override
    public void removePest(final UUID pest, final boolean notice) {
        pests.remove(pest);
    }

    @Override
    public void send(final GardenView view) {
        views.add(view);
    }

    @Override
    public void win(final Set<String> unlocked) {
        won = Set.copyOf(unlocked);
    }

    @Override
    public void fail(final String reasonKey) {
        failed = reasonKey;
    }
}
