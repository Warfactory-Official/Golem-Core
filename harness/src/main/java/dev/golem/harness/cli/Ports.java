package dev.golem.harness.cli;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Listener ports, shared by every checkout on this machine. A client takes its node's port from harness.json when it is
 * free and otherwise the next one 100 higher, so worktrees need no edited configuration. One file per claimed port in
 * {@code ~/.golem-harness/clients} names the process, node, checkout and owner; a dead process's claim is void.
 */
final class Ports {

    private static final int STEP = 100;
    private static final int TRIES = 20;

    /** A claimed port. */
    record Claim(int port, long pid, String node, String checkout, String owner) {
        boolean alive() {
            return ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
        }
    }

    private Ports() {}

    private static Path dir() {
        return Path.of(System.getProperty("user.home"), ".golem-harness", "clients");
    }

    /** Claims a port for {@code node} in this process's name; {@link #hand} passes it to the client. */
    static int claim(Nodes.Node node) {
        try {
            Files.createDirectories(dir());
            for (int i = 0; i < TRIES; i++) {
                int port = node.port() + i * STEP;
                Path file = dir().resolve(port + ".json");
                Claim held = read(file);
                if (held != null ? held.alive() : beingWritten(file)) continue;
                Files.deleteIfExists(file);
                if (!free(port)) continue;
                try {
                    Files.writeString(file, json(node, ProcessHandle.current().pid()), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                    return port;
                } catch (FileAlreadyExistsException e) {
                    // another checkout claimed it first: try the next one
                }
            }
        } catch (IOException e) {
            throw new HarnessException("cannot claim a listener port: " + e, e);
        }
        throw new HarnessException(node.name() + ": ports " + node.port() + " to " + (node.port() + (TRIES - 1) * STEP) + " are all taken");
    }

    static void hand(int port, Nodes.Node node, long pid) throws IOException {
        Files.writeString(dir().resolve(port + ".json"), json(node, pid), StandardCharsets.UTF_8);
    }

    static void release(int port) {
        try {
            Files.deleteIfExists(dir().resolve(port + ".json"));
        } catch (IOException e) {
            System.err.println("[harness] cannot release port " + port + ": " + e);
        }
    }

    /** Live clients started from other checkouts. */
    static List<Claim> elsewhere() {
        List<Claim> out = new ArrayList<>();
        if (!Files.isDirectory(dir())) return out;
        String here = Config.get().dir.toString();
        try (Stream<Path> files = Files.list(dir())) {
            for (Path file : files.sorted().toList()) {
                Claim claim = read(file);
                if (claim != null && claim.alive() && !claim.checkout().equals(here)) out.add(claim);
            }
        } catch (IOException e) {
            System.err.println("[harness] cannot list the clients of other checkouts: " + e);
        }
        return out;
    }

    /** A claim without readable content is another process's, a moment old; an older one is damaged. */
    private static boolean beingWritten(Path file) throws IOException {
        return Files.exists(file) && System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis() < 5_000L;
    }

    private static boolean free(int port) {
        try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getByName("127.0.0.1"))) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String json(Nodes.Node node, long pid) {
        JsonObject json = new JsonObject();
        json.addProperty("pid", pid);
        json.addProperty("node", node.name());
        json.addProperty("checkout", Config.get().dir.toString());
        json.addProperty("owner", Owner.current());
        return json.toString();
    }

    private static Claim read(Path file) {
        if (!Files.exists(file)) return null;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            int port = Integer.parseInt(file.getFileName().toString().replace(".json", ""));
            return new Claim(port, json.get("pid").getAsLong(), json.get("node").getAsString(),
                    json.get("checkout").getAsString(), json.get("owner").getAsString());
        } catch (IOException | RuntimeException e) {
            return null; // half-written or damaged, see beingWritten
        }
    }
}
