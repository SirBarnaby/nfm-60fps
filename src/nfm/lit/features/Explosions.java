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

    /*
     * Explosions light the night (one of the four further enhancements of
     * 2026-12-10): with the lamps lit, a blast lights the ground round it,
     * out to this far for a dynamite stick, and the side of each car near it
     * turned to it, for this many ticks (about half a second), fading.
     */
    public static final float FLASH_REACH = 1000F;
    public static final int FLASH_TICKS = 10;
    private static final int FLASHES = 4;
    private static final int FLASH_RGB = 0xffb45a;
    /** The flash's rings on the ground, and how much of each pixel the innermost covers at first. */
    private static final int FLASH_RINGS = 4;
    private static final float FLASH_COVER = 0.55F;
    /** Items of the flashes' discs (below the particles). */
    private static final int FLASH_AT = CRATERS;

    /*
     * Fresh craters smoulder (one of the four further enhancements of
     * 2026-12-10): embers glow in the bowl and thin smoke rises from it for
     * this long in the dry; in rain or snow it steams and is out sooner.
     */
    public static final int SMOULDER_TICKS = 19 * 22;
    public static final int STEAM_TICKS = 19 * 8;
    private static final int WISP_EVERY = 3;
    private static final int STEAM_EVERY = 2;
    private static final int EMBERS = 9;
    private static final int[] EMBER = {0xFF6A1A, 0xFF9A30, 0xFFC860};
    private static final int WISP_RGB = 0x55504A;
    private static final int STEAM_RGB = 0xDCE2E8;
    /** For the checks: the wisps (or steam) risen from the craters, the last tick one rose, and the embers in the last crater drawn. */
    public int wisps;
    public int steam;
    public int lastWisp = -1;
    public int embers;

    /*
     * Splashing a crater (one of the four further enhancements): a wheel
     * through the water or snow gathered in a bowl, moving at least this
     * fast, throws it up and lowers the level by this share a tick, at most
     * to this share of it; it gathers again over the twenty seconds the
     * bowl filled in ({@link #FILL_TICKS}).
     */
    private static final float SPLASH_SPEED = 4F;
    private static final float SPLASH_LOWERS = 0.025F;
    private static final float LOWEST = 0.85F;
    /** For the checks: drops and lumps thrown out of the craters. */
    public int splashed;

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

    /* the craters' scorched patch (a crater not dug in the race), round in this many sides */
    private static final int SIDES = 16;
    /** How far a crater's scorch reaches where no bowl was dug (radius, a stick's; the owner, 2026-12-01: "craters about 4x larger"). */
    private static final float SCORCH = 400F;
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
    private int craters;

    private final float[] flashX = new float[FLASHES];
    private final float[] flashY = new float[FLASHES];
    private final float[] flashZ = new float[FLASHES];
    private final float[] flashSize = new float[FLASHES];
    private final int[] flashTick = new int[FLASHES];
    private int flashes;
    /** Each car's faces' share of the flashes' light this tick, and how brightly the brightest lights it. */
    private float[][] flashFaces = new float[0][];
    private final float[] flashLit = new float[64];
    private final FaceLight facing = new FaceLight();
    /** For the checks: the flash rings drawn in the last frame. */
    public int flashRings;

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
        java.util.Arrays.fill(lowered, 0F);
        wisps = 0;
        steam = 0;
        lastWisp = -1;
        splashed = 0;
        flashes = 0;
        java.util.Arrays.fill(flashLit, 0F);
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
        return (craterSlot[i] >= 0 && Craters.wide() ? Craters.LIP_END * SCORCH_OUT : SCORCH) * craterSize[i];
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
        if (r.lightsOn) {
            int f = flashes++ % FLASHES;
            flashX[f] = x;
            flashY[f] = ground;
            flashZ[f] = z;
            flashSize[f] = size;
            flashTick[f] = r.tick;
        }
        wave(x, y, z, size);
        fireball(x, y - 30F * size, z, size);
        smoke(x, z, ground, size);
        debris(x, y - 10F, z, ground, size);
        float cratered = size;
        if (crater) {
            int i = craters % CRATERS;
            craterX[i] = x;
            craterY[i] = ground;
            craterZ[i] = z;
            int dug = Craters.SEEN.at(x, z, 1F);
            craterSlot[i] = dug;
            craterTick[i] = r.tick;
            // what it was dug in: its lip and rubble are of that ground (the owner, 2026-12-10: "Terrain type,
            // which it explodes on?")
            craterKind[i] = Ground.RACE.kind(x, z);
            craterBase[i] = Ground.RACE.rgb(x, z, groundColor);
            lowered[i] = 0F;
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
    private final float[] feedZ = new float[FEEDS];
    private final float[] feedGround = new float[FEEDS];
    private final float[] feedSize = new float[FEEDS];
    private final int[] feedLeft = new int[FEEDS];
    private final int[] feedPlume = new int[FEEDS];
    private int feeds;

    private void smoke(float x, float z, float ground, float size) {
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

    /** Pieces a dynamite stick (size 1) throws of the ground it blows up; a smaller blast fewer. */
    public static final int THROWN = 140;
    /** Of those, the slabs or clods bigger than the rest, thrown less far. */
    static final int THROWN_BIG = 14;
    static final int EARTH = 0x5C4A34;
    static final int EARTH_DARK = 0x3E3124;
    /** In the rain every piece is darkened this much: mud. */
    static final float MUD = 0.72F;

    /**
     * Pieces of the ground thrown up, far and wide, and sparks. While the
     * race keeps the pieces that land ({@link Strewn}), the pieces are of
     * the ground the blast blew up ({@link Ground}): asphalt chips and slabs
     * on a road, turf and earth on grass, the ground's own on dirt, snow and
     * earth in snow, all darker in the rain; each stays where it lands.
     * Otherwise a few clods fall back and go, as before.
     */
    private void debris(float x, float y, float z, float ground, float size) {
        Strewn strewn = CarLooks.debris();
        if (strewn != null) {
            thrown(strewn, x, y, z, size);
        } else {
            int clods = Math.max(4, (int) (16F * size));
            for (int k = 0; k < clods; k++) {
                float a = dice.between(0F, 6.2832F);
                float out = dice.between(5F, 15F) * size;
                int clod = particles.add(x, y, z, (float) Math.cos(a) * out, dice.between(-26F, -11F) * size,
                        (float) Math.sin(a) * out, dice.between(30F, 45F), dice.between(6F, 11F), 6F, k % 3 == 0
                                ? 0x3A2E22 : EARTH, 1F, 0.02F, -1.3F, false);
                particles.floor(clod, ground);
            }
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

    /** The ground's pieces a blast of {@code size} at {@code (x, y, z)} throws into {@code strewn}. */
    private void thrown(Strewn strewn, float x, float y, float z, float size) {
        int kind = Ground.RACE.kind(x, z);
        int base = Ground.RACE.rgb(x, z, groundColor);
        boolean mud = Weather.raining();
        lastThrownKind = kind;
        int n = Math.max(12, Math.round(THROWN * size));
        int big = Math.max(2, Math.round(THROWN_BIG * size));
        for (int k = 0; k < n; k++) {
            boolean block = k < big;
            float a = dice.between(0F, 6.2832F);
            float u = dice.next();
            // most land near, some far: the speed out grows with the square of a fair draw
            float out = block ? dice.between(3F, 10F) * size : (4F + 44F * u * u) * (0.6F + 0.4F * size);
            float up = block ? dice.between(9F, 17F) * size + 4F : dice.between(10F, 26F) * (0.7F + 0.3F * size);
            float from = dice.between(0F, 40F) * size;
            int rgb = pieceColor(kind, base, block);
            if (mud && kind != Ground.SNOW) {
                rgb = Rgb.times(rgb, MUD);
            }
            float across = block ? dice.between(30F, 58F) * (0.6F + 0.4F * size) : dice.between(8F, 20F);
            float tall = block ? across * dice.between(0.25F, 0.4F) : 0F;
            // most chips triangles, some of four or five corners (one draw, as the 3 to 6 it was)
            int shape = dice.below(8);
            strewn.fling(x + (float) Math.cos(a) * from, y - 4F, z + (float) Math.sin(a) * from, (float) Math.cos(a)
                    * out, -up, (float) Math.sin(a) * out, across, tall, rgb, shape < 5 ? 3 : shape < 7 ? 4 : 5);
        }
    }

    /** The ground kind the last blast threw (for the checks). */
    public int lastThrownKind = -1;

    /** A thrown piece's colour on ground {@code kind} of colour {@code base}: a slab or clod if {@code block}. */
    private int pieceColor(int kind, int base, boolean block) {
        float shade = dice.between(0.78F, 1.12F);
        float pick = dice.next();
        return switch (kind) {
            // broken asphalt is darker than the worn top; earth from under it
            case Ground.ROAD -> pick < (block ? 0.2F : 0.4F) ? (pick < 0.12F ? EARTH_DARK : EARTH)
                    : Rgb.times(base, (block ? 0.85F : 0.8F) * shade);
            case Ground.GRASS -> block ? Rgb.times(pick < 0.6F ? base : EARTH, shade * 0.9F)
                    : pick < 0.5F ? Rgb.times(base, shade) : pick < 0.8F ? EARTH : EARTH_DARK;
            case Ground.SNOW -> pick < 0.6F ? Rgb.times(SNOW_FILL, dice.between(0.9F, 1F)) : pick < 0.85F ? EARTH
                    : EARTH_DARK;
            default -> Rgb.times(base, block ? shade * 0.72F : shade);
        };
    }

    /**
     * A real tick has ended: every car in the smoke shoves it aside and
     * drags it along, a little of it follows in the car's wake, and all of
     * it moves on with the wind.
     */
    public void tick(RaceView r) {
        nowTick = r.tick;
        skyColor = r.skyColor;
        lightCars(r);
        smoulder();
        splash(r);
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

    /** Crater {@code i}'s smouldering now, 1 when dug to 0 when out; out sooner in rain or snow. */
    private float smoulderNow(int i) {
        int age = nowTick - craterTick[i];
        int life = wet() ? STEAM_TICKS : SMOULDER_TICKS;
        return age < 0 || age >= life ? 0F : 1F - age / (float) life;
    }

    /** Thin smoke rising from each smouldering crater, or steam in the wet. */
    private void smoulder() {
        boolean wet = wet();
        for (int i = 0; i < Math.min(craters, CRATERS); i++) {
            float now = smoulderNow(i);
            if (now <= 0F || (nowTick - craterTick[i]) % (wet ? STEAM_EVERY : WISP_EVERY) != 0) {
                continue;
            }
            float s = craterSize[i];
            float spread = 90F * s;
            float x = craterX[i] + dice.between(-spread, spread);
            float z = craterZ[i] + dice.between(-spread, spread);
            float y = Craters.SEEN.ground(x, z) - 6F;
            int rgb = wet ? STEAM_RGB : Rgb.blend(WISP_RGB, groundColor, 0.15F);
            float grows = (wet ? 70F : 45F) * (0.6F + 0.4F * now);
            int puff = particles.add(x, y, z, dice.between(-0.6F, 0.6F), -dice.between(1.6F, 2.6F),
                    dice.between(-0.6F, 0.6F), dice.between(70F, 110F), 8F, grows, rgb,
                    (wet ? 0.4F : 0.32F) * (0.5F + 0.5F * now), 0.03F, 0.01F, false);
            particles.swirl(puff, dice.between(0.6F, 1F), 0F, -1);
            if (wet) {
                steam++;
            } else {
                wisps++;
            }
            lastWisp = nowTick;
        }
    }

    /** Whether rain or snow falls: craters steam rather than smoulder, and gather water or snow. */
    private static boolean wet() {
        return Weather.kind() != Weather.DRY;
    }

    /** The water or snow in crater {@code i}: how much of its depth it fills now (0 for none). */
    private float fillShare(int i) {
        if (craterSlot[i] < 0 || !wet()) {
            return 0F;
        }
        return FILL_SHARE * settled(i) * (1F - lowered[i]);
    }

    /** For the checks: the level of the water or snow in crater {@code i} (as a height), or the ground if none. */
    public float fillLevel(int i) {
        float bottom = Craters.SEEN.ground(craterX[i], craterZ[i]);
        return bottom - (bottom - Craters.GROUND) * fillShare(i);
    }

    /** Wheels through a crater's water or snow throw it up and lower it; each crater gathers again. */
    private void splash(RaceView r) {
        boolean rain = Weather.raining();
        for (int i = 0; i < Math.min(craters, CRATERS); i++) {
            lowered[i] = Math.max(0F, lowered[i] - 1F / FILL_TICKS);
            float share = fillShare(i);
            if (share <= 0.01F) {
                continue;
            }
            float level = fillLevel(i);
            float reach = Craters.SEEN.mouth(craterSlot[i]);
            for (int c = 0; c < r.cars; c++) {
                float speed = r.groundSpeed(c);
                if (speed < SPLASH_SPEED) {
                    continue;
                }
                for (int w = 0; w < RaceView.WHEELS; w++) {
                    int at = c * RaceView.WHEELS + w;
                    float wx = r.wheelX[at];
                    float wz = r.wheelZ[at];
                    float dx = wx - craterX[i];
                    float dz = wz - craterZ[i];
                    if (!r.contact[at] || dx * dx + dz * dz > reach * reach || r.wheelY[at] < level) {
                        continue;
                    }
                    lowered[i] = Math.min(LOWEST, lowered[i] + SPLASH_LOWERS);
                    float hard = Math.min(1F, speed / 40F);
                    for (int d = 0; d < 2 + (int) (4F * hard); d++) {
                        float vx = r.vx[c] * 0.3F + dice.between(-5F, 5F);
                        float vz = r.vz[c] * 0.3F + dice.between(-5F, 5F);
                        int drop = particles.add(wx, level - 4F, wz, vx, -dice.between(4F, 7F + 6F * hard), vz,
                                dice.between(14F, 22F), rain ? 6F : 14F, rain ? 20F : 40F,
                                rain ? Rgb.blend(skyColor, 0xFFFFFF, 0.55F) : 0xF2F4F8, rain ? 0.55F : 0.8F, 0.05F,
                                -0.5F, false);
                        particles.floor(drop, level);
                        if (rain) {
                            particles.water(drop);
                        }
                        splashed++;
                    }
                    if (nowTick - heardSplash >= 6 && Features.hooks().sound3d()) {
                        heardSplash = nowTick;
                        Sound3D.pointSound(wx, level, wz, Weather.SPLASH_SOUND, 0.3F + 0.5F * hard,
                                dice.between(0.9F, 1.12F));
                    }
                }
            }
        }
    }

    private final float[] lowered = new float[CRATERS];
    private int heardSplash = -100;

    /** How brightly flash {@code f} lights now, 1 at the blast to 0 after {@link #FLASH_TICKS}; 0 for none. */
    private float flashNow(int f) {
        int age = nowTick - flashTick[f];
        return f >= Math.min(flashes, FLASHES) || age < 0 || age >= FLASH_TICKS ? 0F
                : 1F - age / (float) FLASH_TICKS;
    }

    /** The cars near a flash: the side of each turned to the brightest lighting it. */
    private void lightCars(RaceView r) {
        if (flashFaces.length != r.cars) {
            flashFaces = new float[r.cars][];
        }
        for (int c = 0; c < r.cars && c < flashLit.length; c++) {
            flashLit[c] = 0F;
            int from = -1;
            for (int f = 0; f < Math.min(flashes, FLASHES); f++) {
                float now = flashNow(f);
                float reach = FLASH_REACH * flashSize[f];
                float dx = r.x[c] - flashX[f];
                float dz = r.z[c] - flashZ[f];
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                float level = now <= 0F || d >= reach ? 0F : now * (1F - d / reach);
                if (level > flashLit[c]) {
                    flashLit[c] = level;
                    from = f;
                }
            }
            CarShape s = r.shape[c];
            int planes = s == null ? 0 : s.planes;
            if (flashFaces[c] == null || flashFaces[c].length < planes) {
                flashFaces[c] = new float[planes];
            }
            if (from < 0) {
                java.util.Arrays.fill(flashFaces[c], 0F);
            } else {
                facing.toward(r, c, flashX[from], flashY[from] - 60F, flashZ[from], flashLit[c], flashFaces[c]);
            }
        }
    }

    /** Car {@code car}'s polygon {@code plane} in {@code rgb}, brightened as far as it is turned to a flash near it. */
    public int shade(int car, int plane, int rgb) {
        if (car < 0 || car >= flashFaces.length || car >= flashLit.length || flashLit[car] <= 0F) {
            return rgb;
        }
        float[] f = flashFaces[car];
        if (f == null || plane < 0 || plane >= f.length || f[plane] <= 0F) {
            return rgb;
        }
        return Rgb.mix(rgb, FLASH_RGB, Math.min(0.7F, f[plane]));
    }

    /** For the checks: how brightly car {@code car} is lit by a flash this tick. */
    public float flashLit(int car) {
        return car >= 0 && car < flashLit.length ? flashLit[car] : 0F;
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
        rays = 0;
        slabs = 0;
        turf = 0;
        flashRings = 0;
        for (int f = 0; f < Math.min(flashes, FLASHES); f++) {
            if (flashNow(f) > 0F) {
                queue.ground(base + FLASH_AT + f);
            }
        }
        particles.queue(queue, base + PARTICLES_AT);
    }

    /** Draws item {@code item} (less the base given to {@link #queue}). */
    public void draw(Canvas canvas, int item) {
        if (item >= PARTICLES_AT) {
            particles.draw(canvas, item - PARTICLES_AT);
        } else if (item >= 0 && item < CRATERS) {
            drawing = canvas;
            crater(canvas, item);
        } else if (item >= FLASH_AT && item < FLASH_AT + FLASHES) {
            flash(canvas, item - FLASH_AT);
        }
    }

    /** Flash {@code f}'s light on the ground: rings out to its reach, fainter outwards and as it fades. */
    private void flash(Canvas canvas, int f) {
        float now = flashNow(f);
        if (now <= 0F) {
            return;
        }
        float x = flashX[f];
        float z = flashZ[f];
        float reach = FLASH_REACH * flashSize[f];
        canvas.mark(true);
        canvas.color(canvas.shown(FLASH_RGB, x, flashY[f], z));
        for (int ring = 0; ring < FLASH_RINGS; ring++) {
            float in = reach * ring / FLASH_RINGS;
            float out = reach * (ring + 1) / FLASH_RINGS;
            float fade = 1F - ring / (float) FLASH_RINGS;
            canvas.dither(FLASH_COVER * now * fade * fade);
            for (int k = 0; k < SIDES; k++) {
                // a ring's piece (the innermost a triangle from the middle)
                ringCorner(0, x, z, in, k);
                ringCorner(1, x, z, out, k);
                ringCorner(2, x, z, out, k + 1);
                ringCorner(3, x, z, in, k + 1);
                canvas.world(px, py, pz, ring == 0 ? 3 : 4);
            }
            flashRings++;
        }
        canvas.mark(false);
    }

    /** Corner {@code at} of the ring piece being drawn: {@code r} out from {@code (x, z)} at ring corner {@code k}, on the ground (in a crater, on the snow). */
    private void ringCorner(int at, float x, float z, float r, int k) {
        px[at] = x + RING_COS[k % SIDES] * r;
        pz[at] = z + RING_SIN[k % SIDES] * r;
        py[at] = Weather.surface(px[at], pz[at]) - 1F;
    }

    /**
     * Crater {@code i}: one dug in the race is a hole in the ground
     * ({@link #bowl}); one only drawn (on a raised road, in a race recorded
     * before craters were dug) is a scorch and rubble lying on the surface,
     * with nothing drawn below it.
     */
    private void crater(Canvas canvas, int i) {
        if (craterSlot[i] >= 0) {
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
        // the scorched patch, see-through, a mark on the surface
        canvas.mark(true);
        canvas.dither(0.55F);
        canvas.color(canvas.fog(Rgb.blend(ground, 0x141210, 0.8F), x, y, z));
        for (int k = 0; k < SIDES; k++) {
            px[k] = x + RING_COS[k] * SCORCH * s;
            py[k] = y - 0.5F;
            pz[k] = z + RING_SIN[k] * SCORCH * s;
        }
        canvas.world(px, py, pz, SIDES);
        rays(canvas, i, x, y, z, SCORCH * s * 0.6F, RAY_COVER);
        canvas.dither(1F);
        canvas.mark(false);
        embers(i, x, y, z, s, false);
        // rubble lying on the surface
        hole.begin(eyeX, eyeY, eyeZ, Craters.GROUND);
        rubble = 0;
        int blocks = Math.max(6, (int) (RUBBLE * s * 0.6F));
        for (int b = 0; b < blocks; b++) {
            float a = facetHash(b, 3, i) * 6.2832F;
            float r = SCORCH * s * (0.25F + 0.7F * facetHash(b, 5, i));
            float half = RUBBLE_BIG * s * (0.3F + 0.5F * facetHash(b, 7, i)) * 0.5F;
            float tall = half * (0.6F + 0.8F * facetHash(b, 9, i));
            block(canvas, x + (float) Math.cos(a) * r, y, z + (float) Math.sin(a) * r, half, tall,
                    facetHash(b, 11, i) * 6.2832F, b % 3 == 0 ? burnt : earth, 0.85F + 0.25F * facetHash(b, 13, i));
            rubble++;
        }
        hole.draw(canvas);
        facets = 0;
        filled = 0;
    }

    /*
     * A dug crater is drawn in the lattice of corners Craters gives
     * (Craters.corner): rings round its middle, each corner on the race's
     * ground (Craters.ground: other craters' bowls added in where they
     * overlap), each cell two flat triangles, as the ground the wheels find
     * is made; so the facets are where the wheels go.
     */
    private static final int MAX_RINGS = 12;
    private static final int MAX_SIDES = 22;
    /* each corner of the lattice: x, the ground's height, z */
    private final float[] gx = new float[MAX_RINGS * (MAX_SIDES + 1)];
    private final float[] gy = new float[MAX_RINGS * (MAX_SIDES + 1)];
    private final float[] gz = new float[MAX_RINGS * (MAX_SIDES + 1)];
    private final float[] corner = new float[2];
    private final HoleClip hole = new HoleClip();
    /** How far past the lip's end the scorch reaches, as a share of the way out to it. */
    private static final float SCORCH_OUT = 1.25F;
    /** Mouths of other craters this near are openings too (they compound). */
    private final float[] openX = new float[MAX_SIDES];
    private final float[] openZ = new float[MAX_SIDES];

    /** The race's crater a drawn one is (its slot in Craters.SEEN), -1 for one only drawn. */
    private final int[] craterSlot = new int[CRATERS];
    /** The tick each crater was dug, and the last real tick: rain and snow gather in a crater as the race goes on. */
    private final int[] craterTick = new int[CRATERS];
    /** The ground each crater was dug in ({@link Ground#ROAD} and so on) and that ground's colour. */
    private final int[] craterKind = new int[CRATERS];
    private final int[] craterBase = new int[CRATERS];
    /** Scorched rays thrown out from each crater's lip, and how far past the lip they reach at most, of its reach. */
    static final int RAYS_LEAST = 8;
    static final int RAYS_MORE = 3;
    static final float RAY_OUT = 0.75F;
    static final float RAY_WIDE = 0.09F;
    /** How much of the ground a ray darkens: lighter than the scorch, so they read as soot thrown out, not spikes. */
    static final float RAY_COVER = 0.4F;
    /** For the checks: the rays drawn in the last frame, and the road slabs and turf in the craters' rubble. */
    public int rays;
    public int slabs;
    public int turf;
    private int nowTick;

    /*
     * Rain and snow gather in a crater (the owner, 2026-12-10: "Rain should
     * collect + snow"): water, or snow, lies in its bowl at a level that
     * rises from its bottom to this share of its depth over this many ticks.
     */
    public static final float FILL_SHARE = 0.4F;
    static final float FILL_TICKS = 19F * 20F; // twenty seconds at the race's 19 ticks a second
    /** Water in a crater: how much of the sky it shows, the rest a dark green-grey, and how much of each pixel it covers. */
    private static final float WATER_SKY = 0.45F;
    private static final int WATER_DARK = 0x1E2A2C;
    private static final int SNOW_FILL = Ground.SNOW_RGB;
    /** How white snow settling turns a crater's bowl and lip, and how much darker rain leaves them, once {@link #FILL_TICKS} have passed. */
    private static final float SNOW_SETTLES = 0.92F;
    private static final float WET_DARKENS = 0.25F;
    /** How much of the crater being drawn snow covers now. */
    private float snowCover;
    /** Rubble on a crater's lip and its upper ledges: blocks, and how big a stick's are. */
    static final int RUBBLE = 26;
    public static final float RUBBLE_BIG = 46F;
    /** For the checks: water and snow polygons, and rubble blocks, drawn in the last crater drawn. */
    public int filled;
    public int rubble;
    /** For the checks: the bowl's and the lip's triangles turned to the eye in the last crater drawn. */
    public int facets;
    /** For the checks: the parts below the ground the eye cannot see at all through the mouths, in the last crater drawn. */
    public int hidden;
    /** For the checks: false leaves the rubble and the embers out, so what is drawn is the ground's facets alone. */
    public boolean drawRubble = true;

    /**
     * Dug crater {@code i}, as a hole in the ground is seen: its scorch on
     * the ground round it (a mark), then, cut to what the eye sees through
     * the mouths ({@link HoleClip}), the inside the far first, the rain or
     * snow gathered in it, and the lip and the rubble the far first, each
     * triangle lit by its slope and a shade of its own, the bowl burnt and
     * the lip thrown-up earth.
     */
    private void bowl(Canvas canvas, int i) {
        float x = craterX[i];
        float y = craterY[i];
        float z = craterZ[i];
        float s = craterSize[i];
        int slot = craterSlot[i];
        Craters seen = Craters.SEEN;
        int ground = groundColor;
        int burnt = Rgb.blend(ground, SOOT, 0.7F);
        int earth = Rgb.blend(ground, 0x5A4A38, 0.6F);
        int kind = craterKind[i];
        int lip = lipColor(kind, craterBase[i], earth);
        if (kind != Ground.DIRT) {
            earth = Rgb.blend(craterBase[i], EARTH, 0.75F); // the bowl: earth under the road, the turf, the snow
            burnt = Rgb.blend(earth, SOOT, 0.6F);
        }
        // as the race goes on, snow settles on the bare bowl and lip again; rain darkens them wet
        float settled = settled(i);
        snowCover = Weather.snowing() ? SNOW_SETTLES * settled : 0F;
        if (Weather.raining()) {
            burnt = Rgb.blend(burnt, 0x000000, WET_DARKENS * settled);
            earth = Rgb.blend(earth, 0x000000, WET_DARKENS * settled);
            lip = Rgb.blend(lip, 0x000000, WET_DARKENS * settled);
        }
        int rings = Math.min(seen.rings(), MAX_RINGS);
        int sides = Math.min(seen.sides(), MAX_SIDES);
        int mouth = seen.mouthRing();
        for (int n = 0; n < rings; n++) {
            for (int k = 0; k <= sides; k++) {
                seen.corner(slot, n, k, corner);
                int at = n * (sides + 1) + k;
                gx[at] = x + corner[0];
                gz[at] = z + corner[1];
                gy[at] = seen.ground(gx[at], gz[at]);
            }
        }
        // the scorched ground round the lip, see-through; fresh snow covers it again
        if (snowCover < 0.85F) {
            canvas.mark(true);
            canvas.dither(0.55F * (1F - snowCover));
            canvas.color(canvas.fog(Rgb.blend(ground, 0x141210, 0.8F), x, y, z));
            int last = (rings - 1) * (sides + 1);
            for (int k = 0; k < sides; k++) {
                for (int c = 0; c < 4; c++) {
                    int kk = k + (c == 1 || c == 2 ? 1 : 0);
                    float out = c >= 2 ? SCORCH_OUT : 1F;
                    px[c] = x + (gx[last + kk] - x) * out;
                    py[c] = Craters.GROUND - 0.5F;
                    pz[c] = z + (gz[last + kk] - z) * out;
                }
                canvas.world(px, py, pz, 4);
            }
            rays(canvas, i, x, Craters.GROUND, z, (float) Math.sqrt((gx[last] - x) * (gx[last] - x) + (gz[last] - z) * (gz[last] - z)),
                    RAY_COVER * (1F - snowCover));
            canvas.dither(1F);
            canvas.mark(false);
        }
        // the openings: this crater's mouth, and those of the craters it runs into
        hole.begin(eyeX, eyeY, eyeZ, Craters.GROUND);
        opening(slot, x, z, sides, mouth);
        float reach = seen.reach(slot);
        for (int j = 0; j < seen.count(); j++) {
            if (j != slot) {
                float dx = seen.x(j) - x;
                float dz = seen.z(j) - z;
                float both = reach + seen.reach(j);
                if (dx * dx + dz * dz < both * both) {
                    opening(j, seen.x(j), seen.z(j), sides, mouth);
                }
            }
        }
        facets = 0;
        for (int n = 0; n + 1 < rings; n++) {
            // out from the mouth the lip turns from scorched earth to the ground it was dug in, torn and thrown up
            float out = (n - mouth) / (float) Math.max(1, rings - 2 - mouth);
            int rgb = seen.inBowl(n) ? burnt : Rgb.blend(Rgb.blend(earth, burnt, 0.45F * (1F - out)), lip,
                    Math.max(0F, Math.min(1F, out * 1.3F - 0.15F)));
            for (int k = 0; k < sides; k++) {
                int a = n * (sides + 1) + k;
                int b = a + 1;
                int c = a + sides + 2;
                int d = a + sides + 1;
                // chunky: each triangle a clear shade of its own, as broken rock is
                triangle(canvas, a, d, c, rgb, 0.8F + 0.36F * facetHash(n, 2 * k, i), seen.inBowl(n));
                if (n > 0) {
                    triangle(canvas, a, c, b, rgb, 0.8F + 0.36F * facetHash(n, 2 * k + 1, i), seen.inBowl(n));
                }
            }
        }
        fill(i, x, z, slot, sides, mouth);
        if (drawRubble) {
            embers(i, x, y, z, s, true);
            rubble(canvas, i, slot, rings, sides, mouth, s, earth, burnt, lip);
        }
        hidden = hole.hidden;
        hole.draw(canvas);
    }

    /** The colour of a crater's torn lip on ground {@code kind} of colour {@code base}. */
    private static int lipColor(int kind, int base, int earth) {
        return switch (kind) {
            case Ground.ROAD -> Rgb.times(base, 0.92F);
            case Ground.GRASS -> Rgb.blend(base, EARTH, 0.25F);
            case Ground.SNOW -> Rgb.blend(SNOW_FILL, EARTH, 0.18F);
            default -> earth;
        };
    }

    /**
     * Crater {@code i}'s scorched rays: eight to ten dark tongues thrown out
     * across the ground from its lip, {@code from} out from its middle at
     * {@code (x, z)} on ground at height {@code y}, each its own length and
     * width, see-through ({@code cover}), as a mark on the ground.
     */
    private void rays(Canvas canvas, int i, float x, float y, float z, float from, float cover) {
        if (cover <= 0.02F) {
            return;
        }
        int n = RAYS_LEAST + (int) (facetHash(i, 41, i) * RAYS_MORE);
        canvas.dither(cover);
        canvas.color(canvas.fog(Rgb.blend(craterBase[i], 0x141210, 0.85F), x, y, z));
        for (int k = 0; k < n; k++) {
            float a = (k + 0.7F * facetHash(k, 43, i)) * 6.2832F / n;
            float far = from * (1F + RAY_OUT * (0.45F + 0.55F * facetHash(k, 47, i)));
            float wide = from * RAY_WIDE * (0.6F + 0.8F * facetHash(k, 53, i));
            float ca = (float) Math.cos(a);
            float sa = (float) Math.sin(a);
            float in = from * 0.85F;
            px[0] = x + ca * in - sa * wide;
            pz[0] = z + sa * in + ca * wide;
            px[1] = x + ca * in + sa * wide;
            pz[1] = z + sa * in - ca * wide;
            px[2] = x + ca * far;
            pz[2] = z + sa * far;
            for (int c = 0; c < 3; c++) {
                py[c] = y - 0.6F;
            }
            canvas.world(px, py, pz, 3);
            rays++;
        }
    }

    /** Crater {@code j}'s mouth, round {@code (mx, mz)}, as an opening the inside is seen through. */
    private void opening(int j, float mx, float mz, int sides, int mouth) {
        int n = Math.min(Craters.SEEN.sides(), MAX_SIDES);
        for (int k = 0; k < n; k++) {
            Craters.SEEN.corner(j, mouth, k, corner);
            openX[k] = mx + corner[0];
            openZ[k] = mz + corner[1];
        }
        hole.opening(mx, mz, openX, openZ, n);
    }

    /** How far rain and snow have gathered in crater {@code i}: 0 when it was dug, 1 once {@link #FILL_TICKS} have passed. */
    private float settled(int i) {
        return Math.min(1F, Math.max(0F, (nowTick - craterTick[i]) / FILL_TICKS));
    }

    /**
     * The triangle of corners {@code a, b, c} of {@link #gx}: left out if it
     * is turned away from the eye, else lit by its slope and given to the
     * hole; a ledge's flat top in the bowl a little lighter.
     */
    private void triangle(Canvas canvas, int a, int b, int c, int rgb, float shade, boolean inBowl) {
        float ux = gx[b] - gx[a];
        float uy = gy[b] - gy[a];
        float uz = gz[b] - gz[a];
        float vx = gx[c] - gx[a];
        float vy = gy[c] - gy[a];
        float vz = gz[c] - gz[a];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4F) {
            return;
        }
        nx /= len;
        ny /= len;
        nz /= len;
        if (ny > 0F) { // turned up, out of the ground (y grows downwards: up is -y)
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        float mx = (gx[a] + gx[b] + gx[c]) / 3F;
        float my = (gy[a] + gy[b] + gy[c]) / 3F;
        float mz = (gz[a] + gz[b] + gz[c]) / 3F;
        if (nx * (eyeX - mx) + ny * (eyeY - my) + nz * (eyeZ - mz) <= 0F) {
            return; // turned away: the eye sees only its back, which the ground hides
        }
        if (inBowl && ny < -0.97F) {
            shade += 0.08F;
        }
        int lit = Rgb.times(rgb, shade);
        int color = canvas.fog(Rgb.blend(Rgb.litOut(lit, nx, ny, nz), Rgb.litOut(SNOW_FILL, nx, ny, nz), snowCover),
                mx, my, mz);
        px[0] = gx[a];
        py[0] = gy[a];
        pz[0] = gz[a];
        px[1] = gx[b];
        py[1] = gy[b];
        pz[1] = gz[b];
        px[2] = gx[c];
        py[2] = gy[c];
        pz[2] = gz[c];
        hole.add(px, py, pz, 3, color, 1F, HoleClip.BELOW);
        facets++;
    }

    /**
     * The rain or the snow gathered in crater {@code i}: a level surface at
     * the height it has risen to, out to where the bowl rises above it
     * towards each of the mouth's corners, water dark with a little of the
     * sky in it and dimpled by drops, or white snow; cut to the mouths as
     * the rest of the inside is.
     */
    private void fill(int i, float x, float z, int slot, int sides, int mouth) {
        filled = 0;
        boolean rain = Weather.raining();
        if (!rain && !Weather.snowing()) {
            return;
        }
        float bottom = Craters.SEEN.ground(x, z);
        float depth = bottom - Craters.GROUND;
        float share = fillShare(i);
        if (depth < 4F || share <= 0.01F) {
            return;
        }
        float level = bottom - depth * share;
        for (int k = 0; k < sides; k++) {
            // towards this corner of the mouth, the farthest out the bowl is still below the level
            Craters.SEEN.corner(slot, mouth, k, corner);
            float lo = 0F;
            float hi = 1F;
            for (int step = 0; step < 10; step++) {
                float mid = (lo + hi) * 0.5F;
                if (Craters.SEEN.ground(x + corner[0] * mid, z + corner[1] * mid) > level) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            fillX[k] = x + corner[0] * lo;
            fillZ[k] = z + corner[1] * lo;
        }
        int rgb = rain ? Rgb.blend(WATER_DARK, skyColor, WATER_SKY) : SNOW_FILL;
        int color = fogged(Rgb.litOut(rgb, 0F, -1F, 0F), x, level, z);
        for (int k = 0; k < sides; k++) {
            px[0] = x;
            py[0] = level;
            pz[0] = z;
            px[1] = fillX[k];
            py[1] = level;
            pz[1] = fillZ[k];
            px[2] = fillX[(k + 1) % sides];
            py[2] = level;
            pz[2] = fillZ[(k + 1) % sides];
            hole.add(px, py, pz, 3, color, rain ? 0.9F : 1F, HoleClip.IN_HOLE);
            filled++;
        }
        if (rain) {
            // drops dimpling it: small pale rings, new ones each tick
            int dimple = fogged(Rgb.blend(skyColor, 0xFFFFFF, 0.5F), x, level, z);
            float reach = Craters.SEEN.mouth(slot) * 0.5F * (float) Math.sqrt(share / FILL_SHARE);
            for (int d = 0; d < 10; d++) {
                float a = facetHash(d, nowTick, i) * 6.2832F;
                float r = reach * (float) Math.sqrt(facetHash(nowTick, d, i + 7));
                float cx = x + (float) Math.cos(a) * r;
                float cz = z + (float) Math.sin(a) * r;
                float w = 5F + 4F * facetHash(d, i, nowTick);
                for (int c = 0; c < 4; c++) {
                    px[c] = cx + RING_COS[c * SIDES / 4] * w;
                    py[c] = level - 0.5F;
                    pz[c] = cz + RING_SIN[c * SIDES / 4] * w;
                }
                hole.add(px, py, pz, 4, dimple, 0.6F, HoleClip.ON_HOLE);
            }
        }
    }

    /**
     * Crater {@code i}'s embers while it smoulders in the dry: small glowing
     * flakes on its bottom, flickering, dimmer as it dies down; in the hole
     * ({@code inHole}, cut to what is seen through its mouth) or as marks
     * on a scorch.
     */
    private void embers(int i, float x, float y, float z, float s, boolean inHole) {
        embers = 0;
        float now = smoulderNow(i);
        if (now <= 0F || wet()) {
            return;
        }
        for (int e = 0; e < EMBERS; e++) {
            float a = facetHash(e, 3, i) * 6.2832F;
            float out = 70F * s * (float) Math.sqrt(facetHash(e, 5, i));
            float cx = x + (float) Math.cos(a) * out;
            float cz = z + (float) Math.sin(a) * out;
            float flicker = 0.55F + 0.45F * facetHash(e, nowTick / 2, i);
            float w = (6F + 6F * facetHash(e, 7, i)) * s;
            for (int c = 0; c < 3; c++) {
                double turn = a + c * 2.0944D;
                px[c] = cx + (float) Math.cos(turn) * w;
                pz[c] = cz + (float) Math.sin(turn) * w;
                // on the bowl's floor, or on the scorch (on a raised road too)
                py[c] = (inHole ? Craters.SEEN.ground(px[c], pz[c]) : y) - 1.2F;
            }
            int rgb = drawing.shown(EMBER[e % EMBER.length], cx, py[0], cz);
            float cover = Math.min(1F, (0.35F + 0.65F * (float) Math.sqrt(now)) * flicker);
            if (inHole) {
                hole.add(px, py, pz, 3, rgb, cover, HoleClip.IN_HOLE);
            } else {
                drawing.mark(true);
                drawing.color(rgb);
                drawing.dither(cover);
                drawing.glow(now);
                drawing.world(px, py, pz, 3);
                drawing.glow(0F);
                drawing.mark(false);
            }
            embers++;
        }
    }

    /** The canvas the crater is being drawn into, for its fog. */
    private Canvas drawing;

    private int fogged(int rgb, float x, float y, float z) {
        return drawing.fog(rgb, x, y, z);
    }

    private final float[] fillX = new float[MAX_SIDES];
    private final float[] fillZ = new float[MAX_SIDES];
    private int skyColor = 0x8090A0;

    /**
     * Chunks of rubble thrown onto crater {@code i}'s lip, and some fallen
     * onto the upper ledges of its bowl: blocks of earth and burnt ground
     * lying at odd angles, each its own from the crater, standing on the
     * race's ground, in the lattice's cells.
     */
    private void rubble(Canvas canvas, int i, int slot, int rings, int sides, int mouth, float s, int earth,
            int burnt, int lip) {
        rubble = 0;
        int kind = craterKind[i];
        int blocks = Math.max(8, (int) (RUBBLE * s));
        boolean ledges = Craters.wide() && mouth >= 2;
        for (int b = 0; b < blocks; b++) {
            // two in three on the lip, the rest on the ledges just inside the mouth
            boolean onLip = !ledges || b % 3 != 2;
            int n = onLip ? mouth + (int) (facetHash(b, 1, i) * Math.max(1, rings - 2 - mouth))
                    : mouth - 2 + (int) (facetHash(b, 1, i) * 2F);
            n = Math.max(0, Math.min(rings - 2, n));
            int k = (int) (facetHash(b, 3, i) * sides) % sides;
            float t = facetHash(b, 5, i);
            float v = 0.15F + 0.7F * facetHash(b, 15, i);
            int a0 = n * (sides + 1) + k;
            int a1 = a0 + sides + 1;
            float bx = (gx[a0] + (gx[a0 + 1] - gx[a0]) * t) * (1F - v) + (gx[a1] + (gx[a1 + 1] - gx[a1]) * t) * v;
            float bz = (gz[a0] + (gz[a0 + 1] - gz[a0]) * t) * (1F - v) + (gz[a1] + (gz[a1 + 1] - gz[a1]) * t) * v;
            float by = Craters.SEEN.ground(bx, bz);
            float half = RUBBLE_BIG * s * (0.3F + 0.7F * facetHash(b, 7, i)) * 0.5F;
            float tall = half * (0.6F + 0.8F * facetHash(b, 9, i));
            float yaw = facetHash(b, 11, i) * 6.2832F;
            // on the lip the ground it was dug in: slabs of the road (flat, broken), turf, snow; the rest earth
            boolean ofGround = onLip && kind != Ground.DIRT && b % 3 != 0;
            if (ofGround && kind == Ground.ROAD) {
                tall *= 0.45F;
                half *= 1.25F;
                slabs++;
            } else if (ofGround && kind == Ground.GRASS) {
                turf++;
            }
            block(canvas, bx, by + tall * 0.25F, bz, half, tall, yaw, ofGround ? lip : b % 3 == 0 ? burnt : earth,
                    0.85F + 0.25F * facetHash(b, 13, i));
            rubble++;
        }
    }

    private final float[] cxs = new float[4];
    private final float[] czs = new float[4];

    /** A block {@code 2 half} wide and {@code tall} high standing on {@code (bx, by, bz)}, turned {@code yaw}: its faces turned to the eye, then its top, given to the hole. */
    private void block(Canvas canvas, float bx, float by, float bz, float half, float tall, float yaw, int rgb,
            float shade) {
        float c = (float) Math.cos(yaw) * half;
        float s = (float) Math.sin(yaw) * half;
        cxs[0] = bx + c - s;
        cxs[1] = bx + c + s;
        cxs[2] = bx - c + s;
        cxs[3] = bx - c - s;
        czs[0] = bz + s + c;
        czs[1] = bz + s - c;
        czs[2] = bz - s - c;
        czs[3] = bz - s + c;
        float top = by - tall;
        int lit = Rgb.times(rgb, shade);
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
            int color = canvas.fog(Rgb.litOut(lit, nx / nl, 0F, nz / nl), mx, by, mz);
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
            hole.add(px, py, pz, 4, color, 1F, HoleClip.BELOW);
        }
        if (eyeY < top) {
            int color = canvas.fog(Rgb.litOut(lit, 0F, -1F, 0F), bx, top, bz);
            for (int f = 0; f < 4; f++) {
                px[f] = cxs[f];
                py[f] = top;
                pz[f] = czs[f];
            }
            hole.add(px, py, pz, 4, color, 1F, HoleClip.BELOW);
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
