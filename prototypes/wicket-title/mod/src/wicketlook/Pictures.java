package wicketlook;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** What the pictures of the open door show, looked at from where the player comes in. The same measures as in prototypes/wicket-doorway. */
final class Pictures {
    /** Half the side of the square in the middle of the picture that lies wholly inside the open door, in points. */
    private static final int HALF = 120, SQUARE = 10;

    private Pictures() { }

    /** Of the small squares inside the door, how many have about the same colour in both, from 0 to 1. */
    static double alike(String a, String b) {
        try (NativeImage i = read(a); NativeImage j = read(b)) {
            int alike = 0, all = 0;
            for (int x = -HALF; x < HALF; x += SQUARE) for (int y = -HALF; y < HALF; y += SQUARE, all++) {
                int[] c = mean(i, x, y), d = mean(j, x, y);
                int off = 0;
                for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(c[k] - d[k]));
                if (off <= 20) alike++;
            }
            return (double) alike / all;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** How many points inside the door are magenta, as nothing in the land is. */
    static int magenta(String name) {
        try (NativeImage i = read(name)) {
            int n = 0;
            for (int x = -HALF; x < HALF; x++) for (int y = -HALF; y < HALF; y++) {
                int p = i.getPixelRGBA(i.getWidth() / 2 + x, i.getHeight() / 2 + y), r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
                if (r > 70 && b > 60 && Math.abs(r - b) < 45 && g < 0.5 * Math.min(r, b)) n++;
            }
            return n;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private static int[] mean(NativeImage i, int x0, int y0) {
        int[] sum = new int[3];
        for (int x = x0; x < x0 + SQUARE; x++) for (int y = y0; y < y0 + SQUARE; y++) {
            int p = i.getPixelRGBA(i.getWidth() / 2 + x, i.getHeight() / 2 + y);
            for (int k = 0; k < 3; k++) sum[k] += p >> 8 * k & 255;
        }
        for (int k = 0; k < 3; k++) sum[k] /= SQUARE * SQUARE;
        return sum;
    }

    private static NativeImage read(String name) throws IOException {
        try (var in = Files.newInputStream(Path.of("wicketlook/shots", name + ".png"))) { return NativeImage.read(in); }
    }
}
