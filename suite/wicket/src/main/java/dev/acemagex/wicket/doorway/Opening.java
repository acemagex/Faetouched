package dev.acemagex.wicket.doorway;

import dev.acemagex.wicket.picture.Rise;
import java.util.Objects;

/**
 * How the doorway looks from picture to picture. A night with stars while nothing is chosen. It turns into a whirl of stars while a
 * world is on its way, as strong as that world has come, and gold flows up its frame as high. Once the world is there the gold
 * fills the doorway, and its middle opens onto it. If that world is given up, the same runs back quickly. Behind somebody who came
 * out of a world it is open at once, and that world's land fades into the night.
 */
public final class Opening {

    /** LEFT and FADING are a world that the player has just come out of. */
    public enum Way { SHUT, COMING, THERE, LOST, LEFT, FADING }

    /** Seconds the gold on the wheel takes to come on, to go off when the choice is taken back, and to die when a world is lost. */
    static final double KINDLE = 0.6, SNUFF = 0.4, DIE = 1.6;
    /** How fast the gold runs back down the frame, by share a second, when another is chosen or none, and when a world is lost. */
    static final double FALLS = 8, SINKS = 2.5;
    /** Seconds from the last of the gold until the whole doorway is open, and from there back to the night. */
    static final double OPENS = 3.2, SHUTS = 0.5;
    /** Seconds until the land that was left is covered, if another world is chosen before it fades. */
    static final double COVER = 0.3;
    /** Seconds in which the land that was left fades. */
    static final double FADE = 1;
    /** So high the gold must stand before the door opens, and so far it must be open before anybody may step through: a hole as high as they are. */
    static final double FULL = 0.99, WIDE = 0.6;
    /** From here on the world is seen in the middle. Before it the gold only spreads. */
    static final double TEARS = 0.34;

    /** So near that nobody sees the rest of the way. */
    private static final double NEAR = 0.002;

    private Object shown;
    private Rise rise = new Rise();
    private double glow, level, opened, bare;
    private Way way = Way.SHUT;

    /** Open at once, for somebody who comes back from the world it stands for: they saw it all the way. */
    public static Opening open(final Object choice) {
        final Opening o = new Opening();
        o.shown = choice;
        o.glow = o.opened = o.level = 1;
        while (o.rise.step(1, 0.1) < 1) ;
        o.way = Way.THERE;
        return o;
    }

    /**
     * One picture later.
     *
     * @param choice what the gold stands for. Another one begins at the sill again, once the old gold has run down
     */
    public void step(final Way now, final Object choice, final double progress, final double seconds) {
        final double dt = Math.clamp(seconds, 0, 0.1);
        if (now != Way.SHUT && !Objects.equals(choice, shown)) {
            shown = choice;
            rise = new Rise();
            glow = 0;
        }
        final boolean comes = now == Way.COMING || now == Way.THERE;
        // the same one chosen once more begins at the sill too
        if (!comes) rise = new Rise();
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
        final double aim = comes ? rise.shown() : 0;
        final double next = aim + (level - aim) * Math.exp(-dt * (now == Way.LOST ? SINKS : FALLS));
        // behind somebody who came out of it all of the gold is still there
        level = now == Way.LEFT ? 1 : aim >= level || next - aim < NEAR ? aim : next;

        if (isLeft()) opened = 0;
        else if (now == Way.THERE && rise.shown() >= FULL) opened = Math.min(1, opened + dt / OPENS);
        else opened = Math.max(0, opened - dt / SHUTS);
        bare = now == Way.LEFT ? 1 : Math.max(0, bare - dt / (now == Way.FADING ? FADE : COVER));
    }

    /** How strongly the gold on the wheel shines, 0 to 1. */
    public double glow() {
        return glow;
    }

    /** Whether it shows a world that the player came out of. */
    public boolean isLeft() {
        return way == Way.LEFT || way == Way.FADING;
    }

    /** How much there is to be seen of the world it shows, be it gold or land, 0 to 1. */
    public double there() {
        return isLeft() ? 1 - cover() : glow;
    }

    /** How far the world has come, 0 to 1: how strong the whirl is, and how high the gold stands on the frame. */
    public double level() {
        return level;
    }

    /** How far the door has opened, 0 to 1. The stars' own picture has the hole. */
    public double open() {
        return opened;
    }

    /** How much of that picture lies over what is behind it: 1 is all of it. */
    public double cover() {
        return 1 - Bloom.smooth(bare);
    }

    /** How calm the gold is on the wheel, 0 to 1: all of it once the world is seen. */
    public double calm() {
        return isLeft() ? 1 : Math.max(Bloom.smooth((opened - TEARS) / (1 - TEARS)), 1 - cover());
    }

    /** Whether nothing of a world is seen. */
    public boolean isCovered() {
        return bare == 0 && opened <= TEARS;
    }

    /** Whether one may step through: it is there, and one sees that it is. */
    public boolean passable() {
        return way == Way.THERE && rise.shown() >= FULL && opened >= WIDE;
    }
}
