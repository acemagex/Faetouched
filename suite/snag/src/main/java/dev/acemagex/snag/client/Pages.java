package dev.acemagex.snag.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.snag.Recorder;
import dev.acemagex.snag.judge.Costs;
import dev.acemagex.snag.judge.Names;
import dev.acemagex.snag.judge.Page;
import dev.acemagex.snag.judge.Words;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import java.util.stream.Stream;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** The pages on disk: one for each start of the game, named after its time, and a copy of the newest called latest.html. */
final class Pages {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int KEPT = 30;
    private static final int TABLES = 12;
    private static final int TAPES = 10;
    private static final String NAME = "\\d{4}-\\d{2}-\\d{2} \\d{4}\\";

    private final Recorder recorder;
    private final Words words;
    private final Page page;
    private final Path folder = FMLPaths.GAMEDIR.get().resolve("logs").resolve("snag");
    private final String name = DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm").format(LocalDateTime.now());
    private final Path mine = folder.resolve(name + ".html");
    private final Path latest = folder.resolve("latest.html");
    /** The newest first. */
    private final List<Costs.Table> costs = new ArrayList<>();
    private final IntSupplier screen;
    private boolean swept;

    /** @param screen how many pictures a second the player's screen shows */
    Pages(final Recorder recorder, final Names names, final IntSupplier screen) {
        this.recorder = recorder;
        this.screen = screen;
        words = new Words(names, ZoneId.systemDefault());
        page = new Page(words);
    }

    /** Where every late picture of this start of the game is listed, for a script. */
    Path tape() {
        return folder.resolve(name + ".tsv");
    }

    Words words() {
        return words;
    }

    /** What makes the stutter the player sees, in a few words. */
    String most() {
        return words.most(recorder.stutter(), screen.getAsInt());
    }

    /** Keeps the table on the page, and in debug.log for a script that compares many. */
    synchronized Path costs(final Costs.Table table) {
        costs.addFirst(table);
        if (costs.size() > TABLES) costs.removeLast();
        LOG.debug("COSTS at {} {} s place={} frame={} tick={} looks={} stopped={} stops={}", table.at(), Math.round(table.seconds()), table.place(), ms(table.frame()), ms(table.tick()), table.looks(), ms(table.stopped()), ms(table.stops()));
        for (final Costs.Row row : table.rows()) LOG.debug("COSTS   mod {} frame={} tick={} at={} {}%", row.mod() == null ? "-" : row.mod(), ms(row.frame()), ms(row.tick()), row.place() == null ? "-" : row.place(), row.share());
        for (final Costs.Helper helper : table.helpers()) LOG.debug("COSTS   threads {} processors={}", helper.name(), ms(helper.processors()));
        return write();
    }

    private static String ms(final double ms) {
        return String.format(Locale.ROOT, "%.3f", ms);
    }

    /** Writes the page and answers where it is, or null when that failed. */
    synchronized Path write() {
        try {
            Files.createDirectories(folder);
            final String text = page.write(recorder.diary(), recorder.stutter(), screen.getAsInt(), costs, System.currentTimeMillis());
            Files.writeString(mine, text);
            Files.writeString(latest, text);
        } catch (final IOException | RuntimeException e) {
            LOG.error("Snag could not write its page into {}", folder, e);
            return null;
        }
        if (!swept) sweep();
        return latest;
    }

    private void sweep() {
        swept = true;
        sweep(NAME + ".html", KEPT);
        sweep(NAME + ".tsv", TAPES);
    }

    private void sweep(final String names, final int kept) {
        try (Stream<Path> files = Files.list(folder)) {
            final List<Path> old = files.filter(f -> f.getFileName().toString().matches(names)).sorted(Comparator.reverseOrder()).skip(kept).toList();
            for (final Path file : old) Files.deleteIfExists(file);
        } catch (final IOException e) {
            LOG.warn("Snag could not delete its oldest pages in {}", folder, e);
        }
    }
}
