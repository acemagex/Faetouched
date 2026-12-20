package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import org.junit.jupiter.api.Test;

/** 0.18.2 (B-207): what is kept of a shape cut out of the face outlines' picture, and which volume a press goes to. */
class CutShapesTest {

    private static CutShapes.Quads quad(final int alpha) {
        final CutShapes.Quads q = new CutShapes.Quads(true);
        for (int i = 0; i < 4; i++) q.addVertex(i, 2, 4).setColor(10, 20, 30, alpha).setUv(0.25F * i, 0.5F).setUv2(1, 1).setNormal(0, 1, 0);
        return q;
    }

    @Test
    void aShapeKeepsItsPlaceTextureAndAlphaPulledAHairToTheCamera() {
        final CutShapes.Quads q = quad(200);
        assertEquals(4, q.alpha.size());
        assertEquals(3 * GuideDraw.VIEW_PULL, q.place.getFloat(9), 0F);
        assertEquals(4 * GuideDraw.VIEW_PULL, q.place.getFloat(11), 0F);
        assertEquals(0.75F, q.uv.getFloat(6), 0F);
        assertEquals(0.5F, q.uv.getFloat(7), 0F);
        assertEquals(200, q.alpha.getInt(3));
    }

    @Test
    void aShapeTooFaintToSeeCutsNothing() {
        assertTrue(quad(255).shows(0));
        assertTrue(quad(CutShapes.FAINTEST).shows(0), "0.1, which the game's shaders draw");
        assertFalse(quad(CutShapes.FAINTEST - 1).shows(0));
        assertFalse(quad(0).shows(0));
    }

    @Test
    void aPressGoesToTheNearestVolumeThatTakesItsButton() {
        final Picker.Nearest<String> n = new Picker.Nearest<>();
        n.offer("web", 3.0, PickInput.hold(PickButton.USE));
        n.offer("spike", 2.5, PickInput.click(PickButton.ATTACK));
        n.offer("far web", 4.0, PickInput.hold(PickButton.USE));
        assertEquals("spike", n.any(), "the hover is the nearest, whatever it takes");
        assertEquals("spike", n.taking(PickButton.ATTACK));
        assertEquals("web", n.taking(PickButton.USE), "the spike does not take use, so the web under it does");
        // a nearer volume that takes both takes both
        n.offer("both", 1.0, PickInput.click(PickButton.ATTACK, PickButton.USE));
        assertEquals("both", n.taking(PickButton.USE));
        assertEquals("both", n.taking(PickButton.ATTACK));
        // none takes it
        final Picker.Nearest<String> only = new Picker.Nearest<>();
        only.offer("spike", 2.5, PickInput.click(PickButton.ATTACK));
        assertNull(only.taking(PickButton.USE), "the game's own right-click then");
        // a tie keeps the first, as before
        only.offer("later", 2.5, PickInput.click(PickButton.ATTACK));
        assertEquals("spike", only.taking(PickButton.ATTACK));
        assertEquals("spike", only.any());
    }
}
