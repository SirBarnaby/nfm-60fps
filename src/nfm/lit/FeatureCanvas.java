package nfm.lit;

import java.awt.Graphics2D;
import nfm.lit.features.Canvas;

/**
 * Draws the extras' polygons into the race's scene as the game draws its own:
 * whole pixels for software, and while a frame is recorded for the graphics
 * card the exact corners ({@link Precise}), kept as points in a kept scene so
 * the card places them again for every frame. See-through polygons are
 * dithered on the card ({@link SceneRecorder#dither}) and drawn with alpha
 * in software. Used on the game thread, inside {@code renderScene} only.
 */
final class FeatureCanvas implements Canvas {

    private Graphics2D g;
    /** The recorder when the scene is recorded for the card, else null. */
    private SceneRecorder recorder;
    private float share = 1F;
    private float base = 1F;
    private ContO[] scene;
    private int cars;

    private final int[] sx = new int[MAX_CORNERS];
    private final int[] sy = new int[MAX_CORNERS];
    private int rgb;
    private boolean colored;
    private int coverage = 255;
    private boolean glowing;
    private boolean marking;

    /**
     * Starts a frame drawn into {@code target}, {@code share} of the way
     * between the ticks shown, the last real tick at {@code base} (1, or 0
     * when the tick ahead is shown); car {@code c} is {@code scene[c]}.
     */
    void begin(Graphics2D target, float share, float base, ContO[] scene, int cars) {
        this.g = target;
        this.recorder = target instanceof SceneRecorder r ? r : null;
        this.share = share;
        this.base = base;
        this.scene = scene;
        this.cars = cars;
    }

    /*
     * In a replay (FeatureBridge.replaying) what moves is drawn where the race's last tick left it: the race
     * takes no tick for it to move on towards, so it would move a tick's way and jump back at each of the
     * replay's ticks.
     */
    private boolean still;
    private static final float[] NOT_MOVING = new float[MAX_CORNERS];

    /** From now on what moves is drawn standing still ({@code still}), or moving between the ticks. */
    void still(boolean still) {
        this.still = still;
    }

    /** Before each item: opaque, not glowing, no colour yet. */
    void startItem() {
        colored = false;
        coverage = 255;
    }

    /** For tests that follow each polygon from frame to frame: the next polygons are item {@code item} of extra {@code feature}. */
    void tag(int feature, int item) {
        if (recorder != null) {
            recorder.tagItem(feature, item);
        }
    }

    /** After each item: back to what the game's own drawing expects. */
    void endItem() {
        if (recorder != null) {
            recorder.tagItem(-1, 0); // what the game draws next is not the item's
        }
        if (coverage != 255 && recorder != null) {
            recorder.dither(255);
        }
        coverage = 255;
        if (glowing) {
            Glow.off();
            glowing = false;
        }
        if (marking) {
            mark(false);
        }
    }

    void end() {
        g = null;
        recorder = null;
        scene = null;
    }

    @Override
    public void color(int rgb) {
        this.rgb = rgb & 0xffffff;
        colored = true;
        apply();
    }

    private void apply() {
        if (recorder != null) {
            recorder.dither(coverage);
            g.setColor(Colors.ofRgb(rgb));
        } else {
            g.setColor(coverage >= 255 ? Colors.ofRgb(rgb) : Colors.ofArgb(coverage << 24 | rgb));
        }
    }

    @Override
    public void dither(float level) {
        int c = Math.max(0, Math.min(255, Math.round(level * 255F)));
        if (c != coverage) {
            coverage = c;
            if (colored) {
                apply();
            }
        }
    }

    @Override
    public void mark(boolean on) {
        marking = on;
        if (recorder != null) {
            recorder.mark(on);
        }
    }

    @Override
    public void glow(float level) {
        int l = Math.max(0, Math.min(255, Math.round(level * 255F)));
        Glow.set(l);
        glowing = l != 0;
    }

    @Override
    public int fog(int color, float x, float y, float z) {
        return faded(lit(color >> 16 & 0xff, 0), lit(color >> 8 & 0xff, 1), lit(color & 0xff, 2), x, y, z);
    }

    @Override
    public int shown(int color, float x, float y, float z) {
        return faded(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, x, y, z);
    }

    /** {@code (r, gr, b)} faded into the stage's fog bands at {@code (x, y, z)}, as the game fades its models. */
    private static int faded(int r, int gr, int b, float x, float y, float z) {
        if (!Medium.trk) {
            float av = Precise.featureDistance(x, y, z);
            int fogd = Medium.fogd;
            for (int band = 0; band < 8; band++) {
                if (av > Medium.fade[band]) {
                    r = (r * fogd + Medium.cfade[0]) / (fogd + 1);
                    gr = (gr * fogd + Medium.cfade[1]) / (fogd + 1);
                    b = (b * fogd + Medium.cfade[2]) / (fogd + 1);
                }
            }
        }
        return r << 16 | gr << 8 | b;
    }

    /** A channel in the stage's light, as {@code Plane} lights a model's colour. */
    private static int lit(int value, int channel) {
        int c = (int) (value + value * (Medium.snap[channel] / 100F));
        return Math.max(0, Math.min(255, c));
    }

    @Override
    public void world(float[] x, float[] y, float[] z, int n) {
        if (n >= 3 && n <= MAX_CORNERS && Precise.featureWorld(x, y, z, n, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void moving(float[] x, float[] y, float[] z, float vx, float vy, float vz, int n) {
        float m = still ? 0F : 1F;
        if (n >= 3 && n <= MAX_CORNERS
                && Precise.featureMoving(x, y, z, vx * m, vy * m, vz * m, n, share, base, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void moving(float[] x, float[] y, float[] z, float[] vx, float[] vy, float[] vz, int n) {
        float[] mx = still ? NOT_MOVING : vx;
        float[] my = still ? NOT_MOVING : vy;
        float[] mz = still ? NOT_MOVING : vz;
        if (n >= 3 && n <= MAX_CORNERS && Precise.featureMoving(x, y, z, mx, my, mz, n, share, base, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void turning(float[] x, float[] y, float[] z, float midX, float midY, float midZ, float vx, float vy,
            float vz, float tx, float ty, float tz, int n) {
        float m = still ? 0F : 1F;
        if (n >= 3 && n <= MAX_CORNERS && Precise.featureTurning(x, y, z, midX, midY, midZ, vx * m, vy * m, vz * m,
                tx * m, ty * m, tz * m, n, share, base, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    private final int[] fixedX = new int[MAX_CORNERS];
    private final int[] fixedY = new int[MAX_CORNERS];

    @Override
    public void screen(float[] x, float[] y, int n) {
        if (n < 3 || n > MAX_CORNERS) {
            return;
        }
        int wide = Medium.w - Medium.iw;
        int high = Medium.h - Medium.ih;
        for (int k = 0; k < n; k++) {
            fixedX[k] = Medium.iw + Math.round(x[k] * wide);
            fixedY[k] = Medium.ih + Math.round(y[k] * high);
        }
        if (recorder == null) {
            g.fillPolygon(fixedX, fixedY, n);
            return;
        }
        recorder.unbind(); // whole pixels, kept where they are in every frame: moving with no object drawn before
        Precise.fixedOnScreen = true;
        try {
            g.fillPolygon(fixedX, fixedY, n);
        } finally {
            Precise.fixedOnScreen = false;
        }
    }

    @Override
    public void atCar(int car, float[] x, float[] y, float[] z, int n) {
        if (car >= 0 && car < cars && n >= 3 && n <= MAX_CORNERS
                && Precise.featureAtCar(scene[car], x, y, z, n, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void onCar(int car, float[] x, float[] y, float[] z, int n) {
        if (car >= 0 && car < cars && n >= 3 && n <= MAX_CORNERS
                && Precise.featureOnCar(scene[car], x, y, z, n, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void onBody(int car, float[] x, float[] y, float[] z, int n) {
        if (car >= 0 && car < cars && n >= 3 && n <= MAX_CORNERS
                && Precise.featureOnBody(scene[car], car, x, y, z, n, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void onGround(int car, float[] x, float[] y, float[] z, float[] groundY, int n) {
        if (car >= 0 && car < cars && n >= 3 && n <= MAX_CORNERS
                && Precise.featureOnGround(scene[car], x, y, z, groundY, n, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }

    @Override
    public void onWheel(int car, float[] x, float[] y, float[] z, int n, int steerX, int hubY, int hubZ) {
        if (car >= 0 && car < cars && n >= 3 && n <= MAX_CORNERS
                && Precise.featureOnWheel(scene[car], x, y, z, n, steerX, hubY, hubZ, sx, sy)) {
            g.fillPolygon(sx, sy, n);
        }
    }
}
