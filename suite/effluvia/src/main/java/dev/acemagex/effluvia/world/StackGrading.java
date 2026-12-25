package dev.acemagex.effluvia.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import dev.acemagex.effluvia.engine.Grading;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;

/** Grades that can be saved, and that go into tanks and come out of them. One mod knows them: see {@link Gradings}. */
public interface StackGrading extends Grading {

    /** Nobody knows the grades. What a chunk was saved with stays as it was written, and is written so again. */
    StackGrading UNKNOWN = new StackGrading() {
        @Override
        public Object merge(final Object there, final int layers, final Object comes, final int more) {
            return Grading.UNKNOWN.merge(there, layers, comes, more);
        }

        @Override
        public Codec<Object> codec() {
            return Codec.PASSTHROUGH.xmap(d -> d, o -> (Dynamic<?>) o);
        }

        @Override
        public Map<DataComponentType<?>, Tag> intoTank(final Object grade, final FluidStack stack) {
            return Map.of();
        }

        @Override
        public Object fromStack(final FluidStack stack) {
            return null;
        }
    };

    /** The saved form of a grade that is not plain. It may be used on any thread. */
    Codec<Object> codec();

    /**
     * Writes on a stack what gas of this grade shows, in place of what the stack showed.
     *
     * @return what the stack cannot hold, for the tank to keep beside it as Heddle's mergers ask
     */
    Map<DataComponentType<?>, Tag> intoTank(Object grade, FluidStack stack);

    /** The grade of gas that comes out of a stack, null for plain gas. */
    Object fromStack(FluidStack stack);
}
