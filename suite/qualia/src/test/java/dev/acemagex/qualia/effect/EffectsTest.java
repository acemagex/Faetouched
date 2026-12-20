package dev.acemagex.qualia.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.StackValues;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link Effects}'s client item files view, with no game or stand-in {@code SyncChannel}. */
class EffectsTest {

    /**
     * Proves {@link Effects#clearClient()} drops the cached client item effect files and their channel source, both
     * immediately and after the channel empties on leaving a world (B-114, H5).
     */
    @Test
    void clearClientEmptiesTheClientItemFiles() {
        final Quale edge = TestQualia.quale("m:edge", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}");
        final AtomicReference<Optional<DefinitionsValue>> defsChannel = new AtomicReference<>(
                Optional.of(Definitions.toValue(new QualeSet(List.of(edge)))));
        final Definitions definitions = new Definitions(TestQualia.reader(), defsChannel::get);
        final QualiaCore core = new QualiaCore(TestQualia.shapes(), definitions, new StackValues(() -> null), () -> true);

        final DefinitionsValue itemFiles = new DefinitionsValue(List.of(new DefinitionsValue.Entry(
                TestQualia.id("pack:sword"),
                "{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:iron_sword\"],\"slots\":\"mainhand\"},"
                        + "\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\"}]}")));
        final AtomicReference<Optional<DefinitionsValue>> effectChannel = new AtomicReference<>(Optional.of(itemFiles));
        final Effects effects = new Effects(core, () -> null, () -> null, effectChannel::get,
                (defs, numbers) -> new EffectReader(defs.lookup(), rl -> true, rl -> true, rl -> true, rl -> true,
                        j -> DataResult.error(() -> "particles are not read on a client"), numbers));

        assertEquals(1, effects.clientFiles().loaded().files().size());
        assertTrue(effects.holdsClient());

        effects.clearClient();
        assertFalse(effects.holdsClient(), "clearClient drops the held item files immediately");

        // Reload while the channel still holds a value, then follow Heddle's two-pass logout (channel emptied, then cleared).
        assertEquals(1, effects.clientFiles().loaded().files().size());
        assertTrue(effects.holdsClient());
        effectChannel.set(Optional.empty());
        assertTrue(effects.holdsClient(), "the last world's item files stay held until clearClient runs");
        effects.clearClient();
        assertFalse(effects.holdsClient(), "nothing of the last world is held");
        assertTrue(effects.clientFiles().loaded().files().isEmpty());
        assertFalse(effects.holdsClient());
    }

    /**
     * Proves {@link Effects}'s set of item files already logged as server-only on the client records a file once when
     * its formula does not answer on a client, is emptied by {@link Effects#onClientUpdate()} (channel update) and by
     * {@link Effects#clearClient()} (leaving a world, subscribed via {@code SyncChannel.onClientCleared}), and never
     * blocks client-safe formulas or server-side evaluation (B-114, H8).
     */
    @Test
    void serverOnlyTooltipLogIsEmptiedOnUpdateAndClear() {
        final Quale edge = TestQualia.quale("m:edge", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}");
        final AtomicReference<Optional<DefinitionsValue>> defsChannel = new AtomicReference<>(
                Optional.of(Definitions.toValue(new QualeSet(List.of(edge)))));
        final Definitions definitions = new Definitions(TestQualia.reader(), defsChannel::get);
        final QualiaCore core = new QualiaCore(TestQualia.shapes(), definitions, new StackValues(() -> null), () -> true);
        final Reader heddle = EffectReaderTest.realRuleReader(core);

        final ResourceLocation clientId = TestQualia.id("pack:client_sword");
        final ResourceLocation serverId = TestQualia.id("pack:server_sword");
        final DefinitionsValue itemFiles = new DefinitionsValue(List.of(
                new DefinitionsValue.Entry(clientId,
                        "{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:iron_sword\"],\"slots\":\"mainhand\"},"
                                + "\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                                + "\"number\":{\"type\":\"sum\",\"terms\":[{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},2]}}]}"),
                new DefinitionsValue.Entry(serverId,
                        "{\"format\":1,\"quale\":\"m:edge\",\"on\":{\"items\":[\"minecraft:golden_sword\"],\"slots\":\"mainhand\"},"
                                + "\"attributes\":[{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\","
                                + "\"number\":{\"type\":\"sum\",\"terms\":[{\"type\":\"qualia:quale\",\"quale\":\"m:edge\"},{\"type\":\"pack:server_only\"}]}}]}")));
        final AtomicReference<Optional<DefinitionsValue>> effectChannel = new AtomicReference<>(Optional.of(itemFiles));
        final Effects effects = new Effects(core, () -> null, () -> null, effectChannel::get,
                (defs, numbers) -> new EffectReader(defs.lookup(), rl -> true, rl -> true, rl -> true, rl -> true,
                        j -> DataResult.error(() -> "particles are not read on a client"), heddle::quantity));

        final List<EffectFile> loaded = effects.clientFiles().loaded().files();
        assertEquals(2, loaded.size());
        // EffectFiles.load sorts files by ID: pack:client_sword first, pack:server_sword second.
        final EffectFile clientFile = loaded.get(0);
        final EffectFile serverFile = loaded.get(1);
        assertEquals(clientId, clientFile.id());
        assertEquals(serverId, serverFile.id());

        final AtomicInteger evalCalls = new AtomicInteger();

        // Client-safe formula: computes on client, logs nothing.
        final EffectPlan.ItemModifier clientOk = effects.itemModifier(clientId, clientFile.attributes().get(0), 0, 0.0, true, q -> {
            evalCalls.incrementAndGet();
            return OptionalDouble.of(6.0);
        });
        assertEquals(new EffectPlan.ItemModifier(true, 6.0, false), clientOk);
        assertEquals(1, evalCalls.get());
        assertFalse(effects.loggedServerOnly(clientId));

        // Server-only formula on client: adds no modifier, does not evaluate, logs once.
        final EffectPlan.ItemModifier first = effects.itemModifier(serverId, serverFile.attributes().get(0), 0, 0.0, true, q -> {
            evalCalls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(false, 0.0, true), first);
        assertEquals(1, evalCalls.get(), "server-only formula is not evaluated on a client");
        assertTrue(effects.loggedServerOnly(serverId));

        final EffectPlan.ItemModifier second = effects.itemModifier(serverId, serverFile.attributes().get(0), 0, 0.0, true, q -> {
            evalCalls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(false, 0.0, false), second, "same file logs only once until update or clear");
        assertEquals(1, evalCalls.get());

        // Channel update empties the logged set so a reload can log once again.
        effects.onClientUpdate();
        assertFalse(effects.loggedServerOnly(serverId), "onClientUpdate empties the logged set");
        final EffectPlan.ItemModifier afterUpdate = effects.itemModifier(serverId, serverFile.attributes().get(0), 0, 0.0, true, q -> OptionalDouble.of(9.0));
        assertTrue(afterUpdate.logServerOnly());
        assertTrue(effects.loggedServerOnly(serverId));

        // Channel clear (immediate and after two-pass logout) empties both the cached item files and the logged set.
        effects.clearClient();
        assertFalse(effects.loggedServerOnly(serverId), "clearClient empties the logged set immediately");
        assertFalse(effects.holdsClient());

        assertEquals(2, effects.clientFiles().loaded().files().size());
        assertTrue(effects.itemModifier(serverId, serverFile.attributes().get(0), 0, 0.0, true, q -> OptionalDouble.of(9.0)).logServerOnly());
        assertTrue(effects.loggedServerOnly(serverId));
        effectChannel.set(Optional.empty());
        effects.clearClient();
        assertFalse(effects.loggedServerOnly(serverId), "clearClient empties the logged set on leaving a world");
        assertFalse(effects.holdsClient());

        // Server side still computes the server-only formula and never touches the client logged set.
        final EffectPlan.ItemModifier onServer = effects.itemModifier(serverId, serverFile.attributes().get(0), 0, 0.0, false, q -> {
            evalCalls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(true, 9.0, false), onServer);
        assertEquals(2, evalCalls.get());
        assertFalse(effects.loggedServerOnly(serverId));
    }
}
