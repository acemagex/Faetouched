package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

/**
 * Something drawn flat on a surface (H6): a decal, a ribbon or a meter, each at anchors, in a fixed depth {@link Layer};
 * since 0.13.0 a body of cells drawn solid, with an inner guide; since 0.25.0 a text; and since 0.35.0 a weave, one small
 * model repeated in rows. Implemented by Heddle only.
 *
 * <p><b>Not frozen:</b> more kinds may join later; a switch over it needs a default branch.
 * Stored with a type tag: {@code { "type": "decal" | "ribbon" | "meter" | "body" | "text" | "weave", "key", ... }}.
 *
 * <p>Since 0.10.0.
 */
public sealed interface Drawing {

    String key();

    Layer layer();

    /**
     * A textured square {@code size} blocks wide, flat across its anchor's normal, turned {@code spin} degrees about it,
     * tinted by {@code argb} (white, {@code 0xFFFFFFFF}, keeps the texture's colours), lit at its place. The texture is a
     * texture path ({@code minecraft:textures/block/destroy_stage_6.png}). In {@link Blend#DARKEN} (since 0.19.0) the surface is
     * multiplied by the texture too: a white pixel darkens by the colour and strength alone, a darker one more (the game's
     * crack textures are made for twice that, so they come out darker than on a block being broken); a pixel under 0.1 alpha changes nothing, and any other counts whole, so its edges are hard.
     */
    record Decal(String key, Anchor at, ResourceLocation texture, float size, float spin, int argb, Layer layer, Blend blend) implements Drawing {
        public Decal {
            Objects.requireNonNull(blend, "blend");
            FormCodecs.checkKey("a decal's", key);
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(layer, "layer");
            if (!(size > 0 && size <= 16)) throw new IllegalArgumentException("a decal's size is above 0 and at most 16, not " + size);
        }

        /** A decal laid over its surface ({@link Blend#TINT}). */
        public Decal(final String key, final Anchor at, final ResourceLocation texture, final float size, final float spin, final int argb, final Layer layer) {
            this(key, at, texture, size, spin, argb, layer, Blend.TINT);
        }
    }

    /**
     * A strip of quads {@code width} blocks wide through its points, lying on the surface each point's anchor names; two
     * consecutive points at one world position on two faces are a corner, where each strip is trimmed (concave) or
     * extended (convex) by its lift ({@link FacePath} makes such lists). {@code marks} are stretches of it drawn on
     * it in their own colour (a notch, a lit notch). {@code blend} (since 0.19.0) is the strip's own; each mark has its own.
     */
    record Ribbon(String key, List<RibbonPoint> points, float width, int argb, List<Mark> marks, Layer layer, Blend blend) implements Drawing {
        public static final int MAX_POINTS = 256;
        public static final int MAX_MARKS = 64;

        public Ribbon {
            FormCodecs.checkKey("a ribbon's", key);
            points = List.copyOf(points);
            marks = List.copyOf(marks);
            Objects.requireNonNull(layer, "layer");
            Objects.requireNonNull(blend, "blend");
            if (points.size() > MAX_POINTS) throw new IllegalArgumentException("a ribbon has at most " + MAX_POINTS + " points, not " + points.size());
            if (marks.size() > MAX_MARKS) throw new IllegalArgumentException("a ribbon has at most " + MAX_MARKS + " marks, not " + marks.size());
            if (!(width > 0 && width <= 2)) throw new IllegalArgumentException("a ribbon's width is above 0 and at most 2, not " + width);
        }

        /** A ribbon laid over its surface ({@link Blend#TINT}). */
        public Ribbon(final String key, final List<RibbonPoint> points, final float width, final int argb, final List<Mark> marks, final Layer layer) {
            this(key, points, width, argb, marks, layer, Blend.TINT);
        }
    }

    /**
     * A stretch of a ribbon, from {@code at} blocks along it, {@code length} blocks long, in its own colour and, since 0.19.0, its own {@link Blend}.
     *
     * <p>{@code grain} (since 0.20.0; 0 to 1, 0 for an even dark), in {@link Blend#DARKEN} alone: how far apart the strengths of the
     * darkening lie from pixel to pixel of the surface, {@code argb}'s in their middle. A plain darkening of 0.4 with a grain of 0.3
     * leaves the surface 45% to 75% of its light. The pattern belongs to the place in the world, so it keeps still as the mark,
     * its ribbon or the viewer moves, and is the same for every player. A texture is made for each colour and grain: do not
     * change either from frame to frame.
     */
    record Mark(float at, float length, int argb, Blend blend, float grain) {
        public Mark {
            Objects.requireNonNull(blend, "blend");
            if (!(grain >= 0 && grain <= 1)) throw new IllegalArgumentException("a mark's grain is 0 to 1, not " + grain);
            if (grain > 0 && blend != Blend.DARKEN) throw new IllegalArgumentException("only a mark that darkens has a grain");
            if (!(at >= 0 && length >= 0)) throw new IllegalArgumentException("a mark starts at 0 or more and is 0 or more long");
        }

        /** A mark laid over its ribbon ({@link Blend#TINT}). */
        public Mark(final float at, final float length, final int argb) {
            this(at, length, argb, Blend.TINT);
        }

        /** A mark of one even colour or dark. */
        public Mark(final float at, final float length, final int argb, final Blend blend) {
            this(at, length, argb, blend, 0);
        }

        public static final Codec<Mark> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("at").forGetter(Mark::at),
                Codec.FLOAT.fieldOf("length").forGetter(Mark::length),
                Codec.INT.fieldOf("argb").forGetter(Mark::argb),
                Blend.CODEC.optionalFieldOf("blend", Blend.TINT).forGetter(Mark::blend),
                Codec.FLOAT.optionalFieldOf("grain", 0F).forGetter(Mark::grain)).apply(i, Mark::new)));
        public static final StreamCodec<ByteBuf, Mark> STREAM_CODEC = StreamCodec.of((b, m) -> {
            b.writeFloat(m.at());
            b.writeFloat(m.length());
            b.writeInt(m.argb());
            Blend.STREAM_CODEC.encode(b, m.blend());
            b.writeFloat(m.grain());
        }, b -> new Mark(b.readFloat(), b.readFloat(), b.readInt(), Blend.STREAM_CODEC.decode(b), b.readFloat()));
    }

    /**
     * A bar {@code width} by {@code height} blocks centred on its anchor, flat across its normal, its long side along
     * {@code along} (a direction in the anchor frame's x and z: on a face, u and v), filled from {@code fill} in
     * {@code front} over {@code back} (the fill drawn one layer up).
     */
    record Meter(String key, Anchor at, float width, float height, Vector2f along, MeterFill fill, int back, int front, Layer layer) implements Drawing {
        public Meter {
            FormCodecs.checkKey("a meter's", key);
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(fill, "fill");
            Objects.requireNonNull(layer, "layer");
            along = new Vector2f(Objects.requireNonNull(along, "along"));
            if (along.lengthSquared() < 1e-6) throw new IllegalArgumentException("a meter's direction is not zero");
            if (!(width > 0 && width <= 16 && height > 0 && height <= 16)) throw new IllegalArgumentException("a meter is above 0 and at most 16 blocks each way");
        }

        @Override
        public Vector2f along() {
            return new Vector2f(along);
        }
    }

    /**
     * A body of cells (since 0.13.0, suite/heddle/docs/scenes-cell-bodies.md): a {@link CellSnapshot} drawn solid at an anchor,
     * posed as a prop is (one cell {@code 1 / resolution} of a model unit; the pose's pivot is in model units, so
     * {@link PropPose#DEFAULT} stands a one-block-wide body's floor centre on the anchor), one quad for each cell face open
     * to the air, textured and lit as wood ({@link BodyLook}); an optional {@code guide} (a fixed mask of the cells' size:
     * the staff) is seen inside it as the player's setting draws it, and drawn in its colour where it is uncovered; with
     * {@code pick}, the body is also a pick volume under its key, its shape the live cells (a client's handle changes them:
     * {@code SceneHandle.body}). A body is not a surface layer: {@link #layer} is fixed. Not stamped by a client
     * ({@code SceneHandle.putDrawing} refuses it): it comes with the scene.
     */
    record Body(String key, Anchor at, PropPose pose, CellSnapshot cells, Optional<CellMask> guide, BodyLook look, Optional<PickInput> pick) implements Drawing {
        public Body {
            FormCodecs.checkKey("a body's", key);
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(pose, "pose");
            Objects.requireNonNull(cells, "cells");
            Objects.requireNonNull(guide, "guide");
            Objects.requireNonNull(look, "look");
            Objects.requireNonNull(pick, "pick");
            if (guide.isPresent() && !guide.get().sameShape(cells.cells())) throw new IllegalArgumentException("a body's guide has its cells' size and resolution");
            // as a pick volume: a pick reports its hit in a face, zone or entity frame, and a free point has none
            if (pick.isPresent() && at instanceof Anchor.Point) throw new IllegalArgumentException("a pickable body sits on a face, zone point or entity point, not a free point");
        }

        /** Fixed: a body is drawn solid in its own space, not as a layer over a surface. */
        @Override
        public Layer layer() {
            return Layer.DECAL;
        }
    }

    /**
     * Words (since 0.25.0). Each of the {@code lines} has its own style and is translated on the client; Heddle breaks one
     * that is too long for {@code width} blocks. A row is {@code row} blocks high.
     *
     * <p>They stand in a space {@code width} wide, the middle of whose top edge sits on the anchor, moved, turned and scaled
     * by the pose (the pose's pivot is not used): in its middle, or from its left edge. More rows reach farther down;
     * {@code Scenes.size} says where the edges are. On a face or at a zone point the words read as a texture there does. At
     * a free point facing up, a turn of {@code (90, yaw, 0)} stands them upright, facing +z at a yaw of 0.
     *
     * <p>{@code argb} colours the words whose style names no colour; its alpha counts for all of them. {@code backing} is a
     * sheet behind the words, a little wider than they are; 0 for none. The game draws nothing whose alpha is under 26, but
     * a sheet that faint still takes its room, so that nothing moves while one fades. Give words in the air a sheet: under a
     * shader pack, thin things vanish there with nothing solid behind them. A text is always fully lit, is seen from its
     * front alone, and lies above every {@link Layer}: {@link #layer} is fixed.
     *
     * <p>Do not change a line after handing it over: put a text with other lines. (A line that was appended to shows as it is
     * now after the next put, and until then perhaps not.)
     */
    record Text(String key, Anchor at, PropPose pose, List<Component> lines, float width, float row, boolean centred, int argb, int backing) implements Drawing {
        public static final int MAX_LINES = 32;
        public static final float MAX_ROW = 4;

        public Text {
            FormCodecs.checkKey("a text's", key);
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(pose, "pose");
            lines = List.copyOf(lines);
            if (lines.isEmpty() || lines.size() > MAX_LINES) throw new IllegalArgumentException("a text has 1 to " + MAX_LINES + " lines, not " + lines.size());
            if (!(width > 0 && width <= 16)) throw new IllegalArgumentException("a text's width is above 0 and at most 16, not " + width);
            if (!(row > 0 && row <= MAX_ROW)) throw new IllegalArgumentException("a text's row is above 0 and at most " + MAX_ROW + " high, not " + row);
        }

        /** White words from the left, on nothing. */
        public static Text of(final String key, final Anchor at, final List<Component> lines, final float width, final float row) {
            return new Text(key, at, PropPose.DEFAULT, lines, width, row, false, 0xFFFFFFFF, 0);
        }

        public Text withPose(final PropPose p) {
            return new Text(key, at, p, lines, width, row, centred, argb, backing);
        }

        public Text withCentred(final boolean c) {
            return new Text(key, at, pose, lines, width, row, c, argb, backing);
        }

        public Text withArgb(final int c) {
            return new Text(key, at, pose, lines, width, row, centred, c, backing);
        }

        public Text withBacking(final int c) {
            return new Text(key, at, pose, lines, width, row, centred, argb, c);
        }

        /** Fixed: a text lies above every layer. */
        @Override
        public Layer layer() {
            return Layer.FILL;
        }
    }

    /**
     * Small models in rows, drawn as one thing (a sheet of mail's rings; since 0.35.0): {@code columns} places a row, each place
     * showing one of {@code models} or nothing. In model units the place of column c in row r is the block-sized square from
     * (c, 0, r), so the whole is {@code columns} by {@link #rows} units and lies flat across its anchor's normal; every second row
     * is shifted by {@code stagger} of a place against the others, half of it each way. The pose is a prop's: its scale is how
     * large one place is in blocks, and {@link #flat} puts the middle on the anchor.
     *
     * <p>The models are files of {@code models/heddle_prop/}, as {@link PropModel.Model} names them. {@code places} holds a
     * model's index for each place, row by row, and {@link #NONE} for an empty one.
     *
     * <p>However many places it has, it is one or two draws. Put it again with other places and only the rows that differ are
     * built anew, so it may change every frame. It sits on a face, a zone point or a free point, not on an entity.
     */
    record Weave(String key, Anchor at, PropPose pose, int columns, float stagger, List<ResourceLocation> models, byte[] places) implements Drawing {
        /** A place with nothing on it. */
        public static final byte NONE = -1;
        public static final int MAX_SIDE = 64;
        public static final int MAX_PLACES = 1024;
        public static final int MAX_MODELS = 8;

        public Weave {
            FormCodecs.checkKey("a weave's", key);
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(pose, "pose");
            models = List.copyOf(models);
            places = places.clone();
            if (at instanceof Anchor.EntityPoint) throw new IllegalArgumentException("a weave sits on a face, zone point or free point, not on an entity");
            if (columns < 1 || columns > MAX_SIDE) throw new IllegalArgumentException("a weave has 1 to " + MAX_SIDE + " columns, not " + columns);
            if (!(stagger >= 0 && stagger <= 1)) throw new IllegalArgumentException("a weave's stagger is 0 to 1, not " + stagger);
            if (models.isEmpty() || models.size() > MAX_MODELS) throw new IllegalArgumentException("a weave has 1 to " + MAX_MODELS + " models, not " + models.size());
            if (places.length == 0 || places.length > MAX_PLACES || places.length % columns != 0 || places.length / columns > MAX_SIDE) {
                throw new IllegalArgumentException("a weave has 1 to " + MAX_SIDE + " whole rows and at most " + MAX_PLACES + " places, not " + places.length + " places in rows of " + columns);
            }
            for (final byte p : places) if (p < NONE || p >= models.size()) throw new IllegalArgumentException("a weave's place names one of its " + models.size() + " models, not " + p);
        }

        /** A weave with its middle on the anchor, each place {@code size} blocks wide. */
        public static Weave flat(final String key, final Anchor at, final int columns, final float size, final float stagger, final List<ResourceLocation> models, final byte[] places) {
            return new Weave(key, at, new PropPose(Vec3.ZERO, new org.joml.Vector3f(), size, new Vec3(columns / 2.0, 0, places.length / columns / 2.0)), columns, stagger, models, places);
        }

        public int rows() {
            return places.length / columns;
        }

        /** The index of the model at a place, or {@link #NONE}. */
        public byte place(final int column, final int row) {
            return places[row * columns + column];
        }

        @Override
        public byte[] places() {
            return places.clone();
        }

        public Weave withPlaces(final byte[] p) {
            return new Weave(key, at, pose, columns, stagger, models, p);
        }

        public Weave withPose(final PropPose p) {
            return new Weave(key, at, p, columns, stagger, models, places);
        }

        /** Whether the two differ in nothing but what their places show. */
        public boolean sameCloth(final Weave o) {
            return columns == o.columns && stagger == o.stagger && places.length == o.places.length && at.equals(o.at) && pose.equals(o.pose) && models.equals(o.models);
        }

        @Override
        public boolean equals(final Object o) {
            return o == this || o instanceof Weave w && key.equals(w.key) && sameCloth(w) && java.util.Arrays.equals(places, w.places);
        }

        @Override
        public int hashCode() {
            return Objects.hash(key, at, pose, columns, stagger, models) * 31 + java.util.Arrays.hashCode(places);
        }

        /** Fixed: a weave is drawn solid in its own space, not as a layer over a surface. */
        @Override
        public Layer layer() {
            return Layer.DECAL;
        }
    }

    /** How full a meter is: a fixed share, or one that moves on the client's game time. Not frozen. */
    sealed interface MeterFill {
        /** The share at a game time (ticks and the partial tick), 0 to 1. */
        float at(double gameTime);

        record Fixed(float value) implements MeterFill {
            public Fixed {
                if (!(value >= 0 && value <= 1)) throw new IllegalArgumentException("a meter's fill is 0 to 1, not " + value);
            }

            @Override
            public float at(final double gameTime) {
                return value;
            }
        }

        /** From {@code from} at the start tick to {@code to} after {@code lengthTicks} (a countdown runs 1 to 0). */
        record Timed(long startTick, int lengthTicks, float from, float to) implements MeterFill {
            public Timed {
                if (lengthTicks <= 0) throw new IllegalArgumentException("a timed fill lasts at least one tick");
                if (!(from >= 0 && from <= 1 && to >= 0 && to <= 1)) throw new IllegalArgumentException("a meter's fill is 0 to 1");
            }

            @Override
            public float at(final double gameTime) {
                final double t = Math.max(0, Math.min(1, (gameTime - startTick) / lengthTicks));
                return (float) (from + (to - from) * t);
            }
        }

        /** Stored as a number (a fixed share) or {@code { "start", "length", "from", "to" }}. */
        Codec<MeterFill> CODEC = Codec.either(Codec.floatRange(0, 1),
                RecordCodecBuilder.<Timed>create(i -> i.group(
                        Codec.LONG.fieldOf("start").forGetter(Timed::startTick),
                        Codec.intRange(1, Integer.MAX_VALUE).fieldOf("length").forGetter(Timed::lengthTicks),
                        Codec.floatRange(0, 1).fieldOf("from").forGetter(Timed::from),
                        Codec.floatRange(0, 1).fieldOf("to").forGetter(Timed::to)).apply(i, Timed::new)))
                .xmap(e -> e.map(v -> (MeterFill) new Fixed(v), t -> (MeterFill) t),
                        f -> f instanceof Fixed x ? com.mojang.datafixers.util.Either.left(x.value()) : com.mojang.datafixers.util.Either.right((Timed) f));

        StreamCodec<ByteBuf, MeterFill> STREAM_CODEC = StreamCodec.of((b, f) -> {
            switch (f) {
                case Fixed x -> {
                    b.writeByte(0);
                    b.writeFloat(x.value());
                }
                case Timed x -> {
                    b.writeByte(1);
                    b.writeLong(x.startTick());
                    b.writeInt(x.lengthTicks());
                    b.writeFloat(x.from());
                    b.writeFloat(x.to());
                }
            }
        }, b -> {
            final int type = b.readByte();
            return switch (type) {
                case 0 -> new Fixed(b.readFloat());
                case 1 -> new Timed(b.readLong(), b.readInt(), b.readFloat(), b.readFloat());
                default -> throw new IllegalArgumentException("a meter fill of unknown type " + type);
            };
        });
    }

    /** The type tag stored for each case. */
    default String type() {
        return switch (this) {
            case Decal d -> "decal";
            case Ribbon r -> "ribbon";
            case Meter m -> "meter";
            case Body x -> "body";
            case Text t -> "text";
            case Weave t -> "weave";
        };
    }

    MapCodec<Decal> DECAL_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Decal::key),
            Anchor.CODEC.fieldOf("at").forGetter(Decal::at),
            ResourceLocation.CODEC.fieldOf("texture").forGetter(Decal::texture),
            Codec.floatRange(Float.MIN_VALUE, 16F).fieldOf("size").forGetter(Decal::size),
            Codec.FLOAT.optionalFieldOf("spin", 0F).forGetter(Decal::spin),
            Codec.INT.optionalFieldOf("argb", 0xFFFFFFFF).forGetter(Decal::argb),
            Layer.CODEC.optionalFieldOf("layer", Layer.DECAL).forGetter(Decal::layer),
            Blend.CODEC.optionalFieldOf("blend", Blend.TINT).forGetter(Decal::blend)).apply(i, Decal::new));
    MapCodec<Ribbon> RIBBON_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Ribbon::key),
            FormCodecs.capped(RibbonPoint.CODEC, Ribbon.MAX_POINTS, "points").fieldOf("points").forGetter(Ribbon::points),
            Codec.floatRange(Float.MIN_VALUE, 2F).fieldOf("width").forGetter(Ribbon::width),
            Codec.INT.fieldOf("argb").forGetter(Ribbon::argb),
            FormCodecs.capped(Mark.CODEC, Ribbon.MAX_MARKS, "marks").optionalFieldOf("marks", List.of()).forGetter(Ribbon::marks),
            Layer.CODEC.optionalFieldOf("layer", Layer.RIBBON).forGetter(Ribbon::layer),
            Blend.CODEC.optionalFieldOf("blend", Blend.TINT).forGetter(Ribbon::blend)).apply(i, Ribbon::new));
    MapCodec<Meter> METER_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Meter::key),
            Anchor.CODEC.fieldOf("at").forGetter(Meter::at),
            Codec.floatRange(Float.MIN_VALUE, 16F).fieldOf("width").forGetter(Meter::width),
            Codec.floatRange(Float.MIN_VALUE, 16F).fieldOf("height").forGetter(Meter::height),
            Codec.FLOAT.listOf().comapFlatMap(l -> l.size() == 2 ? DataResult.success(new Vector2f(l.get(0), l.get(1)))
                    : DataResult.error(() -> "a meter's direction is two numbers"), v -> List.of(v.x, v.y)).optionalFieldOf("along", new Vector2f(1, 0)).forGetter(Meter::along),
            MeterFill.CODEC.fieldOf("fill").forGetter(Meter::fill),
            Codec.INT.optionalFieldOf("back", 0xA0202020).forGetter(Meter::back),
            Codec.INT.optionalFieldOf("front", 0xE040E070).forGetter(Meter::front),
            Layer.CODEC.optionalFieldOf("layer", Layer.METER).forGetter(Meter::layer)).apply(i, Meter::new));
    MapCodec<Body> BODY_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Body::key),
            Anchor.CODEC.fieldOf("at").forGetter(Body::at),
            PropPose.CODEC.optionalFieldOf("pose", PropPose.DEFAULT).forGetter(Body::pose),
            CellSnapshot.CODEC.fieldOf("cells").forGetter(Body::cells),
            CellMask.CODEC.optionalFieldOf("guide").forGetter(Body::guide),
            BodyLook.CODEC.fieldOf("look").forGetter(Body::look),
            PickInput.CODEC.optionalFieldOf("pick").forGetter(Body::pick)).apply(i, Body::new));

    MapCodec<Text> TEXT_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Text::key),
            Anchor.CODEC.fieldOf("at").forGetter(Text::at),
            PropPose.CODEC.optionalFieldOf("pose", PropPose.DEFAULT).forGetter(Text::pose),
            FormCodecs.capped(ComponentSerialization.CODEC, Text.MAX_LINES, "lines").fieldOf("lines").forGetter(Text::lines),
            Codec.floatRange(Float.MIN_VALUE, 16F).fieldOf("width").forGetter(Text::width),
            Codec.floatRange(Float.MIN_VALUE, Text.MAX_ROW).fieldOf("row").forGetter(Text::row),
            Codec.BOOL.optionalFieldOf("centred", false).forGetter(Text::centred),
            Codec.INT.optionalFieldOf("argb", 0xFFFFFFFF).forGetter(Text::argb),
            Codec.INT.optionalFieldOf("backing", 0).forGetter(Text::backing)).apply(i, Text::new));

    MapCodec<Weave> WEAVE_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(Weave::key),
            Anchor.CODEC.fieldOf("at").forGetter(Weave::at),
            PropPose.CODEC.optionalFieldOf("pose", PropPose.DEFAULT).forGetter(Weave::pose),
            Codec.INT.fieldOf("columns").forGetter(Weave::columns),
            Codec.FLOAT.optionalFieldOf("stagger", 0F).forGetter(Weave::stagger),
            FormCodecs.capped(ResourceLocation.CODEC, Weave.MAX_MODELS, "models").fieldOf("models").forGetter(Weave::models),
            FormCodecs.bytes(Weave.MAX_PLACES, "places").fieldOf("places").forGetter(Weave::places)).apply(i, Weave::new));

    /** The stored form, tagged by {@code type}. */
    Codec<Drawing> CODEC = FormCodecs.refusing(Codec.STRING.validate(t -> t.equals("decal") || t.equals("ribbon") || t.equals("meter") || t.equals("body") || t.equals("text") || t.equals("weave")
            ? DataResult.success(t) : DataResult.error(() -> "unknown drawing " + t)).dispatch("type", Drawing::type, t -> switch (t) {
        case "decal" -> DECAL_CODEC;
        case "ribbon" -> RIBBON_CODEC;
        case "body" -> BODY_CODEC;
        case "text" -> TEXT_CODEC;
        case "weave" -> WEAVE_CODEC;
        default -> METER_CODEC;
    }));

    /** The sent form: a type byte (0 decal, 1 ribbon, 2 meter, 3 body since 0.13.0, 4 text since 0.25.0, 5 weave since 0.35.0), then the case. */
    StreamCodec<ByteBuf, Drawing> STREAM_CODEC = StreamCodec.of((b, d) -> {
        switch (d) {
            case Decal x -> {
                b.writeByte(0);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                Anchor.STREAM_CODEC.encode(b, x.at());
                ResourceLocation.STREAM_CODEC.encode(b, x.texture());
                b.writeFloat(x.size());
                b.writeFloat(x.spin());
                b.writeInt(x.argb());
                Layer.STREAM_CODEC.encode(b, x.layer());
                Blend.STREAM_CODEC.encode(b, x.blend());
            }
            case Ribbon x -> {
                b.writeByte(1);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                FormCodecs.cappedList(RibbonPoint.STREAM_CODEC, Ribbon.MAX_POINTS, "ribbon points").encode(b, x.points());
                b.writeFloat(x.width());
                b.writeInt(x.argb());
                FormCodecs.cappedList(Mark.STREAM_CODEC, Ribbon.MAX_MARKS, "marks").encode(b, x.marks());
                Layer.STREAM_CODEC.encode(b, x.layer());
                Blend.STREAM_CODEC.encode(b, x.blend());
            }
            case Meter x -> {
                b.writeByte(2);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                Anchor.STREAM_CODEC.encode(b, x.at());
                b.writeFloat(x.width());
                b.writeFloat(x.height());
                b.writeFloat(x.along().x);
                b.writeFloat(x.along().y);
                MeterFill.STREAM_CODEC.encode(b, x.fill());
                b.writeInt(x.back());
                b.writeInt(x.front());
                Layer.STREAM_CODEC.encode(b, x.layer());
            }
            case Body x -> {
                b.writeByte(3);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                Anchor.STREAM_CODEC.encode(b, x.at());
                PropPose.STREAM_CODEC.encode(b, x.pose());
                CellSnapshot.STREAM_CODEC.encode(b, x.cells());
                b.writeBoolean(x.guide().isPresent());
                x.guide().ifPresent(g -> CellMask.STREAM_CODEC.encode(b, g));
                BodyLook.STREAM_CODEC.encode(b, x.look());
                b.writeBoolean(x.pick().isPresent());
                x.pick().ifPresent(p -> PickInput.STREAM_CODEC.encode(b, p));
            }
            case Text x -> {
                b.writeByte(4);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                Anchor.STREAM_CODEC.encode(b, x.at());
                PropPose.STREAM_CODEC.encode(b, x.pose());
                FormCodecs.cappedList(FormCodecs.WORDS, Text.MAX_LINES, "lines").encode(b, x.lines());
                b.writeFloat(x.width());
                b.writeFloat(x.row());
                b.writeBoolean(x.centred());
                b.writeInt(x.argb());
                b.writeInt(x.backing());
            }
            case Weave x -> {
                b.writeByte(5);
                FormCodecs.KEY_STREAM.encode(b, x.key());
                Anchor.STREAM_CODEC.encode(b, x.at());
                PropPose.STREAM_CODEC.encode(b, x.pose());
                b.writeByte(x.columns());
                b.writeFloat(x.stagger());
                FormCodecs.cappedList(ResourceLocation.STREAM_CODEC, Weave.MAX_MODELS, "models").encode(b, x.models());
                net.minecraft.network.codec.ByteBufCodecs.byteArray(Weave.MAX_PLACES).encode(b, x.places());
            }
        }
    }, b -> {
        final int type = b.readByte();
        return switch (type) {
            case 0 -> new Decal(FormCodecs.KEY_STREAM.decode(b), Anchor.STREAM_CODEC.decode(b), ResourceLocation.STREAM_CODEC.decode(b), b.readFloat(),
                    b.readFloat(), b.readInt(), Layer.STREAM_CODEC.decode(b), Blend.STREAM_CODEC.decode(b));
            case 1 -> new Ribbon(FormCodecs.KEY_STREAM.decode(b), FormCodecs.cappedList(RibbonPoint.STREAM_CODEC, Ribbon.MAX_POINTS, "ribbon points").decode(b),
                    b.readFloat(), b.readInt(), FormCodecs.cappedList(Mark.STREAM_CODEC, Ribbon.MAX_MARKS, "marks").decode(b), Layer.STREAM_CODEC.decode(b),
                    Blend.STREAM_CODEC.decode(b));
            case 2 -> new Meter(FormCodecs.KEY_STREAM.decode(b), Anchor.STREAM_CODEC.decode(b), b.readFloat(), b.readFloat(), new Vector2f(b.readFloat(), b.readFloat()),
                    MeterFill.STREAM_CODEC.decode(b), b.readInt(), b.readInt(), Layer.STREAM_CODEC.decode(b));
            case 3 -> {
                final String key = FormCodecs.KEY_STREAM.decode(b);
                final Anchor at = Anchor.STREAM_CODEC.decode(b);
                final PropPose pose = PropPose.STREAM_CODEC.decode(b);
                final CellSnapshot cells = CellSnapshot.STREAM_CODEC.decode(b);
                final Optional<CellMask> guide = b.readBoolean() ? Optional.of(CellMask.STREAM_CODEC.decode(b)) : Optional.empty();
                final BodyLook look = BodyLook.STREAM_CODEC.decode(b);
                final Optional<PickInput> pick = b.readBoolean() ? Optional.of(PickInput.STREAM_CODEC.decode(b)) : Optional.empty();
                yield new Body(key, at, pose, cells, guide, look, pick);
            }
            case 4 -> new Text(FormCodecs.KEY_STREAM.decode(b), Anchor.STREAM_CODEC.decode(b), PropPose.STREAM_CODEC.decode(b),
                    FormCodecs.cappedList(FormCodecs.WORDS, Text.MAX_LINES, "lines").decode(b), b.readFloat(), b.readFloat(), b.readBoolean(), b.readInt(), b.readInt());
            case 5 -> new Weave(FormCodecs.KEY_STREAM.decode(b), Anchor.STREAM_CODEC.decode(b), PropPose.STREAM_CODEC.decode(b), b.readByte(), b.readFloat(),
                    FormCodecs.cappedList(ResourceLocation.STREAM_CODEC, Weave.MAX_MODELS, "models").decode(b),
                    net.minecraft.network.codec.ByteBufCodecs.byteArray(Weave.MAX_PLACES).decode(b));
            default -> throw new IllegalArgumentException("a drawing of unknown type " + type);
        };
    });
}
