package nfm.lit.features;

import fallk.logmaster.HLogger;
import nfm.lit.features.customgame.CustomGameFeature;

/**
 * The extras the game knows, which are on in the race being played, and the
 * calls the game makes into them. A new feature is one line in {@link #ALL}.
 * <p>
 * A look or sound feature follows its switch at once, even during a race;
 * a race feature keeps what its switch said when the race started. With
 * every feature off each call here is one check of a field. A feature that
 * throws is switched off for the rest of the race and logged, so a bug in an
 * extra never stops a race.
 * <p>
 * Called on the game thread only.
 */
public final class Features {

    /** Every feature, one line each. */
    private static final Feature[] ALL = {
        new CustomGameFeature(),
        new nfm.lit.features.skidmarks.SkidmarksFeature(),
        new nfm.lit.features.skidmarks.SkidZonesFeature(),
        new nfm.lit.features.wingtrail.WingTrailFeature(),
        nfm.lit.features.realism.RealismFeature.FEATURE,
        nfm.lit.features.helmetcam.HelmetCam.FEATURE,
        nfm.lit.features.enginesound.EngineSound.FEATURE,
        nfm.lit.features.powerups.PowerupsFeature.FEATURE,
        nfm.lit.features.handling.HandlingFeature.FEATURE,
        nfm.lit.features.wrecks.WrecksFeature.FEATURE,
        nfm.lit.features.tailwhip.TailwhipFeature.FEATURE,
        nfm.lit.features.personality.PersonalityFeature.FEATURE,
        nfm.lit.features.physx.PhysxFeature.FEATURE,
        // last: what it lays on the ground is drawn over the marks and craters of those before it
        nfm.lit.features.weather.WeatherFeature.FEATURE,
        // after the weather: it darkens the air the weather already graded, and its light lies over the snow
        nfm.lit.features.night.NightFeature.FEATURE,
    };

    private static final boolean[] active = new boolean[ALL.length];
    /** Thrown during this race: off until the next. */
    private static final boolean[] broken = new boolean[ALL.length];
    private static int activeCount;
    private static boolean racing;
    private static int seenVersion = -1;
    private static RaceView lastView;
    /**
     * The features on now that recolour and reshape the cars' polygons and
     * draw on them, in {@link #ALL}'s order (the damage, a car's own quirk,
     * then the weather over both), and each one's place in {@link #ALL}.
     */
    private static final CarLook[] looks = new CarLook[ALL.length];
    private static final int[] lookOwners = new int[ALL.length];
    private static int lookCount;
    /**
     * The features on now that draw the cars' bodies elsewhere, in the features' order (the springs, then a
     * car's own quirk on them), and their places.
     */
    private static final CarBody[] bodies = new CarBody[ALL.length];
    private static final int[] bodyOwners = new int[ALL.length];
    private static int bodyCount;
    /** True if the last {@link #carBody} moved its polygon with a feature that {@link CarBody#bendsEachFrame}. */
    private static boolean bentEachFrame;

    /** A polygon's corners between two features that both move it. */
    private static int[] chainX = new int[64];
    private static int[] chainY = new int[64];
    private static int[] chainZ = new int[64];

    /*
     * The race extras (features that change races) playing in this race,
     * decided when its stage loads and kept to its end: they are part of
     * the race from then on, so a switch turned meanwhile waits for the next.
     */
    private static final boolean[] racePlays = new boolean[ALL.length];
    private static final boolean[] raceFailed = new boolean[ALL.length];
    private static boolean raceAny;
    /** While a recording plays back, the race extras it was recorded with (ids, comma-separated); null otherwise. */
    private static String recorded;
    private static volatile GameHooks hooks = new GameHooks() {
    };

    /**
     * The race rules a race is played by, as the recording format that
     * brought the newest of them: every race played now goes by them all
     * ({@link #EVERY_RULE}); a recording plays back by the rules of its
     * format, so it plays as it was recorded. Set as a race is set up, before
     * its first tick ({@link #playByRules}).
     */
    private static int rules = Integer.MAX_VALUE;

    /** Every race rule: a race played now. */
    public static final int EVERY_RULE = Integer.MAX_VALUE;

    /**
     * Format 8, the nitrous rules of 2026-12-01 (the owner: nitrous turned the
     * car round and made it reverse): nitrous no longer adds to reversing,
     * and the suspension handling keeps the nose within reach of the car's
     * path while nitrous burns.
     */
    public static final int NITROUS_RULES = 8;

    /**
     * Format 9, the nitrous rules of 2026-12-02 (the owner: on nitrous the
     * camera still started to turn round as if the car reversed): a car that
     * burns nitrous in the air, or took off while it burned, stops spinning
     * round there once its nose is 50 degrees past its path, so it no longer
     * lands backwards; and with the game's own handling, steering on nitrous
     * turns the nose no more than 50 degrees past the path on the ground
     * either (the suspension handling has held it so since 2026-12-01).
     */
    public static final int NITROUS_AIR_RULE = 9;

    /**
     * Format 10, the craters of 2026-12-02 (the owner picked "a real bowl the
     * car drops into"): dynamite, the bomb and an exploding wreck dig a
     * crater the cars drive in ({@link Craters}).
     */
    public static final int CRATERS = 10;

    /**
     * Format 11, the way of travel of 2026-12-03 (the owner: "The reversing
     * bug still happens, when driving forward"; picked "With the extras
     * on"): in a race with a race extra, a car going exactly along -z goes
     * that way ({@link #raceTravelCos}).
     */
    public static final int HEADING = 11;

    /**
     * Format 12, the craters of 2026-12-10 (the owner: "Explosion craters
     * should be wider and bigger, but not as deep, and a bit chunkier like
     * Red Faction. A bit randomized in shape"): each crater dug is wide and
     * shallow, its own stretched, broken shape ({@link Craters#wide}).
     */
    public static final int WIDE_CRATERS = 12;

    /** The race about to be set up plays by the rules of recording format {@code format}, or by every rule ({@link #EVERY_RULE}). */
    public static void playByRules(int format) {
        rules = format;
    }

    /** True if the race goes by the rule recording format {@code format} brought (such as {@link #CRATERS}). */
    public static boolean rule(int format) {
        return rules >= format;
    }

    /** A computer driver looks this far ahead for a crater in its way, and passes this far wide of its lip. */
    private static final float CRATER_LOOK = 1500F;
    /** As far ahead for the wide craters of format 12 ({@link #WIDE_CRATERS}), which reach farther. */
    private static final float WIDE_CRATER_LOOK = 2000F;
    private static final float CRATER_WIDE = 110F;

    private Features() {
    }

    /*
     * -Dnfm.extras.cost=true: how long each extra's work takes, summed up in
     * the log when the race ends (a developer's look at a stutter; the
     * timing itself costs a little, so it is off otherwise). Per tick: its
     * part of the race tick and what it does after one. Per scene drawn:
     * what it asks to have drawn, drawing it, and its share of the cars'
     * own polygons (recolouring, bending, moving them).
     */
    private static final boolean COST = Boolean.getBoolean("nfm.extras.cost");
    private static final int C_RACE = 0;
    private static final int C_AFTER = 1;
    private static final int C_QUEUE = 2;
    private static final int C_DRAW = 3;
    private static final int C_CARS = 4;
    private static final int C_KINDS = 5;
    private static final String[] COST_NAME = {"race tick", "after a tick", "queueing", "drawing", "the cars' polygons"};
    private static final long[] costSum = new long[ALL.length * C_KINDS];
    private static final long[] costWorst = new long[ALL.length * C_KINDS];
    private static final long[] costNow = new long[ALL.length * C_KINDS];
    /** A tick's or a scene's work this long is counted: long enough to be felt on a slower machine. */
    private static final long COST_LONG = 2_000_000L;
    private static final long[] costLong = new long[ALL.length * C_KINDS];
    private static final long[] costItems = new long[ALL.length];
    private static long costTicks;
    private static long costScenes;
    private static long sceneSum;
    private static long sceneWorst;

    private static void cost(int f, int kind, long from) {
        costNow[f * C_KINDS + kind] += System.nanoTime() - from;
    }

    /** Folds what was timed since the last fold into the sums: the kinds {@code from} to {@code to}, once a tick or a scene. */
    private static long costFold(int from, int to) {
        long all = 0L;
        for (int f = 0; f < ALL.length; f++) {
            for (int k = from; k <= to; k++) {
                int i = f * C_KINDS + k;
                costSum[i] += costNow[i];
                costWorst[i] = Math.max(costWorst[i], costNow[i]);
                if (costNow[i] > COST_LONG) {
                    costLong[i]++;
                }
                all += costNow[i];
                costNow[i] = 0L;
            }
        }
        return all;
    }

    private static void costReport() {
        if (costTicks == 0L && costScenes == 0L) {
            return;
        }
        costFold(C_RACE, C_CARS);
        StringBuilder line = new StringBuilder();
        for (int f = 0; f < ALL.length; f++) {
            line.setLength(0);
            for (int k = 0; k < C_KINDS; k++) {
                long sum = costSum[f * C_KINDS + k];
                if (sum == 0L) {
                    continue;
                }
                long times = k <= C_AFTER ? costTicks : costScenes;
                line.append(line.length() == 0 ? "" : "; ").append(COST_NAME[k]).append(' ')
                        .append(String.format(java.util.Locale.ROOT, "%.3f ms (worst %.2f, %d over 2 ms)",
                                sum / 1e6 / Math.max(1L, times), costWorst[f * C_KINDS + k] / 1e6,
                                costLong[f * C_KINDS + k]));
            }
            if (line.length() > 0) {
                HLogger.info("[extras] cost of " + ALL[f].id() + ": " + line + (costItems[f] > 0
                        ? ", " + costItems[f] / Math.max(1L, costScenes) + " items a scene" : ""));
            }
        }
        HLogger.info(String.format(java.util.Locale.ROOT, "[extras] cost: %d ticks, %d scenes drawn; the extras' "
                + "drawing %.3f ms a scene, worst %.2f ms", costTicks, costScenes,
                sceneSum / 1e6 / Math.max(1L, costScenes), sceneWorst / 1e6));
        java.util.Arrays.fill(costSum, 0L);
        java.util.Arrays.fill(costWorst, 0L);
        java.util.Arrays.fill(costLong, 0L);
        java.util.Arrays.fill(costItems, 0L);
        costTicks = 0L;
        costScenes = 0L;
        sceneSum = 0L;
        sceneWorst = 0L;
    }

    /** True if feature {@code id} exists (its switch is shown). */
    public static boolean registered(String id) {
        for (Feature f : ALL) {
            if (f.id().equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** True if some feature is on in the race being played: the game then fills the draw queue. */
    public static boolean anyActive() {
        return activeCount > 0;
    }

    private static int switchedVersion = -1;
    private static boolean switchedOn;

    /** True if some feature's switch is on (it runs in the next race, or now if it only changes the look), or a race extra plays. */
    public static boolean anySwitchedOn() {
        if (raceAny) {
            return true;
        }
        int v = FeatureSettings.version();
        if (v != switchedVersion) {
            switchedVersion = v;
            switchedOn = false;
            for (Feature f : ALL) {
                switchedOn |= f.playsInRaces() && FeatureSettings.on(f.id());
            }
        }
        return switchedOn;
    }

    /** True if feature {@code id} is on in the race being played. */
    public static boolean active(String id) {
        for (int f = 0; f < ALL.length; f++) {
            if (active[f] && ALL[f].id().equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** The game's own things an extra may use ({@link GameHooks}); each does nothing until the game hands them in. */
    public static GameHooks hooks() {
        return hooks;
    }

    /** The game hands in its own things, once. */
    public static void setHooks(GameHooks h) {
        hooks = h;
    }

    /* ------------------------------------------------------- race extras */

    /**
     * While a recording plays back, the race extras it was recorded with
     * ({@link #raceIds}): its races play with those, whatever the switches.
     * Null goes back to the switches.
     */
    public static void playRecorded(String ids) {
        recorded = ids;
    }

    /**
     * A stage has loaded for a race started from {@code seed}: the race
     * extras whose switches are on (or the recording's) are set up and play
     * in it to its end.
     */
    public static void raceStarting(RaceTick race, long seed) {
        raceAny = false;
        Craters.RACE.clear();
        Craters.SEEN.clear();
        for (int f = 0; f < ALL.length; f++) {
            Feature feature = ALL[f];
            raceFailed[f] = false;
            racePlays[f] = feature.changesRaces() && feature.playsInRaces()
                    && (recorded != null ? listed(recorded, feature.id()) : FeatureSettings.on(feature.id()));
            if (racePlays[f]) {
                raceAny = true;
                try {
                    feature.raceSetUp(race, seed);
                } catch (RuntimeException e) {
                    raceFail(f, e);
                }
            }
        }
    }

    /** True if a race extra plays in this race: its state is part of the race's. */
    public static boolean raceExtras() {
        return raceAny;
    }

    /** True if race extra {@code feature} plays in this race. */
    public static boolean racePlays(Feature feature) {
        if (!raceAny) {
            return false; // none plays (raceStarting sets the two together)
        }
        for (int f = 0; f < ALL.length; f++) {
            if (ALL[f] == feature) {
                return racePlays[f];
            }
        }
        return false;
    }

    /** The race extras playing in this race, ids comma-separated ("" for none), as a recording keeps them. */
    public static String raceIds() {
        StringBuilder b = new StringBuilder();
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                b.append(b.length() == 0 ? "" : ",").append(ALL[f].id());
            }
        }
        return b.toString();
    }

    /**
     * The cosine a car's way of travel is worked out from, from its wheels:
     * held to -1 to 1 in a race with a race extra (by the rule of
     * {@link #HEADING}), {@code cos} itself in a classic race. The game's own
     * rounding takes it just past -1 for many speeds of a car going exactly
     * along -z, which then came out going the opposite way: the camera swung
     * round, and after a landing the car backed up.
     */
    public static double raceTravelCos(double cos) {
        return raceAny && rule(HEADING) ? Math.max(-1D, Math.min(1D, cos)) : cos;
    }

    /** Every race extra's id, as {@link #playRecorded} takes them: for the checks. */
    static String[] everyRaceId() {
        int n = 0;
        String[] ids = new String[ALL.length];
        for (Feature f : ALL) {
            if (f.changesRaces() && f.playsInRaces()) {
                ids[n++] = f.id();
            }
        }
        return java.util.Arrays.copyOf(ids, n);
    }

    /** True if a race extra has failed in this race (and is called out in the log): for the checks. */
    static boolean raceFailedAny() {
        for (boolean failed : raceFailed) {
            if (failed) {
                return true;
            }
        }
        return false;
    }

    /** One tick of the race proper, after every car has driven: inside the race tick, run-ahead's too. */
    public static void raceTick(RaceTick race) {
        if (!raceAny) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                long from = COST ? System.nanoTime() : 0L;
                try {
                    ALL[f].raceTick(race);
                } catch (RuntimeException e) {
                    raceFail(f, e);
                }
                if (COST) {
                    cost(f, C_RACE, from);
                }
            }
        }
    }

    /** Saves, restores or visits every race extra's state, in a fixed order; nothing without one. */
    public static void syncRace(RaceInts state) {
        if (!raceAny) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                ALL[f].sync(state);
            }
        }
        Craters.RACE.sync(state); // dug by the extras' explosions
    }

    /**
     * The heading a computer driver at {@code (x, z)} takes when it wants
     * {@code aim}: round the nearest crater in its way
     * ({@link Craters#around}); {@code aim} itself without one.
     */
    public static int raceAim(float x, float z, int aim) {
        if (!raceAny || Craters.RACE.count() == 0) {
            return aim;
        }
        return Craters.RACE.around(x, z, aim, Craters.wide() ? WIDE_CRATER_LOOK : CRATER_LOOK, CRATER_WIDE);
    }

    /** For the checks: the heading a computer driver takes round the race's craters, as {@link #raceAim} does in a race with a race extra. */
    public static int raceAimCheck(float x, float z, int aim) {
        return Craters.RACE.around(x, z, aim, Craters.wide() ? WIDE_CRATER_LOOK : CRATER_LOOK, CRATER_WIDE);
    }

    /** What the race extras add to car {@code car}'s boost: 0 without one. */
    public static float raceBoost(int car) {
        if (!raceAny) {
            return 0F;
        }
        float add = 0F;
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                add += ALL[f].boost(car);
            }
        }
        return add;
    }

    /** Car {@code car}'s grip as the race extras leave it: {@code grip} itself, untouched, without one. */
    public static float raceGrip(int car, float grip) {
        if (!raceAny) {
            return grip;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                grip *= ALL[f].grip(car);
            }
        }
        return grip;
    }

    /** How far car {@code car} turns this tick ({@link Feature#heldTurn}): {@code turn} without a race extra. */
    public static int raceHeldTurn(int car, int turn, int nose, int path, float speed, boolean air) {
        if (!raceAny) {
            return turn;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                turn = ALL[f].heldTurn(car, turn, nose, path, speed, air);
            }
        }
        return turn;
    }

    /** The degrees more the race extras turn car {@code car} this tick ({@link Feature#turn}): 0 without one. */
    public static int raceTurn(int car, int steer, int steered, boolean bothBrakes, float along, float moving) {
        if (!raceAny) {
            return 0;
        }
        int add = 0;
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                add += ALL[f].turn(car, steer, steered, bothBrakes, along, moving);
            }
        }
        return add;
    }

    /** Two cars' corners touch this tick ({@link Feature#touch}); nothing without a race extra. */
    public static void raceTouch(int car, int wheel, int other, int otherWheel) {
        if (!raceAny) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (racePlays[f]) {
                ALL[f].touch(car, wheel, other, otherWheel);
            }
        }
    }

    /*
     * A race extra that throws keeps playing: switching it off would change
     * the race and the shape of its state in the middle of it. It is logged
     * once a race.
     */
    private static void raceFail(int f, RuntimeException e) {
        if (!raceFailed[f]) {
            raceFailed[f] = true;
            failed("[extras] " + ALL[f].id() + " failed in the race: " + e);
            e.printStackTrace();
        }
    }

    /** True if {@code id} is one of the comma-separated {@code ids}. */
    private static boolean listed(String ids, String id) {
        for (String one : ids.split(",")) {
            if (one.trim().equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    /* -------------------------------------------------------- the stage's air */

    /**
     * While a stage loads: what its file says of its air ({@link StageAir}),
     * {@code what} with the values {@code c}, as the extras whose switches
     * are on change it (the weather greys the sky, brings the fog nearer).
     */
    public static void air(int what, int[] c) {
        for (Feature f : ALL) {
            if (FeatureSettings.on(f.id())) {
                try {
                    f.air(what, c);
                } catch (RuntimeException e) {
                    failed("[extras] " + f.id() + " failed on the stage's air: " + e);
                }
            }
        }
    }

    /* ------------------------------------------------------ the race's look */

    /** A race starts: the features whose switches are on start with it (a race extra if it plays in it). */
    public static void raceStarted(RaceView race) {
        if (racing) {
            raceEnded(race);
        }
        racing = true;
        lastView = race;
        // what the look extras tell each other starts empty, whoever wrote it last race (and if it then failed)
        Weather.raceStarts();
        CarLooks.clear(race.cars);
        // every piece that lands stays, whichever extra threw it (the owner, 2026-12-10)
        Strewn.raceStarts(race);
        java.util.Arrays.fill(broken, false);
        seenVersion = FeatureSettings.version();
        activeCount = 0;
        for (int f = 0; f < ALL.length; f++) {
            active[f] = ALL[f].changesRaces() ? racePlays[f] : FeatureSettings.on(ALL[f].id());
            if (active[f]) {
                activeCount++;
                start(f, race);
            }
        }
        relook();
    }

    /** A real race tick has ended. */
    public static void afterTick(RaceView race) {
        if (!racing) {
            return;
        }
        lastView = race;
        if (seenVersion != FeatureSettings.version()) {
            follow(race);
        }
        Strewn.RACE.safely(() -> Strewn.RACE.tick(race));
        if (activeCount == 0) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (active[f]) {
                long from = COST ? System.nanoTime() : 0L;
                try {
                    ALL[f].afterTick(race);
                } catch (RuntimeException e) {
                    fail(f, e);
                }
                if (COST) {
                    cost(f, C_AFTER, from);
                }
            }
        }
        if (COST) {
            costFold(C_RACE, C_AFTER);
            costTicks++;
        }
    }

    /** A look or sound switch turned during the race: start or stop that feature now. */
    private static void follow(RaceView race) {
        seenVersion = FeatureSettings.version();
        for (int f = 0; f < ALL.length; f++) {
            Feature feature = ALL[f];
            if (feature.changesRaces() || broken[f]) {
                continue;
            }
            boolean on = FeatureSettings.on(feature.id());
            if (on && !active[f]) {
                active[f] = true;
                activeCount++;
                start(f, race);
            } else if (!on && active[f]) {
                stop(f, race);
            }
        }
        relook();
    }

    /** The race has ended or been left. */
    public static void raceEnded(RaceView race) {
        if (!racing) {
            return;
        }
        racing = false;
        if (COST) {
            costReport();
        }
        for (int f = 0; f < ALL.length; f++) {
            if (active[f]) {
                stop(f, race != null ? race : lastView);
            }
        }
        activeCount = 0;
        Strewn.raceEnds();
        relook();
    }

    /** The race in play ended (the game left it), if one was. */
    public static void leftRace() {
        raceEnded(lastView);
    }

    /** The race in play was won or lost, its highlight next: see {@link Feature#raceFinished}. */
    public static void raceFinished() {
        if (!racing) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (active[f]) {
                try {
                    ALL[f].raceFinished(lastView);
                } catch (RuntimeException e) {
                    fail(f, e);
                }
            }
        }
    }

    /** A tick of a replay of the race has played: see {@link Feature#replayTick}. */
    public static void replayTick() {
        if (!racing) {
            return;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (active[f]) {
                try {
                    ALL[f].replayTick();
                } catch (RuntimeException e) {
                    fail(f, e);
                }
            }
        }
    }

    /** Whether item {@code item} of feature {@code feature} moves on the replay's clock: {@link Feature#movesInReplays}. */
    public static boolean movesInReplays(int feature, int item) {
        return feature < ALL.length && active[feature] && ALL[feature].movesInReplays(item);
    }

    /** Asks every feature that is on what it draws in this frame. */
    public static void queue(DrawQueue queue) {
        if (COST) { // a new scene: the one before is summed up
            long scene = costFold(C_QUEUE, C_CARS);
            sceneSum += scene;
            sceneWorst = Math.max(sceneWorst, scene);
            costScenes++;
        }
        for (int f = 0; f < ALL.length; f++) {
            if (active[f]) {
                queue.owner(f);
                long from = COST ? System.nanoTime() : 0L;
                try {
                    ALL[f].queue(queue);
                } catch (RuntimeException e) {
                    fail(f, e);
                }
                if (COST) {
                    cost(f, C_QUEUE, from);
                }
            }
        }
        if (racing) { // after every extra: the pieces lie over their marks, craters and snow
            queue.owner(STREWN);
            Strewn.RACE.safely(() -> Strewn.RACE.queue(queue));
        }
    }

    /** The owner number of the pieces that stay ({@link Strewn}), after every extra's. */
    private static final int STREWN = ALL.length;

    /** How many extras there are, and the id of the one at {@code feature} in the list (for tests that name them). */
    public static int count() {
        return ALL.length;
    }

    /** See {@link #count()}. */
    public static String idAt(int feature) {
        return ALL[feature].id();
    }

    /** Draws item {@code item} of feature {@code feature}. */
    public static void draw(int feature, int item, Canvas canvas) {
        if (feature == STREWN) {
            Strewn.RACE.safely(() -> Strewn.RACE.draw(canvas, item));
            return;
        }
        if (!active[feature]) {
            return;
        }
        long from = COST ? System.nanoTime() : 0L;
        try {
            ALL[feature].draw(canvas, item);
        } catch (RuntimeException e) {
            fail(feature, e);
        }
        if (COST) {
            cost(feature, C_DRAW, from);
            costItems[feature]++;
        }
    }

    /** {@link CarLook#color} of each feature that recolours the cars, one after the other; a feature that throws is switched off. */
    public static int carColor(int car, int plane, int rgb) {
        lamp = -1;
        for (int k = 0; k < lookCount; k++) {
            CarLook l = looks[k];
            long from = COST ? System.nanoTime() : 0L;
            try {
                rgb = l.color(car, plane, rgb);
                if (lamp < 0) {
                    lamp = l.lamp();
                }
            } catch (RuntimeException e) {
                fail(lookOwners[k], e);
                return rgb;
            }
            if (COST) {
                cost(lookOwners[k], C_CARS, from);
            }
        }
        return rgb;
    }

    /** After {@link #carColor}: the lamp of the first look that lit or darkened one. */
    private static int lamp = -1;

    /** {@link CarLook#lamp} after {@link #carColor}; -1 when no feature recolours the cars. */
    public static int carLamp() {
        return lookCount == 0 ? -1 : lamp;
    }

    /**
     * {@link CarLook#bend} of each feature that reshapes the cars, each
     * given what the one before made of the corners; false when none does
     * (or one threw, and is off).
     */
    public static boolean carBend(int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX, int[] outY,
            int[] outZ) {
        boolean bent = false;
        for (int k = 0; k < lookCount; k++) {
            long from = COST ? System.nanoTime() : 0L;
            try {
                if (!bent) {
                    bent = looks[k].bend(car, plane, x, y, z, n, outX, outY, outZ);
                } else {
                    chain(outX, outY, outZ, n);
                    looks[k].bend(car, plane, chainX, chainY, chainZ, n, outX, outY, outZ);
                }
            } catch (RuntimeException e) {
                fail(lookOwners[k], e);
                return bent;
            }
            if (COST) {
                cost(lookOwners[k], C_CARS, from);
            }
        }
        return bent;
    }

    /** The corners one feature moved, kept for the next to move on from. */
    private static void chain(int[] x, int[] y, int[] z, int n) {
        if (chainX.length < n) {
            chainX = new int[n];
            chainY = new int[n];
            chainZ = new int[n];
        }
        System.arraycopy(x, 0, chainX, 0, n);
        System.arraycopy(y, 0, chainY, 0, n);
        System.arraycopy(z, 0, chainZ, 0, n);
    }

    /** True while a feature changes how the cars' own polygons are drawn ({@link CarLook}). */
    public static boolean carLooks() {
        return lookCount > 0;
    }

    /** {@link CarLook#onPlane} of each; a feature that throws is switched off. */
    public static void carOnPlane(int car, int plane, int rgb, Canvas canvas) {
        for (int k = 0; k < lookCount; k++) {
            long from = COST ? System.nanoTime() : 0L;
            try {
                looks[k].onPlane(car, plane, rgb, canvas);
            } catch (RuntimeException e) {
                fail(lookOwners[k], e);
                return;
            }
            if (COST) {
                cost(lookOwners[k], C_CARS, from);
            }
        }
    }

    /** True while a feature draws the cars' bodies elsewhere ({@link CarBody}): the game asks it for their polygons. */
    public static boolean carBodies() {
        return bodyCount > 0;
    }

    /**
     * True if the last {@link #carBody} moved its polygon with a feature that
     * bends it for each frame (the springs): a kept scene then keeps the
     * corners {@link #carBodyForFrames} gives and bends them itself.
     */
    public static boolean bodyBentEachFrame() {
        return bentEachFrame;
    }

    /**
     * Car {@code car}'s body polygon as the features that do not bend it for
     * each frame move it (a car's own quirk), for a kept scene to bend on the
     * springs for each frame: true and the corners in {@code outX, outY,
     * outZ}, or false if none moves it (the model's corners). After a
     * {@link #carBody} that {@link #bodyBentEachFrame}.
     */
    public static boolean carBodyForFrames(int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX,
            int[] outY, int[] outZ) {
        boolean moved = false;
        for (int k = 0; k < bodyCount; k++) {
            CarBody b = bodies[k];
            if (b.bendsEachFrame()) {
                continue;
            }
            try {
                moved |= move(b, car, plane, x, y, z, n, outX, outY, outZ, moved);
            } catch (RuntimeException e) {
                fail(bodyOwners[k], e);
                return false;
            }
        }
        return moved;
    }

    /**
     * {@link CarBody#body} of each feature that moves the cars' bodies, each given what the one before made of
     * the corners; false when none does (or the first threw, and is off).
     */
    public static boolean carBody(int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX, int[] outY,
            int[] outZ) {
        bentEachFrame = false;
        boolean moved = false;
        for (int k = 0; k < bodyCount; k++) {
            CarBody b = bodies[k];
            long from = COST ? System.nanoTime() : 0L;
            boolean movedNow;
            try {
                movedNow = move(b, car, plane, x, y, z, n, outX, outY, outZ, moved);
            } catch (RuntimeException e) {
                fail(bodyOwners[k], e);
                return moved;
            }
            if (COST) {
                cost(bodyOwners[k], C_CARS, from);
            }
            bentEachFrame |= movedNow && b.bendsEachFrame();
            moved |= movedNow;
        }
        return moved;
    }

    /**
     * {@code b} moves the body polygon: from the model's corners, or with {@code chained} from what the
     * features before it made of them (into the same {@code out} arrays). True if it moved them.
     */
    private static boolean move(CarBody b, int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX,
            int[] outY, int[] outZ, boolean chained) {
        if (!chained) {
            return b.body(car, plane, x, y, z, n, outX, outY, outZ);
        }
        chain(outX, outY, outZ, n);
        return b.body(car, plane, chainX, chainY, chainZ, n, outX, outY, outZ);
    }

    /** Finds the features on now that recolour the cars and move their bodies, if any. */
    private static void relook() {
        lookCount = 0;
        bodyCount = 0;
        for (int f = 0; f < ALL.length; f++) {
            if (active[f] && ALL[f] instanceof CarLook l) {
                looks[lookCount] = l;
                lookOwners[lookCount++] = f;
            }
            if (active[f] && ALL[f] instanceof CarBody b) {
                bodies[bodyCount] = b;
                bodyOwners[bodyCount++] = f;
            }
        }
    }

    private static void start(int f, RaceView race) {
        try {
            ALL[f].raceStarted(race);
        } catch (RuntimeException e) {
            fail(f, e);
        }
    }

    private static void stop(int f, RaceView race) {
        active[f] = false;
        activeCount--;
        try {
            ALL[f].raceEnded(race);
        } catch (RuntimeException e) {
            failed("[extras] " + ALL[f].id() + " failed ending the race: " + e);
        }
    }

    /** Times an extra has failed (thrown) since the game started, and the log's line on the last. */
    private static int failures;
    private static String lastFailure = "";

    /** How many times an extra has failed since the game started: a verify run reports each race one failed in. */
    public static int failures() {
        return failures;
    }

    /** The log's line on the last time an extra failed. */
    public static String lastFailure() {
        return lastFailure;
    }

    private static void failed(String line) {
        failures++;
        lastFailure = line;
        HLogger.error(line);
    }

    private static void fail(int f, RuntimeException e) {
        // where it failed goes in the log too: the game has no console to print a stack trace to
        StringBuilder where = new StringBuilder();
        StackTraceElement[] stack = e.getStackTrace();
        for (int k = 0; k < stack.length && k < 6; k++) {
            where.append(k == 0 ? " at " : " < ").append(stack[k].getClassName().replace("nfm.lit.", "")).append('.')
                    .append(stack[k].getMethodName()).append(':').append(stack[k].getLineNumber());
        }
        failed("[extras] " + ALL[f].id() + " failed and is off for this race: " + e + where);
        e.printStackTrace();
        broken[f] = true;
        if (active[f]) {
            active[f] = false;
            activeCount--;
        }
        relook();
    }
}
