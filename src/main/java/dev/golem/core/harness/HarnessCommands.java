package dev.golem.core.harness;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.golem.core.client.ContainerClicks;
import dev.golem.core.world.RecipeTables;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The command table. A handler returns a {@link JsonObject} (immediate reply), a
 * {@link HarnessServer.Pending} (re-polled each tick), or null (plain {@code ok}).
 *
 * <p>All handlers run on the client thread.
 */
final class HarnessCommands {

    @FunctionalInterface
    interface Handler {
        Object handle(Minecraft minecraft, JsonObject req) throws Exception;
    }

    private static final Map<String, Handler> handlers = new LinkedHashMap<>();

    private HarnessCommands() {}

    static Object dispatch(Minecraft minecraft, String name, JsonObject req) throws Exception {
        Handler handler = handlers.get(name);
        if (handler == null) return Json.error("unknown command '" + name + "'; try 'help'");
        return handler.handle(minecraft, req);
    }

    static void registerDefaults() {
        handlers.put("ping", (mc, req) -> {
            JsonObject json = Json.ok();
            json.addProperty("tick", Harness.tick());
            return json;
        });
        handlers.put("help", (mc, req) -> {
            JsonObject json = Json.ok();
            JsonArray names = new JsonArray();
            handlers.keySet().forEach(names::add);
            json.add("commands", names);
            JsonArray kinds = new JsonArray();
            for (String kind : new String[] {"status", "player", "inventory", "block", "block_entity", "block_entities", "entities", "screen", "log", "gem"}) kinds.add(kind);
            HarnessQueryRegistry.kinds().forEach(kinds::add);
            json.add("queries", kinds);
            return json;
        });
        handlers.put("status", (mc, req) -> HarnessQueries.status(mc));
        handlers.put("query", HarnessCommands::query);
        handlers.put("tick_rate", HarnessCommands::tickRate);

        handlers.put("cmd", (mc, req) -> {
            if (mc.player == null) return Json.error("no player");
            String text = Json.str(req, "text", "");
            if (text.startsWith("/")) text = text.substring(1);
            return HarnessCommandResults.send(mc, text);
        });
        handlers.put("late_failures", (mc, req) -> HarnessCommandResults.late());
        handlers.put("reset_state", (mc, req) -> HarnessReset.all(mc));
        handlers.put("chat", (mc, req) -> {
            if (mc.player == null) return Json.error("no player");
            mc.player.connection.sendChat(Json.str(req, "text", ""));
            return null;
        });

        handlers.put("key_down", (mc, req) -> {
            HarnessInput.press(mc, HarnessInput.resolve(mc, Json.str(req, "key", "")), true, Json.integer(req, "mods", 0));
            return null;
        });
        handlers.put("key_up", (mc, req) -> {
            HarnessInput.press(mc, HarnessInput.resolve(mc, Json.str(req, "key", "")), false, Json.integer(req, "mods", 0));
            return null;
        });
        handlers.put("key", (mc, req) -> {
            HarnessInput.Binding binding = HarnessInput.resolve(mc, Json.str(req, "key", ""));
            int hold = Json.integer(req, "hold_ticks", 1);
            HarnessInput.tap(mc, binding, hold, Json.integer(req, "mods", 0));
            long until = Harness.tick() + hold;
            return (HarnessServer.Pending) m -> Harness.tick() >= until ? Json.ok() : null;
        });
        handlers.put("type", (mc, req) -> {
            String text = Json.str(req, "text", "");
            text.codePoints().forEach(cp -> HarnessInput.charTyped(mc, cp, 0));
            return null;
        });
        handlers.put("release_all", (mc, req) -> {
            HarnessInput.releaseAll(mc);
            return null;
        });
        handlers.put("mouse_move", (mc, req) -> {
            double[] r = HarnessInput.mouseMove(mc, Json.number(req, "x", 0), Json.number(req, "y", 0));
            JsonObject json = Json.ok();
            json.addProperty("pixel_x", r[0]);
            json.addProperty("pixel_y", r[1]);
            json.addProperty("raw_x", r[2]);
            json.addProperty("raw_y", r[3]);
            return json;
        });
        handlers.put("scroll", (mc, req) -> {
            HarnessInput.scroll(mc, Json.number(req, "dx", 0), Json.number(req, "dy", 0));
            return null;
        });
        handlers.put("click", (mc, req) -> {
            int button = HarnessInput.mouseButton(Json.integer(req, "button", 0));
            if (req.has("x") && req.has("y")) HarnessInput.mouseMove(mc, req.get("x").getAsDouble(), req.get("y").getAsDouble());
            HarnessInput.Binding binding = new HarnessInput.Binding(true, button);
            int hold = Json.integer(req, "hold_ticks", 1);
            HarnessInput.tap(mc, binding, hold, Json.integer(req, "mods", 0));
            long until = Harness.tick() + hold;
            return (HarnessServer.Pending) m -> Harness.tick() >= until ? Json.ok() : null;
        });
        handlers.put("use", (mc, req) -> hold(mc, "key.use", Json.integer(req, "hold_ticks", 1)));
        handlers.put("attack", (mc, req) -> hold(mc, "key.attack", Json.integer(req, "hold_ticks", 1)));
        handlers.put("hotbar", (mc, req) -> {
            int slot = Json.integer(req, "slot", 1);
            if (slot < 1 || slot > 9) return Json.error("slot must be 1..9");
            HarnessInput.tap(mc, HarnessInput.resolve(mc, "key.hotbar." + slot), 1, 0);
            return null;
        });
        handlers.put("slot_click", (mc, req) -> {
            if (mc.player == null || mc.gameMode == null) return Json.error("no player");
            var menu = mc.player.containerMenu;
            int slot = Json.integer(req, "slot", 0);
            int button = Json.integer(req, "button", 0);
            ContainerClicks.Action action = ContainerClicks.Action.valueOf(Json.str(req, "action", "PICKUP").toUpperCase(Locale.ROOT));
            ContainerClicks.send(mc.gameMode, menu.containerId, slot, button, action, mc.player);
            return null;
        });

        handlers.put("orbit", HarnessCamera::start);
        handlers.put("orbit_stop", (mc, req) -> {
            HarnessCamera.stop();
            return null;
        });
        handlers.put("look", (mc, req) -> {
            if (mc.player == null) return Json.error("no player");
            HarnessCamera.stop();
            float yaw = (float) Json.number(req, "yaw", mc.player.getYRot());
            float pitch = (float) Json.number(req, "pitch", mc.player.getXRot());
            setRotation(mc, yaw, pitch);
            return HarnessScreenshot.afterFrame(Json.ok());
        });
        handlers.put("look_at", (mc, req) -> {
            if (mc.player == null) return Json.error("no player");
            HarnessCamera.stop();
            double tx = Json.number(req, "x", 0);
            double ty = Json.number(req, "y", 0);
            double tz = Json.number(req, "z", 0);
            if (Json.bool(req, "block", true) && !req.has("exact")) {
                tx = Math.floor(tx) + 0.5;
                ty = Math.floor(ty) + 0.5;
                tz = Math.floor(tz) + 0.5;
            }
            Vec3 eye = mc.player.getEyePosition();
            double dx = tx - eye.x;
            double dy = ty - eye.y;
            double dz = tz - eye.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F;
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
            setRotation(mc, yaw, pitch);
            JsonObject json = Json.ok();
            json.addProperty("yaw", yaw);
            json.addProperty("pitch", pitch);
            return HarnessScreenshot.afterFrame(json);
        });

        handlers.put("clear_chat", (mc, req) -> {
            mc.gui.getChat().clearMessages(true);
            return null;
        });

        handlers.put("wait_ticks", (mc, req) -> {
            long until = Harness.tick() + Json.integer(req, "ticks", 1);
            return (HarnessServer.Pending) m -> Harness.tick() >= until ? Json.ok() : null;
        });
        handlers.put("wait_screen", (mc, req) -> {
            String contains = Json.str(req, "contains", "none");
            return (HarnessServer.Pending) m -> {
                boolean none = contains.equalsIgnoreCase("none");
                if (none ? m.screen == null : m.screen != null && (m.screen.getClass().getName().contains(contains)
                        || m.screen.getTitle().getString().contains(contains))) {
                    return HarnessQueries.screen(m);
                }
                return null;
            };
        });
        handlers.put("wait_in_world", (mc, req) -> HarnessWorld.untilInWorld(System.nanoTime()));

        handlers.put("screenshot", (mc, req) -> {
            String path = Json.str(req, "path", "");
            if (path.isEmpty()) return Json.error("path required");
            return HarnessScreenshot.request(Path.of(path), Json.integer(req, "skip_frames", 1));
        });

        handlers.put("leave_world", (mc, req) -> {
            HarnessCamera.stop();
            HarnessWorld.leave(mc);
            long start = Harness.tick();
            return (HarnessServer.Pending) m -> m.level == null && m.getOverlay() == null
                    && Harness.tick() > start + 2 ? Json.ok() : null;
        });
        handlers.put("join_world", (mc, req) -> {
            if (mc.level != null) return Json.error("already in a world; leave_world first");
            HarnessWorld.join(mc, Json.str(req, "name", ""));
            return HarnessWorld.untilInWorld(System.nanoTime());
        });
        handlers.put("join_server", (mc, req) -> {
            if (mc.level != null) return Json.error("already in a world; leave_world first");
            HarnessWorld.joinServer(mc, Json.str(req, "host", "127.0.0.1"), Json.integer(req, "port", 25565));
            return HarnessWorld.untilInWorld(System.nanoTime());
        });
        handlers.put("create_world", (mc, req) -> {
            if (mc.level != null) return Json.error("already in a world; leave_world first");
            return HarnessWorld.create(mc, Json.str(req, "name", "harness"), Json.str(req, "type", "flat"),
                    req.has("seed") ? req.get("seed").getAsLong() : 0L);
        });
        handlers.put("world_info", (mc, req) -> {
            JsonObject json = Json.ok();
            json.addProperty("current", HarnessWorld.currentSave(mc));
            String name = Json.str(req, "name", "");
            if (!name.isEmpty()) json.addProperty("exists", HarnessWorld.exists(mc, name));
            return json;
        });

        handlers.put("set_option", (mc, req) -> {
            String key = Json.str(req, "key", "");
            JsonObject json = setOption(mc, key, Json.str(req, "value", ""));
            if (json.has("previous") && !key.equals("paused")) HarnessReset.changed(key, json.get("previous").getAsString());
            return json;
        });
        handlers.put("window", (mc, req) -> {
            if (req.has("minimized")) HarnessWindow.setMinimized(mc, req.get("minimized").getAsBoolean());
            JsonObject json = Json.ok();
            json.addProperty("focused", mc.isWindowActive());
            return json;
        });
        handlers.put("log", (mc, req) -> HarnessLog.tail(Json.integer(req, "lines", 50), Json.str(req, "filter", ""),
                req.has("since") ? req.get("since").getAsLong() : -1L));
        handlers.put("teleport", (mc, req) -> {
            if (mc.player == null) return Json.error("no player");
            HarnessCamera.stop();
            mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %s %s %s",
                    Json.number(req, "x", mc.player.getX()), Json.number(req, "y", mc.player.getY()), Json.number(req, "z", mc.player.getZ())));
            double tx = Json.number(req, "x", mc.player.getX());
            double ty = Json.number(req, "y", mc.player.getY());
            double tz = Json.number(req, "z", mc.player.getZ());
            long start = Harness.tick();
            return (HarnessServer.Pending) m -> {
                if (m.player == null) return Json.error("no player");
                // Arrived once the client stands where the command put it (within half a block, so a player who starts to
                // fall after landing still counts). The block test this replaced, Manhattan distance <= 2, passed at once
                // for a target within two blocks of the start, before the server had moved the player: the next lookAt
                // then aimed from the old position, and Fixtures.placeOnTop placed its block into the player's own feet,
                // which the block refused (VisualScreens, "screens that did not open: [turret_howard]", 1.20.1 Fabric).
                boolean arrived = m.player.position().distanceToSqr(tx, ty, tz) < 0.25 && m.level.hasChunkAt(m.player.blockPosition());
                return arrived && Harness.tick() > start ? Json.ok() : null;
            };
        });
        handlers.put("stop", (mc, req) -> {
            mc.stop();
            return null;
        });
    }

    private static Object tickRate(Minecraft mc, JsonObject req) {
        var rate = (float) Json.number(req, "rate", 20);
        if (!Float.isFinite(rate) || rate < 1F || rate > 1000F)
            return Json.error("rate must be finite and between 1 and 1000 TPS");
        var server = mc.getSingleplayerServer();
        if (server == null) return Json.error("tick_rate requires an integrated server");
        var applied = server.submit(() -> {
            var reply = Json.ok();
            reply.addProperty("previous", HarnessPacing.serverRate(server, rate));
            reply.addProperty("server_rate", HarnessPacing.serverRate(server));
            return reply;
        });
        return (HarnessServer.Pending) minecraft -> {
            if (!applied.isDone()) return null;
            var reply = applied.join();
            HarnessPacing.clientRate(rate);
            reply.addProperty("client_rate", 1000F / HarnessPacing.clientMillis(50F));
            reply.addProperty("milliseconds_per_tick", 1000F / rate);
            return reply;
        };
    }

    private static Object hold(Minecraft mc, String mapping, int ticks) {
        HarnessInput.tap(mc, HarnessInput.resolve(mc, mapping), ticks, 0);
        long until = Harness.tick() + ticks;
        return (HarnessServer.Pending) m -> Harness.tick() >= until ? Json.ok() : null;
    }

    private static void setRotation(Minecraft mc, float yaw, float pitch) {
        pitch = Math.max(-90F, Math.min(90F, pitch));
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
        mc.player.yBodyRot = yaw;
    }

    private static Object query(Minecraft mc, JsonObject req) {
        String kind = Json.str(req, "kind", "status");
        switch (kind) {
            case "status": return HarnessQueries.status(mc);
            case "player": return HarnessQueries.player(mc);
            case "inventory": return HarnessQueries.inventory(mc);
            case "block": return HarnessQueries.block(mc, req);
            case "block_entity": return HarnessQueries.blockEntity(mc, req);
            case "block_entities": return HarnessQueries.blockEntities(mc, req);
            case "entities": return HarnessQueries.entities(mc, req);
            case "screen": return HarnessQueries.screen(mc);
            case "log": return HarnessLog.tail(Json.integer(req, "lines", 50), Json.str(req, "filter", ""),
                req.has("since") ? req.get("since").getAsLong() : -1L);
            case "gem": return HarnessQueries.gem(mc, req);
            case "stereo_falloff": return HarnessSounds.stereoFalloff(req);
            case "recipe_table": {
                // what the client received in Golem Core's recipe-table sync for {"table": "<ns>:<name>"}
                JsonObject out = new JsonObject();
                JsonArray ids = new JsonArray();
                for (String id : RecipeTables.receivedIds(Json.str(req, "table", ""))) ids.add(id);
                out.add("ids", ids);
                out.addProperty("count", ids.size());
                return out;
            }
            default:
                var custom = HarnessQueryRegistry.get(kind);
                if (custom == null) return Json.error("unknown query kind " + kind);
                return custom.apply(mc, req);
        }
    }

    /**
     * Sets one client option and answers {@code previous}, the value it replaced (in the same string form), so a
     * scenario can restore exactly what the client had instead of guessing a default.
     */
    static JsonObject setOption(Minecraft mc, String key, String value) {
        String previous;
        switch (key) {
            case "gui_scale":
                previous = String.valueOf(mc.options.guiScale().get());
                mc.options.guiScale().set(Integer.parseInt(value));
                //? if <1.21.11 {
                /*mc.resizeDisplay();
                *///?}
                break;
            case "render_distance":
                previous = String.valueOf(mc.options.renderDistance().get());
                mc.options.renderDistance().set(Integer.parseInt(value));
                mc.options.broadcastOptions();
                break;
            case "fov":
                previous = String.valueOf(mc.options.fov().get());
                mc.options.fov().set(Integer.parseInt(value));
                break;
            case "pause_on_lost_focus":
                previous = String.valueOf(mc.options.pauseOnLostFocus);
                mc.options.pauseOnLostFocus = Boolean.parseBoolean(value);
                break;
            case "auto_unpause":
                previous = String.valueOf(HarnessWindow.autoUnpause);
                HarnessWindow.autoUnpause = Boolean.parseBoolean(value);
                break;
            case "paused":
                previous = String.valueOf(mc.isPaused());
                if (Boolean.parseBoolean(value)) mc.pauseGame(true);
                else mc.setScreen(null);
                break;
            case "hide_gui":
                //? if >=26.2 {
                /*previous = String.valueOf(mc.gui.hud.isHidden());
                if (mc.gui.hud.isHidden() != Boolean.parseBoolean(value)) mc.gui.hud.toggle();
                *///?} else {
                previous = String.valueOf(mc.options.hideGui);
                mc.options.hideGui = Boolean.parseBoolean(value);
                //?}
                break;
            case "sound_capture":
                // HarnessSounds: un-mute the sound categories (master stays 0) so every started sound is logged
                previous = HarnessSounds.capture(mc, Boolean.parseBoolean(value));
                break;
            case "max_fps":
                // 260 is vanilla's slider sentinel for "unlimited"; frame-time measurements need it with vsync off
                previous = String.valueOf(mc.options.framerateLimit().get());
                mc.options.framerateLimit().set(Integer.parseInt(value));
                break;
            case "vsync":
                previous = String.valueOf(mc.options.enableVsync().get());
                mc.options.enableVsync().set(Boolean.parseBoolean(value));
                break;
            case "inactivity_fps":
                // harness input never counts as activity, so "afk" caps a measured client at 30 fps after a minute
                //? if >=1.21.11 {
                previous = mc.options.inactivityFpsLimit().get().name().toLowerCase(java.util.Locale.ROOT);
                mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.valueOf(
                        value.toUpperCase(java.util.Locale.ROOT)));
                //?} else {
                /*previous = "none";
                *///?}
                break;
            case "fabulous":
                // the split translucency targets ("Improved Transparency" on 26.1, Fabulous graphics before); off = Fancy
                //? if >=1.21.11 {
                previous = String.valueOf(mc.options.improvedTransparency().get());
                mc.options.improvedTransparency().set(Boolean.parseBoolean(value));
                //?} else {
                /*previous = String.valueOf(mc.options.graphicsMode().get() == net.minecraft.client.GraphicsStatus.FABULOUS);
                mc.options.graphicsMode().set(Boolean.parseBoolean(value)
                        ? net.minecraft.client.GraphicsStatus.FABULOUS : net.minecraft.client.GraphicsStatus.FANCY);
                // the option's own callback returns early on a GPU-warnlist warning, leaving Fabulous render types
                // without their targets (a crash on the next frame); rebuild the transparency targets either way
                mc.levelRenderer.allChanged();
                *///?}
                break;
            case "clouds":
                // fancy, fast or off (the bundled options.txt turns clouds off)
                previous = mc.options.cloudStatus().get().name().toLowerCase(java.util.Locale.ROOT);
                mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.valueOf(value.toUpperCase(java.util.Locale.ROOT)));
                break;
            case "view_bobbing":
                previous = String.valueOf(mc.options.bobView().get());
                mc.options.bobView().set(Boolean.parseBoolean(value));
                break;
            case "toggle_sneak":
                previous = String.valueOf(mc.options.toggleCrouch().get());
                mc.options.toggleCrouch().set(Boolean.parseBoolean(value));
                break;
            case "camera":
                previous = mc.options.getCameraType().name().toLowerCase(java.util.Locale.ROOT);
                mc.options.setCameraType(net.minecraft.client.CameraType.valueOf(value.toUpperCase(java.util.Locale.ROOT)));
                break;
            default:
                // A key binding by its mapping name, to a saved key name: "key.ok_zoomer.zoom" -> "key.keyboard.k".
                // Lets a scenario move a binding off a key another mod also defaults to, as a player would.
                net.minecraft.client.KeyMapping mapping = null;
                if (key.startsWith("key.")) {
                    for (net.minecraft.client.KeyMapping candidate : mc.options.keyMappings) {
                        if (candidate.getName().equals(key)) mapping = candidate;
                    }
                }
                if (mapping == null) return Json.error("unknown option " + key);
                previous = mapping.saveString();
                mapping.setKey(com.mojang.blaze3d.platform.InputConstants.getKey(value));
                net.minecraft.client.KeyMapping.resetMapping();
                break;
        }
        JsonObject json = Json.ok();
        json.addProperty("previous", previous);
        return json;
    }
}
