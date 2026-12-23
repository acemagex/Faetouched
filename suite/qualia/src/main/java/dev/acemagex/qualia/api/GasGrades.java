package dev.acemagex.qualia.api;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Optional;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * What a gas engine does with {@link GasGrade grades}, from {@link QualiaApi#gas()}. It reads the server's definitions, so
 * it is for the server's side; {@link #codec()} and a grade itself may be used on any thread. Nothing here touches a world.
 *
 * <p>Since 0.11.0. Documentation: suite/qualia/docs/gases.md.
 */
@ApiStatus.NonExtendable
public interface GasGrades {

    /** The most gas one side of a {@link #merge} may have, in the caller's own unit. */
    int MAX_AMOUNT = 1 << 18;

    /**
     * What gas of two grades is once it is one. A {@code weighted} quale becomes the mean by amount, kept finer than its
     * stored value, so many small joins add up to no drift, but for a hair from cell to cell where gas streams one way; any
     * other rule, and {@code weighted} on a shape that a mod registered, combines the shown values, a share counted in this
     * one join. It never refuses: an undeclared quale stays where both sides hold the same and is left out otherwise.
     *
     * @param amountA how much gas was there, 0 to {@link #MAX_AMOUNT} (layers, millibuckets, any unit both sides share)
     */
    @Nullable
    GasGrade merge(@Nullable GasGrade a, int amountA, @Nullable GasGrade b, int amountB);

    /** What a cell of this grade shows of a quale; its default for plain gas and for a quale that is not for gas. Empty when it is not declared. */
    Optional<QualeValue> value(@Nullable GasGrade grade, ResourceLocation quale);

    /**
     * This grade with one quale set as data writes it ("fair", 70, 2.5): how gas gets its first quality. Refused: an
     * undeclared quale, one that is not for gas, a value the shape cannot take. Empty when the outcome is plain gas.
     */
    DataResult<Optional<GasGrade>> with(@Nullable GasGrade grade, ResourceLocation quale, JsonElement written);

    /**
     * Gas goes into a tank: writes on the stack what it shows of every quale that is for fluids too, in place of what the
     * stack held, and gives the remainder tag to keep beside it ({@code null} when nothing is left over). With the tag,
     * {@link #fromTank} and Heddle's merges know the finer value. An empty stack is left as it is.
     */
    @Nullable
    Tag intoTank(@Nullable GasGrade grade, FluidStack stack);

    /** Gas comes out of a tank: the grade of a stack, with the remainder tag its holder kept. What is for liquids only stays behind. */
    @Nullable
    GasGrade fromTank(FluidStack stack, @Nullable Tag remainder);

    /**
     * Writes on the stack what the gas shows of every quale that is for gas, in place of what it held: for the fluid stack
     * of a rule's context, which {@code "carrier": "gas"} reads. Not for a tank.
     */
    void forRules(@Nullable GasGrade grade, FluidStack stack);

    /** The saved form of a grade that is not plain. It needs no definitions, and what it reads is the shared object. */
    Codec<GasGrade> codec();
}
