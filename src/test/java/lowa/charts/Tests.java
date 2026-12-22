package lowa.charts;

import java.nio.file.Files;
import java.util.Random;
import lowa.charts.Projection.Axis;
import lowa.charts.Projection.Frame;

/** Run with java Build.java check. Tests exercise the implementation shipped in the JAR. */
public final class Tests {
    static final Axis X = new Axis(1, 0, 0), Y = new Axis(0, 1, 0), Z = new Axis(0, 0, 1);
    private static int checks;
    private static int groups;

    private static void test(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
        checks++;
    }

    private static void passed(String name) {
        System.out.println("PASS  " + name);
        groups++;
    }

    public static void main(String[] args) throws Exception {
        switches();
        preferences();
        sampleChanges();
        cover();
        bounds();
        overlap();
        orientations();
        randomized();
        caveSections();
        caveRotations();
        depth();
        randomizedDepth();
        System.out.printf("PASS  %d groups, %d assertions%n", groups, checks);
    }

    static void depth() {
        var space = new Depth();
        var left = new Cloud();
        var right = new Cloud();
        left.begin();
        right.begin();
        left.add(0,0,0,10);
        left.add(1,2,0,11);
        right.add(0,2,0,20);
        right.add(1,0,0,21);
        var a = new Projection(6);
        var b = new Projection(8);
        var origin = new Frame(-2.5,-8.5,-3.5,X,Y,Z);
        a.draw(left,origin,-4,-5,-1);
        b.draw(right,origin,-6,-6,-1);
        var first = space.new Plane(a);
        var second = space.new Plane(b);
        first.moved(-4,-5);
        second.moved(-6,-6);
        space.resolve();
        test(first.hidden(7) && !first.hidden(8), "crossing at left column");
        test(!second.hidden(19) && second.hidden(20), "crossing at right column");
        test(first.takeChange() && second.takeChange(), "initial masks");
        space.resolve();
        test(!first.takeChange() && !second.takeChange(), "no idle dirtiness");
        second.moved(-6,-6);
        space.resolve();
        test(!first.takeChange() && !second.takeChange(), "identical masks");
        second.moved(-6,1);
        space.resolve();
        test(!first.hidden(7) && !second.hidden(20), "leaving overlap on z");
        test(first.takeChange() && second.takeChange(), "refresh parked craft");
        second.moved(-6,-6);
        space.resolve();
        test(first.hidden(7) && second.hidden(20), "re-enter");
        second.moved(2,-6);
        space.resolve();
        test(!first.hidden(7) && !second.hidden(20), "leaving overlap on x");
        second.moved(-6,-6);
        space.resolve();
        test(first.takeChange() && first.hidden(7), "overlap before unloading");
        second.remove();
        space.resolve();
        test(first.takeChange() && !first.hidden(7), "unloading reveals stationary craft");
        first.remove();
        space.resolve();
        passed("crossing parts, separation, re-entry, stationary masks and unloading");
    }

    // Compare the sparse overlap pass with a brute-force depth grid. Include equal heights,
    // negative coordinates, different texture sizes, holes and shuffled registration order.
    static void randomizedDepth() {
        Random random = new Random(0x7361626c65L);
        for (int run = 0; run < 96; run++) {
            int n = 2 + random.nextInt(12);
            int[] x = new int[n], z = new int[n];
            var images = new Projection[n];
            var planes = new Depth.Plane[n];
            var space = new Depth();
            int[] winners = new int[24 * 24];
            var order = new java.util.ArrayList<Integer>();
            for (int i = 0; i < n; i++) {
                int side = random.nextInt(2,12);
                x[i] = random.nextInt(13);
                z[i] = random.nextInt(13);
                images[i] = new Projection(side);
                var samples = new Cloud();
                samples.begin();
                for (int u = 0; u < side; u++) for (int v = 0; v < side; v++) {
                    if (random.nextInt(3)==0) continue;
                    int height = random.nextInt(6);
                    int at = (z[i]+v)*24 + x[i]+u;
                    samples.add(u,height,v,i+1);
                    winners[at] = Math.max(winners[at],height*16 + i+1);
                }
                images[i].draw(samples,new Frame(x[i]-11.5,-15.5,z[i]-11.5,X,Y,Z),x[i]-12,z[i]-12,-1);
                order.add(i);
            }
            java.util.Collections.shuffle(order,random);
            for (int i : order) {
                planes[i] = space.new Plane(images[i]);
                planes[i].moved(x[i]-12,z[i]-12);
            }
            space.resolve();
            int[] visible = new int[winners.length];
            for (int i = 0; i < n; i++) {
                var p = images[i];
                for (int j = 0; j < p.count(); j++) {
                    int at = p.index(j);
                    int pos = (z[i] + at/p.side)*24 + x[i] + at%p.side;
                    if (!planes[i].hidden(at)) {
                        test(visible[pos] == 0,"double coverage");
                        visible[pos] = p.color(at);
                    }
                }
            }
            for (int j = 0; j < visible.length; j++)
                test(visible[j] == winners[j] % 16,"wrong depth or tie");
        }
        passed("96 overlapping scenes against a depth grid with shuffled load order");
    }

    static void switches() {
        int[] counts = new int[2];
        for (int x = -2; x < 120; x++) for (int y = -2; y < 95; y++) {
            int hit = Layout.hit(x, y);
            if (hit != -1) counts[hit]++;
            if (y < 46 || y >= 60 || x == 36 || x == 37) test(hit == -1, "overlap");
            test(Layout.hit(x + .999, y + .001) == hit, "subpixel alignment");
        }
        test(counts[0] == 462 && counts[1] == 462, "switch areas");
        test(Layout.hit(3, 46) == 0 && Layout.hit(35.999, 59.999) == 0, "left area");
        test(Layout.hit(38, 46) == 1 && Layout.hit(71, 50) == -1, "right edge");
        test(Layout.TOOLTIP_Y - 15 > Layout.TOP + Layout.HEIGHT, "tooltip collision");
        test(Layout.hit(Double.NaN, 47) == -1, "invalid mouse");
        passed("switch bounds, GUI scaling, tooltip and Create row");
    }

    static void preferences() throws Exception {
        var dir = Files.createTempDirectory("sablecharts-settings");
        var file = dir.resolve("sablecharts.properties");
        try {
            test(Options.load(file).equals(Options.DEFAULT), "missing file");
            Files.writeString(file, "# Sable Block Charts\n# Legacy file\nenabled=false\nshowCovered=true\n");
            var value = Options.load(file);
            test(!value.enabled() && value.showCovered(), "legacy config");
            test(value.toggle(2).equals(value), "ignore outside buttons");
            value = value.toggle(0).toggle(1);
            test(value.equals(Options.DEFAULT), "independent controls");
            value.save(file);
            test(Options.load(file).equals(value), "round trip");
            for (int i = 0; i < 4; i++) {
                value = value.toggle(i % 2);
                value.save(file);
                test(Options.load(file).equals(value), "persistence");
            }
            Files.writeString(file, "enabled=maybe\nshowCovered=fals\n");
            test(Options.load(file).equals(Options.DEFAULT), "malformed flag defaults");
            try (var files = Files.list(dir)) {
                test(files.count() == 1, "temporary file cleanup");
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
        passed("preferences, migration from 0.1.4 and round trips");
    }

    static void sampleChanges() {
        var cloud = new Cloud();
        for (int pass = 0; pass < 3; pass++) {
            cloud.begin();
            for (int i = 0; i < 1024; i++) {
                test(cloud.add(i, 1023 - i, i / 2, i + ((pass == 2 && i == 16) ? 1 : 0)), "add");
                test(cloud.x(i) == i && cloud.y(i) == 1023 - i && cloud.z(i) == i / 2, "packing");
            }
            test(cloud.changed() == (pass != 1), "unchanged blocks vs repaint");
        }
        cloud.begin();
        test(cloud.size() == 0 && cloud.changed(), "removal");
        cloud.begin();
        test(!cloud.changed(), "stable empty");
        passed("packed coordinates, growth, material edits, stable and empty scans");
    }

    static void cover() {
        test(Projection.covered(64, 65), "buried");
        test(!Projection.covered(65, 65), "level");
        test(!Projection.covered(64.9995, 65), "roundoff");
        test(!Projection.covered(103.2, 65), "flying");
        test(Projection.covered(-25, -20), "negative Y");
        passed("coverage threshold, floating point tolerance and negative height");
    }

    static void bounds() {
        var f = new Frame(-7.5, 80.5, -12.5, X, Y, Z);
        test(f.side(1, 1, 1) == 4, "one cube");
        test(f.side(3, 4, 12) == 15, "integral diagonal");
        test(f.side(1021, 1, 1) == 1024, "largest safe side");
        test(f.side(1022, 1, 1) == 0, "oversize diagonal");
        test(f.side(0, 1, 1) == 0 && f.side(Integer.MAX_VALUE, 5, 3) == 0, "invalid dimensions");
        test(new Frame(Double.NaN, 0, 0, X, Y, Z).side(2, 2, 2) == 0, "invalid pose");
        test(new Frame(0, 0, 0, X, Y, new Axis(0, 0, 0)).side(1, 1, 1) == 0, "collapsed axis");
        test(f.west(1, 1, 1, 4) == -10 && f.north(1, 1, 1, 4) == -15, "negative origin");
        passed("projection size limits, bad poses and negative coordinates");
    }

    static void overlap() {
        var p = new Projection(8);
        var cloud = new Cloud();
        var f = new Frame(-1.5, 22.5, -2.5, X, Y, Z);
        cloud.add(0, 2, 0, 0xff00ff00);
        cloud.add(0, 1, 0, 0xff123456);
        cloud.add(0, 3, 0, 0xff00aaff);
        cloud.add(1, 0, 0, 0xff000055);
        p.draw(cloud, f, -4, -5);
        test(p.count() == 2, "overlap count");
        test(p.height(18) == 26 && p.color(18) == 0xff00aaff, "topmost pixel");
        test(p.color(19) == 0xff000055, "adjacent pixel");
        p.draw(cloud, f, -5, -5);
        test(p.color(18) == 0 && p.height(18) == Double.NEGATIVE_INFINITY, "old position cleared");
        test(p.color(19) == 0xff00aaff && p.color(20) == 0xff000055, "translated");
        cloud.begin();
        p.draw(cloud, f, -5, -5);
        test(p.count() == 0 && p.color(19) == 0, "empty redraw");
        passed("topmost colour, movement, stale pixel removal");
    }

    static void orientations() {
        test(Projection.top(0, 0, X, Y, Z) == .5, "axis aligned");
        test(Projection.top(-.5, 0, X, Y, Z) == .5, "inclusive face");
        test(Projection.top(.5, 0, X, Y, Z) == Double.NEGATIVE_INFINITY, "exclusive face");
        double r = Math.sqrt(.5);
        test(Math.abs(Projection.top(0, 0, new Axis(r, r, 0), new Axis(-r, r, 0), Z) - r)
                < 1e-10, "rolled block");
        var cloud = new Cloud();
        cloud.add(0, 0, 0, 1);
        cloud.add(1, 0, 0, 2);
        var p = new Projection(12);
        p.draw(cloud, new Frame(5.5, .5, 5.5, Z, Y, new Axis(-1, 0, 0)), 0, 0);
        test(p.count() == 2 && p.color(65) == 1 && p.color(77) == 2, "quarter turn");
        p.draw(cloud, new Frame(5.5, .5, 5.5, Y, X, new Axis(0, 0, -1)), 0, 0);
        test(p.count() == 1 && p.color(65) == 2 && p.height(65) == 2, "upright");
        cloud.begin();
        cloud.add(0, 0, 0, 1);
        p.draw(cloud, new Frame(5, 2, 5, new Axis(2, 0, 0), Y, new Axis(0, 0, 2)), 0, 0);
        test(p.count() == 4 && p.height(52) == 2.5, "non-unit scale");
        passed("half-open faces, roll, yaw, pitch and non-uniform scale");
    }

    // Independent reference: intersect each world ray with all six faces, then
    // check the other two local coordinates. No candidate-pixel bounds shortcut.
    static double reference(double x, double z, Axis[] axes) {
        double top = Double.NEGATIVE_INFINITY;
        for (Axis axis : axes) for (double sign : new double[] {-.5, .5}) {
            if (Math.abs(axis.y()) < 1e-10) continue;
            double y = (sign * axis.lengthSquared() - x * axis.x() - z * axis.z()) / axis.y();
            boolean inside = true;
            for (Axis other : axes) {
                if (other == axis) continue;
                double t = (other.x() * x + other.y() * y + other.z() * z) / other.lengthSquared();
                if (Math.abs(t) > .5000000001) inside = false;
            }
            if (inside) top = Math.max(top, y);
        }
        return top;
    }

    static void randomized() {
        Random random = new Random(2070611);
        Cloud cloud = new Cloud();
        cloud.add(0, 0, 0, 0xff998877);
        var p = new Projection(9);
        for (int i = 0; i < 1024; i++) {
            double a = random.nextDouble() * 6.28, b = random.nextDouble() * 6.28;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            double scale = .5 + 2.0 * random.nextDouble();
            Axis[] axes = {new Axis(ca * cb * scale, sb * scale, sa * cb * scale),
                    new Axis(-ca * sb, cb, -sa * sb), new Axis(-sa, 0, ca)};
            double cx = 4 + random.nextDouble(), cz = 4 + random.nextDouble();
            p.draw(cloud, new Frame(cx, 50, cz, axes[0], axes[1], axes[2]), 0, 0);
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
                double expected = 50 + reference(x + .5 - cx, z + .5 - cz, axes);
                double actual = p.height(z * 9 + x);
                test(actual == expected || Math.abs(actual - expected) < 1e-8, "ray mismatch at pose " + i);
            }
        }
        passed("1,024 random poses against an independent six-face reference");
    }

    static void caveSections() {
        var cloud = new Cloud();
        var p = new Projection(8);
        var frame = new Frame(1.5, -16.5, 2.5, X, Y, Z);
        int at = 2 * p.side + 1;
        // Decks at Y=-17, -16, -1, 0, 15, 16, 95. Each uses a different material.
        int[] offsets = {0, 1, 16, 17, 32, 33, 112};
        for (int offset : offsets) cloud.add(0, offset, 0, 100 + offset);
        int[] expected = {0, 100, 116, 132, 133, 0, 0, 0, 212, 0};
        for (int section = -3; section <= 6; section++) {
            p.draw(cloud, frame, 0, 0, section);
            test(p.color(at) == expected[section + 3], "deck in section " + section);
            test(p.count() == (p.color(at) == 0 ? 0 : 1), "stale cave pixel " + section);
            if (p.count() != 0) {
                test(frame.intersects(1, 113, 1, section), "bounds omit a visible deck");
                test(p.height(at) > section * 16 && p.height(at) <= section * 16 + 16, "height clipped");
            }
        }
        p.draw(cloud, frame, 0, 0);
        test(p.color(at) == 212 && p.height(at) == 96, "return to surface");
        test(!frame.intersects(1, 1, 1, -1), "boundary contact only");
        test(!frame.intersects(1, 113, 1, 6), "upper boundary contact only");
        test(frame.intersects(1, 1, 1, -2), "negative section floor");
        cloud.begin();
        cloud.add(0, 0, 0, 7);
        var cut = new Frame(1.5, 16, 2.5, X, Y, Z);
        p.draw(cloud, cut, 0, 0, 0);
        test(p.count() == 1 && p.height(at) == 16, "clip lower half of a moving block");
        p.draw(cloud, cut, 0, 0, 1);
        test(p.count() == 1 && p.height(at) == 16.5, "clip upper half of a moving block");
        p.draw(cloud, cut, 0, 0, Integer.MAX_VALUE);
        test(p.count() == 0, "extreme section cannot wrap");
        var ship = new Frame(1.5, 137.5, 2.5, X, Y, Z);
        p.draw(cloud, ship, 0, 0, -1);
        test(p.count() == 0, "no high aircraft in a cave");
        p.draw(cloud, ship, 0, 0);
        test(p.color(at) == 7, "aircraft reappears on surface");
        passed("stacked decks, exact section edges, negative Y, empty slices and surface return");
    }

    static void caveRotations() {
        var cloud = new Cloud();
        cloud.add(0, 0, 0, 0xfffedcba);
        var p = new Projection(7);
        var random = new Random(1211207);
        for (int i = 0; i < 512; i++) {
            double a = random.nextDouble() * 6.28, b = random.nextDouble() * 6.28;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            double k = .8 + 1.7 * random.nextDouble();
            Axis[] axes = {new Axis(ca * cb, sb, sa * cb),
                    new Axis(-ca * sb * k, cb * k, -sa * sb * k), new Axis(-sa, 0, ca)};
            int edge = random.nextInt(20) - 4;
            double cx = 3 + random.nextDouble(), cy = edge * 16 + random.nextDouble() - .5;
            double cz = 3 + random.nextDouble();
            var f = new Frame(cx, cy, cz, axes[0], axes[1], axes[2]);
            for (int slice = edge - 1; slice <= edge; slice++) {
                p.draw(cloud, f, 0, 0, slice);
                for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
                    double dx = x + .5 - cx, dz = z + .5 - cz;
                    double end = Math.min(slice * 16 + 16, cy + reference(dx, dz, axes));
                    // Opposite rays through a centrally symmetric cube give the bottom face.
                    double start = Math.max(slice * 16, cy - reference(-dx, -dz, axes));
                    double expected = end - start > 1e-8 ? end : Double.NEGATIVE_INFINITY;
                    double actual = p.height(z * 7 + x);
                    test(actual == expected || Math.abs(actual - expected) < 1e-8, "section ray " + i);
                }
                test(p.count() == 0 || f.intersects(1, 1, 1, slice), "rotated bounds " + i);
            }
        }
        passed("512 tilted and scaled blocks clipped across two adjacent sections");
    }
}
