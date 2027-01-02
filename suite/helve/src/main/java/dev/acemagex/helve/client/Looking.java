package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.Accessed;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.surface.SurfaceMessages;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the player looks at, what they were told of it, and the press they hold. */
final class Looking {

    private static final int PAUSE = 3;       // ticks of looking before words are asked for
    private static final int ASK_EVERY = 5;   // ticks between questions while the player goes on looking
    private static final int PAGE_SOONEST = 2;   // ticks between two for a page, whatever happens: the server answers no more

    private final ClientSurfaces surfaces;
    private final BooleanSupplier elsewhere;
    private SurfaceId surface;
    private String part = "";
    private int ticks;
    private Look look = Look.NOTHING;
    private ItemStack main = ItemStack.EMPTY;
    private ItemStack off = ItemStack.EMPTY;
    private boolean pressing;
    private int holdTicks;
    private int held;

    private static final int ANSWER = 20;
    private static final int KEEP_STEP = 60;  // ticks of looking elsewhere before an arrow points at its first place again
    private Optional<SurfaceMessages.Aim> aim = Optional.empty();
    private boolean aimed;                    // the server has said where the arrow points, or that it points nowhere
    private SurfaceId arrow;                  // the arrow last looked at
    private String arrowPart = "";
    private boolean stepped;                  // the player has asked it for another place
    private Optional<SurfaceMessages.Choice> chosen = Optional.empty();
    private int away;
    private int turn;                         // clicks so far: an answer to a question from before the last one is out of date
    private int waiting;                      // ticks to wait for the answer to a click before asking again

    private boolean closer;
    private SurfaceId pageOf;                 // the part a page is asked for: the last one looked at that is no arrow
    private String pagePart = "";
    private boolean pageNow;                  // something has changed since the last question
    private int pageTicks;
    private Optional<SurfaceMessages.Pages> page = Optional.empty();   // stays while the player goes from one part to the next, until that one's comes
    private boolean again;                    // something was clicked, so all that was told may be out of date

    /** The stations in use, by their place: all surfaces that stand in one are one station. Only there do words show. */
    private final Accessed<GlobalPos> accessed = new Accessed<>();
    private Optional<Said> last = Optional.empty();   // what was last said at one of them: it stands until the player has looked away long enough

    /** What is said of a part. */
    record Said(SurfaceId of, String part, List<Component> words) {
    }

    /** @param elsewhere whether the player is busy with something that hangs before all surfaces */
    Looking(final ClientSurfaces surfaces, final BooleanSupplier elsewhere) {
        this.surfaces = surfaces;
        this.elsewhere = elsewhere;
    }

    boolean at(final SurfaceId id, final String key) {
        return id.equals(surface) && key.equals(part);
    }

    SurfaceId surface() {
        return surface;
    }

    String part() {
        return part;
    }

    /** Where the arrow under the crosshair points. */
    Optional<SurfaceMessages.Aim> aim() {
        return aim;
    }

    boolean aimed() {
        return aimed;
    }

    private boolean onArrow() {
        return surface != null && surfaces.part(surface, part).filter(s -> s.part().arrow()).isPresent();
    }

    /** An arrow keeps the place this player stepped to for a few seconds of looking elsewhere. */
    private void keepStep() {
        final boolean on = onArrow();
        if (on && !(surface.equals(arrow) && part.equals(arrowPart))) {
            arrow = surface;
            arrowPart = part;
            forgetStep();
        }
        away = on ? 0 : away + 1;
        if (away > KEEP_STEP) forgetStep();
    }

    private void forgetStep() {
        stepped = false;
        chosen = Optional.empty();
    }

    private void askSend(final boolean next) {
        PacketDistributor.sendToServer(new SurfaceMessages.AskSend(surface, part, chosen, next, turn));
    }

    void aims(final SurfaceMessages.Aims m) {
        if (!at(m.id(), m.part()) || m.turn() != turn) return;
        waiting = 0;
        heard(m.look());
        aim = m.aim();
        aimed = true;
        if (stepped) chosen = choice();
    }

    private Optional<SurfaceMessages.Choice> choice() {
        return aim.map(a -> new SurfaceMessages.Choice(a.to(), a.part(), a.full()));
    }

    private void clickArrow(final LocalPlayer p, final boolean another) {
        if (another) {
            if (waiting == 0) chosen = choice();
            stepped = true;
        } else if (aim.isPresent()) {
            final SurfaceMessages.Aim a = aim.get();
            PacketDistributor.sendToServer(new SurfaceMessages.Send(surface, part, a.here(), a.to(), a.part(), a.there()));
            forgetStep();
            aim = Optional.empty();   // until the server says where the next one would go
            aimed = false;
        } else return;
        p.swing(InteractionHand.MAIN_HAND);
        turn++;
        waiting = ANSWER;
        askSend(another);
    }

    /** Whether the player looks closer now: only then is a page asked for. */
    void closer(final boolean on) {
        if (on == closer) return;
        closer = on;
        noPage();
    }

    private void noPage() {
        pageOf = null;
        pagePart = "";
        page = Optional.empty();
    }

    /** The page, and what it is of. */
    Optional<SurfaceMessages.Pages> page() {
        return page;
    }

    void paged(final SurfaceMessages.Pages m) {
        if (closer && m.id().equals(pageOf) && m.part().equals(pagePart)) page = Optional.of(m);
    }

    /**
     * Asks for the page of the part that is looked at, or of the last one while the player reads on beside it. It ends with its part, and
     * where the server would answer no more.
     *
     * @param reading whether the crosshair lies on the page: then what is behind it doesn't take its place
     */
    private void askPage(final LocalPlayer p, final boolean now, final boolean reading) {
        pageTicks++;
        if (!closer) return;
        if (surface != null && !onArrow() && !(surface.equals(pageOf) && part.equals(pagePart)) && !(reading && pageOf != null)) {
            pageOf = surface;
            pagePart = part;
            pageNow = true;
        }
        if (pageOf == null) return;
        final double far = p.blockInteractionRange() + 1;
        if (p.isSpectator() || surfaces.box(pageOf, pagePart).filter(b -> b.distanceToSqr(p.getEyePosition()) <= far * far).isEmpty()) {
            noPage();
            return;
        }
        pageNow |= now;
        if (pageTicks < (pageNow ? PAGE_SOONEST : ASK_EVERY)) return;
        pageNow = false;
        pageTicks = 0;
        PacketDistributor.sendToServer(new SurfaceMessages.AskPage(pageOf, pagePart));
    }

    /** Whether the words of the part that is looked at show: not at a station the player only looks past. */
    private boolean speaks() {
        return surface != null && (surfaces.speaks(surface) || accessed.at(at(surface.pos())));
    }

    /**
     * What stands beside a part now: what is said of the one looked at, or else what was last said at a station in use, until the player has
     * looked away from it for {@link Accessed#LINGER} ticks. A page has all of it and more, so beside one only the first.
     */
    Optional<Said> said() {
        if (speaks() && !look.words().isEmpty()) return Optional.of(new Said(surface, part, look.words()));
        return last.filter(s -> !closer && !s.words().isEmpty() && accessed.at(at(s.of().pos())) && surfaces.part(s.of(), s.part()).isPresent());
    }

    /** Only while there is a level. */
    private static GlobalPos at(final BlockPos pos) {
        return GlobalPos.of(Minecraft.getInstance().level.dimension(), pos);
    }

    /** The station under the crosshair: that of the part looked at, or the block a surface stands in, beside its parts. */
    private Optional<GlobalPos> station() {
        if (surface != null) return Optional.of(at(surface.pos()));
        return Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && surfaces.stands(hit.getBlockPos())
                ? Optional.of(at(hit.getBlockPos())) : Optional.empty();
    }

    /** The player clicked what is under the crosshair, and no part took the click. */
    void clickedBeside() {
        if (Minecraft.getInstance().level != null) station().ifPresent(accessed::touch);
    }

    ItemStack ghost() {
        return look.ghost();
    }

    /** How full the bar of a running hold is, 0 to 1; below 0 with none. */
    float bar(final float partial) {
        return holdTicks <= 0 ? -1 : Math.min(1, (held + partial) / holdTicks);
    }

    /** @param reading whether the crosshair lies on the page */
    void tick(final boolean reading) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (mc.level == null || p == null) {
            surface = null;
            part = "";
            look = Look.NOTHING;
            aim = Optional.empty();
            aimed = false;
            forgetStep();
            pressing = false;
            holdTicks = 0;
            again = false;
            noPage();
            accessed.clear();
            last = Optional.empty();
            return;
        }
        final var hover = HeddleClientApi.picks().hovered().filter(h -> h.scene().equals(Helve.SCENE) && !elsewhere.getAsBoolean());
        if (hover.isPresent()) turnTo(id(hover.get().target()), hover.get().volume());
        else turnTo(null, "");
        if (closer) {
            if (surface != null) accessed.touch(at(surface.pos()));
            if (pageOf != null) accessed.touch(at(pageOf.pos()));   // also while the crosshair is on its page
        }
        accessed.tick(station());
        if (pressing && (!mc.options.keyUse.isDown() || mc.screen != null)) letGo();
        if (holdTicks > 0 && held < holdTicks) held++;
        keepStep();
        final boolean now = again || !ItemStack.matches(main, p.getMainHandItem()) || !ItemStack.matches(off, p.getOffhandItem());
        if (now) {
            main = p.getMainHandItem().copy();
            off = p.getOffhandItem().copy();
        }
        again = false;
        askPage(p, now, reading);
        if (surface == null) return;
        ticks++;
        if (waiting > 0 && --waiting > 0) return;
        if (ticks >= PAUSE && (now || (ticks - PAUSE) % ASK_EVERY == 0)) {
            if (onArrow()) askSend(false);
            else PacketDistributor.sendToServer(new SurfaceMessages.AskLook(surface, part));
        }
    }

    private static SurfaceId id(final TargetIdentity t) {
        return t.id() instanceof TargetId.AtBlock b ? new SurfaceId(t.kind(), b.pos()) : null;
    }

    /** Looking at another part, or at none, ends a press. */
    private void turnTo(final SurfaceId id, final String key) {
        if (id == null ? surface == null : at(id, key)) return;
        if (pressing) letGo();
        surface = id;
        part = id == null ? "" : key;
        ticks = 0;
        look = Look.NOTHING;
        aim = Optional.empty();
        aimed = false;
        waiting = 0;
        turn++;
    }

    private void letGo() {
        pressing = false;
        holdTicks = 0;
        PacketDistributor.sendToServer(new SurfaceMessages.EndPress());
    }

    void told(final SurfaceMessages.Looks m) {
        if (at(m.id(), m.part())) heard(m.look());
    }

    private void heard(final Look now) {
        look = now;
        if (speaks()) last = Optional.of(new Said(surface, part, now.words()));
    }

    void holding(final SurfaceMessages.Holding m) {
        holdTicks = pressing ? m.ticks() : 0;
        held = 0;
    }

    void clicked(final ClientPick pick) {
        final SurfaceId id = id(pick.target());
        if (pick.phase() != PickPhase.CLICK || id == null) return;
        turnTo(id, pick.volume());
        if (Minecraft.getInstance().level != null) accessed.touch(at(id.pos()));
        final LocalPlayer p = Minecraft.getInstance().player;
        final var seen = surfaces.revision(id, pick.volume());
        if (p == null || seen.isEmpty()) return;
        if (onArrow()) {
            keepStep();
            clickArrow(p, pick.button() == PickButton.ATTACK);
            return;
        }
        if (pressing) letGo();
        pressing = true;
        p.swing(InteractionHand.MAIN_HAND);
        PacketDistributor.sendToServer(new SurfaceMessages.PressPart(id, pick.volume(), seen.getAsInt()));
        again = true;   // the server does the click before it hears the next question
    }
}
