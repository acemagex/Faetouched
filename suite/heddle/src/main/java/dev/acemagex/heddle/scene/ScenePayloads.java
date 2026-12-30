package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.Scene;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Heddle 0.10.0's payloads (suite/heddle/docs/scenes-picking-and-effects.md): a pick to the server, an effect to a client, and the test
 * scene to a client (registered in every build so a test client and a plain server agree on the channel list; acted on
 * only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on})). Internal.
 */
public final class ScenePayloads {

    private ScenePayloads() {
    }

    /** {@code heddle:pick}, client to server. */
    public record Pick(PickReport report) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "pick"));
        public static final StreamCodec<ByteBuf, Pick> STREAM_CODEC = PickReport.STREAM_CODEC.map(Pick::new, Pick::report);

        public Pick {
            Objects.requireNonNull(report, "report");
        }

        @Override
        public Type<Pick> type() {
            return TYPE;
        }
    }

    /** {@code heddle:effect}, server to client. */
    public record Effect(EffectCall call) implements CustomPacketPayload {
        public static final Type<Effect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "effect"));
        public static final StreamCodec<ByteBuf, Effect> STREAM_CODEC = EffectCall.STREAM_CODEC.map(Effect::new, Effect::call);

        public Effect {
            Objects.requireNonNull(call, "call");
        }

        @Override
        public Type<Effect> type() {
            return TYPE;
        }
    }

    /**
     * {@code heddle:effect_run}, server to client (0.11.0): a run under an id (0 for a run played once, none kept), with
     * the ticks left. A run sent again under its id replaces itself on the client.
     */
    public record EffectRunMsg(long id, dev.acemagex.heddle.api.EffectRun run, int ticksLeft) implements CustomPacketPayload {
        public static final Type<EffectRunMsg> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "effect_run"));
        public static final StreamCodec<ByteBuf, EffectRunMsg> STREAM_CODEC = StreamCodec.of((b, m) -> {
            b.writeLong(m.id());
            dev.acemagex.heddle.api.EffectRun.STREAM_CODEC.encode(b, m.run());
            net.minecraft.network.VarInt.write(b, m.ticksLeft());
        }, b -> new EffectRunMsg(b.readLong(), dev.acemagex.heddle.api.EffectRun.STREAM_CODEC.decode(b), net.minecraft.network.VarInt.read(b)));

        public EffectRunMsg {
            Objects.requireNonNull(run, "run");
            if (ticksLeft < 0 || ticksLeft > dev.acemagex.heddle.api.EffectRun.MAX_TICKS) throw new IllegalArgumentException("ticks left: " + ticksLeft);
        }

        @Override
        public Type<EffectRunMsg> type() {
            return TYPE;
        }
    }

    /** {@code heddle:effect_stop}, server to client (0.11.0): ends the run under this id. */
    public record EffectStop(long id) implements CustomPacketPayload {
        public static final Type<EffectStop> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "effect_stop"));
        public static final StreamCodec<ByteBuf, EffectStop> STREAM_CODEC = StreamCodec.of((b, m) -> b.writeLong(m.id()), b -> new EffectStop(b.readLong()));

        @Override
        public Type<EffectStop> type() {
            return TYPE;
        }
    }

    /** {@code heddle:test_scene}, server to client: the test scene under an ID, or its removal (no scene). */
    public record TestScene(ResourceLocation id, java.util.Optional<Scene> scene) implements CustomPacketPayload {
        public static final Type<TestScene> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "test_scene"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TestScene> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, TestScene::id, ByteBufCodecs.optional(Scene.STREAM_CODEC), TestScene::scene, TestScene::new);

        @Override
        public Type<TestScene> type() {
            return TYPE;
        }
    }

    /**
     * {@code heddle:test_carve}, server to client (0.13.0, the carving test round, only used under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on})):
     * a carve test's workpiece at a target, whole ({@code scene}), or one change to its body ({@code change}), or its
     * removal (neither).
     */
    public record TestCarve(dev.acemagex.heddle.api.TargetIdentity target, java.util.Optional<Scene> scene,
                            java.util.Optional<dev.acemagex.heddle.api.CellChanges> change) implements CustomPacketPayload {
        public static final Type<TestCarve> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "test_carve"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TestCarve> STREAM_CODEC = StreamCodec.composite(
                dev.acemagex.heddle.api.TargetIdentity.STREAM_CODEC, TestCarve::target, ByteBufCodecs.optional(Scene.STREAM_CODEC), TestCarve::scene,
                ByteBufCodecs.optional(dev.acemagex.heddle.api.CellChanges.STREAM_CODEC), TestCarve::change, TestCarve::new);

        @Override
        public Type<TestCarve> type() {
            return TYPE;
        }
    }

    /** {@code heddle:test_carve_ask}, client to server (0.13.0): a change did not apply here; send the workpiece whole again. */
    public record TestCarveAsk(dev.acemagex.heddle.api.TargetIdentity target) implements CustomPacketPayload {
        public static final Type<TestCarveAsk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "test_carve_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TestCarveAsk> STREAM_CODEC = StreamCodec.composite(
                dev.acemagex.heddle.api.TargetIdentity.STREAM_CODEC, TestCarveAsk::target, TestCarveAsk::new);

        @Override
        public Type<TestCarveAsk> type() {
            return TYPE;
        }
    }
}
