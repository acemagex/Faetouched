package dev.acemagex.nock.test;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.Worker;
import dev.acemagex.nock.arrow.ArrowPicks;
import dev.acemagex.nock.arrow.Arrows;
import dev.acemagex.nock.arrow.Fittings;
import dev.acemagex.nock.arrow.FlyingArrow;
import dev.acemagex.nock.arrow.Made;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Flight;
import dev.acemagex.nock.rules.Truing.Off;
import dev.acemagex.nock.rules.Truing.Part;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.Recordings;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.api.StintReplay;
import dev.acemagex.stint.api.StintStart;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The server rows of the arrows: made at a table by stand-in players, and shot. Under Heddle's test switch only. */
final class ArrowRows {

    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("heddle", "block");

    private ArrowRows() {
    }

    static void addTo(final Map<String, Consumer<Scene>> rows) {
        rows.put("fletches", ArrowRows::fletches);
        rows.put("fletch-late", ArrowRows::late);
        rows.put("fletch-goes-on", ArrowRows::goesOn);
        rows.put("fletch-guards", ArrowRows::guards);
        rows.put("fletch-again", ArrowRows::again);
        rows.put("arrow-flies", ArrowRows::flies);
        rows.put("arrow-lasts", ArrowRows::lasts);
        rows.put("arrow-dispensed", ArrowRows::dispensed);
    }

    // ---- a table and hands ------------------------------------------------------------------------------------------

    /** A fletching table in place of the stick, and nothing over it. */
    private static void table(final Scene s) {
        s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
        s.level.setBlock(s.at, Blocks.FLETCHING_TABLE.defaultBlockState(), 3);
    }

    /** A stand-in with two of each part. */
    private static FakePlayer fletcher(final Scene s, final String name) {
        final FakePlayer p = s.bowyer(name);
        p.getInventory().clearContent();
        for (final Item part : List.of(Items.FLINT, Items.STICK, Items.FEATHER)) p.getInventory().add(new ItemStack(part, 2));
        return p;
    }

    private static StintStart touch(final Scene s, final FakePlayer p) {
        return StintApi.stints().touch(p, new Touched.Block(s.at, Direction.UP, Vec3.upFromBottomCenterOf(s.at, 1)));
    }

    private static Optional<RecordView> record(final Scene s) {
        return StintApi.records(s.level.getServer()).at(s.level.dimension(), s.at);
    }

    /** Sets the arrow this player works on, so that a row needs no luck. */
    private static void stand(final Scene s, final FakePlayer p, final Truing arrow) {
        s.check(record(s).isPresent(), "a sheaf is begun");
        final ActResult set = StintApi.stints().act(p, record(s).get().identity(), "true", new TrueStep.Act.Stand(arrow));
        s.check(set instanceof ActResult.Taken, "the arrow can be set: " + set);
    }

    /** A stand-in is never ticked by the server, and Heddle asks at a player's tick whether they have gone too far. */
    private static boolean left(final Scene s, final FakePlayer p) {
        for (int i = 0; i < 20; i++) {
            p.tickCount++;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
        }
        return record(s).map(r -> r.holders().isEmpty()).orElse(false);
    }

    /** What Heddle hands over once it has checked a client's pick. */
    private static void tap(final Scene s, final FakePlayer p, final Part part) {
        final PickSample sample = PickSample.hit(new Anchor.Face(s.at, Direction.UP, 0.5F, 0.5F), Direction.UP, 0, 0);
        new ArrowPicks().picked(new PickEvent(p, new PickReport(ArrowPicks.SCENE, TargetIdentity.of(KIND, s.level.dimension(), new TargetId.AtBlock(s.at)), part.key(), PickButton.ATTACK, PickPhase.CLICK, 1, List.of(sample))));
    }

    private static int count(final FakePlayer p, final Item item) {
        return p.getInventory().items.stream().filter(i -> i.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static Made made(final Item head, final Item wood, final Item feathers, final int crooked) {
        return new Made(BuiltInRegistries.ITEM.getKey(head), BuiltInRegistries.ITEM.getKey(wood), BuiltInRegistries.ITEM.getKey(feathers), crooked);
    }

    private static ItemStack arrows(final Made made, final int count) {
        final ItemStack out = new ItemStack(Arrows.ARROW.get(), count);
        out.set(Arrows.MADE.get(), made);
        return out;
    }

    private static Made carried(final FakePlayer p) {
        return p.getInventory().items.stream().filter(i -> i.is(Arrows.ARROW)).findFirst().map(i -> i.get(Arrows.MADE.get())).orElse(null);
    }

    /**
     * Taps a part once this player sees it stand highest ({@code high}) or lowest, then goes on. The row keeps its own copy of the arrow by the rule,
     * as an eye would read it off the picture.
     */
    private static void tapWhen(final Scene s, final FakePlayer p, final Truing arrow, final Part part, final boolean high, final Consumer<Truing> then) {
        final double angle = Truing.angle(s.level.getGameTime() - p.connection.latency() / 50, 0);
        final double height = arrow.off(part).height(angle) * (high ? 1 : -1);
        if (height < arrow.off(part).size() * 0.98) {
            s.later(1, () -> tapWhen(s, p, arrow, part, high, then));
            return;
        }
        tap(s, p, part);
        then.accept(arrow.tapped(part, angle));
    }

    /** Taps on until the arrow is done: each part at the top of its swing, or always at the bottom. */
    private static void toTheEnd(final Scene s, final FakePlayer p, final Truing arrow, final boolean high, final Runnable then) {
        for (final Part part : Part.values()) {
            if (arrow.over() || arrow.off(part).isTrue()) continue;
            tapWhen(s, p, arrow, part, high, next -> s.later(1, () -> toTheEnd(s, p, next, high, then)));
            return;
        }
        then.run();
    }

    // ---- making -----------------------------------------------------------------------------------------------------

    /** Tapped at the top of each swing a sheaf comes out true and of what was put in; tapped at the bottom it comes out crooked. */
    private static void fletches(final Scene s) {
        table(s);
        final FakePlayer p = fletcher(s, "nock-fletches");
        final StintStart start = touch(s, p);
        s.check(start instanceof StintStart.Begun, "a touch begins a sheaf: " + start);
        s.check(count(p, Items.FLINT) == 1 && count(p, Items.STICK) == 1 && count(p, Items.FEATHER) == 1, "one of each part is taken: " + p.getInventory().items.subList(0, 4));
        final Truing glued = new Truing(List.of(new Off(3, 0), new Off(0, -2), new Off(-1, 0)), 0);
        stand(s, p, glued);
        toTheEnd(s, p, glued, true, () -> {
            s.check(record(s).isEmpty(), "the sheaf is done after six taps");
            s.check(count(p, Arrows.ARROW.get()) == 4, "four arrows: " + count(p, Arrows.ARROW.get()));
            s.check(made(Items.FLINT, Items.STICK, Items.FEATHER, Flight.TRUE).equals(carried(p)), "true, and of what was put in: " + carried(p));
            s.check(s.level.getBlockState(s.at).is(Blocks.FLETCHING_TABLE), "the table stays");
            s.check(count(p, Items.FLINT) == 1, "and takes no more");
            p.getInventory().items.stream().filter(i -> i.is(Items.FEATHER)).forEach(i -> i.setCount(0));
            touch(s, p);
            s.check(count(p, Items.FLINT) == 1 && record(s).map(r -> r.inputs().isEmpty()).orElse(true), "with no feather no sheaf begins");
            careless(s, p);
        });
    }

    /** With all three the next touch begins it. */
    private static void careless(final Scene s, final FakePlayer p) {
        p.getInventory().clearContent();
        for (final Item part : List.of(Items.FLINT, Items.STICK, Items.FEATHER)) p.getInventory().add(new ItemStack(part, 2));
        touch(s, p);
        final Truing glued = new Truing(List.of(new Off(2, 0), new Off(2, 0), new Off(2, 0)), 0);
        stand(s, p, glued);
        toTheEnd(s, p, glued, false, () -> {
            s.check(record(s).isEmpty(), "the glue is set after twelve taps");
            s.check(made(Items.FLINT, Items.STICK, Items.FEATHER, Flight.CROOKED).equals(carried(p)), "crooked: " + carried(p));
            s.ok("");
        });
    }

    /** Whoever sees the arrow late, and is heard late, makes it as true: a tap counts at the turn they saw. */
    private static void late(final Scene s) {
        table(s);
        final FakePlayer p = fletcher(s, "nock-fletch-late");
        s.late(p, 400);
        touch(s, p);
        final Truing glued = new Truing(List.of(new Off(3, 0), Off.NONE, Off.NONE), 0);
        stand(s, p, glued);
        toTheEnd(s, p, glued, true, () -> {
            s.check(record(s).isEmpty(), "the sheaf is done after three taps, each a quarter turn late by the server's clock");
            s.check(made(Items.FLINT, Items.STICK, Items.FEATHER, Flight.TRUE).equals(carried(p)), "and true: " + carried(p));
            s.ok("");
        });
    }

    /** One who leaves leaves the arrow as it is; the first tap of another goes on with it. A table broken under it drops the parts. */
    private static void goesOn(final Scene s) {
        table(s);
        final FakePlayer p = fletcher(s, "nock-goes-on");
        final FakePlayer other = s.bowyer("nock-goes-on-other");
        other.getInventory().clearContent();
        touch(s, p);
        final Truing glued = new Truing(List.of(new Off(2, 0), Off.NONE, Off.NONE), 0);
        stand(s, p, glued);
        tapWhen(s, p, glued, Part.HEAD, true, once -> {
            tap(s, other, Part.HEAD);
            s.check(record(s).isPresent(), "nobody else has a hand on it meanwhile");
            p.moveTo(s.at.getX() + 60, s.at.getY(), s.at.getZ());
            s.until(20, () -> left(s, p), "the one who left to be gone from it", () ->
                    tapWhen(s, other, once, Part.HEAD, true, done -> s.later(1, () -> {
                        s.check(done.isTrue() && record(s).isEmpty(), "one more tap makes it true, as it was left: " + done);
                        s.check(count(other, Arrows.ARROW.get()) == 4 && carried(other).crooked() == Flight.TRUE, "whoever finishes it has the arrows: " + carried(other));
                        s.check(count(p, Arrows.ARROW.get()) == 0, "and nobody else");
                        broken(s);
                    })));
        });
    }

    private static void broken(final Scene s) {
        final FakePlayer p = fletcher(s, "nock-table-broken");
        touch(s, p);
        s.check(record(s).isPresent() && count(p, Items.FLINT) == 1, "another sheaf is begun");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_AXE));
        s.check(p.gameMode.destroyBlock(s.at), "a player may break their table");
        s.until(20, () -> record(s).isEmpty(), "the sheaf to end with its table", () -> s.later(2, () -> {
            final String lie = s.dropped(Items.FLINT) + ", " + s.dropped(Items.STICK) + ", " + s.dropped(Items.FEATHER);
            s.check(lie.equals("1, 1, 1"), "one of each part lies there: " + lie);
            swapped(s);
        }));
    }

    /** Where a piston or a command took the table away, a tap makes no arrow of what is there now. */
    private static void swapped(final Scene s) {
        table(s);
        final FakePlayer p = fletcher(s, "nock-table-gone");
        touch(s, p);
        final Truing glued = new Truing(List.of(new Off(1, 0), Off.NONE, Off.NONE), 0);
        stand(s, p, glued);
        s.level.setBlock(s.at, Blocks.STONE.defaultBlockState(), 3);
        tapWhen(s, p, glued, Part.HEAD, true, done -> s.later(2, () -> {
            s.check(record(s).isEmpty() && count(p, Arrows.ARROW.get()) == 0, "no arrow is made where the table no longer is: " + count(p, Arrows.ARROW.get()));
            s.check(s.dropped(Items.FLINT) == 2, "and the parts lie there with the others: " + s.dropped(Items.FLINT));
            s.ok("");
        }));
    }

    /** Creative mode, a block over the table, a far hand and adventure mode: nothing is taken and nothing is tapped. */
    private static void guards(final Scene s) {
        table(s);
        final FakePlayer p = fletcher(s, "nock-fletch-guards");
        p.setGameMode(GameType.CREATIVE);
        touch(s, p);
        s.check(count(p, Items.FLINT) == 2, "nothing is taken in creative mode");
        p.setGameMode(GameType.SURVIVAL);
        s.level.setBlock(s.at.above(), Blocks.STONE.defaultBlockState(), 3);
        touch(s, p);
        s.check(count(p, Items.FLINT) == 2, "nor with a block over the table");
        s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
        touch(s, p);
        s.check(count(p, Items.FLINT) == 1, "then a touch begins it: " + record(s).map(RecordView::steps));
        // one pixel off, whichever way it is turned: a tap that counted would show
        final Truing glued = new Truing(List.of(new Off(1, 0), Off.NONE, Off.NONE), 0);
        stand(s, p, glued);
        p.setGameMode(GameType.ADVENTURE);
        tapWhen(s, p, glued, Part.HEAD, true, a -> {
            s.check(record(s).isPresent(), "no tap in adventure mode");
            p.setGameMode(GameType.SURVIVAL);
            p.moveTo(s.at.getX() + 0.5, s.at.getY(), s.at.getZ() + 7.5);
            tapWhen(s, p, glued, Part.HEAD, true, b -> {
                s.check(record(s).isPresent(), "nor from seven blocks off");
                p.moveTo(s.at.getX() + 0.5, s.at.getY(), s.at.getZ() + 2.5);
                tapWhen(s, p, glued, Part.HEAD, true, c -> {
                    s.check(record(s).isEmpty() && count(p, Arrows.ARROW.get()) == 4, "but from before it, and allowed to");
                    s.ok("");
                });
            });
        });
    }

    // ---- made again -------------------------------------------------------------------------------------------------

    private static boolean recording;
    private static StintRecording recorded;
    private static final String TEACHER = "nock-teacher";

    /** How true the arrow over the table is, and the taps it has had: nothing once the sheaf is done. */
    private static Map<String, Double> state(final Scene s) {
        return record(s).map(r -> r.steps().get(0).numbers()).orElse(Map.of());
    }

    /**
     * A sheaf tapped as it comes, by the arrow that luck glued, and then made again by a worker: after each tap its arrow is as the first one was, the
     * taps come at the pace of Nock's own file, and the arrows are the same. The first score would not show another luck, since parts are glued off by whole pixels; the ones after a tap do.
     */
    private static void again(final Scene s) {
        table(s);
        if (!recording) {
            recording = true;
            StintApi.recordings().record(p -> p.getGameProfile().getName().equals(TEACHER), (p, r) -> recorded = r);
        }
        recorded = null;
        final FakePlayer p = fletcher(s, TEACHER);
        s.check(touch(s, p) instanceof StintStart.Begun, "a touch begins a sheaf");
        s.later(1, () -> taught(s, p, 1, new ArrayList<>(List.of(state(s)))));
    }

    private static void taught(final Scene s, final FakePlayer p, final int tick, final List<Map<String, Double>> seen) {
        if (tick % 3 == 0) tap(s, p, Part.values()[tick / 3 % 3]);
        seen.add(state(s));
        if (record(s).isPresent()) {
            s.check(tick < 200, "the glue is set after twelve taps: " + state(s));
            s.later(1, () -> taught(s, p, tick + 1, seen));
            return;
        }
        s.check(recorded != null, "the sheaf was recorded");
        s.check(recorded.ticks() == tick, "it holds " + recorded.ticks() + " ticks, and took " + tick);
        final String used = recorded.used().stream().map(u -> u.count() + " " + u.item()).sorted().toList().toString();
        s.check(used.equals("[1 minecraft:feather, 1 minecraft:flint, 1 minecraft:stick]"), "it says what it used: " + used);
        final Made first = carried(p);
        s.check(first != null, "the arrows are in the pack");
        final Codec<StintRecording> codec = StintApi.recordings().codec();
        final StintRecording kept = codec.encodeStart(NbtOps.INSTANCE, recorded).flatMap(t -> codec.parse(NbtOps.INSTANCE, t)).getOrThrow();
        final Worker w = new Worker(s.level, new GameProfile(UUID.nameUUIDFromBytes("nock-worker".getBytes(StandardCharsets.UTF_8)), "nock-worker"));
        w.moveTo(s.at.getX() + 0.5, s.at.getY(), s.at.getZ() + 2.5, 180, 0);
        final List<Item> parts = List.of(Items.FLINT, Items.STICK, Items.FEATHER);
        for (int i = 0; i < 2; i++) w.getInventory().setItem(9 + i, new ItemStack(parts.get(i), 2));
        final UUID id = UUID.randomUUID();
        final Recordings.Begun lacking = StintApi.recordings().begin(w, id, kept, s.at);
        s.check(lacking.replay().isEmpty() && record(s).isEmpty() && count(w, Items.FLINT) == 2 && count(w, Items.STICK) == 2, "with no feather nothing begins and nothing is taken: " + lacking.why());
        w.getInventory().setItem(11, new ItemStack(Items.FEATHER, 2));
        final Recordings.Begun b = StintApi.recordings().begin(w, id, kept, s.at);
        s.check(b.replay().isPresent(), "the worker begins: " + b.why());
        playedAgain(s, w, first, b.replay().orElseThrow(), new ArrayList<>(), seen);
    }

    private static void playedAgain(final Scene s, final Worker w, final Made first, final StintReplay replay, final List<Map<String, Double>> seen, final List<Map<String, Double>> taught) {
        replay.tick();
        seen.add(state(s));
        if (!replay.over()) {
            s.later(1, () -> playedAgain(s, w, first, replay, seen, taught));
            return;
        }
        s.check(replay.stopped().isEmpty() && changes(seen).equals(changes(taught)), "after each tap its arrow is as the first one was: " + replay.stopped() + ", " + changes(seen) + ", " + changes(taught));
        s.check(seen.size() - 1 == 12 * recorded.size(), recorded.size() + " taps, each after 12 ticks: " + (seen.size() - 1));
        s.check(count(w, Arrows.ARROW.get()) == 4 && first.equals(carried(w)), "four of the same arrows: " + carried(w) + ", " + first);
        s.check(count(w, Items.FLINT) == 1 && count(w, Items.STICK) == 1 && count(w, Items.FEATHER) == 1, "one of each part is used");
        w.dismiss();
        s.ok("in " + (seen.size() - 1) + " ticks, by hand " + (taught.size() - 1) + ", " + first);
    }

    /** What was seen, without the ticks in which nothing changed. */
    private static List<Map<String, Double>> changes(final List<Map<String, Double>> seen) {
        final List<Map<String, Double>> out = new ArrayList<>();
        for (final Map<String, Double> s : seen) if (out.isEmpty() || !out.get(out.size() - 1).equals(s)) out.add(s);
        return out;
    }

    // ---- shooting ---------------------------------------------------------------------------------------------------

    /** Forty arrows of each kind from the same bow: what they hit with, how fast they leave and how far they stray. */
    private static void flies(final Scene s) {
        final FakePlayer p = s.bowyer("nock-arrow-flies");
        final ItemStack bow = new ItemStack(NockItems.LONGBOW.get());
        final Volley game = Volley.of(s, p, bow.copy(), 20);
        final Volley plain = Volley.of(s, p, bow.copy(), 20, new ItemStack(Arrows.ARROW.get(), 64));
        s.check(Math.abs(plain.speed() - game.speed()) < 0.02 && plain.stray() < game.stray() * 1.6 && plain.stray() > game.stray() * 0.6, "one that nobody made flies as the game's: " + plain + ", " + game);
        final Made fine = made(Items.IRON_INGOT, Items.BIRCH_PLANKS, Items.PHANTOM_MEMBRANE, Flight.TRUE);
        final Made poor = made(Items.FLINT, Items.DARK_OAK_PLANKS, Items.PAPER, Flight.CROOKED);
        final Volley good = Volley.of(s, p, bow.copy(), 20, arrows(fine, 64));
        final Volley bad = Volley.of(s, p, bow.copy(), 20, arrows(poor, 64));
        final double light = Fittings.wood(fine.wood()).speed();
        final double heavy = Fittings.wood(poor.wood()).speed();
        s.check(light > 1 && heavy < 1, "the shipped woods differ: " + light + ", " + heavy);
        s.check(Math.abs(good.speed() - game.speed() * light) < 0.05 && Math.abs(bad.speed() - game.speed() * heavy) < 0.2, "the wood sets the speed: " + good + ", " + bad);
        s.check(good.stray() < game.stray() * 0.8 && bad.stray() > game.stray() * 2, "feathers and making set how far it strays: " + good + ", " + game + ", " + bad);
        final double iron = damage(s, p, bow, fine);
        final double flint = damage(s, p, bow, poor);
        s.check(iron == Fittings.head(fine.head()).damage() && flint == Fittings.head(poor.head()).damage() && iron > flint, "the head sets what it hits with: " + iron + ", " + flint);
        final Made gone = new Made(ResourceLocation.fromNamespaceAndPath("nock", "no_such_item"), fine.wood(), fine.feathers(), Flight.TRUE);
        s.check(damage(s, p, bow, gone) == 2, "a head that is no longer in the game hits as a plain one");
        final Flight unknown = Fittings.flight(arrows(made(Items.DIRT, Items.DIRT, Items.DIRT, Flight.TRUE), 1));
        s.check(unknown.equals(new Flight(2, 1, 1, 0.9)), "parts that no map names do as the game's own: " + unknown);
        s.ok(good + ", " + bad);
    }

    private static double damage(final Scene s, final FakePlayer p, final ItemStack bow, final Made made) {
        final AbstractArrow arrow = Arrows.ARROW.get().createArrow(s.level, arrows(made, 1), p, bow);
        return arrow.getBaseDamage();
    }

    /** Shot at a wall, as many stay whole as their wood says, and those can be picked up again; of those shot in creative mode all do. */
    private static void lasts(final Scene s) {
        for (final BlockPos b : BlockPos.betweenClosed(s.at.offset(-5, 0, -5), s.at.offset(5, 4, -5))) s.level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        final Made made = made(Items.FLINT, Items.STICK, Items.FEATHER, Flight.TRUE);
        final List<FlyingArrow> all = new ArrayList<>();
        for (int k = 0; k < 40; k++) all.add(shot(s, made, k, AbstractArrow.Pickup.ALLOWED));
        // one that is sure to break, at a button beside the others
        final BlockPos button = s.at.offset(5, 2, -4);
        s.level.setBlock(button, Blocks.OAK_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH), 3);
        final FlyingArrow doomed = (FlyingArrow) Arrows.ARROW.get().asProjectile(s.level, Vec3.atCenterOf(button).add(0, 0, 2), arrows(made, 1), Direction.NORTH);
        doomed.setUUID(new UUID(UUID.randomUUID().getMostSignificantBits(), 0xFFFF));
        doomed.pickup = AbstractArrow.Pickup.ALLOWED;
        doomed.shoot(0, 0, -1, 1.5F, 0);
        s.level.addFreshEntity(doomed);
        final List<FlyingArrow> creative = new ArrayList<>();
        for (int k = 0; k < 40; k++) creative.add(shot(s, made, k, AbstractArrow.Pickup.CREATIVE_ONLY));
        // the button stays in for 30 ticks: time enough for the rest, once this one is there
        s.until(100, doomed::isRemoved, "the arrow that is sure to break", () -> {
            s.check(s.level.getBlockState(button).getValue(ButtonBlock.POWERED), "one that breaks presses the button it hit first: " + s.level.getBlockState(button));
            s.later(40, () -> landed(s, made, all, creative));
        });
    }

    /** What is left of forty arrows of each kind, well after they hit. */
    private static void landed(final Scene s, final Made made, final List<FlyingArrow> all, final List<FlyingArrow> creative) {
        final Flight flight = Fittings.flight(arrows(made, 1));
        int whole = 0;
        for (final FlyingArrow a : all) {
            s.check(a.isRemoved() == flight.breaks(a.getUUID().getLeastSignificantBits()), "each breaks if its own ID says so: " + a);
            if (!a.isRemoved()) whole++;
        }
        s.check(whole > 5 && whole < 35, "of forty with a wood that lasts " + flight.lasts() + ", " + whole + " are whole");
        s.check(creative.stream().noneMatch(FlyingArrow::isRemoved), "those shot in creative mode are left as they are");
        final FakePlayer p = s.bowyer("nock-arrow-lasts");
        p.getInventory().clearContent();
        final FlyingArrow one = all.stream().filter(a -> !a.isRemoved()).findFirst().orElseThrow();
        final FlyingArrow again = Arrows.FLYING.get().create(s.level);
        again.load(one.saveWithoutId(new CompoundTag()));
        s.check(made.equals(again.getPickupItemStackOrigin().get(Arrows.MADE.get())) && again.getBaseDamage() == one.getBaseDamage() && again.pickup == one.pickup,
                "saved and read back it is the same: " + again.getPickupItemStackOrigin());
        one.playerTouch(p);
        s.check(made.equals(carried(p)) && count(p, Arrows.ARROW.get()) == 1, "it comes back as it was: " + p.getInventory().items.getFirst());
        final int stay = whole;
        all.forEach(FlyingArrow::discard);
        creative.forEach(FlyingArrow::discard);
        s.ok(stay + " of 40 whole");
    }

    private static FlyingArrow shot(final Scene s, final Made made, final int k, final AbstractArrow.Pickup pickup) {
        final Position from = new Vec3(s.at.getX() - 3.5 + k % 8, s.at.getY() + 1.5 + k / 8 * 0.4, s.at.getZ() - 1.5);
        final FlyingArrow arrow = (FlyingArrow) Arrows.ARROW.get().asProjectile(s.level, from, arrows(made, 1), Direction.NORTH);
        arrow.pickup = pickup;
        arrow.shoot(0, 0, -1, 1.5F, 0);
        s.level.addFreshEntity(arrow);
        return arrow;
    }

    /** A dispenser that is powered sends the arrow in it, made as it is. */
    private static void dispensed(final Scene s) {
        s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
        s.level.setBlock(s.at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH), 3);
        final Made made = made(Items.IRON_INGOT, Items.BIRCH_PLANKS, Items.PHANTOM_MEMBRANE, 1);
        if (s.level.getBlockEntity(s.at) instanceof DispenserBlockEntity box) box.setItem(0, arrows(made, 3));
        s.level.setBlock(s.at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        final AABB near = new AABB(s.at).inflate(8);
        s.until(20, () -> !s.level.getEntitiesOfClass(FlyingArrow.class, near).isEmpty(), "an arrow", () -> {
            final FlyingArrow arrow = s.level.getEntitiesOfClass(FlyingArrow.class, near).getFirst();
            s.check(made.equals(arrow.getPickupItemStackOrigin().get(Arrows.MADE.get())), "made as it was: " + arrow.getPickupItemStackOrigin());
            s.check(arrow.pickup == AbstractArrow.Pickup.ALLOWED && arrow.getBaseDamage() == Fittings.head(made.head()).damage(), "and with its own head: " + arrow.getBaseDamage());
            arrow.discard();
            s.ok("");
        });
    }
}
