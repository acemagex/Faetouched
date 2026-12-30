package dev.acemagex.heddle.api;

import java.util.Objects;

/**
 * A slot something is worn in ({@link Worn}): its group ({@link #ARMOR} or {@link #CURIOS}; more may come), its ID
 * within the group (an armour slot's name, {@code head} to {@code body}; a Curios slot type, {@code ring}) and its index
 * there (0 for armour; the place among that type's slots for Curios).
 *
 * <p>Since 0.11.0 (suite/heddle/docs/zone-watches-and-input.md).
 */
public record WornSlot(String group, String id, int index) {
    /** Armour: id is the {@code EquipmentSlot}'s name, index 0. */
    public static final String ARMOR = "armor";
    /** A Curios slot: id is its slot type, index its place among them. */
    public static final String CURIOS = "curios";

    public WornSlot {
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(id, "id");
        if (index < 0) throw new IllegalArgumentException("a worn slot's index is 0 or more, not " + index);
    }
}
