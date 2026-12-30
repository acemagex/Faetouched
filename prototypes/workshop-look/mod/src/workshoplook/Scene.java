package workshoplook;

import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.workshop.CuttingEntity;
import dev.acemagex.cantrip.workshop.StandEntity;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.api.Part;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** The workshop as a player meets it: a staff on its stand, its page, a cut and its way to the staff, the stone, the book, and what an old station leaves. */
final class Scene {

    private static final int FLOOR = -60;
    private static final BlockPos STAND = at(-2), CUT = at(0), SECOND = at(2), STONE = at(5), BOOK = at(8), OLD = at(-5);
    private static final int USE = GLFW.GLFW_MOUSE_BUTTON_RIGHT, ATTACK = GLFW.GLFW_MOUSE_BUTTON_LEFT;

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();

    Scene(final Driver d) {
        this.d = d;
    }

    private static BlockPos at(final int x) {
        return new BlockPos(x, FLOOR, 0);
    }

    void script() {
        setup();
        if (System.getProperty("workshoplook.only", "").equals("setup")) return;
        d.command("fill -9 -61 -5 12 -61 6 minecraft:smooth_quartz");
        put(STAND, "staff_stand");
        put(CUT, "cutting_block");
        put(SECOND, "staff_stand");
        put(STONE, "attuning_stone");
        put(BOOK, "reading_stand");
        put(OLD, "staff_stand");
        d.command("cantrip learn all");
        d.command("cantrip forget cantrip_test:s7");
        stand();
        words();
        gem();
        page();
        cutting();
        sending();
        stone();
        book();
        old();
        shaders();
    }

    // ---- what sets the workshop up for the author ------------------------------------------------------------------------------

    /** The pack's own function, with the names of Cantrip's test content in the place of the pack's: what it gives must be there, and nothing twice. */
    private void setup() {
        d.server(() -> {
            try {
                final String text = Files.readString(Path.of(System.getProperty("workshoplook.function"))).replaceAll("faetouched:([fwnsl][0-9])\\b", "cantrip_test:$1")
                        .replaceAll("faetouched:cantrip_(raw_j[0-9]|spellbook|r1)", "minecraft:amethyst_shard").replace("faetouched:cantrip_", "cantrip:test_");
                final Path pack = Driver.server().getWorldPath(LevelResource.DATAPACK_DIR).resolve("look");
                Files.createDirectories(pack.resolve("data/look/function"));
                Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":48,\"description\":\"\"}}");
                Files.writeString(pack.resolve("data/look/function/workshop.mcfunction"), text);
            } catch (final IOException e) {
                throw new IllegalStateException(e);
            }
        });
        d.command("reload");
        d.ticks(100);
        d.command("give @s minecraft:stick");
        d.command("function look:workshop");
        d.ticks(20);
        there("with something in the hand the setup does nothing", () -> Driver.player().getMainHandItem().is(Items.STICK) && count("cantrip:test_staff_stand") == 0);
        empty();
        d.command("function look:workshop");
        d.ticks(60);
        d.server(() -> {
            final var staves = new java.util.ArrayList<StaffData>();
            for (int i = 0; i < 36; i++) if (Driver.player().getInventory().getItem(i).has(CantripItems.STAFF.get())) staves.add(data(Driver.player().getInventory().getItem(i)));
            final StaffData mine = data(Driver.player().getMainHandItem());
            Driver.check("the setup gives two staves: " + staves.size(), staves.size() == 2);
            Driver.check("the one in the hand is one's own, with its first face empty", mine.id().isPresent() && CantripItems.CASTER.get(Driver.player()).staff().equals(mine.id()) && gems(mine) == 3 && mine.faces().get(0).gem().isEmpty());
            Driver.check("the other is whole and nobody's", staves.stream().filter(s -> s != mine).allMatch(s -> gems(s) == 4 && s.wood().isPresent() && s.id().isEmpty()));
            for (final String one : List.of("cutting_block", "attuning_stone", "reading_stand")) Driver.check("the setup gives a " + one, count("cantrip:test_" + one) == 1);
            Driver.check("and two stands", count("cantrip:test_staff_stand") == 2);
            Driver.check("no staff lies about", Driver.player().serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, Driver.player().getBoundingBox().inflate(8)).isEmpty());
        });
        shoot("00-setup");
        empty();
    }

    private static int count(final String item) {
        return Driver.player().getInventory().countItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(item)));
    }

    private static long gems(final StaffData staff) {
        return staff.faces().stream().filter(f -> !f.gem().isEmpty()).count();
    }

    // ---- the staff stand --------------------------------------------------------------------------------------------------

    private void stand() {
        staff("frame cantrip_test:f2", "wood cantrip_test:w2", "glyph 1 cantrip_test:l4", "gem 1 cantrip_test:s4");
        before(SECOND, 0, 2.4);
        aim(() -> Vec3.atBottomCenterOf(SECOND).add(0, 0.12, 0.3));
        click(USE);
        staff("frame cantrip_test:f1", "wood cantrip_test:w1", "enchantment cantrip_test:n1", "glyph 1 cantrip_test:l1", "gem 1 cantrip_test:s3", "glyph 2 cantrip_test:l2", "gem 3 cantrip_test:s5", "glyph 4 cantrip_test:l3");
        before(STAND, 0, 2.4);
        aim(() -> Vec3.atBottomCenterOf(STAND).add(0, 0.12, 0.3));
        d.ticks(10);
        shoot("01-stand-empty-staff-in-hand");
        click(USE);
        there("a click on the block lays the staff on its stand", () -> !stand(STAND).staff().isEmpty() && Driver.player().getMainHandItem().isEmpty());
        there("so it did on the second", () -> !stand(SECOND).staff().isEmpty());
        for (int i = 0; i < 4; i++) {
            before(STAND, i, 2.4);
            aim(() -> Vec3.atBottomCenterOf(STAND).add(0, 1.3, 0));
            d.ticks(8);
            shoot("02-stand-from-" + List.of("south", "east", "north", "west").get(i));
        }
    }

    private void words() {
        before(STAND, 0, 2.4);
        for (final String part : List.of("head", "face_0", "shaft", "grip")) read(STAND, part, "03-words-" + part);
        aim(ring());
        d.ticks(15);
        d.client(() -> Driver.check("the ring is what is looked at: " + hovered(), hovered().equals("turn")));
        shoot("03-words-turn");
        before(STAND, 1, 2.4);
        final String[] seen = {""};
        for (final String part : List.of("face_1", "face_3")) {
            aim(part(STAND, part));
            d.ticks(3);
            d.client(() -> seen[0] = hovered());
            d.client(() -> Driver.check("from the east the socket that is met is one of the staff's: " + seen[0], seen[0].startsWith("face_") || seen[0].equals("head")));
        }
        d.ticks(12);
        shoot("03-words-from-the-east");
        before(STAND, 0, 2.4);
        aim(ring());
        click(USE);
        there("a click on the ring turns the staff", () -> !Driver.player().serverLevel().getBlockState(STAND).toString().contains("facing=south"));
        d.ticks(15);
        shoot("03-turned");
        for (int i = 0; i < 3; i++) {
            click(USE);
            d.ticks(4);
        }
        there("four times, and it stands as before", () -> Driver.player().serverLevel().getBlockState(STAND).toString().contains("facing=south"));
    }

    private void gem() {
        empty();
        d.command("cantrip gem cantrip_test:s1");
        before(STAND, 3, 2.4);                                                                 // the second face looks west

        aim(part(STAND, "face_1"));
        d.ticks(15);
        shoot("04-gem-in-hand");
        d.client(() -> Driver.check("the second face is what is looked at: " + hovered(), hovered().equals("face_1")));
        click(USE);
        d.ticks(5);
        there("a click sets the gem", () -> gem(STAND, 1) && Driver.player().getMainHandItem().isEmpty());
        d.ticks(10);
        shoot("04-gem-set");
        click(USE);
        d.ticks(5);
        there("a click with an empty hand takes it off", () -> !gem(STAND, 1) && !Driver.player().getMainHandItem().isEmpty());
        empty();
    }

    // ---- looking closer ------------------------------------------------------------------------------------------------------

    private void page() {
        before(STAND, 0, 2.4);
        aim(part(STAND, "shaft"));
        d.ticks(8);
        shoot("05-before");
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(3);
        shoot("05-page-gliding");
        d.ticks(20);
        shoot("05-page");
        sheet("05-page-looked-at");
        d.client(() -> Driver.wheel(-1));
        d.ticks(2);
        d.client(() -> Driver.wheel(-1));
        d.ticks(6);
        shoot("05-page-wheel");
        d.client(() -> Driver.check("a page that fits leaves the wheel to the hotbar", mc.player.getInventory().selected == 2));
        empty();
        aim(part(STAND, "face_0"));
        d.ticks(20);
        shoot("05-page-of-a-gem");
        before(STAND, 1, 2.4);
        aim(part(STAND, "head"));
        d.ticks(25);
        shoot("05-page-after-walking-east");
        d.client(() -> Driver.check("the sheet is there after walking round", standing()));
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(20);
        shoot("05-page-put-away");
        d.client(() -> Driver.check("the key puts the sheet away", !standing()));
        before(STAND, 0, 2.4);
        d.client(() -> sheets("SCREEN"));
        aim(part(STAND, "shaft"));
        d.ticks(5);
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(25);
        shoot("06-page-on-the-screen");
        d.key(GLFW.GLFW_KEY_M);
        d.client(() -> sheets("WORLD"));
        d.ticks(15);
        blocked("06");
    }

    /**
     * Words and page with a column of stone between them and the eye: the text must be there all the same. The player stands off the
     * staff's middle, so that the staff is seen past the column and what stands beside it is not.
     */
    private void blocked(final String name) {
        for (final int x : new int[] {-3, -1}) d.command("fill " + x + " " + FLOOR + " 1 " + x + " " + (FLOOR + 3) + " 1 minecraft:stone");
        aside(0.7);
        read(STAND, "shaft", name + "-words-behind-blocks");
        aside(-0.7);
        aim(part(STAND, "shaft"));
        d.ticks(5);
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(25);
        d.client(() -> Driver.check(name + ": the sheet stands behind the column", standing()));
        shoot(name + "-page-behind-blocks");
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(15);
        for (final int x : new int[] {-3, -1}) d.command("fill " + x + " " + FLOOR + " 1 " + x + " " + (FLOOR + 3) + " 1 minecraft:air");
    }

    /** South of the stand, so many blocks to the right of its middle. */
    private void aside(final double right) {
        d.command("tp @s " + (STAND.getX() + 0.5 + right) + " " + FLOOR + " " + (STAND.getZ() + 0.5 + 2.4) + " 180 10");
        d.ticks(6);
    }

    /** Turns the head to the page, as a reader does, and stays there for longer than the view waits for one who looks at nothing. */
    private void sheet(final String name) {
        d.client(() -> Driver.check(name + ": the sheet stands", standing()));
        d.client(() -> turn(mc.player.getYRot() - 7, mc.player.getXRot()));
        d.ticks(50);
        d.client(() -> Driver.check(name + ": it stays while it is looked at, and no part is: " + hovered(), standing()));
        shoot(name);
    }

    /** Whether Heddle shows a sheet of Helve's now. */
    private static boolean standing() {
        try {
            final Object scenes = HeddleClientApi.scenes();
            final var field = scenes.getClass().getDeclaredField("shown");
            field.setAccessible(true);
            return ((java.util.Map<?, ?>) field.get(scenes)).keySet().stream().anyMatch(k -> k.toString().contains("helve:page"));
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sheets(final String to) {
        try {
            final Class<?> config = Class.forName("dev.acemagex.helve.client.ClientConfig");
            final var field = config.getDeclaredField("PAGE");
            field.setAccessible(true);
            final Object value = field.get(null);
            for (final Object o : Class.forName("dev.acemagex.helve.client.ClientConfig$Sheet").getEnumConstants()) {
                if (((Enum<?>) o).name().equals(to)) value.getClass().getMethod("set", Object.class).invoke(value, o);
            }
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- the cutting block, and a gem's way --------------------------------------------------------------------------------------

    private void cutting() {
        empty();
        d.command("give @s minecraft:amethyst_shard 8");
        before(CUT, 0, 2.2);
        aim(() -> Vec3.atBottomCenterOf(CUT).add(-0.3, 0.75, -0.3));
        d.ticks(5);
        click(USE);
        there("raw gems lie on the block", () -> cut().raw().getCount() == 8);
        empty();
        d.ticks(15);
        aim(() -> Vec3.atBottomCenterOf(CUT).add(0, 1.2, 0));
        d.ticks(5);
        shoot("07-arc");
        aim(cutTo("cantrip_test:s1"));
        d.ticks(15);
        shoot("07-arc-a-cut");
        aim(notFound());
        d.ticks(15);
        shoot("07-arc-not-found");
        aim(cutTo("cantrip_test:s1"));
        d.ticks(5);
        d.client(() -> Driver.button(USE, true));
        d.ticks(10);
        shoot("07-arc-holding");
        d.ticks(20);
        d.client(() -> Driver.button(USE, false));
        d.ticks(5);
        there("a held press cuts one gem", () -> cut().tray().getCount() == 1 && cut().raw().getCount() == 7);
        aim(part(CUT, "tray"));
        d.ticks(15);
        shoot("07-tray");
    }

    private void sending() {
        aim(part(CUT, "send"));
        d.ticks(15);
        shoot("08-arrow");
        d.client(() -> Driver.check("the arrow is what is looked at: " + hovered(), hovered().equals("send")));
        click(ATTACK);
        d.ticks(12);
        shoot("08-arrow-to-another-place");
        d.client(() -> Driver.button(USE, true));
        for (int i = 1; i <= 6; i++) {
            d.ticks(1);
            shoot("08-flight-" + i);
        }
        d.client(() -> Driver.button(USE, false));
        d.ticks(20);
        there("the gem has left the tray and is on a staff", () -> cut().tray().isEmpty() && (gem(STAND, 1) || gem(STAND, 3) || gem(SECOND, 1) || gem(SECOND, 2) || gem(SECOND, 3)));
        shoot("08-arrived");
    }

    // ---- the attuning stone and the reading stand ----------------------------------------------------------------------------------

    private void stone() {
        empty();
        before(SECOND, 0, 2.4);
        aim(part(SECOND, "shaft"));
        d.ticks(5);
        click(USE);
        there("a click with an empty hand takes the staff", () -> stand(SECOND).staff().isEmpty() && !Driver.player().getMainHandItem().isEmpty());
        before(STONE, 0, 2.2);
        aim(part(STONE, "stone"));
        d.ticks(15);
        shoot("09-stone");
        d.client(() -> Driver.button(USE, true));
        d.ticks(10);
        shoot("09-stone-holding");
        d.ticks(20);
        d.client(() -> Driver.button(USE, false));
        d.ticks(15);
        shoot("09-stone-attuned");
        there("a held press makes the staff one's own", () -> {
            final var mine = CantripItems.CASTER.get(Driver.player()).staff();
            return mine.isPresent() && data(Driver.player().getMainHandItem()).id().equals(mine);
        });
        empty();
    }

    private void book() {
        before(BOOK, 0, 1.9);
        aim(() -> Vec3.atBottomCenterOf(BOOK).add(0, 0.9, 0));
        d.ticks(8);
        shoot("10-book");
        read(BOOK, "right", "10-book-right");
        click(USE);
        d.ticks(12);
        shoot("10-book-turned");
        read(BOOK, "mark_1", "10-book-bookmark");
        click(USE);
        d.ticks(10);
        aim(part(BOOK, "left"));
        d.ticks(5);
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(25);
        shoot("10-book-page");
        sheet("10-book-page-looked-at");
        aim(part(BOOK, "right"));
        d.ticks(8);
        click(USE);
        d.ticks(15);
        shoot("10-book-page-of-the-next-leaf");
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(15);
    }

    // ---- what an old station leaves ----------------------------------------------------------------------------------------------------

    private void old() {
        staff("frame cantrip_test:f1", "wood cantrip_test:w2", "glyph 1 cantrip_test:l1", "gem 1 cantrip_test:s1");
        d.server(() -> {
            // as a station saved it, two staves and the raw gems, and the block's own type as the stand that takes over finds it
            final var level = Driver.player().serverLevel();
            final NonNullList<ItemStack> lay = NonNullList.withSize(3, ItemStack.EMPTY);
            lay.set(0, Driver.player().getMainHandItem().copy());
            lay.set(1, lay.get(0).copy());
            lay.get(1).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("The other staff"));
            lay.set(2, new ItemStack(Items.AMETHYST_SHARD, 5));
            final CompoundTag tag = ContainerHelper.saveAllItems(new CompoundTag(), lay, level.registryAccess());
            tag.putString("id", "cantrip:workstation");
            final BlockState state = level.getBlockState(OLD);
            final BlockEntity be = BlockEntity.loadStatic(OLD, state, tag, level.registryAccess());
            Driver.check("a station's save can be read by a stand", be instanceof StandEntity);
            if (be != null) level.setBlockEntity(be);
        });
        empty();
        before(OLD, 0, 2.4);
        aim(() -> Vec3.atBottomCenterOf(OLD).add(0, 0.9, 0));
        d.ticks(10);
        shoot("11-remains");
        there("the staff stands, and the rest lies at its foot", () -> !stand(OLD).staff().isEmpty() && stand(OLD).remains().size() == 2);
        read(OLD, "remains", "11-remains-words");
        click(USE);
        d.ticks(8);
        there("a click gives all of it, once", () -> stand(OLD).remains().isEmpty() && Driver.player().getInventory().contains(s -> s.getHoverName().getString().equals("The other staff")) && Driver.player().getInventory().countItem(Items.AMETHYST_SHARD) == 5);
        shoot("11-remains-taken");
        empty();
    }

    private void shaders() {
        d.client(() -> Driver.shaders(true));
        d.ticks(100);
        before(STAND, 0, 2.4);
        read(STAND, "face_0", "12-shader-words");
        aim(part(STAND, "shaft"));
        d.ticks(5);
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(30);
        shoot("12-shader-page");
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(15);
        blocked("12-shader");
        before(CUT, 0, 2.2);
        d.ticks(25);
        aim(notFound());
        d.ticks(20);
        shoot("12-shader-arc");
        before(BOOK, 0, 1.9);
        aim(part(BOOK, "left"));
        d.ticks(8);
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(30);
        shoot("12-shader-book-page");
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------------------------

    private void put(final BlockPos at, final String block) {
        d.command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " cantrip:test_" + block + "[facing=south]");
    }

    /** A staff made in the hand, by the commands that the pack's own test staves use. */
    private void staff(final String... parts) {
        empty();
        d.command("give @s cantrip:test_staff");
        d.command("cantrip attune");
        for (final String p : parts) d.command("cantrip set " + p);
        d.ticks(5);
    }

    /** Stands the player before a block: 0 south of it, 1 east, 2 north, 3 west. */
    private void before(final BlockPos at, final int side, final double far) {
        final double x = at.getX() + 0.5 + (side == 1 ? far : side == 3 ? -far : 0), z = at.getZ() + 0.5 + (side == 0 ? far : side == 2 ? -far : 0);
        d.command("tp @s " + x + " " + FLOOR + " " + z + " " + new int[] {180, 90, 0, -90}[side] + " 10");
        d.ticks(6);
    }

    /** Nothing in the bag, and the first place of the hotbar in the hand. */
    private void empty() {
        d.server(() -> Driver.player().getInventory().clearContent());
        d.client(() -> mc.player.getInventory().selected = 0);
        d.ticks(3);
    }

    private void aim(final Supplier<Vec3> at) {
        d.client(() -> {
            final Vec3 way = at.get().subtract(mc.player.getEyePosition());
            turn((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        });
        d.ticks(2);
    }

    private void turn(final float yaw, final float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
    }

    private void click(final int button) {
        d.client(() -> Driver.button(button, true));
        d.ticks(2);
        d.client(() -> Driver.button(button, false));
        d.ticks(3);
    }

    /** Looks at a part until its words have come, and keeps the picture. */
    private void read(final BlockPos at, final String part, final String name) {
        aim(part(at, part));
        d.ticks(15);
        d.client(() -> Driver.check(name + ": the part looked at is " + hovered(), hovered().equals(part)));
        shoot(name);
    }

    private void shoot(final String name) {
        d.client(() -> Driver.shot(name));
    }

    private static java.util.Optional<ClientHover> hover() {
        return HeddleClientApi.picks().hovered();
    }

    private static String hovered() {
        return hover().map(ClientHover::volume).orElse("nothing");
    }

    private void there(final String what, final BooleanSupplier holds) {
        d.server(() -> Driver.check(what, holds.getAsBoolean()));
    }

    /** The middle of a part, asked of the server's own block, as the client is told of it. One that isn't there fails a check, and the scene goes on. */
    private Supplier<Vec3> part(final BlockPos at, final String key) {
        return () -> Driver.server().submit(() -> {
            final BlockEntity be = Driver.player().serverLevel().getBlockEntity(at);
            final java.util.TreeSet<String> there = new java.util.TreeSet<>();
            try {
                final Method m = be.getClass().getDeclaredMethod("parts");
                m.setAccessible(true);
                for (final Object o : (List<?>) m.invoke(be)) {
                    if (o instanceof final Part p && p.key().equals(key)) return p.box().getCenter().add(Vec3.atBottomCenterOf(at));
                    if (o instanceof final Part p) there.add(p.key());
                }
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            Driver.check("a part " + key + " is at " + at.toShortString() + ", where there are " + there, false);
            return Vec3.atBottomCenterOf(at).add(0, 0.9, 0);
        }).join();
    }

    /** The near edge of the ring at the stand's foot: its middle lies behind the grip. */
    private Supplier<Vec3> ring() {
        final Supplier<Vec3> middle = part(STAND, "turn");
        return () -> middle.get().add(0, 0, 0.28);
    }

    /** Asked on the server's own thread: from another one its world names no block entity. */
    private static Supplier<Vec3> asked(final Supplier<Vec3> what) {
        return () -> Driver.server().submit(what).join();
    }

    /** The mark of a cut on the arc that the server has laid for the player. */
    private static Supplier<Vec3> cutTo(final String spell) {
        return asked(() -> {
            final var arc = cut().arc(Driver.player());
            final var part = arc.flatMap(a -> a.part(net.minecraft.resources.ResourceLocation.parse(spell)));
            if (part.isEmpty()) Driver.check("the arc shows the cut to " + spell, false);
            return part.map(p -> mark(p.charAt(p.length() - 1) - '0' - (arc.get().size() - 1) / 2.0)).orElse(mark(0));
        });
    }

    /** The last mark, which counts the cuts not found yet. */
    private static Supplier<Vec3> notFound() {
        return asked(() -> mark(cut().arc(Driver.player()).map(a -> (a.size() - 1) / 2.0).orElse(0.0)));
    }

    /** A place of the arc over the cutting block, counted from its middle to the right: as CuttingShape lays it out. */
    private static Vec3 mark(final double from) {
        return Vec3.atBottomCenterOf(CUT).add(from * 0.34, 1.35 - 0.03 * from * from, 0);
    }

    private static StandEntity stand(final BlockPos at) {
        return (StandEntity) Driver.player().serverLevel().getBlockEntity(at);
    }

    private static CuttingEntity cut() {
        return (CuttingEntity) Driver.player().serverLevel().getBlockEntity(CUT);
    }

    private static StaffData data(final ItemStack staff) {
        return staff.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
    }

    private static boolean gem(final BlockPos at, final int face) {
        return !data(stand(at).staff()).faces().get(face).gem().isEmpty();
    }
}
