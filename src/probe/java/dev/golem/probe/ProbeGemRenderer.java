package dev.golem.probe;

import dev.golem.core.render.CompatRenderState;
import dev.golem.core.render.gem.Gem;
import dev.golem.core.render.gem.GemBER;
import dev.golem.core.render.gem.Geometry;
import dev.golem.core.render.gem.Quads;
import dev.golem.core.render.gem.Surface;
import net.minecraft.world.phys.Vec3;

/**
 * One part per path, in walk order: a spinning cutout box and two no-cull sheets (one seen from behind), which instance;
 * then a translucent box, an additive glow box and a cutout cap, which the vanilla pass draws.
 */
public final class ProbeGemRenderer extends GemBER<ProbeGem.Entity, ProbeGemRenderer.State> {

    public static final class State extends CompatRenderState {
        float spin;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    // whole ticks only, so both draw paths agree while ticks are frozen
    @Override
    public void extract(ProbeGem.Entity machine, State state, float partialTicks, Vec3 cameraPosition) {
        state.spin = machine.getLevel().getGameTime() % 90 * 4F;
    }

    @Override
    protected void setup(Gem.Model<State> model) {
        model.resident().offScreen();
        model.part(box("golemprobe:spinner", 0.35F), Surface.cutout("minecraft:textures/block/iron_block.png"))
                .translate(0.5F, 0.5F, 0.5F).angle(Gem.Axes.Y, state -> state.spin);
        Geometry sheet = sheet("golemprobe:sheet", 0.45F);
        Surface trapdoor = Surface.cutoutNoCull("minecraft:textures/block/iron_trapdoor.png");
        model.part(sheet, trapdoor).translate(1F, 1.5F, 0.5F).rotate(Gem.Axes.Y, 30F);
        model.part(sheet, trapdoor).translate(0F, 1.5F, 0.5F).rotate(Gem.Axes.Y, 210F);
        model.part(box("golemprobe:pane", 0.4F), Surface.translucent("minecraft:textures/block/red_stained_glass.png"))
                .translate(1.8F, 0.5F, 0.5F).rotate(Gem.Axes.Y, 20F);
        model.part(box("golemprobe:glow", 0.3F), Surface.glow("minecraft:textures/block/redstone_block.png"))
                .translate(-0.8F, 0.5F, 0.5F).rotate(Gem.Axes.Y, 45F);
        model.part(box("golemprobe:cap", 0.2F), Surface.cutout("minecraft:textures/block/gold_block.png"))
                .translate(0.5F, 1.2F, 0.5F).rotate(Gem.Axes.Y, 45F);
    }

    /** A quad in the XY plane facing north. */
    private static Geometry sheet(String name, float h) {
        return face(Quads.named(name), 0, 0, -1, h, h, 0, h, -h, 0, -h, -h, 0, -h, h, 0).build();
    }

    /** A cube of half-width {@code h} around the origin, each face mapped to the whole texture. */
    private static Geometry box(String name, float h) {
        Quads.Builder quads = Quads.named(name);
        face(quads, 0, -1, 0, -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h);
        face(quads, 0, 1, 0, -h, h, -h, -h, h, h, h, h, h, h, h, -h);
        face(quads, 0, 0, -1, h, h, -h, h, -h, -h, -h, -h, -h, -h, h, -h);
        face(quads, 0, 0, 1, -h, h, h, -h, -h, h, h, -h, h, h, h, h);
        face(quads, -1, 0, 0, -h, h, -h, -h, -h, -h, -h, -h, h, -h, h, h);
        face(quads, 1, 0, 0, h, h, h, h, -h, h, h, -h, -h, h, h, -h);
        return quads.build();
    }

    /** Four corners, counter-clockwise from the front: top left, bottom left, bottom right, top right. */
    private static Quads.Builder face(Quads.Builder quads, float nx, float ny, float nz, float... c) {
        return quads.normal(nx, ny, nz)
                .vertex(c[0], c[1], c[2], 0, 0)
                .vertex(c[3], c[4], c[5], 0, 1)
                .vertex(c[6], c[7], c[8], 1, 1)
                .vertex(c[9], c[10], c[11], 1, 0);
    }
}
