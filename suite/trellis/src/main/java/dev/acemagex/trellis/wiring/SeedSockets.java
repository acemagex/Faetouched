package dev.acemagex.trellis.wiring;

import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.BeginCheck;
import dev.acemagex.trellis.core.rules.SeedMarks;
import dev.acemagex.trellis.core.world.Names;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TrellisData;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.core.world.Unlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * Where a garden is begun by hand: four sockets and the tool above them, in the air before the one who staked the plot, and
 * for them alone. A click marks the seed in hand, which stays where it is; the tool held begins the garden. Server thread.
 */
final class SeedSockets implements SurfaceOwner {

    static final String BEGIN = "begin";
    private static final String SOCKET = "seed_";
    /** Ticks the button is down on the tool: four seeds go. */
    private static final int SURE = 20;
    /** Blocks from the player as they staked it, and from there to where they may walk. */
    private static final double BEFORE = 2;
    private static final double FAR = 8;
    /** Without a click for this long it goes. */
    private static final int IDLE = 60 * 20;
    private static final int LOOK_EVERY = 10;
    /** A mark whose seed is gone, and an empty socket. */
    private static final float PALE = 0.4F;

    private static final Map<UUID, SeedSockets> OPEN = new HashMap<>();

    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos a;
    private final BlockPos b;
    private final Place place;
    private final SeedMarks marks = new SeedMarks();
    private final boolean[] lost = new boolean[SeedMarks.SOCKETS];
    private final SurfaceHandle surface;
    private long touched;

    /** Where it hangs; {@code right} is the way its sockets lie, {@code yaw} turns its things to the player, in degrees. */
    record Place(Vec3 origin, Vec3 right, float yaw) {

        /** Two blocks from a player towards the middle of the plot, chest high above its ground: whatever the plot's size, within reach. */
        static Place of(final Vec3 player, final BlockPos a, final BlockPos b) {
            final Vec3 to = new Vec3((a.getX() + b.getX() + 1) / 2.0 - player.x, 0, (a.getZ() + b.getZ() + 1) / 2.0 - player.z);
            final Vec3 ahead = to.length() < 0.01 ? new Vec3(0, 0, 1) : to.normalize();
            return new Place(new Vec3(player.x + BEFORE * ahead.x, a.getY() + 2.1, player.z + BEFORE * ahead.z), new Vec3(-ahead.z, 0, ahead.x),
                    (float) Math.toDegrees(Math.atan2(-ahead.x, -ahead.z)));
        }
    }

    private SeedSockets(final ServerPlayer player, final BlockPos a, final BlockPos b) {
        this.player = player;
        this.level = player.serverLevel();
        this.a = a;
        this.b = b;
        this.place = Place.of(player.position(), a, b);
        this.touched = level.getGameTime();
        final List<Part> parts = new ArrayList<>();
        for (int k = 0; k < SeedMarks.SOCKETS; k++) parts.add(socket(k));
        parts.add(control());
        // one surface to an ID, so each player's has a kind of its own
        surface = HelveApi.surfaces().put(player, new SurfaceId(Trellis.id("begin/" + player.getUUID()), BlockPos.containing(place.origin)), place.origin, parts, this);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tickAll());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> OPEN.clear());
    }

    /** A plot was staked: the last one's sockets go. */
    static void open(final ServerPlayer player, final BlockPos a, final BlockPos b) {
        close(player.getUUID());
        OPEN.put(player.getUUID(), new SeedSockets(player, a, b));
    }

    static Optional<SeedSockets> of(final ServerPlayer player) {
        return Optional.ofNullable(OPEN.get(player.getUUID()));
    }

    private static void close(final UUID player) {
        final SeedSockets was = OPEN.remove(player);
        if (was != null) was.surface.remove();
    }

    static void tickAll() {
        if (!OPEN.isEmpty()) List.copyOf(OPEN.values()).forEach(SeedSockets::tick);
    }

    private void tick() {
        if (player.isRemoved() || player.serverLevel() != level || player.position().distanceToSqr(place.origin) > FAR * FAR || level.getGameTime() - touched > IDLE) {
            close(player.getUUID());
            return;
        }
        if (level.getGameTime() % LOOK_EVERY != 0) return;
        final Set<String> carried = carried();
        for (int k = 0; k < SeedMarks.SOCKETS; k++) {
            final boolean gone = marks.at(k) != null && !carried.contains(marks.at(k));
            if (gone == lost[k]) continue;
            lost[k] = gone;
            surface.draw(socket(k));
        }
    }

    // ---- what is drawn ----------------------------------------------------------------------------------------------

    private Part socket(final int k) {
        final Vec3 at = place.right.scale((k - (SeedMarks.SOCKETS - 1) / 2.0) * 0.45);
        final ItemStack shown = marks.at(k) == null ? new ItemStack(Items.FLOWER_POT) : SeedItem.of(marks.at(k), 1);
        return part(SOCKET + k, at, shown).withAlpha(marks.at(k) == null || lost[k] ? PALE : 1);
    }

    private Part control() {
        return part(BEGIN, new Vec3(0, 0.5, 0), new ItemStack(TrellisRegistry.GARDENING_TOOL.get()));
    }

    private Part part(final String key, final Vec3 at, final ItemStack shown) {
        return Part.at(key, at, 0.36, 0.36).posed(new PropPose(at, new Vector3f(0, place.yaw, 0), 0.36F, new Vec3(0.5, 0.5, 0.5))).showing(new PropModel.Item(shown));
    }

    // ---- what it says -----------------------------------------------------------------------------------------------

    private int width() {
        return Math.abs(a.getX() - b.getX()) + 1;
    }

    private int depth() {
        return Math.abs(a.getZ() - b.getZ()) + 1;
    }

    /** The species whose seeds a garden could take: it takes none from the other hand. */
    private Set<String> carried() {
        final Set<String> out = new HashSet<>();
        for (final ItemStack s : player.getInventory().items) if (!s.isEmpty()) out.add(SeedItem.species(s));
        return out;
    }

    private String why() {
        return marks.why(width(), depth(), Unlocks.get(player), carried(), TrellisData.get());
    }

    private static int index(final String socket) {
        return Integer.parseInt(socket.substring(SOCKET.length()));
    }

    /** The player hung this board before themself by staking the plot, and nobody else sees it. */
    @Override
    public boolean speaksAtOnce() {
        return true;
    }

    @Override
    public Look look(final ServerPlayer p, final String part) {
        if (part.equals(BEGIN)) return control(BeginCheck.check(marks.all(), width(), depth(), TrellisData.get()), why());
        final int k = index(part);
        if (marks.at(k) == null) {
            final ItemStack held = p.getMainHandItem();
            final Look words = Look.words(Component.translatable("trellis.socket.empty"));
            return SeedItem.species(held).isEmpty() ? words : words.withGhost(held);
        }
        return Look.words(Names.species(marks.at(k)), Component.translatable(lost[k] ? "trellis.socket.lost" : "trellis.socket.clear"));
    }

    private Look control(final BeginCheck.Result check, final String why) {
        final Component last = Component.translatable(why == null ? "trellis.socket.begin" : why);
        if (!check.ok()) return Look.words(last);
        final BeginCheck.Plan plan = check.plan();
        final int seconds = (int) plan.tierDef().timer();
        return Look.words(Component.translatable("trellis.socket.tier", plan.tier(), String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60), plan.tierDef().rounds()),
                Component.translatable("trellis.socket.seeds", plan.combinedDifficulty(), plan.plotSum(), (width() - 2) * (depth() - 2)), last);
    }

    // ---- what is done -----------------------------------------------------------------------------------------------

    @Override
    public Answer mayUse(final Use use) {
        final String no = use.part().equals(BEGIN) ? why() : marks.at(index(use.part())) != null ? null
                : marks.why(index(use.part()), SeedItem.species(use.player().getMainHandItem()), Unlocks.get(use.player()), TrellisData.get());
        return no == null ? Answer.YES : Answer.no(Component.translatable(no));
    }

    @Override
    public Hold hold(final Use use) {
        return use.part().equals(BEGIN) ? Hold.of(SURE) : Hold.NONE;
    }

    @Override
    public void used(final Use use) {
        touched = level.getGameTime();
        if (use.part().equals(BEGIN)) {
            if (use.phase() == Use.Phase.HELD) begin(use.player());
        } else if (use.phase() == Use.Phase.PRESS) {
            toggle(index(use.part()), SeedItem.species(use.player().getMainHandItem()));
        }
    }

    /** The tool changes with a mark: it would begin another garden. */
    private void toggle(final int k, final String held) {
        if (marks.at(k) == null) marks.mark(k, held);
        else marks.clear(k);
        lost[k] = false;
        surface.changed(socket(k));
        surface.changed(control());
    }

    private void begin(final ServerPlayer p) {
        final Optional<Component> why = GardenBegins.begin(p, a, b, marks.all());
        if (why.isEmpty()) close(p.getUUID());
        else p.displayClientMessage(why.get(), true);
    }
}
