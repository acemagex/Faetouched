package dev.acemagex.stint.api.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.heddle.api.client.SheetMesh;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.ArrayList;
import java.util.List;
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
 * due, dim ones about the next, one inside the other for each blow it still wants, and an arrow on the near side when the sheet must be turned to reach the due mark. Laid on the
 * sheet once; keep it with the mesh for as long as the state is the same. Client thread. Implemented by Stint only.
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

    private final MarkPlan plan;
    private final MarkState state;
    private final SheetMesh mesh;
    private final List<SheetMesh.Patch> dents = new ArrayList<>();
    private final List<SheetMesh.Patch> due;
    private final List<SheetMesh.Patch> next;
    private SheetMesh.Patch arrow;
    private int arrowAt = -1;

    private MarkRings(final MarkPlan plan, final MarkState state, final SheetMesh mesh) {
        this.plan = plan;
        this.state = state;
        this.mesh = mesh;
        for (int k = plan.marks().size(); k < plan.marks().size() + state.dents().size(); k++) if (plan.left(state, k) > 0) dents.add(patch(k, 0.8, 0.0015));
        this.due = rings(plan.due(state), 0.003);
        this.next = rings(plan.next(state), 0.0025);
    }

    public static MarkRings of(final MarkPlan plan, final MarkState state, final SheetMesh mesh) {
        return new MarkRings(plan, state, mesh);
    }

    /** One ring for each blow the mark still wants. */
    private List<SheetMesh.Patch> rings(final OptionalInt mark, final double lift) {
        final List<SheetMesh.Patch> out = new ArrayList<>();
        if (mark.isEmpty()) return out;
        final int shown = Math.min(MOST, plan.left(state, mark.getAsInt()));
        for (int k = 0; k < shown; k++) out.add(patch(mark.getAsInt(), RING * (1 - k * INWARD), lift));
        return out;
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
        for (final SheetMesh.Patch r : next) r.draw(pose, out, ring, DIM, LightTexture.FULL_BRIGHT);
        final int beat = 0xE0 + (int) (0x1F * Math.sin(ticks / 5));
        for (final SheetMesh.Patch r : due) r.draw(pose, out, ring, beat << 24 | 0xFFFFFF, LightTexture.FULL_BRIGHT);
        final MarkPlan.Side side = plan.side(mesh.sheet(), state, mark.getAsInt(), eye);
        if (side != MarkPlan.Side.SEEN) arrow(side, eye).draw(pose, out, sprite(look.arrow()), beat << 24 | 0xFFFFFF, LightTexture.FULL_BRIGHT);
    }

    private SheetMesh.Patch arrow(final MarkPlan.Side side, final Vec3 eye) {
        final int way = Math.floorMod((int) Math.round(Math.atan2(eye.z, eye.x) / (2 * Math.PI) * WAYS), WAYS);
        final int at = way * 2 + (side == MarkPlan.Side.TURN_LEFT ? 1 : 0);
        if (at == arrowAt) return arrow;
        final double a = way * 2 * Math.PI / WAYS;
        final Sheet sheet = mesh.sheet();
        final double x = Math.cos(a) * sheet.bounds().getXsize() * 0.32, z = Math.sin(a) * sheet.bounds().getZsize() * 0.32;
        arrowAt = at;
        // the picture's right is the smith's right, or for a turn to the left the other way about
        arrow = mesh.patch(x, z, plan.reach() * 1.1, a - Math.PI / 2 + (side == MarkPlan.Side.TURN_LEFT ? Math.PI : 0), 0.004);
        return arrow;
    }

    private static TextureAtlasSprite sprite(final ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
    }
}
