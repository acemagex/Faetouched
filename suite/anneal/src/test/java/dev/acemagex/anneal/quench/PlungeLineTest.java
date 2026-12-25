package dev.acemagex.anneal.quench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.TracePoint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PlungeLineTest {

    private static DataResult<Object> read(final String json) {
        return new PlungeLine().settings(JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void theLineRunsDownAndKnowsItsKeys() {
        assertEquals(new PlungeLine.Settings(0.9, 0.2), read("{}").getOrThrow());
        assertEquals(new PlungeLine.Settings(1, 0.5), read("{\"from\": 1, \"to\": 0.5}").getOrThrow());
        for (final String wrong : new String[] {"{\"from\": 0.1}", "{\"from\": 0.5, \"to\": 0.5}", "{\"from\": 1.1}", "{\"to\": -0.1}", "{\"side\": 1}"}) assertTrue(read(wrong).isError(), wrong);
    }

    @Test
    void itLiesOnTheMiddleOfASide() {
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            final List<TracePoint> line = PlungeLine.down(new BlockPos(10, 64, -3), side, new PlungeLine.Settings(0.9, 0.2));
            final Vec3 top = line.getFirst().at();
            assertEquals(2, line.size());
            assertEquals(new Vec3(10.5 + 0.5 * side.getStepX(), 64.9, -2.5 + 0.5 * side.getStepZ()), top);
            assertEquals(0, line.getLast().at().distanceTo(top.subtract(0, 0.7, 0)), 1e-9, "straight down");
            assertEquals(Vec3.atLowerCornerOf(side.getNormal()), line.getFirst().normal());
        }
    }
}
