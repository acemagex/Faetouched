package dev.acemagex.instinct.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.tool.Stories;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * The server rows, {@code /instinct test <name>} (test switch only): each lays ground of its own in chunks it keeps loaded,
 * puts test creatures and stand-in players on it, and logs {@code [instinct-test] <name> ok} or {@code FAIL <why>}. A row is
 * a script of stages over server ticks.
 */
final class Rows {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int Y = 200;
    private static final int LONG = 40;
    private static final int WIDE = 9;
    /** Ticks between a row letting its ground go and its verdict: a server stopping with chunks still being made may hang. */
    private static final int SETTLE = 60;

    private final Minds minds;
    private final Map<String, Consumer<Script>> rows = new LinkedHashMap<>();
    private final List<Script> running = new ArrayList<>();
    private int slot;

    Rows(final Minds minds) {
        this.minds = minds;
        rows.put("hunt", this::hunt);
        rows.put("sense", this::sense);
        rows.put("own-goals", this::ownGoals);
        rows.put("told", this::told);
        rows.put("unload", this::unload);
        rows.put("files", this::files);
        rows.put("fault", this::fault);
        rows.put("ride", this::ride);
        rows.put("far", this::far);
        rows.put("log", this::log);
        rows.put("death", this::death);
        rows.put("cost", this::cost);
    }

    void register(final IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2))
                .then(Commands.literal("test").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    final String name = StringArgumentType.getString(c, "name");
                    if (!rows.containsKey(name)) {
                        LOG.info("[instinct-test] {} FAIL there is no such row", name);
                        return 0;
                    }
                    final Script s = new Script(name, new Plot(c.getSource().getServer().overworld()));
                    s.when("the plot's chunks to tick entities", 400, s.plot::ticking, () -> { });
                    rows.get(name).accept(s);
                    running.add(s);
                    return 1;
                })))));
        game.addListener(ServerTickEvent.Post.class, e -> {
            for (final Script s : List.copyOf(running)) if (s.tick()) running.remove(s);
        });
        game.addListener(ServerStoppingEvent.class, e -> running.clear());
    }

    // ---- a row as a script ----

    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    private static void check(final boolean right, final Supplier<String> why) {
        if (!right) throw new Failed(why.get());
    }

    private record Stage(String what, int timeout, BooleanSupplier until, Runnable then) {
    }

    private static final class Script {
        final String row;
        final Plot plot;
        final Deque<Stage> stages = new ArrayDeque<>();
        int waited;
        String verdict;
        int settling;

        Script(final String row, final Plot plot) {
            this.row = row;
            this.plot = plot;
        }

        Script run(final Runnable what) {
            return when("", 1, () -> true, what);
        }

        Script after(final int ticks, final Runnable what) {
            final int[] n = {0};
            return when("", ticks + 5, () -> n[0]++ >= ticks, what);
        }

        Script when(final String what, final int timeout, final BooleanSupplier until, final Runnable then) {
            stages.add(new Stage(what, timeout, until, then));
            return this;
        }

        boolean tick() {
            for (final StandIn p : plot.players) p.tick();
            if (verdict == null) {
                play();
                return false;
            }
            if (++settling < SETTLE) return false;
            LOG.info("[instinct-test] {} {}", row, verdict.isEmpty() ? "ok" : "FAIL " + verdict);
            return true;
        }

        private void play() {
            try {
                while (!stages.isEmpty()) {
                    final Stage s = stages.peek();
                    if (!s.until().getAsBoolean()) {
                        if (++waited > s.timeout()) throw new Failed("waited " + s.timeout() + " ticks for " + s.what() + "; " + plot.say());
                        return;
                    }
                    stages.poll();
                    waited = 0;
                    s.then().run();
                }
                verdict = "";
            } catch (final Failed f) {
                verdict = f.getMessage();
            } catch (final RuntimeException ex) {
                LOG.error("Instinct: row {} threw", row, ex);
                verdict = "threw " + ex;
            }
            plot.clear();
        }
    }

    /** A strip of stone in the air, its chunks kept loaded, and who stands on it. */
    private final class Plot {
        final ServerLevel level;
        final BlockPos origin;
        final List<ChunkPos> chunks = new ArrayList<>();
        final List<StandIn> players = new ArrayList<>();
        final List<Mob> mobs = new ArrayList<>();

        Plot(final ServerLevel level) {
            this.level = level;
            final int cx = (level.getSharedSpawnPos().getX() >> 4) + 60;
            final int cz = (level.getSharedSpawnPos().getZ() >> 4) - 60 - 12 * slot++;
            origin = new BlockPos(cx * 16, Y, cz * 16);
            for (int x = cx - 1; x <= cx + (LONG >> 4) + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) chunks.add(new ChunkPos(x, z));
            force(true);
            for (final ChunkPos c : chunks) level.getChunk(c.x, c.z);
            fill(0, LONG - 1, 0, 0, Blocks.STONE);
        }

        void fill(final int fromX, final int toX, final int fromY, final int toY, final Block with) {
            for (final BlockPos p : BlockPos.betweenClosed(origin.offset(fromX, fromY, 0), origin.offset(toX, toY, WIDE - 1))) level.setBlock(p, with.defaultBlockState(), 2);
        }

        void force(final boolean on) {
            for (final ChunkPos c : chunks) level.setChunkForced(c.x, c.z, on);
        }

        boolean ticking() {
            return chunks.stream().allMatch(c -> level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(), Y, c.getMiddleBlockZ())));
        }

        boolean anyLoaded() {
            return chunks.stream().anyMatch(c -> level.getChunkSource().hasChunk(c.x, c.z));
        }

        Vec3 at(final double x) {
            return new Vec3(origin.getX() + x, Y + 1, origin.getZ() + WIDE / 2.0);
        }

        <T extends Mob> T put(final EntityType<T> type, final double x) {
            final T mob = type.create(level);
            final Vec3 at = at(x);
            mob.moveTo(at.x, at.y, at.z, -90, 0); // looks along the strip
            mob.setYBodyRot(-90);
            mob.setYHeadRot(-90);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            mobs.add(mob);
            return mob;
        }

        StandIn join(final String name, final double x) {
            final Vec3 at = at(x);
            final StandIn p = StandIn.join(level, name, at.x, at.y, at.z);
            players.add(p);
            return p;
        }

        String say() {
            final StringBuilder s = new StringBuilder();
            for (final Mob m : mobs) {
                final Life l = minds.of(m);
                s.append(m.getType().toShortString()).append(" at ").append(m.position().subtract(at(0))).append(" ").append(l == null ? "with no mind" : l.info()).append("; ");
                if (s.length() > 1500) break;
            }
            for (final StandIn p : players) s.append("player at ").append(p.player.position().subtract(at(0)));
            return s.toString();
        }

        void clear() {
            for (final StandIn p : players) p.leave();
            players.clear();
            for (final Mob m : mobs) if (level.getEntity(m.getUUID()) instanceof Entity e) e.discard();
            force(false);
        }
    }

    private Life life(final Mob mob) {
        final Life l = minds.of(mob);
        if (l == null) throw new Failed(mob.getType().toShortString() + " has no mind");
        return l;
    }

    private String state(final Mob mob) {
        return String.valueOf(life(mob).mind().at());
    }

    // ---- the rows ----

    /** It senses a player, runs to them at its pace, stands before them, and rests once they are gone. */
    private void hunt(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final double[] ran = new double[2];
        final StandIn[] player = new StandIn[1];
        s.run(() -> husk[0] = plot.put(EntityType.HUSK, 3)).after(20, () -> {
            check(state(husk[0]).equals("rest"), () -> "it begins in " + state(husk[0]));
            player[0] = plot.join("hunted", husk[0].getX() - plot.at(0).x + 19);
        }).when("it to run", 40, () -> state(husk[0]).equals("hunt.chase"), () -> { }).after(20, () -> ran[0] = husk[0].getX()).after(40, () -> {
            ran[1] = (husk[0].getX() - ran[0]) / 40;
            check(ran[1] > 0.18 && ran[1] < 0.22, () -> "it runs " + ran[1] + " blocks a tick, not 0.2; " + plot.say());
        }).when("it to reach them", 200, () -> state(husk[0]).equals("hunt.reach"), () -> check(husk[0].distanceTo(player[0].player) < 3.2, () -> "it is still " + husk[0].distanceTo(player[0].player) + " blocks away")).after(40, () -> {
            check(state(husk[0]).equals("hunt.reach") && life(husk[0]).speed < 0.01, () -> "it does not stand still before them: " + plot.say());
            check(player[0].player.getHealth() == player[0].player.getMaxHealth(), () -> "it hurt them, which no task of its tree does");
            check(Senses.off(husk[0], player[0].player.position()) < 5, () -> "it does not face them");
            final Vec3 to = plot.at(2);
            player[0].player.teleportTo(to.x, to.y, to.z);
        }).when("it to follow", 60, () -> state(husk[0]).equals("hunt.chase"), () -> { }).when("it to reach them again", 400, () -> state(husk[0]).equals("hunt.reach"), () -> {
            check(life(husk[0]).mind().memory().get("reached").equals(2.0), () -> "it reached them twice, and remembers " + life(husk[0]).mind().memory());
            player[0].leave();
        }).when("it to rest", 20, () -> state(husk[0]).equals("rest"), () -> { });
    }

    /** One who crouches is sensed from less far, behind it from nearer still; nobody in creative is. */
    private void sense(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 16);
            p[0] = plot.join("crouches", 3);
            p[0].player.setShiftKeyDown(true);
        }).after(5, () -> {
            // held where it is, so that the distances and what lies behind it are known
            place(plot, husk[0], 16);
            look(plot, p[0], 11);
        }).after(6, () -> {
            check(p[0].player.isCrouching(), () -> "the stand-in does not crouch");
            check(!husk[0].getType().equals(EntityType.HUSK) || state(husk[0]).equals("rest"), () -> "it sensed one who crouches 5 blocks behind it");
            place(plot, husk[0], 16);
            look(plot, p[0], 26);
        }).after(6, () -> {
            check(state(husk[0]).equals("rest"), () -> "it sensed one who crouches 10 blocks before it");
            place(plot, husk[0], 16);
            look(plot, p[0], 22);
        }).when("it to sense one who crouches 6 blocks before it", 6, () -> state(husk[0]).startsWith("hunt"), () -> {
            look(plot, p[0], 30);
        }).after(6, () -> {
            check(state(husk[0]).startsWith("hunt"), () -> "it lost one it had, 14 blocks away and crouching");
            p[0].player.setGameMode(GameType.CREATIVE);
        }).when("it to let one in creative be", 8, () -> state(husk[0]).equals("rest"), () -> {
            p[0].player.setGameMode(GameType.SURVIVAL);
            p[0].player.setShiftKeyDown(false);
        }).when("it to sense one who stands", 12, () -> state(husk[0]).startsWith("hunt"), () -> { });
    }

    private static void place(final Plot plot, final Mob mob, final double x) {
        final Vec3 at = plot.at(x);
        mob.getNavigation().stop();
        mob.moveTo(at.x, at.y, at.z, -90, 0);
        mob.setYBodyRot(-90);
    }

    private static void look(final Plot plot, final StandIn p, final double x) {
        final Vec3 at = plot.at(x);
        p.player.teleportTo(at.x, at.y, at.z);
    }

    /** None of its own goals runs, and one that thinks with the game's Brain is left alone. */
    private void ownGoals(final Script s) {
        final Plot plot = s.plot;
        final Mob[] m = new Mob[3];
        s.run(() -> {
            m[0] = plot.put(EntityType.HUSK, 4);
            m[1] = plot.put(EntityType.VILLAGER, 9); // which a husk of the game's hunts
            m[2] = plot.put(EntityType.ZOMBIE, 30); // the control, without a tree
        }).after(60, () -> {
            check(m[0].getTarget() == null, () -> "it has a target of its own");
            final List<String> goals = new ArrayList<>();
            for (final var g : m[0].goalSelector.getAvailableGoals()) if (g.isRunning()) goals.add(g.getGoal().getClass().getSimpleName());
            for (final var g : m[0].targetSelector.getAvailableGoals()) if (g.isRunning()) goals.add(g.getGoal().getClass().getSimpleName());
            check(goals.equals(List.of("MindGoal", "Hush")), () -> "these goals run: " + goals);
            check(m[0].goalSelector.getAvailableGoals().size() > 3, () -> "its own goals are gone, not only still");
            check(minds.of(m[1]) == null, () -> "a tree drives one that thinks with the game's Brain");
            check(minds.of(m[2]) == null, () -> "one without a tree has a mind");
        });
    }

    /** What commands tell it; what holds is kept true and let go again. */
    private void told(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(5, () -> {
            cow[0].setHealth(4);
            minds.tell(cow[0], "guard", true);
        }).when("it to guard", 25, () -> state(cow[0]).equals("guarded"), () -> { }).after(2, () -> {
            check(!cow[0].hurt(plot.level.damageSources().cactus(), 2), () -> "it was hurt while nothing can");
        }).after(40, () -> {
            check(cow[0].getHealth() > 7, () -> "it did not heal: " + cow[0].getHealth());
            minds.tell(cow[0], "guard", false);
        }).when("it to be calm", 25, () -> state(cow[0]).equals("calm"), () -> { }).after(2, () -> {
            final float was = cow[0].getHealth();
            check(cow[0].hurt(plot.level.damageSources().cactus(), 2) && cow[0].getHealth() < was, () -> "nothing hurts it any more");
            check(life(cow[0]).sinceHurt() <= 1, () -> "it does not know it was hurt");
        });
    }

    /** Its land unloads and comes back: the same state, memory, rest, words and home. */
    private void unload(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final Mind.Saved[] was = new Mind.Saved[1];
        final Vec3[] home = new Vec3[1];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(20, () -> minds.tell(cow[0], "stand", true)).when("it to stand", 25, () -> state(cow[0]).equals("stood"), () -> minds.tell(cow[0], "stand", false))
                .when("it to be calm", 25, () -> state(cow[0]).equals("calm"), () -> { }).after(3, () -> {
            minds.tell(cow[0], "stand", true); // and it rests, so it stays calm though it is told
            was[0] = life(cow[0]).save();
            home[0] = life(cow[0]).kept.home;
            check(was[0].rests().containsKey("stood"), () -> "it rests from nothing: " + was[0]);
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> { }).after(60, () -> {
            check(cow[0].isRemoved(), () -> "it was never removed");
            plot.force(true);
        }).when("it to come back", 400, () -> plot.ticking() && plot.level.getEntity(cow[0].getUUID()) != null, () -> { }).after(15, () -> {
            final Mob back = (Mob) plot.level.getEntity(cow[0].getUUID());
            check(back != cow[0], () -> "it was only out of sight");
            final Life l = life(back);
            final Mind.Saved now = l.save();
            check(now.at().equals("calm") && now.memory().equals(was[0].memory()) && now.seed() == was[0].seed(), () -> "it came back as " + now + ", and was " + was[0]);
            final int rest = now.rests().getOrDefault("stood", 0);
            check(rest < was[0].rests().get("stood") && rest > was[0].rests().get("stood") - 200, () -> "it rests " + rest + ", and was to rest " + was[0].rests());
            check(home[0].equals(l.kept.home), () -> "its home is " + l.kept.home + ", and was " + home[0]);
            check(l.kept.told.contains("stand"), () -> "it forgot what it was told");
            check(l.mind().recent().get(0).contains("it was loaded"), () -> "it was not loaded: " + l.mind().recent());
        });
    }

    /** Files loaded anew: changed ones are taken up by those that live, refused ones leave them as they are, gone ones let them go. */
    private void files(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/cow.tree.json");
        s.run(() -> {
            were.putAll(minds.trees.files);
            cow[0] = plot.put(EntityType.COW, 9);
            minds.tell(cow[0], "stand", true);
        }).when("it to stand", 25, () -> state(cow[0]).equals("stood"), () -> {
            check(minds.trees.take(with(were, file, were.get(file).replace("\"Stands.\"", "\"Stands, edited.\""))).isEmpty(), () -> "the edited file is refused");
        }).after(2, () -> {
            check(life(cow[0]).mind().tree().states.get("stood").says.equals("Stands, edited."), () -> "it goes on by the old file");
            check(state(cow[0]).equals("stood") && life(cow[0]).mind().memory().get("stood").equals(2.0), () -> "it lost its state or memory: " + life(cow[0]).info());
            final List<String> told = minds.trees.take(with(were, file, were.get(file).replace("\"not stand\"", "\"not standing\"")));
            check(told.size() == 1 && told.get(0).contains("standing"), () -> "the faulty file was taken: " + told);
        }).after(2, () -> {
            check(life(cow[0]).mind().tree().states.get("stood").says.equals("Stands, edited."), () -> "a refused file changed it");
            final Map<ResourceLocation, String> none = new LinkedHashMap<>(were);
            none.remove(file);
            minds.trees.take(none);
        }).after(2, () -> {
            check(minds.of(cow[0]) == null, () -> "its file is gone, and it still has a mind");
            check(cow[0].goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal().getClass().getSimpleName().equals("MindGoal")), () -> "the mind's goal is left behind");
        }).when("its own goals to run again", 1200, () -> cow[0].goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning()), () -> {
            minds.trees.take(were);
        }).after(2, () -> check(state(cow[0]).equals("stood"), () -> "its file is back, and it is in " + state(cow[0])));
        s.when("", 1, () -> true, () -> minds.trees.take(were));
    }

    private static Map<ResourceLocation, String> with(final Map<ResourceLocation, String> files, final ResourceLocation file, final String text) {
        final Map<ResourceLocation, String> out = new LinkedHashMap<>(files);
        out.put(file, text);
        return out;
    }

    /** A task that throws: twice it begins again, at the third it stands still, and new files wake it. */
    private void fault(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/cow.tree.json");
        s.run(() -> {
            were.putAll(minds.trees.files);
            cow[0] = plot.put(EntityType.COW, 9);
            minds.tell(cow[0], "break", true);
        }).when("it to stand still", 80, () -> life(cow[0]).stands(), () -> {
            check(life(cow[0]).faults() == 3, () -> "it stood after " + life(cow[0]).faults() + " faults");
            minds.tell(cow[0], "break", false);
        }).after(20, () -> {
            check(life(cow[0]).speed < 0.01, () -> "it stands still and moves");
            minds.trees.take(with(were, file, were.get(file).replace("\"Walks about.\"", "\"Walks about, edited.\"")));
        }).after(2, () -> {
            check(!life(cow[0]).stands() && state(cow[0]).equals("calm"), () -> "new files did not wake it: " + life(cow[0]).info());
            minds.trees.take(were);
        });
    }

    /** Nothing rides it, and it boards no boat: the game would take its flags. */
    private void ride(final Script s) {
        final Plot plot = s.plot;
        s.run(() -> {
            final Mob husk = plot.put(EntityType.HUSK, 9);
            final Mob rider = plot.put(EntityType.ZOMBIE, 12);
            check(!rider.startRiding(husk, true), () -> "a mob rides it");
            final var boat = EntityType.BOAT.create(plot.level);
            boat.moveTo(plot.at(15));
            plot.level.addFreshEntity(boat);
            check(!husk.startRiding(boat, true), () -> "it boards a boat");
            check(rider.startRiding(boat, true), () -> "nothing boards a boat"); // the control
            boat.discard();
        });
    }

    /** With no player near it thinks every tenth tick, and its times still hold; with one, every tick. */
    private void far(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final int[] was = new int[2];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(30, () -> {
            was[0] = life(cow[0]).thoughts;
            was[1] = life(cow[0]).mind().t();
        }).after(100, () -> {
            final int n = life(cow[0]).thoughts - was[0];
            final int t = life(cow[0]).mind().t() - was[1];
            check(n >= 9 && n <= 12, () -> "far from everybody it thought " + n + " times in 100 ticks");
            check(t >= 90 && t <= 110, () -> "its clock went " + t + " ticks in 100");
            plot.join("near", 14);
        }).after(20, () -> was[0] = life(cow[0]).thoughts).after(50, () -> {
            final int n = life(cow[0]).thoughts - was[0];
            check(n >= 50, () -> "with a player near it thought " + n + " times in 50 ticks");
        });
    }

    /** The log of a hunt plays again, without the game, to the same changes. */
    private void log(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final Path[] folder = new Path[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 3);
            p[0] = plot.join("logged", 15);
        }).when("it to run", 60, () -> state(husk[0]).equals("hunt.chase"), () -> {
            try {
                folder[0] = life(husk[0]).log();
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }).when("it to reach them", 200, () -> state(husk[0]).equals("hunt.reach"), () -> p[0].leave()).after(30, () -> {
            check(life(husk[0]).unlog("the row is over"), () -> "its log had ended by itself");
            final Stories.Again a = Stories.again(folder[0].resolve("log.txt"), Integer.MAX_VALUE, List.of());
            check(a.same(), () -> "the log says " + a.told() + ", and plays again as " + a.got());
            check(a.told().size() >= 3 && a.told().get(0).contains("hunt.chase because it was loaded"), () -> "the log holds only " + a.told());
        });
    }

    /** Dead, it does nothing more. */
    private void death(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 3);
            plot.join("mourned", 15);
        }).when("it to run", 60, () -> state(husk[0]).equals("hunt.chase"), () -> {
            final Life l = life(husk[0]);
            husk[0].kill();
            check(l.mind().at() == null && l.mind().tasks().isEmpty() && l.mind().holds().isEmpty(), () -> "dead, it is in " + l.mind().at());
            check(husk[0].getNavigation().isDone(), () -> "dead, it still has a way to go");
        });
    }

    /** What forty hunters take of the server's time. The bound is a boss's budget each: the design asks a tenth of it. */
    private void cost(final Script s) {
        final Plot plot = s.plot;
        s.run(() -> {
            for (int i = 0; i < 40; i++) plot.put(EntityType.HUSK, 2 + i % 10);
            plot.join("crowded", 20);
        }).after(60, Cost::reset).after(199, () -> {
            final Cost.Report r = Cost.report();
            LOG.info("[instinct-test] cost of 40 that hunt: {}", r.say());
            check(r.creatures() > 39 && r.creatures() < 41, () -> "it counted " + r.creatures() + " creatures");
            check(r.each() < 300, () -> "each takes " + r.each() + " microseconds of a tick");
        });
    }
}
