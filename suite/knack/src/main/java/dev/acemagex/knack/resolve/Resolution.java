package dev.acemagex.knack.resolve;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackSlots;
import dev.acemagex.knack.api.KnackSource;
import dev.acemagex.knack.api.Pick;
import dev.acemagex.knack.api.SlotKind;
import dev.acemagex.knack.api.SlotSpec;
import dev.acemagex.knack.api.StoredKnack;
import dev.acemagex.knack.api.ToolType;
import dev.acemagex.knack.data.KnackSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/**
 * What one stack carries, by one set: its tool type, the knacks in effect in slot order, and the conferred knacks stored
 * but not in effect. Pure: the conditions are asked through a predicate, so plain tests need no game.
 */
public record Resolution(Optional<ToolType> toolType, List<KnackOnStack> on, List<StoredKnack> stored) {

    public static final Resolution NONE = new Resolution(Optional.empty(), List.of(), List.of());

    public Resolution {
        on = List.copyOf(on);
        stored = List.copyOf(stored);
    }

    public Optional<KnackOnStack> active() {
        for (final KnackOnStack k : on) if (k.slot().kind() == SlotKind.ACTIVE) return Optional.of(k);
        return Optional.empty();
    }

    /**
     * Resolves a stack: the first tool type (in match order) whose condition holds, then each slot in file order:
     * conferred from the component, innate and derived by their first pick that holds.
     *
     * @param holds asks a condition of the stack alone
     */
    public static Resolution of(final KnackSet set, final KnackSlots slots, final Predicate<Condition> holds) {
        ToolType type = null;
        for (final ToolType t : set.toolTypes()) {
            if (holds.test(t.stacks())) {
                type = t;
                break;
            }
        }
        final List<KnackOnStack> on = new ArrayList<>();
        final List<StoredKnack> stored = new ArrayList<>();
        if (type != null) {
            for (final SlotSpec slot : type.slots()) {
                if (slot.source() == KnackSource.CONFERRED) {
                    final Optional<KnackSlots.Conferred> c = slots.get(slot.id());
                    if (c.isEmpty()) continue;
                    final Optional<KnackDefinition<?>> d = set.knack(c.get().knack());
                    if (d.isEmpty()) stored.add(new StoredKnack(slot.id(), c.get().knack(), c.get().fixed(), Component.translatable("knack.stored.not_loaded")));
                    else if (!slot.knacks().contains(c.get().knack())) stored.add(new StoredKnack(slot.id(), c.get().knack(), c.get().fixed(), Component.translatable("knack.stored.not_allowed")));
                    else on.add(new KnackOnStack(type, slot, KnackSource.CONFERRED, d.get(), c.get().fixed()));
                } else {
                    for (final Pick p : slot.picks()) {
                        if (!holds.test(p.when())) continue;
                        final Optional<KnackDefinition<?>> d = set.knack(p.knack());
                        if (d.isPresent()) on.add(new KnackOnStack(type, slot, slot.source(), d.get(), false));
                        break;
                    }
                }
            }
        }
        // stored in a slot the tool type does not have (or a stack of no tool type)
        for (final Map.Entry<String, KnackSlots.Conferred> e : slots.slots().entrySet()) {
            final boolean slotExists = type != null && type.slot(e.getKey()).filter(s -> s.source() == KnackSource.CONFERRED).isPresent();
            if (!slotExists) stored.add(new StoredKnack(e.getKey(), e.getValue().knack(), e.getValue().fixed(), Component.translatable("knack.stored.slot_gone")));
        }
        return new Resolution(Optional.ofNullable(type), on, stored);
    }
}
