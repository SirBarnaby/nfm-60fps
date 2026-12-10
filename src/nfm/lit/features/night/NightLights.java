package nfm.lit.features.night;

import nfm.lit.features.Canvas;
import nfm.lit.features.CarLamps;
import nfm.lit.features.CarShape;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;
import nfm.lit.features.Rgb;
import nfm.lit.features.Weather;
import nfm.lit.features.realism.RealismFeature;

/**
 * Every racer's lights (night, "Every racer's lights work"; the owner,
 * 2026-12-10: "all racers should get functional lights. Not just me") and
 * their shadows ("Headlights cast dynamic shadows"): whenever the cars'
 * lamps are lit (a night stage, or night mode), each car with working
 * headlights lays a fan of warm light on the ground ahead of it, brightest
 * near the car and faded out by {@link #REACH}; each with working tail
 * lights a red glow behind it, brighter while it brakes; and each lit lamp
 * turned to the eye shows a small glare.
 * <p>
 * What stands in a fan, another car or a wall of the stage, stops its
 * light: the fan is cut into sectors whose edges include each blocker's two
 * silhouette angles, and each sector's light ends at the nearest blocker
 * on its middle ray, so the shadow's edge is the silhouette's. A car that
 * stands in another's beam has the faces turned to the lamps brightened
 * ({@link #shade}). All of it is worked out once a tick from the race's
 * copy and drawn as marks (laid on the ground, never hiding anything) that
 * move with their car between ticks. Only a look.
 */
final class NightLights {

    /** How far a fan reaches, units, and how far it opens to each side of the car's nose, radians (17 degrees). */
    static final float REACH = 1400F;
    static final float HALF = (float) Math.toRadians(17D);
    /** The fan's bands, from the lamps out, and how much of each pixel each covers. */
    static final float[] BAND = {0F, 110F, 280F, 520F, 860F, REACH};
    static final float[] COVER = {0.42F, 0.34F, 0.26F, 0.17F, 0.09F};
    /** The fan is cut into this many even sectors, plus two at each blocker's silhouette. */
    static final int SECTORS = 12;
    /** At most this many blockers cut a fan's sectors (the nearest in it); the rest still stop light on the rays. */
    private static final int MOST_EDGES = 8;
    private static final int MOST_SECTORS = SECTORS + 2 * MOST_EDGES;
    /** The red glow behind: how far it reaches, and how much it covers, more while the car brakes. */
    static final float REAR = 125F;
    static final float REAR_COVER = 0.16F;
    static final float BRAKE_COVER = 0.34F;
    private static final int REAR_STEPS = 6;
    /** A fan or glow is drawn for a car this near the eye at most. */
    static final float SEEN = 6000F;
    /** Marks lie this far over the ground (or the snow), so they are not lost in it. */
    private static final float LIFT = 0.8F;
    static final int HEAD_RGB = 0xfff2d2;
    static final int TAIL_RGB = 0xff3a24;
    /** A car's wheels within this of the ground under it: it stands on the ground, where its fan can lie. */
    private static final float ON_GROUND = 10F;
    /** How much a car in another's beam turns its lit faces towards the light's colour, at most. */
    static final float SHADE = 0.55F;

    private int cars;
    private float[] lampLocal = new float[0];
    /* after the tick: each car's lamps in the world */
    private float[] lamp = new float[0];
    boolean lampsOn;
    boolean[] heads = new boolean[0];
    boolean[] tails = new boolean[0];
    boolean[] braking = new boolean[0];
    boolean[] onGround = new boolean[0];
    /* each car's fan: its origin on the ground, its nose (level, unit), and how fast it moves */
    private float[] originX = new float[0];
    private float[] originY = new float[0];
    private float[] originZ = new float[0];
    private float[] noseX = new float[0];
    private float[] noseZ = new float[0];
    private float[] moveX = new float[0];
    private float[] moveY = new float[0];
    private float[] moveZ = new float[0];
    /* blockers: each car as a circle on the ground */
    private float[] carX = new float[0];
    private float[] carZ = new float[0];
    private float[] carR = new float[0];
    private float[] carTop = new float[0];
    /* the walls of the stage, as boxes on the ground, whose tops stand over the lamps */
    private int walls;
    private float[] wallMinX = new float[0];
    private float[] wallMaxX = new float[0];
    private float[] wallMinZ = new float[0];
    private float[] wallMaxZ = new float[0];
    private float[] wallTop = new float[0];
    /* each car's fan as kept for drawing: its quads' corners and coverage */
    int[] quads = new int[0];
    float[][] qx = new float[0][];
    float[][] qy = new float[0][];
    float[][] qz = new float[0][];
    float[][] qCover = new float[0][];
    /** For the checks: how far each sector of each car's fan is lit (to its end or a blocker), and its middle angle. */
    float[][] sectorLit = new float[0][];
    float[][] sectorAngle = new float[0][];
    int[] sectors = new int[0];
    /* each car's red glow */
    float[][] rx = new float[0][];
    float[][] ry = new float[0][];
    float[][] rz = new float[0][];
    float[] rearCover = new float[0];
    boolean[] rear = new boolean[0];
    /* a car in a beam: how brightly lit, and the way to the lamps (unit, world) */
    float[] litLevel = new float[0];
    private float[] toLampX = new float[0];
    private float[] toLampY = new float[0];
    private float[] toLampZ = new float[0];
    /* each car's faces' share of that light, worked out for the cars lit */
    private float[][] faceLight = new float[0][];
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final float[] n = new float[3];
    private final float[] angles = new float[MOST_SECTORS + 2];
    private final float[] edgeT = new float[MOST_EDGES];
    private final float[] edgeA = new float[2 * MOST_EDGES];
    private final float[] cx = new float[4];
    private final float[] cy = new float[4];
    private final float[] cz = new float[4];
    private final float[] dx3 = new float[4];
    private final float[] dy3 = new float[4];
    private final float[] dz3 = new float[4];
    /** For the checks: polygons drawn in the last frame (fans, glows, glares). */
    int drawnFans;
    int drawnRears;
    int drawnGlares;

    /** Whether car {@code car}'s headlights, or with {@code rear} its tail lights, still light (realism's, broken by hard hits). */
    interface Lamps {
        boolean work(int car, boolean rear);
    }

    Lamps lamps = RealismFeature.FEATURE::lampsWork;

    /** A race starts: each car's lamps, and the stage's walls. */
    void start(RaceView r) {
        cars = r.cars;
        lampLocal = new float[cars * CarLamps.LAMPS * 3];
        lamp = new float[cars * CarLamps.LAMPS * 3];
        heads = new boolean[cars];
        tails = new boolean[cars];
        braking = new boolean[cars];
        onGround = new boolean[cars];
        originX = new float[cars];
        originY = new float[cars];
        originZ = new float[cars];
        noseX = new float[cars];
        noseZ = new float[cars];
        moveX = new float[cars];
        moveY = new float[cars];
        moveZ = new float[cars];
        carX = new float[cars];
        carZ = new float[cars];
        carR = new float[cars];
        carTop = new float[cars];
        quads = new int[cars];
        int corners = MOST_SECTORS * (BAND.length - 1) * 4;
        qx = new float[cars][corners];
        qy = new float[cars][corners];
        qz = new float[cars][corners];
        qCover = new float[cars][MOST_SECTORS * (BAND.length - 1)];
        sectorLit = new float[cars][MOST_SECTORS];
        sectorAngle = new float[cars][MOST_SECTORS];
        sectors = new int[cars];
        rx = new float[cars][REAR_STEPS + 2];
        ry = new float[cars][REAR_STEPS + 2];
        rz = new float[cars][REAR_STEPS + 2];
        rearCover = new float[cars];
        rear = new boolean[cars];
        litLevel = new float[cars];
        toLampX = new float[cars];
        toLampY = new float[cars];
        toLampZ = new float[cars];
        faceLight = new float[cars][];
        for (int c = 0; c < cars; c++) {
            CarLamps.find(r.shape[c], r.radius[c], lampLocal, c * CarLamps.LAMPS * 3);
            CarShape s = r.shape[c];
            faceLight[c] = new float[s == null ? 0 : s.planes];
        }
        walls = 0;
        wallMinX = new float[r.pieces];
        wallMaxX = new float[r.pieces];
        wallMinZ = new float[r.pieces];
        wallMaxZ = new float[r.pieces];
        wallTop = new float[r.pieces];
        for (int k = 0; k < r.pieces; k++) {
            boolean wall = Math.abs(r.pieceXY[k]) == 90 || Math.abs(r.pieceZY[k]) == 90;
            if (!wall || r.pieceRadX[k] <= 0F || r.pieceRadZ[k] <= 0F) {
                continue;
            }
            wallMinX[walls] = r.pieceX[k] - r.pieceRadX[k];
            wallMaxX[walls] = r.pieceX[k] + r.pieceRadX[k];
            wallMinZ[walls] = r.pieceZ[k] - r.pieceRadZ[k];
            wallMaxZ[walls] = r.pieceZ[k] + r.pieceRadZ[k];
            wallTop[walls] = r.pieceY[k] - r.pieceRadY[k];
            walls++;
        }
    }

    /** The race has ended: nothing lit until the next one starts. */
    void end() {
        lampsOn = false;
        java.util.Arrays.fill(litLevel, 0F);
    }

    /** One tick: where each car's lamps and fan are, what blocks its light, and which cars stand in a beam. */
    void tick(RaceView r) {
        if (r.cars != cars) {
            start(r);
        }
        lampsOn = r.lightsOn;
        for (int c = 0; c < cars; c++) {
            boolean alive = !r.wasted[c];
            heads[c] = lampsOn && alive && lamps.work(c, false);
            tails[c] = lampsOn && alive && lamps.work(c, true);
            braking[c] = tails[c] && (RealismFeature.FEATURE.brakeLampsLit(c) || r.down[c] && r.speed[c] > 0F);
            for (int k = 0; k < CarLamps.LAMPS; k++) {
                int at = (c * CarLamps.LAMPS + k) * 3;
                r.toWorld(c, lampLocal[at], lampLocal[at + 1], lampLocal[at + 2], p);
                lamp[at] = p[0];
                lamp[at + 1] = p[1];
                lamp[at + 2] = p[2];
            }
            r.toWorld(c, 0F, 0F, 0F, q);
            r.toWorld(c, 0F, 0F, 100F, p);
            float lx = p[0] - q[0];
            float lz = p[2] - q[2];
            float level = (float) Math.sqrt(lx * lx + lz * lz);
            noseX[c] = level > 1e-3F ? lx / level : 0F;
            noseZ[c] = level > 1e-3F ? lz / level : 1F;
            carX[c] = r.x[c];
            carZ[c] = r.z[c];
            carR[c] = Math.max(20F, r.radius[c] * 0.5F);
            carTop[c] = r.y[c] - r.radius[c] * 0.4F;
            moveX[c] = r.vx[c];
            moveY[c] = r.vy[c];
            moveZ[c] = r.vz[c];
            onGround[c] = alive && standsOnGround(r, c);
        }
        for (int c = 0; c < cars; c++) {
            quads[c] = 0;
            sectors[c] = 0;
            rear[c] = false;
            litLevel[c] = 0F;
            if (heads[c] && onGround[c]) {
                fan(c);
            }
            if (tails[c] && onGround[c]) {
                glow(c);
            }
        }
        for (int c = 0; c < cars; c++) {
            inBeam(r, c);
        }
    }

    /** Whether car {@code c}'s wheels that touch stand on the ground (with its craters), not on a piece or a ramp. */
    private boolean standsOnGround(RaceView r, int c) {
        float sum = 0F;
        int touching = 0;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int i = c * RaceView.WHEELS + w;
            if (r.contact[i]) {
                if (r.onRamp[i]) {
                    return false;
                }
                sum += r.wheelY[i];
                touching++;
            }
        }
        if (touching == 0) {
            // no wheel touches (as on the grid before the start): all four, if they rest at the ground's height
            for (int w = 0; w < RaceView.WHEELS; w++) {
                sum += r.wheelY[c * RaceView.WHEELS + w];
            }
            touching = RaceView.WHEELS;
        }
        return Math.abs(sum / touching - Craters.SEEN.ground(r.x[c], r.z[c])) < ON_GROUND;
    }

    /** Car {@code c}'s fan: sectors cut at each blocker's silhouette, each lit to the nearest blocker on its middle. */
    private void fan(int c) {
        int h0 = c * CarLamps.LAMPS * 3;
        int h1 = h0 + 3;
        float ox = (lamp[h0] + lamp[h1]) / 2F;
        float oz = (lamp[h0 + 2] + lamp[h1 + 2]) / 2F;
        float lampY = (lamp[h0 + 1] + lamp[h1 + 1]) / 2F;
        originX[c] = ox;
        originZ[c] = oz;
        originY[c] = ground(ox, oz);
        // the angles: an even grid, and each blocker's two silhouette angles inside the fan
        int m = 0;
        for (int k = 0; k <= SECTORS; k++) {
            angles[m++] = -HALF + 2F * HALF * k / SECTORS;
        }
        int edges = edges(c, ox, oz, lampY);
        for (int e = 0; e < edges * 2; e++) {
            float a = edgeA[e];
            if (a > -HALF && a < HALF) {
                angles[m++] = a;
            }
        }
        java.util.Arrays.sort(angles, 0, m);
        int bands = BAND.length - 1;
        int qn = 0;
        int sn = 0;
        float[] xs = qx[c];
        float[] ys = qy[c];
        float[] zs = qz[c];
        for (int j = 0; j + 1 < m; j++) {
            float a0 = angles[j];
            float a1 = angles[j + 1];
            if (a1 - a0 < 1e-4F) {
                continue;
            }
            float mid = (a0 + a1) / 2F;
            float lit = blocked(c, ox, oz, lampY, mid);
            sectorAngle[c][sn] = mid;
            sectorLit[c][sn++] = lit;
            float d0x = turnX(c, a0);
            float d0z = turnZ(c, a0);
            float d1x = turnX(c, a1);
            float d1z = turnZ(c, a1);
            // the outer sectors a little fainter: the beam's edge
            float edge = 1F - 0.45F * Math.max(0F, (Math.abs(mid) - 0.6F * HALF) / (0.4F * HALF));
            // each side of the sector ends where its own ray is stopped too, so a wall's edge is followed exactly
            float lit0 = Math.min(lit, blocked(c, ox, oz, lampY, a0));
            float lit1 = Math.min(lit, blocked(c, ox, oz, lampY, a1));
            for (int b = 0; b < bands && BAND[b] < lit; b++) {
                int at = qn * 4;
                corner(xs, ys, zs, at, ox + d0x * Math.min(BAND[b], lit0), oz + d0z * Math.min(BAND[b], lit0));
                float far0 = Math.min(BAND[b + 1], lit0);
                float far1 = Math.min(BAND[b + 1], lit1);
                corner(xs, ys, zs, at + 1, ox + d0x * far0, oz + d0z * far0);
                corner(xs, ys, zs, at + 2, ox + d1x * far1, oz + d1z * far1);
                corner(xs, ys, zs, at + 3, ox + d1x * Math.min(BAND[b], lit1), oz + d1z * Math.min(BAND[b], lit1));
                qCover[c][qn] = COVER[b] * edge;
                qn++;
            }
        }
        quads[c] = qn;
        sectors[c] = sn;
    }

    /** Car {@code c}'s red glow behind it: a half disc round its tail lights, on the ground. */
    private void glow(int c) {
        int t0 = (c * CarLamps.LAMPS + 2) * 3;
        int t1 = t0 + 3;
        float ox = (lamp[t0] + lamp[t1]) / 2F;
        float oz = (lamp[t0 + 2] + lamp[t1 + 2]) / 2F;
        float[] xs = rx[c];
        float[] ys = ry[c];
        float[] zs = rz[c];
        corner(xs, ys, zs, 0, ox, oz);
        for (int k = 0; k <= REAR_STEPS; k++) {
            double a = Math.PI / 2D + Math.PI * k / REAR_STEPS;
            float wx = (float) (noseX[c] * Math.cos(a) - noseZ[c] * Math.sin(a));
            float wz = (float) (noseZ[c] * Math.cos(a) + noseX[c] * Math.sin(a));
            corner(xs, ys, zs, k + 1, ox + wx * REAR, oz + wz * REAR);
        }
        rearCover[c] = braking[c] ? BRAKE_COVER : REAR_COVER;
        rear[c] = true;
    }

    private void corner(float[] xs, float[] ys, float[] zs, int k, float x, float z) {
        xs[k] = x;
        ys[k] = ground(x, z);
        zs[k] = z;
    }

    /** The ground's height at {@code (x, z)}, a mark's lift over it: in a crater, on the snow. */
    private static float ground(float x, float z) {
        return Craters.SEEN.ground(x, z) - Weather.bedAbove(x, z) - LIFT;
    }

    private float turnX(int c, float a) {
        return (float) (noseX[c] * Math.cos(a) - noseZ[c] * Math.sin(a));
    }

    private float turnZ(int c, float a) {
        return (float) (noseZ[c] * Math.cos(a) + noseX[c] * Math.sin(a));
    }

    /** The angle, from car {@code c}'s nose, of the way {@code (wx, wz)} (to its left is +). */
    private float angleOf(int c, float wx, float wz) {
        float along = wx * noseX[c] + wz * noseZ[c];
        float side = wz * noseX[c] - wx * noseZ[c];
        return (float) Math.atan2(side, along);
    }

    /**
     * The silhouette angles of the blockers in car {@code c}'s fan into
     * {@link #edgeA} (two each), the nearest first: the other cars standing
     * in it and the wall boxes' corners. How many blockers.
     */
    private int edges(int c, float ox, float oz, float lampY) {
        int count = 0;
        for (int o = 0; o < cars; o++) {
            if (o == c) {
                continue;
            }
            float vx = carX[o] - ox;
            float vz = carZ[o] - oz;
            float d = (float) Math.sqrt(vx * vx + vz * vz);
            if (d <= carR[o] || d > REACH + carR[o]) {
                continue;
            }
            float mid = angleOf(c, vx, vz);
            float wide = (float) Math.asin(Math.min(1F, carR[o] / d));
            if (mid + wide < -HALF || mid - wide > HALF) {
                continue;
            }
            count = keep(count, d, mid - wide, mid + wide);
        }
        for (int w = 0; w < walls; w++) {
            if (wallTop[w] >= lampY) {
                continue; // lower than the lamps: the light goes over it
            }
            float mx = (wallMinX[w] + wallMaxX[w]) / 2F - ox;
            float mz = (wallMinZ[w] + wallMaxZ[w]) / 2F - oz;
            float reach = REACH + Math.max(wallMaxX[w] - wallMinX[w], wallMaxZ[w] - wallMinZ[w]);
            if (mx * mx + mz * mz > reach * reach) {
                continue;
            }
            float least = Float.MAX_VALUE;
            float most = -Float.MAX_VALUE;
            float nearest = Float.MAX_VALUE;
            for (int k = 0; k < 4; k++) {
                float x = ((k & 1) == 0 ? wallMinX[w] : wallMaxX[w]) - ox;
                float z = ((k & 2) == 0 ? wallMinZ[w] : wallMaxZ[w]) - oz;
                float a = angleOf(c, x, z);
                least = Math.min(least, a);
                most = Math.max(most, a);
                nearest = Math.min(nearest, (float) Math.sqrt(x * x + z * z));
            }
            if (most - least > Math.PI || most < -HALF || least > HALF) {
                continue; // round the lamps, or outside the fan
            }
            count = keep(count, nearest, least, most);
        }
        return count;
    }

    /** Keeps a blocker {@code d} away whose silhouette spans angles {@code a0} to {@code a1}, the nearest {@link #MOST_EDGES}. */
    private int keep(int count, float d, float a0, float a1) {
        int at = count;
        if (count == MOST_EDGES) {
            at = -1;
            float farthest = d;
            for (int k = 0; k < count; k++) {
                if (edgeT[k] > farthest) {
                    farthest = edgeT[k];
                    at = k;
                }
            }
            if (at < 0) {
                return count;
            }
        } else {
            count++;
        }
        edgeT[at] = d;
        edgeA[2 * at] = a0;
        edgeA[2 * at + 1] = a1;
        return count;
    }

    /** How far car {@code c}'s light reaches from {@code (ox, oz)} along angle {@code a}: to its end or the nearest blocker. */
    private float blocked(int c, float ox, float oz, float lampY, float a) {
        float dx = turnX(c, a);
        float dz = turnZ(c, a);
        float best = REACH;
        for (int o = 0; o < cars; o++) {
            if (o == c) {
                continue;
            }
            float vx = carX[o] - ox;
            float vz = carZ[o] - oz;
            float t = vx * dx + vz * dz;
            if (t <= 0F || t - carR[o] > best) {
                continue;
            }
            float off2 = vx * vx + vz * vz - t * t;
            float r2 = carR[o] * carR[o];
            if (off2 < r2) {
                best = Math.min(best, Math.max(0F, t - (float) Math.sqrt(r2 - off2)));
            }
        }
        for (int w = 0; w < walls; w++) {
            if (wallTop[w] >= lampY) {
                continue;
            }
            float t = slab(ox, oz, dx, dz, w);
            if (t >= 0F && t < best) {
                best = t;
            }
        }
        return best;
    }

    /** Where the ray from {@code (ox, oz)} along {@code (dx, dz)} enters wall {@code w}'s box, or -1. */
    private float slab(float ox, float oz, float dx, float dz, int w) {
        float t0 = 0F;
        float t1 = REACH;
        if (Math.abs(dx) < 1e-6F) {
            if (ox < wallMinX[w] || ox > wallMaxX[w]) {
                return -1F;
            }
        } else {
            float a = (wallMinX[w] - ox) / dx;
            float b = (wallMaxX[w] - ox) / dx;
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
        }
        if (Math.abs(dz) < 1e-6F) {
            if (oz < wallMinZ[w] || oz > wallMaxZ[w]) {
                return -1F;
            }
        } else {
            float a = (wallMinZ[w] - oz) / dz;
            float b = (wallMaxZ[w] - oz) / dz;
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
        }
        return t0 <= t1 ? t0 : -1F;
    }

    /**
     * Whether car {@code c} stands in another's beam, unblocked: the
     * brightest such light, the way to its lamps, and its faces' share of
     * it ({@link #shade}).
     */
    private void inBeam(RaceView r, int c) {
        float best = 0F;
        int from = -1;
        for (int o = 0; o < cars; o++) {
            if (o == c || !heads[o] || !onGround[o]) {
                continue;
            }
            float vx = carX[c] - originX[o];
            float vz = carZ[c] - originZ[o];
            float d = (float) Math.sqrt(vx * vx + vz * vz);
            if (d < 1F || d > REACH) {
                continue;
            }
            float a = angleOf(o, vx, vz);
            if (Math.abs(a) > HALF) {
                continue;
            }
            // lit if nothing stands between: the light on that ray reaches the car's near side
            float reach = blockedBut(o, c, a);
            if (reach < d - carR[c]) {
                continue;
            }
            float u = d / REACH;
            float level = (1F - u) * (1F - u) * (1F - 0.5F * Math.abs(a) / HALF);
            if (level > best) {
                best = level;
                from = o;
            }
        }
        litLevel[c] = best;
        float[] faces = faceLight[c];
        java.util.Arrays.fill(faces, 0F);
        if (from < 0 || faces.length == 0) {
            return;
        }
        int h0 = from * CarLamps.LAMPS * 3;
        float lx = (lamp[h0] + lamp[h0 + 3]) / 2F - r.x[c];
        float ly = (lamp[h0 + 1] + lamp[h0 + 4]) / 2F - r.y[c];
        float lz = (lamp[h0 + 2] + lamp[h0 + 5]) / 2F - r.z[c];
        float len = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        toLampX[c] = lx / len;
        toLampY[c] = ly / len;
        toLampZ[c] = lz / len;
        CarShape s = r.shape[c];
        float midX = (s.minX + s.maxX) / 2F;
        float midY = (s.minY + s.maxY) / 2F;
        float midZ = (s.minZ + s.maxZ) / 2F;
        r.toWorld(c, 0F, 0F, 0F, q);
        for (int i = 0; i < s.planes; i++) {
            if (s.normal(i, n) <= 0F) {
                continue;
            }
            s.middle(i, p);
            // outward: away from the model's middle
            if (n[0] * (p[0] - midX) + n[1] * (p[1] - midY) + n[2] * (p[2] - midZ) < 0F) {
                n[0] = -n[0];
                n[1] = -n[1];
                n[2] = -n[2];
            }
            r.toWorld(c, n[0], n[1], n[2], p);
            float wx = p[0] - q[0];
            float wy = p[1] - q[1];
            float wz = p[2] - q[2];
            float facing = wx * toLampX[c] + wy * toLampY[c] + wz * toLampZ[c];
            faces[i] = facing > 0F ? facing * best : 0F;
        }
    }

    /** As {@link #blocked}, along car {@code c}'s angle {@code a}, but not stopped by car {@code but}. */
    private float blockedBut(int c, int but, float a) {
        float keepR = carR[but];
        carR[but] = 0F;
        try {
            int h0 = c * CarLamps.LAMPS * 3;
            return blocked(c, originX[c], originZ[c], (lamp[h0 + 1] + lamp[h0 + 4]) / 2F, a);
        } finally {
            carR[but] = keepR;
        }
    }

    /** Car {@code car}'s polygon {@code plane} in colour {@code rgb}, brightened as far as it faces a beam it stands in. */
    int shade(int car, int plane, int rgb) {
        if (car < 0 || car >= cars || litLevel[car] <= 0F) {
            return rgb;
        }
        float[] faces = faceLight[car];
        if (plane < 0 || plane >= faces.length || faces[plane] <= 0F) {
            return rgb;
        }
        return Rgb.mix(rgb, HEAD_RGB, Math.min(SHADE, SHADE * faces[plane] * 1.6F));
    }

    /* ------------------------------------------------------------ drawing */

    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];

    /** Which cars' fans, glows and glares the frame needs. */
    void queue(DrawQueue queue, int fanBase, int rearBase, int glareBase) {
        drawnFans = 0;
        drawnRears = 0;
        drawnGlares = 0;
        if (!lampsOn) {
            return;
        }
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        for (int c = 0; c < cars; c++) {
            float dx = carX[c] - eyeX;
            float dz = carZ[c] - eyeZ;
            if (dx * dx + dz * dz > SEEN * SEEN) {
                continue;
            }
            if (quads[c] > 0) {
                queue.ground(fanBase + c);
            }
            if (rear[c]) {
                queue.ground(rearBase + c);
            }
            if (heads[c] || tails[c]) {
                queue.after(c, glareBase + c);
            }
        }
    }

    /** Car {@code c}'s fan, as marks on the ground moving with it. */
    void drawFan(Canvas canvas, int c) {
        float[] xs = qx[c];
        float[] ys = qy[c];
        float[] zs = qz[c];
        canvas.mark(true);
        for (int k = 0; k < quads[c]; k++) {
            int at = k * 4;
            for (int i = 0; i < 4; i++) {
                cx[i] = xs[at + i];
                cy[i] = ys[at + i];
                cz[i] = zs[at + i];
            }
            canvas.color(canvas.shown(HEAD_RGB, cx[1], cy[1], cz[1]));
            canvas.dither(qCover[c][k]);
            canvas.moving(cx, cy, cz, moveX[c], moveY[c], moveZ[c], 4);
            drawnFans++;
        }
        canvas.mark(false);
    }

    /** Car {@code c}'s red glow behind it. */
    void drawRear(Canvas canvas, int c) {
        canvas.mark(true);
        canvas.color(canvas.shown(TAIL_RGB, rx[c][0], ry[c][0], rz[c][0]));
        canvas.dither(rearCover[c]);
        canvas.moving(rx[c], ry[c], rz[c], moveX[c], moveY[c], moveZ[c], REAR_STEPS + 2);
        canvas.mark(false);
        drawnRears++;
    }

    /** A small glare on each of car {@code c}'s lit lamps turned to the eye, white at the front and red behind. */
    void drawGlare(Canvas canvas, int c) {
        for (int k = 0; k < CarLamps.LAMPS; k++) {
            boolean head = k < 2;
            if (head ? !heads[c] : !tails[c]) {
                continue;
            }
            int at = (c * CarLamps.LAMPS + k) * 3;
            float lx = lamp[at];
            float ly = lamp[at + 1];
            float lz = lamp[at + 2];
            float ex = eyeX - lx;
            float ey = eyeY - ly;
            float ez = eyeZ - lz;
            float d = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (d < 60F || d > SEEN) {
                continue;
            }
            float facing = (ex * noseX[c] + ez * noseZ[c]) / d;
            if (head ? facing < 0.15F : facing > -0.15F) {
                continue;
            }
            // a small star across the line to the eye: up and to the side of it
            ex /= d;
            ey /= d;
            ez /= d;
            float sx = ez;
            float sz = -ex;
            float sl = (float) Math.sqrt(sx * sx + sz * sz);
            if (sl < 1e-3F) {
                continue;
            }
            sx /= sl;
            sz /= sl;
            float size = (head ? 4F : 2.6F) + d * (head ? 0.0035F : 0.002F);
            size *= 0.6F + 0.4F * Math.abs(facing);
            // pulled towards the eye, so it is in front of the lamp's own polygon
            float px = lx + ex * 4F;
            float py = ly + ey * 4F;
            float pz = lz + ez * 4F;
            dx3[0] = px + sx * size;
            dy3[0] = py;
            dz3[0] = pz + sz * size;
            dx3[1] = px;
            dy3[1] = py - size * 0.7F;
            dz3[1] = pz;
            dx3[2] = px - sx * size;
            dy3[2] = py;
            dz3[2] = pz - sz * size;
            dx3[3] = px;
            dy3[3] = py + size * 0.7F;
            dz3[3] = pz;
            canvas.color(head ? HEAD_RGB : braking[c] ? 0xff5030 : TAIL_RGB);
            canvas.glow(head ? 0.9F : 0.6F);
            canvas.dither(head ? 0.9F : 0.75F);
            canvas.moving(dx3, dy3, dz3, moveX[c], moveY[c], moveZ[c], 4);
            canvas.glow(0F);
            drawnGlares++;
        }
    }
}
