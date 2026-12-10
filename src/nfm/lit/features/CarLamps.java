package nfm.lit.features;

/**
 * Where a car's lamps are, worked out from its own model: the middles of
 * the polygons it marks as front lights (left, right) and rear lights
 * (left, right), or where they would be on a model that marks none. Read by
 * the weather's lit rain and snow and by the night's lights, so every
 * extra lights from the same lamps.
 */
public final class CarLamps {

    /** How many lamps a car has: two head and two tail lights, heads first, each left then right. */
    public static final int LAMPS = 4;
    /** A lit headlight's warm white and a tail light's red, as every extra draws their light. */
    public static final int HEAD_RGB = 0xfff2d2;
    public static final int TAIL_RGB = 0xff3a24;

    private CarLamps() {
    }

    /**
     * Car model {@code s} (radius {@code radius} if it has no size)'s four
     * lamps in its own frame, x, y, z each, into {@code out} from
     * {@code at}: {@code out[at..at + 11]}.
     */
    public static void find(CarShape s, float radius, float[] out, int at) {
        boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
        float half = sized ? (s.maxX - s.minX) / 2F : radius * 0.45F;
        float midY = sized ? (s.minY + s.maxY) / 2F : -10F;
        float[] p = new float[3];
        for (int k = 0; k < LAMPS; k++) {
            boolean head = k < 2;
            float side = k % 2 == 0 ? -1F : 1F;
            float sx = 0F;
            float sy = 0F;
            float sz = 0F;
            float n = 0F;
            if (sized) {
                for (int i = 0; i < s.planes; i++) {
                    if (s.light[i] != (head ? 1 : 2)) {
                        continue;
                    }
                    s.middle(i, p);
                    if ((p[0] < 0F) == (side < 0F)) {
                        sx += p[0];
                        sy += p[1];
                        sz += p[2];
                        n++;
                    }
                }
            }
            int o = at + k * 3;
            if (n > 0F) {
                out[o] = sx / n;
                out[o + 1] = sy / n;
                out[o + 2] = sz / n;
            } else {
                out[o] = side * half * 0.66F;
                out[o + 1] = midY;
                out[o + 2] = sized ? head ? s.maxZ : s.minZ : head ? radius : -radius;
            }
        }
    }
}
