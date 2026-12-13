package nfm.lit;

import java.awt.Graphics2D;
import nfm.lit.audio.SoundManager;
import nfm.lit.features.StageAir;
import nfm.lit.features.CarShape;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Features;
import nfm.lit.features.RaceView;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.GameHooks;
import nfm.lit.features.RaceTick;
import nfm.lit.features.enginesound.EngineSound;
import nfm.lit.features.handling.Chassis;
import nfm.lit.features.handling.HandlingFeature;
import nfm.lit.features.helmetcam.HelmetCam;
import nfm.lit.features.powerups.PowerupsFeature;

/**
 * Where the game meets its extras ({@link Features}): the race copied into a
 * {@link RaceView} after each real tick, the hits of the tick, and the
 * extras' drawing merged into the scene's back-to-front order. Each hook in
 * the game is one line; with every extra off each costs a check.
 * <p>
 * The race's classes are package-private here, so the extras, in their own
 * packages, only ever see the copy. Game thread only.
 */
final class FeatureBridge {

    /** How near the ground a wheel's lowest point is when it touches it. */
    private static final float CONTACT = 8F;
    private static final float DEGREES = (float) (Math.PI / 180D);

    private static final RaceView view = new RaceView();
    private static final DrawQueue queue = new DrawQueue();
    private static final FeatureCanvas canvas = new FeatureCanvas();
    private static final DrawQueue.Drawer DRAWER = FeatureBridge::drawItem;

    /** A stage was loaded: the race starts with its first tick. */
    private static boolean starting;
    /** True while a scene's objects are drawn with the extras in them. */
    static boolean drawing;
    /** True while run-ahead's tick ahead is drawn (renderAheadScene): there the last real tick is at share 0. */
    static boolean ahead;
    /**
     * True from a tick of a replay of the race (the instant replay, the highlight as it ends) until the
     * race's next real tick: the extras are drawn standing as the race's last tick left them, all but
     * what moves on the replay's clock ({@link nfm.lit.features.Feature#movesInReplays}).
     */
    private static boolean replaying;
    private static int cars;

    /*
     * The cars' own polygons, recoloured and reshaped by an extra while one
     * is on (Features.carLook): ContO says which race car and polygon it
     * draws, Plane asks for the colour and, for a bent wheel, the corners.
     */
    /** The race car whose polygons are being drawn ({@link ContO#carSlot}), or -1. */
    static int lookCar = -1;
    /** True during the unseen draw step of a race tick (GameSparker.drawSimulationStep): nothing of it is shown. */
    static boolean stepDraw;
    /** Which of its polygons. */
    static int lookPlane;
    /** After {@link #look}: -1 lit as the game would, 0 dark, 1 lit as a lamp. */
    static int lookLamp = -1;
    /** A bent polygon's corners after {@link #bend}. */
    static final int[] bentX = new int[64];
    static final int[] bentY = new int[64];
    static final int[] bentZ = new int[64];

    /* hits of the tick being played, handed over with the view */
    private static int hits;
    private static final int[] hitCar = new int[RaceView.MAX_HITS];
    private static final int[] hitWheel = new int[RaceView.MAX_HITS];
    private static final int[] hitAxis = new int[RaceView.MAX_HITS];
    private static final float[] hitForce = new float[RaceView.MAX_HITS];

    /* every touch of the tick (a wall, another car), the strongest push along each world axis per corner */
    private static final float[] touchX = new float[Precise.MAX_CARS * RaceView.WHEELS];
    /** The tick's rams: who pushed whom, corner to corner, and how hard. */
    private static int rams;
    private static final int[] ramCar = new int[RaceView.MAX_RAMS];
    private static final int[] ramWheel = new int[RaceView.MAX_RAMS];
    private static final int[] ramOther = new int[RaceView.MAX_RAMS];
    private static final int[] ramOtherWheel = new int[RaceView.MAX_RAMS];
    private static final float[] ramPush = new float[RaceView.MAX_RAMS];
    /** The cars that went through a repair hoop in the tick. */
    private static final boolean[] repairedNow = new boolean[Precise.MAX_CARS];
    private static final float[] touchZ = new float[Precise.MAX_CARS * RaceView.WHEELS];

    /* the race extras (powerups): the race itself, read and moved inside the race tick */
    private static final RaceAccess TICK = new RaceAccess();
    /** One car's tyres handed to the suspension handling and back, reused (it keeps nothing between calls). */
    private static final Chassis CHASSIS = new Chassis();
    /** The HUD, for an extra's message line; set when a stage loads. */
    private static GameUi ui;
    /** An extra asked for the white flash after this tick. */
    private static boolean flashWanted;

    static {
        Features.setHooks(new Hooks());
    }

    private FeatureBridge() {
    }

    /* ----------------------------------------------------- the stage's air */

    private static final int[] air = new int[5];
    private static int airSeen;
    /** The Weather setting the stage last loaded was read in: its sky, light and fog are that weather's. */
    static int airWeather;

    /** A stage's file is about to be read. */
    static void airBegin(java.io.File stage) {
        airSeen = 0;
        airWeather = FeatureSettings.get("weather");
        coverRoads = 0;
        coverCars = 0;
        dustCover = 255;
        coverShadow = -1;
        sidesShare = 0;
        sidesTops = 0;
        hillsShare = 0;
        java.util.Arrays.fill(shadowAbove, 0F);
        Medium.shownFade = 1F;
        Medium.shownFogd = 0;
        if (Features.anySwitchedOn()) {
            airNightFile = nightFile(stage);
            air[0] = airNightFile ? 1 : 0;
            Features.air(StageAir.BEGIN, air);
        }
    }

    /** The stage last read says {@code lightson}, as {@link #airBegin} found (read while an extra is on). */
    static boolean airNightFile;

    /** True if stage file {@code stage} says {@code lightson}: a night stage, which night mode leaves as it is. */
    private static boolean nightFile(java.io.File stage) {
        try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(stage))) {
            return in.lines().anyMatch(line -> line.trim().startsWith("lightson"));
        } catch (java.io.IOException | java.io.UncheckedIOException e) {
            return false; // the stage's own read reports it
        }
    }

    /**
     * The stage's file says {@code what} of its air (a {@link StageAir}) on
     * {@code line}, {@code n} numbers after {@code name}: those numbers as
     * the extras leave them (the weather changes them), to be used at once.
     * The fog's start and density stay the file's for the race, which keeps
     * and reads them; what an extra makes of them only drawing sees
     * ({@code Medium.shownFade}, {@code shownFogd}).
     */
    static int[] air(int what, String line, String name, int n) {
        for (int k = 0; k < n; k++) {
            air[k] = Utility.getint(name, line, k);
        }
        airSeen |= 1 << what;
        if (Features.anySwitchedOn()) {
            int file = air[0];
            Features.air(what, air);
            if (what == StageAir.FADE) {
                shownFade(file);
            } else if (what == StageAir.DENSITY) {
                shownDensity(file);
            }
        }
        return air;
    }

    /** The extras made {@code air[0]} of a fog that starts {@code file} off: drawing's share of it, the race's put back. */
    private static void shownFade(int file) {
        int capped = Math.min(8000, file); // as Medium.fadeFrom caps it
        if (air[0] != file && capped > 0) {
            Medium.shownFade = Math.max(0.05F, air[0] / (float) capped);
        }
        air[0] = file;
    }

    private static void shownDensity(int file) {
        if (air[0] != file && air[0] > 0) {
            Medium.shownFogd = air[0];
        }
        air[0] = file;
    }

    /** The stage's file has been read: a stage that says nothing of its fog gets the extras' say on the game's own. */
    static void airEnd() {
        if (!Features.anySwitchedOn()) {
            return;
        }
        if ((airSeen & 1 << StageAir.FADE) == 0) {
            air[0] = Medium.fade[0];
            Features.air(StageAir.FADE, air);
            shownFade(Medium.fade[0]);
        }
        if ((airSeen & 1 << StageAir.DENSITY) == 0) {
            air[0] = Medium.fogd;
            Features.air(StageAir.DENSITY, air);
            shownDensity(Medium.fogd);
        }
        air[0] = Math.round(Medium.fade[0] * Medium.shownFade);
        air[1] = Medium.shownFogd > 0 ? Medium.shownFogd : Medium.fogd;
        Features.air(StageAir.END, air);
        if (nfm.lit.features.night.NightFeature.darkens()) {
            Medium.lightson = true; // night mode: the lamps lit and the stars out, as a night stage's lightson does
        }
    }

    /*
     * What lies on the world's upward faces (the weather: snow, or the wet
     * of rain): its colour and how much of it, 0 to 256, on the stage's
     * pieces and on the cars. Plane.d mixes it into each such polygon's
     * colour before the fog. Zero unless an extra sets it.
     */
    static int coverRoads;
    static int coverCars;
    /** How much of each pixel the game's dust covers, 0 to 255 (ContO): 255 unless an extra sets it. */
    static int dustCover = 255;
    static int coverRed;
    static int coverGreen;
    static int coverBlue;
    /** The colour a shadow takes on the cover (0xRRGGBB as shown), or -1 for the game's own. */
    static int coverShadow = -1;
    /*
     * What the weather makes of the stage's pieces where the cover does not lie, and of its far hills: the colour
     * (0xRRGGBB as shown) and how much of it, 0 to 256. Plane.d mixes it into a piece's face by how little it holds;
     * Medium.drawmountains into the hills. Zero unless an extra sets it.
     */
    static int sidesRgb;
    static int sidesShare;
    /** How much of the sides' grade a face that holds all the cover takes too, 0 to 256. */
    static int sidesTops;
    static int hillsRgb;
    static int hillsShare;
    private static final int[] hill = new int[3];
    private static final int[] covered = new int[3];

    /** A road piece's colour {@code rgb} (red, green, blue) under what lies on it in the weather: itself when nothing does. */
    static int[] covered(int[] rgb) {
        return toward(rgb, coverRed << 16 | coverGreen << 8 | coverBlue, coverRoads, covered);
    }

    private static final int[] dustSky = new int[3];

    /**
     * The sky's share of the game's dust ({@code ContO}) under what lies on the ground in the weather, as much as
     * it lies on the roads: snow thrown up is the snow's colour in the stage's light, not the sky's (a night
     * stage's violet sky made it lavender). The sky itself when nothing lies on the ground.
     */
    static int[] dustSky() {
        return toward(Medium.csky, coverRed << 16 | coverGreen << 8 | coverBlue, coverRoads, dustSky);
    }

    /** A far hill's colour {@code rgb} (red, green, blue) as the weather grades it: itself when no extra does. */
    static int[] hills(int[] rgb) {
        return toward(rgb, hillsRgb, hillsShare, hill);
    }

    /** {@code rgb} (red, green, blue) {@code share}/256 of the way to {@code target} (0xRRGGBB) into {@code out}; {@code rgb} itself at 0. */
    private static int[] toward(int[] rgb, int target, int share, int[] out) {
        if (share == 0) {
            return rgb;
        }
        out[0] = rgb[0] + (((target >> 16 & 0xff) - rgb[0]) * share >> 8);
        out[1] = rgb[1] + (((target >> 8 & 0xff) - rgb[1]) * share >> 8);
        out[2] = rgb[2] + (((target & 0xff) - rgb[2]) * share >> 8);
        return out;
    }

    /** How far over the ground each race car's shadow lies (deep snow), as an extra last said; 0 on the ground. */
    private static final float[] shadowAbove = new float[FramePose.SLOTS];

    /* ------------------------------------------------------------ the race */

    /**
     * A stage has been loaded for a race started from {@code seed};
     * {@code keepsFiles} if the extras may write their files (never in test
     * runs, recording or verifying). The race extras whose switches are on
     * (or the recording's) are set up over the race's own objects, the
     * stage's first {@code objects} of {@code scene}.
     */
    static void stageLoaded(long seed, CheckPoints checkpoints, boolean keepsFiles, Madness[] racers,
            Control[] controls, ContO[] scene, int objects, Trackers trackers, GameUi gameUi) {
        Features.leftRace();
        TICK.use(racers, controls, scene, trackers, checkpoints);
        ui = gameUi;
        replaying = false;
        flashWanted = false;
        Features.raceStarting(TICK, RaceRandom.derive(seed, RaceRandom.STREAM_EXTRAS));
        view.keepsFiles = keepsFiles;
        starting = true;
        clearTick();
        view.seed = seed;
        view.tick = 0;
        view.stage = checkpoints.stage;
        view.stageName = checkpoints.name == null ? "" : checkpoints.name;
        view.groundColor = Medium.cgrnd[0] << 16 | Medium.cgrnd[1] << 8 | Medium.cgrnd[2];
        view.skyColor = Medium.csky[0] << 16 | Medium.csky[1] << 8 | Medium.csky[2];
        view.fogColor = Medium.cfade[0] << 16 | Medium.cfade[1] << 8 | Medium.cfade[2];
        view.lightsOn = Medium.lightson;
        view.pieces = trackers == null ? 0 : trackers.nt;
        if (view.pieceX.length < view.pieces) {
            view.pieceX = new float[view.pieces];
            view.pieceY = new float[view.pieces];
            view.pieceZ = new float[view.pieces];
            view.pieceRadX = new float[view.pieces];
            view.pieceRadY = new float[view.pieces];
            view.pieceRadZ = new float[view.pieces];
            view.pieceXY = new int[view.pieces];
            view.pieceZY = new int[view.pieces];
            view.pieceRgb = new int[view.pieces];
            view.pieceSurface = new int[view.pieces];
        }
        for (int p = 0; p < view.pieces; p++) {
            view.pieceX[p] = trackers.x[p];
            view.pieceY[p] = trackers.y[p];
            view.pieceZ[p] = trackers.z[p];
            view.pieceRadX[p] = trackers.radx[p];
            view.pieceRadY[p] = trackers.rady[p];
            view.pieceRadZ[p] = trackers.radz[p];
            view.pieceXY[p] = trackers.xy[p];
            view.pieceZY[p] = trackers.zy[p];
            view.pieceRgb[p] = trackers.c[p][0] << 16 | trackers.c[p][1] << 8 | trackers.c[p][2];
            view.pieceSurface[p] = trackers.skd[p];
        }
        bumps(scene, objects);
        gates(checkpoints, scene, objects);
    }

    /** The stage's checkpoint gates, for each car's next one (RaceView.nextGate). */
    private static int gateCount;

    /** The checkpoint gates among the stage's points, each as wide and tall as its model ({@code scene}'s object marked with it). */
    private static void gates(CheckPoints checkpoints, ContO[] scene, int objects) {
        int n = checkpoints == null ? 0 : checkpoints.n;
        int most = checkpoints == null ? 0 : checkpoints.nsp;
        gateCount = most;
        view.gates = 0;
        if (view.gateX.length < most) {
            view.gateX = new float[most];
            view.gateY = new float[most];
            view.gateZ = new float[most];
            view.gateAcrossX = new boolean[most];
            view.gateHalf = new float[most];
            view.gateTall = new float[most];
        }
        for (int p = 0; p < n && view.gates < most; p++) {
            if (checkpoints.typ[p] > 0) {
                int g = view.gates++;
                view.gateX[g] = checkpoints.x[p];
                view.gateY[g] = checkpoints.y[p];
                view.gateZ[g] = checkpoints.z[p];
                view.gateAcrossX[g] = checkpoints.typ[p] == 1;
                view.gateHalf[g] = 300F;
                view.gateTall[g] = 300F;
            }
        }
        // each gate's model (marked with its number, 1 for the first): its own extent, across it (its x) and up
        for (int i = 0; scene != null && i < Math.min(objects, scene.length); i++) {
            ContO gate = scene[i];
            int g = gate == null ? -1 : gate.checkpoint - 1;
            if (g < 0 || g >= view.gates) {
                continue;
            }
            float half = 0F;
            float top = Float.MAX_VALUE;
            float foot = -Float.MAX_VALUE;
            for (int k = 0; k < gate.npl; k++) {
                Plane plane = gate.p[k];
                for (int c = 0; c < plane.n; c++) {
                    half = Math.max(half, Math.abs(plane.ox[c]));
                    top = Math.min(top, plane.oy[c]);
                    foot = Math.max(foot, plane.oy[c]);
                }
            }
            if (half > 0F) {
                view.gateY[g] = gate.y + foot;
                view.gateHalf[g] = half;
                view.gateTall[g] = Math.max(60F, foot - top);
            }
        }
    }

    /** The checkpoint gates the stage last loaded has (for the autotest's log). */
    static int gates() {
        return view.gates;
    }

    /** The gate car {@code m} is to pass next, as the game counts it (the one it makes blink), or -1. */
    private static int nextGate(Madness m) {
        return gateCount > 0 && view.gates == gateCount ? m.clear % gateCount : -1;
    }

    /** The raised parts of the stage's flat road pieces among its first {@code objects}, as triangles in the world (RaceView.bumps). */
    private static void bumps(ContO[] scene, int objects) {
        view.bumps = 0;
        for (int i = 0; scene != null && i < Math.min(objects, scene.length); i++) {
            ContO piece = scene[i];
            if (piece == null || !piece.flat()) {
                continue;
            }
            float cos = RadicalMath.cos(piece.xz);
            float sin = RadicalMath.sin(piece.xz);
            for (int k = 0; k < piece.npl; k++) {
                Plane plane = piece.p[k];
                boolean raised = false;
                for (int c = 0; c < plane.n; c++) {
                    raised |= piece.y + plane.oy[c] < Medium.ground - 1;
                }
                // a level piece (the game's flat pieces are never tilted), turned about its middle as Plane.d turns it
                for (int t = 1; raised && t + 1 < plane.n; t++) {
                    if (view.bumpX.length < 3 * view.bumps + 3) {
                        int room = Math.max(96, view.bumpX.length * 2);
                        view.bumpX = java.util.Arrays.copyOf(view.bumpX, room);
                        view.bumpY = java.util.Arrays.copyOf(view.bumpY, room);
                        view.bumpZ = java.util.Arrays.copyOf(view.bumpZ, room);
                    }
                    int at = 3 * view.bumps++;
                    for (int c : new int[] {0, t, t + 1}) {
                        view.bumpX[at] = piece.x + plane.ox[c] * cos - plane.oz[c] * sin;
                        view.bumpY[at] = piece.y + plane.oy[c];
                        view.bumpZ[at++] = piece.z + plane.ox[c] * sin + plane.oz[c] * cos;
                    }
                }
            }
        }
    }

    /** One race tick of the race extras (powerups), after every car drove; run-ahead's and the verifier's too. */
    static void raceTick() {
        Features.raceTick(TICK);
    }

    /** What the race extras add to car {@code car}'s boost this tick: 0 without one. */
    static float raceBoost(int car) {
        return Features.raceBoost(car);
    }

    /** Car {@code car}'s grip this tick as the race extras leave it (nitrous burning lets go sooner): {@code grip} itself without one. */
    static float raceGrip(int car, float grip) {
        return Features.raceGrip(car, grip);
    }

    /** The cosine a car's way of travel is worked out from: held to -1 to 1 with a race extra, {@code cos} itself without. */
    static double raceTravelCos(double cos) {
        return Features.raceTravelCos(cos);
    }

    /** The flat ground's height under a wheel at {@code (x, z)}: 250, lower in a race extra's crater and higher on its lip. */
    static float raceFloor(float x, float z) {
        return nfm.lit.features.Craters.RACE.ground(x, z);
    }

    /** The heading a computer driver at {@code (x, z)} takes for {@code aim}: round a crater in its way, else {@code aim}. */
    static int raceAim(float x, float z, int aim) {
        return Features.raceAim(x, z, aim);
    }

    /** How far car {@code car} turns this tick: the game's own {@code turn} (steering, or in the air its carried-over spin), or a race extra's say. */
    static int raceHeldTurn(int car, int turn, int nose, int path, float speed, boolean air) {
        return Features.raceHeldTurn(car, turn, nose, path, speed, air);
    }

    /**
     * The degrees more the race extras turn car {@code m} this tick, asked
     * as it steers on the ground and has turned {@code steered} degrees by
     * itself (the tailwhip, with both brakes held): 0 without one, and
     * nothing is worked out then.
     */
    static int raceTurn(Madness m, ContO car, Control control, int steered) {
        if (!Features.raceExtras()) {
            return 0;
        }
        float vx = mean(m.scx);
        float vz = mean(m.scz);
        float along = -vx * RadicalMath.sin(car.xz) + vz * RadicalMath.cos(car.xz);
        float moving = (float) StrictMath.sqrt(vx * vx + vz * vz);
        return Features.raceTurn(m.im, car.wxz, steered, control.handb && control.down, along, moving);
    }

    /** Corner {@code wheel} of car {@code car} and corner {@code otherWheel} of car {@code other} touch this tick: for the race extras (the tailwhip). */
    static void raceTouch(int car, int wheel, int other, int otherWheel) {
        Features.raceTouch(car, wheel, other, otherWheel);
    }

    /**
     * Car {@code m}'s tyres this tick, from its grip block on the ground,
     * when the suspension handling plays: its wheels' velocities and heading
     * moved by the springs and tyres ({@link HandlingFeature#tyres}), and the
     * grip the game shows returned. {@code -1F} without it: the game's own
     * grip runs then, and nothing here has been touched.
     */
    static float tyres(Madness m, ContO car, int targetX, int targetY, int targetZ, float grip, int lastHeading,
            boolean stopped, boolean handbrake) {
        if (!HandlingFeature.FEATURE.plays()) {
            return -1F;
        }
        Chassis c = CHASSIS;
        for (int w = 0; w < Chassis.WHEELS; w++) {
            c.vx[w] = m.scx[w];
            c.vy[w] = m.scy[w];
            c.vz[w] = m.scz[w];
            c.keyX[w] = car.keyx[w];
            c.keyZ[w] = car.keyz[w];
        }
        c.targetX = targetX;
        c.targetY = targetY;
        c.targetZ = targetZ;
        c.grip = grip;
        c.bounce = m.stat.bounce;
        c.speed = m.speed;
        c.heading = car.xz;
        c.lastHeading = lastHeading;
        c.pitch = m.pzy;
        c.roll = m.pxy;
        c.stopped = stopped;
        c.handbrake = handbrake;
        float shown = HandlingFeature.FEATURE.tyres(m.im, c);
        if (shown < 0F) {
            return shown;
        }
        for (int w = 0; w < Chassis.WHEELS; w++) {
            m.scx[w] = c.vx[w];
            m.scy[w] = c.vy[w];
            m.scz[w] = c.vz[w];
        }
        car.xz = c.heading;
        return shown;
    }

    /** The mean of a car's four wheels' values (a velocity): the car's own, as it moves as one. */
    private static float mean(float[] v) {
        return (v[0] + v[1] + v[2] + v[3]) / 4F;
    }

    /** True while the suspension handling plays: its springs show the body's lean, so the game's own is left out. */
    static boolean springs() {
        return HandlingFeature.FEATURE.plays();
    }

    /** True once if an extra asked for the white flash since the last call (a blast near a player). */
    static boolean takeFlash() {
        boolean wanted = flashWanted;
        flashWanted = false;
        return wanted;
    }

    /**
     * The game is in {@code phase}: out of the race (results, menus), the race's extras end. The settings
     * opened from the pause menu are still the race: the extras go on behind them ("ALL custom mods seem to
     * stop immediately, when a setting is changed in the settings menu", owner, 2026-12-01).
     */
    static void phase(Phase phase) {
        if (!keepsRace(phase, ui != null && ui.settingsOverRace())) {
            Features.leftRace();
        }
    }

    /**
     * Whether the race's extras go on in {@code phase}: in the race, paused, in its replays (the instant
     * replay, and the highlight the game plays as the race ends: the moment it catches, then the replay
     * round it), while it loads, and in the settings opened over it ({@code settingsOverRace}). Out of the
     * race (the fade to the results, the results, the menus) they end.
     */
    static boolean keepsRace(Phase phase, boolean settingsOverRace) {
        return switch (phase) {
            case INGAME, PAUSEMENU, PAUSETRIGGER, INSTANTREPLAY, NOTENOUGHREPLAYDATA, CAUGHTHIGHLIGHT, GAMEHIGHLIGHT,
                    LOADSTAGE, LOADING, PREGAME, PREGAMEMUSIC, AWAITLOADDISMISSAL, DRAWENVIRONMENT -> true;
            case SETTINGS -> settingsOverRace;
            default -> false;
        };
    }

    /**
     * A tick of a replay of the race has played (the instant replay, the highlight): until the race's next
     * real tick the extras stand as it left them, and what falls on the replay's clock (the weather) falls on.
     */
    static void replayTick() {
        replaying = true;
        Features.replayTick();
    }

    /** The race was won or lost and its highlight comes next: the extras save what they keep from a race now. */
    static void raceFinished() {
        Features.raceFinished();
    }

    /** A hit of {@code force} on car {@code car}'s corner {@code wheel}, along {@code axis} (0 x, 1 y, 2 z). */
    static void hit(int car, int wheel, int axis, float force) {
        if (hits == RaceView.MAX_HITS || !realTick()) {
            return;
        }
        hitCar[hits] = car;
        hitWheel[hits] = wheel;
        hitAxis[hits] = axis;
        hitForce[hits++] = force;
    }

    /**
     * Car {@code car}'s corner {@code wheel} touched a wall or a car, pushed
     * {@code force} along world axis {@code axis} (0 x, 2 z): every touch,
     * however light, as the game measures it before deciding on a hit.
     */
    static void touch(int car, int wheel, int axis, float force) {
        int at = car * RaceView.WHEELS + wheel;
        if (at < 0 || at >= touchX.length || !realTick()) {
            return;
        }
        float[] pushes = axis == 0 ? touchX : touchZ;
        if (Math.abs(force) > Math.abs(pushes[at])) {
            pushes[at] = force;
        }
    }

    /**
     * Car {@code car}'s corner {@code wheel} pushed car {@code other}'s corner {@code otherWheel} by
     * {@code push} units a tick: a ram, as the game works it out between two cars that touch.
     */
    static void ram(int car, int wheel, int other, int otherWheel, float push) {
        if (rams == RaceView.MAX_RAMS || !realTick()) {
            return;
        }
        ramCar[rams] = car;
        ramWheel[rams] = wheel;
        ramOther[rams] = other;
        ramOtherWheel[rams] = otherWheel;
        ramPush[rams++] = push;
    }

    /** Car {@code car} went through a repair hoop this tick: everything about it is fixed. */
    static void repaired(int car) {
        if (car >= 0 && car < repairedNow.length && realTick()) {
            repairedNow[car] = true;
        }
    }

    /**
     * False while run-ahead plays a tick ahead (its sounds are discarded): what that tick hits, touches, rams
     * and repairs is told when the tick is played again for real.
     */
    private static boolean realTick() {
        return !SoundManager.isDiscarding();
    }

    /** Forgets this tick's hits, touches, rams and repairs: the extras were told, or nobody listens. */
    private static void clearTick() {
        hits = 0;
        java.util.Arrays.fill(touchX, 0F);
        java.util.Arrays.fill(touchZ, 0F);
        java.util.Arrays.fill(repairedNow, false);
        rams = 0;
    }

    /** A real race tick has ended: the view is filled and handed to the extras. */
    static void afterTick(Madness[] racers, Control[] controls, ContO[] scene, Trackers trackers, int ticks) {
        replaying = false;
        if (!starting && !Features.anyActive() && !Features.anySwitchedOn()) {
            clearTick();
            return;
        }
        fill(racers, controls, scene, trackers, ticks);
        if (starting) {
            starting = false;
            for (int c = 0; c < cars; c++) {
                ModelShapes.shape(view.shape[c], scene[c]);
            }
            Features.raceStarted(view);
        }
        boolean looking = Features.carLooks() || Features.carBodies(); // recoloured, or bodies on springs
        boolean helmet = HelmetCam.FEATURE.ready(0); // the players' cars say which polygons the eyes see
        for (int c = 0; c < cars; c++) {
            scene[c].carSlot = looking || helmet && c < view.humans ? c : -1;
            scene[c].raceCar = true;
        }
        Features.afterTick(view);
        for (int c = 0; c < cars && c < shadowAbove.length; c++) {
            scene[c].shadowAbove = shadowAbove[c];
        }
        clearTick();
    }

    private static void fill(Madness[] racers, Control[] controls, ContO[] scene, Trackers trackers, int ticks) {
        int n = Math.min(GameFacts.numberOfPlayers, racers.length);
        cars = n;
        nfm.lit.features.Craters.SEEN.copy(nfm.lit.features.Craters.RACE);
        view.fit(n);
        view.cars = n;
        view.humans = GameFacts.humans;
        view.tick = ticks;
        for (int c = 0; c < n; c++) {
            Madness m = racers[c];
            ContO o = scene[c];
            Control k = controls[c];
            view.model[c] = m.cn;
            view.modelName[c] = GameSparker.carModel(m.cn);
            view.x[c] = o.x;
            view.y[c] = o.y;
            view.z[c] = o.z;
            view.xz[c] = o.xz;
            view.xy[c] = o.xy;
            view.zy[c] = o.zy;
            view.steer[c] = o.wxz;
            view.speed[c] = m.speed;
            view.topSpeed[c] = m.stat.swits[2];
            view.vx[c] = mean(m.scx);
            view.vy[c] = mean(m.scy);
            view.vz[c] = mean(m.scz);
            view.damage[c] = m.stat.maxmag > 0 ? Math.min(1F, Math.max(0F, m.hitmag / (float) m.stat.maxmag)) : 0F;
            view.wasted[c] = m.dest;
            view.capsized[c] = m.capsized;
            view.up[c] = k.up;
            view.down[c] = k.down;
            view.left[c] = k.left;
            view.right[c] = k.right;
            view.handbrake[c] = k.handb;
            view.power[c] = m.power;
            int burns = PowerupsFeature.FEATURE.nitrousKind(c);
            view.nitrous[c] = burns > 0;
            view.nitrousDouble[c] = burns > 1;
            view.repaired[c] = c < repairedNow.length && repairedNow[c];
            view.nextGate[c] = nextGate(m);
            view.radius[c] = o.maxR;
            view.wheelDrop[c] = o.grat;
            wheels(c, m, o, trackers);
            if (ticks <= 1) {
                view.airTicks[c] = 0;
            }
            view.airTicks[c] = view.grounded[c] ? 0 : view.airTicks[c] + 1;
        }
        int touched = Math.min(n * RaceView.WHEELS, touchX.length);
        java.util.Arrays.fill(view.touchX, 0F);
        java.util.Arrays.fill(view.touchZ, 0F);
        System.arraycopy(touchX, 0, view.touchX, 0, touched);
        System.arraycopy(touchZ, 0, view.touchZ, 0, touched);
        view.rams = rams;
        System.arraycopy(ramCar, 0, view.ramCar, 0, rams);
        System.arraycopy(ramWheel, 0, view.ramWheel, 0, rams);
        System.arraycopy(ramOther, 0, view.ramOther, 0, rams);
        System.arraycopy(ramOtherWheel, 0, view.ramOtherWheel, 0, rams);
        System.arraycopy(ramPush, 0, view.ramPush, 0, rams);
        view.hits = hits;
        System.arraycopy(hitCar, 0, view.hitCar, 0, hits);
        System.arraycopy(hitWheel, 0, view.hitWheel, 0, hits);
        System.arraycopy(hitAxis, 0, view.hitAxis, 0, hits);
        System.arraycopy(hitForce, 0, view.hitForce, 0, hits);
    }

    /** Car {@code c}'s wheels: where each meets the ground, whether it touches, what it is on and how it slides. */
    private static void wheels(int c, Madness m, ContO o, Trackers t) {
        float sinR = (float) Math.sin(o.xy * DEGREES);
        float cosR = (float) Math.cos(o.xy * DEGREES);
        float sinP = (float) Math.sin(o.zy * DEGREES);
        float cosP = (float) Math.cos(o.zy * DEGREES);
        float sinY = (float) Math.sin(o.xz * DEGREES);
        float cosY = (float) Math.cos(o.xz * DEGREES);
        // the heading, as the game drives the car: (-sin, cos) of its yaw, tilted by its pitch
        float hx = -sinY * cosP;
        float hy = -sinP;
        float hz = cosY * cosP;
        float rx = cosY;
        float rz = sinY;
        boolean any = false;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            float x = o.keyx[w];
            float y = o.grat;
            float z = o.keyz[w];
            float x1 = x * cosR - y * sinR; // roll
            float y1 = x * sinR + y * cosR;
            float y2 = y1 * cosP - z * sinP; // pitch
            float z2 = y1 * sinP + z * cosP;
            float x3 = x1 * cosY - z2 * sinY; // yaw
            float z3 = x1 * sinY + z2 * cosY;
            float wx = o.x + x3;
            float wy = o.y + y2;
            float wz = o.z + z3;
            view.keyX[at] = o.keyx[w];
            view.keyZ[at] = o.keyz[w];
            view.wheelX[at] = wx;
            view.wheelY[at] = wy;
            view.wheelZ[at] = wz;
            float ground = nfm.lit.features.Craters.SEEN.ground(wx, wz); // the flat ground, or a crater's
            boolean sloped = false;
            int surface = 1; // off every piece: the stage's own ground, as the game has it
            int rgb = view.groundColor;
            for (int p : TrackGrid.of(t).at(wx, wz)) { // every piece that holds the wheel, in the stage's order
                if (Math.abs(wx - t.x[p]) >= t.radx[p] || Math.abs(wz - t.z[p]) >= t.radz[p]
                        || Math.abs(t.zy[p]) == 90 || Math.abs(t.xy[p]) == 90) {
                    continue;
                }
                surface = t.skd[p];
                rgb = t.c[p][0] << 16 | t.c[p][1] << 8 | t.c[p][2];
                if (wy < t.y[p] - t.rady[p] - CONTACT || wy > t.y[p] + t.rady[p]) {
                    continue;
                }
                if (t.xy[p] == 0 && t.zy[p] == 0) {
                    if (t.y[p] != 250) {
                        ground = Math.min(ground, t.y[p]);
                    }
                } else {
                    sloped = true;
                }
            }
            boolean touching = m.wtouch && (sloped || wy > ground - CONTACT);
            view.contact[at] = touching;
            view.onRamp[at] = touching && sloped;
            view.surface[at] = surface;
            view.groundRgb[at] = rgb & 0xffffff;
            any |= touching;
            float vx = m.scx[w];
            float vy = m.scy[w];
            float vz = m.scz[w];
            view.wheelVX[at] = vx;
            view.wheelVZ[at] = vz;
            view.slipSide[at] = vx * rx + vz * rz;
            view.slipLong[at] = m.speed - (vx * hx + vy * hy + vz * hz);
        }
        view.grounded[c] = any;
    }

    /* ------------------------------------------------ the car select */

    private static final RaceView showView = new RaceView();
    private static final CarShape showShape = new CarShape();
    private static final ContO[] showScene = new ContO[1];
    private static ContO shownModel;

    /**
     * The car select draws car model {@code car} ({@code model}, where it
     * stands): what the damage extra fits every car with. Before the car is
     * drawn ({@code over} false) the car is fitted; after it ({@code over}
     * true) come the wipers. Nothing with the extra off.
     */
    static void showroom(Graphics2D g, ContO model, int car, boolean over) {
        if (car < 0 || model == null || !FeatureSettings.on(nfm.lit.features.realism.RealismFeature.ID)) {
            return;
        }
        nfm.lit.features.realism.RealismFeature damage = nfm.lit.features.realism.RealismFeature.FEATURE;
        try {
            if (over) {
                FeatureCanvas c = showCanvas;
                c.begin(g, 1F, 1F, showScene, 1);
                c.startItem();
                damage.showroomWipers(c);
                c.endItem();
                c.end();
                return;
            }
            if (shownModel != model) {
                shownModel = model;
                ModelShapes.shape(showShape, model);
                showView.fit(1);
                showView.cars = 1;
                showView.shape[0] = showShape;
            }
            showView.modelName[0] = GameSparker.carModel(car);
            showView.wheelDrop[0] = model.grat;
            showView.x[0] = model.x;
            showView.y[0] = model.y;
            showView.z[0] = model.z;
            showView.xz[0] = model.xz;
            showView.xy[0] = model.xy;
            showView.zy[0] = model.zy;
            showScene[0] = model;
            Precise.cameraAngles(); // the menu's camera: the race's last is no longer it
            damage.showroomFits(showView, Medium.x + Medium.cx, Medium.y + Medium.cy, Medium.z);
        } catch (RuntimeException e) {
            fallk.logmaster.HLogger.error("[extras] the car select's car could not be fitted: " + e);
        } finally {
            if (over) {
                showScene[0] = null;
            }
        }
    }

    private static final FeatureCanvas showCanvas = new FeatureCanvas();

    /** The colour {@link #lookCar}'s polygon {@link #lookPlane} is drawn in (Plane.d, before the fog); sets {@link #lookLamp}. */
    static int look(int red, int green, int blue) {
        int rgb = Features.carColor(lookCar, lookPlane, red << 16 | green << 8 | blue);
        lookLamp = Features.carLamp();
        return rgb;
    }

    /**
     * The colour {@link #lookCar}'s polygon {@link #lookPlane} was just
     * drawn in (0xRRGGBB), or -1 if the game left it out: {@code Plane.d}
     * sets it, the car's drawing loop reads it and puts it back to -1.
     */
    static int lookDrawn = -1;

    /** After {@link #lookCar}'s polygon {@link #lookPlane} was drawn: the extras draw on it (a wheel's openings). */
    static void onPlane() {
        int rgb = lookDrawn;
        lookDrawn = -1;
        if (!drawing || !Features.carLooks()) {
            return;
        }
        canvas.startItem();
        Features.carOnPlane(lookCar, lookPlane, rgb, canvas);
        canvas.endItem();
    }

    /** True if {@link #lookCar}'s polygon {@link #lookPlane} is drawn from other corners, then in {@link #bentX} etc. */
    static boolean bend(int[] x, int[] y, int[] z, int n, int wheelTurn, int wheelSpin) {
        nfm.lit.features.CarLooks.spin = wheelSpin;
        nfm.lit.features.CarLooks.turn = wheelTurn;
        nfm.lit.features.CarLooks.baked = false;
        boolean bent = n <= bentX.length && Features.carBend(lookCar, lookPlane, x, y, z, n, bentX, bentY, bentZ);
        bentBaked = bent && nfm.lit.features.CarLooks.baked;
        return bent;
    }

    /** After {@link #bend}: the corners in {@link #bentX} are already spun and steered (CarLooks.baked), so the game turns them no more. */
    static boolean bentBaked;

    /** As {@link #bend}, for a polygon of {@link #lookCar}'s body (not a wheel's): drawn on its springs. */
    static boolean body(int[] x, int[] y, int[] z, int n) {
        return n <= bentX.length && Features.carBody(lookCar, lookPlane, x, y, z, n, bentX, bentY, bentZ);
    }

    /** The corners {@link #body} last gave, before the springs, for a kept scene: its own {@link #framesX} or the model's. */
    static int[] framesX;
    static int[] framesY;
    static int[] framesZ;
    private static int[] keptX = new int[64];
    private static int[] keptY = new int[64];
    private static int[] keptZ = new int[64];

    /**
     * True if the polygon {@link #body} last moved is bent on the springs for
     * each frame: {@link #framesX}, {@link #framesY}, {@link #framesZ} are
     * then its corners as a car's own quirk leaves them (EL KING's cab, Kool
     * Kat's tail), before the springs, for the kept scene to bend.
     */
    static boolean bodyForFrames(int[] x, int[] y, int[] z, int n) {
        if (!Features.bodyBentEachFrame()) {
            return false;
        }
        if (keptX.length < n) {
            keptX = new int[n];
            keptY = new int[n];
            keptZ = new int[n];
        }
        boolean moved = Features.carBodyForFrames(lookCar, lookPlane, x, y, z, n, keptX, keptY, keptZ);
        framesX = moved ? keptX : x;
        framesY = moved ? keptY : y;
        framesZ = moved ? keptZ : z;
        return true;
    }

    private static final float[] poseScratch = new float[3];

    /**
     * Car {@code car}'s body on its springs after the tick before the last real one and after the last, into
     * {@code span}'s start and end for slot {@code slot}: zeros where the suspension handling does not play.
     */
    static void bodyPose(int car, int slot, PoseSpan span) {
        HandlingFeature h = HandlingFeature.FEATURE;
        boolean plays = springs();
        for (int end = 0; end < 2; end++) {
            float[][] into = end == 0 ? span.bodyStart : span.bodyEnd;
            if (plays && h.pose(car, end == 1, poseScratch)) {
                into[0][slot] = poseScratch[0];
                into[1][slot] = poseScratch[1];
                into[2][slot] = poseScratch[2];
            } else {
                into[0][slot] = into[1][slot] = into[2][slot] = 0F;
            }
        }
    }

    /** The height of car {@link #lookCar}'s axles, which its body on springs turns about. */
    static float bodyAxle() {
        return axleOf(lookCar);
    }

    /** The height of car {@code car}'s axles, which its body on springs turns about (0 where the springs do not play). */
    static float axleOf(int car) {
        return HandlingFeature.FEATURE.axle(car);
    }

    /**
     * Corners of car {@code car}'s body that an extra draws on it, bent on the springs as this frame shows the
     * body, into {@code outX, outY, outZ}: false if the body stands straight (the corners are as given).
     */
    static boolean bendBody(int car, float[] x, float[] y, float[] z, int n, float[] outX, float[] outY,
            float[] outZ) {
        return HandlingFeature.FEATURE.bend(car, x, y, z, n, outX, outY, outZ);
    }

    /* ----------------------------------------------------- the helmet cam */

    /** The player whose frame is being drawn from the helmet cam, or -1: their car's polygons by the eyes are left out. */
    static int helmetFrame = -1;
    /** The player whose frame is being drawn (0, or 1 for split screen's second pane). */
    static int framePlayer;
    private static final double[] helmetPlace = new double[5];

    /**
     * The view after {@code view} (0 chase, 1 around, 2 watch) with the
     * helmet cam {@code helmet} on the view key, as {@code view << 1 | helmet}:
     * the helmet cam comes after watch while its extra is on, then the chase
     * view again. With the helmet the race's own view is the chase view.
     */
    static int changeView(int view, boolean helmet) {
        boolean extra = FeatureSettings.on(HelmetCam.ID);
        if (helmet) {
            return extra ? 0 : 1 << 1; // switched off while shown: as from the chase view
        }
        if (view == 2 && extra) {
            return 1;
        }
        return ((view + 1) % 3) << 1;
    }

    /** True if a race starts in the helmet cam: a test run's {@code -Dnfm.helmetview=on}, with the extra on. */
    static boolean helmetAtStart() {
        String v = System.getProperty("nfm.helmetview");
        return ("on".equalsIgnoreCase(v) || "true".equalsIgnoreCase(v)) && FeatureSettings.on(HelmetCam.ID);
    }

    /** True if player {@code player} has a head in this race (the helmet cam is on). */
    static boolean helmetReady(int player) {
        return HelmetCam.FEATURE.ready(player);
    }

    /**
     * Player {@code player}'s helmet camera on their car posed {@code x ...
     * zy}, the head as after the tick before ({@code before}) or the last
     * one: the camera as Medium holds it into {@code into} (whole values)
     * and how far past each it really is into {@code fraction}.
     */
    static void helmetCamera(int player, boolean before, int x, int y, int z, int xz, int xy, int zy, int lookback,
            int[] into, float[] fraction) {
        double[] at = helmetPlace;
        HelmetCam.FEATURE.camera(player, before, x, y, z, xz, xy, zy, lookback, Medium.cx, Medium.cy, Medium.cz, at);
        for (int k = 0; k < 5; k++) {
            long whole = Math.round(at[k]);
            into[k] = (int) whole;
            fraction[k] = (float) (at[k] - whole);
        }
    }

    /** True if {@link #lookCar}'s polygon {@link #lookPlane} is left out of a helmet frame (behind or by the eyes). */
    static boolean hidden() {
        return helmetFrame >= 0 && lookCar == helmetFrame && !HelmetCam.FEATURE.shows(helmetFrame, lookPlane);
    }

    /** How dark player {@code player}'s helmet view is at its edges, 0 to 1, {@code share} of the way from the tick before. */
    static float helmetVignette(int player, float share) {
        return HelmetCam.FEATURE.vignette(player, share);
    }

    /* ------------------------------------------ the rebuilt engine sound */

    /**
     * Into the 3D sound's car {@code c}, about to be published after the
     * extras' tick: whether the rebuilt engine sound plays it, and its
     * wheels' skids (none in a replay, which keeps the cars' places but not
     * their slides).
     */
    static void soundCar(int c, nfm.lit.audio.Sound3D.Car car, boolean replay) {
        EngineSound sound = EngineSound.FEATURE;
        car.rebuilt = sound.plays();
        if (car.rebuilt && !replay) {
            sound.skids(c, car);
        }
        car.hum = replay ? 0 : PowerupsFeature.FEATURE.hum(c); // the powerup the car holds hums
        // the damage heard under the engine: a broken exhaust, an engine short of oil
        nfm.lit.features.realism.RealismFeature damage = nfm.lit.features.realism.RealismFeature.FEATURE;
        car.rasp = replay ? 0F : damage.rasp(c);
        car.harsh = replay ? 0F : damage.harsh(c);
        car.raspPitch = damage.raspPitch(c);
        // nitrous burning: one of four sounds, by one or two at once and by the ground or the air
        int burns = replay ? 0 : PowerupsFeature.FEATURE.nitrousKind(c);
        car.nitro = burns == 0 ? 0 : (burns - 1) * 2 + (car.grounded ? 1 : 2);
        // its tyres on the wet road or in the snow, as fast as it rolls there
        nfm.lit.features.weather.WeatherFeature weather = nfm.lit.features.weather.WeatherFeature.FEATURE;
        car.tyres = weather.tyres();
        car.tyreRoll = weather.tyreRoll(c); // none in a replay (WeatherFeature.replayTick)
    }

    /* ------------------------------------------------------------- drawing */

    /**
     * The scene's objects are about to be drawn into {@code target},
     * {@code share} of the way between the ticks shown: the extras say what
     * they draw in it.
     */
    static void beginScene(Graphics2D target, float share, ContO[] scene) {
        drawing = false;
        if (!Features.anyActive()) {
            return;
        }
        frameScene = scene;
        queue.cars(view);
        float frameShare = Math.max(0F, Math.min(1F, share));
        queue.begin(Medium.x + Medium.cx + Precise.camX, Medium.y + Medium.cy + Precise.camY,
                Medium.z + Precise.camZ, view.tick, ahead ? 1F : frameShare, frameShare);
        queue.ahead(ahead);
        queue.view(framePlayer, Medium.xz + Precise.camXZ, Medium.zy + Precise.camZY,
                (Medium.w - Medium.iw) / (float) Math.max(1, Medium.h - Medium.ih));
        // as far as the picture and the margin kept about it reach, at the focus the camera has now (a split race
        // keeps the stage select's fly-round's)
        queue.reach(((Medium.w - Medium.iw) / 2F + Medium.cullX) / Math.max(1, Medium.focus_point));
        HelmetCam.FEATURE.drawingFor(helmetFrame); // from the helmet: its dashboard
        Features.queue(queue);
        if (queue.isEmpty() && !Features.carLooks()) { // a car look draws on the cars' own polygons, queue or not
            return;
        }
        queue.sort();
        canvas.begin(target, share, ahead ? 0F : 1F, scene, cars);
        canvas.still(replaying);
        drawing = true;
    }

    /**
     * True while the card's scene is recorded and a crater dug in the race
     * reaches within {@code r} of {@code (x, z)}: the flat ground's own
     * polygons there are recorded as marks, so they hide nothing of the
     * crater's bowl below them (they can hide only what is below the ground).
     */
    static boolean holeNear(float x, float z, float r) {
        return Precise.recorder != null && nfm.lit.features.Craters.SEEN.count() > 0
                && nfm.lit.features.Craters.SEEN.near(x, z, r);
    }

    /** Before the game draws object {@code index} ({@code o}), last measured {@code dist} away. */
    static void beforeObject(int dist, int index, ContO o) {
        queue.before(dist, o.flat(), DRAWER);
        if (index < cars) {
            withinDepth = queue.within(index);
        }
    }

    /** After the game drew object {@code index} ({@code o}). */
    static void afterObject(int index, ContO o) {
        withinDepth = DrawQueue.NONE;
        if (index < cars && o.dist != 0) {
            queue.after(index, DRAWER);
        }
    }

    /** The scene of the frame being drawn, for {@link Hooks#polygonDepth}. */
    private static ContO[] frameScene = new ContO[0];

    /**
     * While a car's polygons are drawn, farthest first: how far from the
     * eye the farthest thing is that an extra draws within the car and that
     * is not drawn yet ({@link DrawQueue#within}), or {@link DrawQueue#NONE}.
     * The car's loop draws it ({@link #drawWithin}) before the first polygon
     * that is no farther.
     */
    static int withinDepth = DrawQueue.NONE;

    /** Draws the farthest thing left within the car being drawn; {@link #withinDepth} becomes the next one's. */
    static void drawWithin() {
        withinDepth = drawing ? queue.withinNext(DRAWER) : DrawQueue.NONE;
    }

    /** After the game's last object. */
    static void endObjects() {
        queue.end(DRAWER);
    }

    /** The scene is drawn. */
    static void endScene() {
        if (drawing) {
            drawing = false;
            canvas.end();
        }
    }

    private static void drawItem(int feature, int item) {
        canvas.startItem();
        canvas.tag(feature, item);
        boolean clocked = replaying && Features.movesInReplays(feature, item);
        if (clocked) {
            canvas.still(false); // it falls on with the replay's clock
        }
        Features.draw(feature, item, canvas);
        if (clocked) {
            canvas.still(true);
        }
        canvas.endItem();
    }

    /* ------------------------------------------------- the race extras */

    /**
     * The race itself as a race extra reads and moves it, inside the race
     * tick ({@link RaceTick}): the cars' physics, models and keys, the
     * checkpoints and the track's collision boxes. It holds only the
     * references, which a stage load sets, so it is no state of its own:
     * run-ahead and the verifier find nothing here to save.
     */
    private static final class RaceAccess implements RaceTick {
        private Madness[] racers = new Madness[0];
        private Control[] controls = new Control[0];
        private ContO[] scene = new ContO[0];
        private Trackers trackers;
        private CheckPoints checkpoints;

        void use(Madness[] racers, Control[] controls, ContO[] scene, Trackers trackers, CheckPoints checkpoints) {
            this.racers = racers;
            this.controls = controls;
            this.scene = scene;
            this.trackers = trackers;
            this.checkpoints = checkpoints;
        }

        @Override
        public int cars() {
            return Math.min(GameFacts.numberOfPlayers, racers.length);
        }

        @Override
        public int humans() {
            return GameFacts.humans;
        }

        @Override
        public float x(int car) {
            return scene[car].x;
        }

        @Override
        public float y(int car) {
            return scene[car].y;
        }

        @Override
        public float z(int car) {
            return scene[car].z;
        }

        @Override
        public int yaw(int car) {
            return scene[car].xz;
        }

        @Override
        public int pitch(int car) {
            return racers[car].pzy;
        }

        @Override
        public int roll(int car) {
            return racers[car].pxy;
        }

        @Override
        public float speed(int car) {
            return racers[car].speed;
        }

        @Override
        public float topSpeed(int car) {
            return racers[car].stat.swits[2];
        }

        @Override
        public float vx(int car) {
            return mean(racers[car].scx);
        }

        @Override
        public float vy(int car) {
            return mean(racers[car].scy);
        }

        @Override
        public float vz(int car) {
            return mean(racers[car].scz);
        }

        @Override
        public int radius(int car) {
            return scene[car].maxR;
        }

        @Override
        public int wheelDrop(int car) {
            return scene[car].grat;
        }

        @Override
        public float wheelX(int car, int wheel) {
            ContO o = scene[car];
            return o.x + o.keyx[wheel] * RadicalMath.cos(o.xz) - o.keyz[wheel] * RadicalMath.sin(o.xz);
        }

        @Override
        public float wheelZ(int car, int wheel) {
            ContO o = scene[car];
            return o.z + o.keyx[wheel] * RadicalMath.sin(o.xz) + o.keyz[wheel] * RadicalMath.cos(o.xz);
        }

        @Override
        public boolean rearWheel(int car, int wheel) {
            return scene[car].keyz[wheel] < 0;
        }

        @Override
        public void turn(int car, int degrees) {
            scene[car].xz += degrees;
        }

        @Override
        public boolean grounded(int car) {
            return racers[car].mtouch;
        }

        @Override
        public boolean wasted(int car) {
            return racers[car].dest;
        }

        @Override
        public boolean throttle(int car) {
            return controls[car].up;
        }

        @Override
        public boolean steering(int car) {
            return controls[car].left || controls[car].right;
        }

        @Override
        public boolean useKey(int car) {
            return car < GameFacts.humans && controls[car].power;
        }

        @Override
        public int place(int car) {
            return checkpoints.pos[car];
        }

        @Override
        public int points() {
            return checkpoints.n;
        }

        @Override
        public float pointX(int point) {
            return checkpoints.x[point];
        }

        @Override
        public float pointY(int point) {
            return checkpoints.y[point];
        }

        @Override
        public float pointZ(int point) {
            return checkpoints.z[point];
        }

        @Override
        public int pointKind(int point) {
            return checkpoints.typ[point];
        }

        @Override
        public float ground(float x, float y, float z) {
            float ground = 250F;
            Trackers t = trackers;
            if (t == null) {
                return ground;
            }
            for (int p : TrackGrid.of(t).at(x, z)) { // every piece that holds the point
                if (t.xy[p] != 0 || t.zy[p] != 0 || t.y[p] == 250 || t.y[p] < y
                        || Math.abs(x - t.x[p]) >= t.radx[p] || Math.abs(z - t.z[p]) >= t.radz[p]) {
                    continue; // a wall, a slope, the flat ground, above the point or beside it
                }
                ground = Math.min(ground, t.y[p]);
            }
            return ground == 250F ? nfm.lit.features.Craters.RACE.ground(x, z) : ground;
        }

        @Override
        public float clearOfPieces(float x, float z, float within) {
            Trackers t = trackers;
            float least = within;
            for (int p = 0; t != null && p < t.nt; p++) {
                if (t.xy[p] == 0 && t.zy[p] == 0 && t.y[p] == 250) {
                    continue; // a road on the flat ground: a crater is dug into it
                }
                float dx = Math.max(0F, Math.abs(x - t.x[p]) - t.radx[p]);
                float dz = Math.max(0F, Math.abs(z - t.z[p]) - t.radz[p]);
                if (dx < least && dz < least) {
                    least = Math.min(least, (float) StrictMath.sqrt(dx * dx + dz * dz));
                }
            }
            return least;
        }

        @Override
        public void push(int car, int wheel, float vx, float vy, float vz) {
            Madness m = racers[car];
            m.scx[wheel] += vx;
            m.scy[wheel] += vy;
            m.scz[wheel] += vz;
        }

        @Override
        public void damage(int car, int wheel, float share) {
            Madness m = racers[car];
            float force = share * m.stat.maxmag;
            m.hitmag += (int) force;
            m.shakedam = (int) Math.max(m.shakedam, Math.min(250F, force));
            hit(car, wheel, 1, force); // the extras' damage looks see it as a hit from below
        }
    }

    /** The game's own things the extras' look and sound use ({@link GameHooks}), after real ticks only. */
    private static final class Hooks implements GameHooks {
        /** Classic sound's clips of the extras, played straight, so the game's own sound commands stay as they were. */
        private final java.util.Map<String, nfm.lit.audio.SoundClipUnthreaded> classic = new java.util.HashMap<>();

        @Override
        public int polygonDepth(int car, int plane) {
            ContO[] scene = frameScene;
            if (car < 0 || car >= scene.length || scene[car] == null || plane < 0 || plane >= scene[car].npl) {
                return 0;
            }
            return scene[car].p[plane].av;
        }

        @Override
        public void say(int player, String text) {
            GameUi u = ui;
            if (u != null && player < GameFacts.humans) {
                u.extraSay(player, text);
            }
        }

        @Override
        public void flash() {
            flashWanted = true;
        }

        @Override
        public void rumble(int player, float force) {
            if (!SoundManager.isDiscarding()) {
                Gamepads.hit(SplitRace.active == null ? -1 : player, force);
            }
        }

        @Override
        public String carName(int car) {
            GameUi u = ui;
            return u != null && car >= 0 && car < u.sc.length && u.sc[car] >= 0 && u.sc[car] < u.names.length
                    ? u.names[u.sc[car]] : GameHooks.super.carName(car);
        }

        @Override
        public String useKey(int player) {
            if (SplitRace.active != null) {
                // by its place among the split keys, not KeyBindings' number: that one is past the table's end
                // (the owner's split race of 2026-11-27: a pickup's text failed and powerups went off for the race)
                int action = SplitKeys.indexOf(KeyBindings.USE_POWERUP);
                return action < 0 || player < 0 || player >= SplitKeys.PLAYERS ? ""
                        : SplitKeys.name(SplitKeys.key(player, action, 0));
            }
            return KeyBindings.name(KeyBindings.key(KeyBindings.USE_POWERUP, 0));
        }

        @Override
        public boolean sound3d() {
            return nfm.lit.audio.Sound3D.isActive();
        }

        @Override
        public void classic(int player, String clip, int command) {
            GameUi u = ui;
            nfm.lit.audio.SoundClipUnthreaded c = classic.get(clip);
            if (c == null || u == null || SoundManager.isSilenced() || SoundManager.isDiscarding()) {
                return;
            }
            if (command == STOP) {
                c.stop();
            } else if (!u.mutes && !nfm.lit.audio.Sound3D.isActive()) {
                if (command == LOOP) {
                    c.loop();
                } else {
                    c.play();
                }
            }
        }

        @Override
        public void ground(int rgb, int patches) {
            Medium.setGround(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff);
            if (patches >= 0) {
                Medium.setPolys(patches >> 16 & 0xff, patches >> 8 & 0xff, patches & 0xff);
            }
        }

        @Override
        public void cover(int rgb, float roads, float cars) {
            coverRed = rgb >> 16 & 0xff;
            coverGreen = rgb >> 8 & 0xff;
            coverBlue = rgb & 0xff;
            coverRoads = Math.max(0, Math.min(256, Math.round(roads * 256F)));
            coverCars = Math.max(0, Math.min(256, Math.round(cars * 256F)));
        }

        @Override
        public void dust(float cover) {
            dustCover = Math.max(0, Math.min(255, Math.round(cover * 255F)));
        }

        @Override
        public void grade(int sides, float sidesBy, float tops, int hills, float hillsBy) {
            sidesRgb = sides & 0xffffff;
            sidesShare = Math.max(0, Math.min(256, Math.round(sidesBy * 256F)));
            sidesTops = Math.max(0, Math.min(256, Math.round(tops * 256F)));
            hillsRgb = hills & 0xffffff;
            hillsShare = Math.max(0, Math.min(256, Math.round(hillsBy * 256F)));
        }

        @Override
        public void shadow(int rgb) {
            coverShadow = rgb < 0 ? -1 : rgb & 0xffffff;
        }

        @Override
        public void shadowLift(int car, float above) {
            if (car < 0) {
                java.util.Arrays.fill(shadowAbove, 0F);
            } else if (car < shadowAbove.length) {
                shadowAbove[car] = Math.max(0F, above);
            }
        }

        @Override
        public void bed(int slot, String clip, float gain, float pitch) {
            if (!SoundManager.isDiscarding()) {
                nfm.lit.audio.Sound3D.bed(slot, clip, gain, pitch);
            }
        }

        @Override
        public void classicClip(String name, short[] pcm, int rate) {
            if (!SoundManager.isSilenced() && !classic.containsKey(name)) {
                classic.put(name, new nfm.lit.audio.SoundClipUnthreaded(wav(pcm, rate)));
            }
        }

        /** 16-bit mono samples as a WAV file, as the game's own clips are read. */
        private static byte[] wav(short[] pcm, int rate) {
            int bytes = pcm.length * 2;
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.put("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(36 + bytes);
            b.put("WAVEfmt ".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(16);
            b.putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2).putShort((short) 2)
                    .putShort((short) 16);
            b.put("data".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(bytes);
            for (short v : pcm) {
                b.putShort(v);
            }
            return b.array();
        }
    }
}
