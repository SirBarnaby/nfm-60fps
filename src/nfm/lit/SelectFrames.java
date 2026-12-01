package nfm.lit;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * The car select at the display's rate (the owner, 2026-12-01: "the car
 * select should not run at 25 fps"). The menus tick every 40 ms and draw
 * themselves as they tick, and every timer in them counts those ticks, so
 * the menu still ticks as it did. What moves between two ticks is the car
 * on its turntable: each tick turns it five degrees and its wheels ten. So
 * as the car select ticks, it is drawn in three layers: what lies under the
 * car (the backdrop and the title), the car, and what is drawn over it (its
 * name, the stats, the buttons, on a clear layer). The tick's picture is the
 * three put together, exactly as before; each frame between two ticks puts
 * the under and over layers back round the car turned on by the share of
 * the tick that has gone, in the middle of the picture only, where the car
 * stands. Only while the car select stands still: not while a car slides in
 * or out, nor while the screen is coming in (the tick's picture then).
 * <p>
 * The middle drawn again is only the box round the car as the tick drew it
 * (the pixels the car changed), grown by what five degrees of turning can
 * add, so a frame between ticks copies and blends a few hundred thousand
 * pixels rather than the whole picture's middle (46.7 frames a second on
 * the owner's PC at 1920x1080 when the whole middle was drawn again).
 */
final class SelectFrames {

    /** How far the car turns, and its wheels, in a tick (GameUi.carselect). */
    private static final int TURN = 5;
    private static final int WHEELS = -10;

    private static BufferedImage under;
    private static BufferedImage over;
    private static Graphics2D overGraphics;
    private static BufferedImage picture;
    private static Graphics2D target;
    private static boolean capturing;
    private static boolean captured;
    private static boolean valid;
    private static ContO model;
    private static int car;
    private static int xz;
    private static int wzy;
    /** Where the frames between ticks draw: round the car, in the picture's own pixels. */
    private static final Rectangle region = new Rectangle();
    /** True if anything drawn over the car lies in {@link #region}. */
    private static boolean overInRegion;

    private SelectFrames() {
    }

    /** The car select is about to tick, drawing into {@code drawn} ({@code into}'s graphics). Game thread. */
    static void begin(BufferedImage drawn, Graphics2D into) {
        valid = false;
        captured = false;
        if (drawn == null || into == null) {
            return;
        }
        int w = drawn.getWidth();
        int h = drawn.getHeight();
        if (under == null || under.getWidth() != w || under.getHeight() != h) {
            if (overGraphics != null) {
                overGraphics.dispose();
            }
            under = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            over = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            overGraphics = over.createGraphics();
        }
        picture = drawn;
        target = into;
        capturing = true;
    }

    /**
     * From {@link GameUi#drawSelectCar}, before the car is drawn: keeps what
     * lies under it, and the car as it is now. Nothing outside a tick that
     * {@link #begin} began.
     */
    static void beforeCar(ContO drawnModel, int drawnCar) {
        if (!capturing) {
            return;
        }
        Graphics2D g = under.createGraphics();
        try {
            g.drawImage(picture, 0, 0, null);
        } finally {
            g.dispose();
        }
        model = drawnModel;
        car = drawnCar;
        xz = drawnModel.xz;
        wzy = drawnModel.wzy;
    }

    /**
     * From {@link GameUi#drawSelectCar}, after the car is drawn: where the
     * rest of the car select draws, a clear layer over the car (null to go on
     * drawing into the picture).
     */
    static Graphics2D afterCar() {
        if (!capturing || model == null) {
            return null;
        }
        capturing = false;
        captured = true;
        carBox();
        overGraphics.setComposite(AlphaComposite.Clear);
        overGraphics.fillRect(0, 0, over.getWidth(), over.getHeight());
        overGraphics.setComposite(AlphaComposite.SrcOver);
        overGraphics.setTransform(target.getTransform()); // the menus' picture's scale, as the picture's
        overGraphics.setClip(null);
        overGraphics.setRenderingHints(target.getRenderingHints());
        overGraphics.setFont(target.getFont());
        overGraphics.setColor(target.getColor());
        return overGraphics;
    }

    /**
     * The tick is over: what was drawn over the car goes onto the picture,
     * which is then the tick's picture as it always was. {@code steady}: the
     * car select stands still, so the frames until the next tick may turn the
     * car on.
     */
    static void end(GameUi ui, boolean steady) {
        capturing = false;
        if (!captured) {
            return;
        }
        ui.setTarget(target);
        AffineTransform scale = target.getTransform();
        try {
            target.setTransform(new AffineTransform());
            target.drawImage(over, 0, 0, null);
        } finally {
            target.setTransform(scale);
        }
        overInRegion = anyCover(over, region);
        valid = steady;
    }

    /** The middle of the picture, where the car stands. */
    private static Rectangle middle() {
        int w = picture.getWidth();
        int h = picture.getHeight();
        return new Rectangle(w / 8, h / 6, w * 3 / 4, h * 3 / 4);
    }

    /**
     * {@link #region}: the box of the middle's pixels the car (and its
     * shadow) changed in this tick's picture, grown by what turning it on
     * through the tick can add; the whole middle when the pictures cannot be
     * compared pixel by pixel.
     */
    private static void carBox() {
        Rectangle mid = middle();
        region.setBounds(mid);
        int[] now = pixels(picture);
        int[] was = pixels(under);
        if (now == null || was == null) {
            return;
        }
        int w = picture.getWidth();
        int left = Integer.MAX_VALUE;
        int right = -1;
        int top = Integer.MAX_VALUE;
        int bottom = -1;
        for (int y = mid.y; y < mid.y + mid.height; y++) {
            int row = y * w;
            for (int x = mid.x; x < mid.x + mid.width; x++) {
                if (((now[row + x] ^ was[row + x]) & 0xFFFFFF) != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = y;
                }
            }
        }
        if (right < 0) {
            return; // nothing drawn: keep the whole middle
        }
        int grow = 8 + (int) (0.15F * Math.max(right - left, bottom - top));
        region.setBounds(left - grow, top - grow, right - left + 1 + 2 * grow, bottom - top + 1 + 2 * grow);
        Rectangle.intersect(region, mid, region);
    }

    /** An image's pixels, packed one int each with no offset, or null. */
    private static int[] pixels(BufferedImage image) {
        int type = image.getType();
        if ((type != BufferedImage.TYPE_INT_RGB && type != BufferedImage.TYPE_INT_ARGB)
                || !(image.getRaster().getDataBuffer() instanceof DataBufferInt buffer) || buffer.getOffset() != 0
                || image.getRaster().getSampleModelTranslateX() != 0) {
            return null;
        }
        return buffer.getData();
    }

    /** True if any pixel of {@code layer} in {@code box} is not clear (or it cannot tell). */
    private static boolean anyCover(BufferedImage layer, Rectangle box) {
        int[] p = pixels(layer);
        if (p == null) {
            return true;
        }
        int w = layer.getWidth();
        for (int y = box.y; y < box.y + box.height; y++) {
            int row = y * w;
            for (int x = box.x; x < box.x + box.width; x++) {
                if ((p[row + x] >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** True if a frame between two ticks can be drawn now. */
    static boolean valid() {
        return valid;
    }

    /** The car select is left, or its picture remade: no frames between ticks until it ticks again. */
    static void stop() {
        valid = false;
        capturing = false;
    }

    /**
     * A frame {@code share} (0 to 1) of the way to the next tick: the middle
     * of the picture, where the car stands, drawn again with the car turned
     * on that far. Game thread.
     */
    static void draw(float share) {
        if (!valid || model == null) {
            return;
        }
        java.awt.Shape clip = target.getClip();
        AffineTransform scale = target.getTransform();
        AffineTransform none = new AffineTransform();
        int keptXz = model.xz;
        int keptWzy = model.wzy;
        try {
            // the layers are the picture's own pixels; the car is drawn in the menus' picture as always
            target.setTransform(none);
            target.setClip(region);
            target.drawImage(under, 0, 0, null);
            target.setTransform(scale);
            model.xz = xz + Math.round(TURN * share);
            model.wzy = wzy + Math.round(WHEELS * share);
            GameUi.drawSelectCar(target, model, car);
            if (overInRegion) {
                target.setTransform(none);
                target.drawImage(over, 0, 0, null);
            }
        } finally {
            model.xz = keptXz;
            model.wzy = keptWzy;
            target.setTransform(scale);
            target.setClip(clip);
        }
    }
}
