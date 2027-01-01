package dev.acemagex.stint.golem.test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.Worker;
import dev.acemagex.stint.golem.GolemThings;
import dev.acemagex.stint.golem.Golem;
import dev.acemagex.stint.golem.HearthEntity;
import dev.acemagex.stint.golem.CharmItem;
import dev.acemagex.stint.golem.Craft;
import dev.acemagex.stint.golem.Fares;
import dev.acemagex.stint.golem.Remembered;
import dev.acemagex.stint.golem.Shelf;
import dev.acemagex.stint.golem.Switch;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.test.TestOpen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Golems' server rows ({@code /stint golem test row <name>}, testing/golems.json): a piece made by hand at a table that the test switch brings, and
 * made again by a golem. Test only.
 */
public final class Rows {

    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    /** What each finished stint of a golem's looked like, recorded as a player's would be. */
    private static final Map<UUID, List<StintRecording>> AGAIN = new java.util.HashMap<>();
    private static final net.minecraft.resources.ResourceLocation TABLE = net.minecraft.resources.ResourceLocation.parse("stint:test/golem_table");
    private static boolean listening;

    static {
        ROWS.put("charm", Rows::charm);
        ROWS.put("works", Rows::works);
        ROWS.put("full", Rows::full);
        ROWS.put("cold", Rows::cold);
        ROWS.put("taken-over", Rows::takenOver);
        ROWS.put("goes-on", Rows::goesOn);
        ROWS.put("killed", Rows::killed);
        ROWS.put("stale", Rows::stale);
        ROWS.put("off", Rows::off);
        ROWS.put("moment", Rows::moment);
    }

    private Rows() {
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    public static boolean run(final ServerLevel level, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer()));
            StintApi.recordings().record(p -> p.getGameProfile().getName().equals("Golem"), (p, r) -> AGAIN.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(r));
        }
        final Scene s = new Scene(level, name, List.copyOf(ROWS.keySet()).indexOf(name));
        s.guard(() -> {
            s.begins();
            level.setBlock(table(s), Blocks.HONEYCOMB_BLOCK.defaultBlockState(), 3);
            level.setBlock(chestAt(s), Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(hearthAt(s), GolemThings.HEARTH.get().defaultBlockState(), 3);
            s.later(5, () -> row.accept(s));
        });
        return true;
    }

    // ---- the place ------------------------------------------------------------------------------------------------

    private static BlockPos table(final Scene s) {
        return s.at.north();
    }

    private static BlockPos chestAt(final Scene s) {
        return s.at.east();
    }

    private static BlockPos hearthAt(final Scene s) {
        return s.at.west();
    }

    private static Container chest(final Scene s) {
        return (Container) s.level.getBlockEntity(chestAt(s));
    }

    private static HearthEntity hearth(final Scene s) {
        return (HearthEntity) s.level.getBlockEntity(hearthAt(s));
    }

    private static Optional<RecordView> record(final Scene s) {
        return StintApi.records(s.level.getServer()).at(s.level.dimension(), table(s)).filter(r -> !r.released());
    }

    /** What so many pieces take, in the chest. */
    private static void stock(final Scene s, final int pieces) {
        chest(s).setItem(0, new ItemStack(Items.STICK, 2 * pieces));
        chest(s).setItem(1, new ItemStack(Items.STRING, pieces));
        chest(s).setItem(2, new ItemStack(Items.FLINT, pieces));
    }

    private static void feed(final Scene s, final Worker who, final ItemStack fuel) {
        final int before = fuel.getCount();
        who.setItemInHand(InteractionHand.MAIN_HAND, fuel);
        final BlockPos at = hearthAt(s);
        s.level.getBlockState(at).useItemOn(fuel, s.level, who, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        s.check(fuel.getCount() < before && hearth(s).lit(), "the hearth takes fuel and burns: " + fuel);
        who.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    // ---- a piece by hand ------------------------------------------------------------------------------------------

    private static StintStart touch(final Scene s, final net.minecraft.server.level.ServerPlayer p) {
        return StintApi.stints().touch(p, new Touched.Block(table(s), Direction.NORTH, Vec3.atCenterOf(table(s))));
    }

    /** Draws one line down the table, a point a tick, not quite straight. */
    private static void draw(final Scene s, final Worker p, final String step, final double x, final int stroke, final double y, final Runnable then) {
        final Optional<RecordView> r = record(s);
        s.check(r.isPresent(), "a stint is on the table while " + step + " is drawn");
        StintApi.stints().trace(p, r.get().identity(), step, stroke, new Vec3(table(s).getX() + x + 0.02 * Math.sin(y * 9), table(s).getY() + y, table(s).getZ()));
        if (y <= 0.2) s.later(8, then);
        else s.later(1, () -> draw(s, p, step, x, stroke, y - 0.025, then));
    }

    /** Somebody makes a piece by hand, wearing the charm. */
    private static void teach(final Scene s, final Consumer<Worker> then) {
        final Worker p = s.player("teacher");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(GolemThings.CHARM.get()));
        piece(s, p, () -> then.accept(p));
    }

    private static void piece(final Scene s, final Worker p, final Runnable then) {
        p.getInventory().add(new ItemStack(Items.STICK, 2));
        p.getInventory().add(new ItemStack(Items.STRING));
        p.getInventory().add(new ItemStack(Items.FLINT));
        final StintStart start = touch(s, p);
        s.check(start instanceof StintStart.Begun, "a touch begins a piece: " + start);
        draw(s, p, "first", 0.3, 1, 0.9, () -> draw(s, p, "second", 0.7, 2, 0.9, () -> {
            s.check(record(s).isEmpty(), "two lines make a piece: " + record(s));
            s.check(count(p.getInventory().items, Items.BOW) == 1, "which whoever made it has: " + p.getInventory().items);
            p.getInventory().items.replaceAll(i -> ItemStack.EMPTY);
            then.run();
        }));
    }

    private static Remembered remembered(final Worker p) {
        return p.getOffhandItem().getOrDefault(GolemThings.REMEMBERED, new Remembered(List.of(), 0));
    }

    private static ItemStack blank(final Worker p, final int blanks) {
        final ItemStack held = new ItemStack(GolemThings.BLANK.get(), blanks);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        final ItemStack out = GolemThings.BLANK.get().use(p.level(), p, InteractionHand.MAIN_HAND).getObject();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return out;
    }

    /** A piece by hand, a recording of it, fuel, and a golem with that recording: all as a player does it. */
    private static void golem(final Scene s, final ItemStack fuel, final java.util.function.BiConsumer<Golem, Worker> then) {
        teach(s, p -> {
            final ItemStack rec = blank(p, 1);
            s.check(rec.is(GolemThings.RECORDING), "a blank keeps what the charm remembers: " + rec);
            feed(s, p, fuel);
            then.accept(wake(s, p, rec), p);
        });
    }

    private static Golem wake(final Scene s, final Worker p, final ItemStack rec) {
        final ItemStack body = new ItemStack(GolemThings.BODY.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, body);
        final BlockPos floor = s.at.below();
        body.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.upFromBottomCenterOf(floor, 1), Direction.UP, floor, false)));
        final List<Golem> golems = s.level.getEntitiesOfClass(Golem.class, s.area());
        s.check(golems.size() == 1 && body.isEmpty() && golems.get(0).getDirection() == Direction.NORTH, "a body by a burning hearth wakes, and looks at the table: " + golems);
        p.setItemInHand(InteractionHand.MAIN_HAND, rec);
        golems.get(0).interact(p, InteractionHand.MAIN_HAND);
        s.check(golems.get(0).work().craft() != null && p.getMainHandItem().is(GolemThings.RECORDING), "it learns what the recording holds, which stays in the hand");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return golems.get(0);
    }

    // ---- looking --------------------------------------------------------------------------------------------------

    private static int count(final Iterable<ItemStack> in, final Item what) {
        int n = 0;
        for (final ItemStack i : in) if (i.is(what)) n += i.getCount();
        return n;
    }

    private static int inChest(final Scene s, final Item what) {
        final Container c = chest(s);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(what)) n += c.getItem(i).getCount();
        return n;
    }

    private static int onGround(final Scene s, final Item what) {
        return count(s.level.getEntitiesOfClass(ItemEntity.class, s.area()).stream().map(ItemEntity::getItem).toList(), what);
    }

    /** All there is of something: in the chest, in the golem's hands, in the stint, on the ground. */
    private static int all(final Scene s, final Golem g, final Item what) {
        return inChest(s, what) + count(g.work().hands(), what) + record(s).map(r -> count(r.inputs(), what)).orElse(0) + onGround(s, what);
    }

    /** At the end of every tick each piece's worth is there once: as its parts, or as the piece. */
    private static void nothingLostOrDoubled(final Scene s, final Golem g, final int pieces) {
        final int done = all(s, g, Items.BOW);
        final int sticks = all(s, g, Items.STICK), string = all(s, g, Items.STRING), flint = all(s, g, Items.FLINT);
        s.check(sticks + 2 * done == 2 * pieces && string + done == pieces && flint + done == pieces,
                "nothing is lost or doubled: " + done + " made, and " + sticks + " sticks, " + string + " string, " + flint + " flint of " + pieces + " pieces; " + says(g));
    }

    private static String says(final Golem g) {
        return g.says().getContents() instanceof TranslatableContents t ? t.getKey().replace("stint.golem.", "") + List.of(t.getArgs()) : g.says().getString();
    }

    /** In words for operators, and by its stance for everybody. */
    private static boolean says(final Golem g, final String word) {
        return says(g).startsWith(word + "[") && g.stance() == Fares.valueOf(word.toUpperCase(java.util.Locale.ROOT)).stance();
    }

    private static void untilSays(final Scene s, final Golem g, final int ticks, final String word, final Runnable then) {
        s.until(ticks, () -> says(g, word), () -> "it to say " + word + ", not " + says(g) + ", standing as one who " + g.stance(), then);
    }

    /** Half-way: the first line is drawn, and the flint for the second is still in its hands. */
    private static void untilHalf(final Scene s, final Golem g, final Runnable then) {
        s.until(200, () -> g.work().played() >= 10, () -> "ten acts, not " + g.work().played() + "; it says " + says(g), () -> {
            s.check(count(g.work().hands(), Items.FLINT) == 1 && record(s).map(r -> count(r.inputs(), Items.STICK)).orElse(0) == 2,
                    "half-way two sticks are in the piece and the flint is in its hands: " + g.work().hands());
            then.run();
        });
    }

    private static UUID worker(final Golem g) {
        return UUID.nameUUIDFromBytes(("stint:golem:" + g.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static List<StintRecording> again(final Golem g) {
        return AGAIN.getOrDefault(worker(g), List.of());
    }

    private static StintRecording read(final Scene s, final Craft craft) {
        return Shelf.of(s.level.getServer()).get(craft.id()).join().orElseThrow();
    }

    // ---- the rows -------------------------------------------------------------------------------------------------

    /** The charm keeps the last ten pieces, one is chosen with it in the hand, recordings are copied freely, and only a file that nobody kept goes. */
    private static void charm(final Scene s) {
        teach(s, p -> {
            s.check(remembered(p).pieces().size() == 1, "the charm remembers the piece");
            final Craft first = remembered(p).choice().orElseThrow();
            piece(s, p, () -> {
                s.check(remembered(p).pieces().size() == 2 && !remembered(p).choice().orElseThrow().id().equals(first.id()), "then the next one, which it shows: " + remembered(p));
                final Craft second = remembered(p).choice().orElseThrow();
                final ItemStack charm = p.getOffhandItem();
                p.setItemInHand(InteractionHand.MAIN_HAND, charm);
                charm.getItem().use(s.level, p, InteractionHand.MAIN_HAND);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.OFF_HAND, charm);
                s.check(remembered(p).choice().orElseThrow().id().equals(first.id()), "used, it turns to the one before");
                final ItemStack kept = blank(p, 1);
                s.check(kept.is(GolemThings.RECORDING) && kept.get(GolemThings.CRAFT).id().equals(first.id()) && remembered(p).pieces().size() == 2, "a blank becomes a recording of that one, and the charm keeps it: " + kept);
                p.setItemInHand(InteractionHand.OFF_HAND, kept);
                final ItemStack copy = blank(p, 1);
                s.check(copy.is(GolemThings.RECORDING) && copy.get(GolemThings.CRAFT).equals(kept.get(GolemThings.CRAFT)) && p.getOffhandItem().is(GolemThings.RECORDING), "beside a recording it becomes a copy: " + copy);
                p.setItemInHand(InteractionHand.OFF_HAND, charm);
                final StintRecording rec = read(s, first);
                for (int i = 0; i < Remembered.MOST; i++) CharmItem.made(p, rec);
                Shelf.settle();
                final Path folder = s.level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/stint/recordings");
                s.check(remembered(p).pieces().size() == Remembered.MOST, "ten pieces and no more: " + remembered(p).pieces().size());
                s.check(Files.exists(folder.resolve(first.id() + ".dat")) && !Files.exists(folder.resolve(second.id() + ".dat")), "of the two that fell out the file of the recorded one stays, and the other's goes");
                p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                s.check(blank(p, 1).is(GolemThings.BLANK), "with no charm a blank stays blank");
                s.ok();
            });
        });
    }

    /** Two pieces as the hand made them, act for act, at the work's own rate, and then it says what is missing. No other stand-in may work. */
    private static void works(final Scene s) {
        final FakePlayer machine = new FakePlayer(s.level, new GameProfile(UUID.nameUUIDFromBytes("golem-machine".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "golem_machine"));
        machine.moveTo(s.at.getX() + 0.5, s.at.getY(), s.at.getZ() + 1.5);
        machine.getInventory().add(new ItemStack(Items.STICK, 2));
        machine.getInventory().add(new ItemStack(Items.STRING));
        if (!dev.acemagex.heddle.api.TestSwitch.on()) {
            touch(s, machine);
            s.check(record(s).isEmpty() && count(machine.getInventory().items, Items.STICK) == 2, "a machine's stand-in begins nothing");
        }
        stock(s, 2);
        golem(s, new ItemStack(Items.COAL), (g, p) -> {
            final StintRecording taught = read(s, g.work().craft());
            s.always(() -> nothingLostOrDoubled(s, g, 2));
            untilSays(s, g, 600, "lacks", () -> {
                s.check(inChest(s, Items.BOW) == 2, "two pieces lie in the chest: " + inChest(s, Items.BOW));
                s.check(g.shown().is(Items.STICK) && g.towards() == Direction.EAST, "it looks into the chest, and shows what is missing: " + g.shown() + " " + g.towards());
                final List<StintRecording> made = again(g);
                s.check(made.size() == 2, "each made as a stint of its own: " + made.size());
                for (final StintRecording r : made) {
                    // two lines of 0.7 blocks at 40 ticks a block, and 10 before each
                    s.check(r.size() == taught.size() && r.ticks() >= 73 && r.ticks() <= 79, "as many acts, in the 76 ticks that so much line takes: " + r.size() + " in " + r.ticks() + ", taught " + taught.size() + " in " + taught.ticks());
                    s.check(r.scores().equals(taught.scores()), "with the same scores: " + r.scores() + ", taught " + taught.scores());
                }
                final int left = hearth(s).left();
                s.later(60, () -> {
                    s.check(hearth(s).left() == left - 60, "the hearth burns on while it stands idle: " + left + ", then " + hearth(s).left());
                    s.ok();
                });
            });
        });
    }

    /**
     * Work of two acts, at a pace its own file gives this one craft: the teacher stood still for 100 ticks between them, and the golem doesn't. Then the
     * work is not ready: it stands before it, and goes on once it is. And then it is past it: it stops, and what it laid in stays there.
     */
    private static void moment(final Scene s) {
        s.level.setBlock(table(s), Blocks.DRIED_KELP_BLOCK.defaultBlockState(), 3);
        TestOpen.ready = 0;
        TestOpen.past = Long.MAX_VALUE;
        final Worker p = s.player("teacher");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(GolemThings.CHARM.get()));
        p.getInventory().add(new ItemStack(Items.STICK));
        s.check(touch(s, p) instanceof StintStart.Begun, "a touch begins it");
        s.later(5, () -> {
            score(s, p, "first");
            s.later(100, () -> {
                score(s, p, "second");
                s.check(record(s).isEmpty(), "two acts are all of it");
                p.getInventory().items.replaceAll(i -> ItemStack.EMPTY);
                final ItemStack rec = blank(p, 1);
                feed(s, p, new ItemStack(Items.COAL));
                final Golem g = wake(s, p, rec);
                chest(s).setItem(0, new ItemStack(Items.STICK));
                untilSays(s, g, 40, "makes", () -> untilSays(s, g, 200, "lacks", () -> {
                    s.check(again(g).size() == 1 && again(g).get(0).ticks() >= 58 && again(g).get(0).ticks() <= 62, "two acts of 30 ticks, with no pause: " + again(g).stream().map(StintRecording::ticks).toList());
                    waits(s, g);
                }));
            });
        });
    }

    private static void score(final Scene s, final Worker p, final String step) {
        StintApi.stints().act(p, record(s).orElseThrow().identity(), step, new TestOpen.Score(1));
    }

    private static void waits(final Scene s, final Golem g) {
        TestOpen.ready = Long.MAX_VALUE;
        chest(s).setItem(0, new ItemStack(Items.STICK));
        s.until(80, () -> g.work().waiting(), () -> "it to wait for the work; it says " + says(g), () -> s.later(60, () -> {
            s.check(g.work().waiting() && g.work().played() == 0 && says(g, "makes") && record(s).isPresent(), "it stands before work that is not ready: " + says(g) + ", acts " + g.work().played());
            TestOpen.ready = 0;
            s.later(2, () -> {
                s.check(g.work().played() == 1, "it goes on at once when it is: " + g.work().played());
                untilSays(s, g, 100, "lacks", () -> {
                    s.check(again(g).size() == 2, "and ends the piece");
                    TestOpen.past = 0;
                    chest(s).setItem(0, new ItemStack(Items.STICK));
                    untilSays(s, g, 100, "stopped", () -> {
                        s.check(record(s).map(r -> count(r.inputs(), Items.STICK)).orElse(0) == 1 && again(g).size() == 2, "what is past it stays as it is, with its stick: " + says(g));
                        TestOpen.past = Long.MAX_VALUE;
                        s.ok();
                    });
                });
            });
        }));
    }

    /** With no room for it the piece stays in its hands, and it begins no other. */
    private static void full(final Scene s) {
        stock(s, 2);
        for (int i = 3; i < chest(s).getContainerSize(); i++) chest(s).setItem(i, new ItemStack(Items.DIRT, 64));
        golem(s, new ItemStack(Items.COAL), (g, p) -> {
            s.always(() -> nothingLostOrDoubled(s, g, 2));
            untilSays(s, g, 400, "full", () -> s.later(60, () -> {
                s.check(count(g.work().hands(), Items.BOW) == 1 && inChest(s, Items.STICK) == 2 && record(s).isEmpty(), "it holds the piece and begins nothing: " + g.work().hands());
                s.check(g.shown().is(Items.BOW) && g.towards() == Direction.EAST, "and holds it out to the chest: " + g.shown() + " " + g.towards());
                chest(s).setItem(5, ItemStack.EMPTY);
                chest(s).setItem(6, ItemStack.EMPTY);
                untilSays(s, g, 400, "lacks", () -> {
                    s.check(inChest(s, Items.BOW) == 2, "with room it lays both there");
                    s.ok();
                });
            }));
        });
    }

    /** Fuel burns away under an idle golem, too; out of fuel half-way it stands still, and goes on where it was once there is more. */
    private static void cold(final Scene s) {
        golem(s, new ItemStack(Items.BAMBOO), (g, p) -> s.later(80, () -> {
            s.check(!hearth(s).lit() && says(g, "cold"), "one bamboo burns away though it had nothing to do: " + says(g));
            stock(s, 1);
            s.always(() -> nothingLostOrDoubled(s, g, 1));
            s.later(40, () -> {
                s.check(says(g, "cold") && inChest(s, Items.STICK) == 2, "by a cold hearth it takes nothing: " + says(g));
                // 50 ticks, for a piece of 76
                feed(s, p, new ItemStack(Items.BAMBOO));
                s.until(30, () -> g.work().played() > 0, () -> "it to begin; it says " + says(g), () -> untilSays(s, g, 60, "cold", () -> {
                    s.check(record(s).isPresent() && record(s).get().holders().isEmpty(), "the piece lies there and nobody holds it");
                    s.later(60, () -> {
                        s.check(says(g, "cold") && record(s).isPresent(), "it waits: " + says(g));
                        feed(s, p, new ItemStack(Items.BAMBOO, 3));
                        untilSays(s, g, 400, "lacks", () -> {
                            s.check(inChest(s, Items.BOW) == 1 && again(g).size() == 1, "one piece, begun once");
                            s.ok();
                        });
                    });
                }));
            });
        }));
    }

    /** Somebody goes on with the piece it left half done: it is theirs, and the golem puts back what it still held. */
    private static void takenOver(final Scene s) {
        stock(s, 1);
        golem(s, new ItemStack(Items.COAL), (g, p) -> s.until(100, () -> g.work().played() >= 3, () -> "three acts, not " + g.work().played() + "; it says " + says(g), () -> {
            final BlockPos at = hearthAt(s);
            s.level.getBlockState(at).useWithoutItem(s.level, p, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            s.check(!hearth(s).lit(), "an empty hand puts the hearth out");
            untilSays(s, g, 40, "cold", () -> takes(s, g, p));
        }));
    }

    private static void takes(final Scene s, final Golem g, final Worker p) {
        s.check(count(g.work().hands(), Items.FLINT) == 1, "the flint is still in its hands: " + g.work().hands());
        final StintStart start = touch(s, p);
        s.check(start instanceof StintStart.Resumed, "another takes it up: " + start);
        p.getInventory().add(new ItemStack(Items.FLINT));
        StintApi.stints().trace(p, record(s).get().identity(), "first", 9, new Vec3(table(s).getX() + 0.3, table(s).getY() + 0.5, table(s).getZ()));
        feed(s, p, new ItemStack(Items.COAL));
        untilSays(s, g, 60, "stopped", () -> {
            s.check(g.work().hands().isEmpty() && inChest(s, Items.FLINT) == 1, "the flint is back in the chest: " + g.work().hands());
            s.check(!g.work().working() && record(s).isPresent() && record(s).get().holders().contains(p.getUUID()), "and the piece is the other's");
            s.ok();
        });
    }

    /** Saved half-way, gone with its land and there again, it goes on at the next act. */
    private static void goesOn(final Scene s) {
        stock(s, 1);
        golem(s, new ItemStack(Items.COAL), (g, p) -> untilHalf(s, g, () -> {
            final CompoundTag saved = new CompoundTag();
            s.check(g.save(saved), "it can be saved");
            final int taught = read(s, g.work().craft()).size();
            g.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            s.check(record(s).isPresent() && record(s).get().holders().isEmpty(), "the piece lies there, and nobody holds it");
            s.later(20, () -> {
                final Golem back = (Golem) EntityType.create(saved, s.level).orElseThrow();
                s.check(s.level.addFreshEntity(back), "it comes back");
                s.always(() -> nothingLostOrDoubled(s, back, 1));
                untilSays(s, back, 400, "lacks", () -> {
                    s.check(inChest(s, Items.BOW) == 1, "the piece is done");
                    s.check(again(back).size() == 1 && again(back).get(0).size() == taught, "each act played once: " + again(back).stream().map(StintRecording::size).toList() + " of " + taught);
                    s.ok();
                });
            });
        }));
    }

    /** Killed half-way it drops its body and what it held; the piece stays for whoever takes it up. */
    private static void killed(final Scene s) {
        stock(s, 1);
        golem(s, new ItemStack(Items.COAL), (g, p) -> untilHalf(s, g, () -> {
            s.always(() -> nothingLostOrDoubled(s, g, 1));
            g.kill();
            s.later(30, () -> {
                s.check(g.isRemoved(), "it is gone");
                s.check(onGround(s, GolemThings.BODY.get()) == 1 && onGround(s, Items.FLINT) == 1, "body and flint lie there: "
                        + s.level.getEntitiesOfClass(ItemEntity.class, s.area()).stream().map(ItemEntity::getItem).toList());
                s.check(record(s).isPresent() && record(s).get().holders().isEmpty(), "the piece lies there, and nobody holds it");
                s.ok();
            });
        }));
    }

    /** A craft that changed since, and a recording whose file is gone: nothing is taken, and it says so. */
    private static void stale(final Scene s) {
        stock(s, 1);
        golem(s, new ItemStack(Items.COAL), (g, p) -> {
            g.work().forget();
            s.until(60, () -> g.work().hands().isEmpty(), () -> "its hands to be empty", () -> {
                final ItemStack changed = old(s, p);
                p.setItemInHand(InteractionHand.MAIN_HAND, changed);
                g.interact(p, InteractionHand.MAIN_HAND);
                s.always(() -> nothingLostOrDoubled(s, g, 1));
                untilSays(s, g, 60, "stopped", () -> s.later(100, () -> {
                    s.check(record(s).isEmpty() && inChest(s, Items.STICK) == 2 && inChest(s, Items.FLINT) == 1, "nothing is taken for a craft that changed: " + says(g));
                    g.work().forget();
                    final ItemStack gone = new ItemStack(GolemThings.RECORDING.get());
                    gone.set(GolemThings.CRAFT, new Craft(UUID.randomUUID(), TABLE, "nobody", 1, List.of()));
                    p.setItemInHand(InteractionHand.MAIN_HAND, gone);
                    g.interact(p, InteractionHand.MAIN_HAND);
                    untilSays(s, g, 60, "lost", () -> {
                        s.check(inChest(s, Items.STICK) == 2, "nor for one that is gone");
                        s.ok();
                    });
                }));
            });
        });
    }

    /** Switched off half-way nothing of golems moves or can be used, and nothing is lost; switched on again it goes on. */
    private static void off(final Scene s) {
        stock(s, 1);
        golem(s, new ItemStack(Items.COAL), (g, p) -> untilHalf(s, g, () -> {
            s.always(() -> nothingLostOrDoubled(s, g, 1));
            Switch.forTest = false;
            s.later(2, () -> {
                final int left = hearth(s).left();
                final int remembered = remembered(p).pieces().size();
                s.check(!g.work().working() && record(s).isPresent() && record(s).get().holders().isEmpty(), "it lets go, and the piece lies there");
                final ItemStack coal = new ItemStack(Items.COAL);
                p.setItemInHand(InteractionHand.MAIN_HAND, coal);
                final BlockPos at = hearthAt(s);
                s.level.getBlockState(at).useItemOn(coal, s.level, p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
                s.check(coal.getCount() == 1 && blank(p, 1).is(GolemThings.BLANK), "the hearth takes no fuel, and a blank stays blank");
                s.later(60, () -> {
                    s.check(hearth(s).left() == left && !g.work().working() && remembered(p).pieces().size() == remembered, "nothing burns or works: " + left + ", then " + hearth(s).left());
                    Switch.forTest = true;
                    untilSays(s, g, 400, "lacks", () -> {
                        s.check(inChest(s, Items.BOW) == 1 && again(g).size() == 1, "switched on it goes on with the same piece");
                        s.ok();
                    });
                });
            });
        }));
    }

    /** The piece again, as recorded when its first step had another name. */
    private static ItemStack old(final Scene s, final Worker p) {
        final Path folder = s.level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/stint/recordings");
        Shelf.settle();
        try (Stream<Path> files = Files.list(folder)) {
            final Path newest = files.filter(f -> f.toString().endsWith(".dat")).max(java.util.Comparator.comparingLong(f -> f.toFile().lastModified())).orElseThrow();
            final StintRecording rec = Shelf.of(s.level.getServer()).get(UUID.fromString(newest.getFileName().toString().replace(".dat", ""))).join().orElseThrow();
            final String text = StintApi.recordings().codec().encodeStart(NbtOps.INSTANCE, rec).getOrThrow().toString();
            final StintRecording other = StintApi.recordings().codec().parse(NbtOps.INSTANCE, TagParser.parseTag(text.replace("\"first\"", "\"once\"").replace("first:", "once:"))).getOrThrow();
            final UUID id = UUID.randomUUID();
            Shelf.of(s.level.getServer()).put(id, other);
            KEEP.add(other);
            final ItemStack out = new ItemStack(GolemThings.RECORDING.get());
            out.set(GolemThings.CRAFT, new Craft(id, TABLE, "somebody", 1, List.of()));
            return out;
        } catch (final java.io.IOException | CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final List<StintRecording> KEEP = new ArrayList<>();
}
