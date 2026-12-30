package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.StaffEdits;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.workshop.StandWords.Against;
import dev.acemagex.cantrip.workshop.StandWords.Held;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * What hands do at a staff stand, and what is said to whoever looks. It answers about what is in the player's main hand: a staff is
 * put on it or traded, an empty hand takes, a cut gem is set. Every click asks the stand itself again, whatever the caption said.
 */
public final class StandHands implements SurfaceOwner {

    /** What a click comes to. */
    private enum Act { PUT, TAKE, TRADE, SET, PICK, TURN, GATHER }

    private final StandEntity here;

    StandHands(final StandEntity here) {
        this.here = here;
    }

    private static Held held(final ServerPlayer player) {
        final ItemStack hand = player.getMainHandItem();
        if (hand.isEmpty()) return Held.NOTHING;
        if (StandEntity.isStaff(hand)) return Held.STAFF;
        return CantripItems.spellOf(hand).isPresent() ? Held.GEM : Held.OTHER;
    }

    private Optional<Act> act(final ServerPlayer player, final String part) {
        final Held held = held(player);
        if (part.equals(StandShape.REMAINS)) return here.remains().isEmpty() ? Optional.empty() : Optional.of(Act.GATHER);
        if (here.staff().isEmpty()) return held == Held.STAFF ? Optional.of(Act.PUT) : Optional.empty();
        if (part.equals(StandShape.TURN)) return Optional.of(Act.TURN);
        if (held == Held.STAFF) return Optional.of(Act.TRADE);
        final OptionalInt face = face(part);
        if (face.isEmpty()) return held == Held.NOTHING ? Optional.of(Act.TAKE) : Optional.empty();
        if (held == Held.GEM) return Optional.of(Act.SET);
        return held == Held.NOTHING && !gem(face.getAsInt()).isEmpty() ? Optional.of(Act.PICK) : Optional.empty();
    }

    private static OptionalInt face(final String part) {
        final OptionalInt face = StandShape.face(part);
        return face.isPresent() && face.getAsInt() >= 0 && face.getAsInt() < Loadout.FACES ? face : OptionalInt.empty();
    }

    private StaffData data() {
        return StandEntity.data(here.staff());
    }

    private GemStack gem(final int face) {
        return data().faces().get(face).gem();
    }

    /** Anywhere on an empty stand sets a staff down. Any other click beside its parts takes what is left of an old workstation, or does nothing. */
    Optional<String> beside(final ServerPlayer player) {
        if (held(player) == Held.STAFF && here.staff().isEmpty()) return Optional.of(StandShape.SHAFT);
        return here.remains().isEmpty() ? Optional.empty() : Optional.of(StandShape.REMAINS);
    }

    // ---- a click -------------------------------------------------------------------------------------------------------------

    @Override
    public Answer mayUse(final Use use) {
        return may(use.player(), use.part());
    }

    private Answer may(final ServerPlayer player, final String part) {
        final Optional<Act> act = act(player, part);
        if (act.isEmpty()) return Answer.NO;
        final List<TouchKind> kinds = switch (act.get()) {
            case PUT -> List.of(TouchKind.INSERT);
            case TAKE, PICK, GATHER -> List.of(TouchKind.EXTRACT);
            case TRADE, SET -> List.of(TouchKind.EXTRACT, TouchKind.INSERT);
            case TURN -> List.of(TouchKind.INTERACT);
        };
        final Answer door = door(player, kinds);
        if (!door.yes()) return door;
        final Optional<Component> no = switch (act.get()) {
            case SET -> refusal(player, face(part).orElseThrow(), CantripItems.spellOf(player.getMainHandItem()).orElseThrow());
            case PICK -> gem(face(part).orElseThrow()).unreadable() ? Optional.of(Component.translatable("cantrip.workshop.strange")) : Optional.empty();
            default -> Optional.empty();
        };
        return no.map(Answer::no).orElse(Answer.YES);
    }

    private Answer door(final ServerPlayer player, final List<TouchKind> kinds) {
        for (final TouchKind kind : kinds) {
            final Answer door = here.mayTouch(player, kind);
            if (!door.yes()) return door;
        }
        return Answer.YES;
    }

    private Optional<Component> refusal(final ServerPlayer player, final int face, final ResourceLocation spell) {
        return data().readable() ? StandWords.refusal(face, Sight.of(player).staff(data()), gem(face).unreadable(), spell) : Optional.of(Component.translatable("cantrip.staff.newer"));
    }

    @Override
    public void used(final Use use) {
        if (use.phase() == Use.Phase.PRESS) act(use.player(), use.part()).ifPresent(act -> does(use.player(), act, face(use.part())));
    }

    private void does(final ServerPlayer player, final Act act, final OptionalInt face) {
        switch (act) {
            case PUT -> {
                here.lay(fromHand(player));
                here.sound(SoundEvents.ITEM_FRAME_ADD_ITEM);
            }
            case TAKE -> {
                final ItemStack staff = here.staff();
                here.lay(ItemStack.EMPTY);
                here.give(player, staff.copy());
                here.sound(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            }
            case TRADE -> {
                final ItemStack staff = here.staff();
                here.lay(fromHand(player));
                here.give(player, staff.copy());
                here.sound(SoundEvents.ITEM_FRAME_ADD_ITEM);
            }
            case SET -> set(player, face.orElseThrow());
            case PICK -> pick(player, face.orElseThrow());
            case TURN -> {
                here.turn();
                here.sound(SoundEvents.ITEM_FRAME_ROTATE_ITEM);
            }
            case GATHER -> {
                here.gather().forEach(s -> here.give(player, s));
                here.sound(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            }
        }
    }

    /** The staff in the hand, taken out of it with its newest charges on it, in creative mode too: a staff is one thing. */
    private static ItemStack fromHand(final ServerPlayer player) {
        Cantrip.staves().write(player);
        return player.getMainHandItem().split(1);
    }

    private void set(final ServerPlayer player, final int face) {
        final ItemStack hand = player.getMainHandItem();
        with(face, hand).ifPresent(next -> {
            hand.shrink(1);
            lay(player, face, next);
        });
    }

    /** The staff with one of these gems on that face. */
    private Optional<StaffData> with(final int face, final ItemStack gem) {
        return StaffEdits.gem(data(), face, GemStack.of(gem), g -> CantripItems.spellOf(g.stack())).result();
    }

    /** Writes the staff with its new gem first, and only then gives back the one that was there. */
    private void lay(final ServerPlayer player, final int face, final StaffData next) {
        final ItemStack old = gem(face).stack();
        here.write(next, face);
        if (!old.isEmpty()) here.give(player, old);
        here.sound(SoundEvents.AMETHYST_BLOCK_PLACE);
    }

    private void pick(final ServerPlayer player, final int face) {
        final StaffData was = data();
        final Optional<StaffData> next = StaffEdits.gem(was, face, GemStack.EMPTY, g -> CantripItems.spellOf(g.stack())).result();
        if (next.isEmpty()) return;
        final ItemStack gem = was.faces().get(face).gem().stack();
        here.write(next.get(), face);
        here.give(player, gem);
        here.sound(SoundEvents.AMETHYST_BLOCK_HIT);
    }

    // ---- a gem that is sent here ----------------------------------------------------------------------------------------------

    /** Empty faces first, and of those the ones whose glyph works with it; a face with a gem is the player's own choice. */
    @Override
    public Places places(final ServerPlayer player, final ItemStack thing) {
        final Optional<ResourceLocation> spell = CantripItems.spellOf(thing);
        if (spell.isEmpty() || here.staff().isEmpty()) return Places.NONE;
        if (!data().readable()) return Places.none(Component.translatable("cantrip.staff.newer"));
        final Answer door = here.mayTouch(player, TouchKind.INSERT);
        if (!door.yes()) return door.reason().map(Places::none).orElse(Places.NONE);
        final Sight sight = Sight.of(player);
        final StationView.Staff staff = sight.staff(data());
        final Optional<Component> has = StandWords.has(staff, spell.get());
        if (has.isPresent()) return Places.none(has.get());
        final StationView.Considered would = sight.tried(data(), thing, spell.get());
        final boolean takes = here.mayTouch(player, TouchKind.EXTRACT).yes();                 // the gem that is replaced comes off
        return Places.of(IntStream.range(0, Loadout.FACES).filter(i -> gem(i).isEmpty() || takes && !gem(i).unreadable()).boxed()
                .sorted(Comparator.comparing((Integer i) -> !gem(i).isEmpty()).thenComparing(i -> would.faces().get(i).would() != StationView.Would.WORKS))
                .map(i -> StandWords.place(StandShape.face(i), i, here.staff().getHoverName(), staff, would)).toList());
    }

    @Override
    public Answer mayReceive(final ServerPlayer player, final String part, final ItemStack thing) {
        final OptionalInt face = face(part);
        final Optional<ResourceLocation> spell = CantripItems.spellOf(thing);
        if (face.isEmpty() || spell.isEmpty() || here.staff().isEmpty()) return Answer.NO;
        final Answer door = door(player, gem(face.getAsInt()).isEmpty() ? List.of(TouchKind.INSERT) : List.of(TouchKind.EXTRACT, TouchKind.INSERT));
        return door.yes() ? refusal(player, face.getAsInt(), spell.get()).map(Answer::no).orElse(Answer.YES) : door;
    }

    /** {@link #mayReceive} has just answered for it; if the gem can't be set after all, the player has it. */
    @Override
    public void receive(final ServerPlayer player, final String part, final ItemStack thing) {
        final int face = face(part).orElseThrow();
        with(face, thing).ifPresentOrElse(next -> lay(player, face, next), () -> here.give(player, thing));
    }

    // ---- a look --------------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        final Held held = held(player);
        final ItemStack hand = player.getMainHandItem();
        final ItemStack staff = here.staff();
        if (part.equals(StandShape.REMAINS)) return new Look(StandWords.remains(here.remains()), ItemStack.EMPTY);
        if (staff.isEmpty()) return new Look(StandWords.empty(here.getBlockState().getBlock().getName(), held), held == Held.STAFF ? hand : ItemStack.EMPTY);
        if (part.equals(StandShape.TURN)) return Look.words(Component.translatable("cantrip.workshop.turn"));
        final StaffData d = data();
        if (!d.readable()) return new Look(StandWords.newer(staff.getHoverName(), held), ItemStack.EMPTY);
        final StationView.Staff read = Sight.of(player).staff(d);
        final OptionalInt face = face(part);
        if (face.isPresent()) return face(player, read, face.getAsInt(), hand);
        return new Look(switch (part) {
            case StandShape.HEAD -> StandWords.head(read, frame(read), known(player)::secret);
            case StandShape.GRIP -> StandWords.grip(read, enchantment(read));
            default -> StandWords.shaft(staff.getHoverName(), read, wood(read), known(player)::secret, held);
        }, ItemStack.EMPTY);
    }

    private static Optional<MadeParts.Part> frame(final StationView.Staff read) {
        return read.frame().map(Cantrip.definitions().frames()::get).map(MadeParts.Part::of);
    }

    private static Optional<MadeParts.Part> wood(final StationView.Staff read) {
        return read.wood().map(Cantrip.definitions().woods()::get).map(MadeParts.Part::of);
    }

    private static Optional<MadeParts.Enchantment> enchantment(final StationView.Staff read) {
        return read.enchantment().map(Cantrip.definitions().enchantments()::get).map(MadeParts.Enchantment::of);
    }

    static StandPages.Known known(final ServerPlayer player) {
        return new StandPages.Known(Sight.parts(), Sight.pairs(), CantripItems.CASTER.get(player).known());
    }

    private Look face(final ServerPlayer player, final StationView.Staff read, final int face, final ItemStack hand) {
        final Optional<Against> against = against(player);
        final boolean strange = gem(face).unreadable();
        final Optional<ResourceLocation> gem = CantripItems.spellOf(hand);
        if (gem.isEmpty()) {
            final List<Codex.GlyphLine> works = read.faces().get(face).spell().isPresent() ? List.of()
                    : read.faces().get(face).glyph().map(g -> Codex.glyph(Sight.parts(), CantripItems.CASTER.get(player).known(), g)).orElse(List.of());
            return new Look(StandWords.face(face, read, strange, against, works), ItemStack.EMPTY);
        }
        final boolean fits = StandWords.refusal(face, read, strange, gem.get()).isEmpty();
        return new Look(StandWords.tried(face, read, strange, Sight.of(player).tried(data(), hand, gem.get()), against), fits ? hand.copyWithCount(1) : ItemStack.EMPTY);
    }

    @Override
    public Page page(final ServerPlayer player, final String part) {
        if (here.staff().isEmpty() || part.equals(StandShape.TURN) || part.equals(StandShape.REMAINS) || !data().readable()) return Page.NOTHING;
        final Sight sight = Sight.of(player);
        final StationView.Staff read = sight.staff(data());
        final OptionalInt face = face(part);
        if (face.isEmpty()) return switch (part) {
            case StandShape.HEAD -> StandPages.head(read, frame(read), known(player));
            case StandShape.GRIP -> StandPages.grip(read, enchantment(read));
            default -> StandPages.shaft(here.staff().getHoverName(), read, wood(read), known(player));
        };
        final int i = face.getAsInt();
        final boolean strange = gem(i).unreadable();
        final ItemStack hand = player.getMainHandItem();
        final Optional<StationView.Considered> gem = CantripItems.spellOf(hand).filter(s -> StandWords.refusal(i, read, strange, s).isEmpty()).map(s -> sight.tried(data(), hand, s));
        return StandPages.face(i, read, strange, gem, against(player), known(player));
    }

    private Optional<Against> against(final ServerPlayer player) {
        final Sight sight = Sight.of(player);
        return sight.reads(here.getLevel(), here.getBlockPos()).map(r -> new Against(sight.staff(r.staff()), r.inHand()));
    }
}
