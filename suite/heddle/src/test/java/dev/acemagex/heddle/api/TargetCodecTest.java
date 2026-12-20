package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.9.0's stored and sent forms for targets (H1): the anchor codec's round trip for each variant (NBT, JSON and the
 * wire), its format number, a face's u and v on each of the six faces, the identity's three ids and its dimension rule,
 * and a target's members and data.
 */
class TargetCodecTest {

    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final ResourceLocation BLOB = ResourceLocation.fromNamespaceAndPath("heddle", "block_blob");
    private static final UUID LOG = UUID.fromString("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

    private static <T> T nbt(final Codec<T> codec, final T value) {
        final Tag t = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    private static <T> T json(final Codec<T> codec, final T value) {
        final JsonElement j = codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow();
        return codec.parse(JsonOps.INSTANCE, j).getOrThrow();
    }

    private static <T> T wire(final StreamCodec<ByteBuf, T> codec, final T value) {
        final ByteBuf buf = Unpooled.buffer();
        codec.encode(buf, value);
        final T back = codec.decode(buf);
        assertFalse(buf.isReadable(), "nothing left over");
        return back;
    }

    private static final List<Anchor> ANCHORS = List.of(
            new Anchor.Face(new BlockPos(-30, 12, 400), Direction.NORTH, 0.25F, 1.0F),
            new Anchor.ZonePoint(new Vec3(3.5, 0, 7.25), Direction.UP),
            new Anchor.EntityPoint(LOG, -1, new Vec3(0, 0.4, -2.5), new Vec3(0, 1, 0)),
            new Anchor.EntityPoint(LOG, 2, new Vec3(1, 0, 0), new Vec3(1, 0, 0)));

    @Test
    void everyAnchorRoundTripsInEveryForm() {
        for (final Anchor a : ANCHORS) {
            assertEquals(a, nbt(Anchor.CODEC, a), "NBT: " + a);
            assertEquals(a, json(Anchor.CODEC, a), "JSON: " + a);
            assertEquals(a, wire(Anchor.STREAM_CODEC, a), "wire: " + a);
        }
    }

    @Test
    void theStoredFormCarriesItsTypeAndFormat() {
        final JsonObject j = Anchor.CODEC.encodeStart(JsonOps.INSTANCE, ANCHORS.get(2)).getOrThrow().getAsJsonObject();
        assertEquals("entity", j.get("type").getAsString());
        assertEquals(1, j.get("format").getAsInt());
        final JsonObject noFormat = JsonParser.parseString("{\"type\":\"face\",\"pos\":0,\"face\":\"up\",\"u\":0.5,\"v\":0.5}").getAsJsonObject();
        assertEquals(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), Anchor.CODEC.parse(JsonOps.INSTANCE, noFormat).getOrThrow(), "a missing format reads as 1");
        final JsonObject newer = noFormat.deepCopy();
        newer.addProperty("format", 2);
        assertTrue(Anchor.CODEC.parse(JsonOps.INSTANCE, newer).error().isPresent(), "a newer format is refused, not misread");
        final JsonObject outOfRange = noFormat.deepCopy();
        outOfRange.addProperty("u", 1.5);
        assertTrue(Anchor.CODEC.parse(JsonOps.INSTANCE, outOfRange).error().isPresent(), "u past 1 is refused");
        final JsonObject unknown = noFormat.deepCopy();
        unknown.addProperty("type", "line");
        assertTrue(Anchor.CODEC.parse(JsonOps.INSTANCE, unknown).error().isPresent(), "an unknown type is refused");
    }

    @Test
    void aFacesUAndVRunAsItsTextureFromOutside() {
        // (u, v) = (0, 0) is the top left seen from outside; (1, 1) the bottom right
        final Vec3[][] topLeftAndBottomRight = {
                { new Vec3(1, 1, 0), new Vec3(0, 0, 0) },   // north, seen from -z
                { new Vec3(0, 1, 1), new Vec3(1, 0, 1) },   // south, seen from +z
                { new Vec3(0, 1, 0), new Vec3(0, 0, 1) },   // west, seen from -x
                { new Vec3(1, 1, 1), new Vec3(1, 0, 0) },   // east, seen from +x
                { new Vec3(0, 1, 0), new Vec3(1, 1, 1) },   // up
                { new Vec3(0, 0, 1), new Vec3(1, 0, 0) } }; // down
        final Direction[] faces = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN };
        for (int i = 0; i < faces.length; i++) {
            assertEquals(topLeftAndBottomRight[i][0], new Anchor.Face(BlockPos.ZERO, faces[i], 0, 0).local(), faces[i] + " top left");
            assertEquals(topLeftAndBottomRight[i][1], new Anchor.Face(BlockPos.ZERO, faces[i], 1, 1).local(), faces[i] + " bottom right");
        }
        assertEquals(new Vec3(10.5, 65.5, -3.0), new Anchor.Face(new BlockPos(10, 65, -4), Direction.SOUTH, 0.5F, 0.5F).world());
    }

    @Test
    void theThreeIdentitiesRoundTrip() {
        final List<TargetIdentity> ids = List.of(
                TargetIdentity.of(BLOB, OVERWORLD, new TargetId.AtBlock(new BlockPos(5, -40, 9))),
                TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "zone"), OVERWORLD, new TargetId.Zone(new BlockPos(-8, 64, 0), new Vec3i(12, 3, 5))),
                TargetIdentity.ofEntity(ResourceLocation.fromNamespaceAndPath("dtcompat", "log"), LOG));
        for (final TargetIdentity id : ids) {
            assertEquals(id, nbt(TargetIdentity.CODEC, id));
            assertEquals(id, json(TargetIdentity.CODEC, id));
            assertEquals(id, wire(TargetIdentity.STREAM_CODEC, id));
        }
        final JsonObject zone = TargetIdentity.CODEC.encodeStart(JsonOps.INSTANCE, ids.get(1)).getOrThrow().getAsJsonObject();
        assertEquals("zone", zone.getAsJsonObject("id").get("type").getAsString(), "the id carries its own type tag");
        assertTrue(zone.getAsJsonObject("id").has("corner") && zone.getAsJsonObject("id").has("size"), "a zone is its corner and size");
        assertFalse(TargetIdentity.CODEC.encodeStart(JsonOps.INSTANCE, ids.get(2)).getOrThrow().getAsJsonObject().has("dimension"), "an entity's has no dimension");
        assertEquals("heddle:block_blob|minecraft:overworld|b:5,-40,9", ids.get(0).asKey());
        assertEquals("dtcompat:log|-|e:" + LOG, ids.get(2).asKey());
    }

    @Test
    void theDimensionRuleIsKept() {
        assertThrows(IllegalArgumentException.class, () -> new TargetIdentity(BLOB, Optional.of(OVERWORLD), new TargetId.OfEntity(LOG)));
        assertThrows(IllegalArgumentException.class, () -> new TargetIdentity(BLOB, Optional.empty(), new TargetId.AtBlock(BlockPos.ZERO)));
        final JsonObject bad = JsonParser.parseString("{\"kind\":\"heddle:block_blob\",\"id\":{\"type\":\"block\",\"pos\":0}}").getAsJsonObject();
        assertTrue(TargetIdentity.CODEC.parse(JsonOps.INSTANCE, bad).error().isPresent(), "a block id with no dimension is refused, not thrown");
        final JsonObject badZone = JsonParser.parseString("{\"kind\":\"heddle:zone\",\"dimension\":\"minecraft:overworld\",\"id\":{\"type\":\"zone\",\"corner\":[0,0,0],\"size\":[0,1,1]}}").getAsJsonObject();
        assertTrue(TargetIdentity.CODEC.parse(JsonOps.INSTANCE, badZone).error().isPresent(), "a zone of size 0 is refused");
    }

    @Test
    void theLongestKeyFitsAnActivitysKey() {
        final String ns = "n".repeat(30);
        final TargetIdentity longest = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath(ns, "p".repeat(60)),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ns, "d".repeat(60))),
                new TargetId.Zone(new BlockPos(-29_999_999, -64, -29_999_999), new Vec3i(64, 64, 64)));
        assertTrue(longest.asKey().length() <= 256, "a long kind, dimension and zone stay under TimedPayloads.Start.MAX_KEY: " + longest.asKey().length());
    }

    @Test
    void aTargetRoundTripsWithItsMembersAndData() {
        final TargetIdentity id = TargetIdentity.of(BLOB, OVERWORLD, new TargetId.AtBlock(new BlockPos(0, 10, 0)));
        final CompoundTag data = new CompoundTag();
        data.putString("species", "oak");
        final Target t = new Target(id, List.of(new BlockPos(0, 10, 0), new BlockPos(1, 10, 0), new BlockPos(0, 11, 0)), data);
        final Target back = nbt(Target.CODEC, t);
        assertEquals(t.identity(), back.identity());
        assertEquals(t.members(), back.members());
        assertEquals(t.data(), back.data());
        data.putString("species", "birch");
        assertEquals("oak", t.data().getString("species"), "the data was copied in");
        t.data().putString("species", "spruce");
        assertEquals("oak", t.data().getString("species"), "and is copied out");
    }

    @Test
    void aTargetRefusesMembersOutOfOrderOrNotStartingAtItsIdentity() {
        final TargetIdentity id = TargetIdentity.of(BLOB, OVERWORLD, new TargetId.AtBlock(new BlockPos(0, 10, 0)));
        assertThrows(IllegalArgumentException.class, () -> new Target(id, List.of()), "a blob needs members");
        assertThrows(IllegalArgumentException.class, () -> new Target(id, List.of(new BlockPos(1, 10, 0), new BlockPos(0, 10, 0))), "not starting at the identity");
        assertThrows(IllegalArgumentException.class, () -> new Target(id, List.of(new BlockPos(0, 10, 0), new BlockPos(0, 10, 0))), "a member twice");
        final CompoundTag big = new CompoundTag();
        big.putString("x", "y".repeat(2000));
        assertThrows(IllegalArgumentException.class, () -> new Target(TargetIdentity.ofEntity(BLOB, LOG), List.of(), big), "data over 1,024 bytes");
    }
}
