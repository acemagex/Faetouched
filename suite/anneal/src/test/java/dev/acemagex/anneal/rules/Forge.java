package dev.acemagex.anneal.rules;

import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Fire.Blaze;
import dev.acemagex.anneal.rules.Piece.Blow;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;

/** One piece worked with the shipped numbers, tick by tick on a clock of its own, as the stations work it: what the scripted smiths play. */
final class Forge {

    static final Definitions<String> DEFS = Shipped.definitions();
    static final WorkFile<String> WORK = DEFS.works().get(ResourceLocation.parse("anneal:plain_blade"));
    static final Metal IRON = DEFS.metals().get(ResourceLocation.parse("anneal:iron"));
    static final Fire HEARTH = DEFS.fires().get(ResourceLocation.parse("anneal:forge_hearth"));
    static final Shaping SHAPING = WORK.shaping();
    /** The same work with no quench after the last blow: what the hammer alone makes of it. */
    static final Shaping WITHOUT_QUENCH = new Shaping(SHAPING.blows(), SHAPING.chill(), SHAPING.burn(), SHAPING.crack(), SHAPING.forging(), Optional.empty());

    long now = 1000;
    Blaze blaze = Blaze.NONE;
    /** When the smith was first told that the piece is at its limit, kept here apart from the piece's own word; -1 before that. */
    long told = -1;
    Piece piece = Piece.blank(IRON.air(), now);
    boolean inFire;
    boolean lost;
    /** It has all its blows. */
    boolean finished;

    private Course course() {
        return inFire ? HEARTH.heating(IRON, piece, blaze) : IRON.cooling(piece.degrees());
    }

    /** The piece as it is now, nothing stored. */
    Piece read() {
        return piece.settled(course(), IRON, SHAPING, now);
    }

    void wait(final int ticks) {
        now += ticks;
    }

    /** Waits tick by tick; a wait that never ends fails instead of holding up every build behind it. */
    void until(final BooleanSupplier done, final String what) {
        for (int t = 0; !done.getAsBoolean(); t++) {
            if (t >= 5000) throw new AssertionError("waited 5000 ticks for " + what + ": " + read());
            wait(1);
        }
    }

    void intoFire() {
        piece = word(read());
        inFire = true;
    }

    void outOfFire() {
        piece = word(read().fromFire());
        inFire = false;
    }

    /** What a station says of the piece as a pull, a blow, laying it down or lifting it off leaves it. */
    private Piece word(final Piece is) {
        if (told < 0 && is.burnt() >= SHAPING.burn().most()) told = now;
        return is.warned(SHAPING);
    }

    boolean pull() {
        if (!HEARTH.ready(blaze, now)) return false;
        final Piece is = read();
        blaze = HEARTH.pulled(blaze, now);
        if (is.taken(IRON, SHAPING)) lost = true;
        else piece = word(is);
        return true;
    }

    Blow strike() {
        final Piece is = read();
        final Piece.Struck s = is.struck(IRON, SHAPING);
        lost |= s.blow().lost();
        piece = lost ? is : word(s.piece());
        finished |= s.blow() == Blow.FORGED;
        return s.blow();
    }

    boolean over() {
        return lost || finished;
    }

    /** How well it was hammered, whatever the quench makes of it. */
    double forging() {
        return WITHOUT_QUENCH.score(piece);
    }

    Metal.Band band() {
        return IRON.band(read().degrees());
    }
}
