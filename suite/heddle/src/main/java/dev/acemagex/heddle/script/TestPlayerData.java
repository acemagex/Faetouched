package dev.acemagex.heddle.script;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.PlayerData;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The PlayerData {@code heddle:test_data}, registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}) for the test world's H17
 * (suite/heddle/docs/testing.md): a count and a word, which a row sets from Java and reads back through
 * {@code Heddle.playerData}. Internal.
 *
 * <p>Like every PlayerData it is synced, so its attachment type joins NeoForge's synced registry
 * ({@code neoforge:synced_attachment_types}): a dedicated server started with the property refuses a client started
 * without it ("server with unknown keys"). Harmless headless (stand-ins only) and in single player (one JVM); on a
 * real connection set the property on both sides, or neither.
 */
public final class TestPlayerData {

    /** The value: a count and a word. */
    public record Value(int count, String word) {
        public static final Codec<Value> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("count").forGetter(Value::count),
                Codec.STRING.fieldOf("word").forGetter(Value::word)).apply(i, Value::new));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Value> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Value::count, ByteBufCodecs.STRING_UTF8, Value::word, Value::new);
    }

    /** Null unless the test property was set when Heddle loaded. */
    @Nullable
    public static PlayerData<Value> DATA;

    private TestPlayerData() {
    }

    public static void register(final DeferredRegister<AttachmentType<?>> attachments) {
        DATA = PlayerData.builder(Value.CODEC, Value.STREAM_CODEC, () -> new Value(0, "")).register(attachments, "test_data");
    }
}
