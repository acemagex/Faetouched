package dev.acemagex.anneal.test;

import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.heddle.api.PatternBoard;
import dev.acemagex.heddle.api.PatternPeg;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Patterns at the anvil's foot. Their works are in the folder {@code anneal_test/} of the jar: a rough lump (gravel, 2 blows) is hammered
 * into a blank (flint) that a bone makes a hook and a feather a ring (3 blows each). The hook comes first by ID, so it is the one that stands in.
 */
final class PatternRows {

    private static final ResourceLocation ROUGH = id("rough");
    private static final ResourceLocation HOOK = id("hook");
    private static final ResourceLocation RING = id("ring");
    private static final double HOT = 1080;
    /** More than two blows need between them, and more than a held key's presses: each step is a press of its own. */
    private static final int STEP = 8;

    private PatternRows() {
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("anneal_test", path);
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("pattern-picks", PatternRows::picks);
        rows.put("pattern-begun", PatternRows::begun);
        rows.put("pattern-warmed", PatternRows::warmed);
        rows.put("pattern-two-smiths", PatternRows::twoSmiths);
        rows.put("pattern-falls", PatternRows::falls);
        rows.put("board-picks", PatternRows::boardPicks);
        rows.put("board-copy", PatternRows::boardCopy);
        rows.put("board-gone", PatternRows::boardGone);
        rows.put("board-smiths", PatternRows::boardSmiths);
        rows.put("board-saved", PatternRows::boardSaved);
    }

    /** The anvil with nothing at its foot. */
    private static AnvilEntity bare(final Scene s) {
        final AnvilEntity anvil = s.anvil();
        anvil.setPattern(ItemStack.EMPTY, Direction.NORTH);
        return anvil;
    }

    private static ItemStack piece(final Scene s, final ResourceLocation work, final int blows) {
        return AnnealItems.piece(new PieceState(work, new Piece(HOT, s.level.getGameTime(), 0, blows > 0 ? 1 : 0, blows == 0, blows, 0, Piece.UNTOLD, Quenched.NEVER)));
    }

    private static void steps(final Scene s, final Runnable... steps) {
        for (int i = 0; i < steps.length; i++) {
            final int at = i;
            s.later(1 + STEP * i, () -> {
                steps[at].run();
                if (at == steps.length - 1) s.ok("");
            });
        }
    }

    private static void hold(final FakePlayer p, final Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    private static void lays(final Scene s, final FakePlayer p, final Item pattern) {
        hold(p, pattern);
        s.use(p, s.anvilPos(), Direction.SOUTH);
    }

    private static void strikes(final Scene s, final FakePlayer p, final BlockPos at) {
        hold(p, AnnealItems.SMITHS_HAMMER.get());
        s.attack(p, at);
    }

    private static void lifts(final Scene s, final FakePlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        s.use(p, s.anvilPos(), Direction.SOUTH);
        p.setShiftKeyDown(false);
    }

    private static void is(final Scene s, final AnvilEntity anvil, final ResourceLocation work, final int blows, final String when) {
        final PieceState state = anvil.held().get(AnnealItems.PIECE_STATE.get());
        s.check(state != null && state.work().equals(work) && state.piece().blows() == blows && state.piece().cracks() == 0, when + " there lies " + Scene.at(anvil) + ", not " + work + " after " + blows + " blows");
    }

    private static void stands(final Scene s, final Item pattern, final String when) {
        s.check(s.anvil().pattern().is(pattern), when + " at the foot stands " + s.anvil().pattern());
    }

    /** With no pattern the hammer does nothing, from the lump's first blow on; then the one that stands there as the first good blow falls decides. */
    private static void picks(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final BloomRows.Hearing p = s.ready(new BloomRows.Hearing(s.level, "anneal_hears"));
        anvil.lay(piece(s, ROUGH, 0));
        steps(s, () -> {
            strikes(s, p, s.anvilPos());
            is(s, anvil, ROUGH, 0, "struck with no pattern");
            s.check(!s.visited(s.anvilPos()) && p.last.equals("anneal.pattern.none"), "a visit began, or the smith read " + p.last);
        }, () -> {
            lays(s, p, AnnealItems.BLADE_PATTERN.get());
            stands(s, AnnealItems.BLADE_PATTERN.get(), "laid down");
            strikes(s, p, s.anvilPos());
            is(s, anvil, ROUGH, 0, "struck under a pattern of another metal");
            s.check(p.last.equals("anneal.pattern.unsuited"), "the smith read " + p.last);
        }, () -> {
            lays(s, p, Items.BONE);
            stands(s, Items.BONE, "laid down");
            s.check(p.getMainHandItem().is(AnnealItems.BLADE_PATTERN.get()), "the one that stood there is not back: " + p.getMainHandItem());
            s.check(anvil.side() == Direction.SOUTH, "its smith stands to the south, it to the " + anvil.side());
            s.check(p.last.equals("item.minecraft.bone"), "its name was not said: " + p.last);
            // the key held on does not swap them back
            s.later(4, () -> {
                s.use(p, s.anvilPos(), Direction.SOUTH);
                stands(s, Items.BONE, "with the key held on");
            });
        }, () -> { }, () -> {
            strikes(s, p, s.anvilPos());
            is(s, anvil, ROUGH, 1, "struck clean");
        }, () -> {
            lays(s, p, Items.FEATHER);
            strikes(s, p, s.anvilPos());
            is(s, anvil, RING, 0, "clean");
        }, () -> {
            // no blow has shaped it yet
            lays(s, p, Items.BONE);
            strikes(s, p, s.anvilPos());
            is(s, anvil, HOOK, 1, "begun");
            s.check(p.last.equals("anneal.strike.shaped"), "the smith read " + p.last);
        });
    }

    /** What is begun stays what it is: under another pattern, in the hand, and on an anvil with none. */
    private static void begun(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final BlockPos other = s.at.offset(-2, 0, 0);
        s.level.setBlock(other, AnnealBlocks.SMITHS_ANVIL.get().defaultBlockState(), 3);
        final AnvilEntity second = (AnvilEntity) s.level.getBlockEntity(other);
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, RING, 1));
        steps(s, () -> {
            lays(s, p, Items.BONE);
            strikes(s, p, s.anvilPos());
            is(s, anvil, RING, 2, "struck under another pattern");
        }, () -> {
            lifts(s, p);
            stands(s, Items.BONE, "once the piece is lifted");
            s.check(anvil.held().isEmpty() && p.getMainHandItem().is(AnnealItems.PIECE.get()), "the gesture took something else first: " + p.getMainHandItem());
            second.lay(p.getMainHandItem().copy());
        }, () -> {
            lifts(s, p);
            s.check(anvil.pattern().isEmpty() && p.getMainHandItem().is(Items.BONE), "the pattern was not lifted: " + p.getMainHandItem());
            s.check(!anvil.liftable(), "there is something left to lift");
        }, () -> {
            strikes(s, p, other);
            s.check(second.held().is(Items.SHEARS), "on an anvil with no pattern it became " + Scene.at(second));
        });
    }

    /** A blank put in the fire first is still anything: it has the blank's name, and the anvil decides. */
    private static void warmed(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        s.hearth();
        bare(s);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT));
        s.use(p, s.hearthPos(), Direction.UP);
        s.later(300, () -> {
            s.use(p, s.hearthPos(), Direction.UP);
            final ItemStack hot = p.getOffhandItem();
            s.check(hot.is(AnnealItems.PIECE.get()) && hot.getHoverName().getString().contains("Flint"), "out of the fire came " + hot.getHoverName().getString());
            steps(s, () -> s.use(p, s.anvilPos(), Direction.UP), () -> {
                lays(s, p, Items.FEATHER);
                strikes(s, p, s.anvilPos());
                is(s, s.anvil(), RING, 1, "struck");
                s.check(!s.anvil().held().getHoverName().getString().contains("Flint"), "begun, it is still called " + s.anvil().held().getHoverName().getString());
            });
        });
    }

    /** Before the first blow the last one to lay a pattern has it; while one smith strikes, nobody else touches it. */
    private static void twoSmiths(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final FakePlayer a = s.smith("anneal_a");
        final FakePlayer b = s.smith("anneal_b");
        anvil.lay(piece(s, ROUGH, 0));
        steps(s, () -> lays(s, a, Items.BONE), () -> {
            lays(s, b, Items.FEATHER);
            stands(s, Items.FEATHER, "laid by the second");
            s.check(b.getMainHandItem().is(Items.BONE), "the first one's pattern went elsewhere: " + b.getMainHandItem());
        }, () -> {
            strikes(s, a, s.anvilPos());
            is(s, anvil, ROUGH, 1, "struck by the first");
            lays(s, b, Items.BONE);
            stands(s, Items.FEATHER, "while the first one strikes");
            s.check(b.getMainHandItem().is(Items.BONE), "their pattern is gone");
        }, () -> {
            s.use(a, s.anvilPos(), Direction.UP);
            s.check(anvil.held().isEmpty() && !s.visited(s.anvilPos()), "the first is not done here");
        }, () -> {
            lifts(s, b);
            s.check(anvil.pattern().isEmpty() && b.getMainHandItem().is(Items.FEATHER), "the second could not take it once the first was done");
        });
    }

    /** It falls once with the anvil, is never lost for want of room, and a client is told when it goes. */
    private static void falls(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final FakePlayer p = s.smith("anneal_a");
        anvil.setPattern(new ItemStack(Items.BONE), Direction.WEST);
        for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
        steps(s, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FEATHER, 2));
            s.use(p, s.anvilPos(), Direction.SOUTH);
            s.check(anvil.pattern().is(Items.BONE) && p.getMainHandItem().getCount() == 2, "with no room for the old one they were swapped: " + Scene.at(anvil));
        }, () -> {
            final AnvilEntity seen = (AnvilEntity) anvil.getType().create(anvil.getBlockPos(), anvil.getBlockState());
            seen.onDataPacket(null, (ClientboundBlockEntityDataPacket) anvil.getUpdatePacket(), s.level.registryAccess());
            s.check(seen.pattern().is(Items.BONE) && seen.side() == Direction.WEST, "a client sees " + seen.pattern() + " to the " + seen.side());
            anvil.setPattern(ItemStack.EMPTY, Direction.WEST);
            seen.onDataPacket(null, (ClientboundBlockEntityDataPacket) anvil.getUpdatePacket(), s.level.registryAccess());
            s.check(seen.pattern().isEmpty(), "a client still sees " + seen.pattern());
            anvil.setPattern(new ItemStack(Items.BONE), Direction.WEST);
            s.withoutBlockDrops(() -> s.level.setBlock(s.anvilPos(), Blocks.STONE.defaultBlockState(), 3));
        }, () -> {
            s.check(s.dropped(Items.BONE) == 1, s.dropped(Items.BONE) + " patterns fell from one anvil");
            s.sweep();
            // what a command clears away first leaves nothing
            s.anvil().setPattern(new ItemStack(Items.BONE), Direction.WEST);
            Clearable.tryClear(s.anvil());
            s.level.setBlock(s.anvilPos(), Blocks.STONE.defaultBlockState(), 3);
        }, () -> s.check(s.dropped(Items.BONE) == 0, "a cleared anvil dropped its pattern"));
    }

    // ---- picked on a board nearby

    /** A bell with a bone at its first peg and a feather at its second, so that no other mod's board is needed. */
    private static final class Board extends BellBlockEntity implements PatternBoard {
        private final ItemStack[] hung = {new ItemStack(Items.BONE), new ItemStack(Items.FEATHER)};

        private Board(final BlockPos pos, final BlockState state) {
            super(pos, state);
        }

        @Override
        public ItemStack hangs(final int peg) {
            return peg < hung.length ? hung[peg] : ItemStack.EMPTY;
        }

        private PatternPeg peg(final int peg) {
            return new PatternPeg(worldPosition, peg);
        }

        private boolean picks(final AnvilEntity anvil, final FakePlayer p, final int peg) {
            return anvil.pick(p, peg(peg), hung[peg]);
        }
    }

    private static Board board(final Scene s) {
        final BlockPos pos = s.anvilPos().offset(0, 0, -2);
        final BlockState bell = Blocks.BELL.defaultBlockState();
        s.level.setBlock(pos, bell, 3);
        final Board out = new Board(pos, bell);
        s.level.setBlockEntity(out);
        return out;
    }

    private static void picked(final Scene s, final AnvilEntity anvil, final Board board, final int peg, final String when) {
        s.check(anvil.goesBy(board.peg(peg)) && anvil.pattern().is(board.hung[peg].getItem()) && anvil.pattern().getCount() == 1, when + " the anvil goes by " + anvil.pattern() + " from " + anvil.picked());
    }

    /** One laid by hand comes back as another is picked; the last act counts; the piece becomes what was picked. */
    private static void boardPicks(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final Board board = board(s);
        final BloomRows.Hearing p = s.ready(new BloomRows.Hearing(s.level, "anneal_hears"));
        anvil.lay(piece(s, HOOK, 0));
        steps(s, () -> {
            lays(s, p, AnnealItems.BLADE_PATTERN.get());
            s.check(!anvil.takes(new ItemStack(Items.DIRT)) && !anvil.pick(p, board.peg(0), new ItemStack(Items.DIRT)), "the anvil goes by dirt");
            hold(p, AnnealItems.SMITHS_HAMMER.get());
            s.check(board.picks(anvil, p, 0), "the bone was not picked");
            picked(s, anvil, board, 0, "picked,");
            s.check(p.getMainHandItem().is(AnnealItems.SMITHS_HAMMER.get()) && p.getInventory().countItem(AnnealItems.BLADE_PATTERN.get()) == 1, "the one that stood there is not back");
            s.check(p.last.equals("item.minecraft.bone") && board.hangs(0).is(Items.BONE), "its name was not said, or it is gone from the board: " + p.last);
        }, () -> {
            s.check(board.picks(anvil, p, 1) && board.picks(anvil, p, 1), "a second click is a no");
            picked(s, anvil, board, 1, "after another pick");
            s.check(!anvil.goesBy(board.peg(0)), "it goes by two");
            s.check(p.getInventory().countItem(Items.BONE) == 0, "a copy came to the pack");
            strikes(s, p, s.anvilPos());
            is(s, anvil, RING, 1, "struck");
        });
    }

    /** A copy is never an item: not lifted, not fallen, not swapped. Laying the real one by hand ends the pick and uses that one. */
    private static void boardCopy(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final Board board = board(s);
        final FakePlayer p = s.smith("anneal_a");
        steps(s, () -> {
            board.picks(anvil, p, 0);
            lifts(s, p);
            s.check(anvil.pattern().isEmpty() && p.getInventory().countItem(Items.BONE) == 0, "a copy was lifted: " + p.getMainHandItem());
        }, () -> {
            board.picks(anvil, p, 0);
            lays(s, p, Items.BONE);
            s.check(anvil.picked().isEmpty() && anvil.pattern().is(Items.BONE) && p.getMainHandItem().isEmpty(), "laid over its own copy: " + anvil.picked() + ", in the hand " + p.getMainHandItem());
        }, () -> {
            lifts(s, p);
            s.check(p.getInventory().countItem(Items.BONE) == 1, "of the one laid down came back " + p.getInventory().countItem(Items.BONE));
        }, () -> {
            board.picks(anvil, p, 1);
            lays(s, p, Items.BONE);
            s.check(anvil.picked().isEmpty() && p.getInventory().countItem(Items.FEATHER) == 0, "a copy came back from a swap");
            // with no room for the one that stands there nothing changes
            for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE));
            s.check(!board.picks(anvil, p, 1) && anvil.pattern().is(Items.BONE) && anvil.picked().isEmpty(), "with no room it was swapped for a copy");
            p.getInventory().clearContent();
            s.check(board.picks(anvil, p, 1), "with room it was not");
            s.withoutBlockDrops(() -> s.level.setBlock(s.anvilPos(), Blocks.STONE.defaultBlockState(), 3));
        }, () -> s.check(s.dropped(Items.FEATHER) == 0, "a copy fell from the anvil"));
    }

    /** A pattern that hangs there no more picks nothing, whether the board said so or not. What is begun goes on. */
    private static void boardGone(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final Board board = board(s);
        final FakePlayer p = s.smith("anneal_a");
        anvil.lay(piece(s, HOOK, 0));
        steps(s, () -> {
            board.picks(anvil, p, 1);
            anvil.gone(board.peg(0));
            picked(s, anvil, board, 1, "told that another is gone,");
            anvil.gone(board.peg(1));
            s.check(anvil.pattern().isEmpty(), "told that it is gone the anvil goes by " + anvil.pattern());
        }, () -> {
            board.picks(anvil, p, 1);
            board.hung[1] = new ItemStack(Items.BONE);
            s.check(!anvil.goesBy(board.peg(1)) && anvil.pattern().isEmpty(), "with another in its place the anvil goes by " + anvil.pattern());
            board.hung[1] = new ItemStack(Items.FEATHER);
        }, () -> {
            board.picks(anvil, p, 1);
            board.hung[1] = ItemStack.EMPTY;
            strikes(s, p, s.anvilPos());
            is(s, anvil, HOOK, 0, "struck with the peg empty");
            s.check(anvil.pattern().isEmpty(), "a copy of what is gone still stands there");
        }, () -> {
            board.picks(anvil, p, 0);
            strikes(s, p, s.anvilPos());
            is(s, anvil, HOOK, 1, "begun");
            s.level.setBlock(board.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
        }, () -> {
            strikes(s, p, s.anvilPos());
            is(s, anvil, HOOK, 2, "with the board gone");
        });
    }

    /** While one smith strikes nobody else picks for that anvil or takes its pattern down; a claim keeps them out too. */
    private static void boardSmiths(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final Board board = board(s);
        final FakePlayer a = s.smith("anneal_a");
        final FakePlayer b = s.smith("anneal_b");
        anvil.lay(piece(s, ROUGH, 0));
        steps(s, () -> {
            board.picks(anvil, a, 0);
            strikes(s, a, s.anvilPos());
            is(s, anvil, ROUGH, 1, "struck by the first");
            s.check(!board.picks(anvil, b, 1) && !anvil.mayTake(b, board.peg(0)), "another may pick, or take it down, while one strikes");
            s.check(anvil.mayTake(b, board.peg(1)), "one that is not picked may not be taken down");
            picked(s, anvil, board, 0, "after the other's click");
        }, () -> {
            s.use(a, s.anvilPos(), Direction.UP);
            s.check(board.picks(anvil, b, 1), "the second could not pick once the first was done");
            Rows.bar(a);
            s.check(!board.picks(anvil, a, 0), "one whom a claim keeps out picked");
            picked(s, anvil, board, 1, "at the end");
        });
    }

    /** Saved, loaded and shown to a client it says where it was picked; an anvil set down elsewhere has forgotten it. */
    private static void boardSaved(final Scene s) {
        final AnvilEntity anvil = bare(s);
        final Board board = board(s);
        board.picks(anvil, s.smith("anneal_a"), 1);
        final CompoundTag saved = anvil.saveWithFullMetadata(s.level.registryAccess());
        final AnvilEntity same = (AnvilEntity) BlockEntity.loadStatic(s.anvilPos(), anvil.getBlockState(), saved, s.level.registryAccess());
        picked(s, same, board, 1, "loaded again");
        final AnvilEntity seen = (AnvilEntity) anvil.getType().create(anvil.getBlockPos(), anvil.getBlockState());
        seen.onDataPacket(null, (ClientboundBlockEntityDataPacket) anvil.getUpdatePacket(), s.level.registryAccess());
        picked(s, seen, board, 1, "on a client");
        final AnvilEntity moved = (AnvilEntity) BlockEntity.loadStatic(s.anvilPos().above(), anvil.getBlockState(), saved, s.level.registryAccess());
        s.check(moved.pattern().isEmpty() && moved.picked().isEmpty(), "set down elsewhere it goes by " + moved.pattern());
        // set down again where it stood, with its board there and then with the board gone
        again(s, saved);
        s.later(3, () -> {
            picked(s, (AnvilEntity) s.level.getBlockEntity(s.anvilPos()), board, 1, "set down again");
            s.level.setBlock(board.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
            again(s, saved);
            s.later(3, () -> {
                final ItemStack left = ((AnvilEntity) s.level.getBlockEntity(s.anvilPos())).pattern();
                s.check(left.isEmpty(), "set down again with its board gone it goes by " + left);
                s.ok("");
            });
        });
    }

    private static void again(final Scene s, final CompoundTag saved) {
        final BlockState anvil = s.level.getBlockState(s.anvilPos());
        s.level.removeBlock(s.anvilPos(), false);
        s.level.setBlock(s.anvilPos(), anvil, 3);
        s.level.getBlockEntity(s.anvilPos()).loadWithComponents(saved, s.level.registryAccess());
    }

    // ---- over a restart: with the rows restart-before and restart-after

    private static BlockPos kept(final Scene s) {
        return s.at.offset(-3, 0, 0);
    }

    static void leavesStanding(final Scene s) {
        s.level.setBlock(kept(s), AnnealBlocks.SMITHS_ANVIL.get().defaultBlockState(), 3);
        final AnvilEntity anvil = (AnvilEntity) s.level.getBlockEntity(kept(s));
        anvil.setPattern(new ItemStack(Items.FEATHER), Direction.EAST);
    }

    static void findsStanding(final Scene s) {
        final AnvilEntity anvil = (AnvilEntity) s.level.getBlockEntity(kept(s));
        s.check(anvil.pattern().is(Items.FEATHER) && anvil.side() == Direction.EAST, "after a restart there stands " + anvil.pattern() + " to the " + anvil.side());
        anvil.lay(piece(s, HOOK, 0));
        strikes(s, s.smith("anneal_c"), kept(s));
        is(s, anvil, RING, 1, "struck after a restart");
    }
}
