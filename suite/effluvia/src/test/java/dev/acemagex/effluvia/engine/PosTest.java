package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class PosTest {

    @Test
    void isLaidOutAsMinecraftLaysOutABlockPos() {
        for (final int x : new int[] {-30_000_000, -1, 0, 7, 30_000_000}) {
            for (final int y : new int[] {-2032, -64, -1, 0, 2031}) {
                for (final int z : new int[] {-30_000_000, -1, 0, 7, 30_000_000}) {
                    final long pos = Pos.of(x, y, z);
                    assertEquals(BlockPos.asLong(x, y, z), pos);
                    assertEquals(x, Pos.x(pos));
                    assertEquals(y, Pos.y(pos));
                    assertEquals(z, Pos.z(pos));
                    assertEquals(ChunkPos.asLong(new BlockPos(x, y, z)), Pos.chunk(pos));
                }
            }
        }
    }
}
