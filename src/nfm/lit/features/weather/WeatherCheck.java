package nfm.lit.features.weather;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

import nfm.lit.features.ExtrasCheck;

import java.util.HashSet;
import java.util.Set;

import nfm.lit.features.helmetcam.HelmetCam;
import nfm.lit.features.Wipers;
import nfm.lit.features.CarShape;
import nfm.lit.features.CheckCanvas;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Rgb;
import nfm.lit.features.Explosions;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.Features;
import nfm.lit.features.GameHooks;
import nfm.lit.features.RaceView;
import nfm.lit.features.StageAir;
import nfm.lit.features.Weather;

/**
 * The weather's checks (weather, "Rain and snow", "Weather never changes
 * how the cars drive", "Wipers and droplets in the rain", "Snow gets
 * deeper during the race"): a made-up race in each weather, looked at
 * through a canvas that counts what is drawn, with the game's hooks
 * replaced by ones that note what the weather asks of them.
 * <p>
 * That a recorded race ends the same in every weather is proven by the
 * recorded races themselves, replayed with the weather on
 * ({@code cloud/check.sh looks}, which plays them in snow, and again with
 * {@code -Dnfm.weather=rain}).
 */
public final class WeatherCheck {

    private static final String F = "weather";

    /** What the weather asked of the game. */
    private static final class Asked implements GameHooks {
        final String[] bed = new String[6];
        final float[] bedGain = new float[6];
        int beds;
        int ground = -1;
        int grounds;
        int coverRgb;
        float coverRoads;
        float coverCars;
        boolean threeD = true;

        @Override
        public boolean sound3d() {
            return threeD;
        }

        @Override
        public void bed(int slot, String clip, float gain, float pitch) {
            bed[slot] = gain > 0F ? clip : null;
            bedGain[slot] = clip == null ? 0F : gain;
            beds++;
        }

        @Override
        public void ground(int rgb, int patches) {
            ground = rgb;
            grounds++;
        }

        @Override
        public void cover(int rgb, float roads, float cars) {
            coverRgb = rgb;
            coverRoads = roads;
            coverCars = cars;
        }

        int sidesRgb;
        float sides;
        int hillsRgb;
        float hills;
        float tops;

        @Override
        public void grade(int sidesRgb, float sides, float tops, int hillsRgb, float hills) {
            this.sidesRgb = sidesRgb;
            this.sides = sides;
            this.tops = tops;
            this.hillsRgb = hillsRgb;
            this.hills = hills;
        }
    }

    private RaceView v;
    /** The next races' cars have a windscreen (and so wipers); else they are empty shapes. */
    private boolean glassCars;
    /** The next races' cars have an open back behind the cab and wheels, and this model's name; null for the usual. */
    private String backCars;
    /** The back cars stand as low as a car can, 4 units: in snow at its cap their floor is in the bed. */
    private boolean lowCars;
    /** The back cars' bodies set 30 lower, their bonnet 11 over the ground (lower than the snow at its cap). */
    private boolean sunkCars;
    /** The next races are on a night stage: the cars' lamps are lit. */
    private boolean night;
    private WeatherFeature weather;
    private Asked asked;
    private final CheckCanvas canvas = new CheckCanvas();

    private WeatherCheck() {
    }

    public static void run() {
        int saved = FeatureSettings.get(WeatherFeature.ID);
        WeatherCheck c = new WeatherCheck();
        try {
            c.eachWeather();
            c.theAir();
            c.throughTheWorld();
            c.neverAtTheEye();
            c.splashes();
            c.fallsOnInReplays();
            c.dropsOnTheScreen();
            c.streaksOnTheScreen();
            c.dropsGoInFits();
            c.lightEnoughToRace();
            c.snowGetsDeeper();
            c.weatherGrades();
            c.heard();
            c.tyresHeard();
            c.smokeInRain();
            c.spray();
            c.puddles();
            c.theGrid();
            c.cellsWithoutGarbage();
            c.trenchesCutAnywhere();
            c.trenchWallsBetweenTicks();
            c.trenchBesideATileLetGo();
            c.capLetsAFarTileGo();
            c.wipers();
            c.wipersFromTheHelmet();
            c.snowTrailsAndHeaps();
            c.snowUnderARoof();
            c.snowOnTheCars();
            c.snowCleared();
            c.gusts();
            c.windCarriesTheSnow();
            c.snowAtSpeed();
            c.rainAtSpeed();
            c.storm();
            c.wetRoad();
            c.litFall();
            c.crownsOnTheCar();
            c.noCarFavoured();
            c.playerLitAsAlone();
            c.lampsThatLight();
            c.lightInTheAir();
            ExtrasCheck.waiting(F, "the owner signs off the rain in the lights", "the owner drives a night race in"
                    + " the rain (stage 10 or 14) and says whether the haze along the beams, the red halos and the fine"
                    + " streaks look right");
            c.beamFades();
            c.faintByDay();
            c.bedAnywhere();
            c.everyCarPresses();
            c.snowField();
            c.windWaves();
            c.deepAcrossTheMap();
            c.keptAsWideAsTheFocus();
            c.snowOverRaisedRoad();
            c.trenchRunsOnToARaisedRoad();
            c.trench();
            c.keepsUpAndFlattens();
            c.lidOverAnOldTrench();
            c.lidGoesWithASlidingCar();
            c.deepFromTheStart();
            c.carInTheSnow();
            c.onTheSnow();
            c.banksAndRoads();
            c.manyBanks();
            c.carShapes();
            c.bedDeepens();
            c.drifts();
            c.sculptedDrifts();
            c.acrossARoad();
            c.carMould();
            c.deformQualities();
            c.thumps();
            c.snowAboutTheCars();
            c.onlyALook();
        } finally {
            FeatureSettings.set(WeatherFeature.ID, saved);
            Features.setHooks(new GameHooks() {
            });
        }
    }

    /** A race of two cars on flat ground in weather {@code kind}, loaded as a stage of a blue day would be. */
    private void start(int kind) {
        FeatureSettings.set(WeatherFeature.ID, kind);
        asked = new Asked();
        Features.setHooks(asked);
        weather = WeatherFeature.forCheck();
        // every lamp whole unless a check breaks some (not realism's, whatever its last race left), and the
        // brake lamps lit while the car brakes, as Damage and heat draws them
        weather.rainLight.lamps = (car, rear) -> true;
        weather.rainLight.brakeLamps = car -> v.braking(car);
        load(weather, 0, 0, 0);
        v = new RaceView();
        v.fit(2);
        v.cars = 2;
        v.humans = 1;
        v.seed = 11L;
        v.skyColor = 0x9fb4c8;
        v.fogColor = 0xb0bcc8;
        v.groundColor = 0xd6caae;
        v.lightsOn = night;
        for (int c = 0; c < 2; c++) {
            v.x[c] = 0F;
            v.y[c] = 220F;
            v.z[c] = c * 6000F; // the other car far ahead: clear air
            v.topSpeed[c] = 200F;
            v.grounded[c] = true;
            if (glassCars) {
                v.shape[c] = glassCar();
                v.modelName[c] = "check";
            }
            if (backCars != null) {
                v.shape[c] = backCar();
                v.modelName[c] = backCars;
                if (sunkCars) {
                    CarShape sunk = v.shape[c];
                    for (int k = 0; k < sunk.y.length; k++) {
                        sunk.y[k] += 30F;
                    }
                    sunk.minY += 30F;
                    sunk.maxY += 30F;
                }
                if (lowCars) {
                    java.util.Arrays.fill(v.shape[c].wheelRadius, 1F);
                }
            }
        }
        Weather.raceStarts(); // as the game does: no crater of another race is left to fill
        weather.raceStarted(v);
    }

    /* what the stage's file says of its air, and what the weather made of it */
    private final int[] snap = new int[5];
    private final int[] sky = new int[5];
    private final int[] ground = new int[5];
    private final int[] fog = new int[5];
    private final int[] fade = new int[5];
    private final int[] density = new int[5];

    /** A stage like the game's first loads: its air goes through {@code w} as its file is read. */
    private void load(WeatherFeature w, int snapRed, int snapGreen, int snapBlue) {
        w.air(StageAir.BEGIN, new int[5]);
        set(snap, snapRed, snapGreen, snapBlue);
        w.air(StageAir.SNAP, snap);
        set(sky, 205, 230, 255);
        w.air(StageAir.SKY, sky);
        set(fog, 185, 214, 247);
        w.air(StageAir.FOG, fog);
        set(ground, 214, 202, 174);
        w.air(StageAir.GROUND, ground);
        set(fade, 8000, 0, 0);
        w.air(StageAir.FADE, fade);
        set(density, 8, 0, 0);
        w.air(StageAir.DENSITY, density);
        w.air(StageAir.END, new int[5]);
    }

    /**
     * A closed car for the wipers: 40 wide, 100 long, a bonnet ahead of a
     * sloped windscreen that narrows towards the roof, side windows, a roof.
     */
    private static CarShape glassCar() {
        float[][] polys = {
            {-18, -12, 16, 18, -12, 16, 18, -12, 50, -18, -12, 50}, // the bonnet
            {-16, -12, 15, 16, -12, 15, 13, -24, -2, -13, -24, -2}, // the windscreen
            {-13, -24, -2, 13, -24, -2, 13, -24, -30, -13, -24, -30}, // the roof
            {-19, -22, -4, -19, -22, -28, -19, -13, -28, -19, -13, -4}, // the side windows
            {19, -22, -4, 19, -22, -28, 19, -13, -28, 19, -13, -4},
            {-20, -12, -50, -20, -12, 50, -20, -2, 50, -20, -2, -50}, // the sides
            {20, -12, -50, 20, -12, 50, 20, -2, 50, 20, -2, -50},
        };
        boolean[] glass = {false, true, false, true, true, false, false};
        CarShape s = new CarShape();
        s.fit(polys.length, polys.length * 4);
        s.minX = s.minY = s.minZ = Float.MAX_VALUE;
        s.maxX = s.maxY = s.maxZ = -Float.MAX_VALUE;
        int at = 0;
        for (int i = 0; i < polys.length; i++) {
            s.first[i] = at;
            s.count[i] = 4;
            s.rgb[i] = glass[i] ? 0x9fb4c8 : 0xc03020;
            s.glass[i] = glass[i];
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

    /** The closed car with a level panel behind its cab (an open back) and four wheels of radius 8. */
    private static CarShape backCar() {
        CarShape g = glassCar();
        CarShape s = new CarShape();
        s.fit(g.planes + 1, (g.planes + 1) * 4);
        System.arraycopy(g.first, 0, s.first, 0, g.planes);
        System.arraycopy(g.count, 0, s.count, 0, g.planes);
        System.arraycopy(g.rgb, 0, s.rgb, 0, g.planes);
        System.arraycopy(g.glass, 0, s.glass, 0, g.planes);
        System.arraycopy(g.x, 0, s.x, 0, g.planes * 4);
        System.arraycopy(g.y, 0, s.y, 0, g.planes * 4);
        System.arraycopy(g.z, 0, s.z, 0, g.planes * 4);
        java.util.Arrays.fill(s.wheel, -1);
        int i = g.planes;
        float[] bed = {-15, -14, -30, 15, -14, -30, 15, -14, -48, -15, -14, -48};
        s.first[i] = i * 4;
        s.count[i] = 4;
        s.rgb[i] = 0x969696;
        for (int k = 0; k < 4; k++) {
            s.x[i * 4 + k] = bed[k * 3];
            s.y[i * 4 + k] = bed[k * 3 + 1];
            s.z[i * 4 + k] = bed[k * 3 + 2];
        }
        s.minX = g.minX;
        s.maxX = g.maxX;
        s.minY = g.minY;
        s.maxY = g.maxY;
        s.minZ = g.minZ;
        s.maxZ = g.maxZ;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            s.hubX[w] = (w & 1) == 0 ? -20F : 20F;
            s.hubY[w] = 0F;
            s.hubZ[w] = w < 2 ? 35F : -35F;
            s.wheelRadius[w] = 8F;
            s.wheelHalfWidth[w] = 2F;
        }
        return s;
    }

    private static void set(int[] c, int a, int b, int d) {
        c[0] = a;
        c[1] = b;
        c[2] = d;
    }

    private void ticks(int count) {
        for (int t = 0; t < count; t++) {
            v.tick++;
            weather.afterTick(v);
        }
    }

    /** Everything the weather draws in a frame of player 0's, the eye at {@code (x, y, z)} turned {@code yaw}, tilted {@code pitch}. */
    private int frame(float x, float y, float z, float yaw, float pitch) {
        return frame(x, y, z, yaw, pitch, 0, Integer.MAX_VALUE);
    }

    /** As {@link #frame(float, float, float, float, float)}, drawing only the weather's items {@code from} to before {@code to}. */
    private int frame(float x, float y, float z, float yaw, float pitch, int from, int to) {
        return frame(x, y, z, yaw, pitch, from, to, 16F / 9F, Float.NaN);
    }

    /** As {@link #frame(float, float, float, float, float, int, int)}, in a picture of shape {@code aspect} reaching {@code reach} aside ({@link DrawQueue#reach}, unless NaN). */
    private int frame(float x, float y, float z, float yaw, float pitch, int from, int to, float aspect, float reach) {
        DrawQueue queue = new DrawQueue();
        queue.begin(x, y, z, v.tick);
        queue.view(0, yaw, pitch, aspect);
        if (!Float.isNaN(reach)) {
            queue.reach(reach);
        }
        queue.owner(0);
        weather.queue(queue);
        queue.sort();
        canvas.reset();
        DrawQueue.Drawer drawer = (f, item) -> {
            if (item >= from && item < to) {
                weather.draw(canvas, item);
            }
        };
        queue.before(Integer.MAX_VALUE, false, drawer);
        for (int c = 0; c < v.cars; c++) {
            queue.after(c, drawer);
        }
        queue.end(drawer);
        return canvas.polygons;
    }

    /** Rain falls in rain, with nearer, thicker fog when set; snow in snow; nothing in the dry. */
    private void eachWeather() {
        start(Weather.RAIN);
        ticks(5);
        frame(0F, 100F, -400F, 0F, 0F);
        int rain = weather.fall.shown;
        int rainFade = fade[0];
        int rainDensity = density[0];
        check(F, "rain falls in a race in the rain", rain >= 150 && canvas.moving >= rain,
                rain + " drops in the picture, " + canvas.moving + " moving polygons");
        start(Weather.RAIN_FOG);
        ticks(5);
        frame(0F, 100F, -400F, 0F, 0F);
        check(F, "with fog set the rain's fog starts nearer and is thicker",
                weather.fall.shown >= 150 && fade[0] < rainFade / 2 && density[0] < rainDensity
                        && rainFade < 8000,
                "fog from " + fade[0] + " (rain alone " + rainFade + ", the stage 8000), density " + density[0]
                        + " (rain alone " + rainDensity + ", the stage 8)");
        start(Weather.SNOW);
        ticks(5);
        frame(0F, 100F, -400F, 0F, 0F);
        int snow = weather.fall.shown;
        check(F, "snow falls in a race in the snow", snow >= 150 && Weather.snowing() && !Weather.raining(),
                snow + " flakes in the picture");
        start(Weather.DRY);
        ticks(5);
        int dry = frame(0F, 100F, -400F, 0F, 0F);
        check(F, "nothing falls in the dry", dry == 0 && Weather.kind() == Weather.DRY && asked.beds == 0,
                dry + " polygons, " + asked.beds + " sounds asked for");
    }

    private static float lum(int[] c) {
        return (c[0] * 3 + c[1] * 6 + c[2]) / 10F;
    }

    private static int spread(int[] c) {
        return Math.max(c[0], Math.max(c[1], c[2])) - Math.min(c[0], Math.min(c[1], c[2]));
    }

    /** Rain greys and darkens the stage's sky and light; snow pales it and whitens the ground; a night stays a night. */
    private void theAir() {
        start(Weather.RAIN);
        boolean grey = spread(sky) < 50 / 2 && lum(sky) < 228F * 0.85F && snap[0] < 0 && lum(ground) < 201F;
        float rainSky = lum(sky);
        check(F, "rain: a grey, darker sky, duller light, darker ground", grey,
                "sky " + sky[0] + "," + sky[1] + "," + sky[2] + " (the stage 205,230,255), light " + snap[0] + ","
                        + snap[1] + "," + snap[2] + ", ground " + ground[0] + "," + ground[1] + "," + ground[2]);
        start(Weather.SNOW);
        boolean pale = spread(sky) < 50 / 2 && lum(sky) > rainSky + 30F && lum(ground) > 201F + 15F
                && spread(ground) < 40 - 10;
        check(F, "snow: a pale sky and ground part snow already", pale,
                "sky " + sky[0] + "," + sky[1] + "," + sky[2] + ", ground " + ground[0] + "," + ground[1] + ","
                        + ground[2] + " (the stage 214,202,174)");
        // a night stage: its light stays as dark, less the rain's dulling
        FeatureSettings.set(WeatherFeature.ID, Weather.RAIN);
        WeatherFeature night = WeatherFeature.forCheck();
        load(night, -50, -65, 0);
        check(F, "a night stays a night in the rain", snap[0] <= -50 && snap[1] <= -65 && snap[2] <= 0,
                "light " + snap[0] + "," + snap[1] + "," + snap[2] + " (the stage -50,-65,0)");
    }

    /** The low ends of the drops kept by the canvas, rounded to whole units. */
    private Set<Long> lowEnds() {
        Set<Long> ends = new HashSet<>();
        for (float[] c : canvas.kept) {
            if (c.length != 12) {
                continue;
            }
            long x = Math.round((c[0] + c[3]) / 2F);
            long y = Math.round((c[1] + c[4]) / 2F);
            long z = Math.round((c[2] + c[5]) / 2F);
            ends.add(x * 73856093L ^ y * 19349663L ^ z * 83492791L);
        }
        return ends;
    }

    /** The drops have places in the world: seen from a step aside they are the same drops; a replay rains the same. */
    private void throughTheWorld() {
        start(Weather.RAIN);
        ticks(40);
        canvas.keeping = true;
        frame(0F, 100F, -400F, 0F, 0F);
        Set<Long> here = lowEnds();
        frame(60F, 100F, -380F, 0F, 0F);
        Set<Long> aside = lowEnds();
        int same = 0;
        for (Long end : here) {
            same += aside.contains(end) ? 1 : 0;
        }
        check(F, "the rain is in the world: from a step aside most drops are where they were",
                here.size() >= 150 && same >= here.size() * 0.6F,
                same + " of " + here.size() + " drops seen again from 60 aside");
        // the same race again, and the next tick
        start(Weather.RAIN);
        ticks(40);
        frame(0F, 100F, -400F, 0F, 0F);
        Set<Long> again = lowEnds();
        ticks(1);
        frame(0F, 100F, -400F, 0F, 0F);
        Set<Long> later = lowEnds();
        int kept = 0;
        for (Long end : again) {
            kept += later.contains(end) ? 1 : 0;
        }
        canvas.keeping = false;
        check(F, "a race replayed rains the same, and the rain falls", again.equals(here) && kept < again.size() / 10,
                (again.equals(here) ? "the same drops" : "other drops") + " in the same race again; " + kept + " of "
                        + again.size() + " still where they were a tick later");
    }

    /**
     * In the rain and the snow every car with a windscreen wipes it, the
     * blades staying on the glass, thick enough to be seen (the owner,
     * 2026-12-10: "add back windscreen wiper that was visible on car
     * previously"); not in the dry.
     */
    private void wipers() {
        glassCars = true;
        start(Weather.RAIN);
        int fitted = weather.wiping.fitted;
        Wipers w = weather.wiping.of(0);
        float least = 1F;
        float most = 0F;
        boolean onGlass = w.has;
        float[] uv = new float[2];
        for (int t = 0; t < Wipers.CYCLE; t++) {
            ticks(1);
            float sweep = weather.wiping.sweep(0);
            least = Math.min(least, sweep);
            most = Math.max(most, sweep);
            for (int k = 0; k < 2 && w.has; k++) {
                w.end(k, sweep, uv);
                onGlass &= w.covers(uv[0], uv[1]);
            }
        }
        // from ahead of the first car, looking back at its windscreen; the other car's faces away
        canvas.keeping = true;
        frame(0F, 150F, 400F, 180F, 0F);
        canvas.keeping = false;
        int rain = canvas.onCar;
        // how wide a blade is drawn: the narrower side of each four-cornered polygon in the blades' colour
        float widest = 0F;
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (c.length == 12 && canvas.keptColor.get(j) == Wipers.RGB) {
                float a = (float) Math.sqrt(sq(c[3] - c[0]) + sq(c[4] - c[1]) + sq(c[5] - c[2]));
                float b = (float) Math.sqrt(sq(c[6] - c[3]) + sq(c[7] - c[4]) + sq(c[8] - c[5]));
                widest = Math.max(widest, Math.min(a, b));
            }
        }
        float before = 2F * Math.max(0.35F, 0.03F * w.length);
        float apart = Math.abs(weather.wiping.sweep(0) - weather.wiping.sweep(1));
        start(Weather.SNOW);
        int snowFitted = weather.wiping.fitted;
        float snowLeast = 1F;
        float snowMost = 0F;
        for (int t = 0; t < Wipers.CYCLE; t++) {
            ticks(1);
            snowLeast = Math.min(snowLeast, weather.wiping.sweep(0));
            snowMost = Math.max(snowMost, weather.wiping.sweep(0));
        }
        frame(0F, 150F, 400F, 180F, 0F);
        int snow = canvas.onCar;
        start(Weather.DRY);
        ticks(3);
        frame(0F, 150F, 400F, 180F, 0F);
        int dry = canvas.onCar;
        glassCars = false;
        start(Weather.RAIN);
        int open = weather.wiping.fitted;
        check(F, "the wipers work in the rain and the snow, thick enough to be seen", fitted == 2 && rain == 4
                && least < 0.05F && most > 0.95F && onGlass && apart > 0.05F && snowFitted == 2 && snow == 4
                && snowLeast < 0.05F && snowMost > 0.95F && widest >= 2F * before && dry == 0 && open == 0,
                fitted + " of 2 closed cars have wipers, " + rain + " polygons on the car seen from ahead (two blades,"
                        + " two arms); through a wipe the blades go from " + n(least) + " to " + n(most)
                        + " of the way up, their ends " + (onGlass ? "on" : "off") + " the glass; the two cars "
                        + n(apart) + " apart; a blade " + n(widest) + " wide (" + n(before) + " before); in snow "
                        + snowFitted + " cars wipe, " + snow + " polygons, from " + n(snowLeast) + " to "
                        + n(snowMost) + "; " + dry + " in the dry; " + open + " cars without glass have wipers");
        ExtrasCheck.waiting(F, "the owner signs off the wipers", "the owner looks at their car and the others in the"
                + " rain and in the snow and says whether the wipers are seen as before");
    }

    private static float sq(float v) {
        return v * v;
    }

    /** From the helmet of a closed car the player's wipers sweep the windscreen beyond the dashboard and wipe the drops off the screen. */
    private void wipersFromTheHelmet() {
        glassCars = true;
        // from the chase view first: the same rain on the screen, nothing wiping it
        start(Weather.RAIN);
        int outside = 0;
        for (int t = 0; t < 120; t++) {
            ticks(1);
            frame(0F, 100F, -400F, 0F, 0F);
            outside += weather.lens[0].count;
        }
        start(Weather.RAIN);
        HelmetCam helmet = HelmetCam.FEATURE;
        helmet.raceStarted(v);
        helmet.drawingFor(0);
        float[] screen = new float[5];
        boolean closed = helmet.windscreen(0, screen);
        int inside = 0;
        int polygons = 0;
        float nearest = Float.MAX_VALUE;
        float highest = Float.MAX_VALUE;
        for (int t = 0; t < 120; t++) {
            ticks(1);
            canvas.keeping = true;
            frame(v.x[0], v.y[0] - 20F, v.z[0], 0F, 0F);
            canvas.keeping = false;
            inside += weather.lens[0].count;
            polygons = Math.max(polygons, canvas.onCar);
            for (int j = 0; j < canvas.kept.size(); j++) {
                float[] c = canvas.kept.get(j);
                if (canvas.keptColor.get(j) != Wipers.RGB) {
                    continue; // not a blade
                }
                for (int i = 0; i + 2 < c.length; i += 3) {
                    nearest = Math.min(nearest, c[i + 2] - screen[2]);
                    highest = Math.min(highest, (c[i + 1] - screen[1]) / Math.max(1F, c[i + 2] - screen[2]));
                }
            }
        }
        int wiped = weather.wiping.wiped;
        int heard = weather.wiping.heard;
        // and in the snow: the blades clear the flakes that settled on the screen
        start(Weather.SNOW);
        helmet.raceStarted(v);
        helmet.drawingFor(0);
        int snowPolygons = 0;
        for (int t = 0; t < 120; t++) {
            ticks(1);
            weather.lens[0].splash(1);
            frame(v.x[0], v.y[0] - 20F, v.z[0], 0F, 0F);
            snowPolygons = Math.max(snowPolygons, canvas.onCar);
        }
        int flakesWiped = weather.wiping.wiped;
        helmet.drawingFor(-1);
        helmet.raceEnded(v);
        glassCars = false;
        check(F, "from the helmet in the snow the wipers clear the flakes off the screen", snowPolygons == 4
                && flakesWiped >= 3, snowPolygons + " polygons of the blades under the car's inside, " + flakesWiped
                        + " flakes wiped off in 120 ticks");
        check(F, "from the helmet the wipers clear the screen", closed && polygons == 4 && nearest >= 86F
                && highest >= HelmetCam.GLASS_TOP && wiped >= 3 && inside < outside * 0.95F && heard >= 4,
                polygons + " polygons under the car's inside, the nearest " + n(nearest) + " ahead of the eyes (the"
                        + " inside's parts are at least 86), reaching up to slope " + n(highest) + " (the roof's edge "
                        + n(HelmetCam.GLASS_TOP) + "); in 120 ticks " + wiped + " drops wiped off, " + inside
                        + " drop-ticks on the screen against " + outside + " from outside; " + heard
                        + " wipes heard");
    }

    /** The wheels leave trails in the snow that the snowfall fills in; a drift piles snow at the outside of the slide, on the ground only. */
    private void snowTrailsAndHeaps() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true);
        }
        int tiles = snow.press.tiles();
        // the left rear wheel's way, 600 back, and the middle between the ruts (the check's car has no body)
        float rx = v.x[0] - 40F;
        float rz = v.z[0] - 600F;
        float bed = snow.field.height(rx, rz);
        float rut = topAt(snow, rx, rz);
        float between = topAt(snow, v.x[0], rz) - snow.field.height(v.x[0], rz);
        frame(0F, 100F, v.z[0] - 500F, 0F, 0F);
        int drawn = snow.press.drawnTiles;
        lift();
        ticks(19 * 10);
        float later = topAt(snow, rx, rz);
        ticks(Snow.RUT_FILLS);
        float filled = topAt(snow, rx, rz);
        int tilesFilled = snow.press.tiles();
        // the same in the air, and in the rain
        start(Weather.SNOW);
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, false);
        }
        int air = weather.snow.press.tiles();
        start(Weather.RAIN);
        for (int t = 0; t < 30; t++) {
            v.vx[0] = 14F;
            v.x[0] += 14F;
            drive(40F, 12F, true);
        }
        int rain = weather.snow.press.tiles() + weather.snow.heaps;
        v.vx[0] = 0F;
        check(F, "wheels press ruts in the snow that stay and fill in", tiles > 0 && drawn > 0 && rut <= bed * 0.3F
                && Math.abs(between) < 0.01F && later > rut && later < (rut + bed) / 2F
                && Math.abs(filled - bed) < 0.01F && tilesFilled == 0 && air == 0 && rain == 0,
                tiles + " tiles pressed in 30 ticks' driving, " + drawn + " drawn; a rut's floor " + n(rut)
                        + " up in a bed " + n(bed) + " up (" + n(deep) + " deep), the snow between the ruts " + n(between)
                        + " from the bed; " + n(later) + " up ten seconds later, " + n(filled) + " once the snowfall"
                        + " has filled it (" + Snow.RUT_FILLS / 19 + " s), " + tilesFilled + " tiles left; " + air
                        + " tiles from a car in the air, " + rain + " tiles and heaps in the rain");
        // a slide to the right: the snow pushed aside heaps more outside it, a little hill
        start(Weather.SNOW);
        snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 40; t++) {
            v.vx[0] = 14F;
            v.x[0] += 14F;
            drive(40F, 12F, true);
        }
        v.vx[0] = 0F;
        float z = v.z[0] - 400F;
        float mid = v.x[0] - 400F * 14F / 40F;
        float out = 0F;
        float in = 0F;
        for (float x = mid - 200F; x <= mid + 200F; x += 1F) {
            float up = topAt(snow, x, z) - snow.field.height(x, z);
            if (x > mid + 45F) {
                out = Math.max(out, up);
            } else if (x < mid - 45F) {
                in = Math.max(in, up);
            }
        }
        frame(v.x[0] - 400F, 60F, v.z[0] - 900F, 0F, 0F);
        int faces = snow.press.drawnFaces;
        check(F, "a drift piles a little hill outside its path", out >= 2F && out >= in * 1.4F
                && out <= deep * SnowPress.HEAP_MOST + 0.01F && faces > 0,
                "a slide of 40 ticks to the right: the snow beside its ruts " + n(out) + " high outside the slide, "
                        + n(in) + " inside it, at most a third of the depth (" + n(deep * SnowPress.HEAP_MOST)
                        + "); " + faces + " faces of pressed snow drawn");
    }

    /** How high the snow's top stands over the ground at {@code (x, z)}: the bed, pressed or heaped. */
    private static float topAt(Snow snow, float x, float z) {
        return snow.press.top(x, z, snow.field.height(x, z));
    }

    /** Car 0 off the ground: it presses nothing more while the snow falls. */
    private void lift() {
        v.grounded[0] = false;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.contact[w] = false;
        }
    }

    /** A car on its roof for a tick, sliding {@code speed} along z. */
    private void roofSlide(float speed) {
        v.capsized[0] = true;
        v.xy[0] = 180;
        v.vz[0] = speed;
        v.z[0] += speed;
        v.y[0] = 230F;
        v.grounded[0] = false;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.contact[w] = false;
        }
        ticks(1);
    }

    /** A car sliding on its roof pushes snow along and leaves a heap where it stops. */
    private void snowUnderARoof() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        for (int t = 0; t < 40; t++) {
            roofSlide(30F);
        }
        float pushed = snow.pushed[0];
        int during = snow.heaps;
        frame(-300F, 100F, v.z[0] - 300F, 45F, 0F);
        int moving = snow.drawnPushed;
        roofSlide(0F);
        int left = snow.heaps;
        float[] h = new float[5];
        boolean there = snow.heapAt(0, h) && Math.abs(h[0] - v.x[0]) < 60F && Math.abs(h[2] - v.z[0]) < 90F;
        frame(-300F, 100F, v.z[0] - 300F, 45F, 0F);
        int still = snow.drawnHeaps;
        v.capsized[0] = false;
        v.xy[0] = 0;
        // on its wheels the same way: nothing pushed
        start(Weather.SNOW);
        for (int t = 0; t < 40; t++) {
            drive(30F, 0F, true);
        }
        float upright = weather.snow.pushed[0];
        check(F, "a car on its roof pushes snow along and leaves a heap", pushed > 0.5F && during == 0 && moving >= 4
                && left == 1 && there && h[3] >= 40F && still == 1 && snow.heard >= 1 && upright == 0F,
                "after 40 ticks sliding on its roof it has pushed up " + n(pushed) + " of a full heap, drawn moving"
                        + " with it (" + moving + " polygons); where it stops " + left + " heap is left, "
                        + n(h[3]) + " wide and " + n(h[4]) + " high, " + (there ? "at" : "away from")
                        + " the car, and is heard; on its wheels it pushes " + n(upright));
    }

    /** Snow packs into the wheel arches and into an open back; a ram shakes it off, a hard landing knocks it out. */
    private void snowOnTheCars() {
        backCars = "drmonster";
        start(Weather.SNOW);
        Snow snow = weather.snow;
        float atStart = snow.trunk[0];
        for (int t = 0; t < 19 * 35; t++) {
            drive(40F, 0F, true);
        }
        float arch = snow.arch[0];
        float trunk = snow.trunk[0];
        // from behind the car, to its left
        frame(v.x[0] - 300F, 100F, v.z[0] - 300F, 45F, 0F);
        int onCar = canvas.onCar;
        int flewBefore = snow.thrown;
        v.rams = 1;
        v.ramCar[0] = 1;
        v.ramOther[0] = 0;
        v.ramPush[0] = 8F;
        ticks(1);
        v.rams = 0;
        float archRammed = snow.arch[0];
        float trunkRammed = snow.trunk[0];
        int flew = snow.thrown - flewBefore;
        for (int t = 0; t < 20; t++) {
            v.airTicks[0] = t + 1;
            drive(40F, 0F, false);
        }
        int heapsBefore = snow.heaps;
        v.airTicks[0] = 0;
        drive(40F, 0F, true);
        float trunkLanded = snow.trunk[0];
        float archLanded = snow.arch[0];
        int lumps = snow.lumps;
        int heapsAfter = snow.heaps;
        int heard = snow.heard;
        // any other car has no back that fills
        backCars = "check";
        start(Weather.SNOW);
        float other = weather.snow.trunk[0];
        backCars = null;
        check(F, "snow sits in the wheel arches", arch > 0.95F && onCar >= 2,
                "after 35 s of driving the arches are " + n(arch) + " full; " + onCar
                        + " polygons of snow on the car seen from behind its left (two arches and the back's heap)");
        check(F, "a hard landing knocks the snow out of an open back, a ram shakes it off", atStart > 0.3F
                && trunk > 0.95F && onCar >= 5 && archRammed < arch * 0.5F && trunkRammed < trunk * 0.7F && flew >= 3
                && trunkLanded < 0.05F && archLanded < archRammed && lumps >= 2 && heapsAfter > heapsBefore
                && heard >= 1 && other < 0F,
                "DR Monstaa's back " + n(atStart) + " full at the start, " + n(trunk) + " after 35 s; a ram leaves "
                        + n(trunkRammed) + " in it and " + n(archRammed) + " in the arches, " + flew
                        + " puffs fly off; a landing after 20 ticks in the air leaves " + n(trunkLanded) + ", "
                        + lumps + " lumps on the ground (" + heapsBefore + " heaps before, " + heapsAfter
                        + " after), heard; a car of another model " + (other < 0F ? "has no such back" : "fills too"));
    }

    /**
     * An explosion throws the snow round it into heaps at the blast's edge
     * and leaves the ground white; nothing bares it, nor does a burning car
     * melt the snow (the owner, 2026-12-02, picked "Remove them").
     */
    private void snowCleared() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        for (int t = 0; t < 40; t++) {
            v.vx[0] = 14F;
            v.x[0] += 14F;
            drive(40F, 12F, true);
        }
        v.vx[0] = 0F;
        float bx = v.x[0] - 100F;
        float bz = v.z[0] - 300F;
        float reach = Snow.BLAST_THROWS;
        snow.heap(bx + 40F, 250F, bz, 30F, 9F); // a heap a slide left
        int insideBefore = snow.heapsBetween(bx, bz, 0F, reach * 0.8F);
        int rutsBefore = pressedWithin(snow, bx, bz, reach * 0.7F);
        int flewBefore = snow.thrown;
        Weather.blast(bx, 250F, bz, 1F);
        ticks(1);
        int insideAfter = snow.heapsBetween(bx, bz, 0F, reach * 0.8F);
        int ring = snow.heapsBetween(bx, bz, reach * 0.8F, reach * 1.2F);
        int rutsAfter = pressedWithin(snow, bx, bz, reach * 0.7F);
        int flew = snow.thrown - flewBefore;
        // snow can lie there again at once: nothing keeps the ground bare
        int heapsNow = snow.heaps;
        snow.heap(bx + 30F, 250F, bz, 20F, 7F);
        boolean lies = snow.heaps == heapsNow + 1;
        // the other car burns beside a heap, and the heap stays
        snow.heap(v.x[1] + 60F, 250F, v.z[1], 30F, 9F);
        int byFire = snow.heapsBetween(v.x[1], v.z[1], 0F, 150F);
        v.wasted[1] = true;
        ticks(19 * 15);
        int byFireLater = snow.heapsBetween(v.x[1], v.z[1], 0F, 150F);
        v.wasted[1] = false;
        check(F, "an explosion throws the snow into heaps round it, and nothing bares the ground", insideBefore >= 1
                && insideAfter == 0 && ring >= Snow.BLAST_HEAPS - 2 && rutsBefore > 0 && rutsAfter == 0 && flew >= 10
                && lies
                && byFire >= 1 && byFireLater == byFire,
                "a blast on the trail: " + insideBefore + " heaps inside it before, " + insideAfter + " after, " + ring
                        + " heaps ringing it, " + rutsBefore + " places pressed in it before and " + rutsAfter + " after, "
                        + flew + " puffs thrown out; snow " + (lies ? "lies" : "does not lie")
                        + " on the blast's ground at once; beside a car burning 15 s, " + byFire + " heaps before and "
                        + byFireLater + " after");
    }

    /** How many places every 10 units within {@code r} of {@code (x, z)} have the snow pressed below the bed. */
    private static int pressedWithin(Snow snow, float x, float z, float r) {
        int pressed = 0;
        for (float dx = -r; dx <= r; dx += 10F) {
            for (float dz = -r; dz <= r; dz += 10F) {
                if (dx * dx + dz * dz < r * r && topAt(snow, x + dx, z + dz) < snow.field.height(x + dx, z + dz) - 1F) {
                    pressed++;
                }
            }
        }
        return pressed;
    }

    /** Nothing falls so near the eye that the game would leave it out, whichever way the camera looks and moves. */
    private void neverAtTheEye() {
        float nearest = Float.MAX_VALUE;
        int frames = 0;
        float[] look = new float[9];
        for (int kind = Weather.RAIN; kind <= Weather.SNOW; kind += 2) {
            start(kind);
            canvas.keeping = true;
            for (int k = 0; k < 60; k++) {
                // the player's car, which the camera follows, at every speed and heading, climbing and falling
                v.vx[0] = (k % 7 - 3) * 25F;
                v.vz[0] = (k % 5 - 2) * 40F;
                v.vy[0] = (k % 3 - 1) * 30F;
                ticks(1);
                float yaw = k * 37F;
                float pitch = (k % 9 - 4) * 12F;
                float ex = k * 130F;
                float ey = 240F - (k % 6) * 150F;
                float ez = -k * 90F;
                // what falls only: the bed lies on the ground, where the game leaves out what reaches the eye, and the
                // powder a car throws up is drawn among the cars' polygons
                frame(ex, ey, ez, yaw, pitch, WeatherFeature.FALL_ITEMS, WeatherFeature.FALL_ITEMS + Fall.SHELLS);
                DrawQueue q = new DrawQueue();
                q.view(0, yaw, pitch, 16F / 9F);
                q.look(look);
                for (float[] c : canvas.kept) {
                    for (int i = 0; i + 2 < c.length; i += 3) {
                        float d = (c[i] - ex) * look[0] + (c[i + 1] - ey) * look[1] + (c[i + 2] - ez) * look[2];
                        nearest = Math.min(nearest, d);
                    }
                }
                frames++;
            }
            canvas.keeping = false;
        }
        // a flake sways up to 9 units each way along x and z about its line: 12.7 at most towards the eye
        check(F, "nothing falls at the eye", nearest >= Fall.NEAR - 13F,
                "the nearest corner " + n(nearest) + " ahead in " + frames + " frames (the game leaves out a polygon"
                        + " nearer than 10)");
    }

    /**
     * In a replay (the instant replay, the highlight as the race ends) the race stands at its last tick but the
     * snow falls on with the replay: after three of its ticks the flakes are where the race's would be three
     * ticks on, round a camera that is not the player's car; only the fall and the splashes keep moving.
     */
    private void fallsOnInReplays() {
        float[] raced = snowAt(33);
        start(Weather.SNOW);
        v.tick = 29;
        v.vx[0] = 60F; // the player's car drove on: the replay's camera is not it
        ticks(1);
        float[] stood = snowFrame();
        for (int k = 0; k < 3; k++) {
            weather.replayTick();
        }
        float[] replayed = snowFrame();
        float off = raced.length == replayed.length ? 0F : Float.MAX_VALUE;
        int moved = 0;
        for (int i = 0; i + 2 < replayed.length && off < Float.MAX_VALUE; i += 3) {
            off = Math.max(off, Math.abs(replayed[i + 1] - raced[i + 1]));
            moved += i + 2 < stood.length && Math.abs(replayed[i + 1] - stood[i + 1]) < 0.5F ? 0 : 1;
        }
        boolean only = weather.movesInReplays(WeatherFeature.FALL_ITEMS)
                && weather.movesInReplays(WeatherFeature.FALL_ITEMS + Fall.SHELLS - 1)
                && weather.movesInReplays(WeatherFeature.SPLASH_ITEM) && !weather.movesInReplays(WeatherFeature.LENS_ITEM)
                && !weather.movesInReplays(WeatherFeature.SNOW_BED_ITEM)
                && !weather.movesInReplays(WeatherFeature.RAIN_CROWN_ITEMS);
        check(F, "in a replay the snow falls on as in the race", replayed.length > 30 && off < 0.01F
                && moved > replayed.length / 6 && only, replayed.length / 3 + " flakes three replay ticks on, "
                        + n(off) + " off where the race's would be (" + raced.length / 3 + "), " + moved
                        + " moved on from the race's last tick; the fall and splashes alone on the replay's clock "
                        + only);
    }

    /** Rain splashes on the flat ground; snow does not. */
    private void splashes() {
        start(Weather.RAIN);
        ticks(30);
        canvas.keeping = true;
        frame(0F, 100F, -400F, 0F, 10F);
        int rain = weather.fall.splashed;
        float lowest = -Float.MAX_VALUE;
        for (float[] c : canvas.kept) {
            if (c.length == 18) { // a splash's ring
                for (int i = 1; i < c.length; i += 3) {
                    lowest = Math.max(lowest, c[i]);
                }
            }
        }
        canvas.keeping = false;
        start(Weather.SNOW);
        ticks(30);
        frame(0F, 100F, -400F, 0F, 10F);
        check(F, "rain splashes on the ground", rain >= 15 && Math.abs(lowest - Fall.GROUND) < 2F
                && weather.fall.splashed == 0,
                rain + " splashes in the picture, at height " + n(lowest) + " (the ground 250); "
                        + weather.fall.splashed + " in snow");
    }

    /** Drops sit on the screen in the rain, more of them close behind another car. */
    private void dropsOnTheScreen() {
        start(Weather.RAIN);
        v.speed[0] = 120F;
        ticks(200);
        int clear = weather.lens[0].count;
        frame(0F, 100F, -400F, 0F, 0F);
        int drawn = canvas.onScreen;
        float covered = canvas.screenArea;
        // now right behind the other car, both moving
        v.z[1] = 350F;
        v.vz[1] = 40F;
        ticks(200);
        int behind = weather.lens[0].count;
        float tail = weather.tail[0];
        // and beside it: no spray reaches the screen
        v.x[1] = 900F;
        ticks(1);
        float beside = weather.tail[0];
        check(F, "drops sit on the screen in the rain", clear >= 8 && drawn >= clear && covered > 0.001F
                && covered < 0.12F,
                clear + " drops, " + drawn + " polygons covering " + n(covered * 100F) + "% of the picture");
        check(F, "more drops close behind another car", behind >= clear * 1.5F && tail > 0.5F && beside == 0F,
                behind + " drops behind a car 350 ahead, " + clear + " in clear air; beside it none of its spray");
        start(Weather.DRY);
        ticks(100);
        check(F, "no drops in the dry", weather.lens[0].count == 0, weather.lens[0].count + " drops");
    }

    /**
     * Rain runs down the screen in streaks (the owner, 2026-12-10: "enhance
     * rain streaks on the screen (viewport)"): standing still the running
     * drops leave streaks behind them, running down; at speed more of them
     * run, faster and outwards from the middle; a wiper's pass clears the
     * streaks it crosses.
     */
    private void streaksOnTheScreen() {
        float aspect = 16F / 9F;
        float[] rest = streaks(0F, aspect);
        float[] fast = streaks(1F, aspect);
        Lens lens = new Lens();
        lens.reset(11L, 0, false);
        for (int t = 0; t < 190; t++) {
            lens.tick(0.5F, 0F);
        }
        int streaked = 0;
        for (int i = 0; i < Lens.MAX; i++) {
            streaked += lens.runner(i) && lens.trail(i) > 0 ? 1 : 0;
        }
        // two blades' whole sweeps, from their pivots low on the picture
        lens.wipe(0.25F, 1.02F, 1.2F, 0F, 180F, aspect);
        lens.wipe(0.75F, 1.02F, 1.2F, 0F, 180F, aspect);
        int left = 0;
        for (int i = 0; i < Lens.MAX; i++) {
            left += lens.runner(i) && lens.trail(i) > 0 ? 1 : 0;
        }
        check(F, "rain runs down the screen in streaks, more and faster at speed, cleared by the wipers",
                rest[0] >= 3F && rest[1] >= 4F && rest[2] >= 0.9F && fast[0] > rest[0] && fast[3] > rest[3] * 1.5F
                        && fast[4] >= 0.8F && streaked > 0 && left == 0,
                "standing: " + n(rest[0]) + " runners, their streaks " + n(rest[1]) + " drop widths long, "
                        + n(rest[2] * 100F) + "% running down; flat out: " + n(fast[0]) + " runners, "
                        + n(fast[3] / Math.max(1e-6F, rest[3])) + " times as fast, " + n(fast[4] * 100F)
                        + "% outwards from the middle; " + streaked + " streaks before a wipe across them, " + left
                        + " after");
        ExtrasCheck.waiting(F, "the owner signs off the streaks on the screen", "the owner drives a race in the rain"
                + " and says whether the streaks on the screen read as rain running off glass");
    }

    /**
     * A running drop goes in fits on the glass, and its streak is a faint film, not a bright line (the owner,
     * 2026-12-10: the rain streaks on the screen "dont look the best").
     */
    private void dropsGoInFits() {
        Lens lens = new Lens();
        lens.reset(7L, 0, false);
        int slow = 0;
        int fast = 0;
        for (int t = 0; t < 190; t++) {
            lens.tick(0.3F, 0F);
            for (int i = 0; i < Lens.MAX; i++) {
                if (lens.runner(i) && lens.trail(i) > 0) {
                    float pace = Math.abs(lens.vy(i));
                    slow += pace < 0.004F ? 1 : 0;
                    fast += pace >= 0.004F ? 1 : 0;
                }
            }
        }
        check(F, "a drop runs on the screen in fits, its streak a faint film", slow > 0 && fast > slow
                && Lens.FILM <= 0.2F && Lens.BEADS <= 0.35F,
                "running drop-ticks caught creeping " + slow + ", sliding " + fast + "; the film covers " + n(Lens.FILM)
                        + " of its pixels, the beads " + n(Lens.BEADS));
    }

    /**
     * Rain, snow and the lights stay light enough to race in (the owner, 2026-12-10: "the game is so barely visible
     * with rain. Its too heavy. same with headlights effect"), against what they were on 2026-12-10 before it.
     */
    private void lightEnoughToRace() {
        float drop = Fall.DROP_COVER * 1.3F;
        float flake = Fall.FLAKE_COVER;
        boolean ok = drop <= 0.45F && flake <= 0.65F && Fall.LIT_COVERS <= 3F && Fall.LIT_GLOW <= 0.4F
                && RainLight.HAZE <= 0.08F && RainLight.HALO_COVER <= 0.25F
                && Air.RAIN_FADE >= 0.85F
                && Air.SNOW_FADE >= 0.8F && Lens.RAIN_RATE + Lens.RAIN_SPEED_RATE <= 0.75F;
        check(F, "rain, snow and the lights stay light enough to race in", ok,
                "a near drop covers at most " + n(drop) + " of its pixels (0.70 before), a near flake " + n(flake)
                        + " (0.95), the lit ones " + n(Fall.LIT_COVERS) + " more for their light (7), glowing "
                        + n(Fall.LIT_GLOW) + " (0.8); the beams' haze " + n(RainLight.HAZE) + " (0.16), tail halos "
                        + n(RainLight.HALO_COVER) + " (0.42); the fog starts at "
                        + n(Air.RAIN_FADE) + " of the stage's in rain (0.7), " + n(Air.SNOW_FADE) + " in snow (0.6);"
                        + " drops land on the screen " + n(Lens.RAIN_RATE + Lens.RAIN_SPEED_RATE) + " a tick at"
                        + " full speed (1.0)");
        ExtrasCheck.waiting(F, "the owner signs off the lighter rain, snow and lights", "the owner drives a race in"
                + " the rain by day and at night, and one in the snow, and says whether the race reads clearly now");
    }

    /**
     * Ten seconds of rain on the screen at {@code speed}: the runners (on
     * average a tick over the last five seconds), their streaks' length in
     * drop widths, the share running down, their speed, the share running
     * outwards from the middle.
     */
    private static float[] streaks(float speed, float aspect) {
        Lens lens = new Lens();
        lens.reset(7L, 0, false);
        float runners = 0F;
        float length = 0F;
        int lengths = 0;
        int down = 0;
        int moving = 0;
        float pace = 0F;
        int out = 0;
        int sideways = 0;
        for (int t = 0; t < 190; t++) {
            lens.tick(speed, 0F);
            if (t < 95) {
                continue;
            }
            for (int i = 0; i < Lens.MAX; i++) {
                if (!lens.runner(i)) {
                    continue;
                }
                runners++;
                float vx = lens.vx(i) * aspect;
                float vy = lens.vy(i);
                if (lens.trail(i) == Lens.TRAIL) {
                    length += lens.streak(i, aspect) / (2F * lens.size(i));
                    lengths++;
                }
                moving++;
                pace += (float) Math.hypot(vx, vy);
                down += vy > 0F && Math.abs(vx) < vy ? 1 : 0;
                float off = lens.x(i) - 0.5F;
                if (Math.abs(off) > 0.15F) {
                    sideways++;
                    out += Math.signum(off) == Math.signum(vx) ? 1 : 0;
                }
            }
        }
        return new float[] {runners / 95F, lengths > 0 ? length / lengths : 0F, moving > 0 ? down / (float) moving : 0F,
            moving > 0 ? pace / moving : 0F, sideways > 0 ? out / (float) sideways : 0F};
    }

    /** Snow gets deeper as the race goes on, to a cap: on the ground and on the roads. */
    private void snowGetsDeeper() {
        start(Weather.SNOW);
        ticks(1);
        float first = weather.depth;
        int groundFirst = asked.ground;
        float roadsFirst = asked.coverRoads;
        ticks(19 * 120);
        float middle = weather.depth;
        ticks(19 * 120);
        float full = weather.depth;
        int groundFull = asked.ground;
        float roadsFull = asked.coverRoads;
        ticks(19 * 240);
        float after = weather.depth;
        // (a quarter of a metre of snow at the start hides nearly all the ground: it whitens only a little more)
        boolean whiter = lumOf(groundFull) > lumOf(groundFirst) + 1F && roadsFull > roadsFirst + 0.05F;
        check(F, "snow gets deeper during the race and stops at its cap",
                first < middle && middle < full && full == 1F && after == 1F && asked.ground == groundFull && whiter
                        && asked.coverRoads <= 0.95F,
                "depth " + n(first) + " at the start, " + n(middle) + " after 2 min, " + n(full) + " after 4, "
                        + n(after) + " after 8; the ground " + hex(groundFirst) + " then " + hex(groundFull)
                        + ", snow over " + n(roadsFirst * 100F) + "% then " + n(roadsFull * 100F) + "% of a road");
    }

    /**
     * The stage's far hills and its pieces' sides suit the weather: a warm
     * hill (the game's own orange-brown) and a tan piece's side, as the
     * weather asks the game to grade them, in snow and in rain.
     */
    private void weatherGrades() {
        int hill = 0x804700; // the game's hills: 170 red, 95 green, no blue, at three quarters' shade
        int side = 0xbea06e; // a tan piece's side
        start(Weather.SNOW);
        ticks(20);
        int snowHill = Rgb.mix(hill, asked.hillsRgb, asked.hills);
        int snowSide = Rgb.mix(side, asked.sidesRgb, asked.sides);
        boolean snowy = far(snowHill, 0xffffff) < far(snowHill, hill) && blueOver(snowHill) > 0
                && blueOver(snowSide) > blueOver(side) + 30;
        start(Weather.RAIN);
        ticks(20);
        int rainHill = Rgb.mix(hill, asked.hillsRgb, asked.hills);
        int rainSide = Rgb.mix(side, asked.sidesRgb, asked.sides);
        boolean wet = lumOf(rainHill) < lumOf(hill) && lumOf(rainSide) < lumOf(side)
                && chroma(rainHill) < chroma(hill) && chroma(rainSide) < chroma(side) && asked.tops == 1F;
        weather.raceEnded(v);
        boolean dry = asked.sides == 0F && asked.hills == 0F;
        // a sandy stage's ground as the rain grades it while the stage loads: wet earth, darker and duller
        Air air = new Air();
        air.begin(Weather.RAIN);
        int[] sand = {200, 180, 120};
        air.grade(nfm.lit.features.StageAir.GROUND, sand);
        int sandy = 0xc8b478;
        int wetSand = sand[0] << 16 | sand[1] << 8 | sand[2];
        wet &= lumOf(wetSand) < lumOf(sandy) * 0.85F && chroma(wetSand) < chroma(sandy) * 0.7F;
        check(F, "the far hills, the ground and the pieces' sides suit the weather: snowy in snow, darker and greyer in rain",
                snowy && wet && dry,
                "a hill " + hex(hill) + " is " + hex(snowHill) + " in snow, " + hex(rainHill) + " in rain; a tan side "
                        + hex(side) + " is " + hex(snowSide) + " in snow, " + hex(rainSide) + " in rain (its top too);"
                        + " sandy ground " + hex(sandy) + " is " + hex(wetSand) + " in rain; dry: "
                        + n(asked.sides) + ", " + n(asked.hills));
    }

    /** How far apart two colours are (red, green and blue). */
    private static float far(int a, int b) {
        float r = (a >> 16 & 0xff) - (b >> 16 & 0xff);
        float g = (a >> 8 & 0xff) - (b >> 8 & 0xff);
        float l = (a & 0xff) - (b & 0xff);
        return (float) Math.sqrt(r * r + g * g + l * l);
    }

    /** How much bluer than red a colour is: cold above 0. */
    private static int blueOver(int rgb) {
        return (rgb & 0xff) - (rgb >> 16 & 0xff);
    }

    /** How far a colour is from grey: its most less its least of red, green and blue. */
    private static int chroma(int rgb) {
        int r = rgb >> 16 & 0xff;
        int g = rgb >> 8 & 0xff;
        int b = rgb & 0xff;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    private static float lumOf(int rgb) {
        return ((rgb >> 16 & 0xff) * 3 + (rgb >> 8 & 0xff) * 6 + (rgb & 0xff)) / 10F;
    }

    private static String hex(int rgb) {
        return String.format("%06x", rgb);
    }

    /**
     * Each car's tyres are heard on the wet road and in the snow as fast as
     * they roll, none in the air or the dry; laid grain by grain, so no loop
     * is heard in them.
     */
    private void tyresHeard() {
        start(Weather.SNOW);
        for (int t = 0; t < 5; t++) {
            drive(80F, 0F, true);
        }
        int snowGround = weather.tyres();
        float rolling = weather.tyreRoll(0);
        drive(30F, 0F, true);
        float slower = weather.tyreRoll(0);
        drive(80F, 0F, false);
        float inAir = weather.tyreRoll(0);
        drive(0F, 0F, true);
        float standing = weather.tyreRoll(0);
        start(Weather.RAIN);
        drive(80F, 0F, true);
        int wetGround = weather.tyres();
        float wet = weather.tyreRoll(0);
        weather.replayTick(); // the highlight as the race ends: a replay keeps the cars' places, not their wheels down
        float inReplay = weather.tyreRoll(0);
        weather.raceEnded(v);
        int dry = weather.tyres();
        float afterRace = weather.tyreRoll(0);
        // the recordings laid as the 3D sound lays them: how much the loudness of each repeats itself at its own length
        StringBuilder rhythm = new StringBuilder();
        float worstGrains = 0F;
        float leastLoop = 1F;
        for (String name : new String[] {"tyrewet", "tyresnow", "tyreslush"}) {
            nfm.lit.features.sounds.Recordings.Clip clip = nfm.lit.features.sounds.Recordings.clip(name);
            if (clip == null) {
                worstGrains = 1F;
                rhythm.append(name).append(" missing; ");
                continue;
            }
            float[] x = new float[clip.pcm().length];
            for (int i = 0; i < x.length; i++) {
                x[i] = clip.pcm()[i] / 32_768F;
            }
            int rate = nfm.lit.audio.EngineGrains.RATE;
            float[] grains = new float[(int) (rate * Math.max(6F, 2.5F * clip.seconds()))]; // two of its lengths and more
            nfm.lit.audio.EngineGrains.Skid skid = new nfm.lit.audio.EngineGrains.Skid();
            skid.use(x, clip.rate());
            java.util.Random random = new java.util.Random(5L);
            for (int at = 0; at < grains.length; at += rate / 50) {
                skid.add(grains, at, Math.min(rate / 50, grains.length - at), 1F, 1F, random);
            }
            // the same recording played as a loop, for the measure's sake
            float[] looped = new float[grains.length];
            for (int i = 0; i < looped.length; i++) {
                looped[i] = x[(int) ((long) i * clip.rate() / rate % x.length)];
            }
            int period = (int) (x.length / (float) clip.rate() * 50F);
            float g = repeats(grains, rate, period);
            float l = repeats(looped, rate, period);
            worstGrains = Math.max(worstGrains, g);
            leastLoop = Math.min(leastLoop, l);
            rhythm.append(name).append(' ').append(n(g)).append(" (looped ").append(n(l)).append("); ");
        }
        check(F, "the tyres are heard on the wet road and in the snow as they roll", snowGround == 2 && rolling > 0.4F
                && slower < rolling && inAir == 0F && standing == 0F && wetGround == 1 && wet > 0.4F && dry == 0
                && inReplay == 0F && afterRace == 0F && worstGrains < 0.5F && leastLoop > 0.8F,
                "in snow (ground " + snowGround + ") at 80 a tick " + n(rolling) + ", at 30 " + n(slower) + ", in the air "
                        + n(inAir) + ", standing " + n(standing) + "; on the wet road (ground " + wetGround + ") "
                        + n(wet) + ", in its highlight " + n(inReplay) + "; after the race ground " + dry + ", "
                        + n(afterRace) + ". How much the loudness"
                        + " repeats at the recording's length, laid grain by grain: " + rhythm);
    }

    /**
     * How much the loudness of {@code x} ({@code rate} a second), taken in
     * 20 ms steps, repeats itself {@code period} steps later: about 1 for a
     * loop of that length, near 0 for none.
     */
    private static float repeats(float[] x, int rate, int period) {
        int step = rate / 50;
        int n = x.length / step;
        float[] e = new float[n];
        float mean = 0F;
        for (int k = 0; k < n; k++) {
            float sum = 0F;
            for (int i = k * step; i < (k + 1) * step; i++) {
                sum += x[i] * x[i];
            }
            e[k] = (float) Math.sqrt(sum / step);
            mean += e[k] / n;
        }
        float same = 0F;
        float a = 0F;
        float b = 0F;
        for (int k = 0; k + period < n; k++) {
            float p = e[k] - mean;
            float q = e[k + period] - mean;
            same += p * q;
            a += p * p;
            b += q * q;
        }
        return a <= 0F || b <= 0F ? 0F : same / (float) Math.sqrt(a * b);
    }

    /** The rain is heard all around through the 3D sound, the roof from inside, the wind in snow; Classic hears none. */
    private void heard() {
        start(Weather.RAIN);
        ticks(3);
        boolean rain = WeatherSounds.RAIN.equals(asked.bed[WeatherSounds.RAIN_BED])
                && asked.bed[WeatherSounds.ROOF_BED] == null && asked.bed[WeatherSounds.WIND_BED] == null;
        float open = asked.bedGain[WeatherSounds.RAIN_BED];
        WeatherSounds.around(asked, false, 0F, true, 0F);
        boolean roof = WeatherSounds.ROOF.equals(asked.bed[WeatherSounds.ROOF_BED])
                && asked.bedGain[WeatherSounds.RAIN_BED] < open;
        weather.raceEnded(v);
        boolean ended = asked.bed[WeatherSounds.RAIN_BED] == null && asked.bed[WeatherSounds.ROOF_BED] == null
                && asked.coverRoads == 0F;
        start(Weather.SNOW);
        ticks(3);
        boolean wind = WeatherSounds.WIND.equals(asked.bed[WeatherSounds.WIND_BED])
                && asked.bed[WeatherSounds.RAIN_BED] == null;
        start(Weather.RAIN);
        asked.threeD = false;
        asked.beds = 0;
        ticks(3);
        check(F, "the weather is heard through the 3D sound only", rain && roof && ended && wind && asked.beds == 0,
                "rain all around " + rain + ", on the roof from inside " + roof + ", the wind in snow " + wind
                        + ", silent after the race " + ended + ", " + asked.beds + " asked of Classic sound");
    }

    /** The same explosion in the dry and in the rain: its smoke is gone sooner and hangs lower in the rain. */
    private void smokeInRain() {
        // late in the life of the explosion's lasting cloud, which stands about twenty seconds in the dry
        float[] dryAt = smokeAfter(Weather.DRY, SMOKE_LATE);
        float[] rainAt = smokeAfter(Weather.RAIN, SMOKE_LATE);
        start(Weather.DRY);
        check(F, "smoke is gone sooner and hangs lower in the rain",
                dryAt[0] >= 10F && rainAt[0] < dryAt[0] * 0.8F && rainAt[1] < dryAt[1] * 0.7F,
                n(rainAt[0]) + " puffs left " + SMOKE_LATE + " ticks after an explosion in the rain, " + n(rainAt[1])
                        + " above the ground on average; in the dry " + n(dryAt[0]) + ", " + n(dryAt[1]) + " above");
    }

    private static final int SMOKE_LATE = 250;

    /** The smoke of a dynamite stick's explosion {@code ticks} later in weather {@code kind}: puffs left, and their mean height over the ground. */
    private float[] smokeAfter(int kind, int ticks) {
        start(kind);
        Explosions blast = new Explosions("weather check");
        blast.start(v);
        blast.explode(v, 2000F, 240F, 2000F, 250F, false, 1F, Explosions.BLAST, false);
        for (int t = 0; t < ticks; t++) {
            v.tick++;
            blast.tick(v);
        }
        float[] at = new float[3];
        int puffs = 0;
        float height = 0F;
        for (int i = 0; i < blast.particles.capacity(); i++) {
            if (blast.particles.isPuff(i) && blast.particles.position(i, at)) {
                puffs++;
                height += 250F - at[1];
            }
        }
        return new float[] {puffs, puffs == 0 ? 0F : height / puffs};
    }

    /** Car 0 for a tick: its wheels on the ground or not, moving {@code speed} along z, its rear wheels sliding {@code slide} sideways. */
    private void drive(float speed, float slide, boolean onGround) {
        v.vz[0] = speed;
        v.z[0] += speed;
        v.grounded[0] = onGround;
        v.y[0] = onGround ? 220F : 60F;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.contact[w] = onGround;
            v.wheelX[w] = v.x[0] + ((w & 1) == 0 ? -40F : 40F);
            v.wheelY[w] = onGround ? 250F : 90F;
            v.wheelZ[w] = v.z[0] + (w < 2 ? 70F : -70F);
            v.slipSide[w] = w >= 2 ? slide : 0F;
        }
        ticks(1);
    }

    /** A drift on the wet road throws water and a car at speed raises a mist; in the air neither, and none in the dry. */
    private void spray() {
        start(Weather.RAIN);
        int thrown = 0;
        int mist = 0;
        for (int t = 0; t < 20; t++) {
            drive(30F, 12F, true);
            thrown += weather.wet.thrown;
            mist += weather.wet.misted;
        }
        int inSpray = weather.wet.spray.count();
        frame(0F, 100F, v.z[0] - 500F, 0F, 0F);
        int drawn = canvas.polygons;
        // the same slide, off the ground
        start(Weather.RAIN);
        int airThrown = 0;
        int airMist = 0;
        for (int t = 0; t < 20; t++) {
            drive(30F, 12F, false);
            airThrown += weather.wet.thrown;
            airMist += weather.wet.misted;
        }
        int airSpray = weather.wet.spray.count();
        // rolling straight and slowly: no water thrown
        start(Weather.RAIN);
        int slow = 0;
        for (int t = 0; t < 20; t++) {
            drive(6F, 0F, true);
            slow += weather.wet.thrown + weather.wet.misted;
        }
        check(F, "a drift in the rain throws water, a car at speed raises a mist",
                thrown >= 20 && mist >= 10 && inSpray >= 20 && drawn > inSpray && slow == 0,
                thrown + " drops and " + mist + " puffs of mist in 20 ticks of a slide at speed, " + inSpray
                        + " in the air at once; " + slow + " rolling slowly");
        check(F, "no water comes off a car in the air", airThrown == 0 && airMist == 0 && airSpray == 0,
                airThrown + " drops, " + airMist + " puffs from the same slide off the ground");
    }

    /**
     * No puddles (the owner, 2026-12-01: "NO puddles, remove them"): after
     * twelve seconds of rain and an explosion's crater nothing of the
     * weather lies below the ground; and two cars ramming throw a burst of
     * water and some of it onto the rammed player's screen.
     */
    private void puddles() {
        start(Weather.RAIN);
        weather.raceStarted(v);
        Weather.raceStarts();
        Weather.blast(500F, 250F, 500F, 1F);
        ticks(19 * 12);
        canvas.keeping = true;
        frame(500F, -400F, 0F, 0F, 50F);
        frame(3000F, -2500F, 4500F, 0F, 60F);
        canvas.keeping = false;
        int water = 0;
        for (float[] c : canvas.kept) {
            for (int i = 0; i + 2 < c.length; i += 3) {
                if (c[i + 1] > 250.5F) {
                    water++;
                    break;
                }
            }
        }
        Weather.raceStarts();
        // a ram: car 0's corner 0 pushes car 1's corner 3
        start(Weather.RAIN);
        drive(20F, 0F, true);
        int before = weather.lens[0].count;
        v.rams = 1;
        v.ramCar[0] = 1;
        v.ramWheel[0] = 0;
        v.ramOther[0] = 0;
        v.ramOtherWheel[0] = 3;
        v.ramPush[0] = 10F;
        weather.wet.tick(v, weather.lens, 1);
        int burst = weather.wet.rammed;
        int onScreen = weather.lens[0].count - before;
        v.rams = 0;
        check(F, "no puddles; a ram throws water, some of it onto the screen", water == 0 && burst == 1
                && onScreen >= 1, water + " polygons of the weather below the ground after 12 s of rain and a"
                        + " crater; a ram threw " + burst + " burst of water, " + onScreen + " drops on the rammed"
                        + " player's screen");
    }

    /**
     * The snow's cells are looked up without a boxed key (the snow's stutter, 2026-12-12: a {@code Long} for every
     * cell it looked up, about 200 MB a minute for the collector): {@link CellMap} keeps what a map keeps, through
     * puts, removals and growing, and its lookups make no garbage (measured where the runtime has
     * {@code jdk.management}: the JDK's, as in the cloud; the game's own jlinked runtime leaves it out).
     */
    private void cellsWithoutGarbage() {
        java.util.Random r = new java.util.Random(3);
        CellMap<Integer> cells = new CellMap<>(8);
        java.util.HashMap<Long, Integer> same = new java.util.HashMap<>();
        boolean agrees = true;
        for (int n = 0; n < 200_000 && agrees; n++) {
            long k = CellMap.key(r.nextInt(160) - 80, r.nextInt(160) - 80);
            switch (r.nextInt(3)) {
                case 0 -> {
                    cells.put(k, n);
                    same.put(k, n);
                }
                case 1 -> {
                    cells.remove(k);
                    same.remove(k);
                }
                default -> agrees = java.util.Objects.equals(cells.get(k), same.get(k));
            }
            agrees &= cells.size() == same.size();
        }
        boolean measured = ModuleLayer.boot().findModule("jdk.management").isPresent();
        long before = measured ? Allocated.now() : 0L;
        int found = 0;
        for (int a = -300; a < 300; a++) {
            for (int b = -300; b < 300; b++) {
                found += cells.contains(CellMap.key(a, b)) ? 1 : 0;
            }
        }
        long made = measured ? Allocated.now() - before : 0L;
        check(F, "the snow looks its cells up without making garbage", agrees && found == same.size() && made < 4096,
                (agrees ? "agrees with a HashMap" : "DIFFERS from a HashMap") + " over 200000 puts, removals and lookups; "
                        + (measured ? "360000 lookups made " + made + " bytes"
                                : "360000 lookups, their garbage not measured: this runtime has no jdk.management"));
    }

    /**
     * A trench's hole is cut out of the bed however far from the map's middle it lies (the card's played frames,
     * 2026-12-12: pieces of uncut bed over the trenches, the more the farther out, and stages reach 106,000 units
     * out; where two rut tiles meet): rows of rut tiles' holes side by side, at each quality's cells, under facets
     * of the bed's size at every slant, out to there.
     */
    private void trenchesCutAnywhere() {
        start(Weather.SNOW);
        SnowField field = weather.snow.field;
        float[] outs = {0F, 10_000F, 30_000F, 60_000F, 106_000F};
        float[] hx = new float[4];
        float[] hz = new float[4];
        java.util.Random r = new java.util.Random(11);
        StringBuilder each = new StringBuilder();
        float worst = 0F;
        int met = 0;
        for (float out : outs) {
            int meets = 0;
            int kept = 0;
            for (int round = 0; round < 16; round++) {
                // a row of six tiles' holes side by side as the press cuts them, a tile's side at each quality,
                // each hole a few cells across its row and its edges on the cells
                float side = SnowPress.CELL_BY[round & 3] * SnowPress.CELLS;
                float cell = SnowPress.CELL_BY[round & 3];
                float cx = (round & 4) == 0 ? out : -out * 0.7F;
                float cz = (round & 8) == 0 ? out * 0.6F : -out;
                cx = (float) Math.floor(cx / side) * side;
                cz = (float) Math.floor(cz / side) * side;
                field.clearHoles();
                for (int t = 0; t < 6; t++) {
                    float x0 = cx + t * side;
                    float x1 = x0 + side;
                    float z0 = cz + cell * r.nextInt(4);
                    float z1 = z0 + cell * (5 + r.nextInt(8));
                    hx[0] = x0;
                    hz[0] = z0;
                    hx[1] = x1;
                    hz[1] = z0;
                    hx[2] = x1;
                    hz[2] = z1;
                    hx[3] = x0;
                    hz[3] = z1;
                    field.hole(hx, hz);
                }
                // the bed's facets over them: 90 along and 60 across the wind, a quarter off the grid, at a slant
                double way = r.nextDouble() * Math.PI;
                float ax = (float) Math.cos(way);
                float az = (float) Math.sin(way);
                float[] gx = new float[16 * 16];
                float[] gz = new float[16 * 16];
                for (int i = 0; i < 16; i++) {
                    for (int j = 0; j < 16; j++) {
                        float u = (i - 8) * 90F + (r.nextFloat() - 0.5F) * 27F;
                        float w = (j - 8) * 60F + (r.nextFloat() - 0.5F) * 18F;
                        gx[i * 16 + j] = cx + 3F * side + u * ax - w * az;
                        gz[i * 16 + j] = cz + side / 2F + u * az + w * ax;
                    }
                }
                for (int i = 0; i + 1 < 16; i++) {
                    for (int j = 0; j + 1 < 16; j++) {
                        int p = i * 16 + j;
                        int[][] halves = r.nextBoolean() ? new int[][] {{p, p + 16, p + 17}, {p, p + 17, p + 1}}
                                : new int[][] {{p, p + 16, p + 1}, {p + 16, p + 17, p + 1}};
                        for (int[] h : halves) {
                            float x0 = gx[h[0]], z0 = gz[h[0]], x1 = gx[h[1]], z1 = gz[h[1]], x2 = gx[h[2]], z2 = gz[h[2]];
                            if (Math.max(x0, Math.max(x1, x2)) < cx || Math.min(x0, Math.min(x1, x2)) > cx + 6F * side
                                    || Math.max(z0, Math.max(z1, z2)) < cz || Math.min(z0, Math.min(z1, z2)) > cz + side) {
                                continue;
                            }
                            meets++;
                            kept += field.leftInHoles(x0, z0, x1, z1, x2, z2) > 4F ? 1 : 0;
                        }
                    }
                }
            }
            float share = kept / (float) Math.max(1, meets);
            worst = Math.max(worst, share);
            met += meets;
            each.append(each.length() == 0 ? "" : ", ").append(n(100F * share)).append("% at ").append((int) out);
        }
        field.clearHoles();
        check(F, "a trench is cut out of the bed however far out it lies", met > 1000 && worst < 0.002F,
                "facets over rows of rut holes that keep bed inside them: " + each + " units out (" + met
                        + " facets met a hole)");
    }

    /** What this thread has allocated so far, bytes: only where the runtime has {@code jdk.management} (its own class, so the check loads without it). */
    private static final class Allocated {
        static long now() {
            var bean = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
            return bean.getThreadAllocatedBytes(Thread.currentThread().threadId());
        }
    }

    /**
     * A dry spot shows where each car stood when the race started in rain,
     * for a while after it drove off; in snow the grid is as white as the
     * rest (the owner, 2026-12-02).
     */

    private void theGrid() {
        for (int kind = Weather.RAIN; kind <= Weather.SNOW; kind += 2) {
            start(kind);
            v.z[1] = 400F; // both on the grid
            weather.raceStarted(v);
            for (int w = 0; w < 2 * RaceView.WHEELS; w++) {
                v.contact[w] = true;
                v.wheelY[w] = 250F;
                v.groundRgb[w] = 0x808080;
            }
            ticks(19);
            frame(0F, -300F, -600F, 0F, 30F);
            int standing = weather.dry.drawn;
            // both drive off
            v.z[0] += 2000F;
            v.z[1] += 2000F;
            ticks(19);
            frame(0F, -300F, -600F, 0F, 30F);
            int justLeft = weather.dry.drawn;
            float showing = weather.dry.shows(0);
            ticks(DrySpots.WET_IN);
            frame(0F, -300F, -600F, 0F, 30F);
            int later = weather.dry.any() ? weather.dry.drawn : 0;
            if (kind == Weather.RAIN) {
                check(F, "a dry spot shows where each car stood on the grid in rain",
                        standing == 2 && justLeft == 2 && showing > 0.5F && showing < 1F && later == 0,
                        standing + " spots under 2 cars, " + justLeft + " a second after they drove off ("
                                + n(showing) + " of each left), " + later + " after " + DrySpots.WET_IN / 19
                                + " s more");
            } else {
                check(F, "no dark spots on the grid in snow", standing == 0 && justLeft == 0 && later == 0,
                        standing + " spots under 2 cars, " + justLeft + " after they drove off");
            }
        }
        // a weather switched on in the middle of a race lays no spots
        start(Weather.RAIN);
        v.tick = 19 * 60;
        weather.raceStarted(v);
        ticks(5);
        frame(0F, -300F, -600F, 0F, 30F);
        check(F, "no dry spots when the rain joins a race under way", weather.dry.drawn == 0,
                weather.dry.drawn + " spots");
    }

    /* ------------------------------------------------ more oomph (2026-11-27) */

    /** The tick of the next minutes at which the race's gusts are calmest, or at their hardest. */
    private int gustTick(boolean hardest) {
        int best = 0;
        float bestAt = hardest ? -1F : 2F;
        for (int t = 0; t < 19 * 600; t++) {
            float g = weather.gusts.at(t);
            if (hardest ? g > bestAt : g < bestAt) {
                bestAt = g;
                best = t;
            }
        }
        return best;
    }

    /** What falls in a frame at tick {@code tick}: drops shown, and their slant. */
    private float[] fallAt(int tick) {
        v.tick = tick - 1;
        ticks(1);
        frame(0F, 100F, -400F, 0F, 0F);
        return new float[] {weather.fall.shown, weather.fall.slant, asked.bedGain[WeatherSounds.RAIN_BED],
            asked.bedGain[WeatherSounds.WIND_BED]};
    }

    /** The wind gusts: a squall brings more rain or snow, slanted further and louder; the formula adds up. */
    private void gusts() {
        start(Weather.RAIN);
        Gusts g = weather.gusts;
        // the sum kept against the formula itself, tick by tick
        double summed = 0D;
        double worst = 0D;
        float low = 1F;
        float high = 0F;
        for (int t = 0; t < 19 * 300; t++) {
            summed += g.at(t);
            worst = Math.max(worst, Math.abs(g.sum(t + 1) - summed));
            low = Math.min(low, g.at(t));
            high = Math.max(high, g.at(t));
        }
        int calmTick = gustTick(false);
        int squallTick = gustTick(true);
        float[] calm = fallAt(calmTick);
        float[] squall = fallAt(squallTick);
        start(Weather.SNOW);
        float[] snowCalm = fallAt(gustTick(false));
        float[] snowSquall = fallAt(gustTick(true));
        check(F, "the wind gusts by a formula of the tick", worst < 1e-6D && low >= 0F && low < 0.05F && high > 0.7F
                && high <= 1F,
                "from " + n(low) + " in the calm to " + n(high) + " in a squall over five minutes; its kept sum is"
                        + " within " + n(worst) + " ticks of the formula added up");
        // the squall's rise, on each bed before its level in the mix (WeatherSounds.RAIN_LEVEL and WIND_LEVEL, which
        // lay the beds under the cars): the rain more than 0.1 up, the snow's wind more than 0.2; and heard in the
        // mix: the rain still plain in the calm (0.1 or more) and at least 2 dB up (x1.26) at the peak, the wind
        // silent in the calm and heard at more than 0.1; the snow's wind a whisper in a lull and three times as
        // loud in a gust (the owner, 2026-12-10: "if I hear it then it happens")
        float rainBed = WeatherSounds.RAIN_LEVEL;
        float windBed = WeatherSounds.WIND_LEVEL;
        check(F, "a squall brings more rain, slanted further and louder", squall[0] >= calm[0] * 1.2F
                && squall[1] >= calm[1] * 2F && squall[2] / rainBed > calm[2] / rainBed + 0.1F && calm[2] >= 0.1F
                && squall[2] >= calm[2] * 1.26F && calm[3] == 0F && squall[3] > 0.1F,
                n(squall[0]) + " drops in the picture at a squall's peak, " + n(calm[0]) + " in the calm; slant "
                        + n(squall[1]) + " against " + n(calm[1]) + "; the rain's sound at " + n(squall[2])
                        + " against " + n(calm[2]) + " (the bed before its level " + n(squall[2] / rainBed)
                        + " against " + n(calm[2] / rainBed) + "), the wind heard at " + n(squall[3]) + " against "
                        + n(calm[3]));
        check(F, "a squall drives the snow nearly level", snowSquall[0] >= snowCalm[0] * 1.2F
                && snowSquall[1] >= snowCalm[1] * 3F && snowSquall[1] > 1F
                && snowSquall[3] / windBed > snowCalm[3] / windBed + 0.2F && snowCalm[3] > 0F
                && snowSquall[3] >= snowCalm[3] * 3F,
                n(snowSquall[0]) + " flakes in the picture at the peak, " + n(snowCalm[0]) + " in the calm; they"
                        + " drift " + n(snowSquall[1]) + " for every unit they fall, against " + n(snowCalm[1])
                        + "; the wind at " + n(snowSquall[3]) + " against " + n(snowCalm[3]) + " (the bed before its"
                        + " level " + n(snowSquall[3] / windBed) + " against " + n(snowCalm[3] / windBed) + ")");
        ExtrasCheck.waiting(F, "the owner signs off the stronger rain and snow", "the owner drives a race in rain and"
                + " one in snow and says whether they have the oomph asked for: squalls, lightning and thunder,"
                + " rooster tails and the wet road's reflections in rain; the bed, drifts, plumes and spindrift in"
                + " snow");
    }

    /**
     * The wind carries the snow, and is heard when it does (weather, "The
     * wind carries the snow, and is heard when it does"; the owner,
     * 2026-12-10): over two minutes of a snow race, sampled every tick, the
     * wind's loudness in the mix, the flakes' sideways move as they are
     * drawn and the snow blown off the bed; and the same at the same tick
     * on playback and after going back 50 ticks.
     */
    private void windCarriesTheSnow() {
        start(Weather.SNOW);
        int ticks = 19 * 120;
        float[] loud = new float[ticks];
        float[] side = new float[ticks];
        float[] blown = new float[ticks];
        float[] way = new float[ticks];
        float[] shards = new float[ticks];
        int shardPolygons = 0;
        int shardTriangles = 0;
        int shardsDownwind = 0;
        int shardsOverBed = 0;
        int flakes = 0;
        int flakeTriangles = 0;
        v.tick = 0;
        for (int t = 0; t < ticks; t++) {
            ticks(1);
            canvas.keeping = t % 19 == 0; // a frame a second kept whole: the shards' and flakes' shapes and moves
            frame(0F, 100F, -400F, 0F, 0F);
            canvas.keeping = false;
            for (int j = 0; t % 19 == 0 && j < canvas.kept.size(); j++) {
                float[] c = canvas.kept.get(j);
                float[] move = canvas.keptMove.get(j);
                if (canvas.keptColor.get(j) == weather.snow.field.inLight(Snow.LIT) && move != null) {
                    // a shard: the crest's white in the stage's light, moving
                    shardPolygons++;
                    shardTriangles += c.length == 9 ? 1 : 0;
                    shardsDownwind += move[0] * SnowField.downwindX() + move[2] * SnowField.downwindZ() > 0F ? 1 : 0;
                    float mx = (c[0] + c[3] + c[6]) / 3F;
                    float mz = (c[2] + c[5] + c[8]) / 3F;
                    shardsOverBed += (c[1] + c[4] + c[7]) / 3F < 250F - weather.snow.field.bed(mx, mz) ? 1 : 0;
                } else if (canvas.keptMoving.get(j) && canvas.keptMove.get(j) != null && c.length <= 12
                        && canvas.keptGlow.get(j) == 0F) {
                    flakes++; // what falls: a flake, drawn moving
                    flakeTriangles += c.length == 9 ? 1 : 0;
                }
            }
            shards[t] = weather.snow.bed.drawnShards;
            Fall fall = weather.fall;
            int n = Math.max(1, fall.sidewaysCount);
            double sx = fall.sidewaysX / n;
            double sz = fall.sidewaysZ / n;
            loud[t] = asked.bedGain[WeatherSounds.WIND_BED];
            side[t] = (float) Math.sqrt(sx * sx + sz * sz);
            way[t] = (float) Math.atan2(sz, sx);
            blown[t] = weather.snow.bed.blownOff;
        }
        // rises and falls: from under a third of the way between the quietest and the loudest to over two thirds
        float least = Float.MAX_VALUE;
        float most = 0F;
        for (float l : loud) {
            least = Math.min(least, l);
            most = Math.max(most, l);
        }
        int rises = 0;
        int state = 0;
        for (float l : loud) {
            float at = (l - least) / Math.max(1e-6F, most - least);
            if (at < 1F / 3F && state != -1) {
                state = -1;
            } else if (at > 2F / 3F && state == -1) {
                state = 1;
                rises++;
            }
        }
        // the calmest and the gustiest tenth of the time, by how loud the wind is
        Integer[] order = new Integer[ticks];
        for (int t = 0; t < ticks; t++) {
            order[t] = t;
        }
        java.util.Arrays.sort(order, (a, b) -> Float.compare(loud[a], loud[b]));
        int tenth = ticks / 10;
        float[] calm = tenthOf(order, 0, tenth, loud, side, blown);
        float[] gusty = tenthOf(order, ticks - tenth, ticks, loud, side, blown);
        float calmShards = tenthOf(order, 0, tenth, loud, side, shards)[2];
        float gustyShards = tenthOf(order, ticks - tenth, ticks, loud, side, shards)[2];
        double together = correlation(loud, side);
        // the way the flakes are carried while it blows (in a lull the sway hides it): how far it veers
        float wayLeast = Float.MAX_VALUE;
        float wayMost = -Float.MAX_VALUE;
        float first = Float.NaN;
        for (int t = 0; t < ticks; t++) {
            if (side[t] > (calm[1] + gusty[1]) / 2F) {
                float w = way[t];
                if (Float.isNaN(first)) {
                    first = w;
                }
                // kept near the first, so it never jumps a whole turn
                while (w - first > Math.PI) {
                    w -= (float) (2D * Math.PI);
                }
                while (w - first < -Math.PI) {
                    w += (float) (2D * Math.PI);
                }
                wayLeast = Math.min(wayLeast, w);
                wayMost = Math.max(wayMost, w);
            }
        }
        float veer = (float) Math.toDegrees(wayMost - wayLeast);
        check(F, "gusts and lulls over two minutes: the wind heard is the wind that carries the snow",
                rises >= 6 && calm[0] <= gusty[0] / 3F && gusty[1] >= 3F * calm[1] && gusty[2] > calm[2]
                        && together >= 0.9D && veer >= 30F,
                rises + " rises and falls in two minutes; in the calmest tenth the wind at " + n(calm[0])
                        + " against " + n(gusty[0]) + " in the gustiest, the flakes carried " + n(calm[1])
                        + " a tick sideways against " + n(gusty[1]) + ", snow blown off the bed " + n(calm[2])
                        + " against " + n(gusty[2]) + "; loudness and sideways move correlate " + n((float) together)
                        + "; the wind veers through " + n(veer) + " degrees");
        check(F, "the wind tears shards off the drifts, more in a gust; the flakes are triangles",
                gustyShards >= 2F * calmShards && gustyShards > 0F && shardPolygons > 0 && shardTriangles == shardPolygons
                        && shardsDownwind == shardPolygons && shardsOverBed == shardPolygons && flakes >= 100
                        && flakeTriangles == flakes,
                n(gustyShards) + " shards drawn a frame in the gustiest tenth of two minutes, " + n(calmShards)
                        + " in the calmest (twice as many or more); of " + shardPolygons + " kept, " + shardTriangles
                        + " triangles, " + shardsDownwind + " moving downwind, " + shardsOverBed + " over the bed;"
                        + " of " + flakes + " flakes kept, " + flakeTriangles + " triangles");
        // the same every time: a fresh start, and going on 50 ticks and back
        int at = 19 * 40;
        float[] once = snowAt(at);
        float[] again = snowAt(at);
        start(Weather.SNOW);
        v.tick = at + 50;
        ticks(1);
        frame(0F, 100F, -400F, 0F, 0F);
        v.tick = at - 1;
        ticks(1);
        float[] back = snowFrame();
        check(F, "the wind and what it carries are the same at the same tick, played back or rolled back",
                java.util.Arrays.equals(once, again) && java.util.Arrays.equals(once, back) && once.length > 10,
                (once.length / 3) + " flakes at tick " + at + ": the same " + (java.util.Arrays.equals(once, again)
                        ? "on playback" : "NOT on playback") + " and " + (java.util.Arrays.equals(once, back)
                        ? "after going 50 ticks on and back" : "NOT after going on and back"));
        ExtrasCheck.waiting(F, "the owner signs off the wind", "the owner drives a race in the snow with the 3D sound"
                + " and says whether each time the wind is heard the snow is seen carried by it");
    }

    /** Of the ticks {@code order[from..to)}: the wind's loudness, the flakes' sideways move and the snow blown, on average. */
    private static float[] tenthOf(Integer[] order, int from, int to, float[] loud, float[] side, float[] blown) {
        float[] out = new float[3];
        for (int k = from; k < to; k++) {
            out[0] += loud[order[k]];
            out[1] += side[order[k]];
            out[2] += blown[order[k]];
        }
        for (int i = 0; i < 3; i++) {
            out[i] /= Math.max(1, to - from);
        }
        return out;
    }

    private static double correlation(float[] a, float[] b) {
        double ma = 0D;
        double mb = 0D;
        for (int i = 0; i < a.length; i++) {
            ma += a[i];
            mb += b[i];
        }
        ma /= a.length;
        mb /= b.length;
        double ab = 0D;
        double aa = 0D;
        double bb = 0D;
        for (int i = 0; i < a.length; i++) {
            ab += (a[i] - ma) * (b[i] - mb);
            aa += (a[i] - ma) * (a[i] - ma);
            bb += (b[i] - mb) * (b[i] - mb);
        }
        return ab / Math.sqrt(Math.max(1e-12D, aa * bb));
    }

    /** A fresh snow race taken to tick {@code at} in one go: where its flakes are drawn. */
    private float[] snowAt(int at) {
        start(Weather.SNOW);
        v.tick = at - 1;
        ticks(1);
        return snowFrame();
    }

    /** The flakes of a frame from the usual place: each one's low end. */
    private float[] snowFrame() {
        frame(0F, 100F, -400F, 0F, 0F);
        Fall fall = weather.fall;
        float[] out = new float[fall.shown * 3];
        for (int i = 0; i < fall.shown; i++) {
            out[3 * i] = fall.sx[i];
            out[3 * i + 1] = fall.sy[i];
            out[3 * i + 2] = fall.sz[i];
        }
        return out;
    }

    /** Lightning in the rain: a bolt far off, the picture pales (unless the flash is off), thunder follows; none in snow. */
    private void storm() {
        int flashWas = FeatureSettings.get("flash");
        start(Weather.RAIN);
        Storm storm = weather.storm;
        int strikeAt = -1;
        for (int t = 0; t < 19 * 40 && strikeAt < 0; t++) {
            ticks(1);
            if (storm.struck == 1) {
                strikeAt = v.tick;
            }
        }
        float dx = storm.boltX() - v.x[0];
        float dz = storm.boltZ() - v.z[0];
        float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
        FeatureSettings.set("flash", 1);
        frame(v.x[0], 100F, v.z[0], yaw, -10F);
        int bolt = storm.drawnBolt;
        int wash = storm.drawnWash;
        float glow = canvas.maxGlow;
        frame(v.x[0], 100F, v.z[0], yaw + 180F, -10F);
        int behind = storm.drawnBolt;
        FeatureSettings.set("flash", 0);
        frame(v.x[0], 100F, v.z[0], yaw, -10F);
        int washOff = storm.drawnWash;
        int boltOff = storm.drawnBolt;
        FeatureSettings.set("flash", flashWas);
        int thunderWith = storm.thundered;
        int rolled = -1;
        for (int t = 0; t < 19 * 4 && rolled < 0; t++) {
            ticks(1);
            if (storm.thundered == 1) {
                rolled = v.tick;
            }
        }
        frame(v.x[0], 100F, v.z[0], yaw, -10F);
        int gone = storm.drawnBolt;
        ticks(19 * 240);
        int struck = storm.struck;
        int thundered = storm.thundered;
        start(Weather.SNOW);
        ticks(19 * 120);
        int inSnow = weather.storm.struck;
        check(F, "lightning strikes far off in the rain", strikeAt > 19 * 5 && bolt >= 8 && glow == 1F && behind == 0
                && storm.boltFar() >= Storm.NEAREST && gone == 0 && struck >= 6 && struck <= 30 && inSnow == 0,
                "the first bolt " + n(strikeAt / 19F) + " s into the race, " + n(storm.boltFar()) + " units off, drawn"
                        + " as " + bolt + " glowing pieces (" + behind + " looking the other way), gone " + gone
                        + " once it is over; " + struck + " in four minutes more, " + inSnow + " in snow");
        check(F, "the picture pales with the lightning unless the flash is off", wash == 1 && washOff == 0
                && boltOff == bolt,
                wash + " wash over the picture with the flash on, " + washOff + " with it off (the bolt still"
                        + " drawn: " + boltOff + " pieces)");
        check(F, "thunder follows the lightning", thunderWith == 0 && rolled > strikeAt + 5 && thundered >= struck - 1,
                "none with the bolt, the first " + (rolled - strikeAt) + " ticks after it (a tick for every "
                        + n(Storm.THUNDER_PACE) + " units); " + thundered + " for " + struck + " bolts");
    }

    /**
     * How much of their pixels the lit drops cover at the least: still solid against the dark (four times what
     * falls there), but lighter than at first, so the lights do not pull the eye from the race (the owner,
     * 2026-12-10: the headlights effect "looks great, but if it wasnt so heavily distracting from the game").
     */
    private static final float LIT_COVER_LEAST = 0.4F;

    /**
     * The rain's crowns stay on the car and behind its nearer parts (weather, "Raindrops on a car stay on it and
     * behind its nearer parts"): each crown is drawn on the car's body, in its own frame, and queued among the
     * car's polygons after the face it lies on; drawn again with the car turned 20 degrees and moved on, as a
     * frame between the ticks shows it, every crown is turned and moved with the car.
     */
    private void crownsOnTheCar() {
        glassCars = true;
        night = false;
        start(Weather.RAIN);
        glassCars = false;
        canvas.race = v;
        int crowns = 0;
        int within = 0;
        int onBody = 0;
        float farthest = 0F;
        float off = 0F;
        for (int f = 0; f < 6; f++) {
            drive(8F, 0F, true);
            // only the crowns, as a frame from behind the car would draw them
            DrawQueue queue = new DrawQueue();
            queue.begin(v.x[0], 120F, v.z[0] - 500F, v.tick);
            queue.view(0, 0F, 6F, 16F / 9F);
            queue.owner(0);
            weather.rainLight.queue(queue, WeatherFeature.RAIN_CROWN_ITEMS, true);
            within += queue.withinQueued();
            queue.sort();
            java.util.List<Integer> items = new java.util.ArrayList<>();
            DrawQueue.Drawer drawer = (o, item) -> items.add(item);
            queue.before(Integer.MAX_VALUE, false, drawer);
            for (int c = 0; c < v.cars; c++) {
                queue.after(c, drawer);
            }
            queue.end(drawer);
            java.util.List<float[]> before = crowns(items);
            crowns += weather.rainLight.crowns;
            onBody += canvas.onBody;
            for (float[] p : before) {
                for (int i = 0; i + 2 < p.length; i += 3) {
                    float dx = p[i] - v.x[0];
                    float dz = p[i + 2] - v.z[0];
                    farthest = Math.max(farthest, (float) Math.sqrt(dx * dx + dz * dz));
                }
            }
            // the car turned and moved on, as a frame between the ticks shows it
            float x0 = v.x[0];
            float z0 = v.z[0];
            int yaw = v.xz[0];
            v.xz[0] = yaw + 20;
            v.x[0] = x0 + 30F;
            v.z[0] = z0 + 50F;
            java.util.List<float[]> after = crowns(items);
            v.xz[0] = yaw;
            v.x[0] = x0;
            v.z[0] = z0;
            float sin = (float) Math.sin(Math.toRadians(20D));
            float cos = (float) Math.cos(Math.toRadians(20D));
            off = Math.max(off, after.size() == before.size() ? 0F : Float.MAX_VALUE);
            for (int j = 0; j < before.size() && j < after.size(); j++) {
                float[] b = before.get(j);
                float[] a = after.get(j);
                for (int i = 0; i + 2 < b.length; i += 3) {
                    float bx = b[i] - x0;
                    float bz = b[i + 2] - z0;
                    float x = x0 + 30F + bx * cos - bz * sin;
                    float z = z0 + 50F + bx * sin + bz * cos;
                    off = Math.max(off, Math.abs(a[i] - x) + Math.abs(a[i + 1] - b[i + 1]) + Math.abs(a[i + 2] - z));
                }
            }
        }
        canvas.race = null;
        check(F, "the rain's crowns stay on the car and are drawn among its polygons after the face they lie on",
                crowns >= 6 && within == crowns && onBody == 3 * crowns && farthest < 60F && off < 0.05F,
                crowns + " crowns in 6 ticks, " + within + " queued among the car's polygons, " + onBody
                        + " polygons on its body (a spike and two flecks each); the farthest corner " + n(farthest)
                        + " from the car's middle; turned 20 degrees and moved on, " + n(off)
                        + " from turned and moved with the car");
    }

    /** The crowns of {@code items} as the canvas keeps them in the world, where the car is now. */
    private java.util.List<float[]> crowns(java.util.List<Integer> items) {
        canvas.reset();
        canvas.keeping = true;
        for (int item : items) {
            weather.draw(canvas, item);
        }
        canvas.keeping = false;
        return new java.util.ArrayList<>(canvas.kept);
    }

    /**
     * What falls shows where light catches it (the owner's picks of
     * 2026-12-02, "Lit rain and splashes", and 2026-12-04, the streaks
     * clearly seen in the lights and only while they are on): at night, the
     * cars' lamps lit, the drops and flakes in a car's headlight beams and by
     * its tail lights are drawn bright and thick, more of them than the
     * pattern alone holds, and what falls in the dark faintly; by day the
     * headlights light nothing and the tail lights only while the car
     * brakes; raindrops against the sky are almost hidden, crowns bounce off
     * the cars, and a wrecked car's dead lamps light nothing.
     */
    private void litFall() {
        night = true;
        start(Weather.RAIN);
        for (int t = 0; t < 5; t++) {
            drive(8F, 0F, true);
        }
        // from ahead of the car, looking back along its beams; and from behind it, as the chase camera does
        int ahead = 0;
        int behind = 0;
        int lightOnly = 0;
        int red = 0;
        int crowns = 0;
        float[] cover = new float[2];
        int[] covered = new int[2];
        for (int f = 0; f < 6; f++) {
            drive(8F, 0F, true);
            frame(v.x[0], 140F, v.z[0] + 700F, 180F, 6F);
            ahead += weather.fall.glittering;
            crowns += weather.rainLight.crowns;
            canvas.keeping = true;
            frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
            canvas.keeping = false;
            behind += weather.fall.glittering;
            lightOnly += weather.fall.litOnly;
            red += lit(cover, covered);
        }
        float litCover = cover[1] / Math.max(1, covered[1]);
        float darkCover = cover[0] / Math.max(1, covered[0]);
        // snow at night: the flakes in the beams, drawn bigger than those in the dark
        start(Weather.SNOW);
        drive(8F, 0F, true);
        canvas.keeping = true;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        canvas.keeping = false;
        int flakes = weather.fall.glittering;
        float bigger = litBigger(v.x[0], 120F, v.z[0] - 500F);
        // a wrecked car's lamps are dead
        start(Weather.RAIN);
        java.util.Arrays.fill(v.wasted, true);
        drive(8F, 0F, true);
        frame(v.x[0], 140F, v.z[0] + 700F, 180F, 6F);
        int dead = weather.fall.glittering;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        dead += weather.fall.glittering;
        java.util.Arrays.fill(v.wasted, false);
        // by day: the headlights are off, the tail lights light the rain only while the car brakes
        night = false;
        start(Weather.RAIN);
        drive(8F, 0F, true);
        frame(v.x[0], 140F, v.z[0] + 700F, 180F, 6F);
        int dayAhead = weather.fall.glittering;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int dayBehind = weather.fall.glittering;
        v.down[0] = true;
        v.speed[0] = 8F;
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int braking = weather.fall.glittering;
        v.down[0] = false;
        v.speed[0] = 0F;
        start(Weather.SNOW);
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int dayFlakes = weather.fall.glittering;
        // looking up, with the sky behind the rain, and down at the ground
        start(Weather.RAIN);
        drive(8F, 0F, true);
        frame(v.x[0] + 3000F, 100F, v.z[0], 90F, -25F);
        int sky = weather.fall.skyBacked;
        int up = weather.fall.shown;
        frame(v.x[0] + 3000F, -300F, v.z[0], 90F, 30F);
        int groundSky = weather.fall.skyBacked;
        int down = weather.fall.shown;
        check(F, "at night the rain and snow are seen clearly in the car lights, by day only by a braking car's",
                ahead >= 6 * 60 && behind >= 6 * 60 && lightOnly >= behind / 2 && red >= 6 * 10
                        && litCover >= LIT_COVER_LEAST && litCover >= 4F * darkCover && flakes >= 120 && bigger >= 2.5F
                        && dead == 0 && dayAhead == 0 && dayBehind == 0 && braking >= 10 && dayFlakes == 0,
                "at night " + ahead + " drops lit in 6 frames from ahead and " + behind + " from behind (" + lightOnly
                        + " only seen in the light, " + red + " red by the tail lights), lit ones covering "
                        + n(litCover) + " of their pixels and those in the dark " + n(darkCover) + "; " + flakes
                        + " flakes lit in a frame of snow, " + n(bigger) + " times the size of those in the dark; "
                        + dead + " lit by wrecked cars; by day " + dayAhead
                        + " lit from ahead, " + dayBehind + " from behind, " + braking + " while braking, "
                        + dayFlakes + " flakes");
        check(F, "rain hides against the sky and bounces off the cars", crowns >= 3 && sky > up / 2
                && groundSky < down / 2,
                crowns + " crowns on the cars; looking up " + sky + " of " + up + " drops against the sky, looking"
                        + " down " + groundSky + " of " + down);
        ExtrasCheck.waiting(F, "the owner signs off the rain and snow in the car lights", "the owner drives a night"
                + " race in the rain and one in the snow and says whether the streaks of rain and the flakes in the"
                + " headlights and by the tail lights read clearly");
    }

    /**
     * No car is favoured (night, "Every racer's lights work"): at night in
     * the rain five cars stand side by side within 2,000 of the eye, which
     * looks along their beams from behind, and the drops each car's lights
     * light are counted over six frames: the least lit car's no fewer than
     * half the player's. Each lit region has an even share of the lit
     * drops a frame shows, so the first car's beams cannot take them all.
     */
    private void noCarFavoured() {
        night = true;
        start(Weather.RAIN);
        v.fit(5);
        v.cars = 5;
        for (int c = 0; c < 5; c++) {
            v.x[c] = c == 0 ? 0F : (c <= 2 ? -1F : 1F) * 380F * ((c - 1) % 2 + 1);
            v.y[c] = 220F;
            v.z[c] = 0F;
            v.topSpeed[c] = 200F;
            v.grounded[c] = true;
            v.wasted[c] = false;
        }
        weather.raceStarted(v);
        weather.fall.countShared = true;
        int[] lit = new int[5];
        for (int f = 0; f < 6; f++) {
            ticks(BEAM_APART);
            frame(0F, 40F, -900F, 0F, 8F);
            for (int c = 0; c < 5; c++) {
                lit[c] += c < weather.fall.sharedByCar.length ? weather.fall.sharedByCar[c] : 0;
            }
        }
        int least = Integer.MAX_VALUE;
        for (int c = 1; c < 5; c++) {
            least = Math.min(least, lit[c]);
        }
        check(F, "no car is favoured: five cars at night in the rain, the least lit with no less than half the"
                + " player's lit drops", lit[0] > 0 && least * 2 >= lit[0],
                "lit drops by car over 6 frames " + java.util.Arrays.toString(lit) + ", the least " + least
                        + " against the player's " + lit[0]);
    }

    /**
     * The rain in the player's lights is as full as when only the player lit
     * it (weather; the owner, 2026-12-10: "the amount of raindrops that
     * headlights highlight has lessened"): seven cars side by side at night
     * in the rain, the eye behind the player's, the drops the player's
     * lights light counted over six frames with every car's lamps lit and
     * with only the player's (the others wasted): with all lit at least 95%
     * of alone, and the least lit other car still half the player's.
     */
    private void playerLitAsAlone() {
        int[][] lit = new int[2][7];
        for (int run = 0; run < 2; run++) {
            night = true;
            start(Weather.RAIN);
            v.fit(7);
            v.cars = 7;
            for (int c = 0; c < 7; c++) {
                v.x[c] = c == 0 ? 0F : (c % 2 == 0 ? -1F : 1F) * 380F * ((c + 1) / 2);
                v.y[c] = 220F;
                v.z[c] = 0F;
                v.topSpeed[c] = 200F;
                v.grounded[c] = true;
                v.wasted[c] = run == 1 && c > 0;
            }
            weather.raceStarted(v);
            weather.fall.countShared = true;
            for (int f = 0; f < 6; f++) {
                ticks(BEAM_APART);
                frame(0F, 40F, -900F, 0F, 8F);
                for (int c = 0; c < 7; c++) {
                    lit[run][c] += c < weather.fall.sharedByCar.length ? weather.fall.sharedByCar[c] : 0;
                }
            }
        }
        int least = Integer.MAX_VALUE;
        for (int c = 1; c < 7; c++) {
            if (Math.abs(v.x[c]) <= 2000F) {
                least = Math.min(least, lit[0][c]);
            }
        }
        boolean full = lit[1][0] > 0 && lit[0][0] >= 0.95F * lit[1][0];
        check(F, "the rain in the player's lights is as full as when only the player lit it, the others still half the"
                + " player's", full && least * 2 >= lit[0][0],
                "the player's lit drops over 6 frames: " + lit[0][0] + " with all seven cars lit, " + lit[1][0]
                        + " with only the player's (" + n(lit[1][0] == 0 ? 0F : 100F * lit[0][0] / lit[1][0])
                        + "%); the least lit other car " + least + "; all " + java.util.Arrays.toString(lit[0]));
    }

    /** The frames the beam check counts the lit drops over. */
    private static final int BEAM_FRAMES = 16;
    /** Ticks between those frames. */
    private static final int BEAM_APART = 12;

    /**
     * A headlight's beam reaches far and fades out smoothly (weather, "A
     * headlight's beam reaches far and fades out smoothly"; the owner,
     * 2026-12-05: "Further out, and smoother at the ends"): at night a car
     * stands in the rain and in the snow, seen from behind and above so all
     * of its beams are in the picture, and the drops or flakes its
     * headlights light are counted, and how brightly, in eight slices along
     * the beams (from the lamps to their end) and eight across them (from
     * their middle to their edge, over their first half), and in one slice
     * past their end and one ring past their edge, as if they went on. Lit
     * drops are seen at least twice as far as the beam reached before (1,300
     * units) and many beyond 2,000; none are lit past the end or the edge;
     * and from the brightest part to the end and to the edge both how many
     * are lit and how brightly fall off step by step, no slice under half the
     * one before it ({@link #fallsOff}). How many are lit is taken for the
     * room each slice has: the slices farther out are bigger, as the cone
     * widens, so they hold more drops in all however few of them are lit.
     */
    private void beamFades() {
        StringBuilder said = new StringBuilder();
        boolean fades = true;
        for (int kind : new int[] {Weather.RAIN, Weather.SNOW}) {
            night = true;
            start(kind);
            // eight slices inside the beams and, last, one past their end (or edge)
            int[] alongLit = new int[9];
            float[] alongLight = new float[9];
            int[] acrossLit = new int[9];
            float[] acrossLight = new float[9];
            float[] alongDrawn = new float[9];
            float[] acrossDrawn = new float[9];
            float farthest = 0F;
            int beyond = 0;
            for (int t = 0; t < 3; t++) {
                drive(0F, 0F, true);
            }
            canvas.keeping = true;
            for (int f = 0; f < BEAM_FRAMES; f++) {
                // frames well apart, so each holds drops or flakes of its own (a flake falls only a few units a
                // tick: frames a tick apart count the same ones over and over)
                for (int t = 0; t < BEAM_APART; t++) {
                    drive(0F, 0F, true);
                }
                frame(v.x[0], 40F, v.z[0] - 700F, 0F, 6F);
                drawnIn(alongDrawn, acrossDrawn, kind == Weather.SNOW);
                Fall fall = weather.fall;
                for (int i = 0; i < fall.shown; i++) {
                    if (fall.shine[i] <= Fall.GLITTERS || fall.shineRgb[i] != RainLight.HEAD_RGB) {
                        continue;
                    }
                    float along = slices(fall.sx[i], fall.sy[i], fall.sz[i]);
                    if (along < 0F) {
                        continue;
                    }
                    if (slice[0] >= 0) {
                        alongLit[slice[0]]++;
                        alongLight[slice[0]] += fall.shine[i];
                    }
                    if (slice[1] >= 0) {
                        acrossLit[slice[1]]++;
                        acrossLight[slice[1]] += fall.shine[i];
                    }
                    farthest = Math.max(farthest, along);
                    if (along > 2000F) {
                        beyond++;
                    }
                }
            }
            canvas.keeping = false;
            // the room the light's own drops have in each slice: they lie evenly through it
            float[] alongRoom = new float[9];
            float[] acrossRoom = new float[9];
            litRoom(alongRoom, acrossRoom);
            Falloff alongIt = fallsOff(alongLit, alongLight, alongDrawn, alongRoom);
            Falloff acrossIt = fallsOff(acrossLit, acrossLight, acrossDrawn, acrossRoom);
            boolean far = farthest >= 2F * 1300F && beyond >= BEAM_FRAMES * 8;
            fades &= far && alongIt.falls() && acrossIt.falls();
            said.append(kind == Weather.RAIN ? "rain: " : "; snow: ").append("lit as far as ").append(n(farthest))
                    .append(" units, ").append(beyond).append(" lit beyond 2,000 in ").append(BEAM_FRAMES)
                    .append(" frames; along the beams ")
                    .append(alongIt.said()).append("; across them ").append(acrossIt.said());
        }
        night = false;
        check(F, "at night a headlight's beam reaches far and fades out smoothly towards its end and its edges",
                fades, said.toString());
        ExtrasCheck.waiting(F, "the owner signs off the beams", "the owner drives a night race in the rain and one"
                + " in the snow and says whether the beams reach far and fade out naturally");
    }

    /**
     * Into {@code along} and {@code across}, slice by slice as
     * {@link #beamFades} cuts car 0's beams: how much of their pixels the
     * lit drops drawn in the frame cover, added up, each where it is (a
     * streak's front, between its first two corners; a flake's first
     * corner), as they are counted.
     */
    private void drawnIn(float[] along, float[] across, boolean flakes) {
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (c.length != 12 || canvas.keptGlow.get(j) <= 0F) {
                continue; // a lit drop is four corners, glowing
            }
            if (flakes) {
                slices(c[0], c[1], c[2]);
            } else {
                slices((c[0] + c[3]) / 2F, (c[1] + c[4]) / 2F, (c[2] + c[5]) / 2F);
            }
            add(along, across, canvas.keptCoverage.get(j));
        }
    }

    /**
     * Into {@code along} and {@code across}, slice by slice as
     * {@link #beamFades} cuts car 0's beams: the room, cubic units, where
     * the light's own drops may fall ({@link Fall#inLitRoom}).
     */
    private void litRoom(float[] along, float[] across) {
        float step = 10F;
        float cell = step * step * step;
        float side = RainLight.LAMP_WIDE + RainLight.BEAM_LONG * RainLight.BEAM_OPENS + step;
        for (float x = v.x[0] - side; x <= v.x[0] + side; x += step) {
            for (float z = v.z[0]; z <= v.z[0] + RainLight.BEAM_LONG + 100F; z += step) {
                for (float y = Fall.GROUND - 2F * Fall.BEAM_HIGH; y <= Fall.GROUND; y += step) {
                    if (weather.fall.inLitRoom(x, y, z)) {
                        slices(x, y, z);
                        add(along, across, cell);
                    }
                }
            }
        }
    }

    /* the slice along car 0's beams and the ring across them that the last slices() found, -1 for none */
    private final int[] slice = new int[2];

    /**
     * Where {@code (x, y, z)} lies in {@link #beamFades}' slices of car 0's
     * beams, into {@link #slice}: the eighth of their length (or, 8, the
     * slice past their end), if it is inside them, and the eighth of the way
     * from their middle to their edge (or, 8, the ring past it), if it is in
     * their first half. Returns how far along them it is, or -1 if it is
     * behind the lamps, past the slice beyond their end or past the ring
     * beyond their edge.
     */
    private float slices(float x, float y, float z) {
        slice[0] = -1;
        slice[1] = -1;
        // 0 on a beam's middle, 1 at its edge
        float r = (float) Math.sqrt(weather.rainLight.beamOff(0, x, y, z));
        float along = weather.rainLight.beamAlong;
        int a = (int) (along / (RainLight.BEAM_LONG / 8F));
        if (along <= 0F || a > 8 || r >= 9F / 8F) {
            return -1F;
        }
        if (r < 1F) {
            slice[0] = a;
        }
        if (along < RainLight.BEAM_LONG / 2F) {
            slice[1] = (int) (r * 8F);
        }
        return along;
    }

    /** Adds {@code amount} to the slice along and the ring across that {@link #slices} last found. */
    private void add(float[] along, float[] across, float amount) {
        if (slice[0] >= 0) {
            along[slice[0]] += amount;
        }
        if (slice[1] >= 0) {
            across[slice[1]] += amount;
        }
    }

    /**
     * How slices of a beam fall off from its brightest part: {@code falls}
     * whether, from the slice with the most light for its room on, each
     * slice lights no more of the drops its room holds than the one before,
     * nor more brightly (give or take what chance allows: two standard
     * deviations of its count), nor fewer than half as many or half as
     * brightly; drawn, the lit drops of the last slice inside cover at most
     * {@link #FADED} of what those of the brightest do for their room, so no
     * edge shows where the lit streaks stop; and none past the end is lit.
     * And the numbers, for the check's line.
     */
    private record Falloff(boolean falls, String said) {
    }

    /** At a beam's end and edge the lit drops drawn cover at most this share of what they cover at its brightest, for their room. */
    private static final float FADED = 1F / 20F;

    /**
     * The {@link Falloff} of slices that lit {@code lit} drops each in
     * {@link #BEAM_FRAMES} frames, {@code light} their brightness added up,
     * drawn covering {@code drawn} of a pixel added up, where the light's own
     * drops have {@code room} cubic units ({@link #litRoom}), the last past
     * the end. The slices farther out are bigger, as the cone widens, so it
     * is how many are lit for their room that falls off with the light, not
     * how many in all.
     */
    private static Falloff fallsOff(int[] lit, float[] light, float[] drawn, float[] room) {
        int end = lit.length - 1;
        float[] many = new float[end];
        float[] mean = new float[end];
        float[] covers = new float[end];
        int brightest = 0;
        for (int k = 0; k < end; k++) {
            // in each 100-unit cube of the slice's room, a frame
            float cubes = room[k] * BEAM_FRAMES / 1e6F;
            many[k] = room[k] > 0F ? lit[k] / cubes : 0F;
            covers[k] = room[k] > 0F ? drawn[k] / cubes : 0F;
            mean[k] = light[k] / Math.max(1, lit[k]);
            if (many[k] * mean[k] > many[brightest] * mean[brightest]) {
                brightest = k;
            }
        }
        StringBuilder slices = new StringBuilder();
        StringBuilder counted = new StringBuilder();
        StringBuilder cover = new StringBuilder();
        String wrong = null;
        for (int k = 0; k < end; k++) {
            slices.append(k == 0 ? "" : ", ").append(n(many[k])).append(" at ").append(n(mean[k]));
            counted.append(k == 0 ? "" : ", ").append(lit[k]);
            cover.append(k == 0 ? "" : ", ").append(n(covers[k]));
            if (k <= brightest || wrong != null) {
                continue;
            }
            // the counting's own spread (two standard deviations of a count this size) allowed both ways: a slice
            // is only called rising, or halving, beyond what chance alone gives
            float chance = 1F + 2F / (float) Math.sqrt(Math.max(1, lit[k]));
            if (lit[k] == 0 || many[k] * 2F * chance < many[k - 1] || mean[k] * 2F * chance < mean[k - 1]) {
                wrong = "halving at slice " + (k + 1);
            } else if (many[k] > many[k - 1] * chance || mean[k] > mean[k - 1] * chance) {
                wrong = "rising at slice " + (k + 1);
            }
        }
        float last = covers[end - 1] / Math.max(1e-6F, covers[brightest]);
        if (wrong == null && last > FADED) {
            wrong = "still drawn plainly in the last slice";
        }
        boolean falls = wrong == null && lit[end] == 0;
        String said = (falls ? "falling step by step" : wrong != null ? wrong : "lit beyond it") + " from slice "
                + (brightest + 1) + ": " + slices + " lit in each 100-unit cube of their room a frame, at that"
                + " brightness (" + counted + " in all), drawn covering " + cover + " of a pixel there (the last "
                + n(last) + " of the brightest); beyond it " + lit[end];
        return new Falloff(falls, said);
    }

    /**
     * By day what a braking car's tail lights light is faint (weather,
     * "Lights that are off light no rain or snow"; the owner, 2026-12-05:
     * "too pronounced during daytime stages. Should be more faint"): a car
     * brakes in the rain and in the snow, once on a day stage and once on a
     * night stage, seen from behind; by day at most a third as many drops
     * or flakes are lit by its tail lights as at night, each lit at most
     * half as brightly.
     */
    private void faintByDay() {
        StringBuilder said = new StringBuilder();
        boolean faint = true;
        for (int kind : new int[] {Weather.RAIN, Weather.SNOW}) {
            float[] day = braked(kind, false);
            float[] dark = braked(kind, true);
            faint &= day[0] > 0F && day[0] * 3F <= dark[0] && day[1] * 2F <= dark[1];
            said.append(kind == Weather.RAIN ? "rain: " : "; snow: ").append(n(day[0])).append(" lit by day at ")
                    .append(n(day[1])).append(" on average, ").append(n(dark[0])).append(" at night at ")
                    .append(n(dark[1]));
        }
        check(F, "by day a braking car's tail lights light the rain and snow faintly, far less than at night", faint,
                said + " (6 frames each)");
    }

    /**
     * A car braking in weather {@code kind}, at night or by day, seen from
     * behind for six frames: how many drops or flakes its tail lights light
     * ({@code [0]}) and how brightly on average ({@code [1]}).
     */
    private float[] braked(int kind, boolean atNight) {
        night = atNight;
        start(kind);
        v.down[0] = true;
        v.speed[0] = 8F;
        int lit = 0;
        float light = 0F;
        for (int f = 0; f < 6; f++) {
            drive(8F, 0F, true);
            frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
            Fall fall = weather.fall;
            for (int i = 0; i < fall.shown; i++) {
                if (fall.shine[i] > Fall.GLITTERS && fall.shineRgb[i] == RainLight.TAIL_RGB) {
                    lit++;
                    light += fall.shine[i];
                }
            }
        }
        v.down[0] = false;
        v.speed[0] = 0F;
        night = false;
        return new float[] {lit, lit == 0 ? 0F : light / lit};
    }

    /**
     * Only lamps that light light what falls (weather, "Lights that are off
     * light no rain or snow"): at night a car whose headlights a hard hit
     * broke lights no rain or snow with them while its tail lights still
     * glow behind it, one whose tail lights broke lights nothing with those,
     * and by day a car that reverses with the brake key held lights nothing,
     * its brake lamps staying dark, while braking going forward lights the
     * rain. With Damage and heat off the car is drawn with no brake lamps:
     * by day braking lights nothing, and at night the tail lights glow as
     * they do rolling.
     */
    private void lampsThatLight() {
        night = true;
        // the headlights broken, in the rain and in the snow
        start(Weather.RAIN);
        weather.rainLight.lamps = (car, rear) -> rear;
        int[] noHeads = litByLamps();
        start(Weather.SNOW);
        weather.rainLight.lamps = (car, rear) -> rear;
        int[] noHeadsSnow = litByLamps();
        // the tail lights broken
        start(Weather.RAIN);
        weather.rainLight.lamps = (car, rear) -> !rear;
        int[] noTails = litByLamps();
        // by day: reversing with the brake key held, then braking going forward
        night = false;
        start(Weather.RAIN);
        v.down[0] = true;
        v.speed[0] = -8F;
        for (int t = 0; t < 5; t++) {
            drive(-8F, 0F, true);
        }
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int reversing = weather.fall.glittering;
        v.speed[0] = 8F;
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int braking = weather.fall.glittering;
        v.down[0] = false;
        v.speed[0] = 0F;
        // the same braking with Damage and heat off: the car is drawn with no brake lamps, so nothing is lit
        int noBrakeLamps = withoutBrakeLamps(Weather.RAIN, true)[0];
        int noBrakeLampsSnow = withoutBrakeLamps(Weather.SNOW, true)[0];
        // and at night: the tail lights glow as they do rolling, not as brake lamps
        night = true;
        int nightBraking = withoutBrakeLamps(Weather.RAIN, true)[1];
        int nightRolling = withoutBrakeLamps(Weather.RAIN, false)[1];
        night = false;
        check(F, "only lamps that light light the rain and snow: broken ones, a reversing car's and brake lamps"
                + " not drawn do not",
                noHeads[0] == 0 && noHeadsSnow[0] == 0 && noHeads[1] >= 10 && noTails[1] == 0 && noTails[0] >= 30
                        && reversing == 0 && braking >= 10 && noBrakeLamps == 0 && noBrakeLampsSnow == 0
                        && nightRolling >= 10 && nightBraking == nightRolling,
                "headlights broken: " + noHeads[0] + " drops and " + noHeadsSnow[0] + " flakes lit by them, "
                        + noHeads[1] + " drops by the tail lights; tail lights broken: " + noTails[1]
                        + " drops lit by them, " + noTails[0] + " by the headlights; by day " + reversing
                        + " lit while reversing with the brake key held, " + braking + " while braking; with no"
                        + " brake lamps drawn (Damage and heat off) " + noBrakeLamps + " drops and "
                        + noBrakeLampsSnow + " flakes lit by day while braking, at night " + nightBraking
                        + " red while braking and " + nightRolling + " rolling");
    }

    /**
     * The light itself in the wet air (the owner, 2026-12-10): at night a
     * standing car's headlights are a haze along their beams and its tail
     * lights red halos, seen from ahead and from behind, in rain and snow;
     * by day a rolling car shows neither, a braking one only its halos; a
     * lit streak is a fine line, its drops glinting unevenly.
     */
    private void lightInTheAir() {
        int[] nightRain = haze(Weather.RAIN, true, false);
        int[] nightSnow = haze(Weather.SNOW, true, false);
        int[] dayRolling = haze(Weather.RAIN, false, false);
        int[] dayBraking = haze(Weather.RAIN, false, true);
        night = false;
        check(F, "at night the beams are a haze and the tail lights red halos in the rain and snow; by day only a"
                + " braking car's halos",
                nightRain[0] >= 8 && nightRain[1] >= 2 && nightSnow[0] >= 8 && nightSnow[1] >= 2
                        && dayRolling[0] == 0 && dayRolling[1] == 0 && dayBraking[0] == 0 && dayBraking[1] >= 2
                        && Fall.LIT_WIDER <= 0.5F && Fall.GLINT_LEAST < 0.7F,
                "night rain: " + nightRain[0] + " haze sheets, " + nightRain[1] + " halos; night snow: "
                        + nightSnow[0] + ", " + nightSnow[1] + "; by day rolling " + dayRolling[0] + ", "
                        + dayRolling[1] + ", braking " + dayBraking[0] + ", " + dayBraking[1]
                        + "; a lit streak " + Fall.LIT_WIDER + " wider, its glint from " + Fall.GLINT_LEAST);
    }

    /** Haze sheets ({@code [0]}) and halos ({@code [1]}) drawn of a car in weather {@code kind}, seen from ahead and from behind. */
    private int[] haze(int kind, boolean atNight, boolean brake) {
        night = atNight;
        start(kind);
        v.down[0] = brake;
        v.speed[0] = brake ? 8F : 0F;
        drive(brake ? 8F : 0F, 0F, true);
        int[] out = new int[2];
        frame(v.x[0], 140F, v.z[0] + 700F, 180F, 6F);
        out[0] += weather.rainLight.hazed;
        out[1] += weather.rainLight.haloed;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        out[0] += weather.rainLight.hazed;
        out[1] += weather.rainLight.haloed;
        v.down[0] = false;
        v.speed[0] = 0F;
        return out;
    }

    /**
     * A car drawn with no brake lamps (Damage and heat off) going forward in
     * weather {@code kind}, braking or not, seen from behind: how many drops
     * or flakes are lit ({@code [0]}) and how many of them red ({@code [1]}).
     */
    private int[] withoutBrakeLamps(int kind, boolean brake) {
        start(kind);
        weather.rainLight.brakeLamps = car -> false;
        v.down[0] = brake;
        v.speed[0] = 8F;
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        int[] out = {weather.fall.glittering, weather.fall.glitteringRed};
        v.down[0] = false;
        v.speed[0] = 0F;
        return out;
    }

    /**
     * The car rolls on for five ticks; then, seen from ahead of it and from
     * behind it, how many drops or flakes its headlights light ({@code [0]})
     * and its tail lights ({@code [1]}), both views added up.
     */
    private int[] litByLamps() {
        for (int t = 0; t < 5; t++) {
            drive(8F, 0F, true);
        }
        int[] out = new int[2];
        frame(v.x[0], 140F, v.z[0] + 700F, 180F, 6F);
        out[0] += weather.fall.glittering - weather.fall.glitteringRed;
        out[1] += weather.fall.glitteringRed;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 6F);
        out[0] += weather.fall.glittering - weather.fall.glitteringRed;
        out[1] += weather.fall.glitteringRed;
        return out;
    }

    /**
     * Of the polygons kept in the last frame, those the fall drew: how much
     * of their pixels the lit ones ({@code [1]}) and the others ({@code [0]})
     * cover, added up in {@code cover} and counted in {@code covered}; and
     * how many are lit red.
     */
    /**
     * Of the flakes kept in the last frame, seen from {@code (x, y, z)}, as
     * far off as the beams reach: how many times as much of the view the
     * middle lit one fills as the middle one in the dark (each flake's area
     * over its distance squared; the middle ones, so the few streamers of
     * spindrift, also four corners drawn moving, do not count).
     */
    private float litBigger(float x, float y, float z) {
        java.util.List<java.util.List<Float>> sizes = java.util.List.of(new java.util.ArrayList<>(),
                new java.util.ArrayList<>());
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (c.length != 9 || !canvas.keptMoving.get(j)) {
                continue; // a flake is a triangle, drawn moving
            }
            // half the cross of two sides is the triangle's area
            float ax = c[3] - c[0];
            float ay = c[4] - c[1];
            float az = c[5] - c[2];
            float bx = c[6] - c[0];
            float by = c[7] - c[1];
            float bz = c[8] - c[2];
            float cx = ay * bz - az * by;
            float cy = az * bx - ax * bz;
            float cz = ax * by - ay * bx;
            float area = (float) Math.sqrt(cx * cx + cy * cy + cz * cz) / 2F;
            float dx = (c[0] + c[3] + c[6]) / 3F - x;
            float dy = (c[1] + c[4] + c[7]) / 3F - y;
            float dz = (c[2] + c[5] + c[8]) / 3F - z;
            float far = dx * dx + dy * dy + dz * dz;
            if (far >= 400F * 400F && far <= 1600F * 1600F) {
                sizes.get(canvas.keptGlow.get(j) > 0F ? 1 : 0).add(area / far);
            }
        }
        if (sizes.get(0).isEmpty() || sizes.get(1).isEmpty()) {
            return 0F;
        }
        for (java.util.List<Float> l : sizes) {
            java.util.Collections.sort(l);
        }
        return sizes.get(1).get(sizes.get(1).size() / 2) / Math.max(1e-12F, sizes.get(0).get(sizes.get(0).size() / 2));
    }

    private int lit(float[] cover, int[] covered) {
        int red = 0;
        for (int j = 0; j < canvas.kept.size(); j++) {
            if (canvas.kept.get(j).length != 12) {
                continue; // a drop is four corners
            }
            boolean glows = canvas.keptGlow.get(j) > 0F;
            int k = glows ? 1 : 0;
            cover[k] += canvas.keptCoverage.get(j);
            covered[k]++;
            int rgb = canvas.keptColor.get(j);
            if (glows && (rgb >> 16 & 0xff) > (rgb >> 8 & 0xff) + 60) {
                red++;
            }
        }
        return red;
    }

    /** The wet tarmac shows the cars' lights (not on dirt); fast cars throw rooster tails and bow spray. */
    private void wetRoad() {
        start(Weather.RAIN);
        for (int t = 0; t < 5; t++) {
            drive(8F, 0F, true);
        }
        int slowTails = weather.wet.tails + weather.wet.bows;
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 10F);
        int mirrored = weather.reflections.drawnCars;
        int tail = weather.reflections.drawnLights;
        boolean coasting = weather.reflections.glowed;
        v.down[0] = true;
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 10F);
        boolean braking = weather.reflections.glowed;
        v.down[0] = false;
        frame(v.x[0], 120F, v.z[0] + 600F, 180F, 10F);
        int head = weather.reflections.drawnLights;
        int tails = 0;
        int bows = 0;
        for (int t = 0; t < 40; t++) {
            drive(60F, 0F, true);
            tails += weather.wet.tails;
            bows += weather.wet.bows;
        }
        drive(60F, 0F, false);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 10F);
        int inAir = weather.reflections.drawnCars;
        start(Weather.SNOW);
        drive(8F, 0F, true);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 10F);
        int inSnow = weather.reflections.drawnCars;
        // on dirt: no shine
        start(Weather.RAIN);
        drive(8F, 0F, true);
        java.util.Arrays.fill(v.surface, 1);
        weather.reflections.tick(v);
        frame(v.x[0], 120F, v.z[0] - 500F, 0F, 10F);
        int onDirt = weather.reflections.drawnCars;
        check(F, "the wet tarmac shows the cars' lights, nothing on dirt", mirrored == 1 && tail == 2 && !coasting
                && braking && head == 2 && inAir == 0 && inSnow == 0 && onDirt == 0,
                mirrored + " car's lights on the road with " + tail + " streaks from its tail lights seen from"
                        + " behind (glowing while it brakes: " + braking + ", coasting: " + coasting + "), " + head
                        + " from its headlights seen from ahead; " + inAir + " under a car in the air, " + inSnow
                        + " in snow, " + onDirt + " on dirt");
        check(F, "a fast car throws a rooster tail and bow spray", tails >= 20 && bows >= 8 && slowTails == 0,
                tails + " puffs of rooster tail and " + bows + " of bow spray in 40 ticks at 60 a tick; "
                        + slowTails + " at 8 a tick");
    }

    /**
     * A computer car far from every player presses a rut under each of its four wheels, as a player's car does;
     * when the ruts fill every tile there is room for, the ruts a player can see are the last to go.
     */
    private void everyCarPresses() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true); // the player's own ruts, from 0 to 1200
        }
        float mineX = v.x[0] - 40F;
        float mineZ = v.z[0] - 600F;
        float myBed = snow.field.height(mineX, mineZ);
        // car 1, a computer car, well past the distance what it throws up is drawn within, drives on with every
        // wheel down
        float far = Snow.SEEN_WITHIN * 2F;
        v.x[1] = 0F;
        v.z[1] = far;
        for (int t = 0; t < 30; t++) {
            driveFar(40F);
        }
        float pressedAt = v.z[1] - 600F;
        int pressed = 0;
        StringBuilder floors = new StringBuilder();
        for (int w = 0; w < RaceView.WHEELS; w++) {
            float x = v.x[1] + tread(w);
            float bed = snow.field.height(x, pressedAt);
            float rut = topAt(snow, x, pressedAt);
            if (rut < bed * 0.5F) {
                pressed++;
            }
            floors.append(w == 0 ? "" : ", ").append(n(rut)).append(" in ").append(n(bed));
        }
        // on until every tile is taken, and a few ticks more: new ruts take the place of the oldest out of sight
        int full = -1;
        for (int t = 30; t < 1000 && full < 0; t++) {
            driveFar(130F);
            full = snow.press.tiles() >= SnowPress.MOST_TILES ? t : -1;
        }
        for (int t = 0; t < 40; t++) {
            driveFar(130F);
        }
        float mine = topAt(snow, mineX, mineZ);
        check(F, "every car presses its ruts, near a player or far", pressed == RaceView.WHEELS
                && full > 0 && mine < myBed - 2F,
                pressed + " of the computer car's " + RaceView.WHEELS + " wheels pressed a rut " + n(far)
                        + " from the player (each rut's floor in the bed's top, 600 back: " + floors + "); every one"
                        + " of the " + SnowPress.MOST_TILES + " tiles taken after " + full + " ticks, and 40 ticks"
                        + " on the player's own rut 600 behind it still " + n(mine) + " up in a bed " + n(myBed)
                        + " up, filling in with the snowfall (it is in sight)");
    }

    /**
     * The frames between ticks see a trench kept at a tick from where the camera has moved to since (the card's
     * played frames, 2026-12-12: sky through a trench's own walls and floor): every face of the pressed snow turned
     * to the eye of such a frame was drawn at the tick, the camera moved as a fast car's does in a tick, ahead,
     * aside, up and down.
     */
    private void trenchWallsBetweenTicks() {
        backCars = "check";
        lowCars = true;
        start(Weather.SNOW);
        backCars = null;
        lowCars = false;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        v.x[0] = 61000F;
        v.z[0] = -47000F;
        for (int t = 0; t < 30; t++) {
            drive(40F, t < 15 ? 0F : 14F, true);
        }
        float ex = v.x[0] + 30F;
        float ez = v.z[0] - 800F;
        float[][] moves = {{0F, 0F, 220F}, {200F, 0F, 100F}, {-200F, 0F, 100F}, {0F, -80F, 200F}, {0F, 60F, 200F},
                {150F, -60F, -150F}};
        Set<String> atTick = new HashSet<>();
        for (float[] c : pressFaces(snow, ex, 120F, ez)) {
            atTick.add(faceKey(c));
        }
        int facing = 0;
        int missing = 0;
        for (float[] m : moves) {
            float mx = ex + m[0];
            float my = 120F + m[1];
            float mz = ez + m[2];
            for (float[] c : pressFaces(snow, mx, my, mz)) {
                if (c.length != 9 || !turnedTo(c, mx, my, mz) || !nearBoth(c, ex, ez, mx, mz)) {
                    continue;
                }
                facing++;
                missing += atTick.contains(faceKey(c)) ? 0 : 1;
            }
        }
        canvas.keeping = false;
        check(F, "a trench kept at a tick shows whole from where the camera moves to before the next", facing > 2000
                && missing == 0, missing + " of " + facing + " faces of pressed snow turned to the eye of a frame"
                + " between ticks were left out at the tick (the eye moved up to 250 ahead, aside, up and down; "
                + atTick.size() + " faces drawn at the tick)");
    }

    /**
     * Where the tiles' cap has let a tile of a trench go (the oldest, on Ultra often in sight), the trench in the
     * next tile rises to the bed at their edge: no slit between it and the bed beside it (the card's frames of
     * fa92097, i2 034: a long white slit beside the trench after another car pushed the player's).
     */
    private void trenchBesideATileLetGo() {
        backCars = "check";
        lowCars = true;
        start(Weather.SNOW);
        backCars = null;
        lowCars = false;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        v.x[0] = 61000F;
        v.z[0] = -47000F;
        float from = v.z[0];
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true);
        }
        float side = snow.press.tileSide();
        float border = (float) Math.ceil((from + 400F) / side) * side;
        snow.press.forget(v.x[0], border - side / 2F); // the tile before the edge goes: the one after keeps its rut
        canvas.keeping = true;
        frame(v.x[0] + 30F, 100F, border - 500F, 0F, 0F, WeatherFeature.SNOW_FIELD_ITEM,
                WeatherFeature.SNOW_FIELD_ITEM + 1);
        canvas.keeping = false;
        float worst = 0F;
        float deepest = Float.NaN;
        int met = 0;
        for (float x = v.x[0] - 70F; x <= v.x[0] + 70F; x += 2F) {
            float tile = drawnTop(x, border + 0.1F, true);
            float bed = drawnTop(x, border - 0.1F, false);
            if (Float.isNaN(tile) || Float.isNaN(bed)) {
                continue;
            }
            met++;
            worst = Math.max(worst, bed - tile);
            float floor = drawnTop(x, border + side / 2F, true);
            deepest = Float.isNaN(deepest) || floor < deepest ? floor : deepest;
        }
        check(F, "where the tiles' cap lets a trench's tile go, the trench rises to the bed beside it", met >= 40
                && worst < 2F && deepest < SnowBed.deep(weather.depth) * 0.5F,
                "across the edge of the tile let go, " + met + " points: the bed stands at most " + n(worst)
                        + " over the pressed tile's edge (the rut inside it " + n(deepest) + " high, the bed "
                        + n(SnowBed.deep(weather.depth)) + " deep)");
    }

    /**
     * With every tile kept, the next one pressed takes the place of one no player sees, else of the one farthest from
     * the players, never one drawn whole beside a player's car: seven cars fill the cap in seconds, and letting the
     * oldest go left a flat plate across the trench behind a held-up player's car and took trenches away in view (the
     * card's frames of fa92097 and d97f00b).
     */
    private void capLetsAFarTileGo() {
        start(Weather.SNOW);
        ticks(2);
        SnowPress press = weather.snow.press;
        int ultra = SnowPress.CELL_BY.length - 1;
        press.quality(ultra);
        float side = press.tileSide();
        float drawn = SnowPress.SEEN_BY[ultra] + 800F;
        float marks = SnowPress.MARKS_BY[ultra];
        int most = SnowPress.TILES_BY[ultra];
        // all in sight: 100 round the player pressed first, then 100 past where tiles are drawn whole, then the rest
        java.util.List<float[]> near = new java.util.ArrayList<>();
        java.util.List<float[]> ring = new java.util.ArrayList<>();
        java.util.List<float[]> rest = new java.util.ArrayList<>();
        int reach = (int) (marks / side);
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                float x = (i + 0.5F) * side;
                float z = (j + 0.5F) * side;
                float d = (float) Math.hypot(x, z);
                if (d <= marks - side) {
                    (d < 600F && near.size() < 100 ? near : d > drawn + side && ring.size() < 100 ? ring : rest)
                            .add(new float[] {x, z});
                }
            }
        }
        java.util.List<float[]> order = new java.util.ArrayList<>(near);
        order.addAll(ring);
        order.addAll(rest);
        float[] seenGone = letGoOf(press, order, most);
        boolean seenOk = seenGone != null && Math.hypot(seenGone[0], seenGone[1]) > drawn;
        // a crowd round a player held up, pressed first and more than a search through the oldest looks at, then
        // the rest far out where no player sees them (the others' ruts pressed since)
        java.util.List<float[]> crowd = new java.util.ArrayList<>();
        int across = (int) Math.ceil(Math.sqrt(SnowPress.LOOKS_FOR_UNSEEN + 44));
        for (int n = 0; n < across * across; n++) {
            crowd.add(new float[] {(n % across - across / 2 + 0.5F) * side, (n / across - across / 2 + 0.5F) * side});
        }
        java.util.List<float[]> far = new java.util.ArrayList<>(crowd);
        for (int n = 0; far.size() <= most; n++) {
            far.add(new float[] {marks + side + (n % 128 + 0.5F) * side, (n / 128 + 0.5F) * side});
        }
        float[] crowdGone = letGoOf(press, far, most);
        boolean crowdOk = crowdGone != null && Math.hypot(crowdGone[0], crowdGone[1]) > marks;
        press.quality(SnowPress.HIGH);
        press.clear();
        check(F, "with every tile kept, the next pressed takes the place of one no player sees, else the farthest, "
                + "never one drawn whole by a player", seenOk && crowdOk,
                most + " tiles kept on Ultra, one more pressed: with all in sight (" + near.size() + " round the player "
                        + "first, " + ring.size() + " past " + (int) drawn + " next) the one let go lay "
                        + (seenGone == null ? "nowhere" : (int) Math.hypot(seenGone[0], seenGone[1])) + " from the player; "
                        + "with " + crowd.size() + " round the player first and the rest past " + (int) marks
                        + ", it lay " + (crowdGone == null ? "nowhere" : (int) Math.hypot(crowdGone[0], crowdGone[1])));
    }

    /**
     * Presses one tile at each place of {@code order} in turn on a cleared {@code press} round a player at (0, 0),
     * one more than {@code most} fit: where the tile let go lay (null unless exactly one of them went).
     */
    private float[] letGoOf(SnowPress press, java.util.List<float[]> order, int most) {
        press.clear();
        lift();
        v.x[0] = 0F;
        v.z[0] = 0F;
        press.players(v, 1);
        int n = 0;
        for (; n <= most && n < order.size(); n++) {
            float[] at = order.get(n);
            press.wheel(at[0] - 1F, at[1], at[0] + 1F, at[1], 6F, 0F, 0F, 0F, 0F, 1F, 0F);
        }
        float bed = 24F;
        float[] gone = null;
        int goneCount = 0;
        for (int k = 0; k < n; k++) {
            float[] at = order.get(k);
            if (press.top(at[0], at[1], bed) >= bed) {
                gone = at;
                goneCount++;
            }
        }
        return n > most && press.tiles() == most && goneCount == 1 ? gone : null;
    }

    /**
     * How high the topmost polygon kept at {@code (x, z)} stands over the ground: of the pressed tiles' faces
     * (their corners on the cells' grid) if {@code tiles}, else of the bed's facets; NaN if none.
     */
    private float drawnTop(float x, float z, boolean tiles) {
        float cell = weather.snow.press.tileSide() / SnowPress.CELLS;
        float best = Float.NaN;
        for (float[] c : canvas.kept) {
            int n = c.length / 3;
            boolean grid = n == 3;
            for (int i = 0; grid && i < n; i++) {
                grid = Math.abs(c[i * 3] / cell - Math.round(c[i * 3] / cell)) < 1e-3F
                        && Math.abs(c[i * 3 + 2] / cell - Math.round(c[i * 3 + 2] / cell)) < 1e-3F;
            }
            if (grid != tiles) {
                continue;
            }
            for (int k = 1; k + 1 < n; k++) {
                float h = inTriangle(c[0], c[1], c[2], c[k * 3], c[k * 3 + 1], c[k * 3 + 2], c[k * 3 + 3],
                        c[k * 3 + 4], c[k * 3 + 5], x, z);
                if (!Float.isNaN(h) && (Float.isNaN(best) || Fall.GROUND - h > best)) {
                    best = Fall.GROUND - h;
                }
            }
        }
        return best;
    }

    /** The faces of the pressed snow drawn from the eye at {@code (x, y, z)} looking along z: their corners. */
    private java.util.List<float[]> pressFaces(Snow snow, float x, float y, float z) {
        DrawQueue queue = new DrawQueue();
        queue.begin(x, y, z, v.tick);
        queue.view(0, 0F, 0F, 16F / 9F);
        Ahead eye = new Ahead();
        eye.from(queue);
        snow.field.clearHoles();
        snow.press.holes(eye);
        canvas.reset();
        canvas.keeping = true;
        snow.press.draw(canvas, eye);
        snow.field.clearHoles();
        return new java.util.ArrayList<>(canvas.kept);
    }

    /** Face {@code c}'s three corners, whatever their order, to a unit. */
    private static String faceKey(float[] c) {
        String[] k = new String[3];
        for (int i = 0; i < 3; i++) {
            k[i] = Math.round(c[i * 3]) + "," + Math.round(c[i * 3 + 1]) + "," + Math.round(c[i * 3 + 2]);
        }
        java.util.Arrays.sort(k);
        return String.join(";", k);
    }

    /** Whether the eye at {@code (x, y, z)} sees face {@code c}'s top (up is towards lesser y). */
    private static boolean turnedTo(float[] c, float x, float y, float z) {
        float ux = c[3] - c[0];
        float uy = c[4] - c[1];
        float uz = c[5] - c[2];
        float wx = c[6] - c[0];
        float wy = c[7] - c[1];
        float wz = c[8] - c[2];
        float nx = uy * wz - uz * wy;
        float ny = uz * wx - ux * wz;
        float nz = ux * wy - uy * wx;
        float sign = ny > 0F ? -1F : 1F;
        return sign * ((x - c[0]) * nx + (y - c[1]) * ny + (z - c[2]) * nz) > 0F;
    }

    /**
     * Whether face {@code c} lies well inside what both eyes draw alike: ahead of each by more than the cut at the
     * eye, and near enough that its tile is drawn in the finest cells from both ({@link SnowPress#FINE}).
     */
    private static boolean nearBoth(float[] c, float ax, float az, float bx, float bz) {
        for (int i = 0; i < 3; i++) {
            float x = c[i * 3];
            float z = c[i * 3 + 2];
            if (z - az < Ahead.NEAR + 20F || z - bz < Ahead.NEAR + 20F
                    || Math.hypot(x - ax, z - az) > SnowPress.FINE - 100F
                    || Math.hypot(x - bx, z - bz) > SnowPress.FINE - 100F) {
                return false;
            }
        }
        return true;
    }

    /** Car 1 drives on {@code speed} a tick with every wheel on the ground, the rear wheels wider apart ({@link #tread}). */
    private void driveFar(float speed) {
        v.vz[1] = speed;
        v.z[1] += speed;
        v.y[1] = 220F;
        v.grounded[1] = true;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = RaceView.WHEELS + w;
            v.contact[at] = true;
            v.wheelX[at] = v.x[1] + tread(w);
            v.wheelY[at] = 250F;
            v.wheelZ[at] = v.z[1] + (w < 2 ? 70F : -70F);
        }
        ticks(1);
    }

    /** Where wheel {@code w} runs across the car: the rear wheels wider apart than the front, so each leaves a rut of its own. */
    private static float tread(int w) {
        return ((w & 1) == 0 ? -1F : 1F) * (w < 2 ? 40F : 80F);
    }

    /** The bed lies everywhere: far from the track a car leaves the same marks, cut in relief. */
    private void bedAnywhere() {
        backCars = "check";
        lowCars = true;
        start(Weather.SNOW);
        backCars = null;
        lowCars = false;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        // far from anything the stage has: no track point, no piece
        v.x[0] = 61000F;
        v.z[0] = -47000F;
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true);
        }
        int tiles = snow.press.tiles();
        frame(v.x[0], 100F, v.z[0] - 500F, 0F, 0F);
        int near = snow.press.drawnTiles;
        int faces = snow.press.drawnFaces;
        int turned = snow.press.turnedAway;
        frame(v.x[0], 100F, v.z[0] - 3500F, 0F, 0F);
        int far = snow.press.drawnTiles;
        int marks = snow.press.drawnMarks;
        frame(v.x[0], 100F, v.z[0] - 6000F, 0F, 0F);
        int farthest = snow.press.drawnTiles + snow.press.drawnMarks;
        check(F, "a car leaves its marks in the bed anywhere on the map", tiles >= 10 && near >= 5 && faces >= near * 20
                && turned > 0 && far == 0 && marks > 0 && farthest == 0,
                "61000 across and 47000 back from the start: " + tiles + " tiles pressed after 30 ticks in a bed "
                        + n(SnowBed.deep(weather.depth)) + " deep; " + near + " drawn near the eye as " + faces
                        + " faces (" + turned + " turned from the eye left out); from 3500 away " + marks
                        + " flat marks and " + far + " tiles, from 6000 away nothing (" + farthest + ")");
    }

    /**
     * The bed is deep across the whole map, as in the first picture: on a
     * stage drawn far (stage 11's fog, 7000 in its file, from 4200 in snow),
     * its facets reach as far as the stage is drawn, rise and fall within
     * the bed's depth and are lit by their slopes all the way out, are
     * bigger far off, and leave no gap where a band of bigger facets meets
     * the nearer one: each side of a facet lies along another's.
     */
    /**
     * The bed is kept as far aside as the picture and the margin kept about it for the frames between ticks reach,
     * at the camera's own focus: a split race keeps the stage select's fly-round's (the card's frames, 2026-12-12: a
     * split pane's right third bare).
     */
    private void keptAsWideAsTheFocus() {
        start(Weather.SNOW);
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        // a side-by-side pane, 640 x 720, at the widest focus the stage select's fly-round leaves (a third of 400)
        float pane = 640F / 720F;
        float wide = (320F + 480F) / 132F;
        int widePane = bedAside(pane, wide, wide * 0.95F);
        int shapeOnly = bedAside(pane, Float.NaN, wide * 0.95F);
        // a race at 1280 x 720 at its focus of 500: as wide as before (the picture's shape)
        float solo = 0.9F * 16F / 9F * SnowField.KEPT_WIDER;
        int soloRace = bedAside(16F / 9F, (640F + 480F) / 500F, solo * 0.95F);
        check(F, "the bed reaches as far aside as the kept picture does at the camera's own focus",
                widePane == 6 && shapeOnly == 0 && soloRace == 6,
                "a split pane 640 x 720 at a focus of 132 keeps " + n(wide) + " aside per unit ahead: the bed lies at "
                        + widePane + " of 6 points 0.95 of that aside (" + shapeOnly + " from the pane's shape alone);"
                        + " a race at 1280 x 720 at its focus of 500 at " + soloRace + " of 6 points " + n(solo * 0.95F)
                        + " aside");
    }

    /**
     * At how many of six points {@code aside} per unit ahead (800, 1200 and 1600 ahead, either side) the bed lies,
     * in a picture of shape {@code aspect} reaching {@code reach} aside ({@link DrawQueue#reach}, unless NaN).
     */
    private int bedAside(float aspect, float reach, float aside) {
        float ez = -2000F;
        canvas.keeping = true;
        frame(0F, 100F, ez, 0F, 0F, WeatherFeature.SNOW_FIELD_ITEM, WeatherFeature.SNOW_FIELD_ITEM + 1, aspect, reach);
        canvas.keeping = false;
        int lies = 0;
        for (float ahead = 800F; ahead <= 1600F; ahead += 400F) {
            for (int side = -1; side <= 1; side += 2) {
                lies += Float.isNaN(surface(canvas.kept, side * aside * ahead, ez + ahead)) ? 0 : 1;
            }
        }
        return lies;
    }

    private void deepAcrossTheMap() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        snow.field.fogFrom(4200);
        float reach = snow.field.farthest();
        float eyeZ = -2000F;
        frame(0F, 100F, eyeZ, 0F, 0F);
        keptBed(snow);
        snow.field.fogFrom(0);
        int facets = canvas.kept.size();
        float farthest = 0F;
        int far = 0;
        float farLow = Float.MAX_VALUE;
        float farHigh = -Float.MAX_VALUE;
        Set<Integer> farShades = new HashSet<>();
        double nearArea = 0;
        int nearCount = 0;
        double farArea = 0;
        int farCount = 0;
        for (int j = 0; j < facets; j++) {
            float[] c = canvas.kept.get(j);
            for (int k = 0; k < c.length; k += 3) {
                farthest = Math.max(farthest, (float) Math.hypot(c[k], c[k + 2] - eyeZ));
            }
            float d = (float) Math.hypot((c[0] + c[3] + c[6]) / 3F, (c[2] + c[5] + c[8]) / 3F - eyeZ);
            float area = Math.abs(areaFromAbove(c)) / 2F;
            if (d < SnowField.FINE) {
                nearArea += area;
                nearCount++;
            } else if (d > 2F * SnowField.SEEN) {
                farArea += area;
                farCount++;
            }
            if (d > SnowField.SEEN) {
                far++;
                farShades.add(canvas.keptColor.get(j));
                for (int k = 1; k < c.length; k += 3) {
                    farLow = Math.min(farLow, 250F - c[k]);
                    farHigh = Math.max(farHigh, 250F - c[k]);
                }
            }
        }
        float bigger = nearCount == 0 || farCount == 0 ? 0F : (float) ((farArea / farCount) / (nearArea / nearCount));
        // each side of a facet well inside what is drawn lies along a side of another facet: no gap between them
        int sides = 0;
        int open = 0;
        float cell = 600F;
        java.util.Map<Long, java.util.List<Integer>> grid = new java.util.HashMap<>();
        for (int j = 0; j < facets; j++) {
            float[] c = canvas.kept.get(j);
            int n = c.length / 3;
            for (int k = 0; k < n; k++) {
                int m = (k + 1) % n;
                int x0 = (int) Math.floor(Math.min(c[k * 3], c[m * 3]) / cell);
                int x1 = (int) Math.floor(Math.max(c[k * 3], c[m * 3]) / cell);
                int z0 = (int) Math.floor(Math.min(c[k * 3 + 2], c[m * 3 + 2]) / cell);
                int z1 = (int) Math.floor(Math.max(c[k * 3 + 2], c[m * 3 + 2]) / cell);
                for (int gx = x0; gx <= x1; gx++) {
                    for (int gz = z0; gz <= z1; gz++) {
                        grid.computeIfAbsent(((long) gx << 32) ^ (gz & 0xffffffffL), g -> new java.util.ArrayList<>())
                                .add(j * 8 + k);
                    }
                }
            }
        }
        for (int j = 0; j < facets; j++) {
            float[] c = canvas.kept.get(j);
            int n = c.length / 3;
            for (int k = 0; k < n; k++) {
                int m = (k + 1) % n;
                float mx = (c[k * 3] + c[m * 3]) / 2F;
                float my = (c[k * 3 + 1] + c[m * 3 + 1]) / 2F;
                float mz = (c[k * 3 + 2] + c[m * 3 + 2]) / 2F;
                float ahead = mz - eyeZ;
                if (ahead < 1000F || Math.hypot(mx, ahead) > reach || Math.abs(mx) > ahead * 1.6F) {
                    continue; // near the eye, past what is drawn or out of the picture: no facet need lie beyond it
                }
                sides++;
                boolean along = false;
                long g = ((long) (int) Math.floor(mx / cell) << 32) ^ ((int) Math.floor(mz / cell) & 0xffffffffL);
                for (int side : grid.getOrDefault(g, java.util.List.of())) {
                    if (side / 8 == j) {
                        continue;
                    }
                    float[] o = canvas.kept.get(side / 8);
                    int a = side % 8;
                    int b = (a + 1) % (o.length / 3);
                    if (onSegment(mx, my, mz, o, a, b)) {
                        along = true;
                        break;
                    }
                }
                open += along ? 0 : 1;
            }
        }
        check(F, "the bed is deep across the whole map, as far as the stage is drawn", farthest >= reach && far >= 200
                && farHigh - farLow >= 0.3F * deep && farShades.size() >= 8 && bigger >= 8F && sides >= 1000
                && open == 0,
                "on a stage drawn to " + n(reach) + ": " + facets + " facets, the farthest corner " + n(farthest)
                        + " away; " + far + " past " + n(SnowField.SEEN) + ", their tops " + n(farLow) + " to "
                        + n(farHigh) + " up in a bed " + n(deep) + " deep, in " + farShades.size() + " shades;"
                        + " past " + n(2F * SnowField.SEEN) + " each " + n(bigger) + " times a near one's size; "
                        + open + " of " + sides + " sides inside the picture with no facet along them");
    }

    /** True if {@code (x, y, z)} lies on the side of kept polygon {@code o} from its corner {@code a} to {@code b}, within a twentieth of a unit. */
    private static boolean onSegment(float x, float y, float z, float[] o, int a, int b) {
        float ax = o[a * 3];
        float ay = o[a * 3 + 1];
        float az = o[a * 3 + 2];
        float dx = o[b * 3] - ax;
        float dy = o[b * 3 + 1] - ay;
        float dz = o[b * 3 + 2] - az;
        float len = dx * dx + dy * dy + dz * dz;
        float t = len == 0F ? 0F : Math.max(0F, Math.min(1F, ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / len));
        float ex = ax + dx * t - x;
        float ey = ay + dy * t - y;
        float ez = az + dz * t - z;
        return ex * ex + ey * ey + ez * ez < 0.05F * 0.05F;
    }

    /**
     * The bed is a faceted blanket off the road, within its depth, never at
     * the eye, from under the ground or on a road; the trails are cut into
     * it: a floor below its top, walls down to it, berms above it, and faces
     * turned from the eye left out.
     */
    /**
     * The wind shapes the bed in waves across the map: along the wind each
     * rises over at least twice the way it falls, a quarter of the bed's
     * depth or more from trough to crest, no crest over the highest the
     * snow lies (78 units at the cap); along a
     * ridge its crest rises and dies away; the bed drawn follows them.
     */
    private void windWaves() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        frame(0F, 100F, v.z[0] - 500F, 0F, 0F);
        float wx = SnowField.downwindX();
        float wz = SnowField.downwindZ();
        float rx = -wz; // along the ridges
        float rz = wx;
        int waves = 0;
        int steep = 0;
        float leastRise = Float.MAX_VALUE;
        float leastHigh = Float.MAX_VALUE;
        float highest = 0F;
        int lines = 8;
        int most = 12;
        float[][] crests = new float[lines][most];
        int[] crestsOf = new int[lines];
        float step = 2F;
        for (int line = 0; line < lines; line++) {
            float ox = v.x[0] + rx * line * 600F;
            float oz = v.z[0] + rz * line * 600F;
            float last = SnowField.top(ox, oz, deep);
            boolean rising = true;
            float troughAt = Float.NaN;
            float troughH = last;
            float crestAt = Float.NaN;
            float crestH = 0F;
            for (float d = step; d < 4000F; d += step) {
                float h = SnowField.top(ox + wx * d, oz + wz * d, deep);
                highest = Math.max(highest, h);
                if (rising && h < last - 1e-4F) { // a crest at d - step
                    rising = false;
                    crestAt = d - step;
                    crestH = last;
                } else if (!rising && h > last + 1e-4F) { // a trough at d - step: a whole wave if one came before
                    rising = true;
                    if (!Float.isNaN(troughAt)) {
                        float rise = crestAt - troughAt;
                        float fall = d - step - crestAt;
                        waves++;
                        steep += rise >= 2F * fall ? 1 : 0;
                        leastRise = Math.min(leastRise, crestH - Math.max(troughH, last));
                        if (crestsOf[line] < most) {
                            crests[line][crestsOf[line]++] = crestH;
                        }
                    }
                    troughAt = d - step;
                    troughH = last;
                }
                last = h;
            }
        }
        // along each ridge (the same wave on each line, the lines 600 apart along the ridges) its crest varies
        int ridges = Integer.MAX_VALUE;
        for (int line = 0; line < lines; line++) {
            ridges = Math.min(ridges, crestsOf[line]);
        }
        int varying = 0;
        for (int k = 0; k < ridges; k++) {
            float lo = Float.MAX_VALUE;
            float hi = 0F;
            for (int line = 0; line < lines; line++) {
                lo = Math.min(lo, crests[line][k]);
                hi = Math.max(hi, crests[line][k]);
            }
            varying += hi - lo >= 0.05F * deep ? 1 : 0;
            leastHigh = Math.min(leastHigh, lo);
        }
        // the bed drawn follows the waves near the eye
        float sa = 0F;
        float sb = 0F;
        float sab = 0F;
        float saa = 0F;
        float sbb = 0F;
        int n = 0;
        for (float d = 0F; d < 1200F; d += 6F) {
            float x = v.x[0] + wx * d + rx * 150F;
            float z = v.z[0] + 300F + wz * d + rz * 150F;
            if (snow.field.road(x, z)) {
                continue;
            }
            float a = SnowField.top(x, z, deep);
            float b = snow.field.height(x, z);
            sa += a;
            sb += b;
            sab += a * b;
            saa += a * a;
            sbb += b * b;
            n++;
        }
        float cov = sab / n - sa / n * (sb / n);
        float follows = cov / (float) Math.sqrt(Math.max(1e-6F, (saa / n - sa / n * (sa / n)) * (sbb / n - sb / n * (sb / n))));
        check(F, "the wind shapes the snow in waves: a long slope up, a short steep lee, crests rising and dying along",
                waves >= 40 && steep == waves && leastRise >= 0.25F * deep && highest <= SnowField.highest(deep) + 0.01F
                        && ridges >= 4 && varying >= ridges - 1 && follows >= 0.6F,
                waves + " waves on " + lines + " lines along the wind, " + steep + " rising over twice the way they fall;"
                        + " the least " + n(leastRise) + " from trough to crest (a quarter of the bed: " + n(deep / 4F)
                        + "); crests at most " + n(highest) + " (" + n(SnowField.highest(deep)) + " allowed); " + varying + " of " + ridges
                        + " ridges vary along their length; the bed drawn follows them " + n(follows)
                        + " (" + n + " samples)");
    }

    private void snowField() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS); // at the cap, about 40 cm
        float deep = SnowBed.deep(weather.depth);
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true);
        }
        float eyeZ = v.z[0] - 500F;
        frame(0F, 100F, eyeZ, 0F, 0F);
        keptBed(snow); // the field alone, as that frame placed it
        int facets = snow.field.drawnFacets;
        float bedTop = 250F - SnowField.level(deep);
        float highest = 250F;
        float lowest = 0F;
        float nearest = Float.MAX_VALUE;
        java.util.Set<Integer> shades = new java.util.HashSet<>();
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            for (int k = 0; k < c.length; k += 3) {
                highest = Math.min(highest, c[k + 1]);
                lowest = Math.max(lowest, c[k + 1]);
                nearest = Math.min(nearest, c[k + 2] - eyeZ);
            }
            shades.add(canvas.keptColor.get(j));
        }
        // then the pressed snow alone: faces below the bed's top (the ruts) and above it (the snow pushed aside)
        trail(snow);
        int floors = 0;
        int heaped = 0;
        int tiles = snow.press.drawnTiles;
        int holes = snow.field.holesCut();
        float heapTop = 250F;
        float heapOver = 0F;
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (c.length != 9) {
                continue; // a skirt
            }
            float x = (c[0] + c[3] + c[6]) / 3F;
            float z = (c[2] + c[5] + c[8]) / 3F;
            float y = (c[1] + c[4] + c[7]) / 3F;
            float bed = 250F - snow.field.height(x, z);
            if (y > bed + 2F) {
                floors++;
            } else if (y < bed - 0.5F) {
                heaped++;
                heapTop = Math.min(heapTop, y);
                heapOver = Math.max(heapOver, bed - y);
            }
        }
        // from under the ground (a camera in a crater's bowl): none
        frame(0F, 249F, eyeZ, 0F, 0F);
        int under = snow.field.drawnFacets;
        // a road on the flat ground under the eye's way: no facet on it
        v.pieces = 1;
        v.pieceX = new float[] {0F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {eyeZ + 2000F};
        v.pieceRadX = new float[] {120F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {2500F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        snow.roads.start(v);
        snow.field.start(v, snow.roads, 0F, 1F);
        frame(0F, 100F, eyeZ, 0F, 0F);
        keptBed(snow);
        int beside = snow.field.drawnFacets;
        int onRoad = 0;
        float road0 = 250F;
        float road1 = 0F;
        float off0 = 250F;
        float off1 = 0F;
        java.util.List<float[]> roadFacets = new java.util.ArrayList<>();
        java.util.List<float[]> offFacets = new java.util.ArrayList<>();
        for (float[] c : canvas.kept) {
            if (!fine(c, 0F, eyeZ)) {
                continue; // farther, a facet is bigger than the road is wide: the road is packed where its corners are on it
            }
            boolean on = snow.field.road((c[0] + c[3] + c[6]) / 3F, (c[2] + c[5] + c[8]) / 3F);
            onRoad += on ? 1 : 0;
            (on ? roadFacets : offFacets).add(c);
            for (int k = 1; k < c.length; k += 3) {
                if (snow.field.road(c[k - 1], c[k + 1])) { // a corner on the road: packed (a facet across its edge has corners off it)
                    road0 = Math.min(road0, c[k]);
                    road1 = Math.max(road1, c[k]);
                } else {
                    off0 = Math.min(off0, c[k]);
                    off1 = Math.max(off1, c[k]);
                }
            }
        }
        // where a facet on the road and one off it share a corner, it is as high in both: no seam
        int shared = 0;
        int seams = 0;
        for (float[] a : roadFacets) {
            for (int k = 0; k < a.length; k += 3) {
                for (float[] b : offFacets) {
                    for (int m = 0; m < b.length; m += 3) {
                        if (Math.abs(a[k] - b[m]) < 0.01F && Math.abs(a[k + 2] - b[m + 2]) < 0.01F) {
                            shared++;
                            seams += Math.abs(a[k + 1] - b[m + 1]) > 0.01F ? 1 : 0;
                        }
                    }
                }
            }
        }
        snow.field.stop();
        check(F, "the snow lies as a faceted bed, packed on the road and meeting it with no seam", facets >= 300
                && highest >= 250F - SnowField.highest(deep) - 0.01F && lowest <= 250F
                && highest < 250F - deep && shades.size() >= 8 && nearest >= Fall.NEAR - 0.01F && under == 0 && beside >= 200 && onRoad >= 10
                && road1 - road0 <= (off1 - off0) * 0.5F && shared >= 10 && seams == 0,
                facets + " facets round the eye, their tops " + n(250F - lowest) + " to " + n(250F - highest)
                        + " up in a bed " + n(deep) + " deep, in " + shades.size() + " shades, the nearest corner "
                        + n(nearest) + " ahead of the eye; " + under + " from under the ground; " + beside
                        + " beside a road, " + onRoad + " on it, lying " + n(road1 - road0) + " high and low there ("
                        + n(off1 - off0) + " off it); " + shared + " corners shared across the road's edge, " + seams
                        + " of them at two heights");
        check(F, "the snow the wheels press is cut out of the bed and drawn as one surface", tiles >= 2
                && holes >= tiles && floors >= 50 && heaped >= 10 && heapOver < deep * SnowPress.HEAP_MOST + 2F,
                tiles + " tiles of pressed snow near the eye, " + holes + " holes cut in the bed for them; " + floors
                        + " faces below the bed's top (the ruts), " + heaped + " above it (the snow pushed aside), the"
                        + " highest " + n(250F - heapTop) + " up, " + n(heapOver) + " over the bed under it (the bed "
                        + n(250F - bedTop) + " up on the whole)");
    }

    /**
     * A trench driven at the stage's raised road runs on until the bed there may not be cut, and nothing is pressed
     * where it may not: a whole tile by a ramp was left out, and its uncut bed stood across the trench as a flat
     * plate with straight edges up to a tile short of the ramp's snow (the card's frames of 58cfeda: b4 015 and 027,
     * i4s 023, a car just off the ground).
     */
    private void trenchRunsOnToARaisedRoad() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float eyeZ = v.z[0] - 500F;
        v.pieces = 1;
        v.pieceX = new float[] {400F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {eyeZ + 2000F};
        v.pieceRadX = new float[] {300F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {2500F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        v.bumps = 2;
        v.bumpX = new float[] {200F, 600F, 400F, 200F, 600F, 400F};
        v.bumpY = new float[] {250F, 250F, 170F, 250F, 250F, 170F};
        v.bumpZ = new float[] {eyeZ + 900F, eyeZ + 900F, eyeZ + 1300F, eyeZ + 1700F, eyeZ + 1700F, eyeZ + 1300F};
        snow.roads.start(v);
        snow.field.start(v, snow.roads, 0F, 1F);
        SnowPress press = snow.press;
        press.clear();
        float cell = press.cell();
        // trenches driven at the ridge from the deep bed off the road, each way, at rows across it
        float worst = 0F;
        int lines = 0;
        int wrong = 0;
        for (int k = 0; k < 16; k++) {
            float z = eyeZ + 860F + 880F * (k / 2) / 7F;
            boolean fromLeft = k % 2 == 0;
            float from = fromLeft ? -900F : 1700F;
            float to = 400F;
            press.wheel(from, z, to, z, 12F, 0F, 0F, 0F, 0F, 0F, 1F);
            // walk from the far end to the ridge: where the trench ends, where the bed first may not be cut
            float step = fromLeft ? 1F : -1F;
            float end = Float.NaN;
            float limit = Float.NaN;
            for (float x = from + step * 200F; fromLeft ? x <= to : x >= to; x += step) {
                boolean pressed = press.top(x, z, 1000F) < 999F;
                boolean may = snow.field.holeable(x, z);
                if (Float.isNaN(limit) && !may) {
                    limit = x;
                }
                if (Float.isNaN(end) && !pressed) {
                    end = x;
                }
                // pressed a cell or more past it (between a corner pressed and one left out the snow rises)
                wrong += pressed && !snow.field.holeable(x - step * cell, z) ? 1 : 0;
            }
            if (Float.isNaN(limit) || Float.isNaN(end)) {
                continue;
            }
            lines++;
            worst = Math.max(worst, Math.abs(limit - end));
        }
        v.bumps = 0;
        snow.field.stop();
        press.clear();
        check(F, "a trench driven at the stage's raised road runs on to where the bed may not be cut, and no further",
                lines >= 12 && worst <= 2F * cell + 1F && wrong == 0,
                lines + " trenches at a ridge 80 high: the farthest ended " + n(worst) + " short of where the bed may "
                        + "not be cut (a cell is " + n(cell) + "); " + wrong + " points pressed a cell or more past it");
    }

    /**
     * Where the stage's road is raised (a hump beside it, a bump on it), the
     * snow lies over it: the game draws its road before the snow, so snow
     * lower than a hump, drawn over it, hid it where it stands in front of
     * the snow (the draw-order check found the humps of stages 3, 4, 9 and
     * 16 so). Away from the hump the bed is as deep as ever, and the road's
     * ruts stay off the hump.
     */
    private void snowOverRaisedRoad() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        float eyeZ = v.z[0] - 500F;
        // a long road ahead, a ridge 80 high on it: two triangles meeting at its crest
        v.pieces = 1;
        v.pieceX = new float[] {400F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {eyeZ + 2000F};
        v.pieceRadX = new float[] {300F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {2500F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        v.bumps = 2;
        v.bumpX = new float[] {200F, 600F, 400F, 200F, 600F, 400F};
        v.bumpY = new float[] {250F, 250F, 170F, 250F, 250F, 170F};
        v.bumpZ = new float[] {eyeZ + 900F, eyeZ + 900F, eyeZ + 1300F, eyeZ + 1700F, eyeZ + 1700F, eyeZ + 1300F};
        snow.roads.start(v);
        snow.field.start(v, snow.roads, 0F, 1F);
        frame(400F, 100F, eyeZ, 0F, 0F);
        keptBed(snow);
        java.util.List<float[]> field = new java.util.ArrayList<>(canvas.kept);
        canvas.reset();
        canvas.keeping = true;
        snow.roads.drawLayer(canvas);
        canvas.keeping = false;
        // the snow's top over the ridge, at points across it
        int looked = 0;
        int covered = 0;
        float least = Float.MAX_VALUE;
        for (int i = 0; i <= 24; i++) {
            for (int j = 0; j <= 24; j++) {
                float x = 200F + 400F * i / 24F;
                float z = eyeZ + 900F + 800F * j / 24F;
                float ridge = surface(v.bumpX, v.bumpY, v.bumpZ, 2, x, z);
                float top = surface(field, x, z);
                if (Float.isNaN(ridge) || Float.isNaN(top)) {
                    continue;
                }
                looked++;
                covered += top < ridge - 0.5F ? 1 : 0;
                least = Math.min(least, ridge - top);
            }
        }
        // the bed away from the ridge, past where its facets reach it
        float reach = (2F + SnowField.JITTER) * SnowField.ALONG;
        float away = 250F;
        for (float[] c : field) {
            float mx = (c[0] + c[3] + c[6]) / 3F;
            float mz = (c[2] + c[5] + c[8]) / 3F;
            if (mx < 200F - reach || mx > 600F + reach || mz < eyeZ + 900F - reach || mz > eyeZ + 1700F + reach) {
                for (int k = 1; k < c.length; k += 3) {
                    away = Math.min(away, c[k]);
                }
            }
        }
        // the ruts: on the road, none on the ridge
        int ruts = 0;
        int onRidge = 0;
        for (float[] c : canvas.kept) {
            float mx = 0F;
            float mz = 0F;
            for (int k = 0; k < c.length; k += 3) {
                mx += c[k] * 3F / c.length;
                mz += c[k + 2] * 3F / c.length;
            }
            ruts++;
            onRidge += Float.isNaN(surface(v.bumpX, v.bumpY, v.bumpZ, 2, mx, mz)) ? 0 : 1;
        }
        v.bumps = 0;
        snow.field.stop();
        check(F, "the snow lies over the stage's raised road, as deep as ever away from it, its ruts off it",
                looked >= 100 && covered == looked && away >= 250F - SnowField.highest(deep) - 0.01F
                        && 250F - away >= SnowField.level(deep) && ruts >= 10 && onRidge == 0,
                covered + " of " + looked + " points across a ridge 80 high under the snow's top, by " + n(least)
                        + " or more; the bed's top away from it " + n(250F - away) + " up in a bed " + n(deep)
                        + " deep (" + n(SnowField.highest(deep)) + " at most); " + ruts + " pieces of rut on the road, " + onRidge + " of them on the ridge");
    }

    /** The height (y) at {@code (x, z)} of the highest of the first {@code count} triangles there (corners in a row in {@code x, y, z}), or NaN off them all. */
    private static float surface(float[] x, float[] y, float[] z, int count, float px, float pz) {
        float best = Float.NaN;
        for (int t = 0; t < count; t++) {
            int a = 3 * t;
            float h = inTriangle(x[a], y[a], z[a], x[a + 1], y[a + 1], z[a + 1], x[a + 2], y[a + 2], z[a + 2], px, pz);
            best = Float.isNaN(best) || h < best ? h : best;
        }
        return best;
    }

    /** As {@link #surface(float[], float[], float[], int, float, float)} over kept triangles (x, y, z of each corner in a row). */
    private static float surface(java.util.List<float[]> kept, float px, float pz) {
        float best = Float.NaN;
        for (float[] c : kept) {
            if (c.length == 9) {
                float h = inTriangle(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], px, pz);
                best = Float.isNaN(best) || h < best ? h : best;
            }
        }
        return best;
    }

    /** The height (y) at {@code (px, pz)} of the triangle through the three corners, seen from above; NaN off it. */
    private static float inTriangle(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
            float z2, float px, float pz) {
        float d = (x1 - x0) * (z2 - z0) - (z1 - z0) * (x2 - x0);
        if (Math.abs(d) < 1e-3F) {
            return Float.NaN;
        }
        float s = ((px - x0) * (z2 - z0) - (pz - z0) * (x2 - x0)) / d;
        float t = ((pz - z0) * (x1 - x0) - (px - x0) * (z1 - z0)) / d;
        if (s < 0F || t < 0F || s + t > 1F) {
            return Float.NaN;
        }
        return y0 + s * (y1 - y0) + t * (y2 - y0);
    }

    /**
     * A car's newest piece of channel goes on with it between ticks (the owner, 2026-12-10: the marks behind the car
     * "appear slower than the game"), and a car that drives through a channel's berm flattens it, so no berm stands
     * through a car (snow objects "render somewhat bad. In front of other objects").
     */
    private void keepsUpAndFlattens() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 30; t++) {
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.wheelVZ[w] = 40F;
            }
            drive(40F, 0F, true);
        }
        // half a tick on from the left rear wheel: pressed already, under a lid that moves on with the car
        float ax = v.x[0] - 40F;
        float az = v.z[0] - 70F + 20F;
        float ahead = topAt(snow, ax, az);
        float bed = snow.field.height(ax, az);
        frame(v.x[0], 100F, v.z[0] - 500F, 0F, 0F);
        trail(snow);
        int moving = 0;
        for (int j = 0; j < canvas.kept.size(); j++) {
            moving += canvas.keptMoving.get(j) ? 1 : 0;
        }
        // the snow pushed aside beside the left rut, then the car moved over so its left wheels run through it
        float hx = v.x[0] - 40F + 14F;
        float hz = v.z[0] - 300F;
        float heapBefore = topAt(snow, hx, hz) - snow.field.height(hx, hz);
        v.x[0] += 14F;
        v.z[0] = hz - 200F;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.wheelVZ[w] = 0F;
        }
        for (int t = 0; t < 10; t++) {
            drive(40F, 0F, true);
        }
        float heapAfter = topAt(snow, hx, hz) - snow.field.height(hx, hz);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.wheelVZ[w] = 0F;
        }
        check(F, "a car's newest rut reaches its wheels between ticks, and the snow it drives through lies flat",
                ahead <= bed * 0.3F && moving >= 1 && heapBefore >= 1F && heapAfter < 0F,
                "half a tick ahead of a wheel the snow is pressed already to " + n(ahead) + " in a bed " + n(bed)
                        + ", under " + moving + " pieces of lid moving on with the car; the snow pushed beside a rut stands "
                        + n(heapBefore) + " high, " + n(heapAfter) + " once a wheel has run through it");
    }

    /**
     * The lid over the snow a car presses ahead of itself lies on the snow as it was (the card's played frames,
     * 2026-12-12: a flat light plate across the trench behind a car, one quad at the bed's height): over a trench a
     * car left earlier it lies in the trench, or leaves it as it is where the car changes nothing.
     */
    private void lidOverAnOldTrench() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float z0 = v.z[0];
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.wheelVZ[w] = 40F;
        }
        for (int t = 0; t < 30; t++) {
            drive(40F, 0F, true);
        }
        // in fresh snow the lid over the left wheels' rut pressed ahead lies on the bed
        float rx = v.x[0] - 40F;
        float freshZ = v.z[0] + 80F + 20F;
        float freshBed = snow.field.height(rx, freshZ);
        float fresh = lidAt(rx, freshZ);
        int freshPieces = lidPieces;
        // back to where it began and along its own ruts again: its lid lies over the left wheels' old rut
        v.z[0] = z0 + 300F;
        float rz = v.z[0] + 40F + 80F + 20F;
        float was = topAt(snow, rx, rz);
        float bed = snow.field.height(rx, rz);
        drive(40F, 0F, true);
        float old = lidAt(rx, rz);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.wheelVZ[w] = 0F;
        }
        check(F, "the lid over the snow a car presses ahead lies on the snow as it was, in an older trench",
                Math.abs(fresh - freshBed) < 2F && was < bed * 0.5F && (Float.isNaN(old) || Math.abs(old - was) < 2F),
                "in fresh snow over the left wheels' rut pressed ahead " + n(fresh) + " high on a bed " + n(freshBed)
                        + " (" + freshPieces + " pieces); over that rut of 30 ticks before the snow's top was " + n(was)
                        + " in a bed " + n(bed) + ", the lid (" + lidPieces + " pieces) lies "
                        + (Float.isNaN(old) ? "nowhere" : n(old) + " high") + " there");
    }

    /**
     * The lid over the snow a sliding car presses ahead of itself goes with the car's leading end between ticks,
     * every piece of it (the card's played frames, 2026-12-13: a flat light plate across a trench's leading end,
     * one car wide): a tick on, all of it has come to the line where that end will be, the car's way across it,
     * and to the snow's height there, not the heights it had where each corner began.
     */
    private void lidGoesWithASlidingCar() {
        start(Weather.SNOW);
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float side = 25F;
        for (int t = 0; t < 20; t++) {
            v.vx[0] = side;
            v.x[0] += side;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.wheelVX[w] = side;
                v.wheelVZ[w] = 40F;
            }
            drive(40F, 12F, true);
        }
        canvas.keeping = true;
        frame(v.x[0], 100F, v.z[0] - 500F, 0F, 0F, WeatherFeature.SNOW_FIELD_ITEM, WeatherFeature.SNOW_FIELD_ITEM + 1);
        canvas.keeping = false;
        int pieces = 0;
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        // a tick on, the corners that come to each place across the car, and the least and most height of them
        java.util.Map<Integer, float[]> heights = new java.util.HashMap<>();
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            float[] m = canvas.keptMove.get(j);
            if (!canvas.keptMoving.get(j) || c.length != 12 || m == null) {
                continue;
            }
            pieces++;
            for (int k = 0; k < 4; k++) {
                // along the car's way (z), where this corner is a tick on
                float z = c[k * 3 + 2] + m[k * 3 + 2];
                least = Math.min(least, z);
                most = Math.max(most, z);
                float y = c[k * 3 + 1] + m[k * 3 + 1];
                float[] h = heights.computeIfAbsent(Math.round(c[k * 3] + m[k * 3]), x -> new float[] {y, y});
                h[0] = Math.min(h[0], y);
                h[1] = Math.max(h[1], y);
            }
        }
        float apart = 0F;
        for (float[] h : heights.values()) {
            apart = Math.max(apart, h[1] - h[0]);
        }
        check(F, "the lid over the snow a sliding car presses ahead goes with its leading end between ticks",
                pieces > 0 && most - least < 1F && apart < 0.5F,
                "sliding " + n(side) + " a tick across its way at 40 along it, its lid of " + pieces
                        + " pieces lies a tick on within " + (pieces == 0 ? "nothing" : n(most - least))
                        + " of the line where its leading end will be (none of it left behind under the car), its"
                        + " corners that come to one place there " + n(apart) + " apart in height at most");
    }

    /* pieces of lid in the last frame {@link #lidAt} looked at */
    private int lidPieces;

    /** How high the lid over the snow a car presses ahead lies at {@code (x, z)}, seen from behind the car; NaN if none. */
    private float lidAt(float x, float z) {
        canvas.keeping = true;
        frame(v.x[0], 100F, v.z[0] - 500F, 0F, 0F, WeatherFeature.SNOW_FIELD_ITEM, WeatherFeature.SNOW_FIELD_ITEM + 1);
        canvas.keeping = false;
        float at = Float.NaN;
        lidPieces = 0;
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (!canvas.keptMoving.get(j) || c.length != 12) {
                continue;
            }
            lidPieces++;
            float h = inTriangle(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], x, z);
            h = Float.isNaN(h) ? inTriangle(c[0], c[1], c[2], c[6], c[7], c[8], c[9], c[10], c[11], x, z) : h;
            at = Float.isNaN(h) ? at : Fall.GROUND - h;
        }
        return at;
    }

    /**
     * The snow looks deep from the start (the owner, 2026-12-10: "Is snow really 40cm deep atm? Doesnt seem deep at
     * all"): its top on the whole about 27 cm up when a race starts and 35 cm at its cap; its crests (concept B,
     * picked 2026-12-12) at most 1.3 m.
     */
    private void deepFromTheStart() {
        float first = SnowField.level(SnowBed.deep(WeatherFeature.SNOW_START));
        float capped = SnowField.level(SnowBed.deep(1F));
        float crest = SnowField.highest(SnowBed.deep(1F));
        check(F, "the snow lies deep from the start of a race", first >= 16F && capped >= 21F && crest <= 78F + 0.01F,
                "its top on the whole " + n(first) + " units up at the start (" + n(first / 0.6F) + " cm), " + n(capped)
                        + " at the cap (" + n(capped / 0.6F) + " cm), its crests " + n(crest) + " (" + n(crest / 0.6F)
                        + " cm)");
    }

    /**
     * A channel through deep snow is as in the picture the owner picked: the
     * tyres' ruts lie in its packed floor as V-shaped grooves, a strip in from
     * its walls; its berms are drawn after the ruts, so a berm covers the
     * ruts behind it; and they stand in blocks that meet with no gap
     * between them, each its own height, white on top and blue on the faces
     * turned away from the light.
     */
    private void trench() {
        // a corner to the left at speed: the weight goes onto the right wheels, which press deeper
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 20; t++) {
            drive(40F, 0F, true);
        }
        float steady = rutFloor(snow, 3);
        v.vx[0] = 0F;
        for (int t = 0; t < 6; t++) {
            v.vx[0] -= 3F; // turning left: the car's velocity swings left every tick
            v.x[0] += v.vx[0];
            drive(40F, 0F, true);
        }
        float outer = rutFloor(snow, 3);
        float inner = rutFloor(snow, 2);
        v.vx[0] = 0F;
        // braking hard: the weight goes onto the front
        start(Weather.SNOW);
        snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 20; t++) {
            drive(60F, 0F, true);
        }
        drive(54F, 0F, true);
        drive(48F, 0F, true);
        float front = rutFloor(snow, 0);
        float rear = rutFloor(snow, 2);
        // a landing after 20 ticks in the air: every wheel presses deeper where it lands
        start(Weather.SNOW);
        snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 10; t++) {
            drive(40F, 0F, true);
        }
        v.airTicks[0] = 20;
        lift();
        ticks(1);
        drive(40F, 0F, true);
        v.airTicks[0] = 0;
        float landed = rutFloor(snow, 2);
        check(F, "each wheel presses its own rut, deeper the more load it carries", outer < steady - 0.5F
                && inner > steady + 0.5F && front < rear - 0.5F && landed < steady - 1F,
                "a rear rut's floor " + n(steady) + " up driving straight; in a left turn the right one " + n(outer)
                        + ", the left one " + n(inner) + "; braking, the front " + n(front) + " and the rear " + n(rear)
                        + "; where it lands after 20 ticks in the air " + n(landed));
        // the floor along a rut while the load changes: no steps
        start(Weather.SNOW);
        snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        java.util.List<float[]> way = new java.util.ArrayList<>();
        for (int t = 0; t < 40; t++) {
            v.vx[0] = t >= 10 && t < 20 ? -3F * (t - 9) : t >= 20 && t < 30 ? -30F + 3F * (t - 19) : 0F;
            v.x[0] += v.vx[0];
            drive(40F, 0F, true);
            way.add(new float[] {v.wheelX[2], v.wheelZ[2]});
            if (t == 25) {
                v.airTicks[0] = 14;
                lift();
                ticks(1);
                v.airTicks[0] = 0;
                way.add(null); // in the air to the next tick's place: the rut starts again where it lands
            }
        }
        v.vx[0] = 0F;
        // along the left rear wheel's way, as it went, every 6 units
        float most = 0F;
        float bed = SnowBed.deep(weather.depth);
        int samples = 0;
        float last = Float.NaN;
        for (int k = 1; k < way.size(); k++) {
            float[] p0 = way.get(k - 1);
            float[] p1 = way.get(k);
            if (p0 == null || p1 == null) {
                last = Float.NaN;
                continue;
            }
            float len = (float) Math.hypot(p1[0] - p0[0], p1[1] - p0[1]);
            for (float d = 0F; d < len; d += SnowPress.CELL) {
                float here = topAt(snow, p0[0] + (p1[0] - p0[0]) * d / len, p0[1] + (p1[1] - p0[1]) * d / len);
                if (!Float.isNaN(last)) {
                    most = Math.max(most, Math.abs(here - last));
                    samples++;
                }
                last = here;
            }
        }
        check(F, "a rut's floor runs smooth while the load changes", samples >= 50 && most <= 2F && most <= bed / 3F,
                samples + " places 6 apart along a rut through a turn and a landing: the floor changes at most "
                        + n(most) + " from one to the next (2 at most, and a third of the depth " + n(bed / 3F) + ")");
        // the body: a low car's floor presses the snow between its ruts, a high car's leaves it
        for (int low = 0; low < 2; low++) {
            backCars = "check";
            sunkCars = low == 1;
            start(Weather.SNOW);
            backCars = null;
            sunkCars = false;
            snow = weather.snow;
            ticks(WeatherFeature.SNOW_FULL_TICKS);
            for (int t = 0; t < 20; t++) {
                drive(40F, 0F, true);
            }
            float mz = v.z[0] - 300F;
            float under = topAt(snow, v.x[0], mz) - snow.field.height(v.x[0], mz);
            float clear = 250F - 220F - v.shape[0].maxY; // as drive() holds the car
            if (low == 1) {
                lowPressed = under;
                lowClear = clear;
            } else {
                highPressed = under;
                highClear = clear;
            }
        }
        float deep = SnowBed.deep(weather.depth);
        check(F, "the body presses the snow only where it is lower than the snow", lowClear < deep
                && lowPressed < -1F && highClear > deep && Math.abs(highPressed) < 0.01F,
                "between the ruts behind a car whose floor is " + n(lowClear) + " up the snow is " + n(lowPressed)
                        + " from the bed; behind one whose floor is " + n(highClear) + " up, " + n(highPressed)
                        + " (the snow " + n(deep) + " deep)");
    }

    private float lowPressed;
    private float lowClear;
    private float highPressed;
    private float highClear;

    /** The floor of wheel {@code w}'s rut where it stands now. */
    private float rutFloor(Snow snow, int w) {
        float x = v.wheelX[w];
        float z = v.wheelZ[w];
        float floor = Float.MAX_VALUE;
        for (float dx = -6F; dx <= 6F; dx += 1F) {
            floor = Math.min(floor, topAt(snow, x + dx, z));
        }
        return floor;
    }


    /** Draws {@code snow}'s bed alone, with no trench cut out of it, into the canvas's kept polygons (emptied first). */
    private void keptBed(Snow snow) {
        snow.field.clearHoles();
        canvas.reset();
        canvas.keeping = true;
        snow.field.draw(canvas, snow.eye);
        canvas.keeping = false;
    }

    /** Twice the area a kept polygon (x, y, z per corner) covers seen from above: none for an upright face. */
    private static float areaFromAbove(float[] c) {
        float twice = 0F;
        int n = c.length / 3;
        for (int k = 0; k < n; k++) {
            int m = (k + 1) % n;
            twice += c[k * 3] * c[m * 3 + 2] - c[m * 3] * c[k * 3 + 2];
        }
        return twice;
    }

    /**
     * Lone corners on the bed allowed from beside the berms: their two ends each, and one jog where a joint's own
     * reach turns the step between two blocks away from the eye (seen at 40 cm, 2026-12-10: the face is there, turned
     * from the eye, not a gap).
     */
    private static final int BED_ENDS = 6;

    /** Of feet (x, z and which face each is of), how many lie where no other face's foot does. */
    private static int lone(java.util.List<float[]> feet) {
        int lone = 0;
        for (float[] a : feet) {
            boolean shared = false;
            for (int m = 0; !shared && m < feet.size(); m++) {
                float[] b = feet.get(m);
                shared = b[2] != a[2] && Math.abs(a[0] - b[0]) < 0.5F && Math.abs(a[1] - b[1]) < 0.5F;
            }
            lone += shared ? 0 : 1;
        }
        return lone;
    }

    /** Draws the trails of the last frame as it did, keeping them: those on the ground, then those by the cars. */
    private void trail(Snow snow) {
        canvas.reset();
        canvas.keeping = true;
        snow.field.clearHoles();
        snow.press.holes(snow.eye);
        snow.press.draw(canvas, snow.eye);
        canvas.keeping = false;
    }

    /**
     * What lies on the snow is drawn on its top, not under it, so that a
     * picture that measures depth shows it (the owner's pick of 2026-12-06,
     * "Snow holes, then a depth test"): a car's shadow over its channel's
     * floor while it ploughs and over the bed under it in the air; a trail
     * far off as a mark over the bed's highest; the road's old ruts left out
     * where a trench is cut through them.
     */
    private void onTheSnow() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowRoads roads = snow.roads;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        // a long road across the way the car goes, on the flat ground
        v.pieces = 1;
        v.pieceX = new float[] {0F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {0F};
        v.pieceRadX = new float[] {4000F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {700F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        roads.start(v);
        snow.field.start(v, roads, 0F, 1F);
        v.x[0] = 0F;
        v.z[0] = -1400F;
        for (int t = 0; t < 45; t++) {
            drive(40F, 0F, true); // over the road and on
        }
        float pressing = snow.shadowAbove(0);
        float pressedTop = Math.min(topAt(snow, v.x[0], v.z[0]), Math.max(0F, snow.clearance(0) - 1F));
        drive(40F, 0F, false);
        float flying = snow.shadowAbove(0);
        float under = snow.field.height(v.x[0], v.z[0]);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            under = Math.max(under, snow.field.height(v.wheelX[w], v.wheelZ[w]));
        }
        if (snow.field.road(v.x[0], v.z[0])) {
            under = Math.max(under, SnowField.ROAD_SNOW + Snow.MARK_OVER); // the road's ruts
        }
        // in a crater: its wheels below the ground, where the snow lies thin and the bed stands over it
        drive(40F, 0F, true);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.wheelY[w] = 262F;
        }
        ticks(1);
        float crater = snow.shadowAbove(0);
        check(F, "a car's shadow lies on the snow: on the snow under it, no higher than its floor, over the bed in the"
                + " air and in a crater", Math.abs(pressing - (pressedTop + Snow.SHADOW_OVER)) < 0.01F
                        && Math.abs(flying - (under + Snow.SHADOW_OVER)) < 0.01F
                        && flying <= SnowField.highest(deep) + Snow.SHADOW_OVER && crater >= SnowField.ROAD_SNOW,
                "on its wheels " + n(pressing) + " over the ground (the snow under it " + n(pressedTop)
                        + ", its floor " + n(snow.clearance(0)) + " up), in the air " + n(flying) + " (the snow under it "
                        + n(under) + ", " + n(SnowField.highest(deep)) + " at its highest), in a crater " + n(crater));
        drive(40F, 0F, true);
        // the ruts across the road, seen from behind the car: the road's own ruts are left out over their holes
        frame(0F, 120F, v.z[0] - 1500F, 0F, 6F);
        int holes = snow.field.holesCut();
        int leftOut = roads.leftOut;
        canvas.reset();
        canvas.keeping = true;
        roads.drawLayer(canvas);
        canvas.keeping = false;
        int ruts = canvas.kept.size();
        int over = 0;
        for (float[] c : canvas.kept) {
            float mx = 0F;
            float mz = 0F;
            for (int k = 0; k < c.length; k += 3) {
                mx += c[k] * 3F / c.length;
                mz += c[k + 2] * 3F / c.length;
            }
            over += snow.field.inHole(mx, mz) ? 1 : 0;
        }
        check(F, "the road's ruts are left out where the wheels' ruts are cut through them", holes > 0 && leftOut > 0
                && ruts > 0 && over == 0, holes + " holes, " + leftOut + " steps of ruts left out, " + ruts
                        + " rut polygons drawn, " + over + " over a hole");
    }

    /**
     * A car sits down in the snow (the owner, 2026-12-05: "give the snow
     * actual depth"): the berms beside and behind it are drawn among its
     * polygons after them all, over its lower body and wheels, seen from
     * behind it and from its side; and seen from its side, the berm across
     * the trench, behind the car, before them all, so the car covers it.
     */
    private void carInTheSnow() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        for (int t = 0; t < 20; t++) {
            drive(40F, 0F, true);
        }
        int standing = 0;
        float least = Float.MAX_VALUE;
        StringBuilder each = new StringBuilder();
        for (int w = 0; w < RaceView.WHEELS; w++) {
            float x = v.wheelX[w];
            float z = v.wheelZ[w];
            float bed = snow.field.height(x, z);
            float floor = topAt(snow, x, z);
            float beside = Math.min(topAt(snow, x - 12F, z), topAt(snow, x + 12F, z));
            least = Math.min(least, beside - floor);
            standing += floor <= bed * 0.35F && beside - floor >= bed * 0.5F ? 1 : 0;
            each.append(w == 0 ? "" : ", ").append(n(floor)).append(" under it, ").append(n(beside)).append(" beside");
        }
        check(F, "a car sits in the snow: each wheel stands in its rut, the snow beside it above the tyre's foot",
                standing == 4, standing + " of 4 wheels down in their ruts (" + each + "); the snow beside a tyre stands"
                        + " at least " + n(least) + " over its rut's floor");
    }

    /** True if facet {@code c} (x, y, z of three corners) lies within {@link SnowField#FINE} of the eye at {@code (x, z)}: band 0's, each corner where it lies. */
    private static boolean fine(float[] c, float x, float z) {
        float dx = (c[0] + c[3] + c[6]) / 3F - x;
        float dz = (c[2] + c[5] + c[8]) / 3F - z;
        return dx * dx + dz * dz < SnowField.FINE * SnowField.FINE;
    }

    private static float luma(int rgb) {
        return 0.299F * (rgb >> 16 & 0xff) + 0.587F * (rgb >> 8 & 0xff) + 0.114F * (rgb & 0xff);
    }

    /**
     * A road on the flat ground has windrows along both its edges, their crests at least 30 above the road's snow
     * and none on it; the road is packed snow low on the ground, lower than the bed beside it, with ruts along it;
     * a car driving off it through a bank breaks it, and the snowfall builds it up again (concept B, picked by the
     * owner on 2026-12-12).
     */
    private void banksAndRoads() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowRoads roads = snow.roads;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float top = 250F - SnowField.ROAD_SNOW; // the road's snow
        // one long road along the way the eye looks, on the flat ground
        v.pieces = 1;
        v.pieceX = new float[] {0F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {4000F};
        v.pieceRadX = new float[] {700F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {4000F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        roads.start(v);
        snow.field.start(v, roads, 0F, 1F);
        float[] b = new float[4];
        int left = 0;
        int right = 0;
        int onRoad = 0;
        for (int i = 0; roads.bankAt(i, b); i++) {
            left += b[2] < -0.5F ? 1 : 0;
            right += b[2] > 0.5F ? 1 : 0;
            onRoad += roads.on(b[0] + b[2] * SnowRoads.BANK_WIDE / 3F, b[1] + b[3] * SnowRoads.BANK_WIDE / 3F) ? 1 : 0;
        }
        // the eye over the road, looking along it
        v.x[0] = 0F;
        v.z[0] = 1200F;
        frame(0F, 120F, 900F, 0F, 6F);
        int ruts = roads.drawnRuts;
        int queued = roads.queuedBanks;
        int faces = roads.drawnFaces;
        // the banks alone: above the bed, beside the road
        canvas.reset();
        canvas.keeping = true;
        for (int q = 0; q < queued; q++) {
            roads.drawBank(canvas, q);
        }
        canvas.keeping = false;
        float crest = 250F;
        float inside = 0F; // the farthest a bank reaches in over the road from its edge
        for (float[] c : canvas.kept) {
            for (int k = 0; k < c.length; k += 3) {
                crest = Math.min(crest, c[k + 1]);
                if (roads.on(c[k], c[k + 2])) {
                    inside = Math.max(inside, Math.min(700F - Math.abs(c[k]), Math.min(c[k + 2], 8000F - c[k + 2])));
                }
            }
        }
        // the road's snow: the bed's own facets, packed down on it low; the bed beside it higher
        float deep = SnowBed.deep(weather.depth);
        float beside = Float.MAX_VALUE;
        for (float z = 600F; z < 7000F; z += 50F) {
            beside = Math.min(beside, Math.min(snow.field.height(-700F - 300F, z), snow.field.height(700F + 300F, z)));
        }
        keptBed(snow);
        int packed = 0;
        float layer0 = Float.MAX_VALUE;
        float layer1 = -Float.MAX_VALUE;
        for (float[] c : canvas.kept) {
            if (fine(c, 0F, 900F) && roads.on(c[0], c[2]) && roads.on(c[3], c[5]) && roads.on(c[6], c[8])) {
                packed++;
                for (int k = 1; k < c.length; k += 3) {
                    layer0 = Math.min(layer0, c[k]);
                    layer1 = Math.max(layer1, c[k]);
                }
            }
        }
        // a car off the road through the bank on its left: the bank piece there breaks
        int broken = roads.broken;
        v.z[0] = 3000F;
        for (int t = 0; t < 12; t++) {
            v.x[0] = -560F - 40F * t;
            v.grounded[0] = true;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                v.contact[w] = true;
                v.wheelX[w] = v.x[0] + ((w & 1) == 0 ? -40F : 40F);
                v.wheelY[w] = 250F;
                v.wheelZ[w] = v.z[0] + (w < 2 ? 70F : -70F);
            }
            v.vx[0] = -40F;
            v.vz[0] = 0F;
            ticks(1);
        }
        int breaks = roads.broken - broken;
        int hit = -1; // the left bank's piece where the car went through
        float nearest = Float.MAX_VALUE;
        for (int i = 0; roads.bankAt(i, b); i++) {
            if (b[2] < -0.5F && Math.abs(b[1] - 3000F) < nearest) {
                nearest = Math.abs(b[1] - 3000F);
                hit = i;
            }
        }
        float justAfter = hit < 0 ? 1F : roads.grown(hit);
        v.x[0] = -3000F; // gone
        ticks(SnowRoads.BANK_REGROWS);
        float later = hit < 0 ? 0F : roads.grown(hit);
        roads.stop();
        snow.field.stop();
        check(F, "banks of snow stand along the roads, and the road is packed and rutted", left >= 20 && right >= 20
                && onRoad == 0 && queued >= 10 && faces >= queued * 4 && crest < top - 30F
                && crest >= 250F - SnowField.highest(deep) && inside <= 6.5F && packed >= 20 && layer0 >= 246F
                && layer1 <= 250F && beside > SnowField.ROAD_SNOW + 10F && ruts >= 20
                && breaks >= 1 && justAfter < SnowRoads.BANK_SHOWS && later == 1F,
                left + " bank pieces along the left edge and " + right + " along the right, " + onRoad
                        + " on the road; " + queued + " near the eye drawn in " + faces + " faces, the highest "
                        + n(top - crest) + " above the road's snow and none more than " + n(inside) + " in from the"
                        + " road's edge; " + packed + " facets of the bed packed down on the road " + n(250F - layer1)
                        + " to " + n(250F - layer0) + " up, the bed 300 beside it at least " + n(beside) + " up; " + ruts
                        + " stretches of ruts; a car off the road broke " + breaks + " bank piece, " + n(justAfter)
                        + " of it left, " + n(later) + " after " + SnowRoads.BANK_REGROWS / 19 + " s of snowfall");
    }

    /**
     * A stage with many roads: every bank piece along them is laid (stage 16
     * has more than 4,096), they draw wherever the eye is, and when more are
     * in view than are drawn, the nearest are.
     */
    private void manyBanks() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowRoads roads = snow.roads;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        // a town of blocks 600 across and 1000 apart, each a road piece with banks round it
        int across = 40;
        int n = across * across;
        v.pieces = n;
        v.pieceX = new float[n];
        v.pieceY = new float[n];
        v.pieceZ = new float[n];
        v.pieceRadX = new float[n];
        v.pieceRadY = new float[n];
        v.pieceRadZ = new float[n];
        v.pieceXY = new int[n];
        v.pieceZY = new int[n];
        for (int i = 0; i < n; i++) {
            v.pieceX[i] = i % across * 1000F;
            v.pieceY[i] = 250F;
            v.pieceZ[i] = i / across * 1000F;
            v.pieceRadX[i] = 300F;
            v.pieceRadY[i] = 10F;
            v.pieceRadZ[i] = 300F;
        }
        roads.start(v);
        snow.field.start(v, roads, 0F, 1F);
        int laid = roads.banks;
        // over the blocks laid last
        frame(across * 1000F - 1500F, 120F, across * 1000F - 2500F, 0F, 6F);
        int last = roads.queuedBanks;
        // over the town's middle, looking back over the blocks laid first: the farthest come first in the list
        float eyeX = across * 500F;
        float eyeZ = across * 500F;
        frame(eyeX, 120F, eyeZ, 180F, 6F);
        int queued = roads.queuedBanks;
        int faces = roads.drawnFaces;
        boolean[] drawn = new boolean[laid];
        for (int q = 0; q < queued; q++) {
            drawn[roads.queued(q)] = true;
        }
        // the pieces near the eye and straight ahead of it: every one drawn
        float[] b = new float[4];
        int near = 0;
        int missed = 0;
        for (int i = 0; roads.bankAt(i, b); i++) {
            float dx = b[0] + b[2] * SnowRoads.BANK_WIDE * 0.4F - eyeX;
            float dz = b[1] + b[3] * SnowRoads.BANK_WIDE * 0.4F - eyeZ;
            if (dz < -300F && Math.abs(dx) < -dz && dx * dx + dz * dz < 2000F * 2000F) {
                near++;
                missed += drawn[i] ? 0 : 1;
            }
        }
        roads.stop();
        snow.field.stop();
        check(F, "a stage with many roads lays every bank piece and draws the nearest", laid > 4096 && last > 0
                && queued == SnowRoads.BANKS_DRAWN && faces >= queued * 4 && near >= 10 && missed == 0,
                laid + " bank pieces round " + n + " road pieces; " + last + " drawn over the last laid; "
                        + queued + " of the most drawn in a frame over the middle (" + faces + " faces), " + near
                        + " near the eye and ahead of it, " + missed + " of them left out");
    }

    /** A landing presses the car's own outline into the bed, turned as the car is; a car at rest on its roof leaves its shape too. */
    private void carShapes() {
        backCars = "check";
        start(Weather.SNOW);
        backCars = null;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        // on its roof, sliding, then at rest: its roof and bonnet press their shape into the snow
        for (int t = 0; t < 10; t++) {
            roofSlide(10F);
        }
        for (int t = 0; t < 5; t++) {
            roofSlide(0F);
        }
        float mx = v.x[0];
        float mz = v.z[0];
        int inside = 0;
        int pressedInside = 0;
        int pressedOutside = 0;
        for (float dx = -60F; dx <= 60F; dx += 4F) {
            for (float dz = -90F; dz <= 90F; dz += 4F) {
                boolean pressed = topAt(snow, mx + dx, mz + dz) < snow.field.height(mx + dx, mz + dz) - 1F;
                boolean underRoof = Math.abs(dx) < 11F && dz < -6F && dz > -26F; // the roof, upside down (x turns round)
                boolean clear = Math.abs(dx) > 30F || Math.abs(dz) > 70F;
                inside += underRoof ? 1 : 0;
                pressedInside += underRoof && pressed ? 1 : 0;
                pressedOutside += clear && pressed && Math.abs(dz) > 70F + 10F * 10F ? 1 : 0;
                pressedOutside += Math.abs(dx) > 30F && pressed ? 1 : 0;
            }
        }
        float under = topAt(snow, mx, mz - 16F);
        frame(mx, 120F, mz - 500F, 0F, 6F);
        int tiles = snow.press.drawnTiles;
        int holes = snow.field.holesCut();
        v.capsized[0] = false;
        v.xy[0] = 0;
        check(F, "a car at rest on its roof leaves its shape", pressedInside == inside && pressedOutside == 0
                && under <= 1F && tiles > 0 && holes >= tiles,
                pressedInside + " of " + inside + " places under its roof pressed, the snow there " + n(under)
                        + " up in a bed " + n(deep) + " deep; " + pressedOutside + " pressed clear of the car; " + tiles
                        + " tiles drawn, " + holes + " holes cut in the bed for them");
    }

    /** True if a kept polygon (x, y, z of each corner in turn, convex) lies over {@code (x, z)} seen from above. */
    private static boolean bedOver(java.util.List<float[]> kept, float x, float z) {
        for (float[] c : kept) {
            int n = c.length / 3;
            float twice = areaFromAbove(c);
            boolean inside = Math.abs(twice) > 1e-3F;
            for (int k = 0; k < n && inside; k++) {
                int m = (k + 1) % n;
                float side = (c[m * 3] - c[k * 3]) * (z - c[k * 3 + 2]) - (c[m * 3 + 2] - c[k * 3 + 2]) * (x - c[k * 3]);
                inside = twice > 0F ? side >= 0F : side <= 0F;
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }

    /** The bed gets deeper with the snowfall, and so do the marks pressed into it. */
    private void bedDeepens() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(1);
        float thin = SnowBed.deep(weather.depth);
        for (int t = 0; t < 10; t++) {
            drive(40F, 0F, true);
        }
        float rx = v.x[0] - 40F;
        float rz = v.z[0] - 200F;
        float first = snow.field.height(rx, rz) - topAt(snow, rx, rz);
        lift();
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        v.x[0] += 2000F;
        for (int t = 0; t < 10; t++) {
            drive(40F, 0F, true);
        }
        rx = v.x[0] - 40F;
        rz = v.z[0] - 200F;
        float last = snow.field.height(rx, rz) - topAt(snow, rx, rz);
        lift();
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float capped = SnowBed.deep(weather.depth);
        float[] crest = crestNear(3000F, 3000F);
        float crestThin = SnowField.top(crest[0], crest[1], thin);
        float crestDeep = SnowField.top(crest[0], crest[1], deep);
        check(F, "the bed gets deeper, and the marks in it with it", thin >= 2F && deep > thin * 1.2F
                && deep <= 24F + 0.01F && capped == deep && last > first * 1.1F && crestDeep > crestThin * 1.2F,
                "the bed " + n(thin) + " units deep when a race starts, " + n(deep) + " after four minutes and "
                        + n(capped) + " after eight; a wheel's rut " + n(first) + " deep at the start and " + n(last)
                        + " at the cap; a drift's crest stands " + n(crestThin) + " then " + n(crestDeep) + " high");
    }

    /**
     * The bed's drifts lie all over the map; a car that runs into a crest breaks it (powder and lumps), its trench is
     * cut through it, and the snowfall builds it up again.
     */
    private void drifts() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowBed bed = snow.bed;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        // crests far from the track and near it, as high as a drift stands
        int crests = 0;
        for (int k = 0; k < 40; k++) {
            float[] c = crestNear(-20000F + k * 1000F, 9000F - k * 600F);
            crests += SnowField.top(c[0], c[1], deep) > deep * 1.6F ? 1 : 0;
        }
        // a car into one, across it
        float[] c = crestNear(7000F, -4700F);
        float wx = SnowField.downwindX();
        float wz = SnowField.downwindZ();
        frame(c[0], 100F, c[1] - 600F, 0F, 0F); // the eye near it: the bed there as drawn near the eye
        // across the car's way along the crest (the check's car has no body: its wheels cut the crest)
        float rx = -wz;
        float rz = wx;
        float[] was = new float[61];
        for (int i = 0; i < was.length; i++) {
            was[i] = topAt(snow, c[0] + rx * (i - 30) * 2F, c[1] + rz * (i - 30) * 2F);
        }
        int lumps = Weather.lumps();
        int flattened = bed.flattened;
        for (int t = -6; t <= 6; t++) {
            atDrift(new float[] {c[0] + wx * 40F * t, c[1] + wz * 40F * t}, wx * 40F, wz * 40F, true);
        }
        flattened = bed.flattened - flattened;
        int thrown = Weather.lumps() - lumps;
        v.x[0] += 5000F;
        ticks(1);
        frame(c[0], 100F, c[1] - 600F, 0F, 0F);
        int deepest = 0; // where the wheels cut it most
        float cutBy = -Float.MAX_VALUE;
        for (int i = 0; i < was.length; i++) {
            float by = was[i] - topAt(snow, c[0] + rx * (i - 30) * 2F, c[1] + rz * (i - 30) * 2F);
            if (by > cutBy) {
                cutBy = by;
                deepest = i;
            }
        }
        float px = c[0] + rx * (deepest - 30) * 2F;
        float pz = c[1] + rz * (deepest - 30) * 2F;
        float cut = was[deepest] - cutBy;
        ticks(Snow.RUT_FILLS + 19);
        frame(c[0], 100F, c[1] - 600F, 0F, 0F);
        float filled = topAt(snow, px, pz);
        check(F, "drifts lie all over the map and a car breaks them", crests >= 30 && flattened == 1 && thrown >= 2
                && cut < was[deepest] - deep && filled > was[deepest] - 1F,
                crests + " of 40 places across the map have a drift's crest over " + n(deep * 1.6F) + " up; a car"
                        + " across one breaks it (" + flattened + ", " + thrown + " lumps thrown) and cuts it from "
                        + n(was[deepest]) + " to " + n(cut) + " in its wheels' track; " + n(filled) + " again after "
                        + (Snow.RUT_FILLS / 19 + 1)
                        + " s of snowfall");
    }

    /** The crest of the drift nearest downwind of {@code (x, z)}, where it stands highest within a drift's length along it: x and z. */
    private static float[] crestNear(float x, float z) {
        float[] r = new float[4];
        float[] best = {x, z};
        float most = -1F;
        for (int k = 0; k < 24; k++) {
            float ax = x + SnowField.downwindZ() * k * 50F;
            float az = z - SnowField.downwindX() * k * 50F;
            SnowField.ridgeAt(ax, az, r);
            float to = SnowField.after(r[2], r[0]) * SnowField.DRIFT_GAP;
            float cx = ax + SnowField.downwindX() * to;
            float cz = az + SnowField.downwindZ() * to;
            float h = SnowField.top(cx, cz, 24F);
            if (h > most) {
                most = h;
                best[0] = cx;
                best[1] = cz;
            }
        }
        return best;
    }

    /**
     * Drifts make a soft thump only when they are hit hard (the owner, 2026-12-02): a car through a drift slowly,
     * or fast along its length, is not heard; one fast squarely across it is, once while it ploughs on through
     * the next, and again a second later.
     */
    private void thumps() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowBed bed = snow.bed;
        float deep = SnowBed.deep(weather.depth);
        float fast = Snow.THUMP_INTO + 60F;
        // each pass: across (1) or along (0) a fresh drift's crest, how fast, and the ticks before it
        float[][] passes = {{1F, 40F, 1F}, {0F, fast, 1F}, {1F, fast, 1F}, {1F, fast, 1F},
                {1F, fast, Snow.THUMP_EVERY}};
        int[] heard = new int[passes.length];
        int[] flat = new int[passes.length];
        float wx = SnowField.downwindX();
        float wz = SnowField.downwindZ();
        for (int k = 0; k < passes.length; k++) {
            float[] d = crestNear(6000F + k * 2000F, -4700F);
            for (int t = 1; t < passes[k][2]; t++) {
                atDrift(d, 0F, 0F, false); // in the air meanwhile
            }
            float speed = passes[k][1];
            int wasHeard = snow.heard;
            int wasFlat = bed.flattened;
            if (passes[k][0] > 0F) {
                atDrift(d, wx * speed, wz * speed, true);
            } else {
                atDrift(d, wz * speed, -wx * speed, true);
            }
            heard[k] = snow.heard - wasHeard;
            flat[k] = bed.flattened - wasFlat;
        }
        check(F, "a drift is heard only when it is hit hard", flat[0] == 1 && flat[1] == 1 && flat[2] == 1
                && flat[3] == 1 && flat[4] == 1 && heard[0] == 0 && heard[1] == 0 && heard[2] == 1 && heard[3] == 0
                && heard[4] == 1,
                "drifts broken " + java.util.Arrays.toString(flat) + ", thumps heard " + java.util.Arrays.toString(heard)
                        + ": slowly across, fast (" + n(fast) + " a tick) along, fast across, fast across the next"
                        + " tick, fast across " + Snow.THUMP_EVERY / 19 + " s later");
        // heaps (thrown up by a blast, or left where a car stopped) the same: each on a drift's windward slope, away
        // from its crest, settled before the car comes; driven onto slowly, fast, fast the next tick, fast a second
        // later
        start(Weather.SNOW);
        Snow heaped = weather.snow;
        float[][] heapPasses = {{40F, 0F}, {fast, 0F}, {fast, 1F}, {fast, Snow.THUMP_EVERY}};
        float[][] heapAt = new float[heapPasses.length][];
        for (int k = 0; k < heapPasses.length; k++) {
            float[] crest = crestNear(28000F + k * 2000F, 11000F);
            float hx = crest[0] + wx * 0.4F * SnowField.DRIFT_GAP;
            float hz = crest[1] + wz * 0.4F * SnowField.DRIFT_GAP;
            heaped.heap(hx, 250F, hz, 60F, 20F);
            heapAt[k] = new float[] {hx, hz - 70F}; // car 0 there has its front wheels on the heap's middle
        }
        float[] away = {heapAt[0][0], heapAt[0][1] - 3000F};
        for (int t = 0; t < Snow.HEAP_SETTLES; t++) {
            atDrift(away, 0F, 0F, false);
        }
        int[] heapHeard = new int[heapPasses.length];
        for (int k = 0; k < heapPasses.length; k++) {
            for (int t = 1; t < heapPasses[k][1]; t++) {
                atDrift(away, 0F, 0F, false); // in the air meanwhile
            }
            int was = heaped.heapThumps;
            atDrift(heapAt[k], 0F, heapPasses[k][0], true);
            heapHeard[k] = heaped.heapThumps - was;
        }
        check(F, "a heap is heard only when it is hit hard", heapHeard[0] == 0 && heapHeard[1] == 1
                && heapHeard[2] == 0 && heapHeard[3] == 1,
                "thumps heard " + java.util.Arrays.toString(heapHeard) + ": slowly onto a heap, fast (" + n(fast)
                        + " a tick), fast onto the next the next tick, fast " + Snow.THUMP_EVERY / 19 + " s later");
    }

    /** Car 0 on (or over) drift {@code d}'s middle for a tick, moving {@code vx, vz}. */
    private void atDrift(float[] d, float vx, float vz, boolean onGround) {
        v.x[0] = d[0];
        v.z[0] = d[1];
        v.vx[0] = vx;
        v.vz[0] = vz;
        v.grounded[0] = onGround;
        v.y[0] = onGround ? 220F : 60F;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.contact[w] = onGround;
            v.wheelX[w] = v.x[0] + ((w & 1) == 0 ? -40F : 40F);
            v.wheelY[w] = onGround ? 250F : 90F;
            v.wheelZ[w] = v.z[0] + (w < 2 ? 70F : -70F);
        }
        ticks(1);
    }

    /**
     * Driving does not turn the snowfall into streaks ("Snow stays light
     * while driving"): a flake is as short from a car at 110 a tick as from
     * one standing; nearly as many are shown, so the snowfall does not
     * disappear while driving (the owner, 2026-12-01).
     */
    private void snowAtSpeed() {
        start(Weather.SNOW);
        ticks(3);
        frame(0F, 100F, -400F, 0F, 0F);
        float stillLong = weather.fall.longest;
        int stillFalling = weather.fall.fallingNow;
        int stillShown = weather.fall.shown;
        for (int t = 0; t < 10; t++) {
            drive(110F, 0F, true);
        }
        frame(v.x[0], 100F, v.z[0] - 400F, 0F, 0F);
        float fastLong = weather.fall.longest;
        int fastFalling = weather.fall.fallingNow;
        check(F, "snow stays light while driving and does not disappear", stillShown > 50 && fastLong <= stillLong * 1.1F + 0.5F
                && fastFalling <= stillFalling && fastFalling >= stillFalling * 0.85F,
                "the longest flake (a far one, as wide as it is long) from a standing car " + n(stillLong)
                        + " units, from one at 110 a tick " + n(fastLong) + "; of the pattern " + stillFalling
                        + " flakes fall around a standing car, " + fastFalling + " around the fast one");
    }

    /**
     * Rain's streaks stay short at speed (the owner, 2026-12-01: "the
     * streaks extend a lot when driving"): from a car at 110 a tick the
     * longest drop is at most three times what it is from a standing one.
     */
    private void rainAtSpeed() {
        start(Weather.RAIN);
        ticks(3);
        frame(0F, 100F, -400F, 0F, 0F);
        float stillLong = weather.fall.longest;
        int stillShown = weather.fall.shown;
        for (int t = 0; t < 10; t++) {
            drive(110F, 0F, true);
        }
        frame(v.x[0], 100F, v.z[0] - 400F, 0F, 0F);
        float fastLong = weather.fall.longest;
        int fastShown = weather.fall.shown;
        check(F, "rain's streaks stay short while driving", stillShown > 50 && fastShown > 50
                && fastLong <= stillLong * 3F, "the longest drop (a far one) from a standing car " + n(stillLong)
                        + " units, from one at 110 a tick " + n(fastLong) + "; " + stillShown + " and " + fastShown
                        + " drops shown");
    }

    /** The cars stand in the bed: snow about each wheel on the ground, a wave at the nose of one that ploughs, powder behind a fast one, spindrift over it all. */
    private void snowAboutTheCars() {
        backCars = "check";
        lowCars = true;
        start(Weather.SNOW);
        backCars = null;
        lowCars = false;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS); // the snow at its cap: a low car's floor is in it
        SnowBed bed = snow.bed;
        for (int t = 0; t < 5; t++) {
            drive(10F, 0F, true);
        }
        int slowPlumes = snow.plumes;
        int slowClumps = snow.clumps;
        frame(v.x[0] - 200F, 120F, v.z[0] - 500F, 20F, 10F);
        int wheels = 0;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            wheels += topAt(snow, v.wheelX[w], v.wheelZ[w]) < snow.field.height(v.wheelX[w], v.wheelZ[w]) - 3F ? 1 : 0;
        }
        int noses = bed.drawnNoses;
        int streamers = 0;
        for (int t = 0; t < 40; t++) {
            drive(60F, 0F, true);
            frame(v.x[0] - 200F, 120F, v.z[0] - 500F, 20F, 10F);
            streamers = Math.max(streamers, bed.drawnStreamers);
        }
        int cruising = snow.plumes;
        int clumpsBefore = snow.clumps;
        for (int t = 0; t < 40; t++) {
            drive(120F, 0F, true);
        }
        int plumes = snow.plumes - cruising;
        int clumps = snow.clumps - clumpsBefore;
        float ploughs = bed.plough[0];
        drive(60F, 0F, false);
        frame(v.x[0] - 200F, 120F, v.z[0] - 500F, 20F, 10F);
        int inAir = bed.drawnNoses;
        check(F, "the cars stand in the bed and plough it", wheels == 4 && noses == 1 && ploughs > 1F && inAir == 0,
                wheels + " wheels on the ground down in their ruts, " + noses + " wave at the nose of a car"
                        + " cutting " + n(ploughs) + " deep; " + inAir + " about a car in the air");
        check(F, "powder behind a fast car, spindrift over the bed", plumes >= 20 && slowPlumes == 0
                && cruising < plumes && streamers >= 3 && clumps >= 5 && slowClumps == 0,
                plumes + " puffs of powder in 40 ticks at 120 a tick (" + clumps + " clumps of snow among them), "
                        + cruising + " at 60, " + slowPlumes + " at 10 (" + slowClumps + " clumps); up to " + streamers
                        + " streamers of spindrift in the picture");
    }

    /**
     * Concept B's drifts (the owner picked it, 2026-12-12): sampled every 8 units along the wind at the snow's cap,
     * away from any road, each rises over at least twice the way it falls, its crest at most 66 up and the tallest
     * at least 50, its troughs 8 to 24 up; along a crest its height changes by a third or more; within 2000 units
     * the highest and the lowest differ by 40 or more. Drawn from a chase camera, the facets near the eye are at
     * most 160 on a side, off a regular grid and smaller than those far off.
     */
    private void sculptedDrifts() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        float wx = SnowField.downwindX();
        float wz = SnowField.downwindZ();
        float rx = -wz; // along the ridges
        float rz = wx;
        int drifts = 0;
        int steep = 0;
        float crestMost = 0F;
        float crestLeast = Float.MAX_VALUE;
        float troughLeast = Float.MAX_VALUE;
        float troughMost = 0F;
        for (int line = 0; line < 8; line++) {
            float ox = 9000F + rx * line * 700F;
            float oz = -6000F + rz * line * 700F;
            float last = snow.field.bed(ox, oz);
            boolean rising = true;
            float troughAt = Float.NaN;
            float crestAt = Float.NaN;
            for (float d = 8F; d < 6000F; d += 8F) {
                float h = snow.field.bed(ox + wx * d, oz + wz * d);
                if (rising && h < last) {
                    rising = false;
                    crestAt = d - 8F;
                    if (!Float.isNaN(troughAt)) {
                        crestMost = Math.max(crestMost, last);
                        crestLeast = Math.min(crestLeast, last);
                    }
                } else if (!rising && h > last) {
                    rising = true;
                    if (!Float.isNaN(troughAt)) {
                        drifts++;
                        steep += crestAt - troughAt >= 2F * (d - 8F - crestAt) ? 1 : 0;
                    }
                    troughAt = d - 8F;
                    troughLeast = Math.min(troughLeast, last);
                    troughMost = Math.max(troughMost, last);
                }
                last = h;
            }
        }
        // along six crests, each followed 3000 units along its ridge: its height rises and dies by a third or more
        int changing = 0;
        float leastChange = Float.MAX_VALUE;
        for (int k = 0; k < 6; k++) {
            float[] c = crestNear(-15000F + k * 2300F, 14000F - k * 1700F);
            float cx = c[0];
            float cz = c[1];
            float lo = Float.MAX_VALUE;
            float hi = 0F;
            for (int s = 0; s < 60; s++) {
                // the crest a step on along the ridge: the highest within half a drift's gap across it
                float bx = cx + rx * 50F;
                float bz = cz + rz * 50F;
                float best = -1F;
                for (float a = -SnowField.DRIFT_GAP / 2F; a <= SnowField.DRIFT_GAP / 2F; a += 4F) {
                    float h = snow.field.bed(bx + wx * a, bz + wz * a);
                    if (h > best) {
                        best = h;
                        cx = bx + wx * a;
                        cz = bz + wz * a;
                    }
                }
                lo = Math.min(lo, best);
                hi = Math.max(hi, best);
            }
            float change = (hi - lo) / Math.max(1e-3F, hi);
            leastChange = Math.min(leastChange, change);
            changing += change >= 1F / 3F ? 1 : 0;
        }
        // within 2000 units, anywhere: the highest over the lowest
        float leastRange = Float.MAX_VALUE;
        for (int k = 0; k < 6; k++) {
            float lo = Float.MAX_VALUE;
            float hi = 0F;
            for (float x = 0F; x <= 2000F; x += 20F) {
                for (float z = 0F; z <= 2000F; z += 20F) {
                    float h = snow.field.bed(30000F - k * 9000F + x, -20000F + k * 7000F + z);
                    lo = Math.min(lo, h);
                    hi = Math.max(hi, h);
                }
            }
            leastRange = Math.min(leastRange, hi - lo);
        }
        check(F, "concept B's drifts: a long slope up, a steep lee, a metre high, rising and dying along",
                drifts >= 40 && steep == drifts && crestMost <= 66F && crestMost >= 50F && troughLeast >= 8F
                        && troughMost <= 24F && changing == 6 && leastRange >= 40F,
                drifts + " drifts on 8 lines along the wind, " + steep + " rising over twice the way they fall; crests "
                        + n(crestLeast) + " to " + n(crestMost) + " up (at most 66, the tallest 50 or more), troughs "
                        + n(troughLeast) + " to " + n(troughMost) + " (8 to 24); " + changing + " of 6 crests change"
                        + " by a third or more along 3000 units (the least by " + n(leastChange * 100F) + "%); within"
                        + " 2000 units the snow's highest over its lowest by at least " + n(leastRange) + " (bed "
                        + n(deep) + " deep)");
        // the facets near a chase camera, and far off
        float ex = 9000F;
        float ez = -6000F;
        frame(ex, 120F, ez, 0F, 6F);
        keptBed(snow);
        int near = 0;
        float longest = 0F;
        Set<Integer> lengths = new HashSet<>();
        double nearArea = 0D;
        double farArea = 0D;
        int far = 0;
        for (int j = 0; j < canvas.kept.size(); j++) {
            float[] c = canvas.kept.get(j);
            if (c.length != 9) {
                continue;
            }
            double d = Math.hypot((c[0] + c[3] + c[6]) / 3F - ex, (c[2] + c[5] + c[8]) / 3F - ez);
            if (d > 2F * SnowField.SEEN) {
                farArea += Math.abs(areaFromAbove(c)) / 2F;
                far++;
            }
            if (d > 1500F) {
                continue;
            }
            near++;
            nearArea += Math.abs(areaFromAbove(c)) / 2F;
            for (int k = 0; k < 3; k++) {
                int m = (k + 1) % 3;
                float side = (float) Math.sqrt(sq(c[m * 3] - c[k * 3]) + sq(c[m * 3 + 1] - c[k * 3 + 1])
                        + sq(c[m * 3 + 2] - c[k * 3 + 2]));
                longest = Math.max(longest, side);
                lengths.add(Math.round(side));
            }
        }
        float bigger = near == 0 || far == 0 ? 0F : (float) ((farArea / far) / (nearArea / near));
        check(F, "concept B's chunky facets: smaller near the eye, off a grid",
                near >= 300 && longest <= 160F && lengths.size() >= 30 && bigger >= 2F,
                near + " facets within 1500 of a chase camera, the longest side " + n(longest) + " (160 at most), "
                        + lengths.size() + " lengths of side among them (a grid has a few); those past "
                        + n(2F * SnowField.SEEN) + " " + n(bigger) + " times their size");
        ExtrasCheck.waiting(F, "the owner signs off the snow beside concept B", "the owner looks at hidden pictures of"
                + " stage 1 in snow at its cap set beside concept B (nfm-lit/round-1212), then drives a race in snow,"
                + " and says whether the drifts, the low road between its windrows, the car's mould and the shards"
                + " look as the concept");
    }

    /**
     * Across a road at the snow's cap (concept B): the road's snow near the ground; a windrow along each edge, its
     * crest 30 or more over the road's snow within 150 of the edge and varying by a quarter along it; downwind of
     * the road the snow 100 to 450 out stands 10 or more higher than upwind, never over 78.
     */
    private void acrossARoad() {
        start(Weather.SNOW);
        Snow snow = weather.snow;
        SnowRoads roads = snow.roads;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        float deep = SnowBed.deep(weather.depth);
        // a long road along z, the wind across it towards +x: the lee is the right side
        v.pieces = 1;
        v.pieceX = new float[] {0F};
        v.pieceY = new float[] {250F};
        v.pieceZ = new float[] {4000F};
        v.pieceRadX = new float[] {700F};
        v.pieceRadY = new float[] {10F};
        v.pieceRadZ = new float[] {4000F};
        v.pieceXY = new int[] {0};
        v.pieceZY = new int[] {0};
        roads.start(v);
        snow.field.start(v, roads, 1F, 0F);
        float right = Math.signum(SnowField.downwindX()); // the downwind side
        v.x[0] = 0F;
        v.z[0] = 3300F;
        frame(0F, 120F, 3000F, 0F, 6F);
        float roadMost = 0F;
        float lee = 0F;
        float windward = 0F;
        float highest = 0F;
        int rows = 0;
        for (float z = 2000F; z <= 4400F; z += 100F) {
            for (float x = -600F; x <= 600F; x += 25F) {
                roadMost = Math.max(roadMost, snow.field.height(x, z));
            }
            for (float out = 100F; out <= 450F; out += 10F) {
                float down = snow.field.height(right * (700F + out), z);
                float up = snow.field.height(-right * (700F + out), z);
                lee += down;
                windward += up;
                highest = Math.max(highest, Math.max(down, up));
            }
            rows++;
        }
        int each = rows * 36;
        lee /= each;
        windward /= each;
        // the windrows as drawn: each side's crest every 40 along the road, within 150 of its edge
        int queued = roads.queuedBanks;
        canvas.reset();
        canvas.keeping = true;
        for (int q = 0; q < queued; q++) {
            roads.drawBank(canvas, q);
        }
        canvas.keeping = false;
        int slabs = 60;
        float[][] crest = new float[2][slabs];
        for (float[] c : canvas.kept) {
            for (int k = 0; k < c.length; k += 3) {
                float out = Math.abs(c[k]) - 700F;
                int slab = (int) ((c[k + 2] - 1800F) / 40F);
                if (out >= 0F && out <= 150F && slab >= 0 && slab < slabs) {
                    int side = c[k] < 0F ? 0 : 1;
                    crest[side][slab] = Math.max(crest[side][slab], 250F - SnowField.ROAD_SNOW - c[k + 1]);
                }
            }
        }
        float leastCrest = Float.MAX_VALUE;
        float leastVaries = Float.MAX_VALUE;
        int sidesSeen = 0;
        for (float[] side : crest) {
            float lo = Float.MAX_VALUE;
            float hi = 0F;
            int seen = 0;
            for (float h : side) {
                if (h > 0F) {
                    lo = Math.min(lo, h);
                    hi = Math.max(hi, h);
                    seen++;
                }
            }
            if (seen >= 10) {
                sidesSeen++;
                leastCrest = Math.min(leastCrest, lo);
                leastVaries = Math.min(leastVaries, (hi - lo) / hi);
            }
        }
        check(F, "concept B's road: low between chunky windrows, a taller drift in its lee",
                roadMost <= 4F && sidesSeen == 2 && leastCrest >= 30F && leastVaries >= 0.25F && lee >= windward + 10F
                        && highest <= SnowField.highest(deep) + 0.01F,
                "the road's snow at most " + n(roadMost) + " up (4 at most); windrows seen along " + sidesSeen
                        + " of 2 edges, their crests at least " + n(leastCrest) + " over the road's snow (30), varying"
                        + " by at least " + n(leastVaries * 100F) + "% along it (25); 100 to 450 out the snow "
                        + n(lee) + " up downwind, " + n(windward) + " upwind (10 or more higher), " + n(highest)
                        + " at its highest (" + n(SnowField.highest(deep)) + " at most)");
    }

    /**
     * A car through a drift taller than its body (concept B): behind it a trench at least as wide as its body down to
     * its underside, its wheels' ruts lower in its floor, walls rising a unit or more a unit across, berms over the
     * snow on both sides, snow heaped before its nose where it stops; no snow inside the car.
     */
    private void carMould() {
        backCars = "check";
        start(Weather.SNOW);
        backCars = null;
        Snow snow = weather.snow;
        ticks(WeatherFeature.SNOW_FULL_TICKS);
        CarShape shape = v.shape[0];
        float half = (shape.maxX - shape.minX) / 2F;
        float[] crest = crestNear(12000F, -9000F);
        v.x[0] = crest[0];
        v.z[0] = crest[1] - 600F;
        frame(v.x[0], 120F, v.z[0] - 300F, 0F, 6F);
        float section = crest[1] - 80F; // across the trench, on the drift's slope just before its crest
        float bedThere = snow.field.height(v.x[0], section);
        for (int t = 0; t < 20; t++) {
            mouldDrive(40F, shape); // through the crest and on 200 past it
        }
        for (int t = 0; t < 3; t++) {
            mouldDrive(0F, shape);
        }
        float under = snow.clearance(0);
        frame(v.x[0], 120F, v.z[0] - 300F, 0F, 6F);
        // across the trench
        float[] top = new float[121];
        float[] bed = new float[121];
        for (int i = 0; i <= 120; i++) {
            float x = v.x[0] + (i - 60) * 2F;
            top[i] = topAt(snow, x, section);
            bed[i] = snow.field.height(x, section);
        }
        int lo = 60;
        while (lo > 0 && top[lo - 1] <= under + 1F) {
            lo--;
        }
        int hi = 60;
        while (hi < 120 && top[hi + 1] <= under + 1F) {
            hi++;
        }
        float wide = (hi - lo) * 2F;
        float floor = top[60];
        float rut = Math.min(topAt(snow, v.x[0] + shape.hubX[2], section), topAt(snow, v.x[0] + shape.hubX[3], section));
        float steepest = 0F;
        for (int i = Math.max(0, lo - 20); i < lo; i++) {
            steepest = Math.max(steepest, (top[i] - top[i + 1]) / 2F);
        }
        float steepRight = 0F;
        for (int i = hi; i < Math.min(120, hi + 20); i++) {
            steepRight = Math.max(steepRight, (top[i + 1] - top[i]) / 2F);
        }
        steepest = Math.min(steepest, steepRight);
        float bermLeft = 0F;
        float bermRight = 0F;
        for (int i = 0; i <= 120; i++) {
            if (i < lo) {
                bermLeft = Math.max(bermLeft, top[i] - bed[i]);
            } else if (i > hi) {
                bermRight = Math.max(bermRight, top[i] - bed[i]);
            }
        }
        // before its nose, where it stopped
        float bow = 0F;
        for (float a = shape.maxZ; a <= shape.maxZ + 80F; a += 2F) {
            for (float x = -half; x <= half; x += 4F) {
                bow = Math.max(bow, topAt(snow, v.x[0] + x, v.z[0] + a) - snow.field.height(v.x[0] + x, v.z[0] + a));
            }
        }
        // under the car
        int inside = 0;
        float mostInside = 0F;
        for (float a = shape.minZ; a <= shape.maxZ; a += 4F) {
            for (float x = -half * 0.9F; x <= half * 0.9F; x += 4F) {
                float t = topAt(snow, v.x[0] + x, v.z[0] + a);
                mostInside = Math.max(mostInside, t);
                inside += t > under + 1F ? 1 : 0;
            }
        }
        check(F, "the whole car moulds deep snow: a trench of its width, ruts in its floor, walls, berms, a bow",
                bedThere > under + 10F && wide >= 2F * half && floor <= under + 1F && rut < floor - 1F
                        && steepest >= 1F && bermLeft > 1F && bermRight > 1F && bow > 1F && inside == 0,
                "through a drift " + n(bedThere) + " up, a body " + n(2F * half) + " wide, its underside "
                        + n(under) + " up: a trench " + n(wide) + " wide, its floor " + n(floor) + " up, the rear"
                        + " wheels' ruts " + n(rut) + "; its walls rise " + n(steepest) + " a unit across; berms "
                        + n(bermLeft) + " and " + n(bermRight) + " over the snow beside it, " + n(bow) + " heaped"
                        + " before its nose; " + inside + " places under it with snow above its underside (the most "
                        + n(mostInside) + ")");
    }

    /** As {@link #drive}, the wheels at the car's own hubs. */
    private void mouldDrive(float speed, CarShape shape) {
        v.vz[0] = speed;
        v.z[0] += speed;
        v.grounded[0] = true;
        v.y[0] = 250F - shape.maxY;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            v.contact[w] = true;
            v.wheelX[w] = v.x[0] + shape.hubX[w];
            v.wheelY[w] = 250F;
            v.wheelZ[w] = v.z[0] + shape.hubZ[w];
            v.wheelVZ[w] = speed;
            v.slipSide[w] = 0F;
        }
        ticks(1);
    }

    /**
     * Each snow deformation quality (the owner, 2026-12-12, "like Forza Horizon 3"): a car presses ruts at each,
     * a step up in finer cells, kept and drawn farther out; the setting is in the game's settings, the
     * console and {@code -Dnfm.snowdeform}, kept in a cookie of its own, and hidden runs use High.
     */
    private void deformQualities() {
        int saved = FeatureSettings.get(SnowPress.DEFORM);
        float[] cells = new float[4];
        float[] seen = new float[4];
        float[] marks = new float[4];
        try {
            for (int q = 0; q < 4; q++) {
                FeatureSettings.set(SnowPress.DEFORM, q);
                start(Weather.SNOW);
                Snow snow = weather.snow;
                ticks(1); // the quality applies from the first tick
                for (int t = 0; t < 20; t++) {
                    drive(40F, 0F, true);
                }
                cells[q] = snow.press.cell();
                seen[q] = snow.press.seen();
                marks[q] = snow.press.marksSeen();
            }
        } finally {
            FeatureSettings.set(SnowPress.DEFORM, saved);
        }
        boolean finer = true;
        for (int q = 1; q < 4; q++) {
            finer &= cells[q] < cells[q - 1] && seen[q] > seen[q - 1] && marks[q] > marks[q - 1];
        }
        FeatureSettings.Switch sw = FeatureSettings.find(SnowPress.DEFORM);
        boolean listed = sw != null && sw.values().length == 4 && "Low".equals(sw.name(0))
                && "Ultra".equals(sw.name(3)) && sw.kind == FeatureSettings.Kind.LOOK;
        check(F, "the snow deformation quality: Low, Medium, High, Ultra, finer and farther each step",
                finer && listed && saved == 2,
                "cells " + n(cells[0]) + ", " + n(cells[1]) + ", " + n(cells[2]) + ", " + n(cells[3]) + " units; marks"
                        + " pressed in tiles within " + n(seen[0]) + ", " + n(seen[1]) + ", " + n(seen[2]) + ", "
                        + n(seen[3]) + " and drawn as marks within " + n(marks[0]) + ", " + n(marks[1]) + ", "
                        + n(marks[2]) + ", " + n(marks[3]) + "; " + (listed ? "listed with its four names"
                                : "NOT listed with its four names") + " among the look's settings; a hidden run at "
                        + saved + " (High is 2)");
    }

    /** It is a look: it does not change races, and the race's copy is as it was after the weather read it. */
    private void onlyALook() {
        start(Weather.SNOW);
        v.x[0] = 12F;
        v.speed[0] = 77F;
        v.vz[0] = 33F;
        ticks(50);
        frame(0F, 100F, -400F, 20F, 5F);
        boolean untouched = v.x[0] == 12F && v.speed[0] == 77F && v.vz[0] == 33F && v.y[0] == 220F
                && v.grounded[0];
        check(F, "the weather only reads the race", !weather.changesRaces() && untouched,
                "changes races: " + weather.changesRaces() + "; the race's copy untouched: " + untouched
                        + " (the recorded races replayed in rain and snow prove the rest)");
    }
}

