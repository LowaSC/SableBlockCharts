package lowa.charts;

import java.util.Arrays;

/**
 * Compact positions inside a plot. Scans overwrite the previous samples in place.
 * Comparing real entries also catches material changes inside unchanged bounds.
 */
final class Cloud {
    static final int LIMIT = 1 << 20;
    private int[] positions = new int[128];
    private int[] colors = new int[128];
    private int size;
    private int previous;
    private boolean changed;

    void begin() {
        previous = size;
        size = 0;
        changed = false;
    }

    boolean add(int x, int y, int z, int abgr) {
        if (size >= LIMIT) return false;
        if (size == positions.length) {
            positions = Arrays.copyOf(positions, size * 2);
            colors = Arrays.copyOf(colors, size * 2);
        }
        // Bounds are validated before the scan. Each coordinate uses at most ten bits.
        int packed = x | y << 10 | z << 20;
        if (size >= previous || positions[size] != packed || colors[size] != abgr) {
            positions[size] = packed;
            colors[size] = abgr;
            changed = true;
        }
        size++;
        return true;
    }

    boolean changed() { return changed || size != previous; }
    int size() { return size; }
    int x(int i) { return positions[i] & 1023; }
    int y(int i) { return positions[i] >>> 10 & 1023; }
    int z(int i) { return positions[i] >>> 20; }
    int color(int i) { return colors[i]; }
}
