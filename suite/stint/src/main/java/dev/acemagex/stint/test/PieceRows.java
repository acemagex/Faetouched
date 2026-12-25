package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.run.Sessions;
import dev.acemagex.stint.work.HalfWorked;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntList;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/**
 * Stint 0.14.0's rows for a workpiece placed from an item and taken back, run and logged as {@link CarveRows}' are. Every row
 * counts the item: in the stand-in's inventory, in the world and in the piece it is one, or none once used. Internal: test only.
 */
final class PieceRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final WorkpiecesImpl PIECES = WorkpiecesImpl.INSTANCE;
    private static final Component NAME = Component.literal("the piece's own log");
    private static final List<String> ROWS = List.of("piece-place", "piece-take", "piece-break", "piece-explode", "piece-used", "piece-lift", "piece-gone", "piece-moved");
    /** The place of {@code piece-lift}, the two after it beside it: 33 to 45 are the crafts', 42, 43 and 47 the ear's. */
    private static final int LIFT_SLOT = 44;
    private static boolean cancelBreaking;
    private static boolean cancelPlacing;
    private static boolean listening;

    private PieceRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, at < 5 ? 28 + at : LIFT_SLOT + at - 5);
        // the rows count dropped items, which are found only once the place's chunk keeps its entities
        CarveRows.once(row, () -> level.isPositionEntityTicking(pos), () -> check(level, row, pos));
        return true;
    }

    private static String check(final ServerLevel level, final String row, final BlockPos pos) {
        if (!level.isPositionEntityTicking(pos)) return "the place keeps no entities, so no dropped log could be counted";
        try {
            return switch (row) {
                case "piece-place" -> placed(level, pos);
                case "piece-take" -> taken(level, pos);
                case "piece-break" -> broken(level, pos);
                case "piece-explode" -> exploded(level, pos);
                case "piece-lift" -> lifted(level, pos);
                case "piece-gone" -> gone(level, pos);
                case "piece-moved" -> moved(level, pos);
                default -> used(level, pos);
            };
        } catch (final RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            return "threw " + ex;
        } finally {
            cancelBreaking = false;
            TestOpen.stays = false;
        }
    }

    // ---- the stand-in and the count --------------------------------------------------------------------------------

    private static FakePlayer player(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.6));
        p.getInventory().selected = 0;
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    private static ItemStack logs(final int count) {
        final ItemStack s = new ItemStack(Items.OAK_LOG, count);
        s.set(DataComponents.CUSTOM_NAME, NAME);
        return s;
    }

    private static boolean ours(final ItemStack s) {
        return s.is(Items.OAK_LOG) && NAME.equals(s.get(DataComponents.CUSTOM_NAME));
    }

    private static int held(final FakePlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (ours(p.getInventory().getItem(i))) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    /** A half-worked piece made from one of our logs. */
    private static boolean half(final ServerLevel level, final ItemStack s) {
        return HalfWorked.from(s, level.registryAccess()).filter(PieceRows::ours).isPresent();
    }

    /** The logs lying round a place, taken away as they are counted. */
    private static int lying(final ServerLevel level, final BlockPos pos) {
        return lying(level, pos, PieceRows::ours);
    }

    private static int lying(final ServerLevel level, final BlockPos pos, final Predicate<ItemStack> which) {
        int n = 0;
        for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5))) {
            if (which.test(e.getItem())) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    private static WorkpieceResult put(final FakePlayer p, final BlockPos pos, final ItemStack from, final boolean tall) {
        return PIECES.placeFrom(p, pos, Direction.UP, from, tall, Optional.empty());
    }

    /** One log placed as a piece; throws when it isn't, since every row but the first only starts from it. */
    private static void piece(final FakePlayer p, final BlockPos pos, final boolean tall) {
        final WorkpieceResult r = put(p, pos, logs(1), tall);
        if (r != WorkpieceResult.DONE) throw new IllegalStateException("the piece did not place: " + r);
    }

    private static boolean clear(final ServerLevel level, final BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir();
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (cancelPlacing) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
            if (cancelBreaking) e.setCanceled(true);
        });
    }

    // ---- the rows --------------------------------------------------------------------------------------------------

    /** Placed, one item is spent and kept in the piece; refused, neither the place nor the stack changes. */
    private static String placed(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        final ItemStack from = logs(3);
        if (put(p, pos, ItemStack.EMPTY, true) != WorkpieceResult.NO_ITEM) return "a piece was placed from no item";
        level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), 3);
        WorkpieceResult r = put(p, pos, from, true);
        if (r != WorkpieceResult.NO_ROOM || !level.getBlockState(pos).isAir()) return "a tall piece under a stone: " + r + ", " + level.getBlockState(pos);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        final Silverfish mob = new Silverfish(EntityType.SILVERFISH, level);
        mob.setNoAi(true);
        mob.moveTo(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
        level.addFreshEntity(mob);
        r = put(p, pos, from, true);
        mob.discard();
        if (r != WorkpieceResult.IN_THE_WAY || !clear(level, pos)) return "a tall piece over a mob: " + r;
        p.gameMode.changeGameModeForPlayer(GameType.ADVENTURE);
        r = put(p, pos, from, true);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        if (r != WorkpieceResult.REFUSED || !clear(level, pos)) return "a player who may not build placed one: " + r;
        listen();
        // tall grass gives way as two blocks that fall when parted; noting: as inside an item's own use, where the game notes blocks
        for (final boolean noting : new boolean[] {false, true}) {
            for (final boolean tall : new boolean[] {false, true}) {
                final String which = (tall ? "a tall piece" : "a piece") + " on tall grass" + (noting ? " inside an item's use" : "");
                grass(level, pos);
                level.captureBlockSnapshots = noting;
                cancelPlacing = true;
                final int notes;
                try {
                    r = put(p, pos, from, tall);
                } finally {
                    cancelPlacing = false;
                    notes = level.capturedBlockSnapshots.size();
                    level.captureBlockSnapshots = false;
                    level.capturedBlockSnapshots.clear();
                }
                if (r != WorkpieceResult.REFUSED || notes != 0) return which + ", cancelled by another mod: " + r + ", with " + notes + " block(s) left for the game to ask about";
                if (!level.getBlockState(pos).is(Blocks.TALL_GRASS) || !level.getBlockState(pos.above()).is(Blocks.TALL_GRASS)) return which + ", cancelled, left " + level.getBlockState(pos) + " and " + level.getBlockState(pos.above());
            }
        }
        if (from.getCount() != 3 || lying(level, pos) != 0) return "refused placings changed the stack to " + from + ", or dropped a log";
        r = put(p, pos, from, true);
        if (r != WorkpieceResult.DONE || from.getCount() != 2) return "a tall piece on tall grass: " + r + ", the stack " + from;
        if (Workpiece.whole(level, List.of(pos, pos.above())).isEmpty()) return "it is no whole tall piece";
        if (PIECES.placedFrom(level, pos.above()).filter(s -> ours(s) && s.getCount() == 1).isEmpty()) return "the piece does not know its log: " + PIECES.placedFrom(level, pos.above());
        final CompoundTag sent = Workpiece.at(level, pos).orElseThrow().getUpdateTag(level.registryAccess());
        if (sent.contains("from")) return "clients are sent the item";
        r = put(p, pos, from, true);
        return r == WorkpieceResult.NO_ROOM && from.getCount() == 2 ? null : "a piece was placed over a piece: " + r;
    }

    /** Tall grass, both blocks of it, laid without telling either. */
    private static void grass(final ServerLevel level, final BlockPos pos) {
        net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), pos, 2 | 16);
    }

    /** The piece's block entity saved and read again, as over a restart. */
    private static void reload(final ServerLevel level, final BlockPos pos) {
        final CompoundTag saved = Workpiece.at(level, pos).orElseThrow().saveWithFullMetadata(level.registryAccess());
        level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
    }

    /** What a client reads, of the tag it is sent, that a right-click would do there (0.22.0). */
    static Workpiece.Next told(final ServerLevel level, final BlockPos pos) {
        return Workpiece.Next.values()[Workpiece.at(level, pos).orElseThrow().getUpdateTag(level.registryAccess()).getByte("next")];
    }

    /** Taken back by either block, also after a save and a load, half worked once chipped; never when used, placed by code or while somebody else works on it. */
    private static String taken(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        piece(p, pos, true);
        reload(level, pos);
        WorkpieceResult r = PIECES.take(p, pos.above());
        if (r != WorkpieceResult.DONE || !clear(level, pos)) return "a tall piece taken by its upper block after a load: " + r + ", " + level.getBlockState(pos);
        if (held(p) != 1 || lying(level, pos) != 0) return "taking it gave " + held(p) + " log(s)";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.NOT_THERE || held(p) != 1) return "taken twice: " + r;
        // the next one goes into an empty hand, beside the log just taken
        p.getInventory().selected = 1;
        piece(p, pos, false);
        if (told(level, pos) != Workpiece.Next.START) return "clients are told " + told(level, pos) + " of a new piece";
        Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
        reload(level, pos);
        if (told(level, pos) != Workpiece.Next.GO_ON) return "clients are told " + told(level, pos) + " of a chipped piece";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.DONE || !half(level, p.getMainHandItem()) || held(p) != 1) return "a chipped piece after a load: " + r + ", in hand " + p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        piece(p, pos, false);
        Workpiece.use(level, List.of(pos));
        reload(level, pos);
        if (told(level, pos) != Workpiece.Next.NOTHING) return "clients are told " + told(level, pos) + " of a used piece";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.USED || level.getBlockState(pos).isAir()) return "a used piece after a load: " + r;
        PIECES.place(level, pos);
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.NO_ITEM) return "a piece placed by code over one from an item: " + r;
        level.removeBlock(pos, false);
        piece(p, pos, false);
        final Engine en = Stint.engine();
        final Optional<RecordView> rec = CarveRows.mark(en, p, pos, Direction.SOUTH);
        if (rec.isEmpty()) return "no stint began on it, so this shows nothing: " + CarveRows.lastStart;
        final FakePlayer other = other(level, pos);
        for (final GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
            other.gameMode.changeGameModeForPlayer(mode);
            r = PIECES.take(other, pos);
            if (r != WorkpieceResult.REFUSED || level.getBlockState(pos).isAir()) return "a piece somebody else works on, by a player in " + mode + ": " + r;
        }
        en.end(en.recordByKey(rec.get().identity().asKey()).orElseThrow(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        if (en.at(level.dimension(), pos).isEmpty()) return "the reset left no record, so this shows nothing";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.DONE || !level.getBlockState(pos).isAir()) return "a piece whose stint was reset: " + r;
        return held(p) == 2 && lying(level, pos) == 0 ? null : "in the end the player holds " + held(p) + " log(s), not 2";
    }

    /** Broken by hand at any block, it drops its log once, half worked when chipped; by a creative player, never. */
    private static String broken(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        for (final boolean tall : new boolean[] {false, true}) {
            for (final BlockPos at : tall ? List.of(pos, pos.above()) : List.of(pos)) {
                final String which = (tall ? "a tall piece" : "a piece") + " broken at y " + (at.getY() - pos.getY());
                piece(p, pos, tall);
                p.gameMode.destroyBlock(at);
                int n = lying(level, pos);
                if (n != 1 || !clear(level, pos)) return which + " dropped " + n + " log(s)";
                piece(p, pos, tall);
                Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
                p.gameMode.destroyBlock(at);
                n = lying(level, pos, s -> half(level, s) || ours(s));
                if (n != 1 || !clear(level, pos)) return which + ", chipped, dropped " + n + " half-worked piece(s)";
                piece(p, pos, tall);
                p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                p.gameMode.destroyBlock(at);
                p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                n = lying(level, pos);
                if (n != 0 || !clear(level, pos)) return which + " in creative dropped " + n + " log(s)";
            }
        }
        return null;
    }

    /** Blown up, it drops its log once, half worked when chipped, and also when a stint on it was reset; in work it stands. */
    private static String exploded(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        for (final boolean chipped : new boolean[] {false, true}) {
            piece(p, pos, true);
            if (chipped) Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
            level.explode(null, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() - 1.0, 3F, Level.ExplosionInteraction.TNT);
            final int n = lying(level, pos, chipped ? s -> half(level, s) : PieceRows::ours);
            if (!clear(level, pos)) return "the explosion left the piece, so this shows nothing";
            if (n != 1) return "a " + (chipped ? "chipped " : "") + "tall piece blown up dropped " + n;
        }
        final Engine en = Stint.engine();
        for (final boolean reset : new boolean[] {false, true}) {
            CarveRows.lay(level, pos);
            piece(p, pos, false);
            final Optional<RecordView> r = CarveRows.mark(en, p, pos, Direction.SOUTH);
            if (r.isEmpty()) return "no stint began on it, so this shows nothing: " + CarveRows.lastStart;
            if (reset) en.end(en.recordByKey(r.get().identity().asKey()).orElseThrow(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
            level.explode(null, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() - 1.0, 3F, Level.ExplosionInteraction.TNT);
            final int n = lying(level, pos);
            if (level.getBlockState(pos).isAir() != reset || n != (reset ? 1 : 0)) return "a piece " + (reset ? "whose stint was reset" : "in work") + ", blown up: " + level.getBlockState(pos) + ", " + n + " log(s)";
            if (!reset) leave(en, p, pos);
            if (!reset) level.removeBlock(pos, false);
        }
        return null;
    }

    /** Another player at the same place. */
    private static FakePlayer other(final ServerLevel level, final BlockPos pos) {
        final FakePlayer q = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("stint_other".getBytes(StandardCharsets.UTF_8)), "stint_other"));
        q.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.6, 180F, 0F);
        q.getInventory().clearContent();
        q.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return q;
    }

    /** A player's session on what stands there ends, as when they walk away. */
    private static void leave(final Engine en, final FakePlayer p, final BlockPos pos) {
        en.at(p.level().dimension(), pos).ifPresent(r -> HeddleApi.activities().get(p, Sessions.KIND, r.identity().asKey()).ifPresent(Activity::end));
    }

    /** A right-click on a block's top as the game takes one from a client, with what the player holds in the main hand. */
    private static void click(final FakePlayer p, final BlockPos at, final boolean sneaking) {
        p.setShiftKeyDown(sneaking);
        try {
            p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at).add(0, 1, 0), Direction.UP, at, false));
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    /** The piece's outline as a player sees it. */
    private static boolean full(final ServerLevel level, final FakePlayer p, final BlockPos pos, final boolean sneaking) {
        p.setShiftKeyDown(sneaking);
        try {
            return level.getBlockState(pos).getShape(level, pos, CollisionContext.of(p)).equals(Shapes.block());
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    /**
     * A piece in work is lifted by the player at it, sneaking with an empty main hand, a torch in the other and no room
     * elsewhere; never by a second player, nor broken by one. Put down in another place it is as it was: its cells, its scores
     * and what its stint drew. Once nobody is at it, anyone breaks it and it drops the same.
     */
    private static String lifted(final ServerLevel level, final BlockPos pos) {
        final Engine en = Stint.engine();
        final FakePlayer p = player(level, pos);
        final FakePlayer q = other(level, pos);
        piece(p, pos, false);
        final Optional<RecordView> began = CarveRows.mark(en, p, pos, Direction.SOUTH);
        if (began.isEmpty()) return "no stint began on it, so this shows nothing: " + CarveRows.lastStart;
        final Rec rec = en.recordByKey(began.get().identity().asKey()).orElseThrow();
        // a score to remember, a draw to remember and a cell gone
        rec.steps.get(0).score = OptionalDouble.of(0.25);
        rec.inputs.add(new Rec.Input(new ItemStack(Items.FLINT), rec.steps.get(0).id, InputReturn.ON_COMPLETE));
        Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
        final CellMask cells = Workpiece.at(level, pos).orElseThrow().grid().mask();
        final String steps = String.valueOf(rec.save(en.ops()).get("steps"));

        click(q, pos, true);
        if (!Workpiece.is(level.getBlockState(pos)) || !q.getMainHandItem().isEmpty()) return "a second player lifted it from under the first";
        q.gameMode.destroyBlock(pos);
        if (!Workpiece.is(level.getBlockState(pos))) return "a second player broke it under the first";
        for (int i = 0; i < 36; i++) if (i != p.getInventory().selected) p.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        click(p, pos, false);
        if (!Workpiece.is(level.getBlockState(pos))) return "a click without sneaking lifted it";
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        click(p, pos, true);
        if (!Workpiece.is(level.getBlockState(pos))) return "a click with a stick in the hand lifted it";
        if (full(level, p, pos, true)) return "its outline is the full block with a stick in the hand";
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!full(level, p, pos, true) || full(level, p, pos, false)) return "its outline is not the full block exactly while the player could lift it";
        click(p, pos, true);
        final ItemStack got = p.getMainHandItem().copy();
        if (!level.getBlockState(pos).isAir() || !half(level, got)) return "the player at it did not lift it: " + level.getBlockState(pos) + ", in hand " + got;
        if (!p.getOffhandItem().is(Items.TORCH) || p.getOffhandItem().getCount() != 1) return "the torch in the other hand was used";
        if (en.at(level.dimension(), pos).isPresent()) return "its stint stayed behind";
        click(p, pos, true);
        if (!ItemStack.matches(got, p.getMainHandItem())) return "a second click changed what the hand holds";

        final BlockPos to = pos.offset(2, 0, 0);
        click(p, to.below(), false);
        // the game repeats a held click every 4 ticks; the stand-in's own are counted by hand
        for (int held = 0; held < 8 && level.getBlockState(to).isAir(); held++) {
            for (int i = 0; i < 4; i++) p.getCooldowns().tick();
            click(p, to.below(), false);
        }
        if (!level.getBlockState(to).isAir()) return "a click held on set the lifted piece down again";
        rested(p);
        click(p, to.below(), false);
        final Workpiece.Entity e = Workpiece.at(level, to).orElse(null);
        if (e == null || !p.getMainHandItem().isEmpty()) return "it was not put down again: " + level.getBlockState(to) + ", in hand " + p.getMainHandItem();
        if (!e.grid().mask().equals(cells)) return "it was put down with other cells";
        reload(level, to);
        final Optional<RecordView> on = CarveRows.mark(en, p, to, Direction.SOUTH);
        if (on.isEmpty()) return "its stint did not go on: " + CarveRows.lastStart;
        final Rec again = en.recordByKey(on.get().identity().asKey()).orElseThrow();
        if (!String.valueOf(again.save(en.ops()).get("steps")).equals(steps)) return "its stint is not as it was: " + again.save(en.ops()).get("steps") + ", was " + steps;
        if (again.inputs.size() != 1 || lying(level, pos, s -> s.is(Items.FLINT)) != 0) return "what its stint drew: " + again.inputs.size() + " in it, and some on the ground if that is 1";

        leave(en, p, to);
        q.gameMode.destroyBlock(to);
        if (!level.getBlockState(to).isAir()) return "with nobody at it, a player could not break it";
        // the record hears of a break at the end of the tick
        CarveRows.later("piece-lift", 3, () -> {
            if (en.at(level.dimension(), to).isPresent()) return "the broken piece's stint stayed behind";
            final List<ItemEntity> lie = level.getEntitiesOfClass(ItemEntity.class, new AABB(to).inflate(5));
            final long halves = lie.stream().filter(x -> half(level, x.getItem())).count();
            final long flints = lie.stream().filter(x -> x.getItem().is(Items.FLINT)).count();
            lie.forEach(ItemEntity::discard);
            return halves == 1 && flints == 0 ? null : "broken, it dropped " + halves + " half-worked piece(s) and " + flints + " flint(s) besides";
        });
        return CarveRows.GOING_ON;
    }

    /** As if the ticks a lifted piece rests in the hand had passed: a stand-in has none. */
    private static void rested(final FakePlayer p) {
        p.getCooldowns().removeCooldown(p.getMainHandItem().getItem());
    }

    /** A piece in work by a player, its stint with a flint drawn; throws when none begins. */
    private static Rec worked(final ServerLevel level, final FakePlayer p, final BlockPos pos) {
        piece(p, pos, false);
        final Engine en = Stint.engine();
        final Rec r = CarveRows.mark(en, p, pos, Direction.SOUTH).flatMap(v -> en.recordByKey(v.identity().asKey()))
                .orElseThrow(() -> new IllegalStateException("no stint began: " + CarveRows.lastStart));
        r.inputs.add(new Rec.Input(new ItemStack(Items.FLINT), r.steps.get(0).id, InputReturn.ON_COMPLETE));
        return r;
    }

    private static int flints(final ServerLevel level, final BlockPos pos) {
        return lying(level, pos, s -> s.is(Items.FLINT));
    }

    /**
     * A piece in work that goes in every other way. Broken by what asks no guard (a machine, a command), it drops once with what
     * its stint drew, and the next piece there has no stint, also one set in the same tick. Another player's explosion, a dead
     * player and a cancelled break leave it. Asked what it would give and then reset, or put down with its target file gone, it
     * gives what its stint drew back.
     */
    private static String gone(final ServerLevel level, final BlockPos pos) {
        final Engine en = Stint.engine();
        final FakePlayer p = player(level, pos);
        final FakePlayer q = other(level, pos);
        listen();
        final Rec r = worked(level, p, pos);
        p.setHealth(0);
        click(p, pos, true);
        final WorkpieceResult dead = PIECES.take(p, pos);
        p.setHealth(p.getMaxHealth());
        if (dead != WorkpieceResult.REFUSED || level.getBlockState(pos).isAir()) return "a dead player lifted it: " + dead;
        cancelBreaking = true;
        click(p, pos, true);
        cancelBreaking = false;
        if (level.getBlockState(pos).isAir() || !p.getMainHandItem().isEmpty() || en.at(level.dimension(), pos).isEmpty()) return "a lifting that another mod cancelled went through";
        leave(en, p, pos);
        for (final GameType mode : new GameType[] {GameType.CREATIVE, GameType.SURVIVAL}) {
            q.gameMode.changeGameModeForPlayer(mode);
            level.explode(q, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() - 1.0, 3F, Level.ExplosionInteraction.TNT);
            if (level.getBlockState(pos).isAir()) return "an explosion by a player in " + mode + " broke a piece in work";
        }
        Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
        en.end(r, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        int n = flints(level, pos);
        if (n != 1) return "asked what it gives and then reset, it gave back " + n + " flint(s)";
        // the explosion took some of the floor
        CarveRows.lay(level, pos);

        final BlockPos third = pos.offset(-2, 0, 0);
        worked(level, p, third);
        click(p, third, true);
        rested(p);
        click(p, third.below(), false);
        final CompoundTag saved = Workpiece.at(level, third).orElseThrow().saveWithFullMetadata(level.registryAccess());
        saved.getCompound("work").putString("file", "stint:test/nothing");
        level.setBlockEntity(BlockEntity.loadStatic(third, level.getBlockState(third), saved, level.registryAccess()));
        final Optional<RecordView> fresh = CarveRows.mark(en, p, third, Direction.SOUTH);
        n = flints(level, third);
        if (fresh.isEmpty() || n != 1 || Workpiece.at(level, third).orElseThrow().work().isPresent()) {
            return "with its target file gone: " + CarveRows.lastStart + ", " + n + " flint(s) back, the old stint " + Workpiece.at(level, third).orElseThrow().work().isPresent();
        }
        en.end(en.recordByKey(fresh.get().identity().asKey()).orElseThrow(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        level.removeBlock(third, false);

        final BlockPos to = pos.offset(2, 0, 0);
        worked(level, p, to);
        level.destroyBlock(to, true);
        piece(p, to, false);
        if (en.at(level.dimension(), to).isPresent()) return "a piece set in the same tick has the broken one's stint";
        String why = onceGone(level, to);
        if (why != null) return "broken and set again in one tick, " + why;
        level.removeBlock(to, false);
        worked(level, p, to);
        level.destroyBlock(to, true);
        CarveRows.later("piece-gone", 3, () -> {
            if (en.at(level.dimension(), to).isPresent()) return "broken by what asks no guard, its stint stayed behind";
            final String then = onceGone(level, to);
            return then == null ? null : "broken by what asks no guard, " + then;
        });
        return CarveRows.GOING_ON;
    }

    /** Null when one half-worked piece lies there and no flint, all taken away as they are counted. */
    private static String onceGone(final ServerLevel level, final BlockPos pos) {
        int flints = 0;
        int halves = 0;
        for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5))) {
            if (e.getItem().is(Items.FLINT)) flints += e.getItem().getCount();
            if (half(level, e.getItem())) halves++;
            e.discard();
        }
        return halves == 1 && flints == 0 ? null : "it dropped " + halves + " half-worked piece(s) and " + flints + " flint(s) besides";
    }

    /**
     * Lifted with a tracing begun, the line to trace stands on the piece where it is put down, under the target file it began
     * under though others come first. A step whose state cannot go along keeps the piece, until it can.
     */
    private static String moved(final ServerLevel level, final BlockPos pos) {
        final Engine en = Stint.engine();
        final FakePlayer p = player(level, pos);
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("stint", "test/traced");
        piece(p, pos, false);
        en.begin(p, file, new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        final List<Double> was = traced(en, level, pos);
        if (was.isEmpty()) return "no tracing began, so this shows nothing";
        click(p, pos, true);
        if (!level.getBlockState(pos).isAir()) return "a piece with a tracing begun was not lifted";
        rested(p);
        final BlockPos to = pos.offset(2, 0, 0);
        click(p, to.below(), false);
        final Optional<RecordView> on = CarveRows.mark(en, p, to, Direction.SOUTH);
        if (on.isEmpty()) return "put down, its stint did not go on: " + CarveRows.lastStart;
        final ResourceLocation now = en.recordByKey(on.get().identity().asKey()).orElseThrow().file;
        if (!file.equals(now)) return "put down, it went on under " + now;
        final List<Double> is = traced(en, level, to);
        boolean same = is.size() == was.size();
        for (int i = 0; same && i < is.size(); i++) same = Math.abs(is.get(i) - was.get(i) - (i % 3 == 0 ? 2 : 0)) < 1e-6;
        if (!same) return "the line to trace is at " + is + ", was at " + was + " two blocks away";

        final BlockPos third = pos.offset(-2, 0, 0);
        piece(p, third, true);
        p.getInventory().setItem(p.getInventory().selected == 5 ? 6 : 5, new ItemStack(Items.STICK));
        en.begin(p, ResourceLocation.fromNamespaceAndPath("stint", "test/tall_piece"), new Touched.Block(third, Direction.SOUTH, Vec3.atCenterOf(third)));
        if (en.at(level.dimension(), third).isEmpty()) return "no stint began on the tall piece, so this shows nothing";
        TestOpen.stays = true;
        click(p, third, true);
        TestOpen.stays = false;
        if (level.getBlockState(third).isAir() || !p.getMainHandItem().isEmpty()) return "a piece was lifted from a step that cannot go along";
        click(p, third.above(), true);
        if (!clear(level, third) || !half(level, p.getMainHandItem())) return "a tall piece with a stint was not lifted by its upper block";
        final int sticks = lying(level, third, s -> s.is(Items.STICK));
        if (sticks != 0) return "a tall piece lifted dropped the stick its stint drew";
        return p.getMainHandItem().save(level.registryAccess()).toString().contains("minecraft:stick") ? null : "the stick its stint drew is not in the lifted piece";
    }

    /** The points of the tracing begun on a piece, as saved; empty for none. */
    private static List<Double> traced(final Engine en, final ServerLevel level, final BlockPos pos) {
        final Rec r = en.at(level.dimension(), pos).flatMap(v -> en.recordByKey(v.identity().asKey())).orElse(null);
        if (r == null || r.steps.size() < 2 || r.steps.get(1).data == null) return List.of();
        final List<Double> out = new java.util.ArrayList<>();
        for (final net.minecraft.nbt.Tag t : r.steps.get(1).data.getCompound("value").getList("points", net.minecraft.nbt.Tag.TAG_DOUBLE)) out.add(((net.minecraft.nbt.DoubleTag) t).getAsDouble());
        return out;
    }

    /** A stint completed on it, its harvest included, or failed on it: the log is spent. */
    private static String used(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        final Engine e = Stint.engine();
        piece(p, pos, false);
        e.begin(p, ResourceLocation.fromNamespaceAndPath("stint", "test/placed"), new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        if (e.at(level.dimension(), pos).isPresent() || !level.getBlockState(pos).isAir()) return "the stint did not complete and take the piece, so this shows nothing: " + level.getBlockState(pos);
        if (held(p) != 0 || lying(level, pos) != 0) return "a completed stint's harvest gave the log back";
        // on a place of its own: a tall piece whose stint fails and leaves it standing
        final BlockPos other = pos.offset(2, 0, 0);
        piece(p, other, true);
        final Optional<RecordView> r = CarveRows.mark(e, p, other, Direction.SOUTH);
        if (r.isEmpty()) return "no stint began on the tall piece, so this shows nothing: " + CarveRows.lastStart;
        e.end(e.recordByKey(r.get().identity().asKey()).orElseThrow(), StintEndReason.FAILED, Optional.empty(), Optional.of(p));
        if (Workpiece.at(level, other).isEmpty()) return "the failed piece does not stand, so this shows nothing";
        final WorkpieceResult t = PIECES.take(p, other);
        if (t != WorkpieceResult.USED) return "a piece a stint failed on: " + t;
        if (PIECES.placedFrom(level, other).filter(PieceRows::ours).isEmpty()) return "a used piece forgot what it was placed from";
        p.gameMode.destroyBlock(other);
        if (!clear(level, other)) return "the failed piece did not break, so this shows nothing";
        return held(p) == 0 && lying(level, other) == 0 ? null : "a piece a stint failed on gave its log back";
    }
}
