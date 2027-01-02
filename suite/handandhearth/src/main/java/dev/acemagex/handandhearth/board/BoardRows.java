package dev.acemagex.handandhearth.board;

import static dev.acemagex.handandhearth.test.Acts.fallen;
import static dev.acemagex.handandhearth.test.Acts.hand;
import static dev.acemagex.handandhearth.test.Acts.of;
import static dev.acemagex.handandhearth.test.Acts.sneaking;
import static dev.acemagex.handandhearth.test.Acts.sweep;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.test.Acts;
import dev.acemagex.handandhearth.test.Scene;
import dev.acemagex.heddle.api.PatternPeg;
import dev.acemagex.heddle.api.PatternStation;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The server rows of the pattern board. Its station is a bell that goes by bones and feathers, so that none of another mod is needed. */
public final class BoardRows {

    private static final int SEEN = 25;

    private BoardRows() {
    }

    public static void all(final Map<String, Consumer<Scene>> rows) {
        rows.put("board-hangs", BoardRows::hangs);
        rows.put("board-picks", BoardRows::picks);
        rows.put("board-nearest", BoardRows::nearest);
        rows.put("board-falls", BoardRows::falls);
        rows.put("board-guards", BoardRows::guards);
        rows.put("board-seeks", BoardRows::seeks);
        rows.put("board-places", BoardRows::places);
        rows.put("board-restart-before", BoardRows::before);
        rows.put("board-restart-after", BoardRows::after);
        rows.put("board-moved", BoardRows::moved);
    }

    /** A bell that goes by a pattern. */
    private static final class Station extends BellBlockEntity implements PatternStation {
        private PatternPeg from;
        private boolean refuses;
        private int asked;

        private Station(final BlockPos pos, final BlockState state) {
            super(pos, state);
        }

        @Override
        public boolean takes(final ItemStack pattern) {
            return pattern.is(Items.BONE) || pattern.is(Items.FEATHER);
        }

        @Override
        public boolean pick(final ServerPlayer player, final PatternPeg peg, final ItemStack pattern) {
            asked++;
            if (refuses) return false;
            from = peg;
            return true;
        }

        @Override
        public boolean mayTake(final ServerPlayer player, final PatternPeg peg) {
            return !refuses || !goesBy(peg);
        }

        @Override
        public boolean goesBy(final PatternPeg peg) {
            return peg.equals(from);
        }

        @Override
        public void gone(final PatternPeg peg) {
            if (goesBy(peg)) from = null;
        }
    }

    private static Station station(final Scene s, final BlockPos pos) {
        final BlockState bell = Blocks.BELL.defaultBlockState();
        s.level.setBlock(pos, bell, 3);
        final Station out = new Station(pos, bell);
        s.level.setBlockEntity(out);
        return out;
    }

    /** One that stands on its feet and is looked at from the south, where the row's hands stand. */
    private static BoardEntity board(final Scene s, final BlockPos pos) {
        s.level.setBlock(pos, HearthBlocks.PATTERN_BOARD.get().defaultBlockState().setValue(BoardBlock.FACING, Direction.SOUTH).setValue(BoardBlock.STANDING, true), 3);
        return at(s, pos);
    }

    private static BoardEntity at(final Scene s, final BlockPos pos) {
        s.check(s.level.getBlockEntity(pos) instanceof BoardEntity, "no board at " + pos + " but " + s.level.getBlockState(pos));
        return (BoardEntity) s.level.getBlockEntity(pos);
    }

    private static PatternPeg peg(final BoardEntity here, final int peg) {
        return new PatternPeg(here.getBlockPos(), peg);
    }

    private static Use use(final BoardEntity here, final ServerPlayer p, final int peg) {
        return new Use(p, new SurfaceId(BoardEntity.ASKER, here.getBlockPos()), "peg_" + peg, Use.Phase.PRESS);
    }

    /** One click on a peg, as Helve hands it on; what the hand holds after it. */
    private static ItemStack press(final BoardEntity here, final ServerPlayer p, final int peg) {
        final Use use = use(here, p, peg);
        here.beforeUse(use);
        if (here.mayUse(use).yes()) here.used(use);
        here.used(use.at(Use.Phase.END));
        return p.getMainHandItem();
    }

    private static String why(final BoardEntity here, final ServerPlayer p, final int peg) {
        final Answer a = here.mayUse(use(here, p, peg));
        return a.yes() ? "yes" : a.reason().map(BoardRows::key).orElse("no");
    }

    private static String key(final Component line) {
        return line.getContents() instanceof final TranslatableContents t ? t.getKey() : line.getString();
    }

    private static List<String> words(final BoardEntity here, final Scene s, final int peg) {
        return here.look(hand(s, ItemStack.EMPTY), "peg_" + peg).words().stream().map(BoardRows::key).toList();
    }

    private static void hung(final Scene s, final BoardEntity here, final String when, final Item... items) {
        for (int k = 0; k < Pegs.COUNT; k++) {
            final Item want = k < items.length ? items[k] : Items.AIR;
            s.check(here.hangs(k).is(want) && here.hangs(k).getCount() <= 1, when + " at peg " + k + " hangs " + here.hangs(k) + ", not " + want);
        }
    }

    // ---- by hand -------------------------------------------------------------------------------------------------------

    /** One of what is held goes to a free peg; only what the station near it goes by; it comes off by the gesture alone. */
    private static void hangs(final Scene s) {
        station(s, s.at.east(2));
        final BoardEntity here = board(s, s.at);
        s.check(press(here, hand(s, new ItemStack(Items.BONE, 2)), 0).getCount() == 1, "not one bone of two was hung up");
        s.check(press(here, hand(s, of(Items.FEATHER)), 1).isEmpty(), "no feather was hung up");
        hung(s, here, "at first", Items.BONE, Items.FEATHER);
        s.check(press(here, hand(s, of(Items.DIRT)), 2).getCount() == 1 && why(here, hand(s, of(Items.DIRT)), 2).equals("handandhearth.board.no_station"), "dirt: " + why(here, hand(s, of(Items.DIRT)), 2));
        s.check(why(here, hand(s, ItemStack.EMPTY), 2).equals("no"), "an empty hand does something at an empty peg");
        s.check(press(here, hand(s, of(Items.FEATHER)), 0).getCount() == 1, "a second was hung over the first");
        s.check(press(here, hand(s, ItemStack.EMPTY), 0).isEmpty() && press(here, sneaking(hand(s, of(Items.STICK))), 0).is(Items.STICK), "it came off without the gesture");
        hung(s, here, "after clicks that take nothing", Items.BONE, Items.FEATHER);

        final Look free = here.look(hand(s, of(Items.BONE)), "peg_2");
        s.check(free.words().isEmpty() && free.ghost().is(Items.BONE), "over a free peg a held bone shows " + free);
        s.check(here.look(hand(s, of(Items.DIRT)), "peg_2").equals(Look.NOTHING), "over a free peg held dirt shows something");
        s.check(words(here, s, 1).equals(List.of("item.minecraft.feather")), "a feather says " + words(here, s, 1));

        s.check(press(here, sneaking(hand(s, ItemStack.EMPTY)), 0).is(Items.BONE), "the bone did not come off");
        hung(s, here, "with one off", Items.AIR, Items.FEATHER);
        s.check(here.hangs(-1).isEmpty() && here.hangs(Pegs.COUNT).isEmpty(), "something hangs where there is no peg");
        s.ok("");
    }

    /** A click picks for the station, which alone decides; the last one counts, and taken down it is over. */
    private static void picks(final Scene s) {
        final Station bell = station(s, s.at.east(2));
        final BoardEntity here = board(s, s.at);
        press(here, hand(s, of(Items.BONE)), 0);
        press(here, hand(s, of(Items.FEATHER)), 1);
        s.check(bell.from == null && here.serves(0).isEmpty(), "hung up it is picked already");
        press(here, hand(s, of(Items.STICK)), 0);
        s.check(bell.goesBy(peg(here, 0)) && here.serves(0).equals(Optional.of(bell.getBlockPos())), "the bell goes by " + bell.from + " once the bone was picked");
        s.check(words(here, s, 0).equals(List.of("item.minecraft.bone", "handandhearth.board.picked")), "the picked one says " + words(here, s, 0));
        press(here, hand(s, ItemStack.EMPTY), 1);
        s.check(bell.goesBy(peg(here, 1)) && here.serves(1).isPresent() && here.serves(0).isEmpty(), "two are picked, or the first one still: " + bell.from);
        press(here, hand(s, ItemStack.EMPTY), 1);
        s.check(bell.goesBy(peg(here, 1)) && here.serves(1).isPresent(), "a second click ended it");

        bell.refuses = true;
        final int asked = bell.asked;
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(bell.asked == asked + 1 && here.serves(0).isEmpty() && here.serves(1).isPresent(), "the board shows what the station refused");
        s.check(press(here, sneaking(hand(s, ItemStack.EMPTY)), 1).isEmpty(), "it was taken down while the station keeps it");
        bell.refuses = false;
        s.check(press(here, sneaking(hand(s, ItemStack.EMPTY)), 1).is(Items.FEATHER) && bell.from == null, "taken down, the bell still goes by " + bell.from);

        press(here, hand(s, ItemStack.EMPTY), 0);
        // laid by hand at the station, say
        bell.from = null;
        s.later(2, () -> {
            s.check(here.serves(0).isEmpty(), "the board shows a pick that the station has let go");
            s.ok("");
        });
    }

    /** The nearest, of two equally near the one on the left; with none left it says so, and keeps what hangs there. */
    private static void nearest(final Scene s) {
        final Station right = station(s, s.at.east(2));
        final Station left = station(s, s.at.west(2));
        final Station far = station(s, s.at.offset(3, 0, 3));
        final BoardEntity here = board(s, s.at);
        press(here, hand(s, of(Items.BONE)), 0);
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(left.from != null && right.from == null && far.from == null, "of two equally near it is not the left one");
        s.level.setBlock(left.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(right.from != null && far.from == null, "the nearest left is not picked for");
        final Station close = station(s, s.at.east());
        // somebody is at work at the one that has it
        right.refuses = true;
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(right.from != null && close.from == null && close.asked == 0, "picked for a nearer one it was taken from a station that keeps it");
        right.refuses = false;
        close.refuses = true;
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(close.asked == 1 && right.from != null && close.from == null, "the nearer one refused it, and the one that had it lost it");
        close.refuses = false;
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(close.from != null && right.from == null && here.serves(0).equals(Optional.of(close.getBlockPos())), "one pattern serves two stations");
        for (final Station gone : List.of(close, right, far)) s.level.setBlock(gone.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
        station(s, s.at.offset(0, 0, -4));
        s.later(2, () -> {
            s.check(here.serves(0).isEmpty() && why(here, hand(s, ItemStack.EMPTY), 0).equals("handandhearth.board.no_station"), "with none within reach: " + why(here, hand(s, ItemStack.EMPTY), 0));
            s.check(words(here, s, 0).equals(List.of("item.minecraft.bone", "handandhearth.board.no_station")), "with none within reach it says " + words(here, s, 0));
            s.check(press(here, hand(s, of(Items.FEATHER)), 1).getCount() == 1, "a feather was hung up with no station near");
            s.check(press(here, sneaking(hand(s, ItemStack.EMPTY)), 0).is(Items.BONE), "the bone can't be taken down");
            s.level.setBlock(s.at.offset(0, 0, -4), Blocks.AIR.defaultBlockState(), 3);
            s.ok("");
        });
    }

    // ---- it goes, and comes back ------------------------------------------------------------------------------------------

    /** Broken, it drops each pattern once and no station goes by it; cleared away by a command it drops none. */
    private static void falls(final Scene s) {
        final Station bell = station(s, s.at.east(2));
        final BoardEntity here = board(s, s.at);
        press(here, hand(s, of(Items.BONE)), 0);
        press(here, hand(s, of(Items.FEATHER)), 5);
        press(here, hand(s, ItemStack.EMPTY), 0);
        final PatternPeg picked = bell.from;
        s.check(picked != null && picked.still(s.level, of(Items.BONE)) == StillThere.THERE && picked.still(s.level, of(Items.FEATHER)) == StillThere.GONE, "the peg does not say what hangs there");
        s.check(new PatternPeg(s.at.offset(100_000, 0, 0), 0).still(s.level, of(Items.BONE)) == StillThere.UNKNOWN, "a board where nothing is loaded is said to be gone");
        s.later(3, () -> {
            final SurfaceId id = new SurfaceId(BoardEntity.ASKER, s.at);
            s.check(HelveApi.surfaces().get(s.level, id).isPresent(), "the board has no parts");
            s.level.destroyBlock(s.at, false);
            s.check(bell.from == null && picked.still(s.level, of(Items.BONE)) == StillThere.GONE, "the bell goes by a board that is broken");
            s.check(HelveApi.surfaces().get(s.level, id).isEmpty(), "its parts are still there");
            s.later(2, () -> {
                s.check(fallen(s, i -> i.is(Items.BONE)) == 1 && fallen(s, i -> i.is(Items.FEATHER)) == 1, "of two patterns fell " + fallen(s, i -> true));
                sweep(s);
                final BoardEntity next = board(s, s.at);
                press(next, hand(s, of(Items.BONE)), 0);
                press(next, hand(s, ItemStack.EMPTY), 0);
                Clearable.tryClear(next);
                s.check(bell.from == null, "the bell goes by what a command cleared away");
                s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
                s.later(2, () -> {
                    s.check(fallen(s, i -> true) == 0, "a cleared board dropped something");
                    s.ok("");
                });
            });
        });
    }

    /** Where a claim keeps somebody out they hang nothing up, take nothing down and pick nothing. */
    private static void guards(final Scene s) {
        final Station bell = station(s, s.at.east(2));
        final BoardEntity here = board(s, s.at);
        press(here, hand(s, of(Items.BONE)), 0);
        Acts.shut(s, s.at, TouchKind.INSERT);
        s.check(press(here, hand(s, of(Items.FEATHER)), 1).getCount() == 1, "something was hung up behind a guard");
        Acts.shut(s, s.at, TouchKind.EXTRACT);
        s.check(press(here, sneaking(hand(s, ItemStack.EMPTY)), 0).isEmpty(), "something was taken down behind a guard");
        Acts.shut(s, s.at, TouchKind.INTERACT);
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(bell.asked == 0, "something was picked behind a guard");
        Acts.open();
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(bell.asked == 1, "with no guard nothing was picked");
        hung(s, here, "at the end", Items.BONE);
        s.ok("");
    }

    /** After a start it finds the station that goes by it; one that goes by an empty peg is told so. */
    private static void seeks(final Scene s) {
        final BoardEntity here = board(s, s.at);
        final Station bell = station(s, s.at.east(2));
        press(here, hand(s, of(Items.BONE)), 0);
        bell.from = peg(here, 0);
        s.later(SEEN, () -> {
            s.check(here.serves(0).isPresent(), "the board does not see that the bell goes by it");
            bell.from = peg(here, 3);
            s.later(SEEN, () -> {
                s.check(bell.from == null && here.serves(0).isEmpty(), "the bell goes by an empty peg");
                s.ok("");
            });
        });
    }

    /** Set against a wall it hangs there; on the ground it stands on its feet, its front to whoever set it up. Broken by hand it is one item. */
    private static void places(final Scene s) {
        s.level.setBlock(s.at.north(), Blocks.STONE.defaultBlockState(), 3);
        final FakePlayer p = hand(s, new ItemStack(HearthBlocks.PATTERN_BOARD.get(), 2));
        p.gameMode.useItemOn(p, s.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(s.at.north()).add(0, 0, 0.5), Direction.SOUTH, s.at.north(), false));
        final BlockState hangs = s.level.getBlockState(s.at);
        s.check(hangs.getBlock() instanceof BoardBlock && hangs.getValue(BoardBlock.FACING) == Direction.SOUTH && !hangs.getValue(BoardBlock.STANDING), "on a wall: " + hangs);
        final BlockPos ground = s.at.east(2);
        p.gameMode.useItemOn(p, s.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground.below()).add(0, 0.5, 0), Direction.UP, ground.below(), false));
        final BlockState stands = s.level.getBlockState(ground);
        s.check(stands.getBlock() instanceof BoardBlock && stands.getValue(BoardBlock.FACING) == Direction.SOUTH && stands.getValue(BoardBlock.STANDING), "on the ground: " + stands);
        // the wall may go: it stays where it is
        s.level.setBlock(s.at.north(), Blocks.AIR.defaultBlockState(), 3);
        s.later(2, () -> {
            s.check(s.level.getBlockState(s.at).getBlock() instanceof BoardBlock, "it fell with its wall");
            p.gameMode.destroyBlock(s.at);
            s.later(2, () -> {
                s.check(fallen(s, i -> i.is(HearthBlocks.PATTERN_BOARD.get().asItem())) == 1, "broken by hand it gave " + fallen(s, i -> true));
                s.ok("");
            });
        });
    }

    // ---- a restart -------------------------------------------------------------------------------------------------------

    private static BlockPos kept(final Scene s) {
        return Scene.place(s.level, 204);
    }

    private static void before(final Scene s) {
        final BlockPos pos = kept(s);
        s.level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        station(s, pos.east());
        final BoardEntity here = board(s, pos);
        press(here, hand(s, of(Items.BONE)), 0);
        press(here, hand(s, of(Items.FEATHER)), 4);
        hung(s, here, "before the restart", Items.BONE, Items.AIR, Items.AIR, Items.AIR, Items.FEATHER);
        s.until(1200, () -> !s.level.getChunkAt(pos).isUnsaved(), "the chunk to be saved", () -> s.ok(""));
    }

    private static void after(final Scene s) {
        final BoardEntity here = at(s, kept(s));
        hung(s, here, "after a restart", Items.BONE, Items.AIR, Items.AIR, Items.AIR, Items.FEATHER);
        s.check(HelveApi.surfaces().get(s.level, new SurfaceId(BoardEntity.ASKER, kept(s))).isPresent(), "its parts are not there again");
        s.ok("");
    }

    // ---- with Create -------------------------------------------------------------------------------------------------------

    /** Lifted by a mechanical piston it arrives with its patterns, drops none, and the pick is over. {@code testing/create.json} runs it, with Create's jar. */
    private static void moved(final Scene s) {
        s.check(ModList.get().isLoaded("create"), "Create is not loaded");
        final Station bell = station(s, s.at.offset(2, 2, 0));
        final BoardEntity here = board(s, s.at.above(2));
        press(here, hand(s, of(Items.BONE)), 0);
        press(here, hand(s, of(Items.FEATHER)), 1);
        press(here, hand(s, ItemStack.EMPTY), 0);
        s.check(bell.from != null, "nothing is picked");
        set(s, s.at, "create:piston_extension_pole[facing=up]");
        set(s, s.at.above(), "create:mechanical_piston[facing=up,axis_along_first=true]");
        // which way it turns decides whether it goes up: the other motor is tried where the first one does nothing
        set(s, s.at.offset(1, 1, 0), "create:creative_motor[facing=west]");
        s.later(100, () -> {
            if (s.level.getBlockEntity(s.at.above(2)) instanceof BoardEntity) {
                s.level.setBlock(s.at.offset(1, 1, 0), Blocks.AIR.defaultBlockState(), 3);
                set(s, s.at.offset(-1, 1, 0), "create:creative_motor[facing=east]");
            }
            s.until(400, () -> s.level.getBlockEntity(s.at.above(3)) instanceof BoardEntity, "the board to arrive one block higher", () -> s.later(SEEN, () -> {
                final BoardEntity there = at(s, s.at.above(3));
                hung(s, there, "moved", Items.BONE, Items.FEATHER);
                s.check(bell.from == null && there.serves(0).isEmpty(), "the bell goes by a board that moved: " + bell.from);
                s.check(fallen(s, i -> i.is(Items.BONE) || i.is(Items.FEATHER)) == 0, "patterns fell on the way");
                press(there, hand(s, ItemStack.EMPTY), 1);
                s.check(bell.goesBy(peg(there, 1)), "where it arrived nothing can be picked");
                for (final BlockPos p : BlockPos.betweenClosed(s.at.offset(-1, 0, 0), s.at.offset(2, 3, 0))) if (!(s.level.getBlockEntity(p) instanceof BoardEntity)) s.level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                s.ok("");
            }));
        });
    }

    /** By a command: nothing here knows Create's classes. */
    private static void set(final Scene s, final BlockPos pos, final String block) {
        s.level.getServer().getCommands().performPrefixedCommand(s.level.getServer().createCommandSourceStack(), "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
        final BlockEntity there = s.level.getBlockEntity(pos);
        s.check(!s.level.getBlockState(pos).isAir(), "no " + block + " at " + pos + ": " + there);
    }
}
