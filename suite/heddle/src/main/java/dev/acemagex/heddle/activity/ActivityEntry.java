package dev.acemagex.heddle.activity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.ActivityAnchor;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * One activity as saved and sent, in {@code heddle:activities} format 1 (suite/heddle/docs/activities.md): its kind, key,
 * whether paused, when begun and when it ends on the player's clock, its anchor, and the timed input it holds (a
 * compound the timed input service writes; empty until it does). Since 0.21.0 also its own idle time and distance, when it
 * was begun with them. Internal.
 */
public record ActivityEntry(ResourceLocation kind, String key, boolean paused, long begun, OptionalLong ends, Optional<ActivityAnchor> anchor,
        Optional<CompoundTag> timed, OptionalInt idle, OptionalDouble reach) {

    public ActivityEntry {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(ends, "ends");
        Objects.requireNonNull(anchor, "anchor");
        timed = timed.map(CompoundTag::copy);
    }

    /** An anchor's area as { "min": [x, y, z], "max": [x, y, z] } (since 0.9.0). */
    static final Codec<net.minecraft.world.level.levelgen.structure.BoundingBox> AREA = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("min").forGetter(b -> new BlockPos(b.minX(), b.minY(), b.minZ())),
            BlockPos.CODEC.fieldOf("max").forGetter(b -> new BlockPos(b.maxX(), b.maxY(), b.maxZ()))).apply(i, net.minecraft.world.level.levelgen.structure.BoundingBox::fromCorners));

    static final Codec<ActivityAnchor> ANCHOR = RecordCodecBuilder.<ActivityAnchor>create(i -> i.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(ActivityAnchor::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(ActivityAnchor::pos),
            net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("entity").forGetter(ActivityAnchor::entity),
            AREA.optionalFieldOf("area").forGetter(ActivityAnchor::area)).apply(i, (d, p, e, a) -> new ActivityAnchor(d, p, e, e.isPresent() ? Optional.empty() : a)));

    static final Codec<ActivityEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("kind").forGetter(ActivityEntry::kind),
            Codec.STRING.fieldOf("key").forGetter(ActivityEntry::key),
            Codec.BOOL.optionalFieldOf("paused", false).forGetter(ActivityEntry::paused),
            Codec.LONG.fieldOf("begun").forGetter(ActivityEntry::begun),
            Codec.LONG.optionalFieldOf("ends").forGetter(e -> e.ends().isPresent() ? Optional.of(e.ends().getAsLong()) : Optional.empty()),
            ANCHOR.optionalFieldOf("anchor").forGetter(ActivityEntry::anchor),
            CompoundTag.CODEC.optionalFieldOf("timed").forGetter(ActivityEntry::timed),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("idle").forGetter(e -> e.idle().isPresent() ? Optional.of(e.idle().getAsInt()) : Optional.empty()),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("reach").forGetter(e -> e.reach().isPresent() ? Optional.of(e.reach().getAsDouble()) : Optional.empty()))
            .apply(i, (kind, key, paused, begun, ends, anchor, timed, idle, reach) -> new ActivityEntry(kind, key, paused, begun,
                    ends.map(OptionalLong::of).orElseGet(OptionalLong::empty), anchor, timed,
                    idle.map(OptionalInt::of).orElseGet(OptionalInt::empty), reach.map(OptionalDouble::of).orElseGet(OptionalDouble::empty))));

    /** The whole running set, the value of {@code heddle:activities}. */
    public record Entries(List<ActivityEntry> entries) {
        public Entries {
            entries = List.copyOf(entries);
        }

        public static final Entries EMPTY = new Entries(List.of());
        static final Codec<Entries> CODEC = ActivityEntry.CODEC.listOf().fieldOf("entries").codec().xmap(Entries::new, Entries::entries);
    }
}
