package dev.acemagex.anneal.test;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.TurnPlate;
import dev.acemagex.anneal.strike.PlatePicks;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** A plate on the anvil, struck and turned by the messages a client sends. Its work is in the folder {@code anneal_test/} of the jar: six marks, twelve blows. */
final class PlateRows {

    private static final ResourceLocation WORK = ResourceLocation.fromNamespaceAndPath("anneal_test", "knee");
    private static final double HOT = 1080;
    private static final int BLOWS = 12;

    private PlateRows() {
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("plate", PlateRows::plate);
        rows.put("plate-dent", PlateRows::dent);
        rows.put("plate-cold", PlateRows::cold);
        rows.put("plate-lifted", PlateRows::lifted);
    }

    private static Plate work() {
        return AnnealData.server().works().get(WORK).plate().orElseThrow();
    }

    private static ItemStack piece(final Scene s, final double degrees) {
        return AnnealItems.piece(new PieceState(WORK, new Piece(degrees, s.level.getGameTime(), 0, 0, true, 0, 0, Piece.UNTOLD, Quenched.NEVER)));
    }

    private static MarkState marks(final AnvilEntity anvil) {
        return anvil.held().get(AnnealItems.PIECE_STATE.get()).marks();
    }

    /** A click on the sheet where it is bent to by now, {@code k} a mark or a dent as the plan counts them. */
    private static void hit(final FakePlayer p, final AnvilEntity anvil, final int k) {
        click(p, anvil, work().plan().place(marks(anvil), k));
    }

    private static void click(final FakePlayer p, final AnvilEntity anvil, final Vec3 onSheet) {
        final Vec3 world = anvil.rest(work()).add(onSheet.yRot((float) Math.toRadians(anvil.heading(anvil.turn()))));
        final PickSample sample = new PickSample(Optional.of(new Anchor.ZonePoint(PlatePicks.inScene(anvil.getBlockPos(), world), Direction.UP)), Direction.UP, 0, 0, List.of());
        new PlatePicks().picked(new PickEvent(p, new PickReport(PlatePicks.ID, PlatePicks.target(p.level().dimension(), anvil.getBlockPos()), PlatePicks.VOLUME, PickButton.ATTACK, PickPhase.CLICK, 0, List.of(sample))));
    }

    private static int due(final AnvilEntity anvil) {
        return work().plan().due(marks(anvil)).orElseThrow();
    }

    private static int blows(final AnvilEntity anvil) {
        return Rows.stored(anvil).blows();
    }

    /** Good blows one after another, each on the mark that is due, and then on. */
    private static void good(final Scene s, final FakePlayer p, final int n, final Runnable then) {
        if (n == 0) {
            then.run();
            return;
        }
        s.later(6, () -> {
            final AnvilEntity anvil = s.anvil();
            final int was = blows(anvil);
            hit(p, anvil, due(anvil));
            final boolean gone = !anvil.held().is(AnnealItems.PIECE.get());
            s.check(gone ? n == 1 : blows(anvil) == was + 1, n + " blows from the end, one on its mark did not count: " + Scene.at(anvil));
            good(s, p, n - 1, then);
        });
    }

    /** Struck in its order it is finished with the last blow; the anvil itself, a mark out of turn and nothing in the hand do nothing. Half way it is turned. */
    private static void plate(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT));
        s.attack(p, s.anvilPos());
        s.check(blows(anvil) == 0 && !s.visited(s.anvilPos()), "a blow on the anvil itself counted");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        hit(p, anvil, 0);
        s.check(blows(anvil) == 0, "a bare hand struck it");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
        s.later(6, () -> {
            final MarkPlan.Area seen = area(p, anvil, 0);
            click(p, anvil, seen.middle().add(seen.along().scale(0.9)));
            s.check(seen.longer() > 1.3 && blows(anvil) == 1, "a blow that looks as if it is on the mark missed it: " + seen + ", " + Scene.at(anvil));
        });
        s.later(6, () -> good(s, p, 3, () -> s.later(6, () -> {
            final double was = Rows.stored(anvil).degrees();
            hit(p, anvil, 4);
            s.check(blows(anvil) == 4 && marks(anvil).dents().isEmpty(), "a mark out of turn took the blow: " + Scene.at(anvil));
            s.check(Rows.stored(anvil).degrees() < was, "and it cost no heat");
            new TurnPlate(s.anvilPos(), 135, false).taken(p);
            s.check(anvil.turn() == 135, "it was not turned: " + anvil.turn());
            new TurnPlate(s.anvilPos(), Float.NaN, false).taken(p);
            p.moveTo(p.getX() + 30, p.getY(), p.getZ());
            new TurnPlate(s.anvilPos(), 10, false).taken(p);
            final double warm = Rows.stored(anvil).degrees();
            hit(p, anvil, due(anvil));
            s.check(blows(anvil) == 4 && Rows.stored(anvil).degrees() == warm, "struck from 30 blocks away: " + Scene.at(anvil));
            p.moveTo(p.getX() - 30, p.getY(), p.getZ());
            s.check(anvil.turn() == 135, "a message from afar or with no number turned it");
            good(s, p, BLOWS - 4, () -> {
                s.check(anvil.held().is(Items.BUCKET), "the last blow did not finish it: " + Scene.at(anvil));
                s.check(!s.visited(s.anvilPos()), "the visit outlived the plate");
                s.ok("");
            });
        })));
    }

    /** What counts as on a mark for this smith, where they stand. */
    private static MarkPlan.Area area(final FakePlayer p, final AnvilEntity anvil, final int k) {
        return work().plan().area(marks(anvil), k, anvil.onPlate(work(), p.getEyePosition(), anvil.turn()));
    }

    /** A place near the edge that this smith sees on no mark. */
    private static Vec3 beside(final FakePlayer p, final AnvilEntity anvil) {
        for (int i = 0; i < 72; i++) {
            final double a = Math.toRadians(5 * i);
            final Vec3 at = work().plan().bent(marks(anvil), 0.225 * Math.cos(a), 0.25 * Math.sin(a));
            if (IntStream.range(0, work().plan().marks().size()).noneMatch(k -> area(p, anvil, k).has(at))) return at;
        }
        throw new IllegalStateException("the marks cover the whole edge");
    }

    /** A blow beside every mark leaves a dent, which wants a blow of its own once the marks are done. */
    private static void dent(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT));
        good(s, p, 3, () -> s.later(6, () -> {
            click(p, anvil, beside(p, anvil));
            s.check(blows(anvil) == 3 && marks(anvil).dents().size() == 1, "no dent: " + marks(anvil));
            good(s, p, BLOWS - 3, () -> {
                s.check(anvil.held().is(AnnealItems.PIECE.get()) && due(anvil) == work().plan().marks().size(), "the dent was forgotten: " + Scene.at(anvil));
                s.later(6, () -> {
                    hit(p, anvil, due(anvil));
                    s.check(anvil.held().is(Items.BUCKET), "raising the dent did not finish it: " + Scene.at(anvil));
                    s.ok("");
                });
            });
        }));
    }

    /** Too cold to work it cracks as a bar does, and its marks stay as they were. */
    private static void cold(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, 400));
        hit(p, anvil, 0);
        s.check(Rows.stored(anvil).cracks() == 1 && marks(anvil).equals(MarkState.START), "one cold blow: " + Scene.at(anvil) + " " + marks(anvil));
        s.ok("");
    }

    /** Lifted by a short press half way, its marks go with it: into the hand, through a save, and on to the anvil again, where it lies square. */
    private static void lifted(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOT));
        good(s, p, 5, () -> s.later(6, () -> {
            final MarkState was = marks(anvil);
            new TurnPlate(s.anvilPos(), -60, false).taken(p);
            new TurnPlate(s.anvilPos(), 0, true).taken(p);
            final ItemStack held = p.getOffhandItem();
            s.check(anvil.held().isEmpty() && held.is(AnnealItems.PIECE.get()), "it was not lifted: " + Scene.at(anvil));
            s.check(!s.visited(s.anvilPos()), "its smith's visit went on");
            final ItemStack read = ItemStack.parse(s.level.registryAccess(), held.save(s.level.registryAccess())).orElseThrow();
            s.check(read.get(AnnealItems.PIECE_STATE.get()).marks().equals(was), "its marks were not saved: " + was);
            s.check(Reading.inAir(AnnealData.server(), held, s.level.getGameTime()).orElseThrow().now().blows() == 5, "it lost its blows");
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            anvil.lay(read);
            s.check(anvil.turn() == 0 && due(anvil) == 2, "laid again it is not square, or another mark is due: " + anvil.turn() + ", " + marks(anvil));
            s.ok("");
        }));
    }
}
