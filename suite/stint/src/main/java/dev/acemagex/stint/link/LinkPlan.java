package dev.acemagex.stint.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * A {@code stint:link} step's settings (0.29.0, docs/linking.md): what is linked, how large it is and how it looks. A board sends
 * them to its watchers with what lies on it, in this same form.
 *
 * @param rings what is laid down, and what a sheet not yet finished stays: how far it has come is written on it
 * @param sheet what it becomes with its last link
 * @param width the longer side, in blocks
 * @param band how far apart the two edges are between which a look counts, in rows
 * @param ahead how many links are lit, the next one included
 * @param open the model of a ring not yet held by the row above, a file of {@code models/heddle_prop/}
 * @param closed the model of one that is
 */
public record LinkPlan(Item rings, Item sheet, int columns, int rows, double width, double band, int ahead, ResourceLocation open, ResourceLocation closed,
                       int pathColour, int nextColour, Optional<ResourceLocation> linkSound, Optional<ResourceLocation> doneSound) {

    static final Set<String> KEYS = Set.of("rings", "sheet", "columns", "rows", "width", "band", "ahead", "open_model", "closed_model", "path_colour", "next_colour", "link_sound", "done_sound");

    public static final Codec<LinkPlan> CODEC = RecordCodecBuilder.<LinkPlan>create(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("rings").forGetter(LinkPlan::rings),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("sheet").forGetter(LinkPlan::sheet),
            Codec.intRange(2, LinkPath.MAX_SIDE).optionalFieldOf("columns", 12).forGetter(LinkPlan::columns),
            Codec.intRange(2, LinkPath.MAX_SIDE).optionalFieldOf("rows", 12).forGetter(LinkPlan::rows),
            Codec.doubleRange(0.1, 1).optionalFieldOf("width", 0.8).forGetter(LinkPlan::width),
            Codec.doubleRange(0.25, 4).optionalFieldOf("band", 2.0).forGetter(LinkPlan::band),
            Codec.intRange(1, 32).optionalFieldOf("ahead", 6).forGetter(LinkPlan::ahead),
            ResourceLocation.CODEC.fieldOf("open_model").forGetter(LinkPlan::open),
            ResourceLocation.CODEC.fieldOf("closed_model").forGetter(LinkPlan::closed),
            Codec.INT.optionalFieldOf("path_colour", 0x60FFE0A0).forGetter(LinkPlan::pathColour),
            Codec.INT.optionalFieldOf("next_colour", 0xF0FFE8B0).forGetter(LinkPlan::nextColour),
            ResourceLocation.CODEC.optionalFieldOf("link_sound").forGetter(LinkPlan::linkSound),
            ResourceLocation.CODEC.optionalFieldOf("done_sound").forGetter(LinkPlan::doneSound)).apply(i, LinkPlan::new)).validate(LinkPlan::check);

    private static DataResult<LinkPlan> check(final LinkPlan p) {
        if (p.rings == Items.AIR || p.sheet == Items.AIR) return DataResult.error(() -> "\"rings\" and \"sheet\" are items, not air");
        return p.rings == p.sheet ? DataResult.error(() -> "\"rings\" and \"sheet\" are two different items: one becomes the other") : DataResult.success(p);
    }

    public LinkPath path() {
        return new LinkPath(columns, rows);
    }

    /** How large a ring is, in blocks. */
    public double ring() {
        return width / Math.max(columns, rows);
    }

    /** The models {@link #places} counts by. */
    public List<ResourceLocation> models() {
        return List.of(open, closed);
    }

    /** What each ring shows after so many links, row by row. */
    public byte[] places(final int done) {
        final LinkPath path = path();
        final byte[] out = new byte[columns * rows];
        for (int r = 0; r < rows; r++) for (int c = 0; c < columns; c++) out[r * columns + c] = (byte) (path.closed(c, r, done) ? 1 : 0);
        return out;
    }
}
