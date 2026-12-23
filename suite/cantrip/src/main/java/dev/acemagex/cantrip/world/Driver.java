package dev.acemagex.cantrip.world;

import net.minecraft.world.entity.Entity;

/**
 * What drives creatures in place of their own goals: another mod's minds, where there is one. A creature it drives is
 * nobody else's to move (the border with Instinct); it is told a word, and does what it makes of it.
 */
public interface Driver {

    /** Nothing drives anyone. */
    Driver NONE = new Driver() {
        @Override
        public boolean drives(final Entity creature) {
            return false;
        }

        @Override
        public void tell(final Entity creature, final String word, final boolean on) { }
    };

    boolean drives(Entity creature);

    /** Tells it a word, or takes it back; does nothing for one it does not drive now. A word told is told until then, and is
     *  saved with the creature. */
    void tell(Entity creature, String word, boolean on);
}
