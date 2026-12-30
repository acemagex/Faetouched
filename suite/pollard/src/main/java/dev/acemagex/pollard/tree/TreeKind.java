package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetKind;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.pollard.rules.TreeRules;
import dev.acemagex.stint.api.StintApi;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * {@code pollard:tree}: a standing Dynamic Trees tree, found by a touch near the foot of its trunk and known by its lowest
 * trunk block, its one member. Its numbers: {@code radius} (pixels, at the foot), {@code height} (blocks of straight
 * trunk) and {@code lean} (degrees).
 */
public final class TreeKind implements TargetKind {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "tree");

    private static final String FAMILY = "family";
    private static final String RADIUS = "radius";
    private static final String HEIGHT = "height";
    /** A trunk never gets thinner but by losing its bark (one pixel), so one thinner than this is another tree in its place. */
    private static final int BARK = 1;

    @Override
    public DataResult<TargetSpec> parse(final TargetSettings settings) {
        return TreeRules.read(settings.json()).map(rules -> new Standing(settings.kind(), rules));
    }

    /** The tree of this kind whose lowest trunk block is here. */
    static TargetIdentity identity(final Level level, final BlockPos base) {
        return TargetIdentity.of(ID, level.dimension(), new TargetId.AtBlock(base.immutable()));
    }

    /** Every block a trunk is made of, looked up once, when first asked for: Stint asks at every click it refuses. */
    private static final class TrunkBlocks {
        private static final Set<Block> ALL = BuiltInRegistries.BLOCK.stream().filter(b -> Trunk.isWood(b) || b instanceof TrunkShellBlock).collect(Collectors.toUnmodifiableSet());
    }

    record Standing(ResourceLocation kind, TreeRules rules) implements TargetSpec {

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.Block touched) || ctx.player().isPresent() && !handled(ctx.player().get())) return new TargetFound.NotThis();
            final Optional<Trunk> found = Trunk.touched(ctx.level(), touched.pos());
            if (found.isEmpty()) return new TargetFound.NotThis();
            final Trunk tree = found.get();
            if (!rules.species().isEmpty() && !rules.species().contains(tree.species().getRegistryName())) return new TargetFound.NotThis();
            if (tree.radius() < rules.minRadius()) return new TargetFound.Refused(Component.translatable("pollard.tree.too_thin"));
            if (tree.height() < rules.minHeight()) return new TargetFound.Refused(Component.translatable("pollard.tree.too_short"));
            final TargetIdentity identity = identity(ctx.level(), tree.base());
            final Optional<Component> no = ctx.player().flatMap(player -> refusal(tree, identity, player));
            if (no.isPresent()) return new TargetFound.Refused(no.get());
            final CompoundTag data = new CompoundTag();
            data.putString(FAMILY, tree.family().toString());
            data.putInt(RADIUS, tree.radius());
            data.putInt(HEIGHT, tree.height());
            return new TargetFound.Found(new Target(identity, List.of(tree.base()), data));
        }

        /** Whether this player touches as the file asks. */
        private boolean handled(final ServerPlayer player) {
            return (!rules.sneaking() || player.isSecondaryUseActive()) && (rules.with().isEmpty() || rules.with().get().is(player.getMainHandItem()));
        }

        /** Why this player may not take the tree down: asked before they work on it, not only when all the work is done. Work begun is Stint's to guard. */
        private static Optional<Component> refusal(final Trunk tree, final TargetIdentity identity, final ServerPlayer player) {
            if (StintApi.records(player.server).get(identity).isPresent()) return Optional.empty();
            return HeddleApi.actions().mayTouch(new TouchActor.Player(player), tree.level(), tree.base(), TouchKind.BREAK, FellOutcome.ID).reason();
        }

        /** A tree cut off higher up is no longer there either: what is left of it is a stump. */
        @Override
        public StillThere stillThere(final TargetQuery query) {
            final Optional<ServerLevel> level = query.level();
            final BlockPos base = base(query);
            if (level.isEmpty() || !level.get().isLoaded(base)) return StillThere.UNKNOWN;
            final CompoundTag was = query.target().data();
            return Trunk.at(level.get(), base)
                    .filter(t -> t.family().toString().equals(was.getString(FAMILY)) && t.radius() >= was.getInt(RADIUS) - BARK && t.height() >= was.getInt(HEIGHT))
                    .isPresent() ? StillThere.THERE : StillThere.GONE;
        }

        @Override
        public Map<String, Double> numbers(final TargetQuery query) {
            return query.level().flatMap(level -> Trunk.at(level, base(query)))
                    .map(t -> Map.of("radius", (double) t.radius(), "height", (double) t.height(), "lean", t.lean().degrees()))
                    .orElse(Map.of());
        }

        @Override
        public Set<Block> claimBlocks() {
            return TrunkBlocks.ALL;
        }

        private static BlockPos base(final TargetQuery query) {
            return query.target().members().get(0);
        }
    }
}
