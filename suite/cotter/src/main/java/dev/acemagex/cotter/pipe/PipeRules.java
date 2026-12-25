package dev.acemagex.cotter.pipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.DataFormat;
import java.io.IOException;
import java.io.Reader;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * The numbers of open pipe ends, {@code data/cotter/cotter/pipe_ends/settings.json} (docs/pipe-ends.md): one file, which a
 * pack replaces with its own at the same place.
 *
 * @param layer how many millibuckets are offered to the world at a time
 * @param most how many may wait at one end, all grades together
 */
public record PipeRules(int layer, int most) {

    static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("cotter", "cotter/pipe_ends/settings.json");
    /** What the mod's own file says, for the time before one is read. */
    static final PipeRules SHIPPED = new PipeRules(125, 1000);

    private static final Logger LOG = LogUtils.getLogger();
    private static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("cotter", "pipe_ends"), 1).build();
    private static final Codec<PipeRules> CODEC = RecordCodecBuilder.<PipeRules>create(i -> i.group(
            Codec.intRange(1, 1_000_000).fieldOf("layer").forGetter(PipeRules::layer),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("waits").forGetter(PipeRules::most)
    ).apply(i, PipeRules::new)).validate(r -> r.most < r.layer
            ? DataResult.error(() -> "\"waits\" is " + r.most + ", less than one \"layer\" of " + r.layer + ": nothing would ever come out")
            : DataResult.success(r));

    private static volatile PipeRules now = SHIPPED;

    static PipeRules now() {
        return now;
    }

    static DataResult<PipeRules> read(final JsonElement json) {
        if (!json.isJsonObject()) return DataResult.error(() -> "the file is not a JSON object");
        final JsonObject rest = json.getAsJsonObject().deepCopy();
        final DataResult<Integer> version = FORMAT.check(rest, FILE);
        rest.remove(DataFormat.KEY);
        for (final String key : rest.keySet()) {
            if (!key.equals("layer") && !key.equals("waits")) return DataResult.error(() -> "unknown key \"" + key + "\"");
        }
        return version.flatMap(v -> CODEC.parse(JsonOps.INSTANCE, rest));
    }

    /** Reads the file with the server's packs and at each {@code /reload}. A file that is refused changes nothing. */
    public static final class Loader extends SimplePreparableReloadListener<Optional<JsonElement>> {

        @Override
        protected Optional<JsonElement> prepare(final ResourceManager resources, final ProfilerFiller profiler) {
            final Optional<Resource> file = resources.getResource(FILE);
            if (file.isEmpty()) return Optional.empty();
            try (Reader reader = file.get().openAsReader()) {
                return Optional.of(JsonParser.parseReader(reader));
            } catch (final IOException | RuntimeException ex) {
                LOG.error("Cotter: {} could not be read, so the numbers stay as they are: {}", FILE, ex.toString());
                return Optional.empty();
            }
        }

        @Override
        protected void apply(final Optional<JsonElement> file, final ResourceManager resources, final ProfilerFiller profiler) {
            if (file.isEmpty()) return;
            final DataResult<PipeRules> read = read(file.get());
            read.error().ifPresent(why -> LOG.error("Cotter: {} refused, so the numbers stay as they are: {}", FILE, why.message()));
            read.result().ifPresent(r -> {
                now = r;
                LOG.info("Cotter: open pipe ends give {} mB at a time, and {} mB may wait", r.layer, r.most);
            });
        }
    }
}
