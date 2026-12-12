package nfm.lit;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * The car select at the display's rate (the owner, 2026-12-01: "the car
 * select should not run at 25 fps"; 2026-12-12: the car dropping in from the
 * top ran at 25, then turned at the display's rate). The menus tick every
 * 40 ms and draw themselves as they tick, and every timer in them counts
 * those ticks, so the menu still ticks as it did. What moves between two
 * ticks is the car: each tick turns it on its turntable five degrees and its
 * wheels ten, and after the player picks another, drops the new car 100
 * units a tick from the top of the picture to the turntable. So as the car
 * select ticks, it is drawn in three layers: what lies under the car (the
 * backdrop and the title), the car, and what is drawn over it (its name, the
 * stats, the buttons, on a clear layer). The tick's picture is the three put
 * together, exactly as before. The tick leaves the car where the next tick
 * will draw it, so each frame between two ticks puts the under and over
 * layers back round the car moved that share of the way from where this tick
 * drew it to where the next one will: turned, and dropped. The one tick that
 * swaps the car for another holds its own picture until the next.
 * <p>
 * The part drawn again is only the box round the car as the tick drew it
 * (the pixels the car and its shadow changed), grown by what five degrees of
 * turning can add and stretched by how far it moves on the picture, so a
 * frame between ticks copies and blends a few hundred thousand pixels rather
 * than the whole picture (46.7 frames a second on the owner's PC at
 * 1920x1080 when the whole middle was drawn again).
 */
final class SelectFrames {

    /** A pose of the car: where it is, how it is turned, how far its wheels have rolled. */
    private static final int X = 0;
    private static final int Y = 1;
    private static final int Z = 2;
    private static final int XZ = 3;
    private static final int XY = 4;
    private static final int ZY = 5;
    private static final int WZY = 6;
    private static final int POSE = 7;

    private static BufferedImage under;
    private static BufferedImage over;
    private static Graphics2D overGraphics;
    private static BufferedImage picture;
    private static Graphics2D target;
    private static boolean capturing;
    private static boolean captured;
    /**
     * Frames between ticks may be shown: the car select ticked as itself, on
     * through the next tick with the same car (not the tick the screen came
     * in on, nor the one that swapped the car, nor the last).
     */
    private static boolean valid;
    private static boolean cameIn;
    private static ContO model;
    private static int car;
    /** The car's pose as this tick drew it, and as the next tick will. */
    private static final int[] drawn = new int[POSE];
    private static final int[] next = new int[POSE];
    /** Where the frames between ticks draw: round the car, in the picture's own pixels. */
    private static final Rectangle region = new Rectangle();
    /** True if anything drawn over the car lies in {@link #region}. */
    private static boolean overInRegion;
    /**
     * The rows of {@link #over} drawn in by the last tick, in bands of rows
     * next to each other, each as wide as what was drawn in its rows: all
     * that has to be put on the picture, and cleared for the next tick.
     */
    private static final java.util.List<Rectangle> overBands = new java.util.ArrayList<>();
    /** False until {@link #overBands} holds the layer's drawing (a new layer, or one that cannot be read). */
    private static boolean overBanded;

    private SelectFrames() {
    }

    /** The car select is about to tick, drawing into {@code drawnInto} ({@code into}'s graphics). Game thread. */
    static void begin(BufferedImage drawnInto, Graphics2D into) {
        valid = false;
        captured = false;
        if (drawnInto == null || into == null) {
            return;
        }
        int w = drawnInto.getWidth();
        int h = drawnInto.getHeight();
        if (under == null || under.getWidth() != w || under.getHeight() != h) {
            if (overGraphics != null) {
                overGraphics.dispose();
            }
            under = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            over = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            overGraphics = over.createGraphics();
            overBands.clear();
            overBanded = true; // a new layer is clear
        }
        picture = drawnInto;
        target = into;
        capturing = true;
    }

    /**
     * From the car select, before the car is drawn: keeps what lies under it,
     * and the car as it is now ({@code screenCameIn}: the tick the screen
     * comes in on, which draws it where it last stood). Nothing outside a
     * tick that {@link #begin} began.
     */
    static void beforeCar(ContO drawnModel, int drawnCar, boolean screenCameIn) {
        if (!capturing) {
            return;
        }
        cameIn = screenCameIn;
        Graphics2D g = under.createGraphics();
        try {
            g.drawImage(picture, 0, 0, null);
        } finally {
            g.dispose();
        }
        model = drawnModel;
        car = drawnCar;
        pose(drawnModel, drawn);
    }

    /**
     * From the car select, after the car is drawn: where the rest of the car
     * select draws, a clear layer over the car (null to go on
     * drawing into the picture).
     */
    static Graphics2D afterCar() {
        if (!capturing || model == null) {
            return null;
        }
        capturing = false;
        captured = true;
        carBox();
        clearOver();
        overGraphics.setTransform(target.getTransform()); // the menus' picture's scale, as the picture's
        overGraphics.setClip(null);
        overGraphics.setRenderingHints(target.getRenderingHints());
        overGraphics.setFont(target.getFont());
        overGraphics.setColor(target.getColor());
        return overGraphics;
    }

    /**
     * The tick is over: what was drawn over the car goes onto the picture,
     * which is then the tick's picture as it always was. {@code standing}:
     * the car the car select now shows, as the next tick will draw it, so
     * the frames until then can move the car there.
     */
    static void end(GameUi ui, ContO standing) {
        capturing = false;
        if (!captured) {
            return;
        }
        ui.setTarget(target);
        AffineTransform scale = target.getTransform();
        findOverBands();
        try {
            target.setTransform(new AffineTransform());
            if (overBanded) {
                for (Rectangle band : overBands) {
                    int right = band.x + band.width;
                    int bottom = band.y + band.height;
                    target.drawImage(over, band.x, band.y, right, bottom, band.x, band.y, right, bottom, null);
                }
            } else {
                target.drawImage(over, 0, 0, null);
            }
        } finally {
            target.setTransform(scale);
        }
        valid = standing == model && !cameIn;
        if (valid) {
            pose(model, next);
            stretchRegion(scale);
        }
        overInRegion = valid && anyCover(over, region);
    }

    /** Clears {@link #over} for the tick: only the bands the last tick drew in, when they are known. */
    private static void clearOver() {
        int[] p = pixels(over);
        if (p == null || !overBanded) {
            overGraphics.setTransform(new AffineTransform());
            overGraphics.setClip(null);
            overGraphics.setComposite(AlphaComposite.Clear);
            overGraphics.fillRect(0, 0, over.getWidth(), over.getHeight());
            overGraphics.setComposite(AlphaComposite.SrcOver);
            return;
        }
        int w = over.getWidth();
        for (Rectangle band : overBands) {
            for (int y = band.y; y < band.y + band.height; y++) {
                int row = y * w;
                java.util.Arrays.fill(p, row + band.x, row + band.x + band.width, 0);
            }
        }
    }

    /**
     * {@link #overBands}: the rows of {@link #over} the tick drew in. A row
     * left clear is all zeros, so rows are compared with a clear one whole.
     */
    private static void findOverBands() {
        overBands.clear();
        int[] p = pixels(over);
        overBanded = p != null;
        if (p == null) {
            return;
        }
        int w = over.getWidth();
        int h = over.getHeight();
        if (clearRow.length != w) {
            clearRow = new int[w];
        }
        Rectangle band = null;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int first = java.util.Arrays.mismatch(p, row, row + w, clearRow, 0, w);
            if (first < 0) {
                band = null;
                continue;
            }
            int last = w - 1;
            while (p[row + last] == 0) {
                last--;
            }
            if (band == null) {
                band = new Rectangle(first, y, last - first + 1, 1);
                overBands.add(band);
            } else {
                band.add(new Rectangle(first, y, last - first + 1, 1));
            }
        }
    }

    private static int[] clearRow = new int[0];

    private static void pose(ContO m, int[] into) {
        into[X] = m.x;
        into[Y] = m.y;
        into[Z] = m.z;
        into[XZ] = m.xz;
        into[XY] = m.xy;
        into[ZY] = m.zy;
        into[WZY] = m.wzy;
    }

    private static void place(ContO m, int[] pose) {
        m.x = pose[X];
        m.y = pose[Y];
        m.z = pose[Z];
        m.xz = pose[XZ];
        m.xy = pose[XY];
        m.zy = pose[ZY];
        m.wzy = pose[WZY];
    }

    /** The middle of the picture, where the car stands on its turntable. */
    private static Rectangle middle() {
        int w = picture.getWidth();
        int h = picture.getHeight();
        return new Rectangle(w / 8, h / 6, w * 3 / 4, h * 3 / 4);
    }

    /**
     * {@link #region}: the box of the pixels the car (and its shadow) changed
     * in the middle of this tick's picture, grown by what turning it on
     * through the tick can add; the whole middle when the pictures cannot be
     * compared pixel by pixel. What the car covers beyond the middle (as it
     * drops in) {@link #stretchRegion} adds.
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
            int from = y * w + mid.x;
            int to = from + mid.width;
            int i = from;
            int first = -1;
            while (i < to) { // rows alike are passed over whole, compared many pixels at a time
                int at = java.util.Arrays.mismatch(now, i, to, was, i, to);
                if (at < 0) {
                    break;
                }
                if (((now[i + at] ^ was[i + at]) & 0xFFFFFF) != 0) {
                    first = i + at;
                    break;
                }
                i += at + 1; // only the unused top byte differs
            }
            if (first < 0) {
                continue;
            }
            int last = to - 1;
            while (((now[last] ^ was[last]) & 0xFFFFFF) == 0) {
                last--;
            }
            left = Math.min(left, first - y * w);
            right = Math.max(right, last - y * w);
            top = Math.min(top, y);
            bottom = y;
        }
        if (right < 0) {
            return; // nothing drawn: keep the whole middle
        }
        int grow = 8 + (int) (0.15F * Math.max(right - left, bottom - top));
        region.setBounds(left - grow, top - grow, right - left + 1 + 2 * grow, bottom - top + 1 + 2 * grow);
        Rectangle.intersect(region, mid, region);
    }

    /**
     * {@link #region} stretched over the way the car goes until the next
     * tick: grown to take in all the car can cover where this tick drew it
     * and where the next will, even what was off the picture (a car dropping
     * in from above it), as {@code scale} puts the menus' picture on the
     * picture's own pixels.
     */
    private static void stretchRegion(AffineTransform scale) {
        if (next[X] == drawn[X] && next[Y] == drawn[Y] && next[Z] == drawn[Z]) {
            return; // only turning: the box as grown covers it
        }
        for (int[] pose : new int[][] {drawn, next}) {
            Rectangle reach = scale.createTransformedShape(reachAt(pose)).getBounds();
            reach.grow(8, 8);
            region.add(reach);
        }
        Rectangle.intersect(region, new Rectangle(0, 0, picture.getWidth(), picture.getHeight()), region);
    }

    /** The box the car is drawn within on the menus' picture with it at {@code pose}. */
    private static Rectangle reachAt(int[] pose) {
        int[] kept = new int[POSE];
        pose(model, kept);
        try {
            place(model, pose);
            return GameUi.selectCarReach(model);
        } finally {
            place(model, kept);
        }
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

    /** True if a frame between two ticks can be shown now. */
    static boolean valid() {
        return valid;
    }

    /**
     * The part of the picture (its own pixels) a frame between two ticks
     * draws again, all it changes since the tick's picture; null when no
     * such frame is drawn.
     */
    static Rectangle region() {
        return valid ? new Rectangle(region) : null;
    }

    /**
     * A frame {@code share} (0 to 1) of the way to the next tick: the part of
     * the picture round the car drawn again with the car that far on its
     * way. Game thread.
     */
    static void draw(float share) {
        if (!valid) {
            return;
        }
        java.awt.Shape clip = target.getClip();
        AffineTransform scale = target.getTransform();
        AffineTransform none = new AffineTransform();
        int[] kept = new int[POSE];
        pose(model, kept);
        int[] shown = new int[POSE];
        for (int i = X; i <= Z; i++) {
            shown[i] = GameSparker.mix(drawn[i], next[i], share);
        }
        for (int i = XZ; i <= ZY; i++) {
            shown[i] = GameSparker.mixPeriodic(drawn[i], next[i], share, 360); // the shorter way round
        }
        shown[WZY] = GameSparker.mixPeriodic(drawn[WZY], next[WZY], share, 45); // the wheels look alike each 45 degrees
        try {
            // the layers are the picture's own pixels; the car is drawn in the menus' picture as always
            target.setTransform(none);
            target.setClip(region);
            target.drawImage(under, 0, 0, null);
            target.setTransform(scale);
            place(model, shown);
            GameUi.drawSelectCar(target, model, car);
            if (overInRegion) {
                target.setTransform(none);
                target.drawImage(over, 0, 0, null);
            }
        } finally {
            place(model, kept);
            target.setTransform(scale);
            target.setClip(clip);
        }
    }
}
