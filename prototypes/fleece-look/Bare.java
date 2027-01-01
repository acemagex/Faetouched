import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** Small bare patches for the trial of thin wool: holes cut into the game's own wool texture, every other pixel as it was. {@code java Bare.java <client jar> <png to write>} */
class Bare {
    /** Patches of one to three pixels, as {x, y} from their corner. */
    private static final int[][][] PATCHES = {{{0, 0}}, {{0, 0}, {1, 0}}, {{0, 0}, {0, 1}}, {{0, 0}, {1, 0}, {1, 1}}, {{1, 0}, {0, 1}, {1, 1}}};

    public static void main(final String[] args) throws Exception {
        final BufferedImage wool;
        try (ZipFile jar = new ZipFile(args[0])) {
            wool = ImageIO.read(jar.getInputStream(jar.getEntry("assets/minecraft/textures/entity/sheep/sheep_fur.png")));
        }
        final BufferedImage out = new BufferedImage(wool.getWidth(), wool.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < out.getHeight(); y++) for (int x = 0; x < out.getWidth(); x++) out.setRGB(x, y, wool.getRGB(x, y));
        final Random r = new Random(7);
        int holes = 0;
        // one patch in most fields of 5 by 4 pixels, so that they lie apart
        for (int y = 0; y + 4 <= out.getHeight(); y += 4) for (int x = 0; x + 5 <= out.getWidth(); x += 5) {
            if (r.nextFloat() > 0.75F) continue;
            final int dx = r.nextInt(4), dy = r.nextInt(3);
            for (final int[] p : PATCHES[r.nextInt(PATCHES.length)]) {
                if (out.getRGB(x + dx + p[0], y + dy + p[1]) >>> 24 > 0) holes++;
                out.setRGB(x + dx + p[0], y + dy + p[1], 0);
            }
        }
        final Path to = Path.of(args[1]);
        Files.createDirectories(to.getParent());
        ImageIO.write(out, "png", to.toFile());
        System.out.println(holes + " pixels bare");
    }
}
