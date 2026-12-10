package nfm.lit.features;

/**
 * How much each of a car's faces is turned to a light: a headlight's beam
 * it stands in, an explosion's flash. Worked out from the car's own model
 * (each face's normal, turned outwards and into the world as the car is
 * turned), so the side turned to the light is lit and the far side not.
 */
public final class FaceLight {

    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final float[] n = new float[3];

    /**
     * Into {@code out} (one value a face of car {@code c}'s model, which it
     * must hold): {@code level} times how squarely each face is turned to
     * the world point {@code (lx, ly, lz)}, 0 for a face turned away.
     */
    public void toward(RaceView r, int c, float lx, float ly, float lz, float level, float[] out) {
        java.util.Arrays.fill(out, 0F);
        CarShape s = r.shape[c];
        if (s == null || out.length < s.planes || s.planes == 0) {
            return;
        }
        float tx = lx - r.x[c];
        float ty = ly - r.y[c];
        float tz = lz - r.z[c];
        float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (len < 1e-3F) {
            return;
        }
        tx /= len;
        ty /= len;
        tz /= len;
        float midX = (s.minX + s.maxX) / 2F;
        float midY = (s.minY + s.maxY) / 2F;
        float midZ = (s.minZ + s.maxZ) / 2F;
        r.toWorld(c, 0F, 0F, 0F, q);
        for (int i = 0; i < s.planes; i++) {
            if (s.normal(i, n) <= 0F) {
                continue;
            }
            s.middle(i, p);
            // outward: away from the model's middle
            if (n[0] * (p[0] - midX) + n[1] * (p[1] - midY) + n[2] * (p[2] - midZ) < 0F) {
                n[0] = -n[0];
                n[1] = -n[1];
                n[2] = -n[2];
            }
            r.toWorld(c, n[0], n[1], n[2], p);
            float facing = (p[0] - q[0]) * tx + (p[1] - q[1]) * ty + (p[2] - q[2]) * tz;
            out[i] = facing > 0F ? facing * level : 0F;
        }
    }
}
