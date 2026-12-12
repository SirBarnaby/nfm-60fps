package nfm.lit.features;

/**
 * A canvas for the extras' checks: it draws nothing and counts what would
 * be drawn, so a check can tell that a feature draws, and how much.
 */
public final class CheckCanvas implements Canvas {

    public int polygons;
    public int corners;
    public int lastColor;
    public float lastCoverage = 1F;
    public float maxGlow;
    public int moving;
    /** Polygons drawn tumbling (turning), also counted as {@link #moving}. */
    public int turning;
    public int onCar;
    /** Polygons drawn following a car upright (atCar). */
    public int atCar;
    public int onWheel;
    /** Polygons drawn on a car's body (onBody) and on the ground going with a car (onGround). */
    public int onBody;
    public int onGround;
    /**
     * The race the cars are in, or null: while set, what is drawn in a car's
     * own frame ({@link #onCar}, {@link #onBody}, {@link #onGround}) is kept
     * and measured in the world, where the car is after the tick.
     */
    public RaceView race;
    private final float[] wx = new float[MAX_CORNERS];
    private final float[] wy = new float[MAX_CORNERS];
    private final float[] wz = new float[MAX_CORNERS];
    private final float[] out = new float[3];
    /** Polygons drawn in each colour since the last reset. */
    public final java.util.Map<Integer, Integer> colors = new java.util.HashMap<>();
    /** The widest polygon drawn in each colour since the last reset: the farthest two of its corners apart. */
    public final java.util.Map<Integer, Float> spans = new java.util.HashMap<>();

    /** While true, every polygon's corners are kept in {@link #kept} (x, y, z of each in turn) with its colour in {@link #keptColor}. */
    public boolean keeping;
    public final java.util.List<float[]> kept = new java.util.ArrayList<>();
    public final java.util.List<Integer> keptColor = new java.util.ArrayList<>();
    public final java.util.List<Float> keptGlow = new java.util.ArrayList<>();
    /** How much of each pixel each kept polygon covers ({@link #dither}), and whether it was drawn moving. */
    public final java.util.List<Float> keptCoverage = new java.util.ArrayList<>();
    public final java.util.List<Boolean> keptMoving = new java.util.ArrayList<>();
    /** Whether each kept polygon was drawn as a mark ({@link Canvas#mark}). */
    public final java.util.List<Boolean> keptMark = new java.util.ArrayList<>();
    /** Whether the next polygons are marks, and how many polygons were drawn as marks. */
    public boolean marking;
    public int marks;
    /**
     * For each kept polygon drawn tumbling, how it moves: its middle, how far that moves in a tick and its turn
     * in a tick ({@link Canvas#turning}); null for any other polygon.
     */
    public final java.util.List<float[]> keptTurn = new java.util.ArrayList<>();
    /** For each kept polygon drawn moving, each corner's move a tick (x, y, z of each in turn); null for any other. */
    public final java.util.List<float[]> keptMove = new java.util.ArrayList<>();
    private float glowNow;

    public void reset() {
        kept.clear();
        keptColor.clear();
        keptGlow.clear();
        keptCoverage.clear();
        keptMoving.clear();
        keptMark.clear();
        keptTurn.clear();
        keptMove.clear();
        marks = 0;
        glowNow = 0F;
        polygons = 0;
        corners = 0;
        moving = 0;
        turning = 0;
        onCar = 0;
        atCar = 0;
        onWheel = 0;
        onBody = 0;
        onGround = 0;
        onScreen = 0;
        screenArea = 0F;
        maxGlow = 0F;
        colors.clear();
        spans.clear();
    }

    /** How wide the widest polygon drawn in colour {@code rgb} since the last reset is; 0 if none. */
    public float span(int rgb) {
        return spans.getOrDefault(rgb, 0F);
    }

    /** Polygons drawn in colour {@code rgb} since the last reset. */
    public int drawn(int rgb) {
        return colors.getOrDefault(rgb, 0);
    }

    @Override
    public void color(int rgb) {
        lastColor = rgb;
    }

    @Override
    public int fog(int rgb, float x, float y, float z) {
        return rgb;
    }

    @Override
    public int shown(int rgb, float x, float y, float z) {
        return rgb;
    }

    @Override
    public void dither(float coverage) {
        lastCoverage = coverage;
    }

    @Override
    public void mark(boolean on) {
        marking = on;
    }

    @Override
    public void glow(float level) {
        maxGlow = Math.max(maxGlow, level);
        glowNow = level;
    }

    @Override
    public void world(float[] x, float[] y, float[] z, int n) {
        count(x, y, z, n);
    }

    @Override
    public void moving(float[] x, float[] y, float[] z, float vx, float vy, float vz, int n) {
        count(x, y, z, n, true);
        if (keeping) {
            float[] m = new float[n * 3];
            for (int i = 0; i < n; i++) {
                m[i * 3] = vx;
                m[i * 3 + 1] = vy;
                m[i * 3 + 2] = vz;
            }
            keptMove.set(keptMove.size() - 1, m);
        }
        moving++;
    }

    @Override
    public void moving(float[] x, float[] y, float[] z, float[] vx, float[] vy, float[] vz, int n) {
        count(x, y, z, n, true);
        if (keeping) {
            float[] m = new float[n * 3];
            for (int i = 0; i < n; i++) {
                m[i * 3] = vx[i];
                m[i * 3 + 1] = vy[i];
                m[i * 3 + 2] = vz[i];
            }
            keptMove.set(keptMove.size() - 1, m);
        }
        moving++;
    }

    @Override
    public void turning(float[] x, float[] y, float[] z, float midX, float midY, float midZ, float vx, float vy,
            float vz, float tx, float ty, float tz, int n) {
        count(x, y, z, n, true);
        if (keeping) {
            keptTurn.set(keptTurn.size() - 1, new float[] {midX, midY, midZ, vx, vy, vz, tx, ty, tz});
        }
        moving++;
        turning++;
    }

    /** Polygons fixed on the picture since the last reset, and how much of the picture they cover together (overlaps counted twice). */
    public int onScreen;
    public float screenArea;

    @Override
    public void screen(float[] x, float[] y, int n) {
        float twice = 0F;
        for (int k = 0; k < n; k++) {
            int next = (k + 1) % n;
            twice += x[k] * y[next] - x[next] * y[k];
        }
        screenArea += Math.abs(twice) / 2F;
        onScreen++;
        polygons++;
        corners += n;
        colors.merge(lastColor, 1, Integer::sum);
    }

    @Override
    public void atCar(int car, float[] x, float[] y, float[] z, int n) {
        count(x, y, z, n);
        atCar++;
    }

    @Override
    public void onCar(int car, float[] x, float[] y, float[] z, int n) {
        countOnCar(car, x, y, z, null, n);
        onCar++;
    }

    @Override
    public void onBody(int car, float[] x, float[] y, float[] z, int n) {
        countOnCar(car, x, y, z, null, n);
        onBody++;
    }

    @Override
    public void onGround(int car, float[] x, float[] y, float[] z, float[] groundY, int n) {
        countOnCar(car, x, y, z, groundY, n);
        onGround++;
    }

    /** Counts corners given in car {@code car}'s frame: in the world where {@link #race} is given, else as they are. */
    private void countOnCar(int car, float[] x, float[] y, float[] z, float[] groundY, int n) {
        if (race != null && toWorld(car, x, y, z, groundY, n)) {
            count(wx, wy, wz, n, true);
        } else {
            count(x, groundY != null ? groundY : y, z, n);
        }
    }

    /** The corners of car {@code car}'s own frame in the world, at the heights {@code groundY} if given; false if no such car. */
    private boolean toWorld(int car, float[] x, float[] y, float[] z, float[] groundY, int n) {
        if (car < 0 || car >= race.cars || n > MAX_CORNERS) {
            return false;
        }
        for (int k = 0; k < n; k++) {
            race.toWorld(car, x[k], y[k], z[k], out);
            wx[k] = out[0];
            wy[k] = groundY != null ? groundY[k] : out[1];
            wz[k] = out[2];
        }
        return true;
    }

    @Override
    public void onWheel(int car, float[] x, float[] y, float[] z, int n, int steerX, int hubY, int hubZ) {
        count(x, y, z, n);
        onWheel++;
    }

    private void count(float[] x, float[] y, float[] z, int n) {
        count(x, y, z, n, false);
    }

    private void count(float[] x, float[] y, float[] z, int n, boolean moves) {
        polygons++;
        marks += marking ? 1 : 0;
        corners += n;
        if (keeping) {
            float[] c = new float[n * 3];
            for (int i = 0; i < n; i++) {
                c[i * 3] = x[i];
                c[i * 3 + 1] = y[i];
                c[i * 3 + 2] = z[i];
            }
            kept.add(c);
            keptColor.add(lastColor);
            keptGlow.add(glowNow);
            keptCoverage.add(lastCoverage);
            keptMoving.add(moves);
            keptMark.add(marking);
            keptTurn.add(null);
            keptMove.add(null);
        }
        colors.merge(lastColor, 1, Integer::sum);
        float widest = 0F;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                float dx = x[i] - x[j];
                float dy = y[i] - y[j];
                float dz = z[i] - z[j];
                widest = Math.max(widest, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        spans.merge(lastColor, widest, Math::max);
    }

    /** Queues and draws everything {@code feature} draws in a frame seen from {@code (x, y, z)}; returns the polygons. */
    public int frame(Feature feature, float x, float y, float z, int tick) {
        return frame(feature::queue, (f, item) -> feature.draw(this, item), x, y, z, tick);
    }

    /** Queues and draws the pieces that stay ({@link Strewn#RACE}) as a frame seen from {@code (x, y, z)} would; returns the polygons. */
    public int frameStrewn(float x, float y, float z, int tick) {
        return frame(Strewn.RACE::queue, (f, item) -> Strewn.RACE.draw(this, item), x, y, z, tick);
    }

    private int frame(java.util.function.Consumer<DrawQueue> queuer, DrawQueue.Drawer drawer, float x, float y,
            float z, int tick) {
        DrawQueue queue = new DrawQueue();
        queue.begin(x, y, z, tick);
        queue.owner(0);
        queuer.accept(queue);
        queue.sort();
        reset();
        queue.before(Integer.MAX_VALUE, false, drawer);
        for (int car = 0; car < 16; car++) {
            queue.after(car, drawer);
        }
        queue.end(drawer);
        return polygons;
    }
}
