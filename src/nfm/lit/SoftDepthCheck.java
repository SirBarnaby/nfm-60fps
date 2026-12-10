package nfm.lit;

import nfm.lit.features.ExtrasCheck;
import nfm.lit.gpu.SceneList;

/**
 * Checks software's depth test ({@link SoftDepth}) on scenes made up here
 * (picture, "Both renderers draw what is nearest, for every addition"):
 * whatever lies nearest shows whatever order it was queued in; a mark is
 * tested but hides nothing; a polygon with no depth of its own is drawn in
 * the game's order; a line behind a surface is hidden.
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
        c.noDepthInOrder();
        c.lineBehind();
    }

    /** A square {@code x0..x1} by {@code y0..y1} at {@code depth} (NaN: none) in {@code rgb}. */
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

    private void noDepthInOrder() {
        begin();
        square(SceneList.FILL_POLYGON, 4, 4, 40, 40, 100F, NEAR);
        square(SceneList.FILL_POLYGON, 20, 10, 60, 44, Float.NaN, FAR); // a sky band: no depth of its own
        int shared = fill(30, 20);
        ExtrasCheck.check(F, "a polygon with no depth is drawn in the game's order", shared == FAR,
                "shared pixel " + Integer.toHexString(shared));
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
