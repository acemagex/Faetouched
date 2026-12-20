package net.faetouched.fixes.fix.c2me;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

import com.ishland.c2me.opts.dfc.common.ast.AstNode;
import com.ishland.c2me.opts.dfc.common.ast.McToAst;
import com.ishland.c2me.opts.dfc.common.ast.integration.lithostitched.misc.GenericFastNoiseNode;
import com.ishland.c2me.opts.dfc.common.ast.integration.lithostitched.misc.RepositionNode;
import com.ishland.c2me.opts.dfc.common.ast.misc.CacheLikeNode;
import com.ishland.c2me.opts.dfc.common.ast.misc.DelegateNode;
import com.ishland.c2me.opts.dfc.common.ast.opto.OptoPasses;
import com.ishland.c2me.opts.dfc.common.ducks.NoiseRouterExtension;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenData;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Fix {@code c2me_opencl_lithostitched}: before C2ME's OpenCL add-on writes a world's terrain code, walks the
 * same density function trees it is about to translate and lists, in one error, every node it could not
 * translate (the add-on itself stops at the first, B-231). Also refuses, by listing it, the one case the
 * reposition translator does not copy: a flat cache sampled at a moved point. The add-on then fails on its own
 * as before (or, with C2ME's {@code openclAccel.allowIncompatibilityFallback = true}, generates that world
 * without the card); this check never stops anything itself.
 */
public final class OpenClCoverage {

    /** The add-on's own registrations, made when its registry class is first initialized. */
    private static final String ADDON_REGISTRY = "com.ishland.c2me.opts.accel.opencl.common.compiler.OpenCLCGenRegistry";

    private OpenClCoverage() {
    }

    /** What one walk found. */
    public record Report(Map<String, Integer> kinds, Map<String, Integer> untranslatable, int flatCachesUnderReposition,
            Set<String> fastNoiseStates) {

        public boolean complete() {
            return untranslatable.isEmpty() && flatCachesUnderReposition == 0;
        }
    }

    /** Called from {@code ChunkMap}'s constructor, just before the add-on's code generation. */
    public static void checkWorld(String dimension, RandomState randomState) {
        try {
            initAddonRegistry();
            final NoiseRouter wrapped = randomState.router();
            if (!((Object) wrapped instanceof NoiseRouterExtension ext) || ext.c2me$getOriginalNoiseRouter() == null) {
                FixesMixinPlugin.LOG.warn("Fix c2me_opencl_lithostitched: no C2ME router for {}, coverage not checked", dimension);
                return;
            }
            final NoiseRouter router = ext.c2me$getOriginalNoiseRouter();
            final List<DensityFunction> roots = new ArrayList<>(List.of(router.barrierNoise(),
                    router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
                    router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(),
                    router.ridges(), router.initialDensityWithoutJaggedness(), router.finalDensity(), router.veinToggle(),
                    router.veinRidged(), router.veinGap()));
            if ((Object) router instanceof NoiseRouterExtension routerExt && routerExt.c2me$getFinalFinalDensity() != null) {
                roots.add(routerExt.c2me$getFinalFinalDensity());
            }
            final List<AstNode> asts = new ArrayList<>();
            for (DensityFunction df : roots) {
                asts.add(OptoPasses.optimizeOCL(McToAst.toAst(df)).optimized());
            }
            final Report report = survey(asts, OpenClCoverage::translatable);
            log(dimension, report);
        } catch (Throwable t) {
            FixesMixinPlugin.LOG.error("Fix c2me_opencl_lithostitched: coverage check for {} failed", dimension, t);
        }
    }

    private static boolean translatable(Class<? extends AstNode> kind) {
        if (kind == DelegateNode.class) {
            return false; // the add-on registers one that always throws
        }
        try {
            OpenCLCGenData.REGISTRY.get(kind);
            return true;
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }

    /**
     * Makes sure the add-on has filled the registry before the check reads it: the first read freezes it, and a
     * registration after that would fail. Initializing its registry class runs only its own registrations.
     */
    public static void initAddonRegistry() {
        try {
            Class.forName(ADDON_REGISTRY, true, OpenClCoverage.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            try {
                Class.forName(ADDON_REGISTRY, true, Thread.currentThread().getContextClassLoader());
            } catch (ClassNotFoundException e2) {
                throw new IllegalStateException("the OpenCL add-on's registry class is missing: " + ADDON_REGISTRY, e2);
            }
        }
    }

    /** Walks the trees; {@code translatable} says whether the add-on (with this fix) has a translator for a kind. */
    public static Report survey(List<AstNode> roots, Predicate<Class<? extends AstNode>> translatable) {
        final Map<String, Integer> kinds = new TreeMap<>();
        final Map<String, Integer> missing = new TreeMap<>();
        final Set<String> fastNoise = new LinkedHashSet<>();
        final int[] flatUnderReposition = {0};
        final IdentityHashMap<AstNode, Integer> seen = new IdentityHashMap<>();
        final Map<Class<?>, Boolean> known = new IdentityHashMap<>();
        for (AstNode root : roots) {
            walk(root, false, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
        }
        return new Report(kinds, missing, flatUnderReposition[0], fastNoise);
    }

    private static void walk(AstNode node, boolean moved, IdentityHashMap<AstNode, Integer> seen, Map<String, Integer> kinds,
            Map<String, Integer> missing, Set<String> fastNoise, int[] flatUnderReposition,
            Predicate<Class<? extends AstNode>> translatable, Map<Class<?>, Boolean> known) {
        final int bit = moved ? 2 : 1;
        final Integer before = seen.get(node);
        if (before != null && (before & bit) != 0) {
            return;
        }
        seen.put(node, (before == null ? 0 : before) | bit);
        if (before == null) {
            kinds.merge(node.getClass().getSimpleName(), 1, Integer::sum);
            final Class<? extends AstNode> kind = node.getClass();
            if (!known.computeIfAbsent(kind, k -> translatable.test(kind))) {
                final String name = node instanceof DelegateNode d
                        ? "density function " + d.getDelegate().getClass().getName()
                        : kind.getName();
                missing.merge(name, 1, Integer::sum);
            }
            if (node instanceof GenericFastNoiseNode fast) {
                fastNoise.add(String.valueOf(fast.state));
            }
        }
        if (moved && node instanceof CacheLikeNode cache && isFlatCache(cache)) {
            flatUnderReposition[0]++;
        }
        if (node instanceof RepositionNode r) {
            walk(r.inputX, moved, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
            walk(r.inputY, moved, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
            walk(r.inputZ, moved, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
            walk(r.input, true, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
            return;
        }
        for (AstNode child : node.getChildren()) {
            walk(child, moved, seen, kinds, missing, fastNoise, flatUnderReposition, translatable, known);
        }
    }

    private static boolean isFlatCache(CacheLikeNode cache) {
        // C2ME's own descriptions: "wrapping, flat_cache" for the marker, "flat_cache" for a chunk's cache.
        final String described = cache.getCacheLike().c2me$describeCacheLike();
        return "wrapping, flat_cache".equals(described) || "flat_cache".equals(described);
    }

    private static void log(String dimension, Report report) {
        FixesMixinPlugin.LOG.info("Fix c2me_opencl_lithostitched: {} terrain nodes by kind: {}", dimension, report.kinds());
        for (String state : report.fastNoiseStates()) {
            FixesMixinPlugin.LOG.info("Fix c2me_opencl_lithostitched: {} fast noise: {}", dimension, state);
        }
        if (report.complete()) {
            FixesMixinPlugin.LOG.info("Fix c2me_opencl_lithostitched: every terrain node of {} has an OpenCL translator", dimension);
            return;
        }
        final StringBuilder sb = new StringBuilder();
        report.untranslatable().forEach((k, n) -> sb.append("\n  ").append(k).append(" (").append(n).append(')'));
        if (report.flatCachesUnderReposition() > 0) {
            sb.append("\n  a flat cache sampled at a moved point (").append(report.flatCachesUnderReposition())
                    .append("): the reposition translator would not match the processor there");
        }
        FixesMixinPlugin.LOG.error("Fix c2me_opencl_lithostitched: the OpenCL add-on cannot translate {}'s terrain; "
                + "it will fail, or generate this world without the card if C2ME's openclAccel.allowIncompatibilityFallback "
                + "is true. Missing:{}", dimension, sb);
    }
}
