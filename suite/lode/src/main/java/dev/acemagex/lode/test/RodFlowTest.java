package dev.acemagex.lode.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.lode.Lode;
import dev.acemagex.lode.api.LodeApi;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.RodSpec;
import dev.acemagex.lode.rod.DowsePayload;
import dev.acemagex.lode.rod.DowseState;
import dev.acemagex.lode.rod.Dowsing;
import dev.acemagex.lode.rod.DowsingServer;
import dev.acemagex.lode.rod.RodAim;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * {@code /lode test rod flow} and {@code /lode test rod pack} (B-180): the rod from the item in a player's hand to the
 * angles the drawing is given, as far as a server can go. A stand-in player (NeoForge's fake player) holds the rod; the
 * server's own step ({@link DowsingServer#update}) runs with a recorder in place of the network; each payload it sends is
 * written and read back through the payload's network codec, handed to the client's handler
 * ({@link DowsePayload#handle}), and the client's copy ({@link DowseState}) is turned into the rods' angles by the code
 * the drawing calls ({@link RodAim#want}). What is left for eyes: that the drawing shows those angles.
 */
final class RodFlowTest {

    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("5e1f0b1e-0000-4000-8000-00000000b180"), "[lode-rod-test]");

    private RodFlowTest() {
    }

    /** The recorder the server's step writes to. */
    private static final class Recorder implements DowsingServer.Sink {
        final List<DowsePayload> sent = new ArrayList<>();
        final List<Component> told = new ArrayList<>();

        @Override
        public void send(final ServerPlayer player, final DowsePayload payload) {
            sent.add(payload);
        }

        @Override
        public void tell(final ServerPlayer player, final Component line) {
            told.add(line);
        }

        void clear() {
            sent.clear();
            told.clear();
        }
    }

    private static ItemStack rod(final ResourceLocation attunement) {
        final ItemStack s = new ItemStack(Lode.DOWSING_ROD.get());
        if (attunement != null) {
            s.set(Lode.ATTUNEMENT.get(), attunement);
        }
        return s;
    }

    private static String key(final Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    /** The payload as the client gets it: written and read back through the network codec. */
    private static DowsePayload wire(final DowsePayload p) {
        final ByteBuf buf = Unpooled.buffer();
        try {
            DowsePayload.STREAM_CODEC.encode(buf, p);
            return DowsePayload.STREAM_CODEC.decode(buf);
        } finally {
            buf.release();
        }
    }

    private static String show(final BlockPos p) {
        return p == null ? "none" : p.toShortString();
    }

    /**
     * One step at a place: the player stands with feet at {@code x, y, z} facing {@code yaw}, holding {@code held}; the
     * server steps once (telling); the last payload sent goes over the wire to the client's handler. Returns the angles
     * the drawing is given, or null when a check failed (written into {@code bad}).
     */
    private static float[] step(final List<String> bad, final String what, final FakePlayer p, final Recorder rec,
                                final ItemStack held, final double x, final double y, final double z, final float yaw,
                                final BlockPos target, final boolean over, final boolean expectSend) {
        p.moveTo(x, y, z, yaw, 0.0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        rec.clear();
        Lode.dowsing().update(p, true);
        if (!expectSend) {
            if (!rec.sent.isEmpty()) {
                bad.add(what + ": sent again with nothing changed");
            }
            return null;
        }
        if (rec.sent.size() != 1) {
            bad.add(what + ": wanted one payload sent, got " + rec.sent.size());
            return null;
        }
        final DowsePayload got = wire(rec.sent.get(0));
        if (!got.equals(rec.sent.get(0))) {
            bad.add(what + ": the payload changed on the wire (" + rec.sent.get(0) + " became " + got + ")");
        }
        DowsePayload.handle(got);
        final DowseState.Snapshot s = DowseState.get();
        if (!Objects.equals(s.target(), target) || s.over() != over) {
            bad.add(what + ": the client was handed " + show(s.target()) + (s.over() ? " over" : "") + ", wanted "
                    + show(target) + (over ? " over" : ""));
            return null;
        }
        return RodAim.want(s, p.getX(), p.getY(), p.getZ(), p.getYRot(), 0.25);
    }

    private static void angles(final List<String> bad, final String what, final float[] got, final float right, final float left) {
        if (got != null && (Math.abs(got[0] - right) > 0.5F || Math.abs(got[1] - left) > 0.5F)) {
            bad.add(String.format(java.util.Locale.ROOT, "%s: the drawing is given right %.1f, left %.1f; wanted %.1f, %.1f",
                    what, got[0], got[1], right, left));
        }
    }

    private static void told(final List<String> bad, final String what, final Recorder rec, final String key) {
        if (key == null ? !rec.told.isEmpty() : rec.told.size() != 1 || !key.equals(key(rec.told.get(0)))) {
            bad.add(what + ": the action bar was told " + rec.told.stream().map(RodFlowTest::key).toList()
                    + ", wanted " + (key == null ? "nothing" : key));
        }
    }

    /**
     * In the scene ({@link RodTestCommand#scene}; A is the vein the test rod lists): a bare rod and one attuned to a
     * missing file each send none and say why on the action bar; the test rod 10 blocks west of A, facing north, sends
     * A, not over, and the drawing is given both rods turned 90 degrees to the right; facing south, 90 to the left; the
     * same step again sends nothing; one column off A, above, sends A over and the rods crossed; empty hands send none.
     */
    static String flow(final ServerLevel level) {
        final List<String> bad = new ArrayList<>();
        final FakePlayer p = FakePlayerFactory.get(level, PROFILE);
        final Recorder rec = new Recorder();
        final DowsingServer.Sink before = Lode.dowsing().sink(rec);
        try {
            Lode.dowsing().forget(p);
            final BlockPos a = RodTestCommand.A;
            final double wx = a.getX() + 0.5 - 10, y = 31, z = a.getZ() + 0.5;
            step(bad, "a bare rod", p, rec, rod(null), wx, y, z, 180.0F, null, false, true);
            told(bad, "a bare rod", rec, DowsingServer.HELD_UNATTUNED);
            step(bad, "attuned to a missing file", p, rec, rod(ResourceLocation.fromNamespaceAndPath("lode_test", "no_such_rod")),
                    wx, y, z, 180.0F, null, false, false);
            told(bad, "attuned to a missing file", rec, DowsingServer.HELD_MISSING);
            final ItemStack test = rod(RodTestCommand.ROD);
            angles(bad, "facing north, A to the east", step(bad, "facing north, A to the east", p, rec, test, wx, y, z, 180.0F, a, false, true),
                    -90.0F, -90.0F);
            told(bad, "an attuned rod", rec, null);
            step(bad, "the same again", p, rec, test, wx, y, z, 180.0F, a, false, false);
            // a turn alone sends nothing (the answer is the vein, not the angle), so the client's copy is turned here
            angles(bad, "facing south, A to the east", RodAim.want(DowseState.get(), wx, y, z, 0.0F, 0.25), 90.0F, 90.0F);
            angles(bad, "one column off, above", step(bad, "one column off, above", p, rec, test, a.getX() + 1.5, y, a.getZ() + 0.5,
                    180.0F, a, true, true), RodAim.CROSS, -RodAim.CROSS);
            final float[] idle = step(bad, "empty hands", p, rec, ItemStack.EMPTY, wx, y, z, 180.0F, null, false, true);
            if (idle != null && (Math.abs(idle[0]) > RodAim.SWAY || idle[0] != idle[1])) {
                bad.add("empty hands: the drawing is given " + idle[0] + ", " + idle[1] + ", not the idle sway");
            }
        } finally {
            Lode.dowsing().sink(before);
            Lode.dowsing().forget(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            DowsePayload.handle(DowsePayload.of(Dowsing.Choice.NONE));
        }
        return bad.isEmpty() ? null : String.join("; ", bad);
    }

    /**
     * {@code /lode test rod close} (B-191, rule 8's row for {@code lode_rod.close}): the rods close gradually. The test rod
     * ({@code over} 1, {@code close} 6) is walked toward A from the west, feet 11 above it, facing north (A to the east, so
     * pointing at it is -90 on both rods); at each step the server steps, its payload crosses the wire to the client's
     * handler, and the drawing's angles are read. Expected, worked out by hand from the documented rule (fully crossed
     * within 1.5 blocks of the centre's column, open from 7.5, smoothstep between): 9.5 across, -90 and -90 (not closing);
     * 6.0 across, -68.1 and -83.8 (closed 0.156); 4.5 across, -20 and -70 (half); 3.0 across, 28.1 and -56.3 (0.844); 1.5
     * across, 50 and -50 (crossed). Below the vein (feet at y 12, in its column) the rods do not close. The client must also
     * be handed the rod file's over (1) and close (6).
     */
    static String close(final ServerLevel level) {
        final List<String> bad = new ArrayList<>();
        final FakePlayer p = FakePlayerFactory.get(level, PROFILE);
        final Recorder rec = new Recorder();
        final DowsingServer.Sink before = Lode.dowsing().sink(rec);
        try {
            Lode.dowsing().forget(p);
            final BlockPos a = RodTestCommand.A;
            final ItemStack test = rod(RodTestCommand.ROD);
            final double[][] cases = {
                    {9.5, 31, -90.0, -90.0}, {6.0, 31, -68.125, -83.75}, {4.5, 31, -20.0, -70.0},
                    {3.0, 31, 28.125, -56.25}, {1.5, 31, 50.0, -50.0}, {0.0, 12, 0.0, 0.0}};
            for (final double[] k : cases) {
                final double x = a.getX() + 0.5 - k[0], y = k[1], z = a.getZ() + 0.5;
                p.moveTo(x, y, z, 180.0F, 0.0F);
                p.setItemInHand(InteractionHand.MAIN_HAND, test);
                rec.clear();
                Lode.dowsing().update(p, true);
                if (!rec.sent.isEmpty()) {
                    DowsePayload.handle(wire(rec.sent.get(rec.sent.size() - 1)));
                }
                final DowseState.Snapshot s = DowseState.get();
                final String what = String.format(java.util.Locale.ROOT, "%.1f across, feet at y %.0f", k[0], y);
                if (!a.equals(s.target()) || s.overCols() != 1 || s.close() != 6) {
                    bad.add(what + ": the client was handed " + show(s.target()) + " with over " + s.overCols() + " and close "
                            + s.close() + ", wanted " + show(a) + " with 1 and 6");
                    continue;
                }
                final float[] got = RodAim.want(s, p.getX(), p.getY(), p.getZ(), p.getYRot(), 0.25);
                if (k[1] < a.getY()) {
                    // below the vein the rods point (straight down at the centre's column: any bearing), and never close
                    if (RodAim.closing(s, p.getX(), p.getY(), p.getZ()) != 0.0F || got[0] != got[1]) {
                        bad.add(what + ": the rods closed below the vein (right " + got[0] + ", left " + got[1] + ")");
                    }
                } else {
                    angles(bad, what, got, (float) k[2], (float) k[3]);
                }
            }
        } finally {
            Lode.dowsing().sink(before);
            Lode.dowsing().forget(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            DowsePayload.handle(DowsePayload.of(Dowsing.Choice.NONE));
        }
        return bad.isEmpty() ? null : String.join("; ", bad);
    }

    /** The blend scene's chunk (B-193): far from the rod scene (16 chunks east), so A is out of the test rod's range. */
    static final int BLEND_X = 96, BLEND_Z = 64;

    /** Stone from y 10 to 30 in the blend chunk, two veins of the test rod's file, P and Q, 12 apart east to west. */
    static BlockPos[] blendScene(final ServerLevel level) {
        final net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(BLEND_X, BLEND_Z);
        final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 10; y <= 30; y++) {
                    chunk.setBlockState(m.set(BLEND_X * 16 + x, y, BLEND_Z * 16 + z),
                            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), false);
                }
            }
        }
        final BlockPos p = new BlockPos(BLEND_X * 16 + 2, 20, BLEND_Z * 16 + 8), q = new BlockPos(BLEND_X * 16 + 14, 20, BLEND_Z * 16 + 8);
        chunk.setBlockState(p, net.minecraft.world.level.block.Blocks.RAW_COPPER_BLOCK.defaultBlockState(), false);
        chunk.setBlockState(q, net.minecraft.world.level.block.Blocks.RAW_COPPER_BLOCK.defaultBlockState(), false);
        chunk.setData(Lode.VEINS.get(), new dev.acemagex.lode.gen.ChunkVeins(dev.acemagex.lode.gen.ChunkVeins.FORMAT, false, 0,
                List.of(new VeinRecord(RodTestCommand.TARGET, p, 1), new VeinRecord(RodTestCommand.TARGET, q, 1))));
        chunk.setUnsaved(true);
        return new BlockPos[]{p, q};
    }

    /**
     * {@code /lode test rod blend} (B-193, rule 8's row for {@code lode_rod.blend}): the rods ease between two veins. In the
     * blend scene, the test rod ({@code range} 20, {@code blend} 6, {@code close} 6) is walked from 5 blocks west of P to 5
     * east of Q, 10 blocks south of their row and 11 above, facing north, in steps of a quarter block, through the same
     * path as the flow row (server step, codec, client handler, {@code RodAim.want}). (The far vein stays in the range of
     * 20 across only within 17.3 blocks of it along the row, so the walk ends 5 out.) The client must be handed both veins
     * (one as target, the other as second) and {@code blend} 6. Judged: no step turns the rods more than 4 degrees (no
     * jump as the nearest changes); at the midpoint, a tie, they point straight ahead (0); 5 west of P, where P is 11.18
     * across and Q 19.72, 8.5 farther (past the blend), they point at P alone, 26.57 degrees to the right (worked out by
     * hand: P is 5 east and 10 north, atan(5/10)), and 5 east of Q at Q alone, 26.57 to the left. Then, in P's column
     * above it, the rods are fully crossed (50 and -50).
     */
    static String blend(final ServerLevel level) {
        final List<String> bad = new ArrayList<>();
        final BlockPos[] pq = blendScene(level);
        final BlockPos p = pq[0], q = pq[1];
        final FakePlayer fp = FakePlayerFactory.get(level, PROFILE);
        final Recorder rec = new Recorder();
        final DowsingServer.Sink before = Lode.dowsing().sink(rec);
        try {
            Lode.dowsing().forget(fp);
            final ItemStack test = rod(RodTestCommand.ROD);
            final double z = p.getZ() + 0.5 + 10, y = 31, x0 = p.getX() + 0.5 - 5, x1 = q.getX() + 0.5 + 5;
            final double mid = (p.getX() + q.getX()) / 2.0 + 0.5;
            float[] prev = null;
            double worst = 0, worstAt = 0;
            for (double x = x0; x <= x1 + 1e-9; x += 0.25) {
                final float[] got = stepTo(fp, rec, test, x, y, z);
                final DowseState.Snapshot s = DowseState.get();
                final boolean both = (p.equals(s.target()) && q.equals(s.second())) || (q.equals(s.target()) && p.equals(s.second()));
                if (!both || s.blend() != 6) {
                    bad.add(String.format(java.util.Locale.ROOT, "at %.2f: the client was handed %s and %s with blend %d, wanted P and Q with 6",
                            x - mid, show(s.target()), show(s.second()), s.blend()));
                    break;
                }
                if (prev != null) {
                    final double jump = Math.max(Math.abs(got[0] - prev[0]), Math.abs(got[1] - prev[1]));
                    if (jump > worst) {
                        worst = jump;
                        worstAt = x - mid;
                    }
                }
                prev = got;
                if (Math.abs(x - mid) < 1e-9) {
                    angles(bad, "the midpoint, a tie", got, 0.0F, 0.0F);
                }
                if (Math.abs(x - x0) < 1e-9) {
                    angles(bad, "5 west of P, past the blend", got, -26.57F, -26.57F);
                }
                if (Math.abs(x - x1) < 1e-9) {
                    angles(bad, "5 east of Q, past the blend", got, 26.57F, 26.57F);
                }
            }
            if (worst > 4.0) {
                bad.add(String.format(java.util.Locale.ROOT, "the rods jumped %.1f degrees in a quarter block, %.2f blocks from the midpoint", worst, worstAt));
            }
            angles(bad, "in P's column, above it, Q near", stepTo(fp, rec, test, p.getX() + 0.8, y, p.getZ() + 0.5), RodAim.CROSS, -RodAim.CROSS);
        } finally {
            Lode.dowsing().sink(before);
            Lode.dowsing().forget(fp);
            fp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            DowsePayload.handle(DowsePayload.of(Dowsing.Choice.NONE));
        }
        return bad.isEmpty() ? null : String.join("; ", bad);
    }

    /** One server step with the player at {@code x, y, z} facing north; the last payload over the wire; the angles drawn. */
    private static float[] stepTo(final FakePlayer fp, final Recorder rec, final ItemStack held, final double x, final double y, final double z) {
        fp.moveTo(x, y, z, 180.0F, 0.0F);
        fp.setItemInHand(InteractionHand.MAIN_HAND, held);
        rec.clear();
        Lode.dowsing().update(fp, true);
        if (!rec.sent.isEmpty()) {
            DowsePayload.handle(wire(rec.sent.get(rec.sent.size() - 1)));
        }
        return RodAim.want(DowseState.get(), fp.getX(), fp.getY(), fp.getZ(), fp.getYRot(), 0.25);
    }

    /**
     * The pack's own rods (every {@code lode:rod} file outside {@code lode_test}), on veins the generator placed: every
     * recipe that gives a rod names a loaded rod file, and with the pack's rod files loaded at least one recipe gives a
     * rod attuned to one of them (else the bare rod would be the only one to get, B-180's trap); for each rod file, the
     * 289 chunks round the world's spawn are loaded (generated if need be), a placed vein of its files is found, and the
     * flow is run on it: two columns off it, above, the client is handed a vein of the rod's files, and when that is the
     * found vein, not over (another vein of its files may truly lie under the player); in its column, above, a vein of its
     * files, over. Into {@code note}: what was found.
     */
    static String pack(final ServerLevel level, final String[] note) {
        final List<String> bad = new ArrayList<>();
        final StringBuilder found = new StringBuilder();
        int recipes = 0, attunedRecipes = 0;
        for (final RecipeHolder<?> r : level.getServer().getRecipeManager().getRecipes()) {
            final ItemStack out;
            try {
                out = r.value().getResultItem(level.registryAccess());
            } catch (final RuntimeException ex) {
                continue; // some mods' recipe types have no single result; a rod recipe is a plain crafting one
            }
            if (out != null && out.is(Lode.DOWSING_ROD.get())) {
                recipes++;
                final ResourceLocation id = out.get(Lode.ATTUNEMENT.get());
                if (DowsingServer.rodSpec(level, id) == null) {
                    bad.add("recipe " + r.id() + " gives a rod " + (id == null ? "not attuned" : "attuned to " + id + ", which has no rod file"));
                } else if (!id.getNamespace().equals("lode_test")) {
                    attunedRecipes++;
                }
            }
        }
        final var registry = level.registryAccess().registryOrThrow(RodSpec.REGISTRY);
        final BlockPos spawn = level.getSharedSpawnPos();
        int files = 0;
        for (final Map.Entry<ResourceKey<RodSpec>, RodSpec> e : registry.entrySet()) {
            final ResourceLocation file = e.getKey().location();
            if (file.getNamespace().equals("lode_test")) {
                continue;
            }
            files++;
            final Dowsing.Settings s = DowsingServer.settings(e.getValue());
            VeinRecord vein = null;
            int records = 0;
            for (int cx = (spawn.getX() >> 4) - 8; cx <= (spawn.getX() >> 4) + 8; cx++) {
                for (int cz = (spawn.getZ() >> 4) - 8; cz <= (spawn.getZ() >> 4) + 8; cz++) {
                    final LevelChunk chunk = level.getChunk(cx, cz);
                    for (final VeinRecord v : LodeApi.veinsIn(chunk)) {
                        if (s.veins().contains(v.ore())) {
                            records++;
                            if (vein == null || v.centre().distSqr(spawn) < vein.centre().distSqr(spawn)) {
                                vein = v;
                            }
                        }
                    }
                }
            }
            if (vein == null) {
                bad.add(file + ": no vein of its files in the 289 chunks round spawn");
                continue;
            }
            found.append(String.format(java.util.Locale.ROOT, "; %s: %d vein(s) of its files round spawn, the nearest %s at %s",
                    file, records, vein.ore(), vein.centre().toShortString()));
            final String whatFile = file.toString();
            final List<BlockPos> centres = new ArrayList<>();
            for (int cx = (spawn.getX() >> 4) - 8; cx <= (spawn.getX() >> 4) + 8; cx++) {
                for (int cz = (spawn.getZ() >> 4) - 8; cz <= (spawn.getZ() >> 4) + 8; cz++) {
                    for (final VeinRecord v : LodeApi.veinsIn(level.getChunk(cx, cz))) {
                        if (s.veins().contains(v.ore())) {
                            centres.add(v.centre());
                        }
                    }
                }
            }
            final FakePlayer p = FakePlayerFactory.get(level, PROFILE);
            final Recorder rec = new Recorder();
            final DowsingServer.Sink before = Lode.dowsing().sink(rec);
            try {
                Lode.dowsing().forget(p);
                final BlockPos c = vein.centre();
                final double y = c.getY() + 40;
                for (final boolean over : new boolean[]{false, true}) {
                    final double x = c.getX() + 0.5 + (over ? 0 : s.over() + 1), z = c.getZ() + 0.5;
                    p.moveTo(x, y, z, 0.0F, 0.0F);
                    p.setItemInHand(InteractionHand.MAIN_HAND, rod(file));
                    rec.clear();
                    Lode.dowsing().update(p, true);
                    final Dowsing.Choice last = Lode.dowsing().lastSent(p);
                    final String what = whatFile + (over ? " in the vein's column" : " " + (s.over() + 1) + " columns off");
                    if (!rec.told.isEmpty()) {
                        bad.add(what + ": the action bar was told " + rec.told.stream().map(RodFlowTest::key).toList());
                    }
                    if (last == null || last.target() == null) {
                        bad.add(what + ": the client was handed none");
                        continue;
                    }
                    if (!rec.sent.isEmpty()) {
                        DowsePayload.handle(wire(rec.sent.get(rec.sent.size() - 1)));
                    }
                    final DowseState.Snapshot st = DowseState.get();
                    if (!centres.contains(st.target())) {
                        bad.add(what + ": the client was handed " + show(st.target()) + ", no vein of the rod's files");
                    } else if (over && !st.over()) {
                        bad.add(what + ": the client was handed " + show(st.target()) + ", not over");
                    } else if (!over && st.target().equals(c) && st.over()) {
                        bad.add(what + ": the client was handed the found vein " + show(c) + " as over");
                    }
                }
            } finally {
                Lode.dowsing().sink(before);
                Lode.dowsing().forget(p);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                DowsePayload.handle(DowsePayload.of(Dowsing.Choice.NONE));
            }
        }
        if (files == 0) {
            bad.add("no rod file outside lode_test is loaded");
        } else if (attunedRecipes == 0) {
            bad.add("no recipe gives a rod attuned to one of the pack's " + files + " rod file(s): the bare rod would be the only one to get");
        }
        note[0] = ": " + recipes + " rod recipe(s), " + attunedRecipes + " attuned to a pack rod file, " + files + " rod file(s)" + found;
        return bad.isEmpty() ? null : String.join("; ", bad);
    }
}
