package dev.acemagex.helve.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.Place;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/** The rules that need the game's own classes: what counts as a swap in a hand, and where nobody may work a part. */
class HandsAndLandTest {

    @BeforeAll
    static void theGamesItems() {
        // The game's own classes ask NeoForge for the mods found at launch; here there are none.
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // ---- what is in a hand

    private static ItemStack bow(final int damage) {
        final ItemStack bow = new ItemStack(Items.BOW);
        bow.setDamageValue(damage);
        return bow;
    }

    @Test
    void anotherOfTheSameKindIsASwap() {
        final Held held = Held.of(bow(3));
        assertFalse(held.still(bow(7)));
        assertFalse(held.still(new ItemStack(Items.STICK)));
        assertFalse(held.still(ItemStack.EMPTY));
    }

    @Test
    void whatHappensToTheThingInTheHandIsNone() {
        final ItemStack bow = bow(3);
        final Held held = Held.of(bow);
        bow.setDamageValue(4);
        assertTrue(held.still(bow), "worn by the work");
        assertTrue(held.still(bow.copy()), "its exact like");
        assertTrue(Held.of(ItemStack.EMPTY).still(ItemStack.EMPTY), "an empty hand");
    }

    @Test
    void aThingUsedUpIsNoLongerHeld() {
        final ItemStack sticks = new ItemStack(Items.STICK, 2);
        final Held held = Held.of(sticks);
        sticks.shrink(1);
        assertTrue(held.still(sticks));
        sticks.shrink(1);
        assertFalse(held.still(sticks));
    }

    // ---- protected land

    /** Made without its constructor: it answers what is written here, and nothing else of a level is there. */
    private static final class Land extends ServerLevel {
        private boolean open;

        private Land() {
            super(null, null, null, null, null, null, null, false, 0, List.of(), false, null);
        }

        @Override
        public boolean mayInteract(final Player player, final BlockPos pos) {
            return open;
        }
    }

    /** Made so too. */
    private static final class Somebody extends ServerPlayer {
        private List<Component> told;

        private Somebody() {
            super(null, null, null, null);
        }

        @Override
        public void displayClientMessage(final Component words, final boolean bar) {
            told.add(words);
        }
    }

    private static <T> T allocate(final Class<T> kind) {
        try {
            final Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return kind.cast(((Unsafe) f.get(null)).allocateInstance(kind));
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private final Land land = allocate(Land.class);
    private final Somebody player = allocate(Somebody.class);

    /** Another mod's surface that asks for nothing itself. */
    private SurfaceService.Surface surface(final Places takes) {
        return surface(takes, false);
    }

    private SurfaceService.Surface surface(final Places takes, final boolean atOnce) {
        final SurfaceId id = new SurfaceId(ResourceLocation.parse("other:bench"), BlockPos.ZERO);
        SurfaceService.INSTANCE.put(land, id, Vec3.ZERO, List.of(Part.at("tool", Vec3.ZERO, 1, 1)), new SurfaceOwner() {
            @Override
            public Look look(final ServerPlayer p, final String part) {
                return Look.NOTHING;
            }

            @Override
            public boolean speaksAtOnce() {
                return atOnce;
            }

            @Override
            public void used(final Use use) {
            }

            @Override
            public Places places(final ServerPlayer p, final ItemStack thing) {
                return takes;
            }
        });
        return SurfaceService.INSTANCE.find(land, id);
    }

    @Test
    void aClientIsToldWhichSurfacesSpeakAtALook() {
        assertFalse(surface(Places.NONE).shown().speaks());
        assertTrue(surface(Places.NONE, true).shown().speaks());
    }

    @Test
    void noPartIsWorkedOnProtectedLand() {
        player.told = new ArrayList<>();
        final SurfaceService.Surface bench = surface(Places.NONE);
        final Use use = new Use(player, bench.id(), "tool", Use.Phase.PRESS);
        assertTrue(SurfaceService.INSTANCE.refused(bench, use));
        assertEquals(List.of(SurfaceService.PROTECTED), player.told);
        land.open = true;
        assertFalse(SurfaceService.INSTANCE.refused(bench, use));
        assertEquals(1, player.told.size());
    }

    @Test
    void nothingIsSentToProtectedLand() {
        final Sending sending = new Sending(SurfaceService.INSTANCE);
        final Places here = Places.of(List.of(Place.empty("tool", Component.literal("bench"), Component.empty())));
        assertEquals(Places.none(SurfaceService.PROTECTED), sending.places(player, surface(here), bow(0)));
        assertEquals(Places.NONE, sending.places(player, surface(Places.NONE), bow(0)), "what never takes it says nothing of the land");
        land.open = true;
        assertEquals(here, sending.places(player, surface(here), bow(0)));
    }
}
