package dev.acemagex.stint.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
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
    private static final List<String> ROWS = List.of("piece-place", "piece-take", "piece-break", "piece-explode", "piece-used");
    private static boolean cancelPlacing;
    private static boolean listening;

    private PieceRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, 28 + at);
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
                default -> used(level, pos);
            };
        } catch (final RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            return "threw " + ex;
        }
    }

    // ---- the stand-in and the count --------------------------------------------------------------------------------

    private static FakePlayer player(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.6));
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

    /** The logs lying round a place, taken away as they are counted. */
    private static int lying(final ServerLevel level, final BlockPos pos) {
        int n = 0;
        for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5))) {
            if (ours(e.getItem())) n += e.getItem().getCount();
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
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
                if (cancelPlacing) e.setCanceled(true);
            });
        }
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

    /** Taken back by either block, also after a save and a load; never when chipped, placed by code or under a stint, until that is reset. */
    private static String taken(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        piece(p, pos, true);
        reload(level, pos);
        WorkpieceResult r = PIECES.take(p, pos.above());
        if (r != WorkpieceResult.DONE || !clear(level, pos)) return "a tall piece taken by its upper block after a load: " + r + ", " + level.getBlockState(pos);
        if (held(p) != 1 || lying(level, pos) != 0) return "taking it gave " + held(p) + " log(s)";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.NOT_THERE || held(p) != 1) return "taken twice: " + r;
        piece(p, pos, false);
        Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
        reload(level, pos);
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.USED || level.getBlockState(pos).isAir()) return "a chipped piece after a load: " + r;
        PIECES.place(level, pos);
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.NO_ITEM) return "a piece placed by code over one from an item: " + r;
        level.removeBlock(pos, false);
        piece(p, pos, false);
        final Engine en = Stint.engine();
        final Optional<RecordView> rec = CarveRows.mark(en, p, pos, Direction.SOUTH);
        if (rec.isEmpty()) return "no stint began on it, so this shows nothing: " + CarveRows.lastStart;
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.REFUSED || level.getBlockState(pos).isAir()) return "a piece under a stint: " + r;
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        r = PIECES.take(p, pos);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        if (r != WorkpieceResult.REFUSED || level.getBlockState(pos).isAir()) return "a piece under a stint, by a creative player: " + r;
        en.end(en.recordByKey(rec.get().identity().asKey()).orElseThrow(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        if (en.at(level.dimension(), pos).isEmpty()) return "the reset left no record, so this shows nothing";
        r = PIECES.take(p, pos);
        if (r != WorkpieceResult.DONE || !level.getBlockState(pos).isAir()) return "a piece whose stint was reset: " + r;
        return held(p) == 2 && lying(level, pos) == 0 ? null : "in the end the player holds " + held(p) + " log(s), not 2";
    }

    /** Broken by hand at any block, it drops its log once; chipped, or by a creative player, never. */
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
                n = lying(level, pos);
                if (n != 0 || !clear(level, pos)) return which + ", chipped, dropped " + n + " log(s)";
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

    /** Blown up, it drops its log once; chipped, never. */
    private static String exploded(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = player(level, pos);
        for (final boolean chipped : new boolean[] {false, true}) {
            piece(p, pos, true);
            if (chipped) Workpiece.at(level, pos).orElseThrow().carve(IntList.of(0));
            level.explode(null, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() - 1.0, 3F, Level.ExplosionInteraction.TNT);
            final int n = lying(level, pos);
            if (!clear(level, pos)) return "the explosion left the piece, so this shows nothing";
            if (n != (chipped ? 0 : 1)) return "a " + (chipped ? "chipped " : "") + "tall piece blown up dropped " + n + " log(s)";
        }
        return null;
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
