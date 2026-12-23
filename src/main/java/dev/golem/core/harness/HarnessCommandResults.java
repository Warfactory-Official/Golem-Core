package dev.golem.core.harness;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;

/**
 * What the integrated server made of each slash command the harness sent. The command still travels as the player's own
 * chat command, so client commands and packet order stay as they are; {@code MixinHarnessCommands} reports when the
 * server runs it and every error it sends back.
 */
public final class HarnessCommandResults {

    /** Server ticks after which a command the server has not started was taken by a client command instead. */
    private static final int CLIENT_COMMAND_TICKS = 4;
    /** A server too busy for this long gets its command reported by a later reply. */
    private static final long PATIENCE_NANOS = 20_000_000_000L;

    private static final class Sent {
        final String text;
        final List<String> keys = new ArrayList<>();
        final StringBuilder message = new StringBuilder();
        volatile boolean started;
        volatile boolean done;
        boolean given;

        Sent(String text) {
            this.text = text;
        }
    }

    private static final ConcurrentLinkedQueue<Sent> queue = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<Sent> late = new ConcurrentLinkedQueue<>();
    private static Sent running;
    private static int depth;

    private HarnessCommandResults() {}

    /** Sends the command and answers once the server has run it. */
    static Object send(Minecraft minecraft, String text) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            minecraft.player.connection.sendCommand(text);
            return reply(null);
        }
        Sent sent = new Sent(text);
        queue.add(sent);
        int startTick = server.getTickCount();
        long startNanos = System.nanoTime();
        minecraft.player.connection.sendCommand(text);
        return (HarnessServer.Pending) mc -> {
            if (sent.done) return reply(sent);
            if (!sent.started && server.getTickCount() - startTick >= CLIENT_COMMAND_TICKS) {
                queue.remove(sent);
                return reply(null);
            }
            if (System.nanoTime() - startNanos < PATIENCE_NANOS && server.isRunning()) return null;
            synchronized (sent) {
                if (sent.done) return reply(sent);
                sent.given = true;
            }
            return reply(null);
        };
    }

    /** Commands that failed after their own reply had gone out. */
    static JsonObject late() {
        JsonArray list = new JsonArray();
        for (Sent sent; (sent = late.poll()) != null; ) list.add(json(sent));
        JsonObject json = Json.ok();
        json.add("failures", list);
        return json;
    }

    private static JsonObject reply(Sent sent) {
        JsonObject json = sent == null ? Json.ok() : json(sent);
        json.addProperty("ok", true);
        json.addProperty("checked", sent != null);
        return json;
    }

    private static JsonObject json(Sent sent) {
        JsonObject json = new JsonObject();
        json.addProperty("command", sent.text);
        JsonArray keys = new JsonArray();
        sent.keys.forEach(keys::add);
        json.add("error_keys", keys);
        json.addProperty("error", sent.message.toString());
        return json;
    }

    /** Server thread: a command starts. Commands it runs itself belong to it. */
    public static void begin(String text) {
        if (running != null) {
            depth++;
            return;
        }
        for (Sent sent : queue) {
            if (!sent.text.equals(text)) continue;
            queue.remove(sent);
            sent.started = true;
            running = sent;
            depth = 1;
            return;
        }
    }

    public static void end() {
        if (running == null || --depth > 0) return;
        Sent sent = running;
        running = null;
        synchronized (sent) {
            sent.done = true;
            if (sent.given && sent.message.length() > 0) late.add(sent);
        }
    }

    /** Server thread: the running command reports an error to its sender. */
    public static void failure(Component message) {
        Sent sent = running;
        if (sent == null) return;
        if (message.getContents() instanceof TranslatableContents translated) sent.keys.add(translated.getKey());
        if (sent.message.length() > 0) sent.message.append(' ');
        sent.message.append(message.getString());
    }
}
