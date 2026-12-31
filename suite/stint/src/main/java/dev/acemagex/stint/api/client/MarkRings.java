package dev.acemagex.stint.api.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.heddle.api.client.SheetMesh;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * What a smith is shown on a sheet with marks (suite/stint/docs/marks-on-a-sheet.md): the dents, bright rings about the mark that is
 * due, dim ones about the next, one inside the other for each blow it still wants, and an arrow on the near side when the sheet must be turned to reach the due mark. The
 * rings are longer toward the eye, as what counts is ({@link MarkPlan#area}), and laid anew only as the eye goes round the sheet. Keep it with the mesh for as long as the state
 * is the same. Client thread. Implemented by Stint only.
 *
 * <p>Since 0.28.0.
 */
public final class MarkRings {

    /** The pictures, from the block atlas (any texture under {@code textures/block/}): the arrow points to its right. */
    public record Look(ResourceLocation ring, ResourceLocation dent, ResourceLocation arrow) {
        public Look {
            Objects.requireNonNull(ring, "ring");
            Objects.requireNonNull(dent, "dent");
            Objects.requireNonNull(arrow, "arrow");
        }
    }

    /** The outer ring's half size as a share of the reach: its line lies a little inside what still counts. It is the last to go. */
    private static final double RING = 0.85;
    /** How much smaller each ring is than the one about it, as a share of the outer one. */
    private static final double INWARD = 0.26;
    /** The most rings a mark shows: more would run into one another. */
    private static final int MOST = 4;
    /** White-hot metal under a shader pack swallows anything fainter. */
    private static final int DIM = 0x80FFFFFF;
    /** How many places round the sheet the arrow has. */
    private static final int WAYS = 24;
    /** And how many the rings have: they are laid again when the eye has gone 5 degrees round their mark. */
    private static final int RING_WAYS = 72;
    /** For how many ways round it keeps what it laid: sheets with the same marks share one of these, and each is seen from its own side. */
    private static final int KEPT = 8;

    /** What was laid for each way round, the last few. */
    private static final class Laid<T> extends LinkedHashMap<Integer, T> {
        private Laid() {
            super(8, 0.75f, true);
        }

        @Override
        protected boolean removeEldestEntry(final Map.Entry<Integer, T> eldest) {
            return size() > KEPT;
        }
    }

    /** One mark's rings, as they were laid for an eye. */
    private static final class Rings {
        private final OptionalInt mark;
        private final double lift;
        private final Laid<List<SheetMesh.Patch>> laid = new Laid<>();

        private Rings(final OptionalInt mark, final double lift) {
            this.mark = mark;
            this.lift = lift;
        }
    }

    private final MarkPlan plan;
    private final MarkState state;
    private final SheetMesh mesh;
    private final List<SheetMesh.Patch> dents = new ArrayList<>();
    private final Rings due;
    private final Rings next;
    private final Laid<SheetMesh.Patch> arrows = new Laid<>();

    private MarkRings(final MarkPlan plan, final MarkState state, final SheetMesh mesh) {
        this.plan = plan;
        this.state = state;
        this.mesh = mesh;
        for (int k = plan.marks().size(); k < plan.marks().size() + state.dents().size(); k++) if (plan.left(state, k) > 0) dents.add(patch(k, 0.8, 0.0015));
        this.due = new Rings(plan.due(state), 0.003);
        this.next = new Rings(plan.next(state), 0.0025);
    }

    public static MarkRings of(final MarkPlan plan, final MarkState state, final SheetMesh mesh) {
        return new MarkRings(plan, state, mesh);
    }

    /** One ring for each blow the mark still wants, for an eye in the sheet's own frame. */
    private List<SheetMesh.Patch> rings(final Rings of, final Vec3 eye) {
        if (of.mark.isEmpty()) return List.of();
        final MarkPlan.Area area = plan.area(state, of.mark.getAsInt(), eye);
        final int way = Math.floorMod((int) Math.round(Math.atan2(area.along().z, area.along().x) / (2 * Math.PI) * RING_WAYS), RING_WAYS);
        final int now = way * 100 + (int) Math.round(area.longer() * 10);
        return of.laid.computeIfAbsent(now, n -> lay(of, area));
    }

    private List<SheetMesh.Patch> lay(final Rings of, final MarkPlan.Area area) {
        final double share = onSheet(area);
        final List<SheetMesh.Patch> out = new ArrayList<>();
        final int shown = Math.min(MOST, plan.left(state, of.mark.getAsInt()));
        for (int k = 0; k < shown; k++) {
            final double size = RING * (1 - k * INWARD);
            out.add(mesh.patch(area.middle().x, area.middle().z, area.across().scale(size), area.along().scale(size * share), of.lift));
        }
        return out;
    }

    /** The due mark's rings for an eye: the same ones again for as long as they are kept. */
    List<SheetMesh.Patch> dueRings(final Vec3 eye) {
        return rings(due, eye);
    }

    /** How much of its length the outer ring can have before an end of it hangs over the edge; never less than makes it round. */
    private double onSheet(final MarkPlan.Area area) {
        final double least = 1 / area.longer();
        for (double share = 1; share > least; share -= 0.1) if (whole(area, RING * share)) return share;
        return least;
    }

    /** Whether the metal reaches under all of a ring: a patch leaves out each of its squares that hangs over, and these are the ring's outermost corners. */
    private boolean whole(final MarkPlan.Area area, final double length) {
        for (final int end : new int[] {-1, 1}) {
            for (final int side : new int[] {-1, 1}) {
                final Vec3 at = area.middle().add(area.along().scale(end * length)).add(area.across().scale(side * RING * 2 / 3));
                if (mesh.sheet().at(at.x, at.z).isEmpty()) return false;
            }
        }
        return true;
    }

    private SheetMesh.Patch patch(final int mark, final double size, final double lift) {
        final Vec3 at = plan.place(state, mark);
        return mesh.patch(at.x, at.z, plan.reach() * size, 0, lift);
    }

    /** The dents alone, wherever the sheet is drawn: they are part of the metal. */
    public void drawDents(final PoseStack.Pose pose, final MultiBufferSource buffers, final Look look, final int light) {
        if (dents.isEmpty()) return;
        final VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
        final TextureAtlasSprite picture = sprite(look.dent());
        for (final SheetMesh.Patch d : dents) d.draw(pose, out, picture, 0xFFFFFFFF, light);
    }

    /**
     * The rings and the arrow, for one who can strike the sheet now.
     *
     * @param eye   the smith's eye in the sheet's own frame, turned as the sheet is
     * @param ticks the time, for the due ring's slow beat
     */
    public void draw(final PoseStack.Pose pose, final MultiBufferSource buffers, final Look look, final Vec3 eye, final double ticks) {
        final OptionalInt mark = plan.due(state);
        if (mark.isEmpty()) return;
        final VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
        final TextureAtlasSprite ring = sprite(look.ring());
        for (final SheetMesh.Patch r : rings(next, eye)) r.draw(pose, out, ring, DIM, LightTexture.FULL_BRIGHT);
        final int beat = 0xE0 + (int) (0x1F * Math.sin(ticks / 5));
        for (final SheetMesh.Patch r : rings(due, eye)) r.draw(pose, out, ring, beat << 24 | 0xFFFFFF, LightTexture.FULL_BRIGHT);
        final MarkPlan.Side side = plan.side(mesh.sheet(), state, mark.getAsInt(), eye);
        if (side != MarkPlan.Side.SEEN) arrow(side, eye).draw(pose, out, sprite(look.arrow()), beat << 24 | 0xFFFFFF, LightTexture.FULL_BRIGHT);
    }

    private SheetMesh.Patch arrow(final MarkPlan.Side side, final Vec3 eye) {
        final int way = Math.floorMod((int) Math.round(Math.atan2(eye.z, eye.x) / (2 * Math.PI) * WAYS), WAYS);
        final int at = way * 2 + (side == MarkPlan.Side.TURN_LEFT ? 1 : 0);
        return arrows.computeIfAbsent(at, n -> arrow(side, way));
    }

    private SheetMesh.Patch arrow(final MarkPlan.Side side, final int way) {
        final double a = way * 2 * Math.PI / WAYS;
        final Sheet sheet = mesh.sheet();
        final double x = Math.cos(a) * sheet.bounds().getXsize() * 0.32, z = Math.sin(a) * sheet.bounds().getZsize() * 0.32;
        // the picture's right is the smith's right, or for a turn to the left the other way about
        return mesh.patch(x, z, plan.reach() * 1.1, a - Math.PI / 2 + (side == MarkPlan.Side.TURN_LEFT ? Math.PI : 0), 0.004);
    }

    private static TextureAtlasSprite sprite(final ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
    }
}
