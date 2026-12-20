package dev.acemagex.qualia.display;

import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A block's tanks and their qualia: the half of Qualia's Jade lines that needs no Jade, so {@code /qualia lines block}
 * gives the same lines on a server with no Jade and no client.
 */
public final class Tanks {

    private Tanks() {
    }

    /** Copies of the fluids in the block's tanks (its fluid handler, no side) that carry Qualia data. */
    public static List<FluidStack> graded(final QualiaCore core, final Level level, final BlockPos pos) {
        final List<FluidStack> out = new ArrayList<>();
        final IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (handler == null) return out;
        for (int i = 0; i < handler.getTanks(); i++) {
            final FluidStack f = handler.getFluidInTank(i);
            if (!f.isEmpty() && core.stacks().get(f) != null) out.add(f.copy());
        }
        return out;
    }

    /**
     * The lines for these fluids: each fluid's formatter lines, and when more than one fluid has lines, each group
     * after a line with the fluid's name.
     */
    public static List<Component> lines(final QualiaCore core, final Level level, final List<FluidStack> fluids) {
        final List<List<Component>> groups = new ArrayList<>();
        final List<FluidStack> named = new ArrayList<>();
        for (final FluidStack f : fluids) {
            final List<Component> l = core.lines(RuleContext.of(level).fluid(f).build(), Carrier.FLUID);
            if (l.isEmpty()) continue;
            groups.add(l);
            named.add(f);
        }
        final List<Component> out = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            if (groups.size() > 1) out.add(named.get(i).getHoverName().copy());
            out.addAll(groups.get(i));
        }
        return out;
    }
}
