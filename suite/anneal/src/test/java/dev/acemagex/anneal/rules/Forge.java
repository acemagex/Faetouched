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
    Blaze blaze = Blaze.NONE;
    /** When the smith was first told of the burning it is in, kept here apart from the piece's own word; -1 while nothing was said. */
    long told = -1;
    /** The smith has read that it is burnt to its limit. */
    private boolean saidSpent;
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
        inFire = true;
    }

    void outOfFire() {
        piece = word(read().fromFire());
        inFire = false;
    }

    /** What a station says of the piece as a pull, a blow or lifting it off leaves it. */
    private Piece word(final Piece is) {
        final boolean burns = IRON.band(is.degrees()).burns();
        final boolean spent = is.burnt() >= SHAPING.burn().most();
        // a word counts for the burning it was said in; what says that the next burning is the last counts for good
        if (!burns && !saidSpent) told = -1;
        if (told < 0 && is.burnt() >= SHAPING.burn().warn() && (burns || spent)) told = now;
        saidSpent |= spent;
        return is.warned(IRON, SHAPING);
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
