package dev.golem.harness.cli;

import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The Gradle properties a client is launched with, mostly the {@code <mod>.run} flags that add an optional mod. They go
 * to Gradle as {@code ORG_GRADLE_PROJECT_*} variables, which reach included builds and need no shell quoting. The
 * captured launch records its environment, so a saved launch tells which flags it was made with.
 */
final class LaunchProps {

    static final String PREFIX = "ORG_GRADLE_PROJECT_";
    private static final Pattern FLAG = Pattern.compile("[\"']([a-z0-9_]+)\\.run[\"']");

    private LaunchProps() {}

    /** Those of an environment, by property name. */
    static Map<String, String> of(Map<String, String> env) {
        Map<String, String> props = new TreeMap<>();
        env.forEach((key, value) -> {
            if (key.startsWith(PREFIX)) props.put(key.substring(PREFIX.length()), value);
        });
        return props;
    }

    /** The caller's own variables plus {@code --with}, {@code --without} and {@code --prop}, which win. */
    static Map<String, String> requested(String with, String without, String prop) {
        Map<String, String> props = of(System.getenv());
        for (String name : split(with)) props.put(flag(name), "true");
        for (String name : split(without)) props.put(flag(name), "false");
        for (String pair : split(prop)) {
            int eq = pair.indexOf('=');
            if (eq < 1) throw new HarnessException("--prop name=value, not " + pair);
            props.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return props;
    }

    static List<String> split(String list) {
        List<String> out = new ArrayList<>();
        for (String part : (list == null ? "" : list).split(",")) if (!part.isBlank()) out.add(part.strip());
        return out;
    }

    /** Gradle ignores an unknown property, so a misspelled flag would start an ordinary client and test nothing. */
    private static String flag(String name) {
        TreeSet<String> known = known();
        if (!known.contains(name)) throw new HarnessException("no build script reads " + name + ".run; known: " + String.join(", ", known));
        return name + ".run";
    }

    /** Every {@code <name>.run} flag the build scripts of the mod and of Golem Core read. */
    static TreeSet<String> known() {
        TreeSet<String> names = new TreeSet<>();
        for (Path project : Paths.golemCore() == null ? List.of(Paths.mod()) : List.of(Paths.mod(), Paths.golemCore())) {
            for (Path folder : List.of(project, project.resolve("gradle"), project.resolve("gradle").resolve("mod"))) {
                if (!Files.isDirectory(folder)) continue;
                try (Stream<Path> files = Files.list(folder)) {
                    for (Path file : files.filter(f -> f.toString().endsWith(".kts")).toList()) {
                        Matcher m = FLAG.matcher(Files.readString(file, StandardCharsets.UTF_8));
                        while (m.find()) names.add(m.group(1));
                    }
                } catch (IOException e) {
                    throw new HarnessException("cannot read the build scripts in " + folder + ": " + e.getMessage(), e);
                }
            }
        }
        return names;
    }

    /** As the {@code up} options that would ask for them. */
    static String describe(Map<String, String> props) {
        List<String> with = new ArrayList<>(), without = new ArrayList<>(), other = new ArrayList<>();
        props.forEach((key, value) -> {
            if (key.endsWith(".run") && value.equals("true")) with.add(key.substring(0, key.length() - 4));
            else if (key.endsWith(".run") && value.equals("false")) without.add(key.substring(0, key.length() - 4));
            else other.add(key + "=" + value);
        });
        List<String> out = new ArrayList<>();
        if (!with.isEmpty()) out.add("--with " + String.join(",", with));
        if (!without.isEmpty()) out.add("--without " + String.join(",", without));
        if (!other.isEmpty()) out.add("--prop \"" + String.join(",", other) + "\"");
        return out.isEmpty() ? "no extra options" : String.join(" ", out);
    }
}
