package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.VarInt;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * 0.13.0: chips in a held stroke's samples (suite/heddle/docs/scenes-picking-and-effects.md): their forms, the cap, chips on
 * samples only, and the server's own cancel carrying none.
 */
class ChipPicksTest {

    private static final TargetIdentity BLOB = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"),
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(BlockPos.ZERO));
    private static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("heddle", "test_scene");
    private static final Anchor.Face FACE = new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F);

    private static List<CellChip> chips(final int n) {
        final List<CellChip> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new CellChip(i * 3, Direction.from3DDataValue(i % 6), i % 4));
        return out;
    }

    private static PickReport sent(final PickReport r) {
        final ByteBuf b = Unpooled.buffer();
        ScenePayloads.Pick.STREAM_CODEC.encode(b, new ScenePayloads.Pick(r));
        return ScenePayloads.Pick.STREAM_CODEC.decode(b).report();
    }

    @Test
    void aSamplesChipsTravelWholeAndAMissMayCarryThemToo() {
        final PickSample withChips = PickSample.hit(FACE, Direction.UP, 37, 120).withChips(chips(5));
        final PickSample miss = PickSample.miss(140).withChips(chips(2));
        final PickSample plain = PickSample.hit(FACE, Direction.UP, 38, 160);
        final PickReport r = new PickReport(SCENE, BLOB, "workpiece", PickButton.ATTACK, PickPhase.SAMPLES, 7, List.of(withChips, miss, plain));
        final PickReport back = sent(r);
        assertEquals(chips(5), back.samples().get(0).chips());
        assertEquals(chips(2), back.samples().get(1).chips());
        assertTrue(back.samples().get(2).chips().isEmpty());
        assertEquals(37, back.samples().get(0).part(), "the hit cell rides as the sample's part");
        // the stored form
        assertEquals(r, PickReport.CODEC.parse(JsonOps.INSTANCE, PickReport.CODEC.encodeStart(JsonOps.INSTANCE, r).getOrThrow()).getOrThrow());
    }

    @Test
    void aSampleCarriesAtMost32ChipsAndOnlyASamplesReportCarriesAny() {
        assertEquals(32, PickSample.hit(FACE, Direction.UP, 0, 0).withChips(chips(32)).chips().size());
        assertThrows(IllegalArgumentException.class, () -> PickSample.hit(FACE, Direction.UP, 0, 0).withChips(chips(33)));
        final PickSample s = PickSample.hit(FACE, Direction.UP, 0, 0).withChips(chips(1));
        for (final PickPhase phase : List.of(PickPhase.PRESS, PickPhase.RELEASE, PickPhase.CANCEL, PickPhase.CLICK)) {
            assertThrows(IllegalArgumentException.class, () -> new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, phase, 1, List.of(s)), phase.name());
        }
        // a chip's own bounds
        assertThrows(IllegalArgumentException.class, () -> new CellChip(-1, Direction.UP, 0));
        assertThrows(IllegalArgumentException.class, () -> new CellChip(0, Direction.UP, 256));
    }

    @Test
    void aForgedCountPast32IsRefusedWhenRead() {
        // a report written by hand: one sample, flags "face anchor, chips follow", then a count of 33
        final PickReport ok = new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, PickPhase.SAMPLES, 1,
                List.of(PickSample.hit(FACE, Direction.UP, 0, 0).withChips(chips(1))));
        final ByteBuf b = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(b, ok);
        final byte[] bytes = new byte[b.readableBytes()];
        b.getBytes(0, bytes);
        // the chips' count is the third byte from the end before the chip (var-int cell 0, face, tag): rewrite the tail
        final ByteBuf forged = Unpooled.buffer();
        forged.writeBytes(bytes, 0, bytes.length - 4);
        VarInt.write(forged, 33);
        for (int i = 0; i < 33; i++) {
            VarInt.write(forged, i);
            forged.writeByte(1);
            forged.writeByte(0);
        }
        assertThrows(IllegalArgumentException.class, () -> PickReport.STREAM_CODEC.decode(forged));
        // the control: the honest bytes read back (the chips whole; u and v are quantised to 1/65535)
        assertEquals(ok.samples().get(0).chips(), PickReport.STREAM_CODEC.decode(Unpooled.wrappedBuffer(bytes)).samples().get(0).chips());
    }

    @Test
    void theServersOwnCancelCarriesNoChips() {
        final PickGate g = new PickGate();
        final Vec3 eye = new Vec3(0.5, 2.6, 0.5);
        final PickGate.World w = new PickGate.World(true, true, true, Optional.empty(), eye, 4.5, a -> Optional.of(((Anchor.Face) a).world()), u -> 0.0, 0);
        assertTrue(g.check(sent(new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, PickPhase.PRESS, 1, List.of(PickSample.hit(FACE, Direction.UP, 0, 0)))), w)
                .refused().isEmpty());
        final PickGate.World later = new PickGate.World(true, true, true, Optional.empty(), eye, 4.5, a -> Optional.of(((Anchor.Face) a).world()), u -> 0.0,
                80_000_000L);
        assertTrue(g.check(sent(new PickReport(SCENE, BLOB, "v", PickButton.ATTACK, PickPhase.SAMPLES, 1,
                List.of(PickSample.hit(FACE, Direction.UP, 0, 50).withChips(chips(3))))), later).refused().isEmpty());
        final PickReport cancel = g.cancelOpen().orElseThrow();
        assertEquals(PickPhase.CANCEL, cancel.phase());
        assertTrue(cancel.samples().get(0).chips().isEmpty(), "the chips were replayed when their sample came");
        assertEquals(50, cancel.samples().get(0).millis(), "built from the last sample, as before");
    }
}
