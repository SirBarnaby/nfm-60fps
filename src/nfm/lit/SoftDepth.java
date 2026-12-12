package nfm.lit;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import nfm.lit.gpu.SceneList;

/**
 * The graphics card's depth test in software (the owner, 2026-12-10: "make
 * something so that the render order for all of your future additions would
 * also be fixed [...] whatever is logical, not by some order"): a kept scene,
 * placed for a frame, filled as the card draws it ({@code GpuDisplay}'s
 * {@code submitScene}, {@code Shaders.DEPTH_FS}). First every polygon with a
 * depth of its own keeps the nearest depth at each pixel it covers, pushed
 * back by 1% and a unit; then the list is drawn in the game's order, each
 * polygon only where it is no farther than that. A polygon with a corner
 * kept as a value lies on the lens (a drop on it, the wipers, a flash), which
 * has no place in the world: its extra queues it at the eye (or on the
 * windscreen, under the helmet cam's car inside) and it is drawn there over
 * what lies behind it, and so is one recorded with no exact corners at all
 * ({@code FILL_POLYGON}, {@code DRAW_POLYGON}): only a screen overlay drawn
 * after the kept scene (the HUD) is one, as while a scene is kept
 * {@link SceneRecorder} places every polygon's corners ({@code SoftDepthCheck}
 * checks it); a sky or ground band, and the far scenery (mountains, clouds,
 * placed in a world shrunk 30 and 20 times), lies behind everything, hidden
 * by whatever has a depth; a shape worked out on screen (a dust puff, a burning
 * wreck) is as near as what it belongs to reaches
 * ({@code RetainedScene.cornerDepth}); a mark (a car's shadow), a line
 * and a see-through polygon are tested but keep no depth; a see-through one
 * is blended by its cover, as software always drew it. So whatever lies
 * nearest is what shows, in software as on the card, whatever order the
 * game or an extra queued it in.
 * <p>
 * Filled at pixel centres with the even-odd rule, the card's quarter pixel
 * shift included; nearness (1 / depth) is laid across each polygon as the
 * plane that fits its corners best. Used by the thread drawing the frame;
 * nothing is allocated once its buffers have grown.
 */
final class SoftDepth {

    /** Each polygon's corners' depths in a placed scene, in the list's order ({@link RetainedScene}). */
    interface Corners {
        /** Polygons with corners placed. */
        int polygonCount();

        /** Where polygon {@code p}'s exact x corners start in the scene's commands. */
        int polygonAt(int p);

        /** Polygon {@code p}'s corner {@code k}'s depth from the camera: NaN on the lens, infinite on a sky or ground band. */
        float cornerDepth(int p, int k);

        /** The nearest depth the game projects at: a corner nearer counts as there, and keeps no depth. */
        float nearestDepth();
    }

    /** -Dnfm.depthtest=off draws software frames in the game's order alone, as it does the card's. */
    static final boolean WANTED = !"off".equalsIgnoreCase(System.getProperty("nfm.depthtest"))
            && !"false".equalsIgnoreCase(System.getProperty("nfm.depthtest"));
    /** How much farther than the nearest a polygon may lie and still show: 1% and a unit, as the card's. */
    static final float PUSH_SHARE = 1.01F;
    static final float PUSH_UNITS = 1F;
    /** The card places a corner this far right of and below where the game puts it. */
    private static final float SHIFT = 0.25F;

    private BufferedImage image;
    private int[] pixels = new int[0];
    /** Per pixel: the nearest nearness drawn there, then (after the first pass) the least a polygon must have to show. */
    private float[] nearest = new float[0];
    private int width;
    private int height;

    /* the polygon being filled: its corners in the picture and its nearness's plane */
    private float[] px = new float[16];
    private float[] py = new float[16];
    private float[] pw = new float[16];
    private float planeA;
    private float planeB;
    private float planeC;
    private float[] crossings = new float[32];

    /* where the commands are drawn: the pane's offset and clip */
    private int offX;
    private int offY;
    private int clipX0;
    private int clipY0;
    private int clipX1;
    private int clipY1;

    /** For the checks: pixels hidden by a nearer one in the last fill. */
    int hidden;

    /** The picture filled last, {@code width} by {@code height}; valid until the next fill. */
    BufferedImage image() {
        return image;
    }

    /**
     * Fills {@code list}, the kept scene placed for the frame, into a picture
     * {@code w} by {@code h}, its polygons' corners' depths from
     * {@code scenes[s]} (whose commands start at {@code bases[s]} in the
     * list: a split screen's panes are joined into one).
     */
    void fill(SceneList list, Corners[] scenes, int[] bases, int count, int w, int h) {
        fit(w, h);
        Arrays.fill(pixels, 0, w * h, 0);
        Arrays.fill(nearest, 0, w * h, 0F);
        hidden = 0;
        pass(list, scenes, bases, count, true);
        for (int i = 0; i < w * h; i++) {
            float n = nearest[i];
            // as near as one PUSH_UNITS and PUSH_SHARE farther: 1 / (PUSH_SHARE / n + PUSH_UNITS)
            nearest[i] = n > 0F ? n / (PUSH_SHARE + PUSH_UNITS * n) : 0F;
        }
        pass(list, scenes, bases, count, false);
    }

    /** Draws the picture filled last into {@code g}, through {@code toCanvas} (null: as it is). */
    void drawInto(Graphics2D g, AffineTransform toCanvas) {
        if (toCanvas == null) {
            g.drawImage(image, 0, 0, null);
        } else {
            g.drawImage(image, toCanvas, null);
        }
    }

    private void fit(int w, int h) {
        if (image == null || image.getWidth() != w || image.getHeight() != h) {
            image = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_RGB);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            nearest = new float[Math.max(1, w * h)];
        }
        width = w;
        height = h;
    }

    /** One pass over the list: the nearest only ({@code first}), or the colours where they pass. */
    private void pass(SceneList list, Corners[] scenes, int[] bases, int count, boolean first) {
        int[] data = list.data();
        int size = list.size();
        int rgb = 0;
        int cover = 255;
        boolean mark = false;
        offX = 0;
        offY = 0;
        clipX0 = 0;
        clipY0 = 0;
        clipX1 = width;
        clipY1 = height;
        int scene = 0;
        int polygon = 0;
        for (int i = 0; i < size;) {
            int op = data[i];
            switch (op) {
                case SceneList.PANE -> {
                    offX = data[i + 1];
                    offY = data[i + 2];
                    clipX0 = Math.max(0, offX);
                    clipY0 = Math.max(0, offY);
                    clipX1 = Math.min(width, offX + data[i + 3]);
                    clipY1 = Math.min(height, offY + data[i + 4]);
                    i += 5;
                }
                case SceneList.SET_COLOR -> {
                    rgb = data[i + 1];
                    i += 2;
                }
                case SceneList.DITHER -> {
                    cover = data[i + 1];
                    i += 2;
                }
                case SceneList.MARK -> {
                    mark = data[i + 1] != 0;
                    i += 2;
                }
                case SceneList.ANTIALIAS, SceneList.TAG, SceneList.GLOW -> i += 2;
                case SceneList.FILL_RECT -> {
                    if (!first) {
                        rect(data[i + 1], data[i + 2], data[i + 3], data[i + 4], rgb, cover);
                    }
                    i += 5;
                }
                case SceneList.FILL_POLYGON, SceneList.DRAW_POLYGON -> {
                    int n = data[i + 1];
                    if (!first) {
                        corners(n);
                        for (int k = 0; k < n; k++) {
                            px[k] = data[i + 2 + k] + SHIFT;
                            py[k] = data[i + 2 + n + k] + SHIFT;
                        }
                        if (op == SceneList.FILL_POLYGON) {
                            fillPolygon(n, false, false, rgb, cover);
                        } else {
                            outline(n, false, rgb);
                        }
                    }
                    i += 2 + 2 * n;
                }
                case SceneList.FILL_POLYGON_EXACT, SceneList.DRAW_POLYGON_EXACT -> {
                    int n = data[i + 1];
                    int exactAt = i + 2 + 2 * n;
                    corners(n);
                    for (int k = 0; k < n; k++) {
                        px[k] = Float.intBitsToFloat(data[exactAt + k]) + SHIFT;
                        py[k] = Float.intBitsToFloat(data[exactAt + n + k]) + SHIFT;
                    }
                    // its corners' depths, if the kept scene placed it (polygons come in the list's order)
                    while (scene < count && (polygon >= scenes[scene].polygonCount()
                            || scenes[scene].polygonAt(polygon) + bases[scene] < exactAt)) {
                        if (polygon >= scenes[scene].polygonCount()) {
                            scene++;
                            polygon = 0;
                        } else {
                            polygon++;
                        }
                    }
                    boolean depth = scene < count && scenes[scene].polygonAt(polygon) + bases[scene] == exactAt;
                    boolean clamped = false;
                    boolean far = false;
                    if (depth) {
                        Corners s = scenes[scene];
                        float near = s.nearestDepth();
                        boolean lens = false;
                        for (int k = 0; k < n; k++) {
                            float z = s.cornerDepth(polygon, k);
                            far |= z == Float.POSITIVE_INFINITY;
                            lens |= Float.isNaN(z);
                            clamped |= z < near;
                            pw[k] = 1F / Math.max(z, near);
                        }
                        if (far) { // a sky or ground band, or far scenery: behind everything, hidden by whatever has a depth
                            Arrays.fill(pw, 0, n, 0F);
                        }
                        depth = far || !lens;
                        polygon++;
                    }
                    boolean fill = op == SceneList.FILL_POLYGON_EXACT;
                    if (depth) {
                        plane(n);
                    }
                    if (first) {
                        if (depth && fill && !mark && !clamped && !far && cover == 255) {
                            fillPolygon(n, true, true, rgb, cover);
                        }
                    } else if (fill) {
                        fillPolygon(n, depth, false, rgb, cover);
                    } else {
                        outline(n, depth, rgb);
                    }
                    i += 2 + 4 * n;
                }
                default -> throw new IllegalStateException("bad scene command " + op);
            }
        }
    }

    private void corners(int n) {
        if (px.length < n) {
            px = new float[n];
            py = new float[n];
            pw = new float[n];
            crossings = new float[n * 2];
        }
    }

    /** Fits nearness = a x + b y + c through the polygon's corners (least squares about their middle). */
    private void plane(int n) {
        float mx = 0F;
        float my = 0F;
        float mw = 0F;
        for (int k = 0; k < n; k++) {
            mx += px[k];
            my += py[k];
            mw += pw[k];
        }
        mx /= n;
        my /= n;
        mw /= n;
        double sxx = 0D;
        double sxy = 0D;
        double syy = 0D;
        double sxw = 0D;
        double syw = 0D;
        for (int k = 0; k < n; k++) {
            double dx = px[k] - mx;
            double dy = py[k] - my;
            double dw = pw[k] - mw;
            sxx += dx * dx;
            sxy += dx * dy;
            syy += dy * dy;
            sxw += dx * dw;
            syw += dy * dw;
        }
        double det = sxx * syy - sxy * sxy;
        if (Math.abs(det) < 1e-6D * Math.max(1D, sxx * syy)) {
            planeA = 0F; // a sliver seen edge-on: one nearness across it
            planeB = 0F;
            planeC = mw;
            return;
        }
        planeA = (float) ((sxw * syy - syw * sxy) / det);
        planeB = (float) ((syw * sxx - sxw * sxy) / det);
        planeC = mw - planeA * mx - planeB * my;
    }

    /**
     * Fills the polygon's pixels, even-odd: in the first pass keeping the
     * nearest nearness ({@code keep}), else drawing where it passes the test
     * ({@code tested}) or everywhere.
     */
    private void fillPolygon(int n, boolean tested, boolean keep, int rgb, int cover) {
        if (n < 3) {
            return;
        }
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            top = Math.min(top, py[k]);
            bottom = Math.max(bottom, py[k]);
        }
        int y0 = Math.max(clipY0 - offY, (int) Math.ceil(top - 0.5F));
        int y1 = Math.min(clipY1 - offY - 1, (int) Math.ceil(bottom - 0.5F) - 1);
        int alpha = Math.max(0, Math.min(255, cover));
        for (int y = y0; y <= y1; y++) {
            float sy = y + 0.5F;
            int m = 0;
            for (int k = 0, j = n - 1; k < n; j = k++) {
                float ya = py[j];
                float yb = py[k];
                if ((ya <= sy) != (yb <= sy)) {
                    crossings[m++] = px[j] + (sy - ya) * (px[k] - px[j]) / (yb - ya);
                }
            }
            if (m < 2) {
                continue;
            }
            if (m == 2) { // a convex polygon's two edges: no sort needed
                if (crossings[1] < crossings[0]) {
                    float swap = crossings[0];
                    crossings[0] = crossings[1];
                    crossings[1] = swap;
                }
            } else {
                Arrays.sort(crossings, 0, m);
            }
            int row = (y + offY) * width + offX;
            for (int c = 0; c + 1 < m; c += 2) {
                int x0 = Math.max(clipX0 - offX, (int) Math.ceil(crossings[c] - 0.5F));
                int x1 = Math.min(clipX1 - offX - 1, (int) Math.ceil(crossings[c + 1] - 0.5F) - 1);
                if (x0 > x1) {
                    continue;
                }
                float w = planeA * (x0 + 0.5F) + planeB * sy + planeC;
                for (int x = x0; x <= x1; x++, w += planeA) {
                    int at = row + x;
                    if (keep) {
                        if (w > nearest[at]) {
                            nearest[at] = w;
                        }
                    } else if (!tested || w >= nearest[at]) {
                        pixels[at] = alpha == 255 ? rgb : blend(pixels[at], rgb, alpha);
                    } else {
                        hidden++;
                    }
                }
            }
        }
    }

    /** A rectangle in the pane's pixels, with no depth: drawn everywhere. */
    private void rect(int x, int y, int w, int h, int rgb, int cover) {
        int x0 = Math.max(clipX0, x + offX);
        int y0 = Math.max(clipY0, y + offY);
        int x1 = Math.min(clipX1, x + offX + w);
        int y1 = Math.min(clipY1, y + offY + h);
        for (int yy = y0; yy < y1; yy++) {
            int row = yy * width;
            for (int xx = x0; xx < x1; xx++) {
                pixels[row + xx] = cover >= 255 ? rgb : blend(pixels[row + xx], rgb, cover);
            }
        }
    }

    /** A closed one-pixel outline through the polygon's corners, tested where it has depth. */
    private void outline(int n, boolean tested, int rgb) {
        for (int k = 0, j = n - 1; k < n; j = k++) {
            line(j, k, tested, rgb);
        }
    }

    private void line(int a, int b, boolean tested, int rgb) {
        int xa = (int) Math.floor(px[a]);
        int ya = (int) Math.floor(py[a]);
        int xb = (int) Math.floor(px[b]);
        int yb = (int) Math.floor(py[b]);
        int dx = Math.abs(xb - xa);
        int dy = Math.abs(yb - ya);
        int steps = Math.max(dx, dy);
        if (steps > 8 * (width + height)) {
            return; // a corner far off the picture: nothing of it lands near
        }
        for (int s = 0; s <= steps; s++) {
            float t = steps == 0 ? 0F : s / (float) steps;
            int x = Math.round(xa + (xb - xa) * t);
            int y = Math.round(ya + (yb - ya) * t);
            int sx = x + offX;
            int sy = y + offY;
            if (sx < clipX0 || sx >= clipX1 || sy < clipY0 || sy >= clipY1) {
                continue;
            }
            int at = sy * width + sx;
            float w = pw[a] + (pw[b] - pw[a]) * t;
            if (!tested || w >= nearest[at]) {
                pixels[at] = rgb;
            }
        }
    }

    private static int blend(int under, int over, int alpha) {
        int r = ((under >> 16 & 0xff) * (255 - alpha) + (over >> 16 & 0xff) * alpha) / 255;
        int g = ((under >> 8 & 0xff) * (255 - alpha) + (over >> 8 & 0xff) * alpha) / 255;
        int b = ((under & 0xff) * (255 - alpha) + (over & 0xff) * alpha) / 255;
        return r << 16 | g << 8 | b;
    }
}
