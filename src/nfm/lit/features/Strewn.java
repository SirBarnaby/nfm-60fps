package nfm.lit.features;

import java.util.Arrays;

/**
 * Every piece thrown in a race that lands, kept where it lies for the rest of
 * the race (the owner, 2026-12-10: "I want all particles to stay, everywhere
 * (and we need to keep it optimized, also)"): explosion debris, crash
 * debris, clods, PhysX chunks once at rest. Nothing is ever taken away: the
 * store starts at {@link #FIRST} pieces and doubles when full.
 * <p>
 * The pieces lie in a hash grid of {@link #CELL}-unit cells. A frame draws the
 * cells within {@link #NEAR} of the eye, nearest first, at most
 * {@link #SHOWN} pieces (the flying ones too), leaving out a piece smaller than {@link #LEAST_PX}
 * pixels, so its cost is bounded by that budget, not by the pieces lying. A
 * car driving through pieces kicks them on; they fly and land again. Pieces
 * thrown ({@link #fling}) fly in this store too, so none is lost to a full
 * pool on the way down.
 * <p>
 * Drawing-only, never part of a race: it reads the race's copy after real
 * ticks and draws from its own dice.
 */
public final class Strewn {

    /** The race's pieces. */
    public static final Strewn RACE = new Strewn();

    /** Pieces the store holds at first; it doubles when full. */
    static final int FIRST = 32768;
    static final float CELL = 640F;
    /** Cells farther than this from the eye are not drawn. */
    static final float NEAR = 6000F;
    /** Pieces drawn a frame at most. */
    public static final int SHOWN = 3000;
    /**
     * Pieces looked at a frame at most, drawn or too small: however many lie
     * in the cells in the picture (a heap of small ones in one cell, say),
     * finding a frame's pieces never costs more than this.
     */
    public static final int LOOKED_AT = SHOWN * 8;
    /** A piece smaller than this on the screen (at the race's 720 high view) is left out. */
    static final float LEAST_PX = 1.2F;
    private static final float FOCUS = 500F;
    /** Half a cell's diagonal: a cell this far out of the picture may still reach into it. */
    private static final float CELL_HALF_ACROSS = CELL * 0.71F;
    /**
     * How far aside of the way the eye looks the picture reaches, for each
     * unit ahead (the race's view is 1280 wide at a focus of 500: 1.28;
     * more for a wider window).
     */
    private static final float SIDE_SLOPE = 2.2F;
    /** A block nearer than this shows the sides turned to the eye as well as its top. */
    static final float SIDES_NEAR = 1500F;
    /** A car faster than this, units a tick, kicks the pieces it drives through. */
    static final float KICK_SPEED = 6F;
    private static final float KICK_HIGH = 140F;
    private static final float FALLS = 1.3F;
    /** How far a flying piece turns a tick, radians: shown turning smoothly between ticks, not a step a tick. */
    private static final float SPINS = 0.4F;
    private static final float DRAG = 0.02F;
    /**
     * The kinds of piece: a flat chip, a low block (a clod, a slab of road, a chunk), or a low block on three
     * corners (a PhysX wedge, shard or plate come to rest, so it lies as the shard it flew as, not a box).
     */
    public static final byte CHIP = 0;
    public static final byte BLOCK = 1;
    public static final byte PRISM = 2;

    /* the pieces, lying or (kicked) flying */
    private int capacity;
    float[] x;
    float[] y;
    float[] z;
    float[] size;
    float[] high;
    float[] turn;
    /** The turn's cosine and sine, worked out once when the piece lands, not each frame. */
    float[] turnCos;
    float[] turnSin;
    float[] tiltX;
    float[] tiltZ;
    int[] rgb;
    byte[] sides;
    boolean[] raised;
    /** The next piece in the same cell, -1 at the end; -2 while it flies. */
    int[] link;
    private int count;
    private int dropped;
    private int kicked;

    /* the grid: open addressing, a cell's key (its x and z) to its first piece */
    private long[] keys = new long[0];
    private int[] heads = new int[0];
    private int[] inCell = new int[0];
    private int[] raisedIn = new int[0];
    /** Each cell's raised pieces' places, summed: their middle without walking the cell. */
    private float[] raisedX = new float[0];
    private float[] raisedY = new float[0];
    private float[] raisedZ = new float[0];
    /** The biggest piece that ever lay in each cell: a far cell of only small pieces is passed over unwalked. */
    private float[] biggest = new float[0];
    private int used;
    private static final long EMPTY = Long.MIN_VALUE;

    /* flying pieces: thrown (no slot yet: -1) or kicked (their slot) */
    private int flying;
    private float[] fx = new float[256];
    private float[] fy = new float[256];
    private float[] fz = new float[256];
    private float[] fvx = new float[256];
    private float[] fvy = new float[256];
    private float[] fvz = new float[256];
    /* where each flying piece was at the tick before */
    private float[] lastFx = new float[256];
    private float[] lastFy = new float[256];
    private float[] lastFz = new float[256];
    /** Whether the frames being drawn are run-ahead's (from the last tick to the next) or between the last two. */
    private boolean ahead;
    private float[] fSize = new float[256];
    private float[] fHigh = new float[256];
    private float[] fSpin = new float[256];
    /* the level way each flying piece flips about, end over end: across the way it was thrown */
    private float[] fAx = new float[256];
    private float[] fAz = new float[256];
    /* each flying piece's number, from which its outline in the air comes (Shards), and the next one's */
    private int[] fPiece = new int[256];
    private int pieces;
    private int[] fRgb = new int[256];
    private byte[] fSides = new byte[256];
    private int[] fSlot = new int[256];

    private final Dice dice = new Dice(0L, "strewn");
    private final float[] tilt = new float[2];
    private final float[] look = new float[9];
    private final float[] cx = new float[6];
    private final float[] cy = new float[6];
    private final float[] cz = new float[6];

    /* this frame's cells, nearest first: their grid slot and distance, then the pieces picked from each */
    private int[] frameSlot = new int[512];
    private float[] frameDist = new float[512];
    private int frameCells;
    /** Cell {@code n}'s picked flat pieces are {@code pick[flatFrom[n]..raisedFrom[n])}, its raised ones on to {@code raisedTo[n]}. */
    private int[] flatFrom = new int[512];
    private int[] raisedFrom = new int[512];
    private int[] raisedTo = new int[512];
    /** The pieces picked for this frame, at most {@link #SHOWN} with the flying ones, and each one's distance squared. */
    private final int[] pick = new int[SHOWN];
    private final float[] pickNear = new float[SHOWN];
    private final int[] raisedPick = new int[SHOWN];
    private final float[] raisedNear = new float[SHOWN];
    /** Flying pieces drawn this frame (the first ones, within the budget). */
    private int flyingShown;
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    /** Pieces drawn in the last frame, and looked at to find them. */
    public int drawn;
    public int looked;

    public Strewn() {
        grow(FIRST);
        table(1024);
    }

    /**
     * A race on {@code r}'s stage starts, for the extras' framework and the
     * checks alike: the ground is read from its stage, no piece lies, and
     * every piece that lands from now on is kept here.
     */
    public static void raceStarts(RaceView r) {
        Ground.RACE.start(r);
        RACE.start(r);
        broken = false;
        CarLooks.keepDebris(RACE);
    }

    /** The race is over: nothing more is kept, and the ground is no longer known. */
    public static void raceEnds() {
        CarLooks.keepDebris(null);
        Ground.RACE.stop();
    }

    /** The store failed once this race: it does nothing more until the next (as a failing extra is switched off). */
    private static boolean broken;

    /** Runs {@code work} unless the store has failed this race; a failure is logged and stops it until the next. */
    public void safely(Runnable work) {
        if (broken) {
            return;
        }
        try {
            work.run();
        } catch (RuntimeException e) {
            broken = true;
            fallk.logmaster.HLogger.info("[extras] the pieces that stay failed, and are not drawn until the next race: "
                    + e);
        }
    }

    /** A race starts: no piece lies, none flies. */
    public void start(RaceView r) {
        count = 0;
        dropped = 0;
        kicked = 0;
        flying = 0;
        pieces = 0;
        Arrays.fill(keys, EMPTY);
        used = 0;
        dice.reset(r.seed, "strewn");
    }

    /** Pieces kept this race, lying or kicked into the air. Never fewer than before: none is taken away. */
    public int count() {
        return count;
    }

    /** Pieces lying now (kept and not in the air). */
    public int lying() {
        int air = 0;
        for (int f = 0; f < flying; f++) {
            air += fSlot[f] >= 0 ? 1 : 0;
        }
        return count - air;
    }

    /** Pieces thrown that are still in the air for the first time. */
    public int thrownFlying() {
        int air = 0;
        for (int f = 0; f < flying; f++) {
            air += fSlot[f] < 0 ? 1 : 0;
        }
        return air;
    }

    /** Pieces dropped this race (all still kept), and kicks so far. */
    public int dropped() {
        return dropped;
    }

    public int kicked() {
        return kicked;
    }

    /** The place of piece {@code i} into {@code out}. */
    public void position(int i, float[] out) {
        out[0] = x[i];
        out[1] = y[i];
        out[2] = z[i];
    }

    /** Piece {@code i}'s colour. */
    public int color(int i) {
        return rgb[i];
    }

    /** Piece {@code i}'s size across, and whether it is a block. */
    public float size(int i) {
        return size[i];
    }

    public boolean block(int i) {
        return chunk(sides[i]);
    }

    /** True for a block of either kind ({@link #BLOCK}, {@link #PRISM}): not a flat chip. */
    private static boolean chunk(byte kind) {
        return kind == BLOCK || kind == PRISM;
    }

    /**
     * A piece lands at {@code (px, py, pz)}: {@code across} wide, colour
     * {@code color}, a flat chip of {@code corners} corners (3 to 6), turned
     * {@code angle} radians; lying on the floor there. Returns its slot.
     */
    public int drop(float px, float py, float pz, float across, int color, int corners, float angle) {
        return lay(-1, px, py, pz, across, 0F, color, (byte) Math.max(3, Math.min(6, corners)), angle);
    }

    /** A block {@code across} wide and {@code tall} high lands at {@code (px, py, pz)}; its slot. */
    public int dropBlock(float px, float py, float pz, float across, float tall, int color, float angle) {
        return lay(-1, px, py, pz, across, tall, color, BLOCK, angle);
    }

    /** A block on three corners, {@code across} long and {@code tall} high, lands at {@code (px, py, pz)}; its slot. */
    public int dropPrism(float px, float py, float pz, float across, float tall, int color, float angle) {
        return lay(-1, px, py, pz, across, tall, color, PRISM, angle);
    }

    /**
     * A piece is thrown from {@code (px, py, pz)} moving {@code (vx, vy, vz)}
     * a tick (y grows downwards): it flies, tumbling, and stays where it
     * lands. {@code tall} 0 is a chip of {@code corners} corners, else a
     * block that high.
     */
    public void fling(float px, float py, float pz, float vx, float vy, float vz, float across, float tall, int color,
            int corners) {
        fly(-1, px, py, pz, vx, vy, vz, across, tall, color,
                tall > 0F ? BLOCK : (byte) Math.max(3, Math.min(6, corners)), dice.between(0F, 6.2832F));
    }

    private void fly(int slot, float px, float py, float pz, float vx, float vy, float vz, float across, float tall,
            int color, byte kind, float spin) {
        if (flying == fx.length) {
            int n = flying * 2;
            fx = Arrays.copyOf(fx, n);
            fy = Arrays.copyOf(fy, n);
            fz = Arrays.copyOf(fz, n);
            fvx = Arrays.copyOf(fvx, n);
            fvy = Arrays.copyOf(fvy, n);
            fvz = Arrays.copyOf(fvz, n);
            lastFx = Arrays.copyOf(lastFx, n);
            lastFy = Arrays.copyOf(lastFy, n);
            lastFz = Arrays.copyOf(lastFz, n);
            fSize = Arrays.copyOf(fSize, n);
            fHigh = Arrays.copyOf(fHigh, n);
            fSpin = Arrays.copyOf(fSpin, n);
            fAx = Arrays.copyOf(fAx, n);
            fAz = Arrays.copyOf(fAz, n);
            fPiece = Arrays.copyOf(fPiece, n);
            fRgb = Arrays.copyOf(fRgb, n);
            fSides = Arrays.copyOf(fSides, n);
            fSlot = Arrays.copyOf(fSlot, n);
        }
        int f = flying++;
        fx[f] = px;
        fy[f] = py;
        fz[f] = pz;
        fvx[f] = vx;
        fvy[f] = vy;
        fvz[f] = vz;
        // as if it came from a tick back at the speed it was given, so its first frames move as the rest
        lastFx[f] = px - vx;
        lastFy[f] = py - vy;
        lastFz[f] = pz - vz;
        fSize[f] = across;
        fHigh[f] = tall;
        fSpin[f] = spin;
        float level = (float) Math.sqrt(vx * vx + vz * vz);
        fAx[f] = level > 1e-3F ? -vz / level : (float) Math.cos(spin);
        fAz[f] = level > 1e-3F ? vx / level : (float) Math.sin(spin);
        fPiece[f] = pieces++;
        fRgb[f] = color;
        fSides[f] = kind;
        fSlot[f] = slot;
    }

    /** Lays a piece (into {@code slot}, or a new one if -1) on the floor under {@code (px, py, pz)}; its slot. */
    private int lay(int slot, float px, float py, float pz, float across, float tall, int color, byte kind,
            float angle) {
        int i = slot;
        if (i < 0) {
            if (count == capacity) {
                grow(capacity * 2);
            }
            i = count++;
            dropped++;
        }
        float floor = Ground.RACE.floor(px, py, pz, tilt);
        x[i] = px;
        y[i] = floor;
        z[i] = pz;
        size[i] = across;
        high[i] = tall;
        turn[i] = angle;
        turnCos[i] = (float) Math.cos(angle);
        turnSin[i] = (float) Math.sin(angle);
        tiltX[i] = tilt[0];
        tiltZ[i] = tilt[1];
        rgb[i] = color;
        sides[i] = kind;
        raised[i] = floor < Ground.RACE.flat - 8F || tilt[0] != 0F || tilt[1] != 0F;
        link(i);
        return i;
    }

    private void grow(int n) {
        capacity = n;
        x = x == null ? new float[n] : Arrays.copyOf(x, n);
        y = y == null ? new float[n] : Arrays.copyOf(y, n);
        z = z == null ? new float[n] : Arrays.copyOf(z, n);
        size = size == null ? new float[n] : Arrays.copyOf(size, n);
        high = high == null ? new float[n] : Arrays.copyOf(high, n);
        turn = turn == null ? new float[n] : Arrays.copyOf(turn, n);
        turnCos = turnCos == null ? new float[n] : Arrays.copyOf(turnCos, n);
        turnSin = turnSin == null ? new float[n] : Arrays.copyOf(turnSin, n);
        tiltX = tiltX == null ? new float[n] : Arrays.copyOf(tiltX, n);
        tiltZ = tiltZ == null ? new float[n] : Arrays.copyOf(tiltZ, n);
        rgb = rgb == null ? new int[n] : Arrays.copyOf(rgb, n);
        sides = sides == null ? new byte[n] : Arrays.copyOf(sides, n);
        raised = raised == null ? new boolean[n] : Arrays.copyOf(raised, n);
        link = link == null ? new int[n] : Arrays.copyOf(link, n);
    }

    /* ------------------------------------------------------------ the grid */

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xffffffffL;
    }

    private static int cellOf(float v) {
        return (int) Math.floor(v / CELL);
    }

    private void table(int n) {
        long[] oldKeys = keys;
        int[] oldHeads = heads;
        int[] oldIn = inCell;
        int[] oldRaised = raisedIn;
        float[] oldX = raisedX;
        float[] oldY = raisedY;
        float[] oldZ = raisedZ;
        float[] oldBig = biggest;
        keys = new long[n];
        heads = new int[n];
        inCell = new int[n];
        raisedIn = new int[n];
        raisedX = new float[n];
        raisedY = new float[n];
        raisedZ = new float[n];
        biggest = new float[n];
        Arrays.fill(keys, EMPTY);
        used = 0;
        for (int s = 0; s < oldKeys.length; s++) {
            if (oldKeys[s] != EMPTY) {
                int t = slot(oldKeys[s], true);
                heads[t] = oldHeads[s];
                inCell[t] = oldIn[s];
                raisedIn[t] = oldRaised[s];
                raisedX[t] = oldX[s];
                raisedY[t] = oldY[s];
                raisedZ[t] = oldZ[s];
                biggest[t] = oldBig[s];
            }
        }
    }

    /** The table slot of cell {@code k}: found, or made if {@code make} (else -1). */
    private int slot(long k, boolean make) {
        int mask = keys.length - 1;
        int s = (int) (k ^ k >>> 29) * 0x9E3779B1 >>> 7 & mask;
        while (keys[s] != EMPTY) {
            if (keys[s] == k) {
                return s;
            }
            s = s + 1 & mask;
        }
        if (!make) {
            return -1;
        }
        keys[s] = k;
        heads[s] = -1;
        inCell[s] = 0;
        raisedIn[s] = 0;
        raisedX[s] = 0F;
        raisedY[s] = 0F;
        raisedZ[s] = 0F;
        biggest[s] = 0F;
        used++;
        return s;
    }

    private void link(int i) {
        if (used * 2 >= keys.length) {
            table(keys.length * 2);
        }
        int s = slot(key(cellOf(x[i]), cellOf(z[i])), true);
        link[i] = heads[s];
        heads[s] = i;
        inCell[s]++;
        biggest[s] = Math.max(biggest[s], size[i]);
        if (raised[i]) {
            raisedIn[s]++;
            raisedX[s] += x[i];
            raisedY[s] += y[i];
            raisedZ[s] += z[i];
        }
    }

    private void unlink(int i) {
        int s = slot(key(cellOf(x[i]), cellOf(z[i])), false);
        if (s < 0) {
            return;
        }
        if (heads[s] == i) {
            heads[s] = link[i];
        } else {
            for (int j = heads[s]; j >= 0; j = link[j]) {
                if (link[j] == i) {
                    link[j] = link[i];
                    break;
                }
            }
        }
        inCell[s]--;
        if (raised[i]) {
            raisedIn[s]--;
            raisedX[s] -= x[i];
            raisedY[s] -= y[i];
            raisedZ[s] -= z[i];
        }
        link[i] = -2;
    }

    /* ------------------------------------------------------------ a tick */

    /** A real tick has ended: the flying pieces move and land, and the cars kick the pieces they drive through. */
    public void tick(RaceView r) {
        for (int f = 0; f < flying; f++) {
            lastFx[f] = fx[f];
            lastFy[f] = fy[f];
            lastFz[f] = fz[f];
            fx[f] += fvx[f];
            fy[f] += fvy[f];
            fz[f] += fvz[f];
            fvx[f] *= 1F - DRAG;
            fvz[f] *= 1F - DRAG;
            fvy[f] = fvy[f] * (1F - DRAG) + FALLS;
            fSpin[f] += SPINS;
            if (fvy[f] > 0F && fy[f] >= Ground.RACE.floor(fx[f], fy[f], fz[f], tilt)) {
                lay(fSlot[f], fx[f], fy[f], fz[f], fSize[f], fHigh[f], fRgb[f], fSides[f], fSpin[f]);
                flying--;
                move(flying, f);
                f--;
            }
        }
        for (int c = 0; c < r.cars; c++) {
            kick(r, c);
        }
    }

    /** Flying piece {@code from} takes place {@code to} (the last one fills a gap). */
    private void move(int from, int to) {
        fx[to] = fx[from];
        fy[to] = fy[from];
        fz[to] = fz[from];
        fvx[to] = fvx[from];
        fvy[to] = fvy[from];
        fvz[to] = fvz[from];
        lastFx[to] = lastFx[from];
        lastFy[to] = lastFy[from];
        lastFz[to] = lastFz[from];
        fSize[to] = fSize[from];
        fHigh[to] = fHigh[from];
        fSpin[to] = fSpin[from];
        fAx[to] = fAx[from];
        fAz[to] = fAz[from];
        fPiece[to] = fPiece[from];
        fRgb[to] = fRgb[from];
        fSides[to] = fSides[from];
        fSlot[to] = fSlot[from];
    }

    /** Car {@code c}, if fast enough, kicks the pieces about it on with its speed and a lift. */
    private void kick(RaceView r, int c) {
        float vx = r.vx[c];
        float vz = r.vz[c];
        float speed = (float) Math.sqrt(vx * vx + vz * vz);
        if (speed < KICK_SPEED || count == 0) {
            return;
        }
        float reach = r.radius[c] > 0F ? r.radius[c] : 60F;
        int x0 = cellOf(r.x[c] - reach);
        int x1 = cellOf(r.x[c] + reach);
        int z0 = cellOf(r.z[c] - reach);
        int z1 = cellOf(r.z[c] + reach);
        for (int gz = z0; gz <= z1; gz++) {
            for (int gx = x0; gx <= x1; gx++) {
                int s = slot(key(gx, gz), false);
                if (s < 0) {
                    continue;
                }
                for (int i = heads[s]; i >= 0;) {
                    int nextOne = link[i];
                    float dx = x[i] - r.x[c];
                    float dz = z[i] - r.z[c];
                    if (dx * dx + dz * dz < reach * reach && Math.abs(y[i] - r.y[c]) < KICK_HIGH) {
                        unlink(i);
                        float d = (float) Math.sqrt(dx * dx + dz * dz) + 1F;
                        float out = dice.between(1F, 4F);
                        fly(i, x[i], y[i] - 2F, z[i], vx * dice.between(0.35F, 0.8F) + dx / d * out,
                                -dice.between(2F, 4F + speed * 0.2F), vz * dice.between(0.35F, 0.8F) + dz / d * out,
                                size[i], high[i], rgb[i], sides[i], turn[i]);
                        kicked++;
                    }
                    i = nextOne;
                }
            }
        }
    }

    /* ------------------------------------------------------------ drawing */

    /** Item numbers: a flying piece from 0, a cell's flat pieces and raised pieces from {@link #CELLS}. */
    static final int CELLS = 1 << 22;

    /**
     * Picks this frame's pieces and queues them: the flying ones first, then
     * the cells near the eye in the picture, nearest first, each piece big
     * enough to see, until {@link #SHOWN} are picked. The budget is spent at
     * once, nearest first, so the far cells (drawn first) never take it from
     * the near ones, and flying pieces count in it too.
     */
    public void queue(DrawQueue queue) {
        drawn = 0;
        looked = 0;
        frameCells = 0;
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        ahead = queue.ahead();
        flyingShown = Math.min(flying, SHOWN);
        for (int f = 0; f < flyingShown; f++) {
            queue.at(fx[f], fy[f], fz[f], f);
        }
        if (count == 0) {
            return;
        }
        queue.look(look);
        // the way the eye looks over the ground, level; looking down from high up, cells under and a little
        // behind it are in the picture too
        float level = (float) Math.sqrt(look[0] * look[0] + look[2] * look[2]);
        float wayX = level > 1e-3F ? look[0] / level : 0F;
        float wayZ = level > 1e-3F ? look[2] / level : 1F;
        float high = Math.max(0F, Ground.RACE.floor(eyeX, eyeY, eyeZ, tilt) - eyeY);
        float behind = CELL_HALF_ACROSS + high;
        float farthest = (NEAR + CELL) * (NEAR + CELL);
        int reach = (int) (NEAR / CELL) + 1;
        int ex = cellOf(eyeX);
        int ez = cellOf(eyeZ);
        for (int gz = ez - reach; gz <= ez + reach; gz++) {
            float mz = (gz + 0.5F) * CELL - eyeZ;
            for (int gx = ex - reach; gx <= ex + reach; gx++) {
                float mx = (gx + 0.5F) * CELL - eyeX;
                // beyond the reach, or wholly out of the picture: behind the eye or off to a side
                float ahead = mx * wayX + mz * wayZ;
                float aside = Math.abs(mx * wayZ - mz * wayX);
                float d2 = mx * mx + mz * mz;
                if (d2 > farthest || ahead < -behind || aside > (ahead + behind) * SIDE_SLOPE) {
                    continue;
                }
                int s = slot(key(gx, gz), false);
                if (s >= 0 && inCell[s] > 0) {
                    add(s, (float) Math.sqrt(d2));
                }
            }
        }
        // nearest first, until the budget is spent
        float least = LEAST_PX * LEAST_PX / (FOCUS * FOCUS);
        int picked = flyingShown;
        for (int n = 0; n < frameCells; n++) {
            int s = frameSlot[n];
            flatFrom[n] = picked;
            raisedFrom[n] = picked;
            raisedTo[n] = picked;
            float nearest = Math.max(1F, frameDist[n] - CELL_HALF_ACROSS);
            if (picked == SHOWN || looked >= LOOKED_AT || biggest[s] * FOCUS < LEAST_PX * nearest) {
                continue; // nothing in it big enough to see
            }
            int up = 0;
            for (int i = heads[s]; i >= 0 && picked + up < SHOWN && looked < LOOKED_AT; i = link[i]) {
                looked++;
                float dx = x[i] - eyeX;
                float dy = y[i] - eyeY;
                float dz = z[i] - eyeZ;
                float d2 = dx * dx + dy * dy + dz * dz;
                if (size[i] * size[i] < least * d2) {
                    continue;
                }
                if (raised[i]) {
                    raisedPick[up] = i;
                    raisedNear[up++] = d2;
                } else {
                    pick[picked] = i;
                    pickNear[picked++] = d2;
                }
            }
            raisedFrom[n] = picked;
            System.arraycopy(raisedPick, 0, pick, picked, up);
            System.arraycopy(raisedNear, 0, pickNear, picked, up);
            picked += up;
            raisedTo[n] = picked;
            if (raisedFrom[n] > flatFrom[n]) {
                queue.ground(CELLS + n * 2);
            }
            if (up > 0) {
                float mx = raisedX[s] / raisedIn[s];
                float my = raisedY[s] / raisedIn[s];
                float mz = raisedZ[s] / raisedIn[s];
                // a little towards the eye: in front of the ramp it lies on
                queue.at(eyeX + (mx - eyeX) * 0.85F, eyeY + (my - eyeY) * 0.85F, eyeZ + (mz - eyeZ) * 0.85F,
                        CELLS + n * 2 + 1);
            }
        }
    }

    /** This frame's cell in grid slot {@code s}, {@code d} from the eye, kept in order nearest first. */
    private void add(int s, float d) {
        if (frameCells == frameSlot.length) {
            int more = frameCells * 2;
            frameSlot = Arrays.copyOf(frameSlot, more);
            frameDist = Arrays.copyOf(frameDist, more);
            flatFrom = Arrays.copyOf(flatFrom, more);
            raisedFrom = Arrays.copyOf(raisedFrom, more);
            raisedTo = Arrays.copyOf(raisedTo, more);
        }
        int n = frameCells++;
        while (n > 0 && frameDist[n - 1] > d) {
            frameSlot[n] = frameSlot[n - 1];
            frameDist[n] = frameDist[n - 1];
            n--;
        }
        frameSlot[n] = s;
        frameDist[n] = d;
    }

    /** Draws item {@code item}: a flying piece, or a cell's flat or raised pieces picked this frame. */
    public void draw(Canvas canvas, int item) {
        if (item < CELLS) {
            if (item < flyingShown && item < flying) {
                drawFlying(canvas, item);
                drawn++;
            }
            return;
        }
        int n = (item - CELLS) >> 1;
        if (n >= frameCells) {
            return;
        }
        boolean up = (item & 1) != 0;
        int to = up ? raisedTo[n] : raisedFrom[n];
        for (int j = up ? raisedFrom[n] : flatFrom[n]; j < to; j++) {
            int i = pick[j];
            if (chunk(sides[i])) {
                block(canvas, i, pickNear[j] < SIDES_NEAR * SIDES_NEAR);
            } else {
                chip(canvas, i);
            }
            drawn++;
        }
    }

    /** The corners of a regular polygon of 3 to 6 sides about its middle, cosine and sine: {@code NGON[n][2k]}, {@code [2k+1]}. */
    private static final float[][] NGON = new float[7][];

    static {
        for (int n = 3; n <= 6; n++) {
            NGON[n] = new float[n * 2];
            for (int k = 0; k < n; k++) {
                NGON[n][k * 2] = (float) Math.cos(k * 2D * Math.PI / n);
                NGON[n][k * 2 + 1] = (float) Math.sin(k * 2D * Math.PI / n);
            }
        }
    }

    /** A flat chip lying on its floor, a slightly irregular polygon. */
    private void chip(Canvas canvas, int i) {
        int n = sides[i];
        float[] corner = NGON[n];
        float r = size[i] / 2F;
        float c = turnCos[i];
        float sn = turnSin[i];
        for (int k = 0; k < n; k++) {
            float reach = (k & 1) == 0 ? r : r * 0.7F;
            float kc = corner[k * 2];
            float ks = corner[k * 2 + 1];
            // the corner turned by the piece's turn: cos and sin of (turn + k * 2 pi / n)
            float ox = (c * kc - sn * ks) * reach;
            float oz = (sn * kc + c * ks) * reach;
            cx[k] = x[i] + ox;
            cy[k] = y[i] - 0.6F + ox * tiltX[i] + oz * tiltZ[i];
            cz[k] = z[i] + oz;
        }
        canvas.color(canvas.fog(rgb[i], x[i], y[i], z[i]));
        canvas.dither(1F);
        canvas.world(cx, cy, cz, n);
    }

    /** A low block: the sides turned to the eye (when {@code near}), then its top, each lit by the way it faces, as rubble is. */
    private void block(Canvas canvas, int i, boolean near) {
        float len = size[i] / 2F;
        float wide = len * 0.75F;
        float ux = turnCos[i];
        float uz = turnSin[i];
        float h = high[i];
        // the footprint's corners, along the block's length (u) and across it, the top h over its floor: four,
        // or three of a lopsided triangle whose top is narrower than its foot (a chunk, not a little box)
        int n = sides[i] == PRISM ? 3 : 4;
        float top = n == 3 ? PRISM_TOP : 1F;
        for (int k = 0; k < n; k++) {
            float along = n == 3 ? PRISM_ALONG[k] * len : k < 2 ? len : -len;
            float across = n == 3 ? PRISM_ACROSS[k] * wide : k == 0 || k == 3 ? wide : -wide;
            ox[k] = along * ux - across * uz;
            oz[k] = along * uz + across * ux;
            bx[k] = x[i] + ox[k];
            bz[k] = z[i] + oz[k];
            by[k] = y[i] + ox[k] * tiltX[i] + oz[k] * tiltZ[i];
            cx[k] = x[i] + ox[k] * top;
            cz[k] = z[i] + oz[k] * top;
            cy[k] = y[i] + (ox[k] * tiltX[i] + oz[k] * tiltZ[i]) * top - h;
        }
        canvas.dither(1F);
        if (near && h > 0F) {
            for (int k = 0; k < n; k++) {
                int k2 = (k + 1) % n;
                // the side's outward way, square to its foot's edge and leaning in with the top, away from the
                // middle
                float ex = bx[k2] - bx[k];
                float ey = by[k2] - by[k];
                float ez = bz[k2] - bz[k];
                float ux2 = cx[k] - bx[k];
                float uy2 = cy[k] - by[k];
                float uz2 = cz[k] - bz[k];
                float nx = ey * uz2 - ez * uy2;
                float ny = ez * ux2 - ex * uz2;
                float nz = ex * uy2 - ey * ux2;
                if (nx * (ox[k] + ox[k2]) + nz * (oz[k] + oz[k2]) < 0F) {
                    nx = -nx;
                    ny = -ny;
                    nz = -nz;
                }
                if (nx * (eyeX - bx[k]) + ny * (eyeY - by[k]) + nz * (eyeZ - bz[k]) <= 0F) {
                    continue; // turned away
                }
                float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-4F;
                canvas.color(canvas.fog(Rgb.litOut(rgb[i], nx / nl, ny / nl, nz / nl), x[i], y[i], z[i]));
                qx[0] = cx[k];
                qy[0] = cy[k];
                qz[0] = cz[k];
                qx[1] = cx[k2];
                qy[1] = cy[k2];
                qz[1] = cz[k2];
                qx[2] = bx[k2];
                qy[2] = by[k2];
                qz[2] = bz[k2];
                qx[3] = bx[k];
                qy[3] = by[k];
                qz[3] = bz[k];
                canvas.world(qx, qy, qz, 4);
            }
        }
        canvas.color(canvas.fog(Rgb.litOut(rgb[i], 0F, -1F, 0F), x[i], y[i], z[i]));
        canvas.world(cx, cy, cz, n);
    }

    /* a block on three corners: its corners along its length and across it, as shares, wound as a box's are */
    private static final float[] PRISM_ALONG = {1F, -0.6F, -0.3F};
    private static final float[] PRISM_ACROSS = {0.1F, -1F, 1F};
    /* a block on three corners is this much narrower at its top than at its foot */
    private static final float PRISM_TOP = 0.55F;
    /* a block's foot corners */
    private final float[] bx = new float[4];
    private final float[] by = new float[4];
    private final float[] bz = new float[4];

    private final float[] ox = new float[4];
    private final float[] oz = new float[4];
    private final float[] qx = new float[4];
    private final float[] qy = new float[4];
    private final float[] qz = new float[4];

    /**
     * A piece in the air: a small polygon flipping end over end about the level way across its throw, moving on
     * by its speed and turning on by its spin between ticks (the owner, 2026-12-10: "Debris was also stuttery":
     * it turned a step a tick). Its shape is where it is and how far it has turned alone, not where the eye is,
     * so drawn between the last two ticks it goes from where the tick before left it and no frame steps where
     * one tick's frames meet the next's (the owner, 2026-12-12); drawn ahead, on by the speed the next tick
     * moves it and the turn it gives it.
     */
    private void drawFlying(Canvas canvas, int f) {
        float r = fSize[f] / 2F;
        // a chip has the corners it lies with, a block its shard's: each an uneven outline of its own
        boolean chunk = chunk(fSides[f]);
        int n = chunk ? Shards.corners(fPiece[f]) : fSides[f];
        float ax = fAx[f];
        float az = fAz[f];
        // its face's other way: upright, turned about (ax, 0, az) by its spin, towards (-az, 0, ax)
        float c = (float) Math.cos(fSpin[f]);
        float sn = (float) Math.sin(fSpin[f]);
        float ux = -az * sn;
        float uz = ax * sn;
        float squash = chunk ? 0.8F : 0.6F;
        for (int k = 0; k < n; k++) {
            float a = Shards.angle(fPiece[f], k, n);
            float reach = Shards.reach(fPiece[f], k) * r;
            float along = (float) Math.cos(a) * reach;
            float up = (float) Math.sin(a) * reach * squash;
            cx[k] = fx[f] + ax * along + ux * up;
            cy[k] = fy[f] + c * up;
            cz[k] = fz[f] + az * along + uz * up;
        }
        canvas.color(canvas.fog(fRgb[f], fx[f], fy[f], fz[f]));
        canvas.dither(1F);
        float mx = ahead ? fvx[f] : fx[f] - lastFx[f];
        float my = ahead ? fvy[f] : fy[f] - lastFy[f];
        float mz = ahead ? fvz[f] : fz[f] - lastFz[f];
        canvas.turning(cx, cy, cz, fx[f], fy[f], fz[f], mx, my, mz, ax * SPINS, 0F, az * SPINS, n);
    }
}
