package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.record.Rec;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a line shows while a finish runs, and the finish a record keeps (docs/api-sketch-0.11.md, section 4). */
class WebLightTest {

    private static final int GOLD = 0xFFFFE082;

    private static BlockPos at(final int x) {
        return new BlockPos(x, 0, 0);
    }

    /** Along x over the tops of the blocks at height 0, with a bend down the last one's side. */
    private static final List<Vec3> LINE = List.of(new Vec3(0.5, 1, 0.5), new Vec3(3, 1, 0.5), new Vec3(3, 0, 0.5));

    private static void same(final List<double[]> want, final List<double[]> got) {
        assertEquals(want.size(), got.size(), got.stream().map(java.util.Arrays::toString).toList().toString());
        for (int i = 0; i < want.size(); i++) {
            assertEquals(want.get(i)[0], got.get(i)[0], 0.06);
            assertEquals(want.get(i)[1], got.get(i)[1], 0.06);
        }
    }

    @Test
    void aLineIsDrawnWhereItsBlocksStand() {
        same(List.of(new double[] {0, 3.5}), WebLight.standing(LINE, List.of(at(0), at(1), at(2))));
        // the middle block gone: the stretch over it goes, those over its neighbours stay
        same(List.of(new double[] {0, 0.5}, new double[] {1.5, 3.5}), WebLight.standing(LINE, List.of(at(0), at(2))));
        assertTrue(WebLight.standing(LINE, List.of(at(9))).isEmpty());
        assertTrue(WebLight.standing(LINE, List.of()).isEmpty());
    }

    @Test
    void theFrontRunsFromTheStartToTheEndAndStaysThere() {
        assertEquals(0, WebLight.front(8, 100, 40, 99.5));
        assertEquals(0, WebLight.front(8, 100, 40, 100));
        assertEquals(2, WebLight.front(8, 100, 40, 110), 1e-12);
        assertEquals(2.1, WebLight.front(8, 100, 40, 110.5), 1e-12);
        assertEquals(8, WebLight.front(8, 100, 40, 140));
        assertEquals(8, WebLight.front(8, 100, 40, 5000));
        assertEquals(8, WebLight.front(8, 100, 0, 100), "a light of no ticks is all there at once");
    }

    @Test
    void theLightGrowsWithALighterHeadAndOnlyOverStandingBlocks() {
        final List<double[]> whole = List.of(new double[] {0, 3});
        assertTrue(WebLight.lit(whole, 5, 4, false, GOLD).isEmpty(), "it has not reached this path");
        assertEquals(List.of(new WebLight.Stretch(0, 2 - WebLight.HEAD, GOLD), new WebLight.Stretch(2 - WebLight.HEAD, 2, WebLight.lighter(GOLD))),
                WebLight.lit(whole, 5, 7, false, GOLD));
        assertEquals(List.of(new WebLight.Stretch(0, 3, GOLD)), WebLight.lit(whole, 5, 8, true, GOLD), "run out, it is one colour");
        assertEquals(List.of(new WebLight.Stretch(0, 1, GOLD), new WebLight.Stretch(2, 3, GOLD)),
                WebLight.lit(List.of(new double[] {0, 1}, new double[] {2, 3}), 0, 9, true, GOLD));
        assertEquals(0x80FFFFFF, WebLight.lighter(0x80FFFFFF));
        assertEquals(0x807F7F7F, WebLight.lighter(0x80000000));
    }

    @Test
    void aStandingStretchKeepsItsCutAndUncutColours() {
        final Tracing.Layout layout = Tracing.layout(List.of(List.of(new Vec3(0, 1, 0), new Vec3(4, 1, 0))), 0.5);
        final BitSet cut = new BitSet();
        cut.set(2, 6);
        assertEquals(List.of(new WebLight.Stretch(0.5, 1, 1), new WebLight.Stretch(1, 3, 2), new WebLight.Stretch(3, 4, 1)),
                WebLight.cut(List.of(new double[] {0.5, 4}), layout, cut, 0, 2, 1));
        assertEquals(List.of(new WebLight.Stretch(1.5, 2, 2)), WebLight.cut(List.of(new double[] {1.5, 2}), layout, cut, 0, 2, 1));
    }

    private static Rec rec() {
        final List<BlockPos> members = List.of(at(0), at(1), at(2), at(3));
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld")),
                new TargetId.AtBlock(at(0)));
        final Rec r = new Rec(new Target(id, members, new CompoundTag()), ResourceLocation.parse("mypack:vein"), 100);
        r.sequence = ResourceLocation.parse("mypack:seq");
        return r;
    }

    @Test
    void aFinishsMembersAreWhatItHasLeftAndTheTargetStaysWhole() {
        final Rec r = rec();
        assertEquals(4, r.liveMembers().size());
        r.finish = new Rec.Finish();
        r.finish.left.addAll(List.of(at(3), at(1)));
        r.finish.refused.add(at(2));
        assertEquals(List.of(at(1), at(2), at(3)), r.liveMembers(), "in the target's order, the refused among them");
        assertEquals(4, r.target.members().size());
    }

    @Test
    void aFinishIsReadBackAsItWasAndWaitsToBeTakenUp() {
        final Rec r = rec();
        assertTrue(Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE).finish == null);
        r.finish = new Rec.Finish();
        r.finish.left.addAll(List.of(at(3), at(1)));
        r.finish.refused.add(at(2));
        r.finish.count = 4;
        r.finish.turns = 2;
        r.finish.begun = true;
        r.finish.light = 200;
        r.finish.from = 240;
        r.finish.sounded = true;
        r.finish.paused = false;
        final Rec.Finish f = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE).finish;
        assertEquals(new ArrayList<>(List.of(at(3), at(1))), f.left, "in the order they go");
        assertEquals(List.of(at(2)), f.refused);
        assertEquals(List.of(4, 2, true, 200L, 240L, true, true), List.of(f.count, f.turns, f.begun, f.light, f.from, f.sounded, f.paused));
    }
}
