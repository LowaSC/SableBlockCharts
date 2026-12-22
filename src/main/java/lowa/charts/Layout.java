package lowa.charts;

/** Coordinates are scaled Minecraft GUI units. The first row belongs to Create. */
final class Layout {
    static final int LEFT = 3, TOP = 46, WIDTH = 33, HEIGHT = 14, GAP = 2;
    static final int TOOLTIP_Y = TOP + HEIGHT + 18;

    static int left(int index) {
        return LEFT + index * (WIDTH + GAP);
    }

    static int hit(double x, double y) {
        if (y >= TOP && y < TOP + HEIGHT) {
            for (int i = 0; i < 2; i++) {
                if (x >= left(i) && x < left(i) + WIDTH) return i;
            }
        }
        return -1;
    }

    private Layout() {}
}
