package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.api.network.BranchDestructionData;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.systems.nodemapper.NetVolumeNode;
import com.dtteam.dynamictrees.utility.ItemUtils;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.WoodShare;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.Nullable;

/**
 * Fells a tree at its foot, one of four ways. The cutting, the fall, its sounds, the hurt it does and the drops at its end
 * are Dynamic Trees' own; Pollard says which way, and which branches break. Server thread.
 */
public final class Felling {

    private Felling() {
    }

    /**
     * Fells the tree this way and answers why not when it may not be: the game's own checks and every touch guard are
     * asked first, and for a player the game's break event, as for a tree they chop (from which Heddle asks the guards once
     * more, as for any break).
     *
     * @param toward one of the four ways
     * @param actor  who fells it, null when nobody does
     * @param asker  the cause named to the guards
     * @param cutWith the level of Fortune on the tool it was cut with, when that is not the one in the actor's hand
     */
    public static Optional<Component> fell(final Trunk tree, final Direction toward, @Nullable final ServerPlayer actor, final ResourceLocation asker, final OptionalInt cutWith) {
        if (toward.getAxis().isVertical()) throw new IllegalArgumentException("a tree falls to a side, not " + toward);
        final ServerLevel level = tree.level();
        final Verdict may = HeddleApi.actions().mayTouch(actor == null ? new TouchActor.None() : new TouchActor.Player(actor), level, tree.base(), TouchKind.BREAK, asker);
        if (!may.passed()) return may.reason();
        if (actor != null && CommonHooks.fireBlockBreak(level, actor.gameMode.getGameModeForPlayer(), actor, tree.base(), tree.state()).isCanceled()) {
            return Optional.of(Component.translatable("pollard.fell.not_here"));
        }
        level.levelEvent(null, 2001, tree.base(), Block.getId(tree.state()));
        // Dynamic Trees lets a tree fall away from the side it was struck on
        final BranchDestructionData cut = tree.wood().destroyBranchFromNode(level, tree.base(), toward.getOpposite(), false, actor);
        final ItemStack tool = actor == null ? ItemStack.EMPTY : actor.getMainHandItem();
        FallingTreeEntity.dropTree(level, cut, wood(level, cut, broken(level, cut, toward), tool, cutWith.orElseGet(() -> fortune(level, tool))),
                FallingTreeEntity.DestroyType.HARVEST);
        return Optional.empty();
    }

    /** The level of Fortune a tool cuts wood with. */
    public static int fortune(final ServerLevel level, final ItemStack tool) {
        return ItemUtils.getEnchantmentLevel(Enchantments.FORTUNE, tool, level.registryAccess());
    }

    /** The branches that break, as places in the cut tree's own list. Asked once the tree is out of the world, so it cannot be in its own way. */
    private static BitSet broken(final ServerLevel level, final BranchDestructionData cut, final Direction toward) {
        final List<Limbs.Wood> wood = new ArrayList<>(cut.getNumBranches());
        final int[] joins = new int[6];
        for (int i = 0; i < cut.getNumBranches(); i++) {
            cut.getConnections(i, joins);
            int faces = 0;
            for (int f = 0; f < joins.length; f++) if (joins[f] > 0) faces |= 1 << f;
            wood.add(new Limbs.Wood(cut.getBranchRelPos(i), cut.getBranchRadius(i), faces));
        }
        return new Limbs(wood).broken(toward, at -> solid(level, cut.cutPos.offset(at)));
    }

    /** Leaves give way to a branch, and what is not loaded is not in its way. */
    private static boolean solid(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        final BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LEAVES) && state.isCollisionShapeFullBlock(level, pos);
    }

    /** What the tree gives: the kept wood as Dynamic Trees gives it for this tool, the broken wood as sticks. */
    private static List<ItemStack> wood(final ServerLevel level, final BranchDestructionData cut, final BitSet broken, final ItemStack tool, final int fortune) {
        final double luck = 1 + 0.25 * fortune;
        final NetVolumeNode.Volume whole = cut.woodVolume;
        final NetVolumeNode.Volume kept = copy(whole);
        // on the cut tree's own volume, as Dynamic Trees does it: the hurt and the sound of the fall go by it
        whole.multiplyVolume(luck);
        if (broken.isEmpty() || cut.species.getFamily().getStick(1).isEmpty()) return cut.species.getBranchesDrops(level, whole, tool);
        broken.stream().forEach(i -> kept.addVolume(-WoodShare.voxels(cut.getBranchRadius(i)), cut.destroyedBranchesBlockIndex[i]));
        kept.multiplyVolume(luck);
        cut.species.processVolume(whole);
        // this puts the kept volume through the same factors as the line above did the whole
        final List<ItemStack> out = new ArrayList<>(cut.species.getBranchesDrops(level, kept, tool));
        for (int owed = WoodShare.sticks(whole.getRawVolumesArray(), kept.getRawVolumesArray()); owed > 0; ) {
            final ItemStack sticks = cut.species.getFamily().getStick(owed);
            out.add(sticks);
            owed -= sticks.getCount();
        }
        return out;
    }

    private static NetVolumeNode.Volume copy(final NetVolumeNode.Volume from) {
        final NetVolumeNode.Volume out = new NetVolumeNode.Volume();
        final int[] raw = from.getRawVolumesArray();
        for (int i = 0; i < raw.length; i++) out.addVolume(raw[i], i);
        return out;
    }
}
