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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A guardian and its land, as {@link Guardians} keeps them: this is the truth, and the creature only stands for it ({@link Keeper}).
 * The shape of its land is asked here by the guardian itself, by the {@link Lock} on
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

    /** Where it last stood well, and what it was when it was last seen, as the game saves a creature: so it comes back. */
    @Nullable Vec3 stood;
    @Nullable CompoundTag body;
    /** It can be nowhere in its land now. Until it can it is not there, and the land is open. */
    boolean open;

    // while the server runs
    /** The creature, as long as it is in the world, out of sight too. */
    @Nullable Mob mob;
    /** A look for a place where it can stand that is not done yet, and the tick before which there is no other. */
    @Nullable Stands seek;
    int again;
    /** Something in its land could not be looked at, and the log has it. */
    boolean failed;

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

    /** Where it is, for a command. */
    String is() {
        if (open) return "it can stand nowhere now, so its land is open";
        if (mob != null && !mob.isRemoved()) return "it is at " + mob.blockPosition().toShortString();
        return stood == null ? "it is away with its land" : "it is away with its land, and last stood at " + BlockPos.containing(stood).toShortString();
    }

    Component name() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(type).map(t -> t.getDescription().copy()).orElseGet(() -> Component.literal(type.toString()));
    }

    CompoundTag write() {
        final CompoundTag out = new CompoundTag();
        out.putUUID("guardian", guardian);
        out.putString("type", type.toString());
        out.put("home", place(home));
        out.putDouble("radius", whole.radius());
        if (!Double.isNaN(whole.under())) out.putDouble("under", whole.under());
        if (!Double.isNaN(whole.free())) out.putDouble("free", whole.free());
        if (land != null) out.putIntArray("land", land.heights().clone());
        if (stood != null) out.put("stood", place(stood));
        if (body != null) out.put("body", body.copy());
        if (open) out.putBoolean("open", true);
        return out;
    }

    private static ListTag place(final Vec3 at) {
        final ListTag out = new ListTag();
        for (final double d : new double[] {at.x, at.y, at.z}) out.add(DoubleTag.valueOf(d));
        return out;
    }

    @Nullable
    private static Vec3 place(final ListTag at) {
        return at.size() == 3 ? new Vec3(at.getDouble(0), at.getDouble(1), at.getDouble(2)) : null;
    }

    /** Null for one that nothing can be made of. */
    @Nullable
    static Guarded read(final CompoundTag tag) {
        final Vec3 home = place(tag.getList("home", Tag.TAG_DOUBLE));
        final ResourceLocation type = ResourceLocation.tryParse(tag.getString("type"));
        if (!tag.hasUUID("guardian") || type == null || home == null || !(tag.getDouble("radius") > 0)) return null;
        final boolean sky = tag.contains("land", Tag.TAG_INT_ARRAY);
        final Guarded out = new Guarded(tag.getUUID("guardian"), type, home, tag.getDouble("radius"),
                tag.contains("under") ? tag.getDouble("under") : Double.NaN, tag.contains("free") ? tag.getDouble("free") : Double.NaN, !sky, sky ? tag.getIntArray("land").clone() : null);
        out.stood = place(tag.getList("stood", Tag.TAG_DOUBLE));
        if (tag.contains("body", Tag.TAG_COMPOUND)) out.body = tag.getCompound("body").copy();
        out.open = tag.getBoolean("open");
        return out;
    }
}
