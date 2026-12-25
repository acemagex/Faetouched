package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.record.PropStore;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.run.Sessions;
import dev.acemagex.stint.step.HammerStep;
import dev.acemagex.stint.step.PopOrder;
import dev.acemagex.stint.work.WorkpiecesImpl;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Stint 0.11.0's rows for a finish (docs/api-sketch-0.11.md, section 4): {@link VeinRows}' vein of 36 blocks, worked to
 * its last strike, then its light and its pop, whole and interrupted every way the sketch names. The sequence is
 * {@code stint:test/finish}: a light of {@value #LIGHT} ticks, a block every other tick, its yield doubling each stack, so
 * 72 items in the player's hands is every block paid once. Internal: test only.
 */
final class FinishRows {

    /** Gives itself to any tool: the harvest uses none, and a block that asks for one would pay nothing. */
    private static final Block VEIN = Blocks.BAMBOO_MOSAIC;
    private static final int SLOT = 17;
    private static final int PLACED_SLOT = 51;
    private static final int BLOCKS = 36;
    private static final int LIGHT = 10;
    private static final int POP = 72;
    private static final String SOUND = "minecraft:item.mace.smash_ground";
    /** What a listener does at each break, as another mod's would: true keeps the block from breaking. */
    private static volatile java.util.function.Predicate<BlockPos> atBreak;
    private static boolean listening;

    private FinishRows() {
    }

    /** Runs a row by name; false when there is none. */
    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            case "finish-whole" -> whole(level, row);
            case "finish-left" -> left(level, row);
            case "finish-restart" -> restart(level, row);
            case "finish-changed" -> changed(level, row);
            case "finish-refused" -> refused(level, row);
            case "finish-emptied" -> emptied(level, row);
            case "finish-last" -> last(level, row);
            case "finish-reset" -> reset(level, row);
            case "finish-reload" -> reload(level, row);
            case "finish-unloaded" -> unloaded(level, row);
            case "finish-placed" -> placed(level, row);
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---- the vein, up to its light --------------------------------------------------------------------------------

    private static final class Play {
        final ServerLevel level;
        final String row;
        final BlockPos at;
        FakePlayer p;
        TargetIdentity id;
        String key;
        /** The order its line gives, worked out here from the chisel's own state. */
        List<BlockPos> order;
        List<BlockPos> members;

        Play(final ServerLevel level, final String row, final BlockPos at) {
            this.level = level;
            this.row = row;
            this.at = at;
        }

        Optional<Rec> rec() {
            return Stint.engine().file().get(id);
        }

        Rec.Finish finish() {
            return rec().map(r -> r.finish).orElse(null);
        }

        /** Places of the vein holding no vein block now. */
        int popped() {
            return (int) members.stream().filter(m -> !level.getBlockState(m).is(VEIN)).count();
        }

        int items() {
            return count(VEIN.asItem());
        }

        int count(final net.minecraft.world.item.Item item) {
            int n = 0;
            for (final ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
            return n;
        }

        long sounds() {
            return HammerStep.TEST_SOUNDS.stream().filter((key + " " + SOUND)::equals).count();
        }

        /** What a row says went wrong: where the finish stands. */
        String where() {
            final Rec.Finish f = finish();
            return popped() + " gone, " + items() + " items, " + (rec().isEmpty() ? "no record" : f == null ? "no finish" : f.left.size() + " left, " + f.refused.size() + " refused, turn " + f.turns);
        }
    }

    private static void play(final ServerLevel level, final String row, final BlockPos at, final java.util.function.Consumer<Play> next) {
        play(level, row, at, s -> { }, next);
    }

    /**
     * Every record of the slot's earlier rows goes, then the vein, chiselled whole and struck home; {@code struck} right
     * after the last strike, while the spikes still sink, and {@code next} once its light runs.
     */
    private static void play(final ServerLevel level, final String row, final BlockPos at, final java.util.function.Consumer<Play> struck,
                             final java.util.function.Consumer<Play> next) {
        final Play s = new Play(level, row, at);
        atBreak = null;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
                final java.util.function.Predicate<BlockPos> does = atBreak;
                if (does != null && does.test(e.getPos())) e.setCanceled(true);
            });
        }
        for (final BlockPos m : VeinRows.members(at)) Stint.engine().file().at(level.dimension(), m).ifPresent(Stint.engine()::prune);
        sweep(level, at);
        VeinRows.lay(level, at, VEIN);
        s.p = VeinRows.toChisel(level, row, at);
        if (s.p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        s.id = r.identity();
        s.key = r.identity().asKey();
        // the record's own list and order: ties in the line's order fall to it
        s.members = List.copyOf(r.target().members());
        if (s.members.size() != BLOCKS) {
            CarveRows.fail(row, "the vein has " + s.members.size() + " blocks, not " + BLOCKS);
            return;
        }
        s.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        VeinRows.cut(level, s.p, r, at, 2);
        if (!VeinRows.open(level, at, "hammer")) {
            CarveRows.fail(row, "the web cut whole did not open the hammer");
            return;
        }
        s.order = PopOrder.order(VeinRows.line(s.key).paths(), s.members, null).stream().map(s.members::get).toList();
        HammerStep.TEST_SOUNDS.removeIf(x -> x.startsWith(s.key));
        TestScore.CALLS.remove(s.key);
        for (int k = 0; k < 3; k++) for (final String prop : List.of("p0", "p1", "p2")) VeinRows.strike(s.p, r, prop);
        // what the spikes step would have drawn, to be given back
        s.rec().orElseThrow().inputs.add(new Rec.Input(new ItemStack(Items.STICK, 3), "spikes", InputReturn.ON_COMPLETE));
        struck.accept(s);
        until(s, 40, () -> s.finish() != null && s.finish().begun, "the light to start", () -> next.accept(s));
    }

    private static BlockPos slot(final ServerLevel level) {
        return CarveRows.place(level, SLOT);
    }

    /** Sticks an earlier row dropped at the slot are not this one's. */
    private static void sweep(final ServerLevel level, final BlockPos at) {
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Looks each tick until something is so, then goes on; fails the row after {@code ticks}. */
    private static void until(final Play s, final int ticks, final BooleanSupplier so, final String what, final Runnable then) {
        CarveRows.later(s.row, 1, () -> {
            if (so.getAsBoolean()) then.run();
            else if (ticks <= 0) return "waited in vain for " + what + ": " + s.where();
            else until(s, ticks - 1, so, what, then);
            return CarveRows.GOING_ON;
        });
    }

    private static void then(final Play s, final int ticks, final Supplier<String> check) {
        CarveRows.later(s.row, ticks, check);
    }

    /** Once five blocks are gone. */
    private static void halfway(final Play s, final Runnable then) {
        until(s, 60, () -> s.popped() >= 5, "five blocks to go", then);
    }

    /** The finish runs out: the record is gone, and the player holds two items for each block paid. */
    private static void ends(final Play s, final int blocks, final Supplier<String> more) {
        // a released record under the same identity is what stands of the vein, not the finish
        until(s, 200, () -> s.rec().filter(r -> !r.released).isEmpty(), "the finish to end", () -> then(s, 1, () -> {
            if (s.items() != blocks * 2) return "the player holds " + s.items() + " items, not " + blocks * 2 + " for " + blocks + " blocks: " + s.where();
            if (s.count(Items.STICK) != 3) return "the stint gave back " + s.count(Items.STICK) + " of 3 sticks";
            if (s.sounds() != 1) return "the pop's sound played " + s.sounds() + " times";
            return more.get();
        }));
    }

    private static void leave(final Play s) {
        HeddleApi.activities().get(s.p, Sessions.KIND, s.key).ifPresent(dev.acemagex.heddle.api.Activity::end);
    }

    /** Touched again at a block that still stands. */
    private static void touch(final Play s) {
        final Optional<BlockPos> m = s.members.stream().filter(x -> s.level.getBlockState(x).is(VEIN)).findFirst();
        m.ifPresent(x -> CarveRows.mark(Stint.engine(), s.p, x, net.minecraft.core.Direction.NORTH));
    }

    // ---- finish-whole: the light first, then the blocks in its order, each paid as it goes ---------------------------

    private static void whole(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> {
            final Rec.Finish f = s.finish();
            final long light = f.light;
            if (s.order.equals(s.members)) {
                CarveRows.fail(row, "the light's order is the members' own: it would prove nothing");
                return;
            }
            // clicks and strikes while the light runs do nothing to it
            touch(s);
            VeinRows.strike(s.p, Stint.engine().at(level.dimension(), s.at).orElseThrow(), "p0");
            if (s.finish() != f || f.light != light || s.popped() > 0) {
                CarveRows.fail(row, "a click changed the light: " + s.where());
                return;
            }
            watch(s, light, 0);
        });
    }

    private static void watch(final Play s, final long light, final int before) {
        CarveRows.later(s.row, 1, () -> {
            final Engine e = Stint.engine();
            final long now = e.now();
            final int gone = s.popped();
            if (gone > 0 && now < light + LIGHT) return "a block went " + (light + LIGHT - now) + " ticks before the light's end";
            final long due = Math.max(0, (now - light - LIGHT) * BLOCKS / POP + 1);
            if (gone > due + 1) return gone + " blocks gone " + (now - light - LIGHT) + " ticks after the light, where " + due + " are due";
            for (int i = 0; i < gone; i++) {
                if (s.level.getBlockState(s.order.get(i)).is(VEIN)) return "the blocks do not go in the light's order: " + i + " of it stands with " + gone + " gone";
            }
            if (s.rec().isEmpty()) {
                if (gone != BLOCKS || now < light + LIGHT + POP - 4) return "the stint ended with " + s.where();
                ends(s, BLOCKS, () -> Integer.valueOf(BLOCKS).equals(TestScore.CALLS.get(s.key)) ? null : "the yield ran " + TestScore.CALLS.get(s.key) + " times, not once a block");
                return CarveRows.GOING_ON;
            }
            // a block gone is nobody's: no record there, no spike on it; one standing is still the stint's
            final Set<BlockPos> spiked = new HashSet<>();
            PropStore.all(s.rec().get(), e.ops()).forEach(p -> {
                if (p.line().at() instanceof Anchor.Face a) spiked.add(a.pos());
            });
            for (final BlockPos m : s.members) {
                final boolean stands = s.level.getBlockState(m).is(VEIN);
                if (stands != e.file().at(s.level.dimension(), m).isPresent()) return "the place " + m + (stands ? " stands and has no record" : " is gone and still the stint's");
                if (!stands && spiked.contains(m)) return "a spike stands on a block that is gone";
            }
            if (gone < before) return "a block came back";
            watch(s, light, gone);
            return CarveRows.GOING_ON;
        });
    }

    // ---- finish-left: the player leaves halfway, and comes back ------------------------------------------------------

    private static void left(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> halfway(s, () -> {
            leave(s);
            final int gone = s.popped();
            then(s, 40, () -> {
                if (s.popped() != gone || s.rec().isEmpty()) return "with nobody there it went on: " + gone + " were gone, now " + s.where();
                touch(s);
                then(s, 4, () -> {
                    if (s.popped() <= gone || s.popped() > gone + 4) return "taken up again it did not go on from where it was: " + gone + " were gone, now " + s.where();
                    ends(s, BLOCKS, () -> null);
                    return CarveRows.GOING_ON;
                });
                return CarveRows.GOING_ON;
            });
        }));
    }

    // ---- finish-restart: the server stops halfway ---------------------------------------------------------------------

    private static void restart(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> halfway(s, () -> {
            leave(s);
            final int gone = s.popped();
            final long light = s.finish().light;
            Stint.restartForTest();
            then(s, 20, () -> {
                final Rec.Finish f = s.finish();
                if (f == null || !f.begun || f.light != light || s.popped() != gone) return "read back, the finish is not where it was: " + gone + " were gone, now " + s.where();
                touch(s);
                ends(s, BLOCKS, () -> null);
                return CarveRows.GOING_ON;
            });
        }));
    }

    // ---- finish-changed: one block replaced before the light, one gone during the pop --------------------------------------

    private static void changed(final ServerLevel level, final String row) {
        final BlockPos[] put = new BlockPos[1];
        play(level, row, slot(level), s -> {
            put[0] = s.order.get(20);
            level.setBlock(put[0], Blocks.STONE.defaultBlockState(), 3);
        }, s -> halfway(s, () -> {
            final BlockPos stone = put[0];
            final List<BlockPos> left = List.copyOf(s.finish().left);
            final BlockPos air = left.get(left.size() - 1);
            level.setBlock(air, Blocks.AIR.defaultBlockState(), 3);
            ends(s, BLOCKS - 2, () -> !level.getBlockState(stone).is(Blocks.STONE) ? "the block put in a member's place was broken"
                    : Stint.engine().file().at(level.dimension(), stone).isPresent() || Stint.engine().file().at(level.dimension(), air).isPresent() ? "a place that is no vein block any more keeps a record"
                    : Integer.valueOf(BLOCKS - 2).equals(TestScore.CALLS.get(s.key)) ? null : "the yield ran " + TestScore.CALLS.get(s.key) + " times for " + (BLOCKS - 2) + " blocks");
        }));
    }

    // ---- finish-refused: the first in the order will not break ---------------------------------------------------------------------------

    private static void refused(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> atBreak = s.order.get(0)::equals, s -> halfway(s, () -> {
            final BlockPos stays = s.order.get(0);
            final double number = s.rec().orElseThrow().numbers.getOrDefault("luck", -1.0);
            ends(s, BLOCKS - 1, () -> {
                atBreak = null;
                final Optional<Rec> r = Stint.engine().file().at(level.dimension(), stays);
                if (!level.getBlockState(stays).is(VEIN) || s.popped() != BLOCKS - 1) return "the block kept from breaking broke, or others stand: " + s.where();
                if (r.isEmpty() || !r.get().released || !r.get().target.members().equals(List.of(stays))) return "the block that stayed keeps no released record";
                return r.get().numbers.getOrDefault("luck", -2.0) == number ? null : "its record lost the vein's numbers: " + r.get().numbers;
            });
        }));
    }

    // ---- finish-emptied: everything it had left is gone while nobody is there ---------------------------------------------------------

    private static void emptied(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> halfway(s, () -> {
            leave(s);
            final List<BlockPos> left = List.copyOf(s.finish().left);
            final int paid = BLOCKS - left.size();
            for (final BlockPos m : left) level.setBlock(m, Blocks.STONE.defaultBlockState(), 3);
            // as a hand breaking one in creative asks
            Stint.engine().recheckAt(level, left.get(0));
            then(s, 5, () -> {
                if (s.rec().isPresent()) return "the record stays with nothing left of its vein: " + s.where();
                if (s.items() != paid * 2 || s.count(Items.STICK) != 0) return "the player who left was paid " + s.items() + " items and " + s.count(Items.STICK) + " sticks for " + paid + " blocks";
                sticks(s, 3);
                return CarveRows.GOING_ON;
            });
        }));
    }

    // ---- finish-last: the player is gone by the time the last block breaks ------------------------------------------------

    private static void last(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> {
            final BlockPos end = s.order.get(BLOCKS - 1);
            atBreak = pos -> {
                if (pos.equals(end)) leave(s);
                return false;
            };
        }, s -> until(s, 200, () -> s.popped() == BLOCKS, "the last block to go", () -> then(s, 3, () -> {
            atBreak = null;
            if (s.rec().isPresent()) return "the record stays with nothing left of its vein, for nobody to touch: " + s.where();
            if (s.items() != BLOCKS * 2) return "the player holds " + s.items() + " items, not " + BLOCKS * 2;
            sticks(s, 3 - s.count(Items.STICK));
            return CarveRows.GOING_ON;
        })));
    }

    /** Passes the row once that many sticks lie at the vein: beside C2ME a drop in a chunk just loaded shows late (B-197). */
    private static void sticks(final Play s, final int want) {
        CarveRows.once(s.row, () -> dropped(s) >= want, () -> dropped(s) == want ? null : dropped(s) + " sticks lie at the vein, not " + want);
    }

    /** Sticks lying at the vein. */
    private static int dropped(final Play s) {
        return s.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(s.at).inflate(8), x -> x.getItem().is(Items.STICK))
                .stream().mapToInt(x -> x.getItem().getCount()).sum();
    }

    // ---- finish-reset: reset halfway, inside the very break of a block ------------------------------------------------------

    private static void reset(final ServerLevel level, final String row) {
        final double[] luck = new double[1];
        play(level, row, slot(level), s -> {
            final BlockPos sixth = s.order.get(5);
            luck[0] = s.rec().orElseThrow().numbers.getOrDefault("luck", -1.0);
            atBreak = pos -> {
                if (!pos.equals(sixth)) return false;
                atBreak = null;
                Stint.engine().end(s.rec().orElseThrow(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.empty());
                return false;
            };
        }, s -> until(s, 60, () -> s.popped() >= 6, "six blocks to go", () -> {
            final Engine e = Stint.engine();
            final double number = luck[0];
            final List<BlockPos> standing = s.members.stream().filter(m -> level.getBlockState(m).is(VEIN)).toList();
            final Optional<Rec> now = e.file().at(level.dimension(), standing.get(0));
            if (now.isEmpty() || !now.get().released || !new HashSet<>(now.get().target.members()).equals(new HashSet<>(standing)) || now.get().numbers.getOrDefault("luck", -2.0) != number) {
                CarveRows.fail(row, "what stands has no released record of its own: " + now.map(x -> x.target.members().size() + " members, " + x.numbers).orElse("none") + " for " + standing.size());
                return;
            }
            final int items = s.items();
            then(s, 20, () -> {
                if (s.items() != items || s.popped() != BLOCKS - standing.size()) return "the pop went on after the reset: " + s.where();
                CarveRows.mark(e, s.p, standing.get(0), net.minecraft.core.Direction.NORTH);
                final Optional<Rec> again = e.file().at(level.dimension(), standing.get(0));
                if (again.isEmpty() || again.get().released || again.get().finish != null) return "what stands cannot be worked again (" + CarveRows.lastStart + ")";
                e.prune(again.get());
                return null;
            });
        }));
    }

    // ---- finish-reload: the data loses its finish halfway -----------------------------------------------------------------

    private static void reload(final ServerLevel level, final String row) {
        play(level, row, slot(level), s -> halfway(s, () -> {
            final SequenceFile q = Stint.engine().data().sequence(s.rec().orElseThrow().sequence).orElseThrow();
            Stint.sequenceForTest(new SequenceFile(q.id(), q.steps(), q.harvest(), q.yields(), q.handOff(), q.remains(), q.clock()));
            then(s, 4, () -> {
                Stint.sequenceForTest(q);
                if (s.rec().isPresent() || s.popped() != BLOCKS) return "with its finish gone from the data the vein was not harvested at once: " + s.where();
                return s.items() == BLOCKS * 2 && s.count(Items.STICK) == 3 ? null : "the player holds " + s.items() + " items, not " + BLOCKS * 2 + ", and " + s.count(Items.STICK) + " of 3 sticks";
            });
        }));
    }

    // ---- finish-placed: a popped workpiece's yield reads what that piece was placed from (0.19.0) -----------------------------

    /** Two pieces side by side, of two woods; their traced line is taken for drawn, and a touch sends them off one by one. */
    private static void placed(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, PLACED_SLOT);
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("stint", "test/worked_popped");
        final FakePlayer p = CraftRows.player(level, at);
        final List<net.minecraft.world.item.Item> logs = List.of(Items.OAK_LOG, Items.BIRCH_LOG);
        for (int i = 0; i < 2; i++) {
            final WorkpieceResult put = WorkpiecesImpl.INSTANCE.placeFrom(p, at.east(i), net.minecraft.core.Direction.UP, new ItemStack(logs.get(i)), false, Optional.empty());
            if (put != WorkpieceResult.DONE) {
                CarveRows.fail(row, "a piece did not place: " + put);
                return;
            }
        }
        Stint.engine().begin(p, file, new Touched.Block(at, net.minecraft.core.Direction.SOUTH, Vec3.atCenterOf(at)));
        final Optional<Rec> r = Stint.engine().file().at(level.dimension(), at);
        if (r.isEmpty() || r.get().target.members().size() != 2) {
            CarveRows.fail(row, "no stint began on both pieces");
            return;
        }
        r.get().steps.get(1).state = StepState.PASSED;
        TestName.READ.clear();
        CarveRows.mark(Stint.engine(), p, at, net.minecraft.core.Direction.SOUTH);
        CarveRows.later(row, 40, () -> {
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.east()).isAir()) return "the pieces were not taken, so this shows nothing";
            return TestName.READ.stream().sorted().toList().equals(List.of("birch_log", "oak_log")) ? null : "the yields read " + TestName.READ + ", not each piece's own log";
        });
    }

    // ---- finish-unloaded: its chunks go and come back ------------------------------------------------------------------------

    private static void unloaded(final ServerLevel level, final String row) {
        final BlockPos spawn = level.getSharedSpawnPos();
        // far from the spawn chunks and every other row, in the middle of a chunk
        final ChunkPos c = new ChunkPos((spawn.getX() >> 4) + 40, (spawn.getZ() >> 4) + 40);
        final BlockPos at = new BlockPos(c.getMinBlockX() + 6, 150, c.getMinBlockZ() + 6);
        level.setChunkForced(c.x, c.z, true);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(4, 6, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(4, -1, 4))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        play(level, row, at, s -> halfway(s, () -> {
            final List<BlockPos> left = List.copyOf(s.finish().left);
            level.setChunkForced(c.x, c.z, false);
            until(s, 2400, () -> !level.isLoaded(at), "the chunk to unload", () -> {
                final int had = s.finish() == null ? -1 : s.finish().left.size();
                then(s, 40, () -> {
                    if (level.isLoaded(at)) return "the finish loaded its chunk again";
                    if (had <= 0 || had > left.size() || s.finish() == null || s.finish().left.size() != had || !s.finish().refused.isEmpty()) return "it went on with its chunk away: " + had + " left, then " + (s.finish() == null ? "none" : s.finish().left.size());
                    level.setChunkForced(c.x, c.z, true);
                    until(s, 200, () -> level.isLoaded(at), "the chunk to load", () -> then(s, 5, () -> {
                        // the session may have ended for idleness meanwhile
                        touch(s);
                        until(s, 300, () -> s.rec().isEmpty(), "the finish to end", () -> then(s, 1, () -> {
                            final int items = s.items();
                            level.setChunkForced(c.x, c.z, false);
                            return items == BLOCKS * 2 && s.popped() == BLOCKS ? null : "after the chunk came back: " + s.where();
                        }));
                        return CarveRows.GOING_ON;
                    }));
                    return CarveRows.GOING_ON;
                });
            });
        }));
    }
}
