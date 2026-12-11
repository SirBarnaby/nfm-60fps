package nfm.lit.features;

/**
 * A fixed pool of particles the extras share the code of: smoke, dust, clods
 * of earth, sparks, vapour. Each moves on its own once a tick (drag,
 * gravity or lift, the wind, the ground) and is drawn smoothly between the
 * ticks ({@link Canvas#moving}). A puff of smoke, dust or vapour is a
 * dithered hexagon facing the camera that turns slowly as it grows; a clod
 * is a small tumbling square; a fast spark is a short glowing streak along
 * its path. Each corner is given its own move to the next tick, so growing
 * and turning are as smooth as the flight. When the pool is full the oldest
 * particle makes way. Nothing is allocated after it is made.
 */
public final class Particles {

    /** The ground's height where a particle falls onto it (the flat ground). */
    private static final float GROUND = 250F;
    /** Corners of a puff and of a clod. */
    private static final int PUFF = 6;
    private static final int CLOD = 4;
    /** How far a puff and a clod turn a tick, radians. */
    private static final float PUFF_TURN = 0.05F;
    private static final float CLOD_TURN = 0.45F;
    /** Spreads the particles' first angles evenly (the golden angle). */
    private static final float GOLDEN = 2.3999631F;
    /**
     * In rain a puff (smoke, dust, steam) ages this much more a tick, so it
     * is gone sooner, keeps this share of its lift and is beaten down this
     * many units a tick faster each tick, so it hangs low (weather, "Rain
     * changes fire and smoke").
     */
    public static final float RAIN_AGES = 0.4F;
    public static final float RAIN_LIFT = 0.25F;
    public static final float RAIN_SINKS = 0.16F;

    private final int capacity;
    private final float[] x;
    private final float[] y;
    private final float[] z;
    private final float[] vx;
    private final float[] vy;
    private final float[] vz;
    private final float[] age;
    private final float[] life;
    private final float[] size0;
    private final float[] size1;
    private final float[] cover;
    private final float[] drag;
    private final float[] lift;
    private final int[] rgb;
    private final boolean[] streak;
    private final boolean[] alive;
    private final float[] spin;
    private final float[] turn;
    /** The height a particle lands at (the flat ground unless told otherwise). */
    private final float[] floor;
    /** Stays as debris where it lands ({@link CarLooks#debris}), if something keeps debris. */
    private final boolean[] stays;
    /** The rain leaves it alone (it is the rain's own: spray). */
    private final boolean[] isWater;
    /** A lasting cloud: grows quickly, then holds its size and density until near its end ({@link #hold}). */
    private final boolean[] holds;
    /*
     * The smoke's swirl (the owner, 2026-12-10: "a lot more dynamic ... like
     * usual nvidia phsyx smoke demos"): a puff that swirls is carried by a
     * field of eddies that turn and roll with time (the curl of a few waves,
     * so it neither gathers nor spreads the smoke, as air does not), heat
     * lifts it, cooling as it goes, and it may ride a plume's vortex ring,
     * up its middle and out and down round its edge: a mushroom. A puff of a
     * lasting cloud only wanders about its place ({@link #wander}), so the
     * wall keeps its shape while it billows.
     */
    private final float[] swirl;
    private final float[] heat;
    private final boolean[] wanders;
    private final float[] ox;
    private final float[] oy;
    private final float[] oz;
    private final int[] plumeOf;
    /** Plumes: the middle of each one's ring, its radius, how hard it turns, and the floor under it. */
    public static final int PLUMES = 8;
    private final float[] plumeX = new float[PLUMES];
    private final float[] plumeY = new float[PLUMES];
    private final float[] plumeZ = new float[PLUMES];
    private final float[] plumeR = new float[PLUMES];
    private final float[] plumeTurn = new float[PLUMES];
    private final float[] plumeRise = new float[PLUMES];
    private int plumes;
    /** The eddies' clock, ticks: they turn on as it runs. */
    private float flowTime;
    private final float[] flow = new float[3];
    private int next;
    private int count;

    /* the camera's eye for the frame being queued, for the shapes that face it */
    private float eyeX;
    private float eyeY;
    private float eyeZ;

    private final float[] cx = new float[PUFF];
    private final float[] cy = new float[PUFF];
    private final float[] cz = new float[PUFF];
    private final float[] mx = new float[PUFF];
    private final float[] my = new float[PUFF];
    private final float[] mz = new float[PUFF];

    public Particles(int capacity) {
        this.capacity = capacity;
        x = new float[capacity];
        y = new float[capacity];
        z = new float[capacity];
        vx = new float[capacity];
        vy = new float[capacity];
        vz = new float[capacity];
        age = new float[capacity];
        life = new float[capacity];
        size0 = new float[capacity];
        size1 = new float[capacity];
        cover = new float[capacity];
        drag = new float[capacity];
        lift = new float[capacity];
        rgb = new int[capacity];
        streak = new boolean[capacity];
        alive = new boolean[capacity];
        spin = new float[capacity];
        turn = new float[capacity];
        floor = new float[capacity];
        stays = new boolean[capacity];
        isWater = new boolean[capacity];
        holds = new boolean[capacity];
        swirl = new float[capacity];
        heat = new float[capacity];
        wanders = new boolean[capacity];
        ox = new float[capacity];
        oy = new float[capacity];
        oz = new float[capacity];
        plumeOf = new int[capacity];
    }

    /** Forgets every particle. */
    public void clear() {
        java.util.Arrays.fill(alive, false);
        count = 0;
        next = 0;
        plumes = 0;
        flowTime = 0F;
    }

    /** Particles alive now. */
    public int count() {
        return count;
    }

    /** How many particles the pool holds at most. */
    public int capacity() {
        return capacity;
    }

    /** Particle {@code i}'s place into {@code out[0..2]}; false if it is not alive. */
    public boolean position(int i, float[] out) {
        if (i < 0 || i >= capacity || !alive[i]) {
            return false;
        }
        out[0] = x[i] + ox[i];
        out[1] = y[i] + oy[i];
        out[2] = z[i] + oz[i];
        return true;
    }

    /** Particle {@code i}'s colour, 0xRRGGBB, or -1 if it is not alive. */
    public int color(int i) {
        return i >= 0 && i < capacity && alive[i] ? rgb[i] : -1;
    }

    /** Particle {@code i}'s move a tick into {@code out[0..2]}; false if it is not alive. */
    public boolean velocity(int i, float[] out) {
        if (i < 0 || i >= capacity || !alive[i]) {
            return false;
        }
        out[0] = vx[i];
        out[1] = vy[i];
        out[2] = vz[i];
        return true;
    }

    /** True if particle {@code i} is alive and drawn as a glowing streak (a spark). */
    public boolean isSpark(int i) {
        return i >= 0 && i < capacity && alive[i] && streak[i];
    }

    /** True if particle {@code i} is alive and a puff (smoke, dust, vapour): neither a spark nor a falling clod. */
    public boolean isPuff(int i) {
        return i >= 0 && i < capacity && alive[i] && !streak[i] && lift[i] >= 0F;
    }

    /** True if particle {@code i} is alive and held as thick as it started for most of its life ({@link #hold}). */
    public boolean isHeld(int i) {
        return i >= 0 && i < capacity && alive[i] && holds[i];
    }

    /**
     * A new particle at {@code (px, py, pz)} moving {@code (dx, dy, dz)} a
     * tick, living {@code ticks} ticks, growing from {@code from} to
     * {@code to} across, colour {@code color}, covering {@code coverage} of
     * its pixels at first (fading out), losing {@code friction} of its speed
     * a tick, rising {@code rise} units a tick faster each tick (negative:
     * falls), and drawn as a glowing streak if {@code spark}. Returns its
     * slot.
     */
    public int add(float px, float py, float pz, float dx, float dy, float dz, float ticks, float from, float to,
            int color, float coverage, float friction, float rise, boolean spark) {
        int i = next;
        next = (next + 1) % capacity;
        if (!alive[i]) {
            count++;
        }
        alive[i] = true;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = dx;
        vy[i] = dy;
        vz[i] = dz;
        age[i] = 0F;
        life[i] = Math.max(1F, ticks);
        size0[i] = from;
        size1[i] = to;
        rgb[i] = color;
        cover[i] = coverage;
        drag[i] = friction;
        lift[i] = rise;
        streak[i] = spark;
        // a first angle and a way of turning from the slot alone: no random needed, and the same every run
        spin[i] = i * GOLDEN;
        float way = (i & 1) == 0 ? 1F : -1F;
        turn[i] = spark ? 0F : way * (rise < 0F ? CLOD_TURN : PUFF_TURN);
        floor[i] = GROUND;
        stays[i] = false;
        isWater[i] = false;
        holds[i] = false;
        swirl[i] = 0F;
        heat[i] = 0F;
        wanders[i] = false;
        ox[i] = 0F;
        oy[i] = 0F;
        oz[i] = 0F;
        plumeOf[i] = -1;
        return i;
    }

    /**
     * Particle {@code i} is smoke the eddies carry, {@code amount} times their
     * speed ({@link #SWIRL_SPEED}), lifted by {@code hot} units a tick that
     * cool away ({@link #COOLS}); riding plume {@code plume} (-1: none).
     */
    public void swirl(int i, float amount, float hot, int plume) {
        if (i >= 0 && i < capacity) {
            swirl[i] = amount;
            heat[i] = hot;
            plumeOf[i] = plume;
        }
    }

    /** Particle {@code i} (a lasting cloud's) only wanders about its place as the eddies stir it, never carried off. */
    public void wander(int i) {
        if (i >= 0 && i < capacity) {
            wanders[i] = true;
        }
    }

    /**
     * A plume rises from {@code (px, ground, pz)}, a blast of size {@code size}:
     * a vortex ring that climbs and widens as it slows. Returns its number
     * for {@link #swirl}.
     */
    public int plume(float px, float ground, float pz, float size) {
        int p = plumes++ % PLUMES;
        plumeX[p] = px;
        plumeY[p] = ground - 60F * size;
        plumeZ[p] = pz;
        plumeR[p] = 70F * size;
        plumeTurn[p] = PLUME_TURN * (float) Math.sqrt(size);
        plumeRise[p] = PLUME_RISE * (float) Math.sqrt(size);
        return p;
    }

    /** How fast the eddies carry a puff of {@link #swirl} 1, units a tick; their two sizes, units. */
    static final float SWIRL_SPEED = 2.6F;
    static final float EDDY_BIG = 260F;
    static final float EDDY_SMALL = 90F;
    /** A hot puff keeps this share of its heat a tick. */
    static final float COOLS = 0.975F;
    /** A plume's ring: how fast it turns at first, how fast it climbs, and what it keeps of both a tick. */
    static final float PLUME_TURN = 6F;
    static final float PLUME_RISE = 9F;
    static final float PLUME_KEEPS = 0.985F;
    /** How fast a wandering puff is drawn back to its place, a share a tick. */
    static final float WANDER_BACK = 0.035F;

    /** The eddies' move a tick at {@code (px, py, pz)} into {@link #flow}: the curl of two sizes of waves. */
    private void eddies(float px, float py, float pz) {
        flow[0] = 0F;
        flow[1] = 0F;
        flow[2] = 0F;
        eddy(px, py, pz, 1F / EDDY_BIG, 0.011F, 0.6F);
        eddy(px, py, pz, 1F / EDDY_SMALL, 0.023F, 0.4F);
    }

    /**
     * Adds the curl of {@code (sin(a y + p) cos(a z), sin(a z + q) cos(a x),
     * sin(a x + r) cos(a y))}, its phases turning {@code pace} a tick, times
     * {@code weight}: a field with no source and no sink, so the smoke it
     * carries is neither gathered nor spread.
     */
    private void eddy(float px, float py, float pz, float a, float pace, float weight) {
        float t = flowTime * pace;
        float p = t * 1.3F;
        float q = t * 0.9F + 2.1F;
        float r = t * 1.1F + 4.2F;
        float ax = a * px;
        float ay = a * py;
        float az = a * pz;
        float sxr = (float) Math.sin(ax + r);
        float cxr = (float) Math.cos(ax + r);
        float syp = (float) Math.sin(ay + p);
        float cyp = (float) Math.cos(ay + p);
        float szq = (float) Math.sin(az + q);
        float czq = (float) Math.cos(az + q);
        float sx = (float) Math.sin(ax);
        float cx = (float) Math.cos(ax);
        float sy = (float) Math.sin(ay);
        float cy = (float) Math.cos(ay);
        float sz = (float) Math.sin(az);
        float cz = (float) Math.cos(az);
        flow[0] += weight * (-sxr * sy - czq * cx);
        flow[1] += weight * (-syp * sz - cxr * cy);
        flow[2] += weight * (-szq * sx - cyp * cz);
    }

    /** Plume {@code p}'s ring's move a tick for a puff at {@code (px, py, pz)} into {@link #flow}, added: up its middle, out over its top, down round its edge. */
    private void ring(int p, float px, float py, float pz) {
        float dx = px - plumeX[p];
        float dz = pz - plumeZ[p];
        float rho = (float) Math.sqrt(dx * dx + dz * dz);
        float out = rho - plumeR[p];
        float up = plumeY[p] - py; // above the ring's middle: positive
        float d2 = out * out + up * up;
        float core = plumeR[p] * 0.55F;
        // a vortex: the speed round the ring's tube, highest at its core's edge, falling off outside
        float speed = plumeTurn[p] * Math.min(1F, (float) Math.sqrt(d2) / core) * core * core / (core * core + d2)
                * 2F;
        float len = (float) Math.sqrt(d2) + 1e-3F;
        // turning so that at the middle (out < 0) the smoke goes up (y down)
        float alongOut = up / len * speed;
        float alongUp = -out / len * speed;
        float ux = rho > 1e-3F ? dx / rho : 0F;
        float uz = rho > 1e-3F ? dz / rho : 0F;
        flow[0] += ux * alongOut;
        flow[2] += uz * alongOut;
        flow[1] -= alongUp;
        // and the whole ring climbs with it
        flow[1] -= plumeRise[p] * 0.8F;
    }

    /** Particle {@code i} lands at height {@code y} rather than the flat ground. */
    public void floor(int i, float y) {
        if (i >= 0 && i < capacity) {
            floor[i] = y;
        }
    }

    /** Particle {@code i} is water itself (spray off a wet road): the rain does not beat it down. */
    public void water(int i) {
        if (i >= 0 && i < capacity) {
            isWater[i] = true;
        }
    }

    /**
     * Particle {@code i} is part of a lasting cloud (an explosion's smoke):
     * it swells to its full size in the first {@link #HOLD_GROWS} of its
     * life, stays as thick as it started until {@link #HOLD_THINS}, and only
     * then thins away, so the cloud stands like a wall rather than fading
     * from the moment it is made.
     */
    public void hold(int i) {
        if (i >= 0 && i < capacity) {
            holds[i] = true;
        }
    }

    /** Of a held particle's life: the share it swells in, and where it starts to thin. */
    static final float HOLD_GROWS = 0.1F;
    static final float HOLD_THINS = 0.8F;

    /** How much of its full size a particle has at {@code t} of its life (0 to 1). */
    private float grown(int i, float t) {
        if (!holds[i]) {
            return t;
        }
        float g = 1F - Math.min(1F, t / HOLD_GROWS);
        return 1F - g * g;
    }

    /** Adds {@code (dx, dy, dz)} to particle {@code i}'s move a tick: a car driving through smoke shoves it. */
    public void push(int i, float dx, float dy, float dz) {
        if (i >= 0 && i < capacity && alive[i]) {
            vx[i] += dx;
            vy[i] += dy;
            vz[i] += dz;
        }
    }

    /** Particle {@code i} stays where it lands, as debris, while something keeps debris. */
    public void keep(int i) {
        if (i >= 0 && i < capacity) {
            stays[i] = true;
        }
    }

    /** One tick: every particle moves, ages, and those whose time is up go; {@code windX/Z} pushes the light ones. */
    public void tick(float windX, float windZ) {
        if (count == 0) {
            return;
        }
        boolean rain = Weather.raining();
        flowTime++;
        for (int p = 0; p < Math.min(plumes, PLUMES); p++) {
            plumeY[p] -= plumeRise[p];
            plumeR[p] += plumeRise[p] * 0.35F;
            plumeRise[p] *= PLUME_KEEPS;
            plumeTurn[p] *= PLUME_KEEPS;
        }
        for (int i = 0; i < capacity; i++) {
            if (!alive[i]) {
                continue;
            }
            if (swirl[i] > 0F) {
                stir(i, rain);
            }
            boolean beaten = rain && !streak[i] && lift[i] >= 0F && !isWater[i];
            if (beaten) {
                age[i] += RAIN_AGES;
            }
            if (++age[i] >= life[i]) {
                alive[i] = false;
                count--;
                continue;
            }
            x[i] += vx[i];
            y[i] += vy[i];
            z[i] += vz[i];
            spin[i] += turn[i];
            float keep = 1F - drag[i];
            vx[i] = vx[i] * keep + (streak[i] ? 0F : windX * drag[i]);
            vz[i] = vz[i] * keep + (streak[i] ? 0F : windZ * drag[i]);
            vy[i] = beaten ? vy[i] * keep - lift[i] * RAIN_LIFT + RAIN_SINKS : vy[i] * keep - lift[i];
            float under = floor[i] == GROUND ? Craters.SEEN.ground(x[i], z[i]) : floor[i]; // in a crater, its bowl or lip
            if (y[i] > under && vy[i] > 0F) {
                Strewn debris = stays[i] ? CarLooks.debris() : null;
                if (debris != null) {
                    // it stays where it fell
                    debris.drop(x[i], under, z[i], size0[i] * 2F, rgb[i], lift[i] < 0F ? CLOD : 3, spin[i]);
                    alive[i] = false;
                    count--;
                    continue;
                }
                // on the ground: a falling clod or spark bounces a little and skids
                y[i] = under;
                vy[i] = -vy[i] * 0.3F;
                vx[i] *= 0.6F;
                vz[i] *= 0.6F;
            }
        }
    }

    /** Puff {@code i} is carried by the eddies, its heat and its plume this tick. */
    private void stir(int i, boolean rain) {
        float px = x[i] + ox[i];
        float py = y[i] + oy[i];
        float pz = z[i] + oz[i];
        eddies(px, py, pz);
        float k = SWIRL_SPEED * swirl[i];
        float mx = flow[0] * k;
        float my = flow[1] * k * 0.7F;
        float mz = flow[2] * k;
        if (plumeOf[i] >= 0) {
            flow[0] = 0F;
            flow[1] = 0F;
            flow[2] = 0F;
            ring(plumeOf[i], px, py, pz);
            mx += flow[0];
            my += flow[1];
            mz += flow[2];
        }
        // heat lifts it (y grows downwards), less in the rain, and cools away
        my -= heat[i] * (rain ? RAIN_LIFT : 1F);
        heat[i] *= COOLS;
        if (wanders[i]) {
            ox[i] += mx - ox[i] * WANDER_BACK;
            oy[i] += my - oy[i] * WANDER_BACK;
            oz[i] += mz - oz[i] * WANDER_BACK;
        } else {
            x[i] += mx;
            y[i] += my;
            z[i] += mz;
        }
        // never below its floor
        float under = floor[i] == GROUND ? Craters.SEEN.ground(x[i], z[i]) : floor[i];
        if (y[i] + oy[i] > under) {
            oy[i] = Math.min(oy[i], under - y[i]);
            if (y[i] > under) {
                y[i] = under;
            }
        }
    }

    /**
     * True if a particle next to a car is drawn as a part of that car, among
     * its polygons by how far it is ({@link DrawQueue#near}), so a puff
     * thrown up beside a car shows neither through the car where the car is
     * in front of it nor behind the car where it is in front.
     */
    public boolean nearCars;

    /**
     * The colours given are already in the stage's light, worked out as the snow's are (the snow keeps its own
     * light; a night dims it): drawn only faded into the fog ({@link Canvas#shown}), not lit by the stage again (a
     * night stage's violet light made snow powder lavender).
     */
    public boolean inLight;

    /** Queues every live particle at its place, seen from the queue's eye. */
    public void queue(DrawQueue queue, int base) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        if (count == 0) {
            return;
        }
        for (int i = 0; i < capacity; i++) {
            if (alive[i]) {
                if (nearCars) {
                    queue.near(x[i] + ox[i], y[i] + oy[i], z[i] + oz[i], base + i);
                } else {
                    queue.at(x[i] + ox[i], y[i] + oy[i], z[i] + oz[i], base + i);
                }
            }
        }
    }

    /** Draws particle {@code i}. */
    public void draw(Canvas canvas, int i) {
        if (i < 0 || i >= capacity || !alive[i]) {
            return;
        }
        float t = age[i] / life[i];
        float fade;
        if (holds[i]) {
            fade = t < 0.03F ? t / 0.03F : t < HOLD_THINS ? 1F : 1F - (t - HOLD_THINS) / (1F - HOLD_THINS);
        } else {
            fade = t < 0.1F ? t / 0.1F : 1F - (t - 0.1F) / 0.9F;
        }
        float coverage = cover[i] * Math.max(0F, fade);
        if (coverage <= 0.02F) {
            return;
        }
        float px = x[i] + ox[i];
        float py = y[i] + oy[i];
        float pz = z[i] + oz[i];
        canvas.color(inLight ? canvas.shown(rgb[i], px, py, pz) : canvas.fog(rgb[i], px, py, pz));
        canvas.dither(coverage);
        float s = size0[i] + (size1[i] - size0[i]) * grown(i, t);
        if (streak[i]) {
            canvas.glow(1F);
            streak(i, s);
            canvas.moving(cx, cy, cz, vx[i], vy[i], vz[i], 4);
        } else {
            float next = size0[i] + (size1[i] - size0[i]) * grown(i, Math.min(1F, (age[i] + 1F) / life[i]));
            int n = lift[i] < 0F ? CLOD : PUFF;
            facing(i, s, next, n);
            canvas.moving(cx, cy, cz, mx, my, mz, n);
        }
    }

    /**
     * A polygon of {@code n} corners, radius {@code s}, facing the eye and
     * turned by the particle's spin; each corner's move takes it to where it
     * is at the next tick (radius {@code next}, turned a tick on, the
     * particle moved on), so the shape grows and turns smoothly.
     */
    private void facing(int i, float s, float next, int n) {
        float px = x[i] + ox[i];
        float py = y[i] + oy[i];
        float pz = z[i] + oz[i];
        float dx = px - eyeX;
        float dy = py - eyeY;
        float dz = pz - eyeZ;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1F) {
            len = 1F;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        // across: level and square to the view; up: square to both
        float ax = dz;
        float az = -dx;
        float al = (float) Math.sqrt(ax * ax + az * az);
        if (al < 1e-3F) {
            ax = 1F;
            az = 0F;
            al = 1F;
        }
        ax /= al;
        az /= al;
        float ux = dy * az;
        float uy = dz * ax - dx * az;
        float uz = -dy * ax;
        float step = (float) (2D * Math.PI / n);
        for (int k = 0; k < n; k++) {
            float a = spin[i] + k * step;
            float across = (float) Math.cos(a) * s;
            float up = (float) Math.sin(a) * s;
            float b = a + turn[i];
            float acrossNext = (float) Math.cos(b) * next;
            float upNext = (float) Math.sin(b) * next;
            cx[k] = px + ax * across + ux * up;
            cy[k] = py + uy * up;
            cz[k] = pz + az * across + uz * up;
            mx[k] = vx[i] + ax * (acrossNext - across) + ux * (upNext - up);
            my[k] = vy[i] + uy * (upNext - up);
            mz[k] = vz[i] + az * (acrossNext - across) + uz * (upNext - up);
        }
    }

    /** A streak from the particle back along its path, {@code w} wide. */
    private void streak(int i, float w) {
        float bx = x[i] - vx[i] * 0.7F;
        float by = y[i] - vy[i] * 0.7F;
        float bz = z[i] - vz[i] * 0.7F;
        // across the streak, level
        float dx = x[i] - bx;
        float dz = z[i] - bz;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        float ax = len < 1e-3F ? w : -dz / len * w;
        float az = len < 1e-3F ? 0F : dx / len * w;
        cx[0] = bx - ax;
        cy[0] = by - w;
        cz[0] = bz - az;
        cx[1] = x[i] - ax;
        cy[1] = y[i] - w;
        cz[1] = z[i] - az;
        cx[2] = x[i] + ax;
        cy[2] = y[i] + w;
        cz[2] = z[i] + az;
        cx[3] = bx + ax;
        cy[3] = by + w;
        cz[3] = bz + az;
    }
}
