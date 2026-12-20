package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * One data file format and its version: the one way a suite mod reads and checks the whole-number {@code "format"}
 * every one of its data files carries.
 *
 * <pre>{@code
 * static final DataFormat QUALE = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("mymod", "quale"), 2)
 *         .oldest(1)
 *         .change(2, "\"combine\" is required when \"carriers\" names a fluid")
 *         .build();
 * // per file, in a reload listener:
 * DataResult<Integer> version = QUALE.check(json, fileId);
 * }</pre>
 *
 * <p>{@link #check} gives back the file's number when it lies from {@link #oldest()} to {@link #current()}, so
 * the caller can migrate an older file. It refuses, naming the file: a missing {@code "format"}, one that is not a
 * whole number, one newer than the current, and one older than the oldest read, with every change since it. Which
 * old formats a mod still reads is that mod's own promise; by default only the current one.
 */
public final class DataFormat {

    /** The key every data file carries. */
    public static final String KEY = "format";

    private final ResourceLocation id;
    private final int current;
    private final int oldest;
    private final Map<Integer, String> changes;

    private DataFormat(final Builder b) {
        this.id = b.id;
        this.current = b.current;
        this.oldest = b.oldest;
        this.changes = Map.copyOf(b.changes);
    }

    /** Starts a format with this ID (for messages) and its current version, 1 or more. */
    public static Builder builder(final ResourceLocation id, final int current) {
        return new Builder(id, current);
    }

    public ResourceLocation id() {
        return id;
    }

    public int current() {
        return current;
    }

    public int oldest() {
        return oldest;
    }

    /** What changed in each version above 1. */
    public Map<Integer, String> changes() {
        return changes;
    }

    /** Checks the file's {@code "format"}: its number when it is read, else an error naming the file. */
    public DataResult<Integer> check(final JsonObject json, final ResourceLocation file) {
        final JsonElement e = json.get(KEY);
        if (e == null) {
            return DataResult.error(() -> file + ": no \"" + KEY + "\" (a " + id + " file must say which format it is written in; the current one is " + current + ")");
        }
        final Integer version = wholeNumber(e);
        if (version == null) {
            return DataResult.error(() -> file + ": \"" + KEY + "\" must be a whole number, not " + e);
        }
        if (version > current) {
            return DataResult.error(() -> file + ": format " + version + " is newer than this version reads (" + id + " format " + current + "): it was made for a newer version of the mod");
        }
        if (version < oldest) {
            final StringBuilder why = new StringBuilder();
            for (int v = Math.max(version + 1, 2); v <= current; v++) {
                why.append("; in format ").append(v).append(": ").append(changes.getOrDefault(v, "(no note)"));
            }
            final String reads = oldest == current ? "only format " + current : "formats " + oldest + " to " + current;
            return DataResult.error(() -> file + ": format " + version + " is no longer read (" + id + " reads " + reads + ")" + why);
        }
        return DataResult.success(version);
    }

    private static Integer wholeNumber(final JsonElement e) {
        if (!e.isJsonPrimitive()) return null;
        final JsonPrimitive p = e.getAsJsonPrimitive();
        if (!p.isNumber()) return null;
        final double d = p.getAsDouble();
        if (d != Math.rint(d) || d < Integer.MIN_VALUE || d > Integer.MAX_VALUE) return null;
        return (int) d;
    }

    @Override
    public String toString() {
        return "DataFormat[" + id + " " + oldest + ".." + current + "]";
    }

    /** Builds a {@link DataFormat}. */
    public static final class Builder {
        private final ResourceLocation id;
        private final int current;
        private int oldest;
        private final Map<Integer, String> changes = new TreeMap<>();

        private Builder(final ResourceLocation id, final int current) {
            this.id = Objects.requireNonNull(id, "id");
            if (current < 1) throw new IllegalArgumentException(id + ": a format version is 1 or more, not " + current);
            this.current = current;
            this.oldest = current;
        }

        /** The oldest format the owner still reads and migrates. By default the current one only. */
        public Builder oldest(final int version) {
            this.oldest = version;
            return this;
        }

        /** What changed in this version (2 or more), named when a file older than it is refused. */
        public Builder change(final int version, final String whatChanged) {
            if (version < 2 || version > current) throw new IllegalArgumentException(id + ": a change belongs to a version from 2 to " + current + ", not " + version);
            changes.put(version, Objects.requireNonNull(whatChanged, "whatChanged"));
            return this;
        }

        /** Refuses an oldest outside 1 to current, and a missing change line for any version from 2 to current. */
        public DataFormat build() {
            if (oldest < 1 || oldest > current) throw new IllegalStateException(id + ": the oldest format read must be from 1 to " + current + ", not " + oldest);
            for (int v = 2; v <= current; v++) {
                if (!changes.containsKey(v)) throw new IllegalStateException(id + ": format " + v + " has no change line (Builder.change)");
            }
            return new DataFormat(this);
        }
    }
}
