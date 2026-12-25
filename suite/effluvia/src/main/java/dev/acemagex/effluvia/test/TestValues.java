package dev.acemagex.effluvia.test;

import com.mojang.serialization.Codec;
import dev.acemagex.effluvia.world.Gradings;
import dev.acemagex.effluvia.world.StackGrading;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.heddle.api.Merged;
import dev.acemagex.heddle.api.Merger;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A value in percent on the test gases: Qualia's, by the test data's quale, where Qualia is installed, and else a stand-in's.
 * Both mix by amount, count gas without a value as 0, and show whole percents, rounded down.
 */
final class TestValues {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "effluvia");
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> VALUE = COMPONENTS.registerComponentType("test_value",
            b -> b.persistent(Codec.INT));
    private static final ResourceLocation QUALIA = ResourceLocation.fromNamespaceAndPath("qualia", "values");
    private static final String QUALE = "effluvia_test:value";

    private TestValues() {
    }

    static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        if (Gradings.current() == StackGrading.UNKNOWN) {
            Gradings.use(new StandIn());
            modBus.addListener(RegisterHeddleEvent.class, e -> e.merger(VALUE.get(), new Mixer()));
        }
    }

    static FluidStack gas(final Fluid fluid, final int mb, final int percent) {
        final FluidStack stack = new FluidStack(fluid, mb);
        if (percent > 0) {
            BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(QUALIA).ifPresentOrElse(type -> setQualia(stack, type, percent), () -> stack.set(VALUE, percent));
        }
        return stack;
    }

    private static <T> void setQualia(final FluidStack stack, final DataComponentType<T> type, final int percent) {
        final CompoundTag values = new CompoundTag();
        values.putInt(QUALE, percent);
        final CompoundTag saved = new CompoundTag();
        saved.putInt("format", 1);
        saved.put("values", values);
        stack.set(type, type.codecOrThrow().parse(NbtOps.INSTANCE, saved).getOrThrow());
    }

    static Object grade(final Fluid fluid, final int percent) {
        return Gradings.current().fromStack(gas(fluid, 1000, percent));
    }

    /** Whether a stack shows this value and nothing else. */
    static boolean shows(final FluidStack stack, final int percent) {
        return !stack.isEmpty() && FluidStack.matches(stack, gas(stack.getFluid(), stack.getAmount(), percent));
    }

    private static Integer shown(final double value) {
        return value < 1 ? null : (int) value;
    }

    private static Tag left(final double value) {
        return value == (int) value ? null : DoubleTag.valueOf(value);
    }

    private static final class StandIn implements StackGrading {
        private static double value(final Object grade) {
            return grade == null ? 0 : (Double) grade;
        }

        @Override
        public Object merge(final Object there, final int layers, final Object comes, final int more) {
            final double mean = (value(there) * layers + value(comes) * more) / (layers + more);
            return mean == 0 ? null : (Object) mean;
        }

        @Override
        public Codec<Object> codec() {
            return Codec.DOUBLE.xmap(d -> d, o -> (Double) o);
        }

        @Override
        public Map<DataComponentType<?>, Tag> intoTank(final Object grade, final FluidStack stack) {
            stack.set(VALUE, shown(value(grade)));
            final Tag left = left(value(grade));
            return left == null ? Map.of() : Map.of(VALUE.get(), left);
        }

        @Override
        public Object fromStack(final FluidStack stack) {
            final Integer percent = stack.get(VALUE);
            return percent == null ? null : (Object) (double) percent;
        }
    }

    private static final class Mixer implements Merger<Integer> {
        @Override
        public Merged<Integer> merge(final Integer a, final long amountA, final Integer b, final long amountB) {
            return merge(null, List.of(new MergePortion<>(a, amountA), new MergePortion<>(b, amountB)));
        }

        @Override
        public Merged<Integer> merge(final MergeContext context, final List<MergePortion<Integer>> portions) {
            double sum = 0;
            long amount = 0;
            for (final MergePortion<Integer> p : portions) {
                sum += p.amount() * (p.remainder() instanceof final NumericTag exact ? exact.getAsDouble() : Objects.requireNonNullElse(p.value(), 0));
                amount += p.amount();
            }
            final double mean = sum / amount;
            return shown(mean) == null ? Merged.absent(left(mean)) : Merged.value(shown(mean), left(mean));
        }
    }
}
