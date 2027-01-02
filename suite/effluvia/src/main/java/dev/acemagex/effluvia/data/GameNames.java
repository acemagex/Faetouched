package dev.acemagex.effluvia.data;

/** What the running game has registered, as far as a data file can name it. */
public interface GameNames {

    /** What a block is to the engine. */
    enum Cloud {
        /** There is no such block, or it has no {@code layers} from 1 to 8. */
        NONE,
        /** It has the layers, but another mod or script made it: it does not wake the engine. */
        FOREIGN,
        RISING,
        SINKING
    }

    /** The things a file can name. A tag is never checked: tags load beside these files. */
    enum Kind {
        BLOCK("block"), FLUID("fluid"), ITEM("item"), EFFECT("mob effect"), DAMAGE("damage type"), PARTICLE("particle"),
        EVENT("game event");

        final String word;

        Kind(final String word) {
            this.word = word;
        }
    }

    boolean has(Kind kind, String id);

    Cloud cloud(String block);

    /** Whether the block gives off gas at its random ticks, as its emission file says. */
    boolean gives(String block);

    /** Whether the fluid can stand in the world as a block. A gas's fluid cannot, and would leave air. */
    boolean stands(String fluid);

    boolean air(String block);

    /** Whether the block has this property and it can have this value. */
    boolean hasState(String block, String property, String value);
}
