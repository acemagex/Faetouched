package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.BlockFace;
import java.util.Objects;
import java.util.Set;

/**
 * An outline of a set of block faces (B-185, Stint's wireframe on a vein, the author's answer 109 C): lines along the
 * edges of the given faces, each edge drawn once however many of the faces share it, a hair off the faces. With
 * {@code flatJoins} false (the usual look) an edge shared by exactly two faces that face the same way, lying flat in
 * one plane, is left out, so only the set's border and the places its surface turns are drawn: a shape with its
 * corners. With it true every face's border is drawn: the surface as a grid of block squares. One colour ({@code argb},
 * alpha in the top byte) and width; {@code through} asks to be seen through everything, as a {@link BlockOutline}
 * does, and the player's {@code outline_through} may turn it depth tested. Drawn in the see-through pass's first part,
 * before the block outlines (since 0.18.2; after them before), and never over a scene's prop, drawing or body that is in
 * sight, whatever the depth: those are cut out of its lines (a prop with a backing entity is not: its
 * entity is drawn by the game). At most {@link #MAX_FACES} faces.
 *
 * <p>Which of its edges are drawn is {@link #edges} (since 0.17.0, B-196, the author: "It should only be for frontmost
 * faces I think"): the set seen as one solid thing standing alone, rock in front never hiding it while it is seen
 * through. {@link Edges#NEAR} (the default) draws only its frontmost edges, as the x-ray guide's {@code near} does:
 * an edge is drawn where no face of the set lies in front of it on the screen. {@link Edges#FACING} draws every edge of
 * a face turned toward the camera, even one behind a nearer part of the set. {@link Edges#ALL} draws every edge, as
 * 0.15.0 to 0.16.2 did.
 *
 * <p>Since 0.15.0.
 */
public record FaceOutline(Set<BlockFace> faces, int argb, OutlineWidth width, boolean through, boolean flatJoins, Edges edges) {

    /** Faces at most: a vein of 64 members has at most 384 faces; this leaves room for larger shapes. */
    public static final int MAX_FACES = 4096;

    /**
     * Which edges of the set are drawn (since 0.17.0). <b>Not frozen:</b> a switch over it needs a default branch.
     */
    public enum Edges {
        /** Only the frontmost: an edge is drawn where no face of the set lies in front of it (the default). */
        NEAR,
        /** Every edge of a face turned toward the camera, even behind a nearer part of the set. */
        FACING,
        /** Every edge, the far side's through the near side too (0.15.0's look). */
        ALL
    }

    public FaceOutline {
        faces = Set.copyOf(Objects.requireNonNull(faces, "faces"));
        Objects.requireNonNull(width, "width");
        Objects.requireNonNull(edges, "edges");
        if (faces.size() > MAX_FACES) throw new IllegalArgumentException("a face outline holds at most " + MAX_FACES + " faces, not " + faces.size());
    }

    /** 0.15.0's form, drawing only the frontmost edges ({@link Edges#NEAR}) since 0.17.0. */
    public FaceOutline(final Set<BlockFace> faces, final int argb, final OutlineWidth width, final boolean through, final boolean flatJoins) {
        this(faces, argb, width, through, flatJoins, Edges.NEAR);
    }

    /** The same outline with another set of faces. */
    public FaceOutline withFaces(final Set<BlockFace> newFaces) {
        return new FaceOutline(newFaces, argb, width, through, flatJoins, edges);
    }

    /** The same outline drawing other edges (since 0.17.0). */
    public FaceOutline withEdges(final Edges newEdges) {
        return new FaceOutline(faces, argb, width, through, flatJoins, newEdges);
    }
}
