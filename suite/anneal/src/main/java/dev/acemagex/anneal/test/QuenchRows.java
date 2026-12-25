package dev.acemagex.anneal.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.BathFile;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Bath;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.rules.Shaping;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.TroughEntity;
import dev.acemagex.anneal.station.Visit;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.api.StrokeView;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/** The rows of the quench and tempering, beside {@link Rows}. */
final class QuenchRows {

    private QuenchRows() {
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("pours", QuenchRows::pours);
        rows.put("plunges", QuenchRows::plunges);
        rows.put("baths", QuenchRows::baths);
        rows.put("trough-visit", QuenchRows::troughVisit);
        rows.put("trough-broken", QuenchRows::troughBroken);
        rows.put("trough-emptied", QuenchRows::troughEmptied);
        rows.put("plunge-drawn", QuenchRows::plungeDrawn);
        rows.put("plunge-turned", QuenchRows::plungeTurned);
        rows.put("tempers", QuenchRows::tempers);
        rows.put("best", QuenchRows::best);
        rows.put("temper-gone", QuenchRows::temperGone);
        rows.put("walled", QuenchRows::walled);
        rows.put("machine", QuenchRows::machine);
    }

    /** A forged blade, soft and at a heat. */
    static ItemStack forged(final Scene s, final double degrees, final int cracks) {
        return quenched(s, degrees, cracks, Quenched.NEVER);
    }

    private static ItemStack quenched(final Scene s, final double degrees, final int cracks, final Quenched quenched) {
        return AnnealItems.piece(new PieceState(Rows.BLADE, new Piece(degrees, s.level.getGameTime(), 0, 2, false, Rows.shaping().blows(), cracks, Piece.UNTOLD, quenched)));
    }

    /** A bucket fills the trough and empties it, one a press however long the key is held, and only with what something is quenched in. */
    private static void pours(final Scene s) {
        final TroughEntity trough = s.trough();
        final FakePlayer p = s.smith("anneal_a");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        s.use(p, s.troughPos(), Direction.UP);
        s.check(trough.fluid().isEmpty() && p.getMainHandItem().is(Items.LAVA_BUCKET), "the trough took lava: " + trough.fluid());
        s.later(8, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            s.use(p, s.troughPos(), Direction.SOUTH);
            s.check(trough.fluid().is(Fluids.WATER) && trough.fluid().getAmount() == 1000 && p.getMainHandItem().is(Items.BUCKET), "a bucket of water did not go in: " + trough.fluid() + ", " + p.getMainHandItem());
            s.later(4, () -> {
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(!trough.fluid().isEmpty(), "the key held on took the water out again");
                s.later(8, () -> {
                    s.use(p, s.troughPos(), Direction.SOUTH);
                    s.check(trough.fluid().isEmpty() && p.getMainHandItem().is(Items.WATER_BUCKET), "the water did not come out: " + trough.fluid() + ", " + p.getMainHandItem());
                    s.ok("");
                });
            });
        });
    }

    static TroughEntity filled(final Scene s) {
        s.trough().fill(new FluidStack(Fluids.WATER, 1000));
        return s.trough();
    }

    /** Lays a forged piece over the water and plunges it at once. */
    private static TroughEntity.Quench plunged(final Scene s, final double degrees, final int cracks, final double straight) {
        final TroughEntity trough = filled(s);
        trough.clear();
        trough.lay(forged(s, degrees, cracks));
        return trough.plunge(straight, s.level.getGameTime()).orElseThrow();
    }

    /** What the colour makes of a plunge into water, by the numbers of the shipped files; the colour that counts is the one it had as the smith began. */
    private static void plunges(final Scene s) {
        final TroughEntity.Quench cherry = plunged(s, 815, 1, 0.9);
        s.check(cherry.plunge() == Piece.Plunge.HARDENED && cherry.after().quenched().hardness() == 1 && cherry.after().cracks() == 1, "at cherry: " + cherry);
        s.near(60, cherry.after().degrees(), 1e-6, "out of the water");
        s.near(0.1, cherry.after().quenched().warp(), 1e-6, "the warp of a line drawn nine tenths straight");
        s.near(0.3 * 0.9, Rows.shaping().score(cherry.after()) - Rows.shaping().score(plunged(s, 815, 1, 0).after()), 1e-6, "what nine tenths more warp take from the score");
        final TroughEntity.Quench dull = plunged(s, 770, 0, 1);
        s.check(dull.plunge() == Piece.Plunge.SOFT && !Rows.stored(s.trough()).quenched().hard() && dull.after().cracks() == 0, "under cherry: " + dull);
        final TroughEntity.Quench bright = plunged(s, 900, 1, 1);
        s.check(bright.plunge() == Piece.Plunge.CRACKED && Rows.stored(s.trough()).quenched().hard() && Rows.stored(s.trough()).cracks() == 2, "over cherry: " + bright);
        final TroughEntity.Quench broken = plunged(s, 900, Rows.shaping().crack().most() - 1, 1);
        s.check(broken.plunge() == Piece.Plunge.BROKEN && s.trough().held().isEmpty() && s.dropped(Items.IRON_NUGGET) > 0, "with a crack left to its limit: " + broken);
        s.sweep();
        s.trough().lay(forged(s, 781, 0));
        final long begun = s.level.getGameTime();
        s.later(10, () -> {
            s.check(!Rows.reading(s, s.trough()).band().hardens(), "it kept its cherry for half a second: " + Scene.at(s.trough()));
            s.check(s.trough().plunge(1, begun).orElseThrow().plunge() == Piece.Plunge.HARDENED, "the colour at the end of the stroke counted: " + Scene.at(s.trough()));
            s.ok("");
        });
    }

    /** Of two baths for one fluid, the one that names it counts before one that names a tag it is in, and of two tags the first by its file's name; and a bath that forgives does. */
    private static void baths(final Scene s) {
        AnnealData.tried(d -> withBath(d, "zz_named", false, new Bath(0.85, 60, 40)), () -> {
            final TroughEntity.Quench q = plunged(s, 900, 1, 1);
            s.check(q.plunge() == Piece.Plunge.HARDENED && q.after().cracks() == 1, "fifty degrees over cherry, in a bath that forgives sixty: " + q);
            s.near(0.85, q.after().quenched().hardness(), 1e-6, "the hardness of the bath that names water itself");
            s.near(40, q.after().degrees(), 1e-6, "out of the bath that names water itself");
        });
        AnnealData.tried(d -> withBath(d, "aa_tagged", true, new Bath(0.5, 0, 60)),
                () -> s.near(0.5, plunged(s, 815, 0, 1).after().quenched().hardness(), 1e-6, "the hardness of the first of two baths that name a tag"));
        s.ok("");
    }

    /** The loaded definitions and one more bath, of water by its own ID or by the tag that the shipped file names. */
    private static Definitions<Item> withBath(final Definitions<Item> d, final String file, final boolean tag, final Bath rules) {
        final Map<ResourceLocation, BathFile> baths = new TreeMap<>(d.baths());
        final BathFile.Fluid water = new BathFile.Fluid(ResourceLocation.withDefaultNamespace("water"), tag);
        baths.put(ResourceLocation.fromNamespaceAndPath("anneal", file), new BathFile(water, ResourceLocation.fromNamespaceAndPath("anneal", "quench_water"), rules));
        return new Definitions<>(d.metals(), d.works(), d.fires(), baths, d.bloomeries(), d.charges(), d.fuels());
    }

    /** A visit begins as a forged piece lies over a bath, and only then; whatever ends it before the line is drawn leaves the piece as it was. */
    private static void troughVisit(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        s.trough();
        p.setItemInHand(InteractionHand.OFF_HAND, forged(s, 1000, 2));
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(!s.trough().held().isEmpty() && !s.visited(s.troughPos()), "a visit began at an empty trough");
        s.later(8, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            s.use(p, s.troughPos(), Direction.SOUTH);
            s.check(s.visited(s.troughPos()), "no visit began with the water poured in: " + Scene.at(s.trough()));
            s.later(8, () -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
                s.use(p, s.troughPos(), Direction.UP);
                s.check(!s.visited(s.troughPos()) && untouched(p.getOffhandItem()), "lifted off, the visit went on or the piece changed: " + p.getOffhandItem());
                s.later(8, () -> {
                    s.use(p, s.troughPos(), Direction.SOUTH);
                    s.check(s.visited(s.troughPos()), "no visit began as the piece was laid down");
                    final FakePlayer other = s.smith("anneal_b");
                    s.use(other, s.troughPos(), Direction.UP);
                    s.check(!s.trough().held().isEmpty(), "another smith took the piece");
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
                    s.later(8, () -> {
                        s.check(!s.visited(s.troughPos()) && untouched(s.trough().held()), "logged out, the visit went on or the piece changed: " + Scene.at(s.trough()));
                        s.use(other, s.troughPos(), Direction.NORTH);
                        s.check(s.visited(s.troughPos()), "another smith could not go on");
                        s.attack(other, s.troughPos());
                        s.check(!s.visited(s.troughPos()) && other.gameMode.destroyBlock(s.troughPos()), "the trough could not be broken after the visit");
                        s.check(s.dropped(AnnealItems.PIECE.get()) == 1, "the piece did not fall from the broken trough");
                        s.ok("");
                    });
                });
            });
        });
    }

    /** A smith at a line not begun may break the trough they are at, without the press of the attack key that ends the visit first; {@link Visit#guard} holds it only for a stroke under way. */
    private static void troughBroken(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        filled(s).lay(forged(s, 1000, 2));
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(s.visited(s.troughPos()), "no visit began: " + Scene.at(s.trough()));
        s.check(p.gameMode.destroyBlock(s.troughPos()), "the smith at the trough could not break it with their line not begun");
        s.check(s.dropped(AnnealItems.PIECE.get()) == 1, "the piece did not fall from the broken trough");
        s.ok("");
    }

    /** The water taken out from under a piece, by its own smith alone, ends the visit and changes nothing; poured back in, a new line is drawn. */
    private static void troughEmptied(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        filled(s).lay(forged(s, 1000, 2));
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(s.visited(s.troughPos()), "no visit began: " + Scene.at(s.trough()));
        final FakePlayer other = s.smith("anneal_b");
        other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        s.use(other, s.troughPos(), Direction.SOUTH);
        s.check(!s.trough().fluid().isEmpty() && other.getMainHandItem().is(Items.BUCKET), "another smith took the water from under the line");
        s.later(8, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            s.use(p, s.troughPos(), Direction.SOUTH);
            s.check(s.trough().fluid().isEmpty() && p.getMainHandItem().is(Items.WATER_BUCKET), "the water did not come out: " + s.trough().fluid() + ", " + p.getMainHandItem());
            s.check(!s.visited(s.troughPos()) && untouched(s.trough().held()), "without a bath the visit went on or the piece changed: " + Scene.at(s.trough()));
            s.later(8, () -> {
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(!s.trough().fluid().isEmpty() && s.visited(s.troughPos()) && untouched(s.trough().held()), "no visit began with the water back: " + Scene.at(s.trough()));
                s.ok("");
            });
        });
    }

    /** With a block against every side there is nowhere to draw the line: no visit begins, and one does once a side is free. With that side blocked and another free, the next click draws a new line. */
    private static void walled(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        filled(s);
        for (final Direction side : Direction.Plane.HORIZONTAL) s.level.setBlock(s.troughPos().relative(side), Blocks.STONE.defaultBlockState(), 3);
        p.setItemInHand(InteractionHand.OFF_HAND, forged(s, 1000, 2));
        s.use(p, s.troughPos(), Direction.UP);
        s.check(!s.trough().held().isEmpty() && !s.visited(s.troughPos()), "a visit began with no side for its line: " + Scene.at(s.trough()));
        s.level.setBlock(s.troughPos().north(), Blocks.AIR.defaultBlockState(), 3);
        s.later(8, () -> {
            s.use(p, s.troughPos(), Direction.NORTH);
            s.check(s.visited(s.troughPos()), "no visit began with a side free again");
            s.level.setBlock(s.troughPos().north(), Blocks.STONE.defaultBlockState(), 3);
            s.level.setBlock(s.troughPos().south(), Blocks.AIR.defaultBlockState(), 3);
            s.later(8, () -> {
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(s.visited(s.troughPos()) && visit(s).begun() == s.level.getGameTime() && untouched(s.trough().held()), "the line stayed behind the block, or the piece changed: " + Scene.at(s.trough()));
                s.ok("");
            });
        });
    }

    /**
     * What the end of a stroke does to the piece, told as Stint tells it: one that a restart cut off has changed nothing; a smith
     * who let go has plunged it, at the colour it had as they pressed and as crooked as it went. The stroke itself is a client's.
     */
    private static void plungeDrawn(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        filled(s).lay(forged(s, 781, 2));
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(s.visited(s.troughPos()), "no visit began: " + Scene.at(s.trough()));
        final long pressed = s.level.getGameTime();
        tell(s, p, pressed, StrokeEnd.LEFT, StepReason.PASSED, 0.4);
        s.check(untouched(s.trough().held()), "a stroke that a restart cut off plunged it: " + Scene.at(s.trough()));
        s.later(10, () -> {
            s.check(untouched(s.trough().held()) && s.visited(s.troughPos()) && !Rows.reading(s, s.trough()).band().hardens(), "it is not under cherry, waiting: " + Scene.at(s.trough()));
            tell(s, p, pressed, StrokeEnd.RELEASED, StepReason.PASSED, 0.4);
            final Quenched after = Rows.stored(s.trough()).quenched();
            s.check(after.hard(), "not judged by its colour at the press: " + Scene.at(s.trough()));
            s.near(0.6, after.warp(), 1e-6, "the warp of a stroke let go at four tenths");
            s.later(3, () -> {
                s.check(!s.visited(s.troughPos()), "the visit went on after the plunge");
                s.ok("");
            });
        });
    }

    /** A visit left with the line half drawn, told as Stint tells it: a smith who logged out, died or changed dimension has changed nothing; one who is still there turned to another station, and the piece is in. */
    private static void plungeTurned(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        filled(s).lay(forged(s, 781, 2));
        s.use(p, s.troughPos(), Direction.SOUTH);
        s.check(s.visited(s.troughPos()), "no visit began: " + Scene.at(s.trough()));
        final long pressed = s.level.getGameTime();
        final FakePlayer gone = s.smith("anneal_gone"); // no other row has this one: a logout stays with a stand-in
        gone.disconnect();
        tell(s, gone, pressed, StrokeEnd.LEFT, StepReason.LEFT, 0.4);
        s.check(untouched(s.trough().held()), "their logout plunged it: " + Scene.at(s.trough()));
        final FakePlayer dead = s.smith("anneal_dead");
        dead.setHealth(0);
        tell(s, dead, pressed, StrokeEnd.LEFT, StepReason.LEFT, 0.4);
        dead.setHealth(dead.getMaxHealth());
        s.check(untouched(s.trough().held()), "their death plunged it: " + Scene.at(s.trough()));
        // one who has changed dimension is there already as Stint tells it, and so may a trough be, at the same place
        final ServerLevel nether = s.level.getServer().getLevel(Level.NETHER);
        s.check(nether != null, "this server has no Nether, so the row shows nothing of a journey");
        final FakePlayer away = s.smith("anneal_away");
        final boolean spared;
        try {
            nether.setBlock(s.troughPos(), AnnealBlocks.QUENCH_TROUGH.get().defaultBlockState(), 3);
            final TroughEntity other = (TroughEntity) nether.getBlockEntity(s.troughPos());
            other.fill(new FluidStack(Fluids.WATER, 1000));
            other.lay(forged(s, 781, 2));
            away.setServerLevel(nether);
            tell(s, away, pressed, StrokeEnd.LEFT, StepReason.LEFT, 0.4);
            spared = untouched(other.held());
            other.clear();
        } finally {
            away.setServerLevel(s.level);
            nether.setBlock(s.troughPos(), Blocks.AIR.defaultBlockState(), 3);
        }
        s.check(spared, "a journey to another dimension plunged the piece at the same place there");
        s.check(untouched(s.trough().held()), "a journey to another dimension plunged it: " + Scene.at(s.trough()));
        tell(s, p, pressed, StrokeEnd.LEFT, StepReason.LEFT, 0.4);
        final Quenched after = Rows.stored(s.trough()).quenched();
        s.check(after.hard(), "turning to another station undid the stroke: " + Scene.at(s.trough()));
        s.near(0.6, after.warp(), 1e-6, "the warp of a stroke left at four tenths");
        s.ok("");
    }

    /** A machine that clicks as a player does lays nothing on a station, works none and takes nothing from one, whatever it holds; and one that carries its owner's ID ends no visit of theirs and holds no key of theirs down. */
    private static void machine(final Scene s) {
        final FakePlayer m = s.smith("a_machine"); // no smith of the rows, by its name
        final HearthEntity hearth = s.hearth();
        s.anvil();
        s.trough();
        m.setItemInHand(InteractionHand.OFF_HAND, forged(s, 1000, 2));
        s.use(m, s.hearthPos(), Direction.SOUTH);
        s.use(m, s.anvilPos(), Direction.UP);
        s.use(m, s.troughPos(), Direction.UP);
        s.check(hearth.held().isEmpty() && s.anvil().held().isEmpty() && s.trough().held().isEmpty() && !m.getOffhandItem().isEmpty(), "it laid its piece on a station");
        m.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        hearth.lay(forged(s, 1000, 2));
        s.anvil().lay(AnnealItems.piece(new PieceState(Rows.BLADE, new Piece(1000, s.level.getGameTime(), 0, 1, false, 2, 0, Piece.UNTOLD, Quenched.NEVER))));
        filled(s).lay(forged(s, 1000, 2));
        s.later(8, () -> {
            s.use(m, s.hearthPos(), Direction.SOUTH);
            s.attack(m, s.anvilPos());
            s.use(m, s.troughPos(), Direction.SOUTH);
            s.check(hearth.extra() == 0, "it pulled the bellows");
            s.check(Rows.stored(s.anvil()).blows() == 2, "it struck a blow: " + Scene.at(s.anvil()));
            s.check(!s.visited(s.anvilPos()) && !s.visited(s.troughPos()), "a visit of a machine's began");
            m.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            s.use(m, s.troughPos(), Direction.SOUTH);
            s.check(!s.trough().fluid().isEmpty(), "it took the water");
            s.later(8, () -> {
                m.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (final BlockPos pos : List.of(s.hearthPos(), s.anvilPos(), s.troughPos())) s.use(m, pos, Direction.UP);
                s.check(!hearth.held().isEmpty() && !s.anvil().held().isEmpty() && !s.trough().held().isEmpty(), "it lifted a piece off");
                final FakePlayer p = s.smith("anneal_a");
                final FakePlayer theirs = FakePlayerFactory.get(s.level, new GameProfile(p.getUUID(), "a_machine"));
                theirs.setGameMode(GameType.SURVIVAL);
                theirs.moveTo(p.position());
                s.use(p, s.anvilPos(), Direction.UP);
                s.check(s.anvil().held().isEmpty() && !p.getOffhandItem().isEmpty(), "the smith got no piece off the anvil: " + Scene.at(s.anvil()));
                s.later(4, () -> {
                    theirs.setShiftKeyDown(true);
                    s.use(theirs, s.anvilPos(), Direction.UP);
                    theirs.setShiftKeyDown(false);
                    s.later(4, () -> {
                        // 8 ticks after the smith's own click, 4 after the machine's
                        s.use(p, s.anvilPos(), Direction.UP);
                        s.check(!s.anvil().held().isEmpty(), "their own machine held a smith's key down");
                        s.use(p, s.troughPos(), Direction.SOUTH);
                        s.check(s.visited(s.troughPos()), "no visit to the trough began: " + Scene.at(s.trough()));
                        s.attack(theirs, s.troughPos());
                        s.check(s.visited(s.troughPos()), "their own machine ended a smith's visit");
                        s.ok("");
                    });
                });
            });
        });
    }

    /** The first half of the restart: a visit to the trough, its line not begun. */
    static void leavesWaiting(final Scene s) {
        filled(s).lay(forged(s, 1000, 2));
        s.use(s.smith("anneal_c"), s.troughPos(), Direction.SOUTH);
        s.check(s.visited(s.troughPos()), "no visit to the trough began: " + Scene.at(s.trough()));
    }

    /** The second: that visit is nobody's now, its line on the side of whoever stood there; the next smith gets one of their own, and the piece is as it was. */
    static void takesOver(final Scene s) {
        s.check(s.visited(s.troughPos()) && visit(s).holders().isEmpty() && untouched(s.trough().held()), "the visit to the trough was not kept as it was: " + Scene.at(s.trough()));
        final FakePlayer d = s.smith("anneal_d");
        s.use(d, s.troughPos(), Direction.NORTH);
        s.check(s.visited(s.troughPos()) && visit(s).holders().contains(d.getUUID()) && visit(s).begun() == s.level.getGameTime(), "no visit of their own: " + visit(s));
        s.attack(d, s.troughPos());
        s.check(!s.visited(s.troughPos()) && untouched(s.trough().held()), "the visit went on or the piece changed: " + Scene.at(s.trough()));
    }

    private static RecordView visit(final Scene s) {
        return StintApi.records(s.level.getServer()).at(s.level.dimension(), s.troughPos()).orElseThrow();
    }

    private static void tell(final Scene s, final FakePlayer p, final long pressed, final StrokeEnd how, final StepReason why, final double score) {
        NeoForge.EVENT_BUS.post(new StepResolvedEvent(visit(s), Optional.of(p), new Drawn(OptionalDouble.of(score), Optional.of(new StrokeView(OptionalLong.of(pressed), Optional.of(how)))), why));
    }

    /** A line as it stands once its one stroke is over. */
    private record Drawn(OptionalDouble score, Optional<StrokeView> stroke) implements StepView {
        @Override public String id() { return "plunge"; }
        @Override public ResourceLocation type() { return ResourceLocation.fromNamespaceAndPath("stint", "trace"); }
        @Override public boolean optional() { return true; }
        @Override public OptionalLong length() { return OptionalLong.empty(); }
        @Override public StepState state() { return StepState.PASSED; }
        @Override public OptionalLong deadline() { return OptionalLong.empty(); }
        @Override public Optional<StepReason> reason() { return Optional.of(StepReason.PASSED); }
    }

    static boolean untouched(final ItemStack stack) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        return state != null && state.piece().quenched().equals(Quenched.NEVER) && state.piece().cracks() == 2 && state.piece().blows() == Rows.shaping().blows();
    }

    /** The rest of the way for a forged blade in the off hand: heated, quenched at cherry, tempered to straw and lifted off as what it is. */
    static void finishes(final Scene s, final FakePlayer p) {
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.until(400, () -> Rows.reading(s, s.hearth()).now().degrees() > 870, "a colour over cherry", () -> {
            s.use(p, s.hearthPos(), Direction.UP);
            s.later(8, () -> {
                filled(s);
                s.use(p, s.troughPos(), Direction.SOUTH);
                s.check(s.visited(s.troughPos()), "no visit to the trough began: " + Scene.at(s.trough()));
                s.until(200, () -> Rows.reading(s, s.trough()).band().hardens(), "cherry over the trough", () -> {
                    s.check(s.trough().plunge(0.95, s.level.getGameTime()).orElseThrow().plunge() == Piece.Plunge.HARDENED, "it did not harden: " + Scene.at(s.trough()));
                    s.use(p, s.troughPos(), Direction.UP);
                    s.check(!s.visited(s.troughPos()) && p.getOffhandItem().is(AnnealItems.PIECE.get()), "the hard piece was not lifted off: " + p.getOffhandItem());
                    s.later(8, () -> {
                        s.use(p, s.hearthPos(), Direction.SOUTH);
                        s.until(400, () -> Rows.reading(s, s.hearth()).tempered(), "straw", () -> {
                            s.use(p, s.hearthPos(), Direction.UP);
                            s.check(p.getOffhandItem().is(AnnealItems.PLAIN_BLADE.get()) && s.hearth().held().isEmpty(), "no blade was lifted off: " + p.getOffhandItem());
                            s.check(Rows.score() >= 0.6 * 0.8, "the made notice carried " + Rows.score());
                            final boolean qualia = ModList.get().isLoaded("qualia");
                            final String saved = p.getOffhandItem().save(s.level.registryAccess()).toString();
                            s.check(!qualia || saved.contains("anneal:forging") && saved.contains("\"anneal:temper\":2"), "the blade does not carry its Forging and straw: " + saved);
                            s.ok("forged at " + Rows.score() + (qualia ? "" : "; Qualia is not here, so its Forging was not looked for"));
                        });
                    });
                });
            });
        });
    }

    /** A hard blade by the fire warms as the file says, whatever the bellows do; lifted off too soon it is what it was, at a temper colour it is done. */
    private static void tempers(final Scene s) {
        final HearthEntity hearth = s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        Rows.nothingMade();
        p.setItemInHand(InteractionHand.OFF_HAND, quenched(s, 60, 1, new Quenched(1, 1, 60)));
        s.use(p, s.hearthPos(), Direction.SOUTH);
        final long from = s.level.getGameTime();
        final double start = Rows.stored(hearth).degrees();
        s.later(20, () -> {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(hearth.extra() > 0, "the bellows did not blow");
            s.later(60, () -> {
                // the numbers the shipped file gives, not read from it
                s.near(900 + (start - 900) * Math.exp(-(s.level.getGameTime() - from) / 850.0), Rows.reading(s, hearth).now().degrees(), 1e-6, "beside the fire");
                s.use(p, s.hearthPos(), Direction.UP);
                final Reading early = Reading.inAir(AnnealData.server(), p.getOffhandItem(), s.level.getGameTime()).orElseThrow();
                s.check(early.now().quenched().hard() && !early.tempered() && !Rows.somethingMade(), "lifted before straw it was not as it was: " + early.now());
                s.later(8, () -> {
                    s.use(p, s.hearthPos(), Direction.SOUTH);
                    s.until(400, () -> Rows.reading(s, hearth).temper() == 1, "bronze", () -> {
                        s.use(p, s.hearthPos(), Direction.UP);
                        s.check(p.getOffhandItem().is(AnnealItems.PLAIN_BLADE.get()) && hearth.held().isEmpty(), "at bronze it was not lifted off as a blade: " + p.getOffhandItem());
                        s.near(0.6 * 0.55, Rows.score(), 1e-6, "of the 0.6 that iron of no Purity gives, the worst warp takes three tenths and a crack half as much");
                        final boolean qualia = ModList.get().isLoaded("qualia");
                        final String saved = p.getOffhandItem().save(s.level.registryAccess()).toString();
                        s.check(!qualia || saved.contains("\"anneal:temper\":3"), "the blade does not carry bronze: " + saved);
                        s.ok(qualia ? "" : "Qualia is not here, so its Temper was not looked for");
                    });
                });
            });
        });
    }

    /** A blade lifted off at a temper colour: its metal's Purity, its warp, and the Forging the shipped numbers give it. */
    private record Lifted(int purity, double warp, double forging) { }

    /** A perfect blade is as good as its metal lets it be, and a warped one has lost its share of that. */
    private static void best(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        Rows.nothingMade();
        final ItemStack last = AnnealItems.piece(new PieceState(Rows.BLADE, new Piece(1100, s.level.getGameTime(), 0, 2, false, Rows.shaping().blows() - 1, 0, Piece.UNTOLD, Quenched.NEVER)));
        last.set(AnnealItems.PURITY.get(), 80);
        s.anvil().lay(last);
        AnnealData.tried(QuenchRows::unquenched, () -> s.anvil().strike(p));
        s.check(s.anvil().held().is(Rows.work().result().item()), "the last blow of a work without a quench did not finish it: " + s.anvil().held());
        s.near(0.8, Rows.score(), 1e-6, "finished by its last blow, with a Purity of 80");
        lifts(s, p, List.of(new Lifted(0, 0, 0.6), new Lifted(80, 0, 0.8), new Lifted(80, 1, 0.56)));
    }

    /** The loaded definitions with the shipped blade as a work that needs no quench. */
    private static Definitions<Item> unquenched(final Definitions<Item> d) {
        final WorkFile<Item> w = d.works().get(Rows.BLADE);
        final Shaping h = w.shaping();
        final Map<ResourceLocation, WorkFile<Item>> works = new TreeMap<>(d.works());
        works.put(Rows.BLADE, new WorkFile<>(w.metal(), w.blank(), w.look(), w.result(),
                new Shaping(h.blows(), h.chill(), h.burn(), h.crack(), h.forging(), Optional.empty()), w.burntLeaves(), w.brokenLeaves()));
        return new Definitions<>(d.metals(), works, d.fires(), d.baths(), d.bloomeries(), d.charges(), d.fuels());
    }

    private static void lifts(final Scene s, final FakePlayer p, final List<Lifted> left) {
        final boolean qualia = ModList.get().isLoaded("qualia");
        if (left.isEmpty()) {
            s.ok(qualia ? "" : "Qualia is not here, so the Forging on the blade was not looked for");
            return;
        }
        final Lifted is = left.getFirst();
        Rows.nothingMade();
        final ItemStack hard = quenched(s, 240, 0, new Quenched(is.warp(), 1, 240));
        hard.set(AnnealItems.PURITY.get(), is.purity());
        s.anvil().lay(hard);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        s.later(8, () -> {
            s.use(p, s.anvilPos(), Direction.UP);
            s.near(is.forging(), Rows.score(), 1e-6, "forged with a Purity of " + is.purity() + " and a warp of " + is.warp());
            final String saved = p.getOffhandItem().save(s.level.registryAccess()).toString();
            s.check(!qualia || saved.contains("\"anneal:forging\":" + Math.round(is.forging() * 100)), "the blade does not carry its Forging: " + saved);
            lifts(s, p, left.subList(1, left.size()));
        });
    }

    /** Past blue the hardness is gone: nothing is made of it, a pull does not throw it into the fire, and it wants the quench again. */
    private static void temperGone(final Scene s) {
        final HearthEntity hearth = s.hearth();
        final FakePlayer p = s.smith("anneal_a");
        Rows.nothingMade();
        hearth.lay(quenched(s, 300, 1, new Quenched(0.2, 1, 300)));
        s.check(Rows.reading(s, hearth).tempered(), "at 300 degrees it is blue: " + Scene.at(hearth));
        s.until(80, () -> !Rows.reading(s, hearth).now().quenched().hard(), "the hardness to go", () -> {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            final double at = Rows.reading(s, hearth).now().degrees();
            s.later(20, () -> {
                s.near(900 + (at - 900) * Math.exp(-20 / 850.0), Rows.reading(s, hearth).now().degrees(), 1e-6, "soft again it lies where it lay");
                s.use(p, s.hearthPos(), Direction.UP);
                final Piece now = p.getOffhandItem().get(AnnealItems.PIECE_STATE.get()).piece();
                s.check(!Rows.somethingMade() && now.quenched().equals(new Quenched(0.2, 0, 0)) && now.cracks() == 1 && now.blows() == Rows.shaping().blows(), "it is not as it was, soft: " + now);
                s.ok("");
            });
        });
    }
}
