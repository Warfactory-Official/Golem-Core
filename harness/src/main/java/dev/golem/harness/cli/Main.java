package dev.golem.harness.cli;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.golem.harness.api.Client;
import dev.golem.harness.api.CommandResult;
import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** {@code harness <command> [options]}: see the usage text. */
public final class Main {

    private static final String USAGE = """
            golem-harness — in-game visual test harness for Golem Core mods (two dev clients at a time by default, never focused)
            Reads harness.json from the working directory or its parents (or --config <file> / HARNESS_CONFIG).

            Lifecycle
              up      [--nodes a,b | --all] [--rebuild | --no-build] [--no-sodium] [--show] [--heap 2G] [--world harness] [--max-clients 2]
                      [--with a,b] [--without c]   add or leave out optional mods: every <name>.run flag of the build scripts,
                                          e.g. --with shaders,sable --without gemrender. Always part of the launch: an
                                          `up` without them never reuses a launch captured with them.
                      [--prop name=value,...]      any other Gradle property
                      [--interactive]     show the window and let your own keyboard and mouse control it; without this a
                                          client ignores them, also with --show
                      [--world-type flat|seeded]   seeded = default world preset, fixed seed, world 'harness_seeded'
                      [--username Name]   the offline player name (default: the loader's dev name, Dev / Player###)
                      [--server host:port] join a dedicated server (vanilla quick play) instead of the harness world;
                                          see "Multiplayer" in the README
                      [--size 1920x1080]  the window size (default 1280x720); check status window_width/height,
                                          an OS may shrink a window larger than the screen
                      Gradle runs once for all nodes and is skipped for a node whose build inputs are older than its
                      captured launch (--rebuild forces it); each client boots as soon as its launch is captured.
                      --all  start EVERY declared node at once (cap: allNodesMaxClients). Opt-in only: agents must
                             not use it, or raise --max-clients above 2, unless the user asked for more than two nodes.
              down    [--nodes a,b] [--force]     stops your own clients; another owner's only with --force
              restart [--nodes a,b | --all] (down + up, same options as up)
              status                              clients of this checkout, with owner and launch options, and those of others
              logs    --node N [--lines 80] [--grep regex]
              spec    --node N            capture the launch spec only

            Driving one client (--node may be omitted when exactly one client is up)
              cmd        --node N <slash command...>
              key        --node N <key> [--hold ticks]          key.use, w, space, f3, mouse.left, key.hotbar.3
              type       --node N <text>
              click      --node N <guiX> <guiY> [--button 0]
              look       --node N <yaw> <pitch>
              lookat     --node N <x> <y> <z>
              use | attack --node N [--hold ticks]
              hotbar     --node N <1..9>
              tp         --node N <x> <y> <z>
              wait       --node N <ticks>
              query      --node N <kind> [k=v ...]             status player inventory block block_entity block_entities
                                                               entities screen log
              screenshot --node N <name> [--crop x,y,w,h]      writes harness/out/adhoc/<node>/<name>.png
              exec       --node N '<json>'                     raw request, e.g. {"cmd":"wait_screen","contains":"Barrel"}

            Scenarios and worlds
              run   <Scenario> [--nodes a,b] [--label name] [--echo] [--fresh | --no-reset] [--against <run>]
                      Options, pacing, game rules and the player are reset first; --fresh also restores the world,
                      --no-reset changes nothing. --against compares the shots with an earlier run's.
                      PASS, FAIL, SKIPPED (does not apply), or LOOK (checked nothing: look at the shots).
              matrix <Scenario...> | --tag <tag> | --all-scenarios
                      [--nodes all] [up options] [--no-reset] [--echo]
                      Runs them on every node, two clients at a time (--max-clients), each in a restored world, and
                      writes one table. A name may contain *. Scenarios marked manual run only when named.
              list  [--tag <tag>] [<name with *>]         scenarios and what they need
              diff  <run> <run> [--tolerance 2] [--max-pixels 0]
                      Compares the shots of two runs (folder, or label for its newest run); exit code 1 when any differ.
              world snapshot | reset | create --node N [--world harness] [--world-type flat|seeded]

              clean [--older-than <hours>]                delete runs/screenshots/logs under "out" older than that
                                                          (default retentionHours from harness.json, 10; 0 = everything).
                                                          up, restart and run do this automatically first.
              config                                      print the resolved harness.json

            Nodes come from harness.json. --nodes also takes a Minecraft version or loader (1.21.1, fabric).
            --owner <name> (or HARNESS_OWNER) says who you are; by default the Claude Code session or the user name.
            """;

    /** Exit code of a run that every node skipped. */
    private static final int NOTHING_TESTED = 4;

    private Main() {}

    public static void main(String[] argv) {
        try {
            System.exit(run(argv));
        } catch (HarnessException e) {
            System.err.println("[harness] " + e.getMessage());
            System.exit(2);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(3);
        }
    }

    private static int run(String[] argv) throws Exception {
        if (argv.length == 0 || argv[0].equals("help") || argv[0].equals("--help") || argv[0].equals("-h")) {
            System.out.print(USAGE);
            return 0;
        }
        Args args = Args.parse(argv);
        Config config = Config.load(args.get("config", null));
        Owner.use(args.get("owner", null));
        if (args.command.equals("config")) {
            System.out.println("config: " + config.dir.resolve("harness.json"));
            System.out.println("mod: " + config.mod);
            System.out.println("golemCore: " + (config.golemCore == null ? "none (released jars)" : config.golemCore));
            System.out.println("scenarios: " + config.scenarios);
            System.out.println("lib: " + config.lib);
            System.out.println("fixtures: " + config.fixtures);
            System.out.println("out: " + config.out);
            System.out.println("world: " + config.world);
            System.out.println("nodes: " + Nodes.names());
            System.out.println("defaultNodes: " + config.defaultNodes);
            System.out.println("maxClients: " + config.maxClients);
            System.out.println("retentionHours: " + config.retentionHours);
            System.out.println("allNodesMaxClients: " + config.allNodesMaxClients + " (up --all)");
            return 0;
        }
        if (args.command.equals("list")) return list(args);
        if (args.command.equals("diff")) return diff(args);
        State state = State.load();
        state.prune();
        if (args.command.equals("clean")) {
            Cleanup.run(Double.parseDouble(args.get("older-than", Double.toString(config.retentionHours))), state);
            return 0;
        }
        if (config.retentionHours > 0 && List.of("up", "restart", "run", "matrix").contains(args.command)) {
            Cleanup.run(config.retentionHours, state);
        }
        switch (args.command) {
            case "up": return up(args, state);
            case "down": return down(args, state);
            case "restart": {
                down(args, state);
                return up(args, state);
            }
            case "status": return status(state);
            case "logs": return logs(args, state);
            case "spec": {
                Nodes.Node node = Nodes.get(args.require("node"));
                Path log = Paths.out().resolve("gradle").resolve(node.name() + "-" + Launcher.stamp() + ".log");
                LaunchSpec spec = Launcher.spec(node, options(args).props, log);
                System.out.println(spec.mainClass() + " with " + spec.classpath().size() + " classpath entries; spec at " + Paths.specFile(node));
                return 0;
            }
            case "run": return runScenario(args, state);
            case "matrix": return matrix(args, state);
            case "world": return world(args, state);
            case "cmd": case "key": case "type": case "click": case "look": case "lookat": case "use": case "attack":
            case "hotbar": case "tp": case "wait": case "query": case "screenshot": case "exec":
                return drive(args, state);
            default:
                System.err.println("unknown command " + args.command + "\n" + USAGE);
                return 1;
        }
    }

    // ---- lifecycle -------------------------------------------------------------------------

    private static Launcher.Options options(Args args) {
        Launcher.Options o = new Launcher.Options();
        o.build = args.flag("no-build") ? "never" : args.flag("rebuild") ? "always" : "auto";
        o.sodium = !args.flag("no-sodium");
        o.show = args.flag("show") || args.flag("interactive");
        o.interactive = args.flag("interactive");
        o.heap = args.get("heap", o.heap);
        o.worldType = args.get("world-type", "flat");
        if (!o.worldType.equals("flat") && !o.worldType.equals("seeded")) throw new HarnessException("--world-type flat | seeded");
        o.world = args.get("world", o.worldType.equals("seeded") ? Client.SEEDED_WORLD : o.world);
        o.username = args.get("username", null);
        o.server = args.get("server", null);
        o.verbose = args.flag("verbose");
        o.guiScale = Integer.parseInt(args.get("gui-scale", "2"));
        o.props = LaunchProps.requested(args.get("with", null), args.get("without", null), args.get("prop", null));
        String size = args.get("size", null);
        if (size != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{3,5})x(\\d{3,5})").matcher(size);
            if (!m.matches()) throw new HarnessException("--size WIDTHxHEIGHT, e.g. 1920x1080");
            o.width = Integer.parseInt(m.group(1));
            o.height = Integer.parseInt(m.group(2));
            warnIfLargerThanScreen(o.width, o.height);
        }
        return o;
    }

    /**
     * Windows shrinks a window larger than the desktop to fit it (2560x1440 on a 1920x1200 screen became a 1924x1181
     * framebuffer, 2026-10-07), and does it after boot, so {@code status} still shows the requested size at first.
     */
    private static void warnIfLargerThanScreen(int width, int height) {
        try {
            java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
            if (width > screen.width || height > screen.height) {
                System.err.println("[harness] WARNING: --size " + width + "x" + height + " is larger than the screen ("
                        + screen.width + "x" + screen.height + "); the OS will shrink the window. Read the real size"
                        + " from the client's framebuffer, not from the requested one.");
            }
        } catch (Throwable headless) {
            // no display information: nothing to compare against
        }
    }

    private static int up(Args args, State state) {
        // `--all` is the explicit opt-in to run every declared node at once. Without it the ordinary
        // maxClients cap (2) applies, so `--nodes all` alone still refuses past the second client.
        boolean all = args.flag("all");
        if (all && args.has("nodes")) throw new HarnessException("--all and --nodes are exclusive");
        List<Nodes.Node> requested = all ? new ArrayList<>(Nodes.all())
                : args.has("nodes") ? Nodes.parse(args.get("nodes", "")) : Nodes.parse(String.join(",", Nodes.defaultUp()));
        int cap = all ? Config.get().allNodesMaxClients : Config.get().maxClients;
        int max = Integer.parseInt(args.get("max-clients", Integer.toString(cap)));
        Launcher.Options options = options(args);
        if (max > Config.get().maxClients) {
            System.out.println("[harness] running up to " + max + " clients at once (" + options.heap + " heap each; ~2 GB working set per client)."
                    + " Agents: only do this when the user asked for more than two nodes.");
        }
        List<Nodes.Node> nodes = new ArrayList<>();
        for (Nodes.Node node : requested) {
            State.Live live = state.running(node.name()).orElse(null);
            if (live == null) {
                nodes.add(node);
            } else if (!live.mine()) {
                throw new HarnessException(node.name() + " is already running for " + live.owner() + "; it is not yours to use. Pick another"
                        + " node, wait, or work in a worktree of your own");
            } else if (!live.props().equals(options.props)) {
                throw new HarnessException(node.name() + " is up with " + LaunchProps.describe(live.props()) + ", not "
                        + LaunchProps.describe(options.props) + "; use `harness restart`");
            } else {
                System.out.println("[harness] " + node.name() + ": already up on port " + live.port());
            }
        }
        if (nodes.isEmpty()) return 0;
        long live = state.all().values().stream().filter(State.Live::alive).count();
        if (live + nodes.size() > max) {
            throw new HarnessException("refusing to start " + Nodes.namesOf(nodes) + ": " + live + " client(s) already up and --max-clients is "
                    + max + ". Run `harness down` first"
                    + (all ? "." : ", or use `up --all` to run every node at once (only when more than two nodes were asked for)."));
        }
        List<Ports.Claim> elsewhere = Ports.elsewhere();
        if (!elsewhere.isEmpty()) {
            System.out.println("[harness] note: " + elsewhere.size() + " client(s) of other checkouts are also running on this machine (harness status)");
        }
        return Clients.start(nodes, options, state) == 0 ? 0 : 1;
    }

    private static int down(Args args, State state) {
        List<Nodes.Node> named = args.has("nodes") ? Nodes.parse(args.get("nodes", "")) : null;
        int refused = 0;
        for (State.Live live : state.all().values()) {
            boolean wanted = named == null || named.contains(Nodes.get(live.node()));
            if (!wanted) continue;
            if (!live.mine() && !args.flag("force")) {
                System.out.println("[harness] " + live.node() + ": left running, it belongs to " + live.owner() + " (--force stops it anyway)");
                if (named != null) refused++;
                continue;
            }
            Clients.stop(live, state);
        }
        return refused == 0 ? 0 : 1;
    }

    private static int status(State state) {
        if (state.all().isEmpty()) System.out.println("no harness clients running from this checkout");
        for (State.Live live : state.all().values()) {
            StringBuilder line = new StringBuilder(live.node()).append("  pid ").append(live.pid()).append("  port ").append(live.port())
                    .append("  owner ").append(live.mine() ? "you" : live.owner()).append("  ").append(LaunchProps.describe(live.props()));
            try (Client client = Client.connect(live.node(), live.port())) {
                JsonObject s = client.status();
                line.append("  in_world=").append(s.get("in_world")).append("  screen=").append(s.get("screen"))
                        .append("  fps=").append(s.get("fps")).append("  heap=").append(s.get("heap_used_mb")).append('/')
                        .append(s.get("heap_max_mb")).append("MB  focused=").append(s.get("focused"));
                if (s.has("player")) {
                    JsonObject p = s.getAsJsonObject("player");
                    line.append(String.format("  at %.1f %.1f %.1f", p.get("x").getAsDouble(), p.get("y").getAsDouble(), p.get("z").getAsDouble()));
                }
            } catch (RuntimeException e) {
                line.append("  (listener not answering: ").append(e.getMessage()).append(')');
            }
            System.out.println(line);
        }
        for (Ports.Claim claim : Ports.elsewhere()) {
            System.out.println("elsewhere: " + claim.node() + "  pid " + claim.pid() + "  port " + claim.port() + "  owner " + claim.owner()
                    + "  in " + claim.checkout());
        }
        return 0;
    }

    private static int logs(Args args, State state) throws IOException {
        Nodes.Node node = Nodes.get(args.require("node"));
        State.Live live = state.get(node.name()).orElseThrow(() -> new HarnessException(node.name() + " is not up"));
        int lines = Integer.parseInt(args.get("lines", "80"));
        String grep = args.get("grep", null);
        List<String> all = Files.readAllLines(Path.of(live.log()));
        List<String> picked = new ArrayList<>();
        for (String line : all) if (grep == null || line.matches(".*(" + grep + ").*")) picked.add(line);
        for (String line : picked.subList(Math.max(0, picked.size() - lines), picked.size())) System.out.println(line);
        return 0;
    }

    // ---- driving ---------------------------------------------------------------------------

    private static Nodes.Node oneNode(Args args, State state) {
        if (args.has("node")) {
            Nodes.Node node = Nodes.get(args.get("node", ""));
            state.running(node.name()).ifPresent(live -> requireMine(live, args));
            return node;
        }
        List<String> live = state.mine().stream().map(State.Live::node).toList();
        if (live.size() == 1) return Nodes.get(live.get(0));
        throw new HarnessException("--node required (" + (live.isEmpty() ? "you have no client up" : "up: " + live) + ")");
    }

    private static void requireMine(State.Live live, Args args) {
        if (live.mine() || args.flag("force")) return;
        throw new HarnessException(live.node() + " belongs to " + live.owner() + "; --force uses it anyway");
    }

    private static State.Live live(Nodes.Node node, State state) {
        return state.running(node.name()).orElseThrow(() -> new HarnessException(node.name() + " is not up"));
    }

    private static int drive(Args args, State state) {
        Nodes.Node node = oneNode(args, state);
        try (Client client = Client.connect(node.name(), live(node, state).port())) {
            client.setScreenshotDir(Paths.out().resolve("adhoc").resolve(node.name()));
            List<String> p = args.positional;
            JsonObject out;
            switch (args.command) {
                case "cmd":
                    CommandResult result = client.tryCmd(String.join(" ", p));
                    System.out.println(result);
                    return result.failed() ? 1 : 0;
                case "key": client.key(p.get(0), Integer.parseInt(args.get("hold", "1"))); out = null; break;
                case "type": client.type(String.join(" ", p)); out = null; break;
                case "click": client.click(Double.parseDouble(p.get(0)), Double.parseDouble(p.get(1)), Integer.parseInt(args.get("button", "0"))); out = null; break;
                case "look": client.look(Double.parseDouble(p.get(0)), Double.parseDouble(p.get(1))); out = null; break;
                case "lookat": client.lookAt(Integer.parseInt(p.get(0)), Integer.parseInt(p.get(1)), Integer.parseInt(p.get(2))); out = null; break;
                case "use": client.use(Integer.parseInt(args.get("hold", "1"))); out = null; break;
                case "attack": client.attack(Integer.parseInt(args.get("hold", "1"))); out = null; break;
                case "hotbar": client.hotbar(Integer.parseInt(p.get(0))); out = null; break;
                case "tp": client.teleport(Double.parseDouble(p.get(0)), Double.parseDouble(p.get(1)), Double.parseDouble(p.get(2))); out = null; break;
                case "wait": client.waitTicks(Integer.parseInt(p.get(0))); out = null; break;
                case "query": {
                    JsonObject params = new JsonObject();
                    for (String kv : p.subList(1, p.size())) {
                        int eq = kv.indexOf('=');
                        if (eq < 0) continue;
                        String k = kv.substring(0, eq);
                        String v = kv.substring(eq + 1);
                        try {
                            params.addProperty(k, Double.parseDouble(v));
                            if (v.matches("-?\\d+")) params.addProperty(k, Integer.parseInt(v));
                        } catch (NumberFormatException e) {
                            if (v.equals("true") || v.equals("false")) params.addProperty(k, Boolean.parseBoolean(v));
                            else params.addProperty(k, v);
                        }
                    }
                    out = client.query(p.get(0), params);
                    break;
                }
                case "screenshot": {
                    int[] crop = null;
                    if (args.has("crop")) {
                        String[] parts = args.get("crop", "").split(",");
                        crop = new int[] {Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3])};
                    }
                    Path path = client.screenshot(p.isEmpty() ? "shot-" + Launcher.stamp() : p.get(0), crop);
                    System.out.println(path);
                    return 0;
                }
                case "exec": out = client.raw(String.join(" ", p)); break;
                default: throw new HarnessException("unhandled " + args.command);
            }
            if (out != null) System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(out));
            else System.out.println("ok");
            return 0;
        }
    }

    // ---- scenarios and worlds --------------------------------------------------------------

    private static int runScenario(Args args, State state) throws IOException {
        if (args.positional.isEmpty()) throw new HarnessException("run: scenario required");
        ScenarioFile scenario = ScenarioFile.of(args.positional.get(0));
        List<Nodes.Node> nodes = args.has("nodes") ? Nodes.parse(args.get("nodes", ""))
                : state.mine().stream().map(live -> Nodes.get(live.node())).toList();
        if (nodes.isEmpty()) throw new HarnessException("you have no live clients; run `harness up` first");
        for (Nodes.Node node : nodes) state.running(node.name()).ifPresent(live -> requireMine(live, args));
        String label = args.get("label", scenario.name());
        Path outDir = Paths.out().resolve("runs").resolve(Launcher.stamp() + "-" + label);
        Path against = args.has("against") ? Compare.find(args.get("against", "").equals("last") ? label : args.get("against", ""), outDir) : null;
        Runner.Compiled compiled = Runner.compile(scenario.file());
        System.out.println("[harness] running " + scenario.name() + " on " + Nodes.namesOf(nodes) + " -> " + outDir);
        List<Runner.Result> results = Runner.run(scenario, compiled, nodes, state, outDir, args.flag("echo"), reset(args, Runner.Reset.STATE));
        Report.write(outDir, scenario.name(), results);
        for (Runner.Result r : results) {
            System.out.println("  " + Matrix.line(r));
            for (String command : r.commands()) System.out.println("      " + command);
        }
        System.out.println("[harness] report: " + outDir.resolve("report.md"));
        int changed = against == null ? 0 : compare(args, against, outDir, outDir.resolve("diff"));
        return changed > 0 ? 1 : exitCode(results);
    }

    private static Runner.Reset reset(Args args, Runner.Reset usual) {
        return args.flag("no-reset") ? Runner.Reset.NONE : args.flag("fresh") ? Runner.Reset.WORLD : usual;
    }

    private static int matrix(Args args, State state) throws IOException {
        List<ScenarioFile> scenarios = select(args);
        if (scenarios.isEmpty()) throw new HarnessException("matrix: no scenario matches");
        long live = state.all().values().stream().filter(State.Live::alive).count();
        if (live > 0) throw new HarnessException("matrix starts its own clients, but " + live + " are up; run `harness down` first");
        int clients = Integer.parseInt(args.get("max-clients", Integer.toString(Config.get().maxClients)));
        Path out = Paths.out().resolve("runs").resolve(Launcher.stamp() + "-" + args.get("label", "matrix"));
        List<Nodes.Node> nodes = Nodes.parse(args.get("nodes", "all"));
        System.out.println("[harness] " + scenarios.size() + " scenario(s) on " + Nodes.namesOf(nodes) + ", " + clients + " client(s) at a time -> " + out);
        return exitCode(new Matrix(state, options(args), clients, reset(args, Runner.Reset.WORLD), args.flag("echo"), out, nodes).run(scenarios));
    }

    private static int exitCode(List<Runner.Result> results) {
        if (results.stream().anyMatch(Runner.Result::failed)) return 1;
        return results.stream().allMatch(r -> r.status() == Runner.Status.SKIPPED) ? NOTHING_TESTED : 0;
    }

    /** The scenarios a matrix or list names. One marked manual is only taken when its exact name is given. */
    private static List<ScenarioFile> select(Args args) throws IOException {
        List<ScenarioFile> out = new ArrayList<>();
        for (String name : args.positional) if (!name.contains("*")) out.add(ScenarioFile.of(name));
        List<String> patterns = args.positional.stream().filter(name -> name.contains("*")).toList();
        String tag = args.get("tag", null);
        if (patterns.isEmpty() && tag == null && !args.flag("all-scenarios")) return out;
        for (ScenarioFile scenario : ScenarioFile.all()) {
            boolean named = patterns.stream().anyMatch(pattern -> scenario.name().matches(pattern.replace("*", ".*")));
            boolean wanted = args.flag("all-scenarios") || named || tag != null && scenario.tags().contains(tag);
            if (wanted && scenario.manual().isEmpty() && !out.contains(scenario)) out.add(scenario);
        }
        return out;
    }

    private static int list(Args args) throws IOException {
        String tag = args.get("tag", null);
        List<String> patterns = args.positional;
        int shown = 0;
        for (ScenarioFile scenario : ScenarioFile.all()) {
            if (tag != null && !scenario.tags().contains(tag)) continue;
            if (!patterns.isEmpty() && patterns.stream().noneMatch(pattern -> scenario.name().matches(pattern.replace("*", ".*")))) continue;
            List<String> needs = new ArrayList<>();
            if (!scenario.on().isEmpty()) needs.add("on " + String.join(", ", scenario.on()));
            if (!scenario.with().isEmpty()) needs.add(LaunchProps.describe(scenario.props()));
            if (!scenario.env().isEmpty()) needs.add("env " + String.join(", ", scenario.env()));
            if (!scenario.tags().isEmpty()) needs.add("tags " + String.join(", ", scenario.tags()));
            if (scenario.keepState()) needs.add("keeps state");
            if (!scenario.manual().isEmpty()) needs.add("manual: " + scenario.manual());
            System.out.println(scenario.name() + (needs.isEmpty() ? "" : "  [" + String.join("; ", needs) + "]"));
            shown++;
        }
        System.out.println(shown + " scenario(s)");
        return 0;
    }

    private static int diff(Args args) throws IOException {
        if (args.positional.size() != 2) throw new HarnessException("diff: two runs required");
        Path after = Compare.find(args.positional.get(1), null);
        Path before = Compare.find(args.positional.get(0), after);
        return compare(args, before, after, Paths.out().resolve("runs").resolve(Launcher.stamp() + "-diff")) > 0 ? 1 : 0;
    }

    private static int compare(Args args, Path before, Path after, Path out) throws IOException {
        System.out.println("[harness] comparing with " + before);
        return Compare.run(before, after, Integer.parseInt(args.get("tolerance", "2")), Integer.parseInt(args.get("max-pixels", "0")), out);
    }

    private static int world(Args args, State state) throws IOException {
        if (args.positional.isEmpty()) throw new HarnessException("world: snapshot | reset | create");
        String action = args.positional.get(0);
        Nodes.Node node = oneNode(args, state);
        String world = args.get("world", state.get(node.name()).map(State.Live::world).orElse("harness"));
        boolean live = state.get(node.name()).map(State.Live::alive).orElse(false);
        switch (action) {
            case "snapshot": {
                if (live) {
                    try (Client client = Client.connect(node.name(), live(node, state).port())) {
                        client.leaveWorld(60_000L);
                        World.snapshot(node, world);
                        client.joinWorld(world, 180_000L);
                    }
                } else {
                    World.snapshot(node, world);
                }
                return 0;
            }
            case "reset": {
                if (live) {
                    try (Client client = Client.connect(node.name(), live(node, state).port())) {
                        World.reset(node, client, world);
                    }
                } else {
                    World.restore(node, world);
                    System.out.println("[harness] " + node.name() + ": save restored (client not running)");
                }
                return 0;
            }
            case "create": {
                if (!live) throw new HarnessException(node.name() + " must be up to create a world");
                try (Client client = Client.connect(node.name(), live(node, state).port())) {
                    if (client.status().get("in_world").getAsBoolean()) client.leaveWorld(60_000L);
                    String type = args.get("world-type", "flat");
                    client.createWorld(world, type, Client.SEEDED_WORLD_SEED, 420_000L);
                    if (type.equals("seeded")) client.freezeWorld();
                    client.leaveWorld(60_000L);
                    World.snapshot(node, world);
                    client.joinWorld(world, 180_000L);
                }
                return 0;
            }
            default:
                throw new HarnessException("world: snapshot | reset | create");
        }
    }

    /** Tiny argument parser: {@code --key value}, {@code --flag}, positionals. */
    static final class Args {
        final String command;
        final Map<String, String> options = new LinkedHashMap<>();
        final List<String> positional = new ArrayList<>();
        private static final List<String> FLAGS = List.of("no-build", "rebuild", "no-sodium", "show", "all", "echo", "verbose",
                "force", "fresh", "no-reset", "all-scenarios", "interactive");

        private Args(String command) {
            this.command = command;
        }

        static Args parse(String[] argv) {
            Args args = new Args(argv[0]);
            for (int i = 1; i < argv.length; i++) {
                String a = argv[i];
                if (a.startsWith("--")) {
                    String key = a.substring(2);
                    int eq = key.indexOf('=');
                    if (eq >= 0) {
                        args.options.put(key.substring(0, eq), key.substring(eq + 1));
                    } else if (FLAGS.contains(key) || i + 1 >= argv.length || argv[i + 1].startsWith("--")) {
                        args.options.put(key, "true");
                    } else {
                        args.options.put(key, argv[++i]);
                    }
                } else {
                    args.positional.add(a);
                }
            }
            return args;
        }

        boolean has(String key) {
            return options.containsKey(key);
        }

        boolean flag(String key) {
            return "true".equals(options.get(key));
        }

        String get(String key, String fallback) {
            return options.getOrDefault(key, fallback);
        }

        String require(String key) {
            String v = options.get(key);
            if (v == null) throw new HarnessException("--" + key + " is required");
            return v;
        }
    }
}
