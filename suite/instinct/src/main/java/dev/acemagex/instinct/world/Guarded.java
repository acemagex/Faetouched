package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Surface;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The land of one guardian, as {@link Guardians} keeps it. Its shape is asked here by the guardian itself, by the {@link Lock} on
 * its blocks and by whoever tells a player where they are: so no two of them can disagree.
 */
final class Guarded {
    /** Blocks beyond its edge at which one who was in it has left it: else they would be told at every step along it. */
    private static final double OUT = 2;

    final UUID guardian;
    /** What it is, by its ID: the mod it came from may be gone. */
    final ResourceLocation type;
    final Vec3 home;
    /** The whole sphere, with nothing cut off. */
    final Area whole;
    /** The bare land about it, or null in a world with a roof. */
    @Nullable final Surface land;
    private Area shape;
    private Area wide;
    private int unread = -1;

    Guarded(final UUID guardian, final ResourceLocation type, final Vec3 home, final double radius, final double under, final double free, final boolean roofed, final int @Nullable [] heights) {
        this.guardian = guardian;
        this.type = type;
        this.home = home;
        whole = new Area(home.x, home.y, home.z, radius, under, free);
        land = roofed ? null : new Surface(home.x, home.z, radius, heights);
    }

    /** By the numbers of its file, round its home, on the land that was read as it was put down. */
    static Guarded of(final UUID guardian, final ResourceLocation type, final Vec3 home, final Map<String, Double> numbers, final boolean roofed, final int @Nullable [] heights) {
        final Area by = Area.of(numbers, home.x, home.y, home.z);
        return new Guarded(guardian, type, home, by.radius(), by.under(), by.free(), roofed, heights == null ? null : heights.clone());
    }

    /** One whose home lies beyond its own floor, in a cave say, has the whole sphere: there it is held by the edge alone. */
    Area shape() {
        final int now = land == null ? 0 : land.unread();
        if (now != unread) {
            unread = now;
            final Area cut = land == null ? whole : whole.on(land);
            shape = cut.holds(home.x, home.y, home.z) ? cut : whole;
            wide = shape.inside(-OUT);
        }
        return shape;
    }

    boolean holds(final Vec3 at) {
        return shape().holds(at.x, at.y, at.z);
    }

    /** A block is in it if its middle is. */
    boolean holds(final BlockPos at) {
        return shape().holds(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
    }

    /** Whether one who was in it has not left it yet. */
    boolean keeps(final Vec3 at) {
        shape();
        return wide.holds(at.x, at.y, at.z);
    }

    /** Blocks from a place to its sphere, from inside or from outside. */
    double gap(final Vec3 at) {
        return Math.abs(at.distanceTo(home) - whole.radius());
    }

    /** What a player's own game is told of it. The heights are its own copy: in a world of one's own nothing is written out on the way. */
    GuardNet.Near near() {
        return new GuardNet.Near(guardian, home, whole.radius(), whole.under(), whole.free(), shape().land() == null ? null : land.heights().clone());
    }

    /** Whether the land of another would touch it. */
    boolean touches(final Guarded other) {
        return home.distanceTo(other.home) < whole.radius() + other.whole.radius();
    }

    /** For commands and the log. */
    String say() {
        return "the land of " + type + " round " + BlockPos.containing(home).toShortString() + ", " + Math.round(whole.radius()) + " blocks to every side";
    }

    Component name() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(type).map(t -> t.getDescription().copy()).orElseGet(() -> Component.literal(type.toString()));
    }

    CompoundTag write() {
        final CompoundTag out = new CompoundTag();
        out.putUUID("guardian", guardian);
        out.putString("type", type.toString());
        final ListTag at = new ListTag();
        for (final double d : new double[] {home.x, home.y, home.z}) at.add(DoubleTag.valueOf(d));
        out.put("home", at);
        out.putDouble("radius", whole.radius());
        if (!Double.isNaN(whole.under())) out.putDouble("under", whole.under());
        if (!Double.isNaN(whole.free())) out.putDouble("free", whole.free());
        if (land != null) out.putIntArray("land", land.heights().clone());
        return out;
    }

    /** Null for one that nothing can be made of. */
    @Nullable
    static Guarded read(final CompoundTag tag) {
        final ListTag at = tag.getList("home", Tag.TAG_DOUBLE);
        final ResourceLocation type = ResourceLocation.tryParse(tag.getString("type"));
        if (!tag.hasUUID("guardian") || type == null || at.size() != 3 || !(tag.getDouble("radius") > 0)) return null;
        final boolean open = tag.contains("land", Tag.TAG_INT_ARRAY);
        return new Guarded(tag.getUUID("guardian"), type, new Vec3(at.getDouble(0), at.getDouble(1), at.getDouble(2)), tag.getDouble("radius"),
                tag.contains("under") ? tag.getDouble("under") : Double.NaN, tag.contains("free") ? tag.getDouble("free") : Double.NaN, !open, open ? tag.getIntArray("land").clone() : null);
    }
}
