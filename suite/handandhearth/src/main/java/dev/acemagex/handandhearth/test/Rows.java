package dev.acemagex.handandhearth.test;

import dev.acemagex.handandhearth.board.BoardRows;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Definitions.Loaded;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.ProcessFile;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Dose;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Gain;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Process;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Station;
import dev.acemagex.handandhearth.site.SiteRows;
import dev.acemagex.handandhearth.stack.StackRows;
import dev.acemagex.handandhearth.surface.SurfaceRows;
import dev.acemagex.handandhearth.vessel.VesselRows;
import dev.acemagex.handandhearth.world.Looks;
import dev.acemagex.handandhearth.world.WorldClock;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.TimeClock;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

/** The server's own rows ({@code /handandhearth test row <name>}, testing/world.json): what only a running world shows. Under Heddle's test switch only. */
public final class Rows {

    private static final ResourceLocation SHELF = id("trial_shelf");
    private static final ResourceLocation VESSEL = id("trial_vessel");
    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    private static boolean listening;

    static {
        ROWS.put("loads", Rows::loads);
        ROWS.put("reloads", Rows::reloads);
        ROWS.put("clocks", Rows::clocks);
        ROWS.put("sees", Rows::sees);
        ROWS.put("alone", Rows::alone);
        StackRows.all(ROWS);
        SurfaceRows.all(ROWS);
        VesselRows.all(ROWS);
        SiteRows.all(ROWS);
        VesselRows.more(ROWS);
        ScriptRows.all(ROWS);
        StackRows.more(ROWS);
        SiteRows.more(ROWS);
        VesselRows.last(ROWS);
        SurfaceRows.more(ROWS);
        BoardRows.all(ROWS);
    }

    private Rows() {
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("handandhearth", path);
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer().overworld()));
        }
        final Scene s = new Scene(level, name, List.copyOf(ROWS.keySet()).indexOf(name));
        s.guard(() -> {
            s.lay();
            // a tick for the chunk to be there
            s.later(2, () -> row.accept(s));
        });
        return true;
    }

    /** The shipped files are there, Heddle's rules in them included, and a client reads the same from what it is sent. */
    private static void loads(final Scene s) {
        final Loaded<Item, Quantity, Outcome, PropModel> now = HearthData.server();
        final Definitions<Item> data = now.definitions();
        s.check(now.refused() == 0, now.refused() + " file(s) refused");
        for (final ResourceLocation station : List.of(SHELF, VESSEL)) {
            s.check(data.stations().containsKey(station), station + " has not loaded");
            s.check(now.readings().get(station).keySet().equals(data.stations().get(station).station().readings().keySet()), station + " cannot take all its readings");
            s.check(data.processes().values().stream().anyMatch(p -> p.at().contains(station)), "nothing runs at " + station);
        }
        final RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), s.level.registryAccess(), ConnectionType.NEOFORGE);
        HearthData.STREAM.encode(buffer, HearthData.sent());
        final Definitions<Item> sent = HearthData.STREAM.decode(buffer);
        s.check(sent.processes().keySet().equals(data.processes().keySet()), "a client is sent other processes");
        data.processes().forEach((id, p) -> {
            final ProcessFile<Item> got = sent.processes().get(id);
            s.check(got.at().equals(p.at()) && got.takes().equals(p.takes()) && got.mix().equals(p.mix()) && got.process().equals(p.process()), "a client is sent another " + id);
            s.check(got.looks().isEmpty() && got.colours().isEmpty(), "a client is sent what only the server hands out to be drawn");
        });
        for (final ResourceLocation station : data.stations().keySet()) {
            s.check(sent.stations().get(station).station().equals(data.stations().get(station).station()), "a client is sent another " + station);
            s.check(sent.stations().get(station).clock() == data.stations().get(station).clock(), "a client is sent another clock for " + station);
            s.check(sent.stations().get(station).machines() == data.stations().get(station).machines(), "a client is told otherwise of machines at " + station);
            s.check(sent.stations().get(station).reads().isEmpty(), "a client is sent what only the server reads");
        }
        s.ok(data.stations().size() + " stations, " + data.processes().size() + " processes");
    }

    private static final int WAIT = 10;

    /** {@code /reload} reads the files anew, and finds the same in them. */
    private static void reloads(final Scene s) {
        final MinecraftServer server = s.level.getServer();
        // on this thread the reload is done once the call comes back
        final Loaded<Item, Quantity, Outcome, PropModel> before = HearthData.server();
        server.reloadResources(server.getPackRepository().getSelectedIds());
        reloaded(s, before, 60);
    }

    private static void reloaded(final Scene s, final Loaded<Item, Quantity, Outcome, PropModel> before, final int tries) {
        final Loaded<Item, Quantity, Outcome, PropModel> now = HearthData.server();
        if (now == before) {
            s.check(tries > 0, "a reload read nothing anew");
            s.later(WAIT, () -> reloaded(s, before, tries - 1));
            return;
        }
        s.check(now.refused() == 0 && now.definitions().processes().equals(before.definitions().processes()), "after a reload it holds other processes, or refused some");
        s.check(now.readings().keySet().equals(before.readings().keySet()), "after a reload it reads for other stations");
        s.check(HearthData.sent() == now.definitions(), "after a reload clients are sent the old files");
        s.ok("");
    }

    // ---- the two clocks ------------------------------------------------------------------------------------------------

    private static final Process<Yield<Item>> COUNTS = new Process<>(Amount.NEVER, true, false, List.of(new Stage<>("on", List.of(
            new Dose("time", List.of(new Gain(Amount.ONE, List.of(), Optional.empty())), Optional.empty(), Span.ALL, Amount.MOST, false)), Map.of(), Map.of())));
    private static final Engine<Yield<Item>> COUNTING = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("test:counts", COUNTS));
    private static final int WATCHED = 150;
    /** As a night asleep, and as a command that sets the morning again. */
    private static final int LEAP = 12_000;
    private static final int BACK = 9_000;

    /**
     * One station looked at each tick and one looked at twice, by each clock, over a day at half speed, a night asleep and a
     * day set back. The two by each clock end alike, and as far on as that clock went forwards.
     */
    private static void clocks(final Scene s) {
        final boolean halved = s.level.getDayTimePerTick() < 0;
        if (halved) s.level.setDayTimePerTick(0.5F);
        s.afterwards(() -> {
            if (halved) s.level.setDayTimePerTick(-1);
        });
        // once the day has settled to its pace
        s.later(1, () -> new Clocks(s).each());
    }

    private static final class Clocks {
        private final Scene s;
        private final long game;
        private final long day;
        private final Map<TimeClock, State> often = new LinkedHashMap<>();
        private final Map<TimeClock, State> seldom = new LinkedHashMap<>();
        private final State shelf;
        private final State vessel;
        private int gone;

        Clocks(final Scene s) {
            this.s = s;
            this.shelf = Looks.fresh(s.level, s.at, SHELF, 1).orElseThrow();
            this.vessel = Looks.fresh(s.level, s.at, VESSEL, 1).orElseThrow();
            this.game = s.level.getGameTime();
            this.day = s.level.getDayTime();
            for (final TimeClock c : List.of(TimeClock.GAME, TimeClock.DAY)) {
                final State fresh = Hands.put(State.empty(new WorldClock(c, s.level), game, 1), 0, "test:counts", COUNTS);
                often.put(c, fresh);
                seldom.put(c, fresh);
            }
        }

        private void look(final Map<TimeClock, State> at) {
            at.replaceAll((c, state) -> COUNTING.run(state, new WorldClock(c, s.level), s.level.getGameTime()).state());
        }

        private static long time(final State state) {
            return state.slots().getFirst().orElseThrow().dose("time") / Amount.ONE;
        }

        void each() {
            look(often);
            if (gone++ < WATCHED) {
                s.later(1, this::each);
                return;
            }
            look(seldom);
            final long passed = s.level.getGameTime() - game;
            final long byDay = s.level.getDayTime() - day;
            s.check(time(often.get(TimeClock.GAME)) == passed && time(seldom.get(TimeClock.GAME)) == passed, "by the game clock " + time(often.get(TimeClock.GAME)) + " and " + time(seldom.get(TimeClock.GAME)) + ", not " + passed);
            s.check(byDay > 0 && byDay < passed, "the day did not run slower: " + byDay + " in " + passed);
            s.check(time(often.get(TimeClock.DAY)) == byDay && time(seldom.get(TimeClock.DAY)) == byDay, "by the day clock " + time(often.get(TimeClock.DAY)) + " and " + time(seldom.get(TimeClock.DAY)) + ", not " + byDay);
            s.level.setDayTime(s.level.getDayTime() + LEAP);
            look(often);
            look(seldom);
            s.check(time(often.get(TimeClock.DAY)) == byDay + LEAP && time(seldom.get(TimeClock.DAY)) == byDay + LEAP, "a night asleep counted " + (time(often.get(TimeClock.DAY)) - byDay) + ", not " + LEAP);
            s.check(time(often.get(TimeClock.GAME)) == passed, "a night asleep counted by the game clock");
            // and each station by the one its own file names
            final State dried = Looks.look(s.level, s.at, SHELF, shelf, k -> false).state();
            final State boiled = Looks.look(s.level, s.at, VESSEL, vessel, k -> false).state();
            s.check(dried.clock().equals("day") && dried.at() == s.level.getDayTime(), "the shelf counts by " + dried.clock() + " and stands at " + dried.at());
            s.check(boiled.clock().equals("game") && boiled.at() == s.level.getGameTime(), "the vessel counts by " + boiled.clock() + " and stands at " + boiled.at());
            s.level.setDayTime(s.level.getDayTime() - BACK);
            look(often);
            s.check(time(often.get(TimeClock.DAY)) == byDay + LEAP, "a day set back counted " + (time(often.get(TimeClock.DAY)) - byDay - LEAP));
            s.level.setDayTime(s.level.getDayTime() + BACK - LEAP);
            s.ok("the day ran " + byDay + " of " + passed + " ticks");
        }
    }

    // ---- looking -----------------------------------------------------------------------------------------------------------

    /** The shelf sees the sky above it, and once it is walled in, none; and it knows water by its tag. */
    private static void sees(final Scene s) {
        final State open = Looks.fresh(s.level, s.at, SHELF, 1).orElseThrow();
        s.check(open.seen().get("sky") == 15 * Amount.ONE, "under the open sky it sees " + open.seen());
        s.bury(s.at);
        // the light goes with the next ticks
        s.later(20, () -> {
            final State walled = Looks.look(s.level, s.at, SHELF, open, k -> false).state();
            s.check(walled.seen().get("sky") == 0, "walled in it sees " + walled.seen());
            final Map<String, Long> top = Looks.readings(s.level, s.at.atY(s.level.getMaxBuildHeight()), SHELF);
            s.check(top.getOrDefault("sky", 0L) == 15 * Amount.ONE, "above the top of the world it sees " + top);
            s.check(Looks.readings(s.level, s.at.offset(1_000_000, 0, 0), SHELF).isEmpty(), "it sees a place that is not loaded");
            s.check(walled.seen().get("wet") == 0, "dry it sees " + walled.seen());
            s.level.setBlock(s.at, Blocks.WATER.defaultBlockState(), 3);
            s.check(Looks.readings(s.level, s.at, SHELF).get("wet") == Amount.ONE, "in water it sees " + Looks.readings(s.level, s.at, SHELF));
            s.ok("");
        });
    }

    /** Two pieces that wait while nobody is there: the one looked at in time goes on, the one left for longer has stood still. */
    private static void alone(final Scene s) {
        final Process<Yield<Item>> waits = HearthData.server().definitions().processes().get(id("trial_simmer")).process();
        s.check(waits.away() == 0, "the simmering does not wait");
        final State fresh = Hands.put(Looks.fresh(s.level, s.at, VESSEL, 1).orElseThrow(), 0, id("trial_simmer").toString(), waits);
        final int left = (int) (2 * Engine.LOOK) + 1;
        s.later((int) Engine.LOOK, () -> {
            final State half = Looks.look(s.level, s.at, VESSEL, fresh, k -> false).state();
            s.later(left - (int) Engine.LOOK, () -> {
                final State looked = Looks.look(s.level, s.at, VESSEL, half, k -> false).state();
                final State alone = Looks.look(s.level, s.at, VESSEL, fresh, k -> false).state();
                s.check(looked.alone() == 0 && looked.slots().getFirst().orElseThrow().dose("time") == left * Amount.ONE, "looked at in time it has come to " + looked);
                s.check(alone.alone() == left && alone.slots().getFirst().orElseThrow().dose("time") == 0, "left alone it has come to " + alone);
                s.ok("");
            });
        });
    }
}
