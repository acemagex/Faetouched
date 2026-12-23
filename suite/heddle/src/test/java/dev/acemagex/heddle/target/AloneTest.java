package dev.acemagex.heddle.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.acemagex.heddle.api.BlobFill;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** {@code heddle:block} (0.21.0): the touched block alone, whatever stands beside it. */
class AloneTest {

    private static final BlockPos AT = new BlockPos(3, 64, -9);

    @Test
    void aMemberIsTheWholeTarget() {
        assertEquals(new BlobFill.Result.Complete(List.of(AT)), Kinds.alone("anvil", AT, "anvil"::equals));
    }

    @Test
    void anotherBlockIsNoMemberAndAnUnloadedOneIsUnknown() {
        assertInstanceOf(BlobFill.Result.NotAMember.class, Kinds.alone("dirt", AT, "anvil"::equals));
        assertEquals(new BlobFill.Result.Unloaded(AT), Kinds.alone(null, AT, "anvil"::equals));
    }
}
