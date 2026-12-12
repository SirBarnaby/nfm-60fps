package nfm.lit.features.physx;

import nfm.lit.features.CheckCanvas;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.ExtrasCheck;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * Checks of the PhysX extra (physx, "PhysX to try out", "PhysX is only
 * visual") on a made-up race: PhysX loads, a hard hit's panels fall, tumble
 * and come to rest on the ground, a car driven into them shoves them away,
 * a piece comes to rest on a raised floor and slides down a ramp, wrecks,
 * explosions and snow throw pieces, they are drawn, and the race's copy is
 * left as it was. That a recorded race replays with the extra on is
 * {@code cloud/check.sh looks} (test\verify-looks.ps1), which runs every
 * recorded race with every look extra on.
 */
public final class PhysxCheck {

    private static final String F = "physx";
    private static final float GROUND = 250F;

    private PhysxFeature physx;
    private RaceView v;
    private final float[] at = new float[6];

    private PhysxCheck() {
    }

    public static void run() {
        PhysxCheck c = new PhysxCheck();
        c.start(false);
        if (!c.physx.running()) {
            ExtrasCheck.check(F, "PhysX runs in the race", false, "it could not be started: " + PhysxFeature.unavailable());
            return;
        }
        ExtrasCheck.check(F, "PhysX runs in the race", true, "PhysX " + PhysWorld.version() + ", "
                + c.physx.world().pieces + " of the stage's " + c.v.pieces + " pieces in its scene");
        c.hitFallsAndRests();
        c.carShoves();
        c.stagePieces();
        c.wrecksBlastsAndSnow();
        c.restingLiesOn();
        c.shapes();
        c.drawn();
        c.facesTurnedToTheEye();
        c.turnsBetweenTicks();
        c.onlyALook();
        c.physx.raceEnded(c.v);
    }

    /**
     * Two cars on flat ground, car 1 far off, on a stage with a raised
     * floor 100 above the ground about (3000, 0), a ramp rising along z
     * about (-3000, 0) and a wall at (0, 3000).
     */
    private void start(boolean again) {
        if (!again) {
            physx = PhysxFeature.forCheck();
        }
        v = new RaceView();
        v.fit(2);
        v.cars = 2;
        v.humans = 1;
        v.seed = 11L;
        v.groundColor = 0xd6caae;
        for (int c = 0; c < 2; c++) {
            v.x[c] = 0F;
            v.y[c] = 220F;
            v.z[c] = c * 9000F;
            v.grounded[c] = true;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.keyX[c * RaceView.WHEELS + w] = w % 2 == 0 ? -36 : 36;
                v.keyZ[c * RaceView.WHEELS + w] = w < 2 ? 70 : -70;
            }
        }
        v.pieces = 3;
        v.pieceX = new float[] {3000F, -3000F, 0F};
        v.pieceY = new float[] {150F, 190F, 150F};
        v.pieceZ = new float[] {0F, 0F, 3000F};
        v.pieceRadX = new float[] {300F, 200F, 300F};
        v.pieceRadY = new float[] {10F, 60F, 100F};
        v.pieceRadZ = new float[] {300F, 200F, 20F};
        v.pieceXY = new int[] {0, 0, 0};
        v.pieceZY = new int[] {0, 17, 90};
        Weather.raceStarts();
        // PhysX on its own: no store keeps the pieces at rest (restingLiesOn checks the race's)
        nfm.lit.features.CarLooks.keepDebris(null);
        physx.raceStarted(v);
    }

    private void ticks(int count) {
        for (int t = 0; t < count; t++) {
            v.tick++;
            physx.afterTick(v);
            v.hits = 0;
        }
    }

    /** A hard hit knocks panels off; they fly up, turn over, fall and lie still on the ground. */
    private void hitFallsAndRests() {
        v.hits = 1;
        v.hitCar[0] = 0;
        v.hitWheel[0] = 0;
        v.hitForce[0] = 160F;
        ticks(1);
        int thrown = physx.panels;
        float highest = GROUND;
        float turned = 1F;
        for (int t = 0; t < 19 * 2; t++) {
            ticks(1);
            for (int n = 0; physx.pieceAt(n, at) != null; n++) {
                highest = Math.min(highest, at[1]);
                turned = Math.min(turned, at[5]);
            }
        }
        ticks(19 * 10);
        int lying = 0;
        int resting = 0;
        float thickest = 0F;
        for (int n = 0; physx.pieceAt(n, at) != null; n++) {
            thickest = Math.max(thickest, 2F * at[4]);
        }
        Boolean rests;
        for (int n = 0; (rests = physx.pieceAt(n, at)) != null; n++) {
            // on the ground, or on another panel (they fall in a heap): its lowest corner no higher than one is thick
            physx.onFloor(n, GROUND, 1.5F, lies);
            lying += lies[1] >= -1.5F && lies[1] <= thickest + 1.5F ? 1 : 0;
            resting += rests ? 1 : 0;
        }
        ExtrasCheck.check(F, "a hard hit knocks panels off the car", thrown == 3 && physx.count == 3,
                "a hit of 160: " + thrown + " panels, " + physx.count + " loose pieces (one from "
                        + (int) PhysxFeature.HIT_FROM + ", one more for every " + (int) PhysxFeature.HIT_MORE + ")");
        ExtrasCheck.check(F, "the pieces fly, tumble, fall and come to rest on the ground",
                highest < GROUND - 40F && turned < 0.97F && lying == thrown && resting == thrown,
                "highest " + ExtrasCheck.n(GROUND - highest) + " above the ground, turned to |w| "
                        + ExtrasCheck.n(turned) + "; 12 s later " + lying + " of " + thrown + " lie on the ground or on"
                        + " each other, "
                        + resting + " at rest");
    }

    private final float[] lies = new float[2];

    /** True if the {@code n}th loose piece lies on one of its faces on the floor at {@code floor}: three corners or more on it, none under it. */
    private boolean liesOnAFace(int n, float floor) {
        physx.onFloor(n, floor, 1.5F, lies);
        return lies[0] >= 3F && Math.abs(lies[1]) <= 1.5F;
    }

    /** A car driven into the pieces lying there shoves them away. */
    private void carShoves() {
        physx.pieceAt(0, at);
        float fromX = at[0];
        float fromZ = at[2];
        // car 1 comes from 600 behind the piece, along z, 30 units a tick, and drives on past it
        v.x[1] = fromX;
        v.z[1] = fromZ - 600F;
        ticks(1);
        v.vz[1] = 30F;
        for (int t = 0; t < 40; t++) {
            v.z[1] += 30F;
            ticks(1);
        }
        v.vz[1] = 0F;
        ticks(19 * 3);
        physx.pieceAt(0, at);
        float moved = (float) Math.hypot(at[0] - fromX, at[2] - fromZ);
        ExtrasCheck.check(F, "a car driving into a piece shoves it away", moved > 60F && at[1] <= GROUND,
                "a car at 30 a tick drove through a piece lying still: it ended " + ExtrasCheck.n(moved)
                        + " from where it lay, " + ExtrasCheck.n(GROUND - at[1]) + " above the ground");
        v.z[1] = 9000F;
        v.x[1] = 0F;
    }

    /** A piece dropped over the raised floor rests on it; one dropped on the ramp slides or rolls down it; one thrown at the wall stops before it. */
    private void stagePieces() {
        start(true);
        physx.piece(3000F, 60F, 0F, 10F, 6F, 8F, 0F, 0F, 0F, 0x808080, 19 * 60, false);
        physx.piece(-3000F, 100F, 0F, 9F, 8F, 9F, 0F, 0F, 0F, 0x808080, 19 * 60, false);
        physx.piece(0F, 200F, 2700F, 8F, 8F, 8F, 0F, -4F, 20F, 0x808080, 19 * 60, false);
        float rampFirst = Float.NaN;
        for (int t = 0; t < 19 * 14; t++) {
            ticks(1);
            physx.pieceAt(1, at);
            if (Float.isNaN(rampFirst) && t == 19) {
                rampFirst = at[1];
            }
        }
        physx.pieceAt(0, at);
        boolean floorOk = liesOnAFace(0, 150F) && Math.abs(at[0] - 3000F) < 300F;
        int onFloor = (int) lies[0];
        float underFloor = lies[1];
        physx.pieceAt(1, at);
        // the ramp's plane passes through (-3000, 190, 0): y - 190 = z tan 17; the piece was dropped on its middle
        float rampY = at[1];
        float rampZ = at[2];
        physx.pieceAt(2, at);
        float wallZ = at[2];
        ExtrasCheck.check(F, "a piece rests on a raised floor", floorOk,
                "dropped over a floor 100 above the ground: it came to rest with " + onFloor + " of its corners on"
                        + " the floor, its lowest " + ExtrasCheck.n(underFloor) + " above it");
        ExtrasCheck.check(F, "a piece meets a ramp above the ground", rampFirst < GROUND - 30F,
                "dropped on a ramp whose middle is 60 above the ground: a second later its middle was "
                        + ExtrasCheck.n(GROUND - rampFirst) + " above the ground, in the end "
                        + ExtrasCheck.n(GROUND - rampY) + " at z " + ExtrasCheck.n(rampZ));
        ExtrasCheck.check(F, "a wall stops a piece", wallZ < 2980F,
                "thrown at 20 a tick at a wall whose near face is at z 2980: it lies at z " + ExtrasCheck.n(wallZ));
    }

    /**
     * Every piece that lands stays (powerups, "Every piece that lands stays,
     * and stays cheap"; the owner, 2026-12-10: "I want all particles to stay,
     * everywhere"): while the race keeps its pieces, a PhysX piece at rest
     * leaves PhysX and lies on where it rested, on the flat ground, on a
     * raised floor and on a ramp, rather than fading away.
     */
    private void restingLiesOn() {
        start(true);
        int weather = Weather.kind();
        Weather.set(Weather.DRY); // the flat ground bare: no snow's bed over it, as a check before may have left
        nfm.lit.features.Craters.SEEN.clear();
        nfm.lit.features.Strewn.raceStarts(v);
        float[][] at = {{0F, 180F, 600F, 250F}, {3000F, 100F, 0F, 150F},
            {-3000F, 120F, 50F, 190F + 50F * (float) Math.tan(Math.toRadians(17D))}};
        for (float[] a : at) {
            physx.piece(a[0], a[1], a[2], 12F, 4F, 9F, 0F, 0F, 0F, 0x808080, PhysxFeature.LIES, false);
        }
        ticks(19 * 8);
        nfm.lit.features.Strewn kept = nfm.lit.features.Strewn.RACE;
        StringBuilder where = new StringBuilder();
        boolean onFloors = kept.count() == at.length;
        float[] q = new float[3];
        for (int i = 0; i < kept.count(); i++) {
            kept.position(i, q);
            // the one nearest each place it was dropped: its floor
            float[] a = at[0];
            for (float[] b : at) {
                if (Math.abs(q[0] - b[0]) < Math.abs(q[0] - a[0])) {
                    a = b;
                }
            }
            float off = q[1] - (a == at[2] ? 190F + (q[2]) * (float) Math.tan(Math.toRadians(17D)) : a[3]);
            onFloors &= Math.abs(off) < 2F;
            where.append(where.length() == 0 ? "" : ", ").append(ExtrasCheck.n(off));
        }
        nfm.lit.features.Strewn.raceEnds();
        Weather.set(weather);
        ExtrasCheck.check(F, "a piece at rest lies on with the race's others", physx.count == 0
                && physx.handed == at.length && onFloors, physx.handed + " of " + at.length
                + " pieces at rest handed over, " + physx.count + " left in PhysX; " + kept.count()
                + " lie, each this far off its floor (the ground, a raised floor, a ramp): " + where);
    }

    /** A car wasted throws chunks, an explosion throws chunks, a lump of snow broken out of the bed becomes a block; old pieces make way. */
    private void wrecksBlastsAndSnow() {
        start(true);
        v.wasted[0] = true;
        ticks(1);
        int wreck = physx.chunks;
        Weather.blast(500F, 250F, 500F, 1F);
        ticks(1);
        int blast = physx.chunks - wreck;
        Weather.lump(200F, 240F, 200F, 3F, -6F, 2F, 14F);
        Weather.lump(220F, 240F, 200F, 3F, -6F, 2F, 10F);
        ticks(1);
        int snow = physx.snowLumps;
        int had = physx.count;
        ticks(PhysxFeature.SNOW_LIES + 2);
        int afterSnow = physx.count;
        ticks(PhysxFeature.LIES - PhysxFeature.SNOW_LIES + 2);
        ExtrasCheck.check(F, "wrecks, explosions and broken snow throw pieces",
                wreck == PhysxFeature.WRECK_CHUNKS && blast == PhysxFeature.BLAST_CHUNKS && snow == 2,
                "a car wasted: " + wreck + " chunks; an explosion: " + blast + "; two lumps of snow: " + snow
                        + " blocks");
        ExtrasCheck.check(F, "pieces go after a while", had == wreck + blast + 2 && afterSnow == had - 2
                && physx.count == 0,
                had + " pieces; after " + PhysxFeature.SNOW_LIES / 19 + " s the snow is gone (" + afterSnow
                        + " left), after " + PhysxFeature.LIES / 19 + " s all (" + physx.count + " left)");
        // more than there is room for: the oldest make way, never more than the scene holds
        start(true);
        for (int n = 0; n < PhysWorld.BODIES + 40; n++) {
            physx.piece(n * 30F, 200F, -2000F, 6F, 4F, 6F, 0F, 0F, 0F, 0x808080, 19 * 60, false);
        }
        ticks(3);
        ExtrasCheck.check(F, "never more pieces than the scene holds", physx.count == PhysWorld.BODIES,
                (PhysWorld.BODIES + 40) + " thrown: " + physx.count + " loose (room for " + PhysWorld.BODIES + ")");
    }

    /**
     * The pieces are wedges, shards and plates, never boxes, and each comes to rest on one of its own faces on
     * the ground (physx, "Pieces and particles come in different shapes"; the owner, 2026-12-12: "all physics
     * particles right now seem to be squares"): a car wrecked, an explosion and a hard hit throw them.
     */
    private void shapes() {
        start(true);
        v.wasted[0] = true;
        ticks(1);
        // the wreck driven off, so its chunks fall clear of it
        v.z[0] = -9000F;
        Weather.blast(0F, 250F, -2500F, 1F);
        v.hits = 1;
        v.hitCar[0] = 1;
        v.hitWheel[0] = 0;
        v.hitForce[0] = 110F;
        v.z[1] = 2500F;
        ticks(1);
        v.hits = 0;
        v.z[1] = 9000F;
        ticks(19 * 14);
        java.util.Map<PieceShape, Integer> kinds = new java.util.TreeMap<>(
                java.util.Comparator.comparingInt((PieceShape k) -> k.index));
        int pieces = 0;
        int onAFace = 0;
        StringBuilder off = new StringBuilder();
        for (int n = 0; physx.pieceAt(n, at) != null; n++) {
            PieceShape kind = physx.shapeAt(n);
            kinds.merge(kind, 1, Integer::sum);
            pieces++;
            if (liesOnAFace(n, GROUND)) {
                onAFace++;
            } else {
                off.append(off.isEmpty() ? "; not: " : ", ").append(kind).append(' ').append((int) lies[0])
                        .append(" corners on the ground, its lowest ").append(ExtrasCheck.n(lies[1])).append(" above");
            }
        }
        ExtrasCheck.check(F, "the pieces are wedges, shards and plates, each at rest on a face of its own",
                pieces >= 20 && !kinds.containsKey(PieceShape.BOX) && kinds.size() == 3 && onAFace == pieces,
                "a wreck, an explosion and a hard hit threw " + pieces + " pieces: " + kinds + "; " + onAFace
                        + " lie on a face, three corners or more on the ground, none under it" + off
                        + (PhysWorld.notMade() == null ? "" : "; PhysX could not make " + PhysWorld.notMade()));
    }

    /** A piece ahead of the eye is drawn by the faces of its shape turned to the eye; far off it is left out. */
    private void drawn() {
        start(true);
        physx.piece(0F, 200F, 600F, 12F, 6F, 9F, 0F, 0F, 0F, 0xc02020, 19 * 60, false);
        ticks(19 * 4);
        CheckCanvas canvas = new CheckCanvas();
        int near = frame(canvas, 0F, 150F, 0F);
        int nearFaces = physx.drawnFaces;
        int far = frame(canvas, 0F, 150F, -PhysxFeature.SEEN - 500F);
        PieceShape kind = physx.shapeAt(0);
        ExtrasCheck.check(F, "a piece is drawn by its faces", near >= 1 && near <= 3 && nearFaces == near && far == 0,
                "one piece 600 ahead, a " + kind + ": " + near + " of its " + kind.faces.length + " faces drawn (those"
                        + " turned to the eye); from " + (int) (PhysxFeature.SEEN + 1100F) + " away: " + far);
    }

    /**
     * The faces drawn are those turned to the eye, judged by each face's own corners: a wedge, a shard and a
     * plate lying still, each seen from pairs of eyes on opposite sides of it (each looking along a way that is
     * in the piece's own frame never along a face), show every face once over the pair, none turned away from
     * its eye ("PhysX debris flipping each tick": four faces were judged by another face's side, the seam
     * probe, 2026-12-04).
     */
    private void facesTurnedToTheEye() {
        start(true);
        // the first chunk thrown in a race is a wedge, the next a shard, a thin one a plate
        float[][] sizes = {{12F, 6F, 9F}, {12F, 6F, 9F}, {12F, 2F, 9F}};
        float[][] ways = {{1F, 0.6F, 0.3F}, {-0.4F, 1F, 0.7F}, {0.5F, -0.3F, 1F}, {0.8F, 0.9F, -0.6F}};
        float[] way = new float[3];
        CheckCanvas canvas = new CheckCanvas();
        canvas.keeping = true;
        int whole = 0;
        int pairs = 0;
        int away = 0;
        StringBuilder drawn = new StringBuilder();
        // far apart, so each is the only one drawn from its own eyes
        for (int p = 0; p < sizes.length; p++) {
            physx.piece(p * 20000F, 200F, 600F, sizes[p][0], sizes[p][1], sizes[p][2], 0F, 0F, 0F, 0xc02020, 19 * 60,
                    false);
        }
        ticks(19 * 4);
        for (int p = 0; p < sizes.length; p++) {
            physx.pieceAt(p, at);
            PieceShape kind = physx.shapeAt(p);
            drawn.append(drawn.isEmpty() ? "" : "; ").append(kind).append(' ');
            for (float[] w : ways) {
                physx.turned(p, w[0], w[1], w[2], way);
                int faces = 0;
                for (int side = -1; side <= 1; side += 2) {
                    float ex = at[0] + side * way[0] * 1500F;
                    float ey = at[1] + side * way[1] * 1500F;
                    float ez = at[2] + side * way[2] * 1500F;
                    frame(canvas, ex, ey, ez);
                    for (float[] c : canvas.kept) {
                        // the face's side by its winding (each face is wound to point out of the piece)
                        float ax = c[3] - c[0];
                        float ay = c[4] - c[1];
                        float az = c[5] - c[2];
                        float bx = c[6] - c[0];
                        float by = c[7] - c[1];
                        float bz = c[8] - c[2];
                        float nx = ay * bz - az * by;
                        float ny = az * bx - ax * bz;
                        float nz = ax * by - ay * bx;
                        if (nx * (ex - c[0]) + ny * (ey - c[1]) + nz * (ez - c[2]) <= 0F) {
                            away++;
                        }
                    }
                    faces += canvas.kept.size();
                    drawn.append(side < 0 ? (w == ways[0] ? "" : ", ") : "+").append(canvas.kept.size());
                }
                whole += faces == kind.faces.length ? 1 : 0;
                pairs++;
            }
            drawn.append(" of ").append(kind.faces.length);
        }
        ExtrasCheck.check(F, "a piece shows the faces turned to the eye, and only those", away == 0 && whole == pairs,
                "pieces lying still, each seen from " + ways.length + " pairs of eyes on opposite sides: " + drawn
                        + " faces drawn; " + whole + " of " + pairs + " pairs drew every face once, " + away
                        + " faces drawn turned away from their eye");
    }

    /**
     * Between the ticks a tumbling piece moves on and turns on about its middle: every face it shows is handed
     * over turning, and the move and turn it is given take each of its corners to where the piece lies at the
     * drawn tick's other end, in frames drawn from the last real tick and drawn on towards the tick ahead
     * (run-ahead), through its flight and the bounces that change how it turns. Its corners' paths then run on
     * through each tick's end, where straight across from one tick's pose to the next they bent by about the
     * piece's turn in a tick, and a piece turning fast shrank halfway through one ("PhysX debris ... kinks",
     * the seam probe, 2026-12-04).
     */
    private void turnsBetweenTicks() {
        start(true);
        physx.piece(0F, 150F, 600F, 12F, 6F, 9F, 2F, -6F, 1F, 0xc02020, 19 * 60, false);
        CheckCanvas canvas = new CheckCanvas();
        canvas.keeping = true;
        float[] there = new float[3];
        float[] goes = new float[3];
        float[] last = null;
        float[][] lastCorners = new float[PieceShape.MOST_CORNERS][3];
        float[][] lastBefore = new float[PieceShape.MOST_CORNERS][3];
        java.util.List<Float> round = new java.util.ArrayList<>();
        java.util.List<Float> straight = new java.util.ArrayList<>();
        float worst = 0F;
        float fastest = 0F;
        int faces = 0;
        int turning = 0;
        int bounced = 0;
        for (int tick = 0; tick < 40; tick++) {
            ticks(1);
            float[] turn = null;
            for (int run = 0; run < 2; run++) {
                boolean ahead = run == 1;
                faces += frame(canvas, 0F, 50F, 0F, ahead);
                turning += canvas.turning;
                for (int p = 0; p < canvas.kept.size(); p++) {
                    float[] t = canvas.keptTurn.get(p);
                    if (t == null) {
                        continue;
                    }
                    turn = ahead ? turn : t;
                    float[] c = canvas.kept.get(p);
                    for (int k = 0; k < c.length; k += 3) {
                        // a tick on from where it is given with run-ahead, else a tick back
                        movedAndTurned(c[k], c[k + 1], c[k + 2], t, ahead ? 1F : -1F, goes);
                        worst = Math.max(worst, nearestCorner(goes, !ahead, there));
                    }
                }
            }
            if (turn == null) {
                last = null;
                continue;
            }
            float angle = (float) Math.sqrt(turn[6] * turn[6] + turn[7] * turn[7] + turn[8] * turn[8]);
            fastest = Math.max(fastest, angle);
            // while it tumbles: turning at least 3 degrees a tick in both ticks
            boolean tumbling = last != null && angle > 0.05F
                    && last[6] * last[6] + last[7] * last[7] + last[8] * last[8] > 0.05F * 0.05F;
            for (int k = 0; k < physx.shapeAt(0).corners(); k++) {
                float[] now = new float[3];
                float[] before = new float[3];
                corner(k, false, now);
                corner(k, true, before);
                if (tumbling && before[0] == lastCorners[k][0] && before[1] == lastCorners[k][1]
                        && before[2] == lastCorners[k][2]) {
                    // how each corner's path about the middle bends where the tick before hands over to this one:
                    // going round (as drawn), and straight across from pose to pose (the middle's own path, the
                    // same either way, bends with gravity as everything moving does)
                    float[] r = minus(before, last);
                    round.add(bend(spun(last, r), spun(turn, r)));
                    float[] lastFrom = minus(lastBefore[k], minus(last, new float[] {last[3], last[4], last[5]}));
                    straight.add(bend(minus(r, lastFrom), minus(minus(now, turn), r)));
                }
                lastCorners[k] = now;
                lastBefore[k] = before;
            }
            if (last != null) {
                float lastAngle = (float) Math.sqrt(last[6] * last[6] + last[7] * last[7] + last[8] * last[8]);
                float same = (last[6] * turn[6] + last[7] * turn[7] + last[8] * turn[8])
                        / Math.max(1.0E-9F, lastAngle * angle);
                bounced += angle > 0.02F && same < 0.98F ? 1 : 0;
            }
            last = turn;
        }
        float roundBend = median(round);
        float straightBend = median(straight);
        ExtrasCheck.check(F, "a tumbling piece turns on between the ticks, its corners going round",
                faces > 0 && turning == faces && bounced > 0 && worst < 0.05F && straightBend > 5F
                        && roundBend < straightBend / 2F,
                "a piece thrown up and bouncing for 40 ticks (up to " + Math.round(Math.toDegrees(fastest))
                        + " degrees a tick, " + bounced + " ticks turning another way than the tick before): "
                        + turning + " of the " + faces + " faces drawn, with and without run-ahead, handed over "
                        + "turning; moved and turned by a tick, their corners end at most "
                        + String.format("%.4f", worst) + " from the piece's own at the tick's other end; about its "
                        + "middle, the corners' paths bend at a tick by " + String.format("%.1f", roundBend)
                        + " degrees (median of " + round.size() + "), straight across from pose to pose "
                        + String.format("%.1f", straightBend));
    }

    /** Corner {@code k} of the check's piece (half sizes 12, 6, 9) as it lies now, or a tick ago if {@code before}, into {@code out}. */
    private void corner(int k, boolean before, float[] out) {
        PieceShape kind = physx.shapeAt(0);
        physx.placed(0, before, kind.x[k] * 12F, kind.y[k] * 6F, kind.z[k] * 9F, out);
    }

    /** How a point {@code r} from the middle of a piece handed over turning with {@code t} goes round it: w x r. */
    private static float[] spun(float[] t, float[] r) {
        return new float[] {t[7] * r[2] - t[8] * r[1], t[8] * r[0] - t[6] * r[2], t[6] * r[1] - t[7] * r[0]};
    }

    /** {@code a} less {@code b}, of their first three values. */
    private static float[] minus(float[] a, float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    /** The angle between two ways, in degrees. */
    private static float bend(float[] a, float[] b) {
        double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        double la = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        double lb = Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
        return la * lb == 0D ? 0F : (float) Math.toDegrees(Math.acos(Math.max(-1D, Math.min(1D, dot / (la * lb)))));
    }

    private static float median(java.util.List<Float> values) {
        if (values.isEmpty()) {
            return 0F;
        }
        java.util.List<Float> sorted = new java.util.ArrayList<>(values);
        java.util.Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    /** How far {@code at} is from the nearest corner of the check's piece as it lies now, or a tick ago if {@code before}. */
    private float nearestCorner(float[] at, boolean before, float[] corner) {
        float nearest = Float.MAX_VALUE;
        for (int k = 0; k < physx.shapeAt(0).corners(); k++) {
            corner(k, before, corner);
            float dx = at[0] - corner[0];
            float dy = at[1] - corner[1];
            float dz = at[2] - corner[2];
            nearest = Math.min(nearest, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return nearest;
    }

    /**
     * Corner {@code (x, y, z)} of a polygon handed over turning with {@code t} (middle, move a tick, turn a tick),
     * moved and turned by {@code share} of a tick, into {@code out}: Rodrigues' turn about the middle.
     */
    private static void movedAndTurned(float x, float y, float z, float[] t, float share, float[] out) {
        double rx = x - t[0];
        double ry = y - t[1];
        double rz = z - t[2];
        double wx = t[6] * share;
        double wy = t[7] * share;
        double wz = t[8] * share;
        double a = Math.sqrt(wx * wx + wy * wy + wz * wz);
        double kx = a == 0D ? 0D : wx / a;
        double ky = a == 0D ? 0D : wy / a;
        double kz = a == 0D ? 0D : wz / a;
        double cos = Math.cos(a);
        double sin = Math.sin(a);
        double along = (kx * rx + ky * ry + kz * rz) * (1D - cos);
        out[0] = (float) (t[0] + t[3] * share + rx * cos + (ky * rz - kz * ry) * sin + kx * along);
        out[1] = (float) (t[1] + t[4] * share + ry * cos + (kz * rx - kx * rz) * sin + ky * along);
        out[2] = (float) (t[2] + t[5] * share + rz * cos + (kx * ry - ky * rx) * sin + kz * along);
    }

    private int frame(CheckCanvas canvas, float x, float y, float z) {
        return frame(canvas, x, y, z, false);
    }

    private int frame(CheckCanvas canvas, float x, float y, float z, boolean ahead) {
        DrawQueue queue = new DrawQueue();
        queue.begin(x, y, z, v.tick);
        queue.ahead(ahead);
        queue.view(0, 0F, 0F, 16F / 9F);
        queue.owner(0);
        physx.queue(queue);
        queue.sort();
        canvas.reset();
        DrawQueue.Drawer drawer = (f, item) -> physx.draw(canvas, item);
        queue.before(Integer.MAX_VALUE, false, drawer);
        for (int c = 0; c < v.cars; c++) {
            queue.after(c, drawer);
        }
        queue.end(drawer);
        return canvas.polygons;
    }

    /** With pieces flying about and cars among them, the race's copy is as it was: the extra only reads it. */
    private void onlyALook() {
        start(true);
        v.hits = 1;
        v.hitCar[0] = 0;
        v.hitForce[0] = 300F;
        v.wasted[1] = true;
        float[] x = v.x.clone();
        float[] y = v.y.clone();
        float[] z = v.z.clone();
        float[] vx = v.vx.clone();
        float[] vz = v.vz.clone();
        int[] xz = v.xz.clone();
        float[] damage = v.damage.clone();
        for (int t = 0; t < 60; t++) {
            v.tick++;
            physx.afterTick(v);
        }
        boolean same = java.util.Arrays.equals(x, v.x) && java.util.Arrays.equals(y, v.y)
                && java.util.Arrays.equals(z, v.z) && java.util.Arrays.equals(vx, v.vx)
                && java.util.Arrays.equals(vz, v.vz) && java.util.Arrays.equals(xz, v.xz)
                && java.util.Arrays.equals(damage, v.damage) && v.hits == 1 && v.hitForce[0] == 300F;
        ExtrasCheck.check(F, "only a look: the race's copy is left as it was", same && physx.count > 0,
                physx.count + " pieces about two cars for 60 ticks: the cars' places, speeds, turns and damage "
                        + (same ? "unchanged" : "CHANGED"));
    }
}
