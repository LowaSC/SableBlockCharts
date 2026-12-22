package lowa.charts;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;

/**
 * Resolves overlapping sub-levels independently for each map view. The order of
 * whole images cannot represent two moving parts that cross at different heights.
 */
final class Depth {
    private static final Comparator<Plane> BY_WEST = Comparator.comparingInt(p -> p.west);
    private final ArrayList<Plane> planes = new ArrayList<>();
    private boolean dirty;

    final class Plane {
        private final Projection image;
        private int west, north;
        private BitSet hidden = new BitSet(0);
        private BitSet next = new BitSet(0);
        private boolean changed;

        Plane(Projection image) {
            this.image = image;
            planes.add(this);
            dirty = true;
        }

        void moved(int west, int north) {
            this.west = west;
            this.north = north;
            dirty = true;
        }

        void remove() {
            planes.remove(this);
            dirty = true;
        }

        boolean hidden(int index) { return hidden.get(index); }

        boolean takeChange() {
            boolean result = changed;
            changed = false;
            return result;
        }

        private void commit() {
            changed |= !hidden.equals(next);
            var prior = hidden;
            hidden = next;
            next = prior;
            next.clear();
        }
    }

    void resolve() {
        if (!dirty) return;
        dirty = false;
        planes.sort(BY_WEST);
        for (int i = 0; i < planes.size(); i++) {
            var a = planes.get(i);
            if (a.image.count() == 0) continue;
            for (int j = i + 1; j < planes.size(); j++) {
                var b = planes.get(j);
                if (b.west >= a.west + a.image.side) break;
                if (b.north >= a.north + a.image.side || a.north >= b.north + b.image.side) continue;
                if (a.image.count() <= b.image.count()) compare(a, b);
                else compare(b, a);
            }
        }
        for (var plane : planes) plane.commit();
    }

    // Visit only occupied columns of the smaller sample. Empty cells have height -infinity.
    private static void compare(Plane a, Plane b) {
        int dx = a.west - b.west, dz = a.north - b.north;
        for (int i = 0; i < a.image.count(); i++) {
            int p = a.image.index(i);
            int x = p % a.image.side + dx;
            int z = p / a.image.side + dz;
            if (x < 0 || z < 0 || x >= b.image.side || z >= b.image.side) continue;
            int q = z * b.image.side + x;
            double first = a.image.height(p), second = b.image.height(q);
            if (second == Double.NEGATIVE_INFINITY) continue;
            // Exact ties can occur at a clipped ceiling. Keep the colour stable across reloads.
            if (first < second || first == second && Integer.compareUnsigned(a.image.color(p), b.image.color(q)) < 0)
                a.next.set(p);
            else b.next.set(q);
        }
    }
}
