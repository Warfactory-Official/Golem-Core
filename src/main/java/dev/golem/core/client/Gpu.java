package dev.golem.core.client;

/** Waits for the GPU, for timing. 26.4's renderers have no OpenGL context or device-wide wait; there it returns at once. */
public final class Gpu {

    private Gpu() {}

    public static void finish() {
        //? if <26.4 {
        org.lwjgl.opengl.GL11.glFinish();
        //?}
    }
}
