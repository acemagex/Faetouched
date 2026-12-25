package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.api.network.BranchDestructionData;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.systems.nodemapper.NetVolumeNode;
import com.dtteam.dynamictrees.tree.species.Species;
import com.dtteam.dynamictrees.utility.ItemUtils;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.pollard.log.Landing;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.WoodShare;
import dev.acemagex.pollard.rules.Worked;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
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
     * @param lies   whether its stem is left lying as a log, with the limbs that do not break; else all its wood drops
     * @param actor  who fells it, null when nobody does
     * @param asker  the cause named to the guards
     * @param worked what was done to it by hand: its wood goes by that, and by the Fortune of the tool that cut it, when that is not the one in the actor's hand
     */
    public static Optional<Component> fell(final Trunk tree, final Direction toward, final boolean lies, @Nullable final ServerPlayer actor, final ResourceLocation asker, final Worked worked) {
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
        final int[] joins = new int[6];
        final List<Timber.Block> wood = new ArrayList<>(cut.getNumBranches());
        for (int i = 0; i < cut.getNumBranches(); i++) {
            cut.getConnections(i, joins);
            wood.add(Timber.Block.grown(cut.getBranchRelPos(i), cut.getBranchRadius(i), joins, cut.destroyedBranchesBlockIndex[i]));
        }
        final Limbs limbs = Limbs.of(wood);
        // asked once the tree is out of the world, so it cannot be in its own way; what gives no sticks does not break
        final BitSet broken = cut.species.getFamily().getStick(1).isEmpty() ? new BitSet() : limbs.broken(toward, at -> solid(level, cut.cutPos.offset(at)));
        final ItemStack tool = actor == null ? ItemStack.EMPTY : actor.getMainHandItem();
        final Soundness soundness = Soundness.of(worked);
        final List<ItemStack> gives = gives(level, cut, broken, lies, tool, worked.fortune().orElseGet(() -> fortune(level, tool)));
        final FallingTreeEntity falling = FallingTreeEntity.dropTree(level, cut, Graded.wood(level, tree.base(), soundness, gives), FallingTreeEntity.DestroyType.HARVEST);
        if (lies && falling != null) Landing.leaves(falling, Timber.felled(cut.species.getRegistryName(), toward, soundness, wood, limbs, broken));
        return Optional.empty();
    }

    /** Leaves give way to a branch, and what is not loaded is not in its way. */
    private static boolean solid(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        final BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LEAVES) && state.isCollisionShapeFullBlock(level, pos);
    }

    /**
     * What a piece of a tree gives, as Dynamic Trees gives it for this tool: all its pieces, what the whole would have given.
     *
     * @param paid the smallest things of it, by kind, that are given in another shape
     */
    public static List<ItemStack> wood(final ServerLevel level, final Species species, final WoodShare.Piece piece, final ItemStack tool, final int... paid) {
        final double luck = luck(fortune(level, tool));
        final int[] asked = piece.asked(worked(level, species, tool), least(species), paid);
        final NetVolumeNode.Volume volume = new NetVolumeNode.Volume();
        for (int i = 0; i < asked.length; i++) volume.addVolume(asked[i], i);
        volume.multiplyVolume(luck);
        return species.getBranchesDrops(level, volume, tool);
    }

    /** The voxels of the smallest thing the wood of this tree gives. */
    public static int least(final Species species) {
        return species.getFamily().getStick(1).isEmpty() ? WoodShare.LOG : WoodShare.STICK;
    }

    /** What Dynamic Trees gives for when this tool cuts so many voxels: its own factors come after the tool's luck. */
    public static IntUnaryOperator worked(final Level level, final Species species, final ItemStack tool) {
        final double luck = luck(fortune(level, tool));
        return voxels -> {
            final NetVolumeNode.Volume volume = new NetVolumeNode.Volume(voxels);
            volume.multiplyVolume(luck);
            species.processVolume(volume);
            return volume.getRawVolume(0);
        };
    }

    /** The level of Fortune a tool cuts wood with. */
    public static int fortune(final Level level, final ItemStack tool) {
        return ItemUtils.getEnchantmentLevel(Enchantments.FORTUNE, tool, level.registryAccess());
    }

    private static double luck(final int fortune) {
        return 1 + 0.25 * fortune;
    }

    /** What the tree gives when it is down: the broken wood as sticks, and the kept wood as Dynamic Trees gives it for this tool, unless that is left lying. */
    private static List<ItemStack> gives(final ServerLevel level, final BranchDestructionData cut, final BitSet broken, final boolean lies, final ItemStack tool, final int fortune) {
        final double luck = luck(fortune);
        final NetVolumeNode.Volume whole = cut.woodVolume;
        final NetVolumeNode.Volume kept = copy(whole);
        // on the cut tree's own volume, as Dynamic Trees does it: the hurt and the sound of the fall go by it
        whole.multiplyVolume(luck);
        final List<ItemStack> out = new ArrayList<>();
        if (broken.isEmpty()) {
            if (!lies) out.addAll(cut.species.getBranchesDrops(level, whole, tool));
            return out;
        }
        broken.stream().forEach(i -> kept.addVolume(-WoodShare.voxels(cut.getBranchRadius(i)), cut.destroyedBranchesBlockIndex[i]));
        kept.multiplyVolume(luck);
        cut.species.processVolume(whole);
        // either way the kept volume goes through the same factors as the whole did in the line above
        if (lies) cut.species.processVolume(kept);
        else out.addAll(cut.species.getBranchesDrops(level, kept, tool));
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
