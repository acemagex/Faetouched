package dev.acemagex.heddle.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * What a harvest gave ({@link TargetSpec#harvest}): drops (the caller gives them to the player, the rest falling at their
 * feet), experience, new targets handed off (a felled log, bucked logs), and how many parts refused (a member that would
 * not break; all of them when the harvest was refused). Immutable: the stacks are copied in and out.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public record Harvest(List<ItemStack> drops, int experience, List<Target> handedOff, int refused) {

    /** Nothing happened. */
    public static final Harvest NOTHING = new Harvest(List.of(), 0, List.of(), 0);

    public Harvest {
        final List<ItemStack> copy = new ArrayList<>();
        for (final ItemStack s : Objects.requireNonNull(drops, "drops")) copy.add(s.copy());
        drops = List.copyOf(copy);
        handedOff = List.copyOf(handedOff);
        if (experience < 0 || refused < 0) throw new IllegalArgumentException("experience and refused are 0 or more");
    }

    /** Copies of the drops. */
    @Override
    public List<ItemStack> drops() {
        final List<ItemStack> out = new ArrayList<>(drops.size());
        for (final ItemStack s : drops) out.add(s.copy());
        return out;
    }
}
