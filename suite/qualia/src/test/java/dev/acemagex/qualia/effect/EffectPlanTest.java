package dev.acemagex.qualia.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.carry.Through;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.junit.jupiter.api.Test;

/** The reconciler's plan as pure functions (suite/qualia/docs/effects-attributes.md), with no game. */
class EffectPlanTest {

    static final ResourceLocation FILE = TestQualia.id("pack:tough");
    static final AttributeModifier.Operation ADD = AttributeModifier.Operation.ADD_VALUE;

    @Test
    void idsByFileEntryCarrierAndSlot() {
        final ResourceLocation id = EffectPlan.modifierId(FILE, 1, "entity");
        assertEquals("qualia:effect/pack/tough/1/entity", id.toString());
        assertTrue(EffectPlan.isOurs(id) && EffectPlan.isEntityModifier(id));
        final ResourceLocation head = EffectPlan.modifierId(FILE, 0, EquipmentSlot.HEAD.getName());
        assertTrue(EffectPlan.isOurs(head) && !EffectPlan.isEntityModifier(head));
        assertFalse(EffectPlan.isOurs(TestQualia.id("other:effect/pack/tough/1/entity")));
        assertFalse(EffectPlan.isOurs(TestQualia.id("qualia:values")));
    }

    @Test
    void theTooltipSkipsQualiasModifiersAtZero() {
        // 0.6.0, section 9: a number entry at 0 skipped; one at 2 kept; another mod's at 0 kept; one id once
        final ResourceLocation zero = EffectPlan.modifierId(FILE, 0, EquipmentSlot.MAINHAND.getName());
        final ResourceLocation two = EffectPlan.modifierId(FILE, 1, EquipmentSlot.MAINHAND.getName());
        final ResourceLocation other = TestQualia.id("othermod:bonus");
        assertEquals(List.of(zero), EffectPlan.tooltipSkips(List.of(new AttributeModifier(zero, 0.0, ADD), new AttributeModifier(two, 2.0, ADD),
                new AttributeModifier(other, 0.0, ADD), new AttributeModifier(zero, 0.0, ADD))));
        assertEquals(List.of(), EffectPlan.tooltipSkips(List.of()));
    }

    @Test
    void oneSlotEachAndAnEquipablesOwn() {
        assertEquals(List.of(EquipmentSlot.MAINHAND), EffectPlan.slots(EquipmentSlotGroup.MAINHAND, null));
        assertEquals(List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND), EffectPlan.slots(EquipmentSlotGroup.HAND, null));
        // vanilla's armor group holds the animal body slot too (EquipmentSlot.isArmor)
        assertEquals(List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.BODY), EffectPlan.slots(EquipmentSlotGroup.ARMOR, null));
        assertEquals(List.of(EquipmentSlot.HEAD), EffectPlan.slots(EquipmentSlotGroup.ARMOR, EquipmentSlot.HEAD), "a helmet under armor: its own slot only");
        assertEquals(List.of(EquipmentSlot.CHEST), EffectPlan.slots(EquipmentSlotGroup.ANY, EquipmentSlot.CHEST), "a chestplate under any: its own slot only");
        assertEquals(List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND), EffectPlan.slots(EquipmentSlotGroup.HAND, EquipmentSlot.HEAD), "hand is not narrowed");
    }

    @Test
    void strayRemovedOtherModsUntouchedUnchangedLeft() {
        final ResourceLocation kept = EffectPlan.modifierId(FILE, 0, "entity");
        final ResourceLocation changed = EffectPlan.modifierId(FILE, 1, "entity");
        final ResourceLocation stray = EffectPlan.modifierId(TestQualia.id("gone:file"), 0, "entity");
        final ResourceLocation added = EffectPlan.modifierId(FILE, 2, "entity");
        // present holds only Qualia's ids: another mod's modifier is never in it, so it is never removed
        final Map<String, Map<ResourceLocation, EffectPlan.Want>> present = Map.of("health", Map.of(kept, new EffectPlan.Want(20, ADD), changed, new EffectPlan.Want(1, ADD), stray, new EffectPlan.Want(5, ADD)));
        final Map<String, Map<ResourceLocation, EffectPlan.Want>> wanted = Map.of("health", Map.of(kept, new EffectPlan.Want(20, ADD), changed, new EffectPlan.Want(2, ADD)),
                "damage", Map.of(added, new EffectPlan.Want(4, ADD)));
        final EffectPlan.ModifierPlan<String> plan = EffectPlan.modifiers(wanted, present);
        assertEquals(List.of(new EffectPlan.Remove<>("health", stray)), plan.removes());
        assertEquals(2, plan.puts().size());
        assertTrue(plan.puts().contains(new EffectPlan.Put<>("health", changed, new EffectPlan.Want(2, ADD))));
        assertTrue(plan.puts().contains(new EffectPlan.Put<>("damage", added, new EffectPlan.Want(4, ADD))));
        assertTrue(plan.touches("health") && plan.touches("damage") && !plan.touches("armor"));
        final EffectPlan.ModifierPlan<String> same = EffectPlan.modifiers(Map.of("health", Map.of(kept, new EffectPlan.Want(20, ADD))), Map.of("health", Map.of(kept, new EffectPlan.Want(20, ADD))));
        assertEquals(0, same.size(), "an unchanged modifier is left alone");
    }

    @Test
    void healthShareAndKeptHealth() {
        assertEquals(40f, EffectPlan.health(20f, 20f, 40f, null), "spawn: 20 of 20 becomes 40 of 40");
        assertEquals(20f, EffectPlan.health(10f, 20f, 40f, null), "mid-fight: 10 of 20 becomes 20 of 40");
        assertEquals(15f, EffectPlan.health(30f, 40f, 20f, null), "lowering: 30 of 40 becomes 15 of 20");
        assertEquals(30f, EffectPlan.health(20f, 20f, 30f, null), "a first join with no pending value: 30 of 30");
        assertEquals(22.5f, EffectPlan.health(15f, 20f, 30f, null), "saved before a file was added: 15 of 20 becomes 22.5 of 30");
        assertEquals(33f, EffectPlan.health(20f, 20f, 40f, 33f), "a load: the kept 33 is put back, not the share");
        assertEquals(40f, EffectPlan.health(20f, 20f, 40f, 55f), "the kept value is held to the new maximum");
        assertTrue(Float.isNaN(EffectPlan.health(20f, 20f, 20f, null)), "no change of maximum: health left");
    }

    @Test
    void entriesAppliesAmountsAndItemNaming() {
        final EffectFile.When atLeast50 = new EffectFile.When("at_least", new com.google.gson.JsonPrimitive(50), v -> v >= 50);
        assertTrue(EffectPlan.applies(java.util.Optional.empty(), true, 0), "an attribute entry with no when always applies");
        assertFalse(EffectPlan.applies(java.util.Optional.empty(), false, 0), "an effect entry with no when needs a stored value");
        assertTrue(EffectPlan.applies(java.util.Optional.of(atLeast50), false, 50));
        assertFalse(EffectPlan.applies(java.util.Optional.of(atLeast50), true, 49));
        final EffectFile f = EffectReaderTest.ok("{" + EffectReaderTest.ITEM_ON + ",\"attributes\":["
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"through\":{\"points\":[[0,0],[100,6]]}},"
                + "{\"attribute\":\"minecraft:generic.attack_damage\",\"operation\":\"add_value\",\"number\":7}]}");
        final EffectFile.AttributeEntry curve = f.attributes().get(0);
        final EffectFile.AttributeEntry formula = f.attributes().get(1);
        assertEquals(6.0, EffectPlan.amount(curve, 100, () -> 99));
        assertEquals(0.0, EffectPlan.amount(curve, 0, () -> 99));
        assertEquals(99.0, EffectPlan.amount(formula, 0, () -> 99));
        assertFalse(EffectPlan.itemNames(curve, 0.0), "a curve's entry at 0 names nothing (it reads only the stack)");
        assertTrue(EffectPlan.itemNames(curve, 6.0));
        assertTrue(EffectPlan.itemNames(formula, 0.0), "a formula's entry is named even at 0, so the stack and not the time decides");
        assertTrue(EffectPlan.computed(formula.number()) && EffectPlan.computed(curve.number()));
        assertFalse(EffectPlan.computed(java.util.Optional.of(EffectReader.NOT_ON_CLIENT)), "a client leaves formulas out in 8a");
        // amplifiers: rounded down, held at 0 to 255
        assertEquals(2, EffectPlan.amplifier(new EffectFile.Amplifier(2, java.util.Optional.empty(), java.util.Optional.empty()), 0, () -> 0));
        assertEquals(3, EffectPlan.amplifier(new EffectFile.Amplifier(0, java.util.Optional.empty(), java.util.Optional.of(EffectReaderTest.SEVEN)), 0, () -> 3.9));
        assertEquals(0, EffectPlan.amplifier(new EffectFile.Amplifier(0, java.util.Optional.empty(), java.util.Optional.of(EffectReaderTest.SEVEN)), 0, () -> -4));
        assertEquals(255, EffectPlan.amplifier(new EffectFile.Amplifier(0, java.util.Optional.empty(), java.util.Optional.of(EffectReaderTest.SEVEN)), 0, () -> 1000));
    }

    @Test
    void whichFilesAChangeReconciles() {
        final EffectFile own = EffectReaderTest.ok("{" + EffectReaderTest.ENTITY_ON + ",\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\"}]}");
        final EffectFile formula = EffectReaderTest.ok("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:zombie\"]},\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"number\":7}]}");
        final EffectFile other = EffectReaderTest.ok("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:zombie\"]},\"attributes\":[{\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\"}]}");
        final ResourceLocation toughness = TestQualia.id("m:toughness");
        final ResourceLocation vigour = TestQualia.id("m:vigour");
        assertTrue(EffectPlan.changeReconciles(List.of(own), toughness), "its own quale");
        assertFalse(EffectPlan.changeReconciles(List.of(own, other), vigour), "no file reads vigour");
        assertTrue(EffectPlan.changeReconciles(List.of(other, formula), vigour), "a file with a formula, whichever quale changed");
    }

    static CompoundTag effect(final int amplifier, final int duration, final CompoundTag hidden) {
        final CompoundTag t = new CompoundTag();
        if (amplifier != 0) t.putByte("amplifier", (byte) amplifier); // the codec leaves 0 out
        t.putInt("duration", duration);
        if (hidden != null) t.put("hidden_effect", hidden);
        return t;
    }

    @Test
    void theChainReadsTheSavedForm() {
        final CompoundTag top = effect(1, 40, effect(0, -1, null));
        top.putString("id", "minecraft:regeneration");
        assertEquals(List.of(new EffectPlan.Present(1, 40), new EffectPlan.Present(0, -1)), EffectPlan.chain(top));
        assertEquals(List.of(), EffectPlan.chain(null));
        // an amplifier past 127 is saved as a negative byte (an unsigned byte in a signed tag) and must read back as itself
        assertEquals(List.of(new EffectPlan.Present(200, -1)), EffectPlan.chain(effect(200, -1, null)));
        assertTrue(EffectPlan.chain(effect(255, -1, null)).get(0).isQualias(255));
    }

    @Test
    void effectSteps() {
        final List<EffectPlan.Present> none = List.of();
        final List<EffectPlan.Present> ours0 = List.of(new EffectPlan.Present(0, -1));
        final List<EffectPlan.Present> potionOver = List.of(new EffectPlan.Present(1, 40), new EffectPlan.Present(0, -1));
        final List<EffectPlan.Present> potionOnly = List.of(new EffectPlan.Present(1, 40));
        // applied when wanted and absent
        assertEquals(new EffectPlan.EffectStep(false, true, 0), EffectPlan.effectStep(0, null, none));
        // already there as recorded: nothing
        assertEquals(new EffectPlan.EffectStep(false, false, 0), EffectPlan.effectStep(0, 0, ours0));
        // no longer wanted, on top: removed, record dropped
        assertEquals(new EffectPlan.EffectStep(true, false, null), EffectPlan.effectStep(null, 0, ours0));
        // a different amplifier wanted, on top: removed and applied again
        assertEquals(new EffectPlan.EffectStep(true, true, 2), EffectPlan.effectStep(2, 0, ours0));
        // a potion on top, Qualia's hidden under it: the potion left alone, the record kept
        assertEquals(new EffectPlan.EffectStep(false, false, 0), EffectPlan.effectStep(null, 0, potionOver));
        assertEquals(new EffectPlan.EffectStep(false, false, 0), EffectPlan.effectStep(0, 0, potionOver));
        // gone from the whole chain (a command, milk): the record dropped, applied again when still wanted
        assertEquals(new EffectPlan.EffectStep(false, false, null), EffectPlan.effectStep(null, 0, potionOnly));
        assertEquals(new EffectPlan.EffectStep(false, true, 0), EffectPlan.effectStep(0, 0, none));
        assertNull(EffectPlan.effectStep(null, null, potionOnly).record(), "a potion Qualia never applied is never recorded");
        assertFalse(EffectPlan.effectStep(null, null, potionOnly).changes());
    }

    /**
     * When Qualia's instance is hidden under a timed potion and no longer wanted as it is, the reconcile must run again
     * when the potion ends, since the game posts no event as the hidden instance comes back on top (B-114, Q4).
     */
    @Test
    void aHiddenInstanceNoLongerWantedIsLookedAtAgainWhenThePotionEnds() {
        final List<EffectPlan.Present> potionOver = List.of(new EffectPlan.Present(1, 40), new EffectPlan.Present(0, -1));
        assertEquals(40, EffectPlan.resurfacesIn(null, 0, potionOver), "cleared while hidden: look again in 40 ticks");
        assertEquals(40, EffectPlan.resurfacesIn(2, 0, potionOver), "another amplifier wanted while hidden");
        assertEquals(-1, EffectPlan.resurfacesIn(0, 0, potionOver), "still wanted as it is: nothing to do when it comes back");
        assertEquals(-1, EffectPlan.resurfacesIn(null, 0, List.of(new EffectPlan.Present(0, -1))), "on top: the reconcile handles it now");
        assertEquals(-1, EffectPlan.resurfacesIn(null, null, potionOver), "nothing recorded");
        assertEquals(-1, EffectPlan.resurfacesIn(null, 0, List.of(new EffectPlan.Present(1, -1), new EffectPlan.Present(0, -1))),
                "under another infinite instance: it never comes back by itself");
    }

    /**
     * A joining entity is reconciled only when there is something to do (B-114, Q9): an effect file for its type, an
     * attribute some file named since start (a stale modifier may be on it), or Qualia's effect record or kept health.
     */
    @Test
    void aJoinWithNothingOfQualiasDoesNoReconcile() {
        assertFalse(EffectPlan.joinReconciles(false, false, false, false), "no files, nothing seen, nothing held");
        assertTrue(EffectPlan.joinReconciles(true, false, false, false));
        assertTrue(EffectPlan.joinReconciles(false, true, false, false));
        assertTrue(EffectPlan.joinReconciles(false, false, true, false));
        assertTrue(EffectPlan.joinReconciles(false, false, false, true));
    }

    @Test
    void theHigherAmplifierWins() {
        final EffectFile f = EffectReaderTest.ok("{" + EffectReaderTest.ENTITY_ON + ",\"effects\":[{\"effect\":\"minecraft:regeneration\",\"amplifier\":1,\"icon\":false},{\"effect\":\"minecraft:regeneration\",\"amplifier\":3}]}");
        final EffectPlan.EffectWants w = new EffectPlan.EffectWants();
        w.want(f.effects().get(1), 3);
        w.want(f.effects().get(0), 1);
        assertEquals(Map.of(TestQualia.id("minecraft:regeneration"), 3), w.amplifiers());
        assertTrue(w.entry(TestQualia.id("minecraft:regeneration")).icon(), "the winning entry's flags");
    }

    private static Quantity standInQuantity(final boolean onClient) {
        return new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return 0.0;
            }

            @Override
            public JsonElement source() {
                return new JsonPrimitive(0);
            }

            @Override
            public boolean answersOnClient() {
                return onClient;
            }
        };
    }

    /**
     * Proves the pure item-tooltip modifier decision ({@link EffectPlan#itemModifier}) computes on a client only when
     * the formula answers on a client, leaves server-only formulas off the client while recording the file once, still
     * computes them on the server, and skips {@link EffectReader#NOT_ON_CLIENT} or failing {@code when} without logging
     * (B-114, H8).
     */
    @Test
    void itemModifierDecisionObeysAnswersOnClientAndRecordsServerOnlyOnce() {
        final ResourceLocation attr = TestQualia.id("minecraft:generic.attack_damage");
        final ResourceLocation otherFile = TestQualia.id("pack:other");
        final EffectFile.AttributeEntry clientFormula = new EffectFile.AttributeEntry(0, attr, ADD, Optional.empty(), Optional.of(standInQuantity(true)), Optional.empty());
        final EffectFile.AttributeEntry serverFormula = new EffectFile.AttributeEntry(1, attr, ADD, Optional.empty(), Optional.of(standInQuantity(false)), Optional.empty());
        final EffectFile.AttributeEntry serverFormulaWithWhen = new EffectFile.AttributeEntry(2, attr, ADD, Optional.empty(), Optional.of(standInQuantity(false)),
                Optional.of(new EffectFile.When("at_least", new JsonPrimitive(50), v -> v >= 50)));
        final EffectFile.AttributeEntry notOnClient = new EffectFile.AttributeEntry(3, attr, ADD, Optional.empty(), Optional.of(EffectReader.NOT_ON_CLIENT), Optional.empty());
        final EffectFile.AttributeEntry curve = new EffectFile.AttributeEntry(4, attr, ADD, Optional.of(new Through.Offset(-5.0)), Optional.empty(), Optional.empty());

        final Set<ResourceLocation> logged = new HashSet<>();
        final AtomicInteger calls = new AtomicInteger();

        // Client-safe formula on a client: computes, adds modifier, logs nothing.
        final EffectPlan.ItemModifier ok = EffectPlan.itemModifier(FILE, clientFormula, 10, 10.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(5.5);
        });
        assertEquals(new EffectPlan.ItemModifier(true, 5.5, false), ok);
        assertEquals(1, calls.get());
        assertTrue(logged.isEmpty());

        // Client-safe formula when no level is available yet: skipped without logging.
        final EffectPlan.ItemModifier noLevel = EffectPlan.itemModifier(FILE, clientFormula, 10, 10.0, true, logged, q -> OptionalDouble.empty());
        assertEquals(EffectPlan.ItemModifier.SKIP, noLevel);
        assertTrue(logged.isEmpty());

        // Server-only formula whose when fails: skipped without logging or recording.
        final EffectPlan.ItemModifier gated = EffectPlan.itemModifier(FILE, serverFormulaWithWhen, 20, 20.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(EffectPlan.ItemModifier.SKIP, gated);
        assertEquals(1, calls.get());
        assertTrue(logged.isEmpty());

        // NOT_ON_CLIENT (before a client level exists): skipped without logging as server-only.
        final EffectPlan.ItemModifier unloaded = EffectPlan.itemModifier(FILE, notOnClient, 10, 10.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(EffectPlan.ItemModifier.SKIP, unloaded);
        assertEquals(1, calls.get());
        assertTrue(logged.isEmpty());

        // Server-only formula on a client: no modifier, evaluator never called, recorded and logged once per file.
        final EffectPlan.ItemModifier first = EffectPlan.itemModifier(FILE, serverFormula, 10, 10.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(false, 0.0, true), first);
        assertEquals(1, calls.get(), "evaluator is not called for a server-only formula on a client");
        assertTrue(logged.contains(FILE));

        final EffectPlan.ItemModifier second = EffectPlan.itemModifier(FILE, serverFormula, 10, 10.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(false, 0.0, false), second, "same file logs only once");
        assertEquals(1, calls.get());

        final EffectPlan.ItemModifier another = EffectPlan.itemModifier(otherFile, serverFormula, 10, 10.0, true, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(9.0);
        });
        assertEquals(new EffectPlan.ItemModifier(false, 0.0, true), another, "each distinct file logs once");
        assertEquals(Set.of(FILE, otherFile), logged);

        // Server-only formula on the server: computes and adds the real modifier, touching no client log set.
        logged.clear();
        final EffectPlan.ItemModifier onServer = EffectPlan.itemModifier(FILE, serverFormula, 10, 10.0, false, logged, q -> {
            calls.incrementAndGet();
            return OptionalDouble.of(8.0);
        });
        assertEquals(new EffectPlan.ItemModifier(true, 8.0, false), onServer);
        assertEquals(2, calls.get());
        assertTrue(logged.isEmpty());

        // Curve entry (no formula) on a client: non-zero adds, zero skips, never touches logged set.
        assertEquals(new EffectPlan.ItemModifier(true, 5.0, false),
                EffectPlan.itemModifier(FILE, curve, 10, 10.0, true, logged, q -> OptionalDouble.of(99.0)));
        assertEquals(EffectPlan.ItemModifier.SKIP,
                EffectPlan.itemModifier(FILE, curve, 5, 5.0, true, logged, q -> OptionalDouble.of(99.0)));
        assertTrue(logged.isEmpty());
    }
}
