package dev.golem.harness.cli;

import dev.golem.harness.api.Client;
import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Starts and stops the clients of this checkout. */
final class Clients {

    private Clients() {}

    /**
     * Starts one client per node. One Gradle run captures every launch that needs rebuilding (none when the inputs are
     * unchanged); each client is launched the moment its own spec lands, so it boots while Gradle still builds the next
     * node. Returns how many did not reach their world.
     */
    static int start(List<Nodes.Node> nodes, Launcher.Options options, State state) {
        List<Nodes.Node> build = new ArrayList<>();
        for (Nodes.Node node : nodes) {
            if (needsBuild(node, options)) build.add(node);
            else System.out.println("[harness] " + node.name() + ": build inputs unchanged since the last capture, skipping Gradle"
                    + (options.build.equals("never") ? "" : " (--rebuild forces it)"));
        }
        Launcher.Capture capture = null;
        if (!build.isEmpty()) {
            Path log = Paths.out().resolve("gradle").resolve(String.join("+", Nodes.namesOf(build)) + "-" + Launcher.stamp() + ".log");
            try {
                capture = Launcher.Capture.start(build, options.props, log);
            } catch (HarnessException e) {
                System.err.println("[harness] " + e.getMessage());
                return nodes.size();
            }
        }

        AtomicInteger failures = new AtomicInteger();
        List<Thread> waiters = new ArrayList<>();
        // Launch in whichever order Gradle finishes the captures, not the order the nodes were named.
        List<Nodes.Node> pending = new ArrayList<>(nodes);
        while (!pending.isEmpty()) {
            Nodes.Node node = null;
            for (Nodes.Node candidate : pending) {
                try {
                    if (capture == null || !build.contains(candidate) || capture.ready(candidate)) {
                        node = candidate;
                        break;
                    }
                } catch (HarnessException e) {
                    System.err.println("[harness] " + candidate.name() + ": " + e.getMessage());
                    pending.remove(candidate);
                    failures.incrementAndGet();
                    break;
                }
            }
            if (node == null) {
                if (!pending.isEmpty()) Launcher.sleep(250);
                continue;
            }
            pending.remove(node);
            launch(node, options, state, waiters, failures);
        }
        for (Thread waiter : waiters) {
            try {
                waiter.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (capture != null) capture.join();
        return failures.get();
    }

    private static boolean needsBuild(Nodes.Node node, Launcher.Options options) {
        switch (options.build) {
            case "always": return true;
            case "never":
                if (!Files.exists(Paths.specFile(node))) return true;
                try {
                    Map<String, String> saved = LaunchSpec.read(Paths.specFile(node)).props();
                    if (saved.equals(options.props)) return false;
                    throw new HarnessException(node.name() + ": the saved launch was captured with " + LaunchProps.describe(saved)
                            + ", not " + LaunchProps.describe(options.props) + "; ask for the same options or drop --no-build");
                } catch (IOException e) {
                    throw new HarnessException(node.name() + ": cannot read the saved launch: " + e.getMessage(), e);
                }
            default: return !Launcher.specCurrent(node, options.props);
        }
    }

    /** Launches one client from its captured spec and starts a thread that waits for it to reach its world. */
    private static void launch(Nodes.Node node, Launcher.Options options, State state, List<Thread> waiters, AtomicInteger failures) {
        int port = 0;
        try {
            LaunchSpec spec = LaunchSpec.read(Paths.specFile(node));
            Launcher.prepareRunDir(node, options);
            boolean worldExists = options.server != null || World.exists(node, options.world);
            Path log = Paths.out().resolve("clients").resolve(node.name() + "-" + Launcher.stamp() + ".log");
            Files.createDirectories(log.getParent());
            int claimed = port = Ports.claim(node);
            System.out.println("[harness] " + node.name() + ": launching (heap " + options.heap + ", port " + port
                    + (options.server != null ? ", joining server " + options.server : worldExists ? ", quick play '" + options.world + "'" : ", no world yet") + ")");
            Process process = Launcher.launch(node, spec, options, port, log, worldExists);
            Ports.hand(port, node, process.pid());
            state.put(new State.Live(node.name(), process.pid(), port, Paths.runDir(node).toString(), log.toString(),
                    options.world, System.currentTimeMillis(), Owner.current(), spec.props()));
            Thread waiter = new Thread(() -> {
                if (!await(node, claimed, process, options, worldExists, log, state)) failures.incrementAndGet();
            }, "harness-up-" + node.name());
            waiter.start();
            waiters.add(waiter);
        } catch (HarnessException | IOException e) {
            System.err.println("[harness] " + node.name() + ": " + e.getMessage());
            if (port != 0) Ports.release(port);
            failures.incrementAndGet();
        }
    }

    /** Waits for one launched client to reach its world (taking the first snapshot if it made the world). */
    private static boolean await(Nodes.Node node, int port, Process process, Launcher.Options options, boolean worldExists, Path log, State state) {
        try {
            Launcher.waitReady(node, port, process, options, worldExists);
        } catch (HarnessException e) {
            System.err.println("[harness] " + node.name() + ": " + e.getMessage() + "\n" + Gradle.tail(log, 40));
            if (process.isAlive()) process.destroyForcibly();
            state.remove(node.name());
            Ports.release(port);
            return false;
        }
        if (!worldExists) {
            // First boot created the world; the client must leave it for a clean copy of the save.
            try (Client client = Client.connect(node.name(), port)) {
                client.leaveWorld(60_000L);
                World.snapshot(node, options.world);
                client.joinWorld(options.world, 180_000L);
            } catch (HarnessException | IOException e) {
                System.err.println("[harness] " + node.name() + ": first world snapshot failed: " + e.getMessage());
                return false;
            }
        }
        return true;
    }

    /** Asks the client to quit, and kills it when it has not after 20 seconds. */
    static void stop(State.Live live, State state) {
        if (live.alive()) {
            try (Client client = Client.connect(live.node(), live.port())) {
                client.stop();
            } catch (RuntimeException ignored) {
                // not answering: killed below
            }
            ProcessHandle.of(live.pid()).ifPresent(handle -> {
                long deadline = System.currentTimeMillis() + 20_000L;
                while (handle.isAlive() && System.currentTimeMillis() < deadline) Launcher.sleep(500);
                if (handle.isAlive()) {
                    handle.descendants().forEach(ProcessHandle::destroyForcibly);
                    handle.destroyForcibly();
                }
            });
            System.out.println("[harness] " + live.node() + ": stopped");
        }
        state.remove(live.node());
        Ports.release(live.port());
    }
}
