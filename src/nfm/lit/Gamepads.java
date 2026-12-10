package nfm.lit;

import fallk.logmaster.HLogger;
import org.lwjgl.sdl.SDL_Event;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLEvents.SDL_EVENT_GAMEPAD_ADDED;
import static org.lwjgl.sdl.SDLEvents.SDL_EVENT_GAMEPAD_REMOVED;
import static org.lwjgl.sdl.SDLEvents.SDL_PollEvent;
import static org.lwjgl.sdl.SDLEvents.SDL_PumpEvents;
import static org.lwjgl.sdl.SDLGamepad.*;
import static org.lwjgl.sdl.SDLHints.SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS;
import static org.lwjgl.sdl.SDLHints.SDL_SetHint;
import static org.lwjgl.sdl.SDLInit.SDL_INIT_GAMEPAD;
import static org.lwjgl.sdl.SDLInit.SDL_Init;
import static org.lwjgl.sdl.SDLJoystick.SDL_AttachVirtualJoystick;
import static org.lwjgl.sdl.SDLJoystick.SDL_JOYSTICK_TYPE_GAMEPAD;
import static org.lwjgl.sdl.SDLJoystick.SDL_OpenJoystick;
import static org.lwjgl.sdl.SDLJoystick.SDL_SetJoystickVirtualAxis;
import static org.lwjgl.sdl.SDLJoystick.SDL_SetJoystickVirtualButton;

/**
 * Game controllers, through SDL3: any pad SDL knows (Xbox, PlayStation,
 * Switch and most others) presses the game's own keys, so a pad drives the
 * menus and the race exactly as the keyboard does, and races recorded with
 * one replay as if typed.
 * <p>
 * In a race: right trigger or A accelerates, left trigger or X brakes and
 * reverses, the left stick or the d-pad steers, B is the handbrake, LB and
 * RB look back, Y changes the view, Start or Back pauses. In the menus the
 * stick and d-pad are the arrow keys, held ones repeating as keys do, and A
 * or Start is Enter. Hard hits shake the pad.
 * <p>
 * The pads are read on a thread of their own, 250 times a second, and only
 * while the game's window has the focus.
 * <p>
 * In split screen each pad belongs to a player (see {@link Keys#playerOf}):
 * its keys drive that player's car, and only that player's hits shake it.
 * <p>
 * The left stick steers in one of three ways ({@link #steering}): Classic,
 * as the d-pad, the whole lock once it is past the dead zone; Linear and
 * Progressive by how far it is pushed. The game's steering keys are on or
 * off, so a stick pushed part way holds the key for that share of the race
 * ticks, spread evenly ({@link Pulse}): the car turns in more gently, as
 * with a key tapped, and the race still sees only keys, recorded and
 * replayed as before. The dead zone and the sensitivity are settings too.
 * While a pad was used last, the screens name its buttons ({@link #prompt}).
 */
final class Gamepads {

    /** What the pads drive: the game's key handling. */
    interface Keys {
        /** Presses or releases a key, as the keyboard would. */
        void key(int code, boolean down);

        /** Presses or releases a key for a split-screen player (0 or 1). */
        default void keyFor(int player, int code, boolean down) {
            key(code, down);
        }

        /**
         * Whose the pad at {@code index} of those connected ({@code names},
         * in order) is: -1 outside split screen (every pad drives the game),
         * 0 or 1 for a split-screen player, or -2 for no one.
         */
        default int playerOf(int index, List<String> names) {
            return -1;
        }

        /** True while a race is being driven (not its menus or replays). */
        boolean racing();

        /** True while a race's cars are driven (the race itself, not split screen's car select). */
        default boolean driving() {
            return racing();
        }

        /** A count of the race ticks whose keys were read: a new one means the next tick's keys are wanted. */
        default int tick() {
            return 0;
        }

        /** True while the game's window has the focus. */
        boolean focused();
    }

    private static final int UP = 1004;
    private static final int DOWN = 1005;
    private static final int LEFT = 1006;
    private static final int RIGHT = 1007;
    private static final int ENTER = 10;
    private static final int ESCAPE = 27;
    private static final int SPACE = 32;
    private static final int LOOK_Z = 122;
    private static final int LOOK_X = 120;
    private static final int VIEW = 118;
    /** Use powerup ({@link KeyBindings#USE_POWERUP}), on the right stick's button. */
    private static final int POWER = 99;
    /** Every key a pad can press, one bit each in {@link #held}. */
    /** K: out of a race the pad's top face button (Y on an Xbox pad), which keeps a race from the results. */
    private static final int KEEP = 107;
    private static final int[] KEYS = {UP, DOWN, LEFT, RIGHT, ENTER, ESCAPE, SPACE, LOOK_Z, LOOK_X, VIEW, POWER, KEEP};

    /** How the stick steers: the whole lock past the dead zone (as the game always had it), or by how far. */
    static final int CLASSIC = 0;
    static final int LINEAR = 1;
    static final int PROGRESSIVE = 2;
    /** The dead zone's default, % of the stick's travel: 12000 of 32767, as the game always had it. */
    static final int DEAD_ZONE_DEFAULT = 37;
    static final int DEAD_ZONE_MIN = 5;
    static final int DEAD_ZONE_MAX = 60;
    static final int SENSITIVITY_MIN = 50;
    static final int SENSITIVITY_MAX = 200;

    private static final int POLL_MILLIS = 4;
    /** How far a stick goes before it counts in the menus, of 32767: a worn stick rests well inside this. */
    private static final int STICK_DEAD_ZONE = 12000;
    /** How far a trigger goes before it counts, of 32767. */
    private static final int TRIGGER_DEAD_ZONE = 6000;
    /** Menu arrows held down repeat after this, then every REPEAT_MILLIS, as keys do. */
    private static final int REPEAT_DELAY_MILLIS = 400;
    private static final int REPEAT_MILLIS = 110;

    /** The test pad's SDL id ({@code -Dnfm.gamepad.test}), 0 when there is none. */
    private static volatile int testPadId;
    /** The d-pad button the test pad holds, an {@code SDL_GAMEPAD_BUTTON_DPAD_*}, or -1 for none. */
    private static volatile int testDpad = -1;

    private static volatile boolean on = true;
    private static volatile boolean rumbleOn = true;
    private static volatile int steering = CLASSIC;
    private static volatile int deadZone = DEAD_ZONE_DEFAULT;
    private static volatile int sensitivity = 100;
    /** When a pad last pressed a key, System.nanoTime; 0 for never. */
    private static volatile long pressedNanos;
    /** The names of the bottom and top face buttons of the pad used last: A and Y, Cross and Triangle, B and X. */
    private static volatile String southName = "A";
    private static volatile String northName = "Y";
    private static volatile Gamepads running;

    private final Keys keys;
    private final List<Long> pads = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    /* each pad's bottom and top face buttons' names, read when it was opened */
    private final List<String> souths = new ArrayList<>();
    private final List<String> norths = new ArrayList<>();
    /* the stick's steering for all pads and each split-screen player, -1 (left) to 1, spread over the ticks */
    private final Pulse[] pulses = {new Pulse(), new Pulse(), new Pulse()};
    private int pulseTick = Integer.MIN_VALUE;
    /** The keys held, the arrow repeating and when it repeats next: for all pads, then for each split-screen player. */
    private final int[] held = new int[3];
    private final int[] repeatKey = new int[3];
    private final long[] repeatAtNanos = new long[3];
    /** Each pad's player as it was last read (see {@link Keys#playerOf}), for the shakes. */
    private volatile int[] padPlayers = new int[0];
    /* the next shake for all pads and for each split-screen player, set by any thread, played by the pads' own */
    private final float[] rumbleStrength = new float[3];
    private volatile boolean rumbleWanted;

    private Gamepads(Keys keys) {
        this.keys = keys;
    }

    /**
     * Starts reading the pads, unless they are turned off. Nothing happens
     * if SDL cannot start; the game is played with the keyboard as before.
     */
    static void start(Keys keys) {
        if (running != null) {
            return;
        }
        Gamepads g = new Gamepads(keys);
        running = g;
        Thread t = new Thread(g::run, "nfm-gamepads");
        t.setDaemon(true);
        t.start();
    }

    static void setOn(boolean value) {
        on = value;
    }

    static boolean isOn() {
        return on;
    }

    static void setRumble(boolean value) {
        rumbleOn = value;
    }

    static boolean isRumble() {
        return rumbleOn;
    }

    /** CLASSIC, LINEAR or PROGRESSIVE: how the left stick steers in a race. */
    static void setSteering(int value) {
        steering = Math.max(CLASSIC, Math.min(PROGRESSIVE, value));
    }

    static int steering() {
        return steering;
    }

    /** The stick's dead zone in a race, % of its travel. */
    static void setDeadZone(int percent) {
        deadZone = Math.max(DEAD_ZONE_MIN, Math.min(DEAD_ZONE_MAX, percent));
    }

    static int deadZone() {
        return deadZone;
    }

    /** How much steering a push gives, %: at 200 half the travel past the dead zone is the whole lock. */
    static void setSensitivity(int percent) {
        sensitivity = Math.max(SENSITIVITY_MIN, Math.min(SENSITIVITY_MAX, percent));
    }

    static int sensitivity() {
        return sensitivity;
    }

    /** "Classic", "Linear" or "Progressive". */
    static String steeringName(int value) {
        return switch (value) {
            case LINEAR -> "Linear";
            case PROGRESSIVE -> "Progressive";
            default -> "Classic";
        };
    }

    /** CLASSIC, LINEAR or PROGRESSIVE for its name, or -1. */
    static int steeringNamed(String name) {
        for (int v = CLASSIC; v <= PROGRESSIVE; v++) {
            if (steeringName(v).equalsIgnoreCase(name.trim())) {
                return v;
            }
        }
        return -1;
    }

    /**
     * How much a stick at {@code axis} (of 32767) steers, -1 (full left) to
     * 1: nothing inside the dead zone ({@code deadZonePercent} of its travel);
     * past it, the whole lock with Classic, else the share of the rest of the
     * travel (squared for Progressive, which is finer near the middle) times
     * the sensitivity.
     */
    static float stickSteer(int axis, int mode, int deadZonePercent, int sensitivityPercent) {
        float at = Math.min(1F, Math.abs(axis) / 32767F);
        float dead = deadZonePercent / 100F;
        if (at <= dead) {
            return 0F;
        }
        float steer = 1F;
        if (mode != CLASSIC) {
            float past = (at - dead) / (1F - dead);
            steer = Math.min(1F, (mode == PROGRESSIVE ? past * past : past) * sensitivityPercent / 100F);
        }
        return axis < 0 ? -steer : steer;
    }

    /**
     * A steering key held for a share of the race ticks, spread evenly: at
     * 0.5 every other tick, at 0.25 one tick in four, at 1 every tick. It
     * starts half way, so the first tick of a push past the middle turns at
     * once; a new side starts again.
     */
    static final class Pulse {
        private float carry;
        private int side;
        private boolean held;

        /** The next tick's key for steering {@code steer} (-1 to 1): -1 left, 1 right, 0 neither. */
        int next(float steer) {
            int now = steer < 0F ? -1 : steer > 0F ? 1 : 0;
            if (now != side) {
                side = now;
                carry = 0.5F;
            }
            float share = Math.abs(steer);
            if (share >= 0.999F) {
                held = true;
            } else {
                carry += share;
                held = carry >= 1F;
                if (held) {
                    carry -= 1F;
                }
            }
            return held ? side : 0;
        }

        /** The key it holds now: -1 left, 1 right, 0 neither. */
        int holds() {
            return held ? side : 0;
        }
    }

    /**
     * {@code text} as the screens show it: while a pad was used last (more
     * recently than the keyboard, {@code keyboardNanos}), the keys it names
     * become the pad's buttons, in round brackets: "[ Enter ]" is "( A )"
     * (or Cross, or B on a Nintendo pad), "[ K ]" its top face button.
     */
    static String prompt(String text, long keyboardNanos) {
        return on ? prompt(text, keyboardNanos, pressedNanos, southName, northName) : text;
    }

    /** {@link #prompt(String, long)} for a pad last pressed at {@code padNanos} (0 never) with these face buttons. */
    static String prompt(String text, long keyboardNanos, long padNanos, String south, String north) {
        if (padNanos == 0L || padNanos - keyboardNanos < 0 || text.indexOf('[') < 0 && !text.contains("Enter")
                && !text.contains("Keyboard")) {
            return text;
        }
        return text.replace("[ Enter ]", "( " + south + " )").replace("[ K ]", "( " + north + " )")
                .replace("Press Enter", "Press " + south)
                .replace("use Keyboard Arrows and Enter", "use the d-pad and " + south);
    }

    /** The pads connected now, by name; empty if none or they are not being read. */
    static List<String> connected() {
        Gamepads g = running;
        if (g == null) {
            return List.of();
        }
        synchronized (g.names) {
            return List.copyOf(g.names);
        }
    }

    /**
     * The player's car was hit with {@code force} (see
     * {@link RaceEvents#crash}): the pads shake, harder for harder hits.
     */
    static void hit(float force) {
        hit(-1, force);
    }

    /** A split-screen player's car was hit (see {@link #hit(float)}): that player's pads shake; -1 for every pad. */
    static void hit(int player, float force) {
        Gamepads g = running;
        if (g == null || !rumbleOn || !on) {
            return;
        }
        synchronized (g.rumbleStrength) {
            g.rumbleStrength[player + 1] = Math.max(g.rumbleStrength[player + 1], Math.min(1F, Math.abs(force) / 250F));
        }
        g.rumbleWanted = true;
    }

    private void run() {
        try {
            // the game's window is not SDL's, so SDL would otherwise think it never has the focus
            SDL_SetHint(SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
            if (!SDL_Init(SDL_INIT_GAMEPAD)) {
                HLogger.warn("Game controllers are not available: " + SDL_GetError());
                return;
            }
        } catch (Throwable ex) { // a missing or unloadable SDL3.dll
            HLogger.warn("Game controllers are not available: " + ex);
            return;
        }
        long testPad = Boolean.getBoolean("nfm.gamepad.test") ? attachTestPad() : 0L;
        openPresent();
        try (SDL_Event event = SDL_Event.calloc()) {
            while (true) {
                SDL_PumpEvents();
                while (SDL_PollEvent(event)) {
                    if (event.type() == SDL_EVENT_GAMEPAD_ADDED) {
                        open(event.gdevice().which());
                    } else if (event.type() == SDL_EVENT_GAMEPAD_REMOVED) {
                        close(event.gdevice().which());
                    }
                }
                if (testPad != 0L) {
                    driveTestPad(testPad);
                }
                SDL_UpdateGamepads();
                readPads(on && keys.focused());
                shake();
                Thread.sleep(POLL_MILLIS);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * For -Dnfm.gamepad.test: a pad made up inside SDL, which the game sees
     * as any other. In races it holds the right trigger and the stick to the
     * right, so a hidden smoke test shows the car driven by a pad; in the
     * menus it presses its d-pad when a test asks ({@link #holdTestDpad}).
     * The run then reads this pad only: a pad on the desk neither drives it
     * nor shakes.
     */
    private static long attachTestPad() {
        try (org.lwjgl.sdl.SDL_VirtualJoystickDesc desc = org.lwjgl.sdl.SDL_VirtualJoystickDesc.calloc()) {
            desc.version(desc.sizeof())
                    .name(TEST_PAD_NAME)
                    .type((short) SDL_JOYSTICK_TYPE_GAMEPAD)
                    .naxes((short) SDL_GAMEPAD_AXIS_COUNT)
                    .nbuttons((short) SDL_GAMEPAD_BUTTON_COUNT);
            int id = SDL_AttachVirtualJoystick(desc);
            long stick = id != 0 ? SDL_OpenJoystick(id) : 0L;
            HLogger.info("Test game controller " + (stick != 0L ? "attached" : "failed: " + SDL_GetError()));
            testPadId = stick != 0L ? id : 0;
            return stick;
        } catch (RuntimeException ex) {
            HLogger.warn("Test game controller failed: " + ex);
            return 0L;
        }
    }

    /* the test pad's name, which SDL keeps pointing at while the game runs */
    private static final java.nio.ByteBuffer TEST_PAD_NAME = org.lwjgl.system.MemoryUtil.memUTF8("NFM test pad");

    private void driveTestPad(long stick) {
        boolean racing = keys.racing();
        SDL_SetJoystickVirtualAxis(stick, SDL_GAMEPAD_AXIS_RIGHT_TRIGGER, racing ? Short.MAX_VALUE : 0);
        SDL_SetJoystickVirtualAxis(stick, SDL_GAMEPAD_AXIS_LEFTX, (short) (racing ? 20000 : 0));
        int held = testDpad;
        for (int button = SDL_GAMEPAD_BUTTON_DPAD_UP; button <= SDL_GAMEPAD_BUTTON_DPAD_RIGHT; button++) {
            SDL_SetJoystickVirtualButton(stick, button, button == held);
        }
        SDL_SetJoystickVirtualButton(stick, SDL_GAMEPAD_BUTTON_NORTH, held == SDL_GAMEPAD_BUTTON_NORTH);
    }

    /**
     * For a test run: the test pad holds its d-pad {@code "up"}, {@code "down"},
     * {@code "left"} or {@code "right"}, or its top face button
     * ({@code "time"}, K out of a race), or lets go ({@code null}). False
     * if there is no test pad to press (the run was not given
     * {@code -Dnfm.gamepad=on -Dnfm.gamepad.test=true}, or SDL could not make it).
     */
    static boolean holdTestDpad(String direction) {
        testDpad = direction == null ? -1 : switch (direction) {
            case "up" -> SDL_GAMEPAD_BUTTON_DPAD_UP;
            case "down" -> SDL_GAMEPAD_BUTTON_DPAD_DOWN;
            case "left" -> SDL_GAMEPAD_BUTTON_DPAD_LEFT;
            case "time" -> SDL_GAMEPAD_BUTTON_NORTH;
            default -> SDL_GAMEPAD_BUTTON_DPAD_RIGHT;
        };
        return testPadId != 0;
    }

    private void openPresent() {
        IntBuffer ids = SDL_GetGamepads();
        if (ids != null) {
            for (int i = 0; i < ids.remaining(); i++) {
                open(ids.get(i));
            }
        }
    }

    private void open(int id) {
        if (testPadId != 0 && id != testPadId) {
            return; // a run with the test pad reads that pad only
        }
        for (long pad : pads) {
            if (SDL_GetGamepadID(pad) == id) {
                return;
            }
        }
        long pad = SDL_OpenGamepad(id);
        if (pad == 0L) {
            HLogger.warn("Could not open a game controller: " + SDL_GetError());
            return;
        }
        String name = SDL_GetGamepadName(pad);
        name = name != null ? name : "Game controller";
        pads.add(pad);
        souths.add(label(SDL_GetGamepadButtonLabel(pad, SDL_GAMEPAD_BUTTON_SOUTH), "A"));
        norths.add(label(SDL_GetGamepadButtonLabel(pad, SDL_GAMEPAD_BUTTON_NORTH), "Y"));
        synchronized (names) {
            names.add(name);
        }
        HLogger.info("Game controller connected: " + name);
    }

    private void close(int id) {
        for (int i = 0; i < pads.size(); i++) {
            long pad = pads.get(i);
            if (SDL_GetGamepadID(pad) == id) {
                String name;
                synchronized (names) {
                    name = names.remove(i);
                }
                pads.remove(i);
                souths.remove(i);
                norths.remove(i);
                SDL_CloseGamepad(pad);
                HLogger.info("Game controller disconnected: " + name);
                return;
            }
        }
    }

    /**
     * Presses and releases what the pads hold now: every pad's keys together
     * outside split screen, each player's pads' keys for that player in it.
     */
    private void readPads(boolean focused) {
        int[] want = new int[3];
        float[] steer = new float[3];
        int[] players = new int[pads.size()];
        boolean racing = keys.racing();
        boolean byStick = racing && steering != CLASSIC && keys.driving();
        List<String> connected;
        synchronized (names) {
            connected = List.copyOf(names);
        }
        for (int i = 0; i < pads.size(); i++) {
            int player = i < connected.size() ? keys.playerOf(i, connected) : -1;
            players[i] = player;
            if (focused && player >= -1 && player <= 1) {
                long pad = pads.get(i);
                int keysNow = wanted(pad, racing, byStick);
                want[player + 1] |= keysNow;
                if (byStick) {
                    float s = stickSteer(SDL_GetGamepadAxis(pad, SDL_GAMEPAD_AXIS_LEFTX), steering, deadZone,
                            sensitivity);
                    if (Math.abs(s) > Math.abs(steer[player + 1])) {
                        steer[player + 1] = s;
                    }
                }
                if (keysNow != 0 && i < souths.size()) {
                    southName = souths.get(i);
                    northName = norths.get(i);
                }
            }
        }
        padPlayers = players;
        if (byStick) {
            // the stick's steering, decided once a race tick: what the game reads at its next tick
            int tick = keys.tick();
            boolean newTick = tick != pulseTick;
            pulseTick = tick;
            for (int slot = 0; slot < want.length; slot++) {
                Pulse p = pulses[slot];
                int side = newTick || (steer[slot] < 0F ? -1 : steer[slot] > 0F ? 1 : 0) != p.side
                        ? p.next(steer[slot]) : p.holds();
                if (side != 0 && (want[slot] & (bit(LEFT, true) | bit(RIGHT, true))) == 0) {
                    want[slot] |= bit(side < 0 ? LEFT : RIGHT, true);
                }
            }
        }
        for (int slot = 0; slot < want.length; slot++) {
            press(slot, want[slot]);
        }
    }

    /**
     * The keys a pad holds down now, one bit per entry of {@link #KEYS}; the
     * stick's steering left out if {@code byStick} (it is spread over the
     * ticks instead, see {@link Pulse}).
     */
    private int wanted(long pad, boolean racing, boolean byStick) {
        int want = 0;
        int x = SDL_GetGamepadAxis(pad, SDL_GAMEPAD_AXIS_LEFTX);
        int y = SDL_GetGamepadAxis(pad, SDL_GAMEPAD_AXIS_LEFTY);
        int zone = racing ? Math.round(deadZone * 32767F / 100F) : STICK_DEAD_ZONE;
        boolean left = !byStick && x < -zone || button(pad, SDL_GAMEPAD_BUTTON_DPAD_LEFT);
        boolean right = !byStick && x > zone || button(pad, SDL_GAMEPAD_BUTTON_DPAD_RIGHT);
        boolean dpadUp = button(pad, SDL_GAMEPAD_BUTTON_DPAD_UP);
        boolean dpadDown = button(pad, SDL_GAMEPAD_BUTTON_DPAD_DOWN);
        boolean a = button(pad, SDL_GAMEPAD_BUTTON_SOUTH);
        boolean start = button(pad, SDL_GAMEPAD_BUTTON_START);
        want |= bit(LEFT, left) | bit(RIGHT, right);
        if (racing) {
            boolean gas = SDL_GetGamepadAxis(pad, SDL_GAMEPAD_AXIS_RIGHT_TRIGGER) > TRIGGER_DEAD_ZONE;
            boolean brake = SDL_GetGamepadAxis(pad, SDL_GAMEPAD_AXIS_LEFT_TRIGGER) > TRIGGER_DEAD_ZONE;
            want |= bit(UP, gas || a || dpadUp)
                    | bit(DOWN, brake || button(pad, SDL_GAMEPAD_BUTTON_WEST) || dpadDown)
                    | bit(SPACE, button(pad, SDL_GAMEPAD_BUTTON_EAST))
                    | bit(LOOK_Z, button(pad, SDL_GAMEPAD_BUTTON_LEFT_SHOULDER))
                    | bit(LOOK_X, button(pad, SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER))
                    | bit(VIEW, button(pad, SDL_GAMEPAD_BUTTON_NORTH))
                    | bit(POWER, button(pad, SDL_GAMEPAD_BUTTON_RIGHT_STICK))
                    | bit(ENTER, start)
                    | bit(ESCAPE, button(pad, SDL_GAMEPAD_BUTTON_BACK));
        } else {
            want |= bit(UP, y < -STICK_DEAD_ZONE || dpadUp)
                    | bit(DOWN, y > STICK_DEAD_ZONE || dpadDown)
                    | bit(ENTER, a || start)
                    | bit(KEEP, button(pad, SDL_GAMEPAD_BUTTON_NORTH));
        }
        return want;
    }

    private static boolean button(long pad, int button) {
        return SDL_GetGamepadButton(pad, button);
    }

    /** A face button's name, as printed on the pad. */
    private static String label(int label, String otherwise) {
        if (label == SDL_GAMEPAD_BUTTON_LABEL_A) {
            return "A";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_B) {
            return "B";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_X) {
            return "X";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_Y) {
            return "Y";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_CROSS) {
            return "Cross";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_CIRCLE) {
            return "Circle";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_SQUARE) {
            return "Square";
        } else if (label == SDL_GAMEPAD_BUTTON_LABEL_TRIANGLE) {
            return "Triangle";
        }
        return otherwise;
    }

    private static int bit(int key, boolean down) {
        if (!down) {
            return 0;
        }
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i] == key) {
                return 1 << i;
            }
        }
        throw new IllegalArgumentException("key " + key);
    }

    /** A key for all pads (slot 0) or a split-screen player's (slot 1 or 2). */
    private void key(int slot, int code, boolean down) {
        if (slot == 0) {
            keys.key(code, down);
        } else {
            keys.keyFor(slot - 1, code, down);
        }
    }

    /** Releases the keys no longer held and presses the new ones; repeats a held menu arrow. */
    private void press(int slot, int want) {
        int changed = held[slot] ^ want;
        for (int i = 0; i < KEYS.length; i++) {
            int b = 1 << i;
            if ((changed & b) != 0 && (want & b) == 0) {
                key(slot, KEYS[i], false);
            }
        }
        long now = System.nanoTime();
        for (int i = 0; i < KEYS.length; i++) {
            int b = 1 << i;
            if ((changed & b) != 0 && (want & b) != 0) {
                key(slot, KEYS[i], true);
                pressedNanos = now;
                if (KEYS[i] >= UP && KEYS[i] <= RIGHT) {
                    repeatKey[slot] = KEYS[i];
                    repeatAtNanos[slot] = now + REPEAT_DELAY_MILLIS * 1_000_000L;
                }
            }
        }
        held[slot] = want;
        if (repeatKey[slot] != 0 && (want & bit(repeatKey[slot], true)) == 0) {
            repeatKey[slot] = 0;
        }
        if (repeatKey[slot] != 0 && !keys.racing() && now - repeatAtNanos[slot] >= 0) {
            key(slot, repeatKey[slot], true);
            repeatAtNanos[slot] = now + REPEAT_MILLIS * 1_000_000L;
        }
    }

    private void shake() {
        if (!rumbleWanted) {
            return;
        }
        rumbleWanted = false;
        float[] strength = new float[3];
        synchronized (rumbleStrength) {
            System.arraycopy(rumbleStrength, 0, strength, 0, 3);
            java.util.Arrays.fill(rumbleStrength, 0F);
        }
        int[] players = padPlayers;
        for (int i = 0; i < pads.size(); i++) {
            int player = i < players.length ? players[i] : -1;
            float s = strength[0];
            if (player == 0 || player == 1) {
                s = Math.max(s, strength[player + 1]);
            }
            if (s <= 0F) {
                continue;
            }
            short low = (short) Math.round(0xffff * s);
            short high = (short) Math.round(0xffff * s * 0.6F);
            int millis = 90 + Math.round(160 * s);
            SDL_RumbleGamepad(pads.get(i), low, high, millis);
        }
    }
}
