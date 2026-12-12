package nfm.lit.features.weather;

import java.util.Arrays;

/**
 * A map from a grid cell's key ({@link #key}) to a value, with no boxing:
 * looking a cell up every frame makes no garbage. The snow looks up
 * thousands of cells a frame; a {@code HashMap<Long, ...>} made a
 * {@code Long} for each (about 200 MB a minute, so the collector paused
 * the game every few seconds: the snow's stutter), and {@code Long}'s own
 * hash, the two halves xored, puts every cell of a diagonal in one bucket.
 * Open addressing, the keys' bits mixed; removing shifts the run back, so
 * there are no tombstones.
 */
final class CellMap<V> {

    private long[] keys;
    private Object[] values;
    private int mask;
    private int size;

    CellMap() {
        this(64);
    }

    CellMap(int expected) {
        int capacity = Integer.highestOneBit(Math.max(4, expected) * 2 - 1) << 1;
        keys = new long[capacity];
        values = new Object[capacity];
        mask = capacity - 1;
    }

    /** Cell {@code (a, b)}'s key. */
    static long key(int a, int b) {
        return (long) a << 32 | b & 0xffffffffL;
    }

    private static int slot(long k) {
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        k *= 0xc4ceb9fe1a85ec53L;
        k ^= k >>> 33;
        return (int) k;
    }

    int size() {
        return size;
    }

    boolean isEmpty() {
        return size == 0;
    }

    @SuppressWarnings("unchecked")
    V get(long k) {
        if (size == 0) {
            return null;
        }
        for (int i = slot(k) & mask; values[i] != null; i = i + 1 & mask) {
            if (keys[i] == k) {
                return (V) values[i];
            }
        }
        return null;
    }

    boolean contains(long k) {
        return get(k) != null;
    }

    /** Puts {@code v} (not null) for {@code k}. */
    void put(long k, V v) {
        if ((size + 1) * 2 > keys.length) {
            grow();
        }
        int i = slot(k) & mask;
        for (; values[i] != null; i = i + 1 & mask) {
            if (keys[i] == k) {
                values[i] = v;
                return;
            }
        }
        keys[i] = k;
        values[i] = v;
        size++;
    }

    void remove(long k) {
        if (size == 0) {
            return;
        }
        int i = slot(k) & mask;
        while (values[i] != null && keys[i] != k) {
            i = i + 1 & mask;
        }
        if (values[i] == null) {
            return;
        }
        values[i] = null;
        size--;
        // shift the rest of the run back over the hole, each only as far as its own slot allows
        for (int j = i + 1 & mask; values[j] != null; j = j + 1 & mask) {
            int home = slot(keys[j]) & mask;
            if ((j - home & mask) >= (j - i & mask)) {
                keys[i] = keys[j];
                values[i] = values[j];
                values[j] = null;
                i = j;
            }
        }
    }

    void clear() {
        if (size > 0) {
            Arrays.fill(values, null);
            size = 0;
        }
    }

    private void grow() {
        long[] oldKeys = keys;
        Object[] oldValues = values;
        keys = new long[oldKeys.length * 2];
        values = new Object[oldKeys.length * 2];
        mask = keys.length - 1;
        size = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldValues[i] != null) {
                @SuppressWarnings("unchecked")
                V v = (V) oldValues[i];
                put(oldKeys[i], v);
            }
        }
    }
}
