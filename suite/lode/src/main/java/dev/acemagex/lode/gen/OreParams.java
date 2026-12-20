package dev.acemagex.lode.gen;

/**
 * An ore's numbers, as the planner reads them (sketch section 2): no game types, so the planner is tested without the
 * game. The data file's reader has already checked every range.
 *
 * @param chance         one chunk in this many gets the ore's roll
 * @param count          veins sought in a chunk that wins the roll
 * @param sizeMin        the least blocks in a vein (at least 8)
 * @param sizeTypical    the peak of the size triangle
 * @param sizeMax        the most blocks in a vein (at most 64)
 * @param heightMin      the lowest y a vein's first block is drawn from
 * @param heightMax      the highest y a vein's first block is drawn from
 * @param heightTriangle whether heights near the middle are drawn more often
 * @param spacing        the least distance from this ore's veins to another vein's block, as the largest of the three
 *                       axis gaps; between two veins the larger of their two spacings holds
 * @param cover          cover thickness round every face; 0 lets a vein show
 * @param stringy        grow along the last block taken instead of round the first
 * @param tries          spots tried for each vein sought
 * @param widest         the largest spacing of any ore the server holds (at least {@code spacing}): the margin is taken
 *                       from it, so veins of two ores in neighbouring chunks keep the larger spacing too
 */
public record OreParams(int chance, int count, int sizeMin, int sizeTypical, int sizeMax, int heightMin, int heightMax,
                        boolean heightTriangle, int spacing, int cover, boolean stringy, int tries, int widest) {

    /** The least size the generator ever places, whatever a file says (the floor the pack's veins need). */
    public static final int FLOOR = 8;
    /** The most blocks the generator ever places in one vein. */
    public static final int CEILING = 64;

    public OreParams {
        widest = Math.max(widest, spacing);
    }

    /** The same numbers, with the widest spacing among every ore the server holds. */
    public OreParams withWidest(final int w) {
        return new OreParams(chance, count, sizeMin, sizeTypical, sizeMax, heightMin, heightMax, heightTriangle, spacing,
                cover, stringy, tries, w);
    }

    /**
     * The margin, in blocks, a vein keeps from the chunk's sides, so that it and every block it reads stay in the chunk
     * and veins in neighbouring chunks are at least {@code 2m + 1 >= widest} apart, whichever two ores they are
     * (sketch section 4). {@code ceil((widest - 1) / 2)} is {@code widest / 2} in integer division.
     */
    public int margin() {
        return Math.max(1, Math.max(cover, widest / 2));
    }
}
