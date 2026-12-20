package dev.acemagex.knack.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackSlots;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The component's saved and network forms, and the definitions channel (KnackSlotsTest and DefinitionsChannelTest of the sketch). */
class SyncAndSlotsTest {

    private static final ResourceLocation SURGE = ResourceLocation.parse("mypack:surge");

    @Test
    void theComponentsSavedForm() {
        final KnackSlots v = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(SURGE, false)).with("side", new KnackSlots.Conferred(SURGE, true));
        final JsonElement saved = KnackSlots.CODEC.encodeStart(JsonOps.INSTANCE, v).getOrThrow();
        assertEquals(TestEnv.json("{ \"format\": 1, \"slots\": { \"active\": { \"knack\": \"mypack:surge\" }, \"side\": { \"knack\": \"mypack:surge\", \"fixed\": true } } }"), saved);
        assertEquals(v, KnackSlots.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        final DataResult<KnackSlots> newer = KnackSlots.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{ \"format\": 2, \"slots\": {} }"));
        assertTrue(newer.error().isPresent() && newer.error().get().message().contains("format 2 is newer than this Knack reads (1)"));
        assertEquals(v.without("side"), KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(SURGE, false)));
        assertTrue(KnackSlots.EMPTY.without("x").isEmpty());
    }

    @Test
    void noValueTheFormsRefuseCanExist() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new KnackSlots(Map.of("Active", new KnackSlots.Conferred(SURGE, false))));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> KnackSlots.EMPTY.with("a".repeat(33), new KnackSlots.Conferred(SURGE, false)));
        final java.util.Map<String, KnackSlots.Conferred> many = new java.util.TreeMap<>();
        for (int i = 0; i < 65; i++) many.put("s" + i, new KnackSlots.Conferred(SURGE, false));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new KnackSlots(many));
        KnackSlots v = KnackSlots.EMPTY;
        for (int i = 0; i < 64; i++) v = v.with("s" + i, new KnackSlots.Conferred(SURGE, false));
        final KnackSlots full = v;
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> full.with("s64", new KnackSlots.Conferred(SURGE, false)));
        assertEquals(64, full.with("s0", new KnackSlots.Conferred(SURGE, true)).slots().size(), "replacing a slot in a full stack is fine");
    }

    @Test
    void theSavedFormRefusesWhatTheNetworkCannotSend() {
        final DataResult<KnackSlots> longKey = KnackSlots.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{ \"format\": 1, \"slots\": { \"" + "a".repeat(33) + "\": { \"knack\": \"mypack:surge\" } } }"));
        assertTrue(longKey.error().isPresent() && longKey.error().get().message().contains("is not 1 to 32 of a-z, 0-9 and _"));
        final StringBuilder many = new StringBuilder("{ \"format\": 1, \"slots\": {");
        for (int i = 0; i < 65; i++) many.append(i == 0 ? "" : ",").append(" \"s").append(i).append("\": { \"knack\": \"mypack:surge\" }");
        final DataResult<KnackSlots> tooMany = KnackSlots.CODEC.parse(JsonOps.INSTANCE, TestEnv.json(many + " } }"));
        assertTrue(tooMany.error().isPresent() && tooMany.error().get().message().contains("65 slots, more than 64"));
    }

    @Test
    void theComponentsNetworkForm() {
        final KnackSlots v = KnackSlots.EMPTY.with("active", new KnackSlots.Conferred(SURGE, true));
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        KnackSlots.STREAM_CODEC.encode(buf, v);
        assertEquals(v, KnackSlots.STREAM_CODEC.decode(buf));
    }

    @Test
    void theChannelLeavesOutServerOnlyParts() {
        final JsonObject source = TestEnv.json("""
                { "format": 1, "behaviour": "knack:test_flat",
                  "cost": [ { "when": "activation", "amount": 3 }, { "when": "block", "amount": { "type": "knack:running" } } ],
                  "on_activate": { "type": "x:y" } }""");
        final JsonObject s = DefinitionsValue.stripped(source);
        assertFalse(s.has("on_activate"));
        assertFalse(s.getAsJsonArray("cost").get(0).getAsJsonObject().has("amount"));
        assertEquals("block", s.getAsJsonArray("cost").get(1).getAsJsonObject().get("when").getAsString());
        assertTrue(source.has("on_activate"), "the source is left as it was");
        // and a client reads it back: the costs stay, with no amount
        final var d = KnackReader.read(SURGE, s, TestEnv.env(LogicalSide.CLIENT)).getOrThrow();
        assertTrue(d.cost(CostWhen.BLOCK).isPresent());
    }

    @Test
    void theChannelsNetworkFormAndSize() {
        final DefinitionsValue v = new DefinitionsValue(1, Map.of(SURGE, "{\"format\":1}"), Map.of(ResourceLocation.parse("mypack:pickaxe"), "{}"));
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        DefinitionsValue.STREAM_CODEC.encode(buf, v);
        final DefinitionsValue back = DefinitionsValue.STREAM_CODEC.decode(buf);
        assertEquals(v, back);
        assertNull(DefinitionsValue.sizeWarning(48 * 1024));
        assertTrue(DefinitionsValue.sizeWarning(48 * 1024 + 1).startsWith("knack definitions are 49 KiB; a Heddle channel should stay under 64 KiB"));
    }
}
