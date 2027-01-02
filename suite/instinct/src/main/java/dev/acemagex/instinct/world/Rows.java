package dev.acemagex.instinct.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.tool.Stories;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Journey;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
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
    private static final int SPARED = 65; // ticks: the game lets nothing hurt a player for the first 60 after they join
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
        rows.put("tiny", this::tiny);
        rows.put("own-goals", this::ownGoals);
        rows.put("told", this::told);
        rows.put("unload", this::unload);
        rows.put("files", this::files);
        rows.put("fault", this::fault);
        rows.put("ride", this::ride);
        rows.put("far", this::far);
        rows.put("log", this::log);
        rows.put("death", this::death);
        rows.put("no-way", this::noWay);
        rows.put("back", this::back);
        rows.put("fell", this::fell);
        rows.put("baby", this::baby);
        rows.put("fresh", this::fresh);
        rows.put("world", this::world);
        rows.put("carried", this::carried);
        rows.put("stroll", this::stroll);
        rows.put("called", this::called);
        rows.put("straight", this::straight);
        rows.put("fire", this::fire);
        rows.put("ahead", this::ahead);
        rows.put("box", this::box);
        rows.put("clip", this::clip);
        rows.put("own", this::own);
        rows.put("area", this::area);
        rows.put("land", this::land);
        rows.put("edge", this::edge);
        rows.put("cross", this::cross);
        rows.put("cross-not", this::crossNot);
        rows.put("cross-halt", this::crossHalt);
        rows.put("cross-late", this::crossLate);
        rows.put("cross-while", this::crossWhile);
        rows.put("cross-ahead", this::crossAhead);
        rows.put("cross-round", this::crossRound);
        rows.put("cross-above", this::crossAbove);
        rows.put("closing", this::closing);
        rows.put("chase", this::chase);
        rows.put("hit", this::hit);
        rows.put("bite-pond", this::bitePond);
        rows.put("bite-room", this::biteRoom);
        rows.put("hit-not", this::hitNot);
        rows.put("crowd", this::crowd);
        rows.put("pack-first", this::packFirst);
        rows.put("pack", this::pack);
        rows.put("pack-edge", this::packEdge);
        rows.put("pack-still", this::packStill);
        rows.put("way-asked", this::wayAsked);
        rows.put("way-own", this::wayOwn);
        rows.put("way-start", this::wayStart);
        rows.put("way-none", this::wayNone);
        rows.put("way-led", this::wayLed);
        rows.put("way-said", this::waySaid);
        rows.put("way-area", this::wayArea);
        rows.put("way-floor", this::wayFloor);
        rows.put("way-flies", this::wayFlies);
        rows.put("way-flies-area", this::wayFliesArea);
        rows.put("fly-cost", this::flyCost);
        rows.put("spot", this::spot);
        rows.put("spot-cost", this::spotCost);
        rows.put("find", this::find);
        rows.put("leads", this::leads);
        rows.put("way-moves", this::wayMoves);
        rows.put("way-water", this::wayWater);
        rows.put("way-dives", this::wayDives);
        rows.put("way-jumps", this::wayJumps);
        rows.put("way-moves-not", this::wayMovesNot);
        rows.put("pack-lost", this::packLost);
        rows.put("pack-beside", this::packBeside);
        rows.put("pack-alone", this::packAlone);
        rows.put("pack-meet", this::packMeet);
        rows.put("pack-many", this::packMany);
        rows.put("summon", this::summon);
        rows.put("summon-not", this::summonNot);
        rows.put("summon-most", this::summonMost);
        rows.put("summon-unseen", this::summonUnseen);
        rows.put("summon-watched", this::summonWatched);
        rows.put("summon-far", this::summonFar);
        rows.put("summon-rises", this::summonRises);
        rows.put("summon-leaves", this::summonLeaves);
        rows.put("summon-off", this::summonOff);
        rows.put("summon-unload", this::summonUnload);
        rows.put("grip-not", this::gripNot);
        rows.put("grip", this::grip);
        rows.put("grip-ends", this::gripEnds);
        rows.put("grip-leaves", this::gripLeaves);
        rows.put("throw", this::flung);
        rows.put("throw-aslant", this::flungAslant);
        rows.put("cost", this::cost);
        new ShowRows(this, minds).into(rows);
        new TuneRows(this, minds).into(rows);
        new GuardRows(this, minds).into(rows);
        new SwimRows(this, minds).into(rows);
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

    static void check(final boolean right, final Supplier<String> why) {
        if (!right) throw new Failed(why.get());
    }

    private record Stage(String what, int timeout, BooleanSupplier until, Runnable then) {
    }

    static final class Script {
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
    final class Plot {
        final ServerLevel level;
        final BlockPos origin;
        final List<ChunkPos> chunks = new ArrayList<>();
        final List<StandIn> players = new ArrayList<>();
        final List<Mob> mobs = new ArrayList<>();
        /** Creatures hunt each for itself until it is over. */
        private boolean apart;
        /** The game spawns nobody until it is over. */
        private boolean alone;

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

        /** Room to every side: the strip widened by 11 blocks on both. */
        void yard(final int toX) {
            for (final BlockPos p : BlockPos.betweenClosed(origin.offset(0, 0, -11), origin.offset(toX, 0, WIDE + 10))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            for (final BlockPos p : BlockPos.betweenClosed(origin.offset(toX + 1, 0, -11), origin.offset(LONG - 1, 0, WIDE + 10))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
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
            return put(type, at(x), m -> { });
        }

        <T extends Mob> T put(final EntityType<T> type, final double x, final Consumer<T> first) {
            return put(type, at(x), first);
        }

        <T extends Mob> T put(final EntityType<T> type, final Vec3 at, final Consumer<T> first) {
            final T mob = type.create(level);
            first.accept(mob);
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
            for (final Mob m : mobs) {
                final Guarded g = Guardians.of(level).by(m.getUUID());
                if (g != null) minds.lock.free(level, g, "its row is over");
                if (level.getEntity(m.getUUID()) instanceof Entity e) e.discard();
            }
            force(false);
            if (apart) minds.groups(true);
            if (alone) spawns(true);
            minds.finder.clock(null);
            Settings.back();
        }

        void apart() {
            apart = true;
            minds.groups(false);
        }

        /**
         * Nobody else is in the world, for a row that plays the same twice: the cows that the game spawns walk about by a tree of the
         * test pack, however far off, and all creatures share so many looks for a way in a tick.
         */
        void alone() {
            alone = true;
            spawns(false);
            final List<Entity> others = new ArrayList<>();
            for (final Entity e : level.getAllEntities()) if (e instanceof Mob m && !mobs.contains(m)) others.add(e);
            if (!others.isEmpty()) LOG.info("[instinct-test] sent away: {}", others.stream().map(e -> e.getType().toShortString() + (minds.of((Mob) e) == null ? "" : " with a mind") + " at " + e.blockPosition().toShortString() + ", " + e.tickCount + " ticks old").toList());
            others.forEach(Entity::discard);
        }

        private void spawns(final boolean on) {
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(on, level.getServer());
        }
    }

    Life life(final Mob mob) {
        final Life l = minds.of(mob);
        if (l == null) throw new Failed(mob.getType().toShortString() + " has no mind");
        return l;
    }

    String state(final Mob mob) {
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
            look(plot, player[0], 2); // behind it now, in the middle of its run
        }).when("it to turn and reach them", 200, () -> state(husk[0]).equals("hunt.reach"), () -> check(husk[0].distanceTo(player[0].player) < 3.2, () -> "it is still " + husk[0].distanceTo(player[0].player) + " blocks away")).after(40, () -> {
            check(state(husk[0]).equals("hunt.reach") && life(husk[0]).speed < 0.01, () -> "it does not stand still before them: " + plot.say());
            check(player[0].player.getHealth() == player[0].player.getMaxHealth(), () -> "it hurt them, which no task of its tree does");
            // to its side, near enough that it only turns
            player[0].player.teleportTo(husk[0].getX(), husk[0].getY(), husk[0].getZ() + (husk[0].getZ() > plot.at(0).z ? -2.5 : 2.5));
            check(Senses.off(husk[0], player[0].player.position()) > 45, () -> "it faces their new place already");
        }).after(20, () -> {
            check(state(husk[0]).equals("hunt.reach") && Senses.off(husk[0], player[0].player.position()) < 5, () -> "it does not turn to them: " + Senses.off(husk[0], player[0].player.position()) + " degrees off; " + plot.say());
            look(plot, player[0], 20);
        }).when("it to follow", 60, () -> state(husk[0]).equals("hunt.chase"), () -> { }).when("it to reach them again", 400, () -> state(husk[0]).equals("hunt.reach"), () -> {
            check(life(husk[0]).mind().memory().get("reached").equals(2.0), () -> "it reached them twice, and remembers " + life(husk[0]).mind().memory());
            player[0].leave();
            // it thinks every ten ticks, and may first make to follow whoever is not there any more
        }).when("it to rest", 40, () -> state(husk[0]).equals("rest"), () -> { });
    }

    /** One who crouches is sensed from less far, behind it from nearer still; nobody in creative is. */
    private void sense(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] n = new int[1];
        // held where it is, each tick, so that the distances and what lies behind it are known: left alone it strolls, and turns round
        final BooleanSupplier held = () -> {
            if (!state(husk[0]).equals("rest")) return true;
            place(plot, husk[0], 16);
            return ++n[0] >= 6;
        };
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 16);
            p[0] = plot.join("crouches", 3);
            p[0].player.setShiftKeyDown(true);
        }).after(5, () -> {
            place(plot, husk[0], 16);
            look(plot, p[0], 11);
        }).when("six ticks", 20, held, () -> {
            check(p[0].player.isCrouching(), () -> "the stand-in does not crouch");
            check(!husk[0].getType().equals(EntityType.HUSK) || state(husk[0]).equals("rest"), () -> "it sensed one who crouches 5 blocks behind it");
            n[0] = 0;
            place(plot, husk[0], 16);
            look(plot, p[0], 26);
        }).when("six ticks more", 20, held, () -> {
            check(state(husk[0]).equals("rest"), () -> "it sensed one who crouches 10 blocks before it");
            n[0] = 0;
            place(plot, husk[0], 16);
            look(plot, p[0], 22);
        }).when("six more", 20, held, () -> { }).when("it to sense one who crouches 6 blocks before it", 1, () -> state(husk[0]).startsWith("hunt"), () -> {
            look(plot, p[0], 30);
        }).after(6, () -> {
            check(state(husk[0]).startsWith("hunt"), () -> "it lost one it had, 14 blocks away and crouching");
            p[0].player.setGameMode(GameType.CREATIVE);
        }).when("it to let one in creative be", 8, () -> state(husk[0]).equals("rest"), () -> {
            p[0].player.setGameMode(GameType.SURVIVAL);
            p[0].player.setShiftKeyDown(false);
        }).when("it to sense one who stands", 12, () -> state(husk[0]).startsWith("hunt"), () -> { });
    }

    /** One 6 blocks before it is hunted at full size, let be once they shrink, and not hunted while tiny. */
    private void tiny(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] n = new int[1];
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 16);
            p[0] = plot.join("shrinks", 22);
        }).when("it to hunt them at full size", 40, () -> {
            if (state(husk[0]).equals("rest")) place(plot, husk[0], 16);
            return state(husk[0]).startsWith("hunt");
        }, () -> scale(p[0], 0.0625)).when("it to let a tiny one be", 12, () -> state(husk[0]).equals("rest"), () -> { })
                .when("ten ticks more before it", 20, () -> {
                    check(state(husk[0]).equals("rest"), () -> "it hunts a tiny one");
                    place(plot, husk[0], 16);
                    look(plot, p[0], 22);
                    return ++n[0] >= 10;
                }, () -> scale(p[0], 1)).when("it to hunt them again", 40, () -> {
                    if (state(husk[0]).equals("rest")) place(plot, husk[0], 16);
                    return state(husk[0]).startsWith("hunt");
                }, () -> { });
    }

    private static void scale(final StandIn who, final double size) {
        who.player.getAttribute(Attributes.SCALE).setBaseValue(size);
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

    /** A goal that always wants to run, and lets no other in once it does. */
    private static final class Greedy extends Goal {
        Greedy() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }
    }

    /** None of its own goals runs, and one that thinks with the game's Brain is left alone. */
    private void ownGoals(final Script s) {
        final Plot plot = s.plot;
        final Mob[] m = new Mob[3];
        s.run(() -> {
            m[0] = plot.put(EntityType.HUSK, 4, h -> h.goalSelector.addGoal(0, new Greedy()));
            m[1] = plot.put(EntityType.VILLAGER, 9); // which a husk of the game's hunts
            m[2] = plot.put(EntityType.ZOMBIE, 30); // the control, without a tree
        }).after(60, () -> {
            check(m[0].getTarget() == null, () -> "it has a target of its own");
            final List<String> goals = new ArrayList<>();
            for (final var g : m[0].goalSelector.getAvailableGoals()) if (g.isRunning()) goals.add(g.getGoal().getClass().getSimpleName());
            for (final var g : m[0].targetSelector.getAvailableGoals()) if (g.isRunning()) goals.add(g.getGoal().getClass().getSimpleName());
            check(goals.equals(List.of("Hush", "MindGoal", "Hush")), () -> "these goals run: " + goals);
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
            final List<String> told = minds.trees.take(with(were, file, were.get(file).replace("\"Stands.\"", "\"Stands, edited.\"")));
            check(told.isEmpty(), () -> "refused, though nothing is wrong: " + told);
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
        check(!text.equals(files.get(file)), () -> "nothing in " + file + " is as this row wants to change it");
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
        final Mob[] ridden = new Mob[1];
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
            // one that is ridden before it has a mind, as the game makes its jockeys
            final Mob jockey = EntityType.ZOMBIE.create(plot.level);
            ridden[0] = plot.put(EntityType.HUSK, 20, h -> jockey.startRiding(h, true));
            check(ridden[0].getPassengers().contains(jockey), () -> "the jockey never sat");
            plot.level.addFreshEntity(jockey);
            plot.mobs.add(jockey);
        }).after(10, () -> {
            check(ridden[0].getPassengers().isEmpty(), () -> "the jockey still rides it");
            check(life(ridden[0]).age > 5, () -> "its mind stands still: " + life(ridden[0]).age + " ticks old");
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

    /** Where no way leads to them it goes as near as it can, says so, and does not search on and on. */
    private void noWay(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final int[] looks = new int[1];
        final int[] wavers = new int[2];
        s.run(() -> {
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            husk[0] = plot.put(EntityType.HUSK, 11);
            plot.join("over there", 28);
        }).when("it to find no way", 200, () -> state(husk[0]).equals("hunt.stuck"), () -> {
            final double x = husk[0].getX() - plot.at(0).x;
            check(x > 17.5 && x < 20.4, () -> "it stands at " + x + ", not at the edge");
            looks[0] = life(husk[0]).looks;
        }).when("a while", 130, () -> {
            if ("under_way".equals(life(husk[0]).senses.read("going"))) wavers[0]++;
            return ++wavers[1] > 120;
        }, () -> {
            check(wavers[0] < 3, () -> "for " + wavers[0] + " of 120 ticks it thought that it was on its way");
            final int n = life(husk[0]).looks - looks[0];
            check(n > 0 && n < 12, () -> "it looked for a way " + n + " times in 120 ticks");
            plot.fill(20, 24, 0, 0, Blocks.STONE);
        }).when("it to reach them over the bridge", 300, () -> state(husk[0]).equals("hunt.reach"), () -> { });
    }

    // ---- by Instinct's own way-finding ----

    /** The creature that goes by it, which takes a block in its stride. */
    private static Mob walker(final Plot plot, final double x) {
        return walker(plot, x, m -> { });
    }

    static Mob walker(final Plot plot, final double x, final Consumer<Mob> first) {
        return plot.put(EntityType.CREEPER, x, m -> {
            m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1);
            first.accept(m);
        });
    }

    /** One wall across the strip, three high, from one block of its width to another. */
    static void wall(final Plot plot, final int x, final int fromZ, final int toZ) {
        for (final BlockPos p : BlockPos.betweenClosed(plot.origin.offset(x, 1, fromZ), plot.origin.offset(x, 3, toZ))) plot.level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
    }

    /** Round walls and up a step, at its pace and without touching them, and never by the game's navigation; a blow flings it back, and it goes on. */
    private void wayOwn(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] seen = new double[4];
        s.run(() -> {
            wall(plot, 14, 0, 6);
            wall(plot, 20, 2, 8);
            plot.fill(26, LONG - 1, 1, 1, Blocks.STONE);
            mob[0] = walker(plot, 3);
            plot.join("round the walls", 34).player.teleportTo(plot.at(34).x, Y + 2, plot.at(34).z);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to set out", 20, () -> "under_way".equals(life(mob[0]).going()), () -> { }).after(15, () -> {
            seen[0] = life(mob[0]).speed;
            check(seen[0] > 0.19 && seen[0] < 0.21, () -> "it goes " + seen[0] + " blocks a tick, not 0.2");
        }).when("it to be past both walls", 300, () -> {
            check(mob[0].getNavigation().isDone(), () -> "it goes by the game's navigation");
            if (mob[0].horizontalCollision) seen[1]++;
            return mob[0].getX() - plot.at(0).x > 24.5;
        }, () -> {
            check(seen[1] <= 2, () -> "it ran into something in " + seen[1] + " ticks");
            seen[2] = mob[0].getX();
            mob[0].knockback(0.6, 1, 0); // thrown the other way, as by a blow from before it
        }).when("it to land", 40, () -> {
            seen[3]++;
            return seen[3] > 3 && mob[0].onGround();
        }, () -> check(seen[2] - mob[0].getX() > 2.2, () -> "a blow threw it back " + (seen[2] - mob[0].getX()) + " blocks only")).when("it to be there", 200, () -> state(mob[0]).equals("there"), () -> {
            check(mob[0].distanceTo(plot.players.get(0).player) < 2.3 && mob[0].getY() > Y + 1.9, () -> "it is there, at " + mob[0].position().subtract(plot.at(0)));
        });
    }

    /** One that flies comes over a wall that no way leads round, touches nothing on it, and stays in the air where it ends; that it has no weight is never saved, and once its files say that it walks it falls. */
    private void wayFlies(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] seen = new double[4];
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation body = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/flyer.body.json");
        final ResourceLocation tree = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/cat.tree.json");
        s.run(() -> {
            were.putAll(minds.trees.files);
            // the strip hangs in the air, and so does the wall: past its sides and under it leads a longer way than over it
            for (final BlockPos p : BlockPos.betweenClosed(plot.origin.offset(16, -15, -14), plot.origin.offset(17, 7, 22))) plot.level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }).after(21, () -> {
            mob[0] = plot.put(EntityType.CAT, 8);
            plot.join("behind the wall", 27);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to set out", 20, () -> "under_way".equals(life(mob[0]).going()) && !mob[0].onGround(), () -> { }).when("it to be there", 400, () -> {
            final Vec3 went = life(mob[0]).moved;
            if (mob[0].onGround() || mob[0].horizontalCollision || mob[0].verticalCollision) {
                seen[0]++;
                LOG.info("[instinct-test] way-flies: touches something at {} from its strip, ground {}, side {}, over or under {}, going {}", mob[0].position().subtract(Vec3.atLowerCornerOf(plot.origin)), mob[0].onGround(), mob[0].horizontalCollision, mob[0].verticalCollision, went);
            }
            seen[1] = Math.max(seen[1], Math.abs(went.y));
            seen[2] = Math.max(seen[2], went.horizontalDistance());
            seen[3] = Math.max(seen[3], mob[0].getY() - Y);
            return state(mob[0]).equals("there");
        }, () -> {
            LOG.info("[instinct-test] way-flies: {} high over a wall of 8, {} a tick over the ground, {} up or down, touched something in {} ticks, {} looks", seen[3], seen[2], seen[1], (int) seen[0], life(mob[0]).looks);
            check(seen[0] == 0, () -> "it touched something in " + seen[0] + " ticks");
            check(seen[1] < 0.101 && seen[2] > 0.19 && seen[2] < 0.201, () -> "it goes " + seen[2] + " blocks a tick, not 0.2, and " + seen[1] + " up or down, not 0.1 at the most");
            check(seen[3] >= 8 && seen[3] < 11, () -> "it was " + seen[3] + " high, and the wall is 8");
            check(mob[0].position().distanceTo(plot.at(27).add(0, 2, 0)) < 1.6, () -> "it is not over them: " + plot.say());
            seen[3] = mob[0].getY();
            check(!mob[0].saveWithoutId(new net.minecraft.nbt.CompoundTag()).toString().contains("weightless"), () -> "that it has no weight is saved with it");
        }).after(40, () -> {
            check(Math.abs(mob[0].getY() - seen[3]) < 0.3, () -> "it did not stay in the air: " + (mob[0].getY() - seen[3]) + " blocks up in 40 ticks");
            // one that walks leads nobody through the air: its tree would be refused
            final String walks = were.get(tree).replace("\"pace\": \"fly\"", "\"pace\": \"fly\", \"ways\": [\"walk\"]").replaceFirst("\"type\": \"float_ahead\",\\s*\"of\": \"prey\",\\s*\"toward\": \"goal\",\\s*\"by\": 5", "\"type\": \"wander\", \"within\": 2");
            final List<String> told = minds.trees.take(with(with(were, tree, walks), body, were.get(body).replaceFirst("\"fly\": \\{[^}]*}", "")));
            check(told.isEmpty(), () -> "its files are refused: " + told);
        }).when("it to fall once it walks", 40, () -> mob[0].onGround(), () -> minds.trees.take(were));
    }

    /** One that flies about its home, and after somebody who leaves its area, stays inside. */
    private void wayFliesArea(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final Vec3[] home = new Vec3[1];
        final double[] seen = new double[3];
        final Runnable looks = () -> {
            seen[0] = Math.max(seen[0], mob[0].position().distanceTo(home[0]));
            seen[1] += life(mob[0]).speed;
        };
        s.run(() -> {
            plot.yard(30);
            mob[0] = plot.put(EntityType.CAT, 14);
            home[0] = plot.at(14);
            plot.join("far off", 29);
        }).after(5, () -> minds.tell(mob[0], "roam", true)).when("it to leave the ground", 60, () -> !mob[0].onGround(), () -> { }).when("600 ticks", 650, () -> {
            looks.run();
            if (mob[0].onGround()) seen[2]++;
            return life(mob[0]).age > 620;
        }, () -> {
            LOG.info("[instinct-test] way-flies-area: went {} blocks in 600 ticks, {} from home at the most, on the ground in {} ticks", seen[1], seen[0], (int) seen[2]);
            check(seen[1] > 40, () -> "it flew only " + seen[1] + " blocks in 600 ticks");
            check(seen[2] == 0, () -> "it touched the ground in " + seen[2] + " ticks");
            check(seen[0] <= 8, () -> "it was " + seen[0] + " blocks from home, and its edge is at 8");
            minds.tell(mob[0], "roam", false);
            look(plot, plot.players.get(0), 20);
            minds.tell(mob[0], "go", true);
        }).when("it to come to one inside", 300, () -> {
            looks.run();
            return mob[0].distanceTo(plot.players.get(0).player) < 3;
        }, () -> look(plot, plot.players.get(0), 29)).after(1, () -> seen[1] = 0).when("100 ticks", 110, () -> {
            looks.run();
            return ++seen[1] > 100;
        }, () -> {
            LOG.info("[instinct-test] way-flies-area: went after one who left, and was {} from home at the most", seen[0]);
            check(seen[0] <= 8, () -> "it followed them out, " + seen[0] + " from home, and its edge is at 8");
        });
    }

    private void mud(final Plot plot, final int fromX, final int toX, final int fromZ, final int toZ, final Block with) {
        for (final BlockPos p : BlockPos.betweenClosed(plot.origin.offset(fromX, 0, fromZ), plot.origin.offset(toX, 0, toZ))) plot.level.setBlock(p, with.defaultBlockState(), 2);
    }

    private Vec3 goal(final Plot plot, final Mob mob) {
        return Life.at(String.valueOf(life(mob).mind().memory().get("goal"))).subtract(Vec3.atLowerCornerOf(plot.origin));
    }

    /** It finds the one patch of mud that is far enough off and inside its area, glows as its state says, and has none once that patch is gone. */
    private void spot(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final long[] seen = new long[1];
        s.run(() -> {
            mud(plot, 13, 15, 3, 5, Blocks.MUD); // under it: too near
            mud(plot, 23, 26, 0, WIDE - 1, Blocks.MUD); // outside its area
            mud(plot, 18, 19, 1, 2, Blocks.MUD);
            mob[0] = plot.put(EntityType.CAT, 14);
            plot.join("looks on", 35);
        }).after(5, () -> minds.tell(mob[0], "seek", true)).when("it to find the mud", 400, () -> state(mob[0]).equals("sought"), () -> {
            final Vec3 at = goal(plot, mob[0]);
            LOG.info("[instinct-test] spot: {}, {} places seen", at, life(mob[0]).senses.spotted("mud")[0]);
            check(at.x > 18 && at.x < 20 && at.z > 1 && at.z < 3 && at.y == 1, () -> "it found another place: " + at);
        }).after(2, () -> {
            check(dev.acemagex.instinct.api.InstinctApi.glow(mob[0]) == 12, () -> "it glows " + dev.acemagex.instinct.api.InstinctApi.glow(mob[0]) + ", and its state says 12");
            mud(plot, 18, 19, 1, 2, Blocks.STONE);
        }).when("it to see that the mud is gone", 45, () -> state(mob[0]).equals("seeks"), () -> seen[0] = life(mob[0]).senses.spotted("mud")[0]).when("it to look everywhere", 900, () -> life(mob[0]).senses.spotted("mud")[0] >= seen[0] + 13 * 13, () -> { }).after(21, () -> {
            LOG.info("[instinct-test] spot: nothing, {} places seen", life(mob[0]).senses.spotted("mud")[0]);
            check(state(mob[0]).equals("seeks"), () -> "it found one that is too near or outside its area: " + goal(plot, mob[0]));
            check(dev.acemagex.instinct.api.InstinctApi.glow(mob[0]) == 0, () -> "it still glows");
        });
    }

    /** What twenty that look for mud where there is none take of a tick, and what one place takes. Only for its figures. */
    private void spotCost(final Script s) {
        final Plot plot = s.plot;
        final java.util.function.Supplier<long[]> sum = () -> {
            final long[] all = new long[2];
            for (final Mob m : plot.mobs) {
                final long[] one = life(m).senses.spotted("mud");
                all[0] += one[0];
                all[1] += one[1];
            }
            return all;
        };
        final long[][] before = new long[1][];
        s.run(() -> {
            plot.yard(LONG - 1);
            plot.join("looks on", 30);
        }).after(21, () -> {
            for (int i = 0; i < 20; i++) minds.tell(plot.put(EntityType.CAT, 3 + i % 10), "seek", true);
        }).after(2000, () -> {
            before[0] = sum.get();
            Cost.reset();
        }).after(1000, () -> {
            final long[] now = sum.get();
            final long places = now[0] - before[0][0];
            LOG.info("[instinct-test] spot-cost: {} places in 1000 ticks for 20 creatures, {} microseconds each, {} a tick for all; {}", places, (now[1] - before[0][1]) / 1000.0 / places, (now[1] - before[0][1]) / 1e6, Cost.report().say());
        });
    }

    /** It finds the one chest that nobody has opened, not one lying deep or filled by hand; and once that is opened, a building of its tag. */
    private void find(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final BlockPos chest = plot.origin.offset(18, 1, 2);
        s.run(() -> {
            for (final BlockPos p : List.of(chest, plot.origin.offset(16, -6, 4), plot.origin.offset(12, 1, 6))) plot.level.setBlock(p, Blocks.CHEST.defaultBlockState(), 2);
            for (final BlockPos p : List.of(chest, plot.origin.offset(16, -6, 4))) ((net.minecraft.world.level.block.entity.ChestBlockEntity) plot.level.getBlockEntity(p)).setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON);
            mob[0] = plot.put(EntityType.CAT, 14);
            plot.join("looks on", 35);
        }).after(5, () -> minds.tell(mob[0], "dig", true)).when("it to find the chest", 100, () -> state(mob[0]).equals("dug"), () -> {
            final Vec3 at = goal(plot, mob[0]);
            LOG.info("[instinct-test] find: {}, {} places seen", at, life(mob[0]).senses.spotted("hoard")[0]);
            check(at.equals(new Vec3(18.5, 2, 2.5)), () -> "it found another place: " + at);
            final var hut = new net.minecraft.world.level.levelgen.structure.structures.SwampHutPiece(net.minecraft.util.RandomSource.create(1), plot.origin.getX() + 18, plot.origin.getZ());
            hut.move(0, Y + 1 - hut.getBoundingBox().minY(), 0);
            final var type = plot.level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.SWAMP_HUT);
            final var chunk = plot.level.getChunk(chest);
            chunk.setStartForStructure(type, new net.minecraft.world.level.levelgen.structure.StructureStart(type, chunk.getPos(), 0, new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.of(hut))));
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) plot.level.getBlockEntity(chest)).unpackLootTable(plot.players.get(0).player);
        }).when("it to see that somebody opened it", 45, () -> state(mob[0]).equals("digs"), () -> { }).when("it to find the building", 100, () -> state(mob[0]).equals("dug"), () -> {
            plot.level.getChunk(chest).setAllStarts(Map.of());
            final Vec3 at = goal(plot, mob[0]);
            LOG.info("[instinct-test] find: the building at {}, {} places seen", at, life(mob[0]).senses.spotted("hoard")[0]);
            check(at.equals(new Vec3(18.5, 1, 4.5)), () -> "it found another place than the near side of the building: " + at);
        });
    }

    /** It goes before a player to its place, never further ahead than it should be, waits for one who stands, and stays there. */
    private void leads(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] seen = new double[2];
        final Runnable looks = () -> seen[0] = Math.max(seen[0], Tasks.flat(mob[0], plot.players.get(0).player.position()));
        s.run(() -> {
            mud(plot, 20, 21, 3, 4, Blocks.MUD);
            mob[0] = plot.put(EntityType.CAT, 14);
            plot.join("follows", 11);
        }).after(5, () -> minds.tell(mob[0], "seek", true));
        s.when("it to find the mud", 400, () -> state(mob[0]).equals("sought"), () -> minds.tell(mob[0], "lead", true)).when("100 ticks", 110, () -> {
            looks.run();
            return ++seen[1] > 100;
        }, () -> {
            LOG.info("[instinct-test] leads: {} ahead at the most, now at {}", seen[0], mob[0].position().subtract(Vec3.atLowerCornerOf(plot.origin)));
            check(mob[0].getX() - plot.at(11).x > 4 && seen[0] <= 5.05, () -> "it is to wait 5 blocks ahead, and was " + seen[0] + " at the most; " + plot.say());
            check(life(mob[0]).speed < 0.01 && !mob[0].onGround(), () -> "it does not wait in the air: " + plot.say());
            look(plot, plot.players.get(0), 14);
        }).when("it to go on", 100, () -> {
            looks.run();
            return mob[0].getX() > plot.at(18).x;
        }, () -> look(plot, plot.players.get(0), 17)).when("it to be there", 200, () -> state(mob[0]).equals("there"), () -> check(mob[0].position().distanceTo(plot.at(20.5).add(0, 2, 0)) < 1.6, () -> "it is not over the mud: " + plot.say()));
    }

    /** What twenty that fly take of a tick, and twenty that walk by a way of their own: where they stay, and to somebody who is now on one side of a wall and now on the other. Only for its figures. */
    private void flyCost(final Script s) {
        final Plot plot = s.plot;
        final List<EntityType<? extends Mob>> kinds = List.of(EntityType.CREEPER, EntityType.CAT);
        s.run(() -> {
            plot.yard(LONG - 1);
            wall(plot, 18, -11, 14);
            plot.join("to and fro", 30);
        });
        for (final EntityType<? extends Mob> kind : kinds) {
            final int[] n = {0};
            s.after(21, () -> {
                for (int i = 0; i < 20; i++) {
                    final Mob m = plot.put(kind, 3 + i % 10);
                    m.setInvulnerable(true);
                }
            }).after(40, Cost::reset).after(199, () -> {
                LOG.info("[instinct-test] fly-cost of 20 {} that stay: {}", kind.toShortString(), Cost.report().say());
                Cost.reset();
            }).when("200 ticks", 210, () -> {
                if (n[0] % 50 == 0) {
                    look(plot, plot.players.get(0), n[0] % 100 == 0 ? 30 : 6);
                    for (final Mob m : plot.mobs) minds.call(m, null);
                }
                if (n[0] % 50 == 2) for (final Mob m : plot.mobs) minds.call(m, plot.players.get(0).player);
                return ++n[0] >= 200;
            }, () -> {
                LOG.info("[instinct-test] fly-cost of 20 {} that go: {}", kind.toShortString(), Cost.report().say());
                plot.mobs.forEach(Entity::discard);
                plot.mobs.clear();
            });
        }
    }

    /** Over a gap and up a ledge: whoever plays its moves is asked for the one that its way has next, and it goes on by the same way, out of its stride. */
    private void wayMoves(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final int[] overs = new int[1];
        s.run(() -> {
            final InstinctApi.Move flies = flies(overs, -1);
            InstinctApi.crosses("minecraft:creeper", (m, ask) -> {
                if (ask.allows("leap") == ask.allows("climb")) throw new IllegalStateException("it is not asked for the one move that comes next");
                if (ask.allows("leap")) leap(m, ask);
                else if (ask.clear() < 0.3 && ask.speed() < 0.02) ask.offer("climb", ask.x() + " " + ask.y() + " " + ask.z(), ask.x(), ask.y(), ask.z());
            }, (m, leg) -> {
                final String[] to = leg.plan().split(" ");
                if (to.length < 3) {
                    flies.move(m, leg);
                    return;
                }
                if (leg.over() || leg.age() < 10) return;
                m.setPos(Double.parseDouble(to[0]), Double.parseDouble(to[1]), Double.parseDouble(to[2]));
                leg.done("feet");
            });
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            plot.fill(32, LONG - 1, 1, 3, Blocks.STONE);
            mob[0] = walker(plot, 3);
            plot.join("up the ledge", 37).player.setPos(plot.at(37).add(0, 3, 0));
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to leap", 200, () -> state(mob[0]).equals("come.over"), () -> {
            check(life(mob[0]).senses.read("crossing").equals("leap"), () -> "it leapt on the offer of a " + life(mob[0]).senses.read("crossing"));
            check(life(mob[0]).speed > 0.15, () -> "it goes " + life(mob[0]).speed + " blocks a tick as it leaps, not out of its stride");
        }).when("it to go on", 30, () -> state(mob[0]).equals("come.on"), () -> {
            check(overs[0] == 1 && mob[0].getX() - plot.at(0).x > 24, () -> "it is at " + (mob[0].getX() - plot.at(0).x) + ", not across");
        }).after(3, () -> check(life(mob[0]).speed > 0.17 && life(mob[0]).speed < 0.22, () -> "it goes on with " + life(mob[0]).speed + " blocks a tick, not with 0.2")).when("it to climb", 200, () -> state(mob[0]).equals("come.over"), () -> {
            check(life(mob[0]).senses.read("crossing").equals("climb"), () -> "it climbs on the offer of a " + life(mob[0]).senses.read("crossing"));
        }).when("it to be there", 200, () -> state(mob[0]).equals("there"), () -> {
            check(mob[0].getY() > Y + 3.9, () -> "it stands at height " + (mob[0].getY() - Y));
            check(life(mob[0]).looks == 1, () -> "it looked for " + life(mob[0]).looks + " ways: it did not go on by the one it had");
            InstinctApi.crosses("minecraft:creeper", null, null);
        });
    }

    /** It goes a long way round deep water; put in without a way it comes out while it still sinks, and from the bottom too, over a wide shelf that is a hand too deep for it, and goes on, down two ledges. */
    private void wayWater(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] low = {99};
        s.run(() -> {
            plot.fill(0, 25, 1, 4, Blocks.STONE);
            plot.fill(26, 28, 1, 2, Blocks.STONE);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(10, 1, 1), plot.origin.offset(19, 4, 7))) {
                final int x = b.getX() - plot.origin.getX();
                final int bed = x < 12 ? 1 : Math.max(0, Math.min(3, x - 14)); // no deeper at its near end than it falls; steps and a shelf at its far end
                if (b.getY() - plot.origin.getY() > bed) plot.level.setBlock(b, Blocks.WATER.defaultBlockState(), 2);
            }
            for (int y = 5; y <= 7; y++) { // round it leads only a way that begins behind it: through the water would be sooner, for one that may
                for (int x = 2; x <= 9; x++) plot.level.setBlock(plot.origin.offset(x, y, 1), Blocks.STONE.defaultBlockState(), 2);
                plot.level.setBlock(plot.origin.offset(9, y, 8), Blocks.STONE.defaultBlockState(), 2);
            }
            mob[0] = walker(plot, 8);
            mob[0].setPos(plot.at(8).add(0, 4, 0));
            plot.join("past the water", 33);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to be beside the water", 300, () -> {
            low[0] = Math.min(low[0], mob[0].getY() - Y);
            return mob[0].getX() - plot.at(0).x > 13;
        }, () -> {
            check(low[0] > 4.9, () -> "it went into the water, down to " + low[0]);
            minds.call(mob[0], null); // one that is under way keeps to its course in the water, wherever that leads
        }).when("it to be calm", 20, () -> state(mob[0]).equals("calm"), () -> {
            mob[0].setPos(plot.at(12.5).add(0, 3, 0));
            low[0] = 99;
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to be out", 400, () -> {
            low[0] = Math.min(low[0], mob[0].getY() - Y);
            return mob[0].getX() - plot.at(0).x > 21;
        }, () -> {
            check(low[0] < 3.9 && low[0] > 2 && mob[0].getY() > Y + 4.9, () -> "it was down at " + low[0] + " and is at " + (mob[0].getY() - Y));
            mob[0].setPos(plot.at(12.5));
            low[0] = 99;
        }).when("it to be out from the bottom", 400, () -> {
            low[0] = Math.min(low[0], mob[0].getY() - Y);
            return mob[0].getX() - plot.at(0).x > 21;
        }, () -> check(low[0] < 1.1 && mob[0].getY() > Y + 4.9, () -> "it began at " + low[0] + " and is at " + (mob[0].getY() - Y)))
                .when("it to be there", 200, () -> state(mob[0]).equals("there"), () -> check(mob[0].getY() < Y + 1.1, () -> "it stands at " + (mob[0].getY() - Y)));
    }

    /** One that goes along the bottom comes to whoever is in deep water: to where they stand, and under them where they swim. It comes out after them, by steps and by a sheer wall, down which it goes too, and is calm once they are gone. */
    private void wayDives(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final Vec3[] at = new Vec3[1];
        final boolean[] leads = new boolean[1];
        final Runnable stays = () -> p[0].player.teleportTo(at[0].x, at[0].y, at[0].z); // where they are, whatever the water does with them
        final Runnable calls = () -> {
            stays.run();
            minds.call(mob[0], p[0].player);
        };
        final BooleanSupplier comes = () -> {
            stays.run();
            final Walks w = life(mob[0]).walker();
            if (w != null && w.journey() != null && w.journey().now() == Journey.Now.UNDER_WAY) leads[0] = w.journey().leads();
            return state(mob[0]).equals("there") && mob[0].onGround();
        };
        s.run(() -> {
            plot.fill(0, 34, 1, 4, Blocks.STONE);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(10, 1, 1), plot.origin.offset(27, 4, 7))) {
                final int x = b.getX() - plot.origin.getX();
                if (b.getY() - plot.origin.getY() > Math.max(0, Math.max(12 - x, x - 24))) plot.level.setBlock(b, Blocks.WATER.defaultBlockState(), 2); // down by steps at either end
            }
            mob[0] = plot.put(EntityType.WITHER_SKELETON, plot.at(6).add(0, 4, 0), m -> m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1));
            p[0] = plot.join("in the water", 15);
            at[0] = plot.at(15);
        }).after(5, calls).when("it to stand by them on the bottom", 400, comes, () -> {
            check(mob[0].getY() < Y + 1.1 && Math.abs(mob[0].getX() - at[0].x) < 2.6, () -> "it is not with them on the bottom: " + plot.say());
            minds.call(mob[0], null);
            at[0] = plot.at(22).add(0, 3.2, 0);
        }).after(3, calls).when("it to stand under them as they swim", 300, comes, () -> {
            check(leads[0], () -> "its way did not lead there: it looked for one all over its land");
            check(mob[0].getY() < Y + 1.1 && Math.abs(mob[0].getX() - at[0].x) < 2.6, () -> "it is not under them: " + plot.say());
            minds.call(mob[0], null);
            at[0] = plot.at(32).add(0, 4, 0);
        }).after(3, calls).when("it to be out after them", 300, comes, () -> {
            check(mob[0].getY() > Y + 4.9, () -> "it did not come out: " + plot.say());
            minds.call(mob[0], null);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(10, 1, 1), plot.origin.offset(27, 4, 7))) plot.level.setBlock(b, Blocks.WATER.defaultBlockState(), 2); // no steps any more: a block deeper than it falls
            at[0] = plot.at(22);
        }).after(3, calls).when("it to stand by them under a sheer wall", 400, comes, () -> {
            check(leads[0], () -> "its way did not lead there");
            check(mob[0].getY() < Y + 1.1 && Math.abs(mob[0].getX() - at[0].x) < 2.6, () -> "it is not with them under the wall: " + plot.say());
            minds.call(mob[0], null);
            at[0] = plot.at(32).add(0, 4, 0);
        }).after(3, calls).when("it to be out over the sheer wall", 400, comes, () -> {
            check(mob[0].getY() > Y + 4.9, () -> "it did not come out over the wall: " + plot.say());
            minds.call(mob[0], null);
            at[0] = plot.at(15);
        }).after(3, calls).when("it to be on its way down", 200, () -> !comes.getAsBoolean() && mob[0].getY() < Y + 3.5, () -> p[0].leave())
                .when("it to know that they are gone", 20, () -> state(mob[0]).equals("calm"), () -> { });
    }

    /** With the stride of the game's common creatures it jumps up a stair of whole blocks, two of them in a row, by one way; and out of a pool with steep banks, from its top and from its bottom. */
    private void wayJumps(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final int[] since = new int[2];
        final double[] high = {0};
        s.run(() -> {
            plot.fill(8, 25, 1, 1, Blocks.STONE);
            plot.fill(10, 25, 2, 2, Blocks.STONE);
            plot.fill(11, 25, 3, 3, Blocks.STONE);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(16, 1, 1), plot.origin.offset(20, 3, 7))) plot.level.setBlock(b, Blocks.WATER.defaultBlockState(), 2);
            mob[0] = walker(plot, 4, m -> m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(0.6));
            plot.join("past the stair", 34);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to be up the stair", 120, () -> {
            high[0] = Math.max(high[0], mob[0].getY() - Y);
            if (mob[0].getX() - plot.at(0).x > 6 && life(mob[0]).age - life(mob[0]).steered > 1) since[1]++;
            return mob[0].getX() - plot.at(0).x > 12;
        }, () -> {
            check(mob[0].getY() > Y + 3.9 && high[0] < 5.4, () -> "it is at " + (mob[0].getY() - Y) + " and was at " + high[0]);
            check(since[1] == 0, () -> "for " + since[1] + " ticks it did not steer: its own jump counted as a throw");
            check(life(mob[0]).looks == 1, () -> "it looked " + life(mob[0]).looks + " times for its way");
        }).when("it to be past the water", 200, () -> mob[0].getX() - plot.at(0).x > 21.5, () -> {
            mob[0].setPos(plot.at(18.5).add(0, 2, 0));
            since[0] = life(mob[0]).age;
        }).when("it to be out of the water", 200, () -> mob[0].getX() - plot.at(0).x > 21.5 && mob[0].onGround(), () -> {
            check(mob[0].getY() > Y + 3.9, () -> "it is at " + (mob[0].getY() - Y));
            check(life(mob[0]).age - since[0] < 120, () -> "it took " + (life(mob[0]).age - since[0]) + " ticks from the top");
            mob[0].setPos(plot.at(18.5));
        }).when("it to be out from the bottom", 250, () -> mob[0].getX() - plot.at(0).x > 21.5 && mob[0].onGround(), () -> check(mob[0].getY() > Y + 3.9, () -> "it is at " + (mob[0].getY() - Y)))
                .when("it to be there", 200, () -> state(mob[0]).equals("there"), () -> check(mob[0].getNavigation().isDone(), () -> "it went by the game's navigation"));
    }

    /** Where nobody offers the leap that its way has next, however long that is looked for, and where each is broken off or leads nowhere, it goes the long way round. */
    private void wayMovesNot(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final int[] overs = new int[1];
        final double[] side = {99};
        final int[] since = new int[2];
        s.run(() -> {
            InstinctApi.crosses("minecraft:creeper", (m, ask) -> {
                if (ask.clear() > 1.5) return;
                if (!ask.goesOn()) {
                    since[0] = m.tickCount;
                    if (ask.clear() < 0.01) since[1]++; // from where the leap begins: on its way there none counts
                }
                if (m.tickCount - since[0] < 35) ask.later(true);
            }, (m, leg) -> { });
            plot.fill(14, 18, 0, 0, Blocks.AIR);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(14, 0, 0), plot.origin.offset(18, 0, 1))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            for (int x = 2; x < 14; x++) wall(plot, x, 2, 2); // the bridge is reached from behind it only
            mob[0] = walker(plot, 8);
            plot.join("over there", 24);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to come round", 700, () -> {
            side[0] = Math.min(side[0], mob[0].getZ() - plot.origin.getZ());
            return state(mob[0]).equals("there");
        }, () -> {
            check(side[0] < 2, () -> "it came no farther aside than " + side[0] + ": not over the bridge");
            check(life(mob[0]).asked > 3 && life(mob[0]).asked < 30, () -> "it asked " + life(mob[0]).asked + " times for its leap");
            check(since[1] > 1 && since[1] <= 4, () -> "it was refused " + since[1] + " times where the leap begins before it went another way");
            minds.call(mob[0], null);
            place(plot, mob[0], 8);
            InstinctApi.crosses("minecraft:creeper", Rows::leap, (m, leg) -> {
                if (leg.over()) return;
                if (++overs[0] == 1) leg.fail("the test breaks it off");
                else leg.done("feet"); // where it stood
            });
        }).when("it to be calm", 20, () -> state(mob[0]).equals("calm"), () -> {
            side[0] = 99;
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to come round again", 600, () -> {
            side[0] = Math.min(side[0], mob[0].getZ() - plot.origin.getZ());
            return state(mob[0]).equals("there");
        }, () -> {
            check(side[0] < 2 && overs[0] == 2, () -> "it was broken off " + overs[0] + " times, and came as far aside as " + side[0]);
            InstinctApi.crosses("minecraft:creeper", null, null);
        });
    }

    /** A look that takes long: it sets out on the best way so far, into a dead end, and once the answer is there it turns back by itself. */
    private void wayStart(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] seen = new double[2];
        final long[] clock = new long[1];
        s.run(() -> {
            wall(plot, 26, 1, 7);
            for (int x = 1; x < 26; x++) {
                wall(plot, x, 1, 1);
                wall(plot, x, 7, 7);
            }
            wall(plot, 10, 2, 4);
            wall(plot, 14, 4, 6); // so that it does not see its way from in there
            mob[0] = walker(plot, 8.5);
            plot.join("behind the wall", 35);
        }).after(5, () -> {
            minds.finder.clock(() -> clock[0] += 500_000); // a few places in each tick, on any computer
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to set out", 12, () -> "under_way".equals(life(mob[0]).going()), () -> check(minds.finder.waiting() == 1, () -> "it has its answer already, so this row shows nothing"))
                .when("the answer", 300, () -> {
                    seen[0] = Math.max(seen[0], mob[0].getX() - plot.at(0).x);
                    return minds.finder.waiting() == 0;
                }, () -> check(seen[0] > 11.5, () -> "it came no farther into the dead end than " + seen[0])).when("it to be there", 500, () -> state(mob[0]).equals("there"), () -> {
                    check(life(mob[0]).looks == 1, () -> "it looked " + life(mob[0]).looks + " times: it did not find back from where it was");
                    check(mob[0].distanceTo(plot.players.get(0).player) < 2.3, () -> "it is there, " + mob[0].distanceTo(plot.players.get(0).player) + " blocks away");
                });
    }

    /** No way leads there: as near as it can, and there it stands and looks seldom, until one does. */
    private void wayNone(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final int[] n = new int[3];
        final Vec3[] stood = new Vec3[1];
        s.run(() -> {
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            mob[0] = walker(plot, 9);
            plot.join("over there", 28);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to find no way", 200, () -> "no_way".equals(life(mob[0]).going()), () -> {
            stood[0] = mob[0].position();
            final double x = stood[0].x - plot.at(0).x;
            check(x > 18.5 && x < 20.4, () -> "it stands at " + x + ", not at the edge");
            n[0] = life(mob[0]).looks;
        }).when("a while", 220, () -> {
            if (!"no_way".equals(life(mob[0]).going())) n[1]++;
            return ++n[2] > 200;
        }, () -> {
            check(n[1] == 0, () -> "for " + n[1] + " of 200 ticks it thought otherwise");
            check(mob[0].position().distanceTo(stood[0]) < 0.3, () -> "it went to and fro: " + stood[0] + ", then " + mob[0].position());
            final int looks = life(mob[0]).looks - n[0];
            check(looks >= 2 && looks <= 5, () -> "it looked for a way " + looks + " times in 200 ticks");
            plot.fill(20, 24, 0, 0, Blocks.STONE);
        }).when("it to be there over the bridge", 400, () -> state(mob[0]).equals("there"), () -> { });
    }

    /** Whom it comes to goes on, from side to side: it takes the end of its way along, and looks for no other. */
    private void wayLed(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final int[] gone = new int[1];
        final double[] behind = new double[1];
        s.run(() -> {
            mob[0] = walker(plot, 3);
            plot.join("goes on", 11);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to set out", 20, () -> "under_way".equals(life(mob[0]).going()), () -> { }).when("them to be at the end of the strip", 200, () -> {
            final double t = ++gone[0];
            final var p = plot.players.get(0).player;
            p.teleportTo(plot.at(11 + 0.15 * t).x, p.getY(), plot.at(0).z + 2 * Math.sin(t / 16));
            behind[0] = Math.max(behind[0], mob[0].distanceTo(p));
            return gone[0] >= 160;
        }, () -> {
            check(life(mob[0]).looks <= 2, () -> "it looked for a way " + life(mob[0]).looks + " times on the way");
            check(behind[0] < 11, () -> "it was " + behind[0] + " blocks behind");
        }).when("it to be there", 100, () -> state(mob[0]).equals("there"), () -> { });
    }

    /** With which numbers it looks for its way now. */
    private void looksWith(final Mob mob, final double precision, final int search, final double eager) {
        final Body b = life(mob).walks();
        check(b != null && b.precision == precision && b.search == search && b.eager == eager, () -> "it looks with " + (b == null ? "nothing" : b.precision + ", " + b.search + ", " + b.eager) + " and not with " + precision + ", " + search + ", " + eager);
    }

    /** How it looks for its way is as its body file says, and as the server leaves it: one that may see a hundred places finds no way where one leads round. What the server leaves it counts at once. */
    private void waySaid(final Script s) {
        final Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/walker.body.json");
        s.run(() -> {
            check(Settings.loaded() && Settings.time() == 1 && Settings.precision() == 1, () -> "the server did not read its settings: " + Settings.time() + ", " + Settings.precision());
            wall(plot, 26, 1, 7); // and a pocket before it with more places than it may look at
            for (int x = 1; x < 26; x++) {
                wall(plot, x, 1, 1);
                wall(plot, x, 7, 7);
            }
            were.putAll(minds.trees.files);
            minds.trees.take(with(were, file, were.get(file).replace("\"way\": {", "\"way\": { \"precision\": 0.4, \"search\": 100, \"eager\": 0.9,")));
            mob[0] = walker(plot, 14);
            plot.join("round the wall", 35);
        }).after(5, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to find no way", 200, () -> "no_way".equals(life(mob[0]).going()), () -> {
            looksWith(mob[0], 0.4, 100, 0.9);
            minds.trees.take(were);
        }).after(3, () -> {
            looksWith(mob[0], 0.75, 20000, 0.5);
            Settings.tries(1, 0.5);
        }).after(3, () -> {
            looksWith(mob[0], 0.375, 10000, 0.5);
            Settings.back();
        }).after(3, () -> looksWith(mob[0], 0.75, 20000, 0.5))
                .when("it to be there, as any other", 500, () -> state(mob[0]).equals("there"), () -> { });
    }

    /** One with an area goes the longer way inside it where the shorter leads out, and keeps off its edge; called by command it goes wherever that leads. */
    private void wayArea(final Script s) {
        final Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] most = new double[1];
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation body = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/plain.body.json");
        final ResourceLocation tree = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/pig.tree.json");
        s.run(() -> {
            were.putAll(minds.trees.files);
            // a body with a way of its own leaps nowhere, and the pig's tree allows a leap
            final Map<ResourceLocation, String> walks = with(were, tree, were.get(tree).replaceFirst("\"walk\",\\s*\"leap\"", "\"walk\""));
            final List<String> told = minds.trees.take(with(walks, body, were.get(body).replace("\"clips\": {}", "\"clips\": {}, \"way\": {}")));
            check(told.isEmpty(), () -> "its files are refused: " + told);
            plot.yard(30);
            wall(plot, 11, 1, 11); // round its far end it is half as long, and more than its 8 blocks from home
            pig[0] = plot.put(EntityType.PIG, 9);
            p[0] = plot.join("behind the wall", 14);
            p[0].player.teleportTo(plot.at(13).x, Y + 1, plot.at(13).z + 4);
        }).after(5, () -> {
            place(plot, pig[0], 9);
            pig[0].moveTo(plot.at(9).x, Y + 1, plot.at(9).z + 4, -90, 0);
            minds.tell(pig[0], "go", true);
        }).when("it to come round inside", 500, () -> {
            most[0] = Math.max(most[0], pig[0].position().distanceTo(plot.at(9)));
            check(!state(pig[0]).equals("stuck"), () -> "it finds no way, though one leads there inside: " + plot.say());
            return pig[0].distanceTo(p[0].player) < 2.3;
        }, () -> {
            check(life(pig[0]).walks() != null, () -> "it goes by the game's navigation, so this shows nothing");
            check(most[0] < 6.5, () -> "it came as far as " + most[0] + " blocks from home, and its edge is at 8");
            minds.tell(pig[0], "go", false);
            look(plot, p[0], 26);
            minds.call(pig[0], p[0].player);
        }).when("it to come out to who calls it", 300, () -> pig[0].getX() - plot.at(0).x > 22, () -> minds.trees.take(were));
    }

    /** Nor under its floor: a passage under a wall is shorter, and leads four blocks down where its area goes three. It walks round the wall above. One whose home lies down there is held by the edge alone, and takes the passage. */
    private void wayFloor(final Script s) {
        final Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] lowest = {Double.MAX_VALUE};
        final Map<ResourceLocation, String> were = new LinkedHashMap<>();
        final ResourceLocation body = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/plain.body.json");
        final ResourceLocation tree = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/pig.tree.json");
        s.run(() -> {
            were.putAll(minds.trees.files);
            final Map<ResourceLocation, String> digs = with(were, tree, were.get(tree).replaceFirst("\"walk\",\\s*\"leap\"", "\"walk\"").replaceFirst("\"radius\": 8,\\s*\"under\": 5", "\"radius\": 14, \"under\": 3"));
            final List<String> told = minds.trees.take(with(digs, body, were.get(body).replace("\"clips\": {}", "\"clips\": {}, \"way\": {}")));
            check(told.isEmpty(), () -> "its files are refused: " + told);
            plot.yard(30);
            cover(plot, -4, 26, 7, (x, z) -> Blocks.STONE);
            // the passage lies between two rows of the heights that are read, so that its open mouths make no other surface
            final int[] feet = {7, 6, 5, 4, 4, 4, 5, 6, 7};
            for (int x = 6; x <= 16; x++) for (int z = 4; z <= 8; z++) for (int y = 1; y <= 7; y++) {
                final int i = x - 7;
                final boolean open = z > 4 && z < 8 && i >= 0 && i < feet.length && y >= feet[i] && (y < 7 || feet[i] > 5);
                plot.level.setBlock(plot.origin.offset(x, y, z), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2);
            }
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(11, 8, 1), plot.origin.offset(11, 10, WIDE + 10))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            pig[0] = plot.put(EntityType.PIG, plot.at(9).add(0, 7, 0), m -> m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1));
            p[0] = plot.join("behind the wall", 16.5);
            p[0].player.teleportTo(plot.at(16.5).x, Y + 8, plot.at(16.5).z + 2);
        }).when("its land to be read", 60, () -> life(pig[0]).land != null && life(pig[0]).land.unread() == 0, () -> {
            pig[0].moveTo(plot.at(5.5).x, Y + 8, plot.at(5.5).z + 2, -90, 0);
            minds.tell(pig[0], "go", true);
        }).when("it to come round above", 500, () -> {
            lowest[0] = Math.min(lowest[0], pig[0].getY() - Y);
            check(!state(pig[0]).equals("stuck"), () -> "it finds no way, though one leads there above: " + plot.say());
            return pig[0].distanceTo(p[0].player) < 2.3;
        }, () -> {
            check(life(pig[0]).walks() != null, () -> "it goes by the game's navigation, so this shows nothing");
            check(lowest[0] > 5, () -> "it went down to " + lowest[0] + ", and its floor lies at 5");
            pig[0].discard();
            pig[0] = plot.put(EntityType.PIG, plot.at(11.5).add(0, 3, 2), m -> m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1));
        }).when("the land of the other to be read", 60, () -> life(pig[0]).land != null && life(pig[0]).land.unread() == 0, () -> {
            pig[0].moveTo(plot.at(5.5).x, Y + 8, plot.at(5.5).z + 2, -90, 0);
            minds.tell(pig[0], "go", true);
            lowest[0] = Double.MAX_VALUE;
        }).when("the other to come by the passage", 500, () -> {
            lowest[0] = Math.min(lowest[0], pig[0].getY() - Y);
            return pig[0].distanceTo(p[0].player) < 2.3;
        }, () -> {
            minds.trees.take(were);
            check(lowest[0] < 5, () -> "its home lies under its own floor, and it keeps above that: it went no lower than " + lowest[0]);
        });
    }

    /** Moved onto land that is not loaded and met there later, it has its mind still. */
    private void back(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final BlockPos there = plot.origin.offset(8, 1, 8 - 6 * 16); // the middle of its chunk: a step out of it, and it stands still
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(5, () -> {
            cow[0].setNoGravity(true);
            cow[0].teleportTo(there.getX(), there.getY(), there.getZ());
        }).after(3, () -> {
            check(minds.of(cow[0]) == null && !cow[0].isRemoved(), () -> "it never left the level, so this row shows nothing");
            final ChunkPos c = new ChunkPos(there);
            plot.chunks.add(c);
            plot.force(true);
        }).when("the land there to tick", 600, () -> plot.level.isPositionEntityTicking(there), () -> { }).after(10, () -> {
            check(minds.of(cow[0]) != null, () -> "it has no mind any more");
            minds.tell(cow[0], "guard", true);
        }).when("it to guard", 25, () -> state(cow[0]).equals("guarded"), () -> { }).after(2, () -> {
            check(!cow[0].hurt(plot.level.damageSources().cactus(), 2), () -> "it was hurt while nothing can");
        });
    }

    /** How far it fell is told as it lands, and one put down deep under the ground has not fallen. */
    private void fell(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[2];
        s.run(() -> {
            final BlockPos deep = new BlockPos(plot.origin.getX() + 8, -40, plot.origin.getZ() + 4);
            for (final BlockPos p : BlockPos.betweenClosed(deep.offset(-1, -1, -1), deep.offset(1, 2, 1))) plot.level.setBlock(p, (p.getY() < -40 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
            cow[0] = plot.put(EntityType.COW, Vec3.atBottomCenterOf(deep), m -> { });
            cow[1] = plot.put(EntityType.COW, plot.at(9).add(0, 5, 0), m -> { });
        }).after(3, () -> check(life(cow[1]).airborne > 0, () -> "it falls, and is not in the air")).after(40, () -> {
            check(life(cow[0]).fell < 0.5, () -> "put down at y -40, it fell " + life(cow[0]).fell);
            check(life(cow[1]).airborne == 0 && Math.abs(life(cow[1]).fell - 5) < 0.3, () -> "it fell 5 blocks, and was told " + life(cow[1]).fell);
        });
    }

    /** A pace is the same for the game's children, which it quickens. */
    private void baby(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final double[] from = new double[1];
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, 3, h -> h.setBaby(true));
            plot.join("chased", 22);
        }).when("it to run", 60, () -> state(husk[0]).equals("hunt.chase"), () -> { }).after(20, () -> from[0] = husk[0].getX()).after(40, () -> {
            final double ran = (husk[0].getX() - from[0]) / 40;
            check(husk[0].isBaby() && ran > 0.18 && ran < 0.22, () -> "it runs " + ran + " blocks a tick, not 0.2");
        });
    }

    /**
     * One that comes back fresh: from the start, whole, where it last stood well. Where that is blocked now, at home; where home is
     * too, beside it; and never outside its area.
     */
    private void fresh(final Script s) {
        final Plot plot = s.plot;
        final Mob[] sheep = new Mob[4];
        final double[] homes = {3, 9, 23, 37};
        s.run(() -> {
            for (int i = 0; i < 4; i++) sheep[i] = plot.put(EntityType.SHEEP, homes[i]);
        }).after(20, () -> {
            place(plot, sheep[0], 6);
            place(plot, sheep[1], 14);
            place(plot, sheep[2], 21);
            place(plot, sheep[3], 28); // a block beyond its area
            minds.tell(sheep[0], "stand", true);
        }).when("it to stand", 25, () -> state(sheep[0]).equals("stood"), () -> { }).after(25, () -> {
            minds.tell(sheep[0], "stand", false);
            life(sheep[0]).kept.land[1] = 12345; // which nobody would read there
            sheep[0].setHealth(2);
            for (int i = 0; i < 3; i++) {
                sheep[i].setNoGravity(true);
                sheep[i].teleportTo(sheep[i].getX() + 2, sheep[i].getY() + 8, sheep[i].getZ());
            }
            plot.fill(12, 16, 1, 5, Blocks.STONE); // where the second stood
            plot.fill(19, 26, 1, 5, Blocks.STONE); // where the third stood, and its home
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> { }).after(60, () -> plot.force(true))
                .when("them to come back", 400, () -> plot.ticking() && Stream.of(sheep).allMatch(m -> plot.level.getEntity(m.getUUID()) != null), () -> { }).after(5, () -> {
            final Mob[] now = Stream.of(sheep).map(m -> (Mob) plot.level.getEntity(m.getUUID())).toArray(Mob[]::new);
            check(now[0] != sheep[0], () -> "it was only out of sight");
            check(state(now[0]).equals("calm"), () -> "it came back in " + state(now[0]));
            check(life(now[0]).land.heights()[1] == 12345, () -> "it read its land anew");
            check(now[0].getHealth() == now[0].getMaxHealth(), () -> "it came back with " + now[0].getHealth() + " health");
            check(now[0].position().distanceTo(plot.at(6)) < 0.6, () -> "it came back at " + now[0].position().subtract(plot.at(0)) + ", and last stood at 6");
            final List<String> wrong = new ArrayList<>(); // all three are told: each shows another fault
            for (int i = 1; i < 4; i++) {
                final String where = " came back at " + now[i].position().subtract(plot.at(0));
                final AABB box = now[i].getBoundingBox().deflate(0.01);
                if (!plot.level.noBlockCollision(null, box)) wrong.add(i + where + ", in a wall");
                else if (plot.level.noBlockCollision(null, box.move(0, -0.1, 0))) wrong.add(i + where + ", in the air");
                else if (now[i].position().distanceTo(plot.at(homes[i])) > (i == 2 ? 6 : 0.6)) wrong.add(i + where + ", and its home is at " + homes[i]);
            }
            check(wrong.isEmpty(), () -> String.join("; ", wrong));
        });
    }

    /** In another world its home is where it came in, and it remembers no place of the first. */
    private void world(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(5, () -> minds.tell(cow[0], "stand", true)).when("it to stand", 25, () -> state(cow[0]).equals("stood"), () -> {
            check(life(cow[0]).mind().memory().get("den") != null, () -> "it remembers no place to forget");
            final Vec3 to = new Vec3(8.5, 100, 8.5);
            final Entity there = cow[0].changeDimension(new DimensionTransition(plot.level.getServer().getLevel(Level.NETHER), to, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
            final Life l = life((Mob) there);
            try {
                check("stood".equals(l.save().at()), () -> "it lost its state: " + l.save());
                check(l.kept.home.distanceTo(to) < 1, () -> "its home is " + l.kept.home + ", in the world it left");
                check(l.save().memory().containsKey("den") && l.save().memory().get("den") == null, () -> "it remembers " + l.save());
            } finally {
                there.discard();
            }
        });
    }

    /** One that was carried off in a jar, say, and let out: it is the same one and was told the same, but its home is here, and it remembers no place. */
    private void carried(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(5, () -> minds.tell(cow[0], "stand", true)).when("it to stand", 25, () -> state(cow[0]).equals("stood"), () -> {
            check(life(cow[0]).mind().memory().get("den") != null, () -> "it remembers no place to forget");
            final net.minecraft.nbt.CompoundTag jar = new net.minecraft.nbt.CompoundTag();
            cow[0].save(jar);
            cow[0].discard();
            final Vec3 to = cow[0].position().add(6, 0, 0);
            final Mob out = (Mob) EntityType.loadEntityRecursive(jar, plot.level, e -> e);
            out.moveTo(to.x, to.y, to.z);
            check(plot.level.addFreshEntity(out), () -> "it was not let out");
            final Life l = life(out);
            try {
                check(out.getUUID().equals(cow[0].getUUID()), () -> "it is another one");
                check(l.kept.home.distanceTo(to) < 1, () -> "its home is " + l.kept.home + ", and it was let out at " + to);
                check(l.save().memory().containsKey("den") && l.save().memory().get("den") == null, () -> "it remembers " + l.save());
                check(l.kept.told.contains("stand"), () -> "it forgot what it was told: " + l.kept.told);
            } finally {
                out.discard();
            }
        });
    }

    /** A task that ends lets its state go on: it strolls once, and is calm. */
    private void stroll(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final Vec3[] from = new Vec3[1];
        final Vec3[] goal = new Vec3[1];
        s.run(() -> cow[0] = plot.put(EntityType.COW, 9)).after(5, () -> minds.tell(cow[0], "stroll", true)).when("it to stroll", 25, () -> state(cow[0]).equals("stroll"), () -> from[0] = cow[0].position())
                .when("it to have strolled", 300, () -> {
                    if (!state(cow[0]).equals("stroll")) return state(cow[0]).equals("calm");
                    final var way = cow[0].getNavigation().getPath();
                    if (way != null && way.getEndNode() != null) goal[0] = Vec3.atBottomCenterOf(way.getEndNode().asBlockPos());
                    return false;
                }, () -> {
                    check(life(cow[0]).mind().memory().get("strolled").equals(1.0), () -> "it remembers " + life(cow[0]).mind().memory());
                    check(goal[0] != null, () -> "it set out for nowhere");
                    // not how far it came: it walks about before, and from the edge of its block the next one is a step of 0.2 blocks
                    final Vec3 off = cow[0].position().subtract(goal[0]);
                    check(Math.max(Math.abs(off.x), Math.abs(off.z)) < 0.75, () -> "it was to stroll to " + goal[0] + ", and is at " + cow[0].position());
                    final double far = cow[0].position().distanceTo(from[0]);
                    check(far < 4.5, () -> "it strolled " + far + " blocks, and may go 3");
                });
    }

    /** Called, it comes; called off, it lets it be. */
    private void called(final Script s) {
        final Plot plot = s.plot;
        final Mob[] cow = new Mob[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            cow[0] = plot.put(EntityType.COW, 9);
            p[0] = plot.join("calls", 25);
        }).after(5, () -> {
            check(state(cow[0]).equals("calm"), () -> "nobody calls it, and it is in " + state(cow[0]));
            minds.call(cow[0], p[0].player);
        }).when("it to come", 10, () -> state(cow[0]).equals("come"), () -> { }).when("it to be there", 200, () -> state(cow[0]).equals("there"), () -> {
            check(cow[0].distanceTo(p[0].player) < 3.2, () -> "it is there, " + cow[0].distanceTo(p[0].player) + " blocks away");
            minds.call(cow[0], null);
        }).when("it to be calm", 10, () -> state(cow[0]).equals("calm"), () -> { });
    }

    /** Slantwise over open ground it runs in one straight line, at its pace in every tick. */
    private void straight(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        final Vec3[] ends = new Vec3[2];
        final double[] seen = {9, 0, 0};
        s.run(() -> {
            husk[0] = plot.put(EntityType.HUSK, plot.at(3).add(0, 0, -3.5), m -> { });
            ends[1] = plot.at(21).add(0, 0, 3); // within the 20 blocks it senses
            plot.join("slantwise", 21).player.teleportTo(ends[1].x, ends[1].y, ends[1].z);
        }).when("it to run", 60, () -> state(husk[0]).equals("hunt.chase"), () -> ends[0] = husk[0].position()).after(15, () -> { }).when("it to have run 40 ticks", 60, () -> {
            final Vec3 way = ends[1].subtract(ends[0]).normalize();
            final Vec3 at = husk[0].position().subtract(ends[0]);
            seen[0] = Math.min(seen[0], life(husk[0]).speed);
            seen[1] = Math.max(seen[1], Math.abs(at.x * way.z - at.z * way.x));
            return ++seen[2] >= 40;
        }, () -> {
            check(seen[0] > 0.19, () -> "it slowed to " + seen[0] + " blocks a tick");
            check(seen[1] < 0.5, () -> "it left the straight line by " + seen[1] + " blocks");
            check(life(husk[0]).ahead().equals("open"), () -> "it says of open ground: " + life(husk[0]).ahead());
        });
    }

    /** Fire in the straight line is gone round. */
    private void fire(final Script s) {
        final Plot plot = s.plot;
        final Mob[] husk = new Mob[1];
        s.run(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(plot.origin.offset(12, 0, 3), plot.origin.offset(12, 0, 5))) {
                plot.level.setBlock(p, Blocks.NETHERRACK.defaultBlockState(), 2);
                plot.level.setBlock(p.above(), Blocks.FIRE.defaultBlockState(), 2);
            }
            husk[0] = plot.put(EntityType.HUSK, 4);
            plot.join("behind the fire", 20);
        }).when("it to reach them", 300, () -> {
            check(!husk[0].isOnFire(), () -> "it ran through the fire");
            return state(husk[0]).equals("hunt.reach");
        }, () -> { });
    }

    /** What lies on its way: stairs before it is on them, something to go round, and open ground again. */
    private void ahead(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            for (int i = 0; i < 4; i++) plot.fill(22 + i, LONG - 1, i + 1, i + 1, Blocks.STONE);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 5);
            p[0] = plot.join("up the stairs", 32);
            p[0].player.teleportTo(p[0].player.getX(), Y + 5, p[0].player.getZ());
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("it to set out", 20, () -> state(golem[0]).equals("come.open"), () -> { }).when("it to see the stairs", 120, () -> state(golem[0]).equals("come.steep"), () -> {
            final double x = golem[0].getX() - plot.at(0).x;
            check(x > 12 && x < 21, () -> "it saw the stairs at " + x);
        }).when("it to be up", 200, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].getY() > Y + 4.9, () -> "it is there, at height " + (golem[0].getY() - Y));
            minds.call(golem[0], null);
            place(plot, golem[0], 4);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(10, 1, 0), plot.origin.offset(10, 4, 5))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            // close behind it, or looking the wrong way would read much the same
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(1, 1, 0), plot.origin.offset(1, 4, 5))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            look(plot, p[0], 18);
        }).after(5, () -> {
            final double clear = (Double) life(golem[0]).senses.read("clear");
            check(clear > 3.4 && clear < 5.4, () -> "a wall stands 5.3 blocks ahead, and it reads " + clear);
            minds.call(golem[0], p[0].player);
        }).when("it to go round", 20, () -> state(golem[0]).equals("come.round"), () -> { }).when("the way to be open again", 200, () -> state(golem[0]).equals("come.open"), () -> { })
                .when("it to be there", 200, () -> state(golem[0]).equals("there"), () -> { });
    }

    /** Its box is its state's, never grown into a block, and under a roof that the box fits it is not walled in. */
    private void box(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        s.run(() -> {
            golem[0] = plot.put(EntityType.IRON_GOLEM, 9);
            plot.join("near", 20); // so that it thinks each tick
        }).after(5, () -> {
            check(Math.abs(golem[0].getBoundingBox().getYsize() - 2.7) < 0.01, () -> "it stands " + golem[0].getBoundingBox().getYsize() + " high");
            minds.tell(golem[0], "low", true);
        }).after(5, () -> {
            check(Math.abs(golem[0].getBoundingBox().getYsize() - 1.2) < 0.01, () -> "it crouches " + golem[0].getBoundingBox().getYsize() + " high");
            plot.fill(6, 12, 3, 3, Blocks.STONE);
            minds.tell(golem[0], "low", false);
        }).when("it to be calm", 20, () -> state(golem[0]).equals("calm"), () -> { }).after(30, () -> {
            check(golem[0].getBoundingBox().getYsize() < 1.3, () -> "it stood up into the roof: " + golem[0].getBoundingBox().getYsize());
            check(golem[0].getHealth() == golem[0].getMaxHealth(), () -> "it suffocates under a roof that its box fits");
            golem[0].getData(minds.looks).laid = 0; // as after a reload: how high it was laid is not saved
        }).after(5, () -> {
            check(plot.level.noCollision(golem[0], golem[0].getBoundingBox().deflate(0.02)), () -> "loaded under a roof it stands in it: " + golem[0].getBoundingBox().getYsize());
            plot.fill(6, 12, 3, 3, Blocks.AIR);
        }).after(5, () -> check(Math.abs(golem[0].getBoundingBox().getYsize() - 2.7) < 0.01, () -> "it stands up again only " + golem[0].getBoundingBox().getYsize() + " high"));
    }

    /** A clip is told to all who see it, once each time it is played, and is over when its ticks are. */
    private void clip(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final String[] was = new String[1];
        s.run(() -> {
            golem[0] = plot.put(EntityType.IRON_GOLEM, 9);
            plot.join("watches", 14);
        }).after(5, () -> {
            check(InstinctApi.clip(golem[0]).isEmpty(), () -> "it plays " + InstinctApi.clip(golem[0]));
            minds.tell(golem[0], "wave", true);
        }).when("it to wave", 10, () -> !InstinctApi.clip(golem[0]).isEmpty(), () -> {
            was[0] = InstinctApi.clip(golem[0]);
            final String[] w = was[0].split(" ");
            check(w.length == 3 && w[2].equals("wave") && Math.abs(Long.parseLong(w[1]) - plot.level.getGameTime()) <= 1, () -> "it is told as " + was[0] + " at " + plot.level.getGameTime());
        }).after(9, () -> check(InstinctApi.clip(golem[0]).equals(was[0]), () -> "its clip was cut short")).after(6, () -> {
            check(InstinctApi.clip(golem[0]).isEmpty() && state(golem[0]).equals("calm"), () -> "it does not end: " + InstinctApi.clip(golem[0]) + " in " + state(golem[0]));
        }).when("it to wave again", 60, () -> !InstinctApi.clip(golem[0]).isEmpty(), () -> check(!InstinctApi.clip(golem[0]).split(" ")[0].equals(was[0].split(" ")[0]), () -> "the second time is told as the first"));
    }

    /** While its state says so its own goals run, and no longer. */
    private void own(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final BooleanSupplier greedy = () -> golem[0].goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getGoal() instanceof Greedy);
        s.run(() -> golem[0] = plot.put(EntityType.IRON_GOLEM, 9, g -> g.goalSelector.addGoal(0, new Greedy()))).after(10, () -> {
            check(!greedy.getAsBoolean(), () -> "its own goal runs beside its mind");
            minds.tell(golem[0], "free", true);
        }).when("its own goal to run", 25, greedy, () -> minds.tell(golem[0], "free", false)).when("it to be calm", 25, () -> state(golem[0]).equals("calm"), () -> { }).after(4, () -> check(!greedy.getAsBoolean(), () -> "its own goal runs on"));
    }

    /** Whoever is outside its area is nobody, near as they are: beyond its edge, or too high above it. */
    private void area(final Script s) {
        final Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            pig[0] = plot.put(EntityType.PIG, 9);
            p[0] = plot.join("at the edge", 19);
        }).after(20, () -> {
            check(state(pig[0]).equals("calm"), () -> "it sees one 10 blocks off, 2 beyond its area");
            p[0].player.setNoGravity(true);
            p[0].player.setDeltaMovement(Vec3.ZERO); // one that stands is always about to fall
            p[0].player.teleportTo(plot.at(12).x, Y + 9, plot.at(12).z);
        }).after(20, () -> {
            check(p[0].player.position().distanceTo(plot.at(9)) > 8.3, () -> "they are not above its area, so this shows nothing: " + plot.say());
            check(!state(pig[0]).equals("sees"), () -> "it sees one 8 blocks up and 3 aside, half a block beyond its area: " + plot.say()); // by now it is alone
            p[0].player.setNoGravity(false);
            look(plot, p[0], 15);
        }).when("it to see them inside", 20, () -> state(pig[0]).equals("sees"), () -> { })
                // who is in its area is looked for every ten ticks, so it may know them before it counts them
                .after(12, () -> check((Double) life(pig[0]).senses.read("empty") < 15, () -> "someone is in it, and it counts " + life(pig[0]).senses.read("empty")))
                .after(1, () -> look(plot, p[0], 19)).when("it to let go of who steps out", 20, () -> state(pig[0]).equals("calm"), () -> { })
                .after(20, () -> check(!state(pig[0]).equals("alone"), () -> "it takes its area for empty at once")).when("it to know that it is alone", 60, () -> state(pig[0]).equals("alone"), () -> { });
    }

    /** The surface is the bare land as it lay there when the creature came: under trees nobody is deep, nor under what is built later. Its floor holds it. */
    private void land(final Script s) {
        final Plot plot = s.plot;
        final Mob[] pig = new Mob[3];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            plot.yard(38);
            cover(plot, -4, 17, 9, (x, z) -> ((x >> 2) + (z >> 2) & 1) == 0 ? Blocks.OAK_LOG : Blocks.OAK_LEAVES);
            // no height is read over the hole: it lies between two rows of them
            cover(plot, 18, 46, 7, (x, z) -> x >= 25 && x <= 27 && z >= 5 && z <= 7 ? Blocks.AIR : Blocks.STONE);
            pig[0] = plot.put(EntityType.PIG, 9);
            pig[1] = plot.put(EntityType.PIG, 32);
            pig[2] = plot.put(EntityType.PIG, plot.at(28.5).add(0, 7, 0), m -> { });
            p[0] = plot.join("under trees", 13);
        }).when("their land to be read", 60, () -> Stream.of(pig).allMatch(m -> life(m).land != null && life(m).land.unread() == 0), () -> { })
                .when("it to see them under the trees", 20, () -> state(pig[0]).equals("sees"), () -> cover(plot, -4, 17, 7, (x, z) -> Blocks.STONE)).after(25, () -> {
                    check(state(pig[0]).equals("sees"), () -> "a roof built later makes them too deep: " + plot.say());
                    look(plot, p[0], 36);
                }).after(25, () -> {
                    check(!state(pig[1]).equals("sees"), () -> "it sees one 6 under the land, and its area goes 5: " + plot.say());
                    check(life(pig[2]).kept.stood != null, () -> "it does not know where it stood: " + plot.say());
                    check(!life(pig[2]).leadsOut(way(plot, 28, 7, 24, 7), null), () -> "a way over its land leads out");
                    check(life(pig[2]).leadsOut(way(plot, 28, 7, 26, 0, 24, 7), null), () -> "a way under its floor leads nowhere out");
                    check(!life(pig[1]).leadsOut(way(plot, 32, 0, 30, 0), null), () -> "one that lives below its own floor cannot go anywhere");
                    check(life(pig[1]).leadsOut(way(plot, 32, 0, 44, 0), null), () -> "no edge holds one that lives below its own floor");
                    pig[2].moveTo(plot.at(26.5).x, Y + 8, plot.at(26.5).z + 2);
                }).when("it to fall through its floor", 40, () -> pig[2].getY() < Y + 2, () -> { })
                .when("it to be back where it stood", 40, () -> pig[2].position().distanceTo(plot.at(28.5).add(0, 7, 0)) < 0.6, () -> {
                    minds.call(pig[2], p[0].player);
                    pig[2].moveTo(plot.at(26.5).x, Y + 8, plot.at(26.5).z + 2);
                }).when("it to go down there called", 40, () -> pig[2].getY() < Y + 2, () -> { })
                .after(15, () -> minds.call(pig[2], null))
                .after(25, () -> {
                    check(pig[2].getY() < Y + 2, () -> "one that was led under its floor jumps home: " + plot.say());
                    final int[][] round = {{25, 5}, {25, 6}, {25, 7}, {26, 7}, {27, 7}, {27, 6}}; // a stair round the hole
                    for (int i = 0; i < round.length; i++) for (int y = 1; y <= i + 1; y++) plot.level.setBlock(plot.origin.offset(round[i][0], y, round[i][1]), Blocks.STONE.defaultBlockState(), 2);
                    pig[2].moveTo(plot.at(26.5).x, Y + 1, plot.at(26.5).z + 2);
                    minds.tell(pig[2], "stroll", true);
                }).when("it to stroll home", 300, () -> pig[2].position().distanceTo(plot.at(28.5).add(0, 7, 0)) < 2.5, () -> { });
    }

    /** A way of the game's by the blocks above so many x and y of the plot. */
    private static net.minecraft.world.level.pathfinder.Path way(final Plot plot, final int... at) {
        final List<net.minecraft.world.level.pathfinder.Node> nodes = new ArrayList<>();
        for (int i = 0; i < at.length; i += 2) nodes.add(new net.minecraft.world.level.pathfinder.Node(plot.origin.getX() + at[i], Y + 1 + at[i + 1], plot.origin.getZ() + 4));
        return new net.minecraft.world.level.pathfinder.Path(nodes, nodes.getLast().asBlockPos(), true);
    }

    private static void cover(final Plot plot, final int fromX, final int toX, final int y, final BiFunction<Integer, Integer, Block> with) {
        for (int x = fromX; x <= toX; x++) for (int z = -11; z <= WIDE + 10; z++) plot.level.setBlock(plot.origin.offset(x, y, z), with.apply(x, z).defaultBlockState(), 2);
    }

    /** It never leaves its area: not by a way that leads round outside, nor by a push. Only whoever calls it by command leads it out. */
    private void edge(final Script s) {
        final Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] n = new int[1];
        final Runnable inside = () -> {
            final double off = pig[0].position().distanceTo(plot.at(9));
            check(off <= 8, () -> "it is " + off + " blocks from home, and its area is 8 round it; " + plot.say());
        };
        s.run(() -> {
            plot.yard(30);
            // the way round its end leads a block and more outside
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(11, 1, -11), plot.origin.offset(11, 3, 12))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            pig[0] = plot.put(EntityType.PIG, 9);
            p[0] = plot.join("behind the wall", 14);
            p[0].player.teleportTo(plot.at(13).x, Y + 1, plot.at(13).z + 5.5);
        }).after(5, () -> {
            pig[0].moveTo(plot.at(9).x, Y + 1, plot.at(9).z + 5.5, -90, 0);
            minds.tell(pig[0], "go", true);
        }).when("it to see that no way leads there inside", 200, () -> {
            inside.run();
            return state(pig[0]).equals("stuck");
        }, () -> {
            final net.minecraft.world.level.pathfinder.Path round = pig[0].getNavigation().createPath(p[0].player, 1);
            check(round != null && round.canReach(), () -> "the game knows no way round, so this shows nothing: " + plot.say());
            minds.tell(pig[0], "go", false);
            final Entity cart = EntityType.MINECART.create(plot.level);
            cart.moveTo(plot.at(5));
            plot.level.addFreshEntity(cart);
            check(!pig[0].startRiding(cart, true), () -> "a cart may take it anywhere");
            cart.discard();
            place(plot, pig[0], 16);
        }).after(3, () -> pig[0].setDeltaMovement(1.5, 0.4, 0)).when("it to land", 60, () -> {
            inside.run();
            return ++n[0] > 5 && pig[0].onGround();
        }, () -> {
            place(plot, pig[0], 13);
            p[0].player.teleportTo(plot.at(14.6).x, Y + 1, plot.at(14.6).z + 5.6); // inside by less than a tenth, and a straight way ends outside
            minds.tell(pig[0], "go", true);
        }).when("it to come to one just inside", 120, () -> {
            check(!state(pig[0]).equals("stuck"), () -> "it takes one just inside for one it cannot get at: " + plot.say());
            return pig[0].distanceTo(p[0].player) < 2.6;
        }, () -> {
            minds.tell(pig[0], "go", false);
            look(plot, p[0], 26);
            minds.call(pig[0], p[0].player);
        }).when("it to come out to who calls it", 300, () -> pig[0].getX() - plot.at(0).x > 22, () -> { });
    }

    /** A test creature's leap: 8 blocks ahead in 16 ticks, from the edge. It counts how often it is told that it is over. */
    private static void leaps(final String type, final int[] overs, final int breaksAt) {
        InstinctApi.crosses(type, Rows::leap, flies(overs, breaksAt));
    }

    private static void leap(final Mob mob, final InstinctApi.Ask ask) {
        if (ask.clear() > 2.5) return;
        final double far = Math.hypot(ask.x() - mob.getX(), ask.z() - mob.getZ());
        final double dx = (ask.x() - mob.getX()) / far;
        final double dz = (ask.z() - mob.getZ()) / far;
        ask.offer("leap", dx + " " + dz, mob.getX() + dx * 8, mob.getY(), mob.getZ() + dz * 8);
    }

    private static InstinctApi.Move flies(final int[] overs, final int breaksAt) {
        return (mob, leg) -> {
            if (leg.over()) {
                overs[0]++;
                return;
            }
            final String[] way = leg.plan().split(" ");
            final int t = leg.age();
            if (t == breaksAt) {
                leg.fail("the test breaks it off");
                return;
            }
            leg.stage(t < 3 ? "lead" : "air");
            final double up = (15 - 2 * t) * 8 / 256.0; // the rise of 8u(1 - u) from one sixteenth to the next
            mob.setDeltaMovement(Double.parseDouble(way[0]) / 2, up, Double.parseDouble(way[1]) / 2);
            mob.fallDistance = 0;
            if (t == 15) leg.done("hands");
        };
    }

    /** What it can walk round it walks round, and asks nobody. Over a gap that nothing leads round it asks, leaps when its tree says so, and goes on. */
    private void cross(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] overs = new int[1];
        s.run(() -> {
            leaps("minecraft:iron_golem", overs, -1);
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(8, 1, 0), plot.origin.offset(8, 4, 5))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 4);
            p[0] = plot.join("behind the wall", 14);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("it to walk round the wall", 200, () -> state(golem[0]).equals("there"), () -> {
            check(life(golem[0]).asked == 0, () -> "it asked " + life(golem[0]).asked + " times how to cross what it could walk round");
            minds.call(golem[0], null);
            look(plot, p[0], 34);
        }).when("it to be calm", 20, () -> state(golem[0]).equals("calm"), () -> minds.call(golem[0], p[0].player)).when("it to leap", 200, () -> state(golem[0]).equals("come.over"), () -> {
            check(life(golem[0]).stage().equals("lead"), () -> "it begins with " + life(golem[0]).stage());
            check(life(golem[0]).senses.read("crossing").equals("leap"), () -> "it leapt on the offer of a " + life(golem[0]).senses.read("crossing"));
        }).after(6, () -> {
            check(life(golem[0]).stage().equals("air") && golem[0].getY() > Y + 1.5, () -> "six ticks on it is in its " + life(golem[0]).stage() + ", at height " + (golem[0].getY() - Y));
            check(!InstinctApi.boxed(golem[0]), () -> "its state lays its box in the air too");
            check(overs[0] == 0, () -> "it is told in the air that it is over");
        }).when("it to run on", 20, () -> state(golem[0]).equals("come.open"), () -> {
            check(overs[0] == 1, () -> "it was told " + overs[0] + " times that it is over");
            check(life(golem[0]).stage().equals("none") && life(golem[0]).landed.equals("hands"), () -> "it is past it, in " + life(golem[0]).stage() + ", on its " + life(golem[0]).landed);
            check(golem[0].getX() - plot.at(0).x > 24, () -> "it is at " + (golem[0].getX() - plot.at(0).x) + ", not across");
        }).when("it to be there", 200, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].getX() - plot.at(0).x > 30, () -> "it is there, at " + (golem[0].getX() - plot.at(0).x));
            check(life(golem[0]).asked < 25, () -> "it asked " + life(golem[0]).asked + " times");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** A crossing that breaks is over; where none is offered it says that there is no way, and stops asking; and none leads out of an area. */
    private void crossNot(final Script s) {
        final Plot plot = s.plot;
        final Mob[] who = new Mob[2];
        final StandIn[] p = new StandIn[1];
        final int[] overs = new int[1];
        final int[] asked = new int[1];
        final int[] pause = {999};
        s.run(() -> {
            leaps("minecraft:iron_golem", overs, 1);
            plot.fill(14, 18, 0, 0, Blocks.AIR);
            who[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("across", 28);
        }).after(5, () -> minds.call(who[0], p[0].player)).when("its leap to break", 200, () -> state(who[0]).equals("broken"), () -> {
            check(overs[0] == 1 && life(who[0]).stage().equals("none"), () -> "it was told " + overs[0] + " times that it is over, and is in " + life(who[0]).stage());
            minds.call(who[0], null);
            place(plot, who[0], 6);
            final int[] looked = new int[2];
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> { // each look takes seven ticks, longer than the pause after it, and it stands meanwhile
                if (!ask.goesOn()) {
                    if (looked[1] > 0) pause[0] = Math.min(pause[0], mob.tickCount - looked[1]);
                    looked[0] = 0;
                }
                looked[1] = mob.tickCount;
                if (ask.clear() >= 3) return;
                if (++looked[0] < 7) ask.later(true);
                else ask.halt();
            }, (mob, leg) -> { });
        }).when("it to be calm", 20, () -> state(who[0]).equals("calm"), () -> minds.call(who[0], p[0].player)).when("it to find no way", 300, () -> state(who[0]).equals("there"), () -> {
            check(who[0].getX() - plot.at(0).x < 15, () -> "it is across");
            check(who[0].getX() - plot.at(0).x > 13.2, () -> "it gave up at " + (who[0].getX() - plot.at(0).x) + ", before the edge");
            asked[0] = life(who[0]).asked;
            check(asked[0] > 3 && asked[0] < 30, () -> "it asked " + asked[0] + " times");
            check(pause[0] >= 5, () -> "it began a look " + pause[0] + " ticks after the one before");
        }).after(60, () -> {
            check(life(who[0]).asked - asked[0] < 3, () -> "it asks on and on: " + (life(who[0]).asked - asked[0]) + " times in 60 ticks");
            who[0].discard();
            leaps("minecraft:pig", overs, -1);
            who[1] = plot.put(EntityType.PIG, 9);
        }).after(5, () -> minds.call(who[1], p[0].player)).when("the pig to be stuck", 300, () -> {
            check(!state(who[1]).equals("come.over"), () -> "it leaps out of its area");
            return state(who[1]).equals("stuck");
        }, () -> {
            check(life(who[1]).asked > 3, () -> "it asked only " + life(who[1]).asked + " times");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
            InstinctApi.crosses("minecraft:pig", null, null);
        });
    }

    /** It sees how fast someone comes nearer or goes off, whichever of the two moves, and says nothing of whom it has only just seen. */
    private void closing(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] at = {24};
        final double[] said = new double[1];
        final int[] n = {0};
        final DoubleFunction<BooleanSupplier> walks = by -> () -> {
            at[0] += by;
            final Vec3 to = plot.at(at[0]);
            p[0].player.teleportTo(to.x, to.y, to.z);
            said[0] = (Double) life(golem[0]).senses.read("nearing");
            return ++n[0] >= 14;
        };
        s.run(() -> {
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("walks", at[0]);
            minds.tell(golem[0], "low", true);
            minds.call(golem[0], p[0].player);
        }).after(5, () -> check((Double) life(golem[0]).senses.read("nearing") == 0, () -> "it says how fast one comes whom it has only just seen"))
                .when("them to come", 20, walks.apply(-0.25), () -> {
                    check(Math.abs(said[0] - 0.25) < 0.03, () -> "they come 0.25 blocks a tick nearer, and it says " + said[0]);
                    n[0] = 0;
                }).when("them to go off", 20, walks.apply(0.25), () -> {
                    check(Math.abs(said[0] + 0.25) < 0.03, () -> "they go 0.25 blocks a tick off, and it says " + said[0]);
                    n[0] = 0;
                }).when("them to stand", 20, walks.apply(0), () -> check(Math.abs(said[0]) < 0.03, () -> "they stand, and it says " + said[0]))
                .run(() -> {
                    minds.tell(golem[0], "low", false); // now it goes to them
                }).when("it to run", 60, () -> {
                    said[0] = (Double) life(golem[0]).senses.read("nearing");
                    return life(golem[0]).speed > 0.1 && golem[0].distanceTo(p[0].player) < 16;
                }, () -> check(Math.abs(said[0] - life(golem[0]).speed) < 0.05, () -> "it runs at them at " + life(golem[0]).speed + ", and it says " + said[0]));
    }

    /** One who runs straight away from it a little slower than it runs is caught, and not followed for ever a few steps behind. */
    private void chase(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] at = {7};
        final int[] n = new int[2];
        s.run(() -> {
            golem[0] = plot.put(EntityType.IRON_GOLEM, 2);
            p[0] = plot.join("flees", at[0]);
            minds.tell(golem[0], "chase", true);
            minds.call(golem[0], p[0].player);
        }).when("it to run at them", 20, () -> state(golem[0]).equals("chase") && golem[0].distanceTo(p[0].player) < 4.5, () -> n[1] = life(golem[0]).looks)
                .when("it to catch one who runs from it", 100, () -> {
                    if (state(golem[0]).equals("there")) return true;
                    n[0]++;
                    at[0] += 0.28;
                    final Vec3 to = plot.at(at[0]);
                    p[0].player.teleportTo(to.x, to.y, to.z);
                    return false;
                }, () -> {
                    check(n[0] > 30, () -> "it was there after " + n[0] + " ticks, so this row shows nothing");
                    check(golem[0].distanceTo(p[0].player) < 2.3, () -> "it gave up " + golem[0].distanceTo(p[0].player) + " blocks from them");
                    final int looks = life(golem[0]).looks - n[1];
                    check(looks < n[0] / 3, () -> "it looked for its way " + looks + " times in " + n[0] + " ticks");
                });
    }

    /** Whom the test creature's blow ran its outcome on, as often as it did. */
    private static final List<UUID> STRUCK = new ArrayList<>();

    static void registerHeddle(final RegisterHeddleEvent e) {
        e.outcome(ResourceLocation.fromNamespaceAndPath("instinct", "test_struck"), (settings, reader) -> DataResult.success(struck(settings)));
    }

    private static Outcome struck(final JsonObject settings) {
        return new Outcome() {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                ctx.entity().ifPresent(x -> STRUCK.add(x.getUUID()));
            }

            @Override
            public JsonElement source() {
                return settings;
            }
        };
    }

    /** A clip that carries its body takes it straight on at its own speed, and its blow falls once, at its mark: it hurts, it pushes, and its outcome runs. */
    private void hit(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] was = new double[2];
        final BooleanSupplier hurt = () -> p[0].player.getHealth() < p[0].player.getMaxHealth();
        s.run(() -> {
            STRUCK.clear();
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("struck", 10);
        }).after(SPARED, () -> {
            minds.tell(golem[0], "charge", true);
            minds.call(golem[0], p[0].player);
        }).when("it to charge", 10, () -> state(golem[0]).equals("charge"), () -> was[0] = golem[0].getX())
                .after(4, () -> check(!hurt.getAsBoolean() && STRUCK.isEmpty(), () -> "it strikes before its mark, " + (p[0].player.getX() - golem[0].getX()) + " blocks off"))
                .when("its blow", 8, () -> {
                    p[0].player.invulnerableTime = 0; // or the game itself refuses a second blow
                    was[1] = Math.max(was[1], p[0].player.getDeltaMovement().x);
                    return hurt.getAsBoolean();
                }, () -> was[1] = Math.max(was[1], p[0].player.getDeltaMovement().x)).when("it to be done", 30, () -> {
                    p[0].player.invulnerableTime = 0;
                    return state(golem[0]).equals("spent");
                }, () -> {
                    final double went = golem[0].getX() - was[0];
                    check(went > 5.4 && went < 6.6, () -> "its clip carried it " + went + " blocks, not 6");
                    check(Math.abs(golem[0].getZ() - plot.at(0).z) < 0.3, () -> "it did not go straight: " + plot.say());
                    check(STRUCK.equals(List.of(p[0].player.getUUID())), () -> "its outcome ran on " + STRUCK);
                    check(was[1] > 0.6, () -> "it pushed them on at only " + was[1] + " blocks a tick");
                    final double since = (Double) life(golem[0]).senses.read("struck");
                    check(since > 6 && since < 20, () -> "it says that it struck " + since + " ticks ago");
                });
    }

    /** It strikes nobody behind a wall or to its side, and is carried into no wall and over no edge. */
    private void hitNot(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final BooleanSupplier struck = () -> !STRUCK.isEmpty() || p[0].player.getHealth() < p[0].player.getMaxHealth();
        s.run(() -> {
            STRUCK.clear();
            plot.fill(10, 10, 1, 4, Blocks.STONE);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("behind a wall", 11.4);
        }).after(SPARED, () -> {
            minds.tell(golem[0], "charge", true);
            minds.call(golem[0], p[0].player);
        }).when("it to charge", 10, () -> state(golem[0]).equals("charge"), () -> { }).when("it to be done at the wall", 40, () -> state(golem[0]).equals("spent"), () -> {
            check(!struck.getAsBoolean(), () -> "it strikes through a wall"); // first: a blow pushes them out of reach
            check(p[0].player.distanceTo(golem[0]) < 3.5, () -> "it is out of reach, so this shows nothing: " + plot.say());
            check(golem[0].getX() - plot.at(0).x < 8.9, () -> "it was carried into the wall: " + plot.say());
            minds.tell(golem[0], "charge", false);
            minds.call(golem[0], null);
            plot.fill(10, 10, 1, 4, Blocks.AIR);
            plot.fill(16, LONG - 1, 0, 0, Blocks.AIR);
            place(plot, golem[0], 12);
            p[0].player.teleportTo(plot.at(14.5).x, plot.at(0).y, plot.at(0).z + 2.3);
        }).when("it to be calm", 20, () -> state(golem[0]).equals("calm"), () -> {
            minds.tell(golem[0], "charge", true);
            minds.call(golem[0], p[0].player);
        }).when("it to charge at the edge", 10, () -> state(golem[0]).equals("charge"), () -> { }).when("it to be done at the edge", 40, () -> state(golem[0]).equals("spent"), () -> {
            check(!struck.getAsBoolean(), () -> "it strikes one to its side");
            check(golem[0].onGround() && Math.abs(golem[0].getY() - Y - 1) < 0.01, () -> "it was carried over the edge: " + plot.say());
            check(golem[0].getX() - plot.at(0).x > 13.5, () -> "it stopped long before the edge: " + plot.say());
        });
    }

    /** In a pond that gives it no room for the run its bite needs, it bites from where it stands. */
    private void bitePond(final Script s) {
        final Mob[] fox = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] last = new int[2];
        cornered(s, fox, p, true);
        for (int i = 0; i < 3; i++) biteStanding(s, fox, p, last, null);
    }

    /** And in a room of three by three; there one who steps aside as it opens its jaws is not hurt. */
    private void biteRoom(final Script s) {
        final Mob[] fox = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] last = new int[2];
        cornered(s, fox, p, false);
        for (int i = 0; i < 2; i++) biteStanding(s, fox, p, last, null);
        biteStanding(s, fox, p, last, s.plot.at(10.5));
    }

    /** A player at the bottom of a pond of 6 by 5 blocks, 5 deep, or in a closed room of 3 by 3, and one that hunts them by a hound's rules. */
    private void cornered(final Script s, final Mob[] fox, final StandIn[] p, final boolean pond) {
        final Plot plot = s.plot;
        s.run(() -> {
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(5, 1, 0), plot.origin.offset(18, 5, 8))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            final BlockPos to = pond ? plot.origin.offset(14, 5, 6) : plot.origin.offset(11, 3, 5);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(9, 1, pond ? 2 : 3), to)) plot.level.setBlock(b, (pond ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
            p[0] = plot.join("cornered", pond ? 12 : 10.5);
        }).after(SPARED, () -> fox[0] = plot.put(EntityType.FOX, pond ? 9.6 : 9.45, m -> {
            m.getAttribute(Attributes.SCALE).setBaseValue(0.8 / 0.6);
            m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1);
        }));
    }

    /** Its next bite: from where it stands, no sooner than it rests, shown before it lands; and it hurts whoever does not step aside. */
    private void biteStanding(final Script s, final Mob[] fox, final StandIn[] p, final int[] last, @Nullable final Vec3 round) {
        final Vec3[] at = new Vec3[2]; // where they are, and a tick of their step aside
        final BooleanSupplier stays = () -> { // where they are, whatever pushes them, and with all their breath
            if (at[0] == null) at[0] = p[0].player.position();
            p[0].player.teleportTo(at[0].x, at[0].y, at[0].z);
            p[0].player.setAirSupply(p[0].player.getMaxAirSupply());
            fox[0].setAirSupply(fox[0].getMaxAirSupply());
            return true;
        };
        s.when("it to bite from where it stands", 400, () -> stays.getAsBoolean() && state(fox[0]).equals("bite_standing"), () -> {
            final int now = life(fox[0]).age;
            check(last[0] == 0 || now - last[0] >= 60, () -> "it bit again " + (now - last[0]) + " ticks after it began the last one");
            last[0] = now;
            p[0].player.setHealth(p[0].player.getMaxHealth());
        }).when("its bite to be over", 30, () -> {
            stays.getAsBoolean();
            if (round != null && life(fox[0]).clipAge() >= 5) {
                if (at[1] == null) at[1] = aside(fox[0], at[0]);
                final Vec3 on = at[0].add(at[1]);
                at[0] = new Vec3(Mth.clamp(on.x, round.x - 1.2, round.x + 1.2), on.y, Mth.clamp(on.z, round.z - 1.2, round.z + 1.2));
            }
            if (last[1] < last[0] && p[0].player.getHealth() < p[0].player.getMaxHealth()) last[1] = life(fox[0]).age;
            return !state(fox[0]).equals("bite_standing");
        }, () -> {
            if (round != null) {
                check(last[1] < last[0], () -> "it hurt them though they stepped aside: " + s.plot.say());
            } else {
                check(last[1] > last[0], () -> "it did not hurt them: " + s.plot.say());
                check(last[1] - last[0] >= 11, () -> "it hurt them " + (last[1] - last[0]) + " ticks after it opened its jaws");
            }
        });
    }

    /** A tick of a walk to the side of it on which they stand already: it may face them slantwise, and across its snout they would be bitten all the same. */
    private static Vec3 aside(final Mob from, final Vec3 at) {
        final double yaw = Math.toRadians(from.getYRot());
        final Vec3 step = new Vec3(Math.cos(yaw) * 0.2, 0, Math.sin(yaw) * 0.2);
        return at.subtract(from.position()).dot(step) < 0 ? step.reverse() : step;
    }

    /** A creature with a hand and a player before it, who can be hurt by now. */
    private Script hand(final Script s, final Mob[] panda, final StandIn[] p, final double at) {
        return s.run(() -> {
            panda[0] = s.plot.put(EntityType.PANDA, 12);
            p[0] = s.plot.join("in hand", at);
        }).after(SPARED, () -> { });
    }

    private void grabs(final Mob panda, final StandIn p) {
        minds.tell(panda, "throw", false);
        minds.tell(panda, "grab", true);
        minds.call(panda, p.player);
    }

    /** Its hand closes on nobody who is out of its reach, behind it, or behind a wall. */
    private void gripNot(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        hand(s, panda, p, 17);
        for (final String what : List.of("out of its reach", "behind it", "behind a wall")) {
            s.run(() -> {
                if (what.equals("behind it")) look(plot, p[0], 10);
                if (what.equals("behind a wall")) {
                    plot.fill(13, 13, 1, 4, Blocks.STONE);
                    look(plot, p[0], 14.4);
                }
                grabs(panda[0], p[0]);
            }).when("it to reach for one " + what, 10, () -> state(panda[0]).equals("reach"), () -> { }).when("its hand to close", 20, () -> !state(panda[0]).equals("reach"), () -> {
                check(state(panda[0]).equals("missed") && !p[0].player.isPassenger(), () -> "it takes one " + what + ": " + plot.say());
                minds.tell(panda[0], "grab", false);
            }).when("it to be calm", 10, () -> state(panda[0]).equals("calm"), () -> { });
        }
    }

    /** Holds the key to climb down, as a player's own game says anew in every tick. */
    private static boolean sneaks(final StandIn p) {
        p.player.setShiftKeyDown(true);
        return true;
    }

    /**
     * Whom it took it keeps and takes along, though they hold the key to climb down all the while, and drops them once they have hurt
     * it enough: them, and nobody else.
     */
    private void grip(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        hand(s, panda, p, 14).run(() -> grabs(panda[0], p[0])).when("it to reach", 10, () -> state(panda[0]).equals("reach"), () -> { })
                .after(3, () -> check(!p[0].player.isPassenger(), () -> "it has them before its hand closes"))
                .when("it to have them", 30, () -> sneaks(p[0]) && state(panda[0]).equals("hold"), () -> {
                    check(p[0].player.getRootVehicle() == panda[0], () -> "they are not in its hand");
                    check(Look.grips(panda[0]), () -> "nobody is told that it holds them");
                    check(!(panda[0].getFirstPassenger() instanceof LivingEntity), () -> "whoever rides it first may steer it");
                }).when("it to go two blocks with them", 40, () -> {
                    panda[0].setPos(panda[0].getX() - 0.1, panda[0].getY(), panda[0].getZ());
                    return sneaks(p[0]) && panda[0].getX() - plot.at(0).x < 10;
                }, () -> {
                    check(p[0].player.getRootVehicle() == panda[0], () -> "they climbed down");
                    final double off = p[0].player.position().distanceTo(p[0].player.getVehicle().position());
                    check(off < 1, () -> "they are " + off + " blocks from the seat in its hand");
                    p[0].player.setShiftKeyDown(false);
                    check(state(panda[0]).equals("hold"), () -> "it no longer holds them: " + plot.say());
                    check(p[0].player.getHealth() == p[0].player.getMaxHealth(), () -> "its hand hurts them");
                    panda[0].hurt(panda[0].damageSources().generic(), 6);
                }).after(12, () -> {
                    check(state(panda[0]).equals("hold"), () -> "it drops them for what another did to it");
                    panda[0].invulnerableTime = 0;
                    panda[0].hurt(panda[0].damageSources().playerAttack(p[0].player), 5);
                }).when("it to drop them", 10, () -> state(panda[0]).equals("dropped"), () -> {
                    check(!p[0].player.isPassenger(), () -> "they still ride it");
                    check(!Look.grips(panda[0]), () -> "everyone is told that it holds them still");
                    check(panda[0].getPassengers().isEmpty(), () -> "the seat is left in its hand");
                });
    }

    /** However the hold ends, they are out of its hand: it is told to let go, they cannot be hurt any more, they die, or it does. */
    private void gripEnds(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        hand(s, panda, p, 14);
        final Runnable again = () -> {
            look(plot, p[0], 14);
            grabs(panda[0], p[0]);
        };
        s.run(again).when("it to have them", 30, () -> state(panda[0]).equals("hold"), () -> minds.tell(panda[0], "grab", false))
                .when("it to let go", 10, () -> state(panda[0]).equals("calm"), () -> check(!p[0].player.isPassenger(), () -> "told to let go, it holds them"))
                .run(again).when("it to have one who sneaks", 30, () -> sneaks(p[0]) && state(panda[0]).equals("hold"), () -> {
                    sneaks(p[0]);
                    final Vec3 to = plot.at(25);
                    p[0].player.teleportTo(plot.level, to.x, to.y, to.z, 0, 0);
                }).when("it to lose one sent elsewhere", 10, () -> state(panda[0]).equals("lost"), () -> {
                    check(!p[0].player.isPassenger() && p[0].player.position().distanceTo(plot.at(25)) < 2, () -> "one who sneaks as they are sent elsewhere stays in its hand: " + plot.say());
                    minds.tell(panda[0], "grab", false);
                }).when("it to be calm after that", 10, () -> state(panda[0]).equals("calm"), () -> { })
                .run(again).when("it to have them again", 30, () -> state(panda[0]).equals("hold"), () -> p[0].player.setGameMode(GameType.CREATIVE))
                .when("it to lose one in creative", 10, () -> state(panda[0]).equals("lost"), () -> {
                    check(!p[0].player.isPassenger(), () -> "it holds one in creative");
                    p[0].player.setGameMode(GameType.SURVIVAL);
                    minds.tell(panda[0], "grab", false);
                }).when("it to be calm", 10, () -> state(panda[0]).equals("calm"), again).when("it to have them a third time", 30, () -> state(panda[0]).equals("hold"), () -> panda[0].kill())
                .after(3, () -> {
                    check(!p[0].player.isPassenger(), () -> "a dead one holds them");
                    panda[0] = plot.put(EntityType.PANDA, 12);
                }).after(5, again).when("another to have them", 30, () -> state(panda[0]).equals("hold"), () -> p[0].player.kill())
                .when("it to lose the dead", 10, () -> state(panda[0]).equals("lost"), () -> check(panda[0].getPassengers().isEmpty(), () -> "it holds the dead"));
    }

    /** A player who leaves the game is let go before the game saves them: else it would save the creature with them, and take it away. */
    private void gripLeaves(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        hand(s, panda, p, 14).run(() -> grabs(panda[0], p[0])).when("it to have them", 30, () -> state(panda[0]).equals("hold"), () -> {
            final float own = p[0].player.getYRot();
            p[0].player.setYRot(own + 120); // as their own game turns their look to it
            p[0].leave();
            check(panda[0].getPassengers().isEmpty(), () -> "it holds one who left");
            check(p[0].player.getYRot() == own, () -> "they are saved with the look it turned them to");
        }).after(3, () -> {
            check(!panda[0].isRemoved() && plot.level.getEntity(panda[0].getUUID()) == panda[0], () -> "it left with them");
            check(state(panda[0]).equals("lost"), () -> "it does not notice: " + plot.say());
        });
    }

    /** It throws at the wall it saw, and that hurts them; with no wall the way it faces, over open ground, and nothing does. */
    private void flung(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] far = new double[1];
        hand(s, panda, p, 14).run(() -> {
            plot.fill(3, 3, 1, 2, Blocks.STONE); // too low to be a wall
            plot.fill(20, 20, 1, 5, Blocks.STONE);
            grabs(panda[0], p[0]);
        }).when("it to have them", 30, () -> state(panda[0]).equals("hold"), () -> {
            final String wall = String.valueOf(life(panda[0]).senses.read("wall"));
            check(wall.startsWith(String.valueOf(plot.origin.getX() + 19)), () -> "it sees its wall at " + wall + ", not at " + (plot.origin.getX() + 19));
            minds.tell(panda[0], "throw", true);
        }).after(4, () -> check(p[0].player.getRootVehicle() == panda[0], () -> "it lets go before its mark"))
                .when("it to let go", 10, () -> !p[0].player.isPassenger(), () -> { })
                .when("the wall to hurt them", 30, () -> p[0].player.getHealth() < p[0].player.getMaxHealth(), () -> {
                    check(p[0].player.getX() - plot.at(0).x > 18.5, () -> "something else hurt them: " + plot.say());
                    check(p[0].player.getMaxHealth() - p[0].player.getHealth() <= 4, () -> "it hurt them for " + (p[0].player.getMaxHealth() - p[0].player.getHealth()));
                    plot.fill(20, 20, 1, 5, Blocks.AIR);
                    minds.tell(panda[0], "grab", false);
                }).when("it to be calm", 20, () -> state(panda[0]).equals("calm"), () -> {
                    p[0].player.setHealth(p[0].player.getMaxHealth());
                    look(plot, p[0], 14);
                    grabs(panda[0], p[0]);
                }).when("it to have them again", 30, () -> state(panda[0]).equals("hold"), () -> { }).after(20, () -> { // it looks for a wall every 20 ticks
                    check(life(panda[0]).senses.read("wall") == null, () -> "it sees a wall in the open: " + life(panda[0]).senses.read("wall"));
                    minds.tell(panda[0], "throw", true);
                }).when("it to let go again", 20, () -> !p[0].player.isPassenger(), () -> { }).after(25, () -> {
                    far[0] = p[0].player.getX() - panda[0].getX();
                    check(far[0] > 5, () -> "they flew " + far[0] + " blocks: " + plot.say());
                    check(p[0].player.getHealth() == p[0].player.getMaxHealth(), () -> "nothing was there to hurt them");
                });
    }

    /** A tree trunk that stands aslant of it: whoever is thrown there slides on along one side of it, and is hurt all the same. */
    private void flungAslant(final Script s) {
        final Plot plot = s.plot;
        final Mob[] panda = new Mob[1];
        final StandIn[] p = new StandIn[1];
        hand(s, panda, p, 14).run(() -> {
            plot.yard(LONG - 1);
            for (int y = 1; y <= 5; y++) plot.level.setBlock(plot.origin.offset(16, y, WIDE / 2 - 3), Blocks.STONE.defaultBlockState(), 2);
            grabs(panda[0], p[0]);
        }).when("it to have them", 30, () -> state(panda[0]).equals("hold"), () -> {
            check(life(panda[0]).senses.read("wall") != null, () -> "it sees no wall");
            minds.tell(panda[0], "throw", true);
        }).when("it to let go", 20, () -> !p[0].player.isPassenger(), () -> check(p[0].player.getHealth() == p[0].player.getMaxHealth(), () -> "they are hurt in its hand"))
                .when("the trunk to hurt them", 30, () -> p[0].player.getHealth() < p[0].player.getMaxHealth(), () -> {
                    final double off = p[0].player.position().subtract(plot.origin.getX() + 16.5, 0, plot.origin.getZ() + WIDE / 2 - 2.5).horizontalDistance();
                    check(off < 2.5, () -> "something " + off + " blocks from the trunk hurt them: " + plot.say());
                });
    }

    /** One whose leap begins from standing asks for that, and stands before the edge, not at it. */
    private void crossHalt(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final double[] from = new double[2];
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> {
                if (ask.clear() > 3) return;
                if (ask.speed() > 0.02) {
                    ask.halt();
                    return;
                }
                from[0] = mob.getX() - plot.at(0).x;
                from[1] = ask.speed();
                ask.offer("leap", "", ask.x(), ask.y(), ask.z());
            }, (mob, leg) -> {
                if (!leg.over()) leg.fail("the test wants no leap");
            });
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("beyond the gap", 32);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("its leap from standing", 300, () -> state(golem[0]).equals("broken"), () -> {
            // the edge is at 20: a golem that walks on until it can go no further has its middle past 19.7
            check(from[0] < 19.2 && from[0] > 15, () -> "it stands at " + from[0] + " for its leap");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** What one look for a crossing did. */
    private static final class Looked {
        private int steps;
        private int ticks;
        private int first;
        private int last;
        private double from;
        private double to;
    }

    /**
     * Two whose looks for a leap take 50 milliseconds each, in steps of half a one: no tick has more of them than the time for looks
     * holds, whoever takes them, they share it, both run on meanwhile, and both leap. Steps are counted, for a clock would count the
     * server's pauses too.
     */
    private void crossLate(final Script s) {
        final Plot plot = s.plot;
        final long step = 500_000;
        final int all = 100;
        final Mob[] golem = new Mob[2];
        final Map<Entity, Looked> looks = new HashMap<>();
        final Map<Integer, List<Integer>> steps = new HashMap<>(); // by tick, those of each look in it
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> {
                if (ask.clear() > 9) return;
                final int tick = plot.level.getServer().getTickCount();
                final Looked l = looks.computeIfAbsent(mob, m -> new Looked());
                if (l.steps == 0) {
                    l.first = tick;
                    l.from = mob.getX();
                }
                if (l.steps < all) {
                    final int had = l.steps;
                    do {
                        final long until = System.nanoTime() + step;
                        while (System.nanoTime() < until) Thread.onSpinWait();
                    } while (++l.steps < all && !ask.late());
                    steps.computeIfAbsent(tick, t -> new ArrayList<>()).add(l.steps - had);
                    l.ticks++;
                    l.last = tick;
                    l.to = mob.getX();
                }
                if (l.steps < all || ask.clear() > 2.5) ask.later(false);
                else ask.offer("leap", "1 0", mob.getX() + 8, mob.getY(), mob.getZ());
            }, flies(new int[1], -1));
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            for (int i = 0; i < 2; i++) golem[i] = plot.put(EntityType.IRON_GOLEM, plot.at(4).add(0, 0, i * 5 - 2.5), m -> { });
            plot.join("beyond the gap", 34);
        }).after(5, () -> {
            for (final Mob g : golem) minds.call(g, plot.players.get(0).player);
        }).when("both to be across", 400, () -> List.of(golem).stream().allMatch(g -> g.getX() - plot.at(0).x > 26 && g.onGround()), () -> {
            final int most = steps.values().stream().mapToInt(n -> n.stream().mapToInt(Integer::intValue).sum()).max().orElse(0);
            LOG.info("[instinct-test] cross-late: at most {} steps of 0.5 ms in one tick; their looks took {} and {} ticks", most, looks.get(golem[0]).ticks, looks.get(golem[1]).ticks);
            // one step more than fits for the first of them, and one for whoever comes after: each goes on by one at least
            check(most <= Crossings.MOMENT / step + 2, () -> most + " steps of 0.5 ms in one tick");
            int both = 0;
            for (final int t : steps.keySet()) {
                if (steps.get(t).size() < 2 || steps.getOrDefault(t - 1, List.of()).size() < 2) continue;
                both++;
                check(steps.get(t).get(0) <= Crossings.MOMENT / 2 / step + 1, () -> "the first of two took " + steps.get(t) + " steps of 0.5 ms and the other had what was left");
            }
            final int shared = both;
            check(shared >= 5, () -> "they looked together in only " + shared + " ticks, so this shows nothing of how they share one");
            for (final Mob g : golem) {
                final Looked l = looks.get(g);
                check(l.steps == all && l.ticks >= 8, () -> "it took " + l.steps + " steps in " + l.ticks + " ticks");
                check(l.last - l.first == l.ticks - 1, () -> "it looked in " + l.ticks + " of " + (l.last - l.first + 1) + " ticks");
                check((l.to - l.from) / l.ticks > 0.12, () -> "it came " + (l.to - l.from) + " blocks in the " + l.ticks + " ticks of its look");
            }
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** What comes in the middle of a long look: a hop does not end it; that whom it goes to moves aside, or comes over to its side, does. */
    private void crossWhile(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] begun = new int[1];
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> { // never done, and it stands meanwhile
                if (!ask.goesOn()) begun[0]++;
                ask.later(true);
            }, (mob, leg) -> { });
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("beyond the gap", 32);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("its look", 60, () -> begun[0] > 0, () -> golem[0].setDeltaMovement(0, 0.42, 0)).after(4, () -> {
            check(!golem[0].onGround(), () -> "it does not hop, so this shows nothing");
        }).after(20, () -> {
            check(golem[0].onGround(), () -> "it is in the air still");
            check(begun[0] == 1, () -> "it began " + begun[0] + " looks: a hop ended the first");
            p[0].player.teleportTo(plot.at(32).x, plot.at(32).y, plot.at(32).z + 3.8);
        }).after(4, () -> {
            check(begun[0] == 2, () -> "they moved aside, and it is in its look number " + begun[0] + ", not 2");
            look(plot, p[0], 13);
        }).when("it to come to one who came over", 100, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].distanceTo(p[0].player) < 4, () -> "it is " + golem[0].distanceTo(p[0].player) + " blocks from them");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** A look is told where its creature will be ten ticks on, along a line that no axis runs along, and along the one laid anew once its goal has moved aside. */
    private void crossAhead(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] begun = new int[2]; // how many looks, and when the last of them
        final Vec3[] from = new Vec3[1];
        final Vec3[] ahead = new Vec3[1];
        final double[] off = {-1, -1};
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> { // never done, and it runs on meanwhile
                if (begun[0] == 0 && ask.clear() > 14) return; // it is not up to its pace yet
                if (!ask.goesOn()) {
                    begun[0]++;
                    begun[1] = mob.tickCount;
                    from[0] = mob.position();
                    ahead[0] = from[0].add(ask.stepX() * 10, 0, ask.stepZ() * 10);
                }
                if (mob.tickCount == begun[1] + 10 && begun[0] <= 2) off[begun[0] - 1] = mob.position().distanceTo(ahead[0]);
                ask.later(false);
            }, (mob, leg) -> { });
            plot.fill(24, 28, 0, 0, Blocks.AIR);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 6);
            p[0] = plot.join("beyond the gap", 31);
            p[0].player.teleportTo(plot.at(31).x, plot.at(31).y, plot.at(31).z - 1.9);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("ten ticks of its look", 100, () -> off[0] >= 0, () -> {
            check(begun[0] == 1, () -> "it is in its look number " + begun[0] + ", not 1");
            p[0].player.teleportTo(plot.at(31).x, plot.at(31).y, plot.at(31).z + 3);
        }).when("ten ticks of the look for where they are now", 30, () -> off[1] >= 0, () -> {
            LOG.info("[instinct-test] cross-ahead: {} and {} blocks from where its looks were told that it would be", off[0], off[1]);
            check(off[0] < 0.15 && off[1] < 0.15, () -> "it is " + off[0] + " and " + off[1] + " blocks from where its looks were told that it would be ten ticks on");
            check(golem[0].getZ() > from[0].z + 0.1, () -> "it runs on to where they were: " + from[0].subtract(plot.at(0)) + " as the look began; " + plot.say());
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** One whose looks take their time and find nothing goes the way round, at once. */
    private void crossRound(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] vain = new int[1];
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> { // each look takes two ticks
                if (!ask.goesOn()) ask.later(false);
                else vain[0]++;
            }, (mob, leg) -> { });
            plot.fill(20, 24, 0, 0, Blocks.AIR);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 10);
            p[0] = plot.join("beyond the gap", 30);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("two looks in vain", 60, () -> vain[0] >= 2, () -> {
            // a way round, now that it looks for one across
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(20, 0, 0), plot.origin.offset(24, 0, 2))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
        }).when("it to be there, or to give up", 300, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].getX() - plot.at(0).x > 26, () -> "it gave up at " + (golem[0].getX() - plot.at(0).x) + ", though a way leads round");
            check(vain[0] > 5, () -> "it looked only " + vain[0] + " times, so this shows nothing of one that gives up");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** Forty who begin to hunt in one tick look for their ways a few at a time, and none waits long. */
    private void crowd(final Script s) {
        final Plot plot = s.plot;
        final List<Mob> husks = new ArrayList<>();
        final Map<Mob, Integer> strolled = new HashMap<>();
        final int[] had = new int[1];
        final int[] most = new int[1];
        final Runnable count = () -> {
            final int n = looks(husks);
            most[0] = Math.max(most[0], n - had[0]);
            had[0] = n;
        };
        final int[] ticks = new int[1];
        s.run(() -> {
            for (int i = 0; i < 40; i++) husks.add(plot.put(EntityType.HUSK, 2 + i % 10));
        }).when("them to stroll", 25, () -> {
            count.run();
            return ++ticks[0] > 20;
        }, () -> {
            for (final Mob h : husks) strolled.put(h, life(h).looks); // for a stroll they look too
            plot.join("mobbed", 18); // the farthest senses one 20 blocks off
        }).when("all of them to look for a way to one who comes", 40, () -> {
            count.run();
            return husks.stream().allMatch(h -> state(h).startsWith("hunt") && life(h).looks > strolled.get(h));
        }, () -> check(most[0] <= Minds.WAYS, () -> "they looked " + most[0] + " times in one tick"));
    }

    private int looks(final List<Mob> of) {
        return of.stream().mapToInt(m -> life(m).looks).sum();
    }

    /** Right under whom it comes to it is not there while it may yet get up to them; where nobody offers a way up, it is. */
    private void crossAbove(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] asked = new int[1];
        s.run(() -> {
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> {
                asked[0]++;
                if (ask.clear() < 1.5 && ask.speed() < 0.02) ask.offer("climb", "", ask.x(), ask.y(), ask.z());
            }, (mob, leg) -> {
                if (leg.over() || leg.age() < 10) return;
                mob.setPos(plot.at(14).add(0, 4, 0));
                leg.done("feet");
            });
            plot.fill(12, LONG - 1, 1, 4, Blocks.STONE);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 4);
            p[0] = plot.join("up the ledge", 12.5);
            p[0].player.setPos(plot.at(12.5).add(0, 4, 0));
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("its climb", 200, () -> {
            check(!state(golem[0]).equals("there"), () -> "it takes itself for there, four blocks under them, after " + asked[0] + " looks");
            return state(golem[0]).equals("come.over");
        }, () -> check(life(golem[0]).senses.read("crossing").equals("climb"), () -> "it crosses on the offer of a " + life(golem[0]).senses.read("crossing"))).when("it to stand up there", 40, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].getY() > Y + 4.9, () -> "it stands at height " + (golem[0].getY() - Y));
            minds.call(golem[0], null);
            place(plot, golem[0], 4);
            InstinctApi.crosses("minecraft:iron_golem", (mob, ask) -> { }, (mob, leg) -> { });
        }).when("it to be calm", 20, () -> state(golem[0]).equals("calm"), () -> minds.call(golem[0], p[0].player)).when("it to stand below them", 300, () -> state(golem[0]).equals("there"), () -> {
            check(golem[0].getY() < Y + 1.1 && life(golem[0]).asked > 3, () -> "it is at height " + (golem[0].getY() - Y) + " after " + life(golem[0]).asked + " looks");
            InstinctApi.crosses("minecraft:iron_golem", null, null);
        });
    }

    /** A bear that leads, four ocelots behind it, and a player whom only the bear can sense. */
    private final class Hunt {
        final Plot plot;
        final List<Mob> ocelots = new ArrayList<>();
        final List<Integer> blows = new ArrayList<>();
        Mob bear;
        StandIn p;
        int now;
        Vec3 stood;
        double pushed; // the farthest they were moved in one tick

        Hunt(final Plot plot) {
            this.plot = plot;
        }

        void begin() {
            STRUCK.clear();
            bear = plot.put(EntityType.POLAR_BEAR, 6);
            for (int i = 0; i < 4; i++) ocelots.add(plot.put(EntityType.OCELOT, plot.at(8).add(0, 0, 2 * i - 3), m -> { }));
        }

        Object says(final Mob mob, final String fact) {
            return life(mob).senses.read(fact);
        }

        /** Counts the blows of this tick, and keeps them alive and open to the next one. */
        void watch() {
            now++;
            p.player.invulnerableTime = 0;
            p.player.setHealth(p.player.getMaxHealth());
            check(STRUCK.size() - blows.size() <= 1, () -> "two blows in one tick; " + plot.say());
            if (STRUCK.size() > blows.size()) blows.add(now);
            if (stood != null) pushed = Math.max(pushed, p.player.position().subtract(stood).horizontalDistance());
            stood = p.player.position();
        }
    }

    /** Run before any other row: what a server read as it started counts, with nothing loaded again. */
    private void packFirst(final Script s) {
        final Hunt h = new Hunt(s.plot);
        s.run(h::begin).when("all to follow the bear", 60, () -> h.ocelots.stream().allMatch(o -> h.bear.getStringUUID().equals(h.says(o, "leader"))), () -> { });
    }

    /** One with the edge at their back: every place is on the ground, though a look asks for more ways than it may search. */
    private void packEdge(final Script s) {
        final Hunt h = new Hunt(s.plot);
        final int[] ticks = new int[1];
        final int[] places = new int[1];
        s.run(() -> {
            s.plot.yard(25);
            h.p = s.plot.join("at the edge", 24);
        }).after(SPARED, h::begin).when("all to hunt", 60, () -> h.ocelots.stream().allMatch(o -> state(o).startsWith("hunt")), () -> { }).when("a hundred ticks", 120, () -> {
            h.watch();
            for (final Mob o : h.ocelots) {
                if (h.says(o, "part").equals("none")) continue;
                final Vec3 at = life(o).where("place");
                check(at != null, () -> "it has the part " + h.says(o, "part") + " and no place");
                check(at.x < s.plot.at(26).x + o.getBbWidth() / 2, () -> "its place is over the edge, at " + at.subtract(s.plot.at(0)));
                places[0]++;
            }
            return ++ticks[0] >= 100;
        }, () -> check(places[0] > 60, () -> "they had a place only " + places[0] + " times in all: " + s.plot.say()));
    }

    /** One that stops in the middle of its bite, its chunk no longer ticking, say, keeps the turn from nobody. */
    private void packStill(final Script s) {
        final Hunt h = new Hunt(s.plot);
        final Mob[] one = new Mob[1];
        s.run(() -> {
            s.plot.yard(LONG - 1);
            h.p = s.plot.join("hunted by some", 20);
        }).after(SPARED, h::begin).when("one to bite", 400, () -> {
            h.watch();
            one[0] = h.ocelots.stream().filter(o -> state(o).equals("bite")).findFirst().orElse(null);
            return one[0] != null;
        }, () -> {
            check(life(one[0]).member.say().contains("strikes"), () -> "it bites with no turn: " + life(one[0]).member.say());
            one[0].setNoAi(true);
        }).after(12, () -> check(state(one[0]).equals("bite") && !life(one[0]).member.say().contains("strikes"), () -> "it holds its turn, in " + state(one[0]) + ": " + life(one[0]).member.say()));
    }

    /** Whoever asks the game for a way of a creature's leaves the way it takes alone. */
    private void wayAsked(final Script s) {
        final Plot plot = s.plot;
        final Mob[] golem = new Mob[1];
        final StandIn[] p = new StandIn[1];
        s.run(() -> {
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(12, 1, 0), plot.origin.offset(12, 4, 5))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            golem[0] = plot.put(EntityType.IRON_GOLEM, 4);
            p[0] = plot.join("behind the wall", 16);
        }).after(5, () -> minds.call(golem[0], p[0].player)).when("it to be on its way", 40, () -> golem[0].getNavigation().getPath() != null, () -> {
            golem[0].getNavigation().createPath(BlockPos.containing(plot.at(26)), 1);
            look(plot, p[0], 26);
        }).after(12, () -> {
            final var way = golem[0].getNavigation().getPath();
            check(way != null && way.getTarget().getX() > plot.at(22).x, () -> "it still goes to " + (way == null ? "nowhere" : way.getTarget().subtract(plot.origin)));
        });
    }

    /** They hunt whom their leader senses, are heard, take places on open ground, and strike in turns; nobody bites while the leader gores. */
    private void pack(final Script s) {
        final Hunt h = new Hunt(s.plot);
        final java.util.Set<String> parts = new java.util.HashSet<>();
        s.run(() -> {
            s.plot.yard(26);
            h.p = s.plot.join("hunted by many", 24);
        }).after(SPARED, h::begin).when("all to hunt", 60, () -> h.ocelots.stream().allMatch(o -> state(o).startsWith("hunt")), () -> {
            for (final Mob o : h.ocelots) {
                check(h.bear.getStringUUID().equals(h.says(o, "leader")) && h.says(o, "size").equals(5.0), () -> "it is not one of five that follow the bear: " + s.plot.say());
            }
            check(h.says(h.bear, "leader") == null && h.says(h.bear, "part").equals("none"), () -> "the leader follows somebody");
            check((Double) h.says(h.bear, "howled") < 100, () -> "the leader did not call");
        }).when("eight blows, two and two", 700, () -> {
            h.watch();
            final List<Vec3> places = new ArrayList<>();
            for (final Mob o : h.ocelots) {
                final String part = (String) h.says(o, "part");
                final Object place = h.says(o, "place");
                if (part.equals("none")) continue;
                parts.add(part);
                check(place != null, () -> "it has the part " + part + " and no place");
                final Vec3 at = life(o).where("place");
                // it stands wherever some of its box has ground under it
                check(at.x < s.plot.at(27).x + o.getBbWidth() / 2, () -> "its place is over the edge, at " + at.subtract(s.plot.at(0)));
                for (final Vec3 other : places) check(other.distanceTo(at) > 1, () -> "two have one place");
                places.add(at);
            }
            return h.blows.size() >= 8;
        }, () -> {
            int round = 1;
            int pairs = 0;
            for (int i = 1; i < h.blows.size(); i++) {
                final int gap = h.blows.get(i) - h.blows.get(i - 1);
                round = gap < 38 ? round + 1 : 1; // a blow may land two ticks after the mark that its turn counts
                if (round == 2) pairs++;
                check(gap >= 8 && round <= 2, () -> "blows at " + h.blows);
            }
            check(pairs > 0, () -> "never two in one round: " + h.blows);
            check(parts.containsAll(List.of("behind", "drive", "feint")), () -> "it had only the parts " + parts);
            for (final Mob o : h.ocelots) check((Double) h.says(o, "answered") < 999, () -> "one never answered the call");
            check(h.ocelots.stream().anyMatch(o -> (Double) h.says(o, "growled") < 100), () -> "no bite was heard");
            check(h.ocelots.stream().anyMatch(o -> (Double) h.says(o, "barked") < 100), () -> "no clip was heard");
            // whoever runs into them shoves them a little; what the game's own blows do is 0.4 blocks in the next tick
            check(h.pushed < 0.32, () -> "bites that push nobody move them by " + h.pushed + " in a tick");
            parts.clear();
            minds.tell(h.bear, "gore", true);
        }).when("the bear to gore", 200, () -> {
            h.watch();
            for (final Mob o : h.ocelots) parts.add((String) h.says(o, "part"));
            return state(h.bear).equals("gore");
        }, () -> { }).when("the gore to end", 40, () -> {
            h.watch();
            for (final Mob o : h.ocelots) {
                parts.add((String) h.says(o, "part"));
                check(!state(o).equals("bite"), () -> "one bites while the bear gores");
            }
            return !state(h.bear).equals("gore");
        }, () -> check(parts.contains("aside"), () -> "nobody cleared the way of the gore: " + parts));
    }

    /** The leader dies: they whine, scatter, and then hunt each for itself, one bite at a time. */
    private void packLost(final Script s) {
        final Hunt h = new Hunt(s.plot);
        final int[] died = new int[1];
        s.run(() -> {
            s.plot.yard(LONG - 1);
            h.p = s.plot.join("hunted at first", 20);
        }).after(SPARED, h::begin).when("a first blow", 400, () -> {
            h.watch();
            return !h.blows.isEmpty();
        }, () -> {
            h.bear.kill();
            died[0] = h.now;
        }).after(4, () -> {
            for (final Mob o : h.ocelots) {
                check((Double) h.says(o, "lost") < 10 && (Double) h.says(o, "whined") < 10, () -> "it does not know that its leader is dead: " + s.plot.say());
                check(h.says(o, "part").equals("scatter") || state(o).equals("bite"), () -> "it does not scatter: " + s.plot.say());
            }
        }).when("four blows more", 700, () -> {
            h.watch();
            if (h.now > died[0] + 70) for (final Mob o : h.ocelots) check(h.says(o, "part").equals("none") && h.says(o, "leader") == null, () -> "it still has a part or a leader: " + s.plot.say());
            return h.blows.stream().filter(b -> b > died[0] + 14).count() >= 4;
        }, () -> {
            final List<Integer> after = h.blows.stream().filter(b -> b > died[0] + 14).toList();
            check(after.get(0) > died[0] + 55, () -> "one bites while they scatter: it died at " + died[0] + ", blows at " + h.blows);
            for (int i = 1; i < after.size(); i++) if (after.get(i) - after.get(i - 1) < 38) throw new Failed("they strike together with no leader: " + h.blows);
        });
    }

    /** A leader dies while others hunt beside it, too far off to be its own: they fall apart as its own would. */
    private void packBeside(final Script s) {
        final Hunt h = new Hunt(s.plot);
        final int[] died = new int[1];
        s.run(() -> {
            s.plot.yard(LONG - 1);
            h.p = s.plot.join("hunted by two", 28);
        }).after(SPARED, () -> {
            STRUCK.clear();
            h.bear = s.plot.put(EntityType.POLAR_BEAR, 6); // it stands: 16 blocks from them at the least, and 14 is near enough to be its own
            for (int i = 0; i < 2; i++) h.ocelots.add(s.plot.put(EntityType.OCELOT, s.plot.at(25).add(0, 0, 4 * i - 2), m -> { }));
        }).when("a first blow", 400, () -> {
            h.watch();
            return !h.blows.isEmpty() && state(h.bear).startsWith("hunt");
        }, () -> {
            for (final Mob o : h.ocelots) check(!h.bear.getStringUUID().equals(h.says(o, "leader")) && h.says(o, "size").equals(2.0), () -> "they are the bear's, so this row shows nothing: " + s.plot.say());
            h.bear.kill();
            died[0] = h.now;
        }).after(4, () -> {
            for (final Mob o : h.ocelots) {
                check((Double) h.says(o, "lost") < 10, () -> "it does not know that the one it hunted beside is dead: " + s.plot.say());
                check(h.says(o, "part").equals("scatter") || state(o).equals("bite"), () -> "it does not scatter: " + s.plot.say());
            }
        }).when("them to have scattered", 70, () -> {
            h.watch();
            return h.now >= died[0] + 50;
        }, () -> check(h.blows.stream().noneMatch(b -> b > died[0] + 14), () -> "one bites while they scatter: it died at " + died[0] + ", blows at " + h.blows));
    }

    /** One alone hunts and bites; it follows a leader that comes, and no more once it is far from it. */
    private void packAlone(final Script s) {
        final Hunt h = new Hunt(s.plot);
        s.run(() -> {
            s.plot.yard(LONG - 1);
            h.p = s.plot.join("hunted by one", 20);
        }).after(SPARED, () -> {
            STRUCK.clear();
            h.ocelots.add(s.plot.put(EntityType.OCELOT, 16));
        }).when("it to bite", 100, () -> {
            h.watch();
            return !h.blows.isEmpty();
        }, () -> {
            check(h.says(h.ocelots.get(0), "leader") == null && h.says(h.ocelots.get(0), "size").equals(1.0), () -> "alone, it follows somebody: " + s.plot.say());
            h.bear = s.plot.put(EntityType.POLAR_BEAR, 1); // too far off to join as it comes: each leads a group of one
        }).after(4, () -> {
            check(h.says(h.ocelots.get(0), "size").equals(1.0) && h.says(h.bear, "size").equals(1.0), () -> "they are together from the start: " + s.plot.say());
            place(s.plot, h.bear, 10);
        }).when("it to follow the bear", 60, () -> h.bear.getStringUUID().equals(h.says(h.ocelots.get(0), "leader")), () -> h.p.player.setGameMode(GameType.CREATIVE)).when("it to hunt no more", 60, () -> !state(h.ocelots.get(0)).startsWith("hunt") && !state(h.ocelots.get(0)).equals("bite"), () -> {
            place(s.plot, h.bear, 2);
            place(s.plot, h.ocelots.get(0), 38);
        }).when("it to be alone again", 30, () -> h.says(h.ocelots.get(0), "leader") == null, () -> { });
    }

    /** Two groups led by one of their own become one where they meet, and stay it. */
    private void packMeet(final Script s) {
        final Plot plot = s.plot;
        final Mob[] two = new Mob[2];
        s.run(() -> {
            two[0] = plot.put(EntityType.OCELOT, 2);
            two[1] = plot.put(EntityType.OCELOT, 34);
            plot.join("met by two", 20).player.setGameMode(GameType.CREATIVE); // somebody near, so that they think in every tick
        }).after(4, () -> {
            for (final Mob o : two) check(life(o).member.size() == 1, () -> "they are together from afar: " + plot.say());
            place(plot, two[1], 8);
        }).when("them to be one group", 60, () -> life(two[0]).member.size() == 2, () -> { }).after(45, () -> {
            check(life(two[0]).member.leader() == null && two[0].getStringUUID().equals(life(two[1]).member.leader()), () -> "the older group's does not lead: " + plot.say());
            check(life(two[0]).member.size() == 2, () -> "they part again: " + plot.say());
        });
    }

    /** Five groups that hunt at once: one looks who does what in a tick, and each member has had something to do soon. */
    private void packMany(final Script s) {
        final Plot plot = s.plot;
        final List<Mob> ocelots = new ArrayList<>();
        final java.util.Set<Mob> had = new java.util.HashSet<>();
        final int[] looks = new int[1];
        s.run(() -> {
            plot.yard(LONG - 1);
            plot.join("hunted by five", 24);
        }).after(SPARED, () -> {
            for (int i = -2; i <= 2; i++) plot.put(EntityType.POLAR_BEAR, plot.at(6).add(0, 0, 4 * i), m -> { });
            for (int i = -2; i <= 2; i++) for (final int x : new int[] {5, 7}) ocelots.add(plot.put(EntityType.OCELOT, plot.at(x).add(0, 0, 4 * i), m -> { }));
        }).after(2, () -> {
            for (final Mob o : ocelots) check(life(o).member.size() == 3, () -> "they are not five groups of three: " + plot.say());
        }).when("each to have a part", 80, () -> {
            check(minds.packs.looks <= 1, () -> minds.packs.looks + " groups look in one tick");
            looks[0] += minds.packs.looks;
            for (final Mob o : ocelots) if (!life(o).member.part().equals("none") || state(o).equals("bite")) had.add(o);
            return had.size() == ocelots.size();
        }, () -> check(looks[0] >= 5, () -> "only " + looks[0] + " looks gave them all a part"));
    }

    /** A bear that calls in ocelots when told to, and whoever came to it. */
    private final class Calling {
        final Plot plot;
        final List<Mob> came = new ArrayList<>();
        /** Ticks from the beginning of its call at which they did. */
        final List<Integer> at = new ArrayList<>();
        Mob bear;
        StandIn p;
        /** Its call, by the word that tells it to and the state it is in: `call` brings them near and unseen or not at all, `call_all` from farther off too, and out of the ground. */
        String word = "call";
        /** Blocks from it between which one may come, and how far below the floor. */
        double from = 5.5;
        double to = 12.6;
        double low;
        private int now;
        private int began = -1;
        private int probes;

        Calling(final Plot plot) {
            this.plot = plot;
        }

        /** Somebody is near, so that it thinks in every tick; in creative nobody hunts them. */
        void begin(final double x, final double of) {
            bear = plot.put(EntityType.POLAR_BEAR, x);
            p = plot.join("called upon", of);
            p.player.setGameMode(GameType.CREATIVE);
        }

        void call() {
            minds.tell(bear, word, true);
            came.clear();
            at.clear();
            now = 0;
            began = -1;
        }

        boolean over() {
            return over(o -> { });
        }

        /** Notes who came in this tick, and asks each of them this. Gives whether its call has begun and is over. */
        boolean over(final Consumer<Mob> asks) {
            now++;
            final boolean calls = state(bear).equals(word);
            if (calls && began < 0) {
                began = now;
                minds.tell(bear, word, false);
            }
            final int looked = life(bear).probes - probes;
            probes += looked;
            check(looked <= 1, () -> "it looks for " + looked + " places in one tick");
            final List<Ocelot> next = plot.level.getEntitiesOfClass(Ocelot.class, bear.getBoundingBox().inflate(40), o -> !plot.mobs.contains(o));
            check(next.size() <= 1, () -> next.size() + " come in one tick");
            for (final Mob o : next) {
                plot.mobs.add(o);
                came.add(o);
                at.add(now - began);
                final double far = o.position().subtract(bear.position()).horizontalDistance();
                check(far > from && far < to, () -> "one comes " + far + " blocks from it, at " + o.position().subtract(plot.at(0)));
                check(o.distanceTo(p.player) >= 6, () -> "one comes " + o.distanceTo(p.player) + " blocks from a player");
                check(o.getY() < Y + 1.01 && o.getY() > Y + 0.99 - low, () -> "one comes at height " + (o.getY() - Y));
                asks.accept(o);
            }
            return began >= 0 && !calls;
        }
    }

    /** It howls, and a moment later they come, one after another, from round about: they answer, follow it, and keep to its land. */
    private void summon(final Script s) {
        final Calling c = new Calling(s.plot);
        s.run(() -> {
            s.plot.yard(LONG - 1);
            c.begin(20, 34);
            c.p.player.setGameMode(GameType.SURVIVAL);
            c.call();
        }).when("its call to be over", 120, c::over, () -> {
            check(c.at.size() == 3 && c.at.get(0) >= 20 && c.at.get(0) <= 23, () -> "they came at " + c.at + " ticks, and three were to come from 20 on");
            for (int i = 1; i < 3; i++) check(c.at.get(i) - c.at.get(i - 1) >= 10, () -> "they came at " + c.at + " ticks, and were to be 10 apart");
            check((Double) life(c.bear).senses.read("howled") < 100, () -> "it did not howl");
        }).after(4, () -> {
            for (final Mob o : c.came) {
                check(c.bear.getStringUUID().equals(life(o).senses.read("leader")), () -> "one does not follow it: " + s.plot.say());
                check((Double) life(o).senses.read("answered") < 100, () -> "one came in silence");
                check(life(o).kept.home.equals(life(c.bear).kept.home), () -> "one is at home at " + life(o).kept.home + ", and it at " + life(c.bear).kept.home);
            }
        }).when("all of them to hunt", 40, () -> c.came.stream().allMatch(o -> state(o).startsWith("hunt") || state(o).equals("bite")), () -> { });
    }

    /**
     * Nobody comes through a wall, over an edge or right beside a player: with no such place the call is over, and nobody came.
     * Where one way or two are free they all come along these, one before the other.
     */
    private void summonNot(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/polar_bear.tree.json");
        s.run(() -> {
            plot.fill(3, 3, 1, 4, Blocks.STONE); // behind it, nearer than anyone comes
            // three blocks wide: on the whole strip a way aslant is long enough, and ends far enough from the player
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin, plot.origin.offset(LONG - 1, 0, WIDE - 1))) {
                if (Math.abs(b.getZ() - plot.origin.getZ() - WIDE / 2) > 1) plot.level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            }
            c.begin(8, 18);
            faces(c.p, -90); // what they see is no place either, and it is the room that this row asks for
            c.call();
        }).when("its call to be over", 120, c::over, () -> check(c.came.isEmpty(), () -> "one came where there was no room: " + plot.say())).after(65, () -> {
            look(plot, c.p, 38);
            c.call();
        }).when("another call to be over", 120, c::over, () -> {
            check(c.came.size() == 3, () -> c.came.size() + " came though the way is free, and three were called: " + plot.say());
            final Map<ResourceLocation, String> were = minds.trees.files;
            final List<String> told = minds.trees.take(with(were, file, were.get(file).replace("minecraft:ocelot", "minecraft:no_such_creature")));
            minds.trees.take(were);
            check(told.size() == 1 && told.get(0).contains("no_such_creature"), () -> "a tree that calls in what does not exist was taken: " + told);
        });
    }

    /** No more come than make the most it may have, and one that strayed still counts. */
    private void summonMost(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        s.run(() -> {
            plot.yard(LONG - 1);
            c.begin(20, 30);
            for (int i = 0; i < 2; i++) plot.put(EntityType.OCELOT, plot.at(18).add(0, 0, 4 * i - 2), m -> { });
        }).after(5, c::call).when("its call to be over", 120, c::over, () -> {
            check(c.came.size() == 2, () -> c.came.size() + " came to the two it had, and four are the most");
            place(plot, c.bear, 2);
            place(plot, c.came.get(0), 39);
            place(plot, c.came.get(1), 12);
        }).when("one to have strayed", 60, () -> life(c.bear).senses.read("size").equals(4.0), () -> check(life(c.bear).senses.read("helpers").equals(4.0), () -> "it has " + life(c.bear).senses.read("helpers") + ", one of them far off"))
                .after(65, c::call).when("another call to be over", 120, c::over, () -> check(c.came.isEmpty(), () -> c.came.size() + " more came: " + plot.say()));
    }

    /** They come up out of sight, also of whoever has turned round since the call began. */
    private void summonUnseen(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        s.run(() -> {
            plot.yard(LONG - 1);
            // from where the player stands it hides what lies aside of the bear, and cuts no way from the bear to there
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(21, 1, WIDE / 2 + 3), plot.origin.offset(34, 4, WIDE / 2 + 3))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            c.begin(20, 36);
            c.call();
        }).when("the first two to come", 120, () -> {
            final int yaw = c.began < 0 || c.now - c.began < 18 ? -90 : 90; // turns to it when every way has been looked along
            c.p.player.setYRot(yaw);
            c.p.player.setYHeadRot(yaw);
            c.p.player.setXRot(0);
            c.over();
            return c.came.size() >= 2;
        }, () -> {
            for (final Mob o : c.came) check(!c.p.player.hasLineOfSight(o) || hides(c, c.p, o), () -> "one came in plain sight, at " + o.position().subtract(plot.at(0)));
            // straight behind a post its middle is out of sight, and its head and tail are not
            final Mob one = c.came.get(0);
            final Vec3 at = plot.at(26.9);
            for (int y = 1; y <= 4; y++) plot.level.setBlock(plot.origin.offset(27, y, WIDE / 2), Blocks.STONE.defaultBlockState(), 2);
            check(Summons.sees(c.p.player, one, at), () -> "a post one block wide hides it whole");
            for (int y = 1; y <= 4; y++) for (int z = -1; z <= 1; z++) plot.level.setBlock(plot.origin.offset(27, y, WIDE / 2 + z), Blocks.STONE.defaultBlockState(), 2);
            check(!Summons.sees(c.p.player, one, at), () -> "a wall three blocks wide doesn't hide it");
        });
    }

    /**
     * On open ground, before a player who watches it, its legs hide them as they come up, and the gap between them doesn't. To one who has turned away they come
     * up beside it or nearer, never behind it: so they are there for its hunt. With players on two sides nothing hides them, and
     * nobody comes. Once the nearer of the two turns away, its legs hide them from the other.
     */
    private void summonWatched(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        final StandIn[] other = new StandIn[1];
        s.run(() -> {
            plot.yard(LONG - 1);
            c.begin(20, 34);
            faces(c.p, 90);
        }).after(5, c::call).when("its call to be over", 120, () -> c.over(o -> {
            check(hides(c, c.p, o), () -> "one comes in plain sight, at " + o.position().subtract(plot.at(0)));
        }), () -> {
            check(c.came.size() == 3, () -> c.came.size() + " came, and three were called: " + plot.say());
            c.came.forEach(Entity::discard);
            faces(c.p, -90);
        }).after(65, c::call).when("another call to be over", 120, () -> c.over(o -> {
            final double far = o.distanceTo(c.p.player);
            check(far <= c.bear.distanceTo(c.p.player) + 0.5, () -> "one comes " + far + " blocks from the player, behind it: at " + o.position().subtract(plot.at(0)));
        }), () -> {
            check(c.came.size() == 3, () -> c.came.size() + " came to the second call, and three were called: " + plot.say());
            c.came.forEach(Entity::discard);
            faces(c.p, 90);
            other[0] = plot.join("watches too", 2);
            other[0].player.setGameMode(GameType.CREATIVE);
            faces(other[0], -90);
        }).after(65, c::call).when("a third call to be over", 120, c::over, () -> {
            check(c.came.isEmpty(), () -> c.came.size() + " came between two who watch it: " + plot.say());
            look(plot, c.p, 36);
            faces(c.p, -90);
        }).after(65, c::call).when("a fourth call to be over", 120, () -> c.over(o -> {
            check(hides(c, other[0], o), () -> "one comes in plain sight of the farther player, at " + o.position().subtract(plot.at(0)));
        }), () -> check(c.came.size() == 3, () -> c.came.size() + " came with the nearer player turned away, and three were called: " + plot.say()));
    }

    /**
     * Before two players who both watch it, from two sides, on a yard whose end drops away in steps: nobody comes near, and they
     * come up those steps, where neither of the two sees them, all of one place if there is no other. They are its own from there
     * on, though it is far, and run in.
     */
    private void summonFar(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        c.word = "call_all";
        c.from = 8.5;
        c.low = 3;
        final StandIn[] other = new StandIn[1];
        final Mob[] nobodys = new Mob[1];
        s.run(() -> {
            plot.yard(21);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(22, 0, -11), plot.origin.offset(LONG - 1, 0, WIDE + 10))) {
                plot.level.setBlock(b.below(Math.min(3, b.getX() - plot.origin.getX() - 21)), Blocks.STONE.defaultBlockState(), 2);
            }
            c.begin(14, 2);
            faces(c.p, -90);
            other[0] = plot.join("watches too", 20);
            other[0].player.setGameMode(GameType.CREATIVE);
            faces(other[0], 90);
        }).after(5, c::call).when("its call to be over", 160, () -> c.over(o -> {
            check(!Summons.sees(c.p.player, o, o.position()) && !Summons.sees(other[0].player, o, o.position()), () -> "one comes in plain sight, at " + o.position().subtract(plot.at(0)));
            check(life(o).rising == null, () -> "one comes out of the ground though there is a place farther off");
        }), () -> {
            check(c.came.size() == 3 && c.at.get(0) >= 40, () -> c.came.size() + " came at " + c.at + " ticks, and three were to come once a near place was waited for: " + plot.say());
            check(c.at.get(2) - c.at.get(1) == 10, () -> "the third waited anew: they came at " + c.at + " ticks");
        }).after(4, () -> {
            for (final Mob o : c.came) check(c.bear.getStringUUID().equals(life(o).senses.read("leader")), () -> "one does not follow it: " + plot.say());
            // farther off than anybody else would come to it
            place(plot, c.bear, 4);
            nobodys[0] = plot.put(EntityType.OCELOT, plot.at(19).add(0, 0, -6), m -> { });
            minds.groups(false);
            minds.groups(true);
        }).after(25, () -> {
            for (final Mob o : c.came) {
                check(o.distanceTo(c.bear) > 14, () -> "one is only " + o.distanceTo(c.bear) + " blocks from it");
                check(c.bear.getStringUUID().equals(life(o).senses.read("leader")), () -> "one that it called is not its own so far off: " + plot.say());
            }
            check(nobodys[0].distanceTo(c.bear) < 17 && life(nobodys[0]).senses.read("leader") == null, () -> "one that nobody called follows it from " + nobodys[0].distanceTo(c.bear) + " blocks off");
            nobodys[0].discard();
            place(plot, c.bear, 14);
            look(plot, other[0], 8);
            other[0].player.setGameMode(GameType.SURVIVAL);
        }).when("all of them to be up the steps, and hunt", 300, () -> {
            other[0].player.setHealth(other[0].player.getMaxHealth());
            return c.came.stream().allMatch(o -> o.getY() > Y + 0.99 && (state(o).startsWith("hunt") || state(o).equals("bite")));
        }, () -> { });
    }

    /**
     * Before the same two on an open yard with nowhere to hide: they come up out of the ground, a little each tick, on their feet
     * and unhurt, and until they are out they have no mind, no group and no way of their own. Whatever throws one aside in the
     * ground doesn't bury it. Not out of leaves: nobody comes. Out of a floor that somebody laid they do. Nor under a roof, but under
     * the boughs of a tree.
     */
    private void summonRises(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        c.word = "call_all";
        c.to = 8.6;
        c.low = 0.7 * 1.25;
        final StandIn[] other = new StandIn[1];
        final Map<Mob, Vec3> were = new LinkedHashMap<>();
        final Map<Mob, Integer> took = new LinkedHashMap<>();
        final Consumer<Block> floor = with -> {
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(0, -1, -11), plot.origin.offset(LONG - 1, 0, WIDE + 10))) plot.level.setBlock(b, with.defaultBlockState(), 2);
        };
        final BooleanSupplier rise = () -> {
            final boolean over = c.over(o -> {
                check(life(o).rising != null && o.noPhysics, () -> "one stands there in plain sight, at " + o.position().subtract(plot.at(0)));
                check(o.getY() + o.getBbHeight() < Y + 1.1, () -> "one begins " + (o.getY() - Y - 1) + " blocks over the ground");
                were.put(o, o.position());
            });
            for (final Map.Entry<Mob, Vec3> e : were.entrySet()) {
                final Mob o = e.getKey();
                final Vec3 now = o.position();
                check(o.getHealth() == o.getMaxHealth(), () -> "the ground hurts one: " + plot.say());
                if (life(o).rising == null) continue;
                took.merge(o, 1, Integer::sum);
                check(life(o).thoughts == 0 && life(o).senses.read("leader") == null, () -> "one thinks or follows before it is out: " + plot.say());
                check(minds.hands().clip(o).endsWith(" rise"), () -> "it plays " + minds.hands().clip(o));
                check(now.x == e.getValue().x && now.z == e.getValue().z && now.y >= e.getValue().y && now.y - e.getValue().y < 0.1, () -> "one went from " + e.getValue() + " to " + now + " in a tick");
                e.setValue(now);
                if (took.get(o) != 5) continue;
                final Vec3 stands = Kept.read(life(o).kept.write()).rises;
                check(stands != null && stands.distanceTo(new Vec3(now.x, Y + 1, now.z)) < 0.01, () -> "saved in the ground it would come back there, and not at " + stands);
                o.setPos(now.add(0, 0, 1.2)); // a hard blow, into the earth beside
            }
            return over && were.keySet().stream().allMatch(o -> life(o).rising == null);
        };
        s.run(() -> {
            floor.accept(Blocks.OAK_LEAVES);
            c.begin(14, 2);
            faces(c.p, -90);
            other[0] = plot.join("watches too", 26);
            other[0].player.setGameMode(GameType.CREATIVE);
            faces(other[0], 90);
        }).after(5, c::call).when("its call to be over", 160, c::over, () -> {
            check(c.came.isEmpty(), () -> c.came.size() + " came out of leaves: " + plot.say());
            floor.accept(Blocks.OAK_PLANKS);
        }).after(65, c::call).when("three of them to be out", 160, rise, () -> {
            check(c.came.size() == 3 && c.at.get(0) >= 40, () -> c.came.size() + " came at " + c.at + " ticks, and three were to come once every other place was looked for: " + plot.say());
            for (final Mob o : c.came) {
                check(took.get(o) >= 9 && took.get(o) <= 10, () -> "one was out after " + took.get(o) + " ticks, and it takes 10");
                check(Math.abs(o.getY() - Y - 1) < 0.01 && !o.noPhysics, () -> "one is let go at " + o.position().subtract(plot.at(0)));
            }
            final Mob one = c.came.get(0);
            final BlockPos over = one.blockPosition().above(5);
            check(Rising.refuses(one, one.position()) == null, () -> "it could not come up there again: " + Rising.refuses(one, one.position()));
            plot.level.setBlock(over, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            check("there is a roof over it".equals(Rising.refuses(one, one.position())), () -> "it comes up in a house: " + Rising.refuses(one, one.position()));
            plot.level.setBlock(over, Blocks.OAK_LOG.defaultBlockState(), 2);
            check(Rising.refuses(one, one.position()) == null, () -> "a bough keeps it down: " + Rising.refuses(one, one.position()));
            plot.level.setBlock(over, Blocks.AIR.defaultBlockState(), 2);
            other[0].player.setGameMode(GameType.SURVIVAL);
        }).after(5, () -> {
            for (final Mob o : c.came) {
                check(c.bear.getStringUUID().equals(life(o).senses.read("leader")), () -> "one does not follow it: " + plot.say());
                check((Double) life(o).senses.read("answered") < 100, () -> "one came in silence");
            }
        }).when("all of them to hunt", 60, () -> c.came.stream().allMatch(o -> state(o).startsWith("hunt") || state(o).equals("bite")), () -> check(c.came.stream().allMatch(o -> o.getY() > Y + 0.99), () -> "one sank again: " + plot.say()));
    }

    /** Whether that one is behind a leg of the bear, as they see it along the strip: bear.body.json has its legs from 0.2 to 0.7 blocks aside. */
    private static boolean hides(final Calling c, final StandIn p, final Mob o) {
        final Vec3 eye = p.player.getEyePosition();
        final double part = (c.bear.getX() - eye.x) / (o.getX() - eye.x);
        final double aside = Math.abs(eye.z + (o.getZ() - eye.z) * part - c.bear.getZ());
        return part > 0 && part < 1 && aside > 0.35 && aside < 0.55;
    }

    private static void faces(final StandIn p, final float yaw) {
        p.player.setYRot(yaw);
        p.player.setYHeadRot(yaw);
        p.player.setXRot(0);
    }

    /**
     * Whoever called them is gone: they stay as long as they hunt and a while longer, then run off, in a group or not. Where a
     * player watches they are gone once they have run for as long as they may, and no sooner. One that came by itself stays.
     */
    private void summonLeaves(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        final Mob[] other = new Mob[1];
        final int[] n = new int[1];
        s.run(() -> {
            plot.yard(LONG - 1);
            c.begin(20, 32);
            other[0] = plot.put(EntityType.OCELOT, 18);
        }).after(5, c::call).when("its call to be over", 120, c::over, () -> {
            check(c.came.size() == 3, () -> "only " + c.came.size() + " came");
            c.p.player.setGameMode(GameType.SURVIVAL);
        }).when("all of them to hunt", 60, () -> c.came.stream().allMatch(o -> state(o).startsWith("hunt") || state(o).equals("bite")), () -> c.bear.discard()).when("250 ticks", 260, () -> {
            c.p.player.setHealth(c.p.player.getMaxHealth());
            return ++n[0] >= 250;
        }, () -> {
            check(c.came.stream().noneMatch(this::leaves), () -> "one left in the middle of its hunt: " + plot.say());
            c.p.player.setGameMode(GameType.CREATIVE);
            plot.apart();
            for (int i = 0; i < 3; i++) place(plot, c.came.get(i), 24 + 2 * i);
            look(plot, c.p, 34);
            c.p.player.setYRot(90);
            c.p.player.setXRot(0);
        }).after(150, () -> check(c.came.stream().noneMatch(this::leaves), () -> "one left at once: " + plot.say())).when("all of them to run off", 90, () -> c.came.stream().allMatch(this::leaves), () -> { }).after(60, () -> {
            check(c.came.stream().noneMatch(Entity::isRemoved), () -> "one was gone before their eyes: " + plot.say());
        }).when("all of them to be gone", 60, () -> c.came.stream().allMatch(Entity::isRemoved), () -> check(!leaves(other[0]), () -> "one that nobody called left with them: " + plot.say()));
    }

    /**
     * It lives: they stay while it hunts, though they hunt nobody themselves. After the hunt they run off, away from whoever
     * watches, and are its own no more: they take no part in its next hunt, and it may call others in. They are gone as soon as
     * nobody sees them. It stays, and so does one that nobody called.
     */
    private void summonOff(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        final Mob[] other = new Mob[1];
        final List<Mob> were = new ArrayList<>();
        final double[] far = new double[3];
        s.run(() -> {
            plot.yard(LONG - 1);
            c.begin(20, 32);
            other[0] = plot.put(EntityType.OCELOT, 18);
        }).after(5, c::call).when("its call to be over", 120, c::over, () -> {
            check(c.came.size() == 3, () -> "only " + c.came.size() + " came");
            were.addAll(c.came);
            place(plot, c.bear, 16); // it senses them there, and nobody who follows it does
            for (int i = 0; i < 3; i++) place(plot, were.get(i), 1 + 2 * i);
            place(plot, other[0], 7);
            look(plot, c.p, 38);
            c.p.player.setYRot(90);
            c.p.player.setXRot(0);
            c.p.player.setGameMode(GameType.SURVIVAL);
        }).when("it to hunt", 40, () -> state(c.bear).equals("hunt"), () -> { }).after(240, () -> {
            check(were.stream().noneMatch(this::leaves), () -> "one left while it hunts: " + plot.say());
            check(were.stream().allMatch(o -> state(o).equals("calm")), () -> "one hunts too, and was not to: " + plot.say());
            check(life(c.bear).senses.read("helpers").equals(4.0), () -> "it has " + life(c.bear).senses.read("helpers") + ", and three came to the one it had");
            c.p.player.setGameMode(GameType.CREATIVE);
            for (int i = 0; i < 3; i++) place(plot, were.get(i), 24 + 2 * i);
        }).when("all of them to run off", 240, () -> were.stream().allMatch(this::leaves), () -> {
            for (int i = 0; i < 3; i++) far[i] = were.get(i).distanceTo(c.p.player);
            c.p.player.setGameMode(GameType.SURVIVAL);
        }).after(40, () -> {
            for (int i = 0; i < 3; i++) {
                final Mob o = were.get(i);
                final double was = far[i];
                check(!o.isRemoved(), () -> "one was gone before their eyes: " + plot.say());
                check(leaves(o) && life(o).senses.read("leader") == null, () -> "one hunts again, or follows it: " + plot.say());
                check(o.distanceTo(c.p.player) > was + 4, () -> "one was " + was + " blocks from them and is " + o.distanceTo(c.p.player) + ": " + plot.say());
            }
            check(state(c.bear).equals("hunt") && life(c.bear).senses.read("helpers").equals(1.0), () -> "it is in " + state(c.bear) + " with " + life(c.bear).senses.read("helpers") + ", and was to hunt with the one it had");
            c.p.player.setYRot(-90);
        }).when("all of them to be gone", 45, () -> were.stream().allMatch(Entity::isRemoved), () -> {
            check(!leaves(other[0]) && !leaves(c.bear), () -> "it left itself, or one that nobody called: " + plot.say());
            c.p.player.setGameMode(GameType.CREATIVE);
            c.call();
        }).when("another call to be over", 120, c::over, () -> {
            final int all = plot.level.getEntitiesOfClass(Ocelot.class, c.bear.getBoundingBox().inflate(40)).size();
            check(c.came.size() == 3 && all == 4, () -> c.came.size() + " came to the next call, and " + all + " are there: " + plot.say());
        });
    }

    /** Whether it runs off, or is gone. */
    private boolean leaves(final Mob mob) {
        return mob.isRemoved() || state(mob).startsWith("leave");
    }

    /** Their land unloads: it comes back, and they do not, nor is the seat taken that one of them sat in. One that a player named does. */
    private void summonUnload(final Script s) {
        final Plot plot = s.plot;
        final Calling c = new Calling(plot);
        final Mob[] other = new Mob[1];
        final Entity[] cart = new Entity[1];
        s.run(() -> {
            plot.yard(LONG - 1);
            c.begin(20, 32);
            other[0] = plot.put(EntityType.OCELOT, 18);
        }).after(5, c::call).when("its call to be over", 120, c::over, () -> {
            check(c.came.size() == 3, () -> "only " + c.came.size() + " came");
            cart[0] = EntityType.MINECART.create(plot.level);
            cart[0].moveTo(plot.at(24));
            plot.level.addFreshEntity(cart[0]);
            check(c.came.get(1).startRiding(cart[0], true), () -> "it does not sit in the cart");
        }).after(25, () -> {
            c.came.get(0).setCustomName(Component.literal("Rex")); // at the last moment
            c.p.leave();
            plot.players.clear();
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> { }).after(60, () -> plot.force(true))
                .when("it to come back", 400, () -> plot.ticking() && plot.level.getEntity(c.bear.getUUID()) != null && plot.level.getEntity(other[0].getUUID()) != null && plot.level.getEntity(cart[0].getUUID()) != null, () -> { }).after(15, () -> {
            final Entity now = plot.level.getEntity(cart[0].getUUID());
            final int in = now.getPassengers().size();
            now.discard();
            check(plot.level.getEntity(c.bear.getUUID()) != c.bear, () -> "it was only out of sight");
            for (int i = 1; i < 3; i++) check(plot.level.getEntity(c.came.get(i).getUUID()) == null, () -> "one that it called in came back too");
            check(in == 0, () -> "the cart still has a rider, who is nowhere");
            check(plot.level.getEntity(c.came.get(0).getUUID()) != null, () -> "one that a player named is gone");
        });
    }

    /** What forty hunters take of the server's time. The bound is a boss's budget each: the design asks a tenth of it. */
    private void cost(final Script s) {
        final Plot plot = s.plot;
        s.run(() -> {
            plot.alone(); // it counts who has a mind, and the game spawns cows and pigs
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
