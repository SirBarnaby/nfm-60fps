package nfm.lit.features.powerups;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

import nfm.lit.features.Canvas;
import nfm.lit.features.CarLooks;
import nfm.lit.features.CheckCanvas;
import nfm.lit.features.CheckRace;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Explosions;
import nfm.lit.features.Ground;
import nfm.lit.features.RaceView;
import nfm.lit.features.Strewn;
import nfm.lit.features.Weather;

/**
 * The debris that explosions throw and that stays (powerups, the owner,
 * 2026-12-10: "Terrain type, which it explodes on? I am thinking, physx
 * particles which throw shit everywhere, when something explodes. And the
 * particles stay. I want all particles to stay, everywhere (and we need to
 * keep it optimized, also)"): the four grounds, a race of blasts, where the
 * pieces lie, and a crater on a road and on grass.
 */
final class StrewnCheck {

    private static final String F = "powerups";
    private static final int ROAD_RGB = 0x6A6A6E;
    private static final int GRASS_RGB = 0x5E8A3A;
    private static final int SAND_RGB = 0xC8B48A;

    private StrewnCheck() {
    }

    static void run() {
        int weather = Weather.kind();
        try {
            fourGrounds();
            raceOfBlasts();
            inTheAir();
            oneHeap();
            everywhere();
            roadAndGrass();
        } finally {
            Weather.set(weather);
            Strewn.raceEnds();
            Craters.SEEN.clear();
            Craters.RACE.clear();
        }
    }

    /** One car far off; a road piece about {@code (0, 0)} if {@code road}; the ground {@code ground}; the store kept. */
    private static RaceView stage(boolean road, int ground) {
        RaceView v = new RaceView();
        v.fit(1);
        v.cars = 1;
        v.humans = 1;
        v.seed = 21L;
        v.radius[0] = 120;
        v.x[0] = 90000F;
        v.y[0] = 220F;
        v.groundColor = ground;
        if (road) {
            v.pieces = 1;
            v.pieceX = new float[] {0F};
            v.pieceY = new float[] {250F};
            v.pieceZ = new float[] {0F};
            v.pieceRadX = new float[] {700F};
            v.pieceRadY = new float[] {10F};
            v.pieceRadZ = new float[] {700F};
            v.pieceXY = new int[] {0};
            v.pieceZY = new int[] {0};
            v.pieceRgb = new int[] {ROAD_RGB};
            v.pieceSurface = new int[] {0};
        }
        Strewn.raceStarts(v);
        return v;
    }

    /** Ticks the store until every piece thrown has landed (at most ten seconds). */
    private static void settle(RaceView v) {
        for (int t = 0; t < 19 * 10 && Strewn.RACE.thrownFlying() > 0; t++) {
            v.tick++;
            Strewn.RACE.tick(v);
        }
    }

    /**
     * Four grounds: a stick on a road, on grass, on dirt and in snow each
     * throws at least 120 pieces, most in that ground's colours, some landing
     * over 1,000 away, and slabs or clods bigger than the rest.
     */
    private static void fourGrounds() {
        String[] names = {"a road", "grass", "dirt", "snow"};
        StringBuilder said = new StringBuilder();
        boolean ok = true;
        float[] p = new float[3];
        for (int g = 0; g < 4; g++) {
            Weather.set(g == 3 ? Weather.SNOW : Weather.DRY);
            RaceView v = stage(g == 0, g == 2 ? SAND_RGB : GRASS_RGB);
            Explosions e = new Explosions("check");
            e.start(v);
            e.explode(v, 0F, 250F, 0F, 250F, false, 1F, null, false);
            settle(v);
            int pieces = Strewn.RACE.count();
            int ofGround = 0;
            int big = 0;
            float far = 0F;
            for (int i = 0; i < pieces; i++) {
                ofGround += of(g, Strewn.RACE.color(i)) ? 1 : 0;
                big += Strewn.RACE.block(i) && Strewn.RACE.size(i) >= 20F ? 1 : 0;
                Strewn.RACE.position(i, p);
                far = Math.max(far, (float) Math.sqrt(p[0] * p[0] + p[2] * p[2]));
            }
            boolean kindRight = e.lastThrownKind == g;
            boolean good = kindRight && pieces >= 120 && ofGround * 2 >= pieces && far > 1000F && big >= 8;
            ok &= good;
            said.append(said.length() == 0 ? "" : "; ").append(names[g]).append(" (found ")
                    .append(Ground.NAMES[Math.max(0, e.lastThrownKind)]).append("): ").append(pieces)
                    .append(" pieces, ").append(ofGround).append(" of its colours, ").append(big)
                    .append(" slabs or clods, the farthest ").append(Math.round(far)).append(" away");
        }
        Weather.set(Weather.DRY);
        check(F, "an explosion throws debris of the ground it blows up: a road, grass, dirt, snow", ok, said.toString());
    }

    /** True if {@code rgb} is of ground {@code g}'s colours: grey asphalt, green turf, the sand, white snow. */
    private static boolean of(int g, int rgb) {
        int r = rgb >> 16 & 0xff;
        int gr = rgb >> 8 & 0xff;
        int b = rgb & 0xff;
        return switch (g) {
            case 0 -> Math.abs(r - gr) < 14 && Math.abs(gr - b) < 14;
            case 1 -> gr > r + 6 && gr > b + 6;
            case 2 -> r > gr && gr > b && r - b > 40 && r > 110;
            default -> r > 200 && gr > 200 && b > 200;
        };
    }

    /**
     * A race of blasts: 200 sticks across a stage; every piece that landed
     * still lies at the end, a car driving through moves the pieces it hits;
     * then 100,000 pieces lie, none ever taken away, and a frame among them
     * costs little more than one among none, with at most 3,000 drawn.
     */
    private static void raceOfBlasts() {
        RaceView v = stage(false, GRASS_RGB);
        Explosions e = new Explosions("check");
        e.start(v);
        int thrown = 0;
        for (int b = 0; b < 200; b++) {
            float bx = (b % 20) * 2500F;
            float bz = (b / 20) * 2500F;
            int before = Strewn.RACE.count() + Strewn.RACE.thrownFlying();
            e.explode(v, bx, 250F, bz, 250F, false, 1F, null, false);
            thrown += Strewn.RACE.count() + Strewn.RACE.thrownFlying() - before;
            if (b % 10 == 9) {
                for (int t = 0; t < 19; t++) {
                    v.tick++;
                    Strewn.RACE.tick(v);
                }
            }
        }
        settle(v);
        int landed = Strewn.RACE.count();
        float[] p = new float[3];
        // the first piece far from where the car will drive, to see it is never moved
        int still = -1;
        for (int i = 0; i < landed && still < 0; i++) {
            Strewn.RACE.position(i, p);
            if (Math.abs(p[2]) > 600F || Math.abs(p[0] - 2500F) > 900F) {
                still = i;
            }
        }
        Strewn.RACE.position(still, p);
        float stillX = p[0];
        float stillZ = p[2];
        // a car drives through the debris of the blast at (2500, 0), along x
        int kickedBefore = Strewn.RACE.kicked();
        v.vx[0] = 30F;
        v.vz[0] = 0F;
        v.y[0] = 220F;
        v.z[0] = 0F;
        for (int t = 0; t < 60; t++) {
            v.x[0] = 1600F + t * 30F;
            v.tick++;
            Strewn.RACE.tick(v);
        }
        v.x[0] = 90000F;
        v.vx[0] = 0F;
        settle(v);
        for (int t = 0; t < 19 * 4; t++) {
            v.tick++;
            Strewn.RACE.tick(v);
        }
        int kicked = Strewn.RACE.kicked() - kickedBefore;
        boolean allLie = landed == thrown && Strewn.RACE.count() == landed && Strewn.RACE.lying() == landed;
        // then 100,000 lie: none is ever taken away
        int more = 100_000 - landed;
        for (int k = 0; k < more; k++) {
            Strewn.RACE.drop(-30000F + (k % 400) * 75F, 250F, -30000F + (k / 400) * 75F, 8F, 0x5C4A34, 4, k);
        }
        Strewn.RACE.position(still, p);
        boolean kept = Strewn.RACE.count() == 100_000 && p[0] == stillX && p[2] == stillZ;
        // a frame amid the most of them, from the chase camera's height, against one with none
        float amid = cost(v, -15000F, -26000F);
        int drawn = Strewn.RACE.drawn;
        Strewn.RACE.start(v);
        float none = cost(v, -15000F, -26000F);
        float more_ms = amid - none;
        check(F, "every piece that lands stays: a race of 200 blasts, then 100,000 pieces, none taken away, drawn"
                + " cheaply", allLie && kicked > 0 && kept && more_ms <= 0.6F && drawn <= Strewn.SHOWN && drawn > 500,
                thrown + " thrown by 200 sticks, " + landed + " landed, and all still lie after a car drove"
                        + " through and kicked " + kicked + "; with 100,000 lying the first far from the car is "
                        + (kept ? "where it fell" : "moved or gone") + "; a frame among them " + n(amid)
                        + " ms against " + n(none) + " ms among none (" + n(more_ms) + " more, at most 0.6), "
                        + drawn + " pieces drawn (at most " + Strewn.SHOWN + ")");
    }

    /**
     * The budget holds with pieces in the air too: 4,000 flying and 20,000
     * lying about the eye draw at most {@link Strewn#SHOWN}; then, with only
     * 500 in the air, those and the nearest lying pieces fill it.
     */
    private static void inTheAir() {
        RaceView v = stage(false, GRASS_RGB);
        for (int k = 0; k < 20_000; k++) {
            Strewn.RACE.drop(-15000F + (k % 200) * 30F, 250F, -24000F + (k / 200) * 30F, 20F, 0x5C4A34, 5, k);
        }
        for (int k = 0; k < 4000; k++) {
            Strewn.RACE.fling(-15000F + (k % 50) * 40F, -400F, -23000F + (k / 50) * 40F, 0F, 0F, 0F, 20F, 0F,
                    0x5C4A34, 4);
        }
        cost(v, -15000F, -26000F);
        int allFlying = Strewn.RACE.drawn;
        // a piece in the air turns smoothly between ticks, not a step a tick (the owner, 2026-12-10: "Debris was
        // also stuttery")
        check(F, "a piece in the air is drawn turning on between ticks", turned > 0 && turnedAny,
                turned + " polygons of pieces in the air drawn turning");
        for (int t = 0; t < 19 * 3; t++) {
            v.tick++;
            Strewn.RACE.tick(v);
        }
        int leftFlying = Strewn.RACE.thrownFlying();
        for (int k = 0; k < 500; k++) {
            Strewn.RACE.fling(-15000F + (k % 50) * 40F, -400F, -23000F + (k / 50) * 40F, 0F, 0F, 0F, 20F, 0F,
                    0x5C4A34, 4);
        }
        cost(v, -15000F, -26000F);
        int some = Strewn.RACE.drawn;
        check(F, "at most " + Strewn.SHOWN + " pieces are drawn a frame, the ones in the air counted too",
                allFlying <= Strewn.SHOWN && leftFlying == 0 && some == Strewn.SHOWN,
                "4,000 in the air over 20,000 lying: " + allFlying + " drawn; once they landed, 500 more in the air: "
                        + some + " drawn (at most " + Strewn.SHOWN + ")");
    }

    /**
     * A heap of 100,000 small pieces in one cell in the picture, with one big
     * block among them so the cell is not passed over: finding the frame's
     * pieces looks at no more than {@link Strewn#LOOKED_AT} and costs no more
     * than the 100,000 spread out may (0.6 ms more than none).
     */
    private static void oneHeap() {
        RaceView v = stage(false, GRASS_RGB);
        float none = cost(v, -15000F, -26000F);
        Strewn.RACE.dropBlock(-15000F + 300F, 250F, -22000F + 300F, 40F, 14F, 0x5C4A34, 0F);
        for (int k = 0; k < 100_000; k++) {
            Strewn.RACE.drop(-15000F + 20F + (k % 300) * 2F, 250F, -22000F + 20F + (k / 300) * 1.8F, 2F, 0x5C4A34,
                    4, k);
        }
        float heap = cost(v, -15000F, -26000F);
        int looked = Strewn.RACE.looked;
        float more = heap - none;
        check(F, "a heap of 100,000 small pieces in one cell in the picture costs no more than the budget allows",
                looked > 0 && looked <= Strewn.LOOKED_AT && more <= 0.6F && Strewn.RACE.drawn <= Strewn.SHOWN,
                "a frame looked at " + looked + " pieces (at most " + Strewn.LOOKED_AT + "), drew "
                        + Strewn.RACE.drawn + ", " + n(heap) + " ms against " + n(none) + " ms among none ("
                        + n(more) + " more, at most 0.6)");
    }

    /** Pieces in the air drawn turning by the last {@link #cost}, and whether any turned at all. */
    private static int turned;
    private static boolean turnedAny;

    /** The time, ms, to queue and draw the store's pieces for a frame seen from {@code (x, 120, z)} (the median of 60). */
    private static float cost(RaceView v, float x, float z) {
        turned = 0;
        turnedAny = false;
        Canvas canvas = new Quiet();
        float[] took = new float[60];
        for (int f = -40; f < took.length; f++) {
            long from = System.nanoTime();
            DrawQueue queue = new DrawQueue();
            queue.begin(x, 120F, z, v.tick);
            queue.view(0, 45F, 10F, 16F / 9F);
            queue.owner(0);
            Strewn.RACE.queue(queue);
            queue.sort();
            DrawQueue.Drawer drawer = (o, item) -> Strewn.RACE.draw(canvas, item);
            queue.before(Integer.MAX_VALUE, false, drawer);
            queue.end(drawer);
            if (f >= 0) {
                took[f] = (System.nanoTime() - from) / 1e6F;
            }
        }
        java.util.Arrays.sort(took);
        return took[took.length / 2];
    }

    /** A canvas that draws nothing, to time the work of finding and placing the pieces alone. */
    private static final class Quiet implements Canvas {
        float sink;

        @Override
        public void color(int rgb) {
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
        }

        @Override
        public void glow(float level) {
        }

        @Override
        public void world(float[] x, float[] y, float[] z, int n) {
            sink += x[0];
        }

        @Override
        public void moving(float[] x, float[] y, float[] z, float vx, float vy, float vz, int n) {
            sink += x[0];
        }

        @Override
        public void moving(float[] x, float[] y, float[] z, float[] vx, float[] vy, float[] vz, int n) {
            sink += x[0];
        }

        @Override
        public void turning(float[] x, float[] y, float[] z, float midX, float midY, float midZ, float vx, float vy,
                float vz, float ax, float ay, float az, int n) {
            sink += x[0];
            turned++;
            turnedAny |= ax != 0F || ay != 0F || az != 0F;
        }

        @Override
        public void screen(float[] x, float[] y, int n) {
        }

        @Override
        public void atCar(int car, float[] x, float[] y, float[] z, int n) {
        }

        @Override
        public void onCar(int car, float[] x, float[] y, float[] z, int n) {
        }

        @Override
        public void onBody(int car, float[] x, float[] y, float[] z, int n) {
        }

        @Override
        public void onGround(int car, float[] x, float[] y, float[] z, float[] groundY, int n) {
        }

        @Override
        public void onWheel(int car, float[] x, float[] y, float[] z, int n, int steerX, int hubY, int hubZ) {
        }
    }

    /**
     * Everywhere: a piece lies on what is under it: the flat ground, a
     * crater's bowl, a raised floor and a ramp, not above or under it; and
     * is drawn there, flat on it.
     */
    private static void everywhere() {
        RaceView v = stage(false, GRASS_RGB);
        v.pieces = 2;
        v.pieceX = new float[] {3000F, -3000F};
        v.pieceY = new float[] {150F, 190F};
        v.pieceZ = new float[] {0F, 0F};
        v.pieceRadX = new float[] {300F, 200F};
        v.pieceRadY = new float[] {10F, 60F};
        v.pieceRadZ = new float[] {300F, 200F};
        v.pieceXY = new int[] {0, 0};
        v.pieceZY = new int[] {0, 17};
        v.pieceRgb = new int[] {ROAD_RGB, ROAD_RGB};
        v.pieceSurface = new int[] {0, 0};
        Ground.RACE.start(v);
        Craters.RACE.clear();
        Craters.RACE.dig(new CheckRace(2, 4), 0F, 2000F, 250F, 1F);
        Craters.SEEN.copy(Craters.RACE);
        float tan = (float) Math.tan(Math.toRadians(17D));
        float[][] at = {{0F, 0F, 250F}, {0F, 2000F, Craters.SEEN.ground(0F, 2000F)}, {3000F, 0F, 150F},
            {-3000F, 80F, 190F + 80F * tan}};
        StringBuilder said = new StringBuilder();
        boolean ok = true;
        float[] p = new float[3];
        for (float[] a : at) {
            int i = Strewn.RACE.drop(a[0], a[2] - 30F, a[1], 10F, 0x808080, 5, 0F);
            Strewn.RACE.position(i, p);
            ok &= Math.abs(p[1] - a[2]) < 0.5F;
            said.append(said.length() == 0 ? "" : ", ").append(n(p[1] - a[2]));
        }
        // thrown onto the ramp, it lands on it
        Strewn.RACE.fling(-3000F, 0F, -60F, 0F, 0F, 0F, 10F, 4F, 0x808080, 4);
        settle(v);
        Strewn.RACE.position(Strewn.RACE.count() - 1, p);
        float ramp = p[1] - (190F + p[2] * tan);
        ok &= Math.abs(ramp) < 0.5F;
        // drawn flat on its floor: the ramp's chip's corners lie on the ramp
        CheckCanvas canvas = new CheckCanvas();
        canvas.keeping = true;
        canvas.frameStrewn(-3000F, -200F, -900F, v.tick);
        float worst = 0F;
        for (float[] c : canvas.kept) {
            for (int k = 0; k + 2 < c.length; k += 3) {
                if (Math.abs(c[k] + 3000F) < 150F && Math.abs(c[k + 2]) < 150F) {
                    worst = Math.max(worst, Math.abs(c[k + 1] - (190F + c[k + 2] * tan) + 0.6F));
                }
            }
        }
        ok &= canvas.kept.size() > 0 && worst < 6F;
        check(F, "a piece lies on what is under it: the ground, a crater's bowl, a raised floor, a ramp", ok,
                "dropped pieces this far off their floor: " + said + "; thrown onto the ramp " + n(ramp)
                        + "; drawn corners on the ramp at most " + n(worst) + " off it (a block's top is its height"
                        + " above)");
        Craters.SEEN.clear();
        Craters.RACE.clear();
    }

    /**
     * A crater shows the ground it was dug in: on a road slabs of the road's
     * colour round its lip and an earth bowl, on grass green torn edges and
     * an earth bowl, both with at least six dark rays past the lip.
     */
    private static void roadAndGrass() {
        StringBuilder said = new StringBuilder();
        boolean ok = true;
        for (int g = 0; g < 2; g++) {
            boolean road = g == 0;
            RaceView v = stage(road, GRASS_RGB);
            Craters.RACE.clear();
            Craters.RACE.dig(new CheckRace(2, 4), 0F, 0F, 250F, 1F);
            Craters.SEEN.copy(Craters.RACE);
            Explosions e = new Explosions("check");
            e.start(v);
            e.explode(v, 0F, 250F, 0F, 250F, true, 1F, null, false);
            DrawQueue queue = new DrawQueue();
            queue.begin(0F, -500F, -1500F, 0);
            e.queue(queue, 0);
            CheckCanvas canvas = new CheckCanvas();
            canvas.keeping = true;
            e.draw(canvas, 0);
            int lip = 0;
            int bowlEarth = 0;
            int bowl = 0;
            float reach = e.craterReach(0) / 1.25F;
            float farRay = 0F;
            for (int k = 0; k < canvas.kept.size(); k++) {
                float[] c = canvas.kept.get(k);
                int rgb = canvas.keptColor.get(k);
                float deepest = 0F;
                float farthest = 0F;
                for (int q = 0; q + 2 < c.length; q += 3) {
                    deepest = Math.max(deepest, c[q + 1]);
                    farthest = Math.max(farthest, (float) Math.sqrt(c[q] * c[q] + c[q + 2] * c[q + 2]));
                }
                if (canvas.keptMark.get(k)) {
                    if (c.length == 9) {
                        farRay = Math.max(farRay, farthest);
                    }
                    continue;
                }
                if (deepest > 262F) {
                    bowl++;
                    bowlEarth += earthy(rgb) ? 1 : 0;
                } else if (of(road ? 0 : 1, rgb)) {
                    lip++;
                }
            }
            boolean good = (road ? e.slabs >= 6 : e.turf >= 6 || lip >= 20) && lip >= 20 && bowlEarth * 2 >= bowl
                    && e.rays >= 6 && farRay > reach * 1.2F;
            ok &= good;
            said.append(said.length() == 0 ? "" : "; ").append(road ? "on a road: " : "on grass: ")
                    .append(road ? e.slabs + " slabs" : e.turf + " turf blocks").append(", ").append(lip)
                    .append(" polygons of the ground's colour on the lip, ").append(bowlEarth).append(" of ")
                    .append(bowl).append(" in the bowl earth, ").append(e.rays).append(" rays out to ")
                    .append(Math.round(farRay)).append(" (the lip ").append(Math.round(reach)).append(")");
        }
        check(F, "a crater shows the ground it was dug in: road slabs or torn turf on its lip, an earth bowl, dark"
                + " rays", ok, said.toString());
    }

    /** Earth: brown, red over green over blue. */
    private static boolean earthy(int rgb) {
        int r = rgb >> 16 & 0xff;
        int g = rgb >> 8 & 0xff;
        int b = rgb & 0xff;
        return r >= g && g >= b && r - b > 12;
    }
}
