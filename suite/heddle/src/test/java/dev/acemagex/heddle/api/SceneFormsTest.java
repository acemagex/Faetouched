package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.10.0's stored and sent forms (suite/heddle/docs/scenes-props-and-drawings.md): a scene with every kind of part through NBT,
 * JSON and the wire; the caps refused when written and read; a pick report's quantised samples; an effect call. Prop
 * models here are the {@code model} case: the block and item cases reach the game's registries, which a plain test
 * must not touch (suite/README.md).
 */
class SceneFormsTest {

    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final TargetIdentity BLOB = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"), OVERWORLD,
            new TargetId.AtBlock(new BlockPos(10, 20, 30)));
    private static final TargetIdentity ZONE = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "zone"), OVERWORLD,
            new TargetId.Zone(new BlockPos(0, 64, 0), new Vec3i(8, 2, 8)));
    private static final UUID LOG = UUID.fromString("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

    private static <T> T nbt(final Codec<T> codec, final T value) {
        final Tag t = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    private static <T> T json(final Codec<T> codec, final T value) {
        final JsonElement j = codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow();
        return codec.parse(JsonOps.INSTANCE, j).getOrThrow();
    }

    private static RegistryFriendlyByteBuf buf() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }

    private static <T> T wire(final StreamCodec<? super RegistryFriendlyByteBuf, T> codec, final T value) {
        final RegistryFriendlyByteBuf b = buf();
        codec.encode(b, value);
        final T back = codec.decode(b);
        assertFalse(b.isReadable(), "nothing left over");
        return back;
    }

    private static Anchor.Face face(final int x, final Direction d, final float u, final float v) {
        return new Anchor.Face(new BlockPos(x, 20, 30), d, u, v);
    }

    static Scene sample() {
        final PropLine spike = PropLine.of("spike/0", new PropModel.Model(ResourceLocation.fromNamespaceAndPath("heddle", "heddle_prop/test_spike")),
                        face(10, Direction.UP, 0.5F, 0.5F), new PropPose(Vec3.ZERO, new Vector3f(0, 30, 0), 0.55F, new Vec3(0.5, 5 / 16.0, 0.5)), "set")
                .withMove(new PropMove(PropPose.DEFAULT.withOffset(new Vec3(0, 0.6, 0)), 1200L, 8, Ease.OUT_CUBIC))
                .withPick(new PickSpec(new PickShape.Box(new AABB(0.35, 0, 0.35, 0.65, 0.75, 0.65)), PickInput.click(PickButton.ATTACK)))
                .withGeo(new GeoRef(ResourceLocation.fromNamespaceAndPath("heddle", "geo/test_prop.geo.json"),
                        ResourceLocation.fromNamespaceAndPath("heddle", "textures/test_prop.png"), Optional.empty()))
                .withAlpha(0.5F);
        final PropLine onLog = PropLine.of("knot", new PropModel.Model(ResourceLocation.fromNamespaceAndPath("heddle", "heddle_prop/knot")),
                new Anchor.EntityPoint(LOG, -1, new Vec3(0, 0.5, 1.5), new Vec3(0, 1, 0)), PropPose.DEFAULT, "");
        final Drawing decal = new Drawing.Decal("crack/0", face(10, Direction.NORTH, 0.2F, 0.8F),
                ResourceLocation.withDefaultNamespace("textures/block/destroy_stage_6.png"), 0.5F, 15F, 0xFFFFFFFF, Layer.DECAL);
        final Drawing ribbon = new Drawing.Ribbon("web/0", List.of(new RibbonPoint(face(10, Direction.UP, 0.5F, 0.5F)), new RibbonPoint(face(10, Direction.UP, 1F, 0.5F)),
                new RibbonPoint(face(10, Direction.EAST, 0.5F, 0F))), 0.12F, 0xD8FF5AC8, List.of(new Drawing.Mark(0.5F, 0.1F, 0xFFFFD000)), Layer.RIBBON);
        final Drawing meter = new Drawing.Meter("meter", face(10, Direction.NORTH, 0.5F, 0.9F), 0.6F, 0.07F, new Vector2f(1, 0),
                new Drawing.MeterFill.Timed(1200L, 60, 1F, 0F), 0xA0202020, 0xE040E070, Layer.METER);
        final PickVolume top = new PickVolume("face/up", face(10, Direction.UP, 0.5F, 0.5F), PropPose.DEFAULT,
                new PickShape.Box(new AABB(0, 0, 0, 1, 1 / 64.0, 1)), PickInput.hold(PickButton.ATTACK, PickButton.USE));
        return new Scene(BLOB, List.of(spike, onLog), List.of(decal, ribbon, meter), List.of(top), Optional.of(new Reach(12F, new AABB(-5, 60, -5, 20, 80, 20))));
    }

    private static Drawing.Text words() {
        return new Drawing.Text("page", face(10, Direction.NORTH, 0.5F, 0.2F), PropPose.DEFAULT.withOffset(new Vec3(0, 0.1, 0)),
                List.of(Component.literal("Oak ").append(Component.literal("staff").withStyle(ChatFormatting.GOLD)), Component.translatable("item.minecraft.stick"), Component.empty()),
                1.5F, 0.08F, true, 0xF0FFFFFF, 0xC0101010);
    }

    /** Its stored and sent forms need the game's registries: they are proved on a server ({@code /heddle test row text}). */
    @Test
    void aTextSaysWhatItRefuses() {
        final Drawing.Text t = words();
        final List<Component> line = List.of(Component.literal("a"));
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), List.of(), 1, 0.1F), "no lines");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), java.util.Collections.nCopies(Drawing.Text.MAX_LINES + 1, line.get(0)), 1, 0.1F), "too many");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), line, 0, 0.1F), "no width");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), line, 17, 0.1F), "too wide");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), line, 1, 0), "no height");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), line, 1, 4.1F), "too high");
        assertThrows(IllegalArgumentException.class, () -> Drawing.Text.of("page", t.at(), line, Float.NaN, 0.1F), "not a number");
    }

    @Test
    void aSceneRoundTripsEveryWay() {
        final Scene s = sample();
        assertEquals(s, nbt(Scene.CODEC, s));
        assertEquals(s, json(Scene.CODEC, s));
        final Scene back = wire(Scene.STREAM_CODEC, s);
        // the wire sends points and boxes as floats: compare what floats keep exactly here
        assertEquals(s.props().size(), back.props().size());
        assertEquals(s.props().get(0).key(), back.props().get(0).key());
        assertEquals(s.props().get(0).move().orElseThrow().startTick(), back.props().get(0).move().orElseThrow().startTick());
        assertEquals(s.drawings(), back.drawings());
        assertEquals(s.picks(), back.picks());
        assertEquals(s.reach(), back.reach());
        assertEquals(s.target(), back.target());
        assertEquals(0.55F, back.props().get(0).pose().scale());
        assertEquals(0.5F, back.props().get(0).alpha());
    }

    @Test
    void aFormatPastOneIsRefused() {
        final JsonElement j = Scene.CODEC.encodeStart(JsonOps.INSTANCE, Scene.of(ZONE)).getOrThrow();
        j.getAsJsonObject().addProperty("format", 2);
        assertTrue(Scene.CODEC.parse(JsonOps.INSTANCE, j).isError());
        final RegistryFriendlyByteBuf b = buf();
        Scene.STREAM_CODEC.encode(b, Scene.of(ZONE));
        b.setByte(0, 2);
        assertThrows(RuntimeException.class, () -> Scene.STREAM_CODEC.decode(b));
    }

    @Test
    void capsAreRefused() {
        final PropLine p = sample().props().get(1);
        assertThrows(IllegalArgumentException.class, () -> Scene.of(BLOB).withProps(List.of(p, p)), "two props share a key");
        assertThrows(IllegalArgumentException.class, () -> PropLine.of("Bad Key", p.model(), p.at(), p.pose(), ""));
        // ribbon points past the scene's cap
        final List<RibbonPoint> pts = new ArrayList<>();
        for (int i = 0; i < Drawing.Ribbon.MAX_POINTS; i++) pts.add(new RibbonPoint(face(10, Direction.UP, 0.5F, 0.5F)));
        final List<Drawing> three = new ArrayList<>();
        for (int i = 0; i < 3; i++) three.add(new Drawing.Ribbon("r" + i, pts, 0.1F, -1, List.of(), Layer.RIBBON));
        assertThrows(IllegalArgumentException.class, () -> Scene.of(BLOB).withDrawings(three));
        // a ribbon past its own cap, refused on the wire too
        final List<RibbonPoint> tooMany = new ArrayList<>(pts);
        tooMany.add(pts.get(0));
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Ribbon("r", tooMany, 0.1F, -1, List.of(), Layer.RIBBON));
        final RegistryFriendlyByteBuf b = buf();
        b.writeByte(1);
        FormCodecs.KEY_STREAM.encode(b, "r");
        net.minecraft.network.VarInt.write(b, Drawing.Ribbon.MAX_POINTS + 1);
        assertThrows(RuntimeException.class, () -> Drawing.STREAM_CODEC.decode(b));
    }

    @Test
    void aSceneBeyondItsBytesIsRefused() {
        // within every count cap, past 64 KiB: 64 volumes of 16 boxes on an entity, and two ribbons of 256 entity points
        final List<PickVolume> picks = new ArrayList<>();
        final List<AABB> boxes = new ArrayList<>();
        for (int i = 0; i < PickShape.Boxes.MAX; i++) boxes.add(new AABB(0, 0, 0, 1, 1, 1));
        for (int i = 0; i < Scene.MAX_PICKS; i++) {
            picks.add(new PickVolume("v" + i, new Anchor.EntityPoint(LOG, -1, Vec3.ZERO, new Vec3(0, 1, 0)), PropPose.DEFAULT, new PickShape.Boxes(boxes), PickInput.click(PickButton.USE)));
        }
        final List<Drawing> ribbons = new ArrayList<>();
        final List<RibbonPoint> pts = new ArrayList<>();
        for (int i = 0; i < Drawing.Ribbon.MAX_POINTS; i++) pts.add(new RibbonPoint(new Anchor.EntityPoint(LOG, -1, Vec3.ZERO, new Vec3(0, 1, 0))));
        ribbons.add(new Drawing.Ribbon("a", pts, 0.1F, -1, List.of(), Layer.RIBBON));
        ribbons.add(new Drawing.Ribbon("b", pts, 0.1F, -1, List.of(), Layer.RIBBON));
        final Scene big = new Scene(BLOB, List.of(), ribbons, picks, Optional.empty());
        final RegistryFriendlyByteBuf b = buf();
        final Exception e = assertThrows(IllegalArgumentException.class, () -> Scene.STREAM_CODEC.encode(b, big));
        assertTrue(e.getMessage().contains("bytes"), e.getMessage());
    }

    @Test
    void pickReportsQuantiseTheirSamples() {
        final List<PickSample> samples = new ArrayList<>();
        for (int i = 0; i < 10; i++) samples.add(PickSample.hit(face(10, Direction.UP, i / 10F, 0.25F), Direction.UP, 0, i * 50));
        samples.add(PickSample.miss(520));
        samples.add(PickSample.hit(face(11, Direction.WEST, 0.3F, 0.3F), Direction.WEST, 2, 540));
        final PickReport r = new PickReport(ResourceLocation.fromNamespaceAndPath("stint", "record"), BLOB, "face/up", PickButton.ATTACK, PickPhase.SAMPLES, 7, samples);
        final ByteBuf b = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(b, r);
        final int bytes = b.readableBytes();
        final PickReport back = PickReport.STREAM_CODEC.decode(b);
        assertFalse(b.isReadable());
        assertEquals(r.scene(), back.scene());
        assertEquals(r.stroke(), back.stroke());
        assertEquals(12, back.samples().size());
        for (int i = 0; i < 12; i++) {
            final PickSample a = r.samples().get(i);
            final PickSample c = back.samples().get(i);
            assertEquals(a.on(), c.on());
            assertEquals(a.millis(), c.millis());
            assertEquals(a.part(), c.part());
            if (a.on()) {
                final Anchor.Face x = (Anchor.Face) a.at().orElseThrow();
                final Anchor.Face y = (Anchor.Face) c.at().orElseThrow();
                assertEquals(x.pos(), y.pos());
                assertEquals(x.face(), y.face());
                assertEquals(x.u(), y.u(), 1e-4);
                assertEquals(x.v(), y.v(), 1e-4);
            }
        }
        // a few bytes a sample once the block is known: the header, two full face samples, ten short ones
        assertTrue(bytes < 200, "sent in " + bytes + " bytes");
        // entity and zone points within their quantum
        final PickReport ent = new PickReport(ResourceLocation.fromNamespaceAndPath("stint", "record"), BLOB, "log", PickButton.USE, PickPhase.PRESS, 1,
                List.of(PickSample.hit(new Anchor.EntityPoint(LOG, 2, new Vec3(1.25, -0.5, 3.0), new Vec3(0, 0, 1)), Direction.SOUTH, 0, 0)));
        final ByteBuf e = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(e, ent);
        final Anchor.EntityPoint ep = assertInstanceOf(Anchor.EntityPoint.class, PickReport.STREAM_CODEC.decode(e).samples().get(0).at().orElseThrow());
        assertEquals(LOG, ep.uuid());
        assertEquals(2, ep.part());
        assertTrue(ep.local().distanceTo(new Vec3(1.25, -0.5, 3.0)) < 1.0 / 512, ep.local().toString());
        assertTrue(ep.normal().distanceTo(new Vec3(0, 0, 1)) < 0.02);
        final PickReport zone = new PickReport(ResourceLocation.fromNamespaceAndPath("stint", "record"), ZONE, "plot", PickButton.USE, PickPhase.RELEASE, 1,
                List.of(PickSample.hit(new Anchor.ZonePoint(new Vec3(3.5, 1, 7.25), Direction.UP), Direction.UP, 0, 900)));
        final ByteBuf z = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(z, zone);
        assertEquals(new Anchor.ZonePoint(new Vec3(3.5, 1, 7.25), Direction.UP), PickReport.STREAM_CODEC.decode(z).samples().get(0).at().orElseThrow());
    }

    @Test
    void pickSamplesAtTheEdgesOfTheirRange() {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stint", "record");
        // a zone's far side, at 64.0 from its corner, fits; a hair below 0 (float rounding at the near side) is taken as 0
        final PickReport far = new PickReport(id, ZONE, "plot", PickButton.USE, PickPhase.PRESS, 1,
                List.of(PickSample.hit(new Anchor.ZonePoint(new Vec3(64.0, 0, 63.5), Direction.UP), Direction.UP, 0, 0)));
        final ByteBuf b = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(b, far);
        assertEquals(new Vec3(64.0, 0, 63.5), ((Anchor.ZonePoint) PickReport.STREAM_CODEC.decode(b).samples().get(0).at().orElseThrow()).offset());
        final PickReport below = new PickReport(id, ZONE, "plot", PickButton.USE, PickPhase.PRESS, 1,
                List.of(PickSample.hit(new Anchor.ZonePoint(new Vec3(-0.0005, 0, 0), Direction.UP), Direction.UP, 0, 0)));
        final ByteBuf c = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(c, below);
        assertEquals(0.0, ((Anchor.ZonePoint) PickReport.STREAM_CODEC.decode(c).samples().get(0).at().orElseThrow()).offset().x);
        // an entity point at the edge of its range round-trips; past it, and a zone point past 127.998, is refused when made
        final PickReport edge = new PickReport(id, ZONE, "log", PickButton.USE, PickPhase.PRESS, 1,
                List.of(PickSample.hit(new Anchor.EntityPoint(LOG, -1, new Vec3(63.5, -63.5, 1), new Vec3(0, 1, 0)), Direction.UP, 0, 0)));
        final ByteBuf e = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(e, edge);
        final Vec3 l = ((Anchor.EntityPoint) PickReport.STREAM_CODEC.decode(e).samples().get(0).at().orElseThrow()).local();
        assertEquals(63.5, l.x, 1e-9);
        assertEquals(-63.5, l.y, 1e-9);
        assertFalse(PickSample.fits(new Anchor.EntityPoint(LOG, -1, new Vec3(70, 0, 0), new Vec3(0, 1, 0))));
        assertThrows(IllegalArgumentException.class, () -> PickSample.hit(new Anchor.EntityPoint(LOG, -1, new Vec3(70, 0, 0), new Vec3(0, 1, 0)), Direction.UP, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> PickSample.hit(new Anchor.ZonePoint(new Vec3(130, 0, 0), Direction.UP), Direction.UP, 0, 0));
    }

    @Test
    void storedFormsRefuseRatherThanThrow() {
        // a scene always writes its format
        final JsonElement written = Scene.CODEC.encodeStart(JsonOps.INSTANCE, Scene.of(ZONE)).getOrThrow();
        assertEquals(1, written.getAsJsonObject().get("format").getAsInt());
        // two props sharing a key: an error, not an exception
        final JsonElement withProp = Scene.CODEC.encodeStart(JsonOps.INSTANCE, Scene.of(BLOB).withProps(List.of(sample().props().get(1)))).getOrThrow();
        final com.google.gson.JsonArray props = withProp.getAsJsonObject().getAsJsonArray("props");
        props.add(props.get(0).deepCopy());
        assertTrue(Scene.CODEC.parse(JsonOps.INSTANCE, withProp).isError());
        // a pose's offset past 64 blocks, and a pick box past 64 blocks
        final JsonElement pose = PropPose.CODEC.encodeStart(JsonOps.INSTANCE, PropPose.DEFAULT).getOrThrow();
        pose.getAsJsonObject().add("offset", com.google.gson.JsonParser.parseString("[100, 0, 0]"));
        assertTrue(PropPose.CODEC.parse(JsonOps.INSTANCE, pose).isError());
        assertTrue(PickShape.CODEC.parse(JsonOps.INSTANCE, com.google.gson.JsonParser.parseString("{\"type\":\"box\",\"box\":[0,0,0,100,1,1]}")).isError());
        // a pick report keeps a stored form for a mod's record
        final PickReport r = new PickReport(ResourceLocation.fromNamespaceAndPath("stint", "record"), BLOB, "v", PickButton.ATTACK, PickPhase.CLICK, 3,
                List.of(PickSample.hit(face(10, Direction.UP, 0.25F, 0.75F), Direction.UP, 1, 40)));
        assertEquals(r, json(PickReport.CODEC, r));
        assertEquals(r, nbt(PickReport.CODEC, r));
    }

    @Test
    void pickReportsKeepTheirShape() {
        final PickSample s = PickSample.hit(face(10, Direction.UP, 0.5F, 0.5F), Direction.UP, 0, 0);
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stint", "record");
        assertThrows(IllegalArgumentException.class, () -> new PickReport(id, BLOB, "v", PickButton.USE, PickPhase.PRESS, 1, List.of(s, s)), "a press has one sample");
        final List<PickSample> many = new ArrayList<>();
        for (int i = 0; i <= PickReport.MAX_SAMPLES; i++) many.add(s);
        assertThrows(IllegalArgumentException.class, () -> new PickReport(id, BLOB, "v", PickButton.USE, PickPhase.SAMPLES, 1, many));
        // a decode past the cap fails
        final ByteBuf b = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(b, new PickReport(id, BLOB, "v", PickButton.USE, PickPhase.SAMPLES, 1, List.of(s)));
        final byte[] bytes = new byte[b.readableBytes()];
        b.getBytes(0, bytes);
        // the sample count sits just before the first sample's flags: rewrite it as 17
        final ByteBuf c = Unpooled.wrappedBuffer(bytes);
        final int countAt = bytes.length - (1 + 1 + 1 + 1 + 8 + 1 + 2 + 2) - 1;
        c.setByte(countAt, PickReport.MAX_SAMPLES + 1);
        assertThrows(RuntimeException.class, () -> PickReport.STREAM_CODEC.decode(c));
    }

    /** The vein's tier-2 scene at its largest, as knowledge/archive/suite-api-sketches/heddle/api-sketch-0.10.md, section 10, sizes it (model props in place of items, a few bytes longer each). */
    @Test
    void theVeinsTierTwoSceneFitsStintsSummary() {
        final List<PropLine> props = new ArrayList<>();
        final PropPose rest = new PropPose(Vec3.ZERO, new Vector3f(), 0.55F, new Vec3(0.5, 5 / 16.0, 0.5));
        for (int i = 0; i < 4; i++) {
            props.add(PropLine.of("spike/" + i, new PropModel.Model(ResourceLocation.fromNamespaceAndPath("faet", "heddle_prop/spike")),
                            face(10 + i, Direction.UP, 0.5F, 0.5F), rest, "set")
                    .withMove(new PropMove(rest.withOffset(new Vec3(0, 0.6, 0)), 1000L, 8, Ease.OUT_CUBIC))
                    .withPick(new PickSpec(new PickShape.Box(new AABB(0.2, 0, 0.2, 0.8, 1.4, 0.8)), PickInput.click(PickButton.ATTACK))));
        }
        final List<Drawing> drawings = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            final List<RibbonPoint> pts = new ArrayList<>();
            for (int i = 0; i < 32; i++) pts.add(new RibbonPoint(face(10 + i % 4, Direction.UP, (i % 8) / 8F, 0.5F)));
            drawings.add(new Drawing.Ribbon("web/" + r, pts, 0.12F, 0xD8FF5AC8,
                    List.of(new Drawing.Mark(1, 0.1F, -1), new Drawing.Mark(2, 0.1F, -1), new Drawing.Mark(3, 0.1F, -1)), Layer.RIBBON));
        }
        for (int i = 0; i < 12; i++) {
            drawings.add(new Drawing.Decal("crack/" + i, face(10, Direction.NORTH, 0.5F, 0.5F),
                    ResourceLocation.withDefaultNamespace("textures/block/destroy_stage_6.png"), 0.5F, 30F * i, 0xFFFFFFFF, Layer.DECAL));
        }
        drawings.add(new Drawing.Meter("meter", face(10, Direction.NORTH, 0.5F, 0.9F), 0.6F, 0.07F, new Vector2f(1, 0),
                new Drawing.MeterFill.Fixed(0.5F), 0xA0202020, 0xE040E070, Layer.METER));
        final int bytes = Scene.encodedSize(new Scene(BLOB, props, drawings, List.of(), Optional.empty()), RegistryAccess.EMPTY);
        System.out.println("B-141: the vein's tier-2 scene, sent: " + bytes + " bytes");
        assertTrue(bytes < 8192 - 600, "under Stint's 8 KiB with room for its members: " + bytes);
    }

    @Test
    void effectCallsRoundTrip() {
        final EffectCall c = new EffectCall(ResourceLocation.fromNamespaceAndPath("heddle", "test_burst"), ZONE,
                new Anchor.ZonePoint(new Vec3(1, 1, 1), Direction.UP), 0xFF20C0FF, 2F).withSecond(0xFFC98A4B);
        assertEquals(0xFFC98A4B, c.withColour(1).withScale(3F).second(), "another colour or scale keeps the second");
        final com.google.gson.JsonObject old = EffectCall.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, c).getOrThrow().getAsJsonObject();
        assertTrue(old.has("second"));
        old.remove("second");
        assertEquals(c.withSecond(0), EffectCall.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, old).getOrThrow(), "one stored before 0.26.0");
        assertEquals(c, nbt(EffectCall.CODEC, c));
        assertEquals(c, json(EffectCall.CODEC, c));
        final ByteBuf b = Unpooled.buffer();
        EffectCall.STREAM_CODEC.encode(b, c);
        assertEquals(c, EffectCall.STREAM_CODEC.decode(b));
        assertThrows(IllegalArgumentException.class, () -> new EffectCall(c.effect(), ZONE, c.at(), 0, 100F));
    }

    /** What a form's constructor and its sent form take ("above 0"), its stored form takes too: a prop that grows from next to nothing can be saved. */
    @Test
    void aVerySmallSizeCanBeStored() {
        final float tiny = 0.0005F;
        final PropPose pose = new PropPose(Vec3.ZERO, new Vector3f(), tiny, Vec3.ZERO);
        final Anchor at = face(10, Direction.UP, 0.5F, 0.5F);
        assertEquals(pose, PropPose.CODEC.parse(JsonOps.INSTANCE, PropPose.CODEC.encodeStart(JsonOps.INSTANCE, pose).getOrThrow()).getOrThrow());
        for (final Drawing d : new Drawing[] {
                new Drawing.Decal("d", at, ResourceLocation.fromNamespaceAndPath("heddle", "x"), tiny, 0, -1, Layer.values()[0], Blend.values()[0]),
                new Drawing.Meter("m", at, tiny, tiny, new Vector2f(1, 0), new Drawing.MeterFill.Fixed(0.5F), 0, 0, Layer.values()[0])}) {
            assertEquals(d, Drawing.CODEC.parse(NbtOps.INSTANCE, Drawing.CODEC.encodeStart(NbtOps.INSTANCE, d).getOrThrow()).getOrThrow());
        }
        assertThrows(IllegalArgumentException.class, () -> new PropPose(Vec3.ZERO, new Vector3f(), 0, Vec3.ZERO));
        assertTrue(PropPose.CODEC.parse(JsonOps.INSTANCE, com.google.gson.JsonParser.parseString("{\"scale\":0}")).isError(), "nothing at all is still refused");
    }
}
