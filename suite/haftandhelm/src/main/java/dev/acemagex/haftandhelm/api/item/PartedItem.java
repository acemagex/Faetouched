package dev.acemagex.haftandhelm.api.item;

/** An item whose parts wear: {@link WearingItem}, used in the hand, or {@link WearingArmor}, worn. Not for other mods to implement. */
public interface PartedItem {

    /** The durability the item carries and never loses. Large, so a mod that refuses a nearly broken tool never refuses this. */
    int HIDDEN_POINTS = 1000;
}
