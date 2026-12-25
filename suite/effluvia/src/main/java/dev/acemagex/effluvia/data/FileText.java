package dev.acemagex.effluvia.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The data files as one text, which the server gives its clients: they read it with the reader the server used. */
public final class FileText {

    private FileText() {
    }

    /**
     * @param files   by kind, then by id
     * @param refused the files to leave out, each "kind id"
     */
    public static String write(final Map<String, ? extends Map<String, JsonElement>> files, final Set<String> refused) {
        final JsonObject all = new JsonObject();
        files.forEach((kind, of) -> {
            final JsonObject one = new JsonObject();
            of.forEach((id, json) -> {
                if (!refused.contains(kind + " " + id)) {
                    one.add(id, json);
                }
            });
            all.add(kind, one);
        });
        return all.toString();
    }

    public static Map<String, Map<String, JsonElement>> read(final String text) {
        final Map<String, Map<String, JsonElement>> files = new HashMap<>();
        JsonParser.parseString(text).getAsJsonObject().asMap().forEach((kind, of) -> files.put(kind, of.getAsJsonObject().asMap()));
        return files;
    }
}
