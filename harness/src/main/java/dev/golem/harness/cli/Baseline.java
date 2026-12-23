package dev.golem.harness.cli;

import com.google.gson.JsonObject;
import dev.golem.harness.api.Client;
import java.io.IOException;
import java.util.List;

/**
 * The state every scenario starts from: options, pacing, camera and game rules as at launch, a living creative player
 * with empty hands and no effects, peaceful, noon, clear weather, an empty chat, in the world the client was started in.
 */
final class Baseline {

    private Baseline() {}

    /** With {@code fresh}, worlds changed since their snapshot are restored too, which takes several seconds. */
    static void apply(Client client, Nodes.Node node, String home, boolean fresh) throws IOException {
        client.send("reset_state");
        JsonObject status = client.status();
        boolean connected = status.get("in_world").getAsBoolean() && !status.get("singleplayer").getAsBoolean();
        if (connected) return; // a dedicated server's world is not the harness's to reset
        if (fresh) restore(client, node, home);
        else client.useWorld(home, home.equals(Client.SEEDED_WORLD) ? "seeded" : "flat");
        String screen = client.screenClass();
        if (screen != null && screen.contains("DeathScreen")) {
            client.clickWidget("Respawn");
            client.waitScreen("none", 10_000L);
        } else if (screen != null) {
            client.closeScreen();
        }
        for (String command : List.of("gamemode creative", "difficulty peaceful", "gamerule doDaylightCycle false",
                "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 6000", "weather clear",
                "effect clear @s", "clear @s")) {
            client.tryCmd(command);
        }
        client.send("clear_chat");
        client.hotbar(1);
        client.waitTicks(2);
    }

    private static void restore(Client client, Nodes.Node node, String home) throws IOException {
        if (client.currentWorld() != null) client.leaveWorld(60_000L);
        for (String world : List.of(home, Client.SEEDED_WORLD)) {
            if (World.changed(node, world)) World.restore(node, world);
        }
        client.useWorld(home, home.equals(Client.SEEDED_WORLD) ? "seeded" : "flat");
    }
}
