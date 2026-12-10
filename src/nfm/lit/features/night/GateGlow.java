package nfm.lit.features.night;

import nfm.lit.features.Canvas;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * At night the next checkpoint glows (one of the four further enhancements
 * of 2026-12-10): while the lamps are lit, the gate each player is to pass
 * next has its posts and the ground across it glowing, warm and bright, so
 * it is found in the dark; the other gates only faintly. Each pane shows its
 * own player's next gate. Nothing by day.
 */
final class GateGlow {

    /** The glow's colour, in its own light. */
    static final int RGB = 0xffd88a;
    /** How much the next gate's glow covers, and the others'. */
    static final float NEXT = 0.7F;
    static final float OTHER = 0.1F;
    /** How far the ground glows along the road either way of the gate, and how wide a post's glow is. */
    private static final float BAND = 70F;
    private static final float POST = 26F;
    /** Gates farther than this from the eye are not drawn. */
    static final float SEEN = 16000F;

    private boolean lampsOn;
    private int gates;
    private float[] x = new float[0];
    private float[] y = new float[0];
    private float[] z = new float[0];
    private boolean[] acrossX = new boolean[0];
    private float[] half = new float[0];
    private float[] tall = new float[0];
    private int[] next = new int[0];
    private int player;
    private float eyeX;
    private float eyeZ;
    private final float[] px = new float[4];
    private final float[] py = new float[4];
    private final float[] pz = new float[4];
    /** For the checks: the gates drawn in the last frame, and the coverage the brightest was drawn with and which it was. */
    int drawn;
    float brightest;
    int brightestGate = -1;

    /** A race starts: the stage's gates. */
    void start(RaceView r) {
        gates = r.gates;
        x = java.util.Arrays.copyOf(r.gateX, gates);
        y = java.util.Arrays.copyOf(r.gateY, gates);
        z = java.util.Arrays.copyOf(r.gateZ, gates);
        acrossX = java.util.Arrays.copyOf(r.gateAcrossX, gates);
        half = java.util.Arrays.copyOf(r.gateHalf, gates);
        tall = java.util.Arrays.copyOf(r.gateTall, gates);
        next = new int[r.cars];
        java.util.Arrays.fill(next, -1);
        lampsOn = false;
    }

    /** A tick: whether the lamps are lit, and each player's next gate. */
    void tick(RaceView r) {
        if (next.length != r.cars || gates != r.gates) {
            start(r);
        }
        lampsOn = r.lightsOn;
        System.arraycopy(r.nextGate, 0, next, 0, Math.min(next.length, r.nextGate.length));
    }

    void end() {
        lampsOn = false;
    }

    /** Queues each gate near enough the eye, as item {@code base + gate}. */
    void queue(DrawQueue queue, int base) {
        drawn = 0;
        brightest = 0F;
        brightestGate = -1;
        if (!lampsOn) {
            return;
        }
        player = queue.player();
        eyeX = queue.eyeX();
        eyeZ = queue.eyeZ();
        for (int g = 0; g < gates; g++) {
            float dx = x[g] - eyeX;
            float dz = z[g] - eyeZ;
            if (dx * dx + dz * dz <= SEEN * SEEN) {
                queue.at(x[g], y[g], z[g], base + g);
            }
        }
    }

    /** Gate {@code g}'s glow: the ground across it, and its two posts. */
    void draw(Canvas canvas, int g) {
        boolean isNext = player >= 0 && player < next.length && next[player] == g;
        float cover = isNext ? NEXT : OTHER;
        // along the gate (ax, az) and along the road through it (rx, rz)
        float ax = acrossX[g] ? 1F : 0F;
        float az = acrossX[g] ? 0F : 1F;
        float rx = az;
        float rz = ax;
        float h = half[g];
        float ground = y[g] - 1F;
        canvas.mark(true);
        canvas.color(canvas.shown(RGB, x[g], ground, z[g]));
        canvas.dither(cover * 0.6F);
        canvas.glow(isNext ? 0.6F : 0F);
        for (int k = 0; k < 4; k++) {
            float a = k == 0 || k == 3 ? -h : h;
            float b = k < 2 ? -BAND : BAND;
            px[k] = x[g] + ax * a + rx * b;
            pz[k] = z[g] + az * a + rz * b;
            // on the gate's own foot, or on the snow's bed where that lies higher
            py[k] = Math.min(ground, Weather.surface(px[k], pz[k]) - 1F);
        }
        canvas.world(px, py, pz, 4);
        // the posts: tall strips at the gate's two ends, turned to the eye
        canvas.glow(isNext ? 1F : 0F);
        float up = tall[g];
        // the posts stand just inside the gate's ends
        float post = Math.max(0F, h - POST);
        // the next gate's posts in a soft halo three times as wide, then each post's bright core
        for (int pass = isNext ? 0 : 1; pass < 2; pass++) {
            float wide = pass == 0 ? 3F * POST : POST;
            canvas.dither(pass == 0 ? cover * 0.3F : cover);
            for (int side = -1; side <= 1; side += 2) {
                post(canvas, x[g] + ax * post * side, z[g] + az * post * side, ground, up, wide);
            }
        }
        canvas.glow(0F);
        canvas.mark(false);
        drawn++;
        if (cover > brightest) {
            brightest = cover;
            brightestGate = g;
        }
    }

    /** A post's glow at {@code (cx, cz)}: a strip {@code wide} either way, from the ground {@code up} high, turned to the eye. */
    private void post(Canvas canvas, float cx, float cz, float ground, float up, float wide) {
        float ex = cx - eyeX;
        float ez = cz - eyeZ;
        float d = (float) Math.sqrt(ex * ex + ez * ez);
        float sx = d > 1F ? ez / d * wide : wide;
        float sz = d > 1F ? -ex / d * wide : 0F;
        px[0] = cx - sx;
        pz[0] = cz - sz;
        py[0] = ground;
        px[1] = cx - sx;
        pz[1] = cz - sz;
        py[1] = ground - up;
        px[2] = cx + sx;
        pz[2] = cz + sz;
        py[2] = ground - up;
        px[3] = cx + sx;
        pz[3] = cz + sz;
        py[3] = ground;
        canvas.world(px, py, pz, 4);
    }
}
