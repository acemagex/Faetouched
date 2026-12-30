package dev.acemagex.instinct.world;

import dev.acemagex.instinct.Instinct;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;

/**
 * What everyone who sees a creature is told of how it looks, {@code instinct:look}: the clip it plays and since when, the box
 * its state gives it, and how bright it glows. Sent when it changes, and to one who comes later; never saved. Never its state or its facts.
 */
public final class Look {
    /** The clip's name in the creature's body file; empty for none. */
    public final String clip;
    /** The world's time at which that clip was at its start. */
    public final long began;
    /** Another for each clip begun, so that the same one played again is seen to begin anew. */
    public final int number;
    /** Its box, in blocks; 0 for the size it was registered with. */
    public final float wide;
    public final float high;
    /** Whether it holds whoever rides it in its hand. */
    public final boolean grips;
    /** How bright it glows, 0 to 15. */
    public final int glow;
    /** The height last laid on this side; 0 before the first. */
    float laid;

    Look(final String clip, final long began, final int number, final float wide, final float high, final boolean grips, final int glow) {
        this.clip = clip;
        this.began = began;
        this.number = number;
        this.wide = wide;
        this.high = high;
        this.grips = grips;
        this.glow = glow;
    }

    static final AttachmentSyncHandler<Look> SYNC = new AttachmentSyncHandler<>() {
        @Override
        public boolean sendToPlayer(final IAttachmentHolder holder, final ServerPlayer to) {
            return true;
        }

        @Override
        public void write(final RegistryFriendlyByteBuf buf, final Look l, final boolean initial) {
            buf.writeUtf(l.clip);
            buf.writeVarLong(l.began);
            buf.writeVarInt(l.number);
            buf.writeFloat(l.wide);
            buf.writeFloat(l.high);
            buf.writeBoolean(l.grips);
            buf.writeByte(l.glow);
        }

        @Override
        public Look read(final IAttachmentHolder holder, final RegistryFriendlyByteBuf buf, @Nullable final Look before) {
            final Look l = new Look(buf.readUtf(), buf.readVarLong(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readByte());
            if (before != null) l.laid = before.laid;
            return l;
        }
    };

    public static AttachmentType<Look> type() {
        return AttachmentType.builder(() -> new Look("", 0, 0, 0, 0, false, 0)).sync(SYNC).build();
    }

    /** Whether it holds whoever rides it in its hand, on either side. */
    public static boolean grips(final Entity e) {
        final AttachmentType<Look> type = Instinct.look();
        return e.hasData(type) && e.getData(type).grips;
    }

    boolean same(final Look o) {
        return clip.equals(o.clip) && began == o.began && number == o.number && wide == o.wide && high == o.high && grips == o.grips && glow == o.glow;
    }

    /** Takes over how high the box was laid: one that follows another goes on from there. */
    Look after(@Nullable final Look before) {
        if (before != null) laid = before.laid;
        return this;
    }

    /** Whether its box is lower than its body now: eyes above it would count as walled in. */
    static boolean low(final Entity e, final Supplier<AttachmentType<Look>> type) {
        return e.hasData(type) && e.getData(type).laid > 0 && e.getData(type).laid < e.getBbHeight() - 0.1f;
    }

    /**
     * Lays a creature's box after its own tick, on both sides: the game lays it anew from the registered size whenever the
     * creature moves, so this one is what everybody meets until it moves again. Never grown into a block: it stays low until
     * there is room. The way-finding goes by the registered size, so it plans for a creature that can stand up at the end.
     */
    static void lay(final Entity e, final Supplier<AttachmentType<Look>> type) {
        if (!(e instanceof Mob) || !e.hasData(type)) return;
        final Look l = e.getData(type);
        final float full = e.getBbHeight();
        if (l.high <= 0 && (l.laid == 0 || l.laid == full)) {
            l.laid = 0; // no box is laid now, and what fits when one is again is not known
            return;
        }
        final float wide = l.high > 0 ? l.wide : e.getBbWidth();
        float want = l.high > 0 ? l.high : full;
        if (want > l.laid && !free(e, wide, want)) want = l.laid > 0 ? l.laid : fits(e, wide, want);
        l.laid = want;
        e.setBoundingBox(box(e, wide, want));
    }

    private static boolean free(final Entity e, final float wide, final float high) {
        return e.level().noCollision(e, box(e, wide, high).deflate(0.01));
    }

    /** How high a box fits here, for one just loaded or just landed; the one asked for where none does. */
    private static float fits(final Entity e, final float wide, final float high) {
        for (float h = high - 0.1f; h >= high / 4; h -= 0.1f) if (free(e, wide, h)) return h;
        return high;
    }

    private static AABB box(final Entity e, final float wide, final float high) {
        final double half = wide / 2.0;
        return new AABB(e.getX() - half, e.getY(), e.getZ() - half, e.getX() + half, e.getY() + high, e.getZ() + half);
    }
}
