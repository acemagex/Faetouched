package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.CueColour;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.FaceOutline;
import dev.acemagex.heddle.api.client.FaceOutlineHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.OutlineWidth;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.step.Reveal;
import dev.acemagex.stint.step.Shell;
import dev.acemagex.stint.step.VeinFaces;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * How a vein in play is shown on this client: for each record whose summary carries a look and is not released, its open
 * faces ({@link Reveal#faces}), worked out again each client tick from the level so a face opened by digging shows
 * within a tick. A tint (0.5.0, B-171; docs/api-sketch-0.5.md, section 3) is one of Heddle's block cues on each member,
 * depth tested, lifted under every decal. An outline (0.8.0, the author's answer 109; docs/api-sketch-0.8.md, section 8)
 * is one of Heddle's face outlines round all of them, seen through blocks. What Heddle cleared (a respawn) is shown
 * again; everything goes when the record is released or forgotten. Client thread only. Internal.
 */
public final class RevealClient {

    public static final RevealClient INSTANCE = new RevealClient();

    private final Map<String, Tinted> tinted = new HashMap<>();

    private RevealClient() {
    }

    /** A summary arrived: show the record by its look, or stop (no look, or released). */
    void put(final ClientRecord r, final java.util.Optional<Reveal.Look> reveal) {
        final java.util.Optional<Reveal.Look> look = Reveal.look(reveal, r.released());
        final String key = r.identity().asKey();
        final Tinted old = tinted.get(key);
        if (look.isEmpty()) {
            if (old != null) remove(r.identity());
            return;
        }
        if (old != null && old.look.equals(look.get()) && old.members.equals(r.members())) return;
        final Tinted next = new Tinted(r.members(), look.get());
        // 0.11.0: fewer members under the same outline (a finish taking them) keep its handle, so it does not blink at each
        if (old != null && old.outline != null && old.look.equals(look.get())) {
            next.outline = old.outline;
            old.outline = null;
        }
        if (old != null) old.removeAll();
        tinted.put(key, next);
    }

    /** The record was forgotten: its tint goes. */
    void remove(final TargetIdentity identity) {
        final Tinted t = tinted.remove(identity.asKey());
        if (t != null) t.removeAll();
    }

    /** Leaving a world: every tint goes (Heddle clears the cues themselves). */
    void clear() {
        for (final Tinted t : tinted.values()) t.removeAll();
        tinted.clear();
    }

    /** Each client tick: every shown member's open faces now. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || tinted.isEmpty()) return;
        // a beat running on this client (its timed input, the holder's only): its cue on the looked-at face is left clear
        final String beating = HeddleClientApi.timedInput().filter(i -> !i.paused() && i.kind().equals(dev.acemagex.stint.step.BeatStep.KIND))
                .map(dev.acemagex.heddle.api.client.ClientTimedInput::ownerKey).orElse(null);
        for (final Map.Entry<String, Tinted> te : tinted.entrySet()) {
            final Tinted t = te.getValue();
            Map<BlockPos, Set<Direction>> faces = Reveal.faces(t.members, t.shell, VeinFaces.full(mc.level));
            if (t.look.style() == Reveal.Style.OUTLINE) {
                outline(t, faces);
                continue;
            }
            if (te.getKey().equals(beating) && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                faces = Reveal.without(faces, b.getBlockPos(), b.getDirection());
            }
            for (final Map.Entry<BlockPos, Set<Direction>> e : faces.entrySet()) {
                final CueHandle h = t.cues.get(e.getKey());
                if (h != null && h.shown()) {
                    h.move(e.getKey(), new CueFaces.Fixed(e.getValue()));
                } else {
                    t.cues.put(e.getKey(), HeddleClientApi.cues().show(new BlockCue(e.getKey(), new CueFaces.Fixed(e.getValue()), CueColour.fixed(t.look.colour()))));
                }
            }
        }
    }

    /** The outline round the open faces, its set replaced when one opens or closes. */
    private static void outline(final Tinted t, final Map<BlockPos, Set<Direction>> open) {
        final Set<BlockFace> faces = new java.util.HashSet<>();
        open.forEach((pos, dirs) -> dirs.forEach(d -> faces.add(new BlockFace(pos, d))));
        if (t.outline != null && t.outline.shown()) {
            if (!t.outline.outline().faces().equals(faces)) t.outline.faces(faces);
            return;
        }
        if (faces.isEmpty()) return;
        t.outline = HeddleClientApi.outlines().showFaces(new FaceOutline(faces, t.look.line(), OutlineWidth.valueOf(t.look.width().name()), true,
                t.look.flatJoins(), FaceOutline.Edges.valueOf(t.look.edges().name())));
    }

    /** One record as shown: its members, its look, a cue for each member (a tint) or one outline. */
    private static final class Tinted {
        final List<BlockPos> members;
        final Reveal.Look look;
        /** Kept, for it changes only with the members, and the open faces are asked for each tick. */
        final Shell shell;
        final Map<BlockPos, CueHandle> cues = new LinkedHashMap<>();
        FaceOutlineHandle outline;

        Tinted(final List<BlockPos> members, final Reveal.Look look) {
            this.members = List.copyOf(members);
            this.look = look;
            this.shell = Shell.of(this.members);
        }

        void removeAll() {
            for (final CueHandle h : cues.values()) h.remove();
            cues.clear();
            if (outline != null) outline.remove();
            outline = null;
        }
    }
}
