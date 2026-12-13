package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import fallk.logmaster.HLogger;
import nfm.lit.features.Canvas;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Feature;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.Features;
import nfm.lit.features.GameHooks;
import nfm.lit.features.RaceView;
import nfm.lit.features.StageAir;
import nfm.lit.features.Weather;
import nfm.lit.features.Wind;
import nfm.lit.features.helmetcam.HelmetCam;

/**
 * The weather (weather, "Rain and snow"): rain, rain with fog, or snow, in
 * every race while its switch says so. It changes the look and the sound
 * only ("Weather never changes how the cars drive"): it reads the race
 * through its copy and never writes it.
 * <p>
 * As a stage loads it greys or pales the stage's sky, light, fog and ground
 * ({@link Air}). In the race rain or snow falls through the world around
 * each player's camera ({@link Fall}), rain splashes on the ground, drops
 * sit on the screen and more of them close behind another car
 * ({@link Lens}), the wet lies as a sheen on the roads and the cars, snow
 * lies on them and gets deeper to a cap, and the rain, the rain on the
 * roof and the snow's wind are heard ({@link WeatherSounds}).
 * <p>
 * The sky and the fog are the stage's: they change with the next race when
 * the switch is turned during one; what falls follows the switch at once.
 */
public final class WeatherFeature implements Feature {

    public static final String ID = "weather";
    /** The one instance, in the extras' list. */
    public static final WeatherFeature FEATURE = new WeatherFeature();

    static final int PLAYERS = 2;
    /** What it queues: the fall by distance, the splashes, each player's screen. */
    static final int FALL_ITEMS = 0;
    static final int DRY_ITEM = 90;
    static final int SNOW_BED_ITEM = 93;
    static final int REFLECT_ITEM = 94;
    static final int SNOW_FIELD_ITEM = 95;
    static final int BOLT_ITEM = 96;
    static final int WASH_ITEM = 97;
    static final int SNOW_ROAD_ITEM = 98;
    static final int SPLASH_ITEM = 100;
    static final int LENS_ITEM = 101;
    /** The haze of each car's headlights and the halos of its tail lights (cars 0 to 89). */
    static final int HAZE_ITEMS = 110;
    static final int SPRAY_ITEMS = 200;
    static final int WIPER_ITEMS = 1200;
    static final int HELMET_WIPER_ITEM = 1300;
    static final int SNOW_CAR_ITEMS = 1400;
    static final int SNOW_HEAP_ITEMS = 1600;
    static final int SNOW_NOSE_ITEMS = 2000;
    static final int SNOW_BANK_ITEMS = 2600;
    static final int SNOW_PUFF_ITEMS = 3000;
    /** The rain's crowns on the cars, each site of each car its own item (RainLight.CROWN_CARS cars, SITES each). */
    static final int RAIN_CROWN_ITEMS = 5000;

    private static final float[] HELMET_SCREEN = new float[5];
    private static final float[] HELMET_X = new float[4];
    private static final float[] HELMET_Y = new float[4];
    private static final float[] HELMET_Z = new float[4];

    /**
     * Player {@code car}'s wipers as their helmet sees them, {@code sweep}
     * through their wipe, in the canvas's colour: for another extra whose
     * wipers run when it does not rain (the damage's electrics). Returns
     * the polygons drawn. Game thread only.
     */
    public static int helmetWipers(Canvas canvas, int car, float sweep) {
        return Wiping.helmetBlades(canvas, car, sweep, HELMET_SCREEN, HELMET_X, HELMET_Y, HELMET_Z);
    }

    /** How deep the snow lies when a race starts (of its cap), and the ticks of snowfall that bring it to the cap: four minutes. */
    static final float SNOW_START = 0.5F;
    static final int SNOW_FULL_TICKS = 19 * 240;
    /**
     * How much of a road's and a car's upward faces full snow hides (the
     * bed lies on the roads as it does beside them: "everywhere there is a
     * plain of snow"), and how much the wet of rain shows on them. In snow
     * as deep as the owner picked (2026-12-03) a road is packed snow from the
     * start ({@link #SNOW_ROADS_START} of it), all of it at the cap.
     */
    static final float SNOW_ON_ROADS = 0.95F;
    static final float SNOW_ROADS_START = 0.8F;
    static final float SNOW_ON_CARS = 0.38F;
    static final float WET_ON_ROADS = 0.2F;
    static final float WET_ON_CARS = 0.12F;
    /**
     * The snow the cover lays on a road's, a piece's and a car's upward faces:
     * the bed's own level snow ({@link SnowField#LEVEL} of the way from its
     * shade to its light), so a ramp's top is the same snow as the bed round
     * it (the old neutral white left a tan ramp's top a grey slab: "some
     * ramps", the owner, 2026-12-10).
     */
    static final int SNOW_COVER_RGB = Rgb.mix(SnowField.shade(SnowField.WHITE), SnowField.lit(SnowField.WHITE),
            SnowField.LEVEL);
    /** How much of each pixel the game's own dust covers in snow: powder seen through, not a solid white puff. */
    static final float SNOW_DUST = 0.5F;
    /**
     * What the weather makes of the stage's pieces where the cover does not
     * lie (sides, walls, steep faces) and of its far hills, so no stage keeps
     * a colour out of place in it (the owner, 2026-12-10: "some maps have a
     * sort of a background and terrain color which does not coincide well
     * with rain or like snow"): snow frosts the sides cold and turns the
     * hills nearly white; rain darkens and greys the hills and every face of
     * the pieces, as it does the ground ({@link Air#WET_GROUND}).
     */
    static final int SNOW_SIDES_RGB = 0xc4d2ea;
    static final float SNOW_SIDES = 0.8F;
    static final int SNOW_HILLS_RGB = 0xe2eaf6;
    static final float SNOW_HILLS = 0.9F;
    static final float RAIN_SIDES_DARK = 0.55F;
    static final float RAIN_SIDES = 0.3F;
    static final float RAIN_HILLS_DARK = 0.6F;
    static final float RAIN_HILLS = 0.5F;
    /** How far behind another car its spray still reaches the screen, units. */
    static final float TAIL_REACH = 1200F;

    final Air air = new Air();
    final Fall fall = new Fall();
    final Lens[] lens = {new Lens(), new Lens()};
    final Wet wet = new Wet();
    final DrySpots dry = new DrySpots();
    final Wiping wiping = new Wiping();
    final Snow snow = new Snow();
    final Gusts gusts = new Gusts();
    final Storm storm = new Storm();
    final Reflections reflections = new Reflections();
    final RainLight rainLight = new RainLight();

    /** The weather in the race being played. */
    int kind;
    private int players;
    private int tick;
    float depth;
    private int coveredAt = -1;
    private final float[] wind = new float[2];
    private final float[] camVX = new float[PLAYERS];
    private final float[] camVY = new float[PLAYERS];
    private final float[] camVZ = new float[PLAYERS];
    /** How close behind another car each player is, 0 to 1. */
    final float[] tail = new float[PLAYERS];
    /** Each player's last frame was drawn from the helmet of a closed car. */
    private final boolean[] inside = new boolean[PLAYERS];
    private int skyRgb;
    private float aspect = 16F / 9F;
    private float share = 1F;

    private WeatherFeature() {
    }

    /** A weather of its own, for the checks. */
    static WeatherFeature forCheck() {
        return new WeatherFeature();
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void air(int what, int[] c) {
        if (what == StageAir.BEGIN) {
            air.begin(FeatureSettings.get(ID));
            return;
        }
        if (what == StageAir.END) {
            snow.field.fogFrom(c[0]); // the snow's bed is drawn as far as the stage is
        }
        air.grade(what, c);
    }

    @Override
    public void raceStarted(RaceView race) {
        kind = FeatureSettings.get(ID);
        Features.hooks().shadowLift(-1, 0F); // the shadows on the ground until the snow says where they lie
        if (kind == Weather.DRY) {
            Weather.set(Weather.DRY);
            return;
        }
        players = Math.max(1, Math.min(PLAYERS, Math.min(race.humans, race.cars)));
        tick = race.tick;
        skyRgb = race.skyColor;
        Wind.of(race.seed, wind);
        boolean snow = kind == Weather.SNOW;
        gusts.start(race.seed);
        fall.start(race.seed, snow, wind[0], wind[1], race.skyColor, race.fogColor, gusts);
        fall.lights = rainLight;
        storm.start(race.seed, !snow, tick);
        for (int p = 0; p < PLAYERS; p++) {
            lens[p].reset(race.seed, p, snow);
            tail[p] = 0F;
            inside[p] = false;
        }
        rainLight.start(race);
        wiping.start(race); // in the snow as in the rain
        if (snow) {
            wet.spray.clear();
            this.snow.wind(wind[0], wind[1], gusts);
            this.snow.start(race);
            Weather.bed(this.snow.field::height); // where other extras' marks on the ground lie on the snow
        } else {
            wet.start(race, wind[0], wind[1]);
            reflections.start(race);
            this.snow.stop();
        }
        dry.start(race, snow);
        HLogger.info("[extras] weather: " + FeatureSettings.find(ID).name(kind) + " on stage " + race.stage
                + (snow ? ", " + this.snow.roads.banks + " pieces of bank along its roads" : ""));
        WeatherSounds.make();
        coveredAt = -1;
        depth = snowAt(tick);
        Weather.set(kind);
        cover(race);
    }

    /** How deep the snow lies {@code ticks} into a race: from {@link #SNOW_START} to 1 over {@link #SNOW_FULL_TICKS}, then no deeper. */
    static float snowAt(int ticks) {
        if (LOOK_DEPTH > 0F) {
            return LOOK_DEPTH;
        }
        return Math.min(1F, SNOW_START + (1F - SNOW_START) * Math.max(0, ticks) / SNOW_FULL_TICKS);
    }

    /**
     * For a look at the snow in a hidden test run's screenshots,
     * {@code -Dnfm.weather.depth=1} has it lie that deep from the race's
     * start ({@link #SNOW_START} to 1, as {@link #snowAt}); unset, it
     * deepens as the race goes.
     */
    private static final float LOOK_DEPTH = lookDepth(System.getProperty("nfm.weather.depth"));

    private static float lookDepth(String value) {
        try {
            return value == null ? 0F : Math.max(SNOW_START, Math.min(1F, Float.parseFloat(value.trim())));
        } catch (NumberFormatException e) {
            return 0F;
        }
    }

    /** What lies on the ground, the roads and the cars now: told to the game once a second, and when the weather changes. */
    private void cover(RaceView race) {
        GameHooks hooks = Features.hooks();
        if (kind == Weather.SNOW) {
            int second = tick / 19;
            if (second == coveredAt) {
                return;
            }
            coveredAt = second;
            // the stage's ground only if it was graded for snow as it loaded: its file's colour is known then
            int ground = air.kind == Weather.SNOW ? air.groundUnder(depth) : -1;
            if (ground >= 0) {
                hooks.ground(ground, air.patchesUnder(depth));
            }
            float lies = SNOW_ROADS_START + (1F - SNOW_ROADS_START) * depth;
            // the game lays the cover over colours already in the stage's light: at night the snow's white must be
            // dimmed as the bed is, or the roads and cars shine as by day where the bed leaves them bare (a crater)
            int white = race.lightsOn ? snow.field.inLight(SNOW_COVER_RGB) : SNOW_COVER_RGB;
            hooks.cover(white, SNOW_ON_ROADS * lies, SNOW_ON_CARS * lies);
            hooks.dust(SNOW_DUST);
            hooks.shadow(snow.field.shadow());
            hooks.grade(race.lightsOn ? snow.field.inLight(SNOW_SIDES_RGB) : SNOW_SIDES_RGB, SNOW_SIDES, 0F,
                    race.lightsOn ? snow.field.inLight(SNOW_HILLS_RGB) : SNOW_HILLS_RGB, SNOW_HILLS);
        } else if (coveredAt != -2) {
            coveredAt = -2;
            // the wet: a sheen of the sky on every upward face
            hooks.cover(Rgb.mix(race.skyColor, 0x000000, 0.2F), WET_ON_ROADS, WET_ON_CARS);
            hooks.dust(1F);
            hooks.shadow(-1);
            hooks.grade(Rgb.mix(race.skyColor, 0x000000, RAIN_SIDES_DARK), RAIN_SIDES, 1F,
                    Rgb.mix(race.skyColor, 0x000000, RAIN_HILLS_DARK), RAIN_HILLS);
        }
    }

    @Override
    public void afterTick(RaceView race) {
        int now = FeatureSettings.get(ID);
        if (now != kind && now != Weather.DRY) {
            raceStarted(race); // the switch went from one weather to another during the race
        }
        if (kind == Weather.DRY) {
            return;
        }
        tick = race.tick;
        depth = snowAt(tick);
        Weather.set(kind);
        cover(race);
        boolean snow = kind == Weather.SNOW;
        for (int p = 0; p < players && p < race.cars; p++) {
            camVX[p] = race.vx[p];
            camVY[p] = race.vy[p];
            camVZ[p] = race.vz[p];
            tail[p] = tailing(race, p);
            lens[p].tick(race.speedShare(p), tail[p], across(race, p, tick));
        }
        dry.tick(race);
        rainLight.tick(race);
        if (snow) {
            this.snow.tick(race, depth);
            GameHooks hooks = Features.hooks();
            for (int c = 0; c < race.cars; c++) {
                hooks.shadowLift(c, this.snow.shadowAbove(c)); // on the snow it stands on, not the ground under it
            }
            for (int p = 0; p < players && p < race.cars && p < this.snow.atScreen.length; p++) {
                lens[p].splash(this.snow.atScreen[p]); // a powerslide or a ram throws flakes at the screen
            }
        } else {
            wet.tick(race, lens, players);
            reflections.tick(race);
            storm.tick(race);
        }
        wiping.tick(race, lens, players, inside, aspect); // the blades wipe the drops, or the flakes, off the screen
        WeatherSounds.around(Features.hooks(), snow, race.speedShare(0), inside[0], gusts.at(tick));
        tyres(race);
    }

    /** A car's tyres are heard in full on the weather's ground from this speed over it, units a tick. */
    static final float ROLL_FULL = 150F;
    /** Each car's tyres on the wet road or in the snow after the last tick, 0 (still, or in the air) to 1. */
    private float[] rolls = new float[0];

    /** How each car's tyres roll on the weather's ground: by its speed over it, and by how many of its wheels touch it. */
    private void tyres(RaceView race) {
        if (rolls.length < race.cars) {
            rolls = new float[race.cars];
        }
        for (int c = 0; c < race.cars; c++) {
            int down = 0;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                int at = c * RaceView.WHEELS + w;
                down += at < race.contact.length && race.contact[at] ? 1 : 0;
            }
            rolls[c] = down / (float) RaceView.WHEELS * Math.min(1F, race.groundSpeed(c) / ROLL_FULL);
        }
    }

    /**
     * What the cars' tyres roll on, for the 3D sound: 0 nothing the weather
     * adds (the dry), 1 a wet road, 2 snow.
     */
    public int tyres() {
        return kind == Weather.DRY ? 0 : kind == Weather.SNOW ? 2 : 1;
    }

    /** How car {@code c}'s tyres roll on the weather's ground after the last tick, 0 (still, or in the air) to 1. */
    public float tyreRoll(int c) {
        return kind == Weather.DRY || c < 0 || c >= rolls.length ? 0F : rolls[c];
    }

    /**
     * How close behind another moving car player {@code p} drives: 0 with
     * none ahead within {@link #TAIL_REACH}, towards 1 right behind one.
     */
    static float tailing(RaceView race, int p) {
        double yaw = Math.toRadians(race.xz[p]);
        float fx = (float) -Math.sin(yaw);
        float fz = (float) Math.cos(yaw);
        float most = 0F;
        for (int c = 0; c < race.cars; c++) {
            if (c == p || !race.grounded[c] || race.wasted[c]) {
                continue;
            }
            float dx = race.x[c] - race.x[p];
            float dz = race.z[c] - race.z[p];
            float ahead = dx * fx + dz * fz;
            float aside = Math.abs(dx * fz - dz * fx);
            if (ahead < 60F || ahead > TAIL_REACH || aside > 0.4F * ahead + 90F) {
                continue;
            }
            float moving = Math.min(1F, race.groundSpeed(c) / 30F);
            most = Math.max(most, (1F - ahead / TAIL_REACH) * moving);
        }
        return most;
    }

    @Override
    public void raceEnded(RaceView race) {
        GameHooks hooks = Features.hooks();
        WeatherSounds.silence(hooks);
        hooks.cover(0, 0F, 0F);
        hooks.dust(1F);
        hooks.grade(0, 0F, 0F, 0, 0F);
        hooks.shadow(-1);
        hooks.shadowLift(-1, 0F);
        Weather.set(Weather.DRY);
        Weather.bed(null);
        kind = Weather.DRY;
        java.util.Arrays.fill(rolls, 0F);
        wiping.stop();
        snow.stop();
    }

    /**
     * A tick of a replay: the race stands at its last tick, but what falls goes on falling with the replay,
     * as it would have fallen (its pattern is the clock's), round a camera that is not the player's car (so
     * not streaked as if rushing with it). The tyres are not heard: a replay keeps the cars' places, not
     * their wheels on the ground. The race's next tick takes its own clock back.
     */
    @Override
    public void replayTick() {
        if (kind == Weather.DRY) {
            return;
        }
        tick++;
        java.util.Arrays.fill(camVX, 0F);
        java.util.Arrays.fill(camVY, 0F);
        java.util.Arrays.fill(camVZ, 0F);
        java.util.Arrays.fill(rolls, 0F);
    }

    /** In a replay the snow and rain fall on, and the rain splashes on the ground, with the replay's clock. */
    @Override
    public boolean movesInReplays(int item) {
        return item >= FALL_ITEMS && item < FALL_ITEMS + Fall.SHELLS || item == SPLASH_ITEM;
    }

    /* ------------------------------------------------------------ drawing */

    @Override
    public void queue(DrawQueue queue) {
        if (kind == Weather.DRY) {
            return;
        }
        int p = Math.max(0, Math.min(PLAYERS - 1, queue.player()));
        aspect = queue.aspect();
        share = queue.share();
        boolean helmet = HelmetCam.FEATURE.framing() == p;
        inside[p] = helmet && HelmetCam.FEATURE.closed(p);
        // first: the fall asks it where the lights catch what falls (and in the rain, crowns bounce off the cars)
        rainLight.queue(queue, RAIN_CROWN_ITEMS, kind != Weather.SNOW);
        rainLight.queueHaze(queue, HAZE_ITEMS);
        fall.queue(queue, tick, camVX[p], camVY[p], camVZ[p], FALL_ITEMS);
        // on the ground, in this order: the dry spots, the rain's splashes over them
        if (dry.any()) {
            queue.ground(DRY_ITEM);
        }
        if (kind != Weather.SNOW) {
            wet.queue(queue, SPRAY_ITEMS);
            reflections.queue(queue, REFLECT_ITEM);
            queue.ground(SPLASH_ITEM);
            storm.queue(queue, BOLT_ITEM, WASH_ITEM, FeatureSettings.on("flash"));
        } else {
            snow.queue(queue, SNOW_FIELD_ITEM, SNOW_ROAD_ITEM, SNOW_HEAP_ITEMS, SNOW_CAR_ITEMS, SNOW_PUFF_ITEMS,
                    SNOW_BED_ITEM, SNOW_NOSE_ITEMS, SNOW_BANK_ITEMS);
        }
        if (lens[p].count > 0) {
            if (helmet) {
                // on the windscreen: over the player's own bonnet, under the car's inside drawn from the helmet
                queue.afterFirst(p, LENS_ITEM + p);
            } else {
                queue.at(queue.eyeX(), queue.eyeY(), queue.eyeZ(), LENS_ITEM + p); // nearest of all: over everything
            }
        }
        // after the screen's drops: the blades pass over them (in the snow as in the rain)
        wiping.queue(queue, WIPER_ITEMS, helmet ? p : -1, HELMET_WIPER_ITEM);
    }

    @Override
    public void draw(Canvas canvas, int item) {
        if (item >= FALL_ITEMS && item < FALL_ITEMS + Fall.SHELLS) {
            fall.draw(canvas, item - FALL_ITEMS);
        } else if (item >= HAZE_ITEMS && item < SPRAY_ITEMS) {
            rainLight.drawHaze(canvas, item - HAZE_ITEMS);
        } else if (item == SPLASH_ITEM) {
            fall.splashes(canvas);
        } else if (item == DRY_ITEM) {
            dry.draw(canvas);
        } else if (item >= SPRAY_ITEMS && item < SPRAY_ITEMS + Wet.SPRAY) {
            wet.drawSpray(canvas, item - SPRAY_ITEMS);
        } else if (item == SNOW_BED_ITEM) {
            snow.bed.drawGround(canvas);
        } else if (item == SNOW_FIELD_ITEM) {
            snow.drawField(canvas);
        } else if (item == SNOW_ROAD_ITEM) {
            snow.roads.drawLayer(canvas);
        } else if (item == REFLECT_ITEM) {
            reflections.draw(canvas);
        } else if (item == BOLT_ITEM) {
            storm.drawBolt(canvas);
        } else if (item == WASH_ITEM) {
            storm.drawWash(canvas);
        } else if (item >= RAIN_CROWN_ITEMS) {
            int crown = item - RAIN_CROWN_ITEMS;
            rainLight.drawCrown(canvas, crown / RainLight.SITES, crown % RainLight.SITES, skyRgb);
        } else if (item >= SNOW_PUFF_ITEMS) {
            snow.drawPuff(canvas, item - SNOW_PUFF_ITEMS);
        } else if (item >= SNOW_BANK_ITEMS) {
            snow.roads.drawBank(canvas, item - SNOW_BANK_ITEMS);
        } else if (item >= SNOW_NOSE_ITEMS) {
            snow.bed.drawAbout(canvas, item - SNOW_NOSE_ITEMS);
        } else if (item >= SNOW_HEAP_ITEMS) {
            snow.drawHeap(canvas, item - SNOW_HEAP_ITEMS);
        } else if (item >= SNOW_CAR_ITEMS) {
            snow.drawCar(canvas, item - SNOW_CAR_ITEMS);
        } else if (item >= HELMET_WIPER_ITEM && item < HELMET_WIPER_ITEM + PLAYERS) {
            wiping.drawHelmet(canvas, item - HELMET_WIPER_ITEM, share);
        } else if (item >= WIPER_ITEMS && item < HELMET_WIPER_ITEM) {
            wiping.draw(canvas, item - WIPER_ITEMS, share);
        } else if (item >= LENS_ITEM && item < LENS_ITEM + PLAYERS) {
            lens[item - LENS_ITEM].draw(canvas, aspect, Rgb.mix(skyRgb, 0xffffff, 0.55F),
                    Rgb.mix(skyRgb, 0xffffff, 0.92F), Rgb.mix(skyRgb, 0x000000, 0.6F));
        }
    }

    private final float[] across = new float[2];

    /**
     * How hard the wind blows across player {@code p}'s screen, -1 to 1 (to
     * their left or right as their car points), for the drops running on it:
     * the gust's strength along its way, taken across the car.
     */
    private float across(RaceView race, int p, int tick) {
        gusts.way(tick, wind[0], wind[1], across);
        float len = (float) Math.sqrt(across[0] * across[0] + across[1] * across[1]);
        if (len < 1e-6F) {
            return 0F;
        }
        double yaw = Math.toRadians(race.xz[p]);
        // the car's right in the world (toWorld of (1, 0, 0) with the car level)
        float rightX = (float) Math.cos(yaw);
        float rightZ = (float) Math.sin(yaw);
        return gusts.at(tick) * (across[0] * rightX + across[1] * rightZ) / len;
    }
}
