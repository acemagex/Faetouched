package dev.acemagex.qualia.look;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The recolour cache's bookkeeping (suite/qualia/docs/look-tints.md), pure and generic over a key and a texture handle,
 * so plain JUnit checks it with fake handles; the client's {@code RecolourTextures} gives it the maker (read, recolour,
 * register) and the release (the texture manager's). Render thread only, so not synchronised. Internal.
 *
 * <ul>
 * <li>Capped at {@link #MAX_ENTRIES} entries and {@link #MAX_PIXELS} pixels; the least recently used goes first, but never
 * an entry used in this frame or the last (a render type made from its location may still be waiting to be drawn).
 * Drops wait for the next {@link #frame}, before anything is drawn.</li>
 * <li>A budget per frame: at most {@link #FRAME_TEXTURES} new textures or {@link #FRAME_PIXELS} pixels, whichever comes
 * first; one texture is always allowed, however big (the plan's session, 2026-12-03). A texture's size is asked of the
 * maker before it is made (the client reads it from the PNG header), so a texture that would pass the pixel budget waits
 * for a later frame unless it is the frame's first.</li>
 * <li>A key that failed is remembered, with its reason, until {@link #releaseAll}.</li>
 * <li>Keys asked for by scripts are bounded at {@link #SCRIPT_KEYS} distinct keys for the cache's life (the game's run),
 * since the render types the game remembers by location last that long too.</li>
 * </ul>
 *
 * @param <K> what a texture is made from
 * @param <H> a made texture
 */
public final class RecolourCache<K, H> {

    public static final int MAX_ENTRIES = 256;
    public static final int MAX_PIXELS = 4_194_304;
    public static final int FRAME_TEXTURES = 4;
    public static final int FRAME_PIXELS = 262_144;
    public static final int SCRIPT_KEYS = 1024;

    /** A made texture and its size in pixels. */
    public record Made<H>(H handle, int pixels) {
    }

    /** Sizes and makes a texture for a key, or throws with the reason it cannot. */
    public interface Maker<K, H> {
        /** The texture's size in pixels, read cheaply before anything is made (for the budget and the pixel cap). */
        int pixels(K key) throws Exception;

        Made<H> make(K key) throws Exception;
    }

    /** Why a lookup gave no texture, for the stand-in and {@code /qualia look at}. */
    public enum Miss {
        FAILED, DEFERRED, FULL, SCRIPT_KEYS
    }

    /** A lookup's answer: the handle, or why there is none. */
    public record Answer<H>(Optional<H> handle, Optional<Miss> miss, String reason) {
        static <H> Answer<H> hit(final H h) {
            return new Answer<>(Optional.of(h), Optional.empty(), "");
        }

        static <H> Answer<H> miss(final Miss m, final String reason) {
            return new Answer<>(Optional.empty(), Optional.of(m), reason);
        }
    }

    private static final class Entry<H> {
        final H handle;
        final int pixels;
        long used;

        Entry(final H handle, final int pixels, final long used) {
            this.handle = handle;
            this.pixels = pixels;
            this.used = used;
        }
    }

    private final Consumer<H> release;
    private final LinkedHashMap<K, Entry<H>> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<K, String> failed = new LinkedHashMap<>();
    /** The sizes of textures asked for and not made yet, so one there is no room for is not sized at each lookup. */
    private final Map<K, Integer> sizes = new HashMap<>();
    private final Set<K> scriptKeys = new HashSet<>();
    /**
     * Dropped entries waiting for the next frame's start to be released. By key: a key asked for again before then is
     * taken back, never made anew, since its location (named by its key) is the waiting texture's own, and the texture
     * manager would close the waiting one at the new register, then the release would take the new one.
     */
    private final Map<K, Entry<H>> pending = new LinkedHashMap<>();
    private long frame;
    private int frameTextures;
    private int framePixels;
    private long pixels;
    private long made;
    private long released;
    private long deferred;

    public RecolourCache(final Consumer<H> release) {
        this.release = release;
    }

    /** The start of a frame: drops that waited are released, and the budget starts again. */
    public void frame(final long now) {
        frame = now;
        frameTextures = 0;
        framePixels = 0;
        for (final Entry<H> e : pending.values()) release(e.handle);
        pending.clear();
    }

    /**
     * The texture for a key: a held one (now marked used), or a new one if the budget and the caps allow, or why not.
     *
     * @param script whether a script asks (counted against {@link #SCRIPT_KEYS})
     */
    public Answer<H> get(final K key, final Maker<K, H> maker, final boolean script) {
        final Entry<H> held = entries.get(key);
        if (held != null) {
            held.used = frame;
            return Answer.hit(held.handle);
        }
        final Entry<H> waiting = pending.remove(key);
        if (waiting != null) {
            // dropped this frame and asked for again: kept, over the caps until the next insert drops the excess
            waiting.used = frame;
            entries.put(key, waiting);
            pixels += waiting.pixels;
            return Answer.hit(waiting.handle);
        }
        final String why = failed.get(key);
        if (why != null) return Answer.miss(Miss.FAILED, why);
        if (script && !scriptKeys.contains(key)) {
            if (scriptKeys.size() >= SCRIPT_KEYS) return Answer.miss(Miss.SCRIPT_KEYS, SCRIPT_KEYS + " distinct script keys this run");
            scriptKeys.add(key);
        }
        // a spent budget defers for free, before the maker reads anything (a lookup runs per entity, per frame)
        if (frameTextures >= FRAME_TEXTURES || frameTextures > 0 && framePixels >= FRAME_PIXELS) return defer();
        Integer size = sizes.get(key);
        if (size == null) {
            try {
                size = maker.pixels(key);
            } catch (final Exception e) {
                return failed(key, e);
            }
            sizes.put(key, size);
        }
        if (frameTextures > 0 && framePixels + (long) size > FRAME_PIXELS) return defer();
        final int excessEntries = Math.max(0, entries.size() + 1 - MAX_ENTRIES);
        final long excessPixels = Math.max(0, pixels + size - MAX_PIXELS);
        if ((excessEntries > 0 || excessPixels > 0) && !evict(excessEntries, excessPixels)) return Answer.miss(Miss.FULL, "every held texture is in use");
        sizes.remove(key);
        final Made<H> m;
        try {
            m = maker.make(key);
        } catch (final Exception e) {
            return failed(key, e);
        }
        made++;
        frameTextures++;
        framePixels += m.pixels();
        entries.put(key, new Entry<>(m.handle(), m.pixels(), frame));
        pixels += m.pixels();
        return Answer.hit(m.handle());
    }

    private Answer<H> defer() {
        deferred++;
        return Answer.miss(Miss.DEFERRED, "this frame's budget is spent");
    }

    private Answer<H> failed(final K key, final Exception e) {
        final String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        failed.put(key, reason);
        return Answer.miss(Miss.FAILED, reason);
    }

    /**
     * Frees room by dropping least recently used entries not used in this frame or the last: at least {@code count}
     * entries and {@code pixelsNeeded} pixels. Drops nothing unless it can free all of it.
     */
    private boolean evict(final int count, final long pixelsNeeded) {
        final List<K> victims = new ArrayList<>();
        int n = 0;
        long freed = 0;
        for (final Map.Entry<K, Entry<H>> e : entries.entrySet()) { // least recently used first
            if (n >= count && freed >= pixelsNeeded) break;
            if (e.getValue().used >= frame - 1) continue;
            victims.add(e.getKey());
            n++;
            freed += e.getValue().pixels;
        }
        if (n < count || freed < pixelsNeeded) return false;
        for (final K k : victims) {
            final Entry<H> e = entries.remove(k);
            pixels -= e.pixels;
            pending.put(k, e);
        }
        return true;
    }

    /**
     * Every held texture released now, and the failed keys and the sizes forgotten: a resource reload, leaving a world.
     * The script keys are kept: their bound is for the game's run, as the render types the game remembers by location are.
     */
    public void releaseAll() {
        for (final Entry<H> e : pending.values()) release(e.handle);
        pending.clear();
        for (final Iterator<Entry<H>> it = entries.values().iterator(); it.hasNext(); ) {
            release(it.next().handle);
            it.remove();
        }
        pixels = 0;
        failed.clear();
        sizes.clear();
    }

    private void release(final H h) {
        released++;
        release.accept(h);
    }

    public int held() {
        return entries.size();
    }

    public long pixels() {
        return pixels;
    }

    /** Textures made since the cache was created (the game started). */
    public long made() {
        return made;
    }

    /** Textures released since the cache was created, each once. */
    public long released() {
        return released;
    }

    /** Misses deferred by the budget since the cache was created. */
    public long deferred() {
        return deferred;
    }

    /** The keys that failed, with their reasons, in order. */
    public Map<K, String> failed() {
        return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(failed));
    }

    /** Whether a key is held (for the tests). */
    public boolean holds(final K key) {
        return entries.containsKey(key);
    }
}
