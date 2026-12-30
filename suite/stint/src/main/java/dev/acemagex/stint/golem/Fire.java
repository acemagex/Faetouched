package dev.acemagex.stint.golem;

/** A hearth's fire as numbers: the ticks left of the piece of fuel that burns now, and how many pieces lie ready. */
record Fire(int left, int pieces) {

    Fire {
        if (left < 0 || pieces < 0) throw new IllegalArgumentException("a fire has no less than nothing: " + left + ", " + pieces);
    }

    boolean cold() {
        return left == 0 && pieces == 0;
    }

    /**
     * After a tick of burning.
     *
     * @param worth the ticks one piece of its fuel burns
     */
    Fire burnt(final int worth) {
        if (left > 0) return new Fire(left - 1, pieces);
        return pieces > 0 && worth > 0 ? new Fire(worth - 1, pieces - 1) : new Fire(0, 0);
    }
}
