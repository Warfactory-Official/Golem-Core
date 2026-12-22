package dev.golem.core.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.golem.core.GolemCore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}

/** Frame-scoped geometry drawn after world translucency, with the submitting renderer's exact pose. */
public final class WorldEffects {
    /** One submission: geometry into {@code type}'s buffer, or (type null) a text run drawn into the pass's buffers. */
    private record Entry(int order, PoseStack pose, Matrix4f modelView, Runnable drawState, RenderType type,
                         SubmitSink.CustomGeometry geometry,
                         BiConsumer<PoseStack, ImmediateBuffers> buffered) {
        Entry(int order, PoseStack pose, Matrix4f modelView, Runnable drawState, RenderType type,
              SubmitSink.CustomGeometry geometry) {
            this(order, pose, modelView, drawState, type, geometry, null);
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static ClientLevel level;
    private static boolean collecting;
    private static boolean registered;
    private static boolean reported;
    private static com.mojang.blaze3d.pipeline.TextureTarget worldDepth;
    private static boolean depthCaptured;
    private static final List<Consumer<CameraInfo>> BEGIN_HOOKS = new ArrayList<>();
    private static final Matrix4f HOOK_MODEL_VIEW = new Matrix4f();
    private static boolean dispatchingHooks;
    private static final Matrix4f VIEW_ROTATION = new Matrix4f();

    private WorldEffects() {}

    public static void init() {
        if (registered) return;
        registered = true;
        dev.golem.core.client.ClientResourceReloads.register("golemcore", "world_effects", () -> {
            clear();
            if (worldDepth != null) worldDepth.destroyBuffers();
            worldDepth = null;
            DepthMerge.close();
            Translucency.close();
        });
        // 26.1 has no loader callback after the transparency framegraph has been composed.
        //? if >=1.21.11 {
        //? if fabric && >=26.1 {
        /*net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BEFORE_TRANSLUCENT_TERRAIN
                .register(context -> beforeTranslucent());
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_TRANSLUCENT_TERRAIN
                .register(context -> captureDepth());
        *///?} elif fabric {
        /*net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_TRANSLUCENT
                .register(context -> beforeTranslucent());
        // 1.21.11 has no event after translucent terrain; only particles and weather separate it from the main end.
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(context -> captureDepth());
        *///?} elif neoforge {
        //? if >=26.1 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentFeatures event) -> beforeTranslucent());
        //?} else {
        /*net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterEntities event) -> beforeTranslucent());
        *///?}
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentBlocks event) -> captureDepth());
        //?}
        //?} else {
        /*//? if fabric {
        //? if >=1.21 {
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(context -> begin(context.positionMatrix()));
        //?} else {
        /^net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(context -> begin(context.matrixStack().last().pose()));
        ^///?}
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> beforeTranslucent());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> captureDepth());
        // Iris (Fabric) runs its composite and final passes at renderLevel's RETURN, after LAST, painting over what
        // was drawn there; under a shader pack world effects end at END instead, over the finished image.
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST.register(context -> {
            if (!dev.golem.core.client.ShaderPacks.inUse()) end();
        });
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(context -> end());
        //?} elif neoforge {
        /^net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderLevelStageEvent event) -> {
                    if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) begin(event.getModelViewMatrix());
                    if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) beforeTranslucent();
                    if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) captureDepth();
                    if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) end();
                });
        ^///?} elif forge {
        /^net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.RenderLevelStageEvent event) -> {
                    if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) begin(event.getPoseStack().last().pose());
                    if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) beforeTranslucent();
                    if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) captureDepth();
                    if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) end();
                });
        ^///?}
        *///?}
    }

    /**
     * Just before translucent terrain (Fast/Fancy): with a scene-warp effect pending, saves what the translucent layer
     * will be drawn over (see {@link Translucency}). This is the latest loader point before translucent terrain on
     * each node; what is still drawn between it and the terrain is opaque, and the shader treats it as covered.
     */
    private static void beforeTranslucent() {
        if (!seesThroughTranslucency()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (WorldTargets.translucent() != null) return;
        //? if <1.21.11 {
        /*int readTarget = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawTarget = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        *///?}
        try {
            Translucency.before(minecraft.getMainRenderTarget());
        } finally {
            //? if <1.21.11 {
            /*com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, readTarget);
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
            *///?}
        }
    }

    /** A scene-warp effect is pending this frame and no shader pack owns the targets. */
    private static boolean seesThroughTranslucency() {
        if (!isCollecting() || dev.golem.core.client.ShaderPacks.inUse()) return false;
        for (Entry entry : ENTRIES) {
            if (SceneWarp.isSceneSampling(entry.type())) return true;
        }
        return false;
    }

    /** The world depth captured after translucency (nearest of every world layer); null before the first capture. */
    static RenderTarget worldDepth() {
        return worldDepth;
    }

    /** Save real world depth before the Fabulous fullscreen combine clears/overwrites main depth. */
    private static void captureDepth() {
        if (!isCollecting() || ENTRIES.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        var source = minecraft.getMainRenderTarget();
        //? if <1.21.11 {
        /*int readTarget = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawTarget = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        *///?}
        try {
            if (worldDepth == null || !DepthMerge.matches(worldDepth, source)) {
                if (worldDepth != null) worldDepth.destroyBuffers();
                worldDepth = DepthMerge.output("golem_world_effect_depth", source);
            }
            // Entity translucency has its own depth attachment in Fabulous. A terrain-only copy
            // loses the player/armor silhouettes; overwriting it with entity depth loses water.
            DepthMerge.merge(worldDepth, source, WorldTargets.translucent(),
                    WorldTargets.itemEntity());
            depthCaptured = true;
            if (seesThroughTranslucency()) Translucency.after(source, WorldTargets.translucent(),
                    WorldTargets.itemEntity());
        } finally {
            //? if <1.21.11 {
            /*com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, readTarget);
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
            *///?}
        }
    }

    /** 26.1 entry, from the {@code renderLevel} head: the frame's view rotation is the camera state's. */
    public static void begin() {
        //? if >=26.1 {
        begin(Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState.viewRotationMatrix);
        //?} elif >=1.21.11 {
        /*begin(new Matrix4f().rotation(Minecraft.getInstance().gameRenderer.getMainCamera().rotation()
                .conjugate(new org.joml.Quaternionf())));
        *///?} else {
        /*begin(new Matrix4f());
        *///?}
    }

    /**
     * Starts a world frame. {@code viewRotation} is the matrix the game renderer applies to
     * camera-relative world coordinates this frame: on 26.1 the camera state's view rotation, on
     * 1.21.1 the loader event's model-view matrix, on 1.20.1 the pose vanilla passes down (which also
     * carries view bob and any loader camera roll). See {@link #viewRotation()}.
     */
    public static void begin(org.joml.Matrix4fc viewRotation) {
        clear();
        VIEW_ROTATION.set(viewRotation);
        level = Minecraft.getInstance().level;
        collecting = level != null;
        if (!collecting) return;
        CameraInfo camera = CameraInfo.current();
        // 1.20.1's Camera.rotation() is rotationYXZ(-yaw, pitch, 0), not the 1.21+ rotationYXZ(pi - yaw, -pitch,
        // roll): its conjugate faces the other way, so every hook submission was drawn behind the camera. The view
        // rotation there is the pose vanilla passed down (pitch, yaw + 180, loader roll), recorded as viewRotation.
        //? if >=1.21 {
        HOOK_MODEL_VIEW.rotation(new Quaternionf(camera.orientation).conjugate());
        //?} else {
        /*HOOK_MODEL_VIEW.set(viewRotation);
        *///?}
        dispatchingHooks = true;
        try {
            for (Consumer<CameraInfo> hook : List.copyOf(BEGIN_HOOKS)) hook.accept(camera);
        } finally {
            dispatchingHooks = false;
        }
    }

    /**
     * The view rotation of the frame being collected.
     *
     * <p>Not for {@link #onBegin} hooks: their submissions are drawn under the hook model-view
     * ({@code HOOK_MODEL_VIEW}), which already is this rotation on every node, so a hook pose only
     * translates by {@code (world - camera.pos)}. Multiplying this in as well rotates the geometry
     * twice. Submissions made from inside an entity or block-entity pass already sit
     * under the view rotation too.
     */
    public static Matrix4f viewRotation() {
        return new Matrix4f(VIEW_ROTATION);
    }

    /**
     * Whether geometry submitted now belongs to the frame being collected. Not during a shader pack's shadow pass: the
     * pack renders entities again from the sun's view, and their submissions would be replayed into the player's view
     * with the shadow camera's matrices (a second, displaced copy of each effect).
     */
    public static boolean isCollecting() {
        return collecting && level == Minecraft.getInstance().level
                && !dev.golem.core.client.ShaderPacks.renderingShadowPass();
    }

    /**
     * Registers client geometry that must be submitted at the start of the world frame.
     *
     * <p>A hook runs before the world model-view exists: 1.20 puts the view rotation in the pose
     * stack it hands renderers and 1.21 onwards pushes it onto the global matrix, both after the world
     * frame has started. {@link #submit} supplies it instead. Poses passed from here are
     * <b>world-axis and camera-relative</b> on every version: translate by world minus
     * {@link CameraInfo#pos}, keep world axes, and billboard by rotating with
     * {@link CameraInfo#orientation}.
     */
    public static void onBegin(Consumer<CameraInfo> callback) {
        BEGIN_HOOKS.add(callback);
    }

    /** Submission order is stable within a priority; GUI/hand previews are never carried into a world frame. */
    public static void submit(PoseStack pose, RenderType type, int order, SubmitSink.CustomGeometry geometry) {
        if (!isCollecting()) return;
        PoseStack copy = Poses.copyOf(pose.last());
        Matrix4f modelView = dispatchingHooks ? new Matrix4f(HOOK_MODEL_VIEW)
                : new Matrix4f(RenderSystem.getModelViewMatrix());
        ENTRIES.add(new Entry(order, copy, modelView, captureDrawState(), type, geometry));
    }

    /**
     * A run of text in this pass, at {@code pose}: the font's own glyph render types (see-through with
     * {@link net.minecraft.client.gui.Font.DisplayMode#SEE_THROUGH}), drawn in submission order among the geometry.
     */
    public static void submitText(PoseStack pose, int order, net.minecraft.client.gui.Font font, String text, float x,
                                  float y, int color, boolean shadow, net.minecraft.client.gui.Font.DisplayMode mode,
                                  int backgroundColor, int light) {
        int argb = dev.golem.core.gui.GuiDraw.textColor(color);
        submitBuffered(pose, order, (drawPose, buffers) -> buffers.text(font, text, x, y, argb, shadow,
                drawPose.last().pose(), mode, backgroundColor, light));
    }

    private static void submitBuffered(PoseStack pose, int order, BiConsumer<PoseStack, ImmediateBuffers> draw) {
        if (!isCollecting()) return;
        PoseStack copy = Poses.copyOf(pose.last());
        Matrix4f modelView = dispatchingHooks ? new Matrix4f(HOOK_MODEL_VIEW)
                : new Matrix4f(RenderSystem.getModelViewMatrix());
        ENTRIES.add(new Entry(order, copy, modelView, captureDrawState(), null, null, draw));
    }

    private static Runnable captureDrawState() {
        //? if >=1.21.11 {
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var projectionType = RenderSystem.getProjectionType();
        var fog = RenderSystem.getShaderFog();
        return () -> {
            RenderSystem.setProjectionMatrix(projection, projectionType);
            RenderSystem.setShaderFog(fog);
        };
        //?} else {
        /*Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        var fogShape = RenderSystem.getShaderFogShape();
        float[] fogColor = RenderSystem.getShaderFogColor().clone();
        float[] color = RenderSystem.getShaderColor().clone();
        return () -> {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogShape(fogShape);
            RenderSystem.setShaderFogColor(fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        };
        *///?}
    }

    /**
     * Routes a declared model's geometry into this pass, so a {@code Gem} model can be replayed here
     * the way {@code CompatBER} replays one into the world frame.
     *
     * <p>Geometry and text runs are carried. An item or a block model needs the world's own batching and
     * ordering, which have ended by the time this pass draws.
     */
    public static SubmitSink sink(int order) {
        return new EffectSink(order);
    }

    private record EffectSink(int order) implements SubmitSink {

        @Override
        public void submitCustomGeometry(PoseStack poseStack, RenderType renderType,
                                         SubmitSink.CustomGeometry geometry) {
            submit(poseStack, renderType, order, geometry);
        }

        @Override
        public SubmitSink order(int order) {
            return order == this.order ? this : new EffectSink(order);
        }

        @Override
        public void submitItem(PoseStack poseStack, CompatItemRenderState item, int light, int overlay, int seed) {
            throw new UnsupportedOperationException("World effects draw geometry and text only");
        }

        @Override
        public void submitBlock(PoseStack poseStack, CompatBlockRenderState block, int light, int overlay) {
            throw new UnsupportedOperationException("World effects draw geometry and text only");
        }

        @Override
        public void submitMovingBlock(PoseStack poseStack, CompatMovingBlock block) {
            throw new UnsupportedOperationException("World effects draw geometry and text only");
        }

        @Override
        public void submitBlockEntity(PoseStack poseStack, CompatBlockEntityRenderState blockEntity) {
            throw new UnsupportedOperationException("World effects draw geometry and text only");
        }

        @Override
        public void submitText(PoseStack poseStack, net.minecraft.client.gui.Font font, float x, float y,
                               net.minecraft.util.FormattedCharSequence text, boolean shadow,
                               net.minecraft.client.gui.Font.DisplayMode mode, int light, int color,
                               int backgroundColor) {
            int argb = dev.golem.core.gui.GuiDraw.textColor(color);
            submitBuffered(poseStack, order, (drawPose, buffers) -> buffers.text(font, text, x, y, argb, shadow,
                    drawPose.last().pose(), mode, backgroundColor, light));
        }
    }

    private static void useDepth(RenderTarget main, RenderTarget depth) {
        main.copyDepthFrom(depth);
        //? if <1.21.11 {
        /*main.bindWrite(false);
        *///?}
    }

    public static void clear() {
        Translucency.clear();
        ENTRIES.clear();
        collecting = false;
        depthCaptured = false;
        level = null;
    }

    /** Called before the world projection/depth are replaced for first-person hands or GUI rendering. */
    public static void end() {
        Runnable restoreState = null;
        try {
            if (!isCollecting()) return;
            if (ENTRIES.isEmpty()) return;
            collecting = false;
            ImmediateBuffers buffers = new ImmediateBuffers();
            buffers.endBatch();
            if (!depthCaptured) throw new IllegalStateException("World effects submitted without world depth capture");
            Translucency.settle();
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            main.copyDepthFrom(worldDepth);
            //? if <1.21.11 {
            /*Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            *///?}
            ENTRIES.sort(Comparator.comparingInt(Entry::order));
            sortWarpsFarToNear();
            restoreState = captureDrawState();
            // Before 26.1 a render type's NO_DEPTH_TEST shard does nothing: vanilla's DepthTestStateShard only
            // enables/disables for functions other than ALWAYS, relying on each type's clear leaving the depth
            // test off. At the level-end event it is still on, so every see-through type was depth tested.
            // Start from that between-types default, and put the event's state back afterwards.
            //? if <1.21.11 {
            /*boolean depthWasOn = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            RenderSystem.disableDepthTest();
            Runnable drawState = restoreState;
            restoreState = () -> {
                drawState.run();
                if (depthWasOn) RenderSystem.enableDepthTest();
                else RenderSystem.disableDepthTest();
            };
            *///?}
            boolean captured = false;
            for (int i = 0; i < ENTRIES.size(); i++) {
                Entry entry = ENTRIES.get(i);
                if (!captured && entry.type() != null && HeatDistortionRenderType.isSceneSampling(entry.type())) {
                    HeatDistortionRenderType.prepareSceneForPass();
                    captured = true;
                }
                if (!SceneWarp.isSceneSampling(entry.type())) {
                    draw(entry, buffers);
                    continue;
                }
                // tested against the world under translucency; its shader puts the layer back over it
                boolean under = Translucency.active();
                if (under) useDepth(main, Translucency.under());
                try {
                    draw(entry, buffers);
                    if (under && warpFollows(i)) {
                        // the next warp needs this one in the scene under the layer too
                        Translucency.beginUnder(main);
                        try {
                            HeatDistortionRenderType.prepareSceneForPass();
                            draw(entry, buffers);
                        } finally {
                            Translucency.endUnder(main);
                        }
                    }
                } finally {
                    if (under) useDepth(main, worldDepth);
                }
                // a warp repaints its whole quad from the copy, so what samples the scene next needs a new one
                captured = false;
            }
            if (!reported) {
                reported = true;
                GolemCore.LOG.debug("World effects rendered after translucent composition ({} submissions)", ENTRIES.size());
            }
        } finally {
            try {
                if (restoreState != null) restoreState.run();
            } finally {
                clear();
            }
        }
    }

    /** Within one order, warps are drawn farthest first, in the places the warps already hold among the entries. */
    private static void sortWarpsFarToNear() {
        Iterator<Entry> warps = ENTRIES.stream().filter(entry -> SceneWarp.isSceneSampling(entry.type()))
                .sorted(Comparator.comparingInt(Entry::order)
                        .thenComparing(Comparator.comparingDouble(WorldEffects::distanceSquared).reversed()))
                .toList().iterator();
        ENTRIES.replaceAll(entry -> SceneWarp.isSceneSampling(entry.type()) ? warps.next() : entry);
    }

    private static double distanceSquared(Entry entry) {
        return entry.pose().last().pose().getTranslation(new Vector3f()).lengthSquared();
    }

    private static boolean warpFollows(int index) {
        for (int i = index + 1; i < ENTRIES.size(); i++) {
            if (SceneWarp.isSceneSampling(ENTRIES.get(i).type())) return true;
        }
        return false;
    }

    private static void draw(Entry entry, ImmediateBuffers buffers) {
        entry.drawState().run();
        // Keep the world view even when a loader's last-world event restores its global stack.
        //? if >=1.21 {
        RenderSystem.getModelViewStack().pushMatrix().set(entry.modelView());
        //? if <1.21.11 {
        /*RenderSystem.applyModelViewMatrix();
        *///?}
        //?} else {
        /*RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().last().pose().set(entry.modelView());
        RenderSystem.applyModelViewMatrix();
        *///?}
        try {
            if (entry.buffered() != null) entry.buffered().accept(entry.pose(), buffers);
            else entry.geometry().render(entry.pose().last(), buffers.getBuffer(entry.type()));
            buffers.endBatch();
        } finally {
            //? if >=1.21 {
            RenderSystem.getModelViewStack().popMatrix();
            //? if <1.21.11 {
            /*RenderSystem.applyModelViewMatrix();
            *///?}
            //?} else {
            /*RenderSystem.getModelViewStack().popPose();
            RenderSystem.applyModelViewMatrix();
            *///?}
        }
    }
}
