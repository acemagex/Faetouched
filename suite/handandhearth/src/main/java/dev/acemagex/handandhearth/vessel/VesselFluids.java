package dev.acemagex.handandhearth.vessel;

import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A vessel's fluid, as a pipe or a bucket reaches it.
 *
 * @param by whose bucket it is; null for a machine, which pours in only what a batch takes with all that is there, and draws off only what was made
 */
public record VesselFluids(VesselEntity here, @Nullable ServerPlayer by) implements IFluidHandler {

    private boolean may(final TouchKind kind) {
        return here.getLevel() instanceof ServerLevel && !here.isRemoved() && here.mayTouch(by == null ? HostEntity.MACHINE : new TouchActor.Player(by), kind).passed();
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(final int tank) {
        return here.surface().copy();
    }

    @Override
    public int getTankCapacity(final int tank) {
        return here.block().holds();
    }

    @Override
    public boolean isFluidValid(final int tank, final FluidStack stack) {
        return (by != null || here.machines()) && here.wants(stack);
    }

    @Override
    public int fill(final FluidStack resource, final FluidAction action) {
        final int goes = may(TouchKind.INSERT) ? here.pours(resource, by != null) : 0;
        if (goes > 0 && action.execute()) here.pour(resource, goes);
        return goes;
    }

    @Override
    public FluidStack drain(final FluidStack resource, final FluidAction action) {
        return drain(resource.getAmount(), resource, action);
    }

    @Override
    public FluidStack drain(final int maxDrain, final FluidAction action) {
        return drain(maxDrain, null, action);
    }

    private FluidStack drain(final int most, @Nullable final FluidStack only, final FluidAction action) {
        final FluidStack flows = most > 0 && may(TouchKind.EXTRACT) ? here.flows(by != null, by) : FluidStack.EMPTY;
        if (flows.isEmpty() || only != null && !FluidStack.isSameFluidSameComponents(only, flows)) return FluidStack.EMPTY;
        final FluidStack out = flows.copyWithAmount(Math.min(most, flows.getAmount()));
        if (action.execute()) here.draw(out.getAmount(), by);
        return out;
    }
}
