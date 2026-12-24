package dev.acemagex.stint.client.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.client.CarveClient;
import dev.acemagex.stint.client.OwnView;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/**
 * 0.13.2: Immersive Portals shows another dimension by switching the client's level and drawing it within the same frame, so
 * the frame hooks run once more in a world the player is not in. They must leave what they remember alone there: a held
 * carve that finds nothing under its crosshair forgets the face it has just laid bare and chips it on the next frame
 * (B-204; {@code CarveDragPredictTest} holds that half). The real hooks run here, on a client, a player and two levels made
 * without their constructors; each is run in the player's own level too, so a hook that never runs passes nothing.
 */
class PortalFrameTest {

    private static final Vec3 EYE_BEFORE = new Vec3(7, 7, 7);

    private Object clientBefore;
    private Minecraft mc;
    private ClientLevel own;
    private ClientLevel other;

    @BeforeEach
    void aClientWithTwoLevels() throws Exception {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        clientBefore = get(Minecraft.class, null, "instance");
        mc = make(Minecraft.class);
        own = make(ClientLevel.class);
        other = make(ClientLevel.class);
        final LocalPlayer player = make(LocalPlayer.class);
        set(Entity.class, player, "position", new Vec3(1, 2, 3));
        set(Entity.class, player, "level", own);
        mc.player = player;
        mc.level = own;
        set(Minecraft.class, null, "instance", mc);
        set(CarveClient.class, CarveClient.INSTANCE, "lastEye", EYE_BEFORE);
        set(CarveClient.class, CarveClient.INSTANCE, "lastLook", new Vec3(0, 0, 1));
        set(EditorClient.class, EditorClient.INSTANCE, "pos", BlockPos.ZERO);
        set(EditorClient.class, EditorClient.INSTANCE, "stale", false);
        set(EditorClient.class, EditorClient.INSTANCE, "lastEye", EYE_BEFORE);
    }

    @AfterEach
    void asItWas() throws Exception {
        set(Minecraft.class, null, "instance", clientBefore);
        set(CarveClient.class, CarveClient.INSTANCE, "lastEye", null);
        set(CarveClient.class, CarveClient.INSTANCE, "lastLook", null);
        set(EditorClient.class, EditorClient.INSTANCE, "pos", null);
        set(EditorClient.class, EditorClient.INSTANCE, "stale", true);
        set(EditorClient.class, EditorClient.INSTANCE, "lastEye", Vec3.ZERO);
    }

    @Test
    void theViewIsThePlayersOwnOnlyInTheirLevel() {
        assertTrue(OwnView.drawn());
        mc.level = other;
        assertFalse(OwnView.drawn(), "another dimension through a portal");
        mc.level = own;
        mc.player = null;
        assertFalse(OwnView.drawn(), "nobody to look");
    }

    @Test
    void carvingRemembersNothingFromAnotherDimension() throws Exception {
        mc.level = other;
        CarveClient.INSTANCE.frame(1F);
        assertEquals(EYE_BEFORE, get(CarveClient.class, CarveClient.INSTANCE, "lastEye"));
        mc.level = own;
        CarveClient.INSTANCE.frame(1F);
        assertNotEquals(EYE_BEFORE, get(CarveClient.class, CarveClient.INSTANCE, "lastEye"), "in the player's own level the frame runs");
    }

    @Test
    void theEditorRemembersNothingFromAnotherDimension() throws Exception {
        mc.level = other;
        EditorClient.INSTANCE.frame(1F);
        assertEquals(EYE_BEFORE, get(EditorClient.class, EditorClient.INSTANCE, "lastEye"));
        mc.level = own;
        EditorClient.INSTANCE.frame(1F);
        assertNotEquals(EYE_BEFORE, get(EditorClient.class, EditorClient.INSTANCE, "lastEye"), "in the player's own level the frame runs");
    }

    @Test
    void theEditorsLinesAreNotDrawnInAnotherDimension() throws Exception {
        // an event with a stage and nothing to draw with: whoever goes on to draw stops at the missing pose
        final RenderLevelStageEvent e = make(RenderLevelStageEvent.class);
        set(RenderLevelStageEvent.class, e, "stage", RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS);
        mc.level = other;
        EditorDraw.INSTANCE.lines(e);
        mc.level = own;
        assertThrows(NullPointerException.class, () -> EditorDraw.INSTANCE.lines(e), "in the player's own level they are drawn");
    }

    // ---- objects without their constructors ------------------------------------------------------------------------

    private static final Unsafe UNSAFE = unsafe();

    private static Unsafe unsafe() {
        try {
            final Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Unsafe) f.get(null);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> T make(final Class<T> of) throws InstantiationException {
        return of.cast(UNSAFE.allocateInstance(of));
    }

    private static Field field(final Class<?> in, final String name) throws NoSuchFieldException {
        final Field f = in.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Object get(final Class<?> in, final Object of, final String name) throws ReflectiveOperationException {
        return field(in, name).get(of);
    }

    private static void set(final Class<?> in, final Object of, final String name, final Object to) throws ReflectiveOperationException {
        final Field f = field(in, name);
        // the event's stage is final, and so may a field of the game's be
        if (Modifier.isFinal(f.getModifiers())) UNSAFE.putObject(of, UNSAFE.objectFieldOffset(f), to);
        else f.set(of, to);
    }
}
