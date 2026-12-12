package nfm.lit.features.night;

import nfm.lit.features.Canvas;
import nfm.lit.features.CarFrame;
import nfm.lit.features.CarLamps;
import nfm.lit.features.CarShape;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.FaceLight;
import nfm.lit.features.RaceView;
import nfm.lit.features.Rgb;
import nfm.lit.features.Weather;
import nfm.lit.features.realism.RealismFeature;

/**
 * Every racer's lights (night, "Every racer's lights work"; the owner,
 * 2026-12-10: "all racers should get functional lights. Not just me") and
 * their shadows ("Headlights cast dynamic shadows"): whenever the cars'
 * lamps are lit (a night stage, or night mode), each car with working
 * headlights lays two fans of warm light on the ground ahead of it, one
 * from each headlamp ("Each car has two headlights"), each brightest
 * near the car and faded out by {@link #REACH}; each with working tail
 * lights a red glow behind it, brighter while it brakes; and each lit lamp
 * turned to the eye shows a small glare.
 * <p>
 * What stands in a fan, another car or a wall of the stage, stops its
 * light, in each lamp's fan on its own: a fan is cut into sectors whose edges include each blocker's two
 * silhouette angles, and each sector's light ends at the nearest blocker
 * on its middle ray, so the shadow's edge is the silhouette's. A car that
 * stands in another's beam has the faces turned to the lamps brightened
 * ({@link #shade}). All of it is worked out once a tick from the race's
 * copy and drawn in the car's own frame ({@link CarFrame}): the fans and
 * glows as marks laid on the ground (never hiding anything) that turn and
 * go with their car in every frame between the ticks, the glares on the
 * lamps themselves, so none of it lags behind the car (the owner,
 * 2026-12-12: the headlights and tail lights "lag behind"). Only a look.
 */
final class NightLights {

    /** How far a fan reaches, units, and how far it opens to each side of the car's nose, radians (17 degrees). */
    static final float REACH = 1400F;
    static final float HALF = (float) Math.toRadians(17D);
    /**
     * The fan's bands, from the lamps out, and how much of each pixel each covers: a fifth less than at
     * first, so the lit road does not pull the eye from the race (the owner, 2026-12-10: the headlights
     * effect "looks great, but if it wasnt so heavily distracting from the game").
     */
    static final float[] BAND = {0F, 110F, 280F, 520F, 860F, REACH};
    static final float[] COVER = {0.34F, 0.27F, 0.21F, 0.14F, 0.07F};
    /**
     * Each lamp's hot core: sectors this near the middle of its fan are
     * this much brighter in the nearer bands, so the two lamps' cores show
     * as two bright tongues side by side before the fans merge.
     */
    static final float CORE = (float) Math.toRadians(5D);
    static final float CORE_BRIGHTER = 1.6F;
    static final int CORE_BANDS = 3;
    /** The fan is cut into this many even sectors, plus two at each blocker's silhouette. */
    static final int SECTORS = 12;
    /** At most this many blockers cut a fan's sectors (the nearest in it); the rest still stop light on the rays. */
    private static final int MOST_EDGES = 8;
    private static final int MOST_SECTORS = SECTORS + 2 * MOST_EDGES;
    /** The red glow behind: how far it reaches, and how much it covers, more while the car brakes. */
    static final float REAR = 125F;
    static final float REAR_COVER = 0.16F;
    static final float BRAKE_COVER = 0.34F;
    /**
     * The glow is an egg round the tail lights, not a half disc: {@link #REAR} out behind, {@link #GLOW_FRONT}
     * forward under the car and {@link #GLOW_SIDE} beside the lamps across, so no straight edge sticks out beside
     * the car and no gap shows between the car and its glow (the card's pictures, 2026-12-12: the red patch looked
     * detached from its car). It fades: full out to {@link #CORE_SHARE} of the way, a ring beyond at
     * {@link #RING_COVER} of that.
     */
    static final float GLOW_FRONT = 40F;
    static final float GLOW_SIDE = 40F;
    static final float CORE_SHARE = 0.55F;
    static final float RING_COVER = 0.45F;
    private static final int GLOW_STEPS = 12;
    /** The polygons of one car's glow: its middle and the ring's pieces. */
    static final int GLOW_POLYGONS = 1 + GLOW_STEPS;
    /* its corners: the middle's, then the ring's outer edge */
    private static final int GLOW_CORNERS = 2 * GLOW_STEPS;
    /* the egg's angles from the nose, round from one side */
    private static final float[] GLOW_COS = new float[GLOW_STEPS];
    private static final float[] GLOW_SIN = new float[GLOW_STEPS];

    static {
        for (int k = 0; k < GLOW_STEPS; k++) {
            double a = 2D * Math.PI * k / GLOW_STEPS;
            GLOW_COS[k] = (float) Math.cos(a);
            GLOW_SIN[k] = (float) Math.sin(a);
        }
    }
    /** A fan or glow is drawn for a car this near the eye at most. */
    static final float SEEN = 6000F;
    /** Marks lie this far over the ground (or the snow), so they are not lost in it. */
    private static final float LIFT = 0.8F;
    static final int HEAD_RGB = CarLamps.HEAD_RGB;
    static final int TAIL_RGB = CarLamps.TAIL_RGB;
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
    /** Fans a car has: one from each headlamp, left then right (owner, 2026-12-10: "2 headlights, physically"). */
    static final int FANS = 2;
    /* each lamp's fan (car c's are FANS * c and FANS * c + 1): its origin on the ground */
    float[] originX = new float[0];
    float[] originZ = new float[0];
    /* each car: its nose (level, unit), and its place and turn after the tick */
    private float[] noseX = new float[0];
    private float[] noseZ = new float[0];
    private CarFrame[] frames = new CarFrame[0];
    /* blockers: each car as a circle on the ground */
    private float[] carX = new float[0];
    private float[] carZ = new float[0];
    private float[] carR = new float[0];
    /* the walls of the stage, as boxes on the ground, whose tops stand over the lamps */
    private int walls;
    /* for each fan this tick, the walls near enough its lamp and taller than it */
    private int[][] wallsNear = new int[0][];
    private int[] wallsNearCount = new int[0];
    private float[] wallMinX = new float[0];
    private float[] wallMaxX = new float[0];
    private float[] wallMinZ = new float[0];
    private float[] wallMaxZ = new float[0];
    private float[] wallTop = new float[0];
    /* each fan as kept for drawing: its quads' corners (in the world, and in the car's frame) and coverage */
    int[] quads = new int[0];
    float[][] qx = new float[0][];
    float[][] qy = new float[0][];
    float[][] qz = new float[0][];
    private float[][] localX = new float[0][];
    private float[][] localY = new float[0][];
    private float[][] localZ = new float[0][];
    float[][] qCover = new float[0][];
    /** For the checks: how far each sector of each fan is lit (to its end or a blocker), and its middle angle. */
    float[][] sectorLit = new float[0][];
    float[][] sectorAngle = new float[0][];
    int[] sectors = new int[0];
    /* each car's red glow, in the world and in the car's frame */
    float[][] rx = new float[0][];
    float[][] ry = new float[0][];
    float[][] rz = new float[0][];
    private float[][] rearX = new float[0][];
    private float[][] rearY = new float[0][];
    private float[][] rearZ = new float[0][];
    float[] rearCover = new float[0];
    boolean[] rear = new boolean[0];
    /* a car in a beam: how brightly lit */
    float[] litLevel = new float[0];
    /* each car's faces' share of that light, worked out for the cars lit */
    private float[][] faceLight = new float[0][];
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final FaceLight facing = new FaceLight();
    private final float[] angles = new float[MOST_SECTORS + 2];
    private final float[] edgeT = new float[MOST_EDGES];
    private final float[] edgeA = new float[2 * MOST_EDGES];
    private final float[] cx = new float[4];
    private final float[] cy = new float[4];
    private final float[] cz = new float[4];
    private final float[] dx3 = new float[4];
    private final float[] dy3 = new float[4];
    private final float[] dz3 = new float[4];
    private final float[] lx3 = new float[4];
    private final float[] ly3 = new float[4];
    private final float[] lz3 = new float[4];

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
        int fans = cars * FANS;
        originX = new float[fans];
        originZ = new float[fans];
        noseX = new float[cars];
        noseZ = new float[cars];
        frames = new CarFrame[cars];
        carX = new float[cars];
        carZ = new float[cars];
        carR = new float[cars];
        quads = new int[fans];
        int corners = MOST_SECTORS * (BAND.length - 1) * 4;
        qx = new float[fans][corners];
        qy = new float[fans][corners];
        qz = new float[fans][corners];
        localX = new float[fans][corners];
        localY = new float[fans][corners];
        localZ = new float[fans][corners];
        qCover = new float[fans][MOST_SECTORS * (BAND.length - 1)];
        sectorLit = new float[fans][MOST_SECTORS];
        sectorAngle = new float[fans][MOST_SECTORS];
        sectors = new int[fans];
        rx = new float[cars][GLOW_CORNERS];
        ry = new float[cars][GLOW_CORNERS];
        rz = new float[cars][GLOW_CORNERS];
        rearX = new float[cars][GLOW_CORNERS];
        rearY = new float[cars][GLOW_CORNERS];
        rearZ = new float[cars][GLOW_CORNERS];
        rearCover = new float[cars];
        rear = new boolean[cars];
        litLevel = new float[cars];
        faceLight = new float[cars][];
        for (int c = 0; c < cars; c++) {
            frames[c] = new CarFrame();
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
        wallsNear = new int[fans][r.pieces];
        wallsNearCount = new int[fans];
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
            braking[c] = tails[c] && (RealismFeature.FEATURE.brakeLampsLit(c) || r.braking(c));
            frames[c].of(r, c);
            for (int k = 0; k < CarLamps.LAMPS; k++) {
                int at = (c * CarLamps.LAMPS + k) * 3;
                frames[c].toWorld(lampLocal[at], lampLocal[at + 1], lampLocal[at + 2], p);
                lamp[at] = p[0];
                lamp[at + 1] = p[1];
                lamp[at + 2] = p[2];
            }
            frames[c].toWorld(0F, 0F, 0F, q);
            frames[c].toWorld(0F, 0F, 100F, p);
            float lx = p[0] - q[0];
            float lz = p[2] - q[2];
            float level = (float) Math.sqrt(lx * lx + lz * lz);
            noseX[c] = level > 1e-3F ? lx / level : 0F;
            noseZ[c] = level > 1e-3F ? lz / level : 1F;
            carX[c] = r.x[c];
            carZ[c] = r.z[c];
            carR[c] = Math.max(20F, r.radius[c] * 0.5F);
            onGround[c] = alive && standsOnGround(r, c);
        }
        for (int c = 0; c < cars; c++) {
            rear[c] = false;
            litLevel[c] = 0F;
            for (int s = 0; s < FANS; s++) {
                int f = c * FANS + s;
                quads[f] = 0;
                sectors[f] = 0;
                if (heads[c] && onGround[c]) {
                    fan(c, f, s);
                }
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

    /**
     * Fan {@code f}, of car {@code c}'s headlamp {@code side} (0 left, 1
     * right): sectors cut at each blocker's silhouette, each lit to the
     * nearest blocker on its middle.
     */
    private void fan(int c, int f, int side) {
        int h = (c * CarLamps.LAMPS + side) * 3;
        float ox = lamp[h];
        float oz = lamp[h + 2];
        float lampY = lamp[h + 1];
        originX[f] = ox;
        originZ[f] = oz;
        // the angles: an even grid, and each blocker's two silhouette angles inside the fan
        int m = 0;
        for (int k = 0; k <= SECTORS; k++) {
            angles[m++] = -HALF + 2F * HALF * k / SECTORS;
        }
        int edges = edges(c, f, ox, oz, lampY);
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
        float[] xs = qx[f];
        float[] ys = qy[f];
        float[] zs = qz[f];
        for (int j = 0; j + 1 < m; j++) {
            float a0 = angles[j];
            float a1 = angles[j + 1];
            if (a1 - a0 < 1e-4F) {
                continue;
            }
            float mid = (a0 + a1) / 2F;
            float lit = blocked(c, f, -1, ox, oz, mid);
            sectorAngle[f][sn] = mid;
            sectorLit[f][sn++] = lit;
            float d0x = turnX(c, a0);
            float d0z = turnZ(c, a0);
            float d1x = turnX(c, a1);
            float d1z = turnZ(c, a1);
            // the outer sectors a little fainter: the beam's edge
            float edge = 1F - 0.45F * Math.max(0F, (Math.abs(mid) - 0.6F * HALF) / (0.4F * HALF));
            // each side of the sector ends where its own ray is stopped too, so a wall's edge is followed exactly
            float lit0 = Math.min(lit, blocked(c, f, -1, ox, oz, a0));
            float lit1 = Math.min(lit, blocked(c, f, -1, ox, oz, a1));
            for (int b = 0; b < bands && BAND[b] < lit; b++) {
                int at = qn * 4;
                corner(xs, ys, zs, at, ox + d0x * Math.min(BAND[b], lit0), oz + d0z * Math.min(BAND[b], lit0));
                float far0 = Math.min(BAND[b + 1], lit0);
                float far1 = Math.min(BAND[b + 1], lit1);
                corner(xs, ys, zs, at + 1, ox + d0x * far0, oz + d0z * far0);
                corner(xs, ys, zs, at + 2, ox + d1x * far1, oz + d1z * far1);
                corner(xs, ys, zs, at + 3, ox + d1x * Math.min(BAND[b], lit1), oz + d1z * Math.min(BAND[b], lit1));
                float core = Math.abs(mid) < CORE && b < CORE_BANDS ? CORE_BRIGHTER : 1F;
                qCover[f][qn] = Math.min(0.75F, COVER[b] * edge * core);
                qn++;
            }
        }
        quads[f] = qn;
        sectors[f] = sn;
        frames[c].toCar(xs, ys, zs, qn * 4, localX[f], localY[f], localZ[f]);
    }

    /**
     * Car {@code c}'s red glow round its tail lights, on the ground: an egg reaching far behind, a little under the
     * car and beside it; its middle at full cover and a ring round it fainter.
     */
    private void glow(int c) {
        int t0 = (c * CarLamps.LAMPS + 2) * 3;
        int t1 = t0 + 3;
        float ox = (lamp[t0] + lamp[t1]) / 2F;
        float oz = (lamp[t0 + 2] + lamp[t1 + 2]) / 2F;
        float dx = lamp[t1] - lamp[t0];
        float dz = lamp[t1 + 2] - lamp[t0 + 2];
        float across = (float) Math.sqrt(dx * dx + dz * dz) / 2F + GLOW_SIDE;
        float[] xs = rx[c];
        float[] ys = ry[c];
        float[] zs = rz[c];
        for (int k = 0; k < GLOW_STEPS; k++) {
            float along = GLOW_COS[k] * (GLOW_COS[k] > 0F ? GLOW_FRONT : REAR);
            float side = GLOW_SIN[k] * across;
            float wx = noseX[c] * along - noseZ[c] * side;
            float wz = noseZ[c] * along + noseX[c] * side;
            corner(xs, ys, zs, k, ox + wx * CORE_SHARE, oz + wz * CORE_SHARE);
            corner(xs, ys, zs, k + GLOW_STEPS, ox + wx, oz + wz);
        }
        frames[c].toCar(xs, ys, zs, GLOW_CORNERS, rearX[c], rearY[c], rearZ[c]);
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
        return Weather.surface(x, z) - LIFT;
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
     * The silhouette angles of the blockers in car {@code c}'s fan
     * {@code f} into {@link #edgeA} (two each), the nearest first: the
     * other cars standing in it and the wall boxes' corners. How many
     * blockers.
     */
    private int edges(int c, int f, float ox, float oz, float lampY) {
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
        wallsNearCount[f] = 0;
        for (int w = 0; w < walls; w++) {
            if (wallTop[w] >= lampY) {
                continue; // lower than the lamps: the light goes over it
            }
            float mx = (wallMinX[w] + wallMaxX[w]) / 2F - ox;
            float mz = (wallMinZ[w] + wallMaxZ[w]) / 2F - oz;
            float reach = REACH + Math.max(wallMaxX[w] - wallMinX[w], wallMaxZ[w] - wallMinZ[w]);
            if (mx * mx + mz * mz > reach * reach) {
                continue; // too far to stop any of the light
            }
            wallsNear[f][wallsNearCount[f]++] = w;
            float least = Float.MAX_VALUE;
            float most = -Float.MAX_VALUE;
            float nearest = Float.MAX_VALUE;
            for (int k = 0; k < 4; k++) {
                float x = ((k & 1) == 0 ? wallMinX[w] : wallMaxX[w]) - ox;
                float z = ((k & 2) == 0 ? wallMinZ[w] : wallMaxZ[w]) - oz;
                float a = angleOf(c, x, z);
                least = Math.min(least, a);
                most = Math.max(most, a);
                nearest = Math.min(nearest, x * x + z * z);
            }
            if (most - least > Math.PI || most < -HALF || least > HALF) {
                continue; // round the lamps, or outside the fan
            }
            count = keep(count, (float) Math.sqrt(nearest), least, most);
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

    /** How far car {@code c}'s fan {@code f} reaches from {@code (ox, oz)} along angle {@code a}: to its end or the nearest blocker. */
    private float blocked(int c, int f, int skip, float ox, float oz, float a) {
        float dx = turnX(c, a);
        float dz = turnZ(c, a);
        float best = REACH;
        for (int o = 0; o < cars; o++) {
            if (o == c || o == skip) {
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
        // only the walls near enough this fan's lamp and taller than it (found by edges for the fan)
        int[] near = wallsNear[f];
        for (int k = 0; k < wallsNearCount[f]; k++) {
            float t = slab(ox, oz, dx, dz, near[k]);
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
        for (int f = 0; f < cars * FANS; f++) {
            int o = f / FANS;
            if (o == c || !heads[o] || !onGround[o]) {
                continue;
            }
            float vx = carX[c] - originX[f];
            float vz = carZ[c] - originZ[f];
            float d = (float) Math.sqrt(vx * vx + vz * vz);
            if (d < 1F || d > REACH) {
                continue;
            }
            float a = angleOf(o, vx, vz);
            if (Math.abs(a) > HALF) {
                continue;
            }
            // lit if nothing stands between: the light on that ray reaches the car's near side
            float reach = blocked(o, f, c, originX[f], originZ[f], a);
            if (reach < d - carR[c]) {
                continue;
            }
            float u = d / REACH;
            float level = (1F - u) * (1F - u) * (1F - 0.5F * Math.abs(a) / HALF);
            if (level > best) {
                best = level;
                from = f;
            }
        }
        litLevel[c] = best;
        float[] faces = faceLight[c];
        java.util.Arrays.fill(faces, 0F);
        if (from < 0 || faces.length == 0) {
            return;
        }
        // the brighter lamp's light: its own place
        int h = ((from / FANS) * CarLamps.LAMPS + from % FANS) * 3;
        facing.toward(r, c, lamp[h], lamp[h + 1], lamp[h + 2], best, faces);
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

    /** Which cars' fans, glows and glares the frame needs. */
    void queue(DrawQueue queue, int fanBase, int rearBase, int glareBase) {
        if (!lampsOn) {
            return;
        }
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        for (int c = 0; c < cars; c++) {
            float dx = carX[c] - eyeX;
            float dz = carZ[c] - eyeZ;
            if (dx * dx + dz * dz > SEEN * SEEN) {
                continue;
            }
            for (int f = c * FANS; f < (c + 1) * FANS; f++) {
                if (quads[f] > 0) {
                    queue.ground(fanBase + f);
                }
            }
            if (rear[c]) {
                queue.ground(rearBase + c);
            }
            if (heads[c] || tails[c]) {
                queue.after(c, glareBase + c);
            }
        }
    }

    /** Fan {@code f} (car {@code f / FANS}'s), as marks on the ground going with the car. */
    void drawFan(Canvas canvas, int f) {
        int c = f / FANS;
        float[] ys = qy[f];
        canvas.mark(true);
        for (int k = 0; k < quads[f]; k++) {
            int at = k * 4;
            for (int i = 0; i < 4; i++) {
                cx[i] = localX[f][at + i];
                cy[i] = localY[f][at + i];
                cz[i] = localZ[f][at + i];
                gy[i] = ys[at + i];
            }
            canvas.color(canvas.shown(HEAD_RGB, qx[f][at + 1], ys[at + 1], qz[f][at + 1]));
            canvas.dither(qCover[f][k]);
            canvas.onGround(c, cx, cy, cz, gy, 4);
        }
        canvas.mark(false);
    }

    private final float[] gy = new float[4];

    /** Car {@code c}'s red glow behind it: its middle, then the fainter ring round it piece by piece. */
    void drawRear(Canvas canvas, int c) {
        canvas.mark(true);
        canvas.color(canvas.shown(TAIL_RGB, rx[c][GLOW_STEPS / 2], ry[c][GLOW_STEPS / 2], rz[c][GLOW_STEPS / 2]));
        canvas.dither(rearCover[c]);
        canvas.onGround(c, rearX[c], rearY[c], rearZ[c], ry[c], GLOW_STEPS);
        canvas.dither(rearCover[c] * RING_COVER);
        for (int k = 0; k < GLOW_STEPS; k++) {
            int next = (k + 1) % GLOW_STEPS;
            ring(c, 0, k);
            ring(c, 1, next);
            ring(c, 2, next + GLOW_STEPS);
            ring(c, 3, k + GLOW_STEPS);
            canvas.onGround(c, cx, cy, cz, gy, 4);
        }
        canvas.mark(false);
    }

    /** Corner {@code i} of a piece of car {@code c}'s glow ring: its glow corner {@code at}. */
    private void ring(int c, int i, int at) {
        cx[i] = rearX[c][at];
        cy[i] = rearY[c][at];
        cz[i] = rearZ[c][at];
        gy[i] = ry[c][at];
    }

    /**
     * A small glare on each of car {@code c}'s lit lamps turned to the eye, white at the front and red behind:
     * on the car's body, so it stays on its lamp.
     */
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
            frames[c].toCar(dx3, dy3, dz3, 4, lx3, ly3, lz3);
            canvas.onBody(c, lx3, ly3, lz3, 4);
            canvas.glow(0F);
        }
    }
}
