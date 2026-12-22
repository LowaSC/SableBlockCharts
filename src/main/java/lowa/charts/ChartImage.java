package lowa.charts;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.ImageOverlay;
import journeymap.api.v2.client.model.MapImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;

/** Transient image for the surface or a single JourneyMap cave view. Client thread only. */
final class ChartImage {
    private final IClientAPI api;
    private final MapViews.Target target;
    private final Depth depth;
    private Depth.Plane plane;
    private Projection projection;
    private DynamicTexture texture;
    private ResourceLocation id;
    private ImageOverlay overlay;
    private Integer previousSection;
    private boolean lastShowCovered;
    private Layer.Snapshot pending;
    private boolean redraw;

    ChartImage(IClientAPI api, MapViews.Target target, Depth depth) {
        this.api = api;
        this.target = target;
        this.depth = depth;
    }

    void prepare(ClientLevel level, Layer.Snapshot snapshot, Integer section) {
        var box = snapshot.box();
        var frame = snapshot.frame();
        boolean cave = target != MapViews.Target.SURFACE;
        if (cave && (section == null || !frame.intersects(box.dx(), box.dy(), box.dz(), section))) {
            if (texture != null) clear();
            return;
        }
        int side = snapshot.side();
        int west = snapshot.west(), north = snapshot.north();
        boolean create = texture == null || projection.side != side;
        if (create) {
            clear();
            projection = new Projection(side);
            plane = depth.new Plane(projection);
            texture = new DynamicTexture(side, side, true);
            id = Minecraft.getInstance().getTextureManager().register(Charts.ID, texture);
            BlockPos corner = new BlockPos(west, 0, north);
            overlay = new ImageOverlay(Charts.ID, corner, corner.offset(side, 0, side),
                    new MapImage(id, side, side).setBlur(false));
            overlay.setDimension(level.dimension());
            target.configure(overlay);
        }
        redraw = create || snapshot.changed() || !Objects.equals(section, previousSection);
        if (redraw) {
            projection.draw(snapshot.cloud(), frame, west, north, section);
            plane.moved(west, north);
            previousSection = section;
            BlockPos corner = new BlockPos(west, 0, north);
            overlay.setNorthWestPoint(corner).setSouthEastPoint(corner.offset(side, 0, side));
        }
        pending = snapshot;
    }

    void publish(ClientLevel level) throws Exception {
        var snapshot = pending;
        if (snapshot == null) return;
        pending = null;
        boolean depthChanged = plane.takeChange();
        // Surface height would hide every tunnel. Cave views use their own 16-block intervals.
        boolean showCovered = target != MapViews.Target.SURFACE || snapshot.showCovered();
        if (redraw || depthChanged || lastShowCovered != showCovered || (snapshot.scan() && !showCovered)) {
            paint(level, snapshot.west(), snapshot.north(), showCovered, redraw);
            lastShowCovered = showCovered;
        }
        if (!api.exists(overlay)) api.show(overlay);
    }

    private void paint(ClientLevel level, int west, int north, boolean showCovered, boolean redraw) {
        var image = texture.getPixels();
        if (image == null) throw new IllegalStateException("Closed map texture");
        int side = projection.side;
        if (redraw) image.fillRect(0, 0, side, side, 0);
        boolean dirty = redraw;
        for (int i = 0; i < projection.count(); i++) {
            int index = projection.index(i);
            int x = index % side, z = index / side;
            int wx = west + x, wz = north + z;
            int pixel = projection.color(index);
            if (plane.hidden(index) || !showCovered && level.hasChunk(wx >> 4, wz >> 4)
                    && Projection.covered(projection.height(index),
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz))) {
                pixel = 0;
            }
            if (redraw || image.getPixelRGBA(x, z) != pixel) {
                image.setPixelRGBA(x, z, pixel);
                dirty = true;
            }
        }
        if (dirty) {
            texture.upload();
            overlay.flagForRerender();
        }
    }

    void clear() {
        try {
            if (overlay != null) api.remove(overlay);
        } catch (RuntimeException unavailable) {
            LogUtils.getLogger().debug("JourneyMap closed before overlay removal.", unavailable);
        } finally {
            pending = null;
            if (plane != null) plane.remove();
            plane = null;
            if (id != null) Minecraft.getInstance().getTextureManager().release(id);
            else if (texture != null) texture.close();
            previousSection = null;
            projection = null;
            overlay = null;
            id = null;
            texture = null;
        }
    }
}
