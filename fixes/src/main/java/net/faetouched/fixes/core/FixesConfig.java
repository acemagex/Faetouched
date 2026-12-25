package net.faetouched.fixes.core;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

/**
 * The fix toggles, read from {@code config/faetouched_fixes.properties} when that file exists.
 * The mod never writes the file, so nothing appears in git or the tester pack unless someone
 * adds it. Every fix is on unless its key says {@code false}; a fix's Java system property
 * ({@link #withSystemProperties}) overrides the file either way.
 */
public final class FixesConfig {

    public static final String FILE_NAME = "faetouched_fixes.properties";

    /** Each fix that is off, with what turned it off (for the log). */
    private final Map<String, String> off;
    private final List<String> warnings;

    private FixesConfig(Set<String> disabled, List<String> warnings) {
        this(offByFile(disabled), warnings);
    }

    private FixesConfig(Map<String, String> off, List<String> warnings) {
        this.off = Map.copyOf(off);
        this.warnings = List.copyOf(warnings);
    }

    private static Map<String, String> offByFile(Set<String> disabled) {
        final Map<String, String> off = new HashMap<>();
        for (String id : disabled) {
            off.put(id, "turned off in config/" + FILE_NAME);
        }
        return off;
    }

    /**
     * This config with the fixes' Java system properties applied on top ({@link FixSwitches}):
     * {@code faetouched.fixes.<id>=false} turns a fix off and {@code =true} turns it on, whatever
     * the file says, so one jar can run both sides of an A/B test. Any other value warns and
     * changes nothing.
     *
     * @param property looks a system property up ({@code System::getProperty} in the game)
     */
    public FixesConfig withSystemProperties(Function<String, String> property, Collection<Fix> fixes) {
        final Map<String, String> newOff = new HashMap<>(off);
        final List<String> newWarnings = new ArrayList<>(warnings);
        for (Fix fix : fixes) {
            final String name = FixSwitches.property(fix.id());
            final String value = property.apply(name);
            if (value == null) {
                continue;
            }
            if (value.trim().equalsIgnoreCase("false")) {
                newOff.put(fix.id(), "turned off by -D" + name + "=false");
            } else if (value.trim().equalsIgnoreCase("true")) {
                newOff.remove(fix.id());
            } else {
                newWarnings.add("-D" + name + "=" + value + " is not true or false; ignored");
            }
        }
        return new FixesConfig(newOff, newWarnings);
    }

    public static FixesConfig defaults() {
        return new FixesConfig(Set.of(), List.of());
    }

    public static FixesConfig load(Path configDir, Collection<Fix> fixes) {
        final Path file = configDir.resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) {
            return defaults();
        }
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8), fixes);
        } catch (IOException e) {
            return new FixesConfig(Set.of(), List.of("could not read " + file + " (" + e.getMessage() + "); every fix stays on"));
        }
    }

    public static FixesConfig parse(String text, Collection<Fix> fixes) {
        final Properties props = new Properties();
        // Windows PowerShell 5.1 starts a UTF-8 file with a byte-order mark, which would become part of the first key.
        final boolean marked = !text.isEmpty() && text.charAt(0) == (char) 0xFEFF;
        try (Reader reader = new StringReader(marked ? text.substring(1) : text)) {
            props.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            return new FixesConfig(Set.of(), List.of("could not parse " + FILE_NAME + " (" + e.getMessage() + "); every fix stays on"));
        }
        final Set<String> known = new HashSet<>();
        for (Fix fix : fixes) {
            known.add(fix.id());
        }
        final Set<String> disabled = new HashSet<>();
        final List<String> warnings = new ArrayList<>();
        for (String key : props.stringPropertyNames()) {
            final String value = props.getProperty(key).trim();
            if (!known.contains(key)) {
                warnings.add(FILE_NAME + ": unknown fix '" + key + "' (ignored)");
            } else if (value.equalsIgnoreCase("false")) {
                disabled.add(key);
            } else if (!value.equalsIgnoreCase("true")) {
                warnings.add(FILE_NAME + ": " + key + "=" + value + " is not true or false; the fix stays on");
            }
        }
        warnings.sort(null);
        return new FixesConfig(disabled, warnings);
    }

    public boolean isEnabled(String fixId) {
        return !off.containsKey(fixId);
    }

    /** What turned the fix off (the config file or a system property), or null when it is on. */
    public String offReason(String fixId) {
        return off.get(fixId);
    }

    public List<String> warnings() {
        return warnings;
    }
}
