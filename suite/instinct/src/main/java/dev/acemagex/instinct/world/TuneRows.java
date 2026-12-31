package dev.acemagex.instinct.world;

import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.tool.Stories;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;

/** The rows of the tuning (test switch only): who may, that a living creature goes on by the new number, and that a file gets that number and nothing else. */
final class TuneRows {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/husk.tree.json");
    private static final ResourceLocation WALKER = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/walker.body.json");
    private static final List<String> TICKS = List.of("way", "leap", "ticks");
    private static final List<String> SEES = List.of("numbers", "sees", "value");
    private static final List<String> MOST = List.of("states", "hunt.stuck", "most");

    private final Rows rows;
    private final Minds minds;

    TuneRows(final Rows rows, final Minds minds) {
        this.rows = rows;
        this.minds = minds;
    }

    void into(final Map<String, Consumer<Rows.Script>> all) {
        all.put("tune", this::tune);
        all.put("tune-save", this::save);
        all.put("tune-try", this::tries);
        all.put("tune-load", this::load);
    }

    /** Switched off, it is not entered although one is near; sent, it goes there all the same; and all back, it goes by itself again. */
    private void tries(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final Path[] log = new Path[1];
        final String kind = "minecraft:husk";
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 3);
            try {
                log[0] = rows.life(husk[0]).log();
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
            final ServerPlayer p = plot.join("tries", 12).player;
            ShowRows.may(p, true);
            minds.tuner.act(p, new TuneNet.Act(TuneNet.Act.SWITCH, kind, List.of("hunt"), 0));
            Rows.check(minds.trees.of(EntityType.HUSK).tree().off.equals(Set.of("hunt")), () -> "it is not switched off");
        }).after(40, () -> {
            Rows.check(rows.state(husk[0]).equals("rest"), () -> "it is in " + rows.state(husk[0]) + ", which is switched off");
            final ServerPlayer p = plot.players.get(0).player;
            minds.tuner.act(p, new TuneNet.Act(TuneNet.Act.DO, kind, List.of("hunt.reach"), husk[0].getId()));
        }).after(3, () -> {
            Rows.check(rows.state(husk[0]).equals("hunt.reach"), () -> "sent to stand before them, it is in " + rows.state(husk[0]));
            final ServerPlayer p = plot.players.get(0).player;
            minds.tuner.act(p, new TuneNet.Act(TuneNet.Act.DO, kind, List.of("rest"), husk[0].getId()));
        }).after(20, () -> {
            Rows.check(rows.state(husk[0]).equals("rest"), () -> "back at rest, it is in " + rows.state(husk[0]));
            minds.tuner.act(plot.players.get(0).player, new TuneNet.Act(TuneNet.Act.ALL_BACK, "", List.of(), 0));
        }).when("it to hunt by itself again", 100, () -> rows.state(husk[0]).startsWith("hunt"), () -> {
            Rows.check(rows.life(husk[0]).unlog("the row is over"), () -> "its log had ended by itself");
            final Stories.Again a = Stories.again(log[0].resolve("log.txt"), Integer.MAX_VALUE, List.of());
            Rows.check(a.told().size() >= 4, () -> "the log holds only " + a.told());
            Rows.check(a.same(), () -> "the log says " + a.told() + ", and plays again as " + a.got());
        });
    }

    private void turn(final ServerPlayer who, final List<String> place, final double to) {
        turn(who, FILE, place, to);
    }

    private void turn(final ServerPlayer who, final ResourceLocation file, final List<String> place, final double to) {
        minds.tuner.act(who, new TuneNet.Act(TuneNet.Act.TURN, file.toString(), place, to));
    }

    /** One stands farther off than it sees. Only an operator can have it see farther, and then it runs, with its mind as it was. What a script asks of a leap is the turned number too. */
    private void tune(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final Mob[] leaper = new Mob[1];
        final Path[] log = new Path[1];
        final int[] t = new int[1];
        s.run(() -> {
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "something is turned already");
            husk[0] = plot.put(EntityType.HUSK, 3);
            leaper[0] = plot.put(EntityType.CREEPER, 1);
            plot.join("tunes", 25.5);
        }).after(20, () -> {
            Rows.check(rows.state(husk[0]).equals("rest"), () -> "it hunts one it can't sense");
            try {
                log[0] = rows.life(husk[0]).log();
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
            t[0] = rows.life(husk[0]).mind().t();
            final ServerPlayer p = plot.players.get(0).player;
            ShowRows.may(p, false);
            turn(p, SEES, 23.5);
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "one who may not has turned a number");
            ShowRows.may(p, true);
            turn(p, SEES, -5);
            turn(p, MOST, 0);
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "a value was taken that no file may hold: " + minds.trees.changes().all());
        }).after(20, () -> {
            Rows.check(rows.state(husk[0]).equals("rest"), () -> "it hunts, and nothing was turned");
            turn(plot.players.get(0).player, SEES, 23.5);
            Rows.check(minds.trees.changes().all().size() == 1, () -> "the number was not taken");
            final double was = InstinctApi.crossing(leaper[0], "leap", "ticks", -1);
            turn(plot.players.get(0).player, WALKER, TICKS, 20);
            final double is = InstinctApi.crossing(leaper[0], "leap", "ticks", -1);
            Rows.check(was == 16 && is == 20, () -> "turned from 16 to 20, a script was told " + was + " and then " + is);
            Rows.check(InstinctApi.crossing(leaper[0], "leap", "gravity", 0.08) == 0.08 && InstinctApi.crossing(husk[0], "leap", "ticks", 7) == 7, () -> "a number that no file gives is not what the script said");
            turn(plot.players.get(0).player, WALKER, TICKS, 16);
            leaper[0].discard();
        }).when("it to sense them by the new number", 200, () -> rows.state(husk[0]).startsWith("hunt"), () -> {
            Rows.check(rows.life(husk[0]).mind().t() > t[0] + 20, () -> "its mind began anew: its clock is at " + rows.life(husk[0]).mind().t());
            minds.tuner.act(plot.players.get(0).player, new TuneNet.Act(TuneNet.Act.ALL_BACK, "", List.of(), 0));
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "it is not all back");
        }).after(10, () -> {
            Rows.check(rows.life(husk[0]).unlog("the row is over"), () -> "its log had ended by itself");
            final Stories.Again a = Stories.again(log[0].resolve("log.txt"), Integer.MAX_VALUE, List.of());
            Rows.check(a.told().size() >= 2, () -> "the log holds only " + a.told());
            Rows.check(a.same(), () -> "the log says " + a.told() + ", and plays again as " + a.got());
        });
    }

    /**
     * Files loaded anew while somebody has them before them. A group that nobody leads takes a number too; two that only
     * fit together stay turned; and one that can no longer be read holds up neither the load nor the server, and nothing of
     * it can be turned.
     */
    private void load(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final Map<ResourceLocation, String> now = new LinkedHashMap<>();
        final ResourceLocation pack = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/pack.group.json");
        final List<String> least = List.of("pause", "[1]");
        final List<String> most = List.of("pause", "[2]");
        s.run(() -> {
            were.putAll(minds.trees.files);
            now.putAll(were);
            now.put(pack, were.get(pack).replaceFirst("\"leads\": \"[^\"]*\",", ""));
            Rows.check(!now.equals(were), () -> "the group has no leader to take out");
            minds.trees.take(now);
            for (int i = 0; i < 2; i++) plot.put(EntityType.OCELOT, plot.at(4).add(0, 0, 2 * i), m -> { });
            plot.join("loads", 25);
        }).after(20, () -> {
            final ServerPlayer p = plot.players.get(0).player;
            ShowRows.may(p, true);
            minds.tuner.open(p, new TuneNet.Open("minecraft:ocelot"));
            turn(p, pack, least, 50);
            turn(p, pack, most, 100);
            turn(p, pack, least, 80);
            Rows.check(minds.trees.changes().all().size() == 2, () -> "its group's numbers were not taken: " + minds.trees.changes().all());
            minds.trees.take(now);
            Rows.check(minds.trees.changes().all().size() == 2, () -> "loaded again, only these are still turned: " + minds.trees.changes().all());
        }).after(3, () -> {
            turn(plot.players.get(0).player, SEES, 21);
            now.put(pack, "{");
            now.put(FILE, "{");
            final List<String> told = minds.trees.take(now);
            Rows.check(told.size() == 2, () -> "refused are not the two that can't be read, but " + told);
        }).after(3, () -> {
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "turned, in a file that can't be read: " + minds.trees.changes().all());
            turn(plot.players.get(0).player, SEES, 21);
            turn(plot.players.get(0).player, pack, most, 100);
            Rows.check(minds.trees.changes().all().isEmpty(), () -> "a number of a refused file was taken");
            Rows.check(minds.trees.of(EntityType.HUSK).text().equals(were.get(FILE)), () -> "its file is refused, and it goes on by a number that was only tried");
            for (final EntityType<?> t : List.of(EntityType.OCELOT, EntityType.HUSK)) Rows.check(!minds.tuner.desk(minds.trees.of(t)).dials().isEmpty(), () -> "nothing is shown of " + t);
        });
        s.when("", 1, () -> true, () -> {
            minds.trees.tune(Changes.NONE);
            minds.trees.take(were);
        });
    }

    /** Saved into a data pack of the world: the number, and no other letter; not into a copy that the game doesn't read, nor into a file that somebody changed meanwhile. */
    private void save(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final Path[] at = new Path[1];
        final Map<ResourceLocation, String> packs = minds.trees.packs;
        s.run(() -> {
            were.putAll(minds.trees.files);
            plot.join("saves", 25);
        }).after(5, () -> {
            final ServerPlayer p = plot.players.get(0).player;
            ShowRows.may(p, true);
            at[0] = plot.level.getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve("instinct_tune_row/data/" + FILE.getNamespace()).resolve(FILE.getPath());
            final Runnable all = () -> minds.tuner.act(p, new TuneNet.Act(TuneNet.Act.SAVE, "", List.of(), 0));
            try {
                Files.createDirectories(at[0].getParent());
                final String text = were.get(FILE).replace("\n", "\r\n"); // as an editor on Windows leaves it
                Files.writeString(at[0], text);
                turn(p, SEES, 23.5);
                all.run();
                Rows.check(Files.readString(at[0]).equals(text), () -> "it wrote into a copy that the game did not read");
                minds.trees.packs = Map.of(FILE, "file/instinct_tune_row"); // as if it had
                Files.writeString(at[0], text + " ");
                all.run();
                Rows.check(Files.readString(at[0]).equals(text + " "), () -> "it wrote over a file that is not the one it read");
                Rows.check(minds.trees.changes().all().size() == 1, () -> "it is taken for saved, and is not");
                Files.writeString(at[0], text);
                all.run();
                final String now = Files.readString(at[0]);
                Rows.check(now.equals(Json.put(text, SEES, 23.5)) && !now.equals(text), () -> "the file is not as it was but for the number");
                Rows.check(now.length() == text.length() + 2, () -> "more than the number is another");
                Rows.check(minds.trees.changes().all().isEmpty(), () -> "it is saved, and still counts as turned");
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
            final Dial sees = minds.tuner.desk(minds.trees.of(EntityType.HUSK)).dials().stream().filter(d -> d.place().equals(SEES)).findFirst().orElseThrow();
            Rows.check(sees.value() == 23.5, () -> "saved, its own value is " + sees.value());
        });
        s.when("", 1, () -> true, () -> {
            minds.trees.packs = packs;
            minds.trees.tune(Changes.NONE);
            minds.trees.take(were);
            try {
                if (at[0] != null) Files.deleteIfExists(at[0]);
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
    }
}
