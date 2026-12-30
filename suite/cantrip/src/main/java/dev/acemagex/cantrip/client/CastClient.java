package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.cast.CastSounds;
import dev.acemagex.cantrip.cast.HandCount;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.cast.Messages.CastAnswer;
import dev.acemagex.cantrip.cast.Messages.CastRequest;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.cast.Timings;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.engine.AreaKind;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.world.Aim;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.cantrip.world.SpellArea;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A press on this client [the sketch of 0.4.0, sections 4 and 5]: what it is believed to come to, shown at once, and sent.
 *  Client thread only. */
final class CastClient {

    static final HandCount HAND = new HandCount();
    static final Timings TIMINGS = new Timings();

    private static long ticks;
    private static int selected = -1;
    /** Presses of the use button not yet come to {@link #use}: without one it is held down. */
    private static int fresh;
    /** When the use button last went down, in nanoseconds: the game acts on it only in its next tick. */
    private static long pressedAt;
    /** When a use was last answered "consume", after which the game drops the hand. */
    private static long usedAt = Long.MIN_VALUE / 2;
    private static long selectedAt;
    /** A key pressed while the hand still held something else: a number key is only acted on in the next tick. */
    private static int waiting = -1;
    private static long waitingSince;
    private static long castAt = Long.MIN_VALUE / 2;
    private static long droppedAt = Long.MIN_VALUE / 2;

    /** A zone's or a pool's dust shown until the real one is here. */
    private record Laid(AreaKind kind, ResourceKey<Level> in, Vec3 at, double radius, int colour, long until) { }

    private static final List<Laid> LAID = new ArrayList<>();

    private CastClient() {
    }

    static long now() {
        return ticks;
    }

    /** Ticks since a cast was last shown. */
    static long sinceCast() {
        return ticks - castAt;
    }

    /** Ticks since the staff was last used, whatever came of it. */
    static long sinceUse() {
        return ticks - Math.max(castAt, usedAt);
    }

    static boolean droppedLately() {
        return ticks - droppedAt < 20;
    }

    // ---- whose staff --------------------------------------------------------------------------------------------------------

    /** The hand the player's attuned staff is in. */
    static Optional<InteractionHand> held() {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return Optional.empty();
        final Optional<UUID> mine = CantripItems.CASTER.get(p).staff();
        if (mine.isEmpty()) return Optional.empty();
        for (final InteractionHand h : InteractionHand.values()) {
            final StaffData d = p.getItemInHand(h).get(CantripItems.STAFF.get());
            if (d != null && d.id().equals(mine)) return Optional.of(h);
        }
        return Optional.empty();
    }

    /** The face a right-click casts: this client's own last word, else what the server kept. */
    static int selected() {
        final LocalPlayer p = Minecraft.getInstance().player;
        return selected >= 0 ? selected : p == null ? 0 : CantripItems.CASTER.get(p).selected();
    }

    static void cycle(final int by) {
        if (held().isEmpty()) return;
        final int next = HAND.next(selected(), by);
        if (next == selected()) return;
        selected = next;
        selectedAt = ticks;
        PacketDistributor.sendToServer(new Messages.SelectRequest(next));
        HAND.face(next).flatMap(FaceView::spell).ifPresent(s -> say(dev.acemagex.cantrip.staff.StaffLines.name("spell", s)));
    }

    // ---- a press ------------------------------------------------------------------------------------------------------------

    static void usePressed() {
        if (fresh++ == 0) pressedAt = System.nanoTime();
    }

    /** The staff's own use, from the game's: whether the off hand is tried after it is all this answers. */
    static InteractionResultHolder<ItemStack> use(final Player player, final InteractionHand hand, final ItemStack stack) {
        // Another staff in the other hand is asked first: the press is still to be had by this one.
        if (player != Minecraft.getInstance().player || held().filter(hand::equals).isEmpty()) return InteractionResultHolder.pass(stack);
        final boolean pressed = fresh > 0;
        fresh = 0;
        final long at = pressed ? pressedAt : System.nanoTime();
        if (HeddleApi.inputClaims().under(player, PickButton.USE).filter(c -> c.outranks(InputClaims.SPELL_BAND)).isPresent()) return InteractionResultHolder.pass(stack);
        final int face = selected();
        return switch (guess(player, face, pressed)) {
            case CAST -> {
                send(face, hand, true, true, at);
                yield consumed(stack);
            }
            case KEEP -> {
                send(face, hand, true, false, at);
                yield consumed(stack);
            }
            case WAIT -> consumed(stack);
            case NO_CHARGE -> refused(stack, pressed, face, "no_charge");
            case COOLDOWN -> refused(stack, pressed, face, "cooldown");
            case NO_SPELL -> InteractionResultHolder.pass(stack);
        };
    }

    private static InteractionResultHolder<ItemStack> consumed(final ItemStack stack) {
        usedAt = ticks;
        return InteractionResultHolder.consume(stack);
    }

    private static InteractionResultHolder<ItemStack> refused(final ItemStack stack, final boolean pressed, final int face, final String why) {
        if (pressed) tell(face, why);
        return InteractionResultHolder.pass(stack);
    }

    /** A face's own key. */
    static void key(final int face) {
        key(face, System.nanoTime());
    }

    /** @param at when it was pressed, in nanoseconds */
    private static void key(final int face, final long at) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isSpectator() || !p.isAlive()) return;
        final Optional<InteractionHand> hand = held();
        if (hand.isEmpty()) {
            waiting = face;
            waitingSince = at;
            return;
        }
        waiting = -1;
        switch (guess(p, face, true)) {
            case CAST -> send(face, hand.get(), false, true, at);
            case KEEP, WAIT -> send(face, hand.get(), false, false, at);
            case NO_CHARGE -> tell(face, "no_charge");
            case COOLDOWN -> tell(face, "cooldown");
            case NO_SPELL -> { }
        }
    }

    private static HandCount.Guess guess(final Player p, final int face, final boolean pressed) {
        return HAND.guess(face, ticks, pressed, CantripConfig.castBuffer(), p.isCreative() && CantripConfig.current().creativeFree());
    }

    private static void send(final int face, final InteractionHand hand, final boolean use, final boolean cast, final long at) {
        final LocalPlayer p = Minecraft.getInstance().player;
        // The server learns of another slot only in the client's next tick: told here first, so it sees the staff in hand.
        if (!use) p.connection.send(new ServerboundSetCarriedItemPacket(p.getInventory().selected));
        // A spell that is held begins now; only a stream has cast anything by that.
        final Optional<Messages.Hold> hold = HAND.face(face).flatMap(FaceView::hold);
        final boolean shown = cast && hold.filter(h -> !h.stream()).isEmpty();
        final int n = HAND.press(face, shown, ticks);
        if (hold.isPresent()) {
            HeldSpell.pressed(n, use ? HeldSpell.USE : face);
            if (cast) HAND.hold(n, face, ticks);
        }
        if (shown) {
            TIMINGS.press(n, at, HAND.face(face).map(f -> f.shape().kind()).filter(k -> k == SpellShape.Kind.LINE || k == SpellShape.Kind.BURST).isPresent());
        }
        PacketDistributor.sendToServer(new CastRequest(n, face, hand, use, p.getYRot(), p.getXRot()));
        if (shown) show(face, n);
    }

    // ---- what is shown ------------------------------------------------------------------------------------------------------

    /** @param press the press it is shown at; 0 for one the server has cast by now, whose bolt is on its way here */
    private static void show(final int face, final int press) {
        final LocalPlayer p = Minecraft.getInstance().player;
        final Optional<FaceView> view = HAND.face(face);
        if (p == null || view.isEmpty()) return;
        castAt = ticks;
        held().ifPresent(p::swing);
        final var s = view.get().shape();
        final int colour = view.get().colour();
        final Shows.Hues hues = new Shows.Hues(colour, HAND.wood());
        final ResourceKey<Level> in = p.level().dimension();
        final Vec3 eye = p.getEyePosition();
        final Vec3 way = p.getLookAngle();
        final double size = Shows.size(p);
        final Look look = view.get().spell().map(CantripItems.sentParts()::look).orElse(Look.NONE);
        final Look.Cue cast = look.cue(Look.Moment.CAST);
        CastSounds.of(look, s.kind()).ifPresent(x -> sound(p, x, eye));
        cast.seen().ifPresent(e -> play(Shows.at(in, e, Shows.hand(size, eye, way), size, hues)));
        switch (s.kind()) {
            case LINE -> Shows.line(in, size, eye, Aim.toBlock(p.level(), eye, way, s.range()).at(), look, hues).ifPresent(CastClient::play);
            case BURST -> {
                final Vec3 centre = Aim.point(p.level(), p, eye, way, s.range());
                Shows.burst(in, centre, s.radius(), look, hues).ifPresent(CastClient::play);
                look.cue(Look.Moment.HIT).heard().ifPresent(x -> sound(p, CastSounds.of(x), centre));
            }
            // One with an effect of its own shows nothing before it: the effect would begin twice.
            case ZONE -> {
                if (look.cue(Look.Moment.ZONE).effect().isEmpty()) LAID.add(new Laid(AreaKind.ZONE, in, Aim.point(p.level(), p, eye, way, s.range()), s.radius(), colour, ticks + 10));
            }
            case POOL -> {
                if (look.cue(Look.Moment.POOL).effect().isEmpty()) Aim.place(p.level(), p, eye, way, s.range()).ifPresent(at -> LAID.add(new Laid(AreaKind.POOL, in, at, s.radius(), colour, ticks + 10)));
            }
            case BOLT -> {
                if (cast.effect().isEmpty()) flash(p, size, eye, way, colour);
                if (press > 0) view.get().spell().ifPresent(x -> Ghosts.shoot(p, press, s, x, eye, way, hues));
            }
            case BLINK -> {
                if (cast.effect().isEmpty()) for (int i = 0; i < 12; i++) p.level().addParticle(ParticleTypes.PORTAL, p.getRandomX(1), p.getRandomY(), p.getRandomZ(1), 0, 0, 0);
            }
            default -> { }
        }
    }

    private static void play(final EffectRun run) {
        HeddleClientApi.effects().play(run);
    }

    private static void sound(final LocalPlayer p, final CastSounds s, final Vec3 at) {
        p.level().playSound(p, at.x, at.y, at.z, s.sound(), SoundSource.PLAYERS, s.volume(), s.pitch());
    }

    /** Its dust is asked for at its usual size: a mod that makes players small fits every speck born beside one. */
    private static void flash(final LocalPlayer p, final double size, final Vec3 eye, final Vec3 look, final int colour) {
        final Vec3 side = look.cross(new Vec3(0, 1, 0));
        final Vec3 at = eye.add(look.scale(0.8 * size)).add(side.lengthSqr() < 1.0E-6 ? Vec3.ZERO : side.normalize().scale(0.35 * size)).add(0, -0.25 * size, 0);
        final DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 0.8F);
        final double wide = 0.15 * size;
        for (int i = 0; i < 5; i++) {
            p.level().addParticle(dust, at.x + (p.getRandom().nextDouble() - 0.5) * wide, at.y + (p.getRandom().nextDouble() - 0.5) * wide, at.z + (p.getRandom().nextDouble() - 0.5) * wide, 0, 0, 0);
        }
    }

    private static void say(final Component line) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(line, true);
    }

    /** Why a press comes to nothing: a line where the eye already is, and a small sound. */
    private static void tell(final int face, final String why) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        final Component spell = HAND.face(face).flatMap(FaceView::spell).map(s -> (Component) dev.acemagex.cantrip.staff.StaffLines.name("spell", s)).orElse(Component.empty());
        say(Component.translatable("cantrip.refused." + why, spell).withStyle(ChatFormatting.GRAY));
        p.playSound(SoundEvents.DISPENSER_FAIL, 0.25F, 1.6F);
    }

    // ---- what comes in ------------------------------------------------------------------------------------------------------

    static final class Told implements Messages.Client {
        @Override
        public void answer(final CastAnswer m) {
            CantripClient.guard("an answer", () -> {
                TIMINGS.answer(m.press(), m.answer() == Messages.Answer.CAST, System.nanoTime());
                final int face = HAND.faceOf(m.press());
                if (m.answer() != Messages.Answer.KEPT && m.answer() != Messages.Answer.CHANNEL) HeldSpell.over(m.press());
                Ghosts.answered(m.press(), m.answer() == Messages.Answer.CAST || m.answer() == Messages.Answer.CHANNEL);
                HAND.answer(m.press(), m.answer(), ticks).ifPresent(f -> show(f, 0));       // a held one's bar ends by this too, its press counted long ago
                if (m.answer() == Messages.Answer.ENDED && m.waits() > 0) say(Component.translatable("cantrip.broken_off").withStyle(ChatFormatting.GRAY));
                if (face < 0) return;                                                     // let go long ago: nobody waits for its answer
                switch (m.answer()) {
                    case NO_CHARGE, COOLDOWN, CLAIMED, NO_PLACE, TOO_MANY, SILENCED, NOT_ALLOWED, TOO_SMALL -> tell(face, m.answer().name().toLowerCase(Locale.ROOT));
                    default -> { }
                }
            });
        }

        @Override
        public void charges(final Messages.Charges m) {
            HAND.charges(m, ticks);
        }

        @Override
        public void loadout(final Messages.LoadoutView m) {
            HAND.loadout(m);
        }

        @Override
        public void dropped() {
            droppedAt = ticks;
        }
    }

    static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        ticks++;
        fresh = 0;
        HAND.lapse(ticks);
        Ghosts.tick();
        OwnWindUp.tick(mc.player);
        HeldSpell.look();
        // Ours until the server's copy says the same, and long enough that it is this word and not an earlier one it says.
        if (selected >= 0 && ticks - selectedAt > 40 && CantripItems.CASTER.get(mc.player).selected() == selected) selected = -1;
        if (waiting >= 0) {
            final int face = waiting;
            waiting = -1;
            if (held().isPresent() && mc.screen == null) key(face, waitingSince);
        }
        LAID.removeIf(r -> ticks > r.until() || r.in() != mc.level.dimension());
        for (final Laid r : LAID) SpellArea.dust(r.kind(), mc.level, r.at(), r.radius(), r.colour());
        TimingCommand.tick();
    }

    static void loggedOut() {
        HAND.clear();
        HeldSpell.clear();
        Ghosts.clear();
        OwnWindUp.clear();
        LAID.clear();
        selected = -1;
        waiting = -1;
        fresh = 0;
    }
}
