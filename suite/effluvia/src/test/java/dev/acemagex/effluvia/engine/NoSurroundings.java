package dev.acemagex.effluvia.engine;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Reaction;

/** A world with nothing in it but gas. */
class NoSurroundings implements Surroundings {

    static final NoSurroundings INSTANCE = new NoSurroundings();

    @Override
    public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
        return false;
    }

    @Override
    public boolean holds(final int x, final int y, final int z, final Condition condition) {
        return condition == Condition.ALWAYS;
    }

    @Override
    public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
        return false;
    }

    @Override
    public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
        return false;
    }

    @Override
    public void explode(final int x, final int y, final int z, final double power, final boolean fire, final boolean breaksBlocks) {
    }

    @Override
    public void particles(final int x, final int y, final int z, final String particle, final int count) {
    }

    @Override
    public void vibrate(final int x, final int y, final int z, final String event) {
    }

    @Override
    public void bleach(final int x, final int y, final int z, final int radius) {
    }
}
