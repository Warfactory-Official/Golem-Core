package dev.golem.core.harness;

import dev.golem.core.world.WorldRules;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
//? if >=1.21.11 {
import net.minecraft.world.level.gamerules.GameRules;
//?} else {
/*import net.minecraft.world.level.GameRules;
*///?}

/** Undoes what a scenario changed in the client and on the server, so the next one starts from the same state. */
final class HarnessReset {

    /** The value each option had before the first change since the last reset. */
    private static final Map<String, String> originals = new LinkedHashMap<>();

    private HarnessReset() {}

    static void changed(String option, String previous) {
        originals.putIfAbsent(option, previous);
    }

    /** Options, camera, held keys, tick rate and game rules, vanilla's and those mods declare. */
    static Object all(Minecraft minecraft) {
        HarnessCamera.stop();
        HarnessInput.releaseAll(minecraft);
        Map<String, String> changed = new LinkedHashMap<>(originals);
        changed.forEach((option, value) -> HarnessCommands.setOption(minecraft, option, value));
        originals.clear();
        MinecraftServer server = minecraft.getSingleplayerServer();
        HarnessPacing.reset(server);
        if (server == null) return null;
        var done = server.submit(() -> {
            //? if >=1.21.11 {
            server.overworld().getGameRules().setAll(new GameRules(server.getWorldData().enabledFeatures()), server);
            //?} elif >=1.21.2 {
            /*server.overworld().getGameRules().assignFrom(new GameRules(server.getWorldData().enabledFeatures()), server);
            *///?} else {
            /*server.overworld().getGameRules().assignFrom(new GameRules(), server);
            *///?}
            WorldRules.resetAll(server);
        });
        return (HarnessServer.Pending) mc -> {
            if (!done.isDone()) return null;
            done.join();
            return Json.ok();
        };
    }
}
