package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.BathFile;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Plunge;
import dev.acemagex.anneal.rules.Piece.Plunged;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** The quench trough: a bucket of something to quench in, and a piece held over it, cooling, until it is plunged. */
public final class TroughEntity extends StationEntity {

    /** A plunge as it was: the piece as it went in, the bath, what came out and what the plunge did. */
    public record Quench(Reading plunged, BathFile bath, Piece after, Plunge plunge) { }

    /** It takes only what some bath file names. No pipe reaches it, as none reaches a piece. */
    private final FluidTank tank = new FluidTank(FluidType.BUCKET_VOLUME, f -> level != null && bath(level, f).isPresent()) {
        @Override
        protected void onContentsChanged() {
            changed();
        }
    };

    public TroughEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.TROUGH.get(), pos, state);
    }

    /** Over the bath, not in it: it cools in air. */
    @Override
    protected Course course(final Metal metal, final Piece piece) {
        return metal.cooling(piece.degrees());
    }

    FluidTank tank() {
        return tank;
    }

    /** Fills it as a bucket would (server). */
    public void fill(final FluidStack fluid) {
        tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
    }

    public FluidStack fluid() {
        return tank.getFluid();
    }

    /** What a piece plunged here goes into; empty with an empty trough, or a fluid whose bath file has gone. */
    public Optional<BathFile> bath() {
        return level == null ? Optional.empty() : bath(level, tank.getFluid());
    }

    /** The bath of a fluid: the file that names it, before one that names a tag it is in; of several tags the first by its file's ID. */
    static Optional<BathFile> bath(final Level level, final FluidStack fluid) {
        if (fluid.isEmpty()) return Optional.empty();
        final Definitions<Item> defs = AnnealData.of(level);
        final ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        return defs.baths().entrySet().stream().filter(e -> is(fluid, id, e.getValue().fluid()))
                .min(Comparator.<Map.Entry<ResourceLocation, BathFile>, Boolean>comparing(e -> e.getValue().fluid().tag()).thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getValue);
    }

    private static boolean is(final FluidStack fluid, final ResourceLocation id, final BathFile.Fluid named) {
        return named.tag() ? fluid.is(TagKey.<Fluid>create(Registries.FLUID, named.id())) : named.id().equals(id);
    }

    /**
     * The piece goes into the bath (server); empty when there is no piece or no bath. What a crack too many leaves falls beside it.
     *
     * @param straight how true it was drawn down the line, 0 to 1
     * @param pressed  when the smith began to push it in: its colour then is what counts
     */
    public Optional<Quench> plunge(final double straight, final long pressed) {
        final Optional<BathFile> bath = bath();
        final Optional<Reading> reading = readingAt(Math.min(pressed, now()));
        if (bath.isEmpty() || reading.isEmpty()) return Optional.empty();
        final Reading r = reading.get();
        final Plunged p = r.now().plunged(r.metal(), r.work().shaping(), bath.get().rules(), straight);
        if (p.plunge() == Plunge.BROKEN) lose(r.work().brokenLeaves());
        else write(p.piece());
        return Optional.of(new Quench(r, bath.get(), p.piece(), p.plunge()));
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}
