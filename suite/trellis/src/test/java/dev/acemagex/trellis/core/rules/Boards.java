package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.List;

/** Sets a session's board up by hand for the plain tests (same package: the session's kept state). */
final class Boards {

    final GardenSession s;
    final FakeHost host;

    private Boards(final GardenSession s, final FakeHost host) {
        this.s = s;
        this.host = host;
    }

    /** A session of the given four on a width x depth board (edge included), its interior cleared to untilled soil. */
    static Boards of(final int width, final int depth, final String... four) {
        final FakeHost host = new FakeHost();
        final GardenSession.Begun b = GardenSession.begin(TestData.ids(four), width, depth, 42, TestData.data(), host);
        if (!b.ok()) throw new IllegalStateException("refused: " + b.refused());
        final Boards bo = new Boards(b.session(), host);
        for (int i = 0; i < bo.s.cells.length; i++) {
            final GardenSession.Cell c = bo.s.cells[i];
            c.top = Top.NONE;
            c.tilled = false;
            c.ring = false;
            c.plant = null;
            bo.s.sync(i);
        }
        return bo;
    }

    /** Tier 1, the quickest round (Dewcap x Glimmerbean), 10 x 10 interior. */
    static Boards tier1() {
        return of(12, 12, "dewcap", "glimmerbean", "thimbleroot", "hushmoss");
    }

    /** A tier-5 set (Saltreed). */
    static Boards tier5() {
        return of(12, 12, "saltreed", "dewcap", "glimmerbean", "thimbleroot");
    }

    Boards tilled(final int x, final int z) {
        final int i = s.index(new Tile(x, z));
        s.cells[i].tilled = true;
        s.sync(i);
        return this;
    }

    Boards top(final int x, final int z, final Top top) {
        final int i = s.index(new Tile(x, z));
        s.cells[i].top = top;
        if (top instanceof Top.Weed w) s.cells[i].weedNext = s.tick + s.secs(s.data.weeds().get(w.type()).fertility());
        s.sync(i);
        return this;
    }

    Boards ring(final int x, final int z) {
        final int i = s.index(new Tile(x, z));
        s.cells[i].ring = true;
        s.sync(i);
        return this;
    }

    /** A plant put straight on a tile, fully grown when {@code ripe}. */
    GardenSession.Plant plant(final int x, final int z, final String species, final boolean ripe) {
        final int i = s.index(new Tile(x, z));
        final GardenSession.Plant pl = new GardenSession.Plant();
        pl.species = TestData.id(species);
        pl.water = s.secs(s.sp(pl.species).water());
        pl.prog = ripe ? s.ripe(pl.species) : 0;
        pl.magical = false;
        s.cells[i].tilled = true;
        s.cells[i].plant = pl;
        s.sync(i);
        return pl;
    }

    GardenSession.Plant plantAt(final int x, final int z) {
        return s.plantAt(new Tile(x, z));
    }

    Boards seeds(final String species, final boolean bred, final int round, final int n) {
        s.hand.merge(new GardenSession.Seed(TestData.id(species), bred, round), n, Integer::sum);
        return this;
    }

    Boards mana(final int m) {
        s.mana = m;
        return this;
    }

    GardenAct.Outcome act(final GardenAct a) {
        return s.act(FakeHost.ALEX, a);
    }

    void ticks(final long n) {
        for (long k = 0; k < n; k++) s.tick();
    }

    void seconds(final double secs) {
        ticks(Math.round(secs * GardenSession.TPS));
    }

    TileState tile(final int x, final int z) {
        return s.tile(new Tile(x, z));
    }

    static Tile t(final int x, final int z) {
        return new Tile(x, z);
    }

    List<PestState> pests() {
        return List.copyOf(s.pests());
    }
}
