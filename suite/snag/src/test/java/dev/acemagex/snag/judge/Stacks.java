package dev.acemagex.snag.judge;

import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Stacks as the pack really showed them (recorded on 2026-12-23), cut down to the lines that matter, and hitches made of them. */
final class Stacks {

    static final long MS = 1_000_000L;

    static final Map<String, String> MODS = Map.of("flywheel", "Flywheel", "create", "Create", "journeymap", "JourneyMap", "kubejs", "KubeJS", "immersive_portals_core", "Immersive Portals",
            "neruina", "Neruina", "c2me_base", "C2ME", "modernfix", "ModernFix", "gases", "Gases & Co");

    static final Names NAMES = new Names() {
        @Override
        public String modOf(final String module) {
            return "rhino".equals(module) ? "kubejs" : MODS.containsKey(module) ? module : null;
        }

        @Override
        public boolean isMod(final String id) {
            return MODS.containsKey(id);
        }

        @Override
        public String nameOf(final String mod) {
            return MODS.getOrDefault(mod, mod);
        }

        @Override
        public String broughtBy(final String mod) {
            return "flywheel".equals(mod) ? "create" : null;
        }
    };

    static final StackTraceElement[] FLYWHEEL_LOCK = stack(
            "flywheel/dev.engine_room.flywheel.impl.task.ThreadGroupNotifier.postNotification",
            "flywheel/dev.engine_room.flywheel.impl.task.ParallelTaskExecutor.execute",
            "flywheel/dev.engine_room.flywheel.lib.task.NestedPlan.execute",
            "flywheel/dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl.beginFrame",
            "minecraft/net.minecraft.client.renderer.LevelRenderer.handler$cjg000$flywheel$beginRender",
            "minecraft/net.minecraft.client.renderer.LevelRenderer.renderLevel",
            "minecraft/net.minecraft.client.renderer.GameRenderer.redirect$bld000$immersive_portals_core$redirectRenderingWorld",
            "minecraft/net.minecraft.client.renderer.GameRenderer.renderLevel",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    static final StackTraceElement[] FLYWHEEL_HELPER = stack(
            "java.base/java.lang.Object.wait0!",
            "flywheel/dev.engine_room.flywheel.impl.task.ThreadGroupNotifier.awaitNotification",
            "flywheel/dev.engine_room.flywheel.impl.task.ParallelTaskExecutor$WorkerThread.run");

    /** The game's own drawing of the world. Immersive Portals only calls it. */
    static final StackTraceElement[] WORLD_DRAWN = stack(
            "minecraft/net.minecraft.client.model.geom.ModelPart.render",
            "minecraft/net.minecraft.client.renderer.LevelRenderer.renderLevel",
            "minecraft/net.minecraft.client.renderer.GameRenderer.redirect$bld000$immersive_portals_core$redirectRenderingWorld",
            "minecraft/net.minecraft.client.renderer.GameRenderer.mixinextras$bridge$renderLevel$299",
            "minecraft/net.minecraft.client.renderer.GameRenderer.wrapOperation$bld000$immersive_portals_core$wrapRenderLevel",
            "minecraft/net.minecraft.client.renderer.GameRenderer.renderLevel",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    /** A script asks for land that isn't there. C2ME counts the wait and passes the call on. */
    static final StackTraceElement[] SCRIPT_WAITS_FOR_LAND = stack(
            "java.base/jdk.internal.misc.Unsafe.park!",
            "minecraft/net.minecraft.util.thread.BlockableEventLoop.waitForTasks",
            "minecraft/net.minecraft.util.thread.BlockableEventLoop.managedBlock",
            "minecraft/net.minecraft.server.level.ServerChunkCache.mixinextras$bridge$managedBlock$99",
            "minecraft/net.minecraft.server.level.ServerChunkCache.wrapOperation$fai000$c2me_base$instrumentAwaitChunk",
            "minecraft/net.minecraft.server.level.ServerChunkCache.getChunkBlocking",
            "minecraft/net.minecraft.server.level.ServerChunkCache.getChunk$mixinextras$wrapped$104",
            "minecraft/net.minecraft.server.level.ServerChunkCache.mixinextras$bridge$getChunk$mixinextras$wrapped$104$105",
            "minecraft/net.minecraft.server.level.ServerChunkCache.wrapMethod$fai000$c2me_base$instrumentGetChunk",
            "minecraft/net.minecraft.server.level.ServerChunkCache.getChunk",
            "minecraft/net.minecraft.world.level.Level.getBlockState",
            "rhino/dev.latvian.mods.rhino.Interpreter.interpretLoop",
            "kubejs/dev.latvian.mods.kubejs.event.EventHandler.post",
            "minecraft/net.minecraft.server.MinecraftServer.handler$jee000$kubejs$kjs$postTickServer",
            "minecraft/net.minecraft.server.MinecraftServer.tickServer");

    static final StackTraceElement[] CREATURES_MOVED = stack(
            "minecraft/net.minecraft.world.entity.Entity.move",
            "minecraft/net.minecraft.world.entity.LivingEntity.tick",
            "neruina/com.bawnorton.neruina.handler.TickHandler.safelyTickEntities",
            "minecraft/net.minecraft.server.level.ServerLevel.redirect$zza000$neruina$catchTickingEntities",
            "minecraft/net.minecraft.server.level.ServerLevel.tick",
            "minecraft/net.minecraft.server.MinecraftServer.tickServer");

    static final StackTraceElement[] MAP_SAVED = stack(
            "java.base/sun.nio.fs.WindowsNativeDispatcher.CreateFile0!",
            "java.base/java.nio.file.Files.newByteChannel",
            "minecraft/com.mojang.blaze3d.platform.NativeImage.writeToFile",
            "journeymap/journeymap.client.model.region.RegionImageSet.writeToDisk",
            "minecraft/net.minecraft.client.Minecraft.tick",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    static final StackTraceElement[] FRAME_LIMIT = stack(
            "org.lwjgl.glfw/org.lwjgl.glfw.GLFW.nglfwWaitEventsTimeout!",
            "minecraft/com.mojang.blaze3d.systems.RenderSystem.limitDisplayFPS",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    static final StackTraceElement[] CARD = stack(
            "org.lwjgl/org.lwjgl.system.JNI.invokePV!",
            "org.lwjgl.glfw/org.lwjgl.glfw.GLFW.glfwSwapBuffers",
            "minecraft/com.mojang.blaze3d.platform.Window.updateDisplay",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    /** The world's thread between two ticks. The wait gives its turn away and looks at the clock, which Java calls running. */
    static final StackTraceElement[] WORLD_RESTS = stack(
            "org.lwjgl/org.lwjgl.system.JNI.invokeD!",
            "org.lwjgl.glfw/org.lwjgl.glfw.GLFW.glfwGetTime",
            "minecraft/com.mojang.blaze3d.platform.GLX.lambda$_initGlfw$2",
            "minecraft/net.minecraft.Util.getNanos",
            "minecraft/net.minecraft.server.MinecraftServer.waitForTasks",
            "minecraft/net.minecraft.util.thread.BlockableEventLoop.managedBlock",
            "minecraft/net.minecraft.server.MinecraftServer.managedBlock",
            "minecraft/net.minecraft.server.MinecraftServer.mixinextras$bridge$managedBlock$341",
            "minecraft/net.minecraft.server.MinecraftServer.wrapOperation$zec000$modernfix$managedBlock",
            "minecraft/net.minecraft.server.MinecraftServer.waitUntilNextTick",
            "minecraft/net.minecraft.server.MinecraftServer.runServer");

    private Stacks() {
    }

    /** These lines, and below them those of another stack from a line on. */
    static StackTraceElement[] above(final StackTraceElement[] below, final int from, final String... lines) {
        final List<StackTraceElement> stack = new ArrayList<>(List.of(stack(lines)));
        stack.addAll(List.of(below).subList(from, below.length));
        return stack.toArray(StackTraceElement[]::new);
    }

    /** One "module/class.method" a line; an exclamation mark at the end for a call that left Java. */
    static StackTraceElement[] stack(final String... lines) {
        final StackTraceElement[] stack = new StackTraceElement[lines.length];
        for (int i = 0; i < lines.length; i++) {
            final int slash = lines[i].indexOf('/');
            final int dot = lines[i].lastIndexOf('.');
            final boolean outside = lines[i].endsWith("!");
            stack[i] = new StackTraceElement(null, lines[i].substring(0, slash), null, lines[i].substring(slash + 1, dot), lines[i].substring(dot + 1, lines[i].length() - (outside ? 1 : 0)), null, outside ? -2 : 1);
        }
        return stack;
    }

    /** Looks every 5 ms that all show the same. */
    static List<Look> looks(final int n, final Thread.State state, final StackTraceElement[] stack, final Look.Holder holder) {
        final List<Look> looks = new ArrayList<>();
        for (int i = 0; i < n; i++) looks.add(new Look(0, state, stack, holder));
        return looks;
    }

    /** A frame of this length, looked at from 25 ms on in even steps, that ran all the time. */
    static Hitch frame(final long ms, final List<Look> looks) {
        return hitch(Beat.Kind.PICTURE, ms, ms, looks, List.of(), List.of(), Around.NOTHING);
    }

    /** The same with Java's own count of its stops, and the mod whose profiler runs, or null. */
    static Hitch stopped(final Hitch hitch, final long ms, final long stops, final String asker) {
        final Beat.Late late = hitch.late();
        return new Hitch(new Beat.Late(late.kind(), late.start(), late.length(), late.usual(), late.cpu(), ms * MS, stops, late.around()), hitch.looks(), hitch.pauses(), hitch.standstills(), asker);
    }

    static Hitch hitch(final Beat.Kind kind, final long ms, final long cpu, final List<Look> looks, final List<Span> pauses, final List<Span> standstills, final Around around) {
        final List<Look> placed = new ArrayList<>();
        for (int i = 0; i < looks.size(); i++) placed.add(new Look((25 + (ms - 25) * i / looks.size()) * MS, looks.get(i).state(), looks.get(i).stack(), looks.get(i).holder()));
        return new Hitch(new Beat.Late(kind, 0, ms * MS, 10 * MS, cpu * MS, -1, 0, around), placed, pauses, standstills, null);
    }
}
