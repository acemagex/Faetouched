package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Charge;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/** A knack's costs, paid in the tool's wear; a knack never breaks its own tool. Implemented by Knack only; reached
 *  through {@link KnackApi#costs()}. Server thread. Since 0.1.0. */
public interface KnackCosts {

    /** The knack's cost at {@code when} for this moment (0 when its file has none there), evaluated with the player as
     *  actor and the carried stack as item, rounded to the nearest whole number, never below 0. */
    int amount(KnackContext<?> knack, CostWhen when);

    /** Simulates the cost: would it break the tool? breakingNext: the block a break is about to take. */
    Charge check(KnackContext<?> knack, CostWhen when, @Nullable BlockPos breakingNext);

    /** Takes it unless it would break the tool; on {@code WouldBreak} tells the player (at most once a second) and calls
     *  the behaviour's {@code costRefused}. {@code Charge.Taken(0)} when the amount is 0. */
    Charge take(KnackContext<?> knack, CostWhen when, @Nullable BlockPos breakingNext);
}
