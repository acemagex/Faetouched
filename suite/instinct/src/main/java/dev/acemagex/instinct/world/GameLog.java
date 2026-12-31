package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.tool.Stories;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * One creature's log in {@code logs/instinct/<creature>-<when>-<which>/}: its tree and what lies beside it as they were, and
 * {@code log.txt}, which {@code tools/instinct.js replay} plays again and {@code ask} answers from.
 */
final class GameLog {
    private static final Logger LOG = LogUtils.getLogger();
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    final Path folder;
    private final BufferedWriter out;
    private final Stories.Recorder record;
    private int written;

    GameLog(final Life life, final Mind.Saved from) throws IOException {
        final String who = BuiltInRegistries.ENTITY_TYPE.getKey(life.mob.getType()).getPath().replace('/', '-');
        folder = FMLPaths.GAMEDIR.get().resolve("logs").resolve("instinct").resolve(who + "-" + LocalDateTime.now().format(WHEN) + "-" + life.mob.getStringUUID().substring(0, 8));
        Files.createDirectories(folder);
        Files.writeString(folder.resolve(life.grown.name()), life.grown.text(), StandardCharsets.UTF_8);
        for (final Map.Entry<String, String> e : life.grown.beside().entrySet()) {
            final Path at = folder.resolve(e.getKey()).normalize();
            if (!at.startsWith(folder)) continue; // a body named "../x" stays where it is
            Files.createDirectories(at.getParent());
            Files.writeString(at, e.getValue(), StandardCharsets.UTF_8);
        }
        record = new Stories.Recorder(life.grown.tree(), life.grown.name(), from);
        out = Files.newBufferedWriter(folder.resolve("log.txt"), StandardCharsets.UTF_8);
        flush();
    }

    /** A tick: the facts read in it that changed, what the world told, then what the mind said. */
    void tick(final Mind mind, final Mind.Tells tells, final List<String> said) {
        final Map<String, Object> told = new LinkedHashMap<>();
        if (!tells.fail().isEmpty()) told.put("fail", tells.fail());
        if (!tells.done().isEmpty()) told.put("done", tells.done());
        record.tick(mind.t(), mind.read(), told);
        record.lines.addAll(said);
        flush();
    }

    /** What somebody turned, switched or had it do from that tick on, each as {@link Stories} writes it. */
    void tuned(final int t, final List<String> turned) {
        for (final String n : turned) record.lines.add("t=" + t + " " + n);
        flush();
    }

    void end(final int t, final String why) {
        record.lines.add("t=" + t + " end " + why);
        flush();
        try {
            out.close();
        } catch (final IOException ex) {
            LOG.warn("Instinct: {} could not be closed: {}", folder, ex.toString());
        }
    }

    private void flush() {
        try {
            for (; written < record.lines.size(); written++) {
                out.write(record.lines.get(written));
                out.write('\n');
            }
            record.lines.clear();
            written = 0;
            out.flush();
        } catch (final IOException ex) {
            LOG.warn("Instinct: {} could not be written: {}", folder, ex.toString());
        }
    }
}
