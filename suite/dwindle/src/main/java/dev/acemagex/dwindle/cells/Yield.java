package dev.acemagex.dwindle.cells;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a real block becomes that is carved, or broken once it was (docs/tiny-carving.md). Never more than the whole one gives when the same
 * tool breaks it: its own drop table says what that is.
 */
public final class Yield {

    /**
     * The table is asked until one answer leads all others together by so many: then a little luck in it, such as the flint in gravel, doesn't
     * count. An answer that comes once in four times wins so once in half a million.
     */
    private static final int LEAD = 12;
    /** And at most so often: what gives itself about every other time has no answer. */
    private static final int ASKED = 99;

    private Yield() {
    }

    /**
     * The block itself, or the one other plain full block that it gives, as cobblestone for stone. Null when it gives anything else with this
     * tool, or nothing: then it crumbles. Whether the tool is good enough for the block is asked elsewhere, as in the game.
     */
    @Nullable
    public static BlockState of(final ServerLevel level, final BlockPos pos, final BlockState s, final ItemStack tool, @Nullable final Entity by) {
        // asked as if it stood above the top of the world: where a block was set down with a grade, Qualia gives that away with the first answer
        final Vec3 nowhere = new Vec3(pos.getX() + 0.5, level.getMaxBuildHeight() + 1, pos.getZ() + 0.5);
        final Map<Item, Integer> often = new HashMap<>();
        for (int asked = 1; asked <= ASKED; asked++) {
            final LootParams.Builder with = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, nowhere).withParameter(LootContextParams.TOOL, tool)
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, by);
            final Item one = one(s.getBlock().asItem(), s.getDrops(with).stream().filter(d -> !d.isEmpty()).toList());
            if (2 * often.merge(one, 1, Integer::sum) - asked < LEAD) continue;
            if (one == null) break;
            return one == s.getBlock().asItem() ? s : ((BlockItem) one).getBlock().defaultBlockState();
        }
        return null;
    }

    /** The same with what it carries: itself keeps that, and another one gets what the drop table would give it of it. */
    public static Piece of(final Piece was, final BlockState gives, final HolderLookup.Provider registries) {
        if (was.own().plain() || gives.getBlock().asItem() == was.state().getBlock().asItem()) return was.now(gives);
        final ItemStack drop = new ItemStack(gives.getBlock());
        was.kind().real(registries).ifPresent(one -> Keeper.now().gives(was.state(), one, drop));
        return new Piece(gives, Own.of(drop, registries).orElse(Own.PLAIN));
    }

    /** What one answer comes to. Beside the block itself a table may pay more, and nothing of that is given. */
    @Nullable
    private static Item one(final Item itself, final List<ItemStack> drops) {
        final List<ItemStack> own = drops.stream().filter(d -> d.is(itself)).toList();
        final List<ItemStack> of = own.isEmpty() ? drops : own;
        if (of.size() != 1 || of.getFirst().getCount() != 1 || !of.getFirst().isComponentsPatchEmpty()) return null;
        final Item item = of.getFirst().getItem();
        if (item == itself) return item;
        return item instanceof BlockItem b && b.getBlock().asItem() == item && Kinds.carved(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, b.getBlock().defaultBlockState()) ? item : null;
    }
}
