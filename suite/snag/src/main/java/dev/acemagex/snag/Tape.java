package dev.acemagex.snag;

import dev.acemagex.snag.judge.Split;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pace;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The same as the page, but every single second and every late picture, for a script that wants to look closer. A text file with
 * tabs between the figures: S for a second of play, L for a late picture, # for a remark. Only the clerk writes here.
 */
public final class Tape implements AutoCloseable {

    static final String SECOND = "S\tclock ms\tlength ms\tpictures\tmiddle us\tlongest us\tlate\tmissed at 60\tmissed at 120\tmissed at 144\tran ms\tstopped ms\tstops\tbetween ms\tmoving ms\tdrawing ms\tnew land\tland\tbusy %\tstate\tmemory MB\theap MB";
    static final String LATE = "L\tclock ms\tlength us\tusual us\tran us\texact\tidle us\tstopped us\tstops\tbetween us\tmoving us\tdrawing us\tlooks\tmainly\tpieces\tnew land\tland\tbusy %\tstate";
    /** An hour of play takes a few of these. When something goes on all the time, the first hours are enough. */
    private static final long MOST = 60_000_000L;

    private final Path file;
    private BufferedWriter out;
    private long written;

    public Tape(final Path file) {
        this.file = file;
    }

    public void second(final long clock, final Pace.Second s, final long memory, final long heap) throws IOException {
        line(String.join("\t", "S", Long.toString(clock), ms(s.length()), Integer.toString(s.pictures()), us(s.middle()), us(s.longest()), Integer.toString(s.late()), Integer.toString(s.missed()[0]), Integer.toString(s.missed()[1]),
                Integer.toString(s.missed()[2]), ms(s.ran()), ms(s.stopped()), Long.toString(s.stops()), ms(s.parts()[0]), ms(s.parts()[1]), ms(s.parts()[2]), around(s.around()), Long.toString(memory >> 20), Long.toString(heap >> 20)));
        if (out != null) out.flush(); // a crash loses one second at most
    }

    public void late(final long clock, final Beat.Late l, final int looks, final Split split) throws IOException {
        final String pieces = split.pieces().stream().map(p -> p.why() + "/" + (p.whose() ? p.mod() == null ? "minecraft" : p.mod() : "?") + "/" + (p.line() == null ? "" : p.line()) + "=" + us(p.time())).collect(Collectors.joining(";"));
        line(String.join("\t", "L", Long.toString(clock), us(l.length()), us(l.usual()), us(l.cpu()), l.exact() ? "1" : "0", us(l.idle()), us(l.stopped()), Long.toString(l.stops()), us(l.extra().between()), us(l.extra().moving()), us(l.extra().drawing()),
                Integer.toString(looks), split.main() == null ? "several" : split.main().name(), pieces, around(l.around())));
    }

    public void remark(final String text) throws IOException {
        line("# " + text);
    }

    private static String around(final Around a) {
        final String state = (a.loading() ? "loading " : "") + (a.away() ? "away " : "") + (a.menu() ? "menu " : "") + (a.arrived() == null ? "" : "arrived");
        return a.newLand() + "\t" + a.land() + "\t" + (a.busy() < 0 ? -1 : Math.round(100 * a.busy())) + "\t" + (state.isEmpty() ? "-" : state.trim());
    }

    private void line(final String text) throws IOException {
        if (written > MOST) return;
        if (out == null) {
            Files.createDirectories(file.getParent());
            out = Files.newBufferedWriter(file);
            out.write("# " + SECOND + "\n# " + LATE + "\n");
        }
        out.write(text + "\n");
        written += text.length() + 1;
        if (written > MOST) {
            out.write("# full: nothing more is written\n");
            out.flush();
        }
    }

    private static String us(final long nanos) {
        return Long.toString(nanos / 1_000);
    }

    private static String ms(final long nanos) {
        return String.format(Locale.ROOT, "%.2f", nanos / 1e6);
    }

    @Override
    public void close() throws IOException {
        if (out != null) out.close();
        written = MOST + 1;
        out = null;
    }
}
