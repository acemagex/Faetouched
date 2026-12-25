package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Drawings stamped on a client ({@code SceneHandle.putDrawing}), one over another of the same key. */
class SceneStampTest {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "stamps");
    private static final TargetIdentity AT = TargetIdentity.of(ID, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")),
            new TargetId.AtBlock(BlockPos.ZERO));

    private final SceneService scenes = new SceneService();
    private SceneService.Shown shown;

    @BeforeEach
    void show() {
        scenes.register(ID, new SceneListener() { });
        shown = (SceneService.Shown) scenes.put(ID, new Scene(AT, List.of(), List.of(), List.of(), Optional.empty()));
    }

    private static List<RibbonPoint> points(final int n) {
        return IntStream.range(0, n).mapToObj(i -> new RibbonPoint(new Anchor.Face(BlockPos.ZERO, Direction.UP, i / 10F, 0.5F))).toList();
    }

    private static Drawing.Ribbon ribbon(final int n) {
        return new Drawing.Ribbon("stroke", points(n), 0.1F, 0xFFFFFFFF, List.of(), Layer.RIBBON);
    }

    /** A ribbon's points as a frame draws them. */
    private List<RibbonPoint> drawn() {
        for (final Drawing d : shown.drawingsNow()) if (d instanceof Drawing.Ribbon r) return shown.state(r).points();
        return List.of();
    }

    @Test
    void aStampOverAnotherIsWhatIsDrawn() {
        shown.putDrawing(ribbon(2));
        assertEquals(points(2), drawn());
        shown.putDrawing(ribbon(5));
        assertEquals(points(5), drawn());
    }

    @Test
    void theSameStampAgainKeepsWhatWasDoneToIt() {   // as a scene put again does
        shown.putDrawing(ribbon(2));
        shown.ribbon("stroke").orElseThrow().append(points(1));
        shown.putDrawing(ribbon(2));
        assertEquals(3, drawn().size());
        assertTrue(shown.ribbon("stroke").isPresent());
    }
}
