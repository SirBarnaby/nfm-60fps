package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import nfm.lit.audio.Sound3D;
import nfm.lit.features.Canvas;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Features;
import nfm.lit.features.Particles;
import nfm.lit.features.RaceView;

/**
 * What the cars make of the wet road (weather, "Wet roads spray"): a mist
 * thrown up behind a car at speed, water thrown from a sliding or spinning
 * tyre (much more in a powerslide), a burst of it where two cars ram, and
 * some of it on the player's screen. Only a wheel that touches the ground
 * throws water: none comes off a car in the air. No puddles (the owner,
 * 2026-12-01).
 */
final class Wet {

    /** The spray's particles; they are the items from the base given to {@link #queue}. */
    static final int SPRAY = 900;
    /** How fast a car must go before its rear wheels raise a mist, units a tick, and the speed at which it is fullest. */
    static final float MIST_FROM = 12F;
    static final float MIST_FULL = 60F;
    /** How fast a tyre must slide before it throws water, units a tick, and the slide at which it throws most. */
    static final float SLIDE_FROM = 2.5F;
    static final float SLIDE_FULL = 14F;

    final Particles spray = new Particles(SPRAY);

    {
        spray.nearCars = true; // thrown up from under the wheels, against the cars: drawn among their polygons
    }
    private final Dice dice = new Dice(0L, "weather wet");
    private float windX;
    private float windZ;
    private int tick;
    private int mistRgb;
    /** Per car: the tick the last splash of its rams was heard. */
    private int[] heard = new int[0];
    /** Water thrown in the last tick: mist puffs, drops from sliding tyres, and bursts where cars rammed. */
    int misted;
    /** Rooster tails behind rear wheels and bow spray off front wheels in the last tick. */
    int tails;
    int bows;
    int thrown;
    int rammed;


    /** A race starts in the rain. */
    void start(RaceView r, float windX, float windZ) {
        this.windX = windX;
        this.windZ = windZ;
        tick = r.tick;
        dice.reset(r.seed, "weather wet");
        spray.clear();
        mistRgb = Rgb.mix(r.skyColor, 0xffffff, 0.6F);
        if (heard.length < r.cars) {
            heard = new int[r.cars];
        }
        java.util.Arrays.fill(heard, -100);
    }

    /** One tick: the cars throw water, the spray drifts and falls. */
    void tick(RaceView r, Lens[] lens, int players) {
        tick = r.tick;
        misted = 0;
        tails = 0;
        bows = 0;
        thrown = 0;
        rammed = 0;
        for (int c = 0; c < r.cars; c++) {
            if (!r.wasted[c]) {
                car(r, c, c < players ? lens[c] : null);
            }
        }
        rams(r, lens, players);
        spray.tick(windX, windZ);
    }

    private void car(RaceView r, int c, Lens lens) {
        float speed = r.groundSpeed(c);
        float mist = Math.max(0F, Math.min(1F, (speed - MIST_FROM) / (MIST_FULL - MIST_FROM)));
        float slid = 0F;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            if (!r.contact[at]) {
                continue; // in the air a tyre throws nothing
            }
            float x = r.wheelX[at];
            float y = r.wheelY[at];
            float z = r.wheelZ[at];
            // the mist behind the rear wheels at speed
            if (w >= 2 && mist > 0F && dice.next() < 0.35F + 0.65F * mist) {
                int i = spray.add(x, y - 4F, z, r.vx[c] * 0.3F + dice.between(-1.5F, 1.5F), -(2F + 5F * mist),
                        r.vz[c] * 0.3F + dice.between(-1.5F, 1.5F), dice.between(9F, 15F), 7F, 26F + 26F * mist,
                        mistRgb, 0.16F + 0.2F * mist, 0.1F, 0F, false);
                spray.water(i);
                misted++;
                if (mist > 0.25F && dice.next() < mist) {
                    // faster still: a rooster tail, thrown high behind the wheel and hanging there a second
                    i = spray.add(x, y - 6F, z, r.vx[c] * 0.42F + dice.between(-2F, 2F), -(6F + 11F * mist),
                            r.vz[c] * 0.42F + dice.between(-2F, 2F), dice.between(13F, 20F), 12F, 50F + 60F * mist,
                            mistRgb, 0.14F + 0.16F * mist, 0.07F, 0F, false);
                    spray.water(i);
                    tails++;
                }
            }
            // and off the front wheels, out to the sides: the bow of a car through standing water
            if (w < 2 && mist > 0.35F && dice.next() < 0.5F * mist) {
                float ox = x - r.x[c];
                float oz = z - r.z[c];
                float o = (float) Math.sqrt(ox * ox + oz * oz) + 1F;
                float out = 3F + 6F * mist;
                int i = spray.add(x, y - 3F, z, r.vx[c] * 0.3F + ox / o * out, -(2F + 4F * mist),
                        r.vz[c] * 0.3F + oz / o * out, dice.between(8F, 13F), 8F, 24F + 30F * mist, mistRgb,
                        0.16F + 0.14F * mist, 0.1F, 0F, false);
                spray.water(i);
                bows++;
            }
            // water off a tyre that slides, spins or is locked
            float slide = Math.abs(r.slipSide[at]) + Math.max(0F, Math.abs(r.slipLong[at]) - 2F) * 0.6F;
            float throwing = Math.max(0F, Math.min(1F, (slide - SLIDE_FROM) / (SLIDE_FULL - SLIDE_FROM)));
            if (throwing > 0F && speed > 2F) {
                // outwards from the car and up, with a little of the car's way
                float ox = x - r.x[c];
                float oz = z - r.z[c];
                float o = (float) Math.sqrt(ox * ox + oz * oz) + 1F;
                // a powerslide throws a sheet of it, fast, the harder and faster the slide the more (the owner,
                // 2026-12-01: "many more ... particles shooting from under the wheels with speed")
                float pace = Math.min(1F, speed / 40F);
                int drops = 2 + (int) (throwing * (3F + 5F * pace));
                float fast = 0.6F + 0.4F * pace;
                for (int k = 0; k < drops; k++) {
                    float out = dice.between(3F, 6F + 9F * throwing) * fast;
                    drop(x, y, z, r.vx[c] * 0.5F + ox / o * out + dice.between(-2F, 2F),
                            -dice.between(4F, 7F + 9F * throwing) * fast,
                            r.vz[c] * 0.5F + oz / o * out + dice.between(-2F, 2F));
                }
                for (int k = 0; k < 1 + (int) (throwing * 2F); k++) {
                    int i = spray.add(x, y - 3F, z, r.vx[c] * 0.4F + ox / o * (2F + 3F * throwing),
                            -(2.5F + 4F * throwing), r.vz[c] * 0.4F + oz / o * (2F + 3F * throwing),
                            dice.between(10F, 16F), 8F, 30F + 36F * throwing, mistRgb, 0.24F + 0.22F * throwing, 0.09F,
                            0F, false);
                    spray.water(i);
                }
                thrown += drops;
                slid = Math.max(slid, throwing);
            }
        }
        if (lens != null && slid > 0.5F && dice.next() < slid * 0.5F) {
            lens.splash(1); // the player's own powerslide throws some of it up onto the screen
        }
    }

    /** Where two cars ram, water bursts out of the gap between them, and a player rammed gets some on the screen. */
    private void rams(RaceView r, Lens[] lens, int players) {
        for (int k = 0; k < r.rams; k++) {
            float push = Math.abs(r.ramPush[k]);
            if (push < 2F) {
                continue;
            }
            int a = r.ramCar[k];
            int b = r.ramOther[k];
            int wa = a * RaceView.WHEELS + r.ramWheel[k];
            int wb = b * RaceView.WHEELS + r.ramOtherWheel[k];
            if (!r.contact[wa] && !r.contact[wb]) {
                continue;
            }
            float x = (r.wheelX[wa] + r.wheelX[wb]) / 2F;
            float y = Math.max(r.wheelY[wa], r.wheelY[wb]);
            float z = (r.wheelZ[wa] + r.wheelZ[wb]) / 2F;
            float hard = Math.min(1F, push / 12F);
            float vx = (r.vx[a] + r.vx[b]) * 0.25F;
            float vz = (r.vz[a] + r.vz[b]) * 0.25F;
            for (int d = 0; d < 4 + (int) (8F * hard); d++) {
                drop(x, y, z, vx + dice.between(-7F, 7F) * (0.5F + hard), -dice.between(4F, 8F + 8F * hard),
                        vz + dice.between(-7F, 7F) * (0.5F + hard));
            }
            int i = spray.add(x, y - 6F, z, vx, -(3F + 4F * hard), vz, dice.between(10F, 15F), 14F,
                    50F + 50F * hard, mistRgb, 0.3F, 0.1F, 0F, false);
            spray.water(i);
            rammed++;
            if (r.tick - heard[a] >= 6 && Features.hooks().sound3d()) {
                heard[a] = r.tick;
                Sound3D.pointSound(x, y, z, WeatherSounds.SPLASH, 0.3F + 0.5F * hard, dice.between(0.9F, 1.12F));
            }
            for (int c : new int[] {a, b}) {
                if (c < players && lens[c] != null) {
                    lens[c].splash(1 + (int) (2F * hard));
                }
            }
        }
    }

    /** A drop of water thrown from {@code (x, y, z)}: a small tumbling piece that falls back. */
    private void drop(float x, float y, float z, float vx, float vy, float vz) {
        int i = spray.add(x, y - 2F, z, vx, vy, vz, dice.between(7F, 13F), dice.between(1.2F, 2.4F), 0.8F, mistRgb,
                0.8F, 0.03F, -0.9F, false);
        spray.water(i);
    }

    /* ------------------------------------------------------------ drawing */

    /** Queues the spray (from {@code sprayBase}). */
    void queue(DrawQueue queue, int sprayBase) {
        spray.queue(queue, sprayBase);
    }

    void drawSpray(Canvas canvas, int item) {
        spray.draw(canvas, item);
    }
}
