package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetKind;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.pollard.rules.TreeRules;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
    /** A trunk never gets thinner but by losing its bark (one pixel), so one thinner than this is another tree in its place. */
    private static final int BARK = 1;

    @Override
    public DataResult<TargetSpec> parse(final TargetSettings settings) {
        return TreeRules.read(settings.json()).map(rules -> new Standing(settings.kind(), rules));
    }

    record Standing(ResourceLocation kind, TreeRules rules) implements TargetSpec {

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.Block touched)) return new TargetFound.NotThis();
            final Optional<Trunk> found = Trunk.touched(ctx.level(), touched.pos());
            if (found.isEmpty()) return new TargetFound.NotThis();
            final Trunk tree = found.get();
            if (!rules.species().isEmpty() && !rules.species().contains(tree.species().getRegistryName())) return new TargetFound.NotThis();
            if (tree.radius() < rules.minRadius()) return new TargetFound.Refused(Component.translatable("pollard.tree.too_thin"));
            if (tree.height() < rules.minHeight()) return new TargetFound.Refused(Component.translatable("pollard.tree.too_short"));
            final CompoundTag data = new CompoundTag();
            data.putString(FAMILY, tree.family().toString());
            data.putInt(RADIUS, tree.radius());
            return new TargetFound.Found(new Target(TargetIdentity.of(kind, ctx.level().dimension(), new TargetId.AtBlock(tree.base())), List.of(tree.base()), data));
        }

        @Override
        public StillThere stillThere(final TargetQuery query) {
            final Optional<ServerLevel> level = query.level();
            final BlockPos base = base(query);
            if (level.isEmpty() || !level.get().isLoaded(base)) return StillThere.UNKNOWN;
            final CompoundTag was = query.target().data();
            return Trunk.at(level.get(), base)
                    .filter(t -> t.family().toString().equals(was.getString(FAMILY)) && t.radius() >= was.getInt(RADIUS) - BARK)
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
            final Set<Block> out = new HashSet<>();
            for (final Block b : BuiltInRegistries.BLOCK) if (Trunk.isWood(b) || b instanceof TrunkShellBlock) out.add(b);
            return Set.copyOf(out);
        }

        private static BlockPos base(final TargetQuery query) {
            return query.target().members().get(0);
        }
    }
}
