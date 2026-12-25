package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.SceneListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/** How a held pick ends, tick by tick. The game lifts every key as a screen opens, so a tick sees both at once. */
class PickerHoldTest {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "bow");
    private static final UUID STAND = new UUID(1, 2);

    private final List<PickPhase> heard = new ArrayList<>();
    private final SceneService scenes = new SceneService();
    private final Picker picker = new Picker(scenes, null, null);

    PickerHoldTest() {
        scenes.register(ID, new SceneListener() {
            @Override
            public void picked(final ClientPick pick) {
                heard.add(pick.phase());
            }
        });
    }

    private void press(final PickButton button) {
        press(button, true);
    }

    /** Whether the volume took it. {@code point}: its entity is there to measure the hit from. */
    private boolean press(final PickButton button, final boolean point) {
        final boolean[] took = {false};
        final SceneService.Shown scene = (SceneService.Shown) scenes.put(ID,
                new Scene(TargetIdentity.ofEntity(ID, STAND), List.of(), List.of(), List.of(), Optional.empty()));
        final AnchorFrame.Frame frame = new AnchorFrame.Frame(new Vec3(10, 64, 10), new Quaternionf());
        picker.press(new Picker.Target(scene, "string", PickInput.hold(button), new Anchor.EntityPoint(STAND, 0, Vec3.ZERO, new Vec3(0, 1, 0)),
                frame, 1F, Vec3.ZERO, new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1)), new ShapeHit(new Vec3(0, 1, 1), Direction.SOUTH, 0, 1.0),
                new Vec3(10, 65, 11), new Vec3(0, 0, 1), 2, point ? frame : null, null), button, () -> took[0] = true);
        return took[0];
    }

    @Test
    void aPressWithNoPointToNameStaysTheGames() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            assertFalse(press(button, false), button + ": the server refuses such a press, so the click must not be lost");
            picker.onTick(false, true, true);
            picker.onTick(false, false, false);
            assertEquals(List.of(), heard, button + ": and no stroke has begun");
            assertTrue(press(button, true));
            picker.onTick(false, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.RELEASE), heard, button + ": the next press, on a point, is the volume's");
        }
    }

    @Test
    void aScreenThatOpensCancelsAHeldPickThoughItLiftsTheKeyToo() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            press(button);
            picker.onTick(false, true, true);
            picker.onTick(true, false, false);
            picker.onTick(false, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.CANCEL), heard, button + ": opening the inventory is no release");
        }
    }

    @Test
    void aScreenThatOpensAndClosesBetweenTwoTicksCancels() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            press(button);
            picker.onTick(false, true, true);
            picker.onScreen(true, true);
            picker.onTick(false, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.CANCEL), heard, button + ": the tick after sees no screen, only the lifted key");
        }
    }

    @Test
    void aKeyLetGoJustBeforeAScreenOpensReleases() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            press(button);
            picker.onScreen(button != PickButton.ATTACK, button != PickButton.USE);
            picker.onTick(true, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.RELEASE), heard, button + ": let go in the tick the screen opened in");
        }
    }

    @Test
    void aScreenThatLeavesTheKeyDownCancelsToo() {
        press(PickButton.USE);
        picker.onTick(true, true, true);
        picker.onTick(false, false, false);
        assertEquals(List.of(PickPhase.PRESS, PickPhase.CANCEL), heard);
    }

    @Test
    void aSecondClickBetweenTwoTicksReleasesTheFirstAndIsAPressOfItsOwn() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            assertEquals(Picker.Press.OTHER, picker.event(button), button + ": held since before it came over a volume");
            picker.down(button);
            assertEquals(Picker.Press.NEW, picker.event(button));
            press(button);
            assertEquals(Picker.Press.REPEAT, picker.event(button), button + ": still held, the game says it again");
            assertEquals(List.of(PickPhase.PRESS), heard, button + ": which ends nothing");
            picker.down(button);   // up and down again, and no tick in between
            assertEquals(Picker.Press.NEW, picker.event(button));
            assertEquals(List.of(PickPhase.PRESS, PickPhase.RELEASE), heard, button + ": the first is let go before the second is taken");
            press(button);
            picker.onTick(false, true, true);
            picker.onTick(false, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.RELEASE, PickPhase.PRESS, PickPhase.RELEASE), heard, button.toString());
        }
    }

    @Test
    void aKeyThatComesUpReleases() {
        for (final PickButton button : PickButton.values()) {
            heard.clear();
            press(button);
            picker.onTick(false, true, true);
            picker.onTick(false, button != PickButton.ATTACK, button != PickButton.USE);
            picker.onTick(true, false, false);
            assertEquals(List.of(PickPhase.PRESS, PickPhase.RELEASE), heard, button + ": let go before the screen opened");
        }
    }
}
