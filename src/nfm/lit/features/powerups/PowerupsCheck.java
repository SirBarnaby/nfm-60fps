package nfm.lit.features.powerups;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

import nfm.lit.features.CarShape;
import nfm.lit.features.CheckCanvas;
import nfm.lit.features.CheckRace;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Explosions;
import nfm.lit.features.ExtrasCheck;
import nfm.lit.features.Features;
import nfm.lit.features.GameHooks;
import nfm.lit.features.RaceInts;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * The powerups' checks ({@link nfm.lit.features.ExtrasCheck}): the race
 * half played on a made-up straight with checkpoints, through a
 * {@link CheckRace} of plain arrays, and the look half drawn into a canvas
 * that counts. Each requirement's situation: the rows of boxes and how rare
 * they are, a pickup, nitrous's burst, two nitrous at once, the grip nitrous
 * leaves, dynamite thrown two seconds after the pickup, its aim and its
 * blast denting the ground, the bomb dropped behind and driven onto, an
 * explosion's look and its smoke; and the state saved and restored plays on
 * the same.
 */
public final class PowerupsCheck {

    private static final String F = "powerups";

    private PowerupsCheck() {
    }

    public static void run() {
        boxes();
        rare();
        pickup();
        nitrous();
        noseHeld();
        twoNitrous();
        fourSounds();
        recorded();
        slippery();
        dynamite();
        aim();
        bomb();
        ownBomb();
        computerDrops();
        everyKind();
        explosion();
        smoke();
        swirlingSmoke();
        wall();
        craters();
        seenThroughTheMouth();
        chunkyCraters();
        smoulders();
        nightFlash();
        splashCrater();
        StrewnCheck.run();
        ExtrasCheck.waiting(F, "the owner signs off the debris of the ground that stays", "the owner blows up sticks on"
                + " a road, on grass, on dirt and in snow, drives through what they threw, and says whether it reads as"
                + " that ground thrown everywhere and lying for the rest of the race");
        ExtrasCheck.waiting(F, "the owner keeps or drops each of the four further enhancements", "the owner sees"
                + " craters smoulder, an explosion light the night, a car splash a crater and the next checkpoint"
                + " glow, and says which to keep");
        ExtrasCheck.waiting(F, "the owner signs off the explosion smoke", "the owner blows up a stick and says whether"
                + " the smoke is many small puffs that rise, curl and roll, like a PhysX smoke demo");
        ExtrasCheck.waiting(F, "the owner signs off the craters", "the owner blows up sticks, two in the same place,"
                + " and says whether the holes are chunky as in Red Faction and compound");
        ExtrasCheck.waiting(F, "the owner signs off the wide craters", "the owner blows up a few sticks and drives"
                + " through the craters, and says whether they are wide, shallow, chunky holes, each its own shape");
        ExtrasCheck.waiting(F, "the owner signs off how a crater is seen", "the owner looks closely at craters on the"
                + " road and on open ground, from the chase camera and the helmet, and says whether any inside shows"
                + " through the ground");
        rewind();
    }

    /** A row of three boxes over the road at one checkpoint in four. */
    private static void boxes() {
        CheckRace t = new CheckRace(2, 8);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 1L);
        boolean over = true;
        for (int b = 0; b < r.boxes; b++) {
            over &= r.boxY[b] == 250F - PowerupRace.HOVER;
        }
        boolean apart = r.boxes == 6 && Math.abs(r.boxZ[3] - r.boxZ[0]) == 4 * 1500F;
        check(F, "rows of three boxes over the road, spread round the lap", apart && over,
                r.boxes + " boxes at 8 checkpoints, the rows " + n(Math.abs(r.boxZ[3] - r.boxZ[0])) + " apart");
    }

    /**
     * About a quarter as many powerups are picked up as in the first build
     * (a row at each checkpoint, every second one with more than 16): a car
     * drives every checkpoint of laps of several lengths, long enough apart
     * for every box to be back.
     */
    private static void rare() {
        int[] laps = {4, 6, 8, 12, 16, 22, 33};
        int now = 0;
        int first = 0;
        StringBuilder each = new StringBuilder();
        for (int gates : laps) {
            CheckRace t = new CheckRace(1, gates);
            PowerupRace r = new PowerupRace();
            r.setUp(t, 7L + gates);
            int got = 0;
            for (int lap = 0; lap < 3; lap++) {
                for (int p = 0; p < t.points(); p++) {
                    if (t.pointKind(p) <= 0) {
                        continue;
                    }
                    t.x[0] = t.pointX(p);
                    t.z[0] = t.pointZ(p);
                    r.tick(t);
                    if (r.held[0] != PowerupRace.NONE) {
                        got++;
                        r.held[0] = PowerupRace.NONE;
                    }
                    t.x[0] = -5000F;
                    for (int k = 0; k <= PowerupRace.RESPAWN; k++) {
                        r.tick(t);
                    }
                }
            }
            now += got;
            first += 3 * PowerupRace.firstBuildRows(gates);
            each.append(each.length() == 0 ? "" : ", ").append(got).append(" of ")
                    .append(3 * PowerupRace.firstBuildRows(gates));
        }
        float share = now / (float) first;
        check(F, "about a quarter as many powerups as in the first build", share > 0.2F && share < 0.32F,
                n(share) + " of the first build's pickups over three laps of 4 to 33 checkpoints (" + each + ")");
    }

    /** Driving through a box: the car holds a powerup, the box is gone four seconds, a pickup event. */
    private static void pickup() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 2L);
        t.x[0] = r.boxX[1];
        t.z[0] = r.boxZ[1];
        r.tick(t);
        boolean held = r.held[0] != PowerupRace.NONE;
        int kind = r.eventKind[0];
        check(F, "driving through a box gives a powerup and a pickup sound's event",
                held && kind == PowerupRace.PICKUP && r.boxWait[1] == PowerupRace.RESPAWN,
                "holds " + r.held[0] + ", event " + kind + ", box back in " + r.boxWait[1] + " ticks");
    }

    /** Nitrous on a press: more boost for two seconds, fading to none a second later. */
    private static void nitrous() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 3L);
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        r.tick(t);
        float start = r.boost(0);
        t.key[0] = false;
        int ticks = 0;
        while (r.boost(0) > 0F && ticks < 200) {
            r.tick(t);
            ticks++;
        }
        check(F, "nitrous gives a burst of speed for about three seconds", start == PowerupRace.NITROUS_BOOST
                && ticks == PowerupRace.NITROUS_FULL + PowerupRace.NITROUS_FADE,
                "boost " + n(start) + ", for " + ticks + " more ticks");
    }

    /**
     * On nitrous the nose is held within 50 degrees of the car's path (the
     * owner, 2026-12-02: the camera turned round as if the car reversed):
     * a flight that started on nitrous no longer spins the car round, even
     * after the nitrous is gone, and a car steering on it on the ground
     * turns no further; without nitrous, turning back toward the path and
     * going backwards are as before.
     */
    private static void noseHeld() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 3L);
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        r.tick(t);
        t.key[0] = false;
        t.air[0] = true;
        int nose = 10;
        for (int k = 0; k < 120; k++) { // two seconds on nitrous, then four more in the air without it
            nose += r.heldTurn(0, 2, nose, 0, 220F, true);
            r.tick(t);
        }
        int flown = nose;
        boolean burnt = r.nitrous[0] == 0;
        int back = r.heldTurn(0, -2, nose, 0, 220F, true);
        t.air[0] = false;
        r.tick(t); // landed: the flight is over
        int landed = r.heldTurn(0, 2, nose, 0, 220F, true);
        int free = 10;
        for (int k = 0; k < 120; k++) {
            free += r.heldTurn(1, 2, free, 0, 220F, true);
        }
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        r.tick(t);
        int ground = r.heldTurn(0, 7, 48, 0, 220F, false);
        int reversing = r.heldTurn(0, 7, 170, 0, -120F, false);
        int slow = r.heldTurn(0, 7, 120, 0, 20F, false);
        check(F, "on nitrous the nose stays within 50 degrees of the car's path, in a flight and on the ground",
                flown == PowerupRace.NOSE_LIMIT && burnt && back == -2 && landed == 2 && free == 250 && ground == 0
                        && reversing == 7 && slow == 7,
                "flight ends " + flown + " degrees off (nitrous gone: " + burnt + "), turning back " + back
                        + ", after landing " + landed + ", without nitrous " + free + "; on the ground " + ground
                        + ", reversing " + reversing + ", at walking pace " + slow);
    }

    /**
     * A nitrous fired while the last still burns: the flame is red and a
     * bit bigger for as long as the two overlap, and blue again when only
     * one burns.
     */
    private static void twoNitrous() {
        PowerupsFeature f = PowerupsFeature.FEATURE;
        PowerupRace r = f.race;
        CheckRace t = new CheckRace(2, 4);
        r.setUp(t, 8L);
        RaceView v = view(t);
        f.raceStarted(v);
        CheckCanvas canvas = new CheckCanvas();
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        tick(f, t, v);
        t.key[0] = false;
        for (int k = 0; k < 12; k++) {
            tick(f, t, v);
        }
        canvas.frame(f, 0F, 100F, -4000F, v.tick);
        int blueAlone = canvas.drawn(0x3866FF);
        int redAlone = canvas.drawn(0xFF3A22);
        int left = r.nitrous[0];
        // the second, picked up meanwhile, fired while the first still burns
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        tick(f, t, v);
        t.key[0] = false;
        canvas.frame(f, 0F, 100F, -4000F, v.tick);
        int red = canvas.drawn(0xFF3A22);
        int blue = canvas.drawn(0x3866FF);
        float redWide = canvas.span(0xFF3A22);
        // the same frame as one nitrous would show it (the flame flickers from tick to tick)
        f.burning[0] = 1;
        canvas.frame(f, 0F, 100F, -4000F, v.tick);
        float blueWide = canvas.span(0x3866FF);
        f.burning[0] = 2;
        float boost = r.boost(0);
        int overlap = 1;
        while (r.doubled[0] > 0 && overlap < 200) {
            tick(f, t, v);
            overlap++;
        }
        canvas.frame(f, 0F, 100F, -4000F, v.tick);
        int blueAfter = canvas.drawn(0x3866FF);
        int redAfter = canvas.drawn(0xFF3A22);
        boolean ok = blueAlone > 0 && redAlone == 0 && red > 0 && blue == 0 && redWide > blueWide * 1.1F
                && redWide < blueWide * 1.6F && overlap == left && blueAfter > 0 && redAfter == 0 && r.nitrous[0] > 0
                && boost == PowerupRace.NITROUS_BOOST;
        check(F, "two nitrous at once burn red and a bit bigger, blue again when one is left", ok,
                "one: " + blueAlone + " blue polygons; two: " + red + " red, " + n(redWide) + " long where one is "
                        + n(blueWide) + ", for " + overlap + " ticks (the first had " + left + " left), boost " + n(boost)
                        + "; then " + blueAfter + " blue, " + redAfter + " red");
    }

    /**
     * Nitrous burning has four sounds: on the ground, in the air, two at
     * once on the ground and two at once in the air. Each is a different
     * mix, and the two in the air are more like the afterburner's recording
     * than their ground ones: how alike is how well their spectra (20 bands
     * from 80 Hz to 5 kHz, in decibels) follow the afterburner's.
     */
    private static void fourSounds() {
        PowerupsFeature f = PowerupsFeature.FEATURE;
        PowerupRace r = f.race;
        CheckRace t = new CheckRace(2, 4);
        r.setUp(t, 16L);
        RaceView v = view(t);
        f.raceStarted(v);
        int[] kinds = new int[4];
        for (int k = 0; k < 4; k++) {
            r.nitrous[0] = 30;
            r.doubled[0] = k >= 2 ? 10 : 0;
            v.grounded[0] = k % 2 == 0;
            f.afterTick(v);
            kinds[k] = f.nitrousSound(v, 0);
        }
        r.nitrous[0] = 0;
        f.afterTick(v);
        int none = f.nitrousSound(v, 0);
        nfm.lit.features.sounds.Recordings.Clip burner = nfm.lit.features.sounds.Recordings.clip("afterburner");
        boolean made = burner != null;
        float[][] bands = new float[5][];
        for (int kind = 1; kind <= 4 && made; kind++) {
            short[] loop = PowerupSounds.nitroLoop(kind);
            made = loop != null && loop.length > 1000;
            bands[kind] = made ? bands(loop, burner.rate()) : null;
        }
        float[] like = new float[5];
        float apart = Float.MAX_VALUE;
        if (made) {
            float[] real = bands(burner.pcm(), burner.rate());
            for (int kind = 1; kind <= 4; kind++) {
                like[kind] = follows(bands[kind], real);
                for (int other = kind + 1; other <= 4; other++) {
                    apart = Math.min(apart, apart(bands[kind], bands[other]));
                }
            }
        }
        boolean ok = made && kinds[0] == 1 && kinds[1] == 2 && kinds[2] == 3 && kinds[3] == 4 && none == 0
                && apart > 1F && like[2] > like[1] + 0.05F && like[4] > like[3] + 0.05F;
        check(F, "nitrous has four sounds, the two in the air more like an afterburner", ok,
                "ground, air, two on the ground, two in the air play sounds " + kinds[0] + ", " + kinds[1] + ", "
                        + kinds[2] + ", " + kinds[3] + "; like the afterburner (1 the same): " + n(like[1]) + ", "
                        + n(like[2]) + ", " + n(like[3]) + ", " + n(like[4]) + "; the two most alike are " + n(apart)
                        + " dB apart a band");
    }

    /** Every sound of the powerups is a recording: none is missing, so none falls back on synthesis. */
    private static void recorded() {
        StringBuilder missing = new StringBuilder();
        StringBuilder found = new StringBuilder();
        for (String name : PowerupSounds.RECORDINGS) {
            nfm.lit.features.sounds.Recordings.Clip c = nfm.lit.features.sounds.Recordings.clip(name);
            if (c == null || c.pcm().length < c.rate() / 10) {
                missing.append(missing.isEmpty() ? "" : ", ").append(name);
            } else {
                found.append(found.isEmpty() ? "" : ", ").append(name).append(' ')
                        .append(n(c.pcm().length / (float) c.rate())).append(" s");
            }
        }
        check(F, "every powerup sound is a recording", missing.isEmpty(),
                missing.isEmpty() ? found.toString() : "missing: " + missing);
    }

    /** A sound's level in 20 bands from 80 Hz to 5 kHz, decibels, over its first three seconds. */
    private static float[] bands(short[] pcm, int rate) {
        int n = Math.min(pcm.length, rate * 3);
        float[] out = new float[20];
        for (int b = 0; b < out.length; b++) {
            double sum = 0D;
            // three tones across the band (Goertzel), so a band is not one lucky frequency
            for (int k = 0; k < 3; k++) {
                double hz = 80D * Math.pow(5000D / 80D, (b + k / 3D) / out.length);
                double w = 2D * Math.PI * hz / rate;
                double coeff = 2D * Math.cos(w);
                int window = 2048;
                for (int at = 0; at + window <= n; at += window) {
                    double s1 = 0D;
                    double s2 = 0D;
                    for (int i = 0; i < window; i++) {
                        double s0 = pcm[at + i] / 32768D + coeff * s1 - s2;
                        s2 = s1;
                        s1 = s0;
                    }
                    sum += s1 * s1 + s2 * s2 - coeff * s1 * s2;
                }
            }
            out[b] = (float) (10D * Math.log10(sum + 1e-12D));
        }
        return out;
    }

    /** How well band levels {@code a} follow {@code b}: their correlation, 1 for the same shape. */
    private static float follows(float[] a, float[] b) {
        float ma = 0F;
        float mb = 0F;
        for (int i = 0; i < a.length; i++) {
            ma += a[i] / a.length;
            mb += b[i] / b.length;
        }
        float ab = 0F;
        float aa = 0F;
        float bb = 0F;
        for (int i = 0; i < a.length; i++) {
            ab += (a[i] - ma) * (b[i] - mb);
            aa += (a[i] - ma) * (a[i] - ma);
            bb += (b[i] - mb) * (b[i] - mb);
        }
        return (float) (ab / Math.sqrt(aa * bb + 1e-12D));
    }

    /** How far apart two sounds' band levels are, decibels a band, their overall loudness aside. */
    private static float apart(float[] a, float[] b) {
        float mean = 0F;
        for (int i = 0; i < a.length; i++) {
            mean += (a[i] - b[i]) / a.length;
        }
        float sum = 0F;
        for (int i = 0; i < a.length; i++) {
            sum += Math.abs(a[i] - b[i] - mean) / a.length;
        }
        return sum;
    }

    /**
     * Nitrous leaves less grip, so the same corner slides more: the grip
     * the race is handed while it burns, and a corner taken by the game's
     * own rule (each tick a wheel's velocity nears the way the car points
     * by the grip at most) with and without it.
     */
    private static void slippery() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 9L);
        float before = r.grip(0);
        r.held[0] = PowerupRace.NITROUS;
        t.key[0] = true;
        r.tick(t);
        t.key[0] = false;
        float burning = r.grip(0);
        float gripped = corner(null);
        float slid = corner(r);
        for (int k = 0; k < 200; k++) {
            r.tick(t);
        }
        float after = r.grip(0);
        check(F, "nitrous leaves less grip: the same corner slides more", before == 1F && after == 1F
                && burning == PowerupRace.NITROUS_GRIP && slid > gripped * 1.3F,
                "grip " + n(before) + " before, " + n(burning) + " burning, " + n(after) + " after; a 90 degree"
                        + " corner at 100 a tick slides " + n(gripped) + " units without, " + n(slid) + " with");
    }

    /**
     * How far a wheel ends up off its line through a 90 degree corner at
     * 100 units a tick, turning 15 degrees a tick, with the game's rule and a
     * grip of 20 (times what {@code r} leaves of it, if given).
     */
    private static float corner(PowerupRace r) {
        float grip = 20F * (r == null ? 1F : r.grip(0));
        float vx = 0F;
        float vz = 100F;
        float x = 0F;
        float z = 0F;
        float lineX = 0F;
        float lineZ = 0F;
        for (int k = 0; k < 40; k++) {
            double heading = Math.toRadians(Math.min(90, k * 15));
            float wantX = (float) (Math.sin(heading) * 100D);
            float wantZ = (float) (Math.cos(heading) * 100D);
            vx += Math.max(-grip, Math.min(grip, wantX - vx));
            vz += Math.max(-grip, Math.min(grip, wantZ - vz));
            x += vx;
            z += vz;
            lineX += wantX;
            lineZ += wantZ;
        }
        return (float) Math.sqrt((x - lineX) * (x - lineX) + (z - lineZ) * (z - lineZ));
    }

    /** Dynamite: thrown forwards 2 s after the pickup; its blast throws a car near it and dents the ground. */
    private static void dynamite() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 4L);
        r.held[0] = PowerupRace.DYNAMITE;
        r.heldTicks[0] = 0;
        int thrownAt = -1;
        for (int k = 0; k < 60 && thrownAt < 0; k++) {
            r.tick(t);
            for (int s = 0; s < PowerupRace.STICKS; s++) {
                if (r.stickOwner[s] == 0) {
                    thrownAt = k + 1;
                }
            }
        }
        float forward = r.stickVZ[0];
        // a car parked where the stick comes down
        t.x[1] = t.x[0];
        t.z[1] = t.z[0] + 1500F;
        int blastAt = blastAfter(r, t, 80);
        check(F, "dynamite leaves the car forwards two seconds after the pickup",
                thrownAt == PowerupRace.FUSE && forward > 0F, "thrown after " + thrownAt + " ticks, "
                        + n(forward) + " a tick forwards");
        boolean dents = blastAt >= 0 && r.eventWhat[blastAt] == 1;
        check(F, "the blast dents the ground and throws a car near it", dents && t.pushed[1] > 0F
                && t.damaged[1] > 0F, "dent " + dents + ", car 1 pushed " + n(t.pushed[1]) + ", damaged "
                        + n(t.damaged[1]));
    }

    /** Ticks until a blast's event, at most {@code most}: the event's place in the ring, or -1. */
    private static int blastAfter(PowerupRace r, CheckRace t, int most) {
        for (int k = 0; k < most; k++) {
            int before = r.events;
            r.tick(t);
            for (int e = before; e < r.events; e++) {
                if (r.eventKind[e % PowerupRace.EVENTS] == PowerupRace.BLAST) {
                    return e % PowerupRace.EVENTS;
                }
            }
        }
        return -1;
    }

    /**
     * The throw turns toward the nearest enemy ahead by a couple of degrees
     * at most: all the way to one a degree off the nose, 2.5 degrees toward
     * one 6 degrees off, and one far to the side is still missed.
     */
    private static void aim() {
        float near = thrownToward(1F, 2000F, null);
        float few = thrownToward(6F, 2000F, null);
        float[] pushed = new float[1];
        float far = thrownToward(40F, 1500F, pushed);
        float left = thrownToward(-6F, 2000F, null);
        boolean ok = Math.abs(near - 1F) < 0.2F && Math.abs(few - PowerupRace.AIM_MOST) < 0.01F
                && Math.abs(far - PowerupRace.AIM_MOST) < 0.01F && Math.abs(left + PowerupRace.AIM_MOST) < 0.01F
                && pushed[0] == 0F;
        check(F, "dynamite aims a couple of degrees toward the nearest enemy, no more", ok,
                "an enemy 1 degree off: thrown " + n(near) + " degrees toward it; 6 off: " + n(few) + "; -6 off: "
                        + n(left) + "; 40 off: " + n(far) + ", and the blast pushes it " + n(pushed[0]));
    }

    /**
     * Car 0 throws with car 1 {@code degrees} off its nose, {@code far}
     * away: how many degrees off the nose the stick leaves; into
     * {@code pushed[0]}, if given, how hard its blast pushes car 1.
     */
    private static float thrownToward(float degrees, float far, float[] pushed) {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 10L);
        t.x[0] = 0F;
        t.z[0] = 0F;
        double a = Math.toRadians(degrees);
        t.x[1] = (float) (Math.sin(a) * far);
        t.z[1] = (float) (Math.cos(a) * far);
        r.held[0] = PowerupRace.DYNAMITE;
        r.heldTicks[0] = PowerupRace.FUSE - 1;
        r.tick(t);
        float leaves = (float) Math.toDegrees(Math.atan2(r.stickVX[0], r.stickVZ[0]));
        if (pushed != null) {
            blastAfter(r, t, 80);
            pushed[0] = t.pushed[1];
        }
        return leaves;
    }

    /**
     * The bomb: dropped on the road behind the car on a press of the key;
     * the next car that drives onto it (even between two ticks) gets a bang,
     * around 30% damage and is thrown slightly; a car close by gets its
     * share, one far away nothing. The look: a black ball with a fuse.
     */
    private static void bomb() {
        PowerupsFeature f = PowerupsFeature.FEATURE;
        PowerupRace r = f.race;
        CheckRace t = new CheckRace(4, 4);
        // the bomb will lie 180 behind car 0 (its radius and 60): one car waits beside that, one far away, one behind
        float lying = -(t.radius(0) + 60F);
        float[][] places = {{0F, 0F}, {0F, lying - 1100F}, {200F, lying}, {3000F, lying}};
        for (int c = 0; c < 4; c++) {
            t.x[c] = places[c][0];
            t.z[c] = places[c][1];
        }
        r.setUp(t, 11L);
        RaceView v = view(t);
        f.raceStarted(v);
        CheckCanvas canvas = new CheckCanvas();
        r.held[0] = PowerupRace.BOMB;
        tick(f, t, v);
        canvas.frame(f, 0F, 100F, -1500F, v.tick);
        int held = canvas.drawn(0xB89A5A);
        t.key[0] = true;
        tick(f, t, v);
        t.key[0] = false;
        boolean dropped = r.bombOwner[0] == 0 && r.held[0] == PowerupRace.NONE;
        float behind = t.z[0] - r.bombZ[0];
        float bombY = r.bombY[0];
        canvas.frame(f, 0F, 100F, -1500F, v.tick);
        int lies = canvas.drawn(0xB89A5A);
        // the car that dropped it drives on; car 1 comes up from behind
        t.z[0] = 4000F;
        int bangAt = -1;
        for (int k = 0; k < 20 && bangAt < 0; k++) {
            t.z[1] += 200F; // 200 a tick: more than the bomb's reach, so it is passed between two ticks
            int before = r.events;
            tick(f, t, v);
            for (int e = before; e < r.events; e++) {
                if (r.eventKind[e % PowerupRace.EVENTS] == PowerupRace.BANG) {
                    bangAt = e % PowerupRace.EVENTS;
                }
            }
        }
        boolean gone = r.bombOwner[0] < 0;
        boolean ok = dropped && behind == -lying && bombY == 250F && held > 0 && lies > 0 && bangAt >= 0
                && r.eventCar[bangAt] == 1 && gone && Math.abs(t.damaged[1] - PowerupRace.BANG_DAMAGE) < 0.001F
                && t.pushed[1] > 0F && t.damaged[2] > 0F && t.damaged[2] < t.damaged[1] && t.damaged[3] == 0F
                && t.damaged[0] == 0F && f.explosions.particles.count() > 0 && f.explosions.craters() == 1;
        check(F, "the bomb is dropped behind the car and bangs under the next car onto it", ok,
                "dropped " + dropped + " " + n(behind) + " behind at height " + n(bombY) + " (the road 250); drawn held "
                        + held + ", lying " + lies + "; car 1 onto it at 200 a tick: bang " + (bangAt >= 0)
                        + ", damage " + n(t.damaged[1]) + ", thrown " + n(t.pushed[1]) + "; a car 200 beside it damage "
                        + n(t.damaged[2]) + ", one 3000 away " + n(t.damaged[3]) + "; " + f.explosions.particles.count()
                        + " particles, " + f.explosions.craters() + " craters");
    }

    /** The car that dropped a bomb can back onto it in the first second; after that it gets the bang as anyone. */
    private static void ownBomb() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 12L);
        t.x[0] = 0F;
        t.z[0] = 0F;
        r.held[0] = PowerupRace.BOMB;
        t.key[0] = true;
        r.tick(t);
        t.key[0] = false;
        t.z[0] = r.bombZ[0];
        int safe = 0;
        while (r.bombOwner[0] == 0 && safe < 100) {
            r.tick(t);
            safe++;
        }
        check(F, "the car that dropped a bomb sets it off only after a second",
                safe == PowerupRace.BOMB_OWN_AFTER - 1 && t.damaged[0] > 0F,
                "on its own bomb for " + safe + " ticks before the bang, damage " + n(t.damaged[0]));
    }

    /** A computer car drops its bomb with a car close behind it in line, and keeps it with nobody behind. */
    private static void computerDrops() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 13L);
        t.x[1] = 0F;
        t.z[1] = 0F;
        t.x[0] = 0F;
        t.z[0] = 3000F; // ahead of the computer car: nobody behind it
        r.held[1] = PowerupRace.BOMB;
        for (int k = 0; k < 5 * PowerupRace.SECOND; k++) {
            r.tick(t);
        }
        boolean kept = r.held[1] == PowerupRace.BOMB;
        t.z[0] = -600F; // close behind it, in line
        int ticks = 0;
        while (r.held[1] == PowerupRace.BOMB && ticks < 200) {
            r.tick(t);
            ticks++;
        }
        check(F, "a computer car drops its bomb in front of a car close behind", kept && ticks < 3 * PowerupRace.SECOND
                && r.bombOwner[0] == 1, "kept 5 s with nobody behind: " + kept + "; dropped " + ticks
                        + " ticks after a car came up behind");
    }

    /** A box gives nitrous, dynamite or a bomb, to the leader, the last car and those between. */
    private static void everyKind() {
        int[][] got = new int[3][4];
        for (int place = 0; place < 3; place++) {
            for (long seed = 1; seed <= 400; seed++) {
                CheckRace t = new CheckRace(3, 4);
                PowerupRace r = new PowerupRace();
                r.setUp(t, seed);
                t.place[0] = place;
                t.place[place] = 0;
                t.x[0] = r.boxX[0];
                t.z[0] = r.boxZ[0];
                r.tick(t);
                got[place][r.held[0]]++;
            }
        }
        boolean ok = true;
        StringBuilder all = new StringBuilder();
        String[] who = {"the leader", "the middle", "the last"};
        for (int place = 0; place < 3; place++) {
            ok &= got[place][0] == 0 && got[place][1] > 0 && got[place][2] > 0 && got[place][3] > 0;
            all.append(place == 0 ? "" : "; ").append(who[place]).append(" ").append(got[place][1]).append(" nitrous, ")
                    .append(got[place][2]).append(" dynamite, ").append(got[place][3]).append(" bombs");
        }
        check(F, "a box gives nitrous, dynamite or a bomb, whatever the car's place", ok, "of 400 boxes: " + all);
    }

    /**
     * An explosion: the screen flashed once for a player near it, the
     * fireball and the smoke drawn dithered, a crater left, and the smoke
     * still there seconds later.
     */
    private static void explosion() {
        PowerupsFeature f = PowerupsFeature.FEATURE;
        PowerupRace r = f.race;
        CheckRace t = new CheckRace(2, 4);
        r.setUp(t, 14L);
        t.x[0] = 0F;
        t.z[0] = 0F;
        RaceView v = view(t);
        int[] flashes = new int[1];
        Features.setHooks(new GameHooks() {
            @Override
            public void flash() {
                flashes[0]++;
            }
        });
        f.raceStarted(v);
        r.held[0] = PowerupRace.DYNAMITE;
        r.heldTicks[0] = PowerupRace.FUSE - 1;
        int blast = -1;
        for (int k = 0; k < 80 && blast < 0; k++) {
            int before = r.events;
            tick(f, t, v);
            for (int e = before; e < r.events; e++) {
                blast = r.eventKind[e % PowerupRace.EVENTS] == PowerupRace.BLAST ? k : blast;
            }
        }
        CheckCanvas canvas = new CheckCanvas();
        tick(f, t, v);
        canvas.frame(f, 0F, 100F, -1500F, v.tick);
        int fire = canvas.drawn(0xFFB43C);
        float dithered = canvas.lastCoverage;
        int atOnce = f.explosions.particles.count();
        for (int k = 0; k < 5 * PowerupRace.SECOND; k++) {
            tick(f, t, v);
        }
        int later = f.explosions.particles.count();
        Features.setHooks(new GameHooks() {
        });
        boolean ok = blast >= 0 && flashes[0] == 1 && fire > 0 && atOnce > 40 && later > 20
                && f.explosions.craters() == 1;
        check(F, "an explosion flashes once, its fireball and smoke drawn dithered, and the smoke stays", ok,
                "flashes " + flashes[0] + ", fireball polygons " + fire + ", " + atOnce + " particles at once, " + later
                        + " five seconds later, craters " + f.explosions.craters());
    }

    /**
     * The smoke an explosion leaves lives with what is around it: left
     * alone it drifts with the wind and stays on top of the ground; a car
     * driving through it drags it along and shoves it aside; a second
     * explosion blows it outwards.
     */
    /** One car far off, for the explosions' look checks. */
    private static RaceView lone() {
        RaceView v = new RaceView();
        v.fit(1);
        v.cars = 1;
        v.humans = 1;
        v.seed = 15L;
        v.radius[0] = 120;
        v.x[0] = 50000F;
        v.y[0] = 220F;
        return v;
    }

    /**
     * Craters smoulder (effects, "Four further enhancements"): a stick in the
     * dry leaves embers in its bowl and thin smoke rising for 15 to 30
     * seconds; one in the rain steams and is out within 10.
     */
    private static void smoulders() {
        int[] last = new int[2];
        int[] risen = new int[2];
        int[] embersAt = new int[3];
        for (int wet = 0; wet < 2; wet++) {
            Weather.set(wet == 1 ? Weather.RAIN : Weather.DRY);
            RaceView v = lone();
            Explosions e = new Explosions("check");
            e.start(v);
            e.explode(v, 0F, 250F, 0F, 250F, true, 1F, null, false);
            for (int k = 1; k <= 19 * 40; k++) {
                v.tick = k;
                e.tick(v);
                if (wet == 0 && (k == 19 * 5 || k == 19 * 35)) {
                    embersAt[k == 19 * 5 ? 0 : 1] = drawCraters(e, v);
                }
                if (wet == 1 && k == 19 * 5) {
                    embersAt[2] = drawCraters(e, v);
                }
            }
            last[wet] = e.lastWisp;
            risen[wet] = wet == 1 ? e.steam : e.wisps;
        }
        Weather.set(Weather.DRY);
        float dryOut = last[0] / 19F;
        float wetOut = last[1] / 19F;
        check(F, "craters smoulder: embers and thin smoke for 15 to 30 seconds in the dry; steam in the rain, out"
                + " within 10", dryOut >= 15F && dryOut <= 30F && risen[0] >= 50 && embersAt[0] > 0
                        && embersAt[1] == 0 && wetOut > 0F && wetOut <= 10F && risen[1] >= 30 && embersAt[2] == 0,
                "in the dry " + risen[0] + " wisps, the last after " + n(dryOut) + " s, " + embersAt[0]
                        + " embers drawn at 5 s and " + embersAt[1] + " at 35 s; in the rain " + risen[1]
                        + " puffs of steam, the last after " + n(wetOut) + " s, " + embersAt[2] + " embers");
    }

    /** Draws explosions {@code e}'s craters as a frame from above them would; the embers in the last drawn. */
    private static int drawCraters(Explosions e, RaceView v) {
        DrawQueue queue = new DrawQueue();
        queue.begin(0F, -600F, -1500F, v.tick);
        queue.view(0, 0F, 20F, 16F / 9F);
        queue.owner(0);
        e.queue(queue, 0);
        CheckCanvas canvas = new CheckCanvas();
        canvas.reset();
        e.embers = 0;
        for (int i = 0; i < Math.min(e.craters(), Explosions.CRATERS); i++) {
            e.draw(canvas, i);
        }
        return e.embers;
    }

    /**
     * Explosions light the night (effects): a stick at night 500 from a car
     * lights the ground to 1,000 round it and the car's side turned to it,
     * for about half a second; by day nothing.
     */
    private static void nightFlash() {
        float[] lit = new float[2];
        int[] rings = new int[2];
        int nearSide = 0;
        int farSide = 0;
        int afterwards = -1;
        float reach = 0F;
        for (int day = 0; day < 2; day++) {
            RaceView v = lone();
            v.lightsOn = day == 0;
            v.x[0] = 500F;
            v.z[0] = 0F;
            v.shape[0] = box();
            Explosions e = new Explosions("check");
            e.start(v);
            e.explode(v, 0F, 250F, 0F, 250F, false, 1F, null, false);
            v.tick = 1;
            e.tick(v);
            lit[day] = e.flashLit(0);
            rings[day] = flashFrame(e, v);
            if (day == 0) {
                nearSide = e.shade(0, 2, 0x404040) >> 16 & 0xff; // its left side, turned to the blast (red)
                farSide = e.shade(0, 3, 0x404040) >> 16 & 0xff;
                reach = Explosions.FLASH_REACH;
                for (int k = 2; k <= Explosions.FLASH_TICKS + 1; k++) {
                    v.tick = k;
                    e.tick(v);
                }
                afterwards = flashFrame(e, v);
            }
        }
        check(F, "explosions light the night: the ground to 1,000 round a blast and a car's side turned to it, for"
                + " about half a second; nothing by day", lit[0] > 0.3F && rings[0] > 0 && nearSide > farSide + 30
                        && afterwards == 0 && lit[1] == 0F && rings[1] == 0 && reach == 1000F,
                "at night a car 500 away lit " + n(lit[0]) + ", its near side " + Integer.toHexString(nearSide)
                        + " against its far side " + Integer.toHexString(farSide) + "; " + rings[0]
                        + " rings of light on the ground out to " + n(reach) + ", " + afterwards + " after "
                        + Explosions.FLASH_TICKS + " ticks (" + n(Explosions.FLASH_TICKS / 19F) + " s); by day "
                        + n(lit[1]) + " and " + rings[1] + " rings");
    }

    /** Draws a frame of explosions {@code e}'s flashes; the rings drawn. */
    private static int flashFrame(Explosions e, RaceView v) {
        DrawQueue queue = new DrawQueue();
        queue.begin(0F, -600F, -2500F, v.tick);
        queue.view(0, 0F, 15F, 16F / 9F);
        queue.owner(0);
        e.queue(queue, 0);
        queue.sort();
        CheckCanvas canvas = new CheckCanvas();
        canvas.reset();
        DrawQueue.Drawer drawer = (f, item) -> e.draw(canvas, item);
        queue.before(Integer.MAX_VALUE, false, drawer);
        queue.end(drawer);
        return e.flashRings;
    }

    /** A car as a box 40 wide, 20 high and 100 long: its back, front, left side, right side and roof. */
    private static CarShape box() {
        float[][] polys = {
            {-20, -20, -50, 20, -20, -50, 20, 0, -50, -20, 0, -50},
            {-20, -20, 50, 20, -20, 50, 20, 0, 50, -20, 0, 50},
            {-20, -20, -50, -20, -20, 50, -20, 0, 50, -20, 0, -50},
            {20, -20, -50, 20, -20, 50, 20, 0, 50, 20, 0, -50},
            {-20, -20, -50, 20, -20, -50, 20, -20, 50, -20, -20, 50},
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

    /**
     * Splashing a crater (effects): a car through a crater full of rain,
     * and one full of snow, throws it up at its wheels, the level drops, and
     * it gathers again within 20 seconds.
     */
    private static void splashCrater() {
        StringBuilder said = new StringBuilder();
        boolean ok = true;
        for (int kind : new int[] {Weather.RAIN, Weather.SNOW}) {
            Weather.set(kind);
            Craters.RACE.clear();
            CheckRace t = new CheckRace(1, 4);
            Craters.RACE.dig(t, 0F, 0F, 250F, 1F);
            Craters.SEEN.copy(Craters.RACE);
            RaceView v = lone();
            Explosions e = new Explosions("check");
            e.start(v);
            e.explode(v, 0F, 250F, 0F, 250F, true, 1F, null, false);
            int k = 0;
            for (; k < 19 * 21; k++) {
                v.tick = k + 1;
                e.tick(v);
            }
            float full = e.fillLevel(0);
            // through the middle at 20 a tick, all four wheels on the bowl's floor
            for (int step = 0; step < 6; step++, k++) {
                v.tick = k + 1;
                v.x[0] = 0F;
                v.z[0] = -60F + step * 20F;
                v.vz[0] = 20F;
                for (int w = 0; w < RaceView.WHEELS; w++) {
                    int at = w;
                    v.wheelX[at] = (w & 1) == 0 ? -25F : 25F;
                    v.wheelZ[at] = v.z[0] + (w < 2 ? 40F : -40F);
                    v.wheelY[at] = Craters.SEEN.ground(v.wheelX[at], v.wheelZ[at]);
                    v.contact[at] = true;
                }
                e.tick(v);
            }
            float low = e.fillLevel(0);
            int thrown = e.splashed;
            v.x[0] = 50000F;
            v.vz[0] = 0F;
            java.util.Arrays.fill(v.contact, false);
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.wheelX[w] = 50000F;
            }
            for (int back = 0; back < 19 * 20; back++, k++) {
                v.tick = k + 1;
                e.tick(v);
            }
            float again = e.fillLevel(0);
            boolean fine = thrown > 0 && low > full + 1F && Math.abs(again - full) < 0.5F;
            ok &= fine;
            said.append(said.isEmpty() ? "" : "; ").append(kind == Weather.RAIN ? "water" : "snow").append(": ")
                    .append(thrown).append(" thrown, the level ").append(n(250F - full)).append(" below the ground,")
                    .append(" dropped to ").append(n(250F - low)).append(", back to ").append(n(250F - again))
                    .append(" in 20 s");
        }
        Weather.set(Weather.DRY);
        Craters.RACE.clear();
        Craters.SEEN.clear();
        check(F, "splashing a crater: water or snow thrown up at the wheels, the level drops, it gathers again"
                + " within 20 seconds", ok, said.toString());
    }

    private static void smoke() {
        RaceView v = new RaceView();
        v.fit(1);
        v.cars = 1;
        v.humans = 1;
        v.seed = 15L;
        v.radius[0] = 120;
        v.x[0] = 50000F;
        v.y[0] = 220F;
        Explosions alone = new Explosions("check");
        Explosions driven = new Explosions("check");
        Explosions twice = new Explosions("check");
        alone.start(v);
        driven.start(v);
        twice.start(v);
        alone.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        driven.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        twice.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        for (int k = 0; k < 30; k++) {
            alone.tick(v);
            driven.tick(v);
            twice.tick(v);
        }
        float[] early = cloud(alone);
        // a car through the middle of one cloud, along z at 80 a tick; a second blast beside another
        twice.explode(v, 300F, 250F, 0F, 250F, false, 1F, Explosions.BLAST, false);
        for (int k = 0; k < 30; k++) {
            alone.tick(v);
            twice.tick(v);
            v.x[0] = 0F;
            v.z[0] = -1200F + k * 80F;
            v.vz[0] = 80F;
            driven.tick(v);
            v.x[0] = 50000F;
        }
        float[] late = cloud(alone);
        float[] car = cloud(driven);
        float[] blown = cloudOld(twice, 0xFFFFFF);
        float[] calm = cloudOld(alone, 0xFFFFFF);
        float downwind = (late[0] - early[0]) * alone.windX() + (late[1] - early[1]) * alone.windZ();
        boolean ok = downwind > 0F && late[3] <= 250F && car[1] > late[1] + 30F && car[2] > late[2] * 1.05F
                && blown[0] < calm[0] - 20F;
        check(F, "smoke drifts with the wind, stays on the ground, and cars and blasts move it", ok,
                "left alone it moved " + n(downwind) + " downwind in 30 ticks, its lowest puff at " + n(late[3])
                        + " (the ground 250); a car through it carried it " + n(car[1] - late[1])
                        + " along and spread it from " + n(late[2]) + " to " + n(car[2])
                        + " across; a second blast 300 beside it moved it " + n(calm[0] - blown[0]) + " away");
    }

    /**
     * The smoke is many small puffs moved by eddies (the owner, 2026-12-10: "a
     * lot more dynamic ... like usual nvidia phsyx smoke demos ... a lot
     * more+a lot smaller particles"): a stick makes several times the 94 puffs
     * of before, none wider than 160 (the old cloud's were 300 to 400), a
     * column climbs more than 300 above the ground within five seconds, and
     * the eddies carry the rest about.
     */
    private static void swirlingSmoke() {
        RaceView v = new RaceView();
        v.fit(1);
        v.cars = 1;
        v.humans = 1;
        v.seed = 15L;
        v.radius[0] = 120;
        v.x[0] = 50000F;
        v.y[0] = 220F;
        Explosions e = new Explosions("check");
        e.start(v);
        e.explode(v, 0F, 250F, 0F, 250F, false, 1F, Explosions.BLAST, false);
        float[] p = new float[3];
        float highest = 0F;
        for (int k = 0; k < 95; k++) {
            e.tick(v);
        }
        int puffs = 0;
        for (int i = 0; i < e.particles.capacity(); i++) {
            if (e.particles.isPuff(i) && e.particles.position(i, p)) {
                puffs++;
                highest = Math.max(highest, 250F - p[1]);
            }
        }
        float widest = Explosions.WALL_SIZE * 1.15F;
        boolean ok = puffs >= 3 * 94 && widest <= 160F && highest > 300F;
        check(F, "explosion smoke is many small swirling puffs, a column climbing out of it", ok,
                puffs + " puffs five seconds on (94 before), the widest " + n(widest) + " across at most, the column "
                        + n(highest) + " above the ground");
    }

    /**
     * A dynamite stick on the ground: its crater's scorch reaches about 400
     * units out (four times the old area), and its cloud stands like a wall,
     * about 800 across, for most of twenty seconds, then thins away (the
     * owner, 2026-12-01: "much stronger and wider, physically present like
     * smoke in CS:GO").
     */
    private static void wall() {
        RaceView v = new RaceView();
        v.fit(1);
        v.cars = 1;
        v.humans = 1;
        v.seed = 15L;
        v.radius[0] = 120;
        v.x[0] = 50000F;
        v.y[0] = 220F;
        Explosions e = new Explosions("check");
        e.start(v);
        e.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        float reach = e.craterReach(0);
        int[] held = new int[3];
        float widest = 0F;
        int[] at = {95, 285, 400}; // five seconds, fifteen (three quarters of twenty), twenty-one
        int tick = 0;
        for (int k = 0; k < at.length; k++) {
            for (; tick < at[k]; tick++) {
                e.tick(v);
            }
            float[] p = new float[3];
            float[] mid = cloudHeld(e);
            for (int i = 0; i < e.particles.capacity(); i++) {
                if (!e.particles.isHeld(i) || !e.particles.position(i, p)) {
                    continue;
                }
                held[k]++;
                if (k == 0) {
                    widest = Math.max(widest, (float) Math.hypot(p[0] - mid[0], p[2] - mid[1]));
                }
            }
        }
        float across = 2F * widest;
        boolean ok = e.craters() == 1 && reach >= 340F && reach <= 460F && across >= 700F && across <= 1000F
                && held[0] >= 40 && held[1] >= held[0] * 9 / 10 && held[2] == 0;
        check(F, "a dynamite stick leaves a crater scorched 400 out and a cloud about 800 across for most of twenty seconds",
                ok, "scorch " + n(reach) + " out; the cloud " + n(across) + " across after 5 s, " + held[0]
                        + " puffs held then, " + held[1] + " after 15 s, " + held[2] + " after 21 s");
    }

    /**
     * Explosions dig real craters (the owner, 2026-12-02, picked "a real bowl
     * the car drops into"), wide and shallow (2026-12-10: "wider and bigger,
     * but not as deep"): a dynamite stick on the flat ground leaves a bowl
     * about 60 deep and 880 across in a low lip, which the wheels find (the
     * race's ground) on the same flat facets as are drawn; none on a raised
     * road or in a race recorded before, a smaller one beside a wall with
     * its whole lip clear of it; the craters are part of the race's saved
     * state, and a computer driver steers round one in its way. A race
     * recorded before 2026-12-10 keeps the crater it was recorded with.
     */
    private static void craters() {
        CheckRace t = new CheckRace(2, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 4L);
        r.held[0] = PowerupRace.DYNAMITE;
        r.heldTicks[0] = 0;
        int blastAt = blastAfter(r, t, 140);
        boolean dug = blastAt >= 0 && Craters.RACE.count() == 1 && Craters.RACE.size(0) == Craters.STICK;
        float cx = Craters.RACE.x(0);
        float cz = Craters.RACE.z(0);
        float middle = t.ground(cx, 0F, cz);
        // the mouth's corners on the flat ground, each its own way out; the crest above it; flat past the lip
        float[] c = new float[2];
        float mouthOff = 0F;
        float nearest = Float.MAX_VALUE;
        float farthest = 0F;
        float crest = 1000F;
        int mouth = Craters.RACE.mouthRing();
        for (int k = 0; k < Craters.RACE.sides(); k++) {
            Craters.RACE.corner(0, mouth, k, c);
            mouthOff = Math.max(mouthOff, Math.abs(t.ground(cx + c[0], 0F, cz + c[1]) - 250F));
            float out = (float) Math.hypot(c[0], c[1]);
            nearest = Math.min(nearest, out);
            farthest = Math.max(farthest, out);
            Craters.RACE.corner(0, mouth + 2, k, c);
            crest = Math.min(crest, t.ground(cx + c[0], 0F, cz + c[1]));
        }
        float past = t.ground(cx + Craters.RACE.reach(0) + 1F, 0F, cz);
        boolean bowl = dug && middle >= 295F && middle <= 325F && mouthOff < 0.01F && nearest >= 260F
                && farthest <= 660F && crest < 250F && past == 250F && blastAt >= 0 && r.eventX[blastAt] == cx
                && r.eventZ[blastAt] == cz;
        check(F, "a dynamite stick digs a wide shallow bowl in a low lip, the ground the wheels find", bowl,
                "dug " + Craters.RACE.count() + ", the ground at its middle " + n(middle) + " (" + n(middle - 250F)
                        + " deep), its mouth " + n(nearest) + " to " + n(farthest) + " out and " + n(mouthOff)
                        + " off the flat ground there, its crest up to " + n(crest) + ", past its lip " + n(past));

        // drawn where the wheels go: seen from above, every corner drawn lies on the race's ground, and so does
        // every point of the facets drawn
        Craters.SEEN.copy(Craters.RACE);
        RaceView v = view(t);
        Explosions e = new Explosions("check");
        e.start(v);
        e.explode(v, cx, 250F, cz, 250F, true, 1F, Explosions.BLAST, false);
        e.drawRubble = false;
        CheckCanvas canvas = drawCrater(e, cx, -4000F, cz + 1F);
        e.drawRubble = true;
        java.util.List<float[]> facets = new java.util.ArrayList<>();
        float deepest = 0F;
        float off = 0F;
        for (int p = 0; p < canvas.kept.size(); p++) {
            if (canvas.keptMark.get(p)) {
                continue; // the scorch round it
            }
            float[] q = canvas.kept.get(p);
            facets.add(q);
            for (int k = 0; k < q.length / 3; k++) {
                deepest = Math.max(deepest, q[k * 3 + 1]);
                off = Math.max(off, Math.abs(q[k * 3 + 1] - Craters.RACE.ground(q[k * 3], q[k * 3 + 2])));
            }
        }
        java.util.Random pick = new java.util.Random(5L);
        float inside = 0F;
        int found = 0;
        for (int p = 0; p < 200; p++) {
            float px = cx + (pick.nextFloat() * 2F - 1F) * Craters.RACE.reach(0);
            float pz = cz + (pick.nextFloat() * 2F - 1F) * Craters.RACE.reach(0);
            for (float[] q : facets) {
                float h = heightIn(q, px, pz);
                if (!Float.isNaN(h)) {
                    inside = Math.max(inside, Math.abs(h - Craters.RACE.ground(px, pz)));
                    found++;
                    break;
                }
            }
        }
        Craters.SEEN.clear();
        check(F, "the crater is drawn as flat facets exactly where the wheels go", e.facets >= 150
                && deepest > middle - 0.01F && deepest <= 325F && off < 0.01F && found >= 50 && inside < 0.05F,
                e.facets + " facets, the deepest corner at " + n(deepest) + ", corners at most " + n(off)
                        + " off the race's ground; " + found + " points inside facets at most " + n(inside) + " off");

        // none on a raised road or in a race recorded before; a smaller one beside a wall, none hard against it
        float raised = Craters.RACE.dig(t, 9000F, 0F, 180F, 1F);
        Features.playByRules(Features.CRATERS - 1);
        float before = Craters.RACE.dig(t, 9000F, 0F, 250F, 1F);
        Features.playByRules(Features.EVERY_RULE);
        t.pieceClear = 400F;
        float walled = Craters.RACE.dig(t, 12000F, 0F, 250F, 1F);
        float walledReach = Craters.RACE.count() == 2 ? Craters.RACE.reach(1) : 0F;
        t.pieceClear = 150F;
        float against = Craters.RACE.dig(t, 15000F, 0F, 250F, 1F);
        t.pieceClear = Float.MAX_VALUE;
        check(F, "no crater on a raised road or in a race recorded before, a smaller one beside a wall, clear of it",
                raised == 0F && before == 0F && walled > 0F && walled < 0.6F && walledReach <= 400F
                        && against == 0F && Craters.RACE.count() == 2,
                "raised road " + n(raised) + ", recorded before " + n(before) + ", 400 from a wall " + n(walled)
                        + " (its lip reaching " + n(walledReach) + "), 150 from one " + n(against));

        // the craters are part of the race: restored, the ground is as it was
        RaceInts saved = new RaceInts();
        saved.startSaving();
        Craters.RACE.sync(saved);
        saved.endSaving();
        Craters.RACE.dig(t, 0F, 9000F, 250F, 1F);
        float later = Craters.RACE.ground(0F, 9000F);
        saved.startRestoring();
        Craters.RACE.sync(saved);
        saved.endRestoring();
        float restored = Craters.RACE.ground(0F, 9000F);
        check(F, "the craters are saved and restored with the race", later == 310F && restored == 250F
                && Craters.RACE.count() == 2, "a crater dug after the save " + n(later) + ", restored " + n(restored));

        // a computer driver steers round a crater ahead, wide of its crest, and not round one beside or behind it
        Craters.RACE.clear();
        Craters.RACE.dig(t, 0F, 1400F, 250F, 1F);
        int round = Features.raceAimCheck(0F, 0F, 0);
        double a = Math.toRadians(round);
        float wide = (float) Math.abs(1400F * -Math.sin(a)); // how far the new way passes the crater's middle
        int beside = Features.raceAimCheck(1300F, 0F, 0);
        int behind = Features.raceAimCheck(0F, 2800F, 0);
        float crestOut = Craters.RACE.crest(0);
        Craters.RACE.clear();
        check(F, "a computer driver steers round a crater in its way, and only then", round != 0
                && wide >= crestOut && beside == 0 && behind == 0, "ahead: turns to " + round
                        + " degrees, passing its middle " + n(wide) + " off (its crest " + n(crestOut) + "); beside "
                        + beside + ", behind " + behind);

        // a race start leaves nothing of the last race's craters in the race's state, so a race replays alone as after another
        Craters.RACE.dig(t, 0F, 800F, 250F, 1F);
        Craters.RACE.clear();
        int[] left = new int[1];
        RaceInts visit = new RaceInts();
        visit.startVisiting((index, bits) -> left[0] += bits != 0 ? 1 : 0);
        Craters.RACE.sync(visit);
        visit.endVisiting();
        check(F, "a race starts with nothing of the last race's craters in its state", left[0] == 0,
                left[0] + " values of the last race's craters left");

        // a race recorded before the wide craters (format 11) digs the crater it was recorded with
        Features.playByRules(Features.WIDE_CRATERS - 1);
        Craters.RACE.dig(t, 0F, 0F, 250F, 1F);
        float oldMiddle = Craters.RACE.ground(0F, 0F);
        float oldMouth = Craters.RACE.ground(280F * Craters.RACE.outline(0, 1F, 0F), 0F);
        int oldSides = Craters.RACE.sides();
        Craters.RACE.clear();
        Features.playByRules(Features.EVERY_RULE);
        check(F, "a race recorded before 2026-12-10 digs the crater it was recorded with", oldMiddle == 350F
                && Math.abs(oldMouth - 250F) < 0.01F && oldSides == 22, "its middle " + n(oldMiddle)
                        + ", its mouth " + n(oldMouth) + ", drawn in " + oldSides + " sides");
    }

    /** The height at {@code (x, z)} of flat polygon {@code q} (x, y, z of each corner), NaN if it does not hold the point. */
    private static float heightIn(float[] q, float x, float z) {
        int n = q.length / 3;
        if (n < 3) {
            return Float.NaN;
        }
        boolean in = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            float xi = q[i * 3];
            float zi = q[i * 3 + 2];
            float xj = q[j * 3];
            float zj = q[j * 3 + 2];
            if ((zi > z) != (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) {
                in = !in;
            }
        }
        if (!in) {
            return Float.NaN;
        }
        // its plane
        float[] nn = normal(q);
        float nx = nn[0];
        float ny = nn[1];
        float nz = nn[2];
        if (Math.abs(ny) < 1e-6F) {
            return Float.NaN;
        }
        return q[1] - (nx * (x - q[0]) + nz * (z - q[2])) / ny;
    }

    /** Newell's normal of flat polygon {@code q} (x, y, z of each corner): sound even where corners repeat. */
    private static float[] normal(float[] q) {
        int n = q.length / 3;
        float nx = 0F;
        float ny = 0F;
        float nz = 0F;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            nx += (q[i * 3 + 1] - q[j * 3 + 1]) * (q[i * 3 + 2] + q[j * 3 + 2]);
            ny += (q[i * 3 + 2] - q[j * 3 + 2]) * (q[i * 3] + q[j * 3]);
            nz += (q[i * 3] - q[j * 3]) * (q[i * 3 + 1] + q[j * 3 + 1]);
        }
        return new float[] {nx, ny, nz};
    }

    /** Draws crater 0 of explosions {@code e} seen from {@code (ex, ey, ez)}, keeping every polygon. */
    private static CheckCanvas drawCrater(Explosions e, float ex, float ey, float ez) {
        DrawQueue queue = new DrawQueue();
        queue.begin(ex, ey, ez, 0);
        e.queue(queue, 0);
        CheckCanvas canvas = new CheckCanvas();
        canvas.keeping = true;
        e.draw(canvas, 0);
        return canvas;
    }

    /**
     * Nothing of a crater shows through the ground (the owner, 2026-12-10:
     * "you can see inside of crater rendering from user perspective"): seen
     * from eight ways round it, low, middling and from above, every part
     * drawn below the ground is seen through its mouth, no facet turned away
     * from the eye is drawn, and the lip is drawn after the inside it stands
     * before; a blast where no bowl is dug draws nothing below the surface.
     */
    private static void seenThroughTheMouth() {
        CheckRace t = new CheckRace(2, 4);
        Craters.RACE.clear();
        Craters.RACE.dig(t, 0F, 0F, 250F, 1F);
        Craters.SEEN.copy(Craters.RACE);
        RaceView v = view(t);
        int weather = Weather.kind();
        Weather.set(Weather.RAIN);
        v.tick = 100 + 30 * 19; // water gathered in it
        Explosions e = new Explosions("check");
        e.start(v);
        v.tick = 100;
        e.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        v.tick = 100 + 30 * 19;
        e.tick(v);
        float[] c = new float[2];
        int sides = Craters.SEEN.sides();
        float[] mx = new float[sides];
        float[] mz = new float[sides];
        for (int k = 0; k < sides; k++) {
            Craters.SEEN.corner(0, Craters.SEEN.mouthRing(), k, c);
            mx[k] = c[0];
            mz[k] = c[1];
        }
        float worst = 0F;
        int turned = 0;
        int outOfOrder = 0;
        int views = 0;
        int cut = 0;
        float[][] eyes = {{1500F, 100F}, {1500F, -300F}, {600F, -1500F}};
        for (float[] at : eyes) {
            for (int d = 0; d < 8; d++) {
                double a = d * Math.PI / 4D;
                float ex = (float) Math.cos(a) * at[0];
                float ez = (float) Math.sin(a) * at[0];
                float ey = at[1];
                CheckCanvas canvas = drawCrater(e, ex, ey, ez);
                views++;
                cut += e.hidden > 0 ? 1 : 0;
                int lastBelow = -1;
                int firstLip = Integer.MAX_VALUE;
                for (int p = 0; p < canvas.kept.size(); p++) {
                    if (canvas.keptMark.get(p)) {
                        continue;
                    }
                    float[] q = canvas.kept.get(p);
                    int n = q.length / 3;
                    boolean anyBelow = false;
                    boolean onGround = true;
                    float top = 1000F;
                    float bottom = -1000F;
                    for (int k = 0; k < n; k++) {
                        float x = q[k * 3];
                        float y = q[k * 3 + 1];
                        float z = q[k * 3 + 2];
                        top = Math.min(top, y);
                        bottom = Math.max(bottom, y);
                        onGround &= Math.abs(y - Craters.SEEN.ground(x, z)) < 0.05F;
                        if (y > 250.01F) {
                            anyBelow = true;
                            // where the eye's ray to it crosses the ground: inside the mouth
                            float s = (250F - ey) / (y - ey);
                            float gx = ex + s * (x - ex);
                            float gz = ez + s * (z - ez);
                            worst = Math.max(worst, outside(mx, mz, gx, gz));
                        }
                    }
                    if (anyBelow && bottom > 250.5F) {
                        lastBelow = p;
                    }
                    if (onGround && n >= 3) {
                        // a facet: turned to the eye
                        float[] nn = normal(q);
                        float nx = nn[0];
                        float ny = nn[1];
                        float nz = nn[2];
                        if (ny > 0F) {
                            nx = -nx;
                            ny = -ny;
                            nz = -nz;
                        }
                        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                        float mxp = 0F;
                        float myp = 0F;
                        float mzp = 0F;
                        for (int k = 0; k < n; k++) {
                            mxp += q[k * 3] / n;
                            myp += q[k * 3 + 1] / n;
                            mzp += q[k * 3 + 2] / n;
                        }
                        if (len > 1e-3F && (nx * (ex - mxp) + ny * (ey - myp) + nz * (ez - mzp)) / len < -0.5F) {
                            turned++;
                        }
                        if (bottom <= 250.01F && top < 249F) {
                            firstLip = Math.min(firstLip, p);
                        }
                    }
                }
                if (lastBelow > firstLip) {
                    outOfOrder++;
                }
            }
        }
        Weather.set(weather);
        // a blast where no bowl is dug: nothing below the surface it lies on
        Craters.RACE.clear();
        Craters.SEEN.clear();
        Explosions flat = new Explosions("check");
        flat.start(v);
        flat.explode(v, 0F, 180F, 0F, 180F, true, 1F, Explosions.BLAST, false);
        CheckCanvas onRoad = drawCrater(flat, 1500F, 0F, 0F);
        float lowest = -1000F;
        for (float[] q : onRoad.kept) {
            for (int k = 0; k < q.length / 3; k++) {
                lowest = Math.max(lowest, q[k * 3 + 1]);
            }
        }
        check(F, "nothing of a crater shows through the ground: below it only what is seen through its mouth",
                worst <= 2F && turned == 0 && outOfOrder == 0 && cut >= 8 && lowest <= 180.01F,
                views + " views: the farthest a part below the ground is seen outside the mouth " + n(worst)
                        + " (at most 2), facets turned away " + turned + ", inside drawn after the lip " + outOfOrder
                        + " times, " + cut + " views with parts cut away; a blast on a raised road at 180 draws down to "
                        + n(lowest));
    }

    /** How far {@code (x, z)} lies outside the polygon {@code px, pz} (0 inside). */
    private static float outside(float[] px, float[] pz, float x, float z) {
        int n = px.length;
        boolean in = false;
        float nearest = Float.MAX_VALUE;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            if ((pz[i] > z) != (pz[j] > z) && x < (px[j] - px[i]) * (z - pz[i]) / (pz[j] - pz[i]) + px[i]) {
                in = !in;
            }
            float ex = px[i] - px[j];
            float ez = pz[i] - pz[j];
            float l = ex * ex + ez * ez;
            float u = l > 0F ? Math.max(0F, Math.min(1F, ((x - px[j]) * ex + (z - pz[j]) * ez) / l)) : 0F;
            float dx = px[j] + u * ex - x;
            float dz = pz[j] + u * ez - z;
            nearest = Math.min(nearest, (float) Math.sqrt(dx * dx + dz * dz));
        }
        return in ? 0F : nearest;
    }

    /**
     * Craters are wide, shallow and irregular, and chunky and compound (the
     * owner, 2026-12-10): twenty craters measured, each its own stretched,
     * broken shape, never a circle; the bowl's facets each a depth of their
     * own, rubble on the lip and the ledges; a second blast in a crater digs
     * it deeper and wider; water or snow rises in it as the race goes on.
     */
    private static void chunkyCraters() {
        CheckRace t = new CheckRace(2, 4);
        // twenty craters, each measured across every way
        float acrossSum = 0F;
        int acrossCount = 0;
        float deepest = 0F;
        float leastLong = Float.MAX_VALUE;
        float leastRound = Float.MAX_VALUE;
        float leastApart = Float.MAX_VALUE;
        int ways = 36;
        float[][] reach = new float[20][ways];
        for (int m = 0; m < 20; m++) {
            Craters.RACE.clear();
            float x0 = 3000F * m - 1700F * (m % 3);
            float z0 = 2100F * (m % 5) + 500F * m;
            Craters.RACE.dig(t, x0, z0, 250F, 1F);
            for (int w = 0; w < ways; w++) {
                double a = w * 2D * Math.PI / ways;
                float r = 0F;
                while (r < 2000F && Craters.RACE.ground(x0 + (float) Math.cos(a) * r, z0 + (float) Math.sin(a) * r)
                        > 250.01F) {
                    r += 2F;
                }
                reach[m][w] = r;
            }
            for (float dx = -700F; dx <= 700F; dx += 20F) {
                for (float dz = -700F; dz <= 700F; dz += 20F) {
                    deepest = Math.max(deepest, Craters.RACE.ground(x0 + dx, z0 + dz) - 250F);
                }
            }
            float longest = 0F;
            float shortest = Float.MAX_VALUE;
            float most = 0F;
            float least = Float.MAX_VALUE;
            for (int w = 0; w < ways; w++) {
                float across = reach[m][w] + reach[m][(w + ways / 2) % ways];
                if (w < ways / 2) {
                    acrossSum += across;
                    acrossCount++;
                }
                longest = Math.max(longest, across);
                shortest = Math.min(shortest, across);
                most = Math.max(most, reach[m][w]);
                least = Math.min(least, reach[m][w]);
            }
            leastLong = Math.min(leastLong, longest / shortest);
            leastRound = Math.min(leastRound, most / least);
            for (int o = 0; o < m; o++) {
                float apart = 0F;
                for (int w = 0; w < ways; w++) {
                    apart = Math.max(apart, Math.abs(reach[m][w] - reach[o][w]));
                }
                leastApart = Math.min(leastApart, apart);
            }
        }
        float meanAcross = acrossSum / acrossCount;
        check(F, "twenty craters: wide, shallow, each its own stretched shape, never a circle", meanAcross >= 840F
                && deepest <= 75F && leastLong >= 1.15F && leastRound > 1.1F && leastApart > 5F,
                n(meanAcross) + " across on average (560 before), the deepest " + n(deepest) + " (100 before); the"
                        + " least stretched " + String.format(java.util.Locale.ROOT, "%.2f", leastLong)
                        + " times as long as across, the roundest " + String.format(java.util.Locale.ROOT, "%.2f",
                                leastRound) + " from its nearest to its farthest; the most alike two "
                        + n(leastApart) + " apart somewhere round");

        // chunks: straight edges, facets each a depth of their own
        Craters.RACE.clear();
        Craters.RACE.dig(t, 0F, 0F, 250F, 1F);
        float[] c = new float[2];
        int differ = 0;
        int pairs = 0;
        for (int n = 1; n < Craters.RACE.mouthRing(); n++) {
            for (int k = 0; k < Craters.RACE.sides(); k++) {
                Craters.RACE.corner(0, n, k, c);
                float a = Craters.RACE.ground(c[0], c[1]);
                Craters.RACE.corner(0, n, k + 1, c);
                float b = Craters.RACE.ground(c[0], c[1]);
                pairs++;
                differ += Math.abs(a - b) > 2F ? 1 : 0;
            }
        }
        int edges = Craters.RACE.sides();
        float one = Craters.RACE.ground(75F, 0F);
        float oneFar = across();
        // compound: a second blast beside the first's middle, inside its bowl
        float second = Craters.RACE.dig(t, 150F, 0F, t.ground(150F, 0F, 0F), 1F);
        float two = Craters.RACE.ground(75F, 0F);
        float twoFar = across();
        Craters.RACE.dig(t, 75F, 0F, t.ground(75F, 0F, 0F), 1F);
        float three = Craters.RACE.ground(75F, 0F);
        check(F, "craters are chunky and compound: straight edges, facets of their own depths, deeper and wider for each"
                + " blast in it", edges <= 16 && differ * 2 >= pairs && second == 1F && two > one + 30F
                        && twoFar > oneFar + 20F && three >= two && three <= 250F + Craters.DEEPEST * Craters.DEPTH,
                edges + " straight edges round; " + differ + " of " + pairs + " neighbouring corners in the bowl"
                        + " more than 2 apart in depth; the ground 75 from its middle " + n(one) + ", " + n(two)
                        + " after a second blast 150 on, " + n(three) + " after a third (deepest "
                        + n(250F + Craters.DEEPEST * Craters.DEPTH) + "); " + n(oneFar) + " across, then "
                        + n(twoFar));

        // rubble on the lip and the ledges, and rain and snow gathering in the bowl as the race goes on
        Craters.RACE.clear();
        Craters.RACE.dig(t, 0F, 0F, 250F, 1F);
        Craters.SEEN.copy(Craters.RACE);
        int weather = Weather.kind();
        RaceView v = view(t);
        v.skyColor = 0x8090A0;
        v.tick = 100;
        Explosions e = new Explosions("check");
        e.start(v);
        e.explode(v, 0F, 250F, 0F, 250F, true, 1F, Explosions.BLAST, false);
        int[] rain = gathered(e, v, Weather.RAIN, 100);
        int[] rainLater = gathered(e, v, Weather.RAIN, 100 + 20 * 19);
        int[] snowLater = gathered(e, v, Weather.SNOW, 100 + 20 * 19);
        int[] dryLater = gathered(e, v, Weather.DRY, 100 + 20 * 19);
        Weather.set(weather);
        float bottom = Craters.RACE.ground(0F, 0F);
        Craters.SEEN.clear();
        Craters.RACE.clear();
        float full = bottom - Explosions.FILL_SHARE * (bottom - 250F);
        check(F, "big rubble lies on a crater's lip and ledges, and rain and snow gather in it as the race goes on",
                rain[1] >= 26 && rain[0] == 0 && rainLater[0] > 0 && snowLater[0] > 0 && dryLater[0] == 0
                        && Math.abs(rainLater[2] - full) < 1F && Math.abs(snowLater[2] - full) < 1F,
                rain[1] + " rubble blocks up to " + n(Explosions.RUBBLE_BIG) + " across (30 before); water "
                        + rain[0] + " polygons just after the blast, " + rainLater[0] + " twenty seconds on at "
                        + rainLater[2] + " (bottom " + n(bottom) + "), snow " + snowLater[0] + " at " + snowLater[2]
                        + ", in the dry " + dryLater[0]);
    }

    /** How wide along x the craters dent the ground, through x = 75. */
    private static float across() {
        float left = 75F;
        while (left > -3000F && Craters.RACE.ground(left, 0F) != Craters.GROUND) {
            left -= 2F;
        }
        float right = 75F;
        while (right < 3000F && Craters.RACE.ground(right, 0F) != Craters.GROUND) {
            right += 2F;
        }
        return right - left;
    }

    /** Draws the crater in {@code weather} at {@code tick}: water or snow polygons, rubble blocks, the level's height. */
    private static int[] gathered(Explosions e, RaceView v, int weather, int tick) {
        Weather.set(weather);
        v.tick = tick;
        e.tick(v);
        DrawQueue queue = new DrawQueue();
        queue.begin(0F, -400F, -1500F, 0);
        e.queue(queue, 0);
        CheckCanvas canvas = new CheckCanvas();
        canvas.keeping = true;
        e.draw(canvas, 0);
        int level = 0;
        for (int p = 0; p < canvas.kept.size() && e.filled > 0 && level == 0; p++) {
            float[] c = canvas.kept.get(p);
            if (c.length == 9 && c[1] > 250.5F && c[1] == c[4] && c[1] == c[7] && !canvas.keptMark.get(p)) {
                level = Math.round(c[1]); // a level triangle down in the bowl: the water's or the snow's
            }
        }
        return new int[] {e.filled, e.rubble, level};
    }

    /** The middle of the cloud's held puffs, x and z. */
    private static float[] cloudHeld(Explosions e) {
        float[] p = new float[3];
        float sx = 0F;
        float sz = 0F;
        int count = 0;
        for (int i = 0; i < e.particles.capacity(); i++) {
            if (e.particles.isHeld(i) && e.particles.position(i, p)) {
                sx += p[0];
                sz += p[2];
                count++;
            }
        }
        count = Math.max(1, count);
        return new float[] {sx / count, sz / count};
    }

    /** A cloud's puffs: their mean x and z, their mean distance from x = 0 across, and the lowest one's height. */
    private static float[] cloud(Explosions e) {
        return cloudOld(e, 0);
    }

    /**
     * As {@link #cloud}, of the puffs only: with {@code skip} not 0, the
     * count is limited to the first explosion's (the pool's first puffs),
     * so two clouds of different sizes compare like with like.
     */
    private static float[] cloudOld(Explosions e, int skip) {
        float[] p = new float[3];
        float sx = 0F;
        float sz = 0F;
        float across = 0F;
        float lowest = -Float.MAX_VALUE;
        int count = 0;
        int most = skip != 0 ? 110 : e.particles.capacity();
        for (int i = 0; i < most; i++) {
            if (!e.particles.isPuff(i) || !e.particles.position(i, p)) {
                continue;
            }
            sx += p[0];
            sz += p[2];
            across += Math.abs(p[0]);
            lowest = Math.max(lowest, p[1]);
            count++;
        }
        count = Math.max(1, count);
        return new float[] {sx / count, sz / count, across / count, lowest};
    }

    /** Saved, played on and restored, the state plays on exactly as before (run-ahead and rollback). */
    private static void rewind() {
        CheckRace t = new CheckRace(3, 4);
        PowerupRace r = new PowerupRace();
        r.setUp(t, 6L);
        r.held[0] = PowerupRace.DYNAMITE;
        r.held[1] = PowerupRace.NITROUS;
        r.held[2] = PowerupRace.BOMB;
        t.x[0] = -600F; // close behind the computer car with the bomb, so it drops it
        t.z[0] = -3600F;
        t.x[2] = -600F;
        RaceInts saved = new RaceInts();
        saved.startSaving();
        syncWithCraters(r, saved);
        saved.endSaving();
        CheckRace copy = t.copy();
        for (int k = 0; k < 70; k++) {
            r.tick(t);
        }
        boolean played = r.events > 2;
        RaceInts first = new RaceInts();
        first.startSaving();
        syncWithCraters(r, first);
        first.endSaving();
        saved.startRestoring();
        syncWithCraters(r, saved);
        saved.endRestoring();
        for (int k = 0; k < 70; k++) {
            r.tick(copy);
        }
        RaceInts again = new RaceInts();
        again.startSaving();
        syncWithCraters(r, again);
        again.endSaving();
        check(F, "restored, the race extras play on the same", first.sameAs(again) && first.size() > 0 && played,
                first.size() + " values, " + r.events + " events played twice");
    }

    /** The powerups' state and the craters', as the game saves and restores the race extras ({@link Features#syncRace}). */
    private static void syncWithCraters(PowerupRace r, RaceInts state) {
        r.sync(state);
        Craters.RACE.sync(state);
    }

    /* ------------------------------------------------------------ helpers */

    /** A copy of the made-up race for the look half, as the game makes one after a real tick. */
    private static RaceView view(CheckRace t) {
        RaceView v = new RaceView();
        v.fit(t.cars);
        v.cars = t.cars;
        v.humans = 1;
        v.seed = 5L;
        v.groundColor = 0x4A6A3A;
        look(t, v);
        return v;
    }

    private static void look(CheckRace t, RaceView v) {
        for (int c = 0; c < t.cars; c++) {
            v.x[c] = t.x[c];
            v.y[c] = t.y[c];
            v.z[c] = t.z[c];
            v.radius[c] = t.radius(c);
        }
    }

    /** One real tick: the race half, then the look half from a fresh copy. */
    private static void tick(PowerupsFeature f, CheckRace t, RaceView v) {
        f.race.tick(t);
        v.tick++;
        look(t, v);
        f.afterTick(v);
    }
}
