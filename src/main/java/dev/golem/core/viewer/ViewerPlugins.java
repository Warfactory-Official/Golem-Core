package dev.golem.core.viewer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Viewer plugins Core hands to JEI, REI and EMI itself, through its own plugin for each, so a mod needs no viewer
 * plugin class of its own. Register from client initialisation, before the viewers load their plugins. A mod that
 * keeps its own viewer plugin classes passes its {@link ViewerPlugin} to them instead, not here as well.
 */
public final class ViewerPlugins {

    private static final List<ViewerPlugin> PLUGINS = new CopyOnWriteArrayList<>();

    private ViewerPlugins() {}

    public static void register(ViewerPlugin plugin) {
        PLUGINS.add(plugin);
    }

    public static List<ViewerPlugin> all() {
        return List.copyOf(PLUGINS);
    }
}
