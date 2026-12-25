package dev.acemagex.cantrip;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.ReadEnv;
import dev.acemagex.cantrip.engine.Pipeline;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.piece.Rereader;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * What Cantrip's plain tests read with: a real Heddle reader over Heddle's built-ins and an allocated empty level (as Knack's
 * {@code TestEnv}), Cantrip's built-in pieces, a read environment in which everything under {@code minecraft:} exists, and
 * the mod's own data with the vertical slice read on top (the folders {@code build.gradle} names).
 */
public final class TestEnv {

    private static final TypeLookup LOOKUP = new TypeLookup();
    public static final Reader RULES = rules();
    /** Cantrip's built-in pieces. */
    public static final Map<ResourceLocation, EffectPiece<?>> PIECES = pieces();

    /**
     * What a piece reads its settings against when the engine re-reads a design's merged settings at run time: the stats
     * Cantrip has, and every element, status and spell, since the loader already checked those names when it read the file.
     */
    public static final PieceReadEnv READ_ENV = new PieceReadEnv() {
        @Override public boolean isStat(final ResourceLocation id) { return StatDef.all().containsKey(id); }
        @Override public boolean isElement(final ResourceLocation id) { return true; }
        @Override public boolean isStatus(final ResourceLocation id) { return true; }
        @Override public boolean isSpell(final ResourceLocation id) { return true; }
        @Override public RuleReader rules() { return RULES; }
    };

    /** The pipeline's re-reader over the built-in pieces and {@link #READ_ENV}. */
    public static final Pipeline.Reread REREAD = new Rereader(PIECES::get, READ_ENV);

    /** Cantrip's behaviours, and another mod's that takes any settings: {@code other:hops}. */
    public static final Map<ResourceLocation, SpeciesBehaviour<?>> BEHAVIOURS = behaviours();

    private TestEnv() {
    }

    private static Reader rules() {
        Builtins.register(LOOKUP);
        LOOKUP.fixJava();
        return new Reader(LOOKUP, null);
    }

    private static Map<ResourceLocation, EffectPiece<?>> pieces() {
        final Map<ResourceLocation, EffectPiece<?>> m = new HashMap<>();
        dev.acemagex.cantrip.piece.Builtins.register(m::put);
        return Map.copyOf(m);
    }

    private static Map<ResourceLocation, SpeciesBehaviour<?>> behaviours() {
        final Map<ResourceLocation, SpeciesBehaviour<?>> m = new HashMap<>();
        dev.acemagex.cantrip.piece.Behaviours.register(m::put);
        m.put(ResourceLocation.parse("other:hops"), new SpeciesBehaviour<JsonObject>() {
            @Override
            public DataResult<JsonObject> read(final JsonObject settings, final PieceReadEnv env) {
                return DataResult.success(settings);
            }
        });
        return Map.copyOf(m);
    }

    /** Items, blocks, entity types and mob effects of the {@code minecraft} namespace exist; nothing else does. */
    public static ReadEnv env() {
        return env(1);
    }

    public static ReadEnv env(final long generation) {
        return new ReadEnv(RULES, PIECES, BEHAVIOURS, TestEnv::minecraft, TestEnv::minecraft, TestEnv::minecraft, TestEnv::minecraft,
                id -> !id.getPath().equals("no_such"), generation);
    }

    private static boolean minecraft(final ResourceLocation id) {
        return id.getNamespace().equals("minecraft");
    }

    // ---- files ---------------------------------------------------------------------------------------------------------------

    /** An empty set of files, every kind present. */
    public static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> noFiles() {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> m = new TreeMap<>();
        for (final String kind : DataReader.KINDS) {
            m.put(kind, new TreeMap<>());
        }
        return m;
    }

    /** Adds (or replaces) one file, written as JSON text. */
    public static void put(final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files, final String kind, final String id, final String json) {
        files.computeIfAbsent(kind, k -> new TreeMap<>()).put(ResourceLocation.parse(id), JsonParser.parseString(json));
    }

    /** The mod's own data under {@code data/<ns>/cantrip/<kind>/}, as the game's loader would list it. */
    public static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> modFiles() {
        return folder("cantrip.data");
    }

    /** The mod's data with the vertical slice on top: a later file of the same kind and ID replaces the earlier. */
    public static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> sliceFiles() {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = modFiles();
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> slice = folder("cantrip.slice");
        for (final Map.Entry<String, SortedMap<ResourceLocation, JsonElement>> e : slice.entrySet()) {
            files.computeIfAbsent(e.getKey(), k -> new TreeMap<>()).putAll(e.getValue());
        }
        return files;
    }

    /** The mod's data with a pack's data folder on top ({@code <folder>/<namespace>/cantrip/<kind>/...}). */
    public static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> withFolder(final Path data) {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = modFiles();
        files(data).forEach((kind, m) -> files.computeIfAbsent(kind, k -> new TreeMap<>()).putAll(m));
        return files;
    }

    /** The slice, read. */
    public static DataReader.Result slice() {
        return DataReader.read(sliceFiles(), env());
    }

    private static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> folder(final String property) {
        final String where = System.getProperty(property);
        if (where == null) {
            throw new IllegalStateException("the system property " + property + " is not set (suite/cantrip/build.gradle sets it for the tests)");
        }
        return files(Path.of(where));
    }

    private static SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files(final Path data) {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> out = noFiles();
        try (Stream<Path> namespaces = Files.list(data)) {
            for (final Path ns : (Iterable<Path>) namespaces.sorted()::iterator) {
                for (final String kind : DataReader.KINDS) {
                    final Path dir = ns.resolve("cantrip").resolve(kind);
                    if (!Files.isDirectory(dir)) {
                        continue;
                    }
                    try (Stream<Path> files = Files.walk(dir)) {
                        for (final Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json")).sorted()::iterator) {
                            final String rel = dir.relativize(f).toString().replace('\\', '/');
                            final String path = rel.substring(0, rel.length() - ".json".length());
                            out.get(kind).put(ResourceLocation.fromNamespaceAndPath(ns.getFileName().toString(), path),
                                    JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)));
                        }
                    }
                }
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    // ---- JSON and a context ---------------------------------------------------------------------------------------------------

    public static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static final net.minecraft.world.level.Level LEVEL = allocate();

    /** As Heddle's TestContexts and Knack's TestEnv: an empty Level subclass allocated without running a constructor;
     *  anything that reads it fails, so only rules that never read the level may be tested with it. */
    private static net.minecraft.world.level.Level allocate() {
        try {
            final org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
            cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_SUPER, "dev/acemagex/cantrip/TestLevel", null, "net/minecraft/world/level/Level", null);
            cw.visitEnd();
            final Class<?> c = java.lang.invoke.MethodHandles.lookup().defineClass(cw.toByteArray());
            final java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (net.minecraft.world.level.Level) ((sun.misc.Unsafe) f.get(null)).allocateInstance(c);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** An empty rule context over that level. */
    public static RuleContext context() {
        return RuleContext.of(LEVEL).build();
    }

    /** The names of Heddle's registered rule types are not needed here; the kinds the reader reads. */
    public static List<String> kinds() {
        return DataReader.KINDS;
    }
}
