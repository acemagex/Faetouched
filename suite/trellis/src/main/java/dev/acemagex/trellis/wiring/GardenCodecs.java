package dev.acemagex.trellis.wiring;

import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.Tile;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The garden on the wire: its view to every watcher, and the two acts a client has reason to send, a purchase from the
 * menu and a seed chosen for a tile. Every other act is made on the server from a click or a hit, so it has no form here
 * and a client that sends one is not read.
 */
final class GardenCodecs {

    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(256);
    private static final int PLANT = 0;
    private static final int BUY = 1;

    private GardenCodecs() {
    }

    private static int num(final ByteBuf b) {
        return ByteBufCodecs.VAR_INT.decode(b);
    }

    private static void num(final ByteBuf b, final int n) {
        ByteBufCodecs.VAR_INT.encode(b, n);
    }

    private static <E> E pick(final E[] of, final int i) {
        if (i < 0 || i >= of.length) throw new DecoderException("no such choice: " + i);
        return of[i];
    }

    private static void write(final ByteBuf b, final GardenAct act) {
        switch (act) {
            case GardenAct.Plant p -> {
                b.writeByte(PLANT);
                num(b, p.tile().x());
                num(b, p.tile().z());
                ID.encode(b, p.species());
                b.writeBoolean(p.bred());
            }
            case GardenAct.Buy p -> {
                b.writeByte(BUY);
                num(b, p.what().ordinal());
                num(b, p.mode() == null ? 0 : p.mode().ordinal() + 1);
            }
            default -> throw new EncoderException("a garden takes no " + act.getClass().getSimpleName() + " from a client");
        }
    }

    private static GardenAct read(final ByteBuf b) {
        final int kind = b.readByte();
        if (kind == PLANT) {
            final Tile tile = new Tile(num(b), num(b));
            return new GardenAct.Plant(tile, ID.decode(b), b.readBoolean());
        }
        if (kind != BUY) throw new DecoderException("no act a client sends a garden: " + kind);
        final Purchase what = pick(Purchase.values(), num(b));
        final int mode = num(b);
        return new GardenAct.Buy(what, mode == 0 ? null : pick(Mode.values(), mode - 1));
    }

    static final StreamCodec<ByteBuf, GardenAct> ACTS = StreamCodec.of(GardenCodecs::write, GardenCodecs::read);

    private static final StreamCodec<ByteBuf, List<GardenView.Charges>> CHARGES = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GardenView.Charges::available, ByteBufCodecs.VAR_INT, GardenView.Charges::cap,
            ByteBufCodecs.VAR_INT, GardenView.Charges::spares, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), GardenView.Charges::returning,
            GardenView.Charges::new).apply(ByteBufCodecs.list());

    private static final StreamCodec<ByteBuf, List<GardenView.Seeds>> HAND = StreamCodec.composite(
            ID, GardenView.Seeds::species, ByteBufCodecs.BOOL, GardenView.Seeds::bred,
            ByteBufCodecs.VAR_INT, GardenView.Seeds::round, ByteBufCodecs.VAR_INT, GardenView.Seeds::count,
            GardenView.Seeds::new).apply(ByteBufCodecs.list());

    static final StreamCodec<ByteBuf, GardenView> VIEW = StreamCodec.of((b, v) -> {
        num(b, v.tier());
        num(b, v.rounds());
        num(b, v.bestRound());
        num(b, v.mana());
        CHARGES.encode(b, v.charges());
        num(b, v.trowelUses());
        HAND.encode(b, v.hand());
        b.writeBoolean(v.defence());
        b.writeBoolean(v.over());
    }, b -> new GardenView(num(b), num(b), num(b), num(b), CHARGES.decode(b), num(b), HAND.decode(b), b.readBoolean(), b.readBoolean()));
}
