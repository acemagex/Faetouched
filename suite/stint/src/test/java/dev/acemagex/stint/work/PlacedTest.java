package dev.acemagex.stint.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.acemagex.stint.work.Placed.Piece;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 0.19.0: what a target's pieces were placed from: which one rules read, and which count as used up. The world half is the row craft-placed. */
class PlacedTest {

    @BeforeAll
    static void theGamesItems() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aTargetWithNoPieceHasNone() {
        assertEquals(Optional.empty(), Placed.NONE.first());
        assertEquals(List.of(), Placed.NONE.spent());
    }

    @Test
    void rulesReadTheFirstPiecesItemWhetherItStandsOrNot() {
        final ItemStack oak = new ItemStack(Items.OAK_LOG);
        final ItemStack birch = new ItemStack(Items.BIRCH_LOG);
        assertSame(oak, new Placed(List.of(new Piece(oak, () -> true), new Piece(birch, () -> true))).first().orElseThrow());
        assertSame(birch, new Placed(List.of(new Piece(birch, () -> false), new Piece(oak, () -> true))).first().orElseThrow());
    }

    @Test
    void anotherLogIsNotLikeTheFirst() {
        final Placed.Like oak = Placed.Like.of(new ItemStack(Items.OAK_LOG));
        assertEquals(oak, Placed.Like.of(new ItemStack(Items.OAK_LOG, 5)), "how many there were says nothing of the log");
        assertNotEquals(oak, Placed.Like.of(new ItemStack(Items.BIRCH_LOG)));
        final ItemStack grained = new ItemStack(Items.OAK_LOG);
        grained.set(DataComponents.DAMAGE, 3);
        final Placed.Like marked = Placed.Like.of(grained);
        assertNotEquals(oak, marked, "a log with values of its own");
        grained.set(DataComponents.DAMAGE, 4);
        assertNotEquals(marked, Placed.Like.of(grained), "what was read stays as it was");
    }

    @Test
    void onlyAPieceThatIsGoneIsUsedUpAndItIsAskedWhenTold() {
        final ItemStack oak = new ItemStack(Items.OAK_LOG);
        final ItemStack birch = new ItemStack(Items.BIRCH_LOG);
        final boolean[] stands = {true};
        final Placed p = new Placed(List.of(new Piece(oak, () -> stands[0]), new Piece(birch, () -> false)));
        assertEquals(List.of(birch), p.spent(), "the oak's piece stands");
        // read before the harvest, told after it
        stands[0] = false;
        assertEquals(List.of(oak, birch), p.spent());
    }
}
