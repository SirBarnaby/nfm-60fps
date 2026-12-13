package nfm.lit;

import nfm.lit.features.StageAir;
import java.util.Arrays;
import fallk.logmaster.HLogger;
import nfm.lit.audio.BASSLoader;
import nfm.lit.audio.SoundManager;
import nfm.lit.features.customgame.CustomGame;
import nfm.lit.features.customgame.CustomGameCheck;
import nfm.lit.features.customgame.CustomGameTest;
import nfm.lit.features.customgame.StaggeredStart;
import nfm.lit.gpu.GpuDisplay;
import nfm.lit.gpu.NativeWindow;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import javax.imageio.ImageIO;
import java.io.*;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * GameSparker brings everything together.
 *
 * @author Kaffeinated, Omar Waly
 */
public class GameSparker extends Panel implements Runnable {
    /**
    *
    */

    /**
     * get os name / type
     */
    public static final String OPERATING_SYSTEM = System.getProperty("os.name").toLowerCase();
    public static final boolean IS_UNIX = OPERATING_SYSTEM.indexOf("nix") == 0 || OPERATING_SYSTEM.indexOf("nux") == 0;
    public static final boolean IS_WINDOWS = OPERATING_SYSTEM.indexOf("win") == 0;
    public static final boolean IS_MAC = OPERATING_SYSTEM.indexOf("mac") == 0;
    /**
     * get os bit
     */
    public static final String IS_64_BIT = System.getProperty("sun.arch.data.model").equals("64") ? "64" : "32";
    /**
     * uh help
     */
    public static final String WORKING_DIRECTORY = ".";
    /**
     * Developer mode. Opens the in-game console on the main menu and enables the
     * frame-time overlay. Can be turned off with -Dnfm.debug=false.
     */
    public static final boolean DEBUG = Boolean.parseBoolean(System.getProperty("nfm.debug", "true"));

    private static final long serialVersionUID = -34048182014310663L;

    private static final String[] carModels = {
            "2000tornados", "formula7", "canyenaro", "lescrab", "nimi", "maxrevenge", "leadoxide", "koolkat", "drifter",
            "policecops", "mustang", "king", "audir8", "masheen", "radicalone", "drmonster"
    };

    /** Car model {@code cn}'s file name (such as {@code radicalone}), or "" if there is none. */
    static String carModel(int cn) {
        return cn >= 0 && cn < carModels.length ? carModels[cn] : "";
    }

    private static final String[] trackModels = {
            "road", "froad", "twister2", "twister1", "turn", "offroad", "bumproad", "offturn", "nroad", "nturn",
            "roblend", "noblend", "rnblend", "roadend", "offroadend", "hpground", "ramp30", "cramp35", "dramp15",
            "dhilo15", "slide10", "takeoff", "sramp22", "offbump", "offramp", "sofframp", "halfpipe", "spikes", "rail",
            "thewall", "checkpoint", "fixpoint", "offcheckpoint", "sideoff", "bsideoff", "uprise", "riseroad", "sroad",
            "soffroad", "tside", "launchpad", "thenet", "speedramp", "offhill", "slider", "uphill", "roll1", "roll2",
            "roll3", "roll4", "roll5", "roll6", "opile1", "opile2", "aircheckpoint", "tree1", "tree2", "tree3", "tree4",
            "tree5", "tree6", "tree7", "tree8", "cac1", "cac2", "cac3", "8sroad", "8soffroad", "singlewallroad", "thewall2"
    };
    private static final String[] extraModels = {};

    /**
     * false to disable splash
     */
    private static final boolean splashScreenState = true;

    private static final String stageDir = "data/stages/";

    public int stageID = 1;
    public static String stageSubDir = "nfm2/";
    public static String stageName = "";

    public String loadStage = stageDir + stageSubDir + stageID + ".txt";
    public static String loadStageCus;

    /**
     * {@code -Dnfm.autotest.cookies=<file>}: a smoke test (not the live one)
     * saves what the player's game would save into this throwaway archive,
     * where every other test run saves nothing, and reads the extras'
     * settings (the weather among them) back from it when it starts, so a
     * second run shows what the first kept. Every other saved setting is read
     * as in any test run ({@link #pinned}), and the player's own archive is
     * never touched. Null in every other run.
     */
    private static final String TEST_COOKIES = System.getProperty("nfm.autotest") != null
            && !Boolean.getBoolean("nfm.live") ? System.getProperty("nfm.autotest.cookies") : null;
    /**
     * Set directory for temporary creation of cookies (directory is deleted after
     * writing is complete)
     */
    /**
     * Set location for the cookie.radq
     */
    private static final String cookieDirZip = TEST_COOKIES != null ? TEST_COOKIES : "data/cookies.radq";

    private String stageError = "";

    private Graphics2D rd;
    private Graphics sg;
    private Image offImage;
    private Thread gamer;
    private final Control[] u;
    private volatile int mouses; // also clicked by the mouse's thread and the test runs'
    private int xm;
    private int ym;
    private boolean lostfcs;
    private volatile boolean exwist;
    /**
     * The game loop has begun. {@link #exwist} is set from the start until then too, while the game loads, and
     * means the game is closing only after.
     */
    private volatile boolean loopBegun;
    private int nob;
    private int notb;
    private int view;
    /** Player 2's camera in a split-screen race, as {@link #view} is Player 1's. */
    private int view2;
    /**
     * Each player's frames are drawn from the helmet cam (the extra's view
     * after the game's three, see FeatureBridge#changeView): drawing only, the
     * race's own view is then the chase view. Latched with the views.
     */
    private final boolean[] helmetView = new boolean[2];

    /* ------------------------------------------------------------------
     * Frame loop / presentation.
     *
     * The original loop fused simulation and rendering into one pass and paced
     * itself with Thread.sleep(), which on Windows overshoots by up to a timer
     * quantum. Every subsystem downstream (physics, AI, animations, HUD timers)
     * counts loop iterations, so the game ran at roughly 19 ticks per second and
     * the frame rate could not be raised without fast-forwarding the world.
     *
     * The loop now separates the two:
     *   - simulation runs in fixed steps at the legacy cadence (SCENE_TICK_NANOS
     *     during races, replays and highlights, MENU_TICK_NANOS elsewhere)
     *   - the 3D scene is redrawn at the display rate, interpolating car and
     *     camera transforms between the last two simulation states
     *   - the HUD is drawn once per simulation tick into its own layer and
     *     composited on top, so its timers keep the original cadence
     * ------------------------------------------------------------------ */
    /*
     * The original pacer aimed for 10 iterations per 530 ms while a race, replay
     * or highlight was on screen and 10 per 400 ms everywhere else. Those are the
     * cadences every frame-counted timer in the game was tuned against.
     */
    static final long SCENE_TICK_NANOS = 53_000_000L;
    private static final long MENU_TICK_NANOS = 40_000_000L;
    /** With no frame limit the car select's frames between ticks still come at most this often (240 a second). */
    private static final long SELECT_FRAME_LEAST_NANOS = 4_166_667L;
    /**
     * Ticks the loop may run back to back to catch up after a slow frame before it
     * presents again. Keeps the world at real-time speed when drawing is slow.
     */
    private static final int MAX_TICKS_PER_FRAME = 5;
    private static final long MAX_TICK_LAG_NS = 500_000_000L;
    /** The most a frame's placing may count on reaching the screen after it (see Presenter#showNanos). */
    private static final long MAX_SHOW_GUESS_NANOS = 16_000_000L;
    /**
     * How many places after a new kept scene the presenter tells apart in
     * placing frames for the screen (see Presenter#showNanos): the frame that
     * sends the card the scene, the two after it, and the rest.
     */
    private static final int SHOW_PLACES = 4;
    /** A car or camera that moves further than this in one tick was teleported. */
    private static final int TELEPORT_DISTANCE = 2500;
    private static final boolean PROFILE_LOOP = Boolean.getBoolean("nfm.profile");

    /* Frame rate limit: a positive value caps it, these two are special. */
    public static final int FPS_MATCH_DISPLAY = -1;
    public static final int FPS_UNLIMITED = 0;
    /**
     * For G-Sync and FreeSync monitors: vsync on, frames held just under the
     * refresh rate (refresh - refresh^2/3600, 138 at 144 Hz), so they stay
     * inside the variable-refresh range and never queue behind vsync.
     */
    public static final int FPS_VRR = -2;
    public static final int FPS_MIN = 30;
    public static final int FPS_MAX = 1000;
    private static final String FPS_COOKIE = "fpslimit";
    /** The cookie store reads -1 as "missing", so "match display" is saved as 1. */
    private static final int FPS_COOKIE_MATCH_DISPLAY = 1;
    private static final int FPS_COOKIE_VRR = 2;
    private static volatile int fpsLimit = FPS_MATCH_DISPLAY;
    private static volatile boolean fpsLimitChanged;
    /** On battery, frames a second are held to this, 0 for no cap. */
    private static volatile int batteryFps = 60;
    private static volatile boolean batteryFpsChanged;
    private static final String BATTERY_FPS_COOKIE = "batteryfps";
    /* whether the machine was on battery when last asked, and when that was */
    private static volatile boolean onBattery;
    private static volatile long powerCheckedAt;
    /** The battery cap is what holds frames back now, below the display's own rate. */
    private static volatile boolean batteryHolds;
    private static final String RUN_AHEAD_COOKIE = "runahead";
    /**
     * Run-ahead (on unless turned off): race frames show where the race will
     * be one tick from now with the keys held now, instead of where it was
     * one tick ago, which takes a tick (53 ms) off the input lag.
     */
    private static volatile boolean runAhead = true;
    private static volatile boolean runAheadChanged;

    private Image hudImage;
    private Graphics2D hudG;

    /** Objects rendered by the in-game pass: run()'s scene. */
    private ContO[] sceneObjects;
    /** Every loaded model, cars first: a car that is replaced after a crash is copied from here. */
    private ContO[] modelObjects;
    /** Simulation state per car: run()'s drivers. */
    private Madness[] racers;
    private GameUi ui;
    private CheckPoints raceCheckpoints;
    private Record raceRecord;
    private Trackers raceTrackers;

    private final int[] prevCarX = new int[51];
    private final int[] prevCarY = new int[51];
    private final int[] prevCarZ = new int[51];
    private final int[] prevCarXZ = new int[51];
    private final int[] prevCarXY = new int[51];
    private final int[] prevCarZY = new int[51];

    private final int[] savedCarX = new int[51];
    private final int[] savedCarY = new int[51];
    private final int[] savedCarZ = new int[51];
    private final int[] savedCarXZ = new int[51];
    private final int[] savedCarXY = new int[51];
    private final int[] savedCarZY = new int[51];

    /* Wheel steering angle and wheel roll. */
    private final int[] prevCarWXZ = new int[51];
    private final int[] prevCarWZY = new int[51];
    private final int[] savedCarWXZ = new int[51];
    private final int[] savedCarWZY = new int[51];
    /**
     * How many times 45 degrees each car's wheels are drawn on from the
     * game's own wheel roll at the pose before. The game turns its roll back
     * 45 degrees whenever it passes 45 (Madness), which leaves the tyre, an
     * octagon, as it was but turns the hub, a hexagon, back 15 degrees: a
     * wheel drawn rolling between the ticks jumped at the end of every tick
     * the roll came round (the seam probe, 2026-12-04). Between the ticks the
     * wheels roll on instead, and so does a frame at the tick itself (one
     * that came late, or a picture of the tick: the golden frames show the
     * wheels as they are shown). 0 for a car that was replaced or jumped.
     */
    private final int[] prevWheelTurns = new int[51];
    private final int[] wheelTurnsBefore = new int[51];
    /**
     * The object each car slot held when the snapshot was taken. Replays,
     * highlights and car repairs swap in a fresh ContO, which must not be blended
     * with the transform of the object it replaced.
     */
    private final ContO[] prevCarRef = new ContO[51];

    /** The race as it was before a run-ahead tick, put back right after it. */
    private final RaceSnapshot aheadSnapshot = new RaceSnapshot();
    /** Where the cars and the camera will be after the next tick, by the run-ahead tick. */
    private final Poses aheadPoses = new Poses();
    private final Poses nowPoses = new Poses();
    private final Poses prevPoses = new Poses();
    /*
     * The rollback self-test's rewinds (RaceSession.Host.keepDrawing): where the cars and the camera were a tick
     * before, how far each car's wheels had rolled round and the TV and orbit views' ease, when the race was
     * captured.
     */
    private final Poses rewindPoses = new Poses();
    private final int[] rewindWheelTurns = new int[51];
    private float[][] rewindTilt = new float[0][];
    /** Real race ticks so far: a run-ahead tick is good until the next one, or until a key changes. */
    private int raceTicks;
    private boolean aheadValid;
    private int aheadTick;
    private int aheadKeys;
    private long profileAheadNanos;
    private int profileAheads;
    /** The keys the current real tick latched, to check the run-ahead tick against it. */
    private int latchedKeys;
    /** Real ticks that ran with the keys a run-ahead tick used, and how many of them landed elsewhere. */
    private int profileAheadChecked;
    private int profileAheadMissed;

    /**
     * Race ticks the warm-up plays ahead before the first race (see
     * {@link #warmUpWhileLoading}): about as many as the first two seconds of
     * a race run, ticks and run-ahead ticks, before Java has compiled the
     * race's code.
     */
    private static final int WARM_UP_TICKS = 96;
    /**
     * How long {@link #warmUpWhileLoading} may add to the music's loading,
     * once a run, for the first, slowest ticks: most of the warm-up, as the
     * screen before the race may be short and the countdown plays none.
     */
    private static final long WARM_UP_LOADING_NANOS = 500_000_000L;
    /** What {@link #warmUpInSpareTime} leaves of the time before the next tick is due. */
    private static final long WARM_UP_MARGIN_NANOS = 6_000_000L;
    private int warmUpTicksPlayed;
    /** How long the last warm-up tick took: the next one starts only where that much time is spare. */
    private long warmUpLastNanos;
    /* for the log: how long the warm-up ticks took */
    private long warmUpNanos;
    /** The warm-up's ticks when a race last began before it was done, for the log (see {@link #warmUpInSpareTime}). */
    private int warmUpReportedAt;
    /** The warm-up drew this stage's scene for the card once. */
    private boolean sceneWarmedUp;
    /**
     * That scene, until a picture is shown with it drawn behind (see
     * {@link #showOnGpu}). Game thread. Borrowed from {@link Presenter#free}:
     * the presenter neither draws nor waits on it, and {@link #handOverKept},
     * the only other taker of a free scene, gives it up first.
     */
    private Presenter.Kept warmUpKept;

    /** Real back-buffer graphics while a tick draws its overlays into the HUD layer. */
    private Graphics2D sceneGraphics;
    /** Length of the tick that produced the current state, for interpolation. */
    private long currentTickNanos = SCENE_TICK_NANOS;
    private int displayRefreshHz;
    private long displayRefreshCheckedAt;

    private int prevCamX;
    private int prevCamY;
    private int prevCamZ;
    private int prevCamXZ;
    private int prevCamZY;
    /* split screen's Player 2's camera at the last tick, which their pane's frames move from */
    private int prevCam2X;
    private int prevCam2Y;
    private int prevCam2Z;
    private int prevCam2XZ;
    private int prevCam2ZY;
    /**
     * How far each player's camera was drawn turned from the game's own at
     * the last tick, degrees: yaw, then pitch. The TV and orbit views turn
     * and tilt in whole degrees, often only every other tick, which between
     * the ticks showed as a judder at half the tick rate (9.5 Hz, the seam
     * probe, 2026-12-04). Their frames are drawn halfway between each
     * tick's angles and the tick before's, so a whole degree is spread over
     * two ticks; a picture of a whole tick drawn by the game thread (the
     * golden frames) still shows the game's own. The chase view is drawn as
     * the game has it, its smoothing the player's to set (ChaseCamera). One
     * for each player in the race, sized as the race is set up.
     */
    private float[][] prevTilt = new float[1][2];
    private final float[] tiltBefore = new float[2];
    private final float[] tiltTo = new float[2];
    private final int[] tiltCamera = new int[5];
    /* each object's distance from Player 1's camera in a split-screen tick's look at the world, see splitSimulationStep */
    private int[] lookDist = new int[0];
    /* the cars' distances the race reads, both players' looks together, while each player's HUD has its own */
    private final int[] lookOnscreen = new int[51];
    private boolean prevFrameValid;
    /**
     * Target of the per-tick draw step: a graphics context that draws nothing,
     * so drawing costs only the geometry and keeps every side effect. See
     * {@link #drawSimulationStep()}.
     */
    private final Graphics2D stepGraphics = new NullGraphics();
    /** A real tick's poses, handed to the presenter after the tick (Presenter#handOverTick). */
    private final PoseSpan tickSpan = new PoseSpan();
    /** Each scene object's distance from the camera, kept across presented frames. */
    private int[] savedDist = new int[0];

    /** Recording or verifying races, see {@link RaceSession}; null in a normal game. */
    private RaceSession session;
    /** The race's own state that is in no car: its random stream. One for the whole session. */
    private final World world = new World();

    /*
     * Keyboard state as the event thread last saw it. During a race every tick
     * reads the controls once, at its start, so a key that changes in the middle
     * of a tick cannot make the physics and the AI see different input, and a
     * recording stores exactly the input each tick used.
     */
    private final Object inputLock = new Object();

    /** One player's keys as the event thread last saw them (inputLock). */
    private static final class LiveKeys {
        boolean up;
        boolean down;
        boolean left;
        boolean right;
        boolean handb;
        int lookback;
        boolean enter;
        int view;
        /** The helmet cam is chosen (view is then 0, the chase view the race keeps). */
        boolean helmet;
        /** Use powerup is held. */
        boolean power;

        void letGo() {
            up = down = left = right = handb = enter = power = false;
            lookback = 0;
        }
    }

    /** Player 1's keys, and in split screen Player 2's. */
    private final LiveKeys[] live = {new LiveKeys(), new LiveKeys()};
    /** The player whose key last paused (Enter, Escape or Pause), for "Paused by Player 2". */
    private volatile int pausedBy;
    /**
     * Each split-screen player's keys go to their own car: in the race, and
     * while choosing cars. Elsewhere either player's keys move through the
     * menus, as Player 1's.
     */
    private volatile boolean splitSelecting;
    /** The controls are being latched once per tick (a race is running). */
    private boolean latching;

    private boolean pendingWhiteFlash;
    private float renderAlpha = 1F;
    private long tickStartNanos;
    /**
     * When a race's first scene was handed to the presenter, for the run loop
     * to have the next tick due one tick later (see {@link #handOverKept}); 0
     * otherwise.
     */
    private long firstSceneNanos;
    /**
     * The last frame shown was a race's (replays and highlights count), the
     * presenter's or one drawn on this thread: a scene handed over then is
     * not a race's first, even if the presenter stopped for a frame drawn
     * here (a screenshot, a scene that could not be recorded), so the ticks
     * keep their times.
     */
    private boolean raceOnScreen;
    /**
     * The frames shown since the last race frame were all the pause menu's
     * over that race: the race going on after it is the same race, so its
     * first scene keeps the ticks' times as {@link #raceOnScreen} does (the
     * next tick due as before the pause; a key pressed then is in it).
     */
    private boolean racePaused;

    /** Set by the autotest thread; the next race tick jumps to the post-race highlight. */
    private volatile boolean autotestHighlightRequested;
    /** Set by the autotest thread; the next race tick starts repairing the player's car. */
    private volatile boolean autotestRepairRequested;
    /** Set by the autotest thread; the render pass fulfils it with a complete frame. */
    private volatile boolean captureRequested;
    private volatile BufferedImage capturedFrame;
    private volatile BufferedImage capturedWindow;
    /** The window as the graphics card showed it, read back; only when the GPU renderer is on. */
    private volatile BufferedImage capturedGpu;

    /** Draw order of the scene objects in view, see {@link #drawWorldObjects}; grows with the stage. */
    private long[] drawKeys = new long[200];

    /* variables for screen shake */

    private int shaka = 0;
    /** Where the picture sits in the window, and how much it is scaled: set by {@link #paint}. */
    private volatile int apx = 0;
    private volatile int apy = 0;
    private volatile double presentScale = 1D;
    private final FrameScaler frameScaler = new FrameScaler();
    /** Waits between ticks and frames; used only by the game thread. */
    private final PreciseSleep frameSleep = new PreciseSleep();
    private static final String RENDERER_COOKIE = "renderer";
    /**
     * Put frames on screen through the graphics card (on unless turned off):
     * scaling to the window is free there and the frame skips GDI. Falls back
     * to software when the card cannot, see {@link #presentOnGpu}.
     */
    private static volatile boolean gpuRenderer = true;
    private static volatile boolean gpuRendererChanged;
    /** The graphics card could not draw this session; cleared by asking for it again. */
    private static volatile boolean gpuUnavailable;
    private static final String MSAA_COOKIE = "msaa";
    /* models.radq is read again at the main menu after "mods reload" */
    private static volatile boolean modelReloadWanted;
    private static volatile boolean modelsLoaded;

    /**
     * Reads the mods folder and its load order again, and the models with
     * them the next time the game is at the main menu; stages and music are
     * read for every race anyway. Images and sounds need a restart.
     */
    public static String reloadMods() {
        GameFiles.rescan();
        modelReloadWanted = modelsLoaded;
        return GameFiles.describe() + " Models are read again at the main menu; stages and music with the next"
                + " race; images and sounds when the game starts again.";
    }

    public static String describeMods() {
        return GameFiles.describe();
    }
    /** Supersampling, as samples per pixel (2, 4 or 8). */
    private static final String SUPERSAMPLE_COOKIE = "supersamples";
    /** Supersampling as the game first saved it: 2 was twice the width and height, now 4x. */
    private static final String OLD_SUPERSAMPLE_COOKIE = "ssaa";
    /**
     * Supersampling for races drawn on the graphics card, in samples per
     * pixel: 2, 4 or 8 draw the scene with that many times the pixels it is
     * shown with (4: twice the width and height) and average them down, which
     * smooths every edge and line and stops thin outlines shimmering; 1 is off.
     */
    private static volatile int supersample = 1;
    private static volatile boolean supersampleChanged;
    /** How many times the shown size the card last drew a race at across, below 2 when its textures are smaller. */
    private static volatile float supersampleInUse = 1F;
    /**
     * Samples per pixel for races drawn on the graphics card: 1 (off, the
     * game's own hard edges) or 2, 4 or 8, which smooth polygon edges.
     */
    private static volatile int multisample = 1;
    private static volatile boolean multisampleChanged;
    /** Samples per pixel the card last drew a race with: fewer than asked when it does no more. */
    private static volatile int multisampleInUse = 1;
    private static final String DYNAMIC_RESOLUTION_COOKIE = "dynres";
    public static final int DYNAMIC_RESOLUTION_DEFAULT = 50;
    public static final int DYNAMIC_RESOLUTION_MIN = 25;
    /**
     * Dynamic resolution for races drawn on the graphics card: the lowest
     * share of the window's size, in percent, the scene may be drawn at to
     * hold the frame rate when the card cannot keep up; 0 for off.
     */
    private static volatile int dynamicResolution = DYNAMIC_RESOLUTION_DEFAULT;
    private static volatile boolean dynamicResolutionChanged;
    /** Picks the scale races are drawn at; used under {@link #presentLock}. */
    private final nfm.lit.gpu.DynamicResolution resolution = new nfm.lit.gpu.DynamicResolution();
    /** The share of the window's size the card last drew a race at. */
    private static volatile float sceneScaleInUse = 1F;
    /** How long the card took over the last frame, for the profile. */
    private static volatile long gpuFrameNanos;
    /** The time a frame may take, from the frame limit or the display; 0 for no limit. */
    private static volatile long frameBudgetNanos;
    /** How long a closing window waits for the game thread to stop drawing into it. */
    private static final long WINDOW_RELEASE_WAIT_NANOS = 500_000_000L;
    /**
     * Held while the GPU draws into the window, so the window cannot be
     * destroyed under it; guards windowShown and windowGeneration.
     */
    private final Object presentLock = new Object();
    /*
     * The threads other than the presenter waiting to take presentLock. Java's
     * locks are not fair: with no frame limit the presenter holds presentLock
     * for nearly all of every frame and takes it again at once, and kept the
     * game thread out for up to 300 ms at a time, so the race stood still and
     * then jumped several ticks. A thread counts itself here just before it
     * takes the lock and stops the moment it has it (wantPresentLock,
     * gotPresentLock); the presenter lets it in before its next frame
     * (letPresentLockWaitersIn).
     */
    private final java.util.concurrent.atomic.AtomicInteger presentLockWanted =
            new java.util.concurrent.atomic.AtomicInteger();
    /** The longest the presenter waits for others to take presentLock before it draws its frame anyway. */
    private static final long PRESENT_LOCK_COURTESY_NANOS = 20_000_000L;
    private boolean windowShown;
    /** Counts native windows: changes whenever the window is made or destroyed. */
    private int windowGeneration;
    /** The GPU display, used only by the game thread; null while drawing in software. */
    private GpuDisplay gpu;
    private int gpuWindowGeneration;
    /** True while the GPU display owns the window, so the event thread must not paint it. */
    private volatile boolean gpuActive;
    /** Draw races, replays and highlights on the graphics card too, not only put them on screen. */
    private static final boolean GPU_SCENE = !"false".equalsIgnoreCase(System.getProperty("nfm.gpuscene"));
    /** Draw those scenes at the window's resolution rather than the picture's, see {@link #sceneTargetSize}. */
    private static final boolean GPU_SCENE_NATIVE = !"picture".equalsIgnoreCase(System.getProperty("nfm.gpuscene"));
    /** -Dnfm.motiontest=<dir>: write the scene at many points between two ticks, for checking smoothness. */
    private static final String MOTION_TEST = System.getProperty("nfm.motiontest");
    /**
     * -Dnfm.motiontest.seams=<first>-<last> with -Dnfm.motiontest: after
     * every race tick from the first to the last, the scene at
     * -Dnfm.motiontest.steps points (8) between the last two ticks into
     * seam-<tick>.bin, and as the card places it into seamkept-<tick>.bin, so
     * test/seams.py can follow each polygon across the ticks: what jumps,
     * turns sharply, swells and shrinks, or pops where one tick's motion
     * hands over to the next. Done in the tick, so a hidden run and a
     * recorded race (-Dnfm.verify) get every tick however slow it is.
     */
    private static final int[] SEAM_TICKS = seamTicks(System.getProperty("nfm.motiontest.seams"));
    /**
     * -Dnfm.motiontest.seams.ahead=true: the seam probe looks at run-ahead's
     * frames, from the last tick to the tick ahead, as the player's game
     * draws them with run-ahead on: the tick ahead is played before each
     * probed tick's frames (with the controls of the tick just played: a
     * verify run has no live keys) and the kept scene is recorded as for a
     * run-ahead frame. One player's race only.
     */
    private static final boolean SEAM_AHEAD = Boolean.getBoolean("nfm.motiontest.seams.ahead");
    /**
     * -Dnfm.motiontest.order=<first>-<last> with -Dnfm.motiontest: after each
     * race tick in the range, the scene kept for the tick, placed halfway
     * through it as the card places it, with every corner's depth from the
     * camera, into {@code order-<tick>.bin}, for test/order.py's draw-order
     * check (what is drawn over something nearer the camera); {@code golden}
     * instead: at every golden frame of a verify run, the recorded races,
     * into {@code order-<race>-<tick>.bin}.
     */
    private static final String ORDER_PROBE = System.getProperty("nfm.motiontest.order");
    private static final int[] ORDER_TICKS = ORDER_PROBE == null || "golden".equals(ORDER_PROBE) ? null
            : seamTicks(ORDER_PROBE);
    private static final int SEAM_STEPS = Math.max(2, Integer.getInteger("nfm.motiontest.steps", 8));

    private static int[] seamTicks(String range) {
        if (range == null || range.isBlank()) {
            return null;
        }
        String[] ends = range.trim().split("-", 2);
        int first = Integer.parseInt(ends[0].trim());
        return new int[] {first, ends.length > 1 ? Integer.parseInt(ends[1].trim()) : first};
    }
    /**
     * -Dnfm.keptbench=true (developer, software picture only): after each race
     * tick, records the kept scene and makes it ready for the card as the
     * presenter's hand-over does, though nothing shows it, and logs how long
     * each took, so the card's side of a tick can be measured without one.
     */
    private static final boolean KEPT_BENCH = Boolean.getBoolean("nfm.keptbench");
    /**
     * A tick's kept scene is made ready for the card on a thread of its own
     * (see {@link #handOverKept}), while the game thread goes on with the
     * next tick; -Dnfm.cardthread=false makes it ready on the game thread, as
     * before.
     */
    private static final boolean CARD_THREAD = !"false".equalsIgnoreCase(System.getProperty("nfm.cardthread"));
    /**
     * While the player's car is held, the presenter's frames are shown a
     * little behind the race, where every tick has come ({@link PlayOut});
     * -Dnfm.playout=false shows them as in the race, as before.
     */
    private static final boolean PLAY_OUT = !"false".equalsIgnoreCase(System.getProperty("nfm.playout"));
    private java.util.concurrent.ExecutorService cardThread;
    /** The scene being made ready for the card on {@link #cardThread}, null for none. */
    private java.util.concurrent.Future<?> cardJob;
    /** How long the card scene thread took for its last scene, read once {@link #cardJob} is done. */
    private volatile long cardJobNanos;
    private final SceneRecorder benchRecorder = new SceneRecorder();
    private final RetainedScene benchScene = new RetainedScene();
    private final nfm.lit.gpu.ProjectedScene benchProjected = new nfm.lit.gpu.ProjectedScene();
    private final PoseSpan benchSpan = new PoseSpan();
    private int benchCount;
    private long benchRecordNanos;
    private long benchProjectNanos;
    private long benchRecordMost;
    private long benchProjectMost;
    private int motionTestDone;
    /** Records the scene of a frame drawn on the graphics card, see {@link #renderIngameScene}. */
    private final SceneRecorder sceneRecorder = new SceneRecorder();

    /*
     * The scene recorded once per tick and moved to each frame on the
     * graphics card (see RetainedScene). -Dnfm.retained=false draws the
     * whole scene again for every frame instead.
     */
    private static final boolean RETAINED = !"false".equalsIgnoreCase(System.getProperty("nfm.retained"));
    /** Where in the tick the scene is recorded: halfway, so it is never more than half a tick off. */
    private static final float RETAINED_AT = 0.5F;
    /** How far past the picture's sides and its top and bottom the kept scene reaches, in 1280x720 pixels. */
    private static final int RETAINED_MARGIN_X = 480;
    private static final int RETAINED_MARGIN_Y = 270;
    private final SceneRecorder retainedRecorder = new SceneRecorder();
    private final RetainedScene retainedScene = new RetainedScene();
    private final FramePose framePose = new FramePose();
    private final PoseSpan spanScratch = new PoseSpan();
    /* what renderIngameScene records into while a kept scene is recorded */
    private SceneRecorder recordingRecorder;
    private RetainedScene recordingScene;

    /*
     * Races drawn on their own thread (see Presenter): -Dnfm.presenter=false
     * draws every frame on the game thread between the ticks instead.
     */
    private static final boolean PRESENTER = !"false".equalsIgnoreCase(System.getProperty("nfm.presenter"));
    private Presenter presenter;
    /** The kept scene handed to the presenter is out of date: a tick ran since. */
    private boolean keptStale = true;
    private boolean keptAhead;
    /** This tick's scene could not be kept (drawing the card does not do): frames are drawn the whole way. */
    private boolean keptBlocked;
    /** The HUD as the last frame drawn on the game thread showed it. */
    private BufferedImage ownSceneHud;
    /** The kept scene (or split screen's panes) still holds for the frames to come: no tick nor run-ahead since. */
    private boolean retainedValid;
    private boolean retainedAhead;
    /** True while the kept scene is being recorded. */
    private boolean retainedRecording;
    /** The recording the last frame drawn on the graphics card came from. */
    private SceneRecorder shownRecorder = sceneRecorder;
    /** Each split-screen pane's own drawing depths, see PaneDepths. */
    private final PaneDepths[] paneDepths = {new PaneDepths(), new PaneDepths()};
    /** Split screen kept for the tick on the game thread, when the presenter does not draw it; made when needed. */
    private KeptPanes keptPanes;
    /** Where the second split-screen player's camera is, as framePose is the first's. */
    private final FramePose framePose2 = new FramePose();
    /** Where a player's camera was at the last tick: x, y, z, xz, zy. */
    private final int[] cameraFrom = new int[5];
    /** The helmet cam's camera for a frame (see renderScene): at whole values, and how far past them it really is. */
    private final int[] cameraTo = new int[5];
    private final float[] helmetTo = new float[5];
    private final float[] helmetFrom = new float[5];
    /** The helmet cam's own drawing depths per player: its frames look from elsewhere than the race's camera. */
    private final PaneDepths[] helmetDepths = {new PaneDepths(), new PaneDepths()};
    /** Values per player in a frame's vignette (see GpuDisplay#setVignette): x, y, width, height (shares of the race's picture), how dark. */
    private static final int VIGNETTE_VALUES = 5;
    /** How many shades of darkness the software vignette is drawn in. */
    private static final int VIGNETTE_SHADES = 64;
    /** The helmet cam's darkened edges in the frame being drawn on the game thread, a slot per player (0: none). */
    private final float[] frameVignette = new float[2 * VIGNETTE_VALUES];
    /** Those of the last scene the card was given (a kept scene's as recorded), for syncBackBuffer. */
    private final float[] gpuSceneVignette = new float[2 * VIGNETTE_VALUES];
    /** The software vignette's picture, made when first needed, and its shades of darkness. */
    private BufferedImage vignetteImage;
    private final AlphaComposite[] vignetteShades = new AlphaComposite[VIGNETTE_SHADES + 1];

    /**
     * Split screen's two panes kept for a tick (see RetainedScene): each
     * player's recorded on its own from their camera in the pane's own
     * coordinates, then joined into one scene for the card, into which each
     * frame places both players' corners.
     */
    private static final class KeptPanes {
        final SceneRecorder[] recorders = {new SceneRecorder(), new SceneRecorder()};
        final RetainedScene[] scenes = {new RetainedScene(), new RetainedScene()};
        /** Where each pane is in the race's picture, and the poses its player's is drawn between. */
        final Rectangle[] areas = new Rectangle[2];
        final PoseSpan[] spans = {new PoseSpan(), new PoseSpan()};
        /** Where each pane's commands start in {@link #joined}. */
        private final int[] starts = new int[2];
        final SceneRecorder joined = new SceneRecorder();

        /** Both panes recorded: joins them into {@link #joined}. */
        void join() {
            joined.panes(areas, recorders, starts);
        }

        /** Places the first player's pane for {@code first} and the second's for {@code second}. */
        void place(FramePose first, FramePose second) {
            int[] data = joined.list().data();
            scenes[0].realize(first, data, starts[0]);
            scenes[1].realize(second, data, starts[1]);
        }

        /** Places both panes {@code alpha} of the way between their {@link #spans}, the poses put in {@code first}, {@code second}. */
        void place(float alpha, FramePose first, FramePose second) {
            spans[0].at(alpha, first);
            spans[1].at(alpha, second);
            place(first, second);
        }
    }
    /**
     * Names each kept scene for the card (see GpuDisplay#drawScene), so its
     * polygons are cut and its points sent once while it holds: the
     * presenter's and the game thread's from this one count, so the card
     * never takes one for the other. Game thread only.
     */
    private long keptVersion;
    /** The kept scene's version the frame being drawn shows, -1 for a scene recorded for this frame alone. */
    private long gpuSceneVersion = -1L;
    private long profileRecordNanos;
    private int profileRecords;
    /* kept scenes made ready for the graphics card to place, see ProjectedScene */
    private long profileProjectNanos;
    private int profileProjects;
    private long profilePlaceNanos;
    private int profilePlaces;
    /** The frame being drawn goes to the graphics card as a recorded scene. */
    private boolean gpuSceneFrame;
    private boolean gpuSceneFlash;
    /**
     * The back buffer does not hold the last frame, which the graphics card
     * drew: {@link #syncBackBuffer} draws it there before anything reads it.
     */
    private boolean backBufferStale;
    /** The HUD as it was on the last frame the graphics card drew. */
    private BufferedImage gpuSceneHud;
    /** Which HUD {@link #gpuSceneHud} holds, so the card uploads it only when it changed (game thread). */
    private long gpuSceneHudVersion = -1L;
    /* the game thread's own HUD copies, numbered apart from the presenter's kept scenes */
    private long ownHudVersion = 1L << 40;
    private long ownHudTick = -1L;
    /** Ticks run since the start, game thread. */
    private long ticksRun;
    /** The scene read back from the graphics card, at the size it drew it; for tests. */
    private volatile BufferedImage capturedGpuScene;
    /** In HDR, how much each pixel of capturedGpuScene glows. */
    private volatile BufferedImage capturedGlow;

    public static String gameState = "None";
    public static int gameStateID;
    public static int ContosCount;

    public String wallmodel;

    public int noboffset = 10;      //this makes it so IDs are offset correctly, can be modified by stage via idoffset(x)
    public int nobfix = carModels.length - noboffset;

    public boolean reverseYRot = false;

    /**
     * A key went down that the autopilot, a recorded race or a game
     * controller pressed. {@code key} is the key as the game has always
     * numbered it, AWT 1.0's ({@link GameInput#legacyCode}): the character it
     * types, or 1000 and up for the arrows, F keys and the like. These keep
     * the game's own keys, whatever the keyboard's are.
     */
    void pressKey(int key, boolean alt, long age) {
        press(VIRTUAL_KEY | key, key, 0, KeyBindings.legacyAction(key), alt, age);
    }

    /** A key pressed by the autopilot, a recording or a game controller came up; see {@link #pressKey}. */
    void releaseKey(int key, long age) {
        release(VIRTUAL_KEY | key, age);
    }

    /**
     * A game controller's or the autopilot's key for a split-screen player
     * (see {@link #pressKey}): it drives that player's car in the race and
     * while choosing cars, and moves through the menus elsewhere.
     */
    void pressKeyFor(int player, int key, long age) {
        int action = KeyBindings.legacyAction(key);
        boolean own;
        synchronized (inputLock) {
            own = splitPlayers();
        }
        press(VIRTUAL_KEY | player << 24 | key, key, own ? player : 0, action, false, age);
    }

    void releaseKeyFor(int player, int key, long age) {
        release(VIRTUAL_KEY | player << 24 | key, age);
    }

    /** Under {@link #inputLock}: each split-screen player's keys drive their own car now. */
    private boolean splitPlayers() {
        return GameFacts.humans > 1 && (latching || splitSelecting);
    }

    /**
     * A key went down on the keyboard. {@code keyCode} is the key's place
     * ({@link java.awt.event.KeyEvent}'s code), which picks the action from
     * {@link KeyBindings}; {@code legacy} is the key as {@link #pressKey}
     * numbers it, or -1 for Shift, Ctrl and Alt; {@code age} is how long ago
     * Windows saw it, in nanoseconds. Out of a race the arrows always move
     * through the menus, whatever they do in one.
     */
    void pressKeyboard(int keyCode, int id, int legacy, boolean alt, long age) {
        keyboardNanos = System.nanoTime(); // the screens name the keyboard's keys again
        int action;
        int player = 0;
        synchronized (inputLock) {
            boolean own = splitPlayers();
            int arrow = latching || own ? KeyBindings.NONE : KeyBindings.menuArrow(keyCode);
            int split = GameFacts.humans > 1 ? SplitKeys.find(id) : -1;
            if (arrow != KeyBindings.NONE) {
                action = arrow;
            } else if (split >= 0) {
                action = split & 0xFF;
                player = own ? split >> 8 : 0;
            } else {
                action = KeyBindings.action(keyCode);
                if (GameFacts.humans > 1 && action != KeyBindings.PAUSE && action != KeyBindings.MUSIC
                        && action != KeyBindings.SOUNDS) {
                    action = KeyBindings.NONE; // in split screen the players drive with their own keys
                }
            }
        }
        press(id, legacy, player, action, alt, age);
    }

    /** A key came up on the keyboard, by its {@link SplitKeys#id}; see {@link #pressKeyboard}. */
    void releaseKeyboard(int id, long age) {
        release(id, age);
    }

    /* a key pressed by the autopilot, a recording or a controller, told apart from the keyboard's in keysDown */
    private static final int VIRTUAL_KEY = 1 << 30;
    /** The keys down, keyboard and virtual, and the player and action each does, {@code player << 8 | action} (inputLock). */
    private final java.util.Map<Integer, Integer> keysDown = new java.util.HashMap<>();

    /**
     * The cheat code (settings, "A cheat code unlocks everything"): typed on the main menu, it unlocks every
     * stage and car. Its letters do nothing else there, with the game's own keys (no M or N, which mute).
     */
    static final String CHEAT_UNLOCK = "radical";
    /** The last letters typed on the main menu (inputLock). */
    private final StringBuilder typedLetters = new StringBuilder();

    /** A key typed: on the main menu its letter may finish the cheat code. Under inputLock. */
    private void noteTyped(int legacy) {
        GameUi menu = ui;
        if (menu != null && menu.fase == Phase.POSTGAME && Character.toLowerCase(legacy) == 'k') {
            menu.keepRaceAsked = true; // the results: keep this race's replay for good
        }
        if (menu != null && menu.fase == Phase.STAGESELECT && Character.toLowerCase(legacy) == 'k') {
            menu.timePickAsked = true; // the stage select: day or night
        }
        if (menu == null || menu.fase != Phase.MAINMENU || !Character.isLetter(legacy)) {
            typedLetters.setLength(0);
            return;
        }
        typedLetters.append(Character.toLowerCase((char) legacy));
        if (typedLetters.length() > CHEAT_UNLOCK.length()) {
            typedLetters.delete(0, typedLetters.length() - CHEAT_UNLOCK.length());
        }
        if (typedLetters.toString().equals(CHEAT_UNLOCK)) {
            typedLetters.setLength(0);
            menu.unlockAllAsked = true; // the game thread unlocks, on its next menu frame
        }
    }

    /** Unlocks every stage and car and saves it (the cheat code, or the console's unlockall). On the game thread. */
    void unlockEverything() {
        ui.unlocked = GameFacts.numberOfStages;
        savecookie("unlocked", "" + ui.unlocked);
    }

    /** Escape was pressed on a screen it goes back from; the game thread does it on its next tick. */
    private volatile boolean backWanted;

    /**
     * True if Escape goes back a screen where the game is now: the classic menus, where it used to be Enter
     * and so went on instead ("Esc key: should go BACK, not forwards", owner, 2026-12-01). In a race it still
     * pauses, and the settings, split screen's screens and the custom game take it as Back themselves.
     */
    private boolean escapeGoesBack() {
        GameUi menus = ui;
        if (menus == null) {
            return false;
        }
        return switch (menus.fase) {
            case MAINMENU, CARSELECT, INSTRUCTIONS, CREDITS, PAUSEMENU -> true;
            case STAGESELECT -> !SplitRace.on;
            case PREGAME -> true; // the stage loaded, waiting to start: Escape no longer starts the race (escapeBack)
            default -> false;
        };
    }

    private void press(int id, int legacy, int player, int action, boolean alt, long age) {
        if (legacy >= 0 && SettingsScreen.typeKey(legacy)) {
            return; // a size being typed on the settings screen takes every key
        }
        if (legacy == 1010) {
            PerfOverlay.toggle(); // F3 shows and hides the performance overlay
        }
        if (legacy == 1002 || legacy == 1003 || legacy == 9) {
            SettingsScreen.noteTabKey(legacy == 1002 ? -1 : 1); // Page Up, Page Down, Tab: the settings' tabs
        }
        if (exwist) {
            return;
        }
        synchronized (inputLock) {
            noteTyped(legacy);
            boolean fullscreenKey = legacy == GameInput.F11 || legacy == 10 && alt;
            if (fullscreenKey) {
                RunApp.toggleFullscreen();
            } else if (legacy == 27 && escapeGoesBack()) {
                backWanted = true; // the game thread goes back a screen (GameUi.escapeBack)
            } else if (legacy == 10 || legacy == 27) {
                live[player].enter = true;
                pausedBy = player;
            }
            if (legacy == 27) {
                SettingsScreen.noteEscape(); // the settings screen goes back on it
            }
            if (action != KeyBindings.NONE) {
                keysDown.put(id, player << 8 | action);
                LiveKeys keys = live[player];
                switch (action) {
                    case KeyBindings.LOOK_BACK -> keys.lookback = 1;
                    case KeyBindings.LOOK_BACK_OTHER -> keys.lookback = -1;
                    case KeyBindings.CHANGE_VIEW -> {
                        int next = FeatureBridge.changeView(keys.view, keys.helmet);
                        keys.view = next >> 1;
                        keys.helmet = (next & 1) != 0;
                    }
                    case KeyBindings.PAUSE -> {
                        keys.enter = true;
                        pausedBy = player;
                    }
                    default -> heldFromKeys();
                }
            }
            if (!latching) {
                applyLiveKeys();
            }
            // under the lock too: a run-ahead tick puts the controls back as they were
            switch (action) {
                case KeyBindings.MUSIC -> u[0].mutem = !u[0].mutem;
                case KeyBindings.SOUNDS -> u[0].mutes = !u[0].mutes;
                case KeyBindings.ARROW -> u[player].arrace = !u[player].arrace;
                default -> {
                    // driving, looking and pausing are done above
                }
            }
            noteKeys(age);
        }
    }

    private void release(int id, long age) {
        if (exwist) {
            return;
        }
        synchronized (inputLock) {
            Integer down = keysDown.remove(id);
            if (down == null) {
                return;
            }
            int player = down >> 8;
            int action = down & 0xFF;
            if (action == KeyBindings.LOOK_BACK || action == KeyBindings.LOOK_BACK_OTHER) {
                live[player].lookback = keysDown.containsValue(player << 8 | KeyBindings.LOOK_BACK) ? 1
                        : keysDown.containsValue(player << 8 | KeyBindings.LOOK_BACK_OTHER) ? -1 : 0;
            }
            heldFromKeys();
            if (!latching) {
                applyHeldKeys();
            }
            noteKeys(age);
        }
    }

    /** Under {@link #inputLock}: the driving keys held, from every key down (two keys can share an action). */
    private void heldFromKeys() {
        for (LiveKeys keys : live) {
            keys.up = keys.down = keys.left = keys.right = keys.handb = keys.power = false;
        }
        for (int down : keysDown.values()) {
            LiveKeys keys = live[down >> 8];
            int action = down & 0xFF;
            keys.up |= action == KeyBindings.ACCELERATE;
            keys.down |= action == KeyBindings.BRAKE;
            keys.left |= action == KeyBindings.STEER_LEFT;
            keys.right |= action == KeyBindings.STEER_RIGHT;
            keys.handb |= action == KeyBindings.HANDBRAKE;
            keys.power |= action == KeyBindings.USE_POWERUP;
        }
    }

    /* for the profile's key-to-screen readout: when the driving keys or the camera last changed (inputLock) */
    private int keysNoted = -1;
    private long keysChangedNanos;
    /* the change the last real tick and the last run-ahead tick read, game thread */
    private long tickKeysNanos;
    private long aheadKeysNanos;

    /** Under {@link #inputLock}: notes when the keys held changed, {@code age} nanoseconds ago. */
    private void noteKeys(long age) {
        int keys = heldKeys();
        if (keys != keysNoted) {
            keysNoted = keys;
            keysChangedNanos = System.nanoTime() - age;
        }
    }

    /**
     * Copies the keyboard state into the player's controls. Called under
     * {@link #inputLock}: from the event thread directly while no race is
     * running, and once at the start of every race tick otherwise.
     */
    private void applyLiveKeys() {
        applyHeldKeys();
        for (int p = 0; p < live.length; p++) {
            if (live[p].enter) {
                if (p < GameFacts.humans) {
                    u[p].enter = true;
                }
                live[p].enter = false;
            }
        }
        view = live[0].view;
        view2 = live[1].view;
        helmetView[0] = live[0].helmet;
        helmetView[1] = live[1].helmet;
    }

    /** Only the keys held down: a consumed Enter press must not come back on release. */
    private void applyHeldKeys() {
        for (int p = 0; p < GameFacts.humans; p++) {
            Control c = u[p];
            LiveKeys keys = live[p];
            c.up = keys.up;
            c.down = keys.down;
            c.left = keys.left;
            c.right = keys.right;
            c.handb = keys.handb;
            c.lookback = keys.lookback;
            c.power = keys.power && nfm.lit.features.Features.raceExtras(); // a race without extras records the same keys
        }
    }

    /** Start of a race tick: the controls this tick will read. */
    private void latchRaceInput() {
        synchronized (inputLock) {
            latching = true;
            latchedTicks++; // the pads' stick steering decides the next tick's key from here
            latchedKeys = heldKeys();
            tickKeysNanos = keysChangedNanos;
            applyLiveKeys();
        }
    }

    /** Not in a race: keys go straight to the controls again, as the menus expect. */
    private void releaseRaceInput() {
        synchronized (inputLock) {
            if (latching) {
                latching = false;
                applyLiveKeys();
            }
        }
    }

    /**
     * The view each player's race starts in: 0 the chase view, or a test
     * run's {@code -Dnfm.startview=around} (1) or {@code watch} (2), for
     * every player, or one for each, Player 1's first ({@code watch,chase}).
     */
    private static final int[] START_VIEWS = startViews(System.getProperty("nfm.startview", ""));

    private static int[] startViews(String views) {
        String[] each = views.split(",");
        int[] out = new int[each.length];
        for (int p = 0; p < each.length; p++) {
            out[p] = switch (each[p].trim().toLowerCase(java.util.Locale.ROOT)) {
                case "around" -> 1;
                case "watch" -> 2;
                default -> 0;
            };
        }
        return out;
    }

    /** The view player {@code player}'s race starts in ({@link #START_VIEWS}; the last one given for those after it). */
    private static int startView(int player) {
        return START_VIEWS[Math.min(player, START_VIEWS.length - 1)];
    }

    private void resetView() {
        synchronized (inputLock) {
            for (int p = 0; p < live.length; p++) {
                live[p].view = startView(p); // the chase view, unless a test run asks for another
            }
            view = live[0].view;
            view2 = live[1].view;
            boolean helmet = FeatureBridge.helmetAtStart(); // a test run may start in it
            live[0].helmet = live[1].helmet = helmet;
            helmetView[0] = helmetView[1] = helmet;
        }
    }

    /**
     * The folder the game was started from; data files are resolved against it.
     */
    public URL getCodeBase() {
        try {
            return new File(System.getProperty("user.dir")).toURI().toURL();
        } catch (MalformedURLException ex) {
            return null;
        }
    }

    public void stop() {
        FrameLog.end(); // the part the player quit from is summed up too
        if (exwist && gamer != null) {
            System.gc();
            // the game loop exits on its own once it sees exwist; just wake it
            gamer.interrupt();
            gamer = null;
        }
        exwist = true;
    }

    /** The window lost the keyboard: every key is let go. */
    void focusLost() {
        if (!exwist && !lostfcs) {
            lostfcs = true;
            mouses = 0;
            synchronized (inputLock) {
                for (LiveKeys keys : live) {
                    keys.letGo();
                }
                keysDown.clear();
                for (int p = 0; p < GameFacts.humans; p++) {
                    u[p].falseo();
                }
            }
            setCursor(new Cursor(0));
        }
    }

    void focusGained() {
        if (!exwist && lostfcs)
            lostfcs = false;
    }

    /*
     * Saved settings and progress wait here, newest value per name, and go into data/cookies.radq together on a
     * thread of their own a moment after the last change (and when the game exits). Each save used to rewrite
     * the whole archive on the game thread, once per setting: "changes in ui (changing amount of custom racers,
     * changing settings etc), makes the game freeze for a sec" (owner, 2026-12-01).
     */
    private static final java.util.Map<String, String> pendingCookies = new java.util.LinkedHashMap<>();
    /** Held while the archive is written or read, so a read never sees a save half done. */
    private static final java.util.concurrent.locks.ReentrantLock cookieFileLock = new java.util.concurrent.locks.ReentrantLock();

    /** The archive held for a read, until closed. */
    private interface CookieFileHeld extends AutoCloseable {
        @Override
        void close();
    }
    /** How long after the last change the waiting values are written. */
    private static final long COOKIE_WRITE_DELAY_MILLIS = 600L;
    private static final java.util.concurrent.ScheduledExecutorService cookieWriter =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "nfm-save-settings");
                t.setDaemon(true);
                return t;
            });
    private static java.util.concurrent.ScheduledFuture<?> cookieWrite;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(GameSparker::writeCookies, "nfm-save-settings-on-exit"));
    }

    private void savecookie(String filename, String num) {
        if (HIDDEN_RUN && TEST_COOKIES == null || session != null && session.keepsCookies()) {
            return; // test runs, recording and verifying must not touch the player's settings or progress
        }
        synchronized (pendingCookies) {
            pendingCookies.put(filename, num);
            if (cookieWrite != null) {
                cookieWrite.cancel(false);
            }
            cookieWrite = cookieWriter.schedule(GameSparker::writeCookies, COOKIE_WRITE_DELAY_MILLIS,
                    java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    /** The value waiting to be written for a cookie whose name contains {@code name} (as readcookie matches), or null. */
    private static String pendingCookie(String name) {
        synchronized (pendingCookies) {
            String found = null;
            for (java.util.Map.Entry<String, String> e : pendingCookies.entrySet()) {
                if ((e.getKey() + ".dat").contains(name)) {
                    found = e.getValue();
                }
            }
            return found;
        }
    }

    /** Holds the archive for a read until closed, waiting for a save under way. */
    private static CookieFileHeld cookieFileLocked() {
        cookieFileLock.lock();
        return cookieFileLock::unlock;
    }

    /** How long after a failed save it is tried again. */
    private static final long COOKIE_RETRY_MILLIS = 3000L;

    /**
     * Writes every waiting value into the archive at once. The new archive is
     * written beside the old one and then put in its place, so a save that
     * fails half way (a full disk, the file held by another program) leaves
     * the old archive whole, and the values stay waiting to be tried again.
     * Reads wait for a save under way ({@link #cookieFileLock}), so none sees
     * a half-written archive.
     */
    private static void writeCookies() {
        try (var _ = cookieFileLocked()) {
            java.util.Map<String, String> batch;
            synchronized (pendingCookies) {
                if (pendingCookies.isEmpty()) {
                    return;
                }
                batch = new java.util.LinkedHashMap<>(pendingCookies);
            }
            java.nio.file.Path archive = java.nio.file.Path.of(cookieDirZip);
            java.nio.file.Path fresh = archive.resolveSibling(archive.getFileName() + ".new");
            try {
                if (archive.getParent() != null) {
                    java.nio.file.Files.createDirectories(archive.getParent());
                }
                writeArchive(archive, fresh, batch);
                try {
                    java.nio.file.Files.move(fresh, archive, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    java.nio.file.Files.move(fresh, archive, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                synchronized (pendingCookies) {
                    // a value changed again meanwhile stays to be written by the next round
                    batch.forEach((name, value) -> pendingCookies.remove(name, value));
                }
                HLogger.info("Successfully saved game (" + String.join(", ", batch.keySet()) + ")");
            } catch (IOException | RuntimeException e) {
                HLogger.error("Saving the game failed, trying again shortly: " + e);
                try {
                    java.nio.file.Files.deleteIfExists(fresh);
                } catch (IOException ignored) {
                    // the next save writes it again
                }
                synchronized (pendingCookies) {
                    // unless a newer save is already waiting (this one, running, is due: no delay left)
                    if (cookieWrite == null
                            || cookieWrite.getDelay(java.util.concurrent.TimeUnit.MILLISECONDS) <= 0L) {
                        try {
                            cookieWrite = cookieWriter.schedule(GameSparker::writeCookies, COOKIE_RETRY_MILLIS,
                                    java.util.concurrent.TimeUnit.MILLISECONDS);
                        } catch (java.util.concurrent.RejectedExecutionException ignored) {
                            // the game is closing
                        }
                    }
                }
            }
        }
    }

    /** {@code archive}'s entries with {@code batch}'s values put in, written to {@code fresh}. */
    private static void writeArchive(java.nio.file.Path archive, java.nio.file.Path fresh,
            java.util.Map<String, String> batch) throws IOException {
        java.util.Set<String> names = new java.util.HashSet<>();
        batch.keySet().forEach(name -> names.add(name + ".dat"));
        try (ZipOutputStream out = new ZipOutputStream(java.nio.file.Files.newOutputStream(fresh))) {
            for (java.util.Map.Entry<String, String> e : batch.entrySet()) {
                out.putNextEntry(new ZipEntry(e.getKey() + ".dat"));
                out.write((e.getValue() + '\n').getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.closeEntry();
            }
            if (java.nio.file.Files.exists(archive) && java.nio.file.Files.size(archive) > 0) {
                try (ZipInputStream in = new ZipInputStream(java.nio.file.Files.newInputStream(archive))) {
                    for (ZipEntry ze = in.getNextEntry(); ze != null; ze = in.getNextEntry()) {
                        if (!names.contains(ze.getName())) {
                            out.putNextEntry(new ZipEntry(ze.getName()));
                            in.transferTo(out);
                            out.closeEntry();
                        }
                    }
                }
            }
        }
    }

    private static String fromStream(InputStream in) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            out.append(line);
        }
        return out.toString();
    }

    /**
     * attempts to read a cookie
     *
     * @param string name to match
     * @return value, or -1 if there is none, as for every saved setting in a
     *         hidden test run other than the live one ({@link #pinned}), so
     *         those keep the game's own settings and progress
     */
    private static int readcookie(String name) {
        return pinned() ? -1 : readSaved(name);
    }

    /**
     * The value saved for a cookie whose name contains {@code name}, waiting
     * to be written or in the archive, or -1 if there is none; as
     * {@link #readcookie}, but in a test run too.
     */
    private static int readSaved(String name) {
        String waiting = pendingCookie(name);
        if (waiting != null) {
            try {
                return Integer.parseInt(waiting.trim());
            } catch (NumberFormatException nfe) {
                return -1;
            }
        }
        try (var _ = cookieFileLocked()) {
            ZipFile zipFile = new ZipFile(cookieDirZip);
            Enumeration<? extends ZipEntry> entries = zipFile.entries();

            String fromEntry = " ";

            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.getName().contains(name)) {
                    InputStream stream = zipFile.getInputStream(entry);
                    fromEntry = fromStream(stream);
                }
            }
            zipFile.close();

            HLogger.info("Successfully read cookie " + name + " with value " + Integer.parseInt(fromEntry));
            return Integer.parseInt(fromEntry);
        } catch (IOException ioexception) {
            // HLogger.error(ioexception.toString());
            HLogger.error(name + ".dat probably doesn't exist");
            return -1;
        } catch (NumberFormatException nfe) {
            return -1;
        }
    }

    /**
     * Reads a cookie that holds words (a device's name): the text, trimmed,
     * or null when it was never saved or is empty (and, as {@link #readcookie},
     * in a hidden test run other than the live one).
     */
    private static String readcookieText(String name) {
        if (pinned()) {
            return null;
        }
        String waiting = pendingCookie(name);
        if (waiting != null) {
            return waiting.trim().isEmpty() ? null : waiting.trim();
        }
        try (var _ = cookieFileLocked(); ZipFile zipFile = new ZipFile(cookieDirZip)) {
            String found = null;
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.getName().contains(name)) {
                    try (InputStream stream = zipFile.getInputStream(entry)) {
                        found = fromStream(stream).trim();
                    }
                }
            }
            return found == null || found.isEmpty() ? null : found;
        } catch (IOException ex) {
            return null;
        }
    }

    /**
     * Puts the finished frame in the window: scaled to fit, keeping its shape,
     * or pixel for pixel when scaling is off or the window is exactly the
     * picture's size. What the picture does not cover is black.
     */
    @Override
    public void paint(Graphics g) {
        if (gpuActive) {
            return; // the game thread puts every frame on screen through the graphics card
        }
        paintPicture((Graphics2D) g);
    }

    /** Where the menus' picture and the race's picture go in the window, shaken alike. */
    private record Places(Rectangle canvas, Rectangle scene) {
    }

    /**
     * Where the pictures go in a window of the given size, with the screen
     * shake applied, or null when the window has no room. Also remembers
     * where the menus' picture is, for turning mouse positions into its
     * coordinates.
     * <p>
     * The race's picture is scaled to cover the window, keeping its shape,
     * which is the window's (see GameFacts.pictureShape): never with bars,
     * so beyond the widest and narrowest shapes, or by a pixel of rounding,
     * a little of it is cut off instead. The menus' picture is shown a whole
     * number of times its size, the UI scale, so every pixel of it is a
     * square of the window's; cut by a pixel or two where the window is not
     * a whole multiple. When the menus are not at native size it is the
     * race's picture, scaled the same.
     */
    private Places placePictures(int width, int height) {
        int shakeX = 0;
        int shakeY = 0;
        if (this.shaka > 10) {
            shakeX = (int) ((double) (this.shaka * 2) * Math.random() - (double) this.shaka);
            shakeY = (int) ((double) (this.shaka * 2) * Math.random() - (double) this.shaka);
            this.shaka -= 5;
        }
        int canvasW = canvasWidthNow; // not GameFacts.screenWidth, which a split-screen pane's HUD sets as it draws
        int canvasH = canvasHeightNow;
        int sceneW = GameFacts.sceneWidth;
        int sceneH = GameFacts.sceneHeight;
        if (width <= 0 || height <= 0) {
            return null;
        }
        // the size the game draws at, covering the window: the same unless a fullscreen resolution is chosen
        double cover = Math.max(width / (double) Math.max(1, drawWidthNow),
                height / (double) Math.max(1, drawHeightNow));
        int zoom = uiZoomNow;
        double canvasScale = zoom > 0 ? zoom * cover : Math.max(width / (double) canvasW, height / (double) canvasH);
        double sceneScale = Math.max(width / (double) sceneW, height / (double) sceneH);
        Rectangle canvas = centred(width, height, canvasW, canvasH, canvasScale);
        Rectangle scene = centred(width, height, sceneW, sceneH, sceneScale);
        apx = canvas.x;
        apy = canvas.y;
        presentScale = canvasScale;
        canvas.translate((int) Math.round(shakeX * canvasScale), (int) Math.round(shakeY * canvasScale));
        scene.translate((int) Math.round(shakeX * canvasScale), (int) Math.round(shakeY * canvasScale));
        return new Places(canvas, scene);
    }

    /** A picture {@code w} x {@code h} scaled by {@code scale}, in the middle of a window. */
    private static Rectangle centred(int width, int height, int w, int h, double scale) {
        int sw = (int) Math.round(w * scale);
        int sh = (int) Math.round(h * scale);
        return new Rectangle((width - sw) / 2, (height - sh) / 2, sw, sh);
    }

    /** True when {@code place} shows an image {@code w} x {@code h} a whole number of times its size. */
    private static boolean wholeTimes(Rectangle place, int w, int h) {
        return place.width % w == 0 && place.height % h == 0 && place.width / w == place.height / h;
    }

    /** Draws the picture into the window in software, as {@link #paint} does without the GPU. */
    private void paintPicture(Graphics2D g) {
        if (offImage == null) {
            return; // Windows can ask for a paint before the game has made its picture
        }
        int width = getWidth();
        int height = getHeight();
        Places places = placePictures(width, height);
        if (places == null) {
            return;
        }
        Rectangle place = places.canvas();
        int x = place.x;
        int y = place.y;
        int w = place.width;
        int h = place.height;
        if (w == offImage.getWidth(null) && h == offImage.getHeight(null)) {
            g.drawImage(this.offImage, x, y, this);
        } else {
            drawScaled(g, x, y, w, h);
        }
        // the borders, and the strip a screen shake uncovers
        g.setComposite(AlphaComposite.Src);
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, width, Math.max(0, y));
        g.fillRect(0, y + h, width, Math.max(0, height - y - h));
        g.fillRect(0, y, Math.max(0, x), h);
        g.fillRect(x + w, y, Math.max(0, width - x - w), h);
    }

    /**
     * Draws the frame smoothly resized. The frame is scaled by {@link #frameScaler}
     * and then copied as is, which is several times faster than letting Java
     * filter it while drawing. The lock keeps a paint from the event thread
     * from reusing the scaled image while the game thread is drawing it.
     */
    private void drawScaled(Graphics2D g, int x, int y, int w, int h) {
        synchronized (frameScaler) {
            BufferedImage scaled = offImage instanceof BufferedImage frame ? frameScaler.scale(frame, w, h) : null;
            if (scaled != null) {
                g.drawImage(scaled, x, y, null);
                return;
            }
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(this.offImage, x, y, w, h, this);
    }

    /** A window x coordinate in the menus' picture's coordinates. */
    private int toPictureX(int windowX) {
        return (int) Math.floor((windowX - apx) / presentScale);
    }

    /** A window y coordinate in the menus' picture's coordinates. */
    private int toPictureY(int windowY) {
        return (int) Math.floor((windowY - apy) / presentScale);
    }

    /* ---------------------------------------------------------- the picture's size */

    /** UI scale Auto: the menus and HUD as many times their own size as fits (1, 2 or 4). */
    public static final int UI_ZOOM_AUTO = 0;
    /** The UI scales on offer besides Auto, largest first. */
    private static final int[] UI_ZOOMS = {4, 2, 1};
    private static final String UI_ZOOM_COOKIE = "uizoom";
    private static volatile int uiZoomSetting = UI_ZOOM_AUTO;
    private static volatile boolean uiZoomChanged;
    /** The UI scale in use, or 0 when the menus are scaled to fit instead (written under presentLock). */
    private static volatile int uiZoomNow;
    /** The size the game draws at: the window's, or a fullscreen resolution (written under presentLock). */
    private static volatile int drawWidthNow = GameFacts.GAME_WIDTH;
    private static volatile int drawHeightNow = GameFacts.GAME_HEIGHT;
    /**
     * The menus' picture's size as the window shows it (written under
     * presentLock): GameFacts.screenWidth x screenHeight, except while the
     * game thread draws into a picture of another size, such as each
     * split-screen pane's HUD, which another thread placing a frame must
     * not take for the window's.
     */
    private static volatile int canvasWidthNow = GameFacts.GAME_WIDTH;
    private static volatile int canvasHeightNow = GameFacts.GAME_HEIGHT;
    /* the sizes the pictures should take, and since when (a window being dragged changes them often) */
    private PictureSize pictureWanted;
    private long pictureWantedSince;
    private boolean pictureFitted;

    /**
     * The menus' picture (canvas) and the race's (scene), and the UI scale:
     * 0 when the menus are the race's picture scaled to fit.
     */
    record PictureSize(int canvasWidth, int canvasHeight, int sceneWidth, int sceneHeight, int zoom) {
    }

    /**
     * The pictures for drawing at {@code drawWidth} x {@code drawHeight}:
     * the race takes the window's shape; the menus and HUD are the window's
     * pixels divided by the UI scale when {@code nativeUi} (the graphics card
     * shows them) and a 1280x720 screen fits at some scale, at any shape,
     * else they are the race's picture.
     */
    static PictureSize pictureSizeFor(int drawWidth, int drawHeight, boolean nativeUi, int zoomSetting) {
        Dimension scene = SplitRace.active != null ? SplitRace.pictureShape(drawWidth, drawHeight, SplitRace.view)
                : GameFacts.pictureShape(drawWidth, drawHeight);
        int zoom = nativeUi ? uiZoomFor(drawWidth, drawHeight, zoomSetting) : 0;
        if (zoom == 0) {
            return new PictureSize(scene.width, scene.height, scene.width, scene.height, 0);
        }
        // the menus tile and extend their art to any shape, so they fill the window whatever it is
        return new PictureSize((drawWidth + zoom - 1) / zoom, (drawHeight + zoom - 1) / zoom, scene.width,
                scene.height, zoom);
    }

    /**
     * The UI scale for drawing at {@code width} x {@code height}: the largest
     * of 1, 2 and 4, up to the setting (any, for Auto), at which a 1280x720
     * screen still fits; 0 if none does (a window under 1280x720).
     */
    static int uiZoomFor(int width, int height, int setting) {
        for (int zoom : UI_ZOOMS) {
            if ((setting == UI_ZOOM_AUTO || zoom <= setting)
                    && width / zoom >= GameFacts.GAME_WIDTH && height / zoom >= GameFacts.GAME_HEIGHT) {
                return zoom;
            }
        }
        return 0;
    }

    public static int getUiZoom() {
        return uiZoomSetting;
    }

    /** Sets the UI scale (UI_ZOOM_AUTO, 1, 2 or 4) and saves it. */
    public static void setUiZoom(int zoom) {
        uiZoomSetting = zoom == 1 || zoom == 2 || zoom == 4 ? zoom : UI_ZOOM_AUTO;
        uiZoomChanged = true;
    }

    /** What the pictures are now, in words, for the settings. */
    public static String describePicture() {
        int zoom = uiZoomNow;
        String race = "race " + GameFacts.sceneWidth + "x" + GameFacts.sceneHeight;
        if (zoom > 0) {
            return "menus " + GameFacts.screenWidth + "x" + GameFacts.screenHeight + " shown " + zoom + "x, " + race
                    + " drawn at " + drawWidthNow + "x" + drawHeightNow;
        }
        return "menus and " + race + ", scaled to fit";
    }

    /** -Dnfm.uizoom=auto|1|2|4, else the saved choice, else Auto. */
    private void loadUiZoom() {
        String property = System.getProperty("nfm.uizoom");
        if (property != null) {
            String t = property.trim().toLowerCase(java.util.Locale.ROOT).replace("x", "");
            setUiZoom("1".equals(t) || "2".equals(t) || "4".equals(t) ? Integer.parseInt(t) : UI_ZOOM_AUTO);
        } else {
            int saved = readcookie(UI_ZOOM_COOKIE);
            setUiZoom(saved == 1 || saved == 2 || saved == 4 ? saved : UI_ZOOM_AUTO);
        }
        uiZoomChanged = false;
    }

    /** The size the game draws at: a fullscreen resolution when one is chosen, else the window's. */
    private Dimension drawingSize() {
        Dimension chosen = RunApp.isFullscreen() ? RunApp.fullscreenResolution() : null;
        return chosen != null ? chosen : new Dimension(getWidth(), getHeight());
    }

    /**
     * At the start of a tick: saves changed choices, and when the pictures
     * should take other sizes, and have wanted them for a moment, gives them
     * those (the first time at once). The menus and HUD are drawn at their
     * own size, and the race at the window's resolution, when the graphics
     * card shows them; in software both are one picture, scaled.
     */
    private void fitPicture(long now) {
        if (uiZoomChanged) {
            uiZoomChanged = false;
            savecookie(UI_ZOOM_COOKIE, String.valueOf(uiZoomSetting == UI_ZOOM_AUTO ? 9 : uiZoomSetting));
        }
        saveFullscreenResolutionIfChanged();
        Dimension draw = drawingSize();
        boolean nativeUi = gpuRenderer && !gpuUnavailable && GPU_SCENE;
        PictureSize want = pictureSizeFor(draw.width, draw.height, nativeUi, uiZoomSetting);
        if (!want.equals(pictureWanted)) {
            pictureWanted = want;
            pictureWantedSince = now;
        }
        // a split-screen race's panes come and go, or turn, at once; a window being dragged waits
        boolean split = SplitRace.active != null;
        boolean side = split && SplitRace.sideBySide(draw.width, draw.height, SplitRace.view);
        boolean splitChanged = split != SplitRace.pictureSplit || side != SplitRace.pictureSide;
        boolean settled = !pictureFitted || splitChanged || now - pictureWantedSince > 250_000_000L;
        if (!settled) {
            return;
        }
        boolean same = want.canvasWidth() == GameFacts.screenWidth && want.canvasHeight() == GameFacts.screenHeight
                && want.sceneWidth() == GameFacts.sceneWidth && want.sceneHeight() == GameFacts.sceneHeight
                && want.zoom() == uiZoomNow;
        // only this thread writes what the lock guards here, so it can tell without the lock that nothing changes:
        // then it does not wait for the presenter, which holds the lock for nearly all of every frame
        if (same && drawWidthNow == Math.max(1, draw.width) && drawHeightNow == Math.max(1, draw.height)
                && SplitRace.pictureSplit == split && SplitRace.pictureSide == side) {
            return;
        }
        wantPresentLock();
        synchronized (presentLock) {
            gotPresentLock();
            drawWidthNow = Math.max(1, draw.width);
            drawHeightNow = Math.max(1, draw.height);
            SplitRace.pictureSplit = split;
            SplitRace.pictureSide = side;
            if (!same) {
                GameFacts.screenWidth = want.canvasWidth();
                GameFacts.screenHeight = want.canvasHeight();
                canvasWidthNow = want.canvasWidth();
                canvasHeightNow = want.canvasHeight();
                GameFacts.sceneWidth = want.sceneWidth();
                GameFacts.sceneHeight = want.sceneHeight();
                uiZoomNow = want.zoom();
                if (gpu != null) {
                    gpu.setPictureSize(want.sceneWidth(), want.sceneHeight());
                }
            }
        }
        if (same) {
            return;
        }
        pictureFitted = draw.width > 0 && draw.height > 0;
        if (offImage != null) {
            makeBuffers(want.canvasWidth(), want.canvasHeight());
        }
        if (ui != null) {
            ui.setTarget(rd);
            ui.fitScreen();
        }
        keptStale = true;
        HLogger.info("Pictures now: " + describePicture());
    }

    /**
     * How a point of the race's picture lands in the menus' picture, as the
     * window shows both: for drawing the race in software into the menus'
     * picture (behind the pause menu, or when the card cannot). Null when
     * they are one picture.
     */
    private AffineTransform sceneToCanvas() {
        int canvasW = GameFacts.screenWidth;
        int canvasH = GameFacts.screenHeight;
        int sceneW = GameFacts.sceneWidth;
        int sceneH = GameFacts.sceneHeight;
        if (canvasW == sceneW && canvasH == sceneH) {
            return null;
        }
        double drawW = drawWidthNow;
        double drawH = drawHeightNow;
        double sceneScale = Math.min(drawW / sceneW, drawH / sceneH);
        int zoom = uiZoomNow;
        double canvasScale = zoom > 0 ? zoom : Math.min(drawW / canvasW, drawH / canvasH);
        double dx = ((drawW - sceneW * sceneScale) - (drawW - canvasW * canvasScale)) / 2 / canvasScale;
        double dy = ((drawH - sceneH * sceneScale) - (drawH - canvasH * canvasScale)) / 2 / canvasScale;
        AffineTransform t = AffineTransform.getTranslateInstance(dx, dy);
        t.scale(sceneScale / canvasScale, sceneScale / canvasScale);
        return t;
    }

    /**
     * Software's depth test (the owner, 2026-12-10: the order things are
     * drawn in must be "whatever is logical"): -Dnfm.depthtest=off draws in
     * the game's order alone, as on the card; the hidden verify runs keep
     * the game's order, so the golden frames are drawn as they were made.
     */
    private static final boolean SOFT_DEPTH = SoftDepth.WANTED && RETAINED && !RaceSession.runsHidden();
    private final SoftDepth softDepth = new SoftDepth();
    private final SoftDepth.Corners[] softScenes = new SoftDepth.Corners[2];
    private final int[] softBases = new int[2];

    /**
     * A race frame in software, recorded as the card gets it: the kept scene
     * (or split screen's two panes) filled with the depth test into the
     * menus' picture as the window shows the race, or, when the frame could
     * not be kept, its own recording replayed in the game's order.
     */
    private void softwareScene() {
        int count;
        if (shownRecorder == retainedRecorder && retainedValid) {
            softScenes[0] = retainedScene;
            softBases[0] = 0;
            count = 1;
        } else if (keptPanes != null && shownRecorder == keptPanes.joined && retainedValid) {
            for (int p = 0; p < 2; p++) {
                softScenes[p] = keptPanes.scenes[p];
                softBases[p] = keptPanes.starts[p];
            }
            count = 2;
        } else {
            replayScene(shownRecorder);
            return;
        }
        softDepth.fill(shownRecorder.list(), softScenes, softBases, count, GameFacts.sceneWidth,
                GameFacts.sceneHeight);
        softDepth.drawInto(rd, sceneToCanvas());
    }

    /** Draws the last race frame the card was given into the menus' picture, in software. */
    private void replayScene(SceneRecorder recorder) {
        AffineTransform toCanvas = sceneToCanvas();
        AffineTransform before = rd.getTransform();
        if (toCanvas != null) {
            rd.transform(toCanvas);
        }
        try {
            recorder.replay(rd);
        } finally {
            rd.setTransform(before);
        }
    }

    public GameSparker() {

        // INFO
        System.out.println(IS_64_BIT + "BIT " + OPERATING_SYSTEM.toUpperCase());

        // DS-patch: Dynamic libs path - BEGIN
        String dllPath = "lib/dlls/";
        if (IS_MAC) {
            dllPath += "mac";
        } else {
            dllPath += (IS_WINDOWS ? "win" : "linux") + IS_64_BIT;
        }
        System.setProperty("org.lwjgl.librarypath", dllPath);
        // DS-patch - END

        BASSLoader.initializeBASS();

        u = new Control[51];
        mouses = 0;
        xm = 0;
        ym = 0;
        lostfcs = false;
        exwist = true;
        nob = 0;
        notb = 0;
        view = 0;
    }

    /**
     * @param input name of model you want id of
     * @return Position on model in array. If you spelled it wrong or if it doesn't
     *         eist, it returns -1, so you have that to look forward to.
     * @author Kaffeinated
     */
    private int getModel(String input) {

        String[][] allModels = new String[][] {
                carModels, trackModels, extraModels
        }; /// need to have all the model arrays here

        int modelId = 0;

        for (int i = 0; i < allModels.length; i++) {
            for (int j = 0; j < allModels[i].length; j++) {
                if (Objects.equals(input, allModels[i][j])) {
                    int addWhat = 0;
                    if (i == 1) {
                        addWhat = carModels.length;
                    }
                    if (i == 2) {
                        addWhat = carModels.length + trackModels.length;
                    }
                    modelId = j + addWhat;
                    // HLogger.info("Found model " + modelId + " matching string \"" + input +
                    // "\"");
                    return modelId;
                }
            }
        }
        HLogger.warn("No results for getModel | check you're speling and grammer");
        return -1;
    }

    /**
     * Loads all models
     *
     * @param models   where each model goes, by its place in the archive's lists
     * @param trackers the surfaces the models' pieces add
     * @param gameUi   the menus, HUD and loading bar
     * @author Kaffeinated, Omar Waly
     */
    private void loadbase(final ContO models[], Trackers trackers, GameUi gameUi) {
        gameUi.addLoaded(6);
        try {
            for (GameFiles.Entry zipentry : GameFiles.archive("models")) {
                int modelId = -1;

                final int carCount = carModels.length;
                final int trackCount = trackModels.length;
                // final int extraCount = extraModels.length;

                for (int car = 0; car < carModels.length; car++)
                    if (zipentry.name().startsWith(carModels[car]))
                        modelId = car;

                for (int track = 0; track < trackModels.length; track++)
                    if (zipentry.name().startsWith(trackModels[track]))
                        modelId = track + carCount;

                for (int extra = 0; extra < extraModels.length; extra++)
                    if (zipentry.name().startsWith(extraModels[extra]))
                        modelId = extra + trackCount + carCount;

                models[modelId] = new ContO(zipentry.data(), trackers);
                gameUi.addLoaded(1);
            }
            /*
             * be sure to add your added arrays here
             */
            HLogger.info("Contos loaded: " + (carModels.length + trackModels.length + extraModels.length));
            ContosCount = carModels.length + trackModels.length + extraModels.length;
        } catch (IOException e) {
            HLogger.error("Error Reading Models: " + e);
            e.printStackTrace();
        }
        System.gc();
    }

    @Override
    public void update(Graphics g) {
        paint(g);
    }

    public void start() {
        if (gamer == null)
            gamer = new Thread(this);
        if (gamer.getState() == Thread.State.NEW)
            gamer.start();
    }

    /** A mouse button went down at (x, y) in the panel. */
    void mousePressedAt(int x, int y) {
        if (!exwist && mouses == 0) {
            xm = toPictureX(x);
            ym = toPictureY(y);
            mouses = 1;
        }
    }

    /**
     * Loads stage elements
     *
     * @param scene       the cars and track pieces placed in the race
     * @param models      every loaded model, cars first
     * @param trackers    the track's surfaces and walls
     * @param checkpoints the stage's checkpoints and fixing hoops
     * @param gameUi      the menus, HUD and loading bar
     * @param drivers     the cars' physics, one per player
     * @param record      the replay buffers
     * @author Kaffeinated, Omar Waly
     */

    private void loadstage(ContO scene[], ContO models[], Trackers trackers, CheckPoints checkpoints,
            GameUi gameUi, Madness drivers[], Record record, boolean custom) {
        /*
         * Every race starts its random streams from one seed, before anything
         * of the stage draws a number, so the race can be played again exactly.
         */
        sceneWarmedUp = false; // a new stage: its scene is drawn once on the card before its race (see warmUpWhileLoading)
        long seed = session != null ? session.stageLoading(custom) : RaceRandom.newSeed();
        HLogger.info("Race seed " + seed); // the live test compares runs that raced the same seed (-Dnfm.seed)
        world.seed(seed);
        Medium.seedRace(seed);
        trackers.nt = 0;
        TrackGrid.forget(); // the stage's pieces are new
        nob = GameFacts.numberOfPlayers;
        notb = 0;
        checkpoints.n = 0;
        checkpoints.nsp = 0;
        checkpoints.fn = 0;
        checkpoints.haltall = false;
        checkpoints.wasted = 0;
        checkpoints.catchfin = 0;
        Medium.lightson = false;
        Medium.detailtype = 2;
        Medium.ground = 250;
        // the car select's showroom shadows (flat grey, on its floor) end with it, however it was left
        Medium.crs = false;

        reverseYRot = false;

        noboffset = 10;
        nobfix = carModels.length - noboffset;

        wallmodel = "thewall";

        //reset noarrow and nostatus
        gameUi.arrowDisabled = false;
        gameUi.opstatusDisabled = false;

        resetView();
        int r_wall = 0;
        int l_wall = 100;
        int t_wall = 0;
        int b_wall = 100;

        CheckPoints.customTrack = false;

        loadStage = stageDir + stageSubDir + checkpoints.stage + ".txt";
        if (gameUi.nfmmode == 1) {
            stageSubDir = "nfm1/";
        } else if (gameUi.nfmmode == 2) {
            stageSubDir = "nfm2/";
        }

        if (custom) {
            loadStage = stageDir + loadStageCus + ".txt";
            HLogger.info(loadStage);
        }

        String unused = "";

        FeatureBridge.airBegin(GameFiles.file(loadStage));
        try (BufferedReader bufferedreader = new BufferedReader(new FileReader(GameFiles.file(loadStage)))) {
            for (String line; (line = bufferedreader.readLine()) != null;) {
                line = line.trim();

                if (line.startsWith("mountains"))
                    Medium.mgen = Utility.getint("mountains", line, 0);
                // an extra (the weather) may change what the file says of the stage's air, line by line
                if (line.startsWith("snap")) {
                    int[] c = FeatureBridge.air(StageAir.SNAP, line, "snap", 3);
                    Medium.setSnap(c[0], c[1], c[2]);
                }
                if (line.startsWith("sky")) {
                    int[] c = FeatureBridge.air(StageAir.SKY, line, "sky", 3);
                    Medium.setSky(c[0], c[1], c[2]);
                    gameUi.snap(checkpoints.stage);
                }
                if (line.startsWith("ground")) {
                    int[] c = FeatureBridge.air(StageAir.GROUND, line, "ground", 3);
                    Medium.setGround(c[0], c[1], c[2]);
                }
                if (line.startsWith("polys")) {
                    int[] c = FeatureBridge.air(StageAir.POLYS, line, "polys", 3);
                    Medium.setPolys(c[0], c[1], c[2]);
                }
                if (line.startsWith("fog")) {
                    int[] c = FeatureBridge.air(StageAir.FOG, line, "fog", 3);
                    Medium.setFade(c[0], c[1], c[2]);
                }
                if (line.startsWith("density"))
                    Medium.fogd = FeatureBridge.air(StageAir.DENSITY, line, "density", 1)[0];
                if (line.startsWith("texture")) {
                    int[] c = FeatureBridge.air(StageAir.TEXTURE, line, "texture", 4);
                    Medium.setTexture(c[0], c[1], c[2], c[3]);
                }
                if (line.startsWith("clouds")) {
                    int[] c = FeatureBridge.air(StageAir.CLOUDS, line, "clouds", 5);
                    Medium.setClouds(c[0], c[1], c[2], c[3], c[4]);
                }
                if (line.startsWith("noclouds"))
                    Medium.noclouds = true;
                if (line.startsWith("fadefrom")) {
                    Medium.fadeFrom(FeatureBridge.air(StageAir.FADE, line, "fadefrom", 1)[0]);
                    Medium.origfade = Medium.fade[0];
                }
                if (line.startsWith("lightson"))
                    Medium.lightson = true;

                if (line.startsWith("noarrow"))
                    gameUi.arrowDisabled = true;
                if (line.startsWith("nostatus"))
                    gameUi.opstatusDisabled = true;

                if (line.startsWith("idoffset")) {
                    noboffset = Utility.getint("idoffset", line, 0);
                    nobfix = carModels.length - noboffset;
                }

                if (line.startsWith("yrot")) {
                    reverseYRot = true;
                }

                if (line.startsWith("set")) {
                    int piece = Utility.getint("set", line, 0);
                    piece += nobfix;
                
                    // compute default Y (ground-height)
                    int yVal = Medium.ground - models[piece].grat;
                    int rot = Utility.getint("set", line, 3);
                
                    // if there *is* a 5th comma-separated value, use that instead
                    // (splitting only the part inside the parentheses)
                    String inside = line.substring(line.indexOf('(') + 1, line.lastIndexOf(')'));
                    String[] parts = inside.split("\\s*,\\s*");
                    if (parts.length > 4) {
                        yVal = Utility.getint("set", line, 4);
                        if (reverseYRot) {
                            yVal = Utility.getint("set", line, 3);
                            rot = Utility.getint("set", line, 4);
                        }
                    }
                
                    // now create the object, exactly as before but with our yVal
                    scene[nob] = new ContO(
                        models[piece],
                        Utility.getint("set", line, 1),
                        yVal,
                        Utility.getint("set", line, 2),
                        rot
                    );
                
                    if (line.contains(")p")) {
                        checkpoints.x[checkpoints.n] = Utility.getint("set", line, 1);
                        checkpoints.z[checkpoints.n] = Utility.getint("set", line, 2);
                
                        // same trick for the checkpoint Y (default=0)
                        if (parts.length > 4) {
                            checkpoints.y[checkpoints.n] = Utility.getint("set", line, 4);
                            if (reverseYRot) {
                                checkpoints.y[checkpoints.n] = Utility.getint("set", line, 3);
                            }
                        } else {
                            checkpoints.y[checkpoints.n] = 0;
                        }
                
                        checkpoints.typ[checkpoints.n] = 0;
                        if (line.contains(")pt")) checkpoints.typ[checkpoints.n] = -1;
                        if (line.contains(")pr")) checkpoints.typ[checkpoints.n] = -2;
                        if (line.contains(")pl")) checkpoints.typ[checkpoints.n] = -2;
                        if (line.contains(")po")) checkpoints.typ[checkpoints.n] = -3;
                        if (line.contains(")ph")) checkpoints.typ[checkpoints.n] = -4;
                
                        checkpoints.n++;
                        notb = nob + 1;
                    }
                    nob++;
                }
                if (line.startsWith("wall")) {
                    String modelname = Utility.getstring("wall", line, 0);
                    wallmodel = modelname;
                }
                if (line.startsWith("ds:set")) {
                    String modelname = Utility.getstring("ds:set", line, 0);
                    int id = getModel(modelname);
                    int yVal = Medium.ground - models[id].grat;
                
                    // if there *is* a 5th comma-separated value, use that instead
                    // (splitting only the part inside the parentheses)
                    String inside = line.substring(line.indexOf('(') + 1, line.lastIndexOf(')'));
                    String[] parts = inside.split("\\s*,\\s*");
                    if (parts.length > 4) {
                        yVal = Utility.getint("ds:set", line, 4);
                    }
                
                    // now create the object, exactly as before but with our yVal
                    scene[nob] = new ContO(
                        models[id],
                        Utility.getint("ds:set", line, 1),
                        yVal,
                        Utility.getint("ds:set", line, 2),
                        Utility.getint("ds:set", line, 3)
                    );
                
                    if (line.contains(")p")) {
                        checkpoints.x[checkpoints.n] = Utility.getint("ds:set", line, 1);
                        checkpoints.z[checkpoints.n] = Utility.getint("ds:set", line, 2);
                
                        // same trick for the checkpoint Y (default=0)
                        if (parts.length > 4) {
                            checkpoints.y[checkpoints.n] = Utility.getint("ds:set", line, 4);
                        } else {
                            checkpoints.y[checkpoints.n] = 0;
                        }
                
                        checkpoints.typ[checkpoints.n] = 0;
                        if (line.contains(")pt")) checkpoints.typ[checkpoints.n] = -1;
                        if (line.contains(")pr")) checkpoints.typ[checkpoints.n] = -2;
                        if (line.contains(")pl")) checkpoints.typ[checkpoints.n] = -2;
                        if (line.contains(")po")) checkpoints.typ[checkpoints.n] = -3;
                        if (line.contains(")ph")) checkpoints.typ[checkpoints.n] = -4;
                
                        checkpoints.n++;
                        notb = nob + 1;
                    }
                    nob++;
                }
                if (line.startsWith("chk")) {
                    int piece = Utility.getint("chk", line, 0);
                    piece += nobfix;
                
                    // compute default Y (ground-height)
                    int yVal = Medium.ground - models[piece].grat;
                    int rot = Utility.getint("chk", line, 3);
                
                    // grab the args between '(' and ')', split on commas
                    String inside = line.substring(line.indexOf('(') + 1, line.lastIndexOf(')'));
                    String[] parts = inside.split("\\s*,\\s*");
                    // if there's a 5th element, use it as Y instead
                    if (parts.length > 4) {
                        yVal = Utility.getint("chk", line, 4);
                        if (reverseYRot) {
                            yVal = Utility.getint("chk", line, 3);
                            rot = Utility.getint("chk", line, 4);
                        }
                    }
                
                    // create your object exactly as before, but with our yVal
                    scene[nob] = new ContO(
                        models[piece],
                        Utility.getint("chk", line, 1),
                        yVal,
                        Utility.getint("chk", line, 2),
                        rot
                    );
                
                    // now the checkpoint data:
                    checkpoints.x[checkpoints.n] = Utility.getint("chk", line, 1);
                    checkpoints.z[checkpoints.n] = Utility.getint("chk", line, 2);
                    // use the same yVal
                    checkpoints.y[checkpoints.n] = yVal;
                
                    // type based on rotation-arg logic unchanged
                    if (Utility.getint("chk", line, 3) == 0)
                        checkpoints.typ[checkpoints.n] = 1;
                    else
                        checkpoints.typ[checkpoints.n] = 2;
                
                    checkpoints.pcs = checkpoints.n;
                    checkpoints.n++;
                    scene[nob].checkpoint = checkpoints.nsp + 1;
                    checkpoints.nsp++;
                    nob++;
                    notb = nob;
                }
                if (line.startsWith("fix")) {
                    int piece = Utility.getint("fix", line, 0);
                    piece += nobfix;
                    scene[nob] = new ContO(models[piece], Utility.getint("fix", line, 1), Utility.getint("fix", line, 3),
                            Utility.getint("fix", line, 2), Utility.getint("fix", line, 4));
                    checkpoints.fx[checkpoints.fn] = Utility.getint("fix", line, 1);
                    checkpoints.fz[checkpoints.fn] = Utility.getint("fix", line, 2);
                    checkpoints.fy[checkpoints.fn] = Utility.getint("fix", line, 3);
                    scene[nob].elec = true;
                    if (Utility.getint("fix", line, 4) != 0) {
                        checkpoints.roted[checkpoints.fn] = true;
                        scene[nob].roted = true;
                    } else {
                        checkpoints.roted[checkpoints.fn] = false;
                    }
                    checkpoints.special[checkpoints.fn] = line.contains(")s");
                    checkpoints.fn++;
                    nob++;
                    notb = nob;
                }
                if (line.startsWith("nlaps"))
                    checkpoints.nlaps = Utility.getint("nlaps", line, 0);
                if (line.startsWith("name"))
                    checkpoints.name = Utility.getstring("name", line, 0).replace('|', ',');
                if (line.startsWith("soundtrack")) {
                    CheckPoints.customTrack = true;
                    CheckPoints.trackname = Utility.getstring("soundtrack", line, 0);
                    CheckPoints.trackformat = Utility.getstring("soundtrack", line, 1);
                    // GameUi.sndsize[18] = Utility.getint("soundtrack", string, 2);
                }

                int wall_id = getModel(wallmodel);

                if (line.startsWith("maxr")) {
                    int wallCount = Utility.getint("maxr", line, 0);
                    int wallAt = Utility.getint("maxr", line, 1);
                    r_wall = wallAt;
                    int wallStart = Utility.getint("maxr", line, 2);
                    for (int segment = 0; segment < wallCount; segment++) {
                        scene[nob] = new ContO(models[wall_id], wallAt, Medium.ground - models[wall_id].grat,
                                segment * 4800 + wallStart, 0);
                        nob++;
                    }

                    trackers.y[trackers.nt] = -5000;
                    trackers.rady[trackers.nt] = 7100;
                    trackers.x[trackers.nt] = wallAt + 500;
                    trackers.radx[trackers.nt] = 600;
                    trackers.z[trackers.nt] = ((wallCount * 4800) / 2 + wallStart) - 2400;
                    trackers.radz[trackers.nt] = (wallCount * 4800) / 2;
                    trackers.xy[trackers.nt] = 90;
                    trackers.zy[trackers.nt] = 0;
                    trackers.dam[trackers.nt] = 1;
                    trackers.nt++;
                }
                if (line.startsWith("maxl")) {
                    int wallCount = Utility.getint("maxl", line, 0);
                    int wallAt = Utility.getint("maxl", line, 1);
                    l_wall = wallAt;
                    int wallStart = Utility.getint("maxl", line, 2);
                    for (int segment = 0; segment < wallCount; segment++) {
                        scene[nob] = new ContO(models[wall_id], wallAt, Medium.ground - models[wall_id].grat,
                                segment * 4800 + wallStart, 0);
                        nob++;
                    }

                    trackers.y[trackers.nt] = -5000;
                    trackers.rady[trackers.nt] = 7100;
                    trackers.x[trackers.nt] = wallAt - 500;
                    trackers.radx[trackers.nt] = 600;
                    trackers.z[trackers.nt] = ((wallCount * 4800) / 2 + wallStart) - 2400;
                    trackers.radz[trackers.nt] = (wallCount * 4800) / 2;
                    trackers.xy[trackers.nt] = -90;
                    trackers.zy[trackers.nt] = 0;
                    trackers.dam[trackers.nt] = 1;
                    trackers.nt++;
                }

                if (line.startsWith("maxt")) {
                    int wallCount = Utility.getint("maxt", line, 0);
                    int wallAt = Utility.getint("maxt", line, 1);
                    t_wall = wallAt;
                    int wallStart = Utility.getint("maxt", line, 2);
                    for (int segment = 0; segment < wallCount; segment++) {
                        scene[nob] = new ContO(models[wall_id], segment * 4800 + wallStart, Medium.ground - models[wall_id].grat,
                                wallAt, 90);
                        nob++;
                    }

                    trackers.y[trackers.nt] = -5000;
                    trackers.rady[trackers.nt] = 7100;
                    trackers.z[trackers.nt] = wallAt + 500;
                    trackers.radz[trackers.nt] = 600;
                    trackers.x[trackers.nt] = ((wallCount * 4800) / 2 + wallStart) - 2400;
                    trackers.radx[trackers.nt] = (wallCount * 4800) / 2;
                    trackers.zy[trackers.nt] = 90;
                    trackers.xy[trackers.nt] = 0;
                    trackers.dam[trackers.nt] = 1;
                    trackers.nt++;
                }
                if (line.startsWith("maxb")) {
                    int wallCount = Utility.getint("maxb", line, 0);
                    int wallAt = Utility.getint("maxb", line, 1);
                    b_wall = wallAt;
                    int wallStart = Utility.getint("maxb", line, 2);
                    for (int segment = 0; segment < wallCount; segment++) {
                        scene[nob] = new ContO(models[wall_id], segment * 4800 + wallStart, Medium.ground - models[wall_id].grat,
                                wallAt, 90);
                        nob++;
                    }

                    trackers.y[trackers.nt] = -5000;
                    trackers.rady[trackers.nt] = 7100;
                    trackers.z[trackers.nt] = wallAt - 500;
                    trackers.radz[trackers.nt] = 600;
                    trackers.x[trackers.nt] = ((wallCount * 4800) / 2 + wallStart) - 2400;
                    trackers.radx[trackers.nt] = (wallCount * 4800) / 2;
                    trackers.zy[trackers.nt] = -90;
                    trackers.xy[trackers.nt] = 0;
                    trackers.dam[trackers.nt] = 1;
                    trackers.nt++;
                }
                if (line.startsWith("detail")) {
                    Medium.detailtype = Utility.getint("detail", line, 0);
                }
            }
            FeatureBridge.airEnd();
            Medium.newpolys(l_wall, r_wall - l_wall, b_wall, t_wall - b_wall, trackers, notb);
            Medium.newmountains(l_wall, r_wall, b_wall, t_wall);
            Medium.newclouds(l_wall, r_wall, b_wall, t_wall);
            Medium.newstars();
        } catch (IOException e) {
            String exceptStr = e.toString();
            final int maxChar = 30;

            int maxLength = (exceptStr.length() < maxChar) ? exceptStr.length() : maxChar;
            stageError = e.toString().substring(0, maxLength) + "...";

            gameUi.fase = Phase.ERRORLOADINGSTAGE;
            HLogger.error("Error loading stage " + checkpoints.stage);
            e.printStackTrace();
        }
        if (checkpoints.stage == 16)
            Medium.lightn = 0;
        else
            Medium.lightn = -1;
        Medium.nochekflk = checkpoints.stage != 1;
        if (gameUi.fase == Phase.STAGESELECTTRIGGER) {
            Medium.trx = 0L;
            Medium.trz = 0L;
            if (trackers.nt >= 4) {
                int corner = 4;
                do {
                    Medium.trx += trackers.x[trackers.nt - corner];
                    Medium.trz += trackers.z[trackers.nt - corner];
                } while (--corner > 0);
            }
            Medium.trx = Medium.trx / 4L;
            Medium.trz = Medium.trz / 4L;
            Medium.ptr = 0;
            Medium.ptcnt = -10;
            Medium.hit = 45000;
            Medium.fallen = 0;
            Medium.nrnd = 0;
            Medium.trk = true;
            //Medium.detailtype = 0;
            gameUi.fase = Phase.STAGESELECT;
            mouses = 0;
        }
        int racer = 0;
        do
            u[racer].reset(checkpoints, gameUi.sc[racer]);
        while (++racer < GameFacts.numberOfPlayers);
        gameUi.resetstat(checkpoints.stage);
        // split screen: the players side by side on the second row, a computer car on the first
        boolean split = SplitRace.on;
        world.startGroups = StaggeredStart.groupsFor(GameFacts.numberOfPlayers);
        world.launchGap = world.startGroups > 0 ? CustomGame.fieldLaunchGap() : 0;
        racer = 0;
        do {
            int slot = split && racer < 3 ? (racer + 1) % 3 : racer;
            int x;
            int z;
            if (world.staggered()) {
                // a big custom game: the computer cars in groups of six across, the player behind them
                int[] place = StaggeredStart.gridPlace(racer, GameFacts.numberOfPlayers);
                x = place[0];
                z = place[1];
            } else if (slot % 3 == 0) {
                x = 0;
                z = -760 + slot / 3 * 760;
            } else {
                x = slot % 3 == 1 ? -350 : 350;
                z = -380 + slot / 3 * 760;
            }
            scene[racer] = new ContO(models[gameUi.sc[racer]], x, 250 - models[gameUi.sc[racer]].grat, z, 0);
            drivers[racer].reseto(gameUi.sc[racer], scene[racer], checkpoints);
        } while (++racer < GameFacts.numberOfPlayers);
        if (split) {
            GameFacts.humans = 2;
            SplitRace.active = new SplitRace(gameUi, GameFacts.numberOfPlayers - 2);
            SplitRace.active.cam2.copyFromStatics(RaceRandom.derive(seed, RaceRandom.STREAM_CAMERA2));
            nfm.lit.audio.Sound3D.setSplitSound(SplitRace.sound);
        }
        prevTilt = new float[Math.max(1, GameFacts.humans)][2]; // each player's camera eased, for the race's players
        record.reset(scene);
        sendSoundStage(scene);
        FeatureBridge.stageLoaded(seed, checkpoints, !HIDDEN_RUN && (session == null || !session.keepsCookies()),
                drivers, u, scene, notb, trackers, gameUi);
        if (session != null) {
            session.stageLoaded();
        }
        System.gc();
    }

    /**
     * motion
     *
     * @param drivers  the cars' physics; the first is the player's
     * @param shakeAmt shake sensitivity
     *                 1 normal
     *                 20 maximum
     * @param maxAmt   maximum displacement of the screen while shaking
     */
    private void initMoto(Madness drivers[], int shakeAmt, int maxAmt) {
        if (drivers[0].shakedam > 0) {
            shaka = drivers[0].shakedam / (20 / shakeAmt);
            drivers[0].shakedam = 0;
            if (shaka > maxAmt) {
                shaka = maxAmt;
            }
            shaka--;
        }
    }

    /**
     * Copies the transforms that the presentation pass interpolates from.
     * Called at the beginning of every in-game simulation tick, before physics
     * has a chance to move anything.
     */
    private void snapshotFrameState() {
        int np = GameFacts.numberOfPlayers;
        if (np > prevCarX.length) {
            np = prevCarX.length;
        }
        for (int i = 0; i < np; i++) {
            ContO conto = sceneObjects[i];
            prevWheelTurns[i] = wheelTurnsNow(i); // from the pose before, so first
            prevCarX[i] = conto.x;
            prevCarY[i] = conto.y;
            prevCarZ[i] = conto.z;
            prevCarXZ[i] = conto.xz;
            prevCarXY[i] = conto.xy;
            prevCarZY[i] = conto.zy;
            prevCarWXZ[i] = conto.wxz;
            prevCarWZY[i] = conto.wzy;
            prevCarRef[i] = conto;
        }
        for (int p = 0; p < prevTilt.length; p++) {
            tiltNow(p, prevTilt[p]); // from each camera before, so first
        }
        SplitRace split = SplitRace.active;
        prevCamX = Medium.x;
        prevCamY = Medium.y;
        prevCamZ = Medium.z;
        prevCamXZ = Medium.xz;
        prevCamZY = Medium.zy;
        if (split != null) {
            prevCam2X = split.cam2.x();
            prevCam2Y = split.cam2.y();
            prevCam2Z = split.cam2.z();
            prevCam2XZ = split.cam2.xz();
            prevCam2ZY = split.cam2.zy();
        }
        prevFrameValid = true;
    }

    static int mix(int a, int b, float t) {
        return a + Math.round((b - a) * t);
    }

    /**
     * For -Dnfm.motiontest: at a few race ticks, records the scene for the
     * graphics card at 49 points between the last two ticks and writes the
     * lists to {@code motion-<tick>.bin} (per point: the list's length, then
     * the list), so a script can check every corner moves smoothly; in split
     * screen both panes, as they are drawn.
     */
    private void motionTest() {
        int[] at = {200, 250, 300, 350, 400, 450};
        // at the first frame from each of those ticks on: a frame held up for a few ticks must not skip the rest
        if (motionTestDone >= at.length || ui.fase != Phase.INGAME || raceTicks < at[motionTestDone]
                || !prevFrameValid) {
            return;
        }
        boolean wasScene = gpuSceneFrame;
        SplitRace split = SplitRace.inPicture();
        java.io.File file = new java.io.File(MOTION_TEST, "motion-" + raceTicks + ".bin");
        file.getParentFile().mkdirs();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                new java.io.BufferedOutputStream(new java.io.FileOutputStream(file)))) {
            gpuSceneFrame = true;
            SceneRecorder.tagging = true;
            int steps = 48;
            for (int k = 0; k <= steps; k++) {
                if (split != null) {
                    renderSplitScene(split, k / (float) steps);
                } else {
                    renderIngameScene(k / (float) steps);
                }
                writeList(out, sceneRecorder.list());
            }
            HLogger.info("[motiontest] wrote " + file);
            if (RETAINED) {
                writeKeptMotion(steps, split, "kept-");
            }
        } catch (java.io.IOException ex) {
            HLogger.warn("[motiontest] " + ex);
        } finally {
            gpuSceneFrame = wasScene;
            SceneRecorder.tagging = false;
            motionTestDone++;
        }
    }

    /**
     * For the motion test: the scene kept for this tick (see
     * {@link RetainedScene}), moved to the same moments as the scenes drawn
     * the whole way, into {@code kept-<tick>.bin}; with {@code split}, its
     * two panes kept for the tick.
     */
    private void writeKeptMotion(int steps, SplitRace split, String name) throws java.io.IOException {
        writeKeptMotion(steps, split, name, false);
    }

    /** As {@link #writeKeptMotion(int, SplitRace, String)}; with {@code ahead}, run-ahead's frames (one player's race). */
    private void writeKeptMotion(int steps, SplitRace split, String name, boolean ahead) throws java.io.IOException {
        java.io.File file = new java.io.File(MOTION_TEST, name + raceTicks + ".bin");
        boolean recorded = recordRetained(split, ahead);
        retainedValid = false; // the frames record their own
        if (!recorded) {
            HLogger.warn("[motiontest] the kept scene could not be recorded");
            return;
        }
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                new java.io.BufferedOutputStream(new java.io.FileOutputStream(file)))) {
            for (int k = 0; k <= steps; k++) {
                float t = k / (float) steps;
                if (split != null) {
                    keptPanes.place(t, framePose, framePose2);
                    writeList(out, keptPanes.joined.list());
                } else {
                    framePose(t, ahead, framePose);
                    retainedScene.realize(framePose, retainedRecorder.list().data());
                    writeList(out, retainedRecorder.list());
                }
            }
        }
        HLogger.info("[motiontest] wrote " + file);
    }

    /**
     * For -Dnfm.motiontest.seams, after a race tick in the range: the scene
     * drawn the whole way and as the card places it, at {@link #SEAM_STEPS}
     * points between the last two ticks (see {@link #SEAM_TICKS}); the
     * extras' names into {@code features.txt} once.
     */
    private void seamTest() {
        if (raceTicks < SEAM_TICKS[0] || raceTicks > SEAM_TICKS[1] || ui.fase != Phase.INGAME || !prevFrameValid) {
            return;
        }
        boolean wasScene = gpuSceneFrame;
        SplitRace split = SplitRace.inPicture();
        java.io.File file = new java.io.File(MOTION_TEST, "seam-" + raceTicks + ".bin");
        file.getParentFile().mkdirs();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                new java.io.BufferedOutputStream(new java.io.FileOutputStream(file)))) {
            writeTagNames(false);
            gpuSceneFrame = true;
            SceneRecorder.tagging = true;
            boolean ahead = SEAM_AHEAD && split == null;
            if (ahead) {
                synchronized (inputLock) {
                    playAndPutBack(AHEAD_AS_PLAYED);
                    aheadTick = raceTicks;
                    aheadKeys = heldKeys();
                    aheadValid = true;
                }
            }
            for (int k = 0; k <= SEAM_STEPS; k++) {
                if (split != null) {
                    renderSplitScene(split, k / (float) SEAM_STEPS);
                } else if (ahead) {
                    renderAheadScene(k / (float) SEAM_STEPS);
                } else {
                    renderIngameScene(k / (float) SEAM_STEPS);
                }
                writeList(out, sceneRecorder.list());
            }
            if (RETAINED) {
                writeKeptMotion(SEAM_STEPS, split, "seamkept-", ahead);
            }
        } catch (java.io.IOException ex) {
            HLogger.warn("[motiontest] " + ex);
        } finally {
            gpuSceneFrame = wasScene;
            SceneRecorder.tagging = false;
        }
    }

    /**
     * For the seam and order probes: the extras' names into
     * {@code features.txt} and the cars' polygons by their tags into
     * {@code cars.txt} (see SceneRecorder.tag), so a script can tell what
     * drew each polygon; once, or ({@code again}) for every race, as the
     * cars' polygons are new each race.
     */
    private void writeTagNames(boolean again) throws java.io.IOException {
        java.io.File names = new java.io.File(MOTION_TEST, "features.txt");
        if (names.exists() && !again) {
            return;
        }
        StringBuilder ids = new StringBuilder();
        for (int f = 0; f < nfm.lit.features.Features.count(); f++) {
            ids.append(f).append(' ').append(nfm.lit.features.Features.idAt(f)).append('\n');
        }
        java.nio.file.Files.writeString(names.toPath(), ids);
        StringBuilder cars = new StringBuilder();
        for (int c = 0; c < Math.min(GameFacts.numberOfPlayers, sceneObjects.length); c++) {
            ContO car = sceneObjects[c];
            for (int k = 0; car != null && k < car.npl; k++) {
                cars.append((System.identityHashCode(car.p[k]) & 0x0fffffff) * 4).append(' ').append(c)
                        .append(' ').append(k).append(car.p[k].wz != 0 ? " wheel" : " body").append('\n');
            }
        }
        java.nio.file.Files.writeString(new java.io.File(MOTION_TEST, "cars.txt").toPath(), cars);
    }

    /**
     * For -Dnfm.motiontest.order (see {@link #ORDER_PROBE}): the scene kept
     * for this tick, tagged by what drew each polygon, placed {@code t} of
     * the way through the tick, its list and every corner's depth into
     * {@code order-<name>.bin} (the list's length and commands, then
     * RetainedScene#writeDepths, then the depth flags the card gives each
     * polygon, see {@link #writeDepthFlags}), with the cars' tags beside it
     * in {@code cars-<name>.txt}. One player's race only.
     */
    private void orderProbe(String name, float t) {
        if (!RETAINED || SplitRace.inPicture() != null) {
            return;
        }
        boolean tagging = SceneRecorder.tagging;
        boolean wasScene = gpuSceneFrame;
        java.io.File file = new java.io.File(MOTION_TEST, "order-" + name + ".bin");
        file.getParentFile().mkdirs();
        try {
            SceneRecorder.tagging = true;
            gpuSceneFrame = true;
            boolean recorded = recordRetained(null, false);
            retainedValid = false; // the frames record their own
            if (!recorded) {
                HLogger.warn("[motiontest] the kept scene could not be recorded for the order check");
                return;
            }
            framePose(t, false, framePose);
            retainedScene.realize(framePose, retainedRecorder.list().data());
            try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                    new java.io.BufferedOutputStream(new java.io.FileOutputStream(file)))) {
                writeList(out, retainedRecorder.list());
                retainedScene.writeDepths(out);
                writeDepthFlags(out);
            }
            writeTagNames(true);
            java.nio.file.Files.copy(new java.io.File(MOTION_TEST, "cars.txt").toPath(),
                    new java.io.File(MOTION_TEST, "cars-" + name + ".txt").toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException ex) {
            HLogger.warn("[motiontest] " + ex);
        } finally {
            SceneRecorder.tagging = tagging;
            gpuSceneFrame = wasScene;
        }
    }

    /** The kept scene built as the card gets it, for {@link #writeDepthFlags}. */
    private nfm.lit.gpu.ProjectedScene orderCard;

    /**
     * For the order check: the depth flags the card's depth test gives the
     * kept scene's polygons (ProjectedScene#depthFlags), their count and then
     * the pairs, for test/order.py to match with the corners' depths.
     */
    private void writeDepthFlags(java.io.DataOutputStream out) throws java.io.IOException {
        if (orderCard == null) {
            orderCard = new nfm.lit.gpu.ProjectedScene();
        }
        retainedScene.export(orderCard.points());
        int[] flags = orderCard.depthFlags(retainedRecorder.list());
        out.writeInt(flags.length / 2);
        for (int v : flags) {
            out.writeInt(v);
        }
    }

    /** For the motion test: {@code list}'s length, then its commands. */
    private static void writeList(java.io.DataOutputStream out, nfm.lit.gpu.SceneList list)
            throws java.io.IOException {
        out.writeInt(list.size());
        int[] data = list.data();
        for (int i = 0; i < list.size(); i++) {
            out.writeInt(data[i]);
        }
    }

    /** How far the exact value between a and b is past {@link #mix}'s whole one. */
    private static float fraction(int a, int b, float t) {
        float exact = (b - a) * t;
        return exact - Math.round(exact);
    }

    /** How far the exact value is past {@link #mixPeriodic}'s whole one. */
    private static float periodicFraction(int a, int b, float t, int period) {
        int half = period / 2;
        float exact = (Math.floorMod(b - a + half, period) - half) * t;
        return exact - Math.round(exact);
    }

    /**
     * Interpolates an angle along the shortest arc so a wrap from 359 to 1 does
     * not spin the car all the way around between two ticks.
     */
    private static int mixAngle(int a, int b, float t) {
        return mixPeriodic(a, b, t, 360);
    }

    /**
     * Interpolates a value that wraps every {@code period} units, along the
     * shorter way round. Wheel roll, for example, wraps every 45 degrees.
     */
    static int mixPeriodic(int a, int b, float t, int period) {
        int half = period / 2;
        int delta = Math.floorMod(b - a + half, period) - half;
        return a + Math.round(delta * t);
    }

    private static boolean teleported(int dx, int dy, int dz) {
        return Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > TELEPORT_DISTANCE;
    }

    /** The wheel roll drawn at {@code drawn}, for the game's {@code from}, rolled on as the game rolls to {@code to}. */
    private static int rolledOn(int drawn, int from, int to) {
        return drawn + mixPeriodic(from, to, 1F, 45) - from;
    }

    /**
     * Car {@code i}'s {@link #prevWheelTurns} at its pose now: rolled on from
     * the pose before, 0 if it was replaced or jumped, or nothing moves yet.
     */
    private int wheelTurnsNow(int i) {
        ContO c = sceneObjects[i];
        if (!prevFrameValid || c != prevCarRef[i]
                || teleported(c.x - prevCarX[i], c.y - prevCarY[i], c.z - prevCarZ[i])) {
            return 0;
        }
        return prevWheelTurns[i] + (mixPeriodic(prevCarWZY[i], c.wzy, 1F, 45) - c.wzy) / 45;
    }

    /** True if player {@code player}'s camera is drawn eased ({@link #prevTilt}): the TV or orbit view in a race. */
    private boolean tilted(int player) {
        int v = viewOf(player);
        return (v == 1 || v == 2) && ui.fase == Phase.INGAME && !helmetShown(player);
    }

    /**
     * Player {@code player}'s view: 0 the chase view, 1 around the car, 2 the TV view ({@link #view}, and in split
     * screen {@link #view2}). The split screen has a view and a camera for two players (view2, SplitRace.cam2): a
     * player it has none for is drawn as the game has it, never eased from another player's camera.
     */
    private int viewOf(int player) {
        return player == 0 ? view : player == 1 && SplitRace.active != null ? view2 : 0;
    }

    /**
     * How far player {@code player}'s camera {@code to} is drawn turned from the game's own (see
     * {@link #prevTilt}), coming from {@code from} a tick before: half the turn back to it, yaw into
     * {@code out[0]} and pitch into {@code out[1]}; none if the camera jumped or is not eased.
     */
    private void tilt(int player, int[] from, int[] to, float[] out) {
        if (!prevFrameValid || !tilted(player) || teleported(to[0] - from[0], to[1] - from[1], to[2] - from[2])) {
            out[0] = 0F;
            out[1] = 0F;
            return;
        }
        out[0] = (mixAngle(to[3], from[3], 1F) - to[3]) / 2F;
        out[1] = (mixAngle(to[4], from[4], 1F) - to[4]) / 2F;
    }

    /** {@link #tilt} of player {@code player}'s camera now (in Medium, or Player 2's out of it), from the tick before. */
    private void tiltNow(int player, float[] out) {
        lastCamera(player, cameraFrom);
        cameraNow(player, tiltCamera);
        tilt(player, cameraFrom, tiltCamera, out);
    }

    /**
     * Player {@code player}'s camera eased in the span {@code out} ({@link #prevTilt}): from its tilt a tick
     * ago to its tilt now, or with {@code ahead} from now to the run-ahead tick's.
     */
    private void tiltSpan(int player, boolean ahead, PoseSpan out) {
        if (!tilted(player)) {
            return;
        }
        float[] from = tiltBefore;
        if (ahead) {
            tiltNow(player, from);
            tilt(player, out.cameraStart, out.cameraEnd, tiltTo);
        } else {
            from[0] = prevTilt[player][0];
            from[1] = prevTilt[player][1];
            tilt(player, out.cameraStart, out.cameraEnd, tiltTo);
        }
        out.cameraStartFraction[3] = from[0];
        out.cameraStartFraction[4] = from[1];
        out.cameraEndFraction[3] = tiltTo[0];
        out.cameraEndFraction[4] = tiltTo[1];
        out.cameraFractions = true;
    }

    /**
     * Draws all scenery and cars, depth sorted. Anything whose distance was not
     * resolved on the previous pass (newly reset cars, track pieces) is drawn
     * first so it ends up behind everything else.
     */
    /**
     * Draws the scene back to front. Objects out of view (distance 0) are
     * drawn first, in scene order; they update their distance as they draw.
     * The rest go from the farthest to the nearest, and of two at the same
     * distance the later one in the scene first: the order the original's
     * pairwise ranking produced, found by one sort instead of comparing every
     * pair.
     */
    private void drawWorldObjects(Graphics2D g) {
        if (drawKeys.length < nob) {
            drawKeys = new long[nob];
        }
        int count = 0;
        boolean extras = FeatureBridge.drawing; // the extras' polygons go in among the objects
        for (int i = 0; i < nob; i++) {
            int dist = sceneObjects[i].dist;
            if (dist != 0) {
                // ascending by distance, then by index; walked backwards below
                drawKeys[count++] = ((long) dist << 32) | i;
            } else {
                sceneObjects[i].d(g);
                if (extras) FeatureBridge.afterObject(i, sceneObjects[i]);
            }
        }
        Arrays.sort(drawKeys, 0, count);
        for (int k = count - 1; k >= 0; k--) {
            int i = (int) drawKeys[k];
            if (extras) FeatureBridge.beforeObject((int) (drawKeys[k] >>> 32), i, sceneObjects[i]);
            sceneObjects[i].d(g);
            if (extras) FeatureBridge.afterObject(i, sceneObjects[i]);
        }
        if (extras) FeatureBridge.endObjects();
    }

    /**
     * Draws one step of the world, invisibly, at the exact state the last tick
     * left. The original drew the world once at the start of every tick, before
     * the simulation, and the race reads back what drawing did: a car out of
     * view finishes a repair hoop at once, one in view waits for the repair
     * animation, and the HUD's opponent arrows follow what is on screen. Doing
     * that step here, at tick state and never at an interpolated frame, keeps
     * races exactly as they were and independent of the frame rate. Presented
     * frames then draw on top and take their side effects back.
     */
    private void drawSimulationStep() {
        FeatureBridge.stepDraw = true;
        try {
            SplitRace split = SplitRace.active;
            if (split != null) {
                splitSimulationStep(split);
                return;
            }
            Medium.d(stepGraphics);
            drawWorldObjects(stepGraphics);
        } finally {
            FeatureBridge.stepDraw = false;
        }
    }

    /**
     * Split screen's draw step: Player 1's look, as the classic game's, then
     * Player 2's from their own camera. What either player sees is in view
     * (a car on a screen waits for its repair animation, one on neither
     * finishes it at once), and each player's arrow prefers the cars on their
     * own screen.
     */
    private void splitSimulationStep(SplitRace split) {
        if (lookDist.length < nob) {
            lookDist = new int[nob];
        }
        for (int i = 0; i < nob; i++) {
            if (hasDrawAnimation(i)) {
                sceneObjects[i].saveDrawState(); // as they were before anyone looked
            }
        }
        Medium.d(stepGraphics);
        drawWorldObjects(stepGraphics);
        int cars = GameFacts.numberOfPlayers;
        for (int i = 0; i < nob; i++) {
            lookDist[i] = sceneObjects[i].dist;
        }
        System.arraycopy(lookDist, 0, split.onscreen1, 0, cars);
        Medium.swap(split.cam2);
        try {
            Medium.prepareLook();
            for (int i = 0; i < nob; i++) {
                ContO o = sceneObjects[i];
                if (lookDist[i] == 0) {
                    // out of Player 1's view: as Player 2 sees it, from where it was
                    if (hasDrawAnimation(i)) {
                        o.restoreDrawState();
                    }
                    o.d(stepGraphics);
                } else if (i < cars) {
                    // on Player 1's screen: what it does stays as that look left it; Player 2 only measures it
                    o.saveDrawState();
                    o.d(stepGraphics);
                    split.onscreen2[i] = o.dist;
                    o.restoreDrawState();
                    o.dist = lookDist[i];
                    continue;
                }
                if (i < cars) {
                    split.onscreen2[i] = o.dist;
                }
            }
        } finally {
            Medium.swap(split.cam2);
        }
    }

    /** The human the computer cars pace themselves on: car 0, or in split screen whichever player is ahead. */
    private int paceCar() {
        if (GameFacts.humans < 2) {
            return 0;
        }
        if (racers[0].dest != racers[1].dest) {
            return racers[0].dest ? 1 : 0;
        }
        return raceCheckpoints.pos[1] < raceCheckpoints.pos[0] ? 1 : 0;
    }

    /** Places car {@code car}'s player's camera in {@code mode}: 0 chasing, 1 around the car, 2 watching it go by. */
    private void placeCamera(int car, int mode) {
        if (mode == 0) {
            Medium.follow(sceneObjects[car], racers[car].cxz, u[car].lookback);
        } else if (mode == 1) {
            Medium.around(sceneObjects[car], false);
        } else {
            Medium.watch(sceneObjects[car], racers[car].mxz);
        }
    }

    /** End of a split-screen race tick: both players' cameras, then their HUDs. */
    private void splitCameras(SplitRace split) {
        placeCamera(0, view);
        Medium.swap(split.cam2);
        try {
            placeCamera(1, view2);
        } finally {
            Medium.swap(split.cam2);
        }
        renderSplitHud(split);
    }

    /**
     * Split screen's HUD layer: the race's flow once, then each player's HUD
     * in their pane, drawn as on a screen of the pane's shape (see
     * SplitRace#hudShape) with that player's camera and state in place, and
     * the line between the panes.
     */
    private void renderSplitHud(SplitRace split) {
        Graphics2D previous = ui.getTarget();
        hudG.setComposite(AlphaComposite.Clear);
        hudG.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
        hudG.setComposite(AlphaComposite.SrcOver);
        ui.setTarget(hudG);
        if (u[1].enter) {
            // Player 2's controller's Start pauses (and goes on) for both, as Enter does
            u[1].enter = false;
            u[0].enter = true;
        }
        ui.splitFlow(racers, raceCheckpoints, u[0]);
        int canvasW = GameFacts.screenWidth;
        int canvasH = GameFacts.screenHeight;
        int cars = GameFacts.numberOfPlayers;
        boolean side = SplitRace.pictureSide;
        System.arraycopy(raceCheckpoints.onscreen, 0, lookOnscreen, 0, cars);
        // both panes found first: each HUD sets the menus' picture to its own size while it draws
        java.awt.geom.Rectangle2D[] panes = {paneOnCanvas(0, side), paneOnCanvas(1, side)};
        try {
            for (int p = 0; p < 2; p++) {
                java.awt.geom.Rectangle2D pane = panes[p];
                Dimension hud = SplitRace.hudShape(pane.getWidth(), pane.getHeight());
                Graphics2D g = (Graphics2D) hudG.create();
                g.translate(pane.getX(), pane.getY());
                g.scale(pane.getWidth() / hud.width, pane.getHeight() / hud.height);
                g.clipRect(0, 0, hud.width, hud.height);
                GameFacts.screenWidth = hud.width;
                GameFacts.screenHeight = hud.height;
                System.arraycopy(p == 0 ? split.onscreen1 : split.onscreen2, 0, raceCheckpoints.onscreen, 0, cars);
                ui.setTarget(g);
                int me = p;
                boolean chase = viewOf(p) == 0;
                if (p == 1) {
                    Medium.swap(split.cam2);
                }
                try {
                    ui.asPlayer(me, () -> ui.statPlayer(me, racers, raceCheckpoints, u[me], sceneObjects, chase));
                } finally {
                    if (p == 1) {
                        Medium.swap(split.cam2);
                    }
                    g.dispose();
                }
            }
        } finally {
            GameFacts.screenWidth = canvasW;
            GameFacts.screenHeight = canvasH;
            System.arraycopy(lookOnscreen, 0, raceCheckpoints.onscreen, 0, cars);
            ui.setTarget(previous);
        }
        ui.statLightning(raceCheckpoints);
        drawPaneDivider(side);
    }

    /** Player {@code player}'s pane of the race's picture, where the menus' picture (and HUD) has it. */
    private java.awt.geom.Rectangle2D paneOnCanvas(int player, boolean side) {
        Rectangle pane = SplitRace.pane(player, GameFacts.sceneWidth, GameFacts.sceneHeight, side);
        AffineTransform toCanvas = sceneToCanvas();
        return toCanvas == null ? pane : toCanvas.createTransformedShape(pane).getBounds2D();
    }

    /** The line between the panes, on the HUD layer: dark, with the menus' orange down its middle. */
    private void drawPaneDivider(boolean side) {
        java.awt.geom.Rectangle2D first = paneOnCanvas(0, side);
        int thick = Math.max(3, (int) Math.round(GameFacts.screenHeight / 360D));
        hudG.setColor(new Color(0, 0, 0));
        if (side) {
            int x = (int) Math.round(first.getMaxX());
            hudG.fillRect(x - thick / 2 - 1, (int) first.getY(), thick + 2, (int) Math.ceil(first.getHeight()));
            hudG.setColor(new Color(0xde, 0x84, 0x39));
            hudG.fillRect(x - thick / 2 + thick / 3, (int) first.getY(), Math.max(1, thick / 3),
                    (int) Math.ceil(first.getHeight()));
        } else {
            int y = (int) Math.round(first.getMaxY());
            hudG.fillRect((int) first.getX(), y - thick / 2 - 1, (int) Math.ceil(first.getWidth()), thick + 2);
            hudG.setColor(new Color(0xde, 0x84, 0x39));
            hudG.fillRect((int) first.getX(), y - thick / 2 + thick / 3, (int) Math.ceil(first.getWidth()),
                    Math.max(1, thick / 3));
        }
    }

    /**
     * Draws a split-screen race's frame: each player's pane from their
     * camera, the cars and both cameras {@code alpha} of the way from the
     * last tick to this one. For the graphics card both panes go into one
     * recording, each marked as its pane (placed and clipped there by the
     * card); in software, into the menus' picture as the window shows the
     * race's.
     */
    private void renderSplitScene(SplitRace split, float alpha) {
        boolean side = SplitRace.pictureSide;
        if (gpuSceneFrame) {
            sceneRecorder.begin(rd);
        }
        AffineTransform toCanvas = gpuSceneFrame ? null : sceneToCanvas();
        AffineTransform before = rd.getTransform();
        Shape clipBefore = rd.getClip();
        try {
            for (int p = 0; p < 2; p++) {
                Rectangle pane = SplitRace.pane(p, GameFacts.sceneWidth, GameFacts.sceneHeight, side);
                if (gpuSceneFrame) {
                    sceneRecorder.pane(pane);
                } else {
                    rd.setTransform(before);
                    if (toCanvas != null) {
                        rd.transform(toCanvas);
                    }
                    rd.translate(pane.x, pane.y);
                    rd.setClip(0, 0, pane.width, pane.height);
                }
                if (p == 1) {
                    Medium.swap(split.cam2);
                }
                try {
                    renderScene(alpha, p, pane);
                } finally {
                    if (p == 1) {
                        Medium.swap(split.cam2);
                    }
                }
            }
        } finally {
            rd.setTransform(before);
            rd.setClip(clipBefore);
        }
    }

    /**
     * Back at the main menu: split screen is over. One player, car 0's
     * keys, every controller driving the game, and the sound as it was.
     */
    private void endSplit() {
        SplitRace.on = false;
        SplitRace.active = null;
        GameFacts.humans = 1;
        GameFacts.paceCar = 0;
        splitSelecting = false;
        nfm.lit.audio.Sound3D.setSplitSound(nfm.lit.audio.Sound3D.SPLIT_OFF);
        ui.stopIntertrack();
        u[1].falseo();
    }

    /**
     * Renders the in-game scene at an arbitrary presentation time. The frame is
     * drawn and then rolled back, so it changes nothing but the screen: the
     * steps that drawing advances belong to {@link #drawSimulationStep()}.
     *
     * @param alpha 0 = state at the previous simulation tick, 1 = state at the
     *              most recent one
     */
    private void renderIngameScene(float alpha) {
        renderScene(alpha, 0, null);
    }

    /**
     * {@link #renderIngameScene} from player {@code player}'s camera (in
     * place in Medium) into split-screen pane {@code pane}, or with null into
     * the whole picture. A pane is drawn in its own coordinates into what
     * {@link #renderSplitScene} set up: the recording, marked as the pane, or
     * the back buffer, moved to the pane and clipped to it.
     */
    private void renderScene(float alpha, int player, Rectangle pane) {
        final int np = Math.min(GameFacts.numberOfPlayers, savedCarX.length);

        for (int i = 0; i < np; i++) {
            ContO conto = sceneObjects[i];
            savedCarX[i] = conto.x;
            savedCarY[i] = conto.y;
            savedCarZ[i] = conto.z;
            savedCarXZ[i] = conto.xz;
            savedCarXY[i] = conto.xy;
            savedCarZY[i] = conto.zy;
            savedCarWXZ[i] = conto.wxz;
            savedCarWZY[i] = conto.wzy;
        }
        int camX = Medium.x;
        int camY = Medium.y;
        int camZ = Medium.z;
        int camXZ = Medium.xz;
        int camZY = Medium.zy;
        // a frame for the graphics card also gets the exact positions between the whole ones
        Precise.begin(retainedRecording ? recordingRecorder : gpuSceneFrame ? sceneRecorder : null,
                retainedRecording ? recordingScene : null);
        // drawn from the helmet cam: its camera on the car now (below, at the tick before), exactly; the race's is put back
        boolean helmet = player < np && helmetShown(player);
        if (helmet) {
            FeatureBridge.helmetCamera(player, false, savedCarX[player], savedCarY[player], savedCarZ[player],
                    savedCarXZ[player], savedCarXY[player], savedCarZY[player], u[player].lookback, cameraTo,
                    helmetTo);
            placeExactly(cameraTo, helmetTo);
        }
        // the chase view as the player set it: the race's camera moved, for drawing (ChaseCamera)
        boolean chase = !helmet && chaseShown(player);
        int chased = chase ? chasedCar(player) : 0;
        float[] chaseFrom = null;
        float[] chaseTo = null;
        if (chase) {
            ChaseCamera.Track t = ChaseCamera.track(player);
            currentCamera(cameraTo);
            if (FeatureBridge.ahead) { // between this tick and the one played ahead: eased a tick on from now
                chaseFrom = new float[] {t.heading, t.y};
                chaseTo = ChaseCamera.step(t.valid, t.heading, t.y,
                        ChaseCamera.heading(cameraTo, savedCarX[chased], savedCarZ[chased]), savedCarY[chased]);
            } else {
                chaseFrom = t.beforeValid ? new float[] {t.beforeHeading, t.beforeY} : new float[] {t.heading, t.y};
                chaseTo = new float[] {t.heading, t.y};
            }
            ChaseCamera.place(cameraTo, savedCarX[chased], savedCarY[chased], savedCarZ[chased], chaseTo[0],
                    chaseTo[1]);
            Medium.x = cameraTo[0];
            Medium.y = cameraTo[1];
            Medium.z = cameraTo[2];
            Medium.xz = cameraTo[3];
            Medium.zy = cameraTo[4];
        }
        int toX = Medium.x;
        int toY = Medium.y;
        int toZ = Medium.z;
        int toXZ = Medium.xz;
        int toZY = Medium.zy;

        if (prevFrameValid && alpha < 1F) {
            for (int i = 0; i < np; i++) {
                ContO conto = sceneObjects[i];
                if (conto != prevCarRef[i] || teleported(savedCarX[i] - prevCarX[i],
                        savedCarY[i] - prevCarY[i], savedCarZ[i] - prevCarZ[i])) {
                    // new object, respawn or teleport: interpolating would smear the car
                    continue;
                }
                conto.x = mix(prevCarX[i], savedCarX[i], alpha);
                conto.y = mix(prevCarY[i], savedCarY[i], alpha);
                conto.z = mix(prevCarZ[i], savedCarZ[i], alpha);
                conto.xz = mixAngle(prevCarXZ[i], savedCarXZ[i], alpha);
                conto.xy = mixAngle(prevCarXY[i], savedCarXY[i], alpha);
                conto.zy = mixAngle(prevCarZY[i], savedCarZY[i], alpha);
                conto.wxz = mix(prevCarWXZ[i], savedCarWXZ[i], alpha);
                conto.wzy = mixPeriodic(prevCarWZY[i], savedCarWZY[i], alpha, 45) + 45 * prevWheelTurns[i];
                conto.extraRoll = 45 * prevWheelTurns[i];
                if (Precise.on) {
                    Precise.car(i, conto,
                            fraction(prevCarX[i], savedCarX[i], alpha),
                            fraction(prevCarY[i], savedCarY[i], alpha),
                            fraction(prevCarZ[i], savedCarZ[i], alpha),
                            periodicFraction(prevCarXZ[i], savedCarXZ[i], alpha, 360),
                            periodicFraction(prevCarXY[i], savedCarXY[i], alpha, 360),
                            periodicFraction(prevCarZY[i], savedCarZY[i], alpha, 360),
                            fraction(prevCarWXZ[i], savedCarWXZ[i], alpha),
                            periodicFraction(prevCarWZY[i], savedCarWZY[i], alpha, 45));
                }
            }
            lastCamera(player, cameraFrom); // Player 2's camera came from its own last tick
            if (chase) {
                boolean moved = sceneObjects[chased] == prevCarRef[chased] && !teleported(
                        savedCarX[chased] - prevCarX[chased], savedCarY[chased] - prevCarY[chased],
                        savedCarZ[chased] - prevCarZ[chased]);
                ChaseCamera.place(cameraFrom, moved ? prevCarX[chased] : savedCarX[chased],
                        moved ? prevCarY[chased] : savedCarY[chased], moved ? prevCarZ[chased] : savedCarZ[chased],
                        chaseFrom[0], chaseFrom[1]);
            }
            if (helmet) {
                // from the car where it is drawn from: its pose a tick ago, or now if it was replaced or jumped
                boolean moves = sceneObjects[player] == prevCarRef[player] && !teleported(
                        savedCarX[player] - prevCarX[player], savedCarY[player] - prevCarY[player],
                        savedCarZ[player] - prevCarZ[player]);
                if (moves) {
                    FeatureBridge.helmetCamera(player, true, prevCarX[player], prevCarY[player], prevCarZ[player],
                            prevCarXZ[player], prevCarXY[player], prevCarZY[player], u[player].lookback,
                            cameraFrom, helmetFrom);
                } else {
                    FeatureBridge.helmetCamera(player, true, savedCarX[player], savedCarY[player],
                            savedCarZ[player], savedCarXZ[player], savedCarXY[player], savedCarZY[player],
                            u[player].lookback, cameraFrom, helmetFrom);
                }
            }
            int fromX = cameraFrom[0];
            int fromY = cameraFrom[1];
            int fromZ = cameraFrom[2];
            int fromXZ = cameraFrom[3];
            int fromZY = cameraFrom[4];
            // the TV and orbit views eased (prevTilt): from the tilt a tick ago to the tilt now
            float tiltXZ = 0F;
            float tiltZY = 0F;
            if (Precise.on && tilted(player)) {
                tiltCamera[0] = toX;
                tiltCamera[1] = toY;
                tiltCamera[2] = toZ;
                tiltCamera[3] = toXZ;
                tiltCamera[4] = toZY;
                tilt(player, cameraFrom, tiltCamera, tiltTo);
                float[] before = prevTilt[player];
                tiltXZ = before[0] + (tiltTo[0] - before[0]) * alpha;
                tiltZY = before[1] + (tiltTo[1] - before[1]) * alpha;
            }
            if (!teleported(toX - fromX, toY - fromY, toZ - fromZ)) {
                Medium.x = mix(fromX, toX, alpha);
                Medium.y = mix(fromY, toY, alpha);
                Medium.z = mix(fromZ, toZ, alpha);
                Medium.xz = mixAngle(fromXZ, toXZ, alpha);
                Medium.zy = mixAngle(fromZY, toZY, alpha);
                if (Precise.on) {
                    Precise.camX = fraction(fromX, toX, alpha) + helmetShare(helmet, 0, alpha);
                    Precise.camY = fraction(fromY, toY, alpha) + helmetShare(helmet, 1, alpha);
                    Precise.camZ = fraction(fromZ, toZ, alpha) + helmetShare(helmet, 2, alpha);
                    Precise.camXZ = periodicFraction(fromXZ, toXZ, alpha, 360) + helmetShare(helmet, 3, alpha)
                            + tiltXZ;
                    Precise.camZY = periodicFraction(fromZY, toZY, alpha, 360) + helmetShare(helmet, 4, alpha)
                            + tiltZY;
                }
            }
        } else if (prevFrameValid) {
            // a frame at the tick itself (one that came late, or a picture of the tick): the wheels rolled on as
            // the frames before drew them, not at the game's own roll, which turns the hub back 15 degrees when it
            // comes round
            for (int i = 0; i < np; i++) {
                int extraRoll = 45 * wheelTurnsNow(i);
                sceneObjects[i].wzy = savedCarWZY[i] + extraRoll;
                sceneObjects[i].extraRoll = extraRoll;
            }
            // and the TV and orbit views eased as the frames before drew them, at their tilt now (as a kept
            // scene places alpha 1), not at the game's whole degree, which the next tick's frames ease back from
            if (Precise.on && tilted(player)) {
                lastCamera(player, cameraFrom);
                tiltCamera[0] = toX;
                tiltCamera[1] = toY;
                tiltCamera[2] = toZ;
                tiltCamera[3] = toXZ;
                tiltCamera[4] = toZY;
                tilt(player, cameraFrom, tiltCamera, tiltTo);
                Precise.camXZ = tiltTo[0];
                Precise.camZY = tiltTo[1];
            }
        }

        saveSceneDrawState();
        // a split-screen pane sorts by its own last depths, not the other player's; Player 1's distances
        // are the race's own, measured from their camera this tick; the helmet's frames sort by their own
        PaneDepths depths = helmet ? helmetDepths[player] : pane != null ? paneDepths[player] : null;
        if (depths != null) {
            depths.putIn(sceneObjects, nob, helmet || player == 1);
        }
        FeatureBridge.helmetFrame = helmet ? player : -1; // its own car's polygons behind the eyes are not drawn
        FeatureBridge.framePlayer = player;
        if (helmet && !retainedRecording) {
            vignetteArea(frameVignette, player, pane,
                    FeatureBridge.helmetVignette(player, prevFrameValid ? Math.min(alpha, 1F) : 1F));
        }
        // smooth effects: where dust and debris are drawn between the ticks (the kept scene moves them itself)
        EffectTrails.begin(smoothEffects, retainedRecording ? Float.NaN : prevFrameValid ? alpha : 1F);
        // drawn in software straight into the menus' picture: placed as the window shows the race
        AffineTransform toCanvas = retainedRecording || gpuSceneFrame || pane != null ? null : sceneToCanvas();
        AffineTransform canvasBefore = toCanvas == null ? null : rd.getTransform();
        if (toCanvas != null) {
            rd.transform(toCanvas);
        }
        // drawn the picture's (or the pane's) shape, from the same place; the chase view as wide as set
        int gameFocus = Medium.focus_point;
        if (chase) {
            Medium.focus_point = ChaseCamera.focus(gameFocus);
        }
        try (var _ = pane == null ? Medium.shownView() : Medium.paneView(pane.width, pane.height)) {
            Graphics2D target;
            if (retainedRecording) {
                target = recordingRecorder.begin(rd);
            } else if (gpuSceneFrame) {
                target = pane == null ? sceneRecorder.begin(rd) : sceneRecorder; // a pane's recording is begun
            } else {
                target = rd;
            }
            Precise.cameraAngles();
            Medium.d(target);
            Precise.cameraAngles();
            FeatureBridge.beginScene(target, prevFrameValid ? Math.min(alpha, 1.25F) : 1F, sceneObjects);
            drawWorldObjects(target);
        } finally {
            FeatureBridge.endScene();
            FeatureBridge.helmetFrame = -1;
            if (canvasBefore != null) {
                rd.setTransform(canvasBefore);
            }
            EffectTrails.end();
            if (depths != null) {
                depths.takeBack(sceneObjects, nob);
            }
            restoreSceneDrawState();
            Precise.end();
            Medium.focus_point = gameFocus;
        }

        for (int i = 0; i < np; i++) {
            ContO conto = sceneObjects[i];
            conto.x = savedCarX[i];
            conto.y = savedCarY[i];
            conto.z = savedCarZ[i];
            conto.xz = savedCarXZ[i];
            conto.xy = savedCarXY[i];
            conto.zy = savedCarZY[i];
            conto.wxz = savedCarWXZ[i];
            conto.wzy = savedCarWZY[i];
            conto.extraRoll = 0;
        }
        Medium.x = camX;
        Medium.y = camY;
        Medium.z = camZ;
        Medium.xz = camXZ;
        Medium.zy = camZY;
    }

    /**
     * One tick of a race: replaced cars, the invisible draw step the race
     * reads back, collisions, physics, the replay buffer, standings, the AI,
     * the camera and the HUD. The real tick runs it with the latched keys; the
     * speculative tick (see {@link #speculate}) runs it ahead with the keys held
     * now and puts everything back.
     */
    private void advanceRace() {
        int racer = 0;
        do {
            if (racers[racer].newcar) {
                int turnXz = sceneObjects[racer].xz;
                int turnXy = sceneObjects[racer].xy;
                int turnZy = sceneObjects[racer].zy;
                sceneObjects[racer] = new ContO(modelObjects[racers[racer].cn], sceneObjects[racer].x, sceneObjects[racer].y, sceneObjects[racer].z,
                        0);
                sceneObjects[racer].xz = turnXz;
                sceneObjects[racer].xy = turnXy;
                sceneObjects[racer].zy = turnZy;
                racers[racer].newcar = false;
            }
        } while (++racer < GameFacts.numberOfPlayers);

        drawSimulationStep();

        if (ui.starcnt == 0) {
            StaggeredStart.beforeDrive(world, u, GameFacts.numberOfPlayers); // a big custom game's groups not yet gone wait
            if (launchWatch != null) {
                launchWatch.beforeDrive(world.ticksSinceGo, u); // the hidden custom test (CustomGameCheck.Launches)
            }
            int car = 0;
            do {
                int other = 0;
                do {
                    if (other != car) {
                        racers[car].colide(sceneObjects[car], racers[other], sceneObjects[other]);
                    }
                } while (++other < GameFacts.numberOfPlayers);
            } while (++car < GameFacts.numberOfPlayers);
            car = 0;
            do
                racers[car].drive(u[car], sceneObjects[car], raceTrackers, raceCheckpoints);
            while (++car < GameFacts.numberOfPlayers);
            FeatureBridge.raceTick(); // the race extras (powerups), after every car drove
            car = 0;
            do
                raceRecord.rec(sceneObjects[car], car, racers[car].squash, racers[car].lastcolido,
                        racers[car].cntdest);
            while (++car < GameFacts.numberOfPlayers);
            raceCheckpoints.checkstat(racers, sceneObjects, raceRecord, GameFacts.numberOfPlayers);

            // This starts the AI code for all the cars (in split screen, from car 2: car 1 is Player 2's). None
            // in a custom game's practice race: slot 1 is then no car of this race, and outside the race state.
            GameFacts.paceCar = paceCar();
            car = GameFacts.humans;
            if (car < GameFacts.numberOfPlayers) {
                do {
                    if (StaggeredStart.drivesNext(world, car, GameFacts.numberOfPlayers)) {
                        u[car].preform(racers[car], sceneObjects[car], raceCheckpoints, raceTrackers,
                                GameFacts.numberOfPlayers);
                    }
                } while (++car < GameFacts.numberOfPlayers);
            }
            StaggeredStart.afterDrive(world);
        } else {
            if (ui.starcnt == 130) {
                Medium.adv = 1900;
                Medium.zy = 40;
                Medium.vxz = 70;
                pendingWhiteFlash = true;
            }
            if (ui.starcnt != 0)
                ui.starcnt--;
        }
        if (ui.starcnt < 38) {
            SplitRace split = SplitRace.active;
            if (split != null) {
                splitCameras(split);
            } else {
                if (view == 0) {
                    Medium.follow(sceneObjects[ui.spectate], racers[ui.spectate].cxz,
                            u[ui.spectate].lookback);
                    renderHud(u[ui.spectate], true);
                    initMoto(racers, 2, 5);
                }
                if (view == 1) {
                    Medium.around(sceneObjects[ui.spectate], false);
                    renderHud(u[ui.spectate], false);
                }
                if (view == 2) {
                    Medium.watch(sceneObjects[ui.spectate], racers[0].mxz);
                    renderHud(u[ui.spectate], false);
                }
            }
            if (mouses == 1) {
                u[0].enter = true;
                mouses = 0;
            }
            if (ui.starcnt == 36) {
                /*
                 * Tints the countdown portrait with the picture behind it.
                 * The back buffer holds the last presented frame, scene and
                 * HUD, which is what the original grabbed here too. It must
                 * run in this tick: the portrait is drawn from the next one,
                 * and a slow frame can let both ticks run back to back. Only
                 * the part of the picture the portrait reads is drawn into
                 * it: the whole frame in software held this tick up for
                 * 45 ms or more, 1.7 s before the start.
                 */
                syncBackBuffer(GameUi.PORTRAIT_BEHIND);
                ui.blendude((BufferedImage) pictureAtGameSize());
            }
        } else {
            if (world.staggered())
                Medium.around(sceneObjects[StaggeredStart.flybyCar(GameFacts.numberOfPlayers)], true);
            else if (GameFacts.numberOfPlayers < 5)
                Medium.around(sceneObjects[0], true);
            else
                Medium.around(sceneObjects[3], true);
            SplitRace split = SplitRace.active;
            if (split != null) {
                split.cam2.followStatics(); // both panes watch the fly-by
            }
            if (u[0].enter || u[0].handb || split != null && (u[1].enter || u[1].handb)) {
                ui.starcnt = 38;
                u[0].enter = false;
                u[0].handb = false;
                u[1].enter = false;
                u[1].handb = false;
            }
            if (ui.starcnt == 38) {
                if (session != null) {
                    session.countdownStarting();
                }
                ui.raceStats.start(); // the results' numbers count from here, as the replay does
                Medium.startCountdown();
                mouses = 0;
                Medium.vert = false;
                Medium.adv = GameFacts.GAME_WIDTH;
                Medium.vxz = 180;
                raceCheckpoints.checkstat(racers, sceneObjects, raceRecord, GameFacts.numberOfPlayers);
                Medium.follow(sceneObjects[0], racers[0].cxz, 0);
                if (split != null) {
                    Medium.swap(split.cam2);
                    try {
                        Medium.follow(sceneObjects[1], racers[1].cxz, 0);
                    } finally {
                        Medium.swap(split.cam2);
                    }
                    renderSplitHud(split);
                } else {
                    renderHud(u[0], true);
                }
                pendingWhiteFlash = true;
            }
        }
    }

    /**
     * Draws this frame from the scene kept for the tick, recording it first
     * if a tick or a new run-ahead came since: the cars and the camera
     * {@code alpha} of the way between the two poses that
     * {@link #renderIngameScene} (or, with {@code ahead},
     * {@link #renderAheadScene}) draws between; with {@code split}, both
     * panes from their players' cameras, between the poses
     * {@link #renderSplitScene} draws between, in one scene for the card.
     *
     * @return false if this frame has to be drawn the whole way instead
     */
    private boolean drawRetained(SplitRace split, boolean ahead, float alpha) {
        // a picture of the frame on the card is drawn the whole way, to compare with software's; software's own goes on
        if (!RETAINED || !gpuSceneFrame || captureRequested && gpuActive || MOTION_TEST != null || keptBlocked) {
            return false;
        }
        if ((!retainedValid || retainedAhead != ahead) && !recordRetained(split, ahead)) {
            keptBlocked = true; // recording it again for every frame would only fail again until the next tick
            return false;
        }
        long start = System.nanoTime();
        if (split != null) {
            keptPanes.place(alpha, framePose, framePose2);
            shownRecorder = keptPanes.joined;
        } else {
            framePose(alpha, ahead, framePose);
            retainedScene.realize(framePose, retainedRecorder.list().data());
            shownRecorder = retainedRecorder;
        }
        helmetVignettes(split != null ? keptPanes.areas : null, prevFrameValid ? Math.min(alpha, 1F) : 1F,
                frameVignette);
        gpuSceneVersion = keptVersion;
        profilePlaceNanos += System.nanoTime() - start;
        profilePlaces++;
        return true;
    }

    /**
     * Records the scene kept for the frames until the next tick or run-ahead
     * (see RetainedScene); with {@code split}, its two panes (the panes only
     * move with a tick, see fitPicture).
     *
     * @return false if it used drawing the graphics card does not do
     */
    private boolean recordRetained(SplitRace split, boolean ahead) {
        if (split != null) {
            if (keptPanes == null) {
                keptPanes = new KeptPanes();
            }
            measurePanes(split, keptPanes);
            retainedValid = recordPanes(split, keptPanes);
        } else {
            poseSpan(ahead, spanScratch);
            retainedValid = recordKept(ahead, retainedRecorder, retainedScene, spanScratch, 0, null);
        }
        retainedAhead = ahead;
        keptVersion++;
        return retainedValid;
    }

    /**
     * Where split-screen race {@code split}'s panes are in the race's picture
     * now, and the poses each player's is drawn between, into {@code into}.
     */
    private void measurePanes(SplitRace split, KeptPanes into) {
        for (int p = 0; p < 2; p++) {
            into.areas[p] = SplitRace.pane(p, GameFacts.sceneWidth, GameFacts.sceneHeight, SplitRace.pictureSide);
        }
        paneSpan(0, into.areas[0], into.spans[0]);
        Medium.swap(split.cam2);
        try {
            paneSpan(1, into.areas[1], into.spans[1]);
        } finally {
            Medium.swap(split.cam2);
        }
    }

    /**
     * Records each split-screen player's pane kept for the tick into
     * {@code into}, where {@link #measurePanes} put it: from their own
     * camera, in the pane's coordinates; then joins them.
     *
     * @return false if one used drawing the graphics card does not do
     */
    private boolean recordPanes(SplitRace split, KeptPanes into) {
        if (!recordPane(0, into)) {
            return false;
        }
        Medium.swap(split.cam2);
        try {
            if (!recordPane(1, into)) {
                return false;
            }
        } finally {
            Medium.swap(split.cam2);
        }
        into.join();
        return true;
    }

    private boolean recordPane(int player, KeptPanes into) {
        return recordKept(false, into.recorders[player], into.scenes[player], into.spans[player], player,
                into.areas[player]);
    }

    /**
     * Records a scene kept for a whole tick into {@code recorder} and
     * {@code scene}, halfway along {@code span}, the poses
     * {@link #renderIngameScene} (or with {@code ahead},
     * {@link #renderAheadScene}) draws between; with a {@code pane},
     * split-screen player {@code player}'s, from their camera (in place in
     * Medium), in the pane's own coordinates.
     *
     * @return false if it used drawing the graphics card does not do
     */
    private boolean recordKept(boolean ahead, SceneRecorder recorder, RetainedScene scene, PoseSpan span,
            int player, Rectangle pane) {
        long start = System.nanoTime();
        Medium.cullX = RETAINED_MARGIN_X;
        Medium.cullY = RETAINED_MARGIN_Y;
        Medium.allBands = true;
        retainedRecording = true;
        recordingRecorder = recorder;
        recordingScene = scene;
        nfm.lit.features.handling.HandlingFeature.bendStill = true; // every body polygon kept as on springs
        try {
            span.at(RETAINED_AT, scene.recorded);
            // the kept scene is projected as the frames are drawn: in the race's picture (or the pane) as shown
            try (var _ = pane == null ? Medium.shownView() : Medium.paneView(pane.width, pane.height)) {
                scene.begin();
            }
            if (ahead) {
                renderAheadScene(RETAINED_AT);
            } else {
                renderScene(RETAINED_AT, player, pane);
            }
        } finally {
            Medium.cullX = 0;
            Medium.cullY = 0;
            Medium.allBands = false;
            retainedRecording = false;
            recordingRecorder = null;
            recordingScene = null;
            nfm.lit.features.handling.HandlingFeature.bendStill = false;
        }
        profileRecordNanos += System.nanoTime() - start;
        profileRecords++;
        return !recorder.unsupported();
    }

    /**
     * Hands the presenter the scene for the frames to come, when a tick or a
     * change of keys made the last one out of date: the run-ahead tick, the
     * kept scene, the two poses its frames move between, the HUD and the
     * white flash. Game thread only.
     *
     * @return false if this tick's frames have to be drawn the whole way
     */
    private boolean handOverKept() {
        warmUpKept = null; // the presenter's own from here: a warm-up scene not drawn by now is not needed
        // nothing of this race on the screen yet (the pause menu's frames do not end it)
        boolean firstScene = !raceOnScreen && !(racePaused && ui.fase == Phase.INGAME);
        boolean ahead = aheadPossible();
        boolean stale = keptStale || keptAhead != ahead;
        long aheadNanos = 0L;
        if (ahead) {
            long aheadStart = System.nanoTime();
            if (runAheadTick()) {
                aheadNanos = System.nanoTime() - aheadStart;
                profileAheadNanos += aheadNanos;
                profileAheads++;
                stale = true;
            }
        } else {
            aheadValid = false;
        }
        if (!stale) {
            return true;
        }
        SplitRace split = SplitRace.inPicture();
        Presenter.Kept kept = presenter.free();
        kept.split = split != null;
        PoseSpan first = spanScratch;
        PoseSpan second = null;
        if (kept.split) {
            measurePanes(split, kept.panes());
            first = kept.panes.spans[0];
            second = kept.panes.spans[1];
        } else {
            poseSpan(ahead, first);
        }
        first.handedLate = System.nanoTime() - tickStartNanos;
        first.keysNanos = ahead ? aheadKeysNanos : tickKeysNanos;
        presenter.handOverSpan(first, second);
        long handed = System.nanoTime();
        boolean recorded = kept.split ? recordPanes(split, kept.panes)
                : recordKept(ahead, kept.recorder, kept.scene, first, 0, null);
        long keptNanos = System.nanoTime() - handed;
        if (!recorded) {
            keptBlocked = true; // until the next tick
            if (FrameLog.tracingTicks()) {
                FrameLog.handedOver(aheadNanos, handed, keptNanos, 0L, System.nanoTime());
            }
            return false;
        }
        GpuDisplay card = gpu;
        long cardNanos = 0L;
        boolean projecting = card != null && card.projecting();
        // made ready for the card on its own thread while the next tick runs; a race's first scene here, at once
        boolean later = projecting && CARD_THREAD && !firstScene;
        if (later) {
            finishCardJob(); // one at a time, so the frames get the scenes in order
            kept.cardSpan.copyFrom(first);
        } else if (projecting) {
            finishCardJob();
            // made ready for the card here, once, so no frame of the presenter's pays for it
            long projectStart = System.nanoTime();
            projectKept(kept, first);
            cardNanos = System.nanoTime() - projectStart;
            profileProjectNanos += cardNanos;
            profileProjects++;
        } else {
            for (nfm.lit.gpu.ProjectedScene projected : kept.projected) {
                projected.clear();
            }
        }
        keepHud(kept);
        keepVignette(kept);
        kept.flash = pendingWhiteFlash;
        if (pendingWhiteFlash) {
            rd.setColor(new Color(255, 255, 255)); // as the software frame would leave it
            pendingWhiteFlash = false;
        }
        if (firstScene) {
            /*
             * A race's first scene takes longer than a tick to make (the
             * countdown's sees most of the track), and the screen before
             * shows meanwhile: its frames start now, not when the tick was
             * due, or the first ones stand still at the end of a stretch
             * already gone by, and the ticks after it run late to catch up.
             * The ticks are due from here on (see the run loop).
             */
            long now = System.nanoTime();
            long length = tickNanosFor(ui.fase); // a race tick, though the tick that started the race was the menu's
            first.startNanos = now;
            first.lengthNanos = length;
            if (second != null) {
                second.startNanos = now;
                second.lengthNanos = length;
            }
            presenter.handOverSpan(first, second);
            firstSceneNanos = now;
        }
        if (later) {
            presenter.handOverLater(kept);
            Object row = FrameLog.tracingTicks()
                    ? FrameLog.handedOver(aheadNanos, handed, keptNanos, 0L, System.nanoTime()) : null;
            startCardJob(kept, row);
        } else {
            presenter.handOver(kept);
        }
        // what syncBackBuffer redraws in software: this scene, at the moment it was recorded
        shownRecorder = kept.shown();
        gpuSceneHud = kept.hud;
        gpuSceneHudVersion = kept.version;
        gpuSceneFlash = kept.flash;
        backBufferStale = true;
        keptStale = false;
        keptAhead = ahead;
        if (FrameLog.tracingTicks() && !later) {
            FrameLog.handedOver(aheadNanos, handed, keptNanos, cardNanos, System.nanoTime());
        }
        return true;
    }

    /**
     * Makes {@code kept}, recorded and handed over to come, ready for the card
     * on the card scene thread, which then hands it to the presenter: the
     * game thread goes on with the next tick meanwhile, and the frames place
     * the scene before for the new poses until it is ready (as they do while
     * a scene is recorded). {@code row} is its hand-over in the frame log.
     */
    private void startCardJob(Presenter.Kept kept, Object row) {
        if (cardThread == null) {
            cardThread = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "nfm-card-scene");
                t.setDaemon(true);
                t.setPriority(Thread.NORM_PRIORITY + 2);
                return t;
            });
        }
        Presenter p = presenter;
        cardJob = cardThread.submit(() -> {
            long start = System.nanoTime();
            try {
                projectKept(kept, kept.cardSpan);
            } catch (RuntimeException | Error ex) {
                p.dropLater(kept);
                HLogger.error("The scene for the card could not be made ready: " + ex);
                throw ex;
            }
            long done = System.nanoTime();
            cardJobNanos = done - start;
            p.handOverReady(kept);
            FrameLog.madeReady(row, done - start, done);
        });
    }

    /** Waits for the scene being made ready for the card on its own thread, if one is. Game thread. */
    private void finishCardJob() {
        java.util.concurrent.Future<?> job = cardJob;
        if (job == null) {
            return;
        }
        cardJob = null;
        try {
            job.get();
            profileProjectNanos += cardJobNanos;
            profileProjects++;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException ex) {
            keptBlocked = true; // logged there; the game thread draws until the next tick
        }
    }

    /**
     * Makes {@code scene}, kept in {@code recorder}, ready for the card to
     * place (see ProjectedScene): placed for the moment it was recorded,
     * which decides how its polygons are cut, in split-screen pane
     * {@code pane}'s coordinates if it has one; {@code span} is the moments
     * its frames are placed for.
     */
    private static void project(RetainedScene scene, SceneRecorder recorder, nfm.lit.gpu.ProjectedScene into,
            Rectangle pane, PoseSpan span) {
        scene.realize(scene.recorded, recorder.list().data());
        nfm.lit.gpu.ScenePoints points = into.points();
        scene.export(points);
        // where its frames start and stop, for the polygons cut in bands to be checked against
        points.probe = scene.probe(span);
        try {
            into.build(recorder.list(), pane);
        } finally {
            points.probe = null;
        }
    }

    /** See {@link #KEPT_BENCH}: one tick's kept scene, recorded and made ready for the card, timed. */
    private void keptBench() {
        poseSpan(false, benchSpan);
        long start = System.nanoTime();
        if (!recordKept(false, benchRecorder, benchScene, benchSpan, 0, null)) {
            return;
        }
        long recorded = System.nanoTime();
        project(benchScene, benchRecorder, benchProjected, null, benchSpan);
        long done = System.nanoTime();
        benchRecordNanos += recorded - start;
        benchProjectNanos += done - recorded;
        benchRecordMost = Math.max(benchRecordMost, recorded - start);
        benchProjectMost = Math.max(benchProjectMost, done - recorded);
        if (++benchCount == 50) {
            HLogger.info(String.format(java.util.Locale.ROOT,
                    "Kept bench: recorded %.1f ms (most %.1f), for the card %.1f ms (most %.1f) over %d ticks",
                    benchRecordNanos / 1e6D / benchCount, benchRecordMost / 1e6D, benchProjectNanos / 1e6D / benchCount,
                    benchProjectMost / 1e6D, benchCount));
            benchCount = 0;
            benchRecordNanos = 0L;
            benchProjectNanos = 0L;
            benchRecordMost = 0L;
            benchProjectMost = 0L;
        }
    }

    /** True if the presenter can draw this race's frames on its own thread now. */
    private boolean presenterDraws(boolean scene, boolean unpaced) {
        return scene && presenter != null && !unpaced && !keptBlocked && GPU_SCENE && RETAINED && gpuActive
                && gpuRenderer && !ui.debugmode && !captureRequested && MOTION_TEST == null
                && !presenter.failed();
    }

    /**
     * Where {@link #renderIngameScene} puts the cars and the camera for
     * {@code alpha}, without rounding: between the last two ticks, or with
     * {@code ahead} between the last tick and the run-ahead one, as
     * {@link #renderAheadScene} arranges it. A car that was replaced or
     * jumped stays where it is, as there.
     */
    private void framePose(float alpha, boolean ahead, FramePose out) {
        poseSpan(ahead, spanScratch);
        spanScratch.at(alpha, out);
    }

    /**
     * The two poses {@link #renderIngameScene} draws between (with
     * {@code ahead}, those of {@link #renderAheadScene}), and when the frames
     * between them are due, for any thread to place a kept scene with.
     */
    private void poseSpan(boolean ahead, PoseSpan out) {
        poseCars(ahead, out);
        if (ahead) {
            currentCamera(out.cameraStart);
            int[] to = out.cameraEnd;
            to[0] = aheadPoses.camX;
            to[1] = aheadPoses.camY;
            to[2] = aheadPoses.camZ;
            to[3] = aheadPoses.camXZ;
            to[4] = aheadPoses.camZY;
        } else {
            lastCamera(0, out.cameraStart);
            currentCamera(out.cameraEnd);
        }
        helmetSpan(0, out);
        chaseSpan(0, ahead, out);
        tiltSpan(0, ahead, out);
        // placed as frames are drawn: in the picture as it is shown (see Medium.showView)
        placeCamera(out, -GameFacts.sceneMarginX(), -GameFacts.sceneMarginY());
        out.heldNanos = playerHeldNanos();
    }

    /**
     * How long from this tick's start until the player's car can first move
     * ({@link PoseSpan#heldNanos}): the countdown's ticks left, and a big
     * custom game's staggered start's until the player's group goes. 0 once
     * it can, outside a race and in split screen.
     */
    private long playerHeldNanos() {
        if (ui.fase != Phase.INGAME || SplitRace.active != null) {
            return 0L;
        }
        long ticks = ui.starcnt;
        if (world.staggered()) {
            int cars = GameFacts.numberOfPlayers;
            int go = StaggeredStart.launchTick(StaggeredStart.launchGroup(0, cars), world.launchGap);
            ticks += Math.max(0, go - (ui.starcnt > 0 ? 0 : world.ticksSinceGo));
        }
        return ticks * currentTickNanos;
    }

    /**
     * The cars' poses of {@link #poseSpan}, and when its frames are due. A
     * car that was replaced or jumped stays where it is, as in
     * {@link #renderIngameScene}.
     */
    private void poseCars(boolean ahead, PoseSpan out) {
        int np = Math.min(GameFacts.numberOfPlayers, Math.min(prevCarX.length, FramePose.SLOTS));
        out.slots = np;
        out.moving = prevFrameValid;
        out.ahead = ahead;
        out.startNanos = tickStartNanos;
        out.lengthNanos = currentTickNanos;
        for (int i = 0; i < np; i++) {
            ContO c = sceneObjects[i];
            if (ahead) {
                Poses b = aheadPoses;
                // the wheels drawn rolled on, as renderAheadScene draws them
                int roll = c.wzy + 45 * wheelTurnsNow(i);
                if (b.ref[i] != c) {
                    out.setCar(i, PoseSpan.AT_START, c.x, c.y, c.z, c.xz, c.xy, c.zy, c.wxz, roll); // replaced ahead
                } else if (teleported(b.x[i] - c.x, b.y[i] - c.y, b.z[i] - c.z)) {
                    out.setCar(i, PoseSpan.AT_END, b.x[i], b.y[i], b.z[i], b.xz[i], b.xy[i], b.zy[i], b.wxz[i], b.wzy[i]);
                } else {
                    out.setCarStart(i, c.x, c.y, c.z, c.xz, c.xy, c.zy, c.wxz, roll);
                    out.setCar(i, PoseSpan.MOVING, b.x[i], b.y[i], b.z[i], b.xz[i], b.xy[i], b.zy[i], b.wxz[i],
                            prevFrameValid ? rolledOn(roll, c.wzy, b.wzy[i]) : b.wzy[i]);
                }
            } else if (c != prevCarRef[i] || teleported(c.x - prevCarX[i], c.y - prevCarY[i], c.z - prevCarZ[i])) {
                out.setCar(i, PoseSpan.AT_END, c.x, c.y, c.z, c.xz, c.xy, c.zy, c.wxz, c.wzy);
            } else {
                // the wheels drawn rolled on, as renderScene draws them; with nothing moving yet, the game's own
                int roll = prevCarWZY[i] + 45 * prevWheelTurns[i];
                out.setCarStart(i, prevCarX[i], prevCarY[i], prevCarZ[i], prevCarXZ[i], prevCarXY[i], prevCarZY[i],
                        prevCarWXZ[i], roll);
                out.setCar(i, PoseSpan.MOVING, c.x, c.y, c.z, c.xz, c.xy, c.zy, c.wxz,
                        prevFrameValid ? rolledOn(roll, prevCarWZY[i], c.wzy) : c.wzy);
            }
            FeatureBridge.bodyPose(i, i, out);
        }
    }

    /**
     * As {@link #poseSpan} (no run-ahead in split screen) for split-screen
     * player {@code player}'s pane {@code pane}: their camera, in place in
     * Medium, from its own last tick, as {@link #renderScene} moves it.
     */
    private void paneSpan(int player, Rectangle pane, PoseSpan out) {
        poseCars(false, out);
        out.heldNanos = 0L; // split screen's frames are never shown behind (PlayOut)
        lastCamera(player, out.cameraStart);
        currentCamera(out.cameraEnd);
        helmetSpan(player, out);
        chaseSpan(player, false, out);
        tiltSpan(player, false, out);
        // placed as the pane is drawn (see Medium.paneView)
        placeCamera(out, GameFacts.GAME_WIDTH / 2 - pane.width / 2, GameFacts.GAME_HEIGHT / 2 - pane.height / 2);
    }

    /**
     * With player {@code player}'s frames drawn from the helmet cam, its
     * camera for the span {@code out} (whose cars are posed): exactly, on the
     * player's car as the span poses it at the start and at the end, with the
     * head as it was after the tick before and after the last one, as
     * {@link #renderScene} places it. Otherwise the game's own camera, as set.
     */
    private void helmetSpan(int player, PoseSpan out) {
        out.wholeCamera();
        if (player >= out.slots || !helmetShown(player)) {
            return;
        }
        int mode = out.mode[player];
        int[][] a = mode == PoseSpan.AT_END ? out.end : out.start;
        int[][] b = mode == PoseSpan.AT_START ? out.start : out.end;
        int lookback = u[player].lookback;
        FeatureBridge.helmetCamera(player, true, a[0][player], a[1][player], a[2][player], a[3][player],
                a[4][player], a[5][player], lookback, out.cameraStart, out.cameraStartFraction);
        FeatureBridge.helmetCamera(player, false, b[0][player], b[1][player], b[2][player], b[3][player],
                b[4][player], b[5][player], lookback, out.cameraEnd, out.cameraEndFraction);
        out.cameraFractions = true;
    }

    /**
     * With player {@code player}'s frames drawn from the chase view as the
     * player set it, its camera for the span {@code out} (whose cars are
     * posed), at the start and at the end, as {@link #renderScene} moves it.
     */
    private void chaseSpan(int player, boolean ahead, PoseSpan out) {
        if (!chaseShown(player) || helmetShown(player)) {
            return;
        }
        int car = chasedCar(player);
        if (car >= out.slots) {
            return;
        }
        ChaseCamera.Track t = ChaseCamera.track(player);
        int mode = out.mode[car];
        int[][] a = mode == PoseSpan.AT_END ? out.end : out.start;
        int[][] b = mode == PoseSpan.AT_START ? out.start : out.end;
        float[] from;
        float[] to;
        if (ahead) {
            from = new float[] {t.heading, t.y};
            to = ChaseCamera.step(t.valid, t.heading, t.y, ChaseCamera.heading(out.cameraEnd, b[0][car], b[2][car]),
                    b[1][car]);
        } else {
            from = t.beforeValid ? new float[] {t.beforeHeading, t.beforeY} : new float[] {t.heading, t.y};
            to = new float[] {t.heading, t.y};
        }
        ChaseCamera.place(out.cameraStart, a[0][car], a[1][car], a[2][car], from[0], from[1]);
        ChaseCamera.place(out.cameraEnd, b[0][car], b[1][car], b[2][car], to[0], to[1]);
    }

    /**
     * True if player {@code player}'s frames are drawn from the chase view
     * moved as the player set it (ChaseCamera): set other than the game's
     * own, the race under way (not the fly-by) and the chase view chosen.
     */
    private boolean chaseShown(int player) {
        return !ChaseCamera.classic() && ui.fase == Phase.INGAME && ui.starcnt < 38
                && viewOf(player) == 0 && (player == 0 || SplitRace.active != null);
    }

    /** The car player {@code player}'s chase view follows: their own, or the one watched after the end. */
    private int chasedCar(int player) {
        return SplitRace.active != null ? player : ui.spectate;
    }

    /** A real race tick begins and ends: the chase views' easing steps (ChaseCamera). */
    private void chaseTickEnded() {
        int[] cam = new int[5];
        currentCamera(cam);
        int car = chasedCar(0);
        ChaseCamera.tickEnded(0, chaseShown(0) && !helmetShown(0), cam, sceneObjects[car].x, sceneObjects[car].y,
                sceneObjects[car].z);
        SplitRace split = SplitRace.active;
        if (split != null) {
            cam[0] = split.cam2.x();
            cam[1] = split.cam2.y();
            cam[2] = split.cam2.z();
            cam[3] = split.cam2.xz();
            cam[4] = split.cam2.zy();
            ChaseCamera.tickEnded(1, chaseShown(1) && !helmetShown(1), cam, sceneObjects[1].x, sceneObjects[1].y,
                    sceneObjects[1].z);
        }
    }

    /**
     * True if player {@code player}'s frames are drawn from the helmet cam:
     * chosen with the view key, the extra on in this race, the race under
     * way (not the fly-by before the countdown) and the player's own car in
     * view (not another's watched after the end).
     */
    private boolean helmetShown(int player) {
        return helmetView[player] && ui.fase == Phase.INGAME && ui.starcnt < 38
                && (player != 0 || ui.spectate == 0) && FeatureBridge.helmetReady(player);
    }

    /** The camera in Medium at {@code cam}, and on an exact frame {@code fraction} past it. */
    private static void placeExactly(int[] cam, float[] fraction) {
        Medium.x = cam[0];
        Medium.y = cam[1];
        Medium.z = cam[2];
        Medium.xz = cam[3];
        Medium.zy = cam[4];
        if (Precise.on) {
            Precise.camX = fraction[0];
            Precise.camY = fraction[1];
            Precise.camZ = fraction[2];
            Precise.camXZ = fraction[3];
            Precise.camZY = fraction[4];
        }
    }

    /** How far past its whole values the helmet's camera is, value {@code k} (x, y, z, xz, zy), at {@code alpha}. */
    private float helmetShare(boolean helmet, int k, float alpha) {
        return helmet ? helmetFrom[k] + (helmetTo[k] - helmetFrom[k]) * alpha : 0F;
    }

    /** Where split-screen player {@code player}'s camera (the first's out of split screen) was at the last tick. */
    private void lastCamera(int player, int[] into) {
        boolean second = player == 1;
        into[0] = second ? prevCam2X : prevCamX;
        into[1] = second ? prevCam2Y : prevCamY;
        into[2] = second ? prevCam2Z : prevCamZ;
        into[3] = second ? prevCam2XZ : prevCamXZ;
        into[4] = second ? prevCam2ZY : prevCamZY;
    }

    /**
     * Where player {@code player}'s camera is now, between the frames: in
     * Medium, or in split screen Player 2's out of it (SplitRace.cam2), as
     * {@link #lastCamera} has it a tick before. x, y, z, xz, zy.
     */
    private static void cameraNow(int player, int[] into) {
        SplitRace split = SplitRace.active;
        if (player == 1 && split != null) {
            into[0] = split.cam2.x();
            into[1] = split.cam2.y();
            into[2] = split.cam2.z();
            into[3] = split.cam2.xz();
            into[4] = split.cam2.zy();
        } else {
            currentCamera(into);
        }
    }

    /** Where the camera in Medium is now: x, y, z, xz, zy. */
    private static void currentCamera(int[] into) {
        into[0] = Medium.x;
        into[1] = Medium.y;
        into[2] = Medium.z;
        into[3] = Medium.xz;
        into[4] = Medium.zy;
    }

    /**
     * Finishes the camera of {@code out}, its start and end poses filled in
     * the game's own view: moving unless it jumped, and moved by
     * {@code shiftX, shiftY} into the view the frames are drawn in.
     */
    private static void placeCamera(PoseSpan out, int shiftX, int shiftY) {
        int[] from = out.cameraStart;
        int[] to = out.cameraEnd;
        out.cameraMode = teleported(to[0] - from[0], to[1] - from[1], to[2] - from[2]) ? PoseSpan.AT_END
                : PoseSpan.MOVING;
        from[0] += shiftX;
        to[0] += shiftX;
        from[1] += shiftY;
        to[1] += shiftY;
    }

    /** How often the game thread looks at the keys while the presenter draws, for a new run-ahead tick. */
    private static final long KEY_CHECK_NANOS = 2_000_000L;

    /**
     * The thread that owns the graphics card and puts every frame on screen
     * through it.
     * <p>
     * Frames the game thread draws (menus, and races whenever a race frame
     * has to be drawn the whole way) it shows while the game thread waits,
     * as before. Races it draws on its own: the game thread hands it a
     * {@link Kept} scene after each tick and each new run-ahead tick, and it
     * places that scene for the moment each frame is due and shows it, at
     * the display's rate. So ticks, the run-ahead tick and recording the
     * scene, all on the game thread, never hold a frame back, and a frame
     * waiting for the display never holds a tick back. While the next tick
     * is being worked out, frames carry the motion on a little past the end
     * of the last one (see {@link PoseSpan#MAX_CARRY_ON}).
     */
    private final class Presenter implements Runnable {

        /** A scene kept for a tick, with what its frames need; owned by one thread at a time. */
        final class Kept {
            final SceneRecorder recorder = new SceneRecorder();
            final RetainedScene scene = new RetainedScene();
            /** Made ready for the card to place, when the card does: the scene, or each split-screen pane. */
            final nfm.lit.gpu.ProjectedScene[] projected = {new nfm.lit.gpu.ProjectedScene(),
                new nfm.lit.gpu.ProjectedScene()};
            private final nfm.lit.gpu.ProjectedScene[] whole = {projected[0]};
            /** A split-screen race's two panes, kept instead of {@link #recorder}'s one scene when {@link #split}. */
            private KeptPanes panes;
            boolean split;
            BufferedImage hud;
            boolean flash;
            long version;
            /** The helmet cam's darkened edges as the tick before ends (see keepVignette), and how dark at the end. */
            final float[] vignette = new float[2 * VIGNETTE_VALUES];
            final float[] vignetteEnd = new float[2];
            /** The span its scene was made for ({@link Presenter#spanVersion}); see {@link #stencilBands}. */
            long spanVersion;
            /** Its own copy of the span its scene is made ready for the card with, on the card scene thread. */
            final PoseSpan cardSpan = new PoseSpan();

            /** Its {@link #panes}, made the first time a split-screen race needs them. */
            KeptPanes panes() {
                if (panes == null) {
                    panes = new KeptPanes();
                }
                return panes;
            }

            /** The recording its frames show, and the back buffer gets. */
            SceneRecorder shown() {
                return split ? panes.joined : recorder;
            }

            /** What the card places for its frames: the scene, or both panes. */
            nfm.lit.gpu.ProjectedScene[] cardScenes() {
                return split ? projected : whole;
            }

            /** True if it was made ready for the card to place. */
            boolean onCard() {
                for (nfm.lit.gpu.ProjectedScene p : cardScenes()) {
                    if (!p.built()) {
                        return false;
                    }
                }
                return true;
            }

            /** Places its corners here: the first player's for {@code first}, in split screen the second's for {@code second}. */
            void place(FramePose first, FramePose second) {
                if (split) {
                    panes.place(first, second);
                } else {
                    scene.realize(first, recorder.list().data());
                }
            }

            /**
             * Whether its band polygons are filled with the stencil this frame:
             * when the frame is placed for a later span than its scene was
             * made for (the next tick's, handed over before that tick's scene
             * is made), whose corners its bands were not checked for.
             */
            void stencilBands(long placedSpan) {
                boolean on = placedSpan != spanVersion;
                for (nfm.lit.gpu.ProjectedScene p : cardScenes()) {
                    p.stencilBands(on);
                }
            }

            /** As {@link #place}, only what the frame's moment changes: the card places the points with it. */
            void frameConstants(FramePose first, FramePose second) {
                if (split) {
                    panes.scenes[0].frameConstants(first, projected[0].points());
                    panes.scenes[1].frameConstants(second, projected[1].points());
                } else {
                    scene.frameConstants(first, projected[0].points());
                }
            }
        }

        /*
         * four, so one is drawn, one waits, one is being made ready for the
         * card on the card scene thread and the game thread fills the fourth
         */
        private final Kept[] kept = {new Kept(), new Kept(), new Kept(), new Kept()};
        private final Object lock = new Object();
        /* guarded by lock */
        private Kept drawing;
        private Kept latest;
        /** Being made ready for the card on the card scene thread, not yet handed over. */
        private Kept building;
        private final PoseSpan handedSpan = new PoseSpan();
        /** Split screen's second player's; the first's when it is not split. */
        private final PoseSpan handedSpan2 = new PoseSpan();
        private long spanVersion;
        /* every real tick's poses as the game thread hands them over (handOverTick), the last PlayOut.KEPT */
        private final PoseSpan[] tickSpans = new PoseSpan[PlayOut.KEPT];
        private final long[] tickHandedAt = new long[PlayOut.KEPT];
        private long tickCount;
        /** The frames show a race again after none did: {@link #playOut} goes on from where it was. */
        private boolean playOutReset = true;
        private boolean job;
        private boolean jobCapture;
        private boolean jobDone;
        private boolean jobShown;
        /** The game thread wants races drawn here. */
        private volatile boolean races;
        /** A race frame could not be shown: the game thread draws until a frame of its own is shown again. */
        private volatile boolean failed;

        private final Thread thread = new Thread(this, "nfm-presenter");
        private final PreciseSleep sleep = new PreciseSleep();
        private final FramePose pose = new FramePose();
        private final FramePose pose2 = new FramePose();
        /** The darkened edges of the frame being drawn here. */
        private final float[] shade = new float[2 * VIGNETTE_VALUES];
        private final FramePose carried = new FramePose();
        /** How far behind the frames are shown while the player's car is held; presenter thread. */
        private final PlayOut playOut = new PlayOut();
        /** The ticks {@link #playOut} has taken of {@link #tickSpans}. */
        private long ticksTaken;
        /** -Dnfm.projectiontest=N: compares N frames placed on the card with the same frames placed here. */
        private int projectionTests = Integer.getInteger("nfm.projectiontest", 0);
        private int projectionTestFrame;
        /** -Dnfm.depthshots=N: draws N frames on the card without and then with its depth test. */
        private int depthShots = Integer.getInteger("nfm.depthshots", 0);
        private int depthShotFrame;
        /* the span frames are placed with, and the one before it for the profile */
        private final PoseSpan span = new PoseSpan();
        private final PoseSpan previousSpan = new PoseSpan();
        /** Split screen's second player's span, as {@link #handedSpan2}. */
        private final PoseSpan span2 = new PoseSpan();
        private long placedSpanVersion = -1L;
        private boolean spanChanged;
        private long flashedVersion = -1L;
        private long nextFrameNanos;
        private long lastShownNanos;
        /**
         * How long a frame takes from being placed to reaching the screen,
         * smoothed, by its place after the card got a new kept scene (0 for
         * the frame that sends it, up to {@link #SHOW_PLACES} - 1 for all from
         * there on): the frame that sends a tick's scene (1-3 MB) and HUD takes
         * 4-6 ms longer than the others, and in split screen, with two panes
         * to send, the two frames after it wait 3-5 ms more on the card still
         * busy with it. Each frame is placed for that moment, or the ones
         * around a new scene show the race that much earlier than the rest: at
         * 120 fps about one countdown frame in eight was off even by over
         * 4 ms, in split screen one in eleven after that.
         */
        private final long[] showNanos = new long[SHOW_PLACES];
        /** The last frame's place after a new kept scene, see {@link #showNanos}. */
        private int shownPlace;
        /** The kept scene the last frame showed, to tell a frame with a new one. */
        private long shownVersion = -1L;

        /* the profile, presenter thread only */
        private int statFrames;
        private long statPlaceNanos;
        private long statShowNanos;
        private int statCarried;
        private final double[] statCorrections = new double[1024];
        private final double[] statHandedLate = new double[1024];
        private int statCorrectionCount;
        private final long[] statGaps = new long[4096];
        private int statGapCount;
        /* key change to the first frame shown that has it */
        private final long[] statKeys = new long[256];
        private int statKeyCount;
        private long keysShown = -1L;
        private long statSince = System.nanoTime();

        Presenter() {
            for (int i = 0; i < tickSpans.length; i++) {
                tickSpans[i] = new PoseSpan();
            }
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY + 2);
        }

        void start() {
            thread.start();
        }

        boolean failed() {
            return failed;
        }

        boolean drawingRaces() {
            return races && !failed;
        }

        /** Game thread: a kept scene neither drawn nor waiting, to record the next one into. */
        Kept free() {
            synchronized (lock) {
                for (Kept k : kept) {
                    if (k != drawing && k != latest && k != building) {
                        return k;
                    }
                }
            }
            throw new IllegalStateException("no kept scene free");
        }

        /**
         * Game thread: the cars and the camera move as {@code s} from now on.
         * Handed over as soon as a tick has run, before its scene is
         * recorded, so frames never carry the last tick's motion on for
         * longer than the tick took: until the new scene comes, they place
         * the last one, which reaches well past the picture's edges, for the
         * new poses. In split screen {@code second} is the second player's
         * pane's, null otherwise.
         */
        void handOverSpan(PoseSpan s, PoseSpan second) {
            synchronized (lock) {
                handedSpan.copyFrom(s);
                handedSpan2.copyFrom(second != null ? second : s);
                spanVersion++;
            }
        }

        /**
         * Game thread: a real tick has run (not the run-ahead one), and moved
         * the cars and the camera as {@code s}. Every tick's are kept, so
         * frames shown behind the race while the player's car is held move
         * through each one ({@link PlayOut}), however late and bunched they come.
         */
        void handOverTick(PoseSpan s, long now) {
            synchronized (lock) {
                int at = (int) (tickCount % PlayOut.KEPT);
                tickSpans[at].copyFrom(s);
                tickHandedAt[at] = now;
                tickCount++;
            }
        }

        /** Game thread: {@code k} is the scene for the frames from now on, made for the span handed over last. */
        void handOver(Kept k) {
            synchronized (lock) {
                k.version = ++keptVersion;
                k.spanVersion = spanVersion;
                latest = k;
                lock.notifyAll();
            }
        }

        /**
         * Game thread: {@code k}, made for the span handed over last, is
         * the scene for the frames once the card scene thread has made it
         * ready for the card ({@link #handOverReady}); until then the frames
         * place the one before for the newer spans.
         */
        void handOverLater(Kept k) {
            synchronized (lock) {
                k.version = ++keptVersion;
                k.spanVersion = spanVersion;
                building = k;
            }
        }

        /** Card scene thread: {@code k} of {@link #handOverLater} is ready; the frames show it while races are drawn here. */
        void handOverReady(Kept k) {
            synchronized (lock) {
                if (building == k) {
                    building = null;
                }
                if (races) {
                    latest = k;
                    lock.notifyAll();
                }
            }
        }

        /** Card scene thread: {@code k} of {@link #handOverLater} could not be made ready; it is free again. */
        void dropLater(Kept k) {
            synchronized (lock) {
                if (building == k) {
                    building = null;
                }
            }
        }

        /** Game thread: whether races are drawn here from the kept scenes. */
        void drawRaces(boolean on) {
            if (races == on) {
                return;
            }
            synchronized (lock) {
                races = on;
                playOutReset = true; // shown behind from where the last frame was, with what comes from now on
                if (!on) {
                    latest = null; // a later race starts from a scene handed over then
                }
                lock.notifyAll();
            }
        }

        /**
         * Game thread: shows the frame it drew, as {@link #presentOnGpu},
         * here while the game thread waits.
         *
         * @return false if the frame has to be drawn in software
         */
        boolean show(boolean capture) {
            synchronized (lock) {
                jobCapture = capture;
                jobDone = false;
                job = true;
                lock.notifyAll();
                boolean interrupted = false;
                while (!jobDone) {
                    try {
                        lock.wait();
                    } catch (InterruptedException ex) {
                        interrupted = true;
                    }
                }
                if (interrupted) {
                    Thread.currentThread().interrupt();
                }
                if (jobShown) {
                    failed = false;
                }
                return jobShown;
            }
        }

        @Override
        public void run() {
            if (!HIDDEN_RUN) {
                WindowsScheduling.joinGamesTask(false);
            }
            // the loading screen's frames come through here too, before the game loop begins
            while (!(loopBegun && exwist)) {
                boolean doJob;
                Kept frame = null;
                synchronized (lock) {
                    if (!job && !(races && latest != null && !failed)) {
                        try {
                            lock.wait(20L);
                        } catch (InterruptedException ex) {
                            return;
                        }
                    }
                }
                // before the frame's scene and span are picked: a waiter let in after that would leave it showing older ones
                letPresentLockWaitersIn();
                synchronized (lock) {
                    doJob = job;
                    if (!doJob && races && !failed && latest != null) {
                        drawing = latest;
                        frame = drawing;
                        if (placedSpanVersion != spanVersion) {
                            previousSpan.copyFrom(span);
                            span.copyFrom(handedSpan);
                            span2.copyFrom(handedSpan2);
                            spanChanged = placedSpanVersion != -1L;
                            placedSpanVersion = spanVersion;
                        }
                        takeTicks();
                    }
                }
                if (doJob) {
                    boolean shown;
                    try {
                        shown = presentOnGpu(jobCapture);
                    } catch (RuntimeException | LinkageError ex) {
                        HLogger.warn("The graphics card stopped drawing, drawing in software: " + ex);
                        shown = false;
                    }
                    synchronized (lock) {
                        jobShown = shown;
                        job = false;
                        jobDone = true;
                        lock.notifyAll();
                    }
                } else if (frame != null) {
                    drawFrame(frame);
                } else {
                    releaseIfWindowGone();
                }
            }
        }

        /** Lets go of the card when the window it draws in goes or the renderer is switched off, as presentOnGpu does. */
        private void releaseIfWindowGone() {
            synchronized (presentLock) {
                if (gpu != null && (!gpuRenderer || gpuWindowGeneration != windowGeneration)) {
                    boolean stillSameWindow = gpuWindowGeneration == windowGeneration;
                    closeGpu();
                    if (stillSameWindow) {
                        RunApp.recreateWindow(); // a window Direct3D has drawn in cannot go back to GDI
                    }
                }
            }
        }

        /** Under {@link #lock}: the ticks handed over since the last frame, to {@link #playOut}. */
        private void takeTicks() {
            if (playOutReset) {
                playOutReset = false;
                playOut.resume();
                ticksTaken = tickCount;
            }
            for (long c = Math.max(ticksTaken, tickCount - PlayOut.KEPT); c < tickCount; c++) {
                int at = (int) (c % PlayOut.KEPT);
                playOut.add(tickSpans[at], tickHandedAt[at]);
            }
            ticksTaken = tickCount;
        }

        /** Places the kept scene for now, shows it and waits for the next frame. */
        private void drawFrame(Kept k) {
            long start = System.nanoTime();
            // 0: the card gets this scene with this frame
            int place = k.version != shownVersion ? 0 : Math.min(shownPlace + 1, SHOW_PLACES - 1);
            long showAt = start + showNanos[place];
            // while the player's car is held, a little behind the race, where every tick has come (PlayOut)
            long behind = k.split || !PLAY_OUT ? 0L : playOut.delay(showAt, span, showNanos[place]);
            PoseSpan placedFor = span;
            float alpha;
            if (behind > 0L && playOut.pick(showAt + (span.ahead ? span.lengthNanos : 0L) - behind, span)) {
                placedFor = playOut.chosen;
                alpha = playOut.alpha;
            } else {
                alpha = span.alphaAt(showAt, true);
            }
            if (alpha > 1F) {
                statCarried++;
            }
            placedFor.at(alpha, pose);
            if (PROFILE_LOOP && spanChanged && placedFor == span) {
                // how far the motion carried on from the last tick was from where the new one has things
                previousSpan.at(previousSpan.alphaAt(showAt, true), carried);
                if (statCorrectionCount < statCorrections.length) {
                    statCorrections[statCorrectionCount] = difference(carried, pose);
                    statHandedLate[statCorrectionCount++] = span.handedLate / 1e6D;
                }
            }
            spanChanged = false;
            GpuDisplay card = gpu;
            boolean onCard = card != null && card.projecting() && k.onCard();
            if (k.split) {
                span2.at(alpha, pose2); // the second player's pane, from their camera
            }
            if (!onCard || projectionTests > 0) {
                k.place(pose, pose2);
            }
            if (onCard) {
                // the card places every point: only what the frame's moment changes goes to it
                long bandsFor = placedFor == span ? placedSpanVersion : -2L; // a tick behind: not the scene's span
                k.stencilBands(bandsFor);
                k.frameConstants(pose, pose2);
                if (projectionTests > 0 && ++projectionTestFrame % 30 == 0) {
                    projectionTests--;
                    testProjection(k, bandsFor != k.spanVersion, alpha);
                }
                if (depthShots > 0 && ++depthShotFrame % 30 == 0) {
                    depthShots--;
                    depthShot(k);
                }
            }
            boolean flash = k.flash && k.version != flashedVersion;
            if (flash) {
                flashedVersion = k.version;
            }
            float share = Math.max(0F, Math.min(1F, alpha));
            System.arraycopy(k.vignette, 0, shade, 0, shade.length);
            for (int p = 0; p < 2; p++) {
                int at = p * VIGNETTE_VALUES + 4;
                shade[at] += (k.vignetteEnd[p] - shade[at]) * share;
            }
            long placed = System.nanoTime();
            boolean shown;
            try {
                shown = showOnGpu(false, k.shown().list(), onCard ? k.cardScenes() : null, k.hud, k.version, k.version,
                        flash, shade, true, placedFor.motionAt(alpha), showAt);
            } catch (RuntimeException | LinkageError ex) {
                HLogger.warn("The graphics card stopped drawing a race: " + ex);
                shown = false;
            }
            long end = System.nanoTime();
            if (!shown) {
                failed = true; // the game thread takes over and finds out why
                return;
            }
            // a stall (the card held the frame up, the thread waited) is not what the next frame will take
            long reached = Math.min(end - start, MAX_SHOW_GUESS_NANOS);
            // a place near the new scene comes once a tick; the last one, for all the rest, several times
            showNanos[place] += (reached - showNanos[place]) / (place < SHOW_PLACES - 1 ? 4L : 16L);
            shownPlace = place;
            shownVersion = k.version;
            if (placedFor.keysNanos != keysShown) {
                long took = end - placedFor.keysNanos;
                // a change more than a second old is from before the race (or a pause), not a frame late
                if (keysShown != -1L && took < 1_000_000_000L && statKeyCount < statKeys.length) {
                    statKeys[statKeyCount++] = took;
                }
                keysShown = placedFor.keysNanos;
            }
            statFrames++;
            statPlaceNanos += placed - start;
            statShowNanos += end - placed;
            if (lastShownNanos != 0L && statGapCount < statGaps.length) {
                statGaps[statGapCount++] = end - lastShownNanos;
            }
            lastShownNanos = end;
            if (PROFILE_LOOP && end - statSince >= 2_000_000_000L) {
                report(end);
            }
            pace(end);
        }

        /**
         * Draws this frame twice, placed here and on the card, and logs how
         * many pixels differ: the proof that placing on the card shows what
         * placing here does. The pictures of the first frame that differs
         * most go to the autotest folder, and those of every frame that
         * differs by more than {@link #PROJECTION_KEEP}, numbered as the log
         * numbers the comparisons, with a third picture of where they differ;
         * the log line says where that is, in which split-screen pane, whether
         * the frame filled its band polygons with the stencil ({@code bands})
         * and how far between its ticks it was placed ({@code alpha}).
         */
        private void testProjection(Kept k, boolean bands, float alpha) {
            if (!showOnGpu(true, k.shown().list(), null, k.hud, -1L, -1L, false, null, true, FrameLog.NO_MOTION,
                    0L)) {
                return;
            }
            BufferedImage here = capturedGpuScene;
            // placed here, the scene is drawn in the game's order alone: the card's the same, without its depth test
            BufferedImage onCard = cardShot(k, false);
            if (!comparable(here, onCard)) {
                HLogger.warn("Projection test: no pictures to compare");
                return;
            }
            int w = here.getWidth();
            int h = here.getHeight();
            int[] a = here.getRGB(0, 0, w, h, null, 0, w);
            int[] b = onCard.getRGB(0, 0, w, h, null, 0, w);
            Rectangle[] areas = k.split ? k.panes().areas : null;
            Difference d = difference(a, b, w, h, areas);
            double share = 100D * d.count() / a.length;
            int n = ++projectionCompared;
            HLogger.info(String.format("Projection test %d: %d of %d pixels differ (%.4f%%), at most by %d%s%s;"
                    + " bands %s, alpha %.3f; points by kind %s", n, d.count(), a.length, share, d.worst(), d.box(),
                    areas == null ? "" : ", by pane " + Arrays.toString(d.byPane()), bands ? "stencilled" : "plain",
                    alpha, pointKinds(k)));
            boolean keep = share > PROJECTION_KEEP;
            if (share > projectionWorst || keep) {
                try {
                    java.io.File folder = autotestFolder();
                    if (share > projectionWorst) {
                        projectionWorst = share;
                        ImageIO.write(here, "png", new java.io.File(folder, "projection-here.png"));
                        ImageIO.write(onCard, "png", new java.io.File(folder, "projection-card.png"));
                    }
                    if (keep) {
                        String name = String.format("projection-%03d-", n);
                        ImageIO.write(here, "png", new java.io.File(folder, name + "here.png"));
                        ImageIO.write(onCard, "png", new java.io.File(folder, name + "card.png"));
                        ImageIO.write(changes(a, b, w, h), "png", new java.io.File(folder, name + "changes.png"));
                    }
                } catch (java.io.IOException ex) {
                    HLogger.warn("Projection test: " + ex);
                }
            }
        }

        /** This frame placed and drawn on the card, with its depth test or without, and read back; null if not drawn. */
        private BufferedImage cardShot(Kept k, boolean depth) {
            GpuDisplay card = gpu;
            card.depthTest(depth);
            try {
                return showOnGpu(true, k.shown().list(), k.cardScenes(), k.hud, k.version, -1L, false, null, true,
                        FrameLog.NO_MOTION, 0L) ? capturedGpuScene : null;
            } finally {
                card.depthTest(true);
            }
        }

        /** True if both pictures are there and the same size. */
        private static boolean comparable(BufferedImage a, BufferedImage b) {
            return a != null && b != null && a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight();
        }

        /** The autotest folder, where the tests keep their pictures, made if it is not there. */
        private static java.io.File autotestFolder() {
            java.io.File folder = new java.io.File(System.getProperty("nfm.autotest", "autotest"));
            folder.mkdirs();
            return folder;
        }

        /**
         * Where two pictures differ: how many pixels, by how much at most (in
         * any of red, green and blue), the box they lie in and how many lie in
         * each split-screen pane.
         */
        private record Difference(int count, int worst, int left, int top, int right, int bottom, int[] byPane) {
            /** The box the pixels that differ lie in, for the log; nothing if none does. */
            String box() {
                return count == 0 ? "" : String.format(", within x %d-%d, y %d-%d", left, right, top, bottom);
            }
        }

        /**
         * Where pictures {@code a} and {@code b}, {@code w} by {@code h}
         * pixels, differ; with {@code areas} (null for none), how many of the
         * pixels that differ lie in each, as placed in the race's picture.
         */
        private static Difference difference(int[] a, int[] b, int w, int h, Rectangle[] areas) {
            int count = 0;
            int worst = 0;
            int left = w;
            int top = h;
            int right = -1;
            int bottom = -1;
            int[] byPane = new int[areas == null ? 0 : areas.length];
            for (int i = 0; i < a.length; i++) {
                int x = a[i];
                int y = b[i];
                if (x != y) {
                    count++;
                    int d = Math.max(Math.abs((x >> 16 & 0xff) - (y >> 16 & 0xff)), Math.max(
                            Math.abs((x >> 8 & 0xff) - (y >> 8 & 0xff)), Math.abs((x & 0xff) - (y & 0xff))));
                    worst = Math.max(worst, d);
                    int px = i % w;
                    int py = i / w;
                    left = Math.min(left, px);
                    right = Math.max(right, px);
                    top = Math.min(top, py);
                    bottom = Math.max(bottom, py);
                    for (int p = 0; p < byPane.length; p++) {
                        // the panes are placed in the race's picture, which the capture may show larger or smaller
                        if (areas[p] != null && areas[p].contains(px * GameFacts.sceneWidth / w,
                                py * GameFacts.sceneHeight / h)) {
                            byPane[p]++;
                        }
                    }
                }
            }
            return new Difference(count, worst, left, top, right, bottom, byPane);
        }

        /** Where {@code a} and {@code b} (w by h) differ, in magenta over {@code a} darkened. */
        private static BufferedImage changes(int[] a, int[] b, int w, int h) {
            BufferedImage changes = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            int[] c = new int[a.length];
            for (int i = 0; i < a.length; i++) {
                c[i] = a[i] != b[i] ? 0xff00ff : (a[i] >> 2) & 0x3f3f3f;
            }
            changes.setRGB(0, 0, w, h, c, 0, w);
            return changes;
        }

        /**
         * Draws this frame on the card twice at the same moment, without its
         * depth test and with it, and logs how many pixels the test changed
         * and where: the before and after of far things never covering near
         * ones (the owner, 6 December 2026). A frame the test changed keeps
         * both pictures in the autotest folder, numbered as the log numbers
         * the shots, with a third of where they differ
         * ({@code depth-NNN-off.png}, {@code -on.png}, {@code -changes.png}).
         */
        private void depthShot(Kept k) {
            if (!gpu.depthTesting()) {
                HLogger.warn("Depth test shot: the card draws without its depth test");
                depthShots = 0;
                return;
            }
            BufferedImage off = cardShot(k, false);
            BufferedImage on = off == null ? null : cardShot(k, true);
            if (!comparable(off, on)) {
                HLogger.warn("Depth test shot: no pictures to compare");
                return;
            }
            int w = off.getWidth();
            int h = off.getHeight();
            int[] a = off.getRGB(0, 0, w, h, null, 0, w);
            int[] b = on.getRGB(0, 0, w, h, null, 0, w);
            Difference d = difference(a, b, w, h, null);
            int n = ++depthShotsTaken;
            HLogger.info(String.format("Depth test shot %d: %d of %d pixels differ (%.4f%%)%s", n, d.count(),
                    a.length, 100D * d.count() / a.length, d.box()));
            if (d.count() == 0) {
                return;
            }
            try {
                java.io.File folder = autotestFolder();
                String name = String.format("depth-%03d-", n);
                ImageIO.write(off, "png", new java.io.File(folder, name + "off.png"));
                ImageIO.write(on, "png", new java.io.File(folder, name + "on.png"));
                ImageIO.write(changes(a, b, w, h), "png", new java.io.File(folder, name + "changes.png"));
            } catch (java.io.IOException ex) {
                HLogger.warn("Depth test shot: " + ex);
            }
        }

        /** The depth test shots taken this run, numbered in the log and the pictures they keep. */
        private static int depthShotsTaken;

        private double projectionWorst;
        /** The comparisons the projection test made this run, numbered in the log and the pictures it keeps. */
        private static int projectionCompared;
        /** A comparison whose pixels differ by more than this share (%) keeps its pictures. */
        private static final double PROJECTION_KEEP = 0.1D;

        /**
         * How many points of each kind the card placed for the frame, as
         * kind:count pairs: a projection test proves a kind of point only if
         * its frames had some.
         */
        private static String pointKinds(Kept k) {
            java.util.TreeMap<Integer, Integer> counts = new java.util.TreeMap<>();
            for (nfm.lit.gpu.ProjectedScene p : k.cardScenes()) {
                nfm.lit.gpu.ScenePoints points = p.points();
                for (int id = 0; id < points.pointCount; id++) {
                    counts.merge(points.kinds[id], 1, Integer::sum);
                }
            }
            StringBuilder s = new StringBuilder();
            counts.forEach((kind, n) -> s.append(s.isEmpty() ? "" : " ").append(kind).append(':').append(n));
            return s.toString();
        }

        /** Waits until the next frame is due: the display's refresh, the frame limit or, with none, not at all. */
        private void pace(long now) {
            long interval = frameIntervalNanos(now);
            if (interval <= 0L) {
                Thread.yield();
                return;
            }
            if (fpsLimit == FPS_MATCH_DISPLAY && !batteryHolds) {
                // showing waits for the display; this only keeps a window that never waits from spinning
                nextFrameNanos = now + interval / 4L;
            } else {
                nextFrameNanos += interval;
                if (now - nextFrameNanos > interval * 4L || nextFrameNanos - now > interval) {
                    nextFrameNanos = now + interval; // fell far behind, or the limit was raised
                }
            }
            try {
                sleep.sleepUntil(nextFrameNanos);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        /** The largest distance between the camera or a car in {@code a} and in {@code b}, in world units. */
        private double difference(FramePose a, FramePose b) {
            double d = Math.max(Math.abs(a.camX - b.camX), Math.max(Math.abs(a.camY - b.camY), Math.abs(a.camZ - b.camZ)));
            for (int i = 0; i < Math.min(a.slots, b.slots); i++) {
                d = Math.max(d, Math.max(Math.abs(a.x[i] - b.x[i]), Math.max(Math.abs(a.y[i] - b.y[i]),
                        Math.abs(a.z[i] - b.z[i]))));
            }
            return d;
        }

        private void report(long now) {
            double seconds = (now - statSince) / 1e9D;
            String pace = "";
            if (statGapCount > 0) {
                long[] gaps = Arrays.copyOf(statGaps, statGapCount);
                Arrays.sort(gaps);
                long median = gaps[gaps.length / 2];
                int late = FrameLog.late(gaps);
                pace =String.format("; frame gaps: median %.1f ms, 99%% %.1f ms, longest %.1f ms; %d of %d frames came late",
                        median / 1e6D, gaps[Math.min(gaps.length - 1, gaps.length * 99 / 100)] / 1e6D,
                        gaps[gaps.length - 1] / 1e6D, late, gaps.length);
            }
            String keys = "";
            if (statKeyCount > 0) {
                long[] k = Arrays.copyOf(statKeys, statKeyCount);
                Arrays.sort(k);
                keys = String.format("; key to screen: median %.1f ms, longest %.1f ms over %d changes",
                        k[k.length / 2] / 1e6D, k[k.length - 1] / 1e6D, k.length);
            }
            Kept shown = drawing;
            String corrections = "none";
            if (statCorrectionCount > 0) {
                double[] c = Arrays.copyOf(statCorrections, statCorrectionCount);
                Arrays.sort(c);
                double[] h = Arrays.copyOf(statHandedLate, statCorrectionCount);
                Arrays.sort(h);
                corrections = String.format("median %.1f, 90%% %.1f, largest %.1f units; the motion came %.1f ms after"
                        + " the tick was due, 90%% within %.1f, at most %.1f", c[c.length / 2], c[c.length * 9 / 10],
                        c[c.length - 1], h[h.length / 2], h[h.length * 9 / 10], h[h.length - 1]);
            }
            System.out.printf("[draw] own thread: %.1f fps (placing %.2f ms, showing %.2f ms; %d carried on past"
                    + " the tick; corrections at new ticks: %s)%s%s; last scene %s, %d points, %d polygons kept;"
                    + " card %.2f ms a frame, races drawn at %d%%, msaa %dx%n",
                    statFrames / seconds, statFrames == 0 ? 0D : statPlaceNanos / 1e6D / statFrames,
                    statFrames == 0 ? 0D : statShowNanos / 1e6D / statFrames, statCarried, corrections, pace, keys,
                    gpu != null ? gpu.sceneStatistics() : "", shown == null ? 0 : shown.scene.points(),
                    shown == null ? 0 : shown.scene.polygons(), gpuFrameNanos / 1e6D,
                    Math.round(sceneScaleInUse * 100F), multisampleInUse);
            statCorrectionCount = 0;
            statKeyCount = 0;
            statFrames = 0;
            statPlaceNanos = 0L;
            statShowNanos = 0L;
            statCarried = 0;
            statGapCount = 0;
            statSince = now;
        }
    }

    /** Run-ahead applies while the player is racing: not in the intro, countdown, replays or menus. */
    private boolean aheadPossible() {
        return runAhead && prevFrameValid && ui.fase == Phase.INGAME && ui.starcnt == 0 && SplitRace.active == null;
    }

    /** The driving keys held right now and the chosen camera, as one number; call under {@link #inputLock}. */
    private int heldKeys() {
        LiveKeys k = live[0];
        return (k.up ? 1 : 0) | (k.down ? 2 : 0) | (k.left ? 4 : 0) | (k.right ? 8 : 0)
                | (k.handb ? 16 : 0) | ((k.lookback + 1) << 5) | (k.view << 7)
                | (k.power && nfm.lit.features.Features.raceExtras() ? 512 : 0);
    }

    /**
     * Plays the next race tick ahead of time with the keys held now, keeps
     * where it leaves the cars and the camera, and puts the whole race back.
     * The real tick then reads the same keys and, the race being
     * deterministic, lands exactly there; only a key changed in between makes
     * the next frame correct itself. Nothing of it is heard, recorded or
     * drawn: the HUD draws into a copy of its layer that is clipped to nothing. The input lock is held throughout, so a key cannot
     * change the controls while they are being put back.
     *
     * @return false if the last run-ahead still holds: no tick since and the same keys
     */
    private boolean runAheadTick() {
        synchronized (inputLock) {
            int keys = heldKeys();
            if (aheadValid && aheadTick == raceTicks && aheadKeys == keys) {
                return false;
            }
            playAndPutBack(-1);
            aheadTick = raceTicks;
            aheadKeys = keys;
            aheadKeysNanos = keysChangedNanos;
            aheadValid = true;
            return true;
        }
    }

    /** {@link #playAndPutBack}'s run-ahead tick played with the controls as they are, not the keys held (the seam probe's). */
    private static final int AHEAD_AS_PLAYED = -2;

    /**
     * Plays one race tick and puts the whole race back as it was, unheard
     * and undrawn: the run-ahead tick (with {@code warmUp} -1, or {@link #AHEAD_AS_PLAYED}), which keeps
     * where it leaves the cars and the camera, or warm-up tick number
     * {@code warmUp} (see {@link #warmUpWhileLoading}), which plays the race's first
     * tick from where the cars stand, with the throttle held and the
     * steering changing, and keeps nothing. Game thread, under
     * {@link #inputLock}.
     */
    private void playAndPutBack(int warmUp) {
        int mousesBefore = mouses;
        int viewBefore = view;
        int shakaBefore = shaka;
        boolean flashBefore = pendingWhiteFlash;
        Graphics2D hud = hudG;
        FontMetrics metrics = FontHandler.fMetrics;
        // the HUD measures its text, so it needs real font metrics: a copy of its layer clipped to nothing
        Graphics2D blind = (Graphics2D) hud.create();
        blind.setClip(0, 0, 0, 0);
        aheadSnapshot.capture(raceView(), nob);
        SoundManager.setDiscarding(true);
        hudG = blind;
        try {
            // AHEAD_AS_PLAYED keeps the controls the last tick read: a verify run's recorded keys, which no live
            // key stands for
            if (warmUp == -1) {
                applyHeldKeys();
                view = live[0].view;
            } else if (warmUp >= 0) {
                ui.starcnt = 0; // the race proper: the physics, the AI and the collisions run
                Control player = u[0];
                player.up = true;
                player.left = (warmUp & 8) != 0;
                player.right = (warmUp & 8) == 0 && (warmUp & 4) != 0;
            }
            advanceRace();
            if (warmUp < 0) {
                aheadPoses.takeLive(Math.min(GameFacts.numberOfPlayers, prevCarX.length));
            }
        } finally {
            aheadSnapshot.restore();
            SoundManager.setDiscarding(false);
            hudG = hud;
            blind.dispose();
            FontHandler.fMetrics = metrics;
            mouses = mousesBefore;
            view = viewBefore;
            shaka = shakaBefore;
            pendingWhiteFlash = flashBefore;
        }
    }

    /**
     * Gets the race ready to run smoothly from its first frame, while the
     * music for it loads (the screen holds still then anyway):
     * <ul>
     * <li>Once a stage, records the scene the countdown's frames place (in
     * split screen both panes), makes it ready for the card and has the card
     * draw it once, unseen, behind the next picture shown, with the HUD over
     * it and the start's white flash
     * (see {@link #showOnGpu}): the card then has its buffers, its targets,
     * the HUD's texture and its shaders and blends when the countdown's
     * first frame comes, and Java has run the code that records and places a
     * scene. Without the HUD the countdown's third frame took 38-48 ms in
     * hidden runs (30-34 with it), its swap waiting on the card for the
     * first two; split screen, with none of it, had the card hold its first
     * countdown frame up 101 ms in the live test.</li>
     * <li>Once a run of the game, not in split screen, plays the race's first
     * tick ahead and puts the race back ({@link #playAndPutBack}), for up to
     * {@link #WARM_UP_LOADING_NANOS}: the first ticks are the slowest, as
     * nothing of the physics, the AI or the collisions has run before (not in
     * the countdown either), and Java runs code slowly until it has compiled
     * it. Without this the first two seconds of the first race took two to
     * three times as long a tick, and frames stood still while they did. The
     * rest of {@link #WARM_UP_TICKS} is played in the spare time on the
     * screen before the race ({@link #warmUpInSpareTime}).</li>
     * </ul>
     * Nothing of it is seen, heard or kept: under the rollback self-test
     * ({@code verify-races.ps1 -Rollback}) every tick is played here and
     * checked to have left the race exactly as it found it.
     */
    private void warmUpWhileLoading() {
        if (ui.fase != Phase.PREGAME) {
            return;
        }
        if (!sceneWarmedUp) {
            sceneWarmedUp = true;
            warmUpScene(); // split screen's too: only its ticks are never played ahead
        }
        if (!warmingUp()) {
            return;
        }
        boolean all = RaceSession.checksWarmUp(); // the self-test checks every tick
        long until = System.nanoTime() + WARM_UP_LOADING_NANOS;
        while (warmUpTicksPlayed < WARM_UP_TICKS && (all || System.nanoTime() - until < 0L)) {
            playWarmUpTick();
        }
    }

    /**
     * Plays the warm-up's remaining ticks (see {@link #warmUpWhileLoading})
     * on the screen before the race, in the time left before the next tick
     * is due ({@code until}), one only where the last one would fit: no tick
     * or frame waits for them. The countdown plays none: a warm-up tick
     * that ran long there (code Java had not compiled yet) made the next
     * tick late and the countdown's motion jump.
     */
    private void warmUpInSpareTime(long until) {
        if (warmUpTicksPlayed >= WARM_UP_TICKS) {
            return;
        }
        if (!warmingUp()) {
            if (ui.fase == Phase.INGAME && warmUpReportedAt != warmUpTicksPlayed) {
                // the countdown began before the warm-up was done (the next race's screen goes on with it): for the log
                warmUpReportedAt = warmUpTicksPlayed;
                HLogger.info(String.format("The countdown began %d ticks into the warm-up of %d (%d ms)",
                        warmUpTicksPlayed, WARM_UP_TICKS, warmUpNanos / 1_000_000L));
            }
            return;
        }
        while (warmUpTicksPlayed < WARM_UP_TICKS && System.nanoTime() + warmUpLastNanos * 5L / 4L - until < 0L) {
            playWarmUpTick();
        }
    }

    /** Whether the warm-up can play now: on the screen before a race, never in its countdown or in split screen. */
    private boolean warmingUp() {
        if (SplitRace.on) {
            LoadingProgress.ready = 1F; // nothing is played ahead: the loading screen's bar is full
        }
        // split screen's ticks are never played ahead (its own camera and HUD are not put back)
        return !SplitRace.on && ui.fase == Phase.PREGAME;
    }

    /** The race as it stands, for the snapshots and the recorder. */
    private RaceState.View raceView() {
        return new RaceState.View(world, racers, u, sceneObjects, raceCheckpoints, raceRecord, ui, raceTrackers,
                GameFacts.numberOfPlayers);
    }

    /** One warm-up tick, checked under the rollback self-test; logs the warm-up once it is done. */
    private void playWarmUpTick() {
        RaceSnapshot before = session != null && RaceSession.checksWarmUp()
                ? RaceSnapshot.captureComplete(raceView(), nob) : null;
        long start = System.nanoTime();
        synchronized (inputLock) {
            playAndPutBack(warmUpTicksPlayed);
        }
        warmUpLastNanos = System.nanoTime() - start;
        warmUpNanos += warmUpLastNanos;
        warmUpTicksPlayed++;
        LoadingProgress.ready = warmUpTicksPlayed / (float) WARM_UP_TICKS; // the loading screen's bar
        if (before != null) {
            session.warmUpLeftovers(before.differences());
        }
        if (warmUpTicksPlayed == WARM_UP_TICKS) {
            HLogger.info(String.format("Warmed up for the race: %d ticks played ahead and put back in %d ms",
                    WARM_UP_TICKS, warmUpNanos / 1_000_000L));
        }
    }

    /**
     * Makes a recorded kept scene ready for the card to place: the scene,
     * whose frames are placed for {@code span}, or each split-screen pane.
     */
    private static void projectKept(Presenter.Kept kept, PoseSpan span) {
        if (kept.split) {
            for (int p = 0; p < 2; p++) {
                project(kept.panes.scenes[p], kept.panes.recorders[p], kept.projected[p], kept.panes.areas[p],
                        kept.panes.spans[p]);
            }
        } else {
            project(kept.scene, kept.recorder, kept.projected[0], null, span);
        }
    }

    /** Keeps a copy of the HUD layer as it stands in {@code kept}, for its frames; none without one. */
    private void keepHud(Presenter.Kept kept) {
        if (hudImage instanceof BufferedImage hud) {
            if (kept.hud == null || kept.hud.getWidth() != hud.getWidth() || kept.hud.getHeight() != hud.getHeight()) {
                kept.hud = new BufferedImage(hud.getWidth(), hud.getHeight(), BufferedImage.TYPE_INT_ARGB);
            }
            int[] from = ((DataBufferInt) hud.getRaster().getDataBuffer()).getData();
            int[] to = ((DataBufferInt) kept.hud.getRaster().getDataBuffer()).getData();
            System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
        } else {
            kept.hud = null;
        }
    }

    /**
     * The helmet cam's darkened edges for {@code kept}'s frames: as the tick
     * before ends (alpha 0) and as the last one does (alpha 1); and those
     * syncBackBuffer draws, as the scene was recorded.
     */
    private void keepVignette(Presenter.Kept kept) {
        Rectangle[] panes = kept.split ? kept.panes.areas : null;
        helmetVignettes(panes, 0F, kept.vignette);
        for (int p = 0; p < 2; p++) {
            kept.vignetteEnd[p] = p < (panes == null ? 1 : 2) && helmetShown(p) ? FeatureBridge.helmetVignette(p, 1F)
                    : 0F;
        }
        helmetVignettes(panes, RETAINED_AT, gpuSceneVignette);
    }

    /**
     * Each player's helmet cam vignette {@code share} of the way from the
     * tick before to the last into {@code into}: in their pane of
     * {@code panes}, or with null the first player's over the whole picture.
     */
    private void helmetVignettes(Rectangle[] panes, float share, float[] into) {
        clearVignette(into);
        for (int p = 0; p < (panes == null ? 1 : 2); p++) {
            if (helmetShown(p)) {
                vignetteArea(into, p, panes == null ? null : panes[p], FeatureBridge.helmetVignette(p, share));
            }
        }
    }

    /** No darkened edges in {@code areas}. */
    private static void clearVignette(float[] areas) {
        java.util.Arrays.fill(areas, 0F);
    }

    /** Player {@code player}'s slot of {@code into}: their {@code pane} (null: the whole picture), {@code strength} dark. */
    private static void vignetteArea(float[] into, int player, Rectangle pane, float strength) {
        int at = player * VIGNETTE_VALUES;
        if (pane == null) {
            into[at] = 0F;
            into[at + 1] = 0F;
            into[at + 2] = 1F;
            into[at + 3] = 1F;
        } else {
            float width = Math.max(1, GameFacts.sceneWidth);
            float height = Math.max(1, GameFacts.sceneHeight);
            into[at] = pane.x / width;
            into[at + 1] = pane.y / height;
            into[at + 2] = pane.width / width;
            into[at + 3] = pane.height / height;
        }
        into[at + 4] = strength;
    }

    /**
     * Draws the darkened edges of {@code areas} (see GpuDisplay#setVignette)
     * over the race in the menus' picture, in software, as the card does.
     */
    private void drawVignette(float[] areas) {
        for (int at = 0; at + 4 < areas.length; at += VIGNETTE_VALUES) {
            int shade = Math.round(Math.min(1F, areas[at + 4]) * VIGNETTE_SHADES);
            if (shade <= 0) {
                continue;
            }
            if (vignetteImage == null) {
                vignetteImage = vignettePicture();
            }
            if (vignetteShades[shade] == null) {
                vignetteShades[shade] = AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                        shade / (float) VIGNETTE_SHADES);
            }
            AffineTransform toCanvas = sceneToCanvas();
            AffineTransform before = rd.getTransform();
            Composite composite = rd.getComposite();
            Object interpolation = rd.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            try {
                if (toCanvas != null) {
                    rd.transform(toCanvas);
                }
                rd.setComposite(vignetteShades[shade]);
                rd.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                float width = GameFacts.sceneWidth;
                float height = GameFacts.sceneHeight;
                int left = Math.round(areas[at] * width);
                int top = Math.round(areas[at + 1] * height);
                int right = Math.round((areas[at] + areas[at + 2]) * width);
                int bottom = Math.round((areas[at + 1] + areas[at + 3]) * height);
                rd.drawImage(vignetteImage, left, top, right - left, bottom - top, null);
            } finally {
                rd.setTransform(before);
                rd.setComposite(composite);
                if (interpolation != null) {
                    rd.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolation);
                }
            }
        }
    }

    /** The software vignette: black, as dark at each place as Shaders.VIGNETTE_FS makes it at full strength. */
    private static BufferedImage vignettePicture() {
        int width = 192;
        int height = 108;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double edge = Math.hypot((x + 0.5D) / width * 2D - 1D, (y + 0.5D) / height * 2D - 1D);
                double t = Math.max(0D, Math.min(1D, (edge - 0.55D) / (1.4D - 0.55D)));
                int alpha = (int) Math.round(t * t * (3D - 2D * t) * 255D);
                image.setRGB(x, y, alpha << 24);
            }
        }
        return image;
    }

    /**
     * Records the scene kept for the countdown's first frames (in split
     * screen both panes, as its frames record them), with the HUD layer as it
     * stands, and makes it ready for the card, for the next picture shown to
     * draw unseen (see {@link #warmUpWhileLoading}).
     */
    private void warmUpScene() {
        GpuDisplay card = gpu;
        if (presenter == null || card == null || !card.projecting() || !GPU_SCENE || !RETAINED) {
            return;
        }
        Presenter.Kept k = presenter.free();
        SplitRace split = SplitRace.inPicture();
        k.split = split != null;
        boolean recorded;
        if (k.split) {
            measurePanes(split, k.panes());
            recorded = recordPanes(split, k.panes);
        } else {
            poseSpan(false, spanScratch);
            recorded = recordKept(false, k.recorder, k.scene, spanScratch, 0, null);
        }
        if (recorded) {
            projectKept(k, spanScratch);
            keepHud(k); // what it shows does not matter: the card makes its texture at the HUD's size
            warmUpKept = k;
        }
    }

    /**
     * Draws the race between the last real tick ({@code alpha} 0) and the
     * run-ahead tick (1), the same way {@link #renderIngameScene} draws
     * between the two ticks before. A car the run-ahead tick replaced, after
     * a wreck, stays where it is.
     */
    private void renderAheadScene(float alpha) {
        int np = Math.min(GameFacts.numberOfPlayers, prevCarX.length);
        for (int i = 0; i < np; i++) {
            wheelTurnsBefore[i] = prevWheelTurns[i];
            prevWheelTurns[i] = wheelTurnsNow(i); // the pose now is the one before here
        }
        float tiltXZ = prevTilt[0][0];
        float tiltZY = prevTilt[0][1];
        tiltNow(0, prevTilt[0]);
        nowPoses.takeLive(np);
        prevPoses.takePrev(np);
        nowPoses.putPrev(np);
        aheadPoses.putLive(np);
        FeatureBridge.ahead = true; // the extras' last real tick is at share 0 here
        try {
            renderIngameScene(alpha);
        } finally {
            FeatureBridge.ahead = false;
            nowPoses.putLive(np);
            prevPoses.putPrev(np);
            System.arraycopy(wheelTurnsBefore, 0, prevWheelTurns, 0, np);
            prevTilt[0][0] = tiltXZ;
            prevTilt[0][1] = tiltZY;
        }
    }

    /** The cars' transforms and the camera, as the presentation pass interpolates them. */
    private final class Poses {
        private final int[] x = new int[51];
        private final int[] y = new int[51];
        private final int[] z = new int[51];
        private final int[] xz = new int[51];
        private final int[] xy = new int[51];
        private final int[] zy = new int[51];
        private final int[] wxz = new int[51];
        private final int[] wzy = new int[51];
        private final ContO[] ref = new ContO[51];
        private int camX;
        private int camY;
        private int camZ;
        private int camXZ;
        private int camZY;

        void takeLive(int np) {
            for (int i = 0; i < np; i++) {
                ContO c = sceneObjects[i];
                x[i] = c.x;
                y[i] = c.y;
                z[i] = c.z;
                xz[i] = c.xz;
                xy[i] = c.xy;
                zy[i] = c.zy;
                wxz[i] = c.wxz;
                wzy[i] = c.wzy;
                ref[i] = c;
            }
            camX = Medium.x;
            camY = Medium.y;
            camZ = Medium.z;
            camXZ = Medium.xz;
            camZY = Medium.zy;
        }

        /** Only onto the same car objects these were taken from. */
        void putLive(int np) {
            for (int i = 0; i < np; i++) {
                ContO c = sceneObjects[i];
                if (c != ref[i]) {
                    continue;
                }
                c.x = x[i];
                c.y = y[i];
                c.z = z[i];
                c.xz = xz[i];
                c.xy = xy[i];
                c.zy = zy[i];
                c.wxz = wxz[i];
                c.wzy = wzy[i];
            }
            Medium.x = camX;
            Medium.y = camY;
            Medium.z = camZ;
            Medium.xz = camXZ;
            Medium.zy = camZY;
        }

        /** True if the cars and the camera are exactly where these were taken. */
        boolean matchLive(int np) {
            for (int i = 0; i < np; i++) {
                ContO c = sceneObjects[i];
                if (c != ref[i] || c.x != x[i] || c.y != y[i] || c.z != z[i] || c.xz != xz[i] || c.xy != xy[i]
                        || c.zy != zy[i] || c.wxz != wxz[i] || c.wzy != wzy[i]) {
                    return false;
                }
            }
            return Medium.x == camX && Medium.y == camY && Medium.z == camZ && Medium.xz == camXZ
                    && Medium.zy == camZY;
        }

        void takePrev(int np) {
            for (int i = 0; i < np; i++) {
                x[i] = prevCarX[i];
                y[i] = prevCarY[i];
                z[i] = prevCarZ[i];
                xz[i] = prevCarXZ[i];
                xy[i] = prevCarXY[i];
                zy[i] = prevCarZY[i];
                wxz[i] = prevCarWXZ[i];
                wzy[i] = prevCarWZY[i];
                ref[i] = prevCarRef[i];
            }
            camX = prevCamX;
            camY = prevCamY;
            camZ = prevCamZ;
            camXZ = prevCamXZ;
            camZY = prevCamZY;
        }

        void putPrev(int np) {
            for (int i = 0; i < np; i++) {
                prevCarX[i] = x[i];
                prevCarY[i] = y[i];
                prevCarZ[i] = z[i];
                prevCarXZ[i] = xz[i];
                prevCarXY[i] = xy[i];
                prevCarZY[i] = zy[i];
                prevCarWXZ[i] = wxz[i];
                prevCarWZY[i] = wzy[i];
                prevCarRef[i] = ref[i];
            }
            prevCamX = camX;
            prevCamY = camY;
            prevCamZ = camZ;
            prevCamXZ = camXZ;
            prevCamZY = camZY;
        }
    }

    /**
     * Draws the HUD into its own layer. Called from the simulation tick so all of
     * the HUD's internal counters, blink timers and pause handling keep running at
     * the legacy tick rate instead of the display rate.
     */
    private void renderHud(Control control, boolean chaseView) {
        Graphics2D previous = ui.getTarget();
        hudG.setComposite(AlphaComposite.Clear);
        hudG.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
        hudG.setComposite(AlphaComposite.SrcOver);
        ui.setTarget(hudG);
        ui.stat(racers, raceCheckpoints, control, sceneObjects, chaseView);
        ui.setTarget(previous);
    }

    /**
     * Phases whose 3D scene is drawn by the presentation pass, interpolated, with
     * the HUD layer composited on top.
     */
    static boolean isScenePhase(Phase phase) {
        return phase == Phase.INGAME || phase == Phase.INSTANTREPLAY || phase == Phase.GAMEHIGHLIGHT
                || phase == Phase.SETTINGS && raceUnderSettings;
    }

    /** The settings screen is open over a paused race, which the frames draw behind it (game thread). */
    private static boolean raceUnderSettings;

    /** The pause menu over a race, or what it opens (see {@link #racePaused}). */
    private static boolean pauseMenu(Phase phase) {
        return phase == Phase.PAUSETRIGGER || phase == Phase.PAUSEMENU || phase == Phase.NOTENOUGHREPLAYDATA
                || phase == Phase.SETTINGS;
    }

    private static long tickNanosFor(Phase phase) {
        return isScenePhase(phase) || phase == Phase.DRAWENVIRONMENT ? SCENE_TICK_NANOS : MENU_TICK_NANOS;
    }

    /**
     * Sends everything a replay or highlight tick draws (captions, black and
     * white flashes) to the cleared HUD layer instead of the back buffer, so the
     * presentation pass can draw the scene underneath at the display rate.
     */
    private void beginOverlayTick() {
        hudG.setComposite(AlphaComposite.Clear);
        hudG.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
        hudG.setComposite(AlphaComposite.SrcOver);
        sceneGraphics = rd;
        rd = hudG;
        ui.setTarget(hudG);
    }

    private void endOverlayTick() {
        rd = sceneGraphics;
        ui.setTarget(rd);
        sceneGraphics = null;
    }

    /**
     * Only the cars and the electrified repair hoops carry state that drawing
     * advances; the rest of the track is drawn without side effects.
     */
    private boolean hasDrawAnimation(int index) {
        return index < GameFacts.numberOfPlayers || sceneObjects[index].elec;
    }

    /**
     * Besides the animations, drawing measures every object's distance from
     * the camera, which the race reads and the next draw step sorts by.
     */
    private void saveSceneDrawState() {
        Medium.saveDrawState();
        if (savedDist.length < nob) {
            savedDist = new int[nob];
        }
        for (int i = 0; i < nob; i++) {
            savedDist[i] = sceneObjects[i].dist;
            if (hasDrawAnimation(i)) {
                sceneObjects[i].saveDrawState();
            }
        }
    }

    private void restoreSceneDrawState() {
        Medium.restoreDrawState();
        for (int i = 0; i < nob; i++) {
            sceneObjects[i].dist = savedDist[i];
            if (hasDrawAnimation(i)) {
                sceneObjects[i].restoreDrawState();
            }
        }
    }

    /**
     * Puts the back buffer on screen right away, from the game thread.
     * <p>
     * repaint() only asks the event thread to paint at some later point and
     * merges requests that arrive faster than it paints, so frames were dropped
     * at random and could be shown while the next one was half drawn.
     */
    private void presentFrame(boolean capture) {
        boolean shown;
        try {
            shown = presenter != null ? presenter.show(capture) : presentOnGpu(capture);
        } finally {
            pictureChange = null; // for this frame only
        }
        if (shown) {
            return;
        }
        syncBackBuffer(); // a frame meant for the card goes on screen in software after all
        Graphics graphics = getGraphics();
        if (graphics != null) {
            try {
                paintPicture((Graphics2D) graphics);
            } finally {
                graphics.dispose();
            }
        }
        Toolkit.getDefaultToolkit().sync();
        frameShown(0L, FrameLog.SOFTWARE, capture, frameMotionNanos, frameChosenNanos);
        PerfOverlay.drawingOnCard(false);
    }

    /**
     * A frame went on screen, drawn {@code path}, the card taking
     * {@code gpuNanos} (0 if unknown), showing the race as it was at
     * {@code motionNanos} (FrameLog.NO_MOTION for none), chosen at
     * {@code chosenNanos}: the overlay and the frame log count it.
     */
    private static void frameShown(long gpuNanos, String path, boolean capture, long motionNanos, long chosenNanos) {
        long shownAt = System.nanoTime();
        PerfOverlay.frameShown(shownAt, gpuNanos);
        FrameLog.shown(shownAt, motionNanos, chosenNanos, gpuNanos, path, capture);
    }

    /*
     * The moment of the race the game thread's next frame shows, and when it
     * was chosen (see FrameLog.shown); NO_MOTION for a menu's. Written by the
     * game thread before it shows the frame, read where it is shown.
     */
    private long frameMotionNanos = FrameLog.NO_MOTION;
    private long frameChosenNanos;
    /**
     * The part of the picture the game thread's next frame changed, when
     * that is all it changed since the frame before (the car select between
     * its ticks), so only that part goes to the card; null for the whole.
     */
    private volatile Rectangle pictureChange;

    /**
     * Ends a frame whose scene was recorded for the graphics card: keeps the
     * HUD as it is now and the white flash with it, and leaves the back
     * buffer's colour as the software path would have.
     */
    private void finishGpuScene() {
        if (hudImage instanceof BufferedImage hud) {
            boolean resized = ownSceneHud == null || ownSceneHud.getWidth() != hud.getWidth()
                    || ownSceneHud.getHeight() != hud.getHeight();
            if (resized) {
                ownSceneHud = new BufferedImage(hud.getWidth(), hud.getHeight(), BufferedImage.TYPE_INT_ARGB);
            }
            if (resized || ownHudTick != ticksRun) {
                // the HUD is only drawn by ticks: frames between two ticks share one copy and one upload
                int[] from = ((DataBufferInt) hud.getRaster().getDataBuffer()).getData();
                int[] to = ((DataBufferInt) ownSceneHud.getRaster().getDataBuffer()).getData();
                System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
                ownHudTick = ticksRun;
                ownHudVersion++;
            }
            gpuSceneHud = ownSceneHud; // not a kept frame's, which the presenter may be drawing
            gpuSceneHudVersion = ownHudVersion;
        }
        gpuSceneFlash = pendingWhiteFlash;
        System.arraycopy(frameVignette, 0, gpuSceneVignette, 0, gpuSceneVignette.length);
        if (pendingWhiteFlash) {
            rd.setColor(new Color(255, 255, 255));
            pendingWhiteFlash = false;
        }
        backBufferStale = true;
    }

    /**
     * Draws the last frame into the back buffer when the graphics card drew
     * it, replaying the recorded scene, so whatever reads or draws on the
     * back buffer next finds exactly what the software renderer left there.
     */
    private void syncBackBuffer() {
        syncBackBuffer(null);
    }

    /**
     * {@link #syncBackBuffer()}, or with {@code region} (in the back buffer's
     * pixels) only that part of it: the pixels there come out the same, the
     * rest is drawn by the next whole sync.
     */
    private void syncBackBuffer(Rectangle region) {
        if (!backBufferStale) {
            return;
        }
        finishCardJob(); // the card scene thread places the shown recording's corners

        backBufferStale = region != null;
        Color color = rd.getColor();
        Shape clip = rd.getClip();
        if (region != null) {
            AffineTransform transform = rd.getTransform();
            rd.setTransform(new AffineTransform()); // the clip in pixels, whatever the picture is scaled by
            rd.clip(region);
            rd.setTransform(transform);
        }
        try {
            replayScene(shownRecorder);
            drawVignette(gpuSceneVignette);
            if (gpuSceneHud != null) {
                rd.drawImage(gpuSceneHud, 0, 0, GameFacts.screenWidth, GameFacts.screenHeight, null);
            }
            if (gpuSceneFlash) {
                rd.setColor(new Color(255, 255, 255));
                rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
            }
        } finally {
            rd.setClip(clip);
            rd.setColor(color);
        }
    }

    /**
     * Shows the frame the game thread drew through the graphics card when
     * that renderer is on and works, starting it on first use and stopping it
     * when the window goes away or the setting changes. On the thread that
     * owns the card: the presenter's while the game thread waits, or the game
     * thread itself without one.
     *
     * @return false if the frame still has to be drawn in software
     */
    private boolean presentOnGpu(boolean capture) {
        return showOnGpu(capture, gpuSceneFrame ? shownRecorder.list() : null, null, gpuSceneHud,
                gpuSceneFrame ? gpuSceneVersion : -1L, gpuSceneHudVersion, gpuSceneFlash,
                gpuSceneFrame ? gpuSceneVignette : null, false, frameMotionNanos, frameChosenNanos);
    }

    /**
     * Shows a frame through the graphics card: the 3D {@code scene} with the
     * {@code hud} on top (with the same {@code version} of a kept scene, the
     * HUD is not uploaded again and its polygons are cut as before; -1 for
     * a frame drawn anew), the helmet cam's darkened edges {@code vignette}
     * (see GpuDisplay#setVignette, null for none) and the white
     * {@code flash}, or with no scene the
     * game thread's picture. A frame the {@code presenter} draws on its own
     * never falls back to the picture. The frame shows the race as it was at
     * {@code motionNanos}, chosen at {@code chosenNanos} (see FrameLog.shown).
     */
    private boolean showOnGpu(boolean capture, nfm.lit.gpu.SceneList scene, nfm.lit.gpu.ProjectedScene[] projected,
            BufferedImage hud, long version,
            long hudVersion, boolean flash, float[] vignette, boolean presenterFrame, long motionNanos,
            long chosenNanos) {
        if (gpu == null && presenterFrame) {
            return false;
        }
        if (gpu == null) {
            if (!gpuRenderer || gpuUnavailable || !IS_WINDOWS || !isDisplayable()) {
                return false;
            }
            openGpu();
            if (gpu == null) {
                return false;
            }
        }
        synchronized (presentLock) {
            if (!gpuRenderer || gpuWindowGeneration != windowGeneration) {
                boolean stillSameWindow = gpuWindowGeneration == windowGeneration;
                closeGpu();
                if (stillSameWindow) {
                    RunApp.recreateWindow(); // a window Direct3D has drawn in cannot go back to GDI
                }
                return false;
            }
            int width = getWidth();
            int height = getHeight();
            Places places = placePictures(width, height);
            if (places == null) {
                return true;
            }
            Rectangle place = scene != null ? places.scene() : places.canvas();
            boolean smooth = !wholeTimes(place, offImage.getWidth(null), offImage.getHeight(null));
            gpu.setVsync(vsyncInUse());
            gpu.setHdr(hdrMode);
            gpu.setPaperWhite(paperWhite);
            gpu.setPeak(peakNits);
            hdrInUse = gpu.hdrStatus();
            Dimension size = new Dimension(width, height);
            boolean shown;
            try {
                BufferedImage picture = (BufferedImage) offImage;
                Presenter.Kept warm = warmUpKept;
                if (scene == null && warm != null) {
                    // drawn into the scene's target, which a picture frame does not show (see warmUpWhileLoading)
                    warmUpKept = null;
                    gpu.setMultisample(multisample);
                    Rectangle scenePlace = places.scene();
                    gpu.drawScene(warm.shown().list(), warm.cardScenes(), warm.hud, Long.MAX_VALUE, -1L, true, false,
                            sceneTargetSize(drawnPlace(scenePlace, width), gpu.maxTextureSize()), 1F,
                            hudArea(places.canvas(), scenePlace));
                }
                if (scene != null) {
                    picture = null; // show the scene drawn on the card
                    gpu.setMultisample(multisample);
                    float scale = dynamicResolution == 0 ? 1F : resolution.scale();
                    Rectangle drawnPlace = drawnPlace(place, width);
                    Dimension target = sceneTargetSize(drawnPlace, gpu.maxTextureSize());
                    gpu.setVignette(vignette);
                    boolean drawn = gpu.drawScene(scene, projected, hud, version, hudVersion, flash, capture, target,
                            scale, hudArea(places.canvas(), place));
                    multisampleInUse = gpu.multisample();
                    float across = supersample > 1 ? target.width / (float) Math.max(GameFacts.sceneWidth, drawnPlace.width) : 1F;
                    supersampleInUse = across;
                    supersampleWidth = target.width;
                    supersampleHeight = target.height;
                    sceneScaleInUse = gpu.sceneScale() * across;
                    if (!drawn) {
                        if (presenterFrame) {
                            return false;
                        }
                        syncBackBuffer();
                        picture = (BufferedImage) offImage;
                    }
                }
                if (capture) {
                    capturedGpu = gpu.presentAndCapture(picture, size, place, smooth,
                            picture == offImage ? pictureChange : null);
                    capturedGpuScene = picture == null ? gpu.takeSceneCapture() : null;
                    capturedGlow = picture == null ? gpu.takeGlowCapture() : null;
                    shown = true;
                } else {
                    shown = gpu.present(picture, size, place, smooth, picture == offImage ? pictureChange : null);
                }
                if (shown) {
                    long gpuNanos = gpu.gpuFrameNanos();
                    gpuFrameNanos = gpuNanos;
                    // a version names a kept scene, the presenter's or the game thread's
                    frameShown(gpuNanos, picture != null ? FrameLog.PICTURE
                            : presenterFrame || version >= 0L ? FrameLog.KEPT : FrameLog.CARD, capture,
                            picture != null ? FrameLog.NO_MOTION : motionNanos, chosenNanos);
                    FrameLog.cardTook(gpu.lastFrameNanos(), gpu.lastFrameChanges());
                    PerfOverlay.drawingOnCard(true);
                    if (PerfOverlay.wantsVideoMemory()) {
                        long[] memory = gpu.videoMemory();
                        PerfOverlay.videoMemory(memory[0], memory[1], memory[2], memory[3]);
                    }
                    if (picture == null) {
                        resolution.update(gpuNanos, frameBudgetNanos, lowestSceneScale(place, supersampleInUse),
                                System.nanoTime());
                    }
                }
            } catch (RuntimeException | LinkageError ex) {
                HLogger.warn("The graphics card stopped drawing, drawing in software: " + ex);
                shown = false;
            }
            if (!shown) {
                gpuUnavailable = true;
                closeGpu();
                RunApp.recreateWindow();
            }
            return shown;
        }
    }

    /** Where the HUD ({@code canvas}) goes on a scene shown at {@code place}, as GpuDisplay#drawScene takes it. */
    private static float[] hudArea(Rectangle canvas, Rectangle place) {
        return new float[] {(canvas.x - place.x) / (float) place.width, (canvas.y - place.y) / (float) place.height,
            canvas.width / (float) place.width, canvas.height / (float) place.height};
    }

    /**
     * The part of the scene's {@code place} in a window {@code width} wide
     * that is drawn: all of it, or with a fullscreen resolution under the
     * monitor's, fewer pixels, scaled up when shown.
     */
    private Rectangle drawnPlace(Rectangle place, int width) {
        double drawn = Math.min(1D, drawWidthNow / (double) width);
        return new Rectangle(0, 0, (int) Math.round(place.width * drawn), (int) Math.round(place.height * drawn));
    }

    /**
     * The size the card draws the scene at: the size the picture has in the
     * window, so a large window shows it sharp rather than scaled up, or the
     * picture's own size when the window is smaller (lines thinner than a
     * pixel would break up) or {@code -Dnfm.gpuscene=picture} asks for it.
     * Dynamic resolution draws in part of it when the card cannot keep up,
     * but never below the picture's own size, the size the game always drew
     * at. Supersampling doubles it, as far as the card's largest texture
     * ({@code maxSide}) allows, keeping its shape.
     */
    private static Dimension sceneTargetSize(Rectangle place, int maxSide) {
        int w = place.width;
        int h = place.height;
        if (!GPU_SCENE_NATIVE || w < GameFacts.sceneWidth || h < GameFacts.sceneHeight) {
            w = GameFacts.sceneWidth;
            h = GameFacts.sceneHeight;
        }
        if (supersample > 1) {
            float factor = Math.min(supersampleAcross(), Math.min(maxSide / (float) w, maxSide / (float) h));
            if (factor > 1F) {
                w = Math.round(w * factor);
                h = Math.round(h * factor);
            }
        }
        return new Dimension(w, h);
    }

    /**
     * The lowest scale dynamic resolution may draw a race at in a window
     * showing it at {@code place}: the setting, but not below the picture's
     * own size; 1 when it is off or the window is no larger than the picture.
     * With supersampling ({@code across} times the shown size) it is a share
     * of the larger target, so the setting still counts from the shown size:
     * when the card cannot keep up, supersampling gives way first.
     */
    private static float lowestSceneScale(Rectangle place, float across) {
        int lowest = dynamicResolution;
        if (lowest == 0 || !GPU_SCENE_NATIVE) {
            return 1F;
        }
        float picture = Math.max(GameFacts.sceneWidth / (float) place.width,
                GameFacts.sceneHeight / (float) place.height);
        return Math.min(1F, Math.max(lowest / 100F, picture) / across);
    }

    /** Starts the GPU display on the window, or marks it unavailable for this session. */
    private void openGpu() {
        if (!(offImage instanceof BufferedImage)) {
            gpuUnavailable = true;
            return;
        }
        int generation;
        wantPresentLock();
        synchronized (presentLock) {
            gotPresentLock();
            if (!windowShown) {
                return;
            }
            generation = windowGeneration;
        }
        long window = windowHandle(); // outside the lock: AWT takes its own locks here
        wantPresentLock();
        synchronized (presentLock) {
            gotPresentLock();
            if (!windowShown || generation != windowGeneration) {
                return; // the window changed meanwhile; try again next frame
            }
            gpu = window == 0L ? null
                    : GpuDisplay.open(window, new Dimension(getWidth(), getHeight()),
                            GameFacts.sceneWidth, GameFacts.sceneHeight);
            if (gpu == null) {
                gpuUnavailable = true;
                if (window != 0L) {
                    RunApp.recreateWindow(); // in case Direct3D got as far as the window before failing
                }
                return;
            }
            gpuWindowGeneration = generation;
            gpuActive = true;
        }
    }

    /** A thread other than the presenter is about to take presentLock: right before {@code synchronized}. */
    private void wantPresentLock() {
        presentLockWanted.incrementAndGet();
    }

    /** That thread has presentLock: the first thing inside {@code synchronized}. */
    private void gotPresentLock() {
        presentLockWanted.decrementAndGet();
    }

    /**
     * The presenter, before it picks the scene and span for its next frame
     * (Presenter.run), then the moment, and takes presentLock: lets any other
     * thread waiting for the lock have it first (they take it for moments),
     * waiting at most {@link #PRESENT_LOCK_COURTESY_NANOS}. Waiting after any
     * of those was picked would show an older one, up to that long.
     */
    private void letPresentLockWaitersIn() {
        if (presentLockWanted.get() == 0) {
            return;
        }
        long until = System.nanoTime() + PRESENT_LOCK_COURTESY_NANOS;
        while (presentLockWanted.get() > 0 && System.nanoTime() - until < 0L) {
            Thread.yield();
        }
    }

    /** Stops the GPU display; the caller holds {@link #presentLock}. */
    private void closeGpu() {
        if (gpu != null) {
            gpu.close();
            gpu = null;
        }
        gpuActive = false;
        presentLock.notifyAll();
    }

    /** The window's native handle, or 0 when it cannot be had. */
    private long windowHandle() {
        try {
            return NativeWindow.handle(this);
        } catch (LinkageError ex) {
            HLogger.warn("The graphics card libraries are missing, drawing in software: " + ex);
            return 0L;
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        wantPresentLock();
        synchronized (presentLock) {
            gotPresentLock();
            windowShown = true;
            windowGeneration++;
        }
    }

    /**
     * The window is about to go (fullscreen switching remakes it). bgfx can
     * only be stopped from the game thread, so give it a moment to let go of
     * the window before it is destroyed.
     */
    @Override
    public void removeNotify() {
        wantPresentLock();
        synchronized (presentLock) {
            gotPresentLock();
            windowShown = false;
            windowGeneration++;
            long deadline = System.nanoTime() + WINDOW_RELEASE_WAIT_NANOS;
            while (gpuActive && !exwist) {
                long left = deadline - System.nanoTime();
                if (left <= 0L) {
                    break;
                }
                try {
                    presentLock.wait(Math.max(1L, left / 1_000_000L));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        super.removeNotify();
    }

    /** Turns drawing through the graphics card on or off, and saves the choice. */
    public static void setGpuRenderer(boolean on) {
        gpuRenderer = on;
        gpuUnavailable = false; // asking again tries again
        gpuRendererChanged = true;
    }

    public static boolean isGpuRenderer() {
        return gpuRenderer;
    }

    /** Sets how many samples per pixel races are drawn with on the graphics card (1 = off), and saves it. */
    public static void setMultisample(int samples) {
        multisample = samples;
        multisampleChanged = true;
    }

    public static int getMultisample() {
        return multisample;
    }

    /** Supersampling in samples per pixel: 2, 4 or 8, or 1 for off. */
    public static int getSupersample() {
        return supersample;
    }

    /** How many times the shown width and height supersampling draws at: the square root of the samples. */
    private static float supersampleAcross() {
        return (float) Math.sqrt(supersample);
    }

    /** The lowest share of the window races may be drawn at, in percent; 0 for off. */
    public static int getDynamicResolution() {
        return dynamicResolution;
    }

    /** The multisampling setting in words, with what the card made of it when that differs. */
    public static String describeMultisample() {
        int asked = multisample;
        String words = asked <= 1 ? "off" : asked + "x";
        if (!gpuRenderer) {
            return words + " (only with the gpu renderer)";
        }
        int used = multisampleInUse;
        if (asked > 1 && used != asked) {
            return words + " (the graphics card does " + (used <= 1 ? "none" : used + "x at most") + ")";
        }
        return words;
    }

    /** Sets supersampling, in samples per pixel (2, 4 or 8; 1 is off), saved on the next tick. */
    public static void setSupersample(int samples) {
        supersample = samples;
        supersampleChanged = true;
    }

    /** The size races were last drawn at with supersampling, for the settings; 0 before the first. */
    private static volatile int supersampleWidth;
    private static volatile int supersampleHeight;

    /** The supersampling setting in words, with the size it draws at and what the card made of it. */
    public static String describeSupersample() {
        if (supersample <= 1) {
            return "off";
        }
        String words = supersample + "x";
        if (!gpuRenderer) {
            return words + " (only with the gpu renderer)";
        }
        float used = supersampleInUse;
        int w = supersampleWidth;
        int h = supersampleHeight;
        String size = w > 0 && used > 1F ? ", races drawn at " + w + "x" + h : "";
        if (used > 1F && used < supersampleAcross() - 0.01F) {
            return words + size + String.format(" (%.2fx across: the graphics card's largest texture)", used);
        }
        return words + size;
    }

    /** 2, 4 or 8 for those (also with an "x"; "on" is 4), 1 for "off" or "1", else 0. */
    public static int parseSupersample(String text) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.endsWith("x")) {
            t = t.substring(0, t.length() - 1);
        }
        return switch (t) {
            case "on", "4" -> 4;
            case "2" -> 2;
            case "8" -> 8;
            case "off", "1" -> 1;
            default -> 0;
        };
    }

    /** 1, 2, 4, 8 or 16 for "off", "1", "2", "4", "8" or "16" (also with an "x"), or 0 if it is none of those. */
    public static int parseMultisample(String text) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.endsWith("x")) {
            t = t.substring(0, t.length() - 1);
        }
        return switch (t) {
            case "off", "1" -> 1;
            case "2" -> 2;
            case "4" -> 4;
            case "8" -> 8;
            case "16" -> 16;
            default -> 0;
        };
    }

    /**
     * Sets the lowest share of the window's size, in percent, dynamic
     * resolution may draw races at (DYNAMIC_RESOLUTION_MIN to 100, or 0 for
     * off), saved with the rest of the settings on the next tick.
     *
     * @return false if the value is out of range
     */
    public static boolean setDynamicResolution(int lowest) {
        if (lowest != 0 && (lowest < DYNAMIC_RESOLUTION_MIN || lowest > 100)) {
            return false;
        }
        dynamicResolution = lowest == 100 ? 0 : lowest; // never below the whole size is never scaling
        dynamicResolutionChanged = true;
        return true;
    }

    /** The dynamic resolution setting in words, with the scale races are drawn at now when it is on. */
    public static String describeDynamicResolution() {
        int lowest = dynamicResolution;
        if (lowest == 0) {
            return "off";
        }
        String words = "on, down to " + lowest + "% of the window";
        if (!gpuRenderer) {
            return words + " (only with the gpu renderer)";
        }
        return words + String.format(java.util.Locale.ROOT, "; races drawn at %d%% now",
                Math.round(sceneScaleInUse * 100F));
    }

    /** The lowest percent for "on" (the default), "off", or a number; -1 if it is none of those. */
    public static int parseDynamicResolution(String text) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.endsWith("%")) {
            t = t.substring(0, t.length() - 1);
        }
        switch (t) {
            case "off":
                return 0;
            case "on":
                return DYNAMIC_RESOLUTION_DEFAULT;
            default:
                try {
                    int lowest = Integer.parseInt(t);
                    return lowest == 0 || lowest >= DYNAMIC_RESOLUTION_MIN && lowest <= 100 ? lowest : -1;
                } catch (NumberFormatException ex) {
                    return -1;
                }
        }
    }

    /**
     * -Dnfm.dynres, else off in hidden test runs (their pictures are compared
     * pixel for pixel), else the saved choice, else on down to 50%.
     */
    private void loadDynamicResolution() {
        String property = System.getProperty("nfm.dynres");
        int lowest = DYNAMIC_RESOLUTION_DEFAULT;
        if (property != null) {
            lowest = parseDynamicResolution(property);
            if (lowest < 0) {
                HLogger.warn("Ignoring invalid nfm.dynres value: " + property);
                lowest = pinned() ? 0 : DYNAMIC_RESOLUTION_DEFAULT;
            }
        } else if (pinned()) {
            lowest = 0;
        } else {
            int saved = readcookie(DYNAMIC_RESOLUTION_COOKIE);
            if (saved == 0 || saved >= DYNAMIC_RESOLUTION_MIN && saved <= 100) {
                lowest = saved;
            }
        }
        dynamicResolution = lowest == 100 ? 0 : lowest;
        dynamicResolutionChanged = false;
    }

    private void saveDynamicResolutionIfChanged() {
        if (dynamicResolutionChanged) {
            dynamicResolutionChanged = false;
            savecookie(DYNAMIC_RESOLUTION_COOKIE, String.valueOf(dynamicResolution));
        }
    }

    private static final String GAMEPAD_COOKIE = "gamepad";
    private static final String RUMBLE_COOKIE = "rumble";
    private static final String STICK_STEERING_COOKIE = "stickcurve";
    private static final String STICK_DEAD_ZONE_COOKIE = "stickzone";
    private static final String STICK_SENSITIVITY_COOKIE = "sticksens";
    private static volatile boolean gamepadChanged;
    /** When the keyboard last pressed a key, System.nanoTime: the screens name the keys of what was used last. */
    private static volatile long keyboardNanos = 1L;
    /** Counts the race ticks whose keys were read, for the pads' stick steering (Gamepads.Pulse). */
    private static volatile int latchedTicks;

    /** {@code text} naming the keys or, while a game controller was used last, its buttons (Gamepads.prompt). */
    public static String prompt(String text) {
        return Gamepads.prompt(text, keyboardNanos);
    }

    /** How the stick steers: Gamepads.CLASSIC, LINEAR or PROGRESSIVE; saved. */
    public static void setStickSteering(int mode) {
        Gamepads.setSteering(mode);
        gamepadChanged = true;
    }

    /** The stick's dead zone in a race, % of its travel; saved. */
    public static void setStickDeadZone(int percent) {
        Gamepads.setDeadZone(percent);
        gamepadChanged = true;
    }

    /** How much steering a push of the stick gives, %; saved. */
    public static void setStickSensitivity(int percent) {
        Gamepads.setSensitivity(percent);
        gamepadChanged = true;
    }

    /** One line on how the stick steers. */
    public static String describeStick() {
        return "The stick steers " + Gamepads.steeringName(Gamepads.steering()) + ", dead zone " + Gamepads.deadZone()
                + "%" + (Gamepads.steering() == Gamepads.CLASSIC ? "" : ", sensitivity " + Gamepads.sensitivity() + "%")
                + ".";
    }

    /** Turns the game controllers on or off, and saves the choice. */
    public static void setGamepad(boolean on) {
        Gamepads.setOn(on);
        gamepadChanged = true;
    }

    /** Turns the controllers' shaking on hard hits on or off, and saves the choice. */
    public static void setRumble(boolean on) {
        Gamepads.setRumble(on);
        gamepadChanged = true;
    }

    /** One line on the controllers: on or off, which are connected, and whether they shake. */
    public static String describeGamepads() {
        if (!Gamepads.isOn()) {
            return "Game controllers are off.";
        }
        List<String> pads = Gamepads.connected();
        return (pads.isEmpty() ? "No game controller connected." : "Connected: " + String.join(", ", pads) + ".")
                + " Shaking on hits is " + (Gamepads.isRumble() ? "on" : "off") + ". " + describeStick();
    }

    /**
     * Starts reading game controllers: -Dnfm.gamepad=on|off, else never in
     * hidden test runs (a pad on the desk must not drive them), else as saved.
     * The live test reads them as the player's game does, but a pad neither
     * presses anything nor shakes.
     */
    private void startGamepads() {
        String property = System.getProperty("nfm.gamepad");
        if (property != null ? property.trim().equalsIgnoreCase("off") || property.trim().equalsIgnoreCase("false")
                : pinned()) {
            Gamepads.setOn(false);
            return;
        }
        if (property == null) {
            Gamepads.setOn(readcookie(GAMEPAD_COOKIE) != 0);
            Gamepads.setRumble(!LIVE && readcookie(RUMBLE_COOKIE) != 0);
        }
        // the stick: -Dnfm.gamepad.steering=<classic|linear|progressive>, .deadzone=<%>, .sensitivity=<%> for one
        // run, else as saved, else as the game always had it
        String steer = System.getProperty("nfm.gamepad.steering");
        int steerSaved = readcookie(STICK_STEERING_COOKIE);
        Gamepads.setSteering(steer != null ? Math.max(0, Gamepads.steeringNamed(steer))
                : steerSaved >= 0 ? steerSaved : Gamepads.CLASSIC);
        int zoneSaved = readcookie(STICK_DEAD_ZONE_COOKIE);
        Gamepads.setDeadZone(Integer.getInteger("nfm.gamepad.deadzone",
                zoneSaved > 0 ? zoneSaved : Gamepads.DEAD_ZONE_DEFAULT));
        int sensSaved = readcookie(STICK_SENSITIVITY_COOKIE);
        Gamepads.setSensitivity(Integer.getInteger("nfm.gamepad.sensitivity", sensSaved > 0 ? sensSaved : 100));
        gamepadChanged = false;
        Gamepads.start(new Gamepads.Keys() {
            @Override
            public void key(int code, boolean down) {
                if (down) {
                    pressKey(code, false, 0L);
                } else {
                    releaseKey(code, 0L);
                }
            }

            @Override
            public void keyFor(int player, int code, boolean down) {
                if (down) {
                    pressKeyFor(player, code, 0L);
                } else {
                    releaseKeyFor(player, code, 0L);
                }
            }

            @Override
            public int playerOf(int index, java.util.List<String> names) {
                return GameFacts.humans > 1 ? SplitRace.padOwner(index, names.size()) : -1;
            }

            @Override
            public boolean racing() {
                GameUi x = ui;
                return x != null && (x.fase == Phase.INGAME || x.fase == Phase.SPLITCARSELECT);
            }

            @Override
            public boolean driving() {
                GameUi x = ui;
                return x != null && x.fase == Phase.INGAME;
            }

            @Override
            public int tick() {
                return latchedTicks;
            }

            @Override
            public boolean focused() {
                return !LIVE && !lostfcs && !exwist;
            }
        });
    }

    private static final String HDR_COOKIE = "hdr";
    /** GpuDisplay.HDR_OFF, HDR_AUTO or HDR_FORCE. */
    private static volatile int hdrMode = nfm.lit.gpu.GpuDisplay.HDR_AUTO;
    private static volatile boolean hdrChanged;
    /** What the graphics card made of hdrMode, for the console. */
    private static volatile String hdrInUse = "";

    /** HDR_OFF, HDR_AUTO or HDR_FORCE for "off", "auto" or "force", or -1 if it is none of those. */
    public static int parseHdr(String text) {
        return switch (text.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "off", "false" -> nfm.lit.gpu.GpuDisplay.HDR_OFF;
            case "auto", "on", "true" -> nfm.lit.gpu.GpuDisplay.HDR_AUTO;
            case "force" -> nfm.lit.gpu.GpuDisplay.HDR_FORCE;
            default -> -1;
        };
    }

    /** HDR_OFF or HDR_AUTO, saved. */
    public static void setHdr(int mode) {
        hdrMode = mode;
        hdrChanged = true;
    }

    /** GpuDisplay.HDR_OFF, HDR_AUTO or HDR_FORCE. */
    public static int getHdr() {
        return hdrMode;
    }

    /** Paper white in nits, 0 for Windows' SDR white. */
    public static int getPaperWhite() {
        return paperWhite;
    }

    /** The display's peak in nits, 0 for what the monitor says. */
    public static int getPeak() {
        return peakNits;
    }

    /** The HDR setting in words, with what it does on this monitor. */
    public static String describeHdr() {
        String words = switch (hdrMode) {
            case nfm.lit.gpu.GpuDisplay.HDR_OFF -> "off";
            case nfm.lit.gpu.GpuDisplay.HDR_FORCE -> "forced";
            default -> "auto";
        };
        if (!gpuRenderer) {
            return words + " (only with the gpu renderer)";
        }
        String inUse = hdrInUse;
        return inUse.isEmpty() || hdrMode == nfm.lit.gpu.GpuDisplay.HDR_OFF ? words : words + ": " + inUse;
    }

    /** -Dnfm.hdr, else off in hidden test runs (their pictures are compared pixel for pixel), else the saved choice. */
    private void loadHdr() {
        String property = System.getProperty("nfm.hdr");
        int mode = nfm.lit.gpu.GpuDisplay.HDR_AUTO;
        if (property != null) {
            mode = parseHdr(property);
            if (mode < 0) {
                HLogger.warn("Ignoring invalid nfm.hdr value: " + property);
                mode = nfm.lit.gpu.GpuDisplay.HDR_AUTO;
            }
        } else if (pinned()) {
            mode = nfm.lit.gpu.GpuDisplay.HDR_OFF;
        } else if (readcookie(HDR_COOKIE) == 0) {
            mode = nfm.lit.gpu.GpuDisplay.HDR_OFF;
        }
        hdrMode = mode;
        hdrChanged = false;
    }

    private void saveHdrIfChanged() {
        if (hdrChanged) {
            hdrChanged = false;
            savecookie(HDR_COOKIE, hdrMode == nfm.lit.gpu.GpuDisplay.HDR_OFF ? "0" : "1");
            savecookie(PAPER_WHITE_COOKIE, String.valueOf(paperWhite));
            savecookie(PEAK_COOKIE, String.valueOf(peakNits));
        }
    }

    private static final String PAPER_WHITE_COOKIE = "paperwhite";
    private static final String PEAK_COOKIE = "peaknits";
    /** In HDR, the game's white in nits; 0 follows Windows' SDR content brightness. */
    private static volatile int paperWhite;
    /** In HDR, the display's peak in nits; 0 takes what the monitor tells Windows. */
    private static volatile int peakNits;

    /**
     * Nits for "auto" (0) or a number from {@code min} to {@code max}, also
     * with "nits" after it; -1 if it is none of those.
     */
    public static int parseNits(String text, int min, int max) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.equals("auto")) {
            return 0;
        }
        if (t.endsWith("nits")) {
            t = t.substring(0, t.length() - 4).trim();
        }
        try {
            int nits = Integer.parseInt(t);
            return nits >= min && nits <= max ? nits : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** Paper white in nits, or 0 for Windows' SDR white; saved. */
    public static void setPaperWhite(int nits) {
        paperWhite = nits;
        hdrChanged = true;
    }

    /** The display's peak in nits, or 0 for what the monitor says; saved. */
    public static void setPeak(int nits) {
        peakNits = nits;
        hdrChanged = true;
    }

    /** A saved or given brightness: 0 (auto) or within range, else 0. */
    private static int nitsOrAuto(int nits, int min, int max) {
        return nits >= min && nits <= max ? nits : 0;
    }

    /** -Dnfm.hdr.white and -Dnfm.hdr.peak, else the saved values (hidden runs: Windows' and the monitor's). */
    private void loadHdrBrightness() {
        int white = nitsOrAuto(readcookie(PAPER_WHITE_COOKIE), nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MIN,
                nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MAX);
        int peak = nitsOrAuto(readcookie(PEAK_COOKIE), nfm.lit.gpu.GpuDisplay.PEAK_MIN,
                nfm.lit.gpu.GpuDisplay.PEAK_MAX);
        String property = System.getProperty("nfm.hdr.white");
        if (property != null) {
            int nits = parseNits(property, nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MIN, nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MAX);
            if (nits < 0) {
                HLogger.warn("Ignoring invalid nfm.hdr.white value: " + property);
            } else {
                white = nits;
            }
        }
        property = System.getProperty("nfm.hdr.peak");
        if (property != null) {
            int nits = parseNits(property, nfm.lit.gpu.GpuDisplay.PEAK_MIN, nfm.lit.gpu.GpuDisplay.PEAK_MAX);
            if (nits < 0) {
                HLogger.warn("Ignoring invalid nfm.hdr.peak value: " + property);
            } else {
                peak = nits;
            }
        }
        paperWhite = white;
        peakNits = peak;
    }

    private static final String VOLUME_COOKIE = "vol";
    private static final String MONO_COOKIE = "soundmono";
    private static final boolean[] volumeChanged = new boolean[nfm.lit.audio.Sound3D.BUS_NAMES.length];
    private static volatile boolean monoChanged;

    /** The bus of this name ("master", "engines", "effects", "music", "interface"), or -1. */
    public static int parseBus(String text) {
        return java.util.Arrays.asList(nfm.lit.audio.Sound3D.BUS_NAMES)
                .indexOf(text.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /** Sets a bus's volume in percent, saved; the 3D sound takes it at once. */
    public static synchronized void setVolume(int bus, int percent) {
        nfm.lit.audio.Sound3D.setBusLevel(bus, Math.max(0, Math.min(100, percent)) / 100F);
        volumeChanged[bus] = true;
    }

    /** Every bus's volume in words. */
    public static String describeVolumes() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < nfm.lit.audio.Sound3D.BUS_NAMES.length; i++) {
            b.append(i == 0 ? "" : ", ").append(nfm.lit.audio.Sound3D.BUS_NAMES[i]).append(' ')
                    .append(Math.round(nfm.lit.audio.Sound3D.busLevel(i) * 100F));
        }
        return b.toString();
    }

    /** Mono output for the 3D sound, saved; at once. */
    public static void setMono(boolean on) {
        nfm.lit.audio.Sound3D.setMono(on);
        monoChanged = true;
    }

    /* ---------------------------------------------------------- the speakers */

    /* device names are saved as text; none of these names holds another cookie's */
    private static final String SPEAKER_COOKIE = "speakermain";
    private static final String SECOND_SPEAKER_COOKIE = "speakersecond";
    /** 1 the second speaker plays race events and clicks, 2 race events only. */
    private static final String SECOND_PLAYS_COOKIE = "speakerplays";
    private static volatile boolean speakersChanged;
    /** The devices as last listed, and when: listing asks Windows, so the settings ask at most twice a second. */
    private static volatile java.util.List<String> devicesSeen = java.util.List.of();
    private static volatile long devicesSeenAt;

    /** Windows' output devices by name, listed at most twice a second. */
    public static java.util.List<String> soundDevices() {
        long now = System.nanoTime();
        if (now - devicesSeenAt > 500_000_000L || devicesSeenAt == 0L) {
            devicesSeen = nfm.lit.audio.Sound3D.devices();
            devicesSeenAt = now;
        }
        return devicesSeen;
    }

    /** Chooses where the game plays, by device name; null follows Windows' default. Saved; at once. */
    public static void setSpeaker(String name) {
        nfm.lit.audio.Sound3D.setSpeakers(name, nfm.lit.audio.Sound3D.secondSpeaker(),
                nfm.lit.audio.Sound3D.secondClicks());
        speakersChanged = true;
    }

    /** Chooses the second speaker, by device name; null for none. Saved; at once. */
    public static void setSecondSpeaker(String name) {
        nfm.lit.audio.Sound3D.setSpeakers(nfm.lit.audio.Sound3D.speaker(), name,
                nfm.lit.audio.Sound3D.secondClicks());
        speakersChanged = true;
    }

    /** Whether the second speaker takes the menus' clicks as well as the race's events. Saved; at once. */
    public static void setSecondPlaysClicks(boolean clicks) {
        nfm.lit.audio.Sound3D.setSpeakers(nfm.lit.audio.Sound3D.speaker(),
                nfm.lit.audio.Sound3D.secondSpeaker(), clicks);
        speakersChanged = true;
    }

    /** The speakers in words, for the console and the log. */
    public static String describeSpeakers() {
        String main = nfm.lit.audio.Sound3D.speaker();
        String second = nfm.lit.audio.Sound3D.secondSpeaker();
        return "speaker " + (main == null ? "Windows default" : main) + ", second "
                + (second == null ? "off" : second + " (" + nfm.lit.audio.Sound3D.secondStatus() + ")")
                + (nfm.lit.audio.Sound3D.secondClicks() ? ", race events and clicks" : ", race events");
    }

    /**
     * The speakers: -Dnfm.sound.speaker, .second and .secondplays where
     * given, else as saved. A hidden run plays on no device and keeps no
     * second speaker unless its properties ask for one (render, for tests).
     */
    private void loadSpeakers() {
        boolean hidden = HIDDEN_RUN;
        String main = System.getProperty("nfm.sound.speaker");
        if (main == null && !hidden) {
            main = readcookieText(SPEAKER_COOKIE);
        }
        String second = System.getProperty("nfm.sound.second");
        if (second == null && !hidden) {
            second = readcookieText(SECOND_SPEAKER_COOKIE);
        }
        String plays = System.getProperty("nfm.sound.secondplays");
        boolean clicks = plays != null ? !plays.equalsIgnoreCase("events") : hidden || readcookie(SECOND_PLAYS_COOKIE) != 2;
        if (Boolean.getBoolean("nfm.sound.devicetest")) {
            nfm.lit.audio.Sound3D.fakeDevices(java.util.List.of("Speakers (Realtek(R) Audio)",
                    "Headphones (Wireless Controller)", "LG ULTRAGEAR (NVIDIA High Definition Audio)"));
        }
        nfm.lit.audio.Sound3D.setSpeakers(isDefault(main) ? null : main,
                second == null || second.equalsIgnoreCase("off") ? null : second, clicks);
        speakersChanged = false;
    }

    private static boolean isDefault(String name) {
        return name == null || name.equalsIgnoreCase("default");
    }

    private void saveSpeakersIfChanged() {
        if (speakersChanged) {
            speakersChanged = false;
            String main = nfm.lit.audio.Sound3D.speaker();
            String second = nfm.lit.audio.Sound3D.secondSpeaker();
            savecookie(SPEAKER_COOKIE, main == null ? "" : main);
            savecookie(SECOND_SPEAKER_COOKIE, second == null ? "" : second);
            savecookie(SECOND_PLAYS_COOKIE, nfm.lit.audio.Sound3D.secondClicks() ? "1" : "2");
        }
    }

    /* the track's sound effects and HDR audio; the names must not hold another cookie's (they are matched in part) */
    private static final String OCCLUSION_COOKIE = "occlusion";
    private static final String PATHS_COOKIE = "soundpaths";
    private static final String REVERB_COOKIE = "trackreverb";
    private static final String HDR_AUDIO_COOKIE = "audiorange";
    private static volatile boolean audioEffectsChanged;

    public static void setOcclusion(boolean on) {
        nfm.lit.audio.Sound3D.setOcclusion(on);
        audioEffectsChanged = true;
    }

    public static void setSoundPaths(boolean on) {
        nfm.lit.audio.Sound3D.setPaths(on);
        audioEffectsChanged = true;
    }

    public static void setReverb(boolean on) {
        nfm.lit.audio.Sound3D.setReverb(on);
        audioEffectsChanged = true;
    }

    /** HDR audio's range in dB, 0 for off, saved. */
    public static void setHdrAudio(int db) {
        nfm.lit.audio.Sound3D.setHdrRange(db);
        audioEffectsChanged = true;
    }

    public static String describeAudioEffects() {
        int range = nfm.lit.audio.Sound3D.hdrRange();
        return "occlusion " + (nfm.lit.audio.Sound3D.isOcclusion() ? "on" : "off")
                + ", paths " + (nfm.lit.audio.Sound3D.isPaths() ? "on" : "off")
                + ", reverb " + (nfm.lit.audio.Sound3D.isReverb() ? "on" : "off")
                + ", HDR audio " + (range == 0 ? "off" : range + " dB");
    }

    /* each action's keys, one cookie each: "keybind01" on (never "keybind1": cookies are matched in part) */
    private static String keyCookie(int action) {
        return String.format("keybind%02d", action + 1);
    }

    /** The keys as saved; hidden runs keep the game's own. */
    private void loadKeys() {
        int[] saved = new int[KeyBindings.COUNT];
        for (int a = 0; a < saved.length; a++) {
            saved[a] = readcookie(keyCookie(a));
        }
        KeyBindings.load(saved);
    }

    /*
     * Split screen's choices and keys. Cookies are found by part of their
     * name, so none of these is part of another's, nor holds one ("sound",
     * "vol"): hence "splitaudio" and "splitkey01" on.
     */
    private static final String[] SPLIT_COOKIES = {"splitview", "splitrivals", "splitaudio", "splitpadone",
        "splitpadtwo", "splitcarone", "splitcartwo"};

    private static String splitKeyCookie(int i) {
        return String.format("splitkey%02d", i + 1);
    }

    /** Split screen's saved choices and keys, or the game's own in hidden runs. A controller is saved 2 up. */
    private void loadSplit() {
        int[] v = new int[SPLIT_COOKIES.length];
        for (int i = 0; i < v.length; i++) {
            v[i] = readcookie(SPLIT_COOKIES[i]);
        }
        if (v[0] >= SplitRace.VIEW_AUTO && v[0] <= SplitRace.VIEW_STACKED) {
            SplitRace.view = v[0];
        }
        if (v[1] >= 0 && v[1] <= SplitRace.MAX_RIVALS) {
            SplitRace.rivals = v[1];
        }
        if (v[2] >= SplitRace.SOUND_ONE && v[2] <= SplitRace.SOUND_EACH) {
            SplitRace.sound = v[2];
        }
        for (int p = 0; p < 2; p++) {
            if (v[3 + p] >= 0) {
                SplitRace.pads[p] = v[3 + p] - 2;
            }
            if (v[5 + p] >= 0 && v[5 + p] < GameFacts.numberOfCars) {
                SplitRace.cars[p] = v[5 + p];
            }
        }
        int[] keys = new int[SplitKeys.count()];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = readcookie(splitKeyCookie(i));
        }
        SplitKeys.load(keys);
        SplitRace.changed = false;
    }

    private void saveSplitIfChanged() {
        boolean keys = SplitKeys.takeChanged();
        boolean choices = SplitRace.changed;
        SplitRace.changed = false;
        if (choices) {
            int[] v = {SplitRace.view, SplitRace.rivals, SplitRace.sound, SplitRace.pads[0] + 2,
                SplitRace.pads[1] + 2, SplitRace.cars[0], SplitRace.cars[1]};
            for (int i = 0; i < v.length; i++) {
                savecookie(SPLIT_COOKIES[i], String.valueOf(v[i]));
            }
        }
        if (keys) {
            for (int i = 0; i < SplitKeys.count(); i++) {
                savecookie(splitKeyCookie(i), String.valueOf(SplitKeys.saved(i)));
            }
        }
    }

    private void saveKeysIfChanged() {
        if (KeyBindings.takeChanged()) {
            for (int a = 0; a < KeyBindings.COUNT; a++) {
                savecookie(keyCookie(a), String.valueOf(KeyBindings.saved(a)));
            }
        }
    }

    /** The saved switches (each saved as 1 on, 2 off), or all on in hidden runs; HDR audio off unless saved. */
    private void loadAudioEffects() {
        nfm.lit.audio.Sound3D.setOcclusion(readcookie(OCCLUSION_COOKIE) != 2);
        nfm.lit.audio.Sound3D.setPaths(readcookie(PATHS_COOKIE) != 2);
        nfm.lit.audio.Sound3D.setReverb(readcookie(REVERB_COOKIE) != 2);
        int range = readcookie(HDR_AUDIO_COOKIE);
        nfm.lit.audio.Sound3D.setHdrRange(range > 0 && range <= 24 ? range : 0);
        audioEffectsChanged = false;
    }

    private void saveAudioEffectsIfChanged() {
        if (audioEffectsChanged) {
            audioEffectsChanged = false;
            savecookie(OCCLUSION_COOKIE, nfm.lit.audio.Sound3D.isOcclusion() ? "1" : "2");
            savecookie(PATHS_COOKIE, nfm.lit.audio.Sound3D.isPaths() ? "1" : "2");
            savecookie(REVERB_COOKIE, nfm.lit.audio.Sound3D.isReverb() ? "1" : "2");
            savecookie(HDR_AUDIO_COOKIE, String.valueOf(nfm.lit.audio.Sound3D.hdrRange()));
        }
    }

    /** The volumes and mono as saved; hidden runs keep everything at full and in stereo. */
    private void loadVolumes() {
        for (int i = 0; i < nfm.lit.audio.Sound3D.BUS_NAMES.length; i++) {
            int saved = readcookie(VOLUME_COOKIE + nfm.lit.audio.Sound3D.BUS_NAMES[i]);
            nfm.lit.audio.Sound3D.setBusLevel(i, saved >= 0 && saved <= 100 ? saved / 100F : 1F);
            volumeChanged[i] = false;
        }
        nfm.lit.audio.Sound3D.setMono(readcookie(MONO_COOKIE) == 1);
        monoChanged = false;
    }

    private void saveVolumesIfChanged() {
        for (int i = 0; i < volumeChanged.length; i++) {
            boolean changed;
            synchronized (GameSparker.class) {
                changed = volumeChanged[i];
                volumeChanged[i] = false;
            }
            if (changed) {
                savecookie(VOLUME_COOKIE + nfm.lit.audio.Sound3D.BUS_NAMES[i],
                        String.valueOf(Math.round(nfm.lit.audio.Sound3D.busLevel(i) * 100F)));
            }
        }
        if (monoChanged) {
            monoChanged = false;
            savecookie(MONO_COOKIE, nfm.lit.audio.Sound3D.isMono() ? "1" : "0");
        }
    }

    private static final String MUSIC_SEPARATION_COOKIE = "musicsep";
    private static volatile boolean musicSeparationChanged;

    /** Sets the music's stereo separation in percent (0 to 200), saved; the music playing takes it at once. */
    public static void setMusicSeparation(int percent) {
        nfm.lit.audio.StreamMusic.setSeparation(percent);
        musicSeparationChanged = true;
    }

    /** The music setting in words: its stereo separation, and what plays it. */
    public static String describeMusic() {
        String by = newSound && nfm.lit.audio.StreamMusic.available() ? "played by the 3D sound through libopenmpt"
                : "played by BASS, which keeps its own separation";
        return "stereo separation " + nfm.lit.audio.StreamMusic.separation() + "%, " + by;
    }

    /** -Dnfm.music.separation, else the saved choice, else the default; hidden runs always use the default. */
    private void loadMusicSeparation() {
        String property = System.getProperty("nfm.music.separation");
        int percent = nfm.lit.audio.StreamMusic.DEFAULT_SEPARATION;
        if (property != null) {
            try {
                percent = Integer.parseInt(property.trim());
            } catch (NumberFormatException ex) {
                HLogger.warn("Ignoring invalid nfm.music.separation value: " + property);
            }
        } else {
            int saved = readcookie(MUSIC_SEPARATION_COOKIE);
            if (saved >= 0) {
                percent = saved;
            }
        }
        nfm.lit.audio.StreamMusic.setSeparation(percent);
        musicSeparationChanged = false;
    }

    private void saveMusicSeparationIfChanged() {
        if (musicSeparationChanged) {
            musicSeparationChanged = false;
            savecookie(MUSIC_SEPARATION_COOKIE, String.valueOf(nfm.lit.audio.StreamMusic.separation()));
        }
    }

    private static final String SOUND_COOKIE = "sound3d";
    /** The new (3D) sound, or Classic: the game's own sound as it always played. */
    private static volatile boolean newSound = true;
    private static volatile boolean newSoundChanged;
    /** The new sound was started (or found it could not be) for the current setting. */
    private boolean newSoundTried;

    /** True for "3d", "new" or "on", false for "classic" or "off", null for anything else. */
    public static Boolean parseSound(String text) {
        return switch (text.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "3d", "new", "on" -> Boolean.TRUE;
            case "classic", "off" -> Boolean.FALSE;
            default -> null;
        };
    }

    /** True for the new (3D) sound, false for Classic. */
    public static boolean isNewSound() {
        return newSound;
    }

    /** Switches between the new sound and Classic, saved; takes effect on the next tick. */
    public static void setNewSound(boolean on) {
        newSound = on;
        newSoundChanged = true;
    }

    /** The sound setting in words, with the device and HRTF when the new sound plays. */
    public static String describeSound() {
        if (!newSound) {
            return "classic";
        }
        return nfm.lit.audio.Sound3D.isActive() ? "3d (" + nfm.lit.audio.Sound3D.status() + ")"
                : "3d (" + nfm.lit.audio.Sound3D.status() + "; Classic plays meanwhile)";
    }

    /** -Dnfm.sound, else the saved choice, else the new sound. */
    private void loadSound() {
        String property = System.getProperty("nfm.sound");
        boolean on = true;
        if (property != null) {
            Boolean parsed = parseSound(property);
            if (parsed == null) {
                HLogger.warn("Ignoring invalid nfm.sound value: " + property);
            } else {
                on = parsed;
            }
        } else if (readcookie(SOUND_COOKIE) == 0) {
            on = false;
        }
        newSound = on;
        newSoundChanged = false;
    }

    /**
     * Saves a changed sound setting and starts or stops the new sound to
     * match, once the game's clips are loaded; on the game thread, once a
     * tick. Classic's clips are stopped when the new sound takes over, so a
     * looping engine does not carry on underneath it.
     */
    private void applySound() {
        if (newSoundChanged) {
            newSoundChanged = false;
            savecookie(SOUND_COOKIE, newSound ? "1" : "0");
            newSoundTried = false;
            if (!newSound) {
                nfm.lit.audio.Sound3D.setWanted(false);
            }
        }
        if (newSound && !newSoundTried && ui != null && !ui.sm.clips().isEmpty()) {
            newSoundTried = true;
            nfm.lit.audio.Sound3D.setWanted(true);
            nfm.lit.audio.Sound3D.start(ui.sm);
            if (nfm.lit.audio.Sound3D.isActive()) {
                ui.sm.stopClassic();
            }
        }
    }

    /**
     * Tells the new sound where every car and the camera are at the end of
     * this tick, and what each engine is doing, judged the way the game
     * judges the player's engine (see GameUi.playsounds).
     */
    /** How far the ground the 3D sound traces against reaches past the stage's pieces. */
    private static final int SOUND_GROUND_MARGIN = 20_000;

    /**
     * Hands the stage's pieces to the 3D sound as triangles in the world,
     * with the ground under them, so cars behind a hill or a wall are
     * muffled and the track rings as its shape makes it. Each piece is
     * placed and turned as the renderer turns it; green faces are taken for
     * foliage, glass for glass, the rest for concrete and rock. Reads the
     * pieces only, so the race is untouched.
     */
    private void sendSoundStage(ContO[] pieces) {
        int vertices = 4;
        int triangles = 2;
        for (int i = GameFacts.numberOfPlayers; i < nob; i++) {
            ContO c = pieces[i];
            for (int j = 0; c != null && j < c.npl; j++) {
                int n = Math.min(c.p[j].n, c.p[j].ox.length);
                if (n >= 3) {
                    vertices += n;
                    triangles += n - 2;
                }
            }
        }
        float[] v = new float[3 * vertices];
        int[] t = new int[3 * triangles];
        byte[] kinds = new byte[triangles];
        int vi = 0;
        int ti = 0;
        float minX = -SOUND_GROUND_MARGIN;
        float maxX = SOUND_GROUND_MARGIN;
        float minZ = -SOUND_GROUND_MARGIN;
        float maxZ = SOUND_GROUND_MARGIN;
        for (int i = GameFacts.numberOfPlayers; i < nob; i++) {
            ContO c = pieces[i];
            if (c == null) {
                continue;
            }
            double xy = Math.toRadians(c.xy);
            double zy = Math.toRadians(c.zy);
            double xz = Math.toRadians(c.xz);
            float sxy = (float) Math.sin(xy);
            float cxy = (float) Math.cos(xy);
            float szy = (float) Math.sin(zy);
            float czy = (float) Math.cos(zy);
            float sxz = (float) Math.sin(xz);
            float cxz = (float) Math.cos(xz);
            for (int j = 0; j < c.npl; j++) {
                Plane plane = c.p[j];
                int n = Math.min(plane.n, plane.ox.length);
                if (n < 3) {
                    continue;
                }
                int first = vi;
                for (int k = 0; k < n; k++) {
                    // as Plane.d turns it: by xy, then zy, then xz, about the piece's middle
                    float x = plane.ox[k];
                    float y = plane.oy[k];
                    float z = plane.oz[k];
                    float x1 = x * cxy - y * sxy;
                    float y1 = x * sxy + y * cxy;
                    float y2 = y1 * czy - z * szy;
                    float z2 = y1 * szy + z * czy;
                    float x3 = x1 * cxz - z2 * sxz;
                    float z3 = x1 * sxz + z2 * cxz;
                    v[3 * vi] = c.x + x3;
                    v[3 * vi + 1] = c.y + y2;
                    v[3 * vi + 2] = c.z + z3;
                    minX = Math.min(minX, v[3 * vi] - SOUND_GROUND_MARGIN);
                    maxX = Math.max(maxX, v[3 * vi] + SOUND_GROUND_MARGIN);
                    minZ = Math.min(minZ, v[3 * vi + 2] - SOUND_GROUND_MARGIN);
                    maxZ = Math.max(maxZ, v[3 * vi + 2] + SOUND_GROUND_MARGIN);
                    vi++;
                }
                int[] rgb = plane.c;
                byte kind = plane.glass ? nfm.lit.audio.Sound3D.SURFACE_GLASS
                        : rgb[1] > rgb[0] * 1.15F && rgb[1] > rgb[2] * 1.15F ? nfm.lit.audio.Sound3D.SURFACE_FOLIAGE
                        : nfm.lit.audio.Sound3D.SURFACE_HARD;
                for (int k = 1; k < n - 1; k++) {
                    t[3 * ti] = first;
                    t[3 * ti + 1] = first + k;
                    t[3 * ti + 2] = first + k + 1;
                    kinds[ti++] = kind;
                }
            }
        }
        float[][] corners = {{minX, minZ}, {maxX, minZ}, {maxX, maxZ}, {minX, maxZ}};
        int ground = vi;
        for (float[] corner : corners) {
            v[3 * vi] = corner[0];
            v[3 * vi + 1] = Medium.ground;
            v[3 * vi + 2] = corner[1];
            vi++;
        }
        int[][] halves = {{0, 1, 2}, {0, 2, 3}};
        for (int[] half : halves) {
            for (int k = 0; k < 3; k++) {
                t[3 * ti + k] = ground + half[k];
            }
            kinds[ti++] = nfm.lit.audio.Sound3D.SURFACE_GROUND;
        }
        nfm.lit.audio.Sound3D.setStage(v, t, kinds);
    }

    private void publishSound() {
        if (!nfm.lit.audio.Sound3D.isActive() || racers == null || sceneObjects == null) {
            return;
        }
        nfm.lit.audio.Sound3D.Moment m = new nfm.lit.audio.Sound3D.Moment();
        m.nanos = System.nanoTime();
        m.tickNanos = currentTickNanos;
        m.cameraX = Medium.x + Medium.cx;
        m.cameraY = Medium.y + Medium.cy;
        m.cameraZ = Medium.z + Medium.cz;
        m.yaw = Medium.xz;
        m.pitch = Medium.zy;
        m.muted = Control.mutes;
        m.player = 0;
        boolean live = ui.fase == Phase.INGAME && ui.starcnt < 35;
        boolean replay = ui.fase == Phase.INSTANTREPLAY || ui.fase == Phase.GAMEHIGHLIGHT
                || ui.fase == Phase.CAUGHTHIGHLIGHT;
        int n = Math.min(GameFacts.numberOfPlayers, Math.min(racers.length, sceneObjects.length));
        m.cars = new nfm.lit.audio.Sound3D.Car[n];
        m.raceShown = ui.fase == Phase.INGAME || replay;
        if (!replay) {
            replayHeard = false;
        }
        for (int i = 0; i < n; i++) {
            Madness r = racers[i];
            ContO c = sceneObjects[i];
            Control k = u[i];
            nfm.lit.audio.Sound3D.Car car = new nfm.lit.audio.Sound3D.Car();
            if (replay && r != null && c != null) {
                replayCar(i, r, c, car);
            } else if (r != null && c != null && k != null) {
                car.x = c.x;
                car.y = c.y;
                car.z = c.z;
                car.speed = r.speed;
                car.engine = r.stat.engine;
                car.bands = r.stat.swits;
                car.running = live && !r.dest;
                car.throttle = k.up && r.speed > 0F || k.down && r.speed < 10F;
                car.spinning = r.capsized || r.skid == 1 && k.handb || slipping(r.scz) || slipping(r.scx)
                        || k.up && r.speed < 10F;
                car.grounded = r.mtouch;
                car.fullPower = r.power == 98F;
            }
            if (c != null) {
                car.yaw = c.xz;
                car.pitch = c.zy;
                car.roll = c.xy;
            }
            FeatureBridge.soundCar(i, car, replay); // the rebuilt engine sound, when its extra is on
            m.cars[i] = car;
        }
        replayHeard = replay;
        nfm.lit.audio.Sound3D.publish(m);
    }

    /* replays keep where each car was, not how it was driven: the 3D sound works its engine out from that */
    private final float[][] replayPlace = new float[FramePose.SLOTS][3];
    private final float[] replaySpeed = new float[FramePose.SLOTS];
    private boolean replayHeard;

    /**
     * A car in a replay or highlight, heard from the replay camera: its
     * speed is how far it moved this tick (a car moves by its speed each
     * tick), on the throttle while it is not slowing. While the picture holds
     * still on an event, the engines hold their note.
     */
    private void replayCar(int i, Madness r, ContO c, nfm.lit.audio.Sound3D.Car car) {
        float[] was = replayPlace[i];
        float dx = c.x - was[0];
        float dy = c.y - was[1];
        float dz = c.z - was[2];
        float moved = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float before = replaySpeed[i];
        if (!replayHeard || moved > 2_000F) {
            replaySpeed[i] = 0F; // the replay started or cut to another moment
        } else if (ui.fase != Phase.CAUGHTHIGHLIGHT) {
            replaySpeed[i] += (moved - replaySpeed[i]) * 0.5F;
        }
        was[0] = c.x;
        was[1] = c.y;
        was[2] = c.z;
        car.x = c.x;
        car.y = c.y;
        car.z = c.z;
        car.speed = replaySpeed[i];
        car.engine = r.stat.engine;
        car.bands = r.stat.swits;
        car.running = true;
        car.throttle = replaySpeed[i] >= before - 1F && replaySpeed[i] > 5F;
        car.grounded = true;
    }

    /** One wheel slides against the others, as GameUi.playsounds tells wheelspin. */
    private static boolean slipping(float[] wheels) {
        return Math.abs(wheels[0] - (wheels[1] + wheels[0] + wheels[2] + wheels[3]) / 4F) > 1.0F;
    }

    /** How long a hidden test run stays in the main menu before going on, for watching it: -Dnfm.autotest.menuhold=<ms>. */
    private static final long MENU_HOLD_MILLIS = Long.getLong("nfm.autotest.menuhold", 0L);
    /** How long a hidden test run stays in the car select, for measuring its frames: -Dnfm.autotest.carhold=<ms>. */
    private static final long CAR_HOLD_MILLIS = Long.getLong("nfm.autotest.carhold", 0L);
    /** While it stays there, the next car is picked every so often, to watch it drop in: -Dnfm.autotest.carswitch=<ms>. */
    private static final long CAR_SWITCH_MILLIS = Long.getLong("nfm.autotest.carswitch", 0L);

    /**
     * Window sizes a hidden test run changes to during the race, as a player
     * would from the settings: -Dnfm.autotest.resize=3840x1080@9000,1920x1080@15000
     * (in milliseconds of the race).
     */
    private static final String[] RESIZES = System.getProperty("nfm.autotest.resize", "").isBlank() ? new String[0]
            : System.getProperty("nfm.autotest.resize").split(",");

    /** Makes the next of {@link #RESIZES} once the race has run long enough; returns how many are made. */
    private static int resizeHiddenWindowAt(long inGameMillis, int step) {
        if (step >= RESIZES.length) {
            return step;
        }
        String[] sizeAt = RESIZES[step].trim().split("@");
        if (inGameMillis < Long.parseLong(sizeAt[1])) {
            return step;
        }
        String[] wh = sizeAt[0].split("x");
        RunApp.resizeHiddenWindow(Integer.parseInt(wh[0]), Integer.parseInt(wh[1]));
        System.out.println("[autotest] window now " + sizeAt[0]);
        return step + 1;
    }

    /** A smoke or live test, a race check or another run that must stay off the player's screen and speakers. */
    private static final boolean HIDDEN_RUN = RaceSession.hiddenRun();

    /**
     * The live test (-Dnfm.live=true with -Dnfm.autotest, see test\live.ps1):
     * the hidden test run with the game as the player has it, their saved
     * settings, progress, mods and window or fullscreen size, in a window
     * shown off every monitor so the card presents as it does for them. It
     * still plays nothing, takes no input, and saves nothing.
     */
    static final boolean LIVE = HIDDEN_RUN && Boolean.getBoolean("nfm.live");

    /**
     * The saved settings are not read: a hidden test run, other than the live
     * one, keeps the game's own. {@link #readcookie} answers "none saved" in
     * it, so a setting needs its own check only where the test's value is not
     * the one with nothing saved (the software renderer, say).
     */
    private static boolean pinned() {
        return HIDDEN_RUN && !LIVE;
    }

    private void saveGamepadIfChanged() {
        if (gamepadChanged) {
            gamepadChanged = false;
            savecookie(GAMEPAD_COOKIE, Gamepads.isOn() ? "1" : "0");
            savecookie(RUMBLE_COOKIE, Gamepads.isRumble() ? "1" : "0");
            savecookie(STICK_STEERING_COOKIE, String.valueOf(Gamepads.steering()));
            savecookie(STICK_DEAD_ZONE_COOKIE, String.valueOf(Gamepads.deadZone()));
            savecookie(STICK_SENSITIVITY_COOKIE, String.valueOf(Gamepads.sensitivity()));
        }
    }

    /** -Dnfm.msaa, else off in hidden test runs (their pictures are compared pixel for pixel), else the saved choice. */
    private void loadMultisample() {
        String property = System.getProperty("nfm.msaa");
        int samples = 1;
        if (property != null) {
            samples = parseMultisample(property);
            if (samples == 0) {
                HLogger.warn("Ignoring invalid nfm.msaa value: " + property);
                samples = 1;
            }
        } else {
            int saved = readcookie(MSAA_COOKIE);
            samples = saved == 2 || saved == 4 || saved == 8 || saved == 16 ? saved : 1;
        }
        multisample = samples;
        multisampleChanged = false;
    }

    /** -Dnfm.ssaa, else off in hidden test runs (their pictures are compared pixel for pixel), else the saved choice. */
    private void loadSupersample() {
        String property = System.getProperty("nfm.ssaa");
        int factor = 1;
        if (property != null) {
            factor = parseSupersample(property);
            if (factor == 0) {
                HLogger.warn("Ignoring invalid nfm.ssaa value: " + property);
                factor = 1;
            }
        } else {
            int saved = readcookie(SUPERSAMPLE_COOKIE);
            if (saved == 2 || saved == 4 || saved == 8) {
                factor = saved;
            } else if (saved < 0 && readcookie(OLD_SUPERSAMPLE_COOKIE) == 2) {
                factor = 4; // "on" before the levels: twice the width and height
            }
        }
        supersample = factor;
        supersampleChanged = false;
    }

    private void saveSupersampleIfChanged() {
        if (supersampleChanged) {
            supersampleChanged = false;
            savecookie(SUPERSAMPLE_COOKIE, String.valueOf(supersample));
        }
    }

    private void saveMultisampleIfChanged() {
        if (multisampleChanged) {
            multisampleChanged = false;
            savecookie(MSAA_COOKIE, String.valueOf(multisample));
        }
    }

    public static String describeRenderer() {
        if (!gpuRenderer) {
            return "software";
        }
        return gpuUnavailable ? "gpu (not available here, drawing in software)" : "gpu";
    }

    /**
     * -Dnfm.renderer=gpu|software, else software in hidden test runs, else the
     * saved choice, else the graphics card.
     */
    private void loadRenderer() {
        String property = System.getProperty("nfm.renderer");
        if (property != null) {
            gpuRenderer = !property.trim().equalsIgnoreCase("software");
        } else if (pinned()) {
            gpuRenderer = false;
        } else {
            gpuRenderer = readcookie(RENDERER_COOKIE) != 0;
        }
        gpuRendererChanged = false;
    }

    private void saveRendererIfChanged() {
        if (gpuRendererChanged) {
            gpuRendererChanged = false;
            savecookie(RENDERER_COOKIE, gpuRenderer ? "1" : "0");
        }
    }

    /**
     * Minimum time between two presented frames for the current limit, or 0 for
     * no limit. "Match display" follows the refresh rate of the monitor the
     * window is on and notices when it is moved to another one.
     */
    private long frameIntervalNanos(long now) {
        int limit = fpsLimit;
        double rate = limit;
        if (limit == FPS_MATCH_DISPLAY || limit == FPS_VRR) {
            if (displayRefreshHz == 0 || now - displayRefreshCheckedAt > 1_000_000_000L) {
                displayRefreshHz = queryRefreshRate();
                displayRefreshCheckedAt = now;
            }
            int hz = displayRefreshHz;
            rate = limit == FPS_VRR && hz > 0 ? vrrRate(hz) : hz;
        }
        int cap = batteryCap(now);
        boolean capped = cap > 0 && (rate <= 0 || rate > cap);
        batteryHolds = capped;
        if (capped) {
            rate = cap;
        }
        long interval = rate <= 0 ? 0L : (long) (1_000_000_000L / rate);
        frameBudgetNanos = interval;
        return interval;
    }

    /**
     * The battery frame cap while the machine runs on battery, 0 otherwise or
     * when it is off. Windows is asked every few seconds, so pulling the plug
     * takes effect within them. Hidden test runs measure the game as it is, so
     * they are never capped.
     */
    private static int batteryCap(long now) {
        int cap = batteryFps;
        if (cap <= 0 || HIDDEN_RUN) {
            return 0;
        }
        if (powerCheckedAt == 0L || now - powerCheckedAt > 3_000_000_000L) {
            powerCheckedAt = now;
            boolean battery = WindowsScheduling.onBattery();
            if (battery != onBattery) {
                HLogger.info(battery ? "On battery: frames held to " + cap + " a second" : "Plugged in: frame limit as set");
            }
            onBattery = battery;
        }
        return onBattery ? cap : 0;
    }

    /**
     * Sets the frame cap on battery (FPS_MIN to FPS_MAX, or 0 for none), saved
     * with the rest of the settings on the next tick.
     *
     * @return false if the value is out of range
     */
    public static boolean setBatteryFps(int cap) {
        if (cap != 0 && (cap < FPS_MIN || cap > FPS_MAX)) {
            return false;
        }
        batteryFps = cap;
        batteryFpsChanged = true;
        powerCheckedAt = 0L; // look again now
        return true;
    }

    /** The battery cap in words, and whether it holds now. */
    public static String describeBatteryFps() {
        int cap = batteryFps;
        if (cap <= 0) {
            return "off";
        }
        return cap + " fps" + (onBattery && !HIDDEN_RUN ? " (on battery now)" : " (plugged in now)");
    }

    /** -Dnfm.batteryfps, else the saved choice, else 60. */
    /* VSync: as the frame rate asks (Match display and Variable refresh wait for it), always, or never */
    public static final int VSYNC_AUTO = 0;
    public static final int VSYNC_ON = 1;
    public static final int VSYNC_OFF = 2;
    private static final String VSYNC_COOKIE = "vsyncmode";
    private static volatile int vsyncMode = VSYNC_AUTO;
    private static volatile boolean vsyncModeChanged;

    public static int getVsync() {
        return vsyncMode;
    }

    /** Sets VSync (VSYNC_AUTO, VSYNC_ON or VSYNC_OFF) and saves it. */
    public static void setVsync(int mode) {
        vsyncMode = mode == VSYNC_ON || mode == VSYNC_OFF ? mode : VSYNC_AUTO;
        vsyncModeChanged = true;
    }

    /**
     * Whether frames wait for the display's refresh: on Auto, with Match
     * display and Variable refresh, whose frames are paced to it; never with
     * a cap or unlimited, where a frame goes out the moment it is ready (and
     * the picture may tear) for the least lag.
     */
    static boolean vsyncInUse() {
        int mode = vsyncMode;
        return mode == VSYNC_ON || mode == VSYNC_AUTO && (fpsLimit == FPS_MATCH_DISPLAY || fpsLimit == FPS_VRR);
    }

    public static String describeVsync() {
        if (!isGpuRenderer()) {
            return "the software renderer cannot wait for the display";
        }
        boolean on = vsyncInUse();
        return switch (vsyncMode) {
            case VSYNC_ON -> "on: frames wait for the display, no tearing";
            case VSYNC_OFF -> "off: frames go out at once, the picture may tear";
            default -> (on ? "on" : "off") + ", as the frame rate (" + describeFpsLimit() + ") asks";
        };
    }

    /** "auto", "on" or "off", else null. */
    static Integer parseVsync(String text) {
        return switch (text.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "auto" -> VSYNC_AUTO;
            case "on", "true" -> VSYNC_ON;
            case "off", "false" -> VSYNC_OFF;
            default -> null;
        };
    }

    /** -Dnfm.vsync=auto|on|off, else Auto in hidden test runs, else the saved choice, else Auto. */
    private void loadVsync() {
        Integer property = System.getProperty("nfm.vsync") == null ? null : parseVsync(System.getProperty("nfm.vsync"));
        if (property != null) {
            vsyncMode = property;
        } else {
            int saved = readcookie(VSYNC_COOKIE);
            vsyncMode = saved == VSYNC_ON || saved == VSYNC_OFF ? saved : VSYNC_AUTO;
        }
        vsyncModeChanged = false;
    }

    private void saveVsyncIfChanged() {
        if (vsyncModeChanged) {
            vsyncModeChanged = false;
            savecookie(VSYNC_COOKIE, String.valueOf(vsyncMode));
        }
    }

    private void loadBatteryFps() {
        String property = System.getProperty("nfm.batteryfps");
        int cap = 60;
        if (property != null) {
            Integer parsed = parseFpsLimit(property);
            cap = parsed == null ? -1 : parsed == FPS_UNLIMITED ? 0 : parsed;
            if (cap != 0 && (cap < FPS_MIN || cap > FPS_MAX)) {
                HLogger.warn("Ignoring invalid nfm.batteryfps value: " + property);
                cap = 60;
            }
        } else {
            int saved = readcookie(BATTERY_FPS_COOKIE);
            if (saved == 0 || saved >= FPS_MIN && saved <= FPS_MAX) {
                cap = saved;
            }
        }
        batteryFps = cap;
        batteryFpsChanged = false;
    }

    private void saveBatteryFpsIfChanged() {
        if (batteryFpsChanged) {
            batteryFpsChanged = false;
            savecookie(BATTERY_FPS_COOKIE, String.valueOf(batteryFps));
        }
    }

    private int queryRefreshRate() {
        try {
            GraphicsConfiguration configuration = getGraphicsConfiguration();
            GraphicsDevice device = configuration != null ? configuration.getDevice()
                    : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            int hz = device.getDisplayMode().getRefreshRate();
            return hz == DisplayMode.REFRESH_RATE_UNKNOWN ? -1 : hz;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    /**
     * Sets the frame rate limit: {@link #FPS_MATCH_DISPLAY}, {@link #FPS_UNLIMITED}
     * or a cap between {@link #FPS_MIN} and {@link #FPS_MAX}. The game saves it
     * with the rest of its settings on the next tick.
     *
     * @return false if the value is out of range
     */
    /** The frame rate that keeps a variable-refresh monitor inside its range at this refresh rate. */
    static double vrrRate(int hz) {
        return hz - hz * (double) hz / 3600.0;
    }

    public static boolean setFpsLimit(int limit) {
        if (limit != FPS_MATCH_DISPLAY && limit != FPS_VRR && limit != FPS_UNLIMITED
                && (limit < FPS_MIN || limit > FPS_MAX)) {
            return false;
        }
        fpsLimit = limit;
        fpsLimitChanged = true;
        return true;
    }

    public static String describeFpsLimit() {
        int limit = fpsLimit;
        if (limit == FPS_MATCH_DISPLAY) {
            return "match display";
        }
        if (limit == FPS_VRR) {
            return "variable refresh (just under the display's refresh rate)";
        }
        return limit == FPS_UNLIMITED ? "unlimited" : limit + " fps";
    }

    /**
     * The limit comes from -Dnfm.fps (madness64.ini) when present, otherwise
     * from the saved setting, otherwise it matches the display.
     */
    private void loadFpsLimit() {
        String property = System.getProperty("nfm.fps");
        if (property != null) {
            Integer parsed = parseFpsLimit(property);
            if (parsed != null && setFpsLimit(parsed)) {
                fpsLimitChanged = false;
                return;
            }
            HLogger.warn("Ignoring invalid nfm.fps value: " + property);
        }
        int saved = readcookie(FPS_COOKIE);
        int limit = saved == FPS_COOKIE_MATCH_DISPLAY ? FPS_MATCH_DISPLAY : saved == FPS_COOKIE_VRR ? FPS_VRR : saved;
        if (saved < 0 || !setFpsLimit(limit)) {
            fpsLimit = FPS_MATCH_DISPLAY;
        }
        fpsLimitChanged = false;
    }

    /**
     * Parses "auto"/"display", "unlimited"/"off"/"0" or a number.
     *
     * @return the limit, or null if the text is not one of those
     */
    public static Integer parseFpsLimit(String text) {
        String value = text.trim().toLowerCase();
        switch (value) {
            case "auto":
            case "display":
                return FPS_MATCH_DISPLAY;
            case "vrr":
            case "gsync":
            case "freesync":
                return FPS_VRR;
            case "unlimited":
            case "uncapped":
            case "off":
                return FPS_UNLIMITED;
            default:
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException ex) {
                    return null;
                }
        }
    }

    /** Turns run-ahead on or off, and saves the choice. */
    public static void setRunAhead(boolean on) {
        runAhead = on;
        runAheadChanged = true;
    }

    public static boolean isRunAhead() {
        return runAhead;
    }

    private static final String SMOOTH_EFFECTS_COOKIE = "smoothfx";
    /**
     * Smooth effects (on unless turned off): dust and flying debris move on
     * every frame drawn, as the cars do, instead of once a game tick. Only
     * where they are drawn changes; the race itself never sees it.
     */
    private static volatile boolean smoothEffects = true;
    private static volatile boolean smoothEffectsChanged;

    /** Turns smooth effects on or off, and saves the choice. */
    public static void setSmoothEffects(boolean on) {
        smoothEffects = on;
        smoothEffectsChanged = true;
    }

    public static boolean isSmoothEffects() {
        return smoothEffects;
    }

    /** -Dnfm.smootheffects=true|false, else off in hidden test runs (as the original drew), else the saved choice, else on. */
    private void loadSmoothEffects() {
        String property = System.getProperty("nfm.smootheffects");
        if (property != null) {
            smoothEffects = !property.trim().equalsIgnoreCase("false") && !property.trim().equalsIgnoreCase("off");
        } else if (pinned()) {
            smoothEffects = false;
        } else {
            smoothEffects = readcookie(SMOOTH_EFFECTS_COOKIE) != 0;
        }
        smoothEffectsChanged = false;
    }

    private static final String CAMERA_FOV_COOKIE = "camfov";
    private static final String CAMERA_DISTANCE_COOKIE = "camdist";
    private static final String CAMERA_HEIGHT_COOKIE = "camheight";
    private static final String CAMERA_SMOOTHING_COOKIE = "camsmooth";
    private static volatile boolean chaseCameraChanged;

    /**
     * The chase camera (ChaseCamera): -Dnfm.camera.fov, .distance, .height (%)
     * and .smoothing (off, light, medium, heavy) for one run, else the game's
     * own in hidden test runs (their frames are compared pixel for pixel),
     * else as saved.
     */
    private void loadChaseCamera() {
        boolean saved = !pinned();
        int fov = saved ? readcookie(CAMERA_FOV_COOKIE) : -1;
        int distance = saved ? readcookie(CAMERA_DISTANCE_COOKIE) : -1;
        int height = saved ? readcookie(CAMERA_HEIGHT_COOKIE) : -1;
        int smooth = saved ? readcookie(CAMERA_SMOOTHING_COOKIE) : -1;
        ChaseCamera.setFov(Integer.getInteger("nfm.camera.fov", fov > 0 ? fov : 100));
        ChaseCamera.setDistance(Integer.getInteger("nfm.camera.distance", distance > 0 ? distance : 100));
        ChaseCamera.setHeight(Integer.getInteger("nfm.camera.height", height > 0 ? height : 100));
        String smoothing = System.getProperty("nfm.camera.smoothing");
        ChaseCamera.setSmoothing(smoothing != null ? Math.max(0, ChaseCamera.smoothingNamed(smoothing))
                : Math.max(0, smooth));
        chaseCameraChanged = false;
    }

    private void saveChaseCameraIfChanged() {
        if (chaseCameraChanged) {
            chaseCameraChanged = false;
            savecookie(CAMERA_FOV_COOKIE, String.valueOf(ChaseCamera.fov()));
            savecookie(CAMERA_DISTANCE_COOKIE, String.valueOf(ChaseCamera.distance()));
            savecookie(CAMERA_HEIGHT_COOKIE, String.valueOf(ChaseCamera.height()));
            savecookie(CAMERA_SMOOTHING_COOKIE, String.valueOf(ChaseCamera.smoothing()));
        }
    }

    /** The chase view's field of view, % of the game's own; saved. */
    public static void setCameraFov(int percent) {
        ChaseCamera.setFov(percent);
        chaseCameraChanged = true;
    }

    /** How far behind the car the chase view follows, % of the game's own; saved. */
    public static void setCameraDistance(int percent) {
        ChaseCamera.setDistance(percent);
        chaseCameraChanged = true;
    }

    /** How high above the car the chase view follows, % of the game's own; saved. */
    public static void setCameraHeight(int percent) {
        ChaseCamera.setHeight(percent);
        chaseCameraChanged = true;
    }

    /** How smoothly the chase view follows: ChaseCamera.SMOOTHING_OFF to SMOOTHING_HEAVY; saved. */
    public static void setCameraSmoothing(int value) {
        ChaseCamera.setSmoothing(value);
        chaseCameraChanged = true;
    }

    private void saveSmoothEffectsIfChanged() {
        if (smoothEffectsChanged) {
            smoothEffectsChanged = false;
            savecookie(SMOOTH_EFFECTS_COOKIE, smoothEffects ? "1" : "0");
        }
    }

    private static final String PERF_OVERLAY_COOKIE = "perfhud";

    /**
     * -Dnfm.overlay=off|on|all (on: the default readouts, top left; all:
     * every readout), else the saved choice, else off.
     */
    private void loadPerfOverlay() {
        String property = System.getProperty("nfm.overlay");
        if (property != null) {
            String p = property.trim().toLowerCase(java.util.Locale.ROOT);
            PerfOverlay.setCorner(p.equals("off") || p.equals("false") ? PerfOverlay.OFF : PerfOverlay.TOP_LEFT);
            PerfOverlay.setReadouts(p.equals("all") ? PerfOverlay.ALL : PerfOverlay.DEFAULT_READOUTS);
            PerfOverlay.takeChanged(); // a test's choice is not saved
        } else {
            PerfOverlay.restore(readcookie(PERF_OVERLAY_COOKIE));
        }
    }

    private static final String FULLSCREEN_COOKIE = "fullscreen";

    /** Fullscreen as last chosen (not in hidden runs; the live test's stays off screen, the monitor's size). */
    private void loadFullscreen() {
        if (readcookie(FULLSCREEN_COOKIE) == 1) {
            RunApp.setFullscreen(true);
        }
        RunApp.takeFullscreenChanged();
    }

    private void saveFullscreenIfChanged() {
        if (RunApp.takeFullscreenChanged()) {
            savecookie(FULLSCREEN_COOKIE, RunApp.isFullscreen() ? "1" : "0");
        }
    }

    /* the resolution chosen for fullscreen, in the monitor's pixels; 0 for the monitor's own */
    private static final String FULLSCREEN_WIDTH_COOKIE = "fullresw";
    private static final String FULLSCREEN_HEIGHT_COOKIE = "fullresh";

    /** The fullscreen resolution as last chosen (not in hidden runs). */
    private void loadFullscreenResolution() {
        int w = readcookie(FULLSCREEN_WIDTH_COOKIE);
        int h = readcookie(FULLSCREEN_HEIGHT_COOKIE);
        if (w > 0 && h > 0) {
            RunApp.setFullscreenResolution(w, h);
        }
        RunApp.takeFullscreenResolutionChanged();
    }

    private void saveFullscreenResolutionIfChanged() {
        if (RunApp.takeFullscreenResolutionChanged()) {
            Dimension size = RunApp.fullscreenResolution();
            savecookie(FULLSCREEN_WIDTH_COOKIE, String.valueOf(size == null ? 0 : size.width));
            savecookie(FULLSCREEN_HEIGHT_COOKIE, String.valueOf(size == null ? 0 : size.height));
        }
    }

    /* the window's inside as the player left it, in the monitor's pixels */
    private static final String WINDOW_WIDTH_COOKIE = "winwidth";
    private static final String WINDOW_HEIGHT_COOKIE = "winheight";

    /** The window's size as last left, in the monitor's pixels; null if none was saved (or in hidden runs). */
    static Dimension savedWindowSize() {
        int w = readcookie(WINDOW_WIDTH_COOKIE);
        int h = readcookie(WINDOW_HEIGHT_COOKIE);
        return w >= GameFacts.screenWidth / 2 && h >= GameFacts.screenHeight / 2 ? new Dimension(w, h) : null;
    }

    private void saveWindowSizeIfChanged() {
        if (RunApp.takeWindowSizeChanged() && !RunApp.isFullscreen()) {
            Dimension size = RunApp.windowPixels();
            savecookie(WINDOW_WIDTH_COOKIE, String.valueOf(size.width));
            savecookie(WINDOW_HEIGHT_COOKIE, String.valueOf(size.height));
        }
    }

    /** The frame rate limit: FPS_MATCH_DISPLAY, FPS_VRR, FPS_UNLIMITED or a cap. */
    public static int getFpsLimit() {
        return fpsLimit;
    }

    /** The frame cap on battery, 0 for none. */
    public static int getBatteryFps() {
        return batteryFps;
    }

    /** -Dnfm.runahead=true|false, else the saved choice, else on. */
    private void loadRunAhead() {
        String property = System.getProperty("nfm.runahead");
        if (property != null) {
            runAhead = !property.trim().equalsIgnoreCase("false");
        } else {
            runAhead = readcookie(RUN_AHEAD_COOKIE) != 0;
        }
        runAheadChanged = false;
    }

    private void saveRunAheadIfChanged() {
        if (runAheadChanged) {
            runAheadChanged = false;
            savecookie(RUN_AHEAD_COOKIE, runAhead ? "1" : "0");
        }
    }

    private void saveFpsLimitIfChanged() {
        if (fpsLimitChanged) {
            fpsLimitChanged = false;
            int limit = fpsLimit;
            savecookie(FPS_COOKIE, "" + (limit == FPS_MATCH_DISPLAY ? FPS_COOKIE_MATCH_DISPLAY
                    : limit == FPS_VRR ? FPS_COOKIE_VRR : limit));
        }
    }

    /**
     * Copies the current back buffer into an independent image.
     */
    private BufferedImage captureFrame() {
        BufferedImage image = new BufferedImage(GameFacts.screenWidth, GameFacts.screenHeight,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.drawImage(offImage, 0, 0, null);
        g.dispose();
        return image;
    }

    /**
     * Asks the render pass for a complete frame and writes it to disk.
     * <p>
     * Copying the back buffer straight from the test thread can catch the game
     * mid-draw, which produces torn screenshots. The request is fulfilled at the
     * end of a presentation pass instead.
     */
    /** The window's inside as {@link #paint} fills it: the picture scaled, and the borders. */
    private BufferedImage captureWindow() {
        BufferedImage image = new BufferedImage(Math.max(1, getWidth()), Math.max(1, getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        paintPicture(g);
        g.dispose();
        return image;
    }

    /** -Dnfm.autotest.shots=false: a test run takes no screenshots, so every frame is the game's own. */
    /** The car the smoke test drives (its number in the car list), or -1 for the first: {@code -Dnfm.autotest.car}. */
    private static final int TEST_CAR = Integer.getInteger("nfm.autotest.car", -1);
    /**
     * {@code -Dnfm.autotest.weatherpick=down,right,padup,clickdown} (a test
     * run): on the stage select, before it is left, these presses, each held
     * for a few ticks and let go: {@code up}, {@code down}, {@code left} and
     * {@code right} on the keyboard's arrows, {@code clickup} and
     * {@code clickdown} on the weather's arrows with the mouse, and
     * {@code padup} to {@code padright} on the test pad's d-pad (with
     * {@code -Dnfm.gamepad=on -Dnfm.gamepad.test=true}). Every stage is
     * there to pick. After each, a screenshot
     * ({@code NN-stageselect-weather-K.png}) and the stage and weather it left
     * in the log; at the end {@code weather pick: ok}, or {@code FAILED} with
     * each press that did not step the weather (up and down) or the stage
     * (left and right) alone. The race is then run in the weather picked.
     */
    private static final String[] WEATHER_PICKS = System.getProperty("nfm.autotest.weatherpick", "").isBlank() ? null
            : System.getProperty("nfm.autotest.weatherpick").trim().toLowerCase(java.util.Locale.ROOT).split("[, ]+");
    /** The weather pick test: the stage and weather before the last press, the presses that went wrong, the arrow held. */
    private int pickStage;
    private int pickWeather;
    private boolean pickNight;
    private final StringBuilder pickFaults = new StringBuilder();
    private int pickHeld;

    /** Presses the weather pick test's {@code pick} ({@link #WEATHER_PICKS}), held until {@link #letGoOfPick}. */
    private void pressPick(String pick) {
        String direction = pick.replaceFirst("^(click|pad)", "");
        int arrow = switch (direction) {
            case "up" -> java.awt.event.KeyEvent.VK_UP;
            case "down" -> java.awt.event.KeyEvent.VK_DOWN;
            case "left" -> java.awt.event.KeyEvent.VK_LEFT;
            case "right" -> java.awt.event.KeyEvent.VK_RIGHT;
            case "time" -> java.awt.event.KeyEvent.VK_K;
            default -> 0;
        };
        boolean click = pick.startsWith("click");
        if (arrow == 0 || click && arrow != java.awt.event.KeyEvent.VK_UP && arrow != java.awt.event.KeyEvent.VK_DOWN
                && arrow != java.awt.event.KeyEvent.VK_K) {
            pickFaults.append("; ").append(pick).append(" is not a press");
        } else if (click) {
            // the arrow or the Time box clicked where it was last drawn, as the mouse does
            java.awt.Point at = arrow == java.awt.event.KeyEvent.VK_K ? ui.timeBoxAt()
                    : ui.weatherArrowAt(arrow == java.awt.event.KeyEvent.VK_UP);
            if (mouses == 0) {
                xm = at.x;
                ym = at.y;
                mouses = 1;
            }
        } else if (pick.startsWith("pad")) {
            if (!Gamepads.holdTestDpad(direction)) {
                pickFaults.append("; ").append(pick).append(": no test pad (-Dnfm.gamepad=on -Dnfm.gamepad.test=true)");
            }
        } else {
            // as the keyboard presses it (GameInput.keyPressed): 1004 to 1007 are the arrows as the game numbers them
            int legacy = switch (arrow) {
                case java.awt.event.KeyEvent.VK_UP -> 1004;
                case java.awt.event.KeyEvent.VK_DOWN -> 1005;
                case java.awt.event.KeyEvent.VK_LEFT -> 1006;
                case java.awt.event.KeyEvent.VK_K -> 'k';
                default -> 1007;
            };
            pressKeyboard(arrow, SplitKeys.id(arrow, java.awt.event.KeyEvent.KEY_LOCATION_STANDARD), legacy, false, 0L);
            pickHeld = arrow;
        }
        System.out.println("[autotest] stage select: " + pick);
    }

    /** Lets go of the weather pick test's arrow key or the test pad's d-pad. */
    private void letGoOfPick() {
        if (pickHeld != 0) {
            releaseKeyboard(SplitKeys.id(pickHeld, java.awt.event.KeyEvent.KEY_LOCATION_STANDARD), 0L);
            pickHeld = 0;
        }
        Gamepads.holdTestDpad(null);
    }

    /**
     * Whether {@code pick} stepped the weather (up and down) or the stage
     * (left and right) alone, leaving {@code stage} and {@code weather}; a
     * fault for {@code weather pick: FAILED} if not.
     */
    private void checkPick(String pick, int stage, int weather, boolean night) {
        int wantStage = pickStage;
        int wantWeather = pickWeather;
        boolean wantNight = pickNight;
        switch (pick.replaceFirst("^(click|pad)", "")) {
            case "time" -> wantNight = !pickNight;
            case "up" -> wantWeather = Math.floorMod(pickWeather - 1, GameUi.WEATHERS);
            case "down" -> wantWeather = Math.floorMod(pickWeather + 1, GameUi.WEATHERS);
            case "left" -> wantStage = Math.max(1, pickStage - 1);
            case "right" -> wantStage = Math.min(GameFacts.numberOfStages, pickStage + 1);
            default -> {
                return; // not a press, a fault already
            }
        }
        String now = "stage " + stage + ", weather " + GameUi.weatherName(weather) + ", " + (night ? "night" : "day");
        System.out.println("[autotest] after " + pick + ": " + now);
        if (stage != wantStage || weather != wantWeather || night != wantNight) {
            pickFaults.append("; ").append(pick).append(" left ").append(now).append(", not stage ").append(wantStage)
                    .append(", weather ").append(GameUi.weatherName(wantWeather)).append(", ")
                    .append(wantNight ? "night" : "day");
        }
    }
    private static final boolean SHOTS = !"false".equalsIgnoreCase(System.getProperty("nfm.autotest.shots"));
    /**
     * {@code -Dnfm.autotest.whip=<race tick>}: a test run's player holds the
     * throttle from the start of each race, and from that tick the
     * handbrake, the brake and left for a second and a half (28 ticks); how
     * far the car turned is logged, tick by tick. The keys are pressed as a
     * recording's or the autopilot's are, so a recorded race has them. For
     * looking at the tailwhip.
     */
    private static final int TEST_WHIP = Integer.getInteger("nfm.autotest.whip", 0);
    private static final int WHIP_TICKS = 28;
    private int whipStep;
    private int whipTick;
    private int whipFrom;
    private float whipSpeed;
    private final StringBuilder whipTurns = new StringBuilder();

    /** The whip test's keys for the race tick about to be latched. Game thread. */
    private void whipScript(GameUi gameUi) {
        if (raceTicks < whipTick) {
            whipStep = 0; // a new race
        }
        whipTick = raceTicks;
        if (gameUi.starcnt > 0 || whipStep == 3) {
            return;
        }
        if (whipStep == 0) {
            pressKey(1004, false, 0L);
            whipStep = 1;
        }
        if (whipStep == 1 && raceTicks >= TEST_WHIP) {
            releaseKey(1004, 0L);
            pressKey(32, false, 0L);
            pressKey(1005, false, 0L);
            pressKey(1006, false, 0L);
            whipFrom = sceneObjects[0].xz;
            whipSpeed = racers[0].speed;
            whipTurns.setLength(0);
            whipStep = 2;
        } else if (whipStep == 2) {
            whipTurns.append(' ').append(sceneObjects[0].xz - whipFrom);
            if (raceTicks >= TEST_WHIP + WHIP_TICKS) {
                releaseKey(32, 0L);
                releaseKey(1005, 0L);
                releaseKey(1006, 0L);
                System.out.println("[autotest] whip: from speed " + (int) whipSpeed + ", handbrake, brake and left for "
                        + WHIP_TICKS + " ticks turned the car" + whipTurns);
                whipStep = 3;
            }
        }
    }
    /**
     * {@code -Dnfm.autotest.keys=<tick>:<keys>,...}: a test run's player
     * holds these keys from each tick after the race's start on (U the throttle, D the brake, L
     * and R, H the handbrake, N the use-powerup key, G gives the car nitrous to
     * use and X dynamite (with Powerups on), C blows up a stick on the ground
     * 1200 ahead of it; none lets go), for example
     * {@code 0:U,80:UL,100:U,130:UR}. The keys are pressed as a recording's
     * or the autopilot's are. {@code -Dnfm.autotest.telemetry=<file>}, with
     * it or with the autopilot, writes every race tick's car 0 there: its
     * keys, where it is, where it points, where it goes and how fast. For
     * looking at the handling.
     */
    private static final String TEST_KEYS = System.getProperty("nfm.autotest.keys");
    private static final String TEST_TELEMETRY = System.getProperty("nfm.autotest.telemetry");
    private static final int[] SCRIPT_KEY = {1004, 1005, 1006, 1007, 32, 99, 0, -1, -2};
    /**
     * Up, down, left, right, handbrake, N the use-powerup key, G: given nitrous, X: given dynamite, C: a
     * dynamite stick blown up 1200 ahead of the car (no key: see keyScript).
     */
    private static final String SCRIPT_LETTER = "UDLRHNGXC";
    private int[] scriptTick;
    private int[] scriptHeld;
    private int scriptNow;
    private int scriptLast = -1;
    private int scriptStart = -1;
    private java.io.PrintWriter telemetry;
    private int telemetryTick;

    /** The key script's keys for the race tick about to be latched, and the tick before's telemetry. Game thread. */
    private void keyScript(GameUi gameUi) {
        if (scriptTick == null) {
            String[] parts = TEST_KEYS == null || TEST_KEYS.isBlank() ? new String[0] : TEST_KEYS.split(",");
            scriptTick = new int[parts.length];
            scriptHeld = new int[parts.length];
            for (int i = 0; i < parts.length; i++) {
                int colon = parts[i].indexOf(':');
                scriptTick[i] = Integer.parseInt(parts[i].substring(0, colon).trim());
                for (char letter : parts[i].substring(colon + 1).toUpperCase(java.util.Locale.ROOT).toCharArray()) {
                    int key = SCRIPT_LETTER.indexOf(letter);
                    if (key >= 0) {
                        scriptHeld[i] |= 1 << key;
                    }
                }
            }
        }
        if (raceTicks < scriptLast) {
            scriptStart = -1; // a new race: its keys start again
        }
        scriptLast = raceTicks;
        if (gameUi.starcnt > 0) {
            return;
        }
        if (scriptStart < 0) {
            scriptStart = raceTicks;
        }
        int tick = raceTicks - scriptStart;
        int held = 0;
        for (int i = 0; i < scriptTick.length && scriptTick[i] <= tick; i++) {
            held = scriptHeld[i];
        }
        for (int key = 0; key < SCRIPT_KEY.length; key++) {
            int bit = 1 << key;
            if (SCRIPT_KEY[key] <= 0) {
                if ((held & bit) != 0 && (scriptNow & bit) == 0) {
                    if (SCRIPT_KEY[key] == 0) {
                        nfm.lit.features.powerups.PowerupsFeature.FEATURE.giveNitrousForTest(0);
                    } else if (SCRIPT_KEY[key] == -1) {
                        nfm.lit.features.powerups.PowerupsFeature.FEATURE.giveDynamiteForTest(0);
                    } else {
                        nfm.lit.features.powerups.PowerupsFeature.FEATURE.blastAheadForTest(0, 1200F);
                    }
                }
            } else if ((held & bit) != 0 && (scriptNow & bit) == 0) {
                pressKey(SCRIPT_KEY[key], false, 0L);
            } else if ((held & bit) == 0 && (scriptNow & bit) != 0) {
                releaseKey(SCRIPT_KEY[key], 0L);
            }
        }
        scriptNow = held;
    }

    /** One line of telemetry for the race tick about to be played: car 0 as the last tick left it. Game thread. */
    private void telemetry(GameUi gameUi) {
        if (gameUi.starcnt > 0) {
            telemetryTick = 0;
            return;
        }
        try {
            if (telemetry == null) {
                telemetry = new java.io.PrintWriter(new java.io.FileWriter(TEST_TELEMETRY), true);
                telemetry.println("tick keys x y z heading speed vx vz going skid ground capsized steer touch car stage wasted camera");
            }
            Madness m = racers[0];
            ContO car = sceneObjects[0];
            Control c = u[0];
            int held = (c.up ? 1 : 0) | (c.down ? 2 : 0) | (c.left ? 4 : 0) | (c.right ? 8 : 0) | (c.handb ? 16 : 0);
            float vx = (m.scx[0] + m.scx[1] + m.scx[2] + m.scx[3]) / 4F;
            float vz = (m.scz[0] + m.scz[1] + m.scz[2] + m.scz[3]) / 4F;
            held |= c.power ? 32 : 0;
            telemetry.println(telemetryTick++ + " " + held + " " + car.x + " " + car.y + " " + car.z + " " + car.xz + " "
                    + m.speed + " " + vx + " " + vz + " " + m.mxz + " " + m.skid + " " + (m.mtouch ? 1 : 0) + " "
                    + (m.capsized ? 1 : 0) + " " + car.wxz + " " + (m.wtouch ? 1 : 0) + " " + m.cn + " "
                    + raceCheckpoints.stage + " " + (m.dest ? 1 : 0) + " " + m.cxz);
        } catch (java.io.IOException e) {
            System.out.println("[autotest] telemetry: " + e);
        }
    }

    /**
     * How often the live test takes a race screenshot: rarely, as writing one
     * takes a processor core from the frames it measures (split screen's
     * countdown went uneven with one every 2 s).
     */
    private static final long LIVE_SHOT_MILLIS = 10_000L;

    private void saveFrame(File directory, String name) {
        if (!SHOTS) {
            return;
        }
        capturedFrame = null;
        capturedWindow = null;
        capturedGpu = null;
        capturedGpuScene = null;
        capturedGlow = null;
        captureRequested = true;
        long deadline = System.currentTimeMillis() + 2_000L;
        while (captureRequested && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(10L);
            } catch (InterruptedException ex) {
                return;
            }
        }
        BufferedImage image = capturedFrame;
        if (image == null) {
            System.out.println("[autotest] no frame for " + name);
            return;
        }
        try {
            ImageIO.write(image, "png", new File(directory, name));
            BufferedImage window = capturedWindow;
            if (window != null) {
                // the picture as the window shows it, when the window is not 1280x720
                ImageIO.write(window, "png", new File(directory, name.replace(".png", "-window.png")));
            }
            BufferedImage gpuScene = capturedGpuScene;
            if (gpuScene != null) {
                // the scene as the graphics card drew it (1280x720 unless the window is larger), to compare with the picture
                ImageIO.write(gpuScene, "png", new File(directory, name.replace(".png", "-gpuscene.png")));
            }
            BufferedImage glow = capturedGlow;
            if (glow != null) {
                // in HDR, what of the scene glows (white glows most)
                ImageIO.write(glow, "png", new File(directory, name.replace(".png", "-glow.png")));
            }
            BufferedImage gpuWindow = capturedGpu;
            if (gpuWindow != null) {
                // the window read back from the graphics card, to compare with the software picture
                ImageIO.write(gpuWindow, "png", new File(directory, name.replace(".png", "-gpu.png")));
            }
        } catch (IOException ex) {
            System.out.println("[autotest] screenshot failed: " + ex);
        }
    }

    /**
     * Scripted smoke test used while developing the frame loop.
     * <p>
     * Enabled with {@code -Dnfm.autotest=<screenshot directory>}. The harness
     * drives the game through its own {@link Control} objects and writes the
     * back buffer to PNG files, so it needs no OS-level keyboard, mouse or
     * screen access and never takes focus away from the desktop.
     */
    private void startAutoTest() {
        final String path = System.getProperty("nfm.autotest");
        if (path == null) {
            return;
        }
        final File directory = new File(path);
        if (!directory.isDirectory() && !directory.mkdirs()) {
            System.out.println("[autotest] cannot create " + directory);
            return;
        }
        Thread thread = new Thread(() -> {
            if (SPLIT_TEST != null) {
                runSplitTest(directory);
            } else if (CUSTOM_TEST != null) {
                runCustomTest(directory);
            } else {
                runAutoTest(directory);
            }
        }, "nfm-autotest");
        thread.setDaemon(true);
        thread.start();
    }

    /* what the frame log's part was named for, game thread only (see followFrameLog) */
    private Phase framePhase;
    private boolean frameCountdown;
    private boolean frameWaiting;
    private boolean frameSplit;
    private String framePart = "start";

    /**
     * Keeps the frame log's part with the game, every frame: one for each
     * phase, a race's countdown apart from the race, a big custom game's
     * staggered start (the player waiting for their group) apart from both,
     * and split screen's races apart from the others. Game thread.
     */
    private void followFrameLog() {
        Phase phase = ui.fase;
        boolean countdown = phase == Phase.INGAME && ui.starcnt > 0;
        boolean waiting = phase == Phase.INGAME && !countdown
                && StaggeredStart.playerWaiting(world, GameFacts.numberOfPlayers);
        boolean split = SplitRace.active != null;
        if (phase != framePhase || countdown != frameCountdown || waiting != frameWaiting || split != frameSplit) {
            framePhase = phase;
            frameCountdown = countdown;
            frameWaiting = waiting;
            frameSplit = split;
            String name = phase == Phase.INGAME ? countdown ? "countdown" : waiting ? "staggered start" : "race"
                    : phase.name().toLowerCase(java.util.Locale.ROOT);
            framePart = split && phase == Phase.INGAME ? "split " + name : name;
        }
        if (FrameLog.follow(framePart)) {
            FrameLog.note("picture", describePicture());
        }
    }

    /** The end of a test run: the frame log and the settings it ran with, next to its screenshots. */
    private void finishAutoTest(File directory) {
        if (!FrameLog.on()) {
            return;
        }
        FrameLog.write(new File(directory, "frames.json"));
        Dimension drawn = RunApp.drawingPixels();
        String settings = String.join(System.lineSeparator(),
                "renderer: " + describeRenderer(),
                "window: " + (RunApp.isFullscreen() ? "fullscreen " : "window ") + drawn.width + "x" + drawn.height,
                "picture: " + describePicture(),
                "fps limit: " + describeFpsLimit(),
                "refresh: " + queryRefreshRate() + " Hz",
                "vsync: " + describeVsync(),
                "multisampling: " + describeMultisample(),
                "supersampling: " + describeSupersample(),
                "dynamic resolution: " + describeDynamicResolution(),
                "hdr: " + describeHdr(),
                "smooth effects: " + (smoothEffects ? "on" : "off"),
                "run-ahead: " + (runAhead ? "on" : "off"),
                "overlay: " + PerfOverlay.describe(),
                "sound: " + describeSound(),
                "sound effects: " + describeAudioEffects(),
                "mods: " + describeMods(),
                "");
        try {
            java.nio.file.Files.writeString(new File(directory, "settings.txt").toPath(), settings);
        } catch (IOException ex) {
            System.out.println("[autotest] cannot write the settings: " + ex);
        }
    }

    /** The loading screen waits for a click (or 32 seconds): a test run clicks once it has its screenshot. */
    private void clickPastLoading(Phase phase, long held) {
        if (phase == Phase.LOADING && held >= 1_000L && mouses == 0) {
            mouses = 1;
        }
    }

    /**
     * Enter, pressed the way the keyboard presses it: in a race it is read at
     * the start of the next tick, so a run-ahead tick in between cannot take
     * it (the run-ahead puts the race back, but not a consumed press).
     */
    private void pressEnter() {
        synchronized (inputLock) {
            live[0].enter = true;
            if (!latching) {
                applyLiveKeys();
            }
        }
    }

    /** Right, tapped once in a menu by a hidden test run: pressed, and let go once the menu has it. */
    private void pressRight() {
        synchronized (inputLock) {
            live[0].right = true;
            if (!latching) {
                applyLiveKeys();
            }
            live[0].right = false;
        }
    }

    /**
     * The hidden test run plays split screen instead:
     * -Dnfm.autotest.split=auto|side|stacked[,computer cars]. Main menu,
     * split screen's car select and its settings tab, the stage select, a
     * race driven by both players with screenshots (and the window resized
     * by -Dnfm.autotest.resize), the results, then Race Again.
     */
    private static final String SPLIT_TEST = System.getProperty("nfm.autotest.split");

    private void runSplitTest(File directory) {
        String[] parts = SPLIT_TEST.split(",");
        SplitRace.view = switch (parts[0].trim()) {
            case "side" -> SplitRace.VIEW_SIDE;
            case "stacked" -> SplitRace.VIEW_STACKED;
            case "saved" -> SplitRace.view; // the live test plays it as the player set it up
            default -> SplitRace.VIEW_AUTO;
        };
        if (parts.length > 1) {
            SplitRace.rivals = Integer.parseInt(parts[1].trim());
        }
        System.out.println("[autotest] split screen (" + SPLIT_TEST + ") -> " + directory.getAbsolutePath());
        long start = System.currentTimeMillis();
        Phase lastPhase = null;
        Phase pendingShot = null;
        long settledAt = start;
        long lastPress = 0L;
        long lastShot = 0L;
        long inGameMillis = 0L;
        int shots = 0;
        int step = 0;
        int races = 0;
        int resizeStep = 0;
        while (System.currentTimeMillis() - start < 200_000L + MENU_HOLD_MILLIS) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException ex) {
                return;
            }
            Phase phase = ui.fase;
            long now = System.currentTimeMillis();
            if (phase != lastPhase) {
                System.out.println("[autotest] phase " + lastPhase + " -> " + phase + " at " + java.time.LocalTime.now());
                if (phase == Phase.INGAME) {
                    races++;
                    inGameMillis = 0L;
                }
                lastPhase = phase;
                settledAt = now;
                pendingShot = phase;
            }
            if (pendingShot != null && now - settledAt >= 300L) {
                saveFrame(directory, String.format("%02d-%s.png", shots++, phase.name().toLowerCase()));
                pendingShot = null;
            }
            long held = now - settledAt;
            clickPastLoading(phase, held);
            switch (phase) {
                case MAINMENU -> {
                    if (races > 0) {
                        System.out.println("[autotest] split test done");
                        finishAutoTest(directory);
                        System.exit(0);
                    }
                    if (step == 0 && held >= 600L + MENU_HOLD_MILLIS) {
                        ui.opselect = GameUi.MENU_SPLIT;
                        pressEnter();
                        step = 1;
                        System.out.println("[autotest] split screen from the main menu");
                    }
                }
                case SPLITCARSELECT -> {
                    if (step == 1 && held >= 900L) {
                        ui.openSettings(Phase.SPLITCARSELECT, SettingsScreen.TAB_SPLIT);
                        step = 2;
                    } else if (step == 3 && held >= 800L || step == 4 && held >= 1100L) {
                        pressEnter(); // ready Player 1, then Player 2
                        step++;
                        lastPress = now;
                    } else if (step == 5 && now - lastPress >= 1000L && ui.splitScreens.someoneNotReady()) {
                        // Enter is one flag a frame reads, so two presses in one frame (the card holding it up past
                        // the second) ready only Player 1. Enter again while a player is not ready: it readies
                        // whoever is not, Player 1 first
                        pressEnter();
                        lastPress = now;
                        System.out.println("[autotest] Enter again in the split car select (a press was lost)");
                    }
                }
                case SETTINGS -> {
                    if (step == 2 && held >= 700L) {
                        ui.selectSetting("Computer cars");
                        step = 20;
                    } else if (step == 20 && held >= 1200L) {
                        saveFrame(directory, String.format("%02d-split-settings.png", shots++));
                        SettingsScreen.noteEscape();
                        pressEnter();
                        step = 3;
                    }
                }
                case STAGESELECT, PREGAME -> {
                    if (now - lastPress > 700L && held >= 500L) {
                        pressEnter();
                        lastPress = now;
                    }
                }
                case INGAME -> {
                    inGameMillis += 100L;
                    long cycle = inGameMillis % 4000L;
                    for (int p = 0; p < 2; p++) {
                        holdTestKeys(p, true, cycle > 3400L - p * 300L && cycle < 3700L - p * 300L,
                                cycle > 2200L + p * 300L && cycle < 2500L + p * 300L);
                    }
                    if (now - lastShot >= (LIVE ? LIVE_SHOT_MILLIS : 2000L)) {
                        saveFrame(directory, String.format("%02d-race%d-%05dms.png", shots++, races, inGameMillis));
                        lastShot = now;
                    }
                    resizeStep = resizeHiddenWindowAt(inGameMillis, resizeStep);
                    if (races == 1 && step < 40 && inGameMillis >= 26_000L) {
                        // pause, for the instant replay
                        for (int p = 0; p < 2; p++) {
                            holdTestKeys(p, false, false, false);
                        }
                        pressEnter();
                        step = 40;
                        break;
                    }
                    SplitRace split = SplitRace.active;
                    long length = races == 1 ? 32_000L : 12_000L;
                    if (split != null && inGameMillis >= length && !split.over) {
                        split.endNow(races == 1 ? 0 : -1);
                        System.out.println("[autotest] ending the race");
                    }
                }
                case PAUSEMENU -> {
                    if ((step == 40 || step == 42) && held >= 800L) {
                        ui.opselect = step == 40 ? 1 : 0; // Instant Replay, then Continue
                        pressEnter();
                        step++;
                    }
                }
                case INSTANTREPLAY -> {
                    if (step == 41) {
                        step = 42; // the pause menu is back after it
                    }
                    if (now - lastShot >= 1000L) {
                        saveFrame(directory, String.format("%02d-replay.png", shots++));
                        lastShot = now;
                    }
                }
                case SPLITRESULTS -> {
                    for (int p = 0; p < 2; p++) {
                        holdTestKeys(p, false, false, false);
                    }
                    if (races > 1 && step != 30 && held >= 1500L) { // the first race's pause and replay left step at 43
                        SettingsScreen.noteEscape(); // goes to Main Menu, which Enter takes
                        step = 30;
                    } else if (held >= 2500L && now - lastPress > 3000L) {
                        pressEnter(); // Race Again after the first race, Main Menu after the second
                        lastPress = now;
                    }
                }
                default -> {
                }
            }
        }
        System.out.println("[autotest] split test ran out of time in " + ui.fase);
        finishAutoTest(directory);
        System.exit(0);
    }

    /** The hidden custom test, see {@link CustomGameTest}: -Dnfm.autotest.custom=computer cars[,lineup], or saved. */
    private static final String CUSTOM_TEST = System.getProperty("nfm.autotest.custom");

    /** The custom test's watch on a staggered start, fed by the race tick (see CustomGameCheck.Launches); else null. */
    private volatile CustomGameCheck.Launches launchWatch;

    /** Runs the hidden custom test through this game's own test helpers. */
    private void runCustomTest(File directory) {
        System.out.println("[autotest] screenshots -> " + directory.getAbsolutePath());
        new CustomGameTest(CUSTOM_TEST, new CustomGameTest.Host() {
            @Override public Phase phase() { return ui.fase; }
            @Override public long menuHoldMillis() { return MENU_HOLD_MILLIS; }
            @Override public long shotEvery(long usual) { return LIVE ? LIVE_SHOT_MILLIS : usual; }
            @Override public void shot(String name) { saveFrame(directory, name); }
            @Override public void clickPastLoading(Phase phase, long held) { GameSparker.this.clickPastLoading(phase, held); }
            @Override public void pressEnter() { GameSparker.this.pressEnter(); }
            @Override public void holdKeys(boolean up, boolean left, boolean right) { holdTestKeys(0, up, left, right); }
            @Override public void chooseCustomGame() { ui.opselect = GameUi.MENU_CUSTOM; }
            @Override public void selectRow(String label) { ui.selectCustomGameRow(label); }
            @Override public void leavePage() { SettingsScreen.noteEscape(); }
            @Override public int starcnt() { return ui.starcnt; }
            @Override public boolean raceOver() { return ui.raceOver(); }
            @Override public boolean won() { return ui.winner; }
            @Override public void finishRace() { autotestHighlightRequested = true; }
            @Override public World world() { return world; }
            @Override public int[] field() { return java.util.Arrays.copyOf(ui.sc, GameFacts.numberOfPlayers); }
            @Override public int stage() { return raceCheckpoints.stage; }
            @Override public int unlocked() { return ui.unlocked; }
            @Override public void watch(CustomGameCheck.Launches launches) { launchWatch = launches; }
            @Override public void finish() { finishAutoTest(directory); }

            @Override
            public float[] gridZ() {
                float[] z = new float[GameFacts.numberOfPlayers];
                for (int car = 0; car < z.length; car++) {
                    z[car] = sceneObjects[car].z;
                }
                return z;
            }
        }).run();
    }

    /**
     * The arrows a test run holds down for player {@code player}, as the
     * keyboard holds them: the next race tick latches them (a control set
     * directly would be latched over at the start of the tick).
     */
    private void holdTestKeys(int player, boolean up, boolean left, boolean right) {
        synchronized (inputLock) {
            live[player].up = up;
            live[player].left = left;
            live[player].right = right;
            if (!latching) {
                applyLiveKeys();
            }
        }
    }

    private void runAutoTest(File directory) {
        System.out.println("[autotest] screenshots -> " + directory.getAbsolutePath());
        final long budgetMillis = 150_000L + MENU_HOLD_MILLIS;
        final long startMillis = System.currentTimeMillis();

        long lastMenuPress = 0L;
        long lastCarSwitch = 0L;
        int weatherPicks = 0;
        long lastWeatherPick = 0L;
        long inGameMillis = 0L;
        long lastShot = 0L;
        long phaseSettledAt = startMillis;
        int shots = 0;
        int replayShots = 0;
        Phase lastPhase = null;
        Phase pendingPhaseShot = null;
        boolean pauseRequested = false;
        boolean replayAttempted = false;
        boolean replaySeen = false;
        boolean resumed = false;
        ContO repairCar = null;
        long repairStartedAt = 0L;
        boolean repairChecked = false;
        boolean highlightRequested = false;
        boolean highlightSeen = false;
        int highlightShots = 0;
        /* the settings screen, from the main menu (0 to 3) and the pause menu (4 to 6) */
        int settingsStep = 0;
        int settingsDowns = 0;
        int resizeStep = 0;
        /* the live test switches fullscreen twice first, as a player does: a new window and the card started again */
        int fullscreenSwitches = LIVE ? 0 : 2;
        long lastSwitch = 0L;

        while (System.currentTimeMillis() - startMillis < budgetMillis) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException ex) {
                return;
            }

            Phase phase = ui.fase;
            long now = System.currentTimeMillis();

            if (phase != lastPhase) {
                System.out.println("[autotest] phase " + lastPhase + " -> " + phase + " at " + java.time.LocalTime.now());
                if (phase == Phase.INGAME) {
                    // night mode's proof: the stage read at night (or not), its lamps and its stars
                    System.out.println("[autotest] the race: stage " + raceCheckpoints.stage + (Medium.lightson
                            ? ", lamps lit, " + Medium.stars() + " stars" : ", lamps off, no stars")
                            + (nfm.lit.features.night.NightFeature.darkens() ? ", made night by night mode" : "")
                            + ", " + FeatureBridge.gates() + " checkpoint gates");
                }
                lastPhase = phase;
                phaseSettledAt = now;
                pendingPhaseShot = phase;
            }

            /* Let the phase draw itself before grabbing its screenshot. */
            if (pendingPhaseShot != null && phase == pendingPhaseShot && now - phaseSettledAt >= 300L) {
                saveFrame(directory, String.format("%02d-%s.png", shots++, phase.name().toLowerCase()));
                pendingPhaseShot = null;
                lastShot = now;
            }
            boolean switching = phase == Phase.MAINMENU && (fullscreenSwitches < 2 || now - lastSwitch < 2_000L);
            if (switching && fullscreenSwitches < 2 && now - phaseSettledAt >= 600L + MENU_HOLD_MILLIS
                    && now - lastSwitch >= 2_000L) {
                RunApp.toggleFullscreen();
                fullscreenSwitches++;
                lastSwitch = now;
                System.out.println("[autotest] fullscreen " + (RunApp.isFullscreen() ? "on" : "off"));
            }
            FrameLog.label(switching && lastSwitch != 0L ? "fullscreen switch" : null);
            clickPastLoading(phase, now - phaseSettledAt);

            /*
             * Look at the settings screen from the main menu, then from the
             * pause menu: open it, walk down to the sound settings, go back
             * with Escape. Nothing is changed, so nothing is saved.
             */
            if (phase == Phase.MAINMENU && settingsStep == 0 && !switching
                    && now - phaseSettledAt >= 600L + MENU_HOLD_MILLIS) {
                ui.opselect = GameUi.MENU_SETTINGS;
                pressEnter();
                settingsStep = 1;
                System.out.println("[autotest] opening the settings from the main menu");
            }
            if (phase == Phase.PAUSEMENU && settingsStep == 3 && now - phaseSettledAt >= 600L) {
                ui.opselect = 3;
                pressEnter();
                settingsStep = 4;
                System.out.println("[autotest] opening the settings from the pause menu");
            }
            if (phase == Phase.SETTINGS && (settingsStep == 1 || settingsStep == 4) && now - phaseSettledAt >= 700L) {
                // a few settings chosen in turn, each shown for a moment (the main menu's, then the pause menu's)
                String[] shown = settingsStep == 1 ? new String[] {"Supersampling", "Resolution", "Accelerate", "Video memory"}
                        : new String[] {"Sound system", "Second speaker", "HDR audio"};
                int at = settingsDowns / 4;
                if (at >= shown.length) {
                    settingsStep++;
                    settingsDowns = 0;
                } else {
                    if (settingsDowns % 4 == 0) {
                        ui.selectSetting(shown[at]);
                    } else if (settingsDowns % 4 == 3 && (!LIVE || at == 0)) {
                        // the live test shoots the first only: a screenshot takes a core from the frames it measures
                        saveFrame(directory, String.format("%02d-settings-%s.png", shots++,
                                shown[at].toLowerCase(java.util.Locale.ROOT).replace(' ', '-')));
                    }
                    settingsDowns++;
                }
            } else if (phase == Phase.SETTINGS && (settingsStep == 2 || settingsStep == 5)) {
                SettingsScreen.noteEscape();
                pressEnter();
                settingsStep++;
                System.out.println("[autotest] back from the settings");
            }
            // a test run plays as a new player (no progress read), so Play Game shows the instructions first
            boolean menu = phase == Phase.MAINMENU && settingsStep == 3 || phase == Phase.INSTRUCTIONS
                    || phase == Phase.CARSELECT || phase == Phase.STAGESELECT || phase == Phase.PREGAME;
            if (phase == Phase.CARSELECT && now - phaseSettledAt < CAR_HOLD_MILLIS) {
                menu = false;
                if (CAR_SWITCH_MILLIS > 0L && now - lastMenuPress >= CAR_SWITCH_MILLIS) {
                    ui.unlocked = Math.max(ui.unlocked, GameFacts.numberOfStages); // whichever car it ends on, Enter takes it
                    pressRight();
                    lastMenuPress = now;
                    lastCarSwitch = now;
                    System.out.println("[autotest] the next car");
                }
                if (lastCarSwitch != 0L && now - lastCarSwitch >= 200L) {
                    saveFrame(directory, String.format("%02d-carselect-dropping.png", shots++)); // halfway down
                    lastCarSwitch = 0L;
                }
            }
            if (phase == Phase.STAGESELECT && WEATHER_PICKS != null && weatherPicks <= WEATHER_PICKS.length) {
                menu = false; // the weather is picked first, a press at a time, each shown
                if (now - lastWeatherPick >= 150L) {
                    letGoOfPick(); // held for a few ticks, as a finger does, then let go
                }
                if (now - phaseSettledAt >= 600L && now - lastWeatherPick >= 600L) {
                    int stage = raceCheckpoints.stage;
                    int weather = nfm.lit.features.FeatureSettings.get("weather");
                    boolean night = GameUi.nightPicked();
                    if (weatherPicks == 0) {
                        System.out.println("[autotest] stage select opened: stage " + stage + ", weather "
                                + GameUi.weatherName(weather) + ", " + (night ? "night" : "day"));
                        ui.unlocked = Math.max(ui.unlocked, GameFacts.numberOfStages); // left and right reach every stage
                    } else {
                        saveFrame(directory, String.format("%02d-stageselect-weather-%d.png", shots++, weatherPicks));
                        checkPick(WEATHER_PICKS[weatherPicks - 1], stage, weather, night);
                    }
                    if (weatherPicks < WEATHER_PICKS.length) {
                        pickStage = stage;
                        pickWeather = weather;
                        pickNight = night;
                        pressPick(WEATHER_PICKS[weatherPicks]);
                    } else {
                        if (FeatureBridge.airWeather != weather) {
                            pickFaults.append("; the stage's air is ").append(GameUi.weatherName(FeatureBridge.airWeather))
                                    .append("'s, not ").append(GameUi.weatherName(weather)).append("'s");
                        }
                        if (nfm.lit.features.night.NightFeature.darkens() != (night && !FeatureBridge.airNightFile)) {
                            pickFaults.append("; the stage was read for the ").append(night ? "day" : "night")
                                    .append(", not the ").append(night ? "night" : "day");
                        }
                        System.out.println("[autotest] weather pick: " + (pickFaults.isEmpty()
                                ? "ok, " + WEATHER_PICKS.length + " presses" : "FAILED" + pickFaults));
                    }
                    weatherPicks++;
                    lastWeatherPick = now;
                }
            }
            if (menu && now - lastMenuPress > 700L && now - phaseSettledAt >= 300L) {
                if (phase == Phase.MAINMENU) {
                    // Play Game, wherever the menu came back to from the settings (not Split Screen)
                    ui.opselect = GameUi.MENU_PLAY;
                }
                if (phase == Phase.CARSELECT && TEST_CAR >= 0 && TEST_CAR < GameFacts.numberOfCars) {
                    ui.unlocked = Math.max(ui.unlocked, GameFacts.numberOfStages); // every car is there to pick
                    ui.sc[0] = TEST_CAR; // -Dnfm.autotest.car: the smoke test drives this car
                }
                pressEnter();
                lastMenuPress = now;
            }

            if (phase == Phase.INGAME) {
                inGameMillis += 100L;

                if (!pauseRequested) {
                    long cycle = inGameMillis % 4000L;
                    if (TEST_KEYS == null) { // -Dnfm.autotest.keys drives by race tick instead
                        // Small steering nudges exercise rotation interpolation without
                        // driving the car off the track or into the sea.
                        holdTestKeys(0, true, cycle > 3400L && cycle < 3700L, cycle > 2200L && cycle < 2500L);
                    }
                    if (now - lastShot >= (LIVE ? LIVE_SHOT_MILLIS : 1000L)) {
                        saveFrame(directory, String.format("%02d-ingame-%04dms.png", shots++, inGameMillis));
                        lastShot = now;
                    }
                    resizeStep = resizeHiddenWindowAt(inGameMillis, resizeStep);
                    /*
                     * The countdown eats the first ~7 s of INGAME, and instant
                     * replay needs 300 recorded ticks, so wait a little longer
                     * than the intro before pausing.
                     */
                    if (inGameMillis >= 26_000L) {
                        holdTestKeys(0, false, false, false);
                        pressEnter();
                        pauseRequested = true;
                        System.out.println("[autotest] requesting pause");
                        if (nfm.lit.features.FeatureSettings.get(nfm.lit.features.powerups.PowerupsFeature.ID) != 0) {
                            System.out.println("[autotest] powerups: "
                                    + nfm.lit.features.powerups.PowerupsFeature.FEATURE.craterReport());
                        }
                    }
                } else if (resumed) {
                    if (now - lastShot >= 1000L) {
                        saveFrame(directory, String.format("%02d-resumed.png", shots++));
                        lastShot = now;
                    }
                    /*
                     * Drive through a virtual repair hoop: the hoop only sets fix,
                     * and the car is replaced once a tick sees the repair
                     * animation reach its last step.
                     */
                    if (inGameMillis >= 28_000L && repairCar == null) {
                        repairCar = sceneObjects[0];
                        repairStartedAt = now;
                        autotestRepairRequested = true;
                        System.out.println("[autotest] entering a repair hoop");
                    }
                    if (repairCar != null && !repairChecked) {
                        if (sceneObjects[0] != repairCar) {
                            System.out.println("[autotest] repair hoop OK: car fixed after " + (now - repairStartedAt) + " ms");
                            repairChecked = true;
                        } else if (now - repairStartedAt > 3_000L) {
                            System.out.println("[autotest] repair hoop FAILED: still repairing after 3 s (fcnt "
                                    + repairCar.fcnt + ", fix " + repairCar.fix + ")");
                            repairChecked = true;
                        }
                    }
                    if (inGameMillis >= 32_000L && !highlightRequested) {
                        autotestHighlightRequested = true;
                        highlightRequested = true;
                        System.out.println("[autotest] finishing the race into the post-race highlight");
                    }
                }
            }

            if (phase == Phase.GAMEHIGHLIGHT) {
                if (!highlightSeen) {
                    /*
                     * Start with the camera low, below the car's height, which is
                     * where the highlight camera used to tip over and stare at the
                     * ground. It climbs back above the car within a few seconds.
                     */
                    Medium.vert = false;
                    Medium.adv = 100;
                    highlightSeen = true;
                }
                if (now - lastShot >= 700L && highlightShots < 20) {
                    System.out.println("[autotest] highlight camera: pitch " + Medium.zy + ", height " + Medium.y
                            + ", adv " + Medium.adv);
                    saveFrame(directory, String.format("%02d-highlight.png", shots++));
                    lastShot = now;
                    highlightShots++;
                }
            }
            if (highlightSeen && phase != Phase.GAMEHIGHLIGHT || highlightShots >= 20) {
                System.out.println("[autotest] done (highlight ended in " + phase + ")");
                break;
            }

            if (phase == Phase.PAUSEMENU && settingsStep == 6) {
                if (!replayAttempted) {
                    // Select INSTANT REPLAY (second entry) without a real keyboard.
                    ui.opselect = 1;
                    pressEnter();
                    replayAttempted = true;
                    System.out.println("[autotest] requesting instant replay");
                } else if (!resumed) {
                    // Either the replay finished or there was not enough data.
                    ui.opselect = 0;
                    pressEnter();
                    resumed = true;
                    System.out.println("[autotest] resuming race (replay seen: " + replaySeen + ")");
                }
            }

            if (phase == Phase.INSTANTREPLAY) {
                replaySeen = true;
                if (now - lastShot >= 1500L && replayShots < 4) {
                    saveFrame(directory, String.format("%02d-replay.png", shots++));
                    lastShot = now;
                    replayShots++;
                }
            }
        }

        System.out.println("[autotest] finishing");
        finishAutoTest(directory);
        try {
            Thread.sleep(500L);
        } catch (InterruptedException ignored) {
        }
        System.exit(0);
    }

    /**
     * Starts the thread that puts frames on screen through the graphics card
     * (Windows), before the game loads: the loading screen is its first.
     */
    private void startPresenter() {
        if (PRESENTER && IS_WINDOWS && presenter == null) {
            presenter = new Presenter();
            presenter.start();
            /*
             * Ahead of the presenter: a tick is a few milliseconds every 53 and
             * the frames wait for its motion, while the presenter, with no frame
             * limit, would take all the time it gets.
             */
            Thread.currentThread().setPriority(Thread.NORM_PRIORITY + 3);
        }
    }

    /** The loading screen's frames come at most this often. */
    private static final long LOADING_FRAME_NANOS = 8_333_333L;

    /**
     * The loading screen until {@code loaded}: drawn by this thread and put on
     * screen as every other frame is, up to 120 times a second (fewer if the
     * frame limit or the battery cap says so), while the models, images and
     * sounds load on threads of their own. The first frame
     * starts the graphics card, side by side with the loading, so the game no
     * longer waits for it after. A thread of its own drew the screen before
     * and asked Windows to paint it, which put a frame up when it got round
     * to it, maybe half drawn, and dropped the rest: the bar went in jerks
     * (owner, 2026-12-12), then stood full while the card started.
     */
    private void showLoading(GameUi gameUi, java.util.function.BooleanSupplier loaded) {
        long began = System.nanoTime();
        long next = began;
        long first = 0L;
        long last = 0L;
        long longestGap = 0L;
        long drawnAt = 0L;
        int frames = 0;
        boolean done = false;
        while (!done) {
            done = loaded.getAsBoolean();
            long now = System.nanoTime();
            FrameLog.follow("loading");
            gameUi.drawLoading(frames == 0 ? 0L : now - drawnAt, done);
            drawnAt = now;
            frameMotionNanos = FrameLog.NO_MOTION;
            frameChosenNanos = now;
            presentFrame(false);
            now = System.nanoTime();
            if (frames++ == 0) {
                first = now;
            } else {
                longestGap = Math.max(longestGap, now - last);
            }
            last = now;
            long interval = Math.max(LOADING_FRAME_NANOS, frameIntervalNanos(now));
            next += interval;
            if (now - next > interval) {
                next = now; // the card took its time starting: on from here
            }
            if (!done) {
                try {
                    frameSleep.sleepUntil(next);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
        // shorter than the frame log sums up: its own line, for the owner's log and the PC check
        HLogger.info(String.format(java.util.Locale.ROOT,
                "Loaded in %d ms: the loading screen's first frame after %d ms (%s), then %d more, the longest gap %.1f ms",
                (last - began) / 1_000_000L, (first - began) / 1_000_000L,
                gpuActive ? "the graphics card started with it" : "drawn in software", frames - 1, longestGap / 1e6D));
    }

    @Override
    public void run() {
        if (!HIDDEN_RUN) {
            // a test run hidden in the background should stay out of the way of what the machine is doing
            WindowsScheduling.noPowerThrottling();
            WindowsScheduling.joinGamesTask(true);
        }
        rd.setColor(new Color(0, 0, 0));
        rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
        repaint();
        /*
         * start an example timer
         */
        Utility.startTimer();
        loadFullscreen();
        loadRenderer();
        // how frames are put on screen, before the loading screen's first starts the graphics card
        loadFpsLimit();
        loadBatteryFps();
        loadVsync();
        loadFullscreenResolution();
        loadMultisample();
        loadSupersample();
        loadDynamicResolution();
        loadHdr();
        loadHdrBrightness();
        if (gpuRenderer && IS_WINDOWS) {
            // the graphics card's libraries and shaders get ready while the game loads
            Thread prepare = new Thread(nfm.lit.gpu.GpuDisplay::prepare, "nfm-gpu-prepare");
            prepare.setDaemon(true);
            prepare.start();
        }
        Trackers trackers = new Trackers();
        CheckPoints checkpoints = new CheckPoints();
        GameUi gameUi = new GameUi(rd, this);
        ContO models[] = new ContO[carModels.length + trackModels.length + extraModels.length]; // be sure all your
                                                                                                // arrays get in here
        /*
         * The models load on a thread of their own, as do the images and the
         * sounds (GameUi.startLoading), while this thread shows the loading
         * screen. They stay in the archive's order on that one thread: sand
         * planes draw from the shape stream as they are made, so the order
         * decides their shapes.
         */
        Throwable[] modelsFailed = new Throwable[1];
        Thread modelLoader = new Thread(() -> {
            try {
                loadbase(models, trackers, gameUi);
            } catch (Throwable ex) {
                modelsFailed[0] = ex;
            }
        }, "nfm-load-models");
        modelLoader.start();
        gameUi.startLoading();
        // every session sums up how its frames went in the log, the loading screen's first; test runs keep every part
        FrameLog.start(System.getProperty("nfm.autotest") != null);
        startPresenter();
        showLoading(gameUi, () -> !modelLoader.isAlive() && gameUi.loadingDone());
        Record record = new Record();
        try {
            modelLoader.join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        if (modelsFailed[0] != null) {
            throw new IllegalStateException("Loading the models failed", modelsFailed[0]);
        }
        modelsLoaded = true;
        ContO scene[] = new ContO[5000];
        Madness drivers[] = new Madness[51];
        int value = 0;
        do {
            drivers[value] = new Madness(record, gameUi, world, value);
            u[value] = new Control(world);
        } while (++value < 51); // dont touch this
        value = 0;
        float perfFactor = 35F;
        int previewFrames = 80;
        /*
         * stop an example timer
         */
        Utility.stopTimer();
        /**
         * this bit in here reads cookies and set values (a hidden test run
         * keeps the game's own: the first stage and car)
         */
        value = readcookie("unlocked");
        if (value >= 1 && value <= GameFacts.numberOfStages) {
            /*
             * Note: that is an L
             */
            gameUi.unlocked = value;
            if (gameUi.unlocked != GameFacts.numberOfStages)
                checkpoints.stage = gameUi.unlocked;
            else
                checkpoints.stage = (int) (Math.random() * 17D) + 1;
            gameUi.opselect = 0;
        }
        // -Dnfm.autotest.stage=N (a test run): the stage select starts at stage N, so runs that read the saved settings race the same stage
        Integer pinnedStage = Integer.getInteger("nfm.autotest.stage");
        if (pinnedStage != null && pinnedStage >= 1 && pinnedStage <= GameFacts.numberOfStages
                && System.getProperty("nfm.autotest") != null) {
            checkpoints.stage = pinnedStage;
        }
        value = readcookie("usercar");
        if (value >= 0 && value <= GameFacts.numberOfCars - 1)
            gameUi.sc[0] = value;
        value = readcookie("gameprfact");
        if (value != -1) {
            perfFactor = value;
            previewFrames = 1;
        }

        System.gc();
        sceneObjects = scene;
        racers = drivers;
        modelObjects = models;
        ui = gameUi;
        raceCheckpoints = checkpoints;
        raceRecord = record;
        raceTrackers = trackers;

        loadAudioEffects();
        loadKeys();
        loadSplit();
        CustomGame.load(GameSparker::readcookie, GameSparker::readcookieText);
        loadRunAhead();
        loadSound();
        loadMusicSeparation();
        loadVolumes();
        loadSpeakers();
        loadSmoothEffects();
        loadChaseCamera();
        // a smoke test with a throwaway archive reads the extras' settings back from it (TEST_COOKIES)
        nfm.lit.features.FeatureSettings.load(TEST_COOKIES != null ? GameSparker::readSaved : GameSparker::readcookie);
        loadPerfOverlay();
        startAutoTest();
        session = RaceSession.fromCommandLine(new SessionHost());
        startGamepads();
        final boolean unpaced = session != null && session.unpaced();

        int replayFrame = 0;
        int frames = 0;
        int replayPass = 0;
        int flashLength = 0;
        boolean flashed = false;
        exwist = false;
        loopBegun = true; // after exwist: the presenter must never see both set before the game closes

        /*
         * Fixed simulation cadence, at the rates the original adaptive pacer
         * converged on (see SCENE_TICK_NANOS), so physics, AI and every
         * frame-counted timer keep behaving exactly as they did before.
         */
        final long profileWindowNanos = 2_000_000_000L;

        long nextTickNanos = System.nanoTime() + tickNanosFor(gameUi.fase);
        long nextRenderNanos = System.nanoTime();
        long lastProfileFlush = nextRenderNanos;
        long lastRenderAt = nextRenderNanos;
        int profileTicks = 0;
        int profileFrames = 0;
        long profileTickNanos = 0L;
        long profileRenderNanos = 0L;
        long profilePresentNanos = 0L;
        // gaps between frames reaching the screen, for the pacing figures in the profile
        long[] profileGaps = new long[4096];
        int profileGapCount = 0;
        long lastShownAt = 0L;

        do {
            boolean ticked = false;
            int ticksThisFrame = 0;

            /*
             * Run every tick that is due, so a slow frame delays the picture but
             * never slows the world down. The cap stops a long stall from
             * running a burst of ticks with nothing on screen.
             */
            while (ticksThisFrame < MAX_TICKS_PER_FRAME && (unpaced || System.nanoTime() - nextTickNanos >= 0L)) {
                long now = System.nanoTime();
                long raceNanos = 0L; // for the frame log's tick CSV: how long this tick's race step took, 0 for none
                if (now - nextTickNanos > MAX_TICK_LAG_NS) {
                    /*
                     * Debugger stop, window drag or a long GC pause. Drop the
                     * backlog instead of fast-forwarding the whole world.
                     */
                    nextTickNanos = now;
                }
                currentTickNanos = tickNanosFor(gameUi.fase);
                tickStartNanos = nextTickNanos;
                nextTickNanos += currentTickNanos;
                ticked = true;
                retainedValid = false; // the next frame records the scene for this tick
                keptStale = true;
                keptBlocked = false;
                ticksThisFrame++;
                profileTicks++;
                if (backBufferStale && !isScenePhase(gameUi.fase)) {
                    syncBackBuffer(); // menus and overlays draw on top of the last frame
                }
                saveFpsLimitIfChanged();
                saveBatteryFpsIfChanged();
                saveVsyncIfChanged();
                saveKeysIfChanged();
                saveSplitIfChanged();
                CustomGame.saveIfChanged(this::savecookie);
                saveAudioEffectsIfChanged();
                fitPicture(now);
                ticksRun++;
                saveRunAheadIfChanged();
                saveRendererIfChanged();
                saveMultisampleIfChanged();
                saveSupersampleIfChanged();
                saveDynamicResolutionIfChanged();
                saveHdrIfChanged();
                applySound();
                saveMusicSeparationIfChanged();
                saveVolumesIfChanged();
                saveSpeakersIfChanged();
                saveGamepadIfChanged();
                saveSmoothEffectsIfChanged();
                saveChaseCameraIfChanged();
                nfm.lit.features.FeatureSettings.saveIfChanged(this::savecookie);
                if (PerfOverlay.takeChanged()) {
                    savecookie(PERF_OVERLAY_COOKIE, String.valueOf(PerfOverlay.saved()));
                }
                saveFullscreenIfChanged();
                saveWindowSizeIfChanged();
                if (modelReloadWanted && gameUi.fase == Phase.MAINMENU) {
                    modelReloadWanted = false;
                    loadbase(models, trackers, gameUi); // the next race and car select use them
                    HLogger.info("Models loaded again" + (GameFiles.names().isEmpty() ? "" : " with mods: "
                            + GameFiles.names()));
                }
                if (session != null) {
                    session.beforeTick();
                }
                if (gameUi.fase != Phase.INGAME) {
                    releaseRaceInput();
                }

            if (backWanted) {
                backWanted = false;
                if (gameUi.escapeBack(u[0])) {
                    frames = 0; // a screen with a lead-in starts it again
                }
            }
            if (gameUi.fase == Phase.LOADING) {
                // loaded: straight on, with no "Click here to Start" to click past (an applet's way to take
                // the keyboard; the window has it already). It waited unseen behind the card's first frame:
                // "requires some clicks, and then it works" (owner, 2026-12-01).
                frames = 0;
                gameUi.fase = Phase.AWAITLOADDISMISSAL;
                gameUi.sm.play("powerup");
                mouses = 0;
                lostfcs = false;
            }
            if (gameUi.fase == Phase.AWAITLOADDISMISSAL)
                if (frames < 100 && splashScreenState) {
                    gameUi.rad(frames);
                    catchlink(0, gameUi);
                    if (mouses == 2)
                        mouses = 0;
                    if (mouses == 1)
                        mouses = 2;
                    frames++;
                } else {
                    frames = 0;
                    gameUi.fase = Phase.MAINMENU;
                    mouses = 0;
                    u[0].falseo();
                }
            if (gameUi.fase == Phase.CARSELECTTRIGGER)
                if (frames < 2) {
                    rd.setColor(new Color(0, 0, 0));
                    rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                    frames++;
                } else {
                    gameUi.inishcarselect();
                    frames = 0;
                    gameUi.fase = Phase.CARSELECT;
                    mouses = 0;
                }
            if (gameUi.fase == Phase.CREDITS) {
                gameUi.credits(u[0]);
                if (gameUi.flipo == 102) {
                    syncBackBuffer();
                    rd.drawImage(gameUi.credsnap(pictureAtGameSize()), 0, 0, null);
                }
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (gameUi.flipo <= 100)
                    catchlink(0, gameUi);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            // if (gameUi.fase == Phase.DRM0) {
            //     gameUi.fase = Phase.DRMSCREEN;
            //     String regex = "^([a-zA-Z0-9.-]+):(\\d{1,5})$";
            //     Pattern pattern = Pattern.compile(regex);
            //     Matcher matcher = pattern.matcher(gameUi.serverip + ":" + gameUi.serverport);
    
            //     if (matcher.matches()) {
            //         String host = matcher.group(1);
            //         int port = Integer.parseInt(matcher.group(2));
    
            //         if (port >= 0 && port <= 65535) {
            //             HLogger.info("Connecting to " + host + " on port " + port + "...");
    
            //             try {
            //                 gameUi.socket = new Socket(host, port);
            //                 HLogger.info("Connected to the server");
    
            //                 gameUi.serverresponse = new BufferedReader(new InputStreamReader(gameUi.socket.getInputStream()));

            //                 PrintWriter out = new PrintWriter(gameUi.socket.getOutputStream(), true); // true = auto-flush
            //                 String hwid = HWID.getHWID();
            //                 String hashed = HWID.hashHWID(hwid);

            //                 out.println(hashed);  // <- you send this


            //                 gameUi.serverresponse = new BufferedReader(new InputStreamReader(gameUi.socket.getInputStream()));
            //                 gameUi.serverMessage = gameUi.serverresponse.readLine();
            //                 HLogger.info(gameUi.serverMessage);

            //                 out.close();
    
            //             } catch (java.net.ConnectException e) {
            //                 gameUi.serverMessage = e.getMessage();
            //                 HLogger.info(e.getMessage());
            //             } catch (IOException e) {
            //                 HLogger.info("An error occurred:\n" + e.toString());
            //             } finally {
            //                 try {
            //                     if (gameUi.serverresponse != null) gameUi.serverresponse.close();
            //                     if (gameUi.socket != null) gameUi.socket.close();
            //                 } catch (IOException e) {
            //                     HLogger.info("An error occurred while closing connection:\n" + e.toString());
            //                 }
            //             }
    
            //         } else {
            //             HLogger.info("Port must be between 0 and 65535.");
            //         }
            //     } else {
            //         HLogger.info("Invalid host:port format.");
            //     }
            // }
            // if (gameUi.fase == Phase.DRMSCREEN) {
            //     repaint();
            //     gameUi.drmcheck();
            //     if (gameUi.serverMessage.equals("Authenticated")) {
            //         gameUi.fase = Phase.LOADING;
            //     }
            // }
            if (gameUi.fase == Phase.MAINMENU) {
                if (SplitRace.on) {
                    endSplit();
                }
                CustomGame.on = false; // back from a custom game: the next race is the classic one
                gameUi.maini(u[0], checkpoints, drivers, models, scene);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.CUSTOMGAME) {
                gameUi.customGame(u[0]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.INSTRUCTIONS) {
                gameUi.inst(u[0]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            raceUnderSettings = gameUi.settingsOverRace();
            if (gameUi.fase == Phase.SETTINGS) {
                if (raceUnderSettings) {
                    // the paused race stands still behind the screen, drawn with the settings as they are
                    snapshotFrameState();
                    beginOverlayTick();
                }
                gameUi.settings(u[0], raceUnderSettings);
                if (raceUnderSettings) {
                    endOverlayTick();
                }
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.POSTGAMEHANDOVER) {
                gameUi.fase = Phase.POSTGAME;
            }
            if (gameUi.fase == Phase.SAVEGAME) { // save the fucking game properly

                if (checkpoints.stage == gameUi.unlocked && gameUi.winner
                        && gameUi.unlocked != GameFacts.numberOfStages + 1 && !CustomGame.on)
                    savecookie("unlocked", "" + gameUi.unlocked);
                savecookie("gameprfact", "" + (int) perfFactor);
                savecookie("usercar", "" + gameUi.sc[0]);

                if (CustomGame.on) {
                    gameUi.openCustomGame(); // after a custom race, its page again: race again or change it
                } else {
                    gameUi.fase = Phase.MAINMENU;
                }
            }
            if (gameUi.fase == Phase.POSTGAME) {
                gameUi.finish(checkpoints, models, u[0]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (checkpoints.stage == GameFacts.numberOfStages && gameUi.winner)
                    catchlink(1, gameUi);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.CARSELECT) {
                SelectFrames.begin(offImage instanceof BufferedImage drawn ? drawn : null, gameUi.getTarget());
                gameUi.carselect(u[0], models, drivers[0]);
                SelectFrames.end(gameUi, models[gameUi.sc[0]]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            splitSelecting = gameUi.fase == Phase.SPLITCARSELECT; // each player's keys choose their own car
            if (gameUi.fase == Phase.SPLITCARSELECT) {
                gameUi.splitScreens.carSelect(u, models, xm, ym, mouses);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.SPLITRESULTS) {
                SplitRace ended = SplitRace.active;
                if (ended != null) {
                    // the race as it ended, greyed behind the results, and its sound stopped
                    repaint();
                    syncBackBuffer();
                    gameUi.pauseimage(pictureAtGameSize());
                    gameUi.splitScreens.beginResults(ended, checkpoints, drivers);
                    gameUi.stopallnow();
                    SplitRace.active = null;
                    mouses = 0;
                }
                gameUi.splitScreens.results(u[0], xm, ym, mouses);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.PREGAME) {
                gameUi.musicomp(checkpoints.stage, u[0]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.SELECTEDCARSAVE) {
                if (!SplitRace.on) {
                    savecookie("usercar", "" + gameUi.sc[0]);
                }

                for (int x = 0; x < GameFacts.numberOfPlayers; x++) {
                    drivers[x].stat = new Stat(gameUi.sc[x]);
                }
                gameUi.fase = Phase.PREGAMEMUSIC;
            }
            if (gameUi.fase == Phase.PREGAMEMUSIC) {
                gameUi.loadmusic(checkpoints.stage, previewFrames);
                gameUi.readPortraits(); // for the countdown's portrait (GameUi.blendude), while the screen holds still
                warmUpWhileLoading();
            }
            if (gameUi.fase == Phase.LOCKEDSTAGE) {
                gameUi.cantgo(u[0]);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.ERRORLOADINGSTAGE) {
                gameUi.loadingfailed(checkpoints, u[0], stageError);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.NPLAYERSCHECK) {
                gameUi.carspergame(checkpoints);
            }
            if (gameUi.fase == Phase.STAGESELECTTRIGGER) {
                gameUi.loadingstage(checkpoints.stage);
                loadstage(scene, models, trackers, checkpoints, gameUi, drivers, record, false);
                u[0].falseo();
            }
            if (gameUi.fase == Phase.LOADSTAGE) { // for custom stage loading
                repaint();
                loadstage(scene, models, trackers, checkpoints, gameUi, drivers, record, true);
                gameUi.fase = Phase.STAGESELECT;
            }
            if (gameUi.fase == Phase.LOADSTAGE2) { // for custom stage loading
                repaint();
                loadstage(scene, models, trackers, checkpoints, gameUi, drivers, record, true);
                gameUi.loadmusic(checkpoints.stage, previewFrames);
            }
            if (gameUi.fase == Phase.STAGESELECT && SplitRace.on && SettingsScreen.takeEscape()) {
                // in split screen Escape goes back to the cars (it is Enter to the classic stage select)
                u[0].enter = false;
                u[0].handb = false;
                gameUi.splitScreens.openCarSelect();
                gameUi.fase = Phase.SPLITCARSELECT;
            }
            if (gameUi.fase == Phase.STAGESELECT) {
                rd.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                gameUi.trackbg(true);
                try (var _ = Medium.menuView()) {
                    Medium.d(rd);
                }
                Medium.aroundTrack(checkpoints);
                int farCount = 0;
                int far[] = new int[200];
                try (var _ = Medium.menuView()) {
                for (int piece = GameFacts.numberOfPlayers; piece < notb; piece++)
                    if (scene[piece].dist != 0) {
                        far[farCount] = piece;
                        farCount++;
                    } else {
                        scene[piece].d(rd);
                    }

                int order[] = new int[farCount];
                for (int n = 0; n < farCount; n++)
                    order[n] = 0;

                for (int first = 0; first < farCount; first++) {
                    for (int second = first + 1; second < farCount; second++)
                        if (scene[far[first]].dist != scene[far[second]].dist) {
                            if (scene[far[first]].dist < scene[far[second]].dist)
                                order[first]++;
                            else
                                order[second]++;
                        } else if (second > first)
                            order[first]++;
                        else
                            order[second]++;

                }

                for (int rank = 0; rank < farCount; rank++) {
                    for (int slot = 0; slot < farCount; slot++)
                        if (order[slot] == rank)
                            scene[far[slot]].d(rd);

                }
                }

                rd.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
                gameUi.stageselect(checkpoints, u[0]);
            }
            if (gameUi.fase == Phase.DRAWENVIRONMENT) {
                try (var _ = Medium.menuView()) {
                    Medium.d(rd);
                    drawWorldObjects(rd); // scene is sceneObjects
                }
                Medium.follow(scene[0], 0, 0);
                gameUi.hipnoload(checkpoints.stage, false);
                if (previewFrames != 0) {
                    previewFrames--;
                } else {
                    u[0].enter = false;
                    u[0].handb = false;

                    setCursor(new Cursor(0));
                    gameUi.fase = Phase.PREGAME;
                }
            }
            if (autotestHighlightRequested && gameUi.fase == Phase.INGAME && gameUi.starcnt == 0) {
                /*
                 * Smoke test only: end the race as if it had just been won after a
                 * stunt, so the post-race highlight gets exercised.
                 */
                autotestHighlightRequested = false;
                record.cotchinow(0);
                gameUi.looped = 0;
                gameUi.fase = Phase.CAUGHTHIGHLIGHT;
            }
            if (autotestRepairRequested && gameUi.fase == Phase.INGAME && gameUi.starcnt == 0) {
                // Smoke test only: what a repair hoop does to a visible car.
                autotestRepairRequested = false;
                scene[0].fix = true;
            }
            FeatureBridge.phase(gameUi.fase); // out of the race, its extras end
            if (gameUi.fase == Phase.INGAME) {
                if (TEST_WHIP > 0) {
                    whipScript(gameUi);
                }
                if (TEST_KEYS != null) {
                    keyScript(gameUi);
                }
                if (TEST_TELEMETRY != null) {
                    telemetry(gameUi);
                }
                latchRaceInput();
                if (session != null) {
                    session.ingameInput();
                }
                /*
                 * Snapshot the transforms the presentation pass interpolates from,
                 * then advance the simulation. Everything on screen is drawn by
                 * the presentation pass, at the display rate.
                 */
                snapshotFrameState();

                /*
                 * The intro fly-by draws no HUD. Clear the layer so a previous
                 * race's HUD cannot bleed through during the camera sweep.
                 */
                if (gameUi.starcnt >= 38) {
                    hudG.setComposite(AlphaComposite.Clear);
                    hudG.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                    hudG.setComposite(AlphaComposite.SrcOver);
                }

                boolean aheadComparable = aheadValid && aheadTick == raceTicks && aheadKeys == latchedKeys;
                boolean drives = gameUi.starcnt == 0; // the countdown is over: the cars drive this tick
                ChaseCamera.tickStarts();
                long raceStart = System.nanoTime();
                advanceRace();
                chaseTickEnded(); // the chase view's easing, from the camera the tick placed
                raceNanos = System.nanoTime() - raceStart;
                if (aheadComparable) {
                    // same state, same keys: the race must land where the run-ahead tick did
                    profileAheadChecked++;
                    if (!aheadPoses.matchLive(Math.min(GameFacts.numberOfPlayers, prevCarX.length))) {
                        profileAheadMissed++;
                    }
                }
                raceTicks++;
                FeatureBridge.afterTick(racers, u, sceneObjects, raceTrackers, raceTicks); // real ticks only
                gameUi.raceStats.afterTick(racers[0], raceCheckpoints, drives); // the results' numbers, read only
                if (FeatureBridge.takeFlash()) {
                    pendingWhiteFlash = true; // an extra's flash (a dynamite blast near a player)
                }
                if (launchWatch != null) {
                    launchWatch.afterRealTick(world.ticksSinceGo, car -> Math.abs(racers[car].speed) > 1F);
                }

                if (session != null) {
                    session.ingameTickEnded();
                }
                if (SEAM_TICKS != null && MOTION_TEST != null) {
                    seamTest();
                }
                if (ORDER_TICKS != null && MOTION_TEST != null && raceTicks >= ORDER_TICKS[0]
                        && raceTicks <= ORDER_TICKS[1] && gameUi.fase == Phase.INGAME && prevFrameValid) {
                    orderProbe(String.valueOf(raceTicks), 0.5F);
                }
            }
            if (gameUi.fase == Phase.INSTANTREPLAY) {
                /*
                 * Drawn by the presentation pass, like a race. The caption goes
                 * to the HUD layer.
                 */
                snapshotFrameState();
                if (replayFrame == 0) {
                    prevFrameValid = false;
                }
                beginOverlayTick();
                if (replayFrame == 0) {
                    int racer = 0;
                    do {
                        record.ocar[racer] = new ContO(scene[racer], 0, 0, 0, 0);
                        scene[racer] = new ContO(record.car[0][racer], 0, 0, 0, 0);
                    } while (++racer < GameFacts.numberOfPlayers);
                }
                drawSimulationStep();
                FeatureBridge.replayTick(); // the extras stand as the race left them; the weather falls on

                if (u[0].enter || u[0].handb || mouses == 1) {
                    replayFrame = 299;
                    u[0].enter = false;
                    u[0].handb = false;
                    mouses = 0;
                }
                int racer = 0;
                do {
                    if (record.fix[racer] == replayFrame)
                        if (scene[racer].dist == 0)
                            scene[racer].fcnt = 8;
                        else
                            scene[racer].fix = true;
                    if (scene[racer].fcnt == 7 || scene[racer].fcnt == 8) {
                        scene[racer] = new ContO(models[drivers[racer].cn], 0, 0, 0, 0);
                        record.cntdest[racer] = 0;
                    }
                    if (replayFrame == 299)
                        scene[racer] = new ContO(record.ocar[racer], 0, 0, 0, 0);
                    record.play(scene[racer], drivers[racer], racer, replayFrame);
                } while (++racer < GameFacts.numberOfPlayers);
                if (++replayFrame == 300) {
                    replayFrame = 0;
                    gameUi.fase = Phase.PAUSETRIGGER;
                } else {
                    gameUi.replyn();
                }
                Medium.around(scene[0], false);
                SplitRace replaying = SplitRace.active;
                if (replaying != null) {
                    // Player 2's pane replays round their own car
                    Medium.swap(replaying.cam2);
                    try {
                        Medium.around(scene[1], false);
                    } finally {
                        Medium.swap(replaying.cam2);
                    }
                    drawPaneDivider(SplitRace.pictureSide);
                }
                endOverlayTick();
            }
            if (gameUi.fase == Phase.CAUGHTHIGHLIGHT) {
                FeatureBridge.raceFinished(); // won or lost: the extras keep what they keep from a race now
                if (record.hcaught && record.wasted == 0 && record.whenwasted != 229 && checkpoints.stage <= 2
                        && gameUi.looped != 0)
                    record.hcaught = false;
                if (record.hcaught) {
                    Medium.vert = Medium.fxRandom() <= 0.45000000000000001D;
                    Medium.adv = (int) (900F * Medium.fxRandom());
                    Medium.vxz = (int) (360F * Medium.fxRandom());
                    replayFrame = 0;
                    gameUi.fase = Phase.GAMEHIGHLIGHT;
                    frames = 0;
                    replayPass = 0;
                } else {
                    replayFrame = -2;
                    gameUi.fase = Phase.POSTGAMEFADEOUT;
                }
            }
            if (gameUi.fase == Phase.GAMEHIGHLIGHT) {
                /*
                 * Drawn by the presentation pass, like a race. Captions and the
                 * black and white flashes go to the HUD layer.
                 */
                snapshotFrameState();
                if (replayFrame == 0) {
                    prevFrameValid = false;
                }
                beginOverlayTick();
                if (replayFrame == 0) {
                    if (record.wasted == 0) {
                        if (record.whenwasted == 229) {
                            flashLength = 67;
                            Medium.vxz += 90;
                        } else {
                            flashLength = (int) (Medium.fxRandom() * 4F);
                            if (flashLength == 1 || flashLength == 3)
                                flashLength = 69;
                            if (flashLength == 2 || flashLength == 4)
                                flashLength = 30;
                        }
                    } else if (record.closefinish != 0 && replayPass != 0)
                        Medium.vxz += 90;
                    int racer = 0;
                    do
                        scene[racer] = new ContO(record.starcar[racer], 0, 0, 0, 0);
                    while (++racer < GameFacts.numberOfPlayers);
                }
                drawSimulationStep();
                FeatureBridge.replayTick(); // the extras stand as the race left them; the weather falls on

                int racer = 0;
                do {
                    if (record.hfix[racer] == replayFrame)
                        if (scene[racer].dist == 0)
                            scene[racer].fcnt = 8;
                        else
                            scene[racer].fix = true;
                    if (scene[racer].fcnt == 7 || scene[racer].fcnt == 8) {
                        scene[racer] = new ContO(models[drivers[racer].cn], 0, 0, 0, 0);
                        record.cntdest[racer] = 0;
                    }
                    record.playh(scene[racer], drivers[racer], racer, replayFrame);
                } while (++racer < GameFacts.numberOfPlayers);
                if (replayPass == 2 && replayFrame == 299)
                    u[0].enter = true;
                if (u[0].enter || u[0].handb) {
                    gameUi.fase = Phase.POSTGAMEFADEOUT;
                    u[0].enter = false;
                    u[0].handb = false;
                    replayFrame = -7;
                } else {
                    gameUi.levelhigh(record.wasted, record.whenwasted, record.closefinish, replayFrame, checkpoints.stage);
                    if (replayFrame == 0 || replayFrame == 1 || replayFrame == 2) {
                        rd.setColor(new Color(0, 0, 0));
                        rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                    }
                    if (record.wasted != 0) {
                        if (record.closefinish == 0) {
                            if (frames == 9 || frames == 11) {
                                rd.setColor(new Color(255, 255, 255));
                                rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                            }
                            if (frames == 0)
                                Medium.around(scene[0], false);
                            if (frames > 0 && frames < 20)
                                Medium.transaround(scene[0], scene[record.wasted], frames);
                            if (frames == 20)
                                Medium.around(scene[record.wasted], false);
                            if (replayFrame > record.whenwasted && frames != 20)
                                frames++;
                            if ((frames == 0 || frames == 20) && ++replayFrame == 300) {
                                replayFrame = 0;
                                frames = 0;
                                replayPass++;
                            }
                        } else if (record.closefinish == 1) {
                            if (frames == 0)
                                Medium.around(scene[0], false);
                            if (frames > 0 && frames < 20)
                                Medium.transaround(scene[0], scene[record.wasted], frames);
                            if (frames == 20)
                                Medium.around(scene[record.wasted], false);
                            if (frames > 20 && frames < 40)
                                Medium.transaround(scene[record.wasted], scene[0], frames - 20);
                            if (frames == 40)
                                Medium.around(scene[0], false);
                            if (frames > 40 && frames < 60)
                                Medium.transaround(scene[0], scene[record.wasted], frames - 40);
                            if (frames == 60)
                                Medium.around(scene[record.wasted], false);
                            if (replayFrame > 160 && frames < 20)
                                frames++;
                            if (replayFrame > 230 && frames < 40)
                                frames++;
                            if (replayFrame > 280 && frames < 60)
                                frames++;
                            if ((frames == 0 || frames == 20 || frames == 40 || frames == 60) && ++replayFrame == 300) {
                                replayFrame = 0;
                                frames = 0;
                                replayPass++;
                            }
                        } else {
                            if (frames == 0)
                                Medium.around(scene[0], false);
                            if (frames > 0 && frames < 20)
                                Medium.transaround(scene[0], scene[record.wasted], frames);
                            if (frames == 20)
                                Medium.around(scene[record.wasted], false);
                            if (frames > 20 && frames < 40)
                                Medium.transaround(scene[record.wasted], scene[0], frames - 20);
                            if (frames == 40)
                                Medium.around(scene[0], false);
                            if (frames > 40 && frames < 60)
                                Medium.transaround(scene[0], scene[record.wasted], frames - 40);
                            if (frames == 60)
                                Medium.around(scene[record.wasted], false);
                            if (frames > 60 && frames < 80)
                                Medium.transaround(scene[record.wasted], scene[0], frames - 60);
                            if (frames == 80)
                                Medium.around(scene[0], false);
                            if (replayFrame > 90 && frames < 20)
                                frames++;
                            if (replayFrame > 160 && frames < 40)
                                frames++;
                            if (replayFrame > 230 && frames < 60)
                                frames++;
                            if (replayFrame > 280 && frames < 80)
                                frames++;
                            if ((frames == 0 || frames == 20 || frames == 40 || frames == 60 || frames == 80) && ++replayFrame == 300) {
                                replayFrame = 0;
                                frames = 0;
                                replayPass++;
                            }
                        }
                    } else {
                        if (flashLength == 67 && (frames == 3 || frames == 31 || frames == 66)) {
                            rd.setColor(new Color(255, 255, 255));
                            rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                        }
                        if (flashLength == 69 && (frames == 3 || frames == 5 || frames == 31 || frames == 33 || frames == 66 || frames == 68)) {
                            rd.setColor(new Color(255, 255, 255));
                            rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                        }
                        if (flashLength == 30 && frames >= 1 && frames < 30)
                            if (frames % (int) (2.0F + Medium.fxRandom() * 3F) == 0 && !flashed) {
                                rd.setColor(new Color(255, 255, 255));
                                rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                                flashed = true;
                            } else {
                                flashed = false;
                            }
                        if (replayFrame > record.whenwasted && frames != flashLength)
                            frames++;
                        Medium.around(scene[0], false);
                        if ((frames == 0 || frames == flashLength) && ++replayFrame == 300) {
                            replayFrame = 0;
                            frames = 0;
                            replayPass++;
                        }
                    }
                }
                endOverlayTick();
            }
            if (gameUi.fase == Phase.POSTGAMEFADEOUT) {
                if (replayFrame <= 0) {
                    rd.drawImage(gameUi.mdness, 224, 30, null);
                    rd.drawImage(gameUi.dude[0], 70, 10, null);
                }
                if (replayFrame >= 0) {
                    syncBackBuffer();
                    gameUi.fleximage(pictureAtGameSize(), replayFrame, checkpoints.stage);
                }
                replayFrame++;
                if (checkpoints.stage == GameFacts.numberOfStages && replayFrame == 10)
                    gameUi.fase = Phase.POSTGAME;
                if (replayFrame == 12)
                    gameUi.fase = Phase.POSTGAME;
            }
            if (gameUi.fase == Phase.PAUSETRIGGER) {
                repaint();
                syncBackBuffer();
                gameUi.pauseimage(pictureAtGameSize());
                gameUi.fase = Phase.PAUSEMENU;
                mouses = 0;
            }
            if (gameUi.fase == Phase.PAUSEMENU) {
                gameUi.pausedgame(checkpoints.stage, u[0], record);
                if (replayFrame != 0)
                    replayFrame = 0;
                gameUi.ctachm(xm, ym, mouses, u[0]);
                if (mouses == 2)
                    mouses = 0;
                if (mouses == 1)
                    mouses = 2;
            }
            if (gameUi.fase == Phase.NOTENOUGHREPLAYDATA) {
                gameUi.cantreply();
                if (++replayFrame == 150 || u[0].enter || u[0].handb || mouses == 1) {
                    gameUi.fase = Phase.PAUSEMENU;
                    mouses = 0;
                    u[0].enter = false;
                    u[0].handb = false;
                }
            }
            if (lostfcs && gameUi.fase != Phase.DRAWENVIRONMENT && gameUi.fase != Phase.LOADING) {
                if (gameUi.fase == Phase.INGAME)
                    u[0].enter = false;
                else
                    gameUi.nofocus();
                if (mouses == 1 || mouses == 2)
                    lostfcs = false;
            }
            gameUi.playsounds(drivers[0], u[0], checkpoints.stage);
            if (SplitRace.active != null) {
                int stage = checkpoints.stage;
                gameUi.asPlayer(1, () -> gameUi.playsounds(drivers[1], u[1], stage));
            }
            publishSound();
            /*
             * The original loop passed the adaptive sleep target here. Feeding a
             * constant keeps the fog distance at the stage's intended value.
             */
            Medium.adjustFade(currentTickNanos / 1_000_000F);
            if (isScenePhase(gameUi.fase)) {
                /*
                 * The legacy loop clamped the camera in Medium.d() once per tick;
                 * the presentation pass draws from a copy, so do it here. Without
                 * this the highlight camera's pitch runs away and looks straight
                 * down at the ground for seconds at a time.
                 */
                Medium.clampView();
            }
            if (exwist) {
                rd.dispose();
                gameUi.stopallnow();
                System.gc();
                gamer = null;
                return;
            }

            // if (gameUi.devtriggered) {

            // this could be useful for discord rich presence
            switch (gameUi.fase) {
                case INGAME:
                    gameState = "In game\nStage " + checkpoints.stage + ": " + checkpoints.name +
                    "\nPlayers: " + GameFacts.numberOfPlayers;
                    gameStateID = 0;
                    break;
                case STAGESELECT:
                    gameState = "Selecting a Stage";
                    gameStateID = 1;
                    break;
                case ERRORLOADINGSTAGE:
                    gameState = "Selecting a Stage";
                    gameStateID = 3;
                    break;
                case CARSELECT:
                    gameState = "Selecting a Car";
                    gameStateID = 7;
                    break;
                case MAINMENU:
                    gameState = "In main menu";
                    gameStateID = 10;
                    break;
                case INSTRUCTIONS:
                    gameState = "Reading game instructions";
                    gameStateID = 11;
                    break;
                default:
                    gameState = "Unknown State";
                    gameStateID = -1738;
                    break;
            }

                if (gameUi.fase != Phase.LOADING) {
                    // the performance overlay: on the HUD layer over a race, on the picture elsewhere
                    PerfOverlay.draw(isScenePhase(gameUi.fase) ? hudG : rd, isScenePhase(gameUi.fase));
                }
                if (PLAY_OUT && raceNanos != 0L && presenter != null && presenter.drawingRaces() && prevFrameValid
                        && SplitRace.inPicture() == null) {
                    // every real race tick's moves, for frames shown behind while the player's car is held (PlayOut)
                    poseSpan(false, tickSpan);
                    tickSpan.keysNanos = tickKeysNanos;
                    presenter.handOverTick(tickSpan, System.nanoTime());
                }
                long tickEnded = System.nanoTime();
                profileTickNanos += tickEnded - now;
                if (FrameLog.tracingTicks()) {
                    FrameLog.tick(tickStartNanos, now, raceNanos, tickEnded);
                }
            } // end of simulation tick

            /*
             * Presentation pass.
             *
             * Menus and the other 2D phases draw themselves while the tick runs,
             * so they are only put on screen when a tick produced a new picture.
             * Races, replays and highlights are redrawn here at the display rate
             * from transforms interpolated between the last two simulation
             * states, with the HUD layer composited on top.
             */
            long frameNow = System.nanoTime();
            long renderNanos = frameIntervalNanos(frameNow);
            boolean scenePhase = isScenePhase(gameUi.fase);
            boolean frameDue = renderNanos == 0L || frameNow - nextRenderNanos >= 0L;
            /*
             * Races on the graphics card are drawn by the presenter on its own
             * thread, at the display's rate, from the scene kept for the tick:
             * this thread only keeps it up to date, so a tick never holds a
             * frame back.
             */
            followFrameLog();
            boolean presented = presenterDraws(scenePhase, unpaced) && handOverKept();
            if (KEPT_BENCH && ticked && !presented && gameUi.fase == Phase.INGAME && SplitRace.active == null) {
                keptBench();
            }
            if (firstSceneNanos != 0L) {
                nextTickNanos = firstSceneNanos + tickNanosFor(gameUi.fase); // from the race's first frame (see handOverKept)
                firstSceneNanos = 0L;
            }
            if (!presented) {
                finishCardJob(); // no scene of this race comes after the frames stop
            }
            if (presenter != null) {
                presenter.drawRaces(presented);
            }
            if (presented) {
                raceOnScreen = true;
                racePaused = false;
            } else {
                keptStale = true; // the presenter starts again from a scene handed over then
            }
            // the car select between its ticks: the car on its turntable at the display's rate (SelectFrames)
            boolean selectFrame = !scenePhase && !unpaced && gameUi.fase == Phase.CARSELECT && SelectFrames.valid();
            boolean selectDue = selectFrame && !ticked && frameNow - nextRenderNanos >= 0L;
            if (selectFrame && renderNanos == 0L && selectDue) {
                nextRenderNanos = frameNow + SELECT_FRAME_LEAST_NANOS; // no frame limit: still not a busy loop
            }
            Rectangle selectChange = null;
            if (selectDue) {
                double share = (double) (frameNow - tickStartNanos) / (double) currentTickNanos;
                SelectFrames.draw((float) Math.max(0D, Math.min(1D, share)));
                selectChange = SelectFrames.region();
            }
            if (!unpaced && !presented && (scenePhase ? frameDue : ticked || selectDue)) {
                if (renderNanos > 0L) {
                    nextRenderNanos += renderNanos;
                    if (frameNow - nextRenderNanos > renderNanos * 4L || nextRenderNanos - frameNow > renderNanos) {
                        // fell far behind, or the limit was raised: restart the schedule
                        nextRenderNanos = frameNow + renderNanos;
                    }
                }

                SplitRace splitFrame = SplitRace.active;
                // split screen too: each pane from its own camera, both in one recording for the card
                // software too records the race as the card gets it, to fill it with the card's depth test (SoftDepth)
                gpuSceneFrame = scenePhase && (GPU_SCENE && gpuActive || SOFT_DEPTH && !gpuActive)
                        && !gameUi.debugmode;
                frameMotionNanos = FrameLog.NO_MOTION; // a menu's frame, unless a race's below
                frameChosenNanos = frameNow;
                if (scenePhase) {
                    double elapsed = (double) (frameNow - tickStartNanos) / (double) currentTickNanos;
                    if (!prevFrameValid || elapsed >= 1D) {
                        renderAlpha = 1F;
                    } else if (elapsed <= 0D) {
                        renderAlpha = 0F;
                    } else {
                        renderAlpha = (float) elapsed;
                    }
                    boolean aheadFrame = false;

                    if (MOTION_TEST != null) {
                        motionTest();
                    }
                    shownRecorder = sceneRecorder;
                    gpuSceneVersion = -1L;
                    clearVignette(frameVignette);
                    if (splitFrame != null && SplitRace.pictureSplit) {
                        aheadValid = false;
                        if (!drawRetained(splitFrame, false, renderAlpha)) {
                            renderSplitScene(splitFrame, renderAlpha);
                        }
                    } else if (aheadPossible()) {
                        long aheadStart = System.nanoTime();
                        if (runAheadTick()) {
                            profileAheadNanos += System.nanoTime() - aheadStart;
                            profileAheads++;
                            retainedValid = false;
                        }
                        if (!drawRetained(null, true, renderAlpha)) {
                            renderAheadScene(renderAlpha);
                        }
                        aheadFrame = true;
                    } else {
                        aheadValid = false;
                        if (!drawRetained(null, false, renderAlpha)) {
                            renderIngameScene(renderAlpha);
                        }
                    }

                    if (prevFrameValid) {
                        // as PoseSpan.motionAt: this tick's moment and as far on as the frame is placed
                        frameMotionNanos = tickStartNanos + Math.round(renderAlpha * (double) currentTickNanos)
                                + (aheadFrame ? currentTickNanos : 0L);
                    }
                    if (gpuSceneFrame && !gpuActive) {
                        softwareScene();
                        gpuSceneFrame = false;
                    }
                    if (gpuSceneFrame && shownRecorder.unsupported()) {
                        replayScene(shownRecorder); // drawing the card does not do: this frame in software
                        gpuSceneFrame = false;
                    }
                    if (gpuSceneFrame) {
                        finishGpuScene();
                    } else {
                        drawVignette(frameVignette);
                        if (hudImage != null) {
                            rd.drawImage(hudImage, 0, 0, GameFacts.screenWidth, GameFacts.screenHeight, null);
                        }
                        if (pendingWhiteFlash) {
                            rd.setColor(new Color(255, 255, 255));
                            rd.fillRect(0, 0, GameFacts.screenWidth, GameFacts.screenHeight);
                            pendingWhiteFlash = false;
                        }
                        backBufferStale = false;
                    }
                }

                boolean capture = captureRequested;
                if (capture) {
                    syncBackBuffer(); // the software picture of this frame, to compare with the card
                    capturedFrame = captureFrame();
                    capturedWindow = getWidth() != GameFacts.screenWidth || getHeight() != GameFacts.screenHeight
                            ? captureWindow() : null;
                }

                if (gameUi.fase != Phase.LOADING && gameUi.debugmode) {
                    gameUi.gameMetrics.addFrameTimeSample((int) ((frameNow - lastRenderAt) / 1_000_000L));
                    gameUi.gameMetrics.render(rd);
                }
                lastRenderAt = frameNow;
                profileFrames++;

                long presentStart = System.nanoTime();
                // a car select frame between ticks changed only that part: the card is sent only it
                pictureChange = gameUi.debugmode ? null : selectChange;
                presentFrame(capture);
                racePaused = !scenePhase && (raceOnScreen || racePaused) && pauseMenu(gameUi.fase);
                raceOnScreen = scenePhase;
                gpuSceneFrame = false;
                if (capture) {
                    captureRequested = false; // after presenting: the GPU read-back comes from there
                }
                long presentEnd = System.nanoTime();
                if (lastShownAt != 0L && profileGapCount < profileGaps.length) {
                    profileGaps[profileGapCount++] = presentEnd - lastShownAt;
                }
                lastShownAt = presentEnd;
                profilePresentNanos += presentEnd - presentStart;
                profileRenderNanos += presentEnd - frameNow;
            }

            if (PROFILE_LOOP && frameNow - lastProfileFlush >= profileWindowNanos) {
                double seconds = (frameNow - lastProfileFlush) / 1e9D;
                System.out.printf("[loop] sim %.1f Hz (%.1f ms/tick) | render %.1f fps (%.1f ms/frame, %.1f to show"
                        + " on %s%s) | run-ahead %s (%d, %.1f ms each; %d checked, %d missed) | limit %s | %s%n",
                        profileTicks / seconds, profileTicks == 0 ? 0D : profileTickNanos / 1e6D / profileTicks,
                        profileFrames / seconds, profileFrames == 0 ? 0D : profileRenderNanos / 1e6D / profileFrames,
                        profileFrames == 0 ? 0D : profilePresentNanos / 1e6D / profileFrames,
                        gpuActive ? "gpu" : "software",
                        gpu != null && GPU_SCENE && (presenter == null || !presenter.drawingRaces())
                                ? "; last scene " + gpu.sceneStatistics() : "",
                        runAhead ? "on" : "off", profileAheads,
                        profileAheads == 0 ? 0D : profileAheadNanos / 1e6D / profileAheads,
                        profileAheadChecked, profileAheadMissed, describeFpsLimit(), gameUi.fase);
                if (profileGapCount > 0) {
                    long[] gaps = Arrays.copyOf(profileGaps, profileGapCount);
                    Arrays.sort(gaps);
                    long median = gaps[gaps.length / 2];
                    int hitches = FrameLog.late(gaps);
                    if (profileRecords > 0) {
                        System.out.printf("[kept] scene recorded %d times (%.1f ms each); placed on this thread for %d"
                                + " frames (%.2f ms each)%n",
                                profileRecords, profileRecordNanos / 1e6D / profileRecords, profilePlaces,
                                profilePlaces == 0 ? 0D : profilePlaceNanos / 1e6D / profilePlaces);
                    }
                    if (profileProjects > 0) {
                        System.out.printf("[kept] made ready for the card %d times (%.2f ms each)%n", profileProjects,
                                profileProjectNanos / 1e6D / profileProjects);
                    }
                    System.out.printf("[pace] frame gaps: median %.1f ms, 99%% %.1f ms, longest %.1f ms; %d of %d frames came late%n",
                            median / 1e6D, gaps[Math.min(gaps.length - 1, gaps.length * 99 / 100)] / 1e6D,
                            gaps[gaps.length - 1] / 1e6D, hitches, gaps.length);
                }
                profileGapCount = 0;
                profileRecords = 0;
                profileRecordNanos = 0L;
                profileProjects = 0;
                profileProjectNanos = 0L;
                profilePlaces = 0;
                profilePlaceNanos = 0L;
                profileAheads = 0;
                profileAheadChecked = 0;
                profileAheadMissed = 0;
                profileAheadNanos = 0L;
                profileTicks = 0;
                profileFrames = 0;
                profileTickNanos = 0L;
                profileRenderNanos = 0L;
                profilePresentNanos = 0L;
                lastProfileFlush = frameNow;
            }

            /*
             * Sleep until the next tick or frame is due, on the high-resolution
             * timer where Windows has one (see PreciseSleep). With no frame
             * limit a race redraws continuously and only yields.
             */
            if (unpaced) {
                continue; // a verify or corpus run: next tick right away
            }
            warmUpInSpareTime(nextTickNanos - WARM_UP_MARGIN_NANOS);
            long wakeAt = nextTickNanos;
            if (presenter != null && presenter.drawingRaces()) {
                wakeAt = Math.min(wakeAt - System.nanoTime(), KEY_CHECK_NANOS) + System.nanoTime();
            } else if (gameUi.fase == Phase.CARSELECT && SelectFrames.valid()) {
                if (nextRenderNanos - wakeAt < 0L) {
                    wakeAt = nextRenderNanos; // the car select's next frame between ticks
                }
            } else if (isScenePhase(gameUi.fase)) {
                if (renderNanos == 0L) {
                    Thread.yield();
                    continue;
                } else if (nextRenderNanos - wakeAt < 0L) {
                    wakeAt = nextRenderNanos;
                }
            }
            try {
                frameSleep.sleepUntil(wakeAt);
            } catch (InterruptedException ignored) {
                // shutdown is signalled through exwist, not interrupts
            }
        } while (true);
    }

    public void init() {
        GameInput.attach(this);
        GameFiles.setUp(pinned()); // the live test plays with the player's mods
        /*
         * load some fonts
         */
        new FontHandler();

        loadUiZoom();
        makeBuffers(GameFacts.screenWidth, GameFacts.screenHeight);
    }

    /**
     * Makes the picture the menus are drawn in and the HUD layer over races,
     * {@code width} x {@code height} pixels, the menus' picture's size.
     * What the old ones held is carried over, stretched.
     */
    private void makeBuffers(int width, int height) {
        Image oldPicture = offImage;
        Image oldHud = hudImage;
        offImage = createImage(width, height);
        /*
         * Must be a real ARGB buffer: Component.createImage() returns an opaque
         * display-compatible image, which would hide the scene behind the HUD.
         */
        hudImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        if (offImage != null) {
            sg = offImage.getGraphics();
            rd = ((Graphics2D) sg);
            rd.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            rd.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            rd.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            rd.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if (oldPicture != null) {
                rd.drawImage(oldPicture, 0, 0, width, height, null);
            }
        }
        if (hudImage != null) {
            hudG = (Graphics2D) hudImage.getGraphics();
            hudG.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            hudG.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            hudG.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            hudG.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if (oldHud != null) {
                hudG.setComposite(AlphaComposite.Src);
                hudG.drawImage(oldHud, 0, 0, width, height, null);
                hudG.setComposite(AlphaComposite.SrcOver);
            }
        }
    }

    /**
     * The menus' picture, for the effects that read its pixels (the pause
     * menu's background, the portraits).
     */
    private Image pictureAtGameSize() {
        return offImage;
    }

    private void openurl(final String url) {
        if (Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(new URI(url));
            } catch (final Exception ignored) {

            }
        } else {
            try {
                Runtime.getRuntime().exec("" + urlopen() + " " + url + "");
            } catch (final Exception ignored) {

            }
        }
    }

    private static String urlopen() {
        String opener = "explorer";
        final String osName = System.getProperty("os.name").toLowerCase();
        if (osName.contains("linux") || osName.contains("unix") || osName.equals("aix")) {
            opener = "xdg-open";
        }
        if (osName.contains("mac")) {
            opener = "open";
        }
        return opener;
    }

    private void catchlink(int screen, GameUi gameUi) {
        if (!lostfcs) {
            if (screen == 0)
                if (xm > 0 && xm < GameFacts.screenWidth && ym > 110 && ym < 169
                        || xm > Utility.centeredImageX(gameUi.rpro)
                                && xm < Utility.centeredImageX(gameUi.rpro) + gameUi.rpro.getWidth(null) && ym > 240
                                && ym < 259) {
                    setCursor(new Cursor(12));
                    if (mouses == 2)
                        openurl("http://www.radicalplay.com/");
                } else {
                    setCursor(new Cursor(0));
                }
            if (screen == 1)
                if (xm > 0 && xm < GameFacts.screenWidth && ym > 205 && ym < 267) {
                    setCursor(new Cursor(12));
                    if (mouses == 2)
                        openurl("http://www.radicalplay.com/");
                } else {
                    setCursor(new Cursor(0));
                }
        }
    }

    /** The pointer moved to (x, y) in the panel with no button held. */
    void mouseMovedTo(int x, int y) {
        if (!exwist && !lostfcs) {
            xm = toPictureX(x);
            ym = toPictureY(y);
        }
    }

    /** What {@link RaceSession} may see and do. Called on the game thread only. */
    private final class SessionHost implements RaceSession.Host {
        @Override
        public Phase phase() {
            return ui.fase;
        }

        @Override
        public void setPhase(Phase phase) {
            ui.fase = phase;
        }

        @Override
        public RaceState.View race() {
            return raceView();
        }

        @Override
        public GameUi ui() {
            return ui;
        }

        @Override
        public CheckPoints checkpoints() {
            return raceCheckpoints;
        }

        @Override
        public Control player() {
            return u[0];
        }

        @Override
        public void key(int code, boolean down) {
            if (down) {
                pressKey(code, false, 0L);
            } else {
                releaseKey(code, 0L);
            }
        }

        @Override
        public void click() {
            mouses = 1;
        }

        @Override
        public int cameraView() {
            return view;
        }

        @Override
        public void setCameraView(int cameraView) {
            view = cameraView;
        }

        @Override
        public void keepDrawing() {
            int np = Math.min(GameFacts.numberOfPlayers, prevCarX.length);
            rewindPoses.takePrev(np);
            System.arraycopy(prevWheelTurns, 0, rewindWheelTurns, 0, np);
            rewindTilt = new float[prevTilt.length][];
            for (int p = 0; p < prevTilt.length; p++) {
                rewindTilt[p] = prevTilt[p].clone();
            }
        }

        @Override
        public void rewindDrawing() {
            int np = Math.min(GameFacts.numberOfPlayers, prevCarX.length);
            rewindPoses.putPrev(np);
            System.arraycopy(rewindWheelTurns, 0, prevWheelTurns, 0, np);
            for (int p = 0; p < Math.min(prevTilt.length, rewindTilt.length); p++) {
                System.arraycopy(rewindTilt[p], 0, prevTilt[p], 0, prevTilt[p].length);
            }
        }

        @Override
        public void orderProbe(String race, int tick) {
            if (MOTION_TEST != null && "golden".equals(ORDER_PROBE)) {
                GameSparker.this.orderProbe(race + "-" + String.format(java.util.Locale.ROOT, "%04d", tick), 1F);
            }
        }

        @Override
        public BufferedImage frame() {
            clearVignette(frameVignette);
            renderIngameScene(1F); // the race at the tick, drawn as it is shown
            drawVignette(frameVignette);
            if (hudImage != null) {
                rd.drawImage(hudImage, 0, 0, GameFacts.screenWidth, GameFacts.screenHeight, null);
            }
            return captureFrame();
        }

        @Override
        public int sceneCount() {
            return nob;
        }

        @Override
        public BufferedImage carSelect(int car, int width, int height) {
            ContO model = modelObjects[car];
            int[] pose = {model.x, model.y, model.z, model.xz, model.xy, model.zy, model.wxz, model.wzy, model.dist};
            boolean blackout = model.blackout;
            int[] camera = {Medium.x, Medium.y, Medium.z, Medium.xz, Medium.zy, Medium.ground};
            boolean crs = Medium.crs;
            int menusWidth = GameFacts.screenWidth;
            int menusHeight = GameFacts.screenHeight;
            BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = picture.createGraphics();
            try {
                g.setColor(CAR_SELECT_FLOOR);
                g.fillRect(0, 0, width, height);
                GameFacts.screenWidth = width;
                GameFacts.screenHeight = height;
                // where the car select puts the car (GameUi.carselect), turned a fixed way and its wheels still
                model.x = 0;
                model.y = -34 - model.grat;
                model.z = 950;
                model.xz = 30;
                model.xy = 0;
                model.zy = 0;
                model.wxz = 0;
                model.wzy = 0;
                model.blackout = false;
                // a car's faces are put in order by how far each was the last time it was drawn (ContO.polygonOrder),
                // which on the car select is a moment before, as it turns: drawn once to put them in order for here
                GameUi.drawSelectCar(g, model);
                g.setColor(CAR_SELECT_FLOOR);
                g.fillRect(0, 0, width, height);
                GameUi.drawSelectCar(g, model);
            } finally {
                g.dispose();
                GameFacts.screenWidth = menusWidth;
                GameFacts.screenHeight = menusHeight;
                model.x = pose[0];
                model.y = pose[1];
                model.z = pose[2];
                model.xz = pose[3];
                model.xy = pose[4];
                model.zy = pose[5];
                model.wxz = pose[6];
                model.wzy = pose[7];
                model.dist = pose[8];
                model.blackout = blackout;
                Medium.x = camera[0];
                Medium.y = camera[1];
                Medium.z = camera[2];
                Medium.xz = camera[3];
                Medium.zy = camera[4];
                Medium.ground = camera[5];
                Medium.crs = crs;
            }
            return picture;
        }
    }

    /** The car select's floor under the car, as the backdrop has it, for the verifier's pictures of the car. */
    private static final Color CAR_SELECT_FLOOR = new Color(190, 190, 190);
}