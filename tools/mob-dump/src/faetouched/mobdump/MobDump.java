package faetouched.mobdump;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Faetouched mob dump (B-042, prototypes/mobs/spec-mob-dump.md). A one-off,
 * client-only tool: /mobdump [filter] renders every living entity type into a
 * recording buffer and writes minecraft/local/visualizer/mobs/ for the pack
 * visualizer's Mobs tab. Never left in the pack.
 */
@Mod(value = MobDump.MODID, dist = Dist.CLIENT)
public final class MobDump {
    public static final String MODID = "faetouched_mobdump";

    static final int IDLE_FRAMES = 40;
    static final int WALK_FRAMES = 40;
    /**
     * The walk step per frame: two full cycles of the usual leg formula cos(limbSwing * 0.6662)
     * in 40 frames, so the clip loops seamlessly (the analyst's check, 2026-11-22). WalkAnimationState
     * advances position by its speed on each update, so the step is the speed.
     */
    static final float WALK_STEP = (float) (2 * (2 * Math.PI / 0.6662) / WALK_FRAMES);

    private static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder().serializeNulls().serializeSpecialFloatingPointValues().create();
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private final Deque<EntityType<?>> queue = new ArrayDeque<>();
    private final Map<String, Map<String, Object>> results = new LinkedHashMap<>();
    private Path outDir;
    private boolean merge;
    private int done;
    private int total;
    /** The entity being rendered right now, whose name tag is suppressed. */
    private Entity current;

    public MobDump(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, this::onCommands);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, this::onTick);
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, this::onNameTag);
    }

    private void onCommands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("mobdump")
                .executes(c -> start(c.getSource(), null))
                .then(Commands.argument("filter", StringArgumentType.greedyString())
                        .executes(c -> start(c.getSource(), StringArgumentType.getString(c, "filter")))));
    }

    /** Non-Mob living renderers draw a name tag even without a custom name: keep it out of the mesh. */
    private void onNameTag(RenderNameTagEvent e) {
        if (current != null && e.getEntity() == current) e.setCanRender(TriState.FALSE);
    }

    private int start(CommandSourceStack src, String filter) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            src.sendFailure(Component.literal("mobdump: open a world first"));
            return 0;
        }
        if (!queue.isEmpty()) {
            src.sendFailure(Component.literal("mobdump: already running (" + done + "/" + total + ")"));
            return 0;
        }
        outDir = mc.gameDirectory.toPath().resolve("local").resolve("visualizer").resolve("mobs");
        results.clear();
        merge = filter != null;
        // The filter is one or more entity IDs or namespaces, separated by spaces.
        List<String> wanted = filter == null ? List.of() : List.of(filter.trim().split("\\s+"));
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            if (filter == null || wanted.stream().anyMatch(w -> id.equals(w) || id.startsWith(w + ":"))) queue.add(type);
        }
        done = 0;
        total = queue.size();
        src.sendSuccess(() -> Component.literal("mobdump: " + total + " entity types queued, one per tick (keep the game unpaused)"), false);
        return 1;
    }

    private void onTick(ClientTickEvent.Post e) {
        if (queue.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            queue.clear();
            return;
        }
        // GeckoLib's animation time stands still while paused: wait rather than record frozen frames.
        if (mc.isPaused()) return;
        EntityType<?> type = queue.poll();
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        Map<String, Object> r = new LinkedHashMap<>();
        try {
            dumpOne(mc, type, id, r);
        } catch (Throwable t) {
            r.put("error", t.toString());
            LOG.warn("mobdump: {} failed", id, t);
        } finally {
            current = null;
        }
        results.put(id, r);
        done++;
        if (done % 50 == 0) {
            mc.player.displayClientMessage(Component.literal("mobdump: " + done + "/" + total), true);
            writeIndex(mc, false);
        }
        if (queue.isEmpty()) writeIndex(mc, true);
    }

    private void writeIndex(Minecraft mc, boolean last) {
        try {
            Path index = outDir.resolve("index.json");
            Map<String, Object> entities = new LinkedHashMap<>();
            // A filtered run adds to the last full index instead of replacing it.
            if (merge && Files.exists(index)) {
                Object old = GSON.fromJson(Files.readString(index), Object.class);
                if (old instanceof Map<?, ?> m && m.get("entities") instanceof Map<?, ?> ents) {
                    for (Map.Entry<?, ?> en : ents.entrySet()) entities.put(String.valueOf(en.getKey()), en.getValue());
                }
            }
            entities.putAll(results);
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("dumpedAt", Instant.now().toString());
            root.put("complete", last);
            root.put("entities", entities);
            Files.createDirectories(outDir);
            Files.writeString(index, GSON.toJson(root), StandardCharsets.UTF_8);
            if (last) {
                long meshes = results.values().stream().filter(m -> m.containsKey("mesh")).count();
                long errors = results.values().stream().filter(m -> m.containsKey("error") || m.containsKey("meshError")).count();
                mc.player.displayClientMessage(Component.literal("mobdump: done, " + results.size() + " types, " + meshes + " meshes, " + errors + " with errors -> " + outDir), false);
            }
        } catch (Exception ex) {
            // Never let a write error escape the tick listener (it would crash the client mid-run).
            LOG.warn("mobdump: writing index.json failed", ex);
            mc.player.displayClientMessage(Component.literal("mobdump: writing index.json failed: " + ex), false);
        }
    }

    // --- One entity type -------------------------------------------------------------------

    private static final Object[][] STATS = {
            {"max_health", Attributes.MAX_HEALTH}, {"armor", Attributes.ARMOR}, {"armor_toughness", Attributes.ARMOR_TOUGHNESS},
            {"attack_damage", Attributes.ATTACK_DAMAGE}, {"movement_speed", Attributes.MOVEMENT_SPEED}, {"flying_speed", Attributes.FLYING_SPEED},
            {"follow_range", Attributes.FOLLOW_RANGE}, {"knockback_resistance", Attributes.KNOCKBACK_RESISTANCE}, {"scale", Attributes.SCALE},
    };

    /** Each section catches its own errors, so the facts gathered before a failure survive. */
    @SuppressWarnings("unchecked")
    private void dumpOne(Minecraft mc, EntityType<?> type, String id, Map<String, Object> r) {
        r.put("name", type.getDescription().getString());
        r.put("category", type.getCategory().getName());
        r.put("width", type.getWidth());
        r.put("height", type.getHeight());
        Entity entity = type.create(mc.level);
        if (entity == null) {
            r.put("error", "EntityType.create returned null");
            return;
        }
        if (!(entity instanceof LivingEntity living)) {
            r.put("living", false);
            return;
        }
        r.put("living", true);
        r.put("mob", entity instanceof Mob);

        List<String> flags = new ArrayList<>();
        if (entity instanceof Mob) flags.add("Mob");
        if (entity instanceof Enemy) flags.add("Enemy");
        if (entity instanceof Animal) flags.add("Animal");
        if (entity instanceof WaterAnimal) flags.add("Water animal");
        if (entity instanceof FlyingMob) flags.add("Flying");
        if (type.fireImmune()) flags.add("Fire immune");
        try {
            if (entity instanceof EnderDragon || entity instanceof WitherBoss || isBossLike(entity)) flags.add("Boss");
        } catch (Throwable t) {
            r.put("bossCheckError", t.toString());
        }
        r.put("flags", flags);

        try {
            Map<String, Object> stats = new LinkedHashMap<>();
            for (Object[] s : STATS) {
                Holder<Attribute> attr = (Holder<Attribute>) s[1];
                if (living.getAttributes().hasAttribute(attr)) stats.put((String) s[0], living.getAttributeBaseValue(attr));
            }
            r.put("stats", stats);
        } catch (Throwable t) {
            r.put("statsError", t.toString());
        }

        // moveTo also sets the previous-position fields (setPos leaves them at 0, which reads as a huge jump).
        // At partial tick 0 the renderer reads only the ...O rotation fields, so those are set too.
        entity.moveTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0f, 0f);
        living.yBodyRot = 0f;
        living.yBodyRotO = 0f;
        living.yHeadRot = 0f;
        living.yHeadRotO = 0f;
        living.xRotO = 0f;
        entity.yRotO = 0f;
        entity.setInvisible(false);
        entity.tickCount = 0;
        // Piglins and hoglins shake outside the Nether (isConverting, read by the renderer's isShaking), which
        // swung every captured frame side to side; isConverting is false for a mob with no AI.
        if (entity instanceof AbstractPiglin || entity instanceof Hoglin) ((Mob) entity).setNoAi(true);

        EntityRenderer<? super Entity> renderer = (EntityRenderer<? super Entity>) mc.getEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) {
            r.put("meshError", "no renderer registered");
            return;
        }
        r.put("renderer", renderer.getClass().getName());
        if (renderer instanceof LivingEntityRenderer<?, ?> lr) {
            // Citadel shows only here: Alex's renderers extend vanilla MobRenderer, their models AdvancedEntityModel.
            try {
                List<String> chain = new ArrayList<>();
                for (Class<?> c = lr.getModel().getClass(); c != null && c != Object.class; c = c.getSuperclass()) chain.add(c.getName());
                r.put("model", chain);
            } catch (Throwable t) {
                r.put("modelError", t.toString());
            }
        }
        try {
            ResourceLocation tex = renderer.getTextureLocation(entity);
            if (tex != null) r.put("texture", tex.toString());
        } catch (Throwable t) {
            r.put("textureError", t.toString());
        }
        Map<String, Object> geo = geckoLib(renderer, entity);
        if (geo != null) r.put("geckolib", geo);

        try {
            current = entity;
            Map<String, Object> mesh = capture(mc, renderer, living, id);
            if (mesh != null) r.put("mesh", mesh);
            else r.put("meshError", "the renderer drew nothing");
        } catch (Throwable t) {
            r.put("meshError", t.toString());
            LOG.warn("mobdump: {} capture failed", id, t);
        }
    }

    /** Mobs with a boss bar field, by type name, so mods' bosses count without compiling against them. */
    private static boolean isBossLike(Entity e) {
        for (Class<?> c = e.getClass(); c != null && c != Entity.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (f.getType().getName().equals("net.minecraft.server.level.ServerBossEvent")) return true;
            }
        }
        return false;
    }

    /** GeckoLib's model, texture and animation resources, through reflection (no compile dependency). */
    private static Map<String, Object> geckoLib(Object renderer, Entity entity) {
        boolean geo = false;
        for (Class<?> c = renderer.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("software.bernie.geckolib.renderer.GeoEntityRenderer")) {
                geo = true;
                break;
            }
        }
        if (!geo) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            Object model = renderer.getClass().getMethod("getGeoModel").invoke(renderer);
            for (String[] p : new String[][]{{"model", "getModelResource"}, {"texture", "getTextureResource"}, {"animation", "getAnimationResource"}}) {
                Object rl = callResource(model, p[1], entity, renderer);
                if (rl != null) out.put(p[0], rl.toString());
            }
            Object fallbacks = callResource(model, "getAnimationResourceFallbacks", entity, renderer);
            if (fallbacks instanceof Object[] arr && arr.length > 0) {
                List<String> list = new ArrayList<>();
                for (Object o : arr) list.add(String.valueOf(o));
                out.put("animationFallbacks", list);
            }
        } catch (Throwable t) {
            out.put("error", t.toString());
        }
        return out;
    }

    private static Object callResource(Object model, String name, Entity entity, Object renderer) {
        // The two-argument form (animatable, renderer) first, as GeckoLib's own render does; then the one-argument one.
        for (Method m : model.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != 2) continue;
            try {
                return m.invoke(model, entity, renderer);
            } catch (Throwable ignored) {
            }
        }
        for (Method m : model.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != 1) continue;
            try {
                return m.invoke(model, entity);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // --- Capture ---------------------------------------------------------------------------

    private static final Pattern TEXTURE = Pattern.compile("texture\\[Optional\\[([a-z0-9_.-]+:[a-z0-9_./-]+)\\]");
    private static final Pattern NAME = Pattern.compile("^RenderType\\[([^:\\]]+)");

    /** One render pass: vertices in draw order, grouped by render type. */
    static final class Pass implements MultiBufferSource {
        final List<Rec> groups = new ArrayList<>();
        Rec current;

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            // Consecutive calls with one render type keep one run, so the layout matches frame to frame.
            if (current != null && current.type == type) return current;
            current = new Rec(type);
            groups.add(current);
            return current;
        }

        int vertexCount() {
            int n = 0;
            for (Rec g : groups) n += g.count();
            return n;
        }

        String layout() {
            StringBuilder b = new StringBuilder();
            for (Rec g : groups) b.append(g.type).append('#').append(g.count()).append(';');
            return b.toString();
        }

        float[] positions() {
            float[] out = new float[vertexCount() * 3];
            int o = 0;
            for (Rec g : groups) {
                System.arraycopy(g.pos, 0, out, o, g.count() * 3);
                o += g.count() * 3;
            }
            return out;
        }
    }

    /** Records position, colour and UV0 per vertex; everything else is ignored. */
    static final class Rec implements VertexConsumer {
        final RenderType type;
        float[] pos = new float[96];
        float[] uv = new float[64];
        int[] col = new int[32];
        int n = -1;

        Rec(RenderType type) {
            this.type = type;
        }

        int count() {
            return n + 1;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            n++;
            if (n * 3 + 3 > pos.length) {
                pos = Arrays.copyOf(pos, pos.length * 2);
                uv = Arrays.copyOf(uv, uv.length * 2);
                col = Arrays.copyOf(col, col.length * 2);
            }
            pos[n * 3] = x;
            pos[n * 3 + 1] = y;
            pos[n * 3 + 2] = z;
            col[n] = 0xFFFFFFFF;
            uv[n * 2] = 0f;
            uv[n * 2 + 1] = 0f;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            if (n >= 0) col[n] = (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (n >= 0) {
                uv[n * 2] = u;
                uv[n * 2 + 1] = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private static Pass render(EntityRenderer<? super Entity> renderer, LivingEntity e) {
        Pass p = new Pass();
        renderer.render(e, 0f, 0f, new PoseStack(), p, LightTexture.FULL_BRIGHT);
        return p;
    }

    /** One output group: a run of vertices (by index into frame 0) with one texture and render type. */
    record OutGroup(String texture, String renderType, String mode, int[] verts) {
    }

    private Map<String, Object> capture(Minecraft mc, EntityRenderer<? super Entity> renderer, LivingEntity e, String id) throws IOException {
        List<float[]> frames = new ArrayList<>();
        List<Map<String, Object>> clips = new ArrayList<>();

        // Idle: time passes, standing still.
        e.walkAnimation.setSpeed(0f);
        e.walkAnimation.update(0f, 1f);
        e.setDeltaMovement(Vec3.ZERO);
        Pass first = null;
        List<float[]> idle = new ArrayList<>();
        int idleCut = -1;
        for (int f = 0; f < IDLE_FRAMES; f++) {
            e.tickCount = f;
            Pass p = render(renderer, e);
            if (first == null) {
                if (p.vertexCount() == 0) return null;
                first = p;
            } else if (!p.layout().equals(first.layout())) {
                idleCut = f;
                break;
            }
            idle.add(p.positions());
        }
        // A clip whose frames never change is stored as one frame.
        boolean idleStatic = idle.stream().allMatch(fr -> Arrays.equals(fr, idle.get(0)));
        if (idleStatic) idle.subList(1, idle.size()).clear();
        frames.addAll(idle);
        Map<String, Object> idleClip = clip("idle", idle.size(), idleStatic);
        if (idleCut >= 0) idleClip.put("truncatedAt", idleCut);
        clips.add(idleClip);

        // Walk: the limb swing advances WALK_STEP per frame; a small forward motion for mods that test velocity.
        e.walkAnimation.setSpeed(WALK_STEP);
        e.setDeltaMovement(0, 0, 0.1);
        List<float[]> walk = new ArrayList<>();
        List<Float> swing = new ArrayList<>();
        int walkCut = -1;
        for (int f = 0; f < WALK_FRAMES; f++) {
            e.tickCount = IDLE_FRAMES + f;
            e.walkAnimation.update(WALK_STEP, 1f);
            Pass p = render(renderer, e);
            if (!p.layout().equals(first.layout())) {
                walkCut = f;
                break;
            }
            walk.add(p.positions());
            swing.add(e.walkAnimation.position(0f));
        }
        e.setDeltaMovement(Vec3.ZERO);
        boolean walkStatic = !walk.isEmpty() && walk.stream().allMatch(fr -> Arrays.equals(fr, walk.get(0)));
        if (walkStatic) walk.subList(1, walk.size()).clear();
        if (!walk.isEmpty()) {
            frames.addAll(walk);
            Map<String, Object> c = clip("walk", walk.size(), walkStatic);
            if (walkCut >= 0) c.put("truncatedAt", walkCut);
            c.put("limbSwing", swing.isEmpty() ? null : List.of(swing.get(0), swing.get(swing.size() - 1)));
            clips.add(c);
        }

        // Groups: one per render-type run; atlas runs (block models: a snow golem's pumpkin, a held item)
        // are split by sprite, with their UVs made sprite-local, so each part has a texture file.
        int n = first.vertexCount();
        float[] uv = new float[n * 2];
        int[] col = new int[n];
        int base = 0;
        List<OutGroup> out = new ArrayList<>();
        for (Rec g : first.groups) {
            int count = g.count();
            System.arraycopy(g.uv, 0, uv, base * 2, count * 2);
            System.arraycopy(g.col, 0, col, base, count);
            String s = g.type.toString();
            Matcher t = TEXTURE.matcher(s);
            String tex = t.find() ? t.group(1) : null;
            Matcher nm = NAME.matcher(s);
            String rt = nm.find() ? nm.group(1) : (s.length() > 60 ? s.substring(0, 60) : s);
            String mode = g.type.mode().name();
            if (tex != null && tex.contains(":textures/atlas/") && count % 4 == 0) {
                out.addAll(splitAtlas(mc, tex, rt, mode, base, count, uv));
            } else {
                int[] verts = new int[count];
                for (int i = 0; i < count; i++) verts[i] = base + i;
                out.add(new OutGroup(tex, rt, mode, verts));
            }
            base += count;
        }

        // The file: header, then UV0 and colours, then positions per frame, all in output-group order.
        ByteBuffer buf = ByteBuffer.allocate(12 + n * 12 + frames.size() * n * 12).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 'M').put((byte) 'O').put((byte) 'B').put((byte) '1').putInt(n).putInt(frames.size());
        for (OutGroup g : out) for (int v : g.verts()) buf.putFloat(uv[v * 2]).putFloat(uv[v * 2 + 1]);
        for (OutGroup g : out) for (int v : g.verts()) buf.putInt(col[v]);
        for (float[] fr : frames) for (OutGroup g : out) for (int v : g.verts()) buf.putFloat(fr[v * 3]).putFloat(fr[v * 3 + 1]).putFloat(fr[v * 3 + 2]);

        int colon = id.indexOf(':');
        String file = id.substring(0, colon) + "/" + id.substring(colon + 1) + ".bin";
        Path dest = outDir.resolve(file);
        Files.createDirectories(dest.getParent());
        try (OutputStream os = Files.newOutputStream(dest)) {
            os.write(buf.array(), 0, buf.position());
        }

        List<Map<String, Object>> groups = new ArrayList<>();
        int start = 0;
        for (OutGroup g : out) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("texture", g.texture());
            m.put("renderType", g.renderType());
            m.put("mode", g.mode());
            m.put("start", start);
            m.put("count", g.verts().length);
            start += g.verts().length;
            groups.add(m);
        }
        Map<String, Object> mesh = new LinkedHashMap<>();
        mesh.put("file", file);
        mesh.put("vertexCount", n);
        mesh.put("groups", groups);
        mesh.put("clips", clips);
        return mesh;
    }

    /** Splits an atlas run into one group per sprite (by each quad's UV centre); rewrites those UVs to 0..1 in the sprite. */
    private static List<OutGroup> splitAtlas(Minecraft mc, String atlasTex, String rt, String mode, int base, int count, float[] uv) {
        TextureAtlas atlas = mc.getModelManager().getAtlas(ResourceLocation.parse(atlasTex));
        Map<String, List<Integer>> bySprite = new LinkedHashMap<>();
        for (int q = 0; q < count / 4; q++) {
            float cu = 0, cv = 0;
            for (int k = 0; k < 4; k++) {
                cu += uv[(base + q * 4 + k) * 2];
                cv += uv[(base + q * 4 + k) * 2 + 1];
            }
            cu /= 4;
            cv /= 4;
            TextureAtlasSprite hit = null;
            for (TextureAtlasSprite s : atlas.getTextures().values()) {
                if (cu >= s.getU0() && cu <= s.getU1() && cv >= s.getV0() && cv <= s.getV1()) {
                    hit = s;
                    break;
                }
            }
            String key;
            if (hit != null) {
                ResourceLocation name = hit.contents().name();
                key = name.getNamespace() + ":textures/" + name.getPath() + ".png";
                float du = hit.getU1() - hit.getU0(), dv = hit.getV1() - hit.getV0();
                for (int k = 0; k < 4; k++) {
                    int v = base + q * 4 + k;
                    uv[v * 2] = du == 0 ? 0 : (uv[v * 2] - hit.getU0()) / du;
                    uv[v * 2 + 1] = dv == 0 ? 0 : (uv[v * 2 + 1] - hit.getV0()) / dv;
                }
            } else key = atlasTex;
            bySprite.computeIfAbsent(key, k -> new ArrayList<>()).add(q);
        }
        List<OutGroup> out = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> en : bySprite.entrySet()) {
            int[] verts = new int[en.getValue().size() * 4];
            int i = 0;
            for (int q : en.getValue()) for (int k = 0; k < 4; k++) verts[i++] = base + q * 4 + k;
            out.add(new OutGroup(en.getKey(), rt, mode, verts));
        }
        return out;
    }

    private static Map<String, Object> clip(String name, int frames, boolean still) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("frames", frames);
        if (still) m.put("still", true);
        return m;
    }
}
