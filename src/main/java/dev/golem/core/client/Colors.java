package dev.golem.core.client;

/** Packed colour helpers whose vanilla holder was renamed after 1.21.1. Channels wrap within their byte, as on 26.1. */
public final class Colors {

    private Colors() {}

    public static int colorFromFloat(float alpha, float red, float green, float blue) {
        //? if >=1.21.11 {
        return net.minecraft.util.ARGB.colorFromFloat(alpha, red, green, blue);
        //?} elif >=1.21 {
        /*return net.minecraft.util.FastColor.ARGB32.color(
                net.minecraft.util.Mth.floor(alpha * 255F) & 0xFF, net.minecraft.util.Mth.floor(red * 255F) & 0xFF,
                net.minecraft.util.Mth.floor(green * 255F) & 0xFF, net.minecraft.util.Mth.floor(blue * 255F) & 0xFF);
        *///?} else {
        /*return net.minecraft.util.FastColor.ARGB32.color(
                Math.round(alpha * 255F) & 0xFF, Math.round(red * 255F) & 0xFF,
                Math.round(green * 255F) & 0xFF, Math.round(blue * 255F) & 0xFF);
        *///?}
    }

    public static int black(int alpha) {
        //? if >=1.21.11 {
        return net.minecraft.util.ARGB.color(alpha, 0, 0, 0);
        //?} else {
        /*return net.minecraft.util.FastColor.ARGB32.color(alpha, 0, 0, 0);
        *///?}
    }
}
