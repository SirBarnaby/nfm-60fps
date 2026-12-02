package nfm.lit;

import nfm.lit.features.ExtrasCheck;

/**
 * The check of the game controllers' stick steering and button names
 * (controls, "A game controller's stick steers as finely as the player
 * sets it"), run with the conveniences' checks
 * ({@code java -cp madness.jar nfm.lit.features.ExtrasCheck qol}).
 */
public final class PadCheck {

    private PadCheck() {
    }

    public static void run(String feature) {
        steering(feature);
        pulses(feature);
        prompts(feature);
    }

    /** Classic is all or nothing past the dead zone; Linear and Progressive grow with the push, scaled by the sensitivity. */
    private static void steering(String feature) {
        int half = 32767 / 2;
        float classicIn = Gamepads.stickSteer(11000, Gamepads.CLASSIC, Gamepads.DEAD_ZONE_DEFAULT, 100);
        float classicOut = Gamepads.stickSteer(-13000, Gamepads.CLASSIC, Gamepads.DEAD_ZONE_DEFAULT, 100);
        float linear = Gamepads.stickSteer(half, Gamepads.LINEAR, 20, 100);
        float progressive = Gamepads.stickSteer(half, Gamepads.PROGRESSIVE, 20, 100);
        float full = Gamepads.stickSteer(-32767, Gamepads.PROGRESSIVE, 20, 100);
        float sharp = Gamepads.stickSteer(half, Gamepads.LINEAR, 20, 200);
        float dead = Gamepads.stickSteer(5000, Gamepads.LINEAR, 20, 200);
        boolean classic = classicIn == 0F && classicOut == -1F;
        boolean grows = Math.abs(linear - 0.375F) < 0.01F && Math.abs(progressive - 0.1406F) < 0.01F && full == -1F;
        boolean sensitive = Math.abs(sharp - 0.75F) < 0.01F && dead == 0F;
        ExtrasCheck.check(feature, "the stick steers by how far it is pushed, as set", classic && grows && sensitive,
                "Classic: inside the dead zone " + classicIn + ", past it " + classicOut + "; half way with a 20% dead"
                        + " zone Linear " + linear + " (0.375), Progressive " + progressive + " (0.141), full left "
                        + full + "; at 200% sensitivity " + sharp + " (0.75), inside the dead zone " + dead);
    }

    /** A push held for a share of the ticks holds the key that share of them, spread evenly. */
    private static void pulses(String feature) {
        int[] held = new int[3];
        int[] longestGap = new int[3];
        float[] shares = {0.25F, 0.5F, -0.75F};
        for (int k = 0; k < shares.length; k++) {
            Gamepads.Pulse p = new Gamepads.Pulse();
            int gap = 0;
            for (int t = 0; t < 40; t++) {
                int side = p.next(shares[k]);
                if (side != 0 && side == (shares[k] < 0 ? -1 : 1)) {
                    held[k]++;
                    gap = 0;
                } else {
                    gap++;
                    longestGap[k] = Math.max(longestGap[k], gap);
                }
            }
        }
        Gamepads.Pulse full = new Gamepads.Pulse();
        boolean always = full.next(1F) == 1 && full.next(1F) == 1 && full.next(0F) == 0;
        boolean ok = held[0] == 10 && held[1] == 20 && held[2] == 30 && longestGap[0] <= 3 && longestGap[1] <= 1
                && longestGap[2] <= 1 && always;
        ExtrasCheck.check(feature, "a part push holds the steering key for that share of the ticks", ok,
                "of 40 ticks held at 25% " + held[0] + ", 50% " + held[1] + ", 75% left " + held[2]
                        + " (10, 20, 30); longest gaps " + longestGap[0] + ", " + longestGap[1] + ", "
                        + longestGap[2] + "; a full push every tick, none on letting go " + always);
    }

    /** While a pad was used last the screens name its buttons, and the keyboard's keys once it is used again. */
    private static void prompts(String feature) {
        String text = "Press  [ Enter ]  to continue";
        String xbox = Gamepads.prompt(text, 100L, 200L, "A", "Y");
        String ps = Gamepads.prompt("Press  [ K ]  to keep this race for good", 100L, 200L, "Cross", "Triangle");
        String keyboard = Gamepads.prompt(text, 300L, 200L, "A", "Y");
        String never = Gamepads.prompt(text, 1L, 0L, "A", "Y");
        String menus = Gamepads.prompt("You can also use Keyboard Arrows and Enter to navigate.", 1L, 2L, "B", "X");
        boolean ok = "Press  ( A )  to continue".equals(xbox) && "Press  ( Triangle )  to keep this race for good"
                .equals(ps) && text.equals(keyboard) && text.equals(never)
                && "You can also use the d-pad and B to navigate.".equals(menus);
        ExtrasCheck.check(feature, "the screens name the pad's buttons while it was used last", ok,
                "pad last: '" + xbox + "', '" + ps + "', '" + menus + "'; keyboard last: '" + keyboard
                        + "'; no pad: '" + never + "'");
    }
}
