package nfm.lit.features;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

/**
 * Checks that particles and flying pieces go on with no step where one
 * tick's frames meet the next's, and that the small ones are shards (physx, "Pieces move smoothly in every
 * frame"; the owner, 2026-12-12: the physics particles "are stuttery across
 * different frames"): a clod falling and bouncing, a puff of smoke the
 * eddies carry, a lasting cloud's puff wandering about its place, a spark,
 * and a chip flung tumbling through the air, each drawn tick after tick
 * with the eye moving on, between the last two ticks and ahead of the last
 * (run-ahead). Where each tick's frames end and where the next tick's begin
 * must be the same place.
 */
public final class SmoothCheck {

    private static final String F = "physx";
    private static final int TICKS = 34;

    private final CheckCanvas canvas = new CheckCanvas();

    private SmoothCheck() {
    }

    public static void run() {
        SmoothCheck c = new SmoothCheck();
        c.particles();
        c.flying();
        c.shapes();
    }

    /**
     * The small pieces explosions throw, clods and chips, are shards, more than half of them triangles and no
     * two neighbours alike (physx, "Pieces and particles come in different shapes"; the owner, 2026-12-12:
     * "all physics particles right now seem to be squares").
     */
    private void shapes() {
        RaceView r = new RaceView();
        r.fit(1);
        r.cars = 1;
        r.humans = 1;
        r.seed = 15L;
        r.x[0] = 50000F;
        r.y[0] = 220F;
        r.groundColor = 0x8a7a5a;
        java.util.List<float[]> outlines = new java.util.ArrayList<>();
        try {
            Strewn.raceStarts(r);
            Explosions e = new Explosions("check");
            e.start(r);
            for (int k = 0; k < 8; k++) {
                e.explode(r, k * 3000F, 250F, 0F, 250F, false, 1F, null, false);
            }
            r.tick = 1;
            e.tick(r);
            Strewn.RACE.tick(r);
            DrawQueue queue = new DrawQueue();
            queue.begin(0F, -400F, -3000F, 1);
            queue.view(0, 0F, 20F, 16F / 9F);
            queue.owner(0);
            Strewn.RACE.queue(queue);
            Particles p = e.particles;
            float[] middle = new float[3];
            for (int i = 0; i < p.capacity(); i++) {
                if (p.position(i, middle) && !p.isSpark(i) && !p.isPuff(i)) {
                    canvas.reset();
                    canvas.keeping = true;
                    p.draw(canvas, i);
                    canvas.keeping = false;
                    if (canvas.kept.size() == 1) {
                        outlines.add(outline(canvas.kept.get(0), middle));
                    }
                }
            }
            for (int f = 0; f < Strewn.SHOWN; f++) {
                canvas.reset();
                canvas.keeping = true;
                Strewn.RACE.draw(canvas, f);
                canvas.keeping = false;
                if (canvas.turning == 1) {
                    float[] t = canvas.keptTurn.get(0);
                    outlines.add(outline(canvas.kept.get(0), t));
                }
            }
        } finally {
            Strewn.raceEnds();
        }
        int three = 0;
        int alike = 0;
        int[] corners = new int[7];
        for (int k = 0; k < outlines.size(); k++) {
            float[] o = outlines.get(k);
            three += o.length == 3 ? 1 : 0;
            corners[Math.min(6, o.length)]++;
            if (k > 0 && java.util.Arrays.equals(o, outlines.get(k - 1))) {
                alike++;
            }
        }
        int all = outlines.size();
        check(F, "small pieces are shards, most of them triangles, no two neighbours alike",
                all >= 100 && three * 2 > all && alike == 0 && corners[4] + corners[5] > 0,
                all + " clods and chips from 8 explosions: " + three + " of three corners, " + corners[4] + " of four, "
                        + corners[5] + " of five, " + corners[6] + " of six; " + alike + " alike the one before");
    }

    /**
     * A polygon's outline about its middle, as each corner's distance from the middle over the farthest's, to two
     * places, in order from the nearest: the same however it is turned or how big it is.
     */
    private static float[] outline(float[] corners, float[] middle) {
        int n = corners.length / 3;
        float[] d = new float[n];
        float most = 1e-6F;
        for (int k = 0; k < n; k++) {
            float dx = corners[k * 3] - middle[0];
            float dy = corners[k * 3 + 1] - middle[1];
            float dz = corners[k * 3 + 2] - middle[2];
            d[k] = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            most = Math.max(most, d[k]);
        }
        for (int k = 0; k < n; k++) {
            d[k] = Math.round(d[k] / most * 100F) / 100F;
        }
        java.util.Arrays.sort(d);
        return d;
    }

    /** The eye at tick {@code t}: moving on steadily, as a chase camera does. */
    private static float[] eye(int t) {
        return new float[] {-300F + 7F * t, 120F - 0.5F * t, -600F + 11F * t};
    }

    /** Each kind of particle, drawn both ways: how far apart each tick's frames end and the next's begin. */
    private void particles() {
        String[] kinds = {"falling clod", "swirling puff", "wandering puff", "spark"};
        float[][] worst = new float[2][kinds.length];
        int[][] seams = new int[2][kinds.length];
        for (int mode = 0; mode < 2; mode++) {
            boolean ahead = mode == 1;
            Particles p = new Particles(8);
            p.add(0F, 150F, 0F, 3F, -9F, 2F, 60F, 4F, 4F, 0x553311, 1F, 0.02F, -1.2F, false);
            int puff = p.add(100F, 230F, 50F, 1F, -1F, 0.5F, 60F, 10F, 40F, 0x888888, 0.6F, 0.05F, 0.2F, false);
            p.swirl(puff, 1F, 2F, -1);
            int cloud = p.add(-120F, 200F, 80F, 0F, 0F, 0F, 60F, 30F, 60F, 0x606060, 0.5F, 0.1F, 0F, false);
            p.hold(cloud);
            p.wander(cloud);
            p.swirl(cloud, 1F, 0F, -1);
            p.add(-50F, 220F, 0F, 6F, -4F, 3F, 40F, 1.5F, 1.5F, 0xffcc66, 1F, 0.01F, -0.6F, true);
            float[][][] before = new float[kinds.length][][];
            // the eye a tick before the first, as a race's camera was there before the pieces came
            DrawQueue first = new DrawQueue();
            float[] e0 = eye(0);
            first.begin(e0[0], e0[1], e0[2], 0);
            p.queue(first, 0);
            for (int t = 1; t <= TICKS; t++) {
                p.tick(0.5F, 0F);
                float[] e = eye(t);
                DrawQueue queue = new DrawQueue();
                queue.begin(e[0], e[1], e[2], t);
                queue.ahead(ahead);
                queue.owner(0);
                p.queue(queue, 0);
                for (int k = 0; k < kinds.length; k++) {
                    float[][] now = drawn(p, k);
                    if (now != null && before[k] != null && now[0].length == before[k][0].length) {
                        // a tick's frames end where (ahead) its move takes it, else where it was drawn
                        float gap = 0F;
                        for (int i = 0; i < now[0].length; i++) {
                            float end = before[k][0][i] + (ahead ? before[k][1][i] : 0F);
                            float start = now[0][i] - (ahead ? 0F : now[1][i]);
                            gap = Math.max(gap, Math.abs(end - start));
                        }
                        worst[mode][k] = Math.max(worst[mode][k], gap);
                        seams[mode][k]++;
                    }
                    before[k] = now;
                }
            }
        }
        boolean ok = true;
        StringBuilder said = new StringBuilder();
        for (int mode = 0; mode < 2; mode++) {
            said.append(mode == 0 ? "between the last two ticks: " : "; drawn ahead: ");
            for (int k = 0; k < kinds.length; k++) {
                ok &= seams[mode][k] >= 10 && worst[mode][k] < 0.05F;
                said.append(k > 0 ? ", " : "").append(kinds[k]).append(' ').append(n(worst[mode][k])).append(" over ")
                        .append(seams[mode][k]).append(" ticks");
            }
        }
        check(F, "particles go on from where each tick's frames left them, drawn between the ticks and ahead", ok,
                "the farthest a corner is from where the tick before left it, units: " + said);
    }

    /** Particle {@code k} as the canvas keeps it: its corners and each one's move a tick; null if not drawn. */
    private float[][] drawn(Particles p, int k) {
        canvas.reset();
        canvas.keeping = true;
        p.draw(canvas, k);
        canvas.keeping = false;
        if (canvas.kept.size() != 1 || canvas.keptMove.get(0) == null) {
            return null;
        }
        return new float[][] {canvas.kept.get(0), canvas.keptMove.get(0)};
    }

    /** A chip flung through the air, drawn both ways until it lands: how far apart each tick's frames end and the next's begin. */
    private void flying() {
        float[] worst = new float[2];
        int[] seams = new int[2];
        float[] turned = new float[3];
        RaceView r = new RaceView();
        r.fit(0);
        r.cars = 0;
        try {
            for (int mode = 0; mode < 2; mode++) {
                boolean ahead = mode == 1;
                Strewn.raceStarts(r);
                Strewn.RACE.fling(0F, 120F, 0F, 5F, -14F, 3F, 10F, 0F, 0x777777, 5);
                float[] before = null;
                float[] beforeTurn = null;
                for (int t = 1; t <= TICKS; t++) {
                    Strewn.RACE.tick(r);
                    float[] e = eye(t);
                    DrawQueue queue = new DrawQueue();
                    queue.begin(e[0], e[1], e[2], t);
                    queue.view(0, 30F, 6F, 16F / 9F);
                    queue.ahead(ahead);
                    queue.owner(0);
                    Strewn.RACE.queue(queue);
                    canvas.reset();
                    canvas.keeping = true;
                    Strewn.RACE.draw(canvas, 0);
                    canvas.keeping = false;
                    float[] now = canvas.turning == 1 ? canvas.kept.get(0) : null;
                    float[] nowTurn = now != null ? canvas.keptTurn.get(0) : null;
                    if (now != null && before != null && now.length == before.length) {
                        float gap = 0F;
                        for (int i = 0; i + 2 < now.length; i += 3) {
                            for (int a = 0; a < 3; a++) {
                                float end = placed(before, beforeTurn, i, a, ahead ? 1F : 0F, turned);
                                float start = placed(now, nowTurn, i, a, ahead ? 0F : -1F, turned);
                                gap = Math.max(gap, Math.abs(end - start));
                            }
                        }
                        worst[mode] = Math.max(worst[mode], gap);
                        seams[mode]++;
                    }
                    before = now;
                    beforeTurn = nowTurn;
                }
            }
        } finally {
            Strewn.raceEnds();
        }
        check(F, "a flung chip goes on from where each tick's frames left it, drawn between the ticks and ahead",
                seams[0] >= 5 && seams[1] >= 5 && worst[0] < 0.05F && worst[1] < 0.05F,
                "the farthest a corner is from where the tick before left it: " + n(worst[0]) + " units between the"
                        + " ticks over " + seams[0] + " ticks, " + n(worst[1]) + " drawn ahead over " + seams[1]);
    }

    /**
     * Axis {@code a} of corner {@code i / 3} of a tumbling polygon kept with {@code turn} (its middle, the
     * middle's move a tick and its turn a tick), as a frame {@code s} of a tick on from the last real tick
     * places it: moved with its middle and turned about it, as RetainedScene places a TURNING point.
     */
    private static float placed(float[] corners, float[] turn, int i, int a, float s, float[] turned) {
        float rx = corners[i] - turn[0];
        float ry = corners[i + 1] - turn[1];
        float rz = corners[i + 2] - turn[2];
        float wx = turn[6] * s;
        float wy = turn[7] * s;
        float wz = turn[8] * s;
        float angle = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
        turned[0] = 0F;
        turned[1] = 0F;
        turned[2] = 0F;
        if (angle != 0F) {
            float kx = wx / angle;
            float ky = wy / angle;
            float kz = wz / angle;
            float sin = (float) Math.sin(angle);
            float less = 1F - (float) Math.cos(angle);
            float along = kx * rx + ky * ry + kz * rz;
            turned[0] = sin * (ky * rz - kz * ry) + less * (kx * along - rx);
            turned[1] = sin * (kz * rx - kx * rz) + less * (ky * along - ry);
            turned[2] = sin * (kx * ry - ky * rx) + less * (kz * along - rz);
        }
        return corners[i + a] + turn[3 + a] * s + turned[a];
    }
}
