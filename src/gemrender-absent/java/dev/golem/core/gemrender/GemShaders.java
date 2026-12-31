package dev.golem.core.gemrender;

import net.minecraft.server.packs.resources.ResourceManager;

/** A node with no GemRender build cannot tell how an installed GemRender patches, so it assumes the worst. */
public final class GemShaders {

    public enum Patch { NONE, MIRRORED, UNKNOWN }

    private GemShaders() {}

    public static Patch entityCutout(ResourceManager resources) {
        return Patch.UNKNOWN;
    }
}
