package dev.golem.harness.cli;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * {@code harness matrix}: several scenarios on many nodes with never more than the allowed number of clients up. It
 * starts the nodes a few at a time, runs every scenario on each batch in a freshly restored world, restarts a client that
 * died, and writes one table of all results. Scenarios that need other launch options get a round of their own.
 */
final class Matrix {

    private final State state;
    private final Launcher.Options options;
    private final int clients;
    private final Runner.Reset reset;
    private final boolean echo;
    private final Path out;
    private final List<Nodes.Node> nodes;
    private final Map<ScenarioFile, Runner.Compiled> compiled = new LinkedHashMap<>();
    private final Map<ScenarioFile, Map<String, Runner.Result>> results = new LinkedHashMap<>();

    Matrix(State state, Launcher.Options options, int clients, Runner.Reset reset, boolean echo, Path out, List<Nodes.Node> nodes) {
        this.state = state;
        this.options = options;
        this.clients = clients;
        this.reset = reset;
        this.echo = echo;
        this.out = out;
        this.nodes = nodes;
    }

    /** Runs the scenarios and returns every result. */
    List<Runner.Result> run(List<ScenarioFile> scenarios) throws IOException {
        Map<Map<String, String>, List<ScenarioFile>> rounds = new LinkedHashMap<>();
        for (ScenarioFile scenario : scenarios) {
            results.put(scenario, new LinkedHashMap<>());
            try {
                compiled.put(scenario, Runner.compile(scenario.file()));
            } catch (HarnessException e) {
                System.err.println("[harness] " + e.getMessage().strip());
                for (Nodes.Node node : nodes) record(scenario, Runner.Result.failed(node.name(), "does not compile", e.getMessage(), 0));
                continue;
            }
            Map<String, String> props = new TreeMap<>(options.props);
            props.putAll(scenario.props());
            rounds.computeIfAbsent(props, key -> new ArrayList<>()).add(scenario);
        }
        for (Map.Entry<Map<String, String>, List<ScenarioFile>> round : rounds.entrySet()) round(round.getKey(), round.getValue());
        write();
        List<Runner.Result> all = results.values().stream().flatMap(row -> row.values().stream()).toList();
        System.out.println("[harness] " + all.stream().collect(Collectors.groupingBy(Runner.Result::status, TreeMap::new, Collectors.counting()))
                + ": " + out.resolve("summary.md"));
        return all;
    }

    private void round(Map<String, String> props, List<ScenarioFile> scenarios) throws IOException {
        List<Nodes.Node> wanted = new ArrayList<>();
        for (Nodes.Node node : nodes) {
            boolean any = false;
            for (ScenarioFile scenario : scenarios) {
                String skip = scenario.skipReason(node, props);
                if (skip == null) any = true;
                else record(scenario, Runner.Result.skipped(node.name(), skip));
            }
            if (any) wanted.add(node);
        }
        options.props = props;
        for (int i = 0; i < wanted.size(); i += clients) {
            List<Nodes.Node> batch = wanted.subList(i, Math.min(wanted.size(), i + clients));
            System.out.println("[harness] " + Nodes.namesOf(batch) + ": " + scenarios.size() + " scenario(s), " + LaunchProps.describe(props));
            Clients.start(batch, options, state);
            try {
                for (ScenarioFile scenario : scenarios) scenario(scenario, batch, props);
            } finally {
                for (Nodes.Node node : batch) state.get(node.name()).ifPresent(live -> Clients.stop(live, state));
            }
        }
    }

    private void scenario(ScenarioFile scenario, List<Nodes.Node> batch, Map<String, String> props) throws IOException {
        List<Nodes.Node> on = batch.stream().filter(node -> scenario.skipReason(node, props) == null).toList();
        List<Nodes.Node> dead = on.stream().filter(node -> state.running(node.name()).isEmpty()).toList();
        if (!dead.isEmpty()) {
            for (Nodes.Node node : dead) state.get(node.name()).ifPresent(live -> Clients.stop(live, state));
            Clients.start(dead, options, state);
        }
        if (on.isEmpty()) return;
        System.out.println("[harness] " + scenario.name());
        List<Runner.Result> round = Runner.run(scenario, compiled.get(scenario), on, state, out.resolve(scenario.name()), echo, reset);
        for (Runner.Result result : round) {
            record(scenario, result);
            System.out.println("  " + line(result));
        }
        Report.write(out.resolve(scenario.name()), scenario.name(), new ArrayList<>(results.get(scenario).values()));
        write();
    }

    private void record(ScenarioFile scenario, Runner.Result result) {
        results.get(scenario).put(result.node(), result);
    }

    static String line(Runner.Result result) {
        return result.status() + "  " + result.node() + "  " + result.millis() / 1000.0 + " s  " + result.message()
                + (result.commands().isEmpty() || result.failed() ? "" : " (" + result.commands().size() + " command(s) failed)");
    }

    /** Written after every scenario, so an interrupted matrix keeps what it found. */
    private void write() throws IOException {
        StringBuilder md = new StringBuilder("# Harness matrix\n\n| Scenario |");
        for (Nodes.Node node : nodes) md.append(' ').append(node.name()).append(" |");
        md.append("\n|---|").append("---|".repeat(nodes.size())).append('\n');
        StringBuilder notes = new StringBuilder();
        JsonArray json = new JsonArray();
        results.forEach((scenario, row) -> {
            boolean ran = Files.exists(out.resolve(scenario.name()).resolve("report.md"));
            md.append("| ").append(ran ? "[" + scenario.name() + "](" + scenario.name() + "/report.md)" : scenario.name()).append(" |");
            for (Nodes.Node node : nodes) {
                Runner.Result result = row.get(node.name());
                md.append(' ').append(result == null ? "" : result.status()).append(" |");
                if (result == null) continue;
                if (result.status() != Runner.Status.PASS) {
                    notes.append("- ").append(scenario.name()).append(", ").append(node.name()).append(": ").append(result.status())
                            .append(", ").append(result.message().strip().replace("\n", " ")).append('\n');
                }
                JsonObject o = new JsonObject();
                o.addProperty("scenario", scenario.name());
                o.addProperty("node", node.name());
                o.addProperty("status", result.status().name());
                o.addProperty("message", result.message());
                o.addProperty("millis", result.millis());
                json.add(o);
            }
            md.append('\n');
        });
        if (!notes.isEmpty()) md.append("\n## Not passed\n\n").append(notes);
        Files.createDirectories(out);
        Files.writeString(out.resolve("summary.md"), md.toString(), StandardCharsets.UTF_8);
        Files.writeString(out.resolve("summary.json"), new GsonBuilder().setPrettyPrinting().create().toJson(json), StandardCharsets.UTF_8);
    }
}
