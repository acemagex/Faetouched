package dev.acemagex.stint.work;

import dev.acemagex.stint.api.Workpieces;
import dev.acemagex.stint.data.Defs.PieceRule;
import dev.acemagex.stint.table.TracingTableEntity;
import dev.acemagex.stint.table.TracingTables;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a target's workpieces were placed from (0.19.0), read while they stand: a harvest takes a piece, and its item with
 * it, before any outcome runs. Rules read it as the subject {@link Workpieces#PLACED_FROM}, and the made notice lists it once its
 * piece is gone. Copies: nothing here is ever handed to anyone. Internal.
 */
public record Placed(List<Piece> pieces) {

    public static final Placed NONE = new Placed(List.of());

    public Placed {
        pieces = List.copyOf(pieces);
    }

    /** One piece's item, and whether the piece itself still stands. */
    public record Piece(ItemStack from, BooleanSupplier stands) { }

    /** What an item is, for asking whether another piece was placed from the same: the item and its components, never how many. */
    public record Like(Item item, DataComponentPatch components) {
        public static Like of(final ItemStack stack) {
            return new Like(stack.getItem(), stack.getComponentsPatch());
        }
    }

    /** Of the workpieces among these places, each once (a tall one lies in two), those placed from an item. */
    public static Placed of(final ServerLevel level, final List<BlockPos> places) {
        final Set<Workpiece.Entity> found = new LinkedHashSet<>();
        for (final BlockPos p : places) if (level.isLoaded(p)) Workpiece.at(level, p).ifPresent(found::add);
        return new Placed(found.stream().filter(e -> !e.from().isEmpty()).map(e -> new Piece(e.from(), () -> !e.isRemoved())).toList());
    }

    /** Whether a target file is for what stands at these places (0.21.0): each a workpiece its rule fits. One that asks nothing is for anything. */
    public static boolean fits(final PieceRule rule, final ServerLevel level, final List<BlockPos> places) {
        if (rule.asks() == 0) return true;
        for (final BlockPos p : places) {
            if (!level.isLoaded(p)) return false;
            // 0.31.0: what lies on a tracing table is asked as if it had been placed there
            final Optional<TracingTableEntity> table = TracingTables.at(level, p);
            if (table.isPresent()) {
                if (!fits(rule, table.get().held(), Optional.empty())) return false;
                continue;
            }
            final Workpiece.Entity e = Workpiece.at(level, p).orElse(null);
            if (e == null || !fits(rule, e)) return false;
        }
        return !places.isEmpty();
    }

    /** Whether a target file is for this workpiece. */
    public static boolean fits(final PieceRule rule, final Workpiece.Entity e) {
        return fits(rule, e.from(), e.pattern());
    }

    private static boolean fits(final PieceRule rule, final ItemStack from, final Optional<ResourceLocation> pattern) {
        return rule.fits(from.isEmpty() ? Optional.empty() : Optional.of(BuiltInRegistries.ITEM.getKey(from.getItem())), from::is, pattern);
    }

    /** What rules read: the item of the first piece. */
    public Optional<ItemStack> first() {
        return pieces.stream().findFirst().map(Piece::from);
    }

    /** What is used up by now: the item of every piece that is gone. One that stands may be worked again, and tells it then. */
    public List<ItemStack> spent() {
        return pieces.stream().filter(p -> !p.stands().getAsBoolean()).map(Piece::from).toList();
    }
}
