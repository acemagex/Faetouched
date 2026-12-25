package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.pollard.rules.TreeRules;
import dev.acemagex.stint.api.StintApi;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A tree somebody works on, taken down some other way. Stint knows a tree by its foot alone, while Dynamic Trees lets a trunk
 * be chopped at any height and through its bark, and be burnt or blown up. Server thread.
 */
public final class Chopped {

    private Chopped() {
    }

    /** Pollard's touch guard: whoever may not break the foot of a tree that is worked on may not break its trunk either. */
    public static Verdict guard(final TouchQuery query) {
        final Block block = query.level().getBlockState(query.pos()).getBlock();
        if (query.kind() != TouchKind.BREAK || !Trunk.isWood(block) && !(block instanceof TrunkShellBlock)) return Verdict.yes();
        // a creative player may break what Stint holds, and Stint tells them by the game's own question, which this is
        if (query.asker().equals(GameCauses.BREAK) && query.actor() instanceof TouchActor.Player who && who.player().isCreative()) return Verdict.yes();
        final Optional<BlockPos> foot = Trunk.foot(query.level(), query.pos(), TreeRules.TALLEST);
        if (foot.isEmpty() || foot.get().equals(query.pos()) || StintApi.records(query.level().getServer()).get(TreeKind.identity(query.level(), foot.get())).isEmpty()) return Verdict.yes();
        return HeddleApi.actions().mayTouch(query.actor(), query.level(), foot.get(), query.kind(), query.asker());
    }

    /** Dynamic Trees lets a cut tree fall, whoever or whatever cut it: Stint looks whether the one that is worked on still stands. */
    public static void falls(final EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof FallingTreeEntity tree) || !(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk()) return;
        BlockPos at = tree.getDestroyData().cutPos;
        // what was cut off above its foot has left a stump, and its foot is down there
        for (int down = 0; down < TreeRules.TALLEST; down++) {
            final TargetIdentity foot = TreeKind.identity(level, at);
            StintApi.stints().recheck(foot);
            at = at.below();
            if (!level.isLoaded(at) || !Trunk.isWood(level.getBlockState(at).getBlock())) return;
        }
    }
}
