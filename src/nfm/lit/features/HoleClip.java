package nfm.lit.features;

/**
 * Draws what lies in a hole in the flat ground as an eye sees it (the
 * owner, 2026-12-10: "you can see inside of crater rendering from user
 * perspective"): the game draws in painter's order, so whatever lies below
 * the ground would show through the ground in front of it. Every polygon
 * given here is split at the ground's height; the part above it is drawn
 * as it is, and the part below is cut to the openings in the ground (the
 * craters' mouths) as the eye sees them through it: its corners are carried
 * along their rays from the eye up to the ground's plane, the polygon is
 * clipped there to each opening (each a fan of triangles from its middle,
 * Sutherland-Hodgman), and the clipped corners go back along their rays
 * onto the polygon's own plane. A map from one plane to another through the
 * eye keeps straight lines straight, so the cut is exact. On the card the
 * ground's own polygons near a crater are marks (they hide nothing below
 * them), so this is all that keeps the inside from showing through.
 * <p>
 * The pieces are drawn in layers: what is below the ground, the far first;
 * then what lies in the hole (water, snow); then what stands above the
 * ground, the far first: the lip and what stands on it always stand before
 * the inside they hide.
 */
final class HoleClip {

    /** The layers, drawn in this order. */
    static final int BELOW = 0;
    static final int IN_HOLE = 1;
    static final int ON_HOLE = 2;
    static final int ABOVE = 3;

    private static final int MAX = 1600;
    private static final int CORNERS = Canvas.MAX_CORNERS;
    private static final int OPENINGS = 6;
    private static final int OPENING_CORNERS = 24;

    private final float[] px = new float[MAX * CORNERS];
    private final float[] py = new float[MAX * CORNERS];
    private final float[] pz = new float[MAX * CORNERS];
    private final int[] corners = new int[MAX];
    private final int[] rgb = new int[MAX];
    private final float[] cover = new float[MAX];
    private final int[] layer = new int[MAX];
    private final float[] far = new float[MAX];
    private final int[] order = new int[MAX];
    private int count;

    private final float[] openX = new float[OPENINGS * OPENING_CORNERS];
    private final float[] openZ = new float[OPENINGS * OPENING_CORNERS];
    private final float[] openMidX = new float[OPENINGS];
    private final float[] openMidZ = new float[OPENINGS];
    private final int[] openCorners = new int[OPENINGS];
    private int openings;

    private float ex;
    private float ey;
    private float ez;
    private float ground;
    /** Whether the parts below the ground are cut to the openings: the eye is above the ground and an opening was given. */
    private boolean cutting;

    /** For the checks: polygons given below the ground, and pieces of them drawn. */
    int below;
    int pieces;
    /** For the checks: parts below the ground the eye cannot see at all through the openings. */
    int hidden;

    /** Begins a hole seen from {@code (x, y, z)} in the ground at height {@code groundY} (y grows downwards). */
    void begin(float x, float y, float z, float groundY) {
        ex = x;
        ey = y;
        ez = z;
        ground = groundY;
        count = 0;
        openings = 0;
        below = 0;
        pieces = 0;
        hidden = 0;
    }

    /** An opening in the ground: a polygon round {@code (midX, midZ)}, its corners counter-clockwise (x towards z), star-shaped from its middle. */
    void opening(float midX, float midZ, float[] x, float[] z, int n) {
        if (openings >= OPENINGS) {
            return;
        }
        n = Math.min(n, OPENING_CORNERS);
        int at = openings * OPENING_CORNERS;
        System.arraycopy(x, 0, openX, at, n);
        System.arraycopy(z, 0, openZ, at, n);
        openMidX[openings] = midX;
        openMidZ[openings] = midZ;
        openCorners[openings] = n;
        openings++;
    }

    /**
     * A polygon: the part above the ground goes in {@code where} (or
     * {@link #ABOVE} for {@link #BELOW}), the part below it in
     * {@code where} (or {@link #BELOW} for {@link #ABOVE}), cut to the
     * openings; {@code color} as drawn (in the stage's light and fog),
     * covering {@code coverage} of each pixel.
     */
    void add(float[] x, float[] y, float[] z, int n, int color, float coverage, int where) {
        cutting = ey < ground - 1F && openings > 0;
        // above the ground (y at most the ground's)
        int m = split(x, y, z, n, true);
        if (m >= 3) {
            put(sx, sy, sz, m, color, coverage, where == BELOW ? ABOVE : where);
        }
        m = split(x, y, z, n, false);
        if (m < 3) {
            return;
        }
        below++;
        int to = where == ABOVE ? BELOW : where;
        if (!cutting) {
            put(sx, sy, sz, m, color, coverage, to);
            return;
        }
        // the polygon's plane (Newell's normal, of the whole polygon: a thin piece's would be poor) and a point on it
        float nx = 0F;
        float ny = 0F;
        float nz = 0F;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            nx += (y[i] - y[j]) * (z[i] + z[j]);
            ny += (z[i] - z[j]) * (x[i] + x[j]);
            nz += (x[i] - x[j]) * (y[i] + y[j]);
        }
        float ox = x[0];
        float oy = y[0];
        float oz = z[0];
        // carried up to the ground's plane along the rays from the eye
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (int i = 0; i < m; i++) {
            float t = (ground - ey) / Math.max(1e-3F, sy[i] - ey);
            qx[i] = ex + t * (sx[i] - ex);
            qz[i] = ez + t * (sz[i] - ez);
            minX = Math.min(minX, qx[i]);
            maxX = Math.max(maxX, qx[i]);
            minZ = Math.min(minZ, qz[i]);
            maxZ = Math.max(maxZ, qz[i]);
        }
        int before = pieces;
        for (int o = 0; o < openings; o++) {
            int at = o * OPENING_CORNERS;
            int on = openCorners[o];
            float mx = openMidX[o];
            float mz = openMidZ[o];
            for (int k = 0; k < on; k++) {
                int k1 = (k + 1) % on;
                float ax = openX[at + k];
                float az = openZ[at + k];
                float bx = openX[at + k1];
                float bz = openZ[at + k1];
                if (Math.max(mx, Math.max(ax, bx)) < minX || Math.min(mx, Math.min(ax, bx)) > maxX
                        || Math.max(mz, Math.max(az, bz)) < minZ || Math.min(mz, Math.min(az, bz)) > maxZ) {
                    continue;
                }
                int c = m;
                System.arraycopy(qx, 0, cx, 0, c);
                System.arraycopy(qz, 0, cz, 0, c);
                c = clip(c, mx, mz, ax, az);
                c = clip(c, ax, az, bx, bz);
                c = clip(c, bx, bz, mx, mz);
                if (c < 3) {
                    continue;
                }
                // back along the rays onto the polygon's plane
                boolean ok = true;
                for (int i = 0; i < c; i++) {
                    float dx = cx[i] - ex;
                    float dy = ground - ey;
                    float dz = cz[i] - ez;
                    float d = nx * dx + ny * dy + nz * dz;
                    if (Math.abs(d) < 1e-6F) {
                        ok = false;
                        break;
                    }
                    float s = (nx * (ox - ex) + ny * (oy - ey) + nz * (oz - ez)) / d;
                    bxs[i] = ex + s * dx;
                    bys[i] = ey + s * dy;
                    bzs[i] = ez + s * dz;
                }
                if (ok) {
                    put(bxs, bys, bzs, c, color, coverage, to);
                    pieces++;
                }
            }
        }
        hidden += pieces == before ? 1 : 0;
    }

    /** Draws every piece given since {@link #begin}: by layer, and in each the farthest first. */
    void draw(Canvas canvas) {
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        // an insertion sort: a few hundred, nearly in order
        for (int a = 1; a < count; a++) {
            int p = order[a];
            int b = a - 1;
            while (b >= 0 && before(p, order[b])) {
                order[b + 1] = order[b];
                b--;
            }
            order[b + 1] = p;
        }
        float coverage = -1F;
        for (int i = 0; i < count; i++) {
            int p = order[i];
            if (cover[p] != coverage) {
                coverage = cover[p];
                canvas.dither(coverage);
            }
            canvas.color(rgb[p]);
            int at = p * CORNERS;
            int n = corners[p];
            System.arraycopy(px, at, wx, 0, n);
            System.arraycopy(py, at, wy, 0, n);
            System.arraycopy(pz, at, wz, 0, n);
            canvas.world(wx, wy, wz, n);
        }
        canvas.dither(1F);
    }

    /** True if piece {@code a} is drawn before piece {@code b}. */
    private boolean before(int a, int b) {
        return layer[a] != layer[b] ? layer[a] < layer[b] : far[a] > far[b];
    }

    private void put(float[] x, float[] y, float[] z, int n, int color, float coverage, int where) {
        if (count >= MAX || n < 3) {
            return;
        }
        int at = count * CORNERS;
        float mx = 0F;
        float my = 0F;
        float mz = 0F;
        int m = 0;
        for (int i = 0; i < n && m < CORNERS; i++) {
            if (m > 0 && same(x[i], y[i], z[i], px[at + m - 1], py[at + m - 1], pz[at + m - 1])) {
                continue; // a corner a cut left twice
            }
            px[at + m] = x[i];
            py[at + m] = y[i];
            pz[at + m] = z[i];
            mx += x[i];
            my += y[i];
            mz += z[i];
            m++;
        }
        if (m > 1 && same(px[at], py[at], pz[at], px[at + m - 1], py[at + m - 1], pz[at + m - 1])) {
            m--;
            mx -= px[at + m];
            my -= py[at + m];
            mz -= pz[at + m];
        }
        if (m < 3) {
            return;
        }
        n = m;
        mx = mx / n - ex;
        my = my / n - ey;
        mz = mz / n - ez;
        corners[count] = n;
        rgb[count] = color;
        cover[count] = coverage;
        layer[count] = where;
        far[count] = mx * mx + my * my + mz * mz;
        count++;
    }

    private static boolean same(float ax, float ay, float az, float bx, float by, float bz) {
        return Math.abs(ax - bx) < 1e-3F && Math.abs(ay - by) < 1e-3F && Math.abs(az - bz) < 1e-3F;
    }

    private final float[] sx = new float[CORNERS * 2];
    private final float[] sy = new float[CORNERS * 2];
    private final float[] sz = new float[CORNERS * 2];
    private final float[] qx = new float[CORNERS * 2];
    private final float[] qz = new float[CORNERS * 2];
    private final float[] cx = new float[CORNERS * 2];
    private final float[] cz = new float[CORNERS * 2];
    private final float[] tx = new float[CORNERS * 2];
    private final float[] tz = new float[CORNERS * 2];
    private final float[] bxs = new float[CORNERS * 2];
    private final float[] bys = new float[CORNERS * 2];
    private final float[] bzs = new float[CORNERS * 2];
    private final float[] wx = new float[CORNERS];
    private final float[] wy = new float[CORNERS];
    private final float[] wz = new float[CORNERS];

    /** Corners this near the ground's height are taken as on it, so a corner on a crater's mouth leaves no sliver. */
    private static final float ON_GROUND = 0.01F;

    /**
     * The part of polygon {@code x, y, z} above the ground ({@code above})
     * or below it, into {@link #sx}; its corners. A part that only touches
     * the ground has none.
     */
    private int split(float[] x, float[] y, float[] z, int n, boolean above) {
        int m = 0;
        boolean off = false;
        for (int i = 0; i < n && m < sx.length - 1; i++) {
            int j = (i + 1) % n;
            float di = side(y[i], above);
            float dj = side(y[j], above);
            off |= di > 0F;
            if (di >= 0F) {
                sx[m] = x[i];
                sy[m] = di == 0F ? ground : y[i];
                sz[m++] = z[i];
            }
            if (di > 0F && dj < 0F || di < 0F && dj > 0F) {
                float t = (y[i] - ground) / (y[i] - y[j]);
                sx[m] = x[i] + t * (x[j] - x[i]);
                sy[m] = ground;
                sz[m++] = z[i] + t * (z[j] - z[i]);
            }
        }
        return off ? m : 0;
    }

    /** How far {@code y} is on the side asked for of the ground: above 0 on it, 0 on the ground itself, below 0 on the other side. */
    private float side(float y, boolean above) {
        float d = above ? ground - y : y - ground;
        return Math.abs(d) < ON_GROUND ? 0F : d;
    }

    /** {@link #cx}/{@link #cz} ({@code n} corners) cut to the left of the line from a to b (x towards z); its corners. */
    private int clip(int n, float ax, float az, float bx, float bz) {
        if (n < 3) {
            return 0;
        }
        float lx = bx - ax;
        float lz = bz - az;
        int m = 0;
        for (int i = 0; i < n && m < tx.length - 1; i++) {
            int j = (i + 1) % n;
            float di = lx * (cz[i] - az) - lz * (cx[i] - ax);
            float dj = lx * (cz[j] - az) - lz * (cx[j] - ax);
            if (di >= 0F) {
                tx[m] = cx[i];
                tz[m++] = cz[i];
            }
            if (di > 0F && dj < 0F || di < 0F && dj > 0F) {
                float t = di / (di - dj);
                tx[m] = cx[i] + t * (cx[j] - cx[i]);
                tz[m++] = cz[i] + t * (cz[j] - cz[i]);
            }
        }
        System.arraycopy(tx, 0, cx, 0, m);
        System.arraycopy(tz, 0, cz, 0, m);
        return m;
    }
}
