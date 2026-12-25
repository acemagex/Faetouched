package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.run.Sessions;
import dev.acemagex.stint.work.WorkpiecesImpl;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

/**
 * Stint 0.14.0's rows for a stint that makes something: several inputs drawn at once and a result given once, whatever comes
 * between. The files are {@code stint:test/craft} (on a lodestone, which stays) and {@code stint:test/craft_taken} (on a
 * target block, which is taken); since 0.19.0 also {@code stint:test/worked_from} and {@code worked_kept}, on a workpiece placed
 * from a log. Run and logged as {@link CarveRows}' are. Internal: test only.
 */
final class CraftRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<String> ROWS = List.of("craft-make", "craft-full", "craft-lacking", "craft-kept", "craft-refused", "craft-side", "craft-tall", "craft-reset", "craft-session", "craft-station", "craft-placed", "craft-own-pay", "craft-unpaid");
    private static final ResourceLocation CRAFT = ResourceLocation.fromNamespaceAndPath("stint", "test/craft");
    private static final ResourceLocation TAKEN = ResourceLocation.fromNamespaceAndPath("stint", "test/craft_taken");
    private static final ResourceLocation WORKED_FROM = ResourceLocation.fromNamespaceAndPath("stint", "test/worked_from");
    private static final ResourceLocation WORKED_KEPT = ResourceLocation.fromNamespaceAndPath("stint", "test/worked_kept");
    /** {@code craft-placed}'s place: the next ones after the older rows' are the ear's. */
    private static final int PLACED_SLOT = 50;
    private static final UUID SECOND = UUID.fromString("5717a7e5-0000-4000-8000-00000000c4e8");
    private static boolean listening;
    private static boolean cancelBreaking;
    /** Run once inside the next break. */
    private static Runnable onBreak;
    /** Run once inside the next made notice. */
    private static Runnable inside;
    private static int made;
    private static String spent = "";

    private CraftRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, row.equals("craft-placed") ? PLACED_SLOT : 33 + at);
        // the rows count dropped items, which are found only once the place's chunk keeps its entities
        CarveRows.once(row, () -> level.isPositionEntityTicking(pos), () -> check(level, row, pos));
        return true;
    }

    private static String check(final ServerLevel level, final String row, final BlockPos pos) {
        if (!level.isPositionEntityTicking(pos)) return "the place keeps no entities, so no dropped item could be counted";
        listen();
        made = 0;
        spent = "";
        try {
            return switch (row) {
                case "craft-make" -> make(level, pos);
                case "craft-full" -> full(level, pos);
                case "craft-lacking" -> lacking(level, pos);
                case "craft-kept" -> kept(level, pos);
                case "craft-refused" -> refused(level, pos);
                case "craft-side" -> side(level, pos);
                case "craft-tall" -> tall(level, pos);
                case "craft-reset" -> reset(level, pos);
                case "craft-station" -> station(level, pos);
                case "craft-placed" -> placed(level, pos);
                case "craft-own-pay" -> ownPay(level, pos);
                case "craft-unpaid" -> unpaid(level, pos);
                default -> session(level, pos);
            };
        } catch (final RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            return "threw " + ex;
        } finally {
            inside = null;
            onBreak = null;
            cancelBreaking = false;
            TestName.unpaid = false;
            TestName.ends = null;
        }
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, e -> {
            if (!e.process().equals(CRAFT) && !e.process().equals(TAKEN) && !e.process().equals(WORKED_FROM) && !e.process().equals(WORKED_KEPT)) return;
            spent = e.consumedItems().stream().map(ItemStack::toString).sorted().toList().toString();
            if (e.process().equals(TAKEN)) return;
            made++;
            final Runnable now = inside;
            inside = null;
            if (now != null) now.run();
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
            if (cancelBreaking) e.setCanceled(true);
            final Runnable now = onBreak;
            onBreak = null;
            if (now != null) now.run();
        });
    }

    // ---- the stand-in, its things and the count ----------------------------------------------------------------------

    static FakePlayer player(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.6));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    /** What the craft takes: two planks of any wood, one of oak, and a stick that comes back. The oak lies first. */
    private static void supply(final FakePlayer p) {
        p.getInventory().setItem(0, new ItemStack(Items.OAK_PLANKS, 2));
        p.getInventory().setItem(1, new ItemStack(Items.BIRCH_PLANKS));
        p.getInventory().setItem(2, new ItemStack(Items.STICK));
    }

    private static int held(final FakePlayer p, final Item item) {
        return p.getInventory().countItem(item);
    }

    /** The items of a kind lying round a place, taken away as they are counted. */
    private static int lying(final ServerLevel level, final BlockPos pos, final Item item) {
        int n = 0;
        for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5))) {
            if (!e.getItem().is(item)) continue;
            n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    private static Optional<Rec> rec(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().file().at(level.dimension(), pos);
    }

    /** The stint begun on a block, its record; throws when there is none, since every row starts from it. */
    private static Rec begin(final ServerLevel level, final FakePlayer p, final BlockPos pos) {
        CarveRows.mark(Stint.engine(), p, pos, Direction.SOUTH);
        return rec(level, pos).orElseThrow(() -> new IllegalStateException("no stint began: " + CarveRows.lastStart));
    }

    private static void act(final FakePlayer p, final Rec r, final String step) {
        act(p, r, step, 1);
    }

    private static void act(final FakePlayer p, final Rec r, final String step, final double score) {
        Stint.engine().act(p, r.identity(), step, new TestOpen.Score(score));
    }

    private static int drawn(final Rec r) {
        return r.inputs.stream().mapToInt(in -> in.stack().getCount()).sum();
    }

    /** What a finished craft leaves, wherever it is counted: a sword, three strings and the stick, and none of the planks. */
    private static String counts(final int sword, final int string, final int stick, final int planks) {
        return sword == 1 && string == 3 && stick == 1 && planks == 0 ? null
                : sword + " sword(s) of 1, " + string + " string of 3, " + stick + " stick(s) of 1, " + planks + " planks of 0";
    }

    private static String inHand(final FakePlayer p) {
        return counts(held(p, Items.WOODEN_SWORD), held(p, Items.STRING), held(p, Items.STICK), held(p, Items.OAK_PLANKS) + held(p, Items.BIRCH_PLANKS));
    }

    // ---- the rows ------------------------------------------------------------------------------------------------------

    /** Inputs drawn at once, read by a rule and by an outcome, told to listeners, and paid for once. */
    private static String make(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        supply(p);
        final Rec r = begin(level, p, pos);
        // the oak lies first: "any planks" choosing before "oak planks" would leave none for it
        if (drawn(r) != 4 || !p.getInventory().isEmpty()) return "the step drew " + drawn(r) + " of 4 items: " + r.inputs;
        act(p, r, "lay");
        if (r.steps.get(2).state != StepState.PENDING || r.steps.get(2).data == null) return "the next step, which needs the oak in the input named grip, did not begin";
        inside = () -> CarveRows.mark(Stint.engine(), p, pos, Direction.SOUTH);
        act(p, r, "work");
        if (inside != null || made != 1) return "what was made was told " + made + " times, not once";
        if (!spent.equals("[1 minecraft:birch_planks, 1 minecraft:oak_planks, 1 minecraft:oak_planks]")) return "listeners were told of " + spent;
        if (rec(level, pos).filter(x -> x == r).isPresent()) return "the stint did not end";
        final String wrong = inHand(p);
        if (wrong != null) return wrong;
        for (final ItemStack s : p.getInventory().items) {
            if (!s.is(Items.WOODEN_SWORD)) continue;
            final var name = s.get(DataComponents.CUSTOM_NAME);
            return name != null && name.getString().equals("oak_planks") ? null : "the outcome did not read the input named wood: the sword is called " + name;
        }
        return "no sword";
    }

    /** With no room, all of it lies at the player's feet, once. */
    private static String full(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        supply(p);
        final Rec r = begin(level, p, pos);
        act(p, r, "lay");
        for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
        act(p, r, "work");
        if (held(p, Items.WOODEN_SWORD) != 0) return "the inventory was not full, so this shows nothing";
        return counts(lying(level, pos, Items.WOODEN_SWORD), lying(level, pos, Items.STRING), lying(level, pos, Items.STICK), lying(level, pos, Items.OAK_PLANKS));
    }

    /** One plank short, nothing is drawn; with it, a touch draws all. */
    private static String lacking(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        supply(p);
        p.getInventory().setItem(1, ItemStack.EMPTY);
        final Rec r = begin(level, p, pos);
        if (drawn(r) != 0 || held(p, Items.OAK_PLANKS) != 2 || held(p, Items.STICK) != 1) return "a plank short, the step drew " + drawn(r) + " item(s)";
        p.getInventory().setItem(1, new ItemStack(Items.BIRCH_PLANKS));
        CarveRows.mark(Stint.engine(), p, pos, Direction.SOUTH);
        if (drawn(r) != 4 || !p.getInventory().isEmpty()) return "with all of it, a touch drew " + drawn(r) + " of 4 items";
        act(p, r, "lay");
        act(p, r, "work");
        return inHand(p);
    }

    /** Left halfway, and saved and read again: the inputs wait, named, for whoever goes on. Reset: they lie at the target. */
    private static String kept(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        final Engine e = Stint.engine();
        FakePlayer p = player(level, pos);
        supply(p);
        final Rec before = begin(level, p, pos);
        Sessions.activity(p, before.identity().asKey()).ifPresent(Activity::end);
        if (e.sessions().holds(p, before)) return "the player did not leave, so this shows nothing";
        if (held(p, Items.STICK) != 0 || lying(level, pos, Items.STICK) != 0) return "leaving gave the inputs back";
        final RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        e.file().put(Rec.load(before.save(ops), ops));
        p = second(level, pos);
        final Rec r = begin(level, p, pos);
        if (r == before || drawn(r) != 4) return "after a load the record holds " + drawn(r) + " of 4 items";
        act(p, r, "lay");
        act(p, r, "work");
        String wrong = inHand(p);
        if (wrong != null) return "gone on with by another player after a load: " + wrong;
        p.getInventory().clearContent();
        supply(p);
        final Rec again = begin(level, p, pos);
        if (drawn(again) != 4) return "a second stint drew " + drawn(again) + " of 4 items";
        e.end(again, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        final int planks = lying(level, pos, Items.OAK_PLANKS) + lying(level, pos, Items.BIRCH_PLANKS);
        final int sticks = lying(level, pos, Items.STICK);
        if (planks != 3 || sticks != 1 || !p.getInventory().isEmpty()) return "a reset left " + planks + " of 3 planks and " + sticks + " of 1 stick at the target";
        return made == 1 ? null : "a reset made something";
    }

    /** A target that would not break gives no result and takes nothing; once it breaks, it does both. */
    private static String refused(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.TARGET.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        p.getInventory().setItem(0, new ItemStack(Items.STICK));
        Rec r = begin(level, p, pos);
        if (drawn(r) != 1) return "the step drew " + drawn(r) + " of 1 stick";
        cancelBreaking = true;
        act(p, r, "work");
        cancelBreaking = false;
        if (level.getBlockState(pos).isAir()) return "the block broke, so this shows nothing";
        if (held(p, Items.BOWL) != 0 || held(p, Items.STICK) != 1) return "a target left standing gave " + held(p, Items.BOWL) + " bowl(s), and " + held(p, Items.STICK) + " of 1 stick came back";
        r = begin(level, p, pos);
        act(p, r, "work");
        if (!level.getBlockState(pos).isAir()) return "the block did not break the second time";
        return held(p, Items.BOWL) == 1 && held(p, Items.STICK) == 0 ? null : "a target taken gave " + held(p, Items.BOWL) + " bowl(s) of 1, with " + held(p, Items.STICK) + " stick(s) left";
    }

    /** Two stations side by side are two targets: each has its own player, and one done leaves the other. */
    private static String side(final ServerLevel level, final BlockPos pos) {
        final BlockPos next = pos.east();
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(next, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer a = player(level, pos);
        final FakePlayer b = second(level, next);
        supply(a);
        supply(b);
        final Rec one = begin(level, a, pos);
        final Rec two = begin(level, b, next);
        if (one == two || drawn(one) != 4 || drawn(two) != 4) return "two blocks side by side are not two stints: " + CarveRows.lastStart;
        act(a, one, "lay");
        act(a, one, "work");
        String wrong = inHand(a);
        if (wrong != null) return "the first: " + wrong;
        if (rec(level, next).filter(x -> x == two).isEmpty() || !Stint.engine().sessions().holds(b, two)) return "the first one's end took the second along";
        act(b, two, "lay");
        act(b, two, "work");
        wrong = inHand(b);
        return wrong == null ? null : "the second: " + wrong;
    }

    /** A tall piece, whose upper half goes with its lower: taken whole, so it gives its result. */
    private static String tall(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        final WorkpieceResult put = WorkpiecesImpl.INSTANCE.placeFrom(p, pos, Direction.UP, new ItemStack(Items.OAK_LOG), true, Optional.empty());
        if (put != WorkpieceResult.DONE) return "the tall piece did not place: " + put;
        p.getInventory().setItem(0, new ItemStack(Items.STICK));
        Stint.engine().begin(p, ResourceLocation.fromNamespaceAndPath("stint", "test/tall_piece"), new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        final Optional<Rec> r = rec(level, pos);
        if (r.isEmpty() || r.get().target.members().size() != 2 || drawn(r.get()) != 1) return "no stint began on both its blocks";
        act(p, r.get(), "work");
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return "the piece still stands, so this shows nothing";
        // its two blocks are one piece, placed from one log (0.19.0)
        if (!spent.equals("[1 minecraft:oak_log, 1 minecraft:stick]")) return "of a tall piece taken listeners were told of " + spent;
        return held(p, Items.BOWL) == 1 && held(p, Items.STICK) == 0 ? null : "a tall piece taken gave " + held(p, Items.BOWL) + " bowl(s) of 1, and " + held(p, Items.STICK) + " stick(s) came back";
    }

    /** Reset from inside the break, a stint makes nothing; begun again from inside the made notice, the new one keeps what it drew. */
    private static String reset(final ServerLevel level, final BlockPos pos) {
        final Engine e = Stint.engine();
        level.setBlock(pos, Blocks.TARGET.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        p.getInventory().setItem(0, new ItemStack(Items.STICK));
        final Rec r = begin(level, p, pos);
        onBreak = () -> e.end(r, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        act(p, r, "work");
        if (onBreak != null) return "nothing broke, so this shows nothing";
        final int sticks = held(p, Items.STICK) + lying(level, pos, Items.STICK);
        if (held(p, Items.BOWL) != 0 || sticks != 1) return "reset inside the break it gave " + held(p, Items.BOWL) + " bowl(s) of 0, with " + sticks + " of 1 stick back";
        final BlockPos other = pos.east(2);
        level.setBlock(other, Blocks.LODESTONE.defaultBlockState(), 3);
        p.getInventory().clearContent();
        supply(p);
        final Rec first = begin(level, p, other);
        act(p, first, "lay");
        inside = () -> {
            e.end(first, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
            supply(p);
            CarveRows.mark(e, p, other, Direction.SOUTH);
        };
        act(p, first, "work");
        if (inside != null) return "nothing was made, so this shows nothing";
        final Optional<Rec> again = rec(level, other);
        if (again.isEmpty() || again.get().released || drawn(again.get()) != 4) return "a stint begun inside the made notice lost what it drew: " + again.map(CraftRows::drawn);
        return inHand(p);
    }

    /**
     * A station is broken by hand: not under the player at it, by them even with nothing laid in, and by anyone once they
     * left, when what was laid in lies there once. A break something stops leaves the stint. What is harvested stays shut.
     */
    private static String station(final ServerLevel level, final BlockPos pos) {
        final Engine e = Stint.engine();
        final BlockPos worked = pos.east(2);
        final BlockPos taken = pos.west(2);
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(worked, Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(taken, Blocks.TARGET.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        final FakePlayer q = second(level, pos);
        final Rec empty = begin(level, p, pos);
        if (drawn(empty) != 0) return "a player with nothing laid in " + drawn(empty) + " item(s)";
        q.gameMode.destroyBlock(pos);
        if (level.getBlockState(pos).isAir()) return "another player broke the station under the one at it";
        cancelBreaking = true;
        p.gameMode.destroyBlock(pos);
        cancelBreaking = false;
        if (level.getBlockState(pos).isAir()) return "the break went through, so this shows nothing";
        CarveRows.later("craft-station", 2, () -> {
            if (rec(level, pos).filter(x -> x == empty).isEmpty()) return "a break that was stopped ended the stint";
            p.gameMode.destroyBlock(pos);
            if (!level.getBlockState(pos).isAir()) return "the player at a station with nothing laid in could not break it";
            p.getInventory().setItem(0, new ItemStack(Items.STICK));
            begin(level, p, taken);
            p.gameMode.destroyBlock(taken);
            if (level.getBlockState(taken).isAir()) return "a target its stint harvests was broken by hand";
            p.getInventory().clearContent();
            supply(p);
            final Rec r = begin(level, p, worked);
            if (drawn(r) != 4) return "the step drew " + drawn(r) + " of 4 items";
            Sessions.activity(p, r.identity().asKey()).ifPresent(Activity::end);
            if (e.sessions().holds(p, r)) return "the player did not leave, so this shows nothing";
            q.gameMode.destroyBlock(worked);
            if (!level.getBlockState(worked).isAir()) return "a station nobody is at could not be broken";
            CarveRows.later("craft-station", 2, () -> {
                if (rec(level, pos).isPresent() || rec(level, worked).isPresent()) return "a broken station's stint stayed";
                final int planks = lying(level, worked, Items.OAK_PLANKS) + lying(level, worked, Items.BIRCH_PLANKS);
                final int sticks = lying(level, worked, Items.STICK);
                return planks == 3 && sticks == 1 ? null : "the broken station left " + planks + " of 3 planks and " + sticks + " of 1 stick";
            });
            return CarveRows.GOING_ON;
        });
        return CarveRows.GOING_ON;
    }

    /**
     * A stint that leaves its target standing may pay with it (a tree that falls): while it pays, another mod's outcome may
     * take the target for the player it pays, and for nobody else; before that, and where the stint harvests, nobody's may.
     */
    private static String ownPay(final ServerLevel level, final BlockPos pos) {
        final BlockPos taken = pos.east(2);
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(taken, Blocks.TARGET.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        final FakePlayer q = second(level, pos);
        supply(p);
        final Rec r = begin(level, p, pos);
        act(p, r, "lay");
        if (mayTake(level, p, pos)) return "an outcome might take the target before its stint paid";
        final boolean[] let = new boolean[3];
        inside = () -> {
            let[0] = mayTake(level, p, pos);
            let[1] = mayTake(level, q, pos);
            let[2] = mayTake(level, p, pos, GameCauses.EXPLOSION);
        };
        act(p, r, "work");
        if (inside != null) return "nothing was made, so this shows nothing";
        if (!let[0]) return "an outcome could not take the target for the player its stint paid";
        if (let[1]) return "an outcome might take the target for a player its stint did not pay";
        if (let[2]) return "a blast might take the target while its stint paid";
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(Items.STICK));
        final Rec harvested = begin(level, p, taken);
        onBreak = () -> let[1] = mayTake(level, p, taken);
        act(p, harvested, "work");
        if (onBreak != null) return "nothing broke, so this shows nothing";
        return let[1] ? "an outcome might take a target its stint harvests" : null;
    }

    /** A stint whose own pay could not be taken is not over: nothing is made and nothing spent, and the next touch pays it, once. Ended by the outcome that could not be taken, it makes nothing and gives all back. */
    private static String unpaid(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer p = player(level, pos);
        supply(p);
        final Rec r = begin(level, p, pos);
        act(p, r, "lay");
        TestName.unpaid = true;
        act(p, r, "work");
        if (TestName.unpaid) return "no yield ran, so this shows nothing";
        if (rec(level, pos).filter(x -> x == r).isEmpty()) return "a stint that was not paid is over";
        if (drawn(r) != 4) return "a stint that was not paid holds " + drawn(r) + " of the 4 items laid in";
        if (made != 0 || held(p, Items.WOODEN_SWORD) != 0 || held(p, Items.STICK) != 0) return "a stint that was not paid gave something";
        CarveRows.mark(Stint.engine(), p, pos, Direction.SOUTH);
        if (rec(level, pos).isPresent()) return "the next touch did not pay it: " + CarveRows.lastStart;
        if (made != 1) return "it was paid " + made + " times, not once";
        final String paid = inHand(p);
        if (paid != null) return paid;
        final BlockPos other = pos.east(2);
        level.setBlock(other, Blocks.LODESTONE.defaultBlockState(), 3);
        p.getInventory().clearContent();
        supply(p);
        final Rec over = begin(level, p, other);
        act(p, over, "lay");
        TestName.unpaid = true;
        TestName.ends = () -> Stint.engine().end(over, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        act(p, over, "work");
        if (rec(level, other).isPresent()) return "ended by its own outcome it is not over";
        final int planks = held(p, Items.OAK_PLANKS) + held(p, Items.BIRCH_PLANKS);
        if (made != 1 || held(p, Items.WOODEN_SWORD) != 0) return "not paid and ended at once it made something";
        return planks == 3 && held(p, Items.STICK) == 1 ? null : "not paid and ended at once it gave back " + planks + " of 3 planks and " + held(p, Items.STICK) + " of 1 stick";
    }

    /** Stint's own answer to another mod's outcome that asks to break a block for a player. */
    private static boolean mayTake(final ServerLevel level, final FakePlayer p, final BlockPos pos) {
        return mayTake(level, p, pos, ResourceLocation.fromNamespaceAndPath("stint", "test_pay"));
    }

    private static boolean mayTake(final ServerLevel level, final FakePlayer p, final BlockPos pos, final ResourceLocation asker) {
        return Stint.engine().sessions().guard(new TouchQuery(new TouchActor.Player(p), level, pos, TouchKind.BREAK, asker, TouchOrigin.SUITE)).passed();
    }

    /** A target's own limits hold: two seconds with no act end its session and not another's, and ten blocks off end another's and not its. */
    private static String session(final ServerLevel level, final BlockPos pos) {
        final BlockPos plain = pos.east(2);
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(plain, Blocks.TARGET.defaultBlockState(), 3);
        return session(level, pos, true, () -> session(level, plain, false, () -> null));
    }

    private static String session(final ServerLevel level, final BlockPos at, final boolean own, final java.util.function.Supplier<String> next) {
        final Engine e = Stint.engine();
        final String which = own ? "the target with its own limits" : "the target with none";
        final FakePlayer p = player(level, at);
        final Rec r = begin(level, p, at);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 10.5, 180F, 0F);
        ticks(p, 20);
        if (e.sessions().holds(p, r) != own) return which + (own ? " lost" : " kept") + " its player ten blocks away";
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.6, 180F, 0F);
        CarveRows.mark(e, p, at, Direction.SOUTH);
        if (!e.sessions().holds(p, r)) return which + " did not take its player back: " + CarveRows.lastStart;
        // idle time goes by the server's clock, so it has to pass
        CarveRows.later("craft-session", 60, () -> {
            ticks(p, 20);
            if (e.sessions().holds(p, r) == own) return which + (own ? " kept" : " lost") + " a player who did nothing for three seconds";
            return next.get();
        });
        return CarveRows.GOING_ON;
    }

    /**
     * 0.19.0: what a piece was placed from is read by its stint's rules from the start to the end, though the harvest takes the
     * piece before the outcomes run; the made notice counts it among what was used up, once the piece is gone and not while it
     * stands; and nobody gets it back, whether the stint completes or fails.
     */
    private static String placed(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        String wrong = worked(level, p, pos, WORKED_FROM, 1);
        if (wrong != null) return "a piece taken: " + wrong;
        if (!level.getBlockState(pos).isAir()) return "the piece was not taken, so this shows nothing";
        if (made != 1 || !spent.equals("[1 minecraft:birch_log]")) return "of a piece taken listeners were told " + made + " time(s), of " + spent;
        wrong = called(p, Items.BOWL);
        if (wrong != null) return "a piece taken: " + wrong;
        final BlockPos kept = pos.east(2);
        p.getInventory().clearContent();
        wrong = worked(level, p, kept, WORKED_KEPT, 1);
        if (wrong != null) return "a piece left standing: " + wrong;
        if (WorkpiecesImpl.INSTANCE.placedFrom(level, kept).isEmpty()) return "the piece left standing is gone, so this shows nothing";
        if (made != 2 || !spent.equals("[]")) return "of a piece left standing listeners were told " + made + " time(s) of 2, of " + spent;
        wrong = called(p, Items.BOWL);
        if (wrong != null) return "a piece left standing: " + wrong;
        final BlockPos ruined = pos.west(2);
        p.getInventory().clearContent();
        wrong = worked(level, p, ruined, WORKED_FROM, -1);
        if (wrong != null) return "a piece ruined: " + wrong;
        if (made != 2 || held(p, Items.BOWL) != 0) return "a ruined piece made something";
        wrong = called(p, Items.STICK);
        return wrong == null ? null : "what a ruined piece leaves: " + wrong;
    }

    /** A piece placed from a birch log, worked once under a file with this score; then no log may be left anywhere. */
    private static String worked(final ServerLevel level, final FakePlayer p, final BlockPos at, final ResourceLocation file, final double score) {
        final ItemStack logs = new ItemStack(Items.BIRCH_LOG);
        final WorkpieceResult put = WorkpiecesImpl.INSTANCE.placeFrom(p, at, Direction.UP, logs, false, Optional.empty());
        if (put != WorkpieceResult.DONE || !logs.isEmpty()) return "it did not place: " + put;
        Stint.engine().begin(p, file, new Touched.Block(at, Direction.SOUTH, Vec3.atCenterOf(at)));
        final Optional<Rec> r = rec(level, at);
        if (r.isEmpty()) return "no stint began on it";
        if (r.get().steps.get(1).data == null) return "its step, which needs a birch log placed, did not begin";
        if (r.get().numbers.getOrDefault("hard", 7.0) != 7) return "its number was drawn without what it was placed from: " + r.get().numbers;
        act(p, r.get(), "work", score);
        if (rec(level, at).isPresent()) return "its stint did not end";
        final int logsLeft = held(p, Items.BIRCH_LOG) + lying(level, at, Items.BIRCH_LOG);
        return logsLeft == 0 ? null : "it gave " + logsLeft + " log(s) back";
    }

    /** One of an item held, and called after the log its piece was placed from. */
    private static String called(final FakePlayer p, final Item item) {
        if (held(p, item) != 1) return held(p, item) + " of 1 " + item + " given";
        for (final ItemStack s : p.getInventory().items) {
            if (!s.is(item)) continue;
            final var name = s.get(DataComponents.CUSTOM_NAME);
            return name != null && name.getString().equals("birch_log") ? null : "the outcome did not read what the piece was placed from: the " + item + " is called " + name;
        }
        return "not in a slot of the inventory";
    }

    /** The stand-in's own ticks, which the server gives it none of. */
    static void ticks(final FakePlayer p, final int n) {
        for (int i = 0; i < n; i++) {
            p.tickCount++;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
        }
    }

    static FakePlayer second(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(SECOND, "stint_second"));
        p.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.1, 180F, 0F);
        p.getInventory().clearContent();
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }
}
