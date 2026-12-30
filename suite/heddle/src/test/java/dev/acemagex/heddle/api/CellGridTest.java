package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.VarInt;
import org.junit.jupiter.api.Test;

/** Heddle 0.13.0's cell grid, mask and changes (suite/heddle/docs/scenes-cell-bodies.md): removals, versions, faces, forms and caps. */
class CellGridTest {

    /** A 1 by 2 by 1 block log at 16 a block: 16 x 32 x 16 cells. */
    private static CellGrid log() {
        return CellGrid.full(16, 16, 32, 16);
    }

    @Test
    void aLogIsEightThousandCellsInOneKibibyteOfBits() {
        final CellGrid g = log();
        assertEquals(8_192, g.size());
        assertEquals(8_192, g.solidCount());
        assertEquals(0, g.version());
        final ByteBuf b = Unpooled.buffer();
        CellGrid.STREAM_CODEC.encode(b, g);
        // the bits are 1 KiB (8,192 bits); then the identity (8 bytes) and five one- or two-byte var-ints
        assertEquals(1_024, g.size() / 8);
        assertTrue(b.readableBytes() >= 1_024 + 8 && b.readableBytes() <= 1_024 + 8 + 10, "sent size " + b.readableBytes());
        assertEquals(g.snapshot(), CellGrid.STREAM_CODEC.decode(b).snapshot());
    }

    @Test
    void indicesFollowTheTrialsOrder() {
        final CellGrid g = CellGrid.empty(16, 5, 6, 7);
        assertEquals((3 * 7 + 4) * 5 + 2, g.index(2, 3, 4));
        final int i = g.index(2, 3, 4);
        assertEquals(2, g.x(i));
        assertEquals(3, g.y(i));
        assertEquals(4, g.z(i));
        assertEquals(-1, g.index(5, 0, 0), "outside");
        assertFalse(g.solid(-1, 0, 0));
        assertFalse(g.solid(999));
    }

    @Test
    void removalTakesSolidCellsInOrderAndMovesTheVersionOnce() {
        final CellGrid g = log();
        final int a = g.index(0, 0, 0);
        final int b = g.index(1, 0, 0);
        final CellChanges c = g.remove(IntList.of(b, a, b, 99_999));
        assertEquals(IntList.of(b, a), c.removed(), "in order, each once, the outside index skipped");
        assertEquals(0, c.from());
        assertEquals(1, c.to());
        assertEquals(1, g.version());
        assertEquals(8_190, g.solidCount());
        assertFalse(g.solid(a));
        // nothing left to take: no change, no version
        final CellChanges none = g.remove(IntList.of(a, b));
        assertTrue(none.isEmpty());
        assertEquals(1, g.version());
        // control: adding back moves it again
        assertEquals(IntList.of(a), g.add(IntList.of(a)).added());
        assertEquals(2, g.version());
    }

    @Test
    void aChangeAppliesOnlyAtItsVersion() {
        final CellGrid server = log();
        final CellGrid client = server.copy();
        final CellChanges first = server.remove(IntList.of(5, 6, 7));
        final CellChanges second = server.remove(IntList.of(8));
        assertFalse(client.apply(second), "a change from a later version is refused");
        assertEquals(0, client.version());
        assertTrue(client.solid(8), "and nothing changed");
        assertTrue(client.apply(first));
        assertTrue(client.apply(second));
        assertEquals(server.snapshot(), client.snapshot());
        assertFalse(client.apply(first), "a change applied twice is refused the second time");
    }

    @Test
    void aChangeNamingACellOutsideTheGridIsRefusedWhole() {
        final CellGrid g = CellGrid.full(16, 4, 4, 4);
        final CellChanges bad = new CellChanges(g.id(), 0, 1, IntList.of(1, 64), IntList.of());
        assertFalse(g.apply(bad));
        assertTrue(g.solid(1), "the inside cell before it was not taken either");
        assertEquals(0, g.version());
    }

    @Test
    void aFaceIsOpenWhenItsNeighbourIsEmptyOrOutside() {
        final CellGrid g = CellGrid.full(16, 3, 3, 3);
        final int centre = g.index(1, 1, 1);
        for (final Direction d : Direction.values()) assertFalse(g.open(centre, d), "buried on " + d);
        assertTrue(g.open(g.index(0, 1, 1), Direction.WEST), "the grid's edge");
        g.remove(IntList.of(g.index(2, 1, 1)));
        assertTrue(g.open(centre, Direction.EAST));
        assertFalse(g.open(centre, Direction.UP));
        assertFalse(g.open(g.index(2, 1, 1), Direction.WEST), "an empty cell has no open face");
    }

    @Test
    void storedFormsRoundTrip() {
        final CellGrid g = log();
        g.remove(IntList.of(0, 17, 8_191));
        final Tag t = CellGrid.CODEC.encodeStart(NbtOps.INSTANCE, g).getOrThrow();
        assertEquals(g.snapshot(), CellGrid.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow().snapshot());
        final JsonElement j = CellGrid.CODEC.encodeStart(JsonOps.INSTANCE, g).getOrThrow();
        final CellGrid back = CellGrid.CODEC.parse(JsonOps.INSTANCE, j).getOrThrow();
        assertEquals(g.snapshot(), back.snapshot());
        assertEquals(1, back.version());
        final CellMask m = g.mask();
        assertEquals(m, CellMask.CODEC.parse(JsonOps.INSTANCE, CellMask.CODEC.encodeStart(JsonOps.INSTANCE, m).getOrThrow()).getOrThrow());
        final ByteBuf b = Unpooled.buffer();
        CellMask.STREAM_CODEC.encode(b, m);
        assertEquals(m, CellMask.STREAM_CODEC.decode(b));
        assertEquals(8_189, m.count());
        assertTrue(m.fits(g));
    }

    @Test
    void aMaskIsASnapshot() {
        final CellGrid g = CellGrid.full(16, 2, 2, 2);
        final CellMask m = g.mask();
        g.remove(IntList.of(0));
        assertTrue(m.has(0), "the mask kept the cell the grid lost");
        assertFalse(g.solid(0));
    }

    @Test
    void capsAreRefusedWhenMadeAndRead() {
        assertThrows(IllegalArgumentException.class, () -> CellGrid.full(16, 129, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> CellGrid.full(16, 128, 128, 5), "past 65,536 cells");
        assertThrows(IllegalArgumentException.class, () -> CellGrid.full(33, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> CellGrid.full(0, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> CellGrid.full(1, 65, 1, 1), "past 64 blocks along an axis");
        assertEquals(64, CellGrid.full(1, 64, 1, 1).size(), "the control: 64 blocks at 1 a block");
        // control: the largest allowed grid
        assertEquals(65_536, CellGrid.full(16, 128, 32, 16).size());
        // a forged header is refused before anything is allocated from it
        final ByteBuf b = Unpooled.buffer();
        b.writeLong(1L);
        VarInt.write(b, 16);
        VarInt.write(b, 128);
        VarInt.write(b, 128);
        VarInt.write(b, 128);
        VarInt.write(b, 0);
        assertThrows(IllegalArgumentException.class, () -> CellGrid.STREAM_CODEC.decode(b));
        // a stored grid with the wrong number of bytes of bits
        final JsonElement j = CellGrid.CODEC.encodeStart(JsonOps.INSTANCE, CellGrid.full(16, 2, 2, 2)).getOrThrow();
        j.getAsJsonObject().addProperty("cells", "AAAA");
        assertTrue(CellGrid.CODEC.parse(JsonOps.INSTANCE, j).isError());
    }

    @Test
    void changesRoundTripAndRefuseWhatTheyMustNot() {
        final CellChanges c = new CellChanges(9L, 4, 5, IntList.of(300, 301, 316, 45), IntList.of(7));
        final ByteBuf b = Unpooled.buffer();
        CellChanges.STREAM_CODEC.encode(b, c);
        assertTrue(b.readableBytes() < 8 + 16, "the grid's identity, then neighbouring cells take a byte or two: " + b.readableBytes());
        assertEquals(c, CellChanges.STREAM_CODEC.decode(b));
        assertEquals(c, CellChanges.CODEC.parse(JsonOps.INSTANCE, CellChanges.CODEC.encodeStart(JsonOps.INSTANCE, c).getOrThrow()).getOrThrow());
        assertThrows(IllegalArgumentException.class, () -> new CellChanges(9L, 4, 6, IntList.of(1), IntList.of()), "a change moves one version");
        assertThrows(IllegalArgumentException.class, () -> new CellChanges(9L, 4, 5, IntList.of(), IntList.of()), "an empty change moves none");
        assertThrows(IllegalArgumentException.class, () -> new CellChanges(9L, 0, 1, IntList.of(-1), IntList.of()));
        assertThrows(IllegalArgumentException.class, () -> new CellChanges(9L, 0, 1, IntList.of(new int[CellChanges.MAX_CELLS + 1]), IntList.of()));
        // a forged count past the cap is refused when read
        final ByteBuf f = Unpooled.buffer();
        f.writeLong(9L);
        VarInt.write(f, 0);
        VarInt.write(f, 1);
        VarInt.write(f, CellChanges.MAX_CELLS + 1);
        assertThrows(IllegalArgumentException.class, () -> CellChanges.STREAM_CODEC.decode(f));
    }

    @Test
    void aGridHasAnIdentityThatCopiesAndFormsKeep() {
        final CellGrid a = CellGrid.full(16, 4, 4, 4);
        final CellGrid b = CellGrid.full(16, 4, 4, 4);
        assertTrue(a.id() != b.id(), "two fresh grids of one size are told apart");
        assertEquals(a.id(), a.copy().id());
        final ByteBuf buf = Unpooled.buffer();
        CellGrid.STREAM_CODEC.encode(buf, a);
        assertEquals(a.id(), CellGrid.STREAM_CODEC.decode(buf).id());
        assertEquals(a.snapshot(), CellGrid.CODEC.parse(JsonOps.INSTANCE, CellGrid.CODEC.encodeStart(JsonOps.INSTANCE, a).getOrThrow()).getOrThrow().snapshot());
        // a change for one grid is refused by another of the same size and version
        final CellChanges forA = a.copy().remove(IntList.of(3));
        assertFalse(b.apply(forA), "another grid's change");
        assertTrue(b.solid(3));
        assertTrue(a.apply(forA), "the control: its own grid takes it");
    }

    @Test
    void aSnapshotIsACopyAClientRebuildsFrom() {
        final CellGrid server = CellGrid.full(16, 4, 8, 4);
        server.remove(IntList.of(1, 2, 3));
        final CellSnapshot s = server.snapshot();
        server.remove(IntList.of(4));
        assertTrue(s.cells().has(4), "the snapshot kept what the grid lost after it");
        assertEquals(1, s.version());
        final ByteBuf b = Unpooled.buffer();
        CellSnapshot.STREAM_CODEC.encode(b, s);
        final CellSnapshot back = CellSnapshot.STREAM_CODEC.decode(b);
        assertEquals(s, back, "equal by content");
        assertEquals(s, CellSnapshot.CODEC.parse(NbtOps.INSTANCE, CellSnapshot.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow()).getOrThrow());
        final CellGrid client = CellGrid.of(back);
        assertEquals(server.id(), client.id());
        assertEquals(1, client.version());
        final CellChanges next = server.copy().remove(IntList.of(5));
        assertFalse(client.apply(next), "the server's grid moved on to version 2 first");
        assertTrue(client.apply(new CellChanges(server.id(), 1, 2, IntList.of(4), IntList.of())), "the change it missed, then");
    }

    @Test
    void aChangePastTheCapIsRefusedBeforeAnyCellChanges() {
        final CellGrid g = CellGrid.full(32, 32, 64, 32);   // a 1 x 2 x 1 log at 32 a block: 65,536 cells
        final int[] tooMany = new int[CellChanges.MAX_CELLS + 1];
        for (int i = 0; i < tooMany.length; i++) tooMany[i] = i;
        assertThrows(IllegalArgumentException.class, () -> g.remove(IntList.of(tooMany)));
        assertEquals(65_536, g.solidCount(), "nothing was removed");
        assertEquals(0, g.version(), "the version did not move");
        // the control: exactly the cap passes
        final int[] cap = java.util.Arrays.copyOf(tooMany, CellChanges.MAX_CELLS);
        assertEquals(CellChanges.MAX_CELLS, g.remove(IntList.of(cap)).removed().size());
        assertEquals(1, g.version());
        // a cell listed twice counts once toward the cap
        final CellGrid h = CellGrid.full(32, 32, 64, 32);
        final int[] doubled = new int[CellChanges.MAX_CELLS * 2];
        for (int i = 0; i < doubled.length; i++) doubled[i] = i / 2;
        assertEquals(CellChanges.MAX_CELLS, h.remove(IntList.of(doubled)).removed().size());
    }

    @Test
    void aLayerIsEverySolidCellAtOneDepthAlongAnAxis() {
        final CellGrid g = CellGrid.full(16, 4, 5, 6);
        assertEquals(5 * 6, g.layer(net.minecraft.core.Direction.Axis.X, 2).size());
        assertEquals(4 * 6, g.layer(net.minecraft.core.Direction.Axis.Y, 0).size());
        assertEquals(4 * 5, g.layer(net.minecraft.core.Direction.Axis.Z, 5).size());
        g.remove(IntList.of(g.index(1, 3, 2), g.index(2, 3, 2)));
        final IntList y3 = g.layer(net.minecraft.core.Direction.Axis.Y, 3);
        assertEquals(4 * 6 - 2, y3.size(), "empty cells are left out");
        for (int i = 0; i < y3.size(); i++) {
            assertEquals(3, g.y(y3.getInt(i)), "every cell at y 3");
            if (i > 0) assertTrue(y3.getInt(i) > y3.getInt(i - 1), "in index order");
        }
        assertTrue(g.layer(net.minecraft.core.Direction.Axis.X, 4).isEmpty(), "outside the grid: none");
        assertTrue(g.layer(net.minecraft.core.Direction.Axis.X, -1).isEmpty());
        // the largest layer fits one change
        assertTrue(CellGrid.MAX_SIDE * CellGrid.MAX_SIDE <= CellChanges.MAX_CELLS);
    }

    @Test
    void aGridsEqualityIsItsOwnAndItsSnapshotsAreCompared() {
        final CellGrid g = CellGrid.full(16, 2, 2, 2);
        final CellGrid copy = g.copy();
        assertFalse(g.equals(copy), "two grid objects are two grids, even with the same cells");
        assertEquals(g.snapshot(), copy.snapshot(), "their snapshots are equal by content");
    }
}
