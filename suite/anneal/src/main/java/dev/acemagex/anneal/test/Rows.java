package dev.acemagex.anneal.test;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Fire;
import dev.acemagex.anneal.rules.Fire.Blaze;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.rules.Shaping;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.StationEntity;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The server's own rows ({@code /anneal test row <name>}, testing/world.json): what only a running world shows, played with
 * stand-in players through the game's own handlers. Under Heddle's test switch only.
 */
public final class Rows {

    static final ResourceLocation BLADE = ResourceLocation.fromNamespaceAndPath("anneal", "plain_blade");
    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    /** The score the last made notice of the blade carried. */
    private static OptionalDouble made = OptionalDouble.empty();
    private static boolean listening;
    /** Whom {@link #guards} keeps out: nobody once a row begins. */
    private static final Set<UUID> BARRED = new HashSet<>();

    static {
        ROWS.put("cools", Rows::cools);
        ROWS.put("heats", Rows::heats);
        ROWS.put("unloads", Rows::unloads);
        ROWS.put("forges", Rows::forges);
        ROWS.put("cracks", Rows::cracks);
        ROWS.put("burns", Rows::burns);
        ROWS.put("leaves", Rows::leaves);
        ROWS.put("logs-out", Rows::logsOut);
        ROWS.put("two-smiths", Rows::twoSmiths);
        ROWS.put("broken", Rows::broken);
        ROWS.put("full-pack", Rows::fullPack);
        ROWS.put("creative", Rows::creative);
        ROWS.put("restart-before", Rows::restartBefore);
        ROWS.put("restart-after", Rows::restartAfter);
        ROWS.put("bellows", Rows::bellows);
        ROWS.put("shown", Rows::shown);
        ROWS.put("held-key", Rows::heldKey);
        ROWS.put("blank-back", Rows::blankBack);
        ROWS.put("not-loaded", Rows::notLoaded);
        ROWS.put("crumbles", Rows::crumbles);
        ROWS.put("sneaks", Rows::sneaks);
        ROWS.put("guarded", Rows::guarded);
        QuenchRows.register(ROWS);
        BloomRows.register(ROWS);
        HearthRows.register(ROWS);
        DeployerRows.register(ROWS);
        TagRows.register(ROWS);
        PlateRows.register(ROWS);
        PatternRows.register(ROWS);
    }

    private Rows() {
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** The rows' own touch guard, there only under the test switch: it keeps out whom a row names. */
    public static Verdict guards(final TouchQuery q) {
        return q.actor() instanceof TouchActor.Player p && BARRED.contains(p.player().getUUID()) ? Verdict.no(Component.literal("kept out by the row")) : Verdict.yes();
    }

    static void bar(final FakePlayer p) {
        BARRED.add(p.getUUID());
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        BARRED.clear();
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer().overworld()));
            NeoForge.EVENT_BUS.addListener(MadeEvent.class, e -> {
                if (e.process().equals(BLADE)) made = e.context().score();
            });
            BloomRows.listen();
        }
        // the second half of the restart pair goes on where the first one stood, and must not clear it
        final boolean again = name.equals("restart-after");
        final Scene s = new Scene(level, name, Scene.slot(level, java.util.List.copyOf(ROWS.keySet()).indexOf(again ? "restart-before" : name)));
        s.guard(() -> {
            if (!again) s.lay();
            // a tick for the stations' chunk to be there
            s.later(2, () -> row.accept(s));
        });
        return true;
    }

    // ---- what the rows read ------------------------------------------------------------------------------------------

    static WorkFile<Item> work() {
        return AnnealData.server().works().get(BLADE);
    }

    private static Metal metal() {
        return AnnealData.server().metalOf(work()).orElseThrow();
    }

    static Shaping shaping() {
        return work().shaping();
    }

    private static Fire fire() {
        return AnnealData.server().fires().get(ResourceLocation.fromNamespaceAndPath("anneal", "forge_hearth"));
    }

    /** From here on no blade was made. */
    static void nothingMade() {
        made = OptionalDouble.empty();
    }

    static boolean somethingMade() {
        return made.isPresent();
    }

    /** The score of the last blade made. */
    static double score() {
        return made.orElse(Double.NaN);
    }

    static Piece stored(final StationEntity station) {
        return station.held().get(AnnealItems.PIECE_STATE.get()).piece();
    }

    static Reading reading(final Scene s, final StationEntity station) {
        return station.reading().orElseGet(() -> {
            s.fail("no piece lies there: " + Scene.at(station));
            return null;
        });
    }

    static ItemStack piece(final Scene s, final double degrees, final int burnt, final int blows, final int cracks) {
        return AnnealItems.piece(new PieceState(BLADE, new Piece(degrees, s.level.getGameTime(), burnt, blows > 0 ? 1 : 0, blows == 0, blows, cracks, Piece.UNTOLD, Quenched.NEVER)));
    }

    private static final double HOT = 1080;

    // ---- the heat --------------------------------------------------------------------------------------------------

    /** On the anvil and then in the pack a piece cools by the clock alone: nothing is written until it is touched. */
    private static void cools(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        final long from = s.level.getGameTime();
        anvil.lay(piece(s, HOT, 0, 0, 0));
        final Piece was = stored(anvil);
        s.later(120, () -> {
            final double air = 20;
            final double wanted = air + (HOT - air) * Math.exp(-(s.level.getGameTime() - from) / 600.0);
            s.near(wanted, reading(s, anvil).now().degrees(), 1e-6, "after 120 ticks on the anvil");
            s.check(stored(anvil).equals(was), "the anvil wrote its piece while nobody touched it");
            s.use(p, s.anvilPos(), Direction.UP);
            final ItemStack held = p.getOffhandItem();
            s.check(anvil.held().isEmpty() && held.is(AnnealItems.PIECE.get()), "it was not lifted into the free hand: " + held);
            s.later(80, () -> {
                final double then = air + (HOT - air) * Math.exp(-(s.level.getGameTime() - from) / 600.0);
                s.near(then, Reading.inAir(AnnealData.server(), held, s.level.getGameTime()).orElseThrow().now().degrees(), 1e-6, "carried for 80 more");
                s.ok("");
            });
        });
    }

    /** A blank laid in the hearth follows the fire, and each pull of the bellows drives it, one a stroke. */
    private static void heats(final Scene s) {
        final HearthEntity hearth = s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AnnealItems.BLADE_BLANK.get(), 2));
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.check(p.getOffhandItem().getCount() == 1 && hearth.held().is(AnnealItems.PIECE.get()), "the blank was not laid in: " + Scene.at(hearth));
        final long from = s.level.getGameTime();
        s.later(100, () -> {
            // the numbers the shipped file gives, not read from it: a file read wrong would agree with itself
            s.near(980 + (20 - 980) * Math.exp(-(s.level.getGameTime() - from) / 100.0), reading(s, hearth).now().degrees(), 1e-6, "in the fire alone");
            final double before = reading(s, hearth).now().degrees();
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.near(60, hearth.extra(), 1e-6, "two presses at once are one pull");
            final long pulled = s.level.getGameTime();
            s.later(40, () -> {
                // a fire 60 degrees hotter that sinks over 120 ticks, the piece following over 100: 60 * 120 / (120 - 100) is 360
                final double t = s.level.getGameTime() - pulled;
                s.near(980 + (before - 980 - 360) * Math.exp(-t / 100) + 360 * Math.exp(-t / 120), reading(s, hearth).now().degrees(), 1e-6, "40 ticks after a pull");
                s.use(p, s.hearthPos(), Direction.SOUTH);
                s.check(hearth.extra() > 60, "a second pull a stroke later adds to the first: " + hearth.extra());
                s.ok("");
            });
        });
    }

    /** The bellows drive a fire no higher than its file allows, a stroke at a time. */
    private static void bellows(final Scene s) {
        s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        blowBellows(s, p, 12);
    }

    private static void blowBellows(final Scene s, final FakePlayer p, final int left) {
        s.use(p, s.hearthPos(), Direction.SOUTH);
        if (left > 0) {
            s.later(12, () -> blowBellows(s, p, left - 1));
            return;
        }
        s.near(300, s.hearth().extra(), 1e-6, "after a dozen pulls and one");
        s.ok("");
    }

    /** A chunk away is time passed: the piece is as hot and as burnt as if someone had watched, and never lost. The hearth's fuel runs out meanwhile. */
    private static void unloads(final Scene near) {
        final BlockPos spawn = near.level.getSharedSpawnPos();
        final ChunkPos c = new ChunkPos((spawn.getX() >> 4) + 44, (spawn.getZ() >> 4) - 44);
        final Scene s = new Scene(near.level, near.row, new BlockPos(c.getMinBlockX() + 7, 150, c.getMinBlockZ() + 7));
        s.level.setChunkForced(c.x, c.z, true);
        s.until(200, () -> s.level.isLoaded(s.at), "the far chunk", () -> {
            final HearthEntity hearth = s.hearth();
            final AnvilEntity anvil = s.anvil();
            // two sticks: 66 ticks
            hearth.setFuel(new ItemStack(Items.STICK, 2));
            hearth.lay(piece(s, 1200, 5, 3, 1));
            hearth.pull();
            anvil.lay(piece(s, 1250, 90, 3, 3));
            final Piece inFire = stored(hearth);
            final Piece inAir = stored(anvil);
            final Blaze blaze = new Blaze(hearth.extra(), s.level.getGameTime());
            s.level.setChunkForced(c.x, c.z, false);
            s.until(2400, () -> !s.level.isLoaded(s.at), "the far chunk to unload", () -> s.later(90, () -> {
                s.check(!s.level.isLoaded(s.at), "a station loaded its chunk again");
                s.level.setChunkForced(c.x, c.z, true);
                s.until(200, () -> s.level.isLoaded(s.at), "the far chunk again", () -> {
                    final long now = s.level.getGameTime();
                    final HearthEntity h = s.hearth();
                    final AnvilEntity a = s.anvil();
                    s.check(h != hearth && a != anvil, "the stations were never unloaded");
                    final Piece fed = inFire.settled(fire().heating(metal(), inFire, blaze), metal(), shaping(), inFire.at() + 66);
                    final Piece wantedFire = fed.settled(metal().cooling(fed.degrees()), metal(), shaping(), now);
                    final Piece wantedAir = inAir.settled(metal().cooling(inAir.degrees()), metal(), shaping(), now);
                    final Piece isFire = reading(s, h).now();
                    s.near(wantedFire.degrees(), isFire.degrees(), 1e-6, "in the hearth");
                    s.check(isFire.burnt() == wantedFire.burnt() && isFire.blows() == 3 && isFire.cracks() == 1, "in the hearth: " + isFire + ", not " + wantedFire);
                    s.check(h.lasts() == 0, "the fire outlived its fuel: " + Scene.at(h));
                    s.check(reading(s, a).now().equals(wantedAir), "on the anvil: " + reading(s, a).now() + ", not " + wantedAir);
                    s.check(wantedAir.burnt() > 90 && wantedAir.degrees() < 1150, "the row waited too short to show anything: " + wantedAir);
                    s.level.setBlock(s.hearthPos(), Blocks.AIR.defaultBlockState(), 3);
                    s.level.setBlock(s.anvilPos(), Blocks.AIR.defaultBlockState(), 3);
                    s.level.setChunkForced(c.x, c.z, false);
                    s.ok("away for " + (now - inFire.at()) + " ticks");
                });
            }));
        });
    }

    // ---- the work -------------------------------------------------------------------------------------------------

    /** The whole of it by hand: a blank, two or three heats, the quench, a temper colour and a blade, with nothing left behind that holds a station. */
    private static void forges(final Scene s) {
        s.hearth();
        s.anvil();
        made = OptionalDouble.empty();
        final FakePlayer p = s.smith("anneal_a");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AnnealItems.BLADE_BLANK.get()));
        heat(s, p, 4);
    }

    private static void heat(final Scene s, final FakePlayer p, final int left) {
        s.check(left > 0, "four heats were not enough: " + Scene.at(s.anvil()));
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.check(!s.hearth().held().isEmpty(), "nothing was laid in the hearth");
        draw(s, p, left);
    }

    /** Pulls until the piece is a good yellow, then carries it over. */
    private static void draw(final Scene s, final FakePlayer p, final int left) {
        if (reading(s, s.hearth()).now().degrees() < 1075) {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.later(1, () -> draw(s, p, left));
            return;
        }
        s.use(p, s.hearthPos(), Direction.UP);
        s.check(p.getOffhandItem().is(AnnealItems.PIECE.get()), "the hot piece did not come to the free hand: " + p.getOffhandItem());
        s.later(25, () -> {
            s.use(p, s.anvilPos(), Direction.UP);
            s.later(8, () -> strikes(s, p, left));
        });
    }

    private static void strikes(final Scene s, final FakePlayer p, final int left) {
        if (stored(s.anvil()).forged(shaping())) {
            s.check(!s.visited(s.anvilPos()) && !somethingMade(), "the last blow did not end the visit, or made the blade before the quench");
            // at once: the last blow is no press of the use key
            s.use(p, s.anvilPos(), Direction.UP);
            s.check(p.getOffhandItem().is(AnnealItems.PIECE.get()) && s.anvil().held().isEmpty(), "the forged piece was not lifted off: " + p.getOffhandItem());
            breaks(s, p);
            s.later(8, () -> QuenchRows.finishes(s, p));
            return;
        }
        final Reading r = reading(s, s.anvil());
        if (!r.band().works()) {
            s.use(p, s.anvilPos(), Direction.UP);
            s.check(p.getOffhandItem().is(AnnealItems.PIECE.get()), "the cooled piece was not lifted off: " + p.getOffhandItem());
            s.check(!s.visited(s.anvilPos()), "lifting the piece off did not end the visit");
            s.later(8, () -> heat(s, p, left - 1));
            return;
        }
        final int before = r.now().blows();
        s.attack(p, s.anvilPos());
        s.attack(p, s.anvilPos());
        s.check(stored(s.anvil()).blows() == before + 1, "two presses in one tick are one blow: " + before + ", then " + Scene.at(s.anvil()));
        if (stored(s.anvil()).forged(shaping())) strikes(s, p, left);
        else s.later(8, () -> strikes(s, p, left));
    }

    /** A pickaxe takes the anvil: no visit left behind guards it. */
    private static void breaks(final Scene s, final FakePlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        s.attack(p, s.anvilPos());
        s.check(p.gameMode.destroyBlock(s.anvilPos()), "the anvil could not be broken after the work");
    }

    /** Struck cold it cracks, is said to be near its end, and breaks at its limit into what the file leaves. */
    private static void cracks(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, 400, 0, 2, 0));
        blow(s, p, 1);
    }

    private static void blow(final Scene s, final FakePlayer p, final int n) {
        s.later(6, () -> {
            // the last one with the game's own drops switched off: what is left of metal falls all the same
            if (n < 4) s.attack(p, s.anvilPos());
            else s.withoutBlockDrops(() -> s.attack(p, s.anvilPos()));
            if (n < 4) {
                s.check(reading(s, s.anvil()).now().cracks() == n, "blow " + n + ": " + Scene.at(s.anvil()));
                s.check(reading(s, s.anvil()).danger().isPresent() == (n >= 3), "the danger is said from the third crack on: crack " + n);
                blow(s, p, n + 1);
                return;
            }
            s.check(s.anvil().held().isEmpty(), "the fourth crack did not break it: " + Scene.at(s.anvil()));
            s.check(s.dropped(Items.IRON_NUGGET) == 9, "it left " + s.dropped(Items.IRON_NUGGET) + " nuggets, not 9");
            s.check(!s.visited(s.anvilPos()), "the visit outlived the piece");
            breaks(s, p);
            s.ok("");
        });
    }

    /** Burnt to its limit it still lies there, and can be lifted out, which is its smith's first word; laid back it is taken by a pull once they have had their time. */
    private static void burns(final Scene s) {
        final HearthEntity hearth = s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        hearth.lay(piece(s, 1400, 30, 2, 0));
        s.later(40, () -> {
            s.check(reading(s, hearth).burningAway() && !reading(s, hearth).doomed(), "the danger is said before the limit: " + Scene.at(hearth));
            hearth.lay(piece(s, 1400, 99, 2, 0));
            s.later(10, () -> {
                s.check(reading(s, hearth).doomed(), "ten ticks on it is at its limit: " + Scene.at(hearth));
                s.use(p, s.hearthPos(), Direction.UP);
                s.check(p.getOffhandItem().is(AnnealItems.PIECE.get()), "it could not be saved from the fire: " + p.getOffhandItem());
                s.later(8, () -> {
                    s.use(p, s.hearthPos(), Direction.SOUTH);
                    s.check(!hearth.held().isEmpty(), "it was not laid in again");
                    s.later(10, () -> {
                        s.use(p, s.hearthPos(), Direction.SOUTH);
                        s.check(!hearth.held().isEmpty() && reading(s, hearth).doomed(), "a pull 18 ticks after the first word took the piece");
                        s.later(30, () -> {
                            s.use(p, s.hearthPos(), Direction.SOUTH);
                            s.check(!hearth.held().isEmpty(), "a pull 48 ticks after the first word took the piece, not 60");
                            s.later(14, () -> {
                                s.withoutBlockDrops(() -> s.use(p, s.hearthPos(), Direction.SOUTH));
                                s.check(hearth.held().isEmpty(), "a pull 62 ticks after the first word did not take it: " + Scene.at(hearth));
                                s.check(s.dropped(Items.IRON_NUGGET) == 3, "it left " + s.dropped(Items.IRON_NUGGET) + " nuggets, not 3");
                                s.ok("");
                            });
                        });
                    });
                });
            });
        });
    }

    /** A smith told at the hearth who carries the piece over still white has had their word: blows soon after it shape, a later one crumbles it. */
    private static void crumbles(final Scene s) {
        final HearthEntity hearth = s.hearth();
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        hearth.lay(piece(s, 1400, 99, 2, 0));
        s.later(10, () -> {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(!hearth.held().isEmpty() && stored(hearth).told() == s.level.getGameTime(), "the pull did not give the first word: " + Scene.at(hearth));
            s.later(24, () -> {
                s.use(p, s.hearthPos(), Direction.UP);
                s.later(8, () -> {
                    s.use(p, s.anvilPos(), Direction.UP);
                    s.later(8, () -> {
                        s.attack(p, s.anvilPos());
                        s.check(!anvil.held().isEmpty() && stored(anvil).blows() == 3 && reading(s, anvil).doomed(), "a blow 40 ticks after the first word: " + Scene.at(anvil));
                        s.later(22, () -> {
                            s.withoutBlockDrops(() -> s.attack(p, s.anvilPos()));
                            s.check(anvil.held().isEmpty(), "a blow 62 ticks after the first word did not crumble it: " + Scene.at(anvil));
                            s.check(s.dropped(Items.IRON_NUGGET) == 3, "it left " + s.dropped(Items.IRON_NUGGET) + " nuggets, not 3");
                            s.check(!s.visited(s.anvilPos()), "the visit outlived the piece");
                            s.ok("");
                        });
                    });
                });
            });
        });
    }

    // ---- the visit ------------------------------------------------------------------------------------------------

    /** Walking off ends the visit and leaves the piece as it was worked; another smith goes on with it. */
    private static void leaves(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT, 0, 0, 0));
        s.attack(p, s.anvilPos());
        s.check(stored(anvil).blows() == 1 && s.visited(s.anvilPos()), "the first blow did not begin a visit: " + Scene.at(anvil));
        s.near(HOT - 20, stored(anvil).degrees(), 1e-6, "a blow takes 20 degrees");
        p.moveTo(s.at.getX() + 30, s.at.getY(), s.at.getZ());
        s.until(60, () -> {
            s.tick(p);
            return !s.visited(s.anvilPos());
        }, "the visit to end with its smith gone", () -> {
            s.check(!anvil.held().isEmpty(), "the piece went with its smith");
            s.check(stored(anvil).blows() == 1, "the piece forgot its blow");
            // the anvil takes no two blows closer than the step's interval, whoever strikes
            s.later(8, () -> {
                s.attack(s.smith("anneal_b"), s.anvilPos());
                s.check(stored(anvil).blows() == 2, "another smith could not go on: " + Scene.at(anvil));
                s.ok("");
            });
        });
    }

    /** Logging out mid-heat takes nothing: the piece lies there, and the anvil is free. */
    private static void logsOut(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT, 99, 0, 3));
        s.attack(p, s.anvilPos());
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
        s.later(5, () -> {
            s.check(!s.visited(s.anvilPos()), "the visit outlived its smith");
            s.check(!anvil.held().isEmpty(), "the piece went with its smith");
            s.check(stored(anvil).blows() == 1 && stored(anvil).cracks() == 3, "the piece changed: " + Scene.at(anvil));
            s.check(s.dropped(Items.IRON_NUGGET) == 0, "metal was lost");
            s.ok("");
        });
    }

    /** Leaves a hot piece in the hearth, one on the anvil and one over the trough, each in the middle of a visit, and one in a chest, with the tick it did so. */
    private static void restartBefore(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        s.hearth().lay(piece(s, 400, 7, 5, 2));
        anvil.lay(piece(s, HOT, 0, 3, 1));
        s.attack(s.smith("anneal_a"), s.anvilPos());
        s.check(stored(anvil).blows() == 4 && s.visited(s.anvilPos()), "no visit began: " + Scene.at(anvil));
        QuenchRows.leavesWaiting(s);
        BloomRows.leavesLit(s);
        PatternRows.leavesStanding(s);
        s.level.setBlock(s.at.north(3), Blocks.CHEST.defaultBlockState(), 3);
        final Container chest = (Container) s.level.getBlockEntity(s.at.north(3));
        chest.setItem(0, piece(s, HOT, 0, 6, 2));
        final ItemStack when = new ItemStack(Items.PAPER);
        when.set(DataComponents.CUSTOM_NAME, Component.literal(Long.toString(s.level.getGameTime())));
        chest.setItem(1, when);
        s.ok("");
    }

    /** The same world, started again: each piece has the heat the clock says and all that was done to it, and the anvil can be worked. */
    private static void restartAfter(final Scene s) {
        s.check(s.level.getBlockEntity(s.at.north(3)) instanceof Container, "the first half left no chest here");
        final Container chest = (Container) s.level.getBlockEntity(s.at.north(3));
        final long since = s.level.getGameTime() - Long.parseLong(chest.getItem(1).getHoverName().getString());
        s.check(since > 0, "no time has passed since the first half");
        final Piece stored = Reading.inAir(AnnealData.server(), chest.getItem(0), s.level.getGameTime()).orElseThrow().now();
        s.near(20 + (HOT - 20) * Math.exp(-since / 600.0), stored.degrees(), 1e-6, "in the chest");
        s.check(stored.blows() == 6 && stored.cracks() == 2, "the chest's piece changed: " + stored);
        final Piece fire = reading(s, s.hearth()).now();
        s.near(980 + (400 - 980) * Math.exp(-since / 100.0), fire.degrees(), 1e-6, "in the hearth");
        s.check(fire.blows() == 5 && fire.cracks() == 2 && fire.burnt() == 7, "the hearth's piece changed: " + fire);
        final Piece struck = reading(s, s.anvil()).now();
        // the blow of the first half took 20 degrees
        s.near(20 + (HOT - 20 - 20) * Math.exp(-since / 600.0), struck.degrees(), 1e-6, "on the anvil");
        s.check(struck.blows() == 4 && struck.cracks() == 1, "the anvil's piece changed: " + struck);
        final FakePlayer next = s.smith("anneal_b");
        s.anvil().lay(piece(s, HOT, 0, 4, 1));
        s.attack(next, s.anvilPos());
        s.check(stored(s.anvil()).blows() == 5, "another smith could not go on: " + Scene.at(s.anvil()));
        s.later(8, () -> {
            s.use(next, s.anvilPos(), Direction.UP);
            s.check(s.anvil().held().isEmpty() && !s.visited(s.anvilPos()), "a visit was left behind");
            PatternRows.findsStanding(s);
            breaks(s, next);
            QuenchRows.takesOver(s);
            BloomRows.findsLit(s, s.level.getGameTime() - Long.parseLong(chest.getItem(1).getHoverName().getString()));
            s.ok(since + " ticks after");
        });
    }

    /** One anvil is one smith's while they work it, and two smiths at two anvils do not meet. */
    private static void twoSmiths(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final BlockPos other = s.at.offset(-2, 0, 0);
        final AnvilEntity second = s.anvil(other);
        final FakePlayer a = s.smith("anneal_a");
        final FakePlayer b = s.smith("anneal_b");
        anvil.lay(piece(s, HOT, 0, 0, 0));
        second.lay(piece(s, HOT, 0, 0, 0));
        s.later(10, () -> {
            s.attack(a, s.anvilPos());
            s.attack(b, other);
            s.check(stored(anvil).blows() == 1 && stored(second).blows() == 1, "each strikes their own: " + Scene.at(anvil) + " and " + Scene.at(second));
            s.later(10, () -> {
                s.attack(b, s.anvilPos());
                s.check(stored(anvil).blows() == 1, "a second smith struck the first one's piece");
                s.use(b, s.anvilPos(), Direction.UP);
                s.check(!anvil.held().isEmpty() && b.getOffhandItem().isEmpty(), "a second smith took the first one's piece");
                s.use(a, s.anvilPos(), Direction.UP);
                s.check(anvil.held().isEmpty(), "the smith could not take their own piece");
                s.ok("");
            });
        });
    }

    // ---- never lost for nothing --------------------------------------------------------------------------------------

    /** What a client is told of each station: the piece on it, and then that it has gone. The stand-in takes the packets a client's own would. */
    private static void shown(final Scene s) {
        for (final StationEntity station : new StationEntity[] {s.anvil(), s.hearth()}) {
            final StationEntity seen = (StationEntity) station.getType().create(station.getBlockPos(), station.getBlockState());
            station.lay(piece(s, HOT, 0, 2, 0));
            seen.onDataPacket(null, (ClientboundBlockEntityDataPacket) station.getUpdatePacket(), s.level.registryAccess());
            s.check(ItemStack.matches(seen.held(), station.held()), "a client sees " + seen.held() + ", not " + station.held());
            station.clear();
            seen.onDataPacket(null, (ClientboundBlockEntityDataPacket) station.getUpdatePacket(), s.level.registryAccess());
            s.check(seen.held().isEmpty(), "a client still sees " + seen.held() + " on an empty station");
        }
        s.ok("");
    }

    /** A use key held down does one thing: it lays the piece, or lifts it off, never both in turn. */
    private static void heldKey(final Scene s) {
        s.anvil();
        s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        p.setItemInHand(InteractionHand.OFF_HAND, piece(s, HOT, 0, 2, 0));
        hold(s, p, s.anvilPos(), 8, true, () -> hold(s, p, s.anvilPos(), 8, false, () -> hold(s, p, s.hearthPos(), 8, true, () -> hold(s, p, s.hearthPos(), 8, false, () -> {
            // the key one smith holds is nothing to another
            final FakePlayer next = s.smith("anneal_b");
            s.use(p, s.anvilPos(), Direction.UP);
            s.check(!s.anvil().held().isEmpty(), "it was not laid down again");
            s.use(next, s.anvilPos(), Direction.UP);
            s.check(next.getOffhandItem().is(AnnealItems.PIECE.get()), "another smith had to wait for the first one's key: " + Scene.at(s.anvil()));
            s.ok("");
        }))));
    }

    /** Presses as often as the game does for a held key, then lets go for as long as it takes to be a new press. */
    private static void hold(final Scene s, final FakePlayer p, final BlockPos pos, final int left, final boolean lies, final Runnable then) {
        s.use(p, pos, Direction.UP);
        final StationEntity station = (StationEntity) s.level.getBlockEntity(pos);
        s.check(!station.held().isEmpty() == lies, "the key held down " + (lies ? "took the piece off again: " : "laid the piece down again: ") + Scene.at(station));
        if (left > 0) s.later(4, () -> hold(s, p, pos, left - 1, lies, then));
        else s.later(8, then);
    }

    /** Sneaking with an empty main hand lifts the piece from a side of any station, though the off hand holds something; one press does no more than that. At the trough it ends the visit, with nothing plunged. */
    private static void sneaks(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final AnvilEntity anvil = s.anvil();
        // a blade's pattern would be something more to lift
        anvil.setPattern(ItemStack.EMPTY, Direction.NORTH);
        final HearthEntity hearth = s.hearth();
        sneaksAt(s, p, hearth, () -> sneaksAt(s, p, anvil, () -> sneaksAt(s, p, s.trough(), () -> {
            s.check(hearth.extra() == 0, "it pulled the bellows");
            s.later(8, () -> {
                QuenchRows.filled(s).lay(QuenchRows.forged(s, 1000, 2));
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(s.visited(s.troughPos()), "no visit to the trough began: " + Scene.at(s.trough()));
                s.later(8, () -> {
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    p.setShiftKeyDown(true);
                    s.use(p, s.troughPos(), Direction.SOUTH);
                    p.setShiftKeyDown(false);
                    s.check(!s.visited(s.troughPos()) && s.trough().held().isEmpty() && QuenchRows.untouched(p.getMainHandItem()), "with the line there it was not lifted as it was: " + Scene.at(s.trough()) + ", in hand " + p.getMainHandItem());
                    s.ok("");
                });
            });
        })));
    }

    private static void sneaksAt(final Scene s, final FakePlayer p, final StationEntity station, final Runnable then) {
        final BlockPos pos = station.getBlockPos();
        station.lay(piece(s, HOT, 0, 2, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        p.setShiftKeyDown(true);
        s.use(p, pos, Direction.SOUTH);
        s.check(station.held().isEmpty() && p.getMainHandItem().is(AnnealItems.PIECE.get()), "it stayed where it was: " + Scene.at(station) + ", in hand " + p.getMainHandItem());
        s.check(p.getMainHandItem().get(AnnealItems.PIECE_STATE.get()).piece().blows() == 2, "it came off changed: " + p.getMainHandItem());
        s.later(4, () -> {
            // a key held down: a hand that does nothing passes the press on to the other hand
            s.check(s.use(p, pos, Direction.SOUTH).consumesAction(), "the key held on went over to the off hand");
            p.setShiftKeyDown(false);
            s.later(4, () -> {
                s.use(p, pos, Direction.SOUTH);
                s.check(station.held().isEmpty(), "the key held on laid the piece back");
                s.later(8, () -> {
                    p.setShiftKeyDown(true);
                    p.setItemInHand(InteractionHand.OFF_HAND, p.getMainHandItem().copy());
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    if (station instanceof HearthEntity hearth) hearth.setFuel(ItemStack.EMPTY);
                    s.check(!s.use(p, pos, Direction.SOUTH).consumesAction() && station.held().isEmpty(), "with nothing to lift the click was not left to the game");
                    p.setShiftKeyDown(false);
                    then.run();
                });
            });
        });
    }

    /** Whom a guard keeps out does nothing at any station, with either key, a bucket or a piece; let in, the same press begins the visit. */
    private static void guarded(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        BARRED.add(p.getUUID());
        s.anvil().lay(piece(s, HOT, 0, 0, 0));
        s.hearth().lay(piece(s, HOT, 0, 0, 0));
        s.trough().fill(new FluidStack(Fluids.WATER, 1000));
        s.trough().lay(QuenchRows.forged(s, 1000, 0));
        s.attack(p, s.anvilPos());
        s.check(stored(s.anvil()).blows() == 0 && !s.visited(s.anvilPos()), "they struck: " + Scene.at(s.anvil()));
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.check(s.hearth().extra() == 0, "they pulled the bellows");
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(!s.visited(s.troughPos()), "they began a visit to the trough");
        s.later(8, () -> {
            for (final BlockPos pos : new BlockPos[] {s.anvilPos(), s.hearthPos(), s.troughPos()}) s.use(p, pos, Direction.UP);
            s.check(!s.anvil().held().isEmpty() && !s.hearth().held().isEmpty() && !s.trough().held().isEmpty(), "they lifted a piece");
            s.later(8, () -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(!s.trough().fluid().isEmpty(), "they took the water");
                s.hearth().clear();
                p.setItemInHand(InteractionHand.OFF_HAND, QuenchRows.forged(s, 1000, 0));
                s.use(p, s.hearthPos(), Direction.UP);
                s.check(s.hearth().held().isEmpty(), "they laid a piece in");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHARCOAL));
                s.use(p, s.hearthPos(), Direction.SOUTH);
                s.check(p.getMainHandItem().getCount() == 1, "they fed the fire");
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(true);
                s.use(p, s.hearthPos(), Direction.SOUTH);
                p.setShiftKeyDown(false);
                s.check(p.getMainHandItem().isEmpty() && !s.hearth().fuel().isEmpty(), "they took the fuel");
                BARRED.clear();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
                s.later(8, () -> {
                    s.use(p, s.troughPos(), Direction.SOUTH);
                    s.check(s.visited(s.troughPos()), "let in, they could not begin");
                    s.ok("");
                });
            });
        });
    }

    /** A blank laid down by mistake comes back as it was, its name and all. */
    private static void blankBack(final Scene s) {
        s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        final ItemStack blank = new ItemStack(AnnealItems.BLADE_BLANK.get());
        blank.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        p.setItemInHand(InteractionHand.OFF_HAND, blank.copy());
        s.use(p, s.anvilPos(), Direction.UP);
        s.check(s.anvil().held().is(AnnealItems.PIECE.get()) && s.anvil().held().getHoverName().getString().equals("Mine"), "it lies there as " + s.anvil().held());
        s.later(10, () -> {
            s.use(p, s.anvilPos(), Direction.UP);
            s.check(ItemStack.matches(p.getOffhandItem(), blank), "it came back as " + p.getOffhandItem() + " " + p.getOffhandItem().getComponentsPatch());
            s.ok("");
        });
    }

    /** A piece whose work has gone from the data is only ever carried: no pull changes the fire it lies in. Air is no item for a file to name. */
    private static void notLoaded(final Scene s) {
        s.check(AnnealData.ITEM.parse(JsonOps.INSTANCE, new JsonPrimitive("minecraft:air")).isError(), "a file may name air as an item");
        final HearthEntity hearth = s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        final PieceState state = new PieceState(ResourceLocation.fromNamespaceAndPath("anneal", "no_such_work"), new Piece(HOT, s.level.getGameTime(), 0, 1, false, 3, 0, Piece.UNTOLD, Quenched.NEVER));
        hearth.lay(AnnealItems.piece(state));
        s.later(10, () -> {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(hearth.extra() == 0, "a pull drove the fire under a piece nobody can read");
            s.use(p, s.hearthPos(), Direction.UP);
            s.check(state.equals(p.getOffhandItem().get(AnnealItems.PIECE_STATE.get())), "it did not come out as it was: " + p.getOffhandItem());
            s.ok("");
        });
    }

    /** Whatever takes a station away, what lay on it falls once, as warm as it was, with the game's own drops switched off too. */
    private static void broken(final Scene s) {
        s.anvil().lay(piece(s, HOT, 0, 4, 1));
        s.hearth().lay(piece(s, HOT, 0, 5, 1));
        s.later(20, () -> {
            s.level.destroyBlock(s.anvilPos(), false);
            s.withoutBlockDrops(() -> s.level.setBlock(s.hearthPos(), Blocks.STONE.defaultBlockState(), 3));
            s.later(5, () -> {
                s.check(s.dropped(AnnealItems.PIECE.get()) == 2, s.dropped(AnnealItems.PIECE.get()) + " pieces fell from two stations");
                s.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(s.at).inflate(6), e -> e.getItem().is(AnnealItems.PIECE.get())).forEach(e -> {
                    final Piece p = e.getItem().get(AnnealItems.PIECE_STATE.get()).piece();
                    s.check(p.cracks() == 1 && (p.blows() == 4 || p.blows() == 5) && p.degrees() > 900, "it fell changed: " + p);
                });
                s.sweep();
                s.hearth().lay(piece(s, HOT, 0, 5, 1));
                s.level.explode(null, s.hearthPos().getX() + 0.5, s.hearthPos().getY() + 0.5, s.hearthPos().getZ() + 0.5, 2, Level.ExplosionInteraction.BLOCK);
                s.check(s.level.getBlockState(s.hearthPos()).isAir(), "the blast left the hearth standing");
                s.check(s.dropped(AnnealItems.PIECE.get()) == 1, s.dropped(AnnealItems.PIECE.get()) + " pieces fell from a hearth blown up");
                s.ok("");
            });
        });
    }

    /** With no room the piece stays on the anvil, in creative too, where the pack takes a stack by eating it. */
    private static void fullPack(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT, 0, 1, 0));
        for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
        s.later(10, () -> {
            for (final net.minecraft.world.level.GameType mode : new net.minecraft.world.level.GameType[] {net.minecraft.world.level.GameType.SURVIVAL, net.minecraft.world.level.GameType.CREATIVE}) {
                p.setGameMode(mode);
                s.use(p, s.anvilPos(), Direction.UP);
                s.check(!anvil.held().isEmpty(), "the piece left the anvil with no room for it, in " + mode.getName());
            }
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.getInventory().items.set(20, ItemStack.EMPTY);
            s.use(p, s.anvilPos(), Direction.UP);
            s.check(anvil.held().isEmpty() && p.getInventory().items.get(20).is(AnnealItems.PIECE.get()), "one free place was not used");
            s.ok("");
        });
    }

    /** A smith who turns creative mid-visit leaves nothing that keeps the anvil from the next one. */
    private static void creative(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT, 0, 0, 0));
        s.attack(p, s.anvilPos());
        s.check(s.visited(s.anvilPos()), "no visit began");
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        // Heddle ends the visit on the player's next tick, which the game never gives a stand-in
        s.tick(p);
        s.attack(p, s.anvilPos());
        s.check(!anvil.isRemoved() && stored(anvil).blows() == 1, "a hammer in creative broke the anvil, or struck: " + Scene.at(anvil));
        s.later(30, () -> {
            final FakePlayer next = s.smith("anneal_b");
            s.attack(next, s.anvilPos());
            s.check(stored(anvil).blows() == 2, "the next smith could not strike: " + Scene.at(anvil));
            s.later(8, () -> {
                s.use(next, s.anvilPos(), Direction.UP);
                s.check(!s.visited(s.anvilPos()), "a visit was left behind");
                breaks(s, next);
                s.ok("");
            });
        });
    }
}
