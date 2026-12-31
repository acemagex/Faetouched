package lobbydoor;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** One line of JSON for each thing measured. check.js judges them. */
final class Out {
    private static final Path FILE = Path.of("lobbydoor", "results.jsonl");
    private static final Gson GSON = new Gson();

    private Out() {}

    static synchronized void line(String kind, Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        m.put("clock", System.currentTimeMillis());
        for (int i = 0; i < pairs.length; i += 2) {
            Object v = pairs[i + 1];
            m.put((String) pairs[i], v == null || v instanceof Number || v instanceof Boolean || v instanceof Map ? v : v.toString());
        }
        String s = GSON.toJson(m);
        Sessions.LOG.info("{}", s);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
}
