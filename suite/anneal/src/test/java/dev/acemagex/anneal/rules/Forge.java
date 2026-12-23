package dev.acemagex.anneal.rules;

import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Fire.Blaze;
import dev.acemagex.anneal.rules.Piece.Blow;
import net.minecraft.resources.ResourceLocation;

/** One piece worked with the shipped numbers, tick by tick on a clock of its own, as the stations work it: what the scripted smiths play. */
final class Forge {

    static final Definitions<String> DEFS = Shipped.definitions();
    static final WorkFile<String> WORK = DEFS.works().get(ResourceLocation.parse("anneal:plain_blade"));
    static final Metal IRON = DEFS.metals().get(ResourceLocation.parse("anneal:iron"));
    static final Fire HEARTH = DEFS.fires().get(ResourceLocation.parse("anneal:forge_hearth"));
    static final Shaping SHAPING = WORK.shaping();

    long now = 1000;
    final Warning warning = new Warning();
    Blaze blaze = Blaze.NONE;
    /** When the smith was first told that this piece burns away; -1 while nothing was said. */
    long told = -1;
    Piece piece = Piece.blank(IRON.air(), now);
    boolean inFire;
    boolean lost;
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

    void intoFire() {
        piece = read();
        laid();
        inFire = true;
    }

    void outOfFire() {
        piece = read().fromFire();
        laid();
        inFire = false;
    }

    private void laid() {
        warning.clear();
        told = -1;
    }

    /** What the station asks before a pull or a blow. */
    private boolean takes(final Piece is) {
        final boolean takes = warning.takes(is, IRON, SHAPING, now);
        if (told < 0 && is.burnt() >= SHAPING.burn().warn()) told = now;
        return takes;
    }

    boolean pull() {
        if (!HEARTH.ready(blaze, now)) return false;
        final Piece is = read();
        blaze = HEARTH.pulled(blaze, now);
        if (takes(is)) lost = true;
        piece = is;
        return true;
    }

    Blow strike() {
        final Piece is = read();
        final Piece.Struck s = is.struck(IRON, SHAPING, takes(is));
        piece = s.piece();
        lost |= s.blow().lost();
        finished |= s.blow() == Blow.FINISHED;
        return s.blow();
    }

    boolean over() {
        return lost || finished;
    }

    double forging() {
        return SHAPING.score(piece);
    }

    Metal.Band band() {
        return IRON.band(read().degrees());
    }
}
