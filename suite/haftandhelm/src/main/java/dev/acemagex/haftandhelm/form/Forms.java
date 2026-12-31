package dev.acemagex.haftandhelm.form;

import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.form.FormWork.Move;
import dev.acemagex.haftandhelm.form.FormWork.Piece;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The pieces lying on every form of a world, open to any player (docs/forms.md). Server thread only.
 *
 * <p>The game saves a player every few minutes and a changed chunk within seconds, so a piece that went from the one to the other
 * could be in both after a crash, or in neither. Here each form has a small file of its own, and a move is made in this order:
 * the form's file, with the move's number; the piece leaves one hand and comes to the other; the player's save, with the same
 * number. A crash before the last leaves a save with a lower number, and the move is then taken back as the world opens. That move's
 * number comes again with the player's next one, so no piece moves until every file is free of moves that were taken back.
 */
public final class Forms {

    private static final Logger LOG = LogUtils.getLogger();

    /** A player who lays or takes, and whose save can be written now. */
    interface Mover {
        UUID id();

        /** How many moves they have made, as their save will say. */
        long moves();

        void moves(long count);

        /** Whether the save on the disk now has their moves. */
        boolean save();
    }

    /** Where the forms' files are, and what the players' saves say. */
    interface Disk {
        /** Every form's file; empty where it cannot be read. */
        Map<GlobalPos, Optional<CompoundTag>> all();

        /** On the disk when it returns; null takes the file away. */
        void write(GlobalPos form, @Nullable CompoundTag file) throws IOException;

        /** The moves in a player's save; empty when they have none. */
        OptionalLong moves(UUID player);
    }

    private final Disk disk;
    private final HolderLookup.Provider registries;
    private final Map<GlobalPos, FormWork> forms = new HashMap<>();
    /** Forms whose file cannot be read: it stays as it is, and nothing is laid there. */
    private final Set<GlobalPos> unread = new HashSet<>();
    /** Forms whose file may still name a move that was not made. */
    private final Set<GlobalPos> owed = new HashSet<>();

    Forms(final Disk disk, final HolderLookup.Provider registries) {
        this.disk = disk;
        this.registries = registries;
        disk.all().forEach((at, file) -> {
            try {
                final FormWork form = FormWork.read(file.orElseThrow(() -> new IOException("not a file of the game's kind")), registries);
                form.settle(disk::moves);
                forms.put(at, form);
                if (form.changed) owed.add(at);
            } catch (final IOException cannot) {
                unread.add(at);
                LOG.error("What lies on the form at {} cannot be read. Its file stays as it is, and the form cannot be used: {}", at, cannot.getMessage());
            }
        });
    }

    /** A copy of what lies there; empty when nothing does, or nothing that can be worked. */
    public ItemStack at(final GlobalPos form, final String place) {
        return piece(form, place).map(p -> p.stack().copy()).orElse(ItemStack.EMPTY);
    }

    private Optional<Piece> piece(final GlobalPos form, final String place) {
        return Optional.ofNullable(forms.get(form)).map(f -> f.lying.get(place)).filter(Piece::there);
    }

    /** Whether a piece may move here now. */
    private boolean ready(final GlobalPos at) {
        for (final GlobalPos form : Set.copyOf(owed)) write(form, forms.get(form));
        return owed.isEmpty() && !unread.contains(at);
    }

    /**
     * Lays a piece at a free place. {@code leaves} takes it from the player, once the form has it; {@code back} gives it back when
     * their save fails.
     *
     * @return false when it cannot lie there; then nothing has moved
     */
    boolean lay(final Mover who, final GlobalPos at, final String place, final ItemStack piece, final Runnable leaves, final Runnable back) {
        if (piece.isEmpty() || !ready(at)) return false;
        final FormWork form = forms.computeIfAbsent(at, k -> new FormWork());
        if (form.lying.containsKey(place)) return false;
        final Move move = new Move(who.id(), who.moves() + 1);
        final Piece laid = Piece.settled(piece.copy());
        form.lying.put(place, laid.moved(move));
        final boolean made = write(at, form) && saved(who, move, leaves, back);
        if (made) form.lying.put(place, laid);
        else form.lying.remove(place);
        ends(at, form, made);
        return made;
    }

    /**
     * Takes a piece off. {@code slot} is a free one of the player's: it gets the piece, or nothing again when their save fails.
     *
     * @return false when nothing can be taken from there; then nothing has moved
     */
    boolean take(final Mover who, final GlobalPos at, final String place, final Consumer<ItemStack> slot) {
        final Optional<Piece> there = ready(at) ? piece(at, place) : Optional.empty();
        if (there.isEmpty()) return false;
        final FormWork form = forms.get(at);
        final Move move = new Move(who.id(), who.moves() + 1);
        form.lying.remove(place);
        form.leaving.put(place, there.get().moved(move));
        final boolean made = write(at, form) && saved(who, move, () -> slot.accept(there.get().stack().copy()), () -> slot.accept(ItemStack.EMPTY));
        form.leaving.remove(place);
        if (!made) form.lying.put(place, there.get());
        ends(at, form, made);
        return made;
    }

    private static boolean saved(final Mover who, final Move move, final Runnable goes, final Runnable back) {
        goes.run();
        who.moves(move.count());
        if (who.save()) return true;
        LOG.error("Player {} could not be saved, so the piece stays where it was", who.id());
        who.moves(move.count() - 1);
        back.run();
        return false;
    }

    /** A move that was made is in the player's save, so the file may name it until the world is saved; one that was not made must go from it now. */
    private void ends(final GlobalPos at, final FormWork form, final boolean made) {
        form.changed = true;
        if (made) return;
        owed.add(at);
        write(at, form);
    }

    /** Changes a piece where it lies: a seam goes on, a rivet sits. Written with the world, for no more than the work of a few minutes hangs on it. */
    public boolean work(final GlobalPos at, final String place, final UnaryOperator<ItemStack> how) {
        final Optional<Piece> there = piece(at, place);
        if (there.isEmpty()) return false;
        final ItemStack worked = how.apply(there.get().stack().copy());
        if (worked.getCount() != 1) return false;
        forms.get(at).lying.put(place, Piece.settled(worked));
        forms.get(at).changed = true;
        return true;
    }

    /** Writes what has changed since: as the world is saved. */
    void save() {
        for (final GlobalPos at : Set.copyOf(forms.keySet())) {
            final FormWork form = forms.get(at);
            if (form.changed && write(at, form) && form.isEmpty()) forms.remove(at);
        }
    }

    private boolean write(final GlobalPos at, final FormWork form) {
        try {
            disk.write(at, form.isEmpty() ? null : form.write(registries));
            form.changed = false;
            owed.remove(at);
            return true;
        } catch (final IOException cannot) {
            LOG.error("What lies on the form at {} could not be saved: {}", at, cannot.toString());
            return false;
        }
    }
}
