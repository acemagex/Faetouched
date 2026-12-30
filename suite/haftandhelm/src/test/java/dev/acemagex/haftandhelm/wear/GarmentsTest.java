package dev.acemagex.haftandhelm.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableMultimap;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What is taken off a blow, and what a body has of its garments after a reload, with no world. */
class GarmentsTest {

    @BeforeAll
    static void theGamesAttributes() {
        // The game's own classes ask NeoForge for the mods found at launch; here there are none.
        if (LoadingModList.get() == null) LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static double off(final double taken, final double past, final double by) {
        return Garments.off(10, (float) taken, past, by);
    }

    @Test
    void aGapLosesItsGarmentsShareOfTheArmour() {
        assertEquals(4, off(4, 0, 1), 1e-6);
        assertEquals(3, off(4, 0.25, 1), 1e-6);
        assertEquals(0, off(4, 1, 1), 1e-6);
    }

    /** Two garments of 6 on a body that another mod leaves 6 of armour: each is the whole of it. */
    @Test
    void noGapsTogetherAddToABlow() {
        assertEquals(0, off(4, 2, 1), 1e-6);
        assertEquals(5, off(4, 2, 0.5), 1e-6);
        assertEquals(0, off(-4, 2, 1), 1e-6);
    }

    @Test
    void piecesTakeTheirShareOfWhatArmourLeaves() {
        assertEquals(7, off(4, 0, 0.5), 1e-6);
        assertEquals(10, off(4, 0, 0), 1e-6);
    }

    private static boolean landed(final float shield, final float armour) {
        final DamageContainer blow = new DamageContainer(new DamageSource(Holder.direct(new DamageType("cactus", 0))), 4);
        blow.setNewDamage(4 - shield);
        blow.setReduction(DamageContainer.Reduction.ARMOR, armour);
        return Garments.landed(new LivingDamageEvent.Post(null, blow));
    }

    /** What a shield stops never came to the garment; what armour stops did. */
    @Test
    void aBlowLandsUnlessAShieldStopsAllOfIt() {
        assertTrue(landed(0, 1));
        assertTrue(landed(0, 4), "armour stopped it whole");
        assertTrue(landed(3, 1), "a shield stopped some");
        assertFalse(landed(4, 0), "a shield stopped it whole");
    }

    private static final ResourceLocation OURS = ResourceLocation.parse("haftandhelm:pieces/chestplate");
    private static final ResourceLocation OWN = ResourceLocation.parse("minecraft:armor.chestplate");
    private static final ResourceLocation OTHER = ResourceLocation.parse("minecraft:armor.helmet");

    private static AttributeModifier adds(final ResourceLocation name, final double amount) {
        return new AttributeModifier(name, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    @Test
    void afterAReloadABodyHasWhatTheFilesGiveNow() {
        final AttributeMap body = new AttributeMap(AttributeSupplier.builder().add(Attributes.ARMOR).add(Attributes.MOVEMENT_SPEED, 1).add(Attributes.LUCK).build());
        body.addTransientAttributeModifiers(ImmutableMultimap.of(Attributes.MOVEMENT_SPEED, adds(OURS, -0.5), Attributes.ARMOR, adds(OWN, 6), Attributes.ARMOR, adds(OTHER, 2)));

        Bodies.anew(body, ImmutableMultimap.of(Attributes.ARMOR, OWN), ImmutableMultimap.of(Attributes.ARMOR, adds(OWN, 3), Attributes.LUCK, adds(OURS, 1)));
        assertEquals(1, body.getValue(Attributes.MOVEMENT_SPEED), "what no file gives any more is gone");
        assertEquals(5, body.getValue(Attributes.ARMOR), "the coat's own counts once, and the helmet's stays");
        assertEquals(1, body.getValue(Attributes.LUCK));

        Bodies.anew(body, ImmutableMultimap.of(Attributes.ARMOR, OWN), ImmutableMultimap.of());
        assertFalse(body.hasModifier(Attributes.ARMOR, OWN));
        assertTrue(body.hasModifier(Attributes.ARMOR, OTHER));
    }

    /** A coat laid off in the very tick of the reload is in no slot any more, and the game has yet to take off what it gave. */
    @Test
    void whatIsOursGoesFromABodyThatWearsNothingNow() {
        final AttributeMap body = new AttributeMap(AttributeSupplier.builder().add(Attributes.ARMOR).add(Attributes.MOVEMENT_SPEED, 1).build());
        body.addTransientAttributeModifiers(ImmutableMultimap.of(Attributes.MOVEMENT_SPEED, adds(OURS, -0.5), Attributes.ARMOR, adds(OTHER, 2)));
        Bodies.anew(body, ImmutableMultimap.of(), ImmutableMultimap.of());
        assertEquals(1, body.getValue(Attributes.MOVEMENT_SPEED));
        assertEquals(2, body.getValue(Attributes.ARMOR), "another's stays");
    }

    /** A name that a coat's own armour has may be another's on another attribute. */
    @Test
    void aStacksOwnNameIsTakenOffItsOwnAttributeAlone() {
        final AttributeMap body = new AttributeMap(AttributeSupplier.builder().add(Attributes.ARMOR).add(Attributes.LUCK).build());
        body.getInstance(Attributes.LUCK).addPermanentModifier(adds(OWN, 4));
        body.addTransientAttributeModifiers(ImmutableMultimap.of(Attributes.ARMOR, adds(OWN, 6)));
        Bodies.anew(body, ImmutableMultimap.of(Attributes.ARMOR, OWN), ImmutableMultimap.of(Attributes.ARMOR, adds(OWN, 3)));
        assertEquals(3, body.getValue(Attributes.ARMOR));
        assertEquals(4, body.getValue(Attributes.LUCK));
    }
}
