package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/**
 * A client half is told of every step of a record in turn. With two steps of its type, the second, not begun yet, must not
 * take down what the first has just put up: the player would have nothing left to click.
 */
class TwoStepsTest {

    private static ClientStep step(final String id, final Optional<CompoundTag> shown) {
        return new ClientStep(id, ResourceLocation.parse("stint:any"), StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), shown);
    }

    private static void theFirstStaysOpen(final StepClient<?> client) throws ReflectiveOperationException {
        final ClientStep first = step("first", Optional.of(new CompoundTag()));
        final ClientStep second = step("second", Optional.empty());
        final TargetIdentity id = new TargetIdentity(ResourceLocation.parse("heddle:block_blob"), Optional.of(Level.OVERWORLD), new TargetId.AtBlock(BlockPos.ZERO));
        final ClientRecord record = new ClientRecord(id, ResourceLocation.parse("mypack:t"), false, Optional.empty(), List.of(first, second), Map.of(), List.of(), Set.of());

        final Constructor<?> make = Class.forName(client.getClass().getName() + "$Open").getDeclaredConstructor();
        make.setAccessible(true);
        final Object held = make.newInstance();
        final Field step = held.getClass().getDeclaredField("step");
        step.setAccessible(true);
        step.set(held, first);
        final Field map = client.getClass().getDeclaredField("open");
        map.setAccessible(true);
        @SuppressWarnings("unchecked")
        final Map<String, Object> open = (Map<String, Object>) map.get(client);
        open.put(id.asKey(), held);
        try {
            client.shown(new ClientStepQuery(record, second));
            assertEquals(Map.of(id.asKey(), held), open);
        } finally {
            open.clear();
        }
    }

    @Test
    void aSoundStepNotBegunLeavesTheOpenOne() throws ReflectiveOperationException {
        theFirstStaysOpen(SoundClient.INSTANCE);
    }

    @Test
    void aSetOfPropsNotBegunLeavesTheOpenOne() throws ReflectiveOperationException {
        theFirstStaysOpen(SetPropsClient.INSTANCE);
    }
}
