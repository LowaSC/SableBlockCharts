package lowa.charts;

import java.util.Arrays;

/**
 * Rasterizes oriented blocks at one pixel per world column. Independent of Minecraft
 * so rotation, overlap, coverage and off-by-one cases can be tested on a plain JVM.
 */
final class Projection {
    static final int MAX_SIDE = 1024;
    private static final double EPS = 1e-8;
    private static final double EMPTY = Double.NEGATIVE_INFINITY;

    record Axis(double x, double y, double z) {
        double lengthSquared() { return x * x + y * y + z * z; }
        Axis reciprocal() {
            double length = lengthSquared();
            return new Axis(x / length, y / length, z / length);
        }
    }

    /** Origin is the centre of block (0,0,0) relative to the plot's minimum. */
    record Frame(double x, double y, double z, Axis a, Axis b, Axis c) {
        int side(int dx, int dy, int dz) {
            if (dx <= 0 || dy <= 0 || dz <= 0 ||
                    dx > MAX_SIDE || dy > MAX_SIDE || dz > MAX_SIDE) return 0;
            if (!(a.lengthSquared() > EPS && b.lengthSquared() > EPS && c.lengthSquared() > EPS)
                    || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return 0;
            double diagonal = Math.sqrt(dx * dx * a.lengthSquared() + dy * dy * b.lengthSquared()
                    + dz * dz * c.lengthSquared());
            if (!Double.isFinite(diagonal) || diagonal > MAX_SIDE - 2 + EPS) return 0;
            return (int) Math.ceil(diagonal - EPS) + 2;
        }

        int west(int dx, int dy, int dz, int side) {
            return (int) Math.floor(x + ((dx - 1) * a.x + (dy - 1) * b.x + (dz - 1) * c.x - side) * .5);
        }

        int north(int dx, int dy, int dz, int side) {
            return (int) Math.floor(z + ((dx - 1) * a.z + (dy - 1) * b.z + (dz - 1) * c.z - side) * .5);
        }

        /** Reject whole plots outside a cave slice before allocating a texture. */
        boolean intersects(int dx, int dy, int dz, int section) {
            double centre = y + ((dx - 1) * a.y + (dy - 1) * b.y + (dz - 1) * c.y) * .5;
            double radius = (dx * Math.abs(a.y) + dy * Math.abs(b.y) + dz * Math.abs(c.y)) * .5;
            double base = section * 16.0;
            return centre + radius > base + EPS && centre - radius < base + 16 - EPS;
        }
    }

    final int side;
    private final double[] heights;
    private final int[] colors;
    private final int[] occupied;
    private int count;

    Projection(int side) {
        if (side < 1 || side > MAX_SIDE) throw new IllegalArgumentException("Invalid texture side");
        this.side = side;
        heights = new double[side * side];
        Arrays.fill(heights, EMPTY);
        colors = new int[heights.length];
        occupied = new int[heights.length];
    }

    void draw(Cloud blocks, Frame frame, int west, int north) {
        draw(blocks, frame, west, north, null);
    }

    /**
     * JourneyMap passes a signed section index. A null section denotes the surface.
     * Clip each ray before resolving overlaps so a deck outside this slice cannot
     * hide a lower deck of the same vessel.
     */
    void draw(Cloud blocks, Frame frame, int west, int north, Integer section) {
        double base = section == null ? EMPTY : section * 16.0;
        double limit = section == null ? Double.POSITIVE_INFINITY : base + 16;
        for (int i = 0; i < count; i++) {
            int index = occupied[i];
            heights[index] = EMPTY;
            colors[index] = 0;
        }
        count = 0;
        Axis a = frame.a, b = frame.b, c = frame.c;
        // Sable's pose consists of orthogonal axes with possible per-axis scale.
        Axis u = a.reciprocal(), v = b.reciprocal(), w = c.reciprocal();
        double rx = (Math.abs(a.x) + Math.abs(b.x) + Math.abs(c.x)) * .5;
        double ry = (Math.abs(a.y) + Math.abs(b.y) + Math.abs(c.y)) * .5;
        double rz = (Math.abs(a.z) + Math.abs(b.z) + Math.abs(c.z)) * .5;
        for (int j = 0; j < blocks.size(); j++) {
            int x = blocks.x(j), y = blocks.y(j), z = blocks.z(j);
            double cx = frame.x - west - .5 + x * a.x + y * b.x + z * c.x;
            double cy = frame.y + x * a.y + y * b.y + z * c.y;
            if (cy + ry <= base + EPS || cy - ry >= limit - EPS) continue;
            double cz = frame.z - north - .5 + x * a.z + y * b.z + z * c.z;
            int x0 = Math.max(0, (int) Math.ceil(cx - rx - EPS));
            int x1 = Math.min(side - 1, (int) Math.floor(cx + rx + EPS));
            int z0 = Math.max(0, (int) Math.ceil(cz - rz - EPS));
            int z1 = Math.min(side - 1, (int) Math.floor(cz + rz + EPS));
            for (int iz = z0; iz <= z1; iz++) {
                for (int ix = x0; ix <= x1; ix++) {
                    int index = iz * side + ix;
                    double height = cy + top(ix - cx, iz - cz, u, v, w, base - cy, limit - cy);
                    if (height > heights[index]) {
                        if (heights[index] == EMPTY) occupied[count++] = index;
                        heights[index] = height;
                        colors[index] = blocks.color(j);
                    }
                }
            }
        }
    }

    // Intersect a world-vertical line with the three slabs of the local unit cube.
    // Half-open intervals assign shared faces to just one block.
    static double top(double x, double z, Axis a, Axis b, Axis c) {
        return top(x, z, a, b, c, EMPTY, Double.POSITIVE_INFINITY);
    }

    private static double top(double x, double z, Axis a, Axis b, Axis c, double low, double high) {
        for (int k = 0; k < 3; k++) {
            Axis axis = k == 0 ? a : k == 1 ? b : c;
            double q = x * axis.x + z * axis.z;
            if (Math.abs(axis.y) < EPS) {
                if (q < -.5 - EPS || q >= .5 - EPS) return EMPTY;
            } else {
                double t = (-.5 - q) / axis.y, s = (.5 - q) / axis.y;
                low = Math.max(low, Math.min(t, s));
                high = Math.min(high, Math.max(t, s));
                if (high - low <= EPS) return EMPTY;
            }
        }
        return high;
    }

    static boolean covered(double top, int firstAir) {
        return top + .001 < firstAir;
    }

    int count() { return count; }
    int index(int i) { return occupied[i]; }
    double height(int index) { return heights[index]; }
    int color(int index) { return colors[index]; }
}
