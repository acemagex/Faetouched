package dev.acemagex.haftandhelm.make;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Tool;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * The {@code haftandhelm:made_of} component: the real stacks a tool was put together from, by the place each has. Their wear is
 * not on them while they are in it: the tool's own {@code haftandhelm:wear} has all of it, so a block mined writes one small thing.
 */
public final class MadeOf {

    /** The stack is never to be changed: it belongs to the component, and to every copy of the tool. */
    public record In(String place, ItemStack stack) {
        /** As in the files. Heddle takes no other, and none longer is sent. */
        private static final Pattern PLACE = Pattern.compile("[a-z0-9_]{1,32}");

        /** What the game can read of a stack is kept, as in a pack: one whose other mod is away has only that mod's component the less. */
        private static final Codec<In> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.validate(s -> PLACE.matcher(s).matches() ? DataResult.success(s) : DataResult.error(() -> "no name of a place: " + s)).fieldOf("place").forGetter(In::place),
                ItemStack.CODEC.promotePartial(why -> { }).fieldOf("item").forGetter(In::stack)
        ).apply(i, In::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, In> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), In::place, ItemStack.STREAM_CODEC, In::stack, In::new);

        @Override
        public boolean equals(final Object o) {
            return o instanceof In in && place.equals(in.place) && ItemStack.matches(stack, in.stack);
        }

        @Override
        public int hashCode() {
            return 31 * place.hashCode() + ItemStack.hashItemAndComponents(stack);
        }
    }

    public static final MadeOf NONE = new MadeOf(List.of());

    /** The most that is sent, so the most that a command or a loot table may give. */
    private static final int MOST = 64;

    private static volatile Object tags = new Object();

    /** A piece that cannot be read at all (its mod is away) stays as it was written, and takes neither the tool nor another piece with it. */
    public static final Codec<MadeOf> CODEC = Codec.either(In.CODEC, Codec.PASSTHROUGH.<Dynamic<?>>xmap(d -> d.convert(NbtOps.INSTANCE), d -> d)).sizeLimitedListOf(MOST)
            .xmap(MadeOf::new, m -> m.all);

    /** What cannot be read is sent too: in creative the client's stack comes back in the server's stead. */
    public static final StreamCodec<RegistryFriendlyByteBuf, MadeOf> STREAM_CODEC = ByteBufCodecs.<RegistryFriendlyByteBuf, In, Dynamic<?>>either(In.STREAM_CODEC,
            ByteBufCodecs.TAG.map(t -> new Dynamic<>(NbtOps.INSTANCE, t), d -> d.convert(NbtOps.INSTANCE).getValue())).apply(ByteBufCodecs.list(MOST)).map(MadeOf::new, m -> m.all);

    private final List<Either<In, Dynamic<?>>> all;
    private final List<In> pieces;
    private volatile Read read;

    /** A tool file, and what it comes to with these pieces and the tags as they were then. */
    private record Read(Tool file, Object tags, Tool tool, List<Piece> pieces) { }

    private MadeOf(final List<Either<In, Dynamic<?>>> all) {
        this.all = List.copyOf(all);
        this.pieces = this.all.stream().flatMap(e -> e.left().stream()).toList();
    }

    public static MadeOf of(final List<In> pieces) {
        return new MadeOf(pieces.stream().<Either<In, Dynamic<?>>>map(Either::left).toList());
    }

    /** The game has bound its tags anew, which it does after the files are read: a piece file that names a tag may have other items now. */
    public static void tagsBound() {
        tags = new Object();
    }

    /** Another object each time that happens. */
    public static Object tags() {
        return tags;
    }

    /** In the build's order. */
    public List<In> pieces() {
        return pieces;
    }

    /** Whether one of its pieces cannot be read now. Such a tool is not taken apart: that piece would be lost. */
    public boolean unread() {
        return pieces.size() < all.size();
    }

    public boolean isEmpty() {
        return all.isEmpty();
    }

    /** The tool that this tool file and these pieces come to. Worked out once for each load: the file is of one, and so are the piece files. */
    public Tool on(final Tool file, final Catalog catalog) {
        return pieces.isEmpty() ? file : read(file, catalog).tool();
    }

    /** The files of its pieces, without those that no file names any more. */
    public List<Piece> files(final Tool file, final Catalog catalog) {
        return pieces.isEmpty() ? List.of() : read(file, catalog).pieces();
    }

    private Read read(final Tool file, final Catalog catalog) {
        Read now = read;
        final Object bound = tags;
        if (now == null || now.file() != file || now.tags() != bound) {
            final List<Piece> files = pieces.stream().map(in -> catalog.pieceOf(in.stack())).flatMap(Optional::stream).toList();
            final Map<String, Part> parts = new LinkedHashMap<>(file.parts());
            // of two that bring one place, the first counts, as its wear does
            for (final Piece piece : files.reversed()) parts.putAll(piece.parts());
            read = now = new Read(file, bound, new Tool(file.id(), file.items(), parts, file.abilities(), file.source()), files);
        }
        return now;
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof MadeOf m && all.equals(m.all);
    }

    @Override
    public int hashCode() {
        return all.hashCode();
    }

    @Override
    public String toString() {
        return "MadeOf" + all;
    }
}
