package dev.golem.harness.cli;

import dev.golem.harness.api.HarnessException;
import dev.golem.harness.api.Pixels;
import java.awt.Rectangle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/** {@code harness diff}: the same shots of two runs, pixel by pixel, with a picture of what changed. */
final class Compare {

    private Compare() {}

    /**
     * Writes {@code diff.md} and one picture per differing shot into {@code outDir} and prints the table. Returns the
     * number of shots that differ by more than {@code maxPixels} or exist in only one run.
     */
    static int run(Path before, Path after, int tolerance, int maxPixels, Path outDir) throws IOException {
        TreeSet<String> names = new TreeSet<>(shots(before));
        names.addAll(shots(after));
        if (names.isEmpty()) throw new HarnessException("neither run has screenshots: " + before + ", " + after);
        List<String> rows = new ArrayList<>();
        int changed = 0, same = 0;
        for (String name : names) {
            Path a = before.resolve(name), b = after.resolve(name);
            String row;
            if (!Files.exists(a) || !Files.exists(b)) {
                row = "only in the " + (Files.exists(a) ? "first" : "second") + " run";
                changed++;
            } else {
                Pixels.Diff diff = Pixels.compare(Pixels.read(a), Pixels.read(b), tolerance);
                if (diff.differing() <= maxPixels) {
                    same++;
                    if (diff.differing() == 0) continue;
                } else {
                    changed++;
                }
                Rectangle where = diff.bounds();
                row = String.format(Locale.ROOT, "%d px (%.2f%%) within %d,%d %dx%d", diff.differing(), diff.percent(),
                        where.x, where.y, where.width, where.height);
                Path picture = outDir.resolve(name);
                Files.createDirectories(picture.getParent());
                ImageIO.write(diff.picture(), "png", picture.toFile());
            }
            rows.add("| " + name + " | " + row + " |");
            System.out.println("  " + name + "  " + row);
        }
        String summary = changed + " shot(s) changed, " + same + " the same (tolerance " + tolerance + ", up to " + maxPixels + " px)";
        Files.createDirectories(outDir);
        Files.writeString(outDir.resolve("diff.md"), "# Shots compared\n\n- first: " + before + "\n- second: " + after + "\n\n" + summary
                + "\n\n" + (rows.isEmpty() ? "" : "| Shot | Difference |\n|---|---|\n" + String.join("\n", rows) + "\n"), StandardCharsets.UTF_8);
        System.out.println("[harness] " + summary + ": " + outDir.resolve("diff.md"));
        return changed;
    }

    /** Node folder and file name of every shot, without the uncropped originals and earlier comparisons. */
    private static List<String> shots(Path run) throws IOException {
        try (Stream<Path> files = Files.walk(run)) {
            return files.filter(f -> f.toString().endsWith(".png") && !f.toString().endsWith(".full.png"))
                    .map(f -> run.relativize(f).toString().replace('\\', '/')).filter(name -> !name.startsWith("diff/")).toList();
        }
    }

    /** A run by folder path, by folder name, or by label (the newest run of that label except {@code not}). */
    static Path find(String given, Path not) throws IOException {
        if (Files.isDirectory(Path.of(given))) return Path.of(given).toAbsolutePath();
        Path runs = Paths.out().resolve("runs");
        if (Files.isDirectory(runs.resolve(given))) return runs.resolve(given);
        if (Files.isDirectory(runs)) {
            try (Stream<Path> folders = Files.list(runs)) {
                Path newest = folders.filter(f -> f.getFileName().toString().matches("\\d{8}-\\d{6}-" + Pattern.quote(given)))
                        .filter(f -> !f.equals(not)).max(Comparator.comparing(f -> f.getFileName().toString())).orElse(null);
                if (newest != null) return newest;
            }
        }
        throw new HarnessException("no run '" + given + "' under " + runs);
    }
}
