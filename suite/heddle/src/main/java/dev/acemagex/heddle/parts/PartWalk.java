package dev.acemagex.heddle.parts;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * Reads what is in a thing, and what is in that, and always comes to an end, whatever the things' owners answer (0.24.0).
 * It knows nothing of item stacks, so plain tests can run it. Internal.
 *
 * @param <S> the thing: an item stack
 */
final class PartWalk<S> {

    /** One part as its owner names it; a thing of null is no part. */
    record Part<S>(String name, @Nullable S thing) { }

    /** Why a part is left out: the log says each once for a kind of holder. */
    enum Why { SLASH, NAMED_TWICE, IN_ITSELF, TOO_MANY, TOO_DEEP, LONG_LIST, ASKS_BACK }

    @FunctionalInterface
    interface Refused<S> {
        void tell(S holder, Why why, String text);
    }

    /** An owner's list is read this many times {@code most} far, parts that are left out included. */
    static final int READ = 4;

    private final int deepest;
    private final int most;
    private final Function<S, Iterator<Part<S>>> inside;
    private final BiPredicate<S, S> same;
    private final Refused<S> refused;
    private final BiConsumer<S, Throwable> failed;
    /** The thing whose owner answers right now on this thread. */
    private final ThreadLocal<S> asked = new ThreadLocal<>();

    /**
     * @param inside  what is directly in a thing, as its owner says; it may fail, and it may never end
     * @param same    whether two things are the same, so that one in the other would never end
     * @param refused told which holder's part is left out, and why
     * @param failed  told whose owner failed
     */
    PartWalk(final int deepest, final int most, final Function<S, Iterator<Part<S>>> inside, final BiPredicate<S, S> same, final Refused<S> refused, final BiConsumer<S, Throwable> failed) {
        this.deepest = deepest;
        this.most = most;
        this.inside = inside;
        this.same = same;
        this.refused = refused;
        this.failed = failed;
    }

    /** The owner's own list, read to its end or to the limit; empty if the owner fails. */
    private List<Part<S>> ask(final S holder) {
        final S outer = asked.get();
        if (outer != null) { // its answer would need its answer
            refused.tell(outer, Why.ASKS_BACK, "its source asks for the parts of a stack while it answers, and is told none");
            return List.of();
        }
        asked.set(holder);
        try {
            final List<Part<S>> out = new ArrayList<>();
            int read = 0;
            for (final Iterator<Part<S>> in = inside.apply(holder); in.hasNext(); ) {
                if (++read > READ * most) {
                    refused.tell(holder, Why.LONG_LIST, "its source lists more than " + READ * most);
                    break;
                }
                final Part<S> p = in.next();
                if (p.thing() != null) out.add(p);
            }
            return out;
        } catch (final RuntimeException | LinkageError ex) {
            failed.accept(holder, ex);
            return List.of();
        } finally {
            asked.remove();
        }
    }

    /** What is directly in it. */
    List<Part<S>> direct(final S thing) {
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        return direct(around);
    }

    /** What is directly in the innermost of these. */
    private List<Part<S>> direct(final Deque<S> around) {
        final S holder = around.element();
        final List<Part<S>> out = new ArrayList<>();
        final Set<String> names = new HashSet<>();
        for (final Part<S> p : ask(holder)) {
            if (p.name().indexOf('/') >= 0) refused.tell(holder, Why.SLASH, "a part's own name has no /: " + p.name());
            else if (names.contains(p.name())) refused.tell(holder, Why.NAMED_TWICE, "two parts are called " + p.name());
            else if (around.stream().anyMatch(a -> same.test(a, p.thing()))) refused.tell(holder, Why.IN_ITSELF, "it would be in itself, as " + p.name());
            else if (out.size() >= most) {
                refused.tell(holder, Why.TOO_MANY, "more than " + most + " parts");
                break;
            } else {
                names.add(p.name());
                out.add(p);
            }
        }
        return out;
    }

    /** Everything in it, each part before what is in that part, named by its path. */
    List<Part<S>> all(final S thing) {
        final List<Part<S>> out = new ArrayList<>();
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        gather("", around, out);
        return out;
    }

    private void gather(final String path, final Deque<S> around, final List<Part<S>> out) {
        final S holder = around.element();
        if (around.size() > deepest) {
            if (!ask(holder).isEmpty()) refused.tell(holder, Why.TOO_DEEP, "it is " + deepest + " deep, and what is in it is not read");
            return;
        }
        for (final Part<S> p : direct(around)) {
            if (out.size() >= most) {
                refused.tell(holder, Why.TOO_MANY, "more than " + most + " parts");
                return;
            }
            final String at = path + p.name();
            out.add(new Part<>(at, p.thing()));
            around.push(p.thing());
            gather(at + "/", around, out);
            around.pop();
        }
    }

    /** One by its path. */
    Optional<S> find(final S thing, final String path) {
        final Deque<S> around = new ArrayDeque<>();
        around.push(thing);
        for (final String name : path.split("/", -1)) {
            if (around.size() > deepest) return Optional.empty();
            final Optional<Part<S>> next = direct(around).stream().filter(p -> p.name().equals(name)).findFirst();
            if (next.isEmpty()) return Optional.empty();
            around.push(next.get().thing());
        }
        return Optional.of(around.element());
    }
}
