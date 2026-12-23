package dev.golem.harness.cli;

import dev.golem.harness.api.Client;
import dev.golem.harness.api.CommandResult;
import dev.golem.harness.api.Expect;
import dev.golem.harness.api.HarnessException;
import dev.golem.harness.api.Scenario;
import dev.golem.harness.api.SkipException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** Compiles a single-file scenario in memory and runs it against every requested live client. */
public final class Runner {

    /** SKIPPED: does not apply to that node or launch. LOOK: ran, but checked nothing, so its shots must be looked at. */
    public enum Status { PASS, FAIL, SKIPPED, LOOK }

    /** {@code commands} are the slash commands that failed, whatever the status. */
    public record Result(String node, Status status, String message, String stack, long millis, List<String> screenshots,
                         List<String> transcript, List<String> commands) {

        static Result skipped(String node, String reason) {
            return new Result(node, Status.SKIPPED, reason, "", 0, List.of(), List.of(), List.of());
        }

        static Result failed(String node, String message, String stack, long millis) {
            return new Result(node, Status.FAIL, message, stack, millis, List.of(), List.of(), List.of());
        }

        public boolean failed() {
            return status == Status.FAIL;
        }
    }

    /** How a run treats what earlier scenarios left behind. */
    public enum Reset { STATE, WORLD, NONE }

    /** A compiled scenario. Every node gets its own instance and its own static fields. */
    public static final class Compiled {
        private final String className;
        private final Map<String, ByteArrayOutputStream> classes;

        private Compiled(String className, Map<String, ByteArrayOutputStream> classes) {
            this.className = className;
            this.classes = classes;
        }

        Scenario create() {
            ClassLoader loader = new ClassLoader(Runner.class.getClassLoader()) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                    ByteArrayOutputStream bytes = classes.get(name);
                    if (bytes == null) throw new ClassNotFoundException(name);
                    byte[] b = bytes.toByteArray();
                    return defineClass(name, b, 0, b.length);
                }
            };
            try {
                Class<?> type = loader.loadClass(className);
                if (!Scenario.class.isAssignableFrom(type)) {
                    throw new HarnessException(className + " does not implement dev.golem.harness.api.Scenario");
                }
                return (Scenario) type.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new HarnessException("cannot instantiate " + className + ": " + e, e);
            }
        }
    }

    private Runner() {}

    /** Compiles the scenario, with the mod's {@code harness/lib} on the source path for the helpers it names. */
    public static Compiled compile(Path source) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new HarnessException("no Java compiler: run the harness on a JDK, not a JRE");
        String code = Files.readString(source, StandardCharsets.UTF_8);
        String className = className(source, code);
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StandardJavaFileManager standard = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
        Map<String, ByteArrayOutputStream> classes = new HashMap<>();
        JavaFileManager manager = new ForwardingJavaFileManager<>(standard) {
            @Override
            public JavaFileObject getJavaFileForOutput(Location location, String name, JavaFileObject.Kind kind, FileObject sibling) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                classes.put(name, bytes);
                return new SimpleJavaFileObject(URI.create("mem:///" + name.replace('.', '/') + kind.extension), kind) {
                    @Override
                    public OutputStream openOutputStream() {
                        return bytes;
                    }
                };
            }
        };
        JavaFileObject unit = new SimpleJavaFileObject(URI.create("string:///" + className.replace('.', '/') + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return code;
            }
        };
        List<String> options = new ArrayList<>(List.of("-classpath", System.getProperty("java.class.path"), "-proc:none", "-Xlint:none",
                "-implicit:class"));
        // An explicit source path, even an empty one: without it javac also searches the class path for sources.
        options.add("-sourcepath");
        options.add(Files.isDirectory(Paths.lib()) ? Paths.lib().toString() : "");
        boolean ok = compiler.getTask(null, manager, diagnostics, options, null, List.of(unit)).call();
        if (!ok) {
            StringBuilder sb = new StringBuilder("scenario does not compile: " + source + "\n");
            for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
                if (d.getKind() != Diagnostic.Kind.ERROR) continue;
                sb.append("  line ").append(d.getLineNumber()).append(": ").append(d.getMessage(null)).append('\n');
            }
            throw new HarnessException(sb.toString());
        }
        return new Compiled(className, classes);
    }

    private static String className(Path source, String code) {
        String file = source.getFileName().toString().replaceFirst("\\.java$", "");
        Matcher pkg = Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE).matcher(code);
        Matcher cls = Pattern.compile("public\\s+(?:final\\s+)?class\\s+(\\w+)").matcher(code);
        String name = cls.find() ? cls.group(1) : file;
        return pkg.find() ? pkg.group(1) + "." + name : name;
    }

    /** Runs the scenario once per node in parallel; each client gets its own screenshot folder. */
    public static List<Result> run(ScenarioFile file, Compiled scenario, List<Nodes.Node> nodes, State state, Path outDir,
                                   boolean echo, Reset reset) {
        Client.flatWorld = Config.get().world;
        Client.worldFiles = new Client.WorldFiles() {
            @Override
            public void snapshot(String node, String world) throws IOException {
                World.snapshot(Nodes.get(node), world);
            }

            @Override
            public void restore(String node, String world) throws IOException {
                World.restore(Nodes.get(node), world);
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, nodes.size()));
        List<Future<Result>> futures = new ArrayList<>();
        for (Nodes.Node node : nodes) {
            futures.add(pool.submit(() -> runOne(file, scenario, node, state, outDir, echo, reset)));
        }
        List<Result> results = new ArrayList<>();
        for (int i = 0; i < futures.size(); i++) {
            try {
                results.add(futures.get(i).get());
            } catch (Exception e) {
                results.add(Result.failed(nodes.get(i).name(), "runner failure: " + e, stack(e), 0));
            }
        }
        pool.shutdown();
        return results;
    }

    private static Result runOne(ScenarioFile file, Compiled scenario, Nodes.Node node, State state, Path outDir, boolean echo, Reset reset) {
        long start = System.currentTimeMillis();
        State.Live live = state.running(node.name()).orElse(null);
        if (live == null) {
            return Result.failed(node.name(), "client not running (harness up --nodes " + node.name() + ")", "", 0);
        }
        String skip = file.skipReason(node, live.props());
        if (skip != null) return Result.skipped(node.name(), skip);
        Path shots = Client.ensureDir(outDir.resolve(node.name()));
        try (Client client = Client.connect(node.name(), live.port())) {
            client.setScreenshotDir(shots);
            client.setLaunchProps(live.props());
            client.echo = echo;
            Status status;
            String message, stack = "";
            try {
                if (reset != Reset.NONE && !file.keepState()) Baseline.apply(client, node, live.world(), reset == Reset.WORLD);
                Expect.startCounting();
                scenario.create().run(client);
                client.collectLateFailures();
                List<String> failed = failures(client);
                if (!failed.isEmpty() && Config.get().failOnCommands) {
                    status = Status.FAIL;
                    message = failed.size() + " command(s) failed, the first: " + failed.get(0);
                } else if (Expect.counted() == 0 && !file.ownChecks()) {
                    status = Status.LOOK;
                    message = "checked nothing: look at its " + client.screenshots().size() + " screenshot(s)";
                } else {
                    status = Status.PASS;
                    message = "passed";
                }
            } catch (SkipException e) {
                status = Status.SKIPPED;
                message = e.getMessage();
            } catch (Throwable t) {
                status = Status.FAIL;
                message = t instanceof HarnessException ? t.getMessage() : t.toString();
                stack = stack(t);
                try {
                    client.screenshot("failure");
                } catch (RuntimeException ignored) {
                    // the client may be gone
                }
            } finally {
                try {
                    client.releaseAll();
                } catch (RuntimeException ignored) {
                    // the client may be gone
                }
            }
            return new Result(node.name(), status, message, stack, System.currentTimeMillis() - start, client.screenshots(),
                    client.transcript(), failures(client));
        } catch (HarnessException e) {
            return Result.failed(node.name(), e.getMessage(), stack(e), System.currentTimeMillis() - start);
        }
    }

    private static List<String> failures(Client client) {
        return client.failedCommands().stream().map(CommandResult::toString).toList();
    }

    static String stack(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
