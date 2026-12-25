package perfprobe;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** How the recording jar runs: where it writes, and when it stops by itself. */
public final class Standalone {
    private Standalone() {
    }

    /** The most it writes and the longest it records; whichever comes first ends the recording, the game goes on. */
    static final long MOST_BYTES = 300L << 20, LONGEST_NS = 3 * 3600L * 1_000_000_000L;

    public static void start() {
        try {
            Rec.mostBytes = MOST_BYTES;
            Rec.longestNs = LONGEST_NS;
            Recorder.start(Path.of("local", "perf", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))));
            Recorder.LOG.info("recording to local/perf");
        } catch (Exception e) {
            // the game must start whatever happens to the recording
            Recorder.LOG.error("no recording this time", e);
        }
    }
}
