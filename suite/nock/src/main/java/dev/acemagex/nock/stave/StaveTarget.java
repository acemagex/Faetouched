package dev.acemagex.nock.stave;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.Harvest;
import dev.acemagex.heddle.api.HarvestContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.nock.Nock;
import dev.acemagex.stint.api.StintApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * The target kind {@code nock:stave}: one workpiece two blocks high that was placed from a stave, and no other mod's. In all else it is Heddle's own
 * blob of blocks, but that its harvest hands on the stave it was placed from, so that the bow made of it keeps what was put on that. It has no settings.
 */
record StaveTarget(TargetSpec piece) implements TargetSpec {

    static final ResourceLocation ID = Nock.id("stave");
    private static final ResourceLocation BLOB = ResourceLocation.fromNamespaceAndPath("heddle", "block_blob");

    static DataResult<TargetSpec> parse(final TargetSettings settings) {
        if (!settings.json().isEmpty()) return DataResult.error(() -> "nock:stave has no settings, not " + settings.json().keySet());
        final JsonObject blob = new JsonObject();
        blob.addProperty("blocks", "stint:workpiece");
        blob.addProperty("max_size", 2);
        // read under this kind's own ID, which it then gives its targets
        return HeddleApi.targets().kind(BLOB).map(k -> k.parse(new TargetSettings(settings.kind(), blob, settings.reader())))
                .orElseGet(() -> DataResult.error(() -> "Heddle has no " + BLOB)).map(StaveTarget::new);
    }

    static boolean is(final ItemStack stack) {
        return stack.getItem() instanceof StaveItem;
    }

    /** The stave the workpiece here was placed from, asked at either of its blocks. */
    static Optional<ItemStack> stave(final ServerLevel level, final BlockPos pos) {
        return StintApi.workpieces().placedFrom(level, pos).filter(StaveTarget::is);
    }

    @Override
    public ResourceLocation kind() {
        return piece.kind();
    }

    /** The touched stave alone: a blob of blocks would take two that stand side by side for one, and one too large. */
    @Override
    public TargetFound find(final FindContext ctx) {
        if (!(ctx.touched() instanceof Touched.Block b) || stave(ctx.level(), b.pos()).isEmpty()) return new TargetFound.NotThis();
        final BlockPos foot = isFoot(ctx.level(), b.pos()) ? b.pos() : b.pos().below();
        final BlockPos top = foot.above();
        if (!StintApi.workpieces().is(ctx.level().getBlockState(top)) || isFoot(ctx.level(), top)) return new TargetFound.NotThis();
        return new TargetFound.Found(new Target(TargetIdentity.of(kind(), ctx.level().dimension(), new TargetId.AtBlock(foot)), List.of(foot, top)));
    }

    /** Of a workpiece's two blocks the lower one has the block entity, which holds what both are. */
    private static boolean isFoot(final ServerLevel level, final BlockPos pos) {
        return level.getBlockEntity(pos) != null;
    }

    @Override
    public StillThere stillThere(final TargetQuery query) {
        return piece.stillThere(query);
    }

    @Override
    public Map<String, Double> numbers(final TargetQuery query) {
        return piece.numbers(query);
    }

    @Override
    public List<Anchor> anchors(final TargetQuery query) {
        return piece.anchors(query);
    }

    @Override
    public Set<Block> claimBlocks() {
        return piece.claimBlocks();
    }

    @Override
    public Harvest harvest(final HarvestContext ctx) {
        final ServerLevel level = ctx.player().serverLevel();
        final BlockPos foot = ctx.target().members().getFirst();
        final Optional<ItemStack> stave = ctx.target().identity().dimension().filter(level.dimension()::equals).flatMap(d -> stave(level, foot));
        final Harvest taken = piece.harvest(ctx);
        // while the piece stands, the stave is still in it
        if (stave.isEmpty() || StintApi.workpieces().is(level.getBlockState(foot))) return taken;
        final List<ItemStack> drops = new ArrayList<>(taken.drops());
        drops.add(stave.get());
        return new Harvest(drops, taken.experience(), taken.handedOff(), taken.refused());
    }
}
