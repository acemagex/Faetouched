package dev.acemagex.cotter.grade;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/** Tells whoever listens what a machine is about to give, and hears what it is to give instead. */
final class Notices {

    private static final Logger LOG = LogUtils.getLogger();
    /** The processes whose listener threw: Cotter's own line comes once for each. The event bus writes one every time. */
    private static final Set<ResourceLocation> THREW = new HashSet<>();

    /** Results as somebody answered them. */
    record Results(List<ItemStack> items, List<FluidStack> fluids) { }

    private Notices() {
    }

    /**
     * Posts one notice, on copies. Empty if nobody changed a thing, and then the machine gives what it would have given. A
     * listener that throws, or was built for another version of what it calls, counts as nobody: a machine would throw again
     * every time the world is loaded.
     */
    static Optional<Results> made(final ResourceLocation process, final Level level, @Nullable final BlockPos pos, final WentIn used, final List<ItemStack> items, final List<FluidStack> fluids) {
        final RuleContext context = RuleContext.of(level).position(pos).item(used.items().isEmpty() ? null : used.items().getFirst()).build();
        final Outputs out;
        try {
            out = MadeEvent.post(process, used.items(), used.fluids(), Outputs.of(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList()), context);
        } catch (final RuntimeException | LinkageError ex) {
            if (THREW.add(process)) LOG.error("Cotter: a listener to what {} makes threw, and the machine gives it plain", process, ex);
            return Optional.empty();
        }
        return same(items, fluids, out.items(), out.fluids()) ? Optional.empty() : Optional.of(new Results(List.copyOf(out.items()), List.copyOf(out.fluids())));
    }

    static boolean same(final List<ItemStack> items, final List<FluidStack> fluids, final List<ItemStack> otherItems, final List<FluidStack> otherFluids) {
        if (!ItemStack.listMatches(items, otherItems) || fluids.size() != otherFluids.size()) return false;
        for (int i = 0; i < fluids.size(); i++) if (!FluidStack.matches(fluids.get(i), otherFluids.get(i))) return false;
        return true;
    }
}
