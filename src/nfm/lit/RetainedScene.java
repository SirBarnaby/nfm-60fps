package nfm.lit;

import java.util.Arrays;

/**
 * A race scene recorded once per tick, then moved to each frame's moment.
 * <p>
 * Between two race ticks (53 ms) the presentation pass shows the race at
 * many moments, and running the game's whole 3D drawing code for every one
 * of them is most of what a frame costs. Instead the scene is drawn once per
 * tick, halfway through it, with the picture's edges widened so what comes
 * into view during the tick is there already. Every corner the game draws
 * is kept as a point: where it is on the car or in the world and how the
 * game places it ({@link Precise} works this out). For each frame those
 * points are placed again for the cars' and the camera's positions at that
 * moment ({@link FramePose}), with the same arithmetic as {@link Precise},
 * and written into the recorded scene's exact corners. What is drawn, in
 * which order and in which colour stays as the game decided it for the
 * tick, which is also how often the original decided it.
 * <p>
 * Kinds of point:
 * <ul>
 * <li>{@link #CAMERA}: fixed in the world, or moving with the camera divided
 * by some number (clouds and mountains), kept relative to the camera;
 * <li>{@link #CAR}: a corner of a car, turned by its wheels and the car;
 * <li>{@link #SHADOW}: a corner of a car's shadow on the ground;
 * <li>{@link #HORIZON}: the edge of a sky or ground band;
 * <li>{@link #SCREEN}: a corner the game worked out on screen only (dust,
 * sparks, a car breaking up), moved and scaled with the point it belongs to;
 * <li>{@link #MOVING}: a point moving through the world (an extra's
 * particle), placed where it is at the frame's moment;
 * <li>{@link #CAR_AT}: an offset from a car's middle that does not turn with
 * it (a marker over the car);
 * <li>{@link #TURNING}: a corner of a piece tumbling through the world,
 * moved with the piece's middle (a {@link #MOVING} point) and turned about
 * it by the frame's share of the piece's turn in a tick.
 * </ul>
 * Points are named in the recorded corners by {@link #handle} values, which
 * no real corner can have. Built on the game thread; once built, read by
 * whichever thread draws it.
 */
final class RetainedScene {

    static final int CAMERA = 0;
    static final int CAR = 1;
    static final int SHADOW = 2;
    static final int HORIZON = 3;
    static final int SCREEN = 4;
    /** A SCREEN corner that also knows where it was shown a tick ago (smooth effects). */
    static final int SCREEN_TRAIL = 5;
    /** A point moving through the world at a steady speed (an extra's particle), see {@link #moving}. */
    static final int MOVING = 7;
    /** An offset from a car's middle along the world's axes: follows the car, never turns with it (see {@link #carAt}). */
    static final int CAR_AT = 8;
    /** A corner of a tumbling piece, turned about its middle as it moves (see {@link #turning}). */
    static final int TURNING = 9;

    /** A CAR point's wheel height standing for "a body corner on springs" (it has no wheel): see carBody. */
    static final float BODY = 1.0e9F;

    private static final int STRIDE = 8;
    /* handles are floats near -1.3e30, the point's number in the low 23 bits */
    private static final int HANDLE_TAG = 0xF1800000;
    private static final int HANDLE_MASK = 0xFF800000;
    private static final int MAX_POINTS = 1 << 23;
    private static final float DEGREES = (float) (Math.PI / 180D);

    /** Where the scene was recorded: the moment the points are relative to. */
    final FramePose recorded = new FramePose();

    /* the projection, as it was when recording */
    private int cx;
    private int cy;
    private int cz;
    private float focus;
    /** How far from where effects were a tick ago to where they are now the frame being placed is. */
    private float trailShare = 1F;
    private float top;
    private float bottom;

    private int[] kinds = new int[4096];
    private float[] points = new float[STRIDE * 4096];
    private int pointCount;
    /* per polygon: where its exact x corners start in the scene's data, its corner count, its first code */
    private int[] polygons = new int[3 * 1024];
    private int polygonCount;
    /* per corner coordinate: point * 2 (+ 1 for y), or -1 to keep the recorded value */
    private int[] codes = new int[8192];
    private int codeCount;

    /* each point placed at the last moment prepared */
    private float[] placedX = new float[4096];
    private float[] placedY = new float[4096];
    private float[] placedZ = new float[4096];
    private int placedCount;

    /* the moment prepared, worked out once for all points */
    private float sinYaw;
    private float cosYaw = 1F;
    private float sinPitch;
    private float cosPitch = 1F;
    private float moveX;
    private float moveY;
    private float moveZ;
    private final float[] carX = new float[FramePose.SLOTS];
    private final float[] carY = new float[FramePose.SLOTS];
    private final float[] carZ = new float[FramePose.SLOTS];
    /* per car: sin and cos of roll, pitch, yaw, steering and wheel spin, then of its body's roll and pitch on its springs */
    private final float[][] carTurn = new float[FramePose.SLOTS][TURNS];
    private static final int TURNS = 14;
    /* per car: its body's pitch and roll on its springs (radians) and how far it is lowered, for the card */
    private final float[] bodyPitch = new float[FramePose.SLOTS];
    private final float[] bodyRoll = new float[FramePose.SLOTS];
    private final float[] bodyLow = new float[FramePose.SLOTS];
    /* how far a turning point's turn moves it, worked out for the point being placed */
    private final float[] turned = new float[3];

    /** The value standing for point {@code id} in a recorded corner. */
    static float handle(int id) {
        return Float.intBitsToFloat(HANDLE_TAG | id);
    }

    /** The point a recorded corner stands for, or -1 if it is a real value. */
    static int pointOf(float value) {
        int bits = Float.floatToRawIntBits(value);
        return (bits & HANDLE_MASK) == HANDLE_TAG ? bits & ~HANDLE_MASK : -1;
    }

    /** Starts a new recording at {@link #recorded}, with the projection as {@code Medium} has it now. */
    void begin() {
        pointCount = 0;
        polygonCount = 0;
        codeCount = 0;
        placedCount = 0;
        cx = Medium.cx;
        cy = Medium.cy;
        cz = Medium.cz;
        focus = Medium.focus_point;
        top = Medium.ih;
        bottom = Medium.h;
        prepare(recorded);
    }

    int points() {
        return pointCount;
    }

    int polygons() {
        return polygonCount;
    }

    /* ------------------------------------------------------------ recording */

    private int add(int kind, float a, float b, float c, float d, float e, float f, float g) {
        if (pointCount == MAX_POINTS) {
            throw new IllegalStateException("too many points in one scene");
        }
        if (pointCount == kinds.length) {
            kinds = Arrays.copyOf(kinds, pointCount * 2);
            points = Arrays.copyOf(points, pointCount * 2 * STRIDE);
        }
        int at = pointCount * STRIDE;
        kinds[pointCount] = kind;
        points[at] = a;
        points[at + 1] = b;
        points[at + 2] = c;
        points[at + 3] = d;
        points[at + 4] = e;
        points[at + 5] = f;
        points[at + 6] = g;
        return pointCount++;
    }

    /**
     * A point at {@code (x, y, z)} from the camera as recorded, before the
     * camera turns it, which moves with the camera divided by
     * {@code divisor} and is projected with {@code Utility.ys}'s near limit
     * {@code nearZ}.
     */
    int camera(float x, float y, float z, int divisor, int nearZ) {
        return add(CAMERA, x, y, z, 1F / divisor, nearZ, 0F, 0F);
    }

    /**
     * Corner {@code (x, y, z)} of car {@code slot} in its own frame
     * (already mirrored where the game mirrors it), on a wheel turning
     * about {@code (wx, wy, wz)} unless those are 0.
     */
    int car(int slot, float x, float y, float z, int wx, int wy, int wz) {
        int id = add(CAR, slot, x, y, z, wx, wy, wz);
        return id;
    }

    /**
     * Corner {@code (x, y, z)} of car {@code slot}'s body as its model has it, off its springs: each moment
     * bends it by that moment's body pose (FramePose's), rolled then pitched about the axles {@code axle} high
     * and lowered, as HandlingFeature.body does, before the car turns it.
     */
    int carBody(int slot, float x, float y, float z, float axle) {
        int id = add(CAR, slot, x, y, z, 0F, BODY, 0F);
        points[id * STRIDE + 7] = axle;
        return id;
    }

    /** A point {@code (x, y, z)} from car {@code slot}'s middle along the world's axes: it follows the car upright. */
    int carAt(int slot, float x, float y, float z) {
        return add(CAR_AT, slot, x, y, z, 0F, 0F, 0F);
    }

    /** Corner {@code (x, z)} of car {@code slot}'s shadow, laid on the ground {@code y} from the camera as recorded. */
    int shadow(int slot, float x, float y, float z, float groundY) {
        return add(SHADOW, slot, x, y, z, groundY, 0F, 0F);
    }

    /**
     * The edge of a sky or ground band: a level line {@code height} below
     * the camera as recorded and {@code depth} ahead, which follows the
     * camera up and down when {@code follows}.
     */
    int horizon(float height, int depth, boolean follows) {
        return add(HORIZON, height, depth, follows ? 1F : 0F, 0F, 0F, 0F, 0F);
    }

    /**
     * A point at {@code (x, y, z)} from the camera as recorded where it is
     * after the last real tick, moving {@code (vx, vy, vz)} a tick: each
     * frame puts it at its place at that moment, {@code base} being where
     * the last real tick is among the frames' shares (1, or 0 when the tick
     * ahead is shown, see GameSparker#renderAheadScene).
     */
    int moving(float x, float y, float z, float vx, float vy, float vz, float base) {
        return add(MOVING, x, y, z, vx, vy, vz, base);
    }

    /**
     * A corner of a tumbling piece, at {@code (x, y, z)} from the camera as
     * recorded where it is after the last real tick, turning about the
     * piece's middle {@code middle} (a {@link #moving} point, which also
     * gives how far the piece moves in a tick and where the last real tick
     * is) by {@code (tx, ty, tz)} a tick: about that axis, by its length in
     * radians. Each frame moves it with the middle and turns it about the
     * middle by that moment's share of the turn, so it goes round, not
     * straight across; at the last real tick it is exactly where it was
     * recorded.
     */
    int turning(int middle, float x, float y, float z, float tx, float ty, float tz) {
        return add(TURNING, middle, x, y, z, tx, ty, tz);
    }

    /**
     * How far turning {@code (rx, ry, rz)} by {@code share} of the turn
     * {@code (tx, ty, tz)} (about that axis, by its length in radians) moves
     * it, into {@code out}: exactly zero at no share or no turn. The card
     * works it out the same way (the projected vertex shader, kind 9).
     */
    static void turnedBy(float rx, float ry, float rz, float tx, float ty, float tz, float share, float[] out) {
        float wx = tx * share;
        float wy = ty * share;
        float wz = tz * share;
        float angle = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (angle == 0F) {
            out[0] = 0F;
            out[1] = 0F;
            out[2] = 0F;
            return;
        }
        float kx = wx / angle;
        float ky = wy / angle;
        float kz = wz / angle;
        float sin = (float) Math.sin(angle);
        float less = 1F - (float) Math.cos(angle);
        float along = kx * rx + ky * ry + kz * rz;
        // Rodrigues' turn, less the point itself: sin (k x r) + (1 - cos) (k (k . r) - r)
        out[0] = sin * (ky * rz - kz * ry) + less * (kx * along - rx);
        out[1] = sin * (kz * rx - kx * rz) + less * (ky * along - ry);
        out[2] = sin * (kx * ry - ky * rx) + less * (kz * along - rz);
    }

    /**
     * A corner the game put at {@code (x, y)} on screen, belonging to point
     * {@code anchor}: it keeps its place next to that point, nearer or
     * farther as the point is.
     */
    int screen(int anchor, float x, float y) {
        place(anchor);
        return add(SCREEN, anchor, x, y, placedX[anchor], placedY[anchor], placedZ[anchor], 0F);
    }

    /**
     * A corner as {@link #screen(int, float, float)} that was at
     * {@code (trailX, trailY)} a tick ago: each frame puts it the frame's
     * share of the way from there to {@code (x, y)}.
     */
    int screen(int anchor, float x, float y, float trailX, float trailY) {
        place(anchor);
        int id = add(SCREEN_TRAIL, anchor, x, y, placedX[anchor], placedY[anchor], placedZ[anchor], trailX);
        points[id * STRIDE + 7] = trailY;
        return id;
    }

    /**
     * The polygon whose exact corners start at {@code at} in the scene's
     * data, recorded as {@code ex/ey}: handles, or values kept as they are.
     */
    void polygon(int at, int n, float[] ex, float[] ey) {
        if (polygonCount * 3 == polygons.length) {
            polygons = Arrays.copyOf(polygons, polygons.length * 2);
        }
        if (codeCount + 2 * n > codes.length) {
            codes = Arrays.copyOf(codes, Math.max(codes.length * 2, codeCount + 2 * n));
        }
        int p = polygonCount++ * 3;
        polygons[p] = at;
        polygons[p + 1] = n;
        polygons[p + 2] = codeCount;
        for (int k = 0; k < n; k++) {
            int point = pointOf(ex[k]);
            codes[codeCount + k] = point < 0 ? -1 : point * 2;
        }
        for (int k = 0; k < n; k++) {
            int point = pointOf(ey[k]);
            codes[codeCount + n + k] = point < 0 ? -1 : point * 2 + 1;
        }
        codeCount += 2 * n;
    }

    /* ---------------------------------------------- placing on the card */

    /** Hands the recording to {@code out}, for the graphics card to place its points (no copy). */
    void export(nfm.lit.gpu.ScenePoints out) {
        out.kinds = kinds;
        out.points = points;
        out.pointCount = pointCount;
        out.polygons = polygons;
        out.polygonCount = polygonCount;
        out.codes = codes;
    }

    /**
     * Works out what the points share at moment {@code pose}, as
     * {@link #realize} does, into {@code out}'s constants for the card,
     * instead of placing every point here.
     */
    void frameConstants(FramePose pose, nfm.lit.gpu.ScenePoints out) {
        prepare(pose);
        float[] c = out.camera;
        c[0] = cx;
        c[1] = cy;
        c[2] = cz;
        c[3] = focus;
        c[4] = sinYaw;
        c[5] = cosYaw;
        c[6] = sinPitch;
        c[7] = cosPitch;
        c[8] = moveX;
        c[9] = moveY;
        c[10] = moveZ;
        c[11] = trailShare;
        c[12] = top;
        c[13] = bottom;
        int slots = Math.min(pose.slots, nfm.lit.gpu.ScenePoints.CAR_SLOTS);
        float[] cars = out.cars;
        for (int s = 0; s < slots; s++) {
            int at = s * 16;
            float[] t = carTurn[s];
            cars[at] = carX[s];
            cars[at + 1] = carY[s];
            cars[at + 2] = carZ[s];
            System.arraycopy(t, 0, cars, at + 4, 8);
            cars[at + 12] = t[8];
            cars[at + 13] = t[9];
            cars[at + 3] = bodyPitch[s];
            cars[at + 14] = bodyRoll[s];
            cars[at + 15] = bodyLow[s];
        }
        out.carCount = slots;
    }

    /* -------------------------------------------------------------- placing */

    /**
     * Places every point for moment {@code pose} and writes the corners into
     * {@code data}, the recorded scene's commands.
     */
    void realize(FramePose pose, int[] data) {
        realize(pose, data, 0);
    }

    /**
     * As {@link #realize(FramePose, int[])}, for the recorded commands copied
     * into {@code data} from {@code base} on (a split-screen pane's, joined
     * with the other's, see SceneRecorder#panes).
     */
    void realize(FramePose pose, int[] data, int base) {
        prepare(pose);
        for (int id = 0; id < pointCount; id++) {
            place(id);
        }
        for (int p = 0; p < polygonCount * 3; p += 3) {
            int at = base + polygons[p];
            int n2 = polygons[p + 1] * 2;
            int code = polygons[p + 2];
            for (int k = 0; k < n2; k++) {
                int c = codes[code + k];
                if (c >= 0) {
                    float v = (c & 1) == 0 ? placedX[c >> 1] : placedY[c >> 1];
                    data[at + k] = Float.floatToRawIntBits(v);
                }
            }
        }
    }

    /** A probe for {@link #probe}, made once. */
    private Probe probe;

    /**
     * Places single points of the scene at the two ends of {@code span}'s
     * frames, for the card's check of the polygons it cuts in bands: where
     * they start, and as far on as they may carry the motion. Uses the
     * scene's own placing, which is scratch once the scene is realized; good
     * until the scene is realized, recorded or placed again.
     */
    Probe probe(PoseSpan span) {
        if (probe == null) {
            probe = new Probe();
        }
        probe.reset(span);
        return probe;
    }

    /** See {@link #probe}: each end worked out once, each point placed when asked for. */
    final class Probe implements nfm.lit.gpu.ScenePoints.Probe {
        private final FramePose[] ends = { new FramePose(), new FramePose() };
        private final float[][] moments = new float[2][MOMENT_FLOATS];
        private int loaded = -1;

        private void reset(PoseSpan span) {
            span.at(0F, ends[0]);
            span.at(1F + PoseSpan.MAX_CARRY_ON, ends[1]);
            for (int e = 0; e < 2; e++) {
                prepare(ends[e]);
                saveMoment(moments[e], ends[e].slots);
            }
            loaded = -1;
        }

        @Override
        public void place(int end, int id, float[] xy) {
            if (loaded != end) {
                loadMoment(moments[end], ends[end].slots);
                loaded = end;
            }
            placeWithAnchor(id);
            xy[0] = placedX[id];
            xy[1] = placedY[id];
        }

        /** Places point {@code id}, and first the point a screen point is placed from. */
        private void placeWithAnchor(int id) {
            if (kinds[id] == SCREEN || kinds[id] == SCREEN_TRAIL) {
                placeWithAnchor((int) points[id * STRIDE]);
            }
            placeOne(id);
        }
    }

    /** Floats {@link #saveMoment} keeps: what all points share at a moment, then these for each car. */
    private static final int PER_CAR = 3 + TURNS + 3;
    private static final int MOMENT_FLOATS = 8 + PER_CAR * FramePose.SLOTS;

    /** Keeps what {@link #prepare} worked out for a moment with {@code slots} cars. */
    private void saveMoment(float[] m, int slots) {
        m[0] = trailShare;
        m[1] = sinYaw;
        m[2] = cosYaw;
        m[3] = sinPitch;
        m[4] = cosPitch;
        m[5] = moveX;
        m[6] = moveY;
        m[7] = moveZ;
        for (int s = 0, at = 8; s < slots; s++, at += PER_CAR) {
            m[at] = carX[s];
            m[at + 1] = carY[s];
            m[at + 2] = carZ[s];
            System.arraycopy(carTurn[s], 0, m, at + 3, TURNS);
            m[at + 3 + TURNS] = bodyPitch[s];
            m[at + 4 + TURNS] = bodyRoll[s];
            m[at + 5 + TURNS] = bodyLow[s];
        }
    }

    /** Puts back what {@link #saveMoment} kept. */
    private void loadMoment(float[] m, int slots) {
        trailShare = m[0];
        sinYaw = m[1];
        cosYaw = m[2];
        sinPitch = m[3];
        cosPitch = m[4];
        moveX = m[5];
        moveY = m[6];
        moveZ = m[7];
        for (int s = 0, at = 8; s < slots; s++, at += PER_CAR) {
            carX[s] = m[at];
            carY[s] = m[at + 1];
            carZ[s] = m[at + 2];
            System.arraycopy(m, at + 3, carTurn[s], 0, TURNS);
            bodyPitch[s] = m[at + 3 + TURNS];
            bodyRoll[s] = m[at + 4 + TURNS];
            bodyLow[s] = m[at + 5 + TURNS];
        }
    }

    /** Works out what all points share at moment {@code pose}; the points are then placed in order. */
    private void prepare(FramePose pose) {
        trailShare = Math.max(0F, Math.min(1.25F, pose.alpha));
        float yaw = pose.camXZ * DEGREES;
        float pitch = pose.camZY * DEGREES;
        sinYaw = (float) Math.sin(yaw);
        cosYaw = (float) Math.cos(yaw);
        sinPitch = (float) Math.sin(pitch);
        cosPitch = (float) Math.cos(pitch);
        moveX = (float) (recorded.camX - pose.camX);
        moveY = (float) (recorded.camY - pose.camY);
        moveZ = (float) (recorded.camZ - pose.camZ);
        for (int s = 0; s < pose.slots; s++) {
            carX[s] = (float) (pose.x[s] - pose.camX);
            carY[s] = (float) (pose.y[s] - pose.camY);
            carZ[s] = (float) (pose.z[s] - pose.camZ);
            float[] t = carTurn[s];
            angle(t, 0, pose.xy[s]);
            angle(t, 2, pose.zy[s]);
            angle(t, 4, pose.xz[s]);
            angle(t, 6, pose.wxz[s]);
            angle(t, 8, pose.wzy[s]);
            angle(t, 10, pose.bodyRoll[s]);
            angle(t, 12, pose.bodyPitch[s]);
            bodyPitch[s] = pose.bodyPitch[s] * DEGREES;
            bodyRoll[s] = pose.bodyRoll[s] * DEGREES;
            bodyLow[s] = pose.bodyLow[s];
        }
        if (placedX.length < pointCount) {
            int size = Math.max(pointCount, placedX.length * 2);
            placedX = new float[size];
            placedY = new float[size];
            placedZ = new float[size];
        }
        placedCount = 0;
    }

    private static void angle(float[] t, int at, float degrees) {
        float r = degrees * DEGREES;
        t[at] = (float) Math.sin(r);
        t[at + 1] = (float) Math.cos(r);
    }

    /** Places point {@code id} (and, while recording, every point before it not yet placed). */
    private void place(int id) {
        if (placedX.length <= id) {
            int size = Math.max(id + 1, placedX.length * 2);
            placedX = Arrays.copyOf(placedX, size);
            placedY = Arrays.copyOf(placedY, size);
            placedZ = Arrays.copyOf(placedZ, size);
        }
        while (placedCount <= id) {
            placeOne(placedCount++);
        }
    }

    private void placeOne(int id) {
        int at = id * STRIDE;
        float[] p = points;
        switch (kinds[id]) {
            case CAMERA -> {
                float move = p[at + 3];
                project(id, p[at] + moveX * move, p[at + 1] + moveY * move, p[at + 2] + moveZ * move, p[at + 4]);
            }
            case CAR -> {
                int slot = (int) p[at];
                float[] t = carTurn[slot];
                float x = p[at + 1];
                float y = p[at + 2];
                float z = p[at + 3];
                float wx = p[at + 4];
                float wy = p[at + 5];
                float wz = p[at + 6];
                if (wy == BODY && wx == 0F && wz == 0F) {
                    // a body corner on its springs: rolled, then pitched, about the axles, then lowered
                    float axle = p[at + 7];
                    float py = y - axle;
                    float rx = x * t[11] - py * t[10];
                    float ry = x * t[10] + py * t[11];
                    x = rx;
                    y = ry * t[13] - z * t[12] + axle + bodyLow[slot];
                    z = ry * t[12] + z * t[13];
                }
                if (wz != 0F) { // the wheel's spin about its axle
                    float da = y - wy;
                    float db = z - wz;
                    y = wy + da * t[9] - db * t[8];
                    z = wz + da * t[8] + db * t[9];
                }
                if (wx != 0F) { // steering
                    float da = x - wx;
                    float db = z - wz;
                    x = wx + da * t[7] - db * t[6];
                    z = wz + da * t[6] + db * t[7];
                }
                float x1 = x * t[1] - y * t[0]; // roll
                float y1 = x * t[0] + y * t[1];
                float y2 = y1 * t[3] - z * t[2]; // pitch
                float z2 = y1 * t[2] + z * t[3];
                float x3 = x1 * t[5] - z2 * t[4]; // yaw
                float z3 = x1 * t[4] + z2 * t[5];
                project(id, x3 + carX[slot], y2 + carY[slot], z3 + carZ[slot], cz);
            }
            case SHADOW -> {
                int slot = (int) p[at];
                float[] t = carTurn[slot];
                float x = p[at + 1];
                float y = p[at + 2];
                float z = p[at + 3];
                float x1 = x * t[1] - y * t[0];
                float y1 = x * t[0] + y * t[1];
                float z2 = y1 * t[2] + z * t[3];
                float x3 = x1 * t[5] - z2 * t[4];
                float z3 = x1 * t[4] + z2 * t[5];
                project(id, x3 + carX[slot], p[at + 4] + moveY, z3 + carZ[slot], cz);
            }
            case CAR_AT -> {
                int slot = (int) p[at];
                project(id, p[at + 1] + carX[slot], p[at + 2] + carY[slot], p[at + 3] + carZ[slot], cz);
            }
            case HORIZON -> {
                float height = p[at] + (p[at + 2] != 0F ? moveY : 0F);
                float dy = height - cy;
                float dz = p[at + 1] - cz;
                float y = cy + dy * cosPitch - dz * sinPitch;
                float z = cz + dy * sinPitch + dz * cosPitch;
                float zy = Math.max(z, 10F);
                float screen = (zy - focus) * (cy - y) / zy + y;
                placedX[id] = 0F;
                placedY[id] = Math.max(top, Math.min(bottom, screen));
                placedZ[id] = z;
            }
            case MOVING -> {
                float s = trailShare - p[at + 6];
                project(id, p[at] + p[at + 3] * s + moveX, p[at + 1] + p[at + 4] * s + moveY,
                        p[at + 2] + p[at + 5] * s + moveZ, cz);
            }
            case TURNING -> {
                int middle = (int) p[at] * STRIDE;
                float s = trailShare - p[middle + 6];
                float x = p[at + 1] + p[middle + 3] * s + moveX;
                float y = p[at + 2] + p[middle + 4] * s + moveY;
                float z = p[at + 3] + p[middle + 5] * s + moveZ;
                if (s != 0F) {
                    turnedBy(p[at + 1] - p[middle], p[at + 2] - p[middle + 1], p[at + 3] - p[middle + 2], p[at + 4],
                            p[at + 5], p[at + 6], s, turned);
                    x += turned[0];
                    y += turned[1];
                    z += turned[2];
                }
                project(id, x, y, z, cz);
            }
            case SCREEN, SCREEN_TRAIL -> {
                int anchor = (int) p[at];
                float x = p[at + 1];
                float y = p[at + 2];
                if (kinds[id] == SCREEN_TRAIL) {
                    x = p[at + 6] + (x - p[at + 6]) * trailShare;
                    y = p[at + 7] + (y - p[at + 7]) * trailShare;
                }
                float recordedZ = p[at + 5];
                float z = placedZ[anchor];
                if (recordedZ < 10F || z < 10F) {
                    placedX[id] = x; // behind the camera: left where it was
                    placedY[id] = y;
                } else {
                    float scale = Math.max(recordedZ, cz) / Math.max(z, cz);
                    placedX[id] = placedX[anchor] + (x - p[at + 3]) * scale;
                    placedY[id] = placedY[anchor] + (y - p[at + 4]) * scale;
                }
                placedZ[id] = z;
            }
            default -> throw new IllegalStateException("point kind " + kinds[id]);
        }
    }

    /** Turns by the camera and projects like {@code Utility.xs/ys}, as {@code Precise.project} does. */
    private void project(int id, float px, float py, float pz, float nearZ) {
        float dx = px - cx;
        float dz = pz - cz;
        float x = cx + dx * cosYaw - dz * sinYaw;
        float z = cz + dx * sinYaw + dz * cosYaw;
        float dy = py - cy;
        dz = z - cz;
        float y = cy + dy * cosPitch - dz * sinPitch;
        z = cz + dy * sinPitch + dz * cosPitch;
        float zx = Math.max(z, cz);
        float zy = Math.max(z, nearZ);
        placedX[id] = (zx - focus) * (cx - x) / zx + x;
        placedY[id] = (zy - focus) * (cy - y) / zy + y;
        placedZ[id] = z;
    }
}
