package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import nfm.lit.features.Canvas;
import nfm.lit.features.CarShape;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;

/**
 * Where the rain catches the light (weather, "Rain shows where light
 * catches it"; the owner's pick of 2026-12-02, "Lit rain and splashes"):
 * <ul>
 * <li>each car's lamps, worked out from its own model (the polygons it
 * marks as front and rear lights): a drop falling through a headlight's
 * beam glitters warm white, one by a tail light glows red, brighter while
 * the car brakes ({@link #glitter});
 * <li>tiny splash crowns bouncing off each car's roof, bonnet and boot, the
 * faces of its body that look up ({@link #drawCar}).
 * </ul>
 * Only a look: it reads the race's copy and draws.
 */
final class RainLight {

    /** How far a headlight's beam reaches, units, and how wide it opens: its half width over its length. */
    static final float BEAM_LONG = 900F;
    static final float BEAM_OPENS = 0.38F;
    /** How far round a tail light the rain glows red, and while the car brakes. */
    static final float TAIL_GLOW = 140F;
    static final float BRAKE_GLOW = 230F;
    /** Cars farther than this from the eye light no rain and splash on no roof. */
    static final float SEEN = 2200F;
    /** Splash sites on each car's upward faces. */
    static final int SITES = 20;
    static final int HEAD_RGB = 0xfff2d2;
    static final int TAIL_RGB = 0xff3a24;
    /** How many lamps a car has: two head and two tail lights. */
    private static final int LAMPS = 4;

    private int cars;
    /* each car's lamps in its own frame (x, y, z), heads first, then tails */
    private float[] lampLocal = new float[0];
    /* each car's splash sites in its own frame */
    private float[] siteLocal = new float[0];
    /* after the tick: each lamp in the world, and the way the car's nose points */
    private float[] lamp = new float[0];
    private float[] nose = new float[0];
    private float[] site = new float[0];
    private float[] carVX = new float[0];
    private float[] carVY = new float[0];
    private float[] carVZ = new float[0];
    private boolean[] lit = new boolean[0];
    private boolean[] braking = new boolean[0];
    private int tick;

    /* the cars near enough to light the frame being drawn */
    private int[] near = new int[0];
    private int nearCount;
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];
    private final float[] mx = new float[3];
    private final float[] my = new float[3];
    private final float[] mz = new float[3];

    /** The colour {@link #glitter} found: a headlight's or a tail light's. */
    int glitterRgb;
    /** For the checks: crowns drawn on cars in the last frame. */
    int crowns;

    /** A race starts in the rain: each car's lamps and the faces of its body the rain bounces off. */
    void start(RaceView r) {
        cars = r.cars;
        if (lit.length < cars) {
            lampLocal = new float[cars * LAMPS * 3];
            siteLocal = new float[cars * SITES * 3];
            lamp = new float[cars * LAMPS * 3];
            nose = new float[cars * 3];
            site = new float[cars * SITES * 3];
            carVX = new float[cars];
            carVY = new float[cars];
            carVZ = new float[cars];
            lit = new boolean[cars];
            braking = new boolean[cars];
            near = new int[cars];
        }
        for (int c = 0; c < cars; c++) {
            lamps(r.shape[c], r.radius[c], c);
            sites(r.shape[c], r.radius[c], c);
            lit[c] = false;
        }
        tick = r.tick;
    }

    /** Car {@code c}'s four lamps: the middles of its model's left and right front and rear lights, or where they would be. */
    private void lamps(CarShape s, float radius, int c) {
        boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
        float half = sized ? (s.maxX - s.minX) / 2F : radius * 0.45F;
        float midY = sized ? (s.minY + s.maxY) / 2F : -10F;
        for (int k = 0; k < LAMPS; k++) {
            boolean head = k < 2;
            float side = k % 2 == 0 ? -1F : 1F;
            float sx = 0F;
            float sy = 0F;
            float sz = 0F;
            float n = 0F;
            if (sized) {
                for (int i = 0; i < s.planes; i++) {
                    if (s.light[i] != (head ? 1 : 2)) {
                        continue;
                    }
                    s.middle(i, p);
                    if ((p[0] < 0F) == (side < 0F)) {
                        sx += p[0];
                        sy += p[1];
                        sz += p[2];
                        n++;
                    }
                }
            }
            int at = (c * LAMPS + k) * 3;
            if (n > 0F) {
                lampLocal[at] = sx / n;
                lampLocal[at + 1] = sy / n;
                lampLocal[at + 2] = sz / n;
            } else {
                lampLocal[at] = side * half * 0.66F;
                lampLocal[at + 1] = midY;
                lampLocal[at + 2] = sized ? head ? s.maxZ : s.minZ : head ? radius : -radius;
            }
        }
    }

    /**
     * Car {@code c}'s splash sites: points on the faces of its body that
     * look up (roof, bonnet, boot), chosen the same way every race, more on
     * the bigger faces.
     */
    private void sites(CarShape s, float radius, int c) {
        float total = 0F;
        int faces = s == null ? 0 : s.planes;
        float[] area = new float[faces];
        float cxm = s == null ? 0F : (s.minX + s.maxX) / 2F;
        float cym = s == null ? 0F : (s.minY + s.maxY) / 2F;
        float czm = s == null ? 0F : (s.minZ + s.maxZ) / 2F;
        for (int i = 0; i < faces; i++) {
            if (s.wheel[i] >= 0) {
                continue;
            }
            float a = s.normal(i, q);
            s.middle(i, p);
            if (q[0] * (p[0] - cxm) + q[1] * (p[1] - cym) + q[2] * (p[2] - czm) < 0F) {
                q[1] = -q[1];
            }
            // the model's y grows downwards: a face that looks up has its outward normal's y well below 0
            if (q[1] < -0.6F && a > 1F) {
                area[i] = a;
                total += a;
            }
        }
        for (int k = 0; k < SITES; k++) {
            int at = (c * SITES + k) * 3;
            if (total <= 0F) {
                siteLocal[at] = (Fall.hash(c, k, 31) - 0.5F) * radius * 0.6F;
                siteLocal[at + 1] = -radius * 0.25F;
                siteLocal[at + 2] = (Fall.hash(c, k, 32) - 0.5F) * radius * 1.4F;
                continue;
            }
            float pick = Fall.hash(c, k, 33) * total;
            int face = 0;
            for (int i = 0; i < faces; i++) {
                if (area[i] > 0F) {
                    face = i;
                    pick -= area[i];
                    if (pick <= 0F) {
                        break;
                    }
                }
            }
            // somewhere inside the face: its middle pulled a random way towards one of its corners
            s.middle(face, p);
            int corner = s.first[face] + (int) (Fall.hash(c, k, 34) * s.count[face]) % Math.max(1, s.count[face]);
            float toward = 0.15F + 0.6F * Fall.hash(c, k, 35);
            siteLocal[at] = p[0] + (s.x[corner] - p[0]) * toward;
            siteLocal[at + 1] = p[1] + (s.y[corner] - p[1]) * toward - 0.5F;
            siteLocal[at + 2] = p[2] + (s.z[corner] - p[2]) * toward;
        }
    }

    /** One tick: where each car's lamps and splash sites are now, and whether it brakes. */
    void tick(RaceView r) {
        if (r.cars != cars) {
            start(r);
        }
        tick = r.tick;
        for (int c = 0; c < cars; c++) {
            lit[c] = !r.wasted[c];
            if (!lit[c]) {
                continue;
            }
            braking[c] = (r.down[c] || r.handbrake[c]) && r.groundSpeed(c) > 3F;
            carVX[c] = r.vx[c];
            carVY[c] = r.vy[c];
            carVZ[c] = r.vz[c];
            r.toWorld(c, 0F, 0F, 0F, q);
            r.toWorld(c, 0F, 0F, 100F, p);
            nose[c * 3] = (p[0] - q[0]) / 100F;
            nose[c * 3 + 1] = (p[1] - q[1]) / 100F;
            nose[c * 3 + 2] = (p[2] - q[2]) / 100F;
            for (int k = 0; k < LAMPS; k++) {
                int at = (c * LAMPS + k) * 3;
                r.toWorld(c, lampLocal[at], lampLocal[at + 1], lampLocal[at + 2], p);
                lamp[at] = p[0];
                lamp[at + 1] = p[1];
                lamp[at + 2] = p[2];
            }
            for (int k = 0; k < SITES; k++) {
                int at = (c * SITES + k) * 3;
                r.toWorld(c, siteLocal[at], siteLocal[at + 1], siteLocal[at + 2], p);
                site[at] = p[0];
                site[at + 1] = p[1];
                site[at + 2] = p[2];
            }
        }
    }

    /** The frame to be drawn looks from {@code (x, y, z)}: the cars near enough to light its rain. */
    void frame(float x, float y, float z) {
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        nearCount = 0;
        for (int c = 0; c < cars; c++) {
            if (lit[c] && close(c, SEEN + BEAM_LONG)) {
                near[nearCount++] = c;
            }
        }
    }

    private boolean close(int c, float far) {
        float dx = lamp[c * LAMPS * 3] - eyeX;
        float dz = lamp[c * LAMPS * 3 + 2] - eyeZ;
        return dx * dx + dz * dz < far * far;
    }

    /**
     * How brightly a drop at {@code (x, y, z)} catches a car's light, 0
     * (not at all) to 1, and the light's colour into {@link #glitterRgb}:
     * the strongest of the headlight beams it falls through and the tail
     * lights it falls by.
     */
    float glitter(float x, float y, float z) {
        float best = 0F;
        int rgb = HEAD_RGB;
        for (int n = 0; n < nearCount; n++) {
            int c = near[n];
            float nx = nose[c * 3];
            float ny = nose[c * 3 + 1];
            float nz = nose[c * 3 + 2];
            for (int k = 0; k < LAMPS; k++) {
                int at = (c * LAMPS + k) * 3;
                float dx = x - lamp[at];
                float dy = y - lamp[at + 1];
                float dz = z - lamp[at + 2];
                float level;
                if (k < 2) {
                    float along = dx * nx + dy * ny + dz * nz;
                    if (along <= 0F || along >= BEAM_LONG) {
                        continue;
                    }
                    float across2 = dx * dx + dy * dy + dz * dz - along * along;
                    float wide = 12F + along * BEAM_OPENS;
                    if (across2 >= wide * wide) {
                        continue;
                    }
                    float across = (float) Math.sqrt(Math.max(0F, across2)) / wide;
                    // brightest on the beam's line and near the lamp, gone at its edge and its end
                    level = (1F - along / BEAM_LONG) * (1F - across * across);
                } else {
                    float reach = braking[c] ? BRAKE_GLOW : TAIL_GLOW;
                    float d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 >= reach * reach) {
                        continue;
                    }
                    float d = 1F - (float) Math.sqrt(d2) / reach;
                    level = d * d * (braking[c] ? 0.95F : 0.6F);
                }
                if (level > best) {
                    best = level;
                    rgb = k < 2 ? HEAD_RGB : TAIL_RGB;
                }
            }
        }
        glitterRgb = rgb;
        return best;
    }

    /** Queues the crowns on each car near the eye, drawn over the car. */
    void queue(DrawQueue queue, int base) {
        queue.look(look);
        frame(queue.eyeX(), queue.eyeY(), queue.eyeZ());
        crowns = 0;
        for (int n = 0; n < nearCount; n++) {
            int c = near[n];
            float ahead = (lamp[c * LAMPS * 3] - eyeX) * look[0] + (lamp[c * LAMPS * 3 + 1] - eyeY) * look[1]
                    + (lamp[c * LAMPS * 3 + 2] - eyeZ) * look[2];
            if (close(c, SEEN) && ahead > Fall.NEAR + 60F) { // behind or at the eye a car's crowns are not seen
                queue.after(c, base + c);
            }
        }
    }

    /**
     * Draws the crowns bouncing off car {@code c} this tick: at each site
     * whose turn it is, a little spike of water standing up and falling
     * back as it spreads, with a fleck to each side.
     */
    void drawCar(Canvas canvas, int c, int skyRgb) {
        if (c < 0 || c >= cars || !lit[c]) {
            return;
        }
        float dx = lamp[c * LAMPS * 3] - eyeX;
        float dz = lamp[c * LAMPS * 3 + 2] - eyeZ;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        // farther off a crown is drawn larger, or it would be less than a pixel
        float scale = 1F + d / 600F;
        canvas.color(Rgb.mix(skyRgb, 0xffffff, 0.88F));
        canvas.dither(0.9F * (1F - 0.7F * d / SEEN));
        for (int k = 0; k < SITES; k++) {
            int period = 2 + (k * 5 + c) % 4;
            if ((tick + k * 3 + c) % period != 0) {
                continue;
            }
            int at = (c * SITES + k) * 3;
            float x = site[at];
            float y = site[at + 1];
            float z = site[at + 2];
            float w = 1.2F * scale;
            float h = (5F + 4F * Fall.hash(k, tick, c)) * scale;
            cx[0] = x - look[3] * w;
            cy[0] = y;
            cz[0] = z - look[5] * w;
            cx[1] = x + look[3] * w;
            cy[1] = y;
            cz[1] = z + look[5] * w;
            cx[2] = x;
            cy[2] = y - h;
            cz[2] = z;
            mx[0] = mx[1] = mx[2] = carVX[c];
            mz[0] = mz[1] = mz[2] = carVZ[c];
            my[0] = my[1] = carVY[c];
            my[2] = carVY[c] + h * 0.9F;
            canvas.moving(cx, cy, cz, mx, my, mz, 3);
            // a fleck thrown out to each side
            for (int side = -1; side <= 1; side += 2) {
                float fx = x + look[3] * side * w * 3F;
                float fz = z + look[5] * side * w * 3F;
                float f = 1F * scale;
                cx[0] = fx - look[3] * f;
                cy[0] = y - h * 0.4F;
                cz[0] = fz - look[5] * f;
                cx[1] = fx + look[3] * f;
                cy[1] = y - h * 0.4F;
                cz[1] = fz + look[5] * f;
                cx[2] = fx;
                cy[2] = y - h * 0.4F - f * 1.6F;
                cz[2] = fz;
                mx[0] = mx[1] = mx[2] = carVX[c] + look[3] * side * w * 2F;
                mz[0] = mz[1] = mz[2] = carVZ[c] + look[5] * side * w * 2F;
                my[0] = my[1] = my[2] = carVY[c] + h * 0.5F;
                canvas.moving(cx, cy, cz, mx, my, mz, 3);
            }
            crowns++;
        }
        canvas.dither(1F);
    }
}
