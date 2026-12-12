package nfm.lit.features;

import java.util.Arrays;

/**
 * Where in the game's back-to-front drawing each thing a feature draws goes.
 * <p>
 * The game has no depth buffer: it sorts its objects by a distance from the
 * camera and draws the farthest first. Flat road pieces count as much
 * farther than anything else, so they are all drawn first, as a ground
 * layer. A feature queues each thing it draws as one of:
 * <ul>
 * <li>{@link #ground}: on the road, drawn right after the flat road pieces,
 * under every ramp, tree and car;
 * <li>{@link #at}: at a point in the world, drawn just before the first
 * object nearer than it, so what is in front covers it;
 * <li>{@link #after}: on a car, drawn right after that car ({@link #afterFirst}: before the others there);
 * <li>{@link #within}: part of a car, drawn among that car's own polygons by
 * how far it is from the eye, so the car covers it as it covers its own
 * parts ({@link #near}: that for whatever lies next to a car, else {@link #at}).
 * </ul>
 * The game fills it once per frame drawn and merges it into its own order;
 * nothing is allocated once its arrays have grown.
 */
public final class DrawQueue {

    private static final int GROUND = 0;
    private static final int DEPTH = 1;
    private static final int AFTER = 2;
    private static final int AFTER_FIRST = 3;
    private static final int WITHIN = 4;
    /** No item is left to draw within the car ({@link #within(int)}). */
    public static final int NONE = Integer.MIN_VALUE;

    /** Draws item {@code item} of feature {@code feature}. */
    public interface Drawer {
        void draw(int feature, int item);
    }

    private int[] owner = new int[256];
    private int[] items = new int[256];
    private int[] kinds = new int[256];
    /** The depth of a DEPTH item, the car of an AFTER one. */
    private int[] where = new int[256];
    private int count;
    private long[] order = new long[256];
    private int depthCount;
    private int nextDepth;
    private boolean groundDrawn;
    private int afterCount;
    /* the items within cars: each one's distance from the eye, and all of them by car, the farthest first */
    private int[] deep = new int[256];
    private long[] inCar = new long[64];
    private int withinCount;
    private int withinNext;
    private int withinEnd;
    private int withinCar = -1;
    /** The race drawn, for {@link #near}: where its cars are (null: none are known). */
    private RaceView race;

    /** The feature queuing now (its place in the list). */
    private int current;

    /* the camera's eye this frame, as the game measures distances from it */
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private int tick;
    private float share = 1F;
    private float frameShare = 1F;

    /** Empties the queue for a frame seen from {@code (eyeX, eyeY, eyeZ)}, {@code tick} real ticks into the race. */
    public void begin(float eyeX, float eyeY, float eyeZ, int tick) {
        begin(eyeX, eyeY, eyeZ, tick, 1F);
    }

    /** As {@link #begin(float, float, float, int)}, the frame drawn {@code share} of the way between ticks ({@link #share}). */
    public void begin(float eyeX, float eyeY, float eyeZ, int tick, float share) {
        begin(eyeX, eyeY, eyeZ, tick, share, share);
    }

    /**
     * As {@link #begin(float, float, float, int, float)}, with the frame's own share of the span it is drawn
     * in, {@code frameShare}: with run-ahead the extras are drawn at the last real tick ({@code share} 1) while
     * the frame moves on between it and the tick ahead.
     */
    public void begin(float eyeX, float eyeY, float eyeZ, int tick, float share, float frameShare) {
        this.share = share;
        this.frameShare = frameShare;
        count = 0;
        depthCount = 0;
        afterCount = 0;
        withinCount = 0;
        withinNext = 0;
        withinEnd = 0;
        withinCar = -1;
        groundDrawn = false;
        this.eyeX = eyeX;
        this.eyeY = eyeY;
        this.eyeZ = eyeZ;
        this.tick = tick;
        player = 0;
        yaw = 0F;
        pitch = 0F;
    }

    /* whose frame it is and where the camera looks, for what is drawn around the eye (the weather) */
    private int player;
    private float yaw;
    private float pitch;
    private float aspect = 16F / 9F;

    /**
     * After {@link #begin}: the frame is {@code player}'s (0, or 1 for
     * split screen's second), its camera turned {@code yaw} and tilted
     * {@code pitch} degrees as the game turns it, the picture
     * {@code aspect} times as wide as it is high.
     */
    public void view(int player, float yaw, float pitch, float aspect) {
        this.player = player;
        this.yaw = yaw;
        this.pitch = pitch;
        this.aspect = aspect;
        sideways = Float.NaN;
    }

    /** The player whose frame this is. */
    public int player() {
        return player;
    }

    /**
     * The way the camera looks into {@code out[0..2]}, and the picture's
     * right and down from there into {@code out[3..5]} and
     * {@code out[6..8]}, each one unit long.
     */
    public void look(float[] out) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        float sy = (float) Math.sin(y);
        float cy = (float) Math.cos(y);
        float sp = (float) Math.sin(p);
        float cp = (float) Math.cos(p);
        out[0] = sy * cp;
        out[1] = sp;
        out[2] = cy * cp;
        out[3] = cy;
        out[4] = 0F;
        out[5] = -sy;
        out[6] = -sy * sp;
        out[7] = cp;
        out[8] = -cy * sp;
    }

    /** How many times as wide as it is high the picture is. */
    public float aspect() {
        return aspect;
    }

    /* how far the picture and the margin kept about it reach to either side, per unit ahead; NaN if not told */
    private float sideways = Float.NaN;

    /**
     * After {@link #view}: the picture, with the margin kept about it for
     * the frames between ticks, reaches {@code sideways} units to either
     * side of the way the camera looks for each unit ahead (its half width
     * and the margin over the game's focus).
     */
    public void reach(float sideways) {
        this.sideways = sideways;
    }

    /** How far the picture reaches to either side per unit ahead ({@link #reach}); NaN if the game did not say. */
    public float sideways() {
        return sideways;
    }

    /** The feature that queues next (for the game). */
    public void owner(int feature) {
        current = feature;
    }

    /** Where the camera's eye is this frame. */
    public float eyeX() {
        return eyeX;
    }

    public float eyeY() {
        return eyeY;
    }

    public float eyeZ() {
        return eyeZ;
    }

    /** Real ticks since the race started. */
    public int tick() {
        return tick;
    }

    /** For the checks: items queued within the cars ({@link #within}, {@link #near}) since the frame began. */
    public int withinQueued() {
        return withinCount;
    }

    /**
     * How far the frame is from the tick before the last real one (0) to the
     * last (1), as the cars are drawn; 1 while run-ahead's tick is drawn,
     * where the last real tick is the latest an extra knows.
     */
    public float share() {
        return share;
    }

    /** The frame's own share of the span it is drawn in, 0 to 1 (see the six-argument {@code begin}). */
    public float frameShare() {
        return frameShare;
    }

    /**
     * True if this frame is drawn with run-ahead: the cars move on from the last real tick towards the tick
     * ahead, and a moving polygon is placed on from where it is given ({@link Canvas#moving}) by its move. A
     * thing that knows only where it was a tick ago and where it is now gives the first, so it is shown
     * between the two (a tick behind, smoothly) rather than guessed onwards and set right once a tick.
     */
    public boolean ahead() {
        return aheadFrame;
    }

    private boolean aheadFrame;

    /** Says whether the frame begun is drawn with run-ahead (see {@link #ahead}). */
    public void ahead(boolean on) {
        aheadFrame = on;
    }

    /** Item {@code item} lies on the road. */
    public void ground(int item) {
        add(GROUND, item, 0);
    }

    /** Item {@code item} is at world point {@code (x, y, z)}. */
    public void at(float x, float y, float z, int item) {
        add(DEPTH, item, depth(x, y, z));
        depthCount++;
    }

    /** Item {@code item} is on car {@code car}. */
    public void after(int car, int item) {
        add(AFTER, item, car);
        afterCount++;
    }

    /**
     * Item {@code item} is on car {@code car}, under what the extras draw
     * on it with {@link #after}: drawn right after the car, before those
     * (drops on a windscreen, under the dashboard drawn from the helmet).
     */
    public void afterFirst(int car, int item) {
        add(AFTER_FIRST, item, car);
        afterCount++;
    }

    /** The race whose frame this is (for the game): {@link #near} asks it where the cars are. */
    public void cars(RaceView race) {
        this.race = race;
    }

    /**
     * Item {@code item} is a part of car {@code car} at world point
     * {@code (x, y, z)}: drawn among the car's own polygons, right before
     * the first of them that is nearer the eye than the point, so the car
     * covers it exactly as it covers its own parts (a pipe behind the
     * tail, snow in a wheel arch, a lump lying under the car). With
     * {@code plane} 0 or more it is also never drawn before that polygon of
     * the car: what it stands on or comes out of.
     */
    public void within(int car, int plane, float x, float y, float z, int item) {
        float dx = eyeX - x;
        float dy = eyeY - y;
        float dz = eyeZ - z;
        int far = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (plane >= 0) {
            int on = Features.hooks().polygonDepth(car, plane);
            if (on > 0 && on <= far) {
                far = on - 1;
            }
        }
        add(WITHIN, item, car);
        if (deep.length < items.length) {
            deep = Arrays.copyOf(deep, items.length);
        }
        deep[count - 1] = Math.max(0, Math.min(0xfffff, far));
        withinCount++;
    }

    /**
     * Item {@code item} is at world point {@code (x, y, z)}, as with
     * {@link #at}; but where that is next to a car (within the car's
     * radius of its middle) it is drawn as a part of that car
     * ({@link #within}), so a thing lying under or against a car does not
     * show through it.
     */
    public void near(float x, float y, float z, int item) {
        RaceView r = race;
        if (r != null) {
            int best = -1;
            float bestFar = Float.MAX_VALUE;
            for (int c = 0; c < r.cars; c++) {
                float dx = r.x[c] - x;
                float dy = r.y[c] - y;
                float dz = r.z[c] - z;
                float far = dx * dx + dy * dy + dz * dz;
                float reach = r.radius[c] > 0 ? r.radius[c] : 150F;
                if (far < reach * reach && far < bestFar) {
                    best = c;
                    bestFar = far;
                }
            }
            if (best >= 0) {
                within(best, -1, x, y, z, item);
                return;
            }
        }
        at(x, y, z, item);
    }

    /** The game's distance measure of world point {@code (x, y, z)}: the square root of how far it is from the eye. */
    public int depth(float x, float y, float z) {
        float dx = eyeX - x;
        float dy = eyeY - y;
        float dz = eyeZ - z;
        return (int) Math.sqrt((int) Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private void add(int kind, int item, int at) {
        if (count == items.length) {
            int size = count * 2;
            owner = Arrays.copyOf(owner, size);
            items = Arrays.copyOf(items, size);
            kinds = Arrays.copyOf(kinds, size);
            where = Arrays.copyOf(where, size);
        }
        owner[count] = current;
        items[count] = item;
        kinds[count] = kind;
        where[count++] = at;
    }

    /** True if nothing was queued. */
    public boolean isEmpty() {
        return count == 0;
    }

    /* ------------------------------------------------------ for the game */

    /** Sorts the queue before the game's objects are drawn. */
    public void sort() {
        if (order.length < count) {
            order = new long[items.length];
        }
        int d = 0;
        for (int i = 0; i < count; i++) {
            if (kinds[i] == DEPTH) {
                // ascending by depth, then by when queued; walked backwards
                order[d++] = ((long) where[i] << 32) | (count - 1 - i);
            }
        }
        Arrays.sort(order, 0, d);
        nextDepth = d - 1;
        if (withinCount > 0) {
            if (inCar.length < withinCount) {
                inCar = new long[Math.max(withinCount, inCar.length * 2)];
            }
            int w = 0;
            for (int i = 0; i < count; i++) {
                if (kinds[i] == WITHIN) {
                    // by car, then the farthest first, then as queued
                    inCar[w++] = ((long) where[i] << 44) | ((long) (0xfffff - deep[i]) << 24) | i;
                }
            }
            Arrays.sort(inCar, 0, w);
        }
        withinCar = -1;
        withinNext = 0;
        withinEnd = 0;
    }

    /**
     * Before the game draws car {@code car}'s polygons: readies what was
     * queued {@link #within} it and returns how far from the eye the
     * farthest of it is, or {@link #NONE}. The game draws its polygons
     * farthest first and, before each, calls {@link #withinNext} while what
     * is returned is as far as that polygon or farther.
     */
    public int within(int car) {
        withinCar = car;
        withinNext = 0;
        withinEnd = 0;
        if (withinCount == 0) {
            return NONE;
        }
        int lo = 0;
        int hi = withinCount;
        long from = (long) car << 44;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (inCar[mid] < from) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        withinNext = lo;
        withinEnd = lo;
        while (withinEnd < withinCount && inCar[withinEnd] >>> 44 == car) {
            withinEnd++;
        }
        return withinNext < withinEnd ? 0xfffff - (int) (inCar[withinNext] >>> 24 & 0xfffff) : NONE;
    }

    /** Draws the farthest item left within the car readied; returns how far the next is, or {@link #NONE}. */
    public int withinNext(Drawer drawer) {
        if (withinNext >= withinEnd) {
            return NONE;
        }
        int i = (int) (inCar[withinNext++] & 0xffffff);
        drawer.draw(owner[i], items[i]);
        return withinNext < withinEnd ? 0xfffff - (int) (inCar[withinNext] >>> 24 & 0xfffff) : NONE;
    }

    /**
     * Before the game draws an object at distance {@code dist}: everything
     * queued farther away. A flat road piece ({@code flat}) is part of the
     * ground layer; the first object that is not ends it.
     */
    public void before(int dist, boolean flat, Drawer drawer) {
        if (flat) {
            return;
        }
        if (!groundDrawn) {
            drawGround(drawer);
        }
        while (nextDepth >= 0 && (int) (order[nextDepth] >> 32) >= dist) {
            int i = count - 1 - (int) order[nextDepth--];
            drawer.draw(owner[i], items[i]);
        }
    }

    /** After the game drew car {@code car}: what is on it (and whatever within it its polygons did not come to). */
    public void after(int car, Drawer drawer) {
        if (withinCount > 0) {
            if (withinCar != car) {
                within(car);
            }
            while (withinNext < withinEnd) {
                int i = (int) (inCar[withinNext++] & 0xffffff);
                drawer.draw(owner[i], items[i]);
            }
        }
        if (afterCount == 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            if (kinds[i] == AFTER_FIRST && where[i] == car) {
                drawer.draw(owner[i], items[i]);
            }
        }
        for (int i = 0; i < count; i++) {
            if (kinds[i] == AFTER && where[i] == car) {
                drawer.draw(owner[i], items[i]);
            }
        }
    }

    /** After the game's last object: whatever is left, nearest last. */
    public void end(Drawer drawer) {
        if (!groundDrawn) {
            drawGround(drawer);
        }
        while (nextDepth >= 0) {
            int i = count - 1 - (int) order[nextDepth--];
            drawer.draw(owner[i], items[i]);
        }
    }

    private void drawGround(Drawer drawer) {
        groundDrawn = true;
        for (int i = 0; i < count; i++) {
            if (kinds[i] == GROUND) {
                drawer.draw(owner[i], items[i]);
            }
        }
    }
}
