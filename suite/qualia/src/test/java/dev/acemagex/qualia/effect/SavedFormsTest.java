package dev.acemagex.qualia.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The saved forms of {@code qualia:effects} and {@code qualia:health} carry a format number (B-114, S1), as
 * {@code qualia:values} does; the bare form 0.5.0 to 0.8.1 saved still loads, and a newer format is refused.
 */
class SavedFormsTest {

    static final ResourceLocation REGEN = ResourceLocation.parse("minecraft:regeneration");

    @Test
    void appliedEffectsAreSavedWithAFormatNumber() {
        final JsonElement saved = AppliedEffects.CODEC.encodeStart(JsonOps.INSTANCE, new AppliedEffects(Map.of(REGEN, 0))).getOrThrow();
        assertEquals("{\"format\":1,\"applied\":{\"minecraft:regeneration\":0}}", saved.toString());
        assertEquals(new AppliedEffects(Map.of(REGEN, 0)), AppliedEffects.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void theBareFormStillLoads() {
        final JsonElement bare = JsonParser.parseString("{\"minecraft:regeneration\":1}");
        assertEquals(new AppliedEffects(Map.of(REGEN, 1)), AppliedEffects.CODEC.parse(JsonOps.INSTANCE, bare).getOrThrow());
    }

    @Test
    void aNewerAppliedFormatIsRefused() {
        final JsonElement newer = JsonParser.parseString("{\"format\":2,\"applied\":{\"minecraft:regeneration\":0}}");
        assertTrue(AppliedEffects.CODEC.parse(JsonOps.INSTANCE, newer).error().isPresent());
        assertTrue(AppliedEffects.CODEC.parse(JsonOps.INSTANCE, newer).resultOrPartial(m -> { }).isEmpty(), "no partial record (minecraft:format) slips through");
    }

    @Test
    void keptHealthIsSavedWithAFormatNumber() {
        final CompoundTag old = new CompoundTag();
        old.putFloat("health", 17.5f);
        final KeptHealth kept = KeptHealth.SERIALIZER.read(null, old, null);
        assertEquals(17.5f, kept.pending(), "the bare form still loads");
        final CompoundTag written = KeptHealth.SERIALIZER.write(kept, null);
        assertEquals(1, written.getInt("format"));
        assertEquals(17.5f, written.getFloat("health"));
        assertEquals(17.5f, KeptHealth.SERIALIZER.read(null, written, null).pending());
    }

    @Test
    void aNewerHealthFormatHoldsNothing() {
        final CompoundTag newer = new CompoundTag();
        newer.putInt("format", 2);
        newer.putFloat("health", 17.5f);
        assertNull(KeptHealth.SERIALIZER.read(null, newer, null).pending(), "a form this Qualia cannot read is left alone; the next save rewrites it");
    }
}
