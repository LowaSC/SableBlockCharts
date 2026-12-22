package lowa.charts;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.sublevel.SubLevel;
import journeymap.api.v2.client.IClientAPI;
import net.minecraft.client.multiplayer.ClientLevel;

/** One block scan shared by the surface, minimap cave view and fullscreen cave view. */
final class Layer {
    private static final int SCAN_INTERVAL = 5; // Each update runs every other client tick.
    private final Cloud cloud = new Cloud();
    private final int phase;
    private final ChartImage surface, miniCave, fullCave;
    private Plot plot;
    private Projection.Frame previous;
    private boolean failed, oversized;
    private long retryAt;
    long seen;

    record Snapshot(Plot box, Projection.Frame frame, Cloud cloud, int side, int west, int north,
                    boolean scan, boolean changed, boolean showCovered) {}

    static final class Scene {
        private final Depth surface = new Depth();
        private final Depth mini = new Depth();
        private final Depth full = new Depth();

        void resolve() {
            surface.resolve();
            mini.resolve();
            full.resolve();
        }
    }

    Layer(IClientAPI api, int phase, Scene scene) {
        this.phase = Math.floorMod(phase, SCAN_INTERVAL);
        surface = new ChartImage(api, MapViews.Target.SURFACE, scene.surface);
        miniCave = new ChartImage(api, MapViews.Target.MINI_CAVE, scene.mini);
        fullCave = new ChartImage(api, MapViews.Target.FULL_CAVE, scene.full);
    }

    void update(ClientLevel level, SubLevel ship, BlockColors colors, boolean showCovered, long step, MapViews views) {
        seen = step;
        if (step < retryAt) return;
        try {
            prepare(level, ship, colors, showCovered, step, views);
        } catch (Exception problem) {
            retry(problem, step);
        }
    }

    void publish(ClientLevel level, long step) {
        if (step < retryAt) return;
        try {
            surface.publish(level);
            miniCave.publish(level);
            fullCave.publish(level);
            failed = false;
        } catch (Exception problem) {
            retry(problem, step);
        }
    }

    private void retry(Exception problem, long step) {
        if (!failed) LogUtils.getLogger().warn("Could not display a Sable structure. Retrying shortly.", problem);
        failed = true;
        retryAt = step + 30;
        clear();
    }

    private void prepare(ClientLevel level, SubLevel ship, BlockColors colors, boolean showCovered,
                         long step, MapViews views) {
        Plot box = Plot.of(ship);
        if (box == null) {
            clear();
            return;
        }
        var frame = box.pose(ship);
        int side = frame.side(box.dx(), box.dy(), box.dz());
        if (side == 0) {
            clear();
            return;
        }

        boolean resized = !box.equals(plot);
        boolean scan = resized || step % SCAN_INTERVAL == phase;
        if (scan) {
            oversized = !box.scan(ship, cloud, colors);
            plot = box;
        }
        if (oversized || cloud.size() == 0) {
            if (previous != null) releaseImages();
            return;
        }

        boolean changed = resized || (scan && cloud.changed()) || !frame.equals(previous);
        int west = frame.west(box.dx(), box.dy(), box.dz(), side);
        int north = frame.north(box.dx(), box.dy(), box.dz(), side);
        Snapshot snapshot = new Snapshot(box, frame, cloud, side, west, north, scan, changed, showCovered);
        surface.prepare(level, snapshot, null);
        miniCave.prepare(level, snapshot, views.miniSection());
        fullCave.prepare(level, snapshot, views.fullSection());
        previous = frame;
    }

    void clear() {
        plot = null;
        releaseImages();
    }

    private void releaseImages() {
        previous = null;
        surface.clear();
        miniCave.clear();
        fullCave.clear();
    }
}
