package dev.golem.harness.api;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.IntPredicate;
import javax.imageio.ImageIO;

/** Counting and comparing screenshot pixels. */
public final class Pixels {

    /**
     * Two shots compared. {@code picture} is the second shot darkened, with every differing pixel in full red;
     * {@code bounds} encloses them (null when the shots match).
     */
    public record Diff(int differing, int total, Rectangle bounds, BufferedImage picture) {
        public double percent() {
            return total == 0 ? 0 : 100.0 * differing / total;
        }
    }

    private Pixels() {}

    public static BufferedImage read(Path png) {
        try {
            BufferedImage image = ImageIO.read(png.toFile());
            if (image == null) throw new HarnessException("not an image: " + png);
            return image;
        } catch (IOException e) {
            throw new HarnessException("cannot read " + png + ": " + e.getMessage(), e);
        }
    }

    /** Pixels whose 0xRRGGBB value passes the test. */
    public static int count(BufferedImage image, IntPredicate rgb) {
        return count(image, 0, 0, image.getWidth(), image.getHeight(), rgb);
    }

    /** Pixels inside the rectangle (image pixels, not GUI units) whose 0xRRGGBB value passes the test. */
    public static int count(BufferedImage image, int x, int y, int width, int height, IntPredicate rgb) {
        int found = 0;
        for (int py = Math.max(0, y); py < Math.min(image.getHeight(), y + height); py++) {
            for (int px = Math.max(0, x); px < Math.min(image.getWidth(), x + width); px++) {
                if (rgb.test(image.getRGB(px, py) & 0xFFFFFF)) found++;
            }
        }
        return found;
    }

    /** Pixels where any colour channel differs by more than {@code tolerance} (0 = exact). */
    public static int differing(BufferedImage a, BufferedImage b, int tolerance) {
        return compare(a, b, tolerance).differing();
    }

    public static Diff compare(BufferedImage a, BufferedImage b, int tolerance) {
        int width = a.getWidth(), height = a.getHeight();
        if (width != b.getWidth() || height != b.getHeight()) {
            throw new HarnessException("shots differ in size: " + width + "x" + height + " and " + b.getWidth() + "x" + b.getHeight());
        }
        BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Rectangle bounds = null;
        int differing = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                boolean same = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) <= tolerance
                        && Math.abs((p >> 8 & 255) - (q >> 8 & 255)) <= tolerance
                        && Math.abs((p & 255) - (q & 255)) <= tolerance;
                picture.setRGB(x, y, same ? q >> 2 & 0x3F3F3F : 0xFF0000);
                if (same) continue;
                differing++;
                if (bounds == null) bounds = new Rectangle(x, y, 1, 1);
                else bounds.add(new Rectangle(x, y, 1, 1));
            }
        }
        return new Diff(differing, width * height, bounds, picture);
    }
}
