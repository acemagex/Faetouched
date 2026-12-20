package dev.acemagex.knack.api;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Condition;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/**
 * One tool type, read from a tool type file ({@code data/<namespace>/knack/tool_type/<path>.json}). Immutable. A stack
 * belongs to the first tool type whose {@link #stacks()} holds, lowest {@link #order()} first, then by ID. Made by
 * Knack only. Since 0.1.0.
 */
public final class ToolType {

    private final ResourceLocation id;
    private final int order;
    private final Condition stacks;
    private final List<SlotSpec> slots;
    private final JsonObject source;

    /** Knack's readers make these; a mod never does. */
    @ApiStatus.Internal
    public ToolType(final ResourceLocation id, final int order, final Condition stacks, final List<SlotSpec> slots, final JsonObject source) {
        this.id = Objects.requireNonNull(id, "id");
        this.order = order;
        this.stacks = Objects.requireNonNull(stacks, "stacks");
        this.slots = List.copyOf(slots);
        this.source = source.deepCopy();
    }

    public ResourceLocation id() {
        return id;
    }

    public int order() {
        return order;
    }

    /** Answers on a client (refused at load otherwise); asked of the stack alone. */
    public Condition stacks() {
        return stacks;
    }

    /** In file order; at most one {@link SlotKind#ACTIVE}. */
    public List<SlotSpec> slots() {
        return slots;
    }

    public Optional<SlotSpec> slot(final String slotId) {
        for (final SlotSpec s : slots) if (s.id().equals(slotId)) return Optional.of(s);
        return Optional.empty();
    }

    public Optional<SlotSpec> activeSlot() {
        for (final SlotSpec s : slots) if (s.kind() == SlotKind.ACTIVE) return Optional.of(s);
        return Optional.empty();
    }

    /** A copy of the file as accepted. */
    public JsonObject source() {
        return source.deepCopy();
    }

    @Override
    public String toString() {
        return "ToolType[" + id + ", order " + order + "]";
    }
}
