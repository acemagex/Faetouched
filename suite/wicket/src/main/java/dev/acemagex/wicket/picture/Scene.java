package dev.acemagex.wicket.picture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.wicket.picture.Brush.Sheet;
import java.util.ArrayList;
import java.util.List;

/**
 * The picture that a castle brings in its own file ({@code picture/picture.json} and its sheets), where {@link Night} is the one of
 * Wicket's own castle. It is painted from the castle's blocks, so each of its pixels lies where the real castle shows the same. The
 * sheets are laid over each other by a shader; here is where they lie in a window, and what is drawn over them: the stars, and a little
 * dark behind the words.
 */
public final class Scene {

    /** What a file may ask for: more would only fill the graphics card. */
    private static final int LARGEST = 2048;
    private static final int STRIPS = 3, NIGHT = 0x060818;
    private static final int[][] BESIDE = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** A strip of clouds: the name of its sheet, and how many pixels of it go by in a second. */
    public record Strip(String file, double speed) {
    }

    /** In pixels of the sheets. */
    public record Moon(double x, double y, double radius) {
    }

    /** The clouds in front sink in the middle of the picture, so that one sees what hangs under the land: where, how wide to each side, how deep. */
    public record Dip(double x, double wide, double deep) {
    }

    private record Star(int x, int y, int size, double phase, int colour, double fromTheMoon) {
    }

    private final int wide, high;
    private final double focal, pitch, words;
    private final Moon moon;
    private final Dip dip;
    private final List<Strip> strips = new ArrayList<>();
    private final List<Star> stars = new ArrayList<>();
    /** One pixel of the sheets in pixels of the screen, and where the sheets' corner lies in it. */
    private double dot, left, top;

    private Scene(final JsonObject o) {
        wide = o.get("wide").getAsInt();
        high = o.get("high").getAsInt();
        if (wide < 1 || high < 1 || wide > LARGEST || high > LARGEST) throw new IllegalArgumentException("its sheets must be 1 to " + LARGEST + " pixels wide and high");
        focal = o.get("focal").getAsDouble();
        if (!(focal > 0)) throw new IllegalArgumentException("focal must be more than 0");
        pitch = o.get("pitch").getAsDouble();
        words = o.get("words").getAsDouble();
        final JsonObject m = o.getAsJsonObject("moon"), d = o.getAsJsonObject("dip");
        moon = new Moon(m.get("x").getAsDouble(), m.get("y").getAsDouble(), m.get("r").getAsDouble());
        dip = new Dip(d.get("x").getAsDouble(), d.get("wide").getAsDouble(), d.get("deep").getAsDouble());
        for (final JsonElement e : o.getAsJsonArray("strips")) strips.add(new Strip(e.getAsJsonObject().get("file").getAsString(), e.getAsJsonObject().get("speed").getAsDouble()));
        // the card divides by the first two, and by what is below none no two cards take a remainder alike
        if (!(moon.radius > 0) || !(dip.wide > 0)) throw new IllegalArgumentException("the moon's r and the dip's wide must be more than 0");
        if (strips.stream().anyMatch(s -> !(s.speed >= 0))) throw new IllegalArgumentException("no strip may have a speed below 0");
        if (strips.size() != STRIPS) throw new IllegalArgumentException("it must have " + STRIPS + " strips, the last one before the castle");
        for (final JsonElement e : o.getAsJsonArray("stars")) {
            final JsonArray s = e.getAsJsonArray();
            final int x = s.get(0).getAsInt(), y = s.get(1).getAsInt();
            stars.add(new Star(x, y, s.get(2).getAsInt(), s.get(3).getAsDouble(), s.get(4).getAsInt() == 1 ? 0xFFE2B2 : 0xD6E4FF, Math.hypot(x - moon.x, y - moon.y) / moon.radius));
        }
    }

    /** @throws IllegalArgumentException with what is wrong with it */
    public static Scene read(final String json) {
        try {
            return new Scene(JsonParser.parseString(json).getAsJsonObject());
        } catch (final IllegalArgumentException e) {
            throw e;
        } catch (final RuntimeException e) {
            throw new IllegalArgumentException("picture.json can't be read: " + e.getMessage(), e);
        }
    }

    public int wide() {
        return wide;
    }

    public int high() {
        return high;
    }

    /** How many pixels the picture's plane lies before the eye. */
    public double focal() {
        return focal;
    }

    public Moon moon() {
        return moon;
    }

    public Dip dip() {
        return dip;
    }

    public List<Strip> strips() {
        return strips;
    }

    /** Where the words begin, as a part of the height. */
    public double words() {
        return words;
    }

    /**
     * A whole number, so that no pixel is wider than its neighbour. Only a window of so odd a shape that the sheets would end in it
     * gets larger ones.
     */
    private double dot(final double wide, final double high) {
        return Math.max(Math.max(1, Math.floor(Math.min(high / (this.high / 1.5), wide / (this.wide / 2.2)))), Math.max(wide / this.wide, high / this.high));
    }

    /** As {@link Night#field}. */
    public double field(final double wide, final double high) {
        return 2 * Math.toDegrees(Math.atan(high / 2 / (dot(wide, high) * focal)));
    }

    /** As {@link Night#pitch}. The sheets' middle row is what lies straight ahead. */
    public double pitch() {
        return pitch;
    }

    /** Which part of the sheets a window shows: left, top, right, bottom, in their pixels. Their middle is always its middle. */
    public double[] part(final double wide, final double high) {
        final double dot = dot(wide, high), across = wide / dot / 2, down = high / dot / 2;
        return new double[] {this.wide / 2.0 - across, this.high / 2.0 - down, this.wide / 2.0 + across, this.high / 2.0 + down};
    }

    /** What lies over the sheets. */
    public void draw(final Brush brush, final double wide, final double high, final double shown, final double time) {
        dot = dot(wide, high);
        final double[] part = part(wide, high);
        left = part[0];
        top = part[1];
        final double grown = smooth(shown / 0.95);
        brush.take(Sheet.PLAIN);
        for (final Star s : stars) {
            final double k = (0.35 + 0.65 * Math.abs(Math.sin(time * (0.5 + s.phase) + s.phase * 40))) * Math.clamp(s.fromTheMoon / 4.5 - 0.35 * grown, 0, 1);
            spot(brush, s.x, s.y, s.colour, k * (s.size > 0 ? 0.95 : 0.55));
            if (s.size == 2) for (final int[] b : BESIDE) spot(brush, s.x + b[0], s.y + b[1], s.colour, k * 0.4);
        }
        brush.plain(0, high * (words - 0.07), wide, high * words, Night.ink(NIGHT, 0), Night.ink(NIGHT, 0.44));
        brush.plain(0, high * words, wide, high, Night.ink(NIGHT, 0.44), Night.ink(NIGHT, 0.44));
    }

    /** One pixel of the picture. */
    private void spot(final Brush brush, final double x, final double y, final int colour, final double strong) {
        final double from = (Math.round(x) - left) * dot, down = (Math.round(y) - top) * dot;
        final int c = Night.ink(colour, strong);
        brush.plain(from, down, from + dot, down + dot, c, c);
    }

    private static double smooth(final double k) {
        final double c = Math.clamp(k, 0, 1);
        return c * c * (3 - 2 * c);
    }
}
