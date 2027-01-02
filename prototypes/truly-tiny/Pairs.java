import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/**
 * Lays the pictures of run.js --lights side by side, and says how bright each half of a pair is.
 *
 * <pre>java Pairs.java (folder of pairs) [(that of an earlier run)]</pre>
 *
 * The sheets go into the folder "shots" beside it.
 *
 * Each row: real blocks, tiny ones (and the tiny ones of the earlier run). Of every pair: how bright both are on average, 0 to 255, and how
 * far apart the patches of a grid of 16 by 9 are on average. Single pixels say nothing, since a shader moves them from picture to picture.
 * "feet" is how bright the lowest ninth of the tiny picture is beside the real one. By torchlight outside it must be two thirds, or this fails.
 */
public final class Pairs {

    private static final int W = 640, H = 360, HEAD = 26, ROWS = 7, ACROSS = 16, DOWN = 9;

    private static final double PLAIN = 2 / 3.0;

    private record Row(String name, List<BufferedImage> pictures, String says) { }

    public static void main(final String[] args) throws IOException {
        final Path shots = Path.of(args[0]);
        final Path before = args.length > 1 ? Path.of(args[1]) : null;
        final List<String> names;
        try (Stream<Path> all = Files.list(shots)) {
            names = all.map(p -> p.getFileName().toString()).filter(n -> n.endsWith("-real.png")).map(n -> n.substring(0, n.length() - 9)).sorted().toList();
        }
        System.out.printf("%-34s %6s %6s %7s %6s%s%n", "picture", "real", "tiny", "apart", "feet", before == null ? "" : "   tiny before, apart before");
        final Path sheets = Files.createDirectories(shots.resolveSibling("shots"));
        int looked = 0, dark = 0;
        for (final boolean shaders : new boolean[] {false, true}) {
            final List<Row> rows = new ArrayList<>();
            for (final String n : names) {
                if (n.endsWith("-shaders") != shaders) continue;
                final List<BufferedImage> p = new ArrayList<>(List.of(read(shots, n + "-real"), read(shots, n + "-tiny")));
                final double[] real = patches(p.get(0)), tiny = patches(p.get(1));
                final double feet = feet(tiny) / feet(real);
                if (n.startsWith("ground-night-torch")) {
                    looked++;
                    if (!(feet >= PLAIN)) dark++;
                }
                String says = String.format(Locale.ROOT, "%6.0f %6.0f %7.1f %6.2f", mean(real), mean(tiny), apart(real, tiny), feet);
                if (before != null && Files.exists(before.resolve(n + "-tiny.png"))) {
                    p.add(read(before, n + "-tiny"));
                    final double[] was = patches(p.get(2));
                    says += String.format(Locale.ROOT, "   %6.0f %7.1f", mean(was), apart(real, was));
                }
                System.out.printf("%-34s %s%n", n, says);
                rows.add(new Row(n, p, says));
            }
            for (int i = 0; i * ROWS < rows.size(); i++) sheet(rows.subList(i * ROWS, Math.min(rows.size(), (i + 1) * ROWS)), sheets.resolve("pairs" + (shaders ? "-shaders-" : "-plain-") + (i + 1) + ".png"));
        }
        final boolean good = looked == 2 && dark == 0;
        System.out.println((good ? "PASS" : "FAIL") + "  by torchlight the ground at a tiny one's feet is at least two thirds as bright as a large one's  [" + looked + " looked at, " + dark + " too dark]");
        if (!good) System.exit(1);
    }

    private static BufferedImage read(final Path in, final String name) throws IOException {
        final File f = in.resolve(name + ".png").toFile();
        if (!f.exists()) throw new IOException("no picture " + f);
        return ImageIO.read(f);
    }

    private static void sheet(final List<Row> rows, final Path to) throws IOException {
        final int across = rows.stream().mapToInt(r -> r.pictures.size()).max().orElse(2);
        final BufferedImage out = new BufferedImage(across * W, rows.size() * (H + HEAD), BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        for (int y = 0; y < rows.size(); y++) {
            final Row r = rows.get(y);
            g.setColor(Color.WHITE);
            final String[] heads = {r.name + ": real blocks", "tiny blocks", "tiny blocks before"};
            for (int x = 0; x < r.pictures.size(); x++) {
                g.drawString(heads[x], x * W + 8, y * (H + HEAD) + 18);
                g.drawImage(r.pictures.get(x), x * W, y * (H + HEAD) + HEAD, W - 2, H, null);
            }
        }
        g.dispose();
        ImageIO.write(out, "png", to.toFile());
        System.out.println("wrote " + to);
    }

    /** How bright each patch is. */
    private static double[] patches(final BufferedImage p) {
        final double[] sum = new double[ACROSS * DOWN];
        final int[] n = new int[ACROSS * DOWN];
        for (int y = 0; y < p.getHeight(); y++) {
            for (int x = 0; x < p.getWidth(); x++) {
                final int i = y * DOWN / p.getHeight() * ACROSS + x * ACROSS / p.getWidth(), c = p.getRGB(x, y);
                sum[i] += 0.2126 * (c >> 16 & 255) + 0.7152 * (c >> 8 & 255) + 0.0722 * (c & 255);
                n[i]++;
            }
        }
        for (int i = 0; i < sum.length; i++) sum[i] /= n[i];
        return sum;
    }

    private static double mean(final double[] of) {
        double s = 0;
        for (final double v : of) s += v;
        return s / of.length;
    }

    private static double feet(final double[] of) {
        double s = 0;
        for (int x = 0; x < ACROSS; x++) s += of[(DOWN - 1) * ACROSS + x];
        return s / ACROSS;
    }

    private static double apart(final double[] a, final double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += Math.abs(a[i] - b[i]);
        return s / a.length;
    }
}
