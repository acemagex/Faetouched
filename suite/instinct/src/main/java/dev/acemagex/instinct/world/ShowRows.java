package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Shot;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** The rows of the debug view (test switch only): a fight goes the same way watched and unwatched, and only whoever may looks on. */
final class ShowRows {
    /** Ticks of the fight that is compared, and the ticks of the server at whose multiples it begins: some of the game goes by the server's count. */
    private static final int FIGHT = 500;
    private static final int ROUND = 200;
    /** Ids that nothing else of a test server gets to. */
    private static final int IDS = 1_500_000_000;

    private final Rows rows;
    private final Minds minds;

    ShowRows(final Rows rows, final Minds minds) {
        this.rows = rows;
        this.minds = minds;
    }

    void into(final Map<String, Consumer<Rows.Script>> all) {
        all.put("show-same", this::same);
        all.put("show-may", this::may);
        all.put("show-way", this::way);
    }

    /** One fight of a pack, three times with the same chance: twice alone, to see that it can be the same, then watched with every layer on. */
    private void same(final Rows.Script s) {
        final List<List<String>> told = new ArrayList<>();
        final int[] looks = new int[1];
        s.run(() -> {
            s.plot.yard(26);
            looks[0] = minds.shows.looks;
        });
        round(s, false, told);
        round(s, false, told);
        s.run(() -> {
            Rows.check(minds.shows.looks == looks[0] && !minds.shows.watched(), () -> "nobody looks on, and it looked " + (minds.shows.looks - looks[0]) + " times");
            Rows.check(told.get(0).size() > 300, () -> "they did too little to tell: " + told.get(0).size() + " lines");
            Rows.check(told.get(0).stream().anyMatch(l -> l.contains("bite")), () -> "nobody ever bit");
            differ(told.get(0), told.get(1), "alone and alone again, so that this can tell nothing");
        });
        round(s, true, told);
        s.run(() -> {
            Rows.check(minds.shows.looks - looks[0] > FIGHT, () -> "it was looked at only " + (minds.shows.looks - looks[0]) + " times");
            differ(told.get(0), told.get(2), "unwatched and watched");
        });
    }

    /** One that finds its own way, into a dead end and out of it, three times: twice alone, then watched with every layer on. */
    private void way(final Rows.Script s) {
        final List<List<String>> told = new ArrayList<>();
        s.run(() -> {
            Rows.wall(s.plot, 26, 1, 7);
            for (int x = 1; x < 26; x++) {
                Rows.wall(s.plot, x, 1, 1);
                Rows.wall(s.plot, x, 7, 7);
            }
            Rows.wall(s.plot, 10, 2, 4);
            Rows.wall(s.plot, 14, 4, 6);
        });
        goes(s, false, told);
        goes(s, false, told);
        s.run(() -> differ(told.get(0), told.get(1), "alone and alone again, so that this can tell nothing"));
        goes(s, true, told);
        s.run(() -> differ(told.get(0), told.get(2), "unwatched and watched"));
    }

    private void goes(final Rows.Script s, final boolean watched, final List<List<String>> told) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final long[] clock = new long[1];
        final List<String> all = new ArrayList<>();
        final Set<String> seen = new TreeSet<>();
        final Finder.Seek[] look = new Finder.Seek[1];
        s.run(() -> {
            plot.alone();
            minds.finder.gone(plot.level); // what one round came to know of the land is news to the next
            plot.join("behind the wall", 35);
        }).after(65, () -> { }).when("the server's count to come round", ROUND + 5, () -> plot.level.getServer().getTickCount() % ROUND == 0, () -> {
            minds.finder.clock(() -> clock[0] += 300_000); // two turns in each tick, on any computer; were it asked once more in a turn, there would be only one
            mob[0] = Rows.walker(plot, 8.5, m -> known(m, 9));
        }).after(2, () -> {
            final ServerPlayer p = plot.players.get(0).player;
            if (watched) {
                may(p, true);
                minds.shows.ask(p, new ShowNet.Ask(Layer.ALL, true, List.of(mob[0].getId()), 0));
            }
            minds.call(mob[0], p);
        }).when("it to be there", 800, () -> {
            final Life life = rows.life(mob[0]);
            all.add(mob[0].position() + " " + mob[0].getYRot() + " " + life.going() + " " + life.looks + " " + minds.finder.waiting());
            if (watched) {
                sees(minds.shows.seen(plot.players.get(0).player.getUUID(), mob[0]), seen);
                look[0] = life.notes.look;
            } else Rows.check(life.notes == null, () -> "nobody looks on, and it takes notes");
            return "there".equals(life.mind().at());
        }, () -> {
            told.add(all);
            if (!watched) return;
            Rows.check(seen.equals(Set.of("places", "still looking", "a way", "ground", "best so far", "its way")), () -> "of all that is shown they saw only " + seen);
            LogUtils.getLogger().info("[instinct-test] cost of looking on at a way: {}", minds.shows.cost(plot.level.getServer().getTickCount()));
            minds.shows.ask(plot.players.get(0).player, new ShowNet.Ask(Layer.ALL, true, List.of(), 0));
        }).after(2, () -> {
            Rows.check(rows.life(mob[0]).notes == null, () -> "nobody looks on any more, and it still takes notes");
            Rows.check(!watched || look[0] != null && look[0].trace == null, () -> "nobody looks on any more, and what its last search noted is still kept");
            if (watched) may(plot.players.get(0).player, false);
            mob[0].discard();
            plot.mobs.clear();
            plot.players.get(0).leave();
            plot.players.clear();
        }).after(20, () -> { });
    }

    private static void sees(@Nullable final Shot is, final Set<String> seen) {
        if (is == null) return;
        if (is.search() != null) {
            if (is.search().at().at().length > 0) seen.add("places");
            if (is.search().why().equals("looking")) seen.add("still looking");
            if (is.search().why().equals("none")) seen.add("a way");
        }
        if (is.ground() != null && is.ground().stands().at().length > 20) seen.add("ground");
        if (is.route() == null) return;
        for (final Shot.Track t : is.route()) seen.add(t.kind() == Shot.GUESS ? "best so far" : t.kind() == Shot.OWN ? "its way" : "a way of the kind " + t.kind());
    }

    private static void differ(final List<String> one, final List<String> other, final String what) {
        for (int i = 0; i < Math.max(one.size(), other.size()); i++) {
            final String a = i < one.size() ? one.get(i) : "nothing";
            final String b = i < other.size() ? other.get(i) : "nothing";
            final int line = i;
            Rows.check(a.equals(b), () -> "the fight is another " + what + ", from line " + line + " of " + one.size() + ": '" + a + "' and '" + b + "'");
        }
    }

    private void round(final Rows.Script s, final boolean watched, final List<List<String>> told) {
        final Rows.Plot plot = s.plot;
        final Map<Mob, Path> logs = new LinkedHashMap<>();
        final int[] t = new int[1];
        s.run(() -> {
            minds.groups(false);
            minds.groups(true);
            plot.alone();
            plot.join("fought over", 24);
        }).after(65, () -> { }).when("the server's count to come round", ROUND + 5, () -> plot.level.getServer().getTickCount() % ROUND == 0, () -> {
            minds.packs.random.setSeed(11);
            plot.put(EntityType.POLAR_BEAR, plot.at(6), m -> known(m, 0));
            for (int i = 0; i < 4; i++) {
                final int n = i + 1;
                plot.put(EntityType.OCELOT, plot.at(8).add(0, 0, 2 * i - 3), m -> known(m, n));
            }
        }).after(2, () -> {
            for (final Mob m : plot.mobs) {
                try {
                    logs.put(m, rows.life(m).log());
                } catch (final IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            }
            Rows.check(Set.copyOf(logs.values()).size() == logs.size(), () -> "some of them write into one and the same log");
            if (watched) {
                final ServerPlayer p = plot.players.get(0).player;
                may(p, true);
                minds.shows.ask(p, new ShowNet.Ask(Layer.ALL, true, plot.mobs.stream().map(Mob::getId).toList(), 0));
                Rows.check(minds.shows.watched(), () -> "one who may looks on, and nobody does");
            }
        }).when("the fight to be over", FIGHT + 5, () -> {
            final ServerPlayer p = plot.players.get(0).player;
            p.invulnerableTime = 0;
            p.setHealth(p.getMaxHealth());
            t[0]++;
            // to and fro, so that places, parts and ways change
            if (t[0] % 120 == 0) p.teleportTo(plot.at(t[0] % 240 == 0 ? 24 : 12).x, p.getY(), plot.at(0).z);
            return t[0] >= FIGHT;
        }, () -> {
            final List<String> all = new ArrayList<>();
            for (final Map.Entry<Mob, Path> e : logs.entrySet()) {
                Rows.check(rows.life(e.getKey()).unlog("the round is over"), () -> "its log had ended by itself");
                try {
                    for (final String line : Files.readAllLines(e.getValue().resolve("log.txt"))) all.add((e.getKey().getId() - IDS) + ": " + line);
                } catch (final IOException ex) {
                    throw new UncheckedIOException(ex);
                }
                e.getKey().discard();
            }
            told.add(all);
            plot.mobs.clear();
            if (watched) LogUtils.getLogger().info("[instinct-test] cost of looking on: {}", minds.shows.cost(plot.level.getServer().getTickCount()));
            if (watched) may(plot.players.get(0).player, false);
            plot.players.get(0).leave();
            plot.players.clear();
        }).after(20, () -> { });
    }

    /** The same creature in every round, as far as chance and the game's counting go. */
    private static void known(final Mob m, final int n) {
        m.setId(IDS + n);
        m.setUUID(new UUID(77L + n << 32, n)); // the first digits differ: a log's folder is named by them
        m.getRandom().setSeed(1000 + n);
    }

    /** Makes them one who may give commands, or takes it from them. */
    private static void may(final ServerPlayer p, final boolean may) {
        if (may) p.server.getPlayerList().op(p.getGameProfile());
        else p.server.getPlayerList().deop(p.getGameProfile());
    }

    /** Who may not is refused at each ask and stopped once they no longer may; letting go, leaving and another world end it too. */
    private void may(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final int[] looks = new int[1];
        final Runnable ask = () -> minds.shows.ask(plot.players.get(0).player, new ShowNet.Ask(Layer.ALL, false, List.of(husk[0].getId()), 0));
        final Runnable still = () -> {
            Rows.check(!minds.shows.watched(), () -> "somebody still looks on");
            looks[0] = minds.shows.looks;
        };
        final Runnable none = () -> Rows.check(minds.shows.looks == looks[0], () -> "nobody looks on, and it looked " + (minds.shows.looks - looks[0]) + " times");
        final Runnable looked = () -> Rows.check(minds.shows.looks > looks[0], () -> "it is not looked at");
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 3);
            plot.join("looks on", 30);
        }).after(5, () -> {
            may(plot.players.get(0).player, false);
            ask.run();
            still.run();
        }).after(10, () -> {
            none.run();
            may(plot.players.get(0).player, true);
            ask.run();
        }).after(30, () -> {
            looked.run();
            Rows.check(rows.life(husk[0]).mind().readAt("prey") >= 0, () -> "it is not kept when it read what");
            may(plot.players.get(0).player, false);
        }).when("one who may no longer to be stopped", 21, () -> !minds.shows.watched(), still).after(10, () -> {
            none.run();
            Rows.check(rows.life(husk[0]).mind().readAt("prey") < 0, () -> "it is still kept when it read what");
            may(plot.players.get(0).player, true);
            ask.run();
        }).after(10, () -> {
            looked.run();
            minds.shows.ask(plot.players.get(0).player, new ShowNet.Ask(Layer.ALL, false, List.of(), 0));
            still.run();
            ask.run();
        }).after(5, () -> {
            looked.run();
            final var other = plot.level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            plot.players.get(0).player.teleportTo(other, 0, 130, 0, 0, 0);
        }).after(3, () -> {
            Rows.check(plot.players.get(0).player.level() != plot.level, () -> "they are still in the same world");
            still.run();
            plot.players.get(0).player.teleportTo(plot.level, plot.at(30).x, plot.at(30).y, plot.at(30).z, 0, 0);
        }).after(5, () -> {
            ask.run();
            Rows.check(minds.shows.watched(), () -> "back again, they cannot look on");
            may(plot.players.get(0).player, false);
            plot.players.get(0).leave();
            plot.players.clear();
            still.run();
        }).after(10, none);
    }
}
