import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.golem.harness.api.Client;
import dev.golem.harness.api.Expect;
import dev.golem.harness.api.Fixtures;
import dev.golem.harness.api.Pixels;
import dev.golem.harness.api.Runs;
import dev.golem.harness.api.Scenario;
import java.nio.file.Path;

/**
 * The probe's gem machine (src/probe): instanced by GemRender's Flywheel, then drawn by its GemBER with the backend off,
 * with static meshes on and off, then on the instancing backend. Under a shader pack Colorwheel instances it, else only
 * the GemBER draws it. The pack run walls off the sun: a pack may shade instances differently from block entities there.
 */
@Runs(on = {"1.21.11", "26.1"}, with = "gemrender")
public final class ProbeGemMachine implements Scenario {

    private static final int X = 0, Y = -60, Z = 4;
    private static final String SUN_WALL = "/fill 5 " + Y + " " + (Z - 16) + " 5 " + (Y + 18) + " " + (Z + 16) + " ";

    @Override
    public void run(Client c) throws Exception {
        c.useFlatWorld();
        c.waitInWorld(180_000L);
        c.closeScreen();
        Fixtures.platform(c, 0, Y - 1, 0, 8);
        c.cmd("/gamerule sendCommandFeedback false");
        c.cmd("/setblock " + X + " " + Y + " " + Z + " golemprobe:probe_gem");
        c.cmd("/gamemode spectator");
        c.teleport(0.5, Y + 0.4, 1.0);
        c.lookAt(0.5, Y + 0.7, Z + 0.5);
        c.markLog();
        try {
            c.waitTicks(20);
            c.cmd("/tick freeze");
            c.waitTicks(10);
            JsonObject report = trace(c);
            Expect.that(report.get("available").getAsBoolean(), "GemRender is loaded");
            if (!report.get("shaderPack").getAsBoolean()) {
                backends(c);
            } else if (report.get("colorwheel").getAsBoolean()) {
                packBackends(c);
            } else {
                packWithoutColorwheel(c);
            }
            Expect.logCleanSinceMark(c, "Gem visual failed|Static meshes switched off|/(ERROR|FATAL)[]].*([Ff]lywheel|[Ss]hader)");
        } finally {
            c.tryCmd("/tick unfreeze");
            c.tryCmd("/gamemode creative");
        }
    }

    private static void backends(Client c) {
        JsonObject report = settled(c, true);
        Expect.that(!report.get("backend").getAsString().equals("off"), "a backend is on: " + report);
        Expect.equal(3, report.get("instances").getAsInt(), "instances of the spinner and the two sheets");
        meshes(c, true);
        Path instanced = shot(c, "instanced");
        try {
            c.cmd("/flywheel backend off");
            report = settled(c, false);
            Expect.equal("off", report.get("backend").getAsString(), "backend");
            meshes(c, true);
            Path off = shot(c, "backend-off");
            staticMeshes(c, "off");
            meshes(c, false);
            Path immediate = shot(c, "backend-off-immediate");
            staticMeshes(c, "on");
            meshes(c, true);
            Expect.sameShot(immediate, off, 2, 0);
            alike(instanced, off, "backend off");

            c.cmd("/flywheel backend flywheel:instancing");
            report = settled(c, true);
            Expect.equal("instancing", report.get("backend").getAsString(), "backend");
            meshes(c, true);
            alike(instanced, shot(c, "instancing"), "instancing");
        } finally {
            c.tryCmd("/flywheel backend DEFAULT");
            staticMeshes(c, "on");
        }
    }

    private static void packBackends(Client c) {
        c.cmd(SUN_WALL + "minecraft:stone");
        c.waitTicks(40);
        JsonObject report = settled(c, true);
        Expect.that(report.get("backend").getAsString().startsWith("colorwheel:"), "Colorwheel is on: " + report);
        Expect.equal(3, report.get("instances").getAsInt(), "instances of the spinner and the two sheets");
        meshes(c, false);
        Path instanced = shot(c, "pack-instanced");
        try {
            c.cmd("/flywheel backend off");
            report = settled(c, false);
            Expect.equal("off", report.get("backend").getAsString(), "backend");
            alikeAtCentre(instanced, shot(c, "pack-backend-off"), "backend off under the pack");

            c.cmd("/flywheel backend colorwheel:instancing");
            report = settled(c, true);
            Expect.equal("colorwheel:instancing", report.get("backend").getAsString(), "backend");
            alikeAtCentre(instanced, shot(c, "pack-instancing"), "Colorwheel instancing");
        } finally {
            c.tryCmd("/flywheel backend DEFAULT");
            c.tryCmd(SUN_WALL + "minecraft:air");
        }
    }

    /** Flywheel stands down under a pack, so the GemBER draws every part and static meshes stay off. */
    private static void packWithoutColorwheel(Client c) {
        JsonObject report = settled(c, false);
        Expect.equal("off", report.get("backend").getAsString(), "backend under a shader pack");
        meshes(c, false);
        shot(c, "shaderpack");
    }

    /** The gem report once the machine's owner is {@code owned}, counted afresh so the submits are recent ones. */
    private static JsonObject settled(Client c, boolean owned) {
        c.waitTicks(20);
        trace(c);
        c.waitTicks(20);
        JsonObject params = new JsonObject();
        JsonArray position = new JsonArray();
        position.add(X);
        position.add(Y);
        position.add(Z);
        JsonArray positions = new JsonArray();
        positions.add(position);
        params.add("positions", positions);
        JsonObject report = c.query("gem", params);
        JsonObject machine = report.getAsJsonArray("positions").get(0).getAsJsonObject();
        Expect.equal("golemprobe:probe_gem", machine.get("block_entity").getAsString(), "block entity");
        Expect.equal(owned, machine.get("owned").getAsBoolean(), "owned by a visual: " + report);
        // the GemBER submits either way; it replays the whole model only without a visual
        Expect.that(machine.get(owned ? "skipped" : "replayed").getAsInt() > 0, "the GemBER submits: " + report);
        System.out.println("[ProbeGemMachine] " + report);
        return report;
    }

    private static JsonObject trace(Client c) {
        JsonObject params = new JsonObject();
        params.addProperty("trace", true);
        return c.query("gem", params);
    }

    private static void meshes(Client c, boolean active) {
        JsonObject reset = new JsonObject();
        reset.addProperty("reset_counters", true);
        c.query("golem_static_meshes", reset);
        c.waitTicks(10);
        JsonObject meshes = c.query("golem_static_meshes", null);
        System.out.println("[ProbeGemMachine] " + meshes);
        Expect.that(!meshes.get("failed").getAsBoolean(), "static meshes not failed: " + meshes);
        Expect.equal(active, meshes.get("active").getAsBoolean(), "static meshes active");
        if (active) {
            Expect.that(meshes.get("draws").getAsLong() > 0, "static meshes draw: " + meshes);
            Expect.that(meshes.get("gemrender_inputs").getAsBoolean(), "static meshes write GemRender's inputs: " + meshes);
        } else {
            Expect.that(meshes.get("draws").getAsLong() == 0, "no resident draws while off: " + meshes);
        }
    }

    private static void staticMeshes(Client c, String mode) {
        JsonObject params = new JsonObject();
        params.addProperty("mode", mode);
        c.query("golem_static_meshes", params);
    }

    private static Path shot(Client c, String name) {
        c.send("clear_chat");
        c.waitTicks(4);
        return c.screenshot(name);
    }

    /** A pack's clouds move while ticks are frozen, so only the middle of the frame, where the machine is, counts. */
    private static void alikeAtCentre(Path instanced, Path other, String what) {
        var a = Pixels.read(instanced);
        var b = Pixels.read(other);
        int w = a.getWidth() / 3, h = a.getHeight() / 2;
        int x = (a.getWidth() - w) / 2, y = (a.getHeight() - h) / 2;
        int differing = Pixels.differing(a.getSubimage(x, y, w, h), b.getSubimage(x, y, w, h), 8);
        System.out.println("[ProbeGemMachine] " + what + ": " + differing + " of " + w * h + " centre pixels differ, "
                + Pixels.differing(a, b, 8) + " in the frame");
        Expect.that(differing <= w * h / 50, what + " looks like instanced: " + differing + " pixels differ");
    }

    /** Flywheel rounds its light a little differently, so only a small share of the frame may differ. */
    private static void alike(Path instanced, Path other, String what) {
        var a = Pixels.read(instanced);
        int differing = Pixels.differing(a, Pixels.read(other), 8);
        System.out.println("[ProbeGemMachine] " + what + ": " + differing + " pixels differ from instanced");
        Expect.that(differing <= a.getWidth() * a.getHeight() / 200, what + " looks like instanced: " + differing
                + " pixels differ");
    }
}
