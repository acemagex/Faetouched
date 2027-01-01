package dev.acemagex.wicket.doorway;

import dev.acemagex.wicket.picture.Rise;
import java.util.Objects;

/**
 * How the doorway looks from picture to picture. Dark while nothing is chosen. Light rises in it from the sill while a world is
 * on its way, as high as that world has come. Once it is there the light fills the doorway, thins out and leaves the view open.
 * Behind somebody who came out of a world it is open at once, and that world's land fades into the dark.
 */
public final class Opening {

    /** LEFT and FADING are a world that the player has just come out of. */
    public enum Way { SHUT, COMING, THERE, LOST, LEFT, FADING }

    /** Seconds the light takes to come on, to go off when the choice is taken back, and to die when a world is lost. */
    static final double KINDLE = 0.6, SNUFF = 0.4, DIE = 1.6;
    /** Seconds the full light takes to thin out, and the view to be covered again. */
    static final double CLEAR = 1.2, COVER = 0.3;
    /** Seconds in which the land that was left fades. */
    static final double FADE = 1;
    /** So high the light must stand before it thins out, and so thin it must be before anybody may step through. */
    static final double FULL = 0.99, THIN = 0.5;

    private Object shown;
    private Rise rise = new Rise();
    private double glow, thinned;
    private Way way = Way.SHUT;

    /** Open at once, for somebody who comes back from the world it stands for: they saw it all the way. */
    public static Opening open(final Object choice) {
        final Opening o = new Opening();
        o.shown = choice;
        o.glow = o.thinned = 1;
        o.way = Way.THERE;
        return o;
    }

    /**
     * One picture later.
     *
     * @param choice what the light stands for. Another one begins at the sill again
     */
    public void step(final Way now, final Object choice, final double progress, final double seconds) {
        final double dt = Math.clamp(seconds, 0, 0.1);
        if (now != Way.SHUT && !Objects.equals(choice, shown)) {
            shown = choice;
            rise = new Rise();
            glow = 0;
        }
        way = now;
        switch (now) {
            case SHUT -> glow = Math.max(0, glow - dt / SNUFF);
            case LEFT, FADING -> glow = 0;
            case LOST -> glow = Math.max(0, glow - dt / DIE);
            case COMING, THERE -> {
                glow = Math.min(1, glow + dt / KINDLE);
                // the last bit belongs to the moment at which it is really there
                rise.step(now == Way.THERE ? 1 : Math.min(progress, 0.97), dt);
            }
        }
        if (now == Way.LEFT) thinned = 1;
        else if (now == Way.THERE && rise.shown() >= FULL) thinned = Math.min(1, thinned + dt / CLEAR);
        else if (now != Way.THERE) thinned = Math.max(0, thinned - dt / (now == Way.FADING ? FADE : COVER));
        // the same choice made once more begins at the sill too
        if (now == Way.SHUT && glow == 0) shown = null;
    }

    /** How strongly the light burns, 0 to 1. */
    public double glow() {
        return glow;
    }

    /** Whether it shows a world that the player came out of. */
    public boolean isLeft() {
        return way == Way.LEFT || way == Way.FADING;
    }

    /** How much there is to be seen of the world it shows, be it light or land, 0 to 1. */
    public double there() {
        return isLeft() ? 1 - veil() : glow;
    }

    /** How high it stands in the doorway, 0 at the sill to 1 at the top. */
    public double level() {
        return rise.shown();
    }

    /** How much of what lies behind is covered: 1 is all of it. */
    public double veil() {
        final double k = 1 - thinned;
        return k * k * (3 - 2 * k);
    }

    /** Whether one may step through: it is there, and one sees that it is. */
    public boolean passable() {
        return way == Way.THERE && veil() < THIN;
    }
}
