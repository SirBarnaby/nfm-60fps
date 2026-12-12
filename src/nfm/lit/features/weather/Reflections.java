package nfm.lit.features.weather;

import nfm.lit.features.Canvas;
import nfm.lit.features.CarFrame;
import nfm.lit.features.CarShape;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;

/**
 * The wet tarmac's shine (weather, "Rain reflects the lights on the
 * tarmac"): each car's lights leave a slight streak on the wet road towards
 * whoever looks, red from its tail seen from behind (a little stronger
 * while it brakes), pale from its headlights seen from ahead; only on the
 * road's tarmac, not on dirt, grass or ramps. The car's own body is not
 * mirrored (the owner, 2026-12-01: "slight reflection of head and
 * taillights on tarmac only"). On the ground, so the cars and everything
 * that stands cover it, and goes with its car in every frame between the
 * ticks, turning as the car turns ({@link Canvas#onGround}). Only a look.
 */
final class Reflections {

    /** Farther than this from the eye a car's reflection is not drawn. */
    static final float SEEN = 3400F;
    private static final int TAIL = 0xff2a1a;
    private static final int HEAD = 0xfff0c4;

    private int cars;
    private float[] x = new float[0];
    private float[] y = new float[0];
    private float[] z = new float[0];
    private float[] headX = new float[0];
    private float[] headZ = new float[0];
    private CarFrame[] frames = new CarFrame[0];
    private float[] halfWide = new float[0];
    private float[] front = new float[0];
    private float[] back = new float[0];
    private boolean[] braking = new boolean[0];
    private boolean[] shows = new boolean[0];

    private float eyeX;
    private float eyeZ;
    private final float[] cx = new float[4];
    private final float[] cy = new float[4];
    private final float[] cz = new float[4];
    private final float[] lx = new float[4];
    private final float[] ly = new float[4];
    private final float[] lz = new float[4];

    /** Drawn in the last frame: cars whose lights shine on the road, and streaks of light. */
    int drawnCars;
    int drawnLights;
    /** The last frame's streaks glowed (a car braking). */
    boolean glowed;

    /** A race starts in the rain: each car's size and its body's colour. */
    void start(RaceView r) {
        cars = r.cars;
        if (x.length < cars) {
            x = new float[cars];
            y = new float[cars];
            z = new float[cars];
            headX = new float[cars];
            headZ = new float[cars];
            frames = new CarFrame[cars];
            for (int c = 0; c < cars; c++) {
                frames[c] = new CarFrame();
            }
            halfWide = new float[cars];
            front = new float[cars];
            back = new float[cars];
            braking = new boolean[cars];
            shows = new boolean[cars];
        }
        for (int c = 0; c < cars; c++) {
            CarShape s = r.shape[c];
            boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
            halfWide[c] = sized ? (s.maxX - s.minX) / 2F : 40F;
            front[c] = sized ? s.maxZ : 80F;
            back[c] = sized ? s.minZ : -80F;
            shows[c] = false;
        }
    }

    /** One tick: where each car is, and whether it brakes. */
    void tick(RaceView r) {
        if (r.cars != cars) {
            start(r);
        }
        for (int c = 0; c < cars; c++) {
            float sum = 0F;
            int n = 0;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                int at = c * RaceView.WHEELS + w;
                if (r.contact[at] && !r.onRamp[at] && r.surface[at] == 0) { // tarmac: the road, not loose or bumpy
                    sum += r.wheelY[at];
                    n++;
                }
            }
            shows[c] = n >= 2 && !r.wasted[c];
            if (!shows[c]) {
                continue;
            }
            double yaw = Math.toRadians(r.xz[c]);
            x[c] = r.x[c];
            y[c] = sum / n;
            z[c] = r.z[c];
            headX[c] = (float) -Math.sin(yaw);
            headZ[c] = (float) Math.cos(yaw);
            frames[c].of(r, c);
            braking[c] = (r.down[c] || r.handbrake[c]) && r.groundSpeed(c) > 3F;
        }
    }

    /** Queues the reflections as one ground item, if any car is near enough. */
    void queue(DrawQueue queue, int item) {
        eyeX = queue.eyeX();
        eyeZ = queue.eyeZ();
        drawnCars = 0;
        drawnLights = 0;
        glowed = false;
        for (int c = 0; c < cars; c++) {
            if (shows[c] && near(c)) {
                queue.ground(item);
                return;
            }
        }
    }

    private boolean near(int c) {
        float dx = x[c] - eyeX;
        float dz = z[c] - eyeZ;
        return dx * dx + dz * dz < SEEN * SEEN;
    }

    void draw(Canvas canvas) {
        for (int c = 0; c < cars; c++) {
            if (shows[c] && near(c)) {
                car(canvas, c);
            }
        }
        canvas.glow(0F);
        canvas.dither(1F);
    }

    private void car(Canvas canvas, int c) {
        // towards the eye, level, and across that
        float ex = eyeX - x[c];
        float ez = eyeZ - z[c];
        float e = (float) Math.sqrt(ex * ex + ez * ez);
        if (e < 60F) {
            return;
        }
        ex /= e;
        ez /= e;
        float ax = ez;
        float az = -ex;
        float yy = y[c] - 0.6F;
        float fade = 1F - e / SEEN;
        // its lights: the tail's from behind, the headlights' from ahead
        float facing = ex * headX[c] + ez * headZ[c];
        if (Math.abs(facing) < 0.2F) {
            return;
        }
        drawnCars++;
        boolean tail = facing < 0F;
        float lz = tail ? back[c] : front[c];
        float length = tail ? braking[c] ? 160F : 105F : 150F; // a glint, not a trail (a review found 150 read as brake trails)
        boolean glows = tail && braking[c];
        canvas.color(canvas.fog(tail ? TAIL : HEAD, x[c], yy, z[c]));
        canvas.glow(glows ? 0.45F : tail ? 0.12F : 0.2F);
        float cover = (glows ? 0.28F : 0.15F) * fade;
        glowed |= glows;
        float mid = length * 0.45F;
        for (int side = -1; side <= 1; side += 2) {
            float lx = side * halfWide[c] * 0.66F;
            float wx = lx * headZ[c] + lz * headX[c];
            float wz = lx * -headX[c] + lz * headZ[c];
            float along = wx * ex + wz * ez;
            float across = wx * ax + wz * az;
            float wide = halfWide[c] * 0.2F;
            // brightest by the light, then thinner and fainter towards the eye, so the glint fades out
            canvas.dither(cover);
            streak(canvas, c, ex, ez, ax, az, along - 6F, along + mid, across, wide, wide * 0.7F, yy);
            canvas.dither(cover * 0.45F);
            streak(canvas, c, ex, ez, ax, az, along + mid, along + length, across, wide * 0.7F, wide * 0.3F, yy);
            drawnLights++;
        }
    }

    /** One stretch of a light's glint, from {@code near} to {@code far} along the line to the eye, narrowing. */
    private void streak(Canvas canvas, int c, float ex, float ez, float ax, float az, float near, float far, float across,
            float nearWide, float farWide, float yy) {
        corner(0, c, ex, ez, ax, az, near, across - nearWide, yy);
        corner(1, c, ex, ez, ax, az, near, across + nearWide, yy);
        corner(2, c, ex, ez, ax, az, far, across + farWide, yy);
        corner(3, c, ex, ez, ax, az, far, across - farWide, yy);
        frames[c].toCar(cx, cy, cz, 4, lx, ly, lz);
        canvas.onGround(c, lx, ly, lz, cy, 4);
    }

    private void corner(int k, int c, float ex, float ez, float ax, float az, float along, float across, float yy) {
        cx[k] = x[c] + ex * along + ax * across;
        cy[k] = yy;
        cz[k] = z[c] + ez * along + az * across;
    }
}
