package dev.acemagex.heddle.claim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.ClaimSource;
import dev.acemagex.heddle.api.ClaimedInput;
import dev.acemagex.heddle.api.PickButton;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

/** The input claim's table, places and messages without the game (0.11.0, api-sketch-0.11.md, section 2). */
class ClaimsTest {

    private static final String OVER = "overworld";
    private static final String NETHER = "nether";
    private static final ResourceLocation STINT = ResourceLocation.fromNamespaceAndPath("stint", "stint");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("other", "mod");
    private static final int USE = ClaimTable.mask(EnumSet.of(PickButton.USE));
    private static final int BOTH = ClaimTable.mask(EnumSet.allOf(PickButton.class));

    private static ClaimPlace box(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1) {
        return new ClaimPlace.Box(new BoundingBox(x0, y0, z0, x1, y1, z1));
    }

    @Test
    void theHighestBandWinsAndATieGoesToTheFirst() {
        final ClaimTable t = new ClaimTable();
        final BlockPos p = new BlockPos(5, 64, 5);
        t.put(OVER, new ClaimTable.Entry(1, OTHER, 10, USE, box(0, 60, 0, 9, 70, 9)));
        t.put(OVER, new ClaimTable.Entry(2, STINT, 20, BOTH, new ClaimPlace.Blocks(Set.of(p))));
        assertEquals(Optional.of(new ClaimedInput(STINT, 20, ClaimSource.PLACE)), t.atBlock(OVER, p, null, PickButton.USE), "20 over 10");
        t.put(OVER, new ClaimTable.Entry(3, OTHER, 20, BOTH, box(5, 64, 5, 5, 64, 5)));
        assertEquals(STINT, t.atBlock(OVER, p, null, PickButton.USE).get().owner(), "a tie: the first made");
        assertEquals(OTHER, t.atBlock(OVER, new BlockPos(1, 61, 1), null, PickButton.USE).get().owner(), "only the box there");
        assertEquals(Optional.empty(), t.atBlock(OVER, new BlockPos(1, 61, 1), null, PickButton.ATTACK), "the box takes use only");
        assertEquals(Optional.empty(), t.atBlock(NETHER, p, null, PickButton.USE), "another dimension holds none");
        assertEquals(Optional.empty(), t.atBlock(OVER, new BlockPos(50, 64, 50), null, PickButton.USE), "outside every place");
    }

    @Test
    void kindsAnswerByBlockAndTypeAndPlacesByEntity() {
        final ClaimTable t = new ClaimTable();
        final UUID cow = UUID.fromString("00000000-0000-0000-0000-00000000c0a5");
        t.setKinds(new ClaimTable.Kinds(1, STINT, 20, USE, Set.of("tin_ore"), Set.of()));
        assertEquals(Optional.of(new ClaimedInput(STINT, 20, ClaimSource.KIND)), t.atBlock(OVER, BlockPos.ZERO, "tin_ore", PickButton.USE));
        assertEquals(Optional.empty(), t.atBlock(OVER, BlockPos.ZERO, "stone", PickButton.USE), "another block");
        assertEquals(Optional.empty(), t.atBlock(OVER, BlockPos.ZERO, null, PickButton.USE), "an unloaded block has no kind");
        assertEquals(Optional.empty(), t.atEntity(OVER, cow, "cow", PickButton.USE), "no entity kind claimed");
        t.put(OVER, new ClaimTable.Entry(2, STINT, 20, BOTH, new ClaimPlace.OfEntity(cow)));
        assertEquals(ClaimSource.PLACE, t.atEntity(OVER, cow, "cow", PickButton.ATTACK).get().source(), "the entity's own claim");
        assertEquals(Optional.empty(), t.atEntity(OVER, UUID.randomUUID(), "cow", PickButton.USE), "another cow");
        t.setKinds(new ClaimTable.Kinds(3, STINT, 20, USE, Set.of(), Set.of()));
        assertEquals(Optional.empty(), t.atBlock(OVER, BlockPos.ZERO, "tin_ore", PickButton.USE), "an empty set clears the owner's kinds");
    }

    @Test
    void aStoppedOrMovedClaimAnswersFromWhereItIsNow() {
        final ClaimTable t = new ClaimTable();
        final BlockPos a = new BlockPos(1, 1, 1);
        final BlockPos b = new BlockPos(2, 2, 2);
        t.put(OVER, new ClaimTable.Entry(7, STINT, 20, USE, new ClaimPlace.Blocks(Set.of(a, b))));
        t.put(OVER, new ClaimTable.Entry(7, STINT, 20, USE, new ClaimPlace.Blocks(Set.of(b))));   // moved: a was mined
        assertEquals(Optional.empty(), t.atBlock(OVER, a, null, PickButton.USE));
        assertTrue(t.atBlock(OVER, b, null, PickButton.USE).isPresent());
        assertEquals(1, t.count(OVER), "a move replaces by id");
        assertTrue(t.remove(OVER, 7));
        assertFalse(t.remove(OVER, 7), "stopped once");
        assertEquals(Optional.empty(), t.atBlock(OVER, b, null, PickButton.USE));
    }

    @Test
    void outranksIsStrict() {
        final ClaimedInput c = new ClaimedInput(STINT, 20, ClaimSource.PLACE);
        assertTrue(c.outranks(10), "a stint's 20 over a spell's 10");
        assertFalse(c.outranks(20), "an equal band does not");
        assertFalse(c.outranks(25));
    }

    @Test
    void placesKeepTheirLimits() {
        assertThrows(IllegalArgumentException.class, () -> new ClaimPlace.Blocks(Set.of()), "no positions");
        final java.util.Set<BlockPos> many = new java.util.HashSet<>();
        for (int i = 0; i <= ClaimPlace.MAX_BLOCKS; i++) many.add(new BlockPos(i, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new ClaimPlace.Blocks(many), "4,097 positions");
        assertThrows(IllegalArgumentException.class, () -> box(0, 0, 0, 63, 71, 63), "64 x 72 x 64 is over a watch's volume");
        box(0, 0, 0, 63, 15, 63);   // 64 x 16 x 64: a watch's own limit
        box(0, 0, 0, 15, 71, 15);   // 16 x 72 x 16: a tall held zone with its air above
        assertThrows(IllegalArgumentException.class, () -> box(-1_500_000_000, 0, 0, 1_500_000_000, 0, 0), "a span past an int's range is no small box");
    }

    @Test
    void placesAndMessagesRoundTrip() {
        final UUID u = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        for (final ClaimPlace place : List.of(new ClaimPlace.Blocks(Set.of(new BlockPos(1, -60, 3), new BlockPos(-4, 300, 9))), box(-3, -64, 2, 20, 10, 20),
                new ClaimPlace.OfEntity(u))) {
            final ByteBuf b = Unpooled.buffer();
            ClaimPlace.STREAM_CODEC.encode(b, place);
            assertEquals(place, ClaimPlace.STREAM_CODEC.decode(b));
            assertEquals(0, b.readableBytes(), "read to the end");
        }
        final ClaimPayloads.Changes c = new ClaimPayloads.Changes(ResourceLocation.withDefaultNamespace("overworld"), false,
                List.of(new ClaimTable.Entry(9, STINT, 20, BOTH, new ClaimPlace.OfEntity(u))), List.of(3L, 4L));
        final ByteBuf b = Unpooled.buffer();
        ClaimPayloads.Changes.STREAM_CODEC.encode(b, c);
        assertEquals(c, ClaimPayloads.Changes.STREAM_CODEC.decode(b));
        final ClaimPayloads.Kinds k = new ClaimPayloads.Kinds(List.of(new ClaimPayloads.KindWire(5, STINT, 20, USE,
                List.of(ResourceLocation.withDefaultNamespace("iron_ore")), List.of())));
        final ByteBuf kb = Unpooled.buffer();
        ClaimPayloads.Kinds.STREAM_CODEC.encode(kb, k);
        assertEquals(k, ClaimPayloads.Kinds.STREAM_CODEC.decode(kb));
    }

    @Test
    void anUnknownPlaceTypeIsRefused() {
        final ByteBuf b = Unpooled.buffer();
        b.writeByte(9);
        assertThrows(IllegalArgumentException.class, () -> ClaimPlace.STREAM_CODEC.decode(b));
    }
}
