package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The answer to {@link PlayerActions#breakBlock}. The cases are frozen: a new one comes only with a new major version.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public sealed interface BreakResult {

    /** Broken. {@code drops} and {@code experience}: what the break dropped, when the request collected them (else empty and 0). */
    record Broken(BlockState was, List<ItemStack> drops, int experience) implements BreakResult {
        public Broken {
            Objects.requireNonNull(was, "was");
            drops = List.copyOf(drops);
        }
    }

    /** Not broken, and nothing changed. {@code reason}: shown to the player when the caller wants. */
    record Refused(Component reason) implements BreakResult {
        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
