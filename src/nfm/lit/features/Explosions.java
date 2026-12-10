package nfm.lit.features;

import static nfm.lit.features.Synth.decay;
import static nfm.lit.features.Synth.pcm;

import nfm.lit.audio.Sound3D;
import nfm.lit.features.Synth.Noise;
import nfm.lit.features.sounds.Recordings;

/**
 * The look and the sound of an explosion, shared by the extras that make
 * one (dynamite, the bomb, an exploding wreck): a fireball of dithered
 * puffs, clods of earth and sparks, a crater left in the road, the bang,
 * the game's white flash and the controller's rumble, and the smoke.
 * <p>
 * The smoke is dynamic: a thick, wide cloud that stands on the ground for
 * most of twenty seconds, a column that rises from the blast and a low ring
 * that rolls out along the ground. From then on it lives with what is
 * around it: it drifts with the race's wind ({@link Wind}), stays on top of
 * the ground it was made over, is shoved aside and dragged along by every
 * car that drives through it, and a later explosion blows the smoke that is
 * still there outwards.
 * <p>
 * It is a look only, made after real ticks from a copy of the race
 * ({@link RaceView}); the race half is {@link BlastPush}. Each extra keeps
 * one of its own and gives it a share of its draw items: craters at
 * {@code base + 0..15}, particles from {@code base + }{@link #PARTICLES_AT}.
 */
public final class Explosions {

    /** The clips: a big explosion (dynamite, a wreck) and the bomb's bang. */
    public static final String BLAST = "xpl-blast";
    public static final String BANG = "xpl-bang";

    /** Craters kept for the race; the oldest makes way. */
    public static final int CRATERS = 16;
    /** Where the particles' draw items start, after the craters'. */
    public static final int PARTICLES_AT = 100;
    /** Draw items one of these needs. */
    public static final int ITEMS = PARTICLES_AT + 6000;

    /** The fireball's colours, from its white-hot middle out. */
    private static final int[] FIRE = {0xFFE48A, 0xFFB43C, 0xFF7A1E, 0xE8501A};
    /** An explosion of size 1 this near a player's car flashes their screen and is heard in Classic sound. */
    private static final float NEAR_PLAYER = 6000F;
    /** It shakes a controller within this far, by how near. */
    private static final float RUMBLE_REACH = 830F;
    /** It blows the smoke already there outwards within this far, this fast at its middle. */
    private static final float WAVE_REACH = 900F;
    private static final float WAVE_PUSH = 14F;
    /**
     * A car shoves smoke within this much more than its radius aside, and drags it along within twice that:
     * hard enough that a car through the cloud leaves a tunnel behind it, and the cloud swirls in its wake.
     */
    private static final float CAR_REACH = 140F;
    private static final float CAR_ASIDE = 7F;
    private static final float CAR_ALONG = 0.12F;
    private static final float WAKE_ALONG = 0.03F;
    /** How long the lasting cloud's puffs hang, and their drag. */
    private static final float CLOUD_TICKS = 19F * 20F;
    private static final float CLOUD_DRAG = 0.12F;
    private static final float CAR_UP = 200F;

    /* the craters: a scorched patch, a bowl this deep and a raised lip, in rings of this many sides */
    private static final int SIDES = 16;
    /**
     * A crater of size 1: how deep its bowl is, how wide its floor and its mouth are, and where its lip
     * crests and ends and how far its scorch reaches (radii). Four times the ground a crater used to cover
     * (the owner, 2026-12-01: "craters about 4x larger"), twice as wide, a little deeper.
     */
    public static final float DEPTH = 28F;
    public static final float FLOOR = 70F;
    public static final float MOUTH = 184F;
    private static final float CREST = 236F;
    private static final float LIP_END = 300F;
    private static final float SCORCH = 400F;
    private static final float LIP = 11F;
    private static final int SOOT = 0x2A241E;
    private static final float[] RING_COS = new float[SIDES + 1];
    private static final float[] RING_SIN = new float[SIDES + 1];

    static {
        for (int k = 0; k <= SIDES; k++) {
            double a = k * 2D * Math.PI / SIDES;
            RING_COS[k] = (float) Math.cos(a);
            RING_SIN[k] = (float) Math.sin(a);
        }
    }

    /* light from above, a little from the side (y grows downwards) */

    private static boolean soundsMade;

    /** The particles: the owner may add its own (a throw's sparks). */
    public final Particles particles = new Particles(ITEMS - PARTICLES_AT);
    private final String owner;
    private final Dice dice;
    private final float[] wind = new float[2];
    private final float[] at = new float[3];

    private final float[] craterX = new float[CRATERS];
    private final float[] craterY = new float[CRATERS];
    private final float[] craterZ = new float[CRATERS];
    private final float[] craterSize = new float[CRATERS];
    /** The crater was dug in the race ({@link Craters}): drawn as the bowl the wheels drive in. */
    private final boolean[] craterDug = new boolean[CRATERS];
    private int craters;

    private int groundColor = SOOT;
    private float eyeX;
    private float eyeY;
    private float eyeZ;

    private final float[] px = new float[Canvas.MAX_CORNERS];
    private final float[] py = new float[Canvas.MAX_CORNERS];
    private final float[] pz = new float[Canvas.MAX_CORNERS];

    /** The explosions of extra {@code owner} (its id: its dice are its own). */
    public Explosions(String owner) {
        this.owner = owner;
        dice = new Dice(0L, owner);
    }

    /** Makes the explosions' sounds, once for the game: recordings, with a synthesised boom if one is missing. */
    public static synchronized void sounds() {
        if (soundsMade) {
            return;
        }
        soundsMade = true;
        if (!Recordings.give(BLAST, "blast", true)) {
            Recordings.give(BLAST, boom(2.4F, 35F), 22050, true);
        }
        if (!Recordings.give(BANG, "bang", true)) {
            Recordings.give(BANG, boom(1.2F, 60F), 22050, true);
        }
    }

    /** A race starts: no smoke, no craters, the race's wind. */
    public void start(RaceView r) {
        particles.clear();
        feeds = 0;
        java.util.Arrays.fill(feedLeft, 0);
        craters = 0;
        heard = 0;
        dice.reset(r.seed, owner);
        Wind.of(r.seed, wind);
        groundColor = r.groundColor;
    }

    /** The wind the smoke drifts with, along x and z, units a tick. */
    public float windX() {
        return wind[0];
    }

    public float windZ() {
        return wind[1];
    }

    /** Craters left so far in this race (more than {@link #CRATERS}: the oldest are gone). */
    public int craters() {
        return craters;
    }

    /** How far crater {@code i}'s scorch reaches from its middle, units (a crater left so far, the oldest 0). */
    public float craterReach(int i) {
        return SCORCH * craterSize[i];
    }

    /** The explosions of this race that had a sound of their own. */
    public int heard;

    /**
     * An explosion at {@code (x, y, z)} over ground at {@code ground}:
     * {@code size} 1 for a dynamite stick, smaller for less. It leaves a
     * crater if {@code crater}, plays clip {@code clip} there (null for an
     * explosion that is only seen: a wreck's), and flashes the screen of a
     * player near it if {@code flash}.
     */
    public void explode(RaceView r, float x, float y, float z, float ground, boolean crater, float size,
            String clip, boolean flash) {
        GameHooks hooks = Features.hooks();
        groundColor = r.groundColor;
        skyColor = r.skyColor;
        nowTick = r.tick;
        float nearest = Float.MAX_VALUE;
        int nearestPlayer = 0;
        float rumble = RUMBLE_REACH * size;
        for (int p = 0; p < r.humans && p < r.cars; p++) {
            float dx = r.x[p] - x;
            float dy = r.y[p] - y;
            float dz = r.z[p] - z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < nearest) {
                nearest = d;
                nearestPlayer = p;
            }
            if (d < rumble) {
                hooks.rumble(p, 250F * size * (1F - d / rumble));
            }
        }
        float near = NEAR_PLAYER * Math.min(1F, size + 0.25F);
        if (clip == null) {
            // seen only
        } else if (hooks.sound3d()) {
            heard++;
            Sound3D.pointSound(x, y, z, clip, 1.4F * (float) Math.sqrt(size), dice.between(0.94F, 1.06F));
        } else {
            heard++;
            if (nearest < near) {
                hooks.classic(nearestPlayer, clip, GameHooks.PLAY);
            }
        }
        if (flash && nearest < near) {
            hooks.flash();
        }
        wave(x, y, z, size);
        fireball(x, y - 30F * size, z, size);
        smoke(x, y - 20F * size, z, ground, size);
        debris(x, y - 10F, z, ground, size);
        float cratered = size;
        if (crater) {
            int i = craters % CRATERS;
            craterX[i] = x;
            craterY[i] = ground;
            craterZ[i] = z;
            int dug = Craters.SEEN.at(x, z, 1F);
            craterDug[i] = dug >= 0;
            craterSlot[i] = dug;
            craterTick[i] = r.tick;
            // a crater dug in the race is drawn exactly as the wheels find it; any other a little bigger or smaller
            craterSize[i] = dug >= 0 ? Craters.SEEN.size(dug) : size * dice.between(0.85F, 1.15F);
            cratered = craterSize[i];
            craters++;
        }
        Weather.blast(x, ground, z, cratered);
    }

    /** The smoke already there is blown outwards, the nearest the most. */
    private void wave(float x, float y, float z, float size) {
        if (particles.count() == 0) {
            return;
        }
        float reach = WAVE_REACH * size;
        float[] p = at;
        for (int i = 0; i < particles.capacity(); i++) {
            if (!particles.isPuff(i) || !particles.position(i, p)) {
                continue;
            }
            float dx = p[0] - x;
            float dy = p[1] - y;
            float dz = p[2] - z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d >= reach || d < 1F) {
                continue;
            }
            float push = WAVE_PUSH * size * (1F - d / reach) / d;
            particles.push(i, dx * push, dy * push * 0.5F, dz * push);
        }
    }

    /** Glowing orange and yellow puffs that swell fast and are gone in about 0.6 s. */
    private void fireball(float x, float y, float z, float size) {
        int n = Math.max(6, (int) (16F * size));
        for (int k = 0; k < n; k++) {
            float a = dice.between(0F, 6.2832F);
            float out = dice.between(3F, 11F) * size;
            particles.add(x + dice.between(-30F, 30F) * size, y + dice.between(-30F, 20F) * size,
                    z + dice.between(-30F, 30F) * size, (float) Math.cos(a) * out, dice.between(-9F, -2F) * size,
                    (float) Math.sin(a) * out, dice.between(9F, 13F), dice.between(30F, 55F) * size,
                    dice.between(130F, 190F) * size, FIRE[k % FIRE.length], 0.95F, 0.22F, 0.5F, false);
        }
    }

    /*
     * The smoke (the owner, 2026-12-01: "much stronger and wider, physically
     * present like CS:GO smoke, and moved by driving through it"; 2026-12-10:
     * "a lot more dynamic ... like usual nvidia phsyx smoke demos. A lot
     * more smoke ... a lot more+a lot smaller particles"): thousands of small
     * puffs, not a few wide ones, carried by the eddies ({@link Particles#swirl}):
     * a lasting cloud that stands on the ground like a wall and billows in
     * place, a hot column fed from the blast for its first second and a half
     * that climbs and rolls over into a mushroom on its plume's vortex ring,
     * and a low ring of smoke and dust rolling out along the ground.
     */
    /** The lasting cloud's puffs for a size 1 blast, how far out it reaches, and how big a puff grows. */
    static final float WALL_PUFFS = 1500F;
    static final float WALL_REACH = 390F;
    public static final float WALL_SIZE = 72F;
    /** The column: puffs a tick for a size 1 blast, for this many ticks, and how big a puff grows. */
    static final float COLUMN_PUFFS = 26F;
    static final int COLUMN_TICKS = 30;
    static final float COLUMN_SIZE = 66F;
    /** The ring rolling out along the ground: puffs for a size 1 blast. */
    static final float RING_PUFFS = 260F;
    /** Columns being fed at once. */
    private static final int FEEDS = 8;
    private final float[] feedX = new float[FEEDS];
    private final float[] feedY = new float[FEEDS];
    private final float[] feedZ = new float[FEEDS];
    private final float[] feedGround = new float[FEEDS];
    private final float[] feedSize = new float[FEEDS];
    private final int[] feedLeft = new int[FEEDS];
    private final int[] feedPlume = new int[FEEDS];
    private int feeds;

    private void smoke(float x, float y, float z, float ground, float size) {
        int cloud = Math.max(60, (int) (WALL_PUFFS * size));
        float reach = WALL_REACH * size;
        for (int k = 0; k < cloud; k++) {
            // a place in a low dome: spread evenly round, more of them out towards the edge
            float a = dice.between(0F, 6.2832F);
            float out = reach * (float) Math.sqrt(dice.between(0.01F, 1F));
            float up = (reach * 0.6F) * (1F - out / reach * 0.65F) * dice.between(0.05F, 1F);
            // it bursts out there: with this drag a puff goes its first move over the drag before it stops
            float dx = (float) Math.cos(a) * out * CLOUD_DRAG;
            float dz = (float) Math.sin(a) * out * CLOUD_DRAG;
            float dy = -up * CLOUD_DRAG;
            // lit from above: the top of the cloud pale, its foot darker and dustier
            float lit = up / (reach * 0.6F);
            int grey = (int) (96F + 86F * lit + dice.between(-16F, 16F));
            int rgb = Rgb.blend(grey << 16 | grey << 8 | (grey + 4), groundColor, 0.14F - 0.1F * lit);
            // thick at its heart, see-through towards its edge, so it reads as smoke and not as a rock
            float cover = 0.92F - 0.42F * (out / reach);
            float grows = WALL_SIZE * size * dice.between(0.7F, 1.15F);
            int puff = particles.add(x + dice.between(-20F, 20F) * size, ground - 25F * size,
                    z + dice.between(-20F, 20F) * size, dx, dy, dz, dice.between(CLOUD_TICKS * 0.85F, CLOUD_TICKS),
                    grows * 0.3F, grows, rgb, cover, CLOUD_DRAG, 0.002F, false);
            particles.hold(puff);
            particles.floor(puff, ground - 12F * size);
            particles.swirl(puff, dice.between(0.35F, 0.6F), 0F, -1);
            particles.wander(puff);
        }
        // the column, fed from here for its first second and a half
        int f = feeds++ % FEEDS;
        feedX[f] = x;
        feedY[f] = y;
        feedZ[f] = z;
        feedGround[f] = ground;
        feedSize[f] = size;
        feedLeft[f] = COLUMN_TICKS;
        feedPlume[f] = particles.plume(x, ground, z, size);
        feedColumn(f);
        int ring = Math.max(20, (int) (RING_PUFFS * size));
        float first = dice.between(0F, 6.2832F);
        for (int k = 0; k < ring; k++) {
            float a = first + k * 6.2832F / ring + dice.between(-0.05F, 0.05F);
            float out = dice.between(9F, 22F) * size;
            int grey = (int) dice.between(72F, 116F);
            int rgb = Rgb.blend(grey << 16 | grey << 8 | grey, groundColor, 0.4F);
            int puff = particles.add(x + (float) Math.cos(a) * 50F * size, ground - dice.between(8F, 30F),
                    z + (float) Math.sin(a) * 50F * size, (float) Math.cos(a) * out, dice.between(-0.8F, 0F),
                    (float) Math.sin(a) * out, dice.between(120F, 200F), dice.between(14F, 22F) * size,
                    dice.between(50F, 85F) * size, rgb, 0.75F, 0.08F, 0F, false);
            particles.floor(puff, ground - 6F);
            particles.swirl(puff, dice.between(0.6F, 1F), 0F, -1);
        }
    }

    /** A tick of column {@code f}: hot puffs off the blast, climbing on its plume. */
    private void feedColumn(int f) {
        float size = feedSize[f];
        int n = Math.max(4, (int) (COLUMN_PUFFS * size * (0.4F + feedLeft[f] / (float) COLUMN_TICKS)));
        for (int k = 0; k < n; k++) {
            float a = dice.between(0F, 6.2832F);
            float out = dice.between(0F, 85F) * size;
            // hottest and darkest at first, paler as the fire dies
            float young = feedLeft[f] / (float) COLUMN_TICKS;
            int grey = (int) (dice.between(40F, 70F) + 50F * (1F - young));
            int rgb = grey << 16 | (grey - 3) << 8 | (grey - 6);
            float grows = COLUMN_SIZE * size * dice.between(0.6F, 1.2F);
            int puff = particles.add(feedX[f] + (float) Math.cos(a) * out, feedGround[f] - dice.between(10F, 50F) * size,
                    feedZ[f] + (float) Math.sin(a) * out, (float) Math.cos(a) * dice.between(0.5F, 3F) * size,
                    dice.between(-6F, -2F) * size, (float) Math.sin(a) * dice.between(0.5F, 3F) * size,
                    dice.between(170F, 240F), grows * 0.3F, grows, rgb, 0.85F, 0.06F, 0F, false);
            particles.floor(puff, feedGround[f] - 15F);
            particles.swirl(puff, dice.between(0.8F, 1.4F), dice.between(9F, 15F) * (0.5F + 0.5F * young) * (float) Math.sqrt(size),
                    feedPlume[f]);
        }
        feedLeft[f]--;
    }

    /** Clods of earth thrown up and falling back, and sparks. */
    private void debris(float x, float y, float z, float ground, float size) {
        int clods = Math.max(4, (int) (16F * size));
        for (int k = 0; k < clods; k++) {
            float a = dice.between(0F, 6.2832F);
            float out = dice.between(5F, 15F) * size;
            int clod = particles.add(x, y, z, (float) Math.cos(a) * out, dice.between(-26F, -11F) * size,
                    (float) Math.sin(a) * out, dice.between(30F, 45F), dice.between(6F, 11F), 6F, k % 3 == 0
                            ? 0x3A2E22 : 0x5C4A34, 1F, 0.02F, -1.3F, false);
            particles.floor(clod, ground);
        }
        int sparks = Math.max(4, (int) (12F * size));
        for (int k = 0; k < sparks; k++) {
            float a = dice.between(0F, 6.2832F);
            float out = dice.between(18F, 36F) * size;
            int spark = particles.add(x, y, z, (float) Math.cos(a) * out, dice.between(-24F, -6F),
                    (float) Math.sin(a) * out, dice.between(7F, 12F), 3F, 2F, 0xFFD27A, 1F, 0.05F, -0.9F, true);
            particles.floor(spark, ground);
        }
    }

    /**
     * A real tick has ended: every car in the smoke shoves it aside and
     * drags it along, a little of it follows in the car's wake, and all of
     * it moves on with the wind.
     */
    public void tick(RaceView r) {
        nowTick = r.tick;
        skyColor = r.skyColor;
        for (int f = 0; f < Math.min(feeds, FEEDS); f++) {
            if (feedLeft[f] > 0) {
                feedColumn(f);
            }
        }
        if (particles.count() == 0) {
            return;
        }
        float[] p = at;
        for (int i = 0; i < particles.capacity(); i++) {
            if (!particles.isPuff(i) || !particles.position(i, p)) {
                continue;
            }
            for (int c = 0; c < r.cars; c++) {
                float dx = p[0] - r.x[c];
                float dy = p[1] - r.y[c];
                float dz = p[2] - r.z[c];
                float reach = r.radius[c] + CAR_REACH;
                float wake = reach * 2F;
                float d2 = dx * dx + dz * dz;
                if (d2 > wake * wake || Math.abs(dy) > CAR_UP) {
                    continue;
                }
                float d = (float) Math.sqrt(d2) + 1F;
                if (d < reach) {
                    float shove = CAR_ASIDE * (1F - d / reach);
                    particles.push(i, r.vx[c] * CAR_ALONG + dx / d * shove, -0.4F, r.vz[c] * CAR_ALONG + dz / d * shove);
                } else {
                    float share = WAKE_ALONG * (1F - d / wake);
                    particles.push(i, r.vx[c] * share, 0F, r.vz[c] * share);
                }
            }
        }
        particles.tick(wind[0], wind[1]);
    }

    /* ------------------------------------------------------------ drawing */

    /** Queues the craters and the particles: items {@code base + 0..}{@link #ITEMS}. */
    public void queue(DrawQueue queue, int base) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        for (int i = 0; i < Math.min(craters, CRATERS); i++) {
            queue.ground(base + i);
        }
        particles.queue(queue, base + PARTICLES_AT);
    }

    /** Draws item {@code item} (less the base given to {@link #queue}). */
    public void draw(Canvas canvas, int item) {
        if (item >= PARTICLES_AT) {
            particles.draw(canvas, item - PARTICLES_AT);
        } else if (item >= 0 && item < CRATERS) {
            crater(canvas, item);
        }
    }

    /** Crater {@code i}: a scorched patch, then a bowl inside a raised lip, its faces shaded by their slope. */
    private void crater(Canvas canvas, int i) {
        if (craterDug[i]) {
            bowl(canvas, i);
            return;
        }
        float x = craterX[i];
        float y = craterY[i];
        float z = craterZ[i];
        float s = craterSize[i];
        int ground = groundColor;
        int burnt = Rgb.blend(ground, SOOT, 0.7F);
        int earth = Rgb.blend(ground, 0x5A4A38, 0.6F);
        // the scorched patch, see-through
        canvas.dither(0.55F);
        canvas.color(canvas.fog(Rgb.blend(ground, 0x141210, 0.8F), x, y, z));
        for (int k = 0; k < SIDES; k++) {
            px[k] = x + RING_COS[k] * SCORCH * s;
            py[k] = y - 0.5F;
            pz[k] = z + RING_SIN[k] * SCORCH * s;
        }
        canvas.world(px, py, pz, SIDES);
        canvas.dither(1F);
        // the bowl's floor
        canvas.color(canvas.fog(Rgb.lit(burnt, 0F, -1F, 0F), x, y, z));
        for (int k = 0; k < SIDES; k++) {
            px[k] = x + RING_COS[k] * FLOOR * s;
            py[k] = y + DEPTH * s;
            pz[k] = z + RING_SIN[k] * FLOOR * s;
        }
        canvas.world(px, py, pz, SIDES);
        // the rings, the far side first
        double eye = Math.atan2(eyeZ - z, eyeX - x);
        int start = (int) Math.round((eye + Math.PI) / (2D * Math.PI) * SIDES);
        for (int n = 0; n < SIDES; n++) {
            int k = Math.floorMod(start + (n % 2 == 0 ? n / 2 : -(n + 1) / 2), SIDES);
            ring(canvas, x, y, z, k, FLOOR * s, DEPTH * s, MOUTH * s, 0F, burnt);
            ring(canvas, x, y, z, k, MOUTH * s, 0F, CREST * s, -LIP * s, earth);
            ring(canvas, x, y, z, k, CREST * s, -LIP * s, LIP_END * s, 0F, earth);
        }
    }

    /*
     * A dug crater's bowl: rings at these shares of its mouth, then of the
     * lip, out to where the lip ends, two corners to each of its outline's
     * lobes round (Craters.LOBES), so each lobe's edge is straight and the
     * crater is drawn in big angular chunks; every corner is on the race's
     * ground (Craters.ground: other craters' bowls added in where they
     * overlap), so the facets are where the wheels go.
     */
    private static final float[] BOWL_RINGS = {0F, 0.2F, 0.38F, 0.54F, 0.68F, 0.8F, 0.9F, 1F};
    private static final float[] LIP_RINGS = {0.5F, 1F, 1.5F, 2F};
    private static final int BOWL_SIDES = 2 * Craters.LOBES;
    private static final float[] BOWL_COS = new float[BOWL_SIDES + 1];
    private static final float[] BOWL_SIN = new float[BOWL_SIDES + 1];

    static {
        for (int k = 0; k <= BOWL_SIDES; k++) {
            double a = k * 2D * Math.PI / BOWL_SIDES;
            BOWL_COS[k] = (float) Math.cos(a);
            BOWL_SIN[k] = (float) Math.sin(a);
        }
    }

    private static final int RINGS = BOWL_RINGS.length + LIP_RINGS.length;
    private final float[] bowlR = new float[RINGS];
    /* each corner of the bowl: x, the ground's height, z */
    private final float[] gx = new float[RINGS * (BOWL_SIDES + 1)];
    private final float[] gy = new float[RINGS * (BOWL_SIDES + 1)];
    private final float[] gz = new float[RINGS * (BOWL_SIDES + 1)];
    private final float[] faceFar = new float[RINGS * BOWL_SIDES];
    private final int[] faceOrder = new int[RINGS * BOWL_SIDES];

    /** The race's crater a drawn one is (its slot in Craters.SEEN), -1 for one only drawn. */
    private final int[] craterSlot = new int[CRATERS];
    /** The tick each crater was dug, and the last real tick: rain and snow gather in a crater as the race goes on. */
    private final int[] craterTick = new int[CRATERS];
    private int nowTick;

    /*
     * Rain and snow gather in a crater (the owner, 2026-12-10: "Rain should
     * collect + snow"): water, or snow, lies in its bowl at a level that
     * rises from its bottom to this share of its depth over this many ticks.
     */
    public static final float FILL_SHARE = 0.4F;
    static final float FILL_TICKS = 19F * 20F;
    /** Water in a crater: how much of the sky it shows, the rest a dark green-grey, and how much of each pixel it covers. */
    private static final float WATER_SKY = 0.45F;
    private static final int WATER_DARK = 0x1E2A2C;
    private static final int SNOW_FILL = 0xEEF1F6;
    /** How white snow settling turns a crater's bowl and lip, and how much darker rain leaves them, once {@link #FILL_TICKS} have passed. */
    private static final float SNOW_SETTLES = 0.92F;
    private static final float WET_DARKENS = 0.25F;
    /** How much of the crater being drawn snow covers now. */
    private float snowCover;
    /** Rubble on a crater's lip: blocks, and how big a stick's are. */
    static final int RUBBLE = 16;
    static final float RUBBLE_BIG = 30F;
    /** For the checks: water and snow polygons, and rubble blocks, drawn in the last crater drawn. */
    public int filled;
    public int rubble;
    /** For the checks: the bowl's and the lip's facets drawn in the last crater drawn, right after its scorched patch. */
    public int facets;

    /**
     * Dug crater {@code i}: the scorched patch, then the bowl's and the
     * lip's facets, the farthest first, each lit by its slope, the bowl
     * burnt and the lip thrown-up earth, each facet a shade apart, then the
     * rain or snow gathered in it and the rubble on its lip.
     */
    private void bowl(Canvas canvas, int i) {
        float x = craterX[i];
        float y = craterY[i];
        float z = craterZ[i];
        float s = craterSize[i];
        int slot = craterSlot[i];
        int ground = groundColor;
        int burnt = Rgb.blend(ground, SOOT, 0.7F);
        int earth = Rgb.blend(ground, 0x5A4A38, 0.6F);
        // as the race goes on, snow settles on the bare bowl and lip again; rain darkens them wet
        float settled = Math.min(1F, Math.max(0F, (nowTick - craterTick[i]) / FILL_TICKS));
        snowCover = Weather.snowing() ? SNOW_SETTLES * settled : 0F;
        if (Weather.raining()) {
            burnt = Rgb.blend(burnt, 0x000000, WET_DARKENS * settled);
            earth = Rgb.blend(earth, 0x000000, WET_DARKENS * settled);
        }
        // the scorched patch, see-through; fresh snow covers it again
        if (snowCover < 0.85F) {
            canvas.dither(0.55F * (1F - snowCover));
            canvas.color(canvas.fog(Rgb.blend(ground, 0x141210, 0.8F), x, y, z));
            for (int k = 0; k < SIDES; k++) {
                px[k] = x + RING_COS[k] * SCORCH * s;
                py[k] = y - 0.5F;
                pz[k] = z + RING_SIN[k] * SCORCH * s;
            }
            canvas.world(px, py, pz, SIDES);
        }
        canvas.dither(1F);
        int rings = 0;
        for (float share : BOWL_RINGS) {
            bowlR[rings++] = share * Craters.MOUTH * s;
        }
        for (float share : LIP_RINGS) {
            bowlR[rings++] = (Craters.MOUTH + share * 0.5F * (Craters.LIP_END - Craters.MOUTH)) * s;
        }
        for (int k = 0; k <= BOWL_SIDES; k++) {
            float out = slot >= 0 ? Craters.SEEN.outline(slot, BOWL_COS[k], BOWL_SIN[k]) : 1F;
            for (int n = 0; n < rings; n++) {
                int at = n * (BOWL_SIDES + 1) + k;
                gx[at] = x + BOWL_COS[k] * bowlR[n] * out;
                gz[at] = z + BOWL_SIN[k] * bowlR[n] * out;
                gy[at] = Craters.SEEN.ground(gx[at], gz[at]);
            }
        }
        int faces = 0;
        for (int n = 0; n + 1 < rings; n++) {
            for (int k = 0; k < BOWL_SIDES; k++) {
                int a = n * (BOWL_SIDES + 1) + k;
                int b = a + BOWL_SIDES + 2;
                float dx = (gx[a] + gx[b]) * 0.5F - eyeX;
                float dy = (gy[a] + gy[b]) * 0.5F - eyeY;
                float dz = (gz[a] + gz[b]) * 0.5F - eyeZ;
                faceFar[faces] = dx * dx + dy * dy + dz * dz;
                faceOrder[faces++] = n * BOWL_SIDES + k;
            }
        }
        sortFarFirst(faces);
        facets = faces;
        for (int f = 0; f < faces; f++) {
            int n = faceOrder[f] / BOWL_SIDES;
            int k = faceOrder[f] % BOWL_SIDES;
            int rgb = bowlR[n] < Craters.MOUTH * s - 1F ? burnt : earth;
            // chunky: each facet a clear shade of its own, as broken rock is
            float shade = 0.82F + 0.3F * facetHash(n, k, i);
            facet(canvas, n, k, shaded(rgb, shade));
        }
        fill(canvas, i, x, y, z, s);
        rubble(canvas, i, x, z, s, earth, burnt);
    }

    /** Side {@code k} of ring {@code n}: the corners {@link #gx} holds, lit by its slope. */
    private void facet(Canvas canvas, int n, int k, int rgb) {
        int a = n * (BOWL_SIDES + 1) + k;
        int b = a + 1;
        int c = b + BOWL_SIDES + 1;
        int d = a + BOWL_SIDES + 1;
        int m = 0;
        px[m] = gx[a];
        py[m] = gy[a];
        pz[m++] = gz[a];
        if (bowlR[n] > 0F) {
            px[m] = gx[b];
            py[m] = gy[b];
            pz[m++] = gz[b];
        }
        px[m] = gx[c];
        py[m] = gy[c];
        pz[m++] = gz[c];
        px[m] = gx[d];
        py[m] = gy[d];
        pz[m++] = gz[d];
        // the facet's normal from two of its edges (y grows downwards: up is -y)
        float ux = gx[c] - gx[a];
        float uy = gy[c] - gy[a];
        float uz = gz[c] - gz[a];
        float vx = gx[d] - gx[b];
        float vy = gy[d] - gy[b];
        float vz = gz[d] - gz[b];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4F) {
            nx = 0F;
            ny = -1F;
            nz = 0F;
        } else {
            nx /= len;
            ny /= len;
            nz /= len;
            if (ny > 0F) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
        }
        // Rgb.light takes a face's normal turned into it (the light's own way round): the facet's is out of the ground
        canvas.color(canvas.fog(Rgb.blend(Rgb.lit(rgb, -nx, -ny, -nz), Rgb.lit(SNOW_FILL, -nx, -ny, -nz), snowCover),
                (gx[a] + gx[c]) * 0.5F, (gy[a] + gy[c]) * 0.5F,
                (gz[a] + gz[c]) * 0.5F));
        canvas.world(px, py, pz, m);
    }

    /**
     * The rain or the snow gathered in crater {@code i}: a level surface at
     * the height it has risen to, out to where the bowl rises above it along
     * each corner's way, water dark with a little of the sky in it and dimpled
     * by drops, or white snow.
     */
    private void fill(Canvas canvas, int i, float x, float y, float z, float s) {
        filled = 0;
        boolean rain = Weather.raining();
        if (!rain && !Weather.snowing()) {
            return;
        }
        float bottom = Craters.SEEN.ground(x, z);
        float depth = bottom - Craters.GROUND;
        float share = FILL_SHARE * Math.min(1F, (nowTick - craterTick[i]) / FILL_TICKS);
        if (depth < 4F || share <= 0.01F) {
            return;
        }
        float level = bottom - depth * share;
        int slot = craterSlot[i];
        for (int k = 0; k < BOWL_SIDES; k++) {
            // along this corner's way, the farthest out the bowl is still below the level
            float lo = 0F;
            float hi = Craters.MOUTH * s * (1F + Craters.RAGGED);
            for (int step = 0; step < 10; step++) {
                float mid = (lo + hi) * 0.5F;
                if (Craters.SEEN.ground(x + BOWL_COS[k] * mid, z + BOWL_SIN[k] * mid) > level) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            fillX[k] = x + BOWL_COS[k] * lo;
            fillZ[k] = z + BOWL_SIN[k] * lo;
        }
        int rgb = rain ? Rgb.blend(WATER_DARK, skyColor, WATER_SKY) : SNOW_FILL;
        canvas.color(canvas.fog(Rgb.lit(rgb, 0F, 1F, 0F), x, level, z)); // level, facing up (see facet)
        canvas.dither(rain ? 0.9F : 1F);
        for (int k = 0; k < BOWL_SIDES; k++) {
            px[0] = x;
            py[0] = level;
            pz[0] = z;
            px[1] = fillX[k];
            py[1] = level;
            pz[1] = fillZ[k];
            px[2] = fillX[(k + 1) % BOWL_SIDES];
            py[2] = level;
            pz[2] = fillZ[(k + 1) % BOWL_SIDES];
            canvas.world(px, py, pz, 3);
            filled++;
        }
        if (rain) {
            // drops dimpling it: small pale rings, new ones each tick
            canvas.color(canvas.fog(Rgb.blend(skyColor, 0xFFFFFF, 0.5F), x, level, z));
            canvas.dither(0.6F);
            float reach = Craters.MOUTH * s * 0.5F * (float) Math.sqrt(share / FILL_SHARE);
            for (int d = 0; d < 10; d++) {
                float a = facetHash(d, nowTick, i) * 6.2832F;
                float r = reach * (float) Math.sqrt(facetHash(nowTick, d, i + 7));
                float cx = x + (float) Math.cos(a) * r;
                float cz = z + (float) Math.sin(a) * r;
                float w = 5F + 4F * facetHash(d, i, nowTick);
                for (int c = 0; c < 4; c++) {
                    double b = c * Math.PI / 2D;
                    px[c] = cx + (float) Math.cos(b) * w;
                    py[c] = level - 0.5F;
                    pz[c] = cz + (float) Math.sin(b) * w;
                }
                canvas.world(px, py, pz, 4);
            }
        }
        canvas.dither(1F);
    }

    private final float[] fillX = new float[BOWL_SIDES];
    private final float[] fillZ = new float[BOWL_SIDES];
    private int skyColor = 0x8090A0;

    /**
     * Chunks of rubble thrown onto crater {@code i}'s lip: blocks of earth and
     * burnt ground lying at odd angles, each its own from the crater, standing
     * on the race's ground.
     */
    private void rubble(Canvas canvas, int i, float x, float z, float s, int earth, int burnt) {
        rubble = 0;
        int slot = craterSlot[i];
        int blocks = Math.max(6, (int) (RUBBLE * s));
        for (int b = 0; b < blocks; b++) {
            float a = facetHash(b, 3, i) * 6.2832F;
            float ca = (float) Math.cos(a);
            float sa = (float) Math.sin(a);
            float out = slot >= 0 ? Craters.SEEN.outline(slot, ca, sa) : 1F;
            float r = (Craters.MOUTH + (Craters.LIP_END - Craters.MOUTH) * (0.15F + 0.9F * facetHash(b, 5, i))) * s
                    * out;
            float bx = x + ca * r;
            float bz = z + sa * r;
            float by = Craters.SEEN.ground(bx, bz);
            float half = RUBBLE_BIG * s * (0.35F + 0.65F * facetHash(b, 7, i)) * 0.5F;
            float tall = half * (0.6F + 0.8F * facetHash(b, 9, i));
            float yaw = facetHash(b, 11, i) * 6.2832F;
            block(canvas, bx, by + tall * 0.25F, bz, half, tall, yaw, b % 3 == 0 ? burnt : earth,
                    0.85F + 0.25F * facetHash(b, 13, i));
            rubble++;
        }
    }

    /** A block {@code 2 half} wide and {@code tall} high standing on {@code (bx, by, bz)}, turned {@code yaw}: its faces turned to the eye, then its top. */
    private void block(Canvas canvas, float bx, float by, float bz, float half, float tall, float yaw, int rgb,
            float shade) {
        float c = (float) Math.cos(yaw) * half;
        float s = (float) Math.sin(yaw) * half;
        float[] cxs = {bx + c - s, bx + c + s, bx - c + s, bx - c - s};
        float[] czs = {bz + s + c, bz + s - c, bz - s - c, bz - s + c};
        float top = by - tall;
        int lit = shaded(rgb, shade);
        for (int f = 0; f < 4; f++) {
            int g = (f + 1) % 4;
            float mx = (cxs[f] + cxs[g]) * 0.5F;
            float mz = (czs[f] + czs[g]) * 0.5F;
            float nx = mx - bx;
            float nz = mz - bz;
            if (nx * (eyeX - mx) + nz * (eyeZ - mz) <= 0F) {
                continue; // turned away
            }
            float nl = (float) Math.sqrt(nx * nx + nz * nz) + 1e-4F;
            canvas.color(canvas.fog(Rgb.lit(lit, -nx / nl, 0F, -nz / nl), mx, by, mz)); // turned into it (see facet)
            px[0] = cxs[f];
            py[0] = by;
            pz[0] = czs[f];
            px[1] = cxs[g];
            py[1] = by;
            pz[1] = czs[g];
            px[2] = cxs[g];
            py[2] = top;
            pz[2] = czs[g];
            px[3] = cxs[f];
            py[3] = top;
            pz[3] = czs[f];
            canvas.world(px, py, pz, 4);
        }
        if (eyeY < top) {
            canvas.color(canvas.fog(Rgb.lit(lit, 0F, 1F, 0F), bx, top, bz));
            for (int f = 0; f < 4; f++) {
                px[f] = cxs[f];
                py[f] = top;
                pz[f] = czs[f];
            }
            canvas.world(px, py, pz, 4);
        }
    }

    /** Sorts the first {@code n} faces by {@link #faceFar}, the farthest first (an insertion sort: a few hundred, nearly in order frame to frame). */
    private void sortFarFirst(int n) {
        for (int a = 1; a < n; a++) {
            float far = faceFar[a];
            int face = faceOrder[a];
            int b = a - 1;
            while (b >= 0 && faceFar[b] < far) {
                faceFar[b + 1] = faceFar[b];
                faceOrder[b + 1] = faceOrder[b];
                b--;
            }
            faceFar[b + 1] = far;
            faceOrder[b + 1] = face;
        }
    }

    /** A number from 0 to 1 that is always the same for {@code (n, k, i)}. */
    private static float facetHash(int n, int k, int i) {
        int h = n * 73856093 ^ k * 19349663 ^ i * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xffff) / 65535F;
    }

    /** {@code rgb} a shade lighter or darker. */
    private static int shaded(int rgb, float k) {
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * k));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * k));
        int b = Math.min(255, (int) ((rgb & 0xFF) * k));
        return r << 16 | g << 8 | b;
    }

    /** Side {@code k} of a ring from radius {@code r0} at depth {@code d0} out to {@code r1} at {@code d1}. */
    private void ring(Canvas canvas, float x, float y, float z, int k, float r0, float d0, float r1, float d1,
            int rgb) {
        float c0 = RING_COS[k];
        float s0 = RING_SIN[k];
        float c1 = RING_COS[k + 1];
        float s1 = RING_SIN[k + 1];
        px[0] = x + c0 * r0;
        py[0] = y + d0;
        pz[0] = z + s0 * r0;
        px[1] = x + c1 * r0;
        py[1] = y + d0;
        pz[1] = z + s1 * r0;
        px[2] = x + c1 * r1;
        py[2] = y + d1;
        pz[2] = z + s1 * r1;
        px[3] = x + c0 * r1;
        py[3] = y + d1;
        pz[3] = z + s0 * r1;
        // the slope's normal: outward along the middle of the side, tilted by how the ring rises
        float cm = (c0 + c1) / 2F;
        float sm = (s0 + s1) / 2F;
        float run = r1 - r0;
        float rise = d1 - d0; // negative: rises outward (y grows downwards)
        float len = (float) Math.sqrt(run * run + rise * rise);
        float nx = -cm * (-rise) / len;
        float nz = -sm * (-rise) / len;
        float ny = -run / len;
        canvas.color(canvas.fog(Rgb.lit(rgb, nx, ny, nz), x, y, z));
        canvas.world(px, py, pz, 4);
    }

    /** A falling boom, a roar of low noise dying away, and debris crackling: what plays if a recording is missing. */
    private static short[] boom(float seconds, float lowest) {
        int rate = 22050;
        float[] out = new float[(int) (rate * seconds)];
        Noise noise = new Noise(107);
        float lo = 0F;
        float lower = 0F;
        float phase = 0F;
        for (int i = 0; i < out.length; i++) {
            float t = i / (float) rate;
            float hz = lowest + 55F * decay(t, 0.25F);
            phase += hz / rate;
            float thump = (float) Math.sin(2D * Math.PI * phase) * decay(t, 0.45F);
            float n = noise.next();
            lo += (n - lo) * 0.12F;
            lower += (lo - lower) * 0.05F;
            float roar = (lo * 0.8F + lower * 4F) * decay(t, seconds / 4F);
            float crack = n * decay(t, 0.015F);
            out[i] = thump * 1.1F + roar + crack * 0.8F;
        }
        return pcm(out, 0.9F);
    }
}
