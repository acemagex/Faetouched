package dev.acemagex.nock.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.nock.arrow.ArrowPicks;
import dev.acemagex.nock.arrow.Fittings;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.rules.ArrowShape;
import dev.acemagex.nock.rules.ArrowShape.Skin;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.nock.rules.Truing.Part;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * The arrow being trued over a fletching table, on every client that sees the table: it is drawn as the world's clock has it turned, its parts can be
 * tapped by whoever works there, and a word beside a part tells what a tap did. Client thread only.
 */
final class ArrowTable implements StepClient<TrueStep.Act> {

    private static final double PIXEL = 1 / 16.0;
    /** How high the arrow lies over the table. */
    private static final double AXIS = 8 * PIXEL;
    /** How far it is turned from lying straight across the maker's view, in degrees, so that a swing towards them is seen too. */
    private static final float ASIDE = 30;
    /** Farther off it is not drawn. */
    private static final double SEEN = 32;
    /** Half the height and depth of a part's box: it holds the part wherever it swings. */
    private static final double ROUND = 4.5 * PIXEL;
    private static final int WORD_TICKS = 30;
    /** From here on a word says how many taps are left. */
    private static final int FEW = 3;

    private static final class Open {
        ClientRecord record;
        BlockPos table;
        Truing arrow;
        float yaw;
        int head;
        int wood;
        int feathers;
        Part said;
        Component word;
        boolean warns;
        long wordUntil;
    }

    private final StickWords words;
    private final Map<String, Open> open = new HashMap<>();

    ArrowTable(final StickWords words) {
        this.words = words;
    }

    // ---- what the server tells -------------------------------------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        final CompoundTag tag = q.step().shown().orElse(null);
        final TrueStep.State state = tag == null ? null : TrueStep.State.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(null);
        if (q.record().released() || q.step().state() != StepState.PENDING || state == null || state.truing().isEmpty() || !(q.record().identity().id() instanceof TargetId.AtBlock at)) {
            close(key);
            return;
        }
        final Open o = open.computeIfAbsent(key, k -> new Open());
        final Truing before = o.arrow;
        o.record = q.record();
        o.table = at.pos();
        o.arrow = state.truing().get();
        o.yaw = state.yaw() + ASIDE;
        o.head = Fittings.head(id(tag, "head")).colour();
        o.wood = Fittings.wood(id(tag, "wood")).colour();
        o.feathers = Fittings.feathers(id(tag, "feathers")).colour();
        // words are for the player who taps: a golem's taps and somebody else's are heard and seen, and nothing is said of them
        if (before != null && o.arrow.taps() == before.taps() + 1 && !o.record.replayed() && works(o)) told(o, before);
        put(o);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        close(q.record().identity().asKey());
    }

    private static ResourceLocation id(final CompoundTag tag, final String key) {
        final ResourceLocation id = ResourceLocation.tryParse(tag.getString(key));
        return id == null ? ResourceLocation.withDefaultNamespace("air") : id;
    }

    private void close(final String key) {
        final Open o = open.remove(key);
        if (o != null) HeddleClientApi.scenes().remove(ArrowPicks.SCENE, o.record.identity());
    }

    void clear() {
        for (final String key : List.copyOf(open.keySet())) close(key);
    }

    /** What the last tap did, beside the part it was on. */
    private static void told(final Open o, final Truing before) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (final Part part : Part.values()) {
            final double was = before.off(part).size();
            final double is = o.arrow.off(part).size();
            if (was == is) continue;
            final Component what = Component.translatable(is == 0 ? "nock.word.arrow.settled" : is < was ? "nock.word.arrow.nearer" : "nock.word.arrow.further");
            o.said = part;
            o.warns = is > was;
            o.word = o.arrow.left() > FEW ? what : Component.translatable("nock.word.arrow.few", what, o.arrow.left());
            o.wordUntil = level.getGameTime() + WORD_TICKS;
        }
    }

    // ---- where it is tapped ----------------------------------------------------------------------------------------

    /** Heddle drops a scene at a respawn: it is put again. */
    void tick() {
        if (open.isEmpty()) return;
        for (final Open o : open.values()) if (mayTap(o) && HeddleClientApi.scenes().get(ArrowPicks.SCENE, o.record.identity()).isEmpty()) put(o);
    }

    /** Whether this player is the one who works there. */
    private static boolean works(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        return mc.player != null && o.record.holders().contains(mc.player.getUUID());
    }

    /** The one who works there; or, once they are gone, anyone. */
    private static boolean mayTap(final Open o) {
        return Minecraft.getInstance().player != null && (o.record.holders().isEmpty() || works(o));
    }

    private static void put(final Open o) {
        if (!mayTap(o)) {
            HeddleClientApi.scenes().remove(ArrowPicks.SCENE, o.record.identity());
            return;
        }
        // a top face has the world's axes, its middle at the block's
        final Anchor at = new Anchor.Face(o.table, Direction.UP, 0.5F, 0.5F);
        final List<PickVolume> picks = new ArrayList<>();
        for (final Part part : Part.values()) {
            // one that is true needs no tap
            if (o.arrow.off(part).isTrue()) continue;
            final double half = ArrowShape.length(part) / 2;
            final PropPose pose = new PropPose(along(o.yaw, ArrowShape.middle(part)).add(0, AXIS, 0), new Vector3f(0, o.yaw, 0), 1, Vec3.ZERO);
            picks.add(new PickVolume(part.key(), at, pose, new PickShape.Box(new AABB(-half, -ROUND, -ROUND, half, ROUND, ROUND)), PickInput.click(PickButton.ATTACK)));
        }
        HeddleClientApi.scenes().put(ArrowPicks.SCENE, Scene.of(o.record.identity()).withPicks(picks));
    }

    /** A place so far along the arrow, from its middle, as the world has it. */
    private static Vec3 along(final float yaw, final double x) {
        final double a = Math.toRadians(yaw);
        return new Vec3(x * Math.cos(a), 0, -x * Math.sin(a));
    }

    // ---- how it is seen --------------------------------------------------------------------------------------------

    void draw(final RenderLevelStageEvent e) {
        if (open.isEmpty() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null) return;
        final Vec3 eye = e.getCamera().getPosition();
        final MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        final double angle = Truing.angle(level.getGameTime(), e.getPartialTick().getGameTimeDeltaPartialTick(false));
        boolean any = false;
        for (final Open o : open.values()) {
            if (o.record.identity().dimension().filter(level.dimension()::equals).isEmpty() || !o.table.closerToCenterThan(eye, SEEN)
                    || !e.getFrustum().isVisible(new AABB(o.table.above()).inflate(0.5))) continue;
            any = true;
            final PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(o.table.getX() + 0.5 - eye.x, o.table.getY() + 1 + AXIS - eye.y, o.table.getZ() + 0.5 - eye.z);
            pose.mulPose(Axis.YP.rotationDegrees(o.yaw));
            draw(o, angle, pose.last(), buffers, LevelRenderer.getLightColor(level, o.table.above()));
            pose.popPose();
            if (o.word != null && level.getGameTime() < o.wordUntil) {
                words.say(o.table, o.word, o.warns, Vec3.atBottomCenterOf(o.table).add(0, 1 + AXIS + 6 * PIXEL, 0).add(along(o.yaw, ArrowShape.middle(o.said))));
            }
        }
        // under Iris they go on waiting for its own flush
        if (any) for (final Skin skin : Skin.values()) buffers.endBatch(type(skin));
    }

    private static void draw(final Open o, final double angle, final PoseStack.Pose pose, final MultiBufferSource buffers, final int light) {
        // one skin after another: a shared buffer holds one kind of drawing at a time
        for (final Skin only : Skin.values()) {
            final VertexConsumer out = buffers.getBuffer(type(only));
            final int colour = 0xFF000000 | switch (only) {
                case WOOD -> o.wood;
                case HEAD -> o.head;
                case FEATHER -> o.feathers;
                case COCK_FEATHER -> 0xC8382C;
                case REST -> 0xFFFFFF;
            };
            final ArrowShape.Sink sink = (skin, p, nx, ny, nz) -> {
                if (skin == only) write(out, pose, p, (float) nx, (float) ny, (float) nz, colour, light);
            };
            if (only == Skin.REST) ArrowShape.rests(AXIS, sink);
            else ArrowShape.arrow(o.arrow, angle, sink);
        }
    }

    private static void write(final VertexConsumer out, final PoseStack.Pose pose, final double[] p, final float nx, final float ny, final float nz, final int colour, final int light) {
        for (int i = 0; i < 4; i++) {
            out.addVertex(pose, (float) p[i * 3], (float) p[i * 3 + 1], (float) p[i * 3 + 2]).setColor(colour).setUv(i == 1 || i == 2 ? 0.25F : 0, i >= 2 ? 0.25F : 0)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    /** Stand-ins: the game's own birch, iron, wool and spruce. */
    private static RenderType type(final Skin skin) {
        return RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/block/" + switch (skin) {
            case WOOD -> "stripped_birch_log";
            case HEAD -> "iron_block";
            case FEATHER, COCK_FEATHER -> "white_wool";
            case REST -> "spruce_planks";
        } + ".png"));
    }

    /** What this client holds, for {@code /nockc arrows}. */
    @Override
    public String toString() {
        if (open.isEmpty()) return "no arrow is being trued here";
        final StringBuilder out = new StringBuilder();
        for (final Open o : open.values()) {
            out.append(o.table.toShortString()).append(':');
            for (final Part part : Part.values()) out.append(String.format(Locale.ROOT, " %s %.2f off, drawn %.2f;", part.key(), o.arrow.off(part).size(), o.arrow.drawn(part).size()));
            out.append(' ').append(o.arrow.taps()).append(" taps").append(mayTap(o) ? "" : ", somebody else's").append(". ");
        }
        return out.toString().trim();
    }
}
