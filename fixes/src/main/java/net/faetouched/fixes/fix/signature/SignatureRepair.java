package net.faetouched.fixes.fix.signature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compares a class's generic signature before and after Mixin applied its mixins, and puts back the formal type
 * parameters Mixin lost (B-233).
 *
 * <p>Mixin 0.8.7 (Fabric's sponge-mixin 0.16.4, the one NeoForge 21.1.265 loads) reads a target's signature with its
 * own parser when a mixin brings a generic signature of its own, merges the two and writes the result back. A formal
 * whose bound is another type variable does not survive the reading (a read and write-back alone drops it):
 * NeoForge's {@code DeferredHolder<R, T extends R>} comes out as {@code <R>} alone, still implementing
 * {@code Supplier<T>}, once Sparkweave's mixin touches it. Java's reflection then fails on the class (Java 25:
 * {@code TypeNotPresentException} for {@code T}; Java 21: a null type argument) and on every subclass on any Java
 * ({@code DeferredItem<T> extends DeferredHolder<Item, T>} gives two arguments for one formal:
 * {@code MalformedParameterizedTypeException}). In the full pack the same happens to Registrate's
 * {@code ItemProviderEntry}, through Extended Wrenches' mixin.
 *
 * <p>The repair keeps everything Mixin wrote after the formals (superclass and interfaces, with the mixins' added
 * interfaces) and replaces the formals with the original ones, followed by any formal Mixin added. It acts only when
 * an original formal is missing or its bounds changed, and only when the result uses no type variable that neither
 * the result nor the original declared. Plain string work, so it is tested without the game.
 */
public final class SignatureRepair {

    /** What a comparison found. */
    public enum Status {
        /** No signature, or Mixin left it as it was, or changed it without losing a formal. */
        UNCHANGED,
        /** An original formal was lost or rebound; {@link Result#signature()} is the mended signature. */
        MENDED,
        /** Mixin's signature is broken in a way this repair does not mend; left as Mixin wrote it. */
        UNMENDED
    }

    /**
     * @param status    what was found
     * @param signature the mended signature ({@link Status#MENDED} only, else null)
     * @param note      one line for the log ({@link Status#MENDED} and {@link Status#UNMENDED})
     */
    public record Result(Status status, String signature, String note) {
        static final Result UNCHANGED = new Result(Status.UNCHANGED, null, null);
    }

    /** One formal type parameter: its name and its bounds exactly as written (e.g. {@code :TR;}). */
    record Formal(String name, String bounds) {
    }

    /** A class signature split into its formals and the rest (superclass and interfaces). */
    record Parsed(List<Formal> formals, String rest, Set<String> used) {
    }

    private SignatureRepair() {
    }

    /**
     * @param before the class's signature before Mixin applied (null if it had none)
     * @param after  the signature Mixin wrote (null if none)
     */
    public static Result repair(String before, String after) {
        if (before == null || after == null || before.equals(after)) {
            return Result.UNCHANGED;
        }
        final Parsed b;
        final Parsed a;
        try {
            b = parse(before);
            a = parse(after);
        } catch (IllegalArgumentException e) {
            return new Result(Status.UNMENDED, null, "could not read the signature (" + e.getMessage() + ")");
        }
        final Map<String, String> afterBounds = boundsByName(a.formals());
        final List<String> lost = new ArrayList<>();
        for (Formal f : b.formals()) {
            final String bounds = afterBounds.get(f.name());
            if (bounds == null) {
                lost.add(f.name() + " dropped");
            } else if (!bounds.equals(f.bounds())) {
                lost.add(f.name() + " rebound " + f.bounds() + " -> " + bounds);
            }
        }
        final Set<String> undeclaredBefore = new LinkedHashSet<>(b.used());
        undeclaredBefore.removeAll(boundsByName(b.formals()).keySet());
        if (lost.isEmpty()) {
            final Set<String> dangling = dangling(a, undeclaredBefore);
            return dangling.isEmpty() ? Result.UNCHANGED
                    : new Result(Status.UNMENDED, null, "uses undeclared " + dangling + " with every original formal kept");
        }
        final List<Formal> merged = new ArrayList<>(b.formals());
        final Map<String, String> beforeBounds = boundsByName(b.formals());
        for (Formal f : a.formals()) {
            if (!beforeBounds.containsKey(f.name())) {
                merged.add(f);
            }
        }
        final String mended = render(merged) + a.rest();
        final Parsed m = parse(mended);
        final Set<String> dangling = dangling(m, undeclaredBefore);
        if (!dangling.isEmpty()) {
            return new Result(Status.UNMENDED, null, String.join(", ", lost) + "; mending would still leave " + dangling);
        }
        return new Result(Status.MENDED, mended, String.join(", ", lost));
    }

    /** Variables the signature uses that it does not declare, other than ones the original also left undeclared. */
    private static Set<String> dangling(Parsed p, Set<String> undeclaredBefore) {
        final Set<String> out = new LinkedHashSet<>(p.used());
        out.removeAll(boundsByName(p.formals()).keySet());
        out.removeAll(undeclaredBefore); // an inner class's use of its outer class's variables
        return out;
    }

    private static Map<String, String> boundsByName(List<Formal> formals) {
        final Map<String, String> out = new LinkedHashMap<>();
        for (Formal f : formals) {
            out.put(f.name(), f.bounds());
        }
        return out;
    }

    private static String render(List<Formal> formals) {
        if (formals.isEmpty()) {
            return "";
        }
        final StringBuilder sb = new StringBuilder("<");
        for (Formal f : formals) {
            sb.append(f.name()).append(f.bounds());
        }
        return sb.append('>').toString();
    }

    /** Parses a class signature (JVMS 4.7.9.1); throws IllegalArgumentException if it is not one. */
    static Parsed parse(String sig) {
        final Scanner s = new Scanner(sig);
        final List<Formal> formals = new ArrayList<>();
        if (s.peek() == '<') {
            s.i++;
            while (s.peek() != '>') {
                final String name = s.identifier(":");
                final int boundsStart = s.i;
                s.expect(':');
                if (s.peek() != ':') {
                    s.reference(); // the class bound may be absent (a formal bounded only by interfaces)
                }
                while (s.peek() == ':') {
                    s.i++;
                    s.reference();
                }
                formals.add(new Formal(name, sig.substring(boundsStart, s.i)));
            }
            s.i++;
        }
        final int restStart = s.i;
        s.classType(); // superclass
        while (!s.atEnd()) {
            s.classType(); // interfaces
        }
        return new Parsed(List.copyOf(formals), sig.substring(restStart), s.used);
    }

    private static final class Scanner {
        final String s;
        int i;
        final Set<String> used = new LinkedHashSet<>();

        Scanner(String s) {
            this.s = s;
        }

        boolean atEnd() {
            return i >= s.length();
        }

        char peek() {
            if (atEnd()) {
                throw new IllegalArgumentException("ends early at " + i);
            }
            return s.charAt(i);
        }

        void expect(char c) {
            if (peek() != c) {
                throw new IllegalArgumentException("expected '" + c + "' at " + i + ", found '" + peek() + "'");
            }
            i++;
        }

        /** An identifier, up to any of the stop characters. */
        String identifier(String stops) {
            final int start = i;
            while (!atEnd() && stops.indexOf(s.charAt(i)) < 0) {
                i++;
            }
            if (i == start) {
                throw new IllegalArgumentException("empty identifier at " + i);
            }
            return s.substring(start, i);
        }

        /** A ReferenceTypeSignature: class type, type variable or array. */
        void reference() {
            switch (peek()) {
                case 'L' -> classType();
                case 'T' -> {
                    i++;
                    used.add(identifier(";"));
                    expect(';');
                }
                case '[' -> {
                    i++;
                    if ("BCDFIJSZ".indexOf(peek()) >= 0) {
                        i++;
                    } else {
                        reference();
                    }
                }
                default -> throw new IllegalArgumentException("unexpected '" + peek() + "' at " + i);
            }
        }

        /** A ClassTypeSignature, from its 'L' through its ';'. */
        void classType() {
            expect('L');
            identifier(";<.");
            if (peek() == '<') {
                typeArguments();
            }
            while (peek() == '.') {
                i++;
                identifier(";<.");
                if (peek() == '<') {
                    typeArguments();
                }
            }
            expect(';');
        }

        void typeArguments() {
            expect('<');
            while (peek() != '>') {
                final char c = peek();
                if (c == '*') {
                    i++;
                } else {
                    if (c == '+' || c == '-') {
                        i++;
                    }
                    reference();
                }
            }
            i++;
        }
    }
}
