package nfm.lit;

import nfm.lit.features.ExtrasCheck;
import nfm.lit.gpu.SceneList;

/**
 * Checks software's depth test ({@link SoftDepth}) on scenes made up here
 * (picture, "Both renderers draw what is nearest, for every addition"):
 * whatever lies nearest shows whatever order it was queued in; a mark is
 * tested but hides nothing; a sky band lies behind everything and a drop on
 * the lens, queued at the eye, in front of the world; the far scenery
 * (mountains, clouds) behind everything; a shape worked out on screen is as
 * near as what it belongs to reaches; a line behind a surface is hidden.
 */
public final class SoftDepthCheck {

    private static final String F = "depth";
    private static final int W = 64;
    private static final int H = 48;
    private static final int NEAR = 0xd02020;
    private static final int FAR = 0x2040d0;

    /** A made-up placed scene: per polygon where its corners start and their depths. */
    private static final class Made implements SoftDepth.Corners {
        final int[] at = new int[16];
        final float[][] depth = new float[16][];
        int count;

        @Override
        public int polygonCount() {
            return count;
        }

        @Override
        public int polygonAt(int p) {
            return at[p];
        }

        @Override
        public float cornerDepth(int p, int k) {
            return depth[p][k];
        }

        @Override
        public float nearestDepth() {
            return 10F;
        }
    }

    private final SceneList list = new SceneList();
    private final Made made = new Made();
    private final SoftDepth soft = new SoftDepth();

    private SoftDepthCheck() {
    }

    public static void run() {
        SoftDepthCheck c = new SoftDepthCheck();
        c.nearestShows();
        c.markHidesNothing();
        c.skyBehindAll();
        c.lensInFront();
        c.shapeAsNearAsItsObject();
        c.farSceneryBehindAll();
        c.farSceneryOnTheCard();
        c.lineBehind();
        c.keptScenePlaced();
    }

    /** A square {@code x0..x1} by {@code y0..y1} at {@code depth} (NaN: on the lens, infinite: a sky band) in {@code rgb}. */
    private void square(int op, float x0, float y0, float x1, float y1, float depth, int rgb) {
        list.setColor(rgb);
        int[] xs = {(int) x0, (int) x1, (int) x1, (int) x0};
        int[] ys = {(int) y0, (int) y0, (int) y1, (int) y1};
        float[] ex = {x0, x1, x1, x0};
        float[] ey = {y0, y0, y1, y1};
        int start = list.size();
        list.polygon(op, xs, ys, 4, ex, ey);
        made.at[made.count] = start + 2 + 2 * 4;
        made.depth[made.count] = new float[] {depth, depth, depth, depth};
        made.count++;
    }

    private void begin() {
        list.clear();
        made.count = 0;
    }

    private int fill(int x, int y) {
        soft.fill(list, new SoftDepth.Corners[] {made}, new int[] {0}, 1, W, H);
        return soft.image().getRGB(x, y) & 0xffffff;
    }

    private void nearestShows() {
        begin();
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR);
        square(SceneList.FILL_POLYGON, 20, 10, 60, 44, 400F, FAR); // queued last, but farther
        int shared = fill(30, 20);
        int farOnly = soft.image().getRGB(50, 30) & 0xffffff;
        ExtrasCheck.check(F, "the nearest shows, whatever order it was queued in",
                shared == NEAR && farOnly == FAR && soft.hidden > 0,
                "shared pixel " + Integer.toHexString(shared) + " (near " + Integer.toHexString(NEAR)
                        + "), the farther alone " + Integer.toHexString(farOnly) + ", " + soft.hidden + " pixels hidden");
    }

    private void markHidesNothing() {
        begin();
        list.mark(true);
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR); // a mark (a shadow), near
        list.mark(false);
        square(SceneList.FILL_POLYGON, 20, 10, 60, 44, 400F, FAR);
        int shared = fill(30, 20);
        ExtrasCheck.check(F, "a mark is tested but hides nothing", shared == FAR,
                "shared pixel " + Integer.toHexString(shared) + " (the farther surface " + Integer.toHexString(FAR) + ")");
    }

    private void skyBehindAll() {
        begin();
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR);
        square(SceneList.FILL_POLYGON, 20, 10, 60, 44, Float.POSITIVE_INFINITY, FAR); // a sky band, queued last
        int shared = fill(30, 20);
        int skyOnly = soft.image().getRGB(50, 30) & 0xffffff;
        ExtrasCheck.check(F, "a sky or ground band lies behind everything, whatever order it was queued in",
                shared == NEAR && skyOnly == FAR,
                "shared pixel " + Integer.toHexString(shared) + " (near " + Integer.toHexString(NEAR)
                        + "), the band alone " + Integer.toHexString(skyOnly));
    }

    /**
     * A polygon on the lens (a drop, the wipers, a flash: its corners kept as values) has no place in the world:
     * its extra queues it at the eye, nearest of all (or on the windscreen, under the helmet cam's own car
     * inside), and it is drawn there over whatever lies behind it.
     */
    private void lensInFront() {
        begin();
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR);
        square(SceneList.FILL_POLYGON, 20, 10, 60, 44, Float.NaN, FAR); // a drop on the lens, queued at the eye
        int shared = fill(30, 20);
        ExtrasCheck.check(F, "a polygon on the lens, queued at the eye, lies in front of the world", shared == FAR,
                "shared pixel " + Integer.toHexString(shared) + " (the lens " + Integer.toHexString(FAR) + ")");
    }

    /**
     * A shape the game works out on screen for an object (a burning wreck's, a dust puff's) takes the depth of
     * the point it belongs to, as near as the object reaches, never none: so the snow in front of a wreck's
     * middle but behind its bumper does not cover it, and what is in front of all of it does.
     */
    private void shapeAsNearAsItsObject() {
        RetainedScene scene = new RetainedScene();
        scene.begin();
        int middle = scene.camera(0F, 0F, 1000F, 1, Medium.cz);
        scene.reach(middle, 120F);
        float[] shape = new float[4]; // a corner's x and y stand for the same point
        float[] itself = new float[4];
        for (int k = 0; k < 4; k++) {
            shape[k] = RetainedScene.handle(scene.screen(middle, k == 1 || k == 2 ? 30F : -30F, k >= 2 ? 30F : -30F));
            itself[k] = RetainedScene.handle(middle); // the object's middle itself
        }
        scene.polygon(0, 4, shape, shape);
        scene.polygon(8, 4, itself, itself);
        int[] data = new int[16];
        scene.realize(scene.recorded, data);
        float shown = scene.cornerDepth(0, 0);
        float world = scene.cornerDepth(1, 0);
        ExtrasCheck.check(F, "a shape worked out on screen is as near as what it belongs to reaches",
                !Float.isNaN(shown) && Math.abs(world - 120F - shown) < 0.01F,
                "the shape's corner at depth " + shown + ", the object's middle at " + world + ", reaching 120 nearer");
    }

    /**
     * The game places mountains in a world 30 times smaller than the stage's, and clouds in one 20 times smaller,
     * so they creep past as if very far off: their placed depth is the small world's. Taken as it is, a mountain
     * 500 off in its world would hide a car or a repair hoop 3000 off on the stage, though the real mountain is
     * 15000 off; so a corner of the far scenery lies behind everything, as a sky band does, on the card too
     * (the same rule, ScenePoints.depthPoint), while a corner on the stage keeps its depth.
     */
    private void farSceneryBehindAll() {
        RetainedScene scene = new RetainedScene();
        scene.begin();
        float[] mountain = new float[4];
        float[] cloud = new float[4];
        float[] stage = new float[4];
        for (int k = 0; k < 4; k++) {
            float x = k == 1 || k == 2 ? 200F : -200F;
            float y = k >= 2 ? 100F : -100F;
            mountain[k] = RetainedScene.handle(scene.camera(x, y, 500F, 30, 10));
            cloud[k] = RetainedScene.handle(scene.camera(x, y, 400F, 20, 10));
            stage[k] = RetainedScene.handle(scene.camera(x, y, 3000F, 1, Medium.cz));
        }
        scene.polygon(0, 4, mountain, mountain);
        scene.polygon(8, 4, cloud, cloud);
        scene.polygon(16, 4, stage, stage);
        int[] data = new int[24];
        scene.realize(scene.recorded, data);
        float mountainAt = scene.cornerDepth(0, 0);
        float cloudAt = scene.cornerDepth(1, 0);
        float stageAt = scene.cornerDepth(2, 0);
        ExtrasCheck.check(F, "far scenery (mountains, clouds) lies behind everything, the stage keeps its depth",
                mountainAt == Float.POSITIVE_INFINITY && cloudAt == Float.POSITIVE_INFINITY
                        && Math.abs(stageAt - 3000F) < 1F,
                "a mountain's corner at depth " + mountainAt + ", a cloud's at " + cloudAt + ", the stage's at "
                        + stageAt + " (3000 off)");
    }

    /**
     * The card's side of {@link #farSceneryBehindAll}: a mountain and a stage polygon recorded as the game records
     * them (Precise.camera with the divisor Medium.drawmountains passes, bound and filled while a scene is kept), then
     * built as the card gets them: the mountain goes to the card behind everything (role 3: no depth written, hidden
     * wherever anything has one), the stage with its depth written (0).
     */
    private void farSceneryOnTheCard() {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(W, H,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        SceneRecorder recorder = new SceneRecorder();
        RetainedScene scene = new RetainedScene();
        nfm.lit.gpu.ProjectedScene card = new nfm.lit.gpu.ProjectedScene();
        int[] xs = {4, 40, 40, 4};
        int[] ys = {4, 4, 40, 40};
        int[] px = {-200, 200, 200, -200};
        int[] py = {-100, -100, 100, 100};
        int[] pz = new int[4];
        float[] ex = new float[4];
        float[] ey = new float[4];
        int[] flags;
        try {
            scene.begin();
            recorder.begin(g);
            Precise.begin(recorder, scene);
            java.util.Arrays.fill(pz, 500);
            Precise.camera(px, py, pz, 4, 30, 10, ex, ey); // a mountain, in its world 30 times smaller
            Precise.bind(xs, ys, ex, ey, 4, 1);
            recorder.fillPolygon(xs, ys, 4);
            java.util.Arrays.fill(pz, 3000);
            Precise.camera(px, py, pz, 4, 1, 10, ex, ey); // the stage
            Precise.bind(xs, ys, ex, ey, 4, 2);
            recorder.fillPolygon(xs, ys, 4);
            Precise.end();
            scene.export(card.points());
            flags = card.depthFlags(recorder.list());
        } finally {
            Precise.end();
            g.dispose();
        }
        ExtrasCheck.check(F, "on the card too, a mountain goes behind everything and the stage keeps its depth",
                flags.length == 4 && flags[1] == 3 && flags[3] == 0,
                "the card's depth flags " + java.util.Arrays.toString(flags)
                        + " (per polygon where it starts, then 3 behind everything, 0 its depth written)");
    }

    /**
     * A polygon recorded with no exact corners is drawn in the game's order alone, with no depth test (as on
     * the card): only a screen overlay may be one. While a scene is kept for a tick every polygon drawn, the
     * game's and every extra's, is recorded with its corners placed (exact), so none of the race's can cover
     * what is nearer by being queued later; after the scene (the HUD) they are the screen's own.
     */
    private void keptScenePlaced() {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(W, H,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        SceneRecorder recorder = new SceneRecorder();
        RetainedScene scene = new RetainedScene();
        int[] xs = {4, 40, 40, 4};
        int[] ys = {4, 4, 40, 40};
        int[] ops = new int[3];
        try {
            scene.begin();
            recorder.begin(g);
            Precise.begin(recorder, scene);
            recorder.fillPolygon(xs, ys, 4);
            recorder.drawPolygon(xs, ys, 4);
            Precise.end();
            recorder.fillPolygon(xs, ys, 4); // after the scene: the HUD's
            int[] data = recorder.list().data();
            int placed = 2 + 4 * xs.length;
            ops[0] = data[0];
            ops[1] = data[placed];
            ops[2] = data[2 * placed];
        } finally {
            Precise.end();
            g.dispose();
        }
        ExtrasCheck.check(F, "every polygon drawn while a scene is kept is placed, none drawn in order alone",
                ops[0] == SceneList.FILL_POLYGON_EXACT && ops[1] == SceneList.DRAW_POLYGON_EXACT
                        && ops[2] == SceneList.FILL_POLYGON,
                "in the scene a fill as " + ops[0] + " and a line as " + ops[1] + " (placed: "
                        + SceneList.FILL_POLYGON_EXACT + ", " + SceneList.DRAW_POLYGON_EXACT + "), after it a fill as "
                        + ops[2] + " (" + SceneList.FILL_POLYGON + ")");
    }

    private void lineBehind() {
        begin();
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR);
        square(SceneList.DRAW_POLYGON, 10, 10, 30, 30, 400F, FAR); // an outline behind the surface
        square(SceneList.DRAW_POLYGON, 44, 10, 60, 30, 400F, FAR); // and one clear of it
        int behind = fill(10, 20);
        int clear = soft.image().getRGB(44, 20) & 0xffffff;
        ExtrasCheck.check(F, "a line behind a surface is hidden", behind == NEAR && clear == FAR,
                "behind " + Integer.toHexString(behind) + ", clear of it " + Integer.toHexString(clear));
    }
}
