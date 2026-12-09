package dev.golem.core.gui;

//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
//? if >=26.4 {
/*import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gui.GuiPipeline;
*///?}

/**
 * The pipeline a GUI draw takes. 26.4 draws GUI elements through {@code GuiPipeline}, which also orders batches, so a
 * vanilla pipeline maps to vanilla's own {@code GuiPipeline} and a Core pipeline to one wrapper for its lifetime.
 * Before 26.4 the pipeline itself.
 */
public final class GuiPipelines {

    //? if >=26.4 {
    /*private static final Map<RenderPipeline, GuiPipeline> WRAPPED = new ConcurrentHashMap<>();
    private static final GuiPipeline[] VANILLA = {GuiPipeline.DEFAULT, GuiPipeline.INVERT, GuiPipeline.TEXT_HIGHLIGHT,
            GuiPipeline.TEXTURED, GuiPipeline.TEXTURED_PREMULTIPLIED_ALPHA, GuiPipeline.OPAQUE_TEXTURED_BACKGROUND,
            GuiPipeline.NAUSEA_OVERLAY, GuiPipeline.VIGNETTE, GuiPipeline.CROSSHAIR, GuiPipeline.MOJANG_LOGO, GuiPipeline.TEXT,
            GuiPipeline.TEXT_GRAYSCALE, GuiPipeline.END_PORTAL};
    *///?}

    private GuiPipelines() {}

    //? if >=26.4 {
    /*public static GuiPipeline of(RenderPipeline pipeline) {
        GuiPipeline known = WRAPPED.get(pipeline);
        if (known != null) return known;
        for (GuiPipeline vanilla : VANILLA) WRAPPED.putIfAbsent(vanilla.pipeline(), vanilla);
        return WRAPPED.computeIfAbsent(pipeline, p -> GuiPipeline.of(() -> p));
    }
    *///?} else {
    public static RenderPipeline of(RenderPipeline pipeline) {
        return pipeline;
    }
    //?}
}
//?} else {
/*/^* Below 1.21.11 GUI draws name no pipeline. ^/
public final class GuiPipelines {
    private GuiPipelines() {}
}
*///?}
