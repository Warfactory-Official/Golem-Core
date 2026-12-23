package dev.golem.harness.cli;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Live clients of this checkout: {@code .harness/state.json}, node name to process facts. Several CLI processes share
 * it, so every change is made to a fresh read under a file lock.
 */
public final class State {

    /** {@code props} are the Gradle properties the client was launched with, {@code owner} who started it. */
    public record Live(String node, long pid, int port, String runDir, String log, String world, long startedAt,
                       String owner, Map<String, String> props) {
        public boolean alive() {
            return ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
        }

        public boolean mine() {
            return owner.isBlank() || owner.equals(Owner.current());
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, Live> live = new LinkedHashMap<>();

    public static State load() {
        State state = new State();
        state.live.putAll(read());
        return state;
    }

    private static Path file() {
        return Paths.state().resolve("state.json");
    }

    private static Map<String, Live> read() {
        Map<String, Live> out = new LinkedHashMap<>();
        if (!Files.exists(file())) return out;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : json.keySet()) {
                JsonObject o = json.getAsJsonObject(key);
                Map<String, String> props = new TreeMap<>();
                if (o.has("props")) {
                    JsonObject p = o.getAsJsonObject("props");
                    for (String name : p.keySet()) props.put(name, p.get(name).getAsString());
                }
                out.put(key, new Live(key, o.get("pid").getAsLong(), o.get("port").getAsInt(),
                        o.get("runDir").getAsString(), o.get("log").getAsString(), o.get("world").getAsString(),
                        o.get("startedAt").getAsLong(), o.has("owner") ? o.get("owner").getAsString() : "", props));
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[harness] ignoring unreadable state file: " + e);
        }
        return out;
    }

    private static void write(Map<String, Live> entries) throws IOException {
        JsonObject json = new JsonObject();
        for (Live l : entries.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("pid", l.pid());
            o.addProperty("port", l.port());
            o.addProperty("runDir", l.runDir());
            o.addProperty("log", l.log());
            o.addProperty("world", l.world());
            o.addProperty("startedAt", l.startedAt());
            o.addProperty("owner", l.owner());
            JsonObject props = new JsonObject();
            l.props().forEach(props::addProperty);
            o.add("props", props);
            json.add(l.node(), o);
        }
        Path tmp = Paths.state().resolve("state.json.tmp");
        Files.writeString(tmp, GSON.toJson(json), StandardCharsets.UTF_8);
        Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
    }

    private synchronized void change(Consumer<Map<String, Live>> change) {
        try {
            Files.createDirectories(Paths.state());
            try (FileChannel channel = FileChannel.open(Paths.state().resolve("state.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 FileLock lock = channel.lock()) {
                Map<String, Live> entries = read();
                change.accept(entries);
                write(entries);
                live.clear();
                live.putAll(entries);
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot write state: " + e, e);
        }
    }

    /** Drops entries whose process has died, and their ports. */
    public synchronized void prune() {
        List<Live> dead = live.values().stream().filter(l -> !l.alive()).toList();
        if (dead.isEmpty()) return;
        change(entries -> entries.values().removeIf(l -> !l.alive()));
        for (Live l : dead) Ports.release(l.port());
    }

    /** A snapshot: {@code up} adds and removes entries from several threads while it waits for clients. */
    public synchronized Map<String, Live> all() {
        return new LinkedHashMap<>(live);
    }

    /** Running clients of the current owner. */
    public List<Live> mine() {
        return all().values().stream().filter(l -> l.alive() && l.mine()).toList();
    }

    public synchronized Optional<Live> get(String node) {
        return Optional.ofNullable(live.get(node));
    }

    /** The running client of a node, or empty. */
    public Optional<Live> running(String node) {
        return get(node).filter(Live::alive);
    }

    public void put(Live l) {
        change(entries -> entries.put(l.node(), l));
    }

    public void remove(String node) {
        change(entries -> entries.remove(node));
    }
}
