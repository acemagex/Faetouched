package dev.acemagex.qualia.carry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link ClientCarry}'s client carry rules view, with no game or stand-in {@code SyncChannel}. */
class ClientCarryTest {

    /**
     * Proves {@link ClientCarry#clearClient()} drops the cached carry rules and their channel source, both
     * immediately and after the channel empties on leaving a world (B-114, H5).
     */
    @Test
    void clearClientEmptiesTheView() {
        final QualeSet defs = new QualeSet(List.of(
                TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"combine\":\"weighted\"}")));
        final ResourceLocation target = TestQualia.id("pack:refine_ore");
        final DefinitionsValue rules = new DefinitionsValue(List.of(new DefinitionsValue.Entry(
                TestQualia.id("pack:refine"),
                "{\"format\":1,\"target\":\"pack:refine_ore\",\"carry\":[{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}]}")));
        final AtomicReference<Optional<DefinitionsValue>> channel = new AtomicReference<>(Optional.of(rules));
        final ClientCarry carry = new ClientCarry(channel::get, () -> defs);

        assertEquals(1, carry.all().size());
        assertTrue(carry.forTarget(target).isPresent());
        assertEquals(0, carry.refused());
        assertTrue(carry.holdsClient());

        carry.clearClient();
        assertFalse(carry.holdsClient(), "clearClient drops the held rules immediately");

        // Reload while the channel still holds a value, then follow Heddle's two-pass logout (channel emptied, then cleared).
        assertEquals(1, carry.all().size());
        assertTrue(carry.holdsClient());
        channel.set(Optional.empty());
        assertTrue(carry.holdsClient(), "the last world's rules stay held until clearClient runs");
        carry.clearClient();
        assertFalse(carry.holdsClient(), "nothing of the last world is held");
        assertTrue(carry.all().isEmpty());
        assertTrue(carry.forTarget(target).isEmpty());
        assertFalse(carry.holdsClient());
    }
}
