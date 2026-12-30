package dev.acemagex.cantrip.api.block;

/**
 * The staff stand: it holds one staff upright, for everybody to see. There a player reads each part of it, sets gems on its faces and
 * takes them off, turns it, and compares it with the staff in their hand or on another stand nearby. Its {@code facing} is where the
 * staff's first face points, and changes when the staff is turned.
 */
public class StaffStandBlock extends WorkshopBlock {

    public StaffStandBlock(final Properties properties) {
        super(properties, 4);
    }
}
