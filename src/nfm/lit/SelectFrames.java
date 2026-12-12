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
        try {
            target.setTransform(new AffineTransform());
            target.drawImage(over, 0, 0, null);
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
