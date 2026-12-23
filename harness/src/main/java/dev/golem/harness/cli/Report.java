package dev.golem.harness.cli;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** {@code report.md} for people and {@code report.json} for agents. */
public final class Report {

    private Report() {}

    public static void write(Path outDir, String scenario, List<Runner.Result> results) throws IOException {
        Files.createDirectories(outDir);
        StringBuilder md = new StringBuilder();
        md.append("# Harness run: ").append(scenario).append("\n\n");
        md.append("Run at ").append(ZonedDateTime.now().format(DateTimeFormatter.RFC_1123_DATE_TIME)).append("\n\n");
        md.append("| Node | Result | Time | Message |\n|---|---|---|---|\n");
        for (Runner.Result r : results) {
            md.append("| ").append(r.node()).append(" | ").append(r.status()).append(" | ")
                    .append(r.millis() / 1000.0).append(" s | ").append(cell(r.message())).append(" |\n");
        }
        for (Runner.Result r : results) {
            if (r.status() == Runner.Status.SKIPPED) continue;
            md.append("\n## ").append(r.node()).append(": ").append(r.status()).append("\n\n");
            if (!r.commands().isEmpty()) {
                md.append("Failed commands:\n\n");
                for (String command : r.commands()) md.append("- `").append(command.replace('`', '\'').replace("\n", " ")).append("`\n");
                md.append('\n');
            }
            if (!r.screenshots().isEmpty()) {
                md.append("Screenshots:\n\n");
                for (String shot : r.screenshots()) {
                    Path rel = outDir.toAbsolutePath().relativize(Path.of(shot).toAbsolutePath());
                    md.append("- [").append(rel).append("](").append(rel.toString().replace('\\', '/')).append(")\n");
                }
                md.append('\n');
            }
            if (r.failed() && !r.stack().isBlank()) {
                md.append("```\n").append(r.stack().strip()).append("\n```\n");
            }
        }
        Files.writeString(outDir.resolve("report.md"), md.toString(), StandardCharsets.UTF_8);

        JsonObject json = new JsonObject();
        json.addProperty("scenario", scenario);
        json.addProperty("passed", passed(results));
        JsonArray nodes = new JsonArray();
        for (Runner.Result r : results) {
            JsonObject o = new JsonObject();
            o.addProperty("node", r.node());
            o.addProperty("status", r.status().name());
            o.addProperty("passed", r.status() == Runner.Status.PASS);
            o.addProperty("message", r.message());
            o.addProperty("millis", r.millis());
            o.add("failed_commands", array(r.commands()));
            o.add("screenshots", array(r.screenshots()));
            o.add("transcript", array(r.transcript()));
            if (r.failed()) o.addProperty("stack", r.stack());
            nodes.add(o);
        }
        json.add("nodes", nodes);
        Files.writeString(outDir.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(json), StandardCharsets.UTF_8);
    }

    /** Something passed and nothing failed: a run that was skipped everywhere has not passed. */
    static boolean passed(List<Runner.Result> results) {
        return results.stream().noneMatch(Runner.Result::failed) && results.stream().anyMatch(r -> r.status() == Runner.Status.PASS);
    }

    static String cell(String text) {
        return text.strip().replace("|", "\\|").replace("\r", "").replace("\n", " ");
    }

    private static JsonArray array(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }
}
