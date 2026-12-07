package dev.golem.core.harness;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Extension point for consumers: extra {@code query} kinds answered on the client thread.
 *
 * <p>HBM can register, for example, {@code machine} to report a block entity's power and fluid
 * fields, without Golem Core knowing those types. Registration is a no-op when the harness is off.
 */
public final class HarnessQueryRegistry {

    private static final Map<String, BiFunction<Minecraft, JsonObject, JsonObject>> queries = new LinkedHashMap<>();
    private static final List<BiConsumer<Screen, JsonArray>> widgetSources = new ArrayList<>();

    private HarnessQueryRegistry() {}

    public static void register(String kind, BiFunction<Minecraft, JsonObject, JsonObject> query) {
        queries.put(kind, query);
    }

    /**
     * Adds entries to the {@code screen} query's {@code widgets} for screens whose controls are not vanilla widgets,
     * so {@code clickWidget} can find them. Each entry needs {@code message}, {@code center_x} and {@code center_y}.
     */
    public static void registerWidgets(BiConsumer<Screen, JsonArray> source) {
        widgetSources.add(source);
    }

    static void addWidgets(Screen screen, JsonArray out) {
        for (BiConsumer<Screen, JsonArray> source : widgetSources) source.accept(screen, out);
    }

    static BiFunction<Minecraft, JsonObject, JsonObject> get(String kind) {
        return queries.get(kind);
    }

    static Iterable<String> kinds() {
        return queries.keySet();
    }
}
