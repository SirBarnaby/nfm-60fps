package nfm.lit.features.night;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import nfm.lit.features.CarShape;
import nfm.lit.features.CheckCanvas;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.ExtrasCheck;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.RaceView;
import nfm.lit.features.StageAir;

/**
 * Checks night mode (night, "Night mode"): every stage file's air read by
 * day and at night, as the game reads it, and the colours it ends with
 * after the stage's light; the night stages 10 and 14 left alone. That the
 * game then lights the lamps and puts the stars out is shown by a hidden
 * run's log ({@code -Dnfm.night=night}: "the race: ... lamps lit, 40
 * stars, made night by night mode").
 * <p>
 * Then every racer's lights ({@link NightLights}), on cars set out on flat
 * ground as the race would show them: seven standing side by side, one
 * standing in another's beam and then moving aside, a wall across a beam.
 */
public final class NightCheck {

    private static final String F = NightFeature.ID;

    private NightCheck() {
    }

    public static void run() {
        int was = FeatureSettings.get(F);
        try {
            dayStageAtNight();
            sevenCars();
            lightsGoWithTheCar();
            carInBeam();
            wallInBeam();
            twoBeams();
            nextGateGlows();
            lighterOnTheRoad();
        } finally {
            FeatureSettings.set(F, was);
        }
    }

    /**
     * The headlights' light on the road is a fifth lighter than at first and still fades out band by band (the
     * owner, 2026-12-10: the headlights effect "looks great, but if it wasnt so heavily distracting from the game").
     */
    private static void lighterOnTheRoad() {
        boolean fades = true;
        for (int b = 1; b < NightLights.COVER.length; b++) {
            fades &= NightLights.COVER[b] < NightLights.COVER[b - 1];
        }
        check(F, "the headlights' light on the road is lighter, fading out band by band",
                NightLights.COVER[0] <= 0.35F && fades, "the nearest band covers " + NightLights.COVER[0]
                        + " of its pixels (0.42 before), the farthest " + NightLights.COVER[NightLights.COVER.length - 1]);
    }

    /** Stage 1 by day and at night; the night stages the same either way; every stage darker at night. */
    private static void dayStageAtNight() {
        float[] day = stage("nfm2/1", NightFeature.OFF);
        float[] night = stage("nfm2/1", NightFeature.NIGHT);
        boolean third = night[0] <= day[0] / 3F && night[1] <= day[1] / 3F && night[2] <= day[2] / 3F;
        boolean nightStages = true;
        StringBuilder same = new StringBuilder();
        for (String s : new String[] {"nfm2/10", "nfm2/14"}) {
            float[] off = stage(s, NightFeature.OFF);
            float[] on = stage(s, NightFeature.NIGHT);
            boolean alike = java.util.Arrays.equals(off, on) && !darkened;
            nightStages &= alike;
            same.append(same.isEmpty() ? "" : ", ").append(s).append(alike ? " the same" : " CHANGED");
        }
        // every stage the game has: night ones untouched, day ones at night no brighter than the darkest of the
        // game's own night stages (stage 14) in sky, ground and fog: "dark as the game's own night stages are"
        float[] gameNight = stage("nfm2/14", NightFeature.OFF);
        int stages = 0;
        int darker = 0;
        float brightest = 0F;
        for (String set : new String[] {"nfm1", "nfm2", "mp"}) {
            for (int k = 1; k <= 20; k++) {
                Path file = Path.of("data/stages", set, k + ".txt");
                if (!Files.exists(file)) {
                    continue;
                }
                stages++;
                float[] off = stage(set + "/" + k, NightFeature.OFF);
                float[] on = stage(set + "/" + k, NightFeature.NIGHT);
                if (!darkened && java.util.Arrays.equals(off, on)) {
                    darker++; // a night stage: left as it is
                    continue;
                }
                float share = 0F;
                for (int i = 0; i < 3; i++) {
                    share = Math.max(share, on[i] / Math.max(1F, gameNight[i]));
                }
                brightest = Math.max(brightest, share);
                if (share <= 1F) {
                    darker++;
                }
            }
        }
        check(F, "a day stage at night: sky, ground and fog at most a third as bright; the night stages as they were",
                third && nightStages && stages > 30 && darker == stages,
                "stage 1's sky " + n(night[0]) + " against " + n(day[0]) + " by day, ground " + n(night[1])
                        + " against " + n(day[1]) + ", fog " + n(night[2]) + " against " + n(day[2]) + "; " + same
                        + "; of " + stages + " stages " + darker + " night already or at night as dark as stage 14"
                        + " or darker (the brightest " + n(brightest) + " of stage 14's sky, ground or fog)");
        ExtrasCheck.waiting(F, "the owner signs off night mode", "the owner races a day stage at night, dry, in the"
                + " rain and in the snow, and says whether it reads as night");
    }

    /** Whether the last stage read was made night. */
    private static boolean darkened;

    /**
     * Stage {@code name}'s air read with the night switch at {@code value}:
     * the brightness (luma, 0 to 255) of its sky, ground and fog after the
     * stage's light, as the game colours them.
     */
    private static float[] stage(String name, int value) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of("data/stages", name + ".txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        FeatureSettings.set(F, value);
        NightFeature night = NightFeature.forCheck();
        int[] c = new int[5];
        c[0] = lines.stream().anyMatch(l -> l.trim().startsWith("lightson")) ? 1 : 0;
        night.air(StageAir.BEGIN, c);
        int[] snap = {0, 0, 0};
        float[] out = new float[3];
        for (String raw : lines) {
            String line = raw.trim();
            int what = line.startsWith("snap") ? StageAir.SNAP : line.startsWith("sky") ? StageAir.SKY
                    : line.startsWith("ground") ? StageAir.GROUND : line.startsWith("fog") ? StageAir.FOG : -1;
            if (what < 0) {
                continue;
            }
            String[] parts = line.substring(line.indexOf('(') + 1, line.indexOf(')')).split(",");
            for (int k = 0; k < 3; k++) {
                c[k] = Integer.parseInt(parts[k].trim());
            }
            night.air(what, c);
            if (what == StageAir.SNAP) {
                System.arraycopy(c, 0, snap, 0, 3);
            } else {
                // the game's colour: the file's, plus the stage's light, within 0 to 255
                float[] rgb = new float[3];
                for (int k = 0; k < 3; k++) {
                    rgb[k] = Math.max(0F, Math.min(255F, c[k] + c[k] * snap[k] / 100F));
                }
                out[what == StageAir.SKY ? 0 : what == StageAir.GROUND ? 1 : 2] = 0.299F * rgb[0] + 0.587F * rgb[1]
                        + 0.114F * rgb[2];
            }
        }
        darkened = night.darkened();
        return out;
    }

    /* ------------------------------------------------------------ the lights */

    /** The cars' middle, over flat ground: as high as a car of radius 50 stands. */
    private static final float CAR_Y = Craters.GROUND - 22F;

    /** {@code cars} cars standing on flat ground at night, facing +z, nothing else on the stage. */
    private static RaceView night(int cars) {
        RaceView v = new RaceView();
        v.fit(cars);
        v.cars = cars;
        v.humans = 1;
        v.lightsOn = true;
        for (int c = 0; c < cars; c++) {
            v.y[c] = CAR_Y;
            v.radius[c] = 50;
            v.grounded[c] = true;
            v.shape[c] = box();
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.wheelY[c * RaceView.WHEELS + w] = Craters.GROUND;
                v.contact[c * RaceView.WHEELS + w] = true;
            }
        }
        v.pieces = 0;
        return v;
    }

    /** A car as a box 40 wide, 20 high and 100 long: its back, front, sides and roof, in that order. */
    private static CarShape box() {
        float[][] polys = {
            {-20, -20, -50, 20, -20, -50, 20, 0, -50, -20, 0, -50}, // the back (towards -z)
            {-20, -20, 50, 20, -20, 50, 20, 0, 50, -20, 0, 50}, // the front
            {-20, -20, -50, -20, -20, 50, -20, 0, 50, -20, 0, -50}, // the left
            {20, -20, -50, 20, -20, 50, 20, 0, 50, 20, 0, -50}, // the right
            {-20, -20, -50, 20, -20, -50, 20, -20, 50, -20, -20, 50}, // the roof
        };
        CarShape s = new CarShape();
        s.fit(polys.length, polys.length * 4);
        s.minX = s.minY = s.minZ = Float.MAX_VALUE;
        s.maxX = s.maxY = s.maxZ = -Float.MAX_VALUE;
        int at = 0;
        for (int i = 0; i < polys.length; i++) {
            s.first[i] = at;
            s.count[i] = 4;
            s.rgb[i] = 0x404040;
            s.wheel[i] = -1;
            for (int k = 0; k < 4; k++, at++) {
                s.x[at] = polys[i][k * 3];
                s.y[at] = polys[i][k * 3 + 1];
                s.z[at] = polys[i][k * 3 + 2];
                s.minX = Math.min(s.minX, s.x[at]);
                s.maxX = Math.max(s.maxX, s.x[at]);
                s.minY = Math.min(s.minY, s.y[at]);
                s.maxY = Math.max(s.maxY, s.y[at]);
                s.minZ = Math.min(s.minZ, s.z[at]);
                s.maxZ = Math.max(s.maxZ, s.z[at]);
            }
        }
        return s;
    }

    /** The farthest corner of car {@code c}'s two fans from each one's lamp, and the cover of their nearest and farthest bands. */
    private static float[] reach(NightLights l, int c, RaceView v) {
        float far = 0F;
        float near = 0F;
        float last = 0F;
        for (int f = c * NightLights.FANS; f < (c + 1) * NightLights.FANS; f++) {
            for (int k = 0; k < l.quads[f]; k++) {
                for (int i = 0; i < 4; i++) {
                    float dx = l.qx[f][k * 4 + i] - l.originX[f];
                    float dz = l.qz[f][k * 4 + i] - l.originZ[f];
                    far = Math.max(far, (float) Math.sqrt(dx * dx + dz * dz));
                }
                near = Math.max(near, k < 5 ? l.qCover[f][k] : 0F);
                last = l.qCover[f][k];
            }
        }
        return new float[] {far, near, last};
    }

    /** Quads in car {@code c}'s two fans. */
    private static int quads(NightLights l, int c) {
        return l.quads[c * NightLights.FANS] + l.quads[c * NightLights.FANS + 1];
    }

    /**
     * A car's lights go with it between the ticks (night, "Car lights move with their car in every frame"): its
     * fans, glow and glares are drawn in its own frame, first exactly where the tick put them, then, the car
     * turned 15 degrees and moved on as a frame between the ticks shows it, turned and moved with it.
     */
    private static void lightsGoWithTheCar() {
        RaceView v = night(1);
        v.xz[0] = 30;
        NightLights l = new NightLights();
        l.lamps = (car, rear) -> true;
        l.tick(v);
        float[] nose = {(float) -Math.sin(Math.toRadians(30D)), (float) Math.cos(Math.toRadians(30D))};
        DrawQueue queue = new DrawQueue();
        queue.begin(nose[0] * 700F, CAR_Y - 60F, nose[1] * 700F, 1);
        queue.owner(0);
        l.queue(queue, 0, 1000, 2000);
        CheckCanvas canvas = new CheckCanvas();
        canvas.race = v;
        List<float[]> before = drawn(l, canvas);
        int onGround = canvas.onGround;
        int onBody = canvas.onBody;
        // where the tick put them: the fans' corners as worked out in the world
        float placed = 0F;
        for (int k = 0; k < l.quads[0]; k++) {
            float[] c = before.get(k);
            for (int i = 0; i < 4; i++) {
                placed = Math.max(placed, Math.abs(c[i * 3] - l.qx[0][k * 4 + i]) + Math.abs(c[i * 3 + 1]
                        - l.qy[0][k * 4 + i]) + Math.abs(c[i * 3 + 2] - l.qz[0][k * 4 + i]));
            }
        }
        // the car turned and moved on, as a frame between the ticks shows it: every corner turned and moved with it
        v.xz[0] = 45;
        v.x[0] = 60F;
        v.z[0] = 90F;
        List<float[]> after = drawn(l, canvas);
        double turn = Math.toRadians(15D);
        float sin = (float) Math.sin(turn);
        float cos = (float) Math.cos(turn);
        float off = after.size() == before.size() ? 0F : Float.MAX_VALUE;
        for (int j = 0; j < before.size() && j < after.size(); j++) {
            float[] b = before.get(j);
            float[] a = after.get(j);
            for (int i = 0; i + 2 < b.length; i += 3) {
                // turned about the car's middle (0, 0) as RaceView turns by the yaw, then moved
                float x = b[i] * cos - b[i + 2] * sin + 60F;
                float z = b[i] * sin + b[i + 2] * cos + 90F;
                off = Math.max(off, Math.abs(a[i] - x) + Math.abs(a[i + 1] - b[i + 1]) + Math.abs(a[i + 2] - z));
            }
        }
        check(F, "a car's lights go with it: its patches of light, glow and glares drawn in its own frame",
                onGround == l.quads[0] + l.quads[1] + NightLights.GLOW_POLYGONS && onBody >= 2 && placed < 0.05F
                        && off < 0.05F,
                onGround + " on the ground with the car (" + (l.quads[0] + l.quads[1] + NightLights.GLOW_POLYGONS)
                        + " fan quads and glow), "
                        + onBody + " glares on its body; drawn " + n(placed) + " from where the tick put them; turned"
                        + " 15 degrees and moved on, " + n(off) + " from turned and moved with the car");
    }

    /** Car 0's fans, glow and glares as {@code canvas} keeps them in the world, the fans first. */
    private static List<float[]> drawn(NightLights l, CheckCanvas canvas) {
        canvas.reset();
        canvas.keeping = true;
        l.drawFan(canvas, 0);
        l.drawFan(canvas, 1);
        l.drawRear(canvas, 0);
        l.drawGlare(canvas, 0);
        canvas.keeping = false;
        return new java.util.ArrayList<>(canvas.kept);
    }

    /** Seven cars side by side at night: each lights the ground ahead and glows red behind; broken, wasted and by day nothing. */
    private static void sevenCars() {
        RaceView v = night(7);
        for (int c = 0; c < 7; c++) {
            v.x[c] = (c - 3) * 700F;
        }
        NightLights l = new NightLights();
        boolean[] broken = new boolean[7];
        broken[4] = true;
        l.lamps = (car, rear) -> !broken[car];
        v.wasted[5] = true;
        v.down[3] = true; // braking
        v.speed[3] = 20F;
        l.start(v);
        l.tick(v);
        int lit = 0;
        int red = 0;
        boolean fades = true;
        float most = 0F;
        float least = Float.MAX_VALUE;
        for (int c = 0; c < 7; c++) {
            if (c == 4 || c == 5) {
                continue;
            }
            float[] r = reach(l, c, v);
            most = Math.max(most, r[0]);
            least = Math.min(least, r[0]);
            fades &= r[1] > 3F * r[2];
            lit += l.quads[c * NightLights.FANS] > 0 && l.quads[c * NightLights.FANS + 1] > 0 ? 1 : 0;
            red += l.rear[c] ? 1 : 0;
        }
        boolean brakes = l.rearCover[3] > 1.5F * l.rearCover[0];
        float lastBand = reach(l, 0, v)[2];
        boolean dark = quads(l, 4) == 0 && !l.rear[4] && quads(l, 5) == 0 && !l.rear[5];
        CheckCanvas canvas = new CheckCanvas();
        canvas.reset();
        l.drawFan(canvas, 0);
        l.drawFan(canvas, 1);
        l.drawRear(canvas, 0);
        boolean marks = canvas.marks == canvas.polygons && canvas.onGround == canvas.polygons && canvas.polygons > 0;
        v.lightsOn = false;
        l.tick(v);
        int byDay = 0;
        for (int c = 0; c < 7; c++) {
            byDay += quads(l, c) + (l.rear[c] ? 1 : 0);
        }
        check(F, "seven cars at night in the dry: a patch of light ahead of each fading out by 1,400, a red one behind,"
                + " brighter braking; broken lamps and wrecks nothing; none by day",
                lit == 5 && red == 5 && fades && most <= NightLights.REACH + 1F && least >= NightLights.REACH - 60F
                        && brakes && dark && marks && byDay == 0,
                lit + " of 5 working cars lit ahead, " + red + " red behind; the light reaches " + n(least) + " to "
                        + n(most) + ", its nearest band " + n(l.qCover[0][0]) + " covered, its last "
                        + n(lastBand) + "; braking " + n(l.rearCover[3]) + " against " + n(l.rearCover[0])
                        + "; broken and wasted " + (dark ? "dark" : "LIT") + "; " + canvas.polygons
                        + " polygons drawn for car 0, " + canvas.marks + " marks, " + canvas.onGround
                        + " going with the car; by day "
                        + byDay + " lit");
        ExtrasCheck.waiting(F, "the owner signs off every racer's lights", "the owner races at night among the other"
                + " cars and says whether every racer's lights work");
    }

    /** The middle angle of car {@code c}'s sectors (both fans) lit short of {@code beyond}, and how many. */
    private static float[] shortSectors(NightLights l, int c, float beyond) {
        float sum = 0F;
        int count = 0;
        for (int f = c * NightLights.FANS; f < (c + 1) * NightLights.FANS; f++) {
            for (int k = 0; k < l.sectors[f]; k++) {
                if (l.sectorLit[f][k] < beyond) {
                    sum += l.sectorAngle[f][k];
                    count++;
                }
            }
        }
        return new float[] {count == 0 ? Float.NaN : sum / count, count};
    }

    /** A car 400 ahead of another's lamps: the light stops at it and carries on beside; its near side lit; moved by the next tick. */
    private static void carInBeam() {
        RaceView v = night(2);
        v.z[1] = 50F + 400F + 50F; // its back 400 ahead of the lamps
        NightLights l = new NightLights();
        l.lamps = (car, rear) -> true;
        l.start(v);
        l.tick(v);
        float stopMost = 0F;
        int stopped = 0;
        int beside = 0;
        for (int f = 0; f < NightLights.FANS; f++) {
            for (int k = 0; k < l.sectors[f]; k++) {
                float lit = l.sectorLit[f][k];
                if (lit < NightLights.REACH) {
                    stopped++;
                    stopMost = Math.max(stopMost, lit);
                } else {
                    beside++;
                }
            }
        }
        float[] before = shortSectors(l, 0, NightLights.REACH);
        int near = l.shade(1, 0, 0x404040);
        int far = l.shade(1, 1, 0x404040);
        boolean nearBrighter = (near & 0xff) > (far & 0xff) + 20;
        v.x[1] = 150F; // moved aside, to the right
        v.vx[1] = 150F;
        l.tick(v);
        float[] after = shortSectors(l, 0, NightLights.REACH);
        boolean moved = after[1] > 0F && after[0] < before[0] - 0.1F;
        check(F, "a car in a beam: the light stops at it and carries on beside it, its near side brighter, the shadow"
                + " moved with it by the next tick",
                stopped > 0 && beside > 0 && stopMost < 460F && nearBrighter && moved,
                stopped + " sectors stopped at most " + n(stopMost) + " from the lamps, " + beside + " lit on to "
                        + n(NightLights.REACH) + "; its back " + Integer.toHexString(near) + " against its front "
                        + Integer.toHexString(far) + "; the shadow at " + n(Math.toDegrees(before[0])) + " degrees, "
                        + n(Math.toDegrees(after[0])) + " after it moved 150 to the right");
    }

    /** Whether fan {@code f} of car 0 (its nose along +z) lights the ground at {@code (x, z)}: the sector nearest that way reaches it. */
    private static boolean lights(NightLights l, int f, float x, float z) {
        float wx = x - l.originX[f];
        float wz = z - l.originZ[f];
        float a = (float) Math.atan2(-wx, wz);
        float d = (float) Math.sqrt(wx * wx + wz * wz);
        int best = -1;
        for (int k = 0; k < l.sectors[f]; k++) {
            if (best < 0 || Math.abs(l.sectorAngle[f][k] - a) < Math.abs(l.sectorAngle[f][best] - a)) {
                best = k;
            }
        }
        return best >= 0 && Math.abs(a) <= NightLights.HALF && l.sectorLit[f][best] >= d;
    }

    /** Two headlamps, two beams: each fan starts at its own lamp; a pole before one lamp shadows only that lamp's light. */
    private static void twoBeams() {
        RaceView v = night(1);
        NightLights l = new NightLights();
        l.lamps = (car, rear) -> true;
        l.start(v);
        l.tick(v);
        boolean both = l.quads[0] > 0 && l.quads[1] > 0;
        float apart = Math.abs(l.originX[0] - l.originX[1]);
        // a thin pole 250 ahead of the left lamp, taller than the lamps
        float poleX = l.originX[0];
        float poleZ = l.originZ[0] + 250F;
        v.pieces = 1;
        v.pieceX = new float[] {poleX};
        v.pieceZ = new float[] {poleZ};
        v.pieceRadX = new float[] {5F};
        v.pieceRadZ = new float[] {5F};
        v.pieceRadY = new float[] {100F};
        v.pieceY = new float[] {Craters.GROUND - 100F};
        v.pieceXY = new int[] {90};
        v.pieceZY = new int[] {0};
        l.start(v);
        l.tick(v);
        // a spot on the ground right behind the pole, 450 ahead of the left lamp
        float spotX = poleX;
        float spotZ = l.originZ[0] + 450F;
        boolean leftShadowed = !lights(l, 0, spotX, spotZ);
        boolean rightLights = lights(l, 1, spotX, spotZ);
        check(F, "two headlights: two beams, one from each lamp; a pole before one lamp shadows only its light",
                both && apart > 20F && leftShadowed && rightLights,
                (both ? "two fans" : "NOT two fans") + ", their lamps " + n(apart) + " apart; behind a pole 250 ahead"
                        + " of the left lamp the left lamp's light is " + (leftShadowed ? "shadowed" : "NOT shadowed")
                        + ", the right lamp's " + (rightLights ? "lies there" : "MISSING"));
        ExtrasCheck.waiting(F, "the owner signs off two headlights", "the owner races at night and says whether every"
                + " car is seen with two headlights");
    }

    /** The farthest z of car 0's two fans' corners. */
    private static float farthestZ(NightLights l) {
        float far = -Float.MAX_VALUE;
        for (int f = 0; f < NightLights.FANS; f++) {
            for (int k = 0; k < l.quads[f] * 4; k++) {
                far = Math.max(far, l.qz[f][k]);
            }
        }
        return far;
    }

    /** A wall across a beam: no light beyond it; a low one the light goes over. */
    private static void wallInBeam() {
        RaceView v = night(1);
        v.pieces = 1;
        v.pieceX = new float[] {0F};
        v.pieceZ = new float[] {650F};
        v.pieceRadX = new float[] {900F};
        v.pieceRadZ = new float[] {20F};
        v.pieceRadY = new float[] {100F};
        v.pieceY = new float[] {Craters.GROUND - 100F}; // its top 200 over the ground, over the lamps
        v.pieceXY = new int[] {90};
        v.pieceZY = new int[] {0};
        NightLights l = new NightLights();
        l.lamps = (car, rear) -> true;
        l.start(v);
        l.tick(v);
        float beyond = farthestZ(l);
        v.pieceY[0] = Craters.GROUND + 80F; // its top 20 under the ground: the light goes over
        l.start(v);
        l.tick(v);
        float over = farthestZ(l);
        check(F, "a wall in a beam: no light on the ground beyond it", beyond <= 630.5F && over > 1000F,
                "the light ends at z " + n(beyond) + " before a wall from z 630; over a low one it reaches z " + n(over));
    }

    /** Draws a frame of player {@code player}'s from {@code (0, 100, -2000)} of the gates' glow; the gates drawn. */
    private static int gateFrame(GateGlow glow, RaceView v, int player) {
        DrawQueue queue = new DrawQueue();
        queue.begin(0F, 100F, -2000F, v.tick);
        queue.view(player, 0F, 0F, 16F / 9F);
        queue.owner(0);
        glow.queue(queue, 0);
        queue.sort();
        CheckCanvas canvas = new CheckCanvas();
        canvas.reset();
        DrawQueue.Drawer drawer = (f, item) -> glow.draw(canvas, item);
        queue.before(Integer.MAX_VALUE, false, drawer);
        queue.end(drawer);
        return glow.drawn;
    }

    /** At night the next checkpoint glows more than the others and the glow moves on as each is passed; by day none. */
    private static void nextGateGlows() {
        RaceView v = night(2);
        v.humans = 2;
        v.gates = 3;
        v.gateX = new float[] {0F, 2000F, -2000F};
        v.gateY = new float[] {Craters.GROUND, Craters.GROUND, Craters.GROUND};
        v.gateZ = new float[] {2000F, 5000F, 8000F};
        v.gateAcrossX = new boolean[] {true, true, false};
        v.gateHalf = new float[] {300F, 300F, 300F};
        v.gateTall = new float[] {250F, 250F, 250F};
        GateGlow glow = new GateGlow();
        glow.start(v);
        v.nextGate[0] = 0;
        v.nextGate[1] = 2;
        glow.tick(v);
        int drawn = gateFrame(glow, v, 0);
        int first = glow.brightestGate;
        float bright = glow.brightest;
        gateFrame(glow, v, 1);
        int second = glow.brightestGate;
        v.nextGate[0] = 1; // the first passed
        glow.tick(v);
        gateFrame(glow, v, 0);
        int moved = glow.brightestGate;
        v.lightsOn = false;
        glow.tick(v);
        int byDay = gateFrame(glow, v, 0);
        check(F, "the next checkpoint glows at night, more than the others, and moves on as each is passed; none by"
                + " day", drawn == 3 && first == 0 && bright >= 4F * GateGlow.OTHER && second == 2 && moved == 1
                        && byDay == 0,
                drawn + " gates drawn, the brightest gate " + first + " (covering " + n(bright) + " against "
                        + n(GateGlow.OTHER) + " for the others); player 2's brightest " + second + "; after gate 0 is"
                        + " passed the brightest " + moved + "; by day " + byDay + " drawn");
    }
}
